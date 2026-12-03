package com.quizplatform.service;

import com.quizplatform.dao.AttemptDAO;
import com.quizplatform.dao.FeedbackDAO;
import com.quizplatform.dao.ResultDAO;
import com.quizplatform.dao.impl.AttemptDAOImpl;
import com.quizplatform.dao.impl.FeedbackDAOImpl;
import com.quizplatform.dao.impl.ResultDAOImpl;
import com.quizplatform.exception.DatabaseException;
import com.quizplatform.exception.InvalidQuizException;
import com.quizplatform.exception.TimeExpiredException;
import com.quizplatform.model.Answer;
import com.quizplatform.model.AttemptStatus;
import com.quizplatform.model.Feedback;
import com.quizplatform.model.Question;
import com.quizplatform.model.Quiz;
import com.quizplatform.model.QuizAttempt;
import com.quizplatform.model.Result;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutionException;

/**
 * Orchestrates a complete quiz submission:
 *   1. validate quiz + timer (respecting global timer_enabled setting)
 *   2. calculate the score (ScoreService using global pass_percentage)
 *   3. persist attempt + answers + result inside ONE transaction (AttemptDAO)
 *   4. update the shared statistics (synchronized ResultManager)
 */
public class ResultService {

    private static final int MAX_TRACKED_SUBMISSIONS = 1000;
    private static final ConcurrentHashMap<String, CompletableFuture<Result>> SUBMISSION_REGISTRY =
            new ConcurrentHashMap<>();
    private static final Queue<String> COMPLETED_KEY_ORDER = new ConcurrentLinkedQueue<>();

    private final AttemptDAO attemptDAO;
    private final ResultDAO resultDAO;
    private final FeedbackDAO feedbackDAO;
    private final ScoreService scoreService;
    private final ResultManager resultManager;
    private final SystemSettingsService settingsService;

    public ResultService() {
        this(new SystemSettingsService());
    }

    public ResultService(SystemSettingsService settingsService) {
        this(new AttemptDAOImpl(), new ResultDAOImpl(), new FeedbackDAOImpl(),
                new ScoreService(settingsService), ResultManager.getInstance(), settingsService);
    }

    public ResultService(AttemptDAO attemptDAO, ResultDAO resultDAO, FeedbackDAO feedbackDAO,
                         ScoreService scoreService, ResultManager resultManager) {
        this(attemptDAO, resultDAO, feedbackDAO, scoreService, resultManager, new SystemSettingsService());
    }

    public ResultService(AttemptDAO attemptDAO, ResultDAO resultDAO, FeedbackDAO feedbackDAO,
                         ScoreService scoreService, ResultManager resultManager,
                         SystemSettingsService settingsService) {
        this.attemptDAO = attemptDAO;
        this.resultDAO = resultDAO;
        this.feedbackDAO = feedbackDAO;
        this.scoreService = scoreService;
        this.resultManager = resultManager;
        this.settingsService = settingsService != null ? settingsService : new SystemSettingsService();
    }

    /**
     * Stores a finished attempt without an idempotency token (for direct internal callers/tests).
     *
     * @param timedOut true when the QuizTimer thread auto-submitted at 00:00
     * @throws TimeExpiredException when timer_enabled is true and elapsed time exceeds quiz duration
     * @throws InvalidQuizException when the quiz is empty / has no answers
     * @throws DatabaseException    when the transaction fails (it is rolled back)
     */
    public Result submitAttempt(Quiz quiz, List<Question> questions, int participantId,
                                String participantName, List<Answer> answers,
                                long timeTakenSeconds, boolean timedOut)
            throws TimeExpiredException, InvalidQuizException, DatabaseException {
        return submitAttempt(quiz, questions, participantId, participantName,
                answers, timeTakenSeconds, timedOut, null);
    }

    /**
     * Strict token-protected attempt submission used by Web Servlets and Swing attempt workflows.
     * Never falls back to an un-tokenized submission when {@code submissionToken} is missing or invalid.
     */
    public Result submitTokenizedAttempt(Quiz quiz, List<Question> questions, int participantId,
                                         String participantName, List<Answer> answers,
                                         long timeTakenSeconds, boolean timedOut,
                                         String submissionToken)
            throws TimeExpiredException, InvalidQuizException, DatabaseException {
        String normalizedToken = parseValidTokenOrThrow(submissionToken);
        return submitWithIdempotencyToken(quiz, questions, participantId, participantName,
                answers, timeTakenSeconds, timedOut, normalizedToken);
    }

    /**
     * Idempotent quiz attempt submission shared by Swing GUI and internal callers.
     *
     * When a non-blank {@code submissionToken} is supplied (one generated per started
     * attempt), concurrent or repeated calls with the same token for the same
     * participant and quiz execute the transaction at most once and return the same
     * persisted {@link Result}. New legitimate attempts use a fresh token.
     */
    public Result submitAttempt(Quiz quiz, List<Question> questions, int participantId,
                                String participantName, List<Answer> answers,
                                long timeTakenSeconds, boolean timedOut,
                                String submissionToken)
            throws TimeExpiredException, InvalidQuizException, DatabaseException {

        if (submissionToken == null || submissionToken.isBlank() || quiz == null) {
            return executeSubmitAttempt(quiz, questions, participantId, participantName,
                    answers, timeTakenSeconds, timedOut);
        }
        return submitWithIdempotencyToken(quiz, questions, participantId, participantName,
                answers, timeTakenSeconds, timedOut, submissionToken.trim());
    }

    private Result submitWithIdempotencyToken(Quiz quiz, List<Question> questions, int participantId,
                                              String participantName, List<Answer> answers,
                                              long timeTakenSeconds, boolean timedOut,
                                              String normalizedToken)
            throws TimeExpiredException, InvalidQuizException, DatabaseException {
        if (quiz == null) {
            throw new InvalidQuizException("No quiz selected for submission.");
        }

        String idempotencyKey = buildIdempotencyKey(participantId, quiz.getId(), normalizedToken);
        CompletableFuture<Result> newFuture = new CompletableFuture<>();
        CompletableFuture<Result> existing = SUBMISSION_REGISTRY.putIfAbsent(idempotencyKey, newFuture);

        if (existing != null) {
            return awaitExistingSubmission(existing);
        }

        try {
            Result result = executeSubmitAttempt(quiz, questions, participantId, participantName,
                    answers, timeTakenSeconds, timedOut);
            newFuture.complete(result);
            COMPLETED_KEY_ORDER.add(idempotencyKey);
            while (SUBMISSION_REGISTRY.size() > MAX_TRACKED_SUBMISSIONS) {
                String oldest = COMPLETED_KEY_ORDER.poll();
                if (oldest == null) {
                    break;
                }
                if (!oldest.equals(idempotencyKey)) {
                    SUBMISSION_REGISTRY.remove(oldest);
                }
            }
            return result;
        } catch (TimeExpiredException | InvalidQuizException | DatabaseException | RuntimeException | Error e) {
            // Remove failed attempt so legitimate retries (e.g., TimeExpiredException fallback
            // or recovery after transient DB failure) can proceed with the same token.
            SUBMISSION_REGISTRY.remove(idempotencyKey, newFuture);
            newFuture.completeExceptionally(e);
            throw e;
        }
    }

    /** Checks whether a tokenized submission has already succeeded in this JVM. */
    public boolean isSubmissionCompleted(int participantId, int quizId, String submissionToken) {
        if (submissionToken == null || submissionToken.isBlank() || quizId <= 0) {
            return false;
        }
        CompletableFuture<Result> future = SUBMISSION_REGISTRY.get(
                buildIdempotencyKey(participantId, quizId, submissionToken.trim()));
        return future != null && future.isDone() && !future.isCompletedExceptionally();
    }

    /** Validates that a submission token is present and formatted as a UUID. */
    public static String parseValidTokenOrThrow(String rawToken) throws InvalidQuizException {
        if (rawToken == null || rawToken.isBlank()) {
            throw new InvalidQuizException("Missing quiz submission token.");
        }
        String trimmed = rawToken.trim();
        try {
            UUID.fromString(trimmed);
            return trimmed;
        } catch (IllegalArgumentException e) {
            throw new InvalidQuizException("Invalid quiz submission token.");
        }
    }

    private static String buildIdempotencyKey(int participantId, int quizId, String token) {
        return participantId + ":" + quizId + ":" + token;
    }

    private Result awaitExistingSubmission(CompletableFuture<Result> existing)
            throws TimeExpiredException, InvalidQuizException, DatabaseException {
        try {
            return existing.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DatabaseException("Interrupted while waiting for quiz submission to complete.", e);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof TimeExpiredException tee) {
                throw tee;
            }
            if (cause instanceof InvalidQuizException iqe) {
                throw iqe;
            }
            if (cause instanceof DatabaseException dbe) {
                throw dbe;
            }
            if (cause instanceof RuntimeException re) {
                throw re;
            }
            throw new DatabaseException("Quiz submission failed: "
                    + (cause != null ? cause.getMessage() : e.getMessage()), cause);
        }
    }

    private Result executeSubmitAttempt(Quiz quiz, List<Question> questions, int participantId,
                                        String participantName, List<Answer> answers,
                                        long timeTakenSeconds, boolean timedOut)
            throws TimeExpiredException, InvalidQuizException, DatabaseException {

        if (quiz == null) {
            throw new InvalidQuizException("No quiz selected for submission.");
        }
        if (questions == null || questions.isEmpty()) {
            throw new InvalidQuizException("This quiz has no questions and cannot be submitted.");
        }
        if (answers == null || answers.isEmpty()) {
            throw new InvalidQuizException("No answers were provided for this submission.");
        }

        boolean timerEnabled = settingsService.isTimerEnabled();
        long allowedSeconds = quiz.getDurationMinutes() * 60L;
        if (timerEnabled && timeTakenSeconds > allowedSeconds) {
            throw new TimeExpiredException("Time for quiz '" + quiz.getTitle() + "' has expired.", 0);
        }

        QuizAttempt attempt = new QuizAttempt(quiz.getId(), participantId);
        attempt.setQuizTitle(quiz.getTitle());
        attempt.setParticipantName(participantName);
        attempt.setSubmittedAt(LocalDateTime.now());
        attempt.setTimeTakenSeconds(Math.max(0L, timeTakenSeconds));
        attempt.setStatus(timerEnabled && timedOut ? AttemptStatus.AUTO_SUBMITTED : AttemptStatus.COMPLETED);
        attempt.setAnswers(answers);

        Result result = scoreService.calculateScore(quiz, questions, attempt);

        // TRANSACTION: attempt + answers + result are committed together
        attemptDAO.submitAttempt(attempt, answers, result);

        // SYNCHRONIZED: shared statistics may be updated by the EDT and the timer thread
        resultManager.saveResult(result);
        return result;
    }

    public boolean isTimerEnabled() {
        return settingsService.isTimerEnabled();
    }

    public double getPassPercentage() {
        return settingsService.getPassPercentage();
    }

    private List<Result> applyPassPercentage(List<Result> results) {
        if (results == null || results.isEmpty()) {
            return results;
        }
        double threshold = settingsService.getPassPercentage();
        for (Result result : results) {
            if (result != null) {
                result.setPassPercentage(threshold);
            }
        }
        return results;
    }

    public List<Result> getHistory(int participantId) throws DatabaseException {
        return applyPassPercentage(resultDAO.getResultsByParticipant(participantId));
    }

    /** Loads the stored answers of one attempt (used by the history detail view). */
    public List<Answer> getAnswersByAttempt(int attemptId) throws DatabaseException {
        return attemptDAO.getAnswersByAttempt(attemptId);
    }

    public List<Result> getResultsForCreator(int creatorId) throws DatabaseException {
        return applyPassPercentage(resultDAO.getResultsByCreator(creatorId));
    }

    public List<Result> getAllResults() throws DatabaseException {
        return applyPassPercentage(resultDAO.getAllResults());
    }

    public Result getResultById(int resultId) throws DatabaseException {
        if (resultId <= 0) {
            return null;
        }
        Result result = resultDAO.getResultById(resultId);
        if (result != null) {
            result.setPassPercentage(settingsService.getPassPercentage());
        }
        return result;
    }

    public Result getResultByAttempt(int attemptId) throws DatabaseException {
        Result result = resultDAO.getResultByAttempt(attemptId);
        if (result != null) {
            result.setPassPercentage(settingsService.getPassPercentage());
        }
        return result;
    }

    /** Human readable report (also used by the Servlets). */
    public String generateReport(Result result) {
        return scoreService.generateReport(result);
    }

    /** Creator / admin gives validated written feedback on one result. */
    public void addFeedback(Feedback feedback) throws InvalidQuizException, DatabaseException {
        if (feedback == null || feedback.getResultId() <= 0 || feedback.getQuizId() <= 0
                || feedback.getParticipantId() <= 0 || feedback.getCommentedBy() <= 0) {
            throw new InvalidQuizException("Valid result, quiz, participant, and author IDs are required for feedback.");
        }
        if (feedback.getComment() == null || feedback.getComment().trim().isEmpty()) {
            throw new InvalidQuizException("Feedback comment cannot be blank.");
        }
        Result existing = resultDAO.getResultById(feedback.getResultId());
        if (existing == null) {
            throw new InvalidQuizException("Assessment result #" + feedback.getResultId() + " was not found.");
        }
        if (existing.getQuizId() != feedback.getQuizId() || existing.getParticipantId() != feedback.getParticipantId()) {
            throw new InvalidQuizException("Feedback target does not match the selected assessment result.");
        }
        feedback.setComment(feedback.getComment().trim());
        feedbackDAO.addFeedback(feedback);
    }

    public void addFeedback(int resultId, int quizId, int participantId, int commentedBy, String comment)
            throws InvalidQuizException, DatabaseException {
        Feedback fb = new Feedback();
        fb.setResultId(resultId);
        fb.setQuizId(quizId);
        fb.setParticipantId(participantId);
        fb.setCommentedBy(commentedBy);
        fb.setComment(comment);
        addFeedback(fb);
    }

    public List<Feedback> getFeedbackForResult(int resultId) throws DatabaseException {
        return feedbackDAO.getFeedbackByResult(resultId);
    }

    public List<Feedback> getFeedbackByAuthor(int authorId) throws DatabaseException {
        return feedbackDAO.getFeedbackByAuthor(authorId);
    }
}

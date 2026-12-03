package com.quizplatform.service;

import com.quizplatform.dao.OptionDAO;
import com.quizplatform.dao.QuestionDAO;
import com.quizplatform.dao.QuizDAO;
import com.quizplatform.dao.impl.OptionDAOImpl;
import com.quizplatform.dao.impl.QuestionDAOImpl;
import com.quizplatform.dao.impl.QuizDAOImpl;
import com.quizplatform.exception.DatabaseException;
import com.quizplatform.exception.InvalidQuizException;
import com.quizplatform.exception.QuizNotFoundException;
import com.quizplatform.interfaces.QuizOperations;
import com.quizplatform.model.Option;
import com.quizplatform.model.Question;
import com.quizplatform.model.Quiz;
import com.quizplatform.model.QuizStatus;
import com.quizplatform.model.Role;
import com.quizplatform.model.User;
import com.quizplatform.repository.Repository;
import com.quizplatform.util.ValidationUtil;

import java.util.List;

/**
 * Business logic of the quiz lifecycle:
 * create -> add questions -> submit for approval -> admin approves/rejects.
 *
 * Enforces creator ownership, role authorization, and valid quiz status
 * transitions at the service layer.
 */
public class QuizService implements QuizOperations {

    private final QuizDAO quizDAO;
    private final QuestionDAO questionDAO;
    private final OptionDAO optionDAO;

    // Demonstrates Generics: Repository<Quiz> cache, shared by all methods
    private final Repository<Quiz> quizCache = new Repository<>();
    // Demonstrates Generics: Repository<Question> holding the loaded questions
    private final Repository<Question> questionCache = new Repository<>();

    public QuizService() {
        this(new QuizDAOImpl(), new QuestionDAOImpl(), new OptionDAOImpl());
    }

    public QuizService(QuizDAO quizDAO, QuestionDAO questionDAO, OptionDAO optionDAO) {
        this.quizDAO = quizDAO;
        this.questionDAO = questionDAO;
        this.optionDAO = optionDAO;
    }

    /** Creates a quiz owned strictly by the authenticated creator/admin user. */
    public Quiz createQuiz(Quiz quiz, int authenticatedCreatorId)
            throws InvalidQuizException, DatabaseException {
        return createQuiz(quiz, authenticatedCreatorId, Role.QUIZ_CREATOR);
    }

    /** Creates a quiz using the authenticated caller's identity as authoritative owner. */
    public Quiz createQuiz(Quiz quiz, int authenticatedUserId, Role actorRole)
            throws InvalidQuizException, DatabaseException {
        if (quiz == null) {
            throw new InvalidQuizException("Quiz data must not be empty.");
        }
        if (authenticatedUserId <= 0 || (actorRole != Role.QUIZ_CREATOR && actorRole != Role.ADMIN)) {
            throw new InvalidQuizException("Access denied: authenticated Quiz Creator or Admin account is required.");
        }
        quiz.setCreatedBy(authenticatedUserId);
        return createQuiz(quiz);
    }

    public Quiz createQuiz(Quiz quiz, User actor) throws InvalidQuizException, DatabaseException {
        if (actor == null) {
            throw new InvalidQuizException("Access denied: authenticated user is required.");
        }
        return createQuiz(quiz, actor.getId(), actor.getRole());
    }

    // Demonstrates INTERFACE IMPLEMENTATION
    @Override
    public Quiz createQuiz(Quiz quiz) throws InvalidQuizException, DatabaseException {
        validateQuizHeader(quiz);
        if (quiz.getCreatedBy() <= 0) {
            throw new InvalidQuizException("Quiz creator ID must be a valid authenticated user.");
        }
        quiz.setStatus(QuizStatus.DRAFT);
        if (quiz.getTotalMarks() <= 0) {
            quiz.setTotalMarks(0);   // computed later when questions are added
        }
        quizDAO.createQuiz(quiz);
        quizCache.add(quiz.getId(), quiz);
        return quiz;
    }

    /** Authorized quiz metadata update preserving existing owner, totalMarks, and status. */
    public Quiz updateQuiz(Quiz quiz, int actorId, Role actorRole)
            throws InvalidQuizException, QuizNotFoundException, DatabaseException {
        if (quiz == null || quiz.getId() <= 0) {
            throw new InvalidQuizException("Please select a quiz to update.");
        }
        Quiz existing = getQuizByIdOrThrow(quiz.getId());
        authorizeQuizMutation(existing, actorId, actorRole, "update");
        ensureQuizEditable(existing, actorRole, "update");
        validateQuizHeader(quiz);

        quiz.setCreatedBy(existing.getCreatedBy());
        quiz.setStatus(existing.getStatus());
        quiz.setTotalMarks(existing.getTotalMarks());
        quizDAO.updateQuiz(quiz);
        quizCache.update(quiz.getId(), quiz);
        return quiz;
    }

    public Quiz updateQuiz(Quiz quiz, User actor)
            throws InvalidQuizException, QuizNotFoundException, DatabaseException {
        if (actor == null) {
            throw new InvalidQuizException("Access denied: authenticated user is required.");
        }
        return updateQuiz(quiz, actor.getId(), actor.getRole());
    }

    @Override
    public Quiz updateQuiz(Quiz quiz) throws InvalidQuizException, DatabaseException {
        if (quiz == null || quiz.getId() <= 0) {
            throw new InvalidQuizException("Please select a quiz to update.");
        }
        validateQuizHeader(quiz);
        Quiz existing = quizDAO.getQuizById(quiz.getId());
        if (existing == null) {
            throw new InvalidQuizException("Quiz #" + quiz.getId() + " was not found.");
        }
        if (quiz.getCreatedBy() <= 0 || quiz.getCreatedBy() != existing.getCreatedBy()) {
            throw new InvalidQuizException("Access denied: you are not authorized to update Quiz #" + quiz.getId() + ".");
        }
        quiz.setStatus(existing.getStatus());
        quiz.setTotalMarks(existing.getTotalMarks());
        quizDAO.updateQuiz(quiz);
        quizCache.update(quiz.getId(), quiz);
        return quiz;
    }

    /** Authorized quiz deletion for owning creator or admin. */
    public void deleteQuiz(int quizId, int actorId, Role actorRole)
            throws InvalidQuizException, QuizNotFoundException, DatabaseException {
        Quiz existing = getQuizByIdOrThrow(quizId);
        authorizeQuizMutation(existing, actorId, actorRole, "delete");
        if (actorRole == Role.QUIZ_CREATOR) {
            ensureQuizEditable(existing, actorRole, "delete");
        }
        deleteQuiz(quizId);
    }

    public void deleteQuiz(int quizId, User actor)
            throws InvalidQuizException, QuizNotFoundException, DatabaseException {
        if (actor == null) {
            throw new InvalidQuizException("Access denied: authenticated user is required.");
        }
        deleteQuiz(quizId, actor.getId(), actor.getRole());
    }

    @Override
    public void deleteQuiz(int quizId) throws DatabaseException {
        questionDAO.deleteQuestionsByQuiz(quizId);   // child rows first (foreign keys)
        quizDAO.deleteQuiz(quizId);
        quizCache.delete(quizId);
    }

    private void authorizeQuizMutation(Quiz quiz, int actorId, Role actorRole, String action)
            throws InvalidQuizException {
        if (actorId <= 0 || actorRole == null) {
            throw new InvalidQuizException("Access denied: authenticated user is required to " + action + " a quiz.");
        }
        if (actorRole == Role.ADMIN) {
            return;
        }
        if (actorRole != Role.QUIZ_CREATOR || quiz.getCreatedBy() != actorId) {
            throw new InvalidQuizException(
                    "Access denied: you are not authorized to " + action + " Quiz #" + quiz.getId() + ".");
        }
    }

    /** Prevents editing submitted or approved/published quiz content without prior rejection. */
    private void ensureQuizEditable(Quiz quiz, Role actorRole, String action) throws InvalidQuizException {
        if (actorRole == Role.ADMIN) {
            return;
        }
        QuizStatus status = quiz.getStatus();
        if (status != QuizStatus.DRAFT && status != QuizStatus.REJECTED) {
            String statusLabel = status == null ? "Unknown" : status.getLabel();
            throw new InvalidQuizException(
                    "Cannot " + action + " Quiz #" + quiz.getId()
                            + " while its status is " + statusLabel
                            + ". Only Draft or Rejected quizzes can be modified.");
        }
    }

    /** Validates title / description / duration - throws a custom exception. */
    private void validateQuizHeader(Quiz quiz) throws InvalidQuizException {
        if (quiz == null) {
            throw new InvalidQuizException("Quiz data must not be empty.");
        }
        if (ValidationUtil.isBlank(quiz.getTitle())) {
            throw new InvalidQuizException("Quiz title is required.");
        }
        if (quiz.getTitle().trim().length() < 3) {
            throw new InvalidQuizException("Quiz title must contain at least 3 characters.");
        }
        if (ValidationUtil.isBlank(quiz.getDescription())) {
            throw new InvalidQuizException("Quiz description is required.");
        }
        // Demonstrates custom exception handling: invalid duration
        if (!ValidationUtil.isValidDuration(quiz.getDurationMinutes())) {
            throw new InvalidQuizException("Invalid quiz duration: " + quiz.getDurationMinutes()
                    + " minutes (allowed: 1 - 480).");
        }
    }

    /** Authorized question creation enforcing quiz ownership. */
    public Question addQuestion(Question question, int actorId, Role actorRole)
            throws InvalidQuizException, QuizNotFoundException, DatabaseException {
        if (question == null || question.getQuizId() <= 0) {
            throw new InvalidQuizException("Target quiz ID is required.");
        }
        Quiz quiz = getQuizByIdOrThrow(question.getQuizId());
        authorizeQuizMutation(quiz, actorId, actorRole, "add questions to");
        ensureQuizEditable(quiz, actorRole, "add questions to");
        return addQuestion(question);
    }

    public Question addQuestion(Question question, User actor)
            throws InvalidQuizException, QuizNotFoundException, DatabaseException {
        if (actor == null) {
            throw new InvalidQuizException("Access denied: authenticated user is required.");
        }
        return addQuestion(question, actor.getId(), actor.getRole());
    }

    /**
     * Adds a complete question (text + options + correct answer + marks).
     * Every validation failure raises InvalidQuizException with a clear message.
     */
    public Question addQuestion(Question question) throws InvalidQuizException, DatabaseException {
        validateQuestion(question);
        questionDAO.addQuestion(question);
        saveOptions(question);
        refreshTotalMarks(question.getQuizId());
        questionCache.add(question.getId(), question);
        return question;
    }

    /** Authorized question update enforcing both question-to-quiz integrity and quiz ownership. */
    public void updateQuestion(Question question, int actorId, Role actorRole)
            throws InvalidQuizException, QuizNotFoundException, DatabaseException {
        if (question == null || question.getId() <= 0 || question.getQuizId() <= 0) {
            throw new InvalidQuizException("Please select a valid question to update.");
        }
        Question existingQ = questionDAO.getQuestionById(question.getId());
        if (existingQ == null) {
            throw new InvalidQuizException("Question #" + question.getId() + " was not found.");
        }
        if (existingQ.getQuizId() != question.getQuizId()) {
            throw new InvalidQuizException(
                    "Access denied: question #" + question.getId() + " does not belong to Quiz #" + question.getQuizId() + ".");
        }
        Quiz quiz = getQuizByIdOrThrow(existingQ.getQuizId());
        authorizeQuizMutation(quiz, actorId, actorRole, "update questions in");
        ensureQuizEditable(quiz, actorRole, "update questions in");
        updateQuestion(question);
    }

    public void updateQuestion(Question question, User actor)
            throws InvalidQuizException, QuizNotFoundException, DatabaseException {
        if (actor == null) {
            throw new InvalidQuizException("Access denied: authenticated user is required.");
        }
        updateQuestion(question, actor.getId(), actor.getRole());
    }

    /** Replaces text/marks/options of an existing question. */
    public void updateQuestion(Question question) throws InvalidQuizException, DatabaseException {
        if (question == null || question.getId() <= 0) {
            throw new InvalidQuizException("Please select a question to update.");
        }
        validateQuestion(question);
        questionDAO.updateQuestion(question);
        // replace all options (simple and safe)
        optionDAO.deleteOptionsByQuestion(question.getId());
        saveOptions(question);
        refreshTotalMarks(question.getQuizId());
        questionCache.update(question.getId(), question);
    }

    /** Authorized question deletion enforcing question-to-quiz integrity and quiz ownership. */
    public void deleteQuestion(int questionId, int quizId, int actorId, Role actorRole)
            throws InvalidQuizException, QuizNotFoundException, DatabaseException {
        Question existingQ = questionDAO.getQuestionById(questionId);
        if (existingQ == null) {
            throw new InvalidQuizException("Question #" + questionId + " was not found.");
        }
        if (existingQ.getQuizId() != quizId) {
            throw new InvalidQuizException(
                    "Access denied: question #" + questionId + " does not belong to Quiz #" + quizId + ".");
        }
        Quiz quiz = getQuizByIdOrThrow(existingQ.getQuizId());
        authorizeQuizMutation(quiz, actorId, actorRole, "delete questions from");
        ensureQuizEditable(quiz, actorRole, "delete questions from");
        deleteQuestion(questionId, quizId);
    }

    public void deleteQuestion(int questionId, int quizId, User actor)
            throws InvalidQuizException, QuizNotFoundException, DatabaseException {
        if (actor == null) {
            throw new InvalidQuizException("Access denied: authenticated user is required.");
        }
        deleteQuestion(questionId, quizId, actor.getId(), actor.getRole());
    }

    public void deleteQuestion(int questionId, int quizId) throws DatabaseException {
        questionDAO.deleteQuestion(questionId);
        questionCache.delete(questionId);
        refreshTotalMarks(quizId);
    }

    private void saveOptions(Question question) throws DatabaseException {
        int order = 1;
        for (Option option : question.getOptions()) {
            option.setQuestionId(question.getId());
            option.setOptionOrder(order++);
            optionDAO.addOption(option);
        }
    }

    /** Validates question text / marks / options / correct answer. */
    private void validateQuestion(Question question) throws InvalidQuizException {
        if (question == null) {
            throw new InvalidQuizException("Question data must not be empty.");
        }
        if (ValidationUtil.isBlank(question.getText())) {
            throw new InvalidQuizException("Question text is required.");
        }
        if (!ValidationUtil.isValidMarks(question.getMarks())) {
            throw new InvalidQuizException("Question marks must be between 1 and 100.");
        }
        List<Option> options = question.getOptions();
        if (options == null || options.size() < 2) {
            throw new InvalidQuizException("A question needs at least 2 answer options.");
        }
        for (Option option : options) {
            if (ValidationUtil.isBlank(option.getOptionText())) {
                throw new InvalidQuizException("Answer options must not be empty.");
            }
        }
        long correctCount = options.stream().filter(Option::isCorrect).count();
        if (correctCount != 1) {
            throw new InvalidQuizException("Exactly one option must be marked as the correct answer.");
        }
    }

    /** Authorized approval submission validating ownership, status transition, and >= 1 question. */
    public void submitForApproval(int quizId, int actorId, Role actorRole)
            throws InvalidQuizException, QuizNotFoundException, DatabaseException {
        Quiz quiz = getQuizByIdOrThrow(quizId);
        authorizeQuizMutation(quiz, actorId, actorRole, "submit");
        validateAndPerformApprovalSubmission(quiz);
    }

    public void submitForApproval(int quizId, User actor)
            throws InvalidQuizException, QuizNotFoundException, DatabaseException {
        if (actor == null) {
            throw new InvalidQuizException("Access denied: authenticated user is required.");
        }
        submitForApproval(quizId, actor.getId(), actor.getRole());
    }

    /**
     * Creator sends the quiz to the admin - only allowed from DRAFT or REJECTED
     * and only when the quiz contains at least 1 question.
     */
    public void submitForApproval(int quizId)
            throws InvalidQuizException, QuizNotFoundException, DatabaseException {
        Quiz quiz = getQuizByIdOrThrow(quizId);
        validateAndPerformApprovalSubmission(quiz);
    }

    private void validateAndPerformApprovalSubmission(Quiz quiz)
            throws InvalidQuizException, DatabaseException {
        QuizStatus currentStatus = quiz.getStatus();
        if (currentStatus != QuizStatus.DRAFT && currentStatus != QuizStatus.REJECTED) {
            String statusLabel = currentStatus == null ? "Unknown" : currentStatus.getLabel();
            throw new InvalidQuizException(
                    "Only Draft or Rejected quizzes can be submitted for approval (current status: "
                            + statusLabel + ").");
        }
        int questionCount = questionDAO.countQuestionsByQuiz(quiz.getId());
        if (questionCount == 0) {
            throw new InvalidQuizException("Cannot submit: quiz '" + quiz.getTitle()
                    + "' has no questions. Add at least one question first.");
        }
        quiz.setStatus(QuizStatus.PENDING_APPROVAL);
        quizDAO.updateQuizStatus(quiz.getId(), QuizStatus.PENDING_APPROVAL.name());
        quizCache.update(quiz.getId(), quiz);
    }

    /** Role-checked admin approval preserving existing approval workflow. */
    public void approveQuiz(int quizId, Role actorRole)
            throws InvalidQuizException, DatabaseException {
        if (actorRole != Role.ADMIN) {
            throw new InvalidQuizException("Access denied: administrator role is required to approve quizzes.");
        }
        Quiz quiz = quizDAO.getQuizById(quizId);
        if (quiz == null) {
            throw new InvalidQuizException("Quiz #" + quizId + " was not found.");
        }
        int questionCount = questionDAO.countQuestionsByQuiz(quizId);
        if (questionCount == 0) {
            throw new InvalidQuizException(
                    "Cannot approve quiz '" + quiz.getTitle() + "' because it has no questions.");
        }
        approveQuiz(quizId);
    }

    /** Role-checked admin rejection preserving existing rejection workflow. */
    public void rejectQuiz(int quizId, Role actorRole)
            throws InvalidQuizException, DatabaseException {
        if (actorRole != Role.ADMIN) {
            throw new InvalidQuizException("Access denied: administrator role is required to reject quizzes.");
        }
        Quiz quiz = quizDAO.getQuizById(quizId);
        if (quiz == null) {
            throw new InvalidQuizException("Quiz #" + quizId + " was not found.");
        }
        rejectQuiz(quizId);
    }

    /** Admin approval - the quiz becomes visible for participants. */
    public void approveQuiz(int quizId) throws DatabaseException {
        quizDAO.updateQuizStatus(quizId, QuizStatus.APPROVED.name());
        refreshCache(quizId);
    }

    /** Admin rejection - the creator can edit and submit again. */
    public void rejectQuiz(int quizId) throws DatabaseException {
        quizDAO.updateQuizStatus(quizId, QuizStatus.REJECTED.name());
        refreshCache(quizId);
    }

    /** Recomputes quizzes.total_marks from all of its questions. */
    private void refreshTotalMarks(int quizId) throws DatabaseException {
        Quiz quiz = quizDAO.getQuizById(quizId);
        if (quiz == null) {
            return;
        }
        int total = questionDAO.getQuestionsByQuiz(quizId).stream().mapToInt(Question::getMarks).sum();
        quiz.setTotalMarks(total);
        quizDAO.updateQuiz(quiz);
        quizCache.update(quizId, quiz);
    }

    private void refreshCache(int quizId) {
        try {
            Quiz quiz = quizDAO.getQuizById(quizId);
            if (quiz != null) {
                quizCache.update(quizId, quiz);
            } else {
                quizCache.delete(quizId);
            }
        } catch (DatabaseException e) {
            System.err.println("[QuizService] cache refresh failed: " + e.getMessage());
        }
    }

    public Quiz getQuizByIdOrThrow(int quizId) throws QuizNotFoundException, DatabaseException {
        Quiz quiz = quizDAO.getQuizById(quizId);
        if (quiz == null) {
            // Demonstrates custom exception handling
            throw new QuizNotFoundException("Quiz #" + quizId + " was not found in the database.");
        }
        return quiz;
    }

    /** Loads questions WITH options after enforcing creator/admin ownership. */
    public List<Question> getQuestionsForAuthoring(int quizId, int actorId, Role actorRole)
            throws InvalidQuizException, QuizNotFoundException, DatabaseException {
        Quiz quiz = getQuizByIdOrThrow(quizId);
        authorizeQuizMutation(quiz, actorId, actorRole, "manage questions for");
        return getQuestionsForQuiz(quizId);
    }

    /** Loads all questions WITH their options - used when starting a quiz. */
    public List<Question> getQuestionsForQuiz(int quizId) throws DatabaseException {
        List<Question> questions = questionDAO.getQuestionsByQuiz(quizId);
        questionCache.clear();
        for (Question question : questions) {
            questionCache.add(question.getId(), question);
        }
        return questions;
    }

    /** Quiz header + questions + options in one object. */
    public Quiz getQuizWithQuestions(int quizId) throws QuizNotFoundException, DatabaseException {
        Quiz quiz = getQuizByIdOrThrow(quizId);
        quiz.setQuestions(getQuestionsForQuiz(quizId));
        return quiz;
    }

    public Quiz getQuizById(int quizId) throws DatabaseException {
        return quizDAO.getQuizById(quizId);
    }

    /** Demonstrates Repository<Quiz>: read-through cache lookup. */
    public Quiz getCachedQuiz(int quizId) {
        return quizCache.findById(quizId);
    }

    public List<Quiz> getAllQuizzes() throws DatabaseException {
        return refresh(quizDAO.getAllQuizzes());
    }

    /** Only APPROVED quizzes are offered to participants. */
    public List<Quiz> getApprovedQuizzes() throws DatabaseException {
        return refresh(quizDAO.getApprovedQuizzes());
    }

    public List<Quiz> getQuizzesByCreator(int creatorId) throws DatabaseException {
        return refresh(quizDAO.getQuizzesByCreator(creatorId));
    }

    public List<Quiz> getQuizzesByStatus(String status) throws DatabaseException {
        return refresh(quizDAO.getQuizzesByStatus(status));
    }

    private List<Quiz> refresh(List<Quiz> quizzes) {
        for (Quiz quiz : quizzes) {
            quizCache.add(quiz.getId(), quiz);
        }
        return quizzes;
    }

    public int countAllQuizzes() throws DatabaseException {
        return quizDAO.countAllQuizzes();
    }

    public int countQuizzesByStatus(String status) throws DatabaseException {
        return quizDAO.countQuizzesByStatus(status);
    }

    public int countQuestionsByQuiz(int quizId) throws DatabaseException {
        return questionDAO.countQuestionsByQuiz(quizId);
    }

    public int getQuestionCacheSize() {
        return questionCache.count();
    }
}

package com.quizplatform.gui;

import com.quizplatform.exception.DatabaseException;
import com.quizplatform.model.Participant;
import com.quizplatform.model.Result;
import com.quizplatform.service.ResultService;
import com.quizplatform.service.SystemSettingsService;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Scholar Studio participant performance analytics view:
 *  - Real KPI summary (attempts, average %, best %, pass rate)
 *  - Chronological Score Progression chart handling 0, 1, and multiple attempts honestly
 *  - Factual summary insights computed solely from stored Result records
 */
public class PerformancePanel extends JPanel {

    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("dd MMM");
    private static final int MAX_CHART_POINTS = 10;

    private final int participantId;
    private final ResultService resultService = new ResultService();

    // ---- KPI Labels ----
    private final JLabel attemptsValue = statLabel();
    private final JLabel averageValue = statLabel();
    private final JLabel bestValue = statLabel();
    private final JLabel passRateValue = statLabel();
    private final JLabel passRateSub = new JLabel("Quizzes >= 60%");

    // ---- Trend Chart Container ----
    private final CardLayout chartCardLayout = new CardLayout();
    private final JPanel chartCardContainer = new JPanel(chartCardLayout);
    private final JLabel chartSubtitleLabel = new JLabel("Chronological percentage trajectory across evaluations");
    private final ScoreTrendCanvas trendCanvas = new ScoreTrendCanvas();

    // ---- Factual Insights Labels ----
    private final JLabel insightLatestValue = new JLabel("-");
    private final JLabel insightBestQuizValue = new JLabel("-");
    private final JLabel insightAccuracyValue = new JLabel("-");
    private final JLabel insightPaceValue = new JLabel("-");
    private final JLabel insightDeltaNote = new JLabel("Complete evaluations to track score progression.");

    public PerformancePanel(Participant participant) {
        this.participantId = participant.getId();
        setLayout(new BorderLayout(0, UIUtil.SPACE_SM));
        setBackground(UIUtil.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        add(buildHeaderSurface(), BorderLayout.NORTH);
        add(buildAnalyticsWorkspace(), BorderLayout.CENTER);

        refresh();
    }

    private JPanel buildHeaderSurface() {
        JButton refreshBtn = UIUtil.withIcon(
                UIUtil.secondaryButton("Refresh Metrics"), UIUtil.IconType.REFRESH, 14, UIUtil.TEXT);
        refreshBtn.addActionListener(e -> refresh());

        return UIUtil.sectionSurface(
                "01",
                "Academic Performance Summary",
                "Aggregated evaluation statistics and score trends derived from your recorded attempts",
                UIUtil.ACCENT,
                refreshBtn);
    }

    private JPanel buildAnalyticsWorkspace() {
        JPanel workspace = new JPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        workspace.setBackground(UIUtil.BACKGROUND);

        workspace.add(buildKpiRow(), BorderLayout.NORTH);
        workspace.add(buildLowerSplit(), BorderLayout.CENTER);
        return workspace;
    }

    private JPanel buildKpiRow() {
        JPanel grid = new JPanel(new GridLayout(1, 4, UIUtil.SPACE_MD, 0));
        grid.setOpaque(false);

        grid.add(UIUtil.metricCard("TOTAL ATTEMPTS", attemptsValue, "Completed submissions", UIUtil.PRIMARY, UIUtil.IconType.HISTORY));
        grid.add(UIUtil.metricCard("AVERAGE SCORE", averageValue, "Mean percentage", UIUtil.ACCENT, UIUtil.IconType.ANALYTICS));
        grid.add(UIUtil.metricCard("BEST SCORE", bestValue, "Highest percentage", UIUtil.SUCCESS, UIUtil.IconType.SPARK));
        grid.add(buildKpiCard("PASS RATE", passRateValue, passRateSub, UIUtil.WARNING));

        return grid;
    }

    private JPanel buildKpiCard(String caption, JLabel valueLabel, JLabel subLabel, Color accentColor) {
        UIUtil.RoundedCardPanel card = new UIUtil.RoundedCardPanel(new BorderLayout(0, 2));
        card.setAccent(accentColor, UIUtil.AccentPosition.TOP);
        card.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD + 2, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG));

        JLabel cap = UIUtil.kickerLabel(caption, UIUtil.TEXT_SECONDARY);
        subLabel.setFont(UIUtil.smallFont());
        subLabel.setForeground(UIUtil.TEXT_SECONDARY);

        card.add(cap, BorderLayout.NORTH);
        card.add(valueLabel, BorderLayout.CENTER);
        card.add(subLabel, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildLowerSplit() {
        JPanel split = new JPanel(new GridBagLayout());
        split.setBackground(UIUtil.BACKGROUND);

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridy = 0;
        gc.fill = GridBagConstraints.BOTH;
        gc.weighty = 1.0;

        // Left: Score Progression Chart Card (62%)
        gc.gridx = 0;
        gc.weightx = 0.62;
        gc.insets = new Insets(0, 0, 0, UIUtil.SPACE_MD);
        split.add(buildTrendSection(), gc);

        // Right: Flat Factual Insights Surface (38%)
        gc.gridx = 1;
        gc.weightx = 0.38;
        gc.insets = new Insets(0, 0, 0, 0);
        split.add(buildInsightsSection(), gc);

        return split;
    }

    private JPanel buildTrendSection() {
        UIUtil.RoundedCardPanel card = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        card.setMinimumSize(new Dimension(0, 0));
        card.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG));

        JPanel hdr = new JPanel(new BorderLayout(0, 2));
        hdr.setOpaque(false);
        hdr.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UIUtil.BORDER),
                BorderFactory.createEmptyBorder(0, 0, UIUtil.SPACE_SM, 0)));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, UIUtil.SPACE_SM, 0));
        left.setOpaque(false);
        left.add(UIUtil.badge("02", UIUtil.WARNING_LIGHT, UIUtil.WARNING_TEXT));
        JLabel title = new JLabel("Score Progression");
        title.setFont(UIUtil.subTitleFont());
        title.setForeground(UIUtil.TEXT);
        left.add(title);

        chartSubtitleLabel.setFont(UIUtil.smallFont());
        chartSubtitleLabel.setForeground(UIUtil.TEXT_SECONDARY);
        chartSubtitleLabel.setBorder(BorderFactory.createEmptyBorder(2, 4, 0, 0));

        hdr.add(left, BorderLayout.NORTH);
        hdr.add(chartSubtitleLabel, BorderLayout.SOUTH);
        card.add(hdr, BorderLayout.NORTH);

        JPanel emptyView = UIUtil.emptyState(
                UIUtil.vectorIcon(UIUtil.IconType.ANALYTICS, 28, UIUtil.TEXT_SUBTLE),
                "No performance trend available",
                "Complete at least one quiz to display scores against the 60% threshold.");

        chartCardContainer.setOpaque(false);
        chartCardContainer.add(emptyView, "empty");
        chartCardContainer.add(trendCanvas, "chart");
        chartCardLayout.show(chartCardContainer, "empty");

        card.add(chartCardContainer, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildInsightsSection() {
        UIUtil.RoundedCardPanel section = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_XS));
        section.setCardBackground(UIUtil.SURFACE_ELEVATED);
        section.setMinimumSize(new Dimension(0, 0));
        section.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_SM, UIUtil.SPACE_LG, UIUtil.SPACE_SM, UIUtil.SPACE_LG));

        section.add(UIUtil.numberedSectionHeader(
                "03",
                "Attempt Breakdown",
                "Metrics from recorded history",
                null), BorderLayout.NORTH);

        JPanel rows = new JPanel(new GridBagLayout());
        rows.setBackground(UIUtil.SURFACE_ELEVATED);
        GridBagConstraints rc = new GridBagConstraints();
        rc.gridx = 0;
        rc.weightx = 1.0;
        rc.fill = GridBagConstraints.HORIZONTAL;
        rc.anchor = GridBagConstraints.NORTHWEST;

        rc.gridy = 0;
        rc.insets = new Insets(0, 0, 2, 0);
        rows.add(buildInsightRow("LATEST EVALUATION", insightLatestValue, true), rc);

        rc.gridy = 1;
        rc.insets = new Insets(0, 0, 2, 0);
        rows.add(buildInsightRow("TOP SCORING QUIZ", insightBestQuizValue, true), rc);

        rc.gridy = 2;
        rc.insets = new Insets(0, 0, 2, 0);
        rows.add(buildInsightRow("OVERALL QUESTION ACCURACY", insightAccuracyValue, true), rc);

        rc.gridy = 3;
        rc.insets = new Insets(0, 0, 4, 0);
        rows.add(buildInsightRow("AVERAGE COMPLETION PACE", insightPaceValue, false), rc);

        insightDeltaNote.setFont(UIUtil.smallFont());
        insightDeltaNote.setForeground(UIUtil.TEXT_MUTED);
        insightDeltaNote.setMinimumSize(new Dimension(0, 16));
        rc.gridy = 4;
        rc.insets = new Insets(2, 0, 0, 0);
        rows.add(insightDeltaNote, rc);

        JPanel northWrap = new JPanel(new BorderLayout());
        northWrap.setBackground(UIUtil.SURFACE_ELEVATED);
        northWrap.add(rows, BorderLayout.NORTH);

        section.add(northWrap, BorderLayout.CENTER);
        return section;
    }

    private JPanel buildInsightRow(String caption, JLabel valueLabel, boolean divider) {
        JPanel row = new JPanel(new BorderLayout(0, 2));
        row.setBackground(UIUtil.SURFACE_ELEVATED);
        row.setBorder(divider
                ? BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, UIUtil.BORDER),
                        BorderFactory.createEmptyBorder(0, 0, UIUtil.SPACE_XS, 0))
                : BorderFactory.createEmptyBorder(0, 0, 0, 0));

        JLabel cap = new JLabel(caption);
        cap.setFont(new Font("Segoe UI", Font.BOLD, 10));
        cap.setForeground(UIUtil.TEXT_MUTED);

        valueLabel.setFont(UIUtil.labelFont());
        valueLabel.setForeground(UIUtil.TEXT);
        valueLabel.setMinimumSize(new Dimension(0, 18));

        row.add(cap, BorderLayout.NORTH);
        row.add(valueLabel, BorderLayout.CENTER);
        return row;
    }

    private static JLabel statLabel() {
        JLabel label = new JLabel("-", SwingConstants.LEFT);
        label.setFont(UIUtil.kpiFont());
        label.setForeground(UIUtil.TEXT);
        return label;
    }

    private static JButton withVectorIcon(JButton button, UIUtil.IconType iconType, int size, Color iconColor) {
        Icon icon = UIUtil.vectorIcon(iconType, size, iconColor);
        button.setIcon(icon);
        button.setIconTextGap(8);
        Dimension pref = button.getPreferredSize();
        Dimension adjusted = new Dimension(pref.width + size + 4, pref.height);
        button.setPreferredSize(adjusted);
        button.setMinimumSize(adjusted);
        return button;
    }

    /** Recomputes metrics, trend chart, and factual summaries from stored results. */
    public void refresh() {
        try {
            double passThreshold = resultService.getPassPercentage();
            String passPctText = SystemSettingsService.formatPercentage(passThreshold) + "%";
            List<Result> results = resultService.getHistory(participantId);
            int total = results.size();
            double average = results.stream().mapToDouble(Result::getPercentage).average().orElse(0);
            double best = results.stream().mapToDouble(Result::getPercentage).max().orElse(0);
            long passed = results.stream().filter(r -> r.isPassed(passThreshold)).count();
            double passRate = total == 0 ? 0.0 : (passed * 100.0) / total;

            attemptsValue.setText(String.valueOf(total));
            averageValue.setText(String.format("%.1f%%", average));
            bestValue.setText(String.format("%.1f%%", best));
            passRateValue.setText(String.format("%.1f%%", passRate));
            passRateSub.setText(passed + " of " + total + " passed (>= " + passPctText + ")");

            updateTrendChart(results, passThreshold);
            updateFactualInsights(results, total);
        } catch (DatabaseException e) {
            attemptsValue.setText("!");
            UIUtil.error(this, "Could not load performance data:\n" + e.getMessage());
        }
    }

    private void updateTrendChart(List<Result> descResults, double passThreshold) {
        if (descResults == null || descResults.isEmpty()) {
            chartSubtitleLabel.setText("Complete evaluations to track scores against the "
                    + SystemSettingsService.formatPercentage(passThreshold) + "% pass benchmark");
            chartCardLayout.show(chartCardContainer, "empty");
            return;
        }

        // Convert descending query result into chronological oldest -> newest (capped at latest MAX_CHART_POINTS)
        int limit = Math.min(MAX_CHART_POINTS, descResults.size());
        List<Result> chronological = new ArrayList<>(limit);
        for (int i = limit - 1; i >= 0; i--) {
            chronological.add(descResults.get(i));
        }

        if (chronological.size() == 1) {
            chartSubtitleLabel.setText("Single attempt recorded — complete a second quiz to plot a score trend");
        } else if (descResults.size() > MAX_CHART_POINTS) {
            chartSubtitleLabel.setText("Chronological score progression (latest " + MAX_CHART_POINTS + " of " + descResults.size() + " attempts)");
        } else {
            chartSubtitleLabel.setText("Chronological score progression across all " + descResults.size() + " attempts");
        }

        trendCanvas.setChronologicalResults(chronological, passThreshold);
        chartCardLayout.show(chartCardContainer, "chart");
    }

    private void updateFactualInsights(List<Result> descResults, int total) {
        if (descResults == null || descResults.isEmpty()) {
            insightLatestValue.setText("No attempts recorded");
            insightLatestValue.setForeground(UIUtil.TEXT_MUTED);
            insightBestQuizValue.setText("-");
            insightBestQuizValue.setForeground(UIUtil.TEXT_MUTED);
            insightAccuracyValue.setText("-");
            insightAccuracyValue.setForeground(UIUtil.TEXT_MUTED);
            insightPaceValue.setText("-");
            insightPaceValue.setForeground(UIUtil.TEXT_MUTED);
            insightDeltaNote.setText("Complete a quiz to view accuracy and pace summaries.");
            return;
        }

        Result latest = descResults.get(0);
        insightLatestValue.setText(safeTitle(latest) + " (" + String.format("%.1f%%", latest.getPercentage()) + ")");
        insightLatestValue.setForeground(latest.isPassed() ? UIUtil.SUCCESS_TEXT : UIUtil.DANGER_TEXT);

        Result bestResult = latest;
        int totalCorrect = 0;
        int totalQuestions = 0;
        long totalSeconds = 0;
        for (Result r : descResults) {
            if (r.getPercentage() > bestResult.getPercentage()) {
                bestResult = r;
            }
            totalCorrect += r.getCorrectAnswers();
            totalQuestions += r.getTotalQuestions();
            totalSeconds += Math.max(0, r.getTimeTakenSeconds());
        }

        insightBestQuizValue.setText(safeTitle(bestResult) + " (" + String.format("%.1f%%", bestResult.getPercentage()) + ")");
        insightBestQuizValue.setForeground(UIUtil.TEXT);

        if (totalQuestions > 0) {
            double accPct = (totalCorrect * 100.0) / totalQuestions;
            insightAccuracyValue.setText(totalCorrect + " / " + totalQuestions + " (" + String.format("%.1f%%", accPct) + ")");
        } else {
            insightAccuracyValue.setText("0 / 0");
        }
        insightAccuracyValue.setForeground(UIUtil.TEXT);

        long avgSecs = Math.round((double) totalSeconds / total);
        insightPaceValue.setText(String.format("%02d:%02d avg per quiz", avgSecs / 60, avgSecs % 60));
        insightPaceValue.setForeground(UIUtil.TEXT);

        if (total == 1) {
            insightDeltaNote.setText("Complete a 2nd quiz to compare progression.");
        } else {
            Result previous = descResults.get(1);
            double diff = latest.getPercentage() - previous.getPercentage();
            String sign = diff >= 0 ? "+" : "";
            insightDeltaNote.setText("Latest vs previous: " + sign + String.format("%.1f pts", diff));
        }
    }

    private static String safeTitle(Result result) {
        return (result.getQuizTitle() != null && !result.getQuizTitle().isBlank())
                ? result.getQuizTitle()
                : ("Quiz #" + result.getQuizId());
    }

    /**
     * Custom Graphics2D chronological score chart.
     * Plots 0-100% axes, dashed 60% passing line, semantic pass/fail markers,
     * and connects points into a trend line ONLY when >= 2 attempts exist.
     */
    private static final class ScoreTrendCanvas extends JPanel {

        private List<Result> chronological = Collections.emptyList();
        private double passThreshold = SystemSettingsService.DEFAULT_PASS_PERCENTAGE;

        private ScoreTrendCanvas() {
            setBackground(UIUtil.SURFACE);
            setOpaque(true);
        }

        private void setChronologicalResults(List<Result> results, double passThreshold) {
            this.chronological = results != null ? results : Collections.emptyList();
            this.passThreshold = passThreshold;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (chronological.isEmpty()) {
                return;
            }

            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                int width = getWidth();
                int height = getHeight();
                int padLeft = 44;
                int padRight = 24;
                int padTop = 22;
                int padBottom = 38;

                int plotW = Math.max(80, width - padLeft - padRight);
                int plotH = Math.max(60, height - padTop - padBottom);
                int bottomY = padTop + plotH;

                g2.setFont(new Font("Segoe UI", Font.PLAIN, 11));
                FontMetrics fm = g2.getFontMetrics();

                // Horizontal gridlines + percentage ticks (0, 25, 50, 75, 100)
                int[] ticks = {0, 25, 50, 75, 100};
                for (int pct : ticks) {
                    int y = bottomY - (int) Math.round((pct / 100.0) * plotH);
                    g2.setColor(UIUtil.BORDER);
                    g2.drawLine(padLeft, y, padLeft + plotW, y);

                    String label = pct + "%";
                    g2.setColor(UIUtil.TEXT_MUTED);
                    g2.drawString(label, padLeft - fm.stringWidth(label) - 8, y + fm.getAscent() / 2 - 1);
                }

                // Dynamic Pass Threshold reference line
                int passY = bottomY - (int) Math.round((passThreshold / 100.0) * plotH);
                Stroke oldStroke = g2.getStroke();
                g2.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                        10.0f, new float[]{5.0f, 4.0f}, 0.0f));
                g2.setColor(UIUtil.WARNING);
                g2.drawLine(padLeft, passY, padLeft + plotW, passY);
                g2.setStroke(oldStroke);

                g2.setFont(new Font("Segoe UI", Font.BOLD, 10));
                g2.setColor(UIUtil.WARNING_TEXT);
                String passLineLabel = SystemSettingsService.formatPercentage(passThreshold) + "% PASS";
                g2.drawString(passLineLabel, padLeft + plotW - g2.getFontMetrics().stringWidth(passLineLabel) - 4, passY - 4);

                int count = chronological.size();
                int[] xs = new int[count];
                int[] ys = new int[count];

                for (int i = 0; i < count; i++) {
                    Result r = chronological.get(i);
                    double clampedPct = Math.max(0.0, Math.min(100.0, r.getPercentage()));
                    xs[i] = count == 1
                            ? padLeft + plotW / 2
                            : padLeft + (int) Math.round((i * (double) plotW) / (count - 1));
                    ys[i] = bottomY - (int) Math.round((clampedPct / 100.0) * plotH);
                }

                // Draw area + line ONLY when >= 2 points exist (never imply trend from 1 attempt)
                if (count >= 2) {
                    GeneralPath area = new GeneralPath();
                    area.moveTo(xs[0], bottomY);
                    for (int i = 0; i < count; i++) {
                        area.lineTo(xs[i], ys[i]);
                    }
                    area.lineTo(xs[count - 1], bottomY);
                    area.closePath();
                    g2.setColor(new Color(0x25, 0x63, 0xEB, 26));
                    g2.fill(area);

                    g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.setColor(UIUtil.ACCENT);
                    for (int i = 0; i < count - 1; i++) {
                        g2.drawLine(xs[i], ys[i], xs[i + 1], ys[i + 1]);
                    }
                    g2.setStroke(oldStroke);
                } else {
                    // Single point indicator guide stem to baseline without trend line
                    g2.setColor(UIUtil.BORDER_STRONG);
                    g2.drawLine(xs[0], ys[0], xs[0], bottomY);
                    g2.setFont(new Font("Segoe UI", Font.PLAIN, 11));
                    g2.setColor(UIUtil.TEXT_MUTED);
                    String note = "Single attempt recorded";
                    g2.drawString(note, padLeft + 6, padTop + 12);
                }

                // Draw semantic data points, score labels, and date ticks
                g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
                FontMetrics valFm = g2.getFontMetrics();
                Font axisFont = new Font("Segoe UI", Font.PLAIN, 10);
                FontMetrics axisFm = g2.getFontMetrics(axisFont);

                int minLabelSpacing = count > 6 ? 2 : 1;
                for (int i = 0; i < count; i++) {
                    Result r = chronological.get(i);
                    boolean passed = r.isPassed(passThreshold);
                    Color nodeColor = passed ? UIUtil.SUCCESS : UIUtil.DANGER;

                    // Point dot with white halo
                    g2.setColor(UIUtil.SURFACE);
                    g2.fill(new Ellipse2D.Double(xs[i] - 6, ys[i] - 6, 12, 12));
                    g2.setColor(nodeColor);
                    g2.fill(new Ellipse2D.Double(xs[i] - 4.5, ys[i] - 4.5, 9, 9));

                    // Percentage label placed cleanly with subtle backing so line segments never obscure text
                    g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
                    String valText = String.format("%.1f%%", r.getPercentage());
                    int valW = valFm.stringWidth(valText);
                    int tx = Math.max(padLeft, Math.min(padLeft + plotW - valW, xs[i] - valW / 2));
                    int ty = ys[i] < padTop + 18 ? ys[i] + 19 : ys[i] - 9;
                    g2.setColor(new Color(255, 255, 255, 215));
                    g2.fillRoundRect(tx - 2, ty - valFm.getAscent(), valW + 4, valFm.getHeight(), 4, 4);
                    g2.setColor(UIUtil.TEXT);
                    g2.drawString(valText, tx, ty);

                    // X-axis date / sequence tick
                    if (i % minLabelSpacing == 0 || i == count - 1) {
                        g2.setFont(axisFont);
                        String xLbl = r.getSubmittedAt() != null
                                ? SHORT_DATE.format(r.getSubmittedAt())
                                : ("#" + r.getId());
                        int xPos = Math.max(padLeft, Math.min(padLeft + plotW - axisFm.stringWidth(xLbl),
                                xs[i] - axisFm.stringWidth(xLbl) / 2));
                        g2.setColor(UIUtil.TEXT_MUTED);
                        g2.drawString(xLbl, xPos, bottomY + 16);
                    }
                }
            } finally {
                g2.dispose();
            }
        }
    }
}

package com.kmg.cbt;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.IOException;
import java.io.InputStream;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;

public class CbtApplication {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
            }

            CbtFrame frame = new CbtFrame();
            frame.setVisible(true);
        });
    }

    private static class CbtFrame extends JFrame {
        private static final Color COLOR_CURRENT = new Color(255, 204, 120);
        private static final Color COLOR_ANSWERED = new Color(196, 230, 255);
        private static final Color COLOR_MARKED = new Color(255, 241, 184);
        private static final Color COLOR_UNANSWERED = Color.WHITE;
        private static final Color COLOR_HEADER_BG = new Color(33, 42, 57);
        private static final String[] SUBJECT_NAMES = {
            "소프트웨어 설계",
            "소프트웨어 개발",
            "데이터베이스 구축",
            "프로그래밍 언어 활용",
            "정보시스템 구축관리"
        };

        private final ExamRepository repository;
        private final List<ExamSummary> examSummaries;

        private final CardLayout cardLayout;
        private final JPanel rootCards;

        private JComboBox<ExamSummary> examComboBox;

        private JLabel titleLabel;
        private JLabel timerLabel;
        private JLabel answeredLabel;
        private JLabel questionNoLabel;
        private JTextArea questionArea;
        private JButton markToggleButton;
        private final JRadioButton[] optionButtons = new JRadioButton[4];
        private ButtonGroup optionGroup;
        private JPanel navigatorPanel;
        private JButton[] navigatorButtons;

        private ExamPaper currentExam;
        private int currentIndex;
        private int[] selectedAnswers;
        private boolean[] reviewFlags;
        private Timer countdownTimer;
        private long endTimeMillis;
        private boolean updatingSelection;

        CbtFrame() {
            this.repository = new ExamRepository();
            this.examSummaries = repository.loadExamSummaries();

            if (examSummaries.isEmpty()) {
                throw new IllegalStateException("시험 데이터(exams/index.json)가 없습니다.");
            }

            setTitle("정보처리기사 CBT 연습");
            setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            setMinimumSize(new Dimension(1280, 860));
            setLocationRelativeTo(null);

            cardLayout = new CardLayout();
            rootCards = new JPanel(cardLayout);
            rootCards.add(buildSelectionPanel(), "selection");
            rootCards.add(buildExamPanel(), "exam");
            add(rootCards, BorderLayout.CENTER);

            cardLayout.show(rootCards, "selection");
        }

        private JPanel buildSelectionPanel() {
            JPanel panel = new JPanel(new BorderLayout());
            panel.setBorder(BorderFactory.createEmptyBorder(48, 56, 48, 56));

            JLabel heading = new JLabel("정보처리기사 필기 CBT 연습");
            heading.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 34));

            JLabel sub = new JLabel("2024년 1·2·3회 기출 100문항을 실제 시험 흐름처럼 연습할 수 있습니다.");
            sub.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 17));

            JPanel top = new JPanel();
            top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
            heading.setAlignmentX(Component.LEFT_ALIGNMENT);
            sub.setAlignmentX(Component.LEFT_ALIGNMENT);
            top.add(heading);
            top.add(Box.createVerticalStrut(8));
            top.add(sub);

            JPanel center = new JPanel(new GridLayout(4, 1, 0, 14));
            center.setBorder(BorderFactory.createTitledBorder("시험 선택"));

            examComboBox = new JComboBox<>(examSummaries.toArray(new ExamSummary[0]));
            examComboBox.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 18));

            JLabel info1 = new JLabel("- 문항 수: 100문항");
            JLabel info2 = new JLabel("- 제한 시간: 150분");
            JLabel info3 = new JLabel("- 제출 시 자동 채점 및 점수 계산");
            info1.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
            info2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
            info3.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));

            center.add(examComboBox);
            center.add(info1);
            center.add(info2);
            center.add(info3);

            JButton startBtn = new JButton("시험 시작");
            startBtn.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));
            startBtn.addActionListener(e -> onStartExam());

            JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
            bottom.add(startBtn);

            panel.add(top, BorderLayout.NORTH);
            panel.add(center, BorderLayout.CENTER);
            panel.add(bottom, BorderLayout.SOUTH);
            return panel;
        }

        private JPanel buildExamPanel() {
            JPanel panel = new JPanel(new BorderLayout(10, 10));
            panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

            JPanel header = new JPanel(new BorderLayout(10, 10));
            header.setBackground(COLOR_HEADER_BG);
            header.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));

            titleLabel = new JLabel("-");
            titleLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 22));
            titleLabel.setForeground(Color.WHITE);

            JPanel headerRight = new JPanel(new GridLayout(2, 1, 0, 4));
            headerRight.setOpaque(false);

            answeredLabel = new JLabel("응답 0/100 | 검토표시 0");
            answeredLabel.setHorizontalAlignment(JLabel.RIGHT);
            answeredLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
            answeredLabel.setForeground(new Color(205, 222, 246));

            timerLabel = new JLabel("남은 시간 150:00");
            timerLabel.setHorizontalAlignment(JLabel.RIGHT);
            timerLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
            timerLabel.setForeground(Color.WHITE);

            headerRight.add(answeredLabel);
            headerRight.add(timerLabel);
            header.add(titleLabel, BorderLayout.WEST);
            header.add(headerRight, BorderLayout.EAST);

            JPanel questionPanel = new JPanel(new BorderLayout(8, 8));
            questionPanel.setBorder(
                BorderFactory.createCompoundBorder(
                    BorderFactory.createTitledBorder("문제"),
                    BorderFactory.createEmptyBorder(8, 10, 10, 10)
                )
            );

            questionNoLabel = new JLabel("문항");
            questionNoLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));

            questionArea = new JTextArea();
            questionArea.setEditable(false);
            questionArea.setWrapStyleWord(true);
            questionArea.setLineWrap(true);
            questionArea.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 20));
            questionArea.setBackground(new Color(248, 250, 252));
            questionArea.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

            JScrollPane questionScroll = new JScrollPane(questionArea);
            questionScroll.setPreferredSize(new Dimension(700, 220));

            JPanel optionPanel = new JPanel(new GridLayout(4, 1, 0, 8));
            optionPanel.setBorder(BorderFactory.createTitledBorder("보기 선택"));
            optionGroup = new ButtonGroup();

            for (int i = 0; i < 4; i++) {
                JRadioButton button = new JRadioButton();
                button.setOpaque(true);
                button.setBackground(Color.WHITE);
                button.setFocusPainted(false);
                button.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 18));
                button.setBorder(
                    BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(214, 214, 214)),
                        BorderFactory.createEmptyBorder(10, 12, 10, 12)
                    )
                );
                int option = i + 1;
                button.addActionListener(e -> {
                    if (!updatingSelection && currentExam != null) {
                        selectedAnswers[currentIndex] = option;
                        updateNavigatorStyles();
                    }
                });
                optionGroup.add(button);
                optionButtons[i] = button;
                optionPanel.add(button);
            }

            JPanel solveControls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            JButton prevBtn = new JButton("이전 문제");
            JButton nextBtn = new JButton("다음 문제");
            JButton clearBtn = new JButton("현재 답안 지우기");
            markToggleButton = new JButton("검토표시");
            prevBtn.addActionListener(e -> moveQuestion(-1));
            nextBtn.addActionListener(e -> moveQuestion(1));
            clearBtn.addActionListener(e -> clearCurrentAnswer());
            markToggleButton.addActionListener(e -> toggleMarkCurrentQuestion());
            solveControls.add(prevBtn);
            solveControls.add(nextBtn);
            solveControls.add(clearBtn);
            solveControls.add(markToggleButton);

            JPanel questionBottom = new JPanel(new BorderLayout(0, 8));
            questionBottom.add(optionPanel, BorderLayout.CENTER);
            questionBottom.add(solveControls, BorderLayout.SOUTH);

            questionPanel.add(questionNoLabel, BorderLayout.NORTH);
            questionPanel.add(questionScroll, BorderLayout.CENTER);
            questionPanel.add(questionBottom, BorderLayout.SOUTH);

            JPanel answerSheetPanel = new JPanel(new BorderLayout(8, 8));
            answerSheetPanel.setBorder(
                BorderFactory.createCompoundBorder(
                    BorderFactory.createTitledBorder("답안지"),
                    BorderFactory.createEmptyBorder(8, 8, 8, 8)
                )
            );

            JPanel legendPanel = new JPanel(new GridLayout(4, 1, 0, 6));
            legendPanel.add(buildLegendLabel("현재 문제", COLOR_CURRENT));
            legendPanel.add(buildLegendLabel("응답 완료", COLOR_ANSWERED));
            legendPanel.add(buildLegendLabel("검토표시", COLOR_MARKED));
            legendPanel.add(buildLegendLabel("미응답", COLOR_UNANSWERED));

            navigatorPanel = new JPanel();
            navigatorPanel.setLayout(new BoxLayout(navigatorPanel, BoxLayout.Y_AXIS));
            navigatorPanel.setBackground(Color.WHITE);
            JScrollPane navScroll = new JScrollPane(navigatorPanel);
            navScroll.setPreferredSize(new Dimension(320, 500));

            JPanel rightButtons = new JPanel(new GridLayout(4, 1, 0, 8));
            JButton moveUnansweredBtn = new JButton("첫 미응답으로 이동");
            JButton moveMarkedBtn = new JButton("검토표시 문항 이동");
            JButton stopBtn = new JButton("시험 중단");
            JButton submitBtn = new JButton("제출 / 채점");
            moveUnansweredBtn.addActionListener(e -> moveToFirstUnanswered());
            moveMarkedBtn.addActionListener(e -> moveToNextMarkedQuestion());
            stopBtn.addActionListener(e -> onStopExam());
            submitBtn.addActionListener(e -> submitExam(false));
            rightButtons.add(moveUnansweredBtn);
            rightButtons.add(moveMarkedBtn);
            rightButtons.add(stopBtn);
            rightButtons.add(submitBtn);

            answerSheetPanel.add(legendPanel, BorderLayout.NORTH);
            answerSheetPanel.add(navScroll, BorderLayout.CENTER);
            answerSheetPanel.add(rightButtons, BorderLayout.SOUTH);

            JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, questionPanel, answerSheetPanel);
            splitPane.setBorder(null);
            splitPane.setResizeWeight(0.76);
            splitPane.setDividerLocation(920);

            panel.add(header, BorderLayout.NORTH);
            panel.add(splitPane, BorderLayout.CENTER);
            return panel;
        }

        private void onStartExam() {
            ExamSummary selected = (ExamSummary) examComboBox.getSelectedItem();
            if (selected == null) {
                return;
            }

            try {
                ExamPaper examPaper = repository.loadExamPaper(selected);
                startExam(examPaper);
            } catch (RuntimeException ex) {
                JOptionPane.showMessageDialog(
                    this,
                    "시험 데이터를 불러오지 못했습니다.\n" + ex.getMessage(),
                    "오류",
                    JOptionPane.ERROR_MESSAGE
                );
            }
        }

        private JLabel buildLegendLabel(String text, Color color) {
            JLabel label = new JLabel("  " + text);
            label.setOpaque(true);
            label.setBackground(color);
            label.setBorder(BorderFactory.createLineBorder(new Color(210, 210, 210)));
            label.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
            return label;
        }

        private void startExam(ExamPaper examPaper) {
            this.currentExam = examPaper;
            this.currentIndex = 0;
            this.selectedAnswers = new int[examPaper.questions().size()];
            this.reviewFlags = new boolean[examPaper.questions().size()];

            titleLabel.setText(examPaper.title() + " (" + examPaper.questionCount() + "문항)");
            rebuildNavigator();
            renderQuestion();
            startCountdown(examPaper.durationMinutes());

            cardLayout.show(rootCards, "exam");
        }

        private void rebuildNavigator() {
            navigatorPanel.removeAll();
            navigatorButtons = new JButton[currentExam.questions().size()];
            int size = currentExam.questions().size();
            int subjectCount = Math.max(1, (int) Math.ceil(size / 20.0));
            for (int subject = 0; subject < subjectCount; subject++) {
                int start = subject * 20;
                int end = Math.min(start + 20, size);
                String subjectName = subject < SUBJECT_NAMES.length ? SUBJECT_NAMES[subject] : "과목";

                JPanel subjectPanel = new JPanel(new BorderLayout(0, 6));
                subjectPanel.setBackground(Color.WHITE);
                subjectPanel.setBorder(
                    BorderFactory.createTitledBorder(
                        (subject + 1) + "과목 " + subjectName + " (" + (start + 1) + "~" + end + ")"
                    )
                );

                JPanel grid = new JPanel(new GridLayout(4, 5, 4, 4));
                grid.setBackground(Color.WHITE);
                for (int i = start; i < end; i++) {
                    grid.add(createNavigatorButton(i));
                }
                subjectPanel.add(grid, BorderLayout.CENTER);
                navigatorPanel.add(subjectPanel);
                navigatorPanel.add(Box.createVerticalStrut(8));
            }
            updateNavigatorStyles();
            navigatorPanel.revalidate();
            navigatorPanel.repaint();
        }

        private JButton createNavigatorButton(int index) {
            JButton button = new JButton();
            button.setOpaque(true);
            button.setFocusPainted(false);
            button.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
            button.setBorder(BorderFactory.createLineBorder(new Color(210, 210, 210)));
            button.setPreferredSize(new Dimension(86, 30));
            button.addActionListener(e -> {
                currentIndex = index;
                renderQuestion();
            });
            navigatorButtons[index] = button;
            return button;
        }

        private void moveQuestion(int delta) {
            if (currentExam == null) {
                return;
            }
            int next = currentIndex + delta;
            if (next < 0 || next >= currentExam.questions().size()) {
                return;
            }
            currentIndex = next;
            renderQuestion();
        }

        private void clearCurrentAnswer() {
            if (currentExam == null) {
                return;
            }
            selectedAnswers[currentIndex] = 0;
            renderQuestion();
        }

        private void toggleMarkCurrentQuestion() {
            if (currentExam == null) {
                return;
            }
            reviewFlags[currentIndex] = !reviewFlags[currentIndex];
            renderQuestion();
        }

        private void moveToFirstUnanswered() {
            if (currentExam == null) {
                return;
            }
            for (int i = 0; i < selectedAnswers.length; i++) {
                if (selectedAnswers[i] == 0) {
                    currentIndex = i;
                    renderQuestion();
                    return;
                }
            }
            JOptionPane.showMessageDialog(this, "모든 문항에 답변했습니다.", "안내", JOptionPane.INFORMATION_MESSAGE);
        }

        private void moveToNextMarkedQuestion() {
            if (currentExam == null) {
                return;
            }
            int size = reviewFlags.length;
            for (int i = 1; i <= size; i++) {
                int idx = (currentIndex + i) % size;
                if (reviewFlags[idx]) {
                    currentIndex = idx;
                    renderQuestion();
                    return;
                }
            }
            JOptionPane.showMessageDialog(this, "검토표시된 문항이 없습니다.", "안내", JOptionPane.INFORMATION_MESSAGE);
        }

        private void renderQuestion() {
            if (currentExam == null) {
                return;
            }

            Question question = currentExam.questions().get(currentIndex);
            questionNoLabel.setText("문항 " + question.number() + " / " + currentExam.questionCount());
            questionArea.setText(question.text());
            questionArea.setCaretPosition(0);
            if (markToggleButton != null) {
                markToggleButton.setText(reviewFlags[currentIndex] ? "검토표시 해제" : "검토표시");
            }

            updatingSelection = true;
            optionGroup.clearSelection();
            for (int i = 0; i < 4; i++) {
                optionButtons[i].setText(optionMarker(i + 1) + " " + question.options().get(i));
                if (selectedAnswers[currentIndex] == i + 1) {
                    optionButtons[i].setSelected(true);
                }
            }
            updatingSelection = false;

            updateNavigatorStyles();
        }

        private void updateNavigatorStyles() {
            if (navigatorButtons == null) {
                return;
            }

            for (int i = 0; i < navigatorButtons.length; i++) {
                JButton btn = navigatorButtons[i];
                if (i == currentIndex) {
                    btn.setBackground(COLOR_CURRENT);
                } else if (reviewFlags[i]) {
                    btn.setBackground(COLOR_MARKED);
                } else if (selectedAnswers[i] != 0) {
                    btn.setBackground(COLOR_ANSWERED);
                } else {
                    btn.setBackground(COLOR_UNANSWERED);
                }
                String marker = selectedAnswers[i] == 0 ? "-" : optionMarker(selectedAnswers[i]);
                String review = reviewFlags[i] ? " *" : "";
                btn.setText(String.format("%02d %s%s", i + 1, marker, review));
            }
            updateAnsweredLabel();
        }

        private void startCountdown(int minutes) {
            stopCountdown();
            endTimeMillis = System.currentTimeMillis() + minutes * 60_000L;
            updateTimerLabel();
            countdownTimer = new Timer(1_000, e -> updateTimerLabel());
            countdownTimer.start();
        }

        private void stopCountdown() {
            if (countdownTimer != null) {
                countdownTimer.stop();
                countdownTimer = null;
            }
        }

        private void updateTimerLabel() {
            long remain = endTimeMillis - System.currentTimeMillis();
            if (remain <= 0) {
                timerLabel.setText("남은 시간 00:00");
                submitExam(true);
                return;
            }
            long totalSeconds = remain / 1_000;
            long mm = totalSeconds / 60;
            long ss = totalSeconds % 60;
            timerLabel.setText(String.format("남은 시간 %02d:%02d", mm, ss));
            timerLabel.setForeground(remain <= 600_000 ? new Color(255, 191, 79) : Color.WHITE);
        }

        private void onStopExam() {
            if (currentExam == null) {
                return;
            }
            int answer = JOptionPane.showConfirmDialog(
                this,
                "응시를 중단하고 시험 선택 화면으로 돌아가시겠습니까?\n(현재 답안은 저장되지 않습니다)",
                "중단 확인",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
            );
            if (answer == JOptionPane.YES_OPTION) {
                stopCountdown();
                currentExam = null;
                cardLayout.show(rootCards, "selection");
            }
        }

        private void submitExam(boolean forcedByTimeout) {
            if (currentExam == null) {
                return;
            }

            if (!forcedByTimeout) {
                int confirm = JOptionPane.showConfirmDialog(
                    this,
                    "제출하고 채점하시겠습니까?",
                    "제출 확인",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.QUESTION_MESSAGE
                );
                if (confirm != JOptionPane.YES_OPTION) {
                    return;
                }
            }

            stopCountdown();
            GradeResult result = gradeCurrentExam();
            showResultDialog(result, forcedByTimeout);

            currentExam = null;
            cardLayout.show(rootCards, "selection");
        }

        private GradeResult gradeCurrentExam() {
            int correct = 0;
            int answered = 0;
            List<WrongItem> wrongItems = new ArrayList<>();

            for (int i = 0; i < currentExam.questions().size(); i++) {
                Question q = currentExam.questions().get(i);
                int selected = selectedAnswers[i];
                if (selected != 0) {
                    answered++;
                }
                if (selected == q.answer()) {
                    correct++;
                } else {
                    wrongItems.add(new WrongItem(q.number(), selected, q.answer()));
                }
            }

            return new GradeResult(correct, currentExam.questions().size(), answered, wrongItems);
        }

        private void showResultDialog(GradeResult result, boolean forcedByTimeout) {
            DecimalFormat fmt = new DecimalFormat("0.00");
            double percent = result.correct() * 100.0 / result.total();
            boolean pass = percent >= 60.0;

            StringBuilder sb = new StringBuilder();
            if (forcedByTimeout) {
                sb.append("[시간 종료 자동 제출]\n\n");
            }
            sb.append("시험: ").append(currentExam.title()).append("\n");
            sb.append("응답: ").append(result.answered()).append(" / ").append(result.total()).append("\n");
            sb.append("정답: ").append(result.correct()).append(" / ").append(result.total()).append("\n");
            sb.append("점수: ").append(fmt.format(percent)).append("점\n");
            sb.append("판정: ").append(pass ? "합격권(60점 이상)" : "불합격권(60점 미만)").append("\n\n");

            if (result.wrongItems().isEmpty()) {
                sb.append("모든 문제를 맞혔습니다.");
            } else {
                sb.append("오답/미응답 목록\n");
                for (WrongItem item : result.wrongItems()) {
                    sb.append("- ")
                        .append(item.questionNumber())
                        .append("번: 내 답 ")
                        .append(answerLabel(item.selectedAnswer()))
                        .append(" / 정답 ")
                        .append(answerLabel(item.correctAnswer()))
                        .append("\n");
                }
            }

            JTextArea resultArea = new JTextArea(sb.toString());
            resultArea.setEditable(false);
            resultArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
            resultArea.setCaretPosition(0);

            JScrollPane scroll = new JScrollPane(resultArea);
            scroll.setPreferredSize(new Dimension(660, 520));

            JOptionPane.showMessageDialog(this, scroll, "채점 결과", JOptionPane.INFORMATION_MESSAGE);
        }

        private String answerLabel(int answer) {
            return switch (answer) {
                case 1 -> "1";
                case 2 -> "2";
                case 3 -> "3";
                case 4 -> "4";
                default -> "미응답";
            };
        }

        private String optionMarker(int answer) {
            return switch (answer) {
                case 1 -> "①";
                case 2 -> "②";
                case 3 -> "③";
                case 4 -> "④";
                default -> "-";
            };
        }

        private void updateAnsweredLabel() {
            if (currentExam == null || answeredLabel == null) {
                return;
            }
            int answered = 0;
            int marked = 0;
            for (int answer : selectedAnswers) {
                if (answer != 0) {
                    answered++;
                }
            }
            for (boolean review : reviewFlags) {
                if (review) {
                    marked++;
                }
            }
            answeredLabel.setText(
                "응답 " + answered + "/" + currentExam.questionCount() + " | 검토표시 " + marked
            );
        }
    }

    private static class ExamRepository {
        private final ObjectMapper objectMapper;
        private final ClassLoader classLoader;

        ExamRepository() {
            this.objectMapper = new ObjectMapper()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
            this.classLoader = Thread.currentThread().getContextClassLoader();
        }

        List<ExamSummary> loadExamSummaries() {
            try (InputStream input = resourceAsStream("exams/index.json")) {
                ExamIndex index = objectMapper.readValue(input, ExamIndex.class);
                if (index == null || index.exams() == null) {
                    return List.of();
                }
                return index.exams();
            } catch (IOException e) {
                throw new RuntimeException("시험 목록 로딩 실패", e);
            }
        }

        ExamPaper loadExamPaper(ExamSummary summary) {
            String path = "exams/" + summary.file();
            try (InputStream input = resourceAsStream(path)) {
                return objectMapper.readValue(input, ExamPaper.class);
            } catch (IOException e) {
                throw new RuntimeException("시험 데이터 로딩 실패: " + path, e);
            }
        }

        private InputStream resourceAsStream(String path) {
            InputStream input = classLoader.getResourceAsStream(path);
            if (input == null) {
                throw new IllegalStateException("리소스를 찾을 수 없습니다: " + path);
            }
            return input;
        }
    }

    public record ExamIndex(List<ExamSummary> exams) {
    }

    public record ExamSummary(
        String id,
        String title,
        int year,
        int round,
        int durationMinutes,
        int questionCount,
        String file
    ) {
        @Override
        public String toString() {
            return title + " (" + questionCount + "문항, " + durationMinutes + "분)";
        }
    }

    public record ExamPaper(
        String id,
        String title,
        int year,
        int round,
        int durationMinutes,
        int questionCount,
        List<Question> questions
    ) {
    }

    public record Question(
        int number,
        String text,
        List<String> options,
        int answer
    ) {
    }

    public record WrongItem(int questionNumber, int selectedAnswer, int correctAnswer) {
    }

    public record GradeResult(int correct, int total, int answered, List<WrongItem> wrongItems) {
    }
}

package com.examguard.cbt.dto;

import com.examguard.cbt.model.ViolationEvent;
import java.util.ArrayList;
import java.util.List;

public class ExamResultDto {
    private String sessionId;
    private String testTitle;
    private String candidateName;
    private String submitReason;
    private String status;
    private boolean isAutoSubmitted;

    private double totalScore;
    private double maxMarks;
    private double percentage;
    private double accuracy;

    private int totalQuestions;
    private int attemptedCount;
    private int unattemptedCount;
    private int correctCount;
    private int incorrectCount;

    private int tabSwitchCount;
    private String integrityStatus; // CLEAN, FLAGGED, DISQUALIFIED
    private List<ViolationEvent> violations = new ArrayList<>();

    private long timeSpentSeconds;
    private String timeSpentFormatted;
    private String submissionTime;

    private List<QuestionResultItem> detailedResults = new ArrayList<>();

    public static class QuestionResultItem {
        private int questionNumber;
        private int id;
        private String question;
        private List<String> options;
        private Integer selectedOption; // null if unattempted
        private int correctOption;
        private boolean isAttempted;
        private boolean isCorrect;
        private double marksEarned;
        private String explanation;

        public QuestionResultItem() {}

        public int getQuestionNumber() { return questionNumber; }
        public void setQuestionNumber(int questionNumber) { this.questionNumber = questionNumber; }

        public int getId() { return id; }
        public void setId(int id) { this.id = id; }

        public String getQuestion() { return question; }
        public void setQuestion(String question) { this.question = question; }

        public List<String> getOptions() { return options; }
        public void setOptions(List<String> options) { this.options = options; }

        public Integer getSelectedOption() { return selectedOption; }
        public void setSelectedOption(Integer selectedOption) { this.selectedOption = selectedOption; }

        public int getCorrectOption() { return correctOption; }
        public void setCorrectOption(int correctOption) { this.correctOption = correctOption; }

        public boolean isAttempted() { return isAttempted; }
        public void setAttempted(boolean attempted) { isAttempted = attempted; }

        public boolean isCorrect() { return isCorrect; }
        public void setCorrect(boolean correct) { isCorrect = correct; }

        public double getMarksEarned() { return marksEarned; }
        public void setMarksEarned(double marksEarned) { this.marksEarned = marksEarned; }

        public String getExplanation() { return explanation; }
        public void setExplanation(String explanation) { this.explanation = explanation; }
    }

    public ExamResultDto() {}

    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }

    public String getTestTitle() { return testTitle; }
    public void setTestTitle(String testTitle) { this.testTitle = testTitle; }

    public String getCandidateName() { return candidateName; }
    public void setCandidateName(String candidateName) { this.candidateName = candidateName; }

    public String getSubmitReason() { return submitReason; }
    public void setSubmitReason(String submitReason) { this.submitReason = submitReason; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public boolean isAutoSubmitted() { return isAutoSubmitted; }
    public void setAutoSubmitted(boolean autoSubmitted) { isAutoSubmitted = autoSubmitted; }

    public double getTotalScore() { return totalScore; }
    public void setTotalScore(double totalScore) { this.totalScore = totalScore; }

    public double getMaxMarks() { return maxMarks; }
    public void setMaxMarks(double maxMarks) { this.maxMarks = maxMarks; }

    public double getPercentage() { return percentage; }
    public void setPercentage(double percentage) { this.percentage = percentage; }

    public double getAccuracy() { return accuracy; }
    public void setAccuracy(double accuracy) { this.accuracy = accuracy; }

    public int getTotalQuestions() { return totalQuestions; }
    public void setTotalQuestions(int totalQuestions) { this.totalQuestions = totalQuestions; }

    public int getAttemptedCount() { return attemptedCount; }
    public void setAttemptedCount(int attemptedCount) { this.attemptedCount = attemptedCount; }

    public int getUnattemptedCount() { return unattemptedCount; }
    public void setUnattemptedCount(int unattemptedCount) { this.unattemptedCount = unattemptedCount; }

    public int getCorrectCount() { return correctCount; }
    public void setCorrectCount(int correctCount) { this.correctCount = correctCount; }

    public int getIncorrectCount() { return incorrectCount; }
    public void setIncorrectCount(int incorrectCount) { this.incorrectCount = incorrectCount; }

    public int getTabSwitchCount() { return tabSwitchCount; }
    public void setTabSwitchCount(int tabSwitchCount) { this.tabSwitchCount = tabSwitchCount; }

    public String getIntegrityStatus() { return integrityStatus; }
    public void setIntegrityStatus(String integrityStatus) { this.integrityStatus = integrityStatus; }

    public List<ViolationEvent> getViolations() { return violations; }
    public void setViolations(List<ViolationEvent> violations) { this.violations = violations; }

    public long getTimeSpentSeconds() { return timeSpentSeconds; }
    public void setTimeSpentSeconds(long timeSpentSeconds) { this.timeSpentSeconds = timeSpentSeconds; }

    public String getTimeSpentFormatted() { return timeSpentFormatted; }
    public void setTimeSpentFormatted(String timeSpentFormatted) { this.timeSpentFormatted = timeSpentFormatted; }

    public String getSubmissionTime() { return submissionTime; }
    public void setSubmissionTime(String submissionTime) { this.submissionTime = submissionTime; }

    public List<QuestionResultItem> getDetailedResults() { return detailedResults; }
    public void setDetailedResults(List<QuestionResultItem> detailedResults) { this.detailedResults = detailedResults; }
}

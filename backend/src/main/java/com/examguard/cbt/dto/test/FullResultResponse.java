package com.examguard.cbt.dto.test;

import com.examguard.cbt.model.ViolationRecord;
import java.util.ArrayList;
import java.util.List;

public class FullResultResponse {
    private AttemptSummaryDto attempt;
    private List<TopicAnalysisDto> topicAnalysis = new ArrayList<>();
    private List<QuestionReviewItem> questionReviews = new ArrayList<>();
    private List<ViolationRecord> violations = new ArrayList<>();

    public static class QuestionReviewItem {
        private int questionNumber;
        private Long questionId;
        private String question;
        private String topic;
        private List<String> options;
        private Integer selectedOption; // null if unattempted
        private int correctOption;
        private boolean attempted;
        private boolean correct;
        private double marksEarned;
        private String explanation;

        public QuestionReviewItem() {}

        public int getQuestionNumber() { return questionNumber; }
        public void setQuestionNumber(int questionNumber) { this.questionNumber = questionNumber; }

        public Long getQuestionId() { return questionId; }
        public void setQuestionId(Long questionId) { this.questionId = questionId; }

        public String getQuestion() { return question; }
        public void setQuestion(String question) { this.question = question; }

        public String getTopic() { return topic; }
        public void setTopic(String topic) { this.topic = topic; }

        public List<String> getOptions() { return options; }
        public void setOptions(List<String> options) { this.options = options; }

        public Integer getSelectedOption() { return selectedOption; }
        public void setSelectedOption(Integer selectedOption) { this.selectedOption = selectedOption; }

        public int getCorrectOption() { return correctOption; }
        public void setCorrectOption(int correctOption) { this.correctOption = correctOption; }

        public boolean isAttempted() { return attempted; }
        public void setAttempted(boolean attempted) { this.attempted = attempted; }

        public boolean isCorrect() { return correct; }
        public void setCorrect(boolean correct) { this.correct = correct; }

        public double getMarksEarned() { return marksEarned; }
        public void setMarksEarned(double marksEarned) { this.marksEarned = marksEarned; }

        public String getExplanation() { return explanation; }
        public void setExplanation(String explanation) { this.explanation = explanation; }
    }

    public FullResultResponse() {}

    public AttemptSummaryDto getAttempt() { return attempt; }
    public void setAttempt(AttemptSummaryDto attempt) { this.attempt = attempt; }

    public List<TopicAnalysisDto> getTopicAnalysis() { return topicAnalysis; }
    public void setTopicAnalysis(List<TopicAnalysisDto> topicAnalysis) { this.topicAnalysis = topicAnalysis; }

    public List<QuestionReviewItem> getQuestionReviews() { return questionReviews; }
    public void setQuestionReviews(List<QuestionReviewItem> questionReviews) { this.questionReviews = questionReviews; }

    public List<ViolationRecord> getViolations() { return violations; }
    public void setViolations(List<ViolationRecord> violations) { this.violations = violations; }
}

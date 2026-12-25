package com.examguard.cbt.dto.test;

import java.util.ArrayList;
import java.util.List;

public class StudentTestViewDto {
    private String attemptCode;
    private Long testId;
    private String title;
    private String category;
    private int durationMinutes;
    private double positiveMarks;
    private double negativeMarks;
    private String proctorMode;
    private long remainingSeconds;
    private List<StudentQuestionItem> questions = new ArrayList<>();

    public static class StudentQuestionItem {
        private Long id;
        private int questionNumber;
        private String question;
        private String topic;
        private List<String> options = new ArrayList<>();

        public StudentQuestionItem() {}

        public StudentQuestionItem(Long id, int questionNumber, String question, String topic, List<String> options) {
            this.id = id;
            this.questionNumber = questionNumber;
            this.question = question;
            this.topic = topic;
            this.options = options;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }

        public int getQuestionNumber() { return questionNumber; }
        public void setQuestionNumber(int questionNumber) { this.questionNumber = questionNumber; }

        public String getQuestion() { return question; }
        public void setQuestion(String question) { this.question = question; }

        public String getTopic() { return topic; }
        public void setTopic(String topic) { this.topic = topic; }

        public List<String> getOptions() { return options; }
        public void setOptions(List<String> options) { this.options = options; }
    }

    public StudentTestViewDto() {}

    public String getAttemptCode() { return attemptCode; }
    public void setAttemptCode(String attemptCode) { this.attemptCode = attemptCode; }

    public Long getTestId() { return testId; }
    public void setTestId(Long testId) { this.testId = testId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public int getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(int durationMinutes) { this.durationMinutes = durationMinutes; }

    public double getPositiveMarks() { return positiveMarks; }
    public void setPositiveMarks(double positiveMarks) { this.positiveMarks = positiveMarks; }

    public double getNegativeMarks() { return negativeMarks; }
    public void setNegativeMarks(double negativeMarks) { this.negativeMarks = negativeMarks; }

    public String getProctorMode() { return proctorMode; }
    public void setProctorMode(String proctorMode) { this.proctorMode = proctorMode; }

    public long getRemainingSeconds() { return remainingSeconds; }
    public void setRemainingSeconds(long remainingSeconds) { this.remainingSeconds = remainingSeconds; }

    public List<StudentQuestionItem> getQuestions() { return questions; }
    public void setQuestions(List<StudentQuestionItem> questions) { this.questions = questions; }
}

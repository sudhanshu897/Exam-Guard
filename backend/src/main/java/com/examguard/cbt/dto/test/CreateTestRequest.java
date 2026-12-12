package com.examguard.cbt.dto.test;

import java.util.ArrayList;
import java.util.List;

public class CreateTestRequest {
    private String title;
    private String description;
    private String category = "General";
    private int durationMinutes = 10;
    private double positiveMarks = 1.0;
    private double negativeMarks = 0.0;
    private String proctorMode = "strict"; // strict, warning, record_only
    private List<QuestionItem> questions = new ArrayList<>();

    public static class QuestionItem {
        private String question;
        private String topic = "General";
        private List<String> options = new ArrayList<>();
        private int correctAnswer = 0;
        private String explanation = "";

        public QuestionItem() {}

        public QuestionItem(String question, String topic, List<String> options, int correctAnswer, String explanation) {
            this.question = question;
            this.topic = topic;
            this.options = options;
            this.correctAnswer = correctAnswer;
            this.explanation = explanation;
        }

        public String getQuestion() { return question; }
        public void setQuestion(String question) { this.question = question; }

        public String getTopic() { return topic; }
        public void setTopic(String topic) { this.topic = topic; }

        public List<String> getOptions() { return options; }
        public void setOptions(List<String> options) { this.options = options; }

        public int getCorrectAnswer() { return correctAnswer; }
        public void setCorrectAnswer(int correctAnswer) { this.correctAnswer = correctAnswer; }

        public String getExplanation() { return explanation; }
        public void setExplanation(String explanation) { this.explanation = explanation; }
    }

    public CreateTestRequest() {}

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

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

    public List<QuestionItem> getQuestions() { return questions; }
    public void setQuestions(List<QuestionItem> questions) { this.questions = questions; }
}

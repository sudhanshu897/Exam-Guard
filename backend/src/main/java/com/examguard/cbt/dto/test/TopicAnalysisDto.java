package com.examguard.cbt.dto.test;

public class TopicAnalysisDto {
    private String topic;
    private int totalQuestions;
    private int correct;
    private int incorrect;
    private int unattempted;
    private double score;
    private double maxScore;
    private double accuracyPercentage;

    public TopicAnalysisDto() {}

    public TopicAnalysisDto(String topic, int totalQuestions, int correct, int incorrect, int unattempted, double score, double maxScore, double accuracyPercentage) {
        this.topic = topic;
        this.totalQuestions = totalQuestions;
        this.correct = correct;
        this.incorrect = incorrect;
        this.unattempted = unattempted;
        this.score = score;
        this.maxScore = maxScore;
        this.accuracyPercentage = accuracyPercentage;
    }

    public String getTopic() { return topic; }
    public void setTopic(String topic) { this.topic = topic; }

    public int getTotalQuestions() { return totalQuestions; }
    public void setTotalQuestions(int totalQuestions) { this.totalQuestions = totalQuestions; }

    public int getCorrect() { return correct; }
    public void setCorrect(int correct) { this.correct = correct; }

    public int getIncorrect() { return incorrect; }
    public void setIncorrect(int incorrect) { this.incorrect = incorrect; }

    public int getUnattempted() { return unattempted; }
    public void setUnattempted(int unattempted) { this.unattempted = unattempted; }

    public double getScore() { return score; }
    public void setScore(double score) { this.score = score; }

    public double getMaxScore() { return maxScore; }
    public void setMaxScore(double maxScore) { this.maxScore = maxScore; }

    public double getAccuracyPercentage() { return accuracyPercentage; }
    public void setAccuracyPercentage(double accuracyPercentage) { this.accuracyPercentage = accuracyPercentage; }
}

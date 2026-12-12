package com.examguard.cbt.model;

import java.util.ArrayList;
import java.util.List;

public class Question {
    private int id;
    private String question;
    private List<String> options = new ArrayList<>();
    private int correctAnswer; // 0 for A, 1 for B, 2 for C, 3 for D
    private String explanation = "";

    public Question() {}

    public Question(int id, String question, List<String> options, int correctAnswer, String explanation) {
        this.id = id;
        this.question = question;
        this.options = options;
        this.correctAnswer = correctAnswer;
        this.explanation = explanation;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getQuestion() { return question; }
    public void setQuestion(String question) { this.question = question; }

    public List<String> getOptions() { return options; }
    public void setOptions(List<String> options) { this.options = options; }

    public int getCorrectAnswer() { return correctAnswer; }
    public void setCorrectAnswer(int correctAnswer) { this.correctAnswer = correctAnswer; }

    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
}

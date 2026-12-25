package com.examguard.cbt.dto.test;

import java.util.List;

/**
 * Full question representation returned to the owner for editing.
 * Includes correctAnswer (never sent to exam participants).
 */
public class QuestionEditorItem {
    private Long id;
    private int questionNumber;
    private String question;
    private String topic;
    private List<String> options;
    private int correctAnswer; // -1 means "not set"
    private String explanation;

    public QuestionEditorItem() {}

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

    public int getCorrectAnswer() { return correctAnswer; }
    public void setCorrectAnswer(int correctAnswer) { this.correctAnswer = correctAnswer; }

    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
}

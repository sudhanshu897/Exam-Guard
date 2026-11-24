package com.examguard.cbt.model;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "exam_questions")
public class ExamQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private int questionNumber;

    @Column(nullable = false, length = 2000)
    private String question;

    @Column(length = 100)
    private String topic = "General";

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "question_options", joinColumns = @JoinColumn(name = "question_id"))
    @Column(name = "option_text", length = 1000)
    private List<String> options = new ArrayList<>();

    @Column(nullable = false)
    private int correctAnswer; // 0 for A, 1 for B, 2 for C, 3 for D

    @Column(length = 2000)
    private String explanation = "";

    public ExamQuestion() {}

    public ExamQuestion(int questionNumber, String question, String topic, List<String> options, int correctAnswer, String explanation) {
        this.questionNumber = questionNumber;
        this.question = question;
        this.topic = topic != null && !topic.trim().isEmpty() ? topic.trim() : "General";
        this.options = options != null ? options : new ArrayList<>();
        this.correctAnswer = correctAnswer;
        this.explanation = explanation != null ? explanation : "";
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

    public int getCorrectAnswer() { return correctAnswer; }
    public void setCorrectAnswer(int correctAnswer) { this.correctAnswer = correctAnswer; }

    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
}

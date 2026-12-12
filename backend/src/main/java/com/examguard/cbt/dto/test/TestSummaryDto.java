package com.examguard.cbt.dto.test;

import java.time.LocalDateTime;

public class TestSummaryDto {
    private Long id;
    private String title;
    private String description;
    private String category;
    private int durationMinutes;
    private double positiveMarks;
    private double negativeMarks;
    private String proctorMode;
    private int questionCount;
    private long attemptCount;
    private String createdByName;
    private LocalDateTime createdAt;
    private boolean active;

    public TestSummaryDto() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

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

    public int getQuestionCount() { return questionCount; }
    public void setQuestionCount(int questionCount) { this.questionCount = questionCount; }

    public long getAttemptCount() { return attemptCount; }
    public void setAttemptCount(long attemptCount) { this.attemptCount = attemptCount; }

    public String getCreatedByName() { return createdByName; }
    public void setCreatedByName(String createdByName) { this.createdByName = createdByName; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}

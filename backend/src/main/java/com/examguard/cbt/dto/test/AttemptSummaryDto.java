package com.examguard.cbt.dto.test;

import java.time.LocalDateTime;

public class AttemptSummaryDto {
    private Long id;
    private String attemptCode;
    private Long testId;
    private String testTitle;
    private String category;
    private String studentName;      // "Guest" for anonymous
    private String studentUsername;  // "guest-XXXXXXXX" for anonymous
    private String studentEmail;
    private long totalAwaySeconds;
    private Integer resumeCount;
    private double totalScore;
    private double maxMarks;
    private double percentage;
    private double accuracy;
    private long timeSpentSeconds;
    private String timeSpentFormatted;
    private int tabSwitchCount;
    private String integrityStatus;
    private String status;
    private boolean autoSubmitted;
    private String submitReason;
    private LocalDateTime startedAt;
    private LocalDateTime submittedAt;

    public AttemptSummaryDto() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getAttemptCode() { return attemptCode; }
    public void setAttemptCode(String attemptCode) { this.attemptCode = attemptCode; }

    public Long getTestId() { return testId; }
    public void setTestId(Long testId) { this.testId = testId; }

    public String getTestTitle() { return testTitle; }
    public void setTestTitle(String testTitle) { this.testTitle = testTitle; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }

    public String getStudentUsername() { return studentUsername; }
    public void setStudentUsername(String studentUsername) { this.studentUsername = studentUsername; }

    public String getStudentEmail() { return studentEmail; }
    public void setStudentEmail(String studentEmail) { this.studentEmail = studentEmail; }

    public long getTotalAwaySeconds() { return totalAwaySeconds; }
    public void setTotalAwaySeconds(long totalAwaySeconds) { this.totalAwaySeconds = totalAwaySeconds; }

    public Integer getResumeCount() { return resumeCount; }
    public void setResumeCount(Integer resumeCount) { this.resumeCount = resumeCount; }

    public double getTotalScore() { return totalScore; }
    public void setTotalScore(double totalScore) { this.totalScore = totalScore; }

    public double getMaxMarks() { return maxMarks; }
    public void setMaxMarks(double maxMarks) { this.maxMarks = maxMarks; }

    public double getPercentage() { return percentage; }
    public void setPercentage(double percentage) { this.percentage = percentage; }

    public double getAccuracy() { return accuracy; }
    public void setAccuracy(double accuracy) { this.accuracy = accuracy; }

    public long getTimeSpentSeconds() { return timeSpentSeconds; }
    public void setTimeSpentSeconds(long timeSpentSeconds) { this.timeSpentSeconds = timeSpentSeconds; }

    public String getTimeSpentFormatted() { return timeSpentFormatted; }
    public void setTimeSpentFormatted(String timeSpentFormatted) { this.timeSpentFormatted = timeSpentFormatted; }

    public int getTabSwitchCount() { return tabSwitchCount; }
    public void setTabSwitchCount(int tabSwitchCount) { this.tabSwitchCount = tabSwitchCount; }

    public String getIntegrityStatus() { return integrityStatus; }
    public void setIntegrityStatus(String integrityStatus) { this.integrityStatus = integrityStatus; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public boolean isAutoSubmitted() { return autoSubmitted; }
    public void setAutoSubmitted(boolean autoSubmitted) { this.autoSubmitted = autoSubmitted; }

    public String getSubmitReason() { return submitReason; }
    public void setSubmitReason(String submitReason) { this.submitReason = submitReason; }

    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }

    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
}

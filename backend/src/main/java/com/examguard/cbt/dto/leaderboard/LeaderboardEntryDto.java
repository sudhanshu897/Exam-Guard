package com.examguard.cbt.dto.leaderboard;

import java.time.LocalDateTime;

public class LeaderboardEntryDto {
    private int rank;
    private String attemptCode;
    private String studentName;
    private String studentUsername;
    private String testTitle;
    private String category;
    private double score;
    private double maxMarks;
    private double percentage;
    private double accuracy;
    private String timeSpentFormatted;
    private int tabSwitchCount;
    private String integrityStatus;
    private LocalDateTime submittedAt;

    public LeaderboardEntryDto() {}

    public int getRank() { return rank; }
    public void setRank(int rank) { this.rank = rank; }

    public String getAttemptCode() { return attemptCode; }
    public void setAttemptCode(String attemptCode) { this.attemptCode = attemptCode; }

    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }

    public String getStudentUsername() { return studentUsername; }
    public void setStudentUsername(String studentUsername) { this.studentUsername = studentUsername; }

    public String getTestTitle() { return testTitle; }
    public void setTestTitle(String testTitle) { this.testTitle = testTitle; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public double getScore() { return score; }
    public void setScore(double score) { this.score = score; }

    public double getMaxMarks() { return maxMarks; }
    public void setMaxMarks(double maxMarks) { this.maxMarks = maxMarks; }

    public double getPercentage() { return percentage; }
    public void setPercentage(double percentage) { this.percentage = percentage; }

    public double getAccuracy() { return accuracy; }
    public void setAccuracy(double accuracy) { this.accuracy = accuracy; }

    public String getTimeSpentFormatted() { return timeSpentFormatted; }
    public void setTimeSpentFormatted(String timeSpentFormatted) { this.timeSpentFormatted = timeSpentFormatted; }

    public int getTabSwitchCount() { return tabSwitchCount; }
    public void setTabSwitchCount(int tabSwitchCount) { this.tabSwitchCount = tabSwitchCount; }

    public String getIntegrityStatus() { return integrityStatus; }
    public void setIntegrityStatus(String integrityStatus) { this.integrityStatus = integrityStatus; }

    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
}

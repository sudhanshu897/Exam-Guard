package com.examguard.cbt.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "exam_attempts")
public class ExamAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String attemptCode;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "test_id", nullable = false)
    private ExamTest test;

    /** Null for guest attempts. */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "student_id", nullable = true)
    private User student;

    /** Guest cookie value; null when a logged-in user is taking the exam. */
    @Column(length = 64, nullable = true)
    private String guestId;

    /** Unverified candidate name & email captured before starting the exam. */
    @Column(length = 120, nullable = true)
    private String candidateName;

    @Column(length = 180, nullable = true)
    private String candidateEmail;

    /** Cumulative milliseconds spent away from the exam tab (Page Visibility API). */
    private long totalAwayMillis = 0L;

    /** Number of times the candidate resumed/reloaded an in-progress attempt. */
    private Integer resumeCount = 0;

    private double totalScore = 0.0;
    private double maxMarks = 0.0;
    private double percentage = 0.0;
    private double accuracy = 0.0;

    private int totalQuestions = 0;
    private int attemptedCount = 0;
    private int correctCount = 0;
    private int incorrectCount = 0;
    private int unattemptedCount = 0;

    private int tabSwitchCount = 0;

    @Column(length = 20)
    private String integrityStatus = "CLEAN";

    private boolean autoSubmitted = false;

    @Column(length = 200)
    private String submitReason = "";

    @Column(length = 20)
    private String status = "IN_PROGRESS";

    private long timeSpentSeconds = 0;

    private LocalDateTime startedAt = LocalDateTime.now();
    private LocalDateTime submittedAt;

    @Column(length = 10000)
    private String answersJson = "{}";

    @Column(length = 10000)
    private String topicBreakdownJson = "{}";

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "attempt_id")
    private List<ViolationRecord> violations = new ArrayList<>();

    public ExamAttempt() {}

    // ---- ownership check ----

    /**
     * Returns true when the given userId or guestId owns this attempt.
     */
    public boolean isOwnedBy(Long userId, String guestId) {
        if (userId != null && student != null) return student.getId().equals(userId);
        if (guestId != null && this.guestId != null) return this.guestId.equals(guestId);
        return false;
    }

    /** Display name: prefers student fullName, then captured candidateName, then "Guest". */
    public String getOwnerName() {
        if (student != null) return student.getFullName();
        if (candidateName != null && !candidateName.isBlank()) return candidateName;
        return "Guest";
    }

    public String getOwnerEmail() {
        if (student != null && student.getEmail() != null) return student.getEmail();
        if (candidateEmail != null && !candidateEmail.isBlank()) return candidateEmail;
        return null;
    }

    public String getOwnerUsername() {
        return (student != null) ? student.getUsername() : ("guest-" + (guestId != null && guestId.length() >= 8 ? guestId.substring(0, 8) : (guestId != null ? guestId : "unknown")));
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getAttemptCode() { return attemptCode; }
    public void setAttemptCode(String attemptCode) { this.attemptCode = attemptCode; }

    public ExamTest getTest() { return test; }
    public void setTest(ExamTest test) { this.test = test; }

    public User getStudent() { return student; }
    public void setStudent(User student) { this.student = student; }

    public String getGuestId() { return guestId; }
    public void setGuestId(String guestId) { this.guestId = guestId; }

    public String getCandidateName() { return candidateName; }
    public void setCandidateName(String candidateName) { this.candidateName = candidateName; }

    public String getCandidateEmail() { return candidateEmail; }
    public void setCandidateEmail(String candidateEmail) { this.candidateEmail = candidateEmail; }

    public long getTotalAwayMillis() { return totalAwayMillis; }
    public void setTotalAwayMillis(long totalAwayMillis) { this.totalAwayMillis = totalAwayMillis; }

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

    public int getTotalQuestions() { return totalQuestions; }
    public void setTotalQuestions(int totalQuestions) { this.totalQuestions = totalQuestions; }

    public int getAttemptedCount() { return attemptedCount; }
    public void setAttemptedCount(int attemptedCount) { this.attemptedCount = attemptedCount; }

    public int getCorrectCount() { return correctCount; }
    public void setCorrectCount(int correctCount) { this.correctCount = correctCount; }

    public int getIncorrectCount() { return incorrectCount; }
    public void setIncorrectCount(int incorrectCount) { this.incorrectCount = incorrectCount; }

    public int getUnattemptedCount() { return unattemptedCount; }
    public void setUnattemptedCount(int unattemptedCount) { this.unattemptedCount = unattemptedCount; }

    public int getTabSwitchCount() { return tabSwitchCount; }
    public void setTabSwitchCount(int tabSwitchCount) { this.tabSwitchCount = tabSwitchCount; }

    public String getIntegrityStatus() { return integrityStatus; }
    public void setIntegrityStatus(String integrityStatus) { this.integrityStatus = integrityStatus; }

    public boolean isAutoSubmitted() { return autoSubmitted; }
    public void setAutoSubmitted(boolean autoSubmitted) { this.autoSubmitted = autoSubmitted; }

    public String getSubmitReason() { return submitReason; }
    public void setSubmitReason(String submitReason) { this.submitReason = submitReason; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public long getTimeSpentSeconds() { return timeSpentSeconds; }
    public void setTimeSpentSeconds(long timeSpentSeconds) { this.timeSpentSeconds = timeSpentSeconds; }

    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }

    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }

    public String getAnswersJson() { return answersJson; }
    public void setAnswersJson(String answersJson) { this.answersJson = answersJson; }

    public String getTopicBreakdownJson() { return topicBreakdownJson; }
    public void setTopicBreakdownJson(String topicBreakdownJson) { this.topicBreakdownJson = topicBreakdownJson; }

    public List<ViolationRecord> getViolations() { return violations; }
    public void setViolations(List<ViolationRecord> violations) { this.violations = violations; }
}

package com.examguard.cbt.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ExamSession {
    private String sessionId;
    private String candidateName = "Candidate";
    private String testTitle = "Computer Based Test";
    private int durationMinutes = 10;
    private double positiveMarks = 1.0;
    private double negativeMarks = 0.0;
    private String proctorMode = "strict"; // strict, warning, record_only
    
    private List<Question> questions = new ArrayList<>();
    private Map<Integer, Integer> userAnswers = new HashMap<>(); // questionId -> selectedOption (0, 1, 2, 3)
    
    private int tabSwitchCount = 0;
    private List<ViolationEvent> violations = new ArrayList<>();
    
    private long startTime;
    private long endTime;
    private String status = "CREATED"; // CREATED, IN_PROGRESS, COMPLETED, AUTO_SUBMITTED_VIOLATION, AUTO_SUBMITTED_TIMEOUT
    private String submitReason = "";

    public ExamSession() {}

    public ExamSession(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }

    public String getCandidateName() { return candidateName; }
    public void setCandidateName(String candidateName) { this.candidateName = candidateName; }

    public String getTestTitle() { return testTitle; }
    public void setTestTitle(String testTitle) { this.testTitle = testTitle; }

    public int getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(int durationMinutes) { this.durationMinutes = durationMinutes; }

    public double getPositiveMarks() { return positiveMarks; }
    public void setPositiveMarks(double positiveMarks) { this.positiveMarks = positiveMarks; }

    public double getNegativeMarks() { return negativeMarks; }
    public void setNegativeMarks(double negativeMarks) { this.negativeMarks = negativeMarks; }

    public String getProctorMode() { return proctorMode; }
    public void setProctorMode(String proctorMode) { this.proctorMode = proctorMode; }

    public List<Question> getQuestions() { return questions; }
    public void setQuestions(List<Question> questions) { this.questions = questions; }

    public Map<Integer, Integer> getUserAnswers() { return userAnswers; }
    public void setUserAnswers(Map<Integer, Integer> userAnswers) { this.userAnswers = userAnswers; }

    public int getTabSwitchCount() { return tabSwitchCount; }
    public void setTabSwitchCount(int tabSwitchCount) { this.tabSwitchCount = tabSwitchCount; }

    public List<ViolationEvent> getViolations() { return violations; }
    public void setViolations(List<ViolationEvent> violations) { this.violations = violations; }

    public long getStartTime() { return startTime; }
    public void setStartTime(long startTime) { this.startTime = startTime; }

    public long getEndTime() { return endTime; }
    public void setEndTime(long endTime) { this.endTime = endTime; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getSubmitReason() { return submitReason; }
    public void setSubmitReason(String submitReason) { this.submitReason = submitReason; }
}

package com.examguard.cbt.dto.test;

import java.util.HashMap;
import java.util.Map;

public class StudentSubmitRequest {
    private Map<Long, Integer> answers = new HashMap<>(); // questionId -> selectedOption (0, 1, 2, 3)
    private String reason = "MANUAL"; // MANUAL, TAB_SWITCH, TIMEOUT
    private long timeSpentSeconds = 0;

    public StudentSubmitRequest() {}

    public Map<Long, Integer> getAnswers() { return answers; }
    public void setAnswers(Map<Long, Integer> answers) { this.answers = answers; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public long getTimeSpentSeconds() { return timeSpentSeconds; }
    public void setTimeSpentSeconds(long timeSpentSeconds) { this.timeSpentSeconds = timeSpentSeconds; }
}

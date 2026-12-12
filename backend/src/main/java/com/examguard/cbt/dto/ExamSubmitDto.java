package com.examguard.cbt.dto;

import com.examguard.cbt.model.ViolationEvent;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ExamSubmitDto {
    private Map<Integer, Integer> answers = new HashMap<>();
    private String reason;
    private int clientTabSwitches;
    private List<ViolationEvent> violations;

    public ExamSubmitDto() {}

    public Map<Integer, Integer> getAnswers() { return answers; }
    public void setAnswers(Map<Integer, Integer> answers) { this.answers = answers; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public int getClientTabSwitches() { return clientTabSwitches; }
    public void setClientTabSwitches(int clientTabSwitches) { this.clientTabSwitches = clientTabSwitches; }

    public List<ViolationEvent> getViolations() { return violations; }
    public void setViolations(List<ViolationEvent> violations) { this.violations = violations; }
}

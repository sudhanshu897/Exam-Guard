package com.examguard.cbt.dto;

import com.examguard.cbt.model.Question;
import java.util.List;

public class ExamConfigDto {
    private String candidateName;
    private int durationMinutes;
    private double positiveMarks;
    private double negativeMarks;
    private String proctorMode;
    private List<Question> questions;

    public ExamConfigDto() {}

    public String getCandidateName() { return candidateName; }
    public void setCandidateName(String candidateName) { this.candidateName = candidateName; }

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
}

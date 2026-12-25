package com.examguard.cbt.model;

import jakarta.persistence.*;

@Entity
@Table(name = "violation_records")
public class ViolationRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private int violationNumber;

    @Column(nullable = false, length = 50)
    private String type; // TAB_SWITCH, WINDOW_BLUR, FULLSCREEN_EXIT

    @Column(nullable = false, length = 50)
    private String timestamp;

    @Column(length = 500)
    private String description;

    private long awayDurationMillis = 0L;

    private java.time.LocalDateTime recordedAt = java.time.LocalDateTime.now();

    public ViolationRecord() {}

    public ViolationRecord(int violationNumber, String type, String timestamp, String description) {
        this.violationNumber = violationNumber;
        this.type = type;
        this.timestamp = timestamp;
        this.description = description;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public int getViolationNumber() { return violationNumber; }
    public void setViolationNumber(int violationNumber) { this.violationNumber = violationNumber; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getTimestamp() { return timestamp; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public long getAwayDurationMillis() { return awayDurationMillis; }
    public void setAwayDurationMillis(long awayDurationMillis) { this.awayDurationMillis = awayDurationMillis; }

    public java.time.LocalDateTime getRecordedAt() { return recordedAt; }
    public void setRecordedAt(java.time.LocalDateTime recordedAt) { this.recordedAt = recordedAt; }
}

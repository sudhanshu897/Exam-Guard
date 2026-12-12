package com.examguard.cbt.model;

public class ViolationEvent {
    private int id;
    private String type; // TAB_SWITCH, WINDOW_BLUR, FULLSCREEN_EXIT
    private String timestamp;
    private String description;

    public ViolationEvent() {}

    public ViolationEvent(int id, String type, String timestamp, String description) {
        this.id = id;
        this.type = type;
        this.timestamp = timestamp;
        this.description = description;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getTimestamp() { return timestamp; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}

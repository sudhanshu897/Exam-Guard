package com.examguard.cbt.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "exam_tests")
public class ExamTest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 1000)
    private String description = "";

    @Column(length = 100)
    private String category = "General";

    private int durationMinutes = 10;
    private double positiveMarks = 1.0;
    private double negativeMarks = 0.0;

    @Column(length = 20)
    private String proctorMode = "strict"; // strict, warning, record_only

    private boolean active = true;

    private LocalDateTime createdAt = LocalDateTime.now();

    /** Null when created by a guest. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_id", nullable = true)
    private User createdBy;

    /** Guest cookie value when created without login; null when logged-in user created it. */
    @Column(length = 64, nullable = true)
    private String createdByGuestId;

    @Column(length = 255, nullable = true)
    private String pdfFilename;

    @Column(length = 120, nullable = true)
    private String uploaderName;

    @Column(length = 180, nullable = true)
    private String uploaderEmail;

    private Boolean shuffleQuestions;
    private Boolean ocrUsed;
    private Boolean aiUsed;

    @Column(length = 64, nullable = true)
    private String shareLinkCode;

    private Boolean shareLinkEnabled = true;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "test_id")
    private List<ExamQuestion> questions = new ArrayList<>();

    public ExamTest() {}

    public ExamTest(String title, String description, String category, int durationMinutes,
                    double positiveMarks, double negativeMarks, String proctorMode,
                    User createdBy, String createdByGuestId) {
        this.title = title;
        this.description = description;
        this.category = category;
        this.durationMinutes = durationMinutes;
        this.positiveMarks = positiveMarks;
        this.negativeMarks = negativeMarks;
        this.proctorMode = proctorMode;
        this.createdBy = createdBy;
        this.createdByGuestId = createdByGuestId;
        this.createdAt = LocalDateTime.now();
        this.active = true;
    }

    // ---- ownership check ----

    /**
     * Returns true if the given user id or guest id matches the owner of this test.
     */
    public boolean isOwnedBy(Long userId, String guestId) {
        if (userId != null && createdBy != null) return createdBy.getId().equals(userId);
        if (guestId != null && createdByGuestId != null) return createdByGuestId.equals(guestId);
        return false;
    }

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

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public User getCreatedBy() { return createdBy; }
    public void setCreatedBy(User createdBy) { this.createdBy = createdBy; }

    public String getCreatedByGuestId() { return createdByGuestId; }
    public void setCreatedByGuestId(String createdByGuestId) { this.createdByGuestId = createdByGuestId; }

    public String getPdfFilename() { return pdfFilename; }
    public void setPdfFilename(String pdfFilename) { this.pdfFilename = pdfFilename; }

    public String getUploaderName() { return uploaderName; }
    public void setUploaderName(String uploaderName) { this.uploaderName = uploaderName; }

    public String getUploaderEmail() { return uploaderEmail; }
    public void setUploaderEmail(String uploaderEmail) { this.uploaderEmail = uploaderEmail; }

    public Boolean getShuffleQuestions() { return shuffleQuestions; }
    public void setShuffleQuestions(Boolean shuffleQuestions) { this.shuffleQuestions = shuffleQuestions; }

    public Boolean getOcrUsed() { return ocrUsed; }
    public void setOcrUsed(Boolean ocrUsed) { this.ocrUsed = ocrUsed; }

    public Boolean getAiUsed() { return aiUsed; }
    public void setAiUsed(Boolean aiUsed) { this.aiUsed = aiUsed; }

    public String getShareLinkCode() { return shareLinkCode; }
    public void setShareLinkCode(String shareLinkCode) { this.shareLinkCode = shareLinkCode; }

    public Boolean getShareLinkEnabled() { return shareLinkEnabled; }
    public void setShareLinkEnabled(Boolean shareLinkEnabled) { this.shareLinkEnabled = shareLinkEnabled; }

    public List<ExamQuestion> getQuestions() { return questions; }
    public void setQuestions(List<ExamQuestion> questions) { this.questions = questions; }
}

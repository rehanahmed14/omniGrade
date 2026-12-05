package com.omnigrade.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "evaluations")
public class EvaluationEntity {

    @Id
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submission_id", nullable = false, unique = true)
    private SubmissionEntity submission;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rubric_version_id", nullable = false)
    private RubricVersionEntity rubricVersion;

    @Column(nullable = false, length = 64)
    private String provider;

    @Column(nullable = false, length = 128)
    private String model;

    @Column(name = "prompt_version", nullable = false, length = 64)
    private String promptVersion;

    @Column(name = "ai_total_marks", nullable = false, precision = 6, scale = 2)
    private BigDecimal aiTotalMarks;

    @Column(name = "final_total_marks", nullable = false, precision = 6, scale = 2)
    private BigDecimal finalTotalMarks;

    @Column(name = "max_marks", nullable = false, precision = 6, scale = 2)
    private BigDecimal maxMarks;

    @Column(name = "overall_confidence", nullable = false, precision = 4, scale = 3)
    private BigDecimal overallConfidence;

    @Column(name = "needs_manual_review", nullable = false)
    private boolean needsManualReview;

    @Column(name = "manual_review_reason", columnDefinition = "TEXT")
    private String manualReviewReason;

    @Column(name = "visual_summary", columnDefinition = "TEXT")
    private String visualSummary;

    @Column(name = "teacher_override_notes", columnDefinition = "TEXT")
    private String teacherOverrideNotes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private UserEntity reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected EvaluationEntity() {}

    public EvaluationEntity(
            UUID id,
            SubmissionEntity submission,
            RubricVersionEntity rubricVersion,
            String provider,
            String model,
            String promptVersion,
            BigDecimal aiTotalMarks,
            BigDecimal finalTotalMarks,
            BigDecimal maxMarks,
            BigDecimal overallConfidence,
            boolean needsManualReview,
            String manualReviewReason,
            String visualSummary,
            Instant createdAt) {
        this.id = id;
        this.submission = submission;
        this.rubricVersion = rubricVersion;
        this.provider = provider;
        this.model = model;
        this.promptVersion = promptVersion;
        this.aiTotalMarks = aiTotalMarks;
        this.finalTotalMarks = finalTotalMarks;
        this.maxMarks = maxMarks;
        this.overallConfidence = overallConfidence;
        this.needsManualReview = needsManualReview;
        this.manualReviewReason = manualReviewReason;
        this.visualSummary = visualSummary;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public SubmissionEntity getSubmission() { return submission; }
    public RubricVersionEntity getRubricVersion() { return rubricVersion; }
    public String getProvider() { return provider; }
    public String getModel() { return model; }
    public String getPromptVersion() { return promptVersion; }
    public BigDecimal getAiTotalMarks() { return aiTotalMarks; }
    public BigDecimal getFinalTotalMarks() { return finalTotalMarks; }
    public BigDecimal getMaxMarks() { return maxMarks; }
    public BigDecimal getOverallConfidence() { return overallConfidence; }
    public boolean isNeedsManualReview() { return needsManualReview; }
    public String getManualReviewReason() { return manualReviewReason; }
    public String getVisualSummary() { return visualSummary; }
    public String getTeacherOverrideNotes() { return teacherOverrideNotes; }
    public UserEntity getReviewedBy() { return reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
    public Instant getCreatedAt() { return createdAt; }

    public void setFinalTotalMarks(BigDecimal finalTotalMarks) { this.finalTotalMarks = finalTotalMarks; }
    public void setNeedsManualReview(boolean needsManualReview) { this.needsManualReview = needsManualReview; }
    public void setTeacherOverrideNotes(String teacherOverrideNotes) { this.teacherOverrideNotes = teacherOverrideNotes; }
    public void setReviewedBy(UserEntity reviewedBy) { this.reviewedBy = reviewedBy; }
    public void setReviewedAt(Instant reviewedAt) { this.reviewedAt = reviewedAt; }
}

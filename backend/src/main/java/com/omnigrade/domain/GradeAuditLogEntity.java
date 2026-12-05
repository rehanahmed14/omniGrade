package com.omnigrade.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "grade_audit_logs")
public class GradeAuditLogEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submission_id", nullable = false)
    private SubmissionEntity submission;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private UserEntity actor;

    @Column(name = "actor_role", nullable = false, length = 32)
    private String actorRole;

    @Column(nullable = false, length = 64)
    private String action;

    @Column(name = "previous_total_marks", precision = 6, scale = 2)
    private BigDecimal previousTotalMarks;

    @Column(name = "new_total_marks", precision = 6, scale = 2)
    private BigDecimal newTotalMarks;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected GradeAuditLogEntity() {}

    public GradeAuditLogEntity(
            UUID id,
            SubmissionEntity submission,
            UserEntity actor,
            String actorRole,
            String action,
            BigDecimal previousTotalMarks,
            BigDecimal newTotalMarks,
            String notes,
            Instant createdAt) {
        this.id = id;
        this.submission = submission;
        this.actor = actor;
        this.actorRole = actorRole;
        this.action = action;
        this.previousTotalMarks = previousTotalMarks;
        this.newTotalMarks = newTotalMarks;
        this.notes = notes;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public SubmissionEntity getSubmission() { return submission; }
    public UserEntity getActor() { return actor; }
    public String getActorRole() { return actorRole; }
    public String getAction() { return action; }
    public BigDecimal getPreviousTotalMarks() { return previousTotalMarks; }
    public BigDecimal getNewTotalMarks() { return newTotalMarks; }
    public String getNotes() { return notes; }
    public Instant getCreatedAt() { return createdAt; }
}

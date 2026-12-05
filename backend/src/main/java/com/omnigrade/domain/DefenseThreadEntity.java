package com.omnigrade.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "defense_threads")
public class DefenseThreadEntity {

    @Id
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submission_id", nullable = false, unique = true)
    private SubmissionEntity submission;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private UserEntity student;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private DefenseStatus status;

    @Column(name = "student_message_count", nullable = false)
    private int studentMessageCount;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "resolution_notes", columnDefinition = "TEXT")
    private String resolutionNotes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolved_by")
    private UserEntity resolvedBy;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected DefenseThreadEntity() {}

    public DefenseThreadEntity(
            UUID id,
            SubmissionEntity submission,
            UserEntity student,
            DefenseStatus status,
            int studentMessageCount,
            Instant expiresAt,
            Instant createdAt) {
        this.id = id;
        this.submission = submission;
        this.student = student;
        this.status = status;
        this.studentMessageCount = studentMessageCount;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public SubmissionEntity getSubmission() { return submission; }
    public UserEntity getStudent() { return student; }
    public DefenseStatus getStatus() { return status; }
    public int getStudentMessageCount() { return studentMessageCount; }
    public Instant getExpiresAt() { return expiresAt; }
    public String getResolutionNotes() { return resolutionNotes; }
    public UserEntity getResolvedBy() { return resolvedBy; }
    public Instant getResolvedAt() { return resolvedAt; }
    public Instant getCreatedAt() { return createdAt; }

    public void setStatus(DefenseStatus status) { this.status = status; }
    public void setStudentMessageCount(int studentMessageCount) { this.studentMessageCount = studentMessageCount; }
    public void setResolutionNotes(String resolutionNotes) { this.resolutionNotes = resolutionNotes; }
    public void setResolvedBy(UserEntity resolvedBy) { this.resolvedBy = resolvedBy; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }
}

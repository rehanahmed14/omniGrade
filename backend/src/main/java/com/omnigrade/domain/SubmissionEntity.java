package com.omnigrade.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "submissions")
public class SubmissionEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignment_id", nullable = false)
    private AssignmentEntity assignment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private QuestionEntity question;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private UserEntity student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rubric_version_id", nullable = false)
    private RubricVersionEntity rubricVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private SubmissionStatus status;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    @Column(name = "evaluated_at")
    private Instant evaluatedAt;

    protected SubmissionEntity() {}

    public SubmissionEntity(
            UUID id,
            AssignmentEntity assignment,
            QuestionEntity question,
            UserEntity student,
            RubricVersionEntity rubricVersion,
            SubmissionStatus status,
            String notes,
            Instant submittedAt) {
        this.id = id;
        this.assignment = assignment;
        this.question = question;
        this.student = student;
        this.rubricVersion = rubricVersion;
        this.status = status;
        this.notes = notes;
        this.submittedAt = submittedAt;
    }

    public UUID getId() { return id; }
    public AssignmentEntity getAssignment() { return assignment; }
    public QuestionEntity getQuestion() { return question; }
    public UserEntity getStudent() { return student; }
    public RubricVersionEntity getRubricVersion() { return rubricVersion; }
    public SubmissionStatus getStatus() { return status; }
    public String getNotes() { return notes; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getEvaluatedAt() { return evaluatedAt; }

    public void setStatus(SubmissionStatus status) { this.status = status; }
    public void setEvaluatedAt(Instant evaluatedAt) { this.evaluatedAt = evaluatedAt; }
}

package com.omnigrade.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "practice_attempts")
public class PracticeAttemptEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private PracticeSessionEntity session;

    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber;

    @Column(name = "student_answer_text", nullable = false, columnDefinition = "TEXT")
    private String studentAnswerText;

    @Column(name = "socratic_hint", nullable = false, columnDefinition = "TEXT")
    private String socraticHint;

    @Column(name = "misconceptions_json", nullable = false, columnDefinition = "TEXT")
    private String misconceptionsJson;

    @Column(name = "readiness_level", nullable = false, length = 32)
    private String readinessLevel;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PracticeAttemptEntity() {}

    public PracticeAttemptEntity(
            UUID id,
            PracticeSessionEntity session,
            int attemptNumber,
            String studentAnswerText,
            String socraticHint,
            String misconceptionsJson,
            String readinessLevel,
            Instant createdAt) {
        this.id = id;
        this.session = session;
        this.attemptNumber = attemptNumber;
        this.studentAnswerText = studentAnswerText;
        this.socraticHint = socraticHint;
        this.misconceptionsJson = misconceptionsJson;
        this.readinessLevel = readinessLevel;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public PracticeSessionEntity getSession() { return session; }
    public int getAttemptNumber() { return attemptNumber; }
    public String getStudentAnswerText() { return studentAnswerText; }
    public String getSocraticHint() { return socraticHint; }
    public String getMisconceptionsJson() { return misconceptionsJson; }
    public String getReadinessLevel() { return readinessLevel; }
    public Instant getCreatedAt() { return createdAt; }
}

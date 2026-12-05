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
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "questions")
public class QuestionEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignment_id", nullable = false)
    private AssignmentEntity assignment;

    @Column(name = "order_index", nullable = false)
    private int orderIndex;

    @Column(nullable = false)
    private String title;

    @Column(name = "prompt_text", nullable = false, columnDefinition = "TEXT")
    private String promptText;

    @Enumerated(EnumType.STRING)
    @Column(name = "question_type", nullable = false, length = 32)
    private QuestionType questionType;

    @Column(name = "max_marks", nullable = false, precision = 6, scale = 2)
    private BigDecimal maxMarks;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected QuestionEntity() {}

    public QuestionEntity(
            UUID id,
            AssignmentEntity assignment,
            int orderIndex,
            String title,
            String promptText,
            QuestionType questionType,
            BigDecimal maxMarks,
            Instant createdAt) {
        this.id = id;
        this.assignment = assignment;
        this.orderIndex = orderIndex;
        this.title = title;
        this.promptText = promptText;
        this.questionType = questionType;
        this.maxMarks = maxMarks;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public AssignmentEntity getAssignment() { return assignment; }
    public int getOrderIndex() { return orderIndex; }
    public String getTitle() { return title; }
    public String getPromptText() { return promptText; }
    public QuestionType getQuestionType() { return questionType; }
    public BigDecimal getMaxMarks() { return maxMarks; }
    public Instant getCreatedAt() { return createdAt; }
}

package com.omnigrade.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "evaluation_criteria")
public class EvaluationCriterionEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "evaluation_id", nullable = false)
    private EvaluationEntity evaluation;

    @Column(name = "order_index", nullable = false)
    private int orderIndex;

    @Column(name = "criterion_code", nullable = false, length = 32)
    private String criterionCode;

    @Column(nullable = false)
    private String title;

    @Column(name = "max_marks", nullable = false, precision = 6, scale = 2)
    private BigDecimal maxMarks;

    @Column(name = "ai_awarded_marks", nullable = false, precision = 6, scale = 2)
    private BigDecimal aiAwardedMarks;

    @Column(name = "final_awarded_marks", nullable = false, precision = 6, scale = 2)
    private BigDecimal finalAwardedMarks;

    @Column(nullable = false, precision = 4, scale = 3)
    private BigDecimal confidence;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String feedback;

    @Column(name = "evidence_json", nullable = false, columnDefinition = "TEXT")
    private String evidenceJson;

    protected EvaluationCriterionEntity() {}

    public EvaluationCriterionEntity(
            UUID id,
            EvaluationEntity evaluation,
            int orderIndex,
            String criterionCode,
            String title,
            BigDecimal maxMarks,
            BigDecimal aiAwardedMarks,
            BigDecimal finalAwardedMarks,
            BigDecimal confidence,
            String feedback,
            String evidenceJson) {
        this.id = id;
        this.evaluation = evaluation;
        this.orderIndex = orderIndex;
        this.criterionCode = criterionCode;
        this.title = title;
        this.maxMarks = maxMarks;
        this.aiAwardedMarks = aiAwardedMarks;
        this.finalAwardedMarks = finalAwardedMarks;
        this.confidence = confidence;
        this.feedback = feedback;
        this.evidenceJson = evidenceJson;
    }

    public UUID getId() { return id; }
    public EvaluationEntity getEvaluation() { return evaluation; }
    public int getOrderIndex() { return orderIndex; }
    public String getCriterionCode() { return criterionCode; }
    public String getTitle() { return title; }
    public BigDecimal getMaxMarks() { return maxMarks; }
    public BigDecimal getAiAwardedMarks() { return aiAwardedMarks; }
    public BigDecimal getFinalAwardedMarks() { return finalAwardedMarks; }
    public BigDecimal getConfidence() { return confidence; }
    public String getFeedback() { return feedback; }
    public String getEvidenceJson() { return evidenceJson; }

    public void setFinalAwardedMarks(BigDecimal finalAwardedMarks) { this.finalAwardedMarks = finalAwardedMarks; }
}

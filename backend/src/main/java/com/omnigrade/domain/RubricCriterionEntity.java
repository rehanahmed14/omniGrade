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
@Table(name = "rubric_criteria")
public class RubricCriterionEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rubric_version_id", nullable = false)
    private RubricVersionEntity rubricVersion;

    @Column(name = "order_index", nullable = false)
    private int orderIndex;

    @Column(name = "criterion_code", nullable = false, length = 32)
    private String criterionCode;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "max_marks", nullable = false, precision = 6, scale = 2)
    private BigDecimal maxMarks;

    @Column(name = "grading_guidance", columnDefinition = "TEXT")
    private String gradingGuidance;

    protected RubricCriterionEntity() {}

    public RubricCriterionEntity(
            UUID id,
            RubricVersionEntity rubricVersion,
            int orderIndex,
            String criterionCode,
            String title,
            String description,
            BigDecimal maxMarks,
            String gradingGuidance) {
        this.id = id;
        this.rubricVersion = rubricVersion;
        this.orderIndex = orderIndex;
        this.criterionCode = criterionCode;
        this.title = title;
        this.description = description;
        this.maxMarks = maxMarks;
        this.gradingGuidance = gradingGuidance;
    }

    public UUID getId() { return id; }
    public RubricVersionEntity getRubricVersion() { return rubricVersion; }
    public int getOrderIndex() { return orderIndex; }
    public String getCriterionCode() { return criterionCode; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public BigDecimal getMaxMarks() { return maxMarks; }
    public String getGradingGuidance() { return gradingGuidance; }
}

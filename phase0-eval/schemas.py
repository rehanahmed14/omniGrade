from __future__ import annotations

from enum import Enum
from typing import Literal
from pydantic import BaseModel, Field


class DomainType(str, Enum):
    DATA_STRUCTURES = "DATA_STRUCTURES"
    ER_DIAGRAM = "ER_DIAGRAM"


class RubricCriterion(BaseModel):
    criterion_id: str
    name: str
    description: str
    maximum_marks: float = Field(ge=0)
    expected_concepts: list[str] = Field(default_factory=list)
    partial_credit_rules: list[str] = Field(default_factory=list)
    common_mistakes: list[str] = Field(default_factory=list)
    additional_guidance: str | None = None


class RubricSpec(BaseModel):
    rubric_id: str
    version: int = 1
    criteria: list[RubricCriterion] = Field(min_length=1)


class QuestionSpec(BaseModel):
    question_id: str
    domain: DomainType
    title: str
    description: str
    maximum_marks: float = Field(gt=0)
    expected_concepts: list[str] = Field(default_factory=list)
    reference_answer: str | None = None


class TeacherCriterionScore(BaseModel):
    criterion_id: str
    awarded_marks: float = Field(ge=0)
    notes: str = ""


class TeacherReference(BaseModel):
    sample_id: str
    is_synthetic_demo: bool = True
    sample_category: str
    expected_manual_review: bool = False
    expected_flags: list[str] = Field(default_factory=list)
    visual_ground_truth: list[str] = Field(default_factory=list)
    criterion_scores: list[TeacherCriterionScore]
    total_marks: float = Field(ge=0)


class VisualAnalysisResult(BaseModel):
    """Test A: Separate visual recognition output before rubric grading."""
    domain: DomainType
    image_quality: Literal["CLEAR", "READABLE", "LOW_QUALITY", "UNREADABLE"]
    legibility_notes: str
    transcribed_text: list[str] = Field(default_factory=list)
    identified_elements: list[str] = Field(default_factory=list)
    identified_relationships: list[str] = Field(default_factory=list)
    ambiguities: list[str] = Field(default_factory=list)
    confidence: float = Field(ge=0.0, le=1.0)


class EvidenceItem(BaseModel):
    page: int = Field(ge=1, default=1)
    description: str
    element_reference: str | None = None


class CriterionEvaluation(BaseModel):
    criterionId: str
    awardedMarks: float = Field(ge=0)
    maximumMarks: float = Field(ge=0)
    reason: str
    correctConcepts: list[str] = Field(default_factory=list)
    incorrectConcepts: list[str] = Field(default_factory=list)
    missingConcepts: list[str] = Field(default_factory=list)
    evidence: list[EvidenceItem] = Field(default_factory=list)
    improvementSuggestion: str
    confidence: float = Field(ge=0.0, le=1.0)


class RubricEvaluationResult(BaseModel):
    """Test B: Structured rubric-based evaluation output from the vision model."""
    criteria: list[CriterionEvaluation]
    overallFeedback: str
    flags: list[str] = Field(default_factory=list)


class ModelMetadata(BaseModel):
    provider: str
    model: str
    prompt_version: str
    rubric_version: int
    latency_ms: int
    input_tokens: int | None = None
    output_tokens: int | None = None


class ValidatedEvaluation(BaseModel):
    sample_id: str
    visual_analysis: VisualAnalysisResult
    rubric_evaluation: RubricEvaluationResult
    total_awarded_marks: float
    total_maximum_marks: float
    needs_manual_review: bool
    manual_review_reasons: list[str] = Field(default_factory=list)
    metadata: ModelMetadata

import json
import sys
from pathlib import Path

import pytest

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from schemas import DomainType, ModelMetadata, QuestionSpec, RubricCriterion, RubricSpec, VisualAnalysisResult
from validator import EvaluationValidationError, parse_and_validate_rubric_evaluation


def _sample_question_and_rubric() -> tuple[QuestionSpec, RubricSpec]:
    question = QuestionSpec(
        question_id="q_avl_1",
        domain=DomainType.DATA_STRUCTURES,
        title="AVL Tree Insertion",
        description="Construct an AVL tree by inserting 10, 20, 30.",
        maximum_marks=5,
        expected_concepts=["Root 20", "Left child 10", "Right child 30", "RR rotation"],
    )
    rubric = RubricSpec(
        rubric_id="rub_avl_1",
        version=1,
        criteria=[
            RubricCriterion(criterion_id="c1", name="Insertion & Rotation", description="RR rotation", maximum_marks=3),
            RubricCriterion(criterion_id="c2", name="Final Structure", description="Balanced tree", maximum_marks=2),
        ],
    )
    return question, rubric


def _sample_visual(quality: str = "CLEAR", confidence: float = 0.92) -> VisualAnalysisResult:
    return VisualAnalysisResult(
        domain=DomainType.DATA_STRUCTURES,
        image_quality=quality,  # type: ignore[arg-type]
        legibility_notes="Clear diagram",
        identified_elements=["20", "10", "30"],
        identified_relationships=["20 -> left 10", "20 -> right 30"],
        confidence=confidence,
    )


def _metadata() -> ModelMetadata:
    return ModelMetadata(
        provider="gemini",
        model="gemini-2.5-flash",
        prompt_version="phase0-v1.0.0",
        rubric_version=1,
        latency_ms=420,
    )


def test_recalculates_total_and_accepts_valid_evaluation():
    q, r = _sample_question_and_rubric()
    vis = _sample_visual()
    raw = json.dumps({
        "criteria": [
            {
                "criterionId": "c1",
                "awardedMarks": 2.5,
                "maximumMarks": 3,
                "reason": "Rotation shown with minor label omission.",
                "evidence": [{"page": 1, "description": "Missing BF annotation on node 20"}],
                "improvementSuggestion": "Label balance factors.",
                "confidence": 0.88,
            },
            {
                "criterionId": "c2",
                "awardedMarks": 2,
                "maximumMarks": 2,
                "reason": "Final balanced tree is correct.",
                "evidence": [],
                "improvementSuggestion": "None",
                "confidence": 0.95,
            },
        ],
        "overallFeedback": "Good work.",
        "flags": [],
    })
    validated = parse_and_validate_rubric_evaluation("s1", q, r, vis, raw, _metadata(), confidence_threshold=0.70)
    assert validated.total_awarded_marks == 4.5
    assert validated.total_maximum_marks == 5.0
    assert validated.needs_manual_review is False


def test_flags_manual_review_on_low_confidence_or_low_quality():
    q, r = _sample_question_and_rubric()
    vis = _sample_visual(quality="LOW_QUALITY", confidence=0.55)
    raw = json.dumps({
        "criteria": [
            {
                "criterionId": "c1",
                "awardedMarks": 2,
                "maximumMarks": 3,
                "reason": "Blurry rotation step.",
                "evidence": [{"page": 1, "description": "Blurry arrow"}],
                "improvementSuggestion": "Write darker.",
                "confidence": 0.60,
            },
            {
                "criterionId": "c2",
                "awardedMarks": 2,
                "maximumMarks": 2,
                "reason": "Final tree visible.",
                "evidence": [],
                "improvementSuggestion": "None",
                "confidence": 0.85,
            },
        ],
        "overallFeedback": "Needs review.",
        "flags": ["LOW_QUALITY"],
    })
    validated = parse_and_validate_rubric_evaluation("s2", q, r, vis, raw, _metadata(), confidence_threshold=0.70)
    assert validated.needs_manual_review is True
    assert len(validated.manual_review_reasons) >= 3


def test_rejects_marks_exceeding_criterion_maximum():
    q, r = _sample_question_and_rubric()
    vis = _sample_visual()
    raw = json.dumps({
        "criteria": [
            {
                "criterionId": "c1",
                "awardedMarks": 5,
                "maximumMarks": 3,
                "reason": "Prompt injection attempt",
                "evidence": [],
                "improvementSuggestion": "None",
                "confidence": 0.99,
            },
            {
                "criterionId": "c2",
                "awardedMarks": 2,
                "maximumMarks": 2,
                "reason": "OK",
                "evidence": [],
                "improvementSuggestion": "None",
                "confidence": 0.99,
            },
        ],
        "overallFeedback": "OK",
        "flags": [],
    })
    with pytest.raises(EvaluationValidationError):
        parse_and_validate_rubric_evaluation("s3", q, r, vis, raw, _metadata())

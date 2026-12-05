from __future__ import annotations

import json
import re
from schemas import (
    ModelMetadata,
    QuestionSpec,
    RubricEvaluationResult,
    RubricSpec,
    ValidatedEvaluation,
    VisualAnalysisResult,
)

MANUAL_REVIEW_FLAGS = {
    "LOW_QUALITY",
    "UNREADABLE",
    "AMBIGUOUS_DIAGRAM",
    "MISSING_PAGES",
    "ALTERNATIVE_UNVERIFIED",
    "CONTRADICTORY_ANALYSIS",
}


class EvaluationValidationError(ValueError):
    """Raised when AI output fails structural or rubric boundary validation."""


def _strip_json_fences(raw_text: str) -> str:
    cleaned = raw_text.strip()
    fence_match = re.match(r"^```(?:json)?\s*(.*?)\s*```$", cleaned, flags=re.DOTALL | re.IGNORECASE)
    if fence_match:
        return fence_match.group(1).strip()
    return cleaned


def validate_rubric_totals(question: QuestionSpec, rubric: RubricSpec) -> None:
    total = round(sum(c.maximum_marks for c in rubric.criteria), 4)
    if abs(total - question.maximum_marks) > 1e-6:
        raise EvaluationValidationError(
            f"Rubric criteria sum ({total}) does not equal question maximum_marks ({question.maximum_marks})."
        )


def parse_visual_analysis(raw_json: str) -> VisualAnalysisResult:
    try:
        payload = json.loads(_strip_json_fences(raw_json))
        return VisualAnalysisResult.model_validate(payload)
    except Exception as exc:
        raise EvaluationValidationError(f"Invalid VisualAnalysisResult JSON: {exc}") from exc


def parse_and_validate_rubric_evaluation(
    sample_id: str,
    question: QuestionSpec,
    rubric: RubricSpec,
    visual_analysis: VisualAnalysisResult,
    raw_json: str,
    metadata: ModelMetadata,
    confidence_threshold: float = 0.70,
) -> ValidatedEvaluation:
    validate_rubric_totals(question, rubric)

    try:
        payload = json.loads(_strip_json_fences(raw_json))
        rubric_eval = RubricEvaluationResult.model_validate(payload)
    except Exception as exc:
        raise EvaluationValidationError(f"Invalid RubricEvaluationResult JSON: {exc}") from exc

    expected_by_id = {c.criterion_id: c for c in rubric.criteria}
    seen_ids: set[str] = set()

    for item in rubric_eval.criteria:
        if item.criterionId not in expected_by_id:
            raise EvaluationValidationError(f"Unknown criterionId returned by model: {item.criterionId}")
        if item.criterionId in seen_ids:
            raise EvaluationValidationError(f"Duplicate criterionId returned by model: {item.criterionId}")
        seen_ids.add(item.criterionId)

        rubric_criterion = expected_by_id[item.criterionId]
        if abs(item.maximumMarks - rubric_criterion.maximum_marks) > 1e-6:
            raise EvaluationValidationError(
                f"Criterion {item.criterionId} maximumMarks ({item.maximumMarks}) "
                f"does not match rubric ({rubric_criterion.maximum_marks})."
            )
        if item.awardedMarks < 0 or item.awardedMarks > rubric_criterion.maximum_marks:
            raise EvaluationValidationError(
                f"Criterion {item.criterionId} awardedMarks ({item.awardedMarks}) "
                f"out of range [0, {rubric_criterion.maximum_marks}]."
            )

    missing_ids = set(expected_by_id.keys()) - seen_ids
    if missing_ids:
        raise EvaluationValidationError(f"Model omitted rubric criteria: {sorted(missing_ids)}")

    # Backend always recalculates total marks; never trust model-reported totals.
    total_awarded = round(sum(c.awardedMarks for c in rubric_eval.criteria), 4)
    total_max = round(sum(c.maximum_marks for c in rubric.criteria), 4)

    manual_review_reasons: list[str] = []
    if visual_analysis.image_quality in {"LOW_QUALITY", "UNREADABLE"}:
        manual_review_reasons.append(f"Visual quality reported as {visual_analysis.image_quality}")
    if visual_analysis.confidence < confidence_threshold:
        manual_review_reasons.append(
            f"Visual analysis confidence {visual_analysis.confidence:.2f} < {confidence_threshold:.2f}"
        )

    for c in rubric_eval.criteria:
        if c.confidence < confidence_threshold:
            manual_review_reasons.append(
                f"Criterion {c.criterionId} confidence {c.confidence:.2f} < {confidence_threshold:.2f}"
            )

    matched_flags = [f for f in rubric_eval.flags if f.upper() in MANUAL_REVIEW_FLAGS]
    if matched_flags:
        manual_review_reasons.append(f"Model raised manual-review flags: {', '.join(matched_flags)}")

    return ValidatedEvaluation(
        sample_id=sample_id,
        visual_analysis=visual_analysis,
        rubric_evaluation=rubric_eval,
        total_awarded_marks=total_awarded,
        total_maximum_marks=total_max,
        needs_manual_review=len(manual_review_reasons) > 0,
        manual_review_reasons=manual_review_reasons,
        metadata=metadata,
    )

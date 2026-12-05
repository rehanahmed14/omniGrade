from __future__ import annotations

import argparse
import json
import os
from datetime import datetime, timezone
from pathlib import Path
from dotenv import load_dotenv

from prompts import (
    PROMPT_VERSION,
    build_rubric_evaluation_prompt,
    build_visual_analysis_prompt,
)
from provider import ProviderUnavailableError, VisionProvider, create_provider
from schemas import ModelMetadata, QuestionSpec, RubricSpec, TeacherReference, ValidatedEvaluation
from validator import (
    EvaluationValidationError,
    parse_and_validate_rubric_evaluation,
    parse_visual_analysis,
    validate_rubric_totals,
)


def load_gold_samples(gold_dir: Path) -> list[tuple[Path, QuestionSpec, RubricSpec, TeacherReference, list[Path]]]:
    samples = []
    for sample_dir in sorted(p for p in gold_dir.iterdir() if p.is_dir()):
        q_path = sample_dir / "question.json"
        r_path = sample_dir / "rubric.json"
        t_path = sample_dir / "teacher_reference.json"
        if not (q_path.exists() and r_path.exists() and t_path.exists()):
            continue

        question = QuestionSpec.model_validate_json(q_path.read_text(encoding="utf-8"))
        rubric = RubricSpec.model_validate_json(r_path.read_text(encoding="utf-8"))
        teacher_ref = TeacherReference.model_validate_json(t_path.read_text(encoding="utf-8"))
        validate_rubric_totals(question, rubric)

        images = sorted(
            p for p in sample_dir.iterdir()
            if p.suffix.lower() in {".png", ".jpg", ".jpeg", ".webp"}
        )
        if not images:
            raise FileNotFoundError(f"No submission image found in {sample_dir}")

        samples.append((sample_dir, question, rubric, teacher_ref, images))
    return samples


def evaluate_once(
    provider: VisionProvider,
    sample_id: str,
    question: QuestionSpec,
    rubric: RubricSpec,
    images: list[Path],
    confidence_threshold: float,
    max_retries: int = 2,
) -> ValidatedEvaluation:
    vis_prompt = build_visual_analysis_prompt(question)
    vis_raw, vis_latency, vis_in, vis_out = provider.generate_json(vis_prompt, images)
    visual_analysis = parse_visual_analysis(vis_raw)

    rubric_prompt = build_rubric_evaluation_prompt(question, rubric, visual_analysis)
    last_error: Exception | None = None

    for _ in range(max_retries + 1):
        rub_raw, rub_latency, rub_in, rub_out = provider.generate_json(rubric_prompt, images)
        metadata = ModelMetadata(
            provider=provider.provider_name,
            model=provider.model_name,
            prompt_version=PROMPT_VERSION,
            rubric_version=rubric.version,
            latency_ms=vis_latency + rub_latency,
            input_tokens=(vis_in or 0) + (rub_in or 0) if (vis_in is not None or rub_in is not None) else None,
            output_tokens=(vis_out or 0) + (rub_out or 0) if (vis_out is not None or rub_out is not None) else None,
        )
        try:
            return parse_and_validate_rubric_evaluation(
                sample_id=sample_id,
                question=question,
                rubric=rubric,
                visual_analysis=visual_analysis,
                raw_json=rub_raw,
                metadata=metadata,
                confidence_threshold=confidence_threshold,
            )
        except EvaluationValidationError as exc:
            last_error = exc

    raise EvaluationValidationError(f"Failed validation after {max_retries + 1} attempts: {last_error}")


def compute_metrics(
    runs_by_sample: dict[str, list[ValidatedEvaluation]],
    refs_by_sample: dict[str, TeacherReference],
) -> dict[str, object]:
    total_criterion_checks = 0
    within_one_teacher = 0
    repeat_pairs = 0
    repeat_within_one = 0
    low_quality_expected = 0
    low_quality_flagged = 0
    deductions_total = 0
    deductions_with_evidence = 0

    for sample_id, evals in runs_by_sample.items():
        ref = refs_by_sample[sample_id]
        teacher_map = {c.criterion_id: c.awarded_marks for c in ref.criterion_scores}

        if ref.expected_manual_review:
            low_quality_expected += 1
            if any(ev.needs_manual_review for ev in evals):
                low_quality_flagged += 1

        first_run = evals[0]
        for crit in first_run.rubric_evaluation.criteria:
            total_criterion_checks += 1
            if abs(crit.awardedMarks - teacher_map[crit.criterionId]) <= 1.0:
                within_one_teacher += 1
            if crit.awardedMarks < crit.maximumMarks:
                deductions_total += 1
                if len(crit.evidence) > 0:
                    deductions_with_evidence += 1

        if len(evals) > 1:
            base_scores = {c.criterionId: c.awardedMarks for c in evals[0].rubric_evaluation.criteria}
            for other in evals[1:]:
                for c in other.rubric_evaluation.criteria:
                    repeat_pairs += 1
                    if abs(c.awardedMarks - base_scores[c.criterionId]) <= 1.0:
                        repeat_within_one += 1

    teacher_agreement_pct = (within_one_teacher / total_criterion_checks * 100.0) if total_criterion_checks else 0.0
    repeat_consistency_pct = (repeat_within_one / repeat_pairs * 100.0) if repeat_pairs else 0.0
    evidence_pct = (deductions_with_evidence / deductions_total * 100.0) if deductions_total else 100.0

    return {
        "samples_evaluated": len(runs_by_sample),
        "criterion_agreement_within_1_mark_pct": round(teacher_agreement_pct, 2),
        "repeat_run_consistency_within_1_mark_pct": round(repeat_consistency_pct, 2),
        "low_quality_expected": low_quality_expected,
        "low_quality_flagged": low_quality_flagged,
        "deductions_with_evidence_pct": round(evidence_pct, 2),
        "meets_teacher_target_75_pct": teacher_agreement_pct >= 75.0,
        "meets_repeat_target_90_pct": repeat_consistency_pct >= 90.0,
    }


def main() -> int:
    load_dotenv(Path(__file__).resolve().parent.parent / ".env")

    parser = argparse.ArgumentParser(description="omniGrade Phase 0 AI Feasibility Benchmark")
    parser.add_argument("--gold-dir", type=Path, default=Path(__file__).resolve().parent / "gold_set")
    parser.add_argument("--runs", type=int, default=3, help="Repeat runs per sample for consistency testing")
    parser.add_argument("--provider", type=str, default=os.getenv("AI_PROVIDER", "gemini"))
    parser.add_argument("--model", type=str, default=os.getenv("AI_MODEL", "gemini-3.5-flash-lite"))
    parser.add_argument(
        "--confidence-threshold",
        type=float,
        default=float(os.getenv("MANUAL_REVIEW_CONFIDENCE_THRESHOLD", "0.70")),
    )
    parser.add_argument(
        "--dry-run",
        action="store_true",
        help="Validate gold-set structure and rubrics without calling an external AI provider.",
    )
    parser.add_argument("--limit", type=int, default=0, help="Optional max number of samples to evaluate (0 = all)")
    args = parser.parse_args()

    samples = load_gold_samples(args.gold_dir)
    if args.limit > 0:
        samples = samples[: args.limit]
    print(f"Loaded {len(samples)} gold-set samples from {args.gold_dir}")

    if args.dry_run:
        synthetic_count = sum(1 for _, _, _, ref, _ in samples if ref.is_synthetic_demo)
        print(
            json.dumps(
                {
                    "mode": "DRY_RUN_NO_AI_EVALUATION",
                    "samples_validated": len(samples),
                    "synthetic_starter_samples": synthetic_count,
                    "note": "No AI model was called. Set GEMINI_API_KEY and run without --dry-run for live benchmark.",
                },
                indent=2,
            )
        )
        return 0

    try:
        provider = create_provider(args.provider, args.model)
    except ProviderUnavailableError as exc:
        print(f"AI evaluation unavailable: {exc}")
        return 2

    runs_by_sample: dict[str, list[ValidatedEvaluation]] = {}
    refs_by_sample: dict[str, TeacherReference] = {}
    failures: list[dict[str, str]] = []

    for _, question, rubric, ref, images in samples:
        refs_by_sample[ref.sample_id] = ref
        runs_by_sample[ref.sample_id] = []
        for run_idx in range(1, args.runs + 1):
            try:
                result = evaluate_once(
                    provider=provider,
                    sample_id=ref.sample_id,
                    question=question,
                    rubric=rubric,
                    images=images,
                    confidence_threshold=args.confidence_threshold,
                )
                runs_by_sample[ref.sample_id].append(result)
                print(
                    f"[{ref.sample_id}] run {run_idx}/{args.runs}: "
                    f"{result.total_awarded_marks}/{result.total_maximum_marks} "
                    f"(manual_review={result.needs_manual_review})"
                )
            except Exception as exc:
                failures.append({"sample_id": ref.sample_id, "run": str(run_idx), "error": str(exc)})
                print(f"[{ref.sample_id}] run {run_idx}/{args.runs} FAILED: {exc}")

    completed = {k: v for k, v in runs_by_sample.items() if v}
    summary = compute_metrics(completed, refs_by_sample)
    report = {
        "timestamp": datetime.now(timezone.utc).isoformat(),
        "provider": args.provider,
        "model": args.model,
        "prompt_version": PROMPT_VERSION,
        "runs_per_sample": args.runs,
        "summary": summary,
        "failures": failures,
    }

    results_dir = Path(__file__).resolve().parent / "results"
    results_dir.mkdir(parents=True, exist_ok=True)
    out_file = results_dir / f"benchmark_{datetime.now(timezone.utc).strftime('%Y%m%d_%H%M%S')}.json"
    out_file.write_text(json.dumps(report, indent=2), encoding="utf-8")
    print(f"\nBenchmark summary saved to {out_file}")
    print(json.dumps(summary, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

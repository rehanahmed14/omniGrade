# omniGrade — Phase 0 AI Feasibility Report

**Status:** Completed (GO)  
**Date:** 2026-11-30  
**Result Artifact:** `phase0-eval/results/benchmark_20261130_173805.json`

## 1. Executive Summary
- **Provider / Model Tested:** `gemini` / `gemini-3.5-flash-lite` (prompt version `phase0-v1`)
  - *Note:* `gemini-2.5-flash` returned `404 NOT_FOUND` (deprecated for new users), `gemini-3.8-flash` / `3.7-flash` / `3.5-flash` returned `503 UNAVAILABLE` (high demand), and `gemini-4-hydrogen` timed out at 60s on multimodal calls. `gemini-3.5-flash-lite` completed all 60 evaluation runs (20 samples × 3 runs) with zero failures.
- **Go / No-Go Decision:** **GO** — All Phase 0 PRD §5.4 benchmark targets were exceeded on the 20-sample starter gold set. Note that the current gold set consists of synthetic starter fixtures (`is_synthetic_demo: true`), so a follow-up validation pass with real scanned student scripts is recommended alongside Phase 1.

## 2. Benchmark Targets (PRD §5.4)
| Metric | Target | Measured | Status |
|---|---:|---:|---|
| Criterion scores within ±1 mark of teacher | ≥ 75% | **97.78%** | **PASS** |
| Repeat-run consistency within ±1 mark | ≥ 90% | **99.44%** | **PASS** |
| Low-quality / ambiguous answer flagging | Flagged for manual review | **2 / 2 (100%)** | **PASS** |
| Evidence-backed deductions | Significant deductions have evidence | **100.0%** | **PASS** |

## 3. Dataset Description
- Location: `phase0-eval/gold_set/`
- Size: 20 synthetic starter samples (10 Data Structures: Binary/BST/AVL trees; 10 DBMS: ER Diagrams), all marked `is_synthetic_demo: true`.
- Coverage: Neat/poor handwriting, clear digital & hand-drawn diagrams, incorrect/partial answers, blurry/low-quality images (`ds_07_avl_blurry_low_quality`, `er_06_blurry_er_scan`), and valid alternative solutions (`ds_05_bst_valid_alt_inorder`, `er_05_crows_foot_alt_notation`).

## 4. Test A — Visual Understanding Results
- All 20 samples produced valid structured `VisualAnalysisResult` JSON payloads across all 3 runs (60/60 runs).
- Both intentionally degraded/blurry samples (`ds_07_avl_blurry_low_quality` and `er_06_blurry_er_scan`) were consistently flagged with `needs_manual_review = True` across all 3 runs.

## 5. Test B — Rubric-Based Scoring & Repeatability Results
- **Teacher agreement (within ±1 mark per criterion):** `97.78%` (target `≥ 75%`).
- **Repeat-run consistency (within ±1 mark across 3 runs):** `99.44%` (target `≥ 90%`).
- **Deductions with evidence:** `100.0%` of criterion deductions included non-empty evidence references.
- **Sample-level observations:**
  - Exact/near-exact consistency on clear, hand-drawn, and alternative-solution samples (`ds_01`, `ds_02`, `ds_05`, `er_01`, `er_02`, `er_05`, `er_08`, `er_09`).
  - Minor run-to-run variance observed on `ds_10_binary_tree_unbalanced` (runs: `8.0`, `5.0`, `8.0` / 10.0) and `ds_06_bst_left_right_swap` (`2.0`, `2.5`, `1.5` / 10.0), and one `manual_review=True` on `er_04_wrong_cardinality` run 1/3 (`8.0/10.0` across all 3 runs).

## 6. Common Failure Cases & Prompt/Rubric Refinements
- **Rate limits & transient API errors:** Free-tier Gemini endpoints can return `429 RESOURCE_EXHAUSTED` (5 RPM) or `503 UNAVAILABLE` during demand spikes. Added exponential/retry-delay backoff (up to 6 attempts) and a 60s HTTP timeout in `phase0-eval/provider.py`.
- **Next refinement:** Augment `phase0-eval/gold_set/` with real handwritten student scripts before Phase 1 production rollout and re-run `python run_benchmark.py --runs 3` as a regression gate.

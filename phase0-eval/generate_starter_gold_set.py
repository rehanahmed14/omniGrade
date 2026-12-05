"""Generates 20 synthetic starter gold-set samples (10 Data Structures, 10 ER Diagrams)
for Phase 0 pipeline verification.

NOTE: Every sample generated here is explicitly flagged with `"is_synthetic_demo": true`
in teacher_reference.json. Replace or augment these with real student handwritten
scripts and diagrams before finalizing the Phase 0 Go/No-Go decision.
"""
from __future__ import annotations

import json
import random
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter

GOLD_DIR = Path(__file__).resolve().parent / "gold_set"


def _draw_tree_image(
    out_path: Path,
    title: str,
    nodes: list[tuple[int, int, str]],
    edges: list[tuple[tuple[int, int], tuple[int, int]]],
    annotations: list[str],
    hand_drawn: bool = False,
    blur: bool = False,
) -> None:
    img = Image.new("RGB", (900, 620), (250, 249, 245))
    draw = ImageDraw.Draw(img)
    rng = random.Random(hash(out_path.name))

    draw.text((24, 20), title, fill=(30, 30, 35))
    for i, note in enumerate(annotations):
        draw.text((24, 52 + i * 22), note, fill=(60, 65, 80))

    def j(val: int) -> int:
        return val + (rng.randint(-4, 4) if hand_drawn else 0)

    for (x1, y1), (x2, y2) in edges:
        draw.line([(j(x1), j(y1)), (j(x2), j(y2))], fill=(45, 55, 72), width=3)

    r = 26
    for x, y, label in nodes:
        cx, cy = j(x), j(y)
        draw.ellipse([(cx - r, cy - r), (cx + r, cy + r)], fill=(255, 255, 255), outline=(30, 41, 59), width=3)
        draw.text((cx - 10, cy - 8), label, fill=(15, 23, 42))

    if blur:
        img = img.filter(ImageFilter.GaussianBlur(radius=4.5))
    img.save(out_path)


def _draw_er_image(
    out_path: Path,
    title: str,
    entities: list[tuple[int, int, str, list[str]]],
    relationships: list[tuple[int, int, str, tuple[int, int], tuple[int, int], str, str]],
    hand_drawn: bool = False,
    blur: bool = False,
) -> None:
    img = Image.new("RGB", (960, 620), (250, 249, 245))
    draw = ImageDraw.Draw(img)
    rng = random.Random(hash(out_path.name))

    def j(val: int) -> int:
        return val + (rng.randint(-4, 4) if hand_drawn else 0)

    draw.text((24, 20), title, fill=(30, 30, 35))

    for rx, ry, rname, p1, p2, c1, c2 in relationships:
        draw.line([(j(p1[0]), j(p1[1])), (j(rx), j(ry))], fill=(45, 55, 72), width=2)
        draw.line([(j(rx), j(ry)), (j(p2[0]), j(p2[1]))], fill=(45, 55, 72), width=2)
        diamond = [(j(rx), j(ry - 28)), (j(rx + 48), j(ry)), (j(rx), j(ry + 28)), (j(rx - 48), j(ry))]
        draw.polygon(diamond, fill=(241, 245, 249), outline=(30, 41, 59))
        draw.text((j(rx - 26), j(ry - 8)), rname, fill=(15, 23, 42))
        draw.text(((p1[0] + rx) // 2, (p1[1] + ry) // 2 - 14), c1, fill=(180, 30, 30))
        draw.text(((p2[0] + rx) // 2, (p2[1] + ry) // 2 - 14), c2, fill=(180, 30, 30))

    for ex, ey, ename, attrs in entities:
        x0, y0, x1, y1 = j(ex - 75), j(ey - 28), j(ex + 75), j(ey + 28)
        draw.rectangle([(x0, y0), (x1, y1)], fill=(255, 255, 255), outline=(30, 41, 59), width=3)
        draw.text((x0 + 16, y0 + 18), ename, fill=(15, 23, 42))
        for idx, attr in enumerate(attrs):
            draw.text((x0 + 6, y1 + 10 + idx * 18), f"- {attr}", fill=(51, 65, 85))

    if blur:
        img = img.filter(ImageFilter.GaussianBlur(radius=4.5))
    img.save(out_path)


def _write_sample(
    sample_id: str,
    question: dict,
    rubric: dict,
    teacher_ref: dict,
) -> Path:
    sdir = GOLD_DIR / sample_id
    sdir.mkdir(parents=True, exist_ok=True)
    (sdir / "question.json").write_text(json.dumps(question, indent=2), encoding="utf-8")
    (sdir / "rubric.json").write_text(json.dumps(rubric, indent=2), encoding="utf-8")
    (sdir / "teacher_reference.json").write_text(json.dumps(teacher_ref, indent=2), encoding="utf-8")
    return sdir


def main() -> None:
    GOLD_DIR.mkdir(parents=True, exist_ok=True)

    ds_specs = [
        ("ds_01_avl_correct_digital", "clear_digital", False, [3, 2, 2, 2, 1], False, []),
        ("ds_02_avl_correct_handdrawn", "hand_drawn_neat", True, [3, 2, 2, 2, 1], False, []),
        ("ds_03_avl_missing_bf", "partial_credit", False, [3, 2, 0, 2, 1], False, []),
        ("ds_04_avl_wrong_rotation", "incorrect_diagram", True, [3, 1, 1, 0, 0], False, []),
        ("ds_05_bst_valid_alt_inorder", "alternative_valid", True, [3, 2, 2, 2, 1], False, []),
        ("ds_06_bst_left_right_swap", "incorrect_diagram", False, [2, 0, 1, 1, 0], False, []),
        ("ds_07_avl_blurry_low_quality", "blurry_low_quality", True, [2, 1, 1, 1, 1], True, ["LOW_QUALITY"]),
        ("ds_08_bst_partial_nodes", "partial_credit", True, [2, 1, 1, 1, 0], False, []),
        ("ds_09_avl_double_lr_rotation", "hand_drawn_neat", True, [3, 2, 2, 2, 1], False, []),
        ("ds_10_binary_tree_unbalanced", "incorrect_diagram", False, [3, 1, 0, 0, 0], False, []),
    ]

    for sid, cat, hand_drawn, scores, is_blur, flags in ds_specs:
        q = {
            "question_id": f"q_{sid}",
            "domain": "DATA_STRUCTURES",
            "title": "AVL / BST Tree Construction",
            "description": "Construct a balanced AVL tree by inserting keys 10, 20, 30, 40, 50 and show balance factors.",
            "maximum_marks": 10,
            "expected_concepts": ["BST property", "Balance factors", "RR/LL rotations", "Final balanced tree"],
            "reference_answer": "Root 20 with left 10, right 40 (children 30, 50)."
        }
        r = {
            "rubric_id": f"rub_{sid}",
            "version": 1,
            "criteria": [
                {"criterion_id": "c1", "name": "Node insertion", "description": "Correct BST insertion order", "maximum_marks": 3},
                {"criterion_id": "c2", "name": "Tree structure", "description": "Valid parent-child & left/right links", "maximum_marks": 2},
                {"criterion_id": "c3", "name": "Balance factors", "description": "Accurate BF annotations", "maximum_marks": 2},
                {"criterion_id": "c4", "name": "Rotation correctness", "description": "Correct RR/LL/LR/RL rotation", "maximum_marks": 2},
                {"criterion_id": "c5", "name": "Final balanced tree", "description": "All nodes satisfy |BF| <= 1", "maximum_marks": 1},
            ],
        }
        t = {
            "sample_id": sid,
            "is_synthetic_demo": True,
            "sample_category": cat,
            "expected_manual_review": is_blur,
            "expected_flags": flags,
            "visual_ground_truth": ["Root 20", "Left 10", "Right 40", "40->30", "40->50"],
            "criterion_scores": [
                {"criterion_id": f"c{i+1}", "awarded_marks": sc, "notes": f"Starter reference ({cat})"}
                for i, sc in enumerate(scores)
            ],
            "total_marks": sum(scores),
        }
        sdir = _write_sample(sid, q, r, t)
        nodes = [(450, 140, "20"), (280, 270, "10"), (620, 270, "40"), (520, 410, "30"), (720, 410, "50")]
        edges = [((450, 140), (280, 270)), ((450, 140), (620, 270)), ((620, 270), (520, 410)), ((620, 270), (720, 410))]
        if "wrong_rotation" in sid or "left_right_swap" in sid:
            nodes = [(450, 140, "10"), (620, 270, "20"), (720, 410, "30")]
            edges = [((450, 140), (620, 270)), ((620, 270), (720, 410))]
        _draw_tree_image(
            sdir / "submission.png",
            f"Sample: {sid} ({cat})",
            nodes,
            edges,
            ["Insert: 10, 20, 30, 40, 50", "BF(20)=-1, BF(40)=0" if scores[2] > 0 else "BF omitted"],
            hand_drawn=hand_drawn,
            blur=is_blur,
        )

    er_specs = [
        ("er_01_university_clear", "clear_digital", False, [3, 3, 2, 2], False, []),
        ("er_02_university_handdrawn", "hand_drawn_neat", True, [3, 3, 2, 2], False, []),
        ("er_03_missing_primary_keys", "partial_credit", False, [3, 1, 2, 2], False, []),
        ("er_04_wrong_cardinality", "incorrect_diagram", True, [3, 3, 0, 1], False, []),
        ("er_05_crows_foot_alt_notation", "alternative_valid", True, [3, 3, 2, 2], False, []),
        ("er_06_blurry_er_scan", "blurry_low_quality", True, [2, 2, 1, 1], True, ["LOW_QUALITY"]),
        ("er_07_missing_fk_relationship", "partial_credit", False, [3, 2, 1, 1], False, []),
        ("er_08_weak_entity_hospital", "hand_drawn_neat", True, [3, 3, 2, 2], False, []),
        ("er_09_ecommerce_many_to_many", "clear_digital", False, [3, 3, 2, 2], False, []),
        ("er_10_disconnected_entity", "incorrect_diagram", True, [2, 2, 0, 0], False, []),
    ]

    for sid, cat, hand_drawn, scores, is_blur, flags in er_specs:
        q = {
            "question_id": f"q_{sid}",
            "domain": "ER_DIAGRAM",
            "title": "University / Domain ER Diagram",
            "description": "Draw an ER diagram showing entities, attributes, primary/foreign keys, relationships, and cardinalities.",
            "maximum_marks": 10,
            "expected_concepts": ["Entities", "Attributes & PK/FK", "Relationships", "Cardinality (1:N / M:N)"],
            "reference_answer": "Student(PK student_id, name) enrolls in (M:N) Course(PK course_id, title)."
        }
        r = {
            "rubric_id": f"rub_{sid}",
            "version": 1,
            "criteria": [
                {"criterion_id": "c1", "name": "Entities", "description": "All required entities present", "maximum_marks": 3},
                {"criterion_id": "c2", "name": "Attributes & Keys", "description": "Attributes and PK/FK marked", "maximum_marks": 3},
                {"criterion_id": "c3", "name": "Cardinality", "description": "Correct 1:1 / 1:N / M:N notation", "maximum_marks": 2},
                {"criterion_id": "c4", "name": "Consistency", "description": "Coherent relationship naming and links", "maximum_marks": 2},
            ],
        }
        t = {
            "sample_id": sid,
            "is_synthetic_demo": True,
            "sample_category": cat,
            "expected_manual_review": is_blur,
            "expected_flags": flags,
            "visual_ground_truth": ["Entity Student", "Entity Course", "Relationship Enrolls", "Cardinality M:N"],
            "criterion_scores": [
                {"criterion_id": f"c{i+1}", "awarded_marks": sc, "notes": f"Starter reference ({cat})"}
                for i, sc in enumerate(scores)
            ],
            "total_marks": sum(scores),
        }
        sdir = _write_sample(sid, q, r, t)
        entities = [
            (220, 260, "STUDENT", ["student_id (PK)" if scores[1] >= 2 else "student_id", "name"]),
            (740, 260, "COURSE", ["course_id (PK)" if scores[1] >= 2 else "course_id", "title"]),
        ]
        rels = [(480, 260, "ENROLLS", (295, 260), (665, 260), "M" if scores[2] > 0 else "?", "N" if scores[2] > 0 else "?")]
        if "disconnected" in sid:
            rels = []
        _draw_er_image(
            sdir / "submission.png",
            f"Sample: {sid} ({cat})",
            entities,
            rels,
            hand_drawn=hand_drawn,
            blur=is_blur,
        )

    print(f"Generated {len(ds_specs) + len(er_specs)} starter gold-set samples in {GOLD_DIR}")


if __name__ == "__main__":
    main()

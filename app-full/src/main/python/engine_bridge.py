"""Android Chaquopy bridge for the 100% offline 2BAC PC Mental Strategy & CAS Engine."""

from __future__ import annotations

import json
import traceback
from typing import Any

from engine import (
    AnswerKind,
    Chapter,
    Difficulty,
    INITIAL_MASTERY,
    TIME_BENCHMARKS,
    Technique,
    build_strategy_plan,
    classify_fluency,
    compute_effective_mastery,
    compute_next_review_iso,
    evaluate_outcome,
    generate_adaptive_exercise,
    generate_exercise,
    get_curriculum_status,
    get_tool_catalog,
    grade_strategy_answer,
    grade_student_answer,
    parse_seed,
)
from engine.mental_chain import build_highlighted_latex, build_mental_chain
from engine.readiness import evaluate_readiness
from engine.ast_cas import (
    classify_indeterminate_form,
    diagnose_form_ast,
    transform_ast_local,
    verify_step_oracle,
)
from engine.sandbox import (
    apply_sandbox_action,
    create_custom_sandbox_session,
    create_sandbox_session,
    get_sandbox_options,
)
from engine.twins import generate_twin_exercise


def _enrich_exercise(ex: Any) -> dict[str, Any]:
    if ex.strategy is None:
        ex.strategy = build_strategy_plan(ex)
    ex_dict = ex.to_dict()
    ex_dict["strategy_hints"] = ex.strategy.get("strategy_hints", [])
    ex_dict["mental_chain"] = build_mental_chain(ex, ex.strategy)
    ex_dict["highlighted"] = build_highlighted_latex(ex, ex.strategy)
    _attach_benchmarks(ex_dict)
    return ex_dict


def _safe_loads(raw: str | None, default: Any) -> Any:
    if not raw:
        return default
    try:
        val = json.loads(raw)
        return val
    except Exception:
        return default


def _attach_benchmarks(ex_dict: dict[str, Any]) -> None:
    diff_int = int(ex_dict.get("difficulty") or 1)
    diff_enum = Difficulty(diff_int) if diff_int in (1, 2, 3) else Difficulty.INTERMEDIATE
    bench = TIME_BENCHMARKS[diff_enum]
    ex_dict["target_fast_sec"] = int(bench["fast"])
    ex_dict["target_normal_sec"] = int(bench["normal"])


def get_tool_catalog_json() -> str:
    """Return the official bilingual Limits & Sequences strategy tool catalog."""
    try:
        return json.dumps({
            "status": "ok",
            "catalog": get_tool_catalog(),
            "benchmarks": {
                str(int(d)): {"fast": int(b["fast"]), "normal": int(b["normal"]), "slow": int(b["slow"])}
                for d, b in TIME_BENCHMARKS.items()
            },
        })
    except Exception as exc:
        return json.dumps({"status": "error", "error": str(exc)})


def generate_exercise_json(
    technique: str | None,
    difficulty: int,
    explicit_seed: str | None,
    mastery_json: str | None = None,
    chapter: str | None = "limits",
    total_solved: int = 0,
    solved_by_chapter_json: str | None = None,
    recent_history_json: str | None = None,
    sub_pattern_json: str | None = None,
    exclude_seeds_json: str | None = None,
    avoid_exprs_json: str | None = None,
) -> str:
    """Generate or replay a SymPy-verified exercise with exact strategy blueprint & adaptive plan."""
    try:
        clean_seed = (explicit_seed or "").strip().upper()
        plan_dict: dict[str, Any] | None = None

        if clean_seed:
            ex = generate_exercise(seed=clean_seed)
        else:
            tech = None
            if technique and technique != "adaptive":
                try:
                    tech = Technique(technique)
                except Exception:
                    tech = None

            diff = Difficulty(difficulty) if difficulty in (1, 2, 3) else None

            try:
                chap = Chapter(chapter) if chapter else Chapter.LIMITS
            except Exception:
                chap = Chapter.LIMITS

            mastery_rows: dict[str, dict[str, Any]] = {}
            raw_map = _safe_loads(mastery_json, {})
            if isinstance(raw_map, dict):
                for k, v in raw_map.items():
                    if isinstance(v, dict):
                        mastery_rows[str(k)] = v
                    else:
                        mastery_rows[str(k)] = {"mastery": float(v), "attempts": 1, "correct": 0}

            parsed_sp = _safe_loads(sub_pattern_json, [])
            sub_pattern_rows = parsed_sp if isinstance(parsed_sp, list) else []

            parsed_hist = _safe_loads(recent_history_json, [])
            recent_history = parsed_hist if isinstance(parsed_hist, list) else []

            parsed_sc = _safe_loads(solved_by_chapter_json, None)
            solved_by_chapter = (
                {str(k): int(v) for k, v in parsed_sc.items()}
                if isinstance(parsed_sc, dict)
                else None
            )

            parsed_ex = _safe_loads(exclude_seeds_json, None)
            exclude_seeds = {str(s) for s in parsed_ex} if isinstance(parsed_ex, list) else None

            parsed_ae = _safe_loads(avoid_exprs_json, None)
            avoid_exprs = {str(s) for s in parsed_ae} if isinstance(parsed_ae, list) else None

            ex, plan = generate_adaptive_exercise(
                mastery_rows=mastery_rows,
                sub_pattern_rows=sub_pattern_rows,
                recent_history=recent_history,
                total_solved=int(total_solved or 0),
                chapter=chap,
                solved_by_chapter=solved_by_chapter,
                requested_technique=tech,
                requested_difficulty=diff,
                exclude_seeds=exclude_seeds,
                avoid_exprs=avoid_exprs,
            )
            plan_dict = {
                "mode": plan.mode,
                "reason": plan.reason.to_dict(),
            }

        ex_dict = _enrich_exercise(ex)
        if plan_dict is not None:
            ex_dict["coach"] = plan_dict

        return json.dumps({
            "status": "ok",
            "exercise": ex_dict,
        })
    except Exception as exc:
        return json.dumps({
            "status": "error",
            "error": str(exc),
            "traceback": traceback.format_exc(),
        })


def grade_strategy_json(seed: str, tools_json: str) -> str:
    """Grade student's ordered strategy tool list against the seed's exact DAG blueprint."""
    try:
        clean_seed = seed.strip().upper()
        ex = generate_exercise(seed=clean_seed)
        if ex.strategy is None:
            ex.strategy = build_strategy_plan(ex)
        raw_tools = _safe_loads(tools_json, [])
        submitted = [str(t) for t in raw_tools] if isinstance(raw_tools, list) else []
        res = grade_strategy_answer(submitted, ex.strategy)
        return json.dumps({
            "status": "ok",
            "grade": res,
            "strategy": ex.strategy,
        })
    except Exception as exc:
        return json.dumps({
            "status": "error",
            "error": str(exc),
            "traceback": traceback.format_exc(),
        })


def evaluate_outcome_json(
    base_mastery: float,
    attempts_in_tech: int,
    difficulty: int,
    is_correct: bool,
    solution_viewed: bool,
    hints_used: int,
    wrong_attempts_before: int,
    solve_time_sec: float,
    current_streak: int,
    prev_consecutive_ok: int = 0,
) -> str:
    """Run the exact adaptive.py outcome evaluator & SM-2 interval scheduler."""
    try:
        diff_enum = Difficulty(int(difficulty)) if int(difficulty) in (1, 2, 3) else Difficulty.INTERMEDIATE
        time_opt = float(solve_time_sec) if solve_time_sec and float(solve_time_sec) > 0 else None
        ev = evaluate_outcome(
            base_mastery=float(base_mastery),
            attempts_in_tech=int(attempts_in_tech),
            difficulty=diff_enum,
            is_correct=bool(is_correct),
            solution_viewed=bool(solution_viewed),
            hints_used=int(hints_used),
            wrong_attempts_before=int(wrong_attempts_before),
            solve_time_sec=time_opt,
            current_streak=int(current_streak),
            prev_consecutive_ok=int(prev_consecutive_ok),
        )
        return json.dumps({
            "status": "ok",
            "outcome": {
                "quality": ev.quality,
                "new_mastery": ev.new_mastery,
                "delta": ev.delta,
                "fluency": ev.fluency.to_dict(),
                "interval_hours": ev.interval_hours,
                "consecutive_ok": ev.consecutive_ok,
                "next_review_at": compute_next_review_iso(ev.interval_hours),
            },
        })
    except Exception as exc:
        return json.dumps({"status": "error", "error": str(exc), "traceback": traceback.format_exc()})


def classify_fluency_json(
    difficulty: int,
    is_correct: bool,
    solution_viewed: bool,
    hints_used: int,
    wrong_attempts: int,
    solve_time_sec: float,
) -> str:
    try:
        diff_enum = Difficulty(int(difficulty)) if int(difficulty) in (1, 2, 3) else Difficulty.INTERMEDIATE
        time_opt = float(solve_time_sec) if solve_time_sec and float(solve_time_sec) > 0 else None
        flu = classify_fluency(
            difficulty=diff_enum,
            is_correct=bool(is_correct),
            solution_viewed=bool(solution_viewed),
            hints_used=int(hints_used),
            wrong_attempts=int(wrong_attempts),
            solve_time_sec=time_opt,
        )
        return json.dumps({"status": "ok", "fluency": flu.to_dict()})
    except Exception as exc:
        return json.dumps({"status": "error", "error": str(exc)})


def get_curriculum_status_json(
    mastery_json: str,
    total_solved: int,
    solved_by_chapter_json: str | None = None,
) -> str:
    """Compute exact progressive curriculum unlocks & forgetting-curve effective mastery."""
    try:
        raw_map = _safe_loads(mastery_json, {})
        mastery_rows: dict[str, dict[str, Any]] = raw_map if isinstance(raw_map, dict) else {}
        parsed_sc = _safe_loads(solved_by_chapter_json, None)
        solved_by_chapter = (
            {str(k): int(v) for k, v in parsed_sc.items()}
            if isinstance(parsed_sc, dict)
            else None
        )
        status = get_curriculum_status(mastery_rows, int(total_solved or 0), solved_by_chapter=solved_by_chapter)

        out: dict[str, Any] = {}
        for tech, info in status.items():
            row = mastery_rows.get(tech.value) or {}
            raw_m = float(row.get("mastery", INITIAL_MASTERY))
            eff_m = compute_effective_mastery(raw_m, row.get("last_practiced_at"))
            out[tech.value] = {
                "unlocked": bool(info["unlocked"]),
                "stage": int(info["stage"]),
                "hint": info["hint"].to_dict(),
                "effective_mastery": eff_m,
            }
        return json.dumps({"status": "ok", "curriculum": out})
    except Exception as exc:
        return json.dumps({"status": "error", "error": str(exc), "traceback": traceback.format_exc()})


def grade_answer_json(
    student_answer: str,
    expected_sympy_str: str,
    answer_kind: str = "constant",
) -> str:
    """Legacy symbolic grading endpoint kept available if needed for verification."""
    try:
        try:
            kind = AnswerKind(answer_kind)
        except Exception:
            kind = AnswerKind.CONSTANT

        res = grade_student_answer(
            student_answer,
            expected_sympy_str,
            answer_kind=kind,
        )
        return json.dumps({
            "status": "ok",
            "grade": res.to_dict(),
        })
    except Exception as exc:
        return json.dumps({
            "status": "error",
            "error": str(exc),
            "traceback": traceback.format_exc(),
        })


def is_valid_seed(seed: str | None) -> bool:
    """Check if the seed string matches standard 2BAC limits/sequences seed structure."""
    if not seed:
        return False
    return parse_seed(seed.strip().upper()) is not None


def get_hint_json(seed: str, hint_index: int) -> str:
    """Retrieve NON-SPOILING diagnostic hint for mental strategy recognition."""
    try:
        clean_seed = seed.strip().upper()
        ex = generate_exercise(seed=clean_seed)
        if ex.strategy is None:
            ex.strategy = build_strategy_plan(ex)
        s_hints = ex.strategy.get("strategy_hints") or []
        if not s_hints:
            return json.dumps({"status": "error", "error": "No hints available"})
        idx = min(max(0, hint_index), len(s_hints) - 1)
        return json.dumps({
            "status": "ok",
            "hint": s_hints[idx],
        })
    except Exception as exc:
        return json.dumps({"status": "error", "error": str(exc)})


def generate_twin_json(source_seed: str) -> str:
    """Generate a SymPy-verified adversarial twin contrasting visually with source_seed."""
    try:
        clean_seed = source_seed.strip().upper()
        twin_ex, twin_note = generate_twin_exercise(clean_seed)
        ex_dict = _enrich_exercise(twin_ex)
        ex_dict["twin_note"] = twin_note
        return json.dumps({
            "status": "ok",
            "exercise": ex_dict,
        })
    except Exception as exc:
        return json.dumps({
            "status": "error",
            "error": str(exc),
            "traceback": traceback.format_exc(),
        })


def evaluate_readiness_json(
    chapter: str,
    mastery_json: str,
    recent_history_json: str,
    order_confusions_json: str | None = None,
) -> str:
    """Compute strict No-Mercy Boss Gate readiness verdict."""
    try:
        mastery_rows = _safe_loads(mastery_json, {})
        hist_rows = _safe_loads(recent_history_json, [])
        ord_rows = _safe_loads(order_confusions_json, [])
        res = evaluate_readiness(
            chapter=chapter or "limits",
            mastery_rows=mastery_rows if isinstance(mastery_rows, dict) else {},
            history_rows=hist_rows if isinstance(hist_rows, list) else [],
            order_confusions=ord_rows if isinstance(ord_rows, list) else [],
        )
        return json.dumps({"status": "ok", "readiness": res})
    except Exception as exc:
        return json.dumps({"status": "error", "error": str(exc), "traceback": traceback.format_exc()})


def get_solution_json(seed: str) -> str:
    """Retrieve ordered strategy blueprint, highlighted KaTeX, AND optional SymPy CAS proof."""
    try:
        clean_seed = seed.strip().upper()
        ex = generate_exercise(seed=clean_seed)
        if ex.strategy is None:
            ex.strategy = build_strategy_plan(ex)
        return json.dumps({
            "status": "ok",
            "solution": {
                "answer_latex": ex.answer_latex,
                "answer_sympy_str": ex.answer_sympy_str,
                "indeterminate_form": ex.indeterminate_form,
                "steps": [s.to_dict() for s in ex.steps],
                "strategy": ex.strategy,
                "highlighted": build_highlighted_latex(ex, ex.strategy),
                "algebra_hints": [h.to_dict() for h in ex.hints],
            },
        })
    except Exception as exc:
        return json.dumps({"status": "error", "error": str(exc)})


# ==================== INTERACTIVE CAS SANDBOX ('LAB') BRIDGE ====================

def create_sandbox_json(
    technique: str = "poly_factor",
    difficulty: int = 1,
    explicit_seed: str | None = None,
) -> str:
    """Create a fresh zero-pressure Sandbox session + dynamic options."""
    try:
        sess = create_sandbox_session(
            technique=technique or "poly_factor",
            difficulty=int(difficulty or 1),
            explicit_seed=explicit_seed,
        )
        opts = get_sandbox_options(sess["state"])
        return json.dumps({
            "status": "ok",
            "session": sess,
            "options": opts,
        })
    except Exception as exc:
        return json.dumps({
            "status": "error",
            "error": str(exc),
            "traceback": traceback.format_exc(),
        })


def create_custom_sandbox_json(
    expr_raw: str,
    point_raw: str = "0",
    side_raw: str = "both",
    var_name: str = "x",
) -> str:
    """Create a fresh Open Lab Sandbox session from ANY user-typed limit."""
    try:
        sess = create_custom_sandbox_session(
            expr_raw=expr_raw or "",
            point_raw=point_raw or "0",
            side_raw=side_raw or "both",
            var_name=var_name or "x",
        )
        opts = get_sandbox_options(sess["state"])
        return json.dumps({
            "status": "ok",
            "session": sess,
            "options": opts,
        })
    except Exception as exc:
        return json.dumps({
            "status": "error",
            "error": str(exc),
            "traceback": traceback.format_exc(),
        })


def verify_ast_step_json(
    origin_ast_json: str,
    cur_ast_json: str,
    var_name: str,
    target_str: str,
    direction: str = "BOTH",
    sub_a_json: str | None = None,
    sub_b_json: str | None = None,
    is_coord_sub: bool = False,
) -> str:
    """3-Tier Cascading Equivalence & Limit Oracle (<10ms typical)."""
    try:
        orig = _safe_loads(origin_ast_json, {})
        cur = _safe_loads(cur_ast_json, {})
        sub_a = _safe_loads(sub_a_json, None) if sub_a_json else None
        sub_b = _safe_loads(sub_b_json, None) if sub_b_json else None
        verdict = verify_step_oracle(
            orig, cur, var_name, target_str, direction, sub_a, sub_b, bool(is_coord_sub)
        )
        return json.dumps({"status": "ok", "verdict": verdict})
    except Exception as exc:
        return json.dumps({"status": "error", "error": str(exc)})


def transform_ast_local_json(
    full_ast_json: str,
    sub_ast_json: str,
    rule: str,
    var_name: str,
    target_str: str,
    direction: str = "BOTH",
    arg_raw: str = "",
) -> str:
    """Execute localized SymPy rewrite and return normalized invariant-compliant AST."""
    try:
        full_ast = _safe_loads(full_ast_json, {})
        sub_ast = _safe_loads(sub_ast_json, {})
        res = transform_ast_local(
            full_ast, sub_ast, rule, var_name, target_str, direction, arg_raw or ""
        )
        return json.dumps(res)
    except Exception as exc:
        return json.dumps({"status": "error", "error": str(exc), "traceback": traceback.format_exc()})


def diagnose_ast_json(ast_json: str, var_name: str, target_str: str, direction: str = "BOTH") -> str:
    """Return live Form X-Ray diagnosis for a Kotlin-owned Expr AST."""
    try:
        ast_node = _safe_loads(ast_json, {})
        xray = diagnose_form_ast(ast_node, var_name, target_str, direction)
        return json.dumps({"status": "ok", "xray": xray})
    except Exception as exc:
        return json.dumps({"status": "error", "error": str(exc)})


def get_sandbox_options_json(state_json: str) -> str:
    """Return live dynamic options for the current Sandbox expression."""
    try:
        st = _safe_loads(state_json, {})
        opts = get_sandbox_options(st if isinstance(st, dict) else {})
        return json.dumps({"status": "ok", "options": opts})
    except Exception as exc:
        return json.dumps({"status": "error", "error": str(exc)})


def apply_sandbox_action_json(
    state_json: str,
    action: str,
    scope: str = "whole",
    option_id: str = "",
    option_payload_json: str | None = None,
) -> str:
    """Execute any chosen Sandbox transform live via SymPy (even wrong moves)."""
    try:
        st = _safe_loads(state_json, {})
        payload = _safe_loads(option_payload_json, {})
        new_st = apply_sandbox_action(
            state=st if isinstance(st, dict) else {},
            action=action or "",
            scope=scope or "whole",
            option_id=option_id or "",
            option_payload=payload if isinstance(payload, dict) else {},
        )
        opts = get_sandbox_options(new_st)
        return json.dumps({
            "status": "ok",
            "state": new_st,
            "options": opts,
        })
    except Exception as exc:
        return json.dumps({
            "status": "error",
            "error": str(exc),
            "traceback": traceback.format_exc(),
        })

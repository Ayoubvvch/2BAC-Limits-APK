"""No-Mercy Readiness Boss Gate: answers 'Can you truly solve limits on sight?'"""

from __future__ import annotations

from typing import Any

from .adaptive import CHAPTER_CURRICULUM, INITIAL_MASTERY, compute_effective_mastery
from .models import Chapter
from .strategy import ALL_TOOLS_BY_ID

# Known trap sub-patterns critical for Moroccan 2BAC PC
TRAP_SUB_PATTERNS: dict[str, set[str]] = {
    "limits": {
        "sqrt_no_conj_trap",
        "exp_rational_-oo",
        "poly_one_sided_inf",
        "trig_squeeze_zero",
        "trig_squeeze_inf_ratio",
        "trig_squeeze_inf_zero",
        "sqrt_inf_linear",
        "poly_double_root",
        "trig_challenge_sqrt_one_minus_cos",
        "add_zero_inf_-oo",
    },
    "sequences": {
        "seq_lim_hidden_base_trap",
        "seq_fp_interval_trap",
        "seq_lim_squeeze",
    },
}


def evaluate_readiness(
    *,
    chapter: str,
    mastery_rows: dict[str, dict[str, Any]],
    history_rows: list[dict[str, Any]],
    order_confusions: list[dict[str, Any]] | None = None,
) -> dict[str, Any]:
    """Compute a strict weakest-link readiness verdict (zero inflated averages)."""
    chap_enum = Chapter.SEQUENCES if chapter == "sequences" else Chapter.LIMITS
    chap_techs = CHAPTER_CURRICULUM[chap_enum]
    trap_set = TRAP_SUB_PATTERNS[chap_enum.value]

    eff_scores: dict[str, float] = {}
    coverage_done = 0
    for tech in chap_techs:
        row = mastery_rows.get(tech.value) or {}
        att = int(row.get("attempts", 0))
        raw_m = float(row.get("mastery", INITIAL_MASTERY))
        eff = compute_effective_mastery(raw_m, row.get("last_practiced_at"))
        eff_scores[tech.value] = eff if att > 0 else 0.0
        if att >= 2:
            coverage_done += 1

    # Filter chapter history
    chap_hist = [h for h in history_rows if h.get("technique") in {t.value for t in chap_techs} and h.get("is_correct") is not None]
    total_decided = len(chap_hist)

    first_try_ok = sum(
        1
        for h in chap_hist
        if bool(h.get("is_correct"))
        and not bool(h.get("solution_viewed"))
        and int(h.get("wrong_attempts") or 0) == 0
    )
    first_try_pct = round((first_try_ok * 100.0) / total_decided) if total_decided else 0

    # Trap immunity
    trap_hist = [h for h in chap_hist if h.get("sub_pattern") in trap_set]
    trap_ok = sum(
        1 for h in trap_hist if bool(h.get("is_correct")) and not bool(h.get("solution_viewed")) and int(h.get("wrong_attempts") or 0) == 0
    )
    trap_pct = round((trap_ok * 100.0) / len(trap_hist)) if trap_hist else 0

    # Order accuracy (filtered strictly to tools in this chapter)
    order_errors = 0
    for r in (order_confusions or []):
        ft = str(r.get("first_tool") or "")
        st = str(r.get("second_tool") or "")
        f_tool = ALL_TOOLS_BY_ID.get(ft)
        s_tool = ALL_TOOLS_BY_ID.get(st)
        if (f_tool and f_tool.chapter == chap_enum.value) or (s_tool and s_tool.chapter == chap_enum.value):
            order_errors += int(r.get("hits", 0))
    order_pct = max(0, min(100, round(100.0 * total_decided / max(1, total_decided + order_errors)))) if total_decided else 0

    # Weakest link across curriculum
    weakest_tech = min(chap_techs, key=lambda t: eff_scores[t.value]).value
    weakest_score = round(eff_scores[weakest_tech] * 100)

    coverage_ratio = coverage_done / max(1, len(chap_techs))
    avg_eff = sum(eff_scores.values()) / max(1, len(chap_techs))

    # Strict composite score capped by weakest link & coverage!
    raw_score = (
        0.35 * (avg_eff * 100)
        + 0.25 * first_try_pct
        + 0.25 * (trap_pct if trap_hist else 0)
        + 0.15 * order_pct
    )
    if coverage_ratio < 1.0:
        raw_score *= (0.45 + 0.55 * coverage_ratio)
    score_pct = max(0, min(100, round(raw_score)))

    is_ready = (
        coverage_done == len(chap_techs)
        and weakest_score >= 60
        and first_try_pct >= 75
        and len(trap_hist) >= 3
        and trap_pct >= 75
        and score_pct >= 80
    )

    if is_ready:
        verdict_code = "ready"
        verdict_ar = "Ready for the National Exam — solid mental diagnosis and strong trap resistance."
        verdict_fr = "Ready for the National Exam — solid mental diagnosis and strong trap resistance."
    elif score_pct >= 58 and coverage_done >= max(2, len(chap_techs) // 2):
        verdict_code = "almost"
        verdict_ar = f"Almost ready — weakest area right now: {weakest_tech} ({weakest_score}%)."
        verdict_fr = f"Almost ready — weakest area right now: {weakest_tech} ({weakest_score}%)."
    else:
        verdict_code = "not_ready"
        if coverage_done < len(chap_techs):
            verdict_ar = f"Not ready yet — cover all techniques first ({coverage_done}/{len(chap_techs)} with at least 2 attempts)."
            verdict_fr = f"Not ready yet — cover all techniques first ({coverage_done}/{len(chap_techs)} with at least 2 attempts)."
        else:
            verdict_ar = f"Not ready yet — current weakest area: {weakest_tech} ({weakest_score}%)."
            verdict_fr = f"Not ready yet — current weakest area: {weakest_tech} ({weakest_score}%)."

    return {
        "chapter": chap_enum.value,
        "score_pct": score_pct,
        "verdict_code": verdict_code,
        "verdict_ar": verdict_ar,
        "verdict_fr": verdict_fr,
        "weakest_technique": weakest_tech,
        "weakest_score_pct": weakest_score,
        "first_try_pct": first_try_pct,
        "trap_immunity_pct": trap_pct,
        "trap_attempts": len(trap_hist),
        "order_accuracy_pct": order_pct,
        "coverage_done": coverage_done,
        "coverage_total": len(chap_techs),
    }

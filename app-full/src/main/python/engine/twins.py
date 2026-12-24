"""Adversarial Twin-Contrast pair generator: exposes visually similar limits with opposite methods."""

from __future__ import annotations

from typing import Any, Callable

from .models import Difficulty, GeneratedExercise, Technique
from .selector import encode_seed, generate_exercise


# Each rule maps (source sub_pattern or predicate) -> (target_tech, target_diff, predicate, note_ar, note_fr)
_TwinRule = tuple[
    Technique,
    Difficulty,
    Callable[[GeneratedExercise], bool],
    str,
    str,
]


def _pick_twin_rule(ex: GeneratedExercise) -> _TwinRule:
    sp_name = ex.sub_pattern
    pt_kind = ex.point.kind

    if sp_name == "sqrt_inf_linear":
        if pt_kind == "-oo":
            return (
                Technique.SQRT_CONJUGATE,
                Difficulty.INTERMEDIATE,
                lambda c: c.sub_pattern == "sqrt_no_conj_trap",
                "Opposite twin: dominant coefficients do not cancel — no conjugate, factor the dominant term.",
                "Opposite twin: dominant coefficients do not cancel — no conjugate, factor the dominant term.",
            )
        return (
            Technique.SQRT_CONJUGATE,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern == "sqrt_inf_linear" and c.point.kind == "-oo",
            "Opposite twin at −∞: watch the trap √(x²) = |x| = −x.",
            "Opposite twin at −∞: watch the trap √(x²) = |x| = −x.",
        )

    if sp_name == "sqrt_no_conj_trap":
        return (
            Technique.SQRT_CONJUGATE,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern == "sqrt_inf_linear",
            "Opposite twin: dominant terms cancel — apply Conjugate² first.",
            "Opposite twin: dominant terms cancel — apply Conjugate² first.",
        )

    if sp_name == "exp_rational_-oo":
        return (
            Technique.EXP_LIMITS,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern == "exp_rational_+oo",
            "Opposite twin at +∞: not direct substitution — factor by e²ˣ.",
            "Opposite twin at +∞: not direct substitution — factor by e²ˣ.",
        )

    if sp_name == "exp_rational_+oo":
        return (
            Technique.EXP_LIMITS,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern == "exp_rational_-oo",
            "Opposite twin at −∞: trap — eˣ → 0 directly with no factoring needed.",
            "Opposite twin at −∞: trap — eˣ → 0 directly with no factoring needed.",
        )

    if sp_name.startswith("trig_squeeze_"):
        return (
            Technique.TRIG,
            Difficulty.BASIC,
            lambda c: c.sub_pattern.startswith("trig_basic_"),
            "Opposite twin: standard trig limit at 0, not Squeeze Theorem.",
            "Opposite twin: standard trig limit at 0, not Squeeze Theorem.",
        )

    if sp_name.startswith("trig_basic_") or sp_name.startswith("trig_order2_"):
        return (
            Technique.TRIG,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern.startswith("trig_squeeze_"),
            "Opposite twin: sin/cos is bounded here — use Squeeze Theorem, not sin(x)/x.",
            "Opposite twin: sin/cos is bounded here — use Squeeze Theorem, not sin(x)/x.",
        )

    if sp_name == "poly_one_sided_inf":
        return (
            Technique.POLY_FACTOR,
            Difficulty.BASIC,
            lambda c: c.sub_pattern == "poly_0_0",
            "Opposite twin: true 0/0 indeterminate form — factor and cancel (not k/0±).",
            "Opposite twin: true 0/0 indeterminate form — factor and cancel (not k/0±).",
        )

    if sp_name in ("poly_0_0", "poly_0_0_cubic", "poly_double_root"):
        return (
            Technique.POLY_FACTOR,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern == "poly_one_sided_inf",
            "Opposite twin: check before factoring — true 0/0 indeterminate form or k/0±?",
            "Opposite twin: check before factoring — true 0/0 indeterminate form or k/0±?",
        )

    if sp_name.startswith("add_zero_inf_"):
        return (
            Technique.SQRT_CONJUGATE,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern == "sqrt_inf_sqrt",
            "Opposite twin: both roots have order 2 — direct Conjugate² without Add & Subtract 0.",
            "Opposite twin: both roots have order 2 — direct Conjugate² without Add & Subtract 0.",
        )

    if sp_name == "sqrt_inf_sqrt":
        return (
            Technique.ADD_SUB_ZERO,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern.startswith("add_zero_inf_"),
            "Opposite twin: different root orders (2 and 3/4) — add and subtract ax first.",
            "Opposite twin: different root orders (2 and 3/4) — add and subtract ax first.",
        )

    if sp_name == "sqrt_finite_basic":
        return (
            Technique.SQRT_CONJUGATE,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern == "sqrt_finite_inter",
            "Opposite twin: denominator has degree ≥ 2 (Conjugate² + Factoring).",
            "Opposite twin: denominator has degree ≥ 2 (Conjugate² + Factoring).",
        )

    if sp_name == "ln_croissance_inf_zero":
        return (
            Technique.LN_LIMITS,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern == "ln_croissance_inf_ratio",
            "Opposite twin: factor out the dominant term first, then apply the standard limit.",
            "Opposite twin: factor out the dominant term first, then apply the standard limit.",
        )

    if sp_name == "seq_lim_hidden_base_trap":
        return (
            Technique.SEQ_LIMITS,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern == "seq_lim_dominant_exp",
            "Opposite twin: compare the dominant base directly without rewriting 2²ⁿ = 4ⁿ.",
            "Opposite twin: compare the dominant base directly without rewriting 2²ⁿ = 4ⁿ.",
        )

    if sp_name == "seq_lim_dominant_exp":
        return (
            Technique.SEQ_LIMITS,
            Difficulty.CHALLENGE,
            lambda c: c.sub_pattern == "seq_lim_hidden_base_trap",
            "Opposite twin trap: rewrite the hidden base 2²ⁿ = 4ⁿ before factoring.",
            "Opposite twin trap: rewrite the hidden base 2²ⁿ = 4ⁿ before factoring.",
        )

    if sp_name.startswith("reciprocal_order"):
        return (
            Technique.HYBRID,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern.startswith("hybrid_"),
            "Contrasting twin: direct hybrid fraction without a common denominator first.",
            "Contrasting twin: direct hybrid fraction without a common denominator first.",
        )

    # Fallback: contrast with a different sub_pattern in the same technique
    return (
        ex.technique,
        Difficulty.INTERMEDIATE if ex.difficulty == Difficulty.BASIC else ex.difficulty,
        lambda c: c.sub_pattern != sp_name,
        "Contrasting exercise in the same technique to test pattern recognition.",
        "Contrasting exercise in the same technique to test pattern recognition.",
    )


def generate_twin_exercise(source_seed: str) -> tuple[GeneratedExercise, dict[str, str]]:
    """Generate a SymPy-verified adversarial twin contrasting visually with source_seed."""
    src = generate_exercise(seed=source_seed)
    target_tech, target_diff, pred, note_ar, note_fr = _pick_twin_rule(src)

    chosen: GeneratedExercise | None = None
    for _ in range(38):
        cand_seed = encode_seed(target_tech, target_diff)
        cand = generate_exercise(seed=cand_seed)
        if cand.seed != src.seed and pred(cand):
            chosen = cand
            break

    if chosen is None:
        chosen = generate_exercise(seed=encode_seed(target_tech, target_diff))

    return chosen, {
        "source_seed": src.seed,
        "ar": note_ar,
        "fr": note_fr,
    }

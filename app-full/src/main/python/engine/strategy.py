"""Mental strategy blueprint extractor and partial-order DAG validator (100% offline)."""

from __future__ import annotations

from dataclasses import dataclass
from typing import Any

from .models import BilingualText, Chapter, GeneratedExercise, Technique


@dataclass(frozen=True)
class StrategyTool:
    """One atomic solving tool selectable by the student on sight."""

    id: str
    chapter: str  # "limits" or "sequences"
    group: str
    label_ar: str
    label_fr: str
    short_ar: str
    short_fr: str
    symbol_hint: str
    desc_ar: str
    desc_fr: str
    color_hex: str

    def to_dict(self) -> dict[str, str]:
        return {
            "id": self.id,
            "chapter": self.chapter,
            "group": self.group,
            "label_ar": self.label_ar,
            "label_fr": self.label_fr,
            "short_ar": self.short_ar,
            "short_fr": self.short_fr,
            "symbol_hint": self.symbol_hint,
            "desc_ar": self.desc_ar,
            "desc_fr": self.desc_fr,
            "color_hex": self.color_hex,
        }


LIMITS_TOOLS: tuple[StrategyTool, ...] = (
    StrategyTool(
        id="direct",
        chapter="limits",
        group="core",
        label_ar="Direct / Sign",
        label_fr="Direct / Sign",
        short_ar="Direct/Sign",
        short_fr="Direct/Sign",
        symbol_hint="k/0± • f(x₀)",
        desc_ar="Not an indeterminate form. Use direct substitution (e.g. e⁻∞ = 0) or denominator sign study for k/0±.",
        desc_fr="Not an indeterminate form. Use direct substitution (e.g. e⁻∞ = 0) or denominator sign study for k/0±.",
        color_hex="#4ADE80",
    ),
    StrategyTool(
        id="factor",
        chapter="limits",
        group="core",
        label_ar="Factoring & Cancel",
        label_fr="Factoring & Cancel",
        short_ar="Factoring",
        short_fr="Factoring",
        symbol_hint="(x−x₀) • identity",
        desc_ar="Factor polynomials by (x−x₀) or (x−x₀)², or apply trig factoring such as tan u − sin u = tan u(1−cos u).",
        desc_fr="Factor polynomials by (x−x₀) or (x−x₀)², or apply trig factoring such as tan u − sin u = tan u(1−cos u).",
        color_hex="#3B82F6",
    ),
    StrategyTool(
        id="dominant",
        chapter="limits",
        group="core",
        label_ar="Dominant Term",
        label_fr="Dominant Term",
        short_ar="Dominant Term",
        short_fr="Dominant Term",
        symbol_hint="xⁿ • |x| • eˣ",
        desc_ar="Factor out the highest power of x or eˣ, or take the ratio of dominant terms at ±∞ (watch |x| = −x at −∞).",
        desc_fr="Factor out the highest power of x or eˣ, or take the ratio of dominant terms at ±∞ (watch |x| = −x at −∞).",
        color_hex="#38BDF8",
    ),
    StrategyTool(
        id="conj_2",
        chapter="limits",
        group="radical",
        label_ar="Conjugate²",
        label_fr="Conjugate²",
        short_ar="Conjugate²",
        short_fr="Conjugate²",
        symbol_hint="√u ± √v",
        desc_ar="Multiply and divide by the quadratic conjugate to eliminate the square root via (u−v)(u+v).",
        desc_fr="Multiply and divide by the quadratic conjugate to eliminate the square root via (u−v)(u+v).",
        color_hex="#2DD4BF",
    ),
    StrategyTool(
        id="conj_n",
        chapter="limits",
        group="radical",
        label_ar="n-th Root Conjugate",
        label_fr="n-th Root Conjugate",
        short_ar="n-th Root",
        short_fr="n-th Root",
        symbol_hint="∛u − v • ∜u",
        desc_ar="Apply the order-3 or order-4 conjugate using the identity uⁿ − vⁿ.",
        desc_fr="Apply the order-3 or order-4 conjugate using the identity uⁿ − vⁿ.",
        color_hex="#A78BFA",
    ),
    StrategyTool(
        id="common_denom",
        chapter="limits",
        group="radical",
        label_ar="Common Denominator",
        label_fr="Common Denominator",
        short_ar="Common Denom.",
        short_fr="Common Denom.",
        symbol_hint="1/A − 1/B",
        desc_ar="Combine fractions over a common denominator before factoring or multiplying by the conjugate.",
        desc_fr="Combine fractions over a common denominator before factoring or multiplying by the conjugate.",
        color_hex="#F472B6",
    ),
    StrategyTool(
        id="add_zero",
        chapter="limits",
        group="transform",
        label_ar="Add & Subtract 0",
        label_fr="Add & Subtract 0",
        short_ar="Add & Sub 0",
        short_fr="Add & Sub 0",
        symbol_hint="+L − L • ±ax",
        desc_ar="Add and subtract a pivot term (+L−L, ±ax, ±1) to split mixed-order roots or products.",
        desc_fr="Add and subtract a pivot term (+L−L, ±ax, ±1) to split mixed-order roots or products.",
        color_hex="#FBBF24",
    ),
    StrategyTool(
        id="subst",
        chapter="limits",
        group="transform",
        label_ar="Change of Variable",
        label_fr="Change of Variable",
        short_ar="Change Var.",
        short_fr="Change Var.",
        symbol_hint="t = x−x₀, 1/x, ᵏ√",
        desc_ar="Set an auxiliary variable t (x−x₀, 1/x at ±∞, √x, or ᵏ√(ax+b)) to simplify the limit.",
        desc_fr="Set an auxiliary variable t (x−x₀, 1/x at ±∞, √x, or ᵏ√(ax+b)) to simplify the limit.",
        color_hex="#FB923C",
    ),
    StrategyTool(
        id="root_powers",
        chapter="limits",
        group="transform",
        label_ar="Fractional Powers",
        label_fr="Fractional Powers",
        short_ar="Root Powers",
        short_fr="Root Powers",
        symbol_hint="ᵖ√(xʳ)=xʳ/ᵖ",
        desc_ar="Rewrite nested radicals as rational exponents xʳ/ᵖ to identify the dominant power.",
        desc_fr="Rewrite nested radicals as rational exponents xʳ/ᵖ to identify the dominant power.",
        color_hex="#C084FC",
    ),
    StrategyTool(
        id="usual_lim",
        chapter="limits",
        group="special",
        label_ar="Standard Limit",
        label_fr="Standard Limit",
        short_ar="Standard Lim.",
        short_fr="Standard Lim.",
        symbol_hint="sin/x • ln • eˣ",
        desc_ar="Apply standard limits: sin/x, (1−cos)/x², ln(1+u)/u, (eᵘ−1)/u, ln x/xⁿ, eˣ/xⁿ.",
        desc_fr="Apply standard limits: sin/x, (1−cos)/x², ln(1+u)/u, (eᵘ−1)/u, ln x/xⁿ, eˣ/xⁿ.",
        color_hex="#60A5FA",
    ),
    StrategyTool(
        id="func_prop",
        chapter="limits",
        group="special",
        label_ar="Identity / Property",
        label_fr="Identity / Property",
        short_ar="Property",
        short_fr="Property",
        symbol_hint="ln(A/B) • 2sin²",
        desc_ar="Use ln/exp rules (e.g. ln A − ln B = ln(A/B)) or trig identities (1−cos u = 2sin²(u/2)).",
        desc_fr="Use ln/exp rules (e.g. ln A − ln B = ln(A/B)) or trig identities (1−cos u = 2sin²(u/2)).",
        color_hex="#34D399",
    ),
    StrategyTool(
        id="squeeze",
        chapter="limits",
        group="special",
        label_ar="Squeeze Theorem",
        label_fr="Squeeze Theorem",
        short_ar="Squeeze Thm.",
        short_fr="Squeeze Thm.",
        symbol_hint="−1 ≤ sin/cos ≤ 1",
        desc_ar="Apply the Squeeze / Comparison Theorem using −1 ≤ sin, cos ≤ 1.",
        desc_fr="Apply the Squeeze / Comparison Theorem using −1 ≤ sin, cos ≤ 1.",
        color_hex="#F87171",
    ),
)

SEQ_TOOLS: tuple[StrategyTool, ...] = (
    StrategyTool(
        id="power_rewrite",
        chapter="sequences",
        group="core",
        label_ar="Power Rewrite",
        label_fr="Power Rewrite",
        short_ar="Power Rewrite",
        short_fr="Power Rewrite",
        symbol_hint="2²ⁿ=4ⁿ • pⁿ⁺¹",
        desc_ar="Rewrite pⁿ⁺ᵏ = pᵏ·pⁿ or 2²ⁿ = 4ⁿ before factoring.",
        desc_fr="Rewrite pⁿ⁺ᵏ = pᵏ·pⁿ or 2²ⁿ = 4ⁿ before factoring.",
        color_hex="#FB923C",
    ),
    StrategyTool(
        id="dominant_n",
        chapter="sequences",
        group="core",
        label_ar="Dominant Term",
        label_fr="Dominant Term",
        short_ar="Dominant Term",
        short_fr="Dominant Term",
        symbol_hint="nᵏ • pⁿ",
        desc_ar="Factor out the highest power of n or dominant exponential base pⁿ as n → +∞.",
        desc_fr="Factor out the highest power of n or dominant exponential base pⁿ as n → +∞.",
        color_hex="#38BDF8",
    ),
    StrategyTool(
        id="geo_rule",
        chapter="sequences",
        group="core",
        label_ar="Geometric Ratio qⁿ",
        label_fr="Geometric Ratio qⁿ",
        short_ar="Ratio qⁿ Rule",
        short_fr="Ratio qⁿ Rule",
        symbol_hint="|q|<1 • q>1",
        desc_ar="Use |q|<1 ⇒ qⁿ→0 and q>1 ⇒ qⁿ→+∞, checking the coefficient sign.",
        desc_fr="Use |q|<1 ⇒ qⁿ→0 and q>1 ⇒ qⁿ→+∞, checking the coefficient sign.",
        color_hex="#4ADE80",
    ),
    StrategyTool(
        id="squeeze_n",
        chapter="sequences",
        group="core",
        label_ar="Squeeze Theorem",
        label_fr="Squeeze Theorem",
        short_ar="Squeeze Thm.",
        short_fr="Squeeze Thm.",
        symbol_hint="|(−1)ⁿ| ≤ 1",
        desc_ar="Bound (−1)ⁿ, cos(n), or sin(n) between −1 and 1 to apply convergence criteria.",
        desc_fr="Bound (−1)ⁿ, cos(n), or sin(n) between −1 and 1 to apply convergence criteria.",
        color_hex="#F87171",
    ),
    StrategyTool(
        id="continuity_comp",
        chapter="sequences",
        group="special",
        label_ar="Continuity f(uₙ)",
        label_fr="Continuity f(uₙ)",
        short_ar="Continuity",
        short_fr="Continuity",
        symbol_hint="ln • exp • √",
        desc_ar="Evaluate the inner limit first, then pass the limit through continuity of f.",
        desc_fr="Evaluate the inner limit first, then pass the limit through continuity of f.",
        color_hex="#A78BFA",
    ),
    StrategyTool(
        id="aux_seq",
        chapter="sequences",
        group="special",
        label_ar="Auxiliary Sequence",
        label_fr="Auxiliary Sequence",
        short_ar="Aux. Seq. vₙ",
        short_fr="Aux. Seq. vₙ",
        symbol_hint="vₙ₊₁=qvₙ / +r",
        desc_ar="Find the type, common ratio or difference (q or r), and first term v₀ of (vₙ).",
        desc_fr="Find the type, common ratio or difference (q or r), and first term v₀ of (vₙ).",
        color_hex="#2DD4BF",
    ),
    StrategyTool(
        id="isolate_un",
        chapter="sequences",
        group="special",
        label_ar="Isolate uₙ / Sum",
        label_fr="Isolate uₙ / Sum",
        short_ar="uₙ / Sum Sₙ",
        short_fr="uₙ / Sum Sₙ",
        symbol_hint="uₙ(n) • Sₙ",
        desc_ar="Express uₙ in terms of n or apply the geometric sum formula Sₙ.",
        desc_fr="Express uₙ in terms of n or apply the geometric sum formula Sₙ.",
        color_hex="#FBBF24",
    ),
    StrategyTool(
        id="fixed_point",
        chapter="sequences",
        group="special",
        label_ar="Fixed Point / Rank",
        label_fr="Fixed Point / Rank",
        short_ar="f(l)=l / n₀",
        short_fr="f(l)=l / n₀",
        symbol_hint="f(l)=l • ln",
        desc_ar="Solve f(l)=l on the given interval I, or find the smallest threshold rank n₀ via powers/ln.",
        desc_fr="Solve f(l)=l on the given interval I, or find the smallest threshold rank n₀ via powers/ln.",
        color_hex="#3B82F6",
    ),
)

ALL_TOOLS_BY_ID: dict[str, StrategyTool] = {
    t.id: t for t in (LIMITS_TOOLS + SEQ_TOOLS)
}


def get_tool_catalog() -> dict[str, list[dict[str, str]]]:
    return {
        "limits": [t.to_dict() for t in LIMITS_TOOLS],
        "sequences": [t.to_dict() for t in SEQ_TOOLS],
    }


def _stage_item(tool_id: str, ar: str, fr: str) -> dict[str, Any]:
    tool = ALL_TOOLS_BY_ID[tool_id]
    return {
        "tool_id": tool_id,
        "label_ar": tool.label_ar,
        "label_fr": tool.label_fr,
        "short_ar": tool.short_ar,
        "short_fr": tool.short_fr,
        "color_hex": tool.color_hex,
        "reason_ar": ar,
        "reason_fr": fr,
    }


def _make_strategy(
    *,
    stages: list[list[str]],
    explanations: list[dict[str, Any]],
    indeterminate_form: str,
    trap_note: BilingualText | None = None,
    alt_dag: list[list[str]] | None = None,
    hints: list[BilingualText] | None = None,
) -> dict[str, Any]:
    canonical = [tid for st in stages for tid in st]
    # Validate every tool id
    for tid in canonical:
        if tid not in ALL_TOOLS_BY_ID:
            raise ValueError(f"Unknown strategy tool id: {tid}")
    if alt_dag:
        for st in alt_dag:
            for tid in st:
                if tid not in ALL_TOOLS_BY_ID:
                    raise ValueError(f"Unknown alt strategy tool id: {tid}")

    strict_order = len(stages) > 1
    if hints is None:
        hints = _build_non_spoiling_hints(
            indeterminate_form=indeterminate_form,
            step_count=len(canonical),
            strict_order=strict_order,
            has_trap=trap_note is not None,
        )

    return {
        "canonical_order": canonical,
        "stages": stages,
        "alt_stages": [alt_dag] if alt_dag else [],
        "strict_order": strict_order,
        "indeterminate_form": indeterminate_form,
        "trap_note": trap_note.to_dict() if trap_note else None,
        "step_cards": explanations,
        "strategy_hints": [h.to_dict() for h in hints],
    }


def _fi_display(fi: str) -> tuple[str, str]:
    m = {
        "0/0": (r"$\frac{0}{0}$", r"$\frac{0}{0}$"),
        "oo/oo": (r"$\frac{\infty}{\infty}$", r"$\frac{\infty}{\infty}$"),
        "oo - oo": (r"$\infty - \infty$", r"$\infty - \infty$"),
        "oo * 0": (r"$\infty \times 0$", r"$\infty \times 0$"),
        "0 * oo": (r"$0 \times \infty$", r"$0 \times \infty$"),
        "oo*0": (r"$\infty \times 0$", r"$\infty \times 0$"),
        "direct": ("Not an indeterminate form (direct substitution)", "Not an indeterminate form (direct substitution)"),
        "bounded_inf": ("Bounded function with $\\infty$ in numerator and denominator", "Bounded function with $\\infty$ in numerator and denominator"),
        "bounded_div_inf": ("Bounded quantity divided by $\\infty$", "Bounded quantity divided by $\\infty$"),
        "0*oscillating": ("$0 \\times$ oscillating quantity without a limit", "$0 \\times$ oscillating quantity without a limit"),
        "oscillation": ("Bounded oscillation at $+\\infty$", "Bounded oscillation at $+\\infty$"),
        "composition": ("Composition of a continuous function with a convergent sequence", "Composition of a continuous function with a convergent sequence"),
        "recurrence": ("Linear recurrence and auxiliary sequence", "Linear recurrence and auxiliary sequence"),
        "homographic": ("Homographic Sequence (geometric auxiliary sequence)", "Homographic Sequence (geometric auxiliary sequence)"),
        "homographic_arith": ("Homographic Sequence (arithmetic auxiliary sequence)", "Homographic Sequence (arithmetic auxiliary sequence)"),
        "fixed_point": ("Convergent sequence satisfying $f(l)=l$", "Convergent sequence satisfying $f(l)=l$"),
        "threshold_rank": ("Threshold rank inequality for $n_0$", "Threshold rank inequality for $n_0$"),
    }
    if fi in m:
        return m[fi]
    if fi.endswith("/0"):
        return (rf"Form $\frac{{k}}{{0}}$ (not an indeterminate form)", rf"Form $\frac{{k}}{{0}}$ (not an indeterminate form)")
    return (fi, fi)


def _build_non_spoiling_hints(
    *,
    indeterminate_form: str,
    step_count: int,
    strict_order: bool,
    has_trap: bool,
) -> list[BilingualText]:
    fi_ar, fi_fr = _fi_display(indeterminate_form)
    trap_tail_ar = " Watch out for sign traps or tools that are not needed." if has_trap else ""
    trap_tail_fr = " Watch out for sign traps or tools that are not needed." if has_trap else ""

    h1 = BilingualText(
        ar=f"First check: form {fi_ar}.{trap_tail_ar}",
        fr=f"First check: form {fi_fr}.{trap_tail_fr}",
    )

    if step_count == 1:
        shape_ar = "One tool is enough to solve this limit."
        shape_fr = "One tool is enough to solve this limit."
    elif strict_order:
        shape_ar = f"Requires {step_count} tools in strict order (each step unlocks the next)."
        shape_fr = f"Requires {step_count} tools in strict order (each step unlocks the next)."
    else:
        shape_ar = f"Requires {step_count} independent tools (numerator/denominator order is free)."
        shape_fr = f"Requires {step_count} independent tools (numerator/denominator order is free)."

    return [h1, BilingualText(ar=shape_ar, fr=shape_fr)]


def _brick_strategy_info(
    family: str,
    sub_pattern: str,
    tags: list[str],
    x0: int,
    side_label_ar: str,
    side_label_fr: str,
) -> tuple[list[list[str]], list[dict[str, Any]]]:
    """Return (stages, explanations) for one VanishingBrick in a fraction."""
    if family == "linear":
        return [], []
    if family == "poly_factor":
        if "double_root" in tags or sub_pattern == "poly_order2":
            return [["factor"]], [
                _stage_item(
                    "factor",
                    f"In the {side_label_ar}: factor by $(x - ({x0}))^2$ (double root at ${x0}$).",
                    f"In the {side_label_fr}: factor by $(x - ({x0}))^2$ (double root at ${x0}$).",
                )
            ]
        return [["factor"]], [
            _stage_item(
                "factor",
                f"In the {side_label_ar}: factor the polynomial by $(x - ({x0}))$ to cancel.",
                f"In the {side_label_fr}: factor the polynomial by $(x - ({x0}))$ to cancel.",
            )
        ]
    if family == "sqrt_conjugate":
        return [["conj_2"]], [
            _stage_item(
                "conj_2",
                f"In the {side_label_ar}: multiply by Conjugate² to eliminate the square root.",
                f"In the {side_label_fr}: multiply by Conjugate² to eliminate the square root.",
            )
        ]
    if family == "nth_root":
        if sub_pattern.startswith("subst_root"):
            return [["subst"], ["factor"]], [
                _stage_item(
                    "subst",
                    f"In the {side_label_ar}: set $t = \\sqrt[k]{{ax+b}}$ to unify the radical orders.",
                    f"In the {side_label_fr}: set $t = \\sqrt[k]{{ax+b}}$ to unify the radical orders.",
                ),
                _stage_item(
                    "factor",
                    f"After the change of variable, factor and cancel $(t - t_0)$.",
                    f"After the change of variable, factor and cancel $(t - t_0)$.",
                ),
            ]
        return [["conj_n"]], [
            _stage_item(
                "conj_n",
                f"In the {side_label_ar}: apply the n-th root conjugate ($u^n - v^n$).",
                f"In the {side_label_fr}: apply the n-th root conjugate ($u^n - v^n$).",
            )
        ]
    if family == "add_sub_zero":
        if sub_pattern.startswith("mixed_roots_"):
            parts = sub_pattern.split("_")
            p, q = int(parts[2]), int(parts[3])
            follow = []
            items = [
                _stage_item(
                    "add_zero",
                    f"In the {side_label_ar}: add and subtract the pivot $L$ to split orders $p={p}$ and $q={q}$.",
                    f"In the {side_label_fr}: add and subtract the pivot $L$ to split orders $p={p}$ and $q={q}$.",
                )
            ]
            if p == 2 or q == 2:
                follow.append("conj_2")
                items.append(
                    _stage_item(
                        "conj_2",
                        "Apply Conjugate² to the separated square root.",
                        "Apply Conjugate² to the separated square root.",
                    )
                )
            if p >= 3 or q >= 3:
                follow.append("conj_n")
                items.append(
                    _stage_item(
                        "conj_n",
                        "Apply the n-th root conjugate to the separated root of order ≥ 3.",
                        "Apply the n-th root conjugate to the separated root of order ≥ 3.",
                    )
                )
            return [["add_zero"], follow], items
        # product_split: U(x)*root_n(P(x)) - U0*L
        rad_tool = "conj_n" if "order_3" in tags or "order_4" in tags else "conj_2"
        items = [
            _stage_item(
                "add_zero",
                f"In the {side_label_ar}: add and subtract an intermediate term to split $U(x)\\sqrt[n]{{P(x)}} - U_0 L$.",
                f"In the {side_label_fr}: add and subtract an intermediate term to split $U(x)\\sqrt[n]{{P(x)}} - U_0 L$.",
            ),
            _stage_item(
                rad_tool,
                "Handle the radical-minus-constant term with its matching conjugate.",
                "Handle the radical-minus-constant term with its matching conjugate.",
            ),
        ]
        return [["add_zero"], [rad_tool]], items
    if family == "trig":
        if x0 != 0:
            return [["subst"], ["usual_lim"]], [
                _stage_item(
                    "subst",
                    f"In the {side_label_ar}: set $t = x - ({x0}) \\to 0$ to shift the trig limit to 0.",
                    f"In the {side_label_fr}: set $t = x - ({x0}) \\to 0$ to shift the trig limit to 0.",
                ),
                _stage_item(
                    "usual_lim",
                    "Apply the standard trigonometric limit as $t \\to 0$.",
                    "Apply the standard trigonometric limit as $t \\to 0$.",
                ),
            ]
        return [["usual_lim"]], [
            _stage_item(
                "usual_lim",
                f"In the {side_label_ar}: apply the standard trigonometric limit at $0$.",
                f"In the {side_label_fr}: apply the standard trigonometric limit at $0$.",
            )
        ]
    if family == "ln_limits":
        return [["usual_lim"]], [
            _stage_item(
                "usual_lim",
                f"In the {side_label_ar}: apply $\\lim_{{u\\to 0}}\\frac{{\\ln(1+u)}}{{u}}=1$.",
                f"In the {side_label_fr}: apply $\\lim_{{u\\to 0}}\\frac{{\\ln(1+u)}}{{u}}=1$.",
            )
        ]
    if family == "exp_limits":
        return [["usual_lim"]], [
            _stage_item(
                "usual_lim",
                f"In the {side_label_ar}: apply $\\lim_{{u\\to 0}}\\frac{{e^u-1}}{{u}}=1$.",
                f"In the {side_label_fr}: apply $\\lim_{{u\\to 0}}\\frac{{e^u-1}}{{u}}=1$.",
            )
        ]
    return [], []


def _merge_brick_stages(
    s_num: list[list[str]],
    e_num: list[dict[str, Any]],
    s_den: list[list[str]],
    e_den: list[dict[str, Any]],
) -> tuple[list[list[str]], list[dict[str, Any]]]:
    """Merge independent numerator & denominator DAG pipelines cleanly by stage depth."""
    if not s_num and not s_den:
        return [["direct"]], [
            _stage_item("direct", "Direct simplification.", "Direct simplification.")
        ]
    if not s_den:
        return s_num, e_num
    if not s_num:
        return s_den, e_den

    # Preserve strict internal ordering inside each side while allowing parallel tools across sides!
    max_len = max(len(s_num), len(s_den))
    merged: list[list[str]] = []
    seen: set[str] = set()
    for i in range(max_len):
        layer: list[str] = []
        if i < len(s_num):
            for t in s_num[i]:
                if t not in seen:
                    layer.append(t)
                    seen.add(t)
        if i < len(s_den):
            for t in s_den[i]:
                if t not in seen:
                    layer.append(t)
                    seen.add(t)
        if layer:
            merged.append(layer)

    # Deduplicate explanation cards keeping first occurrence while combining reasons
    by_tool: dict[str, dict[str, Any]] = {}
    ordered_tools = [t for layer in merged for t in layer]
    for item in e_num + e_den:
        tid = item["tool_id"]
        if tid not in by_tool:
            by_tool[tid] = dict(item)
        else:
            existing = by_tool[tid]
            if item["reason_ar"] not in existing["reason_ar"]:
                existing["reason_ar"] = existing["reason_ar"] + " " + item["reason_ar"]
                existing["reason_fr"] = existing["reason_fr"] + " " + item["reason_fr"]

    return merged, [by_tool[tid] for tid in ordered_tools if tid in by_tool]


def _extract_from_brick_meta(ex: GeneratedExercise) -> dict[str, Any]:
    bm = ex.brick_meta
    x0 = int(bm["x0"])
    s_num, e_num = _brick_strategy_info(
        bm["num_family"], bm["num_sub_pattern"], bm["num_tags"], x0, "numerator", "numerator"
    )
    s_den, e_den = _brick_strategy_info(
        bm["den_family"], bm["den_sub_pattern"], bm["den_tags"], x0, "denominator", "denominator"
    )
    stages, step_cards = _merge_brick_stages(s_num, e_num, s_den, e_den)
    return _make_strategy(
        stages=stages,
        explanations=step_cards,
        indeterminate_form=ex.indeterminate_form,
    )


def build_strategy_plan(ex: GeneratedExercise) -> dict[str, Any]:
    """Build the exact, unambiguous ordered strategy blueprint for any generated exercise."""
    sp_name = ex.sub_pattern
    fi = ex.indeterminate_form
    pt_kind = ex.point.kind

    # 1. Reciprocal wrapper in composer.py: (1/root_n(P) - 1/L) / D(x)
    if sp_name.startswith("reciprocal_order"):
        parts = sp_name.split("_")
        order_n = int(parts[1].replace("order", ""))
        den_fam = "_".join(parts[3:])
        rad_tool = "conj_2" if order_n == 2 else "conj_n"
        stages_after = [rad_tool]
        cards = [
            _stage_item(
                "common_denom",
                "Key first step: combine the numerator over a common denominator.",
                "Key first step: combine the numerator over a common denominator.",
            ),
            _stage_item(
                rad_tool,
                f"Next: multiply by the order-{order_n} conjugate to eliminate the radical.",
                f"Next: multiply by the order-{order_n} conjugate to eliminate the radical.",
            ),
        ]
        x0 = int(ex.point.value or 0)
        fam_map = {
            "poly": ("poly_factor", "poly_deg2", []),
            "sqrt_conj": ("sqrt_conjugate", "sqrt_minus_const", []),
            "nth_conj": ("nth_root", "root3_minus_const", []),
            "add_zero": ("add_sub_zero", "mixed_roots_2_3", []),
            "subst_root": ("nth_root", "subst_root_4", []),
            "trig": ("trig", "trig_sin_shift", []),
            "ln": ("ln_limits", "ln_vanishing_brick", []),
            "exp": ("exp_limits", "exp_vanishing_brick", []),
        }
        if den_fam in fam_map:
            df, dsp, dtags = fam_map[den_fam]
            sd, ed = _brick_strategy_info(df, dsp, dtags, x0, "denominator", "denominator")
            extra_flat = [t for lay in sd for t in lay]
            for t in extra_flat:
                if t not in stages_after:
                    stages_after.append(t)
            for item in ed:
                if not any(c["tool_id"] == item["tool_id"] for c in cards):
                    cards.append(item)
        return _make_strategy(
            stages=[["common_denom"], stages_after],
            explanations=cards,
            indeterminate_form=fi,
        )

    # 1.5. 3-layer Monster Hybrids
    if sp_name == "monster_ln_of_trig":
        return _make_strategy(
            stages=[["usual_lim", "conj_2"]],
            explanations=[
                _stage_item(
                    "usual_lim",
                    "In the numerator: chain ln(1+sin(ax))/sin(ax) → 1 and sin(ax)/x → a.",
                    "In the numerator: chain ln(1+sin(ax))/sin(ax) → 1 and sin(ax)/x → a.",
                ),
                _stage_item(
                    "conj_2",
                    "In the denominator: apply Conjugate² to expose the factor x.",
                    "In the denominator: apply Conjugate² to expose the factor x.",
                ),
            ],
            indeterminate_form=fi,
            trap_note=BilingualText(
                ar="Three-layer composite: combine ln(1+u), sin(ax), and Conjugate².",
                fr="Three-layer composite: combine ln(1+u), sin(ax), and Conjugate².",
            ),
        )
    if sp_name == "monster_exp_of_sqrt":
        return _make_strategy(
            stages=[["usual_lim"], ["conj_2", "factor"]],
            explanations=[
                _stage_item(
                    "usual_lim",
                    "First: expose (eᵘ−1)/u with u = √P − L → 0.",
                    "First: expose (eᵘ−1)/u with u = √P − L → 0.",
                ),
                _stage_item(
                    "conj_2",
                    "Next: apply Conjugate² to u = √P − L to extract (x−x₀).",
                    "Next: apply Conjugate² to u = √P − L to extract (x−x₀).",
                ),
                _stage_item(
                    "factor",
                    "Factor the polynomial denominator by (x−x₀) to cancel.",
                    "Factor the polynomial denominator by (x−x₀) to cancel.",
                ),
            ],
            indeterminate_form=fi,
            trap_note=BilingualText(
                ar="Three-layer composite: exp composed on a square root over a polynomial.",
                fr="Three-layer composite: exp composed on a square root over a polynomial.",
            ),
        )

    # 2. Any brick-assembled fraction (poly_0_0, sqrt_finite, nth_finite, add_zero_mixed, hybrid, ln_taux, exp_taux...)
    if ex.brick_meta:
        return _extract_from_brick_meta(ex)

    # 3. Standalone Poly / Rational
    if sp_name == "poly_double_root":
        return _make_strategy(
            stages=[["factor"]],
            explanations=[
                _stage_item(
                    "factor",
                    "x₀ is a double root of both numerator and denominator: factor by (x−x₀)² and cancel.",
                    "x₀ is a double root of both numerator and denominator: factor by (x−x₀)² and cancel.",
                )
            ],
            indeterminate_form=fi,
            trap_note=BilingualText(
                ar="Double-root trap: after cancelling (x−x₀) once, 0/0 still remains.",
                fr="Double-root trap: after cancelling (x−x₀) once, 0/0 still remains.",
            ),
        )
    if sp_name == "rational_common_denom":
        return _make_strategy(
            stages=[["common_denom"], ["factor"]],
            explanations=[
                _stage_item(
                    "common_denom",
                    "First: combine over a common denominator to eliminate ∞ − ∞.",
                    "First: combine over a common denominator to eliminate ∞ − ∞.",
                ),
                _stage_item(
                    "factor",
                    "Next: factor the numerator and cancel the common factor (x−x₀).",
                    "Next: factor the numerator and cancel the common factor (x−x₀).",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "poly_inf_inf":
        return _make_strategy(
            stages=[["dominant"]],
            explanations=[
                _stage_item(
                    "dominant",
                    "Rational function at ±∞: take the ratio of the highest-degree terms.",
                    "Rational function at ±∞: take the ratio of the highest-degree terms.",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name == "poly_one_sided_inf":
        return _make_strategy(
            stages=[["direct"]],
            explanations=[
                _stage_item(
                    "direct",
                    "Not an indeterminate form (k/0): study the denominator sign to the left/right of x₀ for ±∞.",
                    "Not an indeterminate form (k/0): study the denominator sign to the left/right of x₀ for ±∞.",
                )
            ],
            indeterminate_form=fi,
            trap_note=BilingualText(
                ar="Trap: k/0 is not indeterminate — determine the sign of the denominator (0⁺ or 0⁻).",
                fr="Trap: k/0 is not indeterminate — determine the sign of the denominator (0⁺ or 0⁻).",
            ),
        )

    # 4. Standalone Sqrt Conjugate
    if sp_name == "sqrt_inf_linear":
        trap = (
            BilingualText(
                ar="Trap at −∞: remember that √(x²) = |x| = −x as x → −∞.",
                fr="Trap at −∞: remember that √(x²) = |x| = −x as x → −∞.",
            )
            if pt_kind == "-oo"
            else None
        )
        return _make_strategy(
            stages=[["conj_2"], ["dominant"]],
            explanations=[
                _stage_item(
                    "conj_2",
                    "First: the dominant terms cancel (∞ − ∞), so multiply by Conjugate².",
                    "First: the dominant terms cancel (∞ − ∞), so multiply by Conjugate².",
                ),
                _stage_item(
                    "dominant",
                    "Next: factor out the dominant term x (watching the sign of |x|).",
                    "Next: factor out the dominant term x (watching the sign of |x|).",
                ),
            ],
            indeterminate_form=fi,
            trap_note=trap,
        )
    if sp_name == "sqrt_inf_sqrt":
        trap = (
            BilingualText(
                ar="Trap at −∞: when pulling |x| out of the denominator, |x| = −x.",
                fr="Trap at −∞: when pulling |x| out of the denominator, |x| = −x.",
            )
            if pt_kind == "-oo"
            else None
        )
        return _make_strategy(
            stages=[["conj_2"], ["dominant"]],
            explanations=[
                _stage_item(
                    "conj_2",
                    "First: matching dominant terms (∞ − ∞) ⇒ multiply by Conjugate².",
                    "First: matching dominant terms (∞ − ∞) ⇒ multiply by Conjugate².",
                ),
                _stage_item(
                    "dominant",
                    "Next: factor out |x| in the denominator and cancel x.",
                    "Next: factor out |x| in the denominator and cancel x.",
                ),
            ],
            indeterminate_form=fi,
            trap_note=trap,
        )
    if sp_name == "sqrt_nested_inf":
        return _make_strategy(
            stages=[["conj_2"], ["dominant"]],
            explanations=[
                _stage_item(
                    "conj_2",
                    "First: multiply by Conjugate² to remove the outer radical.",
                    "First: multiply by Conjugate² to remove the outer radical.",
                ),
                _stage_item(
                    "dominant",
                    "Next: factor numerator and denominator by √x and cancel.",
                    "Next: factor numerator and denominator by √x and cancel.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "sqrt_no_conj_trap":
        return _make_strategy(
            stages=[["dominant"]],
            explanations=[
                _stage_item(
                    "dominant",
                    "Do not use a conjugate: leading coefficients do not cancel, factor directly by x.",
                    "Do not use a conjugate: leading coefficients do not cancel, factor directly by x.",
                )
            ],
            indeterminate_form=fi,
            trap_note=BilingualText(
                ar="False-conjugate trap: always check whether the dominant terms cancel first.",
                fr="False-conjugate trap: always check whether the dominant terms cancel first.",
            ),
        )

    # 5. Standalone N-th Root
    if sp_name == "nth_inf_cube_conj":
        return _make_strategy(
            stages=[["conj_n"], ["dominant"]],
            explanations=[
                _stage_item(
                    "conj_n",
                    "First: apply the order-3 conjugate (u³ − v³).",
                    "First: apply the order-3 conjugate (u³ − v³).",
                ),
                _stage_item(
                    "dominant",
                    "Next: factor numerator and denominator by x² and cancel.",
                    "Next: factor numerator and denominator by x² and cancel.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "nth_nested_algebra":
        return _make_strategy(
            stages=[["root_powers"], ["dominant"]],
            explanations=[
                _stage_item(
                    "root_powers",
                    "First: convert nested radicals to fractional powers ᵖ√(xʳ ᵍ√xˢ) = x^((rq+s)/pq).",
                    "First: convert nested radicals to fractional powers ᵖ√(xʳ ᵍ√xˢ) = x^((rq+s)/pq).",
                ),
                _stage_item(
                    "dominant",
                    "Next: factor out the highest rational exponent and evaluate at +∞.",
                    "Next: factor out the highest rational exponent and evaluate at +∞.",
                ),
            ],
            indeterminate_form=fi,
        )

    # 6. Standalone Add/Sub Zero
    if sp_name.startswith("add_zero_inf_"):
        trap = (
            BilingualText(
                ar="Trap at −∞: √(a²x²) = −ax while ∛(a³x³) = +ax — add and subtract ax carefully.",
                fr="Trap at −∞: √(a²x²) = −ax while ∛(a³x³) = +ax — add and subtract ax carefully.",
            )
            if pt_kind == "-oo"
            else None
        )
        return _make_strategy(
            stages=[["add_zero"], ["conj_2", "conj_n"], ["dominant"]],
            explanations=[
                _stage_item(
                    "add_zero",
                    "First: radicals have different orders ⇒ add and subtract the common term ax to split them.",
                    "First: radicals have different orders ⇒ add and subtract the common term ax to split them.",
                ),
                _stage_item(
                    "conj_2",
                    "Next: apply Conjugate² to the square-root part.",
                    "Next: apply Conjugate² to the square-root part.",
                ),
                _stage_item(
                    "conj_n",
                    "And apply the n-th root conjugate to the order-3 or order-4 radical.",
                    "And apply the n-th root conjugate to the order-3 or order-4 radical.",
                ),
                _stage_item(
                    "dominant",
                    "Finally: factor out the dominant term in each fraction to compute the limit.",
                    "Finally: factor out the dominant term in each fraction to compute the limit.",
                ),
            ],
            indeterminate_form=fi,
            trap_note=trap,
        )
    if sp_name == "add_zero_oo_times_0":
        return _make_strategy(
            stages=[["add_zero"], ["conj_2", "conj_n"]],
            explanations=[
                _stage_item(
                    "add_zero",
                    "First: add and subtract 1 inside the parentheses to separate the two radicals.",
                    "First: add and subtract 1 inside the parentheses to separate the two radicals.",
                ),
                _stage_item(
                    "conj_2",
                    "Next: apply Conjugate² to the square root (to cancel x).",
                    "Next: apply Conjugate² to the square root (to cancel x).",
                ),
                _stage_item(
                    "conj_n",
                    "And apply the order-3 conjugate to the cube root (to cancel x).",
                    "And apply the order-3 conjugate to the cube root (to cancel x).",
                ),
            ],
            indeterminate_form=fi,
        )

    # 7. Trigonometric Limits
    if sp_name.startswith("trig_basic_"):
        return _make_strategy(
            stages=[["usual_lim"]],
            explanations=[
                _stage_item(
                    "usual_lim",
                    "Direct standard trigonometric limit at 0 (sin/x, tan/x, or (1−cos)/x²).",
                    "Direct standard trigonometric limit at 0 (sin/x, tan/x, or (1−cos)/x²).",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name.startswith("trig_order2_"):
        if "cos_minus_cos" in sp_name:
            return _make_strategy(
                stages=[["add_zero"], ["usual_lim"]],
                alt_dag=[["func_prop"], ["usual_lim"]],
                explanations=[
                    _stage_item(
                        "add_zero",
                        "First: add and subtract 1: cos(ax)−cos(bx) = (1−cos bx)−(1−cos ax), or use a trig identity.",
                        "First: add and subtract 1: cos(ax)−cos(bx) = (1−cos bx)−(1−cos ax), or use a trig identity.",
                    ),
                    _stage_item(
                        "usual_lim",
                        "Next: divide by x² and apply (1−cos u)/u² → 1/2.",
                        "Next: divide by x² and apply (1−cos u)/u² → 1/2.",
                    ),
                ],
                indeterminate_form=fi,
            )
        return _make_strategy(
            stages=[["usual_lim"]],
            explanations=[
                _stage_item(
                    "usual_lim",
                    "Divide by x² to expose order-2 standard trigonometric limits.",
                    "Divide by x² to expose order-2 standard trigonometric limits.",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name.startswith("trig_squeeze_"):
        return _make_strategy(
            stages=[["squeeze"]],
            explanations=[
                _stage_item(
                    "squeeze",
                    "sin/cos is bounded between −1 and 1: apply the Squeeze Theorem.",
                    "sin/cos is bounded between −1 and 1: apply the Squeeze Theorem.",
                )
            ],
            indeterminate_form=fi,
            trap_note=BilingualText(
                ar="Trap: sin/cos at ±∞ or sin(a/x) at 0 is not a standard limit — use the Squeeze Theorem.",
                fr="Trap: sin/cos at ±∞ or sin(a/x) at 0 is not a standard limit — use the Squeeze Theorem.",
            ),
        )
    if sp_name.startswith("trig_recip_inf_"):
        return _make_strategy(
            stages=[["subst"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "subst",
                    "First: set t = 1/x → 0 since x → ±∞.",
                    "First: set t = 1/x → 0 since x → ±∞.",
                ),
                _stage_item(
                    "usual_lim",
                    "Next: apply the standard trigonometric limit as t → 0.",
                    "Next: apply the standard trigonometric limit as t → 0.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "trig_shift_pi_int":
        return _make_strategy(
            stages=[["subst", "factor"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "subst",
                    "Set t = x − x₀ → 0 and use periodicity of sin/tan.",
                    "Set t = x − x₀ → 0 and use periodicity of sin/tan.",
                ),
                _stage_item(
                    "factor",
                    "Factor the denominator by (x − x₀).",
                    "Factor the denominator by (x − x₀).",
                ),
                _stage_item(
                    "usual_lim",
                    "Apply the standard trigonometric limit as t → 0.",
                    "Apply the standard trigonometric limit as t → 0.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name in ("trig_shift_at_pi", "trig_shift_at_pi_half", "trig_challenge_one_plus_cos_pi"):
        return _make_strategy(
            stages=[["subst"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "subst",
                    "First: change variable t = x − x₀ → 0 to shift the limit to 0.",
                    "First: change variable t = x − x₀ → 0 to shift the limit to 0.",
                ),
                _stage_item(
                    "usual_lim",
                    "Next: apply the standard trigonometric limit as t → 0.",
                    "Next: apply the standard trigonometric limit as t → 0.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "trig_challenge_tan_minus_sin":
        return _make_strategy(
            stages=[["factor"], ["usual_lim"]],
            alt_dag=[["func_prop"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "factor",
                    "First: factor tan u − sin u = tan u(1 − cos u) (order 3).",
                    "First: factor tan u − sin u = tan u(1 − cos u) (order 3).",
                ),
                _stage_item(
                    "usual_lim",
                    "Next: divide by x³ and apply tan u/u and (1−cos u)/u².",
                    "Next: divide by x³ and apply tan u/u and (1−cos u)/u².",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "trig_challenge_sqrt_one_minus_cos":
        return _make_strategy(
            stages=[["func_prop"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "func_prop",
                    "First: apply 1 − cos(ax) = 2sin²(ax/2) so √(sin²) = |sin|.",
                    "First: apply 1 − cos(ax) = 2sin²(ax/2) so √(sin²) = |sin|.",
                ),
                _stage_item(
                    "usual_lim",
                    "Next: divide by x and apply sin(kx)/x → k.",
                    "Next: divide by x and apply sin(kx)/x → k.",
                ),
            ],
            indeterminate_form=fi,
            trap_note=BilingualText(
                ar="Absolute-value trap: √(sin² u) = |sin u|, so the sign depends on x → 0⁺ or x → 0⁻.",
                fr="Absolute-value trap: √(sin² u) = |sin u|, so the sign depends on x → 0⁺ or x → 0⁻.",
            ),
        )
    if sp_name == "trig_challenge_of_sqrt":
        return _make_strategy(
            stages=[["subst"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "subst",
                    "First: set t = √x → 0⁺ so x = t².",
                    "First: set t = √x → 0⁺ so x = t².",
                ),
                _stage_item(
                    "usual_lim",
                    "Next: apply (1−cos(at))/t² → a²/2.",
                    "Next: apply (1−cos(at))/t² → a²/2.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "trig_challenge_over_sqrt_conj":
        return _make_strategy(
            stages=[["conj_2"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "conj_2",
                    "First: multiply by Conjugate² to expose x in the denominator.",
                    "First: multiply by Conjugate² to expose x in the denominator.",
                ),
                _stage_item(
                    "usual_lim",
                    "Next: apply the standard limit sin(ax)/x or tan(ax)/x.",
                    "Next: apply the standard limit sin(ax)/x or tan(ax)/x.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name.startswith("trig_challenge_pi_4_tan"):
        return _make_strategy(
            stages=[["func_prop"]],
            alt_dag=[["subst"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "func_prop",
                    "Rewrite tan x − 1 = (sin x − cos x)/cos x and cancel directly.",
                    "Rewrite tan x − 1 = (sin x − cos x)/cos x and cancel directly.",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name.startswith("trig_challenge_pi_"):
        return _make_strategy(
            stages=[["subst"], ["usual_lim"]],
            alt_dag=[["subst"], ["func_prop"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "subst",
                    "First: set t = x − special angle → 0.",
                    "First: set t = x − special angle → 0.",
                ),
                _stage_item(
                    "usual_lim",
                    "Next: simplify with angle-addition formulas, then apply sin t/t and (cos t−1)/t.",
                    "Next: simplify with angle-addition formulas, then apply sin t/t and (cos t−1)/t.",
                ),
            ],
            indeterminate_form=fi,
        )

    # 8. Natural Logarithm Limits
    if sp_name in ("ln_croissance_inf_zero", "ln_zero_plus_basic", "ln_zero_plus_sq"):
        return _make_strategy(
            stages=[["usual_lim"]],
            alt_dag=[["subst"], ["usual_lim"]] if sp_name == "ln_zero_plus_sq" else None,
            explanations=[
                _stage_item(
                    "usual_lim",
                    "Apply standard logarithmic growth limits (ln x/xⁿ → 0 or xⁿ ln x → 0).",
                    "Apply standard logarithmic growth limits (ln x/xⁿ → 0 or xⁿ ln x → 0).",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name in ("ln_croissance_inf_ratio", "ln_inf_minus_inf"):
        return _make_strategy(
            stages=[["dominant"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "dominant",
                    "First: factor out the highest power of x.",
                    "First: factor out the highest power of x.",
                ),
                _stage_item(
                    "usual_lim",
                    "Next: apply the standard limit ln(ax+b)/xᵖ → 0.",
                    "Next: apply the standard limit ln(ax+b)/xᵖ → 0.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "ln_ratio_of_logs":
        return _make_strategy(
            stages=[["dominant"], ["func_prop"]],
            explanations=[
                _stage_item(
                    "dominant",
                    "First: factor out the highest power of x inside each ln.",
                    "First: factor out the highest power of x inside each ln.",
                ),
                _stage_item(
                    "func_prop",
                    "Next: use ln(A·B) = ln A + ln B and simplify by ln x.",
                    "Next: use ln(A·B) = ln A + ln B and simplify by ln x.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "ln_x_times_diff":
        return _make_strategy(
            stages=[["func_prop"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "func_prop",
                    "First: use ln A − ln B = ln(A/B) to expose ln(1 + u).",
                    "First: use ln A − ln B = ln(A/B) to expose ln(1 + u).",
                ),
                _stage_item(
                    "usual_lim",
                    "Next: apply the standard limit ln(1+u)/u → 1 as u → 0.",
                    "Next: apply the standard limit ln(1+u)/u → 1 as u → 0.",
                ),
            ],
            indeterminate_form=fi,
        )

    # 9. Exponential Limits
    if sp_name in ("exp_croissance_pos_inf", "exp_croissance_neg_inf"):
        return _make_strategy(
            stages=[["usual_lim"]],
            explanations=[
                _stage_item(
                    "usual_lim",
                    "Apply standard exponential growth limits (eˣ/xⁿ → +∞ or xⁿeˣ → 0).",
                    "Apply standard exponential growth limits (eˣ/xⁿ → +∞ or xⁿeˣ → 0).",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name == "exp_rational_+oo":
        return _make_strategy(
            stages=[["dominant"]],
            explanations=[
                _stage_item(
                    "dominant",
                    "At +∞: factor numerator and denominator by the dominant term e²ˣ (since e⁻ˣ → 0).",
                    "At +∞: factor numerator and denominator by the dominant term e²ˣ (since e⁻ˣ → 0).",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name == "exp_rational_-oo":
        return _make_strategy(
            stages=[["direct"]],
            explanations=[
                _stage_item(
                    "direct",
                    "Trap at −∞: direct substitution since lim eˣ = 0 (not an indeterminate form).",
                    "Trap at −∞: direct substitution since lim eˣ = 0 (not an indeterminate form).",
                )
            ],
            indeterminate_form=fi,
            trap_note=BilingualText(
                ar="Trap at −∞: do not factor by e²ˣ at −∞ — eˣ → 0 directly.",
                fr="Trap at −∞: do not factor by e²ˣ at −∞ — eˣ → 0 directly.",
            ),
        )
    if sp_name == "exp_inf_minus_poly":
        return _make_strategy(
            stages=[["dominant"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "dominant",
                    "First: factor out the dominant exponential term eᵏˣ to resolve ∞ − ∞.",
                    "First: factor out the dominant exponential term eᵏˣ to resolve ∞ − ∞.",
                ),
                _stage_item(
                    "usual_lim",
                    "Next: apply the standard limit xᵖ/eᵏˣ → 0 as x → +∞.",
                    "Next: apply the standard limit xᵖ/eᵏˣ → 0 as x → +∞.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "exp_ln_asymptote_combo":
        return _make_strategy(
            stages=[["dominant"], ["func_prop"]],
            explanations=[
                _stage_item(
                    "dominant",
                    "First: factor out eᵏˣ inside the logarithm ln.",
                    "First: factor out eᵏˣ inside the logarithm ln.",
                ),
                _stage_item(
                    "func_prop",
                    "Next: apply ln(eᵏˣ·U) = kx + ln(U) to cancel kx with −kx.",
                    "Next: apply ln(eᵏˣ·U) = kx + ln(U) to cancel kx with −kx.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "exp_x_times_e_inv_x":
        return _make_strategy(
            stages=[["subst"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "subst",
                    "First: set t = 1/x → 0⁺ as x → +∞.",
                    "First: set t = 1/x → 0⁺ as x → +∞.",
                ),
                _stage_item(
                    "usual_lim",
                    "Next: apply the standard limit (eᵃᵗ − 1)/t → a.",
                    "Next: apply the standard limit (eᵃᵗ − 1)/t → a.",
                ),
            ],
            indeterminate_form=fi,
        )

    # 10. Chapter 2: Sequences
    if sp_name == "seq_lim_rational":
        return _make_strategy(
            stages=[["dominant_n"]],
            explanations=[
                _stage_item(
                    "dominant_n",
                    "Rational expression in n at +∞: take the ratio of dominant terms.",
                    "Rational expression in n at +∞: take the ratio of dominant terms.",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name == "seq_lim_geo_power":
        return _make_strategy(
            stages=[["geo_rule"]],
            explanations=[
                _stage_item(
                    "geo_rule",
                    "Compare the ratio q to 1: |q|<1 ⇒ qⁿ → 0, and q>1 ⇒ qⁿ → +∞.",
                    "Compare the ratio q to 1: |q|<1 ⇒ qⁿ → 0, and q>1 ⇒ qⁿ → +∞.",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name == "seq_lim_hidden_base_trap":
        return _make_strategy(
            stages=[["power_rewrite"], ["dominant_n"]],
            explanations=[
                _stage_item(
                    "power_rewrite",
                    "First: reveal the hidden base by rewriting 2²ⁿ = 4ⁿ and splitting pⁿ⁺ᵏ.",
                    "First: reveal the hidden base by rewriting 2²ⁿ = 4ⁿ and splitting pⁿ⁺ᵏ.",
                ),
                _stage_item(
                    "dominant_n",
                    "Next: factor out the dominant base pⁿ as n → +∞.",
                    "Next: factor out the dominant base pⁿ as n → +∞.",
                ),
            ],
            indeterminate_form=fi,
            trap_note=BilingualText(
                ar="Hidden-base trap: rewrite 2²ⁿ = 4ⁿ before choosing the dominant base.",
                fr="Hidden-base trap: rewrite 2²ⁿ = 4ⁿ before choosing the dominant base.",
            ),
        )
    if sp_name == "seq_lim_dominant_exp":
        has_shift = "^{n+" in ex.expr_latex or "^{n-" in ex.expr_latex
        if has_shift:
            return _make_strategy(
                stages=[["power_rewrite"], ["dominant_n"]],
                explanations=[
                    _stage_item(
                        "power_rewrite",
                        "First: split shifted powers pⁿ⁺ᵏ = pᵏ·pⁿ.",
                        "First: split shifted powers pⁿ⁺ᵏ = pᵏ·pⁿ.",
                    ),
                    _stage_item(
                        "dominant_n",
                        "Next: factor out the dominant exponential base pⁿ.",
                        "Next: factor out the dominant exponential base pⁿ.",
                    ),
                ],
                indeterminate_form=fi,
            )
        return _make_strategy(
            stages=[["dominant_n"]],
            explanations=[
                _stage_item(
                    "dominant_n",
                    "Factor out the dominant exponential base pⁿ in numerator and denominator.",
                    "Factor out the dominant exponential base pⁿ in numerator and denominator.",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name == "seq_lim_squeeze":
        return _make_strategy(
            stages=[["squeeze_n"]],
            explanations=[
                _stage_item(
                    "squeeze_n",
                    "Bound the oscillating term between −1 and 1 and apply the Squeeze Theorem.",
                    "Bound the oscillating term between −1 and 1 and apply the Squeeze Theorem.",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name.startswith("seq_lim_comp_"):
        return _make_strategy(
            stages=[["dominant_n"], ["continuity_comp"]],
            explanations=[
                _stage_item(
                    "dominant_n",
                    "First: factor out pⁿ to find the limit of the inner sequence.",
                    "First: factor out pⁿ to find the limit of the inner sequence.",
                ),
                _stage_item(
                    "continuity_comp",
                    "Next: pass the limit through continuity of the outer function.",
                    "Next: pass the limit through continuity of the outer function.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name in ("seq_ag_ratio", "seq_ag_v0", "seq_homo_geo_ratio", "seq_homo_arith_diff"):
        return _make_strategy(
            stages=[["aux_seq"]],
            explanations=[
                _stage_item(
                    "aux_seq",
                    "Study the auxiliary sequence (vₙ) to determine its ratio/difference or v₀.",
                    "Study the auxiliary sequence (vₙ) to determine its ratio/difference or v₀.",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name in ("seq_ag_general_un", "seq_ag_sum_vn", "seq_homo_geo_isolate", "seq_homo_arith_isolate"):
        return _make_strategy(
            stages=[["aux_seq"], ["isolate_un"]],
            explanations=[
                _stage_item(
                    "aux_seq",
                    "First: determine the geometric/arithmetic parameters of (vₙ) in terms of n.",
                    "First: determine the geometric/arithmetic parameters of (vₙ) in terms of n.",
                ),
                _stage_item(
                    "isolate_un",
                    "Next: isolate uₙ in terms of vₙ (or apply the sum formula Sₙ).",
                    "Next: isolate uₙ in terms of vₙ (or apply the sum formula Sₙ).",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name in ("seq_ag_limit", "seq_homo_geo_limit"):
        return _make_strategy(
            stages=[["aux_seq"], ["isolate_un"], ["geo_rule"]],
            explanations=[
                _stage_item(
                    "aux_seq",
                    "First: find the ratio and first term of the geometric sequence (vₙ).",
                    "First: find the ratio and first term of the geometric sequence (vₙ).",
                ),
                _stage_item(
                    "isolate_un",
                    "Next: express uₙ in terms of vₙ.",
                    "Next: express uₙ in terms of vₙ.",
                ),
                _stage_item(
                    "geo_rule",
                    "Finally: compare q to 1 to find lim qⁿ and deduce lim uₙ.",
                    "Finally: compare q to 1 to find lim qⁿ and deduce lim uₙ.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name in ("seq_fp_sqrt", "seq_fp_interval_trap", "seq_fp_threshold_rank"):
        trap = (
            BilingualText(
                ar="Interval trap: f(l)=l has two roots — keep only the root inside the interval I.",
                fr="Interval trap: f(l)=l has two roots — keep only the root inside the interval I.",
            )
            if sp_name == "seq_fp_interval_trap"
            else None
        )
        return _make_strategy(
            stages=[["fixed_point"]],
            explanations=[
                _stage_item(
                    "fixed_point",
                    "Solve f(l)=l in the interval I (or solve the inequality for the threshold rank n₀).",
                    "Solve f(l)=l in the interval I (or solve the inequality for the threshold rank n₀).",
                )
            ],
            indeterminate_form=fi,
            trap_note=trap,
        )

    raise ValueError(f"Unhandled sub_pattern for strategy extraction: {sp_name} (tech={ex.technique.value})")


def _check_against_dag(
    submitted: list[str],
    stages: list[list[str]],
) -> tuple[bool, bool, tuple[str, str] | None]:
    """Check submitted sequence against a stage DAG.

    Returns (matches_set, matches_order, violated_pair_if_any).
    """
    required = {t for st in stages for t in st}
    sub_set = set(submitted)
    if sub_set != required:
        return False, False, None

    pos = {t: idx for idx, t in enumerate(submitted)}
    for i in range(len(stages)):
        for j in range(i + 1, len(stages)):
            for earlier in stages[i]:
                for later in stages[j]:
                    if pos[earlier] > pos[later]:
                        return True, False, (earlier, later)
    return True, True, None


def grade_strategy_answer(
    submitted_tools: list[str],
    strategy: dict[str, Any],
) -> dict[str, Any]:
    """Grade the student's ordered mental strategy plan against the exact DAG blueprint."""
    # Deduplicate preserving order
    clean: list[str] = []
    for raw in submitted_tools:
        tid = str(raw).strip()
        if tid and tid not in clean:
            clean.append(tid)

    if not clean:
        return {
            "valid_syntax": False,
            "is_correct": False,
            "status": "empty",
            "submitted": [],
            "canonical_order": strategy["canonical_order"],
            "message": {
                "ar": "Select at least one tool before checking.",
                "fr": "Select at least one tool before checking.",
            },
        }

    primary_stages: list[list[str]] = strategy["stages"]
    alt_dags: list[list[list[str]]] = strategy.get("alt_stages") or []
    canonical: list[str] = strategy["canonical_order"]
    required_set = {t for st in primary_stages for t in st}

    # Exact canonical match?
    if clean == canonical:
        return {
            "valid_syntax": True,
            "is_correct": True,
            "status": "exact",
            "submitted": clean,
            "canonical_order": canonical,
            "message": {
                "ar": "Correct. Strategy and order match 100%.",
                "fr": "Correct. Strategy and order match 100%.",
            },
        }

    # Valid alternative topological order of primary DAG?
    matches_set, matches_order, violated = _check_against_dag(clean, primary_stages)
    if matches_set and matches_order:
        canon_ar = " → ".join(ALL_TOOLS_BY_ID[t].short_ar for t in canonical)
        canon_fr = " → ".join(ALL_TOOLS_BY_ID[t].short_fr for t in canonical)
        return {
            "valid_syntax": True,
            "is_correct": True,
            "status": "exact_alt",
            "submitted": clean,
            "canonical_order": canonical,
            "message": {
                "ar": f"Exact. Both orders are mathematically valid (usual: {canon_ar}).",
                "fr": f"Exact. Both orders are mathematically valid (usual: {canon_fr}).",
            },
        }

    # Valid alternative textbook derivation DAG?
    for alt in alt_dags:
        a_set, a_ord, _ = _check_against_dag(clean, alt)
        if a_set and a_ord:
            return {
                "valid_syntax": True,
                "is_correct": True,
                "status": "exact_alt",
                "submitted": clean,
                "canonical_order": canonical,
                "message": {
                    "ar": "Correct. This alternative method is mathematically valid.",
                    "fr": "Correct. This alternative method is mathematically valid.",
                },
            }

    # Right tools, WRONG order!
    if matches_set and not matches_order and violated is not None:
        first_id, second_id = violated
        f_tool = ALL_TOOLS_BY_ID[first_id]
        s_tool = ALL_TOOLS_BY_ID[second_id]
        return {
            "valid_syntax": True,
            "is_correct": False,
            "status": "wrong_order",
            "submitted": clean,
            "canonical_order": canonical,
            "order_violation": [first_id, second_id],
            "confusion_pairs": [],
            "message": {
                "ar": f"Right tools, wrong order: apply '{f_tool.short_ar}' before '{s_tool.short_ar}'.",
                "fr": f"Right tools, wrong order: apply '{f_tool.short_fr}' before '{s_tool.short_fr}'.",
            },
        }

    # Also check wrong order against alt DAG
    for alt in alt_dags:
        a_set, a_ord, a_viol = _check_against_dag(clean, alt)
        if a_set and not a_ord and a_viol is not None:
            f_tool = ALL_TOOLS_BY_ID[a_viol[0]]
            s_tool = ALL_TOOLS_BY_ID[a_viol[1]]
            return {
                "valid_syntax": True,
                "is_correct": False,
                "status": "wrong_order",
                "submitted": clean,
                "canonical_order": canonical,
                "order_violation": [a_viol[0], a_viol[1]],
                "confusion_pairs": [],
                "message": {
                    "ar": f"Right tools, wrong order: apply '{f_tool.short_ar}' before '{s_tool.short_ar}'.",
                    "fr": f"Right tools, wrong order: apply '{f_tool.short_fr}' before '{s_tool.short_fr}'.",
                },
            }

    # Wrong tool set — non-spoiling diagnostic hint!
    missing = sorted(required_set - set(clean))
    extra = sorted(set(clean) - required_set)
    has_trap = strategy.get("trap_note") is not None

    confusion_pairs: list[list[str]] = []
    if missing and extra:
        for i in range(max(len(missing), len(extra))):
            e_t = missing[min(i, len(missing) - 1)]
            c_t = extra[min(i, len(extra) - 1)]
            confusion_pairs.append([e_t, c_t])
    elif missing:
        for e_t in missing:
            confusion_pairs.append([e_t, "__missed__"])
    elif extra:
        for c_t in extra:
            confusion_pairs.append(["__none__", c_t])

    if missing and not extra:
        msg_ar = f"Good start, but {len(missing)} tool{'s are' if len(missing) > 1 else ' is'} still missing from the plan."
        msg_fr = f"Good start, but {len(missing)} tool{'s are' if len(missing) > 1 else ' is'} still missing from the plan."
        status = "missing"
    elif extra and not missing:
        trap_ar = " (check: possible trap)" if has_trap else ""
        trap_fr = " (check: possible trap)" if has_trap else ""
        msg_ar = f"You added {len(extra)} unnecessary tool{'s' if len(extra) > 1 else ''}{trap_ar}."
        msg_fr = f"You added {len(extra)} unnecessary tool{'s' if len(extra) > 1 else ''}{trap_fr}."
        status = "extra"
    else:
        trap_ar = " Check the indeterminate form and traps closely." if has_trap else ""
        trap_fr = " Check the indeterminate form and traps closely." if has_trap else ""
        msg_ar = f"Plan mismatch (wrong tool selected and a needed tool is missing).{trap_ar}"
        msg_fr = f"Plan mismatch (wrong tool selected and a needed tool is missing).{trap_fr}"
        status = "wrong_tools"

    return {
        "valid_syntax": True,
        "is_correct": False,
        "status": status,
        "submitted": clean,
        "canonical_order": canonical,
        "order_violation": None,
        "confusion_pairs": confusion_pairs,
        "message": {
            "ar": msg_ar,
            "fr": msg_fr,
        },
    }

"""Step-by-step mental transformation chain builder & SymPy final sign/value checker."""

from __future__ import annotations

import re
from typing import Any

import sympy as sp

from .models import AnswerKind, Chapter, GeneratedExercise
from .strategy import ALL_TOOLS_BY_ID


FINAL_BUCKETS: tuple[dict[str, str], ...] = (
    {"id": "pos_inf", "label_ar": "+∞", "label_fr": "+∞", "color_hex": "#38BDF8"},
    {"id": "neg_inf", "label_ar": "−∞", "label_fr": "−∞", "color_hex": "#F87171"},
    {"id": "zero", "label_ar": "0", "label_fr": "0", "color_hex": "#A78BFA"},
    {"id": "pos_finite", "label_ar": "Real > 0", "label_fr": "Real > 0", "color_hex": "#4ADE80"},
    {"id": "neg_finite", "label_ar": "Real < 0", "label_fr": "Real < 0", "color_hex": "#FBBF24"},
)


def compute_final_bucket(ex: GeneratedExercise) -> dict[str, Any] | None:
    """Compute exact final sign/type bucket directly from SymPy answer_sympy_str."""
    if ex.answer_kind != AnswerKind.CONSTANT:
        return None
    raw = (ex.answer_sympy_str or "").strip()
    if raw in ("oo", "+oo", "inf", "+inf"):
        correct = "pos_inf"
    elif raw in ("-oo", "-inf"):
        correct = "neg_inf"
    else:
        try:
            expr = sp.sympify(raw)
            if expr == sp.oo:
                correct = "pos_inf"
            elif expr == -sp.oo:
                correct = "neg_inf"
            elif expr.free_symbols:
                return None
            else:
                val = complex(expr.evalf(30))
                if abs(val.imag) > 1e-9:
                    return None
                if abs(val.real) < 1e-12:
                    correct = "zero"
                elif val.real > 0:
                    correct = "pos_finite"
                else:
                    correct = "neg_finite"
        except Exception:
            return None

    return {
        "question_ar": "Quick check without exact calculation: what is the nature of the limit?",
        "question_fr": "Quick check without exact calculation: what is the nature of the limit?",
        "correct_bucket": correct,
        "options": list(FINAL_BUCKETS),
    }


def _strip_limit_answer(tex: str) -> str:
    """Strip '= <final answer>' from an intermediate step formula to avoid spoiling the value."""
    s = (tex or "").strip()
    # If step contains \implies ... final result, keep only the left-hand transformation
    if r"\implies" in s:
        s = s.split(r"\implies")[0].strip()
    if r"\to" in s and not s.startswith(r"\lim") and "FI" not in s:
        # Remove trailing " \to <value>" when it leaks the final answer
        m = re.match(r"^(.*)\\to\s*[^\\]*$", s)
        if m and m.group(1).strip():
            s = m.group(1).strip()
    return s


def _safe_step_latex(ex: GeneratedExercise, step_idx: int, fallback: str) -> str:
    """Extract a non-spoiling intermediate formula for step_idx."""
    if not ex.steps:
        return fallback
    ans_tex = (ex.answer_latex or "").strip()
    # Pick the closest algebraic transformation step (skip pure FI header at index 0 if possible)
    candidates = []
    if step_idx + 1 < len(ex.steps):
        candidates.append(ex.steps[step_idx + 1].latex)
    if step_idx < len(ex.steps):
        candidates.append(ex.steps[step_idx].latex)
    for raw in candidates:
        cleaned = _strip_limit_answer(raw)
        if not cleaned or "FI" in cleaned:
            continue
        # Never show final "= <answer>" inside an intermediate mental prompt!
        if ans_tex and cleaned.endswith(f"= {ans_tex}"):
            cleaned = cleaned[: -(len(ans_tex) + 2)].strip()
        if cleaned.startswith(r"\lim_") and "=" in cleaned:
            # Keep only the expression after the first "=" if it doesn't leak final answer
            parts = cleaned.split("=")
            if len(parts) >= 2 and parts[1].strip():
                candidate = parts[1].strip()
                if ans_tex and candidate == ans_tex:
                    continue
                return candidate
        if cleaned and (not ans_tex or cleaned != ans_tex):
            return cleaned
    return fallback


def build_mental_chain(ex: GeneratedExercise, strategy: dict[str, Any]) -> dict[str, Any]:
    """Build step-by-step live transformation frames + final sign/value sanity check."""
    stages: list[list[str]] = strategy["stages"]
    step_cards: list[dict[str, Any]] = strategy.get("step_cards") or []
    card_by_tool = {c["tool_id"]: c for c in step_cards}

    frames: list[dict[str, Any]] = []
    current_latex = ex.full_limit_latex

    for stage_idx, layer in enumerate(stages):
        valid_tools = list(layer)
        # Allow any tool from alternative DAG at same stage depth
        for alt in strategy.get("alt_stages") or []:
            if stage_idx < len(alt):
                for t in alt[stage_idx]:
                    if t not in valid_tools:
                        valid_tools.append(t)

        primary_tool_id = layer[0]
        primary_tool = ALL_TOOLS_BY_ID[primary_tool_id]
        card = card_by_tool.get(primary_tool_id, {})

        # For frame 0 show the exact original limit; for frame >=1 show the transformed expression!
        display_latex = current_latex
        if stage_idx > 0:
            next_tex = _safe_step_latex(ex, stage_idx - 1, current_latex)
            # Only upgrade display if it actually looks like a useful formula (not identical noise)
            if next_tex and next_tex != ex.answer_latex:
                display_latex = next_tex
                current_latex = next_tex

        if stage_idx == 0:
            prompt_ar = "Step 1: which tool do you apply first?"
            prompt_fr = "Step 1: which tool do you apply first?"
        elif stage_idx == len(stages) - 1:
            prompt_ar = f"Step {stage_idx + 1} (final): which tool concludes the limit?"
            prompt_fr = f"Step {stage_idx + 1} (final): which tool concludes the limit?"
        else:
            prompt_ar = f"Step {stage_idx + 1}: after this transformation, what comes next?"
            prompt_fr = f"Step {stage_idx + 1}: after this transformation, what comes next?"

        if len(layer) > 1:
            prompt_ar += f" ({len(layer)} independent tools — pick any one not yet used)"
            prompt_fr += f" ({len(layer)} independent tools — pick any one not yet used)"

        # Build concise transition text without spoiling subsequent steps
        after_ar = card.get("reason_ar") or primary_tool.desc_ar
        after_fr = card.get("reason_fr") or primary_tool.desc_fr

        frames.append({
            "stage_index": stage_idx,
            "prompt_ar": prompt_ar,
            "prompt_fr": prompt_fr,
            "expr_latex": display_latex,
            "required_tools": list(layer),
            "valid_tools": valid_tools,
            "primary_tool": primary_tool_id,
            "transition_ar": after_ar,
            "transition_fr": after_fr,
        })

    # For Limits with constant answer, append exact final sign/value sanity check
    final_check = compute_final_bucket(ex) if ex.chapter == Chapter.LIMITS else None

    return {
        "frames": frames,
        "final_check": final_check,
        "total_stages": len(frames),
    }


def build_highlighted_latex(ex: GeneratedExercise, strategy: dict[str, Any]) -> dict[str, Any] | None:
    """Color-code exact visual triggers inside KaTeX using \\textcolor{#HEX}{...} after solving."""
    sp_name = ex.sub_pattern
    pt_kind = ex.point.kind
    expr = ex.expr_latex
    pt_tex = ex.point.point_latex()
    legend: list[dict[str, str]] = []

    if ex.chapter == Chapter.SEQUENCES:
        if sp_name == "seq_lim_hidden_base_trap":
            hl = re.sub(r"(\d+\^\{2n\})", r"\\textcolor{#FB923C}{\1}", expr)
            legend.append({"color_hex": "#FB923C", "ar": "Hidden base (2²ⁿ = 4ⁿ)", "fr": "Hidden base (2²ⁿ = 4ⁿ)"})
            return {"latex": rf"\lim_{{n \to +\infty}} {hl}", "legend": legend}
        if sp_name == "seq_lim_squeeze":
            hl = re.sub(r"(\(-1\)\^n|\\cos\(n\)|\\sin\(n\))", r"\\textcolor{#F87171}{\1}", expr)
            legend.append({"color_hex": "#F87171", "ar": "Bounded oscillating term in [−1, 1]", "fr": "Bounded oscillating term in [−1, 1]"})
            return {"latex": rf"\lim_{{n \to +\infty}} {hl}", "legend": legend}
        return None

    # Highlight x -> -oo in bright red trap color whenever relevant
    pt_colored = pt_tex
    if pt_kind == "-oo":
        pt_colored = r"\textcolor{#F87171}{-\infty}" if sp_name != "exp_rational_-oo" else r"\textcolor{#4ADE80}{-\infty}"
        legend.append({
            "color_hex": "#4ADE80" if sp_name == "exp_rational_-oo" else "#F87171",
            "ar": "eˣ → 0 directly at −∞" if sp_name == "exp_rational_-oo" else "Sign trap at −∞ (|x| = −x)",
            "fr": "eˣ → 0 directly at −∞" if sp_name == "exp_rational_-oo" else "Sign trap at −∞ (|x| = −x)",
        })

    # Specific trigger highlights (always brace-balanced for nested ^{2}!)
    hl_expr = expr
    if sp_name == "sqrt_no_conj_trap":
        hl_expr, changed = _colorize_macro(hl_expr, r"\sqrt", "#FBBF24", max_count=1)
        if changed:
            legend.append({"color_hex": "#FBBF24", "ar": "Unequal coefficients (no conjugate)", "fr": "Unequal coefficients (no conjugate)"})
    elif sp_name == "poly_one_sided_inf":
        np_p, dp_p = _extract_frac_pair(expr)
        if np_p and dp_p:
            hl_expr = rf"\frac{{\textcolor{{#4ADE80}}{{{np_p}}}}}{{\textcolor{{#F87171}}{{{dp_p}}}}}"
            legend.append({"color_hex": "#4ADE80", "ar": "Nonzero numerator (k)", "fr": "Nonzero numerator (k)"})
            legend.append({"color_hex": "#F87171", "ar": "Vanishing denominator — check 0± sign", "fr": "Vanishing denominator — check 0± sign"})
    elif sp_name.startswith("reciprocal_order"):
        num_p, den_p = _extract_frac_pair(expr)
        if num_p and den_p:
            hl_expr = rf"\frac{{\textcolor{{#F472B6}}{{{num_p}}}}}{{\textcolor{{#3B82F6}}{{{den_p}}}}}"
            legend.append({"color_hex": "#F472B6", "ar": "Common denominator first", "fr": "Common denominator first"})
            legend.append({"color_hex": "#3B82F6", "ar": "Denominator (step 2)", "fr": "Denominator (step 2)"})
    elif sp_name.startswith("trig_squeeze_"):
        hl_expr, changed = _colorize_func(hl_expr, ("sin", "cos"), "#F87171")
        if changed:
            legend.append({"color_hex": "#F87171", "ar": "Bounded function in [−1, 1] (Squeeze Theorem)", "fr": "Bounded function in [−1, 1] (Squeeze Theorem)"})
    elif sp_name.startswith("add_zero_"):
        hl_expr, c_n = _colorize_macro_opt(hl_expr, r"\sqrt", "#A78BFA")
        hl_expr, c_2 = _colorize_macro(hl_expr, r"\sqrt", "#2DD4BF")
        if c_2:
            legend.append({"color_hex": "#2DD4BF", "ar": "Square root (Conjugate²)", "fr": "Square root (Conjugate²)"})
        if c_n:
            legend.append({"color_hex": "#A78BFA", "ar": "Order ≥ 3 root (split ±L)", "fr": "Order ≥ 3 root (split ±L)"})
    elif ex.brick_meta:
        bm = ex.brick_meta
        num_p, den_p = _extract_frac_pair(expr)
        if num_p and den_p:
            fam_color = {
                "linear": "#9CA3AF",
                "poly_factor": "#3B82F6",
                "sqrt_conjugate": "#2DD4BF",
                "nth_root": "#A78BFA",
                "add_sub_zero": "#FBBF24",
                "trig": "#60A5FA",
                "ln_limits": "#34D399",
                "exp_limits": "#FB923C",
            }
            nc = fam_color.get(bm.get("num_family", ""), "#2DD4BF")
            dc = fam_color.get(bm.get("den_family", ""), "#3B82F6")
            if nc != dc:
                hl_expr = rf"\frac{{\textcolor{{{nc}}}{{{num_p}}}}}{{\textcolor{{{dc}}}{{{den_p}}}}}"
                legend.append({"color_hex": nc, "ar": "Numerator trigger", "fr": "Numerator trigger"})
                legend.append({"color_hex": dc, "ar": "Denominator trigger", "fr": "Denominator trigger"})
    elif sp_name == "exp_rational_-oo":
        hl_expr, changed = _colorize_exp(hl_expr, "#4ADE80")
        if changed and not legend:
            legend.append({"color_hex": "#4ADE80", "ar": "eˣ → 0 directly at −∞", "fr": "eˣ → 0 directly at −∞"})
    elif sp_name == "exp_rational_+oo":
        hl_expr, changed = _colorize_exp(hl_expr, "#38BDF8")
        if changed:
            legend.append({"color_hex": "#38BDF8", "ar": "Dominant exponential term for factoring", "fr": "Dominant exponential term for factoring"})

    # General brace-balanced fallback so standard sqrt / nth_root / trig / ln / exp limits always highlight
    if not legend:
        canon = strategy.get("canonical_order") or []
        if "conj_n" in canon:
            hl_expr, changed = _colorize_macro_opt(hl_expr, r"\sqrt", "#A78BFA")
            if changed:
                legend.append({"color_hex": "#A78BFA", "ar": "n-th root (conjugate / substitution)", "fr": "n-th root (conjugate / substitution)"})
        if not legend and "conj_2" in canon:
            hl_expr, changed = _colorize_macro(hl_expr, r"\sqrt", "#2DD4BF")
            if changed:
                legend.append({"color_hex": "#2DD4BF", "ar": "Conjugate² trigger", "fr": "Conjugate² trigger"})
        if not legend and "trig_std" in canon:
            hl_expr, changed = _colorize_func(hl_expr, ("sin", "cos", "tan"), "#60A5FA")
            if changed:
                legend.append({"color_hex": "#60A5FA", "ar": "Standard trigonometric term", "fr": "Standard trigonometric term"})
        if not legend and "ln_std" in canon:
            hl_expr, changed = _colorize_func(hl_expr, ("ln",), "#34D399")
            if changed:
                legend.append({"color_hex": "#34D399", "ar": "Logarithmic term (ln)", "fr": "Logarithmic term (ln)"})
        if not legend and "exp_std" in canon:
            hl_expr, changed = _colorize_exp(hl_expr, "#FB923C")
            if changed:
                legend.append({"color_hex": "#FB923C", "ar": "Exponential term (exp)", "fr": "Exponential term (exp)"})
        if not legend and ("factor" in canon or "dominant" in canon):
            num_p, den_p = _extract_frac_pair(expr)
            if num_p and den_p:
                col = "#38BDF8" if "dominant" in canon else "#3B82F6"
                hl_expr = rf"\frac{{\textcolor{{{col}}}{{{num_p}}}}}{{\textcolor{{{col}}}{{{den_p}}}}}"
                legend.append({
                    "color_hex": col,
                    "ar": "Dominant terms in numerator and denominator" if "dominant" in canon else "Common factor to cancel",
                    "fr": "Dominant terms in numerator and denominator" if "dominant" in canon else "Common factor to cancel",
                })

    if not legend:
        return None

    body = hl_expr.strip()
    if any(op in body for op in (" + ", " - ")) and not body.startswith(r"\frac"):
        body = rf"\left({body}\right)"
    return {
        "latex": rf"\lim_{{x \to {pt_colored}}} {body}",
        "legend": legend,
    }


def _colorize_macro(tex: str, macro: str, color: str, max_count: int = 0) -> tuple[str, bool]:
    """Wrap macro{...} (without [opt]) using brace-balanced scanning."""
    out: list[str] = []
    i = 0
    count = 0
    mlen = len(macro)
    while i < len(tex):
        if tex.startswith(macro, i) and (max_count == 0 or count < max_count):
            j = i + mlen
            if j < len(tex) and tex[j] == "{":
                parsed = _read_braced(tex, j)
                if parsed is not None:
                    _, end = parsed
                    out.append(rf"\textcolor{{{color}}}{{{tex[i:end]}}}")
                    i = end
                    count += 1
                    continue
        out.append(tex[i])
        i += 1
    return "".join(out), count > 0


def _colorize_macro_opt(tex: str, macro: str, color: str) -> tuple[str, bool]:
    """Wrap macro[n]{...} (e.g. \\sqrt[3]{x^{3}+1}) using brace-balanced scanning."""
    out: list[str] = []
    i = 0
    count = 0
    mlen = len(macro)
    while i < len(tex):
        if tex.startswith(macro, i):
            j = i + mlen
            if j < len(tex) and tex[j] == "[":
                rb = tex.find("]", j + 1)
                if rb != -1 and rb + 1 < len(tex) and tex[rb + 1] == "{":
                    parsed = _read_braced(tex, rb + 1)
                    if parsed is not None:
                        _, end = parsed
                        out.append(rf"\textcolor{{{color}}}{{{tex[i:end]}}}")
                        i = end
                        count += 1
                        continue
        out.append(tex[i])
        i += 1
    return "".join(out), count > 0


def _colorize_func(tex: str, names: tuple[str, ...], color: str) -> tuple[str, bool]:
    """Wrap \\sin(...), \\cos(...), \\tan(...), \\ln(...) with balanced parens."""
    out: list[str] = []
    i = 0
    count = 0
    while i < len(tex):
        matched = False
        for name in names:
            token = "\\" + name
            if tex.startswith(token, i):
                j = i + len(token)
                # Handle optional \left( ... \right) or plain (...)
                if tex.startswith(r"\left(", j):
                    end = _find_matching_left_right(tex, j)
                    if end is not None:
                        out.append(rf"\textcolor{{{color}}}{{{tex[i:end]}}}")
                        i = end
                        count += 1
                        matched = True
                        break
                elif j < len(tex) and tex[j] == "(":
                    end = _find_matching_paren(tex, j)
                    if end is not None:
                        out.append(rf"\textcolor{{{color}}}{{{tex[i:end]}}}")
                        i = end
                        count += 1
                        matched = True
                        break
        if not matched:
            out.append(tex[i])
            i += 1
    return "".join(out), count > 0


def _colorize_exp(tex: str, color: str) -> tuple[str, bool]:
    """Wrap e^{...} or e^x using brace-balanced scanning."""
    out: list[str] = []
    i = 0
    count = 0
    while i < len(tex):
        if tex.startswith("e^{", i) and (i == 0 or not tex[i - 1].isalpha()):
            parsed = _read_braced(tex, i + 2)
            if parsed is not None:
                _, end = parsed
                out.append(rf"\textcolor{{{color}}}{{{tex[i:end]}}}")
                i = end
                count += 1
                continue
        if tex.startswith("e^", i) and i + 2 < len(tex) and tex[i + 2].isalnum() and (i == 0 or not tex[i - 1].isalpha()):
            out.append(rf"\textcolor{{{color}}}{{{tex[i:i+3]}}}")
            i += 3
            count += 1
            continue
        out.append(tex[i])
        i += 1
    return "".join(out), count > 0


def _find_matching_paren(s: str, start: int) -> int | None:
    depth = 0
    i = start
    while i < len(s):
        if s[i] == "(":
            depth += 1
        elif s[i] == ")":
            depth -= 1
            if depth == 0:
                return i + 1
        i += 1
    return None


def _find_matching_left_right(s: str, start: int) -> int | None:
    depth = 0
    i = start
    while i < len(s):
        if s.startswith(r"\left(", i):
            depth += 1
            i += 6
        elif s.startswith(r"\right)", i):
            depth -= 1
            i += 7
            if depth == 0:
                return i
        else:
            i += 1
    return None


def _extract_frac_pair(tex: str) -> tuple[str | None, str | None]:
    """Extract top-level \\frac{num}{den} brace groups cleanly."""
    s = tex.strip()
    if not s.startswith(r"\frac{"):
        return None, None
    p1 = _read_braced(s, 5)
    if p1 is None:
        return None, None
    num, pos = p1
    if pos >= len(s) or s[pos] != "{":
        return None, None
    p2 = _read_braced(s, pos)
    if p2 is None:
        return None, None
    den, end_pos = p2
    if end_pos != len(s):
        return None, None
    return num, den


def _extract_frac_part(tex: str, idx: int) -> str | None:
    pair = _extract_frac_pair(tex)
    return pair[idx]


def _read_braced(s: str, start: int) -> tuple[str, int] | None:
    if start >= len(s) or s[start] != "{":
        return None
    depth = 0
    i = start
    while i < len(s):
        if s[i] == "{":
            depth += 1
        elif s[i] == "}":
            depth -= 1
            if depth == 0:
                return s[start + 1 : i], i + 1
        i += 1
    return None

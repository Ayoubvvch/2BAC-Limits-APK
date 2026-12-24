"""Generator for 2BAC PC natural logarithm (ln) limits with SymPy CAS verification."""

from __future__ import annotations

import random

import sympy as sp

from ..bricks import (
    _nonzero_int,
    make_ln_brick,
    make_poly_brick,
    make_sqrt_conj_brick,
)
from ..formatting import (
    X,
    limit_statement_latex,
    linear_factor_latex,
    poly_latex,
    signed_combo_latex,
    value_latex,
)
from ..models import (
    ApproachSide,
    BilingualText,
    Difficulty,
    GeneratedExercise,
    LimitPoint,
    SolutionStep,
    Technique,
)
from .common import assemble_vanishing_fraction, make_linear_brick, verified_generate


def _build_ln_croissance_inf(
    rng: random.Random,
    seed: str,
    difficulty: Difficulty,
) -> tuple[GeneratedExercise, sp.Expr, sp.Expr]:
    """(a*ln(b*x + c) + d*x^p) / (e*x^p + f) or a*ln(b*x+c)/x^p at +oo."""
    point = LimitPoint(kind="+oo", side=ApproachSide.POS_INF)
    a = _nonzero_int(rng, -5, 5)
    b = rng.choice([1, 2, 3])
    c = rng.randint(0, 6)
    p = rng.choice([1, 2]) if difficulty == Difficulty.BASIC else rng.choice([1, 2, 3])

    arg_expr = sp.Integer(b) * X + sp.Integer(c)
    arg_tex = poly_latex(arg_expr)
    ln_tex = rf"\ln({arg_tex})"

    if difficulty == Difficulty.BASIC and rng.random() < 0.55:
        d = rng.randint(-5, 5)
        num_expr = sp.Integer(a) * sp.log(arg_expr) + sp.Integer(d)
        den_expr = X**p
        expr = num_expr / den_expr

        a_prefix = "" if a == 1 else ("-" if a == -1 else str(a))
        num_tex = f"{a_prefix}{ln_tex}"
        if d != 0:
            num_tex = signed_combo_latex(num_tex, "+" if d > 0 else "-", str(abs(d)))
        den_tex = "x" if p == 1 else f"x^{{{p}}}"
        full_tex = rf"\frac{{{num_tex}}}{{{den_tex}}}"
        expected = sp.Integer(0)

        steps = [
            SolutionStep(
                title=BilingualText(ar="Identify the Indeterminate Form", fr="Identify the Indeterminate Form"),
                explanation=BilingualText(
                    ar=r"As $x \to +\infty$, $\ln(" + arg_tex + r") \to +\infty$ and $" + den_tex + r" \to +\infty$, giving the Indeterminate Form $\frac{\infty}{\infty}$.",
                    fr=r"As $x \to +\infty$, $\ln(" + arg_tex + r") \to +\infty$ and $" + den_tex + r" \to +\infty$, giving the Indeterminate Form $\frac{\infty}{\infty}$.",
                ),
                latex=rf"\lim_{{x \to +\infty}} {full_tex} \quad \left(\text{{Indet. Form }} \frac{{\infty}}{{\infty}}\right)",
            ),
            SolutionStep(
                title=BilingualText(ar="Standard Logarithmic Growth Limit", fr="Standard Logarithmic Growth Limit"),
                explanation=BilingualText(
                    ar=rf"Apply the Standard Limit $\lim_{{t \to +\infty}} \frac{{\ln t}}{{t^{{{p}}}}} = 0$ (setting $t = {arg_tex} \to +\infty$):",
                    fr=rf"Apply the Standard Limit $\lim_{{t \to +\infty}} \frac{{\ln t}}{{t^{{{p}}}}} = 0$ (setting $t = {arg_tex} \to +\infty$):",
                ),
                latex=rf"\lim_{{x \to +\infty}} {full_tex} = 0",
            ),
        ]
        sub_pat = "ln_croissance_inf_zero"
    else:
        # (d*x^p + a*ln(bx + c)) / (e*x^p + f) -> d / e
        d = _nonzero_int(rng, -4, 4)
        e = _nonzero_int(rng, -4, 4)
        f = rng.randint(-5, 5)
        num_expr = sp.Integer(d) * X**p + sp.Integer(a) * sp.log(arg_expr)
        den_expr = sp.Integer(e) * X**p + sp.Integer(f)
        expr = num_expr / den_expr

        xp_tex = "x" if p == 1 else f"x^{{{p}}}"
        d_xp = poly_latex(sp.Integer(d) * X**p)
        a_abs = "" if abs(a) == 1 else str(abs(a))
        num_tex = signed_combo_latex(d_xp, "+" if a > 0 else "-", f"{a_abs}{ln_tex}")
        den_tex = poly_latex(den_expr)
        full_tex = rf"\frac{{{num_tex}}}{{{den_tex}}}"
        expected = sp.Rational(d, e)

        den_sign = "+" if f > 0 else ("-" if f < 0 else "")
        den_tail = "" if f == 0 else rf"\frac{{{abs(f)}}}{{{xp_tex}}}"
        steps = [
            SolutionStep(
                title=BilingualText(ar="Factor Out the Dominant Term", fr="Factor Out the Dominant Term"),
                explanation=BilingualText(
                    ar=rf"Factor numerator and denominator by ${xp_tex}$ to apply $\lim_{{x \to +\infty}} \frac{{\ln({arg_tex})}}{{{xp_tex}}} = 0$:",
                    fr=rf"Factor numerator and denominator by ${xp_tex}$ to apply $\lim_{{x \to +\infty}} \frac{{\ln({arg_tex})}}{{{xp_tex}}} = 0$:",
                ),
                latex=rf"{full_tex} = \frac{{{d} {'+' if a > 0 else '-'} {a_abs}\frac{{{ln_tex}}}{{{xp_tex}}}}}{{{e} {den_sign} {den_tail}}}",
            ),
            SolutionStep(
                title=BilingualText(ar="Take the Limit", fr="Take the Limit"),
                explanation=BilingualText(
                    ar=rf"Since $\frac{{\ln({arg_tex})}}{{{xp_tex}}} \to 0$, we get:",
                    fr=rf"Since $\frac{{\ln({arg_tex})}}{{{xp_tex}}} \to 0$, we get:",
                ),
                latex=rf"\lim_{{x \to +\infty}} {full_tex} = {value_latex(expected)}",
            ),
        ]
        sub_pat = "ln_croissance_inf_ratio"

    ex = GeneratedExercise(
        seed=seed,
        technique=Technique.LN_LIMITS,
        sub_pattern=sub_pat,
        difficulty=difficulty,
        point=point,
        expr_latex=full_tex,
        full_limit_latex=limit_statement_latex(full_tex, point),
        answer_latex=value_latex(expected),
        answer_sympy_str=str(expected),
        indeterminate_form="oo/oo",
        hints=[
            BilingualText(
                ar=r"Factor out the highest power of $x$ and apply the Standard Limit $\lim_{x \to +\infty} \frac{\ln x}{x^n} = 0$.",
                fr=r"Factor out the highest power of $x$ and apply the Standard Limit $\lim_{x \to +\infty} \frac{\ln x}{x^n} = 0$.",
            )
        ],
        steps=steps,
        tags=["ln", "croissance_comparee"],
    )
    return ex, expr, expected


def _build_ln_zero_plus(
    rng: random.Random,
    seed: str,
    difficulty: Difficulty,
) -> tuple[GeneratedExercise, sp.Expr, sp.Expr]:
    """x^p * (a*ln(b*x) + c) + d as x -> 0+."""
    point = LimitPoint(kind="finite", value=0, side=ApproachSide.RIGHT)
    a = _nonzero_int(rng, -5, 5)
    b = rng.choice([1, 2, 3])
    c = rng.randint(-4, 4)
    d = rng.randint(-5, 5)
    p = 1 if difficulty == Difficulty.BASIC else rng.choice([1, 2])
    ln_pwr = 1 if difficulty != Difficulty.CHALLENGE else rng.choice([1, 2])

    bx_tex = "x" if b == 1 else f"{b}x"
    xp_tex = "x" if p == 1 else f"x^{{{p}}}"

    if ln_pwr == 2:
        expr = sp.Integer(a) * (X**p) * (sp.log(X) ** 2) + sp.Integer(d)
        a_pre = "" if a == 1 else ("-" if a == -1 else str(a))
        core_tex = rf"{a_pre}{xp_tex}(\ln x)^2"
        full_tex = core_tex if d == 0 else signed_combo_latex(core_tex, "+" if d > 0 else "-", str(abs(d)))
        expected = sp.Integer(d)
        hint_ar = r"Rewrite $x(\ln x)^2 = 4\left(\sqrt{x}\ln(\sqrt{x})\right)^2$ and apply the Standard Limit $\lim_{t \to 0^+} t\ln t = 0$."
        hint_fr = r"Rewrite $x(\ln x)^2 = 4\left(\sqrt{x}\ln(\sqrt{x})\right)^2$ and apply the Standard Limit $\lim_{t \to 0^+} t\ln t = 0$."
        step_expl_ar = r"Setting $t = \sqrt{x} \to 0^+$ gives $x(\ln x)^2 = 4(t \ln t)^2 \to 0$, hence:"
        step_expl_fr = r"Setting $t = \sqrt{x} \to 0^+$ gives $x(\ln x)^2 = 4(t \ln t)^2 \to 0$, hence:"
        sub_pat = "ln_zero_plus_sq"
    else:
        inner = sp.Integer(a) * sp.log(sp.Integer(b) * X) + sp.Integer(c)
        expr = (X**p) * inner + sp.Integer(d)
        a_pre = "" if a == 1 else ("-" if a == -1 else str(a))
        inner_tex = f"{a_pre}\\ln({bx_tex})" if c == 0 else signed_combo_latex(f"{a_pre}\\ln({bx_tex})", "+" if c > 0 else "-", str(abs(c)))
        core_tex = rf"{xp_tex}\left({inner_tex}\right)" if c != 0 else rf"{a_pre}{xp_tex}\ln({bx_tex})"
        full_tex = core_tex if d == 0 else signed_combo_latex(core_tex, "+" if d > 0 else "-", str(abs(d)))
        expected = sp.Integer(d)
        hint_ar = r"Expand the expression and apply the Standard Limit $\lim_{x \to 0^+} x^n \ln x = 0$."
        hint_fr = r"Expand the expression and apply the Standard Limit $\lim_{x \to 0^+} x^n \ln x = 0$."
        step_expl_ar = rf"Rewrite $\ln({bx_tex}) = \ln {b} + \ln x$ and apply the Standard Limit $\lim_{{x \to 0^+}} {xp_tex}\ln x = 0$:" if b > 1 else rf"Expand and apply the Standard Limit $\lim_{{x \to 0^+}} {xp_tex}\ln x = 0$:"
        step_expl_fr = rf"Rewrite $\ln({bx_tex}) = \ln {b} + \ln x$ and apply the Standard Limit $\lim_{{x \to 0^+}} {xp_tex}\ln x = 0$:" if b > 1 else rf"Expand and apply the Standard Limit $\lim_{{x \to 0^+}} {xp_tex}\ln x = 0$:"
        sub_pat = "ln_zero_plus_basic"

    steps = [
        SolutionStep(
            title=BilingualText(ar="Indeterminate Form at $0^+$", fr="Indeterminate Form at $0^+$"),
            explanation=BilingualText(
                ar=r"As $x \to 0^+$, $x \to 0^+$ and $\ln x \to -\infty$, giving the Indeterminate Form $0 \times (-\infty)$.",
                fr=r"As $x \to 0^+$, $x \to 0^+$ and $\ln x \to -\infty$, giving the Indeterminate Form $0 \times (-\infty)$.",
            ),
            latex=rf"\lim_{{x \to 0^+}} \left({full_tex}\right) \quad (\text{{Indet. Form }} 0 \times \infty)",
        ),
        SolutionStep(
            title=BilingualText(ar="Apply the Standard Logarithmic Limit", fr="Apply the Standard Logarithmic Limit"),
            explanation=BilingualText(ar=step_expl_ar, fr=step_expl_fr),
            latex=rf"\lim_{{x \to 0^+}} \left({full_tex}\right) = {value_latex(expected)}",
        ),
    ]

    ex = GeneratedExercise(
        seed=seed,
        technique=Technique.LN_LIMITS,
        sub_pattern=sub_pat,
        difficulty=difficulty,
        point=point,
        expr_latex=full_tex,
        full_limit_latex=limit_statement_latex(full_tex, point),
        answer_latex=value_latex(expected),
        answer_sympy_str=str(expected),
        indeterminate_form="0 * oo",
        hints=[BilingualText(ar=hint_ar, fr=hint_fr)],
        steps=steps,
        tags=["ln", "zero_plus"],
    )
    return ex, expr, expected


def _build_ln_taux_accroissement(
    rng: random.Random,
    seed: str,
    difficulty: Difficulty,
) -> tuple[GeneratedExercise, sp.Expr, sp.Expr]:
    """Finite 0/0 limit using ln VanishingBrick over linear/poly/sqrt brick."""
    x0 = rng.choice([0, 1]) if difficulty == Difficulty.BASIC else rng.choice([-2, -1, 0, 1, 2, 3])
    poly_deg = 1 if difficulty == Difficulty.BASIC else rng.choice([1, 2])
    num = make_ln_brick(rng, x0, poly_deg=poly_deg)

    if difficulty == Difficulty.BASIC:
        den = make_linear_brick(x0, coeff=_nonzero_int(rng, -3, 3))
        sub_pat = "ln_taux_basic"
    elif difficulty == Difficulty.INTERMEDIATE:
        den = make_poly_brick(rng, x0, min_deg=2, max_deg=2, coeff_bound=3)
        sub_pat = "ln_taux_poly"
    else:
        den = make_sqrt_conj_brick(rng, x0, two_roots=False, poly_deg=1)
        sub_pat = "ln_over_sqrt"

    if difficulty != Difficulty.BASIC and rng.random() < 0.35:
        num, den = den, num

    ex = assemble_vanishing_fraction(
        seed=seed,
        technique=Technique.LN_LIMITS,
        sub_pattern=sub_pat,
        difficulty=difficulty,
        num=num,
        den=den,
        tags=["ln", "taux_accroissement"],
    )
    return ex, num.expr / den.expr, sp.sympify(ex.answer_sympy_str)


def _build_ln_inf_minus_inf(
    rng: random.Random,
    seed: str,
    difficulty: Difficulty,
) -> tuple[GeneratedExercise, sp.Expr, sp.Expr]:
    """a*x^p - b*ln(c*x + d) at +oo (factor by x^p -> +-oo)."""
    point = LimitPoint(kind="+oo", side=ApproachSide.POS_INF)
    a = _nonzero_int(rng, -4, 4)
    # Choose b with same sign as a so a*x^p - b*ln(...) is truly oo - oo!
    b = rng.choice([1, 2, 3, 4]) * (1 if a > 0 else -1)
    c = rng.choice([1, 2, 3])
    d = rng.randint(1, 5)
    p = rng.choice([1, 2])

    arg_expr = sp.Integer(c) * X + sp.Integer(d)
    arg_tex = poly_latex(arg_expr)
    expr = sp.Integer(a) * (X**p) - sp.Integer(b) * sp.log(arg_expr)

    xp_tex = "x" if p == 1 else f"x^{{{p}}}"
    left_tex = poly_latex(sp.Integer(a) * (X**p))
    b_abs = "" if abs(b) == 1 else str(abs(b))
    full_tex = signed_combo_latex(left_tex, "-" if b > 0 else "+", rf"{b_abs}\ln({arg_tex})")
    expected = sp.oo if a > 0 else -sp.oo

    steps = [
        SolutionStep(
            title=BilingualText(ar="Identify the Indeterminate Form", fr="Identify the Indeterminate Form"),
            explanation=BilingualText(
                ar=r"As $x \to +\infty$, we get the Indeterminate Form $\infty - \infty$.",
                fr=r"As $x \to +\infty$, we get the Indeterminate Form $\infty - \infty$.",
            ),
            latex=rf"\lim_{{x \to +\infty}} \left({full_tex}\right) \quad (\text{{Indet. Form }} \infty - \infty)",
        ),
        SolutionStep(
            title=BilingualText(ar=rf"Factor Out ${xp_tex}$ and Compare Growth", fr=rf"Factor Out ${xp_tex}$ and Compare Growth"),
            explanation=BilingualText(
                ar=rf"Factor out ${xp_tex}$ and apply $\lim_{{x \to +\infty}} \frac{{\ln({arg_tex})}}{{{xp_tex}}} = 0$:",
                fr=rf"Factor out ${xp_tex}$ and apply $\lim_{{x \to +\infty}} \frac{{\ln({arg_tex})}}{{{xp_tex}}} = 0$:",
            ),
            latex=rf"{full_tex} = {xp_tex}\left({a} {'-' if b > 0 else '+'} {b_abs}\frac{{\ln({arg_tex})}}{{{xp_tex}}}\right) \to {value_latex(expected)}",
        ),
    ]

    ex = GeneratedExercise(
        seed=seed,
        technique=Technique.LN_LIMITS,
        sub_pattern="ln_inf_minus_inf",
        difficulty=difficulty,
        point=point,
        expr_latex=full_tex,
        full_limit_latex=limit_statement_latex(full_tex, point),
        answer_latex=value_latex(expected),
        answer_sympy_str=str(expected),
        indeterminate_form="oo - oo",
        hints=[
            BilingualText(
                ar=rf"Factor out ${xp_tex}$ to turn $\infty - \infty$ into a product, then apply $\lim_{{x \to +\infty}} \frac{{\ln x}}{{{xp_tex}}} = 0$.",
                fr=rf"Factor out ${xp_tex}$ to turn $\infty - \infty$ into a product, then apply $\lim_{{x \to +\infty}} \frac{{\ln x}}{{{xp_tex}}} = 0$.",
            )
        ],
        steps=steps,
        tags=["ln", "inf_minus_inf"],
    )
    return ex, expr, expected


def _build_ln_ratio_of_logs(
    rng: random.Random,
    seed: str,
    difficulty: Difficulty,
) -> tuple[GeneratedExercise, sp.Expr, sp.Expr]:
    """ln(a*x^p + b*x + c) / ln(d*x^q + e) as x -> +oo -> p / q."""
    point = LimitPoint(kind="+oo", side=ApproachSide.POS_INF)
    p = rng.choice([2, 3, 4])
    q = rng.choice([1, 2, 3])
    while p == q:
        q = rng.choice([1, 2, 3])
    a = rng.choice([1, 2, 3])
    b = rng.randint(-4, 4)
    c = rng.randint(1, 5)
    d = rng.choice([1, 2, 3])
    e = rng.randint(1, 6)

    p1 = sp.Integer(a) * X**p + sp.Integer(b) * X + sp.Integer(c)
    p2 = sp.Integer(d) * X**q + sp.Integer(e)
    expr = sp.log(p1) / sp.log(p2)

    p1_tex, p2_tex = poly_latex(p1), poly_latex(p2)
    full_tex = rf"\frac{{\ln({p1_tex})}}{{\ln({p2_tex})}}"
    expected = sp.Rational(p, q)

    steps = [
        SolutionStep(
            title=BilingualText(ar="Factor Out the Dominant Term Inside Each Logarithm", fr="Factor Out the Dominant Term Inside Each Logarithm"),
            explanation=BilingualText(
                ar=rf"As $x \to +\infty$, factor by $x^{{{p}}}$ and $x^{{{q}}}$ inside each $\ln$: $\ln({p1_tex}) = {p}\ln x + \ln\left({a} + \dots\right)$ and $\ln({p2_tex}) = {q}\ln x + \ln\left({d} + \dots\right)$.",
                fr=rf"As $x \to +\infty$, factor by $x^{{{p}}}$ and $x^{{{q}}}$ inside each $\ln$: $\ln({p1_tex}) = {p}\ln x + \ln\left({a} + \dots\right)$ and $\ln({p2_tex}) = {q}\ln x + \ln\left({d} + \dots\right)$.",
            ),
            latex=rf"{full_tex} = \frac{{{p} + \frac{{\ln({a} + \dots)}}{{\ln x}}}}{{{q} + \frac{{\ln({d} + \dots)}}{{\ln x}}}}",
        ),
        SolutionStep(
            title=BilingualText(ar="Cancel $\\ln x$ and Evaluate", fr="Cancel $\\ln x$ and Evaluate"),
            explanation=BilingualText(
                ar=r"Since $\ln x \to +\infty$, the residual fractions tend to $0$, giving:",
                fr=r"Since $\ln x \to +\infty$, the residual fractions tend to $0$, giving:",
            ),
            latex=rf"\lim_{{x \to +\infty}} {full_tex} = {value_latex(expected)}",
        ),
    ]

    ex = GeneratedExercise(
        seed=seed,
        technique=Technique.LN_LIMITS,
        sub_pattern="ln_ratio_of_logs",
        difficulty=difficulty,
        point=point,
        expr_latex=full_tex,
        full_limit_latex=limit_statement_latex(full_tex, point),
        answer_latex=value_latex(expected),
        answer_sympy_str=str(expected),
        indeterminate_form="oo/oo",
        hints=[
            BilingualText(
                ar=r"Factor out the highest power of $x$ inside each $\ln$, apply $\ln(A \cdot B) = \ln A + \ln B$, then cancel $\ln x$.",
                fr=r"Factor out the highest power of $x$ inside each $\ln$, apply $\ln(A \cdot B) = \ln A + \ln B$, then cancel $\ln x$.",
            )
        ],
        steps=steps,
        tags=["ln", "oo_over_oo"],
    )
    return ex, expr, expected


def _build_ln_x_diff_inf(
    rng: random.Random,
    seed: str,
    difficulty: Difficulty,
) -> tuple[GeneratedExercise, sp.Expr, sp.Expr]:
    """x * (ln(k*x + a) - ln(k*x + b)) as x -> +oo -> (a - b) / k (classic 2BAC DS challenge!)."""
    point = LimitPoint(kind="+oo", side=ApproachSide.POS_INF)
    k = rng.choice([1, 2, 3])
    a = rng.randint(-5, 6)
    b = rng.randint(-5, 6)
    while a == b:
        b = rng.randint(-5, 6)

    u1 = sp.Integer(k) * X + sp.Integer(a)
    u2 = sp.Integer(k) * X + sp.Integer(b)
    expr = X * (sp.log(u1) - sp.log(u2))

    u1_tex, u2_tex = poly_latex(u1), poly_latex(u2)
    full_tex = rf"x\left(\ln({u1_tex}) - \ln({u2_tex})\right)"
    expected = sp.Rational(a - b, k)
    diff_ab = a - b

    steps = [
        SolutionStep(
            title=BilingualText(ar="Logarithm Quotient Property $\\ln A - \\ln B = \\ln(A/B)$", fr="Logarithm Quotient Property $\\ln A - \\ln B = \\ln(A/B)$"),
            explanation=BilingualText(
                ar=r"As $x \to +\infty$, we have the Indeterminate Form $\infty \times 0$. Combine the logarithms to reveal $\ln(1 + u)$:",
                fr=r"As $x \to +\infty$, we have the Indeterminate Form $\infty \times 0$. Combine the logarithms to reveal $\ln(1 + u)$:",
            ),
            latex=rf"{full_tex} = x\ln\left(\frac{{{u1_tex}}}{{{u2_tex}}}\right) = x\ln\left(1 + \frac{{{diff_ab}}}{{{u2_tex}}}\right)",
        ),
        SolutionStep(
            title=BilingualText(ar=r"Apply $\lim_{u \to 0} \frac{\ln(1+u)}{u} = 1$", fr=r"Apply $\lim_{u \to 0} \frac{\ln(1+u)}{u} = 1$"),
            explanation=BilingualText(
                ar=rf"Set $u = \frac{{{diff_ab}}}{{{u2_tex}}} \to 0$ as $x \to +\infty$:",
                fr=rf"Set $u = \frac{{{diff_ab}}}{{{u2_tex}}} \to 0$ as $x \to +\infty$:",
            ),
            latex=rf"\lim_{{x \to +\infty}} \frac{{{diff_ab}x}}{{{u2_tex}}} \cdot \frac{{\ln(1 + u)}}{{u}} = \frac{{{diff_ab}}}{{{k}}} = {value_latex(expected)}",
        ),
    ]

    ex = GeneratedExercise(
        seed=seed,
        technique=Technique.LN_LIMITS,
        sub_pattern="ln_x_times_diff",
        difficulty=difficulty,
        point=point,
        expr_latex=full_tex,
        full_limit_latex=limit_statement_latex(full_tex, point),
        answer_latex=value_latex(expected),
        answer_sympy_str=str(expected),
        indeterminate_form="oo * 0",
        hints=[
            BilingualText(
                ar=r"Use $\ln A - \ln B = \ln\left(\frac{A}{B}\right)$ and rewrite the fraction as $1 + u(x)$ with $u(x) \to 0$.",
                fr=r"Use $\ln A - \ln B = \ln\left(\frac{A}{B}\right)$ and rewrite the fraction as $1 + u(x)$ with $u(x) \to 0$.",
            )
        ],
        steps=steps,
        tags=["ln", "oo_times_0", "devoir_surveille"],
    )
    return ex, expr, expected


def generate_ln_limits(seed: str, difficulty: Difficulty) -> GeneratedExercise:
    """Generate a SymPy-verified 2BAC PC natural logarithm limit exercise."""

    def _build(rng: random.Random):
        if difficulty == Difficulty.BASIC:
            builder = rng.choices(
                [_build_ln_croissance_inf, _build_ln_zero_plus, _build_ln_taux_accroissement],
                weights=[0.38, 0.32, 0.30],
            )[0]
            return builder(rng, seed, difficulty)
        if difficulty == Difficulty.INTERMEDIATE:
            builder = rng.choices(
                [
                    _build_ln_inf_minus_inf,
                    _build_ln_ratio_of_logs,
                    _build_ln_taux_accroissement,
                    _build_ln_croissance_inf,
                ],
                weights=[0.28, 0.27, 0.25, 0.20],
            )[0]
            return builder(rng, seed, difficulty)
        builder = rng.choices(
            [
                _build_ln_x_diff_inf,
                _build_ln_taux_accroissement,
                _build_ln_zero_plus,
                _build_ln_ratio_of_logs,
            ],
            weights=[0.34, 0.26, 0.22, 0.18],
        )[0]
        return builder(rng, seed, difficulty)

    return verified_generate(seed, _build)

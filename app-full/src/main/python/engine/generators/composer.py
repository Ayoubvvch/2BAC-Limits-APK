"""Hybrid multi-technique composer combining distinct vanishing bricks and wrappers."""

from __future__ import annotations

import random

import sympy as sp

from ..bricks import (
    VanishingBrick,
    _nonzero_int,
    _poly_with_value_at,
    make_add_zero_brick,
    make_exp_brick,
    make_ln_brick,
    make_nth_conj_brick,
    make_poly_brick,
    make_poly_order2_brick,
    make_sqrt_conj_brick,
    make_subst_root_brick,
    make_trig_brick,
    make_trig_order2_brick,
)
from ..formatting import (
    RootN,
    X,
    limit_statement_latex,
    linear_factor_latex,
    poly_latex,
    root_latex,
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
from .common import assemble_vanishing_fraction, maybe_nonvanishing_wrapper, verified_generate


def _make_brick_by_family(rng: random.Random, family: str, x0: int) -> VanishingBrick:
    if family == "poly":
        return make_poly_brick(rng, x0, min_deg=2, max_deg=3, coeff_bound=3)
    if family == "sqrt_conj":
        return make_sqrt_conj_brick(rng, x0, two_roots=rng.choice([False, True]), poly_deg=1)
    if family == "nth_conj":
        return make_nth_conj_brick(rng, x0, n=3, two_roots=False)
    if family == "add_zero":
        return make_add_zero_brick(rng, x0, variant=rng.choice(["mixed_roots", "product_split"]))
    if family == "subst_root":
        return make_subst_root_brick(rng, x0, k=rng.choice([4, 6]))
    if family == "trig":
        return make_trig_brick(rng, x0)
    if family == "ln":
        return make_ln_brick(rng, x0, poly_deg=1)
    if family == "exp":
        return make_exp_brick(rng, x0)
    raise ValueError(f"Unknown brick family: {family}")


def _build_hybrid_pair(rng: random.Random, seed: str, difficulty: Difficulty) -> tuple[GeneratedExercise, sp.Expr, sp.Expr]:
    x0 = _nonzero_int(rng, -4, 4)

    if difficulty == Difficulty.BASIC:
        # Clean pair: radical, trig, ln, or exp brick over polynomial
        num_fam, den_fam = rng.choice([
            ("sqrt_conj", "poly"),
            ("nth_conj", "poly"),
            ("trig", "poly"),
            ("ln", "poly"),
            ("exp", "poly"),
        ])
    elif difficulty == Difficulty.INTERMEDIATE:
        pairs = [
            ("sqrt_conj", "nth_conj"),
            ("nth_conj", "sqrt_conj"),
            ("add_zero", "sqrt_conj"),
            ("subst_root", "poly"),
            ("trig", "sqrt_conj"),
            ("sqrt_conj", "trig"),
            ("ln", "exp"),
            ("exp", "ln"),
            ("ln", "sqrt_conj"),
            ("exp", "trig"),
        ]
        num_fam, den_fam = rng.choice(pairs)
    else:
        families = ["sqrt_conj", "nth_conj", "add_zero", "subst_root", "trig", "ln", "exp"]
        num_fam, den_fam = rng.sample(families, 2)

    num = _make_brick_by_family(rng, num_fam, x0)
    den = _make_brick_by_family(rng, den_fam, x0)

    extra_den = None
    extra_num = None
    if difficulty == Difficulty.CHALLENGE and rng.random() < 0.45:
        if rng.random() < 0.5:
            extra_den = maybe_nonvanishing_wrapper(rng, x0, allow_radical=True)
        else:
            extra_num = maybe_nonvanishing_wrapper(rng, x0, allow_radical=False)

    ex = assemble_vanishing_fraction(
        seed=seed,
        technique=Technique.HYBRID,
        sub_pattern=f"hybrid_{num_fam}_over_{den_fam}",
        difficulty=difficulty,
        num=num,
        den=den,
        extra_den=extra_den,
        extra_num=extra_num,
        tags=["hybrid_composer"],
    )
    full_expr = (num.expr * (extra_num[0] if extra_num else 1)) / (
        den.expr * (extra_den[0] if extra_den else 1)
    )
    return ex, full_expr, sp.sympify(ex.answer_sympy_str)


def _build_reciprocal_wrapper(rng: random.Random, seed: str, difficulty: Difficulty) -> tuple[GeneratedExercise, sp.Expr, sp.Expr]:
    """(1/root_n(P(x)) - 1/L) / D(x) forcing common denominator + conjugate + D's method."""
    x0 = _nonzero_int(rng, -4, 4)
    n = rng.choice([2, 3])
    L = rng.choice([1, 2, 3]) if n == 2 else rng.choice([1, 2])
    p_expr, r_expr = _poly_with_value_at(rng, x0, L**n, deg=1, coeff_bound=4)

    den_fam = "poly" if difficulty == Difficulty.BASIC else rng.choice(["poly", "sqrt_conj", "nth_conj"])
    den = _make_brick_by_family(rng, den_fam, x0)

    p_tex = poly_latex(p_expr)
    rad_tex = root_latex(p_tex, n)
    rad_expr = RootN(p_expr, n)

    top_expr = sp.Integer(1) / rad_expr - sp.Rational(1, L)
    full_expr = top_expr / den.expr

    top_tex = rf"\frac{{1}}{{{rad_tex}}} - \frac{{1}}{{{L}}}"
    full_tex = rf"\frac{{{top_tex}}}{{{den.latex}}}"

    # 1/rad - 1/L = (L - rad) / (L * rad), slope of (L - rad) is -r(x0) / (n * L^(n-1))
    num_slope = sp.simplify(-r_expr.subs(X, x0) / (n * (L ** (n - 1))))
    expected = sp.simplify(num_slope / (sp.Integer(L**2) * den.slope_limit))

    point = LimitPoint(kind="finite", value=x0, side=ApproachSide.BOTH)
    lin_tex = linear_factor_latex("x", x0)

    steps = [
        SolutionStep(
            title=BilingualText(ar="Common Denominator in the Numerator", fr="Common Denominator in the Numerator"),
            explanation=BilingualText(
                ar=f"Direct substitution gives $\\frac{{0}}{{0}}$. First rewrite the numerator over a common denominator:",
                fr=f"Direct substitution gives $\\frac{{0}}{{0}}$. First rewrite the numerator over a common denominator:",
            ),
            latex=rf"{full_tex} = \frac{{{L} - {rad_tex}}}{{{L}\,{rad_tex}\left({den.latex}\right)}}",
        ),
        SolutionStep(
            title=BilingualText(
                ar=f"Order-{n} Conjugate",
                fr=f"Order-{n} Conjugate",
            ),
            explanation=BilingualText(
                ar=f"Apply the order-{n} conjugate to $({L} - {rad_tex})$ to reveal the factor $({lin_tex})$:",
                fr=f"Apply the order-{n} conjugate to $({L} - {rad_tex})$ to reveal the factor $({lin_tex})$:",
            ),
            latex=rf"\lim_{{x \to {x0}}} \frac{{{L} - {rad_tex}}}{{{lin_tex}}} = {value_latex(num_slope)}",
        ),
    ]
    steps.extend(den.steps)
    steps.append(
        SolutionStep(
            title=BilingualText(ar="Cancel and Evaluate", fr="Cancel and Evaluate"),
            explanation=BilingualText(
                ar=f"Combine all factors and evaluate at ${x0}$ (with $L\\sqrt[{n}]{{P({x0})}} = {L**2}$):",
                fr=f"Combine all factors and evaluate at ${x0}$ (with $L\\sqrt[{n}]{{P({x0})}} = {L**2}$):",
            ),
            latex=rf"\lim_{{x \to {x0}}} {full_tex} = \frac{{{value_latex(num_slope)}}}{{{L**2} \cdot ({value_latex(den.slope_limit)})}} = {value_latex(expected)}",
        )
    )

    ex = GeneratedExercise(
        seed=seed,
        technique=Technique.HYBRID,
        sub_pattern=f"reciprocal_order{n}_over_{den_fam}",
        difficulty=difficulty,
        point=point,
        expr_latex=full_tex,
        full_limit_latex=limit_statement_latex(full_tex, point),
        answer_latex=value_latex(expected),
        answer_sympy_str=str(expected),
        indeterminate_form="0/0",
        hints=[
            BilingualText(
                ar="Start with a common denominator in the numerator, then apply the matching conjugate.",
                fr="Start with a common denominator in the numerator, then apply the matching conjugate.",
            ),
            BilingualText(
                ar=f"Denominator: {den.hint_ar}",
                fr=f"Denominator: {den.hint_fr}",
            ) if den.hint_ar else BilingualText(
                ar=f"Cancel $({lin_tex})$.",
                fr=f"Cancel $({lin_tex})$.",
            ),
        ],
        steps=steps,
        tags=["hybrid_composer", "reciprocal_wrapper"],
    )
    return ex, full_expr, expected


def _build_order2_hybrid(
    rng: random.Random,
    seed: str,
    difficulty: Difficulty,
) -> tuple[GeneratedExercise, sp.Expr, sp.Expr]:
    """Compose two order-2 vanishing bricks (e.g. 1 - cos(a(x-x0)) over (x-x0)^2 * Q(x))."""
    x0 = rng.choice([-3, -2, -1, 0, 1, 2, 3])
    trig2 = make_trig_order2_brick(rng, x0)
    poly2 = make_poly_order2_brick(rng, x0, coeff_bound=3)
    if rng.random() < 0.5:
        num, den = trig2, poly2
        sub_name = f"hybrid_order2_{trig2.sub_pattern}_over_poly2"
    else:
        num, den = poly2, trig2
        sub_name = f"hybrid_order2_poly2_over_{trig2.sub_pattern}"

    extra_den = maybe_nonvanishing_wrapper(rng, x0, allow_radical=True) if rng.random() < 0.4 else None
    ex = assemble_vanishing_fraction(
        seed=seed,
        technique=Technique.HYBRID,
        sub_pattern=sub_name,
        difficulty=difficulty,
        num=num,
        den=den,
        extra_den=extra_den,
        tags=["hybrid_composer", "order_2"],
    )
    full_expr = num.expr / (den.expr * (extra_den[0] if extra_den else 1))
    return ex, full_expr, sp.sympify(ex.answer_sympy_str)


def _build_monster_ln_of_trig(
    rng: random.Random,
    seed: str,
    difficulty: Difficulty,
) -> tuple[GeneratedExercise, sp.Expr, sp.Expr]:
    """3-layer monster: ln(1 + sin(ax)) / (sqrt(bx + k^2) - k) as x -> 0."""
    a = _nonzero_int(rng, -5, 5)
    b = _nonzero_int(rng, -5, 5)
    k = rng.choice([1, 2, 3])
    point = LimitPoint(kind="finite", value=0, side=ApproachSide.BOTH)

    num_expr = sp.log(1 + sp.sin(sp.Integer(a) * X))
    inner_expr = sp.Integer(b) * X + sp.Integer(k * k)
    den_expr = RootN(inner_expr, 2) - sp.Integer(k)
    full_expr = num_expr / den_expr

    a_tex = "x" if a == 1 else ("-x" if a == -1 else f"{a}x")
    inner_tex = poly_latex(inner_expr)
    rad_tex = root_latex(inner_tex, 2)
    full_tex = rf"\frac{{\ln(1 + \sin({a_tex}))}}{{{rad_tex} - {k}}}"
    expected = sp.Rational(2 * a * k, b)

    steps = [
        SolutionStep(
            title=BilingualText(ar="3-Layer Composition: ln + sin + Square-Root Conjugate", fr="3-Layer Composition: ln + sin + Square-Root Conjugate"),
            explanation=BilingualText(
                ar=r"At $0$, we get $\frac{0}{0}$. Multiply by the square-root conjugate of the denominator:",
                fr=r"At $0$, we get $\frac{0}{0}$. Multiply by the square-root conjugate of the denominator:",
            ),
            latex=rf"{full_tex} = \frac{{\ln(1+\sin({a_tex}))\left({rad_tex}+{k}\right)}}{{{b}x}}",
        ),
        SolutionStep(
            title=BilingualText(ar="Two Chained Standard Limits", fr="Two Chained Standard Limits"),
            explanation=BilingualText(
                ar=rf"Use $\frac{{\ln(1+\sin({a_tex}))}}{{\sin({a_tex})}} \to 1$, then $\frac{{\sin({a_tex})}}{{x}} \to {a}$:",
                fr=rf"Use $\frac{{\ln(1+\sin({a_tex}))}}{{\sin({a_tex})}} \to 1$, then $\frac{{\sin({a_tex})}}{{x}} \to {a}$:",
            ),
            latex=rf"\lim_{{x \to 0}} {full_tex} = \frac{{{a} \cdot {2*k}}}{{{b}}} = {value_latex(expected)}",
        ),
    ]

    ex = GeneratedExercise(
        seed=seed,
        technique=Technique.HYBRID,
        sub_pattern="monster_ln_of_trig",
        difficulty=difficulty,
        point=point,
        expr_latex=full_tex,
        full_limit_latex=limit_statement_latex(full_tex, point),
        answer_latex=value_latex(expected),
        answer_sympy_str=str(expected),
        indeterminate_form="0/0",
        hints=[
            BilingualText(
                ar=r"Numerator: $\ln(1+u)$ with $u=\sin(ax)$. Denominator: square-root conjugate.",
                fr=r"Numerator: $\ln(1+u)$ with $u=\sin(ax)$. Denominator: square-root conjugate.",
            )
        ],
        steps=steps,
        tags=["hybrid_composer", "monster_3layer", "ln", "trig", "sqrt_conjugate"],
    )
    return ex, full_expr, expected


def _build_monster_exp_of_sqrt(
    rng: random.Random,
    seed: str,
    difficulty: Difficulty,
) -> tuple[GeneratedExercise, sp.Expr, sp.Expr]:
    """3-layer monster: (e^(sqrt(P(x)) - L) - 1) / Q(x) at x0 where P(x0)=L^2, deg(Q)=2."""
    x0 = _nonzero_int(rng, -3, 3)
    L = rng.choice([1, 2, 3])
    p_expr, r_expr = _poly_with_value_at(rng, x0, L * L, deg=1, coeff_bound=3)
    den = make_poly_brick(rng, x0, min_deg=2, max_deg=2, coeff_bound=3)
    point = LimitPoint(kind="finite", value=x0, side=ApproachSide.BOTH)

    u_expr = RootN(p_expr, 2) - sp.Integer(L)
    num_expr = sp.exp(u_expr) - sp.Integer(1)
    full_expr = num_expr / den.expr

    p_tex = poly_latex(p_expr)
    rad_tex = root_latex(p_tex, 2)
    full_tex = rf"\frac{{e^{{{rad_tex} - {L}}} - 1}}{{{den.latex}}}"
    u_slope = sp.simplify(r_expr.subs(X, x0) / (2 * L))
    expected = sp.simplify(u_slope / den.slope_limit)
    lin_tex = linear_factor_latex("x", x0)

    steps = [
        SolutionStep(
            title=BilingualText(ar="3-Layer Composition: exp + Square-Root Conjugate + Factoring", fr="3-Layer Composition: exp + Square-Root Conjugate + Factoring"),
            explanation=BilingualText(
                ar=rf"Set $u(x) = {rad_tex} - {L} \to 0$ as $x \to {x0}$, and write:",
                fr=rf"Set $u(x) = {rad_tex} - {L} \to 0$ as $x \to {x0}$, and write:",
            ),
            latex=rf"{full_tex} = \frac{{e^{{u(x)}}-1}}{{u(x)}} \cdot \frac{{{rad_tex}-{L}}}{{{den.latex}}}",
        ),
        SolutionStep(
            title=BilingualText(ar="Square-Root Conjugate and Denominator Factoring", fr="Square-Root Conjugate and Denominator Factoring"),
            explanation=BilingualText(
                ar=rf"Apply the conjugate in the numerator and factor the denominator by $({lin_tex})$ to cancel and evaluate:",
                fr=rf"Apply the conjugate in the numerator and factor the denominator by $({lin_tex})$ to cancel and evaluate:",
            ),
            latex=rf"\lim_{{x \to {x0}}} {full_tex} = \frac{{{value_latex(u_slope)}}}{{{value_latex(den.slope_limit)}}} = {value_latex(expected)}",
        ),
    ]

    ex = GeneratedExercise(
        seed=seed,
        technique=Technique.HYBRID,
        sub_pattern="monster_exp_of_sqrt",
        difficulty=difficulty,
        point=point,
        expr_latex=full_tex,
        full_limit_latex=limit_statement_latex(full_tex, point),
        answer_latex=value_latex(expected),
        answer_sympy_str=str(expected),
        indeterminate_form="0/0",
        hints=[
            BilingualText(
                ar=r"Isolate $\frac{e^u-1}{u}$ first, then apply the conjugate to $u=\sqrt{P}-L$ and factor the denominator.",
                fr=r"Isolate $\frac{e^u-1}{u}$ first, then apply the conjugate to $u=\sqrt{P}-L$ and factor the denominator.",
            )
        ],
        steps=steps,
        tags=["hybrid_composer", "monster_3layer", "exp", "sqrt_conjugate", "poly_factor"],
    )
    return ex, full_expr, expected


def generate_hybrid(seed: str, difficulty: Difficulty) -> GeneratedExercise:
    """Generate a verified multi-technique composite limit exercise."""

    def _build(rng: random.Random):
        if difficulty == Difficulty.CHALLENGE:
            r = rng.random()
            if r < 0.18:
                return _build_monster_ln_of_trig(rng, seed, difficulty)
            if r < 0.36:
                return _build_monster_exp_of_sqrt(rng, seed, difficulty)
            if r < 0.56:
                return _build_order2_hybrid(rng, seed, difficulty)
            if r < 0.78:
                return _build_reciprocal_wrapper(rng, seed, difficulty)
            return _build_hybrid_pair(rng, seed, difficulty)
        if difficulty == Difficulty.INTERMEDIATE and rng.random() < 0.25:
            return _build_reciprocal_wrapper(rng, seed, difficulty)
        return _build_hybrid_pair(rng, seed, difficulty)

    return verified_generate(seed, _build)

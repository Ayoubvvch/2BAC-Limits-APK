"""Generator for polynomial & rational limits (factoring, oo/oo, one-sided k/0)."""

from __future__ import annotations

import random

import sympy as sp

from ..bricks import _nonzero_int, _random_poly_nonzero_at, make_poly_brick
from ..formatting import (
    X,
    limit_statement_latex,
    linear_factor_latex,
    poly_latex,
    value_latex,
    wrap_parens,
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


def _build_poly_0_0(rng: random.Random, seed: str, difficulty: Difficulty) -> tuple[GeneratedExercise, sp.Expr, sp.Expr]:
    x0 = _nonzero_int(rng, -5, 5)
    if difficulty == Difficulty.BASIC:
        num = make_poly_brick(rng, x0, min_deg=2, max_deg=2, coeff_bound=4)
        den = make_linear_brick(x0, coeff=1) if rng.random() < 0.4 else make_poly_brick(rng, x0, min_deg=1, max_deg=2, coeff_bound=3)
        return _assemble_and_return(seed, "poly_0_0", difficulty, num, den)

    if difficulty == Difficulty.INTERMEDIATE:
        num = make_poly_brick(rng, x0, min_deg=3, max_deg=3, coeff_bound=4)
        den = make_poly_brick(rng, x0, min_deg=2, max_deg=3, coeff_bound=3)
        return _assemble_and_return(seed, "poly_0_0_cubic", difficulty, num, den)

    # Challenge: either double root (x - x0)^2 or reciprocal rational difference
    if rng.random() < 0.5:
        q_num = _random_poly_nonzero_at(rng, x0, rng.randint(0, 1), coeff_bound=4)
        q_den = _random_poly_nonzero_at(rng, x0, rng.randint(0, 1), coeff_bound=4)
        num_expr = sp.expand((X - sp.Integer(x0)) ** 2 * q_num)
        den_expr = sp.expand((X - sp.Integer(x0)) ** 2 * q_den)
        point = LimitPoint(kind="finite", value=x0, side=ApproachSide.BOTH)
        num_tex, den_tex = poly_latex(num_expr), poly_latex(den_expr)
        full_tex = rf"\frac{{{num_tex}}}{{{den_tex}}}"
        expected = sp.simplify(q_num.subs(X, x0) / q_den.subs(X, x0))
        lin_tex = linear_factor_latex("x", x0)

        steps = [
            SolutionStep(
                title=BilingualText(ar="Identify the Indeterminate Form", fr="Identify the Indeterminate Form"),
                explanation=BilingualText(
                    ar=f"Direct substitution at $x={x0}$ gives the Indeterminate Form $\\frac{{0}}{{0}}$.",
                    fr=f"Direct substitution at $x={x0}$ gives the Indeterminate Form $\\frac{{0}}{{0}}$.",
                ),
                latex=rf"\lim_{{x \to {x0}}} {full_tex} \quad \left(\text{{Indet. Form }} \frac{{0}}{{0}}\right)",
            ),
            SolutionStep(
                title=BilingualText(ar="Double Root (Factor Twice)", fr="Double Root (Factor Twice)"),
                explanation=BilingualText(
                    ar=f"Dividing once by $({lin_tex})$ still yields $\\frac{{0}}{{0}}$, so factor out $({lin_tex})^2$:",
                    fr=f"Dividing once by $({lin_tex})$ still yields $\\frac{{0}}{{0}}$, so factor out $({lin_tex})^2$:",
                ),
                latex=rf"{full_tex} = \frac{{({lin_tex})^2({poly_latex(q_num)})}}{{({lin_tex})^2({poly_latex(q_den)})}} = \frac{{{poly_latex(q_num)}}}{{{poly_latex(q_den)}}}",
            ),
            SolutionStep(
                title=BilingualText(ar="Take the Limit", fr="Take the Limit"),
                explanation=BilingualText(
                    ar=f"Substitute $x={x0}$ into the simplified fraction:",
                    fr=f"Substitute $x={x0}$ into the simplified fraction:",
                ),
                latex=rf"\lim_{{x \to {x0}}} {full_tex} = {value_latex(expected)}",
            ),
        ]

        ex = GeneratedExercise(
            seed=seed,
            technique=Technique.POLY_FACTOR,
            sub_pattern="poly_double_root",
            difficulty=difficulty,
            point=point,
            expr_latex=full_tex,
            full_limit_latex=limit_statement_latex(full_tex, point),
            answer_latex=value_latex(expected),
            answer_sympy_str=str(expected),
            indeterminate_form="0/0",
            hints=[
                BilingualText(
                    ar=f"${x0}$ is a Double Root of numerator and denominator; factor out $({lin_tex})^2$.",
                    fr=f"${x0}$ is a Double Root of numerator and denominator; factor out $({lin_tex})^2$.",
                )
            ],
            steps=steps,
            tags=["double_root"],
        )
        return ex, num_expr / den_expr, expected

    # Reciprocal rational difference: a/P1(x) - b/P2(x) where P1(x0)=P2(x0)=0
    # Actually: c1/(x - x0) - c2/(Q(x)*(x - x0)) -> common denominator leaves (c1*Q(x) - c2) / ((x-x0)*Q(x))
    # Build Q(x) such that c1*Q(x0) - c2 == 0 -> i.e. c1*Q(x) - c2 = (x - x0)*H(x)
    q0 = _nonzero_int(rng, -4, 4)
    c1 = rng.choice([1, 2, 3])
    c2 = c1 * q0
    h_expr = _random_poly_nonzero_at(rng, x0, rng.choice([0, 1]), coeff_bound=3)
    # Q(x) = ((x - x0)*H(x) + c2) / c1 -> choose H(x) = c1 * H0(x) so Q has integer coeffs!
    q_expr = sp.expand((X - sp.Integer(x0)) * h_expr + sp.Integer(q0))
    den1 = X - sp.Integer(x0)
    den2 = sp.expand(den1 * q_expr)
    full_expr = sp.Integer(c1) / den1 - sp.Integer(c2) / den2
    full_tex = rf"\frac{{{c1}}}{{{poly_latex(den1)}}} - \frac{{{c2}}}{{{poly_latex(den2)}}}"
    point = LimitPoint(kind="finite", value=x0, side=ApproachSide.BOTH)
    expected = sp.simplify((sp.Integer(c1) * h_expr.subs(X, x0)) / q0)
    lin_tex = linear_factor_latex("x", x0)

    steps = [
        SolutionStep(
            title=BilingualText(ar="Identify the Indeterminate Form", fr="Identify the Indeterminate Form"),
            explanation=BilingualText(
                ar=f"As $x \\to {x0}$, both terms tend to $\\pm\\infty$, giving the Indeterminate Form $\\infty - \\infty$.",
                fr=f"As $x \\to {x0}$, both terms tend to $\\pm\\infty$, giving the Indeterminate Form $\\infty - \\infty$.",
            ),
            latex=rf"\lim_{{x \to {x0}}} \left({full_tex}\right) \quad (\text{{Indet. Form }} \infty - \infty)",
        ),
        SolutionStep(
            title=BilingualText(ar="Common Denominator and Factoring", fr="Common Denominator and Factoring"),
            explanation=BilingualText(
                ar=f"Since ${poly_latex(den2)} = ({lin_tex})({poly_latex(q_expr)})$, put over a common denominator and cancel $({lin_tex})$:",
                fr=f"Since ${poly_latex(den2)} = ({lin_tex})({poly_latex(q_expr)})$, put over a common denominator and cancel $({lin_tex})$:",
            ),
            latex=rf"\frac{{{c1}\left({poly_latex(q_expr)}\right) - {wrap_parens(str(c2))}}}{{({lin_tex})({poly_latex(q_expr)})}} = \frac{{({lin_tex})({poly_latex(sp.Integer(c1) * h_expr)})}}{{({lin_tex})({poly_latex(q_expr)})}} = \frac{{{poly_latex(sp.Integer(c1) * h_expr)}}}{{{poly_latex(q_expr)}}}",
        ),
        SolutionStep(
            title=BilingualText(ar="Final Result", fr="Final Result"),
            explanation=BilingualText(
                ar=f"Substitute $x={x0}$:",
                fr=f"Substitute $x={x0}$:",
            ),
            latex=rf"\lim_{{x \to {x0}}} \left({full_tex}\right) = {value_latex(expected)}",
        ),
    ]

    ex = GeneratedExercise(
        seed=seed,
        technique=Technique.POLY_FACTOR,
        sub_pattern="rational_common_denom",
        difficulty=difficulty,
        point=point,
        expr_latex=full_tex,
        full_limit_latex=limit_statement_latex(full_tex, point),
        answer_latex=value_latex(expected),
        answer_sympy_str=str(expected),
        indeterminate_form="oo - oo",
        hints=[
            BilingualText(
                ar=f"Factor the second denominator and combine over a common denominator to cancel $({lin_tex})$.",
                fr=f"Factor the second denominator and combine over a common denominator to cancel $({lin_tex})$.",
            )
        ],
        steps=steps,
        tags=["common_denominator"],
    )
    return ex, full_expr, expected


def _assemble_and_return(
    seed: str,
    sub_pattern: str,
    difficulty: Difficulty,
    num,
    den,
) -> tuple[GeneratedExercise, sp.Expr, sp.Expr]:
    ex = assemble_vanishing_fraction(
        seed=seed,
        technique=Technique.POLY_FACTOR,
        sub_pattern=sub_pattern,
        difficulty=difficulty,
        num=num,
        den=den,
    )
    return ex, num.expr / den.expr, sp.sympify(ex.answer_sympy_str)


def _build_poly_inf(rng: random.Random, seed: str, difficulty: Difficulty) -> tuple[GeneratedExercise, sp.Expr, sp.Expr]:
    inf_kind = rng.choice(["+oo", "-oo"])
    point = LimitPoint(kind=inf_kind, side=ApproachSide.POS_INF if inf_kind == "+oo" else ApproachSide.NEG_INF)

    if difficulty == Difficulty.BASIC:
        deg_n = rng.choice([2, 3])
        deg_d = deg_n
    else:
        mode = rng.choice(["equal", "top_heavy", "bottom_heavy"])
        if mode == "equal":
            deg_n = deg_d = rng.choice([2, 3, 4])
        elif mode == "top_heavy":
            deg_n = rng.choice([3, 4])
            deg_d = deg_n - rng.choice([1, 2])
        else:
            deg_d = rng.choice([3, 4])
            deg_n = deg_d - rng.choice([1, 2])

    def _rand_poly(d: int) -> tuple[sp.Expr, int]:
        lead = _nonzero_int(rng, -5, 5)
        expr = sp.Integer(lead) * X**d
        for k in range(d):
            expr += sp.Integer(rng.randint(-6, 6)) * X**k
        return sp.expand(expr), lead

    p_expr, a_n = _rand_poly(deg_n)
    q_expr, b_d = _rand_poly(deg_d)
    p_tex, q_tex = poly_latex(p_expr), poly_latex(q_expr)
    full_tex = rf"\frac{{{p_tex}}}{{{q_tex}}}"
    full_expr = p_expr / q_expr

    if deg_n == deg_d:
        expected = sp.Rational(a_n, b_d)
        ratio_tex = rf"\frac{{{a_n}x^{{{deg_n}}}}}{{{b_d}x^{{{deg_d}}}}}"
    elif deg_n < deg_d:
        expected = sp.Integer(0)
        ratio_tex = rf"\frac{{{a_n}x^{{{deg_n}}}}}{{{b_d}x^{{{deg_d}}}}} = \frac{{{a_n}}}{{{b_d}x^{{{deg_d - deg_n}}}}}"
    else:
        diff = deg_n - deg_d
        sign_coeff = 1 if (a_n * b_d > 0) else -1
        sign_x = 1 if (inf_kind == "+oo" or diff % 2 == 0) else -1
        expected = sp.oo if (sign_coeff * sign_x > 0) else -sp.oo
        ratio_tex = rf"\frac{{{a_n}x^{{{deg_n}}}}}{{{b_d}x^{{{deg_d}}}}} = {poly_latex(sp.Rational(a_n, b_d) * X**diff)}"

    steps = [
        SolutionStep(
            title=BilingualText(ar="Dominant Term Rule", fr="Dominant Term Rule"),
            explanation=BilingualText(
                ar=f"As $x \\to {point.point_latex()}$, we get the Indeterminate Form $\\frac{{\\infty}}{{\\infty}}$. For a rational function at infinity, keep only the ratio of the Dominant Terms:",
                fr=f"As $x \\to {point.point_latex()}$, we get the Indeterminate Form $\\frac{{\\infty}}{{\\infty}}$. For a rational function at infinity, keep only the ratio of the Dominant Terms:",
            ),
            latex=rf"\lim_{{x \to {point.point_latex()}}} {full_tex} = \lim_{{x \to {point.point_latex()}}} {ratio_tex} = {value_latex(expected)}",
        )
    ]

    ex = GeneratedExercise(
        seed=seed,
        technique=Technique.POLY_FACTOR,
        sub_pattern="poly_inf_inf",
        difficulty=difficulty,
        point=point,
        expr_latex=full_tex,
        full_limit_latex=limit_statement_latex(full_tex, point),
        answer_latex=value_latex(expected),
        answer_sympy_str=str(expected),
        indeterminate_form="oo/oo",
        hints=[
            BilingualText(
                ar="Rational function at infinity: take the ratio of the Dominant Terms (or factor out the highest power).",
                fr="Rational function at infinity: take the ratio of the Dominant Terms (or factor out the highest power).",
            )
        ],
        steps=steps,
        tags=["highest_degree"],
    )
    return ex, full_expr, expected


def _build_one_sided(rng: random.Random, seed: str, difficulty: Difficulty) -> tuple[GeneratedExercise, sp.Expr, sp.Expr]:
    x0 = _nonzero_int(rng, -4, 4)
    side = rng.choice([ApproachSide.RIGHT, ApproachSide.LEFT])
    point = LimitPoint(kind="finite", value=x0, side=side)

    p_expr = _random_poly_nonzero_at(rng, x0, rng.choice([1, 2]), coeff_bound=4)
    r_expr = _random_poly_nonzero_at(rng, x0, rng.choice([0, 1]), coeff_bound=3)
    q_expr = sp.expand((X - sp.Integer(x0)) * r_expr)

    p0 = int(p_expr.subs(X, x0))
    r0 = int(r_expr.subs(X, x0))
    lin_sign = 1 if side == ApproachSide.RIGHT else -1
    den_zero_sign = lin_sign * (1 if r0 > 0 else -1)
    total_sign = (1 if p0 > 0 else -1) * den_zero_sign
    expected = sp.oo if total_sign > 0 else -sp.oo

    p_tex, q_tex = poly_latex(p_expr), poly_latex(q_expr)
    full_tex = rf"\frac{{{p_tex}}}{{{q_tex}}}"
    zero_tex = "0^+" if den_zero_sign > 0 else "0^-"
    lin_tex = linear_factor_latex("x", x0)

    steps = [
        SolutionStep(
            title=BilingualText(ar="Limits of Numerator and Denominator", fr="Limits of Numerator and Denominator"),
            explanation=BilingualText(
                ar=f"As $x \\to {point.point_latex()}$, the numerator tends to ${p0}$ and the denominator vanishes at ${x0}$; study the denominator's sign.",
                fr=f"As $x \\to {point.point_latex()}$, the numerator tends to ${p0}$ and the denominator vanishes at ${x0}$; study the denominator's sign.",
            ),
            latex=rf"\lim_{{x \to {point.point_latex()}}} ({p_tex}) = {p0}, \quad {q_tex} = ({lin_tex})({poly_latex(r_expr)}) \to {zero_tex}",
        ),
        SolutionStep(
            title=BilingualText(ar="Determine the Final Sign", fr="Determine the Final Sign"),
            explanation=BilingualText(
                ar=f"Since the numerator tends to ${p0}$ and the denominator tends to ${zero_tex}$:",
                fr=f"Since the numerator tends to ${p0}$ and the denominator tends to ${zero_tex}$:",
            ),
            latex=rf"\lim_{{x \to {point.point_latex()}}} {full_tex} = {value_latex(expected)}",
        ),
    ]

    ex = GeneratedExercise(
        seed=seed,
        technique=Technique.POLY_FACTOR,
        sub_pattern="poly_one_sided_inf",
        difficulty=difficulty,
        point=point,
        expr_latex=full_tex,
        full_limit_latex=limit_statement_latex(full_tex, point),
        answer_latex=value_latex(expected),
        answer_sympy_str=str(expected),
        indeterminate_form=f"{p0}/0",
        hints=[
            BilingualText(
                ar=f"Not an Indeterminate Form ($k/0$): study the sign of the denominator to the {'right' if side == ApproachSide.RIGHT else 'left'} of ${x0}$.",
                fr=f"Not an Indeterminate Form ($k/0$): study the sign of the denominator to the {'right' if side == ApproachSide.RIGHT else 'left'} of ${x0}$.",
            )
        ],
        steps=steps,
        tags=["one_sided", "sign_table"],
    )
    return ex, p_expr / q_expr, expected


def generate_poly_factor(seed: str, difficulty: Difficulty) -> GeneratedExercise:
    """Generate a verified polynomial/rational limit exercise."""

    def _build(rng: random.Random):
        if difficulty == Difficulty.BASIC:
            choice = rng.choices(["0_0", "inf"], weights=[0.6, 0.4])[0]
        elif difficulty == Difficulty.INTERMEDIATE:
            choice = rng.choices(["0_0", "inf", "one_sided"], weights=[0.5, 0.25, 0.25])[0]
        else:
            choice = rng.choices(["0_0", "one_sided"], weights=[0.75, 0.25])[0]

        if choice == "0_0":
            return _build_poly_0_0(rng, seed, difficulty)
        if choice == "inf":
            return _build_poly_inf(rng, seed, difficulty)
        return _build_one_sided(rng, seed, difficulty)

    return verified_generate(seed, _build)

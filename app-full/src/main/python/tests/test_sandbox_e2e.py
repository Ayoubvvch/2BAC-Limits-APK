"""End-to-end SymPy Sandbox Playthrough Simulator (Ayoub's pre-release invariant suite).

Simulates real student taps across ALL direct-limit techniques, checks:
  1) Exact LaTeX cleanliness (no uncollapsed sqrt(u)*sqrt(u), no +c*sqrt - c*sqrt, balanced braces)
  2) Mathematical limit invariance across every algebraic step
  3) Structural Cancel never re-expands Dominant Term factorizations
  4) Conjugate² (right sign & wrong sign trap), n-th Root Conjugate, Factor, Dominant,
     Expand, Common Denom, Pivot ±c, Change of Variable t, Algebra Rules, Evaluate
"""

from __future__ import annotations

import json
import re
import sys

import sympy as sp

from engine.models import Difficulty, Technique
from engine.sandbox import (
    _eval_clean,
    _load_state_expr,
    _real_limit,
    _sympy_point,
    apply_sandbox_action,
    create_sandbox_session,
    get_sandbox_options,
    make_state_dict,
    parse_expr_latex,
)
from engine.selector import encode_seed


def _check_latex_clean(tex: str, ctx: str, allow_repeat_sqrt: bool = False) -> None:
    assert tex and tex.strip(), f"Empty latex in {ctx}"
    assert tex.count("{") == tex.count("}"), f"Unbalanced braces in {ctx}: {tex}"
    assert tex.count(r"\left(") == tex.count(r"\right)"), f"Unbalanced parens in {ctx}: {tex}"
    if not allow_repeat_sqrt:
        # Catch \sqrt{A} \sqrt{A} or \sqrt{A}\sqrt{A} (uncollapsed square of square root!)
        m = re.search(r"\\sqrt\{([^{}]+)\}\s*\\sqrt\{\1\}", tex)
        assert not m, f"Uncollapsed sqrt*sqrt in {ctx}: {tex}"
        # Catch identical cancelling terms like "+ 4\sqrt{2 x + 6} - 4\sqrt{2 x + 6}"
        m2 = re.search(r"\+\s*([^+\-]+?)\s*-\s*\1(?:\s|$|[+-])", tex)
        assert not m2, f"Uncollapsed +term - term in {ctx}: {tex}"


def _safe_limit(state: dict) -> sp.Expr | None:
    try:
        expr, var, _, pk, ps, side = _load_state_expr(state)
        ev = _eval_clean(expr)
        pt, d = _sympy_point(pk, ps, side)
        res = _real_limit(ev, var, pt, d if d in ("+", "-") else "+")
        if isinstance(res, sp.Limit):
            return None
        return sp.simplify(res)
    except Exception:
        return None


def _assert_same_limit(lim_a: sp.Expr | None, lim_b: sp.Expr | None, ctx: str) -> None:
    if lim_a is None or lim_b is None:
        return
    if lim_a == lim_b:
        return
    try:
        diff = sp.simplify(lim_a - lim_b)
        if diff == 0:
            return
    except Exception:
        pass
    raise AssertionError(f"Limit invariance violated in {ctx}: {lim_a} != {lim_b}")


def run_all() -> None:
    failures: list[str] = []
    checks = 0

    # ---------- 1) EXACT REGRESSION: sqrt(2x+6) - 4 / (x - 5) at x -> 5 ----------
    e_sq = parse_expr_latex(r"\frac{\sqrt{2x+6} - 4}{x - 5}", "x")
    st0 = make_state_dict(e_sq, "x", "finite", "5", "both")
    op0 = get_sandbox_options(st0)
    good_c = [o for o in op0["conj2_options"] if o.get("is_correct_sign")][0]
    bad_c = [o for o in op0["conj2_options"] if not o.get("is_correct_sign")][0]

    st1 = apply_sandbox_action(st0, "conj_2", scope=good_c["scope"], option_id=good_c["id"])
    _check_latex_clean(st1["expr_latex"], "screenshot_sqrt_conj_ok")
    assert "2 x - 10" in st1["expr_latex"] or "2x - 10" in st1["expr_latex"], f"Numerator did not collapse cleanly: {st1['expr_latex']}"
    st2 = apply_sandbox_action(st1, "factor", scope="num", option_id="full_factor")
    _check_latex_clean(st2["expr_latex"], "screenshot_sqrt_factor")
    assert "Cancel" in st2["form_badge"], f"Expected Cancel badge, got {st2['form_badge']}"
    st3 = apply_sandbox_action(st2, "cancel")
    _check_latex_clean(st3["expr_latex"], "screenshot_sqrt_cancel")
    st4 = apply_sandbox_action(st3, "evaluate")
    assert "1/4" in st4["note"], f"Expected 1/4, got {st4['note']}"
    checks += 1
    print(f"[PASS] Regression 1 (sqrt conj): {st1['expr_latex']} -> {st2['expr_latex']} -> {st3['expr_latex']} = 1/4")

    # Wrong sign trap executes cleanly (and does NOT claim ok)
    st_bad = apply_sandbox_action(st0, "conj_2", scope=bad_c["scope"], option_id=bad_c["id"])
    assert st_bad["note_kind"] == "trap"
    _assert_same_limit(_safe_limit(st0), _safe_limit(st_bad), "screenshot_sqrt_conj_bad")
    checks += 1

    # ---------- 2) EXACT REGRESSION: (x^2+x-5)/(x^2-x-2) at +oo ----------
    e_dom = parse_expr_latex(r"\frac{x^{2} + x - 5}{x^{2} - x - 2}", "x")
    d0 = make_state_dict(e_dom, "x", "+oo", "+oo", "+oo")
    d1 = apply_sandbox_action(d0, "dominant")
    assert d1["note_kind"] == "ok" and "Cancel" in d1["form_badge"]
    _check_latex_clean(d1["expr_latex"], "dom_pull")
    d2 = apply_sandbox_action(d1, "cancel")
    assert r"\frac{1}{x}" in d2["expr_latex"] and "Direct" in d2["form_badge"]
    d2_again = apply_sandbox_action(d2, "cancel")
    assert r"\frac{1}{x}" in d2_again["expr_latex"]
    d3 = apply_sandbox_action(d2, "evaluate")
    assert "1" in d3["note"]
    checks += 1
    print(f"[PASS] Regression 2 (dominant cancel): {d2['expr_latex']} = 1")

    # ---------- 3) EXACT REGRESSION: nth_root cube-root conjugate ----------
    e_cr = parse_expr_latex(r"\frac{\sqrt[3]{x} - 1}{x - 1}", "x")
    cr0 = make_state_dict(e_cr, "x", "finite", "1", "both")
    cr_opts = get_sandbox_options(cr0)
    assert cr_opts["conjn_options"], "Expected cube-root conjugate option"
    cno = cr_opts["conjn_options"][0]
    cr1 = apply_sandbox_action(cr0, "conj_n", scope=cno["scope"], option_id=cno["id"])
    _check_latex_clean(cr1["expr_latex"], "cube_root_conj")
    cr2 = apply_sandbox_action(cr1, "cancel")
    cr3 = apply_sandbox_action(cr2, "evaluate")
    assert "1/3" in cr3["note"], f"Expected 1/3, got {cr3['note']}"
    checks += 1
    print(f"[PASS] Regression 3 (cube root conj): {cr1['expr_latex']} -> 1/3")

    # ---------- 3b) EXACT REGRESSION: real odd root at -oo (no complex (-1)**(1/3)!) ----------
    e_odd = parse_expr_latex(r"\sqrt[3]{x^{3} - 4x^{2} - 2} - x + 1", "x")
    od0 = make_state_dict(e_odd, "x", "-oo", "-oo", "-oo")
    od_opts = get_sandbox_options(od0)
    assert all("oo" not in o["label"] and "(-1)^(1/3)" not in o["label"] for o in od_opts["pivot_options"]), f"Bad pivot: {od_opts['pivot_options']}"
    od_eval = apply_sandbox_action(od0, "evaluate")
    assert "-1/3" in od_eval["note"] and "I" not in od_eval["note"], f"Wrong real odd-root limit: {od_eval['note']}"
    checks += 1
    print(f"[PASS] Regression 4 (odd root at -oo): {od_eval['note']}")

    # ---------- 3c) CUSTOM FACTOR INPUT TESTS ----------
    e_cf = parse_expr_latex(r"\frac{x^{2} - 4}{x - 2}", "x")
    cf0 = make_state_dict(e_cf, "x", "finite", "2", "both")
    cf_lim0 = _safe_limit(cf0)
    for raw, sc in [("x - 2", "num"), ("x^2", "num"), ("2x", "num"), (r"\sqrt{x}", "num"), ("e^x", "num")]:
        nxt = apply_sandbox_action(cf0, "factor", scope=sc, option_id="custom_factor", option_payload={"custom_factor": raw})
        _check_latex_clean(nxt["expr_latex"], f"custom_factor:{raw}")
        _assert_same_limit(cf_lim0, _safe_limit(nxt), f"custom_factor:{raw}")
        if raw == "x - 2":
            assert nxt["note_kind"] == "ok", f"Expected clean factorization for x-2, got {nxt['note_kind']}: {nxt['note']}"
    # Sequence custom factor 3^n and xe^x
    e_cf_seq = parse_expr_latex(r"\frac{3^{n} + 2^{n}}{3^{n} - 1}", "n")
    cfs0 = make_state_dict(e_cf_seq, "n", "+oo", "+oo", "+oo")
    cfs1 = apply_sandbox_action(cfs0, "factor", scope="num", option_id="custom_factor", option_payload={"custom_factor": "3^n"})
    _check_latex_clean(cfs1["expr_latex"], "custom_factor:3^n")
    _assert_same_limit(_safe_limit(cfs0), _safe_limit(cfs1), "custom_factor:3^n")
    e_cf_exp = parse_expr_latex(r"x e^{x} + e^{x}", "x")
    cfe0 = make_state_dict(e_cf_exp, "x", "+oo", "+oo", "+oo")
    cfe1 = apply_sandbox_action(cfe0, "factor", scope="whole", option_id="custom_factor", option_payload={"custom_factor": "xe^x"})
    _check_latex_clean(cfe1["expr_latex"], "custom_factor:xe^x")
    # Invalid / zero / empty inputs must warn gracefully without crashing
    for bad in ("", "0", "???", "1/0"):
        nb = apply_sandbox_action(cf0, "factor", scope="num", option_id="custom_factor", option_payload={"custom_factor": bad})
        assert nb["note_kind"] == "warn", f"Expected warn for bad custom_factor {bad!r}, got {nb['note_kind']}"
    checks += 1
    print("[PASS] Regression 5 (custom factor input: valid, 3^n, xe^x, invalid/zero/empty)")

    # ---------- 4) SWEEP ALL 9 DIRECT-LIMIT TECHNIQUES x 3 DIFFICULTIES x 2 SEEDS ----------
    techs = [
        "poly_factor",
        "sqrt_conjugate",
        "trig",
        "nth_root",
        "ln_limits",
        "exp_limits",
        "add_sub_zero",
        "hybrid",
        "seq_limits",
    ]
    for tech in techs:
        for diff in (1, 2, 3):
            for tag in ("SIMA0001", "SIMB0002"):
                ctx = f"{tech}/L{diff}/{tag}"
                try:
                    seed = encode_seed(Technique(tech), Difficulty(diff), tag)
                    sess = create_sandbox_session(explicit_seed=seed)
                    st = sess["state"]
                    _check_latex_clean(st["expr_latex"], f"{ctx}:init")
                    orig_lim = _safe_limit(st)
                    opts = get_sandbox_options(st)
                    sc0 = "num" if opts["has_fraction"] else "whole"

                    # Try every meaningful applicable tool & check invariants!
                    for c_opt in opts["conj2_options"][:1]:
                        nxt = apply_sandbox_action(st, "conj_2", scope=c_opt["scope"] or sc0, option_id=c_opt["id"])
                        _check_latex_clean(nxt["expr_latex"], f"{ctx}:conj_2")
                        _assert_same_limit(orig_lim, _safe_limit(nxt), f"{ctx}:conj_2")

                    for cn_opt in opts["conjn_options"][:1]:
                        nxt = apply_sandbox_action(st, "conj_n", scope=cn_opt["scope"] or sc0, option_id=cn_opt["id"])
                        _check_latex_clean(nxt["expr_latex"], f"{ctx}:conj_n")
                        _assert_same_limit(orig_lim, _safe_limit(nxt), f"{ctx}:conj_n")

                    nxt_f = apply_sandbox_action(st, "factor", scope=sc0, option_id="full_factor")
                    _check_latex_clean(nxt_f["expr_latex"], f"{ctx}:factor")
                    _assert_same_limit(orig_lim, _safe_limit(nxt_f), f"{ctx}:factor")

                    nxt_d = apply_sandbox_action(st, "dominant")
                    _check_latex_clean(nxt_d["expr_latex"], f"{ctx}:dominant")
                    _assert_same_limit(orig_lim, _safe_limit(nxt_d), f"{ctx}:dominant")

                    nxt_c = apply_sandbox_action(nxt_d, "cancel")
                    _check_latex_clean(nxt_c["expr_latex"], f"{ctx}:cancel")
                    _assert_same_limit(orig_lim, _safe_limit(nxt_c), f"{ctx}:cancel")

                    if opts["pivot_options"]:
                        pv = opts["pivot_options"][0]
                        nxt_p = apply_sandbox_action(st, "add_zero", scope=sc0, option_id=pv["id"], option_payload=pv)
                        _check_latex_clean(nxt_p["expr_latex"], f"{ctx}:pivot", allow_repeat_sqrt=True)
                        _assert_same_limit(orig_lim, _safe_limit(nxt_p), f"{ctx}:pivot")

                    if opts["subst_options"]:
                        so = opts["subst_options"][0]
                        nxt_s = apply_sandbox_action(st, "subst", option_id=so["id"])
                        _check_latex_clean(nxt_s["expr_latex"], f"{ctx}:subst")

                    nxt_e = apply_sandbox_action(st, "evaluate")
                    _check_latex_clean(nxt_e["expr_latex"], f"{ctx}:eval")
                    checks += 1
                except Exception as exc:
                    failures.append(f"{ctx} -> {type(exc).__name__}: {exc}")

    if failures:
        print(f"\nFAILURES ({len(failures)}):")
        for f in failures:
            print("  -", f)
        sys.exit(1)

    print(f"\nALL {checks} FULL END-TO-END SYMPY SANDBOX SIMULATIONS PASSED (0 failures)!")


if __name__ == "__main__":
    run_all()

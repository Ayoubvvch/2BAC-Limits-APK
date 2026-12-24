"""Unit tests for Milestone 1 AST bridge (ast_cas.py) & 3-Tier Cascading Oracle."""

from __future__ import annotations

import json
import sys
import sympy as sp

from engine.ast_cas import (
    X,
    ast_to_sympy,
    classify_indeterminate_form,
    sympy_to_ast,
    transform_ast_local,
    verify_step_oracle,
)


def _walk_types(node: dict) -> set[str]:
    types = {node.get("type", "")}
    for k in ("child", "inner", "num", "den", "base", "exp", "radicand", "index"):
        v = node.get(k)
        if isinstance(v, dict):
            types |= _walk_types(v)
    for k in ("factors", "args"):
        for it in node.get(k, []):
            types |= _walk_types(it)
    for st in node.get("terms", []):
        types |= _walk_types(st["expr"])
    return types


def run_all() -> None:
    # 1) Exact screenshot regression: (-4x^2 - 20x - 16) / (x^2 + x - 12)
    e_ss = (-4 * X**2 - 20 * X - 16) / (X**2 + X - 12)
    a_ss = sympy_to_ast(e_ss, id_prefix="n")
    s_json = json.dumps(a_ss)
    assert "Piecewise" not in s_json, f"Piecewise leaked: {s_json}"
    def _collect_nums(node: dict) -> list[str]:
        out = [node["value"]] if node["type"] == "Num" else []
        for k in ("child", "inner", "num", "den", "base", "exp", "radicand", "index"):
            if isinstance(node.get(k), dict):
                out.extend(_collect_nums(node[k]))
        for k in ("factors", "args"):
            for it in node.get(k, []):
                out.extend(_collect_nums(it))
        for st in node.get("terms", []):
            out.extend(_collect_nums(st["expr"]))
        return out
    nums = _collect_nums(a_ss)
    assert "14" not in nums and "120" not in nums and "4" in nums and "20" in nums, f"Wrong nums: {nums}"
    # Verify NO negative Num/Mul inside Add terms (all signs belong strictly to SignedTerm!)
    def _check_no_neg_in_add(node: dict) -> None:
        if node["type"] == "Add":
            for st in node["terms"]:
                assert st["expr"]["type"] != "Neg", f"Neg node inside SignedTerm: {st}"
                _check_no_neg_in_add(st["expr"])
        else:
            for k in ("child", "inner", "num", "den", "base", "exp", "radicand", "index"):
                if isinstance(node.get(k), dict):
                    _check_no_neg_in_add(node[k])
            for k in ("factors", "args"):
                for it in node.get(k, []):
                    _check_no_neg_in_add(it)
    _check_no_neg_in_add(a_ss)
    print("[PASS] 1) Screenshot (-4x^2 - 20x - 16)/(x^2 + x - 12) strictly normalized with SignedTerm")

    # 2) sin(3x)/(3x) -> explicit Frac with sin(3x) on top and 3x on bottom (NO 1/3 * sin / x!)
    a_sin = sympy_to_ast(sp.sin(3 * X) / (3 * X))
    assert a_sin["type"] == "Frac" and a_sin["num"]["type"] == "Func" and a_sin["den"]["type"] == "Mul", a_sin
    print("[PASS] 2) sin(3x)/(3x) normalized cleanly as Frac(sin(3x), 3x)")

    # 3) sp.real_root confined to Oracle/limit path; Piecewise unwraps cleanly back to Root!
    pw_expr = sp.real_root(X**3 - 4 * X**2 - 2, 3) - X + 1
    a_pw = sympy_to_ast(pw_expr)
    assert "Piecewise" not in json.dumps(a_pw) and "Root" in _walk_types(a_pw), a_pw
    ev_res = transform_ast_local(a_pw, a_pw, "evaluate", "x", "-oo", "MINUS")
    assert ev_res["eval_result"] == "-1/3", f"Expected -1/3 real limit, got {ev_res}"
    print("[PASS] 3) real_root confined & Piecewise unwrapped to Root; real limit at -oo = -1/3")

    # 4) Oracle: SIGN_TRAP (sqrt(x^2) -> +x at -oo)
    a_abs = sympy_to_ast(sp.sqrt(X**2) + 2 * X)
    a_bad_sign = sympy_to_ast(X + 2 * X)
    v_sign = verify_step_oracle(a_abs, a_bad_sign, "x", "-oo", "MINUS")
    assert v_sign["status"] in ("SIGN_TRAP", "WRONG_MOVE"), v_sign
    print(f"[PASS] 4) Oracle caught sqrt(x^2) trap at -oo -> {v_sign['status']}: {v_sign['counterexample']}")

    # 5) Oracle: ILLEGAL_PARTIAL_LIMIT ((sin(x) - x)/x^3 -> (x - x)/x^3 = 0!)
    a_orig_pl = sympy_to_ast((sp.sin(X) - X) / X**3)
    a_zero_pl = sympy_to_ast(sp.Integer(0))
    sub_a = sympy_to_ast(sp.sin(X) / X)
    sub_b = sympy_to_ast(sp.Integer(1))
    v_pl = verify_step_oracle(a_orig_pl, a_zero_pl, "x", "0", "BOTH", sub_a_ast=sub_a, sub_b_ast=sub_b)
    assert v_pl["status"] == "ILLEGAL_PARTIAL_LIMIT", v_pl
    print(f"[PASS] 5) Oracle caught ILLEGAL_PARTIAL_LIMIT -> {v_pl['note']}")

    # 6) Oracle: POINTWISE_EXACT & WRONG_MOVE counterexample
    a_f1 = sympy_to_ast((X**2 - 1) / (X - 1))
    a_f2 = sympy_to_ast(X + 1)
    assert verify_step_oracle(a_f1, a_f2, "x", "1", "BOTH", a_f1, a_f2)["status"] == "POINTWISE_EXACT"
    a_fw = sympy_to_ast(X + 9)
    vw = verify_step_oracle(a_f1, a_fw, "x", "1", "BOTH")
    assert vw["status"] == "WRONG_MOVE" and vw["counterexample"], vw
    print(f"[PASS] 6) Oracle POINTWISE_EXACT & WRONG_MOVE ({vw['counterexample']})")

    # 7) Local transforms: conj_2, tan_sin_cos, custom_factor
    a_rad = sympy_to_ast(sp.sqrt(2 * X + 6) - 4)
    r_c2 = transform_ast_local(a_rad, a_rad, "conj_2", "x", "5", "BOTH")
    assert "Piecewise" not in json.dumps(r_c2["new_sub_ast"])
    c2_sp = ast_to_sympy(r_c2["new_sub_ast"])
    assert sp.simplify(c2_sp - (2 * X - 10) / (sp.sqrt(2 * X + 6) + 4)) == 0
    a_tan = sympy_to_ast(sp.tan(X))
    r_tan = transform_ast_local(a_tan, a_tan, "tan_sin_cos", "x", "0", "BOTH")
    assert r_tan["new_sub_ast"]["type"] == "Frac"
    print("[PASS] 7) Localized conj_2 & tan_sin_cos return clean normalized AST")

    # 8) Boss Shield classifier: 0/0, oo/oo, oo-oo, 0*oo, READY
    s_00 = classify_indeterminate_form(sympy_to_ast((X**2 - 1) / (X - 1)), "x", "1", "BOTH")
    assert s_00["code"] == "0/0" and s_00["is_indeterminate"], s_00
    s_ii = classify_indeterminate_form(sympy_to_ast((X**2 + 1) / (2 * X**2 - 3)), "x", "+oo", "PLUS")
    assert s_ii["code"] == "oo/oo" and s_ii["is_indeterminate"], s_ii
    s_im = classify_indeterminate_form(sympy_to_ast(sp.sqrt(X**2 + X) - X), "x", "+oo", "PLUS")
    assert s_im["code"] == "oo-oo" and s_im["is_indeterminate"], s_im
    s_0i = classify_indeterminate_form(sympy_to_ast(X * sp.exp(X)), "x", "-oo", "MINUS")
    assert s_0i["code"] == "0*oo" and s_0i["is_indeterminate"], s_0i
    s_ok = classify_indeterminate_form(sympy_to_ast(X + 1), "x", "1", "BOTH")
    assert s_ok["code"] == "READY" and s_ok["is_ready"] and not s_ok["is_indeterminate"], s_ok
    print("[PASS] 8) Boss Shield classifier (0/0, oo/oo, oo-oo, 0*oo, READY)")

    print("\nALL 8 AST CAS, ORACLE & BOSS SHIELD TESTS PASSED (0 failures)!")


if __name__ == "__main__":
    run_all()

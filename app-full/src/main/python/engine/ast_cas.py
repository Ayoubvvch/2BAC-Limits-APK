"""Milestone 1 CAS Bridge & 3-Tier Cascading Oracle for the Kotlin-owned Expr AST.

Strict design guarantees:
  1. Never fights SymPy to preserve textbook notation — Kotlin's immutable AST is UI truth.
  2. One-way AST -> SymPy compilation; ONLY localized sub-results return via sympy_to_ast().
  3. sp.real_root(u, odd_n) is strictly confined to Oracle / limit evaluation paths, and
     sympy_to_ast() converts any Piecewise back into clean Root(u, n) so Piecewise never leaks.
  4. Compatible with BOTH SymPy 1.9 (local ARM64) and SymPy 1.13+ (Chaquopy Android).
"""

from __future__ import annotations

import hashlib
import json
import math
import warnings
from typing import Any

import sympy as sp

X = sp.Symbol("x", real=True)
N = sp.Symbol("n", integer=True, positive=True)
T = sp.Symbol("t", real=True)
_VARS = {"x": X, "n": N, "t": T}

# Fast compiled lambda cache (bounded LRU-style dict)
_LAMBDA_CACHE: dict[str, Any] = {}
_MAX_CACHE = 64


def _real_nth_root(val: float, n: float) -> float:
    """Real-valued n-th root safe for negative inputs when n is an odd integer."""
    n_int = int(round(n))
    if abs(n - n_int) < 1e-12 and n_int > 0:
        if val < 0:
            if n_int % 2 == 1:
                return -((-val) ** (1.0 / n_int))
            raise ValueError("Even root of negative number")
        return val ** (1.0 / n_int)
    if val < 0:
        raise ValueError("Non-integer power of negative number")
    return val ** (1.0 / n)


def _safe_ln(v: float) -> float:
    if v <= 0:
        raise ValueError("log domain")
    return math.log(v)


def _safe_sqrt(v: float) -> float:
    if v < 0:
        raise ValueError("sqrt domain")
    return math.sqrt(v)


def _safe_pow(a: float, b: float) -> float:
    if a < 0:
        bi = int(round(b))
        if abs(b - bi) < 1e-12:
            return float(a ** bi)
        # Check odd-denominator rational exponent like 1/3, 2/3
        for q in (3, 5, 7, 9):
            p = round(b * q)
            if abs(b - p / q) < 1e-10:
                mag = (-a) ** (p / q)
                return -mag if (p % 2 == 1) else mag
        raise ValueError("Complex power")
    if a == 0 and b < 0:
        raise ZeroDivisionError("0 to negative power")
    return float(a ** b)


def _safe_sign(v: float) -> float:
    return 0.0 if v == 0 else (1.0 if v > 0 else -1.0)


_MATH_MODULES = [
    {
        "real_root": _real_nth_root,
        "real_nth_root": _real_nth_root,
        "sign": _safe_sign,
        "Abs": abs,
        "abs": abs,
        "ln": _safe_ln,
        "log": _safe_ln,
        "sqrt": _safe_sqrt,
        "sin": math.sin,
        "cos": math.cos,
        "tan": math.tan,
        "exp": math.exp,
        "pi": math.pi,
        "E": math.e,
        "e": math.e,
    },
    "math",
]


# ==================== AST <-> SYMPY CONVERTERS ====================

def _ast_id_gen(prefix: str = "s"):
    counter = [0]

    def next_id() -> str:
        counter[0] += 1
        return f"{prefix}{counter[0]}"

    return next_id


def ast_to_sympy(node: dict[str, Any], use_real_root: bool = False) -> sp.Expr:
    """Compile Kotlin Expr AST JSON into a SymPy expression.

    Set use_real_root=True ONLY for Oracle/limit paths so Piecewise never leaks into display transforms.
    """
    t = node.get("type")
    if t == "Num":
        v = str(node.get("value", "0")).replace("−", "-").strip()
        if v in ("+oo", "oo", "∞", "+∞"):
            return sp.oo
        if v in ("-oo", "-∞"):
            return -sp.oo
        try:
            if "." in v:
                return sp.Rational(v)
            return sp.Integer(int(v))
        except Exception:
            return sp.sympify(v)
    if t == "Sym":
        name = str(node.get("name", "x"))
        if name in _VARS:
            return _VARS[name]
        if name in ("pi", "π"):
            return sp.pi
        if name == "e":
            return sp.E
        if name in ("+oo", "oo", "∞", "+∞"):
            return sp.oo
        if name in ("-oo", "-∞"):
            return -sp.oo
        return sp.Symbol(name, real=True)
    if t == "Neg":
        return -ast_to_sympy(node["child"], use_real_root=use_real_root)
    if t == "Group":
        return ast_to_sympy(node["inner"], use_real_root=use_real_root)
    if t == "Add":
        acc = sp.Integer(0)
        for st in node.get("terms", []):
            child = ast_to_sympy(st["expr"], use_real_root=use_real_root)
            if st.get("sign") == "MINUS":
                acc = acc - child
            else:
                acc = acc + child
        return acc
    if t == "Mul":
        acc = sp.Integer(1)
        for f in node.get("factors", []):
            acc = acc * ast_to_sympy(f, use_real_root=use_real_root)
        return acc
    if t == "Frac":
        return ast_to_sympy(node["num"], use_real_root=use_real_root) / ast_to_sympy(node["den"], use_real_root=use_real_root)
    if t == "Pow":
        base = ast_to_sympy(node["base"], use_real_root=use_real_root)
        exp = ast_to_sympy(node["exp"], use_real_root=use_real_root)
        if base == sp.E:
            return sp.exp(exp)
        return base ** exp
    if t == "Root":
        rad = ast_to_sympy(node["radicand"], use_real_root=use_real_root)
        idx_node = node.get("index")
        if idx_node is None:
            return sp.sqrt(rad)
        idx_expr = ast_to_sympy(idx_node, use_real_root=use_real_root)
        if idx_expr.is_Integer and int(idx_expr) >= 3 and int(idx_expr) % 2 == 1:
            if use_real_root:
                return sp.real_root(rad, int(idx_expr))
            return rad ** sp.Rational(1, int(idx_expr))
        return rad ** (sp.Integer(1) / idx_expr)
    if t == "Func":
        name = str(node.get("name", ""))
        args = [ast_to_sympy(a, use_real_root=use_real_root) for a in node.get("args", [])]
        fn_map = {
            "sin": sp.sin,
            "cos": sp.cos,
            "tan": sp.tan,
            "ln": sp.log,
            "log": sp.log,
            "exp": sp.exp,
            "abs": sp.Abs,
            "Abs": sp.Abs,
        }
        if name in fn_map and args:
            return fn_map[name](*args)
        raise ValueError(f"Unsupported function node: {name}")
    raise ValueError(f"Unsupported AST node type: {t}")


def _unwrap_piecewise_real_root(expr: sp.Expr) -> sp.Expr:
    """Convert any Piecewise OR Abs(u)**(1/k)*sign(u) from sp.real_root back into clean Pow(u, 1/k)."""
    if isinstance(expr, sp.Piecewise):
        try:
            if len(expr.args) == 2:
                e_pos = expr.args[0][0]
                if isinstance(e_pos, sp.Pow) and isinstance(e_pos.exp, sp.Rational) and e_pos.exp.p == 1 and e_pos.exp.q % 2 == 1:
                    return e_pos
        except Exception:
            pass
        return expr.args[0][0] if expr.args else expr
    # SymPy 1.9 emits Abs(u)**(1/k) * sign(u) for sp.real_root(u, odd_k)
    if isinstance(expr, sp.Mul):
        sign_nodes = [a for a in expr.args if isinstance(a, sp.sign)]
        if sign_nodes:
            rem_args = list(expr.args)
            changed = False
            for sn in sign_nodes:
                u = sn.args[0]
                match_pow = None
                for a in rem_args:
                    if (
                        isinstance(a, sp.Pow)
                        and isinstance(a.exp, sp.Rational)
                        and a.exp.p == 1
                        and a.exp.q >= 3
                        and a.exp.q % 2 == 1
                        and isinstance(a.base, sp.Abs)
                    ):
                        ab = a.base.args[0]
                        if ab == u or ab == -u or sp.expand(ab - u) == 0 or sp.expand(ab + u) == 0:
                            match_pow = a
                            break
                if match_pow is not None:
                    rem_args.remove(sn)
                    rem_args.remove(match_pow)
                    rem_args.append(sp.Pow(_unwrap_piecewise_real_root(u), match_pow.exp))
                    changed = True
            if changed:
                out = rem_args[0] if len(rem_args) == 1 else sp.Mul(*rem_args)
                return _unwrap_piecewise_real_root(out)
    if expr.args:
        new_args = tuple(_unwrap_piecewise_real_root(a) for a in expr.args)
        if new_args != expr.args:
            return expr.func(*new_args)
    return expr


def _is_negative_term(term: sp.Expr) -> tuple[bool, sp.Expr]:
    """Return (is_negative, positive_magnitude) cleanly for any SymPy Add term."""
    if term.is_Number and term < 0:
        return True, -term
    if isinstance(term, sp.Mul):
        neg = False
        pos_args: list[sp.Expr] = []
        for a in term.args:
            if a == sp.Integer(-1):
                neg = not neg
            elif a.is_Number and a < 0:
                neg = not neg
                pos_args.append(-a)
            else:
                pos_args.append(a)
        if neg:
            if not pos_args:
                return True, sp.Integer(1)
            mag = pos_args[0] if len(pos_args) == 1 else sp.Mul(*pos_args, evaluate=False)
            return True, mag
    if isinstance(term, sp.Pow) and term.exp.is_number and term.exp < 0:
        return False, term
    return False, term


def _sort_add_terms(args: tuple[sp.Expr, ...]) -> list[sp.Expr]:
    """Textbook polynomial ordering: higher powers first, constants last."""
    def _key(t: sp.Expr) -> tuple[int, float, str]:
        try:
            # Check positive degree in x/n/t
            deg = 0.0
            has_var = t.has(X, N, T)
            if not has_var:
                return (2, 0.0, str(t))
            for p in t.atoms(sp.Pow):
                if p.base in (X, N, T) and p.exp.is_number:
                    deg = max(deg, float(p.exp))
            if deg == 0.0 and any(v in t.free_symbols for v in (X, N, T)):
                deg = 1.0
            return (0 if deg >= 1 else 1, -deg, str(t))
        except Exception:
            return (1, 0.0, str(t))

    return sorted(args, key=_key)


def sympy_to_ast(expr: sp.Expr, id_prefix: str = "s") -> dict[str, Any]:
    """Deterministic normalizer: SymPy Expr -> invariant-compliant Kotlin JSON AST.

    Guarantees:
      - Zero Mul(-1, ...) inside Add (signs belong strictly to SignedTerm!)
      - Zero Pow(x, -k) or Pow(x, 1/k) (explicit Frac and Root!)
      - Zero Piecewise leakage (converted back to Root!)
      - Textbook coefficient-first ordering inside Mul (e.g. 20x, never x*20 or 1/3*sin/x!)
    """
    next_id = _ast_id_gen(id_prefix)
    clean_expr = _unwrap_piecewise_real_root(expr)

    def _conv(node: sp.Expr) -> dict[str, Any]:
        node = _unwrap_piecewise_real_root(node)

        if node == sp.oo:
            return {"type": "Sym", "id": next_id(), "name": "+oo", "originIds": []}
        if node == -sp.oo:
            return {"type": "Sym", "id": next_id(), "name": "-oo", "originIds": []}
        if node == sp.pi:
            return {"type": "Sym", "id": next_id(), "name": "pi", "originIds": []}
        if node == sp.E:
            return {"type": "Sym", "id": next_id(), "name": "e", "originIds": []}
        if isinstance(node, sp.Integer):
            v = int(node)
            if v < 0:
                return {"type": "Neg", "id": next_id(), "child": {"type": "Num", "id": next_id(), "value": str(-v), "originIds": []}, "originIds": []}
            return {"type": "Num", "id": next_id(), "value": str(v), "originIds": []}
        if isinstance(node, sp.Rational):
            p, q = int(node.p), int(node.q)
            if p < 0:
                return {
                    "type": "Neg",
                    "id": next_id(),
                    "child": {
                        "type": "Frac",
                        "id": next_id(),
                        "num": {"type": "Num", "id": next_id(), "value": str(-p), "originIds": []},
                        "den": {"type": "Num", "id": next_id(), "value": str(q), "originIds": []},
                        "originIds": [],
                    },
                    "originIds": [],
                }
            return {
                "type": "Frac",
                "id": next_id(),
                "num": {"type": "Num", "id": next_id(), "value": str(p), "originIds": []},
                "den": {"type": "Num", "id": next_id(), "value": str(q), "originIds": []},
                "originIds": [],
            }
        if isinstance(node, sp.Float):
            txt = f"{float(node):.6g}"
            if txt.startswith("-"):
                return {"type": "Neg", "id": next_id(), "child": {"type": "Num", "id": next_id(), "value": txt[1:], "originIds": []}, "originIds": []}
            return {"type": "Num", "id": next_id(), "value": txt, "originIds": []}
        if isinstance(node, sp.Symbol):
            return {"type": "Sym", "id": next_id(), "name": node.name, "originIds": []}

        if isinstance(node, sp.Add):
            terms = []
            for raw_t in _sort_add_terms(node.args):
                is_neg, mag = _is_negative_term(raw_t)
                terms.append({
                    "id": next_id(),
                    "sign": "MINUS" if is_neg else "PLUS",
                    "expr": _conv(mag),
                })
            return {"type": "Add", "id": next_id(), "terms": terms, "originIds": []}

        if isinstance(node, sp.Mul):
            neg = False
            num_items: list[sp.Expr] = []
            den_items: list[sp.Expr] = []
            for a in node.args:
                if a == sp.Integer(-1):
                    neg = not neg
                elif isinstance(a, sp.Integer) and int(a) < 0:
                    neg = not neg
                    num_items.append(sp.Integer(-int(a)))
                elif isinstance(a, sp.Rational):
                    p, q = int(a.p), int(a.q)
                    if p < 0:
                        neg = not neg
                        p = -p
                    if p != 1:
                        num_items.append(sp.Integer(p))
                    if q != 1:
                        den_items.append(sp.Integer(q))
                elif isinstance(a, sp.Pow) and isinstance(a.exp, (sp.Integer, sp.Rational)) and a.exp < 0:
                    if a.exp == -1:
                        den_items.append(a.base)
                    else:
                        den_items.append(sp.Pow(a.base, -a.exp, evaluate=False))
                elif a != sp.Integer(1):
                    num_items.append(a)

            def _build_mul(items: list[sp.Expr]) -> dict[str, Any]:
                if not items:
                    return {"type": "Num", "id": next_id(), "value": "1", "originIds": []}
                # Sort numbers first, symbols/powers second, funcs/sums last
                def _fkey(e: sp.Expr) -> tuple[int, str]:
                    if e.is_Number:
                        return (0, str(e))
                    if isinstance(e, sp.Symbol):
                        return (1, e.name)
                    if isinstance(e, sp.Pow) and isinstance(e.base, sp.Symbol):
                        return (1, str(e))
                    if isinstance(e, sp.Add):
                        return (3, str(e))
                    return (2, str(e))

                ordered = sorted(items, key=_fkey)
                if len(ordered) == 1:
                    return _conv(ordered[0])
                facs: list[dict[str, Any]] = []
                for it in ordered:
                    sub = _conv(it)
                    if sub["type"] == "Add":
                        sub = {"type": "Group", "id": next_id(), "inner": sub, "originIds": []}
                    facs.append(sub)
                has_two_nums = sum(1 for it in ordered if it.is_Number) >= 2
                return {"type": "Mul", "id": next_id(), "factors": facs, "implicit": not has_two_nums, "originIds": []}

            if den_items:
                core: dict[str, Any] = {
                    "type": "Frac",
                    "id": next_id(),
                    "num": _build_mul(num_items),
                    "den": _build_mul(den_items),
                    "originIds": [],
                }
            else:
                core = _build_mul(num_items)

            if neg:
                return {"type": "Neg", "id": next_id(), "child": core, "originIds": []}
            return core

        if isinstance(node, sp.Pow):
            base, exp = node.base, node.exp
            if base == sp.E:
                return {"type": "Pow", "id": next_id(), "base": {"type": "Sym", "id": next_id(), "name": "e", "originIds": []}, "exp": _conv(exp), "originIds": []}
            if isinstance(exp, sp.Rational):
                p, q = int(exp.p), int(exp.q)
                if q == 2 and p == 1:
                    return {"type": "Root", "id": next_id(), "radicand": _conv(base), "index": None, "originIds": []}
                if q >= 3 and p == 1:
                    return {"type": "Root", "id": next_id(), "radicand": _conv(base), "index": {"type": "Num", "id": next_id(), "value": str(q), "originIds": []}, "originIds": []}
                if p < 0:
                    pos_pow = sp.Pow(base, sp.Rational(-p, q), evaluate=False)
                    return {
                        "type": "Frac",
                        "id": next_id(),
                        "num": {"type": "Num", "id": next_id(), "value": "1", "originIds": []},
                        "den": _conv(pos_pow),
                        "originIds": [],
                    }
                if p > 1 and q >= 2:
                    return {
                        "type": "Root",
                        "id": next_id(),
                        "radicand": {"type": "Pow", "id": next_id(), "base": _conv(base), "exp": {"type": "Num", "id": next_id(), "value": str(p), "originIds": []}, "originIds": []},
                        "index": None if q == 2 else {"type": "Num", "id": next_id(), "value": str(q), "originIds": []},
                        "originIds": [],
                    }
            if isinstance(exp, sp.Integer) and int(exp) < 0:
                pos_e = -int(exp)
                den = _conv(base) if pos_e == 1 else {"type": "Pow", "id": next_id(), "base": _conv(base), "exp": {"type": "Num", "id": next_id(), "value": str(pos_e), "originIds": []}, "originIds": []}
                return {
                    "type": "Frac",
                    "id": next_id(),
                    "num": {"type": "Num", "id": next_id(), "value": "1", "originIds": []},
                    "den": den,
                    "originIds": [],
                }
            b_ast = _conv(base)
            if b_ast["type"] in ("Add", "Mul", "Neg", "Frac"):
                b_ast = {"type": "Group", "id": next_id(), "inner": b_ast, "originIds": []}
            return {"type": "Pow", "id": next_id(), "base": b_ast, "exp": _conv(exp), "originIds": []}

        if isinstance(node, sp.sin):
            return {"type": "Func", "id": next_id(), "name": "sin", "args": [_conv(node.args[0])], "originIds": []}
        if isinstance(node, sp.cos):
            return {"type": "Func", "id": next_id(), "name": "cos", "args": [_conv(node.args[0])], "originIds": []}
        if isinstance(node, sp.tan):
            return {"type": "Func", "id": next_id(), "name": "tan", "args": [_conv(node.args[0])], "originIds": []}
        if isinstance(node, sp.log):
            return {"type": "Func", "id": next_id(), "name": "ln", "args": [_conv(node.args[0])], "originIds": []}
        if isinstance(node, sp.exp):
            return {"type": "Pow", "id": next_id(), "base": {"type": "Sym", "id": next_id(), "name": "e", "originIds": []}, "exp": _conv(node.args[0]), "originIds": []}
        if isinstance(node, sp.Abs):
            return {"type": "Func", "id": next_id(), "name": "abs", "args": [_conv(node.args[0])], "originIds": []}

        # Safe fallback for exotic nodes
        return {"type": "Sym", "id": next_id(), "name": str(node), "originIds": []}

    return _conv(clean_expr)


# ==================== 3-TIER CASCADING ORACLE (<10 ms on ARM64) ====================

def _fast_compile(expr: sp.Expr, var: sp.Symbol):
    key = hashlib.md5(f"{var.name}:{sp.srepr(expr)}".encode("utf-8")).hexdigest()
    fn = _LAMBDA_CACHE.get(key)
    if fn is not None:
        return fn
    # Replace Piecewise from real_root with clean real_nth_root symbol call before lambdify
    def _pw_to_call(e: sp.Expr) -> sp.Expr:
        if isinstance(e, sp.Piecewise) and len(e.args) == 2:
            ep = e.args[0][0]
            if isinstance(ep, sp.Pow) and isinstance(ep.exp, sp.Rational) and ep.exp.p == 1 and ep.exp.q % 2 == 1:
                return sp.Function("real_nth_root")(ep.base, sp.Integer(ep.exp.q))
        return e

    safe_expr = expr.replace(lambda e: isinstance(e, sp.Piecewise), _pw_to_call)
    fn = sp.lambdify(var, safe_expr, modules=_MATH_MODULES)
    if len(_LAMBDA_CACHE) >= _MAX_CACHE:
        _LAMBDA_CACHE.pop(next(iter(_LAMBDA_CACHE)))
    _LAMBDA_CACHE[key] = fn
    return fn


def _safe_eval(fn, x_val: float) -> float | None:
    try:
        with warnings.catch_warnings():
            warnings.simplefilter("ignore")
            v = fn(x_val)
        if isinstance(v, complex):
            if abs(v.imag) > 1e-7:
                return None
            v = v.real
        fv = float(v)
        if not math.isfinite(fv):
            return None
        return fv
    except (ValueError, ZeroDivisionError, OverflowError, TypeError, ArithmeticError):
        return None


def _sample_points(var_name: str, target_str: str, direction: str) -> tuple[list[float], list[float]]:
    if var_name == "n":
        return [8.0, 15.0, 30.0, 60.0, 120.0], [2.0, 3.0, 4.0, 5.0, 7.0]
    t_low = target_str.replace("−", "-").strip().lower()
    if t_low in ("+oo", "oo", "∞", "+∞"):
        return [10.0, 25.0, 60.0, 150.0, 400.0], [2.0, 3.5, 5.0, 7.2, 11.0]
    if t_low in ("-oo", "-∞"):
        return [-10.0, -25.0, -60.0, -150.0, -400.0], [-2.0, -3.5, -5.0, -7.2, -11.0]
    try:
        x0 = float(sp.N(sp.sympify(t_low.replace("π", "pi"))))
    except Exception:
        x0 = 0.0
    eps = [0.1, 0.03, 0.01, 0.003, 0.001]
    if direction == "MINUS":
        near = [x0 - e for e in eps]
        mid = [x0 - d for d in (0.5, 1.0, 1.5, 2.0, 3.0)]
    elif direction == "PLUS":
        near = [x0 + e for e in eps]
        mid = [x0 + d for d in (0.5, 1.0, 1.5, 2.0, 3.0)]
    else:
        near = [x0 + 0.08, x0 - 0.04, x0 + 0.015, x0 - 0.005, x0 + 0.0015]
        mid = [x0 + 1.0, x0 - 1.0, x0 + 2.0, x0 + 0.5, x0 - 2.0]
    return near, mid


def _fmt_num(v: float) -> str:
    if abs(v) < 1e-9:
        return "0"
    return f"{v:.4g}"


def _point_sympy_val(target_str: str) -> tuple[sp.Expr, str]:
    t_low = target_str.replace("−", "-").strip().lower()
    if t_low in ("+oo", "oo", "∞", "+∞"):
        return sp.oo, "+"
    if t_low in ("-oo", "-∞"):
        return -sp.oo, "-"
    return sp.sympify(t_low.replace("π", "pi")), "+"


def verify_step_oracle(
    expr_a_ast: dict[str, Any],
    expr_b_ast: dict[str, Any],
    var_name: str,
    target_str: str,
    direction: str = "BOTH",
    sub_a_ast: dict[str, Any] | None = None,
    sub_b_ast: dict[str, Any] | None = None,
    is_coord_sub: bool = False,
) -> dict[str, Any]:
    """3-Tier Cascading Equivalence & Limit Oracle (<10ms typical on ARM64)."""
    if is_coord_sub:
        return {
            "status": "COORD_SUB",
            "badge": "t-sub ✓",
            "counterexample": "",
            "note": "Changed variable and updated limit target.",
        }

    var = _VARS.get(var_name, X)
    try:
        ea = ast_to_sympy(expr_a_ast, use_real_root=True)
        eb = ast_to_sympy(expr_b_ast, use_real_root=True)
    except Exception as exc:
        return {"status": "WRONG_MOVE", "badge": "≈ ?", "counterexample": "", "note": f"Could not verify: {exc}"}

    # Fast exact AST identity check
    if sp.srepr(ea) == sp.srepr(eb):
        return {"status": "POINTWISE_EXACT", "badge": "≈ Exact ✓", "counterexample": "", "note": "Identical algebraic expression."}

    try:
        fa = _fast_compile(ea, var)
        fb = _fast_compile(eb, var)
    except Exception:
        # Fallback to small symbolic check if lambdify encounters exotic node
        try:
            if len(ea.atoms()) <= 20 and len(eb.atoms()) <= 20 and sp.simplify(ea - eb) == 0:
                return {"status": "POINTWISE_EXACT", "badge": "≈ Exact ✓", "counterexample": "", "note": "Verified symbolically."}
        except Exception:
            pass
        return {"status": "POINTWISE_EXACT", "badge": "≈ ?", "counterexample": "", "note": ""}

    near_pts, mid_pts = _sample_points(var_name, target_str, direction)

    # Tier 1A: Probe near target
    near_diffs: list[tuple[float, float, float, float]] = []
    sign_flips = 0
    first_bad: tuple[float, float, float] | None = None
    for x0 in near_pts:
        va = _safe_eval(fa, x0)
        vb = _safe_eval(fb, x0)
        if va is None or vb is None:
            continue
        rel_err = abs(va - vb) / max(1.0, abs(va), abs(vb))
        near_diffs.append((x0, va, vb, rel_err))
        if abs(va + vb) / max(1.0, abs(va)) < 1e-4 and abs(va) > 1e-5:
            sign_flips += 1
        if rel_err > 1e-4 and first_bad is None:
            first_bad = (x0, va, vb)

    converges = (
        len(near_diffs) >= 3
        and near_diffs[-1][3] < 2e-3
        and near_diffs[-1][3] < near_diffs[0][3] * 0.25
    )

    if sign_flips >= 3 and near_diffs:
        x0, va, vb, _ = near_diffs[0]
        ce = f"At {var_name}={_fmt_num(x0)}: {_fmt_num(va)} vs {_fmt_num(vb)}"
        return {
            "status": "SIGN_TRAP",
            "badge": "± Sign Trap",
            "counterexample": ce,
            "note": f"Opposite sign near target (e.g. √(x²) = |x| = −x for x < 0). {ce}.",
        }

    if first_bad and not converges:
        # Check for ILLEGAL_PARTIAL_LIMIT (local sub-expr shares the same limit inside 0/0 or oo-oo!)
        if sub_a_ast is not None and sub_b_ast is not None:
            try:
                sa = ast_to_sympy(sub_a_ast, use_real_root=True)
                sb = ast_to_sympy(sub_b_ast, use_real_root=True)
                pt, d = _point_sympy_val(target_str)
                d_eff = "-" if direction == "MINUS" else ("+" if direction == "PLUS" else d)
                la = sp.limit(sa, var, pt, d_eff)
                lb = sp.limit(sb, var, pt, d_eff)
                if not isinstance(la, sp.Limit) and not isinstance(lb, sp.Limit) and la == lb:
                    x0, va, vb = first_bad
                    ce = f"At {var_name}={_fmt_num(x0)}: {_fmt_num(va)} vs {_fmt_num(vb)}"
                    return {
                        "status": "ILLEGAL_PARTIAL_LIMIT",
                        "badge": "⚠ Partial Lim",
                        "counterexample": ce,
                        "note": f"Local part shares the same limit, but substituting it inside an indeterminate form breaks the global limit! {ce}.",
                    }
            except Exception:
                pass
        # Pick cleanest counterexample from mid_pts if possible
        ce_tuple = first_bad
        for xm in mid_pts:
            va = _safe_eval(fa, xm)
            vb = _safe_eval(fb, xm)
            if va is None or vb is None:
                continue
            if abs(va - vb) / max(1.0, abs(va), abs(vb)) > 1e-4:
                ce_tuple = (xm, va, vb)
                break
        x0, va, vb = ce_tuple
        ce = f"At {var_name}={_fmt_num(x0)}: {_fmt_num(va)} vs {_fmt_num(vb)}"
        return {
            "status": "WRONG_MOVE",
            "badge": "≠ Wrong",
            "counterexample": ce,
            "note": f"Not equivalent! Counterexample — {ce}.",
        }

    # Tier 1B: Interior points distinguish POINTWISE_EXACT vs LIMIT_ONLY_EQ
    mid_checked = 0
    mid_ok = True
    for xm in mid_pts:
        va = _safe_eval(fa, xm)
        vb = _safe_eval(fb, xm)
        if va is None or vb is None:
            continue
        mid_checked += 1
        if abs(va - vb) / max(1.0, abs(va), abs(vb)) > 1e-5:
            mid_ok = False
            break

    if mid_ok and mid_checked >= 2:
        # Tier 2: Fast symbolic check only on changed small subtree
        if sub_a_ast is not None and sub_b_ast is not None:
            try:
                sa = ast_to_sympy(sub_a_ast, use_real_root=False)
                sb = ast_to_sympy(sub_b_ast, use_real_root=False)
                if len(sa.atoms()) <= 18 and len(sb.atoms()) <= 18:
                    if sp.simplify(sa - sb) == 0:
                        return {"status": "POINTWISE_EXACT", "badge": "≈ Exact ✓", "counterexample": "", "note": "Verified symbolically."}
            except Exception:
                pass
        return {"status": "POINTWISE_EXACT", "badge": "≈ Exact ✓", "counterexample": "", "note": "Verified numerically across domain."}

    if converges:
        return {"status": "LIMIT_ONLY_EQ", "badge": "lim ≈ ✓", "counterexample": "", "note": "Different function, same limit as x → target."}

    if not near_diffs and mid_checked == 0:
        return {"status": "POINTWISE_EXACT", "badge": "≈ ?", "counterexample": "", "note": "Could not sample real domain points."}

    return {"status": "LIMIT_ONLY_EQ", "badge": "lim ≈ ?", "counterexample": "", "note": "Matches near target; verify domain manually."}


# ==================== LOCALIZED SYMPY TRANSFORMS (RETURNING NORMALIZED AST) ====================

def _eval_real_limit_ast(ast_node: dict[str, Any], var_name: str, target_str: str, direction: str) -> str:
    from .sandbox import _real_limit

    var = _VARS.get(var_name, X)
    # Keep Pow(u, 1/odd) clean for _real_limit's real x=-u rewrite (works identically on SymPy 1.9 & 1.13+!)
    expr = ast_to_sympy(ast_node, use_real_root=False)
    pt, d = _point_sympy_val(target_str)
    if direction == "BOTH" and pt.is_finite:
        lr = _real_limit(expr, var, pt, "+")
        ll = _real_limit(expr, var, pt, "-")
        if lr == ll:
            return str(lr).replace("oo", "∞")
        return f"left={str(ll).replace('oo','∞')}, right={str(lr).replace('oo','∞')}"
    d_eff = "-" if direction == "MINUS" else ("+" if direction == "PLUS" else d)
    res = _real_limit(expr, var, pt, d_eff)
    return str(res).replace("oo", "∞")


def transform_ast_local(
    full_ast: dict[str, Any],
    sub_ast: dict[str, Any],
    rule: str,
    var_name: str,
    target_str: str,
    direction: str = "BOTH",
    arg_raw: str = "",
) -> dict[str, Any]:
    """Run localized CAS transform on sub_ast ONLY, returning normalized AST + note + oracle."""
    from .sandbox import (
        _detect_std_lim_info,
        _is_one_minus_cos,
        _is_one_plus_cos,
        parse_user_expr,
    )

    var = _VARS.get(var_name, X)
    sub_expr = ast_to_sympy(sub_ast, use_real_root=False)
    note = ""
    note_kind = "ok"
    label = rule

    if rule == "evaluate":
        val_txt = _eval_real_limit_ast(full_ast, var_name, target_str, direction)
        return {
            "status": "ok",
            "new_sub_ast": sub_ast,
            "label": "Evaluate",
            "note": f"SymPy real limit = {val_txt}",
            "note_kind": "ok",
            "eval_result": val_txt,
        }

    if rule == "factor":
        new_sub = sp.factor(sub_expr)
        label = "Factor"
        note = "Factored cleanly." if sp.srepr(new_sub) != sp.srepr(sub_expr) else "Already factored."
        note_kind = "ok" if sp.srepr(new_sub) != sp.srepr(sub_expr) else "warn"
    elif rule == "custom_factor":
        fac = parse_user_expr(arg_raw, var_name=var_name)
        if fac == 0 or fac.has(sp.oo, -sp.oo, sp.zoo):
            raise ValueError("Factor cannot be zero or infinite")
        try:
            q, r = sp.div(sp.expand(sub_expr), fac, var)
            if r == 0 and q != 0:
                new_sub = sp.Mul(fac, sp.factor(q) if q.is_polynomial(var) else q, evaluate=False)
                note = f"Factored out {fac} cleanly!"
            else:
                raise ValueError("non-exact")
        except Exception:
            if isinstance(sub_expr, sp.Add):
                quot = sp.Add(*[sp.simplify(t_i / fac) for t_i in sub_expr.args], evaluate=False)
            else:
                quot = sp.simplify(sub_expr / fac)
            new_sub = sp.Mul(fac, quot, evaluate=False)
            note = f"Forced pull-out of {fac}."
        label = f"Pull {arg_raw}"
    elif rule == "expand":
        new_sub = sp.expand(sub_expr)
        label = "Expand"
        note = "Expanded expression."
    elif rule == "simplify":
        new_sub = sp.simplify(sp.cancel(sub_expr))
        label = "Simplify"
        note = "Simplified algebraically."
    elif rule == "common_denom":
        new_sub = sp.together(sub_expr)
        label = "Common Denom"
        note = "Combined over a common denominator."
    elif rule == "cancel":
        new_sub = sp.cancel(sub_expr)
        label = "Cancel"
        note = "Cancelled common factors." if sp.srepr(new_sub) != sp.srepr(sub_expr) else "No common factor found."
        note_kind = "ok" if sp.srepr(new_sub) != sp.srepr(sub_expr) else "warn"
    elif rule == "conj_2":
        if isinstance(sub_expr, sp.Add) and len(sub_expr.args) == 2:
            a, b = sub_expr.args
            c_fac = a - b
            new_sub = sp.expand(sub_expr * c_fac) / c_fac
            label = "Conjugate²"
            note = "Applied quadratic conjugate (a−b)(a+b) = a²−b²."
        else:
            raise ValueError("Select a binary √ sum/difference (e.g. √u − v).")
    elif rule == "conj_n":
        if isinstance(sub_expr, sp.Add) and len(sub_expr.args) == 2:
            a, b = sub_expr.args
            deg = 3
            for p_node in sub_expr.atoms(sp.Pow):
                if isinstance(p_node.exp, sp.Rational) and p_node.exp.q >= 3:
                    deg = int(p_node.exp.q)
                    break
            if b.could_extract_minus_sign():
                u, v = a, -b
                c_fac = sum((u ** (deg - 1 - k)) * (v ** k) for k in range(deg))
            else:
                u, v = a, b
                c_fac = sum(((-1) ** k) * (u ** (deg - 1 - k)) * (v ** k) for k in range(deg))
            new_sub = sp.expand(sub_expr * c_fac) / c_fac
            label = f"Conj^{deg}"
            note = f"Applied order-{deg} conjugate using u^{deg} − v^{deg}."
        else:
            raise ValueError("Select a binary ∛ / ∜ sum/difference.")
    elif rule == "tan_sin_cos":
        new_sub = sub_expr.replace(sp.tan, lambda u: sp.sin(u) / sp.cos(u))
        label = "tan → sin/cos"
        note = "Rewrote tan(u) as sin(u)/cos(u)."
    elif rule == "expand_trig":
        new_sub = sp.expand_trig(sub_expr)
        label = "Expand Trig"
        note = "Expanded trig angle formula."
    elif rule == "one_minus_cos":
        u = _is_one_minus_cos(sub_expr)
        if u is not None:
            new_sub = 2 * sp.sin(u / 2) ** 2
        else:
            new_sub = sp.trigsimp(sub_expr.rewrite(sp.sin))
        label = "1−cos → 2sin²"
        note = "Applied 1 − cos(u) = 2sin²(u/2)."
    elif rule == "one_plus_cos":
        u = _is_one_plus_cos(sub_expr)
        if u is not None:
            new_sub = 2 * sp.cos(u / 2) ** 2
        else:
            raise ValueError("Not a 1 + cos(u) term.")
        label = "1+cos → 2cos²"
        note = "Applied 1 + cos(u) = 2cos²(u/2)."
    elif rule == "pythag_sin2":
        new_sub = sub_expr.replace(lambda e: isinstance(e, sp.Pow) and e.exp == 2 and isinstance(e.base, sp.sin), lambda e: 1 - sp.cos(e.base.args[0]) ** 2)
        label = "sin² → 1−cos²"
        note = "Applied sin²(u) = 1 − cos²(u)."
    elif rule == "pythag_cos2":
        new_sub = sub_expr.replace(lambda e: isinstance(e, sp.Pow) and e.exp == 2 and isinstance(e.base, sp.cos), lambda e: 1 - sp.sin(e.base.args[0]) ** 2)
        label = "cos² → 1−sin²"
        note = "Applied cos²(u) = 1 − sin²(u)."
    elif rule == "trig_simp":
        new_sub = sp.trigsimp(sub_expr)
        label = "Trig Simplify"
        note = "Applied trigsimp."
    elif rule == "ln_expand":
        new_sub = sp.expand_log(sub_expr, force=True)
        label = "Expand ln"
        note = "Applied ln product/quotient/power rules."
    elif rule == "ln_combine":
        new_sub = sp.logcombine(sub_expr, force=True)
        label = "Combine ln"
        note = "Combined ln terms."
    elif rule == "exp_expand":
        new_sub = sp.expand_power_exp(sub_expr)
        label = "Split exp"
        note = "Split e^(a+b) into products."
    elif rule == "exp_combine":
        new_sub = sp.powsimp(sub_expr, combine="exp")
        label = "Combine exp"
        note = "Combined exponents."
    elif rule == "pow_simp":
        new_sub = sp.powsimp(sp.expand_power_base(sub_expr), force=True)
        label = "Rewrite Powers"
        note = "Unified powers/bases."
    elif rule == "abs_neg":
        if isinstance(sub_expr, sp.Abs):
            new_sub = -sub_expr.args[0]
        else:
            new_sub = sub_expr.replace(sp.Abs(var), -var)
            for p in list(sub_expr.atoms(sp.Pow)):
                if p.exp == sp.Rational(1, 2) and sp.simplify(p.base - var ** 2) == 0:
                    new_sub = new_sub.subs(p, -var)
        label = "|u| → −u"
        note = "Replaced |u| / √(u²) with −u."
    elif rule == "abs_pos":
        if isinstance(sub_expr, sp.Abs):
            new_sub = sub_expr.args[0]
        else:
            new_sub = sub_expr.replace(sp.Abs(var), var)
            for p in list(sub_expr.atoms(sp.Pow)):
                if p.exp == sp.Rational(1, 2) and sp.simplify(p.base - var ** 2) == 0:
                    new_sub = new_sub.subs(p, var)
        label = "|u| → +u"
        note = "Replaced |u| / √(u²) with +u."
    elif rule == "std_lim":
        info = _detect_std_lim_info(sub_expr)
        if info is None:
            raise ValueError("Not a standard limit atom (sin u/u, tan u/u, (1−cos u)/u², (eᵘ−1)/u, ln(1+u)/u).")
        lbl, u_expr, val = info
        pt, d = _point_sympy_val(target_str)
        d_eff = "-" if direction == "MINUS" else ("+" if direction == "PLUS" else d)
        u_lim = sp.limit(u_expr, var, pt, d_eff)
        if u_lim != 0 and not (hasattr(u_lim, "equals") and u_lim.equals(0)):
            return {
                "status": "ok",
                "new_sub_ast": sub_ast,
                "label": lbl,
                "note": f"TRAP! u = {u_expr} tends to {str(u_lim).replace('oo','∞')}, NOT 0 — use Squeeze instead!",
                "note_kind": "trap",
                "eval_result": "",
            }
        new_sub = val
        label = f"{lbl} ✓"
        note = f"Verified u → 0! Replaced with {val}."
    elif rule == "replace":
        new_sub = parse_user_expr(arg_raw, var_name=var_name)
        label = f"→ {arg_raw}"
        note = f"Replaced with {arg_raw}."
    elif rule == "parse_expr":
        parsed = parse_user_expr(arg_raw, var_name=var_name)
        return {
            "status": "ok",
            "new_sub_ast": sympy_to_ast(parsed, id_prefix="u"),
            "label": arg_raw,
            "note": "Parsed expression.",
            "note_kind": "ok",
            "eval_result": "",
        }
    else:
        raise ValueError(f"Unknown local CAS rule: {rule}")

    new_sub_ast = sympy_to_ast(new_sub, id_prefix=f"r{abs(hash((sub_ast.get('id'), rule))) % 900 + 10}")
    return {
        "status": "ok",
        "new_sub_ast": new_sub_ast,
        "label": label,
        "note": note,
        "note_kind": note_kind,
        "eval_result": "",
    }


def classify_indeterminate_form(ast_node: dict[str, Any], var_name: str, target_str: str, direction: str) -> dict[str, Any]:
    """Fast (<10ms) Boss Shield classifier returning indeterminate form code + ready state."""
    var = _VARS.get(var_name, X)
    expr = ast_to_sympy(ast_node, use_real_root=True)
    pt, d = _point_sympy_val(target_str)
    d_eff = "-" if direction == "MINUS" else ("+" if direction == "PLUS" else d)
    near_pts, _ = _sample_points(var_name, target_str, direction)

    def _fast_lim_kind(sub_e: sp.Expr) -> tuple[str, float | None]:
        """Classify sub-expression limit as 'zero' | 'pos_inf' | 'neg_inf' | 'finite' | 'unknown'."""
        try:
            if not sub_e.free_symbols:
                fv = float(sp.N(sub_e))
                if abs(fv) < 1e-10:
                    return ("zero", 0.0)
                return ("finite", fv)
            fn = _fast_compile(sub_e, var)
            # Direct substitution check FIRST for finite targets (instant exact 0/0 & k/0± detection!)
            if pt.is_finite:
                dv_pt = _safe_eval(fn, float(sp.N(pt)))
                if dv_pt is not None:
                    if abs(dv_pt) < 1e-9:
                        return ("zero", 0.0)
                    # Verify continuity via closest near point before declaring finite
                    v_near = _safe_eval(fn, near_pts[-1])
                    if v_near is not None and abs(v_near - dv_pt) / max(1.0, abs(dv_pt)) < 0.15:
                        return ("finite", dv_pt)
            vals = []
            for pv in near_pts:
                v = _safe_eval(fn, pv)
                if v is not None:
                    vals.append(v)
            if len(vals) >= 2:
                last = vals[-1]
                prev = vals[0]
                if abs(last) < 5e-3 and abs(last) <= max(1e-6, abs(prev) * 0.35):
                    return ("zero", 0.0)
                if abs(last) > 1e4 and abs(last) > max(10.0, abs(prev) * 1.8):
                    return ("pos_inf" if last > 0 else "neg_inf", None)
                if abs(last - vals[-2]) / max(1.0, abs(last)) < 0.05:
                    return ("finite", last)
        except Exception:
            pass
        # Quick SymPy fallback on simple atoms only
        try:
            if len(sub_e.atoms()) <= 16:
                r = sp.limit(sub_e, var, pt, d_eff)
                if r == 0:
                    return ("zero", 0.0)
                if r == sp.oo:
                    return ("pos_inf", None)
                if r == -sp.oo:
                    return ("neg_inf", None)
                if r.is_real and r.is_finite:
                    return ("finite", float(sp.N(r)))
        except Exception:
            pass
        return ("unknown", None)

    def _out(code: str, label: str, is_indet: bool, is_ready: bool, summary: str, eval_val: str = "") -> dict[str, Any]:
        return {
            "code": code,
            "label": label,
            "form_badge": label,
            "form_status": "indet" if is_indet else ("resolved" if is_ready else ("needs_sign" if code == "NEED_SIGN" else "info")),
            "form_summary": summary,
            "is_indeterminate": is_indet,
            "is_ready": is_ready,
            "eval_value": eval_val,
        }

    # Check if already constant
    if not expr.free_symbols:
        val_txt = str(sp.simplify(expr)).replace("oo", "∞")
        return _out("READY", f"✓ {val_txt}", False, True, f"Resolved! Value is {val_txt}.", val_txt)

    # Check top-level AST Frac directly (preserves student's exact top/bottom before SymPy cancels!)
    if ast_node.get("type") == "Frac":
        n_ast = ast_node["num"]
        d_ast = ast_node["den"]
        ne = ast_to_sympy(n_ast, use_real_root=True)
        de = ast_to_sympy(d_ast, use_real_root=True)
        nk, nv = _fast_lim_kind(ne)
        dk, dv = _fast_lim_kind(de)
        if nk == "zero" and dk == "zero":
            return _out("0/0", "0 / 0", True, False, "Boss Shield active: 0/0! Factor, Conjugate, or Cancel to shatter it.")
        if nk in ("pos_inf", "neg_inf") and dk in ("pos_inf", "neg_inf"):
            return _out("oo/oo", "∞ / ∞", True, False, "Boss Shield active: ∞/∞! Pull out dominant terms and cancel.")
        if nk in ("finite", "pos_inf", "neg_inf") and dk == "zero":
            return _out("NEED_SIGN", "k / 0±", False, False, "Shield cleared! Check denominator sign (0+ or 0−) with Evaluate.")
        if nk == "zero" and dk in ("finite", "pos_inf", "neg_inf"):
            return _out("READY", "Ready ✓ (0)", False, True, "Shield shattered! Numerator → 0, denominator nonzero → limit is 0.", "0")
        if nk == "finite" and dk == "finite" and nv is not None and dv is not None and abs(dv) > 1e-8:
            approx = nv / dv
            return _out("READY", "Ready ✓", False, True, f"Shield shattered! Direct substitution works (≈ {approx:.4g}). Tap Evaluate!", f"{approx:.4g}")

    # Check top-level Add for oo - oo
    if ast_node.get("type") == "Add":
        has_p = has_n = False
        for st in ast_node.get("terms", []):
            te = ast_to_sympy(st["expr"], use_real_root=True)
            if st.get("sign") == "MINUS":
                te = -te
            tk, _ = _fast_lim_kind(te)
            if tk == "pos_inf":
                has_p = True
            elif tk == "neg_inf":
                has_n = True
        if has_p and has_n:
            return _out("oo-oo", "∞ − ∞", True, False, "Boss Shield active: ∞ − ∞! Try Conjugate, Dominant Term, or ±Pivot.")

    # Check top-level Mul for 0 * oo
    if ast_node.get("type") == "Mul":
        kinds = [_fast_lim_kind(ast_to_sympy(f, use_real_root=True))[0] for f in ast_node.get("factors", [])]
        if "zero" in kinds and any(k in ("pos_inf", "neg_inf") for k in kinds):
            return _out("0*oo", "0 · ∞", True, False, "Boss Shield active: 0 · ∞! Rewrite as a fraction or substitute t.")

    # Fallback: check overall fast limit convergence
    fk, fv = _fast_lim_kind(expr)
    if fk == "zero":
        return _out("READY", "Ready ✓ (0)", False, True, "Direct evaluation ready (limit → 0).", "0")
    if fk == "finite" and fv is not None:
        return _out("READY", "Ready ✓", False, True, f"Direct evaluation ready (≈ {fv:.4g}). Tap Evaluate to confirm!", f"{fv:.4g}")
    if fk in ("pos_inf", "neg_inf"):
        sym_inf = "+∞" if fk == "pos_inf" else "−∞"
        return _out("READY", f"Ready ✓ ({sym_inf})", False, True, f"Direct evaluation ready ({sym_inf}).", sym_inf)

    return _out("ACTIVE", "Active", False, False, "Keep sculpting the expression — drag, tap, or evaluate anytime.")


def diagnose_form_ast(ast_node: dict[str, Any], var_name: str, target_str: str, direction: str) -> dict[str, Any]:
    """Quick X-ray form diagnosis & Boss Shield state for Kotlin AST (<10ms)."""
    return classify_indeterminate_form(ast_node, var_name, target_str, direction)

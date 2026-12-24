"""Interactive 100% offline SymPy CAS Math Sandbox ('Lab' / Playground).

Allows students to experiment freely with ANY tool on ANY limit expression —
even wrong moves execute honestly so learners see *why* each method works or fails.
Zero typing required: dynamically extracts exact context-sensitive button options.
"""

from __future__ import annotations

import math
import re
from typing import Any

import sympy as sp

from .formatting import RootN
from .models import ApproachSide, Difficulty, LimitPoint, Technique
from .selector import encode_seed, generate_exercise

# Safe symbols
X = sp.Symbol("x", real=True)
N = sp.Symbol("n", integer=True, positive=True)
T = sp.Symbol("t", real=True)

_VAR_MAP = {"x": X, "n": N, "t": T}

# ==================== PURE-PYTHON ZERO-DEP LaTeX -> SymPy PARSER ====================

def _find_matching_brace(s: str, start: int) -> int:
    """Return index of matching '}' for s[start] == '{', or -1."""
    depth = 0
    for i in range(start, len(s)):
        if s[i] == "{":
            depth += 1
        elif s[i] == "}":
            depth -= 1
            if depth == 0:
                return i
    return -1


def _find_matching_bracket(s: str, start: int) -> int:
    depth = 0
    for i in range(start, len(s)):
        if s[i] == "[":
            depth += 1
        elif s[i] == "]":
            depth -= 1
            if depth == 0:
                return i
    return -1


def _find_matching_paren(s: str, start: int) -> int:
    depth = 0
    for i in range(start, len(s)):
        if s[i] == "(":
            depth += 1
        elif s[i] == ")":
            depth -= 1
            if depth == 0:
                return i
    return -1


def _latex_to_python_expr(tex: str) -> str:
    """Convert subset of Moroccan 2BAC LaTeX math into safe Python/SymPy expression text."""
    s = tex.strip()
    # Normalize unicode / display decorators
    s = s.replace(r"\left", "").replace(r"\right", "")
    s = s.replace(r"\cdot", "*").replace(r"\times", "*")
    s = s.replace(r"\,", " ").replace(r"\;", " ").replace(r"\!", "")
    s = s.replace("−", "-")
    s = s.replace(r"\infty", "oo")
    s = s.replace(r"\pi", "pi")
    s = s.replace(r"\Big", "").replace(r"\big", "").replace(r"\quad", " ")

    # Iteratively convert \frac{a}{b}, \dfrac{a}{b}, \sqrt[n]{a}, \sqrt{a}
    changed = True
    guard = 0
    while changed and guard < 60:
        changed = False
        guard += 1
        for cmd in (r"\dfrac", r"\frac"):
            idx = s.find(cmd)
            if idx != -1:
                p = idx + len(cmd)
                while p < len(s) and s[p] == " ":
                    p += 1
                if p < len(s) and s[p] == "{":
                    end1 = _find_matching_brace(s, p)
                    if end1 != -1:
                        p2 = end1 + 1
                        while p2 < len(s) and s[p2] == " ":
                            p2 += 1
                        if p2 < len(s) and s[p2] == "{":
                            end2 = _find_matching_brace(s, p2)
                            if end2 != -1:
                                num = s[p + 1 : end1]
                                den = s[p2 + 1 : end2]
                                s = f"{s[:idx]}(({num})/({den})){s[end2 + 1:]}"
                                changed = True
                                break
        if changed:
            continue

        idx = s.find(r"\sqrt")
        if idx != -1:
            p = idx + 5
            while p < len(s) and s[p] == " ":
                p += 1
            if p < len(s) and s[p] == "[":
                eb = _find_matching_bracket(s, p)
                if eb != -1:
                    deg = s[p + 1 : eb].strip()
                    p2 = eb + 1
                    while p2 < len(s) and s[p2] == " ":
                        p2 += 1
                    if p2 < len(s) and s[p2] == "{":
                        end_a = _find_matching_brace(s, p2)
                        if end_a != -1:
                            inner = s[p2 + 1 : end_a]
                            s = f"{s[:idx]}(({inner})**(1/({deg}))){s[end_a + 1:]}"
                            changed = True
                            continue
            elif p < len(s) and s[p] == "{":
                end_a = _find_matching_brace(s, p)
                if end_a != -1:
                    inner = s[p + 1 : end_a]
                    s = f"{s[:idx]}sqrt({inner}){s[end_a + 1:]}"
                    changed = True
                    continue

        # Handle |...| absolute value pairs conservatively if paired
        if r"\left|" in s:
            s = s.replace(r"\left|", "Abs(").replace(r"\right|", ")")
            changed = True
            continue

        # Convert ^{...} and ^k -> **(...)
        m_pow = re.search(r"\^\{", s)
        if m_pow:
            bstart = m_pow.end() - 1
            bend = _find_matching_brace(s, bstart)
            if bend != -1:
                exp_inner = s[bstart + 1 : bend]
                s = f"{s[:m_pow.start()]}**({exp_inner}){s[bend + 1:]}"
                changed = True
                continue

    # Replace \sin^{2}(u) -> (sin(u))**2 etc.
    for fn in ("sin", "cos", "tan", "ln", "log", "exp"):
        s = re.sub(
            rf"\\{fn}\*\*\(([^)]+)\)\s*\(",
            rf"({fn}(",
            s,
        ) if False else s  # handled directly below

    # Handle \sin^{2}(u) if any remained before power conversion
    for fn in ("sin", "cos", "tan", "ln", "log"):
        # Handle \sin**2(...) or \sin**(2)(...)
        pattern = re.compile(rf"\\{fn}\*\*\(([^)]+)\)\s*\(")
        while True:
            m = pattern.search(s)
            if not m:
                break
            p_open = m.end() - 1
            p_close = _find_matching_paren(s, p_open)
            if p_close == -1:
                break
            arg = s[p_open + 1 : p_close]
            exp_val = m.group(1)
            s = f"{s[:m.start()]}(({fn}({arg}))**({exp_val})){s[p_close + 1:]}"

        pattern2 = re.compile(rf"\\{fn}\^(\d+)\s*\(")
        while True:
            m = pattern2.search(s)
            if not m:
                break
            p_open = m.end() - 1
            p_close = _find_matching_paren(s, p_open)
            if p_close == -1:
                break
            arg = s[p_open + 1 : p_close]
            exp_val = m.group(1)
            s = f"{s[:m.start()]}(({fn}({arg}))**({exp_val})){s[p_close + 1:]}"

    # Convert \sin( -> sin(, \ln( -> log(, etc., and plain e -> E
    s = s.replace(r"\sin", " sin").replace(r"\cos", " cos").replace(r"\tan", " tan")
    s = s.replace(r"\ln", " log").replace(r"\log", " log").replace(r"\exp", " exp")
    s = s.replace(r"\text", "")
    # Single char exponents like ^2, ^n, ^x
    s = re.sub(r"\^([A-Za-z0-9])", r"**(\1)", s)
    # Handle |...| simple vertical bars
    if s.count("|") == 2:
        p1 = s.find("|")
        p2 = s.find("|", p1 + 1)
        s = f"{s[:p1]}Abs({s[p1+1:p2]}){s[p2+1:]}"
    # Handle "sin 2x" or "ln x" without parens
    for fn in ("sin", "cos", "tan", "log", "exp"):
        s = re.sub(rf"\b{fn}\s+([a-zA-Z0-9_]+)", rf"{fn}(\1)", s)

    # Replace remaining standalone \e or e (Euler number, careful not to break exp)
    s = re.sub(r"(?<![A-Za-z_])e(?![A-Za-z_])", "E", s)
    # Insert implicit multiplications safely
    # digit followed by var/func/(/E
    s = re.sub(r"(\d)\s*(?=[A-Za-z(])", r"\1*", s)
    # ) followed by ( / var / digit
    s = re.sub(r"\)\s*(?=[A-Za-z0-9(])", r")*", s)
    # var (x,n,t,E) followed by ( or another var/sqrt/sin/cos/tan/log/exp
    s = re.sub(r"(?<![A-Za-z])([xnt]|E|pi)\s*(?=(?:\(|sqrt|sin|cos|tan|log|exp|Abs|[xntE]\b|pi\b))", r"\1*", s)
    # Clean accidental "sin*(", "cos*(", "tan*(", "log*(", "exp*(", "sqrt*(", "Abs*("
    for fn in ("sin", "cos", "tan", "log", "exp", "sqrt", "Abs"):
        s = re.sub(rf"\b{fn}\*\(", f"{fn}(", s)
    # Handle consecutive "**" or "*)" mistakes
    s = s.replace("**(", "**(").replace("(*", "(").replace("*)", ")")
    return s.strip()


def parse_expr_latex(tex: str, var_name: str = "x") -> sp.Expr:
    """Parse LaTeX math expression into exact SymPy expression with zero external dependencies."""
    py_str = _latex_to_python_expr(tex)
    var = _VAR_MAP.get(var_name, X)
    locals_dict: dict[str, Any] = {
        "x": X,
        "n": N,
        "t": T,
        "E": sp.E,
        "pi": sp.pi,
        "oo": sp.oo,
        "sqrt": sp.sqrt,
        "sin": sp.sin,
        "cos": sp.cos,
        "tan": sp.tan,
        "log": sp.log,
        "exp": sp.exp,
        "Abs": sp.Abs,
    }
    locals_dict[var_name] = var
    expr = sp.sympify(py_str, locals=locals_dict)
    return expr


def _sympy_to_latex(expr: sp.Expr) -> str:
    """Clean SymPy -> KaTeX LaTeX using ln notation."""
    if expr == sp.oo:
        return r"+\infty"
    if expr == -sp.oo:
        return r"-\infty"
    if expr == sp.zoo:
        return r"\infty"
    try:
        tex = sp.latex(expr, ln_notation=True, fold_frac_powers=False)
        # Prettier E**expr -> e^{expr}
        tex = tex.replace(r"e^{1}", "e")
        # Convert RootN if any slipped in
        return tex
    except Exception:
        return str(expr)


def _format_limit_latex(expr: sp.Expr, var_name: str, point_kind: str, point_sympy: str, side: str) -> str:
    pt_tex = _point_latex(point_kind, point_sympy, side)
    body = _sympy_to_latex(expr).strip()
    if isinstance(expr, sp.Add):
        body = rf"\left({body}\right)"
    return rf"\lim_{{{var_name} \to {pt_tex}}} {body}"


def _point_latex(point_kind: str, point_sympy: str, side: str) -> str:
    if point_kind == "+oo":
        return r"+\infty"
    if point_kind == "-oo":
        return r"-\infty"
    base = sp.latex(sp.sympify(point_sympy))
    if side == "right":
        return rf"{{{base}}}^+" if "\\" in base else f"{base}^+"
    if side == "left":
        return rf"{{{base}}}^-" if "\\" in base else f"{base}^-"
    return base


def _sympy_point(point_kind: str, point_sympy: str, side: str) -> tuple[sp.Expr, str]:
    if point_kind == "+oo":
        return sp.oo, "+"
    if point_kind == "-oo":
        return -sp.oo, "-"
    pt = sp.sympify(point_sympy)
    dir_str = "+" if side == "right" else ("-" if side == "left" else "+-")
    return pt, dir_str


def _safe_eval_srepr(raw_srepr: str) -> sp.Expr:
    """Parse SymPy srepr keeping outer Mul/Add/Pow(-1) structure WITHOUT breaking Rational/sqrt evaluation!"""
    import ast

    constructors: dict[str, Any] = {
        "Symbol": sp.Symbol,
        "Integer": sp.Integer,
        "Rational": sp.Rational,
        "Float": sp.Float,
        "Number": sp.Number,
        "sin": sp.sin,
        "cos": sp.cos,
        "tan": sp.tan,
        "log": sp.log,
        "exp": sp.exp,
        "Abs": sp.Abs,
        "RootN": RootN,
        "E": sp.E,
        "pi": sp.pi,
        "oo": sp.oo,
        "zoo": sp.zoo,
        "nan": sp.nan,
        "Add": sp.Add,
        "Mul": sp.Mul,
        "Pow": sp.Pow,
    }
    struct_names = {"Add", "Mul", "Pow"}

    def _build(node: ast.AST) -> Any:
        if isinstance(node, ast.Expression):
            return _build(node.body)
        if isinstance(node, ast.Constant):
            return node.value
        if isinstance(node, ast.UnaryOp) and isinstance(node.op, ast.USub):
            return -_build(node.operand)
        if isinstance(node, ast.Name):
            if node.id == "x":
                return X
            if node.id == "n":
                return N
            if node.id == "t":
                return T
            if node.id in constructors:
                return constructors[node.id]
            raise ValueError(f"Unsupported symbol in srepr: {node.id}")
        if isinstance(node, ast.Call) and isinstance(node.func, ast.Name):
            fname = node.func.id
            if fname not in constructors:
                raise ValueError(f"Unsupported call in srepr: {fname}")
            args = [_build(a) for a in node.args]
            kwargs = {kw.arg: _build(kw.value) for kw in node.keywords if kw.arg}
            if fname == "Symbol":
                s_name = str(args[0])
                if s_name in _VAR_MAP:
                    return _VAR_MAP[s_name]
                return sp.Symbol(s_name, **kwargs)
            if fname in struct_names:
                # Keep explicit outer Mul / Add / Pow(-1) intact so Cancel & Pivot never auto-collapse!
                if fname == "Pow" and len(args) == 2 and isinstance(args[1], sp.Integer) and args[1] != 0:
                    return sp.Pow(args[0], args[1], evaluate=False)
                if fname in ("Mul", "Add"):
                    return constructors[fname](*args, evaluate=False)
            return constructors[fname](*args, **kwargs)
        raise ValueError(f"Unsupported AST node in srepr: {type(node).__name__}")

    tree = ast.parse(raw_srepr, mode="eval")
    return _build(tree)


def _eval_clean(e: sp.Expr) -> sp.Expr:
    """Re-evaluate an expression cleanly with evaluate=True (collapses sqrt(u)*sqrt(u) -> u & +c-c -> 0)."""
    return sp.sympify(sp.srepr(e), locals={"x": X, "n": N, "t": T, "RootN": RootN})


def _load_state_expr(state: dict[str, Any]) -> tuple[sp.Expr, sp.Symbol, str, str, str, str]:
    var_name = str(state.get("var_name") or "x")
    var = _VAR_MAP.get(var_name, X)
    pt_kind = str(state.get("point_kind") or "finite")
    pt_sym = str(state.get("point_sympy") or "0")
    side = str(state.get("side") or "both")
    raw_srepr = str(state.get("expr_srepr") or "")
    expr = _safe_eval_srepr(raw_srepr)
    return expr, var, var_name, pt_kind, pt_sym, side


def _split_num_den_factors(expr: sp.Expr) -> tuple[list[sp.Expr], list[sp.Expr]]:
    """Split expr into numerator & denominator factor lists WITHOUT expanding inner sums."""
    num_f: list[sp.Expr] = []
    den_f: list[sp.Expr] = []

    def _collect(node: sp.Expr, in_den: bool) -> None:
        if isinstance(node, sp.Mul):
            for a in node.args:
                _collect(a, in_den)
            return
        if isinstance(node, sp.Pow) and isinstance(node.exp, (sp.Integer, sp.Rational)) and node.exp < 0:
            if node.exp == -1:
                _collect(node.base, not in_den)
            else:
                target = num_f if in_den else den_f
                target.append(sp.Pow(node.base, -node.exp, evaluate=False))
            return
        target = den_f if in_den else num_f
        if node != 1:
            target.append(node)

    _collect(expr, False)
    return num_f, den_f


def _decompose_power(fac: sp.Expr) -> tuple[sp.Expr, sp.Expr]:
    """Return (base, positive_exponent) for structural factor matching."""
    if isinstance(fac, sp.Pow) and fac.exp.is_number and fac.exp > 0:
        return fac.base, fac.exp
    return fac, sp.Integer(1)


def _rebuild_frac(num_f: list[sp.Expr], den_f: list[sp.Expr]) -> sp.Expr:
    num_expr = sp.Integer(1) if not num_f else (num_f[0] if len(num_f) == 1 else sp.Mul(*num_f, evaluate=False))
    if not den_f:
        return num_expr
    den_expr = den_f[0] if len(den_f) == 1 else sp.Mul(*den_f, evaluate=False)
    return sp.Mul(num_expr, sp.Pow(den_expr, -1, evaluate=False), evaluate=False)


def _structural_cancel(expr: sp.Expr) -> tuple[sp.Expr, list[str]]:
    """Cancel matching factors between top & bottom WITHOUT re-expanding inner parentheses."""
    num_f, den_f = _split_num_den_factors(expr)
    if not den_f:
        return expr, []

    cancelled: list[str] = []
    used_den: set[int] = set()
    new_num: list[sp.Expr] = []
    new_den = list(den_f)

    for nf in num_f:
        nb, ne = _decompose_power(nf)
        matched = False
        for j, df in enumerate(new_den):
            if j in used_den:
                continue
            db, de = _decompose_power(df)
            same_base = (sp.srepr(nb) == sp.srepr(db))
            if not same_base:
                try:
                    same_base = sp.simplify(nb - db) == 0
                except Exception:
                    same_base = False
            if same_base and ne.is_number and de.is_number:
                common_e = min(ne, de)
                if common_e > 0:
                    cancelled.append(_plain_tex_short(nb if common_e == 1 else sp.Pow(nb, common_e)))
                    rem_n = ne - common_e
                    rem_d = de - common_e
                    if rem_n > 0:
                        new_num.append(nb if rem_n == 1 else sp.Pow(nb, rem_n, evaluate=False))
                    if rem_d > 0:
                        new_den[j] = nb if rem_d == 1 else sp.Pow(nb, rem_d, evaluate=False)
                    else:
                        used_den.add(j)
                    matched = True
                    break
        if not matched:
            new_num.append(nf)

    kept_den = [df for j, df in enumerate(new_den) if j not in used_den]
    if not cancelled:
        return expr, []
    return _rebuild_frac(new_num, kept_den), cancelled


def _highest_poly_power(sub: sp.Expr, var: sp.Symbol) -> sp.Expr | None:
    """Detect exact highest power of var (even deg >= 4) or dominant exp/base^n."""
    if var == N:
        bases = []
        for p_node in sub.atoms(sp.Pow):
            if p_node.exp.has(N) and p_node.base.is_Integer and p_node.base > 1:
                bases.append(int(p_node.base))
        if bases:
            return max(bases) ** N
    # Dominant exponential e^(k*x)
    exp_k = []
    for e_node in sub.atoms(sp.exp):
        try:
            poly_arg = sp.Poly(sp.expand(e_node.args[0]), var)
            if poly_arg.degree() == 1:
                lc = poly_arg.LC()
                if lc.is_number and lc > 0:
                    exp_k.append(lc)
        except Exception:
            pass
    if exp_k:
        best_k = max(exp_k)
        return sp.exp(best_k * var)
    try:
        poly = sp.Poly(sp.expand(sub), var)
        deg = poly.degree()
        if deg and deg >= 1:
            return var if deg == 1 else sp.Pow(var, deg)
    except Exception:
        pass
    return None


def _is_dominant_factor_move(fac: sp.Expr, target_part: sp.Expr, var: sp.Symbol, pt_kind: str) -> bool:
    if pt_kind not in ("+oo", "-oo"):
        return False
    # Power of var, exp(k*var), or base^n
    if fac == var:
        return True
    if isinstance(fac, sp.Pow) and fac.base == var and fac.exp.is_number and fac.exp >= 1:
        return True
    if isinstance(fac, sp.exp) and fac.args[0].has(var):
        return True
    if var == N and isinstance(fac, sp.Pow) and fac.exp.has(N):
        return True
    return False


# ==================== LIVE X-RAY FORM DIAGNOSTICS ====================

def _real_odd_root_rewrite(expr: sp.Expr, var: sp.Symbol, pt: sp.Expr) -> sp.Expr:
    """Rewrite real odd roots at -oo using x = -u (u -> +oo) to avoid SymPy complex (-1)**(1/3) branch cuts."""
    if pt != -sp.oo:
        return expr
    u = sp.Symbol("_u_pos", positive=True)
    sub = expr.subs(var, -u)

    def _fix_pow(node: sp.Expr) -> sp.Expr:
        if isinstance(node, sp.Pow) and isinstance(node.exp, sp.Rational) and node.exp.p == 1 and node.exp.q >= 3 and node.exp.q % 2 == 1:
            base = node.base
            try:
                lc = sp.Poly(sp.expand(base), u).LC()
                if lc.is_number and lc < 0:
                    return -sp.Pow(sp.expand(-base), node.exp)
            except Exception:
                pass
        return node

    # Walk bottom-up via replace
    sub = sub.replace(
        lambda e: isinstance(e, sp.Pow) and isinstance(e.exp, sp.Rational) and e.exp.p == 1 and e.exp.q >= 3 and e.exp.q % 2 == 1,
        _fix_pow,
    )
    return sub


def _real_limit(expr: sp.Expr, var: sp.Symbol, pt: sp.Expr, d: str) -> sp.Expr:
    """Compute real-valued limit avoiding SymPy complex branch cuts for odd roots at -oo."""
    ev = _eval_clean(expr)
    if pt == -sp.oo and any(isinstance(p.exp, sp.Rational) and p.exp.q >= 3 and p.exp.q % 2 == 1 for p in ev.atoms(sp.Pow)):
        fixed = _real_odd_root_rewrite(ev, var, pt)
        u_syms = [s for s in fixed.free_symbols if s.name == "_u_pos"]
        if u_syms:
            return sp.limit(fixed, u_syms[0], sp.oo, "+")
    return sp.limit(ev, var, pt, d if d in ("+", "-") else "+")


def inspect_form(expr: sp.Expr, var: sp.Symbol, point_kind: str, point_sympy: str, side: str) -> dict[str, str]:
    """Compute live beginner-friendly X-ray diagnosis of the current expression."""
    pt, d = _sympy_point(point_kind, point_sympy, side)
    try:
        ev = sp.simplify(expr)
        if not ev.free_symbols:
            return {
                "form_badge": _sympy_to_latex(ev),
                "form_status": "resolved",
                "form_summary": f"Constant value — limit is {_plain_val(ev)}.",
            }
    except Exception:
        pass

    # First check if a structural common factor is ALREADY sitting visibly on top & bottom!
    _, preview_cancelled = _structural_cancel(expr)
    if preview_cancelled:
        cf_txt = " · ".join(preview_cancelled)
        return {
            "form_badge": f"Cancel {cf_txt}",
            "form_status": "resolved",
            "form_summary": f"Common factor {cf_txt} visible on top and bottom — tap Cancel to cross it out!",
        }

    num, den = sp.fraction(expr)
    has_den = den != 1

    def _safe_lim(e: sp.Expr) -> sp.Expr | None:
        try:
            res = _real_limit(e, var, pt, d if d in ("+", "-") else "+")
            if isinstance(res, sp.Limit):
                return None
            return res
        except Exception:
            return None

    def _is_zero(v: sp.Expr | None) -> bool:
        return v is not None and (v == 0 or v.equals(0))

    def _is_inf(v: sp.Expr | None) -> bool:
        return v is not None and v in (sp.oo, -sp.oo, sp.zoo)

    if has_den:
        ln = _safe_lim(num)
        ld = _safe_lim(den)
        if _is_zero(ln) and _is_zero(ld):
            return {
                "form_badge": "0 / 0",
                "form_status": "indet",
                "form_summary": "Indeterminate 0/0 — both top and bottom vanish. Try Factor, Conjugate, Common Denom, or Cancel.",
            }
        if _is_inf(ln) and _is_inf(ld):
            return {
                "form_badge": "∞ / ∞",
                "form_status": "indet",
                "form_summary": "Indeterminate ∞/∞ — both grow without bound. Try Dominant Term or Rewrite Powers.",
            }
        if ln is not None and not _is_zero(ln) and _is_zero(ld):
            return {
                "form_badge": "k / 0±",
                "form_status": "needs_sign",
                "form_summary": "Not indeterminate! Check denominator sign (0+ or 0-) with Evaluate.",
            }
        if ln is not None and ld is not None and not _is_inf(ln) and not _is_zero(ld) and not _is_inf(ld):
            try:
                val = sp.simplify(ln / ld)
                return {
                    "form_badge": "Direct ✓",
                    "form_status": "resolved",
                    "form_summary": f"Ready to evaluate directly! Tap Evaluate to confirm ({_plain_val(val)}).",
                }
            except Exception:
                pass

    # Check Add terms for oo - oo
    if isinstance(expr, sp.Add):
        lims = [_safe_lim(a) for a in expr.args]
        has_pos = any(v == sp.oo for v in lims)
        has_neg = any(v == -sp.oo for v in lims)
        if has_pos and has_neg:
            return {
                "form_badge": "∞ − ∞",
                "form_status": "indet",
                "form_summary": "Indeterminate ∞ − ∞ — try Conjugate, Dominant Term, or Add & Subtract Pivot.",
            }

    # Check Mul terms for 0 * oo
    if isinstance(expr, sp.Mul):
        lims = [_safe_lim(a) for a in expr.args]
        if any(_is_zero(v) for v in lims) and any(_is_inf(v) for v in lims):
            return {
                "form_badge": "0 · ∞",
                "form_status": "indet",
                "form_summary": "Indeterminate 0 · ∞ — rewrite as a fraction, expand, or apply a standard limit / variable change.",
            }

    # Fallback: check overall SymPy limit
    try:
        if d == "+-" and point_kind == "finite":
            lr = _real_limit(expr, var, pt, "+")
            ll = _real_limit(expr, var, pt, "-")
            if lr == ll and not isinstance(lr, sp.Limit):
                return {
                    "form_badge": "Ready ✓",
                    "form_status": "resolved",
                    "form_summary": f"Expression can be evaluated directly — tap Evaluate to see {_plain_val(lr)}.",
                }
            if lr != ll:
                return {
                    "form_badge": "Left ≠ Right",
                    "form_status": "needs_sign",
                    "form_summary": f"One-sided limits differ: left = {_plain_val(ll)}, right = {_plain_val(lr)}.",
                }
        else:
            res = _real_limit(expr, var, pt, d if d in ("+", "-") else "+")
            if not isinstance(res, sp.Limit):
                return {
                    "form_badge": "Evaluable",
                    "form_status": "info",
                    "form_summary": "Tap Evaluate to check the limit, or keep transforming to see every step.",
                }
    except Exception:
        pass

    return {
        "form_badge": "Active",
        "form_status": "info",
        "form_summary": "Experiment freely! Pick any tool below to transform this expression.",
    }


def _plain_val(val: sp.Expr) -> str:
    if val == sp.oo:
        return "+∞"
    if val == -sp.oo:
        return "−∞"
    if val == sp.zoo:
        return "∞"
    return str(sp.simplify(val)).replace("oo", "∞")


def make_state_dict(
    expr: sp.Expr,
    var_name: str,
    point_kind: str,
    point_sympy: str,
    side: str,
    *,
    action_label: str = "Start",
    note: str = "",
    note_kind: str = "info",  # "ok" | "warn" | "info" | "trap"
    display_latex_override: str | None = None,
) -> dict[str, Any]:
    var = _VAR_MAP.get(var_name, X)
    xray = inspect_form(expr, var, point_kind, point_sympy, side)
    e_tex = display_latex_override if display_latex_override else _sympy_to_latex(expr)
    pt_tex = _point_latex(point_kind, point_sympy, side)
    lim_tex = rf"\lim_{{{var_name} \to {pt_tex}}} \left({e_tex}\right)" if isinstance(expr, sp.Add) and not display_latex_override else rf"\lim_{{{var_name} \to {pt_tex}}} {e_tex}"
    return {
        "expr_srepr": sp.srepr(expr),
        "var_name": var_name,
        "point_kind": point_kind,
        "point_sympy": point_sympy,
        "side": side,
        "expr_latex": e_tex,
        "limit_latex": lim_tex,
        "action_label": action_label,
        "note": note,
        "note_kind": note_kind,
        "form_badge": xray["form_badge"],
        "form_status": xray["form_status"],
        "form_summary": xray["form_summary"],
    }


# ==================== CREATE SANDBOX FROM SEED OR RANDOM ====================

def create_sandbox_session(
    technique: str = "poly_factor",
    difficulty: int = 1,
    explicit_seed: str | None = None,
) -> dict[str, Any]:
    """Create a fresh Sandbox state from any technique/difficulty or seed code."""
    clean_seed = (explicit_seed or "").strip().upper()
    if clean_seed:
        ex = generate_exercise(seed=clean_seed)
        if ex.technique.value in ("seq_arith_geo", "seq_fixed_point", "seq_homographic"):
            raise ValueError("Sandbox supports direct limits & sequence limits. Pick 'Sequence Limits' for algebraic manipulation.")
    else:
        safe_tech = technique if technique in {t.value for t in Technique} else "poly_factor"
        # Fixed-point / arith-geo / homographic are multi-question sequences; pick seq_limits for direct sandbox
        if safe_tech in ("seq_arith_geo", "seq_fixed_point", "seq_homographic"):
            safe_tech = "seq_limits"
        diff_enum = Difficulty(difficulty) if difficulty in (1, 2, 3) else Difficulty.BASIC
        ex = generate_exercise(seed=encode_seed(Technique(safe_tech), diff_enum))

    var_name = "n" if ex.chapter.value == "sequences" else "x"
    pt_kind = ex.point.kind
    if pt_kind == "finite":
        pt_sym = ex.point.sympy_str if ex.point.sympy_str is not None else str(ex.point.value or 0)
    else:
        pt_sym = "+oo" if pt_kind == "+oo" else "-oo"
    side = ex.point.side.value

    expr = parse_expr_latex(ex.expr_latex, var_name=var_name)
    state = make_state_dict(
        expr,
        var_name=var_name,
        point_kind=pt_kind,
        point_sympy=pt_sym,
        side=side,
        action_label="Initial Limit",
        note="Tap any tool below to try a move — even wrong moves execute live so you can see why.",
        note_kind="info",
    )
    return {
        "seed": ex.seed,
        "technique": ex.technique.value,
        "difficulty": int(ex.difficulty),
        "state": state,
        "expected_plan": (ex.strategy or {}).get("canonical_order") or [],
    }


# ==================== DYNAMIC OPTION EXTRACTORS (ZERO TYPING!) ====================

def _extract_radicals(expr: sp.Expr, order: int) -> list[dict[str, Any]]:
    """Find binary sum/diff terms containing square roots (order=2) or nth roots (order>=3)."""
    results: list[dict[str, Any]] = []
    seen: set[str] = set()

    def _is_root_order(node: sp.Expr, ord_val: int) -> bool:
        if isinstance(node, sp.Pow):
            exp = node.exp
            if ord_val == 2 and exp == sp.Rational(1, 2):
                return True
            if ord_val >= 3 and isinstance(exp, sp.Rational) and exp.p == 1 and exp.q >= 3:
                return True
        if isinstance(node, sp.Mul):
            return any(_is_root_order(a, ord_val) for a in node.args)
        return False

    def _scan(node: sp.Expr, scope: str) -> None:
        if isinstance(node, sp.Add) and len(node.args) >= 2:
            if any(_is_root_order(a, order) for a in node.args):
                if len(node.args) == 2:
                    a, b = node.args
                    pair_key = f"{scope}:{sp.srepr(node)}"
                    if pair_key not in seen:
                        seen.add(pair_key)
                        if order == 2:
                            # Correct conjugate flips the sign between a and b!
                            correct_conj = a - b
                            wrong_conj = node  # multiplying by same sign!
                            results.append({
                                "id": f"conj_ok|{len(results)}",
                                "scope": scope,
                                "is_correct_sign": True,
                                "label": f"Multiply by {_plain_tex_short(correct_conj)} (correct sign)",
                                "factor_srepr": sp.srepr(correct_conj),
                                "target_srepr": sp.srepr(node),
                            })
                            results.append({
                                "id": f"conj_bad|{len(results)}",
                                "scope": scope,
                                "is_correct_sign": False,
                                "label": f"Multiply by {_plain_tex_short(wrong_conj)} (same sign — test trap!)",
                                "factor_srepr": sp.srepr(wrong_conj),
                                "target_srepr": sp.srepr(node),
                            })
                        else:
                            # Find the nth root order q
                            deg = 3
                            for t_arg in node.args:
                                for p_node in t_arg.atoms(sp.Pow):
                                    if isinstance(p_node.exp, sp.Rational) and p_node.exp.q >= 3:
                                        deg = int(p_node.exp.q)
                                        break
                            # Identity u^deg - v^deg = (u - v)(u^(deg-1) + ... + v^(deg-1))
                            # For Add(a, b) with b negative, treat u=a, v=-b
                            if b.could_extract_minus_sign():
                                u, v = a, -b
                                conj_expr = sum((u ** (deg - 1 - k)) * (v ** k) for k in range(deg))
                            else:
                                u, v = a, b
                                conj_expr = sum(((-1) ** k) * (u ** (deg - 1 - k)) * (v ** k) for k in range(deg))
                            results.append({
                                "id": f"conjn|{len(results)}",
                                "scope": scope,
                                "order": deg,
                                "label": f"Order-{deg} conjugate for {_plain_tex_short(node)}",
                                "factor_srepr": sp.srepr(conj_expr),
                                "target_srepr": sp.srepr(node),
                            })
                else:
                    # 3-term sum containing root: pick root term vs rest
                    root_terms = [a for a in node.args if _is_root_order(a, order)]
                    other_terms = [a for a in node.args if a not in root_terms]
                    if root_terms and other_terms and order == 2:
                        u = root_terms[0]
                        v = sum(other_terms)
                        conj_expr = u - v
                        pair_key = f"{scope}:{sp.srepr(node)}"
                        if pair_key not in seen:
                            seen.add(pair_key)
                            results.append({
                                "id": f"conj_ok|{len(results)}",
                                "scope": scope,
                                "is_correct_sign": True,
                                "label": f"Multiply by {_plain_tex_short(conj_expr)} (grouped)",
                                "factor_srepr": sp.srepr(conj_expr),
                                "target_srepr": sp.srepr(node),
                            })

    num, den = sp.fraction(expr)
    if den != 1:
        _scan(num, "num")
        _scan(den, "den")
    else:
        _scan(expr, "whole")
    return results[:6]


def _plain_tex_short(e: sp.Expr) -> str:
    s = str(e).replace("**", "^").replace("sqrt(", "√(").replace("*", "")
    s = s.replace("log(", "ln(").replace("E^", "e^")
    return s if len(s) <= 34 else s[:31] + "..."


def _extract_factor_options(expr: sp.Expr, var: sp.Symbol, pt_kind: str, pt_sym: str) -> list[dict[str, Any]]:
    """Generate smart exact + wrong factor options for Factor tool (zero typing!)."""
    opts: list[dict[str, Any]] = [
        {"id": "full_factor", "label": "Full SymPy Factor (auto)", "factor_srepr": ""},
    ]
    seen_labels: set[str] = set()

    def _add(opt_id: str, label: str, f_expr: sp.Expr) -> None:
        if label in seen_labels:
            return
        seen_labels.add(label)
        opts.append({"id": opt_id, "label": label, "factor_srepr": sp.srepr(f_expr)})

    if pt_kind == "finite":
        x0 = sp.sympify(pt_sym)
        if x0 != 0:
            _add("pull_root", f"Pull out ({var} - {x0})" if x0 > 0 else f"Pull out ({var} + {-x0})", var - x0)
        _add("pull_x", f"Pull out {var}", var)
        _add("pull_x2", f"Pull out {var}²", var ** 2)
        # Also detect real rational roots of numerator / denominator
        num, den = sp.fraction(expr)
        for part in (num, den):
            try:
                for r in sp.real_roots(sp.Poly(part, var))[:3]:
                    if r.is_Rational and r != x0:
                        _add(f"root_{r}", f"Pull out ({var} - {r})" if r > 0 else f"Pull out ({var} + {-r})", var - r)
            except Exception:
                pass
        # Wrong factor option to test failure honestly!
        wrong_r = (x0 + 1) if x0 != -1 else sp.Integer(2)
        _add("wrong_fac", f"Pull out ({var} - {wrong_r}) [test wrong factor]", var - wrong_r)
    else:
        # At +-oo: dynamically include exact highest power of var (even x^4+), exp bases, and p^n!
        num_p, den_p = sp.fraction(expr)
        for part in (num_p, den_p):
            hp = _highest_poly_power(part, var)
            if hp is not None:
                _add(f"dom_{_plain_tex_short(hp)}", f"Pull out {_plain_tex_short(hp)} (dominant!)", hp)
        _add("pull_x", f"Pull out {var}", var)
        _add("pull_x2", f"Pull out {var}²", var ** 2)
        _add("pull_x3", f"Pull out {var}³", var ** 3)
        if expr.has(sp.exp):
            _add("pull_ex", f"Pull out e^{var}", sp.exp(var))
            _add("pull_e2x", f"Pull out e^(2{var})", sp.exp(2 * var))
        if var == N:
            for p_node in expr.atoms(sp.Pow):
                if p_node.exp.has(N) and p_node.base.is_Integer and p_node.base > 1:
                    _add(f"base_{p_node.base}", f"Pull out {p_node.base}^n", p_node.base ** N)
        _add("wrong_fac", f"Pull out ({var} + 1) [test wrong factor]", var + 1)

    return opts[:9]


def _extract_pivot_options(expr: sp.Expr, var: sp.Symbol, pt_kind: str, pt_sym: str, side: str) -> list[dict[str, Any]]:
    """Suggest smart ±pivot options (each term's limit, ±1, ±2, ±x, ±ax)."""
    opts: list[dict[str, Any]] = []
    seen: set[str] = set()
    pt, d = _sympy_point(pt_kind, pt_sym, side)

    def _add(val: sp.Expr, note: str) -> None:
        key = sp.srepr(val)
        if key in seen or val == 0:
            return
        seen.add(key)
        opts.append({
            "id": f"piv_{len(opts)}",
            "label": f"+ ({_plain_tex_short(val)}) − ({_plain_tex_short(val)})  • {note}",
            "pivot_srepr": key,
        })

    if isinstance(expr, sp.Add):
        for term in expr.args[:3]:
            try:
                lv = _real_limit(term, var, pt, d if d in ("+", "-") else "+")
                if lv.is_finite and lv.is_real and not lv.has(sp.oo, -sp.oo, sp.zoo, sp.nan, sp.I):
                    _add(lv, "limit of a term")
            except Exception:
                pass
    num, _ = sp.fraction(expr)
    if isinstance(num, sp.Add):
        for term in num.args[:3]:
            try:
                lv = _real_limit(term, var, pt, d if d in ("+", "-") else "+")
                if lv.is_finite and lv.is_real and not lv.has(sp.oo, -sp.oo, sp.zoo, sp.nan, sp.I):
                    _add(lv, "limit of numerator term")
            except Exception:
                pass

    if pt_kind in ("+oo", "-oo"):
        _add(var, "linear pivot x")
        _add(2 * var, "linear pivot 2x")
    _add(sp.Integer(1), "constant pivot 1")
    _add(sp.Integer(2), "constant pivot 2")
    return opts[:6]


def _has_sqrt(expr: sp.Expr) -> bool:
    return any(isinstance(p.exp, sp.Rational) and p.exp.q == 2 for p in expr.atoms(sp.Pow))


def _extract_subst_options(expr: sp.Expr, var: sp.Symbol, var_name: str, pt_kind: str, pt_sym: str) -> list[dict[str, Any]]:
    """Suggest clean changes of variable t = g(x) with exact inverse & new limit point."""
    opts: list[dict[str, Any]] = []
    if var_name == "n":
        return opts
    if pt_kind == "finite":
        x0 = sp.sympify(pt_sym)
        if x0 != 0:
            new_pt = "0"
            opts.append({
                "id": "shift_x0",
                "label": f"t = {var_name} − ({x0})  ⇒  t → {new_pt}",
                "inv_srepr": sp.srepr(T + x0),
                "new_kind": "finite",
                "new_sym": new_pt,
            })
        if _has_sqrt(expr):
            opts.append({
                "id": "t_sqrt",
                "label": f"t = √{var_name}  ⇒  {var_name} = t²",
                "inv_srepr": sp.srepr(T ** 2),
                "new_kind": "finite",
                "new_sym": str(sp.sqrt(x0)),
            })
        opts.append({
            "id": "t_recip",
            "label": f"t = 1/{var_name}",
            "inv_srepr": sp.srepr(1 / T),
            "new_kind": "+oo" if x0 == 0 else "finite",
            "new_sym": "+oo" if x0 == 0 else str(sp.Rational(1) / x0),
        })
    elif pt_kind == "-oo":
        opts.append({
            "id": "neg_x",
            "label": "t = −x  ⇒  t → +∞ (clears −∞ sign traps!)",
            "inv_srepr": sp.srepr(-T),
            "new_kind": "+oo",
            "new_sym": "+oo",
        })
        opts.append({
            "id": "t_recip",
            "label": "t = 1/x  ⇒  t → 0⁻",
            "inv_srepr": sp.srepr(1 / T),
            "new_kind": "finite",
            "new_sym": "0",
            "new_side": "left",
        })
    else:
        opts.append({
            "id": "t_recip",
            "label": "t = 1/x  ⇒  t → 0⁺",
            "inv_srepr": sp.srepr(1 / T),
            "new_kind": "finite",
            "new_sym": "0",
            "new_side": "right",
        })
        if expr.has(sp.log):
            opts.append({
                "id": "t_ln",
                "label": "t = ln(x)  ⇒  x = eᵗ, t → +∞",
                "inv_srepr": sp.srepr(sp.exp(T)),
                "new_kind": "+oo",
                "new_sym": "+oo",
            })
        if expr.has(sp.exp):
            opts.append({
                "id": "t_exp",
                "label": "t = eˣ  ⇒  x = ln(t), t → +∞",
                "inv_srepr": sp.srepr(sp.log(T)),
                "new_kind": "+oo",
                "new_sym": "+oo",
            })
        if any(isinstance(p.exp, sp.Rational) and p.exp.q == 2 for p in expr.atoms(sp.Pow)):
            opts.append({
                "id": "t_sqrt",
                "label": "t = √x  ⇒  x = t², t → +∞",
                "inv_srepr": sp.srepr(T ** 2),
                "new_kind": "+oo",
                "new_sym": "+oo",
            })
    return opts[:5]


def _extract_identity_options(expr: sp.Expr, var: sp.Symbol, pt_kind: str) -> list[dict[str, Any]]:
    """Suggest relevant algebraic/trig/ln/exp/sign rewrites (including -oo trap!)."""
    opts: list[dict[str, Any]] = []
    if expr.has(sp.Abs) or (pt_kind == "-oo" and _has_sqrt(expr)):
        opts.append({"id": "abs_neg", "label": "Replace √(x²) / |x| → −x (for x < 0)"})
        opts.append({"id": "abs_pos", "label": "Replace √(x²) / |x| → +x (test trap!)"})
    if expr.has(sp.tan):
        opts.append({"id": "tan_sin_cos", "label": "tan(u) → sin(u) / cos(u)"})
    if expr.has(sp.cos):
        opts.append({"id": "one_minus_cos", "label": "1 − cos(u) → 2sin²(u/2)"})
    if expr.has(sp.sin):
        opts.append({"id": "trig_simp", "label": "Apply trig simplification (trigsimp)"})
    if expr.has(sp.log):
        opts.append({"id": "ln_expand", "label": "Expand log: ln(A·B) / ln(A/B) / ln(uᵏ)"})
        opts.append({"id": "ln_combine", "label": "Combine logs: ln(A) − ln(B) → ln(A/B)"})
    if expr.has(sp.exp):
        opts.append({"id": "exp_expand", "label": "Split exponents: eᵃ⁺ᵇ → eᵃ·eᵇ"})
        opts.append({"id": "exp_combine", "label": "Combine exponents: eᵃ·eᵇ → eᵃ⁺ᵇ"})
    opts.append({"id": "split_frac", "label": "Split fraction: (A + B)/C → A/C + B/C"})
    opts.append({"id": "pow_simp", "label": "Combine powers (powsimp / hidden bases 2²ⁿ = 4ⁿ)"})
    return opts[:7]


def get_sandbox_options(state: dict[str, Any]) -> dict[str, Any]:
    """Return dynamic button options for every parameterized Sandbox tool."""
    expr, var, var_name, pt_kind, pt_sym, side = _load_state_expr(state)
    num, den = sp.fraction(expr)
    has_frac = den != 1
    return {
        "has_fraction": has_frac,
        "scopes": (
            [
                {"id": "num", "label": "Numerator (top)"},
                {"id": "den", "label": "Denominator (bottom)"},
                {"id": "whole", "label": "Whole Expression"},
            ]
            if has_frac
            else [{"id": "whole", "label": "Whole Expression"}]
        ),
        "factor_options": _extract_factor_options(expr, var, pt_kind, pt_sym),
        "conj2_options": _extract_radicals(expr, order=2),
        "conjn_options": _extract_radicals(expr, order=3),
        "pivot_options": _extract_pivot_options(expr, var, pt_kind, pt_sym, side),
        "subst_options": _extract_subst_options(expr, var, var_name, pt_kind, pt_sym),
        "identity_options": _extract_identity_options(expr, var, pt_kind),
    }


# ==================== SANDBOX TRANSFORM EXECUTION ENGINE ====================

def _apply_to_scope(expr: sp.Expr, scope: str, fn) -> tuple[sp.Expr, str | None]:
    """Apply transform function fn to numerator, denominator, or whole expression."""
    num, den = sp.fraction(expr)
    if den != 1 and scope == "num":
        new_num = fn(num)
        return sp.Mul(new_num, sp.Pow(den, -1, evaluate=False), evaluate=False), None
    if den != 1 and scope == "den":
        new_den = fn(den)
        return sp.Mul(num, sp.Pow(new_den, -1, evaluate=False), evaluate=False), None
    return fn(expr), None


def apply_sandbox_action(
    state: dict[str, Any],
    action: str,
    scope: str = "whole",
    option_id: str = "",
    option_payload: dict[str, Any] | None = None,
) -> dict[str, Any]:
    """Execute ANY student-chosen Sandbox move live via SymPy — even wrong moves!"""
    expr, var, var_name, pt_kind, pt_sym, side = _load_state_expr(state)
    payload = option_payload or {}
    opts_cache = get_sandbox_options(state)
    num, den = sp.fraction(expr)

    scope_word = {"num": "numerator", "den": "denominator", "whole": "expression"}.get(scope, "expression")

    # 1) FACTOR (supports custom typed factor as well as preset/auto options!)
    if action == "factor":
        f_srepr = str(payload.get("factor_srepr") or "")
        custom_raw = str(payload.get("custom_factor") or "").strip()
        if option_id == "custom_factor" or custom_raw:
            if not custom_raw:
                return make_state_dict(
                    expr, var_name, pt_kind, pt_sym, side,
                    action_label="Custom Factor",
                    note="Type a factor first (e.g. x - 2, x^2, 2x, e^x, sin(x), or 3^n).",
                    note_kind="warn",
                )
            try:
                norm_raw = custom_raw.replace("−", "-").replace("×", "*").replace("·", "*").replace(" ", "")
                # Accept LaTeX or plain algebra like x^2, 2x, sqrt(x), e^x, ln(x), 3^n
                if "\\" in norm_raw:
                    fac = _eval_clean(parse_expr_latex(norm_raw, var_name=var_name))
                else:
                    py_fac = norm_raw.replace("^", "**")
                    py_fac = re.sub(r"(\d)(?=[A-Za-z(])", r"\1*", py_fac)
                    py_fac = re.sub(r"\)(?=[A-Za-z0-9(])", r")*", py_fac)
                    py_fac = re.sub(r"(?<![A-Za-z])([xnt])(?=(?:sqrt|sin|cos|tan|ln|log|exp)\(|e(?:\*\*|(?![A-Za-z_]))|\()", r"\1*", py_fac)
                    py_fac = re.sub(r"\bln\(", "log(", py_fac)
                    py_fac = re.sub(r"(?<![A-Za-z_])e(?=\*\*)", "E", py_fac)
                    py_fac = re.sub(r"(?<![A-Za-z_])e(?![A-Za-z_])", "E", py_fac)
                    fac = _eval_clean(
                        sp.sympify(
                            py_fac,
                            locals={
                                "x": X, "n": N, "t": T,
                                "E": sp.E, "pi": sp.pi,
                                "sqrt": sp.sqrt, "sin": sp.sin, "cos": sp.cos,
                                "tan": sp.tan, "log": sp.log, "exp": sp.exp, "Abs": sp.Abs,
                            },
                        )
                    )
                if fac == 0 or fac == sp.nan or fac.has(sp.oo, -sp.oo, sp.zoo):
                    raise ValueError("Factor cannot be zero or infinite")
            except Exception:
                return make_state_dict(
                    expr, var_name, pt_kind, pt_sym, side,
                    action_label="Custom Factor",
                    note=f"Could not parse '{custom_raw}'. Try formats like x-2, x^2, 2x, sqrt(x), e^x, sin(x), or 3^n.",
                    note_kind="warn",
                )
        elif option_id == "full_factor" or not f_srepr:
            new_expr, _ = _apply_to_scope(expr, scope, lambda e: sp.factor(_eval_clean(e)))
            label = f"Factor ({scope_word})"
            note = "Applied full algebraic factoring." if new_expr != expr else "Already factored — nothing changed here. Try another scope or tool."
            kind = "ok" if new_expr != expr else "warn"
            return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label=label, note=note, note_kind=kind)
        else:
            fac = _eval_clean(sp.sympify(f_srepr, locals={"x": X, "n": N, "t": T}))

        def _pull_out(sub: sp.Expr) -> sp.Expr:
            # Try clean polynomial division first, else explicit fac * (sub / fac)
            expanded_sub = sp.expand(sub)
            try:
                q, r = sp.div(expanded_sub, fac, var)
                if r == 0 and q != 0:
                    return sp.Mul(fac, sp.factor(q) if q.is_polynomial(var) else q, evaluate=False)
            except Exception:
                pass
            if isinstance(sub, sp.Add):
                quotient = sp.Add(*[sp.simplify(term / fac) for term in sub.args], evaluate=False)
            else:
                quotient = sp.simplify(sub / fac)
            return sp.Mul(fac, quotient, evaluate=False)

        new_expr, _ = _apply_to_scope(expr, scope, _pull_out)
        # Build honest diagnostic note: did pulling out fac simplify cleanly?
        label = f"Pull out {_plain_tex_short(fac)} ({scope_word})"
        target_part = num if (den != 1 and scope == "num") else (den if (den != 1 and scope == "den") else expr)
        clean_div = False
        try:
            _, rem = sp.div(sp.expand(target_part), fac, var)
            clean_div = (rem == 0)
        except Exception:
            pass
        if clean_div:
            note = f"Clean factorization by {_plain_tex_short(fac)}! Check if it cancels with the other side."
            kind = "ok"
        elif _is_dominant_factor_move(fac, target_part, var, pt_kind):
            note = f"Correct Dominant Term move! Pulled out {_plain_tex_short(fac)} — repeat on the other side or tap Cancel."
            kind = "ok"
        else:
            note = f"Valid algebra (forced pull-out of {_plain_tex_short(fac)}). Notice it leaves fractions inside — try another factor or Undo."
            kind = "warn"
        return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label=label, note=note, note_kind=kind)

    # 1b) ONE-TAP DOMINANT TERM (factors highest power/base on numerator AND denominator without expanding!)
    if action == "dominant":
        def _pull_dom(sub: sp.Expr) -> tuple[sp.Expr, sp.Expr | None]:
            hp = _highest_poly_power(sub, var)
            if hp is None:
                return sub, None
            if isinstance(sub, sp.Add):
                quot = sp.Add(*[sp.simplify(t_i / hp) for t_i in sub.args], evaluate=False)
                return sp.Mul(hp, quot, evaluate=False), hp
            return sub, None

        nf_list, df_list = _split_num_den_factors(expr)
        if df_list:
            num_raw = nf_list[0] if len(nf_list) == 1 else sp.Mul(*nf_list, evaluate=False)
            den_raw = df_list[0] if len(df_list) == 1 else sp.Mul(*df_list, evaluate=False)
            new_n, hn = _pull_dom(num_raw)
            new_d, hd = _pull_dom(den_raw)
            if hn is None and hd is None:
                return make_state_dict(expr, var_name, pt_kind, pt_sym, side, action_label="Dominant Term", note="Already pulled out (or no polynomial/exponential sum found) — try Cancel or Evaluate.", note_kind="warn")
            new_expr = sp.Mul(new_n, sp.Pow(new_d, -1, evaluate=False), evaluate=False)
            parts = []
            if hn is not None:
                parts.append(f"top: {_plain_tex_short(hn)}")
            if hd is not None:
                parts.append(f"bottom: {_plain_tex_short(hd)}")
            return make_state_dict(
                new_expr, var_name, pt_kind, pt_sym, side,
                action_label="Dominant Term",
                note=f"Pulled out dominant terms ({', '.join(parts)})! Now tap Cancel to simplify.",
                note_kind="ok",
            )
        new_expr, hp = _pull_dom(expr)
        if hp is None:
            return make_state_dict(expr, var_name, pt_kind, pt_sym, side, action_label="Dominant Term", note="No polynomial/exponential sum found to factor by dominant term.", note_kind="warn")
        return make_state_dict(
            new_expr, var_name, pt_kind, pt_sym, side,
            action_label="Dominant Term",
            note=f"Pulled out dominant term {_plain_tex_short(hp)}! Now tap Evaluate.",
            note_kind="ok",
        )

    # 2) CANCEL COMMON FACTOR (structural first — NEVER re-expands factored dominant terms!)
    if action == "cancel":
        struct_expr, cancelled_names = _structural_cancel(expr)
        if cancelled_names:
            cf_str = " · ".join(cancelled_names)
            return make_state_dict(
                struct_expr, var_name, pt_kind, pt_sym, side,
                action_label="Cancel Common Factor",
                note=f"Cancelled {cf_str} from numerator and denominator!",
                note_kind="ok",
            )
        # Never run sp.cancel() on dominant-term expressions containing 1/x^k (it would re-expand them!)
        has_neg_pow = any(
            isinstance(p.exp, (sp.Integer, sp.Rational)) and p.exp < 0 and p.base.has(var)
            for p in expr.atoms(sp.Pow)
        )
        if has_neg_pow:
            return make_state_dict(
                expr, var_name, pt_kind, pt_sym, side,
                action_label="Cancel Common Factor",
                note="Already cancelled — no common factor left! Tap Evaluate Limit Now.",
                note_kind="ok",
            )
        cand = sp.cancel(expr)
        changed = (sp.srepr(cand) != sp.srepr(expr))
        if changed:
            return make_state_dict(
                cand, var_name, pt_kind, pt_sym, side,
                action_label="Cancel Common Factor",
                note="Cancelled common polynomial factors between top and bottom!",
                note_kind="ok",
            )
        return make_state_dict(
            expr, var_name, pt_kind, pt_sym, side,
            action_label="Cancel Common Factor",
            note="No common factor found to cancel yet — try Factor or Dominant Term first.",
            note_kind="warn",
        )

    # 3) CONJUGATE ORDER 2
    if action == "conj_2":
        c_list = opts_cache["conj2_options"]
        chosen = next((c for c in c_list if c["id"] == option_id), None) or (c_list[0] if c_list else None)
        if chosen is None:
            return make_state_dict(expr, var_name, pt_kind, pt_sym, side, action_label="Conjugate²", note="No square-root sum/difference found in this expression. Try another tool!", note_kind="warn")
        c_fac = _eval_clean(sp.sympify(chosen["factor_srepr"], locals={"x": X, "n": N, "t": T}))
        c_scope = chosen.get("scope", scope)
        is_ok_sign = bool(chosen.get("is_correct_sign", True))

        num_ev = _eval_clean(num)
        den_ev = _eval_clean(den)
        if den_ev != 1:
            if c_scope == "num":
                new_num = sp.expand(_eval_clean(num_ev * c_fac))
                new_den = sp.Mul(den_ev, c_fac, evaluate=False)
                new_expr = sp.Mul(new_num, sp.Pow(new_den, -1, evaluate=False), evaluate=False)
            else:
                new_num = sp.Mul(num_ev, c_fac, evaluate=False)
                new_den = sp.expand(_eval_clean(den_ev * c_fac))
                new_expr = sp.Mul(new_num, sp.Pow(new_den, -1, evaluate=False), evaluate=False)
        else:
            new_num = sp.expand(_eval_clean(_eval_clean(expr) * c_fac))
            new_expr = sp.Mul(new_num, sp.Pow(c_fac, -1, evaluate=False), evaluate=False)

        if is_ok_sign:
            note = f"Multiplied top & bottom by {_plain_tex_short(c_fac)} — square root cleared by (a−b)(a+b) = a²−b²!"
            kind = "ok"
        else:
            note = f"TRAP TESTED! Multiplying by the SAME sign {_plain_tex_short(c_fac)} squares the root instead of clearing it. Tap Undo and try the opposite sign!"
            kind = "trap"
        return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label="Conjugate²", note=note, note_kind=kind)

    # 4) CONJUGATE ORDER N (3 / 4)
    if action == "conj_n":
        c_list = opts_cache["conjn_options"]
        chosen = next((c for c in c_list if c["id"] == option_id), None) or (c_list[0] if c_list else None)
        if chosen is None:
            return make_state_dict(expr, var_name, pt_kind, pt_sym, side, action_label="n-th Root Conjugate", note="No order-3/4 radical difference found here.", note_kind="warn")
        c_fac = _eval_clean(sp.sympify(chosen["factor_srepr"], locals={"x": X, "n": N, "t": T}))
        c_scope = chosen.get("scope", scope)
        deg = chosen.get("order", 3)
        num_ev = _eval_clean(num)
        den_ev = _eval_clean(den)
        if den_ev != 1:
            if c_scope == "num":
                new_expr = sp.Mul(sp.expand(_eval_clean(num_ev * c_fac)), sp.Pow(sp.Mul(den_ev, c_fac, evaluate=False), -1, evaluate=False), evaluate=False)
            else:
                new_expr = sp.Mul(sp.Mul(num_ev, c_fac, evaluate=False), sp.Pow(sp.expand(_eval_clean(den_ev * c_fac)), -1, evaluate=False), evaluate=False)
        else:
            new_expr = sp.Mul(sp.expand(_eval_clean(_eval_clean(expr) * c_fac)), sp.Pow(c_fac, -1, evaluate=False), evaluate=False)
        return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label=f"Order-{deg} Conjugate", note=f"Applied order-{deg} conjugate using u^{deg} − v^{deg}.", note_kind="ok")

    # 5) EXPAND / DISTRIBUTE
    if action == "expand":
        new_expr, _ = _apply_to_scope(expr, scope, lambda e: sp.expand(_eval_clean(e)))
        note = f"Expanded {scope_word}." if sp.srepr(new_expr) != sp.srepr(expr) else "Already expanded."
        return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label=f"Expand ({scope_word})", note=note, note_kind="info")

    # 6) COMMON DENOMINATOR
    if action == "common_denom":
        new_expr, _ = _apply_to_scope(expr, scope, lambda e: sp.together(_eval_clean(e)))
        changed = sp.srepr(new_expr) != sp.srepr(expr)
        note = "Combined terms over a common denominator." if changed else "Already a single fraction."
        return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label=f"Common Denom ({scope_word})", note=note, note_kind="ok" if changed else "warn")

    # 7) ADD & SUBTRACT PIVOT (±c)
    if action == "add_zero":
        piv_list = opts_cache["pivot_options"]
        chosen = next((p for p in piv_list if p["id"] == option_id), None) or (piv_list[0] if piv_list else None)
        piv = sp.sympify(chosen["pivot_srepr"], locals={"x": X, "n": N, "t": T}) if chosen else sp.Integer(1)
        if den != 1 and scope == "num":
            new_num = sp.Add(num, -piv, piv, evaluate=False)
            new_expr = sp.Mul(new_num, sp.Pow(den, -1, evaluate=False), evaluate=False)
        elif den != 1 and scope == "den":
            new_den = sp.Add(den, -piv, piv, evaluate=False)
            new_expr = sp.Mul(num, sp.Pow(new_den, -1, evaluate=False), evaluate=False)
        else:
            new_expr = sp.Add(expr, -piv, piv, evaluate=False)
        disp = _sympy_to_latex(new_expr)
        return make_state_dict(
            new_expr, var_name, pt_kind, pt_sym, side,
            action_label=f"Pivot ±{_plain_tex_short(piv)}",
            note=f"Added and subtracted {_plain_tex_short(piv)} without changing value — now you can split or group!",
            note_kind="ok",
            display_latex_override=disp,
        )

    # 8) CHANGE OF VARIABLE
    if action == "subst":
        s_list = opts_cache["subst_options"]
        chosen = next((o for o in s_list if o["id"] == option_id), None)
        if chosen is None:
            return make_state_dict(expr, var_name, pt_kind, pt_sym, side, action_label="Substitute", note="No substitution option available for this variable.", note_kind="warn")
        inv_expr = _eval_clean(sp.sympify(chosen["inv_srepr"], locals={"x": X, "n": N, "t": T}))
        new_expr = sp.simplify(_eval_clean(expr).subs(var, inv_expr))
        new_kind = chosen["new_kind"]
        new_sym = chosen["new_sym"]
        new_side = chosen.get("new_side", "both" if new_kind == "finite" else new_kind)
        return make_state_dict(
            new_expr, "t", new_kind, new_sym, new_side,
            action_label=chosen["label"].split("⇒")[0].strip(),
            note=f"Substituted {var_name} = {_plain_tex_short(inv_expr)} and updated limit target to t → {_point_latex(new_kind, new_sym, new_side)}.",
            note_kind="ok",
        )

    # 9) TRIG / LOG / EXP / |x| IDENTITY
    if action == "identity":
        if option_id == "abs_neg":
            new_expr = expr.replace(sp.Abs(var), -var)
            for p in list(expr.atoms(sp.Pow)):
                if p.exp == sp.Rational(1, 2) and sp.simplify(p.base - var ** 2) == 0:
                    new_expr = new_expr.subs(p, -var)
            ok = (pt_kind == "-oo")
            note = "Correct for x < 0: √(x²) = |x| = −x!" if ok else "WAIT: near x > 0 / +∞, |x| = +x, NOT −x! You flipped the sign — test what happens or Undo."
            return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label="√(x²) → −x", note=note, note_kind="ok" if ok else "trap")
        if option_id == "abs_pos":
            new_expr = expr.replace(sp.Abs(var), var)
            for p in list(expr.atoms(sp.Pow)):
                if p.exp == sp.Rational(1, 2) and sp.simplify(p.base - var ** 2) == 0:
                    new_expr = new_expr.subs(p, var)
            ok = (pt_kind != "-oo")
            note = "Applied √(x²) = |x| = +x (valid for x > 0)." if ok else "TRAP! At −∞, x is negative so √(x²) = |x| = −x, NOT +x!"
            return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label="√(x²) → +x", note=note, note_kind="ok" if ok else "trap")
        if option_id == "tan_sin_cos":
            new_expr = expr.replace(sp.tan, lambda u: sp.sin(u) / sp.cos(u))
            return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label="tan → sin/cos", note="Rewrote tan(u) as sin(u)/cos(u).", note_kind="ok")
        if option_id == "one_minus_cos":
            new_expr = expr.replace(
                lambda e: isinstance(e, sp.Add) and sp.Integer(1) in e.args and any(isinstance(a, sp.Mul) and -1 in a.args and isinstance(a.args[1], sp.cos) for a in e.args),
                lambda e: 2 * sp.sin(next(a.args[1].args[0] for a in e.args if isinstance(a, sp.Mul) and a.has(sp.cos)) / 2) ** 2,
            )
            if new_expr == expr:
                new_expr = sp.trigsimp(expr.rewrite(sp.sin))
            return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label="1−cos u → 2sin²(u/2)", note="Applied half-angle cosine identity.", note_kind="ok")
        if option_id == "trig_simp":
            new_expr = sp.trigsimp(expr)
            return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label="Trig Simplify", note="Applied trigonometric simplification.", note_kind="info")
        if option_id == "ln_expand":
            new_expr = sp.expand_log(expr, force=True)
            return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label="Expand ln", note="Applied log product/quotient/power rules.", note_kind="ok")
        if option_id == "ln_combine":
            new_expr = sp.logcombine(expr, force=True)
            return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label="Combine ln", note="Combined logarithmic terms.", note_kind="ok")
        if option_id == "exp_expand":
            new_expr = sp.expand_power_exp(expr)
            return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label="Split e^(a+b)", note="Split exponential sums into products.", note_kind="ok")
        if option_id == "exp_combine":
            new_expr = sp.powsimp(expr, combine="exp")
            return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label="Combine exp", note="Combined exponents into single powers.", note_kind="ok")
        if option_id == "split_frac":
            new_expr = sp.expand(expr) if den == 1 else sp.Add(*[sp.Mul(t_i, sp.Pow(den, -1, evaluate=False), evaluate=False) for t_i in num.args], evaluate=False) if isinstance(num, sp.Add) else expr
            return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label="Split Fraction", note="Split sum in numerator over denominator.", note_kind="ok")
        if option_id == "pow_simp":
            new_expr = sp.powsimp(sp.expand_power_base(expr), force=True)
            return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label="Rewrite Powers", note="Rewrote powers / unified bases (e.g. 2²ⁿ = 4ⁿ).", note_kind="ok")

    # 10) SIMPLIFY
    if action == "simplify":
        new_expr = sp.simplify(sp.cancel(_eval_clean(expr)))
        return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label="Simplify", note="Simplified the expression algebraically.", note_kind="info")

    # 11) EVALUATE / SUBSTITUTE DIRECTLY
    if action == "evaluate":
        ev_expr = _eval_clean(expr)
        pt, d = _sympy_point(pt_kind, pt_sym, side)
        if d == "+-" and pt_kind == "finite":
            lr = _real_limit(ev_expr, var, pt, "+")
            ll = _real_limit(ev_expr, var, pt, "-")
            if lr == ll:
                res_txt = _sympy_to_latex(lr)
                return make_state_dict(
                    ev_expr, var_name, pt_kind, pt_sym, side,
                    action_label="Evaluate Limit",
                    note=f"Limit evaluated cleanly: {_plain_val(lr)}!",
                    note_kind="ok",
                    display_latex_override=rf"{_sympy_to_latex(expr)} \;\longrightarrow\; {res_txt}",
                )
            return make_state_dict(
                ev_expr, var_name, pt_kind, pt_sym, side,
                action_label="Evaluate (One-Sided)",
                note=f"Left limit = {_plain_val(ll)} | Right limit = {_plain_val(lr)} (limits differ!).",
                note_kind="warn",
            )
        val = _real_limit(ev_expr, var, pt, d if d in ("+", "-") else "+")
        res_txt = _sympy_to_latex(val)
        return make_state_dict(
            ev_expr, var_name, pt_kind, pt_sym, side,
            action_label="Evaluate Limit",
            note=f"SymPy evaluated limit = {_plain_val(val)}!",
            note_kind="ok",
            display_latex_override=rf"{_sympy_to_latex(expr)} \;\longrightarrow\; {res_txt}",
        )

    # Fallback: unchanged
    return make_state_dict(expr, var_name, pt_kind, pt_sym, side, action_label="No Change", note="Try another option or tool.", note_kind="info")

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


def parse_user_expr(raw: str, var_name: str = "x") -> sp.Expr:
    """Parse plain algebra OR LaTeX typed by a student (e.g. x-2, 3x, xe^x, sqrt[3](x), sin(3x), 2^(2n))."""
    s = (raw or "").strip()
    if not s:
        raise ValueError("Expression is empty")
    low = s.lower()
    for banned in ("__", "import", "eval", "exec", "open", "lambda", ";", ":"):
        if banned in low:
            raise ValueError("Unsupported token")
    s = (
        s.replace("−", "-")
        .replace("–", "-")
        .replace("×", "*")
        .replace("·", "*")
        .replace("π", "pi")
        .replace("∞", "oo")
        .replace("√(", "sqrt(")
    )
    if "\\" in s:
        return _eval_clean(parse_expr_latex(s, var_name=var_name))
    # Convert sqrt[k](u) and cbrt(u) cleanly
    while True:
        m = re.search(r"sqrt\[(\d+)\]\(", s)
        if not m:
            break
        deg = m.group(1)
        p_open = m.end() - 1
        p_close = _find_matching_paren(s, p_open)
        if p_close == -1:
            raise ValueError("Unclosed parenthesis in sqrt[n](...)")
        inner = s[p_open + 1 : p_close]
        s = f"{s[:m.start()]}(({inner})**(1/({deg}))){s[p_close + 1:]}"
    while True:
        m = re.search(r"\bcbrt\(", s)
        if not m:
            break
        p_open = m.end() - 1
        p_close = _find_matching_paren(s, p_open)
        if p_close == -1:
            raise ValueError("Unclosed parenthesis in cbrt(...)")
        inner = s[p_open + 1 : p_close]
        s = f"{s[:m.start()]}(({inner})**(1/3)){s[p_close + 1:]}"
    # Handle |...| simple vertical bars
    if s.count("|") == 2:
        p1 = s.find("|")
        p2 = s.find("|", p1 + 1)
        s = f"{s[:p1]}Abs({s[p1+1:p2]}){s[p2+1:]}"
    py = s.replace(" ", "").replace("^", "**")
    py = re.sub(r"(\d)(?=[A-Za-z(])", r"\1*", py)
    py = re.sub(r"\)(?=[A-Za-z0-9(])", r")*", py)
    py = re.sub(r"(?<![A-Za-z])([xnt])(?=(?:sqrt|sin|cos|tan|ln|log|exp|Abs)\(|e(?:\*\*|(?![A-Za-z_]))|pi|\()", r"\1*", py)
    py = re.sub(r"\bln\(", "log(", py)
    py = re.sub(r"\babs\(", "Abs(", py)
    py = re.sub(r"(?<![A-Za-z_])e(?=\*\*)", "E", py)
    py = re.sub(r"(?<![A-Za-z_])e(?![A-Za-z_])", "E", py)
    # Restore safe names if regex touched nothing weird
    var = _VAR_MAP.get(var_name, X)
    locals_dict: dict[str, Any] = {
        "x": X, "n": N, "t": T,
        "E": sp.E, "pi": sp.pi, "oo": sp.oo,
        "sqrt": sp.sqrt, "sin": sp.sin, "cos": sp.cos,
        "tan": sp.tan, "log": sp.log, "exp": sp.exp, "Abs": sp.Abs,
    }
    locals_dict[var_name] = var
    res = sp.sympify(py, locals=locals_dict)
    if res == sp.nan or res is None:
        raise ValueError("Expression evaluated to undefined")
    return _eval_clean(res)


def _node_at_path(expr: sp.Expr, path: tuple[int, ...] | list[int]) -> sp.Expr:
    cur = expr
    for idx in path:
        cur = cur.args[idx]
    return cur


def _replace_at_path(expr: sp.Expr, path: tuple[int, ...] | list[int], new_sub: sp.Expr) -> sp.Expr:
    if not path:
        return new_sub
    idx = path[0]
    new_args = list(expr.args)
    new_args[idx] = _replace_at_path(new_args[idx], path[1:], new_sub)
    if isinstance(expr, (sp.Add, sp.Mul, sp.Pow)):
        return expr.func(*new_args, evaluate=False)
    return expr.func(*new_args)


def _detect_std_lim_info(node: sp.Expr) -> tuple[str, sp.Expr, sp.Expr] | None:
    """Detect sin(u)/u, tan(u)/u, (1-cos(u))/u^2, (e^u-1)/u, ln(1+u)/u on a single node."""
    ev = _eval_clean(node)
    top, bot = sp.fraction(ev)
    if bot == 1:
        return None
    top, bot = sp.simplify(top), sp.simplify(bot)
    # sin(u)/u or tan(u)/u
    if isinstance(top, sp.sin) and sp.simplify(top.args[0] - bot) == 0:
        return ("sin(u)/u → 1", top.args[0], sp.Integer(1))
    if isinstance(top, sp.tan) and sp.simplify(top.args[0] - bot) == 0:
        return ("tan(u)/u → 1", top.args[0], sp.Integer(1))
    # u/sin(u) or u/tan(u)
    if isinstance(bot, sp.sin) and sp.simplify(bot.args[0] - top) == 0:
        return ("u/sin(u) → 1", bot.args[0], sp.Integer(1))
    if isinstance(bot, sp.tan) and sp.simplify(bot.args[0] - top) == 0:
        return ("u/tan(u) → 1", bot.args[0], sp.Integer(1))
    # (1 - cos(u)) / u^2
    if isinstance(bot, sp.Pow) and bot.exp == 2:
        u = bot.base
        try:
            if sp.simplify(top - (1 - sp.cos(u))) == 0:
                return ("(1−cos u)/u² → 1/2", u, sp.Rational(1, 2))
            if sp.simplify(top - (sp.cos(u) - 1)) == 0:
                return ("(cos u−1)/u² → −1/2", u, sp.Rational(-1, 2))
        except Exception:
            pass
    # (e^u - 1) / u
    if isinstance(top, sp.Add) and len(top.args) == 2:
        try:
            if top.has(sp.exp) and sp.simplify(top - (sp.exp(bot) - 1)) == 0:
                return ("(eᵘ−1)/u → 1", bot, sp.Integer(1))
            if top.has(sp.log) and sp.simplify(top - sp.log(1 + bot)) == 0:
                return ("ln(1+u)/u → 1", bot, sp.Integer(1))
        except Exception:
            pass
    if isinstance(top, sp.log) and len(top.args) == 1:
        try:
            if sp.simplify(top.args[0] - (1 + bot)) == 0:
                return ("ln(1+u)/u → 1", bot, sp.Integer(1))
        except Exception:
            pass
    return None


def _is_one_minus_cos(node: sp.Expr) -> sp.Expr | None:
    if isinstance(node, sp.Add) and len(node.args) == 2:
        if sp.Integer(1) in node.args:
            other = [a for a in node.args if a != sp.Integer(1)][0]
            if isinstance(other, sp.Mul) and sp.Integer(-1) in other.args:
                c_part = [a for a in other.args if a != sp.Integer(-1)]
                if len(c_part) == 1 and isinstance(c_part[0], sp.cos):
                    return c_part[0].args[0]
    return None


def _is_one_plus_cos(node: sp.Expr) -> sp.Expr | None:
    if isinstance(node, sp.Add) and len(node.args) == 2:
        if sp.Integer(1) in node.args:
            other = [a for a in node.args if a != sp.Integer(1)][0]
            if isinstance(other, sp.cos):
                return other.args[0]
    return None


def _node_actions(node: sp.Expr, var: sp.Symbol, pt_kind: str, is_frac: bool, has_neg_den: bool = False) -> list[str]:
    acts: list[str] = []
    if _detect_std_lim_info(node) is not None:
        acts.append("std_lim_node")
    if isinstance(node, sp.tan):
        acts.extend(["tan_sin_cos", "trig_simp_node"])
    if isinstance(node, (sp.sin, sp.cos, sp.tan)):
        arg = node.args[0]
        if isinstance(arg, sp.Add) or (isinstance(arg, sp.Mul) and any(a.is_Integer and abs(int(a)) >= 2 for a in arg.args)):
            acts.append("expand_trig")
    if _is_one_minus_cos(node) is not None:
        acts.append("one_minus_cos")
    if _is_one_plus_cos(node) is not None:
        acts.append("one_plus_cos")
    if isinstance(node, sp.Pow) and node.exp == 2 and isinstance(node.base, sp.sin):
        acts.append("pythag_sin2")
    if isinstance(node, sp.Pow) and node.exp == 2 and isinstance(node.base, sp.cos):
        acts.append("pythag_cos2")
    if isinstance(node, sp.Abs) or (isinstance(node, sp.Pow) and node.exp == sp.Rational(1, 2) and isinstance(node.base, sp.Pow) and node.base.exp == 2):
        acts.extend(["abs_neg", "abs_pos"])
    if isinstance(node, sp.log):
        acts.extend(["ln_expand", "ln_combine"])
    if isinstance(node, sp.exp):
        acts.extend(["exp_expand", "exp_combine"])
    if isinstance(node, sp.Pow) and (node.exp.has(N) or (isinstance(node.base, sp.Pow))):
        acts.append("pow_simp")
    if isinstance(node, sp.Add) and len(node.args) == 2:
        has_sq = any(isinstance(p.exp, sp.Rational) and p.exp.q == 2 for p in node.atoms(sp.Pow))
        has_nr = any(isinstance(p.exp, sp.Rational) and p.exp.q >= 3 for p in node.atoms(sp.Pow))
        if has_sq:
            acts.append("conj_2_node")
        if has_nr:
            acts.append("conj_n_node")
    if is_frac or has_neg_den:
        acts.extend(["cancel_node", "split_frac"])
    if isinstance(node, sp.Add):
        acts.extend(["factor_node", "expand_node", "common_denom_node", "trig_simp_node"] if node.has(sp.sin, sp.cos, sp.tan) else ["factor_node", "expand_node", "common_denom_node"])
    elif isinstance(node, sp.Mul):
        acts.extend(["expand_node", "cancel_node"])
    # Universal atomic open-sandbox moves on ANY touched node (deduplicated preserving order)
    for u in ("mul_div", "add_sub", "custom_factor", "replace"):
        acts.append(u)
    seen_a: set[str] = set()
    return [a for a in acts if not (a in seen_a or seen_a.add(a))]


def _build_interactive_latex(
    expr: sp.Expr,
    var: sp.Symbol,
    var_name: str,
    pt_kind: str,
    pt_sym: str,
    side: str,
) -> tuple[str, list[dict[str, Any]]]:
    """Emit KaTeX LaTeX wrapped in \\htmlId{nK}{\\htmlClass{tap-node}{...}} + AST node table."""
    nodes: list[dict[str, Any]] = []
    max_nodes = 44

    def _reg(
        node: sp.Expr,
        parent_id: str | None,
        path: tuple[int, ...] | None,
        scope: str,
        is_frac: bool,
        tex_inner: str,
        label_override: str | None = None,
    ) -> str:
        if len(nodes) >= max_nodes:
            return tex_inner
        nid = f"n{len(nodes)}"
        kind = type(node).__name__.lower()
        lbl = label_override or _plain_tex_short(node)
        nodes.append({
            "id": nid,
            "parent": parent_id,
            "path": list(path) if path is not None else None,
            "scope": scope,
            "label": lbl,
            "latex": _sympy_to_latex(node),
            "kind": kind,
            "actions": _node_actions(node, var, pt_kind, is_frac, has_neg_den=is_frac),
        })
        return rf"\htmlId{{{nid}}}{{\htmlClass{{tap-node}}{{{tex_inner}}}}}"

    def _is_neg_pow(a: sp.Expr) -> bool:
        return isinstance(a, sp.Pow) and isinstance(a.exp, (sp.Integer, sp.Rational)) and a.exp < 0

    def _emit_mul_factors(items: list[tuple[sp.Expr, tuple[int, ...]]], parent_id: str | None) -> str:
        parts: list[str] = []
        for idx, (f_node, f_path) in enumerate(items):
            wrap_paren = isinstance(f_node, sp.Add) and len(items) > 1
            raw_t = _emit(f_node, f_path, parent_id, in_mul=True)
            if wrap_paren:
                raw_t = rf"\left({raw_t}\right)"
            if idx == 0:
                parts.append(raw_t)
            else:
                prev = items[idx - 1][0]
                if f_node.is_Number or (prev.is_Number and f_node.is_Pow and f_node.base.is_Number):
                    parts.append(r" \cdot " + raw_t)
                else:
                    parts.append(" " + raw_t)
        return "".join(parts)

    def _emit(node: sp.Expr, path: tuple[int, ...], parent_id: str | None, in_mul: bool = False) -> str:
        if len(nodes) >= max_nodes:
            return _sympy_to_latex(node)

        # Peek node id for children without double-registering
        my_id = f"n{len(nodes)}"
        nodes.append({})  # placeholder slot
        slot_idx = len(nodes) - 1

        is_frac = False
        inner = ""

        if isinstance(node, sp.Mul):
            num_items: list[tuple[sp.Expr, tuple[int, ...]]] = []
            den_items: list[tuple[sp.Expr, tuple[int, ...]]] = []
            neg_sign = False
            for i, a in enumerate(node.args):
                ap = path + (i,)
                if a == sp.Integer(-1):
                    neg_sign = not neg_sign
                elif _is_neg_pow(a):
                    if a.exp == -1:
                        den_items.append((a.base, ap + (0,)))
                    else:
                        den_items.append((sp.Pow(a.base, -a.exp, evaluate=False), ap))
                else:
                    num_items.append((a, ap))
            if den_items:
                is_frac = True
                if not num_items:
                    num_tex = "1"
                elif len(num_items) == 1:
                    num_tex = _emit(num_items[0][0], num_items[0][1], my_id, in_mul=False)
                else:
                    num_tex = _emit_mul_factors(num_items, my_id)
                if len(den_items) == 1:
                    den_tex = _emit(den_items[0][0], den_items[0][1], my_id, in_mul=False)
                else:
                    den_tex = _emit_mul_factors(den_items, my_id)
                inner = rf"-\frac{{{num_tex}}}{{{den_tex}}}" if neg_sign else rf"\frac{{{num_tex}}}{{{den_tex}}}"
            else:
                body = _emit_mul_factors(num_items, my_id) if num_items else "1"
                inner = f"-{body}" if neg_sign else body
        elif isinstance(node, sp.Add):
            t_parts: list[str] = []
            for i, term in enumerate(node.args):
                tp = path + (i,)
                is_neg_term = False
                disp_term = term
                disp_path = tp
                if isinstance(term, sp.Mul) and sp.Integer(-1) in term.args and len(term.args) == 2:
                    neg_i = 0 if term.args[0] == sp.Integer(-1) else 1
                    other_i = 1 - neg_i
                    is_neg_term = True
                    disp_term = term.args[other_i]
                    disp_path = tp + (other_i,)
                elif term.is_Number and term < 0:
                    is_neg_term = True
                    disp_term = -term
                    t_tex = _reg(term, my_id, tp, "node", False, _sympy_to_latex(disp_term))
                    t_parts.append(f"-{t_tex}" if i == 0 else f" - {t_tex}")
                    continue
                t_tex = _emit(disp_term, disp_path, my_id, in_mul=False) if is_neg_term else _emit(term, tp, my_id, in_mul=False)
                if i == 0:
                    t_parts.append(f"-{t_tex}" if is_neg_term else t_tex)
                else:
                    if is_neg_term:
                        t_parts.append(f" - {t_tex}")
                    else:
                        t_parts.append(f" + {t_tex}")
            inner = "".join(t_parts)
        elif isinstance(node, sp.Pow):
            base, exp = node.base, node.exp
            if exp == sp.Rational(1, 2):
                b_tex = _emit(base, path + (0,), my_id, in_mul=False)
                inner = rf"\sqrt{{{b_tex}}}"
            elif isinstance(exp, sp.Rational) and exp.p == 1 and exp.q >= 3:
                b_tex = _emit(base, path + (0,), my_id, in_mul=False)
                inner = rf"\sqrt[{exp.q}]{{{b_tex}}}"
            elif exp == -1:
                is_frac = True
                b_tex = _emit(base, path + (0,), my_id, in_mul=False)
                inner = rf"\frac{{1}}{{{b_tex}}}"
            elif base == sp.E:
                e_tex = _emit(exp, path + (1,), my_id, in_mul=False)
                inner = rf"e^{{{e_tex}}}"
            else:
                b_tex = _emit(base, path + (0,), my_id, in_mul=False)
                if isinstance(base, (sp.Add, sp.Mul)):
                    b_tex = rf"\left({b_tex}\right)"
                e_tex = _sympy_to_latex(exp)
                inner = rf"{{{b_tex}}}^{{{e_tex}}}"
        elif isinstance(node, sp.sin):
            a_tex = _emit(node.args[0], path + (0,), my_id, in_mul=False)
            inner = rf"\sin\left({a_tex}\right)"
        elif isinstance(node, sp.cos):
            a_tex = _emit(node.args[0], path + (0,), my_id, in_mul=False)
            inner = rf"\cos\left({a_tex}\right)"
        elif isinstance(node, sp.tan):
            a_tex = _emit(node.args[0], path + (0,), my_id, in_mul=False)
            inner = rf"\tan\left({a_tex}\right)"
        elif isinstance(node, sp.log):
            a_tex = _emit(node.args[0], path + (0,), my_id, in_mul=False)
            inner = rf"\ln\left({a_tex}\right)"
        elif isinstance(node, sp.exp):
            a_tex = _emit(node.args[0], path + (0,), my_id, in_mul=False)
            inner = rf"e^{{{a_tex}}}"
        elif isinstance(node, sp.Abs):
            a_tex = _emit(node.args[0], path + (0,), my_id, in_mul=False)
            inner = rf"\left|{a_tex}\right|"
        else:
            inner = _sympy_to_latex(node)

        nodes[slot_idx] = {
            "id": my_id,
            "parent": parent_id,
            "path": list(path),
            "scope": "whole" if not path else "node",
            "label": _plain_tex_short(node),
            "latex": _sympy_to_latex(node),
            "kind": type(node).__name__.lower(),
            "actions": _node_actions(node, var, pt_kind, is_frac),
        }
        return rf"\htmlId{{{my_id}}}{{\htmlClass{{tap-node}}{{{inner}}}}}"

    body_html = _emit(expr, (), None, in_mul=False)
    pt_tex = _point_latex(pt_kind, pt_sym, side)
    if isinstance(expr, sp.Add):
        body_html = rf"\left({body_html}\right)"
    return rf"\lim_{{{var_name} \to {pt_tex}}} {body_html}", nodes


def _check_equivalence(
    origin_expr: sp.Expr,
    cur_expr: sp.Expr,
    var: sp.Symbol,
    var_name: str,
    pt_kind: str,
    pt_sym: str,
    side: str,
) -> tuple[str, str, str]:
    """Fast live algebraic/numeric equivalence oracle between origin and current expression."""
    try:
        o_ev = _eval_clean(origin_expr)
        c_ev = _eval_clean(cur_expr)
        if sp.srepr(o_ev) == sp.srepr(c_ev):
            return ("ok", "≈ Origin ✓", "")
        if len(o_ev.atoms()) <= 24 and len(c_ev.atoms()) <= 24:
            try:
                diff = sp.simplify(o_ev - c_ev)
                if diff == 0:
                    return ("ok", "≈ Origin ✓", "")
            except Exception:
                pass
        # Fast numeric probe near limit point
        if var == N:
            probes = [sp.Integer(k) for k in (2, 3, 4, 5, 7)]
        elif pt_kind == "+oo":
            probes = [sp.Float(v) for v in (3.7, 5.3, 8.1, 11.4, 15.2)]
        elif pt_kind == "-oo":
            probes = [sp.Float(v) for v in (-3.7, -5.3, -8.1, -11.4, -15.2)]
        else:
            x0 = float(sp.N(sp.sympify(pt_sym)))
            deltas = (-0.23, -0.11, 0.13, 0.27, 0.41)
            if side == "right":
                deltas = (0.07, 0.13, 0.21, 0.34, 0.51)
            elif side == "left":
                deltas = (-0.07, -0.13, -0.21, -0.34, -0.51)
            probes = [sp.Float(x0 + d_v) for d_v in deltas]

        valid_ok = 0
        for pv in probes:
            try:
                va = complex(o_ev.subs(var, pv).evalf())
                vb = complex(c_ev.subs(var, pv).evalf())
                if not (math.isfinite(va.real) and math.isfinite(va.imag) and math.isfinite(vb.real) and math.isfinite(vb.imag)):
                    continue
                if abs(va.imag) > 1e-6 or abs(vb.imag) > 1e-6:
                    continue
                tol = 1e-5 * max(1.0, abs(va.real))
                if abs(va.real - vb.real) > tol:
                    p_fmt = f"{float(pv):.3g}"
                    return (
                        "bad",
                        "≠ Origin ✗",
                        f"NOT equal! Counterexample at {var_name} = {p_fmt}: original ≈ {va.real:.4g} vs now ≈ {vb.real:.4g}.",
                    )
                valid_ok += 1
            except Exception:
                continue
        if valid_ok >= 2:
            return ("ok", "≈ Origin ✓", "")
        return ("info", "≈ ?", "")
    except Exception:
        return ("info", "≈ ?", "")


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
    origin_srepr: str | None = None,
) -> dict[str, Any]:
    var = _VAR_MAP.get(var_name, X)
    xray = inspect_form(expr, var, point_kind, point_sympy, side)
    e_tex = display_latex_override if display_latex_override else _sympy_to_latex(expr)
    pt_tex = _point_latex(point_kind, point_sympy, side)
    lim_tex = rf"\lim_{{{var_name} \to {pt_tex}}} \left({e_tex}\right)" if isinstance(expr, sp.Add) and not display_latex_override else rf"\lim_{{{var_name} \to {pt_tex}}} {e_tex}"
    expr_srepr_str = sp.srepr(expr)
    orig_str = origin_srepr if origin_srepr else expr_srepr_str
    try:
        orig_expr = _safe_eval_srepr(orig_str)
        eq_status, eq_badge, eq_note = _check_equivalence(orig_expr, expr, var, var_name, point_kind, point_sympy, side)
    except Exception:
        eq_status, eq_badge, eq_note = ("info", "≈ ?", "")
    try:
        # Build interactive AST from the exact reloaded srepr so expr.args indices match 1:1 on tap!
        reloaded_expr = _safe_eval_srepr(expr_srepr_str)
        inter_tex, ast_nodes = _build_interactive_latex(reloaded_expr, var, var_name, point_kind, point_sympy, side)
    except Exception:
        inter_tex, ast_nodes = lim_tex, []
    try:
        from .ast_cas import sympy_to_ast as _sympy_to_ast
        ast_tree = _sympy_to_ast(expr, id_prefix="n")
    except Exception:
        ast_tree = None
    return {
        "expr_srepr": expr_srepr_str,
        "ast": ast_tree,
        "origin_srepr": orig_str,
        "var_name": var_name,
        "point_kind": point_kind,
        "point_sympy": point_sympy,
        "side": side,
        "expr_latex": e_tex,
        "limit_latex": lim_tex,
        "interactive_latex": inter_tex,
        "ast_nodes": ast_nodes,
        "action_label": action_label,
        "note": note,
        "note_kind": note_kind,
        "form_badge": xray["form_badge"],
        "form_status": xray["form_status"],
        "form_summary": xray["form_summary"],
        "equiv_status": eq_status,
        "equiv_badge": eq_badge,
        "equiv_note": eq_note,
    }


def create_custom_sandbox_session(
    expr_raw: str,
    point_raw: str = "0",
    side_raw: str = "both",
    var_name: str = "x",
) -> dict[str, Any]:
    """Create a fresh Open Lab Sandbox session from ANY user-typed limit (supports 'expr @ point')."""
    e_txt = (expr_raw or "").strip()
    p_txt = (point_raw or "").strip()
    if "@" in e_txt and (not p_txt or p_txt == "0"):
        lhs, rhs = e_txt.split("@", 1)
        e_txt = lhs.strip()
        p_txt = rhs.strip()
    if not e_txt:
        raise ValueError("Enter a limit expression (e.g. (sin(3x)-tan(x))/x^3).")

    v_name = "n" if var_name == "n" else "x"
    p_clean = p_txt.replace("−", "-").replace("∞", "oo").replace("π", "pi").replace(" ", "").lower()
    side = side_raw if side_raw in ("both", "right", "left") else "both"
    if p_clean in ("+oo", "oo", "inf", "+inf"):
        pt_kind, pt_sym, side = "+oo", "+oo", "+oo"
    elif p_clean in ("-oo", "-inf"):
        pt_kind, pt_sym, side = "-oo", "-oo", "-oo"
    else:
        if p_clean.endswith("+"):
            side = "right"
            p_clean = p_clean[:-1]
        elif p_clean.endswith("-"):
            side = "left"
            p_clean = p_clean[:-1]
        pt_kind = "finite"
        pt_val = parse_user_expr(p_clean or "0", var_name=v_name)
        pt_sym = str(pt_val)

    expr = parse_user_expr(e_txt, var_name=v_name)
    state = make_state_dict(
        expr,
        var_name=v_name,
        point_kind=pt_kind,
        point_sympy=pt_sym,
        side=side,
        action_label="Custom Limit",
        note="Open Sandbox ready! Tap ANY term inside the limit to transform it, or use the atomic deck below.",
        note_kind="ok",
    )
    return {
        "seed": "CUSTOM",
        "technique": "custom",
        "difficulty": 0,
        "state": state,
        "expected_plan": [],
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
    s = str(e)
    s = re.sub(r"-1\*(\d)", r"-\1", s)
    s = re.sub(r"(?<!\d)(\d)\*(?=[A-Za-z(])", r"\1", s)
    s = re.sub(r"(?<![A-Za-z])([xnt])\*(?=[A-Za-z(])", r"\1", s)
    s = s.replace("**", "^").replace("sqrt(", "√(").replace("log(", "ln(").replace("E^", "e^")
    s = s.replace(" + -", " - ")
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
                if not isinstance(lv, (sp.AccumBounds, sp.Limit)) and lv.is_finite and lv.is_real and not lv.has(sp.oo, -sp.oo, sp.zoo, sp.nan, sp.I):
                    _add(lv, "limit of a term")
            except Exception:
                pass
    num, _ = sp.fraction(expr)
    if isinstance(num, sp.Add):
        for term in num.args[:3]:
            try:
                lv = _real_limit(term, var, pt, d if d in ("+", "-") else "+")
                if not isinstance(lv, (sp.AccumBounds, sp.Limit)) and lv.is_finite and lv.is_real and not lv.has(sp.oo, -sp.oo, sp.zoo, sp.nan, sp.I):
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
    if expr.has(sp.sin, sp.cos, sp.tan):
        opts.append({"id": "expand_trig", "label": "Expand angle addition / double angle (expand_trig)"})
    if expr.has(sp.cos):
        opts.append({"id": "one_minus_cos", "label": "1 − cos(u) → 2sin²(u/2)"})
        opts.append({"id": "pythag_cos2", "label": "cos²(u) → 1 − sin²(u)"})
    if expr.has(sp.sin):
        opts.append({"id": "pythag_sin2", "label": "sin²(u) → 1 − cos²(u)"})
        opts.append({"id": "trig_simp", "label": "Apply trig simplification (trigsimp)"})
    if expr.has(sp.log):
        opts.append({"id": "ln_expand", "label": "Expand log: ln(A·B) / ln(A/B) / ln(uᵏ)"})
        opts.append({"id": "ln_combine", "label": "Combine logs: ln(A) − ln(B) → ln(A/B)"})
    if expr.has(sp.exp):
        opts.append({"id": "exp_expand", "label": "Split exponents: eᵃ⁺ᵇ → eᵃ·eᵇ"})
        opts.append({"id": "exp_combine", "label": "Combine exponents: eᵃ·eᵇ → eᵃ⁺ᵇ"})
    opts.append({"id": "split_frac", "label": "Split fraction: (A + B)/C → A/C + B/C"})
    opts.append({"id": "pow_simp", "label": "Combine powers (powsimp / hidden bases 2²ⁿ = 4ⁿ)"})
    return opts[:10]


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


def _apply_atomic_rule(
    sub: sp.Expr,
    rule: str,
    var: sp.Symbol,
    pt_kind: str,
    pt_sym: str,
    side: str,
    raw_arg: str = "",
) -> tuple[sp.Expr, str, str, str]:
    """Apply a single surgical rule to a specific AST sub-expression.

    Returns (new_sub, label, note, note_kind).
    """
    if rule == "tan_sin_cos":
        ns = sub.replace(sp.tan, lambda u: sp.sin(u) / sp.cos(u))
        return ns, "tan → sin/cos", "Rewrote tan(u) as sin(u)/cos(u).", "ok"
    if rule == "expand_trig":
        ns = sp.expand_trig(_eval_clean(sub))
        chg = sp.srepr(ns) != sp.srepr(sub)
        return ns, "Expand Trig", ("Expanded angle-addition / double-angle formula." if chg else "No angle formula to expand here."), "ok" if chg else "warn"
    if rule == "one_minus_cos":
        u = _is_one_minus_cos(sub)
        if u is not None:
            ns = sp.Mul(sp.Integer(2), sp.Pow(sp.sin(u / 2), 2, evaluate=False), evaluate=False)
            return ns, "1−cos → 2sin²(u/2)", "Applied half-angle identity: 1 − cos(u) = 2sin²(u/2).", "ok"
        ns = sp.trigsimp(_eval_clean(sub).rewrite(sp.sin))
        return ns, "1−cos → 2sin²(u/2)", "Rewrote cosine via half-angle sine form.", "ok"
    if rule == "one_plus_cos":
        u = _is_one_plus_cos(sub)
        if u is not None:
            ns = sp.Mul(sp.Integer(2), sp.Pow(sp.cos(u / 2), 2, evaluate=False), evaluate=False)
            return ns, "1+cos → 2cos²(u/2)", "Applied half-angle identity: 1 + cos(u) = 2cos²(u/2).", "ok"
        return sub, "1+cos → 2cos²(u/2)", "Pattern is not 1 + cos(u).", "warn"
    if rule == "pythag_sin2":
        if isinstance(sub, sp.Pow) and sub.exp == 2 and isinstance(sub.base, sp.sin):
            u = sub.base.args[0]
            ns = sp.Add(sp.Integer(1), -sp.Pow(sp.cos(u), 2, evaluate=False), evaluate=False)
            return ns, "sin² → 1−cos²", "Applied Pythagorean identity: sin²(u) = 1 − cos²(u).", "ok"
        return sub, "sin² → 1−cos²", "Select a sin²(u) term first.", "warn"
    if rule == "pythag_cos2":
        if isinstance(sub, sp.Pow) and sub.exp == 2 and isinstance(sub.base, sp.cos):
            u = sub.base.args[0]
            ns = sp.Add(sp.Integer(1), -sp.Pow(sp.sin(u), 2, evaluate=False), evaluate=False)
            return ns, "cos² → 1−sin²", "Applied Pythagorean identity: cos²(u) = 1 − sin²(u).", "ok"
        return sub, "cos² → 1−sin²", "Select a cos²(u) term first.", "warn"
    if rule == "trig_simp_node":
        ns = sp.trigsimp(_eval_clean(sub))
        return ns, "Trig Simplify", "Simplified this trig part.", "info"
    if rule == "std_lim_node":
        info = _detect_std_lim_info(sub)
        if info is None:
            return sub, "Standard Lim", "Not a standard limit pattern (sin u/u, tan u/u, (1−cos u)/u², (eᵘ−1)/u, ln(1+u)/u).", "warn"
        lbl, u_expr, val = info
        pt, d = _sympy_point(pt_kind, pt_sym, side)
        try:
            u_lim = _real_limit(u_expr, var, pt, d if d in ("+", "-") else "+")
            is_zero = (u_lim == 0 or (hasattr(u_lim, "equals") and u_lim.equals(0)))
        except Exception:
            is_zero = False
        if not is_zero:
            return sub, lbl, f"TRAP! Argument u = {_plain_tex_short(u_expr)} does NOT tend to 0 here (limit is {_plain_val(u_lim) if 'u_lim' in locals() else '?'}). Use Squeeze instead!", "trap"
        return val, f"{lbl} ✓", f"Verified u → 0! Substituted standard limit {lbl}.", "ok"
    if rule == "abs_neg":
        if isinstance(sub, sp.Abs):
            ns = -sub.args[0]
        elif isinstance(sub, sp.Pow) and sub.exp == sp.Rational(1, 2) and isinstance(sub.base, sp.Pow) and sub.base.exp == 2:
            ns = -sub.base.base
        else:
            ns = sub.replace(sp.Abs(var), -var)
        ok = (pt_kind == "-oo")
        note = "Correct for x < 0: |u| = −u!" if ok else "WAIT: near x > 0 / +∞, |u| = +u, NOT −u!"
        return ns, "→ −u", note, "ok" if ok else "trap"
    if rule == "abs_pos":
        if isinstance(sub, sp.Abs):
            ns = sub.args[0]
        elif isinstance(sub, sp.Pow) and sub.exp == sp.Rational(1, 2) and isinstance(sub.base, sp.Pow) and sub.base.exp == 2:
            ns = sub.base.base
        else:
            ns = sub.replace(sp.Abs(var), var)
        ok = (pt_kind != "-oo")
        note = "Applied |u| = +u (valid for u ≥ 0)." if ok else "TRAP! At −∞, x < 0 so √(x²) = |x| = −x, NOT +x!"
        return ns, "→ +u", note, "ok" if ok else "trap"
    if rule == "ln_expand":
        ns = sp.expand_log(_eval_clean(sub), force=True)
        return ns, "Expand ln", "Expanded log rule on selected part.", "ok"
    if rule == "ln_combine":
        ns = sp.logcombine(_eval_clean(sub), force=True)
        return ns, "Combine ln", "Combined log rule on selected part.", "ok"
    if rule == "exp_expand":
        ns = sp.expand_power_exp(_eval_clean(sub))
        return ns, "Split exp", "Split exponential sum into product.", "ok"
    if rule == "exp_combine":
        ns = sp.powsimp(_eval_clean(sub), combine="exp")
        return ns, "Combine exp", "Combined exponents.", "ok"
    if rule == "pow_simp":
        ns = sp.powsimp(sp.expand_power_base(_eval_clean(sub)), force=True)
        return ns, "Rewrite Powers", "Unified powers/bases on selected part.", "ok"
    if rule == "factor_node":
        ns = sp.factor(_eval_clean(sub))
        return ns, "Factor", "Factored selected part.", "ok"
    if rule == "expand_node":
        ns = sp.expand(_eval_clean(sub))
        return ns, "Expand", "Expanded selected part.", "info"
    if rule == "common_denom_node":
        ns = sp.together(_eval_clean(sub))
        return ns, "Common Denom", "Combined fractions in selected part.", "ok"
    if rule == "cancel_node":
        ns, names = _structural_cancel(sub)
        if names:
            return ns, "Cancel", f"Cancelled {' · '.join(names)} inside selected part!", "ok"
        has_neg = any(isinstance(p.exp, (sp.Integer, sp.Rational)) and p.exp < 0 and p.base.has(var) for p in sub.atoms(sp.Pow))
        if has_neg:
            return sub, "Cancel", "No common factor left here.", "info"
        ns2 = sp.cancel(_eval_clean(sub))
        return ns2, "Cancel", "Cancelled common factor." if sp.srepr(ns2) != sp.srepr(sub) else "No common factor found.", "ok" if sp.srepr(ns2) != sp.srepr(sub) else "warn"
    if rule == "split_frac":
        n_p, d_p = sp.fraction(sub)
        if d_p != 1 and isinstance(n_p, sp.Add):
            ns = sp.Add(*[sp.Mul(t_i, sp.Pow(d_p, -1, evaluate=False), evaluate=False) for t_i in n_p.args], evaluate=False)
            return ns, "Split Fraction", "Split sum in numerator over denominator.", "ok"
        return sp.expand(_eval_clean(sub)), "Split Fraction", "Split expression into separate terms.", "info"
    if rule == "conj_2_node" and isinstance(sub, sp.Add) and len(sub.args) == 2:
        a, b = sub.args
        c_fac = a - b
        ns = sp.Mul(sp.expand(_eval_clean(sub * c_fac)), sp.Pow(c_fac, -1, evaluate=False), evaluate=False)
        return ns, "Conjugate²", f"Multiplied & divided selected term by {_plain_tex_short(c_fac)}!", "ok"
    if rule == "conj_n_node" and isinstance(sub, sp.Add) and len(sub.args) == 2:
        a, b = sub.args
        deg = 3
        for p_node in sub.atoms(sp.Pow):
            if isinstance(p_node.exp, sp.Rational) and p_node.exp.q >= 3:
                deg = int(p_node.exp.q)
                break
        if b.could_extract_minus_sign():
            u, v = a, -b
            c_fac = sum((u ** (deg - 1 - k)) * (v ** k) for k in range(deg))
        else:
            u, v = a, b
            c_fac = sum(((-1) ** k) * (u ** (deg - 1 - k)) * (v ** k) for k in range(deg))
        ns = sp.Mul(sp.expand(_eval_clean(sub * c_fac)), sp.Pow(c_fac, -1, evaluate=False), evaluate=False)
        return ns, f"Conj^{deg}", f"Applied order-{deg} conjugate on selected term!", "ok"
    # Universal atomic typed moves on the selected node
    if rule == "mul_div":
        e_mul = parse_user_expr(raw_arg, var_name="n" if var == N else ("t" if var == T else "x"))
        if e_mul == 0 or e_mul.has(sp.oo, -sp.oo, sp.zoo):
            raise ValueError("Cannot multiply/divide by zero or infinity")
        ns = sp.Mul(e_mul, sp.Mul(sub, sp.Pow(e_mul, -1, evaluate=False), evaluate=False), evaluate=False)
        return ns, f"×/÷ {_plain_tex_short(e_mul)}", f"Inserted {_plain_tex_short(e_mul)} · (part / {_plain_tex_short(e_mul)}) without collapsing!", "ok"
    if rule == "add_sub":
        e_add = parse_user_expr(raw_arg, var_name="n" if var == N else ("t" if var == T else "x"))
        if e_add == 0 or e_add.has(sp.oo, -sp.oo, sp.zoo):
            raise ValueError("Cannot add/subtract zero or infinity")
        ns = sp.Add(sub, -e_add, e_add, evaluate=False)
        return ns, f"±{_plain_tex_short(e_add)}", f"Added and subtracted {_plain_tex_short(e_add)} inside selected part!", "ok"
    if rule == "custom_factor":
        fac = parse_user_expr(raw_arg, var_name="n" if var == N else ("t" if var == T else "x"))
        if fac == 0 or fac.has(sp.oo, -sp.oo, sp.zoo):
            raise ValueError("Factor cannot be zero or infinite")
        expanded_sub = sp.expand(_eval_clean(sub))
        try:
            q, r = sp.div(expanded_sub, fac, var)
            if r == 0 and q != 0:
                return sp.Mul(fac, sp.factor(q) if q.is_polynomial(var) else q, evaluate=False), f"Pull {_plain_tex_short(fac)}", f"Cleanly factored out {_plain_tex_short(fac)}!", "ok"
        except Exception:
            pass
        quot = sp.Add(*[sp.simplify(t_i / fac) for t_i in sub.args], evaluate=False) if isinstance(sub, sp.Add) else sp.simplify(sub / fac)
        return sp.Mul(fac, quot, evaluate=False), f"Pull {_plain_tex_short(fac)}", f"Pulled out {_plain_tex_short(fac)} (forced).", "info"
    if rule == "replace":
        rep = parse_user_expr(raw_arg, var_name="n" if var == N else ("t" if var == T else "x"))
        return rep, f"→ {_plain_tex_short(rep)}", f"Replaced selected part with {_plain_tex_short(rep)}. Check equivalence badge!", "info"
    return sub, "No Change", "Rule not applicable to this node.", "warn"


def apply_sandbox_action(
    state: dict[str, Any],
    action: str,
    scope: str = "whole",
    option_id: str = "",
    option_payload: dict[str, Any] | None = None,
) -> dict[str, Any]:
    """Execute ANY student-chosen Sandbox move live via SymPy — propagating equivalence oracle!"""
    orig_srepr = str(state.get("origin_srepr") or state.get("expr_srepr") or "")
    res = _apply_sandbox_action_core(state, action, scope, option_id, option_payload)
    # Variable change legitimately shifts the coordinate system to t -> reset origin to new expr
    if action in ("subst", "custom_subst") and res.get("var_name") != state.get("var_name"):
        return res
    # Verified standard-limit substitution preserves the LIMIT (not pointwise equality at x != x0)
    if action == "node_action" and option_id == "std_lim_node" and res.get("note_kind") == "ok":
        res["origin_srepr"] = res["expr_srepr"]
        res["equiv_status"] = "ok"
        res["equiv_badge"] = "lim ✓"
        res["equiv_note"] = ""
        return res
    if orig_srepr and res.get("origin_srepr") != orig_srepr:
        new_expr = _safe_eval_srepr(res["expr_srepr"])
        var_name = str(res.get("var_name") or "x")
        var = _VAR_MAP.get(var_name, X)
        pt_kind = str(res.get("point_kind") or "finite")
        pt_sym = str(res.get("point_sympy") or "0")
        side = str(res.get("side") or "both")
        try:
            orig_expr = _safe_eval_srepr(orig_srepr)
            eq_status, eq_badge, eq_note = _check_equivalence(orig_expr, new_expr, var, var_name, pt_kind, pt_sym, side)
        except Exception:
            eq_status, eq_badge, eq_note = ("info", "≈ ?", "")
        res["origin_srepr"] = orig_srepr
        res["equiv_status"] = eq_status
        res["equiv_badge"] = eq_badge
        res["equiv_note"] = eq_note
        if eq_status == "bad" and eq_note:
            res["note"] = f"{res.get('note', '')}  |  {eq_note}".strip(" |")
            res["note_kind"] = "trap"
    return res


def _apply_sandbox_action_core(
    state: dict[str, Any],
    action: str,
    scope: str = "whole",
    option_id: str = "",
    option_payload: dict[str, Any] | None = None,
) -> dict[str, Any]:
    """Core transform dispatcher for all preset + Open Sandbox actions."""
    expr, var, var_name, pt_kind, pt_sym, side = _load_state_expr(state)
    payload = option_payload or {}
    opts_cache = get_sandbox_options(state)
    num, den = sp.fraction(expr)

    scope_word = {"num": "numerator", "den": "denominator", "whole": "expression"}.get(scope, "expression")

    # 0a) UNIVERSAL ATOMIC MOVE: MULTIPLY & DIVIDE BY ANY E (preserves E * (target / E)!)
    if action == "mul_div":
        raw_e = str(payload.get("expr") or "").strip()
        try:
            e_mul = parse_user_expr(raw_e, var_name=var_name)
            if e_mul == 0 or e_mul.has(sp.oo, -sp.oo, sp.zoo):
                raise ValueError("Cannot multiply/divide by zero or infinity")
        except Exception:
            return make_state_dict(
                expr, var_name, pt_kind, pt_sym, side,
                action_label="× / ÷ E",
                note=f"Could not parse '{raw_e}'. Try 3x, x^2, sqrt(x)+1, sin(x), or e^x.",
                note_kind="warn",
            )
        if den != 1 and scope == "num":
            new_expr = sp.Mul(
                sp.Mul(e_mul, num, evaluate=False),
                sp.Pow(sp.Mul(e_mul, den, evaluate=False), -1, evaluate=False),
                evaluate=False,
            )
        elif den != 1 and scope == "den":
            new_expr = sp.Mul(
                sp.Mul(num, e_mul, evaluate=False),
                sp.Pow(sp.Mul(den, e_mul, evaluate=False), -1, evaluate=False),
                evaluate=False,
            )
        elif den != 1:
            new_expr = sp.Mul(
                sp.Mul(e_mul, num, evaluate=False),
                sp.Pow(sp.Mul(e_mul, den, evaluate=False), -1, evaluate=False),
                evaluate=False,
            )
        else:
            new_expr = sp.Mul(e_mul, sp.Mul(expr, sp.Pow(e_mul, -1, evaluate=False), evaluate=False), evaluate=False)
        return make_state_dict(
            new_expr, var_name, pt_kind, pt_sym, side,
            action_label=f"×/÷ {_plain_tex_short(e_mul)}",
            note=f"Multiplied & divided by {_plain_tex_short(e_mul)} without auto-cancelling! Tap any factor to play.",
            note_kind="ok",
        )

    # 0b) UNIVERSAL ATOMIC MOVE: ADD & SUBTRACT ANY CUSTOM E (+E - E)
    if action == "add_sub":
        raw_e = str(payload.get("expr") or "").strip()
        try:
            e_add = parse_user_expr(raw_e, var_name=var_name)
            if e_add == 0 or e_add.has(sp.oo, -sp.oo, sp.zoo):
                raise ValueError("Cannot add/subtract zero or infinity")
        except Exception:
            return make_state_dict(
                expr, var_name, pt_kind, pt_sym, side,
                action_label="±E",
                note=f"Could not parse '{raw_e}'. Try 1, x, sin(x), sqrt(x), or e^x.",
                note_kind="warn",
            )
        if den != 1 and scope == "num":
            new_expr = sp.Mul(sp.Add(num, -e_add, e_add, evaluate=False), sp.Pow(den, -1, evaluate=False), evaluate=False)
        elif den != 1 and scope == "den":
            new_expr = sp.Mul(num, sp.Pow(sp.Add(den, -e_add, e_add, evaluate=False), -1, evaluate=False), evaluate=False)
        else:
            new_expr = sp.Add(expr, -e_add, e_add, evaluate=False)
        return make_state_dict(
            new_expr, var_name, pt_kind, pt_sym, side,
            action_label=f"±{_plain_tex_short(e_add)}",
            note=f"Inserted +{_plain_tex_short(e_add)} − {_plain_tex_short(e_add)} without changing value!",
            note_kind="ok",
        )

    # 0c) CUSTOM CHANGE OF VARIABLE (t = ANY expression g(x)!)
    if action == "custom_subst":
        raw_t = str(payload.get("expr") or "").strip()
        if raw_t.lower().startswith("t="):
            raw_t = raw_t[2:].strip()
        try:
            if var_name == "n":
                raise ValueError("Custom substitution applies to x/t limits.")
            g_expr = parse_user_expr(raw_t, var_name=var_name)
            if not g_expr.has(var):
                raise ValueError("Expression must contain the current variable")
            sols = sp.solve(sp.Eq(g_expr, T), var)
            if not sols:
                raise ValueError("Could not invert substitution")
            inv_expr = _eval_clean(sols[0])
            pt, d = _sympy_point(pt_kind, pt_sym, side)
            new_pt_val = _real_limit(g_expr, var, pt, d if d in ("+", "-") else "+")
            if isinstance(new_pt_val, sp.Limit) or new_pt_val.has(sp.nan, sp.I):
                raise ValueError("Could not compute new limit target")
            if new_pt_val == sp.oo:
                new_kind, new_sym, new_side = "+oo", "+oo", "+oo"
            elif new_pt_val == -sp.oo:
                new_kind, new_sym, new_side = "-oo", "-oo", "-oo"
            else:
                new_kind, new_sym = "finite", str(sp.simplify(new_pt_val))
                new_side = side if side in ("right", "left") else "both"
            new_expr = sp.simplify(_eval_clean(expr).subs(var, inv_expr))
            return make_state_dict(
                new_expr, "t", new_kind, new_sym, new_side,
                action_label=f"t = {_plain_tex_short(g_expr)}",
                note=f"Substituted {var_name} = {_plain_tex_short(inv_expr)} with t → {_point_latex(new_kind, new_sym, new_side)}!",
                note_kind="ok",
            )
        except Exception as exc:
            return make_state_dict(
                expr, var_name, pt_kind, pt_sym, side,
                action_label="Custom t",
                note=f"Could not apply t = '{raw_t}': {exc}",
                note_kind="warn",
            )

    # 0d) DIRECT TOUCH SURGICAL NODE ACTION (edits ONLY the tapped AST node!)
    if action == "node_action":
        raw_path = payload.get("path")
        rule = option_id or str(payload.get("rule") or "")
        raw_arg = str(payload.get("arg") or "").strip()
        try:
            if isinstance(raw_path, list) and all(isinstance(i, int) for i in raw_path):
                path_t = tuple(raw_path)
                target_sub = _node_at_path(expr, path_t)
                new_sub, lbl, n_txt, n_kind = _apply_atomic_rule(target_sub, rule, var, pt_kind, pt_sym, side, raw_arg)
                new_expr = _replace_at_path(expr, path_t, new_sub)
            else:
                new_expr, lbl, n_txt, n_kind = _apply_atomic_rule(expr, rule, var, pt_kind, pt_sym, side, raw_arg)
            return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label=lbl, note=n_txt, note_kind=n_kind)
        except Exception as exc:
            return make_state_dict(
                expr, var_name, pt_kind, pt_sym, side,
                action_label="Node Action",
                note=f"Could not apply '{rule}': {exc}",
                note_kind="warn",
            )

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
                fac = parse_user_expr(custom_raw, var_name=var_name)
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
        if option_id == "expand_trig":
            new_expr = sp.expand_trig(_eval_clean(expr))
            return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label="Expand Trig", note="Expanded angle-addition / double-angle formula.", note_kind="ok")
        if option_id == "pythag_sin2":
            new_expr = expr.replace(
                lambda e: isinstance(e, sp.Pow) and e.exp == 2 and isinstance(e.base, sp.sin),
                lambda e: sp.Add(sp.Integer(1), -sp.Pow(sp.cos(e.base.args[0]), 2, evaluate=False), evaluate=False),
            )
            return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label="sin² → 1−cos²", note="Replaced sin²(u) with 1 − cos²(u).", note_kind="ok")
        if option_id == "pythag_cos2":
            new_expr = expr.replace(
                lambda e: isinstance(e, sp.Pow) and e.exp == 2 and isinstance(e.base, sp.cos),
                lambda e: sp.Add(sp.Integer(1), -sp.Pow(sp.sin(e.base.args[0]), 2, evaluate=False), evaluate=False),
            )
            return make_state_dict(new_expr, var_name, pt_kind, pt_sym, side, action_label="cos² → 1−sin²", note="Replaced cos²(u) with 1 − sin²(u).", note_kind="ok")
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

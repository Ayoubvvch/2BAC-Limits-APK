package com.ayoub.baclimits.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicInteger

/**
 * Kotlin-owned, presentation-preserving immutable Math AST (Single Source of Truth for Lab).
 *
 * Hard Invariants:
 *  1. Signs belong strictly to SignedTerm inside Add — never Mul(-1, x) inside sums.
 *  2. Explicit Frac and Root — never Pow(x, -1) or Pow(x, 1/2).
 *  3. Explicit Group for user parentheses (Add never directly contains an ungrouped Add).
 *  4. Structural ID sharing across untouched subtrees + originIds lineage.
 *  5. Pure Kotlin KaTeX emission (<1ms, zero Python) with \mathbin{\htmlId{...}{±}} spacing!
 */

enum class Sign {
    PLUS, MINUS;

    fun flipped(): Sign = if (this == PLUS) MINUS else PLUS
}

enum class LimitDir { BOTH, PLUS, MINUS }

data class SignedTerm(
    val id: String,
    val sign: Sign,
    val expr: Expr
)

sealed interface Expr {
    val id: String
    val originIds: List<String>

    data class Num(override val id: String, val value: String, override val originIds: List<String> = emptyList()) : Expr
    data class Sym(override val id: String, val name: String, override val originIds: List<String> = emptyList()) : Expr
    data class Neg(override val id: String, val child: Expr, override val originIds: List<String> = emptyList()) : Expr
    data class Add(override val id: String, val terms: List<SignedTerm>, override val originIds: List<String> = emptyList()) : Expr
    data class Mul(override val id: String, val factors: List<Expr>, val implicit: Boolean = true, override val originIds: List<String> = emptyList()) : Expr
    data class Frac(override val id: String, val num: Expr, val den: Expr, override val originIds: List<String> = emptyList()) : Expr
    data class Pow(override val id: String, val base: Expr, val exp: Expr, override val originIds: List<String> = emptyList()) : Expr
    data class Root(override val id: String, val radicand: Expr, val index: Expr? = null, override val originIds: List<String> = emptyList()) : Expr
    data class Func(override val id: String, val name: String, val args: List<Expr>, override val originIds: List<String> = emptyList()) : Expr
    data class Group(override val id: String, val inner: Expr, override val originIds: List<String> = emptyList()) : Expr
}

data class LimitAstState(
    val variable: String,
    val target: Expr,
    val dir: LimitDir,
    val body: Expr,
    val domainGuards: List<String> = emptyList()
) {
    fun targetSympyString(): String = when (target) {
        is Expr.Sym -> target.name
        is Expr.Num -> target.value
        else -> target.toPlainText()
    }

    fun targetKaTeX(): String {
        val base = when (target) {
            is Expr.Sym -> when (target.name) {
                "+oo", "oo" -> "+\\infty"
                "-oo" -> "-\\infty"
                "pi" -> "\\pi"
                else -> target.name
            }
            else -> target.toCleanKaTeX()
        }
        return when {
            base.contains("infty") -> base
            dir == LimitDir.PLUS -> if (base.contains("\\")) "{$base}^+" else "$base^+"
            dir == LimitDir.MINUS -> if (base.contains("\\")) "{$base}^-" else "$base^-"
            else -> base
        }
    }

    fun toCleanLimitKaTeX(): String {
        val bodyTex = body.toCleanKaTeX()
        val wrapped = if (body is Expr.Add) "\\left($bodyTex\\right)" else bodyTex
        return "\\lim_{$variable \\to ${targetKaTeX()}} $wrapped"
    }

    fun toInteractiveLimitKaTeX(selectedIds: Set<String> = emptySet()): String {
        val bodyTex = body.toInteractiveKaTeX(depth = 0, selectedIds = selectedIds)
        val wrapped = if (body is Expr.Add) "\\left($bodyTex\\right)" else bodyTex
        return "\\lim_{$variable \\to ${targetKaTeX()}} $wrapped"
    }
}

data class OracleVerdict(
    val status: String, // POINTWISE_EXACT | LIMIT_ONLY_EQ | COORD_SUB | SIGN_TRAP | ILLEGAL_PARTIAL_LIMIT | WRONG_MOVE
    val badge: String,
    val counterexample: String = "",
    val note: String = ""
)

object AstIds {
    private val seq = AtomicInteger(100)
    fun next(prefix: String = "k"): String = "$prefix${seq.incrementAndGet()}"
}

// ==================== CLEAN HUMAN LABELS & KATEX EMITTER ====================

fun Expr.toPlainText(): String = when (this) {
    is Expr.Num -> value
    is Expr.Sym -> when (name) {
        "pi" -> "π"
        "+oo", "oo" -> "+∞"
        "-oo" -> "−∞"
        else -> name
    }
    is Expr.Neg -> "−${if (child is Expr.Add) "(${child.toPlainText()})" else child.toPlainText()}"
    is Expr.Add -> terms.mapIndexed { idx, t ->
        val txt = t.expr.toPlainText()
        when {
            idx == 0 && t.sign == Sign.MINUS -> "−$txt"
            idx == 0 -> txt
            t.sign == Sign.MINUS -> " − $txt"
            else -> " + $txt"
        }
    }.joinToString("")
    is Expr.Mul -> factors.joinToString(if (implicit) "" else "·") { f ->
        if (f is Expr.Add) "(${f.toPlainText()})" else f.toPlainText()
    }
    is Expr.Frac -> {
        val nTxt = if (num is Expr.Add) "(${num.toPlainText()})" else num.toPlainText()
        val dTxt = if (den is Expr.Add || den is Expr.Mul) "(${den.toPlainText()})" else den.toPlainText()
        "$nTxt / $dTxt"
    }
    is Expr.Pow -> {
        val bTxt = if (base is Expr.Add || base is Expr.Mul || base is Expr.Neg || base is Expr.Frac) "(${base.toPlainText()})" else base.toPlainText()
        "$bTxt^${if (exp is Expr.Num || exp is Expr.Sym) exp.toPlainText() else "(${exp.toPlainText()})"}"
    }
    is Expr.Root -> {
        if (index == null) "√(${radicand.toPlainText()})"
        else if (index is Expr.Num && index.value == "3") "∛(${radicand.toPlainText()})"
        else "${index.toPlainText()}√(${radicand.toPlainText()})"
    }
    is Expr.Func -> when (name) {
        "abs", "Abs" -> "|${args.joinToString(", ") { it.toPlainText() }}|"
        else -> "$name(${args.joinToString(", ") { it.toPlainText() }})"
    }
    is Expr.Group -> "(${inner.toPlainText()})"
}

fun Expr.toCleanKaTeX(): String = when (this) {
    is Expr.Num -> value
    is Expr.Sym -> when (name) {
        "pi" -> "\\pi"
        "+oo", "oo" -> "+\\infty"
        "-oo" -> "-\\infty"
        else -> name
    }
    is Expr.Neg -> {
        val inner = child.toCleanKaTeX()
        if (child is Expr.Add) "-\\left($inner\\right)" else "-$inner"
    }
    is Expr.Add -> terms.mapIndexed { idx, t ->
        val inner = t.expr.toCleanKaTeX()
        when {
            idx == 0 && t.sign == Sign.MINUS -> "-$inner"
            idx == 0 -> inner
            t.sign == Sign.MINUS -> " - $inner"
            else -> " + $inner"
        }
    }.joinToString("")
    is Expr.Mul -> {
        val parts = factors.mapIndexed { i, f ->
            val raw = f.toCleanKaTeX()
            val wrapped = if (f is Expr.Add) "\\left($raw\\right)" else raw
            if (i == 0) wrapped
            else if (!implicit || f is Expr.Num || (factors[i - 1] is Expr.Num && f is Expr.Pow && f.base is Expr.Num)) " \\cdot $wrapped"
            else " $wrapped"
        }
        parts.joinToString("")
    }
    is Expr.Frac -> "\\frac{${num.toCleanKaTeX()}}{${den.toCleanKaTeX()}}"
    is Expr.Pow -> {
        val b = base.toCleanKaTeX()
        val bw = if (base is Expr.Add || base is Expr.Mul || base is Expr.Neg || base is Expr.Frac) "\\left($b\\right)" else b
        "{$bw}^{${exp.toCleanKaTeX()}}"
    }
    is Expr.Root -> {
        if (index == null) "\\sqrt{${radicand.toCleanKaTeX()}}"
        else "\\sqrt[${index.toCleanKaTeX()}]{${radicand.toCleanKaTeX()}}"
    }
    is Expr.Func -> {
        val a = args.joinToString(", ") { it.toCleanKaTeX() }
        when (name) {
            "abs", "Abs" -> "\\left|$a\\right|"
            "sin" -> "\\sin\\left($a\\right)"
            "cos" -> "\\cos\\left($a\\right)"
            "tan" -> "\\tan\\left($a\\right)"
            "ln", "log" -> "\\ln\\left($a\\right)"
            else -> "\\operatorname{$name}\\left($a\\right)"
        }
    }
    is Expr.Group -> "\\left(${inner.toCleanKaTeX()}\\right)"
}

private fun wrapHtmlNode(id: String, kind: String, depth: Int, leaf: Boolean, inner: String, originIds: List<String> = emptyList()): String {
    val lf = if (leaf) "1" else "0"
    val origAttr = if (originIds.isNotEmpty()) ",origins=${originIds.joinToString("|")}" else ""
    return "\\htmlId{$id}{\\htmlClass{tap-node}{\\htmlData{kind=$kind,depth=$depth,leaf=$lf$origAttr}{$inner}}}"
}

private fun wrapFuncHead(parentId: String, depth: Int, cmdLatex: String): String {
    return "\\htmlId{hd_$parentId}{\\htmlClass{tap-head}{\\htmlData{kind=head,depth=$depth,leaf=1,target=$parentId}{$cmdLatex}}}"
}

fun Expr.toInteractiveKaTeX(depth: Int = 0, selectedIds: Set<String> = emptySet()): String = when (this) {
    is Expr.Num -> wrapHtmlNode(id, "num", depth, true, value, originIds)
    is Expr.Sym -> {
        val tex = when (name) {
            "pi" -> "\\pi"
            "+oo", "oo" -> "+\\infty"
            "-oo" -> "-\\infty"
            else -> name
        }
        wrapHtmlNode(id, "sym", depth, true, tex, originIds)
    }
    is Expr.Neg -> {
        val inner = child.toInteractiveKaTeX(depth + 1, selectedIds)
        val body = if (child is Expr.Add) "-\\left($inner\\right)" else "-$inner"
        wrapHtmlNode(id, "neg", depth, false, body, originIds)
    }
    is Expr.Add -> {
        val joined = terms.mapIndexed { idx, t ->
            val termTex = t.expr.toInteractiveKaTeX(depth + 1, selectedIds)
            val opTex = when {
                idx == 0 && t.sign == Sign.MINUS -> "\\mathbin{\\htmlId{op_${t.id}}{\\htmlData{kind=op,depth=${depth + 1},leaf=0}{-}}}"
                idx == 0 -> ""
                t.sign == Sign.MINUS -> "\\mathbin{\\htmlId{op_${t.id}}{\\htmlData{kind=op,depth=${depth + 1},leaf=0}{-}}}"
                else -> "\\mathbin{\\htmlId{op_${t.id}}{\\htmlData{kind=op,depth=${depth + 1},leaf=0}{+}}}"
            }
            "$opTex$termTex"
        }.joinToString("")
        wrapHtmlNode(id, "add", depth, false, joined, originIds)
    }
    is Expr.Mul -> {
        val joined = factors.mapIndexed { i, f ->
            val raw = f.toInteractiveKaTeX(depth + 1, selectedIds)
            val wrapped = if (f is Expr.Add) "\\left($raw\\right)" else raw
            if (i == 0) wrapped
            else if (!implicit || f is Expr.Num || (factors[i - 1] is Expr.Num && f is Expr.Pow && f.base is Expr.Num)) " \\cdot $wrapped"
            else " $wrapped"
        }.joinToString("")
        wrapHtmlNode(id, "mul", depth, false, joined, originIds)
    }
    is Expr.Frac -> {
        val nTex = num.toInteractiveKaTeX(depth + 1, selectedIds)
        val dTex = den.toInteractiveKaTeX(depth + 1, selectedIds)
        wrapHtmlNode(id, "frac", depth, false, "\\frac{$nTex}{$dTex}", originIds)
    }
    is Expr.Pow -> {
        val b = base.toInteractiveKaTeX(depth + 1, selectedIds)
        val bw = if (base is Expr.Add || base is Expr.Mul || base is Expr.Neg || base is Expr.Frac) "\\left($b\\right)" else b
        val e = exp.toInteractiveKaTeX(depth + 1, selectedIds)
        wrapHtmlNode(id, "pow", depth, false, "{$bw}^{$e}", originIds)
    }
    is Expr.Root -> {
        val rTex = radicand.toInteractiveKaTeX(depth + 1, selectedIds)
        val inner = if (index == null) "\\sqrt{$rTex}" else "\\sqrt[${index.toInteractiveKaTeX(depth + 1, selectedIds)}]{$rTex}"
        wrapHtmlNode(id, "root", depth, false, inner, originIds)
    }
    is Expr.Func -> {
        val aTex = args.joinToString(", ") { it.toInteractiveKaTeX(depth + 1, selectedIds) }
        val inner = when (name) {
            "abs", "Abs" -> "\\left|$aTex\\right|"
            "sin" -> "${wrapFuncHead(id, depth + 1, "\\sin")}\\left($aTex\\right)"
            "cos" -> "${wrapFuncHead(id, depth + 1, "\\cos")}\\left($aTex\\right)"
            "tan" -> "${wrapFuncHead(id, depth + 1, "\\tan")}\\left($aTex\\right)"
            "ln", "log" -> "${wrapFuncHead(id, depth + 1, "\\ln")}\\left($aTex\\right)"
            "exp" -> "${wrapFuncHead(id, depth + 1, "\\exp")}\\left($aTex\\right)"
            else -> "${wrapFuncHead(id, depth + 1, "\\operatorname{$name}")}\\left($aTex\\right)"
        }
        wrapHtmlNode(id, "func", depth, false, inner, originIds)
    }
    is Expr.Group -> {
        val inTex = inner.toInteractiveKaTeX(depth + 1, selectedIds)
        wrapHtmlNode(id, "group", depth, false, "\\left($inTex\\right)", originIds)
    }
}

// ==================== JSON SERIALIZATION (KOTLIN <-> PYTHON) ====================

object MathAstJson {
    fun toJson(e: Expr): JSONObject {
        val o = JSONObject()
        o.put("id", e.id)
        if (e.originIds.isNotEmpty()) {
            o.put("originIds", JSONArray(e.originIds))
        } else {
            o.put("originIds", JSONArray())
        }
        when (e) {
            is Expr.Num -> o.put("type", "Num").put("value", e.value)
            is Expr.Sym -> o.put("type", "Sym").put("name", e.name)
            is Expr.Neg -> o.put("type", "Neg").put("child", toJson(e.child))
            is Expr.Add -> {
                o.put("type", "Add")
                val arr = JSONArray()
                e.terms.forEach { st ->
                    arr.put(JSONObject().put("id", st.id).put("sign", st.sign.name).put("expr", toJson(st.expr)))
                }
                o.put("terms", arr)
            }
            is Expr.Mul -> {
                o.put("type", "Mul").put("implicit", e.implicit)
                val arr = JSONArray()
                e.factors.forEach { arr.put(toJson(it)) }
                o.put("factors", arr)
            }
            is Expr.Frac -> o.put("type", "Frac").put("num", toJson(e.num)).put("den", toJson(e.den))
            is Expr.Pow -> o.put("type", "Pow").put("base", toJson(e.base)).put("exp", toJson(e.exp))
            is Expr.Root -> {
                o.put("type", "Root").put("radicand", toJson(e.radicand))
                o.put("index", if (e.index == null) JSONObject.NULL else toJson(e.index))
            }
            is Expr.Func -> {
                o.put("type", "Func").put("name", e.name)
                val arr = JSONArray()
                e.args.forEach { arr.put(toJson(it)) }
                o.put("args", arr)
            }
            is Expr.Group -> o.put("type", "Group").put("inner", toJson(e.inner))
        }
        return o
    }

    fun fromJson(o: JSONObject): Expr {
        val id = o.optCleanString("id").ifBlank { AstIds.next("n") }
        val origins = LimitsJsonParser.parseStringList(o.optJSONArray("originIds"))
        return when (o.optCleanString("type")) {
            "Num" -> Expr.Num(id, o.optCleanString("value", "0"), origins)
            "Sym" -> Expr.Sym(id, o.optCleanString("name", "x"), origins)
            "Neg" -> Expr.Neg(id, fromJson(o.getJSONObject("child")), origins)
            "Add" -> {
                val arr = o.optJSONArray("terms") ?: JSONArray()
                val terms = mutableListOf<SignedTerm>()
                for (i in 0 until arr.length()) {
                    val to = arr.optJSONObject(i) ?: continue
                    val sign = if (to.optCleanString("sign") == "MINUS") Sign.MINUS else Sign.PLUS
                    terms.add(SignedTerm(to.optCleanString("id").ifBlank { AstIds.next("t") }, sign, fromJson(to.getJSONObject("expr"))))
                }
                Expr.Add(id, terms, origins)
            }
            "Mul" -> {
                val arr = o.optJSONArray("factors") ?: JSONArray()
                val facs = mutableListOf<Expr>()
                for (i in 0 until arr.length()) {
                    val fo = arr.optJSONObject(i) ?: continue
                    facs.add(fromJson(fo))
                }
                Expr.Mul(id, facs, o.optBoolean("implicit", true), origins)
            }
            "Frac" -> Expr.Frac(id, fromJson(o.getJSONObject("num")), fromJson(o.getJSONObject("den")), origins)
            "Pow" -> Expr.Pow(id, fromJson(o.getJSONObject("base")), fromJson(o.getJSONObject("exp")), origins)
            "Root" -> {
                val idx = if (o.has("index") && !o.isNull("index")) fromJson(o.getJSONObject("index")) else null
                Expr.Root(id, fromJson(o.getJSONObject("radicand")), idx, origins)
            }
            "Func" -> {
                val arr = o.optJSONArray("args") ?: JSONArray()
                val args = mutableListOf<Expr>()
                for (i in 0 until arr.length()) {
                    val ao = arr.optJSONObject(i) ?: continue
                    args.add(fromJson(ao))
                }
                Expr.Func(id, o.optCleanString("name", "sin"), args, origins)
            }
            "Group" -> Expr.Group(id, fromJson(o.getJSONObject("inner")), origins)
            else -> Expr.Sym(id, "x", origins)
        }
    }
}

// ==================== PURE KOTLIN STRUCTURAL OPERATIONS (<1 ms, ZERO PYTHON) ====================

data class BreadcrumbItem(val id: String, val label: String, val expr: Expr)

object MathAstOps {

    fun findById(root: Expr, targetId: String): Expr? {
        if (root.id == targetId) return root
        return when (root) {
            is Expr.Neg -> findById(root.child, targetId)
            is Expr.Add -> root.terms.firstNotNullOfOrNull { findById(it.expr, targetId) }
            is Expr.Mul -> root.factors.firstNotNullOfOrNull { findById(it, targetId) }
            is Expr.Frac -> findById(root.num, targetId) ?: findById(root.den, targetId)
            is Expr.Pow -> findById(root.base, targetId) ?: findById(root.exp, targetId)
            is Expr.Root -> findById(root.radicand, targetId) ?: root.index?.let { findById(it, targetId) }
            is Expr.Func -> root.args.firstNotNullOfOrNull { findById(it, targetId) }
            is Expr.Group -> findById(root.inner, targetId)
            else -> null
        }
    }

    /** Returns breadcrumb chain from leaf/target UP to root? No — Root -> ... -> Parent -> Target! */
    fun breadcrumbsTo(root: Expr, targetId: String): List<BreadcrumbItem> {
        val acc = mutableListOf<BreadcrumbItem>()
        fun dfs(node: Expr, roleLabel: String? = null): Boolean {
            val lbl = roleLabel ?: shortChipLabel(node)
            acc.add(BreadcrumbItem(node.id, lbl, node))
            if (node.id == targetId) return true
            val found = when (node) {
                is Expr.Neg -> dfs(node.child)
                is Expr.Add -> node.terms.any { dfs(it.expr) }
                is Expr.Mul -> node.factors.any { dfs(it) }
                is Expr.Frac -> dfs(node.num, "Num") || dfs(node.den, "Den")
                is Expr.Pow -> dfs(node.base, "Base") || dfs(node.exp, "Exp")
                is Expr.Root -> dfs(node.radicand) || (node.index != null && dfs(node.index, "Idx"))
                is Expr.Func -> node.args.any { dfs(it) }
                is Expr.Group -> dfs(node.inner)
                else -> false
            }
            if (!found) acc.removeAt(acc.lastIndex)
            return found
        }
        dfs(root, if (root is Expr.Frac) "Frac" else null)
        return acc
    }

    private fun shortChipLabel(e: Expr): String {
        val full = e.toPlainText()
        return if (full.length <= 14) full else when (e) {
            is Expr.Frac -> "Frac"
            is Expr.Add -> "Sum"
            is Expr.Mul -> "Prod"
            is Expr.Root -> "√..."
            is Expr.Func -> "${e.name}(…)"
            is Expr.Group -> "(…)"
            else -> full.take(12) + "…"
        }
    }

    fun findParent(root: Expr, targetId: String): Expr? {
        val chain = breadcrumbsTo(root, targetId)
        return if (chain.size >= 2) chain[chain.size - 2].expr else null
    }

    fun replaceById(root: Expr, targetId: String, replacement: Expr): Expr {
        if (root.id == targetId) return replacement
        return when (root) {
            is Expr.Neg -> {
                val nc = replaceById(root.child, targetId, replacement)
                if (nc === root.child) root else root.copy(child = nc)
            }
            is Expr.Add -> {
                var changed = false
                val nt = root.terms.map { st ->
                    val ne = replaceById(st.expr, targetId, replacement)
                    if (ne !== st.expr) { changed = true; st.copy(expr = ne) } else st
                }
                if (!changed) root else root.copy(terms = nt)
            }
            is Expr.Mul -> {
                var changed = false
                val nf = root.factors.map { f ->
                    val ne = replaceById(f, targetId, replacement)
                    if (ne !== f) { changed = true; ne } else f
                }
                if (!changed) root else root.copy(factors = nf)
            }
            is Expr.Frac -> {
                val nn = replaceById(root.num, targetId, replacement)
                val nd = replaceById(root.den, targetId, replacement)
                if (nn === root.num && nd === root.den) root else root.copy(num = nn, den = nd)
            }
            is Expr.Pow -> {
                val nb = replaceById(root.base, targetId, replacement)
                val ne = replaceById(root.exp, targetId, replacement)
                if (nb === root.base && ne === root.exp) root else root.copy(base = nb, exp = ne)
            }
            is Expr.Root -> {
                val nr = replaceById(root.radicand, targetId, replacement)
                val ni = root.index?.let { replaceById(it, targetId, replacement) }
                if (nr === root.radicand && ni === root.index) root else root.copy(radicand = nr, index = ni)
            }
            is Expr.Func -> {
                var changed = false
                val na = root.args.map { a ->
                    val ne = replaceById(a, targetId, replacement)
                    if (ne !== a) { changed = true; ne } else a
                }
                if (!changed) root else root.copy(args = na)
            }
            is Expr.Group -> {
                val ni = replaceById(root.inner, targetId, replacement)
                if (ni === root.inner) root else root.copy(inner = ni)
            }
            else -> root
        }
    }

    /** Move a SignedTerm left or right inside its enclosing Add (carries its sign automatically!). */
    fun commuteSibling(root: Expr, targetId: String, delta: Int): Expr? {
        val parent = findParent(root, targetId) ?: return null
        if (parent is Expr.Add) {
            val idx = parent.terms.indexOfFirst { it.expr.id == targetId }
            if (idx == -1) return null
            val dest = (idx + delta).coerceIn(0, parent.terms.lastIndex)
            if (dest == idx) return null
            val mut = parent.terms.toMutableList()
            val item = mut.removeAt(idx)
            mut.add(dest, item)
            return replaceById(root, parent.id, parent.copy(terms = mut))
        }
        if (parent is Expr.Mul) {
            val idx = parent.factors.indexOfFirst { it.id == targetId }
            if (idx == -1) return null
            val dest = (idx + delta).coerceIn(0, parent.factors.lastIndex)
            if (dest == idx) return null
            val mut = parent.factors.toMutableList()
            val item = mut.removeAt(idx)
            mut.add(dest, item)
            return replaceById(root, parent.id, parent.copy(factors = mut))
        }
        return null
    }

    /**
     * Explicit GROUP sign rule:
     * If selected terms start with Sign.MINUS (e.g. -cos(x) - 1 inside sin(x) - cos(x) - 1),
     * pull Sign.MINUS outside the Group and FLIP every inner sign -> sin(x) - (cos(x) + 1)!
     */
    fun groupSelectedTerms(root: Expr, selectedExprIds: List<String>): Expr? {
        if (selectedExprIds.size < 2) return null
        val firstParent = findParent(root, selectedExprIds.first()) as? Expr.Add ?: return null
        val idSet = selectedExprIds.toSet()
        val chosen = firstParent.terms.filter { it.expr.id in idSet }
        if (chosen.size < 2) return null
        val insertIdx = firstParent.terms.indexOfFirst { it.expr.id in idSet }
        val remaining = firstParent.terms.filter { it.expr.id !in idSet }.toMutableList()
        val leadSign = chosen.first().sign
        val innerTerms = if (leadSign == Sign.MINUS) {
            chosen.map { st -> st.copy(sign = st.sign.flipped()) }
        } else {
            chosen
        }
        val groupNode = Expr.Group(
            id = AstIds.next("grp"),
            inner = Expr.Add(id = AstIds.next("add"), terms = innerTerms, originIds = chosen.map { it.expr.id }),
            originIds = chosen.map { it.expr.id }
        )
        val clampedIdx = insertIdx.coerceIn(0, remaining.size)
        remaining.add(clampedIdx, SignedTerm(AstIds.next("t"), leadSign, groupNode))
        val newAdd = firstParent.copy(terms = remaining)
        return replaceById(root, firstParent.id, if (newAdd.terms.size == 1 && newAdd.terms[0].sign == Sign.PLUS) newAdd.terms[0].expr else newAdd)
    }

    fun ungroup(root: Expr, groupId: String): Expr? {
        val node = findById(root, groupId) as? Expr.Group ?: return null
        val parent = findParent(root, groupId)
        if (parent is Expr.Add && node.inner is Expr.Add) {
            val idx = parent.terms.indexOfFirst { it.expr.id == groupId }
            if (idx == -1) return null
            val outerSign = parent.terms[idx].sign
            val unpacked = if (outerSign == Sign.MINUS) {
                node.inner.terms.map { it.copy(sign = it.sign.flipped()) }
            } else node.inner.terms
            val mut = parent.terms.toMutableList()
            mut.removeAt(idx)
            mut.addAll(idx, unpacked)
            return replaceById(root, parent.id, parent.copy(terms = mut))
        }
        return replaceById(root, groupId, node.inner)
    }

    /** Split (A ± B) / C -> A/C ± B/C preserving every SignedTerm sign accurately! */
    fun splitFraction(root: Expr, fracId: String): Expr? {
        val frac = findById(root, fracId) as? Expr.Frac ?: return null
        val numAdd = (if (frac.num is Expr.Group) frac.num.inner else frac.num) as? Expr.Add ?: return null
        val newTerms = numAdd.terms.map { st ->
            SignedTerm(
                id = AstIds.next("t"),
                sign = st.sign,
                expr = Expr.Frac(
                    id = AstIds.next("fr"),
                    num = st.expr,
                    den = frac.den.copyWithFreshIds("d"),
                    originIds = listOf(frac.id, st.expr.id)
                )
            )
        }
        return replaceById(root, fracId, Expr.Add(AstIds.next("add"), newTerms, originIds = listOf(fracId)))
    }

    /** Pure Kotlin × E/E without SymPy auto-cancelling! */
    fun mulOne(root: Expr, targetId: String, factorE: Expr): Expr {
        val target = findById(root, targetId) ?: return root
        val res = if (target is Expr.Frac) {
            Expr.Frac(
                id = AstIds.next("fr"),
                num = Expr.Mul(AstIds.next("m"), listOf(factorE.copyWithFreshIds("e"), target.num), implicit = true),
                den = Expr.Mul(AstIds.next("m"), listOf(factorE.copyWithFreshIds("e"), target.den), implicit = true),
                originIds = listOf(targetId)
            )
        } else {
            Expr.Mul(
                id = AstIds.next("m"),
                factors = listOf(
                    factorE.copyWithFreshIds("e"),
                    Expr.Frac(AstIds.next("fr"), target, factorE.copyWithFreshIds("ed"), originIds = listOf(targetId))
                ),
                implicit = true,
                originIds = listOf(targetId)
            )
        }
        return replaceById(root, targetId, res)
    }

    /** Pure Kotlin +E − E without collapsing! */
    fun addZero(root: Expr, targetId: String, termE: Expr): Expr {
        val target = findById(root, targetId) ?: return root
        val terms = if (target is Expr.Add) {
            target.terms + listOf(
                SignedTerm(AstIds.next("t"), Sign.PLUS, termE.copyWithFreshIds("p")),
                SignedTerm(AstIds.next("t"), Sign.MINUS, termE.copyWithFreshIds("m"))
            )
        } else {
            listOf(
                SignedTerm(AstIds.next("t"), Sign.PLUS, target),
                SignedTerm(AstIds.next("t"), Sign.PLUS, termE.copyWithFreshIds("p")),
                SignedTerm(AstIds.next("t"), Sign.MINUS, termE.copyWithFreshIds("m"))
            )
        }
        return replaceById(root, targetId, Expr.Add(AstIds.next("add"), terms, originIds = listOf(targetId)))
    }

    /** Pair-cancel matching factors across a Frac bar (pure Kotlin!). */
    fun cancelAcrossFrac(root: Expr, idA: String, idB: String): Pair<Expr, String>? {
        // Locate common enclosing Frac
        val chainA = breadcrumbsTo(root, idA)
        val chainB = breadcrumbsTo(root, idB)
        var frac: Expr.Frac? = null
        val minLen = minOf(chainA.size, chainB.size)
        for (i in 0 until minLen) {
            if (chainA[i].id == chainB[i].id && chainA[i].expr is Expr.Frac) {
                frac = chainA[i].expr as Expr.Frac
            }
        }
        frac ?: return null
        val inNumA = findById(frac.num, idA) != null
        val inDenB = findById(frac.den, idB) != null
        val inDenA = findById(frac.den, idA) != null
        val inNumB = findById(frac.num, idB) != null
        val (numTargetId, denTargetId) = when {
            inNumA && inDenB -> idA to idB
            inDenA && inNumB -> idB to idA
            else -> return null
        }
        val numExpr = findById(frac.num, numTargetId) ?: return null
        val denExpr = findById(frac.den, denTargetId) ?: return null
        val matchKey = numExpr.toCleanKaTeX()
        if (matchKey != denExpr.toCleanKaTeX()) {
            // Also allow reducing matching bases with integer exponents (e.g. x^3 vs x)
            val nb = if (numExpr is Expr.Pow && numExpr.exp is Expr.Num) numExpr.base to (numExpr.exp.value.toIntOrNull() ?: 1) else numExpr to 1
            val db = if (denExpr is Expr.Pow && denExpr.exp is Expr.Num) denExpr.base to (denExpr.exp.value.toIntOrNull() ?: 1) else denExpr to 1
            if (nb.first.toCleanKaTeX() != db.first.toCleanKaTeX()) return null
            val common = minOf(nb.second, db.second)
            val remN = nb.second - common
            val remD = db.second - common
            val newN = removeOrReplaceFactor(frac.num, numTargetId, if (remN == 0) null else if (remN == 1) nb.first else Expr.Pow(AstIds.next("p"), nb.first, Expr.Num(AstIds.next("n"), remN.toString())))
            val newD = removeOrReplaceFactor(frac.den, denTargetId, if (remD == 0) null else if (remD == 1) db.first else Expr.Pow(AstIds.next("p"), db.first, Expr.Num(AstIds.next("n"), remD.toString())))
            val collapsed = if (newD is Expr.Num && newD.value == "1") newN else Expr.Frac(AstIds.next("fr"), newN, newD, listOf(frac.id))
            return replaceById(root, frac.id, collapsed) to "${nb.first.toPlainText()}≠0"
        }
        val newN = removeOrReplaceFactor(frac.num, numTargetId, null)
        val newD = removeOrReplaceFactor(frac.den, denTargetId, null)
        val collapsed = if (newD is Expr.Num && newD.value == "1") newN else Expr.Frac(AstIds.next("fr"), newN, newD, listOf(frac.id))
        return replaceById(root, frac.id, collapsed) to "${numExpr.toPlainText()}≠0"
    }

    private fun removeOrReplaceFactor(side: Expr, targetId: String, repl: Expr?): Expr {
        if (side.id == targetId) return repl ?: Expr.Num(AstIds.next("n"), "1")
        if (side is Expr.Mul) {
            val out = mutableListOf<Expr>()
            side.factors.forEach { f ->
                if (f.id == targetId) {
                    if (repl != null) out.add(repl)
                } else {
                    out.add(removeOrReplaceFactor(f, targetId, repl))
                }
            }
            return when (out.size) {
                0 -> Expr.Num(AstIds.next("n"), "1")
                1 -> out[0]
                else -> side.copy(factors = out)
            }
        }
        return side
    }

    fun availableNodeActions(root: Expr, node: Expr): List<String> {
        val parent = findParent(root, node.id)
        val acts = mutableListOf<String>()
        if (parent is Expr.Add || parent is Expr.Mul) {
            acts.add("commute_left")
            acts.add("commute_right")
        }
        if (node is Expr.Frac) {
            acts.add("cancel")
            val nInner = if (node.num is Expr.Group) node.num.inner else node.num
            if (nInner is Expr.Add) acts.add("split_frac")
            if (isStdLimCandidate(node)) acts.add("std_lim")
        }
        if (node is Expr.Group) acts.add("ungroup")
        if (node is Expr.Func) {
            when (node.name) {
                "tan" -> acts.add("tan_sin_cos")
                "sin", "cos" -> acts.add("expand_trig")
                "ln", "log" -> { acts.add("ln_expand"); acts.add("ln_combine") }
                "abs", "Abs" -> { acts.add("abs_neg"); acts.add("abs_pos") }
            }
            acts.add("trig_simp")
        }
        if (node is Expr.Add) {
            acts.add("factor")
            acts.add("common_denom")
            if (node.terms.size == 2 && node.toPlainText().contains("√")) {
                acts.add("conj_2")
                if (node.toPlainText().contains("∛")) acts.add("conj_n")
            }
            if (node.terms.size == 2 && node.terms.any { it.expr is Expr.Func && it.expr.name == "cos" }) {
                acts.add("one_minus_cos")
                acts.add("one_plus_cos")
            }
        }
        if (node is Expr.Pow) {
            if (node.base is Expr.Func && node.base.name == "sin" && node.exp is Expr.Num && node.exp.value == "2") acts.add("pythag_sin2")
            if (node.base is Expr.Func && node.base.name == "cos" && node.exp is Expr.Num && node.exp.value == "2") acts.add("pythag_cos2")
            if (node.base is Expr.Sym && node.base.name == "e") { acts.add("exp_expand"); acts.add("exp_combine") }
            acts.add("pow_simp")
        }
        if (node is Expr.Root && node.radicand is Expr.Pow) {
            acts.add("abs_neg")
            acts.add("abs_pos")
        }
        if (node is Expr.Mul) acts.add("expand")
        acts.addAll(listOf("mul_one", "add_zero", "custom_factor", "replace"))
        return acts.distinct()
    }

    private fun isStdLimCandidate(frac: Expr.Frac): Boolean {
        val n = frac.num
        val d = frac.den
        if (n is Expr.Func && n.name in setOf("sin", "tan")) return true
        if (d is Expr.Func && d.name in setOf("sin", "tan")) return true
        if (n is Expr.Add && n.toPlainText().contains("cos")) return true
        if (n is Expr.Add && n.toPlainText().contains("e^")) return true
        if (n is Expr.Func && n.name == "ln") return true
        return false
    }
}

fun Expr.copyWithFreshIds(prefix: String = "c"): Expr = when (this) {
    is Expr.Num -> copy(id = AstIds.next(prefix))
    is Expr.Sym -> copy(id = AstIds.next(prefix))
    is Expr.Neg -> copy(id = AstIds.next(prefix), child = child.copyWithFreshIds(prefix))
    is Expr.Add -> copy(id = AstIds.next(prefix), terms = terms.map { SignedTerm(AstIds.next("t"), it.sign, it.expr.copyWithFreshIds(prefix)) })
    is Expr.Mul -> copy(id = AstIds.next(prefix), factors = factors.map { it.copyWithFreshIds(prefix) })
    is Expr.Frac -> copy(id = AstIds.next(prefix), num = num.copyWithFreshIds(prefix), den = den.copyWithFreshIds(prefix))
    is Expr.Pow -> copy(id = AstIds.next(prefix), base = base.copyWithFreshIds(prefix), exp = exp.copyWithFreshIds(prefix))
    is Expr.Root -> copy(id = AstIds.next(prefix), radicand = radicand.copyWithFreshIds(prefix), index = index?.copyWithFreshIds(prefix))
    is Expr.Func -> copy(id = AstIds.next(prefix), args = args.map { it.copyWithFreshIds(prefix) })
    is Expr.Group -> copy(id = AstIds.next(prefix), inner = inner.copyWithFreshIds(prefix))
}

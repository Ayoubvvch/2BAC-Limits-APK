package com.ayoub.baclimits.data

import org.json.JSONObject

/**
 * Pure-Kotlin physical drag engine for Milestone 2 (zero Chaquopy calls during drag!).
 *
 * Supports all 7 tactile sculpting moves:
 *   1. COMMUTE (drag term/factor across siblings, carrying sign!)
 *   2. CANCEL / REDUCE (drag numerator factor onto denominator factor or vice versa)
 *   3. FACTOR / FORCED_FACTOR (drag factor/term onto sibling term inside Add)
 *   4. DISTRIBUTE (drag factor outside Group(Add) into Group/inner term)
 *   5. SPLIT_FRAC (drag numerator term onto Frac bar)
 *   6. MERGE_FRAC (drag Frac term onto sibling Frac with matching denominator)
 *   7. ROOT_EXTRACT (drag factor inside Root out onto Root — enforces |x| for even roots!)
 */

data class DragDropTarget(
    val targetId: String,
    val action: String,
    val previewLatex: String,
    val badge: String,
    val resultExpr: Expr,
    val guard: String? = null
)

object MathAstDrag {

    /** Compute all legal drop targets for dragId in <3ms (100% pure Kotlin). */
    fun computeDropTargets(root: Expr, dragId: String): List<DragDropTarget> {
        val dragged = MathAstOps.findById(root, dragId) ?: return emptyList()
        val chain = MathAstOps.breadcrumbsTo(root, dragId)
        val parent = if (chain.size >= 2) chain[chain.size - 2].expr else null
        val out = linkedMapOf<String, DragDropTarget>()

        fun put(t: DragDropTarget) {
            if (t.targetId != dragId && t.targetId !in out) {
                out[t.targetId] = t
            }
        }

        // 1) COMMUTE + 3) FACTOR / FORCED_FACTOR + 6) MERGE_FRAC inside enclosing Add
        if (parent is Expr.Add) {
            val fromIdx = parent.terms.indexOfFirst { it.expr.id == dragId }
            if (fromIdx != -1) {
                parent.terms.forEachIndexed { toIdx, sib ->
                    if (toIdx == fromIdx) return@forEachIndexed
                    // 6) MERGE_FRAC if both are fractions with matching denominator
                    val dFrac = dragged as? Expr.Frac
                    val sFrac = sib.expr as? Expr.Frac
                    if (dFrac != null && sFrac != null && dFrac.den.toCleanKaTeX() == sFrac.den.toCleanKaTeX()) {
                        mergeFractions(root, parent, fromIdx, toIdx)?.let { merged ->
                            put(
                                DragDropTarget(
                                    targetId = sib.expr.id,
                                    action = "MERGE_FRAC",
                                    previewLatex = previewOf(merged, parent.id),
                                    badge = "Merge Frac",
                                    resultExpr = merged
                                )
                            )
                        }
                        return@forEachIndexed
                    }
                    // 1) COMMUTE sibling terms (default horizontal drag)
                    val mut = parent.terms.toMutableList()
                    val moving = mut.removeAt(fromIdx)
                    mut.add(toIdx, moving)
                    val commuted = MathAstOps.replaceById(root, parent.id, parent.copy(terms = mut))
                    put(
                        DragDropTarget(
                            targetId = sib.expr.id,
                            action = "COMMUTE",
                            previewLatex = previewOf(commuted, parent.id),
                            badge = "Move ${if (toIdx < fromIdx) "←" else "→"}",
                            resultExpr = commuted
                        )
                    )
                }
            }
        }

        // 3) FACTOR / FORCED_FACTOR: dragging a factor/leaf inside a term of Add onto another term
        val enclosingAddPair = findEnclosingAddTerm(chain)
        if (enclosingAddPair != null) {
            val (addNode, myTermIdx) = enclosingAddPair
            if (dragged !is Expr.Add && !(dragged is Expr.Num && dragged.value == "1")) {
                addNode.terms.forEachIndexed { otherIdx, sib ->
                    if (otherIdx == myTermIdx) return@forEachIndexed
                    if (sib.expr.id in out) return@forEachIndexed
                    factorOutOfAdd(root, addNode, dragged)?.let { (factored, isForced) ->
                        put(
                            DragDropTarget(
                                targetId = sib.expr.id,
                                action = if (isForced) "FORCED_FACTOR" else "FACTOR",
                                previewLatex = previewOf(factored, addNode.id),
                                badge = if (isForced) "Forced Factor ${dragged.toPlainText()}" else "Factor out ${dragged.toPlainText()}",
                                resultExpr = factored,
                                guard = if (isForced && containsVar(dragged)) "${dragged.toPlainText()}≠0" else null
                            )
                        )
                    }
                }
            }
        }

        // 4) DISTRIBUTE + 1) COMMUTE inside Mul
        if (parent is Expr.Mul) {
            val fromIdx = parent.factors.indexOfFirst { it.id == dragId }
            if (fromIdx != -1) {
                parent.factors.forEachIndexed { toIdx, sib ->
                    if (toIdx == fromIdx) return@forEachIndexed
                    val innerAdd = (if (sib is Expr.Group) sib.inner else sib) as? Expr.Add
                    if (innerAdd != null && dragged !is Expr.Add) {
                        distributeFactorIntoAdd(root, parent, fromIdx, toIdx)?.let { dist ->
                            put(
                                DragDropTarget(
                                    targetId = sib.id,
                                    action = "DISTRIBUTE",
                                    previewLatex = previewOf(dist, parent.id),
                                    badge = "Distribute ${dragged.toPlainText()}",
                                    resultExpr = dist
                                )
                            )
                        }
                    } else {
                        val mut = parent.factors.toMutableList()
                        val mv = mut.removeAt(fromIdx)
                        mut.add(toIdx, mv)
                        val comm = MathAstOps.replaceById(root, parent.id, parent.copy(factors = mut))
                        put(
                            DragDropTarget(
                                targetId = sib.id,
                                action = "COMMUTE",
                                previewLatex = previewOf(comm, parent.id),
                                badge = "Swap",
                                resultExpr = comm
                            )
                        )
                    }
                }
            }
        }

        // 2) CANCEL / REDUCE across any enclosing Frac bar
        chain.filter { it.expr is Expr.Frac }.forEach { fracItem ->
            val frac = fracItem.expr as Expr.Frac
            val inNum = MathAstOps.findById(frac.num, dragId) != null
            val inDen = MathAstOps.findById(frac.den, dragId) != null
            val otherSide = when {
                inNum -> frac.den
                inDen -> frac.num
                else -> null
            }
            if (otherSide != null) {
                collectFactorCandidates(otherSide).forEach { cand ->
                    MathAstOps.cancelAcrossFrac(root, dragId, cand.id)?.let { (cancelled, guard) ->
                        put(
                            DragDropTarget(
                                targetId = cand.id,
                                action = "CANCEL",
                                previewLatex = previewOf(cancelled, frac.id),
                                badge = "Cancel ${baseLabel(dragged, cand)} ($guard)",
                                resultExpr = cancelled,
                                guard = guard
                            )
                        )
                    }
                }
            }
        }

        // 5) SPLIT_FRAC: dragging a term in Frac.num down onto Frac bar
        chain.forEachIndexed { idx, item ->
            val frac = item.expr as? Expr.Frac ?: return@forEachIndexed
            val numAdd = (if (frac.num is Expr.Group) frac.num.inner else frac.num) as? Expr.Add ?: return@forEachIndexed
            val isInNumAdd = numAdd.terms.any { it.expr.id == dragId || MathAstOps.findById(it.expr, dragId) != null }
            if (isInNumAdd && idx < chain.lastIndex) {
                MathAstOps.splitFraction(root, frac.id)?.let { split ->
                    put(
                        DragDropTarget(
                            targetId = frac.id,
                            action = "SPLIT_FRAC",
                            previewLatex = previewOf(split, frac.id),
                            badge = "Split Fraction",
                            resultExpr = split
                        )
                    )
                }
            }
        }

        // 7) ROOT_EXTRACT: dragging a factor inside Root out onto Root head/container
        chain.forEachIndexed { idx, item ->
            val rootNode = item.expr as? Expr.Root ?: return@forEachIndexed
            if (idx >= chain.lastIndex) return@forEachIndexed
            extractFromRoot(root, rootNode, dragged)?.let { (extracted, guard) ->
                put(
                    DragDropTarget(
                        targetId = rootNode.id,
                        action = "ROOT_EXTRACT",
                        previewLatex = previewOf(extracted, rootNode.id),
                        badge = if (isEvenRoot(rootNode)) "Extract |…| from √" else "Extract from ∛",
                        resultExpr = extracted,
                        guard = guard
                    )
                )
            }
        }

        return out.values.toList()
    }

    fun targetsToJson(dragId: String, targets: List<DragDropTarget>): String {
        val tObj = JSONObject()
        targets.forEach { t ->
            tObj.put(
                t.targetId,
                JSONObject()
                    .put("action", t.action)
                    .put("previewLatex", t.previewLatex)
                    .put("badge", t.badge)
            )
        }
        return JSONObject()
            .put("dragId", dragId)
            .put("targets", tObj)
            .toString()
    }

    private fun previewOf(full: Expr, focusId: String): String {
        val sub = MathAstOps.findById(full, focusId) ?: full
        val tex = sub.toCleanKaTeX()
        return if (tex.length <= 72) tex else full.toCleanKaTeX().take(72)
    }

    private fun findEnclosingAddTerm(chain: List<BreadcrumbItem>): Pair<Expr.Add, Int>? {
        for (i in chain.size - 2 downTo 0) {
            val add = chain[i].expr as? Expr.Add ?: continue
            val childExpr = chain[i + 1].expr
            val tIdx = add.terms.indexOfFirst { it.expr.id == childExpr.id }
            if (tIdx != -1) return add to tIdx
        }
        return null
    }

    private fun collectFactorCandidates(side: Expr): List<Expr> {
        val res = mutableListOf(side)
        if (side is Expr.Mul) {
            side.factors.forEach { f ->
                res.add(f)
                if (f is Expr.Group) res.add(f.inner)
            }
        }
        return res.distinctBy { it.id }
    }

    private fun containsVar(e: Expr): Boolean = when (e) {
        is Expr.Sym -> e.name in setOf("x", "n", "t")
        is Expr.Neg -> containsVar(e.child)
        is Expr.Add -> e.terms.any { containsVar(it.expr) }
        is Expr.Mul -> e.factors.any { containsVar(it) }
        is Expr.Frac -> containsVar(e.num) || containsVar(e.den)
        is Expr.Pow -> containsVar(e.base) || containsVar(e.exp)
        is Expr.Root -> containsVar(e.radicand)
        is Expr.Func -> e.args.any { containsVar(it) }
        is Expr.Group -> containsVar(e.inner)
        else -> false
    }

    private fun baseLabel(a: Expr, b: Expr): String {
        val ab = if (a is Expr.Pow) a.base else a
        return ab.toPlainText()
    }

    private fun isEvenRoot(r: Expr.Root): Boolean {
        val idx = r.index ?: return true
        val n = (idx as? Expr.Num)?.value?.toIntOrNull() ?: return true
        return n % 2 == 0
    }

    /** Merge two Frac SignedTerms with identical denominators inside an Add. */
    private fun mergeFractions(root: Expr, add: Expr.Add, fromIdx: Int, toIdx: Int): Expr? {
        val aTerm = add.terms[fromIdx]
        val bTerm = add.terms[toIdx]
        val fa = aTerm.expr as? Expr.Frac ?: return null
        val fb = bTerm.expr as? Expr.Frac ?: return null
        if (fa.den.toCleanKaTeX() != fb.den.toCleanKaTeX()) return null
        val numTerms = mutableListOf<SignedTerm>()
        fun pushTerms(sign: Sign, nExpr: Expr) {
            val inner = if (nExpr is Expr.Group) nExpr.inner else nExpr
            if (inner is Expr.Add) {
                inner.terms.forEach { st ->
                    numTerms.add(SignedTerm(AstIds.next("t"), if (sign == Sign.MINUS) st.sign.flipped() else st.sign, st.expr))
                }
            } else {
                numTerms.add(SignedTerm(AstIds.next("t"), sign, inner))
            }
        }
        pushTerms(bTerm.sign, fb.num)
        pushTerms(aTerm.sign, fa.num)
        val mergedFrac = Expr.Frac(
            id = AstIds.next("fr"),
            num = Expr.Add(AstIds.next("add"), numTerms, originIds = listOf(fa.num.id, fb.num.id)),
            den = fb.den.copyWithFreshIds("d"),
            originIds = listOf(fa.id, fb.id)
        )
        val rem = add.terms.toMutableList()
        val hi = maxOf(fromIdx, toIdx)
        val lo = minOf(fromIdx, toIdx)
        rem[toIdx] = SignedTerm(AstIds.next("t"), Sign.PLUS, mergedFrac)
        rem.removeAt(if (fromIdx == hi) hi else lo)
        val newNode = if (rem.size == 1 && rem[0].sign == Sign.PLUS) rem[0].expr else add.copy(terms = rem)
        return MathAstOps.replaceById(root, add.id, newNode)
    }

    /** Distribute a factor outside Group(Add) across every inner SignedTerm. */
    private fun distributeFactorIntoAdd(root: Expr, mul: Expr.Mul, facIdx: Int, grpIdx: Int): Expr? {
        val fac = mul.factors[facIdx]
        val grp = mul.factors[grpIdx]
        val add = (if (grp is Expr.Group) grp.inner else grp) as? Expr.Add ?: return null
        val newTerms = add.terms.map { st ->
            SignedTerm(
                id = AstIds.next("t"),
                sign = st.sign,
                expr = Expr.Mul(
                    id = AstIds.next("m"),
                    factors = listOf(fac.copyWithFreshIds("f"), st.expr),
                    implicit = !(fac is Expr.Num && st.expr is Expr.Num),
                    originIds = listOf(fac.id, st.expr.id)
                )
            )
        }
        val distAdd = Expr.Add(AstIds.next("add"), newTerms, originIds = listOf(fac.id, grp.id))
        val remaining = mul.factors.filterIndexed { i, _ -> i != facIdx && i != grpIdx }
        val result = if (remaining.isEmpty()) distAdd
        else mul.copy(factors = remaining + listOf(Expr.Group(AstIds.next("grp"), distAdd)))
        return MathAstOps.replaceById(root, mul.id, result)
    }

    /** Divide one Add term cleanly by pivot if possible, else return Frac(term, pivot). */
    private fun divideTermByPivot(termExpr: Expr, pivot: Expr): Pair<Expr, Boolean> {
        val pTex = pivot.toCleanKaTeX()
        if (termExpr.toCleanKaTeX() == pTex) {
            return Expr.Num(AstIds.next("n"), "1", originIds = listOf(termExpr.id)) to true
        }
        // Check power reduction with matching base (x^2 / x -> x, x^3 / x^2 -> x)
        val tb = if (termExpr is Expr.Pow && termExpr.exp is Expr.Num) termExpr.base to (termExpr.exp.value.toIntOrNull() ?: 1) else termExpr to 1
        val pb = if (pivot is Expr.Pow && pivot.exp is Expr.Num) pivot.base to (pivot.exp.value.toIntOrNull() ?: 1) else pivot to 1
        if (tb.first.toCleanKaTeX() == pb.first.toCleanKaTeX()) {
            val rem = tb.second - pb.second
            if (rem == 0) return Expr.Num(AstIds.next("n"), "1", originIds = listOf(termExpr.id)) to true
            if (rem == 1) return tb.first.copyWithFreshIds("q") to true
            if (rem > 1) return Expr.Pow(AstIds.next("p"), tb.first.copyWithFreshIds("q"), Expr.Num(AstIds.next("n"), rem.toString())) to true
            return Expr.Frac(
                AstIds.next("fr"),
                Expr.Num(AstIds.next("n"), "1"),
                if (-rem == 1) tb.first.copyWithFreshIds("q") else Expr.Pow(AstIds.next("p"), tb.first.copyWithFreshIds("q"), Expr.Num(AstIds.next("n"), (-rem).toString()))
            ) to false
        }
        // Check Mul containing an exact/higher-power factor (e.g. 3x / x -> 3, 4x^2 / x^2 -> 4)
        if (termExpr is Expr.Mul) {
            val facs = termExpr.factors.toMutableList()
            for (i in facs.indices) {
                val (q, clean) = divideTermByPivot(facs[i], pivot)
                if (clean) {
                    if (q is Expr.Num && q.value == "1") facs.removeAt(i) else facs[i] = q
                    val out = when (facs.size) {
                        0 -> Expr.Num(AstIds.next("n"), "1")
                        1 -> facs[0]
                        else -> termExpr.copy(factors = facs)
                    }
                    return out to true
                }
            }
        }
        return Expr.Frac(
            AstIds.next("fr"),
            termExpr.copyWithFreshIds("q"),
            pivot.copyWithFreshIds("d"),
            originIds = listOf(termExpr.id, pivot.id)
        ) to false
    }

    /** Reverse-distribute / Forced Factor: pull pivot out of EVERY SignedTerm inside Add! */
    private fun factorOutOfAdd(root: Expr, add: Expr.Add, pivot: Expr): Pair<Expr, Boolean>? {
        if (pivot is Expr.Num && (pivot.value == "0" || pivot.value == "1")) return null
        var anyForced = false
        val newTerms = add.terms.map { st ->
            val (q, clean) = divideTermByPivot(st.expr, pivot)
            if (!clean) anyForced = true
            SignedTerm(AstIds.next("t"), st.sign, q)
        }
        val factored = Expr.Mul(
            id = AstIds.next("m"),
            factors = listOf(
                pivot.copyWithFreshIds("pf"),
                Expr.Group(AstIds.next("grp"), Expr.Add(AstIds.next("add"), newTerms, originIds = listOf(add.id)))
            ),
            implicit = true,
            originIds = listOf(pivot.id, add.id)
        )
        return MathAstOps.replaceById(root, add.id, factored) to anyForced
    }

    /** Extract factor from Root(radicand, index) — ALWAYS wraps in |...| for even roots! */
    private fun extractFromRoot(root: Expr, rootNode: Expr.Root, dragged: Expr): Pair<Expr, String?>? {
        val k = (rootNode.index as? Expr.Num)?.value?.toIntOrNull() ?: 2
        if (k < 2) return null
        val (outerBase, innerDivisor) = when {
            dragged is Expr.Pow && (dragged.exp as? Expr.Num)?.value?.toIntOrNull() == k -> dragged.base to dragged
            dragged is Expr.Pow && ((dragged.exp as? Expr.Num)?.value?.toIntOrNull() ?: 0) >= k -> {
                val eVal = (dragged.exp as Expr.Num).value.toInt()
                if (eVal % k != 0) return null
                val outE = eVal / k
                val ob = if (outE == 1) dragged.base else Expr.Pow(AstIds.next("p"), dragged.base, Expr.Num(AstIds.next("n"), outE.toString()))
                ob to dragged
            }
            else -> return null
        }
        val rad = rootNode.radicand
        val newRad: Expr = when (rad) {
            is Expr.Add -> {
                val newTerms = rad.terms.map { st ->
                    val (q, _) = divideTermByPivot(st.expr, innerDivisor)
                    SignedTerm(AstIds.next("t"), st.sign, q)
                }
                Expr.Add(AstIds.next("add"), newTerms, originIds = listOf(rad.id))
            }
            else -> divideTermByPivot(rad, innerDivisor).first
        }
        val outerNode = if (k % 2 == 0) {
            Expr.Func(AstIds.next("fn"), "abs", listOf(outerBase.copyWithFreshIds("ab")), originIds = listOf(dragged.id))
        } else {
            outerBase.copyWithFreshIds("rt")
        }
        val result = Expr.Mul(
            id = AstIds.next("m"),
            factors = listOf(outerNode, rootNode.copy(id = AstIds.next("rt"), radicand = newRad, originIds = listOf(rootNode.id))),
            implicit = true,
            originIds = listOf(rootNode.id, dragged.id)
        )
        val guard = if (k % 2 == 0) "even root ⇒ |${outerBase.toPlainText()}|" else null
        return MathAstOps.replaceById(root, rootNode.id, result) to guard
    }
}

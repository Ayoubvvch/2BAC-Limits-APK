package com.ayoub.baclimits

import com.ayoub.baclimits.data.Expr
import com.ayoub.baclimits.data.MathAstDrag
import com.ayoub.baclimits.data.MathAstOps
import com.ayoub.baclimits.data.Sign
import com.ayoub.baclimits.data.SignedTerm
import com.ayoub.baclimits.data.toCleanKaTeX
import com.ayoub.baclimits.data.toInteractiveKaTeX
import com.ayoub.baclimits.data.toPlainText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MathAstTest {

    @Test
    fun signedTerm_preventsDoubleSignAndGluedCoeff() {
        val add = Expr.Add(
            id = "n0",
            terms = listOf(
                SignedTerm("t1", Sign.MINUS, Expr.Mul("n1", listOf(Expr.Num("n2", "4"), Expr.Pow("n3", Expr.Sym("n4", "x"), Expr.Num("n5", "2"))))),
                SignedTerm("t2", Sign.MINUS, Expr.Mul("n6", listOf(Expr.Num("n7", "20"), Expr.Sym("n8", "x")))),
                SignedTerm("t3", Sign.MINUS, Expr.Num("n9", "16"))
            )
        )
        assertEquals("−4x^2 − 20x − 16", add.toPlainText())
        val tex = add.toCleanKaTeX()
        assertFalse(tex.contains("+ -"))
        assertTrue(tex.contains("- 20 x"))

        val inter = add.toInteractiveKaTeX()
        assertTrue(inter.contains("\\mathbin{\\htmlId{op_t2}{"))
        assertTrue(inter.contains("\\htmlData{kind=num"))
    }

    @Test
    fun groupSelectedTerms_negativeLeadPullsMinusOutsideAndFlipsSigns() {
        // sin(x) - cos(x) - 1 -> select [-cos(x), -1] -> sin(x) - (cos(x) + 1)
        val sinX = Expr.Func("n1", "sin", listOf(Expr.Sym("n2", "x")))
        val cosX = Expr.Func("n3", "cos", listOf(Expr.Sym("n4", "x")))
        val one = Expr.Num("n5", "1")
        val sum = Expr.Add(
            id = "n0",
            terms = listOf(
                SignedTerm("t1", Sign.PLUS, sinX),
                SignedTerm("t2", Sign.MINUS, cosX),
                SignedTerm("t3", Sign.MINUS, one)
            )
        )
        val grouped = MathAstOps.groupSelectedTerms(sum, listOf("n3", "n5"))
        assertNotNull(grouped)
        assertEquals("sin(x) − (cos(x) + 1)", grouped!!.toPlainText())

        // Ungroup restores exact original signs: sin(x) - cos(x) - 1
        val grpNode = (grouped as Expr.Add).terms[1].expr
        val ungrouped = MathAstOps.ungroup(grouped, grpNode.id)
        assertNotNull(ungrouped)
        assertEquals("sin(x) − cos(x) − 1", ungrouped!!.toPlainText())
    }

    @Test
    fun splitFraction_preservesSignedTerms() {
        val frac = Expr.Frac(
            id = "n0",
            num = Expr.Add(
                "n1",
                listOf(
                    SignedTerm("t1", Sign.PLUS, Expr.Func("n2", "sin", listOf(Expr.Sym("n3", "x")))),
                    SignedTerm("t2", Sign.MINUS, Expr.Func("n4", "cos", listOf(Expr.Sym("n5", "x"))))
                )
            ),
            den = Expr.Sym("n6", "x")
        )
        val split = MathAstOps.splitFraction(frac, "n0")
        assertNotNull(split)
        assertEquals("sin(x) / x − cos(x) / x", split!!.toPlainText())
    }

    @Test
    fun cancelAcrossFrac_reducesPowersAndEmitsGuard() {
        val frac = Expr.Frac(
            id = "n0",
            num = Expr.Pow("n1", Expr.Sym("n2", "x"), Expr.Num("n3", "3")),
            den = Expr.Sym("n4", "x")
        )
        val res = MathAstOps.cancelAcrossFrac(frac, "n1", "n4")
        assertNotNull(res)
        assertEquals("x^2", res!!.first.toPlainText())
        assertEquals("x≠0", res.second)
    }

    @Test
    fun commuteSibling_carriesSignWithTerm() {
        val sum = Expr.Add(
            "n0",
            listOf(
                SignedTerm("t1", Sign.PLUS, Expr.Sym("n1", "x")),
                SignedTerm("t2", Sign.MINUS, Expr.Num("n2", "4"))
            )
        )
        val moved = MathAstOps.commuteSibling(sum, "n2", -1)
        assertNotNull(moved)
        assertEquals("−4 + x", moved!!.toPlainText())
    }

    @Test
    fun funcHead_wrapsTanCommandWithTargetParentId() {
        val tan4x = Expr.Func(
            "n5",
            "tan",
            listOf(Expr.Mul("n6", listOf(Expr.Num("n7", "4"), Expr.Sym("n8", "x"))))
        )
        val inter = tan4x.toInteractiveKaTeX()
        assertTrue(inter.contains("\\htmlId{hd_n5}{"))
        assertTrue(inter.contains("kind=head"))
        assertTrue(inter.contains("leaf=1,target=n5"))
    }

    @Test
    fun dragTargets_factorAndForcedFactor() {
        val x = Expr.Sym("n2", "x")
        val xSq = Expr.Pow("n1", x, Expr.Num("n3", "2"))
        val threeX = Expr.Mul("n4", listOf(Expr.Num("n5", "3"), Expr.Sym("n6", "x")))
        val add = Expr.Add("n0", listOf(SignedTerm("t1", Sign.PLUS, xSq), SignedTerm("t2", Sign.PLUS, threeX)))
        val tgts = MathAstDrag.computeDropTargets(add, "n6")
        val fac = tgts.firstOrNull { it.targetId == xSq.id && it.action == "FACTOR" }
        assertNotNull(fac)
        assertEquals("x(x + 3)", fac!!.resultExpr.toPlainText())

        // Forced factor: drag x^2 onto 3x -> x^2(...)
        val tgtsForced = MathAstDrag.computeDropTargets(add, "n1")
        assertTrue(tgtsForced.any { it.action == "FACTOR" || it.action == "FORCED_FACTOR" || it.action == "COMMUTE" })
    }

    @Test
    fun dragTargets_rootExtractEvenEnforcesAbs() {
        val x = Expr.Sym("n2", "x")
        val xSq = Expr.Pow("n1", x, Expr.Num("n3", "2"))
        val add = Expr.Add("n4", listOf(SignedTerm("t1", Sign.PLUS, xSq), SignedTerm("t2", Sign.PLUS, Expr.Sym("n5", "x"))))
        val root = Expr.Root("n0", add, null)
        val tgts = MathAstDrag.computeDropTargets(root, "n1")
        val ext = tgts.firstOrNull { it.action == "ROOT_EXTRACT" }
        assertNotNull(ext)
        assertTrue(ext!!.resultExpr.toPlainText().startsWith("|x|"))
    }

    @Test
    fun dragTargets_distributeFactorIntoGroup() {
        val grp = Expr.Group(
            "n2",
            Expr.Add("n3", listOf(SignedTerm("t1", Sign.PLUS, Expr.Sym("n4", "x")), SignedTerm("t2", Sign.PLUS, Expr.Num("n5", "3"))))
        )
        val mul = Expr.Mul("n0", listOf(Expr.Num("n1", "2"), grp))
        val tgts = MathAstDrag.computeDropTargets(mul, "n1")
        val dist = tgts.firstOrNull { it.action == "DISTRIBUTE" }
        assertNotNull(dist)
        assertEquals("2x + 2·3", dist!!.resultExpr.toPlainText())
        assertTrue(dist.resultExpr is Expr.Add)
    }

    @Test
    fun dragTargets_cancelAcrossFracAndSplit() {
        val numAdd = Expr.Add(
            "n1",
            listOf(SignedTerm("t1", Sign.PLUS, Expr.Sym("n2", "x")), SignedTerm("t2", Sign.PLUS, Expr.Num("n3", "1")))
        )
        val frac = Expr.Frac("n0", numAdd, Expr.Sym("n4", "x"))
        val tgts = MathAstDrag.computeDropTargets(frac, "n2")
        assertTrue(tgts.any { it.action == "SPLIT_FRAC" })

        val fracMul = Expr.Frac("n10", Expr.Mul("n11", listOf(Expr.Sym("n12", "x"), Expr.Num("n13", "5"))), Expr.Sym("n14", "x"))
        val cancelTgts = MathAstDrag.computeDropTargets(fracMul, "n12")
        val can = cancelTgts.firstOrNull { it.action == "CANCEL" }
        assertNotNull(can)
        assertEquals("5", can!!.resultExpr.toPlainText())
    }
}

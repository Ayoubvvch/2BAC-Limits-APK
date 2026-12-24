package com.ayoub.baclimits

import com.ayoub.baclimits.data.Expr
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
}

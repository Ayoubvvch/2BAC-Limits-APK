package com.ayoub.baclimits

import com.ayoub.baclimits.data.CurriculumCatalog
import com.ayoub.baclimits.data.HistoryEntry
import com.ayoub.baclimits.data.LimitsJsonParser
import com.ayoub.baclimits.data.StudentDatabase
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LimitsModelsTest {

    @Test
    fun `curriculum catalog covers all 12 techniques across 2 chapters`() {
        assertEquals(8, CurriculumCatalog.LIMITS_TECHNIQUES.size)
        assertEquals(4, CurriculumCatalog.SEQUENCES_TECHNIQUES.size)
        assertEquals(12, CurriculumCatalog.CORE_TECHNIQUES.size)
        assertEquals("limits", CurriculumCatalog.chapterOfTechnique("ln_limits"))
        assertEquals("sequences", CurriculumCatalog.chapterOfTechnique("seq_homographic"))

        val tools = CurriculumCatalog.defaultToolCatalog()
        assertEquals(12, tools["limits"]?.size)
        assertEquals(8, tools["sequences"]?.size)
    }

    @Test
    fun `history entry infers technique chapter and difficulty from seed codes`() {
        val h = HistoryEntry(seed = "2BAC-HYBR-L3-ABCDEF1234", isCorrect = false, fullLimitLatex = "")
        assertEquals("hybrid", h.technique)
        assertEquals("limits", h.resolvedChapter)
        assertEquals(3, h.difficulty)

        val hLn = HistoryEntry(seed = "2BAC-LNLM-L2-ABCDEF1234", isCorrect = true, fullLimitLatex = "")
        assertEquals("ln_limits", hLn.technique)
        assertEquals("limits", hLn.resolvedChapter)

        val hSeq = HistoryEntry(seed = "2BAC-SQAG-L2-ABCDEF1234", isCorrect = null, fullLimitLatex = "")
        assertEquals("seq_arith_geo", hSeq.technique)
        assertEquals("sequences", hSeq.resolvedChapter)

        val hNthr = HistoryEntry(seed = "2BAC-NTHR-L2-ABCDEF1234", isCorrect = true, fullLimitLatex = "")
        val hNrot = HistoryEntry(seed = "2BAC-NROT-L2-ABCDEF1234", isCorrect = true, fullLimitLatex = "")
        assertEquals("nth_root", hNthr.technique)
        assertEquals("nth_root", hNrot.technique)
    }

    @Test
    fun `parseStrategyBlueprint and parseStrategyGrade decode DAG payloads cleanly`() {
        val bpJson = JSONObject()
            .put("canonical_order", JSONArray().put("common_denom").put("conj_2").put("factor"))
            .put(
                "stages",
                JSONArray()
                    .put(JSONArray().put("common_denom"))
                    .put(JSONArray().put("conj_2").put("factor"))
            )
            .put("strict_order", true)
            .put("indeterminate_form", "0/0")
            .put("trap_note", JSONObject().put("ar", "Trap").put("fr", "Trap"))
            .put(
                "step_cards",
                JSONArray().put(
                    JSONObject()
                        .put("tool_id", "common_denom")
                        .put("label_ar", "Common Denominator")
                        .put("label_fr", "Common Denominator")
                        .put("short_ar", "Common Denom")
                        .put("short_fr", "Common Denom")
                        .put("color_hex", "#F472B6")
                        .put("reason_ar", "Combine over a common denominator first")
                        .put("reason_fr", "Combine over a common denominator first")
                )
            )
            .put(
                "strategy_hints",
                JSONArray().put(JSONObject().put("ar", "Non-spoiling hint").put("fr", "Non-spoiling hint"))
            )

        val bp = LimitsJsonParser.parseStrategyBlueprint(bpJson)
        assertNotNull(bp)
        assertEquals(listOf("common_denom", "conj_2", "factor"), bp!!.canonicalOrder)
        assertTrue(bp.strictOrder)
        assertEquals(2, bp.stages.size)
        assertEquals("Trap", bp.trapNote?.get("en"))
        assertEquals(1, bp.stepCards.size)
        assertEquals(1, bp.strategyHints.size)

        val gradeJson = JSONObject()
            .put("valid_syntax", true)
            .put("is_correct", false)
            .put("status", "wrong_order")
            .put("submitted", JSONArray().put("conj_2").put("common_denom"))
            .put("canonical_order", JSONArray().put("common_denom").put("conj_2"))
            .put("message", JSONObject().put("ar", "Wrong order").put("fr", "Wrong order"))

        val gr = LimitsJsonParser.parseStrategyGrade(gradeJson)
        assertNotNull(gr)
        assertFalse(gr!!.isCorrect)
        assertEquals("wrong_order", gr.status)
        assertEquals("Wrong order", gr.message.get("en"))
    }

    @Test
    fun `parseIsoMillis handles UTC fractional and offset timestamps`() {
        val t1 = StudentDatabase.parseIsoMillis("2026-12-24T14:35:00+00:00")
        val t2 = StudentDatabase.parseIsoMillis("2026-12-24T14:35:00.123456+00:00")
        val t3 = StudentDatabase.parseIsoMillis("2026-12-24T14:35:00Z")
        assertNotNull(t1)
        assertEquals(t1, t2)
        assertEquals(t1, t3)
        assertNull(StudentDatabase.parseIsoMillis("bad-date"))
    }

    @Test
    fun `parse v2_1 chain highlight twin readiness and confusion payloads`() {
        val chainJson = JSONObject()
            .put("total_stages", 2)
            .put(
                "frames",
                JSONArray().put(
                    JSONObject()
                        .put("stage_index", 0)
                        .put("prompt_ar", "First step?")
                        .put("prompt_fr", "First step?")
                        .put("expr_latex", "\\lim_{x\\to +\\infty} (\\sqrt{x^2+1}-x)")
                        .put("required_tools", JSONArray().put("conj_2"))
                        .put("valid_tools", JSONArray().put("conj_2"))
                        .put("primary_tool", "conj_2")
                        .put("transition_ar", "Conjugate")
                        .put("transition_fr", "Conjugate")
                )
            )
            .put(
                "final_check",
                JSONObject()
                    .put("question_ar", "Final category?")
                    .put("question_fr", "Final category?")
                    .put("correct_bucket", "zero")
                    .put(
                        "options",
                        JSONArray().put(
                            JSONObject()
                                .put("id", "zero")
                                .put("label_ar", "0")
                                .put("label_fr", "0")
                                .put("color_hex", "#A78BFA")
                        )
                    )
            )

        val chain = LimitsJsonParser.parseMentalChain(chainJson)
        assertNotNull(chain)
        assertEquals(2, chain!!.totalStages)
        assertEquals(1, chain.frames.size)
        assertEquals("conj_2", chain.frames[0].primaryTool)
        assertEquals("zero", chain.finalCheck?.correctBucket)

        val hlJson = JSONObject()
            .put("latex", "\\textcolor{#60A5FA}{\\sqrt{x^2+1}}")
            .put(
                "legend",
                JSONArray().put(
                    JSONObject()
                        .put("color_hex", "#60A5FA")
                        .put("ar", "Conjugate")
                        .put("fr", "Conjugate")
                )
            )
        val hl = LimitsJsonParser.parseHighlighted(hlJson)
        assertNotNull(hl)
        assertEquals(1, hl!!.legend.size)
        assertEquals("Conjugate", hl.legend[0].label("en"))

        val twin = LimitsJsonParser.parseTwinNote(
            JSONObject().put("source_seed", "2BAC-SQRT-L2-ABCDEF1234").put("ar", "Twin").put("fr", "Twin")
        )
        assertNotNull(twin)
        assertEquals("2BAC-SQRT-L2-ABCDEF1234", twin!!.sourceSeed)
        assertEquals("Twin", twin.get("en"))

        val readiness = LimitsJsonParser.parseReadiness(
            JSONObject()
                .put("chapter", "limits")
                .put("score_pct", 84)
                .put("verdict_code", "ready")
                .put("verdict_ar", "Ready")
                .put("verdict_fr", "Ready")
                .put("weakest_technique", "add_sub_zero")
                .put("weakest_score_pct", 72)
                .put("first_try_pct", 85)
                .put("trap_immunity_pct", 80)
                .put("trap_attempts", 6)
                .put("order_accuracy_pct", 90)
                .put("coverage_done", 8)
                .put("coverage_total", 8)
        )
        assertNotNull(readiness)
        assertEquals("ready", readiness!!.verdictCode)
        assertEquals(84, readiness.scorePct)
        assertEquals("add_sub_zero", readiness.weakestTechnique)

        val gradeWithConf = LimitsJsonParser.parseStrategyGrade(
            JSONObject()
                .put("valid_syntax", true)
                .put("is_correct", false)
                .put("status", "wrong_order")
                .put("submitted", JSONArray().put("conj_2").put("common_denom"))
                .put("canonical_order", JSONArray().put("common_denom").put("conj_2"))
                .put("message", JSONObject().put("ar", "Reversed order").put("fr", "Reversed order"))
                .put("order_violation", JSONArray().put("common_denom").put("conj_2"))
                .put(
                    "confusion_pairs",
                    JSONArray().put(JSONArray().put("factor").put("direct"))
                )
        )
        assertNotNull(gradeWithConf)
        assertEquals("common_denom" to "conj_2", gradeWithConf!!.orderViolation)
        assertEquals(listOf("factor" to "direct"), gradeWithConf.confusionPairs)
    }

    @Test
    fun `parse sandbox state and options cleanly`() {
        val stJson = JSONObject()
            .put("expr_srepr", "Symbol('x')")
            .put("var_name", "x")
            .put("point_kind", "finite")
            .put("point_sympy", "1")
            .put("side", "both")
            .put("expr_latex", "\\frac{x^2-1}{x-1}")
            .put("limit_latex", "\\lim_{x \\to 1} \\frac{x^2-1}{x-1}")
            .put("action_label", "Factor (numerator)")
            .put("note", "Clean factorization")
            .put("note_kind", "ok")
            .put("form_badge", "0 / 0")
            .put("form_status", "indet")
            .put("form_summary", "Indeterminate 0/0")
        val st = LimitsJsonParser.parseSandboxState(stJson)
        assertEquals("0 / 0", st.formBadge)
        assertEquals("indet", st.formStatus)
        assertEquals("ok", st.noteKind)

        val optsJson = JSONObject()
            .put("has_fraction", true)
            .put("scopes", JSONArray().put(JSONObject().put("id", "num").put("label", "Numerator (top)")))
            .put("factor_options", JSONArray().put(JSONObject().put("id", "full_factor").put("label", "Full SymPy Factor")))
            .put("conj2_options", JSONArray().put(JSONObject().put("id", "conj_bad|1").put("label", "Same sign").put("scope", "num").put("is_correct_sign", false)))
        val opts = LimitsJsonParser.parseSandboxOptions(optsJson)
        assertTrue(opts.hasFraction)
        assertEquals(1, opts.scopes.size)
        assertEquals("num", opts.scopes[0].id)
        assertEquals(false, opts.conj2Options[0].isCorrectSign)
    }
}

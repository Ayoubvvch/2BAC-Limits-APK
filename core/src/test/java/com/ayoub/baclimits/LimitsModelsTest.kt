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
            .put("trap_note", JSONObject().put("ar", "فخ").put("fr", "Piège"))
            .put(
                "step_cards",
                JSONArray().put(
                    JSONObject()
                        .put("tool_id", "common_denom")
                        .put("label_ar", "توحيد المقام")
                        .put("label_fr", "Même dénominateur")
                        .put("short_ar", "توحيد المقام")
                        .put("short_fr", "Dén. commun")
                        .put("color_hex", "#F472B6")
                        .put("reason_ar", "ابدأ بتوحيد المقام")
                        .put("reason_fr", "Réduire d'abord")
                )
            )
            .put(
                "strategy_hints",
                JSONArray().put(JSONObject().put("ar", "تلميح غير كاشف").put("fr", "Indice"))
            )

        val bp = LimitsJsonParser.parseStrategyBlueprint(bpJson)
        assertNotNull(bp)
        assertEquals(listOf("common_denom", "conj_2", "factor"), bp!!.canonicalOrder)
        assertTrue(bp.strictOrder)
        assertEquals(2, bp.stages.size)
        assertEquals("فخ", bp.trapNote?.get("ar"))
        assertEquals(1, bp.stepCards.size)
        assertEquals(1, bp.strategyHints.size)

        val gradeJson = JSONObject()
            .put("valid_syntax", true)
            .put("is_correct", false)
            .put("status", "wrong_order")
            .put("submitted", JSONArray().put("conj_2").put("common_denom"))
            .put("canonical_order", JSONArray().put("common_denom").put("conj_2"))
            .put("message", JSONObject().put("ar", "الترتيب خاطئ").put("fr", "Ordre incorrect"))

        val gr = LimitsJsonParser.parseStrategyGrade(gradeJson)
        assertNotNull(gr)
        assertFalse(gr!!.isCorrect)
        assertEquals("wrong_order", gr.status)
        assertEquals("الترتيب خاطئ", gr.message.get("ar"))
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
}

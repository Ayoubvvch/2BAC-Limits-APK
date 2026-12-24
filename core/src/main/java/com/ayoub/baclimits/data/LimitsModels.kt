package com.ayoub.baclimits.data

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

data class LocalizedMessage(val ar: String, val fr: String) {
    fun get(lang: String): String = if (lang == "fr") fr.ifBlank { ar } else ar.ifBlank { fr }
}

data class StrategyTool(
    val id: String,
    val chapter: String,
    val group: String,
    val labelAr: String,
    val labelFr: String,
    val shortAr: String,
    val shortFr: String,
    val symbolHint: String,
    val descAr: String,
    val descFr: String,
    val colorHex: String
) {
    fun label(lang: String): String = if (lang == "fr") labelFr else labelAr
    fun shortLabel(lang: String): String = if (lang == "fr") shortFr else shortAr
    fun desc(lang: String): String = if (lang == "fr") descFr else descAr
}

data class StrategyStepCard(
    val toolId: String,
    val labelAr: String,
    val labelFr: String,
    val shortAr: String,
    val shortFr: String,
    val colorHex: String,
    val reasonAr: String,
    val reasonFr: String
) {
    fun label(lang: String): String = if (lang == "fr") labelFr else labelAr
    fun shortLabel(lang: String): String = if (lang == "fr") shortFr else shortAr
    fun reason(lang: String): String = if (lang == "fr") reasonFr else reasonAr
}

data class StrategyBlueprint(
    val canonicalOrder: List<String>,
    val stages: List<List<String>>,
    val altStages: List<List<List<String>>>,
    val strictOrder: Boolean,
    val indeterminateForm: String,
    val trapNote: LocalizedMessage?,
    val stepCards: List<StrategyStepCard>,
    val strategyHints: List<LocalizedMessage>
)

data class StrategyGradeResult(
    val validSyntax: Boolean,
    val isCorrect: Boolean,
    val status: String, // "exact", "exact_alt", "wrong_order", "missing", "extra", "wrong_tools", "empty"
    val submitted: List<String>,
    val canonicalOrder: List<String>,
    val message: LocalizedMessage
)

data class TimerState(
    val state: String = "ready", // "ready", "running", "paused", "completed"
    val elapsedSec: Double = 0.0,
    val liveElapsedSec: Double = 0.0,
    val targetFastSec: Int = 8,
    val targetNormalSec: Int = 18
)

data class CoachInsight(
    val mode: String = "balanced",
    val reason: LocalizedMessage = LocalizedMessage("", "")
)

data class FluencyRating(
    val code: String = "good", // "fast", "good", "slow", "assisted", "revealed", "incorrect"
    val label: LocalizedMessage = LocalizedMessage("", "")
)

data class OutcomeEvaluationData(
    val quality: Double,
    val newMastery: Double,
    val delta: Double,
    val fluency: FluencyRating,
    val intervalHours: Double,
    val consecutiveOk: Int,
    val nextReviewAt: String
)

data class CurriculumEntry(
    val unlocked: Boolean,
    val stage: Int,
    val hint: LocalizedMessage,
    val effectiveMastery: Double
)

data class TechniqueMastery(
    val technique: String,
    val mastery: Double,
    val correct: Int,
    val attempts: Int,
    val chapter: String = CurriculumCatalog.chapterOfTechnique(technique),
    val effectiveMastery: Double = mastery,
    val avgTimeSec: Double? = null,
    val isUnlocked: Boolean = true,
    val stage: Int = 1,
    val unlockHint: LocalizedMessage? = null
) {
    val percent: Int get() = (effectiveMastery * 100.0).roundToInt().coerceIn(0, 100)
}

data class HistoryEntry(
    val seed: String,
    val isCorrect: Boolean?,
    val fullLimitLatex: String,
    val chapter: String = "",
    val techniqueOverride: String = "",
    val subPattern: String = "",
    val difficultyOverride: Int = 0,
    val isRevealed: Boolean = true,
    val elapsedSec: Double = 0.0,
    val fluencyCode: String? = null,
    val solutionViewed: Boolean = false,
    val canonicalOrder: List<String> = emptyList()
) {
    val technique: String
        get() = techniqueOverride.ifBlank { CurriculumCatalog.inferTechniqueFromSeed(seed) }

    val resolvedChapter: String
        get() = chapter.ifBlank { CurriculumCatalog.chapterOfTechnique(technique) }

    val difficulty: Int
        get() = if (difficultyOverride in 1..3) difficultyOverride else CurriculumCatalog.inferDifficultyFromSeed(seed)
}

data class StudentStats(
    val username: String,
    val displayName: String,
    val totalSolved: Int,
    val accuracy: Int,
    val currentStreak: Int,
    val masteryByTechnique: List<TechniqueMastery>,
    val recentHistory: List<HistoryEntry>,
    val bestStreak: Int = currentStreak,
    val totalAttempted: Int = 0,
    val avgSolveTimeSec: Double? = null,
    val overallMastery: Double = 0.28,
    val dueReviewsCount: Int = 0,
    val activeLock: Boolean = false,
    val activeSeed: String? = null,
    val solvedByChapter: Map<String, Int> = emptyMap()
)

data class ExerciseData(
    val seed: String,
    val technique: String,
    val difficulty: Int,
    val fullLimitLatex: String,
    val totalHints: Int,
    val subPattern: String = "",
    val chapter: String = CurriculumCatalog.chapterOfTechnique(technique),
    val answerKind: String = "constant",
    val prompt: LocalizedMessage? = null,
    val isRevealed: Boolean = true,
    val isCompleted: Boolean = false,
    val verifiedByCas: Boolean = true,
    val timer: TimerState = TimerState(state = if (isRevealed) "running" else "ready"),
    val coach: CoachInsight? = null,
    val strategy: StrategyBlueprint? = null,
    val strategyHints: List<LocalizedMessage> = emptyList(),
    val targetFastSec: Int = 8,
    val targetNormalSec: Int = 18
)

data class SolutionStepData(
    val title: LocalizedMessage,
    val explanation: LocalizedMessage,
    val latex: String?
)

data class SolutionData(
    val answerLatex: String,
    val steps: List<SolutionStepData>,
    val strategy: StrategyBlueprint? = null,
    val algebraHints: List<LocalizedMessage> = emptyList()
)

data class SolutionResult(
    val solution: SolutionData,
    val fluency: FluencyRating? = null,
    val timer: TimerState? = null,
    val isCompleted: Boolean = true,
    val stats: StudentStats? = null,
    val fullLimitLatex: String? = null
)

data class PauseResult(
    val seed: String,
    val timer: TimerState,
    val isRevealed: Boolean,
    val isCompleted: Boolean
)

data class ResumeState(
    val hasExercise: Boolean,
    val exercise: ExerciseData?,
    val hints: List<LocalizedMessage>,
    val lastGrade: StrategyGradeResult?,
    val solution: SolutionData?,
    val selectedTools: List<String>,
    val fluency: FluencyRating? = null
)

data class SubmitStrategyResult(
    val grade: StrategyGradeResult,
    val stats: StudentStats?,
    val solution: SolutionData?,
    val fluency: FluencyRating? = null,
    val timer: TimerState? = null,
    val isCompleted: Boolean = false
)

internal fun JSONObject.optCleanString(key: String, fallback: String = ""): String {
    if (!has(key) || isNull(key)) return fallback
    val s = optString(key, fallback)
    return if (s == "null") fallback else s
}

internal fun JSONObject.optNullableDouble(key: String): Double? {
    if (!has(key) || isNull(key)) return null
    val d = optDouble(key, Double.NaN)
    return if (d.isNaN()) null else d
}

object LimitsJsonParser {

    fun parseLocalizedMessage(obj: JSONObject?): LocalizedMessage {
        if (obj == null) return LocalizedMessage("", "")
        return LocalizedMessage(
            ar = obj.optCleanString("ar"),
            fr = obj.optCleanString("fr")
        )
    }

    fun parseStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val v = arr.optString(i, "").trim()
            if (v.isNotEmpty() && v != "null") out.add(v)
        }
        return out
    }

    fun parseToolCatalog(obj: JSONObject): Map<String, List<StrategyTool>> {
        val result = mutableMapOf<String, List<StrategyTool>>()
        obj.keys().forEach { chapter ->
            val arr = obj.optJSONArray(chapter) ?: return@forEach
            val list = mutableListOf<StrategyTool>()
            for (i in 0 until arr.length()) {
                val t = arr.optJSONObject(i) ?: continue
                list.add(
                    StrategyTool(
                        id = t.optCleanString("id"),
                        chapter = t.optCleanString("chapter", chapter),
                        group = t.optCleanString("group", "core"),
                        labelAr = t.optCleanString("label_ar"),
                        labelFr = t.optCleanString("label_fr"),
                        shortAr = t.optCleanString("short_ar"),
                        shortFr = t.optCleanString("short_fr"),
                        symbolHint = t.optCleanString("symbol_hint"),
                        descAr = t.optCleanString("desc_ar"),
                        descFr = t.optCleanString("desc_fr"),
                        colorHex = t.optCleanString("color_hex", "#3B82F6")
                    )
                )
            }
            result[chapter] = list
        }
        return result
    }

    fun parseStrategyBlueprint(obj: JSONObject?): StrategyBlueprint? {
        if (obj == null) return null
        val canonical = parseStringList(obj.optJSONArray("canonical_order"))
        if (canonical.isEmpty()) return null

        val stages = mutableListOf<List<String>>()
        val stagesArr = obj.optJSONArray("stages")
        if (stagesArr != null) {
            for (i in 0 until stagesArr.length()) {
                val layer = parseStringList(stagesArr.optJSONArray(i))
                if (layer.isNotEmpty()) stages.add(layer)
            }
        }

        val altStages = mutableListOf<List<List<String>>>()
        val altArr = obj.optJSONArray("alt_stages")
        if (altArr != null) {
            for (i in 0 until altArr.length()) {
                val oneDagArr = altArr.optJSONArray(i) ?: continue
                val oneDag = mutableListOf<List<String>>()
                for (j in 0 until oneDagArr.length()) {
                    val layer = parseStringList(oneDagArr.optJSONArray(j))
                    if (layer.isNotEmpty()) oneDag.add(layer)
                }
                if (oneDag.isNotEmpty()) altStages.add(oneDag)
            }
        }

        val cards = mutableListOf<StrategyStepCard>()
        val cardsArr = obj.optJSONArray("step_cards")
        if (cardsArr != null) {
            for (i in 0 until cardsArr.length()) {
                val c = cardsArr.optJSONObject(i) ?: continue
                cards.add(
                    StrategyStepCard(
                        toolId = c.optCleanString("tool_id"),
                        labelAr = c.optCleanString("label_ar"),
                        labelFr = c.optCleanString("label_fr"),
                        shortAr = c.optCleanString("short_ar"),
                        shortFr = c.optCleanString("short_fr"),
                        colorHex = c.optCleanString("color_hex", "#3B82F6"),
                        reasonAr = c.optCleanString("reason_ar"),
                        reasonFr = c.optCleanString("reason_fr")
                    )
                )
            }
        }

        val hints = mutableListOf<LocalizedMessage>()
        val hintsArr = obj.optJSONArray("strategy_hints")
        if (hintsArr != null) {
            for (i in 0 until hintsArr.length()) {
                val h = hintsArr.optJSONObject(i) ?: continue
                hints.add(parseLocalizedMessage(h))
            }
        }

        val trapObj = if (obj.isNull("trap_note")) null else obj.optJSONObject("trap_note")
        return StrategyBlueprint(
            canonicalOrder = canonical,
            stages = stages,
            altStages = altStages,
            strictOrder = obj.optBoolean("strict_order", stages.size > 1),
            indeterminateForm = obj.optCleanString("indeterminate_form"),
            trapNote = trapObj?.let { parseLocalizedMessage(it) },
            stepCards = cards,
            strategyHints = hints
        )
    }

    fun parseStrategyGrade(obj: JSONObject?): StrategyGradeResult? {
        if (obj == null) return null
        return StrategyGradeResult(
            validSyntax = obj.optBoolean("valid_syntax", true),
            isCorrect = obj.optBoolean("is_correct", false),
            status = obj.optCleanString("status", "wrong_tools"),
            submitted = parseStringList(obj.optJSONArray("submitted")),
            canonicalOrder = parseStringList(obj.optJSONArray("canonical_order")),
            message = parseLocalizedMessage(obj.optJSONObject("message"))
        )
    }

    fun parseFluency(obj: JSONObject?): FluencyRating? {
        if (obj == null) return null
        val code = obj.optCleanString("code")
        val label = parseLocalizedMessage(obj.optJSONObject("label"))
        if (code.isBlank() && label.ar.isBlank() && label.fr.isBlank()) return null
        return FluencyRating(code = code.ifBlank { "good" }, label = label)
    }

    fun parseCoach(obj: JSONObject?): CoachInsight? {
        if (obj == null) return null
        val reason = parseLocalizedMessage(obj.optJSONObject("reason"))
        if (reason.ar.isBlank() && reason.fr.isBlank()) return null
        return CoachInsight(
            mode = obj.optCleanString("mode", "balanced"),
            reason = reason
        )
    }

    fun parseSolution(obj: JSONObject?): SolutionData? {
        if (obj == null) return null
        val stepsArr = obj.optJSONArray("steps")
        val steps = mutableListOf<SolutionStepData>()
        if (stepsArr != null) {
            for (i in 0 until stepsArr.length()) {
                val st = stepsArr.optJSONObject(i) ?: continue
                val latexRaw = st.optCleanString("latex").takeIf { it.isNotBlank() }
                steps.add(
                    SolutionStepData(
                        title = parseLocalizedMessage(st.optJSONObject("title")),
                        explanation = parseLocalizedMessage(st.optJSONObject("explanation")),
                        latex = latexRaw
                    )
                )
            }
        }
        val algHints = mutableListOf<LocalizedMessage>()
        val hArr = obj.optJSONArray("algebra_hints")
        if (hArr != null) {
            for (i in 0 until hArr.length()) {
                val h = hArr.optJSONObject(i) ?: continue
                algHints.add(parseLocalizedMessage(h))
            }
        }
        val stratObj = if (obj.isNull("strategy")) null else obj.optJSONObject("strategy")
        return SolutionData(
            answerLatex = obj.optCleanString("answer_latex"),
            steps = steps,
            strategy = parseStrategyBlueprint(stratObj),
            algebraHints = algHints
        )
    }

    fun parseOutcome(obj: JSONObject): OutcomeEvaluationData {
        return OutcomeEvaluationData(
            quality = obj.optDouble("quality", 0.5),
            newMastery = obj.optDouble("new_mastery", 0.28),
            delta = obj.optDouble("delta", 0.0),
            fluency = parseFluency(obj.optJSONObject("fluency")) ?: FluencyRating(),
            intervalHours = obj.optDouble("interval_hours", 1.0),
            consecutiveOk = obj.optInt("consecutive_ok", 0),
            nextReviewAt = obj.optCleanString("next_review_at")
        )
    }

    fun parseCurriculumStatus(obj: JSONObject): Map<String, CurriculumEntry> {
        val out = mutableMapOf<String, CurriculumEntry>()
        obj.keys().forEach { tech ->
            val item = obj.optJSONObject(tech) ?: return@forEach
            out[tech] = CurriculumEntry(
                unlocked = item.optBoolean("unlocked", true),
                stage = item.optInt("stage", 1),
                hint = parseLocalizedMessage(item.optJSONObject("hint")),
                effectiveMastery = item.optDouble("effective_mastery", 0.28)
            )
        }
        return out
    }
}

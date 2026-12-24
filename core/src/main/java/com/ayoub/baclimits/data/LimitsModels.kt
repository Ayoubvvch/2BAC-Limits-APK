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
    val message: LocalizedMessage,
    val orderViolation: Pair<String, String>? = null,
    val confusionPairs: List<Pair<String, String>> = emptyList()
)

data class ChainFrame(
    val stageIndex: Int,
    val promptAr: String,
    val promptFr: String,
    val exprLatex: String,
    val requiredTools: List<String>,
    val validTools: List<String>,
    val primaryTool: String,
    val transitionAr: String,
    val transitionFr: String
) {
    fun prompt(lang: String): String = if (lang == "fr") promptFr else promptAr
    fun transition(lang: String): String = if (lang == "fr") transitionFr else transitionAr
}

data class FinalBucketOption(
    val id: String,
    val labelAr: String,
    val labelFr: String,
    val colorHex: String
) {
    fun label(lang: String): String = if (lang == "fr") labelFr else labelAr
}

data class FinalValueCheck(
    val questionAr: String,
    val questionFr: String,
    val correctBucket: String,
    val options: List<FinalBucketOption>
) {
    fun question(lang: String): String = if (lang == "fr") questionFr else questionAr
}

data class MentalChainData(
    val frames: List<ChainFrame>,
    val finalCheck: FinalValueCheck?,
    val totalStages: Int
)

data class HighlightLegendItem(
    val colorHex: String,
    val ar: String,
    val fr: String
) {
    fun label(lang: String): String = if (lang == "fr") fr else ar
}

data class HighlightedFormula(
    val latex: String,
    val legend: List<HighlightLegendItem>
)

data class TwinContrastNote(
    val sourceSeed: String,
    val ar: String,
    val fr: String
) {
    fun get(lang: String): String = if (lang == "fr") fr else ar
}

data class ToolConfusionEntry(
    val expectedTool: String,
    val chosenTool: String,
    val hits: Int
)

data class OrderConfusionEntry(
    val firstTool: String,
    val secondTool: String,
    val hits: Int
)

data class ReadinessVerdict(
    val chapter: String,
    val scorePct: Int,
    val verdictCode: String, // "ready", "almost", "not_ready"
    val verdictAr: String,
    val verdictFr: String,
    val weakestTechnique: String,
    val weakestScorePct: Int,
    val firstTryPct: Int,
    val trapImmunityPct: Int,
    val trapAttempts: Int,
    val orderAccuracyPct: Int,
    val coverageDone: Int,
    val coverageTotal: Int
) {
    fun verdict(lang: String): String = if (lang == "fr") verdictFr else verdictAr
}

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
    val solvedByChapter: Map<String, Int> = emptyMap(),
    val readinessLimits: ReadinessVerdict? = null,
    val readinessSequences: ReadinessVerdict? = null,
    val toolConfusions: List<ToolConfusionEntry> = emptyList(),
    val orderConfusions: List<OrderConfusionEntry> = emptyList()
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
    val mentalChain: MentalChainData? = null,
    val highlighted: HighlightedFormula? = null,
    val twinNote: TwinContrastNote? = null,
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
    val highlighted: HighlightedFormula? = null,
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

// ==================== INTERACTIVE CAS SANDBOX ('LAB') MODELS ====================

data class SandboxAstNode(
    val id: String,
    val parent: String?,
    val path: List<Int>?,
    val scope: String,
    val label: String,
    val latex: String,
    val kind: String,
    val actions: List<String>
)

data class SandboxState(
    val exprSrepr: String,
    val varName: String,
    val pointKind: String,
    val pointSympy: String,
    val side: String,
    val exprLatex: String,
    val limitLatex: String,
    val actionLabel: String,
    val note: String,
    val noteKind: String, // "ok" | "warn" | "info" | "trap"
    val formBadge: String,
    val formStatus: String, // "indet" | "resolved" | "needs_sign" | "info"
    val formSummary: String,
    val rawJson: String,
    val interactiveLatex: String = "",
    val astNodes: List<SandboxAstNode> = emptyList(),
    val equivStatus: String = "ok", // "ok" | "bad" | "info"
    val equivBadge: String = "",
    val equivNote: String = "",
    val astJson: String = ""
)

data class SandboxOption(
    val id: String,
    val label: String,
    val scope: String = "",
    val isCorrectSign: Boolean? = null,
    val rawJson: String = "{}"
)

data class SandboxOptions(
    val hasFraction: Boolean,
    val scopes: List<SandboxOption>,
    val factorOptions: List<SandboxOption>,
    val conj2Options: List<SandboxOption>,
    val conjNOptions: List<SandboxOption>,
    val pivotOptions: List<SandboxOption>,
    val substOptions: List<SandboxOption>,
    val identityOptions: List<SandboxOption>
)

data class SandboxSessionResult(
    val seed: String,
    val technique: String,
    val difficulty: Int,
    val expectedPlan: List<String>,
    val state: SandboxState,
    val options: SandboxOptions
)

data class SandboxStepResult(
    val state: SandboxState,
    val options: SandboxOptions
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
        val violArr = if (obj.isNull("order_violation")) null else obj.optJSONArray("order_violation")
        val viol = if (violArr != null && violArr.length() >= 2) {
            violArr.optString(0) to violArr.optString(1)
        } else null
        val confList = mutableListOf<Pair<String, String>>()
        val confArr = obj.optJSONArray("confusion_pairs")
        if (confArr != null) {
            for (i in 0 until confArr.length()) {
                val p = confArr.optJSONArray(i) ?: continue
                if (p.length() >= 2) {
                    confList.add(p.optString(0) to p.optString(1))
                }
            }
        }
        return StrategyGradeResult(
            validSyntax = obj.optBoolean("valid_syntax", true),
            isCorrect = obj.optBoolean("is_correct", false),
            status = obj.optCleanString("status", "wrong_tools"),
            submitted = parseStringList(obj.optJSONArray("submitted")),
            canonicalOrder = parseStringList(obj.optJSONArray("canonical_order")),
            message = parseLocalizedMessage(obj.optJSONObject("message")),
            orderViolation = viol,
            confusionPairs = confList
        )
    }

    fun parseMentalChain(obj: JSONObject?): MentalChainData? {
        if (obj == null) return null
        val framesArr = obj.optJSONArray("frames") ?: return null
        val frames = mutableListOf<ChainFrame>()
        for (i in 0 until framesArr.length()) {
            val f = framesArr.optJSONObject(i) ?: continue
            frames.add(
                ChainFrame(
                    stageIndex = f.optInt("stage_index", i),
                    promptAr = f.optCleanString("prompt_ar"),
                    promptFr = f.optCleanString("prompt_fr"),
                    exprLatex = f.optCleanString("expr_latex"),
                    requiredTools = parseStringList(f.optJSONArray("required_tools")),
                    validTools = parseStringList(f.optJSONArray("valid_tools")),
                    primaryTool = f.optCleanString("primary_tool"),
                    transitionAr = f.optCleanString("transition_ar"),
                    transitionFr = f.optCleanString("transition_fr")
                )
            )
        }
        if (frames.isEmpty()) return null
        val fcObj = if (obj.isNull("final_check")) null else obj.optJSONObject("final_check")
        val finalCheck = fcObj?.let {
            val opts = mutableListOf<FinalBucketOption>()
            val optsArr = it.optJSONArray("options")
            if (optsArr != null) {
                for (j in 0 until optsArr.length()) {
                    val o = optsArr.optJSONObject(j) ?: continue
                    opts.add(
                        FinalBucketOption(
                            id = o.optCleanString("id"),
                            labelAr = o.optCleanString("label_ar"),
                            labelFr = o.optCleanString("label_fr"),
                            colorHex = o.optCleanString("color_hex", "#3B82F6")
                        )
                    )
                }
            }
            FinalValueCheck(
                questionAr = it.optCleanString("question_ar"),
                questionFr = it.optCleanString("question_fr"),
                correctBucket = it.optCleanString("correct_bucket"),
                options = opts
            )
        }
        return MentalChainData(frames, finalCheck, obj.optInt("total_stages", frames.size))
    }

    fun parseHighlighted(obj: JSONObject?): HighlightedFormula? {
        if (obj == null) return null
        val latex = obj.optCleanString("latex")
        if (latex.isBlank()) return null
        val legend = mutableListOf<HighlightLegendItem>()
        val lArr = obj.optJSONArray("legend")
        if (lArr != null) {
            for (i in 0 until lArr.length()) {
                val item = lArr.optJSONObject(i) ?: continue
                legend.add(
                    HighlightLegendItem(
                        colorHex = item.optCleanString("color_hex", "#3B82F6"),
                        ar = item.optCleanString("ar"),
                        fr = item.optCleanString("fr")
                    )
                )
            }
        }
        return HighlightedFormula(latex, legend)
    }

    fun parseTwinNote(obj: JSONObject?): TwinContrastNote? {
        if (obj == null) return null
        val ar = obj.optCleanString("ar")
        val fr = obj.optCleanString("fr")
        if (ar.isBlank() && fr.isBlank()) return null
        return TwinContrastNote(obj.optCleanString("source_seed"), ar, fr)
    }

    fun parseReadiness(obj: JSONObject?): ReadinessVerdict? {
        if (obj == null) return null
        return ReadinessVerdict(
            chapter = obj.optCleanString("chapter", "limits"),
            scorePct = obj.optInt("score_pct", 0),
            verdictCode = obj.optCleanString("verdict_code", "not_ready"),
            verdictAr = obj.optCleanString("verdict_ar"),
            verdictFr = obj.optCleanString("verdict_fr"),
            weakestTechnique = obj.optCleanString("weakest_technique"),
            weakestScorePct = obj.optInt("weakest_score_pct", 0),
            firstTryPct = obj.optInt("first_try_pct", 0),
            trapImmunityPct = obj.optInt("trap_immunity_pct", 0),
            trapAttempts = obj.optInt("trap_attempts", 0),
            orderAccuracyPct = obj.optInt("order_accuracy_pct", 0),
            coverageDone = obj.optInt("coverage_done", 0),
            coverageTotal = obj.optInt("coverage_total", 8)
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
        val hlObj = if (obj.isNull("highlighted")) null else obj.optJSONObject("highlighted")
        return SolutionData(
            answerLatex = obj.optCleanString("answer_latex"),
            steps = steps,
            strategy = parseStrategyBlueprint(stratObj),
            highlighted = parseHighlighted(hlObj),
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

    fun parseSandboxAstNodes(arr: JSONArray?): List<SandboxAstNode> {
        if (arr == null) return emptyList()
        val out = mutableListOf<SandboxAstNode>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val pathArr = if (o.isNull("path")) null else o.optJSONArray("path")
            val pathList = if (pathArr != null) {
                val tmp = mutableListOf<Int>()
                for (j in 0 until pathArr.length()) tmp.add(pathArr.optInt(j))
                tmp
            } else null
            val parentVal = o.optCleanString("parent").takeIf { it.isNotBlank() }
            out.add(
                SandboxAstNode(
                    id = o.optCleanString("id"),
                    parent = parentVal,
                    path = pathList,
                    scope = o.optCleanString("scope", "node"),
                    label = o.optCleanString("label"),
                    latex = o.optCleanString("latex"),
                    kind = o.optCleanString("kind"),
                    actions = parseStringList(o.optJSONArray("actions"))
                )
            )
        }
        return out
    }

    fun parseSandboxState(obj: JSONObject): SandboxState {
        return SandboxState(
            exprSrepr = obj.optCleanString("expr_srepr"),
            varName = obj.optCleanString("var_name", "x"),
            pointKind = obj.optCleanString("point_kind", "finite"),
            pointSympy = obj.optCleanString("point_sympy", "0"),
            side = obj.optCleanString("side", "both"),
            exprLatex = obj.optCleanString("expr_latex"),
            limitLatex = obj.optCleanString("limit_latex"),
            actionLabel = obj.optCleanString("action_label", "Start"),
            note = obj.optCleanString("note"),
            noteKind = obj.optCleanString("note_kind", "info"),
            formBadge = obj.optCleanString("form_badge"),
            formStatus = obj.optCleanString("form_status", "info"),
            formSummary = obj.optCleanString("form_summary"),
            rawJson = obj.toString(),
            interactiveLatex = obj.optCleanString("interactive_latex"),
            astNodes = parseSandboxAstNodes(obj.optJSONArray("ast_nodes")),
            equivStatus = obj.optCleanString("equiv_status", "info"),
            equivBadge = obj.optCleanString("equiv_badge"),
            equivNote = obj.optCleanString("equiv_note"),
            astJson = if (obj.has("ast") && !obj.isNull("ast")) obj.optJSONObject("ast")?.toString() ?: "" else ""
        )
    }

    private fun parseSandboxOptList(arr: JSONArray?): List<SandboxOption> {
        if (arr == null) return emptyList()
        val out = mutableListOf<SandboxOption>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                SandboxOption(
                    id = o.optCleanString("id"),
                    label = o.optCleanString("label"),
                    scope = o.optCleanString("scope"),
                    isCorrectSign = if (o.has("is_correct_sign") && !o.isNull("is_correct_sign")) o.optBoolean("is_correct_sign") else null,
                    rawJson = o.toString()
                )
            )
        }
        return out
    }

    fun parseSandboxOptions(obj: JSONObject?): SandboxOptions {
        if (obj == null) {
            return SandboxOptions(false, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        }
        return SandboxOptions(
            hasFraction = obj.optBoolean("has_fraction", false),
            scopes = parseSandboxOptList(obj.optJSONArray("scopes")),
            factorOptions = parseSandboxOptList(obj.optJSONArray("factor_options")),
            conj2Options = parseSandboxOptList(obj.optJSONArray("conj2_options")),
            conjNOptions = parseSandboxOptList(obj.optJSONArray("conjn_options")),
            pivotOptions = parseSandboxOptList(obj.optJSONArray("pivot_options")),
            substOptions = parseSandboxOptList(obj.optJSONArray("subst_options")),
            identityOptions = parseSandboxOptList(obj.optJSONArray("identity_options"))
        )
    }
}

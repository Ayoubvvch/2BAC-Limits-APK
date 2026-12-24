package com.ayoub.baclimits.full

import android.content.Context
import android.util.Log
import com.ayoub.baclimits.data.AstTransformResult
import com.ayoub.baclimits.data.CoachInsight
import com.ayoub.baclimits.data.OracleVerdict
import com.ayoub.baclimits.data.CurriculumCatalog
import com.ayoub.baclimits.data.CurriculumEntry
import com.ayoub.baclimits.data.ExerciseData
import com.ayoub.baclimits.data.FluencyRating
import com.ayoub.baclimits.data.LimitsJsonParser
import com.ayoub.baclimits.data.LocalizedMessage
import com.ayoub.baclimits.data.OfflineLimitsEngine
import com.ayoub.baclimits.data.OutcomeEvaluationData
import com.ayoub.baclimits.data.ReadinessVerdict
import com.ayoub.baclimits.data.SandboxSessionResult
import com.ayoub.baclimits.data.SandboxStepResult
import com.ayoub.baclimits.data.SolutionData
import com.ayoub.baclimits.data.StrategyGradeResult
import com.ayoub.baclimits.data.StrategyTool
import com.ayoub.baclimits.data.TimerState
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 100% Offline Full Edition Engine.
 * Embedded Python 3.11 + SymPy CAS + Complete adaptive.py + Mental Strategy DAG Validator.
 */
class FullPythonLimitsEngine(private val context: Context) : OfflineLimitsEngine {

    companion object {
        private const val TAG = "FullPythonLimitsEngine"
    }

    override val engineName: String = "Python 3.11 + SymPy CAS (100% Offline)"

    private val isInitialized = AtomicBoolean(false)
    private var initError: String? = null
    @Volatile
    private var cachedCatalog: Map<String, List<StrategyTool>>? = null

    init {
        Thread {
            ensurePythonInitialized()
        }.start()
    }

    override fun isReady(): Boolean = ensurePythonInitialized()

    private fun ensurePythonInitialized(): Boolean {
        if (isInitialized.get()) return true
        synchronized(this) {
            if (isInitialized.get()) return true
            try {
                if (!Python.isStarted()) {
                    Python.start(AndroidPlatform(context.applicationContext))
                }
                isInitialized.set(true)
                Log.i(TAG, "Chaquopy Python 3.11 + SymPy engine ready (100% offline).")
                return true
            } catch (e: Throwable) {
                initError = e.message
                Log.e(TAG, "Failed to start Chaquopy Python engine: ${e.message}", e)
                return false
            }
        }
    }

    private fun requireBridge() = run {
        if (!ensurePythonInitialized()) {
            throw IllegalStateException("Python + SymPy engine failed to initialize: $initError")
        }
        Python.getInstance().getModule("engine_bridge")
    }

    override fun getToolCatalog(): Map<String, List<StrategyTool>> {
        cachedCatalog?.let { return it }
        return try {
            val resStr = requireBridge().callAttr("get_tool_catalog_json").toString()
            val resJson = JSONObject(resStr)
            if (resJson.optString("status") == "ok") {
                val parsed = LimitsJsonParser.parseToolCatalog(resJson.getJSONObject("catalog"))
                if (parsed.isNotEmpty()) {
                    cachedCatalog = parsed
                    return parsed
                }
            }
            CurriculumCatalog.defaultToolCatalog()
        } catch (e: Exception) {
            Log.e(TAG, "getToolCatalog error: ${e.message}", e)
            CurriculumCatalog.defaultToolCatalog()
        }
    }

    override fun generate(
        requestedTechnique: String,
        requestedDifficulty: Int,
        explicitSeed: String?,
        chapter: String,
        masteryJson: String?,
        totalSolved: Int,
        solvedByChapterJson: String?,
        recentHistoryJson: String?,
        subPatternJson: String?,
        excludeSeedsJson: String?,
        avoidExprsJson: String?
    ): ExerciseData {
        val bridge = requireBridge()
        val resStr = bridge.callAttr(
            "generate_exercise_json",
            requestedTechnique,
            requestedDifficulty,
            explicitSeed,
            masteryJson,
            chapter,
            totalSolved,
            solvedByChapterJson,
            recentHistoryJson,
            subPatternJson,
            excludeSeedsJson,
            avoidExprsJson
        ).toString()

        val resJson = JSONObject(resStr)
        if (resJson.optString("status") != "ok") {
            val err = resJson.optString("error", "Unknown Python engine error")
            Log.e(TAG, "generate error: $err\n${resJson.optString("traceback")}")
            throw IllegalStateException("Python CAS error: $err")
        }
        return parseExercise(resJson.getJSONObject("exercise"))
    }

    override fun isValidSeed(seed: String): Boolean {
        if (!ensurePythonInitialized()) return false
        return try {
            requireBridge().callAttr("is_valid_seed", seed).toBoolean()
        } catch (e: Exception) {
            Log.e(TAG, "isValidSeed error: ${e.message}", e)
            false
        }
    }

    override fun gradeStrategy(seed: String, submittedTools: List<String>): StrategyGradeResult {
        val bridge = requireBridge()
        val resStr = bridge.callAttr(
            "grade_strategy_json",
            seed,
            JSONArray(submittedTools).toString()
        ).toString()
        val resJson = JSONObject(resStr)
        if (resJson.optString("status") != "ok") {
            val err = resJson.optString("error", "Strategy grading error")
            throw IllegalStateException("Python strategy grader error: $err")
        }
        return LimitsJsonParser.parseStrategyGrade(resJson.getJSONObject("grade"))
            ?: throw IllegalStateException("Empty grade payload")
    }

    override fun evaluateOutcome(
        baseMastery: Double,
        attemptsInTech: Int,
        difficulty: Int,
        isCorrect: Boolean,
        solutionViewed: Boolean,
        hintsUsed: Int,
        wrongAttemptsBefore: Int,
        solveTimeSec: Double,
        currentStreak: Int,
        prevConsecutiveOk: Int
    ): OutcomeEvaluationData {
        val bridge = requireBridge()
        val resStr = bridge.callAttr(
            "evaluate_outcome_json",
            baseMastery,
            attemptsInTech,
            difficulty,
            isCorrect,
            solutionViewed,
            hintsUsed,
            wrongAttemptsBefore,
            solveTimeSec,
            currentStreak,
            prevConsecutiveOk
        ).toString()
        val resJson = JSONObject(resStr)
        if (resJson.optString("status") != "ok") {
            throw IllegalStateException(resJson.optString("error", "evaluate_outcome error"))
        }
        return LimitsJsonParser.parseOutcome(resJson.getJSONObject("outcome"))
    }

    override fun classifyFluency(
        difficulty: Int,
        isCorrect: Boolean,
        solutionViewed: Boolean,
        hintsUsed: Int,
        wrongAttempts: Int,
        solveTimeSec: Double
    ): FluencyRating {
        val bridge = requireBridge()
        val resStr = bridge.callAttr(
            "classify_fluency_json",
            difficulty,
            isCorrect,
            solutionViewed,
            hintsUsed,
            wrongAttempts,
            solveTimeSec
        ).toString()
        val resJson = JSONObject(resStr)
        if (resJson.optString("status") != "ok") {
            return FluencyRating(
                code = if (solutionViewed) "revealed" else if (isCorrect) "good" else "incorrect",
                label = LocalizedMessage("", "")
            )
        }
        return LimitsJsonParser.parseFluency(resJson.getJSONObject("fluency")) ?: FluencyRating()
    }

    override fun getCurriculumStatus(
        masteryJson: String,
        totalSolved: Int,
        solvedByChapterJson: String
    ): Map<String, CurriculumEntry> {
        val bridge = requireBridge()
        val resStr = bridge.callAttr(
            "get_curriculum_status_json",
            masteryJson,
            totalSolved,
            solvedByChapterJson
        ).toString()
        val resJson = JSONObject(resStr)
        if (resJson.optString("status") != "ok") {
            return emptyMap()
        }
        return LimitsJsonParser.parseCurriculumStatus(resJson.getJSONObject("curriculum"))
    }

    override fun getHint(seed: String, hintIndex: Int): LocalizedMessage {
        val bridge = requireBridge()
        val resStr = bridge.callAttr("get_hint_json", seed, hintIndex).toString()
        val resJson = JSONObject(resStr)
        if (resJson.optString("status") != "ok") {
            throw IllegalStateException(resJson.optString("error", "Hint error"))
        }
        return LimitsJsonParser.parseLocalizedMessage(resJson.getJSONObject("hint"))
    }

    override fun generateTwin(sourceSeed: String): ExerciseData {
        val bridge = requireBridge()
        val resStr = bridge.callAttr("generate_twin_json", sourceSeed).toString()
        val resJson = JSONObject(resStr)
        if (resJson.optString("status") != "ok") {
            throw IllegalStateException(resJson.optString("error", "Twin generation error"))
        }
        return parseExercise(resJson.getJSONObject("exercise"))
    }

    override fun evaluateReadiness(
        chapter: String,
        masteryJson: String,
        recentHistoryJson: String,
        orderConfusionsJson: String
    ): ReadinessVerdict? {
        return try {
            val resStr = requireBridge().callAttr(
                "evaluate_readiness_json",
                chapter,
                masteryJson,
                recentHistoryJson,
                orderConfusionsJson
            ).toString()
            val resJson = JSONObject(resStr)
            if (resJson.optString("status") == "ok") {
                LimitsJsonParser.parseReadiness(resJson.optJSONObject("readiness"))
            } else null
        } catch (e: Exception) {
            Log.e(TAG, "evaluateReadiness error: ${e.message}", e)
            null
        }
    }

    override fun createSandbox(
        technique: String,
        difficulty: Int,
        explicitSeed: String?
    ): SandboxSessionResult {
        val bridge = requireBridge()
        val resStr = bridge.callAttr(
            "create_sandbox_json",
            technique,
            difficulty,
            explicitSeed
        ).toString()
        val resJson = JSONObject(resStr)
        if (resJson.optString("status") != "ok") {
            throw IllegalStateException(resJson.optString("error", "Sandbox init error"))
        }
        val sess = resJson.getJSONObject("session")
        val state = LimitsJsonParser.parseSandboxState(sess.getJSONObject("state"))
        val opts = LimitsJsonParser.parseSandboxOptions(resJson.optJSONObject("options"))
        return SandboxSessionResult(
            seed = sess.optString("seed"),
            technique = sess.optString("technique", technique),
            difficulty = sess.optInt("difficulty", difficulty),
            expectedPlan = LimitsJsonParser.parseStringList(sess.optJSONArray("expected_plan")),
            state = state,
            options = opts
        )
    }

    override fun createCustomSandbox(
        exprRaw: String,
        pointRaw: String,
        sideRaw: String,
        varName: String
    ): SandboxSessionResult {
        val bridge = requireBridge()
        val resStr = bridge.callAttr(
            "create_custom_sandbox_json",
            exprRaw,
            pointRaw,
            sideRaw,
            varName
        ).toString()
        val resJson = JSONObject(resStr)
        if (resJson.optString("status") != "ok") {
            throw IllegalStateException(resJson.optString("error", "Could not parse custom limit"))
        }
        val sess = resJson.getJSONObject("session")
        val state = LimitsJsonParser.parseSandboxState(sess.getJSONObject("state"))
        val opts = LimitsJsonParser.parseSandboxOptions(resJson.optJSONObject("options"))
        return SandboxSessionResult(
            seed = sess.optString("seed", "CUSTOM"),
            technique = sess.optString("technique", "custom"),
            difficulty = sess.optInt("difficulty", 0),
            expectedPlan = emptyList(),
            state = state,
            options = opts
        )
    }

    override fun applySandboxAction(
        stateJson: String,
        action: String,
        scope: String,
        optionId: String,
        optionPayloadJson: String
    ): SandboxStepResult {
        val bridge = requireBridge()
        val resStr = bridge.callAttr(
            "apply_sandbox_action_json",
            stateJson,
            action,
            scope,
            optionId,
            optionPayloadJson
        ).toString()
        val resJson = JSONObject(resStr)
        if (resJson.optString("status") != "ok") {
            throw IllegalStateException(resJson.optString("error", "Sandbox transform error"))
        }
        val state = LimitsJsonParser.parseSandboxState(resJson.getJSONObject("state"))
        val opts = LimitsJsonParser.parseSandboxOptions(resJson.optJSONObject("options"))
        return SandboxStepResult(state = state, options = opts)
    }

    override fun verifyAstStep(
        originAstJson: String,
        curAstJson: String,
        varName: String,
        targetStr: String,
        direction: String,
        subAJson: String?,
        subBJson: String?,
        isCoordSub: Boolean
    ): OracleVerdict {
        val resStr = requireBridge().callAttr(
            "verify_ast_step_json",
            originAstJson,
            curAstJson,
            varName,
            targetStr,
            direction,
            subAJson,
            subBJson,
            isCoordSub
        ).toString()
        val resJson = JSONObject(resStr)
        if (resJson.optString("status") != "ok") {
            return OracleVerdict("POINTWISE_EXACT", "≈ ?", "", resJson.optString("error"))
        }
        val v = resJson.getJSONObject("verdict")
        return OracleVerdict(
            status = v.optString("status", "POINTWISE_EXACT"),
            badge = v.optString("badge", "≈ ?"),
            counterexample = v.optString("counterexample", ""),
            note = v.optString("note", "")
        )
    }

    override fun transformAstLocal(
        fullAstJson: String,
        subAstJson: String,
        rule: String,
        varName: String,
        targetStr: String,
        direction: String,
        argRaw: String
    ): AstTransformResult {
        val resStr = requireBridge().callAttr(
            "transform_ast_local_json",
            fullAstJson,
            subAstJson,
            rule,
            varName,
            targetStr,
            direction,
            argRaw
        ).toString()
        val resJson = JSONObject(resStr)
        if (resJson.optString("status") != "ok") {
            throw IllegalStateException(resJson.optString("error", "CAS transform failed"))
        }
        return AstTransformResult(
            newSubAstJson = resJson.getJSONObject("new_sub_ast").toString(),
            label = resJson.optString("label", rule),
            note = resJson.optString("note", ""),
            noteKind = resJson.optString("note_kind", "ok"),
            evalResult = resJson.optString("eval_result", "")
        )
    }

    override fun diagnoseAstForm(
        astJson: String,
        varName: String,
        targetStr: String,
        direction: String
    ): Triple<String, String, String> {
        return try {
            val resStr = requireBridge().callAttr("diagnose_ast_json", astJson, varName, targetStr, direction).toString()
            val resJson = JSONObject(resStr)
            if (resJson.optString("status") != "ok") return Triple("Active", "info", "")
            val x = resJson.getJSONObject("xray")
            Triple(x.optString("form_badge", "Active"), x.optString("form_status", "info"), x.optString("form_summary", ""))
        } catch (_: Throwable) {
            Triple("Active", "info", "")
        }
    }

    override fun getSolution(seed: String): SolutionData {
        val bridge = requireBridge()
        val resStr = bridge.callAttr("get_solution_json", seed).toString()
        val resJson = JSONObject(resStr)
        if (resJson.optString("status") != "ok") {
            throw IllegalStateException(resJson.optString("error", "Solution error"))
        }
        return LimitsJsonParser.parseSolution(resJson.getJSONObject("solution"))
            ?: throw IllegalStateException("Empty solution payload")
    }

    private fun parseExercise(json: JSONObject): ExerciseData {
        val seed = json.getString("seed")
        val technique = json.optString("technique", "poly_factor")
        val subPattern = json.optString("sub_pattern", "")
        val chapter = json.optString("chapter", CurriculumCatalog.chapterOfTechnique(technique))
        val answerKind = json.optString("answer_kind", "constant")
        val difficulty = json.optInt("difficulty", 1)
        val fullLimitLatex = json.optString("full_limit_latex", "")
        val targetFast = json.optInt("target_fast_sec", when (difficulty) { 1 -> 8; 2 -> 14; else -> 22 })
        val targetNormal = json.optInt("target_normal_sec", when (difficulty) { 1 -> 18; 2 -> 30; else -> 45 })

        val promptObj = if (json.isNull("prompt")) null else json.optJSONObject("prompt")
        val prompt = promptObj?.let { LimitsJsonParser.parseLocalizedMessage(it) }

        val coachObj = if (json.isNull("coach")) null else json.optJSONObject("coach")
        val coach: CoachInsight? = LimitsJsonParser.parseCoach(coachObj)

        val strategyObj = if (json.isNull("strategy")) null else json.optJSONObject("strategy")
        val strategy = LimitsJsonParser.parseStrategyBlueprint(strategyObj)
        val mentalChain = LimitsJsonParser.parseMentalChain(if (json.isNull("mental_chain")) null else json.optJSONObject("mental_chain"))
        val highlighted = LimitsJsonParser.parseHighlighted(if (json.isNull("highlighted")) null else json.optJSONObject("highlighted"))
        val twinNote = LimitsJsonParser.parseTwinNote(if (json.isNull("twin_note")) null else json.optJSONObject("twin_note"))

        val hintsArr = json.optJSONArray("strategy_hints")
        val strategyHints = mutableListOf<LocalizedMessage>()
        if (hintsArr != null) {
            for (i in 0 until hintsArr.length()) {
                val h = hintsArr.optJSONObject(i) ?: continue
                strategyHints.add(LimitsJsonParser.parseLocalizedMessage(h))
            }
        } else if (strategy != null) {
            strategyHints.addAll(strategy.strategyHints)
        }

        return ExerciseData(
            seed = seed,
            technique = technique,
            subPattern = subPattern,
            difficulty = difficulty,
            fullLimitLatex = fullLimitLatex,
            totalHints = strategyHints.size,
            chapter = chapter,
            answerKind = answerKind,
            prompt = prompt,
            isRevealed = true,
            isCompleted = false,
            verifiedByCas = json.optBoolean("verified_by_cas", true),
            timer = TimerState(
                state = "running",
                elapsedSec = 0.0,
                liveElapsedSec = 0.0,
                targetFastSec = targetFast,
                targetNormalSec = targetNormal
            ),
            coach = coach,
            strategy = strategy,
            strategyHints = strategyHints,
            mentalChain = mentalChain,
            highlighted = highlighted,
            twinNote = twinNote,
            targetFastSec = targetFast,
            targetNormalSec = targetNormal
        )
    }
}

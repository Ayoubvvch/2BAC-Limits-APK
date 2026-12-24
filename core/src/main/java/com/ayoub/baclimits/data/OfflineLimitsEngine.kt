package com.ayoub.baclimits.data

/**
 * Abstraction for the embedded Python 3.11 + SymPy CAS & Adaptive Mental-Strategy engine.
 * In production, only FullPythonLimitsEngine (:app-full) is wired.
 */
interface OfflineLimitsEngine {
    val engineName: String

    fun isReady(): Boolean

    fun getToolCatalog(): Map<String, List<StrategyTool>>

    fun generate(
        requestedTechnique: String,
        requestedDifficulty: Int,
        explicitSeed: String? = null,
        chapter: String = "limits",
        masteryJson: String? = null,
        totalSolved: Int = 0,
        solvedByChapterJson: String? = null,
        recentHistoryJson: String? = null,
        subPatternJson: String? = null,
        excludeSeedsJson: String? = null,
        avoidExprsJson: String? = null
    ): ExerciseData

    fun isValidSeed(seed: String): Boolean

    fun gradeStrategy(seed: String, submittedTools: List<String>): StrategyGradeResult

    fun evaluateOutcome(
        baseMastery: Double,
        attemptsInTech: Int,
        difficulty: Int,
        isCorrect: Boolean,
        solutionViewed: Boolean,
        hintsUsed: Int,
        wrongAttemptsBefore: Int,
        solveTimeSec: Double,
        currentStreak: Int,
        prevConsecutiveOk: Int = 0
    ): OutcomeEvaluationData

    fun classifyFluency(
        difficulty: Int,
        isCorrect: Boolean,
        solutionViewed: Boolean,
        hintsUsed: Int,
        wrongAttempts: Int,
        solveTimeSec: Double
    ): FluencyRating

    fun getCurriculumStatus(
        masteryJson: String,
        totalSolved: Int,
        solvedByChapterJson: String
    ): Map<String, CurriculumEntry>

    fun getHint(seed: String, hintIndex: Int): LocalizedMessage

    fun getSolution(seed: String): SolutionData

    fun generateTwin(sourceSeed: String): ExerciseData

    fun evaluateReadiness(
        chapter: String,
        masteryJson: String,
        recentHistoryJson: String,
        orderConfusionsJson: String
    ): ReadinessVerdict?

    fun createSandbox(
        technique: String,
        difficulty: Int,
        explicitSeed: String? = null
    ): SandboxSessionResult

    fun createCustomSandbox(
        exprRaw: String,
        pointRaw: String = "0",
        sideRaw: String = "both",
        varName: String = "x"
    ): SandboxSessionResult

    fun applySandboxAction(
        stateJson: String,
        action: String,
        scope: String = "whole",
        optionId: String = "",
        optionPayloadJson: String = "{}"
    ): SandboxStepResult

    fun verifyAstStep(
        originAstJson: String,
        curAstJson: String,
        varName: String,
        targetStr: String,
        direction: String = "BOTH",
        subAJson: String? = null,
        subBJson: String? = null,
        isCoordSub: Boolean = false
    ): OracleVerdict

    fun transformAstLocal(
        fullAstJson: String,
        subAstJson: String,
        rule: String,
        varName: String,
        targetStr: String,
        direction: String = "BOTH",
        argRaw: String = ""
    ): AstTransformResult

    fun diagnoseAstForm(
        astJson: String,
        varName: String,
        targetStr: String,
        direction: String = "BOTH"
    ): Triple<String, String, String>
}

data class AstTransformResult(
    val newSubAstJson: String,
    val label: String,
    val note: String,
    val noteKind: String,
    val evalResult: String = ""
)

object OfflineLimitsEngineHolder {
    @Volatile
    private var engine: OfflineLimitsEngine? = null

    fun set(customEngine: OfflineLimitsEngine) {
        engine = customEngine
    }

    fun get(): OfflineLimitsEngine {
        return engine ?: throw IllegalStateException(
            "Full Python + SymPy engine has not been initialized."
        )
    }

    fun getOrNull(): OfflineLimitsEngine? = engine
}

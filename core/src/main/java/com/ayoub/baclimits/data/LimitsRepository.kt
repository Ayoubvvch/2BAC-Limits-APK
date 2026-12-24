package com.ayoub.baclimits.data

import android.content.Context

/**
 * 100% offline standalone repository — ZERO HTTP calls, ZERO server dependencies,
 * automatic local profile so opening the app anywhere jumps straight into training.
 */
class LimitsRepository(
    context: Context,
    val db: StudentDatabase
) {
    companion object {
        private const val PREFS_SESSION = "bac_limits_offline_prefs"
        private const val KEY_ACTIVE_USER = "active_username"
        private const val KEY_APP_LANG = "app_lang"
        private const val KEY_APP_CHAPTER = "app_chapter"
        private const val KEY_INSTANT_SIGHT = "instant_sight_mode"
        private const val KEY_SNOWFALL_ENABLED = "snowfall_enabled"
        private const val DEFAULT_PROFILE = "Ayoub"
    }

    private val prefs = context.getSharedPreferences(PREFS_SESSION, Context.MODE_PRIVATE)

    fun ensureLocalSession(): Pair<String, String> {
        val savedUser = prefs.getString(KEY_ACTIVE_USER, null)?.trim()?.takeIf { it.isNotEmpty() }
        val user = savedUser ?: db.getLastActiveStudent()?.first ?: DEFAULT_PROFILE
        val lang = "en"

        val key = db.ensureStudent(user, lang)
        prefs.edit()
            .putString(KEY_ACTIVE_USER, user)
            .putString(KEY_APP_LANG, lang)
            .apply()
        return key to lang
    }

    fun getInitialChapter(): String {
        val ch = prefs.getString(KEY_APP_CHAPTER, "limits")
        return if (ch == "sequences") "sequences" else "limits"
    }

    fun saveChapter(chapter: String) {
        prefs.edit().putString(KEY_APP_CHAPTER, if (chapter == "sequences") "sequences" else "limits").apply()
    }

    fun saveLang(username: String, lang: String) {
        prefs.edit().putString(KEY_APP_LANG, "en").apply()
        db.updateLang(username, "en")
    }

    fun isInstantSightMode(): Boolean = prefs.getBoolean(KEY_INSTANT_SIGHT, true)

    fun setInstantSightMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_INSTANT_SIGHT, enabled).apply()
    }

    fun isSnowfallEnabled(): Boolean = prefs.getBoolean(KEY_SNOWFALL_ENABLED, false)

    fun setSnowfallEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SNOWFALL_ENABLED, enabled).apply()
    }

    fun getToolCatalog(): Map<String, List<StrategyTool>> {
        val engine = OfflineLimitsEngineHolder.getOrNull()
        return if (engine != null && engine.isReady()) {
            try { engine.getToolCatalog() } catch (_: Exception) { CurriculumCatalog.defaultToolCatalog() }
        } else {
            CurriculumCatalog.defaultToolCatalog()
        }
    }

    fun stats(username: String): StudentStats {
        return db.getStats(username, OfflineLimitsEngineHolder.getOrNull())
    }

    fun resume(username: String): ResumeState {
        return db.getResumeState(username, OfflineLimitsEngineHolder.get())
    }

    fun nextExercise(
        username: String,
        chapter: String,
        technique: String,
        difficulty: Int,
        seed: String? = null,
        lang: String = "ar"
    ): Result<ExerciseData> {
        return try {
            val engine = OfflineLimitsEngineHolder.get()
            val cleanSeed = seed?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }

            val activeIncomplete = db.getActiveIncompleteSeed(username)
            if (activeIncomplete != null && cleanSeed != activeIncomplete.uppercase()) {
                return Result.failure(
                    IllegalStateException("Finish the active exercise first (verify your plan or reveal the strategy).")
                )
            }

            if (cleanSeed != null && !engine.isValidSeed(cleanSeed)) {
                return Result.failure(IllegalArgumentException("Invalid exercise seed code."))
            }

            val ctx = db.getAdaptiveContext(username)
            val generated = engine.generate(
                requestedTechnique = technique,
                requestedDifficulty = difficulty,
                explicitSeed = cleanSeed,
                chapter = chapter,
                masteryJson = ctx.masteryJson,
                totalSolved = ctx.totalSolved,
                solvedByChapterJson = ctx.solvedByChapterJson,
                recentHistoryJson = ctx.recentHistoryJson,
                subPatternJson = ctx.subPatternJson,
                excludeSeedsJson = ctx.excludeSeedsJson,
                avoidExprsJson = ctx.avoidExprsJson
            )

            val instantSight = isInstantSightMode()
            db.setActiveExercise(username, generated, revealImmediately = instantSight)

            val finalEx = generated.copy(
                isRevealed = instantSight,
                isCompleted = false,
                timer = TimerState(
                    state = if (instantSight) "running" else "ready",
                    elapsedSec = 0.0,
                    liveElapsedSec = 0.0,
                    targetFastSec = generated.targetFastSec,
                    targetNormalSec = generated.targetNormalSec
                )
            )
            Result.success(finalEx)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun startExercise(username: String, ex: ExerciseData): Result<ExerciseData> {
        return try {
            Result.success(db.startOrResumeTimer(username, ex.seed, ex))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun pauseExercise(username: String, seed: String): Result<PauseResult> {
        return try {
            Result.success(db.pauseTimer(username, seed))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun requestHint(username: String, seed: String, hintIndex: Int): Result<LocalizedMessage> {
        return try {
            if (!db.isActiveRevealed(username, seed)) {
                return Result.failure(IllegalStateException("Start exercise first"))
            }
            val hint = OfflineLimitsEngineHolder.get().getHint(seed, hintIndex)
            db.recordHintShown(username, seed, hintIndex)
            Result.success(hint)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun submitStrategy(
        username: String,
        ex: ExerciseData,
        submittedTools: List<String>,
        solveTimeSec: Double
    ): Result<SubmitStrategyResult> {
        return try {
            val engine = OfflineLimitsEngineHolder.get()
            val grade = engine.gradeStrategy(ex.seed, submittedTools)
            if (!grade.validSyntax) {
                return Result.success(
                    SubmitStrategyResult(
                        grade = grade,
                        stats = db.getStats(username, engine),
                        solution = null,
                        isCompleted = false
                    )
                )
            }
            val (fluency, timer, stats) = db.recordStrategySubmission(
                usernameKey = username,
                ex = ex,
                submittedTools = submittedTools,
                grade = grade,
                solveTimeSecOverride = solveTimeSec,
                engine = engine
            )
            val solution = if (grade.isCorrect) engine.getSolution(ex.seed) else null
            Result.success(
                SubmitStrategyResult(
                    grade = grade,
                    stats = stats,
                    solution = solution,
                    fluency = fluency,
                    timer = timer,
                    isCompleted = grade.isCorrect
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun requestSolution(username: String, ex: ExerciseData): Result<SolutionResult> {
        return try {
            val engine = OfflineLimitsEngineHolder.get()
            val solution = engine.getSolution(ex.seed)
            val (fluency, timer, stats) = db.recordSolutionRevealed(username, ex.seed, ex, engine)
            Result.success(
                SolutionResult(
                    solution = solution,
                    fluency = fluency,
                    timer = timer,
                    isCompleted = true,
                    stats = stats,
                    fullLimitLatex = ex.fullLimitLatex
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun loadTwinExercise(username: String, sourceSeed: String): Result<ExerciseData> {
        return try {
            val engine = OfflineLimitsEngineHolder.get()
            val twin = engine.generateTwin(sourceSeed)
            val instantSight = isInstantSightMode()
            db.setActiveExercise(username, twin, revealImmediately = instantSight)
            Result.success(
                twin.copy(
                    isRevealed = instantSight,
                    isCompleted = false,
                    timer = TimerState(
                        state = if (instantSight) "running" else "ready",
                        elapsedSec = 0.0,
                        liveElapsedSec = 0.0,
                        targetFastSec = twin.targetFastSec,
                        targetNormalSec = twin.targetNormalSec
                    )
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun nextBlitzExercise(
        chapter: String,
        technique: String = "adaptive",
        difficulty: Int = 0,
        username: String = ""
    ): Result<ExerciseData> {
        return try {
            val engine = OfflineLimitsEngineHolder.get()
            val normChap = if (chapter == "sequences") "sequences" else "limits"
            val chapTechs = CurriculumCatalog.techniquesForChapter(normChap)
            val chosenTech: String
            val chosenDiff: Int
            if (technique != "adaptive") {
                chosenTech = technique
                chosenDiff = if (difficulty in 1..3) difficulty else 1
            } else {
                val st = if (username.isNotBlank()) {
                    try { db.getStats(username, engine) } catch (_: Throwable) { null }
                } else null
                val unlocked = st?.masteryByTechnique
                    ?.filter { it.chapter == normChap && it.isUnlocked }
                    ?.map { it.technique }
                    .orEmpty()
                val pool = when {
                    unlocked.size >= 2 -> unlocked
                    normChap == "sequences" -> chapTechs.take(3)
                    else -> listOf("poly_factor", "sqrt_conjugate", "trig", "ln_limits")
                }
                chosenTech = pool.random()
                val chapSolved = st?.solvedByChapter?.get(normChap) ?: 0
                chosenDiff = when {
                    difficulty in 1..3 -> difficulty
                    chapSolved >= 10 -> listOf(1, 2, 2, 3).random()
                    chapSolved >= 3 -> listOf(1, 1, 2).random()
                    else -> 1
                }
            }
            val ex = engine.generate(
                requestedTechnique = chosenTech,
                requestedDifficulty = chosenDiff,
                explicitSeed = null,
                chapter = normChap
            )
            Result.success(
                ex.copy(
                    isRevealed = true,
                    isCompleted = false,
                    timer = TimerState(state = "running", elapsedSec = 0.0, liveElapsedSec = 0.0, targetFastSec = ex.targetFastSec, targetNormalSec = ex.targetNormalSec)
                )
            )
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    fun gradeBlitzStrategy(seed: String, submittedTools: List<String>): Result<StrategyGradeResult> {
        return try {
            Result.success(OfflineLimitsEngineHolder.get().gradeStrategy(seed, submittedTools))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun resetProgress(username: String): StudentStats {
        db.resetStudentProgress(username)
        return stats(username)
    }
}

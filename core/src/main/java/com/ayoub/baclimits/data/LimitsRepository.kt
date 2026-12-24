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
        private const val DEFAULT_PROFILE = "Ayoub"
    }

    private val prefs = context.getSharedPreferences(PREFS_SESSION, Context.MODE_PRIVATE)

    fun ensureLocalSession(): Pair<String, String> {
        val savedUser = prefs.getString(KEY_ACTIVE_USER, null)?.trim()?.takeIf { it.isNotEmpty() }
        val savedLang = prefs.getString(KEY_APP_LANG, null)?.takeIf { it == "ar" || it == "fr" }

        val (user, lang) = if (savedUser != null) {
            savedUser to (savedLang ?: "ar")
        } else {
            val existing = db.getLastActiveStudent()
            if (existing != null) {
                existing.first to (savedLang ?: existing.second)
            } else {
                DEFAULT_PROFILE to (savedLang ?: "ar")
            }
        }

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
        val cleanLang = if (lang == "fr") "fr" else "ar"
        prefs.edit().putString(KEY_APP_LANG, cleanLang).apply()
        db.updateLang(username, cleanLang)
    }

    fun isInstantSightMode(): Boolean = prefs.getBoolean(KEY_INSTANT_SIGHT, true)

    fun setInstantSightMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_INSTANT_SIGHT, enabled).apply()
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
                val msg = if (lang == "fr") {
                    "Terminez d'abord l'exercice en cours (vérifiez votre plan ou affichez la stratégie)."
                } else {
                    "أكمل التمرين الحالي أولاً (تحقق من خطتك أو اعرض الخطة الكاملة)."
                }
                return Result.failure(IllegalStateException(msg))
            }

            if (cleanSeed != null && !engine.isValidSeed(cleanSeed)) {
                val msg = if (lang == "fr") {
                    "Code d'exercice (Seed) invalide."
                } else {
                    "كود التمرين (Seed) غير صالح."
                }
                return Result.failure(IllegalArgumentException(msg))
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

    fun nextBlitzExercise(chapter: String, technique: String = "adaptive", difficulty: Int = 0): Result<ExerciseData> {
        return try {
            val engine = OfflineLimitsEngineHolder.get()
            val ex = engine.generate(
                requestedTechnique = technique,
                requestedDifficulty = difficulty,
                explicitSeed = null,
                chapter = chapter
            )
            Result.success(
                ex.copy(
                    isRevealed = true,
                    isCompleted = false,
                    timer = TimerState(state = "running", elapsedSec = 0.0, liveElapsedSec = 0.0, targetFastSec = ex.targetFastSec, targetNormalSec = ex.targetNormalSec)
                )
            )
        } catch (e: Exception) {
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

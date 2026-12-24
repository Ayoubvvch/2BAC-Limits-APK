package com.ayoub.baclimits.ui

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import com.ayoub.baclimits.data.CurriculumCatalog
import com.ayoub.baclimits.data.ExerciseData
import com.ayoub.baclimits.data.FluencyRating
import com.ayoub.baclimits.data.LimitsRepository
import com.ayoub.baclimits.data.LocalizedMessage
import com.ayoub.baclimits.data.OfflineLimitsEngineHolder
import com.ayoub.baclimits.data.SolutionData
import com.ayoub.baclimits.data.StrategyGradeResult
import com.ayoub.baclimits.data.StrategyTool
import com.ayoub.baclimits.data.StudentDatabase
import com.ayoub.baclimits.data.StudentStats
import com.ayoub.baclimits.ui.i18n.AppStrings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.Executors

enum class MainTab {
    Practice,
    Progress,
    History,
    Settings
}

enum class HistoryFilter {
    All,
    Correct,
    Wrong,
    Pending
}

data class BacLimitsUiState(
    val lang: String = "ar",
    val selectedTab: MainTab = MainTab.Practice,
    val username: String = "ayoub",
    val displayName: String = "Ayoub",
    val isInitializingEngine: Boolean = true,
    val engineError: String? = null,
    val toolCatalog: Map<String, List<StrategyTool>> = CurriculumCatalog.defaultToolCatalog(),
    val stats: StudentStats? = null,
    val selectedChapter: String = "limits",
    val selectedTechnique: String = "adaptive",
    val selectedDifficulty: Int = 0,
    val instantSightMode: Boolean = true,
    val exercise: ExerciseData? = null,
    val selectedTools: List<String> = emptyList(),
    val hintsShown: List<LocalizedMessage> = emptyList(),
    val lastGrade: StrategyGradeResult? = null,
    val solution: SolutionData? = null,
    val showProofExpanded: Boolean = false,
    val currentFluency: FluencyRating? = null,
    val chronoDisplaySec: Double = 0.0,
    val isLoadingExercise: Boolean = false,
    val isStartingExercise: Boolean = false,
    val isPausingExercise: Boolean = false,
    val isSubmitting: Boolean = false,
    val isLoadingHint: Boolean = false,
    val isLoadingSolution: Boolean = false,
    val snackbarMessage: String? = null,
    val showTechniqueSheet: Boolean = false,
    val showDifficultySheet: Boolean = false,
    val showSeedDialog: Boolean = false,
    val showToolGuideSheet: Boolean = false,
    val showResetDialog: Boolean = false,
    val fullscreenFormulaLatex: String? = null,
    val historyFilter: HistoryFilter = HistoryFilter.All
) {
    val isFocusLocked: Boolean get() = exercise != null && !exercise.isCompleted
    val toolsForActiveChapter: List<StrategyTool>
        get() = toolCatalog[selectedChapter] ?: CurriculumCatalog.defaultToolCatalog()[selectedChapter].orEmpty()

    fun toolById(id: String): StrategyTool? {
        return toolCatalog.values.asSequence().flatten().firstOrNull { it.id == id }
    }
}

class BacLimitsViewModel(application: Application) : AndroidViewModel(application) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor()

    private val db = StudentDatabase(application)
    private val repo = LimitsRepository(application, db)

    private val _uiState = MutableStateFlow(BacLimitsUiState())
    val uiState: StateFlow<BacLimitsUiState> = _uiState.asStateFlow()

    private var timerBaseElapsedSec: Double = 0.0
    private var timerAnchorMs: Long? = null

    private val timerTickRunnable = object : Runnable {
        override fun run() {
            val anchor = timerAnchorMs ?: return
            val ex = _uiState.value.exercise ?: return
            if (ex.timer.state != "running" || ex.isCompleted) {
                timerAnchorMs = null
                return
            }
            val elapsed = timerBaseElapsedSec + ((SystemClock.elapsedRealtime() - anchor).coerceAtLeast(0L) / 1000.0)
            _uiState.update { it.copy(chronoDisplaySec = elapsed) }
            mainHandler.postDelayed(this, 200L)
        }
    }

    init {
        val (userKey, lang) = repo.ensureLocalSession()
        val initialChapter = repo.getInitialChapter()
        val instantSight = repo.isInstantSightMode()
        val initialStats = db.getStats(userKey, null)

        _uiState.update {
            it.copy(
                lang = lang,
                username = userKey,
                displayName = initialStats.displayName.ifBlank { "Ayoub" },
                selectedChapter = initialChapter,
                instantSightMode = instantSight,
                stats = initialStats,
                isInitializingEngine = true
            )
        }

        bootstrapOfflineEngine(userKey, lang, initialChapter)
    }

    private fun bootstrapOfflineEngine(userKey: String, lang: String, initialChapter: String) {
        ioExecutor.execute {
            try {
                val engine = OfflineLimitsEngineHolder.get()
                if (!engine.isReady()) {
                    throw IllegalStateException("Embedded Python + SymPy engine could not initialize.")
                }
                val catalog = repo.getToolCatalog()
                val freshStats = repo.stats(userKey)
                val resume = repo.resume(userKey)

                if (resume.hasExercise && resume.exercise != null) {
                    val ex = resume.exercise
                    mainHandler.post {
                        _uiState.update {
                            it.copy(
                                isInitializingEngine = false,
                                engineError = null,
                                toolCatalog = catalog,
                                stats = freshStats,
                                selectedChapter = ex.chapter,
                                exercise = ex,
                                selectedTools = resume.selectedTools,
                                hintsShown = resume.hints,
                                lastGrade = resume.lastGrade,
                                solution = resume.solution,
                                showProofExpanded = false,
                                currentFluency = resume.fluency
                            )
                        }
                        syncTimerFromExercise(ex)
                    }
                } else {
                    val exRes = repo.nextExercise(
                        username = userKey,
                        chapter = initialChapter,
                        technique = "adaptive",
                        difficulty = 0,
                        seed = null,
                        lang = lang
                    )
                    val loadedEx = exRes.getOrNull()
                    val postStats = repo.stats(userKey)
                    mainHandler.post {
                        _uiState.update {
                            it.copy(
                                isInitializingEngine = false,
                                engineError = exRes.exceptionOrNull()?.message,
                                toolCatalog = catalog,
                                stats = postStats,
                                selectedChapter = loadedEx?.chapter ?: initialChapter,
                                exercise = loadedEx,
                                selectedTools = emptyList(),
                                hintsShown = emptyList(),
                                lastGrade = null,
                                solution = null,
                                showProofExpanded = false,
                                currentFluency = null
                            )
                        }
                        syncTimerFromExercise(loadedEx)
                    }
                }
            } catch (e: Throwable) {
                mainHandler.post {
                    _uiState.update {
                        it.copy(
                            isInitializingEngine = false,
                            engineError = e.message ?: "Offline engine startup failed"
                        )
                    }
                }
            }
        }
    }

    fun retryBootstrap() {
        val st = _uiState.value
        _uiState.update { it.copy(isInitializingEngine = true, engineError = null) }
        bootstrapOfflineEngine(st.username, st.lang, st.selectedChapter)
    }

    private fun syncTimerFromExercise(ex: ExerciseData?) {
        mainHandler.removeCallbacks(timerTickRunnable)
        if (ex == null) {
            timerBaseElapsedSec = 0.0
            timerAnchorMs = null
            _uiState.update { it.copy(chronoDisplaySec = 0.0) }
            return
        }
        val t = ex.timer
        val base = if (t.state == "running") t.liveElapsedSec.coerceAtLeast(t.elapsedSec) else t.elapsedSec
        timerBaseElapsedSec = base
        if (t.state == "running" && !ex.isCompleted) {
            timerAnchorMs = SystemClock.elapsedRealtime()
            _uiState.update { it.copy(chronoDisplaySec = base) }
            mainHandler.postDelayed(timerTickRunnable, 200L)
        } else {
            timerAnchorMs = null
            _uiState.update { it.copy(chronoDisplaySec = base) }
        }
    }

    private fun currentSolveTimeSec(): Double {
        val anchor = timerAnchorMs
        return if (anchor != null) {
            timerBaseElapsedSec + ((SystemClock.elapsedRealtime() - anchor).coerceAtLeast(0L) / 1000.0)
        } else {
            _uiState.value.chronoDisplaySec
        }
    }

    fun onAppPaused() {
        val st = _uiState.value
        val ex = st.exercise ?: return
        if (ex.isRevealed && !ex.isCompleted && ex.timer.state == "running") {
            pauseOrResumeChrono()
        }
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(selectedTab = tab) }
        if (tab == MainTab.Progress || tab == MainTab.History) {
            refreshStatsSilently()
        }
    }

    fun setHistoryFilter(filter: HistoryFilter) {
        _uiState.update { it.copy(historyFilter = filter) }
    }

    fun clearSnackbar() = _uiState.update { it.copy(snackbarMessage = null) }
    fun showSnackbar(msg: String) = _uiState.update { it.copy(snackbarMessage = msg) }
    fun setShowTechniqueSheet(show: Boolean) = _uiState.update { it.copy(showTechniqueSheet = show) }
    fun setShowDifficultySheet(show: Boolean) = _uiState.update { it.copy(showDifficultySheet = show) }
    fun setShowSeedDialog(show: Boolean) = _uiState.update { it.copy(showSeedDialog = show) }
    fun setShowToolGuideSheet(show: Boolean) = _uiState.update { it.copy(showToolGuideSheet = show) }
    fun setShowResetDialog(show: Boolean) = _uiState.update { it.copy(showResetDialog = show) }
    fun openFullscreenFormula(latex: String) = _uiState.update { it.copy(fullscreenFormulaLatex = latex) }
    fun closeFullscreenFormula() = _uiState.update { it.copy(fullscreenFormulaLatex = null) }
    fun toggleProofExpanded() = _uiState.update { it.copy(showProofExpanded = !it.showProofExpanded) }

    fun toggleLanguage() {
        val st = _uiState.value
        val next = if (st.lang == "ar") "fr" else "ar"
        repo.saveLang(st.username, next)
        _uiState.update { it.copy(lang = next) }
    }

    fun setInstantSightMode(enabled: Boolean) {
        repo.setInstantSightMode(enabled)
        _uiState.update { it.copy(instantSightMode = enabled) }
    }

    private fun checkFocusLockBlocked(targetSeed: String? = null): Boolean {
        val st = _uiState.value
        val activeEx = st.exercise
        if (activeEx != null && !activeEx.isCompleted) {
            if (!targetSeed.isNullOrBlank() && targetSeed.equals(activeEx.seed, ignoreCase = true)) {
                return false
            }
            val msg = AppStrings.forLang(st.lang).focusLockSwitchBlocked
            _uiState.update {
                it.copy(
                    snackbarMessage = msg,
                    showTechniqueSheet = false,
                    showDifficultySheet = false,
                    showSeedDialog = false
                )
            }
            return true
        }
        return false
    }

    fun selectChapter(chapter: String) {
        val normalized = if (chapter == "sequences") "sequences" else "limits"
        if (normalized == _uiState.value.selectedChapter && _uiState.value.exercise != null) return
        if (checkFocusLockBlocked()) return
        repo.saveChapter(normalized)
        _uiState.update {
            it.copy(
                selectedChapter = normalized,
                selectedTechnique = "adaptive",
                selectedTools = emptyList()
            )
        }
        loadNextExercise(chapter = normalized, technique = "adaptive", difficulty = _uiState.value.selectedDifficulty, seed = null)
    }

    fun selectTechniqueAndLoad(technique: String) {
        if (checkFocusLockBlocked()) return
        val nextChapter = if (technique == "adaptive") {
            _uiState.value.selectedChapter
        } else {
            CurriculumCatalog.chapterOfTechnique(technique)
        }
        repo.saveChapter(nextChapter)
        _uiState.update {
            it.copy(
                selectedChapter = nextChapter,
                selectedTechnique = technique,
                showTechniqueSheet = false,
                selectedTools = emptyList()
            )
        }
        loadNextExercise(chapter = nextChapter, technique = technique, difficulty = _uiState.value.selectedDifficulty, seed = null)
    }

    fun selectDifficultyAndLoad(difficulty: Int) {
        if (checkFocusLockBlocked()) return
        _uiState.update { it.copy(selectedDifficulty = difficulty, showDifficultySheet = false) }
        loadNextExercise(chapter = _uiState.value.selectedChapter, technique = _uiState.value.selectedTechnique, difficulty = difficulty, seed = null)
    }

    fun loadNextExercise(
        chapter: String = _uiState.value.selectedChapter,
        technique: String = _uiState.value.selectedTechnique,
        difficulty: Int = _uiState.value.selectedDifficulty,
        seed: String? = null
    ) {
        val st = _uiState.value
        val currentEx = st.exercise
        if (!seed.isNullOrBlank() && currentEx != null && seed.equals(currentEx.seed, ignoreCase = true)) {
            _uiState.update { it.copy(showSeedDialog = false, selectedTab = MainTab.Practice) }
            return
        }
        if (checkFocusLockBlocked(seed)) return
        if (st.isLoadingExercise || st.isInitializingEngine) return

        _uiState.update {
            it.copy(
                isLoadingExercise = true,
                showSeedDialog = false,
                selectedTab = MainTab.Practice
            )
        }

        ioExecutor.execute {
            val res = repo.nextExercise(st.username, chapter, technique, difficulty, seed, st.lang)
            val freshStats = repo.stats(st.username)
            mainHandler.post {
                res.onSuccess { ex ->
                    repo.saveChapter(ex.chapter)
                    _uiState.update {
                        it.copy(
                            isLoadingExercise = false,
                            selectedChapter = ex.chapter,
                            exercise = ex,
                            selectedTools = emptyList(),
                            hintsShown = emptyList(),
                            lastGrade = null,
                            solution = null,
                            showProofExpanded = false,
                            currentFluency = null,
                            stats = freshStats
                        )
                    }
                    syncTimerFromExercise(ex)
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingExercise = false,
                            snackbarMessage = err.message ?: "Error generating exercise"
                        )
                    }
                }
            }
        }
    }

    fun startExercise() {
        val st = _uiState.value
        val ex = st.exercise ?: return
        if (st.isStartingExercise || ex.isRevealed) return
        _uiState.update { it.copy(isStartingExercise = true) }
        ioExecutor.execute {
            val res = repo.startExercise(st.username, ex)
            mainHandler.post {
                res.onSuccess { started ->
                    _uiState.update { it.copy(isStartingExercise = false, exercise = started) }
                    syncTimerFromExercise(started)
                }.onFailure { err ->
                    _uiState.update { it.copy(isStartingExercise = false, snackbarMessage = err.message) }
                }
            }
        }
    }

    fun pauseOrResumeChrono() {
        val st = _uiState.value
        val ex = st.exercise ?: return
        if (st.isPausingExercise || !ex.isRevealed || ex.isCompleted) return
        val isPaused = ex.timer.state == "paused"
        _uiState.update { it.copy(isPausingExercise = true) }
        ioExecutor.execute {
            if (isPaused) {
                val res = repo.startExercise(st.username, ex)
                mainHandler.post {
                    res.onSuccess { resumed ->
                        _uiState.update { it.copy(isPausingExercise = false, exercise = resumed) }
                        syncTimerFromExercise(resumed)
                    }.onFailure {
                        _uiState.update { it.copy(isPausingExercise = false) }
                    }
                }
            } else {
                val res = repo.pauseExercise(st.username, ex.seed)
                mainHandler.post {
                    res.onSuccess { paused ->
                        val updated = ex.copy(isRevealed = paused.isRevealed, isCompleted = paused.isCompleted, timer = paused.timer)
                        _uiState.update { it.copy(isPausingExercise = false, exercise = updated) }
                        syncTimerFromExercise(updated)
                    }.onFailure {
                        _uiState.update { it.copy(isPausingExercise = false) }
                    }
                }
            }
        }
    }

    fun toggleToolSelection(toolId: String) {
        val st = _uiState.value
        val ex = st.exercise ?: return
        if (!ex.isRevealed || ex.isCompleted) return

        // Resume timer automatically when student interacts after a wrong retry pause
        if (ex.timer.state == "paused") {
            pauseOrResumeChrono()
        }

        _uiState.update { cur ->
            val list = cur.selectedTools
            val next = if (toolId in list) list - toolId else list + toolId
            cur.copy(selectedTools = next)
        }
    }

    fun moveToolEarlier(toolId: String) {
        _uiState.update { cur ->
            val list = cur.selectedTools.toMutableList()
            val idx = list.indexOf(toolId)
            if (idx > 0) {
                list[idx] = list[idx - 1]
                list[idx - 1] = toolId
            }
            cur.copy(selectedTools = list)
        }
    }

    fun moveToolLater(toolId: String) {
        _uiState.update { cur ->
            val list = cur.selectedTools.toMutableList()
            val idx = list.indexOf(toolId)
            if (idx in 0 until list.lastIndex) {
                list[idx] = list[idx + 1]
                list[idx + 1] = toolId
            }
            cur.copy(selectedTools = list)
        }
    }

    fun removeSelectedTool(toolId: String) {
        _uiState.update { cur -> cur.copy(selectedTools = cur.selectedTools - toolId) }
    }

    fun clearSelectedTools() {
        _uiState.update { it.copy(selectedTools = emptyList()) }
    }

    fun requestNextHint() {
        val st = _uiState.value
        val ex = st.exercise ?: return
        if (!ex.isRevealed || ex.isCompleted) return
        val idx = st.hintsShown.size
        if (st.isLoadingHint || idx >= ex.totalHints) return
        _uiState.update { it.copy(isLoadingHint = true) }
        ioExecutor.execute {
            val res = repo.requestHint(st.username, ex.seed, idx)
            mainHandler.post {
                res.onSuccess { hint ->
                    _uiState.update { it.copy(isLoadingHint = false, hintsShown = it.hintsShown + hint) }
                }.onFailure { err ->
                    _uiState.update { it.copy(isLoadingHint = false, snackbarMessage = err.message) }
                }
            }
        }
    }

    fun submitStrategy() {
        val st = _uiState.value
        val ex = st.exercise ?: return
        if (!ex.isRevealed || ex.isCompleted || st.isSubmitting || st.selectedTools.isEmpty()) return

        val elapsed = currentSolveTimeSec()
        val chosen = st.selectedTools
        _uiState.update { it.copy(isSubmitting = true) }

        ioExecutor.execute {
            val res = repo.submitStrategy(st.username, ex, chosen, elapsed)
            mainHandler.post {
                res.onSuccess { sr ->
                    val completedNow = sr.isCompleted || sr.grade.isCorrect
                    val nextTimer = sr.timer ?: ex.timer.copy(
                        state = if (completedNow) "completed" else "paused",
                        elapsedSec = elapsed,
                        liveElapsedSec = elapsed
                    )
                    val updatedEx = ex.copy(isCompleted = completedNow, timer = nextTimer)
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            exercise = updatedEx,
                            lastGrade = sr.grade,
                            stats = sr.stats ?: it.stats,
                            solution = sr.solution ?: it.solution,
                            showProofExpanded = false,
                            currentFluency = sr.fluency ?: it.currentFluency
                        )
                    }
                    syncTimerFromExercise(updatedEx)
                }.onFailure { err ->
                    _uiState.update { it.copy(isSubmitting = false, snackbarMessage = err.message) }
                }
            }
        }
    }

    fun revealSolution() {
        val st = _uiState.value
        val ex = st.exercise ?: return
        if (!ex.isRevealed || st.isLoadingSolution || st.solution != null) return
        _uiState.update { it.copy(isLoadingSolution = true) }
        ioExecutor.execute {
            val res = repo.requestSolution(st.username, ex)
            mainHandler.post {
                res.onSuccess { sr ->
                    val updatedEx = ex.copy(
                        isCompleted = true,
                        timer = sr.timer ?: ex.timer.copy(state = "completed")
                    )
                    _uiState.update {
                        it.copy(
                            isLoadingSolution = false,
                            exercise = updatedEx,
                            solution = sr.solution,
                            showProofExpanded = false,
                            stats = sr.stats ?: it.stats,
                            currentFluency = sr.fluency ?: it.currentFluency
                        )
                    }
                    syncTimerFromExercise(updatedEx)
                }.onFailure { err ->
                    _uiState.update { it.copy(isLoadingSolution = false, snackbarMessage = err.message) }
                }
            }
        }
    }

    fun refreshStatsSilently() {
        val user = _uiState.value.username
        ioExecutor.execute {
            val fresh = repo.stats(user)
            mainHandler.post {
                _uiState.update { it.copy(stats = fresh) }
            }
        }
    }

    fun resetProgress() {
        val st = _uiState.value
        val msg = AppStrings.forLang(st.lang).progressResetDone
        _uiState.update { it.copy(showResetDialog = false) }
        syncTimerFromExercise(null)
        ioExecutor.execute {
            val freshStats = repo.resetProgress(st.username)
            val exRes = repo.nextExercise(st.username, st.selectedChapter, "adaptive", 0, null, st.lang)
            val freshEx = exRes.getOrNull()
            val afterStats = repo.stats(st.username)
            mainHandler.post {
                _uiState.update {
                    it.copy(
                        selectedTechnique = "adaptive",
                        selectedDifficulty = 0,
                        exercise = freshEx,
                        selectedTools = emptyList(),
                        hintsShown = emptyList(),
                        lastGrade = null,
                        solution = null,
                        showProofExpanded = false,
                        currentFluency = null,
                        stats = afterStats.takeIf { s -> s.masteryByTechnique.isNotEmpty() } ?: freshStats,
                        snackbarMessage = msg
                    )
                }
                syncTimerFromExercise(freshEx)
            }
        }
    }

    override fun onCleared() {
        mainHandler.removeCallbacks(timerTickRunnable)
        ioExecutor.shutdownNow()
        super.onCleared()
    }
}

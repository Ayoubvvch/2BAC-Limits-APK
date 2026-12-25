package com.ayoub.baclimits.ui

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import com.ayoub.baclimits.data.CurriculumCatalog
import com.ayoub.baclimits.data.ExerciseData
import com.ayoub.baclimits.data.Expr
import com.ayoub.baclimits.data.FluencyRating
import com.ayoub.baclimits.data.LimitAstState
import com.ayoub.baclimits.data.LimitDir
import com.ayoub.baclimits.data.LimitsRepository
import com.ayoub.baclimits.data.LocalizedMessage
import com.ayoub.baclimits.data.MathAstDrag
import com.ayoub.baclimits.data.MathAstJson
import com.ayoub.baclimits.data.MathAstOps
import com.ayoub.baclimits.data.OfflineLimitsEngineHolder
import com.ayoub.baclimits.data.OracleVerdict
import com.ayoub.baclimits.data.SandboxOptions
import com.ayoub.baclimits.data.toCleanKaTeX
import org.json.JSONObject
import com.ayoub.baclimits.data.SandboxState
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
    Lab,
    Progress,
    History,
    Settings
}

data class LabBranch(
    val id: Int,
    val medal: String,
    val steps: Int,
    val finalResult: String,
    val actions: List<String>
)

data class LabUiState(
    val technique: String = "poly_factor",
    val difficulty: Int = 1,
    val seed: String = "",
    val expectedPlan: List<String> = emptyList(),
    val history: List<SandboxState> = emptyList(),
    val optionsHistory: List<SandboxOptions> = emptyList(),
    val astHistory: List<LimitAstState?> = emptyList(),
    val originAst: LimitAstState? = null,
    val oracleHistory: List<OracleVerdict?> = emptyList(),
    val cursor: Int = -1,
    val options: SandboxOptions = SandboxOptions(false, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()),
    val showExpectedPlan: Boolean = false,
    val isBusy: Boolean = false,
    val error: String? = null,
    val shieldShatterEvent: Int = 0,
    val completedResult: String? = null,
    val completedMedal: String? = null,
    val completedMedalDesc: String? = null,
    val savedBranches: List<LabBranch> = emptyList()
) {
    val currentState: SandboxState?
        get() = history.getOrNull(cursor)
    val currentAst: LimitAstState?
        get() = astHistory.getOrNull(cursor)
    val currentOracle: OracleVerdict?
        get() = oracleHistory.getOrNull(cursor)
}

enum class HistoryFilter {
    All,
    Correct,
    Wrong,
    Pending
}

enum class PracticeMode {
    Plan,   // v2.0 DAG Ordered Pipeline Builder
    Chain,  // v2.1 Live Mental Transformation Chain + Final Sign Check
    Blitz   // v2.1 60s Reflex Sprint Arena
}

data class BlitzState(
    val active: Boolean = false,
    val finished: Boolean = false,
    val remainingSec: Int = 60,
    val score: Int = 0,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val correctCount: Int = 0,
    val attemptCount: Int = 0,
    val fastestSec: Double? = null,
    val totalTimeSec: Double = 0.0,
    val lastFeedback: String? = null,
    val lastFeedbackCorrect: Boolean? = null,
    val currentExercise: ExerciseData? = null,
    val selectedTools: List<String> = emptyList(),
    val questionStartedMs: Long = 0L
)

data class BacLimitsUiState(
    val lang: String = "en",
    val selectedTab: MainTab = MainTab.Practice,
    val practiceMode: PracticeMode = PracticeMode.Chain,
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
    val snowfallEnabled: Boolean = false,
    val exercise: ExerciseData? = null,
    val selectedTools: List<String> = emptyList(),
    val hintsShown: List<LocalizedMessage> = emptyList(),
    val lastGrade: StrategyGradeResult? = null,
    val solution: SolutionData? = null,
    val showProofExpanded: Boolean = false,
    val showHighlighted: Boolean = true,
    val currentFluency: FluencyRating? = null,
    val chronoDisplaySec: Double = 0.0,
    // Mental Chain state
    val chainStageIndex: Int = 0,
    val chainPickedInStage: List<String> = emptyList(),
    val chainAtFinalCheck: Boolean = false,
    val chainFeedbackMsg: String? = null,
    val chainFeedbackCorrect: Boolean? = null,
    val chainWrongCount: Int = 0,
    // Blitz 60s state
    val blitz: BlitzState = BlitzState(),
    // Free Sandbox Lab state (zero timer, zero score, zero Focus Lock)
    val lab: LabUiState = LabUiState(),
    val showLabSeedDialog: Boolean = false,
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
    val isFocusLocked: Boolean
        get() = practiceMode != PracticeMode.Blitz && exercise != null && !exercise.isCompleted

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
    private var blitzEndMs: Long = 0L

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

    private val blitzTickRunnable = object : Runnable {
        override fun run() {
            val bz = _uiState.value.blitz
            if (!bz.active) return
            val rem = ((blitzEndMs - SystemClock.elapsedRealtime()) / 1000L).toInt().coerceAtLeast(0)
            if (rem <= 0) {
                _uiState.update { it.copy(blitz = it.blitz.copy(active = false, finished = true, remainingSec = 0)) }
                return
            }
            _uiState.update { it.copy(blitz = it.blitz.copy(remainingSec = rem)) }
            mainHandler.postDelayed(this, 250L)
        }
    }

    init {
        val (userKey, lang) = repo.ensureLocalSession()
        val initialChapter = repo.getInitialChapter()
        val instantSight = repo.isInstantSightMode()
        val snowfall = repo.isSnowfallEnabled()
        val initialStats = db.getStats(userKey, null)

        _uiState.update {
            it.copy(
                lang = lang,
                username = userKey,
                displayName = initialStats.displayName.ifBlank { "Ayoub" },
                selectedChapter = initialChapter,
                instantSightMode = instantSight,
                snowfallEnabled = snowfall,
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
                                currentFluency = resume.fluency,
                                chainStageIndex = 0,
                                chainPickedInStage = emptyList(),
                                chainAtFinalCheck = false,
                                chainFeedbackMsg = null,
                                chainFeedbackCorrect = null,
                                chainWrongCount = 0
                            )
                        }
                        syncTimerFromExercise(ex)
                    }
                } else {
                    val exRes = repo.nextExercise(userKey, initialChapter, "adaptive", 0, null, lang)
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
                                currentFluency = null,
                                chainStageIndex = 0,
                                chainPickedInStage = emptyList(),
                                chainAtFinalCheck = false,
                                chainFeedbackMsg = null,
                                chainFeedbackCorrect = null,
                                chainWrongCount = 0
                            )
                        }
                        syncTimerFromExercise(loadedEx)
                    }
                }
            } catch (e: Throwable) {
                mainHandler.post {
                    _uiState.update {
                        it.copy(isInitializingEngine = false, engineError = e.message ?: "Offline engine startup failed")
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
        if (ex == null || _uiState.value.practiceMode == PracticeMode.Blitz) {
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
        if (st.blitz.active) {
            mainHandler.removeCallbacks(blitzTickRunnable)
            _uiState.update { it.copy(blitz = it.blitz.copy(active = false, finished = true)) }
            return
        }
        val ex = st.exercise ?: return
        if (ex.isRevealed && !ex.isCompleted && ex.timer.state == "running") {
            pauseOrResumeChrono()
        }
    }

    fun selectPracticeMode(mode: PracticeMode) {
        if (mode == _uiState.value.practiceMode) return
        if (mode != PracticeMode.Blitz && _uiState.value.blitz.active) {
            mainHandler.removeCallbacks(blitzTickRunnable)
        }
        _uiState.update {
            it.copy(
                practiceMode = mode,
                chainFeedbackMsg = null,
                chainFeedbackCorrect = null,
                blitz = if (mode == PracticeMode.Blitz) BlitzState() else it.blitz.copy(active = false)
            )
        }
        if (mode != PracticeMode.Blitz) {
            syncTimerFromExercise(_uiState.value.exercise)
        } else {
            mainHandler.removeCallbacks(timerTickRunnable)
        }
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(selectedTab = tab) }
        if (tab == MainTab.Progress || tab == MainTab.History) {
            refreshStatsSilently()
        } else if (tab == MainTab.Lab && _uiState.value.lab.currentState == null && !_uiState.value.lab.isBusy) {
            loadLabSession(seed = null)
        }
    }

    // ==================== INTERACTIVE CAS SANDBOX ('LAB') ACTIONS ====================

    fun setShowLabSeedDialog(show: Boolean) = _uiState.update { it.copy(showLabSeedDialog = show) }

    fun selectLabTechnique(technique: String) {
        _uiState.update { it.copy(lab = it.lab.copy(technique = technique)) }
        loadLabSession(technique = technique, difficulty = _uiState.value.lab.difficulty, seed = null)
    }

    fun selectLabDifficulty(difficulty: Int) {
        _uiState.update { it.copy(lab = it.lab.copy(difficulty = difficulty)) }
        loadLabSession(technique = _uiState.value.lab.technique, difficulty = difficulty, seed = null)
    }

    fun openExerciseInLab(seed: String) {
        _uiState.update { it.copy(selectedTab = MainTab.Lab, showLabSeedDialog = false) }
        loadLabSession(seed = seed)
    }

    fun loadLabSession(
        technique: String = _uiState.value.lab.technique,
        difficulty: Int = _uiState.value.lab.difficulty,
        seed: String? = null
    ) {
        _uiState.update { it.copy(showLabSeedDialog = false, lab = it.lab.copy(isBusy = true, error = null, showExpectedPlan = false)) }
        ioExecutor.execute {
            try {
                val res = OfflineLimitsEngineHolder.get().createSandbox(
                    technique = technique,
                    difficulty = difficulty,
                    explicitSeed = seed
                )
                mainHandler.post {
                    val initAst = buildLimitAst(res.state)
                    val initOracle = OracleVerdict("POINTWISE_EXACT", "≈ Exact ✓", "", "")
                    _uiState.update {
                        it.copy(
                            lab = it.lab.copy(
                                technique = res.technique,
                                difficulty = res.difficulty,
                                seed = res.seed,
                                expectedPlan = res.expectedPlan,
                                history = listOf(res.state),
                                optionsHistory = listOf(res.options),
                                astHistory = listOf(initAst),
                                originAst = initAst,
                                oracleHistory = listOf(initOracle),
                                cursor = 0,
                                options = res.options,
                                showExpectedPlan = false,
                                isBusy = false,
                                error = null,
                                completedResult = null,
                                completedMedal = null,
                                completedMedalDesc = null,
                                savedBranches = emptyList()
                            )
                        )
                    }
                }
            } catch (t: Throwable) {
                mainHandler.post {
                    _uiState.update {
                        it.copy(lab = it.lab.copy(isBusy = false, error = t.message ?: "Could not load Sandbox exercise"))
                    }
                }
            }
        }
    }

    fun loadCustomLabLimit(exprRaw: String, pointRaw: String, sideRaw: String, varName: String) {
        _uiState.update { it.copy(showLabSeedDialog = false, lab = it.lab.copy(isBusy = true, error = null, showExpectedPlan = false)) }
        ioExecutor.execute {
            try {
                val res = OfflineLimitsEngineHolder.get().createCustomSandbox(
                    exprRaw = exprRaw,
                    pointRaw = pointRaw,
                    sideRaw = sideRaw,
                    varName = varName
                )
                mainHandler.post {
                    val initAst = buildLimitAst(res.state)
                    val initOracle = OracleVerdict("POINTWISE_EXACT", "≈ Exact ✓", "", "")
                    _uiState.update {
                        it.copy(
                            lab = it.lab.copy(
                                technique = res.technique,
                                difficulty = res.difficulty,
                                seed = res.seed,
                                expectedPlan = emptyList(),
                                history = listOf(res.state),
                                optionsHistory = listOf(res.options),
                                astHistory = listOf(initAst),
                                originAst = initAst,
                                oracleHistory = listOf(initOracle),
                                cursor = 0,
                                options = res.options,
                                showExpectedPlan = false,
                                isBusy = false,
                                error = null,
                                completedResult = null,
                                completedMedal = null,
                                completedMedalDesc = null,
                                savedBranches = emptyList()
                            )
                        )
                    }
                }
            } catch (t: Throwable) {
                mainHandler.post {
                    _uiState.update {
                        it.copy(lab = it.lab.copy(isBusy = false, error = t.message ?: "Could not parse custom limit"))
                    }
                }
            }
        }
    }

    fun applyLabAction(action: String, scope: String, optionId: String, optionPayloadJson: String) {
        val lab = _uiState.value.lab
        val cur = lab.currentState ?: return
        if (lab.isBusy) return
        _uiState.update { it.copy(lab = it.lab.copy(isBusy = true, error = null)) }
        ioExecutor.execute {
            try {
                val step = OfflineLimitsEngineHolder.get().applySandboxAction(
                    stateJson = cur.rawJson,
                    action = action,
                    scope = scope,
                    optionId = optionId,
                    optionPayloadJson = optionPayloadJson
                )
                mainHandler.post {
                    val nextAst = buildLimitAst(step.state)
                    val isSubst = (action == "subst" || action == "custom_subst")
                    val eqVerdict = when {
                        isSubst -> OracleVerdict("COORD_SUB", "t-sub ✓", "", "Changed variable to t.")
                        step.state.equivStatus == "bad" -> OracleVerdict("WRONG_MOVE", "≠ Wrong", step.state.equivNote, step.state.equivNote)
                        step.state.equivBadge.contains("lim") -> OracleVerdict("LIMIT_ONLY_EQ", "lim ≈ ✓", "", "")
                        else -> OracleVerdict("POINTWISE_EXACT", "≈ Exact ✓", "", "")
                    }
                    _uiState.update { st ->
                        val base = st.lab.history.take(st.lab.cursor + 1)
                        val baseOpts = st.lab.optionsHistory.take(st.lab.cursor + 1)
                        val baseAsts = st.lab.astHistory.take(st.lab.cursor + 1)
                        val baseOracles = st.lab.oracleHistory.take(st.lab.cursor + 1)
                        val nextHist = base + step.state
                        val nextOptsHist = baseOpts + step.options
                        val nextAstHist = baseAsts + nextAst
                        val nextOracleHist = baseOracles + eqVerdict
                        val prevWasIndet = st.lab.currentState?.formStatus == "indet"
                        val nowResolved = step.state.formStatus == "resolved"
                        val shatter = if (prevWasIndet && nowResolved) st.lab.shieldShatterEvent + 1 else st.lab.shieldShatterEvent
                        val evalDone = action == "evaluate" && step.state.noteKind == "ok"
                        val medalPair = if (evalDone) computeTacticalMedal(nextHist.drop(1).map { it.actionLabel }, nextHist.lastIndex) else null
                        st.copy(
                            lab = st.lab.copy(
                                history = nextHist,
                                optionsHistory = nextOptsHist,
                                astHistory = nextAstHist,
                                originAst = if (isSubst && nextAst != null) nextAst else st.lab.originAst,
                                oracleHistory = nextOracleHist,
                                cursor = nextHist.lastIndex,
                                options = step.options,
                                isBusy = false,
                                error = null,
                                shieldShatterEvent = shatter,
                                completedResult = if (evalDone) step.state.note else st.lab.completedResult,
                                completedMedal = medalPair?.first ?: st.lab.completedMedal,
                                completedMedalDesc = medalPair?.second ?: st.lab.completedMedalDesc
                            )
                        )
                    }
                }
            } catch (t: Throwable) {
                mainHandler.post {
                    _uiState.update {
                        it.copy(lab = it.lab.copy(isBusy = false, error = t.message ?: "Transform failed — try Undo or another tool"))
                    }
                }
            }
        }
    }

    private fun buildLimitAst(st: SandboxState): LimitAstState? {
        if (st.astJson.isBlank()) return null
        return try {
            val expr = MathAstJson.fromJson(JSONObject(st.astJson))
            val dir = when (st.side) {
                "right" -> LimitDir.PLUS
                "left" -> LimitDir.MINUS
                else -> LimitDir.BOTH
            }
            val tgt: Expr = when (st.pointKind) {
                "+oo" -> Expr.Sym("tgt", "+oo")
                "-oo" -> Expr.Sym("tgt", "-oo")
                else -> {
                    val ps = st.pointSympy.trim()
                    if (ps.toDoubleOrNull() != null && !ps.contains("/")) Expr.Num("tgt", ps)
                    else Expr.Sym("tgt", ps)
                }
            }
            LimitAstState(variable = st.varName, target = tgt, dir = dir, body = expr)
        } catch (_: Throwable) {
            null
        }
    }

    /** Push a pure-Kotlin structural AST step immediately (<1ms), then verify asynchronously with the 3-Tier Oracle! */
    fun commitPureAstStep(
        newBody: Expr,
        actionLabel: String,
        note: String,
        noteKind: String = "ok",
        guardToAdd: String? = null,
        subABefore: Expr? = null,
        subBAfter: Expr? = null
    ) {
        val lab = _uiState.value.lab
        val curSnap = lab.currentState ?: return
        val curAst = lab.currentAst ?: return
        val nextGuards = if (!guardToAdd.isNullOrBlank() && guardToAdd !in curAst.domainGuards) curAst.domainGuards + guardToAdd else curAst.domainGuards
        val nextAst = curAst.copy(body = newBody, domainGuards = nextGuards)
        val nextSnap = curSnap.copy(
            astJson = MathAstJson.toJson(newBody).toString(),
            exprLatex = newBody.toCleanKaTeX(),
            limitLatex = nextAst.toCleanLimitKaTeX(),
            interactiveLatex = nextAst.toInteractiveLimitKaTeX(),
            actionLabel = actionLabel,
            note = note,
            noteKind = noteKind,
            equivStatus = "info",
            equivBadge = "checking…"
        )
        var targetCursor = -1
        _uiState.update { st ->
            val base = st.lab.history.take(st.lab.cursor + 1)
            val baseOpts = st.lab.optionsHistory.take(st.lab.cursor + 1)
            val baseAsts = st.lab.astHistory.take(st.lab.cursor + 1)
            val baseOracles = st.lab.oracleHistory.take(st.lab.cursor + 1)
            val nextHist = base + nextSnap
            val nextOpts = baseOpts + st.lab.options
            val nextAsts = baseAsts + nextAst
            val nextOracles = baseOracles + OracleVerdict("POINTWISE_EXACT", "≈ …")
            targetCursor = nextHist.lastIndex
            st.copy(
                lab = st.lab.copy(
                    history = nextHist,
                    optionsHistory = nextOpts,
                    astHistory = nextAsts,
                    oracleHistory = nextOracles,
                    cursor = targetCursor,
                    error = null
                )
            )
        }
        val origAst = lab.originAst ?: nextAst
        ioExecutor.execute {
            try {
                val engine = OfflineLimitsEngineHolder.get()
                val verdict = engine.verifyAstStep(
                    originAstJson = MathAstJson.toJson(origAst.body).toString(),
                    curAstJson = MathAstJson.toJson(nextAst.body).toString(),
                    varName = nextAst.variable,
                    targetStr = nextAst.targetSympyString(),
                    direction = nextAst.dir.name,
                    subAJson = subABefore?.let { MathAstJson.toJson(it).toString() },
                    subBJson = subBAfter?.let { MathAstJson.toJson(it).toString() }
                )
                val (badge, status, summary) = engine.diagnoseAstForm(
                    astJson = MathAstJson.toJson(nextAst.body).toString(),
                    varName = nextAst.variable,
                    targetStr = nextAst.targetSympyString(),
                    direction = nextAst.dir.name
                )
                mainHandler.post {
                    _uiState.update { st ->
                        if (targetCursor !in st.lab.history.indices) return@update st
                        val h = st.lab.history.toMutableList()
                        val o = st.lab.oracleHistory.toMutableList()
                        val old = h[targetCursor]
                        val mergedNote = if (verdict.status in setOf("WRONG_MOVE", "SIGN_TRAP", "ILLEGAL_PARTIAL_LIMIT") && verdict.note.isNotBlank()) verdict.note else old.note
                        val mergedKind = when (verdict.status) {
                            "WRONG_MOVE", "SIGN_TRAP", "ILLEGAL_PARTIAL_LIMIT" -> "trap"
                            else -> old.noteKind
                        }
                        h[targetCursor] = old.copy(
                            formBadge = badge,
                            formStatus = status,
                            formSummary = summary.ifBlank { old.formSummary },
                            note = mergedNote,
                            noteKind = mergedKind,
                            equivStatus = if (verdict.status in setOf("WRONG_MOVE", "SIGN_TRAP", "ILLEGAL_PARTIAL_LIMIT")) "bad" else "ok",
                            equivBadge = verdict.badge,
                            equivNote = verdict.counterexample
                        )
                        val prevWasIndet = old.formStatus == "indet" || st.lab.history.getOrNull(targetCursor - 1)?.formStatus == "indet"
                        val nowResolved = status == "resolved"
                        val shatter = if (prevWasIndet && nowResolved) st.lab.shieldShatterEvent + 1 else st.lab.shieldShatterEvent
                        if (targetCursor in o.indices) o[targetCursor] = verdict
                        st.copy(lab = st.lab.copy(history = h, oracleHistory = o, shieldShatterEvent = shatter))
                    }
                }
            } catch (_: Throwable) {
            }
        }
    }

    /** Execute a localized SymPy CAS rewrite ONLY on targetNodeId, normalize via sympy_to_ast, and splice back into Kotlin AST! */
    fun applyAstLocalTransform(targetNodeId: String, rule: String, argRaw: String = "") {
        val lab = _uiState.value.lab
        val curAst = lab.currentAst ?: return
        if (lab.isBusy) return
        val subExpr = MathAstOps.findById(curAst.body, targetNodeId) ?: curAst.body

        when (rule) {
            "commute_left" -> {
                MathAstOps.commuteSibling(curAst.body, targetNodeId, -1)?.let {
                    commitPureAstStep(it, "Move ←", "Moved term/factor left (sign carried cleanly!).", subABefore = curAst.body, subBAfter = it)
                }
                return
            }
            "commute_right" -> {
                MathAstOps.commuteSibling(curAst.body, targetNodeId, +1)?.let {
                    commitPureAstStep(it, "Move →", "Moved term/factor right (sign carried cleanly!).", subABefore = curAst.body, subBAfter = it)
                }
                return
            }
            "ungroup" -> {
                MathAstOps.ungroup(curAst.body, targetNodeId)?.let {
                    commitPureAstStep(it, "Ungroup", "Removed parentheses cleanly (signs propagated!).", subABefore = curAst.body, subBAfter = it)
                }
                return
            }
            "split_frac" -> {
                MathAstOps.splitFraction(curAst.body, targetNodeId)?.let {
                    commitPureAstStep(it, "Split Fraction", "Split numerator terms over denominator.", subABefore = curAst.body, subBAfter = it)
                }
                return
            }
        }

        _uiState.update { it.copy(lab = it.lab.copy(isBusy = true, error = null)) }
        ioExecutor.execute {
            try {
                val engine = OfflineLimitsEngineHolder.get()
                if (rule == "mul_one" || rule == "add_zero") {
                    val parsedRes = engine.transformAstLocal(
                        fullAstJson = MathAstJson.toJson(curAst.body).toString(),
                        subAstJson = MathAstJson.toJson(subExpr).toString(),
                        rule = "parse_expr",
                        varName = curAst.variable,
                        targetStr = curAst.targetSympyString(),
                        direction = curAst.dir.name,
                        argRaw = argRaw
                    )
                    val eNode = MathAstJson.fromJson(JSONObject(parsedRes.newSubAstJson))
                    val nextBody = if (rule == "mul_one") MathAstOps.mulOne(curAst.body, targetNodeId, eNode)
                    else MathAstOps.addZero(curAst.body, targetNodeId, eNode)
                    mainHandler.post {
                        _uiState.update { it.copy(lab = it.lab.copy(isBusy = false)) }
                        commitPureAstStep(
                            newBody = nextBody,
                            actionLabel = if (rule == "mul_one") "×/÷ $argRaw" else "±$argRaw",
                            note = if (rule == "mul_one") "Inserted × ($argRaw / $argRaw) without auto-cancelling!" else "Inserted +($argRaw) − ($argRaw) without collapsing!",
                            guardToAdd = if (rule == "mul_one") "$argRaw≠0" else null,
                            subABefore = curAst.body,
                            subBAfter = nextBody
                        )
                    }
                    return@execute
                }

                val res = engine.transformAstLocal(
                    fullAstJson = MathAstJson.toJson(curAst.body).toString(),
                    subAstJson = MathAstJson.toJson(subExpr).toString(),
                    rule = rule,
                    varName = curAst.variable,
                    targetStr = curAst.targetSympyString(),
                    direction = curAst.dir.name,
                    argRaw = argRaw
                )
                if (rule == "evaluate") {
                    mainHandler.post {
                        _uiState.update { st ->
                            val h = st.lab.history.toMutableList()
                            if (st.lab.cursor in h.indices) {
                                h[st.lab.cursor] = h[st.lab.cursor].copy(note = res.note, noteKind = "ok", formStatus = "resolved")
                            }
                            val trail = h.take(st.lab.cursor + 1).drop(1).map { it.actionLabel }
                            val medal = computeTacticalMedal(trail, st.lab.cursor.coerceAtLeast(1))
                            val shatter = if (st.lab.currentState?.formStatus == "indet") st.lab.shieldShatterEvent + 1 else st.lab.shieldShatterEvent
                            st.copy(
                                lab = st.lab.copy(
                                    history = h,
                                    isBusy = false,
                                    error = null,
                                    shieldShatterEvent = shatter,
                                    completedResult = res.evalResult.ifBlank { res.note },
                                    completedMedal = medal.first,
                                    completedMedalDesc = medal.second
                                )
                            )
                        }
                    }
                    return@execute
                }
                val newSub = MathAstJson.fromJson(JSONObject(res.newSubAstJson))
                val nextBody = MathAstOps.replaceById(curAst.body, subExpr.id, newSub)
                mainHandler.post {
                    _uiState.update { it.copy(lab = it.lab.copy(isBusy = false, error = null)) }
                    commitPureAstStep(
                        newBody = nextBody,
                        actionLabel = res.label,
                        note = res.note,
                        noteKind = res.noteKind,
                        subABefore = subExpr,
                        subBAfter = newSub
                    )
                }
            } catch (t: Throwable) {
                mainHandler.post {
                    _uiState.update { it.copy(lab = it.lab.copy(isBusy = false, error = t.message ?: "Could not apply rule")) }
                }
            }
        }
    }

    fun labGroupSelected(selectedIds: List<String>) {
        val curAst = _uiState.value.lab.currentAst ?: return
        val nextBody = MathAstOps.groupSelectedTerms(curAst.body, selectedIds)
        if (nextBody == null) {
            showSnackbar("Select 2+ terms inside the same sum to group.")
            return
        }
        commitPureAstStep(nextBody, "Group (…)", "Grouped selected terms (leading minus pulled outside cleanly!).", subABefore = curAst.body, subBAfter = nextBody)
    }

    fun labCancelPair(idA: String, idB: String) {
        val curAst = _uiState.value.lab.currentAst ?: return
        val res = MathAstOps.cancelAcrossFrac(curAst.body, idA, idB)
        if (res == null) {
            showSnackbar("Select matching factors (one in numerator, one in denominator) to cancel.")
            return
        }
        commitPureAstStep(res.first, "Cancel Pair", "Cancelled matching factors (${res.second})!", guardToAdd = res.second, subABefore = curAst.body, subBAfter = res.first)
    }

    /** Commit a Tap-First smart contextual move computed purely in Kotlin (0 Python calls!). */
    fun labApplySmartMove(sourceId: String, targetId: String, action: String) {
        val curAst = _uiState.value.lab.currentAst ?: return
        val targets = MathAstDrag.computeDropTargets(curAst.body, sourceId)
        val chosen = targets.firstOrNull { it.targetId == targetId && it.action == action }
            ?: targets.firstOrNull { it.targetId == targetId }
            ?: return
        val niceNote = when (chosen.action) {
            "CANCEL" -> "Sniped & cancelled matching factor${chosen.guard?.let { " ($it)" } ?: ""}!"
            "FACTOR" -> "Reverse-distributed common factor cleanly!"
            "FORCED_FACTOR" -> "Forced dominant factor out${chosen.guard?.let { " ($it)" } ?: ""}!"
            "DISTRIBUTE" -> "Distributed factor across every term inside!"
            "SPLIT_FRAC" -> "Split numerator terms over denominator!"
            "MERGE_FRAC" -> "Merged fractions with shared denominator!"
            "ROOT_EXTRACT" -> "Extracted factor from radical${chosen.guard?.let { " ($it)" } ?: ""}!"
            else -> "Reordered term/factor (sign carried cleanly!)."
        }
        commitPureAstStep(
            newBody = chosen.resultExpr,
            actionLabel = chosen.badge,
            note = niceNote,
            guardToAdd = chosen.guard,
            subABefore = curAst.body,
            subBAfter = chosen.resultExpr
        )
    }

    /** Branching Replay: save completed derivation path & rewind to step 0 to try another method! */
    fun labSolveAnotherWay() {
        _uiState.update { st ->
            val lab = st.lab
            if (lab.history.isEmpty()) return@update st
            val actions = lab.history.take(lab.cursor + 1).drop(1).map { it.actionLabel }
            val saved = if (lab.completedResult != null && lab.completedMedal != null) {
                lab.savedBranches + LabBranch(
                    id = lab.savedBranches.size + 1,
                    medal = lab.completedMedal,
                    steps = lab.cursor.coerceAtLeast(1),
                    finalResult = lab.completedResult,
                    actions = actions
                )
            } else lab.savedBranches
            val restoredOpts = lab.optionsHistory.getOrNull(0) ?: lab.options
            st.copy(
                lab = lab.copy(
                    cursor = 0,
                    options = restoredOpts,
                    completedResult = null,
                    completedMedal = null,
                    completedMedalDesc = null,
                    savedBranches = saved,
                    error = null
                )
            )
        }
    }

    private fun computeTacticalMedal(actions: List<String>, steps: Int): Pair<String, String> {
        val joined = actions.joinToString(" ").lowercase()
        return when {
            "conjugate" in joined || "conj" in joined -> "Clean Conjugate" to "Cleared the radical cleanly without clutter."
            "forced" in joined || "dominant" in joined -> "Dominant Sniper" to "Pulled out the leading power like an exam rubric."
            "t =" in joined || "subst" in joined -> "Smart Shift" to "Simplified the target point via variable substitution."
            "cancel" in joined && steps <= 3 -> "Sniper Cancel" to "Minimal steps — direct surgical cancellation!"
            else -> "Creative Proof" to "Solved freely via your own derivation path!"
        }
    }

    fun labUndo() = _uiState.update { st ->
        if (st.lab.cursor > 0) {
            val nextIdx = st.lab.cursor - 1
            val restoredOpts = st.lab.optionsHistory.getOrNull(nextIdx) ?: st.lab.options
            st.copy(lab = st.lab.copy(cursor = nextIdx, options = restoredOpts, error = null))
        } else st
    }

    fun labRedo() = _uiState.update { st ->
        if (st.lab.cursor < st.lab.history.lastIndex) {
            val nextIdx = st.lab.cursor + 1
            val restoredOpts = st.lab.optionsHistory.getOrNull(nextIdx) ?: st.lab.options
            st.copy(lab = st.lab.copy(cursor = nextIdx, options = restoredOpts, error = null))
        } else st
    }

    fun labReset() = _uiState.update { st ->
        if (st.lab.history.isNotEmpty()) {
            val restoredOpts = st.lab.optionsHistory.getOrNull(0) ?: st.lab.options
            st.copy(lab = st.lab.copy(cursor = 0, options = restoredOpts, error = null))
        } else st
    }

    fun labJumpToStep(index: Int) = _uiState.update { st ->
        if (index in st.lab.history.indices) {
            val restoredOpts = st.lab.optionsHistory.getOrNull(index) ?: st.lab.options
            st.copy(lab = st.lab.copy(cursor = index, options = restoredOpts, error = null))
        } else st
    }

    fun toggleLabExpectedPlan() = _uiState.update { st ->
        st.copy(lab = st.lab.copy(showExpectedPlan = !st.lab.showExpectedPlan))
    }

    fun setHistoryFilter(filter: HistoryFilter) = _uiState.update { it.copy(historyFilter = filter) }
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
    fun toggleHighlighted() = _uiState.update { it.copy(showHighlighted = !it.showHighlighted) }

    fun toggleLanguage() {
        // App is unified in English (LTR)
        val st = _uiState.value
        if (st.lang != "en") {
            repo.saveLang(st.username, "en")
            _uiState.update { it.copy(lang = "en") }
        }
    }

    fun setInstantSightMode(enabled: Boolean) {
        repo.setInstantSightMode(enabled)
        _uiState.update { it.copy(instantSightMode = enabled) }
    }

    fun setSnowfallEnabled(enabled: Boolean) {
        repo.setSnowfallEnabled(enabled)
        _uiState.update { it.copy(snowfallEnabled = enabled) }
    }

    private fun checkFocusLockBlocked(targetSeed: String? = null): Boolean {
        val st = _uiState.value
        if (st.practiceMode == PracticeMode.Blitz) return false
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
            it.copy(selectedChapter = normalized, selectedTechnique = "adaptive", selectedTools = emptyList())
        }
        if (_uiState.value.practiceMode != PracticeMode.Blitz) {
            loadNextExercise(chapter = normalized, technique = "adaptive", difficulty = _uiState.value.selectedDifficulty, seed = null)
        }
    }

    fun selectTechniqueAndLoad(technique: String) {
        if (checkFocusLockBlocked()) return
        val nextChapter = if (technique == "adaptive") _uiState.value.selectedChapter else CurriculumCatalog.chapterOfTechnique(technique)
        repo.saveChapter(nextChapter)
        _uiState.update {
            it.copy(
                selectedChapter = nextChapter,
                selectedTechnique = technique,
                showTechniqueSheet = false,
                selectedTools = emptyList(),
                practiceMode = if (it.practiceMode == PracticeMode.Blitz) PracticeMode.Chain else it.practiceMode
            )
        }
        loadNextExercise(chapter = nextChapter, technique = technique, difficulty = _uiState.value.selectedDifficulty, seed = null)
    }

    fun selectDifficultyAndLoad(difficulty: Int) {
        if (checkFocusLockBlocked()) return
        _uiState.update { it.copy(selectedDifficulty = difficulty, showDifficultySheet = false) }
        if (_uiState.value.practiceMode != PracticeMode.Blitz) {
            loadNextExercise(chapter = _uiState.value.selectedChapter, technique = _uiState.value.selectedTechnique, difficulty = difficulty, seed = null)
        }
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

        _uiState.update { it.copy(isLoadingExercise = true, showSeedDialog = false, selectedTab = MainTab.Practice) }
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
                            showHighlighted = true,
                            currentFluency = null,
                            chainStageIndex = 0,
                            chainPickedInStage = emptyList(),
                            chainAtFinalCheck = false,
                            chainFeedbackMsg = null,
                            chainFeedbackCorrect = null,
                            chainWrongCount = 0,
                            stats = freshStats
                        )
                    }
                    syncTimerFromExercise(ex)
                }.onFailure { err ->
                    _uiState.update { it.copy(isLoadingExercise = false, snackbarMessage = err.message ?: "Error") }
                }
            }
        }
    }

    fun loadTwinExercise() {
        val st = _uiState.value
        val srcSeed = st.exercise?.seed ?: return
        if (st.isLoadingExercise) return
        _uiState.update { it.copy(isLoadingExercise = true) }
        ioExecutor.execute {
            val res = repo.loadTwinExercise(st.username, srcSeed)
            val freshStats = repo.stats(st.username)
            mainHandler.post {
                res.onSuccess { ex ->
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
                            showHighlighted = true,
                            currentFluency = null,
                            chainStageIndex = 0,
                            chainPickedInStage = emptyList(),
                            chainAtFinalCheck = false,
                            chainFeedbackMsg = null,
                            chainFeedbackCorrect = null,
                            chainWrongCount = 0,
                            stats = freshStats
                        )
                    }
                    syncTimerFromExercise(ex)
                }.onFailure { err ->
                    _uiState.update { it.copy(isLoadingExercise = false, snackbarMessage = err.message) }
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
                    }.onFailure { _uiState.update { it.copy(isPausingExercise = false) } }
                }
            } else {
                val res = repo.pauseExercise(st.username, ex.seed)
                mainHandler.post {
                    res.onSuccess { paused ->
                        val updated = ex.copy(isRevealed = paused.isRevealed, isCompleted = paused.isCompleted, timer = paused.timer)
                        _uiState.update { it.copy(isPausingExercise = false, exercise = updated) }
                        syncTimerFromExercise(updated)
                    }.onFailure { _uiState.update { it.copy(isPausingExercise = false) } }
                }
            }
        }
    }

    fun toggleToolSelection(toolId: String) {
        val st = _uiState.value
        if (st.practiceMode == PracticeMode.Blitz) {
            if (!st.blitz.active) return
            _uiState.update { cur ->
                val list = cur.blitz.selectedTools
                val next = if (toolId in list) list - toolId else list + toolId
                cur.copy(blitz = cur.blitz.copy(selectedTools = next))
            }
            return
        }
        val ex = st.exercise ?: return
        if (!ex.isRevealed || ex.isCompleted) return
        if (st.practiceMode == PracticeMode.Chain) {
            handleChainToolTap(toolId)
            return
        }
        if (ex.timer.state == "paused") pauseOrResumeChrono()
        _uiState.update { cur ->
            val list = cur.selectedTools
            val next = if (toolId in list) list - toolId else list + toolId
            cur.copy(selectedTools = next)
        }
    }

    private fun handleChainToolTap(toolId: String) {
        val st = _uiState.value
        val ex = st.exercise ?: return
        val chain = ex.mentalChain ?: return
        val strings = AppStrings.forLang(st.lang)
        if (st.chainAtFinalCheck || st.chainStageIndex >= chain.frames.size) return

        val frame = chain.frames[st.chainStageIndex]
        val isValid = toolId in frame.validTools && toolId !in st.chainPickedInStage
        if (isValid) {
            val nextPicked = st.chainPickedInStage + toolId
            val allInLayerDone = frame.requiredTools.all { it in nextPicked } ||
                (nextPicked.size >= frame.requiredTools.size)
            if (allInLayerDone) {
                val nextIdx = st.chainStageIndex + 1
                if (nextIdx < chain.frames.size) {
                    _uiState.update {
                        it.copy(
                            chainStageIndex = nextIdx,
                            chainPickedInStage = emptyList(),
                            chainFeedbackMsg = strings.chainGoodJumpMsg,
                            chainFeedbackCorrect = true
                        )
                    }
                } else if (chain.finalCheck != null) {
                    _uiState.update {
                        it.copy(
                            chainStageIndex = nextIdx,
                            chainPickedInStage = emptyList(),
                            chainAtFinalCheck = true,
                            chainFeedbackMsg = strings.chainGoodJumpMsg,
                            chainFeedbackCorrect = true
                        )
                    }
                } else {
                    completeChainExercise(ex, LocalizedMessage(AppStrings.AR.chainDoneTitle, AppStrings.FR.chainDoneTitle))
                }
            } else {
                _uiState.update {
                    it.copy(
                        chainPickedInStage = nextPicked,
                        chainFeedbackMsg = strings.chainGoodJumpMsg,
                        chainFeedbackCorrect = true
                    )
                }
            }
        } else {
            val expected = frame.primaryTool.takeIf { it.isNotBlank() } ?: frame.requiredTools.firstOrNull()
            ioExecutor.execute { db.recordChainMistake(st.username, ex.seed, expected, toolId) }
            _uiState.update {
                it.copy(
                    chainFeedbackMsg = strings.chainWrongToolMsg,
                    chainFeedbackCorrect = false,
                    chainWrongCount = it.chainWrongCount + 1
                )
            }
        }
    }

    fun pickChainFinalBucket(bucketId: String) {
        val st = _uiState.value
        val ex = st.exercise ?: return
        val fc = ex.mentalChain?.finalCheck ?: return
        val strings = AppStrings.forLang(st.lang)
        if (bucketId == fc.correctBucket) {
            completeChainExercise(ex, LocalizedMessage(AppStrings.AR.chainFinalCorrectMsg, AppStrings.FR.chainFinalCorrectMsg))
        } else {
            ioExecutor.execute { db.recordChainMistake(st.username, ex.seed) }
            _uiState.update {
                it.copy(
                    chainFeedbackMsg = strings.chainFinalWrongMsg,
                    chainFeedbackCorrect = false,
                    chainWrongCount = it.chainWrongCount + 1
                )
            }
        }
    }

    private fun completeChainExercise(ex: ExerciseData, message: LocalizedMessage) {
        val st = _uiState.value
        val canonical = ex.strategy?.canonicalOrder.orEmpty()
        val elapsed = currentSolveTimeSec()
        val cleanCorrect = st.chainWrongCount == 0
        ioExecutor.execute {
            val grade = StrategyGradeResult(
                validSyntax = true,
                isCorrect = true,
                status = if (cleanCorrect) "exact" else "exact_alt",
                submitted = canonical,
                canonicalOrder = canonical,
                message = message
            )
            val (fluency, timer, stats) = db.recordStrategySubmission(
                st.username, ex, canonical, grade, elapsed, OfflineLimitsEngineHolder.get()
            )
            val sol = OfflineLimitsEngineHolder.get().getSolution(ex.seed)
            mainHandler.post {
                val updatedEx = ex.copy(isCompleted = true, timer = timer)
                _uiState.update {
                    it.copy(
                        exercise = updatedEx,
                        lastGrade = grade,
                        solution = sol,
                        stats = stats,
                        currentFluency = fluency,
                        chainFeedbackMsg = message.get(st.lang),
                        chainFeedbackCorrect = true,
                        chainAtFinalCheck = false,
                        showProofExpanded = false
                    )
                }
                syncTimerFromExercise(updatedEx)
            }
        }
    }

    // Blitz 60s Reflex Arena
    fun startBlitzArena() {
        val st = _uiState.value
        mainHandler.removeCallbacks(blitzTickRunnable)
        blitzEndMs = SystemClock.elapsedRealtime() + 60_000L
        _uiState.update {
            it.copy(
                practiceMode = PracticeMode.Blitz,
                blitz = BlitzState(active = true, finished = false, remainingSec = 60, questionStartedMs = SystemClock.elapsedRealtime())
            )
        }
        mainHandler.postDelayed(blitzTickRunnable, 250L)
        loadNextBlitzCard(st.selectedChapter)
    }

    private fun loadNextBlitzCard(chapter: String) {
        val username = _uiState.value.username
        ioExecutor.execute {
            val res = try {
                repo.nextBlitzExercise(chapter = chapter, username = username)
            } catch (t: Throwable) {
                Result.failure(t)
            }
            mainHandler.post {
                res.onSuccess { ex ->
                    _uiState.update {
                        it.copy(
                            blitz = it.blitz.copy(
                                currentExercise = ex,
                                selectedTools = emptyList(),
                                questionStartedMs = SystemClock.elapsedRealtime()
                            )
                        )
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            blitz = it.blitz.copy(
                                lastFeedback = err.message ?: "Could not load next blitz exercise",
                                lastFeedbackCorrect = false
                            )
                        )
                    }
                }
            }
        }
    }

    fun submitBlitzAnswer() {
        val st = _uiState.value
        val bz = st.blitz
        val ex = bz.currentExercise ?: return
        if (!bz.active || bz.selectedTools.isEmpty()) return
        val dtSec = ((SystemClock.elapsedRealtime() - bz.questionStartedMs).coerceAtLeast(100L)) / 1000.0
        val chosen = bz.selectedTools
        ioExecutor.execute {
            val res = try {
                repo.gradeBlitzStrategy(ex.seed, chosen)
            } catch (t: Throwable) {
                Result.failure(t)
            }
            val grade = res.getOrNull() ?: return@execute
            mainHandler.post {
                val cur = _uiState.value.blitz
                if (!cur.active) return@post
                val ok = grade.isCorrect
                val newStreak = if (ok) cur.streak + 1 else 0
                val mult = minOf(3, 1 + (newStreak / 3))
                val newScore = cur.score + if (ok) 10 * mult else 0
                val fastest = if (ok) {
                    if (cur.fastestSec == null) dtSec else minOf(cur.fastestSec, dtSec)
                } else cur.fastestSec
                _uiState.update {
                    it.copy(
                        blitz = cur.copy(
                            score = newScore,
                            streak = newStreak,
                            bestStreak = maxOf(cur.bestStreak, newStreak),
                            correctCount = cur.correctCount + if (ok) 1 else 0,
                            attemptCount = cur.attemptCount + 1,
                            fastestSec = fastest,
                            totalTimeSec = cur.totalTimeSec + dtSec,
                            lastFeedback = grade.message.get(st.lang),
                            lastFeedbackCorrect = ok,
                            selectedTools = emptyList()
                        )
                    )
                }
                loadNextBlitzCard(st.selectedChapter)
            }
        }
    }

    fun clearBlitzTools() = _uiState.update { it.copy(blitz = it.blitz.copy(selectedTools = emptyList())) }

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

    fun removeSelectedTool(toolId: String) = _uiState.update { cur -> cur.copy(selectedTools = cur.selectedTools - toolId) }
    fun clearSelectedTools() = _uiState.update { it.copy(selectedTools = emptyList()) }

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
                res.onSuccess { hint -> _uiState.update { it.copy(isLoadingHint = false, hintsShown = it.hintsShown + hint) } }
                    .onFailure { err -> _uiState.update { it.copy(isLoadingHint = false, snackbarMessage = err.message) } }
            }
        }
    }

    fun submitStrategy() {
        val st = _uiState.value
        if (st.practiceMode == PracticeMode.Blitz) {
            submitBlitzAnswer()
            return
        }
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
                            showHighlighted = true,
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
                    val updatedEx = ex.copy(isCompleted = true, timer = sr.timer ?: ex.timer.copy(state = "completed"))
                    _uiState.update {
                        it.copy(
                            isLoadingSolution = false,
                            exercise = updatedEx,
                            solution = sr.solution,
                            showProofExpanded = false,
                            showHighlighted = true,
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
            mainHandler.post { _uiState.update { it.copy(stats = fresh) } }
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
                        chainStageIndex = 0,
                        chainPickedInStage = emptyList(),
                        chainAtFinalCheck = false,
                        chainFeedbackMsg = null,
                        chainFeedbackCorrect = null,
                        chainWrongCount = 0,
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
        mainHandler.removeCallbacks(blitzTickRunnable)
        ioExecutor.shutdownNow()
        super.onCleared()
    }
}

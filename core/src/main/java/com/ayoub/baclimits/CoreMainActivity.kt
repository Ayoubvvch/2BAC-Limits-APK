package com.ayoub.baclimits

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.ayoub.baclimits.core.BuildConfig
import com.ayoub.baclimits.ui.BacLimitsViewModel
import com.ayoub.baclimits.ui.MainTab
import com.ayoub.baclimits.ui.components.DifficultyPickerSheet
import com.ayoub.baclimits.ui.components.FullscreenFormulaDialog
import com.ayoub.baclimits.ui.components.LoadSeedDialog
import com.ayoub.baclimits.ui.components.ResetProgressDialog
import com.ayoub.baclimits.ui.components.SnowfallOverlay
import com.ayoub.baclimits.ui.components.TechniquePickerSheet
import com.ayoub.baclimits.ui.components.ToolGuideSheet
import com.ayoub.baclimits.ui.i18n.AppStrings
import com.ayoub.baclimits.ui.screens.HistoryScreen
import com.ayoub.baclimits.ui.screens.LabScreen
import com.ayoub.baclimits.ui.screens.PracticeScreen
import com.ayoub.baclimits.ui.screens.ProgressScreen
import com.ayoub.baclimits.ui.screens.SettingsScreen
import com.ayoub.baclimits.ui.theme.BacLimitsTheme
import com.ayoub.baclimits.ui.theme.OledColors

open class CoreMainActivity : ComponentActivity() {

    private val viewModel: BacLimitsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setupOledSystemBars()
        setContent {
            BacLimitsTheme {
                BacLimitsRootApp(viewModel = viewModel)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.onAppPaused()
    }

    @Suppress("DEPRECATION")
    private fun setupOledSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = AndroidColor.BLACK
        window.navigationBarColor = AndroidColor.BLACK
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
    }
}

@Composable
private fun BacLimitsRootApp(viewModel: BacLimitsViewModel) {
    val ui by viewModel.uiState.collectAsState()
    val strings = remember(ui.lang) { AppStrings.forLang(ui.lang) }
    val layoutDirection = LayoutDirection.Ltr
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(ui.snackbarMessage) {
        val msg = ui.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        BackHandler(enabled = ui.selectedTab != MainTab.Practice) {
            viewModel.selectTab(MainTab.Practice)
        }

        Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = OledColors.Background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                OfflineTopBar(strings = strings)
            },
            bottomBar = {
                NativeBottomNav(
                    selectedTab = ui.selectedTab,
                    strings = strings,
                    onSelectTab = { viewModel.selectTab(it) }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when {
                    ui.isInitializingEngine -> {
                        EngineBootScreen(strings = strings)
                    }
                    ui.engineError != null && ui.exercise == null -> {
                        EngineErrorScreen(
                            error = ui.engineError.orEmpty(),
                            strings = strings,
                            onRetry = { viewModel.retryBootstrap() }
                        )
                    }
                    else -> {
                        Crossfade(
                            targetState = ui.selectedTab,
                            label = "main_tab_crossfade"
                        ) { tab ->
                            when (tab) {
                                MainTab.Practice -> PracticeScreen(
                                    ui = ui,
                                    strings = strings,
                                    onSelectChapter = { viewModel.selectChapter(it) },
                                    onSelectPracticeMode = { viewModel.selectPracticeMode(it) },
                                    onOpenTechniqueSheet = { viewModel.setShowTechniqueSheet(true) },
                                    onOpenDifficultySheet = { viewModel.setShowDifficultySheet(true) },
                                    onNewExercise = { viewModel.loadNextExercise(seed = null) },
                                    onLoadTwin = { viewModel.loadTwinExercise() },
                                    onOpenSeedDialog = { viewModel.setShowSeedDialog(true) },
                                    onStartExercise = { viewModel.startExercise() },
                                    onPauseOrResumeChrono = { viewModel.pauseOrResumeChrono() },
                                    onOpenFullscreenFormula = { viewModel.openFullscreenFormula(it) },
                                    onToggleTool = { viewModel.toggleToolSelection(it) },
                                    onMoveToolEarlier = { viewModel.moveToolEarlier(it) },
                                    onMoveToolLater = { viewModel.moveToolLater(it) },
                                    onRemoveTool = { viewModel.removeSelectedTool(it) },
                                    onClearPlan = { viewModel.clearSelectedTools() },
                                    onSubmitStrategy = { viewModel.submitStrategy() },
                                    onPickChainFinalBucket = { viewModel.pickChainFinalBucket(it) },
                                    onStartBlitz = { viewModel.startBlitzArena() },
                                    onClearBlitzTools = { viewModel.clearBlitzTools() },
                                    onRequestHint = { viewModel.requestNextHint() },
                                    onRevealSolution = { viewModel.revealSolution() },
                                    onToggleProof = { viewModel.toggleProofExpanded() },
                                    onToggleHighlighted = { viewModel.toggleHighlighted() },
                                    onOpenToolGuide = { viewModel.setShowToolGuideSheet(true) },
                                    onOpenInLab = { seed -> viewModel.openExerciseInLab(seed) },
                                    onSeedCopied = { msg -> viewModel.showSnackbar(msg) }
                                )

                                MainTab.Lab -> LabScreen(
                                    lab = ui.lab,
                                    strings = strings,
                                    onSelectTechnique = { viewModel.selectLabTechnique(it) },
                                    onSelectDifficulty = { viewModel.selectLabDifficulty(it) },
                                    onNewRandom = { viewModel.loadLabSession(seed = null) },
                                    onOpenSeedDialog = { viewModel.setShowLabSeedDialog(true) },
                                    onLoadCustomLimit = { expr, pt, side, v ->
                                        viewModel.loadCustomLabLimit(expr, pt, side, v)
                                    },
                                    onApplyAction = { action, scope, optionId, payload ->
                                        viewModel.applyLabAction(action, scope, optionId, payload)
                                    },
                                    onAstLocalTransform = { nodeId, rule, arg ->
                                        viewModel.applyAstLocalTransform(nodeId, rule, arg)
                                    },
                                    onGroupSelected = { ids -> viewModel.labGroupSelected(ids) },
                                    onCancelPair = { a, b -> viewModel.labCancelPair(a, b) },
                                    onApplySmartMove = { dragId, targetId, action -> viewModel.labApplySmartMove(dragId, targetId, action) },
                                    onSolveAnotherWay = { viewModel.labSolveAnotherWay() },
                                    onUndo = { viewModel.labUndo() },
                                    onRedo = { viewModel.labRedo() },
                                    onReset = { viewModel.labReset() },
                                    onJumpToStep = { viewModel.labJumpToStep(it) },
                                    onToggleExpectedPlan = { viewModel.toggleLabExpectedPlan() },
                                    onOpenFullscreen = { viewModel.openFullscreenFormula(it) }
                                )

                                MainTab.Progress -> ProgressScreen(
                                    displayName = ui.displayName,
                                    username = ui.username,
                                    stats = ui.stats,
                                    toolCatalog = ui.toolCatalog,
                                    strings = strings,
                                    isFocusLocked = ui.isFocusLocked,
                                    onRefresh = { viewModel.refreshStatsSilently() },
                                    onPracticeTechnique = { tech -> viewModel.selectTechniqueAndLoad(tech) }
                                )

                                MainTab.History -> HistoryScreen(
                                    history = ui.stats?.recentHistory.orEmpty(),
                                    filter = ui.historyFilter,
                                    toolCatalog = ui.toolCatalog,
                                    strings = strings,
                                    onSelectFilter = { viewModel.setHistoryFilter(it) },
                                    onOpenSeed = { seed -> viewModel.loadNextExercise(seed = seed) }
                                )

                                MainTab.Settings -> SettingsScreen(
                                    displayName = ui.displayName,
                                    username = ui.username,
                                    lang = ui.lang,
                                    instantSightMode = ui.instantSightMode,
                                    snowfallEnabled = ui.snowfallEnabled,
                                    strings = strings,
                                    onToggleInstantSight = { viewModel.setInstantSightMode(it) },
                                    onToggleSnowfall = { viewModel.setSnowfallEnabled(it) },
                                    onSwitchLanguage = { target ->
                                        if (ui.lang != target) viewModel.toggleLanguage()
                                    },
                                    onOpenToolGuide = { viewModel.setShowToolGuideSheet(true) },
                                    onOpenResetDialog = { viewModel.setShowResetDialog(true) }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (ui.showTechniqueSheet) {
            TechniquePickerSheet(
                selectedChapter = ui.selectedChapter,
                selectedTechnique = ui.selectedTechnique,
                techniqueMasteryMap = ui.stats?.masteryByTechnique?.associateBy { it.technique }.orEmpty(),
                strings = strings,
                onSelect = { viewModel.selectTechniqueAndLoad(it) },
                onDismiss = { viewModel.setShowTechniqueSheet(false) }
            )
        }

        if (ui.showDifficultySheet) {
            DifficultyPickerSheet(
                selectedDifficulty = ui.selectedDifficulty,
                strings = strings,
                onSelect = { viewModel.selectDifficultyAndLoad(it) },
                onDismiss = { viewModel.setShowDifficultySheet(false) }
            )
        }

        if (ui.showSeedDialog) {
            LoadSeedDialog(
                strings = strings,
                onConfirmSeed = { seed -> viewModel.loadNextExercise(seed = seed) },
                onDismiss = { viewModel.setShowSeedDialog(false) }
            )
        }

        if (ui.showLabSeedDialog) {
            LoadSeedDialog(
                strings = strings,
                onConfirmSeed = { seed -> viewModel.openExerciseInLab(seed) },
                onDismiss = { viewModel.setShowLabSeedDialog(false) }
            )
        }

        if (ui.showToolGuideSheet) {
            ToolGuideSheet(
                chapter = ui.selectedChapter,
                tools = ui.toolsForActiveChapter,
                lang = ui.lang,
                strings = strings,
                onDismiss = { viewModel.setShowToolGuideSheet(false) }
            )
        }

        if (ui.showResetDialog) {
            ResetProgressDialog(
                strings = strings,
                onConfirm = { viewModel.resetProgress() },
                onDismiss = { viewModel.setShowResetDialog(false) }
            )
        }

        val fullLatex = ui.fullscreenFormulaLatex
        if (!fullLatex.isNullOrBlank()) {
            FullscreenFormulaDialog(
                latex = fullLatex,
                seed = ui.exercise?.seed,
                strings = strings,
                onDismiss = { viewModel.closeFullscreenFormula() }
            )
        }
        if (ui.snowfallEnabled) {
            SnowfallOverlay(modifier = Modifier.fillMaxSize())
        }
        } // end root Box
    }
}

@Composable
private fun EngineBootScreen(strings: AppStrings) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OledColors.Background)
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CircularProgressIndicator(
                color = OledColors.Primary,
                strokeWidth = 3.dp,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = strings.engineBootingTitle,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Text(
                text = strings.engineBootingDesc,
                style = MaterialTheme.typography.bodySmall,
                color = OledColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun EngineErrorScreen(
    error: String,
    strings: AppStrings,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OledColors.Background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = OledColors.Surface,
            border = BorderStroke(1.dp, OledColors.Red.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(text = error, color = OledColors.Red, style = MaterialTheme.typography.bodyMedium)
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = OledColors.Primary)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.refreshStats, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun OfflineTopBar(
    strings: AppStrings
) {
    Surface(
        color = OledColors.Background,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.appTitle,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        color = OledColors.SurfaceElevated,
                        shape = RoundedCornerShape(99.dp),
                        border = BorderStroke(1.dp, OledColors.Border)
                    ) {
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} • FULL",
                            style = MaterialTheme.typography.labelSmall,
                            color = OledColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = OledColors.GreenSoft,
                        border = BorderStroke(1.dp, OledColors.Green.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OfflinePin,
                                contentDescription = null,
                                tint = OledColors.Green,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.offlineBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = OledColors.Green,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = Color(0xFF15151D))
        }
    }
}

@Composable
private fun NativeBottomNav(
    selectedTab: MainTab,
    strings: AppStrings,
    onSelectTab: (MainTab) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 1.dp, color = Color(0xFF161620))
        NavigationBar(
            containerColor = OledColors.NavBar,
            contentColor = OledColors.TextPrimary,
            tonalElevation = 0.dp
        ) {
            val itemColors = NavigationBarItemDefaults.colors(
                selectedIconColor = Color(0xFF93C5FD),
                selectedTextColor = Color(0xFF93C5FD),
                indicatorColor = OledColors.PrimarySoft,
                unselectedIconColor = OledColors.TextSecondary,
                unselectedTextColor = OledColors.TextSecondary
            )

            NavigationBarItem(
                selected = selectedTab == MainTab.Practice,
                onClick = { onSelectTab(MainTab.Practice) },
                icon = { Icon(Icons.Rounded.Functions, contentDescription = strings.tabPractice) },
                label = { Text(strings.tabPractice, maxLines = 1, fontWeight = FontWeight.SemiBold) },
                colors = itemColors
            )
            NavigationBarItem(
                selected = selectedTab == MainTab.Lab,
                onClick = { onSelectTab(MainTab.Lab) },
                icon = { Icon(Icons.Rounded.Science, contentDescription = strings.tabLab) },
                label = { Text(strings.tabLab, maxLines = 1, fontWeight = FontWeight.SemiBold) },
                colors = itemColors
            )
            NavigationBarItem(
                selected = selectedTab == MainTab.Progress,
                onClick = { onSelectTab(MainTab.Progress) },
                icon = { Icon(Icons.Rounded.Insights, contentDescription = strings.tabProgress) },
                label = { Text(strings.tabProgress, maxLines = 1, fontWeight = FontWeight.SemiBold) },
                colors = itemColors
            )
            NavigationBarItem(
                selected = selectedTab == MainTab.History,
                onClick = { onSelectTab(MainTab.History) },
                icon = { Icon(Icons.Rounded.History, contentDescription = strings.tabHistory) },
                label = { Text(strings.tabHistory, maxLines = 1, fontWeight = FontWeight.SemiBold) },
                colors = itemColors
            )
            NavigationBarItem(
                selected = selectedTab == MainTab.Settings,
                onClick = { onSelectTab(MainTab.Settings) },
                icon = { Icon(Icons.Rounded.Settings, contentDescription = strings.tabSettings) },
                label = { Text(strings.tabSettings, maxLines = 1, fontWeight = FontWeight.SemiBold) },
                colors = itemColors
            )
        }
    }
}

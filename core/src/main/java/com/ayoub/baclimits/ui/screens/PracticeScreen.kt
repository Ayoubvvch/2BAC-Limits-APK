package com.ayoub.baclimits.ui.screens

import android.graphics.Color as AndroidColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayoub.baclimits.data.HighlightedFormula
import com.ayoub.baclimits.data.StrategyBlueprint
import com.ayoub.baclimits.data.StrategyTool
import com.ayoub.baclimits.ui.BacLimitsUiState
import com.ayoub.baclimits.ui.PracticeMode
import com.ayoub.baclimits.ui.components.ArabicButtonHelp
import com.ayoub.baclimits.ui.components.ArabicHelpCatalog
import com.ayoub.baclimits.ui.components.ArabicHelpSheet
import com.ayoub.baclimits.ui.components.KaTeXFormulaView
import com.ayoub.baclimits.ui.components.KaTeXProseView
import com.ayoub.baclimits.ui.components.KaTeXStepsView
import com.ayoub.baclimits.ui.i18n.AppStrings
import com.ayoub.baclimits.ui.theme.OledColors
import java.util.Locale

private fun formatChronoClock(seconds: Double): String {
    val totalSec = seconds.toInt().coerceAtLeast(0)
    val mins = totalSec / 60
    val secs = totalSec % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

internal fun parseAccentColor(hex: String, fallback: Color = OledColors.Primary): Color {
    return try {
        Color(AndroidColor.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PracticeScreen(
    ui: BacLimitsUiState,
    strings: AppStrings,
    onSelectChapter: (String) -> Unit,
    onSelectPracticeMode: (PracticeMode) -> Unit,
    onOpenTechniqueSheet: () -> Unit,
    onOpenDifficultySheet: () -> Unit,
    onNewExercise: () -> Unit,
    onLoadTwin: () -> Unit,
    onOpenSeedDialog: () -> Unit,
    onStartExercise: () -> Unit,
    onPauseOrResumeChrono: () -> Unit,
    onOpenFullscreenFormula: (String) -> Unit,
    onToggleTool: (String) -> Unit,
    onMoveToolEarlier: (String) -> Unit,
    onMoveToolLater: (String) -> Unit,
    onRemoveTool: (String) -> Unit,
    onClearPlan: () -> Unit,
    onSubmitStrategy: () -> Unit,
    onPickChainFinalBucket: (String) -> Unit,
    onStartBlitz: () -> Unit,
    onClearBlitzTools: () -> Unit,
    onRequestHint: () -> Unit,
    onRevealSolution: () -> Unit,
    onToggleProof: () -> Unit,
    onToggleHighlighted: () -> Unit,
    onOpenToolGuide: () -> Unit,
    onOpenInLab: (String) -> Unit,
    onSeedCopied: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    var formulaOverflows by remember(ui.exercise?.seed) { mutableStateOf(false) }
    var helpEntry by remember { mutableStateOf<ArabicButtonHelp?>(null) }

    fun showHelp(id: String) {
        ArabicHelpCatalog.forId(id)?.let {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            helpEntry = it
        }
    }

    val ex = ui.exercise
    val isRtl = false

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        // Chapter Switcher
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(13.dp),
            color = OledColors.Surface,
            border = BorderStroke(1.dp, OledColors.Border)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                ChapterTabPill(
                    label = strings.chapterLimits,
                    selected = ui.selectedChapter != "sequences",
                    locked = ui.isFocusLocked && ui.selectedChapter == "sequences",
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectChapter("limits") }
                )
                ChapterTabPill(
                    label = strings.chapterSequences,
                    selected = ui.selectedChapter == "sequences",
                    locked = ui.isFocusLocked && ui.selectedChapter != "sequences",
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectChapter("sequences") }
                )
            }
        }

        // Mode Switcher Bar: Step-by-Step (Default) | Plan (DAG) | Blitz 60s
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ModePill(strings.modeChainLabel, ui.practiceMode == PracticeMode.Chain, OledColors.Teal, Modifier.weight(1.15f), onLongClick = { showHelp("mode_chain") }) {
                    onSelectPracticeMode(PracticeMode.Chain)
                }
                ModePill(strings.modePlanLabel, ui.practiceMode == PracticeMode.Plan, OledColors.Primary, Modifier.weight(0.95f), onLongClick = { showHelp("mode_plan") }) {
                    onSelectPracticeMode(PracticeMode.Plan)
                }
                ModePill(strings.modeBlitzLabel, ui.practiceMode == PracticeMode.Blitz, OledColors.Amber, Modifier.weight(1f), onLongClick = { showHelp("mode_blitz") }) {
                    onSelectPracticeMode(PracticeMode.Blitz)
                }
            }
            val modeHint = when (ui.practiceMode) {
                PracticeMode.Chain -> strings.modeChainHint
                PracticeMode.Plan -> strings.modePlanHint
                PracticeMode.Blitz -> strings.modeBlitzHint
            }
            Text(
                text = modeHint,
                style = MaterialTheme.typography.labelSmall,
                color = OledColors.TextSecondary,
                maxLines = 2
            )
        }

        // ==================== BLITZ 60s ARENA ====================
        // Use clean if/else (never non-local return@Column inside Compose inline lambdas!)
        if (ui.practiceMode == PracticeMode.Blitz) {
            BlitzArenaView(
                ui = ui,
                strings = strings,
                isRtl = isRtl,
                onStartBlitz = onStartBlitz,
                onToggleTool = onToggleTool,
                onClearBlitzTools = onClearBlitzTools,
                onSubmitBlitz = onSubmitStrategy,
                onLongPressHelp = { showHelp(it) }
            )
            Spacer(modifier = Modifier.height(6.dp))
        } else {

        // Compact Control Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SelectorChip(
                text = strings.techniques[ui.selectedTechnique] ?: ui.selectedTechnique,
                icon = Icons.Rounded.Tune,
                modifier = Modifier.weight(1.3f),
                onClick = onOpenTechniqueSheet
            )
            SelectorChip(
                text = strings.diffBadges[ui.selectedDifficulty] ?: (strings.difficulties[ui.selectedDifficulty] ?: ""),
                icon = null,
                modifier = Modifier.weight(0.9f),
                onClick = onOpenDifficultySheet
            )
            IconTileBtn(Icons.Rounded.Tag, strings.seedCodeBtn, OledColors.Teal, onOpenSeedDialog)
            IconTileBtn(Icons.Rounded.HelpOutline, strings.toolGuideTitle, OledColors.Amber, onOpenToolGuide)
        }

        // Adversarial Twin Contrast Banner
        val twinNote = ex?.twinNote?.get(ui.lang).orEmpty()
        if (twinNote.isNotBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = OledColors.AmberSoft,
                border = BorderStroke(1.dp, OledColors.Amber.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(Icons.Rounded.CompareArrows, contentDescription = null, tint = OledColors.Amber, modifier = Modifier.size(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.twinBannerTitle, style = MaterialTheme.typography.labelSmall, color = OledColors.Amber, fontWeight = FontWeight.Bold)
                        Text(twinNote, style = MaterialTheme.typography.bodySmall, color = OledColors.TextPrimary)
                    }
                }
            }
        } else {
            val coach = ex?.coach
            val coachReason = coach?.reason?.get(ui.lang).orEmpty()
            if (coach != null && coachReason.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = OledColors.TealSoft,
                    border = BorderStroke(1.dp, OledColors.Teal.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(color = OledColors.Background.copy(alpha = 0.5f), shape = RoundedCornerShape(7.dp)) {
                            Text(
                                text = strings.coachModes[coach.mode] ?: coach.mode,
                                style = MaterialTheme.typography.labelSmall,
                                color = OledColors.Teal,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = coachReason,
                            style = MaterialTheme.typography.labelSmall,
                            color = OledColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (ex != null) {
            val diffColor = when (ex.difficulty) {
                3 -> OledColors.Red
                2 -> OledColors.Amber
                else -> OledColors.Green
            }
            val diffBg = when (ex.difficulty) {
                3 -> OledColors.RedSoft
                2 -> OledColors.AmberSoft
                else -> OledColors.GreenSoft
            }
            val hl: HighlightedFormula? = if (ex.isCompleted) (ui.solution?.highlighted ?: ex.highlighted) else null
            val activeFormulaLatex = when {
                ex.isCompleted && ui.showHighlighted && hl != null -> hl.latex
                ui.practiceMode == PracticeMode.Chain && !ex.isCompleted && ex.mentalChain != null && !ui.chainAtFinalCheck -> {
                    val idx = ui.chainStageIndex.coerceIn(0, ex.mentalChain.frames.lastIndex)
                    ex.mentalChain.frames[idx].exprLatex.ifBlank { ex.fullLimitLatex }
                }
                else -> ex.fullLimitLatex
            }

            // Focal Limit Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = OledColors.Surface,
                border = BorderStroke(1.dp, OledColors.BorderStrong)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(color = diffBg, shape = RoundedCornerShape(99.dp)) {
                                Text(
                                    text = strings.diffBadges[ex.difficulty] ?: "L${ex.difficulty}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = diffColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            val tState = ex.timer.state
                            val chronoColor = when (tState) {
                                "running" -> OledColors.Primary
                                "paused" -> OledColors.Amber
                                "completed" -> OledColors.Green
                                else -> OledColors.TextSecondary
                            }
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = OledColors.SurfaceElevated,
                                border = BorderStroke(1.dp, chronoColor.copy(alpha = 0.35f)),
                                modifier = Modifier.clickable(enabled = ex.isRevealed && !ex.isCompleted) {
                                    onPauseOrResumeChrono()
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (tState == "paused") Icons.Rounded.PlayArrow
                                        else if (tState == "running") Icons.Rounded.Pause
                                        else Icons.Rounded.Timer,
                                        contentDescription = null,
                                        tint = chronoColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = formatChronoClock(ui.chronoDisplaySec),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = chronoColor
                                    )
                                    if (!ex.isCompleted) {
                                        Text("≤${ex.targetFastSec}s", fontSize = 10.sp, color = OledColors.TextMuted)
                                    }
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (ex.isCompleted && hl != null) {
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = if (ui.showHighlighted) OledColors.PrimarySoft else OledColors.SurfaceElevated,
                                    border = BorderStroke(1.dp, if (ui.showHighlighted) OledColors.Primary else OledColors.Border),
                                    modifier = Modifier.clickable { onToggleHighlighted() }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Palette,
                                        contentDescription = strings.highlightToggleOn,
                                        tint = if (ui.showHighlighted) Color(0xFF93C5FD) else OledColors.TextMuted,
                                        modifier = Modifier.padding(4.dp).size(14.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = OledColors.SurfaceElevated,
                                border = BorderStroke(1.dp, OledColors.Border),
                                modifier = Modifier.clickable {
                                    clipboard.setText(AnnotatedString(ex.seed))
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSeedCopied("${strings.seedCopied}: ${ex.seed}")
                                }
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = OledColors.TextMuted, modifier = Modifier.size(11.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(ex.seed.takeLast(6), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = OledColors.TextMuted, fontSize = 10.sp)
                                }
                            }
                            if (ex.isRevealed) {
                                if (ex.technique !in setOf("seq_arith_geo", "seq_fixed_point", "seq_homographic")) {
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = OledColors.TealSoft,
                                        border = BorderStroke(1.dp, OledColors.Teal.copy(alpha = 0.5f)),
                                        modifier = Modifier.clickable { onOpenInLab(ex.seed) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(Icons.Rounded.Science, contentDescription = strings.openInLabBtn, tint = OledColors.Teal, modifier = Modifier.size(12.dp))
                                            Text(strings.openInLabBtn, fontSize = 10.sp, color = OledColors.Teal, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                IconButton(onClick = { onOpenFullscreenFormula(activeFormulaLatex) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.ZoomOutMap, contentDescription = strings.expandFormula, tint = OledColors.Primary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    if (!ex.isRevealed) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = OledColors.Background,
                            border = BorderStroke(1.dp, OledColors.Primary.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = OledColors.Primary, modifier = Modifier.size(26.dp))
                                Text(strings.startGateTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(strings.startGateDesc, style = MaterialTheme.typography.bodySmall, color = OledColors.TextSecondary, textAlign = TextAlign.Center)
                                Button(
                                    onClick = onStartExercise,
                                    enabled = !ui.isStartingExercise,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = OledColors.Primary),
                                    modifier = Modifier.fillMaxWidth().height(44.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.startExerciseBtn, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    } else {
                        val promptLine = when {
                            ui.practiceMode == PracticeMode.Chain && !ex.isCompleted && ex.mentalChain != null -> {
                                if (ui.chainAtFinalCheck) ex.mentalChain.finalCheck?.question(ui.lang).orEmpty()
                                else ex.mentalChain.frames[ui.chainStageIndex.coerceIn(0, ex.mentalChain.frames.lastIndex)].prompt(ui.lang)
                            }
                            ex.chapter == "sequences" -> ex.prompt?.get(ui.lang)?.takeIf { it.isNotBlank() } ?: strings.mentalQuestionSequences
                            else -> strings.mentalQuestionLimits
                        }
                        KaTeXProseView(
                            text = promptLine,
                            lang = ui.lang,
                            fontPx = 12.5f,
                            colorHex = "#9ca3af",
                            fallbackColor = OledColors.TextSecondary,
                            minHeightDp = 18
                        )

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = OledColors.Background,
                            border = BorderStroke(1.dp, if (formulaOverflows) OledColors.Primary.copy(alpha = 0.5f) else OledColors.Border)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp)) {
                                KaTeXFormulaView(
                                    latex = activeFormulaLatex,
                                    displayMode = true,
                                    fontPx = 22f,
                                    minScale = 0.68f,
                                    centerWhenFits = true,
                                    minHeightDp = 76,
                                    onOverflowChanged = { formulaOverflows = it },
                                    onTap = { onOpenFullscreenFormula(activeFormulaLatex) }
                                )
                                if (formulaOverflows) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable { onOpenFullscreenFormula(activeFormulaLatex) }.padding(top = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = OledColors.Teal, modifier = Modifier.size(13.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(strings.scrollHint, style = MaterialTheme.typography.labelSmall, color = OledColors.Teal)
                                    }
                                }
                            }
                        }

                        // Highlight Legend Dots (after solving!)
                        if (ex.isCompleted && ui.showHighlighted && hl != null && hl.legend.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                hl.legend.forEach { lg ->
                                    val c = parseAccentColor(lg.colorHex)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(c))
                                        Text(lg.label(ui.lang), fontSize = 10.sp, color = c)
                                    }
                                }
                            }
                        }

                        if (ex.isCompleted && ui.currentFluency != null) {
                            val flu = ui.currentFluency
                            val (fluBg, fluColor) = when (flu.code) {
                                "fast" -> OledColors.GreenSoft to OledColors.Green
                                "good" -> OledColors.TealSoft to OledColors.Teal
                                "slow", "assisted" -> OledColors.AmberSoft to OledColors.Amber
                                else -> OledColors.RedSoft to OledColors.Red
                            }
                            Surface(
                                color = fluBg,
                                shape = RoundedCornerShape(99.dp),
                                border = BorderStroke(1.dp, fluColor.copy(alpha = 0.45f)),
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text(
                                    text = flu.label.get(ui.lang).ifBlank { strings.fluencyLabels[flu.code] ?: flu.code },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fluColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (ex.isRevealed) {
                // Hints
                if (ui.hintsShown.isNotEmpty() && !ex.isCompleted) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = OledColors.AmberSoft,
                        border = BorderStroke(1.dp, OledColors.Amber.copy(alpha = 0.4f))
                    ) {
                        KaTeXStepsView(
                            lang = ui.lang,
                            hints = ui.hintsShown,
                            steps = emptyList(),
                            minHeightDp = 52,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // Chain feedback strip
                if (ui.practiceMode == PracticeMode.Chain && !ex.isCompleted && ui.chainFeedbackMsg != null) {
                    val ok = ui.chainFeedbackCorrect == true
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = if (ok) OledColors.GreenSoft else OledColors.RedSoft,
                        border = BorderStroke(1.dp, (if (ok) OledColors.Green else OledColors.Red).copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = ui.chainFeedbackMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = OledColors.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                // Plan Verdict Banner
                if (ui.practiceMode == PracticeMode.Plan || ex.isCompleted) {
                    AnimatedVisibility(visible = ui.lastGrade != null, enter = fadeIn(), exit = fadeOut()) {
                        val grade = ui.lastGrade
                        if (grade != null) {
                            val (bg, accent, icon) = when {
                                grade.isCorrect -> Triple(OledColors.GreenSoft, OledColors.Green, Icons.Rounded.CheckCircle)
                                grade.status == "wrong_order" -> Triple(OledColors.AmberSoft, OledColors.Amber, Icons.Rounded.WarningAmber)
                                else -> Triple(OledColors.RedSoft, OledColors.Red, Icons.Rounded.ErrorOutline)
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = bg,
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                                        Text(
                                            text = grade.message.get(ui.lang),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = OledColors.TextPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (!grade.isCorrect && !ex.isCompleted) {
                                        Text(strings.retryHintNotice, style = MaterialTheme.typography.labelSmall, color = OledColors.TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }

                if (!ex.isCompleted) {
                    if (ui.practiceMode == PracticeMode.Chain && ui.chainAtFinalCheck && ex.mentalChain?.finalCheck != null) {
                        // Final Sign / Value Bucket Check
                        val fc = ex.mentalChain.finalCheck
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Tip: Long-press any button for an Arabic explanation.",
                                style = MaterialTheme.typography.labelSmall,
                                color = OledColors.TextMuted
                            )
                            fc.options.chunked(3).forEach { rowOpts ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    rowOpts.forEach { opt ->
                                        val c = parseAccentColor(opt.colorHex)
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(52.dp)
                                                .clip(RoundedCornerShape(13.dp))
                                                .combinedClickable(
                                                    onClick = { onPickChainFinalBucket(opt.id) },
                                                    onLongClick = { showHelp(opt.id) }
                                                ),
                                            shape = RoundedCornerShape(13.dp),
                                            color = c.copy(alpha = 0.16f),
                                            border = BorderStroke(1.2.dp, c.copy(alpha = 0.7f))
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(opt.label(ui.lang), fontWeight = FontWeight.ExtraBold, color = c, fontSize = 14.sp)
                                            }
                                        }
                                    }
                                    repeat(3 - rowOpts.size) { Spacer(modifier = Modifier.weight(1f)) }
                                }
                            }
                        }
                    } else {
                        if (ui.practiceMode == PracticeMode.Plan) {
                            OrderedPlanBar(
                                selectedTools = ui.selectedTools,
                                toolById = { ui.toolById(it) },
                                lang = ui.lang,
                                isRtl = isRtl,
                                strings = strings,
                                onClear = onClearPlan,
                                onMoveEarlier = onMoveToolEarlier,
                                onMoveLater = onMoveToolLater,
                                onRemove = onRemoveTool
                            )
                        }

                        // Tool Grid
                        val tools = ui.toolsForActiveChapter
                        val columns = if (ex.chapter == "sequences") 2 else 3
                        val activeList = if (ui.practiceMode == PracticeMode.Chain) ui.chainPickedInStage else ui.selectedTools
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(
                                text = "Tip: Long-press any tool for an Arabic guide (when to use it).",
                                style = MaterialTheme.typography.labelSmall,
                                color = OledColors.TextMuted
                            )
                            tools.chunked(columns).forEach { rowTools ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    rowTools.forEach { tool ->
                                        val orderIdx = activeList.indexOf(tool.id)
                                        StrategyToolTile(
                                            tool = tool,
                                            lang = ui.lang,
                                            orderNumber = if (orderIdx >= 0) orderIdx + 1 else null,
                                            modifier = Modifier.weight(1f),
                                            onLongClick = { showHelp(tool.id) },
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onToggleTool(tool.id)
                                            }
                                        )
                                    }
                                    repeat(columns - rowTools.size) { Spacer(modifier = Modifier.weight(1f)) }
                                }
                            }
                        }

                        if (ui.practiceMode == PracticeMode.Plan) {
                            Button(
                                onClick = onSubmitStrategy,
                                enabled = ui.selectedTools.isNotEmpty() && !ui.isSubmitting,
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = OledColors.Green,
                                    contentColor = Color.Black,
                                    disabledContainerColor = OledColors.SurfaceElevated,
                                    disabledContentColor = OledColors.TextMuted
                                )
                            ) {
                                if (ui.isSubmitting) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.Black)
                                } else {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(19.dp))
                                    Spacer(modifier = Modifier.width(7.dp))
                                    Text(strings.checkPlanBtn, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }

                    // Hint & Reveal Row
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val remaining = (ex.totalHints - ui.hintsShown.size).coerceAtLeast(0)
                        OutlinedButton(
                            onClick = onRequestHint,
                            enabled = !ui.isLoadingHint && remaining > 0,
                            modifier = Modifier.weight(1f).height(40.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (remaining > 0) OledColors.Amber.copy(alpha = 0.5f) else OledColors.Border),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = if (remaining > 0) OledColors.Amber else OledColors.TextMuted, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("${strings.hintBtn} (${ui.hintsShown.size}/${ex.totalHints})", color = if (remaining > 0) OledColors.Amber else OledColors.TextMuted, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onRevealSolution,
                            enabled = !ui.isLoadingSolution,
                            modifier = Modifier.weight(1f).height(40.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, OledColors.BorderStrong),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            if (ui.isLoadingSolution) {
                                CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = OledColors.Primary)
                            } else {
                                Icon(Icons.Rounded.Visibility, contentDescription = null, tint = OledColors.Primary, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(strings.revealPlanBtn, color = OledColors.TextPrimary, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }
                } else {
                    // Completed State: Blueprint + Collapsible SymPy Proof + Twin & Next Row
                    val blueprint = ui.solution?.strategy ?: ex.strategy
                    if (blueprint != null) {
                        StrategyBlueprintCard(blueprint, ui.lang, strings)
                    }

                    val sol = ui.solution
                    if (sol != null && sol.steps.isNotEmpty()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = OledColors.Surface,
                            border = BorderStroke(1.dp, OledColors.Border)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable { onToggleProof() }.padding(horizontal = 12.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(if (ui.showProofExpanded) strings.hideProofBtn else strings.showProofBtn, style = MaterialTheme.typography.labelMedium, color = OledColors.Teal)
                                    Icon(if (ui.showProofExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null, tint = OledColors.Teal)
                                }
                                AnimatedVisibility(visible = ui.showProofExpanded) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (sol.answerLatex.isNotBlank()) {
                                            Surface(
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(12.dp),
                                                color = OledColors.GreenSoft,
                                                border = BorderStroke(1.dp, OledColors.Green.copy(alpha = 0.45f))
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp)) {
                                                    Text(strings.finalAnswerLabel, style = MaterialTheme.typography.labelSmall, color = OledColors.Green)
                                                    KaTeXFormulaView(
                                                        latex = sol.answerLatex,
                                                        displayMode = true,
                                                        fontPx = 20f,
                                                        minScale = 0.72f,
                                                        centerWhenFits = true,
                                                        minHeightDp = 42
                                                    )
                                                }
                                            }
                                        }
                                        KaTeXStepsView(ui.lang, emptyList(), sol.steps, minHeightDp = 90)
                                    }
                                }
                            }
                        }
                    }

                    // Twin Contrast + Next Button Row
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onLoadTwin,
                            enabled = !ui.isLoadingExercise,
                            modifier = Modifier.weight(0.85f).height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.2.dp, OledColors.Amber.copy(alpha = 0.65f)),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Rounded.CompareArrows, contentDescription = null, tint = OledColors.Amber, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(strings.twinBtnLabel, color = OledColors.Amber, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        Button(
                            onClick = onNewExercise,
                            enabled = !ui.isLoadingExercise,
                            modifier = Modifier.weight(1.15f).height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = OledColors.Primary, contentColor = Color.White)
                        ) {
                            if (ui.isLoadingExercise) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.nextAfterComplete, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        } // end else (Plan / Chain)
        Spacer(modifier = Modifier.height(6.dp))
    }

    helpEntry?.let { entry ->
        ArabicHelpSheet(help = entry, onDismiss = { helpEntry = null })
    }
}

@Composable
private fun BlitzArenaView(
    ui: BacLimitsUiState,
    strings: AppStrings,
    isRtl: Boolean,
    onStartBlitz: () -> Unit,
    onToggleTool: (String) -> Unit,
    onClearBlitzTools: () -> Unit,
    onSubmitBlitz: () -> Unit,
    onLongPressHelp: (String) -> Unit
) {
    val bz = ui.blitz
    val haptic = LocalHapticFeedback.current

    when {
        !bz.active && !bz.finished -> {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                shape = RoundedCornerShape(20.dp),
                color = OledColors.Surface,
                border = BorderStroke(1.dp, OledColors.Amber.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = OledColors.Amber, modifier = Modifier.size(44.dp))
                    Text(strings.blitzStartTitle, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                    Text(strings.blitzStartDesc, style = MaterialTheme.typography.bodyMedium, color = OledColors.TextSecondary, textAlign = TextAlign.Center)
                    Button(
                        onClick = onStartBlitz,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = OledColors.Amber, contentColor = Color.Black)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.blitzStartBtn, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
        bz.finished -> {
            val avg = if (bz.attemptCount > 0) String.format(Locale.US, "%.1fs", bz.totalTimeSec / bz.attemptCount) else "—"
            val fast = bz.fastestSec?.let { String.format(Locale.US, "%.1fs", it) } ?: "—"
            val acc = if (bz.attemptCount > 0) "${(bz.correctCount * 100) / bz.attemptCount}%" else "0%"
            Surface(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                shape = RoundedCornerShape(20.dp),
                color = OledColors.Surface,
                border = BorderStroke(1.2.dp, OledColors.Primary)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(strings.blitzSummaryTitle, style = MaterialTheme.typography.titleLarge)
                    Text("${bz.score} ${strings.blitzScoreLabel}", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = OledColors.Amber)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BlitzStatTile("${bz.correctCount}/${bz.attemptCount} ($acc)", strings.blitzCorrectLabel, OledColors.Green, Modifier.weight(1f))
                        BlitzStatTile("${bz.bestStreak}", strings.blitzBestStreakLabel, OledColors.Amber, Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BlitzStatTile(avg, strings.blitzAvgTimeLabel, OledColors.Teal, Modifier.weight(1f))
                        BlitzStatTile(fast, strings.blitzFastestLabel, OledColors.Primary, Modifier.weight(1f))
                    }
                    Button(
                        onClick = onStartBlitz,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = OledColors.Primary)
                    ) {
                        Text(strings.blitzRetryBtn, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
        else -> {
            val mult = minOf(3, 1 + (bz.streak / 3))
            val timerColor = if (bz.remainingSec <= 12) OledColors.Red else OledColors.Amber
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BlitzHeaderBadge("${bz.remainingSec}s", timerColor, Modifier.weight(1f))
                BlitzHeaderBadge("${bz.score} ${strings.blitzScoreLabel}", OledColors.Green, Modifier.weight(1f))
                BlitzHeaderBadge("×$mult  🔥${bz.streak}", OledColors.Primary, Modifier.weight(1f))
            }

            if (bz.lastFeedback != null) {
                val ok = bz.lastFeedbackCorrect == true
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = if (ok) OledColors.GreenSoft else OledColors.RedSoft
                ) {
                    Text(
                        text = bz.lastFeedback,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (ok) OledColors.Green else OledColors.Red,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val card = bz.currentExercise
            if (card != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = OledColors.Background,
                    border = BorderStroke(1.dp, OledColors.BorderStrong)
                ) {
                    KaTeXFormulaView(
                        latex = card.fullLimitLatex,
                        displayMode = true,
                        fontPx = 21f,
                        minScale = 0.68f,
                        centerWhenFits = true,
                        minHeightDp = 80
                    )
                }
                OrderedPlanBar(
                    selectedTools = bz.selectedTools,
                    toolById = { ui.toolById(it) },
                    lang = ui.lang,
                    isRtl = isRtl,
                    strings = strings,
                    onClear = onClearBlitzTools,
                    onMoveEarlier = {},
                    onMoveLater = {},
                    onRemove = onToggleTool
                )
                val tools = ui.toolsForActiveChapter
                val columns = if (ui.selectedChapter == "sequences") 2 else 3
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    tools.chunked(columns).forEach { rowTools ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowTools.forEach { tool ->
                                val idx = bz.selectedTools.indexOf(tool.id)
                                StrategyToolTile(
                                    tool = tool,
                                    lang = ui.lang,
                                    orderNumber = if (idx >= 0) idx + 1 else null,
                                    modifier = Modifier.weight(1f),
                                    onLongClick = { onLongPressHelp(tool.id) },
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleTool(tool.id)
                                    }
                                )
                            }
                            repeat(columns - rowTools.size) { Spacer(modifier = Modifier.weight(1f)) }
                        }
                    }
                }
                Button(
                    onClick = onSubmitBlitz,
                    enabled = bz.selectedTools.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = OledColors.Green, contentColor = Color.Black)
                ) {
                    Text(strings.checkPlanBtn, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
private fun OrderedPlanBar(
    selectedTools: List<String>,
    toolById: (String) -> StrategyTool?,
    lang: String,
    isRtl: Boolean,
    strings: AppStrings,
    onClear: () -> Unit,
    onMoveEarlier: (String) -> Unit,
    onMoveLater: (String) -> Unit,
    onRemove: (String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        color = OledColors.Surface,
        border = BorderStroke(1.dp, if (selectedTools.isNotEmpty()) OledColors.Primary.copy(alpha = 0.55f) else OledColors.Border)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Rounded.Route, contentDescription = null, tint = OledColors.Primary, modifier = Modifier.size(16.dp))
                    Text(strings.yourPlanTitle, style = MaterialTheme.typography.labelMedium, color = OledColors.TextPrimary)
                }
                if (selectedTools.isNotEmpty()) {
                    Row(
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onClear() }.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = OledColors.Red, modifier = Modifier.size(14.dp))
                        Text(strings.clearPlanBtn, style = MaterialTheme.typography.labelSmall, color = OledColors.Red)
                    }
                }
            }
            if (selectedTools.isEmpty()) {
                Text(strings.yourPlanEmpty, style = MaterialTheme.typography.bodySmall, color = OledColors.TextMuted, modifier = Modifier.padding(vertical = 3.dp))
            } else {
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    selectedTools.forEachIndexed { idx, tid ->
                        val tool = toolById(tid)
                        val accent = parseAccentColor(tool?.colorHex ?: "#3B82F6")
                        Surface(shape = RoundedCornerShape(11.dp), color = accent.copy(alpha = 0.16f), border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))) {
                            Row(modifier = Modifier.padding(start = 6.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(modifier = Modifier.size(19.dp).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                                    Text((idx + 1).toString(), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.Black)
                                }
                                Text(tool?.shortLabel(lang) ?: tid, style = MaterialTheme.typography.labelMedium, color = OledColors.TextPrimary, maxLines = 1)
                                if (idx > 0) {
                                    Icon(if (isRtl) Icons.AutoMirrored.Rounded.ArrowForward else Icons.AutoMirrored.Rounded.ArrowBack, null, tint = OledColors.TextSecondary, modifier = Modifier.size(15.dp).clickable { onMoveEarlier(tid) })
                                }
                                if (idx < selectedTools.lastIndex) {
                                    Icon(if (isRtl) Icons.AutoMirrored.Rounded.ArrowBack else Icons.AutoMirrored.Rounded.ArrowForward, null, tint = OledColors.TextSecondary, modifier = Modifier.size(15.dp).clickable { onMoveLater(tid) })
                                }
                                Icon(Icons.Rounded.Close, null, tint = OledColors.TextMuted, modifier = Modifier.size(15.dp).clickable { onRemove(tid) })
                            }
                        }
                        if (idx < selectedTools.lastIndex) {
                            Icon(if (isRtl) Icons.AutoMirrored.Rounded.ArrowBack else Icons.AutoMirrored.Rounded.ArrowForward, null, tint = OledColors.TextMuted, modifier = Modifier.size(13.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StrategyToolTile(tool: StrategyTool, lang: String, orderNumber: Int?, modifier: Modifier = Modifier, onLongClick: () -> Unit = {}, onClick: () -> Unit) {
    val accent = parseAccentColor(tool.colorHex)
    val selected = orderNumber != null
    Surface(
        modifier = modifier
            .height(66.dp)
            .clip(RoundedCornerShape(13.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(13.dp),
        color = if (selected) accent.copy(alpha = 0.20f) else OledColors.Surface,
        border = BorderStroke(if (selected) 1.6.dp else 1.dp, if (selected) accent else OledColors.BorderStrong)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 6.dp)) {
            if (orderNumber != null) {
                Box(modifier = Modifier.size(19.dp).clip(CircleShape).background(accent).align(Alignment.TopEnd), contentAlignment = Alignment.Center) {
                    Text(orderNumber.toString(), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.Black)
                }
            } else {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(accent.copy(alpha = 0.85f)).align(Alignment.TopEnd))
            }
            Column(modifier = Modifier.fillMaxWidth().align(Alignment.CenterStart).padding(end = if (selected) 22.dp else 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(tool.shortLabel(lang), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (selected) Color.White else OledColors.TextPrimary, maxLines = 2, lineHeight = 14.sp, overflow = TextOverflow.Ellipsis)
                Text(tool.symbolHint, fontSize = 9.5.sp, color = if (selected) accent else OledColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun StrategyBlueprintCard(blueprint: StrategyBlueprint, lang: String, strings: AppStrings) {
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = OledColors.Surface, border = BorderStroke(1.dp, OledColors.Primary.copy(alpha = 0.45f))) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Route, contentDescription = null, tint = OledColors.Primary, modifier = Modifier.size(18.dp))
                    Text(strings.blueprintTitle, style = MaterialTheme.typography.titleMedium)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (blueprint.canonicalOrder.size > 1) {
                        Surface(color = if (blueprint.strictOrder) OledColors.AmberSoft else OledColors.TealSoft, shape = RoundedCornerShape(99.dp)) {
                            Text(if (blueprint.strictOrder) strings.strictOrderBadge else strings.parallelOrderBadge, style = MaterialTheme.typography.labelSmall, color = if (blueprint.strictOrder) OledColors.Amber else OledColors.Teal, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
                        }
                    }
                    if (blueprint.indeterminateForm.isNotBlank()) {
                        Surface(color = OledColors.SurfaceElevated, shape = RoundedCornerShape(99.dp), border = BorderStroke(1.dp, OledColors.BorderStrong)) {
                            Text(blueprint.indeterminateForm.replace("oo", "∞"), style = MaterialTheme.typography.labelSmall, color = OledColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
                        }
                    }
                }
            }
            val trap = blueprint.trapNote?.get(lang).orEmpty()
            if (trap.isNotBlank()) {
                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(11.dp), color = OledColors.RedSoft, border = BorderStroke(1.dp, OledColors.Red.copy(alpha = 0.45f))) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = OledColors.Red, modifier = Modifier.size(16.dp))
                        Text("${strings.trapWarningTitle}: $trap", style = MaterialTheme.typography.bodySmall, color = Color(0xFFFECACA), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            blueprint.stepCards.forEachIndexed { idx, card ->
                val accent = parseAccentColor(card.colorHex)
                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = OledColors.SurfaceElevated, border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                            Text((idx + 1).toString(), fontWeight = FontWeight.ExtraBold, color = Color.Black, fontSize = 12.sp)
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(card.label(lang), style = MaterialTheme.typography.titleMedium, color = accent, fontSize = 14.sp)
                            KaTeXProseView(card.reason(lang), lang, fontPx = 12.5f, colorHex = "#e2e8f0", fallbackColor = OledColors.TextPrimary, minHeightDp = 18)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ModePill(label: String, selected: Boolean, accent: Color, modifier: Modifier = Modifier, onLongClick: () -> Unit = {}, onClick: () -> Unit) {
    Surface(
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accent.copy(alpha = 0.20f) else OledColors.Surface,
        border = BorderStroke(1.dp, if (selected) accent else OledColors.Border)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, fontSize = 11.5.sp, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium, color = if (selected) accent else OledColors.TextSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun IconTileBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, tint: Color, onClick: () -> Unit) {
    Surface(modifier = Modifier.size(40.dp).clickable { onClick() }, shape = RoundedCornerShape(12.dp), color = OledColors.Surface, border = BorderStroke(1.dp, OledColors.BorderStrong)) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(18.dp)) }
    }
}

@Composable
private fun BlitzHeaderBadge(text: String, color: Color, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.height(34.dp), shape = RoundedCornerShape(10.dp), color = color.copy(alpha = 0.14f), border = BorderStroke(1.dp, color.copy(alpha = 0.5f))) {
        Box(contentAlignment = Alignment.Center) { Text(text, color = color, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, fontFamily = FontFamily.Monospace) }
    }
}

@Composable
private fun BlitzStatTile(value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(12.dp), color = OledColors.SurfaceElevated, border = BorderStroke(1.dp, OledColors.Border)) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontWeight = FontWeight.ExtraBold, color = color, fontSize = 16.sp)
            Text(label, style = MaterialTheme.typography.labelSmall, color = OledColors.TextSecondary)
        }
    }
}

@Composable
private fun ChapterTabPill(label: String, selected: Boolean, locked: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(modifier = modifier.height(34.dp).clickable { onClick() }, shape = RoundedCornerShape(10.dp), color = if (selected) OledColors.PrimarySoft else OledColors.SurfaceElevated, border = BorderStroke(1.dp, if (selected) OledColors.Primary else OledColors.Border)) {
        Row(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (locked) { Icon(Icons.Rounded.Lock, contentDescription = null, tint = OledColors.Amber, modifier = Modifier.size(12.dp)); Spacer(modifier = Modifier.width(4.dp)) }
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) Color(0xFF93C5FD) else OledColors.TextSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun SelectorChip(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(modifier = modifier.height(40.dp).clickable { onClick() }, shape = RoundedCornerShape(12.dp), color = OledColors.Surface, border = BorderStroke(1.dp, OledColors.BorderStrong)) {
        Row(modifier = Modifier.fillMaxSize().padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) { Icon(icon, contentDescription = null, tint = OledColors.Primary, modifier = Modifier.size(15.dp)); Spacer(modifier = Modifier.width(5.dp)) }
                Text(text, style = MaterialTheme.typography.labelSmall, color = OledColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = OledColors.TextSecondary, modifier = Modifier.size(16.dp))
        }
    }
}

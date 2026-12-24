package com.ayoub.baclimits.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ayoub.baclimits.data.CurriculumCatalog
import com.ayoub.baclimits.data.StrategyTool
import com.ayoub.baclimits.data.TechniqueMastery
import com.ayoub.baclimits.ui.i18n.AppStrings
import com.ayoub.baclimits.ui.screens.parseAccentColor
import com.ayoub.baclimits.ui.theme.OledColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TechniquePickerSheet(
    selectedChapter: String,
    selectedTechnique: String,
    techniqueMasteryMap: Map<String, TechniqueMastery> = emptyMap(),
    strings: AppStrings,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val orderedKeys = remember(selectedChapter) {
        listOf("adaptive") + CurriculumCatalog.techniquesForChapter(selectedChapter)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = OledColors.Surface,
        contentColor = OledColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.techniqueLabel, style = MaterialTheme.typography.titleLarge)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = OledColors.PrimarySoft,
                    border = BorderStroke(1.dp, OledColors.Primary.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = if (selectedChapter == "sequences") strings.chapterSequences else strings.chapterLimits,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF93C5FD),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            orderedKeys.forEach { key ->
                val selected = key == selectedTechnique
                val mastery = techniqueMasteryMap[key]
                val isLocked = mastery != null && !mastery.isUnlocked && key != "adaptive"
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(key) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) OledColors.PrimarySoft else OledColors.SurfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        when {
                            selected -> OledColors.Primary
                            isLocked -> OledColors.Border
                            else -> OledColors.BorderStrong
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = strings.techniques[key] ?: key,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = when {
                                        selected -> Color(0xFF93C5FD)
                                        isLocked -> OledColors.TextSecondary
                                        else -> OledColors.TextPrimary
                                    }
                                )
                                if (isLocked) {
                                    Icon(Icons.Rounded.Lock, contentDescription = strings.lockedSkillTag, tint = OledColors.Amber, modifier = Modifier.size(14.dp))
                                } else if (mastery != null && mastery.attempts > 0) {
                                    Text(
                                        text = "${mastery.percent}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OledColors.Teal
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            val descText = if (isLocked && mastery?.unlockHint != null) {
                                mastery.unlockHint.get(strings.langCode).ifBlank { strings.techniqueDescriptions[key] ?: "" }
                            } else {
                                strings.techniqueDescriptions[key] ?: ""
                            }
                            Text(
                                text = descText,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isLocked) OledColors.Amber else OledColors.TextSecondary
                            )
                        }
                        if (selected) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = OledColors.Primary)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DifficultyPickerSheet(
    selectedDifficulty: Int,
    strings: AppStrings,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = OledColors.Surface,
        contentColor = OledColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(strings.difficultyLabel, style = MaterialTheme.typography.titleLarge)
            listOf(0, 1, 2, 3).forEach { lvl ->
                val selected = lvl == selectedDifficulty
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(lvl) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) OledColors.PrimarySoft else OledColors.SurfaceElevated,
                    border = BorderStroke(1.dp, if (selected) OledColors.Primary else OledColors.Border)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strings.difficulties[lvl] ?: lvl.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (selected) Color(0xFF93C5FD) else OledColors.TextPrimary
                        )
                        if (selected) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = OledColors.Primary)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolGuideSheet(
    chapter: String,
    tools: List<StrategyTool>,
    lang: String,
    strings: AppStrings,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = OledColors.Surface,
        contentColor = OledColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.HelpOutline, contentDescription = null, tint = OledColors.Amber)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${strings.toolGuideTitle} • ${if (chapter == "sequences") strings.chapterSequences else strings.chapterLimits}",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = strings.close)
                }
            }

            tools.forEach { tool ->
                val accent = parseAccentColor(tool.colorHex)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = OledColors.SurfaceElevated,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(tool.label(lang), style = MaterialTheme.typography.titleMedium, color = accent)
                                Text(tool.symbolHint, style = MaterialTheme.typography.labelSmall, color = OledColors.TextMuted)
                            }
                            Text(tool.desc(lang), style = MaterialTheme.typography.bodySmall, color = OledColors.TextSecondary)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
fun LoadSeedDialog(
    strings: AppStrings,
    onConfirmSeed: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var seedInput by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OledColors.SurfaceElevated,
        titleContentColor = OledColors.TextPrimary,
        textContentColor = OledColors.TextSecondary,
        title = { Text(strings.loadSeedTitle, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = seedInput,
                    onValueChange = { seedInput = it },
                    placeholder = { Text(strings.seedPlaceholder) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OledColors.Primary,
                        unfocusedBorderColor = OledColors.BorderStrong,
                        focusedTextColor = OledColors.TextPrimary,
                        unfocusedTextColor = OledColors.TextPrimary
                    )
                )
                OutlinedButton(
                    onClick = {
                        val pasted = clipboard.getText()?.text?.trim().orEmpty()
                        if (pasted.isNotEmpty()) seedInput = pasted
                    },
                    border = BorderStroke(1.dp, OledColors.BorderStrong),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.pasteFromClipboard)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = seedInput.trim()
                    if (clean.isNotEmpty()) onConfirmSeed(clean)
                },
                enabled = seedInput.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = OledColors.Primary)
            ) {
                Text(strings.loadSeedSubmit, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel, color = OledColors.TextSecondary)
            }
        }
    )
}

@Composable
fun ResetProgressDialog(
    strings: AppStrings,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OledColors.SurfaceElevated,
        titleContentColor = OledColors.TextPrimary,
        textContentColor = OledColors.TextSecondary,
        title = { Text(strings.resetConfirmTitle, style = MaterialTheme.typography.titleLarge) },
        text = { Text(strings.resetConfirmDesc, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = OledColors.Red, contentColor = Color.Black)
            ) {
                Text(strings.resetConfirmAction, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel, color = OledColors.TextSecondary)
            }
        }
    )
}

package com.ayoub.baclimits.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ayoub.baclimits.core.BuildConfig
import com.ayoub.baclimits.ui.i18n.AppStrings
import com.ayoub.baclimits.ui.theme.OledColors

@Composable
fun SettingsScreen(
    displayName: String,
    username: String,
    lang: String,
    instantSightMode: Boolean,
    snowfallEnabled: Boolean = false,
    strings: AppStrings,
    onToggleInstantSight: (Boolean) -> Unit,
    onToggleSnowfall: (Boolean) -> Unit = {},
    onSwitchLanguage: (String) -> Unit,
    onOpenToolGuide: () -> Unit,
    onOpenResetDialog: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Offline Full Engine Hero Card
        SettingsSectionCard(
            title = strings.settingsEngineSection,
            icon = Icons.Rounded.OfflinePin,
            accent = OledColors.Green
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.settingsEngineTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = OledColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = OledColors.GreenSoft,
                    shape = RoundedCornerShape(99.dp),
                    border = BorderStroke(1.dp, OledColors.Green.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall,
                        color = OledColors.Green,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = strings.settingsEngineDesc,
                style = MaterialTheme.typography.bodySmall,
                color = OledColors.TextSecondary
            )
        }

        // Mental Training Mode Preferences
        SettingsSectionCard(
            title = strings.settingsModeSection,
            icon = Icons.Rounded.AutoAwesome,
            accent = OledColors.Primary
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(strings.instantSightTitle, style = MaterialTheme.typography.titleMedium)
                    Text(strings.instantSightDesc, style = MaterialTheme.typography.bodySmall, color = OledColors.TextSecondary)
                }
                Spacer(modifier = Modifier.width(10.dp))
                Switch(
                    checked = instantSightMode,
                    onCheckedChange = onToggleInstantSight,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = OledColors.Primary
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.AcUnit, contentDescription = null, tint = Color(0xFF93C5FD), modifier = Modifier.size(18.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Ambient Snowfall", style = MaterialTheme.typography.titleMedium)
                        Text("Soft decorative snow drifting across the entire app (lightweight OLED effect).", style = MaterialTheme.typography.bodySmall, color = OledColors.TextSecondary)
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Switch(
                    checked = snowfallEnabled,
                    onCheckedChange = onToggleSnowfall,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = OledColors.Teal
                    )
                )
            }

            Button(
                onClick = onOpenToolGuide,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OledColors.PrimarySoft,
                    contentColor = Color(0xFF93C5FD)
                ),
                border = BorderStroke(1.dp, OledColors.Primary.copy(alpha = 0.5f))
            ) {
                Icon(Icons.Rounded.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(7.dp))
                Text(strings.toolGuideBtn, fontWeight = FontWeight.Bold)
            }
        }

        // Language Section
        SettingsSectionCard(
            title = strings.languageSection,
            icon = Icons.Rounded.Translate,
            accent = OledColors.Teal
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(12.dp),
                color = OledColors.PrimarySoft,
                border = BorderStroke(1.dp, OledColors.Primary)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "English (LTR)",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF93C5FD)
                    )
                }
            }
        }

        // Local Profile & Reset
        SettingsSectionCard(
            title = strings.profileSection,
            icon = Icons.Rounded.Person,
            accent = OledColors.Amber
        ) {
            Column {
                Text(displayName.ifBlank { username }, style = MaterialTheme.typography.titleMedium)
                Text("@$username • SQLite Local", style = MaterialTheme.typography.bodySmall, color = OledColors.TextSecondary)
            }

            OutlinedButton(
                onClick = onOpenResetDialog,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, OledColors.Red.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = OledColors.Red)
            ) {
                Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.resetProgressBtn, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    accent: Color,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = OledColors.Surface,
        border = BorderStroke(1.dp, OledColors.Border)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

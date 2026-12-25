package com.faresblur.app.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faresblur.app.AppContainer
import com.faresblur.app.BuildConfig
import com.faresblur.app.settings.AppLanguage
import com.faresblur.app.settings.FaresSettings
import com.faresblur.app.settings.ThemeVariant
import com.faresblur.app.ui.FaresActions
import com.faresblur.app.ui.FaresViewModel
import com.faresblur.app.ui.Routes
import com.faresblur.app.ui.components.FaresCard
import com.faresblur.app.ui.components.FaresScreen
import com.faresblur.app.ui.components.InfoBanner
import com.faresblur.app.ui.components.PillTone
import com.faresblur.app.ui.components.SectionHeader
import com.faresblur.app.ui.components.SegmentRow
import com.faresblur.app.ui.components.SliderRow
import com.faresblur.app.ui.components.StatusPill
import com.faresblur.app.ui.components.ToggleRow
import com.faresblur.app.ui.i18n.FaresStrings
import com.faresblur.app.ui.theme.faresPalette

@Composable
fun SettingsScreen(
    container: AppContainer,
    strings: FaresStrings,
    actions: FaresActions,
    onNavigate: (String) -> Unit,
) {
    val palette = faresPalette
    val viewModel: FaresViewModel = viewModel(factory = FaresViewModel.factory(container))
    val settings by viewModel.settings.collectAsState()
    val selfTest by viewModel.selfTest.collectAsState()
    val logs by viewModel.logs.collectAsState()

    FaresScreen(title = strings.settingsTitle, subtitle = strings.appName) {
        SectionHeader(strings.settingsLanguage)
        FaresCard {
            SegmentRow(
                options = listOf("العربية", "English"),
                selectedIndex = if (settings.language == AppLanguage.ARABIC) 0 else 1,
                onSelect = { index ->
                    viewModel.setLanguage(if (index == 0) AppLanguage.ARABIC else AppLanguage.ENGLISH)
                },
            )
        }

        Spacer(Modifier.height(14.dp))
        SectionHeader(strings.settingsTheme)
        FaresCard {
            SegmentRow(
                options = listOf(strings.themeOled, strings.themeMidnight),
                selectedIndex = if (settings.theme == ThemeVariant.OLED) 0 else 1,
                onSelect = { index ->
                    viewModel.setTheme(if (index == 0) ThemeVariant.OLED else ThemeVariant.MIDNIGHT)
                },
            )
            Spacer(Modifier.height(10.dp))
            ToggleRow(
                title = strings.settingsNotifications,
                checked = settings.notificationsEnabled,
                onCheckedChange = { enabled ->
                    viewModel.update { it.copy(notificationsEnabled = enabled) }
                    if (enabled) actions.requestNotifications()
                },
            )
            SliderRow(
                title = strings.settingsRetentionDays,
                value = settings.historyRetentionDays.toFloat(),
                valueLabel = settings.historyRetentionDays.toString(),
                valueRange = 0f..120f,
                onValueChange = { value -> viewModel.update { it.copy(historyRetentionDays = value.toInt()) } },
            )
        }

        Spacer(Modifier.height(14.dp))
        SectionHeader(strings.settingsDiagnostics)
        FaresCard {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { viewModel.runSelfTest() },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                ) {
                    androidx.compose.material3.Icon(
                        Icons.Outlined.Science,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.height(16.dp),
                    )
                    Text(strings.settingsRunSelfTest, color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(onClick = { viewModel.refreshLogs() }, shape = RoundedCornerShape(12.dp)) {
                    Text(strings.commonRefresh, color = palette.accentSecondary, style = MaterialTheme.typography.labelLarge)
                }
            }
            if (selfTest.lines.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                selfTest.lines.forEach { line ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(line.label, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        StatusPill(
                            text = line.detail,
                            tone = if (line.passed) PillTone.ACTIVE else PillTone.DANGER,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(strings.settingsLogs, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Spacer(Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.backgroundElevated)
                    .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                    .padding(10.dp)
                    .height(200.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (logs.isEmpty()) {
                    Text(strings.historyEmpty, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                } else {
                    Text(
                        text = logs.joinToString("\n"),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = palette.textSecondary,
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        SectionHeader(strings.aiTitle)
        FaresCard {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onNavigate(Routes.AI) }, shape = RoundedCornerShape(12.dp)) {
                    Text(strings.aiTitle, color = palette.accentSecondary, style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(onClick = { onNavigate(Routes.PRIVACY) }, shape = RoundedCornerShape(12.dp)) {
                    Text(strings.privacyTitle, color = palette.accentSecondary, style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(onClick = { onNavigate(Routes.PERMISSIONS) }, shape = RoundedCornerShape(12.dp)) {
                    Text(strings.permTitle, color = palette.accentSecondary, style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(10.dp))
            InfoBanner(strings.settingsVpnNote, PillTone.NEUTRAL)
        }

        Spacer(Modifier.height(14.dp))
        SectionHeader(strings.settingsAbout)
        FaresCard {
            Text(
                text = "${strings.settingsVersion}: ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary,
            )
            Text(
                text = "${strings.settingsDeviceProfile}: ${container.visionAi.deviceProfile()}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    viewModel.update { FaresSettings() }
                    viewModel.refreshExternalState()
                },
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(strings.settingsReset, color = palette.danger, style = MaterialTheme.typography.labelLarge)
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = strings.tagline,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
        )
    }
}

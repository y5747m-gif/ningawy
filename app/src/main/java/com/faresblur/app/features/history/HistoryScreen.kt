package com.faresblur.app.features.history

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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Upload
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
import com.faresblur.app.database.EventKind
import com.faresblur.app.ui.FaresViewModel
import com.faresblur.app.ui.components.EmptyState
import com.faresblur.app.ui.components.FaresCard
import com.faresblur.app.ui.components.FaresScreen
import com.faresblur.app.ui.components.InfoBanner
import com.faresblur.app.ui.components.MetricTile
import com.faresblur.app.ui.components.PillTone
import com.faresblur.app.ui.components.SectionHeader
import com.faresblur.app.ui.components.SliderRow
import com.faresblur.app.ui.i18n.FaresStrings
import com.faresblur.app.ui.theme.faresPalette

@Composable
fun HistoryScreen(container: AppContainer, strings: FaresStrings) {
    val palette = faresPalette
    val viewModel: FaresViewModel = viewModel(factory = FaresViewModel.factory(container))
    val history by viewModel.history.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val exported by viewModel.exportedStats.collectAsState()

    FaresScreen(title = strings.historyTitle, subtitle = strings.historySubtitle) {
        FaresCard(glow = history.totalEvents > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    value = history.totalEvents.toString(),
                    label = strings.historyTotal,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    value = history.domainRules.toString(),
                    label = strings.webRules.replace("%1\$d", "").trim(),
                    modifier = Modifier.weight(1f),
                    accent = palette.success,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    value = history.count(EventKind.IMAGE).toString(),
                    label = strings.historyImages,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    value = history.count(EventKind.VIDEO).toString(),
                    label = strings.historyVideos,
                    modifier = Modifier.weight(1f),
                    accent = palette.accentSecondary,
                )
                MetricTile(
                    value = history.count(EventKind.WEBSITE).toString(),
                    label = strings.historyWebsites,
                    modifier = Modifier.weight(1f),
                    accent = palette.warning,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    value = history.count(EventKind.SEARCH).toString(),
                    label = strings.historySearches,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    value = history.count(EventKind.TEXT).toString(),
                    label = strings.historyText,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    value = history.count(EventKind.SYSTEM).toString(),
                    label = strings.historySystem,
                    modifier = Modifier.weight(1f),
                    accent = palette.textSecondary,
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        InfoBanner(strings.historyPrivacy, PillTone.ACTIVE)

        Spacer(Modifier.height(16.dp))
        SectionHeader(strings.historyTopApps)
        FaresCard {
            if (history.topApps.isEmpty()) {
                EmptyState(strings.historyEmpty, Icons.Outlined.History)
            } else {
                history.topApps.forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = entry.appPackage ?: strings.commonUnknown,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                        )
                        Text(
                            text = entry.total.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accentSecondary,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        SectionHeader(strings.dashRecentTitle)
        FaresCard {
            if (history.recent.isEmpty()) {
                EmptyState(strings.historyEmpty, Icons.Outlined.History)
            } else {
                Column(Modifier.height(280.dp).verticalScroll(rememberScrollState())) {
                    history.recent.forEach { event ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${event.kind.name.lowercase()} · ${event.category ?: "-"} · ${event.action.name.lowercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textPrimary,
                            )
                            Text(
                                text = event.confidence.let { String.format(java.util.Locale.US, "%.0f%%", it * 100) },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                            )
                        }
                        event.detail?.let { detail ->
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        FaresCard {
            SliderRow(
                title = strings.historyRetention,
                value = settings.historyRetentionDays.toFloat(),
                valueLabel = settings.historyRetentionDays.toString(),
                valueRange = 0f..90f,
                onValueChange = { value -> viewModel.update { it.copy(historyRetentionDays = value.toInt()) } },
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { viewModel.clearHistory() },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.danger.copy(alpha = 0.85f)),
                ) {
                    androidx.compose.material3.Icon(
                        Icons.Outlined.Delete,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.height(16.dp),
                    )
                    Spacer(Modifier.height(0.dp))
                    Text(strings.historyClear, color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(onClick = { viewModel.exportStats() }, shape = RoundedCornerShape(12.dp)) {
                    Text(strings.historyExport, color = palette.accentSecondary, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        exported?.let { json ->
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.backgroundElevated)
                    .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                    .padding(12.dp)
                    .height(220.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = json,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = palette.textSecondary,
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { viewModel.clearExportedStats() }, shape = RoundedCornerShape(12.dp)) {
                Text(strings.commonDone, color = palette.accentSecondary)
            }
        }
    }
}

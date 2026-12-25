package com.faresblur.app.features.modules

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faresblur.app.AppContainer
import com.faresblur.app.ai.text.ExplicitTextClassifier
import com.faresblur.app.ai.video.FrameSamplingPolicy
import com.faresblur.app.ui.FaresViewModel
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
import java.util.Locale

@Composable
fun ImageProtectionScreen(container: AppContainer, strings: FaresStrings) {
    val palette = faresPalette
    val viewModel: FaresViewModel = viewModel(factory = FaresViewModel.factory(container))
    val settings by viewModel.settings.collectAsState()
    val snapshot by viewModel.snapshot.collectAsState()

    FaresScreen(title = strings.imageTitle, subtitle = strings.imageSubtitle) {
        FaresCard(glow = settings.imageProtectionEnabled) {
            ToggleRow(
                title = strings.imageEnable,
                checked = settings.imageProtectionEnabled,
                onCheckedChange = { enabled -> viewModel.update { it.copy(imageProtectionEnabled = enabled) } },
            )
            Spacer(Modifier.height(8.dp))
            ToggleRow(
                title = strings.dashSocial,
                description = strings.socialSubtitle,
                checked = settings.socialProtectionEnabled,
                onCheckedChange = { enabled -> viewModel.update { it.copy(socialProtectionEnabled = enabled) } },
            )
            Spacer(Modifier.height(8.dp))
            ToggleRow(
                title = strings.aiBlurIntensity,
                description = "${settings.blurIntensity} / 100",
                checked = settings.blurFullScreen,
                onCheckedChange = { full -> viewModel.update { it.copy(blurFullScreen = full) } },
            )
        }
        Spacer(Modifier.height(14.dp))
        InfoBanner(strings.imageNote, PillTone.WARNING)
        Spacer(Modifier.height(14.dp))
        SectionHeader(strings.dashHealthTitle)
        FaresCard {
            MetricRow(strings.healthCapture, if (snapshot.captureRunning) strings.dashHealthy else strings.dashFailed,
                if (snapshot.captureRunning) PillTone.ACTIVE else PillTone.DANGER)
            MetricRow(strings.healthOverlay, if (snapshot.capabilities.granted(com.faresblur.app.permissions.CapabilityKind.OVERLAY)) strings.dashHealthy else strings.dashFailed,
                if (snapshot.capabilities.granted(com.faresblur.app.permissions.CapabilityKind.OVERLAY)) PillTone.ACTIVE else PillTone.DANGER)
            Spacer(Modifier.height(6.dp))
            Text(
                text = String.format(Locale.US, strings.dashSamples, snapshot.stats.framesSeen.toInt()),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
            )
            Text(
                text = "protections=${snapshot.stats.protections} duplicates=${snapshot.stats.duplicatesSkipped} dropped=${snapshot.stats.droppedWhileBusy}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
            )
        }
    }
}

@Composable
fun VideoProtectionScreen(container: AppContainer, strings: FaresStrings) {
    val palette = faresPalette
    val viewModel: FaresViewModel = viewModel(factory = FaresViewModel.factory(container))
    val settings by viewModel.settings.collectAsState()
    val snapshot by viewModel.snapshot.collectAsState()

    FaresScreen(title = strings.videoTitle, subtitle = strings.videoSubtitle) {
        FaresCard(glow = settings.videoProtectionEnabled) {
            ToggleRow(
                title = strings.videoEnable,
                checked = settings.videoProtectionEnabled,
                onCheckedChange = { enabled -> viewModel.update { it.copy(videoProtectionEnabled = enabled) } },
            )
            Spacer(Modifier.height(8.dp))
            SliderRow(
                title = blurLabel(strings),
                value = settings.blurIntensity.toFloat(),
                valueLabel = settings.blurIntensity.toString(),
                valueRange = 0f..100f,
                onValueChange = { viewModel.setBlurIntensity(it.toInt()) },
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${strings.videoSampling}: ${snapshot.stats.samplingIntervalMs} ms · ${strings.videoHold}: " +
                    "${FrameSamplingPolicy.protectiveHoldMillis(
                        FrameSamplingPolicy.plan(container.deviceProfiler.profile()),
                    )} ms",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
            )
        }
        Spacer(Modifier.height(14.dp))
        InfoBanner(strings.videoSamplingHint, PillTone.NEUTRAL)
        Spacer(Modifier.height(14.dp))
        SectionHeader(strings.settingsDeviceProfile)
        FaresCard {
            val profile = container.deviceProfiler.profile()
            Text(
                text = "cores=${profile.cpuCores} · lowRam=${profile.isLowRamDevice} · battery=${profile.batteryPercent}% · charging=${profile.charging} · thermal=${profile.thermalStatus}",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = container.visionAi.deviceProfile(),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
            )
        }
    }
}

@Composable
fun SearchProtectionScreen(container: AppContainer, strings: FaresStrings) {
    val palette = faresPalette
    val viewModel: FaresViewModel = viewModel(factory = FaresViewModel.factory(container))
    val settings by viewModel.settings.collectAsState()
    var query by remember { mutableStateOf("") }
    var assessment by remember { mutableStateOf<ExplicitTextClassifier.Assessment?>(null) }
    val classifier = remember { ExplicitTextClassifier() }

    FaresScreen(title = strings.searchTitle, subtitle = strings.searchSubtitle) {
        FaresCard(glow = settings.searchProtectionEnabled) {
            ToggleRow(
                title = strings.searchEnable,
                checked = settings.searchProtectionEnabled,
                onCheckedChange = { enabled ->
                    viewModel.update { it.copy(searchProtectionEnabled = enabled, textProtectionEnabled = enabled) }
                },
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(strings.searchPlaceholder, color = palette.textSecondary) },
                shape = RoundedCornerShape(14.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = palette.backgroundElevated,
                    unfocusedContainerColor = palette.backgroundElevated,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    cursorColor = palette.accentSecondary,
                    focusedIndicatorColor = palette.accent,
                    unfocusedIndicatorColor = palette.border,
                ),
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { assessment = classifier.assess(query) },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
            ) { Text(strings.searchTest, color = Color.White, style = MaterialTheme.typography.labelLarge) }

            assessment?.let { result ->
                Spacer(Modifier.height(12.dp))
                val label = when {
                    result.isExplicit -> strings.searchResultExplicit
                    result.isSuggestive -> strings.searchResultSuggestive
                    else -> strings.searchResultSafe
                }
                val tone = when {
                    result.isExplicit -> PillTone.DANGER
                    result.isSuggestive -> PillTone.WARNING
                    else -> PillTone.ACTIVE
                }
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    StatusPill(label, tone)
                    Text(
                        text = String.format(Locale.US, "score %.2f · matches %d", result.score, result.matchedTokens),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                    )
                }
                if (result.safetyContextDetected) {
                    Spacer(Modifier.height(8.dp))
                    InfoBanner("safety context detected → score dampened", PillTone.NEUTRAL)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        InfoBanner(strings.searchNote, PillTone.NEUTRAL)
        Spacer(Modifier.height(14.dp))
        SectionHeader(strings.aiTitle)
        FaresCard {
            Text(
                text = "${strings.healthEngine}: ${if (settings.textProtectionEnabled) strings.commonEnabled else strings.commonDisabled}",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
            Text(
                text = strings.historyPrivacy,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
            )
        }
    }
}

@Composable
private fun MetricRow(label: String, value: String, tone: PillTone) {
    val palette = faresPalette
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
        StatusPill(value, tone)
    }
}

private fun blurLabel(strings: FaresStrings): String = strings.aiBlurIntensity

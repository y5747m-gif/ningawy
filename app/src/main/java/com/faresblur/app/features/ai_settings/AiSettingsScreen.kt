package com.faresblur.app.features.ai_settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faresblur.app.AppContainer
import com.faresblur.app.settings.Sensitivity
import com.faresblur.app.settings.UncertainBehavior
import com.faresblur.app.ui.FaresViewModel
import com.faresblur.app.ui.components.FaresCard
import com.faresblur.app.ui.components.FaresScreen
import com.faresblur.app.ui.components.InfoBanner
import com.faresblur.app.ui.components.PillTone
import com.faresblur.app.ui.components.SectionHeader
import com.faresblur.app.ui.components.SegmentRow
import com.faresblur.app.ui.components.SliderRow
import com.faresblur.app.ui.components.StatusPill
import com.faresblur.app.ui.i18n.FaresStrings
import com.faresblur.app.ui.theme.faresPalette
import java.util.Locale

@Composable
fun AiSettingsScreen(container: AppContainer, strings: FaresStrings) {
    val palette = faresPalette
    val viewModel: FaresViewModel = viewModel(factory = FaresViewModel.factory(container))
    val settings by viewModel.settings.collectAsState()
    val engine by viewModel.engineStatus.collectAsState()

    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let(viewModel::importModel)
    }
    val sidecarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let(viewModel::importSidecar)
    }

    FaresScreen(title = strings.aiTitle, subtitle = strings.aiSubtitle) {
        FaresCard(glow = engine.modelLoaded) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = strings.aiEngineTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                )
                StatusPill(
                    text = if (engine.modelLoaded) strings.aiEngineModel else strings.aiEngineHeuristic,
                    tone = if (engine.modelLoaded) PillTone.ACTIVE else PillTone.WARNING,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = buildString {
                    append(engine.modelName ?: strings.aiModelNone)
                    append(" · ")
                    append(engine.inputWidth).append("×").append(engine.inputHeight)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
            engine.degradedReason?.let { reason ->
                Spacer(Modifier.height(8.dp))
                InfoBanner(reason, PillTone.WARNING)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = strings.aiInferences + ": " + container.visionAi.totalInferences +
                    " · " + String.format(Locale.US, strings.dashLatency, container.visionAi.averageLatencyMillis.toInt()),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { modelPicker.launch("*/*") },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                ) { Text(strings.aiModelImport, color = Color.White, style = MaterialTheme.typography.labelLarge) }
                OutlinedButton(
                    onClick = { sidecarPicker.launch("*/*") },
                    shape = RoundedCornerShape(12.dp),
                ) { Text("labels .json", color = palette.accentSecondary, style = MaterialTheme.typography.labelLarge) }
                if (engine.modelLoaded) {
                    OutlinedButton(
                        onClick = { viewModel.clearModel() },
                        shape = RoundedCornerShape(12.dp),
                    ) { Text(strings.aiModelClear, color = palette.danger, style = MaterialTheme.typography.labelLarge) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(strings.aiModelHint, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
        }

        Spacer(Modifier.height(18.dp))
        SectionHeader(strings.aiSensitivity)
        FaresCard {
            val options = listOf(strings.sensLow, strings.sensBalanced, strings.sensHigh, strings.sensCustom)
            val selected = when (settings.sensitivity) {
                Sensitivity.LOW -> 0
                Sensitivity.BALANCED -> 1
                Sensitivity.HIGH -> 2
                Sensitivity.CUSTOM -> 3
            }
            SegmentRow(
                options = options,
                selectedIndex = selected,
                onSelect = { index ->
                    when (index) {
                        0 -> viewModel.setSensitivity(Sensitivity.LOW)
                        1 -> viewModel.setSensitivity(Sensitivity.BALANCED)
                        2 -> viewModel.setSensitivity(Sensitivity.HIGH)
                        else -> viewModel.setThresholds(settings.customExplicitThreshold, settings.customSuggestiveThreshold)
                    }
                },
            )
            Spacer(Modifier.height(12.dp))
            SliderRow(
                title = strings.aiExplicitThreshold,
                value = settings.explicitThreshold,
                valueLabel = String.format(Locale.US, "%.2f", settings.explicitThreshold),
                valueRange = 0.2f..0.95f,
                onValueChange = { value ->
                    viewModel.setThresholds(value.coerceAtLeast(settings.suggestiveThreshold + 0.02f), settings.suggestiveThreshold)
                },
            )
            SliderRow(
                title = strings.aiSuggestiveThreshold,
                value = settings.suggestiveThreshold,
                valueLabel = String.format(Locale.US, "%.2f", settings.suggestiveThreshold),
                valueRange = 0.1f..0.9f,
                onValueChange = { value ->
                    viewModel.setThresholds(settings.explicitThreshold, value.coerceAtMost(settings.explicitThreshold - 0.02f))
                },
            )
        }

        Spacer(Modifier.height(18.dp))
        SectionHeader(strings.aiBlurIntensity)
        FaresCard {
            SliderRow(
                title = strings.aiBlurIntensity,
                value = settings.blurIntensity.toFloat(),
                valueLabel = settings.blurIntensity.toString(),
                valueRange = 0f..100f,
                onValueChange = { viewModel.setBlurIntensity(it.toInt()) },
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = strings.overlayBodyExplicit,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
            )
        }

        Spacer(Modifier.height(18.dp))
        SectionHeader(strings.aiUncertainBehavior)
        FaresCard {
            val options = listOf(strings.uncertainBlur, strings.uncertainAllow, strings.uncertainBlock)
            val selected = when (settings.uncertainBehavior) {
                UncertainBehavior.CAUTIOUS_BLUR -> 0
                UncertainBehavior.ALLOW -> 1
                UncertainBehavior.BLOCK -> 2
            }
            SegmentRow(
                options = options,
                selectedIndex = selected,
                onSelect = { index ->
                    viewModel.setUncertainBehavior(
                        when (index) {
                            0 -> UncertainBehavior.CAUTIOUS_BLUR
                            1 -> UncertainBehavior.ALLOW
                            else -> UncertainBehavior.BLOCK
                        },
                    )
                },
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = strings.overlayBodyUncertain,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
            )
        }
    }
}

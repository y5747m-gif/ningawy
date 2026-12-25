package com.faresblur.app.features.privacy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.faresblur.app.permissions.CapabilityKind
import com.faresblur.app.ui.FaresViewModel
import com.faresblur.app.ui.components.FaresCard
import com.faresblur.app.ui.components.FaresScreen
import com.faresblur.app.ui.components.InfoBanner
import com.faresblur.app.ui.components.PillTone
import com.faresblur.app.ui.components.SectionHeader
import com.faresblur.app.ui.components.StatusPill
import com.faresblur.app.ui.components.ToggleRow
import com.faresblur.app.ui.i18n.FaresStrings
import com.faresblur.app.ui.theme.faresPalette

@Composable
fun PrivacyCenterScreen(container: AppContainer, strings: FaresStrings) {
    val palette = faresPalette
    val viewModel: FaresViewModel = viewModel(factory = FaresViewModel.factory(container))
    val capabilities by viewModel.capabilities.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val history by viewModel.history.collectAsState()
    var erased by remember { mutableStateOf(false) }

    FaresScreen(title = strings.privacyTitle, subtitle = strings.privacySubtitle) {
        SectionHeader(strings.privacyDataTitle)
        FaresCard { Text(strings.privacyDataBody, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary) }

        Spacer(Modifier.height(14.dp))
        SectionHeader(strings.privacyNetworkTitle)
        FaresCard { Text(strings.privacyNetworkBody, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary) }

        Spacer(Modifier.height(14.dp))
        SectionHeader(strings.privacyStoreTitle)
        FaresCard {
            Text(strings.privacyStoreBody, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            Spacer(Modifier.height(8.dp))
            InfoBanner(strings.privacyNoImages, PillTone.ACTIVE)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "${strings.historyTotal}: ${history.totalEvents} · ${strings.webRules.replace("%1\$d", "").trim()}: ${history.domainRules}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
            )
        }

        Spacer(Modifier.height(14.dp))
        SectionHeader(strings.privacyPermsTitle)
        FaresCard {
            CapabilityKind.entries.forEach { kind ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = strings.capabilityTitle(kind),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary,
                    )
                    StatusPill(
                        text = if (capabilities.granted(kind)) strings.permGranted else strings.permDenied,
                        tone = if (capabilities.granted(kind)) PillTone.ACTIVE else PillTone.DANGER,
                    )
                }
                Spacer(Modifier.height(6.dp))
            }
            Spacer(Modifier.height(4.dp))
            ToggleRow(
                title = strings.settingsDiagnostics,
                description = "verbose engine log",
                checked = settings.verboseDiagnostics,
                onCheckedChange = { enabled -> viewModel.update { it.copy(verboseDiagnostics = enabled) } },
            )
        }

        Spacer(Modifier.height(18.dp))
        Button(
            onClick = {
                viewModel.clearHistory()
                viewModel.clearModel()
                erased = true
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = palette.danger.copy(alpha = 0.85f)),
        ) {
            Text(strings.privacyDeleteAll, color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
        if (erased) {
            Spacer(Modifier.height(10.dp))
            InfoBanner("Local history, imported model and exported data were erased.", PillTone.ACTIVE)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = strings.permRevokeNote,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
        )
    }
}

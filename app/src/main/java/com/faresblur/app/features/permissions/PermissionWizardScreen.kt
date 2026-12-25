package com.faresblur.app.features.permissions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faresblur.app.AppContainer
import com.faresblur.app.permissions.CapabilityKind
import com.faresblur.app.ui.FaresActions
import com.faresblur.app.ui.FaresViewModel
import com.faresblur.app.ui.components.FaresCard
import com.faresblur.app.ui.components.FaresScreen
import com.faresblur.app.ui.components.InfoBanner
import com.faresblur.app.ui.components.PillTone
import com.faresblur.app.ui.components.StatusPill
import com.faresblur.app.ui.i18n.FaresStrings
import com.faresblur.app.ui.theme.faresPalette
import kotlinx.coroutines.delay

/**
 * Permission Setup Wizard.
 *
 * Live states (polled every 1.5 s while this screen is open) so the user sees the
 * real OS state after returning from a system dialog — no "we assume you granted
 * it" placeholders.
 */
@Composable
fun PermissionWizardScreen(
    container: AppContainer,
    strings: FaresStrings,
    actions: FaresActions,
    onFinished: () -> Unit,
) {
    val palette = faresPalette
    val viewModel: FaresViewModel = viewModel(factory = FaresViewModel.factory(container))
    val capabilities by viewModel.capabilities.collectAsState()

    LaunchedEffect(Unit) {
        while (true) {
            viewModel.refreshExternalState()
            delay(1_500L)
        }
    }

    FaresScreen(title = strings.permTitle, subtitle = strings.permSubtitle) {
        CapabilityKind.entries.forEach { kind ->
            val status = capabilities.status(kind)
            FaresCard(modifier = Modifier.padding(bottom = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = strings.capabilityTitle(kind),
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                            )
                            Spacer(Modifier.width(8.dp))
                            if (kind.isCore) {
                                StatusPill("core", PillTone.WARNING)
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = strings.capabilityWhy(kind),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    if (status.granted) {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = strings.permGranted,
                            tint = palette.success,
                            modifier = Modifier.size(22.dp),
                        )
                    } else {
                        Icon(
                            Icons.Outlined.ErrorOutline,
                            contentDescription = strings.permDenied,
                            tint = palette.danger,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (status.granted) {
                        StatusPill(strings.permGranted, PillTone.ACTIVE)
                    } else {
                        StatusPill(strings.permDenied, PillTone.DANGER)
                        Button(
                            onClick = {
                                when (kind) {
                                    CapabilityKind.NOTIFICATIONS -> actions.requestNotifications()
                                    CapabilityKind.VPN_CONSENT -> actions.requestVpn()
                                    CapabilityKind.SCREEN_CAPTURE -> actions.requestCapture()
                                    else -> container.permissionInspector.settingsIntent(kind)?.let(actions.openSystemScreen)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                        ) {
                            Text(strings.permGrant, color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                if (status.detail != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(status.detail, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                }
            }
        }

        if (capabilities.missingCore.isNotEmpty()) {
            InfoBanner(strings.permCoreWarning, PillTone.WARNING)
            Spacer(Modifier.height(10.dp))
        }
        InfoBanner(strings.permRevokeNote)

        Spacer(Modifier.height(18.dp))
        Button(
            onClick = onFinished,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (capabilities.missingCore.isEmpty()) palette.accent else palette.surfaceHigh,
            ),
        ) {
            Text(
                text = strings.permContinue,
                color = if (capabilities.missingCore.isEmpty()) Color.White else palette.textPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.backgroundElevated)
                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                .padding(12.dp),
        ) {
            Text(
                text = strings.dashPermissionWarning,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
            )
        }
    }
}

package com.faresblur.app.features.website_protection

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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faresblur.app.AppContainer
import com.faresblur.app.permissions.CapabilityKind
import com.faresblur.app.ui.FaresActions
import com.faresblur.app.ui.FaresViewModel
import com.faresblur.app.ui.components.EmptyState
import com.faresblur.app.ui.components.FaresCard
import com.faresblur.app.ui.components.FaresScreen
import com.faresblur.app.ui.components.InfoBanner
import com.faresblur.app.ui.components.PillTone
import com.faresblur.app.ui.components.SectionHeader
import com.faresblur.app.ui.components.StatusPill
import com.faresblur.app.ui.components.ToggleRow
import com.faresblur.app.ui.i18n.FaresStrings
import com.faresblur.app.ui.theme.faresPalette
import java.util.Locale

@Composable
fun WebsiteProtectionScreen(container: AppContainer, strings: FaresStrings, actions: FaresActions) {
    val palette = faresPalette
    val viewModel: FaresViewModel = viewModel(factory = FaresViewModel.factory(container))
    val settings by viewModel.settings.collectAsState()
    val snapshot by viewModel.snapshot.collectAsState()
    val rules by viewModel.domainRules.collectAsState()
    val custom by viewModel.customDomains.collectAsState()
    val message by viewModel.message.collectAsState()

    var domainInput by remember { mutableStateOf("") }
    var remoteInput by remember { mutableStateOf(viewModel.currentRemoteUrl().orEmpty()) }

    FaresScreen(title = strings.webTitle, subtitle = strings.webSubtitle) {
        if (message != null) {
            InfoBanner(message!!, PillTone.WARNING)
            Spacer(Modifier.height(10.dp))
        }

        FaresCard(glow = snapshot.vpnRunning) {
            ToggleRow(
                title = strings.webToggle,
                description = if (snapshot.vpnRunning) strings.dashHealthy else strings.dashDegraded,
                checked = settings.websiteFilterEnabled,
                onCheckedChange = { enabled ->
                    viewModel.update { it.copy(websiteFilterEnabled = enabled) }
                    if (enabled) actions.requestVpn() else viewModel.stopVpnTunnel()
                },
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(
                    text = String.format(Locale.US, strings.webRules, rules.toInt()),
                    tone = if (rules > 0) PillTone.ACTIVE else PillTone.WARNING,
                )
                StatusPill(
                    text = strings.webBlockedTotal + ": " + snapshot.blockedDomains,
                    tone = PillTone.NEUTRAL,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (snapshot.vpnRunning) {
                    OutlinedButton(onClick = { viewModel.stopVpnTunnel() }, shape = RoundedCornerShape(12.dp)) {
                        Text(strings.commonOff, color = palette.danger, style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Button(
                        onClick = { actions.requestVpn() },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                    ) { Text(strings.commonOn, color = Color.White, style = MaterialTheme.typography.labelLarge) }
                }
                if (!snapshot.capabilities.granted(CapabilityKind.VPN_CONSENT)) {
                    StatusPill(strings.permDenied, PillTone.DANGER)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        SectionHeader(strings.webSafeSearch)
        FaresCard {
            ToggleRow(
                title = strings.webSafeSearch,
                checked = settings.safeSearchEnabled,
                onCheckedChange = { enabled -> viewModel.update { it.copy(safeSearchEnabled = enabled) } },
            )
            Spacer(Modifier.height(6.dp))
            Text(strings.webSafeSearchNote, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
            Spacer(Modifier.height(8.dp))
            ToggleRow(
                title = strings.overlayTitleSite,
                description = strings.overlayBodySite,
                checked = settings.showBlockPage,
                onCheckedChange = { enabled -> viewModel.update { it.copy(showBlockPage = enabled) } },
            )
        }

        Spacer(Modifier.height(16.dp))
        SectionHeader(strings.webAddDomain)
        FaresCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = domainInput,
                    onValueChange = { domainInput = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(strings.webDomainHint, color = palette.textSecondary) },
                    singleLine = true,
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
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (domainInput.isNotBlank()) {
                            viewModel.addDomain(domainInput)
                            domainInput = ""
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.accent),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = strings.commonAdd, tint = Color.White)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(strings.webCustomTitle, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            if (custom.isEmpty()) {
                EmptyState(strings.historyEmpty, Icons.Outlined.Language)
            } else {
                custom.forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = entry,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { viewModel.removeDomain(entry) }) {
                            Icon(Icons.Outlined.Close, contentDescription = strings.commonRemove, tint = palette.danger)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        SectionHeader(strings.webRemoteUrl)
        FaresCard {
            OutlinedTextField(
                value = remoteInput,
                onValueChange = { remoteInput = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("https://example.com/list.txt", color = palette.textSecondary) },
                singleLine = true,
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { viewModel.saveRemoteListUrl(remoteInput) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                ) { Text(strings.commonSave, color = Color.White, style = MaterialTheme.typography.labelLarge) }
                OutlinedButton(onClick = { viewModel.importRemoteList() }, shape = RoundedCornerShape(12.dp)) {
                    Text(strings.webUpdateNow, color = palette.accentSecondary, style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(onClick = { viewModel.clearRemoteList() }, shape = RoundedCornerShape(12.dp)) {
                    Text(strings.webClearRemote, color = palette.danger, style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(8.dp))
            ToggleRow(
                title = strings.webUpdateNow,
                description = "Daily, Wi-Fi only, battery not low",
                checked = settings.autoUpdateBlocklists,
                onCheckedChange = { enabled -> viewModel.update { it.copy(autoUpdateBlocklists = enabled) } },
            )
        }

        Spacer(Modifier.height(16.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.surface)
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                .padding(14.dp),
        ) {
            Text(strings.webLimitations, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            Spacer(Modifier.height(6.dp))
            Text(strings.settingsVpnNote, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
        }
    }
}

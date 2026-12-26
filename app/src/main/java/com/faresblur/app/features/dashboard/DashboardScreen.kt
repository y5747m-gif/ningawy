package com.faresblur.app.features.dashboard

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faresblur.app.AppContainer
import com.faresblur.app.database.EventKind
import com.faresblur.app.services.protection_manager.ProtectionManager
import com.faresblur.app.ui.FaresActions
import com.faresblur.app.ui.FaresViewModel
import com.faresblur.app.ui.Routes
import com.faresblur.app.ui.components.EmptyState
import com.faresblur.app.ui.components.FaresCard
import com.faresblur.app.ui.components.FaresScreen
import com.faresblur.app.ui.components.InfoBanner
import com.faresblur.app.ui.components.LayerRow
import com.faresblur.app.ui.components.MetricTile
import com.faresblur.app.ui.components.PillTone
import com.faresblur.app.ui.components.SectionHeader
import com.faresblur.app.ui.components.StatusPill
import com.faresblur.app.ui.i18n.FaresStrings
import com.faresblur.app.ui.theme.faresPalette
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun DashboardScreen(
    container: AppContainer,
    strings: FaresStrings,
    actions: FaresActions,
    onNavigate: (String) -> Unit,
    onOpenPermissions: () -> Unit,
) {
    val palette = faresPalette
    val viewModel: FaresViewModel = viewModel(factory = FaresViewModel.factory(container))
    val snapshot by viewModel.snapshot.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val history by viewModel.history.collectAsState()
    val engine by viewModel.engineStatus.collectAsState()

    LaunchedEffect(Unit) {
        while (true) {
            viewModel.refreshExternalState()
            delay(4_000L)
        }
    }

    FaresScreen(title = strings.dashTitle, subtitle = strings.tagline) {
        ProtectionHero(
            enabled = snapshot.enabled,
            healthyLayers = snapshot.healthyLayers,
            totalLayers = snapshot.layers.size,
            captureRunning = snapshot.captureRunning,
            strings = strings,
            onToggle = { enabled ->
                viewModel.setProtectionEnabled(enabled)
                if (enabled) {
                    if (!container.overlayManager.canDrawOverlays()) {
                        container.permissionInspector.settingsIntent(com.faresblur.app.permissions.CapabilityKind.OVERLAY)
                            ?.let(actions.openSystemScreen)
                    }
                    if (snapshot.needsVpnConsent) actions.requestVpn()
                    if (snapshot.needsCaptureConsent) actions.requestCapture()
                    if (!snapshot.capabilities.granted(com.faresblur.app.permissions.CapabilityKind.NOTIFICATIONS)) {
                        actions.requestNotifications()
                    }
                }
            },
        )

        Spacer(Modifier.height(12.dp))
        if (snapshot.needsCaptureConsent || snapshot.needsVpnConsent) {
            InfoBanner(
                text = strings.dashPermissionWarning,
                tone = PillTone.WARNING,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (snapshot.needsCaptureConsent) {
                    OutlinedButton(
                        onClick = { actions.requestCapture() },
                        shape = RoundedCornerShape(12.dp),
                    ) { Text(strings.permGrant, color = palette.accentSecondary) }
                }
                if (snapshot.needsVpnConsent) {
                    OutlinedButton(
                        onClick = { actions.requestVpn() },
                        shape = RoundedCornerShape(12.dp),
                    ) { Text(strings.webToggle, color = palette.accentSecondary) }
                }
                OutlinedButton(onClick = onOpenPermissions, shape = RoundedCornerShape(12.dp)) {
                    Text(strings.dashOpenSettings, color = palette.accentSecondary)
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        FaresCard(glow = snapshot.enabled) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    value = history.totalEvents.toString(),
                    label = strings.historyTotal,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    value = snapshot.blockedDomains.toString(),
                    label = strings.webBlockedTotal,
                    modifier = Modifier.weight(1f),
                    accent = palette.warning,
                )
                MetricTile(
                    value = snapshot.domainRules.toString(),
                    label = strings.webRules.replace("%1\$d", "").trim(),
                    modifier = Modifier.weight(1f),
                    accent = palette.success,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = String.format(Locale.US, strings.dashSamples, snapshot.stats.framesSeen.toInt()),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
            )
            Text(
                text = String.format(Locale.US, strings.dashLatency, engine.inputWidth.let { container.visionAi.averageLatencyMillis.toInt() }),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
            )
        }

        Spacer(Modifier.height(18.dp))
        SectionHeader(strings.dashLayersTitle)
        FaresCard {
            LayerRow(
                icon = Icons.Outlined.Visibility,
                title = strings.dashImage,
                status = toggleLabel(settings.imageProtectionEnabled, strings),
                tone = if (settings.imageProtectionEnabled) PillTone.ACTIVE else PillTone.NEUTRAL,
                detail = strings.imageSubtitle,
                onClick = { onNavigate(Routes.IMAGE) },
            )
            LayerRow(
                icon = Icons.Outlined.PlayCircle,
                title = strings.dashVideo,
                status = toggleLabel(settings.videoProtectionEnabled, strings),
                tone = if (settings.videoProtectionEnabled) PillTone.ACTIVE else PillTone.NEUTRAL,
                detail = strings.videoSubtitle,
                onClick = { onNavigate(Routes.VIDEO) },
            )
            LayerRow(
                icon = Icons.Outlined.BlurOn,
                title = strings.dashSocial,
                status = toggleLabel(settings.socialProtectionEnabled, strings),
                tone = if (settings.socialProtectionEnabled) PillTone.ACTIVE else PillTone.NEUTRAL,
                detail = null,
                onClick = { onNavigate(Routes.SOCIAL) },
            )
            LayerRow(
                icon = Icons.Outlined.Language,
                title = strings.dashWeb,
                status = toggleLabel(settings.websiteFilterEnabled, strings),
                tone = if (settings.websiteFilterEnabled) PillTone.ACTIVE else PillTone.NEUTRAL,
                detail = null,
                onClick = { onNavigate(Routes.WEB) },
            )
            LayerRow(
                icon = Icons.Outlined.Search,
                title = strings.dashSearch,
                status = toggleLabel(settings.searchProtectionEnabled, strings),
                tone = if (settings.searchProtectionEnabled) PillTone.ACTIVE else PillTone.NEUTRAL,
                detail = null,
                onClick = { onNavigate(Routes.SEARCH) },
            )
            LayerRow(
                icon = Icons.Outlined.Tune,
                title = strings.dashEngine,
                status = if (engine.modelLoaded) strings.aiEngineModel else strings.aiEngineHeuristic,
                tone = if (engine.modelLoaded) PillTone.ACTIVE else PillTone.WARNING,
                detail = engine.degradedReason,
                onClick = { onNavigate(Routes.AI) },
            )
        }

        Spacer(Modifier.height(18.dp))
        SectionHeader(strings.dashHealthTitle)
        FaresCard {
            snapshot.layers.forEach { layer ->
                LayerRow(
                    icon = when (layer.layer) {
                        ProtectionManager.Layer.OVERLAY -> Icons.Outlined.BlurOn
                        ProtectionManager.Layer.ACCESSIBILITY -> Icons.Outlined.Visibility
                        ProtectionManager.Layer.VPN -> Icons.Outlined.Language
                        ProtectionManager.Layer.CAPTURE -> Icons.Outlined.PlayCircle
                        ProtectionManager.Layer.ENGINE -> Icons.Outlined.Tune
                        ProtectionManager.Layer.DATABASE -> Icons.Outlined.Lock
                    },
                    title = when (layer.layer) {
                        ProtectionManager.Layer.OVERLAY -> strings.healthOverlay
                        ProtectionManager.Layer.ACCESSIBILITY -> strings.healthAccessibility
                        ProtectionManager.Layer.VPN -> strings.healthVpn
                        ProtectionManager.Layer.CAPTURE -> strings.healthCapture
                        ProtectionManager.Layer.ENGINE -> strings.healthEngine
                        ProtectionManager.Layer.DATABASE -> strings.healthDatabase
                    },
                    status = when (layer.status) {
                        ProtectionManager.LayerStatus.HEALTHY -> strings.dashHealthy
                        ProtectionManager.LayerStatus.DEGRADED -> strings.dashDegraded
                        ProtectionManager.LayerStatus.STOPPED -> strings.dashFailed
                    },
                    tone = when (layer.status) {
                        ProtectionManager.LayerStatus.HEALTHY -> PillTone.ACTIVE
                        ProtectionManager.LayerStatus.DEGRADED -> PillTone.WARNING
                        ProtectionManager.LayerStatus.STOPPED -> PillTone.DANGER
                    },
                    detail = layer.detail,
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickTile(
                icon = Icons.Outlined.Tune,
                label = strings.aiTitle,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(Routes.AI) },
            )
            QuickTile(
                icon = Icons.Outlined.History,
                label = strings.historyTitle,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(Routes.HISTORY) },
            )
            QuickTile(
                icon = Icons.Outlined.Security,
                label = strings.privacyTitle,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(Routes.PRIVACY) },
            )
        }

        Spacer(Modifier.height(18.dp))
        SectionHeader(strings.dashRecentTitle)
        FaresCard {
            if (history.recent.isEmpty()) {
                EmptyState(strings.dashNoRecent, Icons.Outlined.Shield)
            } else {
                history.recent.take(6).forEach { event ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    when (event.kind) {
                                        EventKind.WEBSITE -> palette.warning
                                        EventKind.IMAGE, EventKind.VIDEO -> palette.accentSecondary
                                        else -> palette.textSecondary
                                    },
                                ),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = eventLabel(event.kind, strings),
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                            )
                            Text(
                                text = listOfNotNull(event.category, event.appPackage, event.detail)
                                    .joinToString(" · ")
                                    .take(90),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                            )
                        }
                        Text(
                            text = shortTime(event.timestamp),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = strings.historyPrivacy,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
        )
    }
}

@Composable
private fun ProtectionHero(
    enabled: Boolean,
    healthyLayers: Int,
    totalLayers: Int,
    captureRunning: Boolean,
    strings: FaresStrings,
    onToggle: (Boolean) -> Unit,
) {
    val palette = faresPalette
    val transition = rememberInfiniteTransition(label = "hero")
    val glow by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
        label = "glow",
    )
    val progress by animateFloatAsState(
        targetValue = if (totalLayers <= 0) 0f else healthyLayers.toFloat() / totalLayers.toFloat(),
        animationSpec = tween(900),
        label = "layerProgress",
    )
    val shape = MaterialTheme.shapes.large
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        palette.surfaceHigh.copy(alpha = 0.85f),
                        palette.accent.copy(alpha = if (enabled) 0.20f * glow else 0.06f),
                    ),
                ),
            )
            .border(
                1.dp,
                if (enabled) {
                    Brush.linearGradient(listOf(palette.accent.copy(alpha = 0.55f), palette.border))
                } else {
                    Brush.linearGradient(listOf(palette.border, palette.border))
                },
                shape,
            )
            .padding(20.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Animated health ring wrapped around the shield emblem.
                Box(modifier = Modifier.size(86.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val strokeWidth = 5.dp.toPx()
                        val inset = strokeWidth / 2f + 1.dp.toPx()
                        val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                        drawArc(
                            color = palette.border,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                        )
                        if (progress > 0f) {
                            drawArc(
                                brush = Brush.sweepGradient(
                                    listOf(palette.accentSecondary, palette.accent),
                                ),
                                startAngle = -90f,
                                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                            )
                        }
                    }
                    Box(
                        Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(19.dp))
                            .background(palette.accent.copy(alpha = if (enabled) 0.20f else 0.08f))
                            .border(
                                1.dp,
                                palette.accent.copy(alpha = if (enabled) 0.35f else 0.15f),
                                RoundedCornerShape(19.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = if (enabled) palette.accentSoft else palette.textSecondary,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (enabled) strings.dashProtectionOn else strings.dashProtectionOff,
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(7.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(
                            text = if (enabled) strings.commonOn else strings.commonOff,
                            tone = if (enabled) PillTone.ACTIVE else PillTone.WARNING,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "$healthyLayers/$totalLayers " +
                                if (captureRunning) strings.dashHealthy else strings.dashDegraded,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = strings.dashHeroHint,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
            Spacer(Modifier.height(18.dp))
            val buttonShape = RoundedCornerShape(16.dp)
            if (enabled) {
                Button(
                    onClick = { onToggle(false) },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = buttonShape,
                    border = BorderStroke(1.dp, palette.border),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.surfaceHigh,
                        contentColor = palette.textPrimary,
                    ),
                ) {
                    Icon(
                        Icons.Outlined.PowerSettingsNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = strings.dashDisable,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            } else {
                Button(
                    onClick = { onToggle(true) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(palette.accentDeep, palette.accent, palette.accentSecondary),
                            ),
                            buttonShape,
                        ),
                    shape = buttonShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(
                        Icons.Outlined.PowerSettingsNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = strings.dashEnable,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickTile(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val palette = faresPalette
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(listOf(palette.surface, palette.backgroundElevated)),
            )
            .border(1.dp, palette.border, shape)
            .clickable { onClick() }
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(palette.accent.copy(alpha = 0.13f))
                .border(1.dp, palette.accent.copy(alpha = 0.28f), RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = palette.accentSoft, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.height(9.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary,
            fontWeight = FontWeight.Medium,
        )
    }
}

private fun toggleLabel(enabled: Boolean, strings: FaresStrings) =
    if (enabled) strings.commonOn else strings.commonOff

private fun eventLabel(kind: EventKind, strings: FaresStrings): String = when (kind) {
    EventKind.IMAGE -> strings.historyImages
    EventKind.VIDEO -> strings.historyVideos
    EventKind.WEBSITE -> strings.historyWebsites
    EventKind.SEARCH -> strings.historySearches
    EventKind.TEXT -> strings.historyText
    EventKind.SYSTEM -> strings.historySystem
}

private fun shortTime(timestamp: Long): String {
    val minutes = ((System.currentTimeMillis() - timestamp) / 60_000L).coerceAtLeast(0)
    return when {
        minutes < 1 -> "now"
        minutes < 60 -> "${minutes}m"
        minutes < 1440 -> "${minutes / 60}h"
        else -> "${minutes / 1440}d"
    }
}

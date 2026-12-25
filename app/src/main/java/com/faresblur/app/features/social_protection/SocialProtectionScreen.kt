package com.faresblur.app.features.social_protection

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faresblur.app.AppContainer
import com.faresblur.app.ui.FaresViewModel
import com.faresblur.app.ui.components.AppIcon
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

/**
 * CROSS-APP SOCIAL MEDIA PROTECTION ENGINE — the app grid.
 *
 * Each card states the *measured* compatibility level, the layers actually
 * active, and the limitation in plain words.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SocialProtectionScreen(container: AppContainer, strings: FaresStrings) {
    val palette = faresPalette
    val viewModel: FaresViewModel = viewModel(factory = FaresViewModel.factory(container))
    val apps by viewModel.installedApps.collectAsState()

    FaresScreen(title = strings.socialTitle, subtitle = strings.socialSubtitle) {
        InfoBanner(strings.socialSubtitle, PillTone.NEUTRAL)
        Spacer(Modifier.height(14.dp))

        val categories = listOf(
            AppCategory.SOCIAL to strings.socialCatSocial,
            AppCategory.MESSAGING to strings.socialCatMessaging,
            AppCategory.VIDEO to strings.socialCatVideo,
            AppCategory.BROWSER to strings.socialCatBrowser,
        )

        categories.forEach { (category, label) ->
            val categoryApps = apps.filter { it.supported.category == category }
            if (categoryApps.isEmpty()) return@forEach
            SectionHeader(label)
            categoryApps.forEach { entry ->
                FaresCard(modifier = Modifier.padding(bottom = 10.dp), glow = entry.installed && entry.enabledByUser) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(drawable = entry.icon, fallback = entry.label)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = entry.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                            )
                            Text(
                                text = buildString {
                                    append(if (entry.installed) strings.socialInstalled else strings.socialNotInstalled)
                                    entry.versionName?.let { append(" · v").append(it) }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                            )
                        }
                        StatusPill(
                            text = strings.compatibilityLabel(entry.supported.compatibility),
                            tone = when (entry.supported.compatibility) {
                                Compatibility.CAPTURE_SUPPORTED -> PillTone.ACTIVE
                                Compatibility.PARTIAL -> PillTone.WARNING
                                Compatibility.DNS_PRIMARY -> PillTone.WARNING
                                Compatibility.CAPTURE_BLOCKED -> PillTone.DANGER
                            },
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = strings.socialFeatures,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        entry.supported.features.forEach { feature ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(palette.backgroundElevated)
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = strings.featureLabel(feature),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accentSecondary,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = strings.socialLimits,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                    )
                    Text(
                        text = entry.supported.limitationNote,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                    if (entry.installed) {
                        Spacer(Modifier.height(6.dp))
                        ToggleRow(
                            title = strings.socialProtectToggle,
                            description = if (entry.supported.compatibility == Compatibility.CAPTURE_BLOCKED) {
                                strings.socialDnsOnlyNotice
                            } else {
                                null
                            },
                            checked = entry.enabledByUser,
                            onCheckedChange = { enabled -> viewModel.toggleApp(entry.supported.packageName, enabled) },
                        )
                    }
                }
            }
        }

        if (apps.none { it.installed }) {
            EmptyState(strings.socialNoApps, Icons.Outlined.Apps)
        }
    }
}

// Small local helper so the file does not need the foundation import twice.
@Composable
private fun Box(modifier: Modifier, content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Box(modifier = modifier) { content() }
}

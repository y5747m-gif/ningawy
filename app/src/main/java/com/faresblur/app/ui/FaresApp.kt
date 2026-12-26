package com.faresblur.app.ui

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.faresblur.app.AppContainer
import com.faresblur.app.features.ai_settings.AiSettingsScreen
import com.faresblur.app.features.dashboard.DashboardScreen
import com.faresblur.app.features.history.HistoryScreen
import com.faresblur.app.features.modules.ImageProtectionScreen
import com.faresblur.app.features.modules.SearchProtectionScreen
import com.faresblur.app.features.modules.VideoProtectionScreen
import com.faresblur.app.features.onboarding.OnboardingScreen
import com.faresblur.app.features.permissions.PermissionWizardScreen
import com.faresblur.app.features.privacy.PrivacyCenterScreen
import com.faresblur.app.features.settings.SettingsScreen
import com.faresblur.app.features.social_protection.SocialProtectionScreen
import com.faresblur.app.features.splash.SplashScreen
import com.faresblur.app.features.website_protection.WebsiteProtectionScreen
import com.faresblur.app.settings.AppLanguage
import com.faresblur.app.settings.FaresSettings
import com.faresblur.app.ui.theme.faresPalette
import kotlinx.coroutines.launch

/** OS-level actions the Compose layer cannot perform itself. */
data class FaresActions(
    val requestCapture: () -> Unit,
    val requestVpn: () -> Unit,
    val requestNotifications: () -> Unit,
    val openSystemScreen: (Intent) -> Unit,
)

object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val PERMISSIONS = "permissions"
    const val DASHBOARD = "dashboard"
    const val SOCIAL = "social"
    const val AI = "ai"
    const val IMAGE = "image"
    const val VIDEO = "video"
    const val WEB = "web"
    const val SEARCH = "search"
    const val HISTORY = "history"
    const val PRIVACY = "privacy"
    const val SETTINGS = "settings"
}

private data class BottomDestination(
    val route: String,
    val outlinedIcon: ImageVector,
    val filledIcon: ImageVector,
    val label: (AppLanguage) -> String,
)

@Composable
fun FaresApp(container: AppContainer, actions: FaresActions) {
    val palette = faresPalette
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val language by container.language.collectAsState()
    val strings = com.faresblur.app.ui.i18n.stringsFor(language)
    val scope = rememberCoroutineScope()

    val destinations = listOf(
        BottomDestination(Routes.DASHBOARD, Icons.Outlined.Home, Icons.Filled.Home) {
            if (it == AppLanguage.ARABIC) "الرئيسية" else "Home"
        },
        BottomDestination(Routes.SOCIAL, Icons.Outlined.Apps, Icons.Filled.Apps) {
            if (it == AppLanguage.ARABIC) "التطبيقات" else "Apps"
        },
        BottomDestination(Routes.WEB, Icons.Outlined.Language, Icons.Filled.Language) {
            if (it == AppLanguage.ARABIC) "الويب" else "Web"
        },
        BottomDestination(Routes.HISTORY, Icons.Outlined.History, Icons.Filled.History) {
            if (it == AppLanguage.ARABIC) "السجل" else "History"
        },
        BottomDestination(Routes.SETTINGS, Icons.Outlined.Settings, Icons.Filled.Settings) {
            if (it == AppLanguage.ARABIC) "الإعدادات" else "Settings"
        },
    )

    val showBottomBar = destinations.any { it.route == currentRoute }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = palette.background,
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = expandVertically(animationSpec = tween(260)) + fadeIn(tween(220)),
                exit = shrinkVertically(animationSpec = tween(200)) + fadeOut(tween(160)),
            ) {
                FaresBottomBar(
                    destinations = destinations,
                    currentRoute = currentRoute,
                    language = language,
                    onSelect = { route -> navigateTab(route) },
                )
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(palette.background)
                .statusBarsPadding(),
        ) {
            // The start destination MUST stay constant for the graph's whole
            // lifetime. Deriving it from the asynchronously loaded settings
            // (the previous behaviour) rebuilt the NavHost graph mid-session
            // and reset the back stack whenever DataStore emitted.
            NavHost(
                navController = navController,
                startDestination = Routes.SPLASH,
                enterTransition = { fadeIn(tween(240)) },
                exitTransition = { fadeOut(tween(180)) },
                popEnterTransition = { fadeIn(tween(240)) },
                popExitTransition = { fadeOut(tween(180)) },
            ) {
                composable(Routes.SPLASH) {
                    SplashScreen(
                        strings = strings,
                        onFinished = {
                            scope.launch {
                                val persisted = runCatching {
                                    container.settingsRepository.current()
                                }.getOrDefault(FaresSettings())
                                val target = when {
                                    !persisted.onboardingCompleted -> Routes.ONBOARDING
                                    !persisted.permissionWizardCompleted -> Routes.PERMISSIONS
                                    else -> Routes.DASHBOARD
                                }
                                navController.navigate(target) {
                                    popUpTo(Routes.SPLASH) { inclusive = true }
                                }
                            }
                        },
                    )
                }
                composable(Routes.ONBOARDING) {
                    OnboardingScreen(
                        strings = strings,
                        onFinished = {
                            scope.launch {
                                container.settingsRepository.update { it.copy(onboardingCompleted = true) }
                            }
                            navController.navigate(Routes.PERMISSIONS) {
                                popUpTo(Routes.ONBOARDING) { inclusive = true }
                            }
                        },
                    )
                }
                composable(Routes.PERMISSIONS) {
                    PermissionWizardScreen(
                        container = container,
                        strings = strings,
                        actions = actions,
                        onFinished = {
                            scope.launch {
                                container.settingsRepository.update { it.copy(permissionWizardCompleted = true) }
                            }
                            navController.navigate(Routes.DASHBOARD) {
                                popUpTo(Routes.PERMISSIONS) { inclusive = true }
                            }
                        },
                    )
                }
                composable(Routes.DASHBOARD) {
                    DashboardScreen(
                        container = container,
                        strings = strings,
                        actions = actions,
                        onNavigate = { route -> navController.navigate(route) },
                        onOpenPermissions = { navController.navigate(Routes.PERMISSIONS) },
                    )
                }
                composable(Routes.SOCIAL) {
                    SocialProtectionScreen(container, strings)
                }
                composable(Routes.WEB) {
                    WebsiteProtectionScreen(container, strings, actions)
                }
                composable(Routes.HISTORY) {
                    HistoryScreen(container, strings)
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        container = container,
                        strings = strings,
                        actions = actions,
                        onNavigate = { route -> navController.navigate(route) },
                    )
                }
                composable(Routes.AI) {
                    AiSettingsScreen(container, strings)
                }
                composable(Routes.IMAGE) {
                    ImageProtectionScreen(container, strings)
                }
                composable(Routes.VIDEO) {
                    VideoProtectionScreen(container, strings)
                }
                composable(Routes.SEARCH) {
                    SearchProtectionScreen(container, strings)
                }
                composable(Routes.PRIVACY) {
                    PrivacyCenterScreen(container, strings)
                }
            }
        }
    }
}

/**
 * Floating bottom navigation: a pill-shaped elevated bar whose items are
 * real tab targets — selectable, with an animated indicator, filled/outlined
 * icon swap and a soft haptic tick on every switch.
 */
@Composable
private fun FaresBottomBar(
    destinations: List<BottomDestination>,
    currentRoute: String?,
    language: AppLanguage,
    onSelect: (String) -> Unit,
) {
    val palette = faresPalette
    val haptics = LocalHapticFeedback.current
    val barShape = RoundedCornerShape(28.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(18.dp, barShape)
                .clip(barShape)
                .background(
                    Brush.verticalGradient(listOf(palette.surfaceHigh, palette.surface)),
                )
                .border(
                    1.dp,
                    Brush.linearGradient(
                        listOf(palette.border, palette.border.copy(alpha = 0.45f)),
                    ),
                    barShape,
                )
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            destinations.forEach { destination ->
                val selected = destination.route == currentRoute
                BottomBarItem(
                    destination = destination,
                    selected = selected,
                    language = language,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(destination.route)
                    },
                )
            }
        }
    }
}

@Composable
private fun BottomBarItem(
    destination: BottomDestination,
    selected: Boolean,
    language: AppLanguage,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = faresPalette
    val pillColor by animateColorAsState(
        targetValue = if (selected) palette.accent.copy(alpha = 0.17f) else Color.Transparent,
        animationSpec = tween(240),
        label = "tabPill",
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) palette.accentSoft else palette.textSecondary,
        animationSpec = tween(240),
        label = "tabIconTint",
    )
    val labelTint by animateColorAsState(
        targetValue = if (selected) palette.accentSoft else palette.textSecondary.copy(alpha = 0.85f),
        animationSpec = tween(240),
        label = "tabLabelTint",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.88f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "tabIconScale",
    )
    val label = destination.label(language)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(pillColor)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
            )
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = if (selected) destination.filledIcon else destination.outlinedIcon,
            contentDescription = label,
            tint = iconTint,
            modifier = Modifier
                .size(23.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = labelTint,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

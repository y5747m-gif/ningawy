package com.faresblur.app.ui

import android.content.Intent
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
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
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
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

private data class BottomDestination(val route: String, val icon: ImageVector, val label: (AppLanguage) -> String)

@Composable
fun FaresApp(container: AppContainer, actions: FaresActions) {
    val palette = faresPalette
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val language by container.language.collectAsState()
    val strings = com.faresblur.app.ui.i18n.stringsFor(language)
    val settings by container.settingsRepository.settings.collectAsState(initial = FaresSettings())
    val scope = rememberCoroutineScope()

    val destinations = listOf(
        BottomDestination(Routes.DASHBOARD, Icons.Outlined.Home) { if (it == AppLanguage.ARABIC) "الرئيسية" else "Home" },
        BottomDestination(Routes.SOCIAL, Icons.Outlined.Apps) { if (it == AppLanguage.ARABIC) "التطبيقات" else "Apps" },
        BottomDestination(Routes.WEB, Icons.Outlined.Language) { if (it == AppLanguage.ARABIC) "الويب" else "Web" },
        BottomDestination(Routes.HISTORY, Icons.Outlined.History) { if (it == AppLanguage.ARABIC) "السجل" else "History" },
        BottomDestination(Routes.SETTINGS, Icons.Outlined.Settings) { if (it == AppLanguage.ARABIC) "الإعدادات" else "Settings" },
    )

    val showBottomBar = destinations.any { it.route == currentRoute }

    Scaffold(
        containerColor = palette.background,
        bottomBar = {
            if (showBottomBar) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.backgroundElevated)
                        .navigationBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    destinations.forEach { destination ->
                        val selected = backStackEntry?.destination?.hierarchy?.any { it.route == destination.route } == true
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(2.dp)
                                .background(
                                    if (selected) palette.accent.copy(alpha = 0.10f) else Color.Transparent,
                                    MaterialTheme.shapes.medium,
                                )
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier.size(22.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = destination.label(language),
                                    tint = if (selected) palette.accentSecondary else palette.textSecondary,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = destination.label(language),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) palette.accentSecondary else palette.textSecondary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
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
            NavHost(
                    navController = navController,
                    startDestination = if (settings.onboardingCompleted) Routes.SPLASH else Routes.ONBOARDING,
                ) {
                    composable(Routes.SPLASH) {
                        SplashScreen(
                            strings = strings,
                            onFinished = {
                                navController.navigate(if (settings.permissionWizardCompleted) Routes.DASHBOARD else Routes.PERMISSIONS) {
                                    popUpTo(Routes.SPLASH) { inclusive = true }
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

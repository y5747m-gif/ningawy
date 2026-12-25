package com.faresblur.app.features.social_protection

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import com.faresblur.app.core.FLog
import com.faresblur.app.core.FaresDispatchers
import com.faresblur.app.settings.FaresSettings
import com.faresblur.app.settings.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class InstalledApp(
    val supported: SupportedApp,
    val installed: Boolean,
    val label: String,
    val versionName: String?,
    val systemApp: Boolean,
    val icon: Drawable?,
    val enabledByUser: Boolean,
)

/**
 * Resolves the static registry against what is actually installed, and merges the
 * user's per-app choices. Never claims an app is protected when it is not
 * installed, and never hides that an app is uncapturable.
 */
class SocialProtectionRepository(
    private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val dispatchers: FaresDispatchers,
) {

    val installedApps: Flow<List<InstalledApp>> = settingsRepository.settings.map { settings ->
        resolve(settings)
    }

    suspend fun refresh(): List<InstalledApp> = withContext(dispatchers.io) {
        resolve(settingsRepository.current())
    }

    suspend fun setEnabled(packageName: String, enabled: Boolean) {
        settingsRepository.update { settings ->
            val protected = settings.protectedPackages.toMutableSet()
            val paused = settings.pausedPackages.toMutableSet()
            if (enabled) {
                paused.remove(packageName)
                // An empty protected set means "everything"; keep it empty when the
                // user re-enables an app that was only paused.
                if (protected.isEmpty()) return@update settings.copy(pausedPackages = paused)
                protected.add(packageName)
            } else {
                if (protected.isEmpty()) {
                    paused.add(packageName)
                } else {
                    protected.remove(packageName)
                }
            }
            settings.copy(protectedPackages = protected, pausedPackages = paused)
        }
    }

    suspend fun pause(packageName: String, paused: Boolean) {
        settingsRepository.update { settings ->
            val set = settings.pausedPackages.toMutableSet()
            if (paused) set.add(packageName) else set.remove(packageName)
            settings.copy(pausedPackages = set)
        }
    }

    /** Browsers installed on the device but absent from the registry. */
    suspend fun unlistedBrowsers(): List<Pair<String, String>> = withContext(dispatchers.io) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://example.com"))
                .addCategory(Intent.CATEGORY_BROWSABLE)
            val manager = context.packageManager
            manager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
                .map { it.activityInfo.packageName }
                .distinct()
                .filter { SocialAppRegistry.find(it) == null }
                .map { packageName ->
                    val label = runCatching {
                        manager.getApplicationLabel(manager.getApplicationInfo(packageName, 0)).toString()
                    }.getOrDefault(packageName)
                    packageName to label
                }
        }.getOrElse { error ->
            FLog.w(SCOPE, "browser query failed: ${error.message}")
            emptyList()
        }
    }

    private fun resolve(settings: FaresSettings): List<InstalledApp> {
        val manager = context.packageManager
        return SocialAppRegistry.apps.map { supported ->
            val info = runCatching { manager.getApplicationInfo(supported.packageName, 0) }.getOrNull()
            val installed = info != null
            val label = if (info != null) {
                runCatching { manager.getApplicationLabel(info).toString() }.getOrDefault(supported.displayName)
            } else {
                supported.displayName
            }
            InstalledApp(
                supported = supported,
                installed = installed,
                label = label,
                versionName = info?.let { runCatching { manager.getPackageInfo(it.packageName, 0).versionName }.getOrNull() },
                systemApp = info?.let { (it.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0 } ?: false,
                icon = info?.let { runCatching { manager.getApplicationIcon(it) }.getOrNull() },
                enabledByUser = settings.isPackageMonitored(supported.packageName),
            )
        }.sortedWith(compareByDescending<InstalledApp> { it.installed }.thenBy { it.supported.displayName })
    }

    private companion object {
        const val SCOPE = "SocialRegistry"
    }
}

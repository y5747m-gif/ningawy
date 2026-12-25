package com.faresblur.app.permissions

/**
 * Every capability FARES BLUR can use, with the *reason* shown to the user.
 * The permission wizard renders this list; the dashboard and diagnostics read
 * the same source, so what the user is told and what the engine checks can never
 * drift apart.
 */
enum class CapabilityKind {
    NOTIFICATIONS,
    OVERLAY,
    ACCESSIBILITY,
    VPN_CONSENT,
    SCREEN_CAPTURE,
    BATTERY_UNRESTRICTED,
    USAGE_ACCESS;

    /** Capabilities without which cross-app visual protection cannot work. */
    val isCore: Boolean
        get() = this == OVERLAY || this == ACCESSIBILITY || this == SCREEN_CAPTURE || this == VPN_CONSENT

    val requiresActivity: Boolean
        get() = this == NOTIFICATIONS || this == SCREEN_CAPTURE || this == VPN_CONSENT
}

data class CapabilityStatus(
    val kind: CapabilityKind,
    val granted: Boolean,
    val detail: String? = null,
)

data class CapabilitySnapshot(
    val capabilities: List<CapabilityStatus> = emptyList(),
) {
    fun status(kind: CapabilityKind): CapabilityStatus =
        capabilities.firstOrNull { it.kind == kind } ?: CapabilityStatus(kind, false, "not checked")

    fun granted(kind: CapabilityKind): Boolean = status(kind).granted

    val grantedCount: Int get() = capabilities.count { it.granted }

    /** Core protection score used by the dashboard hero card. */
    val coreScore: Float
        get() {
            val core = capabilities.filter { it.kind.isCore }
            if (core.isEmpty()) return 0f
            return core.count { it.granted }.toFloat() / core.size
        }

    val missingCore: List<CapabilityKind>
        get() = capabilities.filter { it.kind.isCore && !it.granted }.map { it.kind }
}

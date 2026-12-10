package com.example.model

import androidx.compose.ui.graphics.ImageBitmap

enum class DockAnimationPreset(val key: String) {
    FLUID_WAVE("fluid_wave"),
    SPRING_BOUNCE("spring_bounce"),
    MINIMAL_GLIDE("minimal_glide");

    companion object {
        fun fromKey(key: String?): DockAnimationPreset =
            entries.firstOrNull { it.key == key } ?: FLUID_WAVE
    }
}

enum class DockPosition(val key: String) {
    BOTTOM_HORIZONTAL("bottom_horizontal"),
    RIGHT_VERTICAL("right_vertical"),
    LEFT_VERTICAL("left_vertical");

    val isVerticalSidebar: Boolean
        get() = this == RIGHT_VERTICAL || this == LEFT_VERTICAL

    companion object {
        fun fromKey(key: String?): DockPosition =
            entries.firstOrNull { it.key == key } ?: BOTTOM_HORIZONTAL
    }
}

enum class LandscapeDockMode(val key: String) {
    AUTO_HIDE("auto_hide"),
    AUTO_DIM("auto_dim"),
    AUTO_TUCK("auto_tuck"),
    ALWAYS_VISIBLE("always_visible");

    companion object {
        fun fromKey(key: String?): LandscapeDockMode =
            entries.firstOrNull { it.key == key } ?: AUTO_HIDE
    }
}

enum class DockTab {
    DOCK,
    APPS,
    MOTION
}

enum class AppsFilter {
    ALL,
    PINNED,
    RUNNING,
    WORK,
    HIDDEN
}

data class DockAppInfo(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?,
    val isRunning: Boolean = false,
    val lastUsedTimeMs: Long = 0L,
    val userSerialNumber: Long = 0L,
    val isWorkProfile: Boolean = false,
    val isProfilePaused: Boolean = false,
    val componentClassName: String? = null
) {
    /**
     * Unique stable identifier across profiles.
     * Personal profile apps keep their plain packageName for full backwards compatibility;
     * Work Profile apps include the profile serial number so Personal & Work copies stay separate.
     */
    val appKey: String
        get() = if (isWorkProfile) "$packageName@$userSerialNumber" else packageName
}

data class DockPreferences(
    val pinnedPackages: List<String> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
    val hasInitializedDefaults: Boolean = false,
    val dockPosition: DockPosition = DockPosition.BOTTOM_HORIZONTAL,
    /** 0f = Top of sidebar, 0.5f = Middle, 1f = Flush Bottom */
    val sidebarVerticalFraction: Float = 1f,
    val allowSidebarDrag: Boolean = true,
    val landscapeMode: LandscapeDockMode = LandscapeDockMode.AUTO_HIDE,
    val animationPreset: DockAnimationPreset = DockAnimationPreset.FLUID_WAVE,
    val iconSizeDp: Float = 44f,
    val glassOpacity: Float = 0.80f,
    val cornerRadiusDp: Float = 24f,
    val bottomOffsetDp: Float = 0f,
    val maxRunningApps: Int = 3,
    val showRunningTray: Boolean = true,
    val showRunningDots: Boolean = true,
    val showTouchTooltip: Boolean = false,
    val hapticFeedback: Boolean = true,
    val autoHideOnKeyboard: Boolean = true,
    val startOnBoot: Boolean = true
)

data class PermissionStatus(
    val canDrawOverlays: Boolean = false,
    val hasUsageAccess: Boolean = false,
    val hasNotificationPermission: Boolean = true
)

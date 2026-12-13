package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.DockAnimationPreset
import com.example.model.DockPosition
import com.example.model.DockPreferences
import com.example.model.LandscapeDockMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dockDataStore: DataStore<Preferences> by preferencesDataStore(name = "flowdock_prefs")

class DockPreferencesRepository(private val context: Context) {

    private object Keys {
        val PINNED_PACKAGES = stringPreferencesKey("pinned_packages_ordered")
        val HIDDEN_PACKAGES = stringPreferencesKey("hidden_packages_set")
        val INITIALIZED_DEFAULTS = booleanPreferencesKey("initialized_defaults")
        val DOCK_POSITION = stringPreferencesKey("dock_position")
        val SIDEBAR_VERTICAL_FRACTION = floatPreferencesKey("sidebar_vertical_fraction")
        val ALLOW_SIDEBAR_DRAG = booleanPreferencesKey("allow_sidebar_drag")
        val LANDSCAPE_MODE = stringPreferencesKey("landscape_dock_mode")
        val ANIMATION_PRESET = stringPreferencesKey("animation_preset")
        val ICON_SIZE_DP = floatPreferencesKey("icon_size_dp")
        val GLASS_OPACITY = floatPreferencesKey("glass_opacity")
        val CORNER_RADIUS_DP = floatPreferencesKey("corner_radius_dp")
        val BOTTOM_OFFSET_DP = floatPreferencesKey("bottom_offset_dp")
        val MAX_RUNNING_APPS = intPreferencesKey("max_running_apps")
        val SHOW_RUNNING_TRAY = booleanPreferencesKey("show_running_tray")
        val SHOW_RUNNING_DOTS = booleanPreferencesKey("show_running_dots")
        val SHOW_TOUCH_TOOLTIP = booleanPreferencesKey("show_touch_tooltip")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val AUTO_HIDE_ON_KEYBOARD = booleanPreferencesKey("auto_hide_on_keyboard")
        val START_ON_BOOT = booleanPreferencesKey("start_on_boot")
    }

    val preferencesFlow: Flow<DockPreferences> = context.dockDataStore.data.map { prefs ->
        val pinnedList = parsePackageList(prefs[Keys.PINNED_PACKAGES])
        val hiddenSet = parsePackageList(prefs[Keys.HIDDEN_PACKAGES]).toSet()

        DockPreferences(
            pinnedPackages = pinnedList,
            hiddenPackages = hiddenSet,
            hasInitializedDefaults = prefs[Keys.INITIALIZED_DEFAULTS] ?: false,
            dockPosition = DockPosition.fromKey(prefs[Keys.DOCK_POSITION]),
            sidebarVerticalFraction = (prefs[Keys.SIDEBAR_VERTICAL_FRACTION] ?: 1f).coerceIn(0f, 1f),
            allowSidebarDrag = prefs[Keys.ALLOW_SIDEBAR_DRAG] ?: true,
            landscapeMode = LandscapeDockMode.fromKey(prefs[Keys.LANDSCAPE_MODE]),
            animationPreset = DockAnimationPreset.fromKey(prefs[Keys.ANIMATION_PRESET]),
            iconSizeDp = (prefs[Keys.ICON_SIZE_DP] ?: 44f).coerceIn(18f, 54f),
            glassOpacity = (prefs[Keys.GLASS_OPACITY] ?: 0.80f).coerceIn(0.35f, 0.96f),
            cornerRadiusDp = (prefs[Keys.CORNER_RADIUS_DP] ?: 24f).coerceIn(0f, 34f),
            bottomOffsetDp = (prefs[Keys.BOTTOM_OFFSET_DP] ?: 0f).coerceIn(0f, 64f),
            maxRunningApps = (prefs[Keys.MAX_RUNNING_APPS] ?: 3).coerceIn(0, 5),
            showRunningTray = prefs[Keys.SHOW_RUNNING_TRAY] ?: true,
            showRunningDots = prefs[Keys.SHOW_RUNNING_DOTS] ?: true,
            showTouchTooltip = prefs[Keys.SHOW_TOUCH_TOOLTIP] ?: false,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            autoHideOnKeyboard = prefs[Keys.AUTO_HIDE_ON_KEYBOARD] ?: true,
            startOnBoot = prefs[Keys.START_ON_BOOT] ?: true
        )
    }

    suspend fun initializeDefaultsIfNeeded(defaultPackages: List<String>) {
        context.dockDataStore.edit { prefs ->
            val initialized = prefs[Keys.INITIALIZED_DEFAULTS] ?: false
            if (!initialized && defaultPackages.isNotEmpty()) {
                val hidden = parsePackageList(prefs[Keys.HIDDEN_PACKAGES]).toSet()
                val filtered = defaultPackages.filterNot { it in hidden }.distinct()
                prefs[Keys.PINNED_PACKAGES] = filtered.joinToString(PACKAGE_DELIMITER)
                prefs[Keys.INITIALIZED_DEFAULTS] = true
            }
        }
    }

    suspend fun togglePinnedApp(packageName: String) {
        context.dockDataStore.edit { prefs ->
            val hidden = parsePackageList(prefs[Keys.HIDDEN_PACKAGES]).toMutableList()
            val current = parsePackageList(prefs[Keys.PINNED_PACKAGES])
            val updated = if (packageName in current) {
                current.filterNot { it == packageName }
            } else {
                if (current.size >= MAX_PINNED_APPS) return@edit
                // Pinning a previously hidden app unhides it automatically
                hidden.remove(packageName)
                prefs[Keys.HIDDEN_PACKAGES] = hidden.joinToString(PACKAGE_DELIMITER)
                current + packageName
            }
            prefs[Keys.PINNED_PACKAGES] = updated.joinToString(PACKAGE_DELIMITER)
            prefs[Keys.INITIALIZED_DEFAULTS] = true
        }
    }

    suspend fun removePinnedApp(packageName: String) {
        context.dockDataStore.edit { prefs ->
            val updated = parsePackageList(prefs[Keys.PINNED_PACKAGES]).filterNot { it == packageName }
            prefs[Keys.PINNED_PACKAGES] = updated.joinToString(PACKAGE_DELIMITER)
            prefs[Keys.INITIALIZED_DEFAULTS] = true
        }
    }

    suspend fun toggleHiddenApp(packageName: String) {
        context.dockDataStore.edit { prefs ->
            val hidden = parsePackageList(prefs[Keys.HIDDEN_PACKAGES]).toMutableList()
            if (packageName in hidden) {
                hidden.remove(packageName)
            } else {
                hidden.add(packageName)
                // Also remove from pinned list so hidden apps leave the dock immediately
                val updatedPinned = parsePackageList(prefs[Keys.PINNED_PACKAGES])
                    .filterNot { it == packageName }
                prefs[Keys.PINNED_PACKAGES] = updatedPinned.joinToString(PACKAGE_DELIMITER)
                SessionRecentsStore.removeFromSession(packageName)
            }
            prefs[Keys.HIDDEN_PACKAGES] = hidden.distinct().joinToString(PACKAGE_DELIMITER)
            prefs[Keys.INITIALIZED_DEFAULTS] = true
        }
    }

    suspend fun hideApp(packageName: String) {
        context.dockDataStore.edit { prefs ->
            val hidden = parsePackageList(prefs[Keys.HIDDEN_PACKAGES]).toMutableList()
            if (packageName !in hidden) {
                hidden.add(packageName)
            }
            val updatedPinned = parsePackageList(prefs[Keys.PINNED_PACKAGES])
                .filterNot { it == packageName }
            prefs[Keys.PINNED_PACKAGES] = updatedPinned.joinToString(PACKAGE_DELIMITER)
            prefs[Keys.HIDDEN_PACKAGES] = hidden.distinct().joinToString(PACKAGE_DELIMITER)
            prefs[Keys.INITIALIZED_DEFAULTS] = true
            SessionRecentsStore.removeFromSession(packageName)
        }
    }

    suspend fun unhideAllApps() {
        context.dockDataStore.edit { prefs ->
            prefs[Keys.HIDDEN_PACKAGES] = ""
        }
    }

    suspend fun movePinnedApp(packageName: String, direction: Int) {
        context.dockDataStore.edit { prefs ->
            val current = parsePackageList(prefs[Keys.PINNED_PACKAGES]).toMutableList()
            val index = current.indexOf(packageName)
            if (index == -1) return@edit
            val targetIndex = (index + direction).coerceIn(0, current.lastIndex)
            if (targetIndex == index) return@edit
            val item = current.removeAt(index)
            current.add(targetIndex, item)
            prefs[Keys.PINNED_PACKAGES] = current.joinToString(PACKAGE_DELIMITER)
        }
    }

    suspend fun updateDockPosition(position: DockPosition) {
        context.dockDataStore.edit { prefs ->
            prefs[Keys.DOCK_POSITION] = position.key
        }
    }

    suspend fun updateSidebarVerticalFraction(fraction: Float) {
        context.dockDataStore.edit { prefs ->
            prefs[Keys.SIDEBAR_VERTICAL_FRACTION] = fraction.coerceIn(0f, 1f)
        }
    }

    suspend fun updateAllowSidebarDrag(enabled: Boolean) {
        context.dockDataStore.edit { prefs ->
            prefs[Keys.ALLOW_SIDEBAR_DRAG] = enabled
        }
    }

    suspend fun updateLandscapeMode(mode: LandscapeDockMode) {
        context.dockDataStore.edit { prefs ->
            prefs[Keys.LANDSCAPE_MODE] = mode.key
        }
    }

    suspend fun updateAnimationPreset(preset: DockAnimationPreset) {
        context.dockDataStore.edit { prefs ->
            prefs[Keys.ANIMATION_PRESET] = preset.key
        }
    }

    suspend fun updateIconSize(sizeDp: Float) {
        context.dockDataStore.edit { prefs ->
            prefs[Keys.ICON_SIZE_DP] = sizeDp.coerceIn(18f, 54f)
        }
    }

    suspend fun updateGlassOpacity(opacity: Float) {
        context.dockDataStore.edit { prefs ->
            prefs[Keys.GLASS_OPACITY] = opacity.coerceIn(0.35f, 0.96f)
        }
    }

    suspend fun updateCornerRadius(radiusDp: Float) {
        context.dockDataStore.edit { prefs ->
            prefs[Keys.CORNER_RADIUS_DP] = radiusDp.coerceIn(0f, 34f)
        }
    }

    suspend fun updateBottomOffset(offsetDp: Float) {
        context.dockDataStore.edit { prefs ->
            prefs[Keys.BOTTOM_OFFSET_DP] = offsetDp.coerceIn(0f, 64f)
        }
    }

    suspend fun updateMaxRunningApps(count: Int) {
        context.dockDataStore.edit { prefs ->
            prefs[Keys.MAX_RUNNING_APPS] = count.coerceIn(0, 5)
        }
    }

    suspend fun updateShowRunningTray(enabled: Boolean) {
        context.dockDataStore.edit { prefs ->
            prefs[Keys.SHOW_RUNNING_TRAY] = enabled
        }
    }

    suspend fun updateShowRunningDots(enabled: Boolean) {
        context.dockDataStore.edit { prefs ->
            prefs[Keys.SHOW_RUNNING_DOTS] = enabled
        }
    }

    suspend fun updateShowTouchTooltip(enabled: Boolean) {
        context.dockDataStore.edit { prefs ->
            prefs[Keys.SHOW_TOUCH_TOOLTIP] = enabled
        }
    }

    suspend fun updateHapticFeedback(enabled: Boolean) {
        context.dockDataStore.edit { prefs ->
            prefs[Keys.HAPTIC_FEEDBACK] = enabled
        }
    }

    suspend fun updateAutoHideOnKeyboard(enabled: Boolean) {
        context.dockDataStore.edit { prefs ->
            prefs[Keys.AUTO_HIDE_ON_KEYBOARD] = enabled
        }
    }

    suspend fun updateStartOnBoot(enabled: Boolean) {
        context.dockDataStore.edit { prefs ->
            prefs[Keys.START_ON_BOOT] = enabled
        }
    }

    private fun parsePackageList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(PACKAGE_DELIMITER).filter { it.isNotBlank() }.distinct()
    }

    companion object {
        private const val PACKAGE_DELIMITER = "|"
        const val MAX_PINNED_APPS = 8
    }
}

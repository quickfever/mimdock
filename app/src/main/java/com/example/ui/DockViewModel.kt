package com.example.ui

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DockPreferencesRepository
import com.example.data.InstalledAppsRepository
import com.example.data.PermissionHelper
import com.example.data.SessionRecentsStore
import com.example.model.AppsFilter
import com.example.model.DockAnimationPreset
import com.example.model.DockAppInfo
import com.example.model.DockPosition
import com.example.model.DockPreferences
import com.example.model.DockTab
import com.example.model.LandscapeDockMode
import com.example.model.PermissionStatus
import com.example.service.DockOverlayState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class DockUiState(
    val isLoadingApps: Boolean = true,
    val installedApps: List<DockAppInfo> = emptyList(),
    val visibleApps: List<DockAppInfo> = emptyList(),
    val workApps: List<DockAppInfo> = emptyList(),
    val hiddenApps: List<DockAppInfo> = emptyList(),
    val pinnedApps: List<DockAppInfo> = emptyList(),
    val runningApps: List<DockAppInfo> = emptyList(),
    val runningOnlyApps: List<DockAppInfo> = emptyList(),
    val preferences: DockPreferences = DockPreferences(),
    val permissions: PermissionStatus = PermissionStatus(),
    val isOverlayActive: Boolean = false,
    val selectedTab: DockTab = DockTab.DOCK,
    val searchQuery: String = "",
    val appsFilter: AppsFilter = AppsFilter.ALL
)

class DockViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val preferencesRepository = DockPreferencesRepository(appContext)
    private val installedAppsRepository = InstalledAppsRepository(appContext)

    private val isLoadingFlow = MutableStateFlow(true)
    private val rawInstalledAppsFlow = MutableStateFlow<List<DockAppInfo>>(emptyList())
    private val runningTimestampsFlow = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val permissionsFlow = MutableStateFlow(PermissionHelper.checkPermissions(appContext))
    private val selectedTabFlow = MutableStateFlow(DockTab.DOCK)
    private val searchQueryFlow = MutableStateFlow("")
    private val appsFilterFlow = MutableStateFlow(AppsFilter.ALL)

    private val navAndFilterFlow = combine(
        selectedTabFlow,
        searchQueryFlow,
        appsFilterFlow,
        permissionsFlow,
        DockOverlayState.isOverlayRunning
    ) { tab, query, filter, perms, overlayRunning ->
        NavFilterState(tab, query, filter, perms, overlayRunning)
    }

    private val launcherApps = appContext.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
    private var isProfileReceiverRegistered = false
    private var reloadAppsJob: Job? = null

    private val launcherAppsCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            installedAppsRepository.invalidatePackageIcons(packageName)
            reloadAppsFromProfileChange()
        }

        override fun onPackageAdded(packageName: String, user: UserHandle) {
            installedAppsRepository.invalidatePackageIcons(packageName)
            reloadAppsFromProfileChange()
        }

        override fun onPackageChanged(packageName: String, user: UserHandle) {
            installedAppsRepository.invalidatePackageIcons(packageName)
            reloadAppsFromProfileChange()
        }

        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            packageNames.forEach { installedAppsRepository.invalidatePackageIcons(it) }
            reloadAppsFromProfileChange()
        }

        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            packageNames.forEach { installedAppsRepository.invalidatePackageIcons(it) }
            reloadAppsFromProfileChange()
        }

        override fun onPackagesSuspended(packageNames: Array<out String>?, user: UserHandle?) =
            reloadAppsFromProfileChange()

        override fun onPackagesUnsuspended(packageNames: Array<out String>?, user: UserHandle?) =
            reloadAppsFromProfileChange()
    }

    private val profileChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            installedAppsRepository.clearIconCache()
            reloadAppsFromProfileChange()
        }
    }

    val uiState: StateFlow<DockUiState> = combine(
        isLoadingFlow,
        rawInstalledAppsFlow,
        runningTimestampsFlow,
        preferencesRepository.preferencesFlow,
        navAndFilterFlow
    ) { isLoading, installed, runningMap, prefs, nav ->
        val enrichedApps = installed.map { app ->
            val lastUsed = runningMap[app.appKey] ?: 0L
            app.copy(
                isRunning = lastUsed > 0L,
                lastUsedTimeMs = lastUsed
            )
        }
        val hiddenSet = prefs.hiddenPackages
        val visibleApps = enrichedApps.filterNot { it.appKey in hiddenSet }
        val workApps = visibleApps.filter { it.isWorkProfile }
        val hiddenApps = enrichedApps.filter { it.appKey in hiddenSet }

        val visibleByKey = visibleApps.associateBy { it.appKey }
        val pinnedApps = prefs.pinnedPackages.mapNotNull { visibleByKey[it] }
        val pinnedSet = prefs.pinnedPackages.toSet()

        val allRunning = visibleApps
            .filter { it.isRunning }
            .sortedByDescending { it.lastUsedTimeMs }

        val runningOnly = allRunning.filter { it.appKey !in pinnedSet }

        DockUiState(
            isLoadingApps = isLoading,
            installedApps = enrichedApps,
            visibleApps = visibleApps,
            workApps = workApps,
            hiddenApps = hiddenApps,
            pinnedApps = pinnedApps,
            runningApps = allRunning,
            runningOnlyApps = runningOnly,
            preferences = prefs,
            permissions = nav.permissions,
            isOverlayActive = nav.isOverlayActive,
            selectedTab = nav.tab,
            searchQuery = nav.query,
            appsFilter = nav.filter
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = DockUiState()
    )

    init {
        registerLauncherCallback()
        loadAppsAndInitializeDefaults()
        observeSessionAndPollRunningApps()
    }

    private fun registerLauncherCallback() {
        runCatching {
            launcherApps?.registerCallback(launcherAppsCallback, Handler(Looper.getMainLooper()))
        }
        if (!isProfileReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
                addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
                addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
                addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
                addAction(Intent.ACTION_MANAGED_PROFILE_UNLOCKED)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    appContext.registerReceiver(profileChangeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    @Suppress("UnspecifiedRegisterReceiverFlag")
                    appContext.registerReceiver(profileChangeReceiver, filter)
                }
                isProfileReceiverRegistered = true
            }
        }
    }

    private fun reloadAppsFromProfileChange() {
        reloadAppsJob?.cancel()
        reloadAppsJob = viewModelScope.launch {
            delay(150L)
            val apps = installedAppsRepository.loadInstalledApps()
            if (apps.isNotEmpty()) {
                rawInstalledAppsFlow.value = apps
                refreshRunningApps()
            }
        }
    }

    override fun onCleared() {
        runCatching { launcherApps?.unregisterCallback(launcherAppsCallback) }
        if (isProfileReceiverRegistered) {
            runCatching { appContext.unregisterReceiver(profileChangeReceiver) }
            isProfileReceiverRegistered = false
        }
        super.onCleared()
    }

    private fun loadAppsAndInitializeDefaults() {
        viewModelScope.launch {
            isLoadingFlow.value = true
            val apps = installedAppsRepository.loadInstalledApps()
            rawInstalledAppsFlow.value = apps
            val defaults = installedAppsRepository.suggestDefaultPinnedPackages(apps)
            preferencesRepository.initializeDefaultsIfNeeded(defaults)
            refreshRunningApps()
            isLoadingFlow.value = false
        }
    }

    private fun observeSessionAndPollRunningApps() {
        viewModelScope.launch {
            SessionRecentsStore.sessionActiveApps.collectLatest {
                refreshRunningApps()
            }
        }
        viewModelScope.launch {
            while (isActive) {
                delay(3000L)
                refreshRunningApps()
            }
        }
    }

    fun onResume() {
        refreshPermissions()
        viewModelScope.launch {
            val apps = installedAppsRepository.loadInstalledApps()
            if (apps.isNotEmpty()) {
                rawInstalledAppsFlow.value = apps
            }
            refreshRunningApps()
        }
    }

    fun refreshPermissions() {
        permissionsFlow.value = PermissionHelper.checkPermissions(appContext)
    }

    fun refreshRunningAppsManual() {
        viewModelScope.launch {
            refreshPermissions()
            val apps = installedAppsRepository.loadInstalledApps()
            if (apps.isNotEmpty()) {
                rawInstalledAppsFlow.value = apps
            }
            refreshRunningApps()
        }
    }

    private suspend fun refreshRunningApps() {
        val installed = rawInstalledAppsFlow.value
        if (installed.isEmpty()) return
        val validKeys = installed.mapTo(HashSet()) { it.appKey }
        runningTimestampsFlow.value = installedAppsRepository.queryRunningAppTimestamps(validKeys)
    }

    fun selectTab(tab: DockTab) {
        selectedTabFlow.value = tab
    }

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun selectAppsFilter(filter: AppsFilter) {
        appsFilterFlow.value = filter
    }

    fun togglePinnedApp(packageName: String) {
        viewModelScope.launch {
            preferencesRepository.togglePinnedApp(packageName)
        }
    }

    fun removePinnedApp(packageName: String) {
        viewModelScope.launch {
            preferencesRepository.removePinnedApp(packageName)
        }
    }

    fun toggleHiddenApp(packageName: String) {
        viewModelScope.launch {
            preferencesRepository.toggleHiddenApp(packageName)
        }
    }

    fun hideApp(packageName: String) {
        viewModelScope.launch {
            preferencesRepository.hideApp(packageName)
        }
    }

    fun unhideAllApps() {
        viewModelScope.launch {
            preferencesRepository.unhideAllApps()
        }
    }

    fun movePinnedApp(packageName: String, direction: Int) {
        viewModelScope.launch {
            preferencesRepository.movePinnedApp(packageName, direction)
        }
    }

    fun launchApp(app: DockAppInfo) {
        installedAppsRepository.launchApp(app)
        viewModelScope.launch {
            refreshRunningApps()
        }
    }

    fun openAppInfo(app: DockAppInfo) {
        installedAppsRepository.openAppInfo(app)
    }

    fun togglePermanentOverlay() {
        refreshPermissions()
        val perms = permissionsFlow.value
        if (DockOverlayState.isOverlayRunning.value) {
            DockOverlayState.stopOverlayService(appContext)
        } else if (perms.canDrawOverlays) {
            DockOverlayState.startOverlayService(appContext)
        } else {
            PermissionHelper.openOverlaySettings(appContext)
        }
    }

    fun openOverlayPermissionSettings() {
        PermissionHelper.openOverlaySettings(appContext)
    }

    fun openUsageAccessSettings() {
        PermissionHelper.openUsageAccessSettings(appContext)
    }

    fun updateDockPosition(position: DockPosition) {
        viewModelScope.launch { preferencesRepository.updateDockPosition(position) }
    }

    fun updateSidebarVerticalFraction(fraction: Float) {
        viewModelScope.launch { preferencesRepository.updateSidebarVerticalFraction(fraction) }
    }

    fun updateAllowSidebarDrag(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateAllowSidebarDrag(enabled) }
    }

    fun updateLandscapeMode(mode: LandscapeDockMode) {
        viewModelScope.launch { preferencesRepository.updateLandscapeMode(mode) }
    }

    fun updateAnimationPreset(preset: DockAnimationPreset) {
        viewModelScope.launch { preferencesRepository.updateAnimationPreset(preset) }
    }

    fun updateIconSize(sizeDp: Float) {
        viewModelScope.launch { preferencesRepository.updateIconSize(sizeDp) }
    }

    fun updateGlassOpacity(opacity: Float) {
        viewModelScope.launch { preferencesRepository.updateGlassOpacity(opacity) }
    }

    fun updateCornerRadius(radiusDp: Float) {
        viewModelScope.launch { preferencesRepository.updateCornerRadius(radiusDp) }
    }

    fun updateBottomOffset(offsetDp: Float) {
        viewModelScope.launch { preferencesRepository.updateBottomOffset(offsetDp) }
    }

    fun updateMaxRunningApps(count: Int) {
        viewModelScope.launch { preferencesRepository.updateMaxRunningApps(count) }
    }

    fun updateShowRunningTray(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateShowRunningTray(enabled) }
    }

    fun updateShowRunningDots(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateShowRunningDots(enabled) }
    }

    fun updateShowTouchTooltip(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateShowTouchTooltip(enabled) }
    }

    fun updateHapticFeedback(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateHapticFeedback(enabled) }
    }

    fun updateAutoHideOnKeyboard(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateAutoHideOnKeyboard(enabled) }
    }

    fun updateStartOnBoot(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateStartOnBoot(enabled) }
    }

    private data class NavFilterState(
        val tab: DockTab,
        val query: String,
        val filter: AppsFilter,
        val permissions: PermissionStatus,
        val isOverlayActive: Boolean
    )
}

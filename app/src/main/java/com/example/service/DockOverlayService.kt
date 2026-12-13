package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.R
import com.example.data.DockPreferencesRepository
import com.example.data.InstalledAppsRepository
import com.example.data.SessionRecentsStore
import com.example.model.DockAppInfo
import com.example.model.DockPosition
import com.example.model.DockPreferences
import com.example.model.LandscapeDockMode
import com.example.ui.components.FloatingDockBar
import com.example.ui.theme.FlowDockTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Persistent foreground service hosting FlowDock permanently anchored in:
 * - Bottom Horizontal mode (flush bottom), or
 * - Right / Left Vertical Sidebar mode, freely shiftable from Bottom to Top via presets,
 *   slider, or the live drag grip handle, while filtering out hidden apps, adapting to landscape,
 *   and automatically stepping out of the way when the on-screen keyboard opens.
 */
class DockOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var windowManager: WindowManager
    private lateinit var preferencesRepository: DockPreferencesRepository
    private lateinit var appsRepository: InstalledAppsRepository

    private var overlayView: ComposeView? = null
    private var overlayLifecycleOwner: OverlayLifecycleOwner? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var keyboardProbeView: View? = null
    private var keyboardGlobalLayoutListener: ViewTreeObserver.OnGlobalLayoutListener? = null
    private var keyboardLayoutChangeListener: View.OnLayoutChangeListener? = null
    private val keyboardVisibleRect = Rect()
    private var measuredOverlayHeightPx: Int = 0
    private var isDraggingSidebar: Boolean = false
    private var isProfileReceiverRegistered: Boolean = false
    private var isLauncherCallbackRegistered: Boolean = false
    private var launcherAppsService: LauncherApps? = null
    private var reloadAppsJob: Job? = null
    private var lastDockPosition: DockPosition? = null

    private val installedAppsFlow = MutableStateFlow<List<DockAppInfo>>(emptyList())
    private val runningTimestampsFlow = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val preferencesStateFlow = MutableStateFlow(DockPreferences())
    private val hasLoadedPreferencesFlow = MutableStateFlow(false)
    private val isLandscapeFlow = MutableStateFlow(false)
    private val isKeyboardVisibleFlow = MutableStateFlow(false)

    private val launcherAppsCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            appsRepository.invalidatePackageIcons(packageName)
            reloadInstalledAppsAsync()
        }

        override fun onPackageAdded(packageName: String, user: UserHandle) {
            appsRepository.invalidatePackageIcons(packageName)
            reloadInstalledAppsAsync()
        }

        override fun onPackageChanged(packageName: String, user: UserHandle) {
            appsRepository.invalidatePackageIcons(packageName)
            reloadInstalledAppsAsync()
        }

        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            packageNames.forEach { appsRepository.invalidatePackageIcons(it) }
            reloadInstalledAppsAsync()
        }

        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            packageNames.forEach { appsRepository.invalidatePackageIcons(it) }
            reloadInstalledAppsAsync()
        }

        override fun onPackagesSuspended(packageNames: Array<out String>?, user: UserHandle?) =
            reloadInstalledAppsAsync()

        override fun onPackagesUnsuspended(packageNames: Array<out String>?, user: UserHandle?) =
            reloadInstalledAppsAsync()
    }

    private val profileChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            appsRepository.clearIconCache()
            reloadInstalledAppsAsync()
        }
    }

    private fun reloadInstalledAppsAsync() {
        reloadAppsJob?.cancel()
        reloadAppsJob = serviceScope.launch {
            delay(150L)
            val apps = appsRepository.loadInstalledApps()
            if (apps.isNotEmpty()) {
                installedAppsFlow.value = apps
                refreshRunningAppsOnce()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        preferencesRepository = DockPreferencesRepository(applicationContext)
        appsRepository = InstalledAppsRepository(applicationContext)
        isLandscapeFlow.value = isCurrentlyLandscape()

        createNotificationChannel()
        if (!startForegroundCompat(buildNotification())) {
            stopSelf()
            return
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        DockOverlayState.setRunning(true)
        registerPackageChangeReceiver()
        observeDataAndStartPolling()
        attachKeyboardDetectorProbe()
        attachOverlayWindow()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_DOCK) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (keyboardProbeView == null) {
            attachKeyboardDetectorProbe()
        }
        if (overlayView == null) {
            attachOverlayWindow()
        }
        DockOverlayState.setRunning(true)
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        isDraggingSidebar = false
        updateLandscapeState(newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE || isDisplayWiderThanTall())
        keyboardProbeView?.let { evaluateKeyboardVisibility(it) }
        updateOverlayLayout(preferencesStateFlow.value)
    }

    override fun onDestroy() {
        DockOverlayState.setRunning(false)
        unregisterPackageChangeReceiver()
        detachOverlayWindow()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun registerPackageChangeReceiver() {
        if (!isLauncherCallbackRegistered) {
            launcherAppsService = getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            runCatching {
                launcherAppsService?.registerCallback(launcherAppsCallback, Handler(Looper.getMainLooper()))
                isLauncherCallbackRegistered = launcherAppsService != null
            }
        }

        if (isProfileReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
            addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
            addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNLOCKED)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(profileChangeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                registerReceiver(profileChangeReceiver, filter)
            }
            isProfileReceiverRegistered = true
        }
    }

    private fun unregisterPackageChangeReceiver() {
        if (isLauncherCallbackRegistered) {
            runCatching { launcherAppsService?.unregisterCallback(launcherAppsCallback) }
            isLauncherCallbackRegistered = false
        }
        if (!isProfileReceiverRegistered) return
        runCatching { unregisterReceiver(profileChangeReceiver) }
        isProfileReceiverRegistered = false
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun observeDataAndStartPolling() {
        serviceScope.launch {
            val apps = appsRepository.loadInstalledApps()
            installedAppsFlow.value = apps
            val defaults = appsRepository.suggestDefaultPinnedPackages(apps)
            preferencesRepository.initializeDefaultsIfNeeded(defaults)
        }

        serviceScope.launch {
            preferencesRepository.preferencesFlow.collectLatest { prefs ->
                val positionChanged = lastDockPosition != null && lastDockPosition != prefs.dockPosition
                lastDockPosition = prefs.dockPosition
                if (positionChanged) {
                    isDraggingSidebar = false
                    measuredOverlayHeightPx = 0
                }
                preferencesStateFlow.value = prefs
                hasLoadedPreferencesFlow.value = true
                if (!isDraggingSidebar) {
                    updateOverlayLayout(prefs)
                }
            }
        }

        serviceScope.launch {
            isKeyboardVisibleFlow.collectLatest { visible ->
                if (visible && preferencesStateFlow.value.autoHideOnKeyboard) {
                    isDraggingSidebar = false
                }
                updateOverlayLayout(preferencesStateFlow.value)
            }
        }

        serviceScope.launch {
            isLandscapeFlow.collectLatest { landscape ->
                if (landscape && preferencesStateFlow.value.landscapeMode == LandscapeDockMode.AUTO_HIDE) {
                    isDraggingSidebar = false
                }
                updateOverlayLayout(preferencesStateFlow.value)
            }
        }

        serviceScope.launch {
            SessionRecentsStore.sessionActiveApps.collectLatest {
                refreshRunningAppsOnce()
            }
        }

        serviceScope.launch {
            while (isActive) {
                refreshRunningAppsOnce()
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private suspend fun refreshRunningAppsOnce() {
        val installed = installedAppsFlow.value
        if (installed.isEmpty()) return
        val validKeys = installed.mapTo(HashSet()) { it.appKey }
        runningTimestampsFlow.value = appsRepository.queryRunningAppTimestamps(validKeys)
    }

    /**
     * Attaches a 1px invisible, non-touchable edge probe with FLAG_NOT_FOCUSABLE | FLAG_ALT_FOCUSABLE_IM
     * and IME fitInsetsTypes so Android's WindowManager dispatches IME insets and resizes the probe
     * whenever the soft keyboard opens/closes in any app.
     */
    private fun attachKeyboardDetectorProbe() {
        if (keyboardProbeView != null) return

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val probeParams = WindowManager.LayoutParams(
            1,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            @Suppress("DEPRECATION")
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = WindowInsets.Type.systemBars() or WindowInsets.Type.ime()
            }
        }

        val probe = View(this).apply {
            alpha = 0f
            isClickable = false
            isFocusable = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                setOnApplyWindowInsetsListener { v, insets ->
                    val minKeyboardPx = (KEYBOARD_MIN_HEIGHT_DP * resources.displayMetrics.density).roundToInt()
                    val imeVisible = insets.isVisible(WindowInsets.Type.ime()) ||
                        insets.getInsets(WindowInsets.Type.ime()).bottom >= minKeyboardPx
                    if (imeVisible) {
                        updateKeyboardVisible(true)
                    } else {
                        evaluateKeyboardVisibility(v)
                    }
                    v.onApplyWindowInsets(insets)
                }
            }
        }

        val layoutChangeListener = View.OnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            evaluateKeyboardVisibility(v)
        }
        probe.addOnLayoutChangeListener(layoutChangeListener)
        keyboardLayoutChangeListener = layoutChangeListener

        val layoutListener = ViewTreeObserver.OnGlobalLayoutListener {
            evaluateKeyboardVisibility(probe)
        }
        probe.viewTreeObserver.addOnGlobalLayoutListener(layoutListener)
        keyboardGlobalLayoutListener = layoutListener

        runCatching {
            windowManager.addView(probe, probeParams)
            keyboardProbeView = probe
        }.onFailure {
            keyboardGlobalLayoutListener = null
            keyboardLayoutChangeListener = null
        }
    }

    private fun evaluateKeyboardVisibility(probe: View) {
        val density = resources.displayMetrics.density
        val minKeyboardPx = (KEYBOARD_MIN_HEIGHT_DP * density).roundToInt()

        var imeByInsets = false
        var imeByProbeResize = false
        var imeByVisibleFrame = false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val rootInsets = probe.rootWindowInsets
            if (rootInsets != null) {
                imeByInsets = rootInsets.isVisible(WindowInsets.Type.ime()) ||
                    rootInsets.getInsets(WindowInsets.Type.ime()).bottom >= minKeyboardPx
            }

            val metrics = windowManager.currentWindowMetrics
            val fullHeight = metrics.bounds.height()
            val sysBars = metrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars())
            val expectedFullProbeHeight = (fullHeight - sysBars.top - sysBars.bottom).coerceAtLeast(0)

            if (probe.height > 0 && expectedFullProbeHeight > 0) {
                val shrunkBy = expectedFullProbeHeight - probe.height
                imeByProbeResize = shrunkBy >= minKeyboardPx
            }

            probe.getWindowVisibleDisplayFrame(keyboardVisibleRect)
            if (keyboardVisibleRect.bottom > 0 && fullHeight > 0) {
                val obscuredBottom = fullHeight - sysBars.bottom - keyboardVisibleRect.bottom
                imeByVisibleFrame = obscuredBottom >= minKeyboardPx
            }
        } else {
            val screenHeight = resources.displayMetrics.heightPixels
            if (screenHeight > 0) {
                probe.getWindowVisibleDisplayFrame(keyboardVisibleRect)
                val obscuredHeight = screenHeight - keyboardVisibleRect.bottom
                imeByVisibleFrame = obscuredHeight >= minKeyboardPx
            }
        }

        updateLandscapeState(isCurrentlyLandscape())
        updateKeyboardVisible(imeByInsets || imeByProbeResize || imeByVisibleFrame)
    }

    private fun isCurrentlyLandscape(): Boolean {
        return resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE || isDisplayWiderThanTall()
    }

    private fun isDisplayWiderThanTall(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width() > bounds.height()
        } else {
            val dm = resources.displayMetrics
            dm.widthPixels > dm.heightPixels
        }
    }

    private fun updateLandscapeState(landscape: Boolean) {
        if (isLandscapeFlow.value != landscape) {
            isLandscapeFlow.value = landscape
        }
    }

    private fun updateKeyboardVisible(visible: Boolean) {
        if (isKeyboardVisibleFlow.value != visible) {
            isKeyboardVisibleFlow.value = visible
        }
    }

    private fun attachOverlayWindow() {
        if (overlayView != null) return

        val lifecycleOwner = OverlayLifecycleOwner().apply {
            onCreate()
            onResume()
        }
        overlayLifecycleOwner = lifecycleOwner

        val params = buildLayoutParams(preferencesStateFlow.value)
        layoutParams = params

        val composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                val prefs = preferencesStateFlow.value
                val hiddenForKeyboard = prefs.autoHideOnKeyboard && isKeyboardVisibleFlow.value
                val hiddenForLandscape = prefs.landscapeMode == LandscapeDockMode.AUTO_HIDE && isLandscapeFlow.value
                if (hasLoadedPreferencesFlow.value &&
                    !hiddenForKeyboard &&
                    !hiddenForLandscape &&
                    prefs.dockPosition.isVerticalSidebar &&
                    v.height > 0 &&
                    v.height != measuredOverlayHeightPx
                ) {
                    measuredOverlayHeightPx = v.height
                    if (!isDraggingSidebar) {
                        updateOverlayLayout(prefs)
                    }
                }
            }
            setContent {
                FlowDockTheme {
                    val installed by installedAppsFlow.collectAsState()
                    val runningMap by runningTimestampsFlow.collectAsState()
                    val prefs by preferencesStateFlow.collectAsState()
                    val hasLoadedPrefs by hasLoadedPreferencesFlow.collectAsState()
                    val isLandscape by isLandscapeFlow.collectAsState()
                    val isKeyboardVisible by isKeyboardVisibleFlow.collectAsState()
                    val hiddenForKeyboard = prefs.autoHideOnKeyboard && isKeyboardVisible
                    val hiddenForLandscape = prefs.landscapeMode == LandscapeDockMode.AUTO_HIDE && isLandscape

                    val appsByKey = remember(installed, runningMap, prefs.hiddenPackages) {
                        installed
                            .filterNot { it.appKey in prefs.hiddenPackages }
                            .associate { app ->
                                val lastUsed = runningMap[app.appKey] ?: 0L
                                app.appKey to app.copy(
                                    isRunning = lastUsed > 0L,
                                    lastUsedTimeMs = lastUsed
                                )
                            }
                    }

                    val pinnedApps = remember(prefs.pinnedPackages, appsByKey) {
                        prefs.pinnedPackages.mapNotNull { appsByKey[it] }
                    }

                    val pinnedSet = remember(prefs.pinnedPackages) { prefs.pinnedPackages.toSet() }
                    val runningOnlyApps = remember(appsByKey, pinnedSet) {
                        appsByKey.values
                            .filter { it.isRunning && it.appKey !in pinnedSet }
                            .sortedByDescending { it.lastUsedTimeMs }
                    }

                    val alignment = when (prefs.dockPosition) {
                        DockPosition.RIGHT_VERTICAL -> Alignment.BottomEnd
                        DockPosition.LEFT_VERTICAL -> Alignment.BottomStart
                        DockPosition.BOTTOM_HORIZONTAL -> Alignment.BottomCenter
                    }

                    Box(contentAlignment = alignment) {
                        AnimatedVisibility(
                            visible = hasLoadedPrefs && !hiddenForKeyboard && !hiddenForLandscape,
                            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f),
                            exit = fadeOut(tween(130)) + scaleOut(targetScale = 0.94f)
                        ) {
                            FloatingDockBar(
                                pinnedApps = pinnedApps,
                                runningOnlyApps = runningOnlyApps,
                                preferences = prefs,
                                onLaunchApp = { app ->
                                    appsRepository.launchApp(app)
                                },
                                onTogglePin = { appKey ->
                                    serviceScope.launch {
                                        preferencesRepository.togglePinnedApp(appKey)
                                    }
                                },
                                onHideApp = { appKey ->
                                    serviceScope.launch {
                                        preferencesRepository.hideApp(appKey)
                                    }
                                },
                                onOpenAppInfo = { app ->
                                    appsRepository.openAppInfo(app)
                                },
                                isLandscape = isLandscape,
                                onSidebarDragDelta = { dragAmountPx ->
                                    handleLiveSidebarDrag(dragAmountPx)
                                },
                                onSidebarDragEnd = {
                                    persistDraggedSidebarPosition()
                                }
                            )
                        }
                    }
                }
            }
        }

        runCatching {
            windowManager.addView(composeView, params)
            overlayView = composeView
        }.onFailure {
            lifecycleOwner.onDestroy()
            overlayLifecycleOwner = null
            stopSelf()
        }
    }

    private fun handleLiveSidebarDrag(dragAmountPx: Float) {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        val prefs = preferencesStateFlow.value
        if (!prefs.dockPosition.isVerticalSidebar) return

        isDraggingSidebar = true
        val minY = computeBottomOffsetPx(prefs.bottomOffsetDp)
        val maxY = minY + computeMaxUpwardShiftPx(minY)
        val updatedY = (params.y - dragAmountPx.roundToInt()).coerceIn(minY, maxY)
        if (updatedY != params.y) {
            params.y = updatedY
            runCatching { windowManager.updateViewLayout(view, params) }
        }
    }

    private fun persistDraggedSidebarPosition() {
        val params = layoutParams ?: return
        val prefs = preferencesStateFlow.value
        isDraggingSidebar = false
        if (!prefs.dockPosition.isVerticalSidebar) return

        val minY = computeBottomOffsetPx(prefs.bottomOffsetDp)
        val maxShift = computeMaxUpwardShiftPx(minY).coerceAtLeast(1)
        val fraction = (1f - ((params.y - minY).toFloat() / maxShift.toFloat())).coerceIn(0f, 1f)
        serviceScope.launch {
            preferencesRepository.updateSidebarVerticalFraction(fraction)
        }
    }

    private fun buildLayoutParams(prefs: DockPreferences): WindowManager.LayoutParams {
        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val isVertical = prefs.dockPosition.isVerticalSidebar
        val width = if (isVertical) {
            WindowManager.LayoutParams.WRAP_CONTENT
        } else {
            WindowManager.LayoutParams.MATCH_PARENT
        }

        return WindowManager.LayoutParams(
            width,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            flagsForState(prefs),
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = gravityForPosition(prefs.dockPosition)
            x = 0
            y = computeTargetYOffsetPx(prefs)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = 0
            }
        }
    }

    private fun updateOverlayLayout(prefs: DockPreferences) {
        val view = overlayView ?: return
        val params = layoutParams ?: return

        val isVertical = prefs.dockPosition.isVerticalSidebar
        val targetWidth = if (isVertical) {
            WindowManager.LayoutParams.WRAP_CONTENT
        } else {
            WindowManager.LayoutParams.MATCH_PARENT
        }
        val targetGravity = gravityForPosition(prefs.dockPosition)
        val targetY = computeTargetYOffsetPx(prefs)
        val targetFlags = flagsForState(prefs)

        if (params.width != targetWidth ||
            params.gravity != targetGravity ||
            params.y != targetY ||
            params.flags != targetFlags
        ) {
            params.width = targetWidth
            params.gravity = targetGravity
            params.flags = targetFlags
            params.x = 0
            params.y = targetY
            runCatching {
                windowManager.updateViewLayout(view, params)
            }
        }
    }

    private fun flagsForState(prefs: DockPreferences): Int {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        val hiddenForKeyboard = prefs.autoHideOnKeyboard && isKeyboardVisibleFlow.value
        val hiddenForLandscape = prefs.landscapeMode == LandscapeDockMode.AUTO_HIDE && isLandscapeFlow.value
        if (prefs.autoHideOnKeyboard) {
            // Keep the dock behind the IME layer so it never covers keyboard keys
            flags = flags or WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
        }
        if (hiddenForKeyboard || hiddenForLandscape) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        return flags
    }

    private fun gravityForPosition(position: DockPosition): Int = when (position) {
        DockPosition.RIGHT_VERTICAL -> Gravity.BOTTOM or Gravity.END
        DockPosition.LEFT_VERTICAL -> Gravity.BOTTOM or Gravity.START
        DockPosition.BOTTOM_HORIZONTAL -> Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
    }

    private fun computeTargetYOffsetPx(prefs: DockPreferences): Int {
        val minY = computeBottomOffsetPx(prefs.bottomOffsetDp)
        if (!prefs.dockPosition.isVerticalSidebar) return minY
        val maxShift = computeMaxUpwardShiftPx(minY)
        return minY + ((1f - prefs.sidebarVerticalFraction.coerceIn(0f, 1f)) * maxShift).roundToInt()
    }

    private fun computeBottomOffsetPx(bottomOffsetDp: Float): Int {
        val density = resources.displayMetrics.density
        return (bottomOffsetDp * density).roundToInt().coerceAtLeast(0)
    }

    private fun computeMaxUpwardShiftPx(bottomOffsetPx: Int): Int {
        val density = resources.displayMetrics.density
        val screenHeightPx: Int
        val statusBarPx: Int

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = windowManager.currentWindowMetrics
            screenHeightPx = metrics.bounds.height()
            statusBarPx = metrics.windowInsets
                .getInsetsIgnoringVisibility(WindowInsets.Type.statusBars())
                .top
                .takeIf { it > 0 } ?: (28 * density).roundToInt()
        } else {
            screenHeightPx = resources.displayMetrics.heightPixels
            val statusBarResId = resources.getIdentifier("status_bar_height", "dimen", "android")
            statusBarPx = if (statusBarResId > 0) {
                resources.getDimensionPixelSize(statusBarResId)
            } else {
                (28 * density).roundToInt()
            }
        }

        val estimatedDockHeightPx = if (measuredOverlayHeightPx > 0) {
            measuredOverlayHeightPx
        } else {
            (320 * density).roundToInt()
        }
        return (screenHeightPx - estimatedDockHeightPx - statusBarPx - bottomOffsetPx).coerceAtLeast(0)
    }

    private fun detachOverlayWindow() {
        keyboardProbeView?.let { probe ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                runCatching { probe.setOnApplyWindowInsetsListener(null) }
            }
            keyboardGlobalLayoutListener?.let { listener ->
                runCatching { probe.viewTreeObserver.removeOnGlobalLayoutListener(listener) }
            }
            keyboardLayoutChangeListener?.let { listener ->
                runCatching { probe.removeOnLayoutChangeListener(listener) }
            }
            runCatching { windowManager.removeView(probe) }
        }
        keyboardProbeView = null
        keyboardGlobalLayoutListener = null
        keyboardLayoutChangeListener = null

        overlayView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        overlayView = null
        overlayLifecycleOwner?.onDestroy()
        overlayLifecycleOwner = null
        layoutParams = null
        measuredOverlayHeightPx = 0
        isDraggingSidebar = false
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, DockOverlayService::class.java).apply {
            action = ACTION_STOP_DOCK
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_mimdock)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(0, getString(R.string.notif_action_stop), stopPending)
            .build()
    }

    private fun startForegroundCompat(notification: Notification): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        }.getOrDefault(false)
    }

    companion object {
        const val ACTION_START_DOCK = "com.example.flowdock.ACTION_START_DOCK"
        const val ACTION_STOP_DOCK = "com.example.flowdock.ACTION_STOP_DOCK"
        private const val CHANNEL_ID = "flowdock_persistent_overlay"
        private const val NOTIFICATION_ID = 4201
        private const val POLL_INTERVAL_MS = 2500L
        private const val KEYBOARD_MIN_HEIGHT_DP = 105f
    }
}

package com.example.data

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.model.DockAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Process-wide live session tracker for apps launched or switched through FlowDock.
 * Keys use DockAppInfo.appKey so Personal and Work Profile apps are tracked independently.
 */
object SessionRecentsStore {
    private val _sessionActiveApps = MutableStateFlow<Map<String, Long>>(emptyMap())
    val sessionActiveApps: StateFlow<Map<String, Long>> = _sessionActiveApps.asStateFlow()

    fun markAppLaunched(appKey: String) {
        val now = System.currentTimeMillis()
        _sessionActiveApps.update { current ->
            val updated = current.toMutableMap()
            updated[appKey] = now
            updated
        }
    }

    fun removeFromSession(appKey: String) {
        _sessionActiveApps.update { current ->
            current - appKey
        }
    }
}

class InstalledAppsRepository(private val context: Context) {

    private val iconCache = ConcurrentHashMap<String, ImageBitmap>()

    fun invalidatePackageIcons(packageName: String) {
        iconCache.keys.removeAll { key ->
            key == packageName || key.startsWith("$packageName@")
        }
    }

    fun clearIconCache() {
        iconCache.clear()
    }

    suspend fun loadInstalledApps(): List<DockAppInfo> = withContext(Dispatchers.IO) {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
        val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
        val primaryUser = Process.myUserHandle()
        val primarySerial = userManager?.getSerialNumberForUser(primaryUser) ?: 0L
        val selfPackage = context.packageName

        val result = ArrayList<DockAppInfo>()
        val seenKeys = HashSet<String>()

        if (launcherApps != null) {
            val orderedProfiles = buildOrderedProfiles(launcherApps, userManager, primaryUser)
            for (profile in orderedProfiles) {
                val isPrimary = profile == primaryUser
                if (!isPrimary && !isManagedWorkProfile(launcherApps, profile, primaryUser)) {
                    continue
                }
                val serial = userManager?.getSerialNumberForUser(profile) ?: if (isPrimary) primarySerial else -1L
                if (!isPrimary && serial < 0L) continue

                val isWorkProfile = !isPrimary
                val profileQuietMode = isWorkProfile && (userManager?.isQuietModeEnabled(profile) == true)

                val activities = runCatching {
                    launcherApps.getActivityList(null, profile)
                }.getOrDefault(emptyList())

                for (info in activities) {
                    val pkg = info.applicationInfo?.packageName ?: continue
                    if (isPrimary && pkg == selfPackage) continue

                    val appKey = if (isWorkProfile) "$pkg@$serial" else pkg
                    if (!seenKeys.add(appKey)) continue

                    val label = runCatching { info.label.toString().trim() }
                        .getOrDefault(pkg)
                        .ifBlank { pkg }

                    val isSuspended = (info.applicationInfo.flags and ApplicationInfo.FLAG_SUSPENDED) != 0
                    val isPaused = isWorkProfile && (profileQuietMode || isSuspended)

                    val iconBitmap = iconCache[appKey] ?: runCatching {
                        val drawable = if (isWorkProfile) {
                            info.getBadgedIcon(0)
                        } else {
                            info.getIcon(0)
                        }
                        drawableToImageBitmap(drawable, ICON_CACHE_PX)
                    }.getOrNull()?.also { bmp ->
                        iconCache[appKey] = bmp
                    }

                    result.add(
                        DockAppInfo(
                            packageName = pkg,
                            label = label,
                            icon = iconBitmap,
                            userSerialNumber = serial,
                            isWorkProfile = isWorkProfile,
                            isProfilePaused = isPaused,
                            componentClassName = info.componentName?.className
                        )
                    )
                }
            }
        }

        // Fallback for primary profile if LauncherApps returned nothing
        if (result.none { !it.isWorkProfile }) {
            loadPrimaryAppsViaPackageManager(
                selfPackage = selfPackage,
                primarySerial = primarySerial,
                seenKeys = seenKeys,
                outList = result
            )
        }

        // Prune cached bitmaps for uninstalled or removed profile apps
        if (seenKeys.isNotEmpty()) {
            iconCache.keys.retainAll(seenKeys)
        }

        result.sortedWith(
            compareBy<DockAppInfo> { it.label.lowercase() }
                .thenBy { it.isWorkProfile }
        )
    }

    private fun buildOrderedProfiles(
        launcherApps: LauncherApps,
        userManager: UserManager?,
        primaryUser: UserHandle
    ): List<UserHandle> {
        val seenSerials = HashSet<Long>()
        val profiles = ArrayList<UserHandle>()

        fun addProfile(handle: UserHandle) {
            val serial = userManager?.getSerialNumberForUser(handle) ?: handle.hashCode().toLong()
            if (seenSerials.add(serial)) {
                profiles.add(handle)
            }
        }

        addProfile(primaryUser)
        runCatching { launcherApps.profiles }.getOrDefault(emptyList()).forEach(::addProfile)
        runCatching { userManager?.userProfiles }.getOrNull()?.forEach(::addProfile)
        return profiles
    }

    private fun isManagedWorkProfile(
        launcherApps: LauncherApps,
        profile: UserHandle,
        primaryUser: UserHandle
    ): Boolean {
        if (profile == primaryUser) return false

        // On Android 15+ (API 35+), check the official LauncherUserInfo user type directly
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            val userInfo = runCatching { launcherApps.getLauncherUserInfo(profile) }.getOrNull()
            if (userInfo != null) {
                return userInfo.userType == UserManager.USER_TYPE_PROFILE_MANAGED
            }
        }

        // Skip OEM clone/dual-app user IDs (e.g., Xiaomi HyperOS Dual App user 999)
        if (profile.hashCode() == XIAOMI_DUAL_APP_USER_ID) return false
        return true
    }

    private fun loadPrimaryAppsViaPackageManager(
        selfPackage: String,
        primarySerial: Long,
        seenKeys: MutableSet<String>,
        outList: MutableList<DockAppInfo>
    ) {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)

        for (info in resolveInfos) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == selfPackage || !seenKeys.add(pkg)) continue

            val label = runCatching { info.loadLabel(pm).toString().trim() }
                .getOrDefault(pkg)
                .ifBlank { pkg }

            val iconBitmap = iconCache[pkg] ?: runCatching {
                drawableToImageBitmap(info.loadIcon(pm), ICON_CACHE_PX)
            }.getOrNull()?.also { bmp ->
                iconCache[pkg] = bmp
            }

            outList.add(
                DockAppInfo(
                    packageName = pkg,
                    label = label,
                    icon = iconBitmap,
                    userSerialNumber = primarySerial,
                    isWorkProfile = false,
                    isProfilePaused = false,
                    componentClassName = info.activityInfo?.name
                )
            )
        }
    }

    /**
     * Queries UsageStatsManager for recently foregrounded / running Personal apps and merges with
     * FlowDock's live session launcher tracker (which tracks both Personal and Work apps).
     */
    suspend fun queryRunningAppTimestamps(
        validLaunchableKeys: Set<String>
    ): Map<String, Long> = withContext(Dispatchers.IO) {
        val merged = LinkedHashMap<String, Long>()
        val selfPackage = context.packageName

        if (PermissionHelper.hasUsageStatsPermission(context)) {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            if (usm != null) {
                val now = System.currentTimeMillis()

                // 1. Recent aggregated usage stats over last 6 hours
                val stats = runCatching {
                    usm.queryUsageStats(
                        UsageStatsManager.INTERVAL_DAILY,
                        now - RECENT_WINDOW_MS,
                        now
                    )
                }.getOrDefault(emptyList())

                for (stat in stats) {
                    val pkg = stat.packageName ?: continue
                    val lastUsed = stat.lastTimeUsed
                    if (pkg != selfPackage &&
                        pkg in validLaunchableKeys &&
                        lastUsed > now - RECENT_WINDOW_MS
                    ) {
                        val existing = merged[pkg] ?: 0L
                        if (lastUsed > existing) {
                            merged[pkg] = lastUsed
                        }
                    }
                }

                // 2. High-precision foreground transition events over last 45 minutes
                val events = runCatching {
                    usm.queryEvents(now - EVENTS_WINDOW_MS, now)
                }.getOrNull()

                if (events != null) {
                    val event = UsageEvents.Event()
                    while (events.hasNextEvent()) {
                        events.getNextEvent(event)
                        val isForegroundEvent =
                            event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                                @Suppress("DEPRECATION")
                                (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND)
                        val pkg = event.packageName
                        if (isForegroundEvent &&
                            pkg != null &&
                            pkg != selfPackage &&
                            pkg in validLaunchableKeys
                        ) {
                            val existing = merged[pkg] ?: 0L
                            if (event.timeStamp > existing) {
                                merged[pkg] = event.timeStamp
                            }
                        }
                    }
                }
            }
        }

        // Merge with session-launched apps (includes both Personal and Work Profile apps)
        for ((appKey, ts) in SessionRecentsStore.sessionActiveApps.value) {
            if (appKey in validLaunchableKeys && appKey != selfPackage) {
                val existing = merged[appKey] ?: 0L
                if (ts > existing) {
                    merged[appKey] = ts
                }
            }
        }

        merged
    }

    /**
     * Picks up to 6 real installed Personal apps that make great default dock shortcuts
     * (Phone, Messages, Browser, YouTube/Media, Camera, Photos/Settings/Maps).
     */
    fun suggestDefaultPinnedPackages(installedApps: List<DockAppInfo>): List<String> {
        val personalApps = installedApps.filterNot { it.isWorkProfile }
        val pool = if (personalApps.isNotEmpty()) personalApps else installedApps
        if (pool.isEmpty()) return emptyList()

        val preferredMatchers = listOf(
            listOf("dialer", "phone", "telecom"),
            listOf("messaging", "messages", "mms", "sms"),
            listOf("chrome", "browser", "firefox", "webview"),
            listOf("youtube", "music", "media", "photos", "gallery"),
            listOf("camera"),
            listOf("settings", "maps", "calendar", "clock", "gmail", "mail")
        )

        val picked = LinkedHashSet<String>()
        for (keywords in preferredMatchers) {
            val match = pool.firstOrNull { app ->
                app.appKey !in picked && keywords.any { kw ->
                    app.packageName.contains(kw, ignoreCase = true) ||
                        app.label.contains(kw, ignoreCase = true)
                }
            }
            if (match != null) {
                picked.add(match.appKey)
            }
        }

        // Fill up to 6 slots with real installed apps if fewer matched
        for (app in pool) {
            if (picked.size >= DEFAULT_DOCK_COUNT) break
            picked.add(app.appKey)
        }

        return picked.toList()
    }

    fun launchApp(app: DockAppInfo): Boolean {
        if (app.isWorkProfile) {
            val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
                ?: return false
            val targetUser = resolveUserHandle(app.userSerialNumber) ?: return false
            val component = resolveLaunchComponent(launcherApps, app, targetUser) ?: return false

            return runCatching {
                launcherApps.startMainActivity(component, targetUser, null, null)
                if (!app.isProfilePaused) {
                    SessionRecentsStore.markAppLaunched(app.appKey)
                }
                true
            }.getOrDefault(false)
        }

        val pm = context.packageManager
        val launchIntent = pm.getLaunchIntentForPackage(app.packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            )
            val launched = runCatching {
                context.startActivity(launchIntent)
                SessionRecentsStore.markAppLaunched(app.appKey)
                true
            }.getOrDefault(false)
            if (launched) return true
        }

        // Fallback via LauncherApps for primary user if PackageManager had no launch intent
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            ?: return false
        val primaryUser = Process.myUserHandle()
        val component = resolveLaunchComponent(launcherApps, app, primaryUser) ?: return false
        return runCatching {
            launcherApps.startMainActivity(component, primaryUser, null, null)
            SessionRecentsStore.markAppLaunched(app.appKey)
            true
        }.getOrDefault(false)
    }

    fun openAppInfo(app: DockAppInfo): Boolean {
        if (app.isWorkProfile) {
            val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
                ?: return false
            val targetUser = resolveUserHandle(app.userSerialNumber) ?: return false
            val component = resolveLaunchComponent(launcherApps, app, targetUser) ?: return false
            return runCatching {
                launcherApps.startAppDetailsActivity(component, targetUser, null, null)
                true
            }.getOrDefault(false)
        }

        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", app.packageName, null)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun resolveUserHandle(userSerialNumber: Long): UserHandle? {
        val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
        val direct = userManager?.getUserForSerialNumber(userSerialNumber)
        if (direct != null) return direct

        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
        return launcherApps?.profiles?.firstOrNull { handle ->
            userManager?.getSerialNumberForUser(handle) == userSerialNumber
        }
    }

    private fun resolveLaunchComponent(
        launcherApps: LauncherApps,
        app: DockAppInfo,
        userHandle: UserHandle
    ): ComponentName? {
        val activities = runCatching {
            launcherApps.getActivityList(app.packageName, userHandle)
        }.getOrDefault(emptyList())

        val preferredClass = app.componentClassName
        if (!preferredClass.isNullOrBlank()) {
            activities.firstOrNull { it.componentName?.className == preferredClass }
                ?.componentName
                ?.let { return it }
            return ComponentName(app.packageName, preferredClass)
        }
        return activities.firstOrNull()?.componentName
    }

    private fun drawableToImageBitmap(drawable: Drawable, sizePx: Int): ImageBitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        return bitmap.asImageBitmap()
    }

    companion object {
        private const val ICON_CACHE_PX = 128
        private const val DEFAULT_DOCK_COUNT = 6
        private const val RECENT_WINDOW_MS = 6L * 60L * 60L * 1000L
        private const val EVENTS_WINDOW_MS = 45L * 60L * 1000L
        private const val XIAOMI_DUAL_APP_USER_ID = 999
    }
}

package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.example.data.DockPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Restores the permanent FlowDock overlay automatically after device reboot
 * when the user has enabled Start After Reboot and Overlay permission is granted.
 */
class DockBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != ACTION_QUICKBOOT_POWERON
        ) {
            return
        }

        val appContext = context.applicationContext
        if (!Settings.canDrawOverlays(appContext)) return

        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                withTimeoutOrNull(8000L) {
                    val repo = DockPreferencesRepository(appContext)
                    val prefs = repo.preferencesFlow.first()
                    if (prefs.startOnBoot && Settings.canDrawOverlays(appContext)) {
                        DockOverlayState.startOverlayService(appContext)
                    }
                }
            } catch (_: Exception) {
                // Gracefully ignore OEM background start restrictions (e.g., HyperOS Autostart off)
            } finally {
                pendingResult.finish()
                scope.cancel()
            }
        }
    }

    companion object {
        private const val ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"
    }
}

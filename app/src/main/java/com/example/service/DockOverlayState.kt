package com.example.service

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object DockOverlayState {
    private val _isOverlayRunning = MutableStateFlow(false)
    val isOverlayRunning: StateFlow<Boolean> = _isOverlayRunning.asStateFlow()

    internal fun setRunning(running: Boolean) {
        _isOverlayRunning.value = running
    }

    fun startOverlayService(context: Context): Boolean {
        if (!Settings.canDrawOverlays(context)) return false
        val intent = Intent(context, DockOverlayService::class.java).apply {
            action = DockOverlayService.ACTION_START_DOCK
        }
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            true
        }.getOrDefault(false)
    }

    fun stopOverlayService(context: Context) {
        runCatching {
            context.stopService(Intent(context, DockOverlayService::class.java))
        }
    }
}

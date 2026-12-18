package com.arfoxcode.notiflogs.service

import com.arfoxcode.notiflogs.util.L
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.arfoxcode.notiflogs.data.AppPrefs
import com.arfoxcode.notiflogs.data.RuntimeLogger

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action.orEmpty()
        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_USER_PRESENT,
            ACTION_RESTART_WATCHDOG,
            ACTION_HEALTH_CHECK,
            ACTION_QUICKBOOT -> {
                val prefs = AppPrefs(context)
                if (action == ACTION_HEALTH_CHECK) {
                    prefs.lastHeartbeatAt = System.currentTimeMillis()
                    // Proses bisa mati segera setelah receiver selesai; jangan tunggu flush terjadwal.
                    prefs.flushStatus()
                }
                WatchdogService.scheduleHealthCheck(context)
                runCatching { WatchdogService.start(context) }
                    .onSuccess { RuntimeLogger.i(context, TAG, L.t("Watchdog dimulai dari broadcast: $action", "Watchdog started from broadcast: $action")) }
                    .onFailure { RuntimeLogger.e(context, TAG, L.t("Gagal mulai watchdog dari broadcast: $action", "Failed to start watchdog from broadcast: $action"), it) }
            }
            else -> Unit
        }
    }

    companion object {
        const val ACTION_RESTART_WATCHDOG = "com.arfoxcode.notiflogs.RESTART_WATCHDOG"
        const val ACTION_HEALTH_CHECK = "com.arfoxcode.notiflogs.HEALTH_CHECK"
        const val ACTION_QUICKBOOT = "android.intent.action.QUICKBOOT_POWERON"
        private const val TAG = "BootReceiver"
    }
}

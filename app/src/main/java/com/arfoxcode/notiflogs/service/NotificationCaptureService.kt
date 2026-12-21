package com.arfoxcode.notiflogs.service

import com.arfoxcode.notiflogs.util.CaptureStats
import android.content.Context
import android.app.ActivityManager
import com.arfoxcode.notiflogs.util.Bg
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.arfoxcode.notiflogs.data.AppPrefs
import com.arfoxcode.notiflogs.data.NotificationRepository
import com.arfoxcode.notiflogs.data.RuntimeLogger
import com.arfoxcode.notiflogs.util.L

class NotificationCaptureService : NotificationListenerService() {
    private val repo by lazy { NotificationRepository(this) }
    private val prefs by lazy { AppPrefs(this) }

    override fun onCreate() {
        super.onCreate()
        RuntimeLogger.i(this, TAG, L.t("NotificationCaptureService dibuat", "NotificationCaptureService created"))
        WatchdogService.scheduleHealthCheck(this)
        runCatching { WatchdogService.start(this) }
            .onFailure { RuntimeLogger.e(this, TAG, L.t("Gagal mulai watchdog dari listener", "Failed to start watchdog from listener"), it) }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeInstance = this
        prefs.lastListenerConnectedAt = System.currentTimeMillis()
        WatchdogService.scheduleHealthCheck(this)
        RuntimeLogger.i(this, TAG, L.t("Notification listener tersambung", "Notification listener connected"))
        // Sync notifikasi aktif bisa banyak; kerjakan di thread database, bukan di main thread.
        Bg.run {
            runCatching {
                var inserted = 0
                var scanned = 0
                activeNotifications?.forEach { sbn ->
                    scanned++
                    if (repo.saveFromStatusBarNotification(sbn)) inserted++
                }
                RuntimeLogger.i(this, TAG, L.t("Sync active notifications selesai: $inserted/$scanned tersimpan", "Active notification sync finished: $inserted/$scanned saved"))
            }.onFailure { RuntimeLogger.e(this, TAG, L.t("Gagal sync active notifications", "Failed to sync active notifications"), it) }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        releaseIfActive()
        prefs.lastListenerDisconnectedAt = System.currentTimeMillis()
        WatchdogService.scheduleHealthCheck(this, 60_000L)
        RuntimeLogger.w(this, TAG, L.t("Notification listener terputus; coba rebind saat sistem mengizinkan", "Notification listener disconnected; will rebind when system allows"))
        NotificationListenerService.requestRebind(android.content.ComponentName(this, NotificationCaptureService::class.java))
    }

    private fun releaseIfActive() {
        if (activeInstance === this) activeInstance = null
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        // Callback ini berjalan di main thread; parsing + cek duplikat + insert dipindah ke thread database.
        CaptureStats.noteReceived()
        Bg.run {
            runCatching {
                val inserted = repo.saveFromStatusBarNotification(sbn)
                if (inserted) CaptureStats.noteSaved()
                if (inserted) RuntimeLogger.i(this, TAG, L.t("Notif dicatat dari ${sbn.packageName}", "Notification recorded from ${sbn.packageName}"))
            }.onFailure { RuntimeLogger.e(this, TAG, L.t("Gagal mencatat notification dari ${sbn.packageName}", "Failed to record notification from ${sbn.packageName}"), it) }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (prefs.debugLogging) RuntimeLogger.i(this, TAG, L.t("Notif dihapus dari ${sbn.packageName}", "Notification removed from ${sbn.packageName}"))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        WatchdogService.scheduleHealthCheck(this)
        return START_STICKY
    }

    override fun onDestroy() {
        // Service bisa dihancurkan tanpa melewati onListenerDisconnected().
        releaseIfActive()
        prefs.flushStatus()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "NotifCapture"

        // Keadaan koneksi listener saat ini (bukan waktu terakhir connect).
        // Dibaca WatchdogService, ditulis hanya oleh service ini.
        // Instance yang saat ini tersambung. Dilacak per instance (bukan Boolean) agar onDestroy() instance lama
        // tidak menimpa status instance baru yang sudah tersambung.
        @Volatile private var activeInstance: NotificationCaptureService? = null

        fun isListenerConnected(): Boolean = activeInstance != null

        /**
         * True bila sistem saat ini memegang ikatan (bind) ke service ini. Dibaca dari ActivityManager sehingga
         * TIDAK bergantung pada callback onListenerConnected. Untuk service milik sendiri, getRunningServices
         * masih berfungsi walau deprecated sejak API 26.
         */
        @Suppress("DEPRECATION")
        fun isBoundBySystem(context: Context): Boolean = runCatching {
            val manager = context.getSystemService(ActivityManager::class.java)
            manager.getRunningServices(Int.MAX_VALUE).any {
                it.service.className == NotificationCaptureService::class.java.name && it.clientCount > 0
            }
        }.getOrDefault(false)

        /** Dua sumber kebenaran: callback ATAU ikatan sistem. Cukup salah satu agar tidak memberi alarm palsu. */
        fun isEffectivelyConnected(context: Context): Boolean = isListenerConnected() || isBoundBySystem(context)
    }
}

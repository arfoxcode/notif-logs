package com.arfoxcode.notiflogs.ui

import com.arfoxcode.notiflogs.service.NotificationCaptureService
import com.arfoxcode.notiflogs.util.*
import com.arfoxcode.notiflogs.R
import android.text.TextUtils
import com.arfoxcode.notiflogs.util.Bg
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.PowerManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.arfoxcode.notiflogs.data.AppPrefs
import com.arfoxcode.notiflogs.data.DiagnosticInfo
import com.arfoxcode.notiflogs.data.NotificationRepository
import com.arfoxcode.notiflogs.service.WatchdogService
import com.arfoxcode.notiflogs.util.AppColors
import com.arfoxcode.notiflogs.util.L
import com.arfoxcode.notiflogs.util.TimeText
import com.arfoxcode.notiflogs.util.bold
import com.arfoxcode.notiflogs.util.cardBackground
import com.arfoxcode.notiflogs.util.chip
import com.arfoxcode.notiflogs.util.dp
import com.arfoxcode.notiflogs.util.pillButton
import com.arfoxcode.notiflogs.util.titleRow

class DiagnosticsActivity : Activity() {
    private lateinit var repo: NotificationRepository
    private lateinit var prefs: AppPrefs
    private lateinit var root: LinearLayout
    private var lastDarkMode: Boolean = false
    private val infoLoader = Bg.Loader<DiagnosticInfo>(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repo = NotificationRepository(this)
        prefs = AppPrefs(this)
        lastDarkMode = applyAppTheme(prefs)
        buildUi()
        render()
    }

    override fun onResume() {
        super.onResume()
        if (prefs.isDarkEffective(this) != lastDarkMode) recreate()
    }

    private fun buildUi() {
        val scroll = ScrollView(this).apply { setBackgroundColor(AppColors.bg) }
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(18), dp(16), dp(24))
        }
        scroll.addView(root)
        setContentView(scroll)
    }

    private fun diagnosticsHeader(): LinearLayout = screenHeader(
        title = "Diagnostics",
        subtitle = L.t("Listener, baterai, watchdog, dan riwayat capture", "Listener, battery, watchdog, and capture history"),
        infoTitle = "Diagnostics",
        infoMessage = L.t("Memeriksa listener, battery, watchdog, heartbeat, riwayat capture, dan konfigurasi aktif.", "Checks listener, battery, watchdog, heartbeat, capture history, and active configuration."),
        onBack = { finish() },
        trailing = iconButton(R.drawable.ic_refresh, AppColors.accentDark, AppColors.chipAccent, 40, false) { render() }
    )

    /** Kesehatan pencatatan. Hanya memakai data di memori, jadi tampil segera walau thread database macet. */
    private fun healthSection(): LinearLayout {
        val bg = Bg.health()
        val noneText = "-"
        val dbThread = if (bg.runningForMs > 0L) L.t("sibuk ${bg.runningForMs / 1000} dtk", "busy ${bg.runningForMs / 1000}s") else L.t("siaga", "idle")
        val lastErr = Bg.health().lastError ?: CaptureStats.lastLogError ?: noneText
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(titleRow(
                L.t("Kesehatan pencatatan", "Capture health"),
                L.t("Kesehatan pencatatan", "Capture health"),
                L.t("Data langsung dari memori sejak proses aplikasi dimulai. Bila \"diterima\" naik tetapi \"tersimpan\" tidak, notifikasi masuk tetapi dilewati. Bila keduanya tidak naik, listener tidak menerima notifikasi.", "Live data from memory since the app process started. If \"received\" grows but \"saved\" does not, notifications arrive but are skipped. If neither grows, the listener is not receiving notifications.")
            ), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8); bottomMargin = dp(10) })
            addView(detailCard(listOf(
                L.t("Proses dimulai", "Process started") to TimeText.full(CaptureStats.processStartedAt()),
                L.t("Diterima listener", "Received by listener") to "${CaptureStats.received}",
                L.t("Terakhir diterima", "Last received") to TimeText.full(CaptureStats.lastReceivedAt),
                L.t("Tersimpan", "Saved") to "${CaptureStats.saved}",
                L.t("Thread database", "Database thread") to "$dbThread · ${L.t("antrean", "queue")} ${bg.queued} · ${L.t("selesai", "done")} ${bg.completed}",
                L.t("Thread database macet terakhir", "Last database thread stall") to TimeText.full(prefs.lastBgStallAt),
                L.t("Error database terakhir", "Last database error") to lastErr,
                L.t("Pabrikan perangkat", "Device manufacturer") to android.os.Build.MANUFACTURER
            )), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        }
    }

    private fun render() {
        // Tampilkan bagian yang tidak butuh database dulu, supaya layar ini berguna walau thread database macet.
        root.removeAllViews()
        root.addView(diagnosticsHeader(), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) })
        root.addView(healthSection())
        root.addView(bodyText(L.t("Memuat data diagnostik…", "Loading diagnostic data…")))
        val listenerEnabled = WatchdogService.isNotificationAccessEnabled(this)
        val batteryExempt = isIgnoringBatteryOptimizations()
        infoLoader.load({ repo.getDiagnosticInfo(listenerEnabled, batteryExempt) }) { showInfo(it) }
    }

    private fun showInfo(info: DiagnosticInfo) {
        root.removeAllViews()

        root.addView(diagnosticsHeader(), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) })

        root.addView(statusCard(info), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        root.addView(healthSection())
        root.addView(titleRow(
            L.t("Riwayat capture", "Capture history"),
            L.t("Riwayat capture", "Capture history"),
            L.t("Waktu terakhir listener menangkap, menyimpan, atau melewati notifikasi serta event watchdog lain.", "Last time the listener captured, saved, skipped notifications, and other watchdog events.")
        ), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        root.addView(detailCard(listOf(
            L.t("Capture terakhir", "Last capture") to TimeText.full(info.lastCaptureAt),
            L.t("Data tersimpan terakhir", "Last saved") to TimeText.full(info.lastSavedAt),
            L.t("Skip terakhir", "Last skip") to TimeText.full(info.lastSkipAt),
            L.t("Alasan skip terakhir", "Last skip reason") to info.lastSkipReason,
            "Listener connected" to TimeText.full(info.lastListenerConnectedAt),
            "Listener disconnected" to TimeText.full(info.lastListenerDisconnectedAt),
            L.t("Callback tersambung", "Callback connected") to L.t(if (NotificationCaptureService.isListenerConnected()) "Ya" else "Tidak", if (NotificationCaptureService.isListenerConnected()) "Yes" else "No"),
            L.t("Terikat oleh sistem", "Bound by system") to L.t(if (NotificationCaptureService.isBoundBySystem(this)) "Ya" else "Tidak", if (NotificationCaptureService.isBoundBySystem(this)) "Yes" else "No"),
            L.t("Percobaan self-heal berturut-turut", "Consecutive self-heal attempts") to WatchdogService.selfHealAttempts().toString(),
            L.t("Toggle komponen terakhir", "Last component toggle") to TimeText.full(prefs.lastComponentToggleAt),
            "Watchdog start" to TimeText.full(info.lastWatchdogStartAt),
            "Watchdog tick" to TimeText.full(info.lastWatchdogTickAt),
            L.t("Heartbeat terakhir", "Last heartbeat") to TimeText.full(info.lastHeartbeatAt),
            L.t("Self-heal terakhir", "Last self-heal") to TimeText.full(info.lastSelfHealAt),
            L.t("Gagal start service", "Service start failure") to TimeText.full(info.lastServiceStartFailureAt),
            L.t("Alasan gagal start", "Failure reason") to info.lastServiceStartFailureReason
        )), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        root.addView(titleRow(
            L.t("Konfigurasi aktif", "Active configuration"),
            L.t("Konfigurasi aktif", "Active configuration"),
            L.t("Pengaturan yang sedang berjalan dan memengaruhi cara aplikasi menangkap notifikasi.", "Current settings that affect how the app records notifications.")
        ), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        root.addView(detailCard(listOf(
            "Dedup mode" to info.dedupMode,
            "Dedup window" to L.t("${info.dedupWindowMs / 1000L} detik", "${info.dedupWindowMs / 1000L} seconds"),
            "Ignore group summary" to L.yesNo(info.ignoreGroupSummary),
            "Parse MessagingStyle" to L.yesNo(info.parseMessagingStyle),
            "Capture ongoing" to L.yesNo(info.captureOngoing),
            "Keep-alive heartbeat" to L.yesNo(info.keepAliveEnabled),
            L.t("Self-heal agresif", "Aggressive self-heal") to L.yesNo(info.aggressiveSelfHeal),
            "Debug logging" to L.yesNo(info.debugLogging),
            L.t("Tema", "Theme") to prefs.themeLabel(),
            "Retention" to L.t("${info.retentionDays} hari", "${info.retentionDays} days")
        )), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(secondaryButton(L.t("Pengaturan", "Settings"), R.drawable.ic_settings) {
            startActivity(Intent(this, SettingsActivity::class.java))
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6) })
        actions.addView(secondaryButton("Runtime logs", R.drawable.ic_description) {
            startActivity(Intent(this, LogsActivity::class.java))
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(6) })
        root.addView(actions)
        root.addView(
            secondaryButton(L.t("Autostart dan baterai pabrikan", "Autostart and manufacturer battery settings"), R.drawable.ic_battery_charging_full) { OemSettings.open(this) },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) }
        )
    }

    private fun statusCard(info: DiagnosticInfo): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            cardBackground(this@DiagnosticsActivity)
        }
        card.addView(titleRow(L.t("Status utama", "Main status"), L.t("Status utama", "Main status"), L.t("Ringkasan cepat kondisi listener, battery, dan total data.", "Quick summary of listener, battery, and total data.")), LinearLayout.LayoutParams(-1, -2))
        val chipRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(8), 0, dp(10)) }
        chipRow.addView(chip(if (info.listenerEnabled) L.t("Listener aktif", "Listener on") else L.t("Listener mati", "Listener off"), if (info.listenerEnabled) AppColors.chipGreen else AppColors.chipRed, if (info.listenerEnabled) AppColors.green else AppColors.red))
        chipRow.addView(chip(if (info.batteryExempt) L.t("Battery aman", "Battery safe") else L.t("Battery belum aman", "Battery not safe"), if (info.batteryExempt) AppColors.chipBlue else AppColors.chipOrange, if (info.batteryExempt) AppColors.brandDark else AppColors.orange), LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(8) })
        card.addView(chipRow)
        card.addView(TextView(this).apply {
            text = L.t("Total: ${info.totalNotifications} notif · ${info.totalThreads} thread · ${info.totalApps} aplikasi", "Total: ${info.totalNotifications} notif · ${info.totalThreads} threads · ${info.totalApps} apps")
            textSize = 14f
            setTextColor(AppColors.textSecondary)
        })
        return card
    }

    private fun detailCard(items: List<Pair<String, String>>): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(10))
            cardBackground(this@DiagnosticsActivity)
        }
        items.forEach { (label, value) ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(6), 0, dp(6)) }
            row.addView(TextView(this).apply {
                text = label
                textSize = 13f
                setTextColor(AppColors.textSecondary)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(TextView(this).apply {
                text = value
                textSize = 13f
                setTextColor(AppColors.textPrimary)
                bold()
            }, LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(row)
        }
        return card
    }

    private fun isIgnoringBatteryOptimizations(): Boolean {
        val pm = getSystemService(PowerManager::class.java)
        return pm.isIgnoringBatteryOptimizations(packageName)
    }
}

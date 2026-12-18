package com.arfoxcode.notiflogs.ui

import com.arfoxcode.notiflogs.service.NotificationCaptureService
import android.widget.Toast
import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.arfoxcode.notiflogs.R
import com.arfoxcode.notiflogs.data.AppPrefs
import com.arfoxcode.notiflogs.data.DashboardStats
import com.arfoxcode.notiflogs.data.NotificationRepository
import com.arfoxcode.notiflogs.data.ThreadSummary
import com.arfoxcode.notiflogs.service.WatchdogService
import com.arfoxcode.notiflogs.util.*

class MainActivity : Activity() {
    private lateinit var repo: NotificationRepository
    private lateinit var prefs: AppPrefs
    private lateinit var statusHeadline: TextView
    private lateinit var statusText: TextView
    private lateinit var permissionChipWrap: LinearLayout
    private lateinit var statsWrap: LinearLayout
    private lateinit var listContainer: LinearLayout
    private lateinit var searchBox: EditText
    private var lastDarkMode: Boolean = false
    private val threadsLoader = Bg.Loader<List<ThreadSummary>>(this)
    private val statsLoader = Bg.Loader<DashboardStats>(this)
    private val searchDebounce = Bg.Debounce(250L) { renderThreads() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repo = NotificationRepository(this)
        prefs = AppPrefs(this)
        lastDarkMode = applyAppTheme(prefs)
        WatchdogService.start(this)
        requestPostNotificationPermission()
        buildUi()
    }

    override fun onDestroy() {
        searchDebounce.cancel()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        if (prefs.isDarkEffective(this) != lastDarkMode) {
            recreate()
            return
        }
        WatchdogService.scheduleHealthCheck(this)
        refreshStatus()
        renderThreads()
    }

    private fun buildUi() {
        val frame = FrameLayout(this).apply { setBackgroundColor(AppColors.bg) }
        val rootScroll = ScrollView(this).apply {
            setBackgroundColor(AppColors.bg)
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, 0, 0, dp(104))
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(24))
        }
        rootScroll.addView(root)
        frame.addView(rootScroll, FrameLayout.LayoutParams(-1, -1))

        root.addView(heroCard(), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) })

        statsWrap = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        root.addView(statsWrap, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(20) })

        root.addView(
            titleRow(
                title = L.t("Aksi cepat", "Quick actions"),
                infoTitle = L.t("Aksi cepat", "Quick actions"),
                infoMessage = L.t(
                    "Listener membuka pengaturan akses notifikasi. Baterai meminta pengecualian optimasi baterai. Self-heal memaksa pemeriksaan layanan. Bersihkan menghapus data kembar sesuai mode dedup.",
                    "Listener opens notification access settings. Battery asks for battery optimization exemption. Self-heal forces a health check. Clean removes duplicate data using the active dedup mode."
                )
            ),
            LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
        )
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun addTile(res: Int, label: String, first: Boolean, click: () -> Unit) {
            actions.addView(actionTile(res, label, click), LinearLayout.LayoutParams(0, -2, 1f).apply { if (!first) leftMargin = dp(8) })
        }
        addTile(R.drawable.ic_notifications_active, L.t("Izin listener", "Listener"), true) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        addTile(R.drawable.ic_battery_charging_full, L.t("Baterai", "Battery"), false) { requestBatteryExemption() }
        addTile(R.drawable.ic_healing, "Self-heal", false) {
            WatchdogService.forceHealthCheck(this)
            Toast.makeText(this, L.t("Self-heal dijalankan. Status diperbarui sebentar lagi.", "Self-heal started. Status will refresh shortly."), Toast.LENGTH_SHORT).show()
            refreshStatus()
        }
        addTile(R.drawable.ic_cleaning_services, L.t("Bersihkan", "Clean"), false) { confirmCleanupDuplicates() }
        root.addView(actions, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(20) })

        val field = searchField(L.t("Cari judul, aplikasi, atau isi notifikasi", "Search title, app, or notification text")) {
            searchDebounce.trigger()
        }
        searchBox = field.edit
        root.addView(field.view, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(20) })

        root.addView(
            titleRow(
                title = L.t("Percakapan terbaru", "Recent threads"),
                infoTitle = L.t("Daftar thread", "Thread list"),
                infoMessage = L.t(
                    "Setiap kartu mewakili grup notifikasi berdasarkan aplikasi dan judul. Ketuk kartu untuk membuka detail.",
                    "Each card represents a notification group by app and title. Tap a card to open details."
                )
            ),
            LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
        )
        listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(listContainer)

        frame.addView(floatingMenu(), FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply {
            leftMargin = dp(12)
            rightMargin = dp(12)
            bottomMargin = dp(12)
        })

        setContentView(frame)
    }

    private fun heroCard(): LinearLayout {
        val onHero = Color.argb(56, 255, 255, 255)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = heroBg(dp(28).toFloat())
            elevation = dp(3).toFloat()
        }

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(
            iconBadge(R.drawable.ic_notifications, Color.WHITE, onHero, 48, 26, 16),
            LinearLayout.LayoutParams(dp(48), dp(48)).apply { rightMargin = dp(12) }
        )
        val titles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titles.addView(TextView(this).apply {
            text = "Notif Logs"
            textSize = 24f
            setTextColor(Color.WHITE)
            bold()
        })
        titles.addView(TextView(this).apply {
            text = L.t("Catatan notifikasi lokal yang rapi", "Tidy local notification log")
            textSize = 12.5f
            setTextColor(Color.argb(225, 255, 255, 255))
        })
        top.addView(titles, LinearLayout.LayoutParams(0, -2, 1f))
        val themeIcon = if (AppColors.darkMode) R.drawable.ic_light_mode else R.drawable.ic_dark_mode
        top.addView(
            iconButton(themeIcon, Color.WHITE, onHero, 40, false) {
                prefs.themeMode = if (AppColors.darkMode) AppPrefs.THEME_LIGHT else AppPrefs.THEME_DARK
                recreate()
            },
            LinearLayout.LayoutParams(dp(40), dp(40)).apply { leftMargin = dp(8) }
        )
        top.addView(
            iconButton(R.drawable.ic_info, Color.WHITE, onHero, 40, false) {
                startActivity(Intent(this@MainActivity, AboutActivity::class.java))
            },
            LinearLayout.LayoutParams(dp(40), dp(40)).apply { leftMargin = dp(8) }
        )
        card.addView(top)

        statusHeadline = TextView(this).apply {
            textSize = 20f
            setTextColor(Color.WHITE)
            bold()
        }
        card.addView(statusHeadline, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18) })
        statusText = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.argb(225, 255, 255, 255))
            setPadding(0, dp(2), 0, dp(12))
        }
        card.addView(statusText)
        permissionChipWrap = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        card.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(permissionChipWrap)
        })
        return card
    }

    private fun floatingMenu(): LinearLayout {
        val menu = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(6), dp(6), dp(6), dp(6))
            background = roundedBg(AppColors.navBg, dp(26).toFloat(), AppColors.border, dp(1))
            elevation = dp(8).toFloat()
        }
        fun add(label: String, res: Int, active: Boolean, first: Boolean, click: () -> Unit) {
            menu.addView(navItem(label, res, active, click), LinearLayout.LayoutParams(0, dp(58), 1f).apply { if (!first) leftMargin = dp(2) })
        }
        add(L.t("Beranda", "Home"), R.drawable.ic_home, true, true) { refreshStatus(); renderThreads() }
        add(L.t("Aturan", "Rules"), R.drawable.ic_rule, false, false) { startActivity(Intent(this, RulesActivity::class.java)) }
        add("Logs", R.drawable.ic_description, false, false) { startActivity(Intent(this, LogsActivity::class.java)) }
        add(L.t("Diagnosa", "Diag"), R.drawable.ic_monitor_heart, false, false) { startActivity(Intent(this, DiagnosticsActivity::class.java)) }
        add(L.t("Setelan", "Settings"), R.drawable.ic_settings, false, false) { startActivity(Intent(this, SettingsActivity::class.java)) }
        return menu
    }

    private fun navItem(label: String, iconRes: Int, active: Boolean, click: () -> Unit): LinearLayout {
        val tint = if (active) AppColors.accentText else AppColors.textSecondary
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            background = rippleBg(if (active) AppColors.navItemBg else Color.TRANSPARENT, dp(20).toFloat())
            addView(icon(iconRes, tint, 22), LinearLayout.LayoutParams(dp(22), dp(22)))
            addView(TextView(context).apply {
                text = label
                textSize = 10.5f
                gravity = Gravity.CENTER
                maxLines = 1
                setTextColor(tint)
                if (active) bold()
            }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(2) })
            setOnClickListener { click() }
        }
    }

    private fun refreshStatus(recheck: Boolean = true) {
        val nls = WatchdogService.isNotificationAccessEnabled(this)
        val battery = isIgnoringBatteryOptimizations()
        val now = System.currentTimeMillis()
        val heartbeatFresh = prefs.lastHeartbeatAt > 0L && now - prefs.lastHeartbeatAt < 15L * 60L * 1000L
        val connected = NotificationCaptureService.isEffectivelyConnected(this)
        val ready = nls && connected && battery && heartbeatFresh
        statusHeadline.text = when {
            !nls -> L.t("Listener belum aktif", "Listener is off")
            !connected -> L.t("Listener belum tersambung", "Listener not connected")
            ready -> L.t("Semua siap", "All set")
            else -> L.t("Perlu perhatian", "Needs attention")
        }
        statusText.text = when {
            !nls -> L.t("Aktifkan akses notifikasi agar pencatatan berjalan", "Enable notification access so logging can run")
            !connected -> L.t(
                "Akses sudah diberikan tetapi belum tersambung. Coba ketuk Self-heal, atau matikan lalu nyalakan lagi akses notifikasi.",
                "Access is granted but the listener is not connected. Try tapping Self-heal, or turn notification access off and on again."
            )
            ready -> L.t("Listener tersambung · Baterai aman · Heartbeat OK", "Listener connected · Battery safe · Heartbeat OK")
            battery -> L.t("Listener tersambung · Baterai aman · Heartbeat perlu dicek", "Listener connected · Battery safe · Heartbeat needs checking")
            else -> L.t("Listener tersambung · Baterai masih rawan", "Listener connected · Battery still risky")
        }
        permissionChipWrap.removeAllViews()
        permissionChipWrap.addView(
            when {
                !nls -> chip(L.t("Listener mati", "Listener off"), AppColors.surface, AppColors.red, R.drawable.ic_error)
                !connected -> chip(L.t("Belum tersambung", "Not connected"), AppColors.surface, AppColors.orange, R.drawable.ic_warning)
                else -> chip(L.t("Listener aktif", "Listener on"), AppColors.surface, AppColors.green, R.drawable.ic_check_circle)
            }
        )
        permissionChipWrap.addView(
            if (battery) chip(L.t("Baterai aman", "Battery safe"), AppColors.surface, AppColors.green, R.drawable.ic_check_circle)
            else chip(L.t("Baterai rawan", "Battery risky"), AppColors.surface, AppColors.orange, R.drawable.ic_warning),
            LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(8) }
        )
        permissionChipWrap.addView(
            if (heartbeatFresh) chip("Heartbeat OK", AppColors.surface, AppColors.green, R.drawable.ic_check_circle)
            else chip("Heartbeat stale", AppColors.surface, AppColors.orange, R.drawable.ic_warning),
            LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(8) }
        )

        // Tepat setelah aplikasi dibuka, listener bisa butuh beberapa detik untuk tersambung; cek ulang satu kali.
        if (recheck && nls && !connected) {
            statusText.postDelayed({ refreshStatus(recheck = false) }, 3000L)
        }

        statsLoader.load({ repo.getDashboardStats() }) { showStats(it) }
    }

    private fun showStats(stats: DashboardStats) {
        statsWrap.removeAllViews()
        statsWrap.addView(statCard(stats.totalNotifications.toString(), L.t("Total notif", "Total notif"), R.drawable.ic_notifications), LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(5) })
        statsWrap.addView(statCard(stats.totalThreads.toString(), L.t("Thread", "Threads"), R.drawable.ic_forum), LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(5); rightMargin = dp(5) })
        statsWrap.addView(statCard(stats.totalApps.toString(), L.t("Aplikasi", "Apps"), R.drawable.ic_apps), LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(5) })
    }

    private fun renderThreads() {
        if (!::listContainer.isInitialized) return
        val query = searchBox.text?.toString().orEmpty()
        val appContext = applicationContext
        threadsLoader.load({
            val threads = repo.getThreads(query)
            threads.forEach { AppIcons.preload(appContext, it.packageName) }
            threads
        }) { showThreads(it) }
    }

    private fun showThreads(threads: List<ThreadSummary>) {
        listContainer.removeAllViews()
        if (threads.isEmpty()) {
            listContainer.addView(emptyState(L.t("Belum ada notifikasi tercatat.", "No notifications recorded yet.")))
            return
        }
        threads.forEach { thread ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(14), dp(14), dp(14))
                cardBackground(this@MainActivity)
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    startActivity(Intent(this@MainActivity, ChatActivity::class.java).apply {
                        putExtra(ChatActivity.EXTRA_PACKAGE, thread.packageName)
                        putExtra(ChatActivity.EXTRA_TITLE, thread.title)
                        putExtra(ChatActivity.EXTRA_APP, thread.appName)
                    })
                }
            }
            card.addView(
                AppIcons.avatar(this, thread.packageName, thread.appName, 48),
                LinearLayout.LayoutParams(dp(48), dp(48)).apply { rightMargin = dp(12) }
            )

            val center = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            center.addView(TextView(this).apply {
                text = thread.title.ifBlank { L.untitled() }
                textSize = 16f
                setTextColor(AppColors.textPrimary)
                bold()
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            center.addView(TextView(this).apply {
                text = "${thread.appName.ifBlank { thread.packageName }} · ${TimeText.short(thread.lastTime)}"
                textSize = 12.5f
                setTextColor(AppColors.accentDark)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(2), 0, dp(4))
            })
            center.addView(TextView(this).apply {
                text = if (prefs.hidePreview) L.hiddenPreview() else thread.lastText.ifBlank { L.noText() }
                textSize = 13f
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(AppColors.textMuted)
            })
            card.addView(center, LinearLayout.LayoutParams(0, -2, 1f))

            card.addView(
                chip(thread.count.toString(), AppColors.chipAccent, AppColors.accentText),
                LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(10) }
            )
            listContainer.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        }
    }

    private fun confirmCleanupDuplicates() {
        AlertDialog.Builder(this)
            .setTitle(L.t("Bersihkan duplikat?", "Clean duplicates?"))
            .setMessage(L.t("Aplikasi akan membersihkan duplikat sesuai mode dedup aktif: ${prefs.dedupModeLabel()}.", "The app will clean duplicates using the active dedup mode: ${prefs.dedupModeLabel()}."))
            .setPositiveButton(L.t("Bersihkan", "Clean")) { _, _ ->
                Bg.once(this, { repo.cleanupDuplicateNotifications() }) { deleted ->
                    refreshStatus()
                    renderThreads()
                    AlertDialog.Builder(this)
                        .setTitle(L.t("Selesai", "Done"))
                        .setMessage(L.t("$deleted data duplikat dihapus.", "$deleted duplicate records deleted."))
                        .setPositiveButton("OK", null)
                        .show()
                }
            }
            .setNegativeButton(L.t("Batal", "Cancel"), null)
            .show()
    }

    private fun requestPostNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 27)
        }
    }

    private fun requestBatteryExemption() {
        if (isIgnoringBatteryOptimizations()) return
        runCatching { startActivity(WatchdogService.batteryOptimizationIntent(this)) }
            .onFailure {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:$packageName")
                })
            }
    }

    private fun isIgnoringBatteryOptimizations(): Boolean {
        val pm = getSystemService(PowerManager::class.java)
        return pm.isIgnoringBatteryOptimizations(packageName)
    }
}

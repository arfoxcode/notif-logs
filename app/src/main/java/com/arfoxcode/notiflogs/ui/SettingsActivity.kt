package com.arfoxcode.notiflogs.ui

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import com.arfoxcode.notiflogs.R
import com.arfoxcode.notiflogs.data.AppPrefs
import com.arfoxcode.notiflogs.util.*

class SettingsActivity : Activity() {
    private lateinit var prefs: AppPrefs
    private lateinit var root: LinearLayout
    private var lastDarkMode: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
        val scroll = ScrollView(this).apply {
            setBackgroundColor(AppColors.bg)
            isVerticalScrollBarEnabled = false
        }
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(24))
        }
        scroll.addView(root)
        setContentView(scroll)
    }

    private fun render() {
        root.removeAllViews()
        root.addView(
            screenHeader(
                title = L.t("Pengaturan", "Settings"),
                subtitle = L.t("Capture, dedup, tampilan, dan privasi", "Capture, dedup, appearance, and privacy"),
                infoTitle = L.t("Pengaturan", "Settings"),
                infoMessage = L.t(
                    "Atur perilaku capture, dedup, ketahanan layanan, tampilan, privasi, dan retensi data.",
                    "Configure capture behavior, dedup, service resilience, appearance, privacy, and data retention."
                ),
                onBack = { finish() }
            ),
            LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
        )

        section(L.t("Akurasi capture", "Capture accuracy"), L.t("Pengaturan untuk meningkatkan kualitas data notifikasi yang dicatat.", "Settings for improving recorded notification quality."), R.drawable.ic_tune)
        root.addView(settingCard("Abaikan group summary", "Ignore group summary", "Mengurangi notifikasi dobel dari aplikasi chat yang mengirim summary dan detail sekaligus.", "Reduces duplicate notifications from chat apps that send both summary and detail notifications.", prefs.ignoreGroupSummary) {
            prefs.ignoreGroupSummary = !prefs.ignoreGroupSummary; render()
        })
        root.addView(settingCard("Parse MessagingStyle", "Parse MessagingStyle", "Mengambil isi pesan dari format notifikasi chat modern seperti WhatsApp dan Telegram.", "Reads message content from modern chat notification formats such as WhatsApp and Telegram.", prefs.parseMessagingStyle) {
            prefs.parseMessagingStyle = !prefs.parseMessagingStyle; render()
        })
        root.addView(settingCard("Catat ongoing notification", "Capture ongoing notifications", "Untuk musik, download, VPN, upload, dan progress. Biasanya lebih ramai daripada notif biasa.", "For music, downloads, VPN, uploads, and progress notifications. Usually noisier than regular notifications.", prefs.captureOngoing) {
            prefs.captureOngoing = !prefs.captureOngoing; render()
        })

        section(L.t("Dedup", "Dedup"), L.t("Pengaturan untuk mencegah notifikasi kembar dicatat berulang kali.", "Settings for preventing duplicate notification records."), R.drawable.ic_filter_list)
        root.addView(modeCard())
        root.addView(windowCard())

        section(L.t("Ketahanan layanan", "Service resilience"), L.t("Pengaturan untuk menjaga watchdog dan listener tetap pulih saat perangkat agresif membunuh proses.", "Settings to help watchdog and listener recover when the device aggressively kills processes."), R.drawable.ic_shield)
        root.addView(settingCard("Keep-alive heartbeat", "Keep-alive heartbeat", "Menjadwalkan pemeriksaan berkala lewat AlarmManager agar watchdog punya kesempatan bangun lagi.", "Schedules periodic checks through AlarmManager so the watchdog gets a chance to wake again.", prefs.keepAliveEnabled) {
            prefs.keepAliveEnabled = !prefs.keepAliveEnabled; render()
        })
        root.addView(settingCard("Self-heal agresif", "Aggressive self-heal", "Saat listener terlihat stale, aplikasi akan mencoba requestRebind otomatis.", "When the listener looks stale, the app will try requestRebind automatically.", prefs.aggressiveSelfHeal) {
            prefs.aggressiveSelfHeal = !prefs.aggressiveSelfHeal; render()
        })

        section(L.t("Tampilan", "Appearance"), L.t("Atur tema warna aplikasi.", "Configure the app color theme."), R.drawable.ic_brightness_auto)
        root.addView(themeCard())

        section(L.t("Privasi & log", "Privacy & logs"), L.t("Atur visibilitas isi notifikasi dan seberapa banyak log internal disimpan.", "Configure notification preview visibility and internal logging."), R.drawable.ic_lock)
        root.addView(settingCard("Sembunyikan preview", "Hide preview", "Menyamarkan isi notifikasi di daftar utama. Detail thread tetap bisa dibuka.", "Hides notification content in the main list. Thread details can still be opened.", prefs.hidePreview) {
            prefs.hidePreview = !prefs.hidePreview; render()
        })
        root.addView(settingCard("Debug logging", "Debug logging", "Menyimpan log INFO lebih banyak. Berguna untuk troubleshooting, tetapi database log lebih cepat penuh.", "Stores more INFO logs. Useful for troubleshooting but fills log storage faster.", prefs.debugLogging) {
            prefs.debugLogging = !prefs.debugLogging; render()
        })

        section(L.t("Retensi data", "Data retention"), L.t("Menentukan berapa lama data notifikasi disimpan sebelum dipangkas otomatis.", "Defines how long notification data is kept before automatic pruning."), R.drawable.ic_history)
        root.addView(retentionCard())

        section(L.t("Tentang", "About"), L.t("Informasi author, link sosial, dan tujuan aplikasi.", "Author info, social links, and app purpose."), R.drawable.ic_info)
        root.addView(secondaryButton(L.t("Buka halaman Tentang", "Open About page"), R.drawable.ic_info) {
            startActivity(Intent(this, AboutActivity::class.java))
        }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
    }

    private fun section(title: String, info: String, iconRes: Int) {
        root.addView(titleRow(title, title, info, 17f, iconRes), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18); bottomMargin = dp(10) })
    }

    private fun optionCard(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(12), dp(14), dp(14))
        cardBackground(this@SettingsActivity)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
    }

    private fun toggleSwitch(checked: Boolean): Switch = Switch(this).apply {
        isChecked = checked
        isClickable = false
        isFocusable = false
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        thumbTintList = ColorStateList(states, intArrayOf(Color.WHITE, Color.WHITE))
        trackTintList = ColorStateList(states, intArrayOf(AppColors.buttonFill, AppColors.switchOff))
    }

    private fun settingCard(titleId: String, titleEn: String, infoId: String, infoEn: String, checked: Boolean, click: () -> Unit): LinearLayout {
        val cardTitle = L.t(titleId, titleEn)
        val cardInfo = L.t(infoId, infoEn)
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            cardBackground(this@SettingsActivity)
            isClickable = true
            isFocusable = true
            setOnClickListener { click() }
            addView(TextView(context).apply {
                text = cardTitle
                textSize = 15f
                setTextColor(AppColors.textPrimary)
                bold()
            }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(infoButton(cardTitle, cardInfo), LinearLayout.LayoutParams(dp(26), dp(26)).apply { leftMargin = dp(8); rightMargin = dp(10) })
            addView(toggleSwitch(checked))
        }.also { it.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) } }
    }

    private fun headerRow(title: String, info: String, value: String): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(context).apply {
                text = title
                textSize = 15f
                setTextColor(AppColors.textPrimary)
                bold()
            }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(infoButton(title, info), LinearLayout.LayoutParams(dp(26), dp(26)).apply { leftMargin = dp(8); rightMargin = dp(8) })
            addView(chip(value, AppColors.chipAccent, AppColors.accentText))
        }
    }

    private fun themeCard(): LinearLayout {
        val card = optionCard()
        card.addView(headerRow(
            L.t("Tema", "Theme"),
            L.t("Ikuti sistem mengganti terang dan gelap otomatis mengikuti pengaturan perangkat.", "Follow system switches light and dark automatically with your device setting."),
            prefs.themeLabel()
        ))
        card.addView(
            segmented(
                listOf(L.t("Sistem", "System"), L.t("Terang", "Light"), L.t("Gelap", "Dark")),
                prefs.themeMode,
                listOf(R.drawable.ic_brightness_auto, R.drawable.ic_light_mode, R.drawable.ic_dark_mode)
            ) { index ->
                prefs.themeMode = index
                recreate()
            },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) }
        )
        return card
    }

    private fun modeCard(): LinearLayout {
        val card = optionCard()
        card.addView(headerRow(
            L.t("Mode dedup", "Dedup mode"),
            L.t("Safe paling aman, Normal seimbang, Aggressive lebih berani membersihkan notifikasi yang mirip.", "Safe is safest, Normal is balanced, Aggressive is more willing to clean similar notifications."),
            prefs.dedupModeLabel()
        ))
        val modes = listOf(AppPrefs.DEDUP_SAFE, AppPrefs.DEDUP_NORMAL, AppPrefs.DEDUP_AGGRESSIVE)
        card.addView(
            segmented(listOf("Safe", "Normal", "Aggressive"), modes.indexOf(prefs.dedupMode)) { index ->
                prefs.dedupMode = modes[index]; render()
            },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) }
        )
        return card
    }

    private fun windowCard(): LinearLayout {
        val sec = prefs.dedupWindowMs / 1000L
        val card = optionCard()
        card.addView(headerRow(
            L.t("Window dedup", "Dedup window"),
            L.t("Rentang waktu untuk mendeteksi notifikasi kembar yang datang berdekatan.", "Time window for detecting duplicate notifications that arrive close together."),
            "${sec}s"
        ))
        val values = listOf(5L, 30L, 60L, 120L)
        card.addView(
            segmented(values.map { "${it}s" }, values.indexOf(sec)) { index ->
                prefs.dedupWindowMs = values[index] * 1000L; render()
            },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) }
        )
        return card
    }

    private fun retentionCard(): LinearLayout {
        val card = optionCard()
        card.addView(headerRow(
            L.t("Simpan data", "Keep data"),
            L.t("Data lama dipangkas otomatis oleh watchdog sesuai jumlah hari yang dipilih.", "Old data is automatically pruned by the watchdog based on the selected number of days."),
            L.t("${prefs.retentionDays} hari", "${prefs.retentionDays} days")
        ))
        val values = listOf(7, 30, 90, 365)
        card.addView(
            segmented(values.map { L.t("${it}h", "${it}d") }, values.indexOf(prefs.retentionDays)) { index ->
                prefs.retentionDays = values[index]; render()
            },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) }
        )
        return card
    }
}

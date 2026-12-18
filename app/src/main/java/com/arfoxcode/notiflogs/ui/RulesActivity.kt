package com.arfoxcode.notiflogs.ui

import android.view.Gravity
import com.arfoxcode.notiflogs.util.*
import com.arfoxcode.notiflogs.R
import android.text.TextUtils
import com.arfoxcode.notiflogs.util.Bg
import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.arfoxcode.notiflogs.data.AppPrefs
import com.arfoxcode.notiflogs.data.AppRule
import com.arfoxcode.notiflogs.data.NotificationRepository
import com.arfoxcode.notiflogs.util.AppColors
import com.arfoxcode.notiflogs.util.L
import com.arfoxcode.notiflogs.util.bold
import com.arfoxcode.notiflogs.util.cardBackground
import com.arfoxcode.notiflogs.util.chip
import com.arfoxcode.notiflogs.util.dp
import com.arfoxcode.notiflogs.util.emptyState
import com.arfoxcode.notiflogs.util.pillButton
import com.arfoxcode.notiflogs.util.roundedBg
import com.arfoxcode.notiflogs.util.titleRow

class RulesActivity : Activity() {
    private lateinit var repo: NotificationRepository
    private lateinit var prefs: AppPrefs
    private lateinit var modeCardText: TextView
    private lateinit var list: LinearLayout
    private var lastDarkMode: Boolean = false
    private val rulesLoader = Bg.Loader<List<AppRule>>(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repo = NotificationRepository(this)
        prefs = AppPrefs(this)
        lastDarkMode = applyAppTheme(prefs)
        buildUi()
        renderRules()
    }

    override fun onResume() {
        super.onResume()
        if (prefs.isDarkEffective(this) != lastDarkMode) recreate()
    }

    private fun buildUi() {
        val scroll = ScrollView(this).apply { setBackgroundColor(AppColors.bg) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(18), dp(16), dp(24))
        }
        scroll.addView(root)

        root.addView(
            screenHeader(
                title = L.t("Aturan aplikasi", "App rules"),
                subtitle = L.t("Pilih aplikasi yang dicatat", "Choose which apps are recorded"),
                infoTitle = L.t("Aturan aplikasi", "App rules"),
                infoMessage = L.t("Atur aplikasi mana yang dicatat. Blacklist mencatat semua kecuali yang diblok. Whitelist hanya mencatat aplikasi Allow.", "Choose which apps are recorded. Blacklist records everything except blocked apps. Whitelist records only apps marked Allow."),
                onBack = { finish() }
            ),
            LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) }
        )

        val modeCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = roundedBg(AppColors.surface, dp(20).toFloat(), AppColors.border, dp(1))
            elevation = dp(1).toFloat()
        }
        modeCard.addView(titleRow(
            L.t("Mode filter", "Filter mode"),
            L.t("Mode filter", "Filter mode"),
            L.t("Toggle mode mengubah antara whitelist dan blacklist.", "Toggle mode switches between whitelist and blacklist.")
        ))
        modeCardText = TextView(this).apply {
            textSize = 14f
            setTextColor(AppColors.textSecondary)
            setPadding(0, dp(6), 0, dp(10))
        }
        modeCard.addView(modeCardText)
        modeCard.addView(primaryButton(L.t("Ganti mode", "Switch mode"), R.drawable.ic_sync) {
            prefs.whitelistMode = !prefs.whitelistMode
            renderRules()
        })
        root.addView(modeCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) })

        root.addView(titleRow(
            L.t("Daftar aplikasi", "App list"),
            L.t("Daftar aplikasi", "App list"),
            L.t("Pilih status Normal, Allow, atau Block untuk tiap aplikasi.", "Choose Normal, Allow, or Block for each app.")
        ), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(list)
        setContentView(scroll)
    }

    private fun renderRules() {
        modeCardText.text = if (prefs.whitelistMode) L.t("Whitelist aktif", "Whitelist active") else L.t("Blacklist aktif", "Blacklist active")
        if (!::list.isInitialized) return
        val appContext = applicationContext
        rulesLoader.load({
            val apps = repo.getObservedApps()
            apps.forEach { AppIcons.preload(appContext, it.packageName) }
            apps
        }) { showRules(it) }
    }

    private fun showRules(apps: List<AppRule>) {
        list.removeAllViews()
        if (apps.isEmpty()) {
            list.addView(emptyState(L.t("Belum ada aplikasi teramati.", "No observed apps yet.")))
            return
        }
        apps.forEach { app -> list.addView(ruleCard(app), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }) }
    }

    private fun ruleCard(app: AppRule): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            cardBackground(this@RulesActivity)
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(AppIcons.avatar(this, app.packageName, app.appName, 44), LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(12) })
        val textWrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        textWrap.addView(TextView(this).apply {
            text = app.appName.ifBlank { app.packageName }
            textSize = 17f
            setTextColor(AppColors.textPrimary)
            bold()
        })
        textWrap.addView(TextView(this).apply {
            text = app.packageName
            textSize = 12f
            setTextColor(AppColors.textSecondary)
            setPadding(0, dp(2), 0, 0)
        })
        top.addView(textWrap, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(chip(modeText(app.mode), modeColorBg(app.mode), modeColorText(app.mode)))
        card.addView(top)
        card.addView(TextView(this).apply {
            text = L.t("Total notif: ${app.count}", "Total notif: ${app.count}")
            textSize = 13f
            setTextColor(AppColors.textSecondary)
            setPadding(0, dp(8), 0, dp(10))
        })
        val modes = listOf(AppRule.MODE_NORMAL, AppRule.MODE_ALLOW, AppRule.MODE_BLOCK)
        card.addView(
            segmented(
                listOf("Normal", "Allow", "Block"),
                modes.indexOf(app.mode),
                listOf(R.drawable.ic_rule, R.drawable.ic_check_circle, R.drawable.ic_block)
            ) { index ->
                Bg.run { repo.setRule(app.packageName, app.appName, modes[index]) }; renderRules()
            }
        )
        return card
    }

    private fun modeText(mode: Int): String = when (mode) {
        AppRule.MODE_ALLOW -> "ALLOW"
        AppRule.MODE_BLOCK -> "BLOCK"
        else -> "NORMAL"
    }

    private fun modeColorBg(mode: Int): Int = when (mode) {
        AppRule.MODE_ALLOW -> AppColors.chipGreen
        AppRule.MODE_BLOCK -> AppColors.chipRed
        else -> AppColors.chipGray
    }

    private fun modeColorText(mode: Int): Int = when (mode) {
        AppRule.MODE_ALLOW -> AppColors.green
        AppRule.MODE_BLOCK -> AppColors.red
        else -> AppColors.textSecondary
    }
}

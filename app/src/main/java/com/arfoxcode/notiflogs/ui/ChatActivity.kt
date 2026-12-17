package com.arfoxcode.notiflogs.ui

import com.arfoxcode.notiflogs.util.*
import com.arfoxcode.notiflogs.R
import android.text.TextUtils
import com.arfoxcode.notiflogs.util.Bg
import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.arfoxcode.notiflogs.data.AppPrefs
import com.arfoxcode.notiflogs.data.NotificationRecord
import com.arfoxcode.notiflogs.data.NotificationRepository
import com.arfoxcode.notiflogs.util.AppColors
import com.arfoxcode.notiflogs.util.L
import com.arfoxcode.notiflogs.util.TimeText
import com.arfoxcode.notiflogs.util.bodyText
import com.arfoxcode.notiflogs.util.bold
import com.arfoxcode.notiflogs.util.chip
import com.arfoxcode.notiflogs.util.dp
import com.arfoxcode.notiflogs.util.emptyState
import com.arfoxcode.notiflogs.util.pillButton
import com.arfoxcode.notiflogs.util.roundedBg
import com.arfoxcode.notiflogs.util.sectionTitle

class ChatActivity : Activity() {
    private lateinit var repo: NotificationRepository
    private lateinit var prefs: AppPrefs
    private lateinit var packageNameArg: String
    private lateinit var titleArg: String
    private lateinit var appNameArg: String
    private lateinit var container: LinearLayout
    private lateinit var searchBox: EditText
    private lateinit var scroll: ScrollView
    private lateinit var infoText: TextView
    private var lastDarkMode: Boolean = false
    private val messagesLoader = Bg.Loader<List<NotificationRecord>>(this)
    private val searchDebounce = Bg.Debounce(250L) { renderMessages() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repo = NotificationRepository(this)
        prefs = AppPrefs(this)
        lastDarkMode = applyAppTheme(prefs)
        packageNameArg = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        titleArg = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        appNameArg = intent.getStringExtra(EXTRA_APP).orEmpty()
        Bg.run { AppIcons.preload(applicationContext, packageNameArg) }
        buildUi()
        renderMessages()
    }

    override fun onDestroy() {
        searchDebounce.cancel()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        if (prefs.isDarkEffective(this) != lastDarkMode) recreate()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(16), dp(14), dp(12))
            setBackgroundColor(AppColors.bg)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(14))
            background = roundedBg(AppColors.surface, dp(24).toFloat(), AppColors.border, dp(1))
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(backButton { finish() }, LinearLayout.LayoutParams(dp(40), dp(40)).apply { rightMargin = dp(12) })
        top.addView(AppIcons.avatar(this, packageNameArg, appNameArg, 40), LinearLayout.LayoutParams(dp(40), dp(40)).apply { rightMargin = dp(12) })
        val titles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titles.addView(TextView(this).apply {
            text = titleArg.ifBlank { L.untitled() }
            textSize = 18f
            setTextColor(AppColors.textPrimary)
            bold()
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        titles.addView(TextView(this).apply {
            text = appNameArg.ifBlank { packageNameArg }
            textSize = 13f
            setTextColor(AppColors.accentDark)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        top.addView(titles, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(
            iconButton(R.drawable.ic_delete, AppColors.red, AppColors.chipRed, 40, false) { confirmDelete() },
            LinearLayout.LayoutParams(dp(40), dp(40)).apply { leftMargin = dp(8) }
        )
        header.addView(top)
        infoText = TextView(this).apply {
            textSize = 13f
            setTextColor(AppColors.textSecondary)
            setPadding(dp(2), dp(10), 0, 0)
        }
        header.addView(infoText)
        root.addView(header, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        val field = searchField(L.t("Cari teks notifikasi", "Search notification text")) { searchDebounce.trigger() }
        searchBox = field.edit
        root.addView(field.view, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        scroll = ScrollView(this)
        container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(12))
        }
        scroll.addView(container)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        setContentView(root)
    }

    private fun renderMessages() {
        if (!::container.isInitialized) return
        val app = appNameArg.ifBlank { packageNameArg }
        val search = searchBox.text?.toString().orEmpty()
        messagesLoader.load({ repo.getMessages(app, titleArg, search) }) { showMessages(it) }
    }

    private fun showMessages(messages: List<NotificationRecord>) {
        container.removeAllViews()
        infoText.text = if (messages.isEmpty()) {
            L.t("Belum ada pesan yang cocok.", "No matching messages.")
        } else {
            L.t("Menampilkan ${messages.size} pesan.", "Showing ${messages.size} messages.")
        }
        if (messages.isEmpty()) {
            container.addView(emptyState(L.t("Tidak ada pesan yang cocok.", "No matching messages.")))
            return
        }
        messages.forEachIndexed { index, item -> container.addView(messageBubble(item, index)) }
        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun messageBubble(item: NotificationRecord, index: Int): LinearLayout {
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.START
        }
        val bubble = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = roundedBg(AppColors.surface, dp(18).toFloat(), AppColors.border, dp(1))
            elevation = dp(1).toFloat()
        }
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(chip(TimeText.short(item.postTime), AppColors.chipGray, AppColors.textSecondary))
        if (item.channelId.isNotBlank()) {
            head.addView(chip(item.channelId, AppColors.chipBlue, AppColors.brandDark), LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(8) })
        }
        if (item.isOngoing) {
            head.addView(chip("ongoing", AppColors.chipOrange, AppColors.orange), LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(8) })
        }
        bubble.addView(head)
        bubble.addView(TextView(this).apply {
            text = item.text.ifBlank { item.bigText.ifBlank { L.noText() } }
            textSize = 15f
            setTextColor(AppColors.textPrimary)
            setPadding(0, dp(10), 0, 0)
        })
        if (item.subText.isNotBlank()) {
            bubble.addView(TextView(this).apply {
                text = L.t("Subteks: ${item.subText}", "Subtext: ${item.subText}")
                textSize = 13f
                setTextColor(AppColors.textSecondary)
                setPadding(0, dp(8), 0, 0)
            })
        }
        if (item.infoText.isNotBlank()) {
            bubble.addView(TextView(this).apply {
                text = L.t("Info: ${item.infoText}", "Info: ${item.infoText}")
                textSize = 13f
                setTextColor(AppColors.textSecondary)
                setPadding(0, dp(4), 0, 0)
            })
        }
        bubble.addView(TextView(this).apply {
            text = L.t("Tertangkap: ${TimeText.full(item.capturedAt)}", "Captured: ${TimeText.full(item.capturedAt)}")
            textSize = 11f
            setTextColor(AppColors.textMuted)
            setPadding(0, dp(10), 0, 0)
        })
        wrapper.addView(bubble, LinearLayout.LayoutParams((resources.displayMetrics.widthPixels * 0.82f).toInt(), -2).apply {
            bottomMargin = dp(8)
        })
        return wrapper
    }

    private fun confirmDelete() {
        AlertDialog.Builder(this)
            .setTitle(L.t("Hapus thread?", "Delete thread?"))
            .setMessage(L.t("Semua notifikasi untuk judul ini akan dihapus dari database lokal.", "All notifications for this title will be deleted from the local database."))
            .setPositiveButton(L.t("Hapus", "Delete")) { _, _ ->
                val app = appNameArg.ifBlank { packageNameArg }
                Bg.once(this, { repo.deleteThread(app, titleArg) }) { finish() }
            }
            .setNegativeButton(L.t("Batal", "Cancel"), null)
            .show()
    }

    companion object {
        const val EXTRA_PACKAGE = "extra_package"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_APP = "extra_app"
    }
}

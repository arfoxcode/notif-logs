package com.arfoxcode.notiflogs.util

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.arfoxcode.notiflogs.R
import com.arfoxcode.notiflogs.data.AppPrefs

/**
 * Palet: biru langit + putih (terang) dan navy dalam dengan aksen biru langit (malam).
 * Semua warna dihitung dari satu tempat; ganti tema cukup memanggil [apply].
 */
object AppColors {
    var darkMode: Boolean = false

    fun apply(isDark: Boolean) {
        darkMode = isDark
    }

    private fun c(light: String, dark: String): Int = Color.parseColor(if (darkMode) dark else light)

    val bg: Int get() = c("#F2F9FF", "#0A1420")
    val surface: Int get() = c("#FFFFFF", "#102030")
    val surfaceAlt: Int get() = c("#EAF5FE", "#15293D")
    val surfaceWarn: Int get() = c("#FFF4E5", "#2A2118")
    val surfaceDanger: Int get() = c("#FDECEC", "#2B1818")
    val surfaceSuccess: Int get() = c("#E9F7EF", "#16261B")
    val textPrimary: Int get() = c("#0B2540", "#EAF4FF")
    val textSecondary: Int get() = c("#4B6580", "#A9BED3")
    val textMuted: Int get() = c("#6B829C", "#7890A8")
    val border: Int get() = c("#D8E9F8", "#1E3349")

    /** Aksen utama (biru langit). Untuk ikon/teks aksen di atas permukaan pakai [accentDark]. */
    val brand: Int get() = c("#0EA5E9", "#38BDF8")
    val brandDark: Int get() = c("#0369A1", "#7DD3FC")
    /** Latar tombol utama; teks di atasnya selalu putih. */
    val buttonFill: Int get() = c("#0284C7", "#0369A1")
    val accent: Int get() = brand
    val accentDark: Int get() = brandDark
    val accentSoft: Int get() = c("#BAE6FD", "#1B4A6B")
    val accentText: Int get() = c("#075985", "#BAE6FD")
    val navBg: Int get() = c("#FFFFFF", "#0F1E2D")
    val navItemBg: Int get() = c("#E0F2FE", "#16405E")
    val switchOff: Int get() = c("#B7C9DB", "#3A5068")
    val heroStart: Int get() = c("#38BDF8", "#0C4A6E")
    val heroEnd: Int get() = c("#0284C7", "#082F49")

    val green: Int get() = c("#15803D", "#4ADE80")
    val orange: Int get() = c("#EA580C", "#FB923C")
    val red: Int get() = c("#DC2626", "#F87171")
    val chipBlue: Int get() = c("#E0F2FE", "#12324B")
    val chipAccent: Int get() = c("#E0F2FE", "#12324B")
    val chipGreen: Int get() = c("#DCFCE7", "#183524")
    val chipOrange: Int get() = c("#FFEDD5", "#3A2615")
    val chipRed: Int get() = c("#FEE2E2", "#3A1E1E")
    val chipGray: Int get() = c("#E6EEF6", "#243447")
}

fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

fun roundedBg(color: Int, radius: Float, strokeColor: Int? = null, strokeWidth: Int = 1): GradientDrawable {
    return GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius
        if (strokeColor != null) setStroke(strokeWidth, strokeColor)
    }
}

/** Latar bersudut dengan efek ripple saat disentuh. */
fun rippleBg(color: Int, radius: Float, strokeColor: Int? = null, strokeWidth: Int = 1): RippleDrawable {
    val content = roundedBg(color, radius, strokeColor, strokeWidth)
    val mask = GradientDrawable().apply {
        setColor(Color.BLACK)
        cornerRadius = radius
    }
    val b = AppColors.brand
    val ripple = Color.argb(48, Color.red(b), Color.green(b), Color.blue(b))
    return RippleDrawable(ColorStateList.valueOf(ripple), content, mask)
}

/** Latar gradien biru langit untuk kartu utama. */
fun heroBg(radius: Float): GradientDrawable =
    GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(AppColors.heroStart, AppColors.heroEnd)).apply {
        cornerRadius = radius
    }

/** Warna teks yang terbaca di atas latar [fill]. */
fun onColor(fill: Int): Int {
    val lum = (0.299 * Color.red(fill) + 0.587 * Color.green(fill) + 0.114 * Color.blue(fill)) / 255.0
    return if (lum > 0.56) Color.parseColor("#0B2540") else Color.WHITE
}

fun TextView.bold() {
    typeface = Typeface.DEFAULT_BOLD
}

/** Terapkan tema (terang/malam/ikuti sistem) ke warna aplikasi dan bilah sistem. Mengembalikan true bila gelap. */
@Suppress("DEPRECATION")
fun Activity.applyAppTheme(prefs: AppPrefs): Boolean {
    val dark = prefs.isDarkEffective(this)
    AppColors.apply(dark)
    window.statusBarColor = AppColors.bg
    window.navigationBarColor = AppColors.bg
    val light = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
    val flags = window.decorView.systemUiVisibility
    window.decorView.systemUiVisibility = if (dark) flags and light.inv() else flags or light
    return dark
}

fun View.cardBackground(context: Context) {
    background = rippleBg(AppColors.surface, context.dp(20).toFloat(), AppColors.border, context.dp(1))
    elevation = 0f
}

fun Context.icon(res: Int, tint: Int, sizeDp: Int = 22): ImageView = ImageView(this).apply {
    setImageResource(res)
    setColorFilter(tint)
    scaleType = ImageView.ScaleType.FIT_CENTER
    layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
}

/** Ikon di dalam kotak bersudut berwarna lembut. */
fun Context.iconBadge(res: Int, tint: Int, bg: Int, boxDp: Int = 44, iconDp: Int = 22, radiusDp: Int = 14): ImageView = ImageView(this).apply {
    setImageResource(res)
    setColorFilter(tint)
    val pad = dp((boxDp - iconDp) / 2)
    setPadding(pad, pad, pad, pad)
    background = roundedBg(bg, dp(radiusDp).toFloat())
    layoutParams = LinearLayout.LayoutParams(dp(boxDp), dp(boxDp))
}

fun Context.iconButton(res: Int, tint: Int, bg: Int, sizeDp: Int = 40, bordered: Boolean = true, click: () -> Unit): ImageView = ImageView(this).apply {
    setImageResource(res)
    setColorFilter(tint)
    val pad = dp(9)
    setPadding(pad, pad, pad, pad)
    background = rippleBg(bg, dp(sizeDp / 2).toFloat(), if (bordered) AppColors.border else null, dp(1))
    isClickable = true
    isFocusable = true
    layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
    setOnClickListener { click() }
}

fun Context.backButton(click: () -> Unit): ImageView =
    iconButton(R.drawable.ic_arrow_back, AppColors.textPrimary, AppColors.surface, 40, true, click)

fun Context.sectionTitle(text: String): TextView = TextView(this).apply {
    this.text = text
    textSize = 18f
    setTextColor(AppColors.textPrimary)
    bold()
}

fun Context.bodyText(text: String, size: Float = 14f): TextView = TextView(this).apply {
    this.text = text
    textSize = size
    setTextColor(AppColors.textSecondary)
}

fun Context.chip(text: String, bgColor: Int, textColor: Int = AppColors.textPrimary, iconRes: Int? = null): TextView {
    val ctx = this
    return TextView(ctx).apply {
        this.text = text
        textSize = 12f
        setTextColor(textColor)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(10), dp(5), dp(10), dp(5))
        background = roundedBg(bgColor, dp(999).toFloat())
        if (iconRes != null) {
            val d = ctx.getDrawable(iconRes)?.mutate()
            if (d != null) {
                d.setTint(textColor)
                val s = dp(14)
                d.setBounds(0, 0, s, s)
                setCompoundDrawablesRelative(d, null, null, null)
                compoundDrawablePadding = dp(6)
            }
        }
    }
}

fun Context.statCard(value: String, label: String, iconRes: Int? = null): LinearLayout {
    return LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(12), dp(12), dp(12), dp(12))
        background = roundedBg(AppColors.surface, dp(18).toFloat(), AppColors.border, dp(1))
        if (iconRes != null) {
            addView(iconBadge(iconRes, AppColors.accentDark, AppColors.chipAccent, 32, 18, 10), LinearLayout.LayoutParams(dp(32), dp(32)).apply { bottomMargin = dp(8) })
        }
        addView(TextView(context).apply {
            text = value
            textSize = 22f
            setTextColor(AppColors.textPrimary)
            bold()
        })
        addView(TextView(context).apply {
            text = label
            textSize = 12f
            setTextColor(AppColors.textSecondary)
            setPadding(0, dp(2), 0, 0)
        })
    }
}

/** Ubin aksi cepat: ikon di atas, label di bawah. */
fun Context.actionTile(iconRes: Int, label: String, click: () -> Unit): LinearLayout {
    return LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(6), dp(12), dp(6), dp(12))
        isClickable = true
        isFocusable = true
        background = rippleBg(AppColors.surface, dp(18).toFloat(), AppColors.border, dp(1))
        addView(iconBadge(iconRes, AppColors.accentDark, AppColors.chipAccent, 44, 22, 14), LinearLayout.LayoutParams(dp(44), dp(44)))
        addView(TextView(context).apply {
            text = label
            textSize = 11.5f
            gravity = Gravity.CENTER
            maxLines = 2
            setTextColor(AppColors.textPrimary)
            setPadding(0, dp(8), 0, 0)
        }, LinearLayout.LayoutParams(-1, -2))
        setOnClickListener { click() }
    }
}

private fun Context.actionButton(
    label: String,
    fill: Int,
    textColor: Int,
    iconRes: Int?,
    iconTint: Int,
    stroke: Int?,
    textSp: Float,
    radiusDp: Int,
    padH: Int,
    padV: Int,
    click: () -> Unit
): LinearLayout {
    val ctx = this
    return LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        isClickable = true
        isFocusable = true
        setPadding(dp(padH), dp(padV), dp(padH), dp(padV))
        background = rippleBg(fill, dp(radiusDp).toFloat(), stroke, dp(1))
        if (iconRes != null) {
            addView(ctx.icon(iconRes, iconTint, 18), LinearLayout.LayoutParams(dp(18), dp(18)).apply { rightMargin = dp(8) })
        }
        addView(TextView(ctx).apply {
            text = label
            textSize = textSp
            setTextColor(textColor)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
        })
        setOnClickListener { click() }
    }
}

fun Context.primaryButton(textValue: String, iconRes: Int? = null, click: () -> Unit): LinearLayout =
    actionButton(textValue, AppColors.buttonFill, Color.WHITE, iconRes, Color.WHITE, null, 14f, 16, 16, 12, click)

fun Context.secondaryButton(textValue: String, iconRes: Int? = null, click: () -> Unit): LinearLayout =
    actionButton(textValue, AppColors.surface, AppColors.textPrimary, iconRes, AppColors.accentDark, AppColors.border, 14f, 16, 16, 12, click)

fun Context.pillButton(textValue: String, fill: Int, textColor: Int = onColor(fill), iconRes: Int? = null, click: () -> Unit): LinearLayout =
    actionButton(textValue, fill, textColor, iconRes, textColor, null, 13f, 14, 12, 10, click)

/** Pilihan tunggal berbentuk kapsul: yang aktif terisi biru, sisanya transparan. [selected] = -1 bila tak ada yang cocok. */
fun Context.segmented(labels: List<String>, selected: Int, icons: List<Int>? = null, onSelect: (Int) -> Unit): LinearLayout {
    val ctx = this
    return LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(dp(4), dp(4), dp(4), dp(4))
        background = roundedBg(AppColors.surfaceAlt, dp(16).toFloat(), AppColors.border, dp(1))
        labels.forEachIndexed { index, label ->
            val active = index == selected
            val tint = if (active) Color.WHITE else AppColors.textSecondary
            val item = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                setPadding(dp(6), dp(10), dp(6), dp(10))
                background = if (active) roundedBg(AppColors.buttonFill, dp(12).toFloat()) else rippleBg(Color.TRANSPARENT, dp(12).toFloat())
                val iconRes = icons?.getOrNull(index)
                if (iconRes != null) {
                    addView(ctx.icon(iconRes, tint, 16), LinearLayout.LayoutParams(dp(16), dp(16)).apply { rightMargin = dp(6) })
                }
                addView(TextView(ctx).apply {
                    text = label
                    textSize = 13f
                    setTextColor(tint)
                    if (active) bold()
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                setOnClickListener { onSelect(index) }
            }
            addView(item, LinearLayout.LayoutParams(0, -2, 1f).apply { if (index > 0) leftMargin = dp(2) })
        }
    }
}

class SearchField(val view: LinearLayout, val edit: EditText)

fun Context.searchField(hintText: String, onChange: () -> Unit): SearchField {
    val ctx = this
    val edit = EditText(ctx).apply {
        hint = hintText
        textSize = 15f
        setTextColor(AppColors.textPrimary)
        setHintTextColor(AppColors.textMuted)
        setSingleLine(true)
        background = null
        setPadding(0, dp(12), 0, dp(12))
    }
    val clear = ctx.icon(R.drawable.ic_close, AppColors.textMuted, 18).apply {
        visibility = View.GONE
        isClickable = true
        setOnClickListener { edit.setText("") }
    }
    edit.addTextChangedListener(object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            clear.visibility = if (s.isNullOrEmpty()) View.GONE else View.VISIBLE
            onChange()
        }
        override fun afterTextChanged(s: Editable?) = Unit
    })
    val row = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(14), 0, dp(10), 0)
        background = roundedBg(AppColors.surface, dp(16).toFloat(), AppColors.border, dp(1))
        addView(ctx.icon(R.drawable.ic_search, AppColors.textMuted, 20), LinearLayout.LayoutParams(dp(20), dp(20)).apply { rightMargin = dp(10) })
        addView(edit, LinearLayout.LayoutParams(0, -2, 1f))
        addView(clear, LinearLayout.LayoutParams(dp(28), dp(28)))
    }
    return SearchField(row, edit)
}

fun Context.emptyState(text: String, iconRes: Int? = null): LinearLayout {
    val ctx = this
    return LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(dp(16), dp(36), dp(16), dp(36))
        addView(iconBadge(iconRes ?: R.drawable.ic_notifications, AppColors.accentDark, AppColors.chipAccent, 64, 30, 22), LinearLayout.LayoutParams(dp(64), dp(64)))
        addView(TextView(ctx).apply {
            this.text = text
            gravity = Gravity.CENTER
            textSize = 15f
            setTextColor(AppColors.textSecondary)
            setPadding(0, dp(14), 0, 0)
        })
    }
}

fun Context.showInfoDialog(title: String, message: String) {
    AlertDialog.Builder(this)
        .setTitle(title)
        .setMessage(message)
        .setPositiveButton("OK", null)
        .show()
}

fun Context.infoButton(title: String, message: String): ImageView = ImageView(this).apply {
    setImageResource(R.drawable.ic_info)
    setColorFilter(AppColors.textMuted)
    setPadding(dp(3), dp(3), dp(3), dp(3))
    isClickable = true
    setOnClickListener { showInfoDialog(title, message) }
}

fun Context.titleRow(title: String, infoTitle: String? = null, infoMessage: String? = null, textSize: Float = 18f, iconRes: Int? = null): LinearLayout {
    val ctx = this
    return LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        if (iconRes != null) {
            addView(ctx.icon(iconRes, AppColors.accentDark, 20), LinearLayout.LayoutParams(dp(20), dp(20)).apply { rightMargin = dp(8) })
        }
        addView(TextView(ctx).apply {
            text = title
            this.textSize = textSize
            setTextColor(AppColors.textPrimary)
            bold()
        }, LinearLayout.LayoutParams(0, -2, 1f))
        if (infoTitle != null && infoMessage != null) {
            addView(ctx.infoButton(infoTitle, infoMessage), LinearLayout.LayoutParams(dp(26), dp(26)))
        }
    }
}

/** Header layar dalam: tombol kembali, judul besar, subjudul, info, dan satu aksi opsional di kanan. */
fun Context.screenHeader(
    title: String,
    subtitle: String? = null,
    infoTitle: String? = null,
    infoMessage: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: View? = null
): LinearLayout {
    val ctx = this
    return LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        if (onBack != null) {
            addView(ctx.backButton(onBack), LinearLayout.LayoutParams(dp(40), dp(40)).apply { rightMargin = dp(12) })
        }
        val titles = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(ctx).apply {
                text = title
                textSize = 24f
                setTextColor(AppColors.textPrimary)
                bold()
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            if (subtitle != null) {
                addView(TextView(ctx).apply {
                    text = subtitle
                    textSize = 13f
                    setTextColor(AppColors.textSecondary)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
            }
        }
        addView(titles, LinearLayout.LayoutParams(0, -2, 1f))
        if (infoTitle != null && infoMessage != null) {
            addView(ctx.infoButton(infoTitle, infoMessage), LinearLayout.LayoutParams(dp(28), dp(28)).apply { leftMargin = dp(8) })
        }
        if (trailing != null) {
            addView(trailing, LinearLayout.LayoutParams(dp(40), dp(40)).apply { leftMargin = dp(8) })
        }
    }
}

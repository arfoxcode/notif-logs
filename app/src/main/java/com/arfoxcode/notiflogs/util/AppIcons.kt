package com.arfoxcode.notiflogs.util

import android.content.Context
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.ConcurrentHashMap

/**
 * Logo aplikasi sumber notifikasi. PackageManager memakai IPC, jadi [preload] dipanggil dari thread
 * background (di dalam Bg.Loader) dan [avatar] di main thread hanya membaca cache. Bila logo tidak
 * tersedia (paket tidak terlihat / tidak ada ikon), dipakai huruf pertama nama aplikasi.
 */
object AppIcons {
    private val states = ConcurrentHashMap<String, Drawable.ConstantState>()
    private val missing: MutableSet<String> = ConcurrentHashMap.newKeySet()

    fun preload(context: Context, packageName: String) {
        if (packageName.isBlank() || states.containsKey(packageName) || missing.contains(packageName)) return
        try {
            val state = context.applicationContext.packageManager.getApplicationIcon(packageName).constantState
            if (state != null) states[packageName] = state else missing.add(packageName)
        } catch (e: Exception) {
            missing.add(packageName)
        }
    }

    fun avatar(context: Context, packageName: String, label: String, sizeDp: Int = 48): View {
        val size = context.dp(sizeDp)
        val radius = context.dp(sizeDp / 3).toFloat()
        val drawable = states[packageName]?.newDrawable(context.resources)?.mutate()
        if (drawable != null) {
            return ImageView(context).apply {
                setImageDrawable(drawable)
                scaleType = ImageView.ScaleType.FIT_CENTER
                background = roundedBg(AppColors.surfaceAlt, radius)
                outlineProvider = ViewOutlineProvider.BACKGROUND
                clipToOutline = true
                layoutParams = LinearLayout.LayoutParams(size, size)
            }
        }
        return TextView(context).apply {
            text = label.take(1).ifBlank { "?" }.uppercase()
            gravity = Gravity.CENTER
            textSize = sizeDp * 0.38f
            bold()
            setTextColor(AppColors.accentText)
            background = roundedBg(AppColors.chipAccent, radius)
            layoutParams = LinearLayout.LayoutParams(size, size)
        }
    }
}

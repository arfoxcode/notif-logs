package com.arfoxcode.notiflogs.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/**
 * Banyak pabrikan (Xiaomi, Huawei, Oppo, Vivo) punya penghemat baterai atau "autostart" sendiri yang mematikan aplikasi
 * di latar belakang walau pengecualian optimasi baterai Android sudah diberikan. Layar ini tidak bisa dideteksi dari
 * kode, jadi kita hanya mencoba membukanya; bila gagal, buka detail aplikasi.
 */
object OemSettings {
    private val candidates = listOf(
        "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
        "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
        "com.oppo.safe" to "com.oppo.safe.permission.startup.StartupAppListActivity",
        "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
    )

    fun open(context: Context) {
        for ((pkg, cls) in candidates) {
            try {
                context.startActivity(Intent().setComponent(ComponentName(pkg, cls)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (e: Exception) {
                // Layar ini tidak ada di perangkat ini; coba berikutnya.
            }
        }
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

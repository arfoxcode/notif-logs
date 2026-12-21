package com.arfoxcode.notiflogs.data

import com.arfoxcode.notiflogs.util.CaptureStats
import android.content.ContentValues
import android.content.Context
import android.util.Log
import com.arfoxcode.notiflogs.util.Bg

object RuntimeLogger {
    fun i(context: Context, tag: String, message: String, always: Boolean = false) = write(context, "INFO", tag, message, always)
    fun w(context: Context, tag: String, message: String) = write(context, "WARN", tag, message)
    fun e(context: Context, tag: String, message: String, throwable: Throwable? = null) {
        val full = if (throwable == null) message else "$message: ${throwable.message ?: throwable.javaClass.simpleName}"
        write(context, "ERROR", tag, full)
    }

    private fun write(context: Context, level: String, tag: String, message: String, always: Boolean = false) {
        when (level) {
            "ERROR" -> Log.e(tag, message)
            "WARN" -> Log.w(tag, message)
            else -> Log.i(tag, message)
        }

        val prefs = AppPrefs(context)
        if (level == "INFO" && !always && !prefs.debugLogging && !message.contains("aktif", ignoreCase = true) && !message.contains("active", ignoreCase = true) && !message.contains("tersambung", ignoreCase = true) && !message.contains("connected", ignoreCase = true)) {
            return
        }

        // Waktu diambil sekarang (bukan saat tugas dieksekusi) agar urutan log tetap akurat.
        val now = System.currentTimeMillis()
        Bg.run {
            runCatching {
                val db = AppDb.get(context).writableDatabase
                val values = ContentValues().apply {
                    put("time", now)
                    put("level", level)
                    put("tag", tag.take(48))
                    put("message", message.take(1000))
                }
                db.insert("runtime_logs", null, values)
                db.delete(
                    "runtime_logs",
                    "id NOT IN (SELECT id FROM runtime_logs ORDER BY time DESC LIMIT 500)",
                    null
                )
            }.onFailure {
                // Dulu error di sini ditelan diam-diam sehingga log menghilang tanpa jejak.
                Log.e("RuntimeLogger", "Failed to write runtime log", it)
                CaptureStats.noteLogError(it)
            }
        }
    }
}

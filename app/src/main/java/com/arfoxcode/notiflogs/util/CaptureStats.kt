package com.arfoxcode.notiflogs.util

import android.os.Process
import android.os.SystemClock

/**
 * Penghitung di memori untuk memeriksa apakah listener benar-benar menerima dan menyimpan notifikasi.
 * Tidak memakai database sama sekali, jadi tetap terbaca saat thread database macet.
 */
object CaptureStats {
    @Volatile var received = 0L
        private set
    @Volatile var lastReceivedAt = 0L
        private set
    @Volatile var saved = 0L
        private set
    @Volatile var lastLogError: String? = null
        private set
    @Volatile var lastLogErrorAt = 0L
        private set

    /** Waktu proses aplikasi dimulai (bukan waktu objek ini dibuat). */
    fun processStartedAt(): Long = System.currentTimeMillis() - (SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime())

    fun noteReceived() {
        received++
        lastReceivedAt = System.currentTimeMillis()
    }

    fun noteSaved() {
        saved++
    }

    fun noteLogError(e: Throwable) {
        lastLogError = "${e.javaClass.simpleName}: ${e.message ?: ""}".take(300)
        lastLogErrorAt = System.currentTimeMillis()
    }
}

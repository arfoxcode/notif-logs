package com.arfoxcode.notiflogs.util

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Semua akses database lewat SATU thread. Alasannya:
 *  - main thread tidak boleh terblokir query (jank/ANR),
 *  - satu thread = urutan terjamin (FIFO): "hapus lalu muat ulang" selalu berurutan,
 *    dan cek-duplikat + insert tidak bisa saling menyalip.
 */
object Bg {
    private const val TAG = "Bg"

    private val io: ExecutorService = Executors.newSingleThreadExecutor { r ->
        Thread(r, "notiflogs-io").apply { priority = Thread.NORM_PRIORITY - 1 }
    }
    private val main = Handler(Looper.getMainLooper())

    /** Jalankan pekerjaan di thread database. Error hanya ditulis ke Logcat (hindari rekursi ke RuntimeLogger). */
    fun run(block: () -> Unit) {
        io.execute {
            try {
                block()
            } catch (e: Exception) {
                Log.e(TAG, "Task failed", e)
            }
        }
    }

    /** Jalankan [work] di background, lalu [done] di main thread bila [owner] masih hidup. */
    fun <T> once(owner: Activity, work: () -> T, done: (T) -> Unit) {
        io.execute {
            val result = try {
                work()
            } catch (e: Exception) {
                Log.e(TAG, "Load failed", e)
                return@execute
            }
            main.post { if (!owner.isFinishing && !owner.isDestroyed) done(result) }
        }
    }

    /**
     * Seperti [once], tapi hanya hasil permintaan TERAKHIR yang ditampilkan.
     * Permintaan lama yang selesai belakangan dibuang, jadi layar tidak "mundur" ke hasil basi.
     */
    class Loader<T>(private val owner: Activity) {
        private val ticket = AtomicInteger()

        fun load(work: () -> T, show: (T) -> Unit) {
            val mine = ticket.incrementAndGet()
            Bg.io.execute {
                val result = try {
                    work()
                } catch (e: Exception) {
                    Log.e(TAG, "Load failed", e)
                    return@execute
                }
                Bg.main.post {
                    if (owner.isFinishing || owner.isDestroyed || ticket.get() != mine) return@post
                    show(result)
                }
            }
        }
    }

    /** Tunda aksi sampai pengguna berhenti mengetik selama [delayMs]. */
    class Debounce(private val delayMs: Long, private val action: () -> Unit) {
        private val runnable = Runnable { action() }
        fun trigger() {
            Bg.main.removeCallbacks(runnable)
            Bg.main.postDelayed(runnable, delayMs)
        }
        fun cancel() = Bg.main.removeCallbacks(runnable)
    }
}

package com.arfoxcode.notiflogs.util

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Semua akses database lewat SATU thread. Alasannya:
 *  - main thread tidak boleh terblokir query (jank/ANR),
 *  - satu thread = urutan terjamin (FIFO): "hapus lalu muat ulang" selalu berurutan,
 *    dan cek-duplikat + insert tidak bisa saling menyalip.
 *
 * Kesehatan thread (antrean, tugas yang sedang berjalan, error terakhir) bisa dibaca dari mana saja lewat [health]
 * tanpa menyentuh database, sehingga tetap berguna saat thread ini macet.
 */
object Bg {
    private const val TAG = "Bg"

    private val io: ExecutorService = Executors.newSingleThreadExecutor { r ->
        Thread(r, "notiflogs-io").apply { priority = Thread.NORM_PRIORITY - 1 }
    }
    private val main = Handler(Looper.getMainLooper())

    private val queued = AtomicInteger()
    private val completed = AtomicLong()
    @Volatile private var runningSince = 0L
    @Volatile private var lastError: String? = null
    @Volatile private var lastErrorAt = 0L

    class Health(val queued: Int, val completed: Long, val runningForMs: Long, val lastError: String?, val lastErrorAt: Long)

    fun health(): Health {
        val since = runningSince
        return Health(queued.get(), completed.get(), if (since == 0L) 0L else System.currentTimeMillis() - since, lastError, lastErrorAt)
    }

    private fun noteError(what: String, e: Throwable) {
        Log.e(TAG, what, e)
        lastError = "$what: ${e.javaClass.simpleName}: ${e.message ?: ""}".take(300)
        lastErrorAt = System.currentTimeMillis()
    }

    /** Semua tugas lewat sini agar antrean, durasi, dan error tercatat. */
    private fun submit(task: () -> Unit) {
        queued.incrementAndGet()
        io.execute {
            queued.decrementAndGet()
            runningSince = System.currentTimeMillis()
            try {
                task()
            } finally {
                runningSince = 0L
                completed.incrementAndGet()
            }
        }
    }

    /** Jalankan pekerjaan di thread database. Error dicatat di [health] dan Logcat (bukan lewat RuntimeLogger, agar tidak rekursif). */
    fun run(block: () -> Unit) {
        submit {
            try {
                block()
            } catch (e: Exception) {
                noteError("Task failed", e)
            }
        }
    }

    /** Jalankan [work] di background, lalu [done] di main thread bila [owner] masih hidup. */
    fun <T> once(owner: Activity, work: () -> T, done: (T) -> Unit) {
        submit {
            val result = try {
                work()
            } catch (e: Exception) {
                noteError("Load failed", e)
                return@submit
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
            Bg.submit {
                val result = try {
                    work()
                } catch (e: Exception) {
                    Bg.noteError("Load failed", e)
                    return@submit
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

package com.arfoxcode.notiflogs.data

import android.app.Notification
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.os.Build
import android.os.Bundle
import android.service.notification.StatusBarNotification
import com.arfoxcode.notiflogs.util.Hashing
import com.arfoxcode.notiflogs.util.L
import com.arfoxcode.notiflogs.util.TextCleaner
import org.json.JSONObject

class NotificationRepository(private val context: Context) {
    private val db get() = AppDb.get(context).writableDatabase
    private val prefs by lazy { AppPrefs(context) }

    fun saveFromStatusBarNotification(sbn: StatusBarNotification): Boolean {
        prefs.markCaptured()

        if (sbn.packageName == context.packageName) {
            prefs.markSkipped(L.t("Skip notifikasi dari aplikasi sendiri", "Skipped notification from this app"))
            return false
        }

        val appName = getAppName(sbn.packageName)
        val rule = getRuleMode(sbn.packageName)
        if (!isAllowedByRules(rule)) {
            prefs.markSkipped(L.t("Skip ${appName}: diblokir rules atau belum Allow pada mode whitelist", "Skip ${appName}: blocked by rules or not allowed in whitelist mode"))
            return false
        }

        val notification = sbn.notification ?: run {
            prefs.markSkipped(L.t("Skip ${appName}: notification null", "Skip ${appName}: notification is null"))
            return false
        }

        val isGroupSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        if (isGroupSummary && prefs.ignoreGroupSummary) {
            prefs.markSkipped(L.t("Skip ${appName}: group summary diabaikan", "Skip ${appName}: group summary ignored"))
            return false
        }

        val ongoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        if (ongoing && !prefs.captureOngoing) {
            prefs.markSkipped(L.t("Skip ${appName}: ongoing notification tidak dicatat", "Skip ${appName}: ongoing notification not recorded"))
            return false
        }

        val extras = notification.extras
        val title = TextCleaner.clean(extras.getCharSequence(Notification.EXTRA_TITLE), 700)
        val normalText = TextCleaner.clean(extras.getCharSequence(Notification.EXTRA_TEXT), 2500)
        val bigText = TextCleaner.clean(extras.getCharSequence(Notification.EXTRA_BIG_TEXT), 4000)
        val subText = TextCleaner.clean(extras.getCharSequence(Notification.EXTRA_SUB_TEXT), 700)
        val infoText = TextCleaner.clean(extras.getCharSequence(Notification.EXTRA_INFO_TEXT), 700)
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.joinToString("\n") { TextCleaner.clean(it, 700) }
            ?: ""
        val messagingText = if (prefs.parseMessagingStyle) parseMessagingText(extras) else ""

        val category = notification.category ?: ""
        val channelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) notification.channelId ?: "" else ""
        val groupKey = sbn.groupKey ?: ""
        val postTime = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
        val notificationWhen = notification.`when`.takeIf { it > 0L } ?: postTime
        val capturedAt = System.currentTimeMillis()
        val normalizedTitle = TextCleaner.normalizeTitle(title)
        val storedText = when {
            messagingText.isNotBlank() -> messagingText
            normalText.isNotBlank() -> normalText
            textLines.isNotBlank() -> textLines
            else -> ""
        }
        val sbnKey = sbn.key ?: ""

        if (normalizedTitle.isBlank() && storedText.isBlank() && bigText.isBlank() && subText.isBlank() && infoText.isBlank()) {
            prefs.markSkipped(L.t("Skip ${appName}: tidak ada judul atau teks yang bisa dicatat", "Skip ${appName}: no title or text to record"))
            return false
        }

        // raw tidak pernah dibaca UI dan menggandakan hampir semua kolom; simpan hanya saat debug logging aktif.
        val raw = if (!prefs.debugLogging) "" else JSONObject().apply {
            put("package", sbn.packageName)
            put("app", appName)
            put("title", title)
            put("text", normalText)
            put("bigText", bigText)
            put("textLines", textLines)
            put("messagingText", messagingText)
            put("subText", subText)
            put("infoText", infoText)
            put("category", category)
            put("channelId", channelId)
            put("groupKey", groupKey)
            put("postTime", postTime)
            put("notificationWhen", notificationWhen)
            put("capturedAt", capturedAt)
            put("isOngoing", ongoing)
            put("isClearable", sbn.isClearable)
            put("isGroupSummary", isGroupSummary)
            put("sbnKey", sbnKey)
        }.toString()

        val hash = Hashing.sha256(
            listOf(
                sbn.packageName,
                normalizedTitle,
                storedText,
                bigText,
                subText,
                infoText,
                channelId,
                sbnKey,
                postTime.toString(),
                notificationWhen.toString()
            ).joinToString("|")
        )

        val values = ContentValues().apply {
            put("package_name", sbn.packageName)
            put("app_name", appName)
            put("title", normalizedTitle)
            put("text", storedText)
            put("big_text", bigText)
            put("sub_text", subText)
            put("info_text", infoText)
            put("category", category)
            put("channel_id", channelId)
            put("sbn_key", sbnKey)
            put("group_key", groupKey)
            put("post_time", postTime)
            put("notif_when", notificationWhen)
            put("captured_at", capturedAt)
            put("is_ongoing", if (ongoing) 1 else 0)
            put("is_clearable", if (sbn.isClearable) 1 else 0)
            put("priority", notification.priority)
            put("hash", hash)
            put("raw", raw)
        }

        val database = db
        var inserted = false
        database.beginTransaction()
        try {
            val duplicate = isDuplicateCandidate(
                database = database,
                packageName = sbn.packageName,
                title = normalizedTitle,
                text = storedText,
                bigText = bigText,
                subText = subText,
                infoText = infoText,
                channelId = channelId,
                sbnKey = sbnKey,
                postTime = postTime,
                notificationWhen = notificationWhen,
                capturedAt = capturedAt
            )
            if (duplicate) {
                prefs.markSkipped(L.t("Skip ${appName}: duplikat terdeteksi (${prefs.dedupModeLabel()})", "Skip ${appName}: duplicate detected (${prefs.dedupModeLabel()})"))
            } else {
                val rowId = database.insertWithOnConflict("notifications", null, values, SQLiteDatabase.CONFLICT_IGNORE)
                inserted = rowId != -1L
                if (inserted) prefs.markSaved() else prefs.markSkipped(L.t("Skip ${appName}: hash sudah ada di database", "Skip ${appName}: hash already exists in database"))
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
        return inserted
    }

    fun getThreads(query: String = "", limit: Int = 200): List<ThreadSummary> {
        val result = mutableListOf<ThreadSummary>()
        val args = mutableListOf<String>()
        val where = if (query.isBlank()) {
            ""
        } else {
            repeat(4) { args += likeArg(query) }
            "WHERE title LIKE ? ESCAPE '\\' OR app_name LIKE ? ESCAPE '\\' OR text LIKE ? ESCAPE '\\' OR big_text LIKE ? ESCAPE '\\'"
        }
        // Satu query untuk semua thread. Subquery "g" mengelompokkan lalu membatasi jumlah thread;
        // JOIN mengambil baris TERBARU tiap thread lewat subquery berkorelasi yang memakai
        // idx_notifications_thread (title, app_name, post_time). Menggantikan pola N+1 lama
        // (1 query grup + 1 query per thread untuk teks terakhir).
        // Sengaja tanpa window function: butuh SQLite 3.25+, sedangkan minSdk 26 hanya punya 3.18.
        val sql = """
            SELECT n.package_name AS package_name,
                   g.app_name AS app_name,
                   g.title AS title,
                   g.count_items AS count_items,
                   g.last_time AS last_time,
                   n.text AS last_text,
                   n.big_text AS last_big_text
            FROM (
                SELECT app_name, title, COUNT(*) AS count_items, MAX(post_time) AS last_time
                FROM notifications
                $where
                GROUP BY title, app_name
                ORDER BY last_time DESC, title, app_name
                LIMIT $limit
            ) AS g
            JOIN notifications AS n ON n.id = (
                SELECT id FROM notifications
                WHERE title = g.title AND app_name = g.app_name
                ORDER BY post_time DESC, id DESC
                LIMIT 1
            )
            ORDER BY g.last_time DESC, g.title, g.app_name
        """.trimIndent()
        db.rawQuery(sql, args.toTypedArray()).use { cursor ->
            while (cursor.moveToNext()) {
                result += ThreadSummary(
                    packageName = cursor.s("package_name"),
                    appName = cursor.s("app_name"),
                    title = cursor.s("title"),
                    count = cursor.i("count_items"),
                    lastTime = cursor.l("last_time"),
                    lastText = cursor.s("last_text").ifBlank { cursor.s("last_big_text") }
                )
            }
        }
        return result
    }

    fun getMessages(appName: String, title: String, search: String = "", limit: Int = 600): List<NotificationRecord> {
        val result = mutableListOf<NotificationRecord>()
        val args = mutableListOf(appName, title)
        val searchSql = if (search.isBlank()) "" else {
            args += likeArg(search)
            args += likeArg(search)
            "AND (text LIKE ? ESCAPE '\\' OR big_text LIKE ? ESCAPE '\\')"
        }
        val sql = """
            SELECT * FROM notifications
            WHERE app_name = ? AND title = ? $searchSql
            ORDER BY post_time ASC, id ASC
            LIMIT $limit
        """.trimIndent()
        db.rawQuery(sql, args.toTypedArray()).use { cursor ->
            while (cursor.moveToNext()) result += cursor.toRecord()
        }
        return result
    }

    fun cleanupDuplicateNotifications(mode: Int = prefs.dedupMode): Int {
        var deleted = 0
        val database = db
        database.beginTransaction()
        try {
            // Safe cleanup: exact duplicate rows only.
            deleted += database.delete(
                "notifications",
                """
                id NOT IN (
                    SELECT MIN(id)
                    FROM notifications
                    GROUP BY package_name, title, text, big_text, sub_text, info_text, channel_id, post_time, notif_when
                )
                """.trimIndent(),
                null
            )

            // Normal cleanup: pembaruan notifikasi yang sama (isi + sbn_key + notif_when).
            // notif_when wajib ada di GROUP BY; tanpanya pesan berulang di hari lain ikut terhapus.
            if (mode >= AppPrefs.DEDUP_NORMAL) {
                deleted += database.delete(
                    "notifications",
                    """
                    sbn_key != '' AND id NOT IN (
                        SELECT MIN(id)
                        FROM notifications
                        WHERE sbn_key != ''
                        GROUP BY package_name, title, text, big_text, sub_text, info_text, channel_id, sbn_key, notif_when
                    )
                    """.trimIndent(),
                    null
                )
            }

            // Aggressive cleanup: paket + judul + teks sama dalam satu bucket waktu (sejalan dengan lapis 4 saat capture).
            // Bucket bersifat kasar: dua salinan yang jatuh di batas bucket bisa lolos.
            if (mode >= AppPrefs.DEDUP_AGGRESSIVE) {
                val bucket = (prefs.dedupWindowMs / 1000L).coerceAtLeast(5L)
                deleted += database.delete(
                    "notifications",
                    """
                    id NOT IN (
                        SELECT MIN(id)
                        FROM notifications
                        GROUP BY package_name, title, text, big_text, (post_time / ($bucket * 1000))
                    )
                    """.trimIndent(),
                    null
                )
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
        return deleted
    }

    fun getDashboardStats(): DashboardStats {
        val totalNotifications = db.compileStatement("SELECT COUNT(*) FROM notifications").simpleQueryForLong().toInt()
        val totalThreads = db.compileStatement("SELECT COUNT(*) FROM (SELECT 1 FROM notifications GROUP BY title, app_name) AS t").simpleQueryForLong().toInt()
        val totalApps = db.compileStatement("SELECT COUNT(*) FROM (SELECT 1 FROM notifications GROUP BY package_name) AS t").simpleQueryForLong().toInt()
        return DashboardStats(totalNotifications, totalThreads, totalApps)
    }

    fun getDiagnosticInfo(listenerEnabled: Boolean, batteryExempt: Boolean): DiagnosticInfo {
        val stats = getDashboardStats()
        return DiagnosticInfo(
            listenerEnabled = listenerEnabled,
            batteryExempt = batteryExempt,
            totalNotifications = stats.totalNotifications,
            totalThreads = stats.totalThreads,
            totalApps = stats.totalApps,
            lastCaptureAt = prefs.lastCaptureAt,
            lastSavedAt = prefs.lastSavedAt,
            lastSkipAt = prefs.lastSkipAt,
            lastSkipReason = prefs.lastSkipReason,
            lastListenerConnectedAt = prefs.lastListenerConnectedAt,
            lastListenerDisconnectedAt = prefs.lastListenerDisconnectedAt,
            lastWatchdogTickAt = prefs.lastWatchdogTickAt,
            lastWatchdogStartAt = prefs.lastWatchdogStartAt,
            lastHeartbeatAt = prefs.lastHeartbeatAt,
            lastSelfHealAt = prefs.lastSelfHealAt,
            lastServiceStartFailureAt = prefs.lastServiceStartFailureAt,
            lastServiceStartFailureReason = prefs.lastServiceStartFailureReason,
            dedupMode = prefs.dedupModeLabel(),
            dedupWindowMs = prefs.dedupWindowMs,
            ignoreGroupSummary = prefs.ignoreGroupSummary,
            parseMessagingStyle = prefs.parseMessagingStyle,
            captureOngoing = prefs.captureOngoing,
            keepAliveEnabled = prefs.keepAliveEnabled,
            aggressiveSelfHeal = prefs.aggressiveSelfHeal,
            debugLogging = prefs.debugLogging,
            retentionDays = prefs.retentionDays
        )
    }

    fun getObservedApps(): List<AppRule> {
        val apps = linkedMapOf<String, AppRule>()
        db.rawQuery(
            """
            SELECT package_name, MAX(app_name) AS app_name, COUNT(*) AS count_items
            FROM notifications
            GROUP BY package_name
            ORDER BY app_name COLLATE NOCASE ASC
            """.trimIndent(),
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val pkg = cursor.s("package_name")
                apps[pkg] = AppRule(
                    packageName = pkg,
                    appName = cursor.s("app_name"),
                    mode = getRuleMode(pkg),
                    count = cursor.i("count_items")
                )
            }
        }
        db.rawQuery("SELECT package_name, app_name, mode FROM app_rules ORDER BY app_name COLLATE NOCASE ASC", null).use { cursor ->
            while (cursor.moveToNext()) {
                val pkg = cursor.s("package_name")
                if (!apps.containsKey(pkg)) apps[pkg] = AppRule(pkg, cursor.s("app_name"), cursor.i("mode"), 0)
            }
        }
        return apps.values.toList()
    }

    fun setRule(packageName: String, appName: String, mode: Int) {
        val values = ContentValues().apply {
            put("package_name", packageName)
            put("app_name", appName.ifBlank { getAppName(packageName) })
            put("mode", mode)
            put("updated_at", System.currentTimeMillis())
        }
        db.insertWithOnConflict("app_rules", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getRuleMode(packageName: String): Int {
        db.rawQuery("SELECT mode FROM app_rules WHERE package_name = ? LIMIT 1", arrayOf(packageName)).use { cursor ->
            return if (cursor.moveToFirst()) cursor.i("mode") else AppRule.MODE_NORMAL
        }
    }

    fun isAllowedByRules(mode: Int): Boolean {
        return if (prefs.whitelistMode) mode == AppRule.MODE_ALLOW else mode != AppRule.MODE_BLOCK
    }

    fun getRuntimeLogs(level: String? = null, query: String = "", limit: Int = 250): List<RuntimeLogEntry> {
        val logs = mutableListOf<RuntimeLogEntry>()
        val where = mutableListOf<String>()
        val args = mutableListOf<String>()
        val cleanLevel = level?.uppercase()?.takeIf { it in setOf("INFO", "WARN", "ERROR") }
        if (cleanLevel != null) {
            where += "level = ?"
            args += cleanLevel
        }
        val cleanQuery = query.trim()
        if (cleanQuery.isNotEmpty()) {
            where += "(tag LIKE ? ESCAPE '\\' OR message LIKE ? ESCAPE '\\' OR level LIKE ? ESCAPE '\\')"
            val like = likeArg(cleanQuery)
            args += like
            args += like
            args += like
        }
        val sql = buildString {
            append("SELECT * FROM runtime_logs ")
            if (where.isNotEmpty()) append("WHERE ").append(where.joinToString(" AND ")).append(' ')
            append("ORDER BY time DESC LIMIT ?")
        }
        args += limit.coerceIn(50, 1000).toString()
        db.rawQuery(sql, args.toTypedArray()).use { cursor ->
            while (cursor.moveToNext()) {
                logs += RuntimeLogEntry(cursor.l("id"), cursor.l("time"), cursor.s("level"), cursor.s("tag"), cursor.s("message"))
            }
        }
        return logs
    }

    fun deleteThread(appName: String, title: String): Int {
        return db.delete("notifications", "app_name = ? AND title = ?", arrayOf(appName, title))
    }

    fun clearRuntimeLogs() {
        db.delete("runtime_logs", null, null)
    }

    fun pruneOldIfNeeded() {
        vacuumIfNeeded()
        val now = System.currentTimeMillis()
        if (now - prefs.lastPruneAt < 12L * 60L * 60L * 1000L) return
        pruneOld()
        prefs.lastPruneAt = now
    }

    /** Dipanggil dari thread database. Sekali setelah migrasi v5; jangan diulang tiap tick watchdog bila gagal. */
    private fun vacuumIfNeeded() {
        if (!prefs.needsVacuum) return
        prefs.needsVacuum = false
        val file = context.getDatabasePath(AppDb.DB_NAME)
        val before = file.length()
        runCatching {
            db.execSQL("VACUUM")
            // Pada mode WAL, ukuran file utama baru berubah setelah checkpoint.
            db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
        }.onSuccess {
            RuntimeLogger.i(
                context, "DB",
                L.t("VACUUM selesai: ${before / 1024} KB menjadi ${file.length() / 1024} KB", "VACUUM done: ${before / 1024} KB to ${file.length() / 1024} KB"),
                always = true
            )
        }.onFailure { RuntimeLogger.e(context, "DB", L.t("VACUUM gagal", "VACUUM failed"), it) }
    }

    fun pruneOld(): Int {
        val cutoff = System.currentTimeMillis() - prefs.retentionDays * 24L * 60L * 60L * 1000L
        return db.delete("notifications", "post_time < ?", arrayOf(cutoff.toString()))
    }

    /**
     * Aturan duplikat, berlapis menurut mode (tiap mode menambah satu lapis):
     *  - SAFE       : (1) kirim ulang persis: isi + post_time + notif_when sama
     *                 (2) pembaruan notifikasi yang sama: isi + sbn_key + notif_when sama
     *  - NORMAL     : + (3) isi sama persis tertangkap dalam jendela waktu, kunci boleh beda
     *  - AGGRESSIVE : + (4) dalam jendela waktu, cukup paket + judul + teks sama
     *                 (abaikan channel, sub_text, info_text)
     *
     * sbn_key TIDAK pernah dipakai sendirian tanpa notif_when: aplikasi chat memakai kunci
     * yang sama untuk satu percakapan, jadi "ok" hari ini dan "ok" besok akan salah dibuang.
     */
    private fun isDuplicateCandidate(
        database: SQLiteDatabase,
        packageName: String,
        title: String,
        text: String,
        bigText: String,
        subText: String,
        infoText: String,
        channelId: String,
        sbnKey: String,
        postTime: Long,
        notificationWhen: Long,
        capturedAt: Long
    ): Boolean {
        val mode = prefs.dedupMode
        val strict = "package_name = ? AND title = ? AND text = ? AND big_text = ? AND sub_text = ? AND info_text = ? AND channel_id = ?"
        val strictArgs = listOf(packageName, title, text, bigText, subText, infoText, channelId)
        val windowStart = (capturedAt - prefs.dedupWindowMs).toString()

        val clauses = mutableListOf<String>()
        val args = mutableListOf<String>()

        // (1) kirim ulang persis
        clauses += "($strict AND post_time = ? AND notif_when = ?)"
        args += strictArgs
        args += postTime.toString()
        args += notificationWhen.toString()

        // (2) pembaruan notifikasi yang sama
        if (sbnKey.isNotBlank()) {
            clauses += "($strict AND sbn_key = ? AND notif_when = ?)"
            args += strictArgs
            args += sbnKey
            args += notificationWhen.toString()
        }

        // (3) salinan hampir bersamaan, isi persis sama
        if (mode >= AppPrefs.DEDUP_NORMAL) {
            clauses += "($strict AND captured_at >= ?)"
            args += strictArgs
            args += windowStart
        }

        // (4) salinan hampir bersamaan, kecocokan longgar
        if (mode >= AppPrefs.DEDUP_AGGRESSIVE) {
            clauses += "(package_name = ? AND title = ? AND text = ? AND big_text = ? AND captured_at >= ?)"
            args += listOf(packageName, title, text, bigText)
            args += windowStart
        }

        val sql = "SELECT id FROM notifications WHERE ${clauses.joinToString(" OR ")} LIMIT 1"
        database.rawQuery(sql, args.toTypedArray()).use { cursor -> return cursor.moveToFirst() }
    }

    @Suppress("DEPRECATION")
    private fun parseMessagingText(extras: Bundle): String {
        val items = extras.getParcelableArray(Notification.EXTRA_MESSAGES) ?: return ""
        val lines = mutableListOf<String>()
        for (item in items) {
            val bundle = item as? Bundle ?: continue
            val text = TextCleaner.clean(bundle.getCharSequence("text"), 1800)
            if (text.isBlank()) continue
            val senderObj = runCatching { bundle.get("sender") }.getOrNull()
            val sender = if (senderObj is CharSequence) TextCleaner.clean(senderObj, 300) else ""
            lines += if (sender.isNotBlank()) "$sender: $text" else text
        }
        return lines.joinToString("\n").take(4000)
    }

    /** Escape % dan _ agar pencarian memakai teks apa adanya (dipasangkan dengan ESCAPE '\\' di SQL). */
    private fun likeArg(value: String): String =
        "%" + value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"

    private fun getAppName(packageName: String): String {
        return runCatching {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= 33) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(info).toString()
        }.getOrDefault(packageName)
    }

    private fun Cursor.toRecord(): NotificationRecord {
        return NotificationRecord(
            id = l("id"),
            packageName = s("package_name"),
            appName = s("app_name"),
            title = s("title"),
            text = s("text"),
            bigText = s("big_text"),
            subText = s("sub_text"),
            infoText = s("info_text"),
            category = s("category"),
            channelId = s("channel_id"),
            sbnKey = s("sbn_key"),
            groupKey = s("group_key"),
            postTime = l("post_time"),
            notificationWhen = l("notif_when"),
            capturedAt = l("captured_at"),
            isOngoing = i("is_ongoing") == 1,
            isClearable = i("is_clearable") == 1,
            priority = i("priority"),
            hash = s("hash"),
            raw = s("raw")
        )
    }

    private fun Cursor.s(column: String): String = getString(getColumnIndexOrThrow(column)) ?: ""
    private fun Cursor.i(column: String): Int = getInt(getColumnIndexOrThrow(column))
    private fun Cursor.l(column: String): Long = getLong(getColumnIndexOrThrow(column))
}

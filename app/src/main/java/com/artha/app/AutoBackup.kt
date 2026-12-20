/*
 * Artha - AutoBackup.kt
 *
 * Saves a .mbak backup into a folder you choose, daily or weekly, and keeps the last few.
 * Also the once-a-month summary notification.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object AutoBackup {
    const val KEEP = 5
    private const val PREFIX = "Artha_Backup_"

    /** True when a backup is due: [freq] 1 is daily, 2 is weekly; a little slack lets a daily alarm that fires a minute early still count. */
    fun due(freq: Int, last: Long, now: Long): Boolean {
        if (freq <= 0) return false
        if (last == 0L) return true
        val gap = (if (freq == 1) 1L else 7L) * 86_400_000L - 3_600_000L
        return now - last >= gap
    }

    /** Which of the backup files in [names] to delete so only the newest [keep] stay. Other files are never touched. */
    fun prune(names: List<String>, keep: Int): List<String> =
        names.filter { it.startsWith(PREFIX) && it.endsWith(".mbak") }.sortedDescending().drop(keep)

    fun runIfDue(ctx: Context) {
        val p = Prefs(ctx)
        if (p.backupTree.isBlank() || !due(p.backupFreq, p.backupLast, System.currentTimeMillis())) return
        run(ctx)
    }

    /** Writes a backup now. Returns a short message for the person. */
    fun run(ctx: Context): String {
        val p = Prefs(ctx)
        if (p.backupTree.isBlank()) return "Choose a folder first"
        return try {
            val tree = Uri.parse(p.backupTree)
            val res = ctx.contentResolver
            val treeId = DocumentsContract.getTreeDocumentId(tree)
            val root = DocumentsContract.buildDocumentUriUsingTree(tree, treeId)
            val name = PREFIX + SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.ENGLISH).format(Date()) + ".mbak"
            val doc = DocumentsContract.createDocument(res, root, "application/octet-stream", name) ?: return "Couldn't write to that folder"
            res.openOutputStream(doc)!!.use { it.write(MbakCodec.exportText(Db.get(ctx)).toByteArray()) }
            p.backupLast = System.currentTimeMillis()
            val found = ArrayList<Pair<String, String>>()
            res.query(
                DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeId),
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null
            )?.use { c -> while (c.moveToNext()) found += (c.getString(0) ?: "") to (c.getString(1) ?: "") }
            val drop = prune(found.map { it.second }, KEEP).toSet()
            found.filter { it.second in drop }.forEach {
                runCatching { DocumentsContract.deleteDocument(res, DocumentsContract.buildDocumentUriUsingTree(tree, it.first)) }
            }
            "Backup saved"
        } catch (e: Exception) {
            "Couldn't write to that folder. Choose it again."
        }
    }
}

/** Once a month, early in the month, a quiet note on how the month before went. */
object MonthlySummary {
    fun text(spent: Long, earned: Long, top: String?): String =
        "You spent ${Money.fmt(spent)} and received ${Money.fmt(earned)}." + if (top != null) " Most of it went on $top." else ""

    fun maybe(ctx: Context) {
        if (!Prefs(ctx).monthlySummary) return
        if (Calendar.getInstance().get(Calendar.DAY_OF_MONTH) > 3) return
        val sp = ctx.getSharedPreferences("artha_alerts", Context.MODE_PRIVATE)
        val key = "sum_" + SimpleDateFormat("yyyyMM", Locale.ENGLISH).format(Date(Dates.monthStart(-1)))
        if (sp.getBoolean(key, false)) return
        val db = Db.get(ctx)
        val from = Dates.monthStart(-1)
        val to = Dates.monthStart(0)
        val (inc, exp) = db.monthTotals(from, to)
        sp.edit().putBoolean(key, true).apply()
        if (inc == 0L && exp == 0L) return
        val topId = db.categoryTotals(from, to, EXPENSE).firstOrNull()?.first
        val top = db.categories().firstOrNull { it.id == topId }?.name
        Alerts.notify(ctx, "summary", "Monthly summary", 4, Dates.monthLabel(-1) + " in review", text(exp, inc, top))
    }
}

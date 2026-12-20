/*
 * Artha - Export.kt
 *
 * Spreadsheet (CSV) and PDF exports, shared through the phone's share sheet, plus the Export dialog.
 * Files are built on the phone and handed straight to the app you choose. Nothing is uploaded by Artha.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Color as AColor
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object Exports {
    /** One CSV cell, quoted when it holds a comma, quote or line break. */
    fun cell(s: String): String {
        val t = if (s.isNotEmpty() && s[0] in "=+-@") "'$s" else s // stops spreadsheets running a note as a formula
        return if (t.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + t.replace("\"", "\"\"") + "\"" else t
    }

    private fun rupees(p: Long): String = "%d.%02d".format(p / 100, p % 100)

    fun csv(recs: List<Rec>, account: (Long) -> String, category: (Long) -> String): String {
        val day = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH)
        val clock = SimpleDateFormat("HH:mm", Locale.ENGLISH)
        val sb = StringBuilder("Date,Time,Type,Amount,Category,Account,To account,Note,Tags\n")
        for (r in recs) {
            val d = Date(r.time)
            sb.append(
                listOf(
                    day.format(d), clock.format(d),
                    when (r.type) { INCOME -> "Income"; EXPENSE -> "Expense"; else -> "Transfer" },
                    rupees(r.amount), category(r.categoryId), account(r.accountId),
                    if (r.toAccountId != 0L) account(r.toAccountId) else "", r.note, Tags.of(r.note).joinToString(" ")
                ).joinToString(",") { cell(it) }
            ).append('\n')
        }
        return sb.toString()
    }

    private fun exportsDir(ctx: Context) = File(ctx.cacheDir, "exports").also { it.mkdirs(); it.listFiles()?.forEach { f -> f.delete() } }

    fun csvFile(ctx: Context, db: Db, from: Long, to: Long): File {
        val acc = db.accounts().associate { it.id to it.name }
        val cat = db.categories().associate { it.id to it.name }
        val f = File(exportsDir(ctx), "Artha_Transactions_" + SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date()) + ".csv")
        f.writeText("\uFEFF" + csv(db.records(from, to), { acc[it] ?: "" }, { cat[it] ?: "" }))
        return f
    }

    /** A one-page monthly report: totals, where the money went and the biggest expenses. */
    fun pdfFile(ctx: Context, db: Db, offset: Int): File {
        val from = Dates.monthStart(offset)
        val to = Dates.monthStart(offset + 1)
        val recs = db.records(from, to)
        val inc = recs.filter { it.type == INCOME }.sumOf { it.amount }
        val exp = recs.filter { it.type == EXPENSE }.sumOf { it.amount }
        val cats = db.categories().associate { it.id to it.name }
        val byCat = db.categoryTotals(from, to, EXPENSE).take(8)
        val biggest = recs.filter { it.type == EXPENSE }.sortedByDescending { it.amount }.take(10)

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val cv = page.canvas
        val ink = AColor.rgb(45, 33, 33)
        val soft = AColor.rgb(120, 105, 100)
        val maroon = AColor.rgb(110, 30, 45)
        val gold = AColor.rgb(200, 150, 50)
        fun paint(size: Float, color: Int, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size; this.color = color; typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        cv.drawRect(0f, 0f, 595f, 96f, Paint().apply { color = maroon })
        cv.drawText("Artha", 40f, 46f, paint(26f, AColor.WHITE, true))
        cv.drawText(Dates.monthLabel(offset) + " report", 40f, 74f, paint(15f, AColor.rgb(245, 225, 200)))

        var y = 140f
        val label = paint(11f, soft)
        val big = paint(20f, ink, true)
        cv.drawText("Spent", 40f, y, label); cv.drawText("Earned", 230f, y, label); cv.drawText("Left over", 420f, y, label)
        cv.drawText(Money.fmt(exp), 40f, y + 26f, paint(20f, AColor.rgb(180, 50, 50), true))
        cv.drawText(Money.fmt(inc), 230f, y + 26f, paint(20f, AColor.rgb(40, 130, 80), true))
        cv.drawText((if (inc >= exp) "" else "-") + Money.fmt(kotlin.math.abs(inc - exp)), 420f, y + 26f, big)

        y += 80f
        cv.drawText("Where it went", 40f, y, paint(14f, ink, true))
        y += 12f
        val top = byCat.firstOrNull()?.second?.coerceAtLeast(1L) ?: 1L
        for ((id, sum) in byCat) {
            y += 26f
            cv.drawText((cats[id] ?: "Other").take(24), 40f, y, paint(12f, ink))
            val w = 230f * sum / top
            cv.drawRoundRect(190f, y - 11f, 190f + w.coerceAtLeast(3f), y + 3f, 4f, 4f, Paint().apply { color = gold })
            cv.drawText(Money.fmt(sum), 430f, y, paint(12f, ink))
        }
        if (byCat.isEmpty()) { y += 26f; cv.drawText("No expenses this month.", 40f, y, paint(12f, soft)) }

        y += 50f
        cv.drawText("Biggest expenses", 40f, y, paint(14f, ink, true))
        y += 12f
        for (r in biggest) {
            y += 24f
            cv.drawText(Dates.dayShort(r.time), 40f, y, paint(11f, soft))
            cv.drawText((r.note.ifBlank { cats[r.categoryId] ?: "Expense" }).take(36), 140f, y, paint(12f, ink))
            cv.drawText(Money.fmt(r.amount), 430f, y, paint(12f, ink))
        }
        cv.drawText("Made on your phone by Artha. Nothing was uploaded.", 40f, 810f, paint(10f, soft))
        doc.finishPage(page)
        val f = File(exportsDir(ctx), "Artha_Report_" + SimpleDateFormat("yyyy-MM", Locale.ENGLISH).format(Date(from)) + ".pdf")
        f.outputStream().use { doc.writeTo(it) }
        doc.close()
        return f
    }

    fun share(ctx: Context, f: File, mime: String) {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
fun ExportDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val c = Artha.c
    val scope = rememberCoroutineScope()
    var kind by remember { mutableStateOf(0) }       // 0 spreadsheet, 1 PDF
    var period by remember { mutableLongStateOf(1L) } // CSV: 1..5, PDF: 1..12 months back
    var busy by remember { mutableStateOf(false) }
    val csvPeriods = listOf(1L to "This month", 2L to "Last month", 3L to "Last 3 months", 4L to "This year", 5L to "All time")
    val months = (0..11).map { (it + 1).toLong() to Dates.monthLabel(-it) }
    val options = if (kind == 0) csvPeriods else months
    AlertDialog(
        onDismissRequest = onClose, containerColor = c.surfaceRaised, shape = RoundedCornerShape(Radius.xl),
        title = { Text("Export", style = ArthaType.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Segmented(listOf("Spreadsheet", "PDF report"), kind, { kind = it; period = 1L })
                PickerRow(if (kind == 0) "Period" else "Month", options.firstOrNull { it.first == period }?.second ?: "", options, { period = it })
                Text(
                    if (kind == 0) "A CSV file you can open in Excel or Sheets." else "A one-page summary of the month.",
                    style = ArthaType.label, color = c.ink400
                )
                Text("You pick the app to send it to. Artha uploads nothing.", style = ArthaType.label, color = c.ink400)
            }
        },
        confirmButton = {
            ArthaButton(if (busy) "Preparing" else "Share", {
                if (busy) return@ArthaButton
                busy = true
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        runCatching {
                            if (kind == 0) {
                                val (f, t) = when (period) {
                                    1L -> Dates.monthStart(0) to Dates.monthStart(1)
                                    2L -> Dates.monthStart(-1) to Dates.monthStart(0)
                                    3L -> Dates.monthStart(-2) to Dates.monthStart(1)
                                    4L -> Dates.yearStart(0) to Dates.yearStart(1)
                                    else -> 0L to Long.MAX_VALUE
                                }
                                Exports.csvFile(ctx, Store.db, f, t) to "text/csv"
                            } else Exports.pdfFile(ctx, Store.db, -(period.toInt() - 1)) to "application/pdf"
                        }
                    }
                    busy = false
                    res.onSuccess { (file, mime) -> Exports.share(ctx, file, mime); onClose() }
                        .onFailure { toast(ctx, "Couldn't prepare the file") }
                }
            }, style = BtnStyle.Text)
        },
        dismissButton = { ArthaButton("Cancel", onClose, style = BtnStyle.Text) }
    )
}

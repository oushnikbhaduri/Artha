/*
 * Artha - Statement.kt
 *
 * Reads a bank statement (CSV or Excel .xlsx) into transactions, entirely on the phone. Banks lay statements
 * out differently, so the header row is searched for known column names (date, narration, debit, credit,
 * balance, reference). When that fails the person maps the columns once and Artha remembers it per account.
 * Pure logic with no Android dependencies, so it is covered by unit tests.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import java.io.ByteArrayInputStream
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory
import kotlin.math.abs
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler

/** One transaction read from a statement. [amount] is positive paise. */
data class StmtRow(val time: Long, val amount: Long, val debit: Boolean, val desc: String, val ref: String, val balance: Long)

/** Which column holds what, as zero-based indexes (-1 means not present). [first] is the first data row. */
data class StmtLayout(
    val first: Int, val date: Int, val desc: Int, val debit: Int, val credit: Int,
    val amount: Int, val marker: Int, val balance: Int, val ref: Int
) {
    val usable get() = date >= 0 && (debit >= 0 || credit >= 0 || amount >= 0)

    fun encode() = listOf(first, date, desc, debit, credit, amount, marker, balance, ref).joinToString(",")

    companion object {
        val EMPTY = StmtLayout(0, -1, -1, -1, -1, -1, -1, -1, -1)

        fun decode(s: String): StmtLayout? {
            val p = s.split(",").mapNotNull { it.trim().toIntOrNull() }
            return if (p.size == 9) StmtLayout(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8]) else null
        }
    }
}

object Statement {
    class Unsupported(message: String) : Exception(message)

    // ------------------------------------------------------------ reading files

    /** Reads CSV text or an .xlsx file into rows of cells. */
    fun read(bytes: ByteArray): List<List<String>> {
        fun b(i: Int) = if (i < bytes.size) bytes[i].toInt() and 0xFF else -1
        return when {
            b(0) == '%'.code && b(1) == 'P'.code ->
                throw Unsupported("PDF statements can't be read. In your bank app, download the statement as Excel (.xlsx) or CSV instead.")
            b(0) == 0xD0 && b(1) == 0xCF ->
                throw Unsupported("This is an old Excel (.xls) or password-protected file. Save it as .xlsx or CSV and try again.")
            b(0) == 'P'.code && b(1) == 'K'.code -> readXlsx(bytes)
            else -> readCsv(String(bytes, Charsets.UTF_8))
        }
    }

    fun readCsv(text0: String): List<List<String>> {
        val text = text0.removePrefix("\uFEFF")
        val sample = text.lineSequence().take(30).joinToString("\n")
        val delim = listOf(',', ';', '\t', '|').maxByOrNull { d -> sample.count { it == d } } ?: ','
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val f = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (quoted) {
                if (ch == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') { f.append('"'); i++ } else quoted = false
                } else {
                    f.append(ch)
                }
            } else if (ch == '"') {
                quoted = true
            } else if (ch == delim) {
                row.add(clean(f.toString())); f.setLength(0)
            } else if (ch == '\n') {
                row.add(clean(f.toString())); f.setLength(0)
                rows.add(row); row = ArrayList()
            } else if (ch != '\r') {
                f.append(ch)
            }
            i++
        }
        if (f.isNotEmpty() || row.isNotEmpty()) { row.add(clean(f.toString())); rows.add(row) }
        return rows.filter { r -> r.any { it.isNotEmpty() } }
    }

    /** Trims, and removes the ="123" and '123 wrappers some banks put around numbers. */
    private fun clean(s: String): String = s.trim().removePrefix("=").trim('"').removePrefix("'").trim()

    fun readXlsx(bytes: ByteArray): List<List<String>> {
        val parts = HashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { z ->
            var e = z.nextEntry
            while (e != null) {
                val n = e.name
                if (n == "xl/sharedStrings.xml" || (n.startsWith("xl/worksheets/sheet") && n.endsWith(".xml"))) parts[n] = z.readBytes()
                e = z.nextEntry
            }
        }
        val sheet = parts.keys.filter { it.startsWith("xl/worksheets/") }.minOrNull()
            ?: throw Unsupported("Couldn't find a sheet in this Excel file.")
        val shared = SharedHandler()
        parts["xl/sharedStrings.xml"]?.let { sax(it, shared) }
        val h = SheetHandler(shared.items)
        sax(parts.getValue(sheet), h)
        return h.rows.map { r -> r.map { clean(it) } }.filter { r -> r.any { it.isNotEmpty() } }
    }

    private fun sax(bytes: ByteArray, h: DefaultHandler) {
        val f = SAXParserFactory.newInstance()
        f.isNamespaceAware = false
        f.newSAXParser().parse(ByteArrayInputStream(bytes), h)
    }

    private fun local(q: String?) = (q ?: "").substringAfter(':')

    private fun colIndex(ref: String): Int {
        var n = 0
        var any = false
        for (ch in ref) {
            if (ch.isLetter()) { n = n * 26 + (ch.uppercaseChar() - 'A' + 1); any = true } else break
        }
        return if (any) n - 1 else -1
    }

    private class SharedHandler : DefaultHandler() {
        val items = ArrayList<String>()
        private val sb = StringBuilder()
        private var inT = false
        private var skip = 0

        override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
            when (local(qName)) {
                "si" -> sb.setLength(0)
                "t" -> if (skip == 0) inT = true
                "rPh" -> skip++
            }
        }

        override fun characters(ch: CharArray?, start: Int, length: Int) {
            if (inT && ch != null) sb.append(ch, start, length)
        }

        override fun endElement(uri: String?, localName: String?, qName: String?) {
            when (local(qName)) {
                "t" -> inT = false
                "rPh" -> skip--
                "si" -> items.add(sb.toString())
            }
        }
    }

    private class SheetHandler(private val shared: List<String>) : DefaultHandler() {
        val rows = ArrayList<List<String>>()
        private var cur: ArrayList<String>? = null
        private var col = 0
        private var type = ""
        private var v = ""
        private var t = ""
        private val sb = StringBuilder()
        private var inText = false

        override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
            when (local(qName)) {
                "row" -> cur = ArrayList()
                "c" -> {
                    val c = colIndex(attributes?.getValue("r") ?: "")
                    col = if (c >= 0) c else (cur?.size ?: 0)
                    type = attributes?.getValue("t") ?: ""
                    v = ""; t = ""
                }
                "v", "t" -> { inText = true; sb.setLength(0) }
            }
        }

        override fun characters(ch: CharArray?, start: Int, length: Int) {
            if (inText && ch != null) sb.append(ch, start, length)
        }

        override fun endElement(uri: String?, localName: String?, qName: String?) {
            when (local(qName)) {
                "v" -> { v = sb.toString(); inText = false }
                "t" -> { t += sb.toString(); inText = false }
                "c" -> {
                    val row = cur ?: return
                    val value = when (type) {
                        "s" -> v.trim().toIntOrNull()?.let { shared.getOrNull(it) } ?: ""
                        "inlineStr" -> t
                        else -> v
                    }
                    while (row.size < col) row.add("")
                    if (row.size == col) row.add(value) else row[col] = value
                }
                "row" -> { cur?.let { rows.add(it) }; cur = null }
            }
        }
    }

    // ------------------------------------------------------------ finding the columns

    private val markers = setOf("drcr", "crdr", "debitcredit", "creditdebit", "type", "txntype", "transactiontype", "cdindicator", "dc", "cd")
    private val dateNames = setOf("date", "txndate", "transactiondate", "trandate", "postingdate", "transdate", "transactiondatetime", "bookingdate")

    private fun norm(s: String) = s.lowercase().filter { it.isLetter() }

    /** Looks for the header row in the first rows and returns the column layout, or null when none is recognised. */
    fun detect(rows: List<List<String>>): StmtLayout? {
        for (i in 0 until minOf(rows.size, 60)) {
            headerLayout(rows[i], i + 1)?.let { return it }
        }
        return null
    }

    private fun headerLayout(cells: List<String>, first: Int): StmtLayout? {
        var date = -1; var valueDate = -1; var desc = -1; var debit = -1; var credit = -1
        var amount = -1; var marker = -1; var balance = -1; var ref = -1
        cells.forEachIndexed { i, raw ->
            val n = norm(raw)
            if (n.isEmpty()) return@forEachIndexed
            when {
                n in markers -> if (marker < 0) marker = i
                n in dateNames -> if (date < 0) date = i
                n.startsWith("value") || n == "valdate" -> if (valueDate < 0) valueDate = i
                n.contains("balance") -> if (balance < 0) balance = i
                n.contains("narration") || n.contains("description") || n.contains("particular") || n.contains("remark") ||
                    n == "details" || n.contains("transactiondetails") -> if (desc < 0) desc = i
                n.contains("withdraw") || n.contains("debit") || n == "dr" -> if (debit < 0) debit = i
                n.contains("deposit") || n.contains("credit") || n == "cr" -> if (credit < 0) credit = i
                n == "amount" || n == "amountinr" || n == "amountrs" || n == "transactionamount" || n == "txnamount" -> if (amount < 0) amount = i
                n.contains("chq") || n.contains("cheque") || n.contains("utr") || n.contains("reference") || n.startsWith("ref") -> if (ref < 0) ref = i
            }
        }
        if (date < 0) date = valueDate
        val found = listOf(date, desc, debit, credit, amount, balance, ref).count { it >= 0 }
        val layout = StmtLayout(first, date, desc, debit, credit, amount, marker, balance, ref)
        return if (layout.usable && found >= 3) layout else null
    }

    /** Moves [StmtLayout.first] to the first row whose date column holds a real date. */
    fun locate(rows: List<List<String>>, l: StmtLayout): StmtLayout {
        if (l.date < 0) return l
        val i = rows.indexOfFirst { r -> l.date in r.indices && parseDate(r[l.date]) != null }
        return if (i >= 0) l.copy(first = i) else l
    }

    // ------------------------------------------------------------ reading the rows

    fun parse(rows: List<List<String>>, l: StmtLayout): List<StmtRow> {
        val out = ArrayList<StmtRow>()
        for (i in l.first until rows.size) {
            val r = rows[i]
            fun cell(c: Int) = if (c in r.indices) r[c].trim() else ""
            val time = parseDate(cell(l.date)) ?: continue
            var amount: Long
            var debit: Boolean
            if (l.debit >= 0 || l.credit >= 0) {
                val d = abs(amountOf(cell(l.debit)) ?: 0L)
                val c = abs(amountOf(cell(l.credit)) ?: 0L)
                when {
                    d != 0L -> { amount = d; debit = true }
                    c != 0L -> { amount = c; debit = false }
                    else -> continue
                }
            } else if (l.amount >= 0) {
                val a = amountOf(cell(l.amount)) ?: continue
                if (a == 0L) continue
                amount = abs(a)
                val m = cell(l.marker).lowercase()
                debit = when {
                    m.contains("deposit") || m.startsWith("c") -> false
                    m.startsWith("d") || m.contains("withdraw") -> true
                    else -> a < 0
                }
            } else {
                continue
            }
            val ref = cell(l.ref).trim()
            out.add(
                StmtRow(
                    time, amount, debit, cell(l.desc).replace(Regex("\\s+"), " "),
                    if (ref.length >= 6 && ref.any { it in '1'..'9' || it.isLetter() }) ref else "",
                    amountOf(cell(l.balance)) ?: 0L
                )
            )
        }
        return out
    }

    /** An amount such as "1,234.50", "(500)", "Rs. 99 Dr" or "-12.5" in signed paise: debits and brackets are negative. */
    fun amountOf(s0: String): Long? {
        var s = s0.trim()
        if (s.isEmpty()) return null
        var neg = false
        val low = s.lowercase()
        when {
            low.endsWith("dr.") -> { neg = true; s = s.dropLast(3) }
            low.endsWith("dr") -> { neg = true; s = s.dropLast(2) }
            low.endsWith("cr.") -> s = s.dropLast(3)
            low.endsWith("cr") -> s = s.dropLast(2)
        }
        s = s.trim()
        if (s.startsWith("(") && s.endsWith(")")) { neg = true; s = s.substring(1, s.length - 1) }
        s = s.replace("₹", "").replace("INR", "", true).replace("Rs.", "", true).replace("Rs", "", true)
            .replace(",", "").replace(" ", "").trim()
        if (s.startsWith("-")) { neg = true; s = s.drop(1) }
        if (s.startsWith("+")) s = s.drop(1)
        if (s.isEmpty()) return null
        val v = Money.parse(s) ?: return null
        return if (neg) -v else v
    }

    private val dateFormats = listOf(
        "dd/MM/yyyy HH:mm:ss", "dd/MM/yyyy HH:mm", "dd-MM-yyyy HH:mm:ss", "dd-MM-yyyy HH:mm",
        "dd/MM/yyyy", "dd-MM-yyyy", "dd.MM.yyyy", "dd/MM/yy", "dd-MM-yy", "dd-MMM-yyyy", "dd-MMM-yy", "dd MMM yyyy", "dd MMM yy",
        "dd/MMM/yyyy", "d MMM yyyy", "MMM dd, yyyy", "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd", "yyyy/MM/dd",
        "dd-MMMM-yyyy", "dd MMMM yyyy", "d/M/yyyy", "d-M-yyyy"
    )

    /** Parses a date cell (day first, as Indian banks write it, or an Excel serial number). Dates with no time get 12:00. */
    fun parseDate(s0: String): Long? {
        val s = s0.trim()
        if (s.isEmpty()) return null
        if (Regex("^\\d{5}(\\.\\d+)?$").matches(s)) {
            val d = s.toDouble()
            return if (d in 20000.0..80000.0) serial(d) else null
        }
        for (f in dateFormats) {
            val sdf = SimpleDateFormat(f, Locale.ENGLISH)
            sdf.isLenient = false
            val pos = ParsePosition(0)
            val d = sdf.parse(s, pos)
            if (d != null && pos.index == s.length) {
                val cal = Calendar.getInstance().apply { time = d }
                if (cal.get(Calendar.YEAR) !in 1990..2100) continue
                if (!f.contains('H')) { cal.set(Calendar.HOUR_OF_DAY, 12); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0) }
                return cal.timeInMillis
            }
        }
        return null
    }

    private fun serial(d: Double): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = ((d - 25569.0) * 86_400_000.0).toLong() }
        val hasTime = d % 1.0 > 0.0001
        return Calendar.getInstance().apply {
            clear()
            set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), if (hasTime) utc.get(Calendar.HOUR_OF_DAY) else 12, if (hasTime) utc.get(Calendar.MINUTE) else 0, 0)
        }.timeInMillis
    }

    /** A short readable name from a statement narration, e.g. "UPI/DR/4123/SWIGGY/okaxis" gives "SWIGGY". */
    fun payee(desc: String): String {
        val skip = setOf("upi", "dr", "cr", "imps", "neft", "rtgs", "ach", "pos", "atm", "ecom", "p2a", "p2m", "p2p", "payment", "paid", "to", "from", "by", "na", "nil", "debit", "credit", "mob", "net", "bil")
        val token = desc.split('/', '-', '|', '*', ':').map { it.trim() }.firstOrNull { t ->
            t.length > 2 && t.any { it.isLetter() } && !t.contains('@') && t.count { it.isDigit() } <= 3 && t.lowercase() !in skip
        }
        return (token ?: desc).take(40)
    }

    /** "A", "B", ... "AA" for a zero-based column index. */
    fun colName(index: Int): String {
        var n = index
        val sb = StringBuilder()
        do { sb.append('A' + n % 26); n = n / 26 - 1 } while (n >= 0)
        return sb.reverse().toString()
    }
}

/*
 * Artha - StatementScreen.kt
 *
 * Importing a bank statement: pick the account, check how the columns were read (or map them once), and send
 * the new rows to Review. Rows already in Artha, from SMS or an earlier import, are left out.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Calendar

/** A statement file that has been read and is waiting for an account and a check of its columns. */
class StmtDraft(val name: String, val rows: List<List<String>>) {
    var layout by mutableStateOf(Statement.detect(rows))
    var accountId by mutableLongStateOf(0L)
    var editing by mutableStateOf(false)
}

/** Works out which statement rows are new and queues them for Review. */
object StatementImport {
    private fun key(t: Long, amount: Long, kind: Int): String {
        val c = Calendar.getInstance().apply { timeInMillis = t }
        return "${c.get(Calendar.YEAR)}-${c.get(Calendar.DAY_OF_YEAR)}|$amount|$kind"
    }

    /** The rows that Artha doesn't have yet for [accountId], by reference number first and then by day, amount and direction. */
    fun fresh(db: Db, accountId: Long, rows: List<StmtRow>): List<StmtRow> {
        if (rows.isEmpty()) return rows
        val day = 86_400_000L
        val from = rows.minOf { it.time } - day
        val to = rows.maxOf { it.time } + 2 * day
        val have = HashMap<String, Int>()
        fun add(k: String) { have[k] = (have[k] ?: 0) + 1 }
        db.records(from, to).forEach { r ->
            if (r.accountId != accountId && r.toAccountId != accountId) return@forEach
            val kind = if (r.type == TRANSFER) (if (r.accountId == accountId) EXPENSE else INCOME) else r.type
            add(key(r.time, r.amount, kind))
        }
        val tail = db.accounts().firstOrNull { it.id == accountId }?.tail?.takeLast(4) ?: ""
        db.pendingList().forEach { p ->
            val mine = p.accountId == accountId || (p.accountId == 0L && (p.tail.isEmpty() || (tail.isNotEmpty() && p.tail == tail)))
            if (mine) add(key(p.received, p.amount, if (p.debit) EXPENSE else INCOME))
        }
        val out = ArrayList<StmtRow>()
        for (r in rows) {
            if (r.ref.isNotEmpty() && db.refSeen(r.ref)) continue
            val k = key(r.time, r.amount, if (r.debit) EXPENSE else INCOME)
            val n = have[k] ?: 0
            if (n > 0) { have[k] = n - 1; continue }
            out.add(r)
        }
        return out
    }

    /** Puts [rows] in the Review queue for [accountId] and returns how many were added. */
    fun queue(db: Db, accountId: Long, rows: List<StmtRow>): Int {
        var n = 0
        val seen = HashMap<String, Int>()
        for (r in rows) {
            val base = "stmt|$accountId|${r.time}|${r.amount}|${if (r.debit) 1 else 0}|${r.ref}|${r.desc.hashCode()}"
            val k = (seen[base] ?: 0) + 1
            seen[base] = k
            val p = Pending(0, "Statement", r.desc, r.time, r.amount, r.debit, Statement.payee(r.desc), r.ref, "", r.balance, accountId)
            if (db.insertPending(p, "$base#$k")) n++
        }
        return n
    }
}

private class Field(val label: String, val get: (StmtLayout) -> Int, val set: (StmtLayout, Int) -> StmtLayout)

private val fields = listOf(
    Field("Date", { it.date }, { l, i -> l.copy(date = i) }),
    Field("Description", { it.desc }, { l, i -> l.copy(desc = i) }),
    Field("Money out (debit)", { it.debit }, { l, i -> l.copy(debit = i) }),
    Field("Money in (credit)", { it.credit }, { l, i -> l.copy(credit = i) }),
    Field("Amount, if one column", { it.amount }, { l, i -> l.copy(amount = i) }),
    Field("Debit or credit marker", { it.marker }, { l, i -> l.copy(marker = i) }),
    Field("Balance", { it.balance }, { l, i -> l.copy(balance = i) }),
    Field("Reference number", { it.ref }, { l, i -> l.copy(ref = i) })
)

@Composable
fun StatementScreen(d: StmtDraft, onClose: () -> Unit, onReview: () -> Unit) {
    val ctx = LocalContext.current
    val c = Artha.c
    val v = Store.version
    val prefs = remember { Prefs(ctx) }
    val accounts = remember(v) { Store.db.accounts() }
    var accMenu by remember { mutableStateOf(false) }
    var openField by remember { mutableIntStateOf(-1) }

    val layout = d.layout?.let { Statement.locate(d.rows, it) }
    val parsed = remember(d.layout) { layout?.let { Statement.parse(d.rows, it) } ?: emptyList() }
    val fresh = remember(parsed, d.accountId, v) {
        if (d.accountId == 0L || parsed.isEmpty()) emptyList() else StatementImport.fresh(Store.db, d.accountId, parsed)
    }
    val mapping = layout == null || d.editing
    var draftMap by remember(d.editing, d.layout) { mutableStateOf(d.layout ?: StmtLayout.EMPTY) }
    val columns = remember(d.rows) { d.rows.take(40).maxOfOrNull { it.size } ?: 0 }
    fun colLabel(i: Int): String {
        val sample = d.rows.take(12).firstNotNullOfOrNull { r -> r.getOrNull(i)?.takeIf { it.isNotBlank() } } ?: ""
        return Statement.colName(i) + if (sample.isNotEmpty()) " · " + sample.take(22) else ""
    }

    SubScreen("Import statement", onBack = onClose) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "file") {
                ArthaCard(Modifier.fillMaxWidth(), padding = 16.dp) {
                    Text(d.name, style = ArthaType.bodyStrong, color = c.ink900, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        when {
                            layout == null -> "Artha couldn't tell which column is which. Choose them below."
                            parsed.isEmpty() -> "No transactions found with these columns."
                            else -> "${parsed.size} transactions, ${Dates.dayShort(parsed.minOf { it.time })} to ${Dates.dayShort(parsed.maxOf { it.time })}"
                        },
                        style = ArthaType.label, color = c.ink600
                    )
                }
            }
            item(key = "account") {
                GroupCard("Which account is this?") {
                    Box {
                        InfoRow(
                            "Account", accounts.firstOrNull { it.id == d.accountId }?.name ?: "Choose",
                            onClick = { accMenu = true }, trailing = Ic.ChevronDown
                        )
                        ArthaSelect(
                            accMenu, "Account", accounts.map { a -> SelItem(a.id, a.name, { AccountTile(a, 36.dp) }) }, d.accountId.takeIf { it != 0L },
                            onPick = { id ->
                                accMenu = false
                                d.accountId = id
                                if (d.layout == null) StmtLayout.decode(prefs.statementLayout(id))?.let { d.layout = it }
                            },
                            onClose = { accMenu = false }
                        )
                    }
                }
            }
            if (mapping) {
                item(key = "peek") {
                    ArthaCard(Modifier.fillMaxWidth(), padding = 16.dp) {
                        SectionLabel("The first rows of your file")
                        d.rows.take(6).forEach { r ->
                            Text(
                                r.joinToString("  |  ").take(160), style = ArthaType.label, color = c.ink600,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }
                item(key = "fields") {
                    GroupCard("Which column is which?") {
                        fields.forEachIndexed { i, f ->
                            if (i > 0) Divider()
                            val idx = f.get(draftMap)
                            Box {
                                InfoRow(f.label, if (idx >= 0) colLabel(idx) else "Not used", onClick = { openField = i }, trailing = Ic.ChevronDown)
                                ArthaSelect(
                                    openField == i, f.label,
                                    listOf(SelItem(-1L, "Not used")) + (0 until columns).map { SelItem(it.toLong(), colLabel(it)) },
                                    idx.toLong(),
                                    onPick = { draftMap = f.set(draftMap, it.toInt()); openField = -1 }, onClose = { openField = -1 }
                                )
                            }
                        }
                    }
                }
                item(key = "use") {
                    Column {
                        ArthaButton(
                            "Use these columns", { d.layout = draftMap; d.editing = false }, Modifier.fillMaxWidth(),
                            enabled = draftMap.usable
                        )
                        if (!draftMap.usable) {
                            Text(
                                "Choose at least the date and either money out, money in or an amount column.",
                                style = ArthaType.label, color = c.ink400, modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    }
                }
            } else if (layout != null) {
                item(key = "preview") {
                    ArthaCard(Modifier.fillMaxWidth(), padding = 16.dp) {
                        SectionLabel("How it was read")
                        parsed.take(4).forEach { r ->
                            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(Statement.payee(r.desc).ifBlank { "Transaction" }, style = ArthaType.bodyStrong, color = c.ink900, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(Dates.day(r.time), style = ArthaType.label, color = c.ink400)
                                }
                                MoneyText(r.amount, ArthaType.amountS, if (r.debit) c.spend else c.income, sign = if (r.debit) "−" else "+", symbol = false)
                            }
                        }
                        ArthaButton("Change columns", { d.editing = true }, style = BtnStyle.Text, modifier = Modifier.padding(top = 8.dp))
                    }
                }
                item(key = "go") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            when {
                                d.accountId == 0L -> "Choose the account above to see what is new."
                                fresh.isEmpty() -> "Everything in this file is already in Artha."
                                else -> "${fresh.size} new, ${parsed.size - fresh.size} already here. New ones go to Review so you can check them first."
                            },
                            style = ArthaType.label, color = c.ink600
                        )
                        ArthaButton(
                            if (fresh.isEmpty()) "Nothing to add" else "Add ${fresh.size} to Review",
                            {
                                val n = StatementImport.queue(Store.db, d.accountId, fresh)
                                prefs.setStatementLayout(d.accountId, layout.encode())
                                Store.bump()
                                toast(ctx, if (n == 1) "1 transaction added to Review" else "$n transactions added to Review")
                                onReview()
                            },
                            Modifier.fillMaxWidth(), enabled = d.accountId != 0L && fresh.isNotEmpty(), icon = Ic.Check
                        )
                    }
                }
            }
        }
    }
}

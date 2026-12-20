/*
 * Artha - People.kt
 *
 * Money lent and borrowed, who owes what, partial settling, and splitting a bill.
 * This only keeps count. It does not create transactions or move money between accounts.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** What is still unsettled on a loan. */
fun Loan.left(): Long = (amount - paid).coerceAtLeast(0)

/** What each of [people] pays when [total] is split evenly; the odd paise stay with whoever paid. */
fun splitShare(total: Long, people: Int): Long = if (people < 2) total else total / people

@Composable
fun PeopleScreen(onClose: () -> Unit) {
    val c = Artha.c
    val v = Store.version
    val loans = remember(v) { Store.db.loans() }
    var editing by remember { mutableStateOf<Loan?>(null) }
    var paying by remember { mutableStateOf<Loan?>(null) }
    var splitting by remember { mutableStateOf(false) }
    val owedToMe = loans.filter { it.dir == 1 }.sumOf { it.left() }
    val iOwe = loans.filter { it.dir == 2 }.sumOf { it.left() }
    val byPerson = loans.groupBy { it.person.trim().lowercase() }.values
        .sortedWith(compareBy({ g -> g.sumOf { it.left() } == 0L }, { g -> -g.sumOf { it.left() } }))

    SubScreen("People", onBack = onClose) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "sum") {
                ArthaCard(Modifier.fillMaxWidth(), padding = 16.dp) {
                    Row(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text("You are owed", style = ArthaType.label, color = c.ink400)
                            MoneyText(owedToMe, ArthaType.amountM, c.income, countUp = true)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("You owe", style = ArthaType.label, color = c.ink400)
                            MoneyText(iOwe, ArthaType.amountM, c.spend, countUp = true)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("This only keeps count. It doesn't add transactions or move money between accounts.", style = ArthaType.label, color = c.ink400)
                }
            }
            item(key = "actions") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ArthaButton("Lent or borrowed", { editing = Loan(0, "", 1, 0, 0, "", System.currentTimeMillis()) }, Modifier.weight(1f), style = BtnStyle.Secondary, icon = Ic.Plus)
                    ArthaButton("Split a bill", { splitting = true }, Modifier.weight(1f), style = BtnStyle.Secondary, icon = Ic.Users)
                }
            }
            if (loans.isEmpty()) {
                item(key = "empty") {
                    Text("Lent a friend some money, or borrowed from one? Note it here and tick it off as it is paid back.", style = ArthaType.body, color = c.ink600)
                }
            }
            items(byPerson.toList(), key = { it.first().person.trim().lowercase() }) { group ->
                val net = group.sumOf { if (it.dir == 1) it.left() else -it.left() }
                ArthaCard(Modifier.fillMaxWidth().animateItem(), padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(group.first().person.trim(), style = ArthaType.bodyStrong, color = c.ink900, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        when {
                            net > 0 -> { Text("owes you ", style = ArthaType.label, color = c.ink400); MoneyText(net, ArthaType.bodyStrong, c.income) }
                            net < 0 -> { Text("you owe ", style = ArthaType.label, color = c.ink400); MoneyText(-net, ArthaType.bodyStrong, c.spend) }
                            else -> Text("All settled", style = ArthaType.label, color = c.ink400)
                        }
                    }
                    group.forEach { l ->
                        Spacer(Modifier.height(10.dp))
                        Divider()
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    (if (l.dir == 1) "You lent" else "You borrowed") + if (l.note.isNotBlank()) " · ${l.note}" else "",
                                    style = ArthaType.body, color = c.ink900, maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    Dates.day(l.time) + if (l.paid > 0) " · ${Money.fmt(l.paid)} of ${Money.fmt(l.amount)} settled" else "",
                                    style = ArthaType.label, color = c.ink400, maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (l.left() > 0) MoneyText(l.left(), ArthaType.bodyStrong, if (l.dir == 1) c.income else c.spend)
                            else Text("Settled", style = ArthaType.label, color = c.income)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (l.left() > 0) ArthaButton(if (l.dir == 1) "Got some back" else "Paid some back", { paying = l }, style = BtnStyle.Text, icon = Ic.Check)
                            ArthaButton("Edit", { editing = l }, style = BtnStyle.Text, icon = Ic.Pencil)
                        }
                    }
                }
            }
        }
    }
    editing?.let { LoanDialog(it, loans.map { l -> l.person.trim() }.distinct()) { editing = null } }
    paying?.let { PayDialog(it) { paying = null } }
    if (splitting) SplitDialog(loans.map { l -> l.person.trim() }.distinct()) { splitting = false }
}

@Composable
private fun LoanDialog(l: Loan, known: List<String>, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val c = Artha.c
    var person by remember { mutableStateOf(l.person) }
    var dir by remember { mutableStateOf(l.dir) }
    var amount by remember { mutableStateOf(if (l.amount > 0) Money.plain(l.amount) else "") }
    var note by remember { mutableStateOf(l.note) }
    var time by remember { mutableStateOf(l.time) }
    var confirmDelete by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose, containerColor = c.surfaceRaised, shape = RoundedCornerShape(Radius.xl),
        title = { Text(if (l.id == 0L) "Lent or borrowed" else "Edit entry", style = ArthaType.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Segmented(listOf("I lent", "I borrowed"), if (dir == 1) 0 else 1, { dir = if (it == 0) 1 else 2 })
                ArthaField(person, { person = it.take(40) }, "Person")
                val ideas = known.filter { it.isNotBlank() && !it.equals(person.trim(), ignoreCase = true) }.take(8)
                if (ideas.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ideas.forEach { n -> ArthaChip(n, false, { person = n }) }
                    }
                }
                ArthaField(amount, { amount = it.filter { ch -> ch.isDigit() || ch == '.' }.take(12) }, "Amount", keyboardType = KeyboardType.Decimal)
                ArthaField(note, { note = it.take(60) }, "What for (optional)")
                InfoRow("Date", Dates.day(time), onClick = { pickDate(ctx, time) { time = it } })
            }
        },
        confirmButton = {
            ArthaButton("Save", {
                val a = Money.parse(amount)
                when {
                    person.isBlank() -> toast(ctx, "Who is it with?")
                    a == null || a <= 0 -> toast(ctx, "Enter an amount")
                    else -> { Store.db.saveLoan(l.copy(person = person.trim(), dir = dir, amount = a, note = note.trim(), time = time)); Store.bump(); onClose() }
                }
            }, style = BtnStyle.Text)
        },
        dismissButton = {
            Row {
                if (l.id != 0L) ArthaButton("Delete", { confirmDelete = true }, style = BtnStyle.Destructive)
                ArthaButton("Cancel", onClose, style = BtnStyle.Text)
            }
        }
    )
    if (confirmDelete) {
        ConfirmDialog(
            "Delete this entry?", "It is only a note kept here, so no transactions change.", "Delete",
            onConfirm = { Store.db.deleteLoan(l.id); Store.bump(); confirmDelete = false; onClose() },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
private fun PayDialog(l: Loan, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val c = Artha.c
    var amount by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose, containerColor = c.surfaceRaised, shape = RoundedCornerShape(Radius.xl),
        title = { Text(if (l.dir == 1) "${l.person} paid you back" else "You paid ${l.person} back", style = ArthaType.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row { Text("Still open: ", style = ArthaType.body, color = c.ink600); MoneyText(l.left(), ArthaType.bodyStrong, c.ink900) }
                ArthaField(amount, { amount = it.filter { ch -> ch.isDigit() || ch == '.' }.take(12) }, "Amount paid", keyboardType = KeyboardType.Decimal)
                ArthaButton("Settle all ${Money.fmt(l.left())}", { amount = Money.plain(l.left()) }, style = BtnStyle.Text)
            }
        },
        confirmButton = {
            ArthaButton("Save", {
                val a = Money.parse(amount)
                if (a == null || a <= 0) toast(ctx, "Enter an amount") else { Store.db.payLoan(l.id, a); Store.bump(); onClose() }
            }, style = BtnStyle.Text)
        },
        dismissButton = { ArthaButton("Cancel", onClose, style = BtnStyle.Text) }
    )
}

@Composable
private fun SplitDialog(known: List<String>, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val c = Artha.c
    var total by remember { mutableStateOf("") }
    var count by remember { mutableStateOf("2") }
    var names by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("Split bill") }
    val t = Money.parse(total) ?: 0L
    val given = names.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    val n = maxOf(count.toIntOrNull() ?: 2, given.size + 1, 2)
    val share = splitShare(t, n)
    AlertDialog(
        onDismissRequest = onClose, containerColor = c.surfaceRaised, shape = RoundedCornerShape(Radius.xl),
        title = { Text("Split a bill", style = ArthaType.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("You paid the whole bill. Everyone else owes you their share.", style = ArthaType.body, color = c.ink600)
                ArthaField(total, { total = it.filter { ch -> ch.isDigit() || ch == '.' }.take(12) }, "Bill total", keyboardType = KeyboardType.Decimal)
                ArthaField(count, { count = it.filter { ch -> ch.isDigit() }.take(2) }, "How many people, including you", keyboardType = KeyboardType.Number)
                ArthaField(names, { names = it.take(120) }, "Their names, separated by commas", supporting = if (known.isNotEmpty()) "Seen before: " + known.take(4).joinToString() else null)
                ArthaField(note, { note = it.take(60) }, "What for")
                if (t > 0) Row { Text("Each person pays ", style = ArthaType.bodyStrong, color = c.ink900); MoneyText(share, ArthaType.bodyStrong, c.accent) }
            }
        },
        confirmButton = {
            ArthaButton("Add", {
                if (t <= 0 || share <= 0) { toast(ctx, "Enter the bill total"); return@ArthaButton }
                val now = System.currentTimeMillis()
                for (i in 0 until n - 1) {
                    val who = given.getOrNull(i) ?: "Friend ${i + 1}"
                    Store.db.saveLoan(Loan(0, who, 1, share, 0, note.trim(), now))
                }
                Store.bump()
                toast(ctx, "Added ${n - 1} entries")
                onClose()
            }, style = BtnStyle.Text)
        },
        dismissButton = { ArthaButton("Cancel", onClose, style = BtnStyle.Text) }
    )
}

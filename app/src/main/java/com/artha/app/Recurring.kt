/*
 * Artha - Recurring.kt
 *
 * The Recurring page: rent, subscriptions, SIPs and other payments that repeat.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun RecurringScreen(onClose: () -> Unit) {
    val c = Artha.c
    val v = Store.version
    val list = remember(v) { Store.db.recurringList() }
    val accounts = remember(v) { Store.db.accounts() }
    val cats = remember(v) { Store.db.categories() }
    var editing by remember { mutableStateOf<Recurring?>(null) }

    SubScreen("Recurring", onBack = onClose) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "intro") {
                Text(
                    "Rent, subscriptions, SIPs and anything else that repeats. Artha adds it on the due date, or puts it in Review so you can confirm.",
                    style = ArthaType.body, color = c.ink600
                )
            }
            item(key = "add") {
                ArthaButton(
                    "Add recurring", {
                        editing = Recurring(0, EXPENSE, 0, accounts.firstOrNull()?.id ?: 0L, 0, "", 2, Recur.atNine(System.currentTimeMillis() + 86_400_000L), false, true)
                    },
                    Modifier.fillMaxWidth(), style = BtnStyle.Secondary, icon = Ic.Plus
                )
            }
            if (list.isEmpty()) {
                item(key = "empty") { Text("Nothing here yet.", style = ArthaType.label, color = c.ink400) }
            }
            items(list, key = { it.id }) { r ->
                val cat = cats.firstOrNull { it.id == r.categoryId }
                val acc = accounts.firstOrNull { it.id == r.accountId }
                ArthaCard(Modifier.fillMaxWidth().entrance("rec-${r.id}", 0), onClick = { editing = r }, padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CategoryTile(cat?.name ?: r.note.ifBlank { "Payment" }, size = 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                r.note.ifBlank { cat?.name ?: "Payment" }, style = ArthaType.bodyStrong,
                                color = if (r.active) c.ink900 else c.ink400, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                if (r.active) "${Recur.freqNames[r.freq.coerceIn(0, 3)]} · next ${Dates.dayShort(r.nextDue)}" else "Paused",
                                style = ArthaType.label, color = c.ink400, maxLines = 1
                            )
                            Text(
                                (if (r.auto) "Added automatically" else "Asks in Review") + (acc?.let { " · ${it.name}" } ?: ""),
                                style = ArthaType.label, color = c.ink400, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        MoneyText(r.amount, ArthaType.amountM, if (r.type == EXPENSE) c.spend else c.income, sign = if (r.type == EXPENSE) "−" else "+", symbol = false)
                    }
                }
            }
        }
    }
    editing?.let { RecurringDialog(it, accounts, cats) { editing = null } }
}

@Composable
private fun RecurringDialog(r: Recurring, accounts: List<Account>, cats: List<Category>, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val c = Artha.c
    var type by remember { mutableStateOf(r.type) }
    var amount by remember { mutableStateOf(if (r.amount > 0) Money.plain(r.amount) else "") }
    var note by remember { mutableStateOf(r.note) }
    var accId by remember { mutableStateOf(r.accountId) }
    var catId by remember { mutableStateOf(r.categoryId) }
    var freq by remember { mutableStateOf(r.freq) }
    var start by remember { mutableStateOf(r.nextDue) }
    var auto by remember { mutableStateOf(r.auto) }
    var active by remember { mutableStateOf(r.active) }
    var confirmDelete by remember { mutableStateOf(false) }
    val typeCats = cats.filter { it.type == type }

    AlertDialog(
        onDismissRequest = onClose, containerColor = c.surfaceRaised, shape = RoundedCornerShape(Radius.xl),
        title = { Text(if (r.id == 0L) "New recurring" else "Edit recurring", style = ArthaType.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Segmented(listOf("Expense", "Income"), if (type == EXPENSE) 0 else 1, { type = if (it == 0) EXPENSE else INCOME; catId = 0L })
                ArthaField(note, { note = it.take(60) }, "Name, e.g. Rent")
                ArthaField(amount, { amount = it.filter { ch -> ch.isDigit() || ch == '.' }.take(12) }, "Amount", keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal)
                PickerRow("Account", accounts.firstOrNull { it.id == accId }?.name ?: "Choose", accounts.map { it.id to it.name }, { accId = it })
                PickerRow("Category", typeCats.firstOrNull { it.id == catId }?.name ?: "None", listOf(0L to "None") + typeCats.map { it.id to it.name }, { catId = it })
                PickerRow("Repeats", Recur.freqNames[freq.coerceIn(0, 3)], Recur.freqNames.mapIndexed { i, n -> i.toLong() to n }, { freq = it.toInt() })
                InfoRow(if (r.id == 0L) "First due" else "Next due", Dates.day(start), onClick = { pickDate(ctx, start) { start = Recur.atNine(it) } })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Add automatically", style = ArthaType.bodyStrong, color = c.ink900)
                        Text(if (auto) "Added on the due date" else "Waits in Review for you to confirm", style = ArthaType.label, color = c.ink400)
                    }
                    Switch(auto, { auto = it })
                }
                if (r.id != 0L) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Active", style = ArthaType.bodyStrong, color = c.ink900, modifier = Modifier.weight(1f))
                        Switch(active, { active = it })
                    }
                }
            }
        },
        confirmButton = {
            ArthaButton("Save", {
                val a = Money.parse(amount)
                when {
                    a == null || a <= 0 -> toast(ctx, "Enter an amount")
                    accId == 0L -> toast(ctx, "Choose an account")
                    else -> {
                        Store.db.saveRecurring(Recurring(r.id, type, a, accId, catId, note.trim(), freq, start, auto, active))
                        Recur.run(Store.db)
                        Store.bump()
                        onClose()
                    }
                }
            }, style = BtnStyle.Text)
        },
        dismissButton = {
            Row {
                if (r.id != 0L) ArthaButton("Delete", { confirmDelete = true }, style = BtnStyle.Destructive)
                ArthaButton("Cancel", onClose, style = BtnStyle.Text)
            }
        }
    )
    if (confirmDelete) {
        ConfirmDialog(
            "Delete this recurring payment?", "Entries already added stay. Nothing new will be added.", "Delete",
            onConfirm = { Store.db.deleteRecurring(r.id); Store.bump(); confirmDelete = false; onClose() },
            onDismiss = { confirmDelete = false }
        )
    }
}

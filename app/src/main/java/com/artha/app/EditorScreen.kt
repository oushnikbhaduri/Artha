/*
 * Artha - EditorScreen.kt
 *
 * Full-screen editor for adding and editing a transaction.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/** Add (rec.id == 0) or edit a transaction. */
@Composable
fun EditorScreen(rec: Rec, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val c = Artha.c
    val isNew = rec.id == 0L
    val accounts = remember { Store.db.accounts() }
    val cats = remember(Store.version) { Store.db.categories() }

    var type by remember { mutableIntStateOf(rec.type) }
    var amount by remember { mutableStateOf(if (rec.amount > 0) Money.plain(rec.amount) else "") }
    var note by remember { mutableStateOf(rec.note) }
    var catId by remember { mutableLongStateOf(rec.categoryId) }
    var accId by remember {
        mutableLongStateOf(
            if (rec.accountId != 0L) rec.accountId
            else accounts.firstOrNull()?.id ?: 0L
        )
    }
    var toId by remember {
        mutableLongStateOf(
            if (rec.toAccountId != 0L) rec.toAccountId
            else accounts.firstOrNull { it.id != accId }?.id ?: 0L
        )
    }
    var time by remember { mutableLongStateOf(rec.time) }
    val typeCats = cats.filter { it.type == type }
    var newCat by remember { mutableStateOf(false) }
    var calc by remember { mutableStateOf(false) }
    var catMenu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val color = when (type) { EXPENSE -> c.spend; INCOME -> c.income; else -> c.accent }

    SubScreen(if (isNew) "Add transaction" else "Edit transaction", onBack = onClose, skeleton = false) {
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Segmented(listOf("Expense", "Income", "Transfer"), when (type) { EXPENSE -> 0; INCOME -> 1; else -> 2 }, {
                type = when (it) { 0 -> EXPENSE; 1 -> INCOME; else -> TRANSFER }
                if (cats.none { cat -> cat.id == catId && cat.type == type }) catId = 0L
            })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("₹", style = ArthaType.display.copy(fontSize = ArthaType.display.fontSize * 0.7f), color = color.copy(alpha = 0.7f))
                BasicTextField(
                    value = amount, onValueChange = { s -> amount = s.filter { ch -> ch.isDigit() || ch == '.' }.take(12) },
                    textStyle = ArthaType.display.copy(color = color), singleLine = true, cursorBrush = SolidColor(color),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box { if (amount.isEmpty()) Text("0", style = ArthaType.display, color = c.ink400.copy(alpha = 0.5f)); inner() }
                    }
                )
                CircleIconButton(Ic.Calculator, "Calculator", { calc = true }, onDark = false)
            }
            ArthaField(note, { note = it.take(80) }, "Note")
            ArthaCard(padding = 16.dp) {
                if (type != TRANSFER) {
                    Box {
                        InfoRow("Category", typeCats.firstOrNull { it.id == catId }?.name ?: "Choose", onClick = { catMenu = true }, trailing = Ic.ChevronDown)
                        DropdownMenu(expanded = catMenu, onDismissRequest = { catMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("New category", style = ArthaType.bodyStrong, color = c.accent) },
                                leadingIcon = { androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(Ic.Plus), null, tint = c.accent) },
                                onClick = { catMenu = false; newCat = true }
                            )
                            typeCats.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.name, style = ArthaType.body) },
                                    leadingIcon = { CategoryTile(cat.name, size = 32.dp) },
                                    onClick = { catMenu = false; catId = cat.id }
                                )
                            }
                        }
                    }
                    Divider()
                }
                PickerRow(if (type == TRANSFER) "From" else "Account", accounts.firstOrNull { it.id == accId }?.name ?: "-",
                    accounts.map { it.id to it.name }, { accId = it })
                if (type == TRANSFER) {
                    Divider()
                    PickerRow("To", accounts.firstOrNull { it.id == toId }?.name ?: "-", accounts.map { it.id to it.name }, { toId = it })
                }
                Divider()
                InfoRow("Date", Dates.day(time), onClick = { pickDate(ctx, time) { d ->
                    // keep the time of day that was already chosen
                    val old = java.util.Calendar.getInstance().apply { timeInMillis = time }
                    time = java.util.Calendar.getInstance().apply {
                        timeInMillis = d
                        set(java.util.Calendar.HOUR_OF_DAY, old.get(java.util.Calendar.HOUR_OF_DAY))
                        set(java.util.Calendar.MINUTE, old.get(java.util.Calendar.MINUTE))
                    }.timeInMillis
                } })
                Divider()
                InfoRow("Time", Dates.time(time), onClick = { pickTime(ctx, time) { time = it } })
            }
            ArthaButton("Save", {
                val a = Money.parse(amount)
                when {
                    a == null || a <= 0 -> { Haptics.reject(view); toast(ctx, "Enter an amount first") }
                    accId == 0L -> toast(ctx, "Pick an account")
                    type == TRANSFER && (toId == 0L || toId == accId) -> toast(ctx, "Choose two different accounts")
                    else -> {
                        Store.db.saveRecord(
                            rec.copy(
                                time = time, type = type, amount = a, note = note.trim(), accountId = accId,
                                categoryId = if (type == TRANSFER) 0L else catId, toAccountId = if (type == TRANSFER) toId else 0L
                            )
                        )
                        if (type != TRANSFER && catId > 0) {
                            val key = Suggest.keyFromNote(note)
                            if (key.length >= 4) Store.db.learn(key, type, catId)
                        }
                        Haptics.confirm(view)
                        Store.bump()
                        onClose()
                    }
                }
            }, Modifier.fillMaxWidth(), icon = Ic.Check)
            if (!isNew) {
                ArthaButton("Delete transaction", { confirmDelete = true }, Modifier.fillMaxWidth(), style = BtnStyle.Destructive, icon = Ic.Trash2)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (calc) CalculatorDialog(amount, onUse = { amount = it; calc = false }, onClose = { calc = false })
    if (newCat && type != TRANSFER) NewCategoryDialog(type, onClose = { newCat = false }, onCreated = { catId = it })
    if (confirmDelete) {
        ConfirmDialog(
            "Delete this transaction?", "It will be removed from your history and your totals. This cannot be undone.", "Delete",
            onConfirm = { Store.db.deleteRecord(rec.id); Store.bump(); toast(ctx, "Deleted"); confirmDelete = false; onClose() },
            onDismiss = { confirmDelete = false }
        )
    }
}

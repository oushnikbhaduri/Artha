/*
 * Artha - ActivityScreen.kt
 *
 * Activity tab: searchable, filterable list of transactions grouped by day, with swipe-to-delete and undo.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(onEdit: (Rec) -> Unit) {
    val c = Artha.c
    val v = Store.version
    val scope = rememberCoroutineScope()
    val snack = LocalSnack.current
    var off by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var typeF by remember { mutableIntStateOf(0) } // 0 all, else a record type
    var accF by remember { mutableLongStateOf(0L) }
    var toDelete by remember { mutableStateOf<Rec?>(null) }
    val accounts = remember(v) { Store.db.accounts() }
    val accMap = remember(accounts) { accounts.associateBy { it.id } }
    val cats = remember(v) { Store.db.categories().associateBy { it.id } }
    val recs = remember(v, off, query) { Store.db.records(Dates.monthStart(off), Dates.monthStart(off + 1), query.trim()) }
    val shown = recs.filter { (typeF == 0 || it.type == typeF) && (accF == 0L || it.accountId == accF || it.toAccountId == accF) }
    val groups = remember(shown) { shown.groupBy { Dates.dayKey(it.time) }.values.toList() }

    ScreenFrame(
        headerMax = 124.dp,
        header = {
            Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.Center) {
                Text("Activity", style = ArthaType.title, color = Color.White)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircleIconButton(Ic.ChevronLeft, "Previous month", { off-- })
                    Text(
                        Dates.monthLabel(off), style = ArthaType.bodyStrong, color = Color.White,
                        modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    CircleIconButton(Ic.ChevronRight, "Next month", { if (off < 0) off++ })
                }
            }
        }
    ) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = LocalBottomPad.current),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item(key = "search") {
                ArthaField(query, { query = it }, "Search notes")
                Spacer(Modifier.height(12.dp))
            }
            item(key = "filters") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
                    item { ArthaChip("All", typeF == 0, { typeF = 0 }) }
                    item { ArthaChip("Expense", typeF == EXPENSE, { typeF = if (typeF == EXPENSE) 0 else EXPENSE }) }
                    item { ArthaChip("Income", typeF == INCOME, { typeF = if (typeF == INCOME) 0 else INCOME }) }
                    item { ArthaChip("Transfer", typeF == TRANSFER, { typeF = if (typeF == TRANSFER) 0 else TRANSFER }) }
                    items(accounts, key = { "f${it.id}" }) { a ->
                        ArthaChip(a.name, accF == a.id, { accF = if (accF == a.id) 0L else a.id }, icon = Ic.Wallet)
                    }
                }
            }
            if (groups.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        if (query.isNotBlank() || typeF != 0 || accF != 0L) "No matches" else "A quiet month",
                        if (query.isNotBlank() || typeF != 0 || accF != 0L) "Try clearing a filter." else "Nothing was recorded in ${Dates.monthLabel(off)}.",
                        Ic.Search
                    )
                }
            }
            groups.forEachIndexed { gi, day ->
                item(key = "h${day.first().time.let { Dates.dayKey(it) }}") {
                    val net = day.sumOf { if (it.type == INCOME) it.amount else if (it.type == EXPENSE) -it.amount else 0L }
                    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        SectionLabel(Dates.dayShort(day.first().time), Modifier.weight(1f))
                        MoneyText(net, ArthaType.label, c.ink400, sign = if (net > 0) "+" else "")
                    }
                }
                items(day, key = { "t${it.id}" }) { r ->
                    val state = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            // Ask first; the row springs back and nothing is deleted until the person confirms.
                            if (value == SwipeToDismissBoxValue.EndToStart) toDelete = r
                            false
                        }
                    )
                    SwipeToDismissBox(
                        state = state, enableDismissFromStartToEnd = false,
                        backgroundContent = {
                            Box(
                                Modifier.fillMaxSize().clip(RoundedCornerShape(Radius.m)).background(c.over.copy(alpha = 0.14f))
                                    .padding(end = 20.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) { Icon(painterResource(Ic.Trash2), "Delete", Modifier.size(22.dp), tint = c.over) }
                        }
                    ) {
                        Box(Modifier.background(c.bg)) {
                            TxnRow(r, accMap, cats, { onEdit(r) }, Modifier.entrance("act-${r.id}", gi))
                        }
                    }
                }
            }
        }
    }
    toDelete?.let { r ->
        ConfirmDialog(
            "Delete this transaction?", "${Money.fmt(r.amount)} on ${Dates.dayShort(r.time)} will be removed from your history and totals.", "Delete",
            onConfirm = {
                Store.db.deleteRecord(r.id)
                Store.bump()
                toDelete = null
                scope.launch {
                    val res = snack.showSnackbar("Transaction deleted", "Undo", duration = SnackbarDuration.Short)
                    if (res == SnackbarResult.ActionPerformed) { Store.db.saveRecord(r); Store.bump() }
                }
            },
            onDismiss = { toDelete = null }
        )
    }
}

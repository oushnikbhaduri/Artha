/*
 * Artha - TransactionsScreen.kt
 *
 * Transactions tab: searchable list grouped by day with layered filters (type, account, category, date range),
 * swipe-to-delete with a confirmation and undo.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TransactionsScreen(onEdit: (Rec) -> Unit) {
    val ctx = LocalContext.current
    val c = Artha.c
    val v = Store.version
    val scope = rememberCoroutineScope()
    val snack = LocalSnack.current
    val openMenu = LocalOpenDrawer.current
    var off by remember { mutableIntStateOf(0) }            // which month, 0 = this month
    var query by remember { mutableStateOf("") }
    var typeF by remember { mutableIntStateOf(0) }          // 0 all, else a record type
    var accF by remember { mutableLongStateOf(0L) }         // 0 all
    var catF by remember { mutableLongStateOf(0L) }         // 0 all
    var custom by remember { mutableStateOf(false) }        // a date range instead of a month
    var rangeFrom by remember { mutableLongStateOf(Dates.monthStart(0)) }
    var rangeTo by remember { mutableLongStateOf(Dates.dayStart(System.currentTimeMillis())) }
    var showFilters by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Rec?>(null) }

    // The Accounts page can open this screen already narrowed to one account.
    LaunchedEffect(Store.requestAccountFilter) {
        if (Store.requestAccountFilter > 0L) {
            accF = Store.requestAccountFilter; typeF = 0; catF = 0; custom = false; off = 0; query = ""
            Store.requestAccountFilter = 0L
        }
    }

    val accounts = remember(v) { Store.db.accounts() }
    val accMap = remember(accounts) { accounts.associateBy { it.id } }
    val catList = remember(v) { Store.db.categories() }
    val cats = remember(catList) { catList.associateBy { it.id } }
    val from = if (custom) Dates.dayStart(rangeFrom) else Dates.monthStart(off)
    val to = if (custom) Dates.addDays(Dates.dayStart(rangeTo), 1) else Dates.monthStart(off + 1)
    val recs = remember(v, from, to) { Store.db.records(from, to) }
    val q = query.trim().lowercase()
    val shown = recs.filter {
        (q.isEmpty() || it.note.lowercase().contains(q) || cats[it.categoryId]?.name?.lowercase()?.contains(q) == true ||
            accMap[it.accountId]?.name?.lowercase()?.contains(q) == true || accMap[it.toAccountId]?.name?.lowercase()?.contains(q) == true) &&
        (typeF == 0 || it.type == typeF) &&
            (accF == 0L || it.accountId == accF || it.toAccountId == accF) &&
            (catF == 0L || it.categoryId == catF)
    }
    val groups = remember(shown) { shown.groupBy { Dates.dayKey(it.time) }.values.toList() }
    val inc = shown.filter { it.type == INCOME }.sumOf { it.amount }
    val exp = shown.filter { it.type == EXPENSE }.sumOf { it.amount }
    val active = (if (typeF != 0) 1 else 0) + (if (accF != 0L) 1 else 0) + (if (catF != 0L) 1 else 0) + (if (custom) 1 else 0)
    val filtered = active > 0 || query.isNotBlank()

    fun resetFilters() { typeF = 0; accF = 0L; catF = 0L; custom = false }

    ScreenFrame(
        headerMax = 124.dp,
        header = {
            Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircleIconButton(Ic.Menu, "Menu", openMenu)
                    Spacer(Modifier.width(12.dp))
                    Text("Transactions", style = ArthaType.title, color = Color.White)
                }
                Spacer(Modifier.height(8.dp))
                if (custom) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircleIconButton(Ic.X, "Back to months", { custom = false })
                        Text(
                            Dates.rangeLabel(Dates.dayStart(rangeFrom), Dates.dayStart(rangeTo)), style = ArthaType.bodyStrong, color = Color.White,
                            modifier = Modifier.weight(1f), textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.width(44.dp))
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircleIconButton(Ic.ChevronLeft, "Previous month", { off-- })
                        Text(
                            Dates.monthLabel(off), style = ArthaType.bodyStrong, color = Color.White,
                            modifier = Modifier.weight(1f), textAlign = TextAlign.Center
                        )
                        CircleIconButton(Ic.ChevronRight, "Next month", { if (off < 0) off++ })
                    }
                }
            }
        }
    ) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 0.dp, bottom = LocalBottomPad.current)
        ) {
            stickyHeader(key = "search") {
                Row(Modifier.fillMaxWidth().background(c.bg).padding(top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { ArthaField(query, { query = it }, "Search") }
                    Spacer(Modifier.width(8.dp))
                    Box {
                        Box(
                            Modifier.size(52.dp).clip(RoundedCornerShape(Radius.s)).background(if (active > 0) c.forest100 else c.surface)
                                .pressable(onClick = { showFilters = true }),
                            contentAlignment = Alignment.Center
                        ) { Icon(painterResource(Ic.ListFilter), "Filters", Modifier.size(24.dp), tint = if (active > 0) c.accent else c.ink600) }
                        if (active > 0) {
                            Box(
                                Modifier.align(Alignment.TopEnd).size(18.dp).clip(CircleShape).background(c.gold500),
                                contentAlignment = Alignment.Center
                            ) { Text("$active", style = ArthaType.overline, color = c.forest900) }
                        }
                    }
                }
            }
            val monthTags = Tags.top(recs, 10)
            if (monthTags.isNotEmpty()) {
                item(key = "tags") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 4.dp, bottom = 4.dp)) {
                        items(monthTags) { t -> ArthaChip(t, query.trim().equals(t, ignoreCase = true), { query = if (query.trim().equals(t, ignoreCase = true)) "" else t }, icon = Ic.Tag) }
                    }
                }
            }
            if (active > 0) {
                item(key = "chips") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 12.dp)) {
                        if (typeF != 0) item { ArthaChip(when (typeF) { EXPENSE -> "Expense"; INCOME -> "Income"; else -> "Transfer" }, true, { typeF = 0 }, icon = Ic.X) }
                        if (accF != 0L) item { ArthaChip(accMap[accF]?.name ?: "Account", true, { accF = 0L }, icon = Ic.X) }
                        if (catF != 0L) item { ArthaChip(cats[catF]?.name ?: "Category", true, { catF = 0L }, icon = Ic.X) }
                        if (custom) item { ArthaChip("Date range", true, { custom = false }, icon = Ic.X) }
                    }
                }
            }
            item(key = "summary") {
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (shown.size == 1) "1 transaction" else "${shown.size} transactions",
                        style = ArthaType.label, color = c.ink400, modifier = Modifier.weight(1f)
                    )
                    Text("In ", style = ArthaType.label, color = c.ink400)
                    MoneyText(inc, ArthaType.label, c.income)
                    Text("   Out ", style = ArthaType.label, color = c.ink400)
                    MoneyText(exp, ArthaType.label, c.spend)
                }
            }
            if (groups.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        if (filtered) "No matches" else "A quiet month",
                        if (filtered) "Try clearing a filter." else "Nothing was recorded in ${Dates.monthLabel(off)}.",
                        Ic.Search
                    )
                }
            }
            groups.forEachIndexed { gi, day ->
                item(key = "h${Dates.dayKey(day.first().time)}") {
                    Text(
                        Dates.dayShort(day.first().time), style = ArthaType.bodyStrong, color = c.ink900,
                        modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 4.dp)
                    )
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
                                Modifier.fillMaxSize().clip(RoundedCornerShape(Radius.m)).background(c.over.copy(alpha = 0.14f)).padding(end = 20.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) { Icon(painterResource(Ic.Trash2), "Delete", Modifier.size(22.dp), tint = c.over) }
                        }
                    ) {
                        Box(Modifier.background(c.bg)) {
                            TxnRow(r, accMap, cats, { onEdit(r) }, Modifier.animateItem().entrance("act-${r.id}", gi))
                        }
                    }
                }
            }
        }
    }

    if (showFilters) {
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        fun close() { scope.launch { sheet.hide() }.invokeOnCompletion { showFilters = false } }
        ModalBottomSheet(onDismissRequest = { showFilters = false }, sheetState = sheet, containerColor = c.surfaceRaised) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Filters", style = ArthaType.title, color = c.ink900, modifier = Modifier.weight(1f))
                    if (active > 0) ArthaButton("Reset", { resetFilters() }, style = BtnStyle.Text)
                }
                FilterBlock("Type") {
                    ArthaChip("All", typeF == 0, { typeF = 0; catF = 0L })
                    ArthaChip("Expense", typeF == EXPENSE, { typeF = EXPENSE; catF = 0L })
                    ArthaChip("Income", typeF == INCOME, { typeF = INCOME; catF = 0L })
                    ArthaChip("Transfer", typeF == TRANSFER, { typeF = TRANSFER; catF = 0L })
                }
                FilterBlock("Account") {
                    ArthaChip("All", accF == 0L, { accF = 0L })
                    accounts.forEach { a -> ArthaChip(a.name, accF == a.id, { accF = a.id }, icon = Ic.Wallet) }
                }
                if (typeF != TRANSFER) {
                    FilterBlock("Category") {
                        ArthaChip("All", catF == 0L, { catF = 0L })
                        catList.filter { typeF == 0 || it.type == typeF }.forEach { cat ->
                            ArthaChip(
                                if (typeF == 0) cat.name + (if (cat.type == INCOME) " (in)" else "") else cat.name, catF == cat.id,
                                { catF = cat.id }, icon = CategoryStyle.of(cat.name).icon
                            )
                        }
                    }
                }
                FilterBlock("Date") {
                    ArthaChip("By month", !custom, { custom = false })
                    ArthaChip("Last 7 days", false, {
                        custom = true; rangeTo = Dates.dayStart(System.currentTimeMillis()); rangeFrom = Dates.addDays(rangeTo, -6)
                    })
                    ArthaChip("Last 30 days", false, {
                        custom = true; rangeTo = Dates.dayStart(System.currentTimeMillis()); rangeFrom = Dates.addDays(rangeTo, -29)
                    })
                    ArthaChip("This year", false, {
                        custom = true; rangeTo = Dates.dayStart(System.currentTimeMillis()); rangeFrom = Dates.yearStart(0)
                    })
                    ArthaChip("Pick dates", custom, { custom = true }, icon = Ic.CalendarRange)
                }
                if (custom) {
                    Column {
                        InfoRow("From", Dates.day(rangeFrom), onClick = {
                            pickDate(ctx, rangeFrom) { rangeFrom = Dates.dayStart(it); if (rangeTo < rangeFrom) rangeTo = rangeFrom }
                        }, trailing = Ic.Calendar)
                        Divider()
                        InfoRow("To", Dates.day(rangeTo), onClick = {
                            pickDate(ctx, rangeTo) { rangeTo = Dates.dayStart(it); if (rangeFrom > rangeTo) rangeFrom = rangeTo }
                        }, trailing = Ic.Calendar)
                    }
                }
                ArthaButton(
                    if (shown.size == 1) "Show 1 transaction" else "Show ${shown.size} transactions", { close() }, Modifier.fillMaxWidth()
                )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterBlock(title: String, chips: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionLabel(title)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { chips() }
    }
}

/*
 * Artha - HomeScreen.kt
 *
 * Home tab: balance card, month progress, review banner, accounts and recent transactions.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun HomeScreen(onReview: () -> Unit, onReports: () -> Unit, onSettings: () -> Unit, onActivity: () -> Unit, onEdit: (Rec) -> Unit) {
    val ctx = LocalContext.current
    val c = Artha.c
    val v = Store.version
    val accounts = remember(v) { Store.db.accounts() }
    val accMap = remember(accounts) { accounts.associateBy { it.id } }
    val cats = remember(v) { Store.db.categories().associateBy { it.id } }
    val bal = remember(v) { Store.db.balances() }
    val totals = remember(v) { Store.db.monthTotals(Dates.monthStart(0), Dates.monthStart(1)) }
    val budgets = remember(v) { Store.db.budgets() }
    val pending = remember(v) { Store.db.pendingCount() }
    val recent = remember(v) { Store.db.recent(5) }
    val prefs = remember { Prefs(ctx) }
    val name = remember(v) { prefs.name }
    // Home shows one account's balance, or all together, and keeps it hidden until the eye is tapped.
    val shownAcc = remember(v, accMap) { accMap[prefs.balanceAccount] }
    val total = if (shownAcc != null) bal[shownAcc.id] ?: 0L else bal.values.sum()
    val balLabel = shownAcc?.name ?: "All accounts"
    var peek by remember { mutableStateOf(false) }
    LaunchedEffect(peek) { if (peek) { delay(10_000); peek = false } }
    val hidden = remember(v) { prefs.balanceHidden }.let { it && !peek }
    var editAcc by remember { mutableStateOf<Account?>(null) }
    var addAcc by remember { mutableStateOf(false) }

    // Progress line and its caring caption. Uses budgets if set, else the share of money received.
    val budgetTotal = budgets.values.sum()
    val spent = totals.second
    val base = if (budgetTotal > 0) budgetTotal else totals.first
    val frac = if (base > 0) spent.toFloat() / base else null
    val basis = if (budgetTotal > 0) "this month's budget" else "what came in this month"
    val caption = when {
        frac == null -> "Add a few transactions and your month will show up here."
        frac < 0.8f -> "You've used ${(frac * 100).roundToInt()}% of $basis. You're on track."
        frac < 1f -> "You've used ${(frac * 100).roundToInt()}% of $basis. A little room left."
        budgetTotal > 0 -> "You're ${Money.fmt(spent - budgetTotal)} over this month's budget. Next month is a fresh start."
        else -> "You've spent more than came in this month. Worth a gentle look."
    }
    val barColor = when {
        frac == null -> c.gold500
        frac < 0.8f -> c.gold500
        frac < 1f -> c.warn
        else -> c.spend
    }

    ScreenFrame(
        headerMax = 262.dp, headerMin = 64.dp,
        header = { p ->
            HomeHeader(
                p, total, balLabel, hidden, { peek = !peek }, accounts,
                { prefs.balanceAccount = it; Store.bump() }, name, totals.first, totals.second, frac, caption, barColor, onSettings
            )
        }
    ) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = LocalBottomPad.current),
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            if (pending > 0) {
                item(key = "banner") {
                    Row(
                        Modifier.fillMaxWidth().entrance("home-banner", 0).elev(1, RoundedCornerShape(Radius.l))
                            .clip(RoundedCornerShape(Radius.l)).background(c.gold100)
                            .pressable(onClick = onReview).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(c.gold500.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
                            Icon(painterResource(Ic.Inbox), null, Modifier.size(22.dp), tint = if (c.dark) c.gold500 else Color(0xFF8A6417))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (pending == 1) "1 transaction is ready for a quick look" else "$pending transactions are ready for a quick look",
                                style = ArthaType.bodyStrong, color = if (c.dark) c.gold500 else Color(0xFF5E4410)
                            )
                            Text("About 2 minutes", style = ArthaType.label, color = if (c.dark) c.gold500.copy(alpha = 0.8f) else Color(0xFF8A6417))
                        }
                        Icon(painterResource(Ic.ChevronRight), null, Modifier.size(20.dp), tint = if (c.dark) c.gold500 else Color(0xFF8A6417))
                    }
                }
            }
            item(key = "accounts") {
                Column(Modifier.entrance("home-accounts", 1)) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        SectionLabel("Accounts", Modifier.weight(1f))
                        ArthaButton("Add", { addAcc = true }, style = BtnStyle.Text, icon = Ic.Plus)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                        items(accounts, key = { it.id }) { a ->
                            AccountChip(a, bal[a.id] ?: 0L, hidden) { editAcc = a }
                        }
                    }
                }
            }
            item(key = "month") {
                ArthaCard(Modifier.fillMaxWidth().entrance("home-month", 2), onClick = onReports, padding = 20.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionLabel("This month", Modifier.weight(1f))
                        Text("Analysis", style = ArthaType.label, color = c.accent)
                        Icon(painterResource(Ic.ChevronRight), null, Modifier.size(16.dp), tint = c.accent)
                    }
                    Spacer(Modifier.height(14.dp))
                    Row {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(painterResource(Ic.ArrowDownLeft), null, Modifier.size(16.dp), tint = c.income)
                                Spacer(Modifier.width(4.dp))
                                Text("Income", style = ArthaType.label, color = c.ink400)
                            }
                            MoneyText(totals.first, ArthaType.amountM, c.ink900)
                        }
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(painterResource(Ic.ArrowUpRight), null, Modifier.size(16.dp), tint = c.spend)
                                Spacer(Modifier.width(4.dp))
                                Text("Spent", style = ArthaType.label, color = c.ink400)
                            }
                            MoneyText(totals.second, ArthaType.amountM, c.ink900)
                        }
                    }
                }
            }
            item(key = "recent-head") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel("Recent", Modifier.weight(1f))
                    ArthaButton("See all", onActivity, style = BtnStyle.Text)
                }
            }
            if (recent.isEmpty()) {
                item(key = "empty") {
                    EmptyState("Nothing here yet", "Your first entry is one tap away.", Ic.Wallet)
                }
            } else {
                items(recent, key = { "r${it.id}" }) { r ->
                    TxnRow(r, accMap, cats, { onEdit(r) }, Modifier.entrance("home-r${r.id}", 3 + recent.indexOf(r)))
                }
            }
        }
    }
    editAcc?.let { AccountDialog(it) { editAcc = null } }
    if (addAcc) AccountDialog(null) { addAcc = false }
}

/** Types the name out letter by letter the first time Home appears in a session. */
@Composable
private fun Typewriter(text: String, style: androidx.compose.ui.text.TextStyle, color: Color, modifier: Modifier = Modifier) {
    val reduce = LocalReduceMotion.current
    val first = remember { Store.entered.add("home-greeting") }
    var n by remember { mutableIntStateOf(if (first && !reduce) 0 else text.length) }
    LaunchedEffect(text) {
        if (first && !reduce && n == 0) {
            delay(250)
            for (i in 1..text.length) { n = i; delay(55) }
        } else {
            n = text.length
        }
    }
    Text(text.take(n), modifier, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun HomeHeader(
    p: Float, total: Long, label: String, hidden: Boolean, onToggle: () -> Unit, accounts: List<Account>,
    onPick: (Long) -> Unit, name: String, income: Long, spent: Long, frac: Float?, caption: String,
    barColor: Color, onSettings: () -> Unit
) {
    val c = Artha.c
    val reduce = LocalReduceMotion.current
    val tilt = rememberTilt(enabled = !reduce)
    val open = (1f - p * 1.8f).coerceIn(0f, 1f)
    val small = ((p - 0.55f) * 2.2f).coerceIn(0f, 1f)
    val density = LocalDensity.current
    val who = if (name.isBlank()) "Welcome" else name

    Box(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                Column(Modifier.alpha(open)) {
                    Text(Dates.greeting(), style = ArthaType.label, color = Color.White.copy(alpha = 0.72f))
                    Typewriter(who, ArthaType.title, Color.White)
                }
                Text(
                    "Hi, $who", Modifier.alpha(small).align(Alignment.CenterStart), style = ArthaType.title, color = Color.White,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            CircleIconButton(Ic.Settings, "Settings", onSettings)
        }
        Column(Modifier.fillMaxWidth().padding(top = 72.dp).alpha(open)) {
            Column(
                Modifier.fillMaxWidth()
                    .graphicsLayer {
                        val t = tilt.value
                        rotationX = -t.x * 4f
                        rotationY = t.y * 4f
                        cameraDistance = 16f * density.density
                    }
                    .clip(RoundedCornerShape(Radius.l))
                    .background(Color.White.copy(alpha = 0.10f))
                    .drawBehind {
                        val t = tilt.value
                        val cx = size.width * (0.5f + t.y * 0.5f)
                        drawRect(
                            Brush.linearGradient(
                                listOf(Color.Transparent, Color.White.copy(alpha = 0.14f), Color.Transparent),
                                start = Offset(cx - size.width * 0.3f, 0f), end = Offset(cx + size.width * 0.3f, size.height)
                            )
                        )
                    }
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(Radius.l))
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        var menu by remember { mutableStateOf(false) }
                        Row(Modifier.pressable(onClick = { menu = true }), verticalAlignment = Alignment.CenterVertically) {
                            Text("Balance · $label", style = ArthaType.label, color = Color.White.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Icon(painterResource(Ic.ChevronDown), null, Modifier.size(16.dp), tint = Color.White.copy(alpha = 0.78f))
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("All accounts", style = ArthaType.body) }, onClick = { menu = false; onPick(0L) })
                            accounts.forEach { a ->
                                DropdownMenuItem(text = { Text(a.name, style = ArthaType.body) }, onClick = { menu = false; onPick(a.id) })
                            }
                        }
                    }
                    Box(
                        Modifier.size(36.dp).pressable(onClick = onToggle).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painterResource(if (hidden) Ic.Eye else Ic.EyeOff), if (hidden) "Show balance" else "Hide balance",
                            Modifier.size(20.dp), tint = Color.White
                        )
                    }
                }
                HideableMoney(total, hidden, ArthaType.display, Color.White, countUp = true)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("In ", style = ArthaType.label, color = Color.White.copy(alpha = 0.6f))
                    HideableMoney(income, hidden, ArthaType.label, Color.White.copy(alpha = 0.9f))
                    Text("   Out ", style = ArthaType.label, color = Color.White.copy(alpha = 0.6f))
                    HideableMoney(spent, hidden, ArthaType.label, Color.White.copy(alpha = 0.9f))
                    Text("  this month", style = ArthaType.label, color = Color.White.copy(alpha = 0.6f))
                }
            }
            Spacer(Modifier.height(14.dp))
            if (frac != null) ProgressLine(frac, track = Color.White.copy(alpha = 0.18f), fill = barColor, height = 8.dp)
            Spacer(Modifier.height(6.dp))
            Text(caption, style = ArthaType.label, color = Color.White.copy(alpha = 0.85f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AccountChip(a: Account, balance: Long, hidden: Boolean, onClick: () -> Unit) {
    val c = Artha.c
    ArthaCard(Modifier.width(168.dp), onClick = onClick, padding = 14.dp) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(c.forest100), contentAlignment = Alignment.Center) {
            Text(a.name.take(1).uppercase(), style = ArthaType.bodyStrong, color = c.accent)
        }
        Spacer(Modifier.height(10.dp))
        Text(a.name, style = ArthaType.label, color = c.ink400, maxLines = 1, overflow = TextOverflow.Ellipsis)
        HideableMoney(balance, hidden, ArthaType.amountM, c.ink900)
    }
}

@Composable
fun AccountDialog(acc: Account?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(acc?.name ?: "") }
    var initial by remember { mutableStateOf(if (acc != null) Money.plain(acc.initial) else "") }
    var tail by remember { mutableStateOf(acc?.tail ?: "") }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Artha.c.surfaceRaised,
        shape = RoundedCornerShape(Radius.xl),
        title = { Text(if (acc == null) "Add account" else "Edit account", style = ArthaType.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ArthaField(name, { name = it }, "Name")
                ArthaField(initial, { initial = it }, "Opening balance (₹)", keyboardType = KeyboardType.Decimal)
                ArthaField(
                    tail, { tail = it.filter { ch -> ch.isDigit() }.take(4) }, "Last 4 digits in bank SMS (optional)",
                    keyboardType = KeyboardType.Number
                )
            }
        },
        confirmButton = {
            ArthaButton("Save", {
                if (name.isBlank()) {
                    toast(ctx, "Give the account a name")
                } else {
                    val init = Money.parse(initial) ?: 0L
                    if (acc == null) Store.db.addAccount(name.trim(), 325, init, tail)
                    else Store.db.updateAccount(acc.copy(name = name.trim(), initial = init, tail = tail))
                    Store.bump()
                    onClose()
                }
            }, style = BtnStyle.Text)
        },
        dismissButton = {
            Row {
                if (acc != null) {
                    ArthaButton("Delete", {
                        if (Store.db.deleteAccount(acc.id)) { Store.bump(); onClose() }
                        else toast(ctx, "This account has transactions, so it can't be deleted")
                    }, style = BtnStyle.Destructive)
                }
                ArthaButton("Cancel", onClose, style = BtnStyle.Text)
            }
        }
    )
}

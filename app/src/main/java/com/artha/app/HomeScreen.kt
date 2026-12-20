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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun HomeScreen(onReview: () -> Unit, onReports: () -> Unit, onProfile: () -> Unit, onActivity: () -> Unit, onEdit: (Rec) -> Unit) {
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
    val scope = rememberCoroutineScope()
    var scanOpen by remember { mutableStateOf(false) }
    val name = remember(v) { prefs.name }
    // Home shows one account's balance, or all together, and keeps it hidden until the eye is tapped.
    val shownAcc = remember(v, accMap) { accMap[prefs.balanceAccount] }
    val total = if (shownAcc != null) bal[shownAcc.id] ?: 0L else bal.values.sum()
    val balLabel = shownAcc?.name ?: "All accounts"
    val hidden = prefs.balanceHidden && !Store.revealed

    val now = remember(v) { System.currentTimeMillis() }
    val streak = remember(v) { Streaks.current(prefs, now) }
    val quietDay = remember(v) { Streaks.noSpendNow(Store.db, now) }
    val recapDue = remember(v) { Recaps.pending(ctx, now) }

    ScreenFrame(
        headerMax = 216.dp, headerMin = 64.dp,
        header = { p ->
            HomeHeader(
                p, total, balLabel, hidden, { Store.revealed = !Store.revealed }, accounts,
                { prefs.balanceAccount = it; Store.bump() }, name, totals.first, totals.second, onProfile, pending
            )
        }
    ) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 36.dp, bottom = LocalBottomPad.current),
            verticalArrangement = Arrangement.spacedBy(32.dp)
        ) {
            if (streak >= 2) {
                item(key = "streak") {
                    Row(Modifier.fillMaxWidth().entrance("home-streak", 0), verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(Ic.Zap), null, Modifier.size(22.dp).breathe(0.1f, 1400), tint = c.gold500)
                        Spacer(Modifier.width(8.dp))
                        Text("$streak-day review streak. Keep it going.", style = ArthaType.bodyStrong, color = c.ink900)
                    }
                }
            }
            if (quietDay) {
                item(key = "quiet") {
                    Row(Modifier.fillMaxWidth().entrance("home-quiet", 0), verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(Ic.Leaf), null, Modifier.size(22.dp).breathe(0.06f, 2000), tint = c.income)
                        Spacer(Modifier.width(8.dp))
                        Text("No spending today so far. Lovely.", style = ArthaType.bodyStrong, color = c.ink900)
                    }
                }
            }
            recapDue?.let { w ->
                item(key = "recap") {
                    Row(
                        Modifier.fillMaxWidth().entrance("home-recap", 0).clip(RoundedCornerShape(Radius.l))
                            .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(c.forest900, c.forest700)))
                            .pressable(onClick = {
                                Recaps.markSeen(ctx, w.kind, w.from)
                                Store.recap = Recaps.build(Store.db, w.kind, w.from, w.to, now)
                                Store.bump()
                            }).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painterResource(Ic.Sparkles), null, Modifier.size(26.dp).breathe(0.08f, 1500), tint = c.gold500)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(Recaps.cardTitle(w.kind), style = ArthaType.bodyStrong, color = Color.White)
                            Text("Tap to see where the money went", style = ArthaType.label, color = Color.White.copy(alpha = 0.75f))
                        }
                        Icon(painterResource(Ic.ChevronRight), null, Modifier.size(20.dp), tint = Color.White)
                    }
                }
            }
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
                            MoneyText(totals.first, ArthaType.amountM, c.ink900, countUp = true)
                        }
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(painterResource(Ic.ArrowUpRight), null, Modifier.size(16.dp), tint = c.spend)
                                Spacer(Modifier.width(4.dp))
                                Text("Spent", style = ArthaType.label, color = c.ink400)
                            }
                            MoneyText(totals.second, ArthaType.amountM, c.ink900, countUp = true)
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
                item(key = "recent-list") {
                    Column(Modifier.fillMaxWidth()) {
                        recent.forEachIndexed { i, r ->
                            TxnRow(r, accMap, cats, { onEdit(r) }, Modifier.entrance("home-r${r.id}", 3 + i))
                        }
                    }
                }
            }
            item(key = "scan") {
                ArthaButton("Scan inbox", {
                    if (ctx.checkSelfPermission(android.Manifest.permission.READ_SMS) != android.content.pm.PackageManager.PERMISSION_GRANTED) toast(ctx, "Allow SMS access first (Settings)")
                    else scanOpen = true
                }, Modifier.fillMaxWidth(), style = BtnStyle.Secondary, icon = Ic.ScanLine)
            }
        }
    }
    if (scanOpen) {
        ScanDialog(onClose = { scanOpen = false }) { days ->
            scanOpen = false
            scope.launch(Dispatchers.IO) {
                val n = SmsIngest.scan(ctx, days)
                withContext(Dispatchers.Main) { toast(ctx, "Found $n new transactions"); Store.bump() }
            }
        }
    }
}

/** Asks how many days of the SMS inbox to look through. */
@Composable
private fun ScanDialog(onClose: () -> Unit, onScan: (Int) -> Unit) {
    val ctx = LocalContext.current
    var days by remember { mutableStateOf("30") }
    AlertDialog(
        onDismissRequest = onClose, containerColor = Artha.c.surfaceRaised, shape = RoundedCornerShape(Radius.xl),
        title = { Text("Scan inbox", style = ArthaType.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Look through bank SMS from the last number of days you choose. Ones already in Artha are skipped.", style = ArthaType.body, color = Artha.c.ink600)
                ArthaField(days, { days = it.filter { ch -> ch.isDigit() }.take(4) }, "Days", keyboardType = KeyboardType.Number)
            }
        },
        confirmButton = {
            ArthaButton("Scan", {
                val n = days.toIntOrNull() ?: 0
                if (n < 1) toast(ctx, "Enter at least 1 day") else onScan(n)
            }, style = BtnStyle.Text)
        },
        dismissButton = { ArthaButton("Cancel", onClose, style = BtnStyle.Text) }
    )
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
    onPick: (Long) -> Unit, name: String, income: Long, spent: Long, onProfile: () -> Unit, pending: Int
) {
    val c = Artha.c
    val reduce = LocalReduceMotion.current
    val tilt = rememberTilt(enabled = !reduce)
    val open = (1f - p * 1.8f).coerceIn(0f, 1f)
    val small = ((p - 0.55f) * 2.2f).coerceIn(0f, 1f)
    val density = LocalDensity.current
    val who = if (name.isBlank()) "Welcome" else name
    val skyHour = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }

    Box(Modifier.fillMaxSize().livingSky(skyHour, open).padding(horizontal = 24.dp)) {
        Row(Modifier.fillMaxWidth().height(72.dp), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Ic.Menu, "Menu", LocalOpenDrawer.current)
            Spacer(Modifier.width(18.dp))
            Box(Modifier.weight(1f)) {
                Column(Modifier.alpha(open)) {
                    val hour = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
                    val sky = when (hour) { in 5..8 -> Ic.Sunrise; in 9..16 -> Ic.Sun; in 17..19 -> Ic.Sunset; else -> Ic.Moon }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(sky), null, Modifier.size(15.dp), tint = c.gold500)
                        Spacer(Modifier.width(6.dp))
                        Text(Dates.greeting(), style = ArthaType.label, color = Color.White.copy(alpha = 0.8f))
                    }
                    Spacer(Modifier.height(3.dp))
                    Typewriter(who, ArthaType.title, Color.White)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (pending > 0) (if (pending == 1) "1 message waiting in Review" else "$pending messages waiting in Review")
                        else remember { java.text.SimpleDateFormat("EEEE, d MMMM", java.util.Locale.ENGLISH).format(java.util.Date()) },
                        style = ArthaType.overline, color = Color.White.copy(alpha = 0.62f), maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    "Hi, $who", Modifier.alpha(small).align(Alignment.CenterStart), style = ArthaType.title, color = Color.White,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Box(Modifier.size(44.dp).pressable(onClick = onProfile), contentAlignment = Alignment.Center) {
                AvatarView(40.dp, name)
            }
        }
        Column(Modifier.fillMaxWidth().padding(top = 92.dp).alpha(open)) {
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
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        var menu by remember { mutableStateOf(false) }
                        Row(Modifier.pressable(onClick = { menu = true }), verticalAlignment = Alignment.CenterVertically) {
                            Text("Balance · $label", style = ArthaType.label, color = Color.White.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Icon(painterResource(Ic.ChevronDown), null, Modifier.size(16.dp), tint = Color.White.copy(alpha = 0.78f))
                        }
                        ArthaSelect(
                            menu, "Show balance of",
                            listOf(SelItem(0L, "All accounts")) + accounts.map { a -> SelItem(a.id, a.name, { AccountTile(a, 36.dp) }) },
                            accounts.firstOrNull { it.name == label }?.id ?: 0L,
                            onPick = { menu = false; onPick(it) }, onClose = { menu = false }
                        )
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
                HideableMoney(total, hidden, ArthaType.amountL, Color.White, countUp = true)
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AccountDialog(acc: Account?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(acc?.name ?: "") }
    var initial by remember { mutableStateOf(if (acc != null) Money.plain(acc.initial) else "") }
    var tail by remember { mutableStateOf(acc?.tail ?: "") }
    var art by remember { mutableStateOf(acc?.art ?: 0) }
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
                Text("Icon", style = ArthaType.label, color = Artha.c.ink400)
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (1..AccountArt.count).forEach { i ->
                        val on = (if (art == 0) AccountArt.guess(name) else art) == i
                        Box(
                            Modifier.clip(RoundedCornerShape(Radius.m))
                                .border(if (on) 2.dp else 0.dp, if (on) Artha.c.forest500 else Color.Transparent, RoundedCornerShape(Radius.m))
                                .pressable(haptic = false, onClick = { art = i })
                        ) { AccountTile(i, 44.dp) }
                    }
                }
            }
        },
        confirmButton = {
            ArthaButton("Save", {
                if (name.isBlank()) {
                    toast(ctx, "Give the account a name")
                } else {
                    val init = Money.parse(initial) ?: 0L
                    if (acc == null) Store.db.addAccount(name.trim(), 325, init, tail, art)
                    else Store.db.updateAccount(acc.copy(name = name.trim(), initial = init, tail = tail, art = art))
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

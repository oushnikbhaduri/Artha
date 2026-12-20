/*
 * Artha - ReviewScreen.kt
 *
 * Review tab: a scrolling list of cards for approving queued bank SMS, bulk approval and the completion celebration.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Everything the person can change on one queued SMS before approving it. */
class Draft(p: Pending, cats: List<Category>, accounts: List<Account>) {
    var type by mutableIntStateOf(if (p.debit) EXPENSE else INCOME)
    var amount by mutableStateOf(Money.plain(p.amount))
    var note by mutableStateOf(Suggest.noteFromPayee(p.payee))
    var catId by mutableLongStateOf(Suggest.category(Store.db, p.payee, p.body, if (p.debit) EXPENSE else INCOME, cats))
    var accId by mutableLongStateOf(Suggest.account(p, accounts))
    var time by mutableLongStateOf(p.received)
    var showSms by mutableStateOf(false)
    var expanded by mutableStateOf(false)
}

@Composable
fun ReviewScreen(onHome: () -> Unit) {
    val ctx = LocalContext.current
    val c = Artha.c
    val v = Store.version
    val list = remember(v) { Store.db.pendingList() }
    val accounts = remember(v) { Store.db.accounts() }
    val cats = remember(v) { Store.db.categories() }
    val rules = remember(v) { Store.db.rules() }
    val drafts = remember { HashMap<Long, Draft>() }
    var skipped by remember { mutableStateOf(listOf<Long>()) }
    // Skipped cards drop to the bottom, in the order they were skipped.
    val ordered = remember(list, skipped) { list.sortedBy { if (it.id in skipped) 1 + skipped.indexOf(it.id) else 0 } }
    val total = Session.approved + list.size
    val progress = if (total == 0) 0f else Session.approved.toFloat() / total
    val known = remember(ordered, rules) {
        ordered.filter {
            Suggest.fromRules(rules, it.payee, if (it.debit) EXPENSE else INCOME) != null && Suggest.account(it, accounts) != 0L
        }
    }
    var confirmBulk by remember { mutableStateOf(false) }
    var selecting by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(setOf<Long>()) }
    var confirmPickedDiscard by remember { mutableStateOf(false) }
    val chosen = list.filter { it.id in picked }
    val allPicked = list.isNotEmpty() && chosen.size == list.size
    LaunchedEffect(list.isEmpty()) {
        if (list.isEmpty()) { selecting = false; picked = emptySet(); Streaks.mark(Prefs(ctx), System.currentTimeMillis()) }
    }

    ScreenFrame(
        headerMax = 124.dp,
        header = {
            Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircleIconButton(Ic.Menu, "Menu", LocalOpenDrawer.current)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Today's review", style = ArthaType.title, color = Color.White)
                        Text(
                            if (list.isEmpty()) "Nothing waiting" else "${list.size} waiting · ${Session.approved} done",
                            style = ArthaType.label, color = Color.White.copy(alpha = 0.75f)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                ProgressLine(progress, track = Color.White.copy(alpha = 0.18f), fill = c.gold500, height = 8.dp)
            }
        }
    ) {
        if (list.isEmpty()) {
            if (Session.approved > 0) {
                Celebration(onHome)
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState("Nothing to review", "New bank SMS will land here, ready for a quick look.", Ic.Inbox)
                }
            }
        } else {
            Box(Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize().padding(horizontal = 20.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 12.dp, bottom = LocalBottomPad.current + (if (selecting) 96.dp else 12.dp)),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item("bulk") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        if (selecting) {
                            ArthaButton(if (allPicked) "Clear all" else "Select all ${list.size}", { picked = if (allPicked) emptySet() else list.map { it.id }.toSet() }, style = BtnStyle.Text, icon = Ic.Check)
                            ArthaButton("Done", { selecting = false; picked = emptySet() }, style = BtnStyle.Text)
                        } else {
                            ArthaButton("Select", { selecting = true }, style = BtnStyle.Text, icon = Ic.Check)
                            if (known.isNotEmpty()) ArthaButton("Approve ${known.size} known", { confirmBulk = true }, style = BtnStyle.Text, icon = Ic.Sparkles)
                        }
                    }
                }
                items(ordered, key = { it.id }) { p ->
                    val d = drafts.getOrPut(p.id) { Draft(p, cats, accounts) }
                    if (selecting) {
                        val on = p.id in picked
                        ArthaCard(
                            Modifier.fillMaxWidth().animateItem().pressable(haptic = true, onClick = { picked = if (on) picked - p.id else picked + p.id }),
                            padding = 14.dp
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(24.dp).clip(RoundedCornerShape(50))
                                        .background(if (on) c.income else Color.Transparent)
                                        .border(2.dp, if (on) c.income else c.ink400, RoundedCornerShape(50)),
                                    contentAlignment = Alignment.Center
                                ) { if (on) Icon(painterResource(Ic.Check), null, Modifier.size(16.dp), tint = Color.White) }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(Suggest.noteFromPayee(p.payee).ifBlank { "Payment" }, style = ArthaType.bodyStrong, color = c.ink900, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        Dates.day(p.received) + (accounts.firstOrNull { it.id == d.accId }?.name?.let { " · $it" } ?: ""),
                                        style = ArthaType.label, color = c.ink400, maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                }
                                MoneyText(p.amount, ArthaType.bodyStrong, if (p.debit) c.spend else c.income, sign = if (p.debit) "−" else "+")
                            }
                        }
                        return@items
                    }
                    ReviewCard(
                        p = p, d = d, cats = cats, accounts = accounts, canSkip = ordered.size > 1,
                        onApprove = { approveOne(ctx, p, d) },
                        onSkip = { skipped = skipped + p.id },
                        onDismiss = { Store.db.setPendingStatus(p.id, 2); Store.bump() },
                        modifier = Modifier.animateItem()
                    )
                }
            }
            if (selecting) {
                ArthaCard(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = LocalBottomPad.current + 8.dp),
                    padding = 12.dp
                ) {
                    Text(if (chosen.isEmpty()) "Tap messages to select them" else "${chosen.size} selected", style = ArthaType.label, color = c.ink600)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReviewAction("Approve", Ic.Check, c.income, Modifier.weight(1f)) {
                            if (chosen.isEmpty()) { toast(ctx, "Select some messages first"); return@ReviewAction }
                            var n = 0; var skippedN = 0
                            for (item in chosen) {
                                val d = drafts.getOrPut(item.id) { Draft(item, cats, accounts) }
                                val a = Money.parse(d.amount)
                                if (a == null || a <= 0 || d.accId == 0L) { skippedN++; continue }
                                Store.db.approve(item, Rec(0, d.time, d.type, a, d.note.trim(), d.accId, d.catId), Suggest.keyFromPayee(item.payee))
                                Session.approved++
                                if (d.type == EXPENSE) Session.spent += a else Session.received += a
                                n++
                            }
                            picked = emptySet()
                            Store.bump()
                            toast(ctx, if (skippedN > 0) "Approved $n. $skippedN need an account first" else "Approved $n transactions")
                        }
                        ReviewAction("Discard", Ic.X, c.spend, Modifier.weight(1f)) {
                            if (chosen.isEmpty()) toast(ctx, "Select some messages first") else confirmPickedDiscard = true
                        }
                    }
                }
            }
            }
        }
    }

    if (confirmPickedDiscard) {
        ConfirmDialog(
            "Discard ${chosen.size} messages?", "They aren't transactions, so nothing will be added and they won't come back.", "Discard",
            onConfirm = {
                chosen.forEach { Store.db.setPendingStatus(it.id, 2) }
                picked = emptySet(); confirmPickedDiscard = false; Store.bump()
            },
            onDismiss = { confirmPickedDiscard = false }
        )
    }

    if (confirmBulk) {
        AlertDialog(
            onDismissRequest = { confirmBulk = false },
            containerColor = c.surfaceRaised, shape = RoundedCornerShape(Radius.xl),
            title = { Text("Approve ${known.size} known payees?", style = ArthaType.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Artha has seen these payees before, will use the category you chose last time, and the account matches the SMS.", style = ArthaType.body, color = c.ink600)
                    known.take(6).forEach {
                        Text(
                            "• ${Suggest.noteFromPayee(it.payee).ifBlank { "Payment" }}  ${Money.fmt(it.amount)}",
                            style = ArthaType.label, color = c.ink900, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (known.size > 6) Text("and ${known.size - 6} more", style = ArthaType.label, color = c.ink400)
                }
            },
            confirmButton = {
                ArthaButton("Approve all", {
                    var n = 0
                    for (item in known) {
                        val t = if (item.debit) EXPENSE else INCOME
                        val cat = Suggest.fromRules(rules, item.payee, t) ?: continue
                        Store.db.approve(
                            item,
                            Rec(0, item.received, t, item.amount, Suggest.noteFromPayee(item.payee), Suggest.account(item, accounts), cat),
                            Suggest.keyFromPayee(item.payee)
                        )
                        Session.approved++
                        if (t == EXPENSE) Session.spent += item.amount else Session.received += item.amount
                        n++
                    }
                    confirmBulk = false
                    Store.bump()
                    toast(ctx, "Approved $n transactions")
                }, style = BtnStyle.Text)
            },
            dismissButton = { ArthaButton("Not now", { confirmBulk = false }, style = BtnStyle.Text) }
        )
    }
}

private fun approveOne(ctx: android.content.Context, p: Pending, d: Draft) {
    val a = Money.parse(d.amount)
    when {
        a == null || a <= 0 -> { toast(ctx, "Enter an amount first"); d.expanded = true }
        d.accId == 0L -> toast(ctx, "Choose an account first")
        else -> {
            Store.db.approve(p, Rec(0, d.time, d.type, a, d.note.trim(), d.accId, d.catId), Suggest.keyFromPayee(p.payee))
            Session.approved++
            if (d.type == EXPENSE) Session.spent += a else Session.received += a
            Store.bump()
        }
    }
}

// ------------------------------------------------------------------ the cards

@Composable
private fun ReviewCard(
    p: Pending, d: Draft, cats: List<Category>, accounts: List<Account>, canSkip: Boolean,
    onApprove: () -> Unit, onSkip: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier
) {
    val c = Artha.c
    val view = LocalView.current
    val shape = RoundedCornerShape(Radius.xl)
    val amountColor = if (d.type == EXPENSE) c.spend else c.income
    val needsAccount = d.accId == 0L
    var accMenu by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    val reduce = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    val prog = remember { Animatable(0f) }
    var leaving by remember { mutableStateOf(0) } // 1 = approving, 2 = discarding
    fun leave(kind: Int, then: () -> Unit) {
        if (leaving != 0) return
        if (reduce) { then(); return }
        leaving = kind
        scope.launch {
            prog.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
            then()
            prog.snapTo(0f)
            leaving = 0
        }
    }
    val catName = cats.firstOrNull { it.id == d.catId }?.name

    Column(
        modifier.fillMaxWidth()
            .graphicsLayer {
                val p = prog.value
                alpha = 1f - 0.95f * ((p - 0.35f) / 0.65f).coerceIn(0f, 1f)
                if (leaving == 1) { translationX = size.width * 0.28f * p; rotationZ = 3f * p }
                else if (leaving == 2) { scaleY = 1f - 0.45f * p; scaleX = 1f - 0.1f * p }
            }
            .drawWithContent {
                drawContent()
                val p = prog.value
                if (leaving == 1 && p > 0f) {
                    for (i in 0 until 12) {
                        val ang = Math.toRadians(i * 30.0)
                        val dist = 10.dp.toPx() + p * 80.dp.toPx()
                        drawCircle(
                            (if (i % 2 == 0) c.income else c.gold500).copy(alpha = (1f - p) * 0.9f), 4.dp.toPx() * (1f - p * 0.5f),
                            Offset(size.width * 0.8f + (cos(ang) * dist).toFloat(), size.height * 0.5f + (sin(ang) * dist).toFloat())
                        )
                    }
                }
            }
            .animateContentSize().elev(2, shape).clip(shape).background(c.surfaceRaised)
            .border(1.dp, if (needsAccount) c.line else c.forest500.copy(alpha = 0.35f), shape).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary: tap to open the editor below.
        Row(
            Modifier.fillMaxWidth().pressable(haptic = false, onClick = { d.expanded = !d.expanded }),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    Suggest.noteFromPayee(p.payee).ifBlank { p.sender.ifBlank { "Bank SMS" } }.let { if (d.note.isNotBlank()) d.note else it },
                    style = ArthaType.bodyStrong, color = c.ink900, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${Dates.dayShort(d.time)}, ${Dates.time(d.time)}" + (catName?.let { " · $it" } ?: ""),
                    style = ArthaType.label, color = c.ink400, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            val a = Money.parse(d.amount) ?: 0L
            MoneyText(a, ArthaType.amountM, amountColor, sign = if (d.type == EXPENSE) "−" else "+")
            Spacer(Modifier.width(8.dp))
            Icon(painterResource(if (d.expanded) Ic.ChevronUp else Ic.ChevronDown), null, Modifier.size(20.dp), tint = c.ink400)
        }

        // Account: required before approving.
        Box {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.m))
                    .background(if (needsAccount) c.gold100 else c.sage50)
                    .pressable(haptic = false, onClick = { accMenu = true }).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Account", style = ArthaType.label, color = c.ink600, modifier = Modifier.weight(1f))
                Text(
                    accounts.firstOrNull { it.id == d.accId }?.name ?: "Choose account",
                    style = ArthaType.bodyStrong, color = if (needsAccount) c.ink900 else c.accent
                )
                Spacer(Modifier.width(6.dp))
                Icon(painterResource(Ic.ChevronDown), null, Modifier.size(18.dp), tint = c.ink400)
            }
            ArthaSelect(
                accMenu, "Account", accounts.map { a -> SelItem(a.id, a.name, { AccountTile(a, 36.dp) }) }, d.accId.takeIf { it != 0L },
                onPick = { accMenu = false; d.accId = it }, onClose = { accMenu = false }
            )
        }

        if (d.expanded) ReviewEditor(p, d, cats)

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ReviewAction("Approve", Ic.Check, c.income, Modifier.weight(1f)) {
                if (needsAccount) { Haptics.reject(view); onApprove() } else { Haptics.confirm(view); leave(1) { onApprove() } }
            }
            ReviewAction("Discard", Ic.X, c.spend, Modifier.weight(1f)) { Haptics.tick(view); confirmDiscard = true }
        }
    }
    if (confirmDiscard) {
        ConfirmDialog(
            "Discard this message?", "It isn't a transaction, so it won't be added and won't come back.", "Discard",
            onConfirm = { confirmDiscard = false; Haptics.reject(view); leave(2) { onDismiss() } }, onDismiss = { confirmDiscard = false }
        )
    }
}

/** A soft tinted button: a drop of green for approve, red for discard. */
@Composable
private fun ReviewAction(text: String, icon: Int, tone: androidx.compose.ui.graphics.Color, modifier: Modifier, onClick: () -> Unit) {
    val c = Artha.c
    val shape = RoundedCornerShape(Radius.m)
    Row(
        modifier.pressable(onClick = onClick).height(52.dp).clip(shape)
            .background(tone.copy(alpha = if (c.dark) 0.20f else 0.13f))
            .border(1.dp, tone.copy(alpha = 0.40f), shape),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        Icon(painterResource(icon), null, Modifier.size(20.dp), tint = tone)
        Spacer(Modifier.width(8.dp))
        Text(text, style = ArthaType.bodyStrong, color = tone, maxLines = 1)
    }
}

@Composable
private fun ReviewEditor(p: Pending, d: Draft, cats: List<Category>) {
    val ctx = LocalContext.current
    val c = Artha.c
    val typeCats = cats.filter { it.type == d.type }
    val amountColor = if (d.type == EXPENSE) c.spend else c.income
    var catMenu by remember { mutableStateOf(false) }
    var newCat by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Divider()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.sender.ifBlank { "Bank SMS" }, style = ArthaType.label, color = c.ink400, modifier = Modifier.weight(1f), maxLines = 1)
        }
        Segmented(listOf("Expense", "Income"), if (d.type == EXPENSE) 0 else 1, {
            d.type = if (it == 0) EXPENSE else INCOME
            d.catId = Suggest.category(Store.db, p.payee, p.body, d.type, cats)
        })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("₹", style = ArthaType.amountL.copy(fontSize = ArthaType.amountL.fontSize * 0.7f), color = amountColor.copy(alpha = 0.7f))
            BasicTextField(
                value = d.amount,
                onValueChange = { s -> d.amount = s.filter { ch -> ch.isDigit() || ch == '.' }.take(12) },
                textStyle = ArthaType.amountL.copy(color = amountColor),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true, cursorBrush = SolidColor(amountColor), modifier = Modifier.weight(1f)
            )
        }
        BasicTextField(
            value = d.note, onValueChange = { d.note = it.take(80) },
            textStyle = ArthaType.bodyStrong.copy(color = c.ink900), singleLine = true, cursorBrush = SolidColor(c.accent),
            decorationBox = { inner ->
                Box {
                    if (d.note.isEmpty()) Text("Add a note", style = ArthaType.bodyStrong, color = c.ink400)
                    inner()
                }
            }
        )
        Divider()
        Box {
            InfoRow("Category", typeCats.firstOrNull { it.id == d.catId }?.name ?: "Choose", onClick = { catMenu = true }, trailing = Ic.ChevronDown)
            ArthaSelect(
                catMenu, "Category",
                listOf(SelItem(-1L, "New category", { Icon(painterResource(Ic.Plus), null, Modifier.size(32.dp), tint = c.accent) }, accent = true)) +
                    typeCats.map { cat -> SelItem(cat.id, cat.name, { CategoryTile(cat.name, size = 36.dp) }) },
                d.catId,
                onPick = { catMenu = false; if (it == -1L) newCat = true else d.catId = it }, onClose = { catMenu = false }
            )
        }
        Divider()
        InfoRow("Date", Dates.day(d.time), onClick = { pickDate(ctx, d.time) { d.time = it } })
        Divider()
        InfoRow("Time", Dates.time(d.time), onClick = { pickTime(ctx, d.time) { d.time = it } })
        Row(Modifier.fillMaxWidth().pressable(haptic = false, onClick = { d.showSms = !d.showSms }).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(Ic.MessageSquareText), null, Modifier.size(18.dp), tint = c.ink400)
            Spacer(Modifier.width(8.dp))
            Text(if (d.showSms) "Hide message" else "Show message", style = ArthaType.label, color = c.ink600)
        }
        AnimatedVisibility(d.showSms, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Text(
                p.body, style = ArthaType.label, color = c.ink600,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.s)).background(c.sage50).padding(12.dp)
            )
        }
    }
    if (newCat) NewCategoryDialog(d.type, onClose = { newCat = false }, onCreated = { d.catId = it })
}

// ------------------------------------------------------------------ celebration

@Composable
private fun Celebration(onHome: () -> Unit) {
    val c = Artha.c
    val reduce = LocalReduceMotion.current
    val view = LocalView.current
    val sweep = remember { Animatable(if (reduce) 1f else 0f) }
    val check = remember { Animatable(if (reduce) 1f else 0f) }
    val burst = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        Haptics.confirm(view)
        if (!reduce) {
            launch { sweep.animateTo(1f, tween(Motion.XL, easing = FastOutSlowInEasing)) }
            launch { delay(300); check.animateTo(1f, Motion.lively()) }
            launch { delay(500); burst.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
        }
    }
    val parts = buildList {
        if (Session.approved > 0) add("${Session.approved} approved")
        if (Session.spent > 0) add("${Money.fmt(Session.spent)} spent")
        if (Session.received > 0) add("${Money.fmt(Session.received)} received")
    }
    Column(
        Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 6.dp.toPx()
                val r = size.minDimension / 2 - 34.dp.toPx()
                drawArc(
                    c.gold500, -90f, 360f * sweep.value, false,
                    Offset(center.x - r, center.y - r), Size(2 * r, 2 * r), style = Stroke(stroke, cap = StrokeCap.Round)
                )
                val a = if (burst.value <= 0f) 0f else 1f - burst.value
                for (i in 0 until 12) {
                    val ang = Math.toRadians(i * 30.0 + 15.0)
                    val dist = r + 14.dp.toPx() + burst.value * 30.dp.toPx()
                    drawCircle(
                        (if (i % 2 == 0) c.gold500 else c.forest500).copy(alpha = a), 3.5.dp.toPx(),
                        Offset(center.x + (cos(ang) * dist).toFloat(), center.y + (sin(ang) * dist).toFloat())
                    )
                }
            }
            Icon(
                painterResource(Ic.Check), null, tint = c.gold500,
                modifier = Modifier.size(56.dp).graphicsLayer { scaleX = check.value; scaleY = check.value; alpha = check.value.coerceIn(0f, 1f) }.breathe(0.06f)
            )
            Icon(
                painterResource(Ic.Leaf), null, tint = c.forest500,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 20.dp, end = 24.dp).size(28.dp)
                    .graphicsLayer { scaleX = burst.value; scaleY = burst.value }.sway(9f)
            )
        }
        Spacer(Modifier.height(20.dp))
        Text("All caught up. Nice work today.", style = ArthaType.title, color = c.ink900, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(parts.joinToString(" · "), style = ArthaType.body, color = c.ink400, textAlign = TextAlign.Center)
        Spacer(Modifier.height(28.dp))
        ArthaButton("Back to Home", { Session.reset(); onHome() }, Modifier.fillMaxWidth())
    }
}

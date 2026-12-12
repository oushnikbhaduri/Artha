/*
 * Artha - ReviewScreen.kt
 *
 * Review tab: swipeable card stack for approving queued bank SMS, bulk approval and the completion celebration.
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
class Draft(p: Pending, cats: List<Category>, accounts: List<Account>, defaultAcc: Long) {
    var type by mutableIntStateOf(if (p.debit) EXPENSE else INCOME)
    var amount by mutableStateOf(Money.plain(p.amount))
    var note by mutableStateOf(Suggest.noteFromPayee(p.payee))
    var catId by mutableLongStateOf(Suggest.category(Store.db, p.payee, p.body, if (p.debit) EXPENSE else INCOME, cats))
    var accId by mutableLongStateOf(Suggest.account(p, accounts, defaultAcc))
    var time by mutableLongStateOf(p.received)
    var showSms by mutableStateOf(false)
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
    val defaultAcc = remember { Prefs(ctx).defaultAccount }
    var rot by remember { mutableIntStateOf(0) }
    val ordered = remember(list, rot) {
        if (list.isEmpty()) list else { val k = rot % list.size; list.drop(k) + list.take(k) }
    }
    val total = Session.approved + list.size
    val progress = if (total == 0) 0f else Session.approved.toFloat() / total
    val known = remember(ordered, rules) {
        ordered.filter { Suggest.fromRules(rules, it.payee, if (it.debit) EXPENSE else INCOME) != null }
    }
    var confirmBulk by remember { mutableStateOf(false) }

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
                            if (list.isEmpty()) "Nothing waiting" else "${Session.approved + 1} of $total",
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
            Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 12.dp, bottom = LocalBottomPad.current - 8.dp)) {
                if (known.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        ArthaButton("Approve ${known.size} known", { confirmBulk = true }, style = BtnStyle.Text, icon = Ic.Sparkles)
                    }
                }
                ReviewStack(
                    items = ordered, accounts = accounts, cats = cats, defaultAcc = defaultAcc,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    onApprove = { p, d -> approveOne(p, d) },
                    onSkip = { rot++ },
                    onDismiss = { p -> Store.db.setPendingStatus(p.id, 2); Store.bump() }
                )
            }
        }
    }

    if (confirmBulk) {
        AlertDialog(
            onDismissRequest = { confirmBulk = false },
            containerColor = c.surfaceRaised, shape = RoundedCornerShape(Radius.xl),
            title = { Text("Approve ${known.size} known payees?", style = ArthaType.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Artha has seen these payees before and will use the category you chose last time.", style = ArthaType.body, color = c.ink600)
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
                            Rec(0, item.received, t, item.amount, Suggest.noteFromPayee(item.payee), Suggest.account(item, accounts, defaultAcc), cat),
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

private fun approveOne(p: Pending, d: Draft) {
    val a = Money.parse(d.amount) ?: return
    Store.db.approve(p, Rec(0, d.time, d.type, a, d.note.trim(), d.accId, d.catId), Suggest.keyFromPayee(p.payee))
    Session.approved++
    if (d.type == EXPENSE) Session.spent += a else Session.received += a
    Store.bump()
}

// ------------------------------------------------------------------ the stack

@Composable
private fun ReviewStack(
    items: List<Pending>, accounts: List<Account>, cats: List<Category>, defaultAcc: Long,
    modifier: Modifier, onApprove: (Pending, Draft) -> Unit, onSkip: () -> Unit, onDismiss: (Pending) -> Unit
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val reduce = LocalReduceMotion.current
    val c = Artha.c
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(Radius.xl)

    BoxWithConstraints(modifier) {
        val widthPx = with(density) { maxWidth.toPx() }
        val top = items[0]
        val offX = remember(top.id) { Animatable(0f) }
        val appear = remember(top.id) { Animatable(if (reduce) 1f else 0.94f) }
        val draft = remember(top.id) { Draft(top, cats, accounts, defaultAcc) }
        var dragging by remember(top.id) { mutableStateOf(false) }
        val lift by animateFloatAsState(if (dragging && !reduce) 1.02f else 1f, Motion.soft(), label = "lift")
        LaunchedEffect(top.id) { appear.animateTo(1f, Motion.soft()) }

        val drag = (abs(offX.value) / (widthPx * 0.5f)).coerceIn(0f, 1f)
        val cardH = maxHeight - 28.dp

        // Cards waiting behind the top one.
        val behind = minOf(2, items.size - 1)
        for (idx in behind downTo 1) {
            val p = items[idx]
            Column(
                Modifier.fillMaxWidth().height(cardH)
                    .graphicsLayer {
                        val s0 = 1f - 0.06f * idx
                        val s1 = 1f - 0.06f * (idx - 1)
                        val s = s0 + (s1 - s0) * drag
                        scaleX = s; scaleY = s
                        translationY = with(density) { (10.dp * idx).toPx() + ((10.dp * (idx - 1)).toPx() - (10.dp * idx).toPx()) * drag }
                        transformOrigin = TransformOrigin(0.5f, 0f)
                    }
                    .elev(2, shape).clip(shape).background(c.surface).border(1.dp, c.line, shape).padding(24.dp)
            ) {
                MoneyText(p.amount, ArthaType.amountL, if (p.debit) c.spend else c.income, sign = if (p.debit) "−" else "+")
                Text(Suggest.noteFromPayee(p.payee).ifBlank { "Payment" }, style = ArthaType.title, color = c.ink900, maxLines = 1)
            }
        }

        suspend fun commit(dir: Int) {
            if (dir > 0) {
                val a = Money.parse(draft.amount)
                if (a == null || a <= 0) {
                    toast(ctx, "Enter an amount first")
                    Haptics.reject(view)
                    offX.animateTo(0f, Motion.soft())
                    return
                }
            }
            offX.animateTo(dir * widthPx * 1.4f, spring(dampingRatio = 0.9f, stiffness = 320f))
            if (dir > 0) { Haptics.confirm(view); onApprove(top, draft) } else { Haptics.tick(view); onSkip() }
        }

        Box(
            Modifier.fillMaxWidth().height(cardH)
                .graphicsLayer {
                    val t = if (widthPx > 0) offX.value / widthPx else 0f
                    translationX = offX.value
                    rotationZ = t * 8f
                    rotationY = if (reduce) 0f else t * 10f
                    cameraDistance = 12f * density.density
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    val s = appear.value * lift
                    scaleX = s; scaleY = s
                }
                .elev(3, shape).clip(shape).background(c.surfaceRaised).border(1.dp, c.line, shape)
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { d -> scope.launch { offX.snapTo(offX.value + d) } },
                    onDragStarted = { dragging = true },
                    onDragStopped = { vel ->
                        dragging = false
                        scope.launch {
                            val x = offX.value
                            val dir = when {
                                x > widthPx * 0.35f || vel > 1800f -> 1
                                (x < -widthPx * 0.35f || vel < -1800f) && items.size > 1 -> -1
                                else -> 0
                            }
                            if (dir == 0) offX.animateTo(0f, Motion.soft()) else commit(dir)
                        }
                    }
                )
        ) {
            ReviewCardContent(
                p = top, d = draft, cats = cats, accounts = accounts, canSkip = items.size > 1,
                onApprove = { scope.launch { commit(1) } },
                onSkip = { scope.launch { commit(-1) } },
                onDismiss = { Haptics.reject(view); onDismiss(top) }
            )
            // Stamps that fade in with the drag.
            val stampA = (abs(offX.value) / (widthPx * 0.3f)).coerceIn(0f, 1f)
            if (offX.value > 0f) {
                Stamp("APPROVE", c.income, Modifier.align(Alignment.TopStart).padding(24.dp).rotate(-12f).alpha(stampA))
            } else if (offX.value < 0f && items.size > 1) {
                Stamp("SKIP", c.ink600, Modifier.align(Alignment.TopEnd).padding(24.dp).rotate(12f).alpha(stampA))
            }
        }
    }
}

@Composable
private fun Stamp(text: String, color: Color, modifier: Modifier) {
    Text(
        text, modifier.border(2.dp, color, RoundedCornerShape(Radius.xs)).padding(horizontal = 10.dp, vertical = 4.dp),
        style = ArthaType.bodyStrong, color = color
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewCardContent(
    p: Pending, d: Draft, cats: List<Category>, accounts: List<Account>, canSkip: Boolean,
    onApprove: () -> Unit, onSkip: () -> Unit, onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val c = Artha.c
    val typeCats = cats.filter { it.type == d.type }
    val base = remember(d.type, p.id) {
        val used = Store.db.categoryUse(System.currentTimeMillis() - 90L * 86_400_000L, d.type)
        (listOf(d.catId) + used).distinct().filter { id -> typeCats.any { it.id == id } }.take(4)
    }
    val chips = if (d.catId in base || d.catId == 0L) base else base + d.catId
    var more by remember { mutableStateOf(false) }
    var newCat by remember { mutableStateOf(false) }
    val amountColor = if (d.type == EXPENSE) c.spend else c.income

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.sender.ifBlank { "Bank SMS" }, style = ArthaType.label, color = c.ink400, modifier = Modifier.weight(1f), maxLines = 1)
            Text("${Dates.dayShort(p.received)}, ${Dates.time(p.received)}", style = ArthaType.label, color = c.ink400)
        }
        Segmented(listOf("Expense", "Income"), if (d.type == EXPENSE) 0 else 1, {
            d.type = if (it == 0) EXPENSE else INCOME
            d.catId = Suggest.category(Store.db, p.payee, p.body, d.type, cats)
        })
        Row(verticalAlignment = Alignment.Bottom) {
            Text(if (d.type == EXPENSE) "−" else "+", style = ArthaType.amountL, color = amountColor)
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
            textStyle = ArthaType.title.copy(color = c.ink900), singleLine = true, cursorBrush = SolidColor(c.accent),
            decorationBox = { inner ->
                Box {
                    if (d.note.isEmpty()) Text("Add a note", style = ArthaType.title, color = c.ink400)
                    inner()
                }
            }
        )
        SectionLabel("Category")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            chips.forEach { id ->
                val cat = typeCats.firstOrNull { it.id == id } ?: return@forEach
                ArthaChip(cat.name, selected = d.catId == id, onClick = { d.catId = id }, icon = CategoryStyle.of(cat.name).icon)
            }
            ArthaChip("More", selected = false, onClick = { more = true }, icon = Ic.ChevronDown)
        }
        Divider()
        PickerRow("Account", accounts.firstOrNull { it.id == d.accId }?.name ?: "-", accounts.map { it.id to it.name }, { d.accId = it })
        InfoRow("Date", Dates.day(d.time), onClick = { pickDate(ctx, d.time) { d.time = it } })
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
        Spacer(Modifier.height(2.dp))
        ArthaButton("Approve", onApprove, Modifier.fillMaxWidth(), icon = Ic.Check)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            if (canSkip) ArthaButton("Skip", onSkip, style = BtnStyle.Text)
            ArthaButton("Not a transaction", onDismiss, style = BtnStyle.Text)
        }
    }

    if (more) {
        AlertDialog(
            onDismissRequest = { more = false }, containerColor = c.surfaceRaised, shape = RoundedCornerShape(Radius.xl),
            title = { Text("Choose a category", style = ArthaType.title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Row(
                        Modifier.fillMaxWidth().pressable(onClick = { more = false; newCat = true }).padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(Radius.m)).background(c.forest100), contentAlignment = Alignment.Center) {
                            Icon(painterResource(Ic.Plus), null, Modifier.size(20.dp), tint = c.accent)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text("New category", style = ArthaType.bodyStrong, color = c.accent, modifier = Modifier.weight(1f))
                    }
                    typeCats.forEach { cat ->
                        Row(
                            Modifier.fillMaxWidth().pressable(onClick = { d.catId = cat.id; more = false }).padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryTile(cat.name, size = 40.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(cat.name, style = ArthaType.bodyStrong, color = c.ink900, modifier = Modifier.weight(1f))
                            if (d.catId == cat.id) Icon(painterResource(Ic.Check), null, Modifier.size(18.dp), tint = c.accent)
                        }
                    }
                }
            },
            confirmButton = { ArthaButton("Close", { more = false }, style = BtnStyle.Text) }
        )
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
                modifier = Modifier.size(56.dp).graphicsLayer { scaleX = check.value; scaleY = check.value; alpha = check.value.coerceIn(0f, 1f) }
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

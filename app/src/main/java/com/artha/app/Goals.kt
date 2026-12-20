/*
 * Artha - Goals.kt
 *
 * Savings goals: a jar that fills as you put money aside, with a gentle celebration when it is full.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/** Whole days from now until [due], rounded up; negative when it has passed. */
fun daysUntil(due: Long, now: Long = System.currentTimeMillis()): Int = ceil((due - now) / 86_400_000.0).toInt()

/** What to put aside each month to reach [target] from [saved] by [due], or 0 when there is no deadline or it is done. */
fun goalPerMonth(target: Long, saved: Long, due: Long, now: Long = System.currentTimeMillis()): Long {
    val left = target - saved
    if (due <= 0 || left <= 0 || due <= now) return 0
    val months = ceil(daysUntil(due, now) / 30.0).coerceAtLeast(1.0)
    return ceil(left / months).toLong()
}

@Composable
fun GoalsScreen(onClose: () -> Unit) {
    val c = Artha.c
    val v = Store.version
    val goals = remember(v) { Store.db.goals().sortedBy { it.saved >= it.target } }
    var editing by remember { mutableStateOf<Goal?>(null) }
    var adding by remember { mutableStateOf<Goal?>(null) }
    var reached by remember { mutableStateOf<String?>(null) }

    SubScreen("Savings goals", onBack = onClose) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "add") {
                ArthaButton("New goal", { editing = Goal(0, "", 0, 0, 0) }, Modifier.fillMaxWidth(), style = BtnStyle.Secondary, icon = Ic.Plus)
            }
            if (goals.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "Put money aside for something: a trip, a phone, an emergency fund. Add to the jar whenever you set some aside and watch it fill.",
                        style = ArthaType.body, color = c.ink600
                    )
                }
            }
            items(goals, key = { it.id }) { g ->
                val f = if (g.target > 0) (g.saved.toFloat() / g.target).coerceIn(0f, 1f) else 0f
                ArthaCard(Modifier.fillMaxWidth().entrance("goal-${g.id}", 0), padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Jar(f, Modifier.size(width = 64.dp, height = 78.dp))
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(g.name, style = ArthaType.bodyStrong, color = c.ink900, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MoneyText(g.saved, ArthaType.label, c.ink900)
                                Text(" of ", style = ArthaType.label, color = c.ink400)
                                MoneyText(g.target, ArthaType.label, c.ink600)
                            }
                            Spacer(Modifier.height(8.dp))
                            ProgressLine(f, fill = if (f >= 1f) c.income else c.gold500, height = 8.dp)
                            Spacer(Modifier.height(6.dp))
                            val perMonth = goalPerMonth(g.target, g.saved, g.due)
                            Text(
                                when {
                                    g.saved >= g.target -> "Goal reached"
                                    g.due <= 0 -> "No deadline"
                                    g.due < System.currentTimeMillis() -> "Past its date"
                                    else -> "${daysUntil(g.due)} days left" + if (perMonth > 0) " · about ${Money.fmt(perMonth)} a month" else ""
                                },
                                style = ArthaType.label, color = c.ink400, maxLines = 2
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ArthaButton("Add or take out", { adding = g }, Modifier.weight(1f), style = BtnStyle.Secondary, icon = Ic.PiggyBank)
                        ArthaButton("Edit", { editing = g }, style = BtnStyle.Text, icon = Ic.Pencil)
                    }
                }
            }
        }
    }
    editing?.let { GoalDialog(it) { editing = null } }
    adding?.let { g ->
        MoveMoneyDialog(g, onClose = { adding = null }, onReached = { reached = it })
    }
    reached?.let { GoalReached(it) { reached = null } }
}

@Composable
private fun GoalDialog(g: Goal, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val c = Artha.c
    var name by remember { mutableStateOf(g.name) }
    var target by remember { mutableStateOf(if (g.target > 0) Money.plain(g.target) else "") }
    var due by remember { mutableStateOf(g.due) }
    var confirmDelete by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose, containerColor = c.surfaceRaised, shape = RoundedCornerShape(Radius.xl),
        title = { Text(if (g.id == 0L) "New goal" else "Edit goal", style = ArthaType.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ArthaField(name, { name = it.take(40) }, "What are you saving for?")
                ArthaField(
                    target, { target = it.filter { ch -> ch.isDigit() || ch == '.' }.take(12) }, "Target amount",
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                )
                InfoRow("Reach it by", if (due > 0) Dates.day(due) else "No deadline", onClick = { pickDate(ctx, if (due > 0) due else System.currentTimeMillis() + 30 * 86_400_000L) { due = it } })
                if (due > 0) ArthaButton("Remove the deadline", { due = 0 }, style = BtnStyle.Text)
            }
        },
        confirmButton = {
            ArthaButton("Save", {
                val t = Money.parse(target)
                when {
                    name.isBlank() -> toast(ctx, "Give the goal a name")
                    t == null || t <= 0 -> toast(ctx, "Enter a target amount")
                    else -> { Store.db.saveGoal(Goal(g.id, name.trim(), t, g.saved, due)); Store.bump(); onClose() }
                }
            }, style = BtnStyle.Text)
        },
        dismissButton = {
            Row {
                if (g.id != 0L) ArthaButton("Delete", { confirmDelete = true }, style = BtnStyle.Destructive)
                ArthaButton("Cancel", onClose, style = BtnStyle.Text)
            }
        }
    )
    if (confirmDelete) {
        ConfirmDialog(
            "Delete this goal?", "The money you noted for it is only recorded here, so nothing else changes.", "Delete",
            onConfirm = { Store.db.deleteGoal(g.id); Store.bump(); confirmDelete = false; onClose() },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
private fun MoveMoneyDialog(g: Goal, onClose: () -> Unit, onReached: (String) -> Unit) {
    val ctx = LocalContext.current
    val c = Artha.c
    var amount by remember { mutableStateOf("") }
    var out by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose, containerColor = c.surfaceRaised, shape = RoundedCornerShape(Radius.xl),
        title = { Text(g.name, style = ArthaType.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Segmented(listOf("Add", "Take out"), if (out) 1 else 0, { out = it == 1 })
                ArthaField(
                    amount, { amount = it.filter { ch -> ch.isDigit() || ch == '.' }.take(12) }, "Amount",
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                )
                Text("This only keeps count of what you have put aside. It doesn't move money between accounts.", style = ArthaType.label, color = c.ink400)
            }
        },
        confirmButton = {
            ArthaButton("Done", {
                val a = Money.parse(amount)
                if (a == null || a <= 0) {
                    toast(ctx, "Enter an amount")
                } else {
                    Store.db.addToGoal(g.id, if (out) -a else a)
                    Store.bump()
                    if (!out && g.saved < g.target && g.saved + a >= g.target) onReached(g.name)
                    onClose()
                }
            }, style = BtnStyle.Text)
        },
        dismissButton = { ArthaButton("Cancel", onClose, style = BtnStyle.Text) }
    )
}

@Composable
private fun GoalReached(name: String, onClose: () -> Unit) {
    val c = Artha.c
    val reduce = LocalReduceMotion.current
    val burst = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduce) burst.animateTo(1f, tween(1400, easing = FastOutSlowInEasing)) }
    AlertDialog(
        onDismissRequest = onClose, containerColor = c.surfaceRaised, shape = RoundedCornerShape(Radius.xl),
        title = null,
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(160.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val a = if (burst.value <= 0f) 0f else 1f - burst.value
                        for (i in 0 until 18) {
                            val ang = Math.toRadians(i * 20.0)
                            val dist = 34.dp.toPx() + burst.value * 44.dp.toPx() * (0.7f + 0.3f * (i % 3))
                            drawCircle(
                                (if (i % 2 == 0) c.gold500 else c.income).copy(alpha = a), (3 + i % 3).dp.toPx(),
                                Offset(center.x + (cos(ang) * dist).toFloat(), center.y + (sin(ang) * dist).toFloat())
                            )
                        }
                    }
                    Icon(painterResource(Ic.Trophy), null, Modifier.size(56.dp).breathe(0.08f, 1200), tint = c.gold500)
                }
                Text("You did it!", style = ArthaType.title, color = c.ink900, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text("Your \"$name\" jar is full.", style = ArthaType.body, color = c.ink600, textAlign = TextAlign.Center)
            }
        },
        confirmButton = { ArthaButton("Lovely", onClose, style = BtnStyle.Text) }
    )
}

/** A jar that fills to [fraction], with a gently moving surface. */
@Composable
fun Jar(fraction: Float, modifier: Modifier = Modifier) {
    val c = Artha.c
    val reduce = LocalReduceMotion.current
    val level = remember { Animatable(if (reduce) fraction else 0f) }
    LaunchedEffect(fraction) {
        if (reduce) level.snapTo(fraction) else level.animateTo(fraction.coerceIn(0f, 1f), tween(1000, easing = FastOutSlowInEasing))
    }
    val clock = if (reduce) null else rememberInfiniteTransition(label = "wave")
    val phaseState = clock?.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "phase")
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val phase = phaseState?.value ?: 0f
        val jar = Path().apply { addRoundRect(RoundRect(w * 0.1f, h * 0.16f, w * 0.9f, h * 0.97f, CornerRadius(w * 0.2f))) }
        drawRoundRect(c.ink400.copy(alpha = 0.55f), Offset(w * 0.26f, h * 0.03f), Size(w * 0.48f, h * 0.13f), CornerRadius(w * 0.06f))
        clipPath(jar) {
            val top = h * 0.97f - h * 0.8f * level.value
            val wave = Path()
            wave.moveTo(0f, h)
            wave.lineTo(0f, top)
            var x = 0f
            while (x <= w) {
                wave.lineTo(x, top + sin(phase + x / w * 3f * PI.toFloat()) * h * 0.022f)
                x += w / 24f
            }
            wave.lineTo(w, h)
            wave.close()
            drawPath(wave, c.gold500.copy(alpha = 0.85f))
        }
        drawPath(jar, c.ink400.copy(alpha = 0.65f), style = Stroke(w * 0.05f))
    }
}

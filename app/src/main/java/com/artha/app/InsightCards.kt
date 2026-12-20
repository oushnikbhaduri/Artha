/*
 * Artha - InsightCards.kt
 *
 * The extra Analysis cards: headlines, forecast, savings rate, balance over time, category movers,
 * biggest expenses, daily heatmap, time of day, account split, recurring payments and daily rhythm.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ------------------------------------------------------------------ small charts

@Composable
fun ValueBars(values: List<Long>, labels: List<String>, modifier: Modifier = Modifier, height: Dp = 100.dp, valueLabels: List<String>? = null, subLabels: List<String>? = null) {
    val c = Artha.c
    val reduce = LocalReduceMotion.current
    val grow = remember(values) { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(values) { if (!reduce) grow.animateTo(1f, Motion.soft()) }
    val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val hi = c.gold500
    val lo = c.forest500.copy(alpha = if (c.dark) 0.9f else 0.75f)
    val track = c.line
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val n = values.size.coerceAtLeast(1)
            val slot = size.width / n
            val bw = slot * 0.5f
            val r = CornerRadius(8.dp.toPx())
            values.forEachIndexed { i, a ->
                val x = i * slot + (slot - bw) / 2
                drawRoundRect(track, Offset(x, 0f), Size(bw, size.height), r)
                val h = (size.height * a.coerceAtLeast(0) / max * grow.value).coerceAtLeast(if (a > 0) 5.dp.toPx() else 0f)
                drawRoundRect(if (a == max && a > 0) hi else lo, Offset(x, size.height - h), Size(bw, h), r)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            labels.forEach { Text(it, Modifier.weight(1f), style = ArthaType.label, color = c.ink400, textAlign = TextAlign.Center, maxLines = 1) }
        }
        subLabels?.let { sl ->
            Row(Modifier.fillMaxWidth().padding(top = 1.dp)) {
                sl.forEach { Text(it, Modifier.weight(1f), style = ArthaType.overline, color = c.ink400, textAlign = TextAlign.Center, maxLines = 2) }
            }
        }
        valueLabels?.let { vl ->
            Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                vl.forEach { Text(it, Modifier.weight(1f), style = ArthaType.overline, color = c.ink600, textAlign = TextAlign.Center, maxLines = 1) }
            }
        }
    }
}

@Composable
fun LineChart(values: List<Long>, labels: List<String>, color: Color, modifier: Modifier = Modifier) {
    val c = Artha.c
    val reduce = LocalReduceMotion.current
    val grow = remember(values) { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(values) { if (!reduce) grow.animateTo(1f, tween(Motion.L)) }
    val min = values.minOrNull() ?: 0L
    val max = values.maxOrNull() ?: 0L
    val range = (max - min).coerceAtLeast(1L).toFloat()
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val pad = 10.dp.toPx()
            val n = values.size
            if (n == 0) return@Canvas
            fun px(i: Int) = if (n == 1) size.width / 2 else pad + (size.width - 2 * pad) * i / (n - 1)
            fun py(v: Long) = pad + (size.height - 2 * pad) * (1f - (v - min) / range)
            drawLine(c.line, Offset(0f, size.height - 1f), Offset(size.width, size.height - 1f), 1.dp.toPx())
            val path = Path()
            values.forEachIndexed { i, v -> if (i == 0) path.moveTo(px(i), py(v)) else path.lineTo(px(i), py(v)) }
            drawPath(path, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round), alpha = grow.value)
            values.forEachIndexed { i, v -> drawCircle(color, 4.5.dp.toPx(), Offset(px(i), py(v)), alpha = grow.value) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            labels.forEach { Text(it, Modifier.weight(1f), style = ArthaType.label, color = c.ink400, textAlign = TextAlign.Center, maxLines = 1) }
        }
    }
}

// ------------------------------------------------------------------ cards

@Composable
fun HeadlinesCard(lines: List<String>, modifier: Modifier = Modifier) {
    if (lines.isEmpty()) return
    val c = Artha.c
    ArthaCard(modifier.fillMaxWidth(), padding = 20.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(Ic.Sparkles), null, Modifier.size(18.dp), tint = c.gold500)
            Spacer(Modifier.width(8.dp))
            SectionLabel("Worth knowing")
        }
        Spacer(Modifier.height(8.dp))
        lines.forEach {
            Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 8.dp).size(6.dp).clip(RoundedCornerShape(50)).background(c.gold500))
                Spacer(Modifier.width(10.dp))
                Text(it, style = ArthaType.body, color = c.ink900)
            }
        }
    }
}

@Composable
fun ForecastCard(spent: Long, projected: Long, before: Long, unit: String, endLabel: String, early: Boolean, budgetTotal: Long, modifier: Modifier = Modifier) {
    val c = Artha.c
    ArthaCard(modifier.fillMaxWidth(), padding = 20.dp) {
        SectionLabel("Where it is heading")
        Spacer(Modifier.height(8.dp))
        if (early) {
            Text("Check back in a day or two. A forecast needs a little spending to go on.", style = ArthaType.body, color = c.ink400)
            return@ArthaCard
        }
        Text("On this pace you will have spent", style = ArthaType.label, color = c.ink400)
        MoneyText(projected, ArthaType.amountL, c.ink900, countUp = true)
        Text("by $endLabel", style = ArthaType.label, color = c.ink400)
        Spacer(Modifier.height(12.dp))
        val diff = projected - before
        Text(
            when {
                before <= 0 -> "There is no last $unit to compare with."
                diff > 0 -> "${Money.fmt(diff)} more than last $unit (${Money.fmt(before)})."
                diff < 0 -> "${Money.fmt(-diff)} less than last $unit (${Money.fmt(before)})."
                else -> "The same as last $unit."
            },
            style = ArthaType.body, color = if (before > 0 && diff > 0) c.warn else c.ink600
        )
        if (budgetTotal > 0) {
            Spacer(Modifier.height(6.dp))
            Text(
                if (projected > budgetTotal) "That is ${Money.fmt(projected - budgetTotal)} over your budgets (${Money.fmt(budgetTotal)})."
                else "That fits inside your budgets (${Money.fmt(budgetTotal)}).",
                style = ArthaType.body, color = if (projected > budgetTotal) c.over else c.income
            )
        }
        Spacer(Modifier.height(10.dp))
        ProgressLine((spent.toFloat() / projected.coerceAtLeast(1L)).coerceIn(0f, 1f), fill = c.gold500, height = 8.dp)
        Text("${Money.fmt(spent)} spent so far", style = ArthaType.label, color = c.ink400, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun SavingsCard(labels: List<String>, kept: List<Int>, modifier: Modifier = Modifier) {
    val c = Artha.c
    ArthaCard(modifier.fillMaxWidth(), padding = 20.dp) {
        SectionLabel("Savings rate")
        Spacer(Modifier.height(4.dp))
        val now = kept.lastOrNull() ?: 0
        Text(
            if (now >= 0) "$now% of income kept" else "Spent more than came in",
            style = ArthaType.title, color = if (now >= 0) c.income else c.over
        )
        Spacer(Modifier.height(14.dp))
        ValueBars(kept.map { it.coerceAtLeast(0).toLong() }, labels, valueLabels = kept.map { "$it%" })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BalanceCard(labels: List<String>, values: List<Long>, accounts: List<Account>, selected: Long, onSelect: (Long) -> Unit, modifier: Modifier = Modifier) {
    val c = Artha.c
    ArthaCard(modifier.fillMaxWidth(), padding = 20.dp) {
        SectionLabel("Balance over time")
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ArthaChip("All", selected == 0L, { onSelect(0L) })
            accounts.forEach { a -> ArthaChip(a.name, selected == a.id, { onSelect(a.id) }) }
        }
        Spacer(Modifier.height(12.dp))
        MoneyText(values.lastOrNull() ?: 0L, ArthaType.amountL, c.ink900, countUp = true)
        val change = (values.lastOrNull() ?: 0L) - (values.firstOrNull() ?: 0L)
        Text(
            (if (change >= 0) "Up " else "Down ") + Money.fmt(kotlin.math.abs(change)) + " over this stretch",
            style = ArthaType.label, color = if (change >= 0) c.income else c.over
        )
        Spacer(Modifier.height(12.dp))
        LineChart(values, labels, c.forest500)
    }
}

@Composable
fun MoversCard(movers: List<Insights.Mover>, names: Map<Long, String>, unit: String, modifier: Modifier = Modifier) {
    val c = Artha.c
    ArthaCard(modifier.fillMaxWidth(), padding = 20.dp) {
        SectionLabel("Categories against last $unit")
        Spacer(Modifier.height(6.dp))
        movers.forEach { m ->
            val up = m.delta > 0
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(names[m.catId] ?: "Other", style = ArthaType.bodyStrong, color = c.ink900, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${Money.fmt(m.now)} now, ${Money.fmt(m.before)} before", style = ArthaType.label, color = c.ink400)
                }
                Text(
                    (if (up) "▲ " else "▼ ") + (m.percent?.let { "${kotlin.math.abs(it)}%" } ?: "new"),
                    style = ArthaType.bodyStrong, color = if (up) c.spend else c.income
                )
            }
        }
    }
}

@Composable
fun CategoryTrendCard(
    cats: List<Pair<Long, String>>, selected: Long, onSelect: (Long) -> Unit, labels: List<String>, values: List<Long>, modifier: Modifier = Modifier
) {
    val c = Artha.c
    ArthaCard(modifier.fillMaxWidth(), padding = 20.dp) {
        SectionLabel("One category over time")
        Spacer(Modifier.height(10.dp))
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(cats.size) { i -> ArthaChip(cats[i].second, cats[i].first == selected, { onSelect(cats[i].first) }) }
        }
        Spacer(Modifier.height(14.dp))
        ValueBars(values, labels, valueLabels = values.map { shortRupees(it) })
        Text("Spending in this category, last 6", style = ArthaType.label, color = c.ink400, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
fun BiggestCard(recs: List<Rec>, names: Map<Long, String>, modifier: Modifier = Modifier) {
    val c = Artha.c
    ArthaCard(modifier.fillMaxWidth(), padding = 20.dp) {
        SectionLabel("Biggest expenses")
        Spacer(Modifier.height(6.dp))
        recs.forEach { r ->
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        r.note.ifBlank { names[r.categoryId] ?: "Expense" }, style = ArthaType.bodyStrong, color = c.ink900,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(Dates.dayShort(r.time) + (names[r.categoryId]?.let { " · $it" } ?: ""), style = ArthaType.label, color = c.ink400)
                }
                MoneyText(r.amount, ArthaType.amountS, c.ink900, symbol = false)
            }
        }
    }
}

@Composable
fun HeatmapCard(daily: LongArray, startDow: Int, today: Int, modifier: Modifier = Modifier) {
    val c = Artha.c
    ArthaCard(modifier.fillMaxWidth(), padding = 20.dp) {
        SectionLabel("Day by day")
        Spacer(Modifier.height(10.dp))
        val max = (daily.maxOrNull() ?: 0L).coerceAtLeast(1L)
        Row(Modifier.fillMaxWidth()) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach { Text(it, Modifier.weight(1f), style = ArthaType.label, color = c.ink400, textAlign = TextAlign.Center) }
        }
        val cells = startDow + daily.size
        val rows = (cells + 6) / 7
        (0 until rows).forEach { r ->
            Row(Modifier.fillMaxWidth()) {
                (0 until 7).forEach { k ->
                    val day = r * 7 + k - startDow
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp), contentAlignment = Alignment.Center) {
                        if (day in daily.indices) {
                            val a = daily[day]
                            val shade = if (a <= 0) c.sage50 else c.spend.copy(alpha = 0.18f + 0.62f * (a.toFloat() / max))
                            Box(
                                Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(8.dp)).background(shade)
                                    .border(if (day == today) 1.5.dp else 0.dp, if (day == today) c.forest700 else Color.Transparent, RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) { Text("${day + 1}", style = ArthaType.overline, color = if (a > 0 && a.toFloat() / max > 0.55f) Color.White else c.ink600) }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Darker means more spent that day.", style = ArthaType.label, color = c.ink400)
    }
}

@Composable
fun TimeOfDayCard(values: LongArray, modifier: Modifier = Modifier) {
    val c = Artha.c
    ArthaCard(modifier.fillMaxWidth(), padding = 20.dp) {
        SectionLabel("When in the day")
        Spacer(Modifier.height(14.dp))
        ValueBars(
            values.toList(), listOf("Morning", "Afternoon", "Evening", "Night"),
            subLabels = listOf("5 am to 12 pm", "12 pm to 5 pm", "5 pm to 9 pm", "9 pm to 5 am")
        )
    }
}

@Composable
fun AccountSplitCard(rows: List<Triple<String, Long, Long>>, modifier: Modifier = Modifier) {
    val c = Artha.c
    ArthaCard(modifier.fillMaxWidth(), padding = 20.dp) {
        SectionLabel("By account")
        val top = rows.maxOfOrNull { maxOf(it.second, it.third) }?.coerceAtLeast(1L) ?: 1L
        rows.forEach { (name, inc, out) ->
            Spacer(Modifier.height(14.dp))
            Text(name, style = ArthaType.bodyStrong, color = c.ink900)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("In", Modifier.width(32.dp), style = ArthaType.label, color = c.ink400)
                ProgressLine(inc.toFloat() / top, Modifier.weight(1f), fill = c.income, height = 8.dp)
                Spacer(Modifier.width(10.dp))
                MoneyText(inc, ArthaType.label, c.ink600)
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Out", Modifier.width(32.dp), style = ArthaType.label, color = c.ink400)
                ProgressLine(out.toFloat() / top, Modifier.weight(1f), fill = c.spend, height = 8.dp)
                Spacer(Modifier.width(10.dp))
                MoneyText(out, ArthaType.label, c.ink600)
            }
        }
    }
}

@Composable
fun RecurringCard(list: List<Insights.Recurring>, modifier: Modifier = Modifier) {
    val c = Artha.c
    ArthaCard(modifier.fillMaxWidth(), padding = 20.dp) {
        SectionLabel("Repeats every month")
        Spacer(Modifier.height(6.dp))
        list.take(6).forEach { r ->
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(r.label.ifBlank { "Payment" }, style = ArthaType.bodyStrong, color = c.ink900, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "Next around " + SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(r.next)) + " · seen ${r.count} times",
                        style = ArthaType.label, color = c.ink400
                    )
                }
                MoneyText(r.average, ArthaType.amountS, c.ink900, symbol = false)
            }
        }
        Spacer(Modifier.height(6.dp))
        Divider()
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("About each month", style = ArthaType.label, color = c.ink400, modifier = Modifier.weight(1f))
            MoneyText(list.sumOf { it.average }, ArthaType.bodyStrong, c.ink900)
        }
    }
}

@Composable
fun RhythmCard(average: Long, noSpendDays: Int, days: Int, unit: String, modifier: Modifier = Modifier) {
    val c = Artha.c
    ArthaCard(modifier.fillMaxWidth(), padding = 20.dp) {
        SectionLabel("Daily rhythm")
        Spacer(Modifier.height(10.dp))
        Row {
            Column(Modifier.weight(1f)) {
                Text("Average a day", style = ArthaType.label, color = c.ink400)
                MoneyText(average, ArthaType.amountM, c.ink900, countUp = true)
            }
            Column(Modifier.weight(1f)) {
                Text("Days without spending", style = ArthaType.label, color = c.ink400)
                Text("$noSpendDays of $days", style = ArthaType.amountM, color = c.ink900)
            }
        }
    }
}

/** 1250000 paise -> "₹12k", 45000 -> "₹450". */
private fun shortRupees(paise: Long): String {
    val r = paise / 100
    return if (r >= 1000) "₹${r / 1000}k" else "₹$r"
}

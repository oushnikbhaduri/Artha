/*
 * Artha - AnalysisScreen.kt
 *
 * Analysis tab: charts and statistics (category breakdown, income vs spending, spending pace, weekday pattern, income sources, top payees, budgets).
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Calendar
import java.util.Locale

private fun bounds(mode: Int, off: Int): Pair<Long, Long> = when (mode) {
    0 -> Dates.weekStart(off) to Dates.weekStart(off + 1)
    1 -> Dates.monthStart(off) to Dates.monthStart(off + 1)
    else -> Dates.yearStart(off) to Dates.yearStart(off + 1)
}

private fun label(mode: Int, off: Int): String {
    val (a, b) = bounds(mode, off)
    return when (mode) {
        0 -> "${SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(a))} – ${SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(b - 1))}"
        1 -> Dates.monthLabel(off)
        else -> SimpleDateFormat("yyyy", Locale.ENGLISH).format(Date(a))
    }
}

private fun shortLabel(mode: Int, off: Int): String {
    val (a, _) = bounds(mode, off)
    return when (mode) {
        0 -> SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(a))
        1 -> SimpleDateFormat("MMM", Locale.ENGLISH).format(Date(a))
        else -> SimpleDateFormat("yy", Locale.ENGLISH).format(Date(a))
    }
}

private const val DAY = 86_400_000L

private fun bucketCount(mode: Int, from: Long, to: Long): Int =
    if (mode == 0) 7 else if (mode == 1) Math.round((to - from) / DAY.toDouble()).toInt() else 12

private fun bucketOf(mode: Int, from: Long, t: Long, n: Int): Int {
    val i = if (mode == 2) Calendar.getInstance().apply { timeInMillis = t }.get(Calendar.MONTH) else ((t - from) / DAY).toInt()
    return i.coerceIn(0, n - 1)
}

/** Running total of spending per day (or per month for a year). */
private fun cumulative(mode: Int, from: Long, to: Long): List<Long> {
    val n = bucketCount(mode, from, to)
    val per = LongArray(n)
    Store.db.records(from, to).filter { it.type == EXPENSE }.forEach { per[bucketOf(mode, from, it.time, n)] += it.amount }
    var run = 0L
    return per.map { run += it; run }
}

@Composable
fun AnalysisScreen() {
    val c = Artha.c
    val v = Store.version
    var mode by remember { mutableIntStateOf(1) }
    var off by remember { mutableIntStateOf(0) }
    var budgetDialog by remember { mutableStateOf(false) }
    val cats = remember(v) { Store.db.categories().associateBy { it.id } }
    val (from, to) = bounds(mode, off)
    val totals = remember(v, mode, off) { Store.db.monthTotals(from, to) }
    val byCat = remember(v, mode, off) { Store.db.categoryTotals(from, to, EXPENSE) }
    val bySource = remember(v, mode, off) { Store.db.categoryTotals(from, to, INCOME) }
    val spent = totals.second
    val net = totals.first - totals.second
    val series = remember(v, mode, off) {
        (-5..0).map { k ->
            val (a, b) = bounds(mode, off + k)
            val t = Store.db.monthTotals(a, b)
            Triple(shortLabel(mode, off + k), t.first, t.second)
        }
    }
    val pace = remember(v, mode, off) {
        val (pf, pt) = bounds(mode, off - 1)
        cumulative(mode, from, to) to cumulative(mode, pf, pt)
    }
    val liveUntil = remember(v, mode, off) {
        val n = pace.first.size
        if (off == 0) bucketOf(mode, from, System.currentTimeMillis(), n) else n - 1
    }
    val weekdays = remember(v, mode, off) {
        val arr = LongArray(7)
        Store.db.records(from, to).filter { it.type == EXPENSE }.forEach {
            val dow = Calendar.getInstance().apply { timeInMillis = it.time }.get(Calendar.DAY_OF_WEEK)
            arr[(dow + 5) % 7] += it.amount
        }
        arr.toList()
    }
    val payees = remember(v, mode, off) {
        Store.db.records(from, to).filter { it.type == EXPENSE && it.note.isNotBlank() }
            .groupBy { Suggest.keyFromNote(it.note).ifEmpty { it.note } }
            .map { (_, l) -> l.first().note.substringBefore(" - ") to l.sumOf { it.amount } }
            .sortedByDescending { it.second }.take(5)
    }
    val budgets = remember(v) { Store.db.budgets() }
    val monthSpend = remember(v) { Store.db.categoryTotals(Dates.monthStart(0), Dates.monthStart(1), EXPENSE).toMap() }

    // Extra insights, all worked out on the phone from the same records.
    val unit = listOf("week", "month", "year")[mode]
    val cur = remember(v, mode, off) { Store.db.records(from, to) }
    val prevRecs = remember(v, mode, off) { val (a, b) = bounds(mode, off - 1); Store.db.records(a, b) }
    val allRecs = remember(v) { Store.db.allRecords() }
    val accts = remember(v) { Store.db.accounts() }
    val names = remember(v) { cats.mapValues { it.value.name } }
    val recurring = remember(v) { Insights.recurring(allRecs, System.currentTimeMillis()) }
    val hourOf: (Long) -> Int = { t -> Calendar.getInstance().apply { timeInMillis = t }.get(Calendar.HOUR_OF_DAY) }
    val weekdayOf: (Long) -> Int = { t -> (Calendar.getInstance().apply { timeInMillis = t }.get(Calendar.DAY_OF_WEEK) + 5) % 7 }
    val headlines = remember(v, mode, off) {
        Insights.headlines(cur, prevRecs, names, unit, recurring.size, totals.first, totals.second, weekdayOf)
    }
    val movers = remember(v, mode, off) { Insights.movers(cur, prevRecs).filter { it.now > 0 }.take(5) }
    val timeOfDay = remember(v, mode, off) { Insights.timeOfDay(cur, hourOf) }
    val biggest = remember(v, mode, off) { Insights.biggest(cur, 5) }
    val nowMs = remember(v, mode, off) { System.currentTimeMillis() }
    val dayCount = Math.round((to - from) / Insights.DAY.toDouble()).toInt().coerceAtLeast(1)
    val daily = remember(v, mode, off) { Insights.dailySpend(cur, from, dayCount) }
    val elapsedDays = if (off == 0) (((nowMs - from) / Insights.DAY) + 1).toInt().coerceIn(1, dayCount) else dayCount
    val noSpendDays = (0 until elapsedDays).count { daily[it] == 0L }
    val kept = remember(v, mode, off) { series.map { (_, inc, out) -> if (inc > 0) ((inc - out) * 100 / inc).toInt() else 0 } }
    var balAcc by remember { mutableLongStateOf(0L) }
    val balValues = remember(v, mode, off, balAcc) {
        (-5..0).map { k -> Insights.balanceAt(accts, allRecs, balAcc, bounds(mode, off + k).second) }
    }
    var trendCat by remember { mutableLongStateOf(0L) }
    val trendCats = remember(v, mode, off) { byCat.take(8).map { (id, _) -> id to (cats[id]?.name ?: "Other") } }
    val trendSel = if (trendCats.any { it.first == trendCat }) trendCat else trendCats.firstOrNull()?.first ?: 0L
    val trendValues = remember(v, mode, off, trendSel) {
        (-5..0).map { k ->
            val (a, b) = bounds(mode, off + k)
            Store.db.categoryTotals(a, b, EXPENSE).firstOrNull { it.first == trendSel }?.second ?: 0L
        }
    }
    val splitRows = remember(v, mode, off) {
        accts.map { a ->
            Triple(
                a.name,
                cur.filter { it.type == INCOME && it.accountId == a.id }.sumOf { it.amount },
                cur.filter { it.type == EXPENSE && it.accountId == a.id }.sumOf { it.amount }
            )
        }.filter { it.second > 0 || it.third > 0 }
    }

    ScreenFrame(
        headerMax = 124.dp,
        header = {
            Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircleIconButton(Ic.Menu, "Menu", LocalOpenDrawer.current)
                    Spacer(Modifier.width(12.dp))
                    Text("Analysis", style = ArthaType.title, color = Color.White)
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircleIconButton(Ic.ChevronLeft, "Previous", { off-- })
                    Text(label(mode, off), style = ArthaType.bodyStrong, color = Color.White, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                    CircleIconButton(Ic.ChevronRight, "Next", { if (off < 0) off++ })
                }
            }
        }
    ) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = LocalBottomPad.current),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            item { Segmented(listOf("Week", "Month", "Year"), mode, { mode = it; off = 0 }) }
            if (headlines.isNotEmpty()) item(key = "headlines") { HeadlinesCard(headlines, Modifier.entrance("an-head-$mode", 0)) }
            item {
                ArthaCard(Modifier.fillMaxWidth().entrance("an-sum-$mode", 0), padding = 20.dp) {
                    SectionLabel("At a glance")
                    Spacer(Modifier.height(14.dp))
                    Row {
                        Column(Modifier.weight(1f)) {
                            Text("Income", style = ArthaType.label, color = c.ink400)
                            MoneyText(totals.first, ArthaType.amountM, c.income, countUp = true)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Spent", style = ArthaType.label, color = c.ink400)
                            MoneyText(totals.second, ArthaType.amountM, c.spend, countUp = true)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Divider()
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (net >= 0) "Kept" else "Overspent", style = ArthaType.label, color = c.ink400)
                            MoneyText(kotlin.math.abs(net), ArthaType.amountM, if (net >= 0) c.income else c.over, countUp = true)
                        }
                        if (totals.first > 0) {
                            Text(
                                if (net >= 0) "${net * 100 / totals.first}% of income kept" else "More went out than came in",
                                style = ArthaType.label, color = c.ink600
                            )
                        }
                    }
                }
            }
            if (off == 0 && spent > 0) item(key = "forecast") {
                val earlyCut = if (mode == 0) Insights.DAY else 2 * Insights.DAY
                ForecastCard(
                    spent, Insights.projected(spent, from, to, nowMs),
                    prevRecs.filter { it.type == EXPENSE }.sumOf { it.amount }, unit,
                    SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(to - 1)), nowMs - from < earlyCut,
                    if (mode == 1) budgets.values.sum() else 0L, Modifier.entrance("an-fc-$mode", 1)
                )
            }
            item {
                ArthaCard(Modifier.fillMaxWidth().entrance("an-donut-$mode", 1), padding = 20.dp) {
                    SectionLabel("Where it went")
                    Spacer(Modifier.height(16.dp))
                    if (byCat.isEmpty()) {
                        EmptyState("No spending here", "Nothing was spent in this period.", Ic.ChartPie)
                    } else {
                        Donut(byCat.map { (id, amt) -> (cats[id]?.name ?: "Other") to amt }, spent)
                        Spacer(Modifier.height(16.dp))
                        byCat.take(8).forEach { (id, amt) ->
                            val name = cats[id]?.name ?: "Other"
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(CategoryStyle.chartColor(name)))
                                Spacer(Modifier.width(10.dp))
                                Text(name, style = ArthaType.body, color = c.ink900, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${if (spent > 0) (amt * 100 / spent) else 0}%", style = ArthaType.label, color = c.ink400)
                                Spacer(Modifier.width(12.dp))
                                MoneyText(amt, ArthaType.amountS, c.ink900)
                            }
                        }
                    }
                }
            }
            item {
                ArthaCard(Modifier.fillMaxWidth().entrance("an-bars-$mode", 2), padding = 20.dp) {
                    SectionLabel("Income and spending, last 6")
                    Spacer(Modifier.height(16.dp))
                    GroupedBars(series)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        LegendDot(c.income, "Income")
                        LegendDot(c.spend, "Spent")
                    }
                }
            }
            item {
                ArthaCard(Modifier.fillMaxWidth().entrance("an-pace-$mode", 3), padding = 20.dp) {
                    SectionLabel("Spending pace")
                    Spacer(Modifier.height(6.dp))
                    val cur = pace.first
                    val prev = pace.second
                    val unit = listOf("week", "month", "year")[mode]
                    val delta = cur[liveUntil] - prev[liveUntil.coerceAtMost(prev.size - 1)]
                    Text(
                        when {
                            cur.last() == 0L && prev.last() == 0L -> "Nothing to compare yet."
                            delta > 0 -> "${Money.fmt(delta)} more than last $unit at this point."
                            delta < 0 -> "${Money.fmt(-delta)} less than last $unit at this point. Nicely done."
                            else -> "Right in step with last $unit."
                        },
                        style = ArthaType.body, color = c.ink600
                    )
                    Spacer(Modifier.height(14.dp))
                    PaceChart(cur, prev, liveUntil)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        LegendDot(c.gold500, "This $unit")
                        LegendDot(c.ink400.copy(alpha = 0.6f), "Last $unit")
                    }
                }
            }
            item {
                ArthaCard(Modifier.fillMaxWidth().entrance("an-week-$mode", 4), padding = 20.dp) {
                    SectionLabel("Spending by weekday")
                    Spacer(Modifier.height(16.dp))
                    WeekdayBars(weekdays)
                }
            }
            item(key = "savings") { SavingsCard(series.map { it.first }, kept, Modifier.entrance("an-sav-$mode", 5)) }
            item(key = "balance") {
                BalanceCard(series.map { it.first }, balValues, accts, balAcc, { balAcc = it }, Modifier.entrance("an-bal-$mode", 5))
            }
            if (movers.isNotEmpty()) item(key = "movers") { MoversCard(movers, names, unit, Modifier.entrance("an-mov-$mode", 5)) }
            if (trendCats.isNotEmpty()) item(key = "trend") {
                CategoryTrendCard(trendCats, trendSel, { trendCat = it }, series.map { it.first }, trendValues, Modifier.entrance("an-trend-$mode", 5))
            }
            if (spent > 0) item(key = "tod") { TimeOfDayCard(timeOfDay, Modifier.entrance("an-tod-$mode", 5)) }
            if (mode != 2 && spent > 0) item(key = "heat") {
                val startDow = if (mode == 0) 0 else (Calendar.getInstance().apply { timeInMillis = from }.get(Calendar.DAY_OF_WEEK) + 5) % 7
                HeatmapCard(daily, startDow, if (off == 0) ((nowMs - from) / Insights.DAY).toInt() else -1, Modifier.entrance("an-heat-$mode", 5))
            }
            if (biggest.isNotEmpty()) item(key = "biggest") { BiggestCard(biggest, names, Modifier.entrance("an-big-$mode", 5)) }
            if (splitRows.size >= 2) item(key = "split") { AccountSplitCard(splitRows, Modifier.entrance("an-split-$mode", 5)) }
            if (recurring.isNotEmpty()) item(key = "recurring") { RecurringCard(recurring, Modifier.entrance("an-rec-$mode", 5)) }
            if (spent > 0) item(key = "rhythm") {
                RhythmCard(spent / elapsedDays, noSpendDays, elapsedDays, unit, Modifier.entrance("an-rhythm-$mode", 5))
            }
            if (bySource.isNotEmpty()) {
                item {
                    ArthaCard(Modifier.fillMaxWidth().entrance("an-src-$mode", 5), padding = 20.dp) {
                        SectionLabel("Where money came from")
                        val top = (bySource.firstOrNull()?.second ?: 1L).coerceAtLeast(1L)
                        bySource.take(6).forEach { (id, amt) ->
                            val name = cats[id]?.name ?: "Other"
                            Spacer(Modifier.height(14.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(name, style = ArthaType.bodyStrong, color = c.ink900, modifier = Modifier.weight(1f))
                                MoneyText(amt, ArthaType.amountS, c.ink900)
                            }
                            Spacer(Modifier.height(6.dp))
                            ProgressLine(amt.toFloat() / top, fill = c.income, height = 8.dp)
                        }
                    }
                }
            }
            if (payees.isNotEmpty()) {
                item {
                    ArthaCard(Modifier.fillMaxWidth().entrance("an-payees-$mode", 6), padding = 20.dp) {
                        SectionLabel("Top payees")
                        Spacer(Modifier.height(8.dp))
                        payees.forEach { (name, amt) ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(name, style = ArthaType.body, color = c.ink900, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                MoneyText(amt, ArthaType.amountS, c.ink900)
                            }
                        }
                    }
                }
            }
            if (mode == 1 && off == 0) {
                item {
                    ArthaCard(Modifier.fillMaxWidth().entrance("an-budgets", 7), padding = 20.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SectionLabel("Budgets", Modifier.weight(1f))
                            ArthaButton("Set", { budgetDialog = true }, style = BtnStyle.Text, icon = Ic.Plus)
                        }
                        if (budgets.isEmpty()) {
                            Text("Set a monthly limit for a category and Artha will keep a gentle eye on it.", style = ArthaType.body, color = c.ink400)
                        }
                        budgets.entries.sortedByDescending { monthSpend[it.key] ?: 0L }.forEach { (id, lim) ->
                            val s = monthSpend[id] ?: 0L
                            val f = s.toFloat() / lim
                            Spacer(Modifier.height(14.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(cats[id]?.name ?: "Category", style = ArthaType.bodyStrong, color = c.ink900, modifier = Modifier.weight(1f))
                                MoneyText(s, ArthaType.label, c.ink600)
                                Text(" of ", style = ArthaType.label, color = c.ink400)
                                MoneyText(lim, ArthaType.label, c.ink600)
                            }
                            Spacer(Modifier.height(6.dp))
                            ProgressLine(
                                f, Modifier.then(if (f >= 0.8f) Modifier.breathe(0.015f, 1300) else Modifier),
                                fill = if (f < 0.8f) c.forest500 else if (f < 1f) c.warn else c.spend, height = 8.dp
                            )
                        }
                    }
                }
            }
        }
    }
    if (budgetDialog) BudgetDialog(cats.values.filter { it.type == EXPENSE }, budgets) { budgetDialog = false }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(text, style = ArthaType.label, color = Artha.c.ink600)
    }
}

@Composable
private fun Donut(parts: List<Pair<String, Long>>, total: Long) {
    val c = Artha.c
    val reduce = LocalReduceMotion.current
    val sweep = remember(parts) { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(parts) { if (!reduce) sweep.animateTo(1f, tween(Motion.XL, easing = FastOutSlowInEasing)) }
    Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(200.dp)) {
            val stroke = 26.dp.toPx()
            val inset = stroke / 2
            val gap = if (parts.size > 1) 2.5f else 0f
            var start = -90f
            parts.forEach { (name, amt) ->
                val a = if (total > 0) 360f * amt / total else 0f
                val drawn = (a * sweep.value - gap).coerceAtLeast(0f)
                drawArc(
                    CategoryStyle.chartColor(name), start, drawn, false, Offset(inset, inset),
                    Size(size.width - stroke, size.height - stroke), style = Stroke(stroke, cap = StrokeCap.Butt)
                )
                start += a * sweep.value
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Spent", style = ArthaType.label, color = c.ink400)
            MoneyText(total, ArthaType.amountM, c.ink900, countUp = true)
        }
    }
}

@Composable
private fun GroupedBars(series: List<Triple<String, Long, Long>>) {
    val c = Artha.c
    val reduce = LocalReduceMotion.current
    val grow = remember(series) { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(series) { if (!reduce) grow.animateTo(1f, Motion.soft()) }
    val max = (series.maxOfOrNull { maxOf(it.second, it.third) } ?: 0L).coerceAtLeast(1L)
    val track = c.line
    val inc = c.income
    val exp = c.spend
    Column {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val slot = size.width / series.size
            val bw = slot * 0.26f
            val gap = slot * 0.04f
            val r = CornerRadius(6.dp.toPx())
            series.forEachIndexed { i, (_, a, b) ->
                val x0 = i * slot + (slot - 2 * bw - gap) / 2
                drawRoundRect(track, Offset(x0, 0f), Size(bw, size.height), r)
                drawRoundRect(track, Offset(x0 + bw + gap, 0f), Size(bw, size.height), r)
                val ha = (size.height * a / max * grow.value).coerceAtLeast(if (a > 0) 5.dp.toPx() else 0f)
                val hb = (size.height * b / max * grow.value).coerceAtLeast(if (b > 0) 5.dp.toPx() else 0f)
                drawRoundRect(inc, Offset(x0, size.height - ha), Size(bw, ha), r)
                drawRoundRect(exp, Offset(x0 + bw + gap, size.height - hb), Size(bw, hb), r)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            series.forEach { (l, _, _) ->
                Text(l, Modifier.weight(1f), style = ArthaType.label, color = c.ink400, textAlign = TextAlign.Center, maxLines = 1)
            }
        }
    }
}

@Composable
private fun PaceChart(cur: List<Long>, prev: List<Long>, liveUntil: Int) {
    val c = Artha.c
    val reduce = LocalReduceMotion.current
    val reveal = remember(cur) { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(cur) { if (!reduce) reveal.animateTo(1f, tween(Motion.XL, easing = FastOutSlowInEasing)) }
    val top = maxOf(cur.maxOrNull() ?: 0L, prev.maxOrNull() ?: 0L, 1L)
    val cNow = c.gold500
    val cPrev = c.ink400.copy(alpha = 0.6f)
    val grid = c.line
    Canvas(Modifier.fillMaxWidth().height(140.dp)) {
        val n = cur.size
        val stepX = if (n > 1) size.width / (n - 1) else size.width
        fun y(v: Long) = size.height - (size.height * 0.92f) * v / top - size.height * 0.04f
        for (k in 0..3) drawLine(grid, Offset(0f, size.height * k / 3f), Offset(size.width, size.height * k / 3f), 1.dp.toPx())
        val pPrev = Path()
        val stepP = if (prev.size > 1) size.width / (prev.size - 1) else size.width
        prev.forEachIndexed { i, v -> if (i == 0) pPrev.moveTo(0f, y(v)) else pPrev.lineTo(i * stepP, y(v)) }
        drawPath(pPrev, cPrev, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        val upto = (liveUntil * reveal.value).toInt().coerceIn(0, n - 1)
        val pCur = Path()
        for (i in 0..upto) { if (i == 0) pCur.moveTo(0f, y(cur[0])) else pCur.lineTo(i * stepX, y(cur[i])) }
        drawPath(pCur, cNow, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(cNow, 5.dp.toPx(), Offset(upto * stepX, y(cur[upto])))
    }
}

@Composable
private fun WeekdayBars(values: List<Long>) {
    val c = Artha.c
    val reduce = LocalReduceMotion.current
    val grow = remember(values) { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(values) { if (!reduce) grow.animateTo(1f, Motion.soft()) }
    val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val hi = c.gold500
    val lo = c.forest500.copy(alpha = if (c.dark) 0.9f else 0.75f)
    val track = c.line
    val days = listOf("M", "T", "W", "T", "F", "S", "S")
    Column {
        Canvas(Modifier.fillMaxWidth().height(110.dp)) {
            val slot = size.width / 7
            val bw = slot * 0.5f
            val r = CornerRadius(8.dp.toPx())
            values.forEachIndexed { i, a ->
                val x = i * slot + (slot - bw) / 2
                drawRoundRect(track, Offset(x, 0f), Size(bw, size.height), r)
                val h = (size.height * a / max * grow.value).coerceAtLeast(if (a > 0) 5.dp.toPx() else 0f)
                drawRoundRect(if (a == max && a > 0) hi else lo, Offset(x, size.height - h), Size(bw, h), r)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            days.forEach { Text(it, Modifier.weight(1f), style = ArthaType.label, color = c.ink400, textAlign = TextAlign.Center) }
        }
    }
}

@Composable
private fun BudgetDialog(cats: List<Category>, budgets: Map<Long, Long>, onClose: () -> Unit) {
    var sel by remember { mutableLongStateOf(cats.firstOrNull()?.id ?: 0L) }
    var amt by remember { mutableStateOf(budgets[sel]?.let { Money.plain(it) } ?: "") }
    AlertDialog(
        onDismissRequest = onClose, containerColor = Artha.c.surfaceRaised, shape = RoundedCornerShape(Radius.xl),
        title = { Text("Monthly budget", style = ArthaType.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PickerRow("Category", cats.firstOrNull { it.id == sel }?.name ?: "-", cats.map { it.id to it.name }, {
                    sel = it; amt = budgets[it]?.let { b -> Money.plain(b) } ?: ""
                })
                ArthaField(amt, { amt = it.filter { ch -> ch.isDigit() || ch == '.' } }, "Limit (₹)", keyboardType = KeyboardType.Decimal,
                    supporting = "Leave empty or 0 to remove")
            }
        },
        confirmButton = {
            ArthaButton("Save", {
                Store.db.setBudget(sel, Money.parse(amt) ?: 0L); Store.bump(); onClose()
            }, style = BtnStyle.Text)
        },
        dismissButton = { ArthaButton("Cancel", onClose, style = BtnStyle.Text) }
    )
}

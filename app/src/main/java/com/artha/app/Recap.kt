/*
 * Artha - Recap.kt
 *
 * Weekly, monthly and yearly recaps, the review streak and the quiet-day note.
 * All of it is worked out from what is already on the phone.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import android.content.Context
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.util.Calendar
import kotlin.math.abs

/** [kind]: 0 week, 1 month, 2 year. */
data class Recap(
    val kind: Int, val title: String, val range: String, val spent: Long, val earned: Long, val prevSpent: Long,
    val topCategory: String?, val topAmount: Long, val biggestNote: String, val biggestAmount: Long,
    val quietDays: Int, val days: Int, val count: Int
)

data class RecapWindow(val kind: Int, val from: Long, val to: Long)

object Recaps {
    private fun day0(ms: Long): Calendar = Calendar.getInstance().apply {
        timeInMillis = ms; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }

    /** The week, month or year that contains [ms], as (start, start of the next one). */
    fun periodOf(kind: Int, ms: Long): Pair<Long, Long> {
        val c = day0(ms)
        when (kind) {
            0 -> c.add(Calendar.DAY_OF_YEAR, -((c.get(Calendar.DAY_OF_WEEK) + 5) % 7))
            1 -> c.set(Calendar.DAY_OF_MONTH, 1)
            else -> c.set(Calendar.DAY_OF_YEAR, 1)
        }
        val from = c.timeInMillis
        c.add(when (kind) { 0 -> Calendar.DAY_OF_YEAR; 1 -> Calendar.MONTH; else -> Calendar.YEAR }, if (kind == 0) 7 else 1)
        return from to c.timeInMillis
    }

    /**
     * The period whose recap should be offered at [now], or null. A week's recap appears from Sunday evening until Monday ends,
     * a month's on its last evening and its first two days, a year's from 26 December to 5 January.
     */
    fun window(kind: Int, now: Long): Pair<Long, Long>? {
        val c = Calendar.getInstance().apply { timeInMillis = now }
        val hour = c.get(Calendar.HOUR_OF_DAY)
        val dom = c.get(Calendar.DAY_OF_MONTH)
        val here = periodOf(kind, now)
        val before = periodOf(kind, here.first - 1)
        return when (kind) {
            0 -> when {
                c.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY && hour >= 17 -> here
                c.get(Calendar.DAY_OF_WEEK) == Calendar.MONDAY -> before
                else -> null
            }
            1 -> when {
                dom == c.getActualMaximum(Calendar.DAY_OF_MONTH) && hour >= 17 -> here
                dom <= 2 -> before
                else -> null
            }
            else -> when {
                c.get(Calendar.MONTH) == Calendar.DECEMBER && dom >= 26 -> here
                c.get(Calendar.MONTH) == Calendar.JANUARY && dom <= 5 -> before
                else -> null
            }
        }
    }

    private fun seenPrefs(ctx: Context) = ctx.getSharedPreferences("artha_alerts", Context.MODE_PRIVATE)
    fun markSeen(ctx: Context, kind: Int, from: Long) = seenPrefs(ctx).edit().putBoolean("recap_${kind}_$from", true).apply()

    /** The most important recap that is ready and has not been opened yet. */
    fun pending(ctx: Context, now: Long): RecapWindow? {
        val sp = seenPrefs(ctx)
        for (kind in listOf(2, 1, 0)) {
            val w = window(kind, now) ?: continue
            if (!sp.getBoolean("recap_${kind}_${w.first}", false)) return RecapWindow(kind, w.first, w.second)
        }
        return null
    }

    fun cardTitle(kind: Int) = when (kind) { 0 -> "Your week is ready"; 1 -> "Your month is ready"; else -> "Your year is ready" }
    private fun before(kind: Int) = when (kind) { 0 -> "last week"; 1 -> "last month"; else -> "last year" }

    fun build(db: Db, kind: Int, from: Long, to: Long, now: Long): Recap {
        val recs = db.records(from, to)
        val spendRecs = recs.filter { it.type == EXPENSE }
        val prev = periodOf(kind, from - 1)
        val prevSpent = db.monthTotals(prev.first, prev.second).second
        val cats = db.categories().associate { it.id to it.name }
        val top = db.categoryTotals(from, to, EXPENSE).firstOrNull()
        val biggest = spendRecs.maxByOrNull { it.amount }
        val end = minOf(to, now)
        val spendDays = spendRecs.map { Dates.dayKey(it.time) }.toSet()
        var days = 0
        var quiet = 0
        var d = from
        while (d < end) {
            days++
            if (Dates.dayKey(d) !in spendDays) quiet++
            d = Dates.addDays(d, 1)
        }
        val last = Dates.addDays(to, -1)
        return Recap(
            kind,
            when (kind) { 0 -> "Your week"; 1 -> SimpleMonth.name(from) + " in review"; else -> "Your " + SimpleMonth.year(from) },
            Dates.rangeLabel(from, last),
            spendRecs.sumOf { it.amount }, recs.filter { it.type == INCOME }.sumOf { it.amount }, prevSpent,
            top?.let { cats[it.first] ?: "Other" }, top?.second ?: 0L,
            biggest?.let { it.note.ifBlank { cats[it.categoryId] ?: "Expense" } } ?: "", biggest?.amount ?: 0L,
            quiet, days, recs.size
        )
    }

    /** "12% less than last week", or null when there is nothing to compare with. */
    fun compare(r: Recap): String? {
        if (r.prevSpent <= 0) return null
        val pct = ((r.spent - r.prevSpent) * 100.0 / r.prevSpent).let { kotlin.math.round(it).toInt() }
        return when {
            pct == 0 -> "About the same as ${before(r.kind)}"
            pct < 0 -> "${abs(pct)}% less than ${before(r.kind)}"
            else -> "$pct% more than ${before(r.kind)}"
        }
    }
}

private object SimpleMonth {
    fun name(ms: Long): String = java.text.SimpleDateFormat("MMMM", java.util.Locale.ENGLISH).format(java.util.Date(ms))
    fun year(ms: Long): String = java.text.SimpleDateFormat("yyyy", java.util.Locale.ENGLISH).format(java.util.Date(ms))
}

object Streaks {
    fun dayNum(ms: Long): Long = (ms + java.util.TimeZone.getDefault().getOffset(ms)) / 86_400_000L

    fun next(lastDay: Long, streak: Int, today: Long): Int = when (lastDay) { today -> streak; today - 1 -> streak + 1; else -> 1 }
    fun alive(lastDay: Long, streak: Int, today: Long): Int = if (lastDay >= today - 1) streak else 0

    /** Notes that the Review queue was looked after today (opened and empty, or cleared). */
    fun mark(p: Prefs, now: Long) {
        val today = dayNum(now)
        if (p.streakDay == today) return
        p.streak = next(p.streakDay, p.streak, today)
        p.streakDay = today
    }

    fun current(p: Prefs, now: Long): Int = alive(p.streakDay, p.streak, dayNum(now))

    /** True in the evening when nothing has been spent today yet. */
    fun noSpendNow(db: Db, now: Long): Boolean {
        if (Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY) < 18) return false
        val start = Dates.dayStart(now)
        return db.monthTotals(start, Dates.addDays(start, 1)).second == 0L && db.allRecords().isNotEmpty()
    }
}

// ------------------------------------------------------------------ screens

@Composable
fun RecapsScreen(onClose: () -> Unit) {
    val c = Artha.c
    val now = System.currentTimeMillis()
    val items = listOf(
        Triple("This week so far", 0, 0), Triple("Last week", 0, -1),
        Triple("This month so far", 1, 0), Triple("Last month", 1, -1), Triple("This year so far", 2, 0), Triple("Last year", 2, -1)
    )
    SubScreen("Recaps", onBack = onClose) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("A quick look back at where the money went. Artha also puts one on Home at the end of each week, month and year.", style = ArthaType.body, color = c.ink600)
            }
            for ((label, kind, shift) in items) {
                item(key = label) {
                    ArthaCard(Modifier.fillMaxWidth(), onClick = {
                        val here = Recaps.periodOf(kind, now)
                        val p = if (shift == 0) here else Recaps.periodOf(kind, here.first - 1)
                        Store.recap = Recaps.build(Store.db, kind, p.first, p.second, now)
                    }, padding = 16.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(painterResource(Ic.Sparkles), null, Modifier.size(22.dp), tint = c.gold500)
                            Spacer(Modifier.width(12.dp))
                            Text(label, style = ArthaType.bodyStrong, color = c.ink900, modifier = Modifier.weight(1f))
                            Icon(painterResource(Ic.ChevronRight), null, Modifier.size(18.dp), tint = c.ink400)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RecapScreen(r: Recap, onClose: () -> Unit) {
    val c = Artha.c
    val pager = rememberPagerState { 4 }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(c.forest900, c.forest700)))) {
        HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
            Column(
                Modifier.fillMaxSize().padding(horizontal = 32.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val soft = Color.White.copy(alpha = 0.75f)
                when (page) {
                    0 -> {
                        Text(r.title, style = ArthaType.title, color = c.gold500, textAlign = TextAlign.Center)
                        Text(r.range, style = ArthaType.label, color = soft)
                        Spacer(Modifier.height(36.dp))
                        Text("You spent", style = ArthaType.body, color = soft)
                        MoneyText(r.spent, ArthaType.display, Color.White, countUp = true)
                        Spacer(Modifier.height(12.dp))
                        Text(Recaps.compare(r) ?: "Across ${r.count} transactions", style = ArthaType.bodyStrong, color = c.gold500, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(48.dp))
                        Text("Swipe to continue", style = ArthaType.label, color = soft)
                    }
                    1 -> {
                        Text("Most of it went on", style = ArthaType.body, color = soft)
                        Spacer(Modifier.height(20.dp))
                        if (r.topCategory != null) {
                            CategoryTile(r.topCategory, size = 84.dp)
                            Spacer(Modifier.height(16.dp))
                            Text(r.topCategory, style = ArthaType.title, color = Color.White, textAlign = TextAlign.Center)
                            MoneyText(r.topAmount, ArthaType.amountM, c.gold500)
                        } else {
                            Text("Nothing, as it turns out.", style = ArthaType.title, color = Color.White, textAlign = TextAlign.Center)
                        }
                    }
                    2 -> {
                        Text("The biggest single expense", style = ArthaType.body, color = soft)
                        Spacer(Modifier.height(20.dp))
                        if (r.biggestAmount > 0) {
                            MoneyText(r.biggestAmount, ArthaType.display, Color.White)
                            Spacer(Modifier.height(8.dp))
                            Text(r.biggestNote, style = ArthaType.title, color = c.gold500, textAlign = TextAlign.Center)
                        } else {
                            Text("No expenses to show.", style = ArthaType.title, color = Color.White, textAlign = TextAlign.Center)
                        }
                    }
                    else -> {
                        Icon(painterResource(Ic.Leaf), null, Modifier.size(56.dp).breathe(0.08f, 1600), tint = c.gold500)
                        Spacer(Modifier.height(20.dp))
                        Text("You received", style = ArthaType.body, color = soft)
                        MoneyText(r.earned, ArthaType.display, Color.White, countUp = true)
                        Spacer(Modifier.height(20.dp))
                        Text(
                            if (r.quietDays > 0) "${r.quietDays} of ${r.days} days with no spending." else "Spending on every one of ${r.days} days.",
                            style = ArthaType.bodyStrong, color = c.gold500, textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(36.dp))
                        ArthaButton("Done", onClose, style = BtnStyle.Secondary)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 12.dp, start = 12.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Ic.X, "Close", onClose)
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(4) { i ->
                    Box(
                        Modifier.size(width = if (pager.currentPage == i) 22.dp else 8.dp, height = 8.dp).clip(CircleShape)
                            .background(Color.White.copy(alpha = if (pager.currentPage == i) 0.95f else 0.35f))
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(44.dp))
        }
    }
}

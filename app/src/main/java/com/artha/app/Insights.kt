/*
 * Artha - Insights.kt
 *
 * The sums behind the extra Analysis cards: movers, recurring payments, balance over time, forecast, time of day,
 * daily rhythm and the short headline sentences. Plain Kotlin, no Android, so it is unit tested.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

object Insights {
    const val DAY = 86_400_000L

    /** A category's spending now against the same category in the previous period. */
    class Mover(val catId: Long, val now: Long, val before: Long) {
        val delta get() = now - before
        /** Whole percent change; null when there was nothing before. */
        val percent: Int? get() = if (before > 0) (delta * 100 / before).toInt() else null
    }

    fun expenseByCategory(recs: List<Rec>): Map<Long, Long> =
        recs.filter { it.type == EXPENSE }.groupBy { it.categoryId }.mapValues { (_, l) -> l.sumOf { it.amount } }

    /** Categories sorted by the size of the change, biggest first. */
    fun movers(cur: List<Rec>, prev: List<Rec>): List<Mover> {
        val a = expenseByCategory(cur)
        val b = expenseByCategory(prev)
        return (a.keys + b.keys).map { Mover(it, a[it] ?: 0L, b[it] ?: 0L) }
            .filter { it.now > 0 || it.before > 0 }
            .sortedByDescending { kotlin.math.abs(it.delta) }
    }

    fun biggest(recs: List<Rec>, n: Int): List<Rec> = recs.filter { it.type == EXPENSE }.sortedByDescending { it.amount }.take(n)

    /** Spending per part of the day: morning 5-12, afternoon 12-17, evening 17-21, night 21-5. */
    fun timeOfDay(recs: List<Rec>, hourOf: (Long) -> Int): LongArray {
        val out = LongArray(4)
        recs.filter { it.type == EXPENSE }.forEach {
            val h = hourOf(it.time)
            out[when (h) { in 5..11 -> 0; in 12..16 -> 1; in 17..20 -> 2; else -> 3 }] += it.amount
        }
        return out
    }

    /** Spending for each day from [from], [days] days long. */
    fun dailySpend(recs: List<Rec>, from: Long, days: Int): LongArray {
        val out = LongArray(days.coerceAtLeast(1))
        recs.filter { it.type == EXPENSE }.forEach {
            val i = ((it.time - from) / DAY).toInt().coerceIn(0, out.size - 1)
            out[i] += it.amount
        }
        return out
    }

    /** Index 0 = Monday of the weekday with the most spending, or null when there is too little to say. */
    fun busiestWeekday(recs: List<Rec>, weekdayOf: (Long) -> Int): Int? {
        val ex = recs.filter { it.type == EXPENSE }
        if (ex.size < 5) return null
        val arr = LongArray(7)
        ex.forEach { arr[weekdayOf(it.time).coerceIn(0, 6)] += it.amount }
        val max = arr.max()
        return if (max <= 0) null else arr.indexOf(max)
    }

    /** Where spending is heading by the end of the period, assuming the pace so far continues. */
    fun projected(spent: Long, from: Long, to: Long, now: Long): Long {
        if (now >= to) return spent
        val elapsed = (now - from).coerceAtLeast(DAY / 2).toDouble()
        return (spent * (to - from) / elapsed).toLong()
    }

    /** Balance just before [at]. [accountId] 0 means all accounts together. */
    fun balanceAt(accounts: List<Account>, all: List<Rec>, accountId: Long, at: Long): Long {
        var b = accounts.filter { accountId == 0L || it.id == accountId }.sumOf { it.initial }
        for (r in all) {
            if (r.time >= at) continue
            when (r.type) {
                INCOME -> if (accountId == 0L || r.accountId == accountId) b += r.amount
                EXPENSE -> if (accountId == 0L || r.accountId == accountId) b -= r.amount
                TRANSFER -> if (accountId != 0L) {
                    if (r.accountId == accountId) b -= r.amount
                    if (r.toAccountId == accountId) b += r.amount
                }
            }
        }
        return b
    }

    class Recurring(val label: String, val average: Long, val next: Long, val count: Int)

    /** Payees that repeat about once a month at a similar amount. */
    fun recurring(all: List<Rec>, now: Long): List<Recurring> {
        val groups = all.filter { it.type == EXPENSE && it.note.isNotBlank() }
            .groupBy { Suggest.keyFromNote(it.note) }.filterKeys { it.length >= 3 }
        val out = ArrayList<Recurring>()
        for ((_, l) in groups) {
            if (l.size < 3) continue
            val s = l.sortedBy { it.time }
            val gaps = s.zipWithNext { a, b -> (b.time - a.time) / DAY }.sorted()
            val gap = gaps[gaps.size / 2]
            if (gap !in 26..35) continue
            val amounts = s.map { it.amount }.sorted()
            val mid = amounts[amounts.size / 2]
            if (mid <= 0 || amounts.any { kotlin.math.abs(it - mid) * 100 > mid * 20 }) continue
            val next = s.last().time + gap * DAY
            if (now - next > 2 * gap * DAY) continue // stopped repeating
            out.add(Recurring(s.last().note.substringBefore(" - ").trim(), amounts.average().toLong(), next, s.size))
        }
        return out.sortedByDescending { it.average }
    }

    private val weekdayPlural = arrayOf("Mondays", "Tuesdays", "Wednesdays", "Thursdays", "Fridays", "Saturdays", "Sundays")

    /** A few plain sentences about the period, most useful first. */
    fun headlines(
        cur: List<Rec>, prev: List<Rec>, names: Map<Long, String>, unit: String, recurringCount: Int,
        income: Long, spent: Long, weekdayOf: (Long) -> Int
    ): List<String> {
        val out = ArrayList<String>()
        movers(cur, prev).filter { it.now > 0 && it.before > 0 && kotlin.math.abs(it.delta) >= 50_000 }.take(2).forEach {
            val p = it.percent ?: return@forEach
            if (kotlin.math.abs(p) >= 15) {
                out.add("${names[it.catId] ?: "Other"} is ${kotlin.math.abs(p)}% ${if (p > 0) "higher" else "lower"} than last $unit.")
            }
        }
        busiestWeekday(cur, weekdayOf)?.let { out.add("You spend the most on ${weekdayPlural[it]}.") }
        if (recurringCount > 0) out.add(if (recurringCount == 1) "1 payment repeats about every month." else "$recurringCount payments repeat about every month.")
        if (income > 0) {
            val kept = (income - spent) * 100 / income
            out.add(if (kept >= 0) "You kept $kept% of your income." else "You spent more than you earned this $unit.")
        }
        return out.take(4)
    }
}

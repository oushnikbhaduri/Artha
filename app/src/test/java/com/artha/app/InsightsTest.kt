/*
 * Artha - InsightsTest.kt
 *
 * Unit tests for Insights. All names and amounts are invented.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InsightsTest {
    private val day = Insights.DAY

    @Test fun moversSortByChange() {
        val cur = listOf(Rec(1, 0, EXPENSE, 30_000, categoryId = 1), Rec(2, 0, EXPENSE, 10_000, categoryId = 2))
        val prev = listOf(Rec(3, 0, EXPENSE, 10_000, categoryId = 1), Rec(4, 0, EXPENSE, 10_000, categoryId = 2))
        val m = Insights.movers(cur, prev)
        assertEquals(1L, m[0].catId)
        assertEquals(200, m[0].percent)
    }

    @Test fun balanceAtHandlesTransfers() {
        val accs = listOf(Account(1, "A", 0, 100_000, ""), Account(2, "B", 0, 0, ""))
        val all = listOf(
            Rec(1, 10, INCOME, 50_000, accountId = 1),
            Rec(2, 20, EXPENSE, 20_000, accountId = 1),
            Rec(3, 30, TRANSFER, 40_000, accountId = 1, toAccountId = 2)
        )
        assertEquals(130_000L, Insights.balanceAt(accs, all, 0, 1000)) // a transfer between accounts does not change the total
        assertEquals(90_000L, Insights.balanceAt(accs, all, 1, 1000))
        assertEquals(40_000L, Insights.balanceAt(accs, all, 2, 1000))
        assertEquals(100_000L, Insights.balanceAt(accs, all, 1, 5))
    }

    @Test fun recurringFindsMonthlyPayee() {
        val base = 1_700_000_000_000L
        val rs = (0..3).map { Rec(it.toLong(), base + it * 30 * day, EXPENSE, 19_900, note = "Streamly - plan") }
        val noise = listOf(Rec(9, base, EXPENSE, 500, note = "Tea"), Rec(10, base + 2 * day, EXPENSE, 700, note = "Tea"))
        val out = Insights.recurring(rs + noise, base + 100 * day)
        assertEquals(1, out.size)
        assertEquals("Streamly", out[0].label)
        assertEquals(19_900L, out[0].average)
        assertEquals(base + 120 * day, out[0].next)
    }

    @Test fun recurringIgnoresVaryingAmounts() {
        val base = 1_700_000_000_000L
        val rs = listOf(5_000L, 20_000L, 9_000L).mapIndexed { i, a -> Rec(i.toLong(), base + i * 30 * day, EXPENSE, a, note = "Grocer") }
        assertTrue(Insights.recurring(rs, base + 70 * day).isEmpty())
    }

    @Test fun projectionScalesPace() {
        val from = 0L
        val to = 30 * day
        assertEquals(30_000L, Insights.projected(10_000, from, to, 10 * day))
        assertEquals(12_345L, Insights.projected(12_345, from, to, to))
    }

    @Test fun timeOfDayBuckets() {
        val recs = listOf(Rec(1, 8, EXPENSE, 100), Rec(2, 12, EXPENSE, 200), Rec(3, 18, EXPENSE, 300), Rec(4, 23, EXPENSE, 400), Rec(5, 2, EXPENSE, 50))
        val out = Insights.timeOfDay(recs) { it.toInt() }
        assertEquals(listOf(100L, 200L, 300L, 450L), out.toList())
    }

    @Test fun busiestWeekdayNeedsEnoughData() {
        val few = List(3) { Rec(it.toLong(), it.toLong(), EXPENSE, 100) }
        assertNull(Insights.busiestWeekday(few) { 0 })
        val many = List(6) { Rec(it.toLong(), it.toLong(), EXPENSE, 100) }
        assertEquals(4, Insights.busiestWeekday(many) { 4 })
    }

    @Test fun dailySpendAndHeadlines() {
        val recs = listOf(Rec(1, 0, EXPENSE, 100), Rec(2, day + 5, EXPENSE, 300))
        assertEquals(listOf(100L, 300L, 0L), Insights.dailySpend(recs, 0, 3).toList())
        val cur = List(6) { Rec(it.toLong(), it.toLong(), EXPENSE, 100_000, categoryId = 1) }
        val prev = List(6) { Rec(it.toLong(), it.toLong(), EXPENSE, 50_000, categoryId = 1) }
        val h = Insights.headlines(cur, prev, mapOf(1L to "Food"), "month", 2, 1_000_000, 600_000) { 4 }
        assertNotNull(h.firstOrNull { it.startsWith("Food is 100% higher") })
        assertNotNull(h.firstOrNull { it.contains("Fridays") })
        assertNotNull(h.firstOrNull { it.contains("kept 40%") })
    }
}

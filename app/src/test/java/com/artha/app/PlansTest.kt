package com.artha.app

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlansTest {
    private fun at(y: Int, m: Int, d: Int) = Calendar.getInstance().apply { clear(); set(y, m, d, 9, 0, 0) }.timeInMillis

    @Test
    fun monthlyPaymentCatchesUpOnMissedDates() {
        val (dues, next) = Recur.due(at(2026, Calendar.JANUARY, 15), 2, at(2026, Calendar.MARCH, 20))
        assertEquals(3, dues.size)
        assertEquals(at(2026, Calendar.APRIL, 15), next)
    }

    @Test
    fun nothingIsDueBeforeTheFirstDate() {
        val first = at(2026, Calendar.JUNE, 1)
        val (dues, next) = Recur.due(first, 2, at(2026, Calendar.MAY, 1))
        assertTrue(dues.isEmpty())
        assertEquals(first, next)
    }

    @Test
    fun aLongGapIsCappedButStillMovesOn() {
        val (dues, next) = Recur.due(at(2020, Calendar.JANUARY, 1), 0, at(2026, Calendar.JANUARY, 1))
        assertEquals(12, dues.size)
        assertEquals(at(2026, Calendar.JANUARY, 2), next)
    }

    @Test
    fun endOfMonthDatesFitShorterMonths() {
        assertEquals(at(2026, Calendar.FEBRUARY, 28), Recur.after(at(2026, Calendar.JANUARY, 31), 2))
        assertEquals(at(2026, Calendar.JANUARY, 8), Recur.after(at(2026, Calendar.JANUARY, 1), 1))
        assertEquals(at(2027, Calendar.JANUARY, 1), Recur.after(at(2026, Calendar.JANUARY, 1), 3))
    }

    @Test
    fun nineInTheMorning() {
        val t = Recur.atNine(at(2026, Calendar.MARCH, 3) + 5 * 3_600_000L)
        assertEquals(at(2026, Calendar.MARCH, 3), t)
    }

    @Test
    fun budgetLevels() {
        assertEquals(0, BudgetAlerts.level(79, 100))
        assertEquals(80, BudgetAlerts.level(80, 100))
        assertEquals(80, BudgetAlerts.level(99, 100))
        assertEquals(100, BudgetAlerts.level(100, 100))
        assertEquals(0, BudgetAlerts.level(5, 0))
    }

    @Test
    fun monthlySavingNeededForAGoal() {
        val day = 86_400_000L
        assertEquals(60_000L, goalPerMonth(120_000, 0, 60 * day, 0))
        assertEquals(0L, goalPerMonth(120_000, 120_000, 60 * day, 0))
        assertEquals(0L, goalPerMonth(120_000, 0, 0, 0))
        assertEquals(60, daysUntil(60 * day, 0))
    }
}

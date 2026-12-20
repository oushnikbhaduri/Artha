package com.artha.app

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RecapTest {
    private fun at(y: Int, m: Int, d: Int, h: Int = 12) = Calendar.getInstance().apply { clear(); set(y, m, d, h, 0, 0) }.timeInMillis

    @Test
    fun weekRecapAppearsSundayEveningAndMonday() {
        val mon = at(2026, Calendar.DECEMBER, 21, 0)
        val next = at(2026, Calendar.DECEMBER, 28, 0)
        assertNull(Recaps.window(0, at(2026, Calendar.DECEMBER, 23)))
        assertNull(Recaps.window(0, at(2026, Calendar.DECEMBER, 27, 10)))
        assertEquals(mon to next, Recaps.window(0, at(2026, Calendar.DECEMBER, 27, 18)))
        assertEquals(mon to next, Recaps.window(0, at(2026, Calendar.DECEMBER, 28, 9)))
    }

    @Test
    fun monthAndYearWindows() {
        assertNull(Recaps.window(1, at(2026, Calendar.MARCH, 10)))
        assertEquals(at(2026, Calendar.MARCH, 1, 0) to at(2026, Calendar.APRIL, 1, 0), Recaps.window(1, at(2026, Calendar.MARCH, 31, 20)))
        assertEquals(at(2026, Calendar.FEBRUARY, 1, 0) to at(2026, Calendar.MARCH, 1, 0), Recaps.window(1, at(2026, Calendar.MARCH, 2, 8)))
        assertNull(Recaps.window(2, at(2026, Calendar.DECEMBER, 20)))
        assertNotNull(Recaps.window(2, at(2026, Calendar.DECEMBER, 28)))
        assertEquals(at(2026, Calendar.JANUARY, 1, 0) to at(2027, Calendar.JANUARY, 1, 0), Recaps.window(2, at(2027, Calendar.JANUARY, 3)))
    }

    @Test
    fun comparisonText() {
        fun r(spent: Long, prev: Long) = Recap(0, "", "", spent, 0, prev, null, 0, "", 0, 0, 7, 0)
        assertEquals("25% less than last week", Recaps.compare(r(75, 100)))
        assertEquals("50% more than last week", Recaps.compare(r(150, 100)))
        assertEquals("About the same as last week", Recaps.compare(r(100, 100)))
        assertNull(Recaps.compare(r(100, 0)))
    }

    @Test
    fun streaksCountDaysInARow() {
        assertEquals(4, Streaks.next(10, 3, 11))
        assertEquals(3, Streaks.next(11, 3, 11))
        assertEquals(1, Streaks.next(8, 3, 11))
        assertEquals(3, Streaks.alive(10, 3, 11))
        assertEquals(0, Streaks.alive(8, 3, 11))
    }

    @Test
    fun quickAddUnderstandsAmounts() {
        assertEquals(25_000L to "chai", QuickAdd.parse("250 chai"))
        assertEquals(25_000L to "chai", QuickAdd.parse("chai 250"))
        assertEquals(123_450L to "taxi to airport", QuickAdd.parse("₹1,234.50 taxi to airport"))
        assertNull(QuickAdd.parse("just words"))
    }
}

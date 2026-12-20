package com.artha.app

import org.junit.Assert.assertEquals
import org.junit.Test

class PeopleTest {
    @Test
    fun tagsAreFoundInNotes() {
        assertEquals(listOf("#goa", "#trip"), Tags.of("Dinner #Goa with the group #trip #GOA"))
        assertEquals(emptyList<String>(), Tags.of("No tags here"))
    }

    @Test
    fun topTagsAreRankedByUse() {
        val recs = listOf(Rec(note = "a #trip"), Rec(note = "b #trip"), Rec(note = "c #food"))
        assertEquals(listOf("#trip", "#food"), Tags.top(recs, 5))
        assertEquals(listOf("#trip"), Tags.top(recs, 1))
    }

    @Test
    fun billsSplitEvenly() {
        assertEquals(30_000L, splitShare(120_000, 4))
        assertEquals(33_333L, splitShare(100_000, 3))
        assertEquals(500L, splitShare(500, 1))
    }

    @Test
    fun openAmountOfALoan() {
        assertEquals(700L, Loan(1, "A", 1, 1000, 300, "", 0).left())
        assertEquals(0L, Loan(1, "A", 1, 1000, 1000, "", 0).left())
    }
}

package com.artha.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportTest {
    @Test
    fun cellsAreQuotedWhenNeeded() {
        assertEquals("plain", Exports.cell("plain"))
        assertEquals("\"a,b\"", Exports.cell("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", Exports.cell("say \"hi\""))
        assertEquals("'=SUM(A1)", Exports.cell("=SUM(A1)"))
    }

    @Test
    fun csvHasHeaderAndRows() {
        val text = Exports.csv(
            listOf(Rec(time = 0, type = EXPENSE, amount = 12_550, note = "Dinner #goa", accountId = 1, categoryId = 2)),
            { "Bank" }, { "Food" }
        )
        val lines = text.trim().lines()
        assertEquals("Date,Time,Type,Amount,Category,Account,To account,Note,Tags", lines[0])
        assertTrue(lines[1].contains(",Expense,125.50,Food,Bank,,Dinner #goa,#goa"))
    }

    @Test
    fun backupSchedule() {
        val day = 86_400_000L
        assertFalse(AutoBackup.due(0, 0, 5 * day))
        assertTrue(AutoBackup.due(1, 0, 5 * day))
        assertFalse(AutoBackup.due(1, 5 * day - 3_600_000L, 5 * day))
        assertTrue(AutoBackup.due(1, 4 * day, 5 * day))
        assertFalse(AutoBackup.due(2, 2 * day, 5 * day))
        assertTrue(AutoBackup.due(2, 5 * day - 7 * day, 5 * day))
    }

    @Test
    fun onlyOldBackupsArePruned() {
        val names = listOf("Artha_Backup_2026-01-01_0900.mbak", "Artha_Backup_2026-01-03_0900.mbak", "Artha_Backup_2026-01-02_0900.mbak", "holiday.jpg")
        assertEquals(listOf("Artha_Backup_2026-01-01_0900.mbak"), AutoBackup.prune(names, 2))
        assertEquals(emptyList<String>(), AutoBackup.prune(names, 5))
    }

    @Test
    fun summaryText() {
        assertEquals("You spent ₹1,000 and received ₹2,000. Most of it went on Food.", MonthlySummary.text(100_000, 200_000, "Food"))
    }
}

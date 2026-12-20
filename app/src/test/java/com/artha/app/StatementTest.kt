package com.artha.app

import java.io.ByteArrayOutputStream
import java.util.Calendar
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** All data here is invented. */
class StatementTest {
    private val bankCsv = """Account Statement
Customer: Test Person
Date,Narration,Chq./Ref.No.,Value Dt,Withdrawal Amt.,Deposit Amt.,Closing Balance
01/12/26,UPI/DR/412345678901/CAFE ONE/okaxis,412345678901,01/12/26,"1,250.00",,"98,750.00"
02/12/26,NEFT-SALARY ACME LTD,N123456789,02/12/26,,"50,000.00","1,48,750.00"
Closing balance as on 31/12/26
"""

    @Test
    fun findsTheHeaderAfterAPreamble() {
        val rows = Statement.readCsv(bankCsv)
        val l = Statement.detect(rows)!!
        assertEquals(3, l.first)
        assertEquals(0, l.date)
        assertEquals(1, l.desc)
        assertEquals(2, l.ref)
        assertEquals(4, l.debit)
        assertEquals(5, l.credit)
        assertEquals(6, l.balance)
    }

    @Test
    fun readsDebitsAndCredits() {
        val rows = Statement.readCsv(bankCsv)
        val out = Statement.parse(rows, Statement.detect(rows)!!)
        assertEquals(2, out.size)
        assertEquals(125_000L, out[0].amount)
        assertTrue(out[0].debit)
        assertEquals("412345678901", out[0].ref)
        assertEquals(5_000_000L, out[1].amount)
        assertFalse(out[1].debit)
        assertEquals(14_875_000L, out[1].balance)
        val d = Calendar.getInstance().apply { timeInMillis = out[0].time }
        assertEquals(2026, d.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, d.get(Calendar.MONTH))
        assertEquals(1, d.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun oneAmountColumnWithAMarker() {
        val csv = "Txn Date,Details,Amount,Dr/Cr,Balance\n15-Dec-2026,Rent,\"15,000.00\",DR,\"20,000.00\"\n16-Dec-2026,Refund,500,CR,20500\n"
        val rows = Statement.readCsv(csv)
        val out = Statement.parse(rows, Statement.detect(rows)!!)
        assertEquals(2, out.size)
        assertEquals(1_500_000L, out[0].amount)
        assertTrue(out[0].debit)
        assertEquals(50_000L, out[1].amount)
        assertFalse(out[1].debit)
    }

    @Test
    fun unknownHeadersGiveNoLayout() {
        assertNull(Statement.detect(listOf(listOf("a", "b"), listOf("1", "2"))))
    }

    @Test
    fun amounts() {
        assertEquals(123_450L, Statement.amountOf("1,234.50"))
        assertEquals(-50_000L, Statement.amountOf("(500)"))
        assertEquals(-9_900L, Statement.amountOf("Rs. 99 Dr"))
        assertEquals(-1_250L, Statement.amountOf("-12.5"))
        assertEquals(200_000L, Statement.amountOf("₹ 2,000 Cr"))
        assertNull(Statement.amountOf(""))
        assertNull(Statement.amountOf("abc"))
    }

    @Test
    fun dates() {
        val a = Statement.parseDate("15/12/2026")
        assertNotNull(a)
        assertEquals(a, Statement.parseDate("15-Dec-26"))
        assertEquals(a, Statement.parseDate("2026-12-15"))
        assertEquals(a, Statement.parseDate("46371"))
        assertNull(Statement.parseDate("Closing balance"))
    }

    private fun xlsx(shared: String, sheet: String): ByteArray {
        val bo = ByteArrayOutputStream()
        ZipOutputStream(bo).use { z ->
            z.putNextEntry(ZipEntry("xl/sharedStrings.xml")); z.write(shared.toByteArray()); z.closeEntry()
            z.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml")); z.write(sheet.toByteArray()); z.closeEntry()
        }
        return bo.toByteArray()
    }

    @Test
    fun readsAnExcelFile() {
        val shared = "<sst><si><t>Date</t></si><si><t>Narration</t></si><si><t>Debit</t></si><si><t>Credit</t></si><si><t>Cafe One</t></si></sst>"
        val sheet = "<worksheet><sheetData>" +
            "<row r=\"1\"><c r=\"A1\" t=\"s\"><v>0</v></c><c r=\"B1\" t=\"s\"><v>1</v></c><c r=\"C1\" t=\"s\"><v>2</v></c><c r=\"D1\" t=\"s\"><v>3</v></c></row>" +
            "<row r=\"2\"><c r=\"A2\"><v>46371</v></c><c r=\"B2\" t=\"s\"><v>4</v></c><c r=\"C2\"><v>120.5</v></c></row>" +
            "</sheetData></worksheet>"
        val rows = Statement.read(xlsx(shared, sheet))
        assertEquals(listOf("Date", "Narration", "Debit", "Credit"), rows[0])
        assertEquals("Cafe One", rows[1][1])
        val out = Statement.parse(rows, Statement.detect(rows)!!)
        assertEquals(1, out.size)
        assertEquals(12_050L, out[0].amount)
        assertTrue(out[0].debit)
        assertEquals("Cafe One", out[0].desc)
    }

    @Test
    fun pdfIsRefusedWithAHelpfulMessage() {
        try {
            Statement.read("%PDF-1.4 test".toByteArray())
            fail("expected Unsupported")
        } catch (e: Statement.Unsupported) {
            assertTrue(e.message!!.contains("PDF"))
        }
    }

    @Test
    fun payeeFromNarration() {
        assertEquals("SWIGGY", Statement.payee("UPI/DR/412345678901/SWIGGY/okaxis/Payment"))
        assertEquals("RAHUL K", Statement.payee("UPI-RAHUL K-rahulk@okhdfc-HDFC0001234-412345678901-NA"))
    }

    @Test
    fun layoutSurvivesSaving() {
        val l = StmtLayout(3, 0, 1, 4, 5, -1, -1, 6, 2)
        assertEquals(l, StmtLayout.decode(l.encode()))
        assertNull(StmtLayout.decode("nonsense"))
    }

    @Test
    fun columnNames() {
        assertEquals("A", Statement.colName(0))
        assertEquals("Z", Statement.colName(25))
        assertEquals("AA", Statement.colName(26))
    }
}

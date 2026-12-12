/*
 * Artha - SmsParserTest.kt
 *
 * Unit tests for SmsParser. All messages here are invented; never add real account or personal data.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SmsParserTest {
    @Test fun upiDebit() {
        val p = SmsParser.parse(
            "Dear Customer, Rs.500.00 has been debited from A/c XX9563 on 11-12-2026 and credited to VPA blinkit.payu@hdfcbank (UPI Ref No 634512345678). Avl Bal Rs.15,518.24 -Bandhan Bank"
        )
        assertNotNull(p)
        assertEquals(50000L, p!!.amount)
        assertEquals(true, p.debit)
        assertEquals("blinkit.payu@hdfcbank", p.payee)
        assertEquals("634512345678", p.ref)
        assertEquals("9563", p.tail)
        assertEquals(1551824L, p.balance)
    }

    @Test fun upiCredit() {
        val p = SmsParser.parse("Rs 1,000.00 credited to A/c XX9563 on 01-04-2026 from kantabhaduri@oksbi. UPI Ref 609154307815. Bal: Rs 13,077.51")
        assertEquals(false, p!!.debit)
        assertEquals(100000L, p.amount)
        assertEquals("kantabhaduri@oksbi", p.payee)
    }

    @Test fun otpIsIgnored() {
        assertNull(SmsParser.parse("123456 is your OTP for transaction of Rs 500 on your A/c. Do not share."))
    }

    @Test fun promoIsIgnored() {
        assertNull(SmsParser.parse("Pre-approved loan offer of Rs 5,00,000 for you"))
    }
}

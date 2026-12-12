/*
 * Artha - SmsParser.kt
 *
 * Turns a bank SMS into a structured transaction (amount, direction, payee, reference, account digits). Pure Kotlin, unit tested.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

data class ParsedSms(
    val amount: Long,      // paise
    val debit: Boolean,
    val payee: String,     // VPA or name, may be empty
    val ref: String,       // UPI/UTR reference, may be empty
    val tail: String,      // last 4 digits of the account, may be empty
    val balance: Long      // paise, -1 if the SMS doesn't show it
)

/** Turns a bank SMS into a transaction. Pure Kotlin, no Android classes, so it can be unit-tested. */
object SmsParser {
    private val skipRe = Regex(
        """(?i)\b(otp|one[- ]?time|verification code|passcode)\b|will be debited|will be credited|""" +
            """has been requested|requested money|collect request|payment request|""" +
            """minimum amount due|total amount due|\bis due\b|due on|pre-?approved|\boffer\b|\bloan\b"""
    )
    private val bankish = Regex("""(?i)a/?c|acct|account|upi|card|neft|imps|rtgs|vpa|\bxx|\*{2}""")
    private val amtRe = Regex("""(?i)(?:\brs\.?|\binr|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""")
    private val balRe = Regex(
        """(?i)\b(?:avl\.?\s*bal(?:ance)?|available\s*bal(?:ance)?|clear\s*bal(?:ance)?|bal(?:ance)?)""" +
            """\s*(?:is|:|-)?\s*(?:\brs\.?|\binr|₹)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    )
    private val debitRe = Regex("""(?i)\b(debited|debit|withdrawn|withdrawal|spent|purchase|paid|sent|transferred)\b""")
    private val creditRe = Regex("""(?i)\b(credited|credit|received|deposited|deposit|refund(?:ed)?|reversed)\b""")
    private val tailRe1 = Regex("""(?i)[x*]{2,}\s*(\d{3,18})""")
    private val tailRe2 = Regex("""(?i)(?:a/?c|acct|account)\b[^0-9]{0,15}(\d{3,18})\b""")
    private val refRe = Regex(
        """(?i)(?:upi\s*ref(?:\s*(?:no|number|id))?|ref(?:erence)?\s*(?:no|number|id)?|rrn|utr|txn\s*(?:id|no)|imps\s*ref)""" +
            """\.?\s*[:\-]?\s*([0-9]{6,18})"""
    )
    private val refRe2 = Regex("""(?i)upi/(?:cr|dr)/([0-9]{9,14})""")
    private val vpaRe = Regex("""([A-Za-z0-9._\-]{2,}@[A-Za-z0-9]{2,})""")
    private val payeeRe = Regex(
        """(?i)\b(?:to|from|at|by|towards|info:?)\s+(?:vpa\s+)?([A-Za-z0-9][A-Za-z0-9 .&'@_\-]{2,45}?)""" +
            """(?=\s+(?:on|via|ref|upi|utr|rrn|avl|bal|rs|inr|a/c|ac|acct|dated|using|thru|through|is|was|has)\b|\s*[(,;]|\.\s|\.$|$)"""
    )
    private val badPayee = Regex("""(?i)^(a/?c|acct?|account|your|xx|bank|the|you|card|debit|credit|vpa|upi|imps|neft|rtgs|atm|pos)\b""")

    fun parse(body: String): ParsedSms? {
        val text = body.replace(Regex("\\s+"), " ").trim()
        if (skipRe.containsMatchIn(text) || !bankish.containsMatchIn(text)) return null

        val balM = balRe.find(text)
        val balance = balM?.groupValues?.get(1)?.let { Money.parse(it) } ?: -1L
        val amtM = amtRe.findAll(text).firstOrNull { m -> balM == null || m.range.first !in balM.range } ?: return null
        val amount = Money.parse(amtM.groupValues[1]) ?: return null
        if (amount <= 0) return null

        val d = debitRe.find(text)
        val c = creditRe.find(text)
        val debit = when {
            d == null && c == null -> return null
            d == null -> false
            c == null -> true
            else -> d.range.first < c.range.first
        }

        val tail = (tailRe1.find(text) ?: tailRe2.find(text))?.groupValues?.get(1)?.takeLast(4) ?: ""
        val ref = (refRe.find(text) ?: refRe2.find(text))?.groupValues?.get(1) ?: ""

        // Prefer a UPI id; ignore e-mail addresses such as care@bank.com
        var payee = vpaRe.findAll(text).firstOrNull { m ->
            !Regex("^\\.[A-Za-z]").containsMatchIn(text.substring(m.range.last + 1))
        }?.groupValues?.get(1) ?: ""
        if (payee.isEmpty()) {
            payee = payeeRe.findAll(text).map { it.groupValues[1].trim() }
                .firstOrNull { !badPayee.containsMatchIn(it) } ?: ""
        }
        payee = payee.trim().trimEnd('.', ' ', '-').replace(Regex("\\s+"), " ").take(40)

        return ParsedSms(amount, debit, payee, ref, tail, balance)
    }
}

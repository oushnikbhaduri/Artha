/*
 * Artha - Money.kt
 *
 * Money formatting and parsing. Amounts are whole paise stored as Long; display uses Indian digit grouping.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/** All amounts are stored as Long paise (1 rupee = 100 paise) to avoid floating-point drift. */
object Money {
    fun parse(s: String): Long? {
        val t = s.replace(",", "").replace("₹", "").trim()
        if (t.isEmpty()) return null
        return try {
            BigDecimal(t).movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong()
        } catch (e: Exception) {
            null
        }
    }

    /** "1234.50" style, for text fields. */
    fun plain(p: Long): String {
        val a = abs(p)
        val r = "${a / 100}.${(a % 100).toString().padStart(2, '0')}"
        return if (p < 0) "-$r" else r
    }

    /** Indian digit grouping without the rupee sign: 1,23,456.50 (sign kept). */
    fun grouped(p: Long): String {
        val a = abs(p)
        val rupees = (a / 100).toString()
        val paise = (a % 100).toString().padStart(2, '0')
        val g = if (rupees.length <= 3) {
            rupees
        } else {
            val head = rupees.dropLast(3)
            val tail = rupees.takeLast(3)
            head.reversed().chunked(2).joinToString(",").reversed() + "," + tail
        }
        return (if (p < 0) "-" else "") + g + (if (paise == "00") "" else ".$paise")
    }

    /** Indian digit grouping: ₹1,23,456.50 */
    fun fmt(p: Long): String = (if (p < 0) "-₹" else "₹") + grouped(abs(p))
}

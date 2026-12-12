/*
 * Artha - CategoryStyle.kt
 *
 * Colour, tint and icon for each category, with stable fallbacks for custom categories.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.ui.graphics.Color

/** Soft tint, deep tone and line icon for a category. DESIGN.md 3.4 */
data class CatStyle(val tint: Color, val tone: Color, val icon: Int)

object CategoryStyle {
    private fun s(tint: Long, tone: Long, icon: Int) = CatStyle(Color(tint), Color(tone), icon)

    private val map: Map<String, CatStyle> = mapOf(
        "food" to s(0xFFFCE6D8, 0xFFB5602E, Ic.Utensils),
        "transportation" to s(0xFFDDEBFA, 0xFF2F6DB0, Ic.TrainFront),
        "shopping" to s(0xFFF6DDEB, 0xFFA3467A, Ic.ShoppingBag),
        "bills" to s(0xFFE7E2F8, 0xFF5E4BA8, Ic.Receipt),
        "telephone" to s(0xFFDDF1F4, 0xFF2B8392, Ic.Smartphone),
        "health" to s(0xFFFBE0E0, 0xFFB54848, Ic.HeartPulse),
        "education" to s(0xFFE2ECFB, 0xFF3B5FA8, Ic.GraduationCap),
        "entertainment" to s(0xFFF9E6F4, 0xFF9A3F86, Ic.Clapperboard),
        "car" to s(0xFFE4EDF1, 0xFF45667A, Ic.Car),
        "clothing" to s(0xFFF4E9DD, 0xFF8C6239, Ic.Shirt),
        "home" to s(0xFFE5F0E4, 0xFF4C7A45, Ic.House),
        "insurance" to s(0xFFE3EAF0, 0xFF4A6277, Ic.ShieldCheck),
        "social" to s(0xFFFDEBD7, 0xFFB0702A, Ic.Users),
        "person" to s(0xFFEDEAE5, 0xFF6B635A, Ic.UserRound),
        "tax" to s(0xFFECE7DC, 0xFF7A6A45, Ic.Landmark),
        "salary" to s(0xFFDCF0E5, 0xFF2E7A55, Ic.Briefcase),
        "refunds" to s(0xFFE0F0EE, 0xFF2F7D74, Ic.Undo2),
        "interest" to s(0xFFF6EBCD, 0xFFA07A1F, Ic.PiggyBank),
        "from person" to s(0xFFE6EFE0, 0xFF557A3A, Ic.HandCoins)
    )
    private val fallback = s(0xFFECEFEE, 0xFF5A6663, Ic.CircleDot)

    // Custom categories get the next unused tint, in a stable order.
    private val extra = listOf(
        s(0xFFFCE6D8, 0xFFB5602E, Ic.Tag), s(0xFFDDEBFA, 0xFF2F6DB0, Ic.Tag),
        s(0xFFE7E2F8, 0xFF5E4BA8, Ic.Tag), s(0xFFDDF1F4, 0xFF2B8392, Ic.Tag),
        s(0xFFF6DDEB, 0xFFA3467A, Ic.Tag), s(0xFFE5F0E4, 0xFF4C7A45, Ic.Tag)
    )

    fun of(name: String?): CatStyle {
        val key = name?.trim()?.lowercase() ?: return fallback
        map[key]?.let { return it }
        if (key.isEmpty()) return fallback
        return extra[(key.hashCode() and 0x7fffffff) % extra.size]
    }

    /** Colour used for a category in charts: its deep tone. */
    fun chartColor(name: String?): Color = of(name).tone
}

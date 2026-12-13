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

    private var custom: Map<String, CatStyle> = emptyMap()

    /** Picks up the symbol and colour the person chose for each category. Called whenever categories change. */
    fun refresh(cats: List<Category>) {
        val m = HashMap<String, CatStyle>()
        for (c in cats) {
            if (c.sym <= 0 && c.color <= 0) continue
            val base = auto(c.name)
            val col = CategoryLook.colors.getOrNull(c.color - 1)
            m[c.name.trim().lowercase()] = CatStyle(
                col?.first ?: base.tint, col?.second ?: base.tone,
                CategoryLook.symbols.getOrNull(c.sym - 1) ?: base.icon
            )
        }
        custom = m
    }

    fun of(name: String?): CatStyle {
        val key = name?.trim()?.lowercase() ?: return fallback
        custom[key]?.let { return it }
        return auto(name)
    }

    fun auto(name: String?): CatStyle {
        val key = name?.trim()?.lowercase() ?: return fallback
        map[key]?.let { return it }
        if (key.isEmpty()) return fallback
        return extra[(key.hashCode() and 0x7fffffff) % extra.size]
    }

    /** Colour used for a category in charts: its deep tone. */
    fun chartColor(name: String?): Color = of(name).tone
}

/** Colourful illustrated icon for each symbol in [CategoryLook.symbols] (same order). Streamline, CC BY 4.0, see THIRD_PARTY_NOTICES.md. */
object CategoryArt {
    private val ids: List<Int> = listOf(
        R.drawable.cat_01, R.drawable.cat_02, R.drawable.cat_03, R.drawable.cat_04, R.drawable.cat_05, R.drawable.cat_06,
        R.drawable.cat_07, R.drawable.cat_08, R.drawable.cat_09, R.drawable.cat_10, R.drawable.cat_11, R.drawable.cat_12,
        R.drawable.cat_13, R.drawable.cat_14, R.drawable.cat_15, R.drawable.cat_16, R.drawable.cat_17, R.drawable.cat_18,
        R.drawable.cat_19, R.drawable.cat_20, R.drawable.cat_21, R.drawable.cat_22, R.drawable.cat_23, R.drawable.cat_24,
        R.drawable.cat_25, R.drawable.cat_26, R.drawable.cat_27, R.drawable.cat_28, R.drawable.cat_29, R.drawable.cat_30,
        R.drawable.cat_31, R.drawable.cat_32, R.drawable.cat_33, R.drawable.cat_34, R.drawable.cat_35, R.drawable.cat_36,
        R.drawable.cat_37, R.drawable.cat_38, R.drawable.cat_39, R.drawable.cat_40, R.drawable.cat_41, R.drawable.cat_42,
        R.drawable.cat_43, R.drawable.cat_44, R.drawable.cat_45, R.drawable.cat_46, R.drawable.cat_47, R.drawable.cat_48,
        R.drawable.cat_49, R.drawable.cat_50, R.drawable.cat_51, R.drawable.cat_52, R.drawable.cat_53, R.drawable.cat_54,
        R.drawable.cat_55, R.drawable.cat_56, R.drawable.cat_57, R.drawable.cat_58, R.drawable.cat_59, R.drawable.cat_60
    )

    /** The illustrated version of a line icon, or null if it has none (then the line icon is used). */
    fun forSymbol(icon: Int): Int? {
        val i = CategoryLook.symbols.indexOf(icon)
        return if (i >= 0) ids.getOrNull(i) else null
    }
}

/** What a person can pick from when styling a category. Append only: saved categories store positions in these lists. */
object CategoryLook {
    val symbols: List<Int> = listOf(
        Ic.Utensils, Ic.Coffee, Ic.Pizza, Ic.Salad, Ic.Beer, Ic.Wine, Ic.Cake, Ic.ShoppingCart, Ic.ShoppingBag, Ic.Shirt,
        Ic.House, Ic.Sofa, Ic.Car, Ic.Fuel, Ic.Bus, Ic.TrainFront, Ic.Plane, Ic.Bike, Ic.Truck, Ic.Smartphone,
        Ic.Wifi, Ic.Zap, Ic.Droplets, Ic.Tv, Ic.Clapperboard, Ic.Music, Ic.Gamepad2, Ic.Popcorn, Ic.Gift, Ic.HeartPulse,
        Ic.Pill, Ic.Stethoscope, Ic.Dumbbell, Ic.GraduationCap, Ic.BookOpen, Ic.Baby, Ic.PawPrint, Ic.Wrench, Ic.Hammer, Ic.Scissors,
        Ic.Briefcase, Ic.Laptop, Ic.Landmark, Ic.PiggyBank, Ic.Coins, Ic.Banknote, Ic.TrendingUp, Ic.HandCoins, Ic.Users, Ic.UserRound,
        Ic.ShieldCheck, Ic.Receipt, Ic.Ticket, Ic.Trophy, Ic.Star, Ic.Leaf, Ic.Globe, Ic.Package, Ic.Building2, Ic.Rocket
    )

    /** Soft tint and deep tone pairs. */
    val colors: List<Pair<Color, Color>> = listOf(
        Color(0xFFFCE6D8) to Color(0xFFB5602E), Color(0xFFDDEBFA) to Color(0xFF2F6DB0),
        Color(0xFFF6DDEB) to Color(0xFFA3467A), Color(0xFFE7E2F8) to Color(0xFF5E4BA8),
        Color(0xFFDDF1F4) to Color(0xFF2B8392), Color(0xFFFBE0E0) to Color(0xFFB54848),
        Color(0xFFE5F0E4) to Color(0xFF4C7A45), Color(0xFFF6EBCD) to Color(0xFFA07A1F),
        Color(0xFFDCF0E5) to Color(0xFF2E7A55), Color(0xFFE4EDF1) to Color(0xFF45667A),
        Color(0xFFF4E9DD) to Color(0xFF8C6239), Color(0xFFEDEAE5) to Color(0xFF6B635A)
    )
}

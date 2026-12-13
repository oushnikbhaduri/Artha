/*
 * Artha - Themes.kt
 *
 * Ten colour themes, each with a light and a dark version. A theme is two seed colours (a main colour and an accent);
 * the surfaces, text and lines are mixed from them so every theme stays consistent. Maroon keeps its hand-tuned values.
 * Income green and expense red are the same in every theme.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

object Themes {
    class Seed(val name: String, val note: String, val main: Color, val accent: Color)

    /** Theme ids 1 to 10 map to this list (id - 1). Id 0 is Auto, which follows the time of day. */
    val all = listOf(
        Seed("Maroon", "Warm and traditional", Color(0xFF8B0A0F), Color(0xFFE67E00)),
        Seed("Forest", "Calm and grounded", Color(0xFF1F5C3F), Color(0xFFE0B23F)),
        Seed("Marigold", "Warm and cheerful", Color(0xFFB85C0F), Color(0xFF149E8F)),
        Seed("Indigo", "Focused and serious", Color(0xFF3949AB), Color(0xFFFFB300)),
        Seed("Rose", "Soft and friendly", Color(0xFFA8446F), Color(0xFF3DBE9A)),
        Seed("Slate", "Neutral and professional", Color(0xFF455A64), Color(0xFFA6D820)),
        Seed("Sandstone", "Earthy and quiet", Color(0xFF8A5A3B), Color(0xFF7FA37A)),
        Seed("Mint", "Fresh and light", Color(0xFF14937A), Color(0xFFFF6F91)),
        Seed("Plum", "Rich and premium", Color(0xFF5E2A6B), Color(0xFFFFA882)),
        Seed("Charcoal", "True black on OLED", Color(0xFF30343B), Color(0xFF00BCD4))
    )

    private val cache = HashMap<Int, ArthaColors>()

    fun isDark(colorMode: Int, systemDark: Boolean) = colorMode == 2 || (colorMode == 0 && systemDark)

    fun colors(id: Int, dark: Boolean): ArthaColors = cache.getOrPut(id * 2 + if (dark) 1 else 0) {
        if (id == 1) maroon(dark) else build(all[(id - 1).coerceIn(0, all.size - 1)], dark, amoled = id == 10)
    }

    private val white = Color.White
    private val black = Color.Black

    private fun build(s: Seed, dark: Boolean, amoled: Boolean): ArthaColors {
        val p = s.main
        return if (!dark) ArthaColors(
            dark = false,
            forest900 = lerp(p, black, 0.35f), forest700 = p, forest500 = lerp(p, white, 0.2f),
            forest100 = lerp(p, white, 0.86f), sage50 = lerp(p, white, 0.92f), gold500 = s.accent,
            gold100 = lerp(s.accent, white, 0.8f), bg = lerp(p, white, 0.95f), surface = white, surfaceRaised = white,
            ink900 = lerp(p, black, 0.85f), ink600 = lerp(lerp(p, black, 0.85f), white, 0.35f),
            ink400 = lerp(lerp(p, black, 0.85f), white, 0.6f), line = lerp(p, white, 0.88f),
            income = Color(0xFF2E8B57), spend = Color(0xFFD6403A), warn = Color(0xFFD98A1F), over = Color(0xFFB3261E)
        ) else ArthaColors(
            dark = true,
            forest900 = lerp(p, black, 0.75f), forest700 = lerp(p, black, 0.5f), forest500 = lerp(p, white, 0.55f),
            forest100 = lerp(p, black, 0.7f), sage50 = lerp(p, black, 0.84f), gold500 = s.accent,
            gold100 = lerp(s.accent, black, 0.75f),
            bg = if (amoled) black else lerp(p, black, 0.9f),
            surface = if (amoled) Color(0xFF0E0F11) else lerp(p, black, 0.82f),
            surfaceRaised = if (amoled) Color(0xFF17191C) else lerp(p, black, 0.74f),
            ink900 = lerp(p, white, 0.92f), ink600 = lerp(p, white, 0.72f), ink400 = lerp(p, white, 0.5f),
            line = lerp(p, black, 0.65f),
            income = Color(0xFF6FCF8B), spend = Color(0xFFFF6B6B), warn = Color(0xFFF0A33A), over = Color(0xFFFF8A80)
        )
    }

    /** The original logo palette, tuned by hand. */
    private fun maroon(dark: Boolean) = if (!dark) ArthaColors(
        dark = false,
        forest900 = Color(0xFF5A0A10), forest700 = Color(0xFF8B0A0F), forest500 = Color(0xFFA9302A),
        forest100 = Color(0xFFFBE0CA), sage50 = Color(0xFFFFF1E2), gold500 = Color(0xFFE67E00),
        gold100 = Color(0xFFFCE6C6), bg = Color(0xFFFFF6EB), surface = Color(0xFFFFFCF8),
        surfaceRaised = Color(0xFFFFFFFF), ink900 = Color(0xFF2B1412), ink600 = Color(0xFF6B4A44),
        ink400 = Color(0xFFA08882), line = Color(0xFFF1E0CD), income = Color(0xFF3C7D50),
        spend = Color(0xFFD6403A), warn = Color(0xFFD98A1F), over = Color(0xFFB3261E)
    ) else ArthaColors(
        dark = true,
        forest900 = Color(0xFF45080D), forest700 = Color(0xFF7A1218), forest500 = Color(0xFFE0745E),
        forest100 = Color(0xFF3A1B1A), sage50 = Color(0xFF1F100F), gold500 = Color(0xFFF0942A),
        gold100 = Color(0xFF3A2612), bg = Color(0xFF190D0C), surface = Color(0xFF241413),
        surfaceRaised = Color(0xFF301B19), ink900 = Color(0xFFFBEEE3), ink600 = Color(0xFFD3B9AE),
        ink400 = Color(0xFF9A817A), line = Color(0xFF3A2523), income = Color(0xFF6FCF8B),
        spend = Color(0xFFFF6B6B), warn = Color(0xFFF0A33A), over = Color(0xFFFF8A80)
    )
}

/*
 * Artha - Theme.kt
 *
 * Design tokens: colours (light and dark), typography, radii, motion specs and the Compose theme.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Colour tokens from DESIGN.md, section 3. */
@Immutable
data class ArthaColors(
    val dark: Boolean,
    val forest900: Color, val forest700: Color, val forest500: Color, val forest100: Color,
    val sage50: Color, val gold500: Color, val gold100: Color,
    val bg: Color, val surface: Color, val surfaceRaised: Color,
    val ink900: Color, val ink600: Color, val ink400: Color, val line: Color,
    val income: Color, val spend: Color, val warn: Color, val over: Color
)

// Palette taken from the Artha logo: deep maroon, saffron and warm cream.
// (Field names keep their "forest" prefix from the first design pass; the values are now maroon.)
val LightColors = ArthaColors(
    dark = false,
    forest900 = Color(0xFF5A0A10), forest700 = Color(0xFF8B0A0F), forest500 = Color(0xFFA9302A),
    forest100 = Color(0xFFFBE0CA), sage50 = Color(0xFFFFF1E2), gold500 = Color(0xFFE67E00),
    gold100 = Color(0xFFFCE6C6), bg = Color(0xFFFFF6EB), surface = Color(0xFFFFFCF8),
    surfaceRaised = Color(0xFFFFFFFF), ink900 = Color(0xFF2B1412), ink600 = Color(0xFF6B4A44),
    ink400 = Color(0xFFA08882), line = Color(0xFFF1E0CD), income = Color(0xFF3C7D50),
    spend = Color(0xFFD2693F), warn = Color(0xFFD98A1F), over = Color(0xFFB3261E)
)

val DarkColors = ArthaColors(
    dark = true,
    forest900 = Color(0xFF45080D), forest700 = Color(0xFF7A1218), forest500 = Color(0xFFE0745E),
    forest100 = Color(0xFF3A1B1A), sage50 = Color(0xFF1F100F), gold500 = Color(0xFFF0942A),
    gold100 = Color(0xFF3A2612), bg = Color(0xFF190D0C), surface = Color(0xFF241413),
    surfaceRaised = Color(0xFF301B19), ink900 = Color(0xFFFBEEE3), ink600 = Color(0xFFD3B9AE),
    ink400 = Color(0xFF9A817A), line = Color(0xFF3A2523), income = Color(0xFF6FCF8B),
    spend = Color(0xFFF08A5D), warn = Color(0xFFF0A33A), over = Color(0xFFF07468)
)

val LocalArtha = staticCompositionLocalOf { LightColors }
val LocalReduceMotion = staticCompositionLocalOf { false }

object Artha {
    val c: ArthaColors
        @Composable @ReadOnlyComposable get() = LocalArtha.current
}

/** Corner radii, DESIGN.md 5.2 */
object Radius {
    val xs = 8.dp
    val s = 12.dp
    val m = 18.dp
    val l = 24.dp
    val xl = 32.dp
}

/** Motion tokens, DESIGN.md 7.1 */
object Motion {
    fun <T> soft(): SpringSpec<T> = spring(dampingRatio = 0.85f, stiffness = 380f)
    fun <T> lively(): SpringSpec<T> = spring(dampingRatio = 0.7f, stiffness = 500f)
    fun <T> gentle(): SpringSpec<T> = spring(dampingRatio = 1.0f, stiffness = 200f)
    const val XS = 90
    const val S = 180
    const val M = 280
    const val L = 450
    const val XL = 700
    const val STAGGER = 35
}

fun computeReduceMotion(ctx: Context): Boolean {
    val scale = Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
    return scale == 0f || pm.isPowerSaveMode
}

val Manrope = FontFamily(
    Font(R.font.manrope_regular, FontWeight.Normal),
    Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_semibold, FontWeight.SemiBold),
    Font(R.font.manrope_bold, FontWeight.Bold),
    Font(R.font.manrope_extrabold, FontWeight.ExtraBold)
)

/** Type scale, DESIGN.md section 4. Amount styles use tabular figures. */
object ArthaType {
    private const val TNUM = "tnum"
    val display = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 40.sp, lineHeight = 44.sp, letterSpacing = (-0.4).sp, fontFeatureSettings = TNUM)
    val amountL = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.3).sp, fontFeatureSettings = TNUM)
    val title = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp)
    val amountM = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 24.sp, fontFeatureSettings = TNUM)
    val bodyStrong = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp)
    val body = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 21.sp)
    val amountS = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp, fontFeatureSettings = TNUM)
    val label = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.13.sp)
    val overline = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.66.sp)
}

private fun materialTypography(): Typography {
    val b = Typography()
    return Typography(
        displayLarge = b.displayLarge.copy(fontFamily = Manrope), displayMedium = b.displayMedium.copy(fontFamily = Manrope),
        displaySmall = b.displaySmall.copy(fontFamily = Manrope), headlineLarge = b.headlineLarge.copy(fontFamily = Manrope),
        headlineMedium = b.headlineMedium.copy(fontFamily = Manrope), headlineSmall = b.headlineSmall.copy(fontFamily = Manrope),
        titleLarge = b.titleLarge.copy(fontFamily = Manrope), titleMedium = b.titleMedium.copy(fontFamily = Manrope),
        titleSmall = b.titleSmall.copy(fontFamily = Manrope), bodyLarge = b.bodyLarge.copy(fontFamily = Manrope),
        bodyMedium = b.bodyMedium.copy(fontFamily = Manrope), bodySmall = b.bodySmall.copy(fontFamily = Manrope),
        labelLarge = b.labelLarge.copy(fontFamily = Manrope), labelMedium = b.labelMedium.copy(fontFamily = Manrope),
        labelSmall = b.labelSmall.copy(fontFamily = Manrope)
    )
}

@Composable
fun ArthaTheme(content: @Composable () -> Unit) {
    val mode = Store.themeMode
    val dark = when (mode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    val c = if (dark) DarkColors else LightColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.forest500, onPrimary = Color.White, primaryContainer = c.forest100, onPrimaryContainer = c.ink900,
            secondary = c.gold500, background = c.bg, onBackground = c.ink900, surface = c.surface, onSurface = c.ink900,
            surfaceVariant = c.sage50, onSurfaceVariant = c.ink600, outline = c.line, outlineVariant = c.line,
            surfaceContainerHigh = c.surfaceRaised, surfaceContainer = c.surface, error = c.over
        )
    } else {
        lightColorScheme(
            primary = c.forest700, onPrimary = Color.White, primaryContainer = c.forest100, onPrimaryContainer = c.forest900,
            secondary = c.gold500, background = c.bg, onBackground = c.ink900, surface = c.surface, onSurface = c.ink900,
            surfaceVariant = c.sage50, onSurfaceVariant = c.ink600, outline = c.line, outlineVariant = c.line,
            surfaceContainerHigh = c.surfaceRaised, surfaceContainer = c.surface, error = c.over
        )
    }
    CompositionLocalProvider(LocalArtha provides c) {
        MaterialTheme(colorScheme = scheme, typography = materialTypography(), content = content)
    }
}

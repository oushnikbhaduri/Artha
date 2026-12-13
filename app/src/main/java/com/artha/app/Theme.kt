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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import kotlinx.coroutines.delay
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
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

// Four palettes, one for each part of the day. Field names keep their "forest" prefix from the first design pass:
// forest900/700 are the header band, forest500 the accent on dark surfaces, forest100 a soft tint,
// gold500/100 the highlight colour (add button, progress). Income is always green and spend always red.
object Palettes {
    /** Morning: clear sky blue with sun yellow. */
    val Sky = ArthaColors(
        dark = false,
        forest900 = Color(0xFF174E80), forest700 = Color(0xFF2672B5), forest500 = Color(0xFF3F8BD0),
        forest100 = Color(0xFFDCEBF9), sage50 = Color(0xFFEAF3FB), gold500 = Color(0xFFFFC145),
        gold100 = Color(0xFFFFF0CC), bg = Color(0xFFF2F8FD), surface = Color(0xFFFFFFFF),
        surfaceRaised = Color(0xFFFFFFFF), ink900 = Color(0xFF12263A), ink600 = Color(0xFF4A5F75),
        ink400 = Color(0xFF8497AB), line = Color(0xFFDDE8F3), income = Color(0xFF2E8B57),
        spend = Color(0xFFD6403A), warn = Color(0xFFD98A1F), over = Color(0xFFB3261E)
    )

    /** Afternoon: deep ocean teal with coral. */
    val Ocean = ArthaColors(
        dark = false,
        forest900 = Color(0xFF0A545B), forest700 = Color(0xFF0E7C86), forest500 = Color(0xFF2A9AA5),
        forest100 = Color(0xFFD5EEF0), sage50 = Color(0xFFE6F4F5), gold500 = Color(0xFFFF7A59),
        gold100 = Color(0xFFFFE0D6), bg = Color(0xFFF0F8F9), surface = Color(0xFFFFFFFF),
        surfaceRaised = Color(0xFFFFFFFF), ink900 = Color(0xFF0F2A2D), ink600 = Color(0xFF436468),
        ink400 = Color(0xFF86A2A5), line = Color(0xFFD8E9EB), income = Color(0xFF2E8B57),
        spend = Color(0xFFD6403A), warn = Color(0xFFD98A1F), over = Color(0xFFB3261E)
    )

    /** Evening: dusk violet with rose pink. */
    val Dusk = ArthaColors(
        dark = false,
        forest900 = Color(0xFF3F2A73), forest700 = Color(0xFF5B3FA0), forest500 = Color(0xFF7A5CC4),
        forest100 = Color(0xFFE7DFF6), sage50 = Color(0xFFF0EAFA), gold500 = Color(0xFFFF8FA3),
        gold100 = Color(0xFFFFE1E7), bg = Color(0xFFF6F2FB), surface = Color(0xFFFFFFFF),
        surfaceRaised = Color(0xFFFFFFFF), ink900 = Color(0xFF241A38), ink600 = Color(0xFF5B4E75),
        ink400 = Color(0xFF9488AA), line = Color(0xFFE5DDF0), income = Color(0xFF2E8B57),
        spend = Color(0xFFD6403A), warn = Color(0xFFD98A1F), over = Color(0xFFB3261E)
    )

    /** Night: midnight navy with moon gold. */
    val Midnight = ArthaColors(
        dark = true,
        forest900 = Color(0xFF0A1226), forest700 = Color(0xFF1B2B4D), forest500 = Color(0xFF9DB8F5),
        forest100 = Color(0xFF1B2744), sage50 = Color(0xFF0E1630), gold500 = Color(0xFFF2C14E),
        gold100 = Color(0xFF3A3012), bg = Color(0xFF0A1020), surface = Color(0xFF131C33),
        surfaceRaised = Color(0xFF1A2542), ink900 = Color(0xFFE8EDF7), ink600 = Color(0xFFB4BFD6),
        ink400 = Color(0xFF7A88A6), line = Color(0xFF25314F), income = Color(0xFF6FCF8B),
        spend = Color(0xFFFF6B6B), warn = Color(0xFFF0A33A), over = Color(0xFFFF8A80)
    )

    val names = listOf("Auto", "Sky", "Ocean", "Dusk", "Midnight")

    /** 1 = Sky (5 am to 11 am), 2 = Ocean (11 am to 4 pm), 3 = Dusk (4 pm to 8 pm), 4 = Midnight (8 pm to 5 am). */
    fun forHour(hour: Int = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)): Int = when (hour) {
        in 5..10 -> 1
        in 11..15 -> 2
        in 16..19 -> 3
        else -> 4
    }

    fun of(index: Int): ArthaColors = when (index) { 1 -> Sky; 2 -> Ocean; 3 -> Dusk; else -> Midnight }

    fun mix(a: ArthaColors, b: ArthaColors, t: Float) = ArthaColors(
        dark = if (t < 0.5f) a.dark else b.dark,
        forest900 = lerp(a.forest900, b.forest900, t), forest700 = lerp(a.forest700, b.forest700, t),
        forest500 = lerp(a.forest500, b.forest500, t), forest100 = lerp(a.forest100, b.forest100, t),
        sage50 = lerp(a.sage50, b.sage50, t), gold500 = lerp(a.gold500, b.gold500, t), gold100 = lerp(a.gold100, b.gold100, t),
        bg = lerp(a.bg, b.bg, t), surface = lerp(a.surface, b.surface, t), surfaceRaised = lerp(a.surfaceRaised, b.surfaceRaised, t),
        ink900 = lerp(a.ink900, b.ink900, t), ink600 = lerp(a.ink600, b.ink600, t), ink400 = lerp(a.ink400, b.ink400, t),
        line = lerp(a.line, b.line, t), income = lerp(a.income, b.income, t), spend = lerp(a.spend, b.spend, t),
        warn = lerp(a.warn, b.warn, t), over = lerp(a.over, b.over, t)
    )
}

val LightColors = Palettes.Sky
val DarkColors = Palettes.Midnight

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
    // Theme 0 (Auto) follows the clock; 1 to 10 pin a theme in light or dark. Changes fade over about a second.
    var autoIdx by remember { mutableIntStateOf(Palettes.forHour()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); autoIdx = Palettes.forHour() } }
    val systemDark = isSystemInDarkTheme()
    val target = if (Store.themeId in 1..Themes.all.size) Themes.colors(Store.themeId, Themes.isDark(Store.colorMode, systemDark))
    else Palettes.of(autoIdx)
    val reduce = LocalReduceMotion.current
    var from by remember { mutableStateOf(target) }
    var to by remember { mutableStateOf(target) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(target) {
        if (target != to) {
            from = Palettes.mix(from, to, progress.value)
            to = target
            progress.snapTo(0f)
            progress.animateTo(1f, tween(if (reduce) 0 else 900))
        }
    }
    val c = Palettes.mix(from, to, progress.value)
    val dark = c.dark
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

/*
 * Artha - Living.kt
 *
 * Small, gentle, always-on motion that makes the app feel alive: breathing, swaying, floating and the
 * sky behind the Home greeting. Everything here stands still when the person asks for reduced motion.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/** Slowly grows and shrinks, like breathing. */
fun Modifier.breathe(amount: Float = 0.03f, periodMs: Int = 3200): Modifier = composed {
    if (LocalReduceMotion.current) {
        this
    } else {
        val t = rememberInfiniteTransition(label = "breathe")
        val s by t.animateFloat(
            1f, 1f + amount, infiniteRepeatable(tween(periodMs, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b"
        )
        this.graphicsLayer { scaleX = s; scaleY = s }
    }
}

/** Rocks a little from side to side, pivoting near the bottom, like a plant in a breeze. */
fun Modifier.sway(degrees: Float = 2f, periodMs: Int = 4200): Modifier = composed {
    if (LocalReduceMotion.current) {
        this
    } else {
        val t = rememberInfiniteTransition(label = "sway")
        val a by t.animateFloat(
            -degrees, degrees, infiniteRepeatable(tween(periodMs, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "a"
        )
        this.graphicsLayer { rotationZ = a; transformOrigin = TransformOrigin(0.5f, 0.92f) }
    }
}

/** Floats up and down by [dp] density-independent pixels. */
fun Modifier.floaty(dp: Float = 4f, periodMs: Int = 3600): Modifier = composed {
    if (LocalReduceMotion.current) {
        this
    } else {
        val t = rememberInfiniteTransition(label = "floaty")
        val y by t.animateFloat(
            -dp, dp, infiniteRepeatable(tween(periodMs, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "y"
        )
        this.graphicsLayer { translationY = y * density }
    }
}

private val StarX = floatArrayOf(0.06f, 0.14f, 0.23f, 0.31f, 0.42f, 0.5f, 0.58f, 0.66f, 0.74f, 0.81f, 0.9f, 0.95f, 0.36f, 0.18f)
private val StarY = floatArrayOf(0.22f, 0.58f, 0.12f, 0.44f, 0.18f, 0.7f, 0.3f, 0.14f, 0.5f, 0.66f, 0.2f, 0.42f, 0.8f, 0.82f)

/**
 * A soft sky behind the greeting: a sun drifting with the day and a few clouds in the daytime, a low glow at dusk,
 * and twinkling stars with a moon at night. [alpha] fades it out as the header collapses.
 */
fun Modifier.livingSky(hour: Int, alpha: Float): Modifier = composed {
    val reduce = LocalReduceMotion.current
    val clock = if (reduce) null else rememberInfiniteTransition(label = "sky")
    val tState = clock?.animateFloat(0f, 1f, infiniteRepeatable(tween(24_000, easing = LinearEasing)), label = "t")
    drawBehind {
        val t = tState?.value ?: 0.25f
        if (alpha > 0.01f) drawSky(hour, t, alpha)
    }
}

private fun DrawScope.drawSky(hour: Int, t: Float, a: Float) {
    val w = size.width
    val h = size.height
    val night = hour !in 5..18
    val pulse = (1f + 0.06f * sin(2 * PI * 2 * t)).toFloat()
    if (night) {
        for (i in StarX.indices) {
            val twinkle = 0.5f + 0.5f * sin(2 * PI * (3 + i % 5) * t + i).toFloat()
            drawCircle(
                Color.White.copy(alpha = (0.15f + 0.6f * twinkle) * a), (1f + (i % 3) * 0.5f).dp.toPx(),
                Offset(StarX[i] * w, StarY[i] * h * 0.8f)
            )
        }
        val c = Offset(w * 0.68f, h * 0.3f)
        drawCircle(Color(0xFFFFF3D0).copy(alpha = 0.07f * a), 46.dp.toPx() * pulse, c)
        drawCircle(Color(0xFFFFF3D0).copy(alpha = 0.10f * a), 30.dp.toPx() * pulse, c)
        drawCircle(Color(0xFFFFF3D0).copy(alpha = 0.30f * a), 12.dp.toPx(), c)
        return
    }
    val (sunY, tint) = when (hour) {
        in 5..8 -> 0.5f to Color(0xFFFFE0A0)
        in 9..16 -> 0.28f to Color(0xFFFFF0B8)
        else -> 0.62f to Color(0xFFFFB27A)
    }
    val drift = (6.0 * sin(2 * PI * t)).toFloat().dp.toPx()
    val sun = Offset(w * 0.68f + drift, h * sunY)
    drawCircle(tint.copy(alpha = 0.07f * a), 64.dp.toPx() * pulse, sun)
    drawCircle(tint.copy(alpha = 0.10f * a), 44.dp.toPx() * pulse, sun)
    drawCircle(tint.copy(alpha = 0.16f * a), 28.dp.toPx() * pulse, sun)
    drawCircle(tint.copy(alpha = 0.34f * a), 14.dp.toPx(), sun)
    cloud(t, 1, 0.1f, 0.22f * h, 54f, 0.12f * a)
    cloud(t, 2, 0.55f, 0.52f * h, 38f, 0.09f * a)
    cloud(t, 1, 0.8f, 0.78f * h, 46f, 0.07f * a)
}

private fun DrawScope.cloud(t: Float, speed: Int, offset: Float, y: Float, widthDp: Float, alpha: Float) {
    val cw = widthDp.dp.toPx()
    val x = ((speed * t + offset) % 1f) * (size.width + cw * 2) - cw
    val col = Color.White.copy(alpha = alpha)
    val ch = cw * 0.34f
    drawRoundRect(col, Offset(x, y), Size(cw, ch), CornerRadius(ch / 2))
    drawCircle(col, ch * 0.62f, Offset(x + cw * 0.34f, y))
    drawCircle(col, ch * 0.82f, Offset(x + cw * 0.58f, y - ch * 0.1f))
}

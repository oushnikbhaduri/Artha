/*
 * Artha - Skeleton.kt
 *
 * Loading placeholders: shimmering grey shapes shaped like the real screen, with a thin progress line on top.
 * Artha's data is local, so they only show for a moment the first time a screen opens in a session.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** A grey block with a soft highlight sweeping across it. Holds still when reduced motion is on. */
@Composable
fun SkeletonBlock(modifier: Modifier, shape: Shape = RoundedCornerShape(Radius.s)) {
    val c = Artha.c
    val reduce = LocalReduceMotion.current
    val base = c.ink400.copy(alpha = if (c.dark) 0.22f else 0.16f)
    val glow = c.ink400.copy(alpha = if (c.dark) 0.38f else 0.30f)
    val x = if (reduce) 0.5f else {
        val t = rememberInfiniteTransition(label = "shimmer")
        val v by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart), label = "x")
        v
    }
    Box(
        modifier.clip(shape).background(
            Brush.horizontalGradient(
                0f to base, (x - 0.15f).coerceIn(0f, 1f) to base, x to glow, (x + 0.15f).coerceIn(0f, 1f) to base, 1f to base
            )
        )
    )
}

/** What the list screens look like while they load: a summary card and a column of rows. */
@Composable
fun ScreenSkeleton() {
    val c = Artha.c
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 28.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            SkeletonBlock(Modifier.fillMaxWidth().height(96.dp), RoundedCornerShape(Radius.l))
            SkeletonBlock(Modifier.width(110.dp).height(14.dp))
            repeat(5) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SkeletonBlock(Modifier.size(44.dp), CircleShape)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SkeletonBlock(Modifier.fillMaxWidth(0.55f).height(14.dp))
                        SkeletonBlock(Modifier.fillMaxWidth(0.35f).height(11.dp))
                    }
                    SkeletonBlock(Modifier.width(64.dp).height(16.dp))
                }
            }
        }
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth().height(2.dp), color = c.accent, trackColor = Color.Transparent
        )
    }
}

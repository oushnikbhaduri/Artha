/*
 * Artha - Frame.kt
 *
 * Screen scaffolding: gradient header band, collapsing header, phone-tilt sensor and the floating bottom navigation bar.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.currentCompositeKeyHash
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.util.Random

/** Green gradient header with a fine grain, DESIGN.md 9.1. */
@Composable
fun HeaderBand(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val c = Artha.c
    val gx = remember { val r = Random(7); FloatArray(900) { r.nextFloat() } }
    val gy = remember { val r = Random(11); FloatArray(900) { r.nextFloat() } }
    Box(
        modifier
            .background(Brush.linearGradient(listOf(c.forest700, c.forest900)))
            .drawBehind {
                val grain = Color.White.copy(alpha = 0.035f)
                for (i in gx.indices) drawCircle(grain, 1.2f, Offset(gx[i] * size.width, gy[i] * size.height))
            }
            .clipToBounds(),
        content = content
    )
}

/**
 * Header band with the content panel sliding over it. If [headerMin] is smaller than [headerMax] the header
 * collapses as the list scrolls, and [header] receives the collapse progress (0 = open, 1 = collapsed).
 */
@Composable
fun ScreenFrame(
    headerMax: Dp, headerMin: Dp = headerMax,
    header: @Composable BoxScope.(progress: Float) -> Unit,
    skeleton: Boolean = true,
    content: @Composable () -> Unit
) {
    val c = Artha.c
    val density = LocalDensity.current
    // The first time a screen opens in a session, show placeholders for a moment before the real content.
    val screenKey = "skeleton-" + currentCompositeKeyHash
    val showSkeleton = skeleton && remember { Store.entered.add(screenKey) }
    var loading by remember { mutableStateOf(showSkeleton) }
    if (showSkeleton) androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(320); loading = false }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val maxPx = with(density) { headerMax.toPx() }
    val minPx = with(density) { headerMin.toPx() }
    var h by remember(maxPx, minPx) { mutableFloatStateOf(maxPx) }
    val conn = remember(maxPx, minPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y >= 0f || h <= minPx) return Offset.Zero
                val nh = (h + available.y).coerceAtLeast(minPx)
                val used = nh - h
                h = nh
                return Offset(0f, used)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y <= 0f || h >= maxPx) return Offset.Zero
                val nh = (h + available.y).coerceAtMost(maxPx)
                val used = nh - h
                h = nh
                return Offset(0f, used)
            }
        }
    }
    val progress = if (maxPx <= minPx) 0f else ((maxPx - h) / (maxPx - minPx)).coerceIn(0f, 1f)
    val hDp = with(density) { h.toDp() }
    val corner = (Radius.xl.value * (1f - progress)).dp
    val panelShape = RoundedCornerShape(topStart = corner, topEnd = corner)

    Box(Modifier.fillMaxSize().background(c.bg).nestedScroll(conn)) {
        HeaderBand(Modifier.fillMaxWidth().height(hDp + statusTop + 40.dp)) {
            Box(Modifier.fillMaxWidth().padding(top = statusTop).height(hDp)) { header(progress) }
        }
        Box(
            Modifier.fillMaxSize().padding(top = hDp + statusTop)
                .elev(2, panelShape).clip(panelShape).background(c.bg)
            ) {
            androidx.compose.animation.Crossfade(loading, animationSpec = androidx.compose.animation.core.tween(Motion.S), label = "skeleton") { l ->
                if (l) ScreenSkeleton() else content()
            }
        }
    }
}

/** A secondary screen: compact header with a back arrow and a title. */
@Composable
fun SubScreen(title: String, onBack: (() -> Unit)?, skeleton: Boolean = true, content: @Composable () -> Unit) {
    ScreenFrame(
        headerMax = 72.dp, skeleton = skeleton,
        header = {
            Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    CircleIconButton(Ic.ArrowLeft, "Back", onBack)
                    Spacer(Modifier.width(12.dp))
                } else {
                    Spacer(Modifier.width(4.dp))
                }
                Text(title, style = ArthaType.title, color = Color.White)
            }
        },
        content = content
    )
}

// ------------------------------------------------------------------ phone tilt

/** Slow, gentle tilt from the phone's rotation sensor, in the range -1..1 on each axis. */
@Composable
fun rememberTilt(enabled: Boolean): State<Offset> {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val tilt = remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(enabled, owner) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = if (enabled) sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) else null
        val rot = FloatArray(9)
        val ori = FloatArray(3)
        var bx = Float.NaN
        var by = Float.NaN
        var fx = 0f
        var fy = 0f
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rot, e.values)
                SensorManager.getOrientation(rot, ori)
                if (bx.isNaN()) { bx = ori[1]; by = ori[2] }
                // The baseline follows the resting posture slowly, so only movement tilts the card.
                bx += (ori[1] - bx) * 0.01f
                by += (ori[2] - by) * 0.01f
                val px = ((ori[1] - bx) / 0.3f).coerceIn(-1f, 1f)
                val py = ((ori[2] - by) / 0.3f).coerceIn(-1f, 1f)
                fx += (px - fx) * 0.1f
                fy += (py - fy) * 0.1f
                tilt.value = Offset(fx, fy)
            }

            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        var registered = false
        fun start() {
            if (sensor != null && !registered) { sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI); registered = true }
        }
        fun stop() {
            if (registered) { sm.unregisterListener(listener); registered = false }
        }
        val obs = LifecycleEventObserver { _, ev ->
            when (ev) {
                Lifecycle.Event.ON_RESUME -> start()
                Lifecycle.Event.ON_PAUSE -> stop()
                else -> {}
            }
        }
        owner.lifecycle.addObserver(obs)
        if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) start()
        onDispose { owner.lifecycle.removeObserver(obs); stop(); tilt.value = Offset.Zero }
    }
    return tilt
}

// ------------------------------------------------------------------ bottom navigation

/** Floating bar, DESIGN.md 9.12. Slightly translucent; the active tab has a sliding pill. */
@Composable
fun ArthaNavBar(selected: Int, onSelect: (Int) -> Unit, reviewCount: Int, modifier: Modifier = Modifier) {
    val c = Artha.c
    val shape = RoundedCornerShape(Radius.xl)
    val items = listOf(Ic.House to "Home", Ic.Inbox to "Review", Ic.ChartPie to "Analysis", Ic.List to "Transactions")
    BoxWithConstraints(
        modifier.padding(horizontal = 16.dp).fillMaxWidth().height(72.dp)
            .elev(2, shape).clip(shape).background(c.surface.copy(alpha = 0.95f))
            .border(1.dp, c.line, shape).padding(8.dp)
    ) {
        val slot = maxWidth / items.size
        val x by animateDpAsState(slot * selected, Motion.soft(), label = "navpill")
        Box(Modifier.offset(x = x).width(slot).fillMaxHeight().clip(RoundedCornerShape(Radius.l)).background(c.forest100))
        Row(Modifier.fillMaxSize()) {
            items.forEachIndexed { i, (icon, label) ->
                val tint = if (i == selected) c.accent else c.ink400
                Column(
                    Modifier.weight(1f).fillMaxHeight().pressable(onClick = { onSelect(i) }),
                    verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box {
                        Icon(painterResource(icon), label, Modifier.size(24.dp), tint = tint)
                        if (i == 1 && reviewCount > 0) {
                            Box(
                                Modifier.align(Alignment.TopEnd).offset(x = 10.dp, y = (-6).dp).defaultMinSize(16.dp, 16.dp)
                                    .clip(CircleShape).background(c.gold500).padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(if (reviewCount > 99) "99+" else "$reviewCount", fontSize = 10.sp, color = c.forest900,
                                    style = ArthaType.overline)
                            }
                        }
                    }
                    Text(label, style = ArthaType.label.copy(fontSize = 11.sp), color = tint, maxLines = 1)
                }
            }
        }
    }
}

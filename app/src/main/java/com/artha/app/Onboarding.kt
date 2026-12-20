/*
 * Artha - Onboarding.kt
 *
 * First-run flow: welcome, how it works, privacy, asking the user's name, and the permission checklist
 * (SMS, notifications, background running). Pages slide, items rise in one after another, and every permission
 * card ticks over when allowed. Motion is reduced when the system asks for it.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay

private const val PAGES = 5

/** Items on a page rise and fade in one after another. */
@Composable
private fun Modifier.rise(trigger: Any, index: Int): Modifier {
    val reduce = LocalReduceMotion.current
    val a = remember(trigger) { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(trigger) {
        if (!reduce) {
            delay(120L + index * 70L)
            a.animateTo(1f, Motion.soft())
        }
    }
    return this.graphicsLayer { alpha = a.value.coerceIn(0f, 1f); translationY = (1f - a.value) * 56f }
}

@Composable
fun Onboarding(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val c = Artha.c
    val owner = LocalLifecycleOwner.current
    var page by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf(Prefs(ctx).name) }
    var tick by remember { mutableIntStateOf(0) }

    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val smsOk = remember(tick) {
        ctx.checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED &&
            ctx.checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
    }
    val notifOk = remember(tick) {
        Build.VERSION.SDK_INT < 33 || ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
    val batteryOk = remember(tick) {
        (ctx.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(ctx.packageName)
    }
    val smsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    fun finish() {
        val p = Prefs(ctx)
        p.name = name.trim()
        p.onboarded = true
        onDone()
    }

    BackHandler(enabled = page > 0) { page-- }

    val headerH by animateDpAsState(
        when (page) { 0 -> 400.dp; 3 -> 210.dp; else -> 290.dp }, Motion.soft(), label = "onboard-header"
    )

    Column(Modifier.fillMaxSize().background(c.bg).imePadding()) {
        HeaderBand(
            Modifier.fillMaxWidth().height(headerH).clip(RoundedCornerShape(bottomStart = Radius.xl, bottomEnd = Radius.xl))
        ) {
            Hero(page)
            if (page > 0) {
                CircleIconButton(Ic.ArrowLeft, "Back", { page-- }, Modifier.statusBarsPadding().padding(16.dp).align(Alignment.TopStart))
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            AnimatedContent(
                targetState = page, label = "onboard-page", modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    val fwd = targetState > initialState
                    (slideInHorizontally(Motion.soft()) { if (fwd) it else -it } + fadeIn(tween(Motion.M))) togetherWith
                        (slideOutHorizontally(Motion.soft()) { if (fwd) -it / 3 else it / 3 } + fadeOut(tween(Motion.S)))
                }
            ) { p ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 24.dp)) {
                    when (p) {
                        0 -> {
                            Text("Welcome to Artha", Modifier.rise(p, 0), style = ArthaType.display.copy(fontSize = ArthaType.title.fontSize * 1.35f), color = c.ink900)
                            Spacer(Modifier.height(4.dp))
                            Text("अर्थ  ·  money, calmly", Modifier.rise(p, 1), style = ArthaType.bodyStrong, color = c.gold500)
                            Spacer(Modifier.height(14.dp))
                            Text(
                                "A quiet place for your money. Artha gathers your bank messages and helps you sort them in a couple of minutes a day.",
                                Modifier.rise(p, 2), style = ArthaType.body, color = c.ink600
                            )
                        }
                        1 -> {
                            Text("How it works", Modifier.rise(p, 0), style = ArthaType.title, color = c.ink900)
                            Spacer(Modifier.height(18.dp))
                            StepRow(p, 1, Ic.MessageSquareText, "Artha notices bank messages", "Each bank SMS is read on your phone and set aside in a quiet queue.")
                            StepRow(p, 2, Ic.Inbox, "You review once a day", "At a time you pick, swipe through the cards, adjust anything and approve.")
                            StepRow(p, 3, Ic.ChartPie, "Insights build themselves", "Approved entries become your history, charts and budgets.")
                        }
                        2 -> {
                            Text("Private by design", Modifier.rise(p, 0), style = ArthaType.title, color = c.ink900)
                            Spacer(Modifier.height(18.dp))
                            StepRow(p, 1, Ic.ShieldCheck, "Stays on your phone", "Your transactions are never uploaded anywhere.")
                            StepRow(p, 2, Ic.UserRound, "No account, no sign-in", "Nothing to register. Nobody else can see your data.")
                            StepRow(p, 3, Ic.Download, "Updates only", "Artha goes online just to check for new versions of itself.")
                        }
                        3 -> {
                            Text("What should we call you?", Modifier.rise(p, 0), style = ArthaType.title, color = c.ink900)
                            Spacer(Modifier.height(8.dp))
                            Text("A first name is perfect. It stays on this phone, and you can change it any time in Settings.", Modifier.rise(p, 1), style = ArthaType.body, color = c.ink600)
                            Spacer(Modifier.height(20.dp))
                            Box(Modifier.rise(p, 2)) { ArthaField(name, { name = it.take(30) }, "Your name") }
                        }
                        else -> {
                            Text("Two quick permissions", Modifier.rise(p, 0), style = ArthaType.title, color = c.ink900)
                            Spacer(Modifier.height(8.dp))
                            Text("Tap Allow on each card. You stay in control and can change these later.", Modifier.rise(p, 1), style = ArthaType.body, color = c.ink600)
                            Spacer(Modifier.height(18.dp))
                            PermCard(
                                Modifier.rise(p, 2), Ic.MessageSquareText, "Read bank messages",
                                "So Artha can notice transactions as they arrive. Only bank-style messages are used.", smsOk, false
                            ) { smsLauncher.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)) }
                            Spacer(Modifier.height(12.dp))
                            PermCard(
                                Modifier.rise(p, 3), Ic.Bell, "Daily reminder",
                                "A gentle nudge at your review time, and when new messages are waiting.", notifOk, false
                            ) { if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                            Spacer(Modifier.height(12.dp))
                            PermCard(
                                Modifier.rise(p, 4), Ic.Sparkles, "Keep running in the background",
                                "Optional. Helps phones that close apps to still catch every message.", batteryOk, true
                            ) {
                                ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                            if (!smsOk) {
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    "Without message access Artha can't catch transactions by itself. You can still add them by hand and allow it later in Settings.",
                                    Modifier.rise(p, 5), style = ArthaType.label, color = c.ink400
                                )
                            }
                        }
                    }
                }
            }
        }

        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 16.dp, top = 8.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.Center) {
                repeat(PAGES) { i ->
                    val w by animateDpAsState(if (i == page) 28.dp else 8.dp, Motion.soft(), label = "dot")
                    Box(Modifier.padding(horizontal = 3.dp).height(8.dp).width(w).clip(CircleShape).background(if (i == page) c.gold500 else c.line))
                }
            }
            when (page) {
                0 -> ArthaButton("Get started", { page++ }, Modifier.fillMaxWidth(), icon = Ic.ChevronRight)
                PAGES - 1 -> ArthaButton("Start using Artha", { finish() }, Modifier.fillMaxWidth(), icon = Ic.Check)
                else -> ArthaButton("Continue", { page++ }, Modifier.fillMaxWidth())
            }
        }
    }
}

/** The artwork in the header: the logo on the first page, a glowing icon on the others. */
@Composable
private fun Hero(page: Int) {
    val reduce = LocalReduceMotion.current
    val inf = rememberInfiniteTransition(label = "hero")
    val pulse by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(3000, easing = LinearEasing)), label = "pulse")
    val float by inf.animateFloat(-1f, 1f, infiniteRepeatable(tween(3400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "float")
    val gold = Artha.c.gold500
    Box(Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2, size.height / 2)
            for (k in 0..2) {
                val t = if (reduce) 0.5f else (pulse + k / 3f) % 1f
                drawCircle(
                    Color.White.copy(alpha = (1f - t) * 0.20f), radius = 70.dp.toPx() + t * 120.dp.toPx(),
                    center = center, style = Stroke(1.5.dp.toPx())
                )
            }
            drawCircle(gold.copy(alpha = 0.16f), radius = 96.dp.toPx(), center = center)
        }
        AnimatedContent(
            targetState = page, label = "hero-art",
            transitionSpec = { (scaleIn(Motion.lively(), initialScale = 0.6f) + fadeIn()) togetherWith fadeOut(tween(Motion.S)) }
        ) { p ->
            val dy = if (reduce) 0f else float * 6f
            if (p == 0) {
                Image(
                    painterResource(R.drawable.artha_logo), "Artha logo",
                    Modifier.size(150.dp).graphicsLayer { translationY = dy * density }.sway(2.2f).breathe(0.025f).clip(RoundedCornerShape(36.dp))
                )
            } else {
                val icon = when (p) { 1 -> Ic.Sparkles; 2 -> Ic.ShieldCheck; 3 -> Ic.UserRound; else -> Ic.Bell }
                Box(
                    Modifier.size(104.dp).graphicsLayer { translationY = dy * density }.clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(72.dp).clip(CircleShape).background(gold), contentAlignment = Alignment.Center) {
                        Icon(painterResource(icon), null, Modifier.size(34.dp), tint = Artha.c.forest900)
                    }
                }
            }
        }
    }
}

@Composable
private fun StepRow(page: Int, index: Int, icon: Int, title: String, body: String) {
    val c = Artha.c
    Row(Modifier.fillMaxWidth().rise(page, index).padding(bottom = 18.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(Radius.m)).background(c.forest100), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, Modifier.size(24.dp), tint = c.accent)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = ArthaType.bodyStrong, color = c.ink900)
            Spacer(Modifier.height(2.dp))
            Text(body, style = ArthaType.body, color = c.ink600)
        }
    }
}

/** One permission: what it is for, and an Allow button that turns into a tick when granted. */
@Composable
private fun PermCard(
    modifier: Modifier, icon: Int, title: String, body: String, granted: Boolean, optional: Boolean, onAllow: () -> Unit
) {
    val c = Artha.c
    ArthaCard(modifier.fillMaxWidth(), padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(if (granted) c.income.copy(alpha = 0.16f) else c.forest100),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = granted, label = "perm-icon",
                    transitionSpec = { scaleIn(Motion.lively(), initialScale = 0.4f) + fadeIn() togetherWith fadeOut() }
                ) { ok ->
                    Icon(painterResource(if (ok) Ic.Check else icon), null, Modifier.size(22.dp), tint = if (ok) c.income else c.accent)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = ArthaType.bodyStrong, color = c.ink900, modifier = Modifier.weight(1f, fill = false))
                    if (optional) {
                        Spacer(Modifier.width(8.dp))
                        Text("Optional", style = ArthaType.overline, color = c.ink400)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(body, style = ArthaType.label, color = c.ink600)
            }
            if (!granted) {
                Spacer(Modifier.width(8.dp))
                ArthaButton("Allow", onAllow, style = BtnStyle.Secondary)
            }
        }
    }
}

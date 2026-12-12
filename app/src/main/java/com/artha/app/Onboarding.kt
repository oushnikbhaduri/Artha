/*
 * Artha - Onboarding.kt
 *
 * First-run flow: introduction, asking the user their name, and requesting SMS and notification permission.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private data class Page(val icon: Int, val title: String, val body: String, val kind: Int = 0) // 0 info, 1 name, 2 permissions

@Composable
fun Onboarding(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val c = Artha.c
    val pages = listOf(
        Page(Ic.MessageSquareText, "Your bank messages, gathered quietly",
            "Artha notices bank SMS as they arrive and keeps them safe in a small queue. Nothing is added until you say so."),
        Page(Ic.Check, "A calm two minutes each day",
            "At a time you choose, glance through the queue, adjust anything, and approve. Artha learns your usual categories."),
        Page(Ic.ShieldCheck, "Private by design",
            "Your transactions never leave this phone. Artha only goes online to look for its own updates, and you can back up whenever you like."),
        Page(Ic.UserRound, "What should we call you?", "Just a first name is perfect. It stays on this phone, and you can change it any time in Settings.", 1),
        Page(Ic.Bell, "One last step",
            "To notice bank messages and remind you at review time, Artha needs permission to read SMS and show notifications. You can change this later in Settings.", 2)
    )
    var page by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf(Prefs(ctx).name) }
    val headerH by animateDpAsState(if (pages[page].kind == 1) 230.dp else 380.dp, Motion.soft(), label = "onboard-header")
    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        Prefs(ctx).name = name.trim()
        Prefs(ctx).onboarded = true
        onDone()
    }

    Box(Modifier.fillMaxSize().background(c.bg)) {
        HeaderBand(Modifier.fillMaxWidth().height(headerH)) {
            AnimatedContent(
                targetState = page, label = "onboard-art",
                transitionSpec = {
                    (slideInHorizontally(Motion.soft()) { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally(Motion.soft()) { -it / 3 } + fadeOut())
                },
                modifier = Modifier.fillMaxSize()
            ) { i ->
                Box(Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(120.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(84.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                            Icon(painterResource(pages[i].icon), null, Modifier.size(40.dp), tint = Color.White)
                        }
                    }
                }
            }
        }
        Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().padding(24.dp)) {
            Spacer(Modifier.height(headerH - 20.dp))
            AnimatedContent(
                targetState = page, label = "onboard-text", modifier = Modifier.weight(1f),
                transitionSpec = { fadeIn(Motion.soft()) togetherWith fadeOut() }
            ) { i ->
                Column {
                    Text(pages[i].title, style = ArthaType.title, color = c.ink900)
                    Spacer(Modifier.height(10.dp))
                    Text(pages[i].body, style = ArthaType.body, color = c.ink600)
                    if (pages[i].kind == 1) {
                        Spacer(Modifier.height(20.dp))
                        ArthaField(name, { name = it.take(30) }, "Your name")
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.Center) {
                pages.indices.forEach { i ->
                    val w by animateDpAsState(if (i == page) 24.dp else 8.dp, Motion.soft(), label = "dot")
                    Box(Modifier.padding(horizontal = 3.dp).height(8.dp).width(w).clip(CircleShape).background(if (i == page) c.forest500 else c.line))
                }
            }
            if (pages[page].kind != 2) {
                ArthaButton("Continue", { page++ }, Modifier.fillMaxWidth())
            } else {
                ArthaButton("Allow SMS and notifications", {
                    val p = mutableListOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)
                    if (Build.VERSION.SDK_INT >= 33) p.add(Manifest.permission.POST_NOTIFICATIONS)
                    perms.launch(p.toTypedArray())
                }, Modifier.fillMaxWidth())
                ArthaButton("Not now", { Prefs(ctx).name = name.trim(); Prefs(ctx).onboarded = true; onDone() }, Modifier.fillMaxWidth(), style = BtnStyle.Text)
            }
        }
    }
}

/*
 * Artha - UpdateUi.kt
 *
 * The in-app "new version" pop-up.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalLifecycleOwner

/**
 * Looks for a new version whenever the app opens and shows the update pop-up.
 * An update is required unless its release notes carry the word [optional].
 */
@Composable
fun UpdateHost() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val owner = LocalLifecycleOwner.current
    val c = Artha.c
    var later by remember { mutableStateOf("") }

    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) UpdateState.check(ctx, scope, manual = false) }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    val info = UpdateState.available ?: return
    val busy = UpdateState.progress >= 0f || UpdateState.installing
    if (info.optional && later == info.version && !busy) return
    val forced = !info.optional

    AlertDialog(
        onDismissRequest = { if (!forced && !busy) later = info.version },
        properties = DialogProperties(dismissOnBackPress = !forced && !busy, dismissOnClickOutside = false),
        containerColor = c.surfaceRaised, shape = RoundedCornerShape(Radius.xl),
        title = { Text("Artha ${info.version} is ready", style = ArthaType.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (forced) "Please update to keep going. Your transactions and settings stay exactly as they are."
                    else "Your transactions and settings stay exactly as they are.",
                    style = ArthaType.body, color = c.ink600
                )
                if (info.notes.isNotEmpty()) {
                    Column(Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        info.notes.forEach { Text(it, style = ArthaType.label, color = c.ink900) }
                    }
                }
                if (busy) {
                    Spacer(Modifier.height(4.dp))
                    UpdateSteps(downloading = !UpdateState.installing, percent = UpdateState.progress)
                }
                UpdateState.error?.let { Text(it, style = ArthaType.label, color = c.over) }
            }
        },
        confirmButton = {
            if (!busy) ArthaButton(if (UpdateState.error != null) "Try again" else "Update now", { UpdateState.start(ctx, scope, info) }, style = BtnStyle.Text)
        },
        dismissButton = {
            if (!forced && !busy) ArthaButton("Later", { later = info.version }, style = BtnStyle.Text)
        }
    )
}

/** Download, install, restart: a bar and a short list that ticks off as the update moves along. */
@Composable
private fun UpdateSteps(downloading: Boolean, percent: Float) {
    val c = Artha.c
    if (downloading) ProgressLine(percent.coerceAtLeast(0f), fill = c.gold500, height = 8.dp)
    else LinearProgressIndicator(Modifier.fillMaxWidth().height(8.dp), color = c.gold500, trackColor = c.line)
    Spacer(Modifier.height(6.dp))
    val steps = listOf(
        "Download" + if (downloading) " · ${(percent * 100).toInt()}%" else "",
        "Install",
        "Restart Artha"
    )
    val current = if (downloading) 0 else 1
    steps.forEachIndexed { i, label ->
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                when {
                    i < current -> Icon(painterResource(Ic.Check), null, Modifier.size(18.dp), tint = c.income)
                    i == current -> CircularProgressIndicator(Modifier.size(16.dp), color = c.gold500, strokeWidth = 2.dp)
                    else -> Box(Modifier.size(8.dp).background(c.line, CircleShape))
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(label, style = if (i == current) ArthaType.bodyStrong else ArthaType.body, color = if (i > current) c.ink400 else c.ink900)
        }
    }
    if (!downloading) {
        Text("If Android asks you to confirm, tap Update. Artha reopens by itself afterwards.", style = ArthaType.label, color = c.ink400)
    }
}

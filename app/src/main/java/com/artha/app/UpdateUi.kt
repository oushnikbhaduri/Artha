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
import androidx.compose.material3.Text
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
                if (UpdateState.progress >= 0f) {
                    Spacer(Modifier.height(4.dp))
                    ProgressLine(UpdateState.progress, fill = c.gold500, height = 8.dp)
                    Text("Downloading… ${(UpdateState.progress * 100).toInt()}%", style = ArthaType.label, color = c.ink400)
                } else if (UpdateState.installing) {
                    Text("Installing. Artha will reopen by itself.", style = ArthaType.label, color = c.ink400)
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

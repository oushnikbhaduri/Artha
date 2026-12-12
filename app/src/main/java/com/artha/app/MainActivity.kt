/*
 * Artha - MainActivity.kt
 *
 * Entry point: theme, tab navigation, overlays, onboarding gate and the update pop-up host.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import android.content.Intent
import android.graphics.Color as AColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT))
        super.onCreate(savedInstanceState)
        Store.init(this)
        Reminder.schedule(this)
        if (intent?.getBooleanExtra("review", false) == true) Store.requestTab = 1
        setContent {
            val reduce = computeReduceMotion(this)
            CompositionLocalProvider(LocalReduceMotion provides reduce) {
                ArthaTheme { ArthaApp() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra("review", false)) Store.requestTab = 1
    }

    override fun onResume() {
        super.onResume()
        Store.bump() // pick up SMS that arrived while the app was closed
    }
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun ArthaApp() {
    val ctx = LocalContext.current
    val c = Artha.c
    var onboarded by remember { mutableStateOf(Prefs(ctx).onboarded) }
    var tab by rememberSaveable { mutableStateOf(0) }
    var editor by remember { mutableStateOf<Rec?>(null) }
    var settings by remember { mutableStateOf(false) }
    var categories by remember { mutableStateOf(false) }
    val snack = remember { SnackbarHostState() }
    val pending = remember(Store.version) { Store.db.pendingCount() }
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LaunchedEffect(Store.requestTab) {
        if (Store.requestTab >= 0) {
            tab = Store.requestTab.coerceIn(0, 3)
            Store.requestTab = -1
        }
    }

    BackHandler(enabled = editor != null) { editor = null }
    BackHandler(enabled = editor == null && categories) { categories = false }
    BackHandler(enabled = editor == null && !categories && settings) { settings = false }
    BackHandler(enabled = editor == null && !categories && !settings && tab != 0) { tab = 0 }

    CompositionLocalProvider(LocalSnack provides snack, LocalBottomPad provides (112.dp + navInset)) {
        Box(Modifier.fillMaxSize().background(c.bg)) {
            if (!onboarded) {
                Onboarding { onboarded = true }
            } else {
                AnimatedContent(
                    targetState = tab, label = "tabs", modifier = Modifier.fillMaxSize(),
                    transitionSpec = { fadeIn(tween(Motion.M)) togetherWith fadeOut(tween(Motion.S)) }
                ) { t ->
                    when (t) {
                        0 -> HomeScreen(
                            onReview = { tab = 1 }, onReports = { tab = 2 }, onSettings = { settings = true },
                            onActivity = { tab = 3 }, onEdit = { editor = it }
                        )
                        1 -> ReviewScreen(onHome = { tab = 0 })
                        2 -> AnalysisScreen()
                        else -> ActivityScreen(onEdit = { editor = it })
                    }
                }

                // Add button, on Home and Activity.
                AnimatedVisibility(
                    visible = (tab == 0 || tab == 3) && editor == null && !settings,
                    modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 28.dp, bottom = 100.dp),
                    enter = scaleIn(Motion.lively()) + fadeIn(), exit = scaleOut() + fadeOut()
                ) {
                    Box(
                        Modifier.size(56.dp).elev(3, CircleShape).clip(CircleShape).background(c.gold500)
                            .pressable(onClick = { editor = Rec() }),
                        contentAlignment = Alignment.Center
                    ) { Icon(painterResource(Ic.Plus), "Add transaction", Modifier.size(26.dp), tint = c.forest900) }
                }

                ArthaNavBar(
                    selected = tab, onSelect = { tab = it }, reviewCount = pending,
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp)
                )

                Overlay(settings && editor == null) { SettingsScreen(onClose = { settings = false }, onCategories = { categories = true }) }
                Overlay(categories && editor == null) { CategoriesScreen(onClose = { categories = false }) }
                editor?.let { rec ->
                    Overlay(true) { EditorScreen(rec, onClose = { editor = null }) }
                }
            }
            if (onboarded) UpdateHost()
            SnackbarHost(
                snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 96.dp)
            ) { data ->
                Snackbar(data, containerColor = c.forest900, contentColor = androidx.compose.ui.graphics.Color.White, actionColor = c.gold500)
            }
        }
    }
}

@Composable
private fun Overlay(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(Motion.soft()) { it / 4 } + fadeIn(tween(Motion.M)),
        exit = slideOutVertically(Motion.soft()) { it / 4 } + fadeOut(tween(Motion.S))
    ) {
        Box(Modifier.fillMaxSize().background(Artha.c.bg)) { content() }
    }
}

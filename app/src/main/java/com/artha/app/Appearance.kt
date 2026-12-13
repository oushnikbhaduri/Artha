/*
 * Artha - Appearance.kt
 *
 * Appearance page (left menu): Auto (follows the time of day) or one of ten themes, each in light or dark.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

@Composable
fun AppearanceScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val c = Artha.c
    val prefs = remember { Prefs(ctx) }
    val systemDark = isSystemInDarkTheme()
    val previewDark = Themes.isDark(Store.colorMode, systemDark)

    SubScreen("Appearance", onBack = onClose) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                GroupCard("Light or dark") {
                    Segmented(listOf("Phone", "Light", "Dark"), Store.colorMode, { Store.colorMode = it; prefs.colorMode = it })
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (Store.themeId == 0) "Auto has its own colours for each time of day, so this applies once you pick a theme below."
                        else "Applies to ${Themes.all[Store.themeId - 1].name} and every other theme you pick.",
                        style = ArthaType.label, color = c.ink400
                    )
                }
            }
            item {
                val on = Store.themeId == 0
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.l)).background(c.surface)
                        .border(if (on) 2.dp else 1.dp, if (on) c.forest500 else c.line, RoundedCornerShape(Radius.l))
                        .pressable(onClick = { Store.themeId = 0; prefs.themeId = 0 }).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                        (1..4).forEach { i ->
                            Box(Modifier.size(28.dp).clip(CircleShape).border(2.dp, c.surface, CircleShape).background(Palettes.of(i).forest700))
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Auto", style = ArthaType.bodyStrong, color = c.ink900)
                        Text("Sky, Ocean, Dusk and Midnight through the day", style = ArthaType.label, color = c.ink400)
                    }
                    if (on) Icon(painterResource(Ic.Check), null, Modifier.size(22.dp), tint = c.accent)
                }
            }
            item { SectionLabel("Themes") }
            Themes.all.chunked(2).forEachIndexed { row, pair ->
                item(key = "row$row") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEachIndexed { k, seed ->
                            val id = row * 2 + k + 1
                            ThemeCard(
                                id, seed, previewDark, Store.themeId == id, Modifier.weight(1f)
                            ) { Store.themeId = id; prefs.themeId = id }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            item {
                Text(
                    "Income stays green and expenses stay red in every theme.",
                    style = ArthaType.label, color = c.ink400, modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun ThemeCard(id: Int, seed: Themes.Seed, dark: Boolean, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Artha.c
    val p = Themes.colors(id, dark)
    val shape = RoundedCornerShape(Radius.l)
    Column(
        modifier.clip(shape).background(p.bg).border(if (selected) 2.dp else 1.dp, if (selected) c.forest500 else p.line, shape)
            .pressable(onClick = onClick)
    ) {
        Box(
            Modifier.fillMaxWidth().height(56.dp).background(Brush.linearGradient(listOf(p.forest700, p.forest900))),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(18.dp).clip(CircleShape).background(p.gold500))
                Spacer(Modifier.width(6.dp))
                Box(Modifier.width(36.dp).height(6.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.5f)))
            }
        }
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(seed.name, style = ArthaType.bodyStrong, color = p.ink900)
                Text(seed.note, style = ArthaType.overline, color = p.ink400, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            if (selected) Icon(painterResource(Ic.Check), null, Modifier.size(20.dp), tint = if (p.dark) p.forest500 else p.forest700)
        }
    }
}

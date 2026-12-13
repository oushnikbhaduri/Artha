/*
 * Artha - Appearance.kt
 *
 * Palette picker for Settings: follow the time of day, or pin Sky, Ocean, Dusk or Midnight.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PalettePicker(selected: Int, onPick: (Int) -> Unit) {
    val c = Artha.c
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Palettes.names.forEachIndexed { i, name ->
                val on = selected == i
                val dot = if (i == 0) Palettes.of(Palettes.forHour()).forest700 else Palettes.of(i).forest700
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(if (on) c.forest100 else c.surface)
                        .border(1.dp, if (on) c.forest500 else c.line, RoundedCornerShape(50))
                        .pressable(onClick = { onPick(i) }).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(14.dp).clip(CircleShape).background(dot))
                    Spacer(Modifier.width(8.dp))
                    Text(name, style = ArthaType.bodyStrong, color = if (on) c.accent else c.ink600)
                }
            }
        }
        Text(
            if (selected == 0) "Follows the time of day: Sky from 5 am, Ocean from 11 am, Dusk from 4 pm, Midnight from 8 pm."
            else "Stays on ${Palettes.names[selected]} at every hour.",
            style = ArthaType.label, color = c.ink400
        )
    }
}

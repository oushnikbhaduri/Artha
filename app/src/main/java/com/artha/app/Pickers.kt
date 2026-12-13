/*
 * Artha - Pickers.kt
 *
 * Artha's own date, time and option pickers, drawn in the app's theme instead of the Android system dialogs.
 * Call [pickDate] / [pickTime] from anywhere; [PickerHost] (placed once in MainActivity) shows them.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import java.util.Calendar
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/** What is waiting to be shown. Set by [pickDate] and [pickTime]. */
object Pickers {
    class Req(val start: Long, val onDone: (Long) -> Unit)

    var date by mutableStateOf<Req?>(null)
    var time by mutableStateOf<Req?>(null)
}

fun pickDate(@Suppress("UNUSED_PARAMETER") ctx: android.content.Context, cur: Long, onDone: (Long) -> Unit) {
    Pickers.date = Pickers.Req(cur, onDone)
}

fun pickTime(@Suppress("UNUSED_PARAMETER") ctx: android.content.Context, cur: Long, onDone: (Long) -> Unit) {
    Pickers.time = Pickers.Req(cur, onDone)
}

@Composable
fun PickerHost() {
    Pickers.date?.let { r ->
        ArthaDatePicker(r.start, onPick = { Pickers.date = null; r.onDone(it) }, onClose = { Pickers.date = null })
    }
    Pickers.time?.let { r ->
        ArthaTimePicker(r.start, onPick = { Pickers.time = null; r.onDone(it) }, onClose = { Pickers.time = null })
    }
}

// ------------------------------------------------------------------ date

@Composable
fun ArthaDatePicker(initial: Long, onPick: (Long) -> Unit, onClose: () -> Unit) {
    val c = Artha.c
    val init = remember { Calendar.getInstance().apply { timeInMillis = initial } }
    var year by remember { mutableIntStateOf(init.get(Calendar.YEAR)) }
    var month by remember { mutableIntStateOf(init.get(Calendar.MONTH)) }
    var selDay by remember { mutableIntStateOf(init.get(Calendar.DAY_OF_MONTH)) }
    var selMonth by remember { mutableIntStateOf(init.get(Calendar.MONTH)) }
    var selYear by remember { mutableIntStateOf(init.get(Calendar.YEAR)) }
    var years by remember { mutableStateOf(false) }
    val today = remember { Calendar.getInstance() }

    val first = Calendar.getInstance().apply { clear(); set(year, month, 1) }
    val offset = first.get(Calendar.DAY_OF_WEEK) - 1 // Sunday first
    val daysIn = first.getActualMaximum(Calendar.DAY_OF_MONTH)
    val title = java.text.SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(first.time)

    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.xl)).background(c.surfaceRaised).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircleIconButton(Ic.ChevronLeft, "Previous month", {
                    if (years) year-- else if (month == 0) { month = 11; year-- } else month--
                }, onDark = false)
                Text(
                    if (years) "$year" else title, style = ArthaType.bodyStrong, color = c.ink900, textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(Radius.s)).pressable(haptic = false, onClick = { years = !years }).padding(vertical = 10.dp)
                )
                CircleIconButton(Ic.ChevronRight, "Next month", {
                    if (years) year++ else if (month == 11) { month = 0; year++ } else month++
                }, onDark = false)
            }
            if (years) {
                // Twelve months of the chosen year to jump to.
                val names = remember { java.text.DateFormatSymbols(Locale.ENGLISH).shortMonths }
                (0 until 4).forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (0 until 3).forEach { k ->
                            val m = r * 3 + k
                            val on = m == month
                            Box(
                                Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(Radius.m))
                                    .background(if (on) c.forest700 else c.sage50)
                                    .pressable(haptic = false, onClick = { month = m; years = false }),
                                contentAlignment = Alignment.Center
                            ) { Text(names[m], style = ArthaType.bodyStrong, color = if (on) Color.White else c.ink900) }
                        }
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth()) {
                    listOf("S", "M", "T", "W", "T", "F", "S").forEach {
                        Text(it, Modifier.weight(1f), style = ArthaType.label, color = c.ink400, textAlign = TextAlign.Center)
                    }
                }
                val rows = (offset + daysIn + 6) / 7
                (0 until rows).forEach { r ->
                    Row(Modifier.fillMaxWidth()) {
                        (0 until 7).forEach { k ->
                            val day = r * 7 + k - offset + 1
                            Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp), contentAlignment = Alignment.Center) {
                                if (day in 1..daysIn) {
                                    val sel = day == selDay && month == selMonth && year == selYear
                                    val isToday = day == today.get(Calendar.DAY_OF_MONTH) && month == today.get(Calendar.MONTH) && year == today.get(Calendar.YEAR)
                                    Box(
                                        Modifier.fillMaxWidth().aspectRatio(1f).clip(CircleShape)
                                            .background(if (sel) c.forest700 else Color.Transparent)
                                            .border(if (isToday && !sel) 1.5.dp else 0.dp, if (isToday && !sel) c.forest500 else Color.Transparent, CircleShape)
                                            .pressable(haptic = false, onClick = { selDay = day; selMonth = month; selYear = year }),
                                        contentAlignment = Alignment.Center
                                    ) { Text("$day", style = ArthaType.body, color = if (sel) Color.White else c.ink900) }
                                }
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                ArthaButton("Today", {
                    val t = Calendar.getInstance()
                    year = t.get(Calendar.YEAR); month = t.get(Calendar.MONTH)
                    selYear = year; selMonth = month; selDay = t.get(Calendar.DAY_OF_MONTH)
                    years = false
                }, style = BtnStyle.Text)
                Spacer(Modifier.weight(1f))
                ArthaButton("Cancel", onClose, style = BtnStyle.Text)
                ArthaButton("OK", {
                    val out = Calendar.getInstance().apply { timeInMillis = initial; set(selYear, selMonth, selDay) }
                    onPick(out.timeInMillis)
                }, style = BtnStyle.Text)
            }
        }
    }
}

// ------------------------------------------------------------------ time

@Composable
fun ArthaTimePicker(initial: Long, onPick: (Long) -> Unit, onClose: () -> Unit) {
    val c = Artha.c
    val init = remember { Calendar.getInstance().apply { timeInMillis = initial } }
    var hour by remember { mutableIntStateOf(init.get(Calendar.HOUR).let { if (it == 0) 12 else it }) }
    var minute by remember { mutableIntStateOf(init.get(Calendar.MINUTE)) }
    var pm by remember { mutableStateOf(init.get(Calendar.AM_PM) == Calendar.PM) }
    var pickingHour by remember { mutableStateOf(true) }

    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.xl)).background(c.surfaceRaised).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TimeChip("%02d".format(hour), pickingHour) { pickingHour = true }
                Text(" : ", style = ArthaType.display, color = c.ink400)
                TimeChip("%02d".format(minute), !pickingHour) { pickingHour = false }
                Spacer(Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AmPm("AM", !pm) { pm = false }
                    AmPm("PM", pm) { pm = true }
                }
            }
            // The clock face: tap an hour, then a minute.
            Box(Modifier.size(248.dp).clip(CircleShape).background(c.sage50), contentAlignment = Alignment.Center) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(c.forest700))
                (1..12).forEach { i ->
                    val ang = Math.toRadians(i * 30.0 - 90.0)
                    val x = (cos(ang) * 98).toFloat()
                    val y = (sin(ang) * 98).toFloat()
                    val value = if (pickingHour) i else (i % 12) * 5
                    val on = if (pickingHour) hour == i else minute == value
                    Box(
                        Modifier.offset(x.dp, y.dp).size(42.dp).clip(CircleShape)
                            .background(if (on) c.forest700 else Color.Transparent)
                            .pressable(haptic = false, onClick = { if (pickingHour) { hour = i; pickingHour = false } else minute = value }),
                        contentAlignment = Alignment.Center
                    ) { Text(if (pickingHour) "$i" else "%02d".format(value), style = ArthaType.bodyStrong, color = if (on) Color.White else c.ink900) }
                }
            }
            if (!pickingHour) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    CircleIconButton(Ic.Minus, "One minute earlier", { minute = (minute + 59) % 60 }, onDark = false)
                    Text("Fine tune", style = ArthaType.label, color = c.ink400)
                    CircleIconButton(Ic.Plus, "One minute later", { minute = (minute + 1) % 60 }, onDark = false)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                ArthaButton("Cancel", onClose, style = BtnStyle.Text)
                ArthaButton("OK", {
                    val out = Calendar.getInstance().apply {
                        timeInMillis = initial
                        set(Calendar.HOUR_OF_DAY, (hour % 12) + if (pm) 12 else 0)
                        set(Calendar.MINUTE, minute); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                    }
                    onPick(out.timeInMillis)
                }, style = BtnStyle.Text)
            }
        }
    }
}

@Composable
private fun TimeChip(text: String, on: Boolean, onClick: () -> Unit) {
    val c = Artha.c
    Box(
        Modifier.clip(RoundedCornerShape(Radius.m)).background(if (on) c.forest100 else c.sage50)
            .pressable(haptic = false, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, style = ArthaType.display, color = if (on) c.accent else c.ink900) }
}

@Composable
private fun AmPm(text: String, on: Boolean, onClick: () -> Unit) {
    val c = Artha.c
    Box(
        Modifier.clip(RoundedCornerShape(Radius.s)).background(if (on) c.forest700 else c.sage50)
            .pressable(haptic = false, onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, style = ArthaType.label, color = if (on) Color.White else c.ink600) }
}

// ------------------------------------------------------------------ options

/** One row in [ArthaSelect]. */
class SelItem(val id: Long, val label: String, val leading: (@Composable () -> Unit)? = null, val accent: Boolean = false)

/** Artha's own dropdown: a rounded sheet with the options as rows and a tick on the chosen one. */
@Composable
fun ArthaSelect(
    open: Boolean, title: String, items: List<SelItem>, selected: Long?, onPick: (Long) -> Unit, onClose: () -> Unit
) {
    if (!open) return
    val c = Artha.c
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.xl)).background(c.surfaceRaised).padding(vertical = 16.dp)
        ) {
            Text(title, style = ArthaType.title, color = c.ink900, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            Spacer(Modifier.height(6.dp))
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
                items.forEach { it0 ->
                    val on = it0.id == selected
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.m)).background(if (on) c.forest100 else Color.Transparent)
                            .pressable(haptic = false, onClick = { onPick(it0.id) }).padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        it0.leading?.let { l -> l(); Spacer(Modifier.width(12.dp)) }
                        Text(
                            it0.label, style = ArthaType.bodyStrong, modifier = Modifier.weight(1f),
                            color = if (it0.accent) c.accent else c.ink900
                        )
                        if (on) Icon(painterResource(Ic.Check), null, Modifier.size(20.dp), tint = c.accent)
                    }
                }
            }
        }
    }
}

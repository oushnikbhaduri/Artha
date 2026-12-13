/*
 * Artha - AppState.kt
 *
 * Shared app state (database handle, refresh counter, review-session totals), haptics, date helpers and small UI utilities.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import android.app.DatePickerDialog
import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** App-wide handle to the database plus counters that screens watch to reload after changes. */
object Store {
    lateinit var db: Db
    var version by mutableIntStateOf(0)
    var requestTab by mutableIntStateOf(-1)
    var themeId by mutableIntStateOf(0)
    var colorMode by mutableIntStateOf(0)
    /** Keys of list items that already played their entrance animation. */
    val entered = HashSet<String>()
    /** True while balances are shown on request (the eye). Hides itself again after a short while. */
    var revealed by mutableStateOf(false)
    /** Set by the Accounts page to open Transactions filtered to one account. */
    var requestAccountFilter by mutableLongStateOf(0L)

    fun init(ctx: Context) {
        db = Db.get(ctx)
        themeId = Prefs(ctx).themeId
        colorMode = Prefs(ctx).colorMode
        CategoryStyle.refresh(db.categories())
    }

    fun bump() {
        CategoryStyle.refresh(db.categories())
        version++
    }
}

/** What has been approved in the current review session, for the progress bar and the celebration. */
object Session {
    var approved by mutableIntStateOf(0)
    var spent by mutableLongStateOf(0L)
    var received by mutableLongStateOf(0L)

    fun reset() { approved = 0; spent = 0L; received = 0L }
}

object Haptics {
    fun tick(v: View) { v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
    fun confirm(v: View) {
        v.performHapticFeedback(
            if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CLOCK_TICK
        )
    }
    fun reject(v: View) {
        v.performHapticFeedback(
            if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.CLOCK_TICK
        )
    }
}

object Dates {
    private fun cal(): Calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }

    /** Start of the month, [offset] months from the current one. */
    fun monthStart(offset: Int): Long = cal().apply { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, offset) }.timeInMillis

    /** Start of the week (Monday), [offset] weeks from the current one. */
    fun weekStart(offset: Int): Long {
        val c = cal()
        c.firstDayOfWeek = Calendar.MONDAY
        val back = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Monday = 0
        c.add(Calendar.DAY_OF_YEAR, -back + offset * 7)
        return c.timeInMillis
    }

    fun yearStart(offset: Int): Long = cal().apply { set(Calendar.DAY_OF_YEAR, 1); add(Calendar.YEAR, offset) }.timeInMillis

    fun monthLabel(offset: Int): String = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(Date(monthStart(offset)))
    fun shortMonth(offset: Int): String = SimpleDateFormat("MMM", Locale.ENGLISH).format(Date(monthStart(offset)))
    fun day(ms: Long): String = SimpleDateFormat("EEE, d MMM yyyy", Locale.ENGLISH).format(Date(ms))
    fun dayShort(ms: Long): String = SimpleDateFormat("EEE, d MMM", Locale.ENGLISH).format(Date(ms))
    fun time(ms: Long): String = SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date(ms))
    fun dayKey(ms: Long): String = SimpleDateFormat("yyyyMMdd", Locale.ENGLISH).format(Date(ms))

    fun dayStart(ms: Long): Long = Calendar.getInstance().apply {
        timeInMillis = ms
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun addDays(ms: Long, n: Int): Long = Calendar.getInstance().apply { timeInMillis = ms; add(Calendar.DAY_OF_YEAR, n) }.timeInMillis

    fun rangeLabel(from: Long, to: Long): String {
        val sameYear = SimpleDateFormat("yyyy", Locale.ENGLISH).let { it.format(Date(from)) == it.format(Date(to)) }
        val a = SimpleDateFormat(if (sameYear) "d MMM" else "d MMM yyyy", Locale.ENGLISH).format(Date(from))
        return "$a – " + SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(Date(to))
    }

    fun greeting(): String {
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when { h in 5..11 -> "Good morning"; h in 12..16 -> "Good afternoon"; h in 17..20 -> "Good evening"; else -> "Good night" }
    }
}

fun toast(ctx: Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()

fun pickTime(ctx: Context, cur: Long, onDone: (Long) -> Unit) {
    val c = Calendar.getInstance().apply { timeInMillis = cur }
    android.app.TimePickerDialog(
        ctx,
        { _, h, m -> c.set(Calendar.HOUR_OF_DAY, h); c.set(Calendar.MINUTE, m); c.set(Calendar.SECOND, 0); onDone(c.timeInMillis) },
        c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), false
    ).show()
}

fun pickDate(ctx: Context, cur: Long, onDone: (Long) -> Unit) {
    val c = Calendar.getInstance().apply { timeInMillis = cur }
    DatePickerDialog(
        ctx,
        { _, y, m, d -> c.set(y, m, d); onDone(c.timeInMillis) },
        c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)
    ).show()
}

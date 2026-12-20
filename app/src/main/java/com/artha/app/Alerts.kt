/*
 * Artha - Alerts.kt
 *
 * Quiet notifications for budgets and upcoming payments, and the rules for repeating payments.
 * Everything is worked out on the phone.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

object Alerts {
    fun notify(ctx: Context, channel: String, channelName: String, id: Int, title: String, text: String) {
        if (!Reminder.canNotify(ctx)) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(channel, channelName, NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            ctx, 3,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        nm.notify(
            id,
            Notification.Builder(ctx, channel).setSmallIcon(R.drawable.ic_notif).setContentTitle(title).setContentText(text)
                .setContentIntent(open).setAutoCancel(true).build()
        )
    }
}

/** Tells you once when a category reaches 80% of its monthly budget, and once more when it goes over. */
object BudgetAlerts {
    /** 0 below 80%, 80 from 80% up to the limit, 100 at or over the limit. */
    fun level(spent: Long, limit: Long): Int = when {
        limit <= 0 -> 0
        spent >= limit -> 100
        spent * 100 >= limit * 80 -> 80
        else -> 0
    }

    fun check(ctx: Context) {
        val db = Db.get(ctx)
        val budgets = db.budgets()
        if (budgets.isEmpty()) return
        val cal = Calendar.getInstance()
        val ym = cal.get(Calendar.YEAR) * 100 + cal.get(Calendar.MONTH)
        cal.set(Calendar.DAY_OF_MONTH, 1); cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
        val from = cal.timeInMillis
        cal.add(Calendar.MONTH, 1)
        val spent = db.categoryTotals(from, cal.timeInMillis, EXPENSE).toMap()
        val seen = ctx.getSharedPreferences("artha_alerts", Context.MODE_PRIVATE)
        val names = db.categories().associate { it.id to it.name }
        for ((cat, lim) in budgets) {
            val s = spent[cat] ?: 0L
            val level = level(s, lim)
            val key = "b_${ym}_$cat"
            val before = seen.getInt(key, 0)
            if (level > before) {
                if (!Reminder.canNotify(ctx)) continue
                val name = names[cat] ?: "A category"
                Alerts.notify(
                    ctx, "budget", "Budget alerts", 200 + (cat % 500).toInt(),
                    if (level == 100) "$name is over its budget" else "$name is at 80% of its budget",
                    "${Money.fmt(s)} of ${Money.fmt(lim)} this month"
                )
                seen.edit().putInt(key, level).apply()
            } else if (level < before) {
                seen.edit().putInt(key, level).apply() // spending was edited down
            }
        }
    }
}

/** Repeating payments: working out due dates, adding them and warning before they fall due. */
object Recur {
    val freqNames = listOf("Daily", "Weekly", "Monthly", "Yearly")

    /** The date one period after [t]. */
    fun after(t: Long, freq: Int): Long {
        val c = Calendar.getInstance().apply { timeInMillis = t }
        when (freq) {
            0 -> c.add(Calendar.DAY_OF_YEAR, 1)
            1 -> c.add(Calendar.DAY_OF_YEAR, 7)
            2 -> c.add(Calendar.MONTH, 1)
            else -> c.add(Calendar.YEAR, 1)
        }
        return c.timeInMillis
    }

    /** The dates up to [now] starting at [first] (at most [max]), and the next date after [now]. */
    fun due(first: Long, freq: Int, now: Long, max: Int = 12): Pair<List<Long>, Long> {
        val out = ArrayList<Long>()
        var t = first
        while (t <= now && out.size < max) { out.add(t); t = after(t, freq) }
        while (t <= now) t = after(t, freq)
        return out to t
    }

    /** Nine in the morning on the day of [ms]. */
    fun atNine(ms: Long): Long = Calendar.getInstance().apply {
        timeInMillis = ms; set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    /** Adds or queues everything that has fallen due. Returns how many entries were made. */
    fun run(db: Db, now: Long = System.currentTimeMillis()): Int {
        var made = 0
        for (r in db.recurringList()) {
            if (!r.active || r.nextDue > now) continue
            val (dues, next) = due(r.nextDue, r.freq, now)
            for (t in dues) {
                if (r.auto) {
                    db.saveRecord(Rec(time = t, type = r.type, amount = r.amount, note = r.note, accountId = r.accountId, categoryId = r.categoryId))
                } else {
                    db.insertPending(
                        Pending(0, "Recurring", r.note, t, r.amount, r.type == EXPENSE, r.note, "", "", 0, r.accountId),
                        "rec|${r.id}|$t"
                    )
                }
            }
            db.setRecurringNext(r.id, next)
            made += dues.size
        }
        if (made > 0) Store.bump()
        return made
    }

    fun notifyDueSoon(ctx: Context, now: Long = System.currentTimeMillis()) {
        val soon = Db.get(ctx).recurringList().filter { it.active && it.nextDue in now..(now + 36L * 3_600_000L) }
        if (soon.isEmpty()) return
        Alerts.notify(
            ctx, "bills", "Upcoming payments", 3,
            if (soon.size == 1) "${soon[0].note.ifBlank { "A payment" }} is due soon" else "${soon.size} payments are due soon",
            soon.take(3).joinToString(", ") { "${it.note.ifBlank { "Payment" }} ${Money.fmt(it.amount)}" }
        )
    }
}

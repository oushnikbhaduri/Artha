/*
 * Artha - Background.kt
 *
 * Work that happens without the UI: SMS receiver and ingestion, inbox scan, daily review reminder, boot receiver and the settings store (Prefs).
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Telephony
import java.security.MessageDigest
import java.util.Calendar
import kotlin.concurrent.thread

class Prefs(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("artha", Context.MODE_PRIVATE)
    var reminderOn: Boolean
        get() = sp.getBoolean("remOn", true)
        set(v) = sp.edit().putBoolean("remOn", v).apply()
    var hour: Int
        get() = sp.getInt("hour", 21)
        set(v) = sp.edit().putInt("hour", v).apply()
    var minute: Int
        get() = sp.getInt("min", 30)
        set(v) = sp.edit().putInt("min", v).apply()
    /** Folder (as a tree URI) for automatic backups; empty when none is chosen. */
    var backupTree: String
        get() = sp.getString("bkTree", "") ?: ""
        set(v) = sp.edit().putString("bkTree", v).apply()
    /** 0 off, 1 daily, 2 weekly. */
    var backupFreq: Int
        get() = sp.getInt("bkFreq", 0)
        set(v) = sp.edit().putInt("bkFreq", v).apply()
    var backupLast: Long
        get() = sp.getLong("bkLast", 0L)
        set(v) = sp.edit().putLong("bkLast", v).apply()
    /** Last day (days since 1970, local) the Review queue was looked after, and the run of days in a row. */
    var streakDay: Long
        get() = sp.getLong("stkDay", 0L)
        set(v) = sp.edit().putLong("stkDay", v).apply()
    var streak: Int
        get() = sp.getInt("stk", 0)
        set(v) = sp.edit().putInt("stk", v).apply()
    var quickAdd: Boolean
        get() = sp.getBoolean("quickAdd", false)
        set(v) = sp.edit().putBoolean("quickAdd", v).apply()
    var monthlySummary: Boolean
        get() = sp.getBoolean("monthSum", true)
        set(v) = sp.edit().putBoolean("monthSum", v).apply()
    /** The column layout last used for an account's statements, as [StmtLayout.encode] text. */
    fun statementLayout(accountId: Long): String = sp.getString("stmt_$accountId", "") ?: ""
    fun setStatementLayout(accountId: Long, v: String) = sp.edit().putString("stmt_$accountId", v).apply()

    var defaultAccount: Long
        get() = sp.getLong("defAcc", 0L)
        set(v) = sp.edit().putLong("defAcc", v).apply()

    var name: String
        get() = sp.getString("name", "") ?: ""
        set(v) = sp.edit().putString("name", v).apply()
    var theme: Int
        get() = sp.getInt("theme", 0)
        set(v) = sp.edit().putInt("theme", v).apply()
    /** Account whose balance Home shows; 0 means all accounts together. */
    var balanceAccount: Long
        get() = sp.getLong("balAcc", 0L)
        set(v) = sp.edit().putLong("balAcc", v).apply()
    /** When true (the default) balances show as dots until the eye is tapped. */
    var balanceHidden: Boolean
        get() = sp.getBoolean("balHidden", true)
        set(v) = sp.edit().putBoolean("balHidden", v).apply()
    var email: String
        get() = sp.getString("email", "") ?: ""
        set(v) = sp.edit().putString("email", v).apply()
    var phone: String
        get() = sp.getString("phone", "") ?: ""
        set(v) = sp.edit().putString("phone", v).apply()
    var city: String
        get() = sp.getString("city", "") ?: ""
        set(v) = sp.edit().putString("city", v).apply()
    /** Salted hash of the app PIN; empty when no lock is set. */
    var pinHash: String
        get() = sp.getString("pinHash", "") ?: ""
        set(v) = sp.edit().putString("pinHash", v).apply()
    var pinSalt: String
        get() = sp.getString("pinSalt", "") ?: ""
        set(v) = sp.edit().putString("pinSalt", v).apply()
    var useBiometric: Boolean
        get() = sp.getBoolean("bio", false)
        set(v) = sp.edit().putBoolean("bio", v).apply()
    var pinFails: Int
        get() = sp.getInt("pinFails", 0)
        set(v) = sp.edit().putInt("pinFails", v).apply()
    var pinLockedUntil: Long
        get() = sp.getLong("pinUntil", 0L)
        set(v) = sp.edit().putLong("pinUntil", v).apply()
    /** 0 follows the time of day (Auto); 1 to 10 pin one of the themes in [Themes]. */
    var themeId: Int
        get() = sp.getInt("themeId", 0)
        set(v) = sp.edit().putInt("themeId", v).apply()
    /** Light or dark for a pinned theme: 0 follows the phone, 1 light, 2 dark. */
    var colorMode: Int
        get() = sp.getInt("colorMode", 0)
        set(v) = sp.edit().putInt("colorMode", v).apply()
    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(v) = sp.edit().putBoolean("onboarded", v).apply()

    /** Comma-separated sender names to accept (e.g. "BANDHN"). Empty = accept every sender. */
    var senders: String
        get() = sp.getString("senders", "") ?: ""
        set(v) = sp.edit().putString("senders", v).apply()
}

object SmsIngest {
    private fun sha(s: String) = MessageDigest.getInstance("SHA-1").digest(s.toByteArray())
        .joinToString("") { "%02x".format(it) }

    /** Parses one SMS and queues it if it looks like a bank transaction. Returns true if queued. */
    fun handle(ctx: Context, sender: String, body: String, time: Long): Boolean {
        val allow = Prefs(ctx).senders.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        if (allow.isNotEmpty() && allow.none { sender.lowercase().contains(it) }) return false
        val p = SmsParser.parse(body) ?: return false
        val db = Db.get(ctx)
        if (p.ref.isNotEmpty() && db.refSeen(p.ref)) return false
        return db.insertPending(
            Pending(0, sender, body, time, p.amount, p.debit, p.payee, p.ref, p.tail, p.balance),
            sha(sender + "|" + body)
        )
    }

    /** Reads the SMS inbox for the last [days] days, to catch anything missed. Returns how many were queued. */
    fun scan(ctx: Context, days: Int): Int {
        val since = System.currentTimeMillis() - days * 86_400_000L
        var added = 0
        ctx.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
            "date>?", arrayOf(since.toString()), "date ASC"
        )?.use { c ->
            while (c.moveToNext()) {
                if (handle(ctx, c.getString(0) ?: "", c.getString(1) ?: "", c.getLong(2))) added++
            }
        }
        return added
    }
}

/** Wakes up for every incoming SMS, even when the app isn't running. */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val msgs = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (msgs.isEmpty()) return
        val sender = msgs[0].originatingAddress ?: ""
        val body = msgs.joinToString("") { it.messageBody ?: "" }
        val time = msgs[0].timestampMillis
        val pending = goAsync()
        thread {
            try {
                SmsIngest.handle(ctx, sender, body, time)
            } finally {
                pending.finish()
            }
        }
    }
}

object Reminder {
    /** False when notifications are switched off for Artha (the runtime permission on Android 13+, or the app's notification switch). */
    fun canNotify(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return ctx.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
    }

    fun schedule(ctx: Context) {
        val prefs = Prefs(ctx)
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            ctx, 1, Intent(ctx, ReminderReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        if (!prefs.reminderOn) {
            am.cancel(pi)
            return
        }
        val c = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, prefs.hour)
            set(Calendar.MINUTE, prefs.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        val exactOk = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (exactOk) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.timeInMillis, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.timeInMillis, pi)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        try {
            runCatching { Recur.run(Db.get(ctx)) }
            runCatching { Recur.notifyDueSoon(ctx) }
            runCatching { AutoBackup.runIfDue(ctx) }
            runCatching { MonthlySummary.maybe(ctx) }
            // Always remind at the chosen time; the wording changes when nothing is waiting.
            Reminder.post(ctx, Db.get(ctx).pendingCount())
        } finally {
            Reminder.schedule(ctx) // set up tomorrow's alarm
        }
    }
}

/** Posting the daily reminder (also used by the test button in Settings). */
fun Reminder.post(ctx: Context, n: Int): Boolean {
    if (!canNotify(ctx)) return false
    val nm = ctx.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(NotificationChannel("review", "Daily review", NotificationManager.IMPORTANCE_DEFAULT))
    val open = PendingIntent.getActivity(
        ctx, 2,
        Intent(ctx, MainActivity::class.java).putExtra("review", true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val note = Notification.Builder(ctx, "review")
        .setSmallIcon(R.drawable.ic_notif)
        .setContentTitle(if (n > 0) "Your day in money, ready in 2 minutes" else "A quick look at today")
        .setContentText(
            when (n) {
                0 -> "Nothing waiting in Review. Add anything you spent in cash."
                1 -> "1 transaction is ready for a quick look"
                else -> "$n transactions are ready for a quick look"
            }
        )
        .setContentIntent(open)
        .setAutoCancel(true)
        .build()
    nm.notify(1, note)
    return true
}

/** Re-arms the daily alarm after a reboot or an app update. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Reminder.schedule(ctx)
        runCatching { if (Prefs(ctx).quickAdd) QuickAdd.post(ctx) }
    }
}

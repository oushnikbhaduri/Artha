/*
 * Artha - QuickAdd.kt
 *
 * A notification you can type into to log an expense without opening the app: "250 chai".
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.widget.RemoteViews

object QuickAdd {
    const val KEY = "quick_text"
    private val amountRx = Regex("(?:₹|rs\\.?|inr)?\\s*(\\d[\\d,]*(?:\\.\\d{1,2})?)", RegexOption.IGNORE_CASE)

    /** "250 chai" or "chai 250" gives (amount in paise, "chai"); null when there is no amount. */
    fun parse(text: String): Pair<Long, String>? {
        val t = text.trim()
        val m = amountRx.find(t) ?: return null
        val amount = Money.parse(m.groupValues[1].replace(",", "")) ?: return null
        if (amount <= 0) return null
        val note = t.removeRange(m.range).trim().replace(Regex("\\s+"), " ")
        return amount to note
    }

    fun post(ctx: Context, status: String? = null) {
        if (!Reminder.canNotify(ctx)) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("quick", "Quick add", NotificationManager.IMPORTANCE_LOW))
        val reply = PendingIntent.getBroadcast(
            ctx, 5, Intent(ctx, QuickAddReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        val action = Notification.Action.Builder(Icon.createWithResource(ctx, R.drawable.ic_notif), "Add expense", reply)
            .addRemoteInput(RemoteInput.Builder(KEY).setLabel("250 chai").build()).build()
        val open = PendingIntent.getActivity(
            ctx, 6, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        nm.notify(
            5,
            Notification.Builder(ctx, "quick").setSmallIcon(R.drawable.ic_notif).setContentTitle("Quick add")
                .setContentText(status ?: "Tap Add expense and type like 250 chai")
                .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(open).addAction(action).build()
        )
    }

    fun cancel(ctx: Context) = ctx.getSystemService(NotificationManager::class.java).cancel(5)
}

class QuickAddReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val text = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(QuickAdd.KEY)?.toString().orEmpty()
        val parsed = QuickAdd.parse(text)
        if (parsed == null) { QuickAdd.post(ctx, "Couldn't find an amount. Try 250 chai"); return }
        val db = Db.get(ctx)
        val accounts = db.accounts()
        val acc = accounts.firstOrNull { it.id == Prefs(ctx).defaultAccount } ?: accounts.firstOrNull()
        if (acc == null) { QuickAdd.post(ctx, "Add an account in Artha first"); return }
        val (amount, note) = parsed
        val cat = if (note.isBlank()) 0L else Suggest.fromRules(db.rules(), note, EXPENSE) ?: 0L
        db.saveRecord(Rec(time = System.currentTimeMillis(), type = EXPENSE, amount = amount, note = note, accountId = acc.id, categoryId = cat))
        runCatching { Store.bump() }
        runCatching { ArthaWidget.refresh(ctx) }
        QuickAdd.post(ctx, "Added ${Money.fmt(amount)}" + if (note.isNotBlank()) " for $note" else "")
    }
}

/** The Home screen widget: today's spending, how much is waiting in Review, and an Add button. */
class ArthaWidget : android.appwidget.AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        for (id in ids) mgr.updateAppWidget(id, views(ctx))
    }

    companion object {
        fun refresh(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, ArthaWidget::class.java))
            if (ids.isEmpty()) return
            val v = views(ctx)
            for (id in ids) mgr.updateAppWidget(id, v)
        }

        private fun open(ctx: Context, code: Int, extra: String?): PendingIntent {
            val i = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            if (extra != null) i.putExtra(extra, true)
            return PendingIntent.getActivity(ctx, code, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

        private fun views(ctx: Context): RemoteViews {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_artha)
            val db = Db.get(ctx)
            val locked = AppLock.isSet(ctx)
            val start = Dates.dayStart(System.currentTimeMillis())
            val spent = db.monthTotals(start, Dates.addDays(start, 1)).second
            val n = db.pendingCount()
            rv.setTextViewText(R.id.w_amount, if (locked) "Locked" else Money.fmt(spent))
            rv.setTextViewText(R.id.w_review, if (n == 0) "Nothing to review" else if (n == 1) "1 waiting in Review" else "$n waiting in Review")
            rv.setOnClickPendingIntent(R.id.w_root, open(ctx, 10, null))
            rv.setOnClickPendingIntent(R.id.w_review, open(ctx, 11, "review"))
            rv.setOnClickPendingIntent(R.id.w_add, open(ctx, 12, "add"))
            return rv
        }
    }
}

package com.teacherapp.muallimi.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import androidx.core.app.NotificationCompat
import com.teacherapp.muallimi.R
import com.teacherapp.muallimi.domain.ReminderLogic
import org.json.JSONArray
import org.json.JSONObject

/**
 * Meeting reminders that work with the app closed.
 * For every meeting ONE alarm is pending at a time. When it fires, the notification (same id, so it replaces the previous one) shows the real
 * remaining time - "الاجتماع بعد 30 دقيقة" - with a live countdown clock, and the next step is armed. At the start time it becomes "Now – الآن".
 */
object MeetingReminders {
    private const val PREFS = "muallimi_reminders"
    private const val KEY_ITEMS = "items"
    const val CHANNEL = "muallimi_meetings"
    private const val NOW_WINDOW_MS = 20000L        // within 20 s of the start -> "Now"
    private const val STALE_MS = 30 * 60000L        // a start alarm that arrives 30+ minutes late is dropped

    class Item(val key: String, val start: Long, val lead: Int, val who: String) {
        fun json() = JSONObject().put("key", key).put("start", start).put("lead", lead).put("who", who)
    }

    private fun idOf(key: String) = key.hashCode()
    private fun prefs(c: Context): SharedPreferences = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun canExact(c: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        val am = c.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        return am != null && am.canScheduleExactAlarms()
    }

    private fun intentFor(c: Context, o: JSONObject) = Intent(c, MeetingReminderReceiver::class.java)
        .putExtra("key", o.optString("key")).putExtra("start", o.optLong("start")).putExtra("lead", o.optInt("lead")).putExtra("who", o.optString("who"))

    private fun cancelAlarm(c: Context, o: JSONObject) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val pi = PendingIntent.getBroadcast(c, idOf(o.optString("key")), intentFor(c, o), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
        if (pi != null) { am?.cancel(pi); pi.cancel() }
    }

    private fun armNext(c: Context, o: JSONObject) {
        val next = ReminderLogic.nextFire(o.optLong("start"), o.optInt("lead"), System.currentTimeMillis())
        if (next < 0) return
        val am = c.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = PendingIntent.getBroadcast(c, idOf(o.optString("key")), intentFor(c, o), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        try {
            if (canExact(c)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi) else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
        } catch (e: SecurityException) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi) }
    }

    private fun load(c: Context): JSONArray = try { JSONArray(prefs(c).getString(KEY_ITEMS, "[]")) } catch (e: Exception) { JSONArray() }

    /** Replaces the whole schedule; meetings that were removed / cancelled / moved lose their alarm and notification. */
    @Synchronized
    fun schedule(c: Context, items: List<Item>) {
        val now = System.currentTimeMillis()
        val fresh = JSONArray(); val keys = HashSet<String>()
        for (it in items) { if (it.key.isEmpty() || it.start <= now || it.lead <= 0) continue; fresh.put(it.json()); keys.add(it.key) }
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val old = load(c)
        for (i in 0 until old.length()) {
            val o = old.optJSONObject(i) ?: continue
            cancelAlarm(c, o)
            if (o.optString("key") !in keys) nm?.cancel(idOf(o.optString("key")))
        }
        for (i in 0 until fresh.length()) armNext(c, fresh.getJSONObject(i))
        prefs(c).edit().putString(KEY_ITEMS, fresh.toString()).apply()
    }

    /** After a reboot / app update: arm the next step of every stored meeting again. */
    @Synchronized
    fun rearm(c: Context) { val all = load(c); for (i in 0 until all.length()) all.optJSONObject(i)?.let { armNext(c, it) } }

    /** An alarm fired: show the current state of the meeting and arm the next step. */
    fun fire(c: Context, o: JSONObject) {
        val left = o.optLong("start") - System.currentTimeMillis()
        if (left < -STALE_MS) return
        val isNow = left <= NOW_WINDOW_MS
        post(c, o, isNow, left)
        if (!isNow) armNext(c, o)
    }

    private fun ensureChannel(c: Context, id: String, name: String, desc: String) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.createNotificationChannel(NotificationChannel(id, name, NotificationManager.IMPORTANCE_HIGH).apply { description = desc })
    }

    private fun post(c: Context, o: JSONObject, isNow: Boolean, left: Long) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        ensureChannel(c, CHANNEL, "تنبيهات المواعيد", "تذكير بالمواعيد القادمة مع الوقت المتبقي")
        val who = o.optString("who")
        val title = if (isNow) "Now – الآن" else ReminderLogic.phrase(maxOf(1L, Math.ceil(left / 60000.0).toLong()))
        val launch = c.packageManager.getLaunchIntentForPackage(c.packageName)
        val b = NotificationCompat.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_stat_muallimi).setColor(0xFF0F766E.toInt())
            .setContentTitle(title).setContentText(who).setStyle(NotificationCompat.BigTextStyle().bigText(who))
            .setCategory(NotificationCompat.CATEGORY_EVENT).setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true)
            .setOnlyAlertOnce(!isNow)                       // the countdown updates silently; "Now" alerts again
            .setWhen(o.optLong("start")).setShowWhen(true)
        if (!isNow) b.setUsesChronometer(true).setChronometerCountDown(true).setTimeoutAfter(maxOf(60000L, left + 5 * 60000L))   // the clock counts down by itself between the text updates
        if (launch != null) b.setContentIntent(PendingIntent.getActivity(c, 0, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        try { nm.notify(idOf(o.optString("key")), b.build()) } catch (e: Exception) { /* notifications not allowed */ }
    }

    /** a one-off device notification (late / due payment alerts) */
    fun notifyNow(c: Context, title: String, body: String) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        ensureChannel(c, "muallimi_alerts", "تنبيهات الدفع", "تنبيه بالطلاب المتأخرين والمستحقين للدفع")
        val launch = c.packageManager.getLaunchIntentForPackage(c.packageName)
        val b = NotificationCompat.Builder(c, "muallimi_alerts").setSmallIcon(R.drawable.ic_stat_muallimi).setColor(0xFF0F766E.toInt())
            .setContentTitle(title).setContentText(body).setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true)
        if (launch != null) b.setContentIntent(PendingIntent.getActivity(c, 1, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        try { nm.notify(900000 + (System.nanoTime() % 90000).toInt().let { Math.abs(it) }, b.build()) } catch (e: Exception) { /* not allowed */ }
    }
}

/** Fired by AlarmManager at every reminder step of a meeting. */
class MeetingReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        try {
            val key = intent.getStringExtra("key") ?: return
            if (key.isEmpty()) return
            MeetingReminders.fire(context, JSONObject().put("key", key).put("start", intent.getLongExtra("start", 0L))
                .put("lead", intent.getIntExtra("lead", 0)).put("who", intent.getStringExtra("who") ?: ""))
        } catch (e: Exception) { /* never crash from a receiver */ }
    }
}

/** Alarms are lost on reboot / app update: re-arm the reminders that were scheduled before. */
class MeetingBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) { try { MeetingReminders.rearm(context) } catch (e: Exception) { /* never crash */ } }
}

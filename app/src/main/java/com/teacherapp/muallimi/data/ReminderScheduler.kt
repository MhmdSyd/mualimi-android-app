package com.teacherapp.muallimi.data

import com.teacherapp.muallimi.MuallimiApp
import com.teacherapp.muallimi.domain.parseDT
import com.teacherapp.muallimi.reminders.MeetingReminders
import kotlinx.coroutines.*
import java.time.LocalDate
import java.time.ZoneId

/**
 * Hands the reminders of the next 14 days to the alarm layer (MeetingReminders). Each meeting gets a notification at the chosen lead time whose
 * text and live countdown are refreshed at every step, and "Now – الآن" at the start - even with the app closed. Re-planned (after 0.8 s) on every data change.
 */
class ReminderScheduler(private val app: MuallimiApp) {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var job: Job? = null

    fun request() {
        job?.cancel()
        job = scope.launch { delay(800); try { runNow() } catch (e: Exception) { /* ignore */ } }
    }

    suspend fun runNow() {
        val tid = app.session.token
        if (tid == 0) { MeetingReminders.schedule(app, emptyList()); return }
        val items = app.store.run(notify = false) {
            val today = LocalDate.now()
            val out = mutableListOf<MeetingReminders.Item>()
            val list: List<com.teacherapp.muallimi.domain.EventOut> = this.events(tid, today.atStartOfDay(), today.plusDays(14).atStartOfDay())
            for (e in list) {
                val start = parseDT(e.start).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                if (e.reminder <= 0 || e.cancelled || start <= System.currentTimeMillis()) continue
                val who = if (e.kind == "busy") e.title.ifEmpty { "وقت مشغول" } else e.students.joinToString("، ") { it.name }.ifEmpty { e.title.ifEmpty { "حصة" } }
                out.add(MeetingReminders.Item("${e.id}|${e.start}", start, e.reminder, who))
                if (out.size >= 60) break
            }
            out
        }
        MeetingReminders.schedule(app, items)
    }
}

package com.teacherapp.muallimi.domain

import kotlin.math.max
import kotlin.math.roundToInt

/** Wording and timing of the meeting reminders (shared by the in-app messages and the device notifications). */
object ReminderLogic {
    /** the reminder "steps": at the chosen lead time, then again at these points (when smaller), and finally at the start */
    val STEPS = listOf(180, 120, 60, 30, 15, 10, 5, 1)

    /** "الاجتماع بعد 30 دقيقة" / "الاجتماع بعد ساعتين" / "Now – الآن" */
    fun meetingIn(minutes: Int): String {
        if (minutes <= 0) return "Now – الآن"
        return phrase(minutes.toLong())
    }

    /** "الاجتماع بعد ..." for the remaining minutes (hours are rounded to 5 minutes) */
    fun phrase(minutes: Long): String {
        var mins = minutes
        if (mins >= 60) mins = (mins / 5.0).let { Math.floor(it + 0.5) }.toLong() * 5
        val h = mins / 60; val m = mins % 60
        val hp = when { h == 1L -> "ساعة"; h == 2L -> "ساعتين"; h <= 10 -> "$h ساعات"; else -> "$h ساعة" }
        val mp = when { m == 1L -> "دقيقة"; m == 2L -> "دقيقتين"; m <= 10 -> "$m دقائق"; else -> "$m دقيقة" }
        return "الاجتماع بعد " + (if (h > 0) hp + (if (m > 0) " و$mp" else "") else mp)
    }

    /** the step a meeting with [mins] minutes left is at (0 = start) */
    fun stepOf(mins: Int, lead: Int): Int = if (mins <= 0) 0 else (STEPS.filter { it < lead } + lead).filter { it >= mins }.minOrNull() ?: Int.MAX_VALUE

    /** The earliest step of the meeting that is still in the future (epoch ms), or -1 when none is left. */
    fun nextFire(start: Long, lead: Int, now: Long): Long {
        val offsets = mutableListOf(lead); STEPS.forEach { if (it < lead) offsets.add(it) }; offsets.add(0)
        var best = -1L
        for (off in offsets) { val t = start - off * 60000L; if (t > now + 1500 && (best < 0 || t < best)) best = t }
        return best
    }
}

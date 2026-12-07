package com.mualimi.app.core.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Deterministic Arabic date/time formatting (Western digits, as in the approved design). */
object ArabicDates {
    private val months = listOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")
    private val days = mapOf(
        DayOfWeek.SATURDAY to "السبت", DayOfWeek.SUNDAY to "الأحد", DayOfWeek.MONDAY to "الاثنين",
        DayOfWeek.TUESDAY to "الثلاثاء", DayOfWeek.WEDNESDAY to "الأربعاء", DayOfWeek.THURSDAY to "الخميس", DayOfWeek.FRIDAY to "الجمعة",
    )

    fun dayName(d: LocalDate): String = days.getValue(d.dayOfWeek)
    fun shortDate(d: LocalDate): String = "${d.dayOfMonth} ${months[d.monthValue - 1]}"
    fun fullDate(d: LocalDate): String = "${dayName(d)} ${shortDate(d)}"
    fun dateWithYear(d: LocalDate): String = "${shortDate(d)} ${d.year}"

    fun time(t: LocalTime): String {
        val h12 = if (t.hour % 12 == 0) 12 else t.hour % 12
        return "$h12:${t.minute.toString().padStart(2, '0')} ${if (t.hour < 12) "ص" else "م"}"
    }

    fun timeRange(start: LocalDateTime, minutes: Int): String =
        "${time(start.toLocalTime())} – ${time(start.plusMinutes(minutes.toLong()).toLocalTime())}"

    /** Saturday-based week start (Egypt). */
    fun weekStart(d: LocalDate): LocalDate = d.minusDays(((d.dayOfWeek.value - DayOfWeek.SATURDAY.value + 7) % 7).toLong())
}

/** Converts Arabic-Indic / Persian digits to Latin so numeric input parses. */
fun String.toLatinDigits(): String = map {
    when (it) {
        in '\u0660'..'\u0669' -> '0' + (it - '\u0660')
        in '\u06F0'..'\u06F9' -> '0' + (it - '\u06F0')
        else -> it
    }
}.joinToString("")

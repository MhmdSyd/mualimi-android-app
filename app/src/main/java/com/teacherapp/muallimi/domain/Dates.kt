package com.teacherapp.muallimi.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/* Date helpers: local time, ISO strings, same formats as the JS version ("2026-12-09", "2026-12-09T20:30"). */

private fun p2(n: Int) = n.toString().padStart(2, '0')

fun isoDate(d: LocalDate) = "${d.year.toString().padStart(4, '0')}-${p2(d.monthValue)}-${p2(d.dayOfMonth)}"
fun isoMin(d: LocalDateTime) = "${isoDate(d.toLocalDate())}T${p2(d.hour)}:${p2(d.minute)}"
fun ym(d: LocalDate) = "${d.year.toString().padStart(4, '0')}-${p2(d.monthValue)}"

/** JS weekday: 0 = Sunday .. 6 = Saturday. */
fun jsDow(d: LocalDate) = d.dayOfWeek.value % 7

fun dayDiff(a: LocalDate, b: LocalDate): Long = ChronoUnit.DAYS.between(b, a)
fun dim(y: Int, m0: Int): Int = LocalDate.of(y, 1, 1).plusMonths(m0.toLong()).lengthOfMonth()

private val DATE_RE = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$")
private val DT_RE = Regex("^(\\d{4})-(\\d{2})-(\\d{2})(?:[T ](\\d{2}):(\\d{2})(?::\\d{2})?)?$")

fun parseDate(s: String): LocalDate {
    val m = DATE_RE.matchEntire(s) ?: throw IllegalArgumentException("bad date")
    return try { LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()) }
    catch (e: Exception) { throw IllegalArgumentException("bad date") }
}

fun parseDT(s: String): LocalDateTime {
    val m = DT_RE.matchEntire(s) ?: throw IllegalArgumentException("bad datetime")
    val g = m.groupValues
    return try {
        LocalDateTime.of(g[1].toInt(), g[2].toInt(), g[3].toInt(), g[4].ifEmpty { "0" }.toInt(), g[5].ifEmpty { "0" }.toInt())
    } catch (e: Exception) { throw IllegalArgumentException("bad datetime") }
}

fun endOf(start: String, duration: Int): LocalDateTime = parseDT(start).plusMinutes(duration.toLong())

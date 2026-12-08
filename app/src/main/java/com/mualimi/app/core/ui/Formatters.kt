package com.mualimi.app.core.ui

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/** Money is stored as Long piasters (1/100 pound). Parsing accepts Arabic-Indic digits and both decimal separators. */
object MoneyFormat {
    private const val MAX_MINOR = 100_000_000_00L // 100 million pounds; far above any monthly fee, guards overflow

    /** "١٢٥٫٥" / "125.50" / "1,250" → minor units. Null when blank, negative, malformed or absurdly large. */
    fun parseMinor(text: String): Long? {
        val normalized = buildString {
            for (c in text.trim()) {
                when (c) {
                    in '\u0660'..'\u0669' -> append('0' + (c - '\u0660'))
                    in '\u06F0'..'\u06F9' -> append('0' + (c - '\u06F0'))
                    '\u066B', '.' -> append('.') // Arabic decimal separator / dot
                    ',', '\u066C', ' ', '\u00A0' -> Unit // thousands separators
                    else -> append(c)
                }
            }
        }
        if (!Regex("^\\d+(\\.\\d{1,2})?$").matches(normalized)) return null
        val minor = BigDecimal(normalized).movePointRight(2).setScale(0, RoundingMode.UNNECESSARY)
        if (minor > BigDecimal(MAX_MINOR)) return null
        return minor.toLong()
    }

    /** "1,250" or "1,250.50" (Western digits, grouped). */
    fun format(minor: Long): String {
        val symbols = DecimalFormatSymbols(Locale.US)
        val pattern = if (minor % 100 == 0L) "#,##0" else "#,##0.00"
        return DecimalFormat(pattern, symbols).format(BigDecimal(minor).movePointLeft(2))
    }

    /** Value for an editable field: "150" or "150.5", no grouping. */
    fun editable(minor: Long): String {
        val value = BigDecimal(minor).movePointLeft(2).stripTrailingZeros()
        return value.toPlainString()
    }
}

object ArabicDates {
    private val ARABIC: Locale = Locale.forLanguageTag("ar")

    fun monthName(month: Month): String = month.getDisplayName(TextStyle.FULL, ARABIC)

    /** "ديسمبر 2026" */
    fun monthYear(month: YearMonth): String = "${monthName(month.month)} ${month.year}"

    /** "5 مارس" */
    fun dayMonth(date: LocalDate): String = "${date.dayOfMonth} ${monthName(date.month)}"

    /** "5 مارس 2026" */
    fun dateWithYear(date: LocalDate): String = "${dayMonth(date)} ${date.year}"

    /** "الأحد" */
    fun dayName(date: LocalDate): String = date.dayOfWeek.getDisplayName(TextStyle.FULL, ARABIC)

    /** "الأحد 27 ديسمبر" */
    fun fullDate(date: LocalDate): String = "${dayName(date)} ${dayMonth(date)}"

    /** "4:30 م" */
    fun time(time: java.time.LocalTime): String = minuteOfDay(time.hour * 60 + time.minute)

    /** "4:30 م" from minutes since midnight. */
    fun minuteOfDay(minutes: Int): String {
        val h = (minutes / 60) % 24
        val h12 = if (h % 12 == 0) 12 else h % 12
        return "$h12:${(minutes % 60).toString().padStart(2, '0')} ${if (h < 12) "ص" else "م"}"
    }

    /** "4:00 – 4:30 م" */
    fun timeRange(startMinute: Int, durationMinutes: Int): String =
        "${minuteOfDay(startMinute)} – ${minuteOfDay(startMinute + durationMinutes)}"

    /** Weeks start on Saturday (Egypt). */
    fun weekStart(date: LocalDate): LocalDate =
        date.minusDays(((date.dayOfWeek.value - java.time.DayOfWeek.SATURDAY.value + 7) % 7).toLong())
}

/** Keeps only digits; converts Arabic-Indic / Persian digits to Latin first. */
fun String.digitsOnly(): String = buildString {
    for (c in this@digitsOnly) when (c) {
        in '\u0660'..'\u0669' -> append('0' + (c - '\u0660'))
        in '\u06F0'..'\u06F9' -> append('0' + (c - '\u06F0'))
        in '0'..'9' -> append(c)
        else -> Unit
    }
}

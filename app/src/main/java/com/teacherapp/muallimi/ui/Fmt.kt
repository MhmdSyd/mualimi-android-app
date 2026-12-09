package com.teacherapp.muallimi.ui

import com.teacherapp.muallimi.domain.*
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.ZoneId
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

/** Formatting + small rules shared by the screens (the web app's helpers). Arabic names, Latin digits: locale ar-EG-u-nu-latn. */
object Fmt {
    val L: Locale = Locale.forLanguageTag("ar-EG-u-nu-latn")
    private val fTime = DateTimeFormatter.ofPattern("h:mm a", L)
    private val fLong = DateTimeFormatter.ofPattern("EEEE، d MMMM", L)
    private val fShort = DateTimeFormatter.ofPattern("d MMMM", L)
    private val fMonth = DateTimeFormatter.ofPattern("MMMM", L)
    private val fMonthYear = DateTimeFormatter.ofPattern("MMMM yyyy", L)
    private val fDayName = DateTimeFormatter.ofPattern("EEEE", L)

    fun tm(d: LocalDateTime): String = fTime.format(d)
    fun tm(start: String) = tm(parseDT(start))
    fun tm(t: java.time.LocalTime): String = fTime.format(t)
    private val fFull = DateTimeFormatter.ofPattern("d MMMM yyyy", L)
    fun dFull(d: LocalDate): String = fFull.format(d)
    fun dLong(d: LocalDate): String = fLong.format(d)
    fun dShort(d: LocalDate): String = fShort.format(d)
    fun dShort(iso: String): String = fShort.format(parseDate(iso))
    fun monthName(d: LocalDate): String = fMonth.format(d)
    fun monthYear(M: String): String = fMonthYear.format(monthOf(M))
    fun dayName(d: LocalDate): String = fDayName.format(d)
    fun monthOf(ym: String): LocalDate { val (y, m) = ym.split("-").map { it.toInt() }; return LocalDate.of(y, m, 1) }
    fun shiftMonth(M: String, n: Int): String = ym(monthOf(M).plusMonths(n.toLong()))
    /** 300.0 -> "300", 12.5 -> "12.5" (the web app prints numbers as they are) */
    fun fee(d: Double): String = if (d % 1.0 == 0.0) d.toLong().toString() else d.toString()
    fun money(n: Double): String = NumberFormat.getNumberInstance(L).apply { maximumFractionDigits = 2 }.format(n)
    /** "2026-12-09T14:05" (local) or "2026-12-09T12:05:00.000Z" (UTC) -> "9 ديسمبر 2026، 2:05 م" */
    fun stamp(iso: String): String = try {
        val ldt = if (iso.endsWith("Z") || iso.contains("+")) java.time.Instant.parse(if (iso.endsWith("Z")) iso else java.time.OffsetDateTime.parse(iso).toInstant().toString()).atZone(ZoneId.systemDefault()).toLocalDateTime() else LocalDateTime.parse(iso.take(16))
        DateTimeFormatter.ofPattern("d MMM yyyy، h:mm a", L).format(ldt)
    } catch (e: Exception) { iso }
    fun dateTime(iso: String): String = DateTimeFormatter.ofPattern("d MMM yyyy، h:mm a", L).format(LocalDateTime.parse(iso.removeSuffix("Z").take(19)))

    val STATUS = mapOf("paid" to ("تم الدفع" to "g"), "due" to ("مستحق الدفع" to "o"), "late" to ("متأخر" to "rd"), "not_due" to ("غير مستحق الدفع" to "gr"))
    val TYPE = mapOf("prepaid" to "مقدم", "postpaid" to "مؤخر")
    val CALC = mapOf("monthly" to "شهري", "lessons" to "عدد حصص")

    fun meetingIn(minutes: Int): String = ReminderLogic.meetingIn(minutes)
    val REM_STEPS get() = ReminderLogic.STEPS
    fun stepOf(mins: Int, lead: Int): Int = ReminderLogic.stepOf(mins, lead)

    /* ---- events ---- */
    fun now(): LocalDateTime = LocalDateTime.now(ZoneId.systemDefault())
    fun evEnd(e: EventOut): LocalDateTime = endOf(e.start, e.duration)
    fun isPast(e: EventOut) = evEnd(e).isBefore(now())
    fun evTitle(e: EventOut): String = if (e.kind == "busy") "وقت مشغول: " + e.title else e.title.ifEmpty { if (e.students.size == 1) e.students[0].name else "حصة" }
    fun evWho(e: EventOut): String = if (e.kind == "busy") "شخصي" else e.students.joinToString("، ") { it.name }.ifEmpty { "—" }
    fun evKind(e: EventOut): String = if (e.kind == "busy") "مشغول" else if (e.students.size > 1) "مجموعة" else "فردي"

    /** lectures of today that are not cancelled and have not finished yet (a lecture in progress still counts) */
    fun remainingOf(evs: List<EventOut>): Int = evs.count { it.kind == "lecture" && !it.cancelled && evEnd(it).isAfter(now()) }

    class DayAction(val undo: Boolean, val n: Int, val label: String)
    /** what the one-tap "whole day" button does for the events of one day (null = nothing to do) */
    fun dayAction(evs: List<EventOut>): DayAction? {
        val lec = evs.filter { it.kind == "lecture" }
        val open = lec.filter { !it.cancelled && !isPast(it) }
        if (open.isNotEmpty()) return DayAction(false, open.size, "إلغاء كل حصص اليوم")
        val cx = lec.filter { it.cancelled }
        return if (cx.isNotEmpty()) DayAction(true, cx.size, "إعادة تفعيل حصص اليوم") else null
    }

    /** the "next payment / due date" line of a student card */
    fun nextText(s: StudentView): String {
        val st = s.s
        if (st.calc == "lessons") return "الحصة ${st.lessonCount} من ${st.lessonsPer}"
        if (s.info.cycleStart.isNotEmpty()) {
            if (s.status == "late") return "عن دورة " + dShort(s.info.cycleStart)
            return dShort(s.info.dueDate)
        }
        val now = LocalDate.now(); val cur = monthName(now); val nxt = monthName(now.withDayOfMonth(1).plusMonths(1))
        val last = now.lengthOfMonth()
        if (s.status == "late") return "عن شهر " + monthName(monthOf(s.info.payMonth))
        if (st.payType == "prepaid") return if (s.status == "due") "5 $cur" else "1 $nxt"
        fun open(d: LocalDate) = d.lengthOfMonth() - 4
        return when (s.status) { "due" -> "$last $cur"; "paid" -> "${open(now.plusMonths(1))} $nxt"; else -> "${open(now)} $cur" }
    }
}

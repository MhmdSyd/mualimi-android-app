package com.teacherapp.muallimi.domain

import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min

/*
 * Payment status rules (port of local-api.js). Pure functions - no database access.
 *  - monthly  : cycles counted from a reference date (cycle_ym / cycle_day)
 *      prepaid  (مقدم) : due during the first 5 days of the cycle, late afterwards
 *      postpaid (مؤخر) : due during the LAST 5 days of the cycle, late once the next cycle has started
 *  - lessons  : counter of finished lectures (see Repo.processLessons)
 */
object Status {
    const val PREPAID_GRACE = 2

    fun cycleStart(s: Student, k: Int): LocalDate {
        val (y, m) = s.cycleYm.split("-").map { it.toInt() }
        val d = LocalDate.of(y, m, 1).plusMonths(k.toLong())
        return d.withDayOfMonth(min(s.cycleDay, d.lengthOfMonth()))
    }

    fun cycleKey(s: Student, k: Int) = ym(cycleStart(s, k))

    /** paid: months with a payment; paidOn: month -> date the payment was made (only real payments, to recognise a LATE payment). */
    fun monthlyStatus(s: Student, paid: Set<String>, today: LocalDate, paidOn: Map<String, String>?): StatusInfo {
        val (y, m) = s.cycleYm.split("-").map { it.toInt() }
        var c = (today.year * 12 + today.monthValue - 1) - (y * 12 + m - 1)
        while (cycleStart(s, c) > today) c--
        while (cycleStart(s, c + 1) <= today) c++
        fun S(k: Int) = cycleStart(s, k)
        fun out(status: String, k: Int, due: LocalDate?) = StatusInfo(status, cycleKey(s, k), due?.let { isoDate(it) } ?: "", isoDate(S(k)))
        if (s.payType == "postpaid") {
            // the cycle is reference date -> same date next month (28..31 days); its LAST 5 DAYS are the payment window
            fun open(k: Int) = S(k + 1).minusDays(5)
            if (c < 0) return out("not_due", 0, open(0))
            if (c >= 1 && !paid.contains(cycleKey(s, c - 1))) return out("late", c - 1, null)   // the previous cycle ended unpaid
            if (paid.contains(cycleKey(s, c))) return out("paid", c, open(c + 1))
            // previous cycle paid AFTER it had ended (late payment): shows "paid" at once and stays paid until the last-5-days window opens
            val pd = if (c >= 1) paidOn?.get(cycleKey(s, c - 1)) else null
            if (!pd.isNullOrEmpty() && pd >= isoDate(S(c)) && today < open(c)) return out("paid", c - 1, open(c))
            return if (today >= open(c)) out("due", c, S(c + 1).minusDays(1)) else out("not_due", c, open(c))
        }
        if (c < 0) return out("not_due", 0, S(0))
        if (paid.contains(cycleKey(s, c))) return out("paid", c, S(c + 1))
        val deadline = S(c).plusDays(4)
        return if (today <= deadline) out("due", c, deadline) else out("late", c, null)
    }

    /** Lessons counter. A student who paid is always "paid"; the counter rules only apply to students who have NOT paid. */
    fun lessonsStatus(s: Student): StatusInfo {
        val n = if (s.lessonsPer != 0) s.lessonsPer else 8
        val c = s.lessonCount
        val status = when {
            s.lessonsPaid != 0 -> "paid"
            s.payType == "prepaid" -> if (c > PREPAID_GRACE) "late" else "due"
            else -> if (c > n) "late" else if (c == n) "due" else "not_due"
        }
        return StatusInfo(status, "L")
    }

    /** Students saved before dated cycles existed: calendar-month rules. */
    fun legacyStatus(s: Student, paid: Set<String>, today: LocalDate): StatusInfo {
        val cur = ym(today)
        val prevLast = today.withDayOfMonth(1).minusDays(1)
        val prev = ym(prevLast)
        val start = try { parseDate(s.startDate.ifEmpty { s.createdAt }) } catch (e: Exception) { today }
        if (s.payType == "postpaid") {
            if (start <= prevLast && !paid.contains(prev)) return StatusInfo("late", prev)
            if (paid.contains(cur)) return StatusInfo("paid", cur)
            return StatusInfo(if (today.dayOfMonth >= dim(today.year, today.monthValue - 1) - 4) "due" else "not_due", cur)
        }
        if (paid.contains(cur)) return StatusInfo("paid", cur)
        if (ym(start) == cur && start.dayOfMonth > 5) return StatusInfo("due", cur)
        return StatusInfo(if (today.dayOfMonth <= 5) "due" else "late", cur)
    }

    fun statusFor(s: Student, paid: Set<String>, today: LocalDate, paidOn: Map<String, String>?): StatusInfo = when {
        s.calc == "lessons" -> lessonsStatus(s)
        s.anchorKind.isEmpty() -> legacyStatus(s, paid, today)
        else -> monthlyStatus(s, paid, today, paidOn)
    }

    /** Index of the cycle whose payment BECOMES DUE in month M ("YYYY-MM"), or null. */
    fun dueCycle(s: Student, M: String): Int? {
        val (y, m) = s.cycleYm.split("-").map { it.toInt() }
        val (My, Mm) = M.split("-").map { it.toInt() }
        val k0 = (My * 12 + Mm - 1) - (y * 12 + m - 1)
        for (k in max(0, k0 - 2)..(k0 + 2)) {
            val open = if (s.payType == "postpaid") cycleStart(s, k + 1).minusDays(5) else cycleStart(s, k)
            if (ym(open) == M) return k
        }
        return null
    }
}

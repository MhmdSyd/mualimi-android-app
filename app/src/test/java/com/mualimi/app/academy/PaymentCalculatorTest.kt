package com.mualimi.app.academy

import com.mualimi.app.domain.academy.AnchorKind
import com.mualimi.app.domain.academy.CalcMethod
import com.mualimi.app.domain.academy.Payment
import com.mualimi.app.domain.academy.PaymentCalculator
import com.mualimi.app.domain.academy.PaymentStatus.Due
import com.mualimi.app.domain.academy.PaymentStatus.Late
import com.mualimi.app.domain.academy.PaymentStatus.NotDue
import com.mualimi.app.domain.academy.PaymentStatus.Paid
import com.mualimi.app.domain.academy.PaymentType
import com.mualimi.app.domain.academy.Student
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

private fun d(s: String) = LocalDate.parse(s)

internal fun monthlyStudent(kind: AnchorKind, anchor: String, type: PaymentType) =
    Student("s1", "طالب", 12, "", "", "", 500.0, CalcMethod.Monthly, type, kind, d(anchor))

internal fun lessonsStudent(counter: Int, per: Int = 8, paid: Boolean = false) =
    Student("s2", "طالب", 12, "", "", "", 600.0, CalcMethod.Lessons, PaymentType.Advance, AnchorKind.FirstLesson, d("2026-12-01"), per, counter, paid)

private fun paid(cycle: String, id: String = "p-$cycle") = Payment(id, "s1", d(cycle), 500.0, d(cycle), null)

class PaymentCalculatorTest {
    private fun status(s: Student, today: String, payments: List<Payment> = emptyList()) = PaymentCalculator.info(s, payments, d(today)).status

    @Test fun `advance monthly from first lesson - first five days of the cycle`() {
        val s = monthlyStudent(AnchorKind.FirstLesson, "2026-12-03", PaymentType.Advance)
        assertEquals(NotDue, status(s, "2026-12-02"))
        assertEquals(Due, status(s, "2026-12-03"))
        assertEquals(Due, status(s, "2026-12-07"))
        assertEquals(Late, status(s, "2026-12-08"))
    }

    @Test fun `after paying the cycle the student shows paid until the next window opens then repeats monthly`() {
        val s = monthlyStudent(AnchorKind.FirstLesson, "2026-12-03", PaymentType.Advance)
        val p = listOf(paid("2026-12-03"))
        assertEquals(Paid, status(s, "2026-12-05", p))
        assertEquals(Paid, status(s, "2027-01-02", p))
        assertEquals(Due, status(s, "2027-01-03", p))
        assertEquals(Late, status(s, "2027-01-08", p))
    }

    @Test fun `deferred monthly - day 25 until end of cycle`() {
        val s = monthlyStudent(AnchorKind.FirstLesson, "2026-12-01", PaymentType.Deferred)
        assertEquals(NotDue, status(s, "2026-12-24"))
        assertEquals(Due, status(s, "2026-12-25"))
        assertEquals(Due, status(s, "2026-12-31"))
        assertEquals(Late, status(s, "2027-01-01"))
    }

    @Test fun `advance from last payment date - next cycle starts one month later`() {
        val s = monthlyStudent(AnchorKind.LastPayment, "2026-11-03", PaymentType.Advance)
        assertEquals(Paid, status(s, "2026-11-20"))
        assertEquals(Due, status(s, "2026-12-03"))
        assertEquals(Late, status(s, "2026-12-08"))
        assertEquals(d("2026-12-03"), PaymentCalculator.info(s, emptyList(), d("2026-11-20")).cycleStart)
    }

    @Test fun `deferred from last payment date uses the student's own cycle not the calendar month`() {
        val s = monthlyStudent(AnchorKind.LastPayment, "2026-11-28", PaymentType.Deferred)
        assertEquals(Paid, status(s, "2026-12-22"))
        assertEquals(Due, status(s, "2026-12-23"))
        assertEquals(Due, status(s, "2026-12-28"))
        assertEquals(Late, status(s, "2026-12-29"))
    }

    @Test fun `month end anchors do not drift`() {
        val s = monthlyStudent(AnchorKind.FirstLesson, "2027-01-31", PaymentType.Advance)
        val payments = listOf(paid("2027-01-31"), paid("2027-02-28"))
        assertEquals(d("2027-03-31"), PaymentCalculator.info(s, payments, d("2027-03-01")).cycleStart)
    }

    @Test fun `a late cycle stays late until it is paid then the next cycle is evaluated`() {
        val s = monthlyStudent(AnchorKind.FirstLesson, "2026-10-03", PaymentType.Advance)
        assertEquals(Late, status(s, "2026-12-20"))
        val p = listOf(paid("2026-10-03"))
        assertEquals(Late, status(s, "2026-12-20", p)) // November still unpaid
        assertEquals(Paid, status(s, "2026-12-20", p + paid("2026-11-03") + paid("2026-12-03")))
    }

    @Test fun `lessons - due exactly when the counter reaches the agreed number`() {
        assertEquals(NotDue, status(lessonsStudent(7), "2026-12-10"))
        assertEquals(Due, status(lessonsStudent(8), "2026-12-10"))
        assertEquals(Due, status(lessonsStudent(10, per = 8), "2026-12-10"))
        assertEquals(Due, status(lessonsStudent(12, per = 12), "2026-12-10"))
        assertEquals(Paid, status(lessonsStudent(3, paid = true), "2026-12-10"))
        assertEquals(5, PaymentCalculator.info(lessonsStudent(3), emptyList(), d("2026-12-10")).lessonsRemaining)
    }
}

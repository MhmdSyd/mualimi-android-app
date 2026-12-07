package com.mualimi.app.academy

import com.mualimi.app.domain.academy.AcademyData
import com.mualimi.app.domain.academy.AnchorKind
import com.mualimi.app.domain.academy.Lesson
import com.mualimi.app.domain.academy.PaymentCalculator
import com.mualimi.app.domain.academy.PaymentStatus
import com.mualimi.app.domain.academy.PaymentType
import com.mualimi.app.domain.academy.addLocation
import com.mualimi.app.domain.academy.completeElapsed
import com.mualimi.app.domain.academy.deleteLocation
import com.mualimi.app.domain.academy.deleteStudent
import com.mualimi.app.domain.academy.recordPayment
import com.mualimi.app.domain.academy.renameLocation
import com.mualimi.app.domain.academy.upsertLesson
import com.mualimi.app.domain.academy.upsertStudent
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

private fun lesson(id: String, start: String, min: Int, vararg students: String, busy: Boolean = false) =
    Lesson(id, "", students.toList(), LocalDateTime.parse(start), min, "طنبشا", null, isBusy = busy)

class ReducersTest {
    private val today = LocalDate.parse("2026-12-10")
    private fun counter(data: AcademyData, id: String) = data.students.first { it.id == id }.lessonCounter

    @Test fun `completed lessons increase the counter once and are idempotent`() {
        val data = AcademyData(
            students = listOf(lessonsStudent(3)),
            lessons = listOf(lesson("l1", "2026-12-10T10:00", 30, "s2"), lesson("l2", "2026-12-10T12:00", 60, "s2")),
        )
        val now = LocalDateTime.parse("2026-12-10T11:00")
        val once = data.completeElapsed(now)
        assertEquals(4, counter(once, "s2"))
        assertTrue(once.lessons.first { it.id == "l1" }.completed)
        assertFalse(once.lessons.first { it.id == "l2" }.completed)
        assertSame(once, once.completeElapsed(now)) // nothing new => same instance
        assertEquals(5, counter(once.completeElapsed(LocalDateTime.parse("2026-12-10T13:00")), "s2"))
    }

    @Test fun `a lesson counts exactly when it ends`() {
        val data = AcademyData(students = listOf(lessonsStudent(0)), lessons = listOf(lesson("l1", "2026-12-10T10:00", 30, "s2")))
        assertEquals(0, counter(data.completeElapsed(LocalDateTime.parse("2026-12-10T10:29")), "s2"))
        assertEquals(1, counter(data.completeElapsed(LocalDateTime.parse("2026-12-10T10:30")), "s2"))
    }

    @Test fun `busy slots and monthly students are not counted and group lessons count for every student`() {
        val monthly = monthlyStudent(AnchorKind.FirstLesson, "2026-12-01", PaymentType.Advance)
        val data = AcademyData(
            students = listOf(lessonsStudent(0), lessonsStudent(7).copy(id = "s3"), monthly),
            lessons = listOf(lesson("g", "2026-12-10T09:00", 60, "s2", "s3", "s1"), lesson("b", "2026-12-10T09:00", 60, busy = true)),
        )
        val r = data.completeElapsed(LocalDateTime.parse("2026-12-10T12:00"))
        assertEquals(1, counter(r, "s2"))
        assertEquals(8, counter(r, "s3"))
        assertEquals(PaymentStatus.Due, PaymentCalculator.info(r.students.first { it.id == "s3" }, r.payments, today).status)
        assertEquals(0, counter(r, "s1"))
        assertFalse(r.lessons.first { it.id == "b" }.completed)
    }

    @Test fun `confirming a lessons payment subtracts the paid lessons and starts the next cycle`() {
        val data = AcademyData(students = listOf(lessonsStudent(8)))
        val r = data.recordPayment("s2", today, "p1")
        assertEquals(0, counter(r, "s2"))
        assertEquals(PaymentStatus.Paid, PaymentCalculator.info(r.students[0], r.payments, today).status)
        assertEquals(8, r.payments.single().lessonsPaid)
    }

    @Test fun `lessons beyond the cycle carry forward and early payment leaves prepaid credit`() {
        assertEquals(2, counter(AcademyData(students = listOf(lessonsStudent(10))).recordPayment("s2", today, "p"), "s2"))
        val early = AcademyData(students = listOf(lessonsStudent(5))).recordPayment("s2", today, "p")
        assertEquals(-3, counter(early, "s2"))
        val later = early.copy(students = early.students.map { it.copy(lessonCounter = it.lessonCounter + 10) })
        assertEquals(PaymentStatus.Paid, PaymentCalculator.info(later.students[0], later.payments, today).status)
        val reached = early.copy(students = early.students.map { it.copy(lessonCounter = it.lessonCounter + 11) })
        assertEquals(PaymentStatus.Due, PaymentCalculator.info(reached.students[0], reached.payments, today).status)
    }

    @Test fun `confirming a monthly payment covers the cycle and moves the due date a month ahead`() {
        val s = monthlyStudent(AnchorKind.FirstLesson, "2026-12-03", PaymentType.Advance)
        val data = AcademyData(students = listOf(s)).recordPayment("s1", LocalDate.parse("2026-12-04"), "p1")
        val info = PaymentCalculator.info(s, data.payments, LocalDate.parse("2026-12-05"))
        assertEquals(PaymentStatus.Paid, info.status)
        assertEquals(LocalDate.parse("2027-01-03"), info.cycleStart)
        assertEquals(LocalDate.parse("2026-12-03"), data.payments.single().coversCycle)
    }

    @Test fun `deleting a student cleans payments and lessons`() {
        val data = AcademyData(
            students = listOf(lessonsStudent(0), lessonsStudent(0).copy(id = "s3")),
            lessons = listOf(lesson("solo", "2026-12-11T10:00", 30, "s2"), lesson("group", "2026-12-11T11:00", 30, "s2", "s3"), lesson("busy", "2026-12-11T12:00", 30, busy = true)),
        ).recordPayment("s2", today, "p1")
        val r = data.deleteStudent("s2")
        assertEquals(listOf("s3"), r.students.map { it.id })
        assertTrue(r.payments.isEmpty())
        assertEquals(listOf("group", "busy"), r.lessons.map { it.id })
        assertEquals(listOf("s3"), r.lessons.first().studentIds)
    }

    @Test fun `saving a lesson remembers its meet link and location`() {
        val r = AcademyData().upsertLesson(lesson("l", "2026-12-11T10:00", 30, "s2").copy(meetLink = "meet.google.com/abc", location = "المنصورة"))
        assertEquals(listOf("meet.google.com/abc"), r.meetLinks)
        assertTrue("المنصورة" in r.locations)
        val again = r.upsertLesson(lesson("l2", "2026-12-12T10:00", 30, "s2").copy(meetLink = "meet.google.com/abc"))
        assertEquals(1, again.meetLinks.size) // reusable link is stored once
    }

    @Test fun `locations can be added renamed and deleted`() {
        var d = AcademyData()
        assertEquals(listOf("طنبشا", "أونلاين", "بركة السبع"), d.locations)
        d = d.addLocation(" المنصورة ").addLocation("أونلاين").addLocation("  ")
        assertEquals(4, d.locations.size)
        d = d.upsertStudent(lessonsStudent(0)).upsertLesson(lesson("l", "2026-12-11T10:00", 30, "s2").copy(location = "طنبشا"))
        d = d.renameLocation("طنبشا", "طنطا")
        assertTrue("طنطا" in d.locations && "طنبشا" !in d.locations)
        assertEquals("طنطا", d.lessons.single().location)
        assertEquals(d, d.renameLocation("طنطا", "أونلاين")) // duplicate name rejected
        d = d.deleteLocation("طنطا")
        assertEquals("طنطا", d.lessons.single().location) // history keeps its text
        assertFalse("طنطا" in d.locations)
    }
}

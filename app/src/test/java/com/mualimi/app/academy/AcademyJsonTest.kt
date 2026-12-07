package com.mualimi.app.academy

import com.mualimi.app.data.academy.AcademyJson
import com.mualimi.app.domain.academy.AcademyData
import com.mualimi.app.domain.academy.AnchorKind
import com.mualimi.app.domain.academy.Lesson
import com.mualimi.app.domain.academy.Payment
import com.mualimi.app.domain.academy.PaymentType
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AcademyJsonTest {
    @Test fun `everything survives a round trip`() {
        val data = AcademyData(
            students = listOf(lessonsStudent(-3, 12, true), monthlyStudent(AnchorKind.LastPayment, "2026-11-03", PaymentType.Deferred).copy(age = null)),
            lessons = listOf(
                Lesson("l1", "سارة", listOf("s2"), LocalDateTime.parse("2026-12-10T16:00"), 45, "أونلاين", "meet.google.com/abc", completed = true),
                Lesson("b1", "طبيب", emptyList(), LocalDateTime.parse("2026-12-10T19:30"), 60, "", null, isBusy = true),
            ),
            payments = listOf(Payment("p1", "s1", LocalDate.parse("2026-12-03"), 500.0, LocalDate.parse("2026-12-03"), null), Payment("p2", "s2", LocalDate.parse("2026-12-04"), 600.0, null, 12)),
            locations = listOf("طنبشا", "المنصورة"),
            meetLinks = listOf("meet.google.com/abc"),
        )
        assertEquals(data, AcademyJson.decode(AcademyJson.encode(data)))
    }

    @Test fun `older or partial data keeps its information and gets defaults`() {
        val old = """{"students":[{"id":"1","name":"سارة","paymentType":"مسبق الدفع","anchorDate":"2026-01-05","amount":400}],
            "lessons":[{"id":"l","startAt":"2026-01-06T10:00","studentIds":["1"]}]}"""
        val d = AcademyJson.decode(old)
        assertEquals(PaymentType.Advance, d.students.single().paymentType)
        assertEquals("سارة", d.students.single().name)
        assertEquals(30, d.lessons.single().durationMin)
        assertEquals(3, d.locations.size)
        assertTrue(AcademyJson.decode("").students.isEmpty())
    }

    @Test fun `malformed json throws so it is never mistaken for empty data`() {
        try { AcademyJson.decode("{not json"); assertTrue("must throw", false) } catch (_: Exception) { }
    }
}

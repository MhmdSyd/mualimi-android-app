package com.mualimi.app.academy

import com.mualimi.app.domain.academy.Lesson
import com.mualimi.app.presentation.features.schedule.layoutColumns
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class TimelineLayoutTest {
    private fun l(id: String, start: String, min: Int) = Lesson(id, "", listOf("x"), LocalDateTime.parse("2026-12-10T$start"), min, "", null)

    @Test fun `overlapping lessons are placed side by side and separate ones are full width`() {
        val r = layoutColumns(listOf(l("a", "10:00", 60), l("b", "10:30", 30), l("e", "11:00", 30), l("c", "12:00", 15)))
            .associate { it.first.id to (it.second to it.third) }
        assertEquals(0 to 2, r["a"])
        assertEquals(1 to 2, r["b"])
        assertEquals(0 to 1, r["e"]) // starts when the others end: new cluster
        assertEquals(0 to 1, r["c"])
    }

    @Test fun `three way overlap uses three columns`() {
        val r = layoutColumns(listOf(l("a", "10:00", 60), l("b", "10:30", 30), l("d", "10:45", 15))).map { it.third }
        assertEquals(listOf(3, 3, 3), r)
    }
}

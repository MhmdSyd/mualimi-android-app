package com.mualimi.app.domain

import com.mualimi.app.core.ui.MoneyFormat
import com.mualimi.app.domain.payment.SystemDateProvider
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DateAndMoneyTest {
    private val cairo = ZoneId.of("Africa/Cairo")

    @Test fun todayUsesTheTeachersLocalDate() {
        val provider = SystemDateProvider { ZonedDateTime.of(2026, 12, 31, 23, 59, 0, 0, cairo) }
        assertEquals(LocalDate.of(2026, 12, 31), provider.today())
    }

    @Test fun timestampsConvertInTheLocalZone() {
        val provider = SystemDateProvider { ZonedDateTime.of(2026, 12, 31, 12, 0, 0, 0, cairo) }
        val utcLate = ZonedDateTime.of(2026, 12, 31, 22, 30, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli()
        assertEquals(LocalDate.of(2027, 1, 1), provider.toLocalDate(utcLate)) // already January in Cairo (UTC+2)
    }

    @Test fun emitsANewDateWhenMidnightPasses() = runTest {
        val base = ZonedDateTime.of(2026, 12, 31, 23, 59, 30, 0, cairo)
        val provider = SystemDateProvider { base.plus(testScheduler.currentTime, ChronoUnit.MILLIS) }
        val seen = mutableListOf<LocalDate>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { provider.observeToday().toList(seen) }
        advanceTimeBy(120_000)
        runCurrent()
        assertEquals(listOf(LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 1)), seen)
    }

    @Test fun parsesAmounts() {
        assertEquals(15_000L, MoneyFormat.parseMinor("150"))
        assertEquals(15_050L, MoneyFormat.parseMinor("150.5"))
        assertEquals(12_550L, MoneyFormat.parseMinor("١٢٥٫٥"))
        assertEquals(125_000L, MoneyFormat.parseMinor("1,250"))
        assertNull(MoneyFormat.parseMinor(""))
        assertNull(MoneyFormat.parseMinor("-5"))
        assertNull(MoneyFormat.parseMinor("12a"))
        assertNull(MoneyFormat.parseMinor("1.234"))
        assertNull(MoneyFormat.parseMinor("999999999999999"))
    }

    @Test fun formatsAmounts() {
        assertEquals("1,250", MoneyFormat.format(125_000))
        assertEquals("1,250.50", MoneyFormat.format(125_050))
        assertEquals("150", MoneyFormat.editable(15_000))
        assertEquals("150.5", MoneyFormat.editable(15_050))
    }
}

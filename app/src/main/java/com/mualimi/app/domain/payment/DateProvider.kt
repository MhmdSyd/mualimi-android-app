package com.mualimi.app.domain.payment

import com.mualimi.app.domain.model.Student
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

/** The teacher's local calendar date. Abstracted so payment logic is testable and never reads the clock directly. */
interface DateProvider {
    fun today(): LocalDate

    /** Emits today's date immediately and again whenever the local date changes (midnight, time-zone or clock change). */
    fun observeToday(): Flow<LocalDate>

    /** Converts an epoch-millisecond timestamp to a date in the teacher's current time zone. */
    fun toLocalDate(epochMillis: Long): LocalDate
}

@Singleton
class SystemDateProvider(private val now: () -> ZonedDateTime) : DateProvider {
    // ZonedDateTime.now() re-reads the device time zone on every call, so a zone change is picked up.
    @Inject constructor() : this({ ZonedDateTime.now() })

    override fun today(): LocalDate = now().toLocalDate()

    override fun observeToday(): Flow<LocalDate> = flow {
        while (true) {
            val current = now()
            emit(current.toLocalDate())
            val untilMidnight = Duration.between(current, current.toLocalDate().plusDays(1).atStartOfDay(current.zone)).toMillis()
            // Re-check at least once a minute: coroutine delays pause while the device sleeps,
            // so a single long sleep until midnight could fire late.
            delay(untilMidnight.coerceIn(1_000L, POLL_MILLIS))
        }
    }.distinctUntilChanged()

    override fun toLocalDate(epochMillis: Long): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(now().zone).toLocalDate()

    private companion object {
        const val POLL_MILLIS = 60_000L
    }
}

/** The date the student was added, or null when unknown (records created before timestamps were stored). */
fun DateProvider.enrolledOn(student: Student): LocalDate? =
    student.createdAt.takeIf { it > 0 }?.let(::toLocalDate)

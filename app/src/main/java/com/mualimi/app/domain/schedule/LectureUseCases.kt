package com.mualimi.app.domain.schedule

import com.mualimi.app.core.result.AppResult
import com.mualimi.app.domain.repository.LectureRepository
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay

/** Cancel one lesson. It stays in the schedule (shown disabled) and is never counted for lesson-based students. */
class CancelLectureUseCase @Inject constructor(private val lectures: LectureRepository) {
    suspend operator fun invoke(teacherId: String, lectureId: String): AppResult<Unit> = lectures.cancel(teacherId, lectureId)
}

class RestoreLectureUseCase @Inject constructor(private val lectures: LectureRepository) {
    suspend operator fun invoke(teacherId: String, lectureId: String): AppResult<Unit> = lectures.restore(teacherId, lectureId)
}

/** Cancel every active lesson of [date] in one step (busy slots are not lessons and stay). Returns how many were cancelled. */
class CancelDayUseCase @Inject constructor(private val lectures: LectureRepository) {
    suspend operator fun invoke(teacherId: String, date: LocalDate): AppResult<Int> = lectures.cancelDay(teacherId, date.toEpochDay())
}

/** Counts lessons that have ended (and were not cancelled) toward lesson-based students, exactly once per lesson. */
class CompleteElapsedLecturesUseCase @Inject constructor(private val lectures: LectureRepository) {
    suspend operator fun invoke(teacherId: String, now: LocalDateTime): AppResult<Int> =
        lectures.completeElapsed(teacherId, now.toLocalDate().toEpochDay(), now.hour * 60 + now.minute)
}

/** Keeps counting while the app process is alive; whatever ended while it was not running is caught up on the next start. */
@Singleton
class LectureCompletionRunner @Inject constructor(private val complete: CompleteElapsedLecturesUseCase) {
    suspend fun run(teacherId: String): Nothing {
        while (true) {
            complete(teacherId, LocalDateTime.now())
            delay(CHECK_INTERVAL_MS)
        }
    }

    private companion object { const val CHECK_INTERVAL_MS = 60_000L }
}

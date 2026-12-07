package com.mualimi.app.domain.academy

import java.time.LocalDate
import java.time.LocalDateTime

/** Pure state transitions on [AcademyData]; ViewModels apply them atomically via UpdateAcademyUseCase. */

data class StudentRow(val student: Student, val info: PaymentInfo)

fun AcademyData.rows(today: LocalDate): List<StudentRow> =
    students.map { StudentRow(it, PaymentCalculator.info(it, payments, today)) }

fun AcademyData.upsertStudent(s: Student): AcademyData =
    copy(students = if (students.any { it.id == s.id }) students.map { if (it.id == s.id) s else it } else students + s)

fun AcademyData.deleteStudent(id: String): AcademyData = copy(
    students = students.filterNot { it.id == id },
    payments = payments.filterNot { it.studentId == id },
    lessons = lessons.mapNotNull { l ->
        if (l.isBusy || id !in l.studentIds) l
        else l.copy(studentIds = l.studentIds - id).takeIf { it.studentIds.isNotEmpty() }
    },
)

fun AcademyData.upsertLesson(l: Lesson): AcademyData = copy(
    lessons = if (lessons.any { it.id == l.id }) lessons.map { if (it.id == l.id) l else it } else lessons + l,
    meetLinks = l.meetLink?.takeIf { it.isNotBlank() && it !in meetLinks }?.let { meetLinks + it } ?: meetLinks,
    locations = l.location.takeIf { !l.isBusy && it.isNotBlank() && it !in locations }?.let { locations + it } ?: locations,
)

fun AcademyData.deleteLesson(id: String): AcademyData = copy(lessons = lessons.filterNot { it.id == id })

/**
 * Confirms a payment. Monthly: covers the earliest unpaid cycle (next due date follows automatically).
 * Lessons: subtracts the paid lessons from the counter (excess lessons carry forward, early payment
 * leaves a negative balance = prepaid lessons) and starts the next cycle.
 */
fun AcademyData.recordPayment(studentId: String, date: LocalDate, paymentId: String): AcademyData {
    val s = students.firstOrNull { it.id == studentId } ?: return this
    val info = PaymentCalculator.info(s, payments, date)
    val (payment, updated) = when (s.calcMethod) {
        CalcMethod.Monthly -> Payment(paymentId, s.id, date, s.amount, info.cycleStart, null) to s
        CalcMethod.Lessons -> Payment(paymentId, s.id, date, s.amount, null, s.lessonsPerCycle) to
            s.copy(lessonCounter = s.lessonCounter - s.lessonsPerCycle, cyclePaid = true)
    }
    return copy(students = students.map { if (it.id == s.id) updated else it }, payments = payments + payment)
}

/** Marks ended lessons as completed and counts each one (once) for every lesson-based student in it. */
fun AcademyData.completeElapsed(now: LocalDateTime): AcademyData {
    val done = lessons.filter { !it.isBusy && !it.completed && !it.endAt.isAfter(now) }
    if (done.isEmpty()) return this
    val increments = done.flatMap { it.studentIds.distinct() }.groupingBy { it }.eachCount()
    val doneIds = done.map { it.id }.toSet()
    return copy(
        lessons = lessons.map { if (it.id in doneIds) it.copy(completed = true) else it },
        students = students.map { s ->
            val n = increments[s.id] ?: 0
            if (n > 0 && s.calcMethod == CalcMethod.Lessons) s.copy(lessonCounter = s.lessonCounter + n) else s
        },
    )
}

fun AcademyData.addLocation(name: String): AcademyData {
    val n = name.trim()
    return if (n.isEmpty() || n in locations) this else copy(locations = locations + n)
}

fun AcademyData.renameLocation(old: String, new: String): AcademyData {
    val n = new.trim()
    if (n.isEmpty() || (n != old && n in locations)) return this
    return copy(
        locations = locations.map { if (it == old) n else it },
        lessons = lessons.map { if (it.location == old) it.copy(location = n) else it },
    )
}

/** Existing lessons keep their location text; only the selectable list changes. */
fun AcademyData.deleteLocation(name: String): AcademyData = copy(locations = locations - name)

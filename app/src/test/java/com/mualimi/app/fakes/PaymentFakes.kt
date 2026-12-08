package com.mualimi.app.fakes

import com.mualimi.app.core.result.AppError
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.domain.model.Payment
import com.mualimi.app.domain.model.PaymentType
import com.mualimi.app.domain.model.Student
import com.mualimi.app.domain.payment.DateProvider
import com.mualimi.app.domain.repository.PaymentRepository
import com.mualimi.app.domain.repository.StudentRepository
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeDateProvider(initial: LocalDate) : DateProvider {
    val date = MutableStateFlow(initial)
    override fun today(): LocalDate = date.value
    override fun observeToday(): Flow<LocalDate> = date
    override fun toLocalDate(epochMillis: Long): LocalDate = Instant.ofEpochMilli(epochMillis).atZone(ZoneOffset.UTC).toLocalDate()
}

fun LocalDate.toEpochMillisUtc(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() + 12 * 3_600_000L

class FakeStudentRepository : StudentRepository {
    val store = MutableStateFlow<List<Student>>(emptyList())
    override fun observeAll(teacherId: String) = store.map { list -> list.filter { it.teacherId == teacherId }.sortedBy { it.name } }
    override fun observe(teacherId: String, id: String) = store.map { list -> list.firstOrNull { it.teacherId == teacherId && it.id == id } }
    override suspend fun save(student: Student): AppResult<Unit> {
        store.value = store.value.filterNot { it.id == student.id } + student
        return AppResult.Success(Unit)
    }
    override suspend fun setActive(teacherId: String, id: String, active: Boolean): AppResult<Unit> {
        store.value = store.value.map { if (it.id == id && it.teacherId == teacherId) it.copy(active = active) else it }
        return AppResult.Success(Unit)
    }
    override suspend fun delete(teacherId: String, id: String): AppResult<Unit> {
        store.value = store.value.filterNot { it.id == id && it.teacherId == teacherId }
        return AppResult.Success(Unit)
    }
}

/** Mirrors the Room rules the use cases rely on: one record per student and month, ownership checked. */
class FakePaymentRepository(private val students: FakeStudentRepository? = null) : PaymentRepository {
    val store = MutableStateFlow<List<Payment>>(emptyList())
    var failSaves = false
    override fun observeAll(teacherId: String) = store.map { list -> list.filter { it.teacherId == teacherId } }
    override fun observeForMonth(teacherId: String, year: Int, month: Int) =
        observeAll(teacherId).map { list -> list.filter { it.year == year && it.month == month } }
    override fun observeForStudent(teacherId: String, studentId: String) =
        observeAll(teacherId).map { list -> list.filter { it.studentId == studentId } }
    override suspend fun save(payment: Payment): AppResult<Unit> {
        if (failSaves) return AppResult.Failure(AppError.Unknown())
        val duplicate = store.value.any {
            it.id != payment.id && it.studentId == payment.studentId && it.year == payment.year && it.month == payment.month
        }
        if (duplicate) return AppResult.Failure(AppError.Unknown())
        store.value = store.value.filterNot { it.id == payment.id } + payment
        return AppResult.Success(Unit)
    }
    /** Like Room: stores the payment and sets the student's counter in one step (no one-per-month rule here). */
    override suspend fun recordLessonsCycle(payment: Payment, counterAfter: Int): AppResult<Unit> {
        if (failSaves) return AppResult.Failure(AppError.Unknown())
        store.value = store.value.filterNot { it.id == payment.id } + payment
        students?.store?.let { st -> st.value = st.value.map { if (it.id == payment.studentId) it.copy(lessonCounter = counterAfter, cyclePaid = true) else it } }
        return AppResult.Success(Unit)
    }
    override suspend fun delete(teacherId: String, id: String): AppResult<Unit> {
        val before = store.value.size
        store.value = store.value.filterNot { it.id == id && it.teacherId == teacherId }
        return if (store.value.size < before) AppResult.Success(Unit) else AppResult.Failure(AppError.NotFound)
    }
}

fun student(
    id: String = "s1",
    name: String = "أحمد",
    teacher: String = "t1",
    fee: Long = 10_000,
    type: PaymentType = PaymentType.PREPAID,
    createdAt: Long = 0,
    active: Boolean = true,
) = Student(id, teacher, name, 12, monthlyFeeMinor = fee, paymentType = type, active = active, createdAt = createdAt)

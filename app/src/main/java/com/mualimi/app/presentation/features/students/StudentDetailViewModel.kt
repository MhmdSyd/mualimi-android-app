package com.mualimi.app.presentation.features.students

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.domain.model.Payment
import com.mualimi.app.domain.model.Student
import com.mualimi.app.domain.payment.DateProvider
import com.mualimi.app.domain.payment.MarkPaymentPaidUseCase
import com.mualimi.app.domain.payment.PaymentCalculator
import com.mualimi.app.domain.payment.StudentStatus
import com.mualimi.app.domain.payment.enrolledOn
import com.mualimi.app.domain.repository.PaymentRepository
import com.mualimi.app.domain.repository.StudentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StudentDetailUiState(
    val loading: Boolean = true,
    val student: Student? = null,
    val status: StudentStatus? = null,
    val payments: List<Payment> = emptyList(),
    val busy: Boolean = false,
    /** Deleting failed (the student has payment records): offer to deactivate instead. */
    val deleteBlocked: Boolean = false,
    val actionFailed: Boolean = false,
    val deleted: Boolean = false,
)

@HiltViewModel
class StudentDetailViewModel @Inject constructor(
    private val students: StudentRepository,
    private val payments: PaymentRepository,
    private val markPaid: MarkPaymentPaidUseCase,
    private val dates: DateProvider,
    private val calculator: PaymentCalculator,
) : ViewModel() {
    private val _state = MutableStateFlow(StudentDetailUiState())
    val state: StateFlow<StudentDetailUiState> = _state.asStateFlow()
    private var teacherId: String? = null
    private var studentId: String? = null
    private var job: Job? = null

    fun bind(teacher: String, id: String) {
        if (teacherId == teacher && studentId == id) return
        teacherId = teacher; studentId = id
        job?.cancel()
        job = viewModelScope.launch {
            combine(students.observe(teacher, id), payments.observeForStudent(teacher, id), dates.observeToday()) { s, paid, today ->
                Triple(s, paid, s?.let { calculator.overallStatus(it, paid, today, dates.enrolledOn(it)) })
            }.catch { _state.update { it.copy(loading = false, actionFailed = true) } }
                .collect { (s, paid, status) ->
                    _state.update { it.copy(loading = false, student = s, payments = paid.sortedByDescending { p -> p.year * 12 + p.month }, status = status) }
                }
        }
    }

    /** Confirms the payment of the current cycle (monthly) or of a full lesson cycle (lesson based). */
    fun confirmPayment() {
        val teacher = teacherId ?: return
        val s = _state.value.student ?: return
        val month = _state.value.status?.month ?: YearMonth.from(dates.today())
        run { markPaid(teacher, s.id, month) }
    }

    fun setActive(active: Boolean) {
        val teacher = teacherId ?: return
        val id = studentId ?: return
        run { students.setActive(teacher, id, active) }
    }

    fun delete() {
        val teacher = teacherId ?: return
        val id = studentId ?: return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            when (students.delete(teacher, id)) {
                is AppResult.Success -> _state.update { it.copy(busy = false, deleted = true) }
                is AppResult.Failure -> _state.update { it.copy(busy = false, deleteBlocked = true) }
            }
        }
    }

    fun dismissMessages() = _state.update { it.copy(deleteBlocked = false, actionFailed = false) }

    private fun run(block: suspend () -> AppResult<Unit>) {
        _state.update { it.copy(busy = true, actionFailed = false) }
        viewModelScope.launch {
            val ok = block() is AppResult.Success
            _state.update { it.copy(busy = false, actionFailed = !ok) }
        }
    }
}

package com.mualimi.app.presentation.features.students

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mualimi.app.domain.model.Student
import com.mualimi.app.domain.payment.DateProvider
import com.mualimi.app.domain.payment.PaymentCalculator
import com.mualimi.app.domain.payment.PaymentState
import com.mualimi.app.domain.payment.StudentStatus
import com.mualimi.app.domain.payment.enrolledOn
import com.mualimi.app.domain.repository.PaymentRepository
import com.mualimi.app.domain.repository.StudentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StudentItem(val student: Student, val status: StudentStatus)

data class StudentsUiState(
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val items: List<StudentItem> = emptyList(),
    val query: String = "",
    /** null = all */
    val filter: PaymentState? = null,
) {
    val visible: List<StudentItem>
        get() = items.filter { (filter == null || it.status.state == filter) && it.student.name.contains(query.trim(), ignoreCase = true) }
}

@HiltViewModel
class StudentsViewModel @Inject constructor(
    private val students: StudentRepository,
    private val payments: PaymentRepository,
    private val dates: DateProvider,
    private val calculator: PaymentCalculator,
) : ViewModel() {
    private val _state = MutableStateFlow(StudentsUiState())
    val state: StateFlow<StudentsUiState> = _state.asStateFlow()
    private var teacherId: String? = null
    private var job: Job? = null

    fun bind(id: String) {
        if (teacherId == id) return
        teacherId = id
        load()
    }

    fun retry() = load()
    fun setQuery(q: String) = _state.update { it.copy(query = q) }
    fun setFilter(f: PaymentState?) = _state.update { it.copy(filter = f) }

    private fun load() {
        val id = teacherId ?: return
        job?.cancel()
        _state.update { it.copy(isLoading = true, loadFailed = false) }
        job = viewModelScope.launch {
            combine(students.observeAll(id), payments.observeAll(id), dates.observeToday()) { list, paid, today ->
                val byStudent = paid.groupBy { it.studentId }
                list.map { s -> StudentItem(s, calculator.overallStatus(s, byStudent[s.id].orEmpty(), today, dates.enrolledOn(s))) }
            }.catch { _state.update { it.copy(isLoading = false, loadFailed = true) } }
                .collect { items -> _state.update { it.copy(isLoading = false, loadFailed = false, items = items) } }
        }
    }
}

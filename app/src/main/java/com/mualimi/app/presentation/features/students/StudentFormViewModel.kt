package com.mualimi.app.presentation.features.students

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.core.ui.MoneyFormat
import com.mualimi.app.core.ui.digitsOnly
import com.mualimi.app.domain.model.AnchorKind
import com.mualimi.app.domain.model.CalcMethod
import com.mualimi.app.domain.model.PaymentType
import com.mualimi.app.domain.model.Student
import com.mualimi.app.domain.repository.StudentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StudentForm(
    val name: String = "",
    val age: String = "",
    val qualification: String = "",
    val address: String = "",
    val phone: String = "",
    val amount: String = "",
    val calcMethod: CalcMethod = CalcMethod.MONTHLY,
    val paymentType: PaymentType = PaymentType.PREPAID,
    val anchorKind: AnchorKind = AnchorKind.LAST_PAYMENT,
    val anchorDate: LocalDate = LocalDate.now(),
    val perCycle: String = "8",
    val counter: String = "0",
)

data class StudentFormUiState(
    val loading: Boolean = true,
    val form: StudentForm = StudentForm(),
    val saving: Boolean = false,
    val submitted: Boolean = false,
    val saveFailed: Boolean = false,
) {
    val nameError get() = submitted && form.name.isBlank()
    val ageError get() = submitted && form.age.isNotBlank() && (form.age.toIntOrNull() ?: -1) !in 1..120
    val amountError get() = submitted && (MoneyFormat.parseMinor(form.amount)?.let { it <= 0 } ?: true)
    val perCycleError get() = submitted && form.calcMethod == CalcMethod.LESSONS && (form.perCycle.toIntOrNull() ?: 0) < 1
}

@HiltViewModel
class StudentFormViewModel @Inject constructor(private val students: StudentRepository) : ViewModel() {
    private val _state = MutableStateFlow(StudentFormUiState())
    val state: StateFlow<StudentFormUiState> = _state.asStateFlow()
    private var teacherId: String? = null
    private var existing: Student? = null
    private var studentId: String? = null

    /** [id] null = new student. */
    fun bind(teacher: String, id: String?) {
        if (teacherId == teacher && studentId == id) return
        teacherId = teacher
        studentId = id
        if (id == null) { _state.value = StudentFormUiState(loading = false); return }
        viewModelScope.launch {
            val s = students.observe(teacher, id).first()
            existing = s
            _state.value = if (s == null) StudentFormUiState(loading = false) else StudentFormUiState(loading = false, form = s.toForm())
        }
    }

    fun update(change: (StudentForm) -> StudentForm) = _state.update { it.copy(form = change(it.form), saveFailed = false) }

    fun save(onDone: () -> Unit) {
        val teacher = teacherId ?: return
        _state.update { it.copy(submitted = true) }
        val ui = _state.value
        val f = ui.form
        val amount = MoneyFormat.parseMinor(f.amount)
        val per = f.perCycle.toIntOrNull() ?: 0
        if (f.name.isBlank() || ui.ageError || amount == null || amount <= 0 || (f.calcMethod == CalcMethod.LESSONS && per < 1)) return
        _state.update { it.copy(saving = true) }
        val base = existing
        val student = (base ?: Student(UUID.randomUUID().toString(), teacher, "", 0, monthlyFeeMinor = amount, paymentType = f.paymentType)).copy(
            name = f.name.trim(),
            age = f.age.toIntOrNull() ?: 0,
            qualification = f.qualification.trim(),
            address = f.address.trim(),
            phone = f.phone.trim().ifBlank { null },
            monthlyFeeMinor = amount,
            paymentType = f.paymentType,
            calcMethod = f.calcMethod,
            anchorKind = if (f.calcMethod == CalcMethod.MONTHLY) f.anchorKind else AnchorKind.NONE,
            anchorEpochDay = if (f.calcMethod == CalcMethod.MONTHLY) f.anchorDate.toEpochDay() else null,
            lessonsPerCycle = if (f.calcMethod == CalcMethod.LESSONS) per else (base?.lessonsPerCycle ?: 8),
            lessonCounter = if (f.calcMethod == CalcMethod.LESSONS) (f.counter.toIntOrNull() ?: 0) else (base?.lessonCounter ?: 0),
        )
        viewModelScope.launch {
            when (students.save(student)) {
                is AppResult.Success -> { _state.update { it.copy(saving = false) }; onDone() }
                is AppResult.Failure -> _state.update { it.copy(saving = false, saveFailed = true) }
            }
        }
    }

    private fun Student.toForm() = StudentForm(
        name = name, age = if (age > 0) age.toString() else "", qualification = qualification, address = address,
        phone = phone.orEmpty(), amount = MoneyFormat.editable(monthlyFeeMinor), calcMethod = calcMethod, paymentType = paymentType,
        anchorKind = if (anchorKind == AnchorKind.NONE) AnchorKind.LAST_PAYMENT else anchorKind,
        anchorDate = anchorEpochDay?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now(),
        perCycle = lessonsPerCycle.toString(), counter = lessonCounter.toString(),
    )

    companion object {
        /** Digits only (Arabic-Indic digits are converted). */
        fun digits(text: String) = text.digitsOnly()
    }
}

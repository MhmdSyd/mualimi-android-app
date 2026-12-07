package com.mualimi.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mualimi.app.domain.academy.AcademyData
import com.mualimi.app.domain.academy.Lesson
import com.mualimi.app.domain.academy.Student
import com.mualimi.app.domain.academy.addLocation
import com.mualimi.app.domain.academy.completeElapsed
import com.mualimi.app.domain.academy.deleteLesson
import com.mualimi.app.domain.academy.deleteLocation
import com.mualimi.app.domain.academy.deleteStudent
import com.mualimi.app.domain.academy.recordPayment
import com.mualimi.app.domain.academy.renameLocation
import com.mualimi.app.domain.academy.upsertLesson
import com.mualimi.app.domain.academy.upsertStudent
import com.mualimi.app.domain.usecase.ObserveAcademyUseCase
import com.mualimi.app.domain.usecase.UpdateAcademyUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Shared data access for students / schedule / payments screens. Data lives in a singleton
 * repository, so every screen's instance sees the same state. While the app is open it also
 * completes elapsed lessons (counts them for lesson-based payments) and refreshes "today".
 */
@HiltViewModel
class AcademyViewModel @Inject constructor(
    observeAcademy: ObserveAcademyUseCase,
    private val updateAcademy: UpdateAcademyUseCase,
) : ViewModel() {

    /** null while loading. */
    val data: StateFlow<AcademyData?> = observeAcademy().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val today: StateFlow<LocalDate> = flow {
        while (true) { emit(LocalDate.now()); delay(60_000) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LocalDate.now())

    init {
        viewModelScope.launch {
            while (true) {
                updateAcademy { it.completeElapsed(LocalDateTime.now()) } // idempotent
                delay(60_000)
            }
        }
    }

    private fun apply(block: (AcademyData) -> AcademyData) { viewModelScope.launch { updateAcademy(block) } }

    fun saveStudent(s: Student) = apply { it.upsertStudent(s) }
    fun deleteStudent(id: String) = apply { it.deleteStudent(id) }
    fun recordPayment(studentId: String) = apply { it.recordPayment(studentId, LocalDate.now(), UUID.randomUUID().toString()) }
    fun saveLesson(l: Lesson) = apply { it.upsertLesson(l) }
    fun deleteLesson(id: String) = apply { it.deleteLesson(id) }
    fun addLocation(n: String) = apply { it.addLocation(n) }
    fun renameLocation(old: String, new: String) = apply { it.renameLocation(old, new) }
    fun deleteLocation(n: String) = apply { it.deleteLocation(n) }
}

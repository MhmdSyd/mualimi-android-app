package com.mualimi.app.presentation.features.schedule

import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mualimi.app.R
import com.mualimi.app.core.result.AppError
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.core.ui.toMessageRes
import com.mualimi.app.domain.academy.AcademyData
import com.mualimi.app.domain.academy.Lesson
import com.mualimi.app.domain.academy.deleteLesson
import com.mualimi.app.domain.academy.upsertLesson
import com.mualimi.app.domain.meet.MeetAuthResult
import com.mualimi.app.domain.meet.MeetLinkService
import com.mualimi.app.domain.usecase.ObserveAcademyUseCase
import com.mualimi.app.domain.usecase.UpdateAcademyUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val DEFAULT_DURATION_MIN = 30

data class LessonForm(
    val studentIds: Set<String> = emptySet(),
    val title: String = "",
    val titleEdited: Boolean = false,
    val date: LocalDate = LocalDate.now(),
    val time: LocalTime = LocalTime.of(16, 0),
    val durationMin: Int = DEFAULT_DURATION_MIN,
    val customDuration: Boolean = false,
    val customText: String = "",
    val location: String = "",
    val createMeet: Boolean = false,
    val link: String = "",
    val saving: Boolean = false,
    val studentError: Boolean = false,
    val durationError: Boolean = false,
    @StringRes val errorRes: Int? = null,
)

sealed interface LessonEvent {
    data object Done : LessonEvent
    data class Resolve(val sender: IntentSender) : LessonEvent
}

@HiltViewModel
class LessonEditViewModel @Inject constructor(
    saved: SavedStateHandle,
    observeAcademy: ObserveAcademyUseCase,
    private val updateAcademy: UpdateAcademyUseCase,
    private val meet: MeetLinkService,
) : ViewModel() {

    private val lessonId: String? = saved.get<String>("id")?.takeIf { it != "new" }
    private var existing: Lesson? = null
    private var createdLink: String? = null // a generated link is reused if saving is retried

    val data: StateFlow<AcademyData?> = observeAcademy().stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val _form = MutableStateFlow(
        LessonForm(date = saved.get<String>("date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()),
    )
    val form: StateFlow<LessonForm> = _form.asStateFlow()
    private val _loaded = MutableStateFlow(lessonId == null)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()
    private val _events = Channel<LessonEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        if (lessonId != null) viewModelScope.launch {
            val d = observeAcademy().first()
            d.lessons.firstOrNull { it.id == lessonId }?.let { l ->
                existing = l
                val ids = l.studentIds.toSet()
                val standard = defaultTitle(ids, d)
                val isStandard = DEFAULT_DURATION_MIN == l.durationMin || l.durationMin in listOf(15, 30, 45, 60)
                _form.value = LessonForm(
                    studentIds = ids, title = l.title, titleEdited = l.title.isNotBlank() && l.title != standard,
                    date = l.startAt.toLocalDate(), time = l.startAt.toLocalTime(),
                    durationMin = l.durationMin, customDuration = !isStandard, customText = l.durationMin.toString(),
                    location = l.location, link = l.meetLink.orEmpty(),
                )
            }
            _loaded.value = true
        }
    }

    val isEditing get() = lessonId != null

    private fun defaultTitle(ids: Set<String>, d: AcademyData? = data.value): String =
        if (ids.size == 1) d?.students?.firstOrNull { it.id == ids.first() }?.name.orEmpty() else ""

    fun toggleStudent(id: String) = _form.update { f ->
        val ids = if (id in f.studentIds) f.studentIds - id else f.studentIds + id
        f.copy(studentIds = ids, studentError = false, title = if (f.titleEdited) f.title else defaultTitle(ids))
    }

    fun onTitle(v: String) = _form.update { it.copy(title = v, titleEdited = true) }
    fun onDate(v: LocalDate) = _form.update { it.copy(date = v) }
    fun onTime(v: LocalTime) = _form.update { it.copy(time = v) }
    fun onDuration(min: Int) = _form.update { it.copy(durationMin = min, customDuration = false, durationError = false) }
    fun onCustomDuration() = _form.update { it.copy(customDuration = true, customText = it.customText.ifBlank { it.durationMin.toString() }) }
    fun onCustomText(v: String) = _form.update { it.copy(customText = v, durationError = false) }
    fun onLocation(v: String) = _form.update { it.copy(location = v) }
    fun onCreateMeet(v: Boolean) = _form.update { it.copy(createMeet = v) }
    fun onLink(v: String) = _form.update { it.copy(link = v) }

    private fun duration(f: LessonForm): Int? =
        if (f.customDuration) f.customText.toIntOrNull()?.takeIf { it in 1..720 } else f.durationMin

    fun onSave(activity: Activity) {
        val f = _form.value
        if (f.saving) return
        if (f.studentIds.isEmpty()) { _form.update { it.copy(studentError = true) }; return }
        if (duration(f) == null) { _form.update { it.copy(durationError = true) }; return }
        _form.update { it.copy(saving = true, errorRes = null) }
        viewModelScope.launch {
            if (f.createMeet && createdLink == null) {
                when (val a = meet.authorize(activity)) {
                    is MeetAuthResult.Token -> createLinkAndSave(a.value)
                    is MeetAuthResult.Resolution -> _events.send(LessonEvent.Resolve(a.intentSender))
                    is MeetAuthResult.Failed -> fail(a.error)
                }
            } else {
                persist(if (f.createMeet) createdLink else f.link.trim().ifBlank { null })
            }
        }
    }

    fun onAuthResolved(activity: Activity, data: Intent?) {
        val token = meet.tokenFromResolution(activity, data)
        if (token == null) fail(AppError.MeetUnavailable) else viewModelScope.launch { createLinkAndSave(token) }
    }

    fun onAuthCancelled() = fail(AppError.MeetUnavailable)

    private suspend fun createLinkAndSave(token: String) {
        val f = _form.value
        val title = f.title.trim().ifBlank { namesOf(f.studentIds) }.ifBlank { "حصة" }
        when (val r = meet.createMeetLink(token, title, LocalDateTime.of(f.date, f.time), duration(f) ?: DEFAULT_DURATION_MIN)) {
            is AppResult.Success -> { createdLink = r.data; persist(r.data) }
            is AppResult.Failure -> fail(r.error)
        }
    }

    private fun namesOf(ids: Set<String>) = ids.mapNotNull { id -> data.value?.students?.firstOrNull { it.id == id }?.name }.joinToString("، ")

    private suspend fun persist(link: String?) {
        val f = _form.value
        val locations = data.value?.locations.orEmpty()
        val lesson = Lesson(
            id = lessonId ?: UUID.randomUUID().toString(),
            title = f.title.trim().ifBlank { namesOf(f.studentIds) },
            studentIds = f.studentIds.toList(),
            startAt = LocalDateTime.of(f.date, f.time),
            durationMin = duration(f) ?: DEFAULT_DURATION_MIN,
            location = f.location.ifBlank { locations.firstOrNull().orEmpty() },
            meetLink = link,
            completed = existing?.completed ?: false,
        )
        when (val r = updateAcademy { it.upsertLesson(lesson) }) {
            is AppResult.Success -> _events.send(LessonEvent.Done)
            is AppResult.Failure -> fail(r.error)
        }
    }

    private fun fail(error: AppError) = _form.update { it.copy(saving = false, errorRes = error.toMessageRes()) }

    fun delete() {
        val id = lessonId ?: return
        viewModelScope.launch {
            if (updateAcademy { it.deleteLesson(id) } is AppResult.Success) _events.send(LessonEvent.Done)
        }
    }
}

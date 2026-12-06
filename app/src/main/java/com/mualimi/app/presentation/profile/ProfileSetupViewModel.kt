package com.mualimi.app.presentation.profile

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mualimi.app.R
import com.mualimi.app.core.result.AppError
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.core.result.ProfileField
import com.mualimi.app.domain.model.Teacher
import com.mualimi.app.domain.repository.AuthenticationRepository
import com.mualimi.app.domain.usecase.SaveTeacherProfileUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileSetupUiState(
    val name: String = "",
    val subject: String = "",
    val phone: String = "",
    val meetingLink: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val isSaving: Boolean = false,
    @StringRes val nameError: Int? = null,
    @StringRes val subjectError: Int? = null,
    @StringRes val phoneError: Int? = null,
    @StringRes val generalError: Int? = null,
)

@HiltViewModel
class ProfileSetupViewModel @Inject constructor(
    private val auth: AuthenticationRepository,
    private val saveProfile: SaveTeacherProfileUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileSetupUiState())
    val state: StateFlow<ProfileSetupUiState> = _state.asStateFlow()
    private var uid: String? = null

    init {
        // Pre-fill from the Google account (name, email, photo).
        viewModelScope.launch {
            auth.currentUser.first()?.let { user ->
                uid = user.uid
                _state.update { it.copy(name = it.name.ifEmpty { user.displayName }, email = user.email, photoUrl = user.photoUrl) }
            }
        }
    }

    fun onNameChange(v: String) = _state.update { it.copy(name = v, nameError = null) }
    fun onSubjectChange(v: String) = _state.update { it.copy(subject = v, subjectError = null) }
    fun onPhoneChange(v: String) = _state.update { it.copy(phone = v, phoneError = null) }
    fun onMeetingLinkChange(v: String) = _state.update { it.copy(meetingLink = v) }

    /** On success the session flow switches to SignedIn and navigation goes to the dashboard. */
    fun onSave() {
        val s = _state.value
        val currentUid = uid ?: return
        if (s.isSaving) return
        _state.update { it.copy(isSaving = true, nameError = null, subjectError = null, phoneError = null, generalError = null) }
        viewModelScope.launch {
            val teacher = Teacher(currentUid, s.name, s.email, s.photoUrl, s.subject, s.phone, s.meetingLink)
            when (val result = saveProfile(teacher)) {
                is AppResult.Success -> _state.update { it.copy(isSaving = false) }
                is AppResult.Failure -> _state.update {
                    val e = result.error
                    it.copy(
                        isSaving = false,
                        nameError = if (e == AppError.Validation(ProfileField.Name)) R.string.err_name_required else null,
                        subjectError = if (e == AppError.Validation(ProfileField.Subject)) R.string.err_subject_required else null,
                        phoneError = if (e == AppError.Validation(ProfileField.Phone)) R.string.err_phone_invalid else null,
                        generalError = if (e is AppError.Validation) null else R.string.err_unknown,
                    )
                }
            }
        }
    }
}

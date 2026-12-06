package com.mualimi.app.presentation.login

import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mualimi.app.core.result.AppError
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.core.ui.toMessageRes
import com.mualimi.app.domain.usecase.SignInWithGoogleUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val isLoading: Boolean = false,
    @StringRes val errorRes: Int? = null,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val signInWithGoogle: SignInWithGoogleUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    /** On success nothing else is needed: the session flow drives navigation. */
    fun onGoogleSignInClick(activityContext: Context) {
        if (_state.value.isLoading) return
        _state.value = LoginUiState(isLoading = true)
        viewModelScope.launch {
            when (val result = signInWithGoogle(activityContext)) {
                is AppResult.Success -> _state.value = LoginUiState()
                is AppResult.Failure -> _state.update {
                    // Dismissing the account picker is not an error worth showing.
                    it.copy(isLoading = false, errorRes = if (result.error == AppError.Cancelled) null else result.error.toMessageRes())
                }
            }
        }
    }

    fun onErrorShown() = _state.update { it.copy(errorRes = null) }
}

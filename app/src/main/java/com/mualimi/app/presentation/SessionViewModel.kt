package com.mualimi.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mualimi.app.domain.model.SessionState
import com.mualimi.app.domain.usecase.ObserveSessionUseCase
import com.mualimi.app.domain.usecase.SignOutUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** App-wide authenticated-session state (Activity scoped). */
@HiltViewModel
class SessionViewModel @Inject constructor(
    observeSession: ObserveSessionUseCase,
    private val signOutUseCase: SignOutUseCase,
) : ViewModel() {

    val sessionState: StateFlow<SessionState> =
        observeSession().stateIn(viewModelScope, SharingStarted.Eagerly, SessionState.Loading)

    fun signOut() {
        viewModelScope.launch { signOutUseCase() }
    }
}

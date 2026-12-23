package com.rotagozu.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rotagozu.app.data.auth.AuthRepository
import com.rotagozu.app.data.settings.SettingsRepository
import com.rotagozu.app.domain.model.AccessibilityProfile
import com.rotagozu.app.domain.model.AppUser
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** @property user Oturum açılmamışsa null. */
data class ProfileUiState(val user: AppUser?, val profile: AccessibilityProfile)

class ProfileViewModel(
    private val authRepository: AuthRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    /** Veriler yüklenene kadar null. */
    val uiState: StateFlow<ProfileUiState?> =
        combine(authRepository.currentUser, settingsRepository.settings) { user, settings ->
            ProfileUiState(user, settings.profile)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun signOut() {
        viewModelScope.launch { authRepository.signOut() }
    }
}

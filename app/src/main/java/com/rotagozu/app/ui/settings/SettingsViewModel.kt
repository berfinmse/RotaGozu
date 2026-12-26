package com.rotagozu.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rotagozu.app.data.auth.AuthRepository
import com.rotagozu.app.data.location.LocationSource
import com.rotagozu.app.data.obstacle.DemoData
import com.rotagozu.app.data.profile.ProfileRepository
import com.rotagozu.app.data.settings.AppSettings
import com.rotagozu.app.data.settings.SettingsRepository
import com.rotagozu.app.domain.model.AccessibilityProfile
import com.rotagozu.app.domain.model.AppUser
import com.rotagozu.app.domain.model.Sensitivity
import com.rotagozu.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettings,
    /** Oturum açılmamışsa null. */
    val user: AppUser?,
    val message: String?,
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val locationSource: LocationSource,
    private val demoData: DemoData,
) : ViewModel() {

    /** Örnek veriler yalnızca Firebase'siz kurulumda eklenebilir. */
    val isDemo: Boolean = authRepository.isLocalDemo

    private val message = MutableStateFlow<String?>(null)

    /** Ayarlar yüklenene kadar null. */
    val uiState: StateFlow<SettingsUiState?> =
        combine(settingsRepository.settings, authRepository.currentUser, message, ::SettingsUiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setProfile(profile: AccessibilityProfile) {
        viewModelScope.launch {
            profileRepository.setAccessibilityProfile(authRepository.currentUser.first(), profile)
        }
    }

    fun setSensitivity(sensitivity: Sensitivity) {
        viewModelScope.launch { settingsRepository.setSensitivity(sensitivity) }
    }

    fun setTheme(theme: ThemeMode) {
        viewModelScope.launch { settingsRepository.setTheme(theme) }
    }

    fun signOut() {
        viewModelScope.launch { authRepository.signOut() }
    }

    fun addDemoData() {
        message.value = "Konumun aranıyor…"
        viewModelScope.launch {
            val location = locationSource.current()
            if (location != null) demoData.addAround(location.latitude, location.longitude)
            message.value = if (location != null) "Çevrene örnek engeller eklendi" else "Konumun bulunamadı"
        }
    }

    fun removeDemoData() {
        viewModelScope.launch {
            demoData.removeAll()
            message.value = "Örnek engeller silindi"
        }
    }
}

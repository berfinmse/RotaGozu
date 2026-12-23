package com.rotagozu.app.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rotagozu.app.data.settings.SettingsRepository
import com.rotagozu.app.domain.model.AccessibilityProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class OnboardingViewModel(private val settingsRepository: SettingsRepository) : ViewModel() {

    private val _profile = MutableStateFlow(AccessibilityProfile.PEDESTRIAN)
    val profile: StateFlow<AccessibilityProfile> = _profile.asStateFlow()

    fun selectProfile(profile: AccessibilityProfile) {
        _profile.value = profile
    }

    /** Tercihler diske yazıldıktan sonra [onSaved] çağrılır. */
    fun complete(onSaved: () -> Unit) {
        viewModelScope.launch {
            settingsRepository.completeOnboarding(_profile.value)
            onSaved()
        }
    }
}

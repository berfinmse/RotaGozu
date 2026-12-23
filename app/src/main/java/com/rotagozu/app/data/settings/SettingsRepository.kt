package com.rotagozu.app.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rotagozu.app.domain.model.AccessibilityProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore("settings")

data class AppSettings(
    val onboardingCompleted: Boolean,
    val profile: AccessibilityProfile,
)

/** Cihazda saklanan uygulama tercihleri. */
class SettingsRepository(private val context: Context) {

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            onboardingCompleted = prefs[ONBOARDING_COMPLETED] ?: false,
            profile = AccessibilityProfile.entries.find { it.name == prefs[PROFILE] }
                ?: AccessibilityProfile.PEDESTRIAN,
        )
    }

    suspend fun completeOnboarding(profile: AccessibilityProfile) {
        context.settingsDataStore.edit {
            it[PROFILE] = profile.name
            it[ONBOARDING_COMPLETED] = true
        }
    }

    private companion object {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val PROFILE = stringPreferencesKey("accessibility_profile")
    }
}

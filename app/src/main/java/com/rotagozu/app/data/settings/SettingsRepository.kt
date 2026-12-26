package com.rotagozu.app.data.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rotagozu.app.domain.model.AccessibilityProfile
import com.rotagozu.app.domain.model.Sensitivity
import com.rotagozu.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore("settings")

data class AppSettings(
    val onboardingCompleted: Boolean,
    val profile: AccessibilityProfile,
    val sensitivity: Sensitivity,
    val theme: ThemeMode,
)

/** Cihazda saklanan uygulama tercihleri. */
class SettingsRepository(private val context: Context) {

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            onboardingCompleted = prefs[ONBOARDING_COMPLETED] ?: false,
            profile = AccessibilityProfile.entries.find { it.name == prefs[PROFILE] }
                ?: AccessibilityProfile.PEDESTRIAN,
            sensitivity = Sensitivity.entries.find { it.name == prefs[SENSITIVITY] } ?: Sensitivity.NORMAL,
            theme = ThemeMode.entries.find { it.name == prefs[THEME] } ?: ThemeMode.SYSTEM,
        )
    }

    suspend fun completeOnboarding(profile: AccessibilityProfile) {
        context.settingsDataStore.edit {
            it[PROFILE] = profile.name
            it[ONBOARDING_COMPLETED] = true
        }
    }

    suspend fun setProfile(profile: AccessibilityProfile) = save(PROFILE, profile.name)

    suspend fun setSensitivity(sensitivity: Sensitivity) = save(SENSITIVITY, sensitivity.name)

    suspend fun setTheme(theme: ThemeMode) = save(THEME, theme.name)

    private suspend fun save(key: Preferences.Key<String>, value: String) {
        context.settingsDataStore.edit { it[key] = value }
    }

    private companion object {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val PROFILE = stringPreferencesKey("accessibility_profile")
        val SENSITIVITY = stringPreferencesKey("sensitivity")
        val THEME = stringPreferencesKey("theme")
    }
}

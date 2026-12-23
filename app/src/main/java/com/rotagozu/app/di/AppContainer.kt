package com.rotagozu.app.di

import android.content.Context
import com.rotagozu.app.BuildConfig
import com.rotagozu.app.data.auth.AuthRepository
import com.rotagozu.app.data.auth.FirebaseAuthRepository
import com.rotagozu.app.data.auth.LocalAuthRepository
import com.rotagozu.app.data.recording.AnomalyRepository
import com.rotagozu.app.data.recording.InMemoryAnomalyRepository
import com.rotagozu.app.data.recording.RecordingRepository
import com.rotagozu.app.data.settings.SettingsRepository

/**
 * Elle yazılmış bağımlılık enjeksiyonu: uygulama boyunca yaşayan nesneler burada bir kez
 * oluşturulur. Hangi gerçek/mock uygulamanın kullanılacağına da yalnızca burada karar verilir.
 */
class AppContainer(context: Context) {

    val settingsRepository = SettingsRepository(context)

    val authRepository: AuthRepository =
        if (BuildConfig.FIREBASE_ENABLED) FirebaseAuthRepository(context) else LocalAuthRepository(context)

    val recordingRepository = RecordingRepository()

    val anomalyRepository: AnomalyRepository = InMemoryAnomalyRepository()
}

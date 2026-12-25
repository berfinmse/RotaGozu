package com.rotagozu.app.di

import android.content.Context
import com.rotagozu.app.BuildConfig
import com.rotagozu.app.data.auth.AuthRepository
import com.rotagozu.app.data.auth.FirebaseAuthRepository
import com.rotagozu.app.data.auth.LocalAuthRepository
import com.rotagozu.app.data.local.AppDatabase
import com.rotagozu.app.data.location.LocationSource
import com.rotagozu.app.data.obstacle.ObstacleRepository
import com.rotagozu.app.data.obstacle.PhotoStore
import com.rotagozu.app.data.recording.RecordingRepository
import com.rotagozu.app.data.settings.SettingsRepository
import com.rotagozu.app.service.FollowUpNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Elle yazılmış bağımlılık enjeksiyonu: uygulama boyunca yaşayan nesneler burada bir kez
 * oluşturulur. Hangi gerçek/mock uygulamanın kullanılacağına da yalnızca burada karar verilir.
 */
class AppContainer(context: Context) {

    /** Ekran veya servis kapansa da tamamlanması gereken işler (ör. tespiti kaydetmek) için. */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settingsRepository = SettingsRepository(context)

    val authRepository: AuthRepository =
        if (BuildConfig.FIREBASE_ENABLED) FirebaseAuthRepository(context) else LocalAuthRepository(context)

    val recordingRepository = RecordingRepository()

    val photoStore = PhotoStore(context)

    val obstacleRepository = ObstacleRepository(AppDatabase.create(context), photoStore)

    val locationSource = LocationSource(context)

    val followUpNotifier = FollowUpNotifier(context)
}

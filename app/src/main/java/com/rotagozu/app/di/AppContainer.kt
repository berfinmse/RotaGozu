package com.rotagozu.app.di

import android.content.Context
import com.rotagozu.app.BuildConfig
import com.rotagozu.app.data.auth.AuthRepository
import com.rotagozu.app.data.auth.FirebaseAuthRepository
import com.rotagozu.app.data.auth.LocalAuthRepository
import com.rotagozu.app.data.local.AppDatabase
import com.rotagozu.app.data.location.LocationSource
import com.rotagozu.app.data.obstacle.DemoData
import com.rotagozu.app.data.obstacle.ObstacleRepository
import com.rotagozu.app.data.obstacle.PhotoStore
import com.rotagozu.app.data.profile.ProfileRepository
import com.rotagozu.app.data.profile.RewardTracker
import com.rotagozu.app.data.recording.RecordingRepository
import com.rotagozu.app.data.remote.FirebaseRemoteDataSource
import com.rotagozu.app.data.remote.InMemoryRemoteDataSource
import com.rotagozu.app.data.remote.RemoteDataSource
import com.rotagozu.app.data.route.FallbackRouteProvider
import com.rotagozu.app.data.route.MockRouteProvider
import com.rotagozu.app.data.route.OsrmRouteProvider
import com.rotagozu.app.data.route.PlaceSearch
import com.rotagozu.app.data.route.RouteProvider
import com.rotagozu.app.data.session.SessionRepository
import com.rotagozu.app.data.settings.SettingsRepository
import com.rotagozu.app.data.sync.SyncEngine
import com.rotagozu.app.data.sync.SyncScheduler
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

    private val database = AppDatabase.create(context)

    val syncScheduler = SyncScheduler(context)

    val obstacleRepository = ObstacleRepository(database, photoStore, syncScheduler::requestSync)

    val sessionRepository = SessionRepository(database)

    val profileRepository =
        ProfileRepository(database, authRepository, settingsRepository, photoStore, syncScheduler::requestSync)

    val rewardTracker = RewardTracker(authRepository, profileRepository)

    private val remoteDataSource: RemoteDataSource =
        if (BuildConfig.FIREBASE_ENABLED) FirebaseRemoteDataSource() else InMemoryRemoteDataSource()

    val syncEngine = SyncEngine(
        database, remoteDataSource, photoStore, authRepository, settingsRepository, profileRepository,
    )

    val demoData = DemoData(database, obstacleRepository)

    val placeSearch = PlaceSearch()

    val routeProvider: RouteProvider = FallbackRouteProvider(OsrmRouteProvider(), MockRouteProvider())

    val locationSource = LocationSource(context)

    val followUpNotifier = FollowUpNotifier(context)
}

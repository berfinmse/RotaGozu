package com.rotagozu.app

import android.app.Application
import com.rotagozu.app.di.AppContainer
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch

class RotaGozuApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.rewardTracker.start(container.applicationScope)
        // Uygulama açıldığında ve oturum değiştiğinde güncel veriler alınır.
        container.applicationScope.launch {
            container.authRepository.currentUser.distinctUntilChangedBy { it?.uid }
                .collect { container.syncScheduler.requestSync() }
        }
    }
}

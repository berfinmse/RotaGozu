package com.rotagozu.app

import android.app.Application
import com.rotagozu.app.di.AppContainer

class RotaGozuApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

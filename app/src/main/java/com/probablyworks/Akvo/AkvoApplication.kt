package com.probablyworks.Akvo

import android.app.Application
import com.probablyworks.Akvo.di.AppContainer

class AkvoApplication : Application() {
    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = AppContainer(applicationContext)
    }
}

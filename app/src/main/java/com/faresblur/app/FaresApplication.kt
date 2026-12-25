package com.faresblur.app

import android.app.Application
import com.faresblur.app.core.FLog

class FaresApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.start()
        FLog.i("App", "FARES BLUR ${BuildConfig.VERSION_NAME} started (debug=${BuildConfig.DEBUG})")
    }

    override fun onTerminate() {
        container.shutdown()
        super.onTerminate()
    }
}

package com.upchiapas.fittrack

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class FitTrackApplication : Application() {
    @javax.inject.Inject lateinit var push: com.upchiapas.fittrack.features.notifications.data.PushRuntime

    override fun onCreate() {
        super.onCreate()
        push.start()
    }

    @javax.inject.Inject lateinit var stepForeground: com.upchiapas.fittrack.features.steps.data.AndroidStepForeground
}

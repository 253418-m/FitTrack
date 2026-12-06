package com.upchiapas.fittrack.features.steps.data

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.upchiapas.fittrack.features.steps.domain.StepForeground
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Installed at Application startup so a later ViewModel sees the current foreground state. */
class AndroidStepForeground(application: Application) : StepForeground {
    private val mutable = MutableStateFlow(false)
    override val foreground = mutable.asStateFlow()
    init {
        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            private var started = 0
            override fun onActivityStarted(activity: Activity) { started++; mutable.value = true }
            override fun onActivityStopped(activity: Activity) { started = (started - 1).coerceAtLeast(0); mutable.value = started > 0 }
            override fun onActivityCreated(activity: Activity, state: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }
}

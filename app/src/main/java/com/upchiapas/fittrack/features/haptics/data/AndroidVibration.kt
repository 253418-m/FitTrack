package com.upchiapas.fittrack.features.haptics.data

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

interface VibrationDataSource {
    fun available(): Boolean
    fun play()
    fun cancel()
}

class AndroidVibration @Inject constructor(@ApplicationContext context: Context) : VibrationDataSource {
    @Suppress("DEPRECATION")
    private val vibrator = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else context.getSystemService(Vibrator::class.java)

    override fun available() = vibrator?.hasVibrator() == true
    override fun play() {
        if (available()) vibrator?.vibrate(VibrationEffect.createOneShot(100, VibrationEffect.DEFAULT_AMPLITUDE))
    }
    override fun cancel() { vibrator?.cancel() }
}

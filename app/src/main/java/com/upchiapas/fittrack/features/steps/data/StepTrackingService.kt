package com.upchiapas.fittrack.features.steps.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.upchiapas.fittrack.MainActivity
import com.upchiapas.fittrack.R
import com.upchiapas.fittrack.features.steps.domain.AutomaticStepTracking
import com.upchiapas.fittrack.features.steps.domain.StepRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject

class StepTrackingControl(private val context: Context) : AutomaticStepTracking {
    private val preferences = context.getSharedPreferences("step_tracking_opt_in", Context.MODE_PRIVATE)
    override val running = MutableStateFlow(false)

    override fun enabled(owner: String) = preferences.getBoolean(owner, false)
    override fun setEnabled(owner: String, enabled: Boolean) {
        preferences.edit().putBoolean(owner, enabled).apply()
    }
    override fun start() {
        ContextCompat.startForegroundService(context, Intent(context, StepTrackingService::class.java))
    }
    override fun stop() {
        context.stopService(Intent(context, StepTrackingService::class.java))
    }
}

@AndroidEntryPoint
class StepTrackingService : Service() {
    @Inject lateinit var repository: StepRepository
    @Inject lateinit var control: StepTrackingControl
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == DISABLE) {
            scope.launch { repository.setAutomatic(false); stopSelf(startId) }
            return START_NOT_STICKY
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Seguimiento de pasos", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0,
            Intent(this, MainActivity::class.java).setAction(OPEN).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val disable = PendingIntent.getService(this, 1,
            Intent(this, StepTrackingService::class.java).setAction(DISABLE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher).setContentTitle("FitTrack")
            .setContentText("Seguimiento de pasos activo").setContentIntent(open)
            .setVisibility(Notification.VISIBILITY_PRIVATE).setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Desactivar", disable).build()).build()
        try {
            ServiceCompat.startForeground(this, 501, notification,
                if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH else 0)
            control.running.value = true
        } catch (_: SecurityException) {
            stopSelf(startId)
        } catch (_: IllegalStateException) {
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        control.running.value = false
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val OPEN = "com.upchiapas.fittrack.OPEN_STEPS"
        private const val DISABLE = "com.upchiapas.fittrack.DISABLE_STEPS"
        private const val CHANNEL = "step_tracking"
    }
}

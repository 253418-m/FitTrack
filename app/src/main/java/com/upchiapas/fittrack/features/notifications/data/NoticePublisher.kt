package com.upchiapas.fittrack.features.notifications.data

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.upchiapas.fittrack.MainActivity
import com.upchiapas.fittrack.R
import com.upchiapas.fittrack.core.network.SessionSnapshot
import com.upchiapas.fittrack.core.network.TokenSnapshot
import com.upchiapas.fittrack.features.auth.domain.User
import com.upchiapas.fittrack.features.notifications.domain.Notice
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NoticePublisher @Inject constructor(@ApplicationContext private val context: Context, private val session: SessionSnapshot) {
    private val history = context.getSharedPreferences("push_history", Context.MODE_PRIVATE)
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val taps = context.getSharedPreferences("push_taps", Context.MODE_PRIVATE)
    private fun sessionKey(active: TokenSnapshot): String = java.security.MessageDigest.getInstance("SHA-256")
        .digest(active.token.toByteArray()).joinToString("") { "%02x".format(it) }
    private var closed: TokenSnapshot? = null

    fun channels() {
        manager.createNotificationChannel(NotificationChannel(ACTIVITY, "Actividad de FitTrack", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Avisos sobre rutinas y entrenadores."
        })
        manager.createNotificationChannel(NotificationChannel(REMINDERS, "Recordatorios diarios", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Avisos para completar tu meta diaria de hábitos y mantener tu racha."
        })
    }

    fun allowed(channel: String) = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
        manager.getNotificationChannel(channel)?.importance?.let { it != NotificationManager.IMPORTANCE_NONE } == true

    @SuppressLint("MissingPermission")
    @Synchronized
    fun show(active: TokenSnapshot, type: Notice, event: String) {
        val owner = active.ownerId ?: return
        val channel = if (type == Notice.DAILY_HABITS_REMINDER) REMINDERS else ACTIVITY
        if (session.current != active || closed == active || active.expiresAt <= System.currentTimeMillis() || !allowed(channel)) return
        val key = "$owner:$event"
        if (history.contains(key)) return
        val nonce = UUID.randomUUID().toString()
        val intent = Intent(context, MainActivity::class.java).setAction(TAP)
            .setData(Uri.parse("fittrack-notice:$nonce"))
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        val editor = history.edit().putLong(key, System.currentTimeMillis())
        history.all.entries.sortedByDescending { it.value as? Long ?: 0 }.drop(255).forEach { editor.remove(it.key) }
        if (!editor.commit()) return
        val pendingEdit = taps.edit().putString(nonce, "${sessionKey(active)}|${type.name}|$owner")
        taps.all.keys.take((taps.all.size - 255).coerceAtLeast(0)).forEach { pendingEdit.remove(it) }
        if (!pendingEdit.commit()) return
        try {
            manager.notify("fittrack-notice:$key", 0, NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_fittrack_notice).setContentTitle(type.title).setContentText(type.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(type.body)).setContentIntent(pending)
                .setAutoCancel(true).setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setTimeoutAfter(24 * 60 * 60 * 1000L).build())
        } catch (_: SecurityException) {
            history.edit().remove(key).apply()
            taps.edit().remove(nonce).apply()
        }
    }

    @Synchronized
    fun consume(intent: Intent, user: User): Notice? {
        if (intent.action != TAP) return null
        val nonce = intent.data?.schemeSpecificPart ?: return null
        val record = taps.getString(nonce, null)?.split('|') ?: return null
        if (!taps.edit().remove(nonce).commit()) return null
        val active = session.current ?: return null
        val type = Notice.entries.firstOrNull { it.name == record.getOrNull(1) } ?: return null
        return type.takeIf { closed != active && record.firstOrNull() == sessionKey(active) && record.getOrNull(2) == user.id &&
            active.expiresAt > System.currentTimeMillis() && active.ownerId == user.id && type.role == user.role }
    }

    @Synchronized
    fun close(active: TokenSnapshot) {
        closed = active
        val prefix = "fittrack-notice:${active.ownerId}:"
        manager.activeNotifications.filter { it.tag?.startsWith(prefix) == true }
            .forEach { manager.cancel(it.tag, it.id) }
        taps.edit().clear().commit()
    }

    companion object {
        const val ACTIVITY = "fittrack_activity"
        const val REMINDERS = "fittrack_daily_reminders"
        const val TAP = "com.upchiapas.fittrack.NOTICE"
    }
}

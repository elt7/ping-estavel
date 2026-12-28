package com.elt7.pingestavel.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.elt7.pingestavel.MainActivity
import com.elt7.pingestavel.R
import com.elt7.pingestavel.engine.LatencySnapshot
import com.elt7.pingestavel.engine.ServicePhase
import com.elt7.pingestavel.service.PingKeepAliveService
import java.util.Locale

class PingNotifier(private val context: Context) {
    private val manager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notification_channel_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun build(
        phase: ServicePhase,
        host: String,
        snapshot: LatencySnapshot,
    ): Notification {
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            pendingFlags(),
        )
        val stop = PendingIntent.getService(
            context,
            1,
            Intent(context, PingKeepAliveService::class.java).setAction(PingKeepAliveService.ACTION_STOP),
            pendingFlags(),
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_ping)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(contentText(phase, host, snapshot))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(open)
            .addAction(0, context.getString(R.string.action_stop), stop)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    fun update(phase: ServicePhase, host: String, snapshot: LatencySnapshot) {
        manager.notify(NOTIFICATION_ID, build(phase, host, snapshot))
    }

    private fun contentText(phase: ServicePhase, host: String, snapshot: LatencySnapshot): String {
        return when (phase) {
            ServicePhase.PAUSED_WIFI -> context.getString(R.string.notification_paused_wifi)
            ServicePhase.NO_NETWORK -> context.getString(R.string.notification_no_network)
            ServicePhase.STOPPED -> context.getString(R.string.status_inactive)
            ServicePhase.RUNNING -> {
                val ping = snapshot.currentMs?.let { "$it ms" } ?: "—"
                val jitter = snapshot.jitterMs?.let {
                    String.format(Locale.US, "%.0f ms", it)
                } ?: "—"
                context.getString(R.string.notification_live, ping, jitter, host)
            }
        }
    }

    private fun pendingFlags(): Int {
        return PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    }

    companion object {
        const val CHANNEL_ID = "ping_keepalive"
        const val NOTIFICATION_ID = 1001
    }
}

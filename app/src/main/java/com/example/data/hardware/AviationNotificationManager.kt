package com.example.data.hardware

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.FlightState

class AviationNotificationManager(
    context: Context,
    private val permissionsManager: DevicePermissionsManager
) {
    private val appContext = context.applicationContext
    private val dispatchedAlertKeys = HashSet<String>()

    fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        if (manager.getNotificationChannel(CHANNEL_AVIATION_ALERTS) != null) return

        val alertChannel = NotificationChannel(
            CHANNEL_AVIATION_ALERTS,
            appContext.getString(R.string.notification_channel_aviation_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = appContext.getString(R.string.notification_channel_aviation_desc)
            enableVibration(true)
        }
        manager.createNotificationChannel(alertChannel)
    }

    @SuppressLint("MissingPermission")
    fun notifyEmergencySquawkIfNew(emergencyFlights: List<FlightState>): Int {
        if (emergencyFlights.isEmpty() || !permissionsManager.hasNotificationPermission()) {
            return 0
        }
        ensureNotificationChannel()
        val freshAlerts = emergencyFlights.filter { item ->
            dispatchedAlertKeys.add("${item.icao24}_${item.squawk.orEmpty()}")
        }
        if (freshAlerts.isEmpty()) return 0

        val lead = freshAlerts.first()
        val heading = appContext.getString(
            R.string.notification_squawk_title,
            lead.displayCallsign,
            lead.squawk ?: "7700"
        )
        val message = appContext.getString(
            R.string.notification_squawk_body,
            freshAlerts.size,
            lead.originCountry
        )

        val delivered = dispatchNotification(
            id = NOTIFICATION_ID_EMERGENCY,
            title = heading,
            body = message,
            deepLinkUri = "https://globalflight.app/radar"
        )
        if (delivered) {
            permissionsManager.triggerHapticPulse(isAlertPattern = true)
            return freshAlerts.size
        }
        return 0
    }

    @SuppressLint("MissingPermission")
    fun sendLiveAirspaceSummaryNotification(
        trackedCount: Int,
        emergencyCount: Int
    ): Boolean {
        if (!permissionsManager.hasNotificationPermission()) return false
        ensureNotificationChannel()
        val heading = appContext.getString(R.string.notification_summary_title)
        val message = appContext.getString(
            R.string.notification_summary_body,
            trackedCount,
            emergencyCount
        )
        return dispatchNotification(
            id = NOTIFICATION_ID_SUMMARY,
            title = heading,
            body = message,
            deepLinkUri = "https://globalflight.app/radar"
        )
    }

    @SuppressLint("MissingPermission")
    private fun dispatchNotification(
        id: Int,
        title: String,
        body: String,
        deepLinkUri: String
    ): Boolean {
        if (!permissionsManager.hasNotificationPermission()) return false
        val targetIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse(deepLinkUri),
            appContext,
            MainActivity::class.java
        ).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            appContext,
            id,
            targetIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(appContext, CHANNEL_AVIATION_ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)

        return runCatching {
            NotificationManagerCompat.from(appContext).notify(id, builder.build())
            true
        }.getOrDefault(false)
    }

    companion object {
        const val CHANNEL_AVIATION_ALERTS = "global_flight_aviation_alerts"
        private const val NOTIFICATION_ID_EMERGENCY = 7700
        private const val NOTIFICATION_ID_SUMMARY = 7701
    }
}

package com.archlens.app.data.notification

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.archlens.app.MainActivity
import com.archlens.app.domain.model.ArchLensNotification
import com.archlens.app.domain.model.NotificationSeverity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ArchLensNotificationPoster @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun post(notification: ArchLensNotification) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("destination", notification.destinationRoute)
            putExtra("notification_id", notification.id)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notification.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val channel = if (
            notification.severity == NotificationSeverity.CRITICAL ||
            notification.severity == NotificationSeverity.HIGH
        ) "archlens_guardrails" else "archlens_architecture"
        val priority = when (notification.severity) {
            NotificationSeverity.CRITICAL -> NotificationCompat.PRIORITY_MAX
            NotificationSeverity.HIGH -> NotificationCompat.PRIORITY_HIGH
            NotificationSeverity.MEDIUM -> NotificationCompat.PRIORITY_DEFAULT
            NotificationSeverity.LOW -> NotificationCompat.PRIORITY_LOW
        }
        val androidNotification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(notification.title)
            .setContentText(notification.description)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notification.description))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(priority)
            .build()
        NotificationManagerCompat.from(context)
            .notify(notification.id.hashCode(), androidNotification)
    }
}

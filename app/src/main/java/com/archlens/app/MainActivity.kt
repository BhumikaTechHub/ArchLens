package com.archlens.app

import android.os.Bundle
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import dagger.hilt.android.AndroidEntryPoint
import com.archlens.app.presentation.ArchLensRoot

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createNotificationChannels()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val destination = intent.getStringExtra("destination")
        val notificationId = intent.getStringExtra("notification_id")
        setContent {
            ArchLensRoot(
                initialDestination = destination,
                initialNotificationId = notificationId
            )
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            listOf(
                NotificationChannel(
                    "archlens_guardrails",
                    "Architecture guardrails",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifications for architecture violations and guardrail events"
                },
                NotificationChannel(
                    "archlens_architecture",
                    "Architecture updates",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Repository-wide architecture risk updates"
                }
            ).forEach(manager::createNotificationChannel)
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val destination = intent.getStringExtra("destination")
        val notificationId = intent.getStringExtra("notification_id")
        setContent {
            ArchLensRoot(
                initialDestination = destination,
                initialNotificationId = notificationId
            )
        }
    }
}

package com.example.voiceassistant

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/**
 * Starts hands-free mode and the floating window again after a reboot or an app update.
 * If Android blocks the start, it sets a clear issue for the app and posts a notification.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        restartIfNeeded(context.applicationContext)
    }

    private fun restartIfNeeded(context: Context) {
        val repository = AssistantRepository.getInstance(context)
        val startHandsFree = repository.handsFreeEnabled.value
        val startFloating = repository.floatingEnabled.value && Settings.canDrawOverlays(context)
        if (!startHandsFree && !startFloating) return

        var failed = false
        if (startHandsFree) {
            val ok = startService(context, AssistantService::class.java)
            if (!ok) failed = true
        }
        if (startFloating) {
            val ok = startService(context, FloatingAssistantService::class.java)
            if (!ok) failed = true
        }

        if (failed) {
            repository.setServiceIssue(ServiceIssue.REBOOT_FAILED)
            notifyFailure(context)
        } else {
            repository.setServiceIssue(ServiceIssue.NONE)
        }
    }

    private fun startService(context: Context, serviceClass: Class<*>): Boolean {
        return try {
            ContextCompat.startForegroundService(context, Intent(context, serviceClass))
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun notifyFailure(context: Context) {
        try {
            val manager = context.getSystemService(NotificationManager::class.java)
            val channelId = "assistant_service_channel"
            manager.createNotificationChannel(
                NotificationChannel(channelId, "Assistant Service", NotificationManager.IMPORTANCE_LOW)
            )
            val openIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notification = NotificationCompat.Builder(context, channelId)
                .setContentTitle(context.getString(R.string.app_name))
                .setContentText(context.getString(R.string.service_issue_notification))
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentIntent(openIntent)
                .setAutoCancel(true)
                .build()
            manager.notify(1004, notification)
        } catch (e: Exception) {
            // Notification is best effort.
        }
    }
}

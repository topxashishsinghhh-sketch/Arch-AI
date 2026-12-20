package com.example.voiceassistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Thin foreground service for hands-free mode.
 * It keeps the microphone alive and mirrors the engine status in the notification.
 * All listening, AI, and command logic lives in [AssistantEngine].
 */
class AssistantService : Service() {

    private val notificationId = 1001
    private val channelId = "assistant_service_channel"

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var engine: AssistantEngine
    private lateinit var repository: AssistantRepository
    private var observeJob: Job? = null
    private var blockedStart = false

    override fun onCreate() {
        super.onCreate()
        repository = AssistantRepository.getInstance(this)
        engine = AssistantEngine.getInstance(this)
        isRunning = true
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            repository.setHandsFreeEnabled(false)
            engine.stopHandsFree()
            repository.setServiceIssue(ServiceIssue.NONE)
            stopSelf()
            return START_NOT_STICKY
        }

        repository.setServiceIssue(ServiceIssue.NONE)
        try {
            startForegroundCompat(createNotification("Starting..."))
        } catch (e: Exception) {
            // Android 14 and newer can block a microphone service that starts in the background.
            blockedStart = true
            stopSelf()
            return START_NOT_STICKY
        }

        if (repository.handsFreeEnabled.value) {
            engine.startHandsFree()
            observeStatus()
        } else {
            stopSelf()
        }
        return START_STICKY
    }

    private fun observeStatus() {
        observeJob?.cancel()
        observeJob = serviceScope.launch {
            combine(
                repository.assistantState,
                repository.handsFreeEnabled,
                engine.screenPaused,
                repository.wakeWordName
            ) { state, handsFree, paused, name ->
                WakeStatus.notificationText(
                    handsFreeEnabled = handsFree,
                    state = state,
                    screenPaused = paused,
                    wakeLabel = WakeWordMatcher.displayPhrase(name)
                )
            }.collect { status ->
                updateNotification(status)
            }
        }
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(notificationId, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Assistant Service",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(status: String): Notification {
        val stopIntent = Intent(this, AssistantService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this, 0, stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val openIntent = Intent(this, MainActivity::class.java)
        val openPendingIntent = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, channelId)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(status)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(openPendingIntent)
            .addAction(android.R.drawable.ic_delete, "Stop", stopPendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(status: String) {
        val notification = createNotification(status)
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(notificationId, notification)
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        observeJob?.cancel()
        engine.stopHandsFree()
        serviceScope.cancel()
        // If hands-free is still on, the system stopped this service without the user's choice.
        if (blockedStart) {
            repository.setServiceIssue(ServiceIssue.REBOOT_FAILED)
        } else if (repository.handsFreeEnabled.value) {
            repository.setServiceIssue(ServiceIssue.STOPPED)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "STOP_SERVICE"

        @Volatile
        var isRunning: Boolean = false
            private set
    }
}

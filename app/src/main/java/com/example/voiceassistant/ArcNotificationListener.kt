package com.example.voiceassistant

import android.service.notification.NotificationListenerService

/** Keeps a reference to the active listener so the "read my notifications" command can read the notification list. */
class ArcNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        instance = this
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        var instance: ArcNotificationListener? = null
            private set
    }
}

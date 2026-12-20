package com.example.voiceassistant

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class ReminderRequest(val text: String, val hour: Int, val minute: Int)

object ReminderParser {

    /** Parses "remind me to call mom at 7 pm" into text and time. Returns null if anything is missing. */
    fun parse(transcript: String): ReminderRequest? {
        val t = transcript.trim()
        val lower = t.lowercase()
        if (!lower.startsWith("remind me")) return null
        val time = AlarmParser.parseAlarmTime(t) ?: return null
        var body = t
        val reminderPrefix = Regex("^remind\\s+me\\s+(to\\s+|that\\s+|about\\s+)?", RegexOption.IGNORE_CASE)
        body = reminderPrefix.replace(body, "")
        // Cut the sentence at " at <time>" or " in ..."
        val cut = Regex("\\s+(at|by)\\s+\\d{1,2}([:.]\\d{2})?\\s*(am|pm)?\\b.*$", RegexOption.IGNORE_CASE)
        body = cut.replace(body, "").trim().trimEnd('.', '!', '?')
        // Also remove a trailing "tomorrow" or "today".
        body = body.replace(Regex("\\b(tomorrow|today|tonight)\\b", RegexOption.IGNORE_CASE), "").trim()
        if (body.isEmpty()) body = "Reminder"
        return ReminderRequest(body, time.first, time.second)
    }
}

/** Computes the next time for a reminder. If the time already passed today, it moves to tomorrow. */
internal fun nextReminderTime(hour: Int, minute: Int, now: Calendar = Calendar.getInstance()): Long {
    val target = (now.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        if (timeInMillis <= now.timeInMillis) add(Calendar.DAY_OF_YEAR, 1)
    }
    return target.timeInMillis
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val text = intent.getStringExtra(EXTRA_TEXT) ?: "Reminder"
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                android.app.NotificationChannel(
                    CHANNEL_ID,
                    "Reminders",
                    NotificationManager.IMPORTANCE_HIGH
                )
            )
        }
        val openIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openPending = PendingIntent.getActivity(
            context, 0, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle("Arch reminder")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .build()
        try {
            manager.notify((System.currentTimeMillis() % 100000).toInt(), notification)
        } catch (e: Exception) {
            // Ignore notification failures.
        }
    }

    companion object {
        const val CHANNEL_ID = "arch_reminders"
        const val EXTRA_TEXT = "reminder_text"
        const val EXTRA_ID = "reminder_id"
    }
}

class ReminderCommand : Command {

    override fun matches(transcript: String): Boolean {
        return transcript.startsWith("remind me") ||
            transcript.contains("next alarm") ||
            transcript == "what alarms do i have" ||
            transcript == "what is my alarm"
    }

    override suspend fun execute(transcript: String, context: Context): CommandResult {
        val lower = transcript.lowercase().trim()
        if (!lower.startsWith("remind me")) {
            val next = Settings.System.getString(context.contentResolver, Settings.System.NEXT_ALARM_FORMATTED)
            return if (next.isNullOrBlank()) {
                CommandResult.Handled("You have no alarm set.")
            } else {
                CommandResult.Handled("Your next alarm is at $next.")
            }
        }

        val request = ReminderParser.parse(transcript)
            ?: return CommandResult.Handled("What should I remind you about, and at what time?")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return CommandResult.Handled("I need notification permission to remind you. Please grant it in Settings.")
        }

        val triggerAt = nextReminderTime(request.hour, request.minute)
        val id = (triggerAt % 100000).toInt()
        val alarmIntent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_TEXT, request.text)
            putExtra(ReminderReceiver.EXTRA_ID, id)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id,
            alarmIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
            val time = AlarmParser.describeTime(request.hour, request.minute)
            val day = if (SimpleDateFormat("yyyyMMdd", Locale.US).format(triggerAt) ==
                SimpleDateFormat("yyyyMMdd", Locale.US).format(System.currentTimeMillis())
            ) "" else " tomorrow"
            CommandResult.Handled("I will remind you to ${request.text} at $time$day")
        } catch (e: Exception) {
            CommandResult.Handled("I could not set the reminder.")
        }
    }
}

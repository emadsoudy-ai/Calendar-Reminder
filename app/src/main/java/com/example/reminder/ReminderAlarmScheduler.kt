package com.example.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.local.ReminderScheduleEntity

object ReminderNotificationHelper {
    const val CHANNEL_ID = "whatsapp_reminders"
    const val CHANNEL_NAME = "Appointment Reminders"
    const val EXTRA_APPOINTMENT_KEY = "extra_appointment_key"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_CONTACT_NAME = "extra_contact_name"
    const val EXTRA_PHONE = "extra_phone"
    const val EXTRA_MESSAGE = "extra_message"
    const val EXTRA_START_TIME = "extra_start_time"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Alerts when it is time to send a client appointment reminder on WhatsApp."
                enableVibration(true)
            }
            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }
}

class ReminderAlarmScheduler(private val context: Context) {

    private val alarmManager: AlarmManager?
        get() = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager?.canScheduleExactAlarms() ?: false
        } else {
            true
        }
    }

    fun schedule(
        schedule: ReminderScheduleEntity,
        renderedMessage: String,
    ) {
        val manager = alarmManager ?: return
        if (!schedule.isAutoEnabled) {
            cancel(schedule.appointmentKey)
            return
        }
        val triggerAt = schedule.scheduledAtMillis
        if (triggerAt <= System.currentTimeMillis()) return

        val pendingIntent = buildPendingIntent(
            appointmentKey = schedule.appointmentKey,
            title = schedule.sourceTitle,
            contactName = schedule.contactName,
            phone = schedule.phoneNumber,
            message = renderedMessage,
            startTimeMillis = schedule.appointmentStartMillis,
        )

        runCatching {
            if (canScheduleExact()) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        }
    }

    fun cancel(appointmentKey: String) {
        val manager = alarmManager ?: return
        val intent = Intent(context, ReminderAlarmReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            requestCodeForKey(appointmentKey),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        manager.cancel(pending)
        pending.cancel()
    }

    private fun buildPendingIntent(
        appointmentKey: String,
        title: String,
        contactName: String,
        phone: String,
        message: String,
        startTimeMillis: Long,
    ): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            putExtra(ReminderNotificationHelper.EXTRA_APPOINTMENT_KEY, appointmentKey)
            putExtra(ReminderNotificationHelper.EXTRA_TITLE, title)
            putExtra(ReminderNotificationHelper.EXTRA_CONTACT_NAME, contactName)
            putExtra(ReminderNotificationHelper.EXTRA_PHONE, phone)
            putExtra(ReminderNotificationHelper.EXTRA_MESSAGE, message)
            putExtra(ReminderNotificationHelper.EXTRA_START_TIME, startTimeMillis)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCodeForKey(appointmentKey),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        fun requestCodeForKey(key: String): Int = key.hashCode() and 0x7FFFFFFF
    }
}

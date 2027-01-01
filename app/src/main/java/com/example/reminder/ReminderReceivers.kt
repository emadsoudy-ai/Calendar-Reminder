package com.example.reminder

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.ReminderStatus
import com.example.data.prefs.AppPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appointmentKey = intent.getStringExtra(ReminderNotificationHelper.EXTRA_APPOINTMENT_KEY) ?: return
        val title = intent.getStringExtra(ReminderNotificationHelper.EXTRA_TITLE).orEmpty().ifBlank { "Appointment" }
        val contactName = intent.getStringExtra(ReminderNotificationHelper.EXTRA_CONTACT_NAME).orEmpty().ifBlank { "Client" }
        val phone = intent.getStringExtra(ReminderNotificationHelper.EXTRA_PHONE).orEmpty()
        val message = intent.getStringExtra(ReminderNotificationHelper.EXTRA_MESSAGE).orEmpty()
        val startTime = intent.getLongExtra(ReminderNotificationHelper.EXTRA_START_TIME, System.currentTimeMillis())

        ReminderNotificationHelper.ensureChannel(context)
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.getInstance(context)
                val prefs = AppPreferencesRepository(context).preferences.first()
                db.reminderScheduleDao().updateStatus(
                    key = appointmentKey,
                    status = ReminderStatus.DUE.name,
                    sentAt = null,
                )

                val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
                if (!canNotify) return@launch

                val openAppIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val openAppPending = PendingIntent.getActivity(
                    context,
                    ReminderAlarmScheduler.requestCodeForKey("open_$appointmentKey"),
                    openAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )

                val whatsAppIntent = WhatsAppLauncher.buildSendIntent(
                    context = context,
                    rawPhone = phone,
                    message = message,
                    defaultCountryCode = prefs.preferredCountryCode,
                    preferredVariant = prefs.whatsAppVariant,
                )
                val whatsAppPending = PendingIntent.getActivity(
                    context,
                    ReminderAlarmScheduler.requestCodeForKey("wa_$appointmentKey"),
                    whatsAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )

                val notifText = "Reminder ready for $contactName (${DateTimeFormats.formatTime(startTime)})."
                val notification = NotificationCompat.Builder(context, ReminderNotificationHelper.CHANNEL_ID)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle("WhatsApp Reminder • $title")
                    .setContentText(notifText)
                    .setStyle(NotificationCompat.BigTextStyle().bigText("$notifText\n\n\"$message\""))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .setContentIntent(openAppPending)
                    .addAction(
                        android.R.drawable.ic_menu_send,
                        "Send via WhatsApp",
                        whatsAppPending,
                    )
                    .build()

                NotificationManagerCompat.from(context).notify(
                    ReminderAlarmScheduler.requestCodeForKey(appointmentKey),
                    notification,
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.getInstance(context)
                val scheduler = ReminderAlarmScheduler(context)
                val schedules = db.reminderScheduleDao().getActiveScheduled()
                val templates = db.templateDao().getAll().associateBy { it.id }
                val defaultTemplate = templates.values.firstOrNull { it.isDefault } ?: templates.values.firstOrNull()

                for (schedule in schedules) {
                    val templateBody = schedule.customMessage?.takeIf { it.isNotBlank() }
                        ?: schedule.templateId?.let { templates[it]?.body }
                        ?: defaultTemplate?.body
                        ?: "Hi ${schedule.contactName.ifBlank { "there" }}, reminder for ${schedule.sourceTitle} on ${DateTimeFormats.formatFullDate(schedule.appointmentStartMillis)} at ${DateTimeFormats.formatTime(schedule.appointmentStartMillis)}."

                    val rendered = templateBody
                        .replace("{name}", schedule.contactName.ifBlank { "there" })
                        .replace("{phone}", schedule.phoneNumber)
                        .replace("{title}", schedule.sourceTitle)
                        .replace("{date}", DateTimeFormats.formatFullDate(schedule.appointmentStartMillis))
                        .replace("{time}", DateTimeFormats.formatTime(schedule.appointmentStartMillis))
                        .replace("{location}", schedule.location.ifBlank { "scheduled location" })
                        .replace("{calendar}", schedule.calendarName.ifBlank { "Calendar" })

                    scheduler.schedule(schedule, rendered)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

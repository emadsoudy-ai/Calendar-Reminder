package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        MessageTemplateEntity::class,
        LocalAppointmentEntity::class,
        ReminderScheduleEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun templateDao(): TemplateDao
    abstract fun localAppointmentDao(): LocalAppointmentDao
    abstract fun reminderScheduleDao(): ReminderScheduleDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "remindflow.db",
                ).build().also { INSTANCE = it }
            }
        }

        val STARTER_TEMPLATES = listOf(
            MessageTemplateEntity(
                name = "Friendly Day-Before",
                category = "Reminder",
                body = "Hi {name}, this is a friendly reminder about your \"{title}\" appointment on {date} at {time}. Location: {location}. Reply YES to confirm or let us know if you need to reschedule.",
                isDefault = true,
            ),
            MessageTemplateEntity(
                name = "Short 1-Hour Ping",
                category = "Urgent",
                body = "Hi {name}! Just checking in — we're scheduled for \"{title}\" in about an hour ({time}). See you soon!",
                isDefault = false,
            ),
            MessageTemplateEntity(
                name = "Booking Confirmation",
                category = "Confirmation",
                body = "Hello {name}, your appointment \"{title}\" is confirmed for {date} at {time} ({location}). Feel free to message here with any questions beforehand.",
                isDefault = false,
            ),
            MessageTemplateEntity(
                name = "Morning-Of Check-In",
                category = "Reminder",
                body = "Good morning {name}! Looking forward to seeing you today at {time} for \"{title}\". Please reach out if anything changes.",
                isDefault = false,
            ),
            MessageTemplateEntity(
                name = "Reschedule Follow-Up",
                category = "Follow-up",
                body = "Hi {name}, we noticed your \"{title}\" session on {date}. Would you like to pick a new date and time that works better for you?",
                isDefault = false,
            ),
        )
    }
}

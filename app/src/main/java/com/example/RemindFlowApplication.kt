package com.example

import android.app.Application
import com.example.data.RemindFlowRepository
import com.example.data.local.AppDatabase
import com.example.data.prefs.AppPreferencesRepository
import com.example.data.sync.CalendarSyncManager
import com.example.data.sync.ContactResolver
import com.example.reminder.ReminderAlarmScheduler
import com.example.reminder.ReminderNotificationHelper

class RemindFlowApplication : Application() {
    lateinit var repository: RemindFlowRepository
        private set

    override fun onCreate() {
        super.onCreate()
        ReminderNotificationHelper.ensureChannel(this)
        val database = AppDatabase.getInstance(this)
        val prefs = AppPreferencesRepository(this)
        val contacts = ContactResolver(this)
        val calendar = CalendarSyncManager(this, contacts)
        val scheduler = ReminderAlarmScheduler(this)
        repository = RemindFlowRepository(
            context = this,
            database = database,
            preferencesRepository = prefs,
            contactResolver = contacts,
            calendarSyncManager = calendar,
            alarmScheduler = scheduler,
        )
    }
}

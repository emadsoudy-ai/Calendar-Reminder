package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ReminderStatus {
    SCHEDULED,
    DUE,
    SENT,
    SKIPPED,
}

@Entity(tableName = "templates")
data class MessageTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val category: String,
    val body: String,
    val isDefault: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "local_appointments")
data class LocalAppointmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val location: String = "",
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val clientName: String = "",
    val clientPhone: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "reminder_schedules")
data class ReminderScheduleEntity(
    @PrimaryKey val appointmentKey: String,
    val sourceTitle: String,
    val appointmentStartMillis: Long,
    val appointmentEndMillis: Long,
    val location: String = "",
    val calendarName: String = "",
    val contactName: String = "",
    val phoneNumber: String = "",
    val templateId: Long? = null,
    val customMessage: String? = null,
    val scheduledAtMillis: Long,
    val leadPreset: String = "24h",
    val status: String = ReminderStatus.SCHEDULED.name,
    val isAutoEnabled: Boolean = true,
    val sentAtMillis: Long? = null,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

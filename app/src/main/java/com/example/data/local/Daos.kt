package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TemplateDao {
    @Query("SELECT * FROM templates ORDER BY isDefault DESC, createdAtMillis ASC")
    fun observeAll(): Flow<List<MessageTemplateEntity>>

    @Query("SELECT * FROM templates ORDER BY isDefault DESC, createdAtMillis ASC")
    suspend fun getAll(): List<MessageTemplateEntity>

    @Query("SELECT * FROM templates WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): MessageTemplateEntity?

    @Query("SELECT COUNT(*) FROM templates")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(template: MessageTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(templates: List<MessageTemplateEntity>)

    @Update
    suspend fun update(template: MessageTemplateEntity)

    @Delete
    suspend fun delete(template: MessageTemplateEntity)

    @Query("UPDATE templates SET isDefault = 0")
    suspend fun clearDefaultFlags()

    @Query("UPDATE templates SET isDefault = 1 WHERE id = :id")
    suspend fun setDefaultFlag(id: Long)
}

@Dao
interface LocalAppointmentDao {
    @Query("SELECT * FROM local_appointments ORDER BY startTimeMillis ASC")
    fun observeAll(): Flow<List<LocalAppointmentEntity>>

    @Query("SELECT * FROM local_appointments ORDER BY startTimeMillis ASC")
    suspend fun getAll(): List<LocalAppointmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(appointment: LocalAppointmentEntity): Long

    @Update
    suspend fun update(appointment: LocalAppointmentEntity)

    @Query("DELETE FROM local_appointments WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ReminderScheduleDao {
    @Query("SELECT * FROM reminder_schedules ORDER BY scheduledAtMillis ASC")
    fun observeAll(): Flow<List<ReminderScheduleEntity>>

    @Query("SELECT * FROM reminder_schedules ORDER BY scheduledAtMillis ASC")
    suspend fun getAll(): List<ReminderScheduleEntity>

    @Query("SELECT * FROM reminder_schedules WHERE appointmentKey = :key LIMIT 1")
    suspend fun getByKey(key: String): ReminderScheduleEntity?

    @Query("SELECT * FROM reminder_schedules WHERE status = 'SCHEDULED' AND isAutoEnabled = 1 ORDER BY scheduledAtMillis ASC")
    suspend fun getActiveScheduled(): List<ReminderScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(schedule: ReminderScheduleEntity)

    @Query("UPDATE reminder_schedules SET status = :status, sentAtMillis = :sentAt, updatedAtMillis = :updatedAt WHERE appointmentKey = :key")
    suspend fun updateStatus(key: String, status: String, sentAt: Long?, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE reminder_schedules SET isAutoEnabled = :enabled, updatedAtMillis = :updatedAt WHERE appointmentKey = :key")
    suspend fun updateAutoEnabled(key: String, enabled: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM reminder_schedules WHERE appointmentKey = :key")
    suspend fun deleteByKey(key: String)
}

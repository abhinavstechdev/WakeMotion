package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AlarmDao {
    @Query("SELECT * FROM alarms ORDER BY hour ASC, minute ASC, id ASC")
    fun observeAllAlarms(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarms ORDER BY hour ASC, minute ASC, id ASC")
    suspend fun getAllAlarmsOnce(): List<AlarmEntity>

    @Query("SELECT * FROM alarms WHERE isEnabled = 1 ORDER BY hour ASC, minute ASC")
    suspend fun getEnabledAlarmsOnce(): List<AlarmEntity>

    @Query("SELECT * FROM alarms WHERE id = :id LIMIT 1")
    suspend fun getAlarmById(id: Long): AlarmEntity?

    @Query("SELECT * FROM alarms WHERE noteId = :noteId ORDER BY hour ASC, minute ASC")
    suspend fun getAlarmsForNote(noteId: Long): List<AlarmEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlarm(alarm: AlarmEntity): Long

    @Update
    suspend fun updateAlarm(alarm: AlarmEntity)

    @Delete
    suspend fun deleteAlarm(alarm: AlarmEntity)

    @Query("DELETE FROM alarms WHERE id = :id")
    suspend fun deleteAlarmById(id: Long)

    @Query("UPDATE alarms SET isEnabled = :enabled WHERE id = :id")
    suspend fun setAlarmEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE alarms SET isCompleted = :completed, isEnabled = :enabled, snoozedUntilMillis = NULL WHERE id = :id")
    suspend fun setAlarmCompleted(id: Long, completed: Boolean, enabled: Boolean)

    @Query("DELETE FROM alarms")
    suspend fun deleteAllAlarms()
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY updatedAtMillis DESC")
    fun observeAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY updatedAtMillis DESC")
    suspend fun getAllNotesOnce(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getNoteById(id: Long): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity): Long

    @Update
    suspend fun updateNote(note: NoteEntity)

    @Delete
    suspend fun deleteNote(note: NoteEntity)

    @Query("DELETE FROM notes")
    suspend fun deleteAllNotes()
}

@Dao
interface CustomRingtoneDao {
    @Query("SELECT * FROM custom_ringtones ORDER BY isFavorite DESC, lastUsedMillis DESC, createdAtMillis DESC")
    fun observeAllRingtones(): Flow<List<CustomRingtoneEntity>>

    @Query("SELECT * FROM custom_ringtones ORDER BY createdAtMillis DESC")
    suspend fun getAllRingtonesOnce(): List<CustomRingtoneEntity>

    @Query("SELECT * FROM custom_ringtones WHERE id = :id LIMIT 1")
    suspend fun getRingtoneById(id: Long): CustomRingtoneEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRingtone(ringtone: CustomRingtoneEntity): Long

    @Update
    suspend fun updateRingtone(ringtone: CustomRingtoneEntity)

    @Delete
    suspend fun deleteRingtone(ringtone: CustomRingtoneEntity)

    @Query("DELETE FROM custom_ringtones")
    suspend fun deleteAllRingtones()
}

@Dao
interface AlarmHistoryDao {
    @Query("SELECT * FROM alarm_history ORDER BY timestampMillis DESC")
    fun observeAllHistory(): Flow<List<AlarmHistoryEntity>>

    @Query("SELECT * FROM alarm_history ORDER BY timestampMillis DESC")
    suspend fun getAllHistoryOnce(): List<AlarmHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: AlarmHistoryEntity): Long

    @Query("DELETE FROM alarm_history WHERE timestampMillis < :cutoffMillis")
    suspend fun deleteOlderThan(cutoffMillis: Long)

    @Query("DELETE FROM alarm_history")
    suspend fun deleteAllHistory()
}

package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.example.domain.model.AlarmCategory
import com.example.domain.model.AlarmOutcome
import com.example.domain.model.ChallengeType
import com.example.domain.model.DifficultyLevel
import com.example.domain.model.DismissalMethod
import com.example.domain.model.PhonePlacement
import com.example.domain.model.RecurrenceType
import com.example.domain.model.ReminderPriority
import com.example.domain.model.ReminderType
import com.example.domain.model.RingtoneSourceType
import com.example.domain.model.SoundOutputMode
import com.example.domain.model.VibrationPattern

class WakeMotionTypeConverters {
    @TypeConverter fun fromChallengeType(v: ChallengeType): String = v.name
    @TypeConverter fun toChallengeType(v: String): ChallengeType =
        ChallengeType.entries.firstOrNull { it.name == v } ?: ChallengeType.RUN

    @TypeConverter fun fromDifficulty(v: DifficultyLevel): String = v.name
    @TypeConverter fun toDifficulty(v: String): DifficultyLevel =
        DifficultyLevel.entries.firstOrNull { it.name == v } ?: DifficultyLevel.MEDIUM

    @TypeConverter fun fromPlacement(v: PhonePlacement): String = v.name
    @TypeConverter fun toPlacement(v: String): PhonePlacement =
        PhonePlacement.entries.firstOrNull { it.name == v } ?: PhonePlacement.ANY

    @TypeConverter fun fromVibration(v: VibrationPattern): String = v.name
    @TypeConverter fun toVibration(v: String): VibrationPattern =
        VibrationPattern.entries.firstOrNull { it.name == v } ?: VibrationPattern.DOUBLE_PULSE

    @TypeConverter fun fromOutcome(v: AlarmOutcome): String = v.name
    @TypeConverter fun toOutcome(v: String): AlarmOutcome =
        AlarmOutcome.entries.firstOrNull { it.name == v } ?: AlarmOutcome.COMPLETED

    @TypeConverter fun fromCategory(v: AlarmCategory): String = v.name
    @TypeConverter fun toCategory(v: String): AlarmCategory =
        AlarmCategory.entries.firstOrNull { it.name == v } ?: AlarmCategory.GENERAL

    @TypeConverter fun fromPriority(v: ReminderPriority): String = v.name
    @TypeConverter fun toPriority(v: String): ReminderPriority =
        ReminderPriority.entries.firstOrNull { it.name == v } ?: ReminderPriority.MEDIUM

    @TypeConverter fun fromReminderType(v: ReminderType): String = v.name
    @TypeConverter fun toReminderType(v: String): ReminderType =
        ReminderType.entries.firstOrNull { it.name == v } ?: ReminderType.ALARM

    @TypeConverter fun fromRecurrenceType(v: RecurrenceType): String = v.name
    @TypeConverter fun toRecurrenceType(v: String): RecurrenceType =
        RecurrenceType.entries.firstOrNull { it.name == v } ?: RecurrenceType.ONCE

    @TypeConverter fun fromDismissalMethod(v: DismissalMethod): String = v.name
    @TypeConverter fun toDismissalMethod(v: String): DismissalMethod =
        DismissalMethod.entries.firstOrNull { it.name == v } ?: DismissalMethod.TAP

    @TypeConverter fun fromSoundOutputMode(v: SoundOutputMode): String = v.name
    @TypeConverter fun toSoundOutputMode(v: String): SoundOutputMode =
        SoundOutputMode.entries.firstOrNull { it.name == v } ?: SoundOutputMode.SOUND_AND_VIBRATION

    @TypeConverter fun fromRingtoneSourceType(v: RingtoneSourceType): String = v.name
    @TypeConverter fun toRingtoneSourceType(v: String): RingtoneSourceType =
        RingtoneSourceType.entries.firstOrNull { it.name == v } ?: RingtoneSourceType.BUILT_IN

    @TypeConverter fun fromNoteSurfaceTint(v: com.example.domain.model.NoteSurfaceTint): String = v.name
    @TypeConverter fun toNoteSurfaceTint(v: String): com.example.domain.model.NoteSurfaceTint =
        com.example.domain.model.NoteSurfaceTint.entries.firstOrNull { it.name == v } ?: com.example.domain.model.NoteSurfaceTint.DEFAULT
}

@Database(
    entities = [
        AlarmEntity::class,
        NoteEntity::class,
        CustomRingtoneEntity::class,
        AlarmHistoryEntity::class
    ],
    version = 3,
    exportSchema = false
)
@TypeConverters(WakeMotionTypeConverters::class)
abstract class WakeMotionDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmDao
    abstract fun noteDao(): NoteDao
    abstract fun customRingtoneDao(): CustomRingtoneDao
    abstract fun alarmHistoryDao(): AlarmHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: WakeMotionDatabase? = null

        fun getInstance(context: Context): WakeMotionDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WakeMotionDatabase::class.java,
                    "wakemotion_db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

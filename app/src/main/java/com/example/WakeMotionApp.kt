package com.example

import android.app.Application
import com.example.alarm.AlarmForegroundService
import com.example.alarm.AlarmScheduler
import com.example.alarm.PermissionStatusManager
import com.example.data.local.SettingsDataStore
import com.example.data.local.WakeMotionDatabase
import com.example.data.repository.WakeMotionRepository
import com.example.sensor.SensorAvailability
import com.example.sensor.SensorCapabilityManager

class WakeMotionApp : Application() {

    lateinit var database: WakeMotionDatabase
        private set
    lateinit var settingsDataStore: SettingsDataStore
        private set
    lateinit var repository: WakeMotionRepository
        private set
    lateinit var alarmScheduler: AlarmScheduler
        private set
    lateinit var permissionStatusManager: PermissionStatusManager
        private set
    lateinit var sensorAvailability: SensorAvailability
        private set

    override fun onCreate() {
        super.onCreate()
        database = WakeMotionDatabase.getInstance(this)
        settingsDataStore = SettingsDataStore(this)
        repository = WakeMotionRepository(
            alarmDao = database.alarmDao(),
            noteDao = database.noteDao(),
            customRingtoneDao = database.customRingtoneDao(),
            historyDao = database.alarmHistoryDao(),
            settingsDataStore = settingsDataStore
        )
        alarmScheduler = AlarmScheduler(this)
        permissionStatusManager = PermissionStatusManager(this)
        sensorAvailability = SensorCapabilityManager(this).inspectCapabilities()
        AlarmForegroundService.ensureNotificationChannel(this)
    }
}

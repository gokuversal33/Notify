package com.example.notify.alarmManager

import com.example.notify.data.Alarms

interface AlarmScheduler {
    fun cancel(alarm: Alarms)
    fun cancelByAlarmId(alarmId: String)
    fun cancelGroupAlarms(groupId: String)
    fun schedule(alarm: Alarms)
    fun scheduleAlarms(alarms: List<Alarms>)
    fun syncAlarms(alarms: List<Alarms>, nowMillis: Long = System.currentTimeMillis())
    fun restorePersistedAlarms(nowMillis: Long = System.currentTimeMillis())
    fun cancelAll()
}

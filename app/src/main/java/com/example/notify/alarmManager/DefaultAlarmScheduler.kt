package com.example.notify.alarmManager

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.notify.data.Alarms

class AndroidAlarmTriggerGateway(private val context: Context) : AlarmTriggerGateway {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override fun registerTrigger(slot: AlertTriggerSlot) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra("EXTRA_MESSAGE", slot.alarmId)
            putExtra("EXTRA_TITLE", slot.title)
            putExtra("EXTRA_DESCRIPTION", slot.description)
            putExtra("EXTRA_GROUP", slot.groupDisplay)
            putExtra("EXTRA_END_DATE", slot.endDateDisplay)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            slot.requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                slot.triggerAtMillis,
                pendingIntent
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                slot.triggerAtMillis,
                pendingIntent
            )
        }
    }

    override fun cancelTrigger(requestCode: Int) {
        val intent = Intent(context, AlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }
}

class DefaultAlarmScheduler(
    private val gateway: AlarmTriggerGateway,
    private val registryStore: AlertRegistryStore,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : AlarmScheduler {

    constructor(context: Context) : this(
        gateway = AndroidAlarmTriggerGateway(context),
        registryStore = SharedPrefsAlertRegistryStore(context)
    )

    override fun schedule(alarm: Alarms) {
        val now = clock()
        val existingOthers = registryStore.readSlots().filterNot { it.alarmId == alarm.alarmId }
        val staleForThisAlarm = registryStore.readSlots().filter { it.alarmId == alarm.alarmId }
        staleForThisAlarm.forEach { gateway.cancelTrigger(it.requestCode) }

        val freshSlots = AlertSchedulePlanner.computeSlots(alarm, now)
        freshSlots.forEach { gateway.registerTrigger(it) }

        registryStore.writeSlots(existingOthers + freshSlots)
        val cachedOthers = registryStore.readCachedAlarms().filterNot { it.alarmId == alarm.alarmId }
        registryStore.writeCachedAlarms(cachedOthers + alarm)
    }

    override fun scheduleAlarms(alarms: List<Alarms>) {
        syncAlarms(alarms, clock())
    }

    override fun syncAlarms(alarms: List<Alarms>, nowMillis: Long) {
        val previousSlots = registryStore.readSlots()
        val nextSlots = alarms.flatMap { AlertSchedulePlanner.computeSlots(it, nowMillis) }
        val nextRequestCodes = nextSlots.mapTo(mutableSetOf()) { it.requestCode }

        previousSlots.forEach { oldSlot ->
            if (oldSlot.requestCode !in nextRequestCodes) {
                gateway.cancelTrigger(oldSlot.requestCode)
            }
        }
        nextSlots.forEach { slot ->
            gateway.registerTrigger(slot)
        }

        registryStore.writeSlots(nextSlots)
        registryStore.writeCachedAlarms(alarms)
    }

    override fun restorePersistedAlarms(nowMillis: Long) {
        val cachedAlarms = registryStore.readCachedAlarms()
        if (cachedAlarms.isNotEmpty()) {
            syncAlarms(cachedAlarms, nowMillis)
        } else {
            val remainingSlots = registryStore.readSlots().filter { it.triggerAtMillis > nowMillis }
            remainingSlots.forEach { gateway.registerTrigger(it) }
            registryStore.writeSlots(remainingSlots)
        }
    }

    override fun cancel(alarm: Alarms) {
        cancelByAlarmId(alarm.alarmId)
    }

    override fun cancelByAlarmId(alarmId: String) {
        if (alarmId.isBlank()) return
        val allSlots = registryStore.readSlots()
        val matching = allSlots.filter { it.alarmId == alarmId }
        matching.forEach { gateway.cancelTrigger(it.requestCode) }

        registryStore.writeSlots(allSlots.filterNot { it.alarmId == alarmId })
        registryStore.writeCachedAlarms(
            registryStore.readCachedAlarms().filterNot { it.alarmId == alarmId }
        )
    }

    override fun cancelGroupAlarms(groupId: String) {
        if (groupId.isBlank()) return
        val allSlots = registryStore.readSlots()
        val matching = allSlots.filter { it.groupId == groupId }
        matching.forEach { gateway.cancelTrigger(it.requestCode) }

        registryStore.writeSlots(allSlots.filterNot { it.groupId == groupId })
        registryStore.writeCachedAlarms(
            registryStore.readCachedAlarms().filterNot { it.currentGroupId == groupId }
        )
    }

    override fun cancelAll() {
        registryStore.readSlots().forEach { slot ->
            gateway.cancelTrigger(slot.requestCode)
        }
        registryStore.writeSlots(emptyList())
        registryStore.writeCachedAlarms(emptyList())
    }
}

package com.example.notify.alarmManager

import android.content.Context
import com.example.notify.data.Alarms
import com.example.notify.domain.TaskStatus
import org.json.JSONArray
import org.json.JSONObject

data class AlertTriggerSlot(
    val alarmId: String,
    val groupId: String,
    val triggerAtMillis: Long,
    val requestCode: Int,
    val title: String,
    val description: String,
    val groupDisplay: String,
    val endDateDisplay: String
)

object AlertSchedulePlanner {
    // Only the next 3 repeats plus the deadline. AlarmReceiver sets the next ones when an alert fires.
    const val DEFAULT_MAX_SLOTS_PER_ALARM = 4

    // Android allows about 500 alarms per app, so stay below that.
    const val MAX_TOTAL_SLOTS = 400

    fun generateRequestCode(alarmId: String, triggerAtMillis: Long): Int {
        return "${alarmId}_$triggerAtMillis".hashCode()
    }

    fun computeSlots(
        alarm: Alarms,
        nowMillis: Long,
        maxSlotsPerAlarm: Int = DEFAULT_MAX_SLOTS_PER_ALARM
    ): List<AlertTriggerSlot> {
        if (alarm.alarmId.isBlank()) return emptyList()
        if (alarm.taskStatus == TaskStatus.COMPLETED) return emptyList()
        if (alarm.endTimeInMillis <= nowMillis) return emptyList()

        val groupKey = if (alarm.isPersonal) "personal" else alarm.currentGroupId
        val groupLabel = if (alarm.isPersonal) "Personal" else alarm.groupDisp
        val timestamps = linkedSetOf<Long>()

        if (alarm.intervalInMillis <= 0L) {
            if (alarm.startTimeInMillis > nowMillis && alarm.startTimeInMillis < alarm.endTimeInMillis) {
                timestamps.add(alarm.startTimeInMillis)
            }
            timestamps.add(alarm.endTimeInMillis)
        } else {
            var nextTrigger = if (nowMillis >= alarm.startTimeInMillis) {
                val elapsed = nowMillis - alarm.startTimeInMillis
                val steps = (elapsed / alarm.intervalInMillis) + 1L
                alarm.startTimeInMillis + (steps * alarm.intervalInMillis)
            } else {
                alarm.startTimeInMillis
            }

            val cap = maxOf(1, maxSlotsPerAlarm - 1)
            while (nextTrigger < alarm.endTimeInMillis && timestamps.size < cap) {
                if (nextTrigger > nowMillis) {
                    timestamps.add(nextTrigger)
                }
                nextTrigger += alarm.intervalInMillis
            }
            timestamps.add(alarm.endTimeInMillis)
        }

        return timestamps.sorted().map { triggerAt ->
            AlertTriggerSlot(
                alarmId = alarm.alarmId,
                groupId = groupKey,
                triggerAtMillis = triggerAt,
                requestCode = generateRequestCode(alarm.alarmId, triggerAt),
                title = alarm.title,
                description = alarm.description,
                groupDisplay = groupLabel,
                endDateDisplay = alarm.endDateDisplay
            )
        }
    }
}

interface AlertRegistryStore {
    fun readSlots(): List<AlertTriggerSlot>
    fun writeSlots(slots: List<AlertTriggerSlot>)
    fun readCachedAlarms(): List<Alarms>
    fun writeCachedAlarms(alarms: List<Alarms>)
}

class InMemoryAlertRegistryStore : AlertRegistryStore {
    private var slots: List<AlertTriggerSlot> = emptyList()
    private var alarms: List<Alarms> = emptyList()

    override fun readSlots(): List<AlertTriggerSlot> = slots

    override fun writeSlots(slots: List<AlertTriggerSlot>) {
        this.slots = slots.toList()
    }

    override fun readCachedAlarms(): List<Alarms> = alarms

    override fun writeCachedAlarms(alarms: List<Alarms>) {
        this.alarms = alarms.toList()
    }
}

class SharedPrefsAlertRegistryStore(context: Context) : AlertRegistryStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun readSlots(): List<AlertTriggerSlot> {
        val raw = prefs.getString(KEY_SLOTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        AlertTriggerSlot(
                            alarmId = obj.optString("alarmId"),
                            groupId = obj.optString("groupId"),
                            triggerAtMillis = obj.optLong("triggerAtMillis"),
                            requestCode = obj.optInt("requestCode"),
                            title = obj.optString("title"),
                            description = obj.optString("description"),
                            groupDisplay = obj.optString("groupDisplay"),
                            endDateDisplay = obj.optString("endDateDisplay")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    override fun writeSlots(slots: List<AlertTriggerSlot>) {
        val arr = JSONArray()
        slots.forEach { slot ->
            arr.put(
                JSONObject()
                    .put("alarmId", slot.alarmId)
                    .put("groupId", slot.groupId)
                    .put("triggerAtMillis", slot.triggerAtMillis)
                    .put("requestCode", slot.requestCode)
                    .put("title", slot.title)
                    .put("description", slot.description)
                    .put("groupDisplay", slot.groupDisplay)
                    .put("endDateDisplay", slot.endDateDisplay)
            )
        }
        prefs.edit().putString(KEY_SLOTS, arr.toString()).apply()
    }

    override fun readCachedAlarms(): List<Alarms> {
        val raw = prefs.getString(KEY_ALARMS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        Alarms(
                            alarmId = obj.optString("alarmId"),
                            title = obj.optString("title"),
                            description = obj.optString("description"),
                            endDateDisplay = obj.optString("endDateDisplay"),
                            groupDisp = obj.optString("groupDisp"),
                            currentGroupId = obj.optString("currentGroupId"),
                            intervalInMillis = obj.optLong("intervalInMillis"),
                            startTimeInMillis = obj.optLong("startTimeInMillis"),
                            endTimeInMillis = obj.optLong("endTimeInMillis"),
                            status = obj.optString("status"),
                            isPersonal = obj.optBoolean("isPersonal", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    override fun writeCachedAlarms(alarms: List<Alarms>) {
        val arr = JSONArray()
        alarms.forEach { alarm ->
            arr.put(
                JSONObject()
                    .put("alarmId", alarm.alarmId)
                    .put("title", alarm.title)
                    .put("description", alarm.description)
                    .put("endDateDisplay", alarm.endDateDisplay)
                    .put("groupDisp", alarm.groupDisp)
                    .put("currentGroupId", alarm.currentGroupId)
                    .put("intervalInMillis", alarm.intervalInMillis)
                    .put("startTimeInMillis", alarm.startTimeInMillis)
                    .put("endTimeInMillis", alarm.endTimeInMillis)
                    .put("status", alarm.status)
                    .put("isPersonal", alarm.isPersonal)
            )
        }
        prefs.edit().putString(KEY_ALARMS, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "groupsync_alert_registry"
        private const val KEY_SLOTS = "scheduled_slots_v1"
        private const val KEY_ALARMS = "cached_alarms_v1"
    }
}

interface AlarmTriggerGateway {
    fun registerTrigger(slot: AlertTriggerSlot)
    fun cancelTrigger(requestCode: Int)
}

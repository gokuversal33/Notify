package com.example.notify.alarmManager

import com.example.notify.data.Alarms
import com.example.notify.domain.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class RecordingAlarmTriggerGateway : AlarmTriggerGateway {
    val activeTriggers = linkedMapOf<Int, AlertTriggerSlot>()
    val cancelledCodes = mutableListOf<Int>()

    override fun registerTrigger(slot: AlertTriggerSlot) {
        activeTriggers[slot.requestCode] = slot
    }

    override fun cancelTrigger(requestCode: Int) {
        activeTriggers.remove(requestCode)
        cancelledCodes.add(requestCode)
    }
}

class AlertSchedulerModuleTest {

    @Test
    fun schedule_withZeroInterval_doesNotDivideByZeroOrInfiniteLoop() {
        val gateway = RecordingAlarmTriggerGateway()
        val store = InMemoryAlertRegistryStore()
        var now = 1_000_000L
        val scheduler = DefaultAlarmScheduler(gateway, store) { now }

        val alarmPastStart = Alarms(
            alarmId = "zero-1",
            title = "Final Submission",
            currentGroupId = "grp-1",
            intervalInMillis = 0L,
            startTimeInMillis = 900_000L,
            endTimeInMillis = 1_500_000L
        )
        scheduler.schedule(alarmPastStart)
        assertEquals(1, gateway.activeTriggers.size)
        assertEquals(1_500_000L, gateway.activeTriggers.values.single().triggerAtMillis)

        now = 800_000L
        val alarmFutureStart = alarmPastStart.copy(alarmId = "zero-2")
        scheduler.schedule(alarmFutureStart)
        val zero2Slots = gateway.activeTriggers.values.filter { it.alarmId == "zero-2" }
        assertEquals(listOf(900_000L, 1_500_000L), zero2Slots.map { it.triggerAtMillis })
    }

    @Test
    fun cancelByAlarmId_cancelsEveryRepeatedIntervalSlot_notOnlyStartTime() {
        val gateway = RecordingAlarmTriggerGateway()
        val store = InMemoryAlertRegistryStore()
        val scheduler = DefaultAlarmScheduler(gateway, store) { 1_000L }

        val multiIntervalAlarm = Alarms(
            alarmId = "repeat-1",
            title = "Sprint Milestone",
            currentGroupId = "grp-4",
            intervalInMillis = 10_000L,
            startTimeInMillis = 5_000L,
            endTimeInMillis = 35_000L
        )
        scheduler.schedule(multiIntervalAlarm)
        assertEquals(4, gateway.activeTriggers.size)

        scheduler.cancel(multiIntervalAlarm)
        assertTrue(gateway.activeTriggers.isEmpty())
        assertTrue(store.readSlots().isEmpty())
    }

    @Test
    fun cancelGroupAlarms_removesOnlyLeavingGroupSlots_andKeepsOtherGroups() {
        val gateway = RecordingAlarmTriggerGateway()
        val store = InMemoryAlertRegistryStore()
        val scheduler = DefaultAlarmScheduler(gateway, store) { 1_000L }

        val groupA = Alarms(
            alarmId = "a-1",
            title = "Group A Task",
            currentGroupId = "grp-A",
            intervalInMillis = 5_000L,
            startTimeInMillis = 5_000L,
            endTimeInMillis = 15_000L
        )
        val groupB = Alarms(
            alarmId = "b-1",
            title = "Group B Task",
            currentGroupId = "grp-B",
            intervalInMillis = 5_000L,
            startTimeInMillis = 5_000L,
            endTimeInMillis = 15_000L
        )

        scheduler.syncAlarms(listOf(groupA, groupB), nowMillis = 1_000L)
        assertEquals(6, gateway.activeTriggers.size)

        scheduler.cancelGroupAlarms("grp-A")
        assertEquals(3, gateway.activeTriggers.size)
        assertTrue(gateway.activeTriggers.values.all { it.groupId == "grp-B" })
    }

    @Test
    fun completedReminders_neverScheduleAlerts_andCancelExistingOnesOnSync() {
        val gateway = RecordingAlarmTriggerGateway()
        val store = InMemoryAlertRegistryStore()
        val scheduler = DefaultAlarmScheduler(gateway, store) { 1_000L }

        val inProgress = Alarms(
            alarmId = "task-9",
            title = "QA Matrix",
            currentGroupId = "grp-4",
            intervalInMillis = 10_000L,
            startTimeInMillis = 10_000L,
            endTimeInMillis = 30_000L,
            status = TaskStatus.IN_PROGRESS.name
        )
        scheduler.syncAlarms(listOf(inProgress), nowMillis = 1_000L)
        assertFalse(gateway.activeTriggers.isEmpty())

        val completed = inProgress.copy(status = TaskStatus.COMPLETED.name)
        scheduler.syncAlarms(listOf(completed), nowMillis = 2_000L)
        assertTrue(gateway.activeTriggers.isEmpty())
    }

    @Test
    fun restorePersistedAlarms_reRegistersRemainingFutureSlotsAfterReboot() {
        val preBootGateway = RecordingAlarmTriggerGateway()
        val sharedStore = InMemoryAlertRegistryStore()
        val preBootScheduler = DefaultAlarmScheduler(preBootGateway, sharedStore) { 1_000L }

        val alarm = Alarms(
            alarmId = "reboot-1",
            title = "Defense Slides",
            currentGroupId = "grp-4",
            intervalInMillis = 10_000L,
            startTimeInMillis = 10_000L,
            endTimeInMillis = 40_000L
        )
        preBootScheduler.syncAlarms(listOf(alarm), nowMillis = 1_000L)
        assertEquals(listOf(10_000L, 20_000L, 30_000L, 40_000L), preBootGateway.activeTriggers.values.map { it.triggerAtMillis })

        // Simulate OS reboot at t = 25_000L (OS wiped AlarmManager memory, SharedPreferences store survived)
        val postBootGateway = RecordingAlarmTriggerGateway()
        val postBootScheduler = DefaultAlarmScheduler(postBootGateway, sharedStore) { 25_000L }
        postBootScheduler.restorePersistedAlarms(nowMillis = 25_000L)

        assertEquals(listOf(30_000L, 40_000L), postBootGateway.activeTriggers.values.map { it.triggerAtMillis })
    }

    @Test
    fun computeSlots_capsExcessiveRepeatCount_whileKeepingFinalDeadline() {
        val tinyInterval = Alarms(
            alarmId = "cap-1",
            title = "Long Span",
            currentGroupId = "grp-4",
            intervalInMillis = 60_000L,
            startTimeInMillis = 100_000L,
            endTimeInMillis = 100_000L + (60_000L * 500)
        )
        val slots = AlertSchedulePlanner.computeSlots(tinyInterval, nowMillis = 50_000L, maxSlotsPerAlarm = 20)
        assertEquals(20, slots.size)
        assertEquals(tinyInterval.endTimeInMillis, slots.last().triggerAtMillis)
    }
}

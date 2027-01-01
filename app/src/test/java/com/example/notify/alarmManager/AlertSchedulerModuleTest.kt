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

    @Test
    fun longRepeatingTask_keepsAlertingUntilDeadline_withAppClosed() {
        val phone = FakePhone()
        val task = repeatingTask("long-1", firstAlertAt = 10_000L, repeats = 200)
        phone.scheduler().syncAlarms(listOf(task), nowMillis = phone.now)

        val shown = phone.runUntilNoAlarmsLeft()

        val everyRepeatThenDeadline = (1..201).map { it * 10_000L }
        assertEquals(everyRepeatThenDeadline, shown.map { it.second })
    }

    @Test
    fun manyTasks_stayUnderAndroidAlarmLimit_andNoTaskLosesAnAlert() {
        val phone = FakePhone(alarmLimit = 500)
        val tasks = (1..150).map { i -> repeatingTask("task-$i", firstAlertAt = 10_000L + i, repeats = 60) }

        phone.scheduler().syncAlarms(tasks, nowMillis = phone.now)
        assertTrue(phone.activeTriggers.size <= 400)

        val shown = phone.runUntilNoAlarmsLeft()
        assertTrue(phone.mostAlarmsAtOnce <= 400)
        tasks.forEach { task ->
            assertEquals(61, shown.count { it.first == task.alarmId })
        }
    }

    @Test
    fun schedulingError_doesNotCrash_andOtherTasksStillGetAlerts() {
        val phone = FakePhone(failFor = "bad-1")
        val bad = repeatingTask("bad-1", firstAlertAt = 10_000L, repeats = 2)
        val good = repeatingTask("good-1", firstAlertAt = 20_000L, repeats = 2)

        phone.scheduler().syncAlarms(listOf(bad, good), nowMillis = phone.now)
        phone.scheduler().schedule(bad)

        assertEquals(setOf("good-1"), phone.activeTriggers.values.map { it.alarmId }.toSet())
        assertEquals(phone.activeTriggers.keys, phone.store.readSlots().map { it.requestCode }.toSet())
    }

    @Test
    fun refill_keepsAnotherTasksAlertThatIsDueButDelayed() {
        val phone = FakePhone()
        val first = repeatingTask("first", firstAlertAt = 10_000L, repeats = 5)
        val delayed = repeatingTask("delayed", firstAlertAt = 10_000L, repeats = 5)
        phone.scheduler().syncAlarms(listOf(first, delayed), nowMillis = phone.now)

        // Battery saving holds both alerts, then Android delivers "first" a little late.
        phone.now = 10_500L
        phone.deliver(phone.activeTriggers.values.first { it.alarmId == "first" })

        assertTrue(phone.activeTriggers.values.any { it.alarmId == "delayed" && it.triggerAtMillis == 10_000L })
        assertTrue(phone.activeTriggers.values.any { it.alarmId == "first" && it.triggerAtMillis == 20_000L })
    }

    @Test
    fun completedAndDeletedTasks_staySilent_evenAfterARefill() {
        val phone = FakePhone()
        val active = repeatingTask("active", firstAlertAt = 10_000L, repeats = 20)
        val completed = repeatingTask("completed", firstAlertAt = 10_001L, repeats = 20)
        val deleted = repeatingTask("deleted", firstAlertAt = 10_002L, repeats = 20)
        phone.scheduler().syncAlarms(listOf(active, completed, deleted), nowMillis = phone.now)
        val alreadyOnTheWay = phone.activeTriggers.values.filter { it.alarmId != "active" }

        val completedCopy = completed.copy(status = TaskStatus.COMPLETED.name)
        phone.scheduler().syncAlarms(listOf(active, completedCopy, deleted), nowMillis = phone.now)
        phone.scheduler().cancelByAlarmId("deleted")

        // Android may already have sent an alert when the user completes or deletes the task.
        phone.now = 10_500L
        alreadyOnTheWay.forEach { phone.deliver(it) }
        val shown = phone.shown + phone.runUntilNoAlarmsLeft()

        assertEquals(setOf("active"), shown.map { it.first }.toSet())
    }

    private fun repeatingTask(id: String, firstAlertAt: Long, repeats: Int) = Alarms(
        alarmId = id,
        title = id,
        currentGroupId = "grp-1",
        intervalInMillis = 10_000L,
        startTimeInMillis = firstAlertAt,
        endTimeInMillis = firstAlertAt + (repeats * 10_000L)
    )
}

/**
 * Stands in for Android's alarm list. Every call to [scheduler] builds a new one from the saved copy,
 * the same as when Android wakes the closed app for an alert.
 */
private class FakePhone(
    private val alarmLimit: Int = Int.MAX_VALUE,
    private val failFor: String? = null
) : AlarmTriggerGateway {
    val store = InMemoryAlertRegistryStore()
    val activeTriggers = linkedMapOf<Int, AlertTriggerSlot>()
    val shown = mutableListOf<Pair<String, Long>>()
    var mostAlarmsAtOnce = 0
    var now = 1_000L

    fun scheduler() = DefaultAlarmScheduler(this, store) { now }

    override fun registerTrigger(slot: AlertTriggerSlot) {
        if (slot.alarmId == failFor) throw SecurityException("Not allowed to set this alarm")
        if (activeTriggers.size >= alarmLimit) {
            throw IllegalStateException("Maximum limit of concurrent alarms $alarmLimit reached")
        }
        activeTriggers[slot.requestCode] = slot
        mostAlarmsAtOnce = maxOf(mostAlarmsAtOnce, activeTriggers.size)
    }

    override fun cancelTrigger(requestCode: Int) {
        activeTriggers.remove(requestCode)
    }

    fun deliver(slot: AlertTriggerSlot) {
        activeTriggers.remove(slot.requestCode)
        scheduler().onAlertFired(slot.alarmId) { shown += slot.alarmId to slot.triggerAtMillis }
    }

    fun runUntilNoAlarmsLeft(): List<Pair<String, Long>> {
        while (activeTriggers.isNotEmpty()) {
            val next = activeTriggers.values.minByOrNull { it.triggerAtMillis } ?: break
            now = maxOf(now, next.triggerAtMillis)
            deliver(next)
        }
        return shown
    }
}

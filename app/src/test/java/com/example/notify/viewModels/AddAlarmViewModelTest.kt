package com.example.notify.viewModels

import com.example.notify.alarmManager.AlarmTriggerGateway
import com.example.notify.alarmManager.AlertTriggerSlot
import com.example.notify.alarmManager.DefaultAlarmScheduler
import com.example.notify.alarmManager.InMemoryAlertRegistryStore
import com.example.notify.data.Alarms
import com.example.notify.repositories.AlarmRepository
import java.lang.reflect.Proxy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddAlarmViewModelTest {

    private val hour = 3_600_000L
    private val savedTasks = mutableListOf<Alarms>()
    private val alertsSet = mutableListOf<AlertTriggerSlot>()
    private val errors = mutableListOf<String>()
    private var succeeded = false

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun saveAlarm_blocksPassedDeadline_withoutSavingOrSettingAlerts() {
        createTask(startsIn = -2 * hour, endsIn = -1 * hour)

        assertEquals(1, errors.size)
        assertFalse(succeeded)
        assertTrue(savedTasks.isEmpty())
        assertTrue(alertsSet.isEmpty())
    }

    @Test
    fun saveAlarm_allowsPassedStart_whenDeadlineIsStillAhead() {
        createTask(startsIn = -1 * hour, endsIn = 2 * hour)

        assertTrue(errors.isEmpty())
        assertTrue(succeeded)
        assertEquals(listOf("task-1"), savedTasks.map { it.alarmId })
        assertTrue(alertsSet.isNotEmpty())
    }

    private fun createTask(startsIn: Long, endsIn: Long) {
        val now = System.currentTimeMillis()
        val task = Alarms(
            alarmId = "task-1",
            title = "Study Block",
            startTimeInMillis = now + startsIn,
            endTimeInMillis = now + endsIn,
            isPersonal = true
        )
        val gateway = object : AlarmTriggerGateway {
            override fun registerTrigger(slot: AlertTriggerSlot) {
                alertsSet += slot
            }

            override fun cancelTrigger(requestCode: Int) = Unit
        }
        AddAlarmViewModel(recordingRepository(), DefaultAlarmScheduler(gateway, InMemoryAlertRegistryStore()))
            .saveAlarm(task, selectedGroup = null, onSuccess = { succeeded = true }, onError = { errors += it })
    }

    // Stands in for Firebase: it only records what would have been saved.
    private fun recordingRepository(): AlarmRepository = Proxy.newProxyInstance(
        AlarmRepository::class.java.classLoader,
        arrayOf(AlarmRepository::class.java)
    ) { _, method, args ->
        check(method.name == "saveAlarm") { "Unexpected call: ${method.name}" }
        savedTasks += args[0] as Alarms
        Unit
    } as AlarmRepository
}

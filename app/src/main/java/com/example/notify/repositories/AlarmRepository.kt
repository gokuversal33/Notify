package com.example.notify.repositories

import com.example.notify.data.Alarms
import com.example.notify.domain.GroupMemberRole
import com.example.notify.domain.TaskHistoryEntry
import com.example.notify.domain.TaskStatus
import com.example.notify.uiState.GroupsResult
import kotlinx.coroutines.flow.Flow

interface AlarmRepository {
    suspend fun getGroupsForUser(): GroupsResult
    suspend fun getGroupMembers(groupId: String): List<String>
    suspend fun saveAlarm(alarms: Alarms, selectedGroupId: String?)
    suspend fun getAlarmsForUser(): List<Alarms>
    suspend fun getPersonalAlarmsForUser(): List<Alarms>
    fun observeAlarmsForUser(): Flow<List<Alarms>>
    fun observePersonalAlarmsForUser(): Flow<List<Alarms>>
    fun observeAlarmById(currentGroupId: String, alarmId: String): Flow<Alarms?>
    fun observeAlarmHistory(currentGroupId: String, alarmId: String): Flow<List<TaskHistoryEntry>>
    suspend fun updateStatusAndRemark(
        currentGroupId: String,
        alarmId: String,
        newStatus: TaskStatus,
        remark: String
    )
    suspend fun updateAlarmInterval(
        currentGroupId: String,
        alarmId: String,
        days: Int,
        hours: Int,
        minutes: Int
    )
    suspend fun deleteAlarm(alarmId: String, groupId: String)
    suspend fun getAlarmById(currentGroupId: String, alarmId: String): Alarms?
    suspend fun isUserAdmin(currentGroupId: String): Boolean
    suspend fun getUserRoleInGroup(currentGroupId: String): GroupMemberRole
}

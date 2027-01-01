package com.example.notify.viewModels

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.notify.alarmManager.AlarmScheduler
import com.example.notify.data.Alarms
import com.example.notify.domain.GroupMemberRole
import com.example.notify.domain.TaskHistoryEntry
import com.example.notify.domain.TaskStatus
import com.example.notify.repositories.AlarmRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AlarmInfoViewModel @Inject constructor(
    private val alarmRepository: AlarmRepository,
    private val alarmScheduler: AlarmScheduler
) : ViewModel() {
    private val _alarm = MutableLiveData<Alarms?>()
    val alarm: LiveData<Alarms?> = _alarm

    private val _isAdmin = MutableLiveData(false)
    val isAdmin: LiveData<Boolean> = _isAdmin

    private val _userRole = MutableLiveData(GroupMemberRole.MEMBER)
    val userRole: LiveData<GroupMemberRole> = _userRole

    private val _history = MutableLiveData<List<TaskHistoryEntry>>(emptyList())
    val history: LiveData<List<TaskHistoryEntry>> = _history

    private val _feedback = MutableLiveData<String?>()
    val feedback: LiveData<String?> = _feedback

    private var alarmJob: Job? = null
    private var historyJob: Job? = null

    fun clearFeedback() {
        _feedback.value = null
    }

    fun getAlarmById(currentGroupId: String, alarmId: String) {
        alarmJob?.cancel()
        historyJob?.cancel()

        viewModelScope.launch {
            val role = alarmRepository.getUserRoleInGroup(currentGroupId)
            _userRole.value = role
            _isAdmin.value = role.canManageReminders
        }

        alarmJob = viewModelScope.launch {
            alarmRepository.observeAlarmById(currentGroupId, alarmId).collect { loaded ->
                _alarm.value = loaded
                if (loaded != null) {
                    if (loaded.taskStatus == TaskStatus.COMPLETED) {
                        alarmScheduler.cancelByAlarmId(loaded.alarmId)
                    } else {
                        alarmScheduler.schedule(loaded)
                    }
                }
            }
        }

        historyJob = viewModelScope.launch {
            alarmRepository.observeAlarmHistory(currentGroupId, alarmId).collect { logs ->
                _history.value = logs
            }
        }
    }

    fun updateStatusAndRemark(
        currentGroupId: String,
        alarmId: String,
        newStatus: TaskStatus,
        remark: String
    ) {
        viewModelScope.launch {
            runCatching {
                alarmRepository.updateStatusAndRemark(currentGroupId, alarmId, newStatus, remark)
            }.onSuccess {
                if (newStatus == TaskStatus.COMPLETED) {
                    alarmScheduler.cancelByAlarmId(alarmId)
                }
                _feedback.value = "Updated status to ${newStatus.label}."
            }.onFailure { err ->
                _feedback.value = err.message ?: "Failed to update status."
            }
        }
    }

    fun saveInterval(
        currentGroupId: String,
        alarmId: String,
        days: Int,
        hours: Int,
        minutes: Int
    ) {
        viewModelScope.launch {
            runCatching {
                alarmRepository.updateAlarmInterval(currentGroupId, alarmId, days, hours, minutes)
            }.onSuccess {
                _feedback.value = "Alert repeat interval saved."
            }.onFailure { err ->
                _feedback.value = err.message ?: "Could not save interval."
            }
        }
    }

    fun deleteAlarm(alarmId: String, groupId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                alarmScheduler.cancelByAlarmId(alarmId)
                alarmRepository.deleteAlarm(alarmId, groupId)
            }.onSuccess {
                onDeleted()
            }.onFailure { err ->
                _feedback.value = err.message ?: "Could not delete reminder."
            }
        }
    }
}

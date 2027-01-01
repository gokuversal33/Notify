package com.example.notify.viewModels

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.notify.alarmManager.AlarmScheduler
import com.example.notify.data.AlarmGroup
import com.example.notify.data.Alarms
import com.example.notify.domain.ReminderLifecycleRulesEngine
import com.example.notify.repositories.AlarmRepository
import com.example.notify.uiState.GroupsResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class AddAlarmViewModel @Inject constructor(
    private val alarmRepository: AlarmRepository,
    private val alarmScheduler: AlarmScheduler
) : ViewModel() {

    private val _groupsResult = MutableLiveData<GroupsResult>()
    val groupsResult: LiveData<GroupsResult> get() = _groupsResult

    private val _groupMembers = MutableLiveData<List<String>>(emptyList())
    val groupMembers: LiveData<List<String>> get() = _groupMembers

    fun fetchGroupsForUser() {
        viewModelScope.launch {
            _groupsResult.value = GroupsResult.Loading
            val result = withContext(Dispatchers.IO) {
                alarmRepository.getGroupsForUser()
            }
            _groupsResult.value = result
        }
    }

    fun loadMembersForGroup(groupId: String) {
        viewModelScope.launch {
            _groupMembers.value = if (groupId.isBlank()) {
                emptyList()
            } else {
                alarmRepository.getGroupMembers(groupId)
            }
        }
    }

    fun saveAlarm(
        alarms: Alarms,
        selectedGroup: AlarmGroup?,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val deadlineError = ReminderLifecycleRulesEngine.validateNewDeadline(
            endTimeInMillis = alarms.endTimeInMillis,
            nowMillis = System.currentTimeMillis()
        )
        if (deadlineError != null) {
            onError(deadlineError)
            return
        }
        viewModelScope.launch {
            try {
                val targetGroupId = if (alarms.isPersonal) "personal" else selectedGroup?.id
                alarmRepository.saveAlarm(alarms, targetGroupId)
                alarmScheduler.schedule(alarms.copy(currentGroupId = targetGroupId.orEmpty()))
                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Could not save reminder.")
            }
        }
    }
}

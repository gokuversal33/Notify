package com.example.notify.viewModels

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.notify.alarmManager.AlarmScheduler
import com.example.notify.data.Alarms
import com.example.notify.repositories.AlarmRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val alarmRepository: AlarmRepository,
    private val alarmScheduler: AlarmScheduler
) : ViewModel() {

    private val _alarms = MutableLiveData<List<Alarms>>(emptyList())
    val alarms: LiveData<List<Alarms>> = _alarms

    private val _personalAlarms = MutableLiveData<List<Alarms>>(emptyList())
    val personalAlarms: LiveData<List<Alarms>> = _personalAlarms

    init {
        observeAllStreams()
    }

    private fun observeAllStreams() {
        viewModelScope.launch {
            combine(
                alarmRepository.observeAlarmsForUser(),
                alarmRepository.observePersonalAlarmsForUser()
            ) { groupList, personalList ->
                groupList to personalList
            }.collect { (groupList, personalList) ->
                _alarms.value = groupList
                _personalAlarms.value = personalList
                alarmScheduler.syncAlarms(groupList + personalList)
            }
        }
    }

    fun fetchAlarms() {
        viewModelScope.launch {
            runCatching {
                val groupList = alarmRepository.getAlarmsForUser()
                val personalList = alarmRepository.getPersonalAlarmsForUser()
                _alarms.value = groupList
                _personalAlarms.value = personalList
                alarmScheduler.syncAlarms(groupList + personalList)
            }
        }
    }
}

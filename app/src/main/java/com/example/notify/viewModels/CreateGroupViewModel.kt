package com.example.notify.viewModels

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.notify.data.Groups
import com.example.notify.repositories.GroupRepository
import com.example.notify.uiState.GroupCreateState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CreateGroupViewModel @Inject constructor(
    private val groupRepository: GroupRepository
) : ViewModel() {

    private val _createGroupState = MutableStateFlow<GroupCreateState?>(null)
    val createGroupState: StateFlow<GroupCreateState?> = _createGroupState

    fun createGroup(groupName: String, description: String = "") {
        viewModelScope.launch {
            _createGroupState.value = GroupCreateState.Loading
            try {
                val groupId = groupRepository.createGroup(groupName, description)
                _createGroupState.value = GroupCreateState.Success(groupId)
            } catch (e: Exception) {
                _createGroupState.value = GroupCreateState.Error(e.message ?: "Failed to create group.")
            }
        }
    }

    private val _groupsLiveData = MutableLiveData<List<Groups>>()
    val groupsLiveData: LiveData<List<Groups>> get() = _groupsLiveData

    fun getGroupsForCurrentUser() {
        viewModelScope.launch {
            runCatching { groupRepository.getGroupsForCurrentUser() }
                .onSuccess { _groupsLiveData.value = it }
        }
    }
}

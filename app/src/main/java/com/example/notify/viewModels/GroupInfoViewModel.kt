package com.example.notify.viewModels

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.example.notify.data.Groups
import com.example.notify.navigation.Screens
import com.example.notify.repositories.AuthRepository
import com.example.notify.repositories.GroupRepository
import com.example.notify.uiState.LeaveGroupState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class GroupInfoViewModel @Inject constructor(
    private val groupRepository: GroupRepository,
    private val authRepository: AuthRepository
) : ViewModel() {
    private val _groupDetails = MutableLiveData<Groups?>()
    val groupDetails: LiveData<Groups?> get() = _groupDetails

    private val _leaveGroupState = MutableLiveData<LeaveGroupState>(LeaveGroupState.Idle)
    val leaveGroupState: LiveData<LeaveGroupState> get() = _leaveGroupState

    private val _feedbackMessage = MutableLiveData<String?>()
    val feedbackMessage: LiveData<String?> get() = _feedbackMessage

    private val _lostAccess = MutableLiveData(false)
    val lostAccess: LiveData<Boolean> get() = _lostAccess

    private var observeJob: Job? = null
    private var wasMember = false

    // Leaving or deleting already opens the Groups screen, so it must not count as being removed.
    private var exitingByChoice = false

    fun currentUserEmail(): String? = authRepository.currentUserEmail()

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun getGroupDetails(groupId: String) {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            groupRepository.observeGroupDetails(groupId).collect { group ->
                val email = currentUserEmail()
                if (group != null && group.hasMember(email)) {
                    wasMember = true
                } else if (wasMember && !exitingByChoice && email != null) {
                    _lostAccess.value = true
                }
                _groupDetails.value = group
            }
        }
    }

    fun leaveGroup(groupId: String, navController: NavController) {
        exitingByChoice = true
        _leaveGroupState.value = LeaveGroupState.Loading
        viewModelScope.launch {
            try {
                groupRepository.leaveGroup(groupId)
                navController.navigate(Screens.ScreenGroupRoute.route) {
                    popUpTo(Screens.ScreenGroupRoute.route) { inclusive = true }
                }
            } catch (e: Exception) {
                exitingByChoice = false
                _feedbackMessage.value = e.message ?: "Failed to leave group."
            } finally {
                _leaveGroupState.value = LeaveGroupState.Idle
            }
        }
    }

    fun toggleAdminRole(groupId: String, targetEmail: String, makeAdmin: Boolean) {
        viewModelScope.launch {
            runCatching { groupRepository.setMemberAdminRole(groupId, targetEmail, makeAdmin) }
                .onSuccess {
                    _feedbackMessage.value = if (makeAdmin) {
                        "$targetEmail promoted to Admin."
                    } else {
                        "$targetEmail changed to Member."
                    }
                }
                .onFailure { _feedbackMessage.value = it.message ?: "Could not update role." }
        }
    }

    fun removeMember(groupId: String, targetEmail: String) {
        viewModelScope.launch {
            runCatching { groupRepository.removeMember(groupId, targetEmail) }
                .onSuccess { _feedbackMessage.value = "Removed $targetEmail from group." }
                .onFailure { _feedbackMessage.value = it.message ?: "Could not remove member." }
        }
    }

    fun updateGroupInfo(groupId: String, newName: String, newDescription: String) {
        viewModelScope.launch {
            runCatching { groupRepository.updateGroupInfo(groupId, newName, newDescription) }
                .onSuccess { _feedbackMessage.value = "Group details updated." }
                .onFailure { _feedbackMessage.value = it.message ?: "Could not update group." }
        }
    }

    fun deleteGroup(groupId: String, navController: NavController) {
        exitingByChoice = true
        _leaveGroupState.value = LeaveGroupState.Loading
        viewModelScope.launch {
            try {
                groupRepository.deleteGroup(groupId)
                navController.navigate(Screens.ScreenGroupRoute.route) {
                    popUpTo(Screens.ScreenGroupRoute.route) { inclusive = true }
                }
            } catch (e: Exception) {
                exitingByChoice = false
                _feedbackMessage.value = e.message ?: "Failed to delete group."
            } finally {
                _leaveGroupState.value = LeaveGroupState.Idle
            }
        }
    }
}

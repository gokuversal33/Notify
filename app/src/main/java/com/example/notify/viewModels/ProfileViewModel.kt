package com.example.notify.viewModels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.notify.alarmManager.AlarmScheduler
import com.example.notify.data.Resource
import com.example.notify.repositories.AuthRepository
import com.example.notify.sharedPrefManager.SharedPreferencesManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val sharedPreferencesManager: SharedPreferencesManager,
    private val authRepository: AuthRepository,
    private val alarmScheduler: AlarmScheduler
) : ViewModel() {

    fun currentEmail(): String = authRepository.currentUserEmail() ?: "Not signed in"

    fun currentName(): String = authRepository.currentDisplayName() ?: "Guest"

    fun updateDisplayName(newName: String, onDone: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            authRepository.updateDisplayName(newName).collect { res ->
                when (res) {
                    is Resource.Loading -> Unit
                    is Resource.Success -> onDone(true, "Profile name updated.")
                    is Resource.Error -> onDone(false, res.message ?: "Could not update profile.")
                }
            }
        }
    }

    fun logoutUser(onComplete: () -> Unit, onError: (String) -> Unit) {
        runCatching {
            alarmScheduler.cancelAll()
            authRepository.signOut()
            sharedPreferencesManager.clearUserData()
        }.onSuccess {
            onComplete()
        }.onFailure { err ->
            onError(err.message ?: "Failed to sign out.")
        }
    }
}

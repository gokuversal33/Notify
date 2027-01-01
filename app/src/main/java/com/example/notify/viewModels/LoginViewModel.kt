package com.example.notify.viewModels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.notify.data.Resource
import com.example.notify.repositories.AuthRepository
import com.example.notify.sharedPrefManager.SharedPreferencesManager
import com.example.notify.uiState.LogInState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val repository: AuthRepository,
    val sharedPreferencesManager: SharedPreferencesManager
) : ViewModel() {
    private val _loginState = Channel<LogInState>(Channel.BUFFERED)
    val loginState = _loginState.receiveAsFlow()

    fun hasActiveSession(): Boolean {
        return sharedPreferencesManager.isLoggedIn() && repository.currentUserEmail() != null
    }

    fun loginUser(email: String, password: String) = viewModelScope.launch {
        repository.loginUser(email, password).collect { result ->
            when (result) {
                is Resource.Loading -> _loginState.send(LogInState(isLoading = true))
                is Resource.Success -> {
                    sharedPreferencesManager.setLoggedIn(true)
                    _loginState.send(LogInState(isSuccess = "Log In Success", isLoggedIn = true))
                }
                is Resource.Error -> _loginState.send(LogInState(isError = result.message))
            }
        }
    }

    fun sendPasswordReset(email: String, onResult: (Boolean, String) -> Unit) = viewModelScope.launch {
        repository.sendPasswordReset(email).collect { result ->
            when (result) {
                is Resource.Loading -> Unit
                is Resource.Success -> onResult(true, "Password reset link sent to ${email.trim()}")
                is Resource.Error -> onResult(false, result.message ?: "Failed to send reset link.")
            }
        }
    }
}

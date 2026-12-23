package com.example.notify.viewModels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.notify.data.Resource
import com.example.notify.domain.AuthInputValidator
import com.example.notify.repositories.AuthRepository
import com.example.notify.uiState.LogInState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SignupViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {
    private val _signupState = Channel<LogInState>(Channel.BUFFERED)
    val signupState = _signupState.receiveAsFlow()

    fun signupUser(
        email: String,
        password: String,
        username: String,
        confirmPassword: String = password
    ) = viewModelScope.launch {
        val validationError = AuthInputValidator.validateSignup(
            username = username,
            email = email,
            password = password,
            confirmPassword = confirmPassword
        )
        if (validationError != null) {
            _signupState.send(LogInState(isError = validationError))
            return@launch
        }

        authRepository.signupUser(username, email, password).collect { result ->
            when (result) {
                is Resource.Loading -> _signupState.send(LogInState(isLoading = true))
                is Resource.Success -> _signupState.send(LogInState(isSuccess = "Account created! Please log in."))
                is Resource.Error -> _signupState.send(LogInState(isError = result.message))
            }
        }
    }
}

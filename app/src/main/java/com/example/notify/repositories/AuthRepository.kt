package com.example.notify.repositories

import com.example.notify.data.Resource
import com.google.firebase.auth.AuthResult
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    fun loginUser(email: String, password: String): Flow<Resource<AuthResult>>
    fun signupUser(username: String, email: String, password: String): Flow<Resource<AuthResult>>
    fun sendPasswordReset(email: String): Flow<Resource<Unit>>
    fun currentUserEmail(): String?
    fun currentDisplayName(): String?
    fun updateDisplayName(newName: String): Flow<Resource<Unit>>
    fun signOut()
}

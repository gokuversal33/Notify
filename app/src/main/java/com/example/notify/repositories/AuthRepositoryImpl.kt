package com.example.notify.repositories

import com.example.notify.data.Resource
import com.example.notify.domain.AuthInputValidator
import com.example.notify.domain.FirestoreSchema
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class AuthRepositoryImpl @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : AuthRepository {

    override fun loginUser(email: String, password: String): Flow<Resource<AuthResult>> {
        return flow {
            val validationError = AuthInputValidator.validateLogin(email, password)
            if (validationError != null) {
                emit(Resource.Error(validationError))
                return@flow
            }
            emit(Resource.Loading())
            val result = firebaseAuth.signInWithEmailAndPassword(email.trim(), password).await()
            emit(Resource.Success(result))
        }.catch {
            emit(Resource.Error("Invalid email or password. Please check your credentials or connection."))
        }
    }

    override fun signupUser(
        username: String,
        email: String,
        password: String
    ): Flow<Resource<AuthResult>> {
        return flow {
            val cleanName = username.trim()
            val cleanEmail = email.trim()
            emit(Resource.Loading())
            val result = firebaseAuth.createUserWithEmailAndPassword(cleanEmail, password).await()
            val user = result.user
            if (user != null) {
                val profileReq = UserProfileChangeRequest.Builder()
                    .setDisplayName(cleanName)
                    .build()
                user.updateProfile(profileReq).await()
                val profileDoc = mapOf(
                    "uid" to user.uid,
                    "username" to cleanName,
                    "email" to cleanEmail
                )
                firestore.collection(FirestoreSchema.USERS)
                    .document(user.uid)
                    .set(profileDoc)
                    .await()
            }
            emit(Resource.Success(result))
        }.catch { e ->
            emit(Resource.Error(e.message ?: "Could not create account."))
        }
    }

    override fun sendPasswordReset(email: String): Flow<Resource<Unit>> {
        return flow {
            val validationError = AuthInputValidator.validateEmail(email)
            if (validationError != null) {
                emit(Resource.Error(validationError))
                return@flow
            }
            emit(Resource.Loading())
            firebaseAuth.sendPasswordResetEmail(email.trim()).await()
            emit(Resource.Success(Unit))
        }.catch { e ->
            emit(Resource.Error(e.message ?: "Unable to send password reset email."))
        }
    }

    override fun currentUserEmail(): String? = firebaseAuth.currentUser?.email

    override fun currentDisplayName(): String? {
        val user = firebaseAuth.currentUser ?: return null
        return user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
    }

    override fun updateDisplayName(newName: String): Flow<Resource<Unit>> {
        return flow {
            val clean = newName.trim()
            if (clean.length < 2 || clean.length > 80) {
                emit(Resource.Error("Display name must be 2 to 80 characters."))
                return@flow
            }
            val user = firebaseAuth.currentUser
            if (user == null) {
                emit(Resource.Error("User is not signed in."))
                return@flow
            }
            emit(Resource.Loading())
            val req = UserProfileChangeRequest.Builder().setDisplayName(clean).build()
            user.updateProfile(req).await()
            firestore.collection(FirestoreSchema.USERS)
                .document(user.uid)
                .set(
                    mapOf(
                        "uid" to user.uid,
                        "username" to clean,
                        "email" to (user.email ?: "")
                    )
                )
                .await()
            emit(Resource.Success(Unit))
        }.catch { e ->
            emit(Resource.Error(e.message ?: "Failed to update profile."))
        }
    }

    override fun signOut() {
        firebaseAuth.signOut()
    }
}

package com.anjali.hapticlang.data.cloud

import android.content.Context
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

data class AuthUser(
    val uid: String,
    val email: String
)

sealed interface AuthOpResult {
    data class Success(val user: AuthUser? = null, val message: String? = null) : AuthOpResult
    data class Error(val message: String) : AuthOpResult
}

/**
 * Optional email/password authentication backed by Firebase Auth.
 * Safe when Firebase is not configured (guest mode remains completely unaffected).
 */
class AuthRepository(context: Context) {

    private val auth: FirebaseAuth? = FirebaseBridge.getAuthOrNull(context.applicationContext)

    val isConfigured: Boolean get() = auth != null

    private val _currentUser = MutableStateFlow(auth?.currentUser?.toAuthUser())
    val currentUser: StateFlow<AuthUser?> = _currentUser.asStateFlow()

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        _currentUser.value = firebaseAuth.currentUser?.toAuthUser()
    }

    init {
        auth?.addAuthStateListener(authListener)
    }

    suspend fun signUp(email: String, password: String): AuthOpResult {
        val firebaseAuth = auth
            ?: return AuthOpResult.Error("Cloud sync isn't set up in this build.")
        return try {
            val result = firebaseAuth.createUserWithEmailAndPassword(email.trim(), password).await()
            val user = result.user?.toAuthUser()
            _currentUser.value = user
            AuthOpResult.Success(user = user)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            AuthOpResult.Error(mapException(t))
        }
    }

    suspend fun signIn(email: String, password: String): AuthOpResult {
        val firebaseAuth = auth
            ?: return AuthOpResult.Error("Cloud sync isn't set up in this build.")
        return try {
            val result = firebaseAuth.signInWithEmailAndPassword(email.trim(), password).await()
            val user = result.user?.toAuthUser()
            _currentUser.value = user
            AuthOpResult.Success(user = user)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            AuthOpResult.Error(mapException(t))
        }
    }

    suspend fun sendPasswordReset(email: String): AuthOpResult {
        val firebaseAuth = auth
            ?: return AuthOpResult.Error("Cloud sync isn't set up in this build.")
        return try {
            firebaseAuth.sendPasswordResetEmail(email.trim()).await()
            AuthOpResult.Success(message = "Password reset email sent to ${email.trim()}.")
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            AuthOpResult.Error(mapException(t))
        }
    }

    fun signOut() {
        runCatching { auth?.signOut() }
        _currentUser.value = null
    }

    private fun FirebaseUser.toAuthUser(): AuthUser = AuthUser(
        uid = uid,
        email = email.orEmpty()
    )

    private fun mapException(t: Throwable): String = when (t) {
        is FirebaseNetworkException -> AuthErrorMapper.mapAuthError(null, isNetworkError = true)
        is FirebaseAuthException -> AuthErrorMapper.mapAuthError(
            errorCode = t.errorCode,
            fallbackMessage = t.localizedMessage
        )
        else -> AuthErrorMapper.mapAuthError(null, fallbackMessage = t.localizedMessage)
    }
}

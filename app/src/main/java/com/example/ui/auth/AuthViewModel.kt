package com.example.ui.auth

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.firebase.Firebase
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await

private const val TAG = "AuthViewModel"

sealed interface AuthState {
    data object SignedOut : AuthState
    data class SignedIn(val userId: String, val email: String?, val displayName: String?) : AuthState
    data class Error(val message: String) : AuthState
}

class AuthViewModel : ViewModel() {
    private val authInstance = Firebase.auth

    private val _authState = MutableStateFlow<AuthState>(
        run {
            val currentUser = authInstance.currentUser
            if (currentUser != null) {
                AuthState.SignedIn(currentUser.uid, currentUser.email, currentUser.displayName)
            } else {
                AuthState.SignedOut
            }
        }
    )
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    fun signInWithGoogle(context: Context) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val clientIdRes = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
                val webClientId = if (clientIdRes != 0) context.getString(clientIdRes) else ""
                if (webClientId.isBlank()) {
                    _authState.value = AuthState.Error("Google oturum açma yapılandırması eksik. Firebase web client ID eklenmelidir.")
                    return@launch
                }
                val googleIdOption = GetSignInWithGoogleOption.Builder(webClientId)
                    .build()

                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()

                val credentialManager = CredentialManager.create(context)
                val result = credentialManager.getCredential(context, request)
                val credential = result.credential
                val googleIdTokenCredential = com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential: AuthCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)

                val authResult = authInstance.signInWithCredential(firebaseCredential).await()
                val user = authResult.user
                if (user != null) {
                    _authState.value = AuthState.SignedIn(user.uid, user.email, user.displayName)
                } else {
                    _authState.value = AuthState.Error("Sign in failed: user is null.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Sign-in cancelled by user", e)
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                _authState.value = AuthState.Error(e.localizedMessage ?: "Sign-In failed.")
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            withContext(NonCancellable) {
                authInstance.signOut()
                _authState.value = AuthState.SignedOut
            }
        }
    }
}

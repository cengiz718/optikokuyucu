package com.example.ui.auth

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LocalResultStore
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.ktx.auth
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private const val TAG = "AuthViewModel"
private const val LOCAL_USER_ID = "local-user"

sealed interface AuthState {
    data object SignedOut : AuthState
    data class SignedIn(val userId: String, val email: String?, val displayName: String?) : AuthState
    data class Error(val message: String) : AuthState
}

class AuthViewModel : ViewModel() {
    // Firebase may not be configured in a generated APK. Never let that crash app startup.
    private val authInstance: FirebaseAuth? = runCatching { Firebase.auth }
        .onFailure { Log.w(TAG, "Firebase Auth unavailable; starting in local mode.", it) }
        .getOrNull()

    private val _authState = MutableStateFlow<AuthState>(
        authInstance?.currentUser?.let {
            AuthState.SignedIn(it.uid, it.email, it.displayName)
        } ?: if (authInstance == null) {
            AuthState.SignedIn(LOCAL_USER_ID, null, "Yerel Kullanıcı")
        } else {
            AuthState.SignedOut
        }
    )
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    fun signInWithGoogle(context: Context) {
        val auth = authInstance
        if (auth == null) {
            _authState.value = AuthState.SignedIn(LOCAL_USER_ID, null, "Yerel Kullanıcı")
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val clientIdRes = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
                val webClientId = if (clientIdRes != 0) context.getString(clientIdRes) else ""
                if (webClientId.isBlank()) {
                    _authState.value = AuthState.Error("Google girişi yapılandırılmamış. Yerel kullanım devam edebilir.")
                    return@launch
                }
                val googleIdOption = GetSignInWithGoogleOption.Builder(webClientId).build()
                val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
                val credentialManager = CredentialManager.create(context)
                val result = credentialManager.getCredential(context, request)
                val credential = result.credential
                val googleIdTokenCredential =
                    com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential: AuthCredential =
                    GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCredential).await()
                val user = authResult.user
                _authState.value = if (user != null) {
                    AuthState.SignedIn(user.uid, user.email, user.displayName)
                } else {
                    AuthState.Error("Oturum açılamadı: kullanıcı bilgisi alınamadı.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Sign-in cancelled by user", e)
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                _authState.value = AuthState.Error(e.localizedMessage ?: "Google girişi başarısız.")
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun signOut() {
        authInstance?.signOut()
        _authState.value = if (authInstance == null) {
            AuthState.SignedIn(LOCAL_USER_ID, null, "Yerel Kullanıcı")
        } else {
            AuthState.SignedOut
        }
    }
}

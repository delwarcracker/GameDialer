package com.gamedialer.app.auth

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.gamedialer.app.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.tasks.await

sealed class DialerAuthResult {
    data class Success(val user: FirebaseUser) : DialerAuthResult()
    data class Error(val message: String) : DialerAuthResult()
    data object Cancelled : DialerAuthResult()
}

class FirebaseAuthManager(private val context: Context) {

    private val credentialManager = CredentialManager.create(context)
    private val firebaseAuth = Firebase.auth

    companion object {
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

        fun isValidEmail(email: String): Boolean = EMAIL_REGEX.matches(email.trim())
    }

    fun currentUser(): FirebaseUser? = firebaseAuth.currentUser

    suspend fun signInWithEmail(email: String, password: String): DialerAuthResult {
        val cleanEmail = email.trim()
        if (!isValidEmail(cleanEmail) || password.isBlank()) {
            return DialerAuthResult.Error("Please enter a valid email address and password.")
        }
        return try {
            val res = firebaseAuth.signInWithEmailAndPassword(cleanEmail, password).await()
            val user = res.user
            if (user != null) {
                DialerAuthResult.Success(user)
            } else {
                DialerAuthResult.Error("Sign-in succeeded but user profile is empty.")
            }
        } catch (e: Exception) {
            DialerAuthResult.Error(e.localizedMessage ?: "Email sign-in failed.")
        }
    }

    suspend fun signUpWithEmail(name: String, email: String, password: String): DialerAuthResult {
        val cleanEmail = email.trim()
        val cleanName = name.trim()
        if (!isValidEmail(cleanEmail) || password.length < 8) {
            return DialerAuthResult.Error("Enter a valid email and strong password (8+ chars).")
        }
        return try {
            val res = firebaseAuth.createUserWithEmailAndPassword(cleanEmail, password).await()
            val user = res.user
            if (user != null) {
                if (cleanName.isNotBlank()) {
                    runCatching {
                        val profile = UserProfileChangeRequest.Builder()
                            .setDisplayName(cleanName)
                            .build()
                        user.updateProfile(profile).await()
                    }
                }
                DialerAuthResult.Success(user)
            } else {
                DialerAuthResult.Error("Sign-up succeeded but user profile is empty.")
            }
        } catch (e: Exception) {
            DialerAuthResult.Error(e.localizedMessage ?: "Account creation failed.")
        }
    }

    suspend fun signInWithGoogle(): DialerAuthResult {
        val serverClientId = context.getString(R.string.default_web_client_id)
        return try {
            val response = try {
                val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(serverClientId)
                    .build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(signInWithGoogleOption)
                    .build()
                credentialManager.getCredential(context = context, request = request)
            } catch (_: NoCredentialException) {
                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(serverClientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()
                credentialManager.getCredential(context = context, request = fallbackRequest)
            }
            handleGoogleCredential(response)
        } catch (_: GetCredentialCancellationException) {
            DialerAuthResult.Cancelled
        } catch (_: NoCredentialException) {
            DialerAuthResult.Error("No Google account found on device. Add a Google account in device Settings or use Email Sign-In.")
        } catch (e: Exception) {
            DialerAuthResult.Error(e.localizedMessage ?: "Google sign-in failed.")
        }
    }

    private suspend fun handleGoogleCredential(response: GetCredentialResponse): DialerAuthResult {
        val credential = response.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(
                googleIdTokenCredential.idToken,
                null
            )
            val authResult = firebaseAuth.signInWithCredential(firebaseCredential).await()
            val user = authResult.user
            return if (user != null) {
                DialerAuthResult.Success(user)
            } else {
                DialerAuthResult.Error("Firebase sign-in returned an empty user.")
            }
        }
        return DialerAuthResult.Error("Unsupported credential type received.")
    }

    suspend fun signOut() {
        firebaseAuth.signOut()
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {
        }
    }
}

package com.abusaeed.rytmo.ui

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.CancellationException

sealed interface SignIn {
    data class Done(val name: String, val email: String) : SignIn
    data class Failed(val reason: String) : SignIn
}

/**
 * Asks Google Play services who the user is. Only the name and email are used, on this phone;
 * the token is thrown away, and nothing is unlocked by it.
 */
suspend fun googleSignIn(activity: Context, clientId: String): SignIn = try {
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(GetSignInWithGoogleOption.Builder(clientId).build())
        .build()
    val credential = CredentialManager.create(activity).getCredential(activity, request).credential
    if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val google = GoogleIdTokenCredential.createFrom(credential.data)
        SignIn.Done(google.displayName.orEmpty(), google.id)
    } else {
        SignIn.Failed("unexpected answer")
    }
} catch (e: CancellationException) {
    throw e
} catch (e: GetCredentialException) {
    // Google's own message says what is wrong, for example a setup mistake.
    SignIn.Failed(e.errorMessage?.toString() ?: e.javaClass.simpleName)
} catch (e: Exception) {
    Log.w("Rytmo", "Sign-in failed: ${e.javaClass.simpleName}")
    SignIn.Failed(e.javaClass.simpleName)
}

/** Makes the next sign-in ask which account again. */
suspend fun googleSignOut(context: Context) {
    try {
        CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("Rytmo", "Sign-out failed: ${e.javaClass.simpleName}")
    }
}

package com.example.firebase

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest

private const val AUTH_TAG = "Auth"

fun isFirebaseConfigured(context: Context): Boolean =
    runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

fun resolveDefaultWebClientId(context: Context): String? {
    val resId = context.resources.getIdentifier(
        "default_web_client_id",
        "string",
        context.packageName
    )
    if (resId == 0) return null
    return runCatching { context.getString(resId) }.getOrNull()?.takeIf { it.isNotBlank() }
}

@Suppress("DEPRECATION")
fun getCurrentApkSha1(context: Context): String? = runCatching {
    val pm = context.packageManager
    val sigBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        val signingInfo = info.signingInfo ?: return@runCatching null
        val signers = if (signingInfo.hasMultipleSigners()) {
            signingInfo.apkContentsSigners
        } else {
            signingInfo.signingCertificateHistory
        }
        signers?.firstOrNull()?.toByteArray()
    } else {
        val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
        info.signatures?.firstOrNull()?.toByteArray()
    } ?: return@runCatching null

    val digest = MessageDigest.getInstance("SHA-1").digest(sigBytes)
    digest.joinToString(":") { byte -> "%02X".format(byte) }
}.getOrNull()

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun formatCredentialError(
    context: Context,
    e: Exception
): String {
    val sha1 = getCurrentApkSha1(context)
    val raw = e.localizedMessage?.trim().orEmpty()
    val rawLower = raw.lowercase()
    val looksLikeConfigIssue = rawLower.contains("28444") ||
        rawLower.contains("developer") ||
        rawLower.contains("reauth") ||
        rawLower.contains("signature") ||
        rawLower.contains("sha") ||
        rawLower.contains("config") ||
        rawLower.contains("mismatch") ||
        rawLower.contains("10")

    return when (e) {
        is FirebaseNetworkException ->
            "Internet aloqasi bilan muammo. Tarmoqni tekshirib qayta urinib ko'ring."
        is FirebaseAuthException ->
            when (e.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" ->
                    "Firebase Console'da Google Sign-In yoqilmagan (ERROR_OPERATION_NOT_ALLOWED)."
                "ERROR_INVALID_CREDENTIAL", "ERROR_INVALID_ID_TOKEN" ->
                    "Google tokeni qabul qilinmadi (${e.errorCode}): $raw"
                else -> "Firebase xatosi (${e.errorCode}): $raw"
            }
        is NoCredentialException ->
            "Google hisob topilmadi yoki SHA-1 mos kelmayapti.\n$raw" +
                (sha1?.let { "\nSHA-1: $it" } ?: "")
        is GetCredentialException ->
            if (looksLikeConfigIssue) {
                "Google Sign-In sozlamasi xatosi (SHA-1 mos kelmasligi mumkin):\n$raw" +
                    (sha1?.let { "\nSHA-1: $it" } ?: "")
            } else {
                "Kirish xatosi (${e.javaClass.simpleName}): ${raw.ifBlank { e.type }}" +
                    (sha1?.let { "\nSHA-1: $it" } ?: "")
            }
        else ->
            "Google bilan kirishda xatolik (${e.javaClass.simpleName}): ${raw.ifBlank { "Noma'lum xato" }}" +
                if (looksLikeConfigIssue && sha1 != null) "\nSHA-1: $sha1" else ""
    }
}

private fun isLikelyConfigCancellation(e: GetCredentialCancellationException): Boolean {
    val raw = e.message?.trim().orEmpty().lowercase()
    return raw.contains("28444") ||
        raw.contains("developer") ||
        raw.contains("reauth") ||
        raw.contains("signature") ||
        raw.contains("sha") ||
        raw.contains("config") ||
        raw.contains("mismatch") ||
        raw.contains("cannot find") ||
        raw.contains("error") ||
        raw.contains("10")
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
): Job? {
    if (!isFirebaseConfigured(context)) {
        onUnauthenticated()
        return null
    }
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return null
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return null
    }
    val clientId = resolveDefaultWebClientId(context) ?: run {
        onUnauthenticated()
        return null
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    return scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    if (!isFirebaseConfigured(context)) {
        onAuthError("Firebase sozlanmagan (google-services.json yo'q). GitHub build uchun GOOGLE_SERVICES_JSON secret qo'shing.")
        return
    }
    val activity = context.findActivity() ?: run {
        onAuthError("Activity konteksti topilmadi.")
        return
    }
    val clientId = resolveDefaultWebClientId(context) ?: run {
        onAuthError("Google Sign-In sozlamasi topilmadi (default_web_client_id).")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val result = Firebase.auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .await()
                if (result.user != null) {
                    onAuthSuccess()
                } else {
                    onAuthError("Firebase foydalanuvchi ma'lumotini qaytarmadi. Qayta urinib ko'ring.")
                }
            } else {
                onAuthError("Kutilmagan hisob ma'lumoti turi: ${cred.type}")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
            val raw = e.message?.trim().orEmpty()
            if (isLikelyConfigCancellation(e)) {
                val sha1 = getCurrentApkSha1(context)
                onAuthError(
                    "Google kirishni bekor qildi (ko'pincha SHA-1 / Firebase sozlamasi xatosi):\n$raw" +
                        (sha1?.let { "\nSHA-1: $it" } ?: "")
                )
            } else if (raw.isNotEmpty() && !raw.contains("canceled by the user", ignoreCase = true) && !raw.contains("user cancel", ignoreCase = true)) {
                val sha1 = getCurrentApkSha1(context)
                onAuthError(
                    "Kirish yakunlanmadi: $raw" +
                        (sha1?.let { "\nSHA-1: $it" } ?: "")
                )
            } else {
                onAuthCancelled()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            onAuthError(formatCredentialError(context, e))
        }
    }
}

fun switchGoogleAccount(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    if (!isFirebaseConfigured(context)) {
        onAuthError("Firebase sozlanmagan (google-services.json yo'q).")
        return
    }
    val activity = context.findActivity() ?: run {
        onAuthError("Activity konteksti topilmadi.")
        return
    }
    val clientId = resolveDefaultWebClientId(context) ?: run {
        onAuthError("Google Sign-In sozlamasi topilmadi (default_web_client_id).")
        return
    }

    scope.launch {
        try {
            // Clear previous auto-select credential state so the full account picker lists all accounts on device.
            runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val result = Firebase.auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .await()
                if (result.user != null) {
                    onAuthSuccess()
                } else {
                    onAuthError("Yangi Google hisobiga kirib bo'lmadi.")
                }
            } else {
                onAuthError("Kutilmagan hisob ma'lumoti turi: ${cred.type}")
            }
        } catch (e: GetCredentialCancellationException) {
            if (isLikelyConfigCancellation(e)) {
                val sha1 = getCurrentApkSha1(context)
                onAuthError(
                    "Google hisob almashtirish bekor qilindi:\n${e.message.orEmpty()}" +
                        (sha1?.let { "\nSHA-1: $it" } ?: "")
                )
            } else {
                onAuthCancelled()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google account switch failed", e)
            onAuthError(formatCredentialError(context, e))
        }
    }
}

fun signOutFromFirebase(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
                onSignOutComplete()
            }
        }
    }
}

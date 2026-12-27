package com.example.connectors

import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope

object GoogleWorkspaceAuthHelper {
    val WORKSPACE_SCOPES = listOf(
        Scope("https://www.googleapis.com/auth/drive.readonly"),
        Scope("https://www.googleapis.com/auth/drive.file"),
        Scope("https://www.googleapis.com/auth/gmail.readonly"),
        Scope("https://www.googleapis.com/auth/gmail.send"),
        Scope("https://www.googleapis.com/auth/calendar")
    )

    fun startAuthorization(
        activity: Activity,
        onImmediateToken: (String) -> Unit,
        onNeedsConsent: (IntentSender) -> Unit,
        onError: (String) -> Unit
    ) {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(WORKSPACE_SCOPES)
            .build()

        Identity.getAuthorizationClient(activity)
            .authorize(request)
            .addOnSuccessListener { result ->
                if (result.hasResolution()) {
                    val pendingIntent = result.pendingIntent
                    if (pendingIntent != null) {
                        onNeedsConsent(pendingIntent.intentSender)
                    } else {
                        onError("Google ruxsat oynasini ochib bo'lmadi.")
                    }
                } else {
                    val token = result.accessToken
                    if (!token.isNullOrBlank()) {
                        onImmediateToken(token)
                    } else {
                        onError("Google access token olinmadi.")
                    }
                }
            }
            .addOnFailureListener { e ->
                onError(e.localizedMessage ?: "Google OAuth ulanishida xatolik yuz berdi.")
            }
    }

    fun extractTokenFromResultIntent(activity: Activity, data: Intent?): Result<String> {
        return try {
            val result = Identity.getAuthorizationClient(activity)
                .getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                Result.success(token)
            } else {
                Result.failure(IllegalStateException("Google access token bo'sh qaytdi."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat

const val ACTION_COREX_NEW_CHAT = "com.example.corex.ACTION_NEW_CHAT"
const val ACTION_COREX_VOICE = "com.example.corex.ACTION_VOICE"
const val ACTION_COREX_STUDIO = "com.example.corex.ACTION_STUDIO"

sealed interface LaunchAction {
    data object NewChat : LaunchAction
    data object OpenVoice : LaunchAction
    data object OpenStudio : LaunchAction
    data class SharedContent(
        val text: String?,
        val imageUri: Uri?,
        val documentUri: Uri?
    ) : LaunchAction
}

object LaunchActionParser {
    fun parse(intent: Intent?): LaunchAction? {
        if (intent == null) return null
        return when (intent.action) {
            ACTION_COREX_NEW_CHAT -> LaunchAction.NewChat
            ACTION_COREX_VOICE -> LaunchAction.OpenVoice
            ACTION_COREX_STUDIO -> LaunchAction.OpenStudio
            Intent.ACTION_SEND -> parseSingleSend(intent)
            Intent.ACTION_SEND_MULTIPLE -> parseMultipleSend(intent)
            else -> null
        }
    }

    private fun parseSingleSend(intent: Intent): LaunchAction? {
        val mime = intent.type.orEmpty().lowercase()
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim().orEmpty()
        val body = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        val combinedText = buildString {
            if (subject.isNotEmpty() && !body.startsWith(subject)) {
                append(subject)
                if (body.isNotEmpty()) append("\n\n")
            }
            if (body.isNotEmpty()) append(body)
        }.takeIf { it.isNotBlank() }

        val streamUri = IntentCompat.getParcelableExtra(
            intent,
            Intent.EXTRA_STREAM,
            Uri::class.java
        )
        val imageUri = streamUri?.takeIf { mime.startsWith("image/") }
        val documentUri = streamUri?.takeIf { !mime.startsWith("image/") }

        if (combinedText == null && imageUri == null && documentUri == null) return null
        return LaunchAction.SharedContent(
            text = combinedText,
            imageUri = imageUri,
            documentUri = documentUri
        )
    }

    private fun parseMultipleSend(intent: Intent): LaunchAction? {
        val mime = intent.type.orEmpty().lowercase()
        val body = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()?.takeIf { it.isNotBlank() }
        val uris = IntentCompat.getParcelableArrayListExtra(
            intent,
            Intent.EXTRA_STREAM,
            Uri::class.java
        ).orEmpty()
        val firstUri = uris.firstOrNull()
        val imageUri = firstUri?.takeIf { mime.startsWith("image/") }
        val documentUri = firstUri?.takeIf { !mime.startsWith("image/") }
        if (body == null && imageUri == null && documentUri == null) return null
        return LaunchAction.SharedContent(
            text = body,
            imageUri = imageUri,
            documentUri = documentUri
        )
    }
}

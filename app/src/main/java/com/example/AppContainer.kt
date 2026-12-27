package com.example

import android.content.Context
import com.example.ai.GeminiAgentEngine
import com.example.ai.UltronToolExecutor
import com.example.data.ChatRepository
import com.example.data.PreferencesRepository
import com.example.data.ZiyoDatabase
import com.example.firebase.CloudSyncRepository
import com.example.voice.VoiceController
import com.google.firebase.firestore.FirebaseFirestore

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    val database: ZiyoDatabase by lazy { ZiyoDatabase.getInstance(appContext) }
    val chatRepository: ChatRepository by lazy { ChatRepository(appContext, database) }
    val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(appContext) }
    val toolExecutor: UltronToolExecutor by lazy { UltronToolExecutor(appContext, chatRepository, preferencesRepository) }
    val agentEngine: GeminiAgentEngine by lazy { GeminiAgentEngine(chatRepository, toolExecutor, preferencesRepository) }
    val voiceController: VoiceController by lazy { VoiceController(appContext) }

    val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }
    val cloudSyncRepository: CloudSyncRepository by lazy {
        CloudSyncRepository(firestore)
    }
}

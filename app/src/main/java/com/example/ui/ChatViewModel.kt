package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.credentials.CredentialManager
import com.example.AppContainer
import com.example.accessibility.ScreenAgentBridge
import com.example.accessibility.ScreenAgentOverlayController
import com.example.ai.AiProvider
import com.example.ai.AutoApiDetector
import com.example.ai.ConnectionTestResult
import com.example.ai.GeminiAgentEngine
import com.example.ai.UnifiedAgentBrain
import com.example.briefing.MorningBriefingManager
import com.example.connectors.ConnectorActionResult
import com.example.connectors.ConnectorClients
import com.example.connectors.InstagramClient
import com.example.connectors.InstagramComment
import com.example.connectors.InstagramMediaItem
import com.example.data.AccentStyle
import com.example.data.AppLanguage
import com.example.data.ArtifactEntity
import com.example.data.ChatMessageEntity
import com.example.data.ChatRepository
import com.example.data.ChatSessionEntity
import com.example.data.MemoryFactEntity
import com.example.data.PreferencesRepository
import com.example.data.ProjectEntity
import com.example.data.ReminderEntity
import com.example.data.SpeedPreference
import com.example.data.ThemePreference
import com.example.data.TtsEngineMode
import com.example.data.UserSettings
import com.example.data.WebhookConfig
import com.example.firebase.CloudMemory
import com.example.firebase.CloudReminder
import com.example.firebase.CloudSession
import com.example.firebase.CloudSyncRepository
import com.example.firebase.signOutFromFirebase
import com.example.mcp.McpClient
import com.example.mcp.McpServerConfig
import com.example.media.KeylessMediaGenerators
import com.example.voice.VoiceController
import com.example.voice.VoiceState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "ChatViewModel"

sealed interface GenerationUiState {
    data object Idle : GenerationUiState
    data class Thinking(val statusText: String) : GenerationUiState
    data class Streaming(val partialText: String, val statusText: String? = null) : GenerationUiState
    data class Error(val message: String) : GenerationUiState
}

enum class MainTab {
    AGENT_ROOM,
    CHAT
}

sealed interface CloudStreamState<out T> {
    data object Loading : CloudStreamState<Nothing>
    data class Success<T>(val data: T) : CloudStreamState<T>
    data class Error(val message: String) : CloudStreamState<Nothing>
}

data class ChatUiState(
    val projects: List<ProjectEntity> = emptyList(),
    val sessions: List<ChatSessionEntity> = emptyList(),
    val activeSessionId: Long? = null,
    val activeProject: ProjectEntity? = null,
    val messages: List<ChatMessageEntity> = emptyList(),
    val artifactsById: Map<Long, ArtifactEntity> = emptyMap(),
    val selectedArtifact: ArtifactEntity? = null,
    val memoryFacts: List<MemoryFactEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val settings: UserSettings = UserSettings(),
    val activeTab: MainTab = MainTab.CHAT,
    val searchQuery: String = "",
    val composerText: String = "",
    val pendingImagePath: String? = null,
    val pendingAttachment: ChatRepository.SavedAttachment? = null,
    val generationState: GenerationUiState = GenerationUiState.Idle,
    val voiceState: VoiceState = VoiceState(),
    val lastFailedPrompt: String? = null,
    val isLiveCallActive: Boolean = false,
    val liveCallAutoLoop: Boolean = true,
    val liveCallLastTranscript: String = "",
    val liveCallLastReply: String = "",
    val isBriefingLoading: Boolean = false,
    val isTestingConnection: Boolean = false,
    val connectionTestResult: ConnectionTestResult? = null,
    val isDiscoveringModels: Boolean = false,
    val discoveredModels: List<String> = emptyList(),
    val isConnectorBusy: Boolean = false,
    val connectorActionResult: ConnectorActionResult? = null,
    val instagramMediaItems: List<InstagramMediaItem> = emptyList(),
    val selectedInstagramMediaId: String = "",
    val instagramComments: List<InstagramComment> = emptyList(),
    val currentUserId: String = "",
    val accountDisplayName: String = "",
    val accountEmail: String = "",
    val cloudSyncedCount: Int = 0,
    val cloudErrorMessage: String? = null,
    val isCloudSyncing: Boolean = false,
    val cloudSyncStatusMessage: String? = null
) {
    val activeSession: ChatSessionEntity?
        get() = sessions.firstOrNull { it.id == activeSessionId }

    val filteredSessions: List<ChatSessionEntity>
        get() = if (searchQuery.isBlank()) {
            sessions
        } else {
            val q = searchQuery.trim().lowercase()
            sessions.filter { it.title.lowercase().contains(q) }
        }
}

private data class DraftState(
    val activeSessionId: Long? = null,
    val activeProjectId: Long? = null,
    val activeTab: MainTab = MainTab.CHAT,
    val selectedArtifact: ArtifactEntity? = null,
    val searchQuery: String = "",
    val composerText: String = "",
    val pendingImagePath: String? = null,
    val pendingAttachment: ChatRepository.SavedAttachment? = null,
    val generationState: GenerationUiState = GenerationUiState.Idle,
    val lastFailedPrompt: String? = null,
    val isLiveCallActive: Boolean = false,
    val liveCallAutoLoop: Boolean = true,
    val liveCallLastTranscript: String = "",
    val liveCallLastReply: String = "",
    val isBriefingLoading: Boolean = false,
    val isTestingConnection: Boolean = false,
    val connectionTestResult: ConnectionTestResult? = null,
    val isDiscoveringModels: Boolean = false,
    val discoveredModels: List<String> = emptyList(),
    val isConnectorBusy: Boolean = false,
    val connectorActionResult: ConnectorActionResult? = null,
    val instagramMediaItems: List<InstagramMediaItem> = emptyList(),
    val selectedInstagramMediaId: String = "",
    val instagramComments: List<InstagramComment> = emptyList(),
    val isCloudSyncing: Boolean = false,
    val cloudSyncStatusMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val appContext: Context,
    private val repository: ChatRepository,
    private val preferences: PreferencesRepository,
    private val agentEngine: GeminiAgentEngine,
    private val voiceController: VoiceController,
    private val cloudSyncRepository: CloudSyncRepository,
    private val currentUserId: String
) : ViewModel() {

    private val draft = MutableStateFlow(DraftState())
    private var activeGenerationJob: Job? = null
    private val openCodeHttpClient: okhttp3.OkHttpClient by lazy {
        okhttp3.OkHttpClient.Builder()
            .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(12, java.util.concurrent.TimeUnit.SECONDS)
            .build()
    }

    private val cloudSessionsState: StateFlow<CloudStreamState<List<CloudSession>>> =
        cloudSyncRepository.observeSessions(currentUserId)
            .map<List<CloudSession>, CloudStreamState<List<CloudSession>>> { CloudStreamState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing cloud sessions", rootError)
                emit(CloudStreamState.Error(rootError.message ?: "Bulut suhbatlarini kuzatishda xato"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = CloudStreamState.Loading
            )

    private val cloudMemoriesState: StateFlow<CloudStreamState<List<CloudMemory>>> =
        cloudSyncRepository.observeMemories(currentUserId)
            .map<List<CloudMemory>, CloudStreamState<List<CloudMemory>>> { CloudStreamState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing cloud memories", rootError)
                emit(CloudStreamState.Error(rootError.message ?: "Bulut xotirasini kuzatishda xato"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = CloudStreamState.Loading
            )

    private val cloudRemindersState: StateFlow<CloudStreamState<List<CloudReminder>>> =
        cloudSyncRepository.observeReminders(currentUserId)
            .map<List<CloudReminder>, CloudStreamState<List<CloudReminder>>> { CloudStreamState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing cloud reminders", rootError)
                emit(CloudStreamState.Error(rootError.message ?: "Bulut eslatmalarini kuzatishda xato"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = CloudStreamState.Loading
            )

    private val cloudSummaryFlow = combine(
        cloudSessionsState,
        cloudMemoriesState,
        cloudRemindersState
    ) { sessionsState, memoriesState, remindersState ->
        val total = ((sessionsState as? CloudStreamState.Success)?.data?.size ?: 0) +
            ((memoriesState as? CloudStreamState.Success)?.data?.size ?: 0) +
            ((remindersState as? CloudStreamState.Success)?.data?.size ?: 0)
        val firstError = (sessionsState as? CloudStreamState.Error)?.message
            ?: (memoriesState as? CloudStreamState.Error)?.message
            ?: (remindersState as? CloudStreamState.Error)?.message
        total to firstError
    }

    private val activeSessionMessages = draft.flatMapLatest { state ->
        val id = state.activeSessionId
        if (id == null) flowOf(emptyList()) else repository.observeMessages(id)
    }

    private val activeSessionArtifacts = draft.flatMapLatest { state ->
        val id = state.activeSessionId
        if (id == null) flowOf(emptyList()) else repository.observeArtifacts(id)
    }

    private val repoFlow = combine(
        repository.projects,
        repository.sessions,
        repository.memoryFacts,
        repository.reminders
    ) { projects, sessions, memoryFacts, reminders ->
        RepoBundle(projects, sessions, memoryFacts, reminders)
    }

    private val coreDataFlow = combine(
        repoFlow,
        preferences.settings,
        voiceController.state,
        cloudSummaryFlow
    ) { repo, settings, voice, cloudSummary ->
        CoreDataBundle(
            projects = repo.projects,
            sessions = repo.sessions,
            memoryFacts = repo.memoryFacts,
            reminders = repo.reminders,
            settings = settings,
            voiceState = voice,
            cloudCount = cloudSummary.first,
            cloudError = cloudSummary.second
        )
    }

    val uiState: StateFlow<ChatUiState> = combine(
        coreDataFlow,
        draft,
        activeSessionMessages,
        activeSessionArtifacts
    ) { core, d, messages, artifacts ->
        val activeProj = core.projects.firstOrNull { it.id == d.activeProjectId }
            ?: core.projects.firstOrNull()
        val firebaseUser = Firebase.auth.currentUser
        ChatUiState(
            projects = core.projects,
            sessions = core.sessions,
            activeSessionId = d.activeSessionId,
            activeProject = activeProj,
            messages = messages,
            artifactsById = artifacts.associateBy { it.id },
            selectedArtifact = d.selectedArtifact,
            memoryFacts = core.memoryFacts,
            reminders = core.reminders,
            settings = core.settings,
            activeTab = d.activeTab,
            searchQuery = d.searchQuery,
            composerText = d.composerText,
            pendingImagePath = d.pendingImagePath,
            pendingAttachment = d.pendingAttachment,
            generationState = d.generationState,
            voiceState = core.voiceState,
            lastFailedPrompt = d.lastFailedPrompt,
            isLiveCallActive = d.isLiveCallActive,
            liveCallAutoLoop = d.liveCallAutoLoop,
            liveCallLastTranscript = d.liveCallLastTranscript,
            liveCallLastReply = d.liveCallLastReply,
            isBriefingLoading = d.isBriefingLoading,
            isTestingConnection = d.isTestingConnection,
            connectionTestResult = d.connectionTestResult,
            isDiscoveringModels = d.isDiscoveringModels,
            discoveredModels = d.discoveredModels,
            isConnectorBusy = d.isConnectorBusy,
            connectorActionResult = d.connectorActionResult,
            instagramMediaItems = d.instagramMediaItems,
            selectedInstagramMediaId = d.selectedInstagramMediaId,
            instagramComments = d.instagramComments,
            currentUserId = currentUserId,
            accountDisplayName = firebaseUser?.displayName ?: "CoreX User",
            accountEmail = firebaseUser?.email.orEmpty(),
            cloudSyncedCount = core.cloudCount,
            cloudErrorMessage = core.cloudError,
            isCloudSyncing = d.isCloudSyncing,
            cloudSyncStatusMessage = d.cloudSyncStatusMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ChatUiState(currentUserId = currentUserId)
    )

    init {
        ScreenAgentBridge.onBlockedAccessDetected = { pkg ->
            viewModelScope.launch {
                preferences.recordBlockedAttempt(pkg)
            }
        }
        viewModelScope.launch {
            preferences.settings
                .map { Triple(it.blockedAppKeywords, it.screenAgentAutoWatch, it.screenAgentIntervalMs) }
                .distinctUntilChanged()
                .collect { (keywords, autoWatch, intervalMs) ->
                    ScreenAgentBridge.updateBlockedKeywords(keywords)
                    val safeInterval = intervalMs.coerceIn(500L, 2000L)
                    val currentStatus = ScreenAgentBridge.status.value
                    if (autoWatch) {
                        if (!currentStatus.isWatching || currentStatus.watchIntervalMs != safeInterval) {
                            ScreenAgentBridge.startAutoWatch(viewModelScope, safeInterval)
                        }
                    } else if (currentStatus.isWatching) {
                        ScreenAgentBridge.stopAutoWatch()
                    }
                }
        }
        viewModelScope.launch {
            combine(
                preferences.settings
                    .map { Triple(it.screenAgentAutoWatch, it.screenAgentOverlayEnabled, it.screenAgentIntervalMs) }
                    .distinctUntilChanged(),
                ScreenAgentBridge.status
            ) { cfg, st ->
                val (autoWatch, overlayEnabled, intervalMs) = cfg
                Triple(autoWatch && overlayEnabled && st.isWatching, intervalMs, st.watchTickCount)
            }
                .distinctUntilChanged()
                .collect { (shouldShow, intervalMs, tickCount) ->
                    if (shouldShow && ScreenAgentOverlayController.canDrawOverlays(appContext)) {
                        ScreenAgentOverlayController.showOrUpdate(
                            context = appContext,
                            intervalMs = intervalMs,
                            tickCount = tickCount,
                            onStopRequested = { setScreenAgentAutoWatch(false) }
                        )
                    } else {
                        ScreenAgentOverlayController.hide()
                    }
                }
        }
        viewModelScope.launch {
            repository.ensureBuiltInProjects()
            val user = Firebase.auth.currentUser
            val settings = uiState.value.settings
            cloudSyncRepository.ensureUserProfile(
                displayName = user?.displayName ?: "CoreX User",
                email = user?.email,
                preferredProvider = settings.selectedProvider.name,
                preferredModel = settings.selectedModel,
                totalTokens = settings.totalTokens
            )
        }
    }

    fun onComposerTextChanged(text: String) {
        draft.value = draft.value.copy(composerText = text)
    }

    fun onSearchQueryChanged(query: String) {
        draft.value = draft.value.copy(searchQuery = query)
    }

    fun selectMainTab(tab: MainTab) {
        draft.value = draft.value.copy(activeTab = tab)
    }

    fun selectProject(project: ProjectEntity) {
        draft.value = draft.value.copy(
            activeTab = MainTab.CHAT,
            activeSessionId = null,
            activeProjectId = project.id,
            selectedArtifact = null,
            generationState = GenerationUiState.Idle,
            lastFailedPrompt = null
        )
    }

    fun startNewChat() {
        activeGenerationJob?.cancel()
        draft.value = draft.value.copy(
            activeTab = MainTab.CHAT,
            activeSessionId = null,
            selectedArtifact = null,
            generationState = GenerationUiState.Idle,
            pendingImagePath = null,
            pendingAttachment = null,
            lastFailedPrompt = null
        )
    }

    fun openSession(session: ChatSessionEntity) {
        activeGenerationJob?.cancel()
        draft.value = draft.value.copy(
            activeTab = MainTab.CHAT,
            activeSessionId = session.id,
            activeProjectId = session.projectId,
            selectedArtifact = null,
            generationState = GenerationUiState.Idle,
            lastFailedPrompt = null
        )
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
            cloudSyncRepository.deleteSession(sessionId)
            if (draft.value.activeSessionId == sessionId) {
                draft.value = draft.value.copy(
                    activeSessionId = null,
                    selectedArtifact = null,
                    generationState = GenerationUiState.Idle
                )
            }
        }
    }

    fun renameSession(sessionId: Long, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            repository.updateSessionTitle(sessionId, clean)
            val msgs = repository.getMessagesSnapshot(sessionId)
            val sess = repository.getSession(sessionId)
            cloudSyncRepository.syncSession(
                localSessionId = sessionId,
                title = clean,
                modeKey = sess?.modeKey ?: UnifiedAgentBrain.MODE_KEY,
                messageCount = msgs.size,
                lastPreview = msgs.lastOrNull()?.text.orEmpty()
            )
        }
    }

    fun attachImageUri(uri: Uri) {
        viewModelScope.launch {
            val savedPath = repository.persistCompressedImage(uri)
            if (savedPath != null) {
                draft.value = draft.value.copy(pendingImagePath = savedPath)
            } else {
                draft.value = draft.value.copy(
                    generationState = GenerationUiState.Error("Rasmni o'qib bo'lmadi. Boshqa rasm tanlab ko'ring.")
                )
            }
        }
    }

    fun attachDocumentUri(uri: Uri) {
        viewModelScope.launch {
            val saved = repository.persistDocumentAttachment(uri)
            if (saved != null) {
                draft.value = draft.value.copy(pendingAttachment = saved)
            } else {
                draft.value = draft.value.copy(
                    generationState = GenerationUiState.Error("Faylni o'qib bo'lmadi yoki hajmi 15 MB dan katta.")
                )
            }
        }
    }

    fun clearPendingImage() {
        draft.value = draft.value.copy(pendingImagePath = null)
    }

    fun clearPendingAttachment() {
        draft.value = draft.value.copy(pendingAttachment = null)
    }

    fun openArtifact(artifact: ArtifactEntity) {
        draft.value = draft.value.copy(selectedArtifact = artifact)
    }

    fun closeArtifact() {
        draft.value = draft.value.copy(selectedArtifact = null)
    }

    fun sendQuickPrompt(prompt: String) {
        sendMessage(promptOverride = prompt)
    }

    fun sendMessage(promptOverride: String? = null) {
        val current = uiState.value
        val promptText = (promptOverride ?: current.composerText).trim()
        val imagePath = current.pendingImagePath
        val attachment = current.pendingAttachment

        if (promptText.isBlank() && imagePath == null && attachment == null) return
        if (current.generationState is GenerationUiState.Thinking ||
            current.generationState is GenerationUiState.Streaming
        ) return

        draft.value = draft.value.copy(
            composerText = if (promptOverride == null) "" else current.composerText,
            pendingImagePath = null,
            pendingAttachment = null,
            generationState = GenerationUiState.Thinking("CoreX ishlamoqda..."),
            lastFailedPrompt = null
        )

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            try {
                val sessionId = current.activeSessionId ?: run {
                    val autoTitle = buildSessionTitle(
                        prompt = promptText,
                        hasImage = imagePath != null,
                        fileName = attachment?.displayName
                    )
                    val newId = repository.createSession(
                        title = autoTitle,
                        modeKey = UnifiedAgentBrain.MODE_KEY,
                        projectId = current.activeProject?.id
                    )
                    draft.value = draft.value.copy(activeSessionId = newId)
                    newId
                }

                val historyBefore = repository.getMessagesSnapshot(sessionId)
                val displayUserText = when {
                    promptText.isNotBlank() -> promptText
                    imagePath != null -> "Rasm tahlili"
                    attachment != null -> "Fayl tahlili: ${attachment.displayName}"
                    else -> "So'rov"
                }

                repository.insertMessage(
                    sessionId = sessionId,
                    role = "user",
                    text = displayUserText,
                    imagePath = imagePath,
                    attachmentPath = attachment?.path,
                    attachmentName = attachment?.displayName,
                    attachmentMimeType = attachment?.mimeType
                )

                executeAgentReply(
                    sessionId = sessionId,
                    currentSettings = current.settings,
                    activeProject = current.activeProject,
                    historyBefore = historyBefore,
                    promptText = promptText,
                    imagePath = imagePath,
                    attachment = attachment
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI generation timed out", e)
                draft.value = draft.value.copy(
                    generationState = GenerationUiState.Error(
                        "Javob kutish vaqti tugadi. Internet aloqasini tekshirib qayta urinib ko'ring."
                    ),
                    lastFailedPrompt = promptText
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI generation failed", e)
                draft.value = draft.value.copy(
                    generationState = GenerationUiState.Error(
                        e.localizedMessage ?: "AI bilan bog'lanishda xatolik yuz berdi."
                    ),
                    lastFailedPrompt = promptText
                )
            }
        }
    }

    private suspend fun executeAgentReply(
        sessionId: Long,
        currentSettings: UserSettings,
        activeProject: ProjectEntity?,
        historyBefore: List<ChatMessageEntity>,
        promptText: String,
        imagePath: String?,
        attachment: ChatRepository.SavedAttachment?
    ) {
        val bitmap = imagePath?.let { repository.loadBitmapFromPath(it) }
        val fileBytes = attachment?.let { repository.readFileBytes(it.path) }
        val memoryFacts = repository.getLatestMemoryFacts()

        val baseInstructions = activeProject
            ?.takeIf { !it.isBuiltIn && it.systemPrompt.isNotBlank() }
            ?.let { "${UnifiedAgentBrain.systemPrompt}\n\nQO'SHIMCHA LOYIHA KO'RSATMASI:\n${it.systemPrompt}" }
            ?: UnifiedAgentBrain.systemPrompt

        val watchedScreenBlock = if (currentSettings.screenAgentAutoWatch && ScreenAgentBridge.activeService() != null) {
            ScreenAgentBridge.latestElementContext.takeIf { it.isNotBlank() }
                ?.let { "\n\nJONLI KUZATILAYOTGAN EKRAN KONTEKSTI:\n$it" }
                .orEmpty()
        } else {
            ""
        }

        val customInstructions = baseInstructions + watchedScreenBlock

        val turnResult = agentEngine.runAgentTurn(
            sessionId = sessionId,
            baseSystemPrompt = customInstructions,
            historyMessages = historyBefore,
            memoryFacts = memoryFacts,
            userPrompt = promptText,
            attachedBitmap = bitmap,
            attachedFileBytes = fileBytes,
            attachedFileName = attachment?.displayName,
            attachedFileMimeType = attachment?.mimeType,
            attachedImagePath = imagePath,
            settings = currentSettings,
            onToolProgress = { status ->
                val currentGen = draft.value.generationState
                if (currentGen is GenerationUiState.Streaming) {
                    draft.value = draft.value.copy(
                        generationState = currentGen.copy(statusText = status)
                    )
                } else {
                    draft.value = draft.value.copy(
                        generationState = GenerationUiState.Thinking(status)
                    )
                }
            },
            onTextDelta = { partial ->
                draft.value = draft.value.copy(
                    generationState = GenerationUiState.Streaming(partialText = partial)
                )
            }
        )

        val hasMediaOutput = turnResult.createdArtifactId != null ||
            turnResult.generatedImagePath != null ||
            turnResult.generatedAttachmentPath != null

        if (turnResult.text.isBlank() && !hasMediaOutput) {
            draft.value = draft.value.copy(
                generationState = GenerationUiState.Error("Model bo'sh javob qaytardi. Qayta urinib ko'ring."),
                lastFailedPrompt = promptText
            )
            return
        }

        val finalText = turnResult.text.ifBlank {
            when {
                turnResult.generatedImagePath != null -> "Rasm tayyorlandi. Galereyaga saqlashingiz yoki ulashishingiz mumkin."
                turnResult.generatedAttachmentMimeType?.startsWith("video/") == true ->
                    "MP4 video tayyorlandi. Ilova ichida ko'rishingiz yoki galereyaga saqlashingiz mumkin."
                turnResult.generatedAttachmentPath != null ->
                    "Fayl tayyorlandi: ${turnResult.generatedAttachmentName ?: "hujjat"}. Yuklab olishingiz mumkin."
                else -> "Artefakt tayyorlandi. Uni ko'rish uchun quyidagi kartochkani bosing."
            }
        }

        repository.insertMessage(
            sessionId = sessionId,
            role = "model",
            text = finalText,
            imagePath = turnResult.generatedImagePath,
            attachmentPath = turnResult.generatedAttachmentPath,
            attachmentName = turnResult.generatedAttachmentName,
            attachmentMimeType = turnResult.generatedAttachmentMimeType,
            traceJson = turnResult.trace.toJson(),
            artifactId = turnResult.createdArtifactId
        )

        val sess = repository.getSession(sessionId)
        val allMsgs = repository.getMessagesSnapshot(sessionId)
        cloudSyncRepository.syncSession(
            localSessionId = sessionId,
            title = sess?.title ?: "Yangi suhbat",
            modeKey = sess?.modeKey ?: UnifiedAgentBrain.MODE_KEY,
            messageCount = allMsgs.size,
            lastPreview = finalText
        )
        val user = Firebase.auth.currentUser
        cloudSyncRepository.ensureUserProfile(
            displayName = user?.displayName ?: "CoreX User",
            email = user?.email,
            preferredProvider = currentSettings.selectedProvider.name,
            preferredModel = currentSettings.selectedModel,
            totalTokens = currentSettings.totalTokens
        )

        draft.value = draft.value.copy(generationState = GenerationUiState.Idle)

        if (currentSettings.autoSpeakReplies) {
            voiceController.speak(finalText, currentSettings)
        }
    }

    fun editAndResendUserMessage(message: ChatMessageEntity, newText: String) {
        val clean = newText.trim()
        if (clean.isBlank()) return
        val current = uiState.value
        if (current.generationState is GenerationUiState.Thinking ||
            current.generationState is GenerationUiState.Streaming
        ) return

        activeGenerationJob?.cancel()
        draft.value = draft.value.copy(
            generationState = GenerationUiState.Thinking("Yangilangan so'rov bajarilmoqda..."),
            lastFailedPrompt = null
        )

        activeGenerationJob = viewModelScope.launch {
            try {
                repository.updateMessageText(message.id, clean)
                repository.deleteMessagesAfter(message.sessionId, message.id)
                val historyBefore = repository.getMessagesSnapshot(message.sessionId)
                    .filter { it.id < message.id }
                val attachment = message.attachmentPath?.let { path ->
                    ChatRepository.SavedAttachment(
                        path = path,
                        displayName = message.attachmentName ?: "fayl",
                        mimeType = message.attachmentMimeType ?: "text/plain"
                    )
                }
                executeAgentReply(
                    sessionId = message.sessionId,
                    currentSettings = current.settings,
                    activeProject = current.activeProject,
                    historyBefore = historyBefore,
                    promptText = clean,
                    imagePath = message.imagePath,
                    attachment = attachment
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Edit & resend failed", e)
                draft.value = draft.value.copy(
                    generationState = GenerationUiState.Error(
                        e.localizedMessage ?: "Xabarni qayta yuborishda xatolik."
                    ),
                    lastFailedPrompt = clean
                )
            }
        }
    }

    fun resendUserMessage(message: ChatMessageEntity) {
        editAndResendUserMessage(message, message.text)
    }

    fun deleteMessage(messageId: Long) {
        viewModelScope.launch {
            repository.deleteMessage(messageId)
        }
    }

    fun stopGeneration() {
        activeGenerationJob?.cancel()
        val partial = (draft.value.generationState as? GenerationUiState.Streaming)?.partialText
        val sessionId = draft.value.activeSessionId
        if (!partial.isNullOrBlank() && sessionId != null) {
            viewModelScope.launch {
                repository.insertMessage(
                    sessionId = sessionId,
                    role = "model",
                    text = "$partial\n\n_(To'xtatildi)_"
                )
            }
        }
        draft.value = draft.value.copy(generationState = GenerationUiState.Idle)
    }

    fun retryLastFailed() {
        val failed = draft.value.lastFailedPrompt ?: return
        draft.value = draft.value.copy(
            generationState = GenerationUiState.Idle,
            lastFailedPrompt = null
        )
        sendMessage(promptOverride = failed)
    }

    fun regenerateLastResponse() {
        val messages = uiState.value.messages
        val lastUser = messages.lastOrNull { it.role == "user" } ?: return
        val lastModel = messages.lastOrNull { it.role == "model" }
        viewModelScope.launch {
            if (lastModel != null && lastModel.id > lastUser.id) {
                repository.deleteMessage(lastModel.id)
            }
            sendMessage(promptOverride = lastUser.text)
        }
    }

    fun dismissError() {
        draft.value = draft.value.copy(generationState = GenerationUiState.Idle)
    }

    fun startVoiceInput() {
        val lang = uiState.value.settings.appLanguage
        voiceController.startListening(language = lang) { recognizedText ->
            val existing = draft.value.composerText
            val combined = if (existing.isBlank()) recognizedText else "$existing $recognizedText"
            draft.value = draft.value.copy(composerText = combined)
        }
    }

    fun stopVoiceInput() {
        voiceController.stopListening()
    }

    fun speakText(text: String) {
        voiceController.speak(text, uiState.value.settings)
    }

    fun stopSpeaking() {
        voiceController.stopSpeaking()
    }

    fun clearVoiceError() {
        voiceController.clearError()
    }

    fun openLiveCall() {
        draft.value = draft.value.copy(
            isLiveCallActive = true,
            liveCallLastTranscript = "",
            liveCallLastReply = ""
        )
        startLiveCallListening()
    }

    fun closeLiveCall() {
        activeGenerationJob?.cancel()
        voiceController.stopListening()
        voiceController.stopSpeaking(invokePendingCallback = false)
        draft.value = draft.value.copy(
            isLiveCallActive = false,
            generationState = GenerationUiState.Idle
        )
    }

    fun toggleLiveCallAutoLoop() {
        draft.value = draft.value.copy(liveCallAutoLoop = !draft.value.liveCallAutoLoop)
    }

    fun toggleLiveCallMic() {
        if (uiState.value.voiceState.isListening) {
            voiceController.stopListening()
        } else {
            voiceController.stopSpeaking(invokePendingCallback = false)
            startLiveCallListening()
        }
    }

    fun interruptLiveCallSpeaking() {
        voiceController.stopSpeaking(invokePendingCallback = false)
        if (draft.value.isLiveCallActive && draft.value.liveCallAutoLoop) {
            startLiveCallListening()
        }
    }

    private fun startLiveCallListening() {
        if (!draft.value.isLiveCallActive) return
        val lang = uiState.value.settings.appLanguage
        voiceController.startListening(language = lang) { recognizedText ->
            if (recognizedText.isNotBlank() && draft.value.isLiveCallActive) {
                draft.value = draft.value.copy(liveCallLastTranscript = recognizedText)
                processLiveCallTurn(recognizedText)
            }
        }
    }

    private fun processLiveCallTurn(spokenPrompt: String) {
        val current = uiState.value
        draft.value = draft.value.copy(generationState = GenerationUiState.Thinking("CoreX tingladi..."))
        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            try {
                val sessionId = current.activeSessionId ?: run {
                    val newId = repository.createSession(
                        title = "Jonli ovozli suhbat",
                        modeKey = UnifiedAgentBrain.MODE_KEY,
                        projectId = current.activeProject?.id
                    )
                    draft.value = draft.value.copy(activeSessionId = newId)
                    newId
                }
                val historyBefore = repository.getMessagesSnapshot(sessionId)
                repository.insertMessage(sessionId = sessionId, role = "user", text = spokenPrompt)

                val bitmap: android.graphics.Bitmap? = null
                val memoryFacts = repository.getLatestMemoryFacts()
                val customInstructions = current.activeProject
                    ?.takeIf { !it.isBuiltIn && it.systemPrompt.isNotBlank() }
                    ?.let { "${UnifiedAgentBrain.systemPrompt}\n\n${it.systemPrompt}" }
                    ?: UnifiedAgentBrain.systemPrompt

                val liveScreenContext = if (current.settings.screenAgentTriggerOnVoice && ScreenAgentBridge.activeService() != null) {
                    val outcome = ScreenAgentBridge.readScreenElements(maxElements = 40)
                    val formatted = ScreenAgentBridge.formatCompactScreenContext(outcome)
                    if (formatted.isNotBlank()) {
                        ScreenAgentBridge.updateLatestElementContext(formatted)
                        "\n\nJONLI EKRAN KONTEKSTI (foydalanuvchi gapirayotganda olindi):\n$formatted"
                    } else {
                        ScreenAgentBridge.latestElementContext.takeIf { it.isNotBlank() }
                            ?.let { "\n\nOXIRGI EKRAN KONTEKSTI:\n$it" }
                            .orEmpty()
                    }
                } else {
                    ""
                }

                val turnResult = agentEngine.runAgentTurn(
                    sessionId = sessionId,
                    baseSystemPrompt = "$customInstructions$liveScreenContext\n\nOVOZLI QO'NG'IROQ REJIMI: 1-2 ta qisqa, tabiiy gapda darhol javob ber.",
                    historyMessages = historyBefore,
                    memoryFacts = memoryFacts,
                    userPrompt = spokenPrompt,
                    attachedBitmap = bitmap,
                    settings = current.settings,
                    isVoiceTurn = true,
                    onToolProgress = { status ->
                        draft.value = draft.value.copy(generationState = GenerationUiState.Thinking(status))
                    },
                    onTextDelta = { partial ->
                        draft.value = draft.value.copy(liveCallLastReply = partial)
                    }
                )

                val replyText = turnResult.text.ifBlank { "Tushunarli." }
                repository.insertMessage(
                    sessionId = sessionId,
                    role = "model",
                    text = replyText,
                    imagePath = turnResult.generatedImagePath,
                    attachmentPath = turnResult.generatedAttachmentPath,
                    attachmentName = turnResult.generatedAttachmentName,
                    attachmentMimeType = turnResult.generatedAttachmentMimeType,
                    traceJson = turnResult.trace.toJson(),
                    artifactId = turnResult.createdArtifactId
                )
                draft.value = draft.value.copy(
                    generationState = GenerationUiState.Idle,
                    liveCallLastReply = replyText
                )

                if (draft.value.isLiveCallActive) {
                    voiceController.speak(
                        text = replyText,
                        settings = current.settings,
                        onDone = {
                            if (draft.value.isLiveCallActive && draft.value.liveCallAutoLoop) {
                                startLiveCallListening()
                            }
                        }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Live call turn failed", e)
                val err = e.localizedMessage ?: "Aloqada xatolik"
                draft.value = draft.value.copy(
                    generationState = GenerationUiState.Idle,
                    liveCallLastReply = err
                )
            }
        }
    }

    fun addMemoryFact(category: String, content: String) {
        if (content.isBlank()) return
        viewModelScope.launch {
            val safeCat = category.ifBlank { "Umumiy" }
            val id = repository.addMemoryFact(safeCat, content)
            cloudSyncRepository.syncMemory(id, safeCat, content.trim())
        }
    }

    fun deleteMemoryFact(id: Long) {
        viewModelScope.launch {
            repository.deleteMemoryFact(id)
            cloudSyncRepository.deleteMemory(id)
        }
    }

    fun clearMemoryFacts() {
        viewModelScope.launch {
            val existing = repository.getLatestMemoryFacts()
            repository.clearMemoryFacts()
            existing.forEach { cloudSyncRepository.deleteMemory(it.id) }
        }
    }

    fun createProject(name: String, description: String, systemPrompt: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repository.createCustomProject(
                name = name,
                description = description.ifBlank { UnifiedAgentBrain.DISPLAY_SUBTITLE },
                systemPrompt = systemPrompt,
                modeKey = UnifiedAgentBrain.MODE_KEY
            )
            draft.value = draft.value.copy(
                activeSessionId = null,
                activeProjectId = id
            )
        }
    }

    fun setTheme(theme: ThemePreference) {
        viewModelScope.launch { preferences.setTheme(theme) }
    }

    fun setAccentStyle(style: AccentStyle) {
        viewModelScope.launch { preferences.setAccentStyle(style) }
    }

    fun onGoogleOAuthTokenReceived(accessToken: String) {
        draft.value = draft.value.copy(isConnectorBusy = true)
        viewModelScope.launch {
            val email = ConnectorClients.fetchGoogleProfileEmail(accessToken)
            preferences.saveGoogleWorkspaceSession(accessToken, email)
            draft.value = draft.value.copy(
                isConnectorBusy = false,
                connectorActionResult = ConnectorActionResult(
                    success = true,
                    summary = "Google Workspace ulandi${if (email.isNotBlank()) ": $email" else ""}"
                )
            )
        }
    }

    fun onGoogleOAuthError(message: String) {
        draft.value = draft.value.copy(
            isConnectorBusy = false,
            connectorActionResult = ConnectorActionResult(false, "Google ulanish xatosi", message)
        )
    }

    fun disconnectGoogleWorkspace() {
        viewModelScope.launch {
            preferences.disconnectGoogleWorkspace()
            draft.value = draft.value.copy(
                connectorActionResult = ConnectorActionResult(true, "Google hisob uzildi")
            )
        }
    }

    fun testGoogleDrive() {
        runConnectorAction {
            ConnectorClients.listDriveFiles(uiState.value.settings.googleAccessToken)
        }
    }

    fun testGmail() {
        runConnectorAction {
            ConnectorClients.listGmailMessages(uiState.value.settings.googleAccessToken)
        }
    }

    fun testCalendar() {
        runConnectorAction {
            ConnectorClients.listCalendarEvents(uiState.value.settings.googleAccessToken)
        }
    }

    fun saveGitHubConfig(token: String, username: String) {
        viewModelScope.launch {
            preferences.saveGitHubConfig(token, username)
            draft.value = draft.value.copy(
                connectorActionResult = ConnectorActionResult(true, "GitHub sozlamalari saqlandi")
            )
        }
    }

    fun fetchGitHubRepos() {
        val s = uiState.value.settings
        runConnectorAction {
            ConnectorClients.listGitHubRepositories(s.githubToken, s.githubUsername)
        }
    }

    fun saveTelegramConfig(botToken: String, chatId: String) {
        viewModelScope.launch {
            preferences.saveTelegramConfig(botToken, chatId)
            draft.value = draft.value.copy(
                connectorActionResult = ConnectorActionResult(true, "Telegram Bot sozlamalari saqlandi")
            )
        }
    }

    fun verifyTelegramBot() {
        runConnectorAction {
            ConnectorClients.verifyTelegramBot(uiState.value.settings.telegramBotToken)
        }
    }

    fun sendTestTelegram(text: String) {
        val s = uiState.value.settings
        runConnectorAction {
            ConnectorClients.sendTelegramMessage(s.telegramBotToken, s.telegramChatId, text)
        }
    }

    fun saveInstagramConfig(token: String, userId: String = "", username: String = "") {
        viewModelScope.launch {
            preferences.saveInstagramConfig(token.trim(), userId.trim(), username.trim())
            draft.value = draft.value.copy(
                connectorActionResult = ConnectorActionResult(true, "Instagram sozlamalari saqlandi")
            )
        }
    }

    fun verifyInstagramProfile() {
        val token = uiState.value.settings.instagramAccessToken
        runConnectorAction {
            val (result, profile) = InstagramClient.verifyAndFetchProfile(token)
            if (profile != null) {
                preferences.saveInstagramConfig(token, profile.userId, profile.username)
            }
            result
        }
    }

    fun fetchInstagramMedia() {
        val s = uiState.value.settings
        runConnectorAction {
            val (res, items) = InstagramClient.fetchRecentMediaItems(s.instagramAccessToken, s.instagramUserId, limit = 10)
            if (items.isNotEmpty()) {
                draft.value = draft.value.copy(instagramMediaItems = items)
            }
            val lines = items.map { m ->
                "[${m.mediaType} · ${m.timestamp} ♥${m.likeCount} 💬${m.commentsCount}] (ID:${m.id}) ${m.caption.ifBlank { "(izohsiz)" }}"
            }
            res.copy(
                details = if (lines.isNotEmpty()) lines.joinToString("\n") { "• $it" } else res.details,
                items = lines
            )
        }
    }

    fun loadInstagramComments(mediaId: String) {
        val s = uiState.value.settings
        draft.value = draft.value.copy(selectedInstagramMediaId = mediaId, instagramComments = emptyList())
        runConnectorAction {
            val (res, comments) = InstagramClient.listMediaComments(s.instagramAccessToken, mediaId, limit = 25)
            draft.value = draft.value.copy(
                selectedInstagramMediaId = mediaId,
                instagramComments = comments
            )
            res
        }
    }

    fun replyToInstagramComment(commentId: String, message: String) {
        val s = uiState.value.settings
        val cleanMsg = message.trim()
        if (cleanMsg.isBlank()) return
        runConnectorAction {
            val res = InstagramClient.replyToComment(s.instagramAccessToken, commentId, cleanMsg)
            res
        }
    }

    fun disconnectInstagram() {
        viewModelScope.launch {
            preferences.disconnectInstagram()
            draft.value = draft.value.copy(
                instagramMediaItems = emptyList(),
                selectedInstagramMediaId = "",
                instagramComments = emptyList(),
                connectorActionResult = ConnectorActionResult(true, "Instagram akkaunt uzildi")
            )
        }
    }

    fun saveOpenCodeConfig(enabled: Boolean, endpoint: String, apiKey: String) {
        viewModelScope.launch {
            val cleanUrl = endpoint.trim().ifBlank { "https://api.opencode.ai/v1" }
            preferences.saveOpenCodeConfig(enabled, cleanUrl, apiKey.trim())
            draft.value = draft.value.copy(
                connectorActionResult = ConnectorActionResult(true, "OpenCode sozlamalari saqlandi", cleanUrl)
            )
        }
    }

    fun testOpenCodeConnection(endpointOverride: String? = null, apiKeyOverride: String? = null) {
        val s = uiState.value.settings
        val rawEndpoint = endpointOverride ?: s.openCodeEndpoint
        val rawApiKey = (apiKeyOverride ?: s.openCodeApiKey).trim()
        val base = rawEndpoint.trim()
            .trimEnd('/')
            .removeSuffix("/chat/completions")
            .removeSuffix("/messages")
            .removeSuffix("/models")
        if (!base.startsWith("http://", ignoreCase = true) && !base.startsWith("https://", ignoreCase = true)) {
            draft.value = draft.value.copy(
                connectorActionResult = ConnectorActionResult(
                    false,
                    "OpenCode URL xato",
                    "URL http:// yoki https:// bilan boshlanishi kerak."
                )
            )
            return
        }
        runConnectorAction {
            withContext(Dispatchers.IO) {
                val targetUrl = "$base/models"
                val reqBuilder = okhttp3.Request.Builder().url(targetUrl).get()
                if (rawApiKey.isNotBlank()) {
                    reqBuilder.header("Authorization", "Bearer $rawApiKey")
                }
                val start = System.currentTimeMillis()
                openCodeHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    val ms = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                    if (resp.isSuccessful) {
                        ConnectorActionResult(
                            success = true,
                            summary = "OpenCode ulandi ($ms ms)",
                            details = "HTTP ${resp.code} • $targetUrl"
                        )
                    } else {
                        ConnectorActionResult(
                            success = false,
                            summary = "OpenCode javob kodi: HTTP ${resp.code}",
                            details = resp.message.ifBlank { targetUrl }
                        )
                    }
                }
            }
        }
    }

    fun disconnectOpenCode() {
        viewModelScope.launch {
            val current = uiState.value.settings
            preferences.saveOpenCodeConfig(false, current.openCodeEndpoint, "")
            draft.value = draft.value.copy(
                connectorActionResult = ConnectorActionResult(true, "OpenCode uzildi")
            )
        }
    }

    fun setScreenAgentIntervalMs(intervalMs: Long) {
        val safe = intervalMs.coerceIn(500L, 2000L)
        viewModelScope.launch {
            preferences.setScreenAgentIntervalMs(safe)
            if (uiState.value.settings.screenAgentAutoWatch || ScreenAgentBridge.status.value.isWatching) {
                ScreenAgentBridge.startAutoWatch(viewModelScope, safe)
            }
        }
    }

    fun setScreenAgentAutoWatch(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setScreenAgentAutoWatch(enabled)
            if (enabled) {
                ScreenAgentBridge.startAutoWatch(viewModelScope, uiState.value.settings.screenAgentIntervalMs)
            } else {
                ScreenAgentBridge.stopAutoWatch()
                ScreenAgentOverlayController.hide()
            }
        }
    }

    fun setScreenAgentOverlayEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setScreenAgentOverlayEnabled(enabled)
            if (!enabled) {
                ScreenAgentOverlayController.hide()
            }
        }
    }

    fun setScreenAgentTriggerOnVoice(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setScreenAgentTriggerOnVoice(enabled)
        }
    }

    fun addWebhook(name: String, url: String, method: String) {
        val valid = ConnectorClients.validateSafeWebhookUrl(url)
        if (valid.isFailure) {
            draft.value = draft.value.copy(
                connectorActionResult = ConnectorActionResult(
                    success = false,
                    summary = valid.exceptionOrNull()?.message ?: "Noto'g'ri webhook URL"
                )
            )
            return
        }
        viewModelScope.launch {
            preferences.addWebhook(WebhookConfig(name = name.trim(), url = valid.getOrThrow(), method = method))
            draft.value = draft.value.copy(
                connectorActionResult = ConnectorActionResult(true, "Webhook saqlandi: $name")
            )
        }
    }

    fun triggerWebhook(hook: WebhookConfig) {
        runConnectorAction {
            ConnectorClients.triggerWebhook(hook)
        }
    }

    fun removeWebhook(id: String) {
        viewModelScope.launch { preferences.removeWebhook(id) }
    }

    fun addMcpServer(name: String, url: String, apiKey: String) {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("https://", ignoreCase = true) &&
            !cleanUrl.startsWith("http://", ignoreCase = true)
        ) {
            draft.value = draft.value.copy(
                connectorActionResult = ConnectorActionResult(
                    success = false,
                    summary = "MCP server URL http:// yoki https:// bilan boshlanishi kerak."
                )
            )
            return
        }
        viewModelScope.launch {
            preferences.addMcpServer(
                McpServerConfig(name = name.trim(), url = cleanUrl, apiKey = apiKey.trim())
            )
            draft.value = draft.value.copy(
                connectorActionResult = ConnectorActionResult(true, "MCP server saqlandi: $name")
            )
        }
    }

    fun testMcpServer(server: McpServerConfig) {
        runConnectorAction {
            val res = McpClient.listTools(server)
            ConnectorActionResult(
                success = res.success,
                summary = res.message,
                items = res.tools.map { "${it.name}: ${it.description.ifBlank { "Vosita" }}" }
            )
        }
    }

    fun removeMcpServer(id: String) {
        viewModelScope.launch { preferences.removeMcpServer(id) }
    }

    private fun runConnectorAction(block: suspend () -> ConnectorActionResult) {
        if (draft.value.isConnectorBusy) return
        draft.value = draft.value.copy(isConnectorBusy = true)
        viewModelScope.launch {
            val res = try {
                block()
            } catch (e: Exception) {
                ConnectorActionResult(false, "Xatolik", e.localizedMessage ?: "Bajarilmadi")
            }
            draft.value = draft.value.copy(isConnectorBusy = false, connectorActionResult = res)
        }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoSpeak(enabled) }
    }

    fun setSpeedPreference(speed: SpeedPreference) {
        viewModelScope.launch { preferences.setSpeedPreference(speed) }
    }

    fun selectProvider(provider: AiProvider) {
        viewModelScope.launch {
            preferences.setProviderAndModel(provider)
            draft.value = draft.value.copy(
                connectionTestResult = null,
                discoveredModels = emptyList()
            )
        }
    }

    fun selectModel(model: String) {
        viewModelScope.launch { preferences.setSelectedModel(model) }
    }

    fun saveProviderApiKey(provider: AiProvider, apiKey: String) {
        viewModelScope.launch {
            preferences.setProviderApiKey(provider, apiKey)
            if (provider == AiProvider.AUTO_API && apiKey.isNotBlank()) {
                detectAutoApi(apiKey, uiState.value.settings.autoDetectedBaseUrl)
            }
        }
    }

    fun detectAutoApi(apiKey: String, hintUrl: String = "") {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            draft.value = draft.value.copy(
                connectionTestResult = ConnectionTestResult(false, 0L, "Avval API kalitni kiriting.")
            )
            return
        }
        if (draft.value.isDiscoveringModels) return
        draft.value = draft.value.copy(isDiscoveringModels = true, connectionTestResult = null)
        viewModelScope.launch {
            try {
                preferences.setProviderApiKey(AiProvider.AUTO_API, cleanKey)
                val detected = AutoApiDetector.detectAndProbe(cleanKey, hintUrl)
                preferences.saveAutoApiDetection(
                    baseUrl = detected.baseUrl,
                    protocol = detected.protocol,
                    label = detected.detectedLabel,
                    model = detected.suggestedModel.ifBlank { null }
                )
                draft.value = draft.value.copy(
                    isDiscoveringModels = false,
                    discoveredModels = detected.discoveredModels,
                    connectionTestResult = ConnectionTestResult(
                        success = detected.verifiedLive || detected.baseUrl.isNotBlank(),
                        latencyMs = 0L,
                        message = buildString {
                            append(detected.detectedLabel)
                            append(" (${detected.protocol})")
                            if (detected.baseUrl.isNotBlank()) append(" • ${detected.baseUrl}")
                            if (detected.discoveredModels.isNotEmpty()) append(" • ${detected.discoveredModels.size} model")
                            if (detected.statusMessage.isNotBlank()) append("\n${detected.statusMessage}")
                        }
                    )
                )
            } catch (e: Exception) {
                draft.value = draft.value.copy(
                    isDiscoveringModels = false,
                    connectionTestResult = ConnectionTestResult(
                        false,
                        0L,
                        e.localizedMessage ?: "URL va modellarni aniqlab bo'lmadi"
                    )
                )
            }
        }
    }

    fun saveCustomBaseUrl(baseUrl: String) {
        viewModelScope.launch { preferences.setCustomBaseUrl(baseUrl) }
    }

    fun saveAndTestManualApi(
        baseUrl: String,
        protocol: String,
        model: String,
        apiKey: String
    ) {
        val cleanUrl = baseUrl.trim()
        val cleanProto = protocol.trim().uppercase().ifBlank { "OPENAI" }
        val cleanModel = model.trim()
        val cleanKey = apiKey.trim()

        if (!cleanUrl.startsWith("http://", ignoreCase = true) && !cleanUrl.startsWith("https://", ignoreCase = true)) {
            draft.value = draft.value.copy(
                connectionTestResult = ConnectionTestResult(
                    false,
                    0L,
                    "Base URL http:// yoki https:// bilan boshlanishi kerak."
                )
            )
            return
        }
        if (cleanModel.isBlank()) {
            draft.value = draft.value.copy(
                connectionTestResult = ConnectionTestResult(
                    false,
                    0L,
                    "Model nomini kiriting (masalan: gpt-4o-mini, claude-sonnet-4-20250514)."
                )
            )
            return
        }
        if (draft.value.isTestingConnection) return

        draft.value = draft.value.copy(isTestingConnection = true, connectionTestResult = null)
        viewModelScope.launch {
            preferences.saveManualApiConfig(
                baseUrl = cleanUrl,
                protocol = cleanProto,
                model = cleanModel,
                apiKey = cleanKey
            )
            val snapshot = preferences.currentSettingsSnapshot().copy(
                selectedProvider = AiProvider.CUSTOM_OPENAI,
                customBaseUrl = cleanUrl,
                customProtocol = cleanProto,
                selectedModel = cleanModel,
                apiKeysByProvider = uiState.value.settings.apiKeysByProvider + (AiProvider.CUSTOM_OPENAI.id to cleanKey)
            )
            val res = try {
                agentEngine.testConnection(snapshot)
            } catch (e: Exception) {
                ConnectionTestResult(false, 0L, e.localizedMessage ?: "Ulanish xatosi")
            }
            draft.value = draft.value.copy(
                isTestingConnection = false,
                connectionTestResult = res
            )
        }
    }

    fun setFallbackToKeyless(enabled: Boolean) {
        viewModelScope.launch { preferences.setFallbackToKeyless(enabled) }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch { preferences.setAppLanguage(language) }
    }

    fun setTeamModeEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setTeamModeEnabled(enabled) }
    }

    fun setTokenLimit(limit: Long) {
        viewModelScope.launch { preferences.setTokenLimit(limit) }
    }

    fun resetTokenUsage() {
        viewModelScope.launch { preferences.resetTokenUsage() }
    }

    fun saveTtsSettings(
        mode: TtsEngineMode,
        elevenLabsKey: String,
        elevenLabsVoiceId: String,
        openAiBaseUrl: String,
        openAiKey: String,
        geminiTtsVoice: String = "Kore"
    ) {
        viewModelScope.launch {
            preferences.setTtsSettings(
                mode = mode,
                elevenLabsKey = elevenLabsKey,
                elevenLabsVoiceId = elevenLabsVoiceId,
                openAiTtsBaseUrl = openAiBaseUrl,
                openAiTtsKey = openAiKey,
                geminiTtsVoice = geminiTtsVoice
            )
        }
    }

    fun saveMorningBriefingConfig(
        enabled: Boolean,
        newsEnabled: Boolean,
        time: String,
        city: String
    ) {
        viewModelScope.launch {
            preferences.setMorningBriefingConfig(enabled, newsEnabled, time, city)
            MorningBriefingManager.scheduleDailyBriefing(appContext, time, enabled)
        }
    }

    fun generateMorningBriefingNow(onComplete: (String) -> Unit = {}) {
        if (draft.value.isBriefingLoading) return
        draft.value = draft.value.copy(isBriefingLoading = true)
        viewModelScope.launch {
            try {
                MorningBriefingManager.generateAndSaveBriefing(appContext, preferences)
                onComplete("Kunlik brifing yangilandi.")
            } catch (e: Exception) {
                Log.e(TAG, "Briefing generation failed", e)
                onComplete("Brifing yaratishda xatolik: ${e.localizedMessage ?: "Tarmoq xatosi"}")
            } finally {
                draft.value = draft.value.copy(isBriefingLoading = false)
            }
        }
    }

    fun testProviderConnection() {
        if (draft.value.isTestingConnection) return
        draft.value = draft.value.copy(isTestingConnection = true, connectionTestResult = null)
        viewModelScope.launch {
            val result = agentEngine.testConnection(uiState.value.settings)
            draft.value = draft.value.copy(
                isTestingConnection = false,
                connectionTestResult = result
            )
        }
    }

    fun discoverProviderModels() {
        if (draft.value.isDiscoveringModels) return
        draft.value = draft.value.copy(isDiscoveringModels = true)
        viewModelScope.launch {
            try {
                val models = agentEngine.discoverModels(uiState.value.settings)
                draft.value = draft.value.copy(
                    isDiscoveringModels = false,
                    discoveredModels = models,
                    connectionTestResult = ConnectionTestResult(true, 0L, "${models.size} ta model yuklandi")
                )
            } catch (e: Exception) {
                draft.value = draft.value.copy(
                    isDiscoveringModels = false,
                    connectionTestResult = ConnectionTestResult(false, 0L, e.localizedMessage ?: "Modellarni yuklab bo'lmadi")
                )
            }
        }
    }

    fun switchToKeylessAndRetry() {
        val failed = draft.value.lastFailedPrompt
        viewModelScope.launch {
            preferences.setProviderAndModel(AiProvider.COREX_KEYLESS, AiProvider.COREX_KEYLESS.defaultModel)
            draft.value = draft.value.copy(
                generationState = GenerationUiState.Idle,
                lastFailedPrompt = null
            )
            if (!failed.isNullOrBlank()) {
                sendMessage(promptOverride = failed)
            }
        }
    }

    fun generateMediaImageInChat(prompt: String, aspectRatio: String) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) return
        val current = uiState.value
        val sourceImage = current.pendingImagePath
        activeGenerationJob?.cancel()
        draft.value = draft.value.copy(
            activeTab = MainTab.CHAT,
            pendingImagePath = null,
            generationState = GenerationUiState.Thinking("Rasm yaratilmoqda...")
        )
        activeGenerationJob = viewModelScope.launch {
            try {
                val sessionId = current.activeSessionId ?: repository.createSession(
                    title = "Rasm: ${cleanPrompt.take(32)}",
                    modeKey = UnifiedAgentBrain.MODE_KEY,
                    projectId = current.activeProject?.id
                ).also { newId -> draft.value = draft.value.copy(activeSessionId = newId) }

                repository.insertMessage(
                    sessionId = sessionId,
                    role = "user",
                    text = "Rasm yarat: $cleanPrompt",
                    imagePath = sourceImage
                )

                val openAiKey = current.settings.apiKeysByProvider[AiProvider.OPENAI.id].orEmpty()
                val res = KeylessMediaGenerators.generateOrEditImageKeyless(
                    context = appContext,
                    prompt = cleanPrompt,
                    sourceImagePath = sourceImage,
                    aspectHint = aspectRatio,
                    openAiFallbackKey = openAiKey
                )
                if (res.success && res.filePath != null) {
                    repository.insertMessage(
                        sessionId = sessionId,
                        role = "model",
                        text = "**${res.message}**\n\nTavsif: _${cleanPrompt}_",
                        imagePath = res.filePath
                    )
                    draft.value = draft.value.copy(generationState = GenerationUiState.Idle)
                } else {
                    draft.value = draft.value.copy(
                        generationState = GenerationUiState.Error(res.message)
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                draft.value = draft.value.copy(
                    generationState = GenerationUiState.Error(e.localizedMessage ?: "Rasm yaratishda xato")
                )
            }
        }
    }

    fun generateMediaFileInChat(filename: String, format: String, title: String, content: String) {
        if (content.isBlank() && title.isBlank()) return
        val current = uiState.value
        activeGenerationJob?.cancel()
        draft.value = draft.value.copy(
            activeTab = MainTab.CHAT,
            generationState = GenerationUiState.Thinking("${format.uppercase()} fayl yaratilmoqda...")
        )
        activeGenerationJob = viewModelScope.launch {
            try {
                val safeTitle = title.ifBlank { "CoreX Hujjat" }
                val sessionId = current.activeSessionId ?: repository.createSession(
                    title = "Fayl: ${safeTitle.take(32)}",
                    modeKey = UnifiedAgentBrain.MODE_KEY,
                    projectId = current.activeProject?.id
                ).also { newId -> draft.value = draft.value.copy(activeSessionId = newId) }

                repository.insertMessage(
                    sessionId = sessionId,
                    role = "user",
                    text = "Fayl yarat (${format.uppercase()}): $safeTitle"
                )

                val res = KeylessMediaGenerators.createExportFile(
                    context = appContext,
                    filename = filename.ifBlank { "corex_hujjat" },
                    format = format,
                    title = safeTitle,
                    content = content.ifBlank { safeTitle }
                )
                if (res.success && res.filePath != null) {
                    repository.insertMessage(
                        sessionId = sessionId,
                        role = "model",
                        text = "**${res.message}**\n\nQuyidagi tugmalar orqali faylni qurilmangizga saqlashingiz, ochishingiz yoki ulashishingiz mumkin.",
                        attachmentPath = res.filePath,
                        attachmentName = res.displayName,
                        attachmentMimeType = res.mimeType
                    )
                    draft.value = draft.value.copy(generationState = GenerationUiState.Idle)
                } else {
                    draft.value = draft.value.copy(
                        generationState = GenerationUiState.Error(res.message)
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                draft.value = draft.value.copy(
                    generationState = GenerationUiState.Error(e.localizedMessage ?: "Fayl yaratishda xato")
                )
            }
        }
    }

    fun generateMediaVideoInChat(
        title: String,
        scenesInput: String,
        orientation: String,
        generateAiVisuals: Boolean
    ) {
        val safeTitle = title.ifBlank { "CoreX Video" }
        val current = uiState.value
        val sourceImage = current.pendingImagePath
        activeGenerationJob?.cancel()
        draft.value = draft.value.copy(
            activeTab = MainTab.CHAT,
            pendingImagePath = null,
            generationState = GenerationUiState.Thinking("MP4 video kodlanmoqda...")
        )
        activeGenerationJob = viewModelScope.launch {
            try {
                val sessionId = current.activeSessionId ?: repository.createSession(
                    title = "Video: ${safeTitle.take(32)}",
                    modeKey = UnifiedAgentBrain.MODE_KEY,
                    projectId = current.activeProject?.id
                ).also { newId -> draft.value = draft.value.copy(activeSessionId = newId) }

                repository.insertMessage(
                    sessionId = sessionId,
                    role = "user",
                    text = "Video yarat: $safeTitle",
                    imagePath = sourceImage
                )

                val scenes = KeylessMediaGenerators.parseVideoScenesInput(scenesInput, safeTitle)
                    .mapIndexed { idx, scene ->
                        if (idx == 0 && scene.backgroundImagePath == null && sourceImage != null) {
                            scene.copy(backgroundImagePath = sourceImage)
                        } else {
                            scene
                        }
                    }

                val res = KeylessMediaGenerators.createMp4Video(
                    context = appContext,
                    title = safeTitle,
                    scenes = scenes,
                    orientation = orientation,
                    generateAiVisuals = generateAiVisuals
                )
                if (res.success && res.filePath != null) {
                    repository.insertMessage(
                        sessionId = sessionId,
                        role = "model",
                        text = "**${res.message}**\n\nVideoni shu yerning o'zida tomosha qilishingiz yoki galereyaga saqlashingiz mumkin.",
                        attachmentPath = res.filePath,
                        attachmentName = res.displayName,
                        attachmentMimeType = res.mimeType
                    )
                    draft.value = draft.value.copy(generationState = GenerationUiState.Idle)
                } else {
                    draft.value = draft.value.copy(
                        generationState = GenerationUiState.Error(res.message)
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                draft.value = draft.value.copy(
                    generationState = GenerationUiState.Error(e.localizedMessage ?: "Video yaratishda xato")
                )
            }
        }
    }

    fun addReminder(title: String, minutesFromNow: Int, notes: String) {
        if (title.isBlank()) return
        val triggerAt = System.currentTimeMillis() + minutesFromNow.coerceAtLeast(1).toLong() * 60_000L
        viewModelScope.launch {
            val id = repository.addReminder(title, notes, triggerAt)
            cloudSyncRepository.syncReminder(
                localReminderId = id,
                title = title.trim(),
                notes = notes.trim(),
                triggerAtMillis = triggerAt,
                completed = false
            )
        }
    }

    fun toggleReminderCompleted(id: Long, completed: Boolean) {
        viewModelScope.launch {
            repository.toggleReminderCompleted(id, completed)
            repository.getReminder(id)?.let { item ->
                cloudSyncRepository.syncReminder(
                    localReminderId = item.id,
                    title = item.title,
                    notes = item.notes,
                    triggerAtMillis = item.triggerAtMillis,
                    completed = completed
                )
            }
        }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch {
            repository.deleteReminder(id)
            cloudSyncRepository.deleteReminder(id)
        }
    }

    fun syncAllLocalToCloud() {
        if (draft.value.isCloudSyncing) return
        draft.value = draft.value.copy(isCloudSyncing = true, cloudSyncStatusMessage = null)
        viewModelScope.launch {
            val current = uiState.value
            val user = Firebase.auth.currentUser
            var errors = 0

            val profileRes = cloudSyncRepository.ensureUserProfile(
                displayName = user?.displayName ?: "CoreX User",
                email = user?.email,
                preferredProvider = current.settings.selectedProvider.name,
                preferredModel = current.settings.selectedModel,
                totalTokens = current.settings.totalTokens
            )
            if (profileRes.isFailure) errors++

            val sessions = repository.getSessionsSnapshot()
            for (sess in sessions) {
                val msgs = repository.getMessagesSnapshot(sess.id)
                val res = cloudSyncRepository.syncSession(
                    localSessionId = sess.id,
                    title = sess.title,
                    modeKey = sess.modeKey,
                    messageCount = msgs.size,
                    lastPreview = msgs.lastOrNull()?.text.orEmpty()
                )
                if (res.isFailure) errors++
            }

            val memories = repository.getLatestMemoryFacts()
            for (mem in memories) {
                val res = cloudSyncRepository.syncMemory(mem.id, mem.category, mem.content)
                if (res.isFailure) errors++
            }

            val reminders = repository.getRemindersSnapshot()
            for (rem in reminders) {
                val res = cloudSyncRepository.syncReminder(
                    localReminderId = rem.id,
                    title = rem.title,
                    notes = rem.notes,
                    triggerAtMillis = rem.triggerAtMillis,
                    completed = rem.isCompleted
                )
                if (res.isFailure) errors++
            }

            val status = if (errors == 0) {
                "Bulutga saqlandi: ${sessions.size} suhbat, ${memories.size} xotira, ${reminders.size} eslatma."
            } else {
                "Sinxronlashda $errors ta yozuvda xato yuz berdi."
            }
            draft.value = draft.value.copy(
                isCloudSyncing = false,
                cloudSyncStatusMessage = status
            )
        }
    }

    fun signOut(context: Context) {
        activeGenerationJob?.cancel()
        val cm = CredentialManager.create(context)
        signOutFromFirebase(cm, viewModelScope)
    }

    fun setKeylessWebSearch(enabled: Boolean) {
        viewModelScope.launch { preferences.setKeylessWebSearch(enabled) }
    }

    fun saveTavilyApiKey(key: String) {
        viewModelScope.launch { preferences.setTavilyApiKey(key) }
    }

    fun addBlockedApp(keyword: String) {
        viewModelScope.launch { preferences.addBlockedAppKeyword(keyword) }
    }

    fun removeBlockedApp(keyword: String) {
        viewModelScope.launch { preferences.removeBlockedAppKeyword(keyword) }
    }

    fun resetBlockedApps() {
        viewModelScope.launch { preferences.resetBlockedAppDefaults() }
    }

    fun clearBlockedLogs() {
        viewModelScope.launch { preferences.clearBlockedLogs() }
    }

    fun exportBackupToUri(context: Context, uri: Uri, onComplete: (String) -> Unit) {
        viewModelScope.launch {
            val resultMessage = try {
                val json = repository.exportBackupJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { os ->
                        os.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Faylga yozib bo'lmadi")
                }
                "Zaxira nusxa muvaffaqiyatli saqlandi."
            } catch (e: Exception) {
                Log.e(TAG, "Backup export failed", e)
                "Zaxira saqlashda xatolik: ${e.localizedMessage ?: "Noma'lum"}"
            }
            onComplete(resultMessage)
        }
    }

    fun importBackupFromUri(context: Context, uri: Uri, onComplete: (String) -> Unit) {
        viewModelScope.launch {
            val resultMessage = try {
                val raw = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { ins ->
                        ins.readBytes().toString(Charsets.UTF_8)
                    } ?: error("Faylni o'qib bo'lmadi")
                }
                val summary = repository.importBackupJson(raw)
                "Tiklandi: ${summary.sessionsCount} suhbat, ${summary.messagesCount} xabar, ${summary.memoryCount} xotira, ${summary.remindersCount} eslatma."
            } catch (e: Exception) {
                Log.e(TAG, "Backup import failed", e)
                "Tiklashda xatolik: ${e.localizedMessage ?: "Noto'g'ri JSON fayl"}"
            }
            onComplete(resultMessage)
        }
    }

    override fun onCleared() {
        super.onCleared()
        ScreenAgentOverlayController.hide()
        ScreenAgentBridge.stopAutoWatch()
        voiceController.release()
    }

    private fun buildSessionTitle(prompt: String, hasImage: Boolean, fileName: String?): String {
        val clean = prompt.replace("\n", " ").trim()
        return when {
            clean.isNotBlank() -> clean.take(42) + if (clean.length > 42) "..." else ""
            hasImage -> "Skrinshot va rasm tahlili"
            !fileName.isNullOrBlank() -> fileName.take(40)
            else -> "Yangi suhbat"
        }
    }

    private data class RepoBundle(
        val projects: List<ProjectEntity>,
        val sessions: List<ChatSessionEntity>,
        val memoryFacts: List<MemoryFactEntity>,
        val reminders: List<ReminderEntity>
    )

    private data class CoreDataBundle(
        val projects: List<ProjectEntity>,
        val sessions: List<ChatSessionEntity>,
        val memoryFacts: List<MemoryFactEntity>,
        val reminders: List<ReminderEntity>,
        val settings: UserSettings,
        val voiceState: VoiceState,
        val cloudCount: Int,
        val cloudError: String?
    )

    class Factory(
        private val container: AppContainer,
        private val currentUserId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChatViewModel(
                appContext = container.appContext,
                repository = container.chatRepository,
                preferences = container.preferencesRepository,
                agentEngine = container.agentEngine,
                voiceController = container.voiceController,
                cloudSyncRepository = container.cloudSyncRepository,
                currentUserId = currentUserId
            ) as T
        }
    }
}

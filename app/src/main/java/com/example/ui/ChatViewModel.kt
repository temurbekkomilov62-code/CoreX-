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
import com.example.ai.AgentWorkspace
import com.example.ai.AiProvider
import com.example.ai.AutoApiDetector
import com.example.ai.ConnectionTestResult
import com.example.ai.CustomSkillItem
import com.example.ai.ExecutionTarget
import com.example.ai.FileDiffEntry
import com.example.ai.FreebuffCatalog
import com.example.ai.GeminiAgentEngine
import com.example.ai.PendingApprovalAction
import com.example.ai.QueuedChatMessage
import com.example.ai.UnifiedAgentBrain
import com.example.ai.WorkspaceCheckpoint
import com.example.ai.WorkspaceFileInfo
import com.example.ai.computeWorkspaceDiff
import com.example.notifications.TaskNotificationHelper
import com.example.terminal.OpenCodeClient
import com.example.terminal.TerminalExecutor
import java.io.File
import org.json.JSONObject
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
import com.example.firebase.switchGoogleAccount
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
    val pendingAttachments: List<ChatRepository.SavedAttachment> = emptyList(),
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
    val cloudSyncStatusMessage: String? = null,
    val queuedMessages: List<QueuedChatMessage> = emptyList(),
    val activeGoal: String = "",
    val activeSubagentMode: String = "",
    val workspaceFiles: List<WorkspaceFileInfo> = emptyList(),
    val agentsMdContent: String = "",
    val canRedo: Boolean = false,
    val showWorkspaceInspector: Boolean = false,
    val workspaceInspectorInitialTab: Int = 0,
    val customSkills: List<CustomSkillItem> = emptyList(),
    val checkpoints: List<WorkspaceCheckpoint> = emptyList(),
    val diffEntries: List<FileDiffEntry> = emptyList(),
    val claudeMdContent: String = "",
    val pendingApproval: PendingApprovalAction? = null,
    val showLiveHub: Boolean = false,
    val liveHubInitialTab: Int = 0,
    val liveHubInitialUrl: String = "https://www.google.com",
    val liveHubInitialQuery: String = "",
    val showStudioSheet: Boolean = false,
    val studioInitialTab: Int = 0,
    val studioInitialPrompt: String = ""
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
    val pendingAttachments: List<ChatRepository.SavedAttachment> = emptyList(),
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
    val cloudSyncStatusMessage: String? = null,
    val queuedMessages: List<QueuedChatMessage> = emptyList(),
    val activeGoal: String = "",
    val activeSubagentMode: String = "",
    val workspaceFiles: List<WorkspaceFileInfo> = emptyList(),
    val agentsMdContent: String = "",
    val canRedo: Boolean = false,
    val showWorkspaceInspector: Boolean = false,
    val workspaceInspectorInitialTab: Int = 0,
    val customSkills: List<CustomSkillItem> = emptyList(),
    val checkpoints: List<WorkspaceCheckpoint> = emptyList(),
    val diffEntries: List<FileDiffEntry> = emptyList(),
    val claudeMdContent: String = "",
    val pendingApproval: PendingApprovalAction? = null,
    val showLiveHub: Boolean = false,
    val liveHubInitialTab: Int = 0,
    val liveHubInitialUrl: String = "https://www.google.com",
    val liveHubInitialQuery: String = "",
    val showStudioSheet: Boolean = false,
    val studioInitialTab: Int = 0,
    val studioInitialPrompt: String = ""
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
            pendingAttachments = d.pendingAttachments,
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
            cloudSyncStatusMessage = d.cloudSyncStatusMessage,
            queuedMessages = d.queuedMessages,
            activeGoal = d.activeGoal,
            activeSubagentMode = d.activeSubagentMode,
            workspaceFiles = d.workspaceFiles,
            agentsMdContent = d.agentsMdContent,
            canRedo = d.canRedo,
            showWorkspaceInspector = d.showWorkspaceInspector,
            workspaceInspectorInitialTab = d.workspaceInspectorInitialTab,
            customSkills = d.customSkills,
            checkpoints = d.checkpoints,
            diffEntries = d.diffEntries,
            claudeMdContent = d.claudeMdContent,
            pendingApproval = d.pendingApproval,
            showLiveHub = d.showLiveHub,
            liveHubInitialTab = d.liveHubInitialTab,
            liveHubInitialUrl = d.liveHubInitialUrl,
            liveHubInitialQuery = d.liveHubInitialQuery,
            showStudioSheet = d.showStudioSheet,
            studioInitialTab = d.studioInitialTab,
            studioInitialPrompt = d.studioInitialPrompt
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
            refreshWorkspaceState()
            val user = Firebase.auth.currentUser
            if (user != null) {
                preferences.recordRecentGoogleAccount(
                    uid = user.uid,
                    displayName = user.displayName ?: "CoreX User",
                    email = user.email.orEmpty()
                )
            }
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

    private var redoStack: List<ChatMessageEntity> = emptyList()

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
            pendingAttachments = emptyList(),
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
        attachDocumentUris(listOf(uri))
    }

    fun attachDocumentUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val currentList = draft.value.pendingAttachments.toMutableList()
            val maxFiles = 9
            var rejectedSize = 0
            var rejectedCount = 0
            for (uri in uris) {
                if (currentList.size >= maxFiles) {
                    rejectedCount++
                    continue
                }
                val saved = repository.persistDocumentAttachment(uri)
                if (saved != null) {
                    currentList.add(saved)
                } else {
                    rejectedSize++
                }
            }
            draft.value = draft.value.copy(
                pendingAttachments = currentList,
                pendingAttachment = currentList.firstOrNull(),
                generationState = when {
                    rejectedSize > 0 -> GenerationUiState.Error("$rejectedSize ta fayl o'qilmadi yoki hajmi 25 MB dan katta.")
                    rejectedCount > 0 -> GenerationUiState.Error("Bir xabarda ko'pi bilan 9 ta fayl biriktirish mumkin.")
                    else -> draft.value.generationState
                }
            )
        }
    }

    fun removePendingAttachment(path: String) {
        val updated = draft.value.pendingAttachments.filterNot { it.path == path }
        draft.value = draft.value.copy(
            pendingAttachments = updated,
            pendingAttachment = updated.firstOrNull()
        )
    }

    fun clearPendingImage() {
        draft.value = draft.value.copy(pendingImagePath = null)
    }

    fun clearPendingAttachment() {
        draft.value = draft.value.copy(pendingAttachment = null, pendingAttachments = emptyList())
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

    fun runSlashCommand(command: String) {
        draft.value = draft.value.copy(composerText = "")
        handleSlashCommand(command, clearComposer = true)
    }

    fun sendMessage(promptOverride: String? = null) {
        val current = uiState.value
        val promptText = (promptOverride ?: current.composerText).trim()
        val imagePath = current.pendingImagePath
        val allAttachments = current.pendingAttachments.ifEmpty { listOfNotNull(current.pendingAttachment) }
        val attachment = allAttachments.firstOrNull()

        if (promptText.isBlank() && imagePath == null && attachment == null) return

        // Inline !cmd or /bash cmd execution inside chat stream
        if (imagePath == null && attachment == null) {
            if (promptText.startsWith("!") && promptText.length > 1) {
                val cmd = promptText.removePrefix("!").trim()
                if (promptOverride == null) draft.value = draft.value.copy(composerText = "")
                executeInlineBash(cmd)
                return
            }
            if (promptText.startsWith("/")) {
                if (handleSlashCommand(promptText, clearComposer = promptOverride == null)) {
                    return
                }
            }
            if (handleNaturalLanguageShortcut(promptText, clearComposer = promptOverride == null)) {
                return
            }
        }
        viewModelScope.launch {
            preferences.awardXp(5, "first_chat")
        }

        val isBusy = current.generationState is GenerationUiState.Thinking ||
            current.generationState is GenerationUiState.Streaming
        if (isBusy) {
            if (promptText.isNotBlank() && imagePath == null && attachment == null) {
                val updatedQueue = draft.value.queuedMessages + QueuedChatMessage(text = promptText)
                draft.value = draft.value.copy(
                    queuedMessages = updatedQueue,
                    composerText = if (promptOverride == null) "" else current.composerText
                )
            }
            return
        }

        // Detect explicit @subagent handle at start or inside message to highlight active mode
        val matchedSubagent = FreebuffCatalog.subagents.firstOrNull { sub ->
            promptText.contains("@${sub.handle}", ignoreCase = true)
        }
        redoStack = emptyList()

        draft.value = draft.value.copy(
            composerText = if (promptOverride == null) "" else current.composerText,
            pendingImagePath = null,
            pendingAttachment = null,
            pendingAttachments = emptyList(),
            generationState = GenerationUiState.Thinking(
                if (matchedSubagent != null) "@${matchedSubagent.handle} ishlamoqda..." else "CoreX ishlamoqda..."
            ),
            lastFailedPrompt = null,
            canRedo = false,
            activeSubagentMode = matchedSubagent?.handle ?: draft.value.activeSubagentMode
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
                    promptText.isNotBlank() && allAttachments.size > 1 -> "$promptText\n\n📎 (${allAttachments.size} ta fayl): ${allAttachments.joinToString(", ") { it.displayName }}"
                    promptText.isNotBlank() -> promptText
                    imagePath != null -> "Rasm tahlili"
                    allAttachments.size > 1 -> "Fayllar tahlili (${allAttachments.size} ta): ${allAttachments.joinToString(", ") { it.displayName }}"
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

                val multiFileContext = if (allAttachments.size > 1) {
                    buildString {
                        append("\n\nQO'SHIMCHA BIRIKTIRILGAN FAYLLAR (${allAttachments.size - 1} ta):\n")
                        allAttachments.drop(1).forEach { extra ->
                            val kb = (extra.sizeBytes / 1024L).coerceAtLeast(1L)
                            append("\n--- ${extra.displayName} (${extra.mimeType}, ${kb} KB) ---\n")
                            val isTextLike = extra.mimeType.startsWith("text/") ||
                                extra.displayName.endsWith(".md", true) ||
                                extra.displayName.endsWith(".json", true) ||
                                extra.displayName.endsWith(".csv", true) ||
                                extra.displayName.endsWith(".kt", true) ||
                                extra.displayName.endsWith(".py", true) ||
                                extra.displayName.endsWith(".js", true) ||
                                extra.displayName.endsWith(".html", true) ||
                                extra.displayName.endsWith(".xml", true)
                            if (isTextLike && extra.sizeBytes <= 512_000L) {
                                val text = runCatching { File(extra.path).readText().take(4_000) }.getOrDefault("")
                                if (text.isNotBlank()) append(text).append('\n')
                            }
                        }
                    }
                } else ""

                executeAgentReply(
                    sessionId = sessionId,
                    currentSettings = current.settings,
                    activeProject = current.activeProject,
                    historyBefore = historyBefore,
                    promptText = promptText + multiFileContext,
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

        val agentsMdBlock = draft.value.agentsMdContent.trim().takeIf { it.isNotBlank() }
            ?.let { "\n\nLOYIHA QOIDALARI (AGENTS.md):\n${it.take(3500)}" }
            .orEmpty()

        val claudeMdBlock = draft.value.claudeMdContent.trim().takeIf { it.isNotBlank() }
            ?.let { "\n\nLOYIHA QOIDALARI (CLAUDE.md):\n${it.take(3500)}" }
            .orEmpty()

        val goalBlock = draft.value.activeGoal.trim().takeIf { it.isNotBlank() }
            ?.let { "\n\nFAOL MAQSAD (/goal): $it\nJavobing shu maqsadga erishishga qaratilsin." }
            .orEmpty()

        val activeModeHandle = draft.value.activeSubagentMode.ifBlank {
            FreebuffCatalog.subagents.firstOrNull { promptText.contains("@${it.handle}", ignoreCase = true) }?.handle.orEmpty()
        }
        val subagentBlock = FreebuffCatalog.subagents
            .firstOrNull { it.handle.equals(activeModeHandle, ignoreCase = true) }
            ?.let { "\n\n${it.systemDirective}" }
            .orEmpty()

        val target = ExecutionTarget.fromName(currentSettings.executionTarget)
        val teamBlock = if (target == ExecutionTarget.MULTI_AGENT) {
            "\n\nKO'P AGENTLI (FREEBUFF) REJIM: Masala yechimida @planner (qisqa reja), @editor (aniq kod/yechim) va @reviewer (xato/xavfsizlik tekshiruvi) bosqichlarini qo'lla."
        } else {
            ""
        }

        val referencedFilesBlock = Regex("@file:([\\w./-]+)")
            .findAll(promptText)
            .map { it.groupValues[1] }
            .distinct()
            .take(3)
            .mapNotNull { relPath ->
                AgentWorkspace.readFile(appContext, relPath, maxChars = 4000).getOrNull()?.let { content ->
                    "\n\n[WORKSPACE FAYL: $relPath]\n$content"
                }
            }
            .joinToString("")

        val customSkillsBlock = Regex("/skill:([a-zA-Z0-9_-]+)")
            .findAll(promptText)
            .map { it.groupValues[1].lowercase() }
            .distinct()
            .take(3)
            .mapNotNull { slug ->
                AgentWorkspace.readFile(appContext, ".agents/skills/$slug/SKILL.md", maxChars = 4000).getOrNull()?.let { content ->
                    "\n\n[CUSTOM SKILL /skill:$slug]\n$content"
                }
            }
            .joinToString("")

        val customInstructions = baseInstructions + watchedScreenBlock + agentsMdBlock + claudeMdBlock + goalBlock + subagentBlock + teamBlock + referencedFilesBlock + customSkillsBlock

        if (currentSettings.hooksEnabled && currentSettings.preToolHook.isNotBlank()) {
            val workDir = File(appContext.filesDir, "agent_workspace").apply { mkdirs() }
            TerminalExecutor.executeCommand(command = currentSettings.preToolHook, workingDir = workDir, timeoutMs = 5_000L)
        }

        if (target == ExecutionTarget.OPENCODE_CLOUD &&
            currentSettings.openCodeEnabled &&
            currentSettings.openCodeEndpoint.isNotBlank()
        ) {
            draft.value = draft.value.copy(
                generationState = GenerationUiState.Thinking("OpenCode AI orqali bajarilmoqda...")
            )
            val openCodeResult = OpenCodeClient.sendPrompt(
                prompt = buildString {
                    if (agentsMdBlock.isNotBlank()) append(agentsMdBlock.trim()).append("\n\n")
                    if (claudeMdBlock.isNotBlank()) append(claudeMdBlock.trim()).append("\n\n")
                    if (goalBlock.isNotBlank()) append(goalBlock.trim()).append("\n\n")
                    if (subagentBlock.isNotBlank()) append(subagentBlock.trim()).append("\n\n")
                    append(promptText)
                },
                endpoint = currentSettings.openCodeEndpoint,
                apiKey = currentSettings.openCodeApiKey,
                preferredModel = currentSettings.selectedModel.takeIf { it.contains("code", ignoreCase = true) }.orEmpty()
            )
            val ocText = if (openCodeResult.exitCode == 0) {
                openCodeResult.output
            } else {
                "⚠️ OpenCode ulanishida xato: ${openCodeResult.errorOutput.ifBlank { "nomalum xato" }}"
            }
            repository.insertMessage(
                sessionId = sessionId,
                role = "model",
                text = ocText
            )
            draft.value = draft.value.copy(generationState = GenerationUiState.Idle)
            drainNextQueuedMessage()
            return
        }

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

        if (currentSettings.hooksEnabled && currentSettings.postToolHook.isNotBlank()) {
            val workDir = File(appContext.filesDir, "agent_workspace").apply { mkdirs() }
            TerminalExecutor.executeCommand(command = currentSettings.postToolHook, workingDir = workDir, timeoutMs = 5_000L)
        }

        TaskNotificationHelper.notifyTaskComplete(
            context = appContext,
            title = "CoreX javob berdi",
            preview = finalText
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
        drainNextQueuedMessage()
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

    fun setUiScale(scale: Float) {
        viewModelScope.launch { preferences.setUiScale(scale) }
    }

    fun setExecutionTarget(target: ExecutionTarget) {
        viewModelScope.launch { preferences.setExecutionTarget(target.name) }
    }

    fun toggleWorkspaceInspector(show: Boolean, initialTab: Int = 0) {
        draft.value = draft.value.copy(
            showWorkspaceInspector = show,
            workspaceInspectorInitialTab = if (show) initialTab else draft.value.workspaceInspectorInitialTab
        )
        if (show) refreshWorkspaceState()
    }

    fun refreshWorkspaceState() {
        viewModelScope.launch(Dispatchers.IO) {
            val files = AgentWorkspace.listFiles(appContext)
            val agentsMd = AgentWorkspace.readFile(appContext, "AGENTS.md").getOrDefault("")
            val claudeMd = AgentWorkspace.readFile(appContext, "CLAUDE.md").getOrDefault("")
            val skills = files
                .filter { it.name.startsWith(".agents/skills/") && it.name.endsWith("/SKILL.md") }
                .mapNotNull { info ->
                    val slug = info.name.removePrefix(".agents/skills/").removeSuffix("/SKILL.md").trim()
                    val body = AgentWorkspace.readFile(appContext, info.name, maxChars = 8_000).getOrNull().orEmpty()
                    if (slug.isBlank()) null else CustomSkillItem(slug = slug, path = info.name, content = body)
                }

            val currentSnapshot = files
                .filter { it.sizeBytes <= 64_000L }
                .take(40)
                .mapNotNull { info ->
                    AgentWorkspace.readFile(appContext, info.name, maxChars = 8_000).getOrNull()?.let { info.name to it }
                }
                .toMap()

            val existingCheckpoints = draft.value.checkpoints
            val checkpoints = if (existingCheckpoints.isEmpty()) {
                listOf(WorkspaceCheckpoint(label = "Boshlang'ich holat", files = currentSnapshot))
            } else {
                existingCheckpoints
            }
            val baseline = checkpoints.last().files
            val diffs = computeWorkspaceDiff(baseline, currentSnapshot)

            draft.value = draft.value.copy(
                workspaceFiles = files,
                agentsMdContent = agentsMd,
                claudeMdContent = claudeMd,
                customSkills = skills,
                checkpoints = checkpoints,
                diffEntries = diffs
            )
        }
    }

    fun saveCustomSkill(slug: String, content: String) {
        viewModelScope.launch(Dispatchers.IO) {
            AgentWorkspace.writeFile(appContext, ".agents/skills/$slug/SKILL.md", content)
            preferences.awardXp(30, "use_skill")
            refreshWorkspaceState()
        }
    }

    fun deleteCustomSkill(slug: String) {
        viewModelScope.launch(Dispatchers.IO) {
            AgentWorkspace.deleteFile(appContext, ".agents/skills/$slug/SKILL.md")
            refreshWorkspaceState()
        }
    }

    fun createCheckpoint(label: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val files = AgentWorkspace.listFiles(appContext)
            val snapshot = files
                .filter { it.sizeBytes <= 64_000L }
                .take(40)
                .mapNotNull { info ->
                    AgentWorkspace.readFile(appContext, info.name, maxChars = 8_000).getOrNull()?.let { info.name to it }
                }
                .toMap()
            val updated = (draft.value.checkpoints + WorkspaceCheckpoint(label = label, files = snapshot)).takeLast(12)
            draft.value = draft.value.copy(checkpoints = updated, diffEntries = emptyList())
        }
    }

    fun restoreCheckpoint(id: String) {
        val cp = draft.value.checkpoints.firstOrNull { it.id == id } ?: return
        viewModelScope.launch(Dispatchers.IO) {
            cp.files.forEach { (relPath, body) ->
                AgentWorkspace.writeFile(appContext, relPath, body)
            }
            refreshWorkspaceState()
        }
    }

    fun saveHooksConfig(enabled: Boolean, preTool: String, postTool: String) {
        viewModelScope.launch { preferences.setHooksConfig(enabled, preTool, postTool) }
    }

    fun savePrivacyConfig(localWorkspaceOnly: Boolean, maskLogs: Boolean) {
        viewModelScope.launch { preferences.setPrivacyConfig(localWorkspaceOnly, maskLogs) }
    }

    fun clearRecentGoogleAccounts() {
        viewModelScope.launch { preferences.clearRecentGoogleAccounts() }
    }

    fun switchGoogleAccountInteractive(context: Context, onFeedback: (String) -> Unit) {
        activeGenerationJob?.cancel()
        val cm = CredentialManager.create(context)
        switchGoogleAccount(
            context = context,
            credentialManager = cm,
            onAuthSuccess = {
                val u = Firebase.auth.currentUser
                if (u != null) {
                    viewModelScope.launch {
                        preferences.recordRecentGoogleAccount(
                            uid = u.uid,
                            displayName = u.displayName ?: "CoreX User",
                            email = u.email.orEmpty()
                        )
                    }
                }
                onFeedback("Google hisob almashtirildi: ${u?.email ?: u?.displayName.orEmpty()}")
            },
            onAuthError = { err -> onFeedback(err) },
            scope = viewModelScope
        )
    }

    fun saveAgentsMd(content: String) {
        viewModelScope.launch(Dispatchers.IO) {
            AgentWorkspace.writeFile(appContext, "AGENTS.md", content)
            refreshWorkspaceState()
        }
    }

    fun initAgentsMd() {
        saveAgentsMd(FreebuffCatalog.defaultAgentsMd)
    }

    fun createWorkspaceFile(name: String, content: String) {
        viewModelScope.launch(Dispatchers.IO) {
            AgentWorkspace.writeFile(appContext, name, content)
            refreshWorkspaceState()
        }
    }

    fun deleteWorkspaceFile(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            AgentWorkspace.deleteFile(appContext, name)
            refreshWorkspaceState()
        }
    }

    fun insertIntoComposer(snippet: String) {
        val current = draft.value.composerText
        val updated = when {
            current.isBlank() -> snippet
            current.endsWith(" ") || current.endsWith("\n") -> current + snippet
            else -> "$current $snippet"
        }
        draft.value = draft.value.copy(composerText = updated)
    }

    fun clearActiveGoal() {
        draft.value = draft.value.copy(activeGoal = "")
    }

    fun clearActiveSubagentMode() {
        draft.value = draft.value.copy(activeSubagentMode = "")
    }

    fun removeQueuedMessage(id: String) {
        draft.value = draft.value.copy(
            queuedMessages = draft.value.queuedMessages.filterNot { it.id == id }
        )
    }

    fun moveQueuedMessageUp(id: String) {
        val list = draft.value.queuedMessages.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx > 0) {
            val item = list.removeAt(idx)
            list.add(idx - 1, item)
            draft.value = draft.value.copy(queuedMessages = list)
        }
    }

    fun sendQueuedNow(id: String) {
        val item = draft.value.queuedMessages.firstOrNull { it.id == id } ?: return
        val remaining = draft.value.queuedMessages.filterNot { it.id == id }
        draft.value = draft.value.copy(queuedMessages = remaining)
        if (draft.value.generationState is GenerationUiState.Thinking ||
            draft.value.generationState is GenerationUiState.Streaming
        ) {
            stopGeneration()
        }
        sendMessage(promptOverride = item.text)
    }

    fun clearQueue() {
        draft.value = draft.value.copy(queuedMessages = emptyList())
    }

    private fun drainNextQueuedMessage() {
        val next = draft.value.queuedMessages.firstOrNull() ?: return
        val rest = draft.value.queuedMessages.drop(1)
        draft.value = draft.value.copy(queuedMessages = rest)
        sendMessage(promptOverride = next.text)
    }

    private fun handleSlashCommand(raw: String, clearComposer: Boolean): Boolean {
        val parts = raw.trim().split(Regex("\\s+"), limit = 2)
        val cmd = parts[0].lowercase()
        val arg = parts.getOrElse(1) { "" }.trim()

        fun done() {
            if (clearComposer) draft.value = draft.value.copy(composerText = "")
        }

        return when (cmd) {
            "/goal" -> {
                if (arg.isBlank()) {
                    draft.value = draft.value.copy(activeGoal = "")
                } else {
                    draft.value = draft.value.copy(activeGoal = arg)
                }
                done()
                true
            }
            "/bash" -> {
                done()
                if (arg.isNotBlank()) executeInlineBash(arg)
                true
            }
            "/buffy" -> {
                done()
                openBuffyThread()
                true
            }
            "/design" -> {
                done()
                openStudioSheet(tab = 0, prompt = arg)
                true
            }
            "/whiteboard" -> {
                done()
                openStudioSheet(tab = 1)
                true
            }
            "/rewards" -> {
                done()
                openStudioSheet(tab = 2)
                true
            }
            "/remember" -> {
                done()
                if (arg.isNotBlank()) saveMemoryFromChat(arg)
                true
            }
            "/theme" -> {
                done()
                if (arg.isNotBlank()) applyThemeFromChat(arg)
                true
            }
            "/plan" -> {
                done()
                val prompt = if (arg.isNotBlank()) "@planner $arg" else "@planner Hozirgi vazifa uchun qadam-baqadam reja tuz."
                draft.value = draft.value.copy(activeSubagentMode = "planner")
                viewModelScope.launch { preferences.awardXp(20, "use_plan") }
                sendMessage(promptOverride = prompt)
                true
            }
            "/interview" -> {
                done()
                val topic = arg.ifBlank { "loyiha va vazifamiz" }
                draft.value = draft.value.copy(activeSubagentMode = "planner")
                viewModelScope.launch { preferences.awardXp(20, "use_plan") }
                sendMessage(
                    promptOverride = "@planner $topic bo'yicha reja yoki kod yozishdan oldin mendan 4–6 ta eng muhim aniqlashtiruvchi savol so'ra (raqamlangan ro'yxatda, qisqa va aniq). Hali kod yozma."
                )
                true
            }
            "/search" -> {
                done()
                runLocalCodeSearch(arg)
                true
            }
            "/browser" -> {
                done()
                val targetUrl = if (arg.isNotBlank()) arg else "https://www.google.com"
                openLiveHub(tab = 0, url = targetUrl)
                true
            }
            "/build" -> {
                done()
                viewModelScope.launch { preferences.awardXp(30, "use_builder") }
                openLiveHub(tab = 1, query = arg)
                true
            }
            "/shop" -> {
                done()
                openLiveHub(tab = 2, query = arg)
                true
            }
            "/hub" -> {
                done()
                openLiveHub(tab = 3)
                true
            }
            "/doc" -> {
                done()
                val topic = arg.ifBlank { "loyiha hujjati" }
                draft.value = draft.value.copy(activeSubagentMode = "media")
                sendMessage(promptOverride = "@media \"$topic\" mavzusida chiroyli, tuzilgan Markdown hujjat (sarlavha, bo'limlar, asosiy xulosalar) tayyorla va workspace'ga saqla.")
                true
            }
            "/sheet" -> {
                done()
                val topic = arg.ifBlank { "hisobot jadvali" }
                draft.value = draft.value.copy(activeSubagentMode = "media")
                sendMessage(promptOverride = "@media \"$topic\" mavzusida aniq ustunli jadval (Markdown + CSV formatida) tayyorla va workspace'ga saqla.")
                true
            }
            "/slide" -> {
                done()
                val topic = arg.ifBlank { "taqdimot" }
                draft.value = draft.value.copy(activeSubagentMode = "media")
                sendMessage(promptOverride = "@media \"$topic\" mavzusida 6–8 ta slaydli chiroyli HTML taqdimot (deck) tayyorla va workspace'ga saqla.")
                true
            }
            "/review" -> {
                done()
                val prompt = if (arg.isNotBlank()) "@reviewer $arg" else "@reviewer Oxirgi o'zgartirish va javobni sinchkov tekshirib xato yoki yaxshilashlarni top."
                draft.value = draft.value.copy(activeSubagentMode = "reviewer")
                sendMessage(promptOverride = prompt)
                true
            }
            "/compact" -> {
                done()
                handleCompact()
                true
            }
            "/undo" -> {
                done()
                handleUndo()
                true
            }
            "/redo" -> {
                done()
                handleRedo()
                true
            }
            "/init" -> {
                done()
                initAgentsMd()
                draft.value = draft.value.copy(showWorkspaceInspector = true)
                true
            }
            "/skills" -> {
                done()
                toggleWorkspaceInspector(true, initialTab = 3)
                true
            }
            "/diff" -> {
                done()
                toggleWorkspaceInspector(true, initialTab = 4)
                true
            }
            "/checkpoint" -> {
                done()
                val label = arg.ifBlank { "Checkpoint #${draft.value.checkpoints.size + 1}" }
                createCheckpoint(label)
                toggleWorkspaceInspector(true, initialTab = 4)
                true
            }
            "/workspace" -> {
                done()
                toggleWorkspaceInspector(true, initialTab = 0)
                true
            }
            "/new" -> {
                done()
                startNewChat()
                true
            }
            else -> false
        }
    }

    fun openLiveHub(
        tab: Int = 0,
        url: String = draft.value.liveHubInitialUrl,
        query: String = ""
    ) {
        draft.value = draft.value.copy(
            showLiveHub = true,
            liveHubInitialTab = tab.coerceIn(0, 3),
            liveHubInitialUrl = url.ifBlank { "https://www.google.com" },
            liveHubInitialQuery = query
        )
    }

    fun closeLiveHub() {
        draft.value = draft.value.copy(showLiveHub = false)
    }

    fun openStudioSheet(tab: Int = 0, prompt: String = "") {
        draft.value = draft.value.copy(
            showStudioSheet = true,
            studioInitialTab = tab.coerceIn(0, 2),
            studioInitialPrompt = prompt
        )
    }

    fun closeStudioSheet() {
        draft.value = draft.value.copy(showStudioSheet = false)
    }

    fun openBuffyThread() {
        viewModelScope.launch {
            val savedId = uiState.value.settings.buffySessionId
            val existing = uiState.value.sessions.firstOrNull { it.id == savedId || it.title.startsWith("Buffy") }
            val sessionId = existing?.id ?: repository.createSession(
                title = "Buffy — Shaxsiy Yordamchi",
                modeKey = UnifiedAgentBrain.MODE_KEY,
                projectId = uiState.value.activeProject?.id
            )
            preferences.setBuffySessionId(sessionId)
            preferences.toggleArchiveSession(sessionId, archive = false)
            draft.value = draft.value.copy(
                activeSessionId = sessionId,
                activeTab = MainTab.CHAT
            )
        }
    }

    fun setWorkspaceMode(mode: String) {
        viewModelScope.launch {
            preferences.setWorkspaceMode(mode)
            if (mode.equals("CODE", ignoreCase = true)) {
                draft.value = draft.value.copy(activeSubagentMode = draft.value.activeSubagentMode.ifBlank { "editor" })
            }
        }
    }

    fun toggleArchiveSession(sessionId: Long, archive: Boolean) {
        viewModelScope.launch {
            preferences.toggleArchiveSession(sessionId, archive)
        }
    }

    fun awardXpQuest(delta: Int, questId: String) {
        viewModelScope.launch {
            preferences.awardXp(delta, questId)
        }
    }

    fun setWallpaperUri(uri: Uri, onMessage: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val dir = File(appContext.filesDir, "wallpapers").apply { mkdirs() }
                val dest = File(dir, "chat_bg_${System.currentTimeMillis()}.jpg")
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                } ?: error("Rasmni o'qib bo'lmadi")
                preferences.setWallpaperConfig(dest.absolutePath, uiState.value.settings.wallpaperScrimAlpha)
            }.onSuccess {
                viewModelScope.launch { onMessage("Orqa fon rasmi o'rnatildi") }
            }.onFailure { err ->
                viewModelScope.launch { onMessage("Xatolik: ${err.message ?: "rasm yuklanmadi"}") }
            }
        }
    }

    fun clearWallpaper() {
        viewModelScope.launch {
            preferences.setWallpaperConfig("", uiState.value.settings.wallpaperScrimAlpha)
        }
    }

    fun setWallpaperScrim(alpha: Float) {
        viewModelScope.launch {
            preferences.setWallpaperConfig(uiState.value.settings.wallpaperPath, alpha)
        }
    }

    fun importThemeJson(raw: String, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            preferences.importThemeJson(raw)
                .onSuccess { summary -> onMessage("Tema qo'llandi: $summary") }
                .onFailure { onMessage("Noto'g'ri JSON tema formati") }
        }
    }

    fun exportThemeJson(onReady: (String) -> Unit) {
        viewModelScope.launch {
            onReady(preferences.exportThemeJson())
        }
    }

    private fun handleNaturalLanguageShortcut(raw: String, clearComposer: Boolean): Boolean {
        val trimmed = raw.trim()
        val lowered = trimmed.lowercase()
        val memoryPrefixes = listOf("remember ", "remember:", "eslab qol ", "eslab qol:", "xotiraga saqla ")
        val matchedPrefix = memoryPrefixes.firstOrNull { lowered.startsWith(it) }
        if (matchedPrefix != null) {
            val fact = trimmed.substring(matchedPrefix.length).trim()
            if (fact.isNotBlank()) {
                if (clearComposer) draft.value = draft.value.copy(composerText = "")
                saveMemoryFromChat(fact)
                return true
            }
        }
        val isThemeRequest = (lowered.contains("theme") || lowered.contains("mavzu")) &&
            (lowered.contains("switch") || lowered.contains("change") || lowered.contains("o't") || lowered.contains("qo'y") || lowered.contains("almashtir"))
        if (isThemeRequest) {
            if (clearComposer) draft.value = draft.value.copy(composerText = "")
            applyThemeFromChat(lowered)
            return true
        }
        return false
    }

    private fun saveMemoryFromChat(fact: String) {
        viewModelScope.launch {
            repository.addMemoryFact(category = "user_pref", content = fact)
            preferences.awardXp(20, "use_memory")
            val sessionId = draft.value.activeSessionId ?: repository.createSession(
                title = "Buffy — Shaxsiy Yordamchi",
                modeKey = UnifiedAgentBrain.MODE_KEY,
                projectId = uiState.value.activeProject?.id
            ).also { draft.value = draft.value.copy(activeSessionId = it) }
            repository.insertMessage(sessionId, "user", "remember $fact")
            repository.insertMessage(sessionId, "model", "🧠 **Doimiy xotiraga saqlandi:** $fact (+20 XP)")
        }
    }

    private fun applyThemeFromChat(query: String) {
        val q = query.lowercase()
        val targetAccent = when {
            q.contains("tide") || q.contains("ocean") -> AccentStyle.TIDE
            q.contains("forest") || q.contains("sage") -> AccentStyle.FOREST
            q.contains("sunset") || q.contains("coral") -> AccentStyle.SUNSET
            q.contains("violet") || q.contains("purple") -> AccentStyle.VIOLET
            q.contains("amber") || q.contains("gold") -> AccentStyle.AMBER
            q.contains("emerald") || q.contains("freebuff") || q.contains("green") -> AccentStyle.EMERALD
            q.contains("teal") -> AccentStyle.TEAL
            q.contains("obsidian") -> AccentStyle.OBSIDIAN
            else -> null
        }
        viewModelScope.launch {
            val sessionId = draft.value.activeSessionId ?: repository.createSession(
                title = "Buffy — Shaxsiy Yordamchi",
                modeKey = UnifiedAgentBrain.MODE_KEY,
                projectId = uiState.value.activeProject?.id
            ).also { draft.value = draft.value.copy(activeSessionId = it) }
            when {
                q.contains("dark") || q.contains("tungi") -> preferences.setTheme(ThemePreference.DARK)
                q.contains("light") || q.contains("yorug") -> preferences.setTheme(ThemePreference.LIGHT)
            }
            val msg = if (targetAccent != null) {
                if (uiState.value.settings.xpPoints >= targetAccent.unlockXp) {
                    preferences.setAccentStyle(targetAccent)
                    "🎨 Mavzu **${targetAccent.label}** ga almashtirildi!"
                } else {
                    "🔒 **${targetAccent.label}** mavzusi ${targetAccent.unlockXp} XP da ochiladi (hozir: ${uiState.value.settings.xpPoints} XP). `/rewards` orqali kvestlarni ko'ring."
                }
            } else {
                "🎨 Mavzular: Obsidian, Teal, Emerald, Violet, Amber, Tide (${AccentStyle.TIDE.unlockXp} XP), Forest (${AccentStyle.FOREST.unlockXp} XP), Sunset (${AccentStyle.SUNSET.unlockXp} XP)."
            }
            repository.insertMessage(sessionId, "user", query)
            repository.insertMessage(sessionId, "model", msg)
        }
    }

    fun approvePendingAction() {
        val action = draft.value.pendingApproval ?: return
        draft.value = draft.value.copy(pendingApproval = null)
        when (action.actionKind) {
            "BASH" -> executeInlineBash(action.payload, bypassApproval = true)
        }
    }

    fun rejectPendingAction() {
        val action = draft.value.pendingApproval ?: return
        draft.value = draft.value.copy(pendingApproval = null)
        viewModelScope.launch {
            val sessionId = draft.value.activeSessionId ?: return@launch
            repository.insertMessage(
                sessionId = sessionId,
                role = "model",
                text = "🛡️ Tasdiqlash kartasi rad etildi — `${action.payload}` bajarilmadi."
            )
        }
    }

    private fun isRiskyBashCommand(command: String): Boolean {
        val lowered = command.trim().lowercase()
        val patterns = listOf("rm ", "curl ", "wget ", "mv ", "chmod ", "dd ", "chown ", "shred ", "mkfs")
        return patterns.any { lowered.startsWith(it) || lowered.contains(" $it") || lowered.contains("&&$it") || lowered.contains(";$it") }
    }

    private fun runLocalCodeSearch(query: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = uiState.value
            val sessionId = current.activeSessionId ?: run {
                val newId = repository.createSession(
                    title = "Qidiruv: ${query.ifBlank { "workspace" }.take(24)}",
                    modeKey = UnifiedAgentBrain.MODE_KEY,
                    projectId = current.activeProject?.id
                )
                draft.value = draft.value.copy(activeSessionId = newId)
                newId
            }
            val cleanQuery = query.trim()
            repository.insertMessage(sessionId = sessionId, role = "user", text = "/search $cleanQuery")
            if (cleanQuery.isBlank()) {
                repository.insertMessage(
                    sessionId = sessionId,
                    role = "model",
                    text = "🔎 **Code Searcher (AI chaqirmasdan):** Foydalanish — `/search kalit_soz`"
                )
                return@launch
            }
            val hits = AgentWorkspace.searchFiles(appContext, cleanQuery)
            val reply = if (hits.isEmpty()) {
                "🔎 **`$cleanQuery`** bo'yicha workspace fayllarida moslik topilmadi (AI ishlatilmadi, 0 token)."
            } else {
                buildString {
                    append("🔎 **Code Searcher — `$cleanQuery` (${hits.size} ta natija, 0 AI token):**\n\n")
                    hits.forEach { (path, line) ->
                        append("- `$path`: ${line.take(140)}\n")
                    }
                }
            }
            repository.insertMessage(sessionId = sessionId, role = "model", text = reply)
        }
    }

    private fun executeInlineBash(command: String, bypassApproval: Boolean = false) {
        if (!bypassApproval && isRiskyBashCommand(command)) {
            draft.value = draft.value.copy(
                pendingApproval = PendingApprovalAction(
                    title = "Xavfli terminal buyrug'ini tasdiqlang",
                    description = "Bu buyruq fayllarni o'chirishi, tarmoqqa murojaat qilishi yoki ruxsatlarni o'zgartirishi mumkin. Bajarishdan oldin ruxsat bering.",
                    actionKind = "BASH",
                    payload = command
                )
            )
            TaskNotificationHelper.notifyApprovalNeeded(appContext, command)
            return
        }
        viewModelScope.launch {
            val current = uiState.value
            val sessionId = current.activeSessionId ?: run {
                val newId = repository.createSession(
                    title = "Terminal: ${command.take(28)}",
                    modeKey = UnifiedAgentBrain.MODE_KEY,
                    projectId = current.activeProject?.id
                )
                draft.value = draft.value.copy(activeSessionId = newId)
                newId
            }
            repository.insertMessage(sessionId = sessionId, role = "user", text = "!$command")
            draft.value = draft.value.copy(generationState = GenerationUiState.Thinking("Terminal bajarilmoqda..."))
            val workDir = File(appContext.filesDir, "agent_workspace").apply { mkdirs() }
            val result = TerminalExecutor.executeCommand(command = command, workingDir = workDir)
            val mask: (String) -> String = { raw ->
                if (!current.settings.privacyMaskLogs) raw else {
                    raw.replace(Regex("(sk-[a-zA-Z0-9_-]{8,}|AIza[a-zA-Z0-9_-]{12,}|Bearer\\s+\\S+)"), "[YASHIRILGAN]")
                }
            }
            val body = buildString {
                append("```bash\n$ ${result.command}\n")
                if (result.output.isNotBlank()) append(mask(result.output)).append("\n")
                if (result.errorOutput.isNotBlank()) append(mask(result.errorOutput)).append("\n")
                append("```\n")
                append("Exit: `${result.exitCode}` • `${result.durationMs} ms`")
            }
            repository.insertMessage(sessionId = sessionId, role = "model", text = body)
            draft.value = draft.value.copy(generationState = GenerationUiState.Idle)
            refreshWorkspaceState()
        }
    }

    fun handleUndo() {
        val sessionId = draft.value.activeSessionId ?: return
        viewModelScope.launch {
            val msgs = repository.getMessagesSnapshot(sessionId)
            if (msgs.isEmpty()) return@launch
            val toRemove = if (msgs.size >= 2 && msgs.last().role == "model" && msgs[msgs.size - 2].role == "user") {
                listOf(msgs[msgs.size - 2], msgs.last())
            } else {
                listOf(msgs.last())
            }
            toRemove.forEach { repository.deleteMessage(it.id) }
            redoStack = toRemove
            draft.value = draft.value.copy(canRedo = true)
        }
    }

    fun handleRedo() {
        val sessionId = draft.value.activeSessionId ?: return
        val restored = redoStack
        if (restored.isEmpty()) return
        redoStack = emptyList()
        draft.value = draft.value.copy(canRedo = false)
        viewModelScope.launch {
            restored.forEach { msg ->
                repository.insertMessage(
                    sessionId = sessionId,
                    role = msg.role,
                    text = msg.text,
                    imagePath = msg.imagePath,
                    attachmentPath = msg.attachmentPath,
                    attachmentName = msg.attachmentName,
                    attachmentMimeType = msg.attachmentMimeType,
                    traceJson = msg.traceJson,
                    artifactId = msg.artifactId
                )
            }
        }
    }

    fun handleCompact() {
        val sessionId = draft.value.activeSessionId ?: return
        viewModelScope.launch {
            val msgs = repository.getMessagesSnapshot(sessionId)
            if (msgs.size <= 4) return@launch
            val summaryLines = msgs.dropLast(2).takeLast(12).joinToString("\n") { m ->
                val prefix = if (m.role == "user") "Foydalanuvchi" else "CoreX"
                "- $prefix: ${m.text.replace("\n", " ").take(140)}"
            }
            val keepTail = msgs.takeLast(2)
            msgs.forEach { repository.deleteMessage(it.id) }
            repository.insertMessage(
                sessionId = sessionId,
                role = "model",
                text = "**Suhbat qisqartirildi (/compact)**\n\n$summaryLines"
            )
            keepTail.forEach { m ->
                repository.insertMessage(
                    sessionId = sessionId,
                    role = m.role,
                    text = m.text,
                    imagePath = m.imagePath,
                    attachmentPath = m.attachmentPath,
                    attachmentName = m.attachmentName,
                    attachmentMimeType = m.attachmentMimeType,
                    traceJson = m.traceJson,
                    artifactId = m.artifactId
                )
            }
        }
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

    fun toggleMcpServerApproved(id: String, approved: Boolean) {
        viewModelScope.launch {
            preferences.setMcpServerApproved(id, approved)
            draft.value = draft.value.copy(
                connectorActionResult = ConnectorActionResult(
                    success = true,
                    summary = if (approved) "MCP server tasdiqlandi" else "MCP server 'Ruxsat kerak' holatiga o'tkazildi"
                )
            )
        }
    }

    fun importAgentsMcpJson() {
        viewModelScope.launch(Dispatchers.IO) {
            val raw = AgentWorkspace.readFile(appContext, ".agents/mcp.json", maxChars = 16_000).getOrNull()
            if (raw.isNullOrBlank()) {
                val template = """
                    {
                      "mcpServers": {
                        "example": {
                          "url": "https://example.com/mcp",
                          "apiKey": ""
                        }
                      }
                    }
                """.trimIndent()
                AgentWorkspace.writeFile(appContext, ".agents/mcp.json", template)
                refreshWorkspaceState()
                draft.value = draft.value.copy(
                    connectorActionResult = ConnectorActionResult(
                        success = true,
                        summary = ".agents/mcp.json shabloni yaratildi (Workspace -> Fayllar)"
                    )
                )
                return@launch
            }
            try {
                val root = JSONObject(raw)
                val serversObj = root.optJSONObject("mcpServers") ?: root
                var imported = 0
                val keys = serversObj.keys()
                while (keys.hasNext()) {
                    val name = keys.next()
                    val entry = serversObj.optJSONObject(name) ?: continue
                    val url = entry.optString("url").trim()
                    if (url.startsWith("http://", true) || url.startsWith("https://", true)) {
                        preferences.addMcpServer(
                            McpServerConfig(
                                name = name.trim(),
                                url = url,
                                apiKey = entry.optString("apiKey").trim(),
                                approved = false
                            )
                        )
                        imported++
                    }
                }
                draft.value = draft.value.copy(
                    connectorActionResult = ConnectorActionResult(
                        success = imported > 0,
                        summary = if (imported > 0) "$imported ta MCP server 'Ruxsat kerak' holatida import qilindi" else ".agents/mcp.json da yaroqli URL topilmadi"
                    )
                )
            } catch (e: Exception) {
                draft.value = draft.value.copy(
                    connectorActionResult = ConnectorActionResult(false, "JSON xatosi: ${e.localizedMessage}")
                )
            }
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

package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Token
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.accessibility.ScreenAgentBridge
import com.example.ai.AiProvider
import com.example.ai.UnifiedAgentBrain
import com.example.connectors.GoogleWorkspaceAuthHelper
import com.example.data.ArtifactEntity
import com.example.data.ChatMessageEntity
import com.example.data.ChatRepository
import com.example.data.ChatSessionEntity
import com.example.data.UserSettings
import com.example.media.MediaExportHelper
import com.example.ui.components.AgentRoomScreen
import com.example.ui.components.AiProviderSheet
import com.example.ui.components.ArtifactViewerContent
import com.example.ui.components.BlockedAppsSheet
import com.example.ui.components.ConnectorsSheet
import com.example.ui.components.CreateProjectDialog
import com.example.ui.components.DrawerSidebarContent
import com.example.ui.components.EditUserMessageDialog
import com.example.ui.components.EmptyWelcomeView
import com.example.ui.components.FullScreenImageDialog
import com.example.ui.components.InAppVideoPlayerDialog
import com.example.ui.components.LiveVoiceCallOverlay
import com.example.ui.components.MarkdownTextRenderer
import com.example.ui.components.MediaStudioSheet
import com.example.ui.components.MemoryManagerSheet
import com.example.ui.components.MessageBubble
import com.example.ui.components.RemindersSheet
import com.example.ui.components.RenameSessionDialog
import com.example.ui.components.ScreenAgentSheet
import com.example.ui.components.SettingsSheet
import com.example.ai.ExecutionTarget
import com.example.ui.components.FreebuffApproveCard
import com.example.ui.components.FreebuffComposerMetaBar
import com.example.ui.components.FreebuffGoalBanner
import com.example.ui.components.FreebuffLiveHubSheet
import com.example.ui.components.FreebuffMentionMenu
import com.example.ui.components.FreebuffQueueBar
import com.example.ui.components.FreebuffSlashMenu
import com.example.ui.components.FreebuffStudioSheet
import com.example.ui.components.TerminalScreen
import com.example.ui.components.WorkspaceInspectorContent
import com.example.ui.components.WorkspaceInspectorSheet
import com.example.ui.theme.CoreXBrandTokens
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    modifier: Modifier = Modifier,
    pendingLaunchAction: LaunchAction? = null,
    onConsumeLaunchAction: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    var showMemorySheet by remember { mutableStateOf(false) }
    var showRemindersSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showProviderSheet by remember { mutableStateOf(false) }
    var showConnectorsSheet by remember { mutableStateOf(false) }
    var showTerminalScreen by remember { mutableStateOf(false) }
    var showBlockedAppsSheet by remember { mutableStateOf(false) }
    var showScreenAgentSheet by remember { mutableStateOf(false) }
    var showMediaStudioSheet by remember { mutableStateOf(false) }
    var showCreateProjectDialog by remember { mutableStateOf(false) }
    var previewImagePath by remember { mutableStateOf<String?>(null) }
    var videoToPlay by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingSafSourcePath by remember { mutableStateOf<String?>(null) }
    val screenAgentStatus by ScreenAgentBridge.status.collectAsStateWithLifecycle()
    val isScreenAgentEnabled = screenAgentStatus.isServiceConnected || ScreenAgentBridge.isServiceEnabled(context)
    var sessionToRename by remember { mutableStateOf<ChatSessionEntity?>(null) }
    var messageToEdit by remember { mutableStateOf<ChatMessageEntity?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val copyToClipboard: (String) -> Unit = { text ->
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("CoreX", text))
        scope.launch {
            snackbarHostState.showSnackbar("Buferga nusxalandi")
        }
    }

    val shareArtifact: (ArtifactEntity) -> Unit = { artifact ->
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, artifact.title)
            putExtra(Intent.EXTRA_TEXT, "${artifact.title}\n\n${artifact.content}")
        }
        context.startActivity(Intent.createChooser(sendIntent, "Ulashish"))
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.attachImageUri(uri)
        }
    }

    val wallpaperPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.setWallpaperUri(uri) { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            }
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.attachDocumentUris(uris)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            viewModel.attachImageUri(uri)
        }
        pendingCameraUri = null
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startVoiceInput()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Ovozli kiritish uchun mikrofon ruxsati kerak.")
            }
        }
    }

    val liveCallPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.openLiveCall()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Jonli ovozli suhbat uchun mikrofon ruxsati kerak.")
            }
        }
    }

    val startLiveCallWithPermission: () -> Unit = {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            viewModel.openLiveCall()
        } else {
            liveCallPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(pendingLaunchAction) {
        val action = pendingLaunchAction ?: return@LaunchedEffect
        when (action) {
            is LaunchAction.NewChat -> viewModel.startNewChat()
            is LaunchAction.OpenVoice -> startLiveCallWithPermission()
            is LaunchAction.OpenStudio -> showMediaStudioSheet = true
            is LaunchAction.SharedContent -> {
                viewModel.startNewChat()
                if (!action.text.isNullOrBlank()) {
                    viewModel.onComposerTextChanged(action.text)
                }
                if (action.imageUri != null) {
                    viewModel.attachImageUri(action.imageUri)
                }
                if (action.documentUri != null) {
                    viewModel.attachDocumentUri(action.documentUri)
                }
                scope.launch {
                    snackbarHostState.showSnackbar("Ulashilgan ma'lumot chatga qo'shildi")
                }
            }
        }
        onConsumeLaunchAction()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            scope.launch {
                snackbarHostState.showSnackbar("Eslatma bildirishnomalari uchun ruxsat berilmadi.")
            }
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToUri(context, uri) { resultMessage ->
                scope.launch { snackbarHostState.showSnackbar(resultMessage) }
            }
        }
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importBackupFromUri(context, uri) { resultMessage ->
                scope.launch { snackbarHostState.showSnackbar(resultMessage) }
            }
        }
    }

    val safMediaExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val src = pendingSafSourcePath
        pendingSafSourcePath = null
        if (uri != null && !src.isNullOrBlank()) {
            scope.launch {
                val ok = MediaExportHelper.copyFileToSafUri(context, src, uri)
                snackbarHostState.showSnackbar(
                    if (ok) "Fayl muvaffaqiyatli saqlandi" else "Faylni saqlashda xatolik"
                )
            }
        }
    }

    val saveMediaFile: (String, String, String) -> Unit = { path, name, mime ->
        scope.launch {
            val res = MediaExportHelper.saveToDeviceStorage(context, path, name, mime)
            if (res.requiresSafFallback) {
                pendingSafSourcePath = path
                safMediaExportLauncher.launch(name)
            } else {
                snackbarHostState.showSnackbar(res.message)
            }
        }
    }

    val openMediaFile: (String, String) -> Unit = { path, mime ->
        val ok = MediaExportHelper.openFileWithSystem(context, path, mime)
        if (!ok) {
            scope.launch {
                snackbarHostState.showSnackbar("Bu faylni ochadigan ilova topilmadi. 'Yuklab olish' orqali saqlashingiz mumkin.")
            }
        }
    }

    val shareMediaFile: (String, String, String) -> Unit = { path, name, mime ->
        val ok = MediaExportHelper.shareFileWithSystem(context, path, name, mime)
        if (!ok) {
            scope.launch { snackbarHostState.showSnackbar("Faylni ulashib bo'lmadi.") }
        }
    }

    val activity = remember(context) { context.findActivity() }
    val googleAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val act = activity ?: return@rememberLauncherForActivityResult
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val extracted = GoogleWorkspaceAuthHelper.extractTokenFromResultIntent(act, result.data)
            extracted.onSuccess { token ->
                viewModel.onGoogleOAuthTokenReceived(token)
            }.onFailure { err ->
                viewModel.onGoogleOAuthError(err.localizedMessage ?: "Google ruxsati olinmadi.")
            }
        } else {
            viewModel.onGoogleOAuthError("Google hisobga ulanish bekor qilindi.")
        }
    }

    val launchGoogleOAuth: () -> Unit = {
        val act = activity
        if (act == null) {
            viewModel.onGoogleOAuthError("Activity topilmadi.")
        } else {
            GoogleWorkspaceAuthHelper.startAuthorization(
                activity = act,
                onImmediateToken = viewModel::onGoogleOAuthTokenReceived,
                onNeedsConsent = { sender ->
                    googleAuthLauncher.launch(IntentSenderRequest.Builder(sender).build())
                },
                onError = viewModel::onGoogleOAuthError
            )
        }
    }

    LaunchedEffect(uiState.voiceState.voiceError) {
        val err = uiState.voiceState.voiceError
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
            viewModel.clearVoiceError()
        }
    }

    LaunchedEffect(uiState.cloudErrorMessage) {
        val err = uiState.cloudErrorMessage
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
        }
    }

    BackHandler(enabled = uiState.selectedArtifact != null) {
        viewModel.closeArtifact()
    }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    BackHandler(enabled = uiState.activeTab == MainTab.AGENT_ROOM && !drawerState.isOpen && uiState.selectedArtifact == null) {
        viewModel.selectMainTab(MainTab.CHAT)
    }

    val sidebarContent: @Composable (Boolean) -> Unit = { closeDrawerOnAction ->
        DrawerSidebarContent(
            projects = uiState.projects,
            activeProjectId = uiState.activeProject?.id,
            sessions = uiState.filteredSessions,
            activeSessionId = uiState.activeSessionId,
            searchQuery = uiState.searchQuery,
            memoryCount = uiState.memoryFacts.size,
            onSearchChanged = viewModel::onSearchQueryChanged,
            onNewChat = {
                viewModel.startNewChat()
                if (closeDrawerOnAction) scope.launch { drawerState.close() }
            },
            onSelectProject = { project ->
                viewModel.selectProject(project)
                if (closeDrawerOnAction) scope.launch { drawerState.close() }
            },
            onCreateProjectClick = { showCreateProjectDialog = true },
            onSelectSession = { session ->
                viewModel.openSession(session)
                if (closeDrawerOnAction) scope.launch { drawerState.close() }
            },
            onRenameSessionClick = { session -> sessionToRename = session },
            onDeleteSession = { id -> viewModel.deleteSession(id) },
            onOpenAgentRoom = {
                viewModel.selectMainTab(MainTab.AGENT_ROOM)
                if (closeDrawerOnAction) scope.launch { drawerState.close() }
            },
            onOpenChatTab = {
                viewModel.selectMainTab(MainTab.CHAT)
                if (closeDrawerOnAction) scope.launch { drawerState.close() }
            },
            onOpenScreenAgent = {
                showScreenAgentSheet = true
                if (closeDrawerOnAction) scope.launch { drawerState.close() }
            },
            onOpenConnectors = {
                showConnectorsSheet = true
                if (closeDrawerOnAction) scope.launch { drawerState.close() }
            },
            onOpenMemory = {
                showMemorySheet = true
                if (closeDrawerOnAction) scope.launch { drawerState.close() }
            },
            onOpenSettings = {
                showSettingsSheet = true
                if (closeDrawerOnAction) scope.launch { drawerState.close() }
            },
            onOpenProviders = {
                showProviderSheet = true
                if (closeDrawerOnAction) scope.launch { drawerState.close() }
            },
            onOpenReminders = {
                showRemindersSheet = true
                if (closeDrawerOnAction) scope.launch { drawerState.close() }
            },
            onOpenLiveVoice = {
                if (closeDrawerOnAction) scope.launch { drawerState.close() }
                startLiveCallWithPermission()
            },
            onOpenTerminal = {
                showTerminalScreen = true
                if (closeDrawerOnAction) scope.launch { drawerState.close() }
            },
            onOpenBuffy = {
                viewModel.openBuffyThread()
                if (closeDrawerOnAction) scope.launch { drawerState.close() }
            },
            onOpenDesignCanvas = {
                viewModel.openStudioSheet(0)
                if (closeDrawerOnAction) scope.launch { drawerState.close() }
            },
            onOpenWhiteboard = {
                viewModel.openStudioSheet(1)
                if (closeDrawerOnAction) scope.launch { drawerState.close() }
            },
            onOpenRewards = {
                viewModel.openStudioSheet(2)
                if (closeDrawerOnAction) scope.launch { drawerState.close() }
            },
            onOpenLiveHub = {
                viewModel.openLiveHub(0)
                if (closeDrawerOnAction) scope.launch { drawerState.close() }
            },
            onToggleArchiveSession = viewModel::toggleArchiveSession,
            archivedSessionIds = uiState.settings.archivedSessionIds,
            xpPoints = uiState.settings.xpPoints,
            activeModelSummary = uiState.settings.selectedModel,
            remindersCount = uiState.reminders.count { !it.isCompleted },
            connectorsCount = uiState.settings.activeConnectorsCount(),
            isScreenAgentEnabled = isScreenAgentEnabled,
            tokenSummary = "${uiState.settings.formattedTotalTokens()} tok",
            accountDisplayName = uiState.accountDisplayName,
            cloudSyncedCount = uiState.cloudSyncedCount,
            onSignOut = {
                if (closeDrawerOnAction) scope.launch { drawerState.close() }
                viewModel.signOut(context)
            }
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 840.dp

        val mainChatScaffold: @Composable (Boolean) -> Unit = { showMenuButton ->
            ChatScaffoldBody(
                uiState = uiState,
                showMenuButton = showMenuButton,
                isScreenAgentEnabled = isScreenAgentEnabled,
                snackbarHostState = snackbarHostState,
                onOpenDrawer = { scope.launch { drawerState.open() } },
                onNewChat = viewModel::startNewChat,
                onSelectMainTab = viewModel::selectMainTab,
                onOpenScreenAgent = { showScreenAgentSheet = true },
                onOpenMediaStudio = { showMediaStudioSheet = true },
                onOpenProviders = { showProviderSheet = true },
                onOpenConnectors = { showConnectorsSheet = true },
                onOpenReminders = { showRemindersSheet = true },
                onOpenTerminal = { showTerminalScreen = true },
                onOpenSettings = { showSettingsSheet = true },
                onOpenLiveVoice = startLiveCallWithPermission,
                onRefreshBriefing = {
                    viewModel.generateMorningBriefingNow { msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                },
                onStarterClick = { prompt -> viewModel.sendQuickPrompt(prompt) },
                onComposerTextChanged = viewModel::onComposerTextChanged,
                onPickImage = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onTakePhoto = {
                    val cameraDir = File(context.cacheDir, "camera").apply { mkdirs() }
                    val file = File(cameraDir, "cap_${System.currentTimeMillis()}.jpg")
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                    pendingCameraUri = uri
                    cameraLauncher.launch(uri)
                },
                onPickDocument = {
                    documentPickerLauncher.launch(
                        arrayOf(
                            "application/pdf",
                            "text/*",
                            "application/json",
                            "application/xml"
                        )
                    )
                },
                onClearPendingImage = viewModel::clearPendingImage,
                onClearPendingAttachment = viewModel::clearPendingAttachment,
                onRemovePendingAttachment = viewModel::removePendingAttachment,
                onMicClick = {
                    if (uiState.voiceState.isListening) {
                        viewModel.stopVoiceInput()
                    } else {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) {
                            viewModel.startVoiceInput()
                        } else {
                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                },
                onStopSpeaking = viewModel::stopSpeaking,
                onSendClick = { viewModel.sendMessage() },
                onStopGeneration = viewModel::stopGeneration,
                onRetry = viewModel::retryLastFailed,
                onSwitchToKeyless = viewModel::switchToKeylessAndRetry,
                onDismissError = viewModel::dismissError,
                onCopyText = copyToClipboard,
                onSpeakText = viewModel::speakText,
                onRegenerate = viewModel::regenerateLastResponse,
                onOpenArtifact = viewModel::openArtifact,
                onEditMessage = { msg -> messageToEdit = msg },
                onResendMessage = viewModel::resendUserMessage,
                onDeleteMessage = viewModel::deleteMessage,
                onPreviewImage = { path -> previewImagePath = path },
                onPlayVideo = { path, title -> videoToPlay = path to title },
                onSaveMediaFile = saveMediaFile,
                onOpenMediaFile = openMediaFile,
                onShareMediaFile = shareMediaFile,
                onStopAutoWatch = { viewModel.setScreenAgentAutoWatch(false) },
                onToggleWorkspace = { viewModel.toggleWorkspaceInspector(!uiState.showWorkspaceInspector) },
                onPickExecutionTarget = viewModel::setExecutionTarget,
                onClearActiveGoal = viewModel::clearActiveGoal,
                onClearActiveSubagentMode = viewModel::clearActiveSubagentMode,
                onSendQueuedNow = viewModel::sendQueuedNow,
                onMoveQueuedUp = viewModel::moveQueuedMessageUp,
                onRemoveQueued = viewModel::removeQueuedMessage,
                onClearQueue = viewModel::clearQueue,
                onRunSlashCommand = viewModel::runSlashCommand,
                onOpenLiveHub = { viewModel.openLiveHub(0) },
                onApproveAction = viewModel::approvePendingAction,
                onRejectAction = viewModel::rejectPendingAction,
                onSetWorkspaceMode = viewModel::setWorkspaceMode,
                onOpenBuffy = viewModel::openBuffyThread,
                onOpenDesignCanvas = { viewModel.openStudioSheet(0) }
            )
        }

        if (isWideScreen) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .width(290.dp)
                        .fillMaxHeight()
                ) {
                    sidebarContent(false)
                }
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    mainChatScaffold(false)
                }
                val selectedArtifact = uiState.selectedArtifact
                if (selectedArtifact != null) {
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Box(
                        modifier = Modifier
                            .width(380.dp)
                            .fillMaxHeight()
                    ) {
                        ArtifactViewerContent(
                            artifact = selectedArtifact,
                            onCopy = copyToClipboard,
                            onShare = shareArtifact,
                            onClose = viewModel::closeArtifact
                        )
                    }
                } else if (uiState.showWorkspaceInspector) {
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    WorkspaceInspectorContent(
                        files = uiState.workspaceFiles,
                        agentsMdContent = uiState.agentsMdContent,
                        artifacts = uiState.artifactsById.values.toList(),
                        initialTab = uiState.workspaceInspectorInitialTab,
                        customSkills = uiState.customSkills,
                        checkpoints = uiState.checkpoints,
                        diffEntries = uiState.diffEntries,
                        onRefresh = viewModel::refreshWorkspaceState,
                        onCreateFile = viewModel::createWorkspaceFile,
                        onDeleteFile = viewModel::deleteWorkspaceFile,
                        onSaveAgentsMd = viewModel::saveAgentsMd,
                        onInitAgentsMd = viewModel::initAgentsMd,
                        onSaveCustomSkill = viewModel::saveCustomSkill,
                        onDeleteCustomSkill = viewModel::deleteCustomSkill,
                        onCreateCheckpoint = viewModel::createCheckpoint,
                        onRestoreCheckpoint = viewModel::restoreCheckpoint,
                        onInsertIntoComposer = viewModel::insertIntoComposer,
                        onOpenArtifact = viewModel::openArtifact,
                        onClose = { viewModel.toggleWorkspaceInspector(false) },
                        modifier = Modifier
                            .width(360.dp)
                            .fillMaxHeight()
                    )
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        modifier = Modifier.widthIn(max = 320.dp)
                    ) {
                        sidebarContent(true)
                    }
                }
            ) {
                mainChatScaffold(true)
            }

            val selectedArtifact = uiState.selectedArtifact
            if (selectedArtifact != null) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ModalBottomSheet(
                    onDismissRequest = viewModel::closeArtifact,
                    sheetState = sheetState
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.88f)
                    ) {
                        ArtifactViewerContent(
                            artifact = selectedArtifact,
                            onCopy = copyToClipboard,
                            onShare = shareArtifact,
                            onClose = viewModel::closeArtifact
                        )
                    }
                }
            } else if (uiState.showWorkspaceInspector) {
                WorkspaceInspectorSheet(
                    files = uiState.workspaceFiles,
                    agentsMdContent = uiState.agentsMdContent,
                    artifacts = uiState.artifactsById.values.toList(),
                    initialTab = uiState.workspaceInspectorInitialTab,
                    customSkills = uiState.customSkills,
                    checkpoints = uiState.checkpoints,
                    diffEntries = uiState.diffEntries,
                    onRefresh = viewModel::refreshWorkspaceState,
                    onCreateFile = viewModel::createWorkspaceFile,
                    onDeleteFile = viewModel::deleteWorkspaceFile,
                    onSaveAgentsMd = viewModel::saveAgentsMd,
                    onInitAgentsMd = viewModel::initAgentsMd,
                    onSaveCustomSkill = viewModel::saveCustomSkill,
                    onDeleteCustomSkill = viewModel::deleteCustomSkill,
                    onCreateCheckpoint = viewModel::createCheckpoint,
                    onRestoreCheckpoint = viewModel::restoreCheckpoint,
                    onInsertIntoComposer = viewModel::insertIntoComposer,
                    onOpenArtifact = viewModel::openArtifact,
                    onDismiss = { viewModel.toggleWorkspaceInspector(false) }
                )
            }
        }
    }

    if (showMemorySheet) {
        MemoryManagerSheet(
            facts = uiState.memoryFacts,
            onAddFact = viewModel::addMemoryFact,
            onDeleteFact = viewModel::deleteMemoryFact,
            onClearAll = viewModel::clearMemoryFacts,
            onDismiss = { showMemorySheet = false }
        )
    }

    if (showRemindersSheet) {
        RemindersSheet(
            reminders = uiState.reminders,
            onAddReminder = { title, minutesFromNow, notes ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val hasNotifPerm = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!hasNotifPerm) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                viewModel.addReminder(title, minutesFromNow, notes)
                scope.launch {
                    snackbarHostState.showSnackbar("Eslatma $minutesFromNow daqiqadan keyinga qo'yildi")
                }
            },
            onToggleCompleted = viewModel::toggleReminderCompleted,
            onDeleteReminder = viewModel::deleteReminder,
            onDismiss = { showRemindersSheet = false }
        )
    }

    if (showSettingsSheet) {
        SettingsSheet(
            settings = uiState.settings,
            isBriefingLoading = uiState.isBriefingLoading,
            onThemeChanged = viewModel::setTheme,
            onAccentStyleChanged = viewModel::setAccentStyle,
            onUiScaleChanged = viewModel::setUiScale,
            onAutoSpeakChanged = viewModel::setAutoSpeak,
            onSpeedChanged = viewModel::setSpeedPreference,
            onLanguageChanged = viewModel::setAppLanguage,
            onKeylessWebSearchChanged = viewModel::setKeylessWebSearch,
            onSaveTavilyKey = { key ->
                viewModel.saveTavilyApiKey(key)
                scope.launch { snackbarHostState.showSnackbar("Tavily API kaliti saqlandi") }
            },
            onSelectTokenLimit = viewModel::setTokenLimit,
            onResetTokens = {
                viewModel.resetTokenUsage()
                scope.launch { snackbarHostState.showSnackbar("Token hisoblagich nollandi") }
            },
            onSaveTtsConfig = { mode, elevenKey, elevenVoice, openAiUrl, openAiKey, geminiVoice ->
                viewModel.saveTtsSettings(mode, elevenKey, elevenVoice, openAiUrl, openAiKey, geminiVoice)
                scope.launch { snackbarHostState.showSnackbar("Ovoz sozlamalari saqlandi") }
            },
            onSaveBriefingConfig = { enabled, news, time, city ->
                viewModel.saveMorningBriefingConfig(enabled, news, time, city)
                scope.launch { snackbarHostState.showSnackbar("Brifing sozlamalari saqlandi") }
            },
            onGenerateBriefingNow = {
                viewModel.generateMorningBriefingNow { msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            },
            onOpenProviderSheet = {
                showSettingsSheet = false
                showProviderSheet = true
            },
            onOpenConnectorsSheet = {
                showSettingsSheet = false
                showConnectorsSheet = true
            },
            onOpenBlockedAppsSheet = {
                showSettingsSheet = false
                showBlockedAppsSheet = true
            },
            onExportBackup = {
                val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                backupExportLauncher.launch("corex_backup_$ts.json")
            },
            onImportBackup = {
                backupImportLauncher.launch(arrayOf("application/json", "text/*"))
            },
            accountDisplayName = uiState.accountDisplayName,
            accountEmail = uiState.accountEmail,
            cloudSyncedCount = uiState.cloudSyncedCount,
            isCloudSyncing = uiState.isCloudSyncing,
            cloudSyncStatusMessage = uiState.cloudSyncStatusMessage,
            onSyncCloudNow = viewModel::syncAllLocalToCloud,
            onSwitchGoogleAccount = {
                viewModel.switchGoogleAccountInteractive(context) { msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            },
            onClearRecentAccounts = {
                viewModel.clearRecentGoogleAccounts()
                scope.launch { snackbarHostState.showSnackbar("Oldingi hisoblar ro'yxati tozalandi") }
            },
            onSaveHooksConfig = { enabled, pre, post ->
                viewModel.saveHooksConfig(enabled, pre, post)
                scope.launch { snackbarHostState.showSnackbar("Hooks sozlamalari saqlandi") }
            },
            onSavePrivacyConfig = viewModel::savePrivacyConfig,
            onPickWallpaper = {
                wallpaperPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onClearWallpaper = {
                viewModel.clearWallpaper()
                scope.launch { snackbarHostState.showSnackbar("Orqa fon rasmi olib tashlandi") }
            },
            onWallpaperScrimChanged = viewModel::setWallpaperScrim,
            onImportThemeJson = { raw ->
                viewModel.importThemeJson(raw) { msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            },
            onExportThemeJson = {
                viewModel.exportThemeJson { json -> copyToClipboard(json) }
            },
            onSignOut = { viewModel.signOut(context) },
            onDismiss = { showSettingsSheet = false }
        )
    }

    if (showConnectorsSheet) {
        ConnectorsSheet(
            settings = uiState.settings,
            isBusy = uiState.isConnectorBusy,
            lastActionResult = uiState.connectorActionResult,
            onConnectGoogle = launchGoogleOAuth,
            onDisconnectGoogle = viewModel::disconnectGoogleWorkspace,
            onTestGoogleDrive = viewModel::testGoogleDrive,
            onTestGmail = viewModel::testGmail,
            onTestCalendar = viewModel::testCalendar,
            onSaveGitHub = viewModel::saveGitHubConfig,
            onFetchGitHubRepos = viewModel::fetchGitHubRepos,
            onSaveTelegram = viewModel::saveTelegramConfig,
            onVerifyTelegramBot = viewModel::verifyTelegramBot,
            onSendTestTelegram = viewModel::sendTestTelegram,
            onAddWebhook = viewModel::addWebhook,
            onTriggerWebhook = viewModel::triggerWebhook,
            onRemoveWebhook = viewModel::removeWebhook,
            onAddMcpServer = viewModel::addMcpServer,
            onTestMcpServer = viewModel::testMcpServer,
            onToggleMcpApproved = viewModel::toggleMcpServerApproved,
            onImportAgentsMcpJson = viewModel::importAgentsMcpJson,
            onRemoveMcpServer = viewModel::removeMcpServer,
            onSaveInstagram = viewModel::saveInstagramConfig,
            onVerifyInstagram = viewModel::verifyInstagramProfile,
            onFetchInstagramMedia = viewModel::fetchInstagramMedia,
            instagramMediaItems = uiState.instagramMediaItems,
            selectedInstagramMediaId = uiState.selectedInstagramMediaId,
            instagramComments = uiState.instagramComments,
            onLoadInstagramComments = viewModel::loadInstagramComments,
            onReplyInstagramComment = viewModel::replyToInstagramComment,
            onDisconnectInstagram = viewModel::disconnectInstagram,
            onSaveOpenCode = viewModel::saveOpenCodeConfig,
            onTestOpenCode = { endpoint, apiKey -> viewModel.testOpenCodeConnection(endpoint, apiKey) },
            onDisconnectOpenCode = viewModel::disconnectOpenCode,
            onOpenTerminal = {
                showConnectorsSheet = false
                showTerminalScreen = true
            },
            onDismiss = { showConnectorsSheet = false }
        )
    }

    if (showBlockedAppsSheet) {
        BlockedAppsSheet(
            blockedKeywords = uiState.settings.blockedAppKeywords,
            blockedAttemptLogs = uiState.settings.blockedAttemptLogs,
            onAddKeyword = viewModel::addBlockedApp,
            onRemoveKeyword = viewModel::removeBlockedApp,
            onResetDefaults = viewModel::resetBlockedApps,
            onClearLogs = viewModel::clearBlockedLogs,
            onDismiss = { showBlockedAppsSheet = false }
        )
    }

    if (showScreenAgentSheet) {
        ScreenAgentSheet(
            blockedKeywordsCount = uiState.settings.blockedAppKeywords.size,
            intervalMs = uiState.settings.screenAgentIntervalMs,
            autoWatchEnabled = uiState.settings.screenAgentAutoWatch,
            overlayEnabled = uiState.settings.screenAgentOverlayEnabled,
            triggerOnVoiceEnabled = uiState.settings.screenAgentTriggerOnVoice,
            onIntervalChanged = viewModel::setScreenAgentIntervalMs,
            onAutoWatchChanged = viewModel::setScreenAgentAutoWatch,
            onOverlayChanged = viewModel::setScreenAgentOverlayEnabled,
            onTriggerOnVoiceChanged = viewModel::setScreenAgentTriggerOnVoice,
            onTryPrompt = { prompt ->
                viewModel.selectMainTab(MainTab.CHAT)
                viewModel.sendQuickPrompt(prompt)
            },
            onOpenBlockedApps = { showBlockedAppsSheet = true },
            onDismiss = { showScreenAgentSheet = false }
        )
    }

    if (showMediaStudioSheet) {
        MediaStudioSheet(
            onCreateImage = { prompt, ratio ->
                viewModel.generateMediaImageInChat(prompt, ratio)
            },
            onCreateFile = { filename, format, title, content ->
                viewModel.generateMediaFileInChat(filename, format, title, content)
            },
            onCreateVideo = { title, scenes, orientation, aiVisuals ->
                viewModel.generateMediaVideoInChat(title, scenes, orientation, aiVisuals)
            },
            onDismiss = { showMediaStudioSheet = false }
        )
    }

    previewImagePath?.let { imgPath ->
        val imgName = File(imgPath).name.ifBlank { "corex_image.png" }
        FullScreenImageDialog(
            imagePath = imgPath,
            onSave = { saveMediaFile(imgPath, imgName, "image/png") },
            onShare = { shareMediaFile(imgPath, imgName, "image/png") },
            onDismiss = { previewImagePath = null }
        )
    }

    videoToPlay?.let { (vPath, vTitle) ->
        InAppVideoPlayerDialog(
            videoPath = vPath,
            title = vTitle,
            onSave = { saveMediaFile(vPath, vTitle.ifBlank { "corex_video.mp4" }, "video/mp4") },
            onShare = { shareMediaFile(vPath, vTitle.ifBlank { "corex_video.mp4" }, "video/mp4") },
            onDismiss = { videoToPlay = null }
        )
    }

    if (showProviderSheet) {
        AiProviderSheet(
            settings = uiState.settings,
            discoveredModels = uiState.discoveredModels,
            isDiscoveringModels = uiState.isDiscoveringModels,
            isTestingConnection = uiState.isTestingConnection,
            connectionTestResult = uiState.connectionTestResult,
            onSelectProvider = viewModel::selectProvider,
            onSelectModel = viewModel::selectModel,
            onSaveApiKey = viewModel::saveProviderApiKey,
            onSaveCustomBaseUrl = viewModel::saveCustomBaseUrl,
            onFallbackChanged = viewModel::setFallbackToKeyless,
            onLanguageChanged = viewModel::setAppLanguage,
            onTeamModeChanged = viewModel::setTeamModeEnabled,
            onTestConnection = viewModel::testProviderConnection,
            onDiscoverModels = viewModel::discoverProviderModels,
            onDetectAutoApi = viewModel::detectAutoApi,
            onSaveManualApi = viewModel::saveAndTestManualApi,
            onDismiss = { showProviderSheet = false }
        )
    }

    if (uiState.isLiveCallActive) {
        LiveVoiceCallOverlay(
            language = uiState.settings.appLanguage,
            autoLoopEnabled = uiState.liveCallAutoLoop,
            isThinking = uiState.generationState is GenerationUiState.Thinking ||
                uiState.generationState is GenerationUiState.Streaming,
            voiceState = uiState.voiceState,
            lastTranscript = uiState.liveCallLastTranscript,
            lastReply = uiState.liveCallLastReply,
            onSelectLanguage = viewModel::setAppLanguage,
            onToggleAutoLoop = viewModel::toggleLiveCallAutoLoop,
            onToggleMic = viewModel::toggleLiveCallMic,
            onInterruptSpeaking = viewModel::interruptLiveCallSpeaking,
            onOpenSettings = { showSettingsSheet = true },
            onHangUp = viewModel::closeLiveCall
        )
    }

    if (showTerminalScreen) {
        TerminalScreen(
            openCodeEnabled = uiState.settings.openCodeEnabled,
            openCodeEndpoint = uiState.settings.openCodeEndpoint,
            openCodeApiKey = uiState.settings.openCodeApiKey,
            onOpenConnectors = {
                showTerminalScreen = false
                showConnectorsSheet = true
            },
            onBack = { showTerminalScreen = false }
        )
    }

    if (uiState.showLiveHub) {
        FreebuffLiveHubSheet(
            initialTab = uiState.liveHubInitialTab,
            initialUrl = uiState.liveHubInitialUrl,
            initialQuery = uiState.liveHubInitialQuery,
            onSendToComposer = { text -> viewModel.insertIntoComposer(text) },
            onOpenConnectors = { showConnectorsSheet = true },
            onDismiss = viewModel::closeLiveHub
        )
    }

    if (uiState.showStudioSheet) {
        FreebuffStudioSheet(
            initialTab = uiState.studioInitialTab,
            initialPrompt = uiState.studioInitialPrompt,
            settings = uiState.settings,
            onSendToComposer = { text -> viewModel.insertIntoComposer(text) },
            onApplyAccentStyle = viewModel::setAccentStyle,
            onAwardQuest = viewModel::awardXpQuest,
            onDismiss = viewModel::closeStudioSheet
        )
    }

    if (showCreateProjectDialog) {
        CreateProjectDialog(
            onConfirm = viewModel::createProject,
            onDismiss = { showCreateProjectDialog = false }
        )
    }

    sessionToRename?.let { session ->
        RenameSessionDialog(
            session = session,
            onConfirm = { newTitle -> viewModel.renameSession(session.id, newTitle) },
            onDismiss = { sessionToRename = null }
        )
    }

    messageToEdit?.let { message ->
        EditUserMessageDialog(
            message = message,
            onConfirm = { newText -> viewModel.editAndResendUserMessage(message, newText) },
            onDismiss = { messageToEdit = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatScaffoldBody(
    uiState: ChatUiState,
    showMenuButton: Boolean,
    isScreenAgentEnabled: Boolean,
    snackbarHostState: SnackbarHostState,
    onOpenDrawer: () -> Unit,
    onNewChat: () -> Unit,
    onSelectMainTab: (MainTab) -> Unit,
    onOpenScreenAgent: () -> Unit,
    onOpenMediaStudio: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenConnectors: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLiveVoice: () -> Unit,
    onRefreshBriefing: () -> Unit,
    onStarterClick: (String) -> Unit,
    onComposerTextChanged: (String) -> Unit,
    onPickImage: () -> Unit,
    onTakePhoto: () -> Unit,
    onPickDocument: () -> Unit,
    onClearPendingImage: () -> Unit,
    onClearPendingAttachment: () -> Unit,
    onRemovePendingAttachment: (String) -> Unit = {},
    onMicClick: () -> Unit,
    onStopSpeaking: () -> Unit,
    onSendClick: () -> Unit,
    onStopGeneration: () -> Unit,
    onRetry: () -> Unit,
    onSwitchToKeyless: () -> Unit,
    onDismissError: () -> Unit,
    onCopyText: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onRegenerate: () -> Unit,
    onOpenArtifact: (ArtifactEntity) -> Unit,
    onEditMessage: (ChatMessageEntity) -> Unit,
    onResendMessage: (ChatMessageEntity) -> Unit,
    onDeleteMessage: (Long) -> Unit,
    onPreviewImage: (String) -> Unit,
    onPlayVideo: (path: String, title: String) -> Unit,
    onSaveMediaFile: (path: String, name: String, mimeType: String) -> Unit,
    onOpenMediaFile: (path: String, mimeType: String) -> Unit,
    onShareMediaFile: (path: String, name: String, mimeType: String) -> Unit,
    onStopAutoWatch: () -> Unit,
    onToggleWorkspace: () -> Unit,
    onPickExecutionTarget: (ExecutionTarget) -> Unit,
    onClearActiveGoal: () -> Unit,
    onClearActiveSubagentMode: () -> Unit,
    onSendQueuedNow: (String) -> Unit,
    onMoveQueuedUp: (String) -> Unit,
    onRemoveQueued: (String) -> Unit,
    onClearQueue: () -> Unit,
    onRunSlashCommand: (String) -> Unit,
    onOpenLiveHub: () -> Unit = {},
    onApproveAction: () -> Unit = {},
    onRejectAction: () -> Unit = {},
    onSetWorkspaceMode: (String) -> Unit = {},
    onOpenBuffy: () -> Unit = {},
    onOpenDesignCanvas: () -> Unit = {}
) {
    val listState = rememberLazyListState()
    val showBottomBar = uiState.activeTab == MainTab.AGENT_ROOM || uiState.messages.isEmpty()

    val streamingText = (uiState.generationState as? GenerationUiState.Streaming)?.partialText
    LaunchedEffect(uiState.messages.size, streamingText?.length) {
        val total = uiState.messages.size + if (streamingText != null) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem((total - 1).coerceAtLeast(0))
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    if (showMenuButton) {
                        IconButton(
                            onClick = onOpenDrawer,
                            modifier = Modifier.testTag("top_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragHandle,
                                contentDescription = stringResource(R.string.action_open_drawer)
                            )
                        }
                    }
                },
                title = {
                    Surface(
                        onClick = onOpenProviders,
                        color = Color.Transparent,
                        shape = CircleShape,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("provider_picker_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = uiState.activeSession?.title
                                    ?: uiState.activeProject?.takeIf { !it.isBuiltIn }?.name
                                    ?: UnifiedAgentBrain.DISPLAY_TITLE,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = uiState.settings.selectedModel.ifBlank { AiProvider.COREX_KEYLESS.defaultModel },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "AI provayder va modelni tanlash",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                actions = {
                    if (uiState.voiceState.isSpeaking) {
                        IconButton(
                            onClick = onStopSpeaking,
                            modifier = Modifier.testTag("stop_tts_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VolumeOff,
                                contentDescription = "Ovozni to'xtatish",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenLiveHub,
                        modifier = Modifier.testTag("top_live_hub_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = "Jonli Brauzer va Hub",
                            tint = if (uiState.showLiveHub) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                    IconButton(
                        onClick = onToggleWorkspace,
                        modifier = Modifier.testTag("top_workspace_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = "Workspace Inspector",
                            tint = if (uiState.showWorkspaceInspector) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                    IconButton(
                        onClick = onNewChat,
                        modifier = Modifier.testTag("top_new_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.action_new_chat),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    val avatarInitial = uiState.accountDisplayName
                        .trim()
                        .firstOrNull { it.isLetterOrDigit() }
                        ?.uppercaseChar()
                        ?.toString()
                        ?: "C"
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("top_settings_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = avatarInitial,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    NavigationBarItem(
                        selected = uiState.activeTab == MainTab.CHAT,
                        onClick = { onSelectMainTab(MainTab.CHAT) },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.ChatBubbleOutline,
                                contentDescription = "Chat"
                            )
                        },
                        label = { Text("Chat") },
                        modifier = Modifier.testTag("nav_tab_chat")
                    )
                    NavigationBarItem(
                        selected = uiState.activeTab == MainTab.AGENT_ROOM,
                        onClick = { onSelectMainTab(MainTab.AGENT_ROOM) },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Xona"
                            )
                        },
                        label = { Text("Xona") },
                        modifier = Modifier.testTag("nav_tab_agent_room")
                    )
                }
            }
        }
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .imePadding()
            .let { if (showBottomBar) it else it.navigationBarsPadding() }

        Column(
            modifier = contentModifier,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (uiState.activeTab == MainTab.AGENT_ROOM) {
                AgentRoomScreen(
                    connectorsCount = uiState.settings.activeConnectorsCount(),
                    remindersCount = uiState.reminders.count { !it.isCompleted },
                    isScreenAgentEnabled = isScreenAgentEnabled,
                    onOpenLiveVoice = onOpenLiveVoice,
                    onOpenScreenAgent = onOpenScreenAgent,
                    onOpenConnectors = onOpenConnectors,
                    onOpenDeviceFiles = onPickDocument,
                    onOpenReminders = onOpenReminders,
                    onOpenTerminal = onOpenTerminal,
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                )
            } else {
                // Compact Freebuff Mobile Mode Switcher (Chat | Code | Buffy | Design)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = uiState.settings.workspaceMode == "CHAT",
                        onClick = { onSetWorkspaceMode("CHAT") },
                        label = { Text("Chat") },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("mode_switch_chat")
                    )
                    FilterChip(
                        selected = uiState.settings.workspaceMode == "CODE",
                        onClick = { onSetWorkspaceMode("CODE") },
                        label = { Text("Code") },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("mode_switch_code")
                    )
                    FilterChip(
                        selected = uiState.activeSessionId == uiState.settings.buffySessionId && uiState.settings.buffySessionId > 0L,
                        onClick = onOpenBuffy,
                        label = { Text("Buffy") },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("mode_chip_buffy")
                    )
                    FilterChip(
                        selected = uiState.showStudioSheet && uiState.studioInitialTab == 0,
                        onClick = onOpenDesignCanvas,
                        label = { Text("Design") },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("mode_chip_design")
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 760.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    if (uiState.settings.wallpaperPath.isNotBlank()) {
                        val wallpaperFile = remember(uiState.settings.wallpaperPath) { File(uiState.settings.wallpaperPath) }
                        if (wallpaperFile.exists()) {
                            AsyncImage(
                                model = wallpaperFile,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = uiState.settings.wallpaperScrimAlpha))
                            )
                        }
                    }
                    if (uiState.messages.isEmpty() && uiState.generationState == GenerationUiState.Idle) {
                        EmptyWelcomeView(
                            activeProject = uiState.activeProject,
                            onStarterClick = onStarterClick,
                            onOpenProvidersClick = onOpenProviders,
                            accountDisplayName = uiState.accountDisplayName,
                            activeModelLabel = uiState.settings.activeModelLabel(),
                            morningBriefingTime = uiState.settings.morningBriefingTime,
                            latestBriefingText = uiState.settings.latestBriefingText,
                            isBriefingLoading = uiState.isBriefingLoading,
                            onRefreshBriefing = onRefreshBriefing,
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 760.dp)
                        )
                    } else {
                        val lastModelId = uiState.messages.lastOrNull { it.role == "model" }?.id
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 760.dp)
                        ) {
                            itemsIndexed(uiState.messages, key = { _, msg -> msg.id }) { _, message ->
                                val artifact = message.artifactId?.let { uiState.artifactsById[it] }
                                MessageBubble(
                                    message = message,
                                    artifact = artifact,
                                    isLastModelMessage = message.id == lastModelId,
                                    onCopyText = onCopyText,
                                    onSpeakText = onSpeakText,
                                    onRegenerate = onRegenerate,
                                    onOpenArtifact = onOpenArtifact,
                                    onFollowUpClick = onStarterClick,
                                    onEditMessage = onEditMessage,
                                    onResendMessage = onResendMessage,
                                    onDeleteMessage = onDeleteMessage,
                                    onPreviewImage = onPreviewImage,
                                    onPlayVideo = onPlayVideo,
                                    onSaveMediaFile = onSaveMediaFile,
                                    onOpenMediaFile = onOpenMediaFile,
                                    onShareMediaFile = onShareMediaFile
                                )
                            }

                            when (val gen = uiState.generationState) {
                                is GenerationUiState.Thinking -> {
                                    item(key = "thinking_row") {
                                        ThinkingIndicatorCard(statusText = gen.statusText)
                                    }
                                }
                                is GenerationUiState.Streaming -> {
                                    item(key = "streaming_row") {
                                        StreamingBubbleCard(
                                            partialText = gen.partialText,
                                            statusText = gen.statusText,
                                            onCopy = onCopyText
                                        )
                                    }
                                }
                                is GenerationUiState.Error -> {
                                    item(key = "error_row") {
                                        ErrorStatusCard(
                                            message = gen.message,
                                            canRetry = uiState.lastFailedPrompt != null,
                                            showSwitchKeyless = uiState.settings.selectedProvider != AiProvider.COREX_KEYLESS,
                                            onRetry = onRetry,
                                            onSwitchKeyless = onSwitchToKeyless,
                                            onDismiss = onDismissError
                                        )
                                    }
                                }
                                GenerationUiState.Idle -> Unit
                            }
                        }
                    }
                }

                val screenAgentStatus by ScreenAgentBridge.status.collectAsStateWithLifecycle()
                if (uiState.settings.screenAgentAutoWatch && screenAgentStatus.isWatching) {
                    ScreenAgentFloatingWatcherIndicator(
                        status = screenAgentStatus,
                        onStopAutoWatch = onStopAutoWatch
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FreebuffGoalBanner(
                        goalText = uiState.activeGoal,
                        onClear = onClearActiveGoal
                    )

                    FreebuffQueueBar(
                        queue = uiState.queuedMessages,
                        onSendNow = onSendQueuedNow,
                        onMoveUp = onMoveQueuedUp,
                        onRemove = onRemoveQueued,
                        onClear = onClearQueue
                    )

                    val slashQuery = if (uiState.composerText.startsWith("/") && !uiState.composerText.contains(" ")) {
                        uiState.composerText
                    } else null
                    if (slashQuery != null) {
                        FreebuffSlashMenu(
                            query = slashQuery,
                            onSelect = { spec ->
                                if (spec.insertsArg) {
                                    onComposerTextChanged("${spec.command} ")
                                } else {
                                    onRunSlashCommand(spec.command)
                                }
                            },
                            onDismiss = { onComposerTextChanged("") }
                        )
                    } else {
                        val lastToken = uiState.composerText.substringAfterLast(' ', uiState.composerText)
                        if (lastToken.startsWith("@") && !lastToken.contains("\n")) {
                            FreebuffMentionMenu(
                                query = lastToken.removePrefix("@"),
                                workspaceFiles = uiState.workspaceFiles,
                                artifacts = uiState.artifactsById.values.toList(),
                                onSelect = { item ->
                                    val prefix = uiState.composerText.dropLast(lastToken.length)
                                    onComposerTextChanged(prefix + item.insertText)
                                },
                                onDismiss = {
                                    val prefix = uiState.composerText.dropLast(lastToken.length)
                                    onComposerTextChanged(prefix)
                                }
                            )
                        }
                    }

                    val pendingApproval = uiState.pendingApproval
                    if (pendingApproval != null) {
                        FreebuffApproveCard(
                            action = pendingApproval,
                            onApprove = onApproveAction,
                            onReject = onRejectAction
                        )
                    }

                    ChatComposer(
                        text = uiState.composerText,
                        pendingImagePath = uiState.pendingImagePath,
                        pendingAttachment = uiState.pendingAttachment,
                        pendingAttachments = uiState.pendingAttachments,
                        isGenerating = uiState.generationState is GenerationUiState.Thinking ||
                            uiState.generationState is GenerationUiState.Streaming,
                        isListening = uiState.voiceState.isListening,
                        partialTranscript = uiState.voiceState.partialTranscript,
                        onTextChanged = onComposerTextChanged,
                        onPickImage = onPickImage,
                        onTakePhoto = onTakePhoto,
                        onPickDocument = onPickDocument,
                        onOpenMediaStudio = onOpenMediaStudio,
                        onClearPendingImage = onClearPendingImage,
                        onClearPendingAttachment = onClearPendingAttachment,
                        onRemovePendingAttachment = onRemovePendingAttachment,
                        onMicClick = onMicClick,
                        onLiveVoiceClick = onOpenLiveVoice,
                        onSendClick = onSendClick,
                        onStopGeneration = onStopGeneration,
                        modifier = Modifier.fillMaxWidth()
                    )

                    FreebuffComposerMetaBar(
                        modelLabel = uiState.settings.selectedModel,
                        executionTarget = ExecutionTarget.fromName(uiState.settings.executionTarget),
                        activeModeLabel = uiState.activeSubagentMode,
                        workspaceFileCount = uiState.workspaceFiles.size,
                        onPickModel = onOpenProviders,
                        onPickTarget = onPickExecutionTarget,
                        onOpenWorkspace = onToggleWorkspace,
                        onClearMode = onClearActiveSubagentMode,
                        onOpenLiveHub = onOpenLiveHub
                    )
                }
            }
        }
    }
}

@Composable
private fun ScreenAgentFloatingWatcherIndicator(
    status: com.example.accessibility.ScreenAgentStatus,
    onStopAutoWatch: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 760.dp)
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("floating_screen_watcher_indicator")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Ekran kuzatilmoqda (${status.watchIntervalMs / 1000.0}s • #${status.watchTickCount})",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                if (status.activePackageName.isNotBlank()) {
                    Text(
                        text = status.activePackageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            TextButton(
                onClick = onStopAutoWatch,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("stop_auto_watch_button")
            ) {
                Text("To'xtatish", color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun ThinkingIndicatorCard(statusText: String) {
    val transition = rememberInfiniteTransition(label = "ThinkingPulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "SparkAlpha"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            Brush.linearGradient(
                CoreXBrandTokens.sparkGradient.map { it.copy(alpha = 0.55f * pulseAlpha) }
            )
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                CoreXBrandTokens.sparkGradient.map { it.copy(alpha = pulseAlpha) }
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            LinearProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
private fun StreamingBubbleCard(
    partialText: String,
    statusText: String?,
    onCopy: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(CoreXBrandTokens.sparkGradient))
                    .padding(1.5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = statusText ?: "CoreX yozmoqda...",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        MarkdownTextRenderer(
            text = partialText,
            onCopyCode = onCopy
        )
    }
}

@Composable
private fun ErrorStatusCard(
    message: String,
    canRetry: Boolean,
    showSwitchKeyless: Boolean,
    onRetry: () -> Unit,
    onSwitchKeyless: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isAppCheckError = message.contains("App Check", ignoreCase = true)
    val debugToken = remember(isAppCheckError) {
        if (isAppCheckError) com.example.ai.getLocalAppCheckDebugToken(context) else null
    }
    var tokenCopied by remember(debugToken) { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            if (isAppCheckError) {
                Text(
                    text = if (debugToken != null) {
                        "Telefoningizdagi debug APK tokeni Firebase App Check'da ro'yxatdan o'tmagan. Tokenni nusxalab Firebase Console → App Check → Apps → com.aistudio.ziyoai.kqmxrt → Manage debug tokens ga qo'shing."
                    } else {
                        "App Check tokeni tasdiqlanmadi. Firebase Console → App Check bo'limida debug tokenni ro'yxatdan o'tkazing yoki boshqa API provayder tanlang."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.88f)
                )
                if (debugToken != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
                        ) {
                            Text(
                                text = debugToken,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("App Check Debug Token", debugToken))
                                    tokenCopied = true
                                },
                                modifier = Modifier.testTag("copy_app_check_token_button")
                            ) {
                                Text(if (tokenCopied) "Nusxalandi" else "Nusxalash")
                            }
                        }
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Yopish", color = MaterialTheme.colorScheme.onErrorContainer)
                }
                if (showSwitchKeyless) {
                    Spacer(modifier = Modifier.width(6.dp))
                    OutlinedButton(
                        onClick = onSwitchKeyless,
                        modifier = Modifier.testTag("switch_keyless_button")
                    ) {
                        Text(AiProvider.COREX_KEYLESS.defaultModel, color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
                if (canRetry) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Button(
                        onClick = onRetry,
                        modifier = Modifier.testTag("error_retry_button")
                    ) {
                        Text(stringResource(R.string.retry))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatComposer(
    text: String,
    pendingImagePath: String?,
    pendingAttachment: ChatRepository.SavedAttachment?,
    pendingAttachments: List<ChatRepository.SavedAttachment> = emptyList(),
    isGenerating: Boolean,
    isListening: Boolean,
    partialTranscript: String,
    onTextChanged: (String) -> Unit,
    onPickImage: () -> Unit,
    onTakePhoto: () -> Unit,
    onPickDocument: () -> Unit,
    onOpenMediaStudio: () -> Unit,
    onClearPendingImage: () -> Unit,
    onClearPendingAttachment: () -> Unit,
    onRemovePendingAttachment: (String) -> Unit = {},
    onMicClick: () -> Unit,
    onLiveVoiceClick: () -> Unit,
    onSendClick: () -> Unit,
    onStopGeneration: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    val activeHalo = isGenerating || isListening || isFocused
    val haloTransition = rememberInfiniteTransition(label = "ComposerHalo2027")
    val haloSweep by haloTransition.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isGenerating || isListening) 1800 else 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ComposerSweep"
    )

    val borderBrush = if (activeHalo) {
        Brush.linearGradient(
            colors = CoreXBrandTokens.sparkGradient.map {
                it.copy(alpha = if (isGenerating || isListening) 0.90f else 0.55f)
            },
            start = Offset(haloSweep * 320f, 0f),
            end = Offset(haloSweep * 320f + 280f, 160f)
        )
    } else {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
            )
        )
    }

    val canSend = text.isNotBlank() ||
        !pendingImagePath.isNullOrBlank() ||
        pendingAttachment != null

    Surface(
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(if (activeHalo) 1.5.dp else 1.dp, borderBrush),
        tonalElevation = if (activeHalo) 4.dp else 1.dp,
        shadowElevation = if (activeHalo) 8.dp else 4.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            AnimatedVisibility(visible = isListening) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = partialTranscript.ifBlank { "Gapiring, CoreX tinglamoqda..." },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (!pendingImagePath.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .size(76.dp)
                ) {
                    AsyncImage(
                        model = File(pendingImagePath),
                        contentDescription = "Tanlangan rasm",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp))
                    )
                    IconButton(
                        onClick = onClearPendingImage,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .testTag("clear_attached_image")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Rasmni olib tashlash",
                                modifier = Modifier
                                    .padding(4.dp)
                                    .size(16.dp)
                            )
                        }
                    }
                }
            }

            val allPending = pendingAttachments.ifEmpty { listOfNotNull(pendingAttachment) }
            if (allPending.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (allPending.size > 1) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${allPending.size}/9",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                    allPending.forEach { file ->
                        val sizeLabel = when {
                            file.sizeBytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", file.sizeBytes / (1024f * 1024f))
                            file.sizeBytes > 0L -> "${(file.sizeBytes / 1024L).coerceAtLeast(1L)} KB"
                            else -> ""
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 10.dp, end = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (sizeLabel.isNotBlank()) "${file.displayName} · $sizeLabel" else file.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 180.dp)
                                )
                                IconButton(
                                    onClick = {
                                        if (allPending.size <= 1) onClearPendingAttachment()
                                        else onRemovePendingAttachment(file.path)
                                    },
                                    modifier = Modifier.testTag("clear_attached_file")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Faylni olib tashlash",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Single clean Gemini/Claude floating pill row: (+) [Input] [Mic] [Voice/Send]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { showAttachSheet = true },
                    modifier = Modifier.testTag("composer_plus_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Rasm, fayl yoki studio qo'shish",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                OutlinedTextField(
                    value = text,
                    onValueChange = onTextChanged,
                    placeholder = {
                        Text(
                            text = "Yozing... (/, @, !cmd)",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { isFocused = it.isFocused }
                        .testTag("chat_composer_input")
                )

                IconButton(
                    onClick = onMicClick,
                    modifier = Modifier.testTag("voice_mic_button")
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = stringResource(R.string.action_voice_input),
                        tint = if (isListening) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                if (isGenerating) {
                    if (canSend) {
                        IconButton(
                            onClick = onSendClick,
                            modifier = Modifier.testTag("queue_send_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Navbatga qo'shish",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onStopGeneration,
                        modifier = Modifier.testTag("stop_generation_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.errorContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = stringResource(R.string.action_stop),
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else if (canSend) {
                    val sendScale by animateFloatAsState(
                        targetValue = 1.04f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "SendBtnScale"
                    )
                    IconButton(
                        onClick = onSendClick,
                        modifier = Modifier
                            .graphicsLayer {
                                scaleX = sendScale
                                scaleY = sendScale
                            }
                            .testTag("send_message_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(CoreXBrandTokens.ctaBrush()),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(R.string.action_send),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    IconButton(
                        onClick = onLiveVoiceClick,
                        modifier = Modifier.testTag("composer_live_voice_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = "Jonli ovozli suhbat",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Gemini-style Clean Attachment Sheet (Kamera, Fayl, Suratlar, Media Studio)
    if (showAttachSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAttachSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ComposerTileAction(
                        icon = Icons.Rounded.CameraAlt,
                        label = "Kamera",
                        testTag = "camera_capture_button",
                        onClick = {
                            showAttachSheet = false
                            onTakePhoto()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ComposerTileAction(
                        icon = Icons.Rounded.UploadFile,
                        label = "Fayl / PDF",
                        testTag = "attach_file_button",
                        onClick = {
                            showAttachSheet = false
                            onPickDocument()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ComposerTileAction(
                        icon = Icons.Rounded.PhotoLibrary,
                        label = "Suratlar",
                        testTag = "attach_image_button",
                        onClick = {
                            showAttachSheet = false
                            onPickImage()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Surface(
                    onClick = {
                        showAttachSheet = false
                        onOpenMediaStudio()
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("composer_media_studio_tile")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Chatda yaratish: Rasm, PDF/Word, MP4 Video",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun ComposerTileAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .heightIn(min = 92.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}


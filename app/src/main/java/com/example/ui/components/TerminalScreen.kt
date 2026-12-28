package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.terminal.OpenCodeClient
import com.example.terminal.TerminalExecutor
import com.example.terminal.TerminalHistoryStore
import com.example.terminal.TerminalResult
import kotlinx.coroutines.launch
import java.io.File

private val ConsoleCanvas = Color(0xFF0A0F1C)
private val ConsoleCard = Color(0xFF111827)
private val ConsoleBorder = Color(0xFF283447)
private val ConsoleChipBg = Color(0xFF172133)
private val ConsolePrompt = Color(0xFF38BDF8)
private val ConsoleOpenCode = Color(0xFF4ADE80)
private val ConsoleOutput = Color(0xFFE2E8F0)
private val ConsoleMuted = Color(0xFF94A3B8)
private val ConsoleError = Color(0xFFF87171)
private val ConsoleSuccessBg = Color(0xFF065F46)
private val ConsoleOpenCodeBg = Color(0xFF14532D)
private val ConsoleErrorBg = Color(0xFF7F1D1D)

private enum class TerminalMode {
    SHELL,
    OPENCODE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalScreen(
    openCodeEnabled: Boolean = false,
    openCodeEndpoint: String = "",
    openCodeApiKey: String = "",
    onOpenConnectors: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val workingDir = remember(context) {
        File(context.filesDir, "agent_workspace").apply { mkdirs() }
    }

    var mode by remember { mutableStateOf(TerminalMode.SHELL) }
    var inputCommand by remember { mutableStateOf("") }
    var isRunning by remember { mutableStateOf(false) }
    var historyCursor by remember { mutableIntStateOf(-1) }
    val history = remember { mutableStateListOf<TerminalResult>() }
    val listState = rememberLazyListState()

    val modeCommands by remember {
        derivedStateOf {
            history
                .filter { it.isOpenCode == (mode == TerminalMode.OPENCODE) }
                .map { it.command }
                .asReversed()
                .distinct()
        }
    }

    LaunchedEffect(Unit) {
        val loaded = TerminalHistoryStore.load(context)
        if (loaded.isNotEmpty() && history.isEmpty()) {
            history.addAll(loaded)
            listState.scrollToItem(history.lastIndex)
        }
    }

    val shellQuickCommands = remember {
        listOf(
            "pwd",
            "ls -la",
            "uname -a",
            "df -h",
            "getprop ro.product.model",
            "uptime",
            "id"
        )
    }

    val openCodeQuickPrompts = remember {
        listOf(
            "Kotlin regex: +998 telefon raqam",
            "Compose LazyColumn key best practice",
            "Git commit xabari yozish shabloni",
            "OkHttp timeout xatolarini ushlash"
        )
    }

    val activeChips = if (mode == TerminalMode.SHELL) shellQuickCommands else openCodeQuickPrompts

    fun copyOutput(result: TerminalResult) {
        val prefix = if (result.isOpenCode) "opencode> " else "$ "
        val text = buildString {
            append(prefix).append(result.command)
            if (result.output.isNotBlank()) append("\n").append(result.output)
            if (result.errorOutput.isNotBlank()) append("\n").append(result.errorOutput)
        }
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("CoreX Terminal", text))
        scope.launch {
            snackbarHostState.showSnackbar("Buferga nusxalandi")
        }
    }

    fun recallPrevious() {
        val cmds = modeCommands
        if (cmds.isEmpty()) return
        val next = (historyCursor + 1).coerceAtMost(cmds.lastIndex)
        historyCursor = next
        inputCommand = cmds[next]
    }

    fun recallNext() {
        val cmds = modeCommands
        if (cmds.isEmpty() || historyCursor < 0) return
        val next = historyCursor - 1
        historyCursor = next
        inputCommand = if (next < 0) "" else cmds[next]
    }

    fun clearHistory() {
        history.clear()
        historyCursor = -1
        scope.launch {
            TerminalHistoryStore.clear(context)
            snackbarHostState.showSnackbar("Terminal tarixi tozalandi")
        }
    }

    fun submitInput(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isBlank() || isRunning) return
        if (mode == TerminalMode.SHELL && trimmed.equals("clear", ignoreCase = true)) {
            clearHistory()
            inputCommand = ""
            return
        }
        if (mode == TerminalMode.OPENCODE && !openCodeEnabled) {
            scope.launch {
                snackbarHostState.showSnackbar("Avval Connectors bo'limida OpenCode API ni ulang")
            }
            onOpenConnectors()
            return
        }

        scope.launch {
            isRunning = true
            inputCommand = ""
            historyCursor = -1
            val res = if (mode == TerminalMode.OPENCODE) {
                OpenCodeClient.sendPrompt(
                    prompt = trimmed,
                    endpoint = openCodeEndpoint,
                    apiKey = openCodeApiKey,
                    recentContext = history.toList()
                )
            } else {
                TerminalExecutor.executeCommand(trimmed, workingDir = workingDir)
            }
            history.add(res)
            if (history.size > 50) {
                history.removeRange(0, history.size - 50)
            }
            TerminalHistoryStore.save(context, history.toList())
            isRunning = false
            if (history.isNotEmpty()) {
                listState.animateScrollToItem(history.lastIndex)
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (mode == TerminalMode.OPENCODE) {
                                Icons.Rounded.AutoAwesome
                            } else {
                                Icons.Rounded.Terminal
                            },
                            contentDescription = null,
                            tint = if (mode == TerminalMode.OPENCODE) ConsoleOpenCode else ConsolePrompt
                        )
                        Column {
                            Text(
                                text = "Terminal & OpenCode",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    mode == TerminalMode.OPENCODE && openCodeEnabled -> "OpenCode AI rejimi • saqlangan tarix"
                                    mode == TerminalMode.OPENCODE -> "OpenCode ulanmagan"
                                    else -> "Mahalliy Android shell • saqlangan tarix"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (openCodeEnabled) ConsoleOpenCode else ConsoleMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("terminal_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Orqaga",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenConnectors,
                        modifier = Modifier.testTag("terminal_opencode_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "OpenCode sozlamalari",
                            tint = ConsoleMuted
                        )
                    }
                    if (history.isNotEmpty()) {
                        IconButton(
                            onClick = { clearHistory() },
                            modifier = Modifier.testTag("terminal_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Tarixni tozalash",
                                tint = ConsoleMuted
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ConsoleCard,
                    titleContentColor = Color.White
                )
            )
        },
        containerColor = ConsoleCanvas
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Mode Switcher (Shell / OpenCode AI)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = {
                        mode = TerminalMode.SHELL
                        historyCursor = -1
                    },
                    color = if (mode == TerminalMode.SHELL) ConsoleChipBg else ConsoleCard,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (mode == TerminalMode.SHELL) ConsolePrompt else ConsoleBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("terminal_mode_shell")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Terminal,
                            contentDescription = null,
                            tint = if (mode == TerminalMode.SHELL) ConsolePrompt else ConsoleMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Shell",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (mode == TerminalMode.SHELL) Color.White else ConsoleMuted,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    onClick = {
                        mode = TerminalMode.OPENCODE
                        historyCursor = -1
                    },
                    color = if (mode == TerminalMode.OPENCODE) Color(0xFF0F2A1D) else ConsoleCard,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (mode == TerminalMode.OPENCODE) ConsoleOpenCode else ConsoleBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("terminal_mode_opencode")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (mode == TerminalMode.OPENCODE) ConsoleOpenCode else ConsoleMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "OpenCode AI",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (mode == TerminalMode.OPENCODE) Color.White else ConsoleMuted,
                            maxLines = 1
                        )
                    }
                }
            }

            // OpenCode status bar
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ConsoleCard,
                border = BorderStroke(1.dp, ConsoleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (openCodeEnabled) Color(0xFF22C55E) else ConsoleMuted)
                    )
                    Text(
                        text = if (openCodeEnabled) {
                            "OpenCode API: ${openCodeEndpoint.ifBlank { "Sozlangan" }}"
                        } else {
                            "OpenCode ulanmagan — Connectors bo'limida sozlang"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (openCodeEnabled) ConsoleOutput else ConsoleMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onOpenConnectors,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, ConsoleBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("terminal_connect_opencode_button")
                    ) {
                        Text(
                            text = if (openCodeEnabled) "Sozlash" else "Ulash",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (openCodeEnabled) ConsoleOpenCode else ConsolePrompt
                        )
                    }
                }
            }

            // Horizontally scrollable quick command / prompt chips (48dp touch height)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                activeChips.forEachIndexed { idx, qc ->
                    Surface(
                        onClick = { submitInput(qc) },
                        enabled = !isRunning,
                        color = ConsoleChipBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ConsoleBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("terminal_chip_${mode.name.lowercase()}_$idx")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = qc,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (mode == TerminalMode.OPENCODE) ConsoleOpenCode else ConsolePrompt,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Terminal Output Console
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF060911))
                    .border(1.dp, ConsoleBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                if (history.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = if (mode == TerminalMode.OPENCODE) {
                                Icons.Rounded.AutoAwesome
                            } else {
                                Icons.Rounded.Terminal
                            },
                            contentDescription = null,
                            tint = (if (mode == TerminalMode.OPENCODE) ConsoleOpenCode else ConsolePrompt).copy(alpha = 0.65f),
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (mode == TerminalMode.OPENCODE) {
                                "OpenCode AI rejimi tayyor"
                            } else {
                                "Terminal tayyor"
                            },
                            color = ConsoleOutput,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (mode == TerminalMode.OPENCODE) {
                                "Masofaviy OpenCode API orqali kod yozish va tahlil so'rovlari yuboriladi.\nTarix qurilmada saqlanadi."
                            } else {
                                "Buyruq kiriting yoki tezkor tugmalarni bosing.\nIshchi papka: agent_workspace • Tarix saqlanadi"
                            },
                            color = ConsoleMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(history, key = { it.id }) { item ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(ConsoleCard, RoundedCornerShape(10.dp))
                                    .border(
                                        1.dp,
                                        if (item.isOpenCode) ConsoleOpenCode.copy(alpha = 0.35f) else ConsoleBorder,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (item.isOpenCode) "opencode> ${item.command}" else "$ ${item.command}",
                                        color = if (item.isOpenCode) ConsoleOpenCode else ConsolePrompt,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        color = when {
                                            item.exitCode != 0 -> ConsoleErrorBg
                                            item.isOpenCode -> ConsoleOpenCodeBg
                                            else -> ConsoleSuccessBg
                                        },
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = if (item.isOpenCode) {
                                                if (item.exitCode == 0) {
                                                    "AI • ${item.durationMs}ms"
                                                } else {
                                                    "err ${item.exitCode}"
                                                }
                                            } else {
                                                "exit ${item.exitCode} • ${item.durationMs}ms"
                                            },
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { copyOutput(item) },
                                        modifier = Modifier.testTag("terminal_copy_${item.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Chiqishni nusxalash",
                                            tint = ConsoleMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                if (item.output.isNotBlank()) {
                                    Text(
                                        text = item.output,
                                        color = ConsoleOutput,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(end = 8.dp, top = 2.dp)
                                    )
                                }
                                if (item.errorOutput.isNotBlank()) {
                                    Text(
                                        text = item.errorOutput,
                                        color = ConsoleError,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(end = 8.dp, top = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Input Row with ↑ / ↓ command history recall
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (modeCommands.isNotEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        IconButton(
                            onClick = { recallPrevious() },
                            enabled = !isRunning && historyCursor < modeCommands.lastIndex,
                            modifier = Modifier.testTag("terminal_history_up_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Oldingi buyruq",
                                tint = if (historyCursor < modeCommands.lastIndex) ConsolePrompt else ConsoleMuted.copy(alpha = 0.4f)
                            )
                        }
                        IconButton(
                            onClick = { recallNext() },
                            enabled = !isRunning && historyCursor >= 0,
                            modifier = Modifier.testTag("terminal_history_down_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Keyingi buyruq",
                                tint = if (historyCursor >= 0) ConsolePrompt else ConsoleMuted.copy(alpha = 0.4f)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = inputCommand,
                    onValueChange = {
                        inputCommand = it
                        historyCursor = -1
                    },
                    placeholder = {
                        Text(
                            text = if (mode == TerminalMode.OPENCODE) {
                                "OpenCode AI ga so'rov yozing..."
                            } else {
                                "Buyruq yozing (masalan: ls -la)"
                            },
                            color = ConsoleMuted,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("terminal_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    textStyle = LocalTextStyle.current.copy(
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (mode == TerminalMode.OPENCODE) ConsoleOpenCode else ConsolePrompt,
                        unfocusedBorderColor = ConsoleBorder,
                        cursorColor = if (mode == TerminalMode.OPENCODE) ConsoleOpenCode else ConsolePrompt,
                        focusedContainerColor = ConsoleCard,
                        unfocusedContainerColor = ConsoleCard
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submitInput(inputCommand) })
                )

                Button(
                    onClick = { submitInput(inputCommand) },
                    enabled = inputCommand.isNotBlank() && !isRunning,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (mode == TerminalMode.OPENCODE) Color(0xFF15803D) else Color(0xFF0284C7),
                        disabledContainerColor = ConsoleChipBg
                    ),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .size(54.dp)
                        .testTag("terminal_send_button")
                ) {
                    if (isRunning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = if (mode == TerminalMode.OPENCODE) {
                                "OpenCode so'rovini yuborish"
                            } else {
                                "Buyruqni bajarish"
                            },
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

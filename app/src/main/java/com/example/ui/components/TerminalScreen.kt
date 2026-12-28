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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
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
import androidx.compose.runtime.getValue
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
import com.example.terminal.TerminalExecutor
import com.example.terminal.TerminalResult
import kotlinx.coroutines.launch
import java.io.File

private val ConsoleCanvas = Color(0xFF0A0F1C)
private val ConsoleCard = Color(0xFF111827)
private val ConsoleBorder = Color(0xFF283447)
private val ConsoleChipBg = Color(0xFF172133)
private val ConsolePrompt = Color(0xFF38BDF8)
private val ConsoleOutput = Color(0xFFE2E8F0)
private val ConsoleMuted = Color(0xFF94A3B8)
private val ConsoleError = Color(0xFFF87171)
private val ConsoleSuccessBg = Color(0xFF065F46)
private val ConsoleErrorBg = Color(0xFF7F1D1D)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalScreen(
    openCodeEnabled: Boolean = false,
    openCodeEndpoint: String = "",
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

    var inputCommand by remember { mutableStateOf("") }
    var isRunning by remember { mutableStateOf(false) }
    val history = remember { mutableStateListOf<TerminalResult>() }
    val listState = rememberLazyListState()

    val quickCommands = remember {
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

    fun copyOutput(result: TerminalResult) {
        val text = buildString {
            append("$ ").append(result.command)
            if (result.output.isNotBlank()) append("\n").append(result.output)
            if (result.errorOutput.isNotBlank()) append("\n").append(result.errorOutput)
        }
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("CoreX Terminal", text))
        scope.launch {
            snackbarHostState.showSnackbar("Buferga nusxalandi")
        }
    }

    fun runCommand(cmd: String) {
        val trimmed = cmd.trim()
        if (trimmed.isBlank() || isRunning) return
        if (trimmed.equals("clear", ignoreCase = true)) {
            history.clear()
            inputCommand = ""
            return
        }
        scope.launch {
            isRunning = true
            inputCommand = ""
            val res = TerminalExecutor.executeCommand(trimmed, workingDir = workingDir)
            history.add(res)
            isRunning = false
            if (history.isNotEmpty()) {
                listState.animateScrollToItem(history.size - 1)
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
                            imageVector = Icons.Rounded.Terminal,
                            contentDescription = null,
                            tint = ConsolePrompt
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
                                text = if (openCodeEnabled) {
                                    "OpenCode ulangan"
                                } else {
                                    "Mahalliy Android shell"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (openCodeEnabled) Color(0xFF4ADE80) else ConsoleMuted,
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
                            onClick = { history.clear() },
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
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                        .padding(horizontal = 12.dp, vertical = 8.dp),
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
                            color = ConsolePrompt
                        )
                    }
                }
            }

            // Horizontally scrollable quick command chips (48dp touch height)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickCommands.forEach { qc ->
                    Surface(
                        onClick = { runCommand(qc) },
                        enabled = !isRunning,
                        color = ConsoleChipBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ConsoleBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("terminal_chip_${qc.replace(' ', '_')}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = qc,
                                style = MaterialTheme.typography.labelMedium,
                                color = ConsolePrompt,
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
                            imageVector = Icons.Rounded.Terminal,
                            contentDescription = null,
                            tint = ConsolePrompt.copy(alpha = 0.6f),
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Terminal tayyor",
                            color = ConsoleOutput,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Buyruq kiriting yoki yuqoridagi tezkor tugmalarni bosing.\nIshchi papka: agent_workspace",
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
                                    .border(1.dp, ConsoleBorder, RoundedCornerShape(10.dp))
                                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "$ ${item.command}",
                                        color = ConsolePrompt,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        color = if (item.exitCode == 0) ConsoleSuccessBg else ConsoleErrorBg,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "exit ${item.exitCode} • ${item.durationMs}ms",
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

            // Input Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputCommand,
                    onValueChange = { inputCommand = it },
                    placeholder = {
                        Text(
                            text = "Buyruq yozing (masalan: ls -la)",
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
                        focusedBorderColor = ConsolePrompt,
                        unfocusedBorderColor = ConsoleBorder,
                        cursorColor = ConsolePrompt,
                        focusedContainerColor = ConsoleCard,
                        unfocusedContainerColor = ConsoleCard
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { runCommand(inputCommand) })
                )

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = { runCommand(inputCommand) },
                    enabled = inputCommand.isNotBlank() && !isRunning,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0284C7),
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
                            contentDescription = "Buyruqni bajarish",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

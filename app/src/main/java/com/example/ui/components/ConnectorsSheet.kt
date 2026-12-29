package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.connectors.ConnectorActionResult
import com.example.connectors.InstagramComment
import com.example.connectors.InstagramMediaItem
import com.example.data.UserSettings
import com.example.data.WebhookConfig
import com.example.mcp.McpServerConfig
import com.example.ui.theme.CoreXBrandTokens

private enum class ConnectorFilter(val label: String) {
    ALL("Hammasi"),
    GOOGLE("Google & Bulut"),
    DEV_TOOLS("IG · Git · OpenCode · MCP")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectorsSheet(
    settings: UserSettings,
    isBusy: Boolean,
    lastActionResult: ConnectorActionResult?,
    onConnectGoogle: () -> Unit,
    onDisconnectGoogle: () -> Unit,
    onTestGoogleDrive: () -> Unit,
    onTestGmail: () -> Unit,
    onTestCalendar: () -> Unit,
    onSaveGitHub: (token: String, username: String) -> Unit,
    onFetchGitHubRepos: () -> Unit,
    onSaveTelegram: (botToken: String, chatId: String) -> Unit,
    onVerifyTelegramBot: () -> Unit,
    onSendTestTelegram: (text: String) -> Unit,
    onAddWebhook: (name: String, url: String, method: String) -> Unit,
    onTriggerWebhook: (WebhookConfig) -> Unit,
    onRemoveWebhook: (String) -> Unit,
    onAddMcpServer: (name: String, url: String, apiKey: String) -> Unit = { _, _, _ -> },
    onTestMcpServer: (McpServerConfig) -> Unit = {},
    onToggleMcpApproved: (id: String, approved: Boolean) -> Unit = { _, _ -> },
    onImportAgentsMcpJson: () -> Unit = {},
    onRemoveMcpServer: (String) -> Unit = {},
    onSaveInstagram: (token: String, userId: String, username: String) -> Unit = { _, _, _ -> },
    onVerifyInstagram: () -> Unit = {},
    onFetchInstagramMedia: () -> Unit = {},
    instagramMediaItems: List<InstagramMediaItem> = emptyList(),
    selectedInstagramMediaId: String = "",
    instagramComments: List<InstagramComment> = emptyList(),
    onLoadInstagramComments: (mediaId: String) -> Unit = {},
    onReplyInstagramComment: (commentId: String, message: String) -> Unit = { _, _ -> },
    onDisconnectInstagram: () -> Unit = {},
    onSaveOpenCode: (enabled: Boolean, endpoint: String, apiKey: String) -> Unit = { _, _, _ -> },
    onTestOpenCode: (endpoint: String, apiKey: String) -> Unit = { _, _ -> },
    onDisconnectOpenCode: () -> Unit = {},
    onOpenTerminal: () -> Unit = {},
    onDismiss: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf(ConnectorFilter.ALL) }
    var showAddWebhookDialog by remember { mutableStateOf(false) }
    var showAddMcpDialog by remember { mutableStateOf(false) }
    var showIgCommentsDialog by remember { mutableStateOf(false) }

    var ghToken by remember(settings.githubToken) { mutableStateOf(settings.githubToken) }
    var ghUser by remember(settings.githubUsername) { mutableStateOf(settings.githubUsername) }
    var tgToken by remember(settings.telegramBotToken) { mutableStateOf(settings.telegramBotToken) }
    var tgChatId by remember(settings.telegramChatId) { mutableStateOf(settings.telegramChatId) }
    var tgTestText by remember { mutableStateOf("Salom! CoreX orqali test xabar.") }
    var igToken by remember(settings.instagramAccessToken) { mutableStateOf(settings.instagramAccessToken) }
    var igUserId by remember(settings.instagramUserId) { mutableStateOf(settings.instagramUserId) }
    var ocEndpoint by remember(settings.openCodeEndpoint) { mutableStateOf(settings.openCodeEndpoint) }
    var ocApiKey by remember(settings.openCodeApiKey) { mutableStateOf(settings.openCodeApiKey) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header row with + Webhook gradient CTA (Screenshot 6)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Connectors",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Bulut, Git, AI va Tashqi Xizmatlar • ${settings.activeConnectorsCount()} faol",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val brush = CoreXBrandTokens.ctaBrush()
                Button(
                    onClick = { showAddWebhookDialog = true },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("add_webhook_button")
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .background(brush)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Webhook",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                    }
                }
            }

            // Filter Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ConnectorFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label) },
                        shape = CircleShape,
                        modifier = Modifier.testTag("connector_filter_${filter.name}")
                    )
                }
            }

            if (isBusy) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        text = "Xizmat bilan bog'lanilmoqda...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            lastActionResult?.let { res ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (res.success) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = res.summary,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (res.success) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            }
                        )
                        if (res.details.isNotBlank()) {
                            Text(
                                text = res.details,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (res.success) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                }
                            )
                        }
                    }
                }
            }

            // Google Workspace Section
            if (selectedFilter == ConnectorFilter.ALL || selectedFilter == ConnectorFilter.GOOGLE) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (settings.googleWorkspaceConnected) {
                                    Icons.Rounded.CloudDone
                                } else {
                                    Icons.Rounded.Power
                                },
                                contentDescription = null,
                                tint = if (settings.googleWorkspaceConnected) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Google Workspace (Drive, Gmail, Calendar)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = if (settings.googleWorkspaceConnected) {
                                        "Ulangan: ${settings.googleWorkspaceEmail.ifBlank { "Google hisobi" }}"
                                    } else {
                                        "Ulanmagan — real Drive, Gmail va Taqvim uchun ulang"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!settings.googleWorkspaceConnected || settings.googleAccessToken.isBlank()) {
                            GradientPillButton(
                                text = "Google bilan ulash (Sign in with Google)",
                                onClick = onConnectGoogle,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("google_workspace_connect_button")
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onTestGoogleDrive,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("test_drive_button")
                                ) {
                                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Drive fayllar")
                                }
                                OutlinedButton(
                                    onClick = onTestGmail,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("test_gmail_button")
                                ) {
                                    Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Gmail xatlar")
                                }
                                OutlinedButton(
                                    onClick = onTestCalendar,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("test_calendar_button")
                                ) {
                                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Calendar")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onConnectGoogle,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("Qayta ulash")
                                }
                                TextButton(
                                    onClick = onDisconnectGoogle,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("google_workspace_disconnect_button")
                                ) {
                                    Text("Uzish", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            // Instagram, GitHub, Telegram, MCP & Webhook section
            if (selectedFilter == ConnectorFilter.ALL || selectedFilter == ConnectorFilter.DEV_TOOLS) {
                // Instagram Graph API Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDone,
                                    contentDescription = null,
                                    tint = if (settings.instagramAccessToken.isNotBlank()) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Column {
                                    Text(
                                        text = "Instagram (Graph API)",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = if (settings.instagramAccessToken.isNotBlank()) {
                                            if (settings.instagramUsername.isNotBlank()) {
                                                "Ulangan: @${settings.instagramUsername}"
                                            } else {
                                                "Token saqlangan"
                                            }
                                        } else {
                                            "Ulanmagan — profil, postlar, statistika va post joylash"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (settings.instagramAccessToken.isNotBlank()) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Ulangan",
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }

                        OutlinedTextField(
                            value = igToken,
                            onValueChange = { igToken = it },
                            label = { Text("Instagram Graph Access Token") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("instagram_token_input")
                        )
                        OutlinedTextField(
                            value = igUserId,
                            onValueChange = { igUserId = it },
                            label = { Text("IG User ID (ixtiyoriy — avtomatik topiladi)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("instagram_user_id_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GradientPillButton(
                                text = "Saqlash",
                                onClick = { onSaveInstagram(igToken, igUserId, settings.instagramUsername) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("instagram_save_button")
                            )
                            OutlinedButton(
                                onClick = {
                                    onSaveInstagram(igToken, igUserId, settings.instagramUsername)
                                    onVerifyInstagram()
                                },
                                enabled = igToken.isNotBlank(),
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("instagram_verify_button")
                            ) {
                                Text("Tekshirish")
                            }
                        }

                        if (settings.instagramAccessToken.isNotBlank()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onFetchInstagramMedia,
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("instagram_media_button")
                                    ) {
                                        Text("Postlar", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            onFetchInstagramMedia()
                                            showIgCommentsDialog = true
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("instagram_comments_button")
                                    ) {
                                        Text("Kommentlar", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = {
                                            igToken = ""
                                            igUserId = ""
                                            onDisconnectInstagram()
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("instagram_disconnect_button")
                                    ) {
                                        Text("Instagramni uzish", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }

                // GitHub Card (Screenshot 015406)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Code, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                                Column {
                                    Text(
                                        text = "GitHub",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = if (settings.githubToken.isNotBlank() || settings.githubUsername.isNotBlank()) {
                                            "Sozlangan (${settings.githubUsername.ifBlank { "Token" }})"
                                        } else {
                                            "Ulanmagan"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (settings.githubToken.isNotBlank()) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Ulangan",
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }

                        OutlinedTextField(
                            value = ghUser,
                            onValueChange = { ghUser = it },
                            label = { Text("GitHub Username (masalan: octocat)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = ghToken,
                            onValueChange = { ghToken = it },
                            label = { Text("GitHub Personal Access Token (ixtiyoriy)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GradientPillButton(
                                text = "Saqlash",
                                onClick = { onSaveGitHub(ghToken, ghUser) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("save_github_button")
                            )
                            OutlinedButton(
                                onClick = {
                                    onSaveGitHub(ghToken, ghUser)
                                    onFetchGitHubRepos()
                                },
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("fetch_github_repos_button")
                            ) {
                                Text("Repolarni ko'rish")
                            }
                        }
                    }
                }

                // Telegram Bot API Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Send, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Column {
                                Text(
                                    text = "Telegram (Bot API)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = if (settings.telegramBotToken.isNotBlank()) {
                                        "Bot token saqlangan"
                                    } else {
                                        "Ulanmagan"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedTextField(
                            value = tgToken,
                            onValueChange = { tgToken = it },
                            label = { Text("Telegram Bot Token (@BotFather)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = tgChatId,
                            onValueChange = { tgChatId = it },
                            label = { Text("Chat ID yoki @username") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GradientPillButton(
                                text = "Saqlash",
                                onClick = { onSaveTelegram(tgToken, tgChatId) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("save_telegram_button")
                            )
                            OutlinedButton(
                                onClick = {
                                    onSaveTelegram(tgToken, tgChatId)
                                    onVerifyTelegramBot()
                                },
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("verify_telegram_button")
                            ) {
                                Text("Botni tekshirish")
                            }
                        }

                        if (tgToken.isNotBlank() && tgChatId.isNotBlank()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = tgTestText,
                                    onValueChange = { tgTestText = it },
                                    label = { Text("Xabar matni") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = { onSendTestTelegram(tgTestText) },
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("send_test_telegram_button")
                                ) {
                                    Text("Yuborish")
                                }
                            }
                        }
                    }
                }

                // Webhooks Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Http, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                                Text(
                                    text = "Custom Webhooks (${settings.webhooks.size})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            TextButton(
                                onClick = { showAddWebhookDialog = true },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("+ Qo'shish")
                            }
                        }

                        if (settings.webhooks.isEmpty()) {
                            Text(
                                text = "Hali webhook qo'shilmagan. HTTPS API yoki avtomatizatsiya (n8n, Make, Zapier) ulashingiz mumkin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            settings.webhooks.forEach { hook ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${hook.method} • ${hook.name}",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                            )
                                            Text(
                                                text = hook.url,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { onTriggerWebhook(hook) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Webhook ishga tushirish",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(onClick = { onRemoveWebhook(hook.id) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Webhook o'chirish",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // OpenJarvis Remote MCP Servers Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Power, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text(
                                        text = "MCP Serverlar (OpenJarvis)",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = "${settings.mcpServers.size} ta remote JSON-RPC server",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { showAddMcpDialog = true },
                                shape = CircleShape,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("add_mcp_server_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Qo'shish")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onImportAgentsMcpJson,
                                shape = CircleShape,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("import_agents_mcp_json_button")
                            ) {
                                Text(".agents/mcp.json")
                            }
                        }

                        if (settings.mcpServers.isEmpty()) {
                            Text(
                                text = "Istalgan Streamable HTTP MCP serverini ulang — yangi serverlar xavfsizlik uchun 'Ruxsat kerak' holatida qo'shiladi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            settings.mcpServers.forEach { server ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = if (!server.approved) {
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f))
                                    } else {
                                        null
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = server.name,
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                                )
                                                Text(
                                                    text = server.url,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(onClick = { onTestMcpServer(server) }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PlayArrow,
                                                    contentDescription = "MCP vositalarini tekshirish",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(onClick = { onRemoveMcpServer(server.id) }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = "MCP serverni o'chirish",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (server.approved) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.tertiaryContainer
                                                }
                                            ) {
                                                Text(
                                                    text = if (server.approved) "Tasdiqlangan" else "Ruxsat kerak (Needs approval)",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = if (server.approved) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onTertiaryContainer
                                                    },
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                            TextButton(
                                                onClick = { onToggleMcpApproved(server.id, !server.approved) },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("mcp_approve_toggle_${server.name}")
                                            ) {
                                                Text(
                                                    text = if (server.approved) "Bekor qilish" else "Ruxsat berish",
                                                    color = if (server.approved) {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    } else {
                                                        MaterialTheme.colorScheme.primary
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // OpenCode & Terminal Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Terminal,
                                    contentDescription = null,
                                    tint = if (settings.openCodeEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Column {
                                    Text(
                                        text = "OpenCode (Terminal & API)",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = if (settings.openCodeEnabled) {
                                            "Faol: ${settings.openCodeEndpoint}"
                                        } else {
                                            "O'chirilgan — OpenCode server yoki mahalliy CLI ulash"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (settings.openCodeEnabled) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Ulangan",
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }

                        OutlinedTextField(
                            value = ocEndpoint,
                            onValueChange = { ocEndpoint = it },
                            label = { Text("OpenCode Endpoint URL") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("opencode_endpoint_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextButton(
                                onClick = { ocEndpoint = "http://localhost:8787/v1" },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("preset_freebuff2api_button")
                            ) {
                                Text("Freebuff2API proxy")
                            }
                            TextButton(
                                onClick = { ocEndpoint = "http://localhost:4096" },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("preset_opencode_local_button")
                            ) {
                                Text("OpenCode lokal")
                            }
                        }
                        OutlinedTextField(
                            value = ocApiKey,
                            onValueChange = { ocApiKey = it },
                            label = { Text("OpenCode API Key (ixtiyoriy)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("opencode_api_key_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GradientPillButton(
                                text = "Saqlash",
                                onClick = { onSaveOpenCode(true, ocEndpoint, ocApiKey) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("opencode_save_button")
                            )
                            OutlinedButton(
                                onClick = {
                                    onSaveOpenCode(true, ocEndpoint, ocApiKey)
                                    onTestOpenCode(ocEndpoint, ocApiKey)
                                },
                                enabled = ocEndpoint.isNotBlank(),
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("opencode_test_button")
                            ) {
                                Text("Tekshirish")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenTerminal,
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("opencode_open_terminal_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Terminal,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Terminalni ochish")
                            }
                            if (settings.openCodeEnabled) {
                                TextButton(
                                    onClick = onDisconnectOpenCode,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("opencode_disconnect_button")
                                ) {
                                    Text("Uzish", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showAddWebhookDialog) {
        AddWebhookDialog(
            onConfirm = { name, url, method ->
                onAddWebhook(name, url, method)
                showAddWebhookDialog = false
            },
            onDismiss = { showAddWebhookDialog = false }
        )
    }

    if (showAddMcpDialog) {
        AddMcpServerDialog(
            onConfirm = { name, url, apiKey ->
                onAddMcpServer(name, url, apiKey)
                showAddMcpDialog = false
            },
            onDismiss = { showAddMcpDialog = false }
        )
    }

    if (showIgCommentsDialog) {
        InstagramCommentsDialog(
            mediaItems = instagramMediaItems,
            selectedMediaId = selectedInstagramMediaId,
            comments = instagramComments,
            isBusy = isBusy,
            onRefreshMedia = onFetchInstagramMedia,
            onSelectMedia = onLoadInstagramComments,
            onReplyComment = onReplyInstagramComment,
            onDismiss = { showIgCommentsDialog = false }
        )
    }
}

@Composable
private fun InstagramCommentsDialog(
    mediaItems: List<InstagramMediaItem>,
    selectedMediaId: String,
    comments: List<InstagramComment>,
    isBusy: Boolean,
    onRefreshMedia: () -> Unit,
    onSelectMedia: (String) -> Unit,
    onReplyComment: (commentId: String, message: String) -> Unit,
    onDismiss: () -> Unit
) {
    var replyingCommentId by remember { mutableStateOf<String?>(null) }
    var replyDraft by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Instagram kommentlar",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f)
                )
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (mediaItems.isEmpty()) {
                    Text(
                        text = if (isBusy) "Postlar yuklanmoqda..." else "Postlar topilmadi. Token ruxsatlarini tekshirib qayta urinib ko'ring.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onRefreshMedia,
                        enabled = !isBusy,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Qayta yuklash")
                    }
                } else {
                    Text(
                        text = "Postni tanlang:",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        mediaItems.forEach { item ->
                            val selected = item.id == selectedMediaId
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    replyingCommentId = null
                                    replyDraft = ""
                                    onSelectMedia(item.id)
                                },
                                label = {
                                    Text(
                                        text = "${item.caption.take(18).ifBlank { item.mediaType }} (${item.commentsCount})",
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag("ig_media_chip_${item.id}")
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (selectedMediaId.isBlank()) {
                        Text(
                            text = "Kommentlarini ko'rish uchun yuqoridagi postlardan birini bosing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (comments.isEmpty()) {
                        Text(
                            text = if (isBusy) "Kommentlar yuklanmoqda..." else "Bu postda kommentlar topilmadi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        comments.forEach { comment ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "@${comment.username}",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = comment.timestamp,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = comment.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (replyingCommentId == comment.id) {
                                        OutlinedTextField(
                                            value = replyDraft,
                                            onValueChange = { replyDraft = it },
                                            label = { Text("Javob matni") },
                                            minLines = 1,
                                            maxLines = 3,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("ig_reply_input_${comment.id}")
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Button(
                                                onClick = {
                                                    val textToSend = replyDraft.trim()
                                                    if (textToSend.isNotBlank()) {
                                                        onReplyComment(comment.id, textToSend)
                                                        replyingCommentId = null
                                                        replyDraft = ""
                                                    }
                                                },
                                                enabled = replyDraft.isNotBlank() && !isBusy,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("ig_reply_send_${comment.id}")
                                            ) {
                                                Text("Yuborish")
                                            }
                                            TextButton(
                                                onClick = {
                                                    replyingCommentId = null
                                                    replyDraft = ""
                                                },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("Bekor")
                                            }
                                        }
                                    } else {
                                        TextButton(
                                            onClick = {
                                                replyingCommentId = comment.id
                                                replyDraft = "@${comment.username} "
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("ig_reply_toggle_${comment.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Send,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.size(6.dp))
                                            Text("Javob yozish")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Yopish")
            }
        }
    )
}

@Composable
private fun AddMcpServerDialog(
    onConfirm: (name: String, url: String, apiKey: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }
    var apiKey by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yangi MCP Server") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Server nomi (masalan: Linear / Notion)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Streamable HTTP URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("Bearer API Key (ixtiyoriy)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, url, apiKey) },
                enabled = name.isNotBlank() && (url.startsWith("https://", true) || url.startsWith("http://", true))
            ) {
                Text("Qo'shish")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Bekor qilish")
            }
        }
    )
}

@Composable
private fun AddWebhookDialog(
    onConfirm: (name: String, url: String, method: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }
    var method by remember { mutableStateOf("POST") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yangi HTTPS Webhook") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nomi (masalan: n8n hisobot)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("HTTPS URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("POST", "GET").forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, url, method) },
                enabled = name.isNotBlank() && url.startsWith("https://", ignoreCase = true)
            ) {
                Text("Qo'shish")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Bekor qilish")
            }
        }
    )
}

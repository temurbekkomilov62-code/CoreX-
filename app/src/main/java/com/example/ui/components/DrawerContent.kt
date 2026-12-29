package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Power
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChatSessionEntity
import com.example.data.ProjectEntity

@Composable
fun DrawerSidebarContent(
    projects: List<ProjectEntity>,
    activeProjectId: Long?,
    sessions: List<ChatSessionEntity>,
    activeSessionId: Long?,
    searchQuery: String,
    memoryCount: Int,
    onSearchChanged: (String) -> Unit,
    onNewChat: () -> Unit,
    onSelectProject: (ProjectEntity) -> Unit,
    onCreateProjectClick: () -> Unit,
    onSelectSession: (ChatSessionEntity) -> Unit,
    onRenameSessionClick: (ChatSessionEntity) -> Unit,
    onDeleteSession: (Long) -> Unit,
    onOpenAgentRoom: () -> Unit = {},
    onOpenChatTab: () -> Unit = {},
    onOpenScreenAgent: () -> Unit = {},
    onOpenConnectors: () -> Unit = {},
    onOpenMemory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProviders: () -> Unit = {},
    onOpenReminders: () -> Unit = {},
    onOpenLiveVoice: () -> Unit = {},
    onOpenTerminal: () -> Unit = {},
    onOpenBuffy: () -> Unit = {},
    onOpenDesignCanvas: () -> Unit = {},
    onOpenWhiteboard: () -> Unit = {},
    onOpenRewards: () -> Unit = {},
    onOpenLiveHub: () -> Unit = {},
    onToggleArchiveSession: (Long, Boolean) -> Unit = { _, _ -> },
    archivedSessionIds: Set<Long> = emptySet(),
    xpPoints: Int = 0,
    activeModelSummary: String = "",
    remindersCount: Int = 0,
    connectorsCount: Int = 0,
    isScreenAgentEnabled: Boolean = false,
    tokenSummary: String = "0 tok",
    accountDisplayName: String = "CoreX Workspace",
    cloudSyncedCount: Int = 0,
    onSignOut: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchVisible by remember { mutableStateOf(searchQuery.isNotBlank()) }
    var toolsExpanded by remember { mutableStateOf(false) }
    var showArchived by remember { mutableStateOf(false) }
    val activeSessions = remember(sessions, archivedSessionIds) {
        sessions.filterNot { archivedSessionIds.contains(it.id) }
    }
    val archivedSessions = remember(sessions, archivedSessionIds) {
        sessions.filter { archivedSessionIds.contains(it.id) }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier.fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            // Gemini/Claude-style open header: Brand title + Search toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CoreX",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (activeModelSummary.isNotBlank()) {
                        Text(
                            text = activeModelSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = {
                        if (searchVisible && searchQuery.isNotBlank()) {
                            onSearchChanged("")
                        } else {
                            searchVisible = !searchVisible
                        }
                    },
                    modifier = Modifier.testTag("drawer_search_toggle_button")
                ) {
                    Icon(
                        imageVector = if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = if (searchVisible) "Qidiruvni yopish" else "Suhbatlarni qidirish",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            AnimatedVisibility(visible = searchVisible) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChanged,
                    placeholder = { Text("Suhbatlarni qidirish...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                        unfocusedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 8.dp)
                        .testTag("drawer_search_input")
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Pinned Buffy (single continuous thread at top of sidebar)
            Surface(
                onClick = onOpenBuffy,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(bottom = 6.dp)
                    .testTag("drawer_buffy_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Buffy",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Yagona uzluksiz yordamchi suhbat",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Primary borderless menu items (Gemini / Claude clean rows)
            SidebarActionRow(
                icon = Icons.Outlined.AutoAwesome,
                label = "Xona (Agentlar)",
                testTag = "drawer_agent_room_button",
                onClick = onOpenAgentRoom
            )
            SidebarActionRow(
                icon = Icons.Outlined.ChatBubbleOutline,
                label = "Suhbatlar",
                testTag = "drawer_chats_tab_button",
                onClick = onOpenChatTab
            )
            SidebarActionRow(
                icon = Icons.Outlined.GraphicEq,
                label = "Jonli suhbat",
                testTag = "drawer_live_voice_button",
                onClick = onOpenLiveVoice
            )
            SidebarActionRow(
                icon = Icons.Outlined.Notifications,
                label = if (remindersCount > 0) "Rejalashtirilgan ($remindersCount)" else "Rejalashtirilgan",
                testTag = "drawer_reminders_button",
                onClick = onOpenReminders
            )
            SidebarActionRow(
                icon = Icons.Outlined.Power,
                label = if (connectorsCount > 0) "Connectors ($connectorsCount)" else "Connectors",
                testTag = "drawer_connectors_button",
                onClick = onOpenConnectors
            )
            SidebarActionRow(
                icon = Icons.Rounded.Terminal,
                label = "Terminal & OpenCode",
                testTag = "drawer_terminal_button",
                onClick = onOpenTerminal
            )

            // Compact collapsible secondary tools row so chat history gets plenty of vertical space
            SidebarActionRow(
                icon = Icons.Outlined.Key,
                label = "API va modellar",
                testTag = "drawer_providers_button",
                onClick = onOpenProviders
            )

            AnimatedVisibility(visible = toolsExpanded) {
                Column {
                    SidebarActionRow(
                        icon = Icons.Rounded.Palette,
                        label = "Design Canvas",
                        testTag = "drawer_design_canvas_button",
                        onClick = onOpenDesignCanvas
                    )
                    SidebarActionRow(
                        icon = Icons.Rounded.Draw,
                        label = "Whiteboard",
                        testTag = "drawer_whiteboard_button",
                        onClick = onOpenWhiteboard
                    )
                    SidebarActionRow(
                        icon = Icons.Rounded.Public,
                        label = "Live Hub (Brauzer & Sayt)",
                        testTag = "drawer_live_hub_button",
                        onClick = onOpenLiveHub
                    )
                    SidebarActionRow(
                        icon = Icons.Rounded.EmojiEvents,
                        label = "Rewards ($xpPoints XP)",
                        testTag = "drawer_rewards_button",
                        onClick = onOpenRewards
                    )
                    SidebarActionRow(
                        icon = Icons.Outlined.Psychology,
                        label = "Doimiy xotira ($memoryCount)",
                        testTag = "drawer_memory_button",
                        onClick = onOpenMemory
                    )
                    SidebarActionRow(
                        icon = Icons.Outlined.TouchApp,
                        label = if (isScreenAgentEnabled) "Ekran agenti (Faol)" else "Ekran agenti",
                        testTag = "drawer_screen_agent_button",
                        onClick = onOpenScreenAgent
                    )
                }
            }

            // Clean toggle for extra capabilities
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable { toolsExpanded = !toolsExpanded }
                    .testTag("drawer_more_tools_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Psychology,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (toolsExpanded) "More: Design, Whiteboard, XP ▴" else "More: Design, Whiteboard, XP ▾",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))

            // Loyihalar (Daftarlar style from Screenshot)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Loyihalar",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                IconButton(
                    onClick = onCreateProjectClick,
                    modifier = Modifier.testTag("create_project_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Yangi loyiha yaratish",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (projects.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    items(projects, key = { it.id }) { project ->
                        val isSelected = project.id == activeProjectId
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectProject(project) },
                            label = {
                                Text(
                                    text = project.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            border = if (isSelected) null else BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier.testTag("project_chip_${project.id}")
                        )
                    }
                }
            }

            // Chats Section Header ("Hammasi")
            Text(
                text = "Suhbatlar",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )

            // Clean borderless session list with Gemini pill highlight
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val visibleList = if (showArchived) archivedSessions else activeSessions
                if (visibleList.isEmpty()) {
                    item {
                        Text(
                            text = if (showArchived) "Arxivlangan chatlar yo'q" else stringResource(R.string.empty_history),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 12.dp)
                        )
                    }
                } else {
                    items(visibleList, key = { it.id }) { session ->
                        val active = session.id == activeSessionId
                        val isArchived = archivedSessionIds.contains(session.id)
                        var menuExpanded by remember { mutableStateOf(false) }

                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = if (active) {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            } else {
                                Color.Transparent
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .clickable { onSelectSession(session) }
                                .testTag("session_item_${session.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = session.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Box {
                                    IconButton(
                                        onClick = { menuExpanded = true },
                                        modifier = Modifier.testTag("session_menu_${session.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = "Suhbat amallari",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = menuExpanded,
                                        onDismissRequest = { menuExpanded = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Nomini o'zgartirish") },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Outlined.Edit,
                                                    contentDescription = null
                                                )
                                            },
                                            onClick = {
                                                menuExpanded = false
                                                onRenameSessionClick(session)
                                            },
                                            modifier = Modifier.testTag("rename_session_${session.id}")
                                        )
                                        DropdownMenuItem(
                                            text = { Text(if (isArchived) "Arxivdan chiqarish" else "Arxivlash") },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = if (isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                                    contentDescription = null
                                                )
                                            },
                                            onClick = {
                                                menuExpanded = false
                                                onToggleArchiveSession(session.id, !isArchived)
                                            },
                                            modifier = Modifier.testTag("archive_session_${session.id}")
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "O'chirish",
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteOutline,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            },
                                            onClick = {
                                                menuExpanded = false
                                                onDeleteSession(session.id)
                                            },
                                            modifier = Modifier.testTag("delete_session_${session.id}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (archivedSessions.isNotEmpty() || showArchived) {
                    item {
                        Surface(
                            onClick = { showArchived = !showArchived },
                            color = Color.Transparent,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("drawer_archived_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (showArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (showArchived) "Faol suhbatlarga qaytish" else "Arxivlangan (${archivedSessions.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Fixed Bottom Footer matching Gemini & Claude drawer screenshots:
            // Left: circular Settings + Sign out + subtle account info
            // Right: primary pill New Chat CTA
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onOpenSettings,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("drawer_settings_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = stringResource(R.string.action_settings),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = onSignOut,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("drawer_sign_out_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Hisobdan chiqish",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Surface(
                    onClick = onNewChat,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("drawer_new_chat_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.action_new_chat),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            if (accountDisplayName.isNotBlank() || cloudSyncedCount > 0) {
                Text(
                    text = "${accountDisplayName.ifBlank { "CoreX" }} • $tokenSummary • $cloudSyncedCount bulutda",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun SidebarActionRow(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

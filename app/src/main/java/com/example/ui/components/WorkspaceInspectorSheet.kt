package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AgentWorkspace
import com.example.ai.CustomSkillItem
import com.example.ai.FileDiffEntry
import com.example.ai.FreebuffCatalog
import com.example.ai.WorkspaceCheckpoint
import com.example.ai.WorkspaceFileInfo
import com.example.data.ArtifactEntity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceInspectorSheet(
    files: List<WorkspaceFileInfo>,
    agentsMdContent: String,
    artifacts: List<ArtifactEntity>,
    initialTab: Int = 0,
    customSkills: List<CustomSkillItem> = emptyList(),
    checkpoints: List<WorkspaceCheckpoint> = emptyList(),
    diffEntries: List<FileDiffEntry> = emptyList(),
    onRefresh: () -> Unit,
    onCreateFile: (name: String, content: String) -> Unit,
    onDeleteFile: (name: String) -> Unit,
    onSaveAgentsMd: (String) -> Unit,
    onInitAgentsMd: () -> Unit,
    onSaveCustomSkill: (slug: String, content: String) -> Unit = { _, _ -> },
    onDeleteCustomSkill: (slug: String) -> Unit = {},
    onCreateCheckpoint: (label: String) -> Unit = {},
    onRestoreCheckpoint: (id: String) -> Unit = {},
    onInsertIntoComposer: (String) -> Unit,
    onOpenArtifact: (ArtifactEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        WorkspaceInspectorContent(
            files = files,
            agentsMdContent = agentsMdContent,
            artifacts = artifacts,
            initialTab = initialTab,
            customSkills = customSkills,
            checkpoints = checkpoints,
            diffEntries = diffEntries,
            onRefresh = onRefresh,
            onCreateFile = onCreateFile,
            onDeleteFile = onDeleteFile,
            onSaveAgentsMd = onSaveAgentsMd,
            onInitAgentsMd = onInitAgentsMd,
            onSaveCustomSkill = onSaveCustomSkill,
            onDeleteCustomSkill = onDeleteCustomSkill,
            onCreateCheckpoint = onCreateCheckpoint,
            onRestoreCheckpoint = onRestoreCheckpoint,
            onInsertIntoComposer = { text ->
                onInsertIntoComposer(text)
                onDismiss()
            },
            onOpenArtifact = { artifact ->
                onOpenArtifact(artifact)
                onDismiss()
            },
            onClose = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
        )
    }
}

@Composable
fun WorkspaceInspectorContent(
    files: List<WorkspaceFileInfo>,
    agentsMdContent: String,
    artifacts: List<ArtifactEntity>,
    initialTab: Int = 0,
    customSkills: List<CustomSkillItem> = emptyList(),
    checkpoints: List<WorkspaceCheckpoint> = emptyList(),
    diffEntries: List<FileDiffEntry> = emptyList(),
    onRefresh: () -> Unit,
    onCreateFile: (name: String, content: String) -> Unit,
    onDeleteFile: (name: String) -> Unit,
    onSaveAgentsMd: (String) -> Unit,
    onInitAgentsMd: () -> Unit,
    onSaveCustomSkill: (slug: String, content: String) -> Unit = { _, _ -> },
    onDeleteCustomSkill: (slug: String) -> Unit = {},
    onCreateCheckpoint: (label: String) -> Unit = {},
    onRestoreCheckpoint: (id: String) -> Unit = {},
    onInsertIntoComposer: (String) -> Unit,
    onOpenArtifact: (ArtifactEntity) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 4)) }
    var searchQuery by remember { mutableStateOf("") }
    var showCreateFileDialog by remember { mutableStateOf(false) }
    var showCreateSkillDialog by remember { mutableStateOf(false) }
    var showCheckpointDialog by remember { mutableStateOf(false) }
    var previewFileName by remember { mutableStateOf<String?>(null) }
    var previewFileContent by remember { mutableStateOf("") }
    var agentsDraft by remember(agentsMdContent) { mutableStateOf(agentsMdContent) }

    LaunchedEffect(Unit) {
        onRefresh()
    }

    val tabs = listOf("Fayllar", "AGENTS.md", "Artefaktlar", "Skills", "Diff")

    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .testTag("workspace_inspector_panel")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "Workspace Inspector",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${files.size} fayl • ${artifacts.size} artefakt",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row {
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("workspace_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Workspace'ni yangilash"
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("workspace_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Workspace panelini yopish"
                    )
                }
            }
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title, maxLines = 1) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("workspace_tab_$index")
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        when (selectedTab) {
            0 -> {
                // Files Tab
                val filteredFiles = remember(files, searchQuery) {
                    val q = searchQuery.trim().lowercase()
                    if (q.isBlank()) files else files.filter { it.name.lowercase().contains(q) }
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Fayl qidirish...") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null)
                            },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("workspace_file_search_input")
                        )
                        Button(
                            onClick = { showCreateFileDialog = true },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("workspace_new_file_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Yangi")
                        }
                    }

                    if (filteredFiles.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "Workspace bo'sh",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Yangi fayl yarating yoki chatda /init buyrug'i bilan AGENTS.md oching.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredFiles, key = { it.name }) { file ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            previewFileName = file.name
                                            previewFileContent = AgentWorkspace.readFile(context, file.name)
                                                .getOrElse { "O'qib bo'lmadi: ${it.localizedMessage}" }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (file.name.endsWith(".md")) Icons.Rounded.Description else Icons.Rounded.Code,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = file.name,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (file.sizeBytes < 1024) "${file.sizeBytes} B" else "%.1f KB".format(file.sizeBytes / 1024.0),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(
                                            onClick = { onInsertIntoComposer("@file:${file.name} ") }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = "Chatga qo'shish",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteFile(file.name) }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Faylni o'chirish",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                // AGENTS.md Tab
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "AGENTS.md qoidalari har bir AI javobiga avtomatik qo'shiladi (Freebuff standarti).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = agentsDraft,
                        onValueChange = { agentsDraft = it },
                        placeholder = { Text(FreebuffCatalog.defaultAgentsMd) },
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("agents_md_editor")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                agentsDraft = FreebuffCatalog.defaultAgentsMd
                                onInitAgentsMd()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("agents_md_init_button")
                        ) {
                            Text("Shablonni qo'yish")
                        }
                        Button(
                            onClick = { onSaveAgentsMd(agentsDraft) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("agents_md_save_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Saqlash")
                        }
                    }
                }
            }

            2 -> {
                // Artifacts Tab
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (artifacts.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Bu suhbatda hali artefakt yaratilmagan. AI kod yoki HTML yaratganda shu yerda ko'rinadi.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        }
                    } else {
                        items(artifacts, key = { it.id }) { art ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenArtifact(art) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Code,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = art.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${art.type} • ${art.language.ifBlank { "text" }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(
                                        onClick = { onInsertIntoComposer("@artifact:${art.title} ") },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("@qo'sh")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                // Skills / Custom SKILL.md + 9 Subagents Tab
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Maxsus SKILL.md (${customSkills.size})",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Button(
                                onClick = { showCreateSkillDialog = true },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("create_skill_md_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("SKILL.md")
                            }
                        }
                    }

                    if (customSkills.isEmpty()) {
                        item {
                            Text(
                                text = "O'z ko'nikmalaringizni .agents/skills/<nom>/SKILL.md ko'rinishida yarating va chatda /skill:<nom> bilan chaqiring.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(customSkills, key = { it.path }) { skill ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onInsertIntoComposer("/skill:${skill.slug} ") }
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "/skill:${skill.slug}",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            text = skill.content.lines().firstOrNull { it.isNotBlank() }?.take(70) ?: "SKILL.md",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { onDeleteCustomSkill(skill.slug) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Skillni o'chirish",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "9 ta maxsus sub-agent (@handle bilan chatda chaqiring):",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    items(FreebuffCatalog.subagents, key = { it.handle }) { agent ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onInsertIntoComposer("@${agent.handle} ") }
                                .testTag("skill_card_${agent.handle}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "@${agent.handle}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = agent.displayName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = agent.roleSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                // Diff Review & Checkpoints Tab
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Checkpoints (${checkpoints.size})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Oxirgi checkpoint bilan farq: ${diffEntries.size} ta fayl",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { showCheckpointDialog = true },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("create_checkpoint_button")
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Saqlash")
                            }
                        }
                    }

                    if (checkpoints.isNotEmpty()) {
                        items(checkpoints.reversed(), key = { it.id }) { cp ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cp.label,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${cp.files.size} ta fayl snapshot",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(
                                        onClick = { onRestoreCheckpoint(cp.id) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Tiklash")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Diff Review",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    if (diffEntries.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Hozircha o'zgarish yo'q. Fayl tahrirlangandan so'ng farq shu yerda ko'rinadi.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(diffEntries, key = { it.fileName }) { entry ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = entry.fileName,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = entry.status,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    entry.lines.take(40).forEach { line ->
                                        val bg = when (line.prefix) {
                                            '+' -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                            '-' -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                                        }
                                        Text(
                                            text = "${line.prefix} ${line.text}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(bg)
                                                .padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateSkillDialog) {
        var skillSlug by remember { mutableStateOf("") }
        var skillBody by remember { mutableStateOf("# Yangi SKILL\n- Maqsadni qisqa va aniq bajar.\n- Tekshiruv qadamlarini qo'sh.") }
        AlertDialog(
            onDismissRequest = { showCreateSkillDialog = false },
            title = { Text("Yangi SKILL.md yaratish") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = skillSlug,
                        onValueChange = { skillSlug = it },
                        label = { Text("Skill nomi (masalan: uz-copywriter)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = skillBody,
                        onValueChange = { skillBody = it },
                        label = { Text("SKILL.md ko'rsatmalari") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = skillSlug.trim().lowercase().replace(Regex("[^a-z0-9_-]"), "-")
                        if (clean.isNotBlank() && skillBody.isNotBlank()) {
                            onSaveCustomSkill(clean, skillBody)
                            showCreateSkillDialog = false
                        }
                    }
                ) {
                    Text("Saqlash")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateSkillDialog = false }) {
                    Text("Bekor")
                }
            }
        )
    }

    if (showCheckpointDialog) {
        var cpLabel by remember { mutableStateOf("Checkpoint #${checkpoints.size + 1}") }
        AlertDialog(
            onDismissRequest = { showCheckpointDialog = false },
            title = { Text("Yangi checkpoint") },
            text = {
                OutlinedTextField(
                    value = cpLabel,
                    onValueChange = { cpLabel = it },
                    label = { Text("Nomi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateCheckpoint(cpLabel.trim().ifBlank { "Checkpoint #${checkpoints.size + 1}" })
                        showCheckpointDialog = false
                    }
                ) {
                    Text("Saqlash")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCheckpointDialog = false }) {
                    Text("Bekor")
                }
            }
        )
    }

    if (showCreateFileDialog) {
        var newName by remember { mutableStateOf("") }
        var newBody by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFileDialog = false },
            title = { Text("Yangi workspace fayli") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Fayl nomi (masalan: notes.md)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newBody,
                        onValueChange = { newBody = it },
                        label = { Text("Boshlang'ich matn") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newName.isNotBlank()) {
                            onCreateFile(newName.trim(), newBody)
                            showCreateFileDialog = false
                        }
                    }
                ) {
                    Text("Yaratish")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFileDialog = false }) {
                    Text("Bekor")
                }
            }
        )
    }

    previewFileName?.let { fName ->
        AlertDialog(
            onDismissRequest = { previewFileName = null },
            title = { Text(fName, style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = previewFileContent.ifBlank { "(bo'sh fayl)" },
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onInsertIntoComposer("@file:$fName ")
                        previewFileName = null
                    }
                ) {
                    Text("@chatga qo'sh")
                }
            },
            dismissButton = {
                TextButton(onClick = { previewFileName = null }) {
                    Text("Yopish")
                }
            }
        )
    }
}

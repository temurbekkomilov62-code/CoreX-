package com.example.ui.components

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ai.AgentTrace
import com.example.data.ArtifactEntity
import com.example.data.ChatMessageEntity
import com.example.media.MediaExportHelper
import com.example.ui.theme.CoreXBrandTokens
import java.io.File

private val FOLLOW_UP_SUGGESTIONS = listOf(
    "Batafsilroq tushuntir",
    "Qisqa xulosa chiqar",
    "Kod yoki checklist qil"
)

@Composable
fun MessageBubble(
    message: ChatMessageEntity,
    artifact: ArtifactEntity?,
    isLastModelMessage: Boolean,
    onCopyText: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onRegenerate: () -> Unit,
    onOpenArtifact: (ArtifactEntity) -> Unit,
    onFollowUpClick: (String) -> Unit = {},
    onEditMessage: (ChatMessageEntity) -> Unit = {},
    onResendMessage: (ChatMessageEntity) -> Unit = {},
    onDeleteMessage: (Long) -> Unit = {},
    onPreviewImage: (String) -> Unit = {},
    onPlayVideo: (path: String, title: String) -> Unit = { _, _ -> },
    onSaveMediaFile: (path: String, name: String, mimeType: String) -> Unit = { _, _, _ -> },
    onOpenMediaFile: (path: String, mimeType: String) -> Unit = { _, _ -> },
    onShareMediaFile: (path: String, name: String, mimeType: String) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    if (message.role == "user") {
        UserMessageBubble(
            message = message,
            onCopyText = onCopyText,
            onEdit = { onEditMessage(message) },
            onResend = { onResendMessage(message) },
            onDelete = { onDeleteMessage(message.id) },
            modifier = modifier
        )
    } else {
        ModelMessageBlock(
            message = message,
            artifact = artifact,
            isLastModelMessage = isLastModelMessage,
            onCopyText = onCopyText,
            onSpeakText = onSpeakText,
            onRegenerate = onRegenerate,
            onOpenArtifact = onOpenArtifact,
            onFollowUpClick = onFollowUpClick,
            onPreviewImage = onPreviewImage,
            onPlayVideo = onPlayVideo,
            onSaveMediaFile = onSaveMediaFile,
            onOpenMediaFile = onOpenMediaFile,
            onShareMediaFile = onShareMediaFile,
            modifier = modifier
        )
    }
}

@Composable
private fun UserMessageBubble(
    message: ChatMessageEntity,
    onCopyText: (String) -> Unit,
    onEdit: () -> Unit,
    onResend: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.End
    ) {
        if (!message.imagePath.isNullOrBlank()) {
            AsyncImage(
                model = File(message.imagePath),
                contentDescription = "Yuborilgan rasm",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .widthIn(max = 260.dp)
                    .height(170.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        RoundedCornerShape(20.dp)
                    )
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        if (!message.attachmentName.isNullOrBlank()) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = message.attachmentName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("user_msg_menu_${message.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Xabar amallari",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Nusxalash") },
                        leadingIcon = {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onCopyText(message.text)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Tahrirlash") },
                        leadingIcon = {
                            Icon(Icons.Outlined.Edit, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        },
                        modifier = Modifier.testTag("edit_user_msg_${message.id}")
                    )
                    DropdownMenuItem(
                        text = { Text("Qayta yuborish") },
                        leadingIcon = {
                            Icon(Icons.Outlined.Refresh, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onResend()
                        },
                        modifier = Modifier.testTag("resend_user_msg_${message.id}")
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
                            onDelete()
                        },
                        modifier = Modifier.testTag("delete_user_msg_${message.id}")
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .widthIn(max = 500.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable { onCopyText(message.text) }
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun ModelMessageBlock(
    message: ChatMessageEntity,
    artifact: ArtifactEntity?,
    isLastModelMessage: Boolean,
    onCopyText: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onRegenerate: () -> Unit,
    onOpenArtifact: (ArtifactEntity) -> Unit,
    onFollowUpClick: (String) -> Unit,
    onPreviewImage: (String) -> Unit,
    onPlayVideo: (path: String, title: String) -> Unit,
    onSaveMediaFile: (path: String, name: String, mimeType: String) -> Unit,
    onOpenMediaFile: (path: String, mimeType: String) -> Unit,
    onShareMediaFile: (path: String, name: String, mimeType: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val trace = remember(message.traceJson) { AgentTrace.fromJson(message.traceJson) }
    var traceExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        // Minimal tool-step pills when external tools executed, keeping simple replies clean like Gemini
        if (trace != null && trace.toolSteps.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                trace.toolSteps.forEach { step ->
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (step.success) {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                            } else {
                                MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                            }
                        ),
                        onClick = { traceExpanded = !traceExpanded }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (step.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = if (step.success) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = step.toolName.replace('_', ' '),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        AnimatedVisibility(visible = traceExpanded && trace != null) {
            trace?.let { t ->
                TraceDetailCard(
                    trace = t,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }
        }

        MarkdownTextRenderer(
            text = message.text,
            onCopyCode = onCopyText
        )

        val imgPath = message.imagePath
        if (!imgPath.isNullOrBlank() && File(imgPath).exists()) {
            Spacer(modifier = Modifier.height(12.dp))
            GeneratedImageCard(
                messageId = message.id,
                imagePath = imgPath,
                onPreview = { onPreviewImage(imgPath) },
                onSave = {
                    val fileName = File(imgPath).name.ifBlank { "corex_image_${message.id}.png" }
                    onSaveMediaFile(imgPath, fileName, "image/png")
                },
                onShare = {
                    val fileName = File(imgPath).name.ifBlank { "corex_image_${message.id}.png" }
                    onShareMediaFile(imgPath, fileName, "image/png")
                }
            )
        }

        val attPath = message.attachmentPath
        if (!attPath.isNullOrBlank() && File(attPath).exists()) {
            Spacer(modifier = Modifier.height(12.dp))
            val attName = message.attachmentName ?: File(attPath).name
            val attMime = message.attachmentMimeType ?: "application/octet-stream"
            val isVideo = attMime.startsWith("video/", ignoreCase = true) ||
                attPath.endsWith(".mp4", ignoreCase = true)
            if (isVideo) {
                GeneratedVideoCard(
                    messageId = message.id,
                    videoPath = attPath,
                    displayName = attName,
                    onPlay = { onPlayVideo(attPath, attName) },
                    onSave = { onSaveMediaFile(attPath, attName, "video/mp4") },
                    onShare = { onShareMediaFile(attPath, attName, "video/mp4") }
                )
            } else {
                GeneratedFileExportCard(
                    messageId = message.id,
                    filePath = attPath,
                    displayName = attName,
                    mimeType = attMime,
                    onDownload = { onSaveMediaFile(attPath, attName, attMime) },
                    onOpen = { onOpenMediaFile(attPath, attMime) },
                    onShare = { onShareMediaFile(attPath, attName, attMime) }
                )
            }
        }

        if (artifact != null) {
            Spacer(modifier = Modifier.height(12.dp))
            ArtifactPreviewCard(
                artifact = artifact,
                onClick = { onOpenArtifact(artifact) }
            )
        }

        // Crisp Gemini action bar: Regenerate, Share, Copy, More/Trace, VolumeUp
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(top = 6.dp)
        ) {
            if (isLastModelMessage) {
                IconButton(
                    onClick = onRegenerate,
                    modifier = Modifier.testTag("regenerate_msg_${message.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Javobni qayta yaratish",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            IconButton(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, message.text)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Javobni ulashish"))
                },
                modifier = Modifier.testTag("share_msg_${message.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = "Ulashish",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = { onCopyText(message.text) },
                modifier = Modifier.testTag("copy_msg_${message.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = "Javobni nusxalash",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (trace != null) {
                IconButton(
                    onClick = { traceExpanded = !traceExpanded },
                    modifier = Modifier.testTag("trace_toggle_${message.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = "Model va jarayon izi",
                        tint = if (traceExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            IconButton(
                onClick = { onSpeakText(message.text) },
                modifier = Modifier.testTag("speak_msg_${message.id}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "Ovozda eshitish",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (isLastModelMessage) {
            Text(
                text = "CoreX — AI va u xato qilishi mumkin.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                modifier = Modifier.padding(start = 6.dp, top = 2.dp, bottom = 10.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FOLLOW_UP_SUGGESTIONS.forEachIndexed { idx, suggestion ->
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                        ),
                        onClick = { onFollowUpClick(suggestion) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("followup_chip_$idx")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatTraceModelLabel(rawModel: String, usedFallback: Boolean): String {
    val short = when {
        rawModel == "gemini-4-hydrogen" -> "Hydrogen"
        rawModel == "gemini-3.5-flash-lite" -> "Flash-Lite"
        rawModel == "gemini-3.8-flash" -> "Flash 3.8"
        rawModel.contains(":") -> rawModel.substringAfter(":").trim().take(20)
        else -> rawModel.take(20)
    }
    return if (usedFallback) "$short (Zaxira)" else short
}

@Composable
private fun TraceDetailCard(
    trace: AgentTrace,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "OpenJarvis Jarayon Izi • Model: ${trace.modelName}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            if (trace.toolSteps.isEmpty()) {
                Text(
                    text = "To'g'ridan-to'g'ri generatsiya (tashqi vosita talab qilinmadi)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                trace.toolSteps.forEach { step ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (step.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = if (step.success) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Build,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${step.toolName}: ${step.summary} (${step.durationMs} ms)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtifactPreviewCard(
    artifact: ArtifactEntity,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("artifact_card_${artifact.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(CoreXBrandTokens.sparkGradient))
                    .padding(1.5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(10.5.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (artifact.type == "code" || artifact.type == "html") {
                            Icons.Rounded.Code
                        } else {
                            Icons.Rounded.Description
                        },
                        contentDescription = "Artefakt",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = artifact.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val badge = buildString {
                    append(artifact.type.uppercase())
                    if (artifact.language.isNotBlank()) {
                        append(" • ${artifact.language}")
                    }
                    append(" • Ochish uchun bosing")
                }
                Text(
                    text = badge,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    imageVector = Icons.Rounded.OpenInNew,
                    contentDescription = "Artefaktni ochish",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(8.dp)
                        .size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun GeneratedImageCard(
    messageId: Long,
    imagePath: String,
    onPreview: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AsyncImage(
                model = File(imagePath),
                contentDescription = "AI yaratgan rasm",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 320.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onPreview)
                    .testTag("generated_image_$messageId")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    onClick = onSave,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("save_generated_image_$messageId")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Galereyaga",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    onClick = onShare,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("share_generated_image_$messageId")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Ulashish",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneratedVideoCard(
    messageId: Long,
    videoPath: String,
    displayName: String,
    onPlay: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit
) {
    val sizeLabel = remember(videoPath) { MediaExportHelper.formatFileSize(videoPath) }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("generated_video_card_$messageId")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = androidx.compose.ui.graphics.Color(0xFF0E1726),
                onClick = onPlay,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp)
                    .testTag("play_video_hero_$messageId")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Videoni ijro etish",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier
                                    .padding(12.dp)
                                    .size(28.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = androidx.compose.ui.graphics.Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "MP4 Video${if (sizeLabel.isNotBlank()) " • $sizeLabel" else ""} • Ko'rish uchun bosing",
                                style = MaterialTheme.typography.bodySmall,
                                color = androidx.compose.ui.graphics.Color(0xFFCBD5E1)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onPlay,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("play_video_btn_$messageId")
                ) {
                    Icon(Icons.Rounded.Movie, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ko'rish", maxLines = 1)
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    onClick = onSave,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("save_video_btn_$messageId")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Saqlash", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Saqlash", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    onClick = onShare,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("share_video_btn_$messageId")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Ulashish", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneratedFileExportCard(
    messageId: Long,
    filePath: String,
    displayName: String,
    mimeType: String,
    onDownload: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit
) {
    val extBadge = remember(displayName) {
        displayName.substringAfterLast('.', "FILE").uppercase().take(5)
    }
    val sizeLabel = remember(filePath) { MediaExportHelper.formatFileSize(filePath) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("generated_file_card_$messageId")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = extBadge,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(mimeType.substringAfter('/').uppercase())
                            if (sizeLabel.isNotBlank()) append(" • $sizeLabel")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onDownload,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("download_file_btn_$messageId")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Yuklab olish", maxLines = 1)
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    onClick = onOpen,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("open_file_btn_$messageId")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = "Ochish", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Ochish", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    onClick = onShare,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("share_file_btn_$messageId")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Ulashish", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

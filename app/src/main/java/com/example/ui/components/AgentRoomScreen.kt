package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CoreXBrandTokens

@Composable
fun AgentRoomScreen(
    connectorsCount: Int,
    remindersCount: Int,
    isScreenAgentEnabled: Boolean = false,
    onOpenLiveVoice: () -> Unit,
    onOpenScreenAgent: () -> Unit = {},
    onOpenMediaStudio: () -> Unit = {},
    onOpenTools: () -> Unit,
    onOpenConnectors: () -> Unit,
    onOpenDeviceFiles: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Agentlar xonasi",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Ilova ichidagi yordamchi agentlar va ulangan xizmatlar",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(2.dp))

        AgentRoomCard(
            icon = Icons.Rounded.GraphicEq,
            iconBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            iconTint = MaterialTheme.colorScheme.primary,
            title = "Ovoz agenti",
            subtitle = "Kalitsiz O'zbekcha AI ovoz va jonli suhbat (UZ / RU / EN)",
            actionLabel = "Ochish",
            isPrimaryGradient = true,
            testTag = "room_voice_agent_button",
            onClick = onOpenLiveVoice
        )

        AgentRoomCard(
            icon = Icons.Rounded.TouchApp,
            iconBg = if (isScreenAgentEnabled) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
            } else {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
            },
            iconTint = if (isScreenAgentEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
            title = "Ekran agenti (SkyDive)",
            subtitle = if (isScreenAgentEnabled) {
                "Faol — ekranni ko'rish, tugma bosish va boshqarish"
            } else {
                "O'chirilgan — ekranni ko'rib bosish uchun ruxsat bering"
            },
            actionLabel = if (isScreenAgentEnabled) "Tayyor" else "Yoqish",
            isPrimaryGradient = false,
            testTag = "room_screen_agent_button",
            onClick = onOpenScreenAgent
        )

        AgentRoomCard(
            icon = Icons.Rounded.Movie,
            iconBg = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
            iconTint = MaterialTheme.colorScheme.tertiary,
            title = "Media Studio (Rasm, Fayl, Video)",
            subtitle = "Kalitsiz rasm, PDF/Word fayl va MP4 video — barcha API larda ishlaydi",
            actionLabel = "Yaratish",
            isPrimaryGradient = false,
            testTag = "room_media_studio_button",
            onClick = onOpenMediaStudio
        )

        AgentRoomCard(
            icon = Icons.Rounded.Apps,
            iconBg = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
            iconTint = MaterialTheme.colorScheme.secondary,
            title = "Ulangan ilovalar va Ultron",
            subtitle = "Ilovalar, taymer, xarita va veb-amallar",
            actionLabel = "Ochish",
            isPrimaryGradient = false,
            testTag = "room_apps_agent_button",
            onClick = onOpenTools
        )

        AgentRoomCard(
            icon = Icons.Rounded.Power,
            iconBg = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
            iconTint = MaterialTheme.colorScheme.tertiary,
            title = "Connectors (Bulut, Git & AI)",
            subtitle = if (connectorsCount > 0) {
                "Google Drive, Gmail, Calendar, GitHub, Telegram ($connectorsCount faol)"
            } else {
                "Google Drive, Gmail, Calendar, GitHub, Telegram"
            },
            actionLabel = "Ochish",
            isPrimaryGradient = false,
            testTag = "room_connectors_button",
            onClick = onOpenConnectors
        )

        AgentRoomCard(
            icon = Icons.Rounded.FolderOpen,
            iconBg = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
            iconTint = MaterialTheme.colorScheme.secondary,
            title = "Qurilma fayllari va rasmlar",
            subtitle = "Rasm, PDF yoki matnli hujjatni tahlil qilish",
            actionLabel = "Ochish",
            isPrimaryGradient = false,
            testTag = "room_files_agent_button",
            onClick = onOpenDeviceFiles
        )

        AgentRoomCard(
            icon = Icons.Rounded.NotificationsActive,
            iconBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            iconTint = MaterialTheme.colorScheme.primary,
            title = "Eslatmalar va Aqlli Brifing",
            subtitle = if (remindersCount > 0) {
                "$remindersCount ta faol eslatma va kunlik xulosa"
            } else {
                "Bildirishnomali eslatmalar va ertalabki brifing"
            },
            actionLabel = "Ochish",
            isPrimaryGradient = false,
            testTag = "room_reminders_button",
            onClick = onOpenReminders
        )

        AgentRoomCard(
            icon = Icons.Rounded.Settings,
            iconBg = MaterialTheme.colorScheme.surfaceContainerHigh,
            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
            title = "Sozlamalar va Himoya",
            subtitle = "API modellar, token limiti, TTS va bloklangan ilovalar",
            actionLabel = "Sozlamalar",
            isPrimaryGradient = false,
            isSettingsAction = true,
            testTag = "room_settings_button",
            onClick = onOpenSettings
        )

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun AgentRoomCard(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    actionLabel: String,
    isPrimaryGradient: Boolean,
    isSettingsAction: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isPrimaryGradient) {
                val brush = CoreXBrandTokens.ctaBrush()
                Button(
                    onClick = onClick,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(testTag)
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .background(brush)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onClick,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(testTag)
                ) {
                    if (isSettingsAction) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                    }
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!isSettingsAction) {
                        Spacer(modifier = Modifier.size(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

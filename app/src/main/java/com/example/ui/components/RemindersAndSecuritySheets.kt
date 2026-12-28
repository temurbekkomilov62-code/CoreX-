package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.accessibility.ScreenAgentBridge
import com.example.accessibility.ScreenAgentOverlayController
import com.example.data.ChatMessageEntity
import com.example.data.ReminderEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersSheet(
    reminders: List<ReminderEntity>,
    onAddReminder: (title: String, minutesFromNow: Int, notes: String) -> Unit,
    onToggleCompleted: (Long, Boolean) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var minutesInput by remember { mutableStateOf("15") }
    val dateFormat = remember { SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Eslatmalar va Bildirishnomalar",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Vaqt kelganda telefonga bildirishnoma yuboriladi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Eslatma nomi (masalan: Darsga kirish)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reminder_title_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = minutesInput,
                    onValueChange = { raw -> minutesInput = raw.filter { it.isDigit() }.take(5) },
                    label = { Text("Necha daqiqa?") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(0.4f)
                        .testTag("reminder_minutes_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Izoh (ixtiyoriy)") },
                    singleLine = true,
                    modifier = Modifier.weight(0.6f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(5, 15, 30, 60, 180).forEach { mins ->
                    FilterChip(
                        selected = minutesInput == mins.toString(),
                        onClick = { minutesInput = mins.toString() },
                        label = { Text(if (mins < 60) "$mins daq" else "${mins / 60} soat") }
                    )
                }
            }

            Button(
                onClick = {
                    val mins = minutesInput.toIntOrNull()?.coerceAtLeast(1) ?: 15
                    if (title.isNotBlank()) {
                        onAddReminder(title, mins, notes)
                        title = ""
                        notes = ""
                    }
                },
                enabled = title.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_reminder_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("Eslatma qo'yish")
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (reminders.isEmpty()) {
                    item {
                        Text(
                            text = "Hozircha eslatmalar yo'q. Yuqoridan qo'shing yoki chatda '10 daqiqadan keyin suv ichishni eslat' deb yozing.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                } else {
                    items(reminders, key = { it.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = item.isCompleted,
                                    onCheckedChange = { onToggleCompleted(item.id, it) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = buildString {
                                            append(dateFormat.format(Date(item.triggerAtMillis)))
                                            if (item.notes.isNotBlank()) append(" • ${item.notes}")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteReminder(item.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Eslatmani o'chirish",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BlockedAppsSheet(
    blockedKeywords: List<String>,
    blockedAttemptLogs: List<String>,
    onAddKeyword: (String) -> Unit,
    onRemoveKeyword: (String) -> Unit,
    onResetDefaults: () -> Unit,
    onClearLogs: () -> Unit,
    onDismiss: () -> Unit
) {
    var keywordInput by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = "Bloklangan ilovalar (${blockedKeywords.size})",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
                TextButton(onClick = onResetDefaults) {
                    Text("Reset Defaults")
                }
            }

            Text(
                text = "Xavfsizlik himoyasi: AI yordamchi bank, hamyon va to'lov ilovalarini ochmaydi. Har bir rad etilgan urinish tarixda saqlanadi.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = keywordInput,
                    onValueChange = { keywordInput = it },
                    label = { Text("Ilova yoki paket nomi (masalan: uz.bank)") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("blocked_app_input")
                )
                Button(
                    onClick = {
                        if (keywordInput.isNotBlank()) {
                            onAddKeyword(keywordInput)
                            keywordInput = ""
                        }
                    },
                    enabled = keywordInput.isNotBlank(),
                    modifier = Modifier.testTag("add_blocked_app_button")
                ) {
                    Text("Qo'shish")
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                blockedKeywords.forEach { kw ->
                    FilterChip(
                        selected = true,
                        onClick = { onRemoveKeyword(kw) },
                        label = { Text(kw) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "$kw ni olib tashlash",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }

            if (blockedAttemptLogs.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Rad etilgan urinishlar (${blockedAttemptLogs.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                    TextButton(onClick = onClearLogs) {
                        Text("Tozalash")
                    }
                }
                blockedAttemptLogs.forEach { entry ->
                    Text(
                        text = "• $entry",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun EditUserMessageDialog(
    message: ChatMessageEntity,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var editedText by remember(message.id) { mutableStateOf(message.text) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Xabarni tahrirlash") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Yangilangan xabar yuborilganda undan keyingi javoblar qayta yaratiladi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = editedText,
                    onValueChange = { editedText = it },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_message_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(editedText)
                    onDismiss()
                },
                enabled = editedText.isNotBlank()
            ) {
                Text("Saqlash va yuborish")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Bekor qilish")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenAgentSheet(
    blockedKeywordsCount: Int,
    intervalMs: Long = 1000L,
    autoWatchEnabled: Boolean = false,
    overlayEnabled: Boolean = false,
    triggerOnVoiceEnabled: Boolean = true,
    onIntervalChanged: (Long) -> Unit = {},
    onAutoWatchChanged: (Boolean) -> Unit = {},
    onOverlayChanged: (Boolean) -> Unit = {},
    onTriggerOnVoiceChanged: (Boolean) -> Unit = {},
    onTryPrompt: (String) -> Unit,
    onOpenBlockedApps: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val status by ScreenAgentBridge.status.collectAsStateWithLifecycle()
    var isEnabledInSettings by remember { mutableStateOf(ScreenAgentBridge.isServiceEnabled(context)) }
    var canDrawOverlay by remember { mutableStateOf(ScreenAgentOverlayController.canDrawOverlays(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isEnabledInSettings = ScreenAgentBridge.isServiceEnabled(context)
                canDrawOverlay = ScreenAgentOverlayController.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isActive = status.isServiceConnected || isEnabledInSettings
    val safeIntervalMs = intervalMs.coerceIn(500L, 2000L)
    val quickPrompts = remember {
        listOf(
            "Hozirgi ekrandagi barcha elementlarni o'qib, nima borligini tushuntirib ber.",
            "Ekran holatini tekshir va vizual tahlil qilib ber.",
            "Sozlamalar ilovasini och, keyin ekranni o'qib Bluetooth yoki Wi-Fi bo'limini bos.",
            "Ekran bo'ylab pastga aylantir (scroll down) va keyingi elementlarni ko'rsat."
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.TouchApp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SkyDive Ekran Agenti",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "0.5–2.0 soniya oralig'ida yoki gapirayotganda avtomatik tahlil",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Live status card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isActive) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = BorderStroke(
                    1.dp,
                    if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isActive) Icons.Rounded.CheckCircle else Icons.Rounded.PhoneAndroid,
                            contentDescription = null,
                            tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = when {
                                status.isWatching -> "Holat: KUZATMOQDA (${status.watchIntervalMs / 1000.0}s • #${status.watchTickCount})"
                                isActive -> "Holat: FAOL (Ruxsat berilgan)"
                                else -> "Holat: O'chirilgan"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (status.activePackageName.isNotBlank()) {
                        Text(
                            text = "Oxirgi faol ilova: ${status.activePackageName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (status.lastActionSummary.isNotBlank()) {
                        Text(
                            text = "Oxirgi amal: ${status.lastActionSummary}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 0.5s - 2.0s Auto-Watch & Voice Trigger controls
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Avtomatik kuzatish (0.5s – 2.0s)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "Ekranni belgilangan oraliqda yangilab turadi",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        androidx.compose.material3.Switch(
                            checked = autoWatchEnabled,
                            onCheckedChange = onAutoWatchChanged,
                            modifier = Modifier.testTag("screen_agent_auto_watch_switch")
                        )
                    }

                    Text(
                        text = "Oraliq: ${String.format(java.util.Locale.US, "%.1f", safeIntervalMs / 1000f)} soniya",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    androidx.compose.material3.Slider(
                        value = safeIntervalMs.toFloat(),
                        onValueChange = { raw ->
                            val snapped = (kotlin.math.round(raw / 100f).toLong() * 100L).coerceIn(500L, 2000L)
                            onIntervalChanged(snapped)
                        },
                        valueRange = 500f..2000f,
                        steps = 14,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("screen_agent_interval_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(500L, 1000L, 1500L, 2000L).forEach { presetMs ->
                            androidx.compose.material3.FilterChip(
                                selected = safeIntervalMs == presetMs,
                                onClick = { onIntervalChanged(presetMs) },
                                label = {
                                    Text(
                                        text = "${String.format(java.util.Locale.US, "%.1f", presetMs / 1000f)}s",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("screen_interval_chip_$presetMs")
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Gapirayotganimda boshlash",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "Jonli ovozli suhbatda gapirsangiz ekran darhol o'qiladi",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        androidx.compose.material3.Switch(
                            checked = triggerOnVoiceEnabled,
                            onCheckedChange = onTriggerOnVoiceChanged,
                            modifier = Modifier.testTag("screen_agent_voice_trigger_switch")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tizim bo'ylab suzuvchi indikator",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = if (canDrawOverlay) {
                                    "Boshqa ilovalar ustida kuzatuv belgisi ko'rinadi"
                                } else {
                                    "Avval \"Boshqa ilovalar ustidan ko'rsatish\" ruxsatini bering"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        androidx.compose.material3.Switch(
                            checked = overlayEnabled && canDrawOverlay,
                            onCheckedChange = { checked ->
                                if (checked && !canDrawOverlay) {
                                    onOverlayChanged(true)
                                    ScreenAgentOverlayController.openOverlayPermissionSettings(context)
                                } else {
                                    onOverlayChanged(checked)
                                }
                            },
                            modifier = Modifier.testTag("screen_agent_overlay_switch")
                        )
                    }

                    if (!canDrawOverlay) {
                        OutlinedButton(
                            onClick = { ScreenAgentOverlayController.openOverlayPermissionSettings(context) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("open_overlay_permission_button")
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Suzuvchi oyna ruxsatini ochish")
                        }
                    }
                }
            }

            // Prominent Accessibility disclosure
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Accessibility ruxsati haqida muhim ma'lumot",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "CoreX Ekran Agenti faqat siz buyruq berganingizda yoki o'zingiz yoqqan 0.5–2.0s / ovoz rejimida ekranni o'qiydi. Bank va to'lov ilovalari ($blockedKeywordsCount ta kalit so'z) avtomatik bloklanadi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = { ScreenAgentBridge.openAccessibilitySettings(context) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("open_accessibility_settings_button")
            ) {
                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text(if (isActive) "Accessibility Sozlamalarini ko'rish" else "Accessibility Sozlamalarini ochish")
            }

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onOpenBlockedApps()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("screen_agent_blocked_apps_button")
            ) {
                Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text("Bloklangan bank/to'lov ilovalarini boshqarish ($blockedKeywordsCount)")
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "Tezkor SkyDive buyruqlari",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            quickPrompts.forEach { prompt ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    onClick = {
                        onDismiss()
                        onTryPrompt(prompt)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}


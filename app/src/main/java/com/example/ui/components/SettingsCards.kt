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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Token
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import com.example.data.TtsEngineMode
import com.example.data.UserSettings
import com.example.ui.theme.CoreXBrandTokens
import java.text.NumberFormat
import java.util.Locale

@Composable
fun GradientPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val brush = CoreXBrandTokens.ctaBrush()
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = Color.White,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(CircleShape)
                .background(if (enabled) brush else androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.surfaceContainerHighest))
                .padding(horizontal = 18.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun TokenUsageSettingsCard(
    settings: UserSettings,
    onSelectLimit: (Long) -> Unit,
    onResetTokens: () -> Unit
) {
    val limitOptions = listOf(0L to "Unlimited", 50_000L to "50K", 200_000L to "200K", 1_000_000L to "1000K")
    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }

    Surface(
        shape = RoundedCornerShape(18.dp),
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Token,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        text = "Token sarfi tafsiloti",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                TextButton(
                    onClick = onResetTokens,
                    modifier = Modifier.testTag("reset_tokens_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Reset")
                }
            }

            // 2x2 Stat Grid matching Screenshot fd72c357
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TokenStatBox(
                    label = "Jami sarf",
                    value = nf.format(settings.totalTokens),
                    modifier = Modifier.weight(1f)
                )
                TokenStatBox(
                    label = "Kirish (Prompt)",
                    value = nf.format(settings.tokenPromptTotal),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TokenStatBox(
                    label = "Chiqish (Javob)",
                    value = nf.format(settings.tokenCompletionTotal),
                    modifier = Modifier.weight(1f)
                )
                TokenStatBox(
                    label = "So'rovlar",
                    value = settings.tokenRequestCount.toString(),
                    modifier = Modifier.weight(1f)
                )
            }

            if (settings.tokenLimit > 0L) {
                val progress = (settings.totalTokens.toFloat() / settings.tokenLimit.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    color = if (progress > 0.9f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                limitOptions.forEach { (limitVal, label) ->
                    FilterChip(
                        selected = settings.tokenLimit == limitVal,
                        onClick = { onSelectLimit(limitVal) },
                        label = { Text(label) },
                        shape = CircleShape,
                        modifier = Modifier.testTag("token_limit_chip_$limitVal")
                    )
                }
            }
        }
    }
}

@Composable
private fun TokenStatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun VoiceSettingsCard(
    settings: UserSettings,
    onSaveTtsConfig: (
        mode: TtsEngineMode,
        elevenKey: String,
        elevenVoiceId: String,
        openAiBaseUrl: String,
        openAiKey: String,
        geminiTtsVoice: String
    ) -> Unit
) {
    var mode by remember(settings.ttsMode) { mutableStateOf(settings.ttsMode) }
    var geminiVoice by remember(settings.geminiTtsVoice) { mutableStateOf(settings.geminiTtsVoice) }
    var elevenKey by remember(settings.elevenLabsApiKey) { mutableStateOf(settings.elevenLabsApiKey) }
    var elevenVoice by remember(settings.elevenLabsVoiceId) { mutableStateOf(settings.elevenLabsVoiceId) }
    var openAiUrl by remember(settings.openAiTtsBaseUrl) { mutableStateOf(settings.openAiTtsBaseUrl) }
    var openAiKey by remember(settings.openAiTtsApiKey) { mutableStateOf(settings.openAiTtsApiKey) }
    val geminiVoiceOptions = remember { listOf("Kore", "Aoede", "Puck", "Charon", "Fenrir") }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Ovoz sozlamalari (TTS va STT)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TtsEngineMode.entries.forEach { entry ->
                    FilterChip(
                        selected = mode == entry,
                        onClick = { mode = entry },
                        label = { Text(entry.label) },
                        shape = CircleShape,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("tts_mode_chip_${entry.name}")
                    )
                }
            }

            if (mode == TtsEngineMode.AUTO || mode == TtsEngineMode.GEMINI_KEYLESS) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "O'zbekcha ovoz (API kalitsiz): CoreX AI (gemini-3.1-flash-tts) telefonda uz-UZ ovoz paketi bo'lmasa ham tabiiy o'zbek tilida gapiradi. Ovozli kiritish ham kalitsiz AI orqali ishlaydi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Text(
                    text = "CoreX AI ovoz tembri:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    geminiVoiceOptions.forEach { voiceName ->
                        FilterChip(
                            selected = geminiVoice.equals(voiceName, ignoreCase = true),
                            onClick = { geminiVoice = voiceName },
                            label = { Text(voiceName) },
                            shape = CircleShape,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("gemini_voice_chip_$voiceName")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = elevenKey,
                onValueChange = { elevenKey = it },
                label = { Text("ElevenLabs API Key (ixtiyoriy)") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = elevenVoice,
                onValueChange = { elevenVoice = it },
                label = { Text("ElevenLabs Voice ID") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = openAiUrl,
                onValueChange = { openAiUrl = it },
                label = { Text("OpenAI-mos TTS Base URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = openAiKey,
                onValueChange = { openAiKey = it },
                label = { Text("OpenAI TTS Key (ixtiyoriy)") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            GradientPillButton(
                text = "Ovoz sozlamalarini saqlash",
                onClick = {
                    onSaveTtsConfig(mode, elevenKey, elevenVoice, openAiUrl, openAiKey, geminiVoice)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_tts_settings_button")
            )
        }
    }
}

@Composable
fun MorningBriefingSettingsCard(
    settings: UserSettings,
    isBriefingLoading: Boolean,
    onSaveBriefingConfig: (enabled: Boolean, newsEnabled: Boolean, time: String, city: String) -> Unit,
    onGenerateBriefingNow: () -> Unit
) {
    var enabled by remember(settings.morningBriefingEnabled) { mutableStateOf(settings.morningBriefingEnabled) }
    var newsEnabled by remember(settings.morningBriefingNewsEnabled) { mutableStateOf(settings.morningBriefingNewsEnabled) }
    var time by remember(settings.morningBriefingTime) { mutableStateOf(settings.morningBriefingTime) }
    var city by remember(settings.morningBriefingCity) { mutableStateOf(settings.morningBriefingCity) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WbSunny,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Ertalabki Aqlli Brifing",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Har kuni tanlangan vaqtda Google Calendar, Gmail, ob-havo va yangiliklar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Ertalabki brifingni yoqish", style = MaterialTheme.typography.bodyMedium)
                Checkbox(
                    checked = enabled,
                    onCheckedChange = {
                        enabled = it
                        onSaveBriefingConfig(it, newsEnabled, time, city)
                    },
                    modifier = Modifier.testTag("briefing_enabled_checkbox")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Qisqa yangiliklar qo'shish", style = MaterialTheme.typography.bodyMedium)
                Checkbox(
                    checked = newsEnabled,
                    onCheckedChange = {
                        newsEnabled = it
                        onSaveBriefingConfig(enabled, it, time, city)
                    },
                    modifier = Modifier.testTag("briefing_news_checkbox")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = time,
                    onValueChange = { time = it.take(5) },
                    label = { Text("Vaqt (HH:MM)") },
                    singleLine = true,
                    modifier = Modifier.weight(0.42f)
                )
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text("Shahar (ob-havo)") },
                    singleLine = true,
                    modifier = Modifier.weight(0.58f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GradientPillButton(
                    text = "Saqlash",
                    onClick = { onSaveBriefingConfig(enabled, newsEnabled, time, city) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_briefing_config_button")
                )
                OutlinedButton(
                    onClick = {
                        onSaveBriefingConfig(enabled, newsEnabled, time, city)
                        onGenerateBriefingNow()
                    },
                    enabled = !isBriefingLoading,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("generate_briefing_now_button")
                ) {
                    if (isBriefingLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Hozir tuzish")
                }
            }
        }
    }
}

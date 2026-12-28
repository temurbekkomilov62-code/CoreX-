package com.example.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ai.AiProvider
import com.example.ai.ConnectionTestResult
import com.example.data.AppLanguage
import com.example.data.UserSettings

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiProviderSheet(
    settings: UserSettings,
    discoveredModels: List<String> = emptyList(),
    isDiscoveringModels: Boolean = false,
    isTestingConnection: Boolean = false,
    connectionTestResult: ConnectionTestResult? = null,
    onSelectProvider: (AiProvider) -> Unit,
    onSelectModel: (String) -> Unit,
    onSaveApiKey: (AiProvider, String) -> Unit,
    onSaveCustomBaseUrl: (String) -> Unit,
    onFallbackChanged: (Boolean) -> Unit,
    onLanguageChanged: (AppLanguage) -> Unit = {},
    onTeamModeChanged: (Boolean) -> Unit = {},
    onTestConnection: () -> Unit = {},
    onDiscoverModels: () -> Unit = {},
    onDetectAutoApi: (apiKey: String, hintUrl: String) -> Unit = { _, _ -> },
    onSaveManualApi: (baseUrl: String, protocol: String, model: String, apiKey: String) -> Unit = { _, _, _, _ -> },
    onDismiss: () -> Unit
) {
    val activeProvider = settings.selectedProvider
    var customModelInput by remember(activeProvider.id, settings.selectedModel) {
        mutableStateOf(settings.selectedModel)
    }
    var apiKeyInput by remember(activeProvider.id, settings.apiKeysByProvider[activeProvider.id]) {
        mutableStateOf(settings.apiKeysByProvider[activeProvider.id].orEmpty())
    }
    var showApiKey by remember(activeProvider.id) { mutableStateOf(false) }
    var baseUrlInput by remember(activeProvider.id, settings.customBaseUrl, settings.autoDetectedBaseUrl) {
        mutableStateOf(
            if (activeProvider == AiProvider.AUTO_API) settings.autoDetectedBaseUrl else settings.customBaseUrl
        )
    }
    var manualProtocolInput by remember(activeProvider.id, settings.customProtocol) {
        mutableStateOf(settings.customProtocol.uppercase().ifBlank { "OPENAI" })
    }
    var savedFeedback by remember(activeProvider.id) { mutableStateOf<String?>(null) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Provayder va Modellar",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Standart model (Firebase orqali) yoki o'z API kalitingiz bilan ishlaydi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text("Tayyor")
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (activeProvider == AiProvider.COREX_KEYLESS) {
                            Icons.Rounded.AutoAwesome
                        } else {
                            Icons.Rounded.Cloud
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (activeProvider == AiProvider.COREX_KEYLESS) {
                                "Faol model: ${settings.activeModelLabel()}"
                            } else {
                                "Faol: ${activeProvider.displayName}"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = when {
                                activeProvider == AiProvider.AUTO_API && settings.autoDetectedBaseUrl.isNotBlank() ->
                                    "${settings.autoDetectedLabel.ifBlank { "Avto API" }} • ${settings.autoDetectedProtocol.ifBlank { "OPENAI" }} • ${settings.selectedModel}"
                                activeProvider == AiProvider.CUSTOM_OPENAI ->
                                    "${settings.customProtocol.ifBlank { "OPENAI" }} • ${settings.selectedModel} • ${settings.customBaseUrl}"
                                activeProvider == AiProvider.COREX_KEYLESS ->
                                    "Firebase orqali boshqariladi"
                                else ->
                                    "Model: ${settings.selectedModel}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Har qanday API da ham ishlaydi: O'zbekcha ovoz (TTS/STT), rasm, PDF/fayl, MP4 video va Ekran Agenti asosiy model (${AiProvider.COREX_KEYLESS.defaultModel}) orqali uzluksiz ishlayveradi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Text(
                text = "1. AI Provayderni tanlang",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AiProvider.entries.forEach { provider ->
                    val isSelected = provider == activeProvider
                    val hasSavedKey = !settings.apiKeysByProvider[provider.id].isNullOrBlank()
                    val statusBadge = when {
                        !provider.requiresApiKey && !provider.supportsCustomBaseUrl -> provider.defaultModel
                        provider == AiProvider.AUTO_API && hasSavedKey && settings.autoDetectedProtocol.isNotBlank() -> settings.autoDetectedProtocol
                        provider == AiProvider.AUTO_API -> "Avto URL"
                        provider == AiProvider.CUSTOM_OPENAI -> settings.customProtocol.ifBlank { "Qo'lda" }
                        hasSavedKey -> "Kalit saqlangan"
                        else -> "API kalit kerak"
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        onClick = {
                            savedFeedback = null
                            onSelectProvider(provider)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("provider_card_${provider.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isSelected) Icons.Rounded.CheckCircle else if (provider.requiresApiKey) Icons.Rounded.Key else Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = provider.displayName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = provider.subtitleUz,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (!provider.requiresApiKey || hasSavedKey) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                }
                            ) {
                                Text(
                                    text = statusBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (!provider.requiresApiKey || hasSavedKey) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Language & Team Mode row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Language,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Muloqot tili:",
                    style = MaterialTheme.typography.labelLarge
                )
                AppLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = settings.appLanguage == lang,
                        onClick = { onLanguageChanged(lang) },
                        label = { Text(lang.shortLabel) },
                        modifier = Modifier.testTag("provider_lang_${lang.name}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Jamoa rejimi (Team Mode)",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Kontekst → Reja → Javob (3 bosqichli chuqur fikrlash)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = settings.teamModeEnabled,
                    onCheckedChange = onTeamModeChanged,
                    modifier = Modifier.testTag("team_mode_switch")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "2. Modelni tanlang yoki yuklang",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (activeProvider != AiProvider.COREX_KEYLESS && activeProvider != AiProvider.ANTHROPIC) {
                    TextButton(
                        onClick = onDiscoverModels,
                        enabled = !isDiscoveringModels,
                        modifier = Modifier.testTag("discover_models_button")
                    ) {
                        if (isDiscoveringModels) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Modellarni yuklash")
                    }
                }
            }

            val allModelOptions = remember(activeProvider.presetModels, discoveredModels) {
                (activeProvider.presetModels + discoveredModels).distinct()
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                allModelOptions.forEach { preset ->
                    FilterChip(
                        selected = settings.selectedModel == preset,
                        onClick = {
                            customModelInput = preset
                            onSelectModel(preset)
                            savedFeedback = "Model tanlandi: $preset"
                        },
                        label = { Text(preset) },
                        modifier = Modifier.testTag("model_chip_$preset")
                    )
                }
            }

            if (activeProvider != AiProvider.COREX_KEYLESS && activeProvider != AiProvider.CUSTOM_OPENAI) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = customModelInput,
                        onValueChange = { customModelInput = it },
                        label = { Text("Ixtiyoriy model ID (masalan: gpt-4o, deepseek-chat)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_model_input")
                    )
                    Button(
                        onClick = {
                            if (customModelInput.isNotBlank()) {
                                onSelectModel(customModelInput.trim())
                                savedFeedback = "Model saqlandi: ${customModelInput.trim()}"
                            }
                        },
                        enabled = customModelInput.isNotBlank(),
                        modifier = Modifier.testTag("apply_custom_model_button")
                    ) {
                        Text("Qo'llash")
                    }
                }
            }

            if (activeProvider == AiProvider.CUSTOM_OPENAI) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Qo'lda API ulash — protokol, URL, model va kalit",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "Protokolni tanlang:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("OPENAI", "ANTHROPIC", "GEMINI").forEach { proto ->
                                FilterChip(
                                    selected = manualProtocolInput == proto,
                                    onClick = {
                                        manualProtocolInput = proto
                                        if (baseUrlInput.isBlank() ||
                                            baseUrlInput == "https://api.openai.com/v1" ||
                                            baseUrlInput == "https://api.anthropic.com/v1" ||
                                            baseUrlInput == "https://generativelanguage.googleapis.com/v1beta"
                                        ) {
                                            baseUrlInput = when (proto) {
                                                "ANTHROPIC" -> "https://api.anthropic.com/v1"
                                                "GEMINI" -> "https://generativelanguage.googleapis.com/v1beta"
                                                else -> "https://api.openai.com/v1"
                                            }
                                        }
                                    },
                                    label = {
                                        Text(
                                            when (proto) {
                                                "OPENAI" -> "OpenAI-mos"
                                                "ANTHROPIC" -> "Anthropic"
                                                else -> "Gemini REST"
                                            }
                                        )
                                    },
                                    modifier = Modifier.testTag("manual_proto_chip_$proto")
                                )
                            }
                        }
                        OutlinedTextField(
                            value = baseUrlInput,
                            onValueChange = { baseUrlInput = it },
                            label = { Text("API Base URL") },
                            placeholder = {
                                Text(
                                    when (manualProtocolInput) {
                                        "ANTHROPIC" -> "https://api.anthropic.com/v1"
                                        "GEMINI" -> "https://generativelanguage.googleapis.com/v1beta"
                                        else -> "https://api.openai.com/v1"
                                    }
                                )
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_base_url_input")
                        )
                        OutlinedTextField(
                            value = customModelInput,
                            onValueChange = { customModelInput = it },
                            label = { Text("Model nomi (masalan: gpt-4o-mini, llama3.2)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manual_model_input")
                        )
                        OutlinedTextField(
                            value = apiKeyInput,
                            onValueChange = { apiKeyInput = it },
                            label = { Text("API kalit (lokal server uchun ixtiyoriy)") },
                            placeholder = { Text("sk-... yoki bo'sh qoldiring") },
                            singleLine = true,
                            visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showApiKey = !showApiKey }) {
                                    Icon(
                                        imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (showApiKey) "Kalitni yashirish" else "Kalitni ko'rsatish"
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manual_api_key_input")
                        )
                        Button(
                            onClick = {
                                savedFeedback = null
                                onSaveManualApi(baseUrlInput, manualProtocolInput, customModelInput, apiKeyInput)
                            },
                            enabled = baseUrlInput.isNotBlank() && customModelInput.isNotBlank() && !isTestingConnection,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_manual_api_button")
                        ) {
                            if (isTestingConnection) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Ulanmoqda...")
                            } else {
                                Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Saqlash va ulash")
                            }
                        }
                    }
                }
            }

            if (activeProvider == AiProvider.AUTO_API) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Avto API — faqat kalitni joylang, URL va modellar avtomatik topiladi",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        if (settings.autoDetectedBaseUrl.isNotBlank()) {
                            Text(
                                text = "Topildi: ${settings.autoDetectedLabel.ifBlank { "API" }} • ${settings.autoDetectedProtocol.ifBlank { "OPENAI" }}\nURL: ${settings.autoDetectedBaseUrl}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        OutlinedTextField(
                            value = baseUrlInput,
                            onValueChange = { baseUrlInput = it },
                            label = { Text("Ixtiyoriy HTTPS Base URL (bo'sh qoldiring — o'zi topadi)") },
                            placeholder = { Text("https://api.example.com/v1") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auto_api_hint_url_input")
                        )
                        Button(
                            onClick = {
                                onDetectAutoApi(apiKeyInput, baseUrlInput)
                                savedFeedback = null
                            },
                            enabled = apiKeyInput.isNotBlank() && !isDiscoveringModels,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auto_api_detect_button")
                        ) {
                            if (isDiscoveringModels) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Tekshirilmoqda...")
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("URL va modellarni avto-topish")
                            }
                        }
                    }
                }
            }

            if (activeProvider != AiProvider.COREX_KEYLESS && activeProvider != AiProvider.CUSTOM_OPENAI) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text("${activeProvider.displayName} API kaliti") },
                        placeholder = {
                            Text(if (activeProvider.requiresApiKey) "sk-..." else "Ixtiyoriy (lokal server bo'lsa bo'sh qoldiring)")
                        },
                        singleLine = true,
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showApiKey) "Kalitni yashirish" else "Kalitni ko'rsatish"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("provider_api_key_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onSaveApiKey(activeProvider, apiKeyInput)
                                savedFeedback = "API kalit qurilmada xavfsiz saqlandi"
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_api_key_button")
                        ) {
                            Text("Kalitni saqlash")
                        }
                        if (apiKeyInput.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    apiKeyInput = ""
                                    onSaveApiKey(activeProvider, "")
                                    savedFeedback = "API kalit o'chirildi"
                                }
                            ) {
                                Text("Tozalash")
                            }
                        }
                    }
                }
            }

            if (activeProvider != AiProvider.COREX_KEYLESS) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Avtomatik zaxira (${AiProvider.COREX_KEYLESS.defaultModel})",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Tashqi API xato bersa darhol ${AiProvider.COREX_KEYLESS.defaultModel} modeliga o'tish",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = settings.fallbackToKeylessOnError,
                        onCheckedChange = onFallbackChanged,
                        modifier = Modifier.testTag("fallback_keyless_switch")
                    )
                }
            }

            OutlinedButton(
                onClick = onTestConnection,
                enabled = !isTestingConnection,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("test_connection_button")
            ) {
                if (isTestingConnection) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text("Ulanishni tekshirish (${activeProvider.displayName})")
            }

            connectionTestResult?.let { res ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (res.success) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = res.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (res.success) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            savedFeedback?.let { note ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

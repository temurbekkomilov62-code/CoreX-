package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AccentStyle
import com.example.data.AppLanguage
import com.example.data.ChatSessionEntity
import com.example.data.MemoryFactEntity
import com.example.data.SpeedPreference
import com.example.data.ThemePreference
import com.example.data.TtsEngineMode
import com.example.data.UserSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryManagerSheet(
    facts: List<MemoryFactEntity>,
    onAddFact: (String, String) -> Unit,
    onDeleteFact: (Long) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    var category by remember { mutableStateOf("Afzallik") }
    var content by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Doimiy Xotira (OpenJarvis)",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Bu faktlar barcha suhbatlarda CoreX ga eslatib turiladi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (facts.isNotEmpty()) {
                    TextButton(onClick = onClearAll) {
                        Text("Tozalash", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Bo'lim") },
                    singleLine = true,
                    modifier = Modifier.weight(0.36f)
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Yangi fakt (masalan: Men Kotlin dasturchisiman)") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(0.64f)
                        .testTag("memory_fact_input")
                )
            }

            Button(
                onClick = {
                    if (content.isNotBlank()) {
                        onAddFact(category, content)
                        content = ""
                    }
                },
                enabled = content.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("memory_add_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("Xotiraga saqlash")
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (facts.isEmpty()) {
                    item {
                        Text(
                            text = "Hozircha saqlangan faktlar yo'q. Suhbatda 'Mening ismim...' yoki 'Men ... yoqtiraman' desangiz, agent o'zi ham saqlab oladi.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                } else {
                    items(facts, key = { it.id }) { fact ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = fact.category.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    Text(
                                        text = fact.content,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                IconButton(onClick = { onDeleteFact(fact.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Faktni o'chirish",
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsShowcaseSheet(
    onTryToolPrompt: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val tools = remember {
        listOf(
            ToolInfo(
                icon = Icons.Rounded.Image,
                title = "AI Rasm Yaratish va Tahrirlash (Kalitsiz)",
                desc = "Istalgan API da ham CoreX kalitsiz rasm chizadi va Galereyaga saqlaydi",
                samplePrompt = "Samarqand Registon maydonini kechki yulduzli osmon ostida futuristik uslubda rasm qilib chizib ber."
            ),
            ToolInfo(
                icon = Icons.Rounded.Description,
                title = "PDF, Word, HTML va Kod Fayllari Yaratish",
                desc = "Yuklab olinadigan haqiqiy PDF, .doc, CSV, JSON va kod fayllari tayyorlash",
                samplePrompt = "O'zbekistonda startap boshlash bo'yicha 5 qadamli qo'llanma tayyorlab PDF fayl shaklida yuklab ber."
            ),
            ToolInfo(
                icon = Icons.Rounded.Movie,
                title = "MP4 Video Yaratish (Kalitsiz)",
                desc = "Matn va sahnalardan qurilmada haqiqiy MP4 video yig'ish va ko'rish",
                samplePrompt = "Kundalik samaradorlikni oshirish bo'yicha 3 sahnali vertikal MP4 video yaratib ber."
            ),
            ToolInfo(
                icon = Icons.Rounded.TouchApp,
                title = "SkyDive Ekran Agenti (Ko'rish va Bosish)",
                desc = "Ekrandagi elementlarni o'qish, tugmalarni bosish, matn yozish va aylantirish",
                samplePrompt = "Hozirgi ekrandagi elementlarni o'qib ber va ekranni tahlil qil."
            ),
            ToolInfo(
                icon = Icons.Rounded.TravelExplore,
                title = "Jonli Veb-Qidiruv va Sahifa o'qish",
                desc = "Internetdan dolzarb ma'lumot topib manbalar bilan tahlil qilish",
                samplePrompt = "O'zbekistonda bugungi dollar kursi va asosiy texnologiya yangiliklarini internetdan qidirib qisqa xulosa ber."
            ),
            ToolInfo(
                icon = Icons.Rounded.NotificationsActive,
                title = "Eslatmalar va Bildirishnoma",
                desc = "Aniq daqiqa va izoh bilan bildirishnomali eslatma yaratish",
                samplePrompt = "15 daqiqadan keyinga 'Choy ichish va tanaffus' nomli eslatma qo'yib ber."
            ),
            ToolInfo(
                icon = Icons.Rounded.BatteryChargingFull,
                title = "Qurilma, batareya va xotira holati",
                desc = "Batareya foizi, bo'sh xotira (GB), internet turi va joriy vaqt",
                samplePrompt = "Hozir telefonimning batareyasi, bo'sh xotirasi, interneti va vaqtini tekshirib ber."
            ),
            ToolInfo(
                icon = Icons.Rounded.Apps,
                title = "O'rnatilgan ilovalarni ko'rish va ochish",
                desc = "Telefondagi ilovalarni topib darhol ishga tushirish",
                samplePrompt = "Telefonimda qanday ilovalar borligini ko'r va Sozlamalar ilovasini och."
            ),
            ToolInfo(
                icon = Icons.Rounded.Alarm,
                title = "Taymer va Budilnik",
                desc = "Ovoz yoki matn bilan taymer va budilnik o'rnatish",
                samplePrompt = "5 daqiqalik taymer o'rnatib ber."
            ),
            ToolInfo(
                icon = Icons.Rounded.Settings,
                title = "Tizim sozlamalarini ochish",
                desc = "Wi-Fi, Bluetooth, Ovoz, Ekran yoki Batareya sozlamalariga tezkor kirish",
                samplePrompt = "Wi-Fi sozlamalarini ochib ber."
            ),
            ToolInfo(
                icon = Icons.Rounded.LocationOn,
                title = "Xarita va yo'nalish",
                desc = "Manzil yoki joyni xaritada topish va yo'nalish ochish",
                samplePrompt = "Xaritada Toshkent Chorsu bozorini ochib ko'rsat."
            ),
            ToolInfo(
                icon = Icons.Rounded.Sms,
                title = "SMS xabar tayyorlash",
                desc = "Tayyor matnli SMS xabarni yuborish oynasida ochish",
                samplePrompt = "Do'stimga 'Salom, bugun soat 18:00 da ko'rishamizmi?' degan SMS tayyorlab ber."
            ),
            ToolInfo(
                icon = Icons.Rounded.Email,
                title = "Email xat tayyorlash",
                desc = "Mavzu va matn bilan elektron pochta oynasini ochish",
                samplePrompt = "Ish yuzasidan rasmiy hamkorlik taklifi haqida email xat tayyorlab och."
            ),
            ToolInfo(
                icon = Icons.Rounded.CalendarMonth,
                title = "Taqvimga tadbir qo'shish",
                desc = "Uchrashuv yoki eslatmani Android taqvimiga tayyorlash",
                samplePrompt = "Ertaga soat 10:00 ga 'Loyiha muhokamasi' nomli tadbir tayyorla."
            ),
            ToolInfo(
                icon = Icons.Rounded.Public,
                title = "Veb-qidiruv va havola",
                desc = "Kerakli ma'lumotni brauzerda darhol qidirish",
                samplePrompt = "OpenJarvis GitHub loyihasini brauzerda qidirib och."
            ),
            ToolInfo(
                icon = Icons.Rounded.Phone,
                title = "Qo'ng'iroq terish oynasi",
                desc = "Raqamni telefon terish ekraniga tayyorlab qo'yish",
                samplePrompt = "+998901234567 raqamini terish oynasiga tayyorla."
            ),
            ToolInfo(
                icon = Icons.Rounded.ContentCopy,
                title = "Buferga nusxalash",
                desc = "Tayyor matn yoki kodni to'g'ridan-to'g'ri clipboardga olish",
                samplePrompt = "O'zbek tilida chiroyli tabrik matni yoz va uni buferga nusxalab qo'y."
            ),
            ToolInfo(
                icon = Icons.Rounded.Share,
                title = "Boshqa ilovalarga ulashish",
                desc = "Matnni Telegram, WhatsApp va boshqa ilovalarga yuborish oynasi",
                samplePrompt = "Bugungi qisqa motivatsion fikr yozib, ulashish oynasini och."
            ),
            ToolInfo(
                icon = Icons.Rounded.Description,
                title = "Jonli HTML va Kod Artefaktlari",
                desc = "Ishlaydigan HTML veb-ilova, kod, hujjat va checklistlar yaratish",
                samplePrompt = "Bitta HTML faylda ishlaydigan oddiy va chiroyli kalkulyator Artefakti yaratib ber."
            ),
            ToolInfo(
                icon = Icons.Rounded.Psychology,
                title = "Doimiy Xotirani boshqarish",
                desc = "Muhim ma'lumotlarni saqlash, eslash va tahrirlash",
                samplePrompt = "Mening asosiy dasturlash tilim Kotlin ekanligini xotirangga saqlab qo'y."
            )
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "CoreX Yagona Agent Vositalari",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Barcha vositalar bitta suhbatda avtomatik ishlaydi — birini bosib sinab ko'ring:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(tools) { item ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        onClick = {
                            onDismiss()
                            onTryToolPrompt(item.samplePrompt)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier
                                        .padding(10.dp)
                                        .size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = item.desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

private data class ToolInfo(
    val icon: ImageVector,
    val title: String,
    val desc: String,
    val samplePrompt: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: UserSettings,
    isBriefingLoading: Boolean = false,
    onThemeChanged: (ThemePreference) -> Unit,
    onAccentStyleChanged: (AccentStyle) -> Unit = {},
    onAutoSpeakChanged: (Boolean) -> Unit,
    onSpeedChanged: (SpeedPreference) -> Unit,
    onLanguageChanged: (AppLanguage) -> Unit = {},
    onKeylessWebSearchChanged: (Boolean) -> Unit,
    onSaveTavilyKey: (String) -> Unit,
    onSelectTokenLimit: (Long) -> Unit = {},
    onResetTokens: () -> Unit = {},
    onSaveTtsConfig: (TtsEngineMode, String, String, String, String, String) -> Unit = { _, _, _, _, _, _ -> },
    onSaveBriefingConfig: (Boolean, Boolean, String, String) -> Unit = { _, _, _, _ -> },
    onGenerateBriefingNow: () -> Unit = {},
    onOpenProviderSheet: () -> Unit,
    onOpenConnectorsSheet: () -> Unit = {},
    onOpenBlockedAppsSheet: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    accountDisplayName: String = "",
    accountEmail: String = "",
    cloudSyncedCount: Int = 0,
    isCloudSyncing: Boolean = false,
    cloudSyncStatusMessage: String? = null,
    onSyncCloudNow: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onDismiss: () -> Unit
) {
    var tavilyInput by remember(settings.tavilyApiKey) { mutableStateOf(settings.tavilyApiKey) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "CoreX Sozlamalari",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                onClick = onOpenProviderSheet,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_open_providers_button")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AI Provayder va Model",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "${settings.selectedProvider.displayName} • ${settings.selectedModel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Tanlash",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Mavzu rejimi",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemePreference.entries.forEach { pref ->
                        FilterChip(
                            selected = settings.theme == pref,
                            onClick = { onThemeChanged(pref) },
                            label = { Text(pref.labelUz) },
                            modifier = Modifier.testTag("theme_chip_${pref.name}")
                        )
                    }
                }
                Text(
                    text = "Rang uslubi",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AccentStyle.entries.forEach { style ->
                        FilterChip(
                            selected = settings.accentStyle == style,
                            onClick = { onAccentStyleChanged(style) },
                            label = { Text(style.label) },
                            modifier = Modifier.testTag("accent_style_${style.name}")
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                onClick = onOpenConnectorsSheet,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_open_connectors_button")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Connectors (${settings.activeConnectorsCount()} faol)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "Google Drive, Gmail, Calendar, GitHub, Telegram, Webhook",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Ochish",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "OpenJarvis Model Rejimi",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SpeedPreference.entries.forEach { speed ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (settings.speedPreference == speed) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = BorderStroke(
                            1.dp,
                            if (settings.speedPreference == speed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        onClick = { onSpeedChanged(speed) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = speed.labelUz,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = speed.descUz,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Javoblarni ovozda o'qish (TTS)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "AI javob berishi bilan avtomatik ovozda eshittirish",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.autoSpeakReplies,
                    onCheckedChange = onAutoSpeakChanged,
                    modifier = Modifier.testTag("settings_tts_switch")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Web Search Settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Kalitsiz veb-qidiruv",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "DuckDuckGo va Wikipedia orqali jonli qidiruv",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.keylessWebSearchEnabled,
                    onCheckedChange = onKeylessWebSearchChanged,
                    modifier = Modifier.testTag("settings_web_search_switch")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Muloqot va ovoz tili",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = settings.appLanguage == lang,
                            onClick = { onLanguageChanged(lang) },
                            label = { Text("${lang.shortLabel} • ${lang.displayName}") },
                            modifier = Modifier.testTag("settings_lang_${lang.name}")
                        )
                    }
                }
            }

            TokenUsageSettingsCard(
                settings = settings,
                onSelectLimit = onSelectTokenLimit,
                onResetTokens = onResetTokens
            )

            VoiceSettingsCard(
                settings = settings,
                onSaveTtsConfig = onSaveTtsConfig
            )

            MorningBriefingSettingsCard(
                settings = settings,
                isBriefingLoading = isBriefingLoading,
                onSaveBriefingConfig = onSaveBriefingConfig,
                onGenerateBriefingNow = onGenerateBriefingNow
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = tavilyInput,
                    onValueChange = { tavilyInput = it },
                    label = { Text("Tavily API Key (ixtiyoriy)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { onSaveTavilyKey(tavilyInput) },
                    modifier = Modifier.testTag("save_tavily_key_button")
                ) {
                    Text("Saqlash")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Security Guardrail: Blocked Apps
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                onClick = onOpenBlockedAppsSheet,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_blocked_apps_button")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Bloklangan ilovalar (${settings.blockedAppKeywords.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "Bank va to'lov ilovalarini himoyalash",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Boshqarish",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Firebase Cloud Sync & Account
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Firebase Cloud Sync ($cloudSyncedCount yozuv)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = accountEmail.ifBlank { accountDisplayName.ifBlank { "Google hisobi ulangan" } },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!cloudSyncStatusMessage.isNullOrBlank()) {
                        Text(
                            text = cloudSyncStatusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onSyncCloudNow,
                            enabled = !isCloudSyncing,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_cloud_sync_button")
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(if (isCloudSyncing) "Sinxronlanmoqda..." else "Bulutga saqlash")
                        }
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onSignOut()
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("settings_sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Chiqish")
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // JSON Backup & Restore
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Zaxira nusxa (JSON)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Suhbatlar, xotira, eslatmalar va artefaktlarni bitta JSON faylga saqlash yoki tiklash",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onExportBackup,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_backup_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Zaxira nusxasini saqlash (JSON)")
                }
                OutlinedButton(
                    onClick = onImportBackup,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_backup_button")
                ) {
                    Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Zaxira nusxasidan tiklash (JSON)")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun CreateProjectDialog(
    onConfirm: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yangi Loyiha (Workspace)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Loyiha nomi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Qisqa tavsif") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Qo'shimcha ko'rsatma (System Prompt)") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(name, description, instructions)
                    onDismiss()
                },
                enabled = name.isNotBlank()
            ) {
                Text("Yaratish")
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
fun RenameSessionDialog(
    session: ChatSessionEntity,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember(session.id) { mutableStateOf(session.title) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Suhbat nomini o'zgartirish") },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                singleLine = true,
                label = { Text("Suhbat sarlavhasi") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(title)
                    onDismiss()
                },
                enabled = title.isNotBlank()
            ) {
                Text("Saqlash")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Bekor qilish")
            }
        }
    )
}

package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Power
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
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
import androidx.compose.material.icons.rounded.ExpandLess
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
import androidx.compose.material3.Slider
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
                title = "AI Rasm Yaratish va Tahrirlash",
                desc = "Chat ichida rasm chizadi va Galereyaga saqlaydi",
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
                title = "MP4 Video Yaratish",
                desc = "Matn va sahnalardan qurilmada haqiqiy MP4 video yig'ish va ko'rish",
                samplePrompt = "Kundalik samaradorlikni oshirish bo'yicha 3 sahnali vertikal MP4 video yaratib ber."
            ),
            ToolInfo(
                icon = Icons.Rounded.TouchApp,
                title = "Ultron & SkyDive Ekran Agenti (Makro + Uzoq bosish)",
                desc = "Ekranni o'qish, bosish, uzoq bosish, surish, matn kutish va ko'p qadamli makro (ekran qulfi va bank himoyasi bilan)",
                samplePrompt = "Hozirgi ekrandagi elementlarni o'qib ber va ekranni tahlil qil."
            ),
            ToolInfo(
                icon = Icons.Rounded.Psychology,
                title = "OpenJarvis MCP & Telemetriya",
                desc = "Remote MCP server vositalarini ishlatish, agent tezligi va muvaffaqiyatini o'lchash hamda spec optimizatsiyasi",
                samplePrompt = "OpenJarvis vositalar telemetriyasini ko'rsat va optimallashtirish tavsiyasini ber."
            ),
            ToolInfo(
                icon = Icons.Rounded.Description,
                title = "Lokal Agent Workspace (Fayl I/O)",
                desc = "Telefonda xavfsiz izolyatsiyalangan papkada fayl yaratish, o'qish, qidirish va o'chirish",
                samplePrompt = "Workspace papkasida 'reja.md' fayl yaratib bugungi 3 ta asosiy vazifani yozib qo'y."
            ),
            ToolInfo(
                icon = Icons.Rounded.Settings,
                title = "Aniq Kalkulyator, Birliklar & Dev API",
                desc = "Kotlin matematika dvigateli, birlik konverter, SHA-256/Base64/JSON/Statistika va HTTPS API so'rovlari",
                samplePrompt = "Hisoblab ber: (1250000 * 1.12) + sqrt(14400) va 50 km ni milyaga o'tkaz."
            ),
            ToolInfo(
                icon = Icons.Rounded.BatteryChargingFull,
                title = "Chuquroq Qurilma Diagnostikasi",
                desc = "RAM, CPU yadrolari, batareya harorati/voltaji, Android SDK va ekran o'lchami",
                samplePrompt = "Telefonimning to'liq diagnostikasini (RAM, CPU, batareya harorati) chiqarib ber."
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
    onUiScaleChanged: (Float) -> Unit = {},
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
    onSwitchGoogleAccount: () -> Unit = {},
    onClearRecentAccounts: () -> Unit = {},
    onSaveHooksConfig: (enabled: Boolean, preTool: String, postTool: String) -> Unit = { _, _, _ -> },
    onSavePrivacyConfig: (localWorkspaceOnly: Boolean, maskLogs: Boolean) -> Unit = { _, _ -> },
    onPickWallpaper: () -> Unit = {},
    onClearWallpaper: () -> Unit = {},
    onWallpaperScrimChanged: (Float) -> Unit = {},
    onImportThemeJson: (String) -> Unit = {},
    onExportThemeJson: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onDismiss: () -> Unit
) {
    var tavilyInput by remember(settings.tavilyApiKey) { mutableStateOf(settings.tavilyApiKey) }
    var hooksEnabledDraft by remember(settings.hooksEnabled) { mutableStateOf(settings.hooksEnabled) }
    var preHookDraft by remember(settings.preToolHook) { mutableStateOf(settings.preToolHook) }
    var postHookDraft by remember(settings.postToolHook) { mutableStateOf(settings.postToolHook) }
    var showImportThemeDialog by remember { mutableStateOf(false) }
    var importThemeText by remember { mutableStateOf("") }
    var expandedSection by remember { mutableStateOf<String?>(null) }

    val toggleSection: (String) -> Unit = { key ->
        expandedSection = if (expandedSection == key) null else key
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Gemini Settings Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("settings_close_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Orqaga"
                    )
                }
                Text(
                    text = "Sozlamalar",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 48.dp)
                )
            }

            // Group 1: Account & Usage Limits (Screenshot 4 top card)
            SettingsGroupCard {
                SettingsRowItem(
                    icon = Icons.Outlined.PersonOutline,
                    title = "Hisobni boshqarish",
                    trailingValue = accountDisplayName.ifBlank { "$cloudSyncedCount bulutda" },
                    expanded = expandedSection == "account",
                    testTag = "settings_row_account",
                    onClick = { toggleSection("account") }
                )
                AnimatedVisibility(visible = expandedSection == "account") {
                    Column(
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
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

                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onSwitchGoogleAccount()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_switch_google_account_button")
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Google hisobni almashtirish")
                        }

                        if (settings.recentGoogleAccounts.isNotEmpty()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Oldingi Google hisoblar (${settings.recentGoogleAccounts.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    TextButton(
                                        onClick = onClearRecentAccounts,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Tozalash", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                settings.recentGoogleAccounts.forEach { acc ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = acc.displayName,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = acc.email.ifBlank { acc.uid.take(10) },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (acc.email.equals(accountEmail, ignoreCase = true) && accountEmail.isNotBlank()) {
                                                Text(
                                                    text = "Faol",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            } else {
                                                TextButton(
                                                    onClick = {
                                                        onDismiss()
                                                        onSwitchGoogleAccount()
                                                    },
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                ) {
                                                    Text("Tanlash")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsHairlineDivider()

                SettingsRowItem(
                    icon = Icons.Outlined.Schedule,
                    title = "Foydalanish limitlari",
                    trailingValue = settings.formattedTotalTokens(),
                    expanded = expandedSection == "limits",
                    testTag = "settings_row_limits",
                    onClick = { toggleSection("limits") }
                )
                AnimatedVisibility(visible = expandedSection == "limits") {
                    Box(modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                        TokenUsageSettingsCard(
                            settings = settings,
                            onSelectLimit = onSelectTokenLimit,
                            onResetTokens = onResetTokens
                        )
                    }
                }
            }

            // Section Title
            Text(
                text = "Sozlamalar",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            // Group 2: Main Settings List (Screenshot 4 bottom card)
            SettingsGroupCard {
                SettingsRowItem(
                    icon = Icons.Outlined.Notifications,
                    title = "Bildirishnomalar",
                    trailingValue = if (settings.morningBriefingEnabled) "Yoqiq" else "O'chiq",
                    expanded = expandedSection == "notifications",
                    testTag = "settings_row_notifications",
                    onClick = { toggleSection("notifications") }
                )
                AnimatedVisibility(visible = expandedSection == "notifications") {
                    Box(modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                        MorningBriefingSettingsCard(
                            settings = settings,
                            isBriefingLoading = isBriefingLoading,
                            onSaveBriefingConfig = onSaveBriefingConfig,
                            onGenerateBriefingNow = onGenerateBriefingNow
                        )
                    }
                }

                SettingsHairlineDivider()

                SettingsRowItem(
                    icon = Icons.Outlined.AutoAwesome,
                    title = "AI Provayder va Modellar",
                    trailingValue = settings.selectedModel.take(16),
                    expanded = false,
                    testTag = "settings_open_providers_button",
                    onClick = onOpenProviderSheet
                )

                SettingsHairlineDivider()

                SettingsRowItem(
                    icon = Icons.Outlined.Tune,
                    title = "Vazifa rejimi",
                    trailingValue = settings.speedPreference.labelUz,
                    expanded = expandedSection == "speed",
                    testTag = "settings_row_speed",
                    onClick = { toggleSection("speed") }
                )
                AnimatedVisibility(visible = expandedSection == "speed") {
                    Column(
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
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
                }

                SettingsHairlineDivider()

                SettingsRowItem(
                    icon = Icons.Outlined.Power,
                    title = "Connectors",
                    trailingValue = "${settings.activeConnectorsCount()} faol",
                    expanded = false,
                    testTag = "settings_open_connectors_button",
                    onClick = onOpenConnectorsSheet
                )

                SettingsHairlineDivider()

                SettingsRowItem(
                    icon = Icons.Outlined.DarkMode,
                    title = "Mavzu",
                    trailingValue = settings.theme.labelUz,
                    expanded = expandedSection == "theme",
                    testTag = "settings_row_theme",
                    onClick = { toggleSection("theme") }
                )
                AnimatedVisibility(visible = expandedSection == "theme") {
                    Column(
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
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
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            AccentStyle.entries.forEach { style ->
                                val unlocked = settings.xpPoints >= style.unlockXp
                                FilterChip(
                                    selected = settings.accentStyle == style,
                                    enabled = unlocked,
                                    onClick = { onAccentStyleChanged(style) },
                                    label = {
                                        Text(
                                            if (unlocked) style.label else "${style.label} (${style.unlockXp} XP)"
                                        )
                                    },
                                    modifier = Modifier.testTag("accent_style_${style.name}")
                                )
                            }
                        }
                        Text(
                            text = "UI o'lchami",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            listOf(0.9f, 1.0f, 1.1f, 1.2f).forEach { scale ->
                                FilterChip(
                                    selected = kotlin.math.abs(settings.uiScale - scale) < 0.02f,
                                    onClick = { onUiScaleChanged(scale) },
                                    label = { Text("${scale}x") },
                                    modifier = Modifier.testTag("ui_scale_chip_${(scale * 10).toInt()}")
                                )
                            }
                        }
                        Text(
                            text = "Shaxsiy fon rasmi (Wallpaper)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onPickWallpaper,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("pick_wallpaper_button")
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (settings.wallpaperPath.isBlank()) "Rasm tanlash" else "Almashtirish")
                            }
                            if (settings.wallpaperPath.isNotBlank()) {
                                OutlinedButton(
                                    onClick = onClearWallpaper,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("clear_wallpaper_button")
                                ) {
                                    Text("Olib tashlash")
                                }
                            }
                        }
                        if (settings.wallpaperPath.isNotBlank()) {
                            Text(
                                text = "Fon xiraligi: ${(settings.wallpaperScrimAlpha * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Slider(
                                value = settings.wallpaperScrimAlpha,
                                onValueChange = onWallpaperScrimChanged,
                                valueRange = 0.45f..0.96f
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onExportThemeJson,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("export_theme_json_button")
                            ) {
                                Text("Tema eksport")
                            }
                            OutlinedButton(
                                onClick = { showImportThemeDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("import_theme_json_button")
                            ) {
                                Text("Tema import")
                            }
                        }
                        if (showImportThemeDialog) {
                            AlertDialog(
                                onDismissRequest = { showImportThemeDialog = false },
                                title = { Text("Tema JSON import") },
                                text = {
                                    OutlinedTextField(
                                        value = importThemeText,
                                        onValueChange = { importThemeText = it },
                                        placeholder = { Text("{\"theme\":\"DARK\",\"accentStyle\":\"TIDE\",\"uiScale\":1.0}") },
                                        minLines = 3,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            onImportThemeJson(importThemeText)
                                            importThemeText = ""
                                            showImportThemeDialog = false
                                        }
                                    ) { Text("Qo'llash") }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showImportThemeDialog = false }) { Text("Bekor") }
                                }
                            )
                        }
                    }
                }

                SettingsHairlineDivider()

                SettingsRowItem(
                    icon = Icons.Outlined.RecordVoiceOver,
                    title = "Ovoz",
                    trailingValue = settings.appLanguage.shortLabel,
                    expanded = expandedSection == "voice",
                    testTag = "settings_row_voice",
                    onClick = { toggleSection("voice") }
                )
                AnimatedVisibility(visible = expandedSection == "voice") {
                    Column(
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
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
                                    text = "Avtomatik ovozda eshittirish",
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
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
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
                        VoiceSettingsCard(
                            settings = settings,
                            onSaveTtsConfig = onSaveTtsConfig
                        )
                    }
                }

                SettingsHairlineDivider()

                SettingsRowItem(
                    icon = Icons.Outlined.CloudDownload,
                    title = "Media va Zaxira",
                    trailingValue = "JSON",
                    expanded = expandedSection == "backup",
                    testTag = "settings_row_backup",
                    onClick = { toggleSection("backup") }
                )
                AnimatedVisibility(visible = expandedSection == "backup") {
                    Column(
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Suhbatlar, xotira, eslatmalar va artefaktlarni JSON faylga saqlash yoki tiklash",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onExportBackup,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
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
                                .heightIn(min = 48.dp)
                                .testTag("import_backup_button")
                        ) {
                            Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Zaxira nusxasidan tiklash (JSON)")
                        }
                    }
                }

                SettingsHairlineDivider()

                SettingsRowItem(
                    icon = Icons.Outlined.Shield,
                    title = "Qurilma boshqaruvi",
                    trailingValue = "${settings.blockedAppKeywords.size} blok",
                    expanded = false,
                    testTag = "settings_blocked_apps_button",
                    onClick = onOpenBlockedAppsSheet
                )

                SettingsHairlineDivider()

                SettingsRowItem(
                    icon = Icons.Outlined.Public,
                    title = "Brauzer",
                    trailingValue = if (settings.keylessWebSearchEnabled) "Yoqiq" else "O'chiq",
                    expanded = expandedSection == "browser",
                    testTag = "settings_row_browser",
                    onClick = { toggleSection("browser") }
                )
                AnimatedVisibility(visible = expandedSection == "browser") {
                    Column(
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Avtomatik veb-qidiruv",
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
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("save_tavily_key_button")
                            ) {
                                Text("Saqlash")
                            }
                        }
                    }
                }

                SettingsHairlineDivider()

                SettingsRowItem(
                    icon = Icons.Outlined.Tune,
                    title = "Hooks (Pre / Post Tool)",
                    trailingValue = if (settings.hooksEnabled) "Yoqiq" else "O'chiq",
                    expanded = expandedSection == "hooks",
                    testTag = "settings_row_hooks",
                    onClick = { toggleSection("hooks") }
                )
                AnimatedVisibility(visible = expandedSection == "hooks") {
                    Column(
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Shell hooklarni yoqish",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Har bir AI amali oldin/keyin agent_workspace/ ichida ishlaydi (max 5s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = hooksEnabledDraft,
                                onCheckedChange = { hooksEnabledDraft = it },
                                modifier = Modifier.testTag("settings_hooks_switch")
                            )
                        }
                        OutlinedTextField(
                            value = preHookDraft,
                            onValueChange = { preHookDraft = it },
                            label = { Text("Pre-Tool buyruq (ixtiyoriy)") },
                            placeholder = { Text("echo pre-run") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = postHookDraft,
                            onValueChange = { postHookDraft = it },
                            label = { Text("Post-Tool buyruq (ixtiyoriy)") },
                            placeholder = { Text("ls -la") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { onSaveHooksConfig(hooksEnabledDraft, preHookDraft, postHookDraft) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("save_hooks_button")
                        ) {
                            Text("Hooklarni saqlash")
                        }
                    }
                }

                SettingsHairlineDivider()

                SettingsRowItem(
                    icon = Icons.Outlined.Shield,
                    title = "Maxfiylik va Ma'lumotlar",
                    trailingValue = if (settings.privacyLocalWorkspaceOnly) "Himoyalangan" else "Standart",
                    expanded = expandedSection == "privacy",
                    testTag = "settings_row_privacy",
                    onClick = { toggleSection("privacy") }
                )
                AnimatedVisibility(visible = expandedSection == "privacy") {
                    Column(
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Workspace fayllarini lokal saqlash",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Fayl mazmuni tashqi reklama/qidiruv xizmatlariga uzatilmaydi",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.privacyLocalWorkspaceOnly,
                                onCheckedChange = { onSavePrivacyConfig(it, settings.privacyMaskLogs) },
                                modifier = Modifier.testTag("privacy_local_workspace_switch")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "API kalit va tokenlarni niqoblash",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Terminal/hook chiqishlarida maxfiy satrlarni yashirish",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.privacyMaskLogs,
                                onCheckedChange = { onSavePrivacyConfig(settings.privacyLocalWorkspaceOnly, it) },
                                modifier = Modifier.testTag("privacy_mask_logs_switch")
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SettingsGroupCard(
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun SettingsHairlineDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        modifier = Modifier.padding(horizontal = 18.dp)
    )
}

@Composable
private fun SettingsRowItem(
    icon: ImageVector,
    title: String,
    trailingValue: String? = null,
    expanded: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!trailingValue.isNullOrBlank()) {
            Text(
                text = trailingValue,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 6.dp)
            )
        }
        Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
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

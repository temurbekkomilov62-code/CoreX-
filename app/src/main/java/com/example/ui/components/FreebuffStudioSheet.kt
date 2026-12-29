package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.webkit.WebView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TabletMac
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ai.AgentWorkspace
import com.example.ai.FreebuffCatalog
import com.example.ai.WhiteboardNote
import com.example.data.AccentStyle
import com.example.data.UserSettings
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

private const val DESIGN_CANVAS_PATH = "design/canvas.html"
private const val WHITEBOARD_PATH = "whiteboard/board.json"

private val DEFAULT_DESIGN_CANVAS = """
    <!DOCTYPE html>
    <html lang="uz"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
    <title>CoreX Design Canvas</title>
    <style>
    body{font-family:system-ui,sans-serif;margin:0;background:#0b1120;color:#e2e8f0;padding:24px;}
    .frame{max-width:420px;margin:0 auto;background:#111827;border:1px solid #1f2937;border-radius:24px;padding:20px;box-shadow:0 20px 50px #00000066;}
    .badge{display:inline-block;padding:4px 10px;border-radius:99px;background:#0ea5e922;color:#38bdf8;font-size:12px;font-weight:600;}
    h1{margin:12px 0 8px;font-size:24px;}
    .stats{display:grid;grid-template-columns:1fr 1fr;gap:10px;margin:16px 0;}
    .stat{background:#1f2937;border-radius:16px;padding:12px;}
    .num{font-size:20px;font-weight:700;color:#34d399;}
    .btn{display:block;width:100%;text-align:center;padding:14px;border-radius:14px;background:linear-gradient(90deg,#0ea5e9,#10b981);color:#04121d;font-weight:700;text-decoration:none;margin-top:12px;}
    </style></head><body>
    <div class="frame"><span class="badge">UI Maket • Freebuff Design</span>
    <h1>CoreX Dashboard</h1><p style="color:#94a3b8;font-size:14px;">Matn bilan tasvirlab, istalgan qismni qayta chizdirishingiz mumkin.</p>
    <div class="stats"><div class="stat"><div class="num">128</div><div style="font-size:12px;color:#94a3b8;">Faol vazifa</div></div>
    <div class="stat"><div class="num">99.4%</div><div style="font-size:12px;color:#94a3b8;">Uptime</div></div></div>
    <a class="btn" href="#">Davom etish</a></div></body></html>
""".trimIndent()

private fun noteBgColor(key: String): Color = when (key) {
    "mint" -> Color(0xFFD1FAE5)
    "sky" -> Color(0xFFE0F2FE)
    "rose" -> Color(0xFFFFE4E6)
    "violet" -> Color(0xFFEDE9FE)
    else -> Color(0xFFFEF3C7)
}

private fun noteFgColor(key: String): Color = when (key) {
    "mint" -> Color(0xFF064E3B)
    "sky" -> Color(0xFF0C4A6E)
    "rose" -> Color(0xFF881337)
    "violet" -> Color(0xFF4C1D95)
    else -> Color(0xFF78350F)
}

private fun loadWhiteboardNotes(raw: String): List<WhiteboardNote> {
    if (raw.isBlank()) {
        return listOf(
            WhiteboardNote(text = "Asosiy g'oya: foydalanuvchi oqimini soddalashtirish", x = 24f, y = 24f, colorKey = "amber", votes = 2),
            WhiteboardNote(text = "Buffy karta dizayni: Approve / Settings / Shop", x = 180f, y = 170f, colorKey = "sky", votes = 1),
            WhiteboardNote(text = "Keyingi bosqich: Design Canvas + Themes", x = 40f, y = 330f, colorKey = "mint", votes = 0)
        )
    }
    return runCatching {
        val arr = JSONArray(raw)
        List(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            WhiteboardNote(
                id = obj.optString("id"),
                text = obj.optString("text"),
                x = obj.optDouble("x", 32.0).toFloat(),
                y = obj.optDouble("y", 32.0).toFloat(),
                colorKey = obj.optString("colorKey", "amber"),
                votes = obj.optInt("votes", 0)
            )
        }
    }.getOrDefault(emptyList())
}

private fun saveWhiteboardNotesJson(notes: List<WhiteboardNote>): String {
    val arr = JSONArray()
    notes.forEach { n ->
        arr.put(JSONObject().apply {
            put("id", n.id)
            put("text", n.text)
            put("x", n.x.toDouble())
            put("y", n.y.toDouble())
            put("colorKey", n.colorKey)
            put("votes", n.votes)
        })
    }
    return arr.toString(2)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FreebuffStudioSheet(
    initialTab: Int = 0,
    initialPrompt: String = "",
    settings: UserSettings,
    onSendToComposer: (String) -> Unit,
    onApplyAccentStyle: (AccentStyle) -> Unit,
    onAwardQuest: (Int, String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .testTag("freebuff_studio_sheet")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CoreX Studio",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Design Canvas · Whiteboard · Rewards & XP",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("studio_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Yopish")
                }
            }

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Design") },
                    icon = { Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("studio_tab_design")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Whiteboard") },
                    icon = { Icon(Icons.Rounded.Draw, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("studio_tab_whiteboard")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Rewards") },
                    icon = { Icon(Icons.Rounded.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("studio_tab_rewards")
                )
            }

            HorizontalDivider()

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (selectedTab) {
                    0 -> DesignCanvasTab(
                        initialPrompt = initialPrompt,
                        onAskAi = { prompt ->
                            onAwardQuest(25, "use_design")
                            onSendToComposer(prompt)
                            onDismiss()
                        }
                    )
                    1 -> WhiteboardTab(
                        onSaved = { onAwardQuest(25, "use_whiteboard") },
                        onSendToAi = { prompt ->
                            onAwardQuest(25, "use_whiteboard")
                            onSendToComposer(prompt)
                            onDismiss()
                        }
                    )
                    else -> RewardsTab(
                        settings = settings,
                        onApplyAccentStyle = onApplyAccentStyle
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun DesignCanvasTab(
    initialPrompt: String,
    onAskAi: (String) -> Unit
) {
    val context = LocalContext.current
    var canvasHtml by remember {
        mutableStateOf(
            AgentWorkspace.readFile(context, DESIGN_CANVAS_PATH).getOrNull()?.takeIf { it.isNotBlank() }
                ?: DEFAULT_DESIGN_CANVAS
        )
    }
    var designPrompt by remember(initialPrompt) { mutableStateOf(initialPrompt) }
    var viewportMode by remember { mutableStateOf("mobile") }
    var codeMode by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = !codeMode && viewportMode == "mobile",
                onClick = { codeMode = false; viewportMode = "mobile" },
                leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, null, Modifier.size(16.dp)) },
                label = { Text("Mobil") },
                modifier = Modifier.heightIn(min = 48.dp)
            )
            FilterChip(
                selected = !codeMode && viewportMode == "tablet",
                onClick = { codeMode = false; viewportMode = "tablet" },
                leadingIcon = { Icon(Icons.Rounded.TabletMac, null, Modifier.size(16.dp)) },
                label = { Text("Planshet") },
                modifier = Modifier.heightIn(min = 48.dp)
            )
            FilterChip(
                selected = !codeMode && viewportMode == "desktop",
                onClick = { codeMode = false; viewportMode = "desktop" },
                leadingIcon = { Icon(Icons.Rounded.DesktopWindows, null, Modifier.size(16.dp)) },
                label = { Text("Desktop") },
                modifier = Modifier.heightIn(min = 48.dp)
            )
            FilterChip(
                selected = codeMode,
                onClick = { codeMode = !codeMode },
                leadingIcon = { Icon(if (codeMode) Icons.Rounded.Visibility else Icons.Rounded.Code, null, Modifier.size(16.dp)) },
                label = { Text(if (codeMode) "Preview" else "HTML Kod") },
                modifier = Modifier.heightIn(min = 48.dp)
            )
            OutlinedButton(
                onClick = {
                    val res = AgentWorkspace.writeFile(context, DESIGN_CANVAS_PATH, canvasHtml)
                    statusText = if (res.isSuccess) "Saqlandi: $DESIGN_CANVAS_PATH" else "Saqlashda xatolik"
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Save, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Saqlash")
            }
            OutlinedButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, canvasHtml)
                    }
                    runCatching { context.startActivity(Intent.createChooser(intent, "Maket HTML ulashish")) }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Share, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Ulashish")
            }
        }

        if (!statusText.isNullOrBlank()) {
            Text(
                text = statusText.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f)),
            contentAlignment = Alignment.Center
        ) {
            if (codeMode) {
                OutlinedTextField(
                    value = canvasHtml,
                    onValueChange = { canvasHtml = it },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .testTag("design_html_input")
                )
            } else {
                val widthFraction = when (viewportMode) {
                    "mobile" -> 0.72f
                    "tablet" -> 0.90f
                    else -> 1.0f
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth(widthFraction)
                        .fillMaxHeight(0.96f)
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                loadDataWithBaseURL(null, canvasHtml, "text/html", "UTF-8", null)
                            }
                        },
                        update = { wv ->
                            if (wv.tag != canvasHtml) {
                                wv.tag = canvasHtml
                                wv.loadDataWithBaseURL(null, canvasHtml, "text/html", "UTF-8", null)
                            }
                        },
                        onRelease = { wv ->
                            wv.stopLoading()
                            wv.destroy()
                        }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = designPrompt,
                onValueChange = { designPrompt = it },
                placeholder = { Text("Design by asking: qanday ekran chizaylik?") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("design_prompt_input")
            )
            Button(
                onClick = {
                    val req = designPrompt.trim().ifBlank { "zamonaviy mobil moliya ilovasi bosh ekrani" }
                    onAskAi("@media \"$req\" uchun zamonaviy UI/UX maketni bitta HTML/CSS fayl ko'rinishida chiz va workspace'dagi $DESIGN_CANVAS_PATH fayliga yoz.")
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("design_generate_button")
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Chiz")
            }
        }
    }
}

@Composable
private fun WhiteboardTab(
    onSaved: () -> Unit,
    onSendToAi: (String) -> Unit
) {
    val context = LocalContext.current
    var notes by remember {
        mutableStateOf(
            loadWhiteboardNotes(AgentWorkspace.readFile(context, WHITEBOARD_PATH).getOrDefault(""))
        )
    }
    var newNoteText by remember { mutableStateOf("") }
    var selectedColor by remember { mutableStateOf("amber") }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = newNoteText,
                onValueChange = { newNoteText = it },
                placeholder = { Text("Yangi g'oya yoki blok...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("whiteboard_note_input")
            )
            Button(
                onClick = {
                    val t = newNoteText.trim()
                    if (t.isNotBlank()) {
                        notes = notes + WhiteboardNote(
                            text = t,
                            x = 30f + (notes.size * 26) % 160,
                            y = 30f + (notes.size * 58) % 280,
                            colorKey = selectedColor
                        )
                        newNoteText = ""
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("whiteboard_add_note_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Qo'shish")
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("amber", "mint", "sky", "rose", "violet").forEach { key ->
                Surface(
                    onClick = { selectedColor = key },
                    shape = CircleShape,
                    color = noteBgColor(key),
                    border = if (selectedColor == key) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.size(48.dp)
                ) {}
            }
            OutlinedButton(
                onClick = {
                    val ok = AgentWorkspace.writeFile(context, WHITEBOARD_PATH, saveWhiteboardNotesJson(notes)).isSuccess
                    statusBanner = if (ok) "Doska saqlandi (${notes.size} ta karta)" else "Saqlashda xatolik"
                    if (ok) onSaved()
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("whiteboard_save_button")
            ) {
                Icon(Icons.Rounded.Save, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Saqlash")
            }
            OutlinedButton(
                onClick = {
                    val summary = notes.sortedByDescending { it.votes }
                        .joinToString("\n") { "- [${it.votes} ovoz] ${it.text}" }
                    onSendToAi("Whiteboard doskamdagi g'oyalarni tahlil qilib, ustuvor reja tuz:\n$summary")
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("whiteboard_ai_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("AI tahlil")
            }
        }

        if (!statusBanner.isNullOrBlank()) {
            Text(
                text = statusBanner.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (notes.isEmpty()) {
                    Text(
                        text = "Doska bo'sh — yuqoridan stiker qo'shing va barmoq bilan suring.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center).padding(16.dp)
                    )
                }
                notes.forEach { note ->
                    val bg = noteBgColor(note.colorKey)
                    val fg = noteFgColor(note.colorKey)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = bg,
                        shadowElevation = 3.dp,
                        border = BorderStroke(1.dp, fg.copy(alpha = 0.2f)),
                        modifier = Modifier
                            .offset { IntOffset(note.x.roundToInt(), note.y.roundToInt()) }
                            .width(196.dp)
                            .pointerInput(note.id) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    notes = notes.map { item ->
                                        if (item.id == note.id) {
                                            item.copy(
                                                x = (item.x + dragAmount.x).coerceAtLeast(0f),
                                                y = (item.y + dragAmount.y).coerceAtLeast(0f)
                                            )
                                        } else item
                                    }
                                }
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = note.text,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = fg
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = {
                                        notes = notes.map { if (it.id == note.id) it.copy(votes = it.votes + 1) else it }
                                    },
                                    shape = CircleShape,
                                    color = fg.copy(alpha = 0.12f),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Rounded.ThumbUp, "Ovoz berish", tint = fg, modifier = Modifier.size(14.dp))
                                        Text("${note.votes}", style = MaterialTheme.typography.labelSmall, color = fg)
                                    }
                                }
                                IconButton(
                                    onClick = { notes = notes.filterNot { it.id == note.id } }
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, "O'chirish", tint = fg, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RewardsTab(
    settings: UserSettings,
    onApplyAccentStyle: (AccentStyle) -> Unit
) {
    val level = (settings.xpPoints / 50) + 1
    val levelProgress = (settings.xpPoints % 50) / 50f

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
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
                        Column {
                            Text(
                                text = "Daraja $level · ${settings.xpPoints} XP",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Keyingi darajagacha ${50 - (settings.xpPoints % 50)} XP qoldi",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.LocalFireDepartment, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "${settings.streakDays} kun",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    LinearProgressIndicator(
                        progress = { levelProgress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }

        item {
            Text(
                text = "Ochiladigan mavzular (Unlockable Themes)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
        }

        items(AccentStyle.entries.filter { it.unlockXp > 0 }, key = { it.name }) { style ->
            val unlocked = settings.xpPoints >= style.unlockXp
            val selected = settings.accentStyle == style
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (unlocked) Icons.Rounded.Palette else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(style.label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        Text(
                            text = if (unlocked) "Ochilgan — qo'llashga tayyor" else "${style.unlockXp} XP da ochiladi",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (unlocked) {
                        if (selected) {
                            Text("Faol", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        } else {
                            OutlinedButton(
                                onClick = { onApplyAccentStyle(style) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Qo'llash")
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Kvestlar (Quests)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
        }

        items(FreebuffCatalog.rewardQuests, key = { it.id }) { quest ->
            val done = settings.completedQuests.contains(quest.id)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (done) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = if (done) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(quest.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium))
                        Text(quest.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = "+${quest.xpReward} XP",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (done) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

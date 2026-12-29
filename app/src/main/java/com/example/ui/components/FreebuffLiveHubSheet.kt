package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Web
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ai.AgentWorkspace
import com.example.ai.EcosystemProject
import com.example.ai.FreebuffCatalog
import org.json.JSONTokener
import java.net.URLEncoder

private const val SITE_FILE_PATH = "site/index.html"

private data class ShopTarget(
    val name: String,
    val subtitle: String,
    val buildUrl: (String) -> String
)

private val SHOP_TARGETS = listOf(
    ShopTarget(
        name = "Uzum Market",
        subtitle = "O'zbekistondagi tez yetkazib berish va narxlar",
        buildUrl = { q -> "https://uzum.uz/uz/search?query=${urlEnc(q)}" }
    ),
    ShopTarget(
        name = "Yandex Market",
        subtitle = "Keng katalog va sharhlar solishtiruvi",
        buildUrl = { q -> "https://market.yandex.uz/search?text=${urlEnc(q)}" }
    ),
    ShopTarget(
        name = "Ozon",
        subtitle = "Texnika, kiyim va uy buyumlari",
        buildUrl = { q -> "https://www.ozon.ru/search/?text=${urlEnc(q)}" }
    ),
    ShopTarget(
        name = "Google Shopping",
        subtitle = "Global narxlar va do'konlarni solishtirish",
        buildUrl = { q -> "https://www.google.com/search?tbm=shop&q=${urlEnc(q)}" }
    ),
    ShopTarget(
        name = "Booking.com",
        subtitle = "Mehmonxona va sayohat narxlarini ko'rish",
        buildUrl = { q -> "https://www.booking.com/searchresults.html?ss=${urlEnc(q)}" }
    )
)

private fun urlEnc(raw: String): String =
    try {
        URLEncoder.encode(raw.trim().ifBlank { "smartfon" }, "UTF-8")
    } catch (_: Exception) {
        raw.trim().replace(" ", "+")
    }

private fun normalizeBrowserUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return "https://www.google.com"
    if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
    return if (trimmed.contains('.') && !trimmed.contains(' ')) {
        "https://$trimmed"
    } else {
        "https://www.google.com/search?q=${urlEnc(trimmed)}"
    }
}

private fun htmlTemplate(kind: String): String = when (kind) {
    "Portfolio" -> """
        <!DOCTYPE html>
        <html lang="uz"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
        <title>Portfolio — CoreX</title>
        <style>
        body{font-family:system-ui,sans-serif;margin:0;background:#0f172a;color:#e2e8f0;padding:28px;}
        .card{background:#1e293b;border:1px solid #334155;border-radius:16px;padding:20px;margin-bottom:16px;}
        h1{margin:0 0 6px;font-size:28px;color:#38bdf8;}
        .tag{display:inline-block;background:#0ea5e922;color:#7dd3fc;padding:4px 10px;border-radius:99px;font-size:12px;margin:4px 4px 0 0;}
        a{color:#38bdf8;text-decoration:none;font-weight:600;}
        </style></head><body>
        <div class="card"><h1>Ism Familiya</h1><p>Android &amp; AI Dasturchi — CoreX bilan yaratilgan portfolio.</p>
        <span class="tag">Kotlin</span><span class="tag">Compose</span><span class="tag">AI Agent</span></div>
        <div class="card"><h2>Loyihalar</h2><p><strong>CoreX Mobile</strong> — ko'p agentli yordamchi va jonli brauzer.</p></div>
        </body></html>
    """.trimIndent()
    "Shop Card" -> """
        <!DOCTYPE html>
        <html lang="uz"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
        <title>Mini Do'kon</title>
        <style>
        body{font-family:system-ui,sans-serif;background:#f8fafc;color:#0f172a;padding:20px;margin:0;}
        .grid{display:grid;gap:14px;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));}
        .item{background:#fff;border-radius:16px;padding:16px;border:1px solid #e2e8f0;box-shadow:0 2px 8px #0000000a;}
        .price{font-size:20px;font-weight:700;color:#059669;margin:8px 0;}
        button{width:100%;padding:12px;border:none;border-radius:12px;background:#0f172a;color:#fff;font-weight:600;}
        </style></head><body>
        <h2>Tavsiya etilgan mahsulotlar</h2>
        <div class="grid">
          <div class="item"><h3>Smart Soat Pro</h3><p>AMOLED ekran, 7 kun quvvat.</p><div class="price">499 000 so'm</div><button onclick="alert('Buyurtma uchun rasmiy do\'konga o\'ting')">Batafsil</button></div>
          <div class="item"><h3>Simsiz Quloqchin</h3><p>Faol shovqin bosish (ANC).</p><div class="price">329 000 so'm</div><button onclick="alert('Buyurtma uchun rasmiy do\'konga o\'ting')">Batafsil</button></div>
        </div></body></html>
    """.trimIndent()
    "Link-in-Bio" -> """
        <!DOCTYPE html>
        <html lang="uz"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
        <title>Mening Havolalarim</title>
        <style>
        body{font-family:system-ui,sans-serif;background:linear-gradient(135deg,#0f172a,#1e1b4b);color:#fff;min-height:100vh;display:flex;align-items:center;justify-content:center;margin:0;padding:24px;}
        .wrap{width:100%;max-width:360px;text-align:center;}
        .avatar{width:76px;height:76px;border-radius:50%;background:#38bdf8;margin:0 auto 12px;display:flex;align-items:center;justify-content:center;font-size:28px;font-weight:800;color:#0f172a;}
        .btn{display:block;padding:14px;border-radius:14px;background:#ffffff18;border:1px solid #ffffff30;color:#fff;text-decoration:none;margin:10px 0;font-weight:600;}
        </style></head><body><div class="wrap">
        <div class="avatar">CX</div><h2>@corex_user</h2><p>Foydali loyiha va kanallarim</p>
        <a class="btn" href="#">Telegram Kanal</a>
        <a class="btn" href="#">Instagram</a>
        <a class="btn" href="#">GitHub Loyihalar</a>
        </div></body></html>
    """.trimIndent()
    else -> """
        <!DOCTYPE html>
        <html lang="uz"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
        <title>CoreX Web Builder</title>
        <style>
        body{font-family:system-ui,sans-serif;margin:0;background:#09090b;color:#f4f4f5;padding:32px 20px;text-align:center;}
        .hero{max-width:520px;margin:0 auto;padding:28px;border-radius:24px;background:#18181b;border:1px solid #27272a;}
        h1{font-size:32px;margin:0 0 12px;background:linear-gradient(90deg,#34d399,#38bdf8);-webkit-background-clip:text;color:transparent;}
        p{color:#a1a1aa;line-height:1.6;}
        .cta{display:inline-block;margin-top:16px;padding:12px 24px;border-radius:12px;background:#10b981;color:#052e16;font-weight:700;text-decoration:none;}
        </style></head><body>
        <div class="hero"><h1>Salom, CoreX!</h1>
        <p>Bu jonli HTML/CSS/JS muharriri. Kodni o'zgartiring yoki AI bilan yaratish tugmasini bosing.</p>
        <a class="cta" href="#">Boshlash</a></div>
        </body></html>
    """.trimIndent()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FreebuffLiveHubSheet(
    initialTab: Int = 0,
    initialUrl: String = "https://www.google.com",
    initialQuery: String = "",
    onSendToComposer: (String) -> Unit,
    onOpenConnectors: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    var browserUrl by remember(initialUrl) { mutableStateOf(normalizeBrowserUrl(initialUrl)) }
    var shopQuery by remember(initialQuery) { mutableStateOf(initialQuery) }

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
                .testTag("freebuff_live_hub_sheet")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CoreX Live Hub",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Jonli Brauzer · Sayt yasash · Shop · Open-Source Hub",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("live_hub_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Yopish")
                }
            }

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Brauzer", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("hub_tab_browser")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Sayt", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Rounded.Web, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("hub_tab_builder")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Shop", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Rounded.ShoppingBag, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("hub_tab_shop")
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("Hub", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Rounded.Hub, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("hub_tab_ecosystem")
                )
            }

            HorizontalDivider()

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (selectedTab) {
                    0 -> LiveBrowserTab(
                        url = browserUrl,
                        onUrlChanged = { browserUrl = it },
                        onSendPageToChat = { pageSummary ->
                            onSendToComposer(pageSummary)
                            onDismiss()
                        }
                    )
                    1 -> WebsiteBuilderTab(
                        initialPromptTopic = initialQuery,
                        onAskAiToBuild = { prompt ->
                            onSendToComposer(prompt)
                            onDismiss()
                        }
                    )
                    2 -> ShopPanelTab(
                        query = shopQuery,
                        onQueryChange = { shopQuery = it },
                        onOpenInBrowser = { targetUrl ->
                            browserUrl = targetUrl
                            selectedTab = 0
                        }
                    )
                    else -> EcosystemHubTab(
                        onOpenUrl = { url ->
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        },
                        onConfigureProxy = {
                            onDismiss()
                            onOpenConnectors()
                        }
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun LiveBrowserTab(
    url: String,
    onUrlChanged: (String) -> Unit,
    onSendPageToChat: (String) -> Unit
) {
    var addressText by remember(url) { mutableStateOf(url) }
    var currentTitle by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var userTakeover by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(url) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (wv.url != url) wv.loadUrl(url)
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = { if (webViewRef?.canGoBack() == true) webViewRef?.goBack() },
                modifier = Modifier.testTag("browser_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Orqaga")
            }
            IconButton(
                onClick = { if (webViewRef?.canGoForward() == true) webViewRef?.goForward() },
                modifier = Modifier.testTag("browser_forward_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Oldinga")
            }
            OutlinedTextField(
                value = addressText,
                onValueChange = { addressText = it },
                singleLine = true,
                placeholder = { Text("https://... yoki qidiruv") },
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(
                    onGo = {
                        val normalized = normalizeBrowserUrl(addressText)
                        onUrlChanged(normalized)
                        webViewRef?.loadUrl(normalized)
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("browser_url_input")
            )
            IconButton(
                onClick = {
                    if (isLoading) {
                        webViewRef?.stopLoading()
                    } else {
                        val normalized = normalizeBrowserUrl(addressText)
                        if (normalized != webViewRef?.url) {
                            onUrlChanged(normalized)
                            webViewRef?.loadUrl(normalized)
                        } else {
                            webViewRef?.reload()
                        }
                    }
                },
                modifier = Modifier.testTag("browser_reload_stop_button")
            ) {
                Icon(
                    imageVector = if (isLoading) Icons.Rounded.Stop else Icons.Rounded.Refresh,
                    contentDescription = if (isLoading) "To'xtatish" else "Yangilash"
                )
            }
        }

        if (isLoading) {
            LinearProgressIndicator(
                progress = { (progress / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = userTakeover,
                onClick = { userTakeover = !userTakeover },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = {
                    Text(if (userTakeover) "Nazorat sizda (Login/2FA)" else "Boshqaruvni olish")
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("browser_takeover_chip")
            )
            OutlinedButton(
                onClick = {
                    val wv = webViewRef ?: return@OutlinedButton
                    val safeUrl = wv.url ?: url
                    val safeTitle = currentTitle.ifBlank { safeUrl }
                    wv.evaluateJavascript("(document.body && document.body.innerText ? document.body.innerText.slice(0,800) : '')") { raw ->
                        val snippet = try {
                            (JSONTokener(raw ?: "\"\"").nextValue() as? String).orEmpty()
                        } catch (_: Exception) {
                            ""
                        }.trim().replace(Regex("\\s+"), " ").take(650)
                        val msg = buildString {
                            append("Brauzer sahifasini tahlil qil:\n")
                            append("Sarlavha: ").append(safeTitle).append('\n')
                            append("URL: ").append(safeUrl).append('\n')
                            if (snippet.isNotBlank()) {
                                append("Matn parchasi: ").append(snippet)
                            }
                        }
                        onSendPageToChat(msg)
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("browser_send_to_chat_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sahifani chatga yuborish")
            }
        }

        if (userTakeover) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Login, captcha yoki 2FA ni xavfsiz o'zingiz kiriting — CoreX parollaringizni o'qimaydi.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        AndroidView(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.setSupportZoom(true)
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = newProgress
                        }

                        override fun onReceivedTitle(view: WebView?, title: String?) {
                            currentTitle = title.orEmpty()
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val next = request?.url?.toString() ?: return false
                            return !(next.startsWith("http://") || next.startsWith("https://"))
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            isLoading = true
                            if (!url.isNullOrBlank()) {
                                addressText = url
                                onUrlChanged(url)
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            isLoading = false
                            if (!url.isNullOrBlank()) {
                                addressText = url
                                onUrlChanged(url)
                            }
                        }
                    }
                    loadUrl(url)
                    webViewRef = this
                }
            }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebsiteBuilderTab(
    initialPromptTopic: String,
    onAskAiToBuild: (String) -> Unit
) {
    val context = LocalContext.current
    var htmlCode by remember {
        mutableStateOf(
            AgentWorkspace.readFile(context, SITE_FILE_PATH).getOrNull()?.takeIf { it.isNotBlank() }
                ?: htmlTemplate("Landing")
        )
    }
    var previewMode by remember { mutableStateOf(true) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("Landing", "Portfolio", "Shop Card", "Link-in-Bio").forEach { tpl ->
                FilterChip(
                    selected = false,
                    onClick = {
                        htmlCode = htmlTemplate(tpl)
                        statusBanner = "$tpl shabloni yuklandi"
                    },
                    label = { Text(tpl) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = !previewMode,
                onClick = { previewMode = false },
                leadingIcon = { Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Kod") },
                modifier = Modifier.heightIn(min = 48.dp).testTag("builder_code_mode_chip")
            )
            FilterChip(
                selected = previewMode,
                onClick = { previewMode = true },
                leadingIcon = { Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Jonli Preview") },
                modifier = Modifier.heightIn(min = 48.dp).testTag("builder_preview_mode_chip")
            )
            OutlinedButton(
                onClick = {
                    val result = AgentWorkspace.writeFile(context, SITE_FILE_PATH, htmlCode)
                    statusBanner = if (result.isSuccess) "Saqlandi: $SITE_FILE_PATH" else "Saqlashda xatolik"
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("builder_save_button")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Saqlash")
            }
            OutlinedButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "CoreX sayt HTML kodi")
                        putExtra(Intent.EXTRA_TEXT, htmlCode)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(intent, "HTML kodni ulashish"))
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("builder_share_button")
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Ulashish")
            }
            Button(
                onClick = {
                    val topic = initialPromptTopic.ifBlank { "zamonaviy mobil-mos landing sahifa" }
                    onAskAiToBuild("@media $topic uchun to'liq bitta HTML/CSS/JS fayl yarat va workspace'dagi $SITE_FILE_PATH fayliga yoz.")
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("builder_ai_button")
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("AI bilan yaratish")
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
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            if (previewMode) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            loadDataWithBaseURL(null, htmlCode, "text/html", "UTF-8", null)
                        }
                    },
                    update = { wv ->
                        if (wv.tag != htmlCode) {
                            wv.tag = htmlCode
                            wv.loadDataWithBaseURL(null, htmlCode, "text/html", "UTF-8", null)
                        }
                    },
                    onRelease = { wv ->
                        wv.stopLoading()
                        wv.destroy()
                    }
                )
            } else {
                OutlinedTextField(
                    value = htmlCode,
                    onValueChange = { htmlCode = it },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .testTag("builder_html_input")
                )
            }
        }
    }
}

@Composable
private fun ShopPanelTab(
    query: String,
    onQueryChange: (String) -> Unit,
    onOpenInBrowser: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        text = "CoreX ruxsatingizsiz hech qachon buyurtma bermaydi va to'lov yechmaydi. Tanlangan do'kon jonli brauzerda ochiladi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                label = { Text("Nima qidiramiz? (masalan: noutbuk, mehmonxona)") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shop_search_input")
            )
        }

        items(SHOP_TARGETS) { target ->
            Surface(
                onClick = { onOpenInBrowser(target.buildUrl(query)) },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shop_target_${target.name.lowercase().replace(" ", "_")}")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ShoppingBag,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = target.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = target.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = "${target.name} ni ochish",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun EcosystemHubTab(
    onOpenUrl: (String) -> Unit,
    onConfigureProxy: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Hammasi") }

    val filtered = remember(searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        FreebuffCatalog.ecosystemProjects.filter { item ->
            val catMatch = selectedCategory == "Hammasi" || item.category == selectedCategory
            val qMatch = q.isBlank() ||
                item.name.lowercase().contains(q) ||
                item.repo.lowercase().contains(q) ||
                item.summary.lowercase().contains(q)
            catMatch && qMatch
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                placeholder = { Text("20 ta ochiq kodli loyihadan qidirish...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hub_search_input")
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FreebuffCatalog.ecosystemCategories.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.repo }) { project ->
                EcosystemProjectCard(
                    project = project,
                    onOpenUrl = onOpenUrl,
                    onConfigureProxy = onConfigureProxy
                )
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun EcosystemProjectCard(
    project: EcosystemProject,
    onOpenUrl: (String) -> Unit,
    onConfigureProxy: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${project.repo} · ${project.license}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = project.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = project.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { onOpenUrl(project.url) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("GitHub")
                }
                if (project.isApiProxy) {
                    OutlinedButton(
                        onClick = onConfigureProxy,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Endpoint sozlash")
                    }
                }
            }
        }
    }
}

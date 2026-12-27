package com.example.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class WebSearchHit(
    val title: String,
    val url: String,
    val snippet: String
)

data class WebSearchOutcome(
    val providerUsed: String,
    val directAnswer: String,
    val hits: List<WebSearchHit>
)

class WebSearchClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun search(
        query: String,
        tavilyApiKey: String,
        allowKeyless: Boolean
    ): WebSearchOutcome = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) {
            return@withContext WebSearchOutcome("none", "", emptyList())
        }

        if (tavilyApiKey.isNotBlank()) {
            runCatching { searchTavily(cleanQuery, tavilyApiKey) }.getOrNull()?.let {
                return@withContext it
            }
        }

        if (!allowKeyless) {
            throw IllegalStateException("Kalitsiz veb-qidiruv o'chirilgan va Tavily API kaliti kiritilmagan.")
        }

        val hits = mutableListOf<WebSearchHit>()
        var directAnswer = ""

        // 1. DuckDuckGo Instant Answer API (fast structured knowledge)
        runCatching { queryDuckDuckGoInstant(cleanQuery) }.getOrNull()?.let { (ans, ddgHits) ->
            if (ans.isNotBlank()) directAnswer = ans
            hits.addAll(ddgHits)
        }

        // 2. Wikipedia OpenSearch / Extract (uz + en fallback)
        if (hits.size < 4) {
            runCatching { queryWikipedia("uz", cleanQuery) }.getOrNull()?.let { hits.addAll(it) }
        }
        if (hits.size < 4) {
            runCatching { queryWikipedia("en", cleanQuery) }.getOrNull()?.let { hits.addAll(it) }
        }

        // 3. DuckDuckGo HTML lite search for fresh general web snippets
        if (hits.size < 3) {
            runCatching { queryDuckDuckGoHtml(cleanQuery) }.getOrNull()?.let { hits.addAll(it) }
        }

        val deduped = hits.distinctBy { it.url.ifBlank { it.title } }.take(6)
        WebSearchOutcome(
            providerUsed = "Keyless Web (DDG + Wiki)",
            directAnswer = directAnswer,
            hits = deduped
        )
    }

    suspend fun fetchReadablePage(url: String): Pair<String, String> = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            throw IllegalArgumentException("Faqat http:// yoki https:// havolalarni o'qish mumkin.")
        }
        val req = Request.Builder()
            .url(cleanUrl)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) CoreX/1.0")
            .get()
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Sahifani yuklab bo'lmadi (HTTP ${resp.code}).")
            }
            val raw = resp.body?.string().orEmpty().take(250_000)
            val titleMatch = Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE).find(raw)
            val title = titleMatch?.groupValues?.getOrNull(1)?.let(::stripHtmlTags)?.trim().orEmpty()
            val cleanedText = raw
                .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("<noscript[\\s\\S]*?</noscript>", RegexOption.IGNORE_CASE), " ")
                .let(::stripHtmlTags)
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(12_000)
            title.ifBlank { cleanUrl } to cleanedText
        }
    }

    private fun searchTavily(query: String, apiKey: String): WebSearchOutcome {
        val payload = JSONObject().apply {
            put("api_key", apiKey.trim())
            put("query", query)
            put("search_depth", "basic")
            put("include_answer", true)
            put("max_results", 5)
        }
        val req = Request.Builder()
            .url("https://api.tavily.com/search")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Tavily xatosi: HTTP ${resp.code}")
            }
            val root = JSONObject(body)
            val answer = root.optString("answer", "")
            val results = root.optJSONArray("results") ?: JSONArray()
            val hits = mutableListOf<WebSearchHit>()
            for (i in 0 until results.length()) {
                val item = results.getJSONObject(i)
                hits.add(
                    WebSearchHit(
                        title = item.optString("title", "Natija"),
                        url = item.optString("url", ""),
                        snippet = item.optString("content", "").take(450)
                    )
                )
            }
            return WebSearchOutcome("Tavily Search", answer, hits)
        }
    }

    private fun queryDuckDuckGoInstant(query: String): Pair<String, List<WebSearchHit>> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val req = Request.Builder()
            .url("https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1")
            .header("User-Agent", "CoreX/1.0")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return "" to emptyList()
            val root = JSONObject(resp.body?.string().orEmpty())
            val abstract = root.optString("AbstractText", "")
            val abstractUrl = root.optString("AbstractURL", "")
            val heading = root.optString("Heading", query)
            val hits = mutableListOf<WebSearchHit>()
            if (abstract.isNotBlank()) {
                hits.add(WebSearchHit(title = heading, url = abstractUrl, snippet = abstract))
            }
            val related = root.optJSONArray("RelatedTopics") ?: JSONArray()
            for (i in 0 until related.length().coerceAtMost(5)) {
                val obj = related.optJSONObject(i) ?: continue
                val text = obj.optString("Text", "")
                val firstUrl = obj.optString("FirstURL", "")
                if (text.isNotBlank() && firstUrl.isNotBlank()) {
                    hits.add(WebSearchHit(title = text.take(64), url = firstUrl, snippet = text))
                }
            }
            return abstract to hits
        }
    }

    private fun queryWikipedia(lang: String, query: String): List<WebSearchHit> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://$lang.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&srlimit=3&utf8=1&format=json"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "CoreX/1.0")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val root = JSONObject(resp.body?.string().orEmpty())
            val searchArr = root.optJSONObject("query")?.optJSONArray("search") ?: return emptyList()
            val hits = mutableListOf<WebSearchHit>()
            for (i in 0 until searchArr.length()) {
                val obj = searchArr.getJSONObject(i)
                val title = obj.optString("title", "")
                val snippet = stripHtmlTags(obj.optString("snippet", ""))
                val pageUrl = "https://$lang.wikipedia.org/wiki/${URLEncoder.encode(title.replace(" ", "_"), "UTF-8")}"
                if (title.isNotBlank()) {
                    hits.add(WebSearchHit(title = "$title (Wikipedia)", url = pageUrl, snippet = snippet))
                }
            }
            return hits
        }
    }

    private fun queryDuckDuckGoHtml(query: String): List<WebSearchHit> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val req = Request.Builder()
            .url("https://html.duckduckgo.com/html/?q=$encoded")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) CoreX/1.0")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val html = resp.body?.string().orEmpty().take(150_000)
            val linkRegex = Regex(
                "<a[^>]*class=\"result__a\"[^>]*href=\"([^\"]+)\"[^>]*>([\\s\\S]*?)</a>",
                RegexOption.IGNORE_CASE
            )
            val snippetRegex = Regex(
                "<a[^>]*class=\"result__snippet\"[^>]*>([\\s\\S]*?)</a>",
                RegexOption.IGNORE_CASE
            )
            val links = linkRegex.findAll(html).toList()
            val snippets = snippetRegex.findAll(html).toList()
            return links.take(5).mapIndexed { index, match ->
                val rawHref = match.groupValues[1]
                val cleanTitle = stripHtmlTags(match.groupValues[2]).trim()
                val cleanSnippet = snippets.getOrNull(index)?.groupValues?.getOrNull(1)
                    ?.let(::stripHtmlTags)?.trim().orEmpty()
                WebSearchHit(
                    title = cleanTitle.ifBlank { "Veb natija" },
                    url = rawHref,
                    snippet = cleanSnippet
                )
            }
        }
    }

    private fun stripHtmlTags(raw: String): String {
        return raw
            .replace(Regex("<[^>]+>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}

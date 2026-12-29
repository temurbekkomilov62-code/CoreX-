package com.example.mcp

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class McpServerConfig(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val url: String,
    val apiKey: String = "",
    val approved: Boolean = false
)

data class McpToolSpec(
    val name: String,
    val description: String,
    val inputSchemaJson: String = "{}"
)

data class McpListResult(
    val success: Boolean,
    val serverName: String = "",
    val tools: List<McpToolSpec> = emptyList(),
    val message: String = ""
)

data class McpCallResult(
    val success: Boolean,
    val outputText: String = "",
    val isError: Boolean = false,
    val message: String = ""
)

/**
 * Pure-Kotlin Streamable HTTP client implementing the Model Context Protocol (MCP) JSON-RPC 2.0
 * specification (ported from OpenJarvis `tools/mcp` for Android).
 */
object McpClient {

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val rpcCounter = AtomicInteger(1)

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    suspend fun listTools(server: McpServerConfig): McpListResult = withContext(Dispatchers.IO) {
        val cleanUrl = server.url.trim()
        if (!cleanUrl.startsWith("https://", ignoreCase = true) &&
            !cleanUrl.startsWith("http://", ignoreCase = true)
        ) {
            return@withContext McpListResult(
                success = false,
                serverName = server.name,
                message = "MCP URL http:// yoki https:// bilan boshlanishi kerak."
            )
        }

        try {
            // 1. Initialize handshake (best effort for stateless servers)
            val initParams = JSONObject().apply {
                put("protocolVersion", "2024-11-05")
                put("capabilities", JSONObject())
                put("clientInfo", JSONObject().apply {
                    put("name", "CoreX-Android")
                    put("version", "2.0")
                })
            }
            val (_, sessionId) = sendJsonRpc(cleanUrl, server.apiKey, "initialize", initParams, null)

            // 2. Discover tools
            val (listResp, _) = sendJsonRpc(cleanUrl, server.apiKey, "tools/list", JSONObject(), sessionId)
            val rpcError = listResp.optJSONObject("error")
            if (rpcError != null) {
                return@withContext McpListResult(
                    success = false,
                    serverName = server.name,
                    message = "MCP xatosi: ${rpcError.optString("message", "tools/list bajarilmadi")}"
                )
            }

            val toolsArr = listResp.optJSONObject("result")?.optJSONArray("tools") ?: JSONArray()
            val tools = buildList {
                for (i in 0 until toolsArr.length()) {
                    val obj = toolsArr.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    if (name.isBlank()) continue
                    add(
                        McpToolSpec(
                            name = name,
                            description = obj.optString("description", "").take(240),
                            inputSchemaJson = obj.optJSONObject("inputSchema")?.toString() ?: "{}"
                        )
                    )
                }
            }

            McpListResult(
                success = true,
                serverName = server.name,
                tools = tools,
                message = "${server.name}: ${tools.size} ta MCP vosita topildi"
            )
        } catch (e: Exception) {
            McpListResult(
                success = false,
                serverName = server.name,
                message = "MCP ulanish xatosi (${server.name}): ${e.localizedMessage ?: "ulanib bo'lmadi"}"
            )
        }
    }

    suspend fun callTool(
        server: McpServerConfig,
        toolName: String,
        argumentsJson: String
    ): McpCallResult = withContext(Dispatchers.IO) {
        val cleanUrl = server.url.trim()
        if (!cleanUrl.startsWith("https://", ignoreCase = true) &&
            !cleanUrl.startsWith("http://", ignoreCase = true)
        ) {
            return@withContext McpCallResult(
                success = false,
                isError = true,
                message = "MCP URL noto'g'ri."
            )
        }

        try {
            val argsObj = if (argumentsJson.isBlank()) {
                JSONObject()
            } else {
                JSONObject(argumentsJson)
            }

            val initParams = JSONObject().apply {
                put("protocolVersion", "2024-11-05")
                put("capabilities", JSONObject())
                put("clientInfo", JSONObject().apply {
                    put("name", "CoreX-Android")
                    put("version", "2.0")
                })
            }
            val (_, sessionId) = sendJsonRpc(cleanUrl, server.apiKey, "initialize", initParams, null)

            val callParams = JSONObject().apply {
                put("name", toolName.trim())
                put("arguments", argsObj)
            }
            val (resp, _) = sendJsonRpc(cleanUrl, server.apiKey, "tools/call", callParams, sessionId)
            val rpcError = resp.optJSONObject("error")
            if (rpcError != null) {
                val errMsg = rpcError.optString("message", "tools/call xatosi")
                return@withContext McpCallResult(
                    success = false,
                    isError = true,
                    outputText = errMsg,
                    message = "MCP '$toolName' xatosi: $errMsg"
                )
            }

            val resultObj = resp.optJSONObject("result") ?: JSONObject()
            val isError = resultObj.optBoolean("isError", false)
            val contentArr = resultObj.optJSONArray("content")
            val textOut = buildString {
                if (contentArr != null && contentArr.length() > 0) {
                    for (i in 0 until contentArr.length()) {
                        val item = contentArr.optJSONObject(i) ?: continue
                        val type = item.optString("type", "text")
                        if (type == "text") {
                            if (isNotEmpty()) append("\n")
                            append(item.optString("text"))
                        } else {
                            if (isNotEmpty()) append("\n")
                            append("[$type] ${item.optString("data").take(200)}")
                        }
                    }
                } else {
                    append(resultObj.toString())
                }
            }.take(6000)

            McpCallResult(
                success = !isError,
                isError = isError,
                outputText = textOut,
                message = if (isError) "MCP '$toolName' xato qaytardi" else "MCP '$toolName' bajarildi"
            )
        } catch (e: Exception) {
            McpCallResult(
                success = false,
                isError = true,
                message = "MCP chaqiruv xatosi: ${e.localizedMessage ?: "bajarilmadi"}"
            )
        }
    }

    private fun sendJsonRpc(
        url: String,
        apiKey: String,
        method: String,
        params: JSONObject,
        sessionId: String?
    ): Pair<JSONObject, String?> {
        val payload = JSONObject().apply {
            put("jsonrpc", "2.0")
            put("id", rpcCounter.getAndIncrement())
            put("method", method)
            put("params", params)
        }.toString()

        val reqBuilder = Request.Builder()
            .url(url)
            .addHeader("Accept", "application/json, text/event-stream")
            .addHeader("Content-Type", "application/json")
            .post(payload.toRequestBody(jsonMedia))

        if (apiKey.isNotBlank()) {
            reqBuilder.addHeader("Authorization", "Bearer ${apiKey.trim()}")
        }
        if (!sessionId.isNullOrBlank()) {
            reqBuilder.addHeader("Mcp-Session-Id", sessionId)
        }

        client.newCall(reqBuilder.build()).execute().use { response ->
            val newSessionId = response.header("Mcp-Session-Id") ?: sessionId
            val rawBody = response.body?.string().orEmpty().trim()
            if (!response.isSuccessful && rawBody.isBlank()) {
                return JSONObject().apply {
                    put("error", JSONObject().put("message", "HTTP ${response.code}"))
                } to newSessionId
            }

            val parsedJson = extractJsonFromBody(rawBody)
            return parsedJson to newSessionId
        }
    }

    private fun extractJsonFromBody(body: String): JSONObject {
        if (body.isBlank()) return JSONObject()
        if (body.startsWith("{")) {
            return runCatching { JSONObject(body) }.getOrDefault(JSONObject())
        }
        // Handle Server-Sent Events (text/event-stream) returned by Streamable HTTP MCP servers
        val dataLines = body.lines()
            .filter { it.startsWith("data:") }
            .map { it.removePrefix("data:").trim() }
            .filter { it.startsWith("{") }
        val lastData = dataLines.lastOrNull()
        return if (lastData != null) {
            runCatching { JSONObject(lastData) }.getOrDefault(JSONObject())
        } else {
            JSONObject().put("raw", body.take(1000))
        }
    }
}

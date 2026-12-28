package com.itachi.android.ai

import com.itachi.android.core.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AiProvider(
    val id: String,
    val name: String,
    val baseUrl: String,
    val keyPage: String,
    val costHint: String
) {
    val secretName: String get() = if (id == "gemini") "gemini" else "ai.$id"

    companion object {
        val all = listOf(
            AiProvider(
                id = "gemini",
                name = "Google Gemini",
                baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
                keyPage = "https://aistudio.google.com/apikey",
                costHint = "Has a free tier and enables Gemini Live natural voice."
            ),
            AiProvider(
                id = "openai",
                name = "OpenAI (ChatGPT)",
                baseUrl = "https://api.openai.com/v1",
                keyPage = "https://platform.openai.com/api-keys",
                costHint = "Paid by use on your OpenAI account."
            ),
            AiProvider(
                id = "anthropic",
                name = "Anthropic (Claude)",
                baseUrl = "https://api.anthropic.com/v1",
                keyPage = "https://platform.claude.com/settings/keys",
                costHint = "Paid by use on your Anthropic account."
            ),
            AiProvider(
                id = "openrouter",
                name = "OpenRouter",
                baseUrl = "https://openrouter.ai/api/v1",
                keyPage = "https://openrouter.ai/settings/keys",
                costHint = "One key for many models. ':free' models cost nothing."
            ),
            AiProvider(
                id = "groq",
                name = "Groq",
                baseUrl = "https://api.groq.com/openai/v1",
                keyPage = "https://console.groq.com/keys",
                costHint = "Ultra-fast inference with a free tier."
            ),
            AiProvider(
                id = "custom",
                name = "Custom Server (Ollama / LM Studio)",
                baseUrl = "",
                keyPage = "",
                costHint = "Any OpenAI-compatible URL on your LAN or server."
            )
        )

        fun of(id: String?): AiProvider = all.firstOrNull { it.id == id } ?: all[0]
    }
}

data class ToolCall(val id: String, val name: String, val argsJson: String)

data class ChatResponse(
    val text: String,
    val toolCalls: List<ToolCall> = emptyList(),
    val promptTokens: Long = 0,
    val completionTokens: Long = 0
)

/**
 * Multi-provider OpenAI-compatible AI client matching ITACHI's Cloud.cs.
 * Supports tool calling, key validation, model discovery, and clean error messages.
 */
class CloudAi(private val settings: SettingsStore) {

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val refusedOptions = mutableSetOf<String>()

    val chosen: AiProvider
        get() = AiProvider.of(settings.get("cloud.provider", "gemini"))

    fun baseUrl(p: AiProvider): String {
        val raw = if (p.id == "custom") settings.get("cloud.url", "") else p.baseUrl
        return raw.trim().trimEnd('/')
    }

    fun model(p: AiProvider): String {
        val saved = settings.get("cloud.model.${p.id}", "")
        if (saved.isNotBlank()) return saved
        return when (p.id) {
            "gemini" -> "gemini-2.0-flash"
            "openai" -> "gpt-4o-mini"
            "anthropic" -> "claude-3-5-sonnet-latest"
            "groq" -> "llama-3.3-70b-versatile"
            "openrouter" -> "google/gemini-2.0-flash-exp:free"
            else -> ""
        }
    }

    fun isReady(p: AiProvider = chosen): Boolean {
        val url = baseUrl(p)
        if (url.isBlank()) return false
        if (p.id != "custom" && !settings.hasSecret(p.secretName)) return false
        return model(p).isNotBlank()
    }

    val available: Boolean
        get() = settings.flag("mind.cloud", default = true) && isReady() &&
            settings.requestsToday() < settings.number("cloud.day", 200)

    private fun buildRequest(p: AiProvider, method: String, path: String, body: String? = null): Request {
        val root = baseUrl(p)
        require(root.startsWith("https://") || root.startsWith("http://192.168.") || root.startsWith("http://10.") || root.startsWith("http://127.0.0.1") || root.startsWith("http://localhost")) {
            "Server URL must start with https:// (or be a local LAN address)."
        }
        val b = Request.Builder().url(root + path)
        val key = settings.getSecret(p.secretName)
        if (!key.isNullOrBlank()) {
            if (p.id == "anthropic" && method == "GET") {
                b.addHeader("x-api-key", key)
                b.addHeader("anthropic-version", "2023-06-01")
            } else {
                b.addHeader("Authorization", "Bearer $key")
            }
        }
        if (method == "POST") {
            b.post((body ?: "{}").toRequestBody(jsonMedia))
        } else {
            b.get()
        }
        return b.build()
    }

    private fun explain(p: AiProvider, code: Int, rawBody: String): String {
        val msg = runCatching {
            val jo = JSONObject(rawBody)
            val err = jo.opt("error")
            when (err) {
                is JSONObject -> err.optString("message")
                is String -> err
                else -> ""
            }
        }.getOrDefault("").replace(Regex("\\b(sk|gsk|AIza)[\\w\\-*.]{4,}"), "…").take(150)

        return when {
            code == 401 || code == 403 || (code == 400 && msg.contains("API key", ignoreCase = true)) ->
                "${p.name} refused the API key. Check that you copied it completely."
            code == 402 -> "${p.name} says there is no credit left on your account."
            code == 404 -> "${p.name} doesn't know that model. Pick another one in Settings."
            code == 429 -> "${p.name} rate limit reached. Try again shortly. $msg".trim()
            code >= 500 -> "${p.name} is having a temporary server issue ($code)."
            else -> "${p.name} returned HTTP $code. $msg".trim()
        }
    }

    suspend fun chat(
        messages: JSONArray,
        tools: JSONArray? = null,
        deep: Boolean = false,
        maxTokens: Int = 900,
        provider: AiProvider = chosen
    ): ChatResponse = withContext(Dispatchers.IO) {
        val mdl = model(provider)
        require(mdl.isNotBlank()) { "No model selected for ${provider.name}." }

        var attempt = 0
        while (true) {
            val keyPrefix = "${provider.id}/$mdl/"
            val body = JSONObject().apply {
                put("model", mdl)
                put("messages", messages)
                if (provider.id == "openai" || "${keyPrefix}max_tokens" in refusedOptions) {
                    put("max_completion_tokens", maxTokens + if (deep) 1600 else 400)
                } else {
                    put("max_tokens", maxTokens + if (deep) 1600 else 400)
                }
                if (provider.id != "anthropic" && "${keyPrefix}reasoning_effort" !in refusedOptions && deep) {
                    put("reasoning_effort", "high")
                }
                if (tools != null && tools.length() > 0) {
                    put("tools", tools)
                }
            }

            val req = buildRequest(provider, "POST", "/chat/completions", body.toString())
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val root = JSONObject(raw)
                    val choices = root.optJSONArray("choices")
                        ?: throw IllegalStateException("${provider.name} sent no answer.")
                    if (choices.length() == 0) throw IllegalStateException("${provider.name} sent an empty answer.")
                    val msgObj = choices.getJSONObject(0).getJSONObject("message")
                    val text = if (msgObj.isNull("content")) "" else msgObj.optString("content", "")
                    val tcList = mutableListOf<ToolCall>()
                    val tcArr = msgObj.optJSONArray("tool_calls")
                    if (tcArr != null) {
                        for (i in 0 until tcArr.length()) {
                            val tc = tcArr.getJSONObject(i)
                            val fn = tc.getJSONObject("function")
                            tcList.add(
                                ToolCall(
                                    id = tc.optString("id", "call_$i"),
                                    name = fn.getString("name"),
                                    argsJson = fn.optString("arguments", "{}")
                                )
                            )
                        }
                    }
                    val usage = root.optJSONObject("usage")
                    val pTok = usage?.optLong("prompt_tokens", 0L) ?: 0L
                    val cTok = usage?.optLong("completion_tokens", 0L) ?: 0L
                    settings.addUsage(provider.id, pTok, cTok)
                    return@withContext ChatResponse(text, tcList, pTok, cTok)
                }

                // Graceful retry if provider rejects optional fields
                if ((resp.code == 400 || resp.code == 422) && attempt < 3) {
                    val culprit = listOf("reasoning_effort", "max_tokens")
                        .firstOrNull { body.has(it) && raw.contains(it, ignoreCase = true) }
                    if (culprit != null) {
                        refusedOptions.add(keyPrefix + culprit)
                        attempt++
                        continue
                    }
                }
                throw IllegalStateException(explain(provider, resp.code, raw))
            }
        }
        throw IllegalStateException("Unexpected error contacting ${provider.name}.")
    }

    suspend fun fetchModels(providerId: String): Pair<List<String>, String?> = withContext(Dispatchers.IO) {
        val p = AiProvider.of(providerId)
        if (p.id != "custom" && !settings.hasSecret(p.secretName)) {
            throw IllegalStateException("Add an API key for ${p.name} first.")
        }
        val path = if (p.id == "anthropic") "/models?limit=100" else "/models"
        val req = buildRequest(p, "GET", path)
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException(explain(p, resp.code, raw))
            val data = JSONObject(raw).optJSONArray("data")
                ?: throw IllegalStateException("${p.name} returned an unexpected model list.")
            val ids = mutableListOf<String>()
            val exclude = Regex("embed|whisper|tts|audio|image|imagen|veo|dall-e|moderation|realtime|transcri", RegexOption.IGNORE_CASE)
            for (i in 0 until data.length()) {
                val id = data.getJSONObject(i).optString("id").removePrefix("models/")
                if (id.isNotBlank() && (p.id == "custom" || !exclude.containsMatchIn(id))) {
                    ids.add(id)
                }
            }
            val unique = ids.distinct()
            val best = when (p.id) {
                "gemini" -> unique.firstOrNull { it.contains("gemini-2.0-flash") }
                    ?: unique.firstOrNull { it.contains("flash") }
                "openai" -> unique.firstOrNull { it.contains("gpt-4o-mini") }
                    ?: unique.firstOrNull { it.contains("gpt-4") }
                "anthropic" -> unique.firstOrNull { it.contains("sonnet") }
                "openrouter" -> unique.firstOrNull { it.endsWith(":free") }
                "groq" -> unique.firstOrNull { it.contains("llama-3.3-70b") }
                    ?: unique.firstOrNull { it.contains("70b") }
                else -> unique.firstOrNull()
            } ?: unique.firstOrNull()
            unique to best
        }
    }
}

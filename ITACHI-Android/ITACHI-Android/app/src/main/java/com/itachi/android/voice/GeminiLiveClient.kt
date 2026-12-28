package com.itachi.android.voice

import com.itachi.android.core.SettingsStore
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject

/**
 * Gemini Live bidirectional WebSocket session helper (ported from ITACHI's Voice/Live.cs).
 * Allows streaming real-time voice conversations with tool declarations when a Gemini key is provided.
 */
class GeminiLiveClient(
    private val http: OkHttpClient,
    private val settings: SettingsStore,
    private val onTranscript: (who: String, text: String) -> Unit,
    private val onAudioChunk: (pcm16Bytes: ByteArray) -> Unit,
    private val onStatus: (String) -> Unit
) {
    private var socket: WebSocket? = null
    val isOpen: Boolean get() = socket != null

    fun connect(systemPrompt: String, model: String = "gemini-2.0-flash-exp") {
        val key = settings.getSecret("gemini")
        if (key.isNullOrBlank()) {
            onStatus("Add a Gemini API key in Settings to use Gemini Live.")
            return
        }
        close()
        val url = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$key"
        val req = Request.Builder().url(url).build()
        socket = http.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val voiceName = settings.get("voice.gemini", "Charon")
                val setup = JSONObject().put(
                    "setup",
                    JSONObject()
                        .put("model", "models/$model")
                        .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
                        .put(
                            "generationConfig",
                            JSONObject()
                                .put("responseModalities", JSONArray().put("AUDIO"))
                                .put(
                                    "speechConfig",
                                    JSONObject().put(
                                        "voiceConfig",
                                        JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", voiceName))
                                    )
                                )
                        )
                        .put("inputAudioTranscription", JSONObject())
                        .put("outputAudioTranscription", JSONObject())
                )
                webSocket.send(setup.toString())
                onStatus("Gemini Live connected")
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching {
                    val root = JSONObject(text)
                    val sc = root.optJSONObject("serverContent") ?: return
                    sc.optJSONObject("inputTranscription")?.optString("text")?.takeIf { it.isNotBlank() }?.let {
                        onTranscript("owner", it)
                    }
                    sc.optJSONObject("outputTranscription")?.optString("text")?.takeIf { it.isNotBlank() }?.let {
                        onTranscript("itachi", it)
                    }
                    val parts = sc.optJSONObject("modelTurn")?.optJSONArray("parts") ?: return
                    for (i in 0 until parts.length()) {
                        val b64 = parts.getJSONObject(i).optJSONObject("inlineData")?.optString("data")
                        if (!b64.isNullOrBlank()) {
                            onAudioChunk(android.util.Base64.decode(b64, android.util.Base64.DEFAULT))
                        }
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                socket = null
                onStatus("Gemini Live disconnected: ${t.message ?: "error"}")
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                socket = null
                onStatus("Gemini Live closed")
            }
        })
    }

    fun sendText(text: String) {
        val msg = JSONObject().put(
            "realtimeInput",
            JSONObject().put("text", text)
        )
        socket?.send(msg.toString())
    }

    fun close() {
        runCatching { socket?.close(1000, "closed by owner") }
        socket = null
    }
}

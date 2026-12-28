package com.itachi.android.ai

import com.itachi.android.core.ResearchCard
import com.itachi.android.core.ResearchFinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class FeedItem(val kind: String, val title: String, val source: String, val url: String, val text: String = "")

/**
 * Live public research engine mirroring ITACHI's Research.cs.
 * Pulls Wikipedia, Google News RSS, Hacker News, arXiv, GitHub, and Open-Meteo weather with no extra keys!
 */
class ResearchEngine(private val ai: CloudAi) {

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    private fun getText(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "ITACHI-Android/0.9")
            .get()
            .build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IllegalStateException("HTTP ${r.code}")
            return r.body?.string().orEmpty().take(300_000)
        }
    }

    suspend fun wikipedia(topic: String): FeedItem? = withContext(Dispatchers.IO) {
        runCatching {
            val raw = getText("https://en.wikipedia.org/api/rest_v1/page/summary/${enc(topic.trim().replace(" ", "_"))}")
            val jo = JSONObject(raw)
            val title = jo.optString("title")
            val extract = jo.optString("extract")
            val url = jo.optJSONObject("content_urls")?.optJSONObject("desktop")?.optString("page") ?: ""
            if (extract.isBlank()) null else FeedItem("encyclopedia", title, "Wikipedia", url, extract)
        }.getOrNull()
    }

    suspend fun hackerNews(query: String): List<FeedItem> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = getText("https://hn.algolia.com/api/v1/search?query=${enc(query)}&tags=story&hitsPerPage=6")
            val hits = JSONObject(raw).optJSONArray("hits") ?: return@runCatching emptyList()
            val list = mutableListOf<FeedItem>()
            for (i in 0 until hits.length()) {
                val h = hits.getJSONObject(i)
                val title = h.optString("title")
                val pts = h.optInt("points", 0)
                val url = h.optString("url").ifBlank { "https://news.ycombinator.com/item?id=${h.optString("objectID")}" }
                if (title.isNotBlank()) list.add(FeedItem("community", "$title ($pts pts)", "Hacker News", url, title))
            }
            list
        }.getOrDefault(emptyList())
    }

    suspend fun githubRepos(query: String): List<FeedItem> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = getText("https://api.github.com/search/repositories?q=${enc(query)}&sort=stars&order=desc&per_page=5")
            val items = JSONObject(raw).optJSONArray("items") ?: return@runCatching emptyList()
            val list = mutableListOf<FeedItem>()
            for (i in 0 until items.length()) {
                val r = items.getJSONObject(i)
                val name = r.optString("full_name")
                val stars = r.optLong("stargazers_count", 0)
                val desc = r.optString("description", "")
                val url = r.optString("html_url")
                list.add(FeedItem("repository", "$name ($stars stars)", "GitHub", url, desc))
            }
            list
        }.getOrDefault(emptyList())
    }

    suspend fun newsHeadlines(query: String): List<FeedItem> = withContext(Dispatchers.IO) {
        runCatching {
            val xml = getText("https://news.google.com/rss/search?q=${enc("$query when:30d")}&hl=en-IN&gl=IN&ceid=IN:en")
            val titleRx = Regex("<item>.*?<title>(?:<!\\[CDATA\\[)?(.*?)(?:\\]\\]>)?\\s*</title>.*?<link>(.*?)</link>", RegexOption.DOT_MATCHES_ALL)
            titleRx.findAll(xml).take(6).map { m ->
                val title = m.groupValues[1].replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").trim()
                val link = m.groupValues[2].trim()
                FeedItem("headline", title, "Google News", link, title)
            }.toList()
        }.getOrDefault(emptyList())
    }

    suspend fun weather(city: String): String = withContext(Dispatchers.IO) {
        runCatching {
            val geoRaw = getText("https://geocoding-api.open-meteo.com/v1/search?name=${enc(city)}&count=1&language=en&format=json")
            val results = JSONObject(geoRaw).optJSONArray("results")
                ?: return@runCatching "Could not find weather location \"$city\"."
            if (results.length() == 0) return@runCatching "Could not find weather location \"$city\"."
            val loc = results.getJSONObject(0)
            val lat = loc.getDouble("latitude")
            val lon = loc.getDouble("longitude")
            val name = loc.optString("name", city)
            val wRaw = getText("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,weather_code&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=3")
            val cur = JSONObject(wRaw).getJSONObject("current")
            val temp = cur.optDouble("temperature_2m")
            val hum = cur.optInt("relative_humidity_2m")
            val daily = JSONObject(wRaw).getJSONObject("daily")
            val max0 = daily.getJSONArray("temperature_2m_max").optDouble(0)
            val min0 = daily.getJSONArray("temperature_2m_min").optDouble(0)
            val rain0 = daily.getJSONArray("precipitation_probability_max").optInt(0)
            "$name: ${temp.toInt()}°C now, humidity $hum%. Today: ${min0.toInt()}°–${max0.toInt()}°C, $rain0% rain chance."
        }.getOrElse { "Weather service unreachable right now." }
    }

    suspend fun research(query: String, lang: String, onStep: (String) -> Unit): ResearchCard {
        onStep("Gathering sources")
        val wiki = wikipedia(query)
        val news = newsHeadlines(query)
        val hn = hackerNews(query)
        val repos = githubRepos(query)

        val sources = mutableListOf<FeedItem>()
        if (wiki != null) sources.add(wiki)
        sources.addAll(news.take(4))
        sources.addAll(hn.take(3))
        sources.addAll(repos.take(3))

        if (sources.isEmpty()) {
            return ResearchCard(
                title = query.take(60),
                answer = "I couldn't reach public sources right now. Check your internet connection.",
                findings = emptyList(),
                unknown = "No sources available.",
                sourceCount = 0,
                rejectedCount = 0
            )
        }

        if (!ai.available) {
            val simpleFindings = sources.take(4).map {
                ResearchFinding(it.title, listOf(it.source), verified = true)
            }
            return ResearchCard(
                title = query.take(60),
                answer = wiki?.text?.take(260) ?: "Gathered ${sources.size} public sources. Add an AI key in Settings for synthesized analysis.",
                findings = simpleFindings,
                unknown = "AI synthesis unavailable (no API key configured).",
                sourceCount = sources.size,
                rejectedCount = 0
            )
        }

        onStep("Analysing ${sources.size} sources")
        val book = sources.mapIndexed { idx, s ->
            "[${idx + 1}] (${s.kind} · ${s.source}) ${s.title}\n${s.text.take(600)}"
        }.joinToString("\n\n")

        val langInstruction = when (lang) {
            "bn" -> "Bengali (বাংলা)"
            "hi" -> "Hindi (Devanagari)"
            "hinglish" -> "natural Hinglish (Latin letters)"
            else -> "English"
        }

        val prompt = """
            You are ITACHI's research analyst. Use ONLY the numbered sources below.
            Return ONLY valid JSON with this exact shape:
            {
              "title": "short heading",
              "answer": "2-3 concise sentences in $langInstruction",
              "findings": [
                {"claim": "specific verified statement", "sources": ["Source name"]}
              ],
              "unknown": "most important open question"
            }
            Sources:
            $book
        """.trimIndent()

        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", "Respond ONLY with valid JSON. No markdown code fences."))
            put(JSONObject().put("role", "user").put("content", prompt))
        }

        val resp = runCatching { ai.chat(messages, deep = true, maxTokens = 900) }.getOrNull()
        val jsonStr = resp?.text?.trim()
            ?.removePrefix("```json")?.removePrefix("```")?.removeSuffix("```")?.trim()
            .orEmpty()

        return runCatching {
            val jo = JSONObject(jsonStr)
            val fArr = jo.optJSONArray("findings") ?: JSONArray()
            val findings = mutableListOf<ResearchFinding>()
            for (i in 0 until fArr.length()) {
                val f = fArr.getJSONObject(i)
                val sArr = f.optJSONArray("sources") ?: JSONArray()
                val sList = (0 until sArr.length()).map { sArr.getString(it) }
                findings.add(ResearchFinding(f.optString("claim"), sList, verified = sList.isNotEmpty()))
            }
            ResearchCard(
                title = jo.optString("title", query.take(60)),
                answer = jo.optString("answer", "Research complete."),
                findings = findings.take(5),
                unknown = jo.optString("unknown", "None noted."),
                sourceCount = sources.size,
                rejectedCount = 0
            )
        }.getOrElse {
            ResearchCard(
                title = query.take(60),
                answer = wiki?.text?.take(260) ?: "Read ${sources.size} sources for \"$query\".",
                findings = sources.take(4).map { ResearchFinding(it.title, listOf(it.source), true) },
                unknown = "Could not structure AI verification output.",
                sourceCount = sources.size,
                rejectedCount = 0
            )
        }
    }
}

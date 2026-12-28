package com.itachi.android.core

import java.util.Calendar

data class IntentMatch(
    val name: String,
    val lang: String,
    val slots: Map<String, String> = emptyMap()
) {
    operator fun get(key: String): String? = slots[key]
}

data class ParsedTime(val atMillis: Long?, val cleanText: String, val hasTime: Boolean)

/**
 * Deterministic fast-path Intent Router.
 * Handles everyday commands in <1ms without AI network calls in English, Bengali (বাংলা), Hindi (हिंदी) & Hinglish!
 */
object IntentRouter {

    private val wakeRx = Regex(
        "^\\s*(hey|ok|okay|hi|arre|sun|suno|হেই|ওকে|শোনো|अरे|सुनो)?[ ,]*(jarvis|itachi|itaachi|ইতাচি|ইটাচি|হিটাচি|জারভিস|জারবিস|जार्विस|इताची|इटाची)[ ,.!:।]*",
        RegexOption.IGNORE_CASE
    )

    private val hinglishWords = setOf(
        "hai", "karo", "kar", "kya", "mujhe", "mera", "meri", "kholo", "khol",
        "aaj", "kal", "batao", "nahi", "haan", "aur", "mein", "yaad", "kaun",
        "kahan", "kitna", "raha", "gaya", "gayi", "abhi", "tum", "bhai", "dikhao",
        "band", "ruko", "bas", "chup", "baje", "chalu"
    )

    fun language(text: String): String {
        if (text.any { it in '\u0980'..'\u09FF' }) return "bn" // Bengali
        if (text.any { it in '\u0900'..'\u097F' }) return "hi" // Hindi Devanagari
        val words = text.lowercase().split(Regex("[\\s,.?!]+")).filter { it.isNotEmpty() }
        val hCount = words.count { it in hinglishWords }
        if (hCount >= if (words.size <= 4) 1 else 2) return "hinglish"
        return "en"
    }

    fun stripWake(text: String): String = wakeRx.replace(text, "").trim()

    fun parseWhen(raw: String, now: Long = System.currentTimeMillis()): ParsedTime {
        var rest = raw
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        var hasDay = false
        var hasTime = false

        // Relative minutes / hours
        val relRx = Regex("(?i)\\b(?:in\\s+|after\\s+)?(\\d+)\\s*(minutes?|mins?|min|hours?|hrs?|hr|days?|দিন|মিনিট|ঘণ্টা|ঘন্টা|मिनट|घंटे|दिन)\\b")
        relRx.find(rest)?.let { m ->
            val n = m.groupValues[1].toIntOrNull() ?: 1
            val unit = m.groupValues[2].lowercase()
            when {
                unit.startsWith("min") || unit.startsWith("মিনিট") || unit.startsWith("मिन") -> {
                    cal.add(Calendar.MINUTE, n)
                    rest = rest.removeRange(m.range)
                    return ParsedTime(cal.timeInMillis, cleanGlue(rest), true)
                }
                unit.startsWith("h") || unit.startsWith("ঘ") || unit.startsWith("घ") -> {
                    cal.add(Calendar.HOUR_OF_DAY, n)
                    rest = rest.removeRange(m.range)
                    return ParsedTime(cal.timeInMillis, cleanGlue(rest), true)
                }
                unit.startsWith("d") || unit.startsWith("দিন") || unit.startsWith("द") -> {
                    cal.add(Calendar.DAY_OF_YEAR, n)
                    hasDay = true
                    rest = rest.removeRange(m.range)
                }
            }
        }

        // Day keywords
        when {
            Regex("(?i)\\b(day after tomorrow|parso|পরশু|परसों)\\b").containsMatchIn(rest) -> {
                cal.add(Calendar.DAY_OF_YEAR, 2); hasDay = true
                rest = rest.replace(Regex("(?i)\\b(day after tomorrow|parso|পরশু|परसों)\\b"), " ")
            }
            Regex("(?i)\\b(tomorrow|tmrw|kal|আগামীকাল|কাল|कल)\\b").containsMatchIn(rest) -> {
                cal.add(Calendar.DAY_OF_YEAR, 1); hasDay = true
                rest = rest.replace(Regex("(?i)\\b(tomorrow|tmrw|kal|আগামীকাল|কাল|कल)\\b"), " ")
            }
            Regex("(?i)\\b(today|tonight|aaj|আজ|आज)\\b").containsMatchIn(rest) -> {
                hasDay = true
                rest = rest.replace(Regex("(?i)\\b(today|tonight|aaj|আজ|आज)\\b"), " ")
            }
        }

        // Clock time (e.g., 5 pm, 10:30 am, 7 baje)
        val clockRx = Regex("(?i)\\b(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|baje|টা|বাজে|बजे)\\b")
        clockRx.find(rest)?.let { m ->
            var h = m.groupValues[1].toIntOrNull() ?: 9
            val min = m.groupValues[2].toIntOrNull() ?: 0
            val half = m.groupValues[3].lowercase()
            if (half == "pm" && h < 12) h += 12
            if (half == "am" && h == 12) h = 0
            if ((half == "baje" || half == "बजे" || half == "বাজে" || half == "টা") && h < 8) h += 12
            if (h in 0..23 && min in 0..59) {
                cal.set(Calendar.HOUR_OF_DAY, h)
                cal.set(Calendar.MINUTE, min)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                hasTime = true
                rest = rest.removeRange(m.range)
            }
        }

        if (!hasDay && !hasTime) return ParsedTime(null, raw.trim(), false)
        if (!hasTime) {
            cal.set(Calendar.HOUR_OF_DAY, 20)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
        } else if (!hasDay && cal.timeInMillis < now) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return ParsedTime(cal.timeInMillis, cleanGlue(rest), hasTime)
    }

    private fun cleanGlue(s: String): String {
        return s.replace(Regex("\\s{2,}"), " ")
            .replace(Regex("(?i)\\b(by|at|on|for|before|due|in|after|to|tak|ko|এ|টার|পর)\\s*$"), "")
            .replace(Regex("(?i)^(remind me to|remind me|add task|মনে করিয়ে দাও|মনে করিয়ে দাও|याद दिलाना)[ :,-]*"), "")
            .trim(' ', ',', '.', ':', '।')
    }

    fun read(rawText: String): IntentMatch? {
        val text = stripWake(rawText).trim()
        if (text.isEmpty() || text.length > 220) return null
        val lang = language(rawText)
        val low = text.lowercase().trimEnd('.', '!', '?', '।')

        // Emergency Stop & Pause
        if (Regex("^(stop|stop it|stop everything|abort|freeze|ruko|ruk jao|bas karo|থামো|বন্ধ করো|রুখো|रुको|रुक जाओ|बस)$").matches(low)) {
            return IntentMatch("stop", lang)
        }
        if (Regex("^(resume|continue|start again|phir se shuru karo|আবার শুরু করো|फिर से शुरू करो)$").matches(low)) {
            return IntentMatch("resume", lang)
        }
        if (Regex("^(undo|undo that|wapas karo|আনডু করো|আগের অবস্থায়|वापस करो)$").matches(low)) {
            return IntentMatch("undo", lang)
        }

        // Settings
        if (Regex("^(open |show )?(settings|preferences|control center|সেটিংস|সেটিংস খোলো|सेटिंग्स|सेटिंग्स खोलो)$").matches(low)) {
            return IntentMatch("settings.open", lang)
        }

        // Deep focus toggle
        if (Regex("\\b(deep focus|mangekyo|focus mode|ডিপ ফোকাস|ফোকাস মোড)\\b").containsMatchIn(low)) {
            val off = Regex("\\b(off|disable|stop|exit|বন্ধ)\\b").containsMatchIn(low)
            return IntentMatch("deep_focus", lang, mapOf("on" to if (off) "0" else "1"))
        }

        // Time / Date
        if (Regex("\\b(what time|time is it|what('s| is) the (time|date|day)|kitne baje|kya time|কয়টা বাজে|কটা বাজে|সময় কত|সময় কত|আজকের তারিখ|कितने बजे|क्या समय)\\b").containsMatchIn(low)
            || low in setOf("time", "date", "day", "সময়", "সময়", "তারিখ")) {
            return IntentMatch("time", lang)
        }

        // Agenda / Plan
        if (Regex("\\b(plan today|today's plan|what should i do|agenda|brief me|briefing|aaj ka plan|aaj kya karna|আজকের প্ল্যান|আজ কী করব|আজকের কাজ|आज का प्लान)\\b").containsMatchIn(low)) {
            return IntentMatch("agenda", lang)
        }

        // System Status / Health
        if (Regex("^(status|system status|how are you|are you there|kaise ho|কেমন আছো|সিস্টেম স্ট্যাটাস|कैसे हो)$").matches(low)) {
            return IntentMatch("status", lang)
        }

        // Help
        if (Regex("^(help|what can you do|commands|সাহায্য|তুমি কী করতে পারো|क्या कर सकते हो)$").matches(low)) {
            return IntentMatch("help", lang)
        }

        // Flashlight
        if (Regex("\\b(flashlight|torch|টর্চ|ফ্ল্যাশলাইট|टॉर्च)\\b").containsMatchIn(low)) {
            val off = Regex("\\b(off|close|disable|band|বন্ধ|বদ|बंद)\\b").containsMatchIn(low)
            return IntentMatch("flashlight", lang, mapOf("on" to if (off) "0" else "1"))
        }

        // Volume
        if (Regex("\\b(mute|unmute|volume up|volume down|louder|quieter|সাউন্ড কমাও|সাউন্ড বাড়াও|আওয়াজ কমাও|আওয়াজ বাড়াও|ভলিউম)\\b").containsMatchIn(low)) {
            val op = when {
                Regex("\\b(unmute|আনমিউট)\\b").containsMatchIn(low) -> "unmute"
                Regex("\\b(mute|মিউট)\\b").containsMatchIn(low) -> "mute"
                Regex("\\b(up|louder|increase|baড়াও|বাড়াও|বাড়াও|बढ़ाओ)\\b").containsMatchIn(low) -> "up"
                else -> "down"
            }
            return IntentMatch("volume", lang, mapOf("op" to op))
        }

        // Media playback
        if (Regex("^(pause|play|pause music|resume music|next song|previous song|skip song|গান থামাও|গান চালাও|পরের গান|আগের গান|गाना रोको)$").matches(low)) {
            val op = when {
                low.contains("next") || low.contains("skip") || low.contains("পরের") -> "next"
                low.contains("prev") || low.contains("আগের") -> "previous"
                low.contains("pause") || low.contains("থামাও") || low.contains("रोको") -> "pause"
                else -> "play"
            }
            return IntentMatch("media", lang, mapOf("op" to op))
        }

        // Add task
        Regex("(?i)^(?:add(?: a)? task|new task|todo|to-do|টাস্ক যোগ করো|কাজ যোগ করো|नया टास्क)[: ,]+(.+)$").find(text)?.let { m ->
            return IntentMatch("task.add", lang, mapOf("title" to m.groupValues[1].trim()))
        }

        // Remind me
        Regex("(?i)^(?:remind me(?: to)?|mujhe yaad dila(?:na| dena)|মনে করিয়ে দাও|মনে করিয়ে দাও|याद दिलाना)[: ,]+(.+)$").find(text)?.let { m ->
            return IntentMatch("remind", lang, mapOf("raw" to m.groupValues[1].trim()))
        }

        // New video project
        Regex("(?i)^(?:new video(?: project)?|plan video|নতুন ভিডিও)[: ,]+(.+)$").find(text)?.let { m ->
            return IntentMatch("video.new", lang, mapOf("title" to m.groupValues[1].trim()))
        }

        // Remember fact
        Regex("(?i)^(?:remember(?: that)?|note(?: that)?|yaad rakho(?: ki)?|মনে রাখো|মনে রেখো|याद रखो)[: ,]+(.+)$").find(text)?.let { m ->
            return IntentMatch("remember", lang, mapOf("fact" to m.groupValues[1].trim()))
        }

        // Recall
        Regex("(?i)^(?:what do you remember about|what do you know about|do you remember|recall|কী মনে আছে|তুমি কী জানো)\\s*(.*)$").find(text)?.let { m ->
            return IntentMatch("recall", lang, mapOf("topic" to m.groupValues[1].trim()))
        }

        // Search Google / YouTube
        Regex("(?i)^(?:search|google|look up)\\s+(?:on\\s+(youtube|google)\\s+)?(?:for\\s+)?(.+)$").find(text)?.let { m ->
            val where = m.groupValues[1].lowercase().ifEmpty { "google" }
            return IntentMatch("search", lang, mapOf("where" to where, "q" to m.groupValues[2].trim()))
        }
        Regex("(?i)^(.+?)\\s+(?:সার্চ করো|খোঁজো|খোজো|सर्च करो)$").find(text)?.let { m ->
            return IntentMatch("search", lang, mapOf("where" to "google", "q" to m.groupValues[1].trim()))
        }

        // Open URL
        Regex("(?i)^(?:open|go to|visit)\\s+((?:https?://)?[\\w-]+\\.[\\w.-]+(?:/\\S*)?)$").find(text)?.let { m ->
            return IntentMatch("url.open", lang, mapOf("url" to m.groupValues[1].trim()))
        }

        // Open app
        Regex("(?i)^(?:open|launch|start)\\s+(?:the\\s+)?([\\p{L}\\p{N} ._-]{2,36})(?:\\s+app)?$").find(text)?.let { m ->
            val target = m.groupValues[1].trim()
            if (target.lowercase() !in setOf("settings", "preferences", "deep focus")) {
                return IntentMatch("app.open", lang, mapOf("app" to target))
            }
        }
        Regex("(?i)^([\\p{L}\\p{N} ._-]{2,36})\\s+(?:kholo|khol do|খোলো|খুলে দাও|চালু করো|खोलो)$").find(text)?.let { m ->
            return IntentMatch("app.open", lang, mapOf("app" to m.groupValues[1].trim()))
        }

        return null
    }

    fun needsDepth(text: String): Boolean {
        val low = text.lowercase()
        val matches = Regex("\\b(plan|strategy|analy[sz]e|compare|research|evaluate|design|architect|debug|optimi[sz]e|investigate|trade-?offs?|step by step|pros and cons|roadmap|breakdown|calculate|পরিকল্পনা|তুলনা|বিশ্লেষণ|রিসার্চ|गहराई|विश्लेषण|तुलना)\\b")
            .findAll(low).count()
        val words = low.split(Regex("\\s+")).size
        return matches >= 2 || (matches == 1 && words >= 7) || words > 36
    }

    fun isResearchRequest(text: String): Boolean {
        return Regex("(?i)\\b(research|deep dive|investigate|রিসার্চ করো|গবেষণা করো|তথ্য খুঁজে দাও)\\b").containsMatchIn(text)
    }
}

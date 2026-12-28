package com.itachi.android.core

import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class Origin { OWNER, MODEL, EXTERNAL, SYSTEM }
enum class Risk { READ, REVERSIBLE, CONSEQUENTIAL, IRREVERSIBLE }
enum class Verdict { ALLOW, ASK, DENY }
enum class Autonomy { OBSERVER, BALANCED, AUTONOMOUS }
enum class Certainty { CONFIRMED, OBSERVED, PROPOSED, ASSUMED }
enum class TaskStatus { TODO, DOING, DONE, DROPPED }
enum class Actor { OWNER, ITACHI }
enum class QuietMode { NONE, QUIET, DO_NOT_DISTURB, PRIVACY, RECORDING, MEETING, GAMING, BREAK }

enum class AssistantMood { IDLE, LISTENING, THINKING, DEEP_FOCUS, SPEAKING, WARNING, ERROR }

data class Outcome(
    val ok: Boolean,
    val message: String,
    val verified: Boolean = false,
    val approvalId: String? = null,
    val denied: Boolean = false
)

data class ChatMessage(
    val id: Long = 0,
    val at: Long = System.currentTimeMillis(),
    val who: String, // "owner" | "itachi"
    val text: String,
    val lang: String = "en",
    val via: String = "typed",
    val deep: Boolean = false,
    val verified: Boolean = false
)

data class ResearchFinding(
    val claim: String,
    val sources: List<String>,
    val verified: Boolean = true
)

data class ResearchCard(
    val title: String,
    val answer: String,
    val findings: List<ResearchFinding>,
    val unknown: String,
    val sourceCount: Int,
    val rejectedCount: Int,
    val at: Long = System.currentTimeMillis()
)

data class StepProgress(
    val title: String,
    val steps: List<String>,
    val currentIndex: Int,
    val state: String = "working" // working | done | failed | stopped
)

object Ids {
    fun new(prefix: String): String {
        val raw = UUID.randomUUID().toString().replace("-", "").take(12)
        return "${prefix}_$raw"
    }

    fun sha256(input: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest(input.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            sb.append(String.format("%02x", b))
        }
        return sb.toString()
    }
}

object Phrase {
    fun clock(millis: Long): String {
        return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(millis))
    }

    fun day(millis: Long, now: Long = System.currentTimeMillis()): String {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(now))
        val tomorrow = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(now + 86_400_000L))
        val target = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(millis))
        return when (target) {
            today -> "Today"
            tomorrow -> "Tomorrow"
            else -> SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(millis))
        }
    }

    fun fullDate(millis: Long): String {
        return SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date(millis))
    }

    fun dayKey(millis: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(millis))
    }

    fun ago(millis: Long, now: Long = System.currentTimeMillis()): String {
        val diffMin = ((now - millis) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMin < 1 -> "just now"
            diffMin < 60 -> "$diffMin min ago"
            diffMin < 1440 -> "${diffMin / 60} h ago"
            else -> "${diffMin / 1440} d ago"
        }
    }

    fun length(minutes: Int): String {
        return when {
            minutes < 60 -> "$minutes min"
            minutes % 60 == 0 -> "${minutes / 60} h"
            else -> "${minutes / 60} h ${minutes % 60} min"
        }
    }
}

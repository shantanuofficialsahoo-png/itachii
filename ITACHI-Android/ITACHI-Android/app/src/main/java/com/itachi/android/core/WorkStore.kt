package com.itachi.android.core

import android.database.Cursor

data class WorkTask(
    val id: String,
    val title: String,
    val projectId: String? = null,
    val stage: String = "task",
    val status: TaskStatus = TaskStatus.TODO,
    val estimateMinutes: Int = 30,
    val dueAt: Long? = null,
    val hard: Boolean = false,
    val weight: Int = 3,
    val actor: Actor = Actor.OWNER,
    val certainty: Certainty = Certainty.CONFIRMED,
    val source: String = "owner",
    val created: Long = System.currentTimeMillis(),
    val updated: Long = System.currentTimeMillis(),
    val doneAt: Long? = null
)

data class ReminderItem(
    val id: String,
    val at: Long,
    val text: String,
    val lang: String = "en",
    val state: String = "active",
    val created: Long = System.currentTimeMillis()
)

class WorkStore(private val db: ItachiDb, private val memory: MemoryStore) {

    private fun readTask(c: Cursor): WorkTask = WorkTask(
        id = c.getString(0),
        title = c.getString(1),
        projectId = if (c.isNull(2)) null else c.getString(2),
        stage = c.getString(3),
        status = runCatching { TaskStatus.valueOf(c.getString(4).uppercase()) }.getOrDefault(TaskStatus.TODO),
        estimateMinutes = c.getInt(5),
        dueAt = if (c.isNull(6)) null else c.getLong(6),
        hard = c.getInt(7) != 0,
        weight = c.getInt(8),
        actor = runCatching { Actor.valueOf(c.getString(9).uppercase()) }.getOrDefault(Actor.OWNER),
        certainty = runCatching { Certainty.valueOf(c.getString(10).uppercase()) }.getOrDefault(Certainty.CONFIRMED),
        source = c.getString(11),
        created = c.getLong(12),
        updated = c.getLong(13),
        doneAt = if (c.isNull(14)) null else c.getLong(14)
    )

    fun add(
        title: String,
        dueAt: Long? = null,
        minutes: Int = 30,
        stage: String = "task",
        projectId: String? = null,
        weight: Int = 3,
        hard: Boolean = false,
        certainty: Certainty = Certainty.CONFIRMED,
        source: String = "owner"
    ): WorkTask {
        val now = System.currentTimeMillis()
        val task = WorkTask(
            id = Ids.new("tsk"),
            title = title.trim(),
            projectId = projectId,
            stage = stage,
            status = TaskStatus.TODO,
            estimateMinutes = minutes.coerceIn(5, 600),
            dueAt = dueAt,
            hard = hard,
            weight = weight.coerceIn(1, 5),
            actor = Actor.OWNER,
            certainty = certainty,
            source = source,
            created = now,
            updated = now
        )
        db.writableDatabase.execSQL(
            """
            INSERT INTO tasks(id, title, project, stage, status, estimate, due, hard, weight, actor, certainty, source, created, updated, done_at)
            VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL)
            """.trimIndent(),
            arrayOf(task.id, task.title, task.projectId, task.stage, task.status.name.lowercase(), task.estimateMinutes, task.dueAt, if (task.hard) 1 else 0, task.weight, task.actor.name.lowercase(), task.certainty.name.lowercase(), task.source, now, now)
        )
        return task
    }

    fun startVideoProject(title: String, uploadAt: Long): Pair<Entity, List<WorkTask>> {
        val video = memory.entity("video", title)
        val dayMs = 86_400_000L
        val stages = listOf(
            Triple("Research & outline", "research", 45),
            Triple("Write script", "script", 90),
            Triple("Record footage", "recording", 60),
            Triple("Edit video", "editing", 120),
            Triple("Thumbnail & title", "thumbnail", 45),
            Triple("Publish video", "published", 20)
        )
        val created = stages.mapIndexed { idx, (verb, stage, mins) ->
            val offsetDays = stages.size - 1 - idx
            add(
                title = "$verb: $title",
                dueAt = uploadAt - (offsetDays * dayMs / 2L),
                minutes = mins,
                stage = stage,
                projectId = video.id,
                weight = if (stage == "published") 5 else 3,
                hard = stage == "published",
                source = "itachi"
            )
        }
        return video to created
    }

    fun get(id: String): WorkTask? {
        return db.readableDatabase.rawQuery(
            "SELECT id, title, project, stage, status, estimate, due, hard, weight, actor, certainty, source, created, updated, done_at FROM tasks WHERE id = ?",
            arrayOf(id)
        ).use { c -> if (c.moveToFirst()) readTask(c) else null }
    }

    fun find(query: String): WorkTask? {
        val norm = memory.norm(query)
        if (norm.isEmpty()) return null
        val all = all(includeDone = true)
        return all.firstOrNull { memory.norm(it.title) == norm }
            ?: all.firstOrNull { memory.norm(it.title).contains(norm) || norm.contains(memory.norm(it.title)) }
    }

    fun all(includeDone: Boolean = false): List<WorkTask> {
        val sql = if (includeDone) {
            "SELECT id, title, project, stage, status, estimate, due, hard, weight, actor, certainty, source, created, updated, done_at FROM tasks ORDER BY COALESCE(due, 9999999999999), weight DESC, created DESC"
        } else {
            "SELECT id, title, project, stage, status, estimate, due, hard, weight, actor, certainty, source, created, updated, done_at FROM tasks WHERE status IN ('todo', 'doing') ORDER BY COALESCE(due, 9999999999999), weight DESC, created DESC"
        }
        val list = mutableListOf<WorkTask>()
        db.readableDatabase.rawQuery(sql, null).use { c ->
            while (c.moveToNext()) list.add(readTask(c))
        }
        return list
    }

    fun setStatus(id: String, status: TaskStatus) {
        val now = System.currentTimeMillis()
        val doneAt = if (status == TaskStatus.DONE) now else null
        db.writableDatabase.execSQL(
            "UPDATE tasks SET status = ?, updated = ?, done_at = ? WHERE id = ?",
            arrayOf(status.name.lowercase(), now, doneAt, id)
        )
    }

    fun moveDue(id: String, dueAt: Long?) {
        db.writableDatabase.execSQL(
            "UPDATE tasks SET due = ?, updated = ? WHERE id = ?",
            arrayOf(dueAt, System.currentTimeMillis(), id)
        )
    }

    // Reminders
    fun addReminder(at: Long, text: String, lang: String = "en"): ReminderItem {
        val r = ReminderItem(Ids.new("rem"), at, text.trim().take(180), lang, "active", System.currentTimeMillis())
        db.writableDatabase.execSQL(
            "INSERT INTO reminders(id, at, text, lang, state, created) VALUES(?, ?, ?, ?, ?, ?)",
            arrayOf(r.id, r.at, r.text, r.lang, r.state, r.created)
        )
        return r
    }

    fun activeReminders(): List<ReminderItem> {
        val list = mutableListOf<ReminderItem>()
        db.readableDatabase.rawQuery(
            "SELECT id, at, text, lang, state, created FROM reminders WHERE state = 'active' ORDER BY at ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(ReminderItem(c.getString(0), c.getLong(1), c.getString(2), c.getString(3), c.getString(4), c.getLong(5)))
            }
        }
        return list
    }

    fun markReminder(id: String, state: String) {
        db.writableDatabase.execSQL("UPDATE reminders SET state = ? WHERE id = ?", arrayOf(state, id))
    }

    // Research log
    fun saveResearch(card: ResearchCard) {
        val arr = org.json.JSONArray()
        for (f in card.findings) {
            arr.put(
                org.json.JSONObject().apply {
                    put("claim", f.claim)
                    put("sources", org.json.JSONArray(f.sources))
                    put("verified", f.verified)
                }
            )
        }
        db.writableDatabase.execSQL(
            "INSERT INTO research_log(id, title, answer, findings_json, unknown_text, source_count, rejected_count, at) VALUES(?, ?, ?, ?, ?, ?, ?, ?)",
            arrayOf(Ids.new("res"), card.title, card.answer, arr.toString(), card.unknown, card.sourceCount, card.rejectedCount, card.at)
        )
    }

    fun latestResearch(): ResearchCard? {
        db.readableDatabase.rawQuery(
            "SELECT title, answer, findings_json, unknown_text, source_count, rejected_count, at FROM research_log ORDER BY at DESC LIMIT 1",
            null
        ).use { c ->
            if (!c.moveToFirst()) return null
            val findings = mutableListOf<ResearchFinding>()
            val arr = runCatching { org.json.JSONArray(c.getString(2)) }.getOrNull()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val sArr = o.optJSONArray("sources")
                    val sources = mutableListOf<String>()
                    if (sArr != null) {
                        for (j in 0 until sArr.length()) sources.add(sArr.getString(j))
                    }
                    findings.add(ResearchFinding(o.optString("claim"), sources, o.optBoolean("verified", true)))
                }
            }
            return ResearchCard(c.getString(0), c.getString(1), findings, c.getString(3), c.getInt(4), c.getInt(5), c.getLong(6))
        }
    }

    // Conversation turns
    fun addTurn(who: String, text: String, lang: String, via: String, deep: Boolean = false, verified: Boolean = false) {
        db.writableDatabase.execSQL(
            "INSERT INTO turns(at, who, text, lang, via, deep, verified) VALUES(?, ?, ?, ?, ?, ?, ?)",
            arrayOf(System.currentTimeMillis(), who, text, lang, via, if (deep) 1 else 0, if (verified) 1 else 0)
        )
    }

    fun recentTurns(limit: Int = 30): List<ChatMessage> {
        val list = mutableListOf<ChatMessage>()
        db.readableDatabase.rawQuery(
            "SELECT id, at, who, text, lang, via, deep, verified FROM turns ORDER BY id DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    ChatMessage(
                        id = c.getLong(0),
                        at = c.getLong(1),
                        who = c.getString(2),
                        text = c.getString(3),
                        lang = c.getString(4) ?: "en",
                        via = c.getString(5) ?: "typed",
                        deep = c.getInt(6) != 0,
                        verified = c.getInt(7) != 0
                    )
                )
            }
        }
        return list.reversed()
    }

    fun clearTurns() {
        db.writableDatabase.execSQL("DELETE FROM turns")
    }
}

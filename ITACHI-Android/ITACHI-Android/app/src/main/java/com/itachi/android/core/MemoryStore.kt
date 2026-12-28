package com.itachi.android.core

import android.database.Cursor

data class Entity(val id: String, val kind: String, val name: String)

data class Fact(
    val id: String,
    val entityId: String,
    val key: String,
    val value: String,
    val certainty: Certainty,
    val confidence: Double,
    val origin: Origin,
    val source: String,
    val created: Long,
    val updated: Long,
    val replacedBy: String? = null,
    val replacedWhy: String? = null
)

data class MemoryEntry(val entity: Entity, val fact: Fact)
data class Contradiction(val current: Fact, val incoming: Fact)

/**
 * Graph-backed memory store where facts are never silently overwritten; corrections replace old facts and preserve history.
 */
class MemoryStore(private val db: ItachiDb) {

    fun norm(s: String): String {
        return s.trim().lowercase().replace(Regex("[^\\p{L}\\p{M}\\p{N}]+"), " ").trim()
    }

    private fun readEntity(c: Cursor): Entity = Entity(c.getString(0), c.getString(1), c.getString(2))

    private fun readFact(c: Cursor): Fact = Fact(
        id = c.getString(0),
        entityId = c.getString(1),
        key = c.getString(2),
        value = c.getString(3),
        certainty = runCatching { Certainty.valueOf(c.getString(4).uppercase()) }.getOrDefault(Certainty.PROPOSED),
        confidence = c.getDouble(5),
        origin = runCatching { Origin.valueOf(c.getString(6).uppercase()) }.getOrDefault(Origin.MODEL),
        source = c.getString(7),
        created = c.getLong(8),
        updated = c.getLong(9),
        replacedBy = if (c.isNull(10)) null else c.getString(10),
        replacedWhy = if (c.isNull(11)) null else c.getString(11)
    )

    fun entity(kind: String, name: String): Entity {
        val n = norm(name)
        require(n.isNotEmpty()) { "Entity needs a name." }
        val existing = db.readableDatabase.rawQuery(
            "SELECT id, kind, name FROM entities WHERE kind = ? AND norm = ?",
            arrayOf(kind, n)
        ).use { c -> if (c.moveToFirst()) readEntity(c) else null }
        if (existing != null) return existing
        val id = Ids.new(kind.take(3).ifEmpty { "ent" })
        db.writableDatabase.execSQL(
            "INSERT INTO entities(id, kind, name, norm, created) VALUES(?, ?, ?, ?, ?)",
            arrayOf(id, kind, name.trim(), n, System.currentTimeMillis())
        )
        return Entity(id, kind, name.trim())
    }

    fun byId(id: String?): Entity? {
        if (id == null) return null
        return db.readableDatabase.rawQuery(
            "SELECT id, kind, name FROM entities WHERE id = ?",
            arrayOf(id)
        ).use { c -> if (c.moveToFirst()) readEntity(c) else null }
    }

    fun find(name: String, kind: String? = null): Entity? {
        val n = norm(name)
        if (n.isEmpty()) return null
        val sql = if (kind == null) {
            "SELECT id, kind, name FROM entities WHERE norm = ? OR norm LIKE '%' || ? || '%' ORDER BY (norm = ?) DESC, length(norm) LIMIT 5"
        } else {
            "SELECT id, kind, name FROM entities WHERE kind = ? AND (norm = ? OR norm LIKE '%' || ? || '%') ORDER BY (norm = ?) DESC, length(norm) LIMIT 5"
        }
        val args = if (kind == null) arrayOf(n, n, n) else arrayOf(kind, n, n, n)
        val matches = mutableListOf<Entity>()
        db.readableDatabase.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) matches.add(readEntity(c))
        }
        return when {
            matches.isEmpty() -> null
            norm(matches[0].name) == n -> matches[0]
            matches.size == 1 -> matches[0]
            else -> matches[0]
        }
    }

    fun current(entityId: String, key: String): Fact? {
        val k = norm(key)
        return db.readableDatabase.rawQuery(
            """
            SELECT id, entity, key, value, certainty, confidence, origin, source, created, updated, replaced_by, replaced_why
            FROM facts WHERE entity = ? AND key = ? AND replaced_by IS NULL ORDER BY updated DESC LIMIT 1
            """.trimIndent(),
            arrayOf(entityId, k)
        ).use { c -> if (c.moveToFirst()) readFact(c) else null }
    }

    private fun rank(f: Fact): Int {
        val originScore = if (f.origin == Origin.OWNER) 100 else 0
        val certScore = when (f.certainty) {
            Certainty.CONFIRMED -> 30
            Certainty.OBSERVED -> 20
            Certainty.PROPOSED -> 10
            Certainty.ASSUMED -> 0
        }
        return originScore + certScore
    }

    fun learn(
        entityId: String,
        key: String,
        value: String,
        certainty: Certainty = Certainty.PROPOSED,
        confidence: Double = 0.8,
        origin: Origin = Origin.OWNER,
        source: String = "owner",
        why: String = "newer information"
    ): Pair<Fact, Contradiction?> {
        val k = norm(key)
        val safeCert = if (origin != Origin.OWNER && origin != Origin.SYSTEM && certainty == Certainty.CONFIRMED) {
            Certainty.PROPOSED
        } else {
            certainty
        }
        val now = System.currentTimeMillis()
        val cur = current(entityId, k)
        if (cur != null && norm(cur.value) == norm(value)) {
            val betterCert = if (rank(cur) >= rank(cur.copy(certainty = safeCert, origin = origin))) cur.certainty else safeCert
            db.writableDatabase.execSQL(
                "UPDATE facts SET certainty = ?, confidence = ?, updated = ? WHERE id = ?",
                arrayOf(betterCert.name.lowercase(), maxOf(cur.confidence, confidence), now, cur.id)
            )
            return cur.copy(certainty = betterCert, updated = now) to null
        }

        val freshId = Ids.new("fct")
        val incoming = Fact(freshId, entityId, k, value.trim(), safeCert, confidence.coerceIn(0.0, 1.0), origin, source, now, now)
        if (cur != null && origin != Origin.OWNER && rank(cur) > rank(incoming)) {
            val held = incoming.copy(replacedBy = cur.id, replacedWhy = "held back: contradicts a better-supported fact")
            db.writableDatabase.execSQL(
                """
                INSERT INTO facts(id, entity, key, value, certainty, confidence, origin, source, created, updated, expires, replaced_by, replaced_why)
                VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, ?, ?)
                """.trimIndent(),
                arrayOf(held.id, held.entityId, held.key, held.value, held.certainty.name.lowercase(), held.confidence, held.origin.name.lowercase(), held.source, now, now, held.replacedBy, held.replacedWhy)
            )
            return held to Contradiction(cur, held)
        }

        db.writableDatabase.beginTransaction()
        try {
            db.writableDatabase.execSQL(
                """
                INSERT INTO facts(id, entity, key, value, certainty, confidence, origin, source, created, updated, expires, replaced_by, replaced_why)
                VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, NULL, NULL)
                """.trimIndent(),
                arrayOf(incoming.id, incoming.entityId, incoming.key, incoming.value, incoming.certainty.name.lowercase(), incoming.confidence, incoming.origin.name.lowercase(), incoming.source, now, now)
            )
            if (cur != null) {
                db.writableDatabase.execSQL(
                    "UPDATE facts SET replaced_by = ?, replaced_why = ? WHERE id = ?",
                    arrayOf(incoming.id, why, cur.id)
                )
            }
            db.writableDatabase.setTransactionSuccessful()
        } finally {
            db.writableDatabase.endTransaction()
        }
        return incoming to null
    }

    fun search(query: String, limit: Int = 12): List<MemoryEntry> {
        val terms = norm(query).split(" ").filter { it.length >= 2 }.take(8)
        if (terms.isEmpty()) return allActive(limit)
        val all = allActive(150)
        return all.mapNotNull { entry ->
            val hay = norm("${entry.entity.name} ${entry.fact.key} ${entry.fact.value}")
            val score = terms.count { hay.contains(it) }
            if (score > 0) entry to score else null
        }.sortedByDescending { it.second }.take(limit).map { it.first }
    }

    fun about(entityId: String): List<MemoryEntry> {
        val ent = byId(entityId) ?: return emptyList()
        val list = mutableListOf<MemoryEntry>()
        db.readableDatabase.rawQuery(
            """
            SELECT id, entity, key, value, certainty, confidence, origin, source, created, updated, replaced_by, replaced_why
            FROM facts WHERE entity = ? AND replaced_by IS NULL ORDER BY updated DESC
            """.trimIndent(),
            arrayOf(entityId)
        ).use { c ->
            while (c.moveToNext()) list.add(MemoryEntry(ent, readFact(c)))
        }
        return list
    }

    fun allActive(limit: Int = 100): List<MemoryEntry> {
        val list = mutableListOf<MemoryEntry>()
        db.readableDatabase.rawQuery(
            """
            SELECT f.id, f.entity, f.key, f.value, f.certainty, f.confidence, f.origin, f.source, f.created, f.updated, f.replaced_by, f.replaced_why,
                   e.kind, e.name
            FROM facts f JOIN entities e ON e.id = f.entity
            WHERE f.replaced_by IS NULL
            ORDER BY f.updated DESC LIMIT ?
            """.trimIndent(),
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val f = readFact(c)
                val e = Entity(f.entityId, c.getString(12), c.getString(13))
                list.add(MemoryEntry(e, f))
            }
        }
        return list
    }

    fun forget(factId: String, by: Origin): Boolean {
        if (by != Origin.OWNER) throw SecurityException("Only the owner can make ITACHI forget.")
        val f = db.readableDatabase.rawQuery("SELECT entity, key FROM facts WHERE id = ?", arrayOf(factId))
            .use { c -> if (c.moveToFirst()) c.getString(0) to c.getString(1) else null } ?: return false
        db.writableDatabase.execSQL("DELETE FROM facts WHERE entity = ? AND key = ?", arrayOf(f.first, f.second))
        return true
    }

    fun exportMarkdown(): String {
        val sb = StringBuilder("# What ITACHI remembers\n\n")
        for (entry in allActive(500)) {
            sb.append("- **${entry.entity.name}** · ${entry.fact.key}: ${entry.fact.value} (${entry.fact.certainty.name.lowercase()}, from ${entry.fact.source})\n")
        }
        return sb.toString()
    }
}

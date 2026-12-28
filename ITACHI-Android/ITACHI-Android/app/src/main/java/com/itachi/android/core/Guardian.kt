package com.itachi.android.core

import android.database.Cursor

data class Capability(
    val id: String,
    val risk: Risk,
    val what: String,
    val ownerOnly: Boolean = false,
    val confirm: Boolean = false
)

data class ActionRequest(
    val capability: String,
    val argsJson: String,
    val origin: Origin,
    val trigger: String,
    val objective: String,
    val tainted: Boolean = false,
    val named: Boolean = false
)

data class Decision(
    val verdict: Verdict,
    val reason: String,
    val approvalId: String? = null
)

data class ApprovalItem(
    val id: String,
    val capability: String,
    val argsJson: String,
    val summary: String,
    val reason: String,
    val origin: Origin,
    val status: String,
    val created: Long,
    val expires: Long
)

data class LedgerEntry(
    val seq: Long,
    val action: String,
    val at: Long,
    val phase: String,
    val capability: String,
    val origin: Origin,
    val trigger: String,
    val objective: String,
    val detail: String,
    val hash: String
)

object Capabilities {
    val all: Map<String, Capability> = listOf(
        Capability("memory.read", Risk.READ, "look something up in memory"),
        Capability("task.read", Risk.READ, "read your tasks"),
        Capability("screen.read", Risk.READ, "inspect visible screen text"),
        Capability("web.read", Risk.READ, "read public web pages"),
        Capability("device.read", Risk.READ, "read device telemetry"),
        Capability("memory.write", Risk.REVERSIBLE, "remember something"),
        Capability("task.write", Risk.REVERSIBLE, "organize your tasks and reminders"),
        Capability("app.launch", Risk.REVERSIBLE, "open an app"),
        Capability("url.open", Risk.REVERSIBLE, "open a web page"),
        Capability("media.control", Risk.REVERSIBLE, "control media playback"),
        Capability("volume.set", Risk.REVERSIBLE, "change the volume"),
        Capability("flashlight.set", Risk.REVERSIBLE, "toggle the flashlight"),
        Capability("alarm.set", Risk.REVERSIBLE, "set an alarm or timer"),
        Capability("settings.open", Risk.REVERSIBLE, "open a system settings page"),
        Capability("view.scroll", Risk.REVERSIBLE, "scroll the active app"),
        Capability("input.act", Risk.CONSEQUENTIAL, "tap or type on screen"),
        Capability("call.dial", Risk.CONSEQUENTIAL, "open dialer for a number"),
        Capability("sms.draft", Risk.CONSEQUENTIAL, "prepare a text message draft"),
        Capability("call.place", Risk.IRREVERSIBLE, "place a phone call directly", confirm = true),
        Capability("data.share", Risk.IRREVERSIBLE, "share data externally"),
        Capability("settings.write", Risk.IRREVERSIBLE, "change ITACHI settings", ownerOnly = true),
        Capability("grant.write", Risk.IRREVERSIBLE, "change permissions", ownerOnly = true)
    ).associateBy { it.id }
}

/**
 * The Guardian: only road from a decision to an action.
 * Hash-chained append-only ledger + single-use bound approvals + Emergency Stop.
 */
class Guardian(private val db: ItachiDb, private val settings: SettingsStore) {

    @Volatile
    var halted: Boolean = false
        private set

    val mode: Autonomy
        get() = runCatching {
            Autonomy.valueOf(settings.get("autonomy", "BALANCED").uppercase())
        }.getOrDefault(Autonomy.BALANCED)

    fun emergencyStop(how: String = "manual") {
        halted = true
        db.writableDatabase.execSQL(
            "UPDATE approvals SET status = 'cancelled', decided = ? WHERE status = 'pending'",
            arrayOf(System.currentTimeMillis())
        )
        log(Ids.new("act"), "stopped", "emergency.stop", Origin.OWNER, how, "Emergency stop", "{\"how\":\"$how\"}")
        db.publishEvent("guardian.stopped", how, Origin.OWNER, "guardian")
    }

    fun resume(by: Origin) {
        if (by != Origin.OWNER) throw SecurityException("Only the owner can resume after emergency stop.")
        halted = false
        log(Ids.new("act"), "resumed", "emergency.stop", by, "owner", "Resumed", "{}")
        db.publishEvent("guardian.resumed", "owner", Origin.OWNER, "guardian")
    }

    private fun bound(capability: String, argsJson: String): String = Ids.sha256("$capability\n$argsJson")

    fun evaluate(r: ActionRequest, approvalId: String? = null): Decision {
        val cap = Capabilities.all[r.capability]
            ?: return Decision(Verdict.DENY, "\"${r.capability}\" is not a permitted capability.")
        if (halted && cap.risk != Risk.READ) {
            return Decision(Verdict.DENY, "Emergency stop is active. Say or type 'resume' to continue.")
        }
        if (cap.ownerOnly) {
            return if (r.origin == Origin.OWNER && !r.tainted) {
                Decision(Verdict.ALLOW, "Requested directly by you.")
            } else {
                Decision(Verdict.DENY, "Only you can change this inside ITACHI settings.")
            }
        }
        if (r.origin == Origin.EXTERNAL && cap.risk != Risk.READ) {
            return Decision(Verdict.DENY, "Blocked: outside content has no authority to act.")
        }
        if (approvalId != null) return redeem(approvalId, r.capability, r.argsJson)
        if (cap.risk == Risk.READ) return Decision(Verdict.ALLOW, "Reading only.")

        val grant = getGrant(cap.id)
        if (grant == "never") return Decision(Verdict.DENY, "You disabled permission for this in Settings.")
        if (cap.risk == Risk.IRREVERSIBLE || cap.confirm) {
            return Decision(Verdict.ASK, "This requires your explicit confirmation every time.")
        }
        if (r.named && cap.id == "input.act" && r.origin == Origin.MODEL && mode != Autonomy.OBSERVER) {
            return Decision(Verdict.ALLOW, "You asked for this in your own words.")
        }
        if (r.tainted && cap.risk == Risk.CONSEQUENTIAL) {
            return Decision(Verdict.ASK, "This follows from outside content, so please confirm.")
        }
        if (mode == Autonomy.OBSERVER && r.origin != Origin.OWNER) {
            return Decision(Verdict.ASK, "ITACHI is in Observer mode.")
        }
        if (cap.risk == Risk.REVERSIBLE) {
            return if (r.origin == Origin.OWNER || mode != Autonomy.OBSERVER) {
                Decision(Verdict.ALLOW, "Routine and reversible.")
            } else {
                Decision(Verdict.ASK, "ITACHI is in Observer mode.")
            }
        }
        if (grant == "always" && mode != Autonomy.OBSERVER) {
            return Decision(Verdict.ALLOW, "You granted standing permission.")
        }
        if (r.origin == Origin.OWNER) {
            return Decision(Verdict.ALLOW, "You asked for this directly.")
        }
        return Decision(Verdict.ASK, "This changes something, so it needs your OK.")
    }

    private fun getGrant(capability: String): String? {
        return db.readableDatabase.rawQuery(
            "SELECT mode FROM grants WHERE capability = ? AND scope = '*' LIMIT 1",
            arrayOf(capability)
        ).use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }

    fun setGrant(capability: String, mode: String, by: Origin) {
        if (by != Origin.OWNER) throw SecurityException("Only the owner can grant permissions.")
        val cap = Capabilities.all[capability] ?: return
        if (mode == "always" && (cap.risk == Risk.IRREVERSIBLE || cap.confirm)) return
        if (mode == "ask") {
            db.writableDatabase.execSQL("DELETE FROM grants WHERE capability = ? AND scope = '*'", arrayOf(capability))
        } else {
            db.writableDatabase.execSQL(
                """
                INSERT INTO grants(capability, scope, mode, created, expires) VALUES(?, '*', ?, ?, NULL)
                ON CONFLICT(capability, scope) DO UPDATE SET mode = excluded.mode
                """.trimIndent(),
                arrayOf(capability, mode, System.currentTimeMillis())
            )
        }
        log(Ids.new("act"), "granted", "grant.write", by, "owner", "$mode $capability", "{\"capability\":\"$capability\",\"mode\":\"$mode\"}")
    }

    fun grantsMap(): Map<String, String> {
        val map = mutableMapOf<String, String>()
        db.readableDatabase.rawQuery("SELECT capability, mode FROM grants WHERE scope = '*'", null).use { c ->
            while (c.moveToNext()) map[c.getString(0)] = c.getString(1)
        }
        return map
    }

    fun requestApproval(r: ActionRequest, summary: String, reason: String): ApprovalItem {
        val now = System.currentTimeMillis()
        val expires = now + 10 * 60_000L
        val b = bound(r.capability, r.argsJson)
        val existing = pending().firstOrNull { bound(it.capability, it.argsJson) == b }
        if (existing != null) return existing

        val item = ApprovalItem(Ids.new("apr"), r.capability, r.argsJson, summary, reason, r.origin, "pending", now, expires)
        db.writableDatabase.execSQL(
            "INSERT INTO approvals(id, capability, args, bound, summary, reason, origin, status, created, expires, decided) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL)",
            arrayOf(item.id, item.capability, item.argsJson, b, item.summary, item.reason, item.origin.name.lowercase(), item.status, item.created, item.expires)
        )
        return item
    }

    private fun readApproval(c: Cursor): ApprovalItem = ApprovalItem(
        id = c.getString(0),
        capability = c.getString(1),
        argsJson = c.getString(2),
        summary = c.getString(3),
        reason = c.getString(4),
        origin = runCatching { Origin.valueOf(c.getString(5).uppercase()) }.getOrDefault(Origin.MODEL),
        status = c.getString(6),
        created = c.getLong(7),
        expires = c.getLong(8)
    )

    fun pending(): List<ApprovalItem> {
        val list = mutableListOf<ApprovalItem>()
        db.readableDatabase.rawQuery(
            "SELECT id, capability, args, summary, reason, origin, status, created, expires FROM approvals WHERE status = 'pending' AND expires > ? ORDER BY created ASC",
            arrayOf(System.currentTimeMillis().toString())
        ).use { c ->
            while (c.moveToNext()) list.add(readApproval(c))
        }
        return list
    }

    fun decide(id: String, approve: Boolean, by: Origin): ApprovalItem? {
        if (by != Origin.OWNER) throw SecurityException("Only the owner can approve actions.")
        val now = System.currentTimeMillis()
        val status = if (approve) "approved" else "declined"
        db.writableDatabase.execSQL(
            "UPDATE approvals SET status = ?, decided = ? WHERE id = ? AND status = 'pending' AND expires > ?",
            arrayOf(status, now, id, now)
        )
        return db.readableDatabase.rawQuery(
            "SELECT id, capability, args, summary, reason, origin, status, created, expires FROM approvals WHERE id = ?",
            arrayOf(id)
        ).use { c -> if (c.moveToFirst()) readApproval(c) else null }
    }

    private fun redeem(id: String, capability: String, argsJson: String): Decision {
        val now = System.currentTimeMillis()
        val b = bound(capability, argsJson)
        val ok = db.readableDatabase.rawQuery(
            "SELECT 1 FROM approvals WHERE id = ? AND status = 'approved' AND capability = ? AND bound = ? AND expires > ?",
            arrayOf(id, capability, b, now.toString())
        ).use { c -> c.moveToFirst() }
        if (!ok) return Decision(Verdict.DENY, "Approval does not match, expired, or was already used.")
        db.writableDatabase.execSQL("UPDATE approvals SET status = 'used' WHERE id = ?", arrayOf(id))
        return Decision(Verdict.ALLOW, "Approved by you.", id)
    }

    suspend fun run(
        r: ActionRequest,
        summary: String,
        execute: suspend () -> Outcome,
        approvalId: String? = null
    ): Outcome {
        val actionId = Ids.new("act")
        val d = evaluate(r, approvalId)
        val phase = when (d.verdict) {
            Verdict.ALLOW -> "allowed"
            Verdict.ASK -> "asked"
            Verdict.DENY -> "denied"
        }
        log(actionId, phase, r.capability, r.origin, r.trigger, summary, d.reason)
        if (d.verdict == Verdict.DENY) return Outcome(false, d.reason, denied = true)
        if (d.verdict == Verdict.ASK) {
            val a = requestApproval(r, summary, d.reason)
            return Outcome(false, d.reason, approvalId = a.id)
        }
        val out = try {
            execute()
        } catch (e: Exception) {
            Outcome(false, e.message ?: "Action failed.")
        }
        val endPhase = when {
            out.ok && out.verified -> "verified"
            out.ok -> "done-unverified"
            else -> "failed"
        }
        log(actionId, endPhase, r.capability, r.origin, r.trigger, summary, out.message)
        return out
    }

    private fun chainHash(
        prev: String,
        action: String,
        at: Long,
        phase: String,
        capability: String,
        origin: String,
        trigger: String,
        objective: String,
        detail: String
    ): String {
        val parts = listOf(action, at.toString(), phase, capability, origin, trigger, objective, detail)
            .joinToString("\n") { Ids.sha256(it) }
        return Ids.sha256("$prev\n$parts")
    }

    private fun log(
        action: String,
        phase: String,
        capability: String,
        origin: Origin,
        trigger: String,
        objective: String,
        detail: String
    ) {
        val dbw = db.writableDatabase
        dbw.beginTransaction()
        try {
            val at = System.currentTimeMillis()
            val prev = dbw.rawQuery("SELECT hash FROM ledger ORDER BY seq DESC LIMIT 1", null)
                .use { c -> if (c.moveToFirst()) c.getString(0) else "genesis" }
            val originStr = origin.name.lowercase()
            val h = chainHash(prev, action, at, phase, capability, originStr, trigger, objective, detail)
            dbw.execSQL(
                "INSERT INTO ledger(action, at, phase, capability, origin, trigger_src, objective, detail, prev, hash) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf(action, at, phase, capability, originStr, trigger, objective, detail, prev, h)
            )
            dbw.setTransactionSuccessful()
        } finally {
            dbw.endTransaction()
        }
    }

    fun history(limit: Int = 80): List<LedgerEntry> {
        val list = mutableListOf<LedgerEntry>()
        db.readableDatabase.rawQuery(
            "SELECT seq, action, at, phase, capability, origin, trigger_src, objective, detail, hash FROM ledger ORDER BY seq DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    LedgerEntry(
                        seq = c.getLong(0),
                        action = c.getString(1),
                        at = c.getLong(2),
                        phase = c.getString(3),
                        capability = c.getString(4),
                        origin = runCatching { Origin.valueOf(c.getString(5).uppercase()) }.getOrDefault(Origin.SYSTEM),
                        trigger = c.getString(6),
                        objective = c.getString(7),
                        detail = c.getString(8),
                        hash = c.getString(9)
                    )
                )
            }
        }
        return list
    }

    /** Recomputes entire hash chain; returns null if intact, or the broken seq number. */
    fun verifyLedger(): Long? {
        var prev = "genesis"
        db.readableDatabase.rawQuery(
            "SELECT seq, action, at, phase, capability, origin, trigger_src, objective, detail, prev, hash FROM ledger ORDER BY seq ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val seq = c.getLong(0)
                val storedPrev = c.getString(9)
                val storedHash = c.getString(10)
                val calc = chainHash(
                    storedPrev,
                    c.getString(1),
                    c.getLong(2),
                    c.getString(3),
                    c.getString(4),
                    c.getString(5),
                    c.getString(6),
                    c.getString(7),
                    c.getString(8)
                )
                if (storedPrev != prev || storedHash != calc) return seq
                prev = storedHash
            }
        }
        return null
    }
}

package com.itachi.android.core

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Single SQLite database with WAL mode, foreign keys, and append-only hash-chained ledger triggers.
 * Mirrors ITACHI's original Db.cs schema cleanly on Android without external ORM overhead.
 */
class ItachiDb(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS events(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                at INTEGER NOT NULL,
                type TEXT NOT NULL,
                origin TEXT NOT NULL,
                source TEXT NOT NULL,
                payload TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS ix_events_type ON events(type, at)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS entities(
                id TEXT PRIMARY KEY,
                kind TEXT NOT NULL,
                name TEXT NOT NULL,
                norm TEXT NOT NULL,
                created INTEGER NOT NULL,
                UNIQUE(kind, norm)
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS links(
                src TEXT NOT NULL REFERENCES entities(id) ON DELETE CASCADE,
                rel TEXT NOT NULL,
                dst TEXT NOT NULL REFERENCES entities(id) ON DELETE CASCADE,
                at INTEGER NOT NULL,
                PRIMARY KEY(src, rel, dst)
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS facts(
                id TEXT PRIMARY KEY,
                entity TEXT NOT NULL REFERENCES entities(id) ON DELETE CASCADE,
                key TEXT NOT NULL,
                value TEXT NOT NULL,
                certainty TEXT NOT NULL,
                confidence REAL NOT NULL,
                origin TEXT NOT NULL,
                source TEXT NOT NULL,
                created INTEGER NOT NULL,
                updated INTEGER NOT NULL,
                expires INTEGER,
                replaced_by TEXT,
                replaced_why TEXT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS ix_facts_entity ON facts(entity, key, replaced_by)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS tasks(
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                project TEXT REFERENCES entities(id) ON DELETE SET NULL,
                stage TEXT NOT NULL,
                status TEXT NOT NULL,
                estimate INTEGER NOT NULL,
                due INTEGER,
                hard INTEGER NOT NULL DEFAULT 0,
                weight INTEGER NOT NULL DEFAULT 3,
                actor TEXT NOT NULL DEFAULT 'owner',
                certainty TEXT NOT NULL DEFAULT 'confirmed',
                source TEXT NOT NULL DEFAULT 'owner',
                created INTEGER NOT NULL,
                updated INTEGER NOT NULL,
                done_at INTEGER
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS ix_tasks_status ON tasks(status, due)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS deps(
                task TEXT NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
                needs TEXT NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
                PRIMARY KEY(task, needs)
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS ledger(
                seq INTEGER PRIMARY KEY AUTOINCREMENT,
                action TEXT NOT NULL,
                at INTEGER NOT NULL,
                phase TEXT NOT NULL,
                capability TEXT NOT NULL,
                origin TEXT NOT NULL,
                trigger_src TEXT NOT NULL,
                objective TEXT NOT NULL,
                detail TEXT NOT NULL,
                prev TEXT NOT NULL,
                hash TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS ix_ledger_action ON ledger(action)")
        db.execSQL(
            """
            CREATE TRIGGER IF NOT EXISTS ledger_no_update BEFORE UPDATE ON ledger
            BEGIN SELECT RAISE(ABORT, 'the action ledger is append-only'); END
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TRIGGER IF NOT EXISTS ledger_no_delete BEFORE DELETE ON ledger
            BEGIN SELECT RAISE(ABORT, 'the action ledger is append-only'); END
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS approvals(
                id TEXT PRIMARY KEY,
                capability TEXT NOT NULL,
                args TEXT NOT NULL,
                bound TEXT NOT NULL,
                summary TEXT NOT NULL,
                reason TEXT NOT NULL,
                origin TEXT NOT NULL,
                status TEXT NOT NULL,
                created INTEGER NOT NULL,
                expires INTEGER NOT NULL,
                decided INTEGER
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS grants(
                capability TEXT NOT NULL,
                scope TEXT NOT NULL,
                mode TEXT NOT NULL,
                created INTEGER NOT NULL,
                expires INTEGER,
                PRIMARY KEY(capability, scope)
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS settings(
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL,
                updated INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS usage(
                day TEXT NOT NULL,
                provider TEXT NOT NULL,
                requests INTEGER NOT NULL DEFAULT 0,
                units_in INTEGER NOT NULL DEFAULT 0,
                units_out INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY(day, provider)
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS turns(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                at INTEGER NOT NULL,
                who TEXT NOT NULL,
                text TEXT NOT NULL,
                lang TEXT,
                via TEXT,
                deep INTEGER NOT NULL DEFAULT 0,
                verified INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS reminders(
                id TEXT PRIMARY KEY,
                at INTEGER NOT NULL,
                text TEXT NOT NULL,
                lang TEXT NOT NULL,
                state TEXT NOT NULL,
                created INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS ix_reminders_state ON reminders(state, at)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS ideas(
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                body TEXT NOT NULL,
                score REAL NOT NULL,
                created INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS research_log(
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                answer TEXT NOT NULL,
                findings_json TEXT NOT NULL,
                unknown_text TEXT NOT NULL,
                source_count INTEGER NOT NULL,
                rejected_count INTEGER NOT NULL,
                at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
    }

    fun publishEvent(type: String, payload: String, origin: Origin = Origin.SYSTEM, source: String = "app") {
        try {
            writableDatabase.execSQL(
                "INSERT INTO events(at, type, origin, source, payload) VALUES(?, ?, ?, ?, ?)",
                arrayOf(System.currentTimeMillis(), type, origin.name.lowercase(), source, payload)
            )
        } catch (_: Exception) {
            // Best-effort event logging
        }
    }

    companion object {
        const val DB_NAME = "itachi.db"
        const val DB_VERSION = 1
    }
}

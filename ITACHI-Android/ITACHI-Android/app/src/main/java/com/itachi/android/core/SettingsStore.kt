package com.itachi.android.core

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class SettingsStore(context: Context, private val db: ItachiDb) {

    private val secretsPrefs: SharedPreferences = createSecurePrefs(context)

    private fun createSecurePrefs(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "itachi_secrets",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Exception) {
            context.getSharedPreferences("itachi_secrets_fallback", Context.MODE_PRIVATE)
        }
    }

    fun get(key: String, default: String = ""): String {
        val dbHandle = db.readableDatabase
        dbHandle.rawQuery("SELECT value FROM settings WHERE key = ?", arrayOf(key)).use { c ->
            return if (c.moveToFirst()) c.getString(0) else default
        }
    }

    fun set(key: String, value: String) {
        val dbHandle = db.writableDatabase
        dbHandle.execSQL(
            """
            INSERT INTO settings(key, value, updated) VALUES(?, ?, ?)
            ON CONFLICT(key) DO UPDATE SET value = excluded.value, updated = excluded.updated
            """.trimIndent(),
            arrayOf(key, value, System.currentTimeMillis())
        )
    }

    fun flag(key: String, default: Boolean = false): Boolean {
        val v = get(key, if (default) "1" else "0").lowercase()
        return v == "1" || v == "true" || v == "yes"
    }

    fun setFlag(key: String, value: Boolean) {
        set(key, if (value) "1" else "0")
    }

    fun number(key: String, default: Int): Int {
        return get(key, default.toString()).toIntOrNull() ?: default
    }

    // Encrypted API key storage
    fun getSecret(name: String): String? {
        val v = secretsPrefs.getString(name, null)
        return if (v.isNullOrBlank()) null else v
    }

    fun setSecret(name: String, value: String) {
        if (value.isBlank()) {
            secretsPrefs.edit().remove(name).apply()
        } else {
            secretsPrefs.edit().putString(name, value.trim()).apply()
        }
    }

    fun hasSecret(name: String): Boolean = !getSecret(name).isNullOrBlank()

    // Usage tracking
    fun addUsage(provider: String, tokensIn: Long = 0, tokensOut: Long = 0) {
        val day = Phrase.dayKey()
        db.writableDatabase.execSQL(
            """
            INSERT INTO usage(day, provider, requests, units_in, units_out) VALUES(?, ?, 1, ?, ?)
            ON CONFLICT(day, provider) DO UPDATE SET
                requests = requests + 1,
                units_in = units_in + excluded.units_in,
                units_out = units_out + excluded.units_out
            """.trimIndent(),
            arrayOf(day, provider, tokensIn, tokensOut)
        )
    }

    fun requestsToday(provider: String? = null): Long {
        val day = Phrase.dayKey()
        val sql = if (provider == null) {
            "SELECT COALESCE(SUM(requests), 0) FROM usage WHERE day = ?"
        } else {
            "SELECT COALESCE(SUM(requests), 0) FROM usage WHERE day = ? AND provider = ?"
        }
        val args = if (provider == null) arrayOf(day) else arrayOf(day, provider)
        db.readableDatabase.rawQuery(sql, args).use { c ->
            return if (c.moveToFirst()) c.getLong(0) else 0L
        }
    }

    data class UsageRow(val day: String, val provider: String, val requests: Long, val tokensIn: Long, val tokensOut: Long)

    fun usageHistory(limit: Int = 30): List<UsageRow> {
        val list = mutableListOf<UsageRow>()
        db.readableDatabase.rawQuery(
            "SELECT day, provider, requests, units_in, units_out FROM usage ORDER BY day DESC, requests DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list.add(UsageRow(c.getString(0), c.getString(1), c.getLong(2), c.getLong(3), c.getLong(4)))
            }
        }
        return list
    }

    fun clearSecretsAndReset() {
        secretsPrefs.edit().clear().apply()
    }
}

package com.reown.android.internal.common.storage.key_chain

import app.cash.sqldelight.TransacterImpl
import app.cash.sqldelight.db.AfterVersion
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import com.reown.android.internal.common.di.KEY_CLIENT_ID
import com.reown.android.internal.common.jwt.clientid.ClientIdStore
import com.reown.foundation.common.model.Key

/** Every write is committed to disk before the call returns; a failure is thrown. */
internal class DatabaseKeyStore(driver: SqlDriver) : TransacterImpl(driver), KeyStore, ClientIdStore {
    override var clientId: String?
        get() = read(KEY_CLIENT_ID)
        set(value) = if (value == null) deleteKeys(KEY_CLIENT_ID) else write(KEY_CLIENT_ID, value)

    override fun getKey(tag: String): String? = read(tag)

    override fun setKey(tag: String, key: Key) = write(tag, key.keyAsHex)

    override fun getKeys(tag: String): Pair<String, String>? = read(tag)?.let(::splitKeys)

    override fun setKeys(tag: String, key1: Key, key2: Key) = write(tag, concatKeys(key1, key2))

    override fun deleteKeys(tag: String) = deleteKeysDurably(listOf(tag))

    override fun deleteKeysDurably(tags: List<String>) = transaction {
        tags.forEach { tag -> driver.execute(null, "DELETE FROM keys WHERE tag = ?", 1) { bindString(0, tag) } }
    }

    override fun checkKeys(tag: String): Boolean = read(tag) != null

    private fun read(tag: String): String? = driver.executeQuery(
        identifier = null,
        sql = "SELECT value FROM keys WHERE tag = ?",
        mapper = { cursor -> QueryResult.Value(if (cursor.next().value) cursor.getString(0) else null) },
        parameters = 1
    ) { bindString(0, tag) }.value

    private fun write(tag: String, value: String) {
        driver.execute(null, "INSERT OR REPLACE INTO keys(tag, value) VALUES (?, ?)", 2) {
            bindString(0, tag)
            bindString(1, value)
        }
    }

    object Schema : SqlSchema<QueryResult.Value<Unit>> {
        override val version: Long = 1

        override fun create(driver: SqlDriver): QueryResult.Value<Unit> {
            driver.execute(null, "CREATE TABLE keys (tag TEXT NOT NULL PRIMARY KEY, value TEXT NOT NULL)", 0)
            return QueryResult.Unit
        }

        override fun migrate(driver: SqlDriver, oldVersion: Long, newVersion: Long, vararg callbacks: AfterVersion): QueryResult.Value<Unit> =
            QueryResult.Unit
    }
}

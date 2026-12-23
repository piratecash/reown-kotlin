package com.reown.android.internal.common.storage

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteStatement
import app.cash.sqldelight.Query
import app.cash.sqldelight.Transacter
import app.cash.sqldelight.TransacterImpl
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import app.cash.sqldelight.db.SqlSchema
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * SQLDelight on top of one androidx.sqlite connection.
 *
 * [lock] confines the connection: a thread holds it for one whole statement, or from the outermost BEGIN to the
 * COMMIT/ROLLBACK. SQLDelight transactions are blocking calls, so it is never held across a suspension.
 * Nested transactions have no savepoints, like in `AndroidSqliteDriver`: a nested rollback rolls back everything.
 */
internal class SqliteConnectionDriver private constructor(private val connection: SQLiteConnection) : SqlDriver {
    private val lock = ReentrantLock()
    private var transaction: Transaction? = null
    private val listeners = MutableStateFlow(emptyMap<String, Set<Query.Listener>>())

    override fun <R> executeQuery(
        identifier: Int?,
        sql: String,
        mapper: (SqlCursor) -> QueryResult<R>,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?
    ): QueryResult<R> = withStatement(sql, binders) { statement -> QueryResult.Value(mapper(StatementCursor(statement)).value) }

    override fun execute(
        identifier: Int?,
        sql: String,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?
    ): QueryResult<Long> = lock.withLock {
        withStatement(sql, binders) { statement -> while (statement.step()) Unit }
        QueryResult.Value(queryLong("SELECT changes()"))
    }

    override fun newTransaction(): QueryResult<Transacter.Transaction> {
        lock.lock()
        try {
            val enclosing = transaction
            if (enclosing == null) run("BEGIN IMMEDIATE")
            return QueryResult.Value(Transaction(enclosing).also { transaction = it })
        } catch (e: Throwable) {
            lock.unlock()
            throw e
        }
    }

    override fun currentTransaction(): Transacter.Transaction? = if (lock.isHeldByCurrentThread) transaction else null

    override fun addListener(vararg queryKeys: String, listener: Query.Listener) =
        listeners.update { current -> current + queryKeys.associateWith { key -> current[key].orEmpty() + listener } }

    override fun removeListener(vararg queryKeys: String, listener: Query.Listener) =
        listeners.update { current -> current + queryKeys.associateWith { key -> current[key].orEmpty() - listener } }

    override fun notifyListeners(vararg queryKeys: String) {
        val current = listeners.value
        queryKeys.flatMapTo(linkedSetOf()) { key -> current[key].orEmpty() }.forEach(Query.Listener::queryResultsChanged)
    }

    override fun close() = lock.withLock { connection.close() }

    private fun <R> withStatement(sql: String, binders: (SqlPreparedStatement.() -> Unit)?, block: (SQLiteStatement) -> R): R =
        lock.withLock {
            connection.prepare(sql).use { statement ->
                binders?.invoke(StatementBinder(statement))
                block(statement)
            }
        }

    private fun run(sql: String) = withStatement(sql, binders = null) { statement -> statement.step() }

    private fun queryLong(sql: String): Long = withStatement(sql, binders = null) { statement ->
        statement.step()
        statement.getLong(0)
    }

    private fun prepareSchema(schema: SqlSchema<QueryResult.Value<Unit>>) {
        object : TransacterImpl(this) {}.transaction {
            val version = queryLong("PRAGMA user_version")
            check(version <= schema.version) { "The database has version $version, newer than ${schema.version}" }
            if (version == 0L) {
                schema.create(this@SqliteConnectionDriver)
            } else {
                schema.migrate(this@SqliteConnectionDriver, version, schema.version)
            }
            run("PRAGMA user_version = ${schema.version}")
        }
    }

    private inner class Transaction(override val enclosingTransaction: Transaction?) : Transacter.Transaction() {
        override fun endTransaction(successful: Boolean): QueryResult<Unit> {
            try {
                if (enclosingTransaction == null) finish(successful)
            } finally {
                transaction = enclosingTransaction
                lock.unlock()
            }
            return QueryResult.Unit
        }

        private fun finish(successful: Boolean) {
            try {
                if (successful) run("COMMIT")
            } finally {
                // A failed COMMIT leaves the transaction open, a severe error may have already rolled it back
                if (connection.inTransaction()) run("ROLLBACK")
            }
        }
    }

    companion object {
        /** Creates or migrates the database. On a failure the connection is closed and the file is left as it was. */
        fun open(driver: SQLiteDriver, file: File, schema: SqlSchema<QueryResult.Value<Unit>>): SqliteConnectionDriver {
            val connection = driver.open(file.path)
            try {
                return SqliteConnectionDriver(connection).apply { prepareSchema(schema) }
            } catch (e: Throwable) {
                connection.close()
                throw e
            }
        }
    }
}

private class StatementBinder(private val statement: SQLiteStatement) : SqlPreparedStatement {
    override fun bindBytes(index: Int, bytes: ByteArray?) = bind(index, bytes, statement::bindBlob)

    override fun bindLong(index: Int, long: Long?) = bind(index, long, statement::bindLong)

    override fun bindDouble(index: Int, double: Double?) = bind(index, double, statement::bindDouble)

    override fun bindString(index: Int, string: String?) = bind(index, string, statement::bindText)

    override fun bindBoolean(index: Int, boolean: Boolean?) = bindLong(index, boolean?.let { if (it) 1L else 0L })

    private fun <T : Any> bind(index: Int, value: T?, bindValue: (Int, T) -> Unit) =
        if (value == null) statement.bindNull(index + 1) else bindValue(index + 1, value)
}

private class StatementCursor(private val statement: SQLiteStatement) : SqlCursor {
    override fun next(): QueryResult<Boolean> = QueryResult.Value(statement.step())

    override fun getString(index: Int): String? = get(index, statement::getText)

    override fun getLong(index: Int): Long? = get(index, statement::getLong)

    override fun getBytes(index: Int): ByteArray? = get(index, statement::getBlob)

    override fun getDouble(index: Int): Double? = get(index, statement::getDouble)

    override fun getBoolean(index: Int): Boolean? = getLong(index)?.let { it == 1L }

    private fun <T> get(index: Int, getValue: (Int) -> T): T? = if (statement.isNull(index)) null else getValue(index)
}

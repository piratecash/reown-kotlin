package com.reown.android.internal.common.storage

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.cash.sqldelight.Query
import app.cash.sqldelight.TransacterImpl
import app.cash.sqldelight.db.AfterVersion
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import com.reown.android.internal.common.storage.key_chain.DatabaseKeyStore
import com.reown.android.sdk.core.AndroidCoreDatabase
import com.reown.android.sdk.storage.data.dao.IdentitiesQueries
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread

class SqliteConnectionDriverTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val opened = mutableListOf<SqlDriver>()
    private val file by lazy { File(folder.root, "test.db") }
    private val driver by lazy { open(DatabaseKeyStore.Schema) }
    private val transacter by lazy { object : TransacterImpl(driver) {} }

    @After
    fun tearDown() = opened.forEach(SqlDriver::close)

    @Test
    fun open_newFile_createsCurrentSchema() {
        val driver = open(AndroidCoreDatabase.Schema)

        assertEquals(AndroidCoreDatabase.Schema.version.toString(), driver.query("PRAGMA user_version").single())
        assertTrue("Pairing" in driver.tables())
    }

    @Test
    fun open_everySnapshot_migratesToCurrentSchema() {
        val expected = open(AndroidCoreDatabase.Schema).columns()
        val snapshots = requireNotNull(File("src/commonMain/sqldelight/databases").listFiles())
        assertTrue(snapshots.size > 5)

        snapshots.forEach { snapshot ->
            val copy = snapshot.copyTo(File(folder.root, "snapshot-${snapshot.name}"))
            setVersion(copy, snapshot.nameWithoutExtension.toLong())

            val migrated = open(AndroidCoreDatabase.Schema, copy)

            assertEquals(snapshot.name, expected, migrated.columns())
            assertEquals(AndroidCoreDatabase.Schema.version.toString(), migrated.query("PRAGMA user_version").single())
        }
    }

    @Test
    fun open_migratedFileAgain_keepsRows() {
        driver.insert("a")
        driver.close()

        assertEquals(listOf("a"), open(DatabaseKeyStore.Schema).tags())
    }

    @Test
    fun open_corruptedFile_throwsAndKeepsFile() {
        val content = ByteArray(8192) { index -> (index * 31).toByte() }
        file.writeBytes(content)

        assertThrows(Exception::class.java) { open(DatabaseKeyStore.Schema) }

        assertArrayEquals(content, file.readBytes())
    }

    @Test
    fun open_newerVersion_throwsAndKeepsRows() {
        driver.insert("a")
        driver.close()
        setVersion(file, 2)

        assertThrows(IllegalStateException::class.java) { open(DatabaseKeyStore.Schema) }

        setVersion(file, 1)
        assertEquals(listOf("a"), open(DatabaseKeyStore.Schema).tags())
    }

    @Test
    fun open_migrationFails_rollsBackAndKeepsVersion() {
        driver.insert("a")
        driver.close()

        assertThrows(Exception::class.java) { open(BrokenMigration) }

        assertEquals(listOf("a"), open(DatabaseKeyStore.Schema).tags())
    }

    @Test
    fun transaction_completed_commitsToDisk() {
        transacter.transaction {
            driver.insert("a")
            driver.insert("b")
        }

        assertEquals(listOf("a", "b"), open(DatabaseKeyStore.Schema).tags())
    }

    @Test
    fun transaction_rollback_discardsChanges() {
        transacter.transaction {
            driver.insert("a")
            rollback()
        }

        assertEquals(emptyList<String>(), driver.tags())
        assertNull(driver.currentTransaction())
    }

    @Test
    fun transaction_bodyThrows_discardsChangesAndRethrows() {
        assertThrows(IllegalStateException::class.java) {
            transacter.transaction {
                driver.insert("a")
                error("failure")
            }
        }

        assertEquals(emptyList<String>(), driver.tags())
    }

    @Test
    fun transaction_nestedCompletes_commitsBoth() {
        transacter.transaction {
            driver.insert("outer")
            transaction { driver.insert("nested") }
        }

        assertEquals(listOf("nested", "outer"), driver.tags())
    }

    @Test
    fun transaction_nestedRollback_discardsEverything() {
        runCatching {
            transacter.transaction {
                driver.insert("outer")
                transaction {
                    driver.insert("nested")
                    rollback()
                }
            }
        }

        assertEquals(emptyList<String>(), driver.tags())
        assertNull(driver.currentTransaction())
    }

    @Test
    fun transaction_commitFails_throwsAndLeavesDriverUsable() {
        driver.execute(null, "PRAGMA foreign_keys = ON", 0)
        driver.execute(null, "CREATE TABLE child (tag TEXT REFERENCES keys(tag) DEFERRABLE INITIALLY DEFERRED)", 0)

        assertThrows(Exception::class.java) {
            transacter.transaction { driver.execute(null, "INSERT INTO child VALUES ('missing')", 0) }
        }

        assertEquals(emptyList<String>(), driver.query("SELECT tag FROM child"))
        transacter.transaction { driver.insert("a") }
        assertEquals(listOf("a"), runInThread { driver.tags() })
    }

    @Test
    fun listener_transaction_notifiedOnceAfterCommitOnly() {
        val driver = open(AndroidCoreDatabase.Schema)
        val identities = IdentitiesQueries(driver)
        val seen = mutableListOf<Boolean>()
        identities.getAccountIdByIdentity("identity").addListener { seen += driver.currentTransaction() == null }

        identities.transaction {
            identities.insertOrAbortIdentity("identity", "account", null, true)
            identities.insertOrAbortIdentity("identity2", "account", null, true)
            assertEquals(emptyList<Boolean>(), seen)
        }
        assertEquals(listOf(true), seen)

        identities.transaction {
            identities.insertOrAbortIdentity("identity3", "account", null, true)
            rollback()
        }
        assertEquals(listOf(true), seen)
    }

    @Test
    fun removeListener_afterwards_isNotNotified() {
        var notified = 0
        val listener = Query.Listener { notified++ }
        driver.addListener("a", "b", listener = listener)
        driver.notifyListeners("a", "b")
        driver.removeListener("a", "b", listener = listener)
        driver.notifyListeners("a", "b")

        assertEquals(1, notified)
    }

    @Test
    fun execute_updatedRows_areReturned() {
        driver.insert("a")
        driver.insert("b")

        assertEquals(2L, driver.execute(null, "UPDATE keys SET value = 'x'", 0).value)
        assertEquals(0L, driver.execute(null, "DELETE FROM keys WHERE tag = 'missing'", 0).value)
    }

    @Test
    fun transaction_twoThreadsIncrement_loseNoUpdate() {
        driver.insert("counter", "0")

        List(2) {
            thread {
                repeat(200) {
                    transacter.transaction {
                        val value = driver.query("SELECT value FROM keys").single().toInt()
                        driver.execute(null, "UPDATE keys SET value = '${value + 1}'", 0)
                    }
                }
            }
        }.forEach(Thread::join)

        assertEquals("400", driver.query("SELECT value FROM keys").single())
    }

    @Test
    fun query_duringTransactionOfAnotherThread_waitsAndDoesNotSeeUncommittedRows() {
        val inserted = CountDownLatch(1)
        var tags: List<String>? = null
        val reader = Thread {
            inserted.await()
            assertNull(driver.currentTransaction())
            tags = driver.tags()
        }

        transacter.transaction {
            driver.insert("a")
            reader.start()
            inserted.countDown()
            while (reader.isAlive && (reader.state != Thread.State.WAITING || !reader.isWaitingForDriver())) Thread.sleep(5)
            assertNull(tags)
            rollback()
        }
        reader.join()

        assertEquals(emptyList<String>(), tags)
    }

    private fun Thread.isWaitingForDriver() = stackTrace.any { frame -> frame.className == SqliteConnectionDriver::class.java.name }

    private fun open(schema: SqlSchema<QueryResult.Value<Unit>>, file: File = this.file): SqlDriver =
        SqliteConnectionDriver.open(BundledSQLiteDriver(), file, schema).also(opened::add)

    private fun setVersion(file: File, version: Long) = BundledSQLiteDriver().open(file.path).use { connection ->
        connection.prepare("PRAGMA user_version = $version").use { statement -> statement.step() }
    }

    private fun <T> runInThread(block: () -> T): T {
        var result: Result<T>? = null
        thread { result = runCatching(block) }.join()
        return checkNotNull(result).getOrThrow()
    }

    private fun SqlDriver.insert(tag: String, value: String = "value") {
        execute(null, "INSERT INTO keys VALUES (?, ?)", 2) {
            bindString(0, tag)
            bindString(1, value)
        }
    }

    private fun SqlDriver.tags() = query("SELECT tag FROM keys ORDER BY tag")

    private fun SqlDriver.tables() = query("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' AND name != 'android_metadata' ORDER BY name")

    private fun SqlDriver.columns() = tables().associateWith { table ->
        query("SELECT name || ' ' || type || ' ' || \"notnull\" || ' ' || pk FROM pragma_table_info('$table') ORDER BY name")
    }

    private fun SqlDriver.query(sql: String): List<String> = executeQuery(
        identifier = null,
        sql = sql,
        mapper = { cursor -> QueryResult.Value(buildList { while (cursor.next().value) add(cursor.getString(0).orEmpty()) }) },
        parameters = 0
    ).value

    private object BrokenMigration : SqlSchema<QueryResult.Value<Unit>> by DatabaseKeyStore.Schema {
        override val version: Long = 2

        override fun migrate(driver: SqlDriver, oldVersion: Long, newVersion: Long, vararg callbacks: AfterVersion): QueryResult.Value<Unit> {
            driver.execute(null, "DROP TABLE keys", 0)
            driver.execute(null, "INSERT INTO missing VALUES (1)", 0)
            return QueryResult.Unit
        }
    }
}

package com.reown.sign

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.reown.android.Core
import com.reown.android.CoreProtocol
import com.reown.android.DesktopPlatform
import com.reown.android.internal.common.di.DatabaseConfig
import com.reown.android.internal.common.wcKoinApp
import com.reown.sign.client.Sign
import com.reown.sign.client.SignProtocol
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.koin.core.KoinApplication
import java.io.File

class DesktopSignInitializationTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var directory: File
    private val database get() = File(directory, DatabaseConfig().SIGN_SDK_DB_NAME)
    private val errors = mutableListOf<Throwable>()

    @Before
    fun setUp() {
        wcKoinApp = KoinApplication.init()
        directory = folder.root
    }

    @Test
    fun initialize_newDirectory_createsCurrentSchema() {
        val sign = start()

        assertEquals(emptyList<Throwable>(), errors)
        assertTrue(sign.getListOfActiveSessions().isEmpty())
        assertEquals(SignDatabase.Schema.version, databaseVersion())
    }

    @Test
    fun initialize_everySnapshot_migratesToCurrentSchema() {
        val snapshots = requireNotNull(File("src/commonMain/sqldelight/databases").listFiles())
        assertTrue(snapshots.size > 5)

        snapshots.forEach { snapshot ->
            wcKoinApp = KoinApplication.init()
            // The previous SDK instance has no shutdown and still uses its files
            directory = folder.newFolder()
            snapshot.copyTo(database)
            onDatabase("PRAGMA user_version = ${snapshot.nameWithoutExtension}") {}

            val sign = start()

            assertEquals(snapshot.name, emptyList<Throwable>(), errors)
            assertTrue(sign.getListOfActiveSessions().isEmpty())
            assertEquals(snapshot.name, SignDatabase.Schema.version, databaseVersion())
        }
    }

    @Test
    fun initialize_corruptedDatabase_reportsErrorKeepsFileAndStaysUninitialized() {
        val content = ByteArray(8192) { index -> (index * 31).toByte() }
        database.writeBytes(content)

        val sign = start()

        assertEquals(1, errors.size)
        assertArrayEquals(content, database.readBytes())
        assertThrows(IllegalStateException::class.java) { sign.getListOfActiveSessions() }
    }

    private fun start(): SignProtocol {
        val core = CoreProtocol(wcKoinApp)
        core.initialize(
            platform = DesktopPlatform(directory, BundledSQLiteDriver(), applicationId = "cash.p.test", userAgentOs = "test-os"),
            metaData = Core.Model.AppMetaData(name = "name", description = "", url = "https://p.cash", icons = emptyList(), redirect = null),
            relayServerUrl = "ws://127.0.0.1:1?projectId=project",
            telemetryEnabled = false,
            onError = {}
        )
        return SignProtocol(wcKoinApp).apply {
            initialize(Sign.Params.Init(core), onSuccess = {}, onError = { error -> errors += error.throwable })
        }
    }

    private fun databaseVersion(): Long {
        var version = 0L
        onDatabase("PRAGMA user_version") { value -> version = value }
        return version
    }

    private fun onDatabase(sql: String, onRow: (Long) -> Unit) = BundledSQLiteDriver().open(database.path).use { connection ->
        connection.prepare(sql).use { statement -> while (statement.step()) onRow(statement.getLong(0)) }
    }
}

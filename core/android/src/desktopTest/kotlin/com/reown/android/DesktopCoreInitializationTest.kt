package com.reown.android

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.cash.sqldelight.db.SqlDriver
import com.reown.android.di.AndroidBuildVariantDITags
import com.reown.android.di.KEYS_DB_NAME
import com.reown.android.internal.common.di.AndroidCommonDITags
import com.reown.android.internal.common.di.DatabaseConfig
import com.reown.android.internal.common.model.type.RelayJsonRpcInteractorInterface
import com.reown.android.internal.common.wcKoinApp
import com.reown.android.relay.WSSConnectionState
import com.reown.foundation.common.model.Topic
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.koin.core.KoinApplication
import org.koin.core.qualifier.named
import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

class DesktopCoreInitializationTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Before
    fun setUp() {
        wcKoinApp = KoinApplication.init()
    }

    @Test
    fun initialize_newDirectory_createsBothDatabases() {
        val core = start()

        assertTrue(core.Pairing.getPairings().isEmpty())
        assertEquals(setOf(KEYS_DB_NAME, CORE_DB_NAME), databaseFiles())
        assertTrue(clientId().isNotEmpty())
    }

    @Test
    fun initialize_secondStartInTheSameDirectory_keepsClientId() {
        start()
        val first = clientId()
        wcKoinApp.koin.get<SqlDriver>(named(AndroidBuildVariantDITags.ANDROID_CORE_DATABASE_DRIVER)).close()

        wcKoinApp = KoinApplication.init()
        start()

        assertEquals(first, clientId())
    }

    @Test
    fun initialize_corruptedCoreDatabase_throwsAndKeepsFile() = assertCorruptedFileIsKept(CORE_DB_NAME)

    @Test
    fun initialize_corruptedKeysDatabase_throwsAndKeepsFile() = assertCorruptedFileIsKept(KEYS_DB_NAME)

    @Test
    fun initialize_missingDirectory_throws() {
        assertThrows(Exception::class.java) { start(directory = File(folder.root, "missing")) }
    }

    @Test
    fun initialize_urlWithoutProjectId_throwsBeforeTouchingStorage() {
        assertThrows(IllegalArgumentException::class.java) { start(relayServerUrl = "ws://127.0.0.1:1") }

        assertEquals(emptySet<String>(), databaseFiles())
    }

    @Test
    fun relay_connectionLostAfterSubscription_connectsAgain() {
        val sockets = LinkedBlockingQueue<WebSocket>()
        MockWebServer().use { server ->
            repeat(2) {
                server.enqueue(MockResponse().withWebSocketUpgrade(object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        sockets += webSocket
                    }
                }))
            }
            val core = start(relayServerUrl = "ws://127.0.0.1:${server.port}?projectId=project")

            wcKoinApp.koin.get<RelayJsonRpcInteractorInterface>().subscribe(Topic("topic"))
            core.awaitConnection { it is WSSConnectionState.Connected }
            val url = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS)?.requestUrl)
            assertEquals("project", url.queryParameter("projectId"))
            assertEquals("cash.p.test", url.queryParameter("packageName"))
            assertEquals("wc-2/reown-kotlin-1.4.8/test-os", url.queryParameter("ua"))
            assertEquals(3, checkNotNull(url.queryParameter("auth")).split(".").size)

            checkNotNull(sockets.poll(5, TimeUnit.SECONDS)).close(1012, "restart")
            assertTrue(checkNotNull(server.takeRequest(10, TimeUnit.SECONDS)).path.orEmpty().contains("auth="))
            core.awaitConnection { it is WSSConnectionState.Connected }
            checkNotNull(sockets.poll(5, TimeUnit.SECONDS)).close(1000, null)
        }
    }

    private fun CoreProtocol.awaitConnection(predicate: (WSSConnectionState) -> Boolean) = runBlocking {
        withTimeout(10_000) { Relay.wssConnectionState.first(predicate) }
    }

    private fun assertCorruptedFileIsKept(name: String) {
        val content = ByteArray(8192) { index -> (index * 31).toByte() }
        File(folder.root, name).writeBytes(content)

        assertThrows(Exception::class.java) { start() }

        assertArrayEquals(content, File(folder.root, name).readBytes())
        assertNull("nothing is registered", wcKoinApp.koin.getOrNull<DesktopPlatform>())
    }

    private fun start(relayServerUrl: String = "ws://127.0.0.1:1?projectId=project", directory: File = folder.root): CoreProtocol =
        CoreProtocol(wcKoinApp).apply {
            initialize(
                platform = DesktopPlatform(directory, BundledSQLiteDriver(), applicationId = "cash.p.test", userAgentOs = "test-os"),
                metaData = Core.Model.AppMetaData(name = "name", description = "", url = "https://p.cash", icons = emptyList(), redirect = null),
                relayServerUrl = relayServerUrl,
                telemetryEnabled = false,
                onError = {}
            )
        }

    private fun clientId(): String = wcKoinApp.koin.get(named(AndroidCommonDITags.CLIENT_ID))

    private fun databaseFiles() = folder.root.list().orEmpty().filter { it.endsWith(".db") }.toSet()

    private companion object {
        val CORE_DB_NAME = DatabaseConfig().ANDROID_CORE_DB_NAME
    }
}

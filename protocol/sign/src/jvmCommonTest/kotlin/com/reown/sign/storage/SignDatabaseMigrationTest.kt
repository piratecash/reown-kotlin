package com.reown.sign.storage

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.reown.android.internal.common.model.TransportType
import com.reown.foundation.common.model.Topic
import com.reown.sign.SignDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

internal class SignDatabaseMigrationTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun migrate_version13WithSession_keepsSessionWithoutOwner() {
        val database = File("src/commonMain/sqldelight/databases/13.db").copyTo(folder.newFile("sign.db"), overwrite = true)
        val driver = JdbcSqliteDriver("jdbc:sqlite:${database.path}")
        driver.execute(
            null,
            """INSERT INTO SessionDao(topic, pairingTopic, expiry, relay_protocol, self_participant, peer_participant, is_acknowledged, properties, transport_type)
                VALUES ('topic', 'pairing', 1700000000, 'irn', 'self', 'peer', 1, 'key=value', 'RELAY')""",
            0
        )
        driver.execute(null, "INSERT INTO NamespaceDao(session_id, key, accounts, methods, events, request_id) VALUES (1, 'eip155', 'eip155:1:0x1', 'personal_sign', '', 1)", 0)

        SignDatabase.Schema.migrate(driver, 13, 14)

        val storage = InMemoryStorage(driver)
        // The JDBC driver keeps one connection for nested queries only inside a transaction
        storage.koin.get<SignDatabase>().transaction {
            val session = checkNotNull(storage.storedSession(Topic("topic")))
            assertNull(session.ownerAccountId)
            assertEquals("pairing", session.pairingTopic)
            assertEquals(1700000000L, session.expiry.seconds)
            assertEquals("self", session.selfPublicKey.keyAsHex)
            assertEquals(mapOf("key" to "value"), session.properties)
            assertEquals(TransportType.RELAY, session.transportType)
            assertEquals(listOf("eip155:1:0x1"), session.sessionNamespaces["eip155"]?.accounts)
            assertEquals(true, session.isAcknowledged)

            storage.sessions.setSessionOwner(session.topic, "account")
            assertEquals("account", storage.storedSession(session.topic)?.ownerAccountId)
        }
    }
}

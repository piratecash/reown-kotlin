package com.reown.android.internal.common.storage.key_chain

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.cash.sqldelight.db.SqlDriver
import com.reown.android.internal.common.storage.SqliteConnectionDriver
import com.reown.foundation.common.model.PrivateKey
import com.reown.foundation.common.model.PublicKey
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DatabaseKeyStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val opened = mutableListOf<SqlDriver>()
    private val driver by lazy { open() }
    private val keyStore by lazy { DatabaseKeyStore(driver) }

    @After
    fun tearDown() = opened.forEach(SqlDriver::close)

    @Test
    fun keys_reopenedStore_areTheSame() {
        keyStore.setKey("key", PublicKey("0a0b"))
        keyStore.setKeys("pair", PublicKey("01".repeat(32)), PrivateKey("02".repeat(32)))
        keyStore.setKey("key", PublicKey("0c0d"))
        keyStore.clientId = "did:key:client"
        driver.close()

        val reopened = DatabaseKeyStore(open())

        assertEquals("0c0d", reopened.getKey("key"))
        assertEquals("01".repeat(32) to "02".repeat(32), reopened.getKeys("pair"))
        assertEquals("did:key:client", reopened.clientId)
        assertTrue(reopened.checkKeys("pair"))
    }

    @Test
    fun getKeys_missingTag_returnsNull() {
        assertNull(keyStore.getKey("missing"))
        assertNull(keyStore.getKeys("missing"))
        assertNull(keyStore.clientId)
        assertFalse(keyStore.checkKeys("missing"))
    }

    @Test
    fun deleteKeysDurably_existingAndMissingTags_removesFromDisk() {
        keyStore.setKey("a", PublicKey("0a"))
        keyStore.setKey("b", PublicKey("0b"))
        keyStore.setKey("c", PublicKey("0c"))

        keyStore.deleteKeysDurably(listOf("a", "missing", "b"))

        // Another connection sees only what is on disk
        val fromDisk = DatabaseKeyStore(open())
        assertFalse(fromDisk.checkKeys("a"))
        assertFalse(fromDisk.checkKeys("b"))
        assertTrue(fromDisk.checkKeys("c"))
    }

    @Test
    fun deleteKeysDurably_oneDeletionFails_throwsAndKeepsAll() {
        keyStore.setKey("a", PublicKey("0a"))
        keyStore.setKey("b", PublicKey("0b"))
        driver.execute(null, "CREATE TRIGGER keep BEFORE DELETE ON keys WHEN old.tag = 'b' BEGIN SELECT RAISE(ABORT, 'kept'); END", 0)

        assertThrows(Exception::class.java) { keyStore.deleteKeysDurably(listOf("a", "b")) }

        assertTrue(keyStore.checkKeys("a"))
        assertTrue(keyStore.checkKeys("b"))
    }

    private fun open(): SqlDriver =
        SqliteConnectionDriver.open(BundledSQLiteDriver(), File(folder.root, "keys.db"), DatabaseKeyStore.Schema).also(opened::add)
}

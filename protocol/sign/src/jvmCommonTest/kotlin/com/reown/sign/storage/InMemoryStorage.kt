package com.reown.sign.storage

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.reown.android.di.AndroidBuildVariantDITags
import com.reown.android.internal.common.crypto.kmr.KeyManagementRepository
import com.reown.android.internal.common.di.AndroidCommonDITags
import com.reown.android.internal.common.di.baseStorageModule
import com.reown.android.internal.common.di.keyManagementModule
import com.reown.android.internal.common.model.AppMetaData
import com.reown.android.internal.common.model.Expiry
import com.reown.android.internal.common.model.Namespace
import com.reown.android.internal.common.model.TransportType
import com.reown.android.internal.common.scope
import com.reown.android.internal.common.storage.key_chain.KeyStore
import com.reown.android.internal.utils.dayInSeconds
import com.reown.android.sdk.core.AndroidCoreDatabase
import com.reown.foundation.common.model.Key
import com.reown.foundation.common.model.PublicKey
import com.reown.foundation.common.model.Topic
import com.reown.foundation.util.Logger
import com.reown.sign.SignDatabase
import com.reown.sign.common.model.vo.sequence.SessionVO
import com.reown.sign.di.createSignDB
import com.reown.sign.storage.sequence.SessionStorageRepository
import com.reown.util.bytesToHex
import com.reown.util.randomBytes
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.koin.core.qualifier.named
import org.koin.dsl.koinApplication
import org.koin.dsl.module

private const val SIGN_DB = "sign"

/** The production repositories on top of in-memory SQLite databases and an in-memory key store. */
internal class InMemoryStorage(signDriver: SqlDriver = inMemoryDriver().also { SignDatabase.Schema.create(it) }) {
    val sdkLogger = mockk<Logger>(relaxed = true)
    val keyStore = InMemoryKeyStore()

    val koin = koinApplication {
        modules(
            keyManagementModule(),
            baseStorageModule(packageName = "test"),
            module {
                single<KeyStore> { keyStore }
                single<Logger> { sdkLogger }
                single<Logger>(named(AndroidCommonDITags.LOGGER)) { sdkLogger }
                single<SqlDriver>(named(AndroidBuildVariantDITags.ANDROID_CORE_DATABASE_DRIVER)) {
                    inMemoryDriver().also { AndroidCoreDatabase.Schema.create(it) }
                }
                single(named(SIGN_DB)) { signDriver }
                single { createSignDB(SIGN_DB) }
            }
        )
    }.koin

    val crypto: KeyManagementRepository = koin.get()
    val sessions = with(koin.get<SignDatabase>()) {
        SessionStorageRepository(sessionDaoQueries, namespaceDaoQueries, proposalNamespaceDaoQueries, optionalNamespaceDaoQueries, tempNamespaceDaoQueries)
    }

    init {
        // The core module checks the database in the SDK scope: run it in place, an in-memory SQLite has a single connection
        val sdkScope = scope
        scope = CoroutineScope(Dispatchers.Unconfined)
        try {
            koin.get<AndroidCoreDatabase>(named(AndroidBuildVariantDITags.ANDROID_CORE_DATABASE))
        } finally {
            scope = sdkScope
        }
    }

    fun insertSession(ownerAccountId: String?, isAcknowledged: Boolean): SessionVO {
        val self = crypto.generateAndStoreX25519KeyPair()
        val peer = PublicKey(randomBytes(32).bytesToHex())
        val session = SessionVO(
            topic = crypto.generateTopicFromKeyAgreement(self, peer),
            expiry = Expiry(System.currentTimeMillis() / 1000 + dayInSeconds),
            relayProtocol = "irn",
            relayData = null,
            controllerKey = self,
            selfPublicKey = self,
            selfAppMetaData = AppMetaData(description = "", icons = emptyList(), name = "wallet"),
            peerPublicKey = peer,
            peerAppMetaData = null,
            sessionNamespaces = mapOf("eip155" to Namespace.Session(listOf("eip155:1"), listOf("eip155:1:0x1"), listOf("personal_sign"), emptyList())),
            requiredNamespaces = emptyMap(),
            optionalNamespaces = emptyMap(),
            properties = null,
            scopedProperties = null,
            isAcknowledged = isAcknowledged,
            pairingTopic = "pairing",
            transportType = TransportType.RELAY,
            ownerAccountId = ownerAccountId
        )
        sessions.insertSession(session, requestId = 1)
        return session
    }

    fun storedSession(topic: Topic): SessionVO? = sessions.getListOfSessionVOsWithoutMetadata().find { session -> session.topic == topic }
}

internal fun inMemoryDriver() = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)

internal class InMemoryKeyStore : KeyStore {
    private val entries = mutableMapOf<String, List<String>>()
    var undeletableTag: String? = null
    val tags: Set<String> get() = entries.keys.toSet()

    override fun getKey(tag: String): String? = entries[tag]?.first()

    override fun setKey(tag: String, key: Key) {
        entries[tag] = listOf(key.keyAsHex)
    }

    override fun getKeys(tag: String): Pair<String, String>? = entries[tag]?.let { (first, second) -> first to second }

    override fun setKeys(tag: String, key1: Key, key2: Key) {
        entries[tag] = listOf(key1.keyAsHex, key2.keyAsHex)
    }

    override fun deleteKeys(tag: String) {
        entries.remove(tag)
    }

    override fun deleteKeysDurably(tags: List<String>) {
        check(undeletableTag !in tags) { "Key store failure" }
        tags.forEach(entries::remove)
    }

    override fun checkKeys(tag: String): Boolean = tag in entries
}

package com.reown.android.di

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import com.reown.android.DesktopPlatform
import com.reown.android.internal.common.di.DatabaseConfig
import com.reown.android.internal.common.di.baseStorageModule
import com.reown.android.internal.common.di.keyManagementModule
import com.reown.android.internal.common.jwt.clientid.ClientIdStore
import com.reown.android.internal.common.storage.SqliteConnectionDriver
import com.reown.android.internal.common.storage.key_chain.DatabaseKeyStore
import com.reown.android.internal.common.storage.key_chain.KeyStore
import com.reown.android.sdk.core.AndroidCoreDatabase
import com.reown.foundation.crypto.data.repository.BaseClientIdJwtRepository.Companion.CLIENT_ID_KEYPAIR_TAG
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.binds
import org.koin.dsl.module
import java.io.File

internal const val KEYS_DB_NAME = "WalletConnectKeys.db"

/** The key and core databases, opened, migrated and read once before the SDK starts. */
internal class DesktopStorage private constructor(private val keysDriver: SqlDriver, private val coreDriver: SqlDriver) : AutoCloseable {
    private val keyStore = DatabaseKeyStore(keysDriver)

    fun cryptoModule(): Module = module {
        includes(keyManagementModule())
        single { keyStore } binds arrayOf(KeyStore::class, ClientIdStore::class)
    }

    fun coreModule(packageName: String): Module = module {
        includes(baseStorageModule(packageName = packageName))
        single<SqlDriver>(named(AndroidBuildVariantDITags.ANDROID_CORE_DATABASE_DRIVER)) { coreDriver }
    }

    override fun close() {
        keysDriver.use { coreDriver.close() }
    }

    companion object {
        fun open(platform: DesktopPlatform): DesktopStorage {
            val keysDriver = platform.openDatabase(KEYS_DB_NAME, DatabaseKeyStore.Schema)
            try {
                DatabaseKeyStore(keysDriver).getKeys(CLIENT_ID_KEYPAIR_TAG)
                return DesktopStorage(keysDriver, platform.openDatabase(DatabaseConfig().ANDROID_CORE_DB_NAME, AndroidCoreDatabase.Schema))
            } catch (e: Throwable) {
                keysDriver.close()
                throw e
            }
        }
    }
}

actual fun sdkBaseStorageModule(databaseSchema: SqlSchema<QueryResult.Value<Unit>>, databaseName: String): Module = module {
    single<SqlDriver>(named(databaseName)) { get<DesktopPlatform>().openDatabase(databaseName, databaseSchema) }
}

private fun DesktopPlatform.openDatabase(name: String, schema: SqlSchema<QueryResult.Value<Unit>>): SqlDriver =
    SqliteConnectionDriver.open(databaseDriver, File(storageDirectory, name), schema)

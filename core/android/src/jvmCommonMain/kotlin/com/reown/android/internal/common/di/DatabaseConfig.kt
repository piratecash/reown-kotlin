package com.reown.android.internal.common.di

import com.reown.utils.Empty
import org.koin.core.scope.Scope

@Suppress("PropertyName")
class DatabaseConfig(private val storagePrefix: String = String.Empty) {
    val ANDROID_CORE_DB_NAME
        get() = storagePrefix + "WalletConnectAndroidCore.db"

    val SIGN_SDK_DB_NAME
        get() = storagePrefix + "WalletConnectV2.db"

    val NOTIFY_SDK_DB_NAME
        get() = storagePrefix + "WalletConnectV2_notify.db"

    val dbNames: List<String> = listOf(ANDROID_CORE_DB_NAME, SIGN_SDK_DB_NAME, NOTIFY_SDK_DB_NAME)
}

/** Android recreates a database that cannot be read, desktop reports the failure to the host and keeps the file. */
expect fun <T : Any> Scope.openDatabase(dbName: String, create: () -> T, probe: (T) -> Unit): T

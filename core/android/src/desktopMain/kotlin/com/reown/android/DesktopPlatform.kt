package com.reown.android

import androidx.sqlite.SQLiteDriver
import java.io.File

/**
 * What the desktop host provides instead of an Android `Context`.
 *
 * The SDK never deletes a database file: a failure to open, create, migrate or read one is thrown from
 * `CoreClient.initialize` (core and key databases) or passed to `onError` of the Sign/WalletKit initialization.
 *
 * @param storageDirectory existing directory for the database files
 * @param databaseDriver opened once per database file, one connection each; encryption is up to the driver.
 * Its connections have to implement `inTransaction()`
 * @param applicationId sent to the relay as `packageName`
 * @param userAgentOs OS part of the user agent, for example `macos-15.1`
 */
class DesktopPlatform(
    val storageDirectory: File,
    val databaseDriver: SQLiteDriver,
    val applicationId: String,
    val userAgentOs: String,
)

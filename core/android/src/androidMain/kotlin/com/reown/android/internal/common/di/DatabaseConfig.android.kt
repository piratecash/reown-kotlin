@file:JvmName("DatabaseConfigKt")

package com.reown.android.internal.common.di

import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.core.scope.Scope
import com.reown.android.internal.common.scope as wcScope

fun Scope.deleteDatabase(dbName: String) {
    androidContext().deleteDatabase(dbName)
}

fun Scope.deleteDatabases() {
    androidContext().databaseList().forEach { dbName ->
        if (get<DatabaseConfig>().dbNames.contains(dbName)) {
            deleteDatabase(dbName)
        }
    }
}

actual fun <T : Any> Scope.openDatabase(dbName: String, create: () -> T, probe: (T) -> Unit): T =
    try {
        create().also { database ->
            wcScope.launch {
                try {
                    probe(database)
                } catch (e: Exception) {
                    deleteDatabase(dbName)
                    create()
                }
            }
        }
    } catch (e: Exception) {
        deleteDatabase(dbName)
        create()
    }

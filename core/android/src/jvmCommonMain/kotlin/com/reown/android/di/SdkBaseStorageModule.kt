package com.reown.android.di

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlSchema
import org.koin.core.module.Module

/** Provides the `SqlDriver` named [databaseName]. */
expect fun sdkBaseStorageModule(databaseSchema: SqlSchema<QueryResult.Value<Unit>>, databaseName: String): Module

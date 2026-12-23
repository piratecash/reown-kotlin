package com.reown.android.internal.common.di

import org.koin.core.scope.Scope

actual fun <T : Any> Scope.openDatabase(dbName: String, create: () -> T, probe: (T) -> Unit): T = create().also(probe)

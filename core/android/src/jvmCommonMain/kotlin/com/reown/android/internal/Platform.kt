package com.reown.android.internal

import org.koin.core.module.Module

internal expect val sdkVersion: String

internal expect val isDebugBuild: Boolean

/** 0 turns pings off. */
internal expect val webSocketPingIntervalSeconds: Long

/** Logger, OS part of the user agent, connection lifecycle, connectivity, link mode and installed wallets lookup. */
internal expect fun platformModule(): Module

package com.reown.android.utils

import android.net.Uri

actual typealias PlatformUri = Uri

internal actual fun String.toPlatformUri(): PlatformUri = Uri.parse(this)

internal actual val PlatformUri.schemeName: String? get() = scheme

internal actual val PlatformUri.authorityName: String? get() = authority

internal actual val PlatformUri.hostName: String? get() = host

internal actual fun PlatformUri.queryParameter(name: String): String? = getQueryParameter(name)

internal actual fun PlatformUri.appendQueryParameters(vararg parameters: Pair<String, String>): String =
    parameters.fold(buildUpon()) { builder, (name, value) -> builder.appendQueryParameter(name, value) }.build().toString()

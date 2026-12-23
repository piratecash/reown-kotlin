package com.reown.android.utils

/** `android.net.Uri` on Android, where it is a part of the public API. */
expect abstract class PlatformUri {
    abstract override fun toString(): String
}

internal expect fun String.toPlatformUri(): PlatformUri

internal expect val PlatformUri.schemeName: String?

internal expect val PlatformUri.authorityName: String?

internal expect val PlatformUri.hostName: String?

internal expect fun PlatformUri.queryParameter(name: String): String?

internal expect fun PlatformUri.appendQueryParameters(vararg parameters: Pair<String, String>): String

package com.reown.android.utils

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

actual abstract class PlatformUri internal constructor() {
    internal abstract val uri: URI

    actual abstract override fun toString(): String
}

private data class JavaUri(override val uri: URI) : PlatformUri() {
    override fun toString(): String = uri.toString()
}

internal actual fun String.toPlatformUri(): PlatformUri = JavaUri(URI(this))

internal actual val PlatformUri.schemeName: String? get() = uri.scheme

internal actual val PlatformUri.authorityName: String? get() = uri.authority

internal actual val PlatformUri.hostName: String? get() = uri.host

internal actual fun PlatformUri.queryParameter(name: String): String? =
    uri.rawQuery.orEmpty().split("&")
        .firstOrNull { parameter -> parameter.substringBefore("=").decodeUrl() == name }
        ?.substringAfter("=", missingDelimiterValue = "")
        ?.decodeUrl()

/** Byte-equal to `android.net.Uri.Builder.appendQueryParameter`. */
internal actual fun PlatformUri.appendQueryParameters(vararg parameters: Pair<String, String>): String {
    val added = parameters.joinToString("&") { (name, value) -> "${name.encodeUrl()}=${value.encodeUrl()}" }
    val query = listOfNotNull(uri.rawQuery?.ifEmpty { null }, added).joinToString("&")
    val (base, fragment) = uri.toString().split("#", limit = 2).let { parts -> parts.first() to parts.getOrNull(1) }
    return "${base.substringBefore("?")}?$query" + fragment?.let { "#$it" }.orEmpty()
}

private fun String.decodeUrl(): String = URLDecoder.decode(this, Charsets.UTF_8)

/** `android.net.Uri` keeps `!'()*~` and encodes a space as `%20`. */
private fun String.encodeUrl(): String = URLEncoder.encode(this, Charsets.UTF_8)
    .replace("+", "%20")
    .replace("%21", "!")
    .replace("%27", "'")
    .replace("%28", "(")
    .replace("%29", ")")
    .replace("%7E", "~")

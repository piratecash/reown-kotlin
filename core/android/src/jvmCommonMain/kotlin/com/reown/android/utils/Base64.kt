package com.reown.android.utils

/** Standard alphabet, no padding, no line breaks. */
expect fun ByteArray.encodeBase64WithoutPadding(): String

/** Accepts input with and without padding. */
expect fun String.decodeBase64(): ByteArray

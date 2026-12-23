package com.reown.android.utils

import java.util.Base64

actual fun ByteArray.encodeBase64WithoutPadding(): String = Base64.getEncoder().withoutPadding().encodeToString(this)

/** The MIME decoder skips foreign characters like `android.util.Base64` skips line breaks. */
actual fun String.decodeBase64(): ByteArray = Base64.getMimeDecoder().decode(this)

package com.reown.android.utils

import android.util.Base64

actual fun ByteArray.encodeBase64WithoutPadding(): String = Base64.encodeToString(this, Base64.NO_WRAP or Base64.NO_PADDING)

actual fun String.decodeBase64(): ByteArray = Base64.decode(this, Base64.NO_WRAP)

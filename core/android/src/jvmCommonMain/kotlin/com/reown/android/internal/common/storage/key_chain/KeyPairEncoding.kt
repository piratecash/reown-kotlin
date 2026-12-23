@file:JvmSynthetic

package com.reown.android.internal.common.storage.key_chain

import com.reown.foundation.common.model.Key
import com.reown.util.bytesToHex
import com.reown.util.hexToBytes

internal fun concatKeys(keyA: Key, keyB: Key): String = (keyA.keyAsHex.hexToBytes() + keyB.keyAsHex.hexToBytes()).bytesToHex()

internal fun splitKeys(concatKeys: String): Pair<String, String> {
    val concatKeysByteArray = concatKeys.hexToBytes()
    val keyA = concatKeysByteArray.sliceArray(0 until (concatKeysByteArray.size / 2))
    val keyB = concatKeysByteArray.sliceArray((concatKeysByteArray.size / 2) until concatKeysByteArray.size)

    return keyA.bytesToHex() to keyB.bytesToHex()
}

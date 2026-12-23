package com.reown.android.verify.domain

import com.reown.android.sdk.storage.data.dao.VerifyPublicKeyQueries

class VerifyPublicKeyStorageRepository(private val queries: VerifyPublicKeyQueries) {

    fun upsertPublicKey(publicKey: String, expiresAt: Long) {
        queries.upsertKey(publicKey, expiresAt)
    }

    fun getPublicKey(): Pair<String?, Long?> {
        return queries.getKey().executeAsOneOrNull().run {
            if (this == null) {
                Pair(null, null)
            } else {
                Pair(key, expires_at)
            }
        }
    }
}
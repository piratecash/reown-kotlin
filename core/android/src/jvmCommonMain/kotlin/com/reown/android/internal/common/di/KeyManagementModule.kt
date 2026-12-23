package com.reown.android.internal.common.di

import com.reown.android.internal.common.crypto.codec.ChaChaPolyCodec
import com.reown.android.internal.common.crypto.codec.Codec
import com.reown.android.internal.common.crypto.kmr.BouncyCastleKeyManagementRepository
import com.reown.android.internal.common.crypto.kmr.KeyManagementRepository
import com.reown.android.internal.common.jwt.clientid.ClientIdJwtRepositoryAndroid
import com.reown.foundation.crypto.data.repository.ClientIdJwtRepository
import org.koin.dsl.module

/** Everything that works on top of the platform `KeyStore`. */
@JvmSynthetic
fun keyManagementModule() = module {
    single<ClientIdJwtRepository> { ClientIdJwtRepositoryAndroid(keyChain = get()) }

    single<KeyManagementRepository> { BouncyCastleKeyManagementRepository(keyChain = get()) }

    single<Codec> { ChaChaPolyCodec(keyManagementRepository = get()) }
}

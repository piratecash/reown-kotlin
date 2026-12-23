@file:JvmSynthetic

package com.reown.android.internal.common.jwt.clientid

import com.reown.android.utils.strippedUrl
import com.reown.foundation.crypto.data.repository.ClientIdJwtRepository

internal class GenerateJwtStoreClientIdUseCase(
    private val clientIdJwtRepository: ClientIdJwtRepository,
    private val clientIdStore: ClientIdStore
) {

    operator fun invoke(relayUrl: String): String =
        clientIdJwtRepository.generateJWT(relayUrl.strippedUrl()) { clientId ->
            clientIdStore.clientId = clientId
        }
}
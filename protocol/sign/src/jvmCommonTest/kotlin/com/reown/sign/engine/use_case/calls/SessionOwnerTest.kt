package com.reown.sign.engine.use_case.calls

import com.reown.android.internal.common.JsonRpcResponse
import com.reown.android.internal.common.model.AppMetaData
import com.reown.android.internal.common.model.WCResponse
import com.reown.android.internal.common.model.type.RelayJsonRpcInteractorInterface
import com.reown.android.internal.utils.dayInSeconds
import com.reown.foundation.common.model.PublicKey
import com.reown.foundation.common.model.Topic
import com.reown.sign.common.model.vo.clientsync.session.params.SignParams
import com.reown.sign.engine.model.EngineDO
import com.reown.sign.engine.use_case.responses.OnSessionSettleResponseUseCase
import com.reown.sign.json_rpc.model.JsonRpcMethod
import com.reown.sign.storage.InMemoryStorage
import com.reown.sign.storage.proposal.ProposalStorageRepository
import com.reown.sign.util.proposal
import com.reown.util.bytesToHex
import com.reown.util.randomBytes
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

internal class SessionOwnerTest {
    private val storage = InMemoryStorage()
    private val jsonRpcInteractor = mockk<RelayJsonRpcInteractorInterface>(relaxed = true)
    private val metaData = AppMetaData(description = "", icons = emptyList(), name = "wallet")
    private val namespaces = mapOf(
        "eip155" to EngineDO.Namespace.Session(listOf("eip155:1"), listOf("eip155:1:0x1234556"), listOf("personal_sign"), listOf("chainChanged"))
    )

    @Test
    fun approve_withOwner_storesOwnerOnUnacknowledgedSession() = runTest {
        approve("account")

        val session = storedSession()
        assertFalse(session.isAcknowledged)
        assertEquals("account", session.ownerAccountId)
    }

    @Test
    fun approve_settledExtendedAndUpdated_keepsOwner() = runTest {
        approve("account")
        val topic = storedSession().topic

        settle(topic)
        storage.sessions.extendSession(topic, storedSession().expiry.seconds + dayInSeconds)
        storage.sessions.deleteNamespaceAndInsertNewNamespace(topic.value, emptyMap(), 2)

        val session = storedSession()
        assertTrue(session.isAcknowledged)
        assertEquals("account", session.ownerAccountId)
    }

    private fun storedSession() = storage.sessions.getListOfSessionVOsWithoutMetadata().single()

    private suspend fun approve(ownerAccountId: String) {
        val proposerPublicKey = PublicKey(randomBytes(32).bytesToHex())
        val proposals = mockk<ProposalStorageRepository>(relaxed = true) {
            every { getProposalByKey(proposerPublicKey.keyAsHex) } returns proposal(Topic("pairing"), proposerPublicKey.keyAsHex)
        }
        ApproveSessionUseCase(
            jsonRpcInteractor,
            storage.crypto,
            storage.sessions,
            proposals,
            storage.koin.get(),
            storage.koin.get(),
            metaData,
            mockk(relaxed = true),
            storage.sdkLogger
        ).approve(
            proposerPublicKey.keyAsHex,
            namespaces,
            ownerAccountId = ownerAccountId,
            onSuccess = {},
            onFailure = { error -> throw AssertionError(error) }
        )
    }

    private suspend fun settle(topic: Topic) {
        val params = mockk<SignParams.SessionSettleParams>()
        OnSessionSettleResponseUseCase(storage.sessions, jsonRpcInteractor, storage.koin.get(), storage.crypto, storage.sdkLogger)
            .invoke(WCResponse(topic, JsonRpcMethod.WC_SESSION_SETTLE, JsonRpcResponse.JsonRpcResult(1, result = true), params))
    }
}

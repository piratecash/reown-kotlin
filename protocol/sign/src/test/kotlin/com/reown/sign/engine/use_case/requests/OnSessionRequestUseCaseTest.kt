package com.reown.sign.engine.use_case.requests

import com.reown.android.internal.common.model.TransportType
import com.reown.android.internal.common.model.Validation
import com.reown.android.internal.common.model.WCRequest
import com.reown.android.internal.common.scope
import com.reown.android.internal.common.storage.verify.VerifyContextStorageRepository
import com.reown.android.verify.domain.ResolveAttestationIdUseCase
import com.reown.android.verify.model.VerifyContext
import com.reown.sign.common.model.vo.clientsync.session.params.SignParams
import com.reown.sign.common.model.vo.clientsync.session.payload.SessionRequestVO
import com.reown.sign.engine.sessionRequestEventsQueue
import com.reown.sign.json_rpc.model.JsonRpcMethod
import com.reown.sign.storage.InMemoryStorage
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

internal class OnSessionRequestUseCaseTest {
    private val sdkScope = scope
    private val storage = InMemoryStorage()
    private val verifyContexts: VerifyContextStorageRepository = storage.koin.get()
    private val session = storage.insertSession("account", isAcknowledged = true)
    private val verifyContext = VerifyContext(REQUEST_ID, "https://dapp.example", Validation.VALID, "", null)
    private lateinit var resolveAttestation: (VerifyContext) -> Unit
    private val useCase = OnSessionRequestUseCase(
        jsonRpcInteractor = mockk(relaxed = true),
        sessionStorageRepository = storage.sessions,
        metadataStorageRepository = storage.koin.get(),
        resolveAttestationIdUseCase = mockk<ResolveAttestationIdUseCase> {
            every { this@mockk.invoke(any(), any(), any(), any(), any()) } answers { resolveAttestation = lastArg() }
        },
        verifyContextStorageRepository = verifyContexts,
        insertEventUseCase = mockk(relaxed = true),
        clientId = "client",
        logger = storage.sdkLogger
    )

    @Before
    fun setUp() {
        scope = CoroutineScope(Dispatchers.Unconfined)
        sessionRequestEventsQueue.clear()
    }

    @After
    fun tearDown() {
        sessionRequestEventsQueue.clear()
        scope.cancel()
        scope = sdkScope
    }

    @Test
    fun invoke_attestationResolved_queuesRequest() = runTest {
        receiveRequest()

        resolveAttestation(verifyContext)

        assertEquals(listOf(REQUEST_ID), sessionRequestEventsQueue.map { it.request.request.id })
        assertNotNull(verifyContexts.get(REQUEST_ID))
    }

    @Test
    fun invoke_sessionDeletedWhileResolvingAttestation_dropsRequestAndContext() = runTest {
        receiveRequest()
        storage.sessions.deleteSession(session.topic)

        resolveAttestation(verifyContext)

        assertEquals(emptyList<Long>(), sessionRequestEventsQueue.map { it.request.request.id })
        assertNull(verifyContexts.get(REQUEST_ID))
    }

    @Test
    fun invoke_sessionExpiredWhileResolvingAttestation_keepsSessionForKeyCleanup() = runTest {
        receiveRequest()
        storage.sessions.extendSession(session.topic, expiryInSeconds = 1)

        resolveAttestation(verifyContext)

        assertNotNull(storage.storedSession(session.topic))
    }

    private suspend fun receiveRequest() {
        val params = SignParams.SessionRequestParams(SessionRequestVO("personal_sign", "[]"), "eip155:1")
        verifyContexts.insertOrAbort(verifyContext)
        useCase(WCRequest(session.topic, REQUEST_ID, JsonRpcMethod.WC_SESSION_REQUEST, params, transportType = TransportType.RELAY), params)
    }

    private companion object {
        const val REQUEST_ID = 10L
    }
}

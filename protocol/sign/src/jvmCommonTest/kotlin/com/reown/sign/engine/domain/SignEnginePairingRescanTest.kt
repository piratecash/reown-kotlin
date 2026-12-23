package com.reown.sign.engine.domain

import com.reown.android.internal.common.di.AndroidCommonDITags
import com.reown.android.internal.common.model.TransportType
import com.reown.android.internal.common.model.type.EngineEvent
import com.reown.android.internal.common.scope
import com.reown.android.internal.common.storage.verify.VerifyContextStorageRepository
import com.reown.android.internal.common.wcKoinApp
import com.reown.android.pairing.handler.PairingControllerInterface
import com.reown.foundation.common.model.Topic
import com.reown.sign.common.model.Request
import com.reown.sign.common.model.vo.clientsync.session.params.SignParams
import com.reown.sign.engine.model.EngineDO
import com.reown.sign.engine.use_case.calls.GetPendingAuthenticateRequestUseCaseInterface
import com.reown.sign.json_rpc.model.JsonRpcMethod
import com.reown.sign.storage.proposal.ProposalStorageRepository
import com.reown.sign.util.proposal
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkClass
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.koin.core.qualifier.named
import org.koin.dsl.koinApplication
import org.koin.dsl.module

internal class SignEnginePairingRescanTest {
    private val sdkScope = scope
    private val sdkKoinApp = wcKoinApp
    private val pairingTopic = Topic("pairing")
    private val storedPairings = MutableSharedFlow<Pair<Topic, MutableList<String>>>()

    @Before
    fun setUp() {
        scope = CoroutineScope(Dispatchers.Unconfined)
    }

    @After
    fun tearDown() {
        scope.cancel()
        scope = sdkScope
        wcKoinApp = sdkKoinApp
    }

    @Test
    fun rescanPairing_authenticateDisabled_emitsProposal() = runTest {
        val event = rescanPairing(isAuthenticateEnabled = false).single()

        assertEquals("proposer", (event as EngineDO.SessionProposalEvent).proposal.proposerPublicKey)
    }

    @Test
    fun rescanPairing_authenticateEnabled_emitsAuthenticateRequest() = runTest {
        assertTrue(rescanPairing(isAuthenticateEnabled = true).single() is EngineDO.SessionAuthenticateEvent)
    }

    private suspend fun rescanPairing(isAuthenticateEnabled: Boolean): List<EngineEvent> {
        wcKoinApp = koinApplication()
        val engine = createEngine()
        // Registered after the engine is created, as SignProtocol does
        wcKoinApp.modules(module { single(named(AndroidCommonDITags.ENABLE_AUTHENTICATE)) { isAuthenticateEnabled } })
        val events = mutableListOf<EngineEvent>()
        scope.launch { engine.engineEvent.collect { event -> events.add(event) } }

        storedPairings.emit(pairingTopic to mutableListOf())
        return events
    }

    private fun createEngine(): SignEngine {
        val pairingController = mockk<PairingControllerInterface>(relaxed = true) { every { storedPairingFlow } returns storedPairings }
        val pendingAuthenticateRequests = mockk<GetPendingAuthenticateRequestUseCaseInterface> {
            coEvery { getPendingAuthenticateRequests() } returns listOf(authenticateRequest())
        }
        val proposals = mockk<ProposalStorageRepository>(relaxed = true) {
            every { getProposalByTopic(pairingTopic.value) } returns proposal(pairingTopic, proposerPublicKey = "proposer")
        }
        val verifyContexts = mockk<VerifyContextStorageRepository>()
        coEvery { verifyContexts.get(any()) } returns null
        val collaborators = listOf(pairingController, pendingAuthenticateRequests, proposals, verifyContexts)

        // The engine has about fifty collaborators: the ones this test does not use are relaxed mocks
        val constructor = SignEngine::class.java.constructors.single()
        val arguments = constructor.parameterTypes.map { type -> collaborators.find(type::isInstance) ?: mockkClass(type.kotlin, relaxed = true) }
        return constructor.newInstance(*arguments.toTypedArray()) as SignEngine
    }

    private fun authenticateRequest() = Request<SignParams.SessionAuthenticateParams>(
        id = 2,
        topic = pairingTopic,
        method = JsonRpcMethod.WC_SESSION_AUTHENTICATE,
        chainId = null,
        params = mockk(relaxed = true),
        transportType = TransportType.RELAY
    )
}

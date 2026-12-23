package com.reown.sign.engine.use_case.calls

import com.reown.android.internal.common.model.AppMetaData
import com.reown.android.internal.common.model.AppMetaDataType
import com.reown.android.internal.common.model.TransportType
import com.reown.android.internal.common.model.Validation
import com.reown.android.internal.common.model.type.RelayJsonRpcInteractorInterface
import com.reown.android.internal.common.storage.metadata.MetadataStorageRepositoryInterface
import com.reown.android.internal.common.storage.rpc.JsonRpcHistory
import com.reown.android.internal.common.storage.verify.VerifyContextStorageRepository
import com.reown.android.verify.model.VerifyContext
import com.reown.foundation.common.model.Topic
import com.reown.sign.common.model.vo.sequence.SessionVO
import com.reown.sign.json_rpc.model.JsonRpcMethod
import com.reown.sign.storage.InMemoryStorage
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

internal class LocalSessionsUseCaseTest {
    private val storage = InMemoryStorage()
    private val jsonRpcInteractor = mockk<RelayJsonRpcInteractorInterface>(relaxed = true)
    private val history: JsonRpcHistory = storage.koin.get()
    private val verifyContexts: VerifyContextStorageRepository = storage.koin.get()
    private val metadata: MetadataStorageRepositoryInterface = storage.koin.get()
    private val useCase = LocalSessionsUseCase(
        sessionStorageRepository = storage.sessions,
        metadataStorageRepository = metadata,
        verifyContextStorageRepository = verifyContexts,
        jsonRpcHistory = history,
        crypto = storage.crypto,
        pushMessagesRepository = storage.koin.get(),
        jsonRpcInteractor = jsonRpcInteractor,
        logger = storage.sdkLogger
    )

    @Test
    fun deleteSessionLocally_acknowledgedSession_removesKeysAndStoredData() = runTest {
        assertEverythingIsDeleted(storage.insertSession("account", isAcknowledged = true))
    }

    @Test
    fun deleteSessionLocally_unacknowledgedSession_removesKeysAndStoredData() = runTest {
        assertEverythingIsDeleted(storage.insertSession("account", isAcknowledged = false))
    }

    private suspend fun assertEverythingIsDeleted(session: SessionVO) {
        assertEquals(session.keyTags(), storage.keyStore.tags)
        insertPendingRequest(session.topic)
        metadata.insertOrAbortMetadata(session.topic, AppMetaData(description = "", icons = emptyList(), name = "dapp"), AppMetaDataType.PEER)

        useCase.deleteSessionLocally(session.topic.value)

        assertEquals(emptySet<String>(), storage.keyStore.tags)
        assertNull(storage.storedSession(session.topic))
        assertNull(history.getRecordById(REQUEST_ID))
        assertNull(verifyContexts.get(REQUEST_ID))
        assertNull(metadata.getByTopicAndType(session.topic, AppMetaDataType.PEER))
    }

    @Test
    fun deleteSessionLocally_calledAgain_doesNothing() = runTest {
        val session = storage.insertSession("account", isAcknowledged = true)

        useCase.deleteSessionLocally(session.topic.value)
        useCase.deleteSessionLocally(session.topic.value)

        verify(exactly = 1) { jsonRpcInteractor.publishJsonRpcRequest(any(), any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun deleteSessionLocally_keysAlreadyMissing_removesSession() = runTest {
        val session = storage.insertSession("account", isAcknowledged = true)
        storage.keyStore.deleteKeysDurably(session.keyTags().toList())

        useCase.deleteSessionLocally(session.topic.value)

        assertNull(storage.storedSession(session.topic))
    }

    @Test
    fun deleteSessionLocally_keyRemovalFails_throwsAndKeepsSessionForRetry() = runTest {
        val session = storage.insertSession("account", isAcknowledged = true)
        storage.keyStore.undeletableTag = session.topic.value

        assertTrue(runCatching { useCase.deleteSessionLocally(session.topic.value) }.exceptionOrNull() is IllegalStateException)
        assertNotNull(storage.storedSession(session.topic))

        storage.keyStore.undeletableTag = null
        useCase.deleteSessionLocally(session.topic.value)

        assertEquals(emptySet<String>(), storage.keyStore.tags)
        assertNull(storage.storedSession(session.topic))
    }

    @Test
    fun deleteSessionLocally_publishesDisconnect_whileKeysAreStillStored() = runTest {
        val session = storage.insertSession("account", isAcknowledged = true)
        var tagsOnPublish = emptySet<String>()
        every { jsonRpcInteractor.publishJsonRpcRequest(session.topic, any(), any(), any(), any(), any(), any()) } answers {
            tagsOnPublish = storage.keyStore.tags
        }

        useCase.deleteSessionLocally(session.topic.value)

        assertEquals(session.keyTags(), tagsOnPublish)
    }

    @Test
    fun deleteSessionLocally_disconnectFails_stillDeletesAndUnsubscribes() = runTest {
        val session = storage.insertSession("account", isAcknowledged = true)
        every { jsonRpcInteractor.publishJsonRpcRequest(any(), any(), any(), any(), any(), any(), any()) } answers {
            lastArg<(Throwable) -> Unit>().invoke(Exception("offline"))
        }
        every { jsonRpcInteractor.unsubscribe(any(), any(), any()) } throws IllegalStateException("relay is not initialized")

        useCase.deleteSessionLocally(session.topic.value)

        assertNull(storage.storedSession(session.topic))
        verify { jsonRpcInteractor.unsubscribe(session.topic, any(), any()) }
    }

    @Test
    fun deleteSessionsLocally_severalOwners_deletesOnlySessionsOfOwner() = runTest {
        storage.insertSession("account", isAcknowledged = true)
        storage.insertSession("account", isAcknowledged = false)
        val other = storage.insertSession("other", isAcknowledged = true)
        val ownerless = storage.insertSession(null, isAcknowledged = true)
        insertPendingRequest(other.topic)

        useCase.deleteSessionsLocally("account")

        assertEquals(setOf(other.topic, ownerless.topic), useCase.getStoredSessions().map { it.topic }.toSet())
        assertEquals(other.keyTags() + ownerless.keyTags(), storage.keyStore.tags)
        assertNotNull(history.getRecordById(REQUEST_ID))
    }

    @Test
    fun deleteSessionsLocally_firstSessionFails_deletesTheRestAndThrows() = runTest {
        val failing = storage.insertSession("account", isAcknowledged = true)
        storage.insertSession("account", isAcknowledged = true)
        storage.keyStore.undeletableTag = failing.topic.value

        assertTrue(runCatching { useCase.deleteSessionsLocally("account") }.exceptionOrNull() is IllegalStateException)

        assertEquals(listOf(failing.topic), useCase.getStoredSessions().map { it.topic })
        assertEquals(failing.keyTags(), storage.keyStore.tags)
    }

    @Test
    fun deleteAllSessionsLocally_ownedAndOwnerlessSessions_deletesAll() = runTest {
        storage.insertSession("account", isAcknowledged = true)
        storage.insertSession(null, isAcknowledged = false)

        useCase.deleteAllSessionsLocally()

        assertEquals(emptyList<SessionVO>(), useCase.getStoredSessions())
        assertEquals(emptySet<String>(), storage.keyStore.tags)
    }

    @Test
    fun setSessionOwner_ownerlessSession_storesOwner() {
        val session = storage.insertSession(null, isAcknowledged = false)

        useCase.setSessionOwner(session.topic.value, "account")

        assertEquals("account", storage.storedSession(session.topic)?.ownerAccountId)
    }

    @Test
    fun setSessionOwner_sessionAlreadyDeleted_changesNothing() {
        val other = storage.insertSession(null, isAcknowledged = true)

        useCase.setSessionOwner("deleted", "account")

        assertEquals(listOf(other.topic to null), useCase.getStoredSessions().map { it.topic to it.ownerAccountId })
    }

    private suspend fun insertPendingRequest(topic: Topic) {
        history.setRequest(REQUEST_ID, topic, JsonRpcMethod.WC_SESSION_REQUEST, "{}", TransportType.RELAY)
        verifyContexts.insertOrAbort(VerifyContext(REQUEST_ID, "", Validation.UNKNOWN, "", null))
    }

    private fun SessionVO.keyTags() = setOf(topic.value, "key_agreement/${topic.value}", selfPublicKey.keyAsHex)

    private companion object {
        const val REQUEST_ID = 10L
    }
}

package com.reown.sign.engine.use_case.calls

import com.reown.android.internal.common.crypto.kmr.KeyManagementRepository
import com.reown.android.internal.common.model.type.RelayJsonRpcInteractorInterface
import com.reown.android.internal.common.storage.metadata.MetadataStorageRepositoryInterface
import com.reown.android.internal.common.storage.push_messages.PushMessagesRepository
import com.reown.android.internal.common.storage.rpc.JsonRpcHistory
import com.reown.android.internal.common.storage.verify.VerifyContextStorageRepository
import com.reown.foundation.common.model.Topic
import com.reown.foundation.util.Logger
import com.reown.sign.common.model.vo.sequence.SessionVO
import com.reown.sign.storage.sequence.SessionStorageRepository

internal class LocalSessionsUseCase(
    private val sessionStorageRepository: SessionStorageRepository,
    private val metadataStorageRepository: MetadataStorageRepositoryInterface,
    private val verifyContextStorageRepository: VerifyContextStorageRepository,
    private val jsonRpcHistory: JsonRpcHistory,
    private val crypto: KeyManagementRepository,
    private val pushMessagesRepository: PushMessagesRepository,
    private val jsonRpcInteractor: RelayJsonRpcInteractorInterface,
    private val logger: Logger
) : LocalSessionsUseCaseInterface {

    override fun getStoredSessions(): List<SessionVO> = sessionStorageRepository.getListOfSessionVOsWithoutMetadata()

    override fun setSessionOwner(topic: String, ownerAccountId: String) =
        sessionStorageRepository.setSessionOwner(Topic(topic), ownerAccountId)

    override suspend fun deleteSessionLocally(topic: String) = deleteSessions { session -> session.topic.value == topic }

    override suspend fun deleteSessionsLocally(ownerAccountId: String) = deleteSessions { session -> session.ownerAccountId == ownerAccountId }

    override suspend fun deleteAllSessionsLocally() = deleteSessions { true }

    /** A failed session does not stop the others; the first failure is thrown when all of them are processed. */
    private suspend fun deleteSessions(predicate: (SessionVO) -> Boolean) {
        var failure: Exception? = null
        getStoredSessions().filter(predicate).forEach { session ->
            try {
                deleteSession(session)
            } catch (e: Exception) {
                failure = failure ?: e
            }
        }
        failure?.let { throw it }
    }

    private suspend fun deleteSession(session: SessionVO) {
        notifyPeer(session.topic)

        // The session row holds the self public key, so it goes last: an interrupted delete can be repeated
        crypto.removeSessionKeys(session.topic, session.selfPublicKey)
        jsonRpcHistory.getListOfPendingRecordsByTopic(session.topic).forEach { record -> verifyContextStorageRepository.delete(record.id) }
        jsonRpcHistory.deleteRecordsByTopic(session.topic)
        pushMessagesRepository.deletePushMessagesByTopic(session.topic.value)
        metadataStorageRepository.deleteMetaData(session.topic)
        sessionStorageRepository.deleteSession(session.topic)
    }

    /** Best effort. The message is encrypted before the publish call returns, so the keys can be removed without waiting for the relay. */
    private fun notifyPeer(topic: Topic) {
        try {
            jsonRpcInteractor.publishSessionDelete(
                topic,
                onSuccess = { jsonRpcInteractor.unsubscribe(topic) },
                onFailure = { error ->
                    logger.error("Peer is not notified about the local session delete, topic: $topic, error: $error")
                    jsonRpcInteractor.unsubscribe(topic)
                }
            )
        } catch (e: Exception) {
            logger.error("Local session delete, disconnect error: $e, topic: $topic")
        }
    }
}

internal interface LocalSessionsUseCaseInterface {
    fun getStoredSessions(): List<SessionVO>
    fun setSessionOwner(topic: String, ownerAccountId: String)
    suspend fun deleteSessionLocally(topic: String)
    suspend fun deleteSessionsLocally(ownerAccountId: String)
    suspend fun deleteAllSessionsLocally()
}

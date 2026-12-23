package com.reown.sign.storage.authenticate

import com.reown.sign.storage.data.dao.authenticatereponse.AuthenticateResponseTopicDaoQueries

internal class AuthenticateResponseTopicRepository(private val authenticateResponseTopicDaoQueries: AuthenticateResponseTopicDaoQueries) {
    @JvmSynthetic
    suspend fun insertOrAbort(pairingTopic: String, responseTopic: String) {
        authenticateResponseTopicDaoQueries.insertOrAbort(pairingTopic, responseTopic)
    }

    @JvmSynthetic
    suspend fun delete(pairingTopic: String) {
        authenticateResponseTopicDaoQueries.deleteByPairingTopic(pairingTopic)
    }

    @JvmSynthetic
    suspend fun getResponseTopics(): List<String> {
        return authenticateResponseTopicDaoQueries.getListOfTopics().executeAsList().map { it.responseTopic }
    }
}
package com.reown.sign.mappers

import com.reown.android.internal.common.model.TransportType
import com.reown.android.internal.common.model.WCRequest
import com.reown.foundation.common.model.Topic
import com.reown.sign.client.Sign
import com.reown.sign.client.mapper.mapToPendingSessionRequests
import com.reown.sign.client.mapper.toClientSessionRequest
import com.reown.sign.common.model.vo.clientsync.session.params.SignParams
import com.reown.sign.common.model.vo.clientsync.session.payload.SessionRequestVO
import com.reown.sign.engine.model.mapper.toEngineDO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

internal class SessionRequestExpiryTest {

    @Test
    fun toClientSessionRequest_requestWithExpiry_exposesEpochSeconds() {
        assertEquals(1700000000L, clientRequest(expiry = 1700000000L).expiry)
    }

    @Test
    fun toClientSessionRequest_requestWithoutExpiry_exposesNull() {
        assertNull(clientRequest(expiry = null).expiry)
    }

    @Test
    fun mapToPendingSessionRequests_requestWithExpiry_exposesEpochSeconds() {
        assertEquals(listOf(1700000000L), listOf(engineRequest(1700000000L)).mapToPendingSessionRequests().map { it.expiry })
    }

    private fun clientRequest(expiry: Long?): Sign.Model.SessionRequest = engineRequest(expiry).toClientSessionRequest()

    private fun engineRequest(expiry: Long?) = SignParams.SessionRequestParams(SessionRequestVO("personal_sign", "[]", expiry), "eip155:1").let { params ->
        params.toEngineDO(WCRequest(Topic("topic"), 1, "wc_sessionRequest", params, transportType = TransportType.RELAY), null)
    }
}

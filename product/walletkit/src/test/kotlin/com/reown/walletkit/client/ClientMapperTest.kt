package com.reown.walletkit.client

import com.reown.sign.client.Sign
import org.junit.Assert.assertEquals
import org.junit.Test

internal class ClientMapperTest {
    private val request = Sign.Model.SessionRequest("topic", "eip155:1", null, Sign.Model.SessionRequest.JSONRPCRequest(1, "personal_sign", "[]"), 1700000000L)

    @Test
    fun toWallet_requestEvent_keepsExpiry() {
        assertEquals(1700000000L, request.toWallet().expiry)
    }

    @Test
    fun mapToPendingSessionRequests_pendingRequest_keepsExpiry() {
        assertEquals(listOf(1700000000L), listOf(request).mapToPendingSessionRequests().map { it.expiry })
    }

    @Test
    fun toWallet_session_keepsOwner() {
        val session = Sign.Model.Session("pairing", "topic", 1700000000L, emptyMap(), null, emptyMap(), null, "account")

        assertEquals("account", session.toWallet().ownerAccountId)
    }
}

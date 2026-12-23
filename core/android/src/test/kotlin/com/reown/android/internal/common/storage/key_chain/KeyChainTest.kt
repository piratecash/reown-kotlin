package com.reown.android.internal.common.storage.key_chain

import android.content.SharedPreferences
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertThrows
import org.junit.Test

internal class KeyChainTest {

    @Test
    fun deleteKeysDurably_writeToDiskFails_throws() {
        val editor = mockk<SharedPreferences.Editor>(relaxed = true) { every { commit() } returns false }
        val keyChain = KeyChain(mockk { every { edit() } returns editor })

        assertThrows(IllegalStateException::class.java) { keyChain.deleteKeysDurably(listOf("tag")) }
    }
}

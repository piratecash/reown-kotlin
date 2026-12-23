package com.reown.walletkit.client

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.reown.android.Core
import com.reown.android.CoreClient
import com.reown.android.DesktopPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DesktopWalletKitInitializationTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun initialize_temporaryDirectoryWithoutNetwork_succeeds() {
        val results = mutableListOf<String>()
        CoreClient.initialize(
            platform = DesktopPlatform(folder.root, BundledSQLiteDriver(), applicationId = "cash.p.test", userAgentOs = "test-os"),
            metaData = Core.Model.AppMetaData(name = "name", description = "", url = "https://p.cash", icons = emptyList(), redirect = null),
            relayServerUrl = "ws://127.0.0.1:1?projectId=project",
            telemetryEnabled = false,
            onError = {}
        )
        WalletKit.initialize(Wallet.Params.Init(CoreClient), onSuccess = { results += "success" }, onError = { error -> results += error.toString() })

        assertEquals(listOf("success"), results)
        assertTrue(WalletKit.getListOfActiveSessions().isEmpty())
        assertEquals(
            setOf("WalletConnectKeys.db", "WalletConnectAndroidCore.db", "WalletConnectV2.db"),
            folder.root.list().orEmpty().filter { it.endsWith(".db") }.toSet()
        )
    }
}

package com.reown.android

import com.reown.android.di.DesktopStorage
import com.reown.android.internal.common.wcKoinApp
import com.reown.android.relay.ConnectionType
import com.reown.android.relay.NetworkClientTimeout
import com.reown.android.utils.isValidRelayServerUrl
import com.reown.android.utils.projectId
import org.koin.core.KoinApplication
import org.koin.core.module.Module
import org.koin.dsl.module

class CoreProtocol(koinApp: KoinApplication = wcKoinApp) : BaseCoreProtocol(koinApp) {
    private lateinit var storage: DesktopStorage

    companion object {
        val instance = CoreProtocol()
    }

    override fun initialize(
        platform: DesktopPlatform,
        metaData: Core.Model.AppMetaData,
        relayServerUrl: String,
        connectionType: ConnectionType,
        keyServerUrl: String?,
        networkClientTimeout: NetworkClientTimeout?,
        telemetryEnabled: Boolean,
        onError: (Core.Model.Error) -> Unit
    ) {
        require(relayServerUrl.isValidRelayServerUrl()) { "Check the schema and projectId parameter of the Server Url" }

        // Before the relay starts: a broken database must not leave a running connection behind
        storage = DesktopStorage.open(platform)
        try {
            koinApp.modules(module { single { platform } })
            setup(
                packageName = platform.applicationId,
                relayServerUrl = relayServerUrl,
                projectId = relayServerUrl.projectId(),
                telemetryEnabled = telemetryEnabled,
                connectionType = connectionType,
                networkClientTimeout = networkClientTimeout,
                relay = null,
                onError = onError,
                metaData = metaData,
                keyServerUrl = keyServerUrl
            )
        } catch (e: Throwable) {
            storage.close()
            throw e
        }
    }

    override fun cryptoModule(): Module = storage.cryptoModule()

    override fun storageModule(packageName: String): Module = storage.coreModule(packageName)
}

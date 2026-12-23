package com.reown.android

import android.app.Application
import com.reown.android.di.coreStorageModule
import com.reown.android.internal.common.di.coreCryptoModule
import com.reown.android.internal.common.wcKoinApp
import com.reown.android.relay.ConnectionType
import com.reown.android.relay.NetworkClientTimeout
import com.reown.android.relay.RelayConnectionInterface
import com.reown.android.utils.isValidRelayServerUrl
import com.reown.android.utils.plantTimber
import com.reown.android.utils.projectId
import org.koin.android.ext.koin.androidContext
import org.koin.core.KoinApplication
import org.koin.core.module.Module

class CoreProtocol(koinApp: KoinApplication = wcKoinApp) : BaseCoreProtocol(koinApp) {
    init {
        plantTimber()
    }

    companion object {
        val instance = CoreProtocol()
    }

    override fun initialize(
        metaData: Core.Model.AppMetaData,
        relayServerUrl: String,
        connectionType: ConnectionType,
        application: Application,
        relay: RelayConnectionInterface?,
        keyServerUrl: String?,
        networkClientTimeout: NetworkClientTimeout?,
        telemetryEnabled: Boolean,
        onError: (Core.Model.Error) -> Unit
    ) {
        try {
            require(relayServerUrl.isValidRelayServerUrl()) { "Check the schema and projectId parameter of the Server Url" }

            setup(
                application = application,
                serverUrl = relayServerUrl,
                projectId = relayServerUrl.projectId(),
                telemetryEnabled = telemetryEnabled,
                connectionType = connectionType,
                networkClientTimeout = networkClientTimeout,
                relay = relay,
                onError = onError,
                metaData = metaData,
                keyServerUrl = keyServerUrl
            )
        } catch (e: Exception) {
            onError(Core.Model.Error(e))
        }
    }

    override fun initialize(
        application: Application,
        projectId: String,
        metaData: Core.Model.AppMetaData,
        connectionType: ConnectionType,
        relay: RelayConnectionInterface?,
        keyServerUrl: String?,
        networkClientTimeout: NetworkClientTimeout?,
        telemetryEnabled: Boolean,
        onError: (Core.Model.Error) -> Unit
    ) {
        try {
            require(projectId.isNotEmpty()) { "Project Id cannot be empty" }

            setup(
                application = application,
                projectId = projectId,
                telemetryEnabled = telemetryEnabled,
                connectionType = connectionType,
                networkClientTimeout = networkClientTimeout,
                relay = relay,
                onError = onError,
                metaData = metaData,
                keyServerUrl = keyServerUrl
            )
        } catch (e: Exception) {
            onError(Core.Model.Error(e))
        }
    }

    private fun setup(
        application: Application,
        serverUrl: String? = null,
        projectId: String,
        telemetryEnabled: Boolean,
        connectionType: ConnectionType,
        networkClientTimeout: NetworkClientTimeout?,
        relay: RelayConnectionInterface?,
        onError: (Core.Model.Error) -> Unit,
        metaData: Core.Model.AppMetaData,
        keyServerUrl: String?
    ) {
        koinApp.androidContext(application)
        setup(
            packageName = application.packageName,
            relayServerUrl = if (serverUrl.isNullOrEmpty()) "wss://relay.walletconnect.org?projectId=$projectId" else serverUrl,
            projectId = projectId,
            telemetryEnabled = telemetryEnabled,
            connectionType = connectionType,
            networkClientTimeout = networkClientTimeout,
            relay = relay,
            onError = onError,
            metaData = metaData,
            keyServerUrl = keyServerUrl
        )
    }

    override fun cryptoModule(): Module = coreCryptoModule()

    override fun storageModule(packageName: String): Module = coreStorageModule(packageName = packageName)
}

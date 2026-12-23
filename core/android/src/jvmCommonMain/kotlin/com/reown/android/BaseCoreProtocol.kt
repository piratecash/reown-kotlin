package com.reown.android

import com.reown.android.internal.common.di.AndroidCommonDITags
import com.reown.android.internal.common.di.appKitModule
import com.reown.android.internal.common.di.coreAndroidNetworkModule
import com.reown.android.internal.common.di.coreCommonModule
import com.reown.android.internal.common.di.coreJsonRpcModule
import com.reown.android.internal.common.di.corePairingModule
import com.reown.android.internal.common.di.explorerModule
import com.reown.android.internal.common.di.keyServerModule
import com.reown.android.internal.common.di.pulseModule
import com.reown.android.internal.common.di.pushModule
import com.reown.android.internal.common.explorer.ExplorerInterface
import com.reown.android.internal.common.explorer.ExplorerProtocol
import com.reown.android.internal.common.jwt.clientid.ClientIdStore
import com.reown.android.internal.common.model.AppMetaData
import com.reown.android.internal.common.model.ProjectId
import com.reown.android.internal.common.model.Redirect
import com.reown.android.internal.common.model.TelemetryEnabled
import com.reown.android.internal.sdkVersion
import com.reown.android.pairing.client.PairingInterface
import com.reown.android.pairing.client.PairingProtocol
import com.reown.android.pairing.handler.PairingController
import com.reown.android.pairing.handler.PairingControllerInterface
import com.reown.android.push.PushInterface
import com.reown.android.push.client.PushClient
import com.reown.android.relay.ConnectionType
import com.reown.android.relay.NetworkClientTimeout
import com.reown.android.relay.RelayClient
import com.reown.android.relay.RelayConnectionInterface
import com.reown.android.verify.client.VerifyClient
import com.reown.android.verify.client.VerifyInterface
import org.koin.core.KoinApplication
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module

abstract class BaseCoreProtocol internal constructor(internal val koinApp: KoinApplication) : CoreInterface {
    override val Pairing: PairingInterface = PairingProtocol(koinApp)
    override val PairingController: PairingControllerInterface = PairingController(koinApp)
    override var Relay = RelayClient(koinApp)

    @Deprecated(message = "Replaced with Push")
    override val Echo: PushInterface = PushClient
    override val Push: PushInterface = PushClient
    override val Verify: VerifyInterface = VerifyClient(koinApp)
    override val Explorer: ExplorerInterface = ExplorerProtocol(koinApp)

    override fun setDelegate(delegate: CoreInterface.Delegate) {
        Pairing.setDelegate(delegate)
    }

    internal abstract fun cryptoModule(): Module

    internal abstract fun storageModule(packageName: String): Module

    internal fun setup(
        packageName: String,
        relayServerUrl: String,
        projectId: String,
        telemetryEnabled: Boolean,
        connectionType: ConnectionType,
        networkClientTimeout: NetworkClientTimeout?,
        relay: RelayConnectionInterface?,
        onError: (Core.Model.Error) -> Unit,
        metaData: Core.Model.AppMetaData,
        keyServerUrl: String?
    ) {
        with(koinApp) {
            modules(
                module { single(named(AndroidCommonDITags.PACKAGE_NAME)) { packageName } },
                module { single { ProjectId(projectId) } },
                module { single(named(AndroidCommonDITags.TELEMETRY_ENABLED)) { TelemetryEnabled(telemetryEnabled) } },
                coreAndroidNetworkModule(relayServerUrl, connectionType, sdkVersion, networkClientTimeout, packageName),
                coreCommonModule(),
                cryptoModule(),
            )

            if (relay == null) {
                Relay.initialize(connectionType) { error -> onError(Core.Model.Error(error)) }
            }

            modules(
                storageModule(packageName),
                module { single(named(AndroidCommonDITags.CLIENT_ID)) { requireNotNull(get<ClientIdStore>().clientId) } },
                pushModule(),
                module { single { relay ?: Relay } },
                module {
                    single {
                        with(metaData) {
                            AppMetaData(
                                name = name,
                                description = description,
                                url = url,
                                icons = icons,
                                redirect = Redirect(native = redirect, universal = appLink, linkMode = linkMode)
                            )
                        }
                    }
                },
                module { single { Echo } },
                module { single { Push } },
                module { single { Verify } },
                coreJsonRpcModule(),
                corePairingModule(Pairing, PairingController),
                keyServerModule(keyServerUrl),
                explorerModule(),
                appKitModule(),
                pulseModule(packageName)
            )
        }

        Pairing.initialize()
        PairingController.initialize()
        Verify.initialize()
    }
}

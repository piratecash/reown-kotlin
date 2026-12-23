package com.reown.android

import com.reown.android.internal.common.explorer.ExplorerInterface
import com.reown.android.pairing.client.PairingInterface
import com.reown.android.pairing.handler.PairingControllerInterface
import com.reown.android.push.PushInterface
import com.reown.android.relay.ConnectionType
import com.reown.android.relay.NetworkClientTimeout
import com.reown.android.relay.RelayConnectionInterface
import com.reown.android.verify.client.VerifyInterface

actual interface CoreInterface {
    actual val Pairing: PairingInterface
    actual val PairingController: PairingControllerInterface
    actual val Relay: RelayConnectionInterface
    @Deprecated(message = "Replaced with Push")
    actual val Echo: PushInterface
    actual val Push: PushInterface
    actual val Verify: VerifyInterface
    actual val Explorer: ExplorerInterface

    actual interface Delegate : PairingInterface.Delegate

    actual fun setDelegate(delegate: Delegate)

    /**
     * Throws when the SDK cannot start, a database that cannot be opened included: no other SDK call may follow then.
     * [onError] receives only the relay connection errors that come later.
     */
    fun initialize(
        platform: DesktopPlatform,
        metaData: Core.Model.AppMetaData,
        relayServerUrl: String,
        connectionType: ConnectionType = ConnectionType.AUTOMATIC,
        keyServerUrl: String? = null,
        networkClientTimeout: NetworkClientTimeout? = null,
        telemetryEnabled: Boolean = true,
        onError: (Core.Model.Error) -> Unit,
    )
}

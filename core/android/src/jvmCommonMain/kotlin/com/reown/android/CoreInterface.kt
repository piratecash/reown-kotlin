package com.reown.android

import com.reown.android.internal.common.explorer.ExplorerInterface
import com.reown.android.pairing.client.PairingInterface
import com.reown.android.pairing.handler.PairingControllerInterface
import com.reown.android.push.PushInterface
import com.reown.android.relay.RelayConnectionInterface
import com.reown.android.verify.client.VerifyInterface

/** Each platform adds its own `initialize`. */
expect interface CoreInterface {
    val Pairing: PairingInterface
    val PairingController: PairingControllerInterface
    val Relay: RelayConnectionInterface
    @Deprecated(message = "Replaced with Push")
    val Echo: PushInterface
    val Push: PushInterface
    val Verify: VerifyInterface
    val Explorer: ExplorerInterface

    interface Delegate : PairingInterface.Delegate

    fun setDelegate(delegate: Delegate)
}

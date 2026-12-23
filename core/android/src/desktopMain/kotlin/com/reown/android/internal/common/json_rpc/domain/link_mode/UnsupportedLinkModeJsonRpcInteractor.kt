package com.reown.android.internal.common.json_rpc.domain.link_mode

import com.reown.android.internal.common.JsonRpcResponse
import com.reown.android.internal.common.model.EnvelopeType
import com.reown.android.internal.common.model.Participants
import com.reown.android.internal.common.model.SDKError
import com.reown.android.internal.common.model.WCRequest
import com.reown.android.internal.common.model.WCResponse
import com.reown.android.internal.common.model.type.JsonRpcClientSync
import com.reown.foundation.common.model.Topic
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/** Link mode passes messages through Android app links. */
internal object UnsupportedLinkModeJsonRpcInteractor : LinkModeJsonRpcInteractorInterface {
    override val clientSyncJsonRpc: SharedFlow<WCRequest> = MutableSharedFlow()
    override val peerResponse: SharedFlow<WCResponse> = MutableSharedFlow()
    override val internalErrors: SharedFlow<SDKError> = MutableSharedFlow()

    override fun triggerRequest(payload: JsonRpcClientSync<*>, topic: Topic, appLink: String, envelopeType: EnvelopeType) = unsupported()

    override fun triggerResponse(topic: Topic, response: JsonRpcResponse, appLink: String, participants: Participants?, envelopeType: EnvelopeType) =
        unsupported()

    override fun dispatchEnvelope(url: String) = unsupported()

    private fun unsupported(): Nothing = throw UnsupportedOperationException("LinkMode is not supported on desktop")
}

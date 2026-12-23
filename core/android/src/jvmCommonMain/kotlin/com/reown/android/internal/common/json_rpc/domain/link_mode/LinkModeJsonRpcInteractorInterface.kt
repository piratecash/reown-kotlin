package com.reown.android.internal.common.json_rpc.domain.link_mode

import com.reown.android.internal.common.JsonRpcResponse
import com.reown.android.internal.common.model.EnvelopeType
import com.reown.android.internal.common.model.Participants
import com.reown.android.internal.common.model.type.JsonRpcClientSync
import com.reown.android.internal.common.model.type.JsonRpcInteractorInterface
import com.reown.foundation.common.model.Topic

interface LinkModeJsonRpcInteractorInterface : JsonRpcInteractorInterface {
    fun triggerRequest(payload: JsonRpcClientSync<*>, topic: Topic, appLink: String, envelopeType: EnvelopeType = EnvelopeType.ZERO)
    fun triggerResponse(topic: Topic, response: JsonRpcResponse, appLink: String, participants: Participants? = null, envelopeType: EnvelopeType = EnvelopeType.ZERO)
    fun dispatchEnvelope(url: String)
}

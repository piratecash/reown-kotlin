package com.reown.sign.util

import com.reown.foundation.common.model.Topic
import com.reown.sign.common.model.vo.proposal.ProposalVO

internal fun proposal(pairingTopic: Topic, proposerPublicKey: String) = ProposalVO(
    requestId = 1,
    pairingTopic = pairingTopic,
    name = "dapp",
    description = "",
    url = "",
    icons = emptyList(),
    redirect = "",
    requiredNamespaces = emptyMap(),
    optionalNamespaces = emptyMap(),
    properties = null,
    scopedProperties = null,
    proposerPublicKey = proposerPublicKey,
    relayProtocol = "irn",
    relayData = null,
    expiry = null
)

package com.reown.android.internal.common.signing.eip6492

expect object EIP6492Verifier {
    fun init(chainId: String, projectId: String)

    fun verify6492(originalMessage: String, address: String, signature: String): Boolean
}

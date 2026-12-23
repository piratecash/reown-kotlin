package com.reown.android.internal.common.signing.eip6492

/** The verification needs Yttrium, which has no desktop natives: every signature is reported as not verified. */
actual object EIP6492Verifier {
    actual fun init(chainId: String, projectId: String) = Unit

    actual fun verify6492(originalMessage: String, address: String, signature: String): Boolean = false
}

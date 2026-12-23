package com.reown.android.internal.common.modal.data.model

import com.reown.android.utils.queryParameter
import com.reown.android.utils.toPlatformUri

data class Wallet(
    val id: String,
    val name: String,
    val homePage: String,
    val imageUrl: String,
    val order: String,
    val mobileLink: String?,
    val playStore: String?,
    val webAppLink: String?,
    val linkMode: String?,
    val isRecommended: Boolean = false
) {
    val appPackage: String? = playStore?.extractPackage()
    var isRecent: Boolean = false
    var isWalletInstalled: Boolean = false

    val hasMobileWallet: Boolean
        get() = mobileLink != null

    val hasWebApp: Boolean
        get() = webAppLink != null
}

private fun String.extractPackage(): String? = toPlatformUri().queryParameter("id")

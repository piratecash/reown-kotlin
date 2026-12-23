package com.reown.android.internal.common.modal

internal fun interface InstalledWallets {
    fun isInstalled(appPackage: String?): Boolean
}

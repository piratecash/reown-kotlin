package com.reown.android.internal

import android.os.Build
import com.reown.android.BuildConfig
import com.reown.android.internal.common.connection.ConnectivityState
import com.reown.android.internal.common.connection.DefaultConnectionLifecycle
import com.reown.android.internal.common.di.AndroidCommonDITags
import com.reown.android.internal.common.json_rpc.domain.link_mode.LinkModeJsonRpcInteractor
import com.reown.android.internal.common.json_rpc.domain.link_mode.LinkModeJsonRpcInteractorInterface
import com.reown.android.internal.common.modal.InstalledWallets
import com.reown.android.utils.isWalletInstalled
import com.reown.foundation.util.Logger
import org.koin.android.ext.koin.androidApplication
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module
import timber.log.Timber

internal actual val sdkVersion: String = BuildConfig.SDK_VERSION

internal actual val isDebugBuild: Boolean = BuildConfig.DEBUG

internal actual val webSocketPingIntervalSeconds: Long = 0

internal actual fun platformModule(): Module = module {
    single {
        Timber
    }

    single<Logger>(named(AndroidCommonDITags.LOGGER)) {
        object : Logger {
            override fun log(logMsg: String?) {
                get<Timber.Forest>().d(logMsg)
            }

            override fun log(throwable: Throwable?) {
                get<Timber.Forest>().d(throwable)
            }

            override fun error(errorMsg: String?) {
                get<Timber.Forest>().e(errorMsg)
            }

            override fun error(throwable: Throwable?) {
                get<Timber.Forest>().e(throwable)
            }
        }
    }

    factory(named(AndroidCommonDITags.USER_AGENT_OS)) { "android-${Build.VERSION.RELEASE}" }

    single<DefaultConnectionLifecycle>(named(AndroidCommonDITags.DEFAULT_CONNECTION_LIFECYCLE)) {
        DefaultConnectionLifecycle(androidApplication())
    }

    single(named(AndroidCommonDITags.CONNECTIVITY_STATE)) {
        ConnectivityState(androidApplication())
    }

    single<LinkModeJsonRpcInteractorInterface> {
        LinkModeJsonRpcInteractor(
            chaChaPolyCodec = get(),
            jsonRpcHistory = get(),
            context = androidContext()
        )
    }

    single {
        val packageManager = androidContext().packageManager
        InstalledWallets { appPackage -> packageManager.isWalletInstalled(appPackage) }
    }
}

package com.reown.android.internal

import com.reown.android.DesktopPlatform
import com.reown.android.internal.common.connection.ConnectivityState
import com.reown.android.internal.common.connection.DefaultConnectionLifecycle
import com.reown.android.internal.common.di.AndroidCommonDITags
import com.reown.android.internal.common.json_rpc.domain.link_mode.LinkModeJsonRpcInteractorInterface
import com.reown.android.internal.common.json_rpc.domain.link_mode.UnsupportedLinkModeJsonRpcInteractor
import com.reown.android.internal.common.modal.InstalledWallets
import com.reown.foundation.util.Logger
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module
import java.util.logging.Level
import java.util.logging.Logger as JavaLogger

internal actual val sdkVersion: String = DESKTOP_SDK_VERSION

internal actual val isDebugBuild: Boolean = false

/** Without the Android pause/resume cycle nothing else notices a socket that died while the computer slept. */
internal actual val webSocketPingIntervalSeconds: Long = 30

internal actual fun platformModule(): Module = module {
    single<Logger>(named(AndroidCommonDITags.LOGGER)) { DesktopLogger }

    factory(named(AndroidCommonDITags.USER_AGENT_OS)) { get<DesktopPlatform>().userAgentOs }

    single(named(AndroidCommonDITags.DEFAULT_CONNECTION_LIFECYCLE)) { DefaultConnectionLifecycle() }

    single(named(AndroidCommonDITags.CONNECTIVITY_STATE)) { ConnectivityState() }

    single<LinkModeJsonRpcInteractorInterface> { UnsupportedLinkModeJsonRpcInteractor }

    single { InstalledWallets { false } }
}

private object DesktopLogger : Logger {
    private val logger = JavaLogger.getLogger("WalletConnectV2")

    override fun log(logMsg: String?) = logger.fine(logMsg)

    override fun log(throwable: Throwable?) = logger.log(Level.FINE, throwable?.message, throwable)

    override fun error(errorMsg: String?) = logger.warning(errorMsg)

    override fun error(throwable: Throwable?) = logger.log(Level.WARNING, throwable?.message, throwable)
}

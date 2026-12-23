package com.reown.android.internal.common.connection

import com.reown.foundation.network.ConnectionLifecycle
import com.tinder.scarlet.Lifecycle
import com.tinder.scarlet.lifecycle.LifecycleRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** A desktop app has no background state: always resumed. */
internal actual class DefaultConnectionLifecycle(
    private val lifecycleRegistry: LifecycleRegistry = LifecycleRegistry()
) : Lifecycle by lifecycleRegistry, ConnectionLifecycle {
    override val onResume: StateFlow<Boolean?> = MutableStateFlow(true)

    override fun reconnect() {
        lifecycleRegistry.onNext(Lifecycle.State.Stopped.WithReason())
        lifecycleRegistry.onNext(Lifecycle.State.Started)
    }
}

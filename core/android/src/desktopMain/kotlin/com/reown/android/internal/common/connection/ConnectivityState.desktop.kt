package com.reown.android.internal.common.connection

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** No OS signal on desktop: a lost network shows up as a failed connection. */
internal actual class ConnectivityState {
    actual val isAvailable: StateFlow<Boolean?> = MutableStateFlow(true)
}

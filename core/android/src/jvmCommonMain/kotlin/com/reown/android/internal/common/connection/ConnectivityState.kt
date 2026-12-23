package com.reown.android.internal.common.connection

import kotlinx.coroutines.flow.StateFlow

internal expect class ConnectivityState {
    val isAvailable: StateFlow<Boolean?>
}

package com.reown.android.internal.common.connection

import com.reown.foundation.network.ConnectionLifecycle
import com.tinder.scarlet.Lifecycle

internal expect class DefaultConnectionLifecycle : Lifecycle, ConnectionLifecycle

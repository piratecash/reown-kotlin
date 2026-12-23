package com.reown.android.internal.common.jwt.clientid

import android.content.SharedPreferences
import androidx.core.content.edit
import com.reown.android.internal.common.di.KEY_CLIENT_ID

internal class SharedPreferencesClientIdStore(private val sharedPreferences: SharedPreferences) : ClientIdStore {
    override var clientId: String?
        get() = sharedPreferences.getString(KEY_CLIENT_ID, null)
        set(value) = sharedPreferences.edit { putString(KEY_CLIENT_ID, value) }
}

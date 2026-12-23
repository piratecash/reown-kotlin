package com.reown.sign.storage.link_mode

import com.reown.sign.storage.data.dao.linkmode.LinkModeDaoQueries
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext


internal class LinkModeStorageRepository(
    private val linkModeDaoQueries: LinkModeDaoQueries
) {
    @JvmSynthetic
    suspend fun insert(appLink: String) = withContext(Dispatchers.IO) {
        linkModeDaoQueries.insertOrIgnore(appLink)
    }

    @JvmSynthetic
    suspend fun isEnabled(appLink: String): Boolean = withContext(Dispatchers.IO) {
        linkModeDaoQueries.isEnabled(appLink).executeAsOneOrNull() != null
    }
}
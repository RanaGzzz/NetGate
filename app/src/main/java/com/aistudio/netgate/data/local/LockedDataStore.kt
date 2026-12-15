package com.aistudio.netgate.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.aistudio.netgate.service.backup.SettingsWriteLock
import kotlinx.coroutines.flow.Flow

class LockedDataStore(
    private val delegate: DataStore<Preferences>
) : DataStore<Preferences> {
    override val data: Flow<Preferences> = delegate.data

    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
        SettingsWriteLock.withLock { delegate.updateData(transform) }
}
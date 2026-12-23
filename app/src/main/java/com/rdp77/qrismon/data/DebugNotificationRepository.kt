package com.rdp77.qrismon.data

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import kotlinx.coroutines.flow.Flow

class DebugNotificationRepository(
    private val debugNotificationDao: DebugNotificationDao,
) {
    fun pagedLogs(query: String): Flow<PagingData<DebugNotificationEntity>> {
        return Pager(
            config = PagingConfig(pageSize = 30, initialLoadSize = 30),
            pagingSourceFactory = { debugNotificationDao.pagingSource(query.trim()) },
        ).flow
    }

    suspend fun insert(log: DebugNotificationEntity) {
        debugNotificationDao.insert(log)
    }

    suspend fun clear() {
        debugNotificationDao.clear()
    }

    suspend fun prune() = debugNotificationDao.deleteOlderThan(System.currentTimeMillis() - RETENTION_MS)

    private companion object {
        const val RETENTION_MS = 7L * 24 * 60 * 60 * 1000
    }
}

package com.rdp77.qrismon.data

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface DebugNotificationDao {
    @Insert
    suspend fun insert(log: DebugNotificationEntity)

    @Query("DELETE FROM debug_notification_logs WHERE capturedAtMillis < :before")
    suspend fun deleteOlderThan(before: Long)

    @Query(
        """
        SELECT * FROM debug_notification_logs
        WHERE :query = ''
            OR sourceApp LIKE '%' || :query || '%' COLLATE NOCASE
            OR sourcePackage LIKE '%' || :query || '%' COLLATE NOCASE
            OR title LIKE '%' || :query || '%' COLLATE NOCASE
            OR text LIKE '%' || :query || '%' COLLATE NOCASE
            OR bigText LIKE '%' || :query || '%' COLLATE NOCASE
            OR payloadJson LIKE '%' || :query || '%' COLLATE NOCASE
        ORDER BY capturedAtMillis DESC
        """,
    )
    fun pagingSource(query: String): PagingSource<Int, DebugNotificationEntity>

    @Query("DELETE FROM debug_notification_logs")
    suspend fun clear()
}

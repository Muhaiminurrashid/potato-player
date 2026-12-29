package com.personal.musicplayer.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AnalyticsDao {

    @Query("SELECT * FROM play_events ORDER BY playedAt DESC")
    fun observeAllPlayEvents(): Flow<List<PlayEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlayEvent(event: PlayEventEntity): Long

    @Query("UPDATE play_events SET durationPlayedMs = :durationPlayedMs, plays = :plays WHERE id = :id")
    suspend fun updatePlayEvent(id: Long, durationPlayedMs: Long, plays: Int)

    @Query("DELETE FROM play_events")
    suspend fun clearAllPlayEvents()
}

package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FlightDao {
    @Query("SELECT * FROM cached_flights WHERE isPinned = 1 ORDER BY lastViewedAtMs DESC")
    fun observePinnedFlights(): Flow<List<CachedFlightEntity>>

    @Query("SELECT * FROM cached_flights WHERE isPinned = 0 ORDER BY lastViewedAtMs DESC LIMIT 20")
    fun observeRecentFlights(): Flow<List<CachedFlightEntity>>

    @Query("SELECT icao24 FROM cached_flights WHERE isPinned = 1")
    fun observePinnedIds(): Flow<List<String>>

    @Query("SELECT * FROM cached_flights WHERE icao24 = :icao24 LIMIT 1")
    suspend fun getFlightById(icao24: String): CachedFlightEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlight(entity: CachedFlightEntity)

    @Query("UPDATE cached_flights SET isPinned = :pinned, lastViewedAtMs = :viewedAt WHERE icao24 = :icao24")
    suspend fun updatePinState(icao24: String, pinned: Boolean, viewedAt: Long)

    @Query("DELETE FROM cached_flights WHERE icao24 = :icao24")
    suspend fun deleteFlight(icao24: String)
}

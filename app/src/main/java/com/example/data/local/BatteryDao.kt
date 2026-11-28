package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BatteryDao {

    @Query("SELECT * FROM charge_sessions WHERE isInProgress = 0 ORDER BY endTimeMs DESC")
    fun getCompletedChargeSessions(): Flow<List<ChargeSessionEntity>>

    @Query("SELECT * FROM charge_sessions WHERE isInProgress = 0 AND isCalibrationValid = 1 AND estimatedFullCapacityMah IS NOT NULL ORDER BY endTimeMs DESC")
    fun getValidCalibrationSessions(): Flow<List<ChargeSessionEntity>>

    @Query("SELECT * FROM charge_sessions WHERE isInProgress = 1 LIMIT 1")
    fun getActiveChargeSessionFlow(): Flow<ChargeSessionEntity?>

    @Query("SELECT * FROM charge_sessions WHERE isInProgress = 1 LIMIT 1")
    suspend fun getActiveChargeSessionOnce(): ChargeSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChargeSession(session: ChargeSessionEntity): Long

    @Update
    suspend fun updateChargeSession(session: ChargeSessionEntity)

    @Query("DELETE FROM charge_sessions WHERE id = :id")
    suspend fun deleteChargeSessionById(id: Long)

    @Query("DELETE FROM charge_sessions")
    suspend fun clearAllChargeSessions()

    @Query("SELECT * FROM thermal_samples ORDER BY timestampMs DESC LIMIT :limit")
    fun getRecentThermalSamples(limit: Int = 60): Flow<List<ThermalSampleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertThermalSample(sample: ThermalSampleEntity)

    @Query("DELETE FROM thermal_samples WHERE timestampMs < :cutoffMs")
    suspend fun pruneOldThermalSamples(cutoffMs: Long)

    @Query("SELECT COUNT(*) FROM thermal_samples")
    suspend fun getThermalSampleCount(): Int
}

package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "charge_sessions")
data class ChargeSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val startSoc: Int,
    val endSoc: Int,
    val deltaSoc: Int,
    val chargedMah: Float,
    val estimatedFullCapacityMah: Float?,
    val calculatedHealthPercent: Float?,
    val peakTempC: Float,
    val avgTempC: Float,
    val avgCurrentMa: Int,
    val peakPowerWatts: Float,
    val cycleIncrement: Float,
    val chargerType: String,
    val isCalibrationValid: Boolean,
    val isInProgress: Boolean = false
)

@Entity(tableName = "thermal_samples")
data class ThermalSampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val tempC: Float,
    val currentMa: Int,
    val voltageMv: Int,
    val socPercent: Int,
    val isCharging: Boolean,
    val powerWatts: Float
)

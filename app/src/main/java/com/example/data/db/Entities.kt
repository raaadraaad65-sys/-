package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vehicle_profiles")
data class VehicleProfileEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val make: String,
  val model: String,
  val year: Int,
  val engine: String,
  val vin: String = "",
  val ecuName: String = "",
  val calibrationId: String = "",
  val cvn: String = "",
  val protocol: String = "",
  val isActive: Boolean = false,
  val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "diagnostic_sessions")
data class DiagnosticSessionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val vehicleId: Long?,
  val vehicleLabel: String,
  val vin: String,
  val protocol: String,
  val milOn: Boolean?,
  val storedDtcCount: Int,
  val pendingDtcCount: Int,
  val permanentDtcCount: Int,
  val storedCodesJson: String,
  val pendingCodesJson: String,
  val permanentCodesJson: String,
  val freezeFrameJson: String,
  val readinessJson: String,
  val keySnapshotJson: String,
  val analysisSummaryJson: String,
  val notes: String = "",
  val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "fuel_tests")
data class FuelTestEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val vehicleId: Long?,
  val vehicleLabel: String,
  val testMode: String, // STATIONARY or DRIVING
  val fuelType: String,
  val calculationSource: String, // DIRECT_015E or ESTIMATED_MAF
  val durationSec: Long,
  val avgLitersPerHour: Double,
  val avgLitersPer100Km: Double?,
  val kmPerLiter: Double?,
  val totalFuelLiters: Double,
  val totalDistanceKm: Double,
  val avgSpeedKmh: Double,
  val maxSpeedKmh: Double,
  val avgRpm: Double,
  val acOnMarked: Boolean,
  val notes: String = "",
  val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "live_recordings")
data class LiveRecordingEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val vehicleLabel: String,
  val sampleCount: Int,
  val durationSec: Long,
  val csvContent: String,
  val summaryJson: String,
  val createdAtMs: Long = System.currentTimeMillis(),
)

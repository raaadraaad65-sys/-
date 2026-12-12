package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VehicleProfileDao {
  @Query("SELECT * FROM vehicle_profiles ORDER BY isActive DESC, createdAtMs DESC")
  fun observeAll(): Flow<List<VehicleProfileEntity>>

  @Query("SELECT * FROM vehicle_profiles ORDER BY isActive DESC, createdAtMs DESC")
  suspend fun getAllOnce(): List<VehicleProfileEntity>

  @Query("SELECT * FROM vehicle_profiles WHERE isActive = 1 LIMIT 1")
  fun observeActive(): Flow<VehicleProfileEntity?>

  @Query("SELECT * FROM vehicle_profiles WHERE isActive = 1 LIMIT 1")
  suspend fun getActiveOnce(): VehicleProfileEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(profile: VehicleProfileEntity): Long

  @Update suspend fun update(profile: VehicleProfileEntity)

  @Query("UPDATE vehicle_profiles SET isActive = 0")
  suspend fun clearActiveFlags()

  @Query("UPDATE vehicle_profiles SET isActive = 1 WHERE id = :id")
  suspend fun markActive(id: Long)

  @Delete suspend fun delete(profile: VehicleProfileEntity)

  @Query("DELETE FROM vehicle_profiles")
  suspend fun deleteAll()
}

@Dao
interface DiagnosticSessionDao {
  @Query("SELECT * FROM diagnostic_sessions ORDER BY createdAtMs DESC")
  fun observeAll(): Flow<List<DiagnosticSessionEntity>>

  @Query("SELECT * FROM diagnostic_sessions ORDER BY createdAtMs DESC")
  suspend fun getAllOnce(): List<DiagnosticSessionEntity>

  @Query("SELECT * FROM diagnostic_sessions WHERE id = :id")
  suspend fun getById(id: Long): DiagnosticSessionEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(session: DiagnosticSessionEntity): Long

  @Query("UPDATE diagnostic_sessions SET notes = :notes WHERE id = :id")
  suspend fun updateNotes(id: Long, notes: String)

  @Query("DELETE FROM diagnostic_sessions WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM diagnostic_sessions")
  suspend fun deleteAll()
}

@Dao
interface FuelTestDao {
  @Query("SELECT * FROM fuel_tests ORDER BY createdAtMs DESC")
  fun observeAll(): Flow<List<FuelTestEntity>>

  @Query("SELECT * FROM fuel_tests ORDER BY createdAtMs DESC")
  suspend fun getAllOnce(): List<FuelTestEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(test: FuelTestEntity): Long

  @Query("DELETE FROM fuel_tests WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM fuel_tests")
  suspend fun deleteAll()
}

@Dao
interface LiveRecordingDao {
  @Query("SELECT * FROM live_recordings ORDER BY createdAtMs DESC")
  fun observeAll(): Flow<List<LiveRecordingEntity>>

  @Query("SELECT * FROM live_recordings ORDER BY createdAtMs DESC")
  suspend fun getAllOnce(): List<LiveRecordingEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(recording: LiveRecordingEntity): Long

  @Query("DELETE FROM live_recordings WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM live_recordings")
  suspend fun deleteAll()
}

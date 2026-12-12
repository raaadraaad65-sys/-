package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities =
    [
      VehicleProfileEntity::class,
      DiagnosticSessionEntity::class,
      FuelTestEntity::class,
      LiveRecordingEntity::class,
    ],
  version = 1,
  exportSchema = false,
)
abstract class AutoDoctorDatabase : RoomDatabase() {
  abstract fun vehicleProfileDao(): VehicleProfileDao

  abstract fun diagnosticSessionDao(): DiagnosticSessionDao

  abstract fun fuelTestDao(): FuelTestDao

  abstract fun liveRecordingDao(): LiveRecordingDao

  companion object {
    fun create(context: Context): AutoDoctorDatabase =
      Room.databaseBuilder(
          context.applicationContext,
          AutoDoctorDatabase::class.java,
          "auto_doctor_pro.db",
        )
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()
  }
}

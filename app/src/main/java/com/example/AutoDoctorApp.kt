package com.example

import android.app.Application
import com.example.core.settings.AppSettingsRepository
import com.example.data.db.AutoDoctorDatabase
import com.example.data.db.AutoDoctorRepository
import com.example.obd.elm327.WifiNetworkBinder

class AutoDoctorApp : Application() {
  lateinit var database: AutoDoctorDatabase
    private set

  lateinit var repository: AutoDoctorRepository
    private set

  lateinit var settingsRepository: AppSettingsRepository
    private set

  lateinit var wifiBinder: WifiNetworkBinder
    private set

  override fun onCreate() {
    super.onCreate()
    database = AutoDoctorDatabase.create(this)
    repository = AutoDoctorRepository(database)
    settingsRepository = AppSettingsRepository(this)
    wifiBinder = WifiNetworkBinder(this)
    wifiBinder.startMonitoring()
  }

  override fun onTerminate() {
    super.onTerminate()
    wifiBinder.stopMonitoring()
  }
}

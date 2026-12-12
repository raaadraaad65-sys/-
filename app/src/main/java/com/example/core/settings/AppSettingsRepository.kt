package com.example.core.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "auto_doctor_prefs")

enum class PollingSpeed(val intervalMs: Long) {
  FAST(75L),
  BALANCED(150L),
  SAFE(300L),
}

enum class FuelType(
  val defaultDensityKgPerL: Double,
  val defaultStoichAfr: Double,
) {
  GASOLINE(0.745, 14.7),
  DIESEL(0.832, 14.5),
  LPG(0.540, 15.5),
  OTHER(0.750, 14.7),
}

data class AppSettings(
  val adapterIp: String = "192.168.0.10",
  val adapterPort: Int = 35000,
  val timeoutMs: Int = 3500,
  val autoReconnect: Boolean = true,
  val pollingSpeed: PollingSpeed = PollingSpeed.BALANCED,
  val darkTheme: Boolean = true,
  val language: AppLanguage = AppLanguage.EN,
  val fuelType: FuelType = FuelType.GASOLINE,
  val fuelDensityKgPerL: Double = 0.745,
  val stoichAfr: Double = 14.7,
  val selectedLivePids: Set<String> = DEFAULT_LIVE_PIDS,
) {
  companion object {
    val DEFAULT_LIVE_PIDS =
      setOf(
        "010C", // RPM
        "010D", // Speed
        "0105", // Coolant
        "0104", // Engine Load
        "0110", // MAF
        "010B", // MAP
        "0111", // Throttle
        "0106", // STFT B1
        "0107", // LTFT B1
        "0142", // Control Module Voltage
        "015E", // Fuel Rate
        "010F", // Intake Air Temp
      )
  }
}

class AppSettingsRepository(private val context: Context) {

  private object Keys {
    val ADAPTER_IP = stringPreferencesKey("adapter_ip")
    val ADAPTER_PORT = intPreferencesKey("adapter_port")
    val TIMEOUT_MS = intPreferencesKey("timeout_ms")
    val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
    val POLLING_SPEED = stringPreferencesKey("polling_speed")
    val DARK_THEME = booleanPreferencesKey("dark_theme")
    val LANGUAGE = stringPreferencesKey("language")
    val FUEL_TYPE = stringPreferencesKey("fuel_type")
    val FUEL_DENSITY = doublePreferencesKey("fuel_density")
    val STOICH_AFR = doublePreferencesKey("stoich_afr")
    val SELECTED_PIDS = stringPreferencesKey("selected_live_pids")
  }

  val settingsFlow: Flow<AppSettings> =
    context.dataStore.data.map { prefs ->
      val fuelType =
        runCatching {
            FuelType.valueOf(prefs[Keys.FUEL_TYPE] ?: FuelType.GASOLINE.name)
          }
          .getOrDefault(FuelType.GASOLINE)
      val pollingSpeed =
        runCatching {
            PollingSpeed.valueOf(prefs[Keys.POLLING_SPEED] ?: PollingSpeed.BALANCED.name)
          }
          .getOrDefault(PollingSpeed.BALANCED)
      val language =
        runCatching {
            AppLanguage.valueOf(prefs[Keys.LANGUAGE] ?: AppLanguage.EN.name)
          }
          .getOrDefault(AppLanguage.EN)
      val pidsRaw = prefs[Keys.SELECTED_PIDS]
      val selectedPids =
        if (pidsRaw.isNullOrBlank()) AppSettings.DEFAULT_LIVE_PIDS
        else pidsRaw.split(",").filter { it.isNotBlank() }.toSet()

      AppSettings(
        adapterIp = prefs[Keys.ADAPTER_IP] ?: "192.168.0.10",
        adapterPort = prefs[Keys.ADAPTER_PORT] ?: 35000,
        timeoutMs = prefs[Keys.TIMEOUT_MS] ?: 3500,
        autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
        pollingSpeed = pollingSpeed,
        darkTheme = prefs[Keys.DARK_THEME] ?: true,
        language = language,
        fuelType = fuelType,
        fuelDensityKgPerL = prefs[Keys.FUEL_DENSITY] ?: fuelType.defaultDensityKgPerL,
        stoichAfr = prefs[Keys.STOICH_AFR] ?: fuelType.defaultStoichAfr,
        selectedLivePids = selectedPids,
      )
    }

  suspend fun updateAdapterConfig(
    ip: String,
    port: Int,
    timeoutMs: Int,
    autoReconnect: Boolean,
    pollingSpeed: PollingSpeed,
  ) {
    context.dataStore.edit { prefs ->
      prefs[Keys.ADAPTER_IP] = ip.trim()
      prefs[Keys.ADAPTER_PORT] = port.coerceIn(1, 65535)
      prefs[Keys.TIMEOUT_MS] = timeoutMs.coerceIn(500, 30000)
      prefs[Keys.AUTO_RECONNECT] = autoReconnect
      prefs[Keys.POLLING_SPEED] = pollingSpeed.name
    }
  }

  suspend fun setDarkTheme(enabled: Boolean) {
    context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
  }

  suspend fun setLanguage(language: AppLanguage) {
    context.dataStore.edit { it[Keys.LANGUAGE] = language.name }
  }

  suspend fun updateFuelConfig(fuelType: FuelType, densityKgPerL: Double, stoichAfr: Double) {
    context.dataStore.edit { prefs ->
      prefs[Keys.FUEL_TYPE] = fuelType.name
      prefs[Keys.FUEL_DENSITY] = densityKgPerL.coerceIn(0.3, 1.5)
      prefs[Keys.STOICH_AFR] = stoichAfr.coerceIn(5.0, 30.0)
    }
  }

  suspend fun updateSelectedPids(pids: Set<String>) {
    context.dataStore.edit { prefs ->
      prefs[Keys.SELECTED_PIDS] = pids.joinToString(",")
    }
  }
}

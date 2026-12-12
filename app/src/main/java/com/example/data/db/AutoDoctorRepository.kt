package com.example.data.db

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class AutoDoctorRepository(private val db: AutoDoctorDatabase) {
  private val vehicleDao = db.vehicleProfileDao()
  private val sessionDao = db.diagnosticSessionDao()
  private val fuelDao = db.fuelTestDao()
  private val recordingDao = db.liveRecordingDao()

  val vehicles: Flow<List<VehicleProfileEntity>> = vehicleDao.observeAll()
  val activeVehicle: Flow<VehicleProfileEntity?> = vehicleDao.observeActive()
  val diagnosticSessions: Flow<List<DiagnosticSessionEntity>> = sessionDao.observeAll()
  val fuelTests: Flow<List<FuelTestEntity>> = fuelDao.observeAll()
  val liveRecordings: Flow<List<LiveRecordingEntity>> = recordingDao.observeAll()

  suspend fun saveVehicle(profile: VehicleProfileEntity, setActive: Boolean = false): Long {
    return db.withTransaction {
      if (setActive) {
        vehicleDao.clearActiveFlags()
      }
      vehicleDao.insert(profile.copy(isActive = setActive || profile.isActive))
    }
  }

  suspend fun setActiveVehicle(id: Long) {
    db.withTransaction {
      vehicleDao.clearActiveFlags()
      vehicleDao.markActive(id)
    }
  }

  suspend fun updateActiveVehicleEcuInfo(
    vin: String,
    ecuName: String,
    calId: String,
    cvn: String,
    protocol: String,
  ) {
    val active = vehicleDao.getActiveOnce()
    if (active != null) {
      vehicleDao.update(
        active.copy(
          vin = vin.ifBlank { active.vin },
          ecuName = ecuName.ifBlank { active.ecuName },
          calibrationId = calId.ifBlank { active.calibrationId },
          cvn = cvn.ifBlank { active.cvn },
          protocol = protocol.ifBlank { active.protocol },
        )
      )
    }
  }

  suspend fun deleteVehicle(profile: VehicleProfileEntity) = vehicleDao.delete(profile)

  suspend fun saveDiagnosticSession(session: DiagnosticSessionEntity): Long =
    sessionDao.insert(session)

  suspend fun updateSessionNotes(id: Long, notes: String) = sessionDao.updateNotes(id, notes)

  suspend fun deleteDiagnosticSession(id: Long) = sessionDao.deleteById(id)

  suspend fun saveFuelTest(test: FuelTestEntity): Long = fuelDao.insert(test)

  suspend fun deleteFuelTest(id: Long) = fuelDao.deleteById(id)

  suspend fun saveLiveRecording(recording: LiveRecordingEntity): Long =
    recordingDao.insert(recording)

  suspend fun deleteLiveRecording(id: Long) = recordingDao.deleteById(id)

  suspend fun exportBackupJson(): String {
    val vehicles = vehicleDao.getAllOnce()
    val sessions = sessionDao.getAllOnce()
    val fuels = fuelDao.getAllOnce()
    val recordings = recordingDao.getAllOnce()

    val root = JSONObject()
    root.put("schemaVersion", 1)
    root.put("exportedAtMs", System.currentTimeMillis())

    root.put(
      "vehicles",
      JSONArray().apply {
        vehicles.forEach { v ->
          put(
            JSONObject().apply {
              put("id", v.id)
              put("make", v.make)
              put("model", v.model)
              put("year", v.year)
              put("engine", v.engine)
              put("vin", v.vin)
              put("ecuName", v.ecuName)
              put("calibrationId", v.calibrationId)
              put("cvn", v.cvn)
              put("protocol", v.protocol)
              put("isActive", v.isActive)
              put("createdAtMs", v.createdAtMs)
            }
          )
        }
      },
    )

    root.put(
      "sessions",
      JSONArray().apply {
        sessions.forEach { s ->
          put(
            JSONObject().apply {
              put("id", s.id)
              put("vehicleId", s.vehicleId ?: JSONObject.NULL)
              put("vehicleLabel", s.vehicleLabel)
              put("vin", s.vin)
              put("protocol", s.protocol)
              put("milOn", s.milOn ?: JSONObject.NULL)
              put("storedDtcCount", s.storedDtcCount)
              put("pendingDtcCount", s.pendingDtcCount)
              put("permanentDtcCount", s.permanentDtcCount)
              put("storedCodesJson", s.storedCodesJson)
              put("pendingCodesJson", s.pendingCodesJson)
              put("permanentCodesJson", s.permanentCodesJson)
              put("freezeFrameJson", s.freezeFrameJson)
              put("readinessJson", s.readinessJson)
              put("keySnapshotJson", s.keySnapshotJson)
              put("analysisSummaryJson", s.analysisSummaryJson)
              put("notes", s.notes)
              put("createdAtMs", s.createdAtMs)
            }
          )
        }
      },
    )

    root.put(
      "fuelTests",
      JSONArray().apply {
        fuels.forEach { f ->
          put(
            JSONObject().apply {
              put("id", f.id)
              put("vehicleId", f.vehicleId ?: JSONObject.NULL)
              put("vehicleLabel", f.vehicleLabel)
              put("testMode", f.testMode)
              put("fuelType", f.fuelType)
              put("calculationSource", f.calculationSource)
              put("durationSec", f.durationSec)
              put("avgLitersPerHour", f.avgLitersPerHour)
              put("avgLitersPer100Km", f.avgLitersPer100Km ?: JSONObject.NULL)
              put("kmPerLiter", f.kmPerLiter ?: JSONObject.NULL)
              put("totalFuelLiters", f.totalFuelLiters)
              put("totalDistanceKm", f.totalDistanceKm)
              put("avgSpeedKmh", f.avgSpeedKmh)
              put("maxSpeedKmh", f.maxSpeedKmh)
              put("avgRpm", f.avgRpm)
              put("acOnMarked", f.acOnMarked)
              put("notes", f.notes)
              put("createdAtMs", f.createdAtMs)
            }
          )
        }
      },
    )

    root.put(
      "liveRecordings",
      JSONArray().apply {
        recordings.forEach { r ->
          put(
            JSONObject().apply {
              put("id", r.id)
              put("vehicleLabel", r.vehicleLabel)
              put("sampleCount", r.sampleCount)
              put("durationSec", r.durationSec)
              put("csvContent", r.csvContent)
              put("summaryJson", r.summaryJson)
              put("createdAtMs", r.createdAtMs)
            }
          )
        }
      },
    )

    return root.toString(2)
  }

  suspend fun restoreBackupJson(jsonString: String) {
    val root = JSONObject(jsonString)
    val vehiclesArr = root.optJSONArray("vehicles") ?: JSONArray()
    val sessionsArr = root.optJSONArray("sessions") ?: JSONArray()
    val fuelsArr = root.optJSONArray("fuelTests") ?: JSONArray()
    val recArr = root.optJSONArray("liveRecordings") ?: JSONArray()

    db.withTransaction {
      vehicleDao.deleteAll()
      sessionDao.deleteAll()
      fuelDao.deleteAll()
      recordingDao.deleteAll()

      for (i in 0 until vehiclesArr.length()) {
        val o = vehiclesArr.getJSONObject(i)
        vehicleDao.insert(
          VehicleProfileEntity(
            id = o.optLong("id", 0L),
            make = o.optString("make", ""),
            model = o.optString("model", ""),
            year = o.optInt("year", 2020),
            engine = o.optString("engine", ""),
            vin = o.optString("vin", ""),
            ecuName = o.optString("ecuName", ""),
            calibrationId = o.optString("calibrationId", ""),
            cvn = o.optString("cvn", ""),
            protocol = o.optString("protocol", ""),
            isActive = o.optBoolean("isActive", false),
            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
          )
        )
      }

      for (i in 0 until sessionsArr.length()) {
        val o = sessionsArr.getJSONObject(i)
        sessionDao.insert(
          DiagnosticSessionEntity(
            id = o.optLong("id", 0L),
            vehicleId = if (o.isNull("vehicleId")) null else o.optLong("vehicleId"),
            vehicleLabel = o.optString("vehicleLabel", ""),
            vin = o.optString("vin", ""),
            protocol = o.optString("protocol", ""),
            milOn = if (o.isNull("milOn")) null else o.optBoolean("milOn"),
            storedDtcCount = o.optInt("storedDtcCount", 0),
            pendingDtcCount = o.optInt("pendingDtcCount", 0),
            permanentDtcCount = o.optInt("permanentDtcCount", 0),
            storedCodesJson = o.optString("storedCodesJson", "[]"),
            pendingCodesJson = o.optString("pendingCodesJson", "[]"),
            permanentCodesJson = o.optString("permanentCodesJson", "[]"),
            freezeFrameJson = o.optString("freezeFrameJson", "{}"),
            readinessJson = o.optString("readinessJson", "{}"),
            keySnapshotJson = o.optString("keySnapshotJson", "{}"),
            analysisSummaryJson = o.optString("analysisSummaryJson", "[]"),
            notes = o.optString("notes", ""),
            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
          )
        )
      }

      for (i in 0 until fuelsArr.length()) {
        val o = fuelsArr.getJSONObject(i)
        fuelDao.insert(
          FuelTestEntity(
            id = o.optLong("id", 0L),
            vehicleId = if (o.isNull("vehicleId")) null else o.optLong("vehicleId"),
            vehicleLabel = o.optString("vehicleLabel", ""),
            testMode = o.optString("testMode", "STATIONARY"),
            fuelType = o.optString("fuelType", "GASOLINE"),
            calculationSource = o.optString("calculationSource", "ESTIMATED_MAF"),
            durationSec = o.optLong("durationSec", 0L),
            avgLitersPerHour = o.optDouble("avgLitersPerHour", 0.0),
            avgLitersPer100Km =
              if (o.isNull("avgLitersPer100Km")) null else o.optDouble("avgLitersPer100Km"),
            kmPerLiter = if (o.isNull("kmPerLiter")) null else o.optDouble("kmPerLiter"),
            totalFuelLiters = o.optDouble("totalFuelLiters", 0.0),
            totalDistanceKm = o.optDouble("totalDistanceKm", 0.0),
            avgSpeedKmh = o.optDouble("avgSpeedKmh", 0.0),
            maxSpeedKmh = o.optDouble("maxSpeedKmh", 0.0),
            avgRpm = o.optDouble("avgRpm", 0.0),
            acOnMarked = o.optBoolean("acOnMarked", false),
            notes = o.optString("notes", ""),
            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
          )
        )
      }

      for (i in 0 until recArr.length()) {
        val o = recArr.getJSONObject(i)
        recordingDao.insert(
          LiveRecordingEntity(
            id = o.optLong("id", 0L),
            vehicleLabel = o.optString("vehicleLabel", ""),
            sampleCount = o.optInt("sampleCount", 0),
            durationSec = o.optLong("durationSec", 0L),
            csvContent = o.optString("csvContent", ""),
            summaryJson = o.optString("summaryJson", "{}"),
            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
          )
        )
      }
    }
  }
}

package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AutoDoctorDatabase
import com.example.data.db.AutoDoctorRepository
import com.example.data.db.DiagnosticSessionEntity
import com.example.data.db.FuelTestEntity
import com.example.data.db.VehicleProfileEntity
import com.example.domain.reports.ReportExporter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabaseAndReportsRobolectricTest {

  private lateinit var context: Context
  private lateinit var db: AutoDoctorDatabase
  private lateinit var repo: AutoDoctorRepository

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, AutoDoctorDatabase::class.java).allowMainThreadQueries().build()
    repo = AutoDoctorRepository(db)
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun `room database CRUD and json backup restore roundtrip`() = runTest {
    val vId =
      repo.saveVehicle(
        VehicleProfileEntity(
          make = "Toyota",
          model = "Camry",
          year = 2021,
          engine = "2.5L",
          vin = "4T1G11AK2MU123456",
        ),
        setActive = true,
      )
    assertTrue(vId > 0)

    repo.saveDiagnosticSession(
      DiagnosticSessionEntity(
        vehicleId = vId,
        vehicleLabel = "2021 Toyota Camry",
        vin = "4T1G11AK2MU123456",
        protocol = "ISO 15765-4 CAN",
        milOn = true,
        storedDtcCount = 1,
        pendingDtcCount = 0,
        permanentDtcCount = 0,
        storedCodesJson = "[\"P0171\"]",
        pendingCodesJson = "[]",
        permanentCodesJson = "[]",
        freezeFrameJson = "{}",
        readinessJson = "{}",
        keySnapshotJson = "{\"010C\":780}",
        analysisSummaryJson = "[\"Lean trend\"]",
        notes = "Checked intake boot",
      )
    )

    repo.saveFuelTest(
      FuelTestEntity(
        vehicleId = vId,
        vehicleLabel = "2021 Toyota Camry",
        testMode = "DRIVING",
        fuelType = "GASOLINE",
        calculationSource = "DIRECT_PID_015E",
        durationSec = 180,
        avgLitersPerHour = 4.2,
        avgLitersPer100Km = 6.8,
        kmPerLiter = 14.7,
        totalFuelLiters = 0.21,
        totalDistanceKm = 3.1,
        avgSpeedKmh = 62.0,
        maxSpeedKmh = 85.0,
        avgRpm = 1950.0,
        acOnMarked = false,
      )
    )

    val backupJson = repo.exportBackupJson()
    assertTrue(backupJson.contains("Toyota"))
    assertTrue(backupJson.contains("P0171"))

    // Wipe and restore
    repo.restoreBackupJson(backupJson)
    val vehiclesAfter = repo.vehicles.first()
    val sessionsAfter = repo.diagnosticSessions.first()
    val fuelsAfter = repo.fuelTests.first()

    assertEquals(1, vehiclesAfter.size)
    assertEquals("Camry", vehiclesAfter.first().model)
    assertEquals(1, sessionsAfter.size)
    assertEquals("Checked intake boot", sessionsAfter.first().notes)
    assertEquals(1, fuelsAfter.size)
  }

  @Test
  fun `offline pdf and csv reports generate non-empty files`() = runTest {
    val session =
      DiagnosticSessionEntity(
        id = 1L,
        vehicleId = 1L,
        vehicleLabel = "2020 Hyundai Elantra",
        vin = "KMHD84LF1LU000001",
        protocol = "ISO 15765-4 CAN",
        milOn = false,
        storedDtcCount = 0,
        pendingDtcCount = 0,
        permanentDtcCount = 0,
        storedCodesJson = "[]",
        pendingCodesJson = "[]",
        permanentCodesJson = "[]",
        freezeFrameJson = "{}",
        readinessJson = "{}",
        keySnapshotJson = "{}",
        analysisSummaryJson = "[]",
        notes = "Healthy baseline",
      )

    val pdf = ReportExporter.generateDiagnosticPdf(context, session, emptyList(), mapOf("010C" to 760.0))
    assertTrue(pdf.file.exists())
    assertTrue(pdf.file.length() > 100L)

    val csv = ReportExporter.generateSessionCsv(context, listOf(session), emptyList())
    assertTrue(csv.file.exists())
    val csvText = csv.file.readText()
    assertTrue(csvText.contains("2020 Hyundai Elantra"))
    assertTrue(csvText.contains("Healthy baseline"))
  }
}

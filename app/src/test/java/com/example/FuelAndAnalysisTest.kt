package com.example

import com.example.core.settings.FuelType
import com.example.domain.analysis.EngineHealthAnalyzer
import com.example.domain.fuel.FuelCalculationConfig
import com.example.domain.fuel.FuelCalculationSource
import com.example.domain.fuel.FuelConsumptionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FuelAndAnalysisTest {

  @Test
  fun `fuel engine prioritizes 015E over MAF estimation`() {
    val cfg = FuelCalculationConfig(FuelType.GASOLINE, 0.745, 14.7)
    val res =
      FuelConsumptionEngine.computeInstantFuelRate(
        readings = mapOf("015E" to 1.85, "0110" to 4.0),
        config = cfg,
      )
    assertEquals(FuelCalculationSource.DIRECT_PID_015E, res.source)
    assertEquals(1.85, res.litersPerHour!!, 0.001)
    assertEquals(30.833, res.mlPerMinute!!, 0.05)
  }

  @Test
  fun `fuel engine estimates from MAF, AFR, lambda, and configured fuel density`() {
    val dieselCfg = FuelCalculationConfig(FuelType.DIESEL, 0.832, 14.5)
    // MAF = 14.5 g/s, lambda = 2.0 -> effectiveAFR = 29.0 -> mass = 0.5 g/s -> L/h = (0.5*3.6)/0.832 = 2.1635
    val res =
      FuelConsumptionEngine.computeInstantFuelRate(
        readings = mapOf("0110" to 14.5, "0144" to 2.0),
        config = dieselCfg,
      )
    assertEquals(FuelCalculationSource.ESTIMATED_MAF, res.source)
    assertEquals(2.1635, res.litersPerHour!!, 0.01)
  }

  @Test
  fun `fuel engine returns unavailable when insufficient inputs and avoids infinity at zero speed`() {
    val cfg = FuelCalculationConfig(FuelType.GASOLINE, 0.745, 14.7)
    val res = FuelConsumptionEngine.computeInstantFuelRate(emptyMap(), cfg)
    assertEquals(FuelCalculationSource.UNAVAILABLE, res.source)
    assertNull(res.litersPerHour)

    assertNull(FuelConsumptionEngine.computeInstantLitersPer100Km(1.2, 0.0))
    assertNull(FuelConsumptionEngine.computeInstantLitersPer100Km(1.2, 0.5))
    assertEquals(7.5, FuelConsumptionEngine.computeInstantLitersPer100Km(6.0, 80.0)!!, 0.01)
  }

  @Test
  fun `engine health analyzer correlates multiple sensors and avoids single-sensor claims`() {
    // Single abnormal trim without corroborating LTFT should NOT raise vacuum leak
    val singleSensor = EngineHealthAnalyzer.analyze(mapOf("0106" to 14.0))
    assertTrue(singleSensor.isEmpty())

    // Correlated idle vacuum leak + low charging voltage + overheat
    val multiSensor =
      EngineHealthAnalyzer.analyze(
        mapOf(
          "010C" to 780.0,
          "010D" to 0.0,
          "0106" to 11.0,
          "0107" to 12.5,
          "010B" to 46.0,
          "0105" to 111.0,
          "0142" to 11.9,
        )
      )
    val ids = multiSensor.map { it.id }
    assertTrue(ids.contains("vacuum_leak"))
    assertTrue(ids.contains("coolant_overheat"))
    assertTrue(ids.contains("charging_low"))
  }
}

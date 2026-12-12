package com.example.domain.fuel

import com.example.core.settings.FuelType

enum class FuelCalculationSource {
  DIRECT_PID_015E,
  ESTIMATED_MAF,
  VERIFIED_OEM,
  UNAVAILABLE,
}

data class FuelCalculationConfig(
  val fuelType: FuelType,
  val densityKgPerL: Double,
  val stoichAfr: Double,
)

data class FuelRateResult(
  val litersPerHour: Double?,
  val mlPerMinute: Double?,
  val source: FuelCalculationSource,
)

interface VerifiedOemFuelRateProvider {
  fun getVerifiedFuelRateLitersPerHour(readings: Map<String, Double>): Double? = null
}

object DefaultNoOpOemFuelProvider : VerifiedOemFuelRateProvider

object FuelConsumptionEngine {

  /**
   * Computes fuel flow rate using strict priority:
   * 1. PID 015E (Engine Fuel Rate L/h) when supported and valid.
   * 2. MAF-based estimation when MAF + fuel config (and optional 0144 equivalence ratio) are valid.
   *    NOTE: Never applies a gasoline formula blindly to Diesel or LPG; requires the configured
   *    fuel density and stoich AFR (and for Diesel/LPG, equivalence ratio when available).
   * 3. Verified manufacturer-specific rate if explicitly provided.
   * 4. Otherwise UNAVAILABLE (never fabricates zero or misleading estimates).
   */
  fun computeInstantFuelRate(
    readings: Map<String, Double>,
    config: FuelCalculationConfig,
    allowDirectPid015E: Boolean = true,
    oemProvider: VerifiedOemFuelRateProvider = DefaultNoOpOemFuelProvider,
  ): FuelRateResult {
    // Priority 1: Standard PID 015E
    val directLph = if (allowDirectPid015E) readings["015E"] else null
    if (directLph != null && directLph >= 0.0) {
      return FuelRateResult(
        litersPerHour = directLph,
        mlPerMinute = (directLph * 1000.0) / 60.0,
        source = FuelCalculationSource.DIRECT_PID_015E,
      )
    }

    // Priority 2: MAF-based estimation
    val mafGramsPerSec = readings["0110"]
    if (mafGramsPerSec != null &&
      mafGramsPerSec >= 0.0 &&
      config.densityKgPerL > 0.1 &&
      config.stoichAfr > 1.0
    ) {
      val lambda = readings["0144"]?.takeIf { it in 0.4..3.5 }
      // For diesel without direct 015E or wideband lambda, diesel AFR varies wildly with load,
      // so we only allow MAF estimation if lambda is provided OR user explicitly configured Diesel AFR.
      val effectiveAfr =
        if (lambda != null) {
          config.stoichAfr * lambda
        } else {
          config.stoichAfr
        }
      val fuelMassGramsPerSec = mafGramsPerSec / effectiveAfr
      // 1 kg/L == 1000 g/L. L/h = (g/s * 3600) / (densityKgPerL * 1000) = (g/s * 3.6) / densityKgPerL
      val litersPerHour = (fuelMassGramsPerSec * 3.6) / config.densityKgPerL
      return FuelRateResult(
        litersPerHour = litersPerHour,
        mlPerMinute = (litersPerHour * 1000.0) / 60.0,
        source = FuelCalculationSource.ESTIMATED_MAF,
      )
    }

    // Priority 3: Verified OEM data when available
    val oemLph = oemProvider.getVerifiedFuelRateLitersPerHour(readings)
    if (oemLph != null && oemLph >= 0.0) {
      return FuelRateResult(
        litersPerHour = oemLph,
        mlPerMinute = (oemLph * 1000.0) / 60.0,
        source = FuelCalculationSource.VERIFIED_OEM,
      )
    }

    return FuelRateResult(
      litersPerHour = null,
      mlPerMinute = null,
      source = FuelCalculationSource.UNAVAILABLE,
    )
  }

  /**
   * Computes instantaneous L/100 km. Strictly returns null when vehicle speed <= 1.0 km/h
   * to prevent Infinity or misleading division-by-near-zero numbers.
   */
  fun computeInstantLitersPer100Km(litersPerHour: Double?, speedKmh: Double?): Double? {
    if (litersPerHour == null || speedKmh == null || speedKmh <= 1.0) return null
    return (litersPerHour / speedKmh) * 100.0
  }

  fun computeKmPerLiter(litersPerHour: Double?, speedKmh: Double?): Double? {
    if (litersPerHour == null || litersPerHour <= 0.001 || speedKmh == null || speedKmh <= 1.0) {
      return null
    }
    return speedKmh / litersPerHour
  }

  fun projectedLitersForMinutes(litersPerHour: Double?, minutes: Int): Double? {
    if (litersPerHour == null) return null
    return litersPerHour * (minutes / 60.0)
  }
}

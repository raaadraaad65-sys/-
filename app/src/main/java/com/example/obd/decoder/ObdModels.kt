package com.example.obd.decoder

enum class SensorCategory {
  ENGINE,
  AIR_INTAKE,
  FUEL,
  OXYGEN,
  ELECTRICAL,
  ADDITIONAL,
}

data class ObdPidDefinition(
  val pidHex: String, // e.g. "010C"
  val nameEn: String,
  val nameAr: String,
  val unit: String,
  val category: SensorCategory,
  val minExpected: Double,
  val maxExpected: Double,
  val decimals: Int = 1,
)

data class SensorStat(
  val pidHex: String,
  val current: Double?,
  val min: Double?,
  val max: Double?,
  val avg: Double?,
  val sampleCount: Int,
  val isSupported: Boolean,
  val timestampMs: Long = System.currentTimeMillis(),
)

data class ReadinessMonitor(
  val nameEn: String,
  val nameAr: String,
  val isSupported: Boolean,
  val isComplete: Boolean,
)

data class MilAndReadinessStatus(
  val milOn: Boolean,
  val dtcCountFromMil: Int,
  val isCompressionIgnition: Boolean,
  val monitors: List<ReadinessMonitor>,
)

data class FreezeFrameSnapshot(
  val dtcCode: String?,
  val readings: Map<String, Double>,
)

data class OnBoardMonitorResult(
  val testIdHex: String,
  val componentIdHex: String,
  val value: Int,
  val minLimit: Int,
  val maxLimit: Int,
  val passed: Boolean,
)

data class VehicleEcuInfo(
  val vin: String = "",
  val ecuName: String = "",
  val calibrationId: String = "",
  val cvn: String = "",
  val protocol: String = "",
)

enum class DtcCategory {
  STORED,
  PENDING,
  PERMANENT,
}

enum class DtcSeverity {
  LOW,
  MODERATE,
  HIGH,
  CRITICAL,
}

data class DtcRecord(
  val code: String,
  val category: DtcCategory,
  val titleEn: String,
  val titleAr: String,
  val causesEn: String,
  val causesAr: String,
  val symptomsEn: String,
  val symptomsAr: String,
  val instructionsEn: String,
  val instructionsAr: String,
  val repairChecksEn: String,
  val repairChecksAr: String,
  val severity: DtcSeverity,
)

data class DiagnosticModeVerification(
  val modeCommand: String,
  val verified: Boolean,
  val rawResponse: String,
  val errorDetail: String? = null,
  val timestampMs: Long = System.currentTimeMillis(),
)

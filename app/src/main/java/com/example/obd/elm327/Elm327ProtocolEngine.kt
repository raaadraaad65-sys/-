package com.example.obd.elm327

import com.example.obd.decoder.DiagnosticModeVerification
import com.example.obd.decoder.DtcCategory
import com.example.obd.decoder.DtcRecord
import com.example.obd.decoder.FreezeFrameSnapshot
import com.example.obd.decoder.MilAndReadinessStatus
import com.example.obd.decoder.ObdDecoder
import com.example.obd.decoder.ObdPidCatalog
import com.example.obd.decoder.OnBoardMonitorResult
import com.example.obd.decoder.SensorStat
import com.example.obd.decoder.VehicleEcuInfo
import com.example.obd.dtc.DtcDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ElmInitResult(
  val elmVersion: String,
  val protocolName: String,
  val protocolCode: String,
  val adapterVoltage: Double?,
  val supportedPids: Set<String>,
  val ecuReachable: Boolean,
  val ecuDiagnosticNotice: String? = null,
)

data class ClearDtcOutcome(
  val commandAccepted: Boolean,
  val rawResponse: String,
  val beforeStoredCount: Int,
  val afterStoredCount: Int,
  val beforePendingCount: Int,
  val afterPendingCount: Int,
  val remainingStored: List<DtcRecord>,
  val remainingPending: List<DtcRecord>,
  val afterPermanentCount: Int = 0,
  val afterMilOn: Boolean? = null,
  val freezeFrameCleared: Boolean = true,
  val afterPermanent: List<DtcRecord> = emptyList(),
  val afterMil: MilAndReadinessStatus? = null,
  val afterFreezeFrame: FreezeFrameSnapshot? = null,
  val errorDetail: String? = null,
)

class Elm327ProtocolEngine(private val transport: Elm327Transport) {

  private val _supportedPids = MutableStateFlow<Set<String>>(emptySet())
  val supportedPids: StateFlow<Set<String>> = _supportedPids.asStateFlow()

  private val _detectedProtocol = MutableStateFlow("")
  val detectedProtocol: StateFlow<String> = _detectedProtocol.asStateFlow()

  private val _elmVersion = MutableStateFlow("")
  val elmVersion: StateFlow<String> = _elmVersion.asStateFlow()

  private val _adapterVoltage = MutableStateFlow<Double?>(null)
  val adapterVoltage: StateFlow<Double?> = _adapterVoltage.asStateFlow()

  private val _ecuReachable = MutableStateFlow(false)
  val ecuReachable: StateFlow<Boolean> = _ecuReachable.asStateFlow()

  private val _sensorStats = MutableStateFlow<Map<String, SensorStat>>(emptyMap())
  val sensorStats: StateFlow<Map<String, SensorStat>> = _sensorStats.asStateFlow()

  private val _sensorHistory = MutableStateFlow<Map<String, List<Pair<Long, Double>>>>(emptyMap())
  val sensorHistory: StateFlow<Map<String, List<Pair<Long, Double>>>> = _sensorHistory.asStateFlow()

  private val _modeVerifications = MutableStateFlow<Map<String, DiagnosticModeVerification>>(emptyMap())
  val modeVerifications: StateFlow<Map<String, DiagnosticModeVerification>> = _modeVerifications.asStateFlow()

  private val runningSums = mutableMapOf<String, Double>()
  private val runningCounts = mutableMapOf<String, Int>()

  suspend fun initializeAndDiscover(protocolOverride: Int = 0): Result<ElmInitResult> {
    val atzRes = transport.sendCommand("ATZ", timeoutMs = 4500)
    if (atzRes.isFailure) {
      _ecuReachable.value = false
      return Result.failure(atzRes.exceptionOrNull() ?: IllegalStateException("ATZ failed"))
    }
    val elmVer = atzRes.getOrDefault("").ifBlank { "ELM327" }
    _elmVersion.value = elmVer

    // Mandatory standard initialization commands
    val protocolCmd = "ATSP${protocolOverride.coerceIn(0, 9)}"
    val initCommands = listOf("ATE0", "ATL0", "ATS0", "ATH0", protocolCmd, "ATAT1")
    for (cmd in initCommands) {
      val res = transport.sendCommand(cmd, timeoutMs = 3000)
      if (res.isFailure) {
        _ecuReachable.value = false
        return Result.failure(res.exceptionOrNull() ?: IllegalStateException("$cmd failed"))
      }
    }

    // Optional long-frame enable (some adapters return '?' cleanly without breaking initialization)
    transport.sendCommand("ATAL", timeoutMs = 2000)

    val voltageRaw = transport.sendCommand("ATRV", timeoutMs = 2500).getOrNull()
    val voltage = voltageRaw?.let { ObdDecoder.decodeAdapterVoltage(it) }
    _adapterVoltage.value = voltage

    // Probe ECU & discover supported PIDs (0100 triggers auto-protocol search if needed)
    val probe0100 = transport.sendCommand("0100", timeoutMs = 5500)
    val probeRaw = probe0100.getOrDefault("")
    val probeError = Elm327ResponseParser.classifyError(probeRaw)
    val ecuOk = probe0100.isSuccess && !Elm327ResponseParser.isErrorOrNoData(probeRaw)
    _ecuReachable.value = ecuOk

    val discovered =
      if (ecuOk) {
        discoverSupportedPidsFromInitial0100(probeRaw)
      } else {
        setOf("ATRV")
      }
    _supportedPids.value = discovered

    val dpRaw = transport.sendCommand("ATDP", timeoutMs = 2500).getOrDefault("")
    val dpnRaw = transport.sendCommand("ATDPN", timeoutMs = 2500).getOrDefault("")
    val protocol = formatProtocolName(dpRaw, dpnRaw)
    _detectedProtocol.value = protocol

    if (transport is TcpElm327Transport) {
      if (ecuOk) {
        transport.markConnected()
      } else {
        transport.markError(
          probeError ?: "ELM327 adapter responded ($elmVer), but vehicle ECU did not reply. Turn ignition ON."
        )
      }
    }

    return Result.success(
      ElmInitResult(
        elmVersion = elmVer,
        protocolName = protocol,
        protocolCode = dpnRaw.trim(),
        adapterVoltage = voltage,
        supportedPids = discovered,
        ecuReachable = ecuOk,
        ecuDiagnosticNotice = if (ecuOk) null else (probeError ?: "Vehicle ECU did not reply to 0100"),
      )
    )
  }

  private suspend fun discoverSupportedPidsFromInitial0100(initial0100Raw: String): Set<String> {
    val allSupported = mutableSetOf<String>()
    val firstFound = ObdDecoder.decodeSupportedPidsBitmask(initial0100Raw, 0x00)
    allSupported.addAll(firstFound)

    if (firstFound.contains("0120")) {
      val ranges = listOf(0x20, 0x40, 0x60, 0x80, 0xA0, 0xC0)
      for (base in ranges) {
        val cmd = "01" + base.toString(16).uppercase().padStart(2, '0')
        val raw = transport.sendCommand(cmd, timeoutMs = 5000).getOrNull() ?: break
        if (Elm327ResponseParser.isErrorOrNoData(raw)) break
        val found = ObdDecoder.decodeSupportedPidsBitmask(raw, base)
        allSupported.addAll(found)
        val nextRangePid = "01" + (base + 0x20).toString(16).uppercase().padStart(2, '0')
        if (!found.contains(nextRangePid)) break
      }
    }
    allSupported.add("ATRV")
    return allSupported
  }

  suspend fun discoverSupportedPids(): Set<String> {
    val firstRaw = transport.sendCommand("0100", timeoutMs = 5000).getOrNull()
    if (firstRaw == null || Elm327ResponseParser.isErrorOrNoData(firstRaw)) {
      val baseOnly = setOf("ATRV")
      _supportedPids.value = baseOnly
      return baseOnly
    }
    val discovered = discoverSupportedPidsFromInitial0100(firstRaw)
    _supportedPids.value = discovered
    return discovered
  }

  /**
   * Executes a safe read-only AT or standard OBD-II diagnostic probe command.
   * Rejects programming, security access, or undocumented write commands.
   */
  suspend fun sendSafeDiagnosticProbe(rawCommand: String): Result<String> {
    val cmd = rawCommand.trim().uppercase()
    val allowedAt =
      cmd.startsWith("AT") &&
        (cmd in setOf("ATZ", "ATI", "AT@1", "ATRV", "ATDP", "ATDPN", "ATE0", "ATL0", "ATS0", "ATH0", "ATAT1", "ATAL") ||
          cmd.matches(Regex("^ATSP[0-9A-C]$")))
    val allowedObd =
      cmd.matches(Regex("^(01|02|03|06|07|09|0A)[0-9A-F]{0,4}$"))
    if (!allowedAt && !allowedObd) {
      return Result.failure(
        SecurityException("Blocked command '$cmd': only read-only AT and standard OBD-II inspection commands are allowed.")
      )
    }
    return transport.sendCommand(cmd, timeoutMs = 4000)
  }

  suspend fun pollSinglePid(pidHex: String): Double? {
    val upper = pidHex.uppercase()
    val knownSupported = _supportedPids.value
    if (upper != "ATRV" && knownSupported.isNotEmpty() && !knownSupported.contains(upper)) {
      recordUnsupportedStat(upper)
      return null
    }

    val raw = transport.sendCommand(upper, timeoutMs = 2500).getOrNull()
    val value = raw?.let { ObdDecoder.decodePidValue(upper, it) }
    if (value != null) {
      recordValidStat(upper, value)
    } else {
      val currentMap = _sensorStats.value.toMutableMap()
      val prev = currentMap[upper]
      currentMap[upper] =
        (prev ?: SensorStat(upper, null, null, null, null, 0, isSupported = knownSupported.isEmpty() || knownSupported.contains(upper)))
          .copy(current = null, timestampMs = System.currentTimeMillis())
      _sensorStats.value = currentMap
    }
    return value
  }

  suspend fun pollSelectedPids(pids: Collection<String>): Map<String, Double?> {
    val results = linkedMapOf<String, Double?>()
    for (pid in pids) {
      results[pid] = pollSinglePid(pid)
    }
    return results
  }

  /**
   * Priority-aware polling cycle:
   * - Cycle 0 polls all supported requested PIDs (ordered with core priority PIDs first) for immediate baseline.
   * - Subsequent cycles poll fast-changing priority PIDs (RPM, Speed, MAF, MAP, Throttle, STFT) every tick,
   *   slow-changing priority PIDs (Coolant, LTFT, Control Module Voltage) every 3rd tick,
   *   and other user-selected supported PIDs in balanced chunks so ELM327 Wi-Fi adapters stay responsive.
   */
  suspend fun pollPriorityCycle(selectedPids: Collection<String>, cycleIndex: Int): Map<String, Double?> {
    val requested =
      selectedPids
        .map { it.trim().uppercase() }
        .filter { it.isNotEmpty() }
        .distinct()
        .sortedBy { ObdPidCatalog.priorityIndex(it) }

    val knownSupported = _supportedPids.value
    val supportedRequested = mutableListOf<String>()
    for (pid in requested) {
      if (pid != "ATRV" && knownSupported.isNotEmpty() && !knownSupported.contains(pid)) {
        if (_sensorStats.value[pid]?.isSupported != false) {
          recordUnsupportedStat(pid)
        }
      } else {
        supportedRequested.add(pid)
      }
    }

    // If ECU doesn't support 0142 (Control Module Voltage), fall back to adapter pin voltage ATRV on slow ticks
    val effectivePids = supportedRequested.toMutableList()
    if (!supportedRequested.contains("0142") || (knownSupported.isNotEmpty() && !knownSupported.contains("0142"))) {
      if (!effectivePids.contains("ATRV")) {
        effectivePids.add("ATRV")
      }
    }

    val fastPriority = effectivePids.filter { it in ObdPidCatalog.FAST_PRIORITY_PIDS }
    val slowPriority = effectivePids.filter { it in ObdPidCatalog.SLOW_PRIORITY_PIDS || it == "ATRV" }
    val extraPids = effectivePids.filter {
      it !in ObdPidCatalog.FAST_PRIORITY_PIDS && it !in ObdPidCatalog.SLOW_PRIORITY_PIDS && it != "ATRV"
    }

    val toPoll = linkedSetOf<String>()
    if (cycleIndex <= 0) {
      toPoll.addAll(fastPriority)
      toPoll.addAll(slowPriority)
      toPoll.addAll(extraPids)
    } else {
      toPoll.addAll(fastPriority)
      if (cycleIndex % 3 == 0) {
        toPoll.addAll(slowPriority)
      }
      if (extraPids.size <= 4) {
        toPoll.addAll(extraPids)
      } else {
        val chunkCount = (extraPids.size + 3) / 4
        val chunkIdx = cycleIndex % chunkCount
        val from = chunkIdx * 4
        val to = minOf(from + 4, extraPids.size)
        toPoll.addAll(extraPids.subList(from, to))
      }
    }

    val results = linkedMapOf<String, Double?>()
    for (pid in toPoll) {
      results[pid] = pollSinglePid(pid)
    }
    return results
  }

  fun resetStatistics() {
    runningSums.clear()
    runningCounts.clear()
    _sensorStats.value = emptyMap()
    _sensorHistory.value = emptyMap()
  }

  private fun recordUnsupportedStat(pidHex: String) {
    val currentMap = _sensorStats.value.toMutableMap()
    currentMap[pidHex] =
      SensorStat(
        pidHex = pidHex,
        current = null,
        min = null,
        max = null,
        avg = null,
        sampleCount = 0,
        isSupported = false,
      )
    _sensorStats.value = currentMap
  }

  private fun recordValidStat(pidHex: String, value: Double) {
    val now = System.currentTimeMillis()
    val prev = _sensorStats.value[pidHex]
    val newSum = (runningSums[pidHex] ?: 0.0) + value
    val newCount = (runningCounts[pidHex] ?: 0) + 1
    runningSums[pidHex] = newSum
    runningCounts[pidHex] = newCount

    val newMin = prev?.min?.let { minOf(it, value) } ?: value
    val newMax = prev?.max?.let { maxOf(it, value) } ?: value
    val newAvg = newSum / newCount

    val updatedStats = _sensorStats.value.toMutableMap()
    updatedStats[pidHex] =
      SensorStat(
        pidHex = pidHex,
        current = value,
        min = newMin,
        max = newMax,
        avg = newAvg,
        sampleCount = newCount,
        isSupported = true,
        timestampMs = now,
      )
    _sensorStats.value = updatedStats

    val historyMap = _sensorHistory.value.toMutableMap()
    val existing = historyMap[pidHex].orEmpty()
    val appended = if (existing.size >= 240) existing.drop(1) + (now to value) else existing + (now to value)
    historyMap[pidHex] = appended
    _sensorHistory.value = historyMap
  }

  private fun recordModeVerification(
    modeCommand: String,
    verified: Boolean,
    rawResponse: String,
    errorDetail: String? = null,
  ) {
    val updated = _modeVerifications.value.toMutableMap()
    updated[modeCommand] =
      DiagnosticModeVerification(
        modeCommand = modeCommand,
        verified = verified,
        rawResponse = rawResponse,
        errorDetail = errorDetail,
      )
    _modeVerifications.value = updated
  }

  private fun hasPositiveModeHeader(rawResponse: String, responseModeHex: String): Boolean {
    if (Elm327ResponseParser.isErrorOrNoData(rawResponse)) return false
    val upperMode = responseModeHex.uppercase()
    val lines = rawResponse.replace('\r', '\n').split('\n')
    for (rawLine in lines) {
      val afterColon =
        rawLine.indexOf(':').let { if (it in 1..3) rawLine.substring(it + 1) else rawLine }
      val hex = afterColon.replace(" ", "").uppercase()
      if (hex.isEmpty()) continue
      val idx = hex.indexOf(upperMode)
      if (idx != -1 && idx % 2 == 0) return true
    }
    return false
  }

  suspend fun readMilAndReadiness(): MilAndReadinessStatus? {
    val res = transport.sendCommand("0101", timeoutMs = 3000)
    if (res.isFailure) {
      recordModeVerification("0101", false, "", res.exceptionOrNull()?.message ?: "0101 transport failed")
      return null
    }
    val raw = res.getOrDefault("")
    val decoded = ObdDecoder.decodeMilAndReadiness(raw)
    if (decoded == null) {
      recordModeVerification(
        "0101",
        false,
        raw,
        Elm327ResponseParser.classifyError(raw) ?: "Invalid 0101 readiness frame",
      )
      return null
    }
    recordModeVerification("0101", true, raw)
    return decoded
  }

  private suspend fun readDtcMode(command: String, responseModeByte: Int, category: DtcCategory): List<DtcRecord> {
    val modeHex = responseModeByte.toString(16).uppercase().padStart(2, '0')
    val res = transport.sendCommand(command, timeoutMs = 4000)
    if (res.isFailure) {
      recordModeVerification(command, false, "", res.exceptionOrNull()?.message ?: "Mode $command transport failed")
      return emptyList()
    }
    val raw = res.getOrDefault("")
    val verified = hasPositiveModeHeader(raw, modeHex)
    if (!verified) {
      recordModeVerification(
        command,
        false,
        raw,
        Elm327ResponseParser.classifyError(raw) ?: "Missing expected $modeHex response header",
      )
      return emptyList()
    }
    recordModeVerification(command, true, raw)
    return ObdDecoder.decodeDtcCodes(raw, responseModeByte).map { DtcDatabase.lookup(it, category) }
  }

  suspend fun readStoredDtcs(): List<DtcRecord> = readDtcMode("03", 0x43, DtcCategory.STORED)

  suspend fun readPendingDtcs(): List<DtcRecord> = readDtcMode("07", 0x47, DtcCategory.PENDING)

  suspend fun readPermanentDtcs(): List<DtcRecord> = readDtcMode("0A", 0x4A, DtcCategory.PERMANENT)

  suspend fun readFreezeFrame(): FreezeFrameSnapshot? {
    val dtcRes = transport.sendCommand("020200", timeoutMs = 3000)
    val dtcRaw = dtcRes.getOrDefault("")
    val dtcCode = if (dtcRes.isSuccess) ObdDecoder.decodeFreezeFrameDtc(dtcRaw) else null

    val values = linkedMapOf<String, Double>()
    val pidNumsToQuery =
      if (dtcCode != null) {
        listOf(0x04, 0x05, 0x06, 0x07, 0x0B, 0x0C, 0x0D, 0x0E, 0x0F, 0x10, 0x11, 0x42)
      } else {
        // Probe core freeze-frame PIDs first to avoid 10+ unnecessary round-trips when no freeze frame is stored
        val probePids = listOf(0x0C, 0x05)
        var anyProbeValid = false
        for (pid in probePids) {
          val cmd = "02" + pid.toString(16).uppercase().padStart(2, '0') + "00"
          val raw = transport.sendCommand(cmd, timeoutMs = 2500).getOrNull() ?: continue
          val decoded = ObdDecoder.decodeMode02Value(pid, raw)
          if (decoded != null) {
            anyProbeValid = true
            values["01" + pid.toString(16).uppercase().padStart(2, '0')] = decoded
          }
        }
        if (anyProbeValid) listOf(0x04, 0x06, 0x07, 0x0B, 0x0D, 0x0E, 0x0F, 0x10, 0x11, 0x42) else emptyList()
      }

    for (pid in pidNumsToQuery) {
      val cmd = "02" + pid.toString(16).uppercase().padStart(2, '0') + "00"
      val raw = transport.sendCommand(cmd, timeoutMs = 2500).getOrNull() ?: continue
      val decoded = ObdDecoder.decodeMode02Value(pid, raw)
      if (decoded != null) {
        values["01" + pid.toString(16).uppercase().padStart(2, '0')] = decoded
      }
    }

    val verified = hasPositiveModeHeader(dtcRaw, "42") || values.isNotEmpty()
    recordModeVerification(
      "02",
      verified,
      dtcRaw.ifBlank { dtcRes.exceptionOrNull()?.message ?: "" },
      if (verified) null else (Elm327ResponseParser.classifyError(dtcRaw) ?: "No freeze frame stored"),
    )

    if (dtcCode == null && values.isEmpty()) return null
    return FreezeFrameSnapshot(dtcCode = dtcCode, readings = values)
  }

  suspend fun readOnBoardMonitors(): List<OnBoardMonitorResult> {
    val raw = transport.sendCommand("0601", timeoutMs = 3500).getOrNull() ?: return emptyList()
    return ObdDecoder.decodeMode06(raw)
  }

  suspend fun readVehicleInfo(): VehicleEcuInfo {
    val vinRaw = transport.sendCommand("0902", timeoutMs = 4500).getOrDefault("")
    val calRaw = transport.sendCommand("0904", timeoutMs = 4000).getOrDefault("")
    val cvnRaw = transport.sendCommand("0906", timeoutMs = 4000).getOrDefault("")
    val ecuRaw = transport.sendCommand("090A", timeoutMs = 4000).getOrDefault("")
    return VehicleEcuInfo(
      vin = ObdDecoder.decodeMode09Ascii(vinRaw, "02"),
      calibrationId = ObdDecoder.decodeMode09Ascii(calRaw, "04"),
      cvn = ObdDecoder.decodeMode09Cvn(cvnRaw),
      ecuName = ObdDecoder.decodeMode09Ascii(ecuRaw, "0A"),
      protocol = _detectedProtocol.value,
    )
  }

  suspend fun clearDtcsWithVerification(): ClearDtcOutcome {
    val beforeStored = readStoredDtcs()
    val beforePending = readPendingDtcs()

    val res = transport.sendCommand("04", timeoutMs = 5000)
    val rawRes = res.getOrDefault("")
    val nrcError = if (res.isFailure) (res.exceptionOrNull()?.message ?: "Mode 04 transport failed") else Elm327ResponseParser.classifyError(rawRes)
    val positive44 = hasPositiveModeHeader(rawRes, "44")
    val positiveOk = !Elm327ResponseParser.isErrorOrNoData(rawRes) && rawRes.trim().equals("OK", ignoreCase = true)
    val accepted = res.isSuccess && (positive44 || positiveOk) && nrcError == null

    recordModeVerification(
      "04",
      accepted,
      rawRes.ifBlank { nrcError ?: "" },
      if (accepted) null else (nrcError ?: "ECU did not confirm Mode 04 clear (expected 44)"),
    )

    val afterStored = readStoredDtcs()
    val afterPending = readPendingDtcs()
    val afterPermanent = readPermanentDtcs()
    val afterMil = readMilAndReadiness()
    val afterFreeze = readFreezeFrame()

    return ClearDtcOutcome(
      commandAccepted = accepted,
      rawResponse = rawRes,
      beforeStoredCount = beforeStored.size,
      afterStoredCount = afterStored.size,
      beforePendingCount = beforePending.size,
      afterPendingCount = afterPending.size,
      remainingStored = afterStored,
      remainingPending = afterPending,
      afterPermanentCount = afterPermanent.size,
      afterMilOn = afterMil?.milOn,
      freezeFrameCleared = afterFreeze == null,
      afterPermanent = afterPermanent,
      afterMil = afterMil,
      afterFreezeFrame = afterFreeze,
      errorDetail = if (accepted) null else (nrcError ?: "Mode 04 clear rejected or unconfirmed"),
    )
  }

  fun formatProtocolName(atdp: String, atdpn: String): String {
    val cleanDp = atdp.replace("AUTO,", "", ignoreCase = true).trim()
    if (cleanDp.isNotBlank() && !Elm327ResponseParser.isErrorOrNoData(cleanDp)) {
      return cleanDp
    }
    return when (atdpn.trim().uppercase().removePrefix("A")) {
      "1" -> "SAE J1850 PWM"
      "2" -> "SAE J1850 VPW"
      "3" -> "ISO 9141-2"
      "4" -> "ISO 14230-4 KWP (5 baud)"
      "5" -> "ISO 14230-4 KWP (Fast)"
      "6" -> "ISO 15765-4 CAN (11/500)"
      "7" -> "ISO 15765-4 CAN (29/500)"
      "8" -> "ISO 15765-4 CAN (11/250)"
      "9" -> "ISO 15765-4 CAN (29/250)"
      else -> "Auto / Unverified"
    }
  }

  fun allCatalogDefinitions() = ObdPidCatalog.allPids
}

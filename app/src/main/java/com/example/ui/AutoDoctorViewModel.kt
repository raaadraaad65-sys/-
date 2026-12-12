package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AutoDoctorApp
import com.example.core.i18n.AppLanguage
import com.example.core.settings.AppSettings
import com.example.core.settings.FuelType
import com.example.core.settings.PollingSpeed
import com.example.data.db.DiagnosticSessionEntity
import com.example.data.db.FuelTestEntity
import com.example.data.db.LiveRecordingEntity
import com.example.data.db.VehicleProfileEntity
import com.example.domain.analysis.DiagnosticFinding
import com.example.domain.analysis.EngineHealthAnalyzer
import com.example.domain.fuel.FuelCalculationConfig
import com.example.domain.fuel.FuelCalculationSource
import com.example.domain.fuel.FuelConsumptionEngine
import com.example.domain.reports.GeneratedReportFile
import com.example.domain.reports.ReportExporter
import com.example.obd.decoder.DiagnosticModeVerification
import com.example.obd.decoder.DtcRecord
import com.example.obd.decoder.FreezeFrameSnapshot
import com.example.obd.decoder.MilAndReadinessStatus
import com.example.obd.decoder.ObdPidCatalog
import com.example.obd.decoder.OnBoardMonitorResult
import com.example.obd.decoder.SensorStat
import com.example.obd.decoder.VehicleEcuInfo
import com.example.obd.demo.DemoObdTransport
import com.example.obd.elm327.ClearDtcOutcome
import com.example.obd.elm327.CommLogEntry
import com.example.obd.elm327.Elm327ProtocolEngine
import com.example.obd.elm327.Elm327Transport
import com.example.obd.elm327.TcpElm327Transport
import com.example.obd.elm327.TransportConnectionState
import com.example.obd.elm327.WifiBindingState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

enum class ScanStepStatus {
  PENDING,
  RUNNING,
  DONE,
  SKIPPED,
}

data class FullScanStep(
  val key: String,
  val status: ScanStepStatus = ScanStepStatus.PENDING,
  val detail: String = "",
)

data class FuelTestState(
  val isRunning: Boolean = false,
  val isDrivingMode: Boolean = false,
  val acOnMarked: Boolean = false,
  val elapsedSec: Long = 0L,
  val instantLitersPerHour: Double? = null,
  val instantMlPerMin: Double? = null,
  val instantLitersPer100Km: Double? = null,
  val avgLitersPer100Km: Double? = null,
  val kmPerLiter: Double? = null,
  val totalFuelLiters: Double = 0.0,
  val totalDistanceKm: Double = 0.0,
  val avgSpeedKmh: Double = 0.0,
  val maxSpeedKmh: Double = 0.0,
  val avgRpm: Double = 0.0,
  val source: FuelCalculationSource = FuelCalculationSource.UNAVAILABLE,
  val sampleCount: Int = 0,
)

data class DiagnosticSnapshotState(
  val milReadiness: MilAndReadinessStatus? = null,
  val storedDtcs: List<DtcRecord> = emptyList(),
  val pendingDtcs: List<DtcRecord> = emptyList(),
  val permanentDtcs: List<DtcRecord> = emptyList(),
  val freezeFrame: FreezeFrameSnapshot? = null,
  val mode06Results: List<OnBoardMonitorResult> = emptyList(),
  val ecuInfo: VehicleEcuInfo = VehicleEcuInfo(),
  val findings: List<DiagnosticFinding> = emptyList(),
  val lastClearOutcome: ClearDtcOutcome? = null,
  val modeVerifications: Map<String, DiagnosticModeVerification> = emptyMap(),
  val isScanningDtc: Boolean = false,
  val isClearingDtc: Boolean = false,
  val fullScanRunning: Boolean = false,
  val fullScanSteps: List<FullScanStep> = emptyList(),
  val fullScanCompletedOnce: Boolean = false,
)

class AutoDoctorViewModel(application: Application) : AndroidViewModel(application) {
  private val app = application as AutoDoctorApp
  val settingsRepo = app.settingsRepository
  val dbRepo = app.repository
  val wifiBinder = app.wifiBinder

  private val tcpTransport =
    TcpElm327Transport { host, port, timeoutMs ->
      wifiBinder.openBoundTcpSocket(host, port, timeoutMs)
    }
  private val demoTransport = DemoObdTransport()

  private val _activeTransport = MutableStateFlow<Elm327Transport>(tcpTransport)
  private var engine = Elm327ProtocolEngine(tcpTransport)

  val settings: StateFlow<AppSettings> =
    settingsRepo.settingsFlow.stateIn(
      viewModelScope,
      SharingStarted.Eagerly,
      AppSettings(),
    )

  val wifiState: StateFlow<WifiBindingState> = wifiBinder.state

  val vehicles: StateFlow<List<VehicleProfileEntity>> =
    dbRepo.vehicles.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val activeVehicle: StateFlow<VehicleProfileEntity?> =
    dbRepo.activeVehicle.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  val diagnosticSessions: StateFlow<List<DiagnosticSessionEntity>> =
    dbRepo.diagnosticSessions.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      emptyList(),
    )

  val fuelTests: StateFlow<List<FuelTestEntity>> =
    dbRepo.fuelTests.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val liveRecordings: StateFlow<List<LiveRecordingEntity>> =
    dbRepo.liveRecordings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  private val _connectionState = MutableStateFlow(TransportConnectionState.DISCONNECTED)
  val connectionState: StateFlow<TransportConnectionState> = _connectionState.asStateFlow()

  private val _isDemoMode = MutableStateFlow(false)
  val isDemoMode: StateFlow<Boolean> = _isDemoMode.asStateFlow()

  private val _commLogs = MutableStateFlow<List<CommLogEntry>>(emptyList())
  val commLogs: StateFlow<List<CommLogEntry>> = _commLogs.asStateFlow()

  private val _lastError = MutableStateFlow<String?>(null)
  val lastError: StateFlow<String?> = _lastError.asStateFlow()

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

  private val _isLivePolling = MutableStateFlow(false)
  val isLivePolling: StateFlow<Boolean> = _isLivePolling.asStateFlow()

  private val _diagState = MutableStateFlow(DiagnosticSnapshotState())
  val diagState: StateFlow<DiagnosticSnapshotState> = _diagState.asStateFlow()

  private val _fuelState = MutableStateFlow(FuelTestState())
  val fuelState: StateFlow<FuelTestState> = _fuelState.asStateFlow()

  private val _statusBannerMessage = MutableStateFlow<String?>(null)
  val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()

  private val _lastGeneratedReport = MutableStateFlow<GeneratedReportFile?>(null)
  val lastGeneratedReport: StateFlow<GeneratedReportFile?> = _lastGeneratedReport.asStateFlow()

  private var transportObserverJob: Job? = null
  private var engineObserverJob: Job? = null
  private var livePollingJob: Job? = null
  private var fuelTestJob: Job? = null
  private val liveCsvBuffer = mutableListOf<String>()
  private var liveRecordingStartMs: Long = 0L

  init {
    bindTransportAndEngine(tcpTransport)
  }

  private fun bindTransportAndEngine(transport: Elm327Transport) {
    _activeTransport.value = transport
    _isDemoMode.value = transport.isDemoMode
    engine = Elm327ProtocolEngine(transport)

    transportObserverJob?.cancel()
    transportObserverJob =
      viewModelScope.launch {
        launch { transport.connectionState.collect { _connectionState.value = it } }
        launch { transport.commLogs.collect { _commLogs.value = it } }
        launch { transport.lastError.collect { _lastError.value = it } }
      }

    engineObserverJob?.cancel()
    engineObserverJob =
      viewModelScope.launch {
        launch { engine.supportedPids.collect { _supportedPids.value = it } }
        launch { engine.detectedProtocol.collect { _detectedProtocol.value = it } }
        launch { engine.elmVersion.collect { _elmVersion.value = it } }
        launch { engine.adapterVoltage.collect { _adapterVoltage.value = it } }
        launch { engine.ecuReachable.collect { _ecuReachable.value = it } }
        launch { engine.sensorStats.collect { _sensorStats.value = it } }
        launch { engine.sensorHistory.collect { _sensorHistory.value = it } }
        launch {
          engine.modeVerifications.collect { verifications ->
            _diagState.update { it.copy(modeVerifications = verifications) }
          }
        }
      }
  }

  fun connectRealAdapter(
    ip: String,
    port: Int,
    timeoutMs: Int,
    autoReconnect: Boolean,
    pollingSpeed: PollingSpeed,
    protocolOverride: Int = 0,
  ) {
    viewModelScope.launch {
      stopAllPolling()
      settingsRepo.updateAdapterConfig(ip, port, timeoutMs, autoReconnect, pollingSpeed)
      if (_isDemoMode.value) {
        demoTransport.disconnect()
      }
      bindTransportAndEngine(tcpTransport)

      val tcpResult = tcpTransport.connect(ip, port, timeoutMs, autoReconnect)
      if (tcpResult.isSuccess) {
        val initRes = engine.initializeAndDiscover(protocolOverride = protocolOverride)
        if (initRes.isSuccess) {
          val init = initRes.getOrNull()!!
          if (init.ecuReachable) {
            if (init.protocolName.isNotBlank()) {
              dbRepo.updateActiveVehicleEcuInfo(
                vin = "",
                ecuName = "",
                calId = "",
                cvn = "",
                protocol = init.protocolName,
              )
            }
            val mil = engine.readMilAndReadiness()
            _diagState.update { it.copy(milReadiness = mil) }
            val initialPriorityPids =
              (ObdPidCatalog.PRIORITY_LIVE_PIDS +
                  if (!init.supportedPids.contains("0142")) listOf("ATRV") else emptyList())
                .distinct()
            engine.pollSelectedPids(initialPriorityPids)
            startLivePolling()
          }
        } else {
          tcpTransport.markError(
            initRes.exceptionOrNull()?.message ?: "ELM327 initialization failed"
          )
        }
      }
    }
  }

  fun sendSafeProbeCommand(command: String) {
    viewModelScope.launch {
      val res = engine.sendSafeDiagnosticProbe(command)
      res.onFailure { err ->
        _statusBannerMessage.value = err.message ?: "Command rejected"
      }
    }
  }

  fun startDemoMode() {
    viewModelScope.launch {
      stopAllPolling()
      tcpTransport.disconnect()
      bindTransportAndEngine(demoTransport)
      demoTransport.connect("demo", 0, 1000, false)
      val initRes = engine.initializeAndDiscover()
      if (initRes.isSuccess) {
        val mil = engine.readMilAndReadiness()
        _diagState.update {
          it.copy(
            milReadiness = mil,
            ecuInfo =
              VehicleEcuInfo(
                vin = "DEMO-JTDKN3DP8J301",
                ecuName = "DEMO-ECM",
                calibrationId = "3056700A",
                cvn = "A4B29C1F",
                protocol = "AUTO, ISO 15765-4 (CAN 11/500) [DEMO]",
              ),
          )
        }
        startLivePolling()
      }
    }
  }

  fun disconnectAdapter() {
    viewModelScope.launch {
      stopAllPolling()
      _activeTransport.value.disconnect()
      if (_isDemoMode.value) {
        bindTransportAndEngine(tcpTransport)
      }
    }
  }

  fun clearLogs() {
    _activeTransport.value.clearLogs()
  }

  fun startLivePolling() {
    if (livePollingJob?.isActive == true) return
    val state = _connectionState.value
    if (state != TransportConnectionState.CONNECTED && state != TransportConnectionState.DEMO) {
      return
    }
    _isLivePolling.value = true
    liveCsvBuffer.clear()
    liveRecordingStartMs = System.currentTimeMillis()
    livePollingJob =
      viewModelScope.launch {
        var cycleIndex = 0
        while (isActive && _isLivePolling.value) {
          val cfg = settings.value
          val selected = cfg.selectedLivePids.ifEmpty { AppSettings.DEFAULT_LIVE_PIDS }
          val orderedPids =
            (selected + ObdPidCatalog.PRIORITY_LIVE_PIDS)
              .distinct()
              .filter { selected.contains(it) }
              .sortedBy { ObdPidCatalog.priorityIndex(it) }
          val pollResults = engine.pollPriorityCycle(orderedPids, cycleIndex)
          appendCsvRow(orderedPids, pollResults)
          cycleIndex++
          delay(cfg.pollingSpeed.intervalMs)
        }
      }
  }

  fun pauseLivePolling() {
    _isLivePolling.value = false
    livePollingJob?.cancel()
    livePollingJob = null
  }

  fun resetLiveStats() {
    engine.resetStatistics()
    liveCsvBuffer.clear()
  }

  private fun appendCsvRow(columns: List<String>, cycleValues: Map<String, Double?>) {
    if (liveCsvBuffer.isEmpty()) {
      val header = "timestamp_ms," + columns.joinToString(",")
      liveCsvBuffer.add(header)
    }
    val latestStats = _sensorStats.value
    val row =
      "${System.currentTimeMillis()}," +
        columns.joinToString(",") { pid ->
          val v =
            if (cycleValues.containsKey(pid)) cycleValues[pid]
            else latestStats[pid]?.current
          v?.let { String.format(java.util.Locale.US, "%.3f", it) } ?: "N/A"
        }
    if (liveCsvBuffer.size >= 3600) {
      liveCsvBuffer.removeAt(1)
    }
    liveCsvBuffer.add(row)
  }

  fun exportLiveCsvAndSave(isArabic: Boolean) {
    viewModelScope.launch {
      val content =
        if (liveCsvBuffer.isNotEmpty()) {
          liveCsvBuffer.joinToString("\n")
        } else {
          val stats = _sensorStats.value
          buildString {
            appendLine("pid,name,current,min,max,avg,unit")
            stats.forEach { (pid, s) ->
              val def = ObdPidCatalog.byPid[pid]
              appendLine(
                "$pid,${def?.nameEn ?: pid},${s.current ?: "N/A"},${s.min ?: "N/A"},${s.max ?: "N/A"},${s.avg ?: "N/A"},${def?.unit ?: ""}"
              )
            }
          }
        }
      val file = ReportExporter.exportLiveTelemetryCsv(app, content)
      _lastGeneratedReport.value = file
      if (!_isDemoMode.value && liveCsvBuffer.size > 1) {
        val dur = ((System.currentTimeMillis() - liveRecordingStartMs) / 1000L).coerceAtLeast(1L)
        dbRepo.saveLiveRecording(
          LiveRecordingEntity(
            vehicleLabel = activeVehicleLabel(isArabic),
            sampleCount = liveCsvBuffer.size - 1,
            durationSec = dur,
            csvContent = content,
            summaryJson = "{}",
          )
        )
      }
      _statusBannerMessage.value = file.title
    }
  }

  fun runFullDiagnosticScan() {
    if (_diagState.value.fullScanRunning) return
    val state = _connectionState.value
    if (state != TransportConnectionState.CONNECTED && state != TransportConnectionState.DEMO) {
      return
    }
    viewModelScope.launch {
      val wasPolling = _isLivePolling.value
      pauseLivePolling()

      val stepKeys =
        listOf(
          "init",
          "pids",
          "mil",
          "stored",
          "pending",
          "permanent",
          "freeze",
          "info",
          "analysis",
        )
      var steps = stepKeys.map { FullScanStep(it, ScanStepStatus.PENDING) }

      fun updateStep(key: String, status: ScanStepStatus, detail: String = "") {
        steps = steps.map { if (it.key == key) it.copy(status = status, detail = detail) else it }
        _diagState.update { it.copy(fullScanSteps = steps) }
      }

      _diagState.update { it.copy(fullScanRunning = true, fullScanSteps = steps) }

      updateStep("init", ScanStepStatus.RUNNING)
      val proto = _detectedProtocol.value.ifBlank { engine.initializeAndDiscover().getOrNull()?.protocolName ?: "" }
      updateStep("init", ScanStepStatus.DONE, proto)

      updateStep("pids", ScanStepStatus.RUNNING)
      val supported = engine.discoverSupportedPids()
      updateStep("pids", ScanStepStatus.DONE, "${supported.size} PIDs")

      updateStep("mil", ScanStepStatus.RUNNING)
      val mil = engine.readMilAndReadiness()
      updateStep("mil", ScanStepStatus.DONE, if (mil?.milOn == true) "MIL ON" else "MIL OFF")

      updateStep("stored", ScanStepStatus.RUNNING)
      val stored = engine.readStoredDtcs()
      updateStep("stored", ScanStepStatus.DONE, "${stored.size}")

      updateStep("pending", ScanStepStatus.RUNNING)
      val pending = engine.readPendingDtcs()
      updateStep("pending", ScanStepStatus.DONE, "${pending.size}")

      updateStep("permanent", ScanStepStatus.RUNNING)
      val permanent = engine.readPermanentDtcs()
      updateStep("permanent", ScanStepStatus.DONE, "${permanent.size}")

      updateStep("freeze", ScanStepStatus.RUNNING)
      val freeze = engine.readFreezeFrame()
      updateStep("freeze", if (freeze != null) ScanStepStatus.DONE else ScanStepStatus.SKIPPED, freeze?.dtcCode ?: "None")

      updateStep("info", ScanStepStatus.RUNNING)
      val ecuInfo = engine.readVehicleInfo()
      val mode06 = engine.readOnBoardMonitors()
      updateStep("info", ScanStepStatus.DONE, ecuInfo.vin.ifBlank { "OK" })

      updateStep("analysis", ScanStepStatus.RUNNING)
      val snapshotReadings =
        engine.pollSelectedPids(
          listOf("010C", "010D", "0105", "0104", "0110", "010B", "0133", "0106", "0107", "0114", "0115", "0142", "0111", "011F")
        ).mapNotNull { (k, v) -> v?.let { k to it } }.toMap()
      val findings = EngineHealthAnalyzer.analyze(snapshotReadings)
      updateStep("analysis", ScanStepStatus.DONE, "${findings.size} findings")

      if (!_isDemoMode.value && (ecuInfo.vin.isNotBlank() || ecuInfo.ecuName.isNotBlank())) {
        dbRepo.updateActiveVehicleEcuInfo(
          vin = ecuInfo.vin,
          ecuName = ecuInfo.ecuName,
          calId = ecuInfo.calibrationId,
          cvn = ecuInfo.cvn,
          protocol = ecuInfo.protocol,
        )
      }

      _diagState.update {
        it.copy(
          milReadiness = mil,
          storedDtcs = stored,
          pendingDtcs = pending,
          permanentDtcs = permanent,
          freezeFrame = freeze,
          mode06Results = mode06,
          ecuInfo = ecuInfo,
          findings = findings,
          fullScanRunning = false,
          fullScanCompletedOnce = true,
        )
      }

      if (wasPolling) startLivePolling()
    }
  }

  fun scanDtcsOnly() {
    val state = _connectionState.value
    if (state != TransportConnectionState.CONNECTED && state != TransportConnectionState.DEMO) return
    viewModelScope.launch {
      val wasPolling = _isLivePolling.value
      pauseLivePolling()
      _diagState.update { it.copy(isScanningDtc = true, lastClearOutcome = null) }
      val mil = engine.readMilAndReadiness()
      val stored = engine.readStoredDtcs()
      val pending = engine.readPendingDtcs()
      val permanent = engine.readPermanentDtcs()
      val freeze = engine.readFreezeFrame()
      // Also poll vehicle speed so Clear DTC safety verification knows current speed
      engine.pollSinglePid("010D")
      _diagState.update {
        it.copy(
          milReadiness = mil,
          storedDtcs = stored,
          pendingDtcs = pending,
          permanentDtcs = permanent,
          freezeFrame = freeze,
          isScanningDtc = false,
        )
      }
      if (wasPolling) startLivePolling()
    }
  }

  fun clearDtcs() {
    val state = _connectionState.value
    if (state != TransportConnectionState.CONNECTED && state != TransportConnectionState.DEMO) return
    viewModelScope.launch {
      val wasPolling = _isLivePolling.value
      pauseLivePolling()
      _diagState.update { it.copy(isClearingDtc = true) }
      val outcome = engine.clearDtcsWithVerification()
      _diagState.update {
        it.copy(
          milReadiness = outcome.afterMil,
          storedDtcs = outcome.remainingStored,
          pendingDtcs = outcome.remainingPending,
          permanentDtcs = outcome.afterPermanent,
          freezeFrame = outcome.afterFreezeFrame,
          lastClearOutcome = outcome,
          isClearingDtc = false,
        )
      }
      if (wasPolling) startLivePolling()
    }
  }

  fun readVehicleInfoOnly() {
    val state = _connectionState.value
    if (state != TransportConnectionState.CONNECTED && state != TransportConnectionState.DEMO) return
    viewModelScope.launch {
      val wasPolling = _isLivePolling.value
      pauseLivePolling()
      val info = engine.readVehicleInfo()
      _diagState.update { it.copy(ecuInfo = info) }
      if (!_isDemoMode.value && (info.vin.isNotBlank() || info.ecuName.isNotBlank())) {
        dbRepo.updateActiveVehicleEcuInfo(info.vin, info.ecuName, info.calibrationId, info.cvn, info.protocol)
      }
      if (wasPolling) startLivePolling()
    }
  }

  fun runEngineHealthAnalysis() {
    viewModelScope.launch {
      val state = _connectionState.value
      val currentReadings =
        if (state == TransportConnectionState.CONNECTED || state == TransportConnectionState.DEMO) {
          val wasPolling = _isLivePolling.value
          pauseLivePolling()
          val res =
            engine
              .pollSelectedPids(
                listOf("010C", "010D", "0105", "0104", "0110", "010B", "0133", "0106", "0107", "0108", "0109", "0114", "0115", "0142", "0111", "011F")
              )
              .mapNotNull { (k, v) -> v?.let { k to it } }
              .toMap()
          if (wasPolling) startLivePolling()
          res
        } else {
          _sensorStats.value.mapNotNull { (k, s) -> s.current?.let { k to it } }.toMap()
        }
      val findings = EngineHealthAnalyzer.analyze(currentReadings)
      _diagState.update { it.copy(findings = findings) }
    }
  }

  fun startFuelTest(drivingMode: Boolean) {
    val state = _connectionState.value
    if (state != TransportConnectionState.CONNECTED && state != TransportConnectionState.DEMO) return
    fuelTestJob?.cancel()
    pauseLivePolling()

    _fuelState.value = FuelTestState(isRunning = true, isDrivingMode = drivingMode)
    fuelTestJob =
      viewModelScope.launch {
        var lastTickMs = System.currentTimeMillis()
        var totalFuel = 0.0
        var totalDist = 0.0
        var speedSum = 0.0
        var maxSpd = 0.0
        var rpmSum = 0.0
        var samples = 0
        val startMs = lastTickMs

        while (isActive && _fuelState.value.isRunning) {
          val pids = listOf("015E", "0110", "0144", "010D", "010C", "0105", "0104", "0106", "0107")
          val polled = engine.pollSelectedPids(pids).mapNotNull { (k, v) -> v?.let { k to it } }.toMap()
          val now = System.currentTimeMillis()
          val dtHours = ((now - lastTickMs).coerceIn(50L, 5000L)) / 3600000.0
          lastTickMs = now

          val cfg = settings.value
          val fuelCfg = FuelCalculationConfig(cfg.fuelType, cfg.fuelDensityKgPerL, cfg.stoichAfr)
          val supported015E = _supportedPids.value.contains("015E") || polled.containsKey("015E")
          val rate = FuelConsumptionEngine.computeInstantFuelRate(polled, fuelCfg, allowDirectPid015E = supported015E)

          val speed = polled["010D"] ?: 0.0
          val rpm = polled["010C"] ?: 0.0
          samples++
          speedSum += speed
          rpmSum += rpm
          if (speed > maxSpd) maxSpd = speed

          if (rate.litersPerHour != null) {
            totalFuel += rate.litersPerHour * dtHours
          }
          totalDist += speed * dtHours

          val instL100 = FuelConsumptionEngine.computeInstantLitersPer100Km(rate.litersPerHour, speed)
          val avgL100 =
            if (totalDist > 0.02 && totalFuel > 0.0) (totalFuel / totalDist) * 100.0 else null
          val kmPerL = FuelConsumptionEngine.computeKmPerLiter(rate.litersPerHour, speed)

          _fuelState.update {
            it.copy(
              elapsedSec = (now - startMs) / 1000L,
              instantLitersPerHour = rate.litersPerHour,
              instantMlPerMin = rate.mlPerMinute,
              instantLitersPer100Km = instL100,
              avgLitersPer100Km = avgL100,
              kmPerLiter = kmPerL,
              totalFuelLiters = totalFuel,
              totalDistanceKm = totalDist,
              avgSpeedKmh = speedSum / samples,
              maxSpeedKmh = maxSpd,
              avgRpm = rpmSum / samples,
              source = rate.source,
              sampleCount = samples,
            )
          }
          delay(cfg.pollingSpeed.intervalMs)
        }
      }
  }

  fun stopFuelTest() {
    fuelTestJob?.cancel()
    fuelTestJob = null
    _fuelState.update { it.copy(isRunning = false) }
  }

  fun toggleFuelAcMarker() {
    _fuelState.update { it.copy(acOnMarked = !it.acOnMarked) }
  }

  fun saveFuelTest(isArabic: Boolean) {
    if (_isDemoMode.value) {
      _statusBannerMessage.value =
        if (isArabic) "البيانات التجريبية معزولة ولا تُحفظ في سجل المركبات الحقيقي"
        else "Demo mode is isolated and not saved to live vehicle history."
      return
    }
    val f = _fuelState.value
    if (f.sampleCount == 0) return
    val lph =
      if (f.elapsedSec > 0 && f.totalFuelLiters > 0) (f.totalFuelLiters / (f.elapsedSec / 3600.0))
      else (f.instantLitersPerHour ?: 0.0)
    viewModelScope.launch {
      dbRepo.saveFuelTest(
        FuelTestEntity(
          vehicleId = activeVehicle.value?.id,
          vehicleLabel = activeVehicleLabel(isArabic),
          testMode = if (f.isDrivingMode) "DRIVING" else "STATIONARY",
          fuelType = settings.value.fuelType.name,
          calculationSource = f.source.name,
          durationSec = f.elapsedSec,
          avgLitersPerHour = lph,
          avgLitersPer100Km = f.avgLitersPer100Km,
          kmPerLiter = f.kmPerLiter,
          totalFuelLiters = f.totalFuelLiters,
          totalDistanceKm = f.totalDistanceKm,
          avgSpeedKmh = f.avgSpeedKmh,
          maxSpeedKmh = f.maxSpeedKmh,
          avgRpm = f.avgRpm,
          acOnMarked = f.acOnMarked,
        )
      )
      _statusBannerMessage.value =
        if (isArabic) "تم حفظ اختبار الوقود" else "Fuel test saved offline."
    }
  }

  fun saveCurrentDiagnosticSession(isArabic: Boolean, notes: String = "") {
    if (_isDemoMode.value) {
      _statusBannerMessage.value =
        if (isArabic) "البيانات التجريبية معزولة ولا تُحفظ في سجل المركبات الحقيقي"
        else "Demo mode is isolated and not saved to live vehicle history."
      return
    }
    viewModelScope.launch {
      val d = _diagState.value
      val snapshotObj = JSONObject()
      _sensorStats.value.forEach { (pid, s) ->
        if (s.current != null) snapshotObj.put(pid, s.current)
      }
      val freezeObj = JSONObject()
      d.freezeFrame?.let { ff ->
        freezeObj.put("dtc", ff.dtcCode ?: "")
        ff.readings.forEach { (k, v) -> freezeObj.put(k, v) }
      }
      val readinessObj = JSONObject()
      d.milReadiness?.monitors?.forEach { m ->
        readinessObj.put(m.nameEn, if (!m.isSupported) "N/A" else if (m.isComplete) "READY" else "INCOMPLETE")
      }
      val analysisArr = JSONArray().apply {
        d.findings.forEach { put(if (isArabic) it.titleAr else it.titleEn) }
      }

      dbRepo.saveDiagnosticSession(
        DiagnosticSessionEntity(
          vehicleId = activeVehicle.value?.id,
          vehicleLabel = activeVehicleLabel(isArabic),
          vin = d.ecuInfo.vin.ifBlank { activeVehicle.value?.vin.orEmpty() },
          protocol = _detectedProtocol.value.ifBlank { d.ecuInfo.protocol },
          milOn = d.milReadiness?.milOn,
          storedDtcCount = d.storedDtcs.size,
          pendingDtcCount = d.pendingDtcs.size,
          permanentDtcCount = d.permanentDtcs.size,
          storedCodesJson = JSONArray(d.storedDtcs.map { it.code }).toString(),
          pendingCodesJson = JSONArray(d.pendingDtcs.map { it.code }).toString(),
          permanentCodesJson = JSONArray(d.permanentDtcs.map { it.code }).toString(),
          freezeFrameJson = freezeObj.toString(),
          readinessJson = readinessObj.toString(),
          keySnapshotJson = snapshotObj.toString(),
          analysisSummaryJson = analysisArr.toString(),
          notes = notes,
        )
      )
      _statusBannerMessage.value =
        if (isArabic) "تم حفظ جلسة الفحص في السجل" else "Diagnostic session saved to history."
    }
  }

  fun updateSessionNotes(id: Long, notes: String) {
    viewModelScope.launch { dbRepo.updateSessionNotes(id, notes) }
  }

  fun deleteSession(id: Long) {
    viewModelScope.launch { dbRepo.deleteDiagnosticSession(id) }
  }

  fun deleteFuelTest(id: Long) {
    viewModelScope.launch { dbRepo.deleteFuelTest(id) }
  }

  fun saveVehicleProfile(make: String, model: String, year: Int, engineDesc: String, setActive: Boolean) {
    viewModelScope.launch {
      dbRepo.saveVehicle(
        VehicleProfileEntity(
          make = make.trim(),
          model = model.trim(),
          year = year,
          engine = engineDesc.trim(),
          vin = _diagState.value.ecuInfo.vin,
          ecuName = _diagState.value.ecuInfo.ecuName,
          calibrationId = _diagState.value.ecuInfo.calibrationId,
          cvn = _diagState.value.ecuInfo.cvn,
          protocol = _detectedProtocol.value,
          isActive = setActive,
        ),
        setActive = setActive,
      )
    }
  }

  fun setActiveVehicle(id: Long) {
    viewModelScope.launch { dbRepo.setActiveVehicle(id) }
  }

  fun deleteVehicle(profile: VehicleProfileEntity) {
    viewModelScope.launch { dbRepo.deleteVehicle(profile) }
  }

  fun generatePdfReport(session: DiagnosticSessionEntity? = null) {
    viewModelScope.launch {
      val liveMap = _sensorStats.value.mapNotNull { (k, s) -> s.current?.let { k to it } }.toMap()
      val effectiveSession = session ?: diagnosticSessions.value.firstOrNull()
      val file =
        ReportExporter.generateDiagnosticPdf(
          context = app,
          session = effectiveSession,
          fuelTests = fuelTests.value,
          liveSnapshot = liveMap,
        )
      _lastGeneratedReport.value = file
      _statusBannerMessage.value = file.title
    }
  }

  fun generateCsvReport() {
    viewModelScope.launch {
      val file = ReportExporter.generateSessionCsv(app, diagnosticSessions.value, fuelTests.value)
      _lastGeneratedReport.value = file
      _statusBannerMessage.value = file.title
    }
  }

  suspend fun exportBackupJson(): String = dbRepo.exportBackupJson()

  fun restoreBackupJson(json: String, isArabic: Boolean) {
    viewModelScope.launch {
      runCatching { dbRepo.restoreBackupJson(json) }
        .onSuccess {
          _statusBannerMessage.value =
            if (isArabic) "تمت استعادة النسخة الاحتياطية بنجاح" else "Backup restored successfully."
        }
        .onFailure { err ->
          _statusBannerMessage.value = err.message ?: "Restore failed"
        }
    }
  }

  fun updateAdapterSettings(
    ip: String,
    port: Int,
    timeoutMs: Int,
    autoReconnect: Boolean,
    pollingSpeed: PollingSpeed,
  ) {
    viewModelScope.launch {
      settingsRepo.updateAdapterConfig(ip, port, timeoutMs, autoReconnect, pollingSpeed)
    }
  }

  fun setDarkTheme(enabled: Boolean) {
    viewModelScope.launch { settingsRepo.setDarkTheme(enabled) }
  }

  fun setLanguage(lang: AppLanguage) {
    viewModelScope.launch { settingsRepo.setLanguage(lang) }
  }

  fun updateFuelConfig(fuelType: FuelType, densityKgPerL: Double, stoichAfr: Double) {
    viewModelScope.launch { settingsRepo.updateFuelConfig(fuelType, densityKgPerL, stoichAfr) }
  }

  fun updateSelectedLivePids(pids: Set<String>) {
    viewModelScope.launch { settingsRepo.updateSelectedPids(pids) }
  }

  fun clearBannerMessage() {
    _statusBannerMessage.value = null
  }

  private fun stopAllPolling() {
    pauseLivePolling()
    stopFuelTest()
  }

  private fun activeVehicleLabel(isArabic: Boolean): String {
    val v = activeVehicle.value
    return if (v != null) "${v.year} ${v.make} ${v.model}".trim()
    else if (isArabic) "مركبة غير مسماة" else "Unassigned Vehicle"
  }

  override fun onCleared() {
    super.onCleared()
    stopAllPolling()
  }
}

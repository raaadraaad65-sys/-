package com.example.obd.demo

import com.example.obd.elm327.CommLogEntry
import com.example.obd.elm327.Elm327Transport
import com.example.obd.elm327.LogDirection
import com.example.obd.elm327.TransportConnectionState
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Strictly isolated DEMO MODE simulator implementing [Elm327Transport].
 * Produces realistic SAE J1979 / ISO 15765-4 hex payloads so the decoder pipeline,
 * charts, DTC lookup, fuel formulas, and engine health rules can be previewed offline
 * without ever touching or impersonating a real vehicle connection.
 */
class DemoObdTransport : Elm327Transport {

  override val isDemoMode: Boolean = true

  private val _connectionState = MutableStateFlow(TransportConnectionState.DISCONNECTED)
  override val connectionState: StateFlow<TransportConnectionState> = _connectionState.asStateFlow()

  private val _commLogs = MutableStateFlow<List<CommLogEntry>>(emptyList())
  override val commLogs: StateFlow<List<CommLogEntry>> = _commLogs.asStateFlow()

  private val _lastError = MutableStateFlow<String?>(null)
  override val lastError: StateFlow<String?> = _lastError.asStateFlow()

  private var dtcsCleared = false
  private val startMs = System.currentTimeMillis()

  override suspend fun connect(
    ip: String,
    port: Int,
    timeoutMs: Int,
    autoReconnect: Boolean,
  ): Result<Unit> {
    _connectionState.value = TransportConnectionState.CONNECTING
    delay(150)
    dtcsCleared = false
    _connectionState.value = TransportConnectionState.DEMO
    appendLog(LogDirection.INFO, "[DEMO] Isolated simulation session started (no physical ECU)")
    return Result.success(Unit)
  }

  override suspend fun disconnect() {
    _connectionState.value = TransportConnectionState.DISCONNECTED
    appendLog(LogDirection.INFO, "[DEMO] Simulation session stopped")
  }

  override suspend fun sendCommand(command: String, timeoutMs: Int): Result<String> {
    val cmd = command.trim().uppercase()
    delay(25)
    val tSec = (System.currentTimeMillis() - startMs) / 1000.0
    val wave = (sin(tSec * 0.45) + 1.0) / 2.0 // 0..1 smooth cycle

    val response =
      when {
        cmd == "ATZ" -> "ELM327 v1.5 (DEMO SIMULATOR)"
        cmd in listOf("ATE0", "ATL0", "ATS0", "ATH0", "ATSP0", "ATAT1") -> "OK"
        cmd == "ATDP" -> "AUTO, ISO 15765-4 (CAN 11/500)"
        cmd == "ATDPN" -> "A6"
        cmd == "ATRV" -> String.format(java.util.Locale.US, "%.1fV", 14.1 + 0.15 * sin(tSec))
        // Supported PIDs bitmasks (0100, 0120, 0140)
        cmd == "0100" -> "4100BE3EA813" // supports 01,03,04,05,06,07,0B,0C,0D,0E,0F,10,11,14,15,1F,20
        cmd == "0120" -> "412080022001" // supports 21, 2F, 33, 40
        cmd == "0140" -> "414070800014" // supports 42, 43, 44, 49, 5C, 5E
        cmd == "0101" ->
          if (dtcsCleared) "41010007E500" else "410182076500" // MIL ON + 2 DTCs before clear
        cmd == "0104" -> encodeByte(0x04, (24 + wave * 36).toInt()) // Engine Load 24..60%
        cmd == "0105" -> encodeByte(0x05, (88 + 4 * sin(tSec * 0.1)).toInt() + 40) // Coolant ~88°C
        cmd == "0106" -> encodeByte(0x06, (128 + ((6.5 + 3.0 * sin(tSec * 0.6)) * 128.0 / 100.0)).toInt()) // STFT +6.5%
        cmd == "0107" -> encodeByte(0x07, (128 + (13.5 * 128.0 / 100.0)).toInt()) // LTFT +13.5%
        cmd == "010B" -> encodeByte(0x0B, (34 + wave * 42).toInt()) // MAP 34..76 kPa
        cmd == "010C" -> {
          val rpm = (780 + wave * 1850).toInt()
          val raw = rpm * 4
          "410C" + hexByte(raw shr 8) + hexByte(raw and 0xFF)
        }
        cmd == "010D" -> {
          val spd = if (wave > 0.35) ((wave - 0.35) * 115).toInt() else 0
          encodeByte(0x0D, spd)
        }
        cmd == "010E" -> encodeByte(0x0E, ((14.0 + wave * 12.0 + 64.0) * 2.0).toInt()) // Timing
        cmd == "010F" -> encodeByte(0x0F, 34 + 40) // Intake air 34°C
        cmd == "0110" -> {
          val maf = 3.2 + wave * 24.5
          val raw = (maf * 100).toInt()
          "4110" + hexByte(raw shr 8) + hexByte(raw and 0xFF)
        }
        cmd == "0111" -> encodeByte(0x11, ((14 + wave * 28) * 255 / 100).toInt()) // Throttle
        cmd == "0114" -> {
          val v = 0.15 + 0.68 * ((sin(tSec * 2.4 * PI / 3.0) + 1.0) / 2.0)
          "4114" + hexByte((v * 200).toInt()) + "80"
        }
        cmd == "0115" -> "4115" + hexByte((0.66 * 200).toInt()) + "80"
        cmd == "011F" -> {
          val sec = (420 + tSec.toInt())
          "411F" + hexByte(sec shr 8) + hexByte(sec and 0xFF)
        }
        cmd == "012F" -> encodeByte(0x2F, (64 * 255 / 100)) // 64% tank
        cmd == "0133" -> encodeByte(0x33, 101) // 101 kPa Baro
        cmd == "0142" -> {
          val mv = (14150 + (120 * sin(tSec))).toInt()
          "4142" + hexByte(mv shr 8) + hexByte(mv and 0xFF)
        }
        cmd == "0143" -> {
          val raw = ((28 + wave * 40) * 255 / 100).toInt()
          "4143" + hexByte(raw shr 8) + hexByte(raw and 0xFF)
        }
        cmd == "0144" -> {
          val raw = (0.995 * 65535.0 / 2.0).toInt()
          "4144" + hexByte(raw shr 8) + hexByte(raw and 0xFF)
        }
        cmd == "0149" -> encodeByte(0x49, ((12 + wave * 30) * 255 / 100).toInt())
        cmd == "015C" -> encodeByte(0x5C, 94 + 40) // Oil 94°C
        cmd == "015E" -> {
          val lph = 0.95 + wave * 5.4
          val raw = (lph * 20).toInt()
          "415E" + hexByte(raw shr 8) + hexByte(raw and 0xFF)
        }
        cmd == "03" -> if (dtcsCleared) "4300" else "430201710420" // P0171, P0420
        cmd == "07" -> if (dtcsCleared) "4700" else "47010300" // P0300
        cmd == "0A" -> "4A010171" // P0171 Permanent (not cleared by Mode 04)
        cmd == "04" -> {
          dtcsCleared = true
          "44"
        }
        cmd == "020200" -> if (dtcsCleared) "NO DATA" else "4202000171"
        cmd == "020C00" -> if (dtcsCleared) "NO DATA" else "420C000BE0" // 760 RPM
        cmd == "020D00" -> if (dtcsCleared) "NO DATA" else "420D0000" // 0 km/h
        cmd == "020500" -> if (dtcsCleared) "NO DATA" else "4205007E" // 86°C
        cmd == "020400" -> if (dtcsCleared) "NO DATA" else "42040042" // 25.9%
        cmd == "020600" -> if (dtcsCleared) "NO DATA" else "4206009A" // +20.3% STFT
        cmd == "020700" -> if (dtcsCleared) "NO DATA" else "42070096" // +17.2% LTFT
        cmd == "0902" ->
          "0: 49 02 01 4A 54 44\n1: 4B 4E 33 44 50 38 4A\n2: 33 30 31 32 33 34 35" // JTDKN3DP8J3012345
        cmd == "0904" -> "0: 49 04 01 33 30 35\n1: 36 37 30 30 41 00 00"
        cmd == "0906" -> "490601A4B29C1F"
        cmd == "090A" -> "0: 49 0A 01 45 43 4D\n1: 2D 44 45 4D 4F 00 00"
        else -> "NO DATA"
      }

    appendLog(LogDirection.TX, "[DEMO] $cmd")
    appendLog(LogDirection.RX, "[DEMO] $response")
    return Result.success(response)
  }

  private fun encodeByte(pid: Int, byteVal: Int): String =
    "41" + hexByte(pid) + hexByte(byteVal.coerceIn(0, 255))

  private fun hexByte(v: Int): String = (v and 0xFF).toString(16).uppercase().padStart(2, '0')

  override fun clearLogs() {
    _commLogs.value = emptyList()
  }

  private fun appendLog(direction: LogDirection, message: String) {
    val entry = CommLogEntry(direction = direction, message = message)
    val current = _commLogs.value
    _commLogs.value = if (current.size >= 200) current.drop(1) + entry else current + entry
  }
}

package com.example.obd.elm327

import java.io.BufferedInputStream
import java.io.IOException
import java.io.OutputStream
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

typealias SocketFactoryFn = (host: String, port: Int, timeoutMs: Int) -> Socket

class TcpElm327Transport(
  private val socketOpener: SocketFactoryFn,
) : Elm327Transport {

  override val isDemoMode: Boolean = false

  private val _connectionState = MutableStateFlow(TransportConnectionState.DISCONNECTED)
  override val connectionState: StateFlow<TransportConnectionState> = _connectionState.asStateFlow()

  private val _commLogs = MutableStateFlow<List<CommLogEntry>>(emptyList())
  override val commLogs: StateFlow<List<CommLogEntry>> = _commLogs.asStateFlow()

  private val _lastError = MutableStateFlow<String?>(null)
  override val lastError: StateFlow<String?> = _lastError.asStateFlow()

  private val ioMutex = Mutex()
  @Volatile private var socket: Socket? = null
  @Volatile private var inputStream: BufferedInputStream? = null
  @Volatile private var outputStream: OutputStream? = null

  private var lastIp: String = "192.168.0.10"
  private var lastPort: Int = 35000
  private var lastTimeoutMs: Int = 3500
  private var autoReconnectEnabled: Boolean = true

  override suspend fun connect(
    ip: String,
    port: Int,
    timeoutMs: Int,
    autoReconnect: Boolean,
  ): Result<Unit> =
    ioMutex.withLock {
      withContext(Dispatchers.IO) {
        closeSocketInternal()
        val trimmedIp = ip.trim()
        if (trimmedIp.isEmpty() || port !in 1..65535) {
          val msg = "Invalid adapter endpoint: '$trimmedIp:$port'"
          _lastError.value = msg
          _connectionState.value = TransportConnectionState.ERROR
          appendLog(LogDirection.ERROR, msg)
          return@withContext Result.failure(IllegalArgumentException(msg))
        }

        lastIp = trimmedIp
        lastPort = port
        lastTimeoutMs = timeoutMs.coerceIn(500, 30000)
        autoReconnectEnabled = autoReconnect
        _lastError.value = null
        _connectionState.value = TransportConnectionState.CONNECTING
        appendLog(LogDirection.INFO, "Opening TCP socket to $lastIp:$lastPort (timeout ${lastTimeoutMs}ms)")

        try {
          openAndAttachSocket()
          _connectionState.value = TransportConnectionState.INITIALIZING
          appendLog(LogDirection.INFO, "TCP connection established to $lastIp:$lastPort")
          Result.success(Unit)
        } catch (e: Exception) {
          closeSocketInternal()
          val msg = formatSocketError(e, lastIp, lastPort)
          _lastError.value = msg
          _connectionState.value = TransportConnectionState.ERROR
          appendLog(LogDirection.ERROR, "TCP connect failed: $msg")
          Result.failure(e)
        }
      }
    }

  fun markConnected() {
    if (_connectionState.value == TransportConnectionState.INITIALIZING ||
      _connectionState.value == TransportConnectionState.CONNECTING) {
      _connectionState.value = TransportConnectionState.CONNECTED
    }
  }

  fun markError(message: String) {
    _lastError.value = message
    _connectionState.value = TransportConnectionState.ERROR
    appendLog(LogDirection.ERROR, message)
  }

  override suspend fun disconnect() {
    ioMutex.withLock {
      withContext(Dispatchers.IO) {
        autoReconnectEnabled = false
        closeSocketInternal()
        _lastError.value = null
        _connectionState.value = TransportConnectionState.DISCONNECTED
        appendLog(LogDirection.INFO, "Disconnected TCP socket")
      }
    }
  }

  override suspend fun sendCommand(command: String, timeoutMs: Int): Result<String> =
    ioMutex.withLock {
      withContext(Dispatchers.IO) {
        val cleanCmd = command.trim().uppercase()
        if (cleanCmd.isEmpty()) {
          return@withContext Result.failure(IllegalArgumentException("Command cannot be empty"))
        }
        try {
          ensureConnectedForCommand()
          val raw = executeRawCommand(cleanCmd, timeoutMs.coerceAtLeast(lastTimeoutMs))
          val cleaned = Elm327ResponseParser.cleanResponse(cleanCmd, raw)
          appendLog(LogDirection.TX, cleanCmd)
          appendLog(LogDirection.RX, cleaned.ifBlank { "<EMPTY>" })
          Result.success(cleaned)
        } catch (firstError: Exception) {
          val firstErrMsg = formatSocketError(firstError, lastIp, lastPort)
          appendLog(LogDirection.ERROR, "Command '$cleanCmd' error: $firstErrMsg")
          if (autoReconnectEnabled && isRecoverableSocketError(firstError)) {
            appendLog(LogDirection.INFO, "Attempting auto-reconnect to $lastIp:$lastPort...")
            closeSocketInternal()
            delay(350)
            try {
              openAndAttachSocket()
              // Re-apply baseline ELM327 formatting commands on fresh socket before retrying
              for (reinitCmd in listOf("ATE0", "ATL0", "ATS0", "ATH0")) {
                runCatching { executeRawCommand(reinitCmd, lastTimeoutMs) }
              }
              val retryRaw = executeRawCommand(cleanCmd, timeoutMs.coerceAtLeast(lastTimeoutMs))
              val retryClean = Elm327ResponseParser.cleanResponse(cleanCmd, retryRaw)
              appendLog(LogDirection.TX, "$cleanCmd (retry)")
              appendLog(LogDirection.RX, retryClean.ifBlank { "<EMPTY>" })
              _connectionState.value = TransportConnectionState.CONNECTED
              _lastError.value = null
              return@withContext Result.success(retryClean)
            } catch (retryError: Exception) {
              closeSocketInternal()
              val retryMsg = formatSocketError(retryError, lastIp, lastPort)
              _lastError.value = retryMsg
              _connectionState.value = TransportConnectionState.ERROR
              appendLog(LogDirection.ERROR, "Auto-reconnect failed: $retryMsg")
              return@withContext Result.failure(retryError)
            }
          }
          if (firstError is IOException && firstError !is SocketTimeoutException) {
            closeSocketInternal()
            _connectionState.value = TransportConnectionState.ERROR
          }
          _lastError.value = firstErrMsg
          Result.failure(firstError)
        }
      }
    }

  private fun openAndAttachSocket() {
    val newSocket = socketOpener(lastIp, lastPort, lastTimeoutMs)
    newSocket.tcpNoDelay = true
    newSocket.keepAlive = true
    newSocket.soTimeout = lastTimeoutMs
    socket = newSocket
    inputStream = BufferedInputStream(newSocket.getInputStream())
    outputStream = newSocket.getOutputStream()
    drainInputBuffer()
  }

  private fun ensureConnectedForCommand() {
    val s = socket
    if (s == null || s.isClosed || !s.isConnected || inputStream == null || outputStream == null) {
      throw IOException("ELM327 TCP socket is not connected")
    }
  }

  private fun executeRawCommand(command: String, timeoutMs: Int): String {
    val sock = socket ?: throw IOException("Socket closed")
    val out = outputStream ?: throw IOException("Output stream closed")
    val input = inputStream ?: throw IOException("Input stream closed")

    sock.soTimeout = timeoutMs
    drainInputBuffer()

    val payload = (command + "\r").toByteArray(Charsets.US_ASCII)
    out.write(payload)
    out.flush()

    val buffer = StringBuilder()
    val deadline = System.currentTimeMillis() + timeoutMs
    while (System.currentTimeMillis() <= deadline) {
      val b =
        try {
          input.read()
        } catch (ste: SocketTimeoutException) {
          if (buffer.isNotEmpty()) break else throw ste
        }
      if (b == -1) {
        throw IOException("ELM327 closed TCP connection (EOF)")
      }
      val ch = b.toChar()
      if (ch == '>') {
        break
      }
      if (ch != '\u0000') {
        buffer.append(ch)
      }
    }
    return buffer.toString()
  }

  private fun drainInputBuffer() {
    val input = inputStream ?: return
    while (input.available() > 0) {
      if (input.read() == -1) break
    }
  }

  private fun closeSocketInternal() {
    runCatching { inputStream?.close() }
    runCatching { outputStream?.close() }
    runCatching { socket?.close() }
    inputStream = null
    outputStream = null
    socket = null
  }

  private fun isRecoverableSocketError(e: Exception): Boolean =
    e is IOException && e !is SocketTimeoutException

  private fun formatSocketError(e: Exception, ip: String, port: Int): String =
    when (e) {
      is SecurityException -> e.message ?: "Local network permission denied or revoked"
      is SocketTimeoutException -> "ELM327 response timeout at $ip:$port"
      is ConnectException -> "Connection refused at $ip:$port (verify adapter Wi-Fi & TCP port)"
      is NoRouteToHostException -> "No route to $ip:$port (ensure phone is on adapter Wi-Fi)"
      is UnknownHostException -> "Invalid host/IP: $ip"
      else -> e.message ?: e::class.java.simpleName
    }

  override fun clearLogs() {
    _commLogs.value = emptyList()
  }

  private fun appendLog(direction: LogDirection, message: String) {
    val entry = CommLogEntry(direction = direction, message = message)
    val current = _commLogs.value
    val updated = if (current.size >= 300) current.drop(current.size - 299) + entry else current + entry
    _commLogs.value = updated
  }
}

object Elm327ResponseParser {
  private val errorMarkers =
    listOf(
      "NO DATA",
      "UNABLE TO CONNECT",
      "BUS INIT: ...ERROR",
      "BUS INIT: ERROR",
      "BUS ERROR",
      "CAN ERROR",
      "DATA ERROR",
      "BUFFER FULL",
      "ACT ALERT",
      "LV RESET",
      "STOPPED",
      "?",
    )

  fun cleanResponse(sentCommand: String, raw: String): String {
    val normalizedCmd = sentCommand.replace(" ", "").uppercase()
    val lines =
      raw
        .replace('\r', '\n')
        .split('\n')
        .map { it.trim() }
        .filter { line ->
          line.isNotEmpty() &&
            line != ">" &&
            !line.equals("SEARCHING...", ignoreCase = true) &&
            !line.equals("BUS INIT: ...", ignoreCase = true) &&
            line.replace(" ", "").uppercase() != normalizedCmd
        }
    return lines.joinToString("\n")
  }

  fun parseNegativeResponse(cleanedResponse: String): Pair<String, String>? {
    val lines = cleanedResponse.replace('\r', '\n').split('\n')
    for (rawLine in lines) {
      val trimmed = rawLine.trim()
      val afterColon =
        trimmed.indexOf(':').let { if (it in 1..3) trimmed.substring(it + 1) else trimmed }
      val hex = afterColon.replace(" ", "").uppercase()
      val candidate =
        when {
          hex.startsWith("7F") && hex.length >= 6 -> hex
          hex.length >= 8 && hex.substring(0, 2) == "03" && hex.substring(2, 4) == "7F" -> hex.substring(2)
          else -> null
        }
      if (candidate != null) {
        val sid = candidate.substring(2, 4)
        val nrc = candidate.substring(4, 6)
        if (sid.all { it.isDigit() || it in 'A'..'F' } && nrc.all { it.isDigit() || it in 'A'..'F' }) {
          return sid to nrc
        }
      }
    }
    return null
  }

  fun describeNrc(nrcHex: String): String =
    when (nrcHex.uppercase()) {
      "11" -> "Service not supported by ECU"
      "12" -> "Sub-function not supported"
      "13" -> "Incorrect message length or format"
      "21" -> "ECU busy — repeat request"
      "22" -> "Conditions not correct (e.g., stop engine, keep ignition ON)"
      "31" -> "Request out of range"
      "33" -> "Security access denied"
      "78" -> "Response pending"
      else -> "Negative response code 0x$nrcHex"
    }

  fun isErrorOrNoData(cleanedResponse: String): Boolean {
    if (cleanedResponse.isBlank()) return true
    if (parseNegativeResponse(cleanedResponse) != null) return true
    val upper = cleanedResponse.uppercase()
    return errorMarkers.any { marker ->
      if (marker == "?") upper.trim() == "?" else upper.contains(marker)
    }
  }

  fun classifyError(cleanedResponse: String): String? {
    if (cleanedResponse.isBlank()) return "Empty response from adapter"
    parseNegativeResponse(cleanedResponse)?.let { (sid, nrc) ->
      return "ECU rejected mode $sid (7F $sid $nrc): ${describeNrc(nrc)}"
    }
    val upper = cleanedResponse.uppercase()
    return when {
      upper.contains("UNABLE TO CONNECT") -> "UNABLE TO CONNECT: ECU did not respond (verify ignition ON & protocol)."
      upper.contains("BUS INIT") && upper.contains("ERROR") -> "BUS INIT ERROR: Vehicle bus initialization failed."
      upper.contains("CAN ERROR") -> "CAN ERROR: CAN bus electrical or baud-rate mismatch."
      upper.contains("NO DATA") -> "NO DATA: Adapter responded, but ECU returned no data."
      upper.contains("BUFFER FULL") -> "BUFFER FULL: Adapter buffer overflow; try slower polling."
      upper.contains("STOPPED") -> "STOPPED: Command interrupted."
      upper.trim() == "?" -> "UNSUPPORTED AT COMMAND (?)"
      else -> null
    }
  }
}

package com.example.obd.elm327

import kotlinx.coroutines.flow.StateFlow

enum class TransportConnectionState {
  DISCONNECTED,
  CONNECTING,
  INITIALIZING,
  CONNECTED,
  DEMO,
  ERROR,
}

enum class LogDirection {
  TX,
  RX,
  INFO,
  ERROR,
}

data class CommLogEntry(
  val timestampMs: Long = System.currentTimeMillis(),
  val direction: LogDirection,
  val message: String,
)

interface Elm327Transport {
  val connectionState: StateFlow<TransportConnectionState>
  val commLogs: StateFlow<List<CommLogEntry>>
  val lastError: StateFlow<String?>
  val isDemoMode: Boolean

  suspend fun connect(ip: String, port: Int, timeoutMs: Int, autoReconnect: Boolean): Result<Unit>

  suspend fun disconnect()

  suspend fun sendCommand(command: String, timeoutMs: Int = 3500): Result<String>

  fun clearLogs()
}

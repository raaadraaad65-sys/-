package com.example

import com.example.obd.decoder.DtcCategory
import com.example.obd.decoder.ObdDecoder
import com.example.obd.dtc.DtcDatabase
import com.example.obd.elm327.Elm327ProtocolEngine
import com.example.obd.elm327.Elm327ResponseParser
import com.example.obd.elm327.TcpElm327Transport
import com.example.obd.elm327.TransportConnectionState
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Elm327AndObdDecoderTest {

  @Test
  fun `elm327 response parser strips echo, searching, and prompt`() {
    val raw = "010C\rSEARCHING...\r41 0C 1A F8\r\r>"
    val cleaned = Elm327ResponseParser.cleanResponse("010C", raw)
    assertEquals("41 0C 1A F8", cleaned)
    assertFalse(Elm327ResponseParser.isErrorOrNoData(cleaned))
    assertTrue(Elm327ResponseParser.isErrorOrNoData("NO DATA"))
    assertTrue(Elm327ResponseParser.isErrorOrNoData("UNABLE TO CONNECT"))
    assertTrue(Elm327ResponseParser.isErrorOrNoData("?"))
  }

  @Test
  fun `pid decoder decodes standard sensors and returns null for missing data`() {
    // RPM: (0x1A * 256 + 0xF8) / 4 = 6904 / 4 = 1726.0 RPM
    assertEquals(1726.0, ObdDecoder.decodePidValue("010C", "41 0C 1A F8")!!, 0.01)
    // Speed: 0x46 = 70 km/h
    assertEquals(70.0, ObdDecoder.decodePidValue("010D", "410D46")!!, 0.01)
    // Coolant: 0x7E (126) - 40 = 86 °C
    assertEquals(86.0, ObdDecoder.decodePidValue("0105", "41057E")!!, 0.01)
    // MAF: (0x04 * 256 + 0xB0) / 100 = 12.00 g/s
    assertEquals(12.0, ObdDecoder.decodePidValue("0110", "41 10 04 B0")!!, 0.01)
    // Fuel Rate 015E: (0x00 * 256 + 0x50) / 20 = 4.0 L/h
    assertEquals(4.0, ObdDecoder.decodePidValue("015E", "41 5E 00 50")!!, 0.01)
    // Voltage 0142: (0x37 * 256 + 0x78) / 1000 = 14.200 V
    assertEquals(14.2, ObdDecoder.decodePidValue("0142", "41 42 37 78")!!, 0.01)
    // STFT 0106: (141 - 128) * 100 / 128 = +10.156%
    assertEquals(10.156, ObdDecoder.decodePidValue("0106", "41 06 8D")!!, 0.05)

    // Missing data must NEVER be treated as zero
    assertNull(ObdDecoder.decodePidValue("010C", "NO DATA"))
    assertNull(ObdDecoder.decodePidValue("010C", ""))
    assertNull(ObdDecoder.decodePidValue("0110", "STOPPED"))
  }

  @Test
  fun `supported pid bitmask merges multiple ECU responses`() {
    val multiEcu = "410080000000\n410000000001"
    val supported = ObdDecoder.decodeSupportedPidsBitmask(multiEcu, 0x00)
    assertTrue(supported.contains("0101"))
    assertTrue(supported.contains("0120"))
  }

  @Test
  fun `dtc decoder handles P C B U codes, multi-frame, and padding`() {
    // 0171 -> P0171, 4123 -> C0123, 8001 -> B0001, C100 -> U0100, 0000 -> ignored
    val raw = "0: 43 04 01 71 41 23\n1: 80 01 C1 00 00 00"
    val codes = ObdDecoder.decodeDtcCodes(raw, 0x43)
    assertEquals(listOf("P0171", "C0123", "B0001", "U0100"), codes)

    val p0171 = DtcDatabase.lookup("P0171", DtcCategory.STORED)
    assertTrue(p0171.titleEn.contains("Lean"))
    assertTrue(p0171.titleAr.isNotBlank())

    // Unknown code still yields structured bilingual SAE J2012 fallback
    val p1456 = DtcDatabase.lookup("P1456", DtcCategory.PENDING)
    assertEquals("P1456", p1456.code)
    assertTrue(p1456.titleEn.contains("Emission"))
  }

  @Test
  fun `mil readiness and mode 09 vin decoding`() {
    val mil = ObdDecoder.decodeMilAndReadiness("41 01 82 07 65 00")
    assertNotNull(mil)
    assertTrue(mil!!.milOn)
    assertEquals(2, mil.dtcCountFromMil)
    assertTrue(mil.monitors.any { it.nameEn == "Misfire" && it.isSupported && it.isComplete })

    val vinResp = "0: 49 02 01 4A 54 44\n1: 4B 4E 33 44 50 38 4A\n2: 33 30 31 32 33 34 35"
    assertEquals("JTDKN3DP8J3012345", ObdDecoder.decodeMode09Ascii(vinResp, "02"))
  }

  @Test
  fun `real tcp socket connects initializes polls and handles reconnect`() = runTest {
    val server = ServerSocket(0)
    val port = server.localPort
    val acceptCount = AtomicInteger(0)

    val serverThread =
      Thread {
        try {
          while (!server.isClosed) {
            val client = server.accept()
            val connIndex = acceptCount.incrementAndGet()
            Thread {
              client.use { sock ->
                val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                val out = sock.getOutputStream()
                var cmdNum = 0
                while (true) {
                  val line = reader.readLine() ?: break
                  cmdNum++
                  // Simulate sudden socket drop on 1st 010C request on first connection to verify auto-reconnect
                  if (connIndex == 1 && line.trim() == "010C") {
                    sock.close()
                    break
                  }
                  val reply =
                    when (line.trim()) {
                      "ATZ" -> "ATZ\rELM327 v1.5\r>"
                      "ATE0", "ATL0", "ATS0", "ATH0", "ATSP0", "ATAT1" -> "OK\r>"
                      "ATRV" -> "14.1V\r>"
                      "ATDP" -> "AUTO, ISO 15765-4 (CAN 11/500)\r>"
                      "ATDPN" -> "A6\r>"
                      "0100" -> "4100BE3EA813\r>"
                      "0120" -> "412080022000\r>"
                      "010C" -> "410C1AF8\r>"
                      "03" -> "43010171\r>"
                      else -> "NO DATA\r>"
                    }
                  out.write(reply.toByteArray(Charsets.US_ASCII))
                  out.flush()
                }
              }
            }.start()
          }
        } catch (_: Exception) {}
      }
    serverThread.isDaemon = true
    serverThread.start()

    try {
      val transport =
        TcpElm327Transport { host, p, timeout ->
          Socket().apply { connect(InetSocketAddress(host, p), timeout) }
        }
      val engine = Elm327ProtocolEngine(transport)

      val connRes = transport.connect("127.0.0.1", port, 2000, autoReconnect = true)
      assertTrue(connRes.isSuccess)

      val initRes = engine.initializeAndDiscover()
      assertTrue(initRes.isSuccess)
      assertEquals("ISO 15765-4 (CAN 11/500)", initRes.getOrNull()!!.protocolName)
      assertEquals(TransportConnectionState.CONNECTED, transport.connectionState.value)

      // First 010C drops connection #1, transport auto-reconnects to connection #2 and succeeds!
      val rpm = engine.pollSinglePid("010C")
      assertEquals(1726.0, rpm!!, 0.01)
      assertTrue(acceptCount.get() >= 2)

      val dtcs = engine.readStoredDtcs()
      assertEquals(listOf("P0171"), dtcs.map { it.code })

      transport.disconnect()
      assertEquals(TransportConnectionState.DISCONNECTED, transport.connectionState.value)
    } finally {
      server.close()
    }
  }

  @Test
  fun `tcp transport surfaces connection failure cleanly`() = runTest {
    val transport =
      TcpElm327Transport { _, _, _ -> throw java.net.ConnectException("Connection refused") }
    val res = transport.connect("192.168.0.10", 35000, 1000, autoReconnect = false)
    assertTrue(res.isFailure)
    assertEquals(TransportConnectionState.ERROR, transport.connectionState.value)
    assertTrue(transport.lastError.value!!.contains("Connection refused"))
  }

  @Test
  fun `tcp transport rejects blank ip or out-of-range port`() = runTest {
    val transport = TcpElm327Transport { _, _, _ -> Socket() }
    val badIp = transport.connect("   ", 35000, 1000, autoReconnect = false)
    assertTrue(badIp.isFailure)
    assertEquals(TransportConnectionState.ERROR, transport.connectionState.value)

    val badPort = transport.connect("192.168.0.10", 70000, 1000, autoReconnect = false)
    assertTrue(badPort.isFailure)
    assertEquals(TransportConnectionState.ERROR, transport.connectionState.value)
  }

  @Test
  fun `adapter alive with ecu unable to connect reports ecuReachable false and handles timeout`() = runTest {
    val server = ServerSocket(0)
    val port = server.localPort
    val serverThread =
      Thread {
        try {
          val client = server.accept()
          client.use { sock ->
            val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
            val out = sock.getOutputStream()
            while (true) {
              val line = reader.readLine() ?: break
              val reply =
                when (line.trim()) {
                  "ATZ" -> "ELM327 v2.1\r>"
                  "ATE0", "ATL0", "ATS0", "ATH0", "ATSP6", "ATAT1" -> "OK\r>"
                  "ATAL" -> "?\r>" // Some adapters don't support ATAL; must not break init
                  "ATRV" -> "12.4V\r>"
                  "ATDP" -> "ISO 15765-4 (CAN 11/500)\r>"
                  "ATDPN" -> "6\r>"
                  "0100" -> "SEARCHING...\rUNABLE TO CONNECT\r>"
                  "ATI" -> "ELM327 v2.1\r>"
                  else -> "NO DATA\r>"
                }
              out.write(reply.toByteArray(Charsets.US_ASCII))
              out.flush()
            }
          }
        } catch (_: Exception) {}
      }
    serverThread.isDaemon = true
    serverThread.start()

    try {
      val transport =
        TcpElm327Transport { host, p, timeout ->
          Socket().apply { connect(InetSocketAddress(host, p), timeout) }
        }
      val engine = Elm327ProtocolEngine(transport)

      assertTrue(transport.connect("127.0.0.1", port, 2000, autoReconnect = false).isSuccess)
      val init = engine.initializeAndDiscover(protocolOverride = 6).getOrThrow()

      assertEquals("ELM327 v2.1", init.elmVersion)
      assertEquals(12.4, init.adapterVoltage!!, 0.01)
      assertFalse(init.ecuReachable)
      assertNotNull(init.ecuDiagnosticNotice)
      assertEquals(TransportConnectionState.ERROR, transport.connectionState.value)

      // Safe probe allows read-only AT/OBD commands and blocks programming commands
      assertTrue(engine.sendSafeDiagnosticProbe("ATI").isSuccess)
      assertTrue(engine.sendSafeDiagnosticProbe("2E1234").isFailure)
      assertTrue(engine.sendSafeDiagnosticProbe("ATPP01FF").isFailure)

      assertTrue(Elm327ResponseParser.classifyError("UNABLE TO CONNECT")!!.contains("UNABLE TO CONNECT"))
    } finally {
      server.close()
    }
  }

  @Test
  fun `phase3 discovers full 0100 through 01C0 bitmasks and polls all 9 priority PIDs with timestamps`() = runTest {
    val server = ServerSocket(0)
    val port = server.localPort
    val receivedCommands = java.util.Collections.synchronizedList(mutableListOf<String>())

    val serverThread =
      Thread {
        try {
          val client = server.accept()
          client.use { sock ->
            val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
            val out = sock.getOutputStream()
            while (true) {
              val line = reader.readLine() ?: break
              val cmd = line.trim().uppercase()
              receivedCommands.add(cmd)
              val reply =
                when (cmd) {
                  "ATZ" -> "ELM327 v1.5\r>"
                  "ATE0", "ATL0", "ATS0", "ATH0", "ATSP0", "ATAT1", "ATAL" -> "OK\r>"
                  "ATRV" -> "14.2V\r>"
                  "ATDP" -> "AUTO, ISO 15765-4 (CAN 11/500)\r>"
                  "ATDPN" -> "A6\r>"
                  // 0100: supports 0105(bit27),0106(bit26),0107(bit25),010B(bit21),010C(bit20),010D(bit19),0110(bit16),0111(bit15),0120(bit0)
                  // Byte0: 0x0E = 00001110 (05,06,07)
                  // Byte1: 0x39 = 00111001 (0B,0C,0D,10)
                  // Byte2: 0x80 = 10000000 (11)
                  // Byte3: 0x01 = 00000001 (20)
                  "0100" -> "41000E398001\r>"
                  // 0120: supports 0140 (bit0)
                  "0120" -> "412000000001\r>"
                  // 0140: supports 0142 (bit30 -> 0x40) and 0160 (bit0)
                  "0140" -> "414040000001\r>"
                  // 0160 -> supports 0180
                  "0160" -> "416000000001\r>"
                  // 0180 -> supports 01A0
                  "0180" -> "418000000001\r>"
                  // 01A0 -> supports 01C0
                  "01A0" -> "41A000000001\r>"
                  // 01C0 -> supports 01C4 (0x10 in byte0) and terminates chain
                  "01C0" -> "41C010000000\r>"
                  // 9 Priority PIDs
                  "010C" -> "410C1AF8\r>" // 1726.0 RPM
                  "010D" -> "410D46\r>"   // 70.0 km/h
                  "0105" -> "41057E\r>"   // 86.0 °C
                  "0110" -> "411004B0\r>" // 12.00 g/s
                  "010B" -> "410B64\r>"   // 100.0 kPa
                  "0111" -> "411140\r>"   // 25.098 %
                  "0106" -> "41068D\r>"   // +10.156 %
                  "0107" -> "41077D\r>"   // -2.344 %
                  "0142" -> "41423778\r>" // 14.200 V
                  else -> "NO DATA\r>"
                }
              out.write(reply.toByteArray(Charsets.US_ASCII))
              out.flush()
            }
          }
        } catch (_: Exception) {}
      }
    serverThread.isDaemon = true
    serverThread.start()

    try {
      val transport =
        TcpElm327Transport { host, p, timeout ->
          Socket().apply { connect(InetSocketAddress(host, p), timeout) }
        }
      val engine = Elm327ProtocolEngine(transport)

      assertTrue(transport.connect("127.0.0.1", port, 2000, autoReconnect = false).isSuccess)
      val init = engine.initializeAndDiscover().getOrThrow()
      assertTrue(init.ecuReachable)

      // Full bitmask discovery chain reached 01C0 -> 01C4
      assertTrue(init.supportedPids.containsAll(com.example.obd.decoder.ObdPidCatalog.PRIORITY_LIVE_PIDS))
      assertTrue(init.supportedPids.contains("01C4"))

      // Cycle 0 polls all supported priority + selected PIDs, marks unsupported 012F without sending TCP frame
      receivedCommands.clear()
      val requested = com.example.obd.decoder.ObdPidCatalog.PRIORITY_LIVE_PIDS + "012F"
      val cycle0 = engine.pollPriorityCycle(requested, cycleIndex = 0)
      for (pid in com.example.obd.decoder.ObdPidCatalog.PRIORITY_LIVE_PIDS) {
        assertNotNull("Expected reading for $pid", cycle0[pid])
      }
      assertFalse(receivedCommands.contains("012F"))
      val unsupportedStat = engine.sensorStats.value["012F"]!!
      assertFalse(unsupportedStat.isSupported)
      assertNull(unsupportedStat.current)

      // Verify exact decoded values, units, and timestamps
      val stats = engine.sensorStats.value
      assertEquals(1726.0, stats["010C"]!!.current!!, 0.01)
      assertEquals("RPM", com.example.obd.decoder.ObdPidCatalog.byPid["010C"]!!.unit)
      assertEquals(70.0, stats["010D"]!!.current!!, 0.01)
      assertEquals("km/h", com.example.obd.decoder.ObdPidCatalog.byPid["010D"]!!.unit)
      assertEquals(86.0, stats["0105"]!!.current!!, 0.01)
      assertEquals("°C", com.example.obd.decoder.ObdPidCatalog.byPid["0105"]!!.unit)
      assertEquals(12.0, stats["0110"]!!.current!!, 0.01)
      assertEquals("g/s", com.example.obd.decoder.ObdPidCatalog.byPid["0110"]!!.unit)
      assertEquals(100.0, stats["010B"]!!.current!!, 0.01)
      assertEquals("kPa", com.example.obd.decoder.ObdPidCatalog.byPid["010B"]!!.unit)
      assertEquals(25.1, stats["0111"]!!.current!!, 0.05)
      assertEquals("%", com.example.obd.decoder.ObdPidCatalog.byPid["0111"]!!.unit)
      assertEquals(10.16, stats["0106"]!!.current!!, 0.05)
      assertEquals(-2.34, stats["0107"]!!.current!!, 0.05)
      assertEquals(14.2, stats["0142"]!!.current!!, 0.01)
      assertEquals("V", com.example.obd.decoder.ObdPidCatalog.byPid["0142"]!!.unit)
      assertTrue(stats["010C"]!!.timestampMs > 0L)
      assertFalse(com.example.obd.decoder.ObdPidCatalog.formatTimestamp(stats["010C"]!!.timestampMs).contains("--"))

      // Cycle 1 polls fast priority PIDs only (not slow PIDs like 0105/0107/0142)
      receivedCommands.clear()
      engine.pollPriorityCycle(requested, cycleIndex = 1)
      assertTrue(receivedCommands.containsAll(com.example.obd.decoder.ObdPidCatalog.FAST_PRIORITY_PIDS))
      assertFalse(receivedCommands.contains("0105"))
      assertFalse(receivedCommands.contains("0107"))
      assertFalse(receivedCommands.contains("0142"))

      // Cycle 3 polls both fast and slow priority PIDs
      receivedCommands.clear()
      engine.pollPriorityCycle(requested, cycleIndex = 3)
      assertTrue(receivedCommands.containsAll(com.example.obd.decoder.ObdPidCatalog.PRIORITY_LIVE_PIDS))

      transport.disconnect()
    } finally {
      server.close()
    }
  }

  @Test
  fun `phase4 multi-ecu dtc, iso-tp padded dtc, legacy iso9141 dtc, and mode 02 freeze frame decode accurately`() {
    // 1. ISO-TP multi-frame CAN with trailing 00 padding (even total bytes after mode 43)
    val isoTpPadded = "0: 43 03 01 71 03 00\n1: 04 20 00 00 00 00 00"
    assertEquals(listOf("P0171", "P0300", "P0420"), ObdDecoder.decodeDtcCodes(isoTpPadded, 0x43))

    // 2. Multi-ECU Mode 03 (Engine 7E8 has P0171, TCM 7E9 has P0700)
    val multiEcu = "43 01 01 71\n43 01 07 00"
    assertEquals(listOf("P0171", "P0700"), ObdDecoder.decodeDtcCodes(multiEcu, 0x43))

    // 3. Legacy ISO 9141-2 6-byte fixed frame with P0100 (01 00) and zero padding
    val legacyIso9141 = "43 01 00 00 00 00 00"
    assertEquals(listOf("P0100"), ObdDecoder.decodeDtcCodes(legacyIso9141, 0x43))

    // 4. Mode 07 Pending and Mode 0A Permanent
    assertEquals(listOf("P0174"), ObdDecoder.decodeDtcCodes("47 01 01 74", 0x47))
    assertEquals(listOf("P0420"), ObdDecoder.decodeDtcCodes("4A 01 04 20", 0x4A))

    // 5. Mode 02 Freeze Frame DTC + length-aware 1-byte and 2-byte PIDs
    assertEquals("P0171", ObdDecoder.decodeFreezeFrameDtc("42 02 00 01 71"))
    assertEquals(1726.0, ObdDecoder.decodeMode02Value(0x0C, "42 0C 00 1A F8")!!, 0.01)
    assertEquals(62.0, ObdDecoder.decodeMode02Value(0x0C, "42 0C 00 F8")!!, 0.01)
    assertEquals(0.0, ObdDecoder.decodeMode02Value(0x0D, "42 0D 00 00")!!, 0.01)

    // 6. Multi-ECU Readiness merge (ECU1 MIL ON + 1 DTC, ECU2 MIL OFF + 1 DTC)
    val readiness = ObdDecoder.decodeMilAndReadiness("41 01 81 07 65 00\n41 01 01 00 00 00")!!
    assertTrue(readiness.milOn)
    assertEquals(2, readiness.dtcCountFromMil)
    assertTrue(readiness.monitors.any { it.nameEn == "Catalyst" && it.isSupported && it.isComplete })
  }

  @Test
  fun `phase4 verifies stored, pending, permanent, freeze frame, readiness, nrc rejection, and confirmed mode 04 clear over tcp`() = runTest {
    val server = ServerSocket(0)
    val port = server.localPort
    val cleared = java.util.concurrent.atomic.AtomicBoolean(false)
    val allowClear = java.util.concurrent.atomic.AtomicBoolean(false)

    val serverThread =
      Thread {
        try {
          val client = server.accept()
          client.use { sock ->
            val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
            val out = sock.getOutputStream()
            while (true) {
              val line = reader.readLine() ?: break
              val cmd = line.trim().uppercase()
              val isCleared = cleared.get()
              val reply =
                when (cmd) {
                  "ATZ" -> "ELM327 v1.5\r>"
                  "ATE0", "ATL0", "ATS0", "ATH0", "ATSP0", "ATAT1", "ATAL" -> "OK\r>"
                  "ATRV" -> "12.8V\r>"
                  "ATDP" -> "AUTO, ISO 15765-4 (CAN 11/500)\r>"
                  "ATDPN" -> "A6\r>"
                  "0100" -> "4100BE3EA813\r>"
                  "0120" -> "412080022000\r>"
                  "0101" ->
                    if (!isCleared) "41 01 82 07 65 00\r>"
                    else "41 01 00 07 65 65\r>"
                  "03" ->
                    if (!isCleared) "0: 43 02 01 71 04 20\r1: 00 00 00 00 00 00 00\r>"
                    else "43 00\r>"
                  "07" ->
                    if (!isCleared) "47 01 03 00\r>"
                    else "47 00\r>"
                  // Permanent DTCs (Mode 0A) remain stored in ECU even after Mode 04 clear
                  "0A" -> "4A 01 04 20\r>"
                  "020200" -> if (!isCleared) "42 02 00 01 71\r>" else "NO DATA\r>"
                  "020400" -> if (!isCleared) "42 04 00 50\r>" else "NO DATA\r>"
                  "020500" -> if (!isCleared) "42 05 00 82\r>" else "NO DATA\r>"
                  "020C00" -> if (!isCleared) "42 0C 00 1A F8\r>" else "NO DATA\r>"
                  "020D00" -> if (!isCleared) "42 0D 00 3C\r>" else "NO DATA\r>"
                  "04" ->
                    if (!allowClear.get()) {
                      "7F 04 22\r>" // Conditions not correct (e.g. engine running)
                    } else {
                      cleared.set(true)
                      "44\r>"
                    }
                  else -> "NO DATA\r>"
                }
              out.write(reply.toByteArray(Charsets.US_ASCII))
              out.flush()
            }
          }
        } catch (_: Exception) {}
      }
    serverThread.isDaemon = true
    serverThread.start()

    try {
      val transport =
        TcpElm327Transport { host, p, timeout ->
          Socket().apply { connect(InetSocketAddress(host, p), timeout) }
        }
      val engine = Elm327ProtocolEngine(transport)

      assertTrue(transport.connect("127.0.0.1", port, 2000, autoReconnect = false).isSuccess)
      assertTrue(engine.initializeAndDiscover().getOrThrow().ecuReachable)

      val readinessBefore = engine.readMilAndReadiness()!!
      assertTrue(readinessBefore.milOn)
      assertEquals(2, readinessBefore.dtcCountFromMil)
      assertTrue(readinessBefore.monitors.any { it.nameEn == "Catalyst" && it.isComplete })

      val storedBefore = engine.readStoredDtcs()
      assertEquals(listOf("P0171", "P0420"), storedBefore.map { it.code })

      val pendingBefore = engine.readPendingDtcs()
      assertEquals(listOf("P0300"), pendingBefore.map { it.code })

      val permanentBefore = engine.readPermanentDtcs()
      assertEquals(listOf("P0420"), permanentBefore.map { it.code })

      val ffBefore = engine.readFreezeFrame()!!
      assertEquals("P0171", ffBefore.dtcCode)
      assertEquals(1726.0, ffBefore.readings["010C"]!!, 0.01)
      assertEquals(60.0, ffBefore.readings["010D"]!!, 0.01)
      assertEquals(90.0, ffBefore.readings["0105"]!!, 0.01)

      // All 5 diagnostic modes must be marked verified in engine.modeVerifications
      val vBefore = engine.modeVerifications.value
      assertTrue(vBefore["0101"]!!.verified)
      assertTrue(vBefore["03"]!!.verified)
      assertTrue(vBefore["07"]!!.verified)
      assertTrue(vBefore["0A"]!!.verified)
      assertTrue(vBefore["02"]!!.verified)

      // Negative response 7F 04 22 must NOT mark Mode 04 accepted
      val rejectedOutcome = engine.clearDtcsWithVerification()
      assertFalse(rejectedOutcome.commandAccepted)
      assertTrue(rejectedOutcome.errorDetail!!.contains("7F 04 22"))
      assertEquals(2, rejectedOutcome.afterStoredCount)
      assertFalse(engine.modeVerifications.value["04"]!!.verified)

      // Now allow Mode 04 clear (e.g. Key ON Engine OFF) and verify full post-clear state
      allowClear.set(true)
      val acceptedOutcome = engine.clearDtcsWithVerification()
      assertTrue(acceptedOutcome.commandAccepted)
      assertEquals(2, acceptedOutcome.beforeStoredCount)
      assertEquals(0, acceptedOutcome.afterStoredCount)
      assertEquals(1, acceptedOutcome.beforePendingCount)
      assertEquals(0, acceptedOutcome.afterPendingCount)
      assertEquals(1, acceptedOutcome.afterPermanentCount) // Permanent DTC stays until drive cycle!
      assertEquals(false, acceptedOutcome.afterMilOn)
      assertTrue(acceptedOutcome.freezeFrameCleared)
      assertNull(acceptedOutcome.afterFreezeFrame)
      assertTrue(acceptedOutcome.afterMil!!.monitors.any { it.nameEn == "Catalyst" && it.isSupported && !it.isComplete })
      assertTrue(engine.modeVerifications.value["04"]!!.verified)

      transport.disconnect()
    } finally {
      server.close()
    }
  }
}

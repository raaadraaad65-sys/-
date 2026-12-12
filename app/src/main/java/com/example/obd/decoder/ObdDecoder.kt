package com.example.obd.decoder

import com.example.obd.elm327.Elm327ResponseParser

object ObdPidCatalog {
  val allPids: List<ObdPidDefinition> =
    listOf(
      // ENGINE
      ObdPidDefinition("010C", "Engine RPM", "دورات المحرك", "RPM", SensorCategory.ENGINE, 0.0, 8000.0, 0),
      ObdPidDefinition("010D", "Vehicle Speed", "سرعة المركبة", "km/h", SensorCategory.ENGINE, 0.0, 255.0, 0),
      ObdPidDefinition("0105", "Coolant Temperature", "حرارة سائل التبريد", "°C", SensorCategory.ENGINE, -40.0, 140.0, 0),
      ObdPidDefinition("010F", "Intake Air Temp", "حرارة هواء السحب", "°C", SensorCategory.ENGINE, -40.0, 120.0, 0),
      ObdPidDefinition("0104", "Engine Load", "حمل المحرك المحسوب", "%", SensorCategory.ENGINE, 0.0, 100.0, 1),
      ObdPidDefinition("0143", "Absolute Load", "الحمل المطلق", "%", SensorCategory.ENGINE, 0.0, 200.0, 1),
      ObdPidDefinition("0111", "Throttle Position", "فتحة الخانق", "%", SensorCategory.ENGINE, 0.0, 100.0, 1),
      ObdPidDefinition("0149", "Accelerator Pedal D", "دواسة الوقود", "%", SensorCategory.ENGINE, 0.0, 100.0, 1),
      ObdPidDefinition("010E", "Ignition Timing Advance", "تقديم الإشعال", "°", SensorCategory.ENGINE, -64.0, 63.5, 1),
      ObdPidDefinition("011F", "Engine Runtime", "مدة تشغيل المحرك", "s", SensorCategory.ENGINE, 0.0, 65535.0, 0),
      // AIR INTAKE
      ObdPidDefinition("0110", "Mass Air Flow (MAF)", "تدفق الهواء MAF", "g/s", SensorCategory.AIR_INTAKE, 0.0, 300.0, 2),
      ObdPidDefinition("010B", "Intake MAP", "ضغط السحب MAP", "kPa", SensorCategory.AIR_INTAKE, 0.0, 255.0, 0),
      ObdPidDefinition("0133", "Barometric Pressure", "الضغط الجوي", "kPa", SensorCategory.AIR_INTAKE, 0.0, 255.0, 0),
      // FUEL
      ObdPidDefinition("0106", "STFT Bank 1", "تصحيح الوقود القصير B1", "%", SensorCategory.FUEL, -25.0, 25.0, 1),
      ObdPidDefinition("0107", "LTFT Bank 1", "تصحيح الوقود الطويل B1", "%", SensorCategory.FUEL, -25.0, 25.0, 1),
      ObdPidDefinition("0108", "STFT Bank 2", "تصحيح الوقود القصير B2", "%", SensorCategory.FUEL, -25.0, 25.0, 1),
      ObdPidDefinition("0109", "LTFT Bank 2", "تصحيح الوقود الطويل B2", "%", SensorCategory.FUEL, -25.0, 25.0, 1),
      ObdPidDefinition("010A", "Fuel Pressure", "ضغط الوقود", "kPa", SensorCategory.FUEL, 0.0, 765.0, 0),
      ObdPidDefinition("0123", "Fuel Rail Pressure (Gauge)", "ضغط مسطرة الوقود", "kPa", SensorCategory.FUEL, 0.0, 655350.0, 0),
      ObdPidDefinition("012F", "Fuel Tank Level", "مستوى خزان الوقود", "%", SensorCategory.FUEL, 0.0, 100.0, 1),
      ObdPidDefinition("015E", "Engine Fuel Rate", "معدل استهلاك الوقود", "L/h", SensorCategory.FUEL, 0.0, 100.0, 2),
      ObdPidDefinition("0144", "Equivalence Ratio (Lambda)", "نسبة التكافؤ Lambda", "λ", SensorCategory.FUEL, 0.0, 2.0, 3),
      // OXYGEN
      ObdPidDefinition("0114", "O2 Upstream B1S1 (V)", "حساس الأكسجين الأمامي B1S1", "V", SensorCategory.OXYGEN, 0.0, 1.275, 3),
      ObdPidDefinition("0115", "O2 Downstream B1S2 (V)", "حساس الأكسجين الخلفي B1S2", "V", SensorCategory.OXYGEN, 0.0, 1.275, 3),
      ObdPidDefinition("0118", "O2 Upstream B2S1 (V)", "حساس الأكسجين الأمامي B2S1", "V", SensorCategory.OXYGEN, 0.0, 1.275, 3),
      ObdPidDefinition("0119", "O2 Downstream B2S2 (V)", "حساس الأكسجين الخلفي B2S2", "V", SensorCategory.OXYGEN, 0.0, 1.275, 3),
      ObdPidDefinition("0124", "Wideband O2 B1S1 (V)", "حساس الأكسجين العريض B1S1", "V", SensorCategory.OXYGEN, 0.0, 8.0, 3),
      ObdPidDefinition("0134", "Wideband O2 B1S1 (mA)", "تيار حساس الأكسجين B1S1", "mA", SensorCategory.OXYGEN, -128.0, 128.0, 2),
      // ELECTRICAL
      ObdPidDefinition("0142", "ECU Module Voltage", "جهد وحدة التحكم ECU", "V", SensorCategory.ELECTRICAL, 0.0, 20.0, 2),
      ObdPidDefinition("ATRV", "Adapter Battery Voltage", "جهد البطارية (من الفاحص)", "V", SensorCategory.ELECTRICAL, 0.0, 20.0, 2),
      // ADDITIONAL
      ObdPidDefinition("013C", "Catalyst Temp B1S1", "حرارة دبة التلوث B1S1", "°C", SensorCategory.ADDITIONAL, -40.0, 1000.0, 1),
      ObdPidDefinition("015C", "Engine Oil Temp", "حرارة زيت المحرك", "°C", SensorCategory.ADDITIONAL, -40.0, 180.0, 0),
      ObdPidDefinition("012C", "Commanded EGR", "نسبة صمام EGR المطلوبة", "%", SensorCategory.ADDITIONAL, 0.0, 100.0, 1),
      ObdPidDefinition("012D", "EGR Error", "خطأ صمام EGR", "%", SensorCategory.ADDITIONAL, -100.0, 99.2, 1),
      ObdPidDefinition("012E", "Commanded EVAP Purge", "نسبة تبخير الوقود EVAP", "%", SensorCategory.ADDITIONAL, 0.0, 100.0, 1),
      ObdPidDefinition("0132", "EVAP System Vapor Pressure", "ضغط بخار نظام EVAP", "Pa", SensorCategory.ADDITIONAL, -8192.0, 8192.0, 1),
    )

  val byPid: Map<String, ObdPidDefinition> = allPids.associateBy { it.pidHex }

  /**
   * Core Phase 3 prioritized OBD-II PIDs:
   * RPM, Speed, Coolant Temp, MAF, MAP, Throttle Position, STFT B1, LTFT B1, Control Module Voltage.
   */
  val PRIORITY_LIVE_PIDS: List<String> =
    listOf("010C", "010D", "0105", "0110", "010B", "0111", "0106", "0107", "0142")

  val FAST_PRIORITY_PIDS: List<String> =
    listOf("010C", "010D", "0110", "010B", "0111", "0106")

  val SLOW_PRIORITY_PIDS: List<String> =
    listOf("0105", "0107", "0142")

  private val priorityOrderMap: Map<String, Int> =
    PRIORITY_LIVE_PIDS.withIndex().associate { (index, pid) -> pid to index }

  fun isPriorityPid(pidHex: String): Boolean = priorityOrderMap.containsKey(pidHex.uppercase())

  fun priorityIndex(pidHex: String): Int = priorityOrderMap[pidHex.uppercase()] ?: Int.MAX_VALUE

  fun isBitmaskIndicatorPid(pidHex: String): Boolean =
    pidHex.uppercase() in setOf("0100", "0120", "0140", "0160", "0180", "01A0", "01C0", "01E0")

  fun formatTimestamp(timestampMs: Long?, includeMillis: Boolean = false): String {
    if (timestampMs == null || timestampMs <= 0L) return "--:--:--"
    val pattern = if (includeMillis) "HH:mm:ss.SSS" else "HH:mm:ss"
    val sdf = java.text.SimpleDateFormat(pattern, java.util.Locale.US)
    return sdf.format(java.util.Date(timestampMs))
  }
}

object ObdDecoder {

  /**
   * Extracts clean hex bytes from a single or multi-ECU ELM327 response for a given mode + PID.
   * For example, modeByte=0x41, pidByte=0x0C -> returns data bytes [A, B, ...] from the first valid ECU line.
   */
  fun extractPidDataBytes(
    rawResponse: String,
    expectedModeByte: Int,
    expectedPidByte: Int,
  ): List<Int>? {
    if (Elm327ResponseParser.isErrorOrNoData(rawResponse)) return null
    val allLines = extractAllPidDataLines(rawResponse, expectedModeByte, expectedPidByte)
    return allLines.firstOrNull()
  }

  /**
   * Supports multi-ECU responses where multiple control modules respond on separate lines.
   */
  fun extractAllPidDataLines(
    rawResponse: String,
    expectedModeByte: Int,
    expectedPidByte: Int,
  ): List<List<Int>> {
    if (Elm327ResponseParser.isErrorOrNoData(rawResponse)) return emptyList()
    val results = mutableListOf<List<Int>>()
    val lines = rawResponse.replace('\r', '\n').split('\n')
    val modeHex = expectedModeByte.toString(16).uppercase().padStart(2, '0')
    val pidHex = expectedPidByte.toString(16).uppercase().padStart(2, '0')
    val prefix = "$modeHex$pidHex"

    for (rawLine in lines) {
      val line = stripIsoTpFramePrefix(rawLine).replace(" ", "").uppercase()
      if (line.length < 4) continue
      val idx = line.indexOf(prefix)
      if (idx == -1) continue
      // Only match aligned byte boundaries (even hex index)
      if (idx % 2 != 0) continue
      val payloadHex = line.substring(idx + 4)
      val bytes = hexToBytes(payloadHex)
      if (bytes.isNotEmpty()) {
        results.add(bytes)
      }
    }
    return results
  }

  fun decodeSupportedPidsBitmask(rawResponse: String, basePid: Int): Set<String> {
    val lines = extractAllPidDataLines(rawResponse, 0x41, basePid)
    if (lines.isEmpty()) return emptySet()
    val supported = mutableSetOf<String>()
    for (bytes in lines) {
      if (bytes.size < 4) continue
      for (byteIndex in 0 until 4) {
        val b = bytes[byteIndex]
        for (bit in 7 downTo 0) {
          if ((b and (1 shl bit)) != 0) {
            val pidNumber = basePid + byteIndex * 8 + (8 - bit)
            val pidHex = "01" + pidNumber.toString(16).uppercase().padStart(2, '0')
            supported.add(pidHex)
          }
        }
      }
    }
    return supported
  }

  fun decodePidValue(pidHex: String, rawResponse: String): Double? {
    val upperPid = pidHex.uppercase()
    if (upperPid == "ATRV") {
      return decodeAdapterVoltage(rawResponse)
    }
    if (upperPid.length != 4) return null
    val modeNum = upperPid.substring(0, 2).toIntOrNull(16) ?: return null
    val pidNum = upperPid.substring(2, 4).toIntOrNull(16) ?: return null
    val expectedResponseMode = modeNum + 0x40
    val bytes = extractPidDataBytes(rawResponse, expectedResponseMode, pidNum) ?: return null
    return decodePidFromBytes(pidNum, bytes)
  }

  fun decodePidFromBytes(pidNum: Int, bytes: List<Int>): Double? {
    fun a(): Int? = bytes.getOrNull(0)
    fun b(): Int? = bytes.getOrNull(1)
    fun c(): Int? = bytes.getOrNull(2)
    fun d(): Int? = bytes.getOrNull(3)

    return when (pidNum) {
      0x04 -> a()?.let { it * 100.0 / 255.0 } // Engine Load %
      0x05 -> a()?.let { it - 40.0 } // Coolant Temp °C
      0x06, 0x07, 0x08, 0x09 -> a()?.let { (it - 128.0) * 100.0 / 128.0 } // Fuel Trim %
      0x0A -> a()?.let { it * 3.0 } // Fuel Pressure kPa
      0x0B -> a()?.toDouble() // MAP kPa
      0x0C -> {
        val aa = a() ?: return null
        val bb = b() ?: return null
        ((aa * 256) + bb) / 4.0 // RPM
      }
      0x0D -> a()?.toDouble() // Speed km/h
      0x0E -> a()?.let { (it / 2.0) - 64.0 } // Timing Advance °
      0x0F -> a()?.let { it - 40.0 } // Intake Air Temp °C
      0x10 -> {
        val aa = a() ?: return null
        val bb = b() ?: return null
        ((aa * 256) + bb) / 100.0 // MAF g/s
      }
      0x11 -> a()?.let { it * 100.0 / 255.0 } // Throttle %
      0x14, 0x15, 0x16, 0x17, 0x18, 0x19, 0x1A, 0x1B -> a()?.let { it / 200.0 } // O2 V
      0x1F -> {
        val aa = a() ?: return null
        val bb = b() ?: return null
        ((aa * 256) + bb).toDouble() // Runtime seconds
      }
      0x21 -> {
        val aa = a() ?: return null
        val bb = b() ?: return null
        ((aa * 256) + bb).toDouble() // Distance with MIL km
      }
      0x22 -> {
        val aa = a() ?: return null
        val bb = b() ?: return null
        ((aa * 256) + bb) * 0.079 // Fuel Rail Pressure relative kPa
      }
      0x23 -> {
        val aa = a() ?: return null
        val bb = b() ?: return null
        ((aa * 256) + bb) * 10.0 // Fuel Rail Gauge Pressure kPa
      }
      0x24, 0x25, 0x26, 0x27, 0x28, 0x29, 0x2A, 0x2B -> {
        val cc = c() ?: return null
        val dd = d() ?: return null
        ((cc * 256) + dd) * (8.0 / 65535.0) // Wideband O2 Voltage
      }
      0x2C -> a()?.let { it * 100.0 / 255.0 } // Commanded EGR %
      0x2D -> a()?.let { (it - 128.0) * 100.0 / 128.0 } // EGR Error %
      0x2E -> a()?.let { it * 100.0 / 255.0 } // Commanded EVAP purge %
      0x2F -> a()?.let { it * 100.0 / 255.0 } // Fuel Tank Level %
      0x32 -> {
        val aa = a() ?: return null
        val bb = b() ?: return null
        val signed = ((aa.toByte().toInt() shl 8) or bb)
        signed / 4.0 // EVAP Vapor Pressure Pa
      }
      0x33 -> a()?.toDouble() // Barometric Pressure kPa
      0x34, 0x35, 0x36, 0x37, 0x38, 0x39, 0x3A, 0x3B -> {
        val cc = c() ?: return null
        val dd = d() ?: return null
        (((cc * 256) + dd) / 256.0) - 128.0 // Wideband O2 Current mA
      }
      0x3C, 0x3D, 0x3E, 0x3F -> {
        val aa = a() ?: return null
        val bb = b() ?: return null
        (((aa * 256) + bb) / 10.0) - 40.0 // Catalyst Temp °C
      }
      0x42 -> {
        val aa = a() ?: return null
        val bb = b() ?: return null
        ((aa * 256) + bb) / 1000.0 // Control Module Voltage V
      }
      0x43 -> {
        val aa = a() ?: return null
        val bb = b() ?: return null
        ((aa * 256) + bb) * 100.0 / 255.0 // Absolute Load %
      }
      0x44 -> {
        val aa = a() ?: return null
        val bb = b() ?: return null
        ((aa * 256) + bb) * (2.0 / 65535.0) // Equivalence Ratio (lambda)
      }
      0x49, 0x4A -> a()?.let { it * 100.0 / 255.0 } // Accelerator Pedal %
      0x5C -> a()?.let { it - 40.0 } // Oil Temp °C
      0x5E -> {
        val aa = a() ?: return null
        val bb = b() ?: return null
        ((aa * 256) + bb) / 20.0 // Engine Fuel Rate L/h
      }
      else -> null
    }
  }

  fun decodeAdapterVoltage(rawResponse: String): Double? {
    if (Elm327ResponseParser.isErrorOrNoData(rawResponse)) return null
    val match = Regex("(\\d+(?:\\.\\d+)?)").find(rawResponse) ?: return null
    return match.groupValues[1].toDoubleOrNull()
  }

  fun decodeMilAndReadiness(rawResponse: String): MilAndReadinessStatus? {
    val lines = extractAllPidDataLines(rawResponse, 0x41, 0x01).filter { it.size >= 4 }
    if (lines.isEmpty()) return null

    var milOn = false
    var dtcCount = 0
    var isDiesel = false
    var bSupported = 0
    var bIncomplete = 0
    var cSupported = 0
    var dIncomplete = 0

    for (bytes in lines) {
      val a = bytes[0]
      val b = bytes[1]
      val c = bytes[2]
      val d = bytes[3]
      if ((a and 0x80) != 0) milOn = true
      dtcCount += (a and 0x7F)
      if ((b and 0x08) != 0) isDiesel = true
      bSupported = bSupported or (b and 0x07)
      bIncomplete = bIncomplete or (b and 0x70)
      cSupported = cSupported or c
      dIncomplete = dIncomplete or d
    }

    val monitors = mutableListOf<ReadinessMonitor>()
    fun addMonitor(nameEn: String, nameAr: String, supported: Boolean, incomplete: Boolean) {
      monitors.add(
        ReadinessMonitor(
          nameEn = nameEn,
          nameAr = nameAr,
          isSupported = supported,
          isComplete = supported && !incomplete,
        )
      )
    }

    // Byte B bits 0..2 supported, bits 4..6 incomplete (1 = incomplete, 0 = complete)
    addMonitor("Misfire", "الاشتعال الخاطئ", (bSupported and 0x01) != 0, (bIncomplete and 0x10) != 0)
    addMonitor("Fuel System", "نظام الوقود", (bSupported and 0x02) != 0, (bIncomplete and 0x20) != 0)
    addMonitor("Components", "المكونات الشاملة", (bSupported and 0x04) != 0, (bIncomplete and 0x40) != 0)

    if (!isDiesel) {
      addMonitor("Catalyst", "دبة التلوث", (cSupported and 0x01) != 0, (dIncomplete and 0x01) != 0)
      addMonitor("Heated Catalyst", "تسخين دبة التلوث", (cSupported and 0x02) != 0, (dIncomplete and 0x02) != 0)
      addMonitor("EVAP System", "نظام تبخير الوقود", (cSupported and 0x04) != 0, (dIncomplete and 0x04) != 0)
      addMonitor("Secondary Air", "الهواء الثانوي", (cSupported and 0x08) != 0, (dIncomplete and 0x08) != 0)
      addMonitor("O2 Sensor", "حساس الأكسجين", (cSupported and 0x20) != 0, (dIncomplete and 0x20) != 0)
      addMonitor("O2 Sensor Heater", "سخان حساس الأكسجين", (cSupported and 0x40) != 0, (dIncomplete and 0x40) != 0)
      addMonitor("EGR / VVT", "نظام EGR / VVT", (cSupported and 0x80) != 0, (dIncomplete and 0x80) != 0)
    } else {
      addMonitor("NMHC Catalyst", "محفز NMHC", (cSupported and 0x01) != 0, (dIncomplete and 0x01) != 0)
      addMonitor("NOx / SCR", "معالجة NOx", (cSupported and 0x02) != 0, (dIncomplete and 0x02) != 0)
      addMonitor("Boost Pressure", "ضغط التيربو", (cSupported and 0x08) != 0, (dIncomplete and 0x08) != 0)
      addMonitor("Exhaust Gas Sensor", "حساس العادم", (cSupported and 0x20) != 0, (dIncomplete and 0x20) != 0)
      addMonitor("PM Filter (DPF)", "فلتر الجسيمات DPF", (cSupported and 0x40) != 0, (dIncomplete and 0x40) != 0)
      addMonitor("EGR / VVT", "نظام EGR / VVT", (cSupported and 0x80) != 0, (dIncomplete and 0x80) != 0)
    }

    return MilAndReadinessStatus(
      milOn = milOn,
      dtcCountFromMil = dtcCount,
      isCompressionIgnition = isDiesel,
      monitors = monitors,
    )
  }

  /**
   * Decodes Mode 03 (0x43), Mode 07 (0x47), and Mode 0A (0x4A) DTC responses.
   * Handles CAN ISO-TP multi-frame (including trailing 00/AA/55 padding), multi-ECU blocks,
   * and legacy ISO 9141-2 / KWP2000 / J1850 6-byte responses.
   */
  fun decodeDtcCodes(rawResponse: String, expectedResponseModeByte: Int): List<String> {
    if (Elm327ResponseParser.isErrorOrNoData(rawResponse)) return emptyList()
    val modeHex = expectedResponseModeByte.toString(16).uppercase().padStart(2, '0')
    val blocks = extractMultiFrameBlocks(rawResponse, modeHex)
    if (blocks.isEmpty()) return emptyList()

    val codes = linkedSetOf<String>()
    for ((bytes, isIsoTpFramed) in blocks) {
      if (bytes.isEmpty()) continue
      if (bytes.size == 1 && bytes[0] == 0) continue

      val possibleCount = bytes[0]
      val remaining = bytes.size - 1
      val isCanWithCount =
        when {
          isIsoTpFramed -> true
          bytes.size >= 3 && possibleCount * 2 == remaining -> true
          bytes.size >= 3 && bytes.size % 2 == 1 && possibleCount in 0..(remaining / 2) -> true
          bytes.size >= 4 &&
            possibleCount > 0 &&
            (bytes[1] != 0 || bytes[2] != 0) &&
            1 + possibleCount * 2 <= bytes.size &&
            bytes.drop(1 + possibleCount * 2).all { it == 0x00 || it == 0xAA || it == 0x55 } -> true
          else -> false
        }

      var index = if (isCanWithCount) 1 else 0
      val maxBytes =
        if (isCanWithCount && possibleCount > 0 && 1 + possibleCount * 2 <= bytes.size) {
          1 + possibleCount * 2
        } else {
          bytes.size
        }

      while (index + 1 < maxBytes) {
        val b1 = bytes[index]
        val b2 = bytes[index + 1]
        index += 2
        if (b1 == 0 && b2 == 0) continue
        codes.add(decodeTwoBytesToDtc(b1, b2))
      }
    }
    return codes.toList()
  }

  fun decodeTwoBytesToDtc(b1: Int, b2: Int): String {
    val prefixChar =
      when ((b1 and 0xC0) shr 6) {
        0 -> 'P'
        1 -> 'C'
        2 -> 'B'
        else -> 'U'
      }
    val d2 = ((b1 and 0x30) shr 4).toString(16).uppercase()
    val d3 = (b1 and 0x0F).toString(16).uppercase()
    val d4 = ((b2 and 0xF0) shr 4).toString(16).uppercase()
    val d5 = (b2 and 0x0F).toString(16).uppercase()
    return "$prefixChar$d2$d3$d4$d5"
  }

  fun decodeFreezeFrameDtc(rawResponse: String): String? {
    if (Elm327ResponseParser.isErrorOrNoData(rawResponse)) return null
    val bytes = extractPidDataBytes(rawResponse, 0x42, 0x02) ?: return null
    // Mode 02 PID 02 standard: 42 02 <frame=00> <B1> <B2> OR 42 02 <B1> <B2>
    val b1: Int
    val b2: Int
    if (bytes.size >= 3 && bytes[0] == 0x00) {
      b1 = bytes[1]
      b2 = bytes[2]
    } else if (bytes.size >= 2) {
      b1 = bytes[0]
      b2 = bytes[1]
    } else {
      return null
    }
    if (b1 == 0 && b2 == 0) return null
    return decodeTwoBytesToDtc(b1, b2)
  }

  fun decodeMode02Value(pidNum: Int, rawResponse: String): Double? {
    val bytes = extractPidDataBytes(rawResponse, 0x42, pidNum) ?: return null
    val expectedDataLen = expectedMode01DataBytes(pidNum)
    // Strip frame number byte 0x00 only when at least expectedDataLen + 1 bytes are present
    val dataBytes =
      if (bytes.size >= expectedDataLen + 1 && bytes[0] == 0x00) bytes.drop(1) else bytes
    return decodePidFromBytes(pidNum, dataBytes)
  }

  private fun expectedMode01DataBytes(pidNum: Int): Int =
    when (pidNum) {
      0x0C, 0x10, 0x1F, 0x21, 0x22, 0x23, 0x32, 0x3C, 0x3D, 0x3E, 0x3F, 0x42, 0x43, 0x44, 0x5E -> 2
      0x01, 0x24, 0x25, 0x26, 0x27, 0x28, 0x29, 0x2A, 0x2B, 0x34, 0x35, 0x36, 0x37, 0x38, 0x39, 0x3A, 0x3B -> 4
      else -> 1
    }

  fun decodeMode09Ascii(rawResponse: String, expectedPidHex: String): String {
    if (Elm327ResponseParser.isErrorOrNoData(rawResponse)) return ""
    val payloadBytes = extractMultiFramePayloadBytes(rawResponse, "49$expectedPidHex")
    if (payloadBytes.isEmpty()) return ""
    // First byte in Mode 09 02/04/0A is typically NODI (number of data items = 01)
    val startIdx = if (payloadBytes.isNotEmpty() && payloadBytes[0] in 1..8) 1 else 0
    val chars =
      payloadBytes.drop(startIdx).mapNotNull { b ->
        if (b in 0x20..0x7E) b.toChar() else null
      }
    return chars.joinToString("").trim()
  }

  fun decodeMode09Cvn(rawResponse: String): String {
    if (Elm327ResponseParser.isErrorOrNoData(rawResponse)) return ""
    val payloadBytes = extractMultiFramePayloadBytes(rawResponse, "4906")
    if (payloadBytes.isEmpty()) return ""
    val startIdx = if (payloadBytes.isNotEmpty() && payloadBytes[0] in 1..4) 1 else 0
    return payloadBytes.drop(startIdx).joinToString("") { it.toString(16).uppercase().padStart(2, '0') }
  }

  fun decodeMode06(rawResponse: String): List<OnBoardMonitorResult> {
    if (Elm327ResponseParser.isErrorOrNoData(rawResponse)) return emptyList()
    val results = mutableListOf<OnBoardMonitorResult>()
    val lines = rawResponse.replace('\r', '\n').split('\n')
    for (rawLine in lines) {
      val clean = stripIsoTpFramePrefix(rawLine).replace(" ", "").uppercase()
      val idx = clean.indexOf("46")
      if (idx == -1 || idx % 2 != 0) continue
      val bytes = hexToBytes(clean.substring(idx + 2))
      // Standard CAN Mode 06 record: MID, TID, UAS, ValHi, ValLo, MinHi, MinLo, MaxHi, MaxLo (9 bytes)
      var pos = 0
      while (pos + 8 < bytes.size) {
        val mid = bytes[pos]
        val tid = bytes[pos + 1]
        val value = (bytes[pos + 3] shl 8) or bytes[pos + 4]
        val min = (bytes[pos + 5] shl 8) or bytes[pos + 6]
        val max = (bytes[pos + 7] shl 8) or bytes[pos + 8]
        results.add(
          OnBoardMonitorResult(
            testIdHex = mid.toString(16).uppercase().padStart(2, '0'),
            componentIdHex = tid.toString(16).uppercase().padStart(2, '0'),
            value = value,
            minLimit = min,
            maxLimit = max,
            passed = value in min..max,
          )
        )
        pos += 9
      }
    }
    return results
  }

  private fun extractMultiFrameBlocks(
    rawResponse: String,
    markerPrefixHex: String,
  ): List<Pair<List<Int>, Boolean>> {
    val lines = rawResponse.replace('\r', '\n').split('\n').map { it.trim() }.filter { it.isNotEmpty() }
    val upperMarker = markerPrefixHex.uppercase()
    val blocks = mutableListOf<Pair<List<Int>, Boolean>>()
    var currentHex = StringBuilder()
    var currentIsIsoTp = false
    var inBlock = false

    fun flushCurrent() {
      if (inBlock) {
        blocks.add(hexToBytes(currentHex.toString()) to currentIsIsoTp)
        currentHex = StringBuilder()
        currentIsIsoTp = false
        inBlock = false
      }
    }

    for (line in lines) {
      val hasIsoTpColon = line.indexOf(':') in 1..3
      val frameIdx = if (hasIsoTpColon) line.substringBefore(':').trim().toIntOrNull() else null
      val stripped = stripIsoTpFramePrefix(line).replace(" ", "").uppercase()
      if (stripped.isEmpty()) continue

      if (hasIsoTpColon && frameIdx != null && frameIdx > 0 && inBlock) {
        // Consecutive ISO-TP frame (1:, 2:, ...)
        currentIsIsoTp = true
        currentHex.append(stripped)
        continue
      }

      val idx = stripped.indexOf(upperMarker)
      if (idx != -1 && idx % 2 == 0) {
        // Start of a new ECU response block
        flushCurrent()
        inBlock = true
        currentIsIsoTp = hasIsoTpColon
        currentHex.append(stripped.substring(idx + upperMarker.length))
      } else if (inBlock && hasIsoTpColon) {
        currentIsIsoTp = true
        currentHex.append(stripped)
      }
    }
    flushCurrent()
    return blocks
  }

  fun extractMultiFramePayloadBytes(rawResponse: String, markerPrefixHex: String): List<Int> {
    val blocks = extractMultiFrameBlocks(rawResponse, markerPrefixHex)
    return blocks.firstOrNull()?.first ?: emptyList()
  }

  private fun stripIsoTpFramePrefix(line: String): String {
    val trimmed = line.trim()
    val colonIdx = trimmed.indexOf(':')
    val afterColon =
      if (colonIdx in 1..3) trimmed.substring(colonIdx + 1).trim() else trimmed
    // Also remove optional CAN 3-char header (e.g. "7E8 ") if ATH1 were ever active
    val parts = afterColon.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (parts.size >= 2 && parts[0].length == 3 && parts[0].all { it.isDigit() || it in 'A'..'F' || it in 'a'..'f' }) {
      val second = parts[1]
      if (second.length == 2 && second.all { it.isDigit() || it in 'A'..'F' || it in 'a'..'f' }) {
        return parts.drop(1).joinToString("")
      }
    }
    return afterColon
  }

  fun hexToBytes(hex: String): List<Int> {
    val clean = hex.filter { it.isDigit() || it in 'A'..'F' || it in 'a'..'f' }
    val count = clean.length / 2
    val out = ArrayList<Int>(count)
    for (i in 0 until count) {
      val b = clean.substring(i * 2, i * 2 + 2).toIntOrNull(16) ?: break
      out.add(b)
    }
    return out
  }
}

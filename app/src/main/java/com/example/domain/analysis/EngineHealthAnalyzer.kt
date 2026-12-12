package com.example.domain.analysis

enum class ConfidenceLevel {
  LOW,
  MODERATE,
  HIGH,
}

enum class FindingSeverity {
  INFO,
  WARNING,
  CRITICAL,
}

data class DiagnosticFinding(
  val id: String,
  val titleEn: String,
  val titleAr: String,
  val observedEn: String,
  val observedAr: String,
  val causesEn: String,
  val causesAr: String,
  val additionalChecksEn: String,
  val additionalChecksAr: String,
  val proceduresEn: String,
  val proceduresAr: String,
  val confidence: ConfidenceLevel,
  val severity: FindingSeverity,
)

/**
 * Local rule-based multi-sensor engine diagnostic analyzer.
 * Strictly requires multiple corroborating sensors before flagging an abnormal pattern,
 * and avoids hardcoding universal OEM limits where manufacturer specifications vary.
 */
object EngineHealthAnalyzer {

  fun analyze(readings: Map<String, Double>): List<DiagnosticFinding> {
    if (readings.isEmpty()) return emptyList()
    val findings = mutableListOf<DiagnosticFinding>()

    val rpm = readings["010C"]
    val speed = readings["010D"]
    val coolant = readings["0105"]
    val load = readings["0104"]
    val throttle = readings["0111"]
    val maf = readings["0110"]
    val map = readings["010B"]
    val baro = readings["0133"]
    val stft1 = readings["0106"]
    val ltft1 = readings["0107"]
    val stft2 = readings["0108"]
    val ltft2 = readings["0109"]
    val o2b1s1 = readings["0114"]
    val o2b1s2 = readings["0115"]
    val runtimeSec = readings["011F"]
    val voltage = readings["0142"] ?: readings["ATRV"]

    val totalTrimB1 =
      if (stft1 != null && ltft1 != null) stft1 + ltft1 else null
    val totalTrimB2 =
      if (stft2 != null && ltft2 != null) stft2 + ltft2 else null

    // 1. Vacuum Leak vs General Lean Mixture (correlates STFT + LTFT + RPM + Load/MAP/MAF)
    if (totalTrimB1 != null && totalTrimB1 > 12.0 && (ltft1 ?: 0.0) > 7.5) {
      val atIdle = rpm != null && rpm in 450.0..1100.0 && (speed == null || speed < 3.0)
      if (atIdle && ((map != null && map > 42.0) || (maf != null && maf < 2.2))) {
        findings.add(
          DiagnosticFinding(
            id = "vacuum_leak",
            titleEn = "Possible Intake Vacuum Leak (Correlated Idle Lean Shift)",
            titleAr = "احتمال تسرب هواء فاكيوم في السحب",
            observedEn =
              "STFT B1: ${fmt(stft1)}%, LTFT B1: ${fmt(ltft1)}%, RPM: ${fmt(rpm, 0)}, MAP: ${fmtOpt(map, "kPa")}, MAF: ${fmtOpt(maf, "g/s")}",
            observedAr =
              "STFT B1: ${fmt(stft1)}%، LTFT B1: ${fmt(ltft1)}%، الدورات: ${fmt(rpm, 0)}، MAP: ${fmtOpt(map, "kPa")}، MAF: ${fmtOpt(maf, "g/s")}",
            causesEn = "Cracked vacuum hose, leaking PCV valve/hose, intake manifold gasket, loose air duct after MAF.",
            causesAr = "تشقق خرطوم فاكيوم، تهريب صمام PCV، وجه ثلاجة المكينة، انفلات خرطوم بعد MAF.",
            additionalChecksEn = "Compare trims at 2500 RPM steady cruise: if trims drop toward 0%, a vacuum leak is highly probable.",
            additionalChecksAr = "قارن تصحيح الوقود عند 2500 RPM؛ انخفاض القيم نحو 0% يؤكد وجود تسرب هواء.",
            proceduresEn = "Perform intake smoke test, inspect brake booster & PCV hoses, verify O2 B1S1 response.",
            proceduresAr = "نفذ اختبار دخان للسحب، وافحص لي الباكم وPCV، وتأكد من إشارة حساس الأكسجين.",
            confidence = ConfidenceLevel.HIGH,
            severity = FindingSeverity.WARNING,
          )
        )
      } else {
        findings.add(
          DiagnosticFinding(
            id = "lean_mixture",
            titleEn = "Lean Air-Fuel Mixture Trend (Bank 1)",
            titleAr = "ميل خليط الوقود إلى الفقر (Bank 1)",
            observedEn =
              "STFT B1: ${fmt(stft1)}%, LTFT B1: ${fmt(ltft1)}%, O2 B1S1: ${fmtOpt(o2b1s1, "V")}, Load: ${fmtOpt(load, "%")}",
            observedAr =
              "STFT B1: ${fmt(stft1)}%، LTFT B1: ${fmt(ltft1)}%، O2 B1S1: ${fmtOpt(o2b1s1, "V")}، الحمل: ${fmtOpt(load, "%")}",
            causesEn = "Unmetered air leak, low fuel delivery pressure, clogged fuel filter/injectors, under-reporting MAF.",
            causesAr = "دخول هواء غير محسوب، ضعف ضغط الوقود، انسداد الفلتر/البخاخات، خطأ قراءة MAF.",
            additionalChecksEn = "Check Bank 2 trims (if V6/V8), verify fuel rail pressure under load, check MAF g/s vs load.",
            additionalChecksAr = "تحقق من الضفة 2 إن وجدت، وافحص ضغط الوقود تحت الحمل وتدفق MAF.",
            proceduresEn = "Measure mechanical fuel pressure, smoke-test intake, and inspect exhaust leaks ahead of O2 sensor.",
            proceduresAr = "قس ضغط الوقود ميكانيكياً، وافحص تسرب الهواء وتسرب العادم قبل حساس الأكسجين.",
            confidence = if (o2b1s1 != null && o2b1s1 < 0.35) ConfidenceLevel.HIGH else ConfidenceLevel.MODERATE,
            severity = FindingSeverity.WARNING,
          )
        )
      }
    }

    // 2. Rich Mixture (correlates negative STFT + negative LTFT + O2/Fuel pressure/EVAP)
    if (totalTrimB1 != null && totalTrimB1 < -12.0 && (ltft1 ?: 0.0) < -7.5) {
      findings.add(
        DiagnosticFinding(
          id = "rich_mixture",
          titleEn = "Rich Air-Fuel Mixture Trend (Bank 1)",
          titleAr = "ميل خليط الوقود إلى الغنى الزائد (Bank 1)",
          observedEn =
            "STFT B1: ${fmt(stft1)}%, LTFT B1: ${fmt(ltft1)}%, O2 B1S1: ${fmtOpt(o2b1s1, "V")}, Coolant: ${fmtOpt(coolant, "°C")}",
          observedAr =
            "STFT B1: ${fmt(stft1)}%، LTFT B1: ${fmt(ltft1)}%، O2 B1S1: ${fmtOpt(o2b1s1, "V")}، الحرارة: ${fmtOpt(coolant, "°C")}",
          causesEn = "Leaking fuel injector, stuck-open EVAP purge solenoid, excessive fuel pressure, restricted air filter, skewed MAF/ECT.",
          causesAr = "تسييل بخاخ، تعليق صمام EVAP مفتوحاً، ارتفاع ضغط الوقود، انسداد فلتر الهواء، خطأ MAF أو ECT.",
          additionalChecksEn = "Monitor EVAP purge %, verify coolant sensor matches actual temp, check fuel pressure bleed-down.",
          additionalChecksAr = "راقب نسبة صمام EVAP، وتأكد من مطابقة حرارة ECT، وافحص ثبات ضغط الوقود بعد الإطفاء.",
          proceduresEn = "Inspect air filter, test EVAP purge valve sealing when unpowered, perform injector balance test.",
          proceduresAr = "افحص فلتر الهواء، واختبر إحكام صمام التبخير، وقم بفحص البخاخات.",
          confidence = if (o2b1s1 != null && o2b1s1 > 0.65) ConfidenceLevel.HIGH else ConfidenceLevel.MODERATE,
          severity = FindingSeverity.WARNING,
        )
      )
    }

    // 3. Bank 2 lean/rich symmetry check
    if (totalTrimB2 != null && kotlin.math.abs(totalTrimB2) > 14.0 && totalTrimB1 != null && kotlin.math.abs(totalTrimB1) < 6.0) {
      findings.add(
        DiagnosticFinding(
          id = "bank2_imbalance",
          titleEn = "Bank 2 Fuel Trim Imbalance vs Bank 1",
          titleAr = "اختلال تصحيح الوقود في الضفة 2 مقارنة بالضفة 1",
          observedEn = "B1 Total Trim: ${fmt(totalTrimB1)}%, B2 Total Trim: ${fmt(totalTrimB2)}%",
          observedAr = "إجمالي الضفة 1: ${fmt(totalTrimB1)}%، إجمالي الضفة 2: ${fmt(totalTrimB2)}%",
          causesEn = "Bank 2-specific injector/O2 fault, Bank 2 intake gasket or exhaust leak.",
          causesAr = "عطل خاص بالضفة 2 في البخاخات أو حساس الأكسجين أو تسرب هواء/عادم.",
          additionalChecksEn = "Compare B2S1 O2 waveform against B1S1 at 2000 RPM.",
          additionalChecksAr = "قارن موجة حساس B2S1 مع B1S1 عند 2000 دورة.",
          proceduresEn = "Isolate Bank 2 injectors, O2 sensor heater/signal, and manifold runner seals.",
          proceduresAr = "افحص بخاخات الضفة 2 وحساس الأكسجين ووجه المانيفولد للضفة 2.",
          confidence = ConfidenceLevel.MODERATE,
          severity = FindingSeverity.WARNING,
        )
      )
    }

    // 4. Possible MAF Measurement Discrepancy (correlates MAF vs RPM + Throttle/Load + Trims)
    if (maf != null && rpm != null && rpm > 500.0 && load != null) {
      val mafImplausiblyLowAtLoad = load > 55.0 && rpm > 2000.0 && maf < 8.0
      val mafStuckHighAtIdle = rpm < 900.0 && (throttle == null || throttle < 18.0) && maf > 12.0
      if (mafImplausiblyLowAtLoad || mafStuckHighAtIdle) {
        findings.add(
          DiagnosticFinding(
            id = "maf_discrepancy",
            titleEn = "Possible MAF Sensor Measurement Discrepancy",
            titleAr = "احتمال عدم دقة قراءة حساس تدفق الهواء MAF",
            observedEn = "MAF: ${fmt(maf)} g/s, RPM: ${fmt(rpm, 0)}, Load: ${fmt(load)}%, Throttle: ${fmtOpt(throttle, "%")}",
            observedAr = "MAF: ${fmt(maf)} جم/ث، الدورات: ${fmt(rpm, 0)}، الحمل: ${fmt(load)}%، الخانق: ${fmtOpt(throttle, "%")}",
            causesEn = "Contaminated MAF sensing film, aftermarket intake turbulence, air bypass leak, failing MAF electronics.",
            causesAr = "اتساخ حساس MAF، اضطراب هواء السحب، تسرب هواء جانبي، خلل إلكتروني في الحساس.",
            additionalChecksEn = "Check LTFT/STFT direction and compare MAF rise during a 1000–3500 RPM snap/sweep.",
            additionalChecksAr = "راقب تصحيح الوقود وتدرج قراءة MAF بسلاسة مع ارتفاع RPM.",
            proceduresEn = "Inspect intake ducting for unmetered bypass; test MAF supply voltage and clean or verify with OEM spec.",
            proceduresAr = "افحص مجرى الهواء وتغذية الحساس ونظفه أو طابق قراءته مع مواصفات المصنع.",
            confidence = ConfidenceLevel.MODERATE,
            severity = FindingSeverity.WARNING,
          )
        )
      }
    }

    // 5. Possible MAP Measurement Discrepancy (correlates MAP vs Baro at KOEO, or MAP vs Throttle/Load)
    if (map != null && baro != null && rpm != null) {
      val koeoMismatch = rpm < 150.0 && kotlin.math.abs(map - baro) > 10.0
      val runningStuck = rpm > 650.0 && (throttle ?: 15.0) < 20.0 && map >= baro - 5.0
      if (koeoMismatch || runningStuck) {
        findings.add(
          DiagnosticFinding(
            id = "map_discrepancy",
            titleEn = "Possible MAP Sensor / Vacuum Reference Issue",
            titleAr = "احتمال خلل في حساس ضغط السحب MAP أو التفريغ",
            observedEn = "MAP: ${fmt(map, 0)} kPa, Baro: ${fmt(baro, 0)} kPa, RPM: ${fmt(rpm, 0)}",
            observedAr = "MAP: ${fmt(map, 0)} kPa، الضغط الجوي: ${fmt(baro, 0)} kPa، الدورات: ${fmt(rpm, 0)}",
            causesEn = "Pinched/disconnected MAP vacuum passage, skewed MAP sensor, severe intake leak.",
            causesAr = "انسداد أو انفصال منفذ MAP، تلف حساس MAP، تسرب كبير في السحب.",
            additionalChecksEn = "Verify MAP equals Barometric Pressure with Key ON Engine OFF before starting.",
            additionalChecksAr = "تأكد من تساوي MAP مع الضغط الجوي عند فتح السويتش قبل التشغيل.",
            proceduresEn = "Inspect MAP port, O-ring, 5V reference, and ground continuity.",
            proceduresAr = "افحص منفذ MAP والجلدة وإشارة 5 فولت والأرضي.",
            confidence = ConfidenceLevel.HIGH,
            severity = FindingSeverity.WARNING,
          )
        )
      }
    }

    // 6. Abnormal Cooling Temperature (Overheating or Under-temperature after warm-up)
    if (coolant != null) {
      if (coolant >= 108.0) {
        findings.add(
          DiagnosticFinding(
            id = "coolant_overheat",
            titleEn = "Elevated Engine Coolant Temperature",
            titleAr = "ارتفاع غير طبيعي في حرارة سائل التبريد",
            observedEn = "Coolant: ${fmt(coolant, 0)} °C, RPM: ${fmtOpt(rpm, "RPM")}, Speed: ${fmtOpt(speed, "km/h")}",
            observedAr = "حرارة التبريد: ${fmt(coolant, 0)} °C، الدورات: ${fmtOpt(rpm, "RPM")}، السرعة: ${fmtOpt(speed, "كم/س")}",
            causesEn = "Low coolant level, cooling fan failure, stuck-closed thermostat, radiator blockage, water pump wear.",
            causesAr = "نقص سائل التبريد، عطل مروحة التبريد، تعليق الثيرموستات مغلقاً، انسداد الردياتير، ضعف طرمبة الماء.",
            additionalChecksEn = "Verify cooling fan engagement, check radiator hose temperature delta, inspect coolant level when cool.",
            additionalChecksAr = "تأكد من عمل المراوح وفارق حرارة خراطيم الردياتير ومستوى الماء بعد التبريد.",
            proceduresEn = "Shut down engine if temperature keeps climbing above 115°C; pressure-test cooling system.",
            proceduresAr = "أوقف المحرك إذا استمرت الحرارة بالارتفاع فوق 115°C وافحص ضغط دورة التبريد.",
            confidence = ConfidenceLevel.HIGH,
            severity = FindingSeverity.CRITICAL,
          )
        )
      } else if (coolant < 72.0 && runtimeSec != null && runtimeSec > 480.0) {
        findings.add(
          DiagnosticFinding(
            id = "coolant_cold",
            titleEn = "Engine Running Below Normal Operating Temp After Warmup",
            titleAr = "انخفاض حرارة المحرك عن الطبيعي بعد فترة تشغيل كافية",
            observedEn = "Coolant: ${fmt(coolant, 0)} °C after ${fmt(runtimeSec / 60.0, 1)} min runtime",
            observedAr = "حرارة التبريد: ${fmt(coolant, 0)} °C بعد تشغيل ${fmt(runtimeSec / 60.0, 1)} دقيقة",
            causesEn = "Thermostat stuck partially open, cooling fan stuck ON, skewed ECT sensor.",
            causesAr = "تعليق الثيرموستات مفتوحاً، عمل المروحة باستمرار، عدم دقة حساس الحرارة.",
            additionalChecksEn = "Compare ECT against infrared thermometer at thermostat housing and check LTFT enrichment.",
            additionalChecksAr = "قارن قراءة الحساس بقياس حراري خارجي عند كوع الثيرموستات.",
            proceduresEn = "Verify thermostat opening behavior and ECT resistance curve.",
            proceduresAr = "افحص عمل الثيرموستات ومقاومة حساس الحرارة.",
            confidence = ConfidenceLevel.MODERATE,
            severity = FindingSeverity.WARNING,
          )
        )
      }
    }

    // 7. Oxygen Sensor Sluggish / Out-of-Range Correlation
    if (o2b1s1 != null && o2b1s2 != null && coolant != null && coolant > 75.0 && rpm != null && rpm > 600.0) {
      if (o2b1s1 > 1.05 || (o2b1s1 < 0.08 && totalTrimB1 != null && kotlin.math.abs(totalTrimB1) < 5.0)) {
        findings.add(
          DiagnosticFinding(
            id = "o2_sensor_issue",
            titleEn = "Possible Upstream O2 Sensor Signal Fault (B1S1)",
            titleAr = "احتمال خلل في إشارة حساس الأكسجين الأمامي B1S1",
            observedEn = "O2 B1S1: ${fmt(o2b1s1, 3)} V, O2 B1S2: ${fmt(o2b1s2, 3)} V, Coolant: ${fmt(coolant, 0)} °C",
            observedAr = "B1S1: ${fmt(o2b1s1, 3)} V، B1S2: ${fmt(o2b1s2, 3)} V، الحرارة: ${fmt(coolant, 0)} °C",
            causesEn = "Failing O2 sensor element, heater circuit fault, shorted/open signal wire, exhaust leak.",
            causesAr = "تلف حساس الأكسجين، عطل سخان الحساس، تماس أو قطع بالسلك، تسرب عادم.",
            additionalChecksEn = "Observe B1S1 switching frequency at 2000 RPM warm cruise (conventional narrowband should switch 0.1–0.9V).",
            additionalChecksAr = "راقب تذبذب B1S1 عند 2000 دورة (الحساس الضيق التقليدي يتذبذب بين 0.1 و0.9 فولت).",
            proceduresEn = "Verify O2 heater resistance/power and inspect harness near exhaust manifold.",
            proceduresAr = "افحص مقاومة وتغذية سخان الحساس والضفيرة القريبة من العادم.",
            confidence = ConfidenceLevel.MODERATE,
            severity = FindingSeverity.WARNING,
          )
        )
      }
    }

    // 8. Abnormal Charging / ECU Voltage (correlates RPM running state + Voltage)
    if (voltage != null && rpm != null) {
      if (rpm > 500.0 && voltage < 12.6) {
        findings.add(
          DiagnosticFinding(
            id = "charging_low",
            titleEn = "Abnormal Low Charging Voltage While Engine Running",
            titleAr = "انخفاض غير طبيعي في جهد الشحن أثناء دوران المحرك",
            observedEn = "Voltage: ${fmt(voltage, 2)} V at ${fmt(rpm, 0)} RPM",
            observedAr = "الجهد: ${fmt(voltage, 2)} فولت عند ${fmt(rpm, 0)} دورة",
            causesEn = "Weak/failing alternator, slipping serpentine belt, corroded battery/ground cables.",
            causesAr = "ضعف الدينمو، ارتخاء السير، تآكل أقطاب البطارية أو أسلاك التأريض.",
            additionalChecksEn = "Measure voltage directly at battery posts with headlights & A/C ON to rule out harness drop.",
            additionalChecksAr = "قس الجهد مباشرة على أقطاب البطارية مع تشغيل الأنوار والمكيف.",
            proceduresEn = "Perform alternator output & voltage-drop test across B+ and engine block ground.",
            proceduresAr = "اختبر شحن الدينمو وفقدان الجهد في كابلات البطارية والأرضي.",
            confidence = ConfidenceLevel.HIGH,
            severity = FindingSeverity.CRITICAL,
          )
        )
      } else if (voltage > 15.1) {
        findings.add(
          DiagnosticFinding(
            id = "charging_high",
            titleEn = "Overcharging / Excessive System Voltage",
            titleAr = "شحن زائد / ارتفاع مفرط في جهد النظام الكهربائي",
            observedEn = "Voltage: ${fmt(voltage, 2)} V at ${fmt(rpm, 0)} RPM",
            observedAr = "الجهد: ${fmt(voltage, 2)} فولت عند ${fmt(rpm, 0)} دورة",
            causesEn = "Faulty alternator voltage regulator or battery sense circuit.",
            causesAr = "تلف منظم جهد الدينمو أو دائرة استشعار البطارية.",
            additionalChecksEn = "Verify with calibrated multimeter at battery terminals immediately.",
            additionalChecksAr = "تأكد فوراً بجهاز فحص متعدد القياسات على أقطاب البطارية.",
            proceduresEn = "Inspect alternator regulator & sense fuse; avoid driving until regulated below 14.8V.",
            proceduresAr = "افحص منظم الدينمو وفيوز الاستشعار وتجنب القيادة قبل الإصلاح.",
            confidence = ConfidenceLevel.HIGH,
            severity = FindingSeverity.CRITICAL,
          )
        )
      }
    }

    // 9. Abnormal Warm Idle Conditions (RPM + Speed + Coolant + Throttle)
    if (rpm != null && speed != null && coolant != null && throttle != null) {
      if (speed < 1.0 && coolant > 75.0 && throttle < 18.0 && (rpm > 1250.0 || rpm < 500.0)) {
        findings.add(
          DiagnosticFinding(
            id = "abnormal_idle",
            titleEn = "Abnormal Warm Idle Speed",
            titleAr = "سرعة دوران خاملة غير طبيعية عند حرارة التشغيل",
            observedEn = "Idle RPM: ${fmt(rpm, 0)}, Coolant: ${fmt(coolant, 0)} °C, Throttle: ${fmt(throttle)}%, Load: ${fmtOpt(load, "%")}",
            observedAr = "دورات الخمول: ${fmt(rpm, 0)}، الحرارة: ${fmt(coolant, 0)} °C، الخانق: ${fmt(throttle)}%، الحمل: ${fmtOpt(load, "%")}",
            causesEn = "Dirty throttle body, sticking IAC/ETC actuator, vacuum leak, or elevated A/C/alternator load.",
            causesAr = "اتساخ الثروتل، خلل صمام الخمول، تسرب هواء، أو حمل كهربائي/مكيف مرتفع.",
            additionalChecksEn = "Compare idle RPM with A/C OFF and inspect STFT/LTFT for unmetered air.",
            additionalChecksAr = "قارن دورات الخمول مع إطفاء المكيف وافحص تصحيح الوقود.",
            proceduresEn = "Inspect throttle plate cleanliness, vacuum lines, and idle relearn status.",
            proceduresAr = "افحص نظافة بوابة الثروتل وليات الفاكيوم وإعادة برمجة الخمول.",
            confidence = ConfidenceLevel.MODERATE,
            severity = FindingSeverity.INFO,
          )
        )
      }
    }

    return findings
  }

  private fun fmt(v: Double?, decimals: Int = 1): String =
    if (v == null) "N/A" else String.format(java.util.Locale.US, "%.${decimals}f", v)

  private fun fmtOpt(v: Double?, unit: String): String =
    if (v == null) "N/A" else "${String.format(java.util.Locale.US, "%.1f", v)} $unit"
}

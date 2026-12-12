package com.example.obd.dtc

import com.example.obd.decoder.DtcCategory
import com.example.obd.decoder.DtcRecord
import com.example.obd.decoder.DtcSeverity

data class DtcDefinition(
  val code: String,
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

object DtcDatabase {

  private val catalog: Map<String, DtcDefinition> =
    listOf(
        DtcDefinition(
          code = "P0100",
          titleEn = "Mass or Volume Air Flow (MAF) Circuit Malfunction",
          titleAr = "عطل في دائرة حساس تدفق الهواء MAF",
          causesEn = "Dirty or contaminated MAF wire, open/shorted harness, loose intake duct, failed MAF sensor.",
          causesAr = "اتساخ حساس MAF، قطع أو تماس في الأسلاك، تسرب في خرطوم الهواء، تلف الحساس.",
          symptomsEn = "Hard starting, rough idle, hesitation, black smoke, elevated fuel consumption.",
          symptomsAr = "صعوبة التشغيل، اهتزاز بالسرعة الخاملة، تقطيع بالتسارع، زيادة استهلاك الوقود.",
          instructionsEn = "Compare live MAF g/s against engine displacement at idle and 2500 RPM; inspect 5V/12V supply and ground.",
          instructionsAr = "قارن قراءة MAF الحية عند الخمول و2500 دورة، وافحص جهد التغذية والأرضي والفيش.",
          repairChecksEn = "Clean MAF with dedicated MAF cleaner; repair cracked intake boot; verify harness continuity.",
          repairChecksAr = "تنظيف حساس MAF بمنظف مخصص، إصلاح أي تشقق بخرطوم الهواء، فحص الضفيرة.",
          severity = DtcSeverity.HIGH,
        ),
        DtcDefinition(
          code = "P0101",
          titleEn = "Mass or Volume Air Flow (MAF) Range/Performance",
          titleAr = "أداء أو نطاق حساس تدفق الهواء MAF غير طبيعي",
          causesEn = "Vacuum leak downstream of MAF, clogged air filter, contaminated MAF element, exhaust restriction.",
          causesAr = "تسرب هواء بعد الحساس، انسداد فلتر الهواء، اتساخ الحساس، انسداد في العادم.",
          symptomsEn = "Sluggish acceleration, fuel trim deviations (STFT/LTFT), Check Engine Light.",
          symptomsAr = "ضعف العزم، انحراف قيم تصحيح الوقود، إضاءة لمبة الأعطال.",
          instructionsEn = "Monitor MAF, MAP, and LTFT together at idle and under load; perform smoke leak test.",
          instructionsAr = "راقب MAF وMAP وLTFT معاً عند الخمول والحمل؛ نفذ اختبار دخان لكشف تسرب الهواء.",
          repairChecksEn = "Replace dirty air filter, seal vacuum leaks, clean or replace MAF if correlation fails.",
          repairChecksAr = "استبدال فلتر الهواء المتسخ، معالجة تسربات الفاكيوم، تنظيف أو استبدال الحساس.",
          severity = DtcSeverity.MODERATE,
        ),
        DtcDefinition(
          code = "P0106",
          titleEn = "Manifold Absolute Pressure (MAP) / Barometric Range/Performance",
          titleAr = "أداء حساس ضغط السحب MAP / الضغط الجوي غير منطقي",
          causesEn = "Faulty MAP sensor, blocked vacuum port, intake vacuum leak, EGR stuck open.",
          causesAr = "تلف حساس MAP، انسداد منفذ التفريغ، تسرب هواء بالسحب، تعليق صمام EGR مفتوحاً.",
          symptomsEn = "Rough idle, poor fuel economy, stalling on deceleration.",
          symptomsAr = "عدم استقرار الخمول، ارتفاع استهلاك الوقود، توقف المحرك عند التباطؤ.",
          instructionsEn = "Compare MAP vs Barometric Pressure with Key ON Engine OFF (should match within ~3 kPa).",
          instructionsAr = "قارن ضغط MAP مع الضغط الجوي عند فتح السويتش والمحرك متوقف (يجب أن يتطابقا تقريباً).",
          repairChecksEn = "Inspect MAP O-ring and vacuum line; verify 5V reference and signal voltage.",
          repairChecksAr = "فحص جلدة حساس MAP وخرطوم التفريغ، وفحص إشارة 5 فولت.",
          severity = DtcSeverity.MODERATE,
        ),
        DtcDefinition(
          code = "P0113",
          titleEn = "Intake Air Temperature (IAT) Sensor Circuit High",
          titleAr = "ارتفاع جهد دائرة حساس حرارة هواء السحب IAT",
          causesEn = "Unplugged IAT connector, broken signal/ground wire, faulty IAT thermistor.",
          causesAr = "فصل فيشة حساس IAT، قطع في السلك أو الأرضي، تلف الحساس.",
          symptomsEn = "Cold-start enrichment issues, reading stuck at -40°C.",
          symptomsAr = "قراءة ثابتة عند -40°C، صعوبة بالصباح، استهلاك وقود زائد.",
          instructionsEn = "Check live IAT reading against ambient temperature on cold engine.",
          instructionsAr = "قارن قراءة حرارة هواء السحب مع حرارة الجو قبل تشغيل المحرك.",
          repairChecksEn = "Reseat connector, test sensor resistance vs temperature chart.",
          repairChecksAr = "تثبيت الفيشة وفحص مقاومة الحساس وأسلاكه.",
          severity = DtcSeverity.LOW,
        ),
        DtcDefinition(
          code = "P0118",
          titleEn = "Engine Coolant Temperature (ECT) Sensor Circuit High",
          titleAr = "ارتفاع جهد دائرة حساس حرارة سائل التبريد ECT",
          causesEn = "Open circuit in ECT harness, disconnected plug, failed coolant temperature sensor.",
          causesAr = "قطع في دائرة حساس الحرارة، انفصال الفيشة، تلف حساس حرارة المحرك.",
          symptomsEn = "Cooling fans running continuously, rich running when warm, hard cold start.",
          symptomsAr = "عمل مراوح التبريد بشكل مستمر، خليط وقود غني، قراءة -40°C.",
          instructionsEn = "Check live coolant temp; verify 5V pull-up and sensor resistance.",
          instructionsAr = "افحص قراءة حرارة التبريد الحية وتأكد من سلامة التوصيل والمقاومة.",
          repairChecksEn = "Inspect connector for corrosion, replace ECT sensor if open circuit internally.",
          repairChecksAr = "فحص الفيشة من التآكل واستبدال حساس الحرارة عند تلفه.",
          severity = DtcSeverity.HIGH,
        ),
        DtcDefinition(
          code = "P0128",
          titleEn = "Coolant Thermostat (Coolant Temp Below Regulating Temp)",
          titleAr = "حرارة التبريد أقل من الحد التنظيمي (الثيرموستات)",
          causesEn = "Thermostat stuck open, weak cooling fan relay stuck ON, inaccurate ECT sensor.",
          causesAr = "تعليق الثيرموستات مفتوحاً، استمرار عمل المروحة، خطأ في قراءة حساس الحرارة.",
          symptomsEn = "Slow cabin heater warm-up, elevated fuel consumption, coolant stays below 75°C.",
          symptomsAr = "بطء سخونة المقصورة، بقاء حرارة المحرك منخفضة، زيادة صرف الوقود.",
          instructionsEn = "Observe coolant temperature warmup curve over 10 minutes of driving.",
          instructionsAr = "راقب ارتفاع حرارة التبريد خلال 10 دقائق من القيادة.",
          repairChecksEn = "Check upper/lower radiator hose temps during warmup; replace thermostat if stuck open.",
          repairChecksAr = "فحص حرارة خراطيم الردياتير أثناء الإحماء واستبدال الثيرموستات إذا لزم.",
          severity = DtcSeverity.MODERATE,
        ),
        DtcDefinition(
          code = "P0130",
          titleEn = "O2 Sensor Circuit Malfunction (Bank 1 Sensor 1)",
          titleAr = "عطل دائرة حساس الأكسجين الأمامي (Bank 1 Sensor 1)",
          causesEn = "Aged/contaminated upstream O2 sensor, exhaust leak near sensor, wiring/heater fault.",
          causesAr = "تلف أو اتساخ حساس الأكسجين الأمامي، تسرب عادم، قطع بالأسلاك أو السخان.",
          symptomsEn = "Fuel economy drop, unstable closed-loop trims, emissions failure.",
          symptomsAr = "ارتفاع صرف البنزين، عدم استقرار تصحيح الوقود، فشل فحص الانبعاثات.",
          instructionsEn = "Graph B1S1 voltage/current alongside STFT Bank 1 at steady 2000 RPM.",
          instructionsAr = "ارسم إشارة B1S1 مع STFT عند 2000 دورة ثابتة لمتابعة سرعة الاستجابة.",
          repairChecksEn = "Check exhaust manifold for leaks, verify heater fuse, replace sensor if sluggish.",
          repairChecksAr = "فحص تهريب العادم وفيوز السخان واستبدال الحساس إذا كان بطيء الاستجابة.",
          severity = DtcSeverity.MODERATE,
        ),
        DtcDefinition(
          code = "P0171",
          titleEn = "System Too Lean (Bank 1)",
          titleAr = "خليط الوقود فقير جداً (Bank 1)",
          causesEn = "Vacuum/intake air leak, weak fuel pump or clogged filter, dirty MAF, leaking exhaust before O2.",
          causesAr = "تسرب هواء فاكيوم، ضعف طرمبة البنزين أو انسداد الفلتر، اتساخ MAF، تنسيم عادم.",
          symptomsEn = "High positive STFT/LTFT (> +15%), lean stumble, misfires under load.",
          symptomsAr = "ارتفاع تصحيح الوقود الموجب، تقطيع عند التسارع، اهتزاز بالمحرك.",
          instructionsEn = "Compare fuel trims at idle vs 2500 RPM: trims dropping at higher RPM point strongly to vacuum leak.",
          instructionsAr = "قارن STFT/LTFT عند الخمول و2500 RPM؛ انخفاض القيم عند السرعة يشير لتسرب هواء.",
          repairChecksEn = "Smoke test intake & PCV hoses, test fuel rail pressure, clean MAF.",
          repairChecksAr = "اختبار دخان للسحب وليات التبخير، فحص ضغط الوقود، تنظيف MAF.",
          severity = DtcSeverity.HIGH,
        ),
        DtcDefinition(
          code = "P0172",
          titleEn = "System Too Rich (Bank 1)",
          titleAr = "خليط الوقود غني جداً (Bank 1)",
          causesEn = "Leaking fuel injector, high fuel pressure, stuck-open EVAP purge valve, skewed MAF/ECT.",
          causesAr = "تسييل بخاخ وقود، ارتفاع ضغط الوقود، تعليق صمام EVAP، قراءة خاطئة من MAF أو ECT.",
          symptomsEn = "Strong fuel smell, black exhaust smoke, negative STFT/LTFT (< -15%).",
          symptomsAr = "رائحة بنزين، دخان أسود، قيم تصحيح وقود سالبة بشدة.",
          instructionsEn = "Check LTFT, O2 B1S1, fuel pressure, and EVAP purge % at idle.",
          instructionsAr = "افحص LTFT وحساس الأكسجين وضغط الوقود ونسبة صمام EVAP.",
          repairChecksEn = "Test fuel pressure regulator, pinch/test EVAP purge solenoid, inspect injectors.",
          repairChecksAr = "فحص منظم ضغط الوقود وصمام التبخير EVAP واختبار البخاخات.",
          severity = DtcSeverity.HIGH,
        ),
        DtcDefinition(
          code = "P0174",
          titleEn = "System Too Lean (Bank 2)",
          titleAr = "خليط الوقود فقير جداً (Bank 2)",
          causesEn = "Shared intake vacuum leak, PCV valve leak, low fuel pressure, MAF under-reporting.",
          causesAr = "تسرب هواء بالسحب، صمام PCV تالف، ضعف ضغط الوقود، خطأ قراءة MAF.",
          symptomsEn = "High positive STFT/LTFT on Bank 2, rough idle.",
          symptomsAr = "ارتفاع تصحيح الوقود الموجب في الضفة 2، خشونة بالخمول.",
          instructionsEn = "Check if P0171 is also present (common leak/fuel/MAF) or Bank 2 isolated (intake gasket/injector).",
          instructionsAr = "تحقق من وجود P0171 معه لتحديد ما إذا كان العطل مشتركاً أم خاصاً بالضفة 2.",
          repairChecksEn = "Perform intake smoke test and verify fuel pressure under load.",
          repairChecksAr = "اختبار دخان للسحب وفحص ضغط الوقود تحت الحمل.",
          severity = DtcSeverity.HIGH,
        ),
        DtcDefinition(
          code = "P0300",
          titleEn = "Random / Multiple Cylinder Misfire Detected",
          titleAr = "تقطيع / إشعال خاطئ عشوائي في عدة أسطوانات",
          causesEn = "Worn spark plugs, weak ignition coils, vacuum leak, low fuel pressure, compression issue.",
          causesAr = "تآكل البواجي، ضعف الكويلات، تسرب هواء، ضعف ضغط الوقود، ضعف ضغط الأسطوانات.",
          symptomsEn = "Engine shaking, flashing MIL (catalyst damage risk), loss of power.",
          symptomsAr = "رجفة قوية بالمحرك، وميض لمبة الأعطال، فقدان العزم.",
          instructionsEn = "Check fuel trims, fuel pressure, Mode 06 misfire counts, and freeze frame conditions.",
          instructionsAr = "راجع قيم تصحيح الوقود وبيانات الإطار المجمد واختبارات Mode 06.",
          repairChecksEn = "Inspect spark plugs, coil boots, fuel pressure, and intake vacuum integrity.",
          repairChecksAr = "فحص البواجي والكويلات وضغط الوقود ومنع تسرب الهواء.",
          severity = DtcSeverity.CRITICAL,
        ),
        DtcDefinition(
          code = "P0301",
          titleEn = "Cylinder 1 Misfire Detected",
          titleAr = "إشعال خاطئ في الأسطوانة رقم 1",
          causesEn = "Fouled spark plug #1, failing coil #1, clogged injector #1, low cylinder 1 compression.",
          causesAr = "تلف بوجي 1، ضعف كويل 1، انسداد بخاخ 1، ضعف ضغط الأسطوانة 1.",
          symptomsEn = "Rough idle, vibration, flashing MIL under acceleration.",
          symptomsAr = "رجفة بالمحرك واهتزاز، وميض لمبة الأعطال عند التسارع.",
          instructionsEn = "Swap coil #1 to another cylinder to see if misfire code moves.",
          instructionsAr = "بدل كويل الأسطوانة 1 مع أسطوانة أخرى وتابع انتقال العطل.",
          repairChecksEn = "Inspect spark plug #1 gap/insulator, test injector #1 pulse, check compression.",
          repairChecksAr = "فحص البوجي والكويل ونبضة البخاخ وضغط الأسطوانة 1.",
          severity = DtcSeverity.HIGH,
        ),
        DtcDefinition(
          code = "P0302",
          titleEn = "Cylinder 2 Misfire Detected",
          titleAr = "إشعال خاطئ في الأسطوانة رقم 2",
          causesEn = "Spark plug #2, ignition coil #2, fuel injector #2, mechanical compression fault.",
          causesAr = "بوجي 2، كويل 2، بخاخ 2، أو ضعف ضغط الأسطوانة 2.",
          symptomsEn = "Rough idle, hesitation, reduced engine power.",
          symptomsAr = "اهتزاز بالمحرك وضعف في الاستجابة.",
          instructionsEn = "Swap coil #2 with adjacent cylinder and re-scan after drive cycle.",
          instructionsAr = "بدل كويل 2 مع أسطوانة مجاورة وأعد الفحص.",
          repairChecksEn = "Check ignition secondary, injector resistance, and wiring.",
          repairChecksAr = "فحص البوجي والكويل والبخاخ والأسلاك.",
          severity = DtcSeverity.HIGH,
        ),
        DtcDefinition(
          code = "P0303",
          titleEn = "Cylinder 3 Misfire Detected",
          titleAr = "إشعال خاطئ في الأسطوانة رقم 3",
          causesEn = "Spark plug #3, ignition coil #3, injector #3, low compression.",
          causesAr = "بوجي 3، كويل 3، بخاخ 3، أو ضعف الضغط.",
          symptomsEn = "Engine vibration and loss of power.",
          symptomsAr = "اهتزاز المحرك وضعف العزم.",
          instructionsEn = "Swap ignition coil #3 to isolate ignition vs fuel/mechanical issue.",
          instructionsAr = "بدل كويل 3 مع أسطوانة أخرى لتحديد سبب التقطيع.",
          repairChecksEn = "Inspect plug, coil, injector, and compression on cylinder 3.",
          repairChecksAr = "فحص البوجي والكويل والبخاخ وضغط الأسطوانة 3.",
          severity = DtcSeverity.HIGH,
        ),
        DtcDefinition(
          code = "P0304",
          titleEn = "Cylinder 4 Misfire Detected",
          titleAr = "إشعال خاطئ في الأسطوانة رقم 4",
          causesEn = "Spark plug #4, ignition coil #4, injector #4, low compression.",
          causesAr = "بوجي 4، كويل 4، بخاخ 4، أو ضعف الضغط.",
          symptomsEn = "Rough running, misfire vibration.",
          symptomsAr = "خشونة دوران المحرك واهتزاز.",
          instructionsEn = "Swap coil #4 and verify Mode 06 cylinder misfire counter.",
          instructionsAr = "بدل كويل 4 وتحقق من عداد التقطيع.",
          repairChecksEn = "Inspect plug #4, coil #4, injector #4, and cylinder compression.",
          repairChecksAr = "فحص البوجي والكويل والبخاخ وضغط الأسطوانة 4.",
          severity = DtcSeverity.HIGH,
        ),
        DtcDefinition(
          code = "P0401",
          titleEn = "Exhaust Gas Recirculation (EGR) Flow Insufficient",
          titleAr = "ضعف تدفق نظام إعادة تدوير غاز العادم EGR",
          causesEn = "Carbon-clogged EGR passages, stuck EGR valve, faulty DPFE/MAP feedback.",
          causesAr = "انسداد مجاري EGR بالكربون، تعليق صمام EGR، خلل حساس الضغط.",
          symptomsEn = "Engine pinging/knock under load, elevated combustion temperature.",
          symptomsAr = "صوت طرقعة بالمحرك تحت الحمل وارتفاع حرارة الاحتراق.",
          instructionsEn = "Compare Commanded EGR % vs EGR Error % and MAP response during deceleration.",
          instructionsAr = "راقب Commanded EGR وEGR Error وتغير ضغط MAP.",
          repairChecksEn = "Clean EGR valve and manifold passages, test EGR actuator.",
          repairChecksAr = "تنظيف صمام ومجاري EGR واختبار المشغل.",
          severity = DtcSeverity.MODERATE,
        ),
        DtcDefinition(
          code = "P0420",
          titleEn = "Catalyst System Efficiency Below Threshold (Bank 1)",
          titleAr = "انخفاض كفاءة دبة التلوث / المحول الحفاز (Bank 1)",
          causesEn = "Degraded catalytic converter, exhaust leak before/after converter, faulty downstream O2 sensor.",
          causesAr = "ضعف دبة التلوث، تسرب في العادم، تلف حساس الأكسجين الخلفي B1S2.",
          symptomsEn = "Check Engine Light; downstream O2 B1S2 mirrors upstream B1S1 oscillation.",
          symptomsAr = "إضاءة لمبة الأعطال وتطابق موجة الحساس الخلفي مع الأمامي.",
          instructionsEn = "Graph B1S1 vs B1S2 at steady warm cruise; healthy catalyst keeps B1S2 relatively steady (~0.6–0.7V).",
          instructionsAr = "قارن رسم B1S1 وB1S2 عند حرارة تشغيل مستقرة؛ الدبة السليمة تجعل B1S2 مستقراً.",
          repairChecksEn = "Fix any misfires/fuel trim faults and exhaust leaks before condemning the catalyst.",
          repairChecksAr = "عالج التقطيع وتسرب العادم أولاً قبل استبدال دبة التلوث.",
          severity = DtcSeverity.MODERATE,
        ),
        DtcDefinition(
          code = "P0442",
          titleEn = "Evaporative Emission Control System Leak Detected (Small Leak)",
          titleAr = "تسرب صغير في نظام تبخير الوقود EVAP",
          causesEn = "Loose/worn fuel cap seal, cracked EVAP hose, weeping purge/vent valve.",
          causesAr = "غطاء خزان الوقود غير محكم، تشقق خرطوم EVAP، تسرب صمام التبخير.",
          symptomsEn = "MIL illuminated, occasional fuel vapor odor.",
          symptomsAr = "إضاءة لمبة الأعطال ورائحة بخار وقود أحياناً.",
          instructionsEn = "Check EVAP purge % and tank vapor pressure sensor stability.",
          instructionsAr = "افحص ضغط بخار الخزان ونسبة صمام EVAP.",
          repairChecksEn = "Inspect/replace fuel filler cap seal; smoke-test EVAP lines.",
          repairChecksAr = "فحص غطاء التانكي واختبار دخان لأنابيب EVAP.",
          severity = DtcSeverity.LOW,
        ),
        DtcDefinition(
          code = "P0505",
          titleEn = "Idle Air Control System Malfunction",
          titleAr = "عطل في نظام التحكم بالسرعة الخاملة (Idle)",
          causesEn = "Carbon buildup in throttle body, faulty IAC valve, vacuum leak, throttle calibration lost.",
          causesAr = "تراكم الكربون في الثروتل، عطل صمام الخمول، تسرب هواء، حاجة لبرمجة البوابة.",
          symptomsEn = "High, surging, or stalling idle RPM.",
          symptomsAr = "ارتفاع أو تذبذب RPM عند التوقف أو انطفاء المحرك.",
          instructionsEn = "Monitor RPM, throttle %, and engine load at hot idle with accessories OFF.",
          instructionsAr = "راقب RPM وفتحة الثروتل والحمل عند الخمول والمحرك ساخن.",
          repairChecksEn = "Clean throttle body bore, check vacuum hoses, verify IAC operation.",
          repairChecksAr = "تنظيف الثروتل وفحص ليات الفاكيوم وصمام الخمول.",
          severity = DtcSeverity.MODERATE,
        ),
        DtcDefinition(
          code = "P0562",
          titleEn = "System Voltage Low",
          titleAr = "انخفاض جهد النظام الكهربائي",
          causesEn = "Failing alternator, weak battery, corroded battery terminals, slipping drive belt.",
          causesAr = "ضعف الدينمو، تلف البطارية، تآكل الأقطاب، ارتخاء سير الدينمو.",
          symptomsEn = "Dim lights, erratic sensor readings, slow cranking, module resets.",
          symptomsAr = "ضعف الإضاءة، قراءات غير مستقرة، بطء التشغيل.",
          instructionsEn = "Monitor ECU voltage (PID 0142) and adapter ATRV at idle and 2000 RPM with loads ON.",
          instructionsAr = "راقب جهد ECU وجهد البطارية عند الخمول وعند 2000 دورة مع تشغيل الأحمال.",
          repairChecksEn = "Load-test battery, test alternator ripple & charging output (typically 13.5–14.6V).",
          repairChecksAr = "فحص البطارية وأداء الدينمو وتنظيف أقطاب البطارية.",
          severity = DtcSeverity.HIGH,
        ),
        DtcDefinition(
          code = "P0563",
          titleEn = "System Voltage High",
          titleAr = "ارتفاع جهد النظام الكهربائي",
          causesEn = "Failed alternator voltage regulator, loose sense wire, damaged battery.",
          causesAr = "تلف منظم جهد الدينمو (الكتاوت)، خلل في سلك الاستشعار.",
          symptomsEn = "Overcharging (>15V), battery boiling/odor, ECU protection faults.",
          symptomsAr = "شحن زائد فوق 15 فولت، سخونة البطارية، أخطاء بالوحدات.",
          instructionsEn = "Check live ECU voltage immediately; avoid prolonged driving if >15.2V.",
          instructionsAr = "افحص الجهد الحي فوراً وتجنب القيادة إذا تجاوز 15.2 فولت.",
          repairChecksEn = "Test alternator regulator and battery sense circuit.",
          repairChecksAr = "فحص منظم الدينمو ودائرة الشحن.",
          severity = DtcSeverity.CRITICAL,
        ),
        DtcDefinition(
          code = "P0700",
          titleEn = "Transmission Control System (MIL Request)",
          titleAr = "طلب إضاءة لمبة الأعطال من وحدة القير (TCM)",
          causesEn = "Transmission control module stored a fault (solenoid, speed sensor, fluid temp/pressure).",
          causesAr = "وجود عطل مخزن في كمبيوتر القير (حساس سرعة، صمام، حرارة زيت القير).",
          symptomsEn = "MIL ON, limp mode or harsh shifting.",
          symptomsAr = "إضاءة لمبة الأعطال، دخول القير بوضع الطوارئ أو نتعة بالتبديل.",
          instructionsEn = "P0700 is an informational gateway code from TCM; enhanced OEM TCM scan is required for specific transmission codes.",
          instructionsAr = "P0700 رمز تنبيه من كمبيوتر القير؛ يتطلب قراءة كمبيوتر القير ببروتوكول الشركة المصنعة.",
          repairChecksEn = "Check transmission fluid level/condition and wiring harness to TCM.",
          repairChecksAr = "فحص مستوى وحالة زيت القير وضفيرة القير.",
          severity = DtcSeverity.HIGH,
        ),
        DtcDefinition(
          code = "U0100",
          titleEn = "Lost Communication With ECM/PCM 'A'",
          titleAr = "فقدان الاتصال بوحدة التحكم بالمحرك ECM/PCM",
          causesEn = "CAN bus wiring open/short, blown ECM fuse/relay, low battery voltage, corroded connector.",
          causesAr = "قطع أو تماس في شبكة CAN، تلف فيوز أو ريلاي ECM، ضعف شديد بالبطارية.",
          symptomsEn = "No start, gauges drop, multiple communication codes.",
          symptomsAr = "عدم دوران المحرك أو توقف العدادات وظهور عدة أعطال اتصال.",
          instructionsEn = "Inspect CAN-H/CAN-L termination (~60 ohms key OFF, battery disconnected) and ECM power feeds.",
          instructionsAr = "فحص مقاومة شبكة CAN (~60 أوم) وتغذية الكهرباء والأرضي للكمبيوتر.",
          repairChecksEn = "Verify battery voltage, ECM fuses/relays, and CAN twisted pair continuity.",
          repairChecksAr = "فحص الفيوزات والريليهات وأسلاك شبكة CAN.",
          severity = DtcSeverity.CRITICAL,
        ),
        DtcDefinition(
          code = "C0035",
          titleEn = "Left Front Wheel Speed Sensor Circuit (Generic Chassis)",
          titleAr = "دائرة حساس سرعة العجلة الأمامية اليسرى",
          causesEn = "Damaged wheel speed sensor wire, dirty tone ring, failed sensor.",
          causesAr = "قطع سلك حساس السرعة، اتساخ ترس القراءة، تلف الحساس.",
          symptomsEn = "ABS / traction light if reported by supported gateway.",
          symptomsAr = "إضاءة لمبة ABS أو مانع الانزلاق عند دعم البروتوكول.",
          instructionsEn = "Inspect wheel hub harness and air gap; note standard OBD-II covers powertrain unless gateway exposes C-codes.",
          instructionsAr = "فحص سلك حساس العجلة والترس المغناطيسي.",
          repairChecksEn = "Clean sensor tip and inspect wiring near suspension strut.",
          repairChecksAr = "تنظيف الحساس وفحص السلك قرب المساعد.",
          severity = DtcSeverity.MODERATE,
        ),
        DtcDefinition(
          code = "B0001",
          titleEn = "Driver Frontal Stage 1 Deployment Control (Generic Body)",
          titleAr = "دائرة الوسادة الهوائية للسائق (المرحلة 1)",
          causesEn = "Clock spring open circuit, connector fault, SRS module issue.",
          causesAr = "تلف شريط الدركسون، مشكلة في الفيشة.",
          symptomsEn = "Airbag warning indicator.",
          symptomsAr = "إضاءة لمبة الوسائد الهوائية.",
          instructionsEn = "Follow strict OEM SRS safety precautions before inspecting any airbag wiring.",
          instructionsAr = "اتبع إجراءات السلامة الصارمة بفصل البطارية والانتظار قبل فحص دوائر الوسائد.",
          repairChecksEn = "Requires dedicated SRS-capable diagnostic equipment for full verification.",
          repairChecksAr = "يتطلب جهاز فحص مخصص لوحدة SRS للتحقق الكامل.",
          severity = DtcSeverity.HIGH,
        ),
      )
      .associateBy { it.code }

  fun lookup(code: String, category: DtcCategory): DtcRecord {
    val clean = code.trim().uppercase()
    val exact = catalog[clean]
    if (exact != null) {
      return DtcRecord(
        code = clean,
        category = category,
        titleEn = exact.titleEn,
        titleAr = exact.titleAr,
        causesEn = exact.causesEn,
        causesAr = exact.causesAr,
        symptomsEn = exact.symptomsEn,
        symptomsAr = exact.symptomsAr,
        instructionsEn = exact.instructionsEn,
        instructionsAr = exact.instructionsAr,
        repairChecksEn = exact.repairChecksEn,
        repairChecksAr = exact.repairChecksAr,
        severity = exact.severity,
      )
    }
    return buildGenericRecord(clean, category)
  }

  private fun buildGenericRecord(code: String, category: DtcCategory): DtcRecord {
    val systemChar = code.getOrNull(0) ?: 'P'
    val originChar = code.getOrNull(1) ?: '0'
    val subsystemChar = code.getOrNull(2) ?: '0'

    val (domainEn, domainAr) =
      when (systemChar) {
        'P' -> "Powertrain (Engine / Emissions)" to "مجموعة الحركة والمحرك"
        'C' -> "Chassis" to "الشاصي والتوجيه"
        'B' -> "Body" to "هيكل المركبة والراحة"
        'U' -> "Network / CAN Communication" to "شبكة الاتصال CAN"
        else -> "Diagnostic System" to "نظام التشخيص"
      }

    val (originEn, originAr) =
      when (originChar) {
        '0', '2' -> "SAE Standard Code" to "رمز قياسي SAE"
        '1', '3' -> "Manufacturer-Specific / Reserved Code" to "رمز خاص بالشركة المصنعة"
        else -> "OBD-II Code" to "رمز OBD-II"
      }

    val (subEn, subAr) =
      if (systemChar == 'P') {
        when (subsystemChar) {
          '0', '1', '2' -> "Fuel and Air Metering" to "قياس الوقود والهواء"
          '3' -> "Ignition System or Misfire" to "نظام الإشعال أو التقطيع"
          '4' -> "Auxiliary Emission Controls" to "أنظمة التحكم بالانبعاثات"
          '5' -> "Vehicle Speed, Idle Control & Aux Inputs" to "السرعة والخمول والجهد"
          '6' -> "Computer & Auxiliary Outputs" to "وحدة التحكم والمخرجات"
          '7', '8', '9' -> "Transmission" to "ناقل الحركة (القير)"
          else -> "Hybrid / Propulsion" to "نظام الدفع الهجين"
        }
      } else {
        domainEn to domainAr
      }

    return DtcRecord(
      code = code,
      category = category,
      titleEn = "$originEn — $subEn ($code)",
      titleAr = "$originAr — $subAr ($code)",
      causesEn = "Circuit fault, sensor drift, connector corrosion, or mechanical fault in $subEn.",
      causesAr = "خلل في الدائرة الكهربائية أو الحساس أو الفيش أو عطل ميكانيكي ضمن $subAr.",
      symptomsEn = "MIL illumination, possible drivability change, or stored freeze-frame trigger.",
      symptomsAr = "إضاءة لمبة الأعطال أو تغير في الأداء وتسجيل إطار مجمد.",
      instructionsEn = "Review Freeze Frame snapshot and live PIDs related to $subEn; consult OEM service manual for $code.",
      instructionsAr = "راجع الإطار المجمد والقراءات الحية المرتبطة بـ $subAr وارجع لدليل الصيانة للرمز $code.",
      repairChecksEn = "Inspect wiring harness, connectors, power/ground, and sensor plausibility before component replacement.",
      repairChecksAr = "افحص الضفيرة والفيش والتغذية الكهربائية ومنطقية قراءات الحساس قبل استبدال أي قطعة.",
      severity = if (originChar == '0') DtcSeverity.MODERATE else DtcSeverity.HIGH,
    )
  }
}

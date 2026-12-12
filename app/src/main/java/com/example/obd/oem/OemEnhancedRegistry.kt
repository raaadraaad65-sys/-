package com.example.obd.oem

/**
 * Extensible OEM enhanced diagnostic registry architecture.
 * Standard OBD-II (SAE J1979 Modes 01–0A) is always active.
 * Future verified manufacturer plugins (Kia, Hyundai, Toyota, Nissan, Ford, Chevrolet)
 * can register verified module headers and DIDs without inventing unverified commands.
 */
enum class SupportedOemBrand(val displayEn: String, val displayAr: String) {
  STANDARD_OBD2("Standard OBD-II (Generic)", "OBD-II القياسي العام"),
  KIA("Kia (Extensible Slot)", "كيا (مهيأ للتوسعة)"),
  HYUNDAI("Hyundai (Extensible Slot)", "هيونداي (مهيأ للتوسعة)"),
  TOYOTA("Toyota (Extensible Slot)", "تويوتا (مهيأ للتوسعة)"),
  NISSAN("Nissan (Extensible Slot)", "نيسان (مهيأ للتوسعة)"),
  FORD("Ford (Extensible Slot)", "فورد (مهيأ للتوسعة)"),
  CHEVROLET("Chevrolet (Extensible Slot)", "شيفروليه (مهيأ للتوسعة)"),
}

interface OemDiagnosticModuleProvider {
  val brand: SupportedOemBrand
  val isVerifiedProtocolImplemented: Boolean
  val supportedCapabilitiesDescriptionEn: String
  val supportedCapabilitiesDescriptionAr: String
}

object OemEnhancedRegistry {
  val registeredProviders: List<OemDiagnosticModuleProvider> =
    listOf(
      object : OemDiagnosticModuleProvider {
        override val brand = SupportedOemBrand.STANDARD_OBD2
        override val isVerifiedProtocolImplemented = true
        override val supportedCapabilitiesDescriptionEn =
          "Full SAE J1979 / ISO 15031 Modes 01, 02, 03, 04, 06, 07, 09, 0A."
        override val supportedCapabilitiesDescriptionAr =
          "دعم كامل للأوضاع القياسية 01، 02، 03، 04، 06، 07، 09، 0A."
      },
      placeholderSlot(SupportedOemBrand.KIA),
      placeholderSlot(SupportedOemBrand.HYUNDAI),
      placeholderSlot(SupportedOemBrand.TOYOTA),
      placeholderSlot(SupportedOemBrand.NISSAN),
      placeholderSlot(SupportedOemBrand.FORD),
      placeholderSlot(SupportedOemBrand.CHEVROLET),
    )

  private fun placeholderSlot(brand: SupportedOemBrand) =
    object : OemDiagnosticModuleProvider {
      override val brand = brand
      override val isVerifiedProtocolImplemented = false
      override val supportedCapabilitiesDescriptionEn =
        "Architecture slot ready. Only verified OEM commands are permitted; unverified ABS/SRS/TCM commands are intentionally disabled."
      override val supportedCapabilitiesDescriptionAr =
        "منفذ توسعة مهيأ. يُسمح فقط بالأوامر الموثقة؛ لا يتم إرسال أوامر غير موثوقة للـ ABS أو الوسائد الهوائية."
    }
}

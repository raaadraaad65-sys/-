# AUTO DOCTOR PRO — Native Android Offline OBD-II Scanner

**AUTO DOCTOR PRO** is a 100% offline native Kotlin + Jetpack Compose automotive diagnostic application engineered for real **ELM327 Wi-Fi OBD-II adapters**.

## Key Architecture
- **100% Offline & Read-Only Safety**: Zero Firebase, zero cloud databases, zero accounts, zero experimental ECU coding or immobilizer commands.
- **ELM327 Wi-Fi TCP Engine** (`obd/elm327/`):
  - Explicit `ConnectivityManager` Wi-Fi `Network.bindSocket()` binding so TCP communication works even when the adapter hotspot reports *No Internet*.
  - Configurable IP (`192.168.0.10`, `192.168.1.10`), TCP Port (`35000`, `23`, `30000`), timeout, polling speed, and auto-reconnect.
  - Full initialization (`ATZ`, `ATE0`, `ATL0`, `ATS0`, `ATH0`, `ATSP0`, `ATAT1`), protocol detection (`ISO 15765-4 CAN`, `ISO 9141-2`, `ISO 14230-4 KWP2000`, `SAE J1850 PWM/VPW`), and live TX/RX log terminal.
- **SAE J1979 OBD-II Diagnostic Engine** (`obd/decoder/`, `obd/dtc/`):
  - Supported PID bitmask discovery (`0100`–`01A0`), multi-ECU & ISO-TP multi-frame decoding, and strict `N/A` handling for unsupported or missing PIDs.
  - Supports Modes `01` (Live Data), `02` (Freeze Frame), `03` (Stored DTC), `04` (Clear DTC with safety verification), `06` (On-board Monitor Tests), `07` (Pending DTC), `09` (VIN, Cal ID, CVN, ECU Name), and `0A` (Permanent DTC).
  - Bundled offline bilingual (English LTR & Arabic RTL) DTC catalog with SAE J2012 subsystem fallback.
- **Fuel Consumption & Engine Health** (`domain/fuel/`, `domain/analysis/`):
  - Stationary idle & driving fuel tests prioritizing PID `015E`, then MAF/AFR/Density/Lambda estimation, with explicit `UNAVAILABLE` handling (never displays `Infinity` at zero speed).
  - Multi-sensor rule-based engine health analyzer requiring corroborating readings.
- **Local Persistence & Reports** (`data/db/`, `domain/reports/`):
  - Room SQLite database for vehicle profiles, diagnostic sessions, fuel tests, and live recordings.
  - Offline PDF (`PdfDocument` + PDF 1.4 fallback), CSV exports, and SAF JSON backup/restore.
- **Isolated Demo Mode** (`obd/demo/`):
  - Clearly labeled `DEMO DATA MODE` simulator isolated from live vehicle records.

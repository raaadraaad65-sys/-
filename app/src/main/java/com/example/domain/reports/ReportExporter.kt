package com.example.domain.reports

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.db.DiagnosticSessionEntity
import com.example.data.db.FuelTestEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray

data class GeneratedReportFile(
  val file: File,
  val mimeType: String,
  val title: String,
)

object ReportExporter {

  private fun reportsDir(context: Context): File {
    val dir = File(context.filesDir, "reports")
    if (!dir.exists()) dir.mkdirs()
    return dir
  }

  fun generateDiagnosticPdf(
    context: Context,
    session: DiagnosticSessionEntity?,
    fuelTests: List<FuelTestEntity>,
    liveSnapshot: Map<String, Double>,
  ): GeneratedReportFile {
    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val outFile = File(reportsDir(context), "AutoDoctor_Report_$timestamp.pdf")

    val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
    val lines = mutableListOf<Pair<String, Int>>() // text to style (0=header, 1=sub, 2=body, 3=muted)
    lines.add("AUTO DOCTOR PRO - DIAGNOSTIC REPORT" to 0)
    lines.add("Generated Offline: $dateStr" to 3)

    if (session != null) {
      lines.add("VEHICLE & ECU IDENTIFICATION" to 1)
      lines.add("Vehicle: ${session.vehicleLabel.ifBlank { "Unspecified" }}" to 2)
      lines.add("VIN: ${session.vin.ifBlank { "N/A" }}" to 2)
      lines.add("OBD-II Protocol: ${session.protocol.ifBlank { "N/A" }}" to 2)
      lines.add(
        "MIL (Check Engine): ${when (session.milOn) { true -> "ON"; false -> "OFF"; null -> "UNKNOWN" }}" to 2
      )

      lines.add("FAULT CODES SUMMARY" to 1)
      lines.add("Stored (Mode 03): ${parseCodesList(session.storedCodesJson).ifEmpty { listOf("None") }.joinToString(", ")}" to 2)
      lines.add("Pending (Mode 07): ${parseCodesList(session.pendingCodesJson).ifEmpty { listOf("None") }.joinToString(", ")}" to 2)
      lines.add("Permanent (Mode 0A): ${parseCodesList(session.permanentCodesJson).ifEmpty { listOf("None") }.joinToString(", ")}" to 2)

      if (session.notes.isNotBlank()) {
        lines.add("TECHNICIAN NOTES" to 1)
        lines.add(session.notes to 2)
      }

      val analysisItems = parseCodesList(session.analysisSummaryJson)
      if (analysisItems.isNotEmpty()) {
        lines.add("ENGINE HEALTH ANALYSIS FINDINGS" to 1)
        analysisItems.forEach { lines.add("- $it" to 2) }
      }
    } else {
      lines.add("No saved diagnostic session selected; reporting live & fuel summary." to 2)
    }

    if (liveSnapshot.isNotEmpty()) {
      lines.add("KEY TELEMETRY SNAPSHOT" to 1)
      liveSnapshot.entries.take(18).forEach { (pid, value) ->
        lines.add("$pid : ${String.format(Locale.US, "%.2f", value)}" to 2)
      }
    }

    if (fuelTests.isNotEmpty()) {
      lines.add("RECENT FUEL CONSUMPTION TESTS" to 1)
      fuelTests.take(5).forEach { f ->
        val l100 = f.avgLitersPer100Km?.let { String.format(Locale.US, "%.2f L/100km", it) } ?: "N/A"
        lines.add(
          "${f.testMode} [${f.fuelType}/${f.calculationSource}] - ${String.format(Locale.US, "%.2f L/h", f.avgLitersPerHour)} | $l100 | Total: ${String.format(Locale.US, "%.3f L", f.totalFuelLiters)}" to 2
        )
      }
    }

    val renderedWithAndroidPdf =
      runCatching {
          val pdf = PdfDocument()
          val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
          var page = pdf.startPage(pageInfo)
          var canvas: Canvas = page.canvas

          val headerPaint =
            Paint().apply {
              color = Color.rgb(0, 110, 145)
              textSize = 18f
              isFakeBoldText = true
            }
          val subHeaderPaint =
            Paint().apply {
              color = Color.rgb(30, 40, 55)
              textSize = 13f
              isFakeBoldText = true
            }
          val bodyPaint =
            Paint().apply {
              color = Color.rgb(45, 55, 70)
              textSize = 10.5f
            }
          val mutedPaint =
            Paint().apply {
              color = Color.rgb(110, 120, 135)
              textSize = 9.5f
            }

          var y = 48f
          for ((rawLine, style) in lines) {
            val paint =
              when (style) {
                0 -> headerPaint
                1 -> subHeaderPaint
                3 -> mutedPaint
                else -> bodyPaint
              }
            val step = if (style <= 1) 18f else 15f
            if (style == 1) y += 6f
            for (chunk in wrapText(rawLine, 85)) {
              if (y + step > 800f) {
                pdf.finishPage(page)
                val nextInfo =
                  PdfDocument.PageInfo.Builder(595, 842, pdf.pages.size + 1).create()
                page = pdf.startPage(nextInfo)
                canvas = page.canvas
                y = 48f
              }
              canvas.drawText(chunk, 40f, y, paint)
              y += step
            }
          }

          pdf.finishPage(page)
          FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
          pdf.close()
        }
        .isSuccess

    if (!renderedWithAndroidPdf) {
      writeMinimalPdf14(outFile, lines.flatMap { (txt, _) -> wrapText(txt, 85) })
    }

    return GeneratedReportFile(
      file = outFile,
      mimeType = "application/pdf",
      title = outFile.name,
    )
  }

  private fun writeMinimalPdf14(outFile: File, lines: List<String>) {
    val contentStream =
      buildString {
        append("BT\n")
        append("/F1 11 Tf\n")
        append("40 790 Td\n")
        append("14 TL\n")
        for (line in lines.take(50)) {
          val escaped = line.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
          append("($escaped) Tj T*\n")
        }
        append("ET\n")
      }
    val objects =
      listOf(
        "1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n",
        "2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n",
        "3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >> endobj\n",
        "4 0 obj << /Length ${contentStream.toByteArray(Charsets.US_ASCII).size} >> stream\n$contentStream\nendstream\nendobj\n",
        "5 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj\n",
      )
    val sb = StringBuilder("%PDF-1.4\n")
    val offsets = mutableListOf<Int>()
    for (obj in objects) {
      offsets.add(sb.length)
      sb.append(obj)
    }
    val xrefOffset = sb.length
    sb.append("xref\n0 ${objects.size + 1}\n")
    sb.append("0000000000 65535 f \n")
    for (off in offsets) {
      sb.append(String.format(Locale.US, "%010d 00000 n \n", off))
    }
    sb.append("trailer << /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")
    outFile.writeText(sb.toString(), Charsets.US_ASCII)
  }

  fun generateSessionCsv(
    context: Context,
    sessions: List<DiagnosticSessionEntity>,
    fuelTests: List<FuelTestEntity>,
  ): GeneratedReportFile {
    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val outFile = File(reportsDir(context), "AutoDoctor_Export_$timestamp.csv")

    val sb = StringBuilder()
    sb.appendLine("TYPE,TIMESTAMP_MS,VEHICLE,VIN,PROTOCOL,MIL_ON,STORED_DTC,PENDING_DTC,PERMANENT_DTC,FUEL_L_H,FUEL_L_100KM,NOTES")
    sessions.forEach { s ->
      sb.appendLine(
        listOf(
            "DIAGNOSTIC_SESSION",
            s.createdAtMs.toString(),
            csvEscape(s.vehicleLabel),
            csvEscape(s.vin),
            csvEscape(s.protocol),
            s.milOn?.toString() ?: "UNKNOWN",
            csvEscape(parseCodesList(s.storedCodesJson).joinToString(";")),
            csvEscape(parseCodesList(s.pendingCodesJson).joinToString(";")),
            csvEscape(parseCodesList(s.permanentCodesJson).joinToString(";")),
            "",
            "",
            csvEscape(s.notes),
          )
          .joinToString(",")
      )
    }
    fuelTests.forEach { f ->
      sb.appendLine(
        listOf(
            "FUEL_${f.testMode}",
            f.createdAtMs.toString(),
            csvEscape(f.vehicleLabel),
            "",
            csvEscape("${f.fuelType}/${f.calculationSource}"),
            "",
            "",
            "",
            "",
            String.format(Locale.US, "%.3f", f.avgLitersPerHour),
            f.avgLitersPer100Km?.let { String.format(Locale.US, "%.2f", it) } ?: "UNAVAILABLE",
            csvEscape(f.notes),
          )
          .joinToString(",")
      )
    }

    outFile.writeText(sb.toString(), Charsets.UTF_8)
    return GeneratedReportFile(
      file = outFile,
      mimeType = "text/csv",
      title = outFile.name,
    )
  }

  fun exportLiveTelemetryCsv(
    context: Context,
    csvContent: String,
    prefix: String = "LiveTelemetry",
  ): GeneratedReportFile {
    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val outFile = File(reportsDir(context), "${prefix}_$timestamp.csv")
    outFile.writeText(csvContent, Charsets.UTF_8)
    return GeneratedReportFile(
      file = outFile,
      mimeType = "text/csv",
      title = outFile.name,
    )
  }

  fun createShareIntent(context: Context, reportFile: GeneratedReportFile): Intent {
    val uri =
      FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        reportFile.file,
      )
    return Intent(Intent.ACTION_SEND).apply {
      type = reportFile.mimeType
      putExtra(Intent.EXTRA_STREAM, uri)
      putExtra(Intent.EXTRA_SUBJECT, reportFile.title)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  }

  private fun parseCodesList(jsonStr: String): List<String> {
    if (jsonStr.isBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(jsonStr)
        List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotBlank() }
      }
      .getOrDefault(emptyList())
  }

  private fun csvEscape(raw: String): String {
    val escaped = raw.replace("\"", "\"\"")
    return "\"$escaped\""
  }

  private fun wrapText(text: String, maxChars: Int): List<String> {
    if (text.length <= maxChars) return listOf(text)
    val words = text.split(" ")
    val lines = mutableListOf<String>()
    var current = StringBuilder()
    for (w in words) {
      if (current.length + w.length + 1 > maxChars) {
        if (current.isNotEmpty()) lines.add(current.toString())
        current = StringBuilder(w)
      } else {
        if (current.isNotEmpty()) current.append(' ')
        current.append(w)
      }
    }
    if (current.isNotEmpty()) lines.add(current.toString())
    return lines
  }
}

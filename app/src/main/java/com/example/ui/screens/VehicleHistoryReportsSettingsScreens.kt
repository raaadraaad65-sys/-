package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.settings.AppSettings
import com.example.core.settings.PollingSpeed
import com.example.data.db.DiagnosticSessionEntity
import com.example.data.db.FuelTestEntity
import com.example.data.db.VehicleProfileEntity
import com.example.domain.reports.GeneratedReportFile
import com.example.domain.reports.ReportExporter
import com.example.obd.decoder.VehicleEcuInfo
import com.example.obd.elm327.TransportConnectionState
import com.example.obd.oem.OemEnhancedRegistry
import com.example.ui.components.DemoModeBanner
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalDiagnosticColors
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun VehicleInfoScreen(
  language: AppLanguage,
  connectionState: TransportConnectionState,
  isDemoMode: Boolean,
  ecuInfo: VehicleEcuInfo,
  detectedProtocol: String,
  vehicles: List<VehicleProfileEntity>,
  onReadVehicleInfo: () -> Unit,
  onSaveProfile: (String, String, Int, String, Boolean) -> Unit,
  onSetActiveVehicle: (Long) -> Unit,
  onDeleteVehicle: (VehicleProfileEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val sem = LocalDiagnosticColors.current
  val isArabic = language == AppLanguage.AR
  val isConnected =
    connectionState == TransportConnectionState.CONNECTED ||
      connectionState == TransportConnectionState.DEMO

  var showAddDialog by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = modifier.fillMaxSize().testTag("vehicle_info_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (isDemoMode) item { DemoModeBanner() }

    item {
      Surface(
        modifier = Modifier.fillMaxWidth().border(1.dp, sem.panelBorder, RoundedCornerShape(16.dp)),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(strings.navVehicleInfo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Button(
              onClick = onReadVehicleInfo,
              enabled = isConnected,
              modifier = Modifier.height(48.dp).testTag("query_ecu_info_button"),
            ) {
              Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.readVehicleInfoBtn)
            }
          }
          KeyValRow(strings.vinLabel, ecuInfo.vin.ifBlank { strings.notAvailable })
          KeyValRow(strings.ecuIdLabel, ecuInfo.ecuName.ifBlank { strings.notAvailable })
          KeyValRow(strings.calIdLabel, ecuInfo.calibrationId.ifBlank { strings.notAvailable })
          KeyValRow(strings.cvnLabel, ecuInfo.cvn.ifBlank { strings.notAvailable })
          KeyValRow(strings.protocolLabel, detectedProtocol.ifBlank { ecuInfo.protocol.ifBlank { strings.notAvailable } })
        }
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(strings.savedProfilesTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        OutlinedButton(
          onClick = { showAddDialog = true },
          modifier = Modifier.height(48.dp).testTag("add_vehicle_button"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(4.dp))
          Text(strings.addVehicleProfile)
        }
      }
    }

    items(vehicles, key = { it.id }) { v ->
      Surface(
        modifier = Modifier.fillMaxWidth().border(1.dp, if (v.isActive) sem.telemetry else sem.panelBorder, RoundedCornerShape(14.dp)),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Text("${v.year} ${v.make} ${v.model}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              if (v.isActive) {
                StatusPill(strings.activeBadge, sem.healthy, sem.healthyContainer, sem.onHealthyContainer)
              }
            }
            if (v.engine.isNotBlank()) Text(v.engine, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (v.vin.isNotBlank()) Text("VIN: ${v.vin}", fontFamily = MonoFontFamily, fontSize = 11.sp)
          }
          Row {
            if (!v.isActive) {
              TextButton(onClick = { onSetActiveVehicle(v.id) }) { Text(strings.setActiveButton) }
            }
            IconButton(onClick = { onDeleteVehicle(v) }) {
              Icon(Icons.Filled.Delete, contentDescription = strings.deleteButton)
            }
          }
        }
      }
    }

    item {
      Surface(
        modifier = Modifier.fillMaxWidth().border(1.dp, sem.panelBorder, RoundedCornerShape(14.dp)),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        shape = RoundedCornerShape(14.dp),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(strings.oemExtensibleNote, style = MaterialTheme.typography.bodyMedium)
          OemEnhancedRegistry.registeredProviders.forEach { prov ->
            Text(
              text = "• ${if (isArabic) prov.brand.displayAr else prov.brand.displayEn}: ${if (isArabic) prov.supportedCapabilitiesDescriptionAr else prov.supportedCapabilitiesDescriptionEn}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }

  if (showAddDialog) {
    var make by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("2020") }
    var engine by remember { mutableStateOf("") }

    AlertDialog(
      onDismissRequest = { showAddDialog = false },
      title = { Text(strings.addVehicleProfile) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = make, onValueChange = { make = it }, label = { Text(strings.makeLabel) }, singleLine = true)
          OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text(strings.modelLabel) }, singleLine = true)
          OutlinedTextField(
            value = year,
            onValueChange = { year = it.filter { c -> c.isDigit() } },
            label = { Text(strings.yearLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
          )
          OutlinedTextField(value = engine, onValueChange = { engine = it }, label = { Text(strings.engineLabel) }, singleLine = true)
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (make.isNotBlank() && model.isNotBlank()) {
              onSaveProfile(make, model, year.toIntOrNull() ?: 2020, engine, true)
              showAddDialog = false
            }
          }
        ) { Text(strings.saveButton) }
      },
      dismissButton = {
        TextButton(onClick = { showAddDialog = false }) { Text(strings.cancelButton) }
      },
    )
  }
}

@Composable
fun DiagnosticHistoryScreen(
  sessions: List<DiagnosticSessionEntity>,
  fuelTests: List<FuelTestEntity>,
  onUpdateNotes: (Long, String) -> Unit,
  onDeleteSession: (Long) -> Unit,
  onDeleteFuelTest: (Long) -> Unit,
  onGeneratePdfForSession: (DiagnosticSessionEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val sem = LocalDiagnosticColors.current
  var editingSession by remember { mutableStateOf<DiagnosticSessionEntity?>(null) }

  LazyColumn(
    modifier = modifier.fillMaxSize().testTag("history_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (sessions.size >= 2) {
      val s1 = sessions[0]
      val s2 = sessions[1]
      item {
        Surface(
          modifier = Modifier.fillMaxWidth().border(1.dp, sem.telemetry.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
          shape = RoundedCornerShape(14.dp),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(strings.compareSessionsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Latest (${formatDate(s1.createdAtMs)}): Stored ${s1.storedDtcCount}, Pending ${s1.pendingDtcCount}, MIL ${s1.milOn ?: "?"}", fontSize = 12.sp)
            Text("Previous (${formatDate(s2.createdAtMs)}): Stored ${s2.storedDtcCount}, Pending ${s2.pendingDtcCount}, MIL ${s2.milOn ?: "?"}", fontSize = 12.sp)
          }
        }
      }
    }

    if (sessions.isEmpty() && fuelTests.isEmpty()) {
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
          shape = RoundedCornerShape(14.dp),
        ) {
          Text(strings.noHistoryYet, modifier = Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    }

    items(sessions, key = { "s_${it.id}" }) { s ->
      Surface(
        modifier = Modifier.fillMaxWidth().border(1.dp, sem.panelBorder, RoundedCornerShape(14.dp)),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text(s.vehicleLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Text(formatDate(s.createdAtMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row {
              IconButton(onClick = { editingSession = s }) {
                Icon(Icons.Filled.Edit, contentDescription = strings.sessionNotesLabel)
              }
              IconButton(onClick = { onGeneratePdfForSession(s) }) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = strings.generatePdfButton)
              }
              IconButton(onClick = { onDeleteSession(s.id) }) {
                Icon(Icons.Filled.Delete, contentDescription = strings.deleteButton)
              }
            }
          }
          Text(
            "Stored: ${s.storedDtcCount} | Pending: ${s.pendingDtcCount} | Permanent: ${s.permanentDtcCount} | Protocol: ${s.protocol.ifBlank { "N/A" }}",
            fontFamily = MonoFontFamily,
            fontSize = 11.sp,
          )
          if (s.notes.isNotBlank()) {
            Text("${strings.sessionNotesLabel}: ${s.notes}", style = MaterialTheme.typography.bodyMedium, color = sem.telemetry)
          }
        }
      }
    }

    items(fuelTests, key = { "f_${it.id}" }) { f ->
      Surface(
        modifier = Modifier.fillMaxWidth().border(1.dp, sem.panelBorder, RoundedCornerShape(14.dp)),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("${f.testMode} • ${f.vehicleLabel}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
              "${String.format(Locale.US, "%.2f", f.avgLitersPerHour)} L/h | ${f.avgLitersPer100Km?.let { String.format(Locale.US, "%.2f L/100km", it) } ?: "N/A"} | ${f.durationSec}s",
              fontFamily = MonoFontFamily,
              fontSize = 12.sp,
            )
          }
          IconButton(onClick = { onDeleteFuelTest(f.id) }) {
            Icon(Icons.Filled.Delete, contentDescription = strings.deleteButton)
          }
        }
      }
    }
  }

  editingSession?.let { target ->
    var noteDraft by remember(target.id) { mutableStateOf(target.notes) }
    AlertDialog(
      onDismissRequest = { editingSession = null },
      title = { Text(strings.sessionNotesLabel) },
      text = {
        OutlinedTextField(value = noteDraft, onValueChange = { noteDraft = it }, modifier = Modifier.fillMaxWidth())
      },
      confirmButton = {
        Button(onClick = {
          onUpdateNotes(target.id, noteDraft)
          editingSession = null
        }) { Text(strings.saveButton) }
      },
      dismissButton = {
        TextButton(onClick = { editingSession = null }) { Text(strings.cancelButton) }
      },
    )
  }
}

@Composable
fun ReportsScreen(
  lastReport: GeneratedReportFile?,
  onGeneratePdf: () -> Unit,
  onGenerateCsv: () -> Unit,
  onExportBackupJson: suspend () -> String,
  onRestoreBackupJson: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val sem = LocalDiagnosticColors.current
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  val createBackupLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      if (uri != null) {
        scope.launch {
          val json = onExportBackupJson()
          context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
        }
      }
    }

  val restoreBackupLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        val text =
          context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        if (!text.isNullOrBlank()) {
          onRestoreBackupJson(text)
        }
      }
    }

  LazyColumn(
    modifier = modifier.fillMaxSize().testTag("reports_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(
        modifier = Modifier.fillMaxWidth().border(1.dp, sem.panelBorder, RoundedCornerShape(16.dp)),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(strings.navReports, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Button(
            onClick = onGeneratePdf,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("generate_pdf_button"),
          ) {
            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(strings.generatePdfButton)
          }
          OutlinedButton(
            onClick = onGenerateCsv,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("generate_csv_button"),
          ) {
            Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(strings.generateCsvButton)
          }
          if (lastReport != null) {
            Surface(
              color = sem.healthyContainer,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(lastReport.title, color = sem.onHealthyContainer, fontFamily = MonoFontFamily, fontSize = 12.sp, modifier = Modifier.weight(1f))
                TextButton(
                  onClick = {
                    val intent = ReportExporter.createShareIntent(context, lastReport)
                    context.startActivity(Intent.createChooser(intent, strings.shareReportButton))
                  }
                ) {
                  Icon(Icons.Filled.Share, contentDescription = strings.shareReportButton, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(4.dp))
                  Text(strings.shareReportButton)
                }
              }
            }
          }
        }
      }
    }

    item {
      Surface(
        modifier = Modifier.fillMaxWidth().border(1.dp, sem.panelBorder, RoundedCornerShape(16.dp)),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedButton(
            onClick = { createBackupLauncher.launch("auto_doctor_backup.json") },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("backup_json_button"),
          ) {
            Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(strings.backupDatabaseButton)
          }
          OutlinedButton(
            onClick = { restoreBackupLauncher.launch(arrayOf("application/json", "*/*")) },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("restore_json_button"),
          ) {
            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(strings.restoreDatabaseButton)
          }
        }
      }
    }
  }
}

@Composable
fun SettingsScreen(
  settings: AppSettings,
  onSetDarkTheme: (Boolean) -> Unit,
  onSetLanguage: (AppLanguage) -> Unit,
  onUpdateAdapter: (String, Int, Int, Boolean, PollingSpeed) -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val sem = LocalDiagnosticColors.current

  var ipDraft by remember(settings.adapterIp) { mutableStateOf(settings.adapterIp) }
  var portDraft by remember(settings.adapterPort) { mutableStateOf(settings.adapterPort.toString()) }

  LazyColumn(
    modifier = modifier.fillMaxSize().testTag("settings_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(
        modifier = Modifier.fillMaxWidth().border(1.dp, sem.panelBorder, RoundedCornerShape(16.dp)),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(strings.appearanceTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(strings.darkThemeLabel, style = MaterialTheme.typography.bodyLarge)
            Switch(
              checked = settings.darkTheme,
              onCheckedChange = onSetDarkTheme,
              modifier = Modifier.testTag("settings_dark_theme_switch"),
            )
          }

          Text(strings.languageLabel, style = MaterialTheme.typography.labelLarge)
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppLanguage.entries.forEach { lang ->
              FilterChip(
                selected = settings.language == lang,
                onClick = { onSetLanguage(lang) },
                label = { Text(lang.displayName) },
                modifier = Modifier.testTag("lang_chip_${lang.code}"),
              )
            }
          }
        }
      }
    }

    item {
      Surface(
        modifier = Modifier.fillMaxWidth().border(1.dp, sem.panelBorder, RoundedCornerShape(16.dp)),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(strings.defaultAdapterTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = ipDraft,
              onValueChange = { ipDraft = it },
              label = { Text(strings.ipAddressLabel) },
              singleLine = true,
              modifier = Modifier.weight(1.4f),
            )
            OutlinedTextField(
              value = portDraft,
              onValueChange = { portDraft = it.filter { c -> c.isDigit() } },
              label = { Text(strings.portLabel) },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              singleLine = true,
              modifier = Modifier.weight(0.8f),
            )
          }
          Button(
            onClick = {
              onUpdateAdapter(
                ipDraft,
                portDraft.toIntOrNull() ?: 35000,
                settings.timeoutMs,
                settings.autoReconnect,
                settings.pollingSpeed,
              )
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) {
            Text(strings.saveButton)
          }
        }
      }
    }

    item {
      Surface(
        modifier = Modifier.fillMaxWidth().border(1.dp, sem.healthy.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
        color = sem.healthyContainer.copy(alpha = 0.4f),
        shape = RoundedCornerShape(16.dp),
      ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
          Icon(Icons.Filled.Security, contentDescription = null, tint = sem.healthy)
          Spacer(Modifier.width(10.dp))
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(strings.offlineSecurityBadge, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(strings.offlineSecurityDetail, style = MaterialTheme.typography.bodyMedium)
          }
        }
      }
    }
  }
}

@Composable
private fun KeyValRow(label: String, value: String) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, fontFamily = MonoFontFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
  }
}

private fun formatDate(ms: Long): String =
  SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(ms))

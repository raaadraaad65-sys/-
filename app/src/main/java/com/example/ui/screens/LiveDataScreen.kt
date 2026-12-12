package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.obd.decoder.ObdPidCatalog
import com.example.obd.decoder.ObdPidDefinition
import com.example.obd.decoder.SensorCategory
import com.example.obd.decoder.SensorStat
import com.example.obd.elm327.TransportConnectionState
import com.example.ui.components.DemoModeBanner
import com.example.ui.components.TelemetryLineChart
import com.example.ui.theme.LocalDiagnosticColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun LiveDataScreen(
  language: AppLanguage,
  connectionState: TransportConnectionState,
  isDemoMode: Boolean,
  isPolling: Boolean,
  selectedPids: Set<String>,
  supportedPids: Set<String>,
  sensorStats: Map<String, SensorStat>,
  sensorHistory: Map<String, List<Pair<Long, Double>>>,
  onStartPolling: () -> Unit,
  onPausePolling: () -> Unit,
  onResetStats: () -> Unit,
  onUpdateSelectedPids: (Set<String>) -> Unit,
  onExportCsv: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val sem = LocalDiagnosticColors.current
  val isArabic = language == AppLanguage.AR
  val isConnected =
    connectionState == TransportConnectionState.CONNECTED ||
      connectionState == TransportConnectionState.DEMO

  var selectedCategory by remember { mutableStateOf<SensorCategory?>(null) }
  var showPickerDialog by remember { mutableStateOf(false) }
  var zoomPointsCount by remember { mutableIntStateOf(60) }

  val discoveredSensorCount =
    supportedPids.count { !ObdPidCatalog.isBitmaskIndicatorPid(it) && it != "ATRV" }
  val latestTimestampMs =
    remember(sensorStats) {
      sensorStats.values.filter { it.current != null }.maxOfOrNull { it.timestampMs }
    }

  val visibleDefinitions =
    remember(selectedCategory, selectedPids, supportedPids) {
      ObdPidCatalog.allPids
        .filter { def ->
          selectedPids.contains(def.pidHex) &&
            (selectedCategory == null || def.category == selectedCategory)
        }
        .sortedWith(
          compareBy<ObdPidDefinition>(
            { ObdPidCatalog.priorityIndex(it.pidHex) },
            { !(supportedPids.isEmpty() || supportedPids.contains(it.pidHex)) },
          )
        )
    }

  Column(modifier = modifier.fillMaxSize().testTag("live_data_screen")) {
    if (isDemoMode) {
      DemoModeBanner(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    }

    // Controls Bar
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Button(
        onClick = { if (isPolling) onPausePolling() else onStartPolling() },
        enabled = isConnected,
        modifier = Modifier.weight(1f).height(48.dp).testTag("live_toggle_polling_button"),
      ) {
        Icon(
          imageVector = if (isPolling) Icons.Filled.Pause else Icons.Filled.PlayArrow,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(if (isPolling) strings.livePollingPause else strings.livePollingStart, maxLines = 1)
      }

      OutlinedButton(
        onClick = { showPickerDialog = true },
        modifier = Modifier.height(48.dp).testTag("live_select_sensors_button"),
      ) {
        Icon(Icons.Filled.Tune, contentDescription = strings.selectSensorsButton, modifier = Modifier.size(18.dp))
      }

      IconButton(onClick = onResetStats) {
        Icon(Icons.Filled.Refresh, contentDescription = strings.resetStatsButton)
      }

      IconButton(onClick = onExportCsv, modifier = Modifier.testTag("live_export_csv_button")) {
        Icon(Icons.Filled.Download, contentDescription = strings.exportCsvButton)
      }
    }

    // Discovered PIDs & Latest Update Timestamp Summary Bar
    Surface(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 2.dp)
          .border(1.dp, sem.panelBorder, RoundedCornerShape(10.dp))
          .testTag("live_discovery_summary"),
      color = MaterialTheme.colorScheme.surface,
      shape = RoundedCornerShape(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text =
            "${strings.discoveredPidsLabel}: ${if (discoveredSensorCount > 0) discoveredSensorCount else strings.notAvailable}",
          fontFamily = MonoFontFamily,
          fontSize = 11.sp,
          fontWeight = FontWeight.SemiBold,
          color = if (discoveredSensorCount > 0) sem.healthy else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "${strings.updatedAtLabel}: ${ObdPidCatalog.formatTimestamp(latestTimestampMs, includeMillis = true)}",
          fontFamily = MonoFontFamily,
          fontSize = 11.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // Category Chips + Zoom Window selector
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      item {
        FilterChip(
          selected = selectedCategory == null,
          onClick = { selectedCategory = null },
          label = { Text(strings.allCategories) },
        )
      }
      val cats =
        listOf(
          SensorCategory.ENGINE to strings.catEngine,
          SensorCategory.AIR_INTAKE to strings.catAir,
          SensorCategory.FUEL to strings.catFuel,
          SensorCategory.OXYGEN to strings.catOxygen,
          SensorCategory.ELECTRICAL to strings.catElectrical,
          SensorCategory.ADDITIONAL to strings.catAdditional,
        )
      items(cats) { (cat, title) ->
        FilterChip(
          selected = selectedCategory == cat,
          onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
          label = { Text(title) },
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("${strings.zoomLabel}:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      listOf(30, 60, 120, 240).forEach { w ->
        FilterChip(
          selected = zoomPointsCount == w,
          onClick = { zoomPointsCount = w },
          label = { Text("${w}pt", fontFamily = MonoFontFamily, fontSize = 11.sp) },
        )
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(visibleDefinitions, key = { it.pidHex }) { def ->
        val stat = sensorStats[def.pidHex]
        val isSupported = supportedPids.isEmpty() || supportedPids.contains(def.pidHex)
        val history = sensorHistory[def.pidHex].orEmpty().takeLast(zoomPointsCount)
        LiveSensorCard(
          def = def,
          stat = stat,
          isSupported = isSupported,
          isPriority = ObdPidCatalog.isPriorityPid(def.pidHex),
          history = history,
          isArabic = isArabic,
        )
      }
    }
  }

  if (showPickerDialog) {
    var draftPids by remember { mutableStateOf(selectedPids) }
    AlertDialog(
      onDismissRequest = { showPickerDialog = false },
      title = { Text(strings.selectSensorsButton) },
      text = {
        LazyColumn(modifier = Modifier.height(360.dp)) {
          items(
            ObdPidCatalog.allPids.sortedBy { ObdPidCatalog.priorityIndex(it.pidHex) },
            key = { it.pidHex },
          ) { def ->
            val checked = draftPids.contains(def.pidHex)
            val isSupported = supportedPids.isEmpty() || supportedPids.contains(def.pidHex)
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clickable {
                    draftPids =
                      if (checked) draftPids - def.pidHex else draftPids + def.pidHex
                  }
                  .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(
                checked = checked,
                onCheckedChange = { nowChecked ->
                  draftPids = if (nowChecked) draftPids + def.pidHex else draftPids - def.pidHex
                },
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(if (isArabic) def.nameAr else def.nameEn, style = MaterialTheme.typography.bodyMedium)
                Text(
                  text = "${def.pidHex} (${def.unit}) ${if (!isSupported) "• ${strings.unsupportedBadge}" else ""}",
                  fontFamily = MonoFontFamily,
                  fontSize = 11.sp,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdateSelectedPids(draftPids)
            showPickerDialog = false
          }
        ) {
          Text(strings.saveButton)
        }
      },
      dismissButton = {
        TextButton(onClick = { showPickerDialog = false }) { Text(strings.cancelButton) }
      },
    )
  }
}

@Composable
private fun LiveSensorCard(
  def: ObdPidDefinition,
  stat: SensorStat?,
  isSupported: Boolean,
  isPriority: Boolean,
  history: List<Pair<Long, Double>>,
  isArabic: Boolean,
) {
  val strings = LocalAppStrings.current
  val sem = LocalDiagnosticColors.current
  val lineColor =
    when (def.category) {
      SensorCategory.ENGINE -> sem.telemetry
      SensorCategory.AIR_INTAKE -> sem.healthy
      SensorCategory.FUEL -> sem.warning
      SensorCategory.OXYGEN -> MaterialTheme.colorScheme.primary
      SensorCategory.ELECTRICAL -> sem.healthy
      SensorCategory.ADDITIONAL -> MaterialTheme.colorScheme.secondary
    }

  fun fmtVal(v: Double?): String =
    if (!isSupported || v == null) strings.notAvailable
    else String.format(java.util.Locale.US, "%.${def.decimals}f", v)

  val updatedText =
    if (!isSupported) {
      strings.unsupportedBadge
    } else if (stat?.current != null) {
      "${strings.updatedAtLabel}: ${ObdPidCatalog.formatTimestamp(stat.timestampMs, includeMillis = true)}"
    } else {
      "${strings.updatedAtLabel}: --:--:--"
    }

  Surface(
    modifier =
      Modifier
        .fillMaxWidth()
        .border(1.dp, sem.panelBorder, RoundedCornerShape(16.dp))
        .testTag("live_sensor_card_${def.pidHex}"),
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(16.dp),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = if (isArabic) def.nameAr else def.nameEn,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
            )
            if (isPriority) {
              Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                shape = RoundedCornerShape(6.dp),
              ) {
                Text(
                  text = strings.priorityBadge,
                  fontFamily = MonoFontFamily,
                  fontSize = 9.sp,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
          }
          Text(
            text = "PID ${def.pidHex} • ${def.category.name}",
            fontFamily = MonoFontFamily,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = updatedText,
            fontFamily = MonoFontFamily,
            fontSize = 11.sp,
            color = if (!isSupported) sem.warning else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = fmtVal(stat?.current),
            fontFamily = MonoFontFamily,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = if (!isSupported || stat?.current == null) MaterialTheme.colorScheme.onSurfaceVariant else lineColor,
          )
          Text(def.unit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        StatTiny(strings.minLabel, fmtVal(stat?.min), def.unit)
        StatTiny(strings.maxLabel, fmtVal(stat?.max), def.unit)
        StatTiny(strings.avgLabel, fmtVal(stat?.avg), def.unit)
      }

      TelemetryLineChart(points = history, lineColor = lineColor, unit = def.unit)
    }
  }
}

@Composable
private fun StatTiny(label: String, value: String, unit: String) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    Text("$label:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text("$value $unit", fontFamily = MonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
  }
}

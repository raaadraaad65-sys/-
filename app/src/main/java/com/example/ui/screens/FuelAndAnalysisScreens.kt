package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.settings.AppSettings
import com.example.core.settings.FuelType
import com.example.domain.analysis.DiagnosticFinding
import com.example.domain.analysis.FindingSeverity
import com.example.domain.fuel.FuelCalculationSource
import com.example.domain.fuel.FuelConsumptionEngine
import com.example.obd.decoder.SensorStat
import com.example.obd.elm327.TransportConnectionState
import com.example.ui.FuelTestState
import com.example.ui.components.DemoModeBanner
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalDiagnosticColors
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FuelConsumptionScreen(
  settings: AppSettings,
  connectionState: TransportConnectionState,
  isDemoMode: Boolean,
  fuelState: FuelTestState,
  sensorStats: Map<String, SensorStat>,
  onUpdateFuelConfig: (FuelType, Double, Double) -> Unit,
  onStartFuelTest: (Boolean) -> Unit,
  onStopFuelTest: () -> Unit,
  onToggleAcMarker: () -> Unit,
  onSaveFuelTest: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val sem = LocalDiagnosticColors.current
  val isConnected =
    connectionState == TransportConnectionState.CONNECTED ||
      connectionState == TransportConnectionState.DEMO

  var selectedTab by remember { mutableIntStateOf(0) }
  val isDrivingTab = selectedTab == 1

  var densityText by remember(settings.fuelDensityKgPerL) {
    mutableStateOf(settings.fuelDensityKgPerL.toString())
  }
  var afrText by remember(settings.stoichAfr) { mutableStateOf(settings.stoichAfr.toString()) }

  val sourceBadgeText =
    when (fuelState.source) {
      FuelCalculationSource.DIRECT_PID_015E -> strings.calculationSourceDirect
      FuelCalculationSource.ESTIMATED_MAF -> strings.calculationSourceEstimated
      FuelCalculationSource.VERIFIED_OEM -> "OEM VERIFIED"
      FuelCalculationSource.UNAVAILABLE -> strings.calculationSourceUnavailable
    }

  Column(modifier = modifier.fillMaxSize().testTag("fuel_screen")) {
    if (isDemoMode) {
      DemoModeBanner(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    }

    TabRow(selectedTabIndex = selectedTab) {
      Tab(
        selected = selectedTab == 0,
        onClick = { selectedTab = 0 },
        text = { Text(strings.stationaryTestTab) },
      )
      Tab(
        selected = selectedTab == 1,
        onClick = { selectedTab = 1 },
        text = { Text(strings.drivingTestTab) },
      )
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Fuel Configuration Card
      item {
        Surface(
          modifier = Modifier.fillMaxWidth().border(1.dp, sem.panelBorder, RoundedCornerShape(16.dp)),
          color = MaterialTheme.colorScheme.surface,
          shape = RoundedCornerShape(16.dp),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(strings.fuelConfigTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf(
                FuelType.GASOLINE to strings.fuelGasoline,
                FuelType.DIESEL to strings.fuelDiesel,
                FuelType.LPG to strings.fuelLpg,
                FuelType.OTHER to strings.fuelOther,
              ).forEach { (ft, label) ->
                FilterChip(
                  selected = settings.fuelType == ft,
                  onClick = {
                    densityText = ft.defaultDensityKgPerL.toString()
                    afrText = ft.defaultStoichAfr.toString()
                    onUpdateFuelConfig(ft, ft.defaultDensityKgPerL, ft.defaultStoichAfr)
                  },
                  label = { Text(label) },
                )
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              OutlinedTextField(
                value = densityText,
                onValueChange = {
                  densityText = it
                  it.toDoubleOrNull()?.let { d ->
                    onUpdateFuelConfig(settings.fuelType, d, afrText.toDoubleOrNull() ?: settings.stoichAfr)
                  }
                },
                label = { Text(strings.fuelDensityLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
              OutlinedTextField(
                value = afrText,
                onValueChange = {
                  afrText = it
                  it.toDoubleOrNull()?.let { a ->
                    onUpdateFuelConfig(settings.fuelType, densityText.toDoubleOrNull() ?: settings.fuelDensityKgPerL, a)
                  }
                },
                label = { Text(strings.fuelAfrLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
              Button(
                onClick = {
                  if (fuelState.isRunning) onStopFuelTest() else onStartFuelTest(isDrivingTab)
                },
                enabled = isConnected,
                modifier = Modifier.weight(1f).height(48.dp).testTag("fuel_start_stop_button"),
                colors =
                  if (fuelState.isRunning) ButtonDefaults.buttonColors(containerColor = sem.critical)
                  else ButtonDefaults.buttonColors(),
              ) {
                Icon(
                  imageVector = if (fuelState.isRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(if (fuelState.isRunning) strings.stopTestButton else strings.startTestButton)
              }

              if (!isDrivingTab) {
                OutlinedButton(
                  onClick = onToggleAcMarker,
                  modifier = Modifier.height(48.dp),
                ) {
                  Icon(Icons.Filled.AcUnit, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(4.dp))
                  Text(if (fuelState.acOnMarked) strings.acMarkerOn else strings.acMarkerOff, fontSize = 11.sp)
                }
              }
            }
          }
        }
      }

      // Active Source & Primary Fuel Metrics
      item {
        Surface(
          modifier = Modifier.fillMaxWidth().border(1.dp, sem.panelBorder, RoundedCornerShape(16.dp)),
          color = MaterialTheme.colorScheme.surface,
          shape = RoundedCornerShape(16.dp),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              StatusPill(
                text = sourceBadgeText,
                dotColor = if (fuelState.source == FuelCalculationSource.DIRECT_PID_015E) sem.healthy else sem.warning,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
              )
              Text("${fuelState.elapsedSec}s", fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
            }

            if (!isDrivingTab) {
              // Stationary Metrics
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricBox(
                  label = strings.litersPerHour,
                  value = fuelState.instantLitersPerHour?.let { fmt(it, 2) } ?: strings.unavailable,
                  modifier = Modifier.weight(1f),
                )
                MetricBox(
                  label = strings.mlPerMinute,
                  value = fuelState.instantMlPerMin?.let { fmt(it, 1) } ?: strings.unavailable,
                  modifier = Modifier.weight(1f),
                )
              }

              Text(strings.projectedUsageTitle, style = MaterialTheme.typography.labelLarge)
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                  strings.min5 to 5,
                  strings.min10 to 10,
                  strings.min30 to 30,
                  strings.min60 to 60,
                ).forEach { (lbl, mins) ->
                  val proj = FuelConsumptionEngine.projectedLitersForMinutes(fuelState.instantLitersPerHour, mins)
                  MetricBox(
                    label = lbl,
                    value = proj?.let { "${fmt(it, 2)} L" } ?: "--",
                    modifier = Modifier.weight(1f),
                  )
                }
              }

              // Recorded stationary context sensors
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("RPM: ${sensorStats["010C"]?.current?.toInt() ?: "--"}", fontFamily = MonoFontFamily, fontSize = 12.sp)
                Text("Coolant: ${sensorStats["0105"]?.current?.toInt() ?: "--"}°C", fontFamily = MonoFontFamily, fontSize = 12.sp)
                Text("MAF: ${sensorStats["0110"]?.current?.let { fmt(it, 2) } ?: "--"} g/s", fontFamily = MonoFontFamily, fontSize = 12.sp)
              }
            } else {
              // Driving Metrics (never shows Infinity at 0 speed!)
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricBox(
                  label = strings.instantL100,
                  value = fuelState.instantLitersPer100Km?.let { fmt(it, 2) } ?: strings.unavailable,
                  modifier = Modifier.weight(1f),
                )
                MetricBox(
                  label = strings.avgL100,
                  value = fuelState.avgLitersPer100Km?.let { fmt(it, 2) } ?: strings.unavailable,
                  modifier = Modifier.weight(1f),
                )
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricBox(
                  label = strings.kmPerLiter,
                  value = fuelState.kmPerLiter?.let { fmt(it, 2) } ?: strings.unavailable,
                  modifier = Modifier.weight(1f),
                )
                MetricBox(
                  label = strings.litersPerHour,
                  value = fuelState.instantLitersPerHour?.let { fmt(it, 2) } ?: strings.unavailable,
                  modifier = Modifier.weight(1f),
                )
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricBox(label = strings.totalFuelUsed, value = "${fmt(fuelState.totalFuelLiters, 3)} L", modifier = Modifier.weight(1f))
                MetricBox(label = strings.totalDistance, value = "${fmt(fuelState.totalDistanceKm, 2)} km", modifier = Modifier.weight(1f))
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricBox(label = strings.avgSpeed, value = "${fmt(fuelState.avgSpeedKmh, 1)} km/h", modifier = Modifier.weight(1f))
                MetricBox(label = strings.maxSpeed, value = "${fmt(fuelState.maxSpeedKmh, 1)} km/h", modifier = Modifier.weight(1f))
              }
            }

            if (fuelState.sampleCount > 0 && !isDemoMode) {
              OutlinedButton(
                onClick = onSaveFuelTest,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_fuel_test_button"),
              ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.saveFuelTestButton)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MetricBox(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier,
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    shape = RoundedCornerShape(12.dp),
  ) {
    Column(modifier = Modifier.padding(10.dp)) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Spacer(Modifier.height(2.dp))
      Text(value, fontFamily = MonoFontFamily, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
  }
}

@Composable
fun EngineAnalysisScreen(
  language: AppLanguage,
  isDemoMode: Boolean,
  findings: List<DiagnosticFinding>,
  onRunAnalysis: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val sem = LocalDiagnosticColors.current
  val isArabic = language == AppLanguage.AR

  LazyColumn(
    modifier = modifier.fillMaxSize().testTag("engine_analysis_screen"),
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
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(strings.analysisDisclaimer, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Button(
            onClick = onRunAnalysis,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("run_engine_analysis_button"),
          ) {
            Icon(Icons.Filled.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(strings.runAnalysisButton)
          }
        }
      }
    }

    if (findings.isEmpty()) {
      item {
        Surface(
          modifier = Modifier.fillMaxWidth().border(1.dp, sem.healthy.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
          color = sem.healthyContainer.copy(alpha = 0.45f),
          shape = RoundedCornerShape(14.dp),
        ) {
          Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = sem.healthy)
            Spacer(Modifier.width(10.dp))
            Text(strings.noAbnormalPatterns, style = MaterialTheme.typography.bodyLarge)
          }
        }
      }
    } else {
      items(findings, key = { it.id }) { f ->
        val sevColor =
          when (f.severity) {
            FindingSeverity.CRITICAL -> sem.critical
            FindingSeverity.WARNING -> sem.warning
            FindingSeverity.INFO -> sem.telemetry
          }
        Surface(
          modifier = Modifier.fillMaxWidth().border(1.dp, sevColor.copy(alpha = 0.55f), RoundedCornerShape(16.dp)),
          color = MaterialTheme.colorScheme.surface,
          shape = RoundedCornerShape(16.dp),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = if (isArabic) f.titleAr else f.titleEn,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = sevColor,
                modifier = Modifier.weight(1f),
              )
              StatusPill(
                text = "${strings.confidenceLabel}: ${f.confidence.name}",
                dotColor = sevColor,
                containerColor = sevColor.copy(alpha = 0.14f),
                contentColor = sevColor,
              )
            }
            AnalysisBlock(strings.observedReadingsLabel, if (isArabic) f.observedAr else f.observedEn)
            AnalysisBlock(strings.causesLabel, if (isArabic) f.causesAr else f.causesEn)
            AnalysisBlock(strings.additionalChecksLabel, if (isArabic) f.additionalChecksAr else f.additionalChecksEn)
            AnalysisBlock(strings.instructionsLabel, if (isArabic) f.proceduresAr else f.proceduresEn)
          }
        }
      }
    }
  }
}

@Composable
private fun AnalysisBlock(label: String, body: String) {
  Column {
    Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    Text(body, style = MaterialTheme.typography.bodyMedium)
  }
}

private fun fmt(v: Double, decimals: Int): String =
  String.format(java.util.Locale.US, "%.${decimals}f", v)

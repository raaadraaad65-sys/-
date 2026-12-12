package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.data.db.VehicleProfileEntity
import com.example.obd.decoder.ObdPidCatalog
import com.example.obd.decoder.SensorStat
import com.example.obd.elm327.TransportConnectionState
import com.example.ui.DiagnosticSnapshotState
import com.example.ui.components.AutomotiveGauge
import com.example.ui.components.DemoModeBanner
import com.example.ui.components.StatusPill
import com.example.ui.navigation.AppScreen
import com.example.ui.theme.LocalDiagnosticColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun DashboardScreen(
  language: AppLanguage,
  connectionState: TransportConnectionState,
  isDemoMode: Boolean,
  detectedProtocol: String,
  supportedPids: Set<String>,
  activeVehicle: VehicleProfileEntity?,
  sensorStats: Map<String, SensorStat>,
  diagState: DiagnosticSnapshotState,
  onNavigate: (AppScreen) -> Unit,
  onRunFullScan: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val sem = LocalDiagnosticColors.current
  val isArabic = language == AppLanguage.AR

  val isConnected =
    connectionState == TransportConnectionState.CONNECTED ||
      connectionState == TransportConnectionState.DEMO

  val (statusText, dotColor, containerColor, contentColor) =
    when (connectionState) {
      TransportConnectionState.CONNECTED ->
        Quad(strings.statusConnected, sem.healthy, sem.healthyContainer, sem.onHealthyContainer)
      TransportConnectionState.DEMO ->
        Quad(strings.statusDemo, sem.warning, sem.warningContainer, sem.onWarningContainer)
      TransportConnectionState.CONNECTING ->
        Quad(strings.statusConnecting, sem.telemetry, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
      TransportConnectionState.INITIALIZING ->
        Quad(strings.statusInitializing, sem.telemetry, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
      TransportConnectionState.ERROR ->
        Quad(strings.statusError, sem.critical, sem.criticalContainer, sem.onCriticalContainer)
      TransportConnectionState.DISCONNECTED ->
        Quad(strings.statusDisconnected, MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }

  val rpm = sensorStats["010C"]?.current
  val speed = sensorStats["010D"]?.current
  val coolant = sensorStats["0105"]?.current
  val voltage = sensorStats["0142"]?.current ?: sensorStats["ATRV"]?.current
  val discoveredSensorPidCount =
    supportedPids.count { !ObdPidCatalog.isBitmaskIndicatorPid(it) && it != "ATRV" }

  LazyColumn(
    modifier = modifier.fillMaxSize().testTag("dashboard_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    if (isDemoMode) {
      item { DemoModeBanner() }
    }

    // Cockpit Hero Card
    item {
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
              Brush.linearGradient(
                listOf(
                  MaterialTheme.colorScheme.surface,
                  MaterialTheme.colorScheme.surfaceVariant,
                )
              )
            )
            .border(1.dp, sem.panelBorder, RoundedCornerShape(20.dp))
            .padding(16.dp),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = strings.appName,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text =
                  if (activeVehicle != null) {
                    "${activeVehicle.year} ${activeVehicle.make} ${activeVehicle.model}"
                  } else {
                    strings.noActiveVehicle
                  },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            StatusPill(
              text = statusText,
              dotColor = dotColor,
              containerColor = containerColor,
              contentColor = contentColor,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            InfoMiniChip(
              label = strings.protocolLabel,
              value = detectedProtocol.ifBlank { strings.notAvailable },
              modifier = Modifier.weight(1.3f),
            )
            InfoMiniChip(
              label = strings.voltageLabel,
              value =
                if (voltage == null) strings.notAvailable
                else String.format(java.util.Locale.US, "%.2f V", voltage),
              modifier = Modifier.weight(0.75f),
            )
            InfoMiniChip(
              label = strings.discoveredPidsLabel,
              value = if (discoveredSensorPidCount > 0) "$discoveredSensorPidCount" else strings.notAvailable,
              modifier = Modifier.weight(0.75f),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = {
                if (isConnected) {
                  onRunFullScan()
                  onNavigate(AppScreen.FULL_SCAN)
                } else {
                  onNavigate(AppScreen.CONNECTION)
                }
              },
              modifier = Modifier.weight(1f).height(48.dp).testTag("dashboard_primary_cta"),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
              Icon(
                imageVector = if (isConnected) Icons.Filled.Radar else Icons.Filled.Wifi,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = if (isConnected) strings.startFullScan else strings.connectAdapter,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }

    // Primary Gauges (RPM + Speed)
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        AutomotiveGauge(
          label = "RPM",
          value = rpm,
          unit = "rev/min",
          minValue = 0.0,
          maxValue = 7000.0,
          accentColor = sem.telemetry,
          decimals = 0,
          modifier = Modifier.weight(1f),
        )
        AutomotiveGauge(
          label = "SPEED",
          value = speed,
          unit = "km/h",
          minValue = 0.0,
          maxValue = 220.0,
          accentColor = sem.healthy,
          decimals = 0,
          modifier = Modifier.weight(1f),
        )
      }
    }

    // MIL & DTC Summary Bar
    item {
      val milOn = diagState.milReadiness?.milOn
      val milText =
        when (milOn) {
          true -> strings.milOn
          false -> strings.milOff
          null -> strings.milUnknown
        }
      val milColor =
        when (milOn) {
          true -> sem.critical
          false -> sem.healthy
          null -> MaterialTheme.colorScheme.onSurfaceVariant
        }

      Surface(
        modifier =
          Modifier
            .fillMaxWidth()
            .border(1.dp, sem.panelBorder, RoundedCornerShape(14.dp))
            .clickable { onNavigate(AppScreen.FAULT_CODES) }
            .testTag("dashboard_mil_card"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(strings.milStatusLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(milText, fontFamily = MonoFontFamily, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = milColor)
          }
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(strings.storedCodesCount, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
              text = "${diagState.storedDtcs.size}",
              fontFamily = MonoFontFamily,
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
              color = if (diagState.storedDtcs.isNotEmpty()) sem.critical else MaterialTheme.colorScheme.onSurface,
            )
          }
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(strings.pendingCodesCount, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
              text = "${diagState.pendingDtcs.size}",
              fontFamily = MonoFontFamily,
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
              color = if (diagState.pendingDtcs.isNotEmpty()) sem.warning else MaterialTheme.colorScheme.onSurface,
            )
          }
          Column(horizontalAlignment = Alignment.End) {
            Text("Coolant", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
              text = if (coolant == null) strings.notAvailable else "${coolant.toInt()}°C",
              fontFamily = MonoFontFamily,
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
              color = if ((coolant ?: 0.0) >= 108.0) sem.critical else MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }

    // Phase 3 Priority ECU Telemetry Grid (all 9 core prioritized PIDs with units & timestamps)
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = strings.priorityTelemetryTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = strings.openLiveData,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier =
              Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { onNavigate(AppScreen.LIVE_DATA) }
                .padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }

        Column(
          modifier = Modifier.fillMaxWidth().testTag("dashboard_priority_telemetry_grid"),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ObdPidCatalog.PRIORITY_LIVE_PIDS.chunked(3).forEach { rowPids ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              rowPids.forEach { pid ->
                val def = ObdPidCatalog.byPid[pid]
                val rawStat = sensorStats[pid]
                // For voltage (0142), fall back to adapter pin voltage ATRV if 0142 has no value yet
                val effectiveStat =
                  if (pid == "0142" && rawStat?.current == null && sensorStats["ATRV"]?.current != null) {
                    sensorStats["ATRV"]
                  } else {
                    rawStat
                  }
                val isSupported = supportedPids.isEmpty() || supportedPids.contains(pid) || (pid == "0142" && effectiveStat?.current != null)
                val valueStr =
                  if (!isSupported || effectiveStat?.current == null || def == null) {
                    strings.notAvailable
                  } else {
                    String.format(java.util.Locale.US, "%.${def.decimals}f", effectiveStat.current)
                  }
                val timeStr =
                  if (effectiveStat?.current != null) {
                    ObdPidCatalog.formatTimestamp(effectiveStat.timestampMs)
                  } else {
                    "--:--:--"
                  }

                Surface(
                  modifier =
                    Modifier
                      .weight(1f)
                      .border(1.dp, sem.panelBorder, RoundedCornerShape(12.dp))
                      .clickable { onNavigate(AppScreen.LIVE_DATA) }
                      .testTag("priority_tile_$pid"),
                  color = MaterialTheme.colorScheme.surface,
                  shape = RoundedCornerShape(12.dp),
                ) {
                  Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text = if (isArabic) (def?.nameAr ?: pid) else (def?.nameEn ?: pid),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                      )
                      Spacer(Modifier.width(4.dp))
                      Text(
                        text = pid,
                        fontFamily = MonoFontFamily,
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.primary,
                      )
                    }
                    Row(
                      verticalAlignment = Alignment.Bottom,
                      horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Text(
                        text = valueStr,
                        fontFamily = MonoFontFamily,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color =
                          if (!isSupported || effectiveStat?.current == null) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                          } else {
                            sem.telemetry
                          },
                        maxLines = 1,
                      )
                      Text(
                        text = def?.unit ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Text(
                      text = if (!isSupported) strings.unsupportedBadge else "${strings.updatedAtLabel} $timeStr",
                      fontFamily = MonoFontFamily,
                      fontSize = 10.sp,
                      color =
                        if (!isSupported) sem.warning
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // All Diagnostic Modules Grid
    item {
      Text(
        text = strings.quickActions,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
      )
    }

    item {
      val tiles =
        listOf(
          DashboardTile(strings.connectAdapter, Icons.Filled.Wifi, sem.telemetry, AppScreen.CONNECTION, "tile_connect"),
          DashboardTile(strings.startFullScan, Icons.Filled.Radar, sem.healthy, AppScreen.FULL_SCAN, "tile_scan"),
          DashboardTile(strings.readFaultCodes, Icons.Filled.Warning, sem.critical, AppScreen.FAULT_CODES, "tile_dtc"),
          DashboardTile(strings.openLiveData, Icons.Filled.Speed, sem.telemetry, AppScreen.LIVE_DATA, "tile_live"),
          DashboardTile(strings.fuelTestAction, Icons.Filled.LocalGasStation, sem.warning, AppScreen.FUEL_TEST, "tile_fuel"),
          DashboardTile(strings.engineHealthAction, Icons.Filled.Analytics, sem.healthy, AppScreen.ENGINE_ANALYSIS, "tile_analysis"),
          DashboardTile(strings.navVehicleInfo, Icons.Filled.DirectionsCar, MaterialTheme.colorScheme.primary, AppScreen.VEHICLE_INFO, "tile_vehicle"),
          DashboardTile(strings.navHistory, Icons.Filled.History, MaterialTheme.colorScheme.secondary, AppScreen.HISTORY, "tile_history"),
          DashboardTile(strings.navReports, Icons.Filled.Assessment, MaterialTheme.colorScheme.tertiary, AppScreen.REPORTS, "tile_reports"),
          DashboardTile(strings.navSettings, Icons.Filled.Settings, MaterialTheme.colorScheme.onSurfaceVariant, AppScreen.SETTINGS, "tile_settings"),
        )
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(2).forEach { pair ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            pair.forEach { tile ->
              Surface(
                modifier =
                  Modifier
                    .weight(1f)
                    .height(82.dp)
                    .border(1.dp, sem.panelBorder, RoundedCornerShape(14.dp))
                    .clickable { onNavigate(tile.screen) }
                    .testTag(tile.tag),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Box(
                    modifier =
                      Modifier
                        .size(40.dp)
                        .background(tile.accent.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = tile.icon,
                      contentDescription = tile.title,
                      tint = tile.accent,
                      modifier = Modifier.size(22.dp),
                    )
                  }
                  Spacer(Modifier.width(10.dp))
                  Text(
                    text = tile.title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
          }
        }
      }
    }
  }
}

@Composable
private fun InfoMiniChip(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier,
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
    shape = RoundedCornerShape(10.dp),
  ) {
    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(
        text = value,
        fontFamily = MonoFontFamily,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

private data class DashboardTile(
  val title: String,
  val icon: ImageVector,
  val accent: Color,
  val screen: AppScreen,
  val tag: String,
)

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

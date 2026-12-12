package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.LaunchedEffect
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
import com.example.core.i18n.LocalAppStrings
import com.example.core.settings.AppSettings
import com.example.core.settings.PollingSpeed
import com.example.obd.elm327.CommLogEntry
import com.example.obd.elm327.LocalNetworkPermissionStatus
import com.example.obd.elm327.LogDirection
import com.example.obd.elm327.TransportConnectionState
import com.example.obd.elm327.WifiBindingState
import com.example.obd.elm327.WifiNetworkBinder
import com.example.ui.components.DemoModeBanner
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalDiagnosticColors
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VehicleConnectionScreen(
  settings: AppSettings,
  wifiState: WifiBindingState,
  connectionState: TransportConnectionState,
  isDemoMode: Boolean,
  elmVersion: String,
  detectedProtocol: String,
  adapterVoltage: Double?,
  ecuReachable: Boolean,
  lastError: String?,
  commLogs: List<CommLogEntry>,
  requiresRuntimeLocalNetPerm: Boolean,
  onOpenWifiSettings: () -> Unit,
  onRefreshWifiAndPerm: () -> Unit,
  onConnectReal: (String, Int, Int, Boolean, PollingSpeed, Int) -> Unit,
  onDisconnect: () -> Unit,
  onStartDemo: () -> Unit,
  onSendProbe: (String) -> Unit,
  onClearLogs: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val sem = LocalDiagnosticColors.current

  var ipText by remember(settings.adapterIp) { mutableStateOf(settings.adapterIp) }
  var portText by remember(settings.adapterPort) { mutableStateOf(settings.adapterPort.toString()) }
  var timeoutText by remember(settings.timeoutMs) { mutableStateOf(settings.timeoutMs.toString()) }
  var autoReconnect by remember(settings.autoReconnect) { mutableStateOf(settings.autoReconnect) }
  var pollingSpeed by remember(settings.pollingSpeed) { mutableStateOf(settings.pollingSpeed) }
  var protocolOverride by remember { mutableIntStateOf(0) }
  var probeCmdText by remember { mutableStateOf("ATRV") }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
      onRefreshWifiAndPerm()
    }

  LaunchedEffect(Unit) { onRefreshWifiAndPerm() }

  val isBusy =
    connectionState == TransportConnectionState.CONNECTING ||
      connectionState == TransportConnectionState.INITIALIZING
  val isConnected =
    connectionState == TransportConnectionState.CONNECTED ||
      connectionState == TransportConnectionState.DEMO

  LazyColumn(
    modifier = modifier.fillMaxSize().testTag("connection_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    if (isDemoMode) {
      item { DemoModeBanner() }
    }

    // Wi-Fi Status & Local Network Permission Card
    item {
      Surface(
        modifier = Modifier.fillMaxWidth().border(1.dp, sem.panelBorder, RoundedCornerShape(16.dp)),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(
                imageVector = if (wifiState.isWifiConnected) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                contentDescription = strings.wifiStatusTitle,
                tint = if (wifiState.isWifiConnected) sem.healthy else sem.warning,
              )
              Spacer(Modifier.width(8.dp))
              Column {
                Text(strings.wifiStatusTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                  text =
                    when {
                      wifiState.isWifiConnected && !wifiState.hasInternet -> strings.wifiNoInternetOk
                      wifiState.isWifiConnected -> strings.wifiConnected
                      else -> strings.wifiNotConnected
                    },
                  style = MaterialTheme.typography.bodyMedium,
                  color = if (wifiState.isWifiConnected) sem.healthy else sem.warning,
                )
                if (wifiState.wifiLocalIp != null || wifiState.wifiGatewayIp != null) {
                  Text(
                    text = "Local: ${wifiState.wifiLocalIp ?: "--"}  •  Gateway: ${wifiState.wifiGatewayIp ?: "--"}",
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }

          Text(
            text = strings.wifiInstructionBanner,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = onOpenWifiSettings,
              modifier = Modifier.height(48.dp).testTag("open_wifi_settings_button"),
            ) {
              Icon(Icons.Filled.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.wifiOpenSettings)
            }
          }

          if (requiresRuntimeLocalNetPerm &&
            wifiState.permissionStatus == LocalNetworkPermissionStatus.DENIED_OR_REVOKED
          ) {
            Surface(
              color = sem.warningContainer,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Filled.Security, contentDescription = null, tint = sem.warning)
                  Spacer(Modifier.width(8.dp))
                  Text(strings.localNetPermissionNeeded, style = MaterialTheme.typography.bodyMedium, color = sem.onWarningContainer)
                }
                TextButton(
                  onClick = {
                    permissionLauncher.launch(WifiNetworkBinder.ACCESS_LOCAL_NETWORK_PERMISSION)
                  }
                ) {
                  Text(strings.localNetPermissionGrantBtn)
                }
              }
            }
          }
        }
      }
    }

    // Adapter TCP Settings & Protocol Selection
    item {
      Surface(
        modifier = Modifier.fillMaxWidth().border(1.dp, sem.panelBorder, RoundedCornerShape(16.dp)),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(strings.adapterConfigTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

          Text(strings.quickPresetsLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            val presets = buildList {
              wifiState.wifiGatewayIp?.let { gw -> add(gw to (portText.ifBlank { "35000" })) }
              add("192.168.0.10" to "35000")
              add("192.168.1.10" to "35000")
              add("192.168.0.10" to "23")
              add("192.168.0.10" to "30000")
            }.distinct()
            presets.forEach { (pIp, pPort) ->
              AssistChip(
                onClick = {
                  ipText = pIp
                  portText = pPort
                },
                label = {
                  val prefix = if (pIp == wifiState.wifiGatewayIp) "GW " else ""
                  Text("$prefix$pIp:$pPort", fontFamily = MonoFontFamily, fontSize = 11.sp)
                },
              )
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = ipText,
              onValueChange = { ipText = it },
              label = { Text(strings.ipAddressLabel) },
              singleLine = true,
              modifier = Modifier.weight(1.4f).testTag("adapter_ip_input"),
            )
            OutlinedTextField(
              value = portText,
              onValueChange = { portText = it.filter { ch -> ch.isDigit() } },
              label = { Text(strings.portLabel) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(0.8f).testTag("adapter_port_input"),
            )
          }

          OutlinedTextField(
            value = timeoutText,
            onValueChange = { timeoutText = it.filter { ch -> ch.isDigit() } },
            label = { Text(strings.timeoutMsLabel) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(strings.autoReconnectLabel, style = MaterialTheme.typography.bodyLarge)
            Switch(checked = autoReconnect, onCheckedChange = { autoReconnect = it })
          }

          Text(strings.pollingSpeedLabel, style = MaterialTheme.typography.labelLarge)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
              PollingSpeed.FAST to strings.speedFast,
              PollingSpeed.BALANCED to strings.speedBalanced,
              PollingSpeed.SAFE to strings.speedSafe,
            ).forEach { (speedOption, label) ->
              FilterChip(
                selected = pollingSpeed == speedOption,
                onClick = { pollingSpeed = speedOption },
                label = { Text(label, fontSize = 11.sp) },
              )
            }
          }

          Text(strings.protocolLabel, style = MaterialTheme.typography.labelLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
              0 to "Auto (ATSP0)",
              6 to "CAN 11/500",
              7 to "CAN 29/500",
              3 to "ISO 9141-2",
              5 to "KWP Fast",
              1 to "J1850 PWM",
              2 to "J1850 VPW",
            ).forEach { (code, name) ->
              FilterChip(
                selected = protocolOverride == code,
                onClick = { protocolOverride = code },
                label = { Text(name, fontSize = 11.sp) },
              )
            }
          }

          if (!lastError.isNullOrBlank()) {
            Surface(
              color = sem.criticalContainer,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = lastError,
                color = sem.onCriticalContainer,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(10.dp),
              )
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
              onClick = {
                val p = portText.toIntOrNull() ?: 35000
                val t = timeoutText.toIntOrNull() ?: 3500
                onConnectReal(ipText, p, t, autoReconnect, pollingSpeed, protocolOverride)
              },
              enabled = !isBusy,
              modifier = Modifier.weight(1f).height(48.dp).testTag("connect_elm_button"),
            ) {
              Icon(Icons.Filled.Cable, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.connectButton)
            }

            if (isConnected || elmVersion.isNotBlank()) {
              OutlinedButton(
                onClick = onDisconnect,
                modifier = Modifier.height(48.dp).testTag("disconnect_elm_button"),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = sem.critical),
              ) {
                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(strings.disconnectButton)
              }
            }
          }

          OutlinedButton(
            onClick = { if (isDemoMode) onDisconnect() else onStartDemo() },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("toggle_demo_button"),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = sem.warning),
          ) {
            Icon(Icons.Filled.Science, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (isDemoMode) strings.stopDemoButton else strings.startDemoButton)
          }
        }
      }
    }

    // Adapter Handshake Telemetry & Raw Read-Only AT Probe
    if (elmVersion.isNotBlank() || isConnected) {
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
              Text("ELM327 Handshake", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
              StatusPill(
                text = if (ecuReachable) "ECU ONLINE" else "ADAPTER ONLY",
                dotColor = if (ecuReachable) sem.healthy else sem.warning,
                containerColor = if (ecuReachable) sem.healthyContainer else sem.warningContainer,
                contentColor = if (ecuReachable) sem.onHealthyContainer else sem.onWarningContainer,
              )
            }
            Text("Firmware: ${elmVersion.ifBlank { "--" }}", fontFamily = MonoFontFamily, fontSize = 12.sp)
            Text("Protocol: ${detectedProtocol.ifBlank { "--" }}", fontFamily = MonoFontFamily, fontSize = 12.sp)
            Text(
              "ATRV Voltage: ${adapterVoltage?.let { String.format(java.util.Locale.US, "%.2f V", it) } ?: "--"}",
              fontFamily = MonoFontFamily,
              fontSize = 12.sp,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedTextField(
                value = probeCmdText,
                onValueChange = { probeCmdText = it.uppercase() },
                label = { Text("AT / OBD Probe") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("at_probe_input"),
              )
              Button(
                onClick = { onSendProbe(probeCmdText) },
                modifier = Modifier.height(52.dp).testTag("at_probe_send_button"),
              ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send Probe")
              }
            }
          }
        }
      }
    }

    // ELM327 Communication Log Terminal
    item {
      Surface(
        modifier = Modifier.fillMaxWidth().border(1.dp, sem.panelBorder, RoundedCornerShape(16.dp)),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(strings.commLogsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            IconButton(onClick = onClearLogs) {
              Icon(Icons.Filled.DeleteOutline, contentDescription = strings.clearLogs)
            }
          }
          if (commLogs.isEmpty()) {
            Text(
              text = strings.noLogsYet,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(vertical = 12.dp),
            )
          }
        }
      }
    }

    items(commLogs.asReversed().take(80)) { entry ->
      val color =
        when (entry.direction) {
          LogDirection.TX -> sem.telemetry
          LogDirection.RX -> sem.healthy
          LogDirection.ERROR -> sem.critical
          LogDirection.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
        }
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
      ) {
        Text(
          text = "[${entry.direction.name}] ",
          fontFamily = MonoFontFamily,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          color = color,
        )
        Text(
          text = entry.message,
          fontFamily = MonoFontFamily,
          fontSize = 11.sp,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}

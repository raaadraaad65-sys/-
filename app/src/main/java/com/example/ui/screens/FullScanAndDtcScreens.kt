package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import com.example.obd.decoder.DtcRecord
import com.example.obd.decoder.DtcSeverity
import com.example.obd.decoder.ObdPidCatalog
import com.example.obd.elm327.TransportConnectionState
import com.example.ui.DiagnosticSnapshotState
import com.example.ui.ScanStepStatus
import com.example.ui.components.DemoModeBanner
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalDiagnosticColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun FullScanScreen(
  connectionState: TransportConnectionState,
  isDemoMode: Boolean,
  diagState: DiagnosticSnapshotState,
  onRunFullScan: () -> Unit,
  onSaveSession: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val sem = LocalDiagnosticColors.current
  val isConnected =
    connectionState == TransportConnectionState.CONNECTED ||
      connectionState == TransportConnectionState.DEMO

  LazyColumn(
    modifier = modifier.fillMaxSize().testTag("full_scan_screen"),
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
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(strings.fullScanTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Text(strings.fullScanSubtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
              onClick = onRunFullScan,
              enabled = isConnected && !diagState.fullScanRunning,
              modifier = Modifier.weight(1f).height(48.dp).testTag("run_full_scan_button"),
            ) {
              if (diagState.fullScanRunning) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(strings.scanningInProgress)
              } else {
                Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.runFullScanButton)
              }
            }
            if (diagState.fullScanCompletedOnce && !isDemoMode) {
              OutlinedButton(
                onClick = onSaveSession,
                modifier = Modifier.height(48.dp).testTag("save_scan_session_button"),
              ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.saveButton)
              }
            }
          }
        }
      }
    }

    items(diagState.fullScanSteps) { step ->
      val title =
        when (step.key) {
          "init" -> strings.stepInitElm
          "pids" -> strings.stepDiscoverPids
          "mil" -> strings.stepReadMilReadiness
          "stored" -> strings.stepReadStoredDtc
          "pending" -> strings.stepReadPendingDtc
          "permanent" -> strings.stepReadPermanentDtc
          "freeze" -> strings.stepReadFreezeFrame
          "info" -> strings.stepReadVehicleInfo
          "analysis" -> strings.stepRunAnalysis
          else -> step.key
        }
      Surface(
        modifier = Modifier.fillMaxWidth().border(1.dp, sem.panelBorder.copy(alpha = 0.7f), RoundedCornerShape(12.dp)),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            when (step.status) {
              ScanStepStatus.PENDING -> Icon(Icons.Filled.HourglassTop, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
              ScanStepStatus.RUNNING -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
              ScanStepStatus.DONE -> Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = sem.healthy, modifier = Modifier.size(20.dp))
              ScanStepStatus.SKIPPED -> Icon(Icons.Filled.Error, contentDescription = null, tint = sem.warning, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.bodyLarge)
          }
          if (step.detail.isNotBlank()) {
            Text(step.detail, fontFamily = MonoFontFamily, fontSize = 12.sp, color = sem.telemetry)
          }
        }
      }
    }

    if (diagState.fullScanCompletedOnce) {
      item {
        Surface(
          modifier = Modifier.fillMaxWidth().border(1.dp, sem.telemetry.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
          shape = RoundedCornerShape(16.dp),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(strings.scanSummaryTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("${strings.storedCodesCount}: ${diagState.storedDtcs.size}  |  ${strings.pendingCodesCount}: ${diagState.pendingDtcs.size}  |  Permanent: ${diagState.permanentDtcs.size}")
            Text("${strings.vinLabel}: ${diagState.ecuInfo.vin.ifBlank { strings.notAvailable }}", fontFamily = MonoFontFamily, fontSize = 12.sp)
            Text("Analysis Findings: ${diagState.findings.size}")
          }
        }
      }
    }
  }
}

@Composable
fun FaultCodesScreen(
  language: AppLanguage,
  connectionState: TransportConnectionState,
  isDemoMode: Boolean,
  diagState: DiagnosticSnapshotState,
  vehicleSpeedKmh: Double?,
  onScanDtcs: () -> Unit,
  onClearDtcsConfirmed: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val sem = LocalDiagnosticColors.current
  val isArabic = language == AppLanguage.AR
  val isConnected =
    connectionState == TransportConnectionState.CONNECTED ||
      connectionState == TransportConnectionState.DEMO

  var selectedTab by remember { mutableIntStateOf(0) }
  var showClearDialog by remember { mutableStateOf(false) }
  var confirmParkedChecked by remember { mutableStateOf(false) }

  val tabs =
    listOf(
      "${strings.tabStoredDtc} (${diagState.storedDtcs.size})",
      "${strings.tabPendingDtc} (${diagState.pendingDtcs.size})",
      "${strings.tabPermanentDtc} (${diagState.permanentDtcs.size})",
      strings.tabFreezeFrame,
      strings.tabReadiness,
    )

  Column(modifier = modifier.fillMaxSize().testTag("fault_codes_screen")) {
    if (isDemoMode) {
      DemoModeBanner(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    }

    // Action Bar: Scan & Clear
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Button(
        onClick = onScanDtcs,
        enabled = isConnected && !diagState.isScanningDtc,
        modifier = Modifier.weight(1f).height(48.dp).testTag("scan_dtc_button"),
      ) {
        Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(strings.scanDtcButton)
      }

      Button(
        onClick = {
          confirmParkedChecked = false
          showClearDialog = true
        },
        enabled = isConnected && !diagState.isClearingDtc,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = sem.criticalContainer,
            contentColor = sem.onCriticalContainer,
          ),
        modifier = Modifier.weight(1f).height(48.dp).testTag("clear_faults_button"),
      ) {
        Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(strings.clearFaultsButton, maxLines = 1)
      }
    }

    diagState.lastClearOutcome?.let { outcome ->
      val (msg, bg, fg) =
        when {
          !outcome.commandAccepted -> Triple(outcome.errorDetail ?: strings.clearResultFailed, sem.criticalContainer, sem.onCriticalContainer)
          outcome.afterStoredCount == 0 && outcome.afterPendingCount == 0 ->
            Triple(strings.clearResultSuccess, sem.healthyContainer, sem.onHealthyContainer)
          else -> Triple(strings.clearResultPartial, sem.warningContainer, sem.onWarningContainer)
        }
      Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).testTag("clear_outcome_banner"),
      ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text =
              "$msg (Stored: ${outcome.beforeStoredCount} -> ${outcome.afterStoredCount}, Pending: ${outcome.beforePendingCount} -> ${outcome.afterPendingCount}, Perm: ${outcome.afterPermanentCount})",
            color = fg,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text =
              "RX: ${outcome.rawResponse.ifBlank { "EMPTY" }} • MIL=${outcome.afterMilOn?.let { if (it) "ON" else "OFF" } ?: "N/A"} • Freeze=${if (outcome.freezeFrameCleared) "CLEARED" else "ACTIVE"}",
            color = fg,
            fontFamily = MonoFontFamily,
            fontSize = 11.sp,
          )
        }
      }
    }

    if (diagState.modeVerifications.isNotEmpty()) {
      val orderedModes = listOf("0101", "03", "07", "0A", "02", "04").mapNotNull { diagState.modeVerifications[it] }
      if (orderedModes.isNotEmpty()) {
        var expandVerification by remember { mutableStateOf(false) }
        Surface(
          modifier =
            Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 4.dp)
              .border(1.dp, sem.panelBorder, RoundedCornerShape(10.dp))
              .clickable { expandVerification = !expandVerification }
              .testTag("dtc_adapter_verification_card"),
          color = MaterialTheme.colorScheme.surface,
          shape = RoundedCornerShape(10.dp),
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "${strings.adapterVerificationTitle} (${orderedModes.count { it.verified }}/${orderedModes.size})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
              )
              Icon(
                imageVector = if (expandVerification) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            }
            AnimatedVisibility(visible = expandVerification) {
              Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
                orderedModes.forEach { v ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "M${v.modeCommand}: ${v.rawResponse.ifBlank { v.errorDetail ?: "NO DATA" }}",
                      fontFamily = MonoFontFamily,
                      fontSize = 11.sp,
                      color = if (v.verified) MaterialTheme.colorScheme.onSurface else sem.warning,
                      modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                      text = if (v.verified) strings.verifiedBadge else strings.unverifiedBadge,
                      fontFamily = MonoFontFamily,
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold,
                      color = if (v.verified) sem.healthy else sem.warning,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
      tabs.forEachIndexed { idx, label ->
        Tab(
          selected = selectedTab == idx,
          onClick = { selectedTab = idx },
          text = { Text(label, maxLines = 1) },
          modifier = Modifier.testTag("dtc_tab_$idx"),
        )
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      when (selectedTab) {
        0 -> {
          if (diagState.storedDtcs.isEmpty()) item { EmptyDtcCard(strings.noFaultsFound) }
          else items(diagState.storedDtcs, key = { "stored_${it.code}" }) { DtcDetailCard(it, isArabic) }
        }
        1 -> {
          if (diagState.pendingDtcs.isEmpty()) item { EmptyDtcCard(strings.noFaultsFound) }
          else items(diagState.pendingDtcs, key = { "pending_${it.code}" }) { DtcDetailCard(it, isArabic) }
        }
        2 -> {
          if (diagState.permanentDtcs.isEmpty()) item { EmptyDtcCard(strings.noFaultsFound) }
          else items(diagState.permanentDtcs, key = { "perm_${it.code}" }) { DtcDetailCard(it, isArabic) }
        }
        3 -> {
          val ff = diagState.freezeFrame
          if (ff == null) {
            item { EmptyDtcCard(strings.noFaultsFound) }
          } else {
            item {
              Surface(
                modifier = Modifier.fillMaxWidth().border(1.dp, sem.panelBorder, RoundedCornerShape(14.dp)),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
              ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(
                    text = "Freeze Frame DTC: ${ff.dtcCode ?: strings.notAvailable}",
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = sem.warning,
                  )
                  ff.readings.forEach { (pid, valNum) ->
                    val def = ObdPidCatalog.byPid[pid]
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                      Text(if (isArabic) def?.nameAr ?: pid else def?.nameEn ?: pid, style = MaterialTheme.typography.bodyMedium)
                      Text(
                        "${String.format(java.util.Locale.US, "%.${def?.decimals ?: 2}f", valNum)} ${def?.unit ?: ""}",
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                      )
                    }
                  }
                }
              }
            }
          }
        }
        4 -> {
          val readiness = diagState.milReadiness
          if (readiness == null) {
            item { EmptyDtcCard(strings.notAvailable) }
          } else {
            item {
              Surface(
                modifier = Modifier.fillMaxWidth().border(1.dp, sem.panelBorder, RoundedCornerShape(12.dp)),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                      text = "${strings.milStatusLabel}: ${if (readiness.milOn) strings.milOn else strings.milOff}",
                      fontFamily = MonoFontFamily,
                      fontWeight = FontWeight.Bold,
                      color = if (readiness.milOn) sem.critical else sem.healthy,
                    )
                    Text(
                      text = "ECU DTCs: ${readiness.dtcCountFromMil}",
                      fontFamily = MonoFontFamily,
                      fontSize = 12.sp,
                    )
                  }
                  Text(
                    text = if (readiness.isCompressionIgnition) strings.ignitionTypeDiesel else strings.ignitionTypeSpark,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
            items(readiness.monitors) { mon ->
              Surface(
                modifier = Modifier.fillMaxWidth().border(1.dp, sem.panelBorder, RoundedCornerShape(12.dp)),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(if (isArabic) mon.nameAr else mon.nameEn, style = MaterialTheme.typography.bodyLarge)
                  val (label, dot, bg, fg) =
                    when {
                      !mon.isSupported -> listOf("N/A", MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                      mon.isComplete -> listOf("READY", sem.healthy, sem.healthyContainer, sem.onHealthyContainer)
                      else -> listOf("NOT READY", sem.warning, sem.warningContainer, sem.onWarningContainer)
                    }
                  StatusPill(
                    text = label as String,
                    dotColor = dot as androidx.compose.ui.graphics.Color,
                    containerColor = bg as androidx.compose.ui.graphics.Color,
                    contentColor = fg as androidx.compose.ui.graphics.Color,
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  if (showClearDialog) {
    val speedVerifiedZero = vehicleSpeedKmh != null && vehicleSpeedKmh <= 1.0
    val speedMoving = vehicleSpeedKmh != null && vehicleSpeedKmh > 1.0
    val canConfirm = !speedMoving && (speedVerifiedZero || confirmParkedChecked)

    AlertDialog(
      onDismissRequest = { showClearDialog = false },
      icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = sem.critical) },
      title = { Text(strings.clearWarningTitle) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(strings.clearWarningBody, style = MaterialTheme.typography.bodyMedium)
          Text(strings.clearPermanentNote, style = MaterialTheme.typography.bodyMedium, color = sem.warning)
          Text(
            text =
              "${strings.tabStoredDtc}: ${diagState.storedDtcs.joinToString { it.code }.ifBlank { "0" }}\n${strings.tabPendingDtc}: ${diagState.pendingDtcs.joinToString { it.code }.ifBlank { "0" }}",
            fontFamily = MonoFontFamily,
            fontSize = 12.sp,
          )
          if (speedVerifiedZero) {
            Text(strings.vehicleSpeedVerifyZero, color = sem.healthy, style = MaterialTheme.typography.bodyMedium)
          } else if (vehicleSpeedKmh != null && vehicleSpeedKmh > 1.0) {
            Text(
              text = "${strings.vehicleMovingWarning} (${vehicleSpeedKmh.toInt()} km/h)",
              color = sem.critical,
              style = MaterialTheme.typography.bodyMedium,
            )
          } else {
            Text(strings.vehicleSpeedUnknownConfirm, color = sem.warning, style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
              Checkbox(checked = confirmParkedChecked, onCheckedChange = { confirmParkedChecked = it })
              Text(strings.confirmParkedCheckbox, style = MaterialTheme.typography.bodyMedium)
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showClearDialog = false
            onClearDtcsConfirmed()
          },
          enabled = canConfirm,
          colors = ButtonDefaults.buttonColors(containerColor = sem.critical, contentColor = MaterialTheme.colorScheme.onError),
          modifier = Modifier.testTag("confirm_mode04_clear_button"),
        ) {
          Text(strings.confirmClearButton)
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearDialog = false }) { Text(strings.cancelButton) }
      },
    )
  }
}

@Composable
private fun EmptyDtcCard(message: String) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
    shape = RoundedCornerShape(14.dp),
  ) {
    Text(
      text = message,
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(20.dp),
    )
  }
}

@Composable
private fun DtcDetailCard(dtc: DtcRecord, isArabic: Boolean) {
  val strings = LocalAppStrings.current
  val sem = LocalDiagnosticColors.current
  var expanded by remember { mutableStateOf(false) }

  val sevColor =
    when (dtc.severity) {
      DtcSeverity.CRITICAL -> sem.critical
      DtcSeverity.HIGH -> sem.warning
      DtcSeverity.MODERATE -> sem.telemetry
      DtcSeverity.LOW -> sem.healthy
    }

  Surface(
    modifier =
      Modifier
        .fillMaxWidth()
        .border(1.dp, sevColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
        .clickable { expanded = !expanded },
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(14.dp),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Surface(color = sevColor.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
            Text(
              text = dtc.code,
              fontFamily = MonoFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = 15.sp,
              color = sevColor,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
          Text(
            text = dtc.severity.name,
            style = MaterialTheme.typography.labelSmall,
            color = sevColor,
          )
        }
        Icon(
          imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
          contentDescription = null,
        )
      }

      Text(
        text = if (isArabic) dtc.titleAr else dtc.titleEn,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        text = if (isArabic) dtc.titleEn else dtc.titleAr,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      AnimatedVisibility(visible = expanded) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
          DetailRow(strings.causesLabel, if (isArabic) dtc.causesAr else dtc.causesEn)
          DetailRow(strings.symptomsLabel, if (isArabic) dtc.symptomsAr else dtc.symptomsEn)
          DetailRow(strings.instructionsLabel, if (isArabic) dtc.instructionsAr else dtc.instructionsEn)
          DetailRow(strings.repairChecksLabel, if (isArabic) dtc.repairChecksAr else dtc.repairChecksEn)
        }
      }
    }
  }
}

@Composable
private fun DetailRow(label: String, body: String) {
  Column {
    Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    Text(body, style = MaterialTheme.typography.bodyMedium)
  }
}

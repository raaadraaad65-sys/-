package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.stringsFor
import com.example.ui.AutoDoctorViewModel
import com.example.ui.navigation.AppScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DiagnosticHistoryScreen
import com.example.ui.screens.EngineAnalysisScreen
import com.example.ui.screens.FaultCodesScreen
import com.example.ui.screens.FuelConsumptionScreen
import com.example.ui.screens.FullScanScreen
import com.example.ui.screens.LiveDataScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VehicleConnectionScreen
import com.example.ui.screens.VehicleInfoScreen
import com.example.ui.theme.AutoDoctorTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent { AutoDoctorRoot() }
  }
}

private data class NavDestinationMeta(
  val screen: AppScreen,
  val label: String,
  val icon: ImageVector,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoDoctorRoot(vm: AutoDoctorViewModel = viewModel()) {
  val settings by vm.settings.collectAsStateWithLifecycle()
  val context = androidx.compose.ui.platform.LocalContext.current
  val wifiState by vm.wifiState.collectAsStateWithLifecycle()
  val connectionState by vm.connectionState.collectAsStateWithLifecycle()
  val isDemoMode by vm.isDemoMode.collectAsStateWithLifecycle()
  val commLogs by vm.commLogs.collectAsStateWithLifecycle()
  val lastError by vm.lastError.collectAsStateWithLifecycle()
  val supportedPids by vm.supportedPids.collectAsStateWithLifecycle()
  val detectedProtocol by vm.detectedProtocol.collectAsStateWithLifecycle()
  val elmVersion by vm.elmVersion.collectAsStateWithLifecycle()
  val adapterVoltage by vm.adapterVoltage.collectAsStateWithLifecycle()
  val ecuReachable by vm.ecuReachable.collectAsStateWithLifecycle()
  val sensorStats by vm.sensorStats.collectAsStateWithLifecycle()
  val sensorHistory by vm.sensorHistory.collectAsStateWithLifecycle()
  val isLivePolling by vm.isLivePolling.collectAsStateWithLifecycle()
  val diagState by vm.diagState.collectAsStateWithLifecycle()
  val fuelState by vm.fuelState.collectAsStateWithLifecycle()
  val vehicles by vm.vehicles.collectAsStateWithLifecycle()
  val activeVehicle by vm.activeVehicle.collectAsStateWithLifecycle()
  val diagnosticSessions by vm.diagnosticSessions.collectAsStateWithLifecycle()
  val fuelTests by vm.fuelTests.collectAsStateWithLifecycle()
  val statusBanner by vm.statusBannerMessage.collectAsStateWithLifecycle()
  val lastGeneratedReport by vm.lastGeneratedReport.collectAsStateWithLifecycle()

  val strings = stringsFor(settings.language)
  val isArabic = settings.language == AppLanguage.AR

  AutoDoctorTheme(darkTheme = settings.darkTheme, isArabic = isArabic) {
    CompositionLocalProvider(LocalAppStrings provides strings) {
      val navController = rememberNavController()
      val backStackEntry by navController.currentBackStackEntryAsState()
      val currentRoute = backStackEntry?.destination?.route ?: AppScreen.DASHBOARD.route
      val currentScreen =
        AppScreen.entries.firstOrNull { it.route == currentRoute } ?: AppScreen.DASHBOARD

      val drawerState = rememberDrawerState(DrawerValue.Closed)
      val scope = rememberCoroutineScope()
      val snackbarHostState = remember { SnackbarHostState() }

      LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
          snackbarHostState.showSnackbar(msg)
          vm.clearBannerMessage()
        }
      }

      fun navigateTo(screen: AppScreen) {
        if (currentScreen != screen) {
          navController.navigate(screen.route) {
            popUpTo(AppScreen.DASHBOARD.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
          }
        }
      }

      val allDestinations =
        listOf(
          NavDestinationMeta(AppScreen.DASHBOARD, strings.navDashboard, Icons.Filled.Dashboard),
          NavDestinationMeta(AppScreen.CONNECTION, strings.navConnect, Icons.Filled.Wifi),
          NavDestinationMeta(AppScreen.FULL_SCAN, strings.navScan, Icons.Filled.Radar),
          NavDestinationMeta(AppScreen.FAULT_CODES, strings.navDtc, Icons.Filled.Warning),
          NavDestinationMeta(AppScreen.LIVE_DATA, strings.navLiveData, Icons.Filled.Speed),
          NavDestinationMeta(AppScreen.FUEL_TEST, strings.navFuel, Icons.Filled.LocalGasStation),
          NavDestinationMeta(AppScreen.ENGINE_ANALYSIS, strings.navEngineAnalysis, Icons.Filled.Analytics),
          NavDestinationMeta(AppScreen.VEHICLE_INFO, strings.navVehicleInfo, Icons.Filled.DirectionsCar),
          NavDestinationMeta(AppScreen.HISTORY, strings.navHistory, Icons.Filled.History),
          NavDestinationMeta(AppScreen.REPORTS, strings.navReports, Icons.Filled.Assessment),
          NavDestinationMeta(AppScreen.SETTINGS, strings.navSettings, Icons.Filled.Settings),
        )

      val bottomDestinations =
        listOf(
          allDestinations[0], // Dashboard
          allDestinations[1], // Connection
          allDestinations[3], // Fault Codes
          allDestinations[4], // Live Data
          allDestinations[5], // Fuel Test
        )

      val screenTitle = allDestinations.firstOrNull { it.screen == currentScreen }?.label ?: strings.appName

      ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
          ModalDrawerSheet {
            Text(
              text = strings.appName,
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            )
            allDestinations.forEach { dest ->
              NavigationDrawerItem(
                icon = { Icon(dest.icon, contentDescription = dest.label) },
                label = { Text(dest.label) },
                selected = currentScreen == dest.screen,
                onClick = {
                  scope.launch { drawerState.close() }
                  navigateTo(dest.screen)
                },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
              )
            }
          }
        },
      ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
          val isExpanded = maxWidth >= 700.dp

          Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
              TopAppBar(
                colors =
                  TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                  ),
                navigationIcon = {
                  if (currentScreen != AppScreen.DASHBOARD) {
                    IconButton(onClick = { navController.popBackStack() }) {
                      Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                  } else {
                    IconButton(
                      onClick = { scope.launch { drawerState.open() } },
                      modifier = Modifier.testTag("open_drawer_button"),
                    ) {
                      Icon(Icons.Filled.Menu, contentDescription = strings.moreTools)
                    }
                  }
                },
                title = {
                  Text(
                    text = screenTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleLarge,
                  )
                },
                actions = {
                  TextButton(
                    onClick = {
                      val nextLang = if (isArabic) AppLanguage.EN else AppLanguage.AR
                      vm.setLanguage(nextLang)
                    },
                    modifier = Modifier.testTag("topbar_language_toggle"),
                  ) {
                    Icon(Icons.Filled.Translate, contentDescription = strings.languageLabel)
                    Spacer(Modifier.width(4.dp))
                    Text(if (isArabic) "EN" else "عربي")
                  }
                },
              )
            },
            bottomBar = {
              if (!isExpanded) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                  bottomDestinations.forEach { dest ->
                    NavigationBarItem(
                      selected = currentScreen == dest.screen,
                      onClick = { navigateTo(dest.screen) },
                      icon = { Icon(dest.icon, contentDescription = dest.label) },
                      label = { Text(dest.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                      modifier = Modifier.testTag("bottom_nav_${dest.screen.route}"),
                    )
                  }
                }
              }
            },
          ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
              if (isExpanded) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                  bottomDestinations.forEach { dest ->
                    NavigationRailItem(
                      selected = currentScreen == dest.screen,
                      onClick = { navigateTo(dest.screen) },
                      icon = { Icon(dest.icon, contentDescription = dest.label) },
                      label = { Text(dest.label, maxLines = 1) },
                    )
                  }
                  NavigationRailItem(
                    selected = false,
                    onClick = { scope.launch { drawerState.open() } },
                    icon = { Icon(Icons.Filled.Menu, contentDescription = strings.moreTools) },
                    label = { Text(strings.moreTools, maxLines = 1) },
                  )
                }
              }

              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                NavHost(
                  navController = navController,
                  startDestination = AppScreen.DASHBOARD.route,
                  modifier = Modifier.widthIn(max = 880.dp).fillMaxSize(),
                ) {
                  composable(AppScreen.DASHBOARD.route) {
                    DashboardScreen(
                      language = settings.language,
                      connectionState = connectionState,
                      isDemoMode = isDemoMode,
                      detectedProtocol = detectedProtocol,
                      supportedPids = supportedPids,
                      activeVehicle = activeVehicle,
                      sensorStats = sensorStats,
                      diagState = diagState,
                      onNavigate = ::navigateTo,
                      onRunFullScan = { vm.runFullDiagnosticScan() },
                    )
                  }
                  composable(AppScreen.CONNECTION.route) {
                    VehicleConnectionScreen(
                      settings = settings,
                      wifiState = wifiState,
                      connectionState = connectionState,
                      isDemoMode = isDemoMode,
                      elmVersion = elmVersion,
                      detectedProtocol = detectedProtocol,
                      adapterVoltage = adapterVoltage,
                      ecuReachable = ecuReachable,
                      lastError = lastError,
                      commLogs = commLogs,
                      requiresRuntimeLocalNetPerm = vm.wifiBinder.requiresRuntimeLocalNetworkPermission(),
                      onOpenWifiSettings = {
                        runCatching { context.startActivity(vm.wifiBinder.createWifiSettingsIntent()) }
                      },
                      onRefreshWifiAndPerm = {
                        vm.wifiBinder.refreshPermissionStatus()
                        vm.wifiBinder.refreshState()
                      },
                      onConnectReal = vm::connectRealAdapter,
                      onDisconnect = vm::disconnectAdapter,
                      onStartDemo = vm::startDemoMode,
                      onSendProbe = vm::sendSafeProbeCommand,
                      onClearLogs = vm::clearLogs,
                    )
                  }
                  composable(AppScreen.FULL_SCAN.route) {
                    FullScanScreen(
                      connectionState = connectionState,
                      isDemoMode = isDemoMode,
                      diagState = diagState,
                      onRunFullScan = vm::runFullDiagnosticScan,
                      onSaveSession = { vm.saveCurrentDiagnosticSession(isArabic) },
                    )
                  }
                  composable(AppScreen.FAULT_CODES.route) {
                    FaultCodesScreen(
                      language = settings.language,
                      connectionState = connectionState,
                      isDemoMode = isDemoMode,
                      diagState = diagState,
                      vehicleSpeedKmh = sensorStats["010D"]?.current,
                      onScanDtcs = vm::scanDtcsOnly,
                      onClearDtcsConfirmed = vm::clearDtcs,
                    )
                  }
                  composable(AppScreen.LIVE_DATA.route) {
                    LiveDataScreen(
                      language = settings.language,
                      connectionState = connectionState,
                      isDemoMode = isDemoMode,
                      isPolling = isLivePolling,
                      selectedPids = settings.selectedLivePids,
                      supportedPids = supportedPids,
                      sensorStats = sensorStats,
                      sensorHistory = sensorHistory,
                      onStartPolling = vm::startLivePolling,
                      onPausePolling = vm::pauseLivePolling,
                      onResetStats = vm::resetLiveStats,
                      onUpdateSelectedPids = vm::updateSelectedLivePids,
                      onExportCsv = { vm.exportLiveCsvAndSave(isArabic) },
                    )
                  }
                  composable(AppScreen.FUEL_TEST.route) {
                    FuelConsumptionScreen(
                      settings = settings,
                      connectionState = connectionState,
                      isDemoMode = isDemoMode,
                      fuelState = fuelState,
                      sensorStats = sensorStats,
                      onUpdateFuelConfig = vm::updateFuelConfig,
                      onStartFuelTest = vm::startFuelTest,
                      onStopFuelTest = vm::stopFuelTest,
                      onToggleAcMarker = vm::toggleFuelAcMarker,
                      onSaveFuelTest = { vm.saveFuelTest(isArabic) },
                    )
                  }
                  composable(AppScreen.ENGINE_ANALYSIS.route) {
                    EngineAnalysisScreen(
                      language = settings.language,
                      isDemoMode = isDemoMode,
                      findings = diagState.findings,
                      onRunAnalysis = vm::runEngineHealthAnalysis,
                    )
                  }
                  composable(AppScreen.VEHICLE_INFO.route) {
                    VehicleInfoScreen(
                      language = settings.language,
                      connectionState = connectionState,
                      isDemoMode = isDemoMode,
                      ecuInfo = diagState.ecuInfo,
                      detectedProtocol = detectedProtocol,
                      vehicles = vehicles,
                      onReadVehicleInfo = vm::readVehicleInfoOnly,
                      onSaveProfile = vm::saveVehicleProfile,
                      onSetActiveVehicle = vm::setActiveVehicle,
                      onDeleteVehicle = vm::deleteVehicle,
                    )
                  }
                  composable(AppScreen.HISTORY.route) {
                    DiagnosticHistoryScreen(
                      sessions = diagnosticSessions,
                      fuelTests = fuelTests,
                      onUpdateNotes = vm::updateSessionNotes,
                      onDeleteSession = vm::deleteSession,
                      onDeleteFuelTest = vm::deleteFuelTest,
                      onGeneratePdfForSession = { s ->
                        vm.generatePdfReport(s)
                        navigateTo(AppScreen.REPORTS)
                      },
                    )
                  }
                  composable(AppScreen.REPORTS.route) {
                    ReportsScreen(
                      lastReport = lastGeneratedReport,
                      onGeneratePdf = { vm.generatePdfReport(null) },
                      onGenerateCsv = vm::generateCsvReport,
                      onExportBackupJson = vm::exportBackupJson,
                      onRestoreBackupJson = { json -> vm.restoreBackupJson(json, isArabic) },
                    )
                  }
                  composable(AppScreen.SETTINGS.route) {
                    SettingsScreen(
                      settings = settings,
                      onSetDarkTheme = vm::setDarkTheme,
                      onSetLanguage = vm::setLanguage,
                      onUpdateAdapter = vm::updateAdapterSettings,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

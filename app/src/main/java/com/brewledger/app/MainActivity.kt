package com.brewledger.app

import android.Manifest
import android.accounts.AccountManager
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.core.content.ContextCompat
import com.brewledger.app.alerts.BrewTimerForegroundService
import com.brewledger.app.ui.i18n.BeanLocalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.brewledger.app.alerts.AlertSettings
import com.brewledger.app.alerts.BrewAlertEngine
import com.brewledger.app.data.BrewMode
import com.brewledger.app.data.NextDialInPreferences
import com.brewledger.app.data.NextDialInTip
import com.brewledger.app.data.SavedPourStep
import com.brewledger.app.sync.GoogleAuthManager
import com.brewledger.app.sync.GoogleAuthResult
import com.brewledger.app.sync.SyncStatus
import com.brewledger.app.ui.BrewLedgerViewModel
import com.brewledger.app.ui.components.PortafilterIcon
import com.brewledger.app.ui.i18n.AppLanguage
import com.brewledger.app.ui.i18n.LocalStrings
import com.brewledger.app.ui.i18n.brewModeLabel
import com.brewledger.app.ui.i18n.stringsForLanguage
import com.brewledger.app.ui.screens.BaristaGuideScreen
import com.brewledger.app.ui.screens.BeansAndGearScreen
import com.brewledger.app.ui.screens.BrewTrackerScreen
import com.brewledger.app.ui.screens.GoogleSyncSheet
import com.brewledger.app.ui.screens.LedgerHistoryScreen
import com.brewledger.app.ui.theme.BrewLedgerTheme
import com.brewledger.app.ui.theme.DialedInGreen
import com.brewledger.app.ui.theme.ExtractionOverColor
import com.brewledger.app.ui.theme.ExtractionUnderColor
import com.brewledger.app.update.AppUpdateManager
import com.brewledger.app.update.AppUpdateUiState
import com.brewledger.app.update.UpdateCheckResult
import kotlinx.coroutines.launch

enum class BrewTab(val label: String, val icon: ImageVector) {
    BREW("Brew", Icons.Filled.Timer),
    LEDGER("Log", Icons.Filled.History),
    BEANS("Beans", com.brewledger.app.ui.components.CoffeeBeansIcon),
    GUIDE("Settings", androidx.compose.material.icons.Icons.Filled.Settings)
}

class MainActivity : ComponentActivity() {
    private val finishBrewSignal = MutableStateFlow(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        enableEdgeToEdge()
        val app = application as BrewLedgerApplication
        setContent {
            val systemDark = isSystemInDarkTheme()
            var darkThemeOverride by rememberSaveable { mutableStateOf<Boolean?>(null) }
            val useDarkTheme = darkThemeOverride ?: systemDark
            var appLanguage by remember { mutableStateOf(app.languagePreferences.load()) }
            var alertSettings by remember { mutableStateOf(app.alertPreferences.load()) }
            var customPourSchedule by remember { mutableStateOf(app.pourSchedulePreferences.loadCustomSchedule()) }

            CompositionLocalProvider(LocalStrings provides stringsForLanguage(appLanguage)) {
                BrewLedgerTheme(darkTheme = useDarkTheme) {
                    val viewModel: BrewLedgerViewModel = viewModel(
                        factory = BrewLedgerViewModel.Factory(
                            repository = app.repository,
                            syncConfigStore = app.syncPreferences,
                            syncEngine = app.sheetsSyncEngine,
                            syncScheduler = app.syncScheduler,
                            meticulousConfigStore = app.meticulousPreferences,
                            meticulousApiClient = app.meticulousApiClient,
                            meticulousDiscovery = app.meticulousNsdDiscovery,
                            meticulousMonitor = app.meticulousLiveMonitor,
                            brewModeStore = app.brewModePreferences,
                            localBackupManager = app.localBackupManager,
                            metProfilesClient = app.metProfilesClient
                        )
                    )
                    BrewLedgerApp(
                        viewModel = viewModel,
                        googleAuthManager = app.googleAuthManager,
                        updateManager = app.updateManager,
                        alertEngine = app.alertEngine,
                        nextDialInPreferences = app.nextDialInPreferences,
                        bagScanCoordinator = app.coffeeBagScanCoordinator,
                        finishBrewSignal = finishBrewSignal,
                        alertSettings = alertSettings,
                        onUpdateAlertSettings = { updated ->
                            val justEnabledSound = !alertSettings.soundEnabled && updated.soundEnabled
                            alertSettings = updated
                            app.alertPreferences.save(updated)
                            if (justEnabledSound) {
                                app.alertEngine.playPreviewChime()
                            }
                        },
                        customPourSchedule = customPourSchedule,
                        onSavePourSchedule = { steps ->
                            app.pourSchedulePreferences.saveCustomSchedule(steps)
                            customPourSchedule = app.pourSchedulePreferences.loadCustomSchedule()
                            customPourSchedule?.let { viewModel.updatePourCount(it.size) }
                        },
                        onResetPourSchedule = {
                            app.pourSchedulePreferences.clearCustomSchedule()
                            customPourSchedule = null
                            viewModel.updatePourCount(5)
                        },
                        currentLanguage = appLanguage,
                        onSelectLanguage = { selected ->
                            appLanguage = selected
                            app.languagePreferences.save(selected)
                        },
                        onReloadPreferences = {
                            appLanguage = app.languagePreferences.load()
                            alertSettings = app.alertPreferences.load()
                            customPourSchedule = app.pourSchedulePreferences.loadCustomSchedule()
                        },
                        isDarkTheme = useDarkTheme,
                        onToggleTheme = { darkThemeOverride = !useDarkTheme }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(BrewTimerForegroundService.EXTRA_FINISH_BREW, false) == true) {
            intent.removeExtra(BrewTimerForegroundService.EXTRA_FINISH_BREW)
            finishBrewSignal.value += 1
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrewLedgerApp(
    viewModel: BrewLedgerViewModel,
    googleAuthManager: GoogleAuthManager,
    updateManager: AppUpdateManager,
    alertEngine: BrewAlertEngine,
    nextDialInPreferences: NextDialInPreferences,
    bagScanCoordinator: com.brewledger.app.scanner.CoffeeBagScanCoordinator,
    finishBrewSignal: StateFlow<Int>,
    alertSettings: AlertSettings,
    onUpdateAlertSettings: (AlertSettings) -> Unit,
    customPourSchedule: List<SavedPourStep>?,
    onSavePourSchedule: (List<SavedPourStep>) -> Unit,
    onResetPourSchedule: () -> Unit,
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onReloadPreferences: () -> Unit,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val strings = LocalStrings.current
    var selectedTab by rememberSaveable { mutableStateOf(BrewTab.BREW) }
    var settingsSubTab by rememberSaveable { mutableStateOf(0) } // 0 = Gear & Setup, 1 = Guide
    var scrollToPourScheduleTrigger by remember { mutableStateOf(0) }
    var tipVersion by remember { mutableStateOf(0) }
    var showSyncSheet by rememberSaveable { mutableStateOf(false) }
    var updateState by remember { mutableStateOf<AppUpdateUiState>(AppUpdateUiState.Idle) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    fun checkForUpdates(silent: Boolean) {
        coroutineScope.launch {
            if (!silent) {
                updateState = AppUpdateUiState.Checking
            }
            when (val result = updateManager.checkForUpdate(BuildConfig.VERSION_NAME)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    updateState = AppUpdateUiState.Available(result.info)
                    showUpdateDialog = true
                }
                is UpdateCheckResult.UpToDate -> {
                    if (!silent) {
                        updateState = AppUpdateUiState.UpToDate
                    }
                }
                is UpdateCheckResult.Error -> {
                    if (!silent) {
                        updateState = AppUpdateUiState.Error(result.message)
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        checkForUpdates(silent = true)
    }

    val activeBeans by viewModel.activeBeans.collectAsStateWithLifecycle()
    val allBeans by viewModel.allBeans.collectAsStateWithLifecycle()
    val equipment by viewModel.equipment.collectAsStateWithLifecycle()
    val allBrews by viewModel.allBrews.collectAsStateWithLifecycle()
    val filteredBrews by viewModel.filteredBrews.collectAsStateWithLifecycle()
    val activeBrew by viewModel.activeBrew.collectAsStateWithLifecycle()
    val finishBrewCount by finishBrewSignal.collectAsStateWithLifecycle()

    // Notification tap -> Finish Brew & jump straight to Step 2 Evaluation
    LaunchedEffect(finishBrewCount) {
        if (finishBrewCount > 0) {
            BrewTimerForegroundService.stop(context)
            selectedTab = BrewTab.BREW
            viewModel.goToEvaluation()
        }
    }

    // Keep brew timer alerts (chimes, voice, haptics) & completion notification alive in background
    LaunchedEffect(activeBrew.isTimerRunning) {
        if (activeBrew.isTimerRunning) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            val beanNameRaw = activeBeans.firstOrNull { it.id == activeBrew.selectedBeanId }?.name
                ?: activeBrew.customCoffeeName
            val localizedBeanName = BeanLocalizer.localizeCoffeeName(beanNameRaw, currentLanguage)
            BrewTimerForegroundService.start(
                context = context,
                mode = activeBrew.brewMode,
                beanName = localizedBeanName,
                elapsedOffsetMs = activeBrew.timerElapsedMillis,
                yieldGrams = activeBrew.yieldGrams,
                pourCount = activeBrew.pourCount,
                bloomSec = activeBrew.preInfusionSeconds,
                targetMaxSec = if (activeBrew.brewMode == BrewMode.FILTER) 180.0 else activeBrew.targetMaxSec,
                phase = activeBrew.timerPhase
            )
        } else {
            BrewTimerForegroundService.stop(context)
        }
    }

    LaunchedEffect(activeBrew.timerPhase, activeBrew.isTimerRunning) {
        if (activeBrew.isTimerRunning) {
            BrewTimerForegroundService.updatePhase(context, activeBrew.timerPhase)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.brewCompletedEvents.collect { evt ->
            BrewTimerForegroundService.notifyBrewCompleted(
                context = context,
                mode = evt.mode,
                beanName = evt.beanName,
                summary = evt.summary,
                language = currentLanguage
            )
        }
    }
    val ledgerState by viewModel.ledgerState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val syncConfig by viewModel.syncConfig.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val isBackupBusy by viewModel.isBackupBusy.collectAsStateWithLifecycle()
    val pendingRestoreBackup by viewModel.pendingRestoreBackup.collectAsStateWithLifecycle()
    val preferencesRestoredSignal by viewModel.preferencesRestoredSignal.collectAsStateWithLifecycle()
    val meticulousConfig by viewModel.meticulousConfig.collectAsStateWithLifecycle()
    val meticulousLiveState by viewModel.meticulousLiveState.collectAsStateWithLifecycle()
    val discoveredMachines by viewModel.discoveredMachines.collectAsStateWithLifecycle()
    val isScanningMachines by viewModel.isScanningMachines.collectAsStateWithLifecycle()
    val meticulousHistory by viewModel.meticulousHistory.collectAsStateWithLifecycle()
    val meticulousPourOverHistory by viewModel.meticulousPourOverHistory.collectAsStateWithLifecycle()
    val filterAutoStartArmed by viewModel.filterAutoStartArmed.collectAsStateWithLifecycle()
    val meticulousShotPrepActive by viewModel.meticulousShotPrepActive.collectAsStateWithLifecycle()
    val meticulousAutoBrewArmed by viewModel.meticulousAutoBrewArmed.collectAsStateWithLifecycle()
    val importedMeticulousShotIds by viewModel.importedMeticulousShotIds.collectAsStateWithLifecycle()
    val isLoadingMeticulous by viewModel.isLoadingMeticulous.collectAsStateWithLifecycle()
    val meticulousTestMessage by viewModel.meticulousTestMessage.collectAsStateWithLifecycle()
    val shotProfiles by viewModel.shotProfiles.collectAsStateWithLifecycle()
    var showMeticulousImportSheet by rememberSaveable { mutableStateOf(false) }

    // Meticulous Preheat Foreground Notification: live chamber temp progress + ready chime/alert
    var preheatNotifStarted by remember { mutableStateOf(false) }
    var preheatReadyNotified by remember { mutableStateOf(false) }
    var lastPreheatTempBucket by remember { mutableStateOf(-1) }

    LaunchedEffect(
        meticulousShotPrepActive,
        meticulousAutoBrewArmed,
        activeBrew.isTimerRunning,
        meticulousLiveState.status,
        meticulousLiveState.temperatureC,
        meticulousLiveState.machineState,
        meticulousLiveState.stageName,
        meticulousLiveState.activeProfileName,
        activeBrew.selectedProfileName,
        activeBrew.temperatureCelsius
    ) {
        val isExtracting = meticulousLiveState.status == com.brewledger.app.meticulous.MeticulousConnectionStatus.EXTRACTING
        if ((meticulousShotPrepActive || meticulousAutoBrewArmed) && !activeBrew.isTimerRunning) {
            if (!preheatNotifStarted &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            val profileName = meticulousLiveState.activeProfileName.ifBlank { activeBrew.selectedProfileName }
            val targetTemp = meticulousLiveState.targetTempC ?: activeBrew.temperatureCelsius
            val currentTemp = meticulousLiveState.temperatureC
            val mState = meticulousLiveState.machineState.lowercase(java.util.Locale.ROOT)
            val sName = meticulousLiveState.stageName.lowercase(java.util.Locale.ROOT)
            val isReady = mState.contains("click") || mState.contains("ready") ||
                sName.contains("click") || sName.contains("ready") ||
                (currentTemp > 1.0 && currentTemp >= targetTemp - 1.0)
            val tempBucket = (currentTemp * 2.0).toInt() // 0.5°C granularity

            if (!preheatNotifStarted) {
                preheatNotifStarted = true
                lastPreheatTempBucket = tempBucket
                if (isReady) {
                    preheatReadyNotified = true
                    BrewTimerForegroundService.notifyPreheatReady(
                        context = context,
                        profileName = profileName,
                        currentTempC = currentTemp,
                        targetTempC = targetTemp,
                        autoBrewArmed = meticulousAutoBrewArmed,
                        yieldGrams = activeBrew.yieldGrams
                    )
                } else {
                    BrewTimerForegroundService.startPreheat(
                        context = context,
                        profileName = profileName,
                        currentTempC = currentTemp,
                        targetTempC = targetTemp,
                        isReady = false,
                        autoBrewArmed = meticulousAutoBrewArmed,
                        yieldGrams = activeBrew.yieldGrams
                    )
                }
            } else if (isReady && !preheatReadyNotified) {
                preheatReadyNotified = true
                lastPreheatTempBucket = tempBucket
                BrewTimerForegroundService.notifyPreheatReady(
                    context = context,
                    profileName = profileName,
                    currentTempC = currentTemp,
                    targetTempC = targetTemp,
                        autoBrewArmed = meticulousAutoBrewArmed,
                        yieldGrams = activeBrew.yieldGrams
                )
            } else if (tempBucket != lastPreheatTempBucket) {
                lastPreheatTempBucket = tempBucket
                BrewTimerForegroundService.updatePreheat(
                    context = context,
                    profileName = profileName,
                    currentTempC = currentTemp,
                    targetTempC = targetTemp,
                    isReady = isReady,
                    autoBrewArmed = meticulousAutoBrewArmed,
                        yieldGrams = activeBrew.yieldGrams
                )
            }
        } else if (preheatNotifStarted) {
            preheatNotifStarted = false
            preheatReadyNotified = false
            lastPreheatTempBucket = -1
            BrewTimerForegroundService.stopPreheat(context)
        }
    }

    LaunchedEffect(preferencesRestoredSignal) {
        if (preferencesRestoredSignal > 0) {
            onReloadPreferences()
            tipVersion += 1
        }
    }

    fun backupDateStamp(): String =
        java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ISO_LOCAL_DATE)

    val createJsonBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupJson(BuildConfig.VERSION_NAME) { payload ->
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    }
                    viewModel.showMessage(
                        if (currentLanguage == AppLanguage.FRENCH) "Sauvegarde JSON enregistrée"
                        else if (currentLanguage == AppLanguage.CHINESE) "JSON 备份已保存"
                        else "JSON backup saved"
                    )
                } catch (e: Exception) {
                    viewModel.showMessage("Failed to save JSON backup: ${e.message ?: "unknown error"}")
                }
            }
        }
    }

    val openJsonBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val rawText = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                if (!rawText.isNullOrBlank()) {
                    viewModel.prepareJsonRestore(rawText)
                } else {
                    viewModel.showMessage("Selected backup file was empty.")
                }
            } catch (e: Exception) {
                viewModel.showMessage("Failed to read JSON backup: ${e.message ?: "unknown error"}")
            }
        }
    }

    val createBrewsCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBrewsCsv { csv ->
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    }
                    viewModel.showMessage(
                        if (currentLanguage == AppLanguage.FRENCH) "Journal CSV enregistré"
                        else if (currentLanguage == AppLanguage.CHINESE) "冲煮记录 CSV 已保存"
                        else "Brews CSV exported"
                    )
                } catch (e: Exception) {
                    viewModel.showMessage("Failed to export brews CSV: ${e.message ?: "unknown error"}")
                }
            }
        }
    }

    val createBeansCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBeansCsv { csv ->
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    }
                    viewModel.showMessage(
                        if (currentLanguage == AppLanguage.FRENCH) "Liste des cafés CSV enregistrée"
                        else if (currentLanguage == AppLanguage.CHINESE) "咖啡豆 CSV 已保存"
                        else "Beans CSV exported"
                    )
                } catch (e: Exception) {
                    viewModel.showMessage("Failed to export beans CSV: ${e.message ?: "unknown error"}")
                }
            }
        }
    }

    val openBrewsCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val rawText = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                if (!rawText.isNullOrBlank()) {
                    viewModel.importBrewsCsv(rawText)
                } else {
                    viewModel.showMessage("Selected CSV file was empty.")
                }
            } catch (e: Exception) {
                viewModel.showMessage("Failed to read CSV file: ${e.message ?: "unknown error"}")
            }
        }
    }

    val shotFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val rawText = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                if (!rawText.isNullOrBlank()) {
                    viewModel.importMeticulousShotFile(rawText, loadIntoBrewInstead = false)
                } else {
                    viewModel.reportSyncError("Selected file was empty.")
                }
            } catch (e: Exception) {
                viewModel.reportSyncError("Failed to read shot file: ${e.message ?: "unknown error"}")
            }
        }
    }

    val profileFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val rawText = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                if (!rawText.isNullOrBlank()) {
                    viewModel.importLocalMeticulousProfileFile(
                        rawJson = rawText,
                        pushToMachine = meticulousConfig.baseUrl.isNotBlank()
                    )
                } else {
                    viewModel.reportSyncError("Selected file was empty.")
                }
            } catch (e: Exception) {
                viewModel.reportSyncError("Failed to read profile file: ${e.message ?: "unknown error"}")
            }
        }
    }

    var pendingGoogleAccountEmail by remember { mutableStateOf<String?>(null) }

    val authConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        val chosenEmail = pendingGoogleAccountEmail ?: syncConfig.accountEmail
        pendingGoogleAccountEmail = null
        if (activityResult.resultCode == Activity.RESULT_OK) {
            when (val res = googleAuthManager.handleAuthorizationResultIntent(activityResult.data)) {
                is GoogleAuthResult.Authorized -> viewModel.enableAutoSyncAfterAuth(chosenEmail)
                is GoogleAuthResult.Error -> viewModel.reportSyncError(res.message)
                is GoogleAuthResult.NeedsConsent -> viewModel.reportSyncError("Additional Google consent required.")
            }
        } else {
            viewModel.reportSyncError("Google Sheets authorization was cancelled.")
        }
    }

    fun authorizeGoogleAccount(accountEmail: String?) {
        pendingGoogleAccountEmail = accountEmail
        coroutineScope.launch {
            when (val res = googleAuthManager.requestAuthorization(accountEmail)) {
                is GoogleAuthResult.Authorized -> {
                    pendingGoogleAccountEmail = null
                    viewModel.enableAutoSyncAfterAuth(accountEmail)
                }
                is GoogleAuthResult.NeedsConsent -> {
                    val req = IntentSenderRequest.Builder(res.pendingIntent.intentSender).build()
                    authConsentLauncher.launch(req)
                }
                is GoogleAuthResult.Error -> {
                    pendingGoogleAccountEmail = null
                    viewModel.reportSyncError(res.message)
                }
            }
        }
    }

    val googleAccountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
        if (activityResult.resultCode == Activity.RESULT_OK) {
            val selectedEmail = activityResult.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            if (!selectedEmail.isNullOrBlank()) {
                authorizeGoogleAccount(selectedEmail)
            } else {
                viewModel.reportSyncError("No Google account selected.")
            }
        } else {
            // User cancelled account picker — do not overwrite existing error/status
        }
    }

    fun startGoogleAuthFlow(forceAccountPicker: Boolean = false) {
        val currentEmail = syncConfig.accountEmail
        if (forceAccountPicker || currentEmail.isNullOrBlank()) {
            try {
                googleAccountPickerLauncher.launch(
                    googleAuthManager.createAccountPickerIntent(currentEmail)
                )
            } catch (_: Exception) {
                authorizeGoogleAccount(currentEmail)
            }
        } else {
            authorizeGoogleAccount(currentEmail)
        }
    }

    var isAppResumed by remember {
        mutableStateOf(
            lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
        )
    }
    var showQuickCoffeeShopSheet by rememberSaveable { mutableStateOf(false) }
    var lastCrashLog by remember {
        mutableStateOf((context.applicationContext as? BrewLedgerApplication)?.consumeLastCrashLog())
    }

    if (!lastCrashLog.isNullOrBlank()) {
        AlertDialog(
            onDismissRequest = { lastCrashLog = null },
            title = { Text("Previous Crash Log") },
            text = {
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(
                        text = lastCrashLog.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .verticalScroll(rememberScrollState())
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("Cadence Crash", lastCrashLog))
                        lastCrashLog = null
                    }
                ) { Text("Copy & Close") }
            },
            dismissButton = {
                TextButton(onClick = { lastCrashLog = null }) { Text("Dismiss") }
            }
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isAppResumed = true
                    viewModel.syncOnForegroundIfEnabled()
                }
                Lifecycle.Event.ON_PAUSE -> isAppResumed = false
                Lifecycle.Event.ON_STOP -> {
                    isAppResumed = false
                    // Keep the live socket when AutoBrew / preheat / extraction needs it with the screen off.
                    if (!viewModel.shouldKeepMeticulousAliveInBackground()) {
                        viewModel.stopMeticulousMonitoring()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            isAppResumed = false
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Keep live Meticulous socket active ONLY while app is foregrounded AND user is on the Brew tab
    LaunchedEffect(
        isAppResumed, selectedTab, meticulousConfig.isEnabled, meticulousConfig.baseUrl,
        meticulousAutoBrewArmed, meticulousShotPrepActive
    ) {
        val keepAlive = viewModel.shouldKeepMeticulousAliveInBackground()
        if (((isAppResumed && selectedTab == BrewTab.BREW) || keepAlive) &&
            meticulousConfig.isEnabled && meticulousConfig.baseUrl.isNotBlank()
        ) {
            viewModel.startMeticulousMonitoringIfEnabled()
        } else if (!keepAlive && meticulousLiveState.status != com.brewledger.app.meticulous.MeticulousConnectionStatus.DISABLED &&
            meticulousLiveState.status != com.brewledger.app.meticulous.MeticulousConnectionStatus.DISCONNECTED
        ) {
            viewModel.stopMeticulousMonitoring()
        }
    }

    if (showQuickCoffeeShopSheet) {
        val recentCoffeeShops = remember(allBrews) {
            val logged = allBrews
                .filter {
                    com.brewledger.app.data.BrewLocationType.fromNameOrDefault(it.locationType) ==
                        com.brewledger.app.data.BrewLocationType.COFFEE_SHOP
                }
                .map { it.locationName.trim() }
                .filter { it.isNotBlank() }
            (listOf(com.brewledger.app.ui.screens.DEFAULT_COFFEE_SHOPS.first()) + logged + com.brewledger.app.ui.screens.DEFAULT_COFFEE_SHOPS)
                .distinctBy { it.lowercase(java.util.Locale.ROOT) }
                .take(16)
        }
        com.brewledger.app.ui.screens.QuickCoffeeShopLogSheet(
            recentCoffeeShops = recentCoffeeShops,
            onDismiss = { showQuickCoffeeShopSheet = false },
            onSave = { locationName, coffeeName, roaster, mode, drink, milk, extraction, isFavorite, notes, createdAt ->
                viewModel.logCoffeeShopDrink(
                    locationName = locationName,
                    coffeeName = coffeeName,
                    roaster = roaster,
                    brewMode = mode,
                    drinkType = drink,
                    milkType = milk,
                    extractionLevel = extraction,
                    isFavorite = isFavorite,
                    tastingNotes = notes,
                    createdAt = createdAt
                )
                showQuickCoffeeShopSheet = false
            }
        )
    }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.consumeSnackbar()
        }
    }

    if (showMeticulousImportSheet) {
        com.brewledger.app.ui.screens.MeticulousImportSheet(
            config = meticulousConfig,
            history = meticulousHistory,
            pourOverHistory = meticulousPourOverHistory,
            importedShotIds = importedMeticulousShotIds,
            shotProfiles = shotProfiles,
            selectedProfileKey = activeBrew.selectedProfileKey,
            currentDoseGrams = activeBrew.doseGrams,
            isLoading = isLoadingMeticulous,
            onDismiss = { showMeticulousImportSheet = false },
            onRefreshHistory = viewModel::loadMeticulousHistory,
            onRefreshPourOverHistory = viewModel::loadMeticulousPourOverHistory,
            onSyncProfiles = viewModel::syncProfilesFromMeticulous,
            onImportShotToLog = { entry ->
                viewModel.importMeticulousHistoryShot(entry, loadIntoBrewInstead = false)
            },
            onImportAllShots = viewModel::importAllMeticulousHistoryShots,
            onLoadShotIntoBrew = { entry ->
                viewModel.importMeticulousHistoryShot(entry, loadIntoBrewInstead = true)
                selectedTab = BrewTab.BREW
            },
            onImportPourOverToLog = { po ->
                viewModel.importMeticulousPourOver(po, loadIntoBrewInstead = false)
            },
            onLoadPourOverIntoBrew = { po ->
                viewModel.importMeticulousPourOver(po, loadIntoBrewInstead = true)
                selectedTab = BrewTab.BREW
            },
            onPickShotJsonFile = {
                showMeticulousImportSheet = false
                shotFilePickerLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onSelectProfile = viewModel::selectShotProfile,
            onSaveProfile = { updated, sync, edits ->
                viewModel.saveShotProfile(
                    profile = updated,
                    selectAfterSave = false,
                    syncToMeticulous = sync,
                    meticulousEdits = edits
                )
            },
            onDeleteProfile = viewModel::deleteShotProfile,
            onPushProfileToMachine = viewModel::pushProfileToMeticulous,
            onPickProfileJsonFile = {
                profileFilePickerLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onImportMetProfilesUuid = { input, push ->
                viewModel.importMetProfilesProfile(input, pushToMachine = push)
            }
        )
    }

    if (showSyncSheet) {
        GoogleSyncSheet(
            syncConfig = syncConfig,
            pendingSyncCount = pendingSyncCount,
            isBackupBusy = isBackupBusy,
            pendingRestoreBackup = pendingRestoreBackup,
            onDismiss = { showSyncSheet = false },
            onToggleAutoSync = { enabled ->
                if (enabled) startGoogleAuthFlow(forceAccountPicker = false) else viewModel.disableAutoSync()
            },
            onSyncNow = { viewModel.triggerManualSync(showSnackbarOnSuccess = true) },
            onReconnect = { startGoogleAuthFlow(forceAccountPicker = false) },
            onSwitchAccount = { startGoogleAuthFlow(forceAccountPicker = true) },
            onRecreateSpreadsheet = { viewModel.recreateSpreadsheet() },
            onLinkExistingSpreadsheet = { rawInput -> viewModel.linkExistingSpreadsheet(rawInput) },
            onOpenSpreadsheet = { url ->
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                } catch (_: Exception) {
                    viewModel.reportSyncError("No browser or Google Sheets app found to open link.")
                }
            },
            onDisconnect = {
                val disconnectedEmail = syncConfig.accountEmail
                viewModel.disconnectGoogleSheets {
                    googleAuthManager.signOutAndRevoke(disconnectedEmail)
                }
            },
            onExportJson = {
                createJsonBackupLauncher.launch("cadence-backup-${backupDateStamp()}.json")
            },
            onImportJson = {
                openJsonBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onConfirmRestoreJson = { replaceExisting ->
                viewModel.confirmJsonRestore(replaceExisting)
            },
            onCancelRestoreJson = { viewModel.cancelJsonRestore() },
            onExportBrewsCsv = {
                createBrewsCsvLauncher.launch("cadence-brews-${backupDateStamp()}.csv")
            },
            onExportBeansCsv = {
                createBeansCsvLauncher.launch("cadence-beans-${backupDateStamp()}.csv")
            },
            onImportBrewsCsv = {
                openBrewsCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
            }
        )
    }

    if (showUpdateDialog) {
        val currentUpdate = updateState
        val releaseInfo = when (currentUpdate) {
            is AppUpdateUiState.Available -> currentUpdate.info
            is AppUpdateUiState.Downloading -> currentUpdate.info
            is AppUpdateUiState.ReadyToInstall -> currentUpdate.info
            else -> null
        }
        if (releaseInfo != null) {
            AlertDialog(
                onDismissRequest = {
                    if (currentUpdate !is AppUpdateUiState.Downloading) {
                        showUpdateDialog = false
                    }
                },
                icon = {
                    Icon(
                        imageVector = Icons.Filled.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                title = {
                    Text("${strings.updateAvailableTitle} (${releaseInfo.tagName})")
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (releaseInfo.releaseNotes.isNotBlank()) {
                            Text(
                                text = releaseInfo.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (currentUpdate is AppUpdateUiState.Downloading) {
                            Text(
                                text = strings.downloadingUpdateLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            val prog = currentUpdate.progress
                            if (prog != null) {
                                LinearProgressIndicator(
                                    progress = { prog },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                },
                confirmButton = {
                    when (currentUpdate) {
                        is AppUpdateUiState.Available -> {
                            Button(
                                onClick = {
                                    coroutineScope.launch {
                                        updateState = AppUpdateUiState.Downloading(releaseInfo, 0f)
                                        try {
                                            val file = updateManager.downloadApk(
                                                context = context,
                                                info = releaseInfo,
                                                onProgress = { progress ->
                                                    updateState = AppUpdateUiState.Downloading(releaseInfo, progress)
                                                }
                                            )
                                            updateState = AppUpdateUiState.ReadyToInstall(releaseInfo, file)
                                            val launched = updateManager.launchApkInstaller(context, file)
                                            if (!launched) {
                                                snackbarHostState.showSnackbar(strings.allowUnknownSourcesHint)
                                            }
                                        } catch (e: Exception) {
                                            updateState = AppUpdateUiState.Error(e.message ?: "Download error")
                                            showUpdateDialog = false
                                            snackbarHostState.showSnackbar(e.message ?: "Update download failed")
                                        }
                                    }
                                }
                            ) {
                                Text(strings.downloadAndInstallCta)
                            }
                        }
                        is AppUpdateUiState.Downloading -> {
                            Button(onClick = {}, enabled = false) {
                                Text(strings.downloadingUpdateLabel)
                            }
                        }
                        is AppUpdateUiState.ReadyToInstall -> {
                            Button(
                                onClick = {
                                    val launched = updateManager.launchApkInstaller(context, currentUpdate.apkFile)
                                    if (!launched) {
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(strings.allowUnknownSourcesHint)
                                        }
                                    }
                                }
                            ) {
                                Text(strings.installNowCta)
                            }
                        }
                        else -> {}
                    }
                },
                dismissButton = {
                    if (currentUpdate !is AppUpdateUiState.Downloading) {
                        TextButton(onClick = { showUpdateDialog = false }) {
                            Text(strings.laterLabel)
                        }
                    }
                }
            )
        }
    }

    val topAppBarScrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(topAppBarScrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                scrollBehavior = topAppBarScrollBehavior,
                title = {
                    val settingsTitle = when (strings.language) {
                        AppLanguage.FRENCH -> "Réglages"
                        AppLanguage.CHINESE -> "设置"
                        else -> "Settings"
                    }
                    Text(
                        text = when (selectedTab) {
                            BrewTab.BREW -> "Cadence"
                            BrewTab.LEDGER -> strings.titlePastBrews
                            BrewTab.BEANS -> strings.tabBeans
                            BrewTab.GUIDE -> settingsTitle
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                actions = {
                    if (selectedTab == BrewTab.BREW) {
                        val isFilter = activeBrew.brewMode == BrewMode.FILTER
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            SegmentedButton(
                                selected = !isFilter,
                                onClick = { viewModel.setBrewMode(BrewMode.ESPRESSO) },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                icon = {
                                    Icon(
                                        imageVector = PortafilterIcon,
                                        contentDescription = strings.modeEspresso,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = strings.modeEspresso,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            )
                            SegmentedButton(
                                selected = isFilter,
                                onClick = { viewModel.setBrewMode(BrewMode.FILTER) },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                icon = {
                                    Icon(
                                        imageVector = Icons.Filled.FilterAlt,
                                        contentDescription = strings.modeFilter,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = strings.modeFilter,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            )
                        }
                    }
                    IconButton(onClick = { showSyncSheet = true }) {
                        val dialInColor = com.brewledger.app.ui.theme.semanticDialedInColor()
                        val (syncIcon, syncTint, badgeColor) = when {
                            !syncConfig.isAutoSyncEnabled -> Triple(
                                Icons.Filled.CloudOff,
                                MaterialTheme.colorScheme.onSurfaceVariant,
                                null
                            )
                            syncConfig.syncStatus == SyncStatus.SYNCING -> Triple(
                                Icons.Filled.CloudSync,
                                MaterialTheme.colorScheme.secondary,
                                null
                            )
                            syncConfig.syncStatus == SyncStatus.REAUTH_REQUIRED ||
                                syncConfig.syncStatus == SyncStatus.SPREADSHEET_MISSING ||
                                syncConfig.syncStatus == SyncStatus.ERROR -> Triple(
                                Icons.Filled.CloudOff,
                                MaterialTheme.colorScheme.error,
                                MaterialTheme.colorScheme.error
                            )
                            syncConfig.syncStatus == SyncStatus.OFFLINE_QUEUED || pendingSyncCount > 0 -> Triple(
                                Icons.Filled.CloudQueue,
                                ExtractionUnderColor,
                                ExtractionUnderColor
                            )
                            else -> Triple(
                                Icons.Filled.CloudDone,
                                dialInColor,
                                null
                            )
                        }
                        BadgedBox(
                            badge = {
                                if (badgeColor != null) {
                                    Badge(containerColor = badgeColor)
                                }
                            }
                        ) {
                            Icon(
                                imageVector = syncIcon,
                                contentDescription = "Google Sheets Sync",
                                tint = syncTint
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                BrewTab.entries.forEach { tab ->
                    val settingsNavLabel = when (strings.language) {
                        AppLanguage.FRENCH -> "Réglages"
                        AppLanguage.CHINESE -> "设置"
                        else -> "Settings"
                    }
                    val tabLabel = when (tab) {
                        BrewTab.BREW -> strings.tabBrew
                        BrewTab.LEDGER -> strings.tabLog
                        BrewTab.BEANS -> strings.tabBeans
                        BrewTab.GUIDE -> settingsNavLabel
                    }
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tabLabel) },
                        label = { Text(tabLabel) }
                    )
                }
            }
        }
    ) { innerPadding ->
        when (selectedTab) {
            BrewTab.BREW -> {
                val activeNextTip = remember(activeBrew.selectedBeanId, activeBrew.brewMode, tipVersion) {
                    nextDialInPreferences.getTip(activeBrew.selectedBeanId, activeBrew.brewMode)
                }
                BrewTrackerScreen(
                    state = activeBrew,
                    beans = activeBeans,
                    shotProfiles = shotProfiles,
                    alertEngine = alertEngine,
                    alertSettings = alertSettings,
                    customPourSchedule = customPourSchedule,
                    nextDialInTip = activeNextTip,
                    meticulous = com.brewledger.app.ui.screens.BrewMeticulousUi(
                        meticulousConfig = meticulousConfig,
                        meticulousLiveState = meticulousLiveState,
                        isLoadingMeticulous = isLoadingMeticulous,
                        filterAutoStartArmed = filterAutoStartArmed,
                        meticulousShotPrepActive = meticulousShotPrepActive,
                        meticulousAutoBrewArmed = meticulousAutoBrewArmed,
                        onSetAutoBrewArmed = viewModel::setMeticulousAutoBrewArmed,
                        onPullLastMeticulousShot = { viewModel.pullLastShotFromMeticulous(silentIfEmpty = false) },
                        onPullLastPourOver = viewModel::pullLastPourOverFromMeticulous,
                        onOpenMeticulousImport = { showMeticulousImportSheet = true },
                        onClearPendingShotTelemetry = viewModel::clearPendingShotTelemetry,
                        onTareMeticulousScale = viewModel::tareMeticulousScale,
                        onApplyMeasuredWeightToDose = viewModel::applyMeasuredWeightToDose,
                        onToggleFilterAutoStart = viewModel::toggleFilterAutoStartArmed,
                        onPourScheduleChanged = viewModel::updateActivePourSchedule,
                        onPrepareMeticulousShot = viewModel::prepareMeticulousShot,
                        onPushToBrewMeticulous = viewModel::pushToBrewMeticulous,
                        onStopMeticulousShot = viewModel::stopMeticulousShot,
                        onCancelMeticulousShotPrep = viewModel::cancelMeticulousShotPrep,
                        onWakeMeticulous = viewModel::wakeMeticulousConnection,
                        onMeticulousUserActivity = viewModel::notifyMeticulousUserActivity
                    ),
                    callbacks = com.brewledger.app.ui.screens.BrewTrackerCallbacks(
                        onUpdateAlertSettings = onUpdateAlertSettings,
                        onApplyNextDialInTip = { tip ->
                            val selectedProf = shotProfiles.firstOrNull {
                                it.profileKey == activeBrew.selectedProfileKey
                            }
                            viewModel.applyDialInPrescriptionToMeticulous(
                                tip = tip,
                                selectedProfile = selectedProf,
                                localAppliedMessage = strings.tipAppliedMsg
                            )
                            nextDialInPreferences.clearTip(activeBrew.selectedBeanId, activeBrew.brewMode)
                            tipVersion += 1
                        },
                        onDismissNextDialInTip = {
                            nextDialInPreferences.clearTip(activeBrew.selectedBeanId, activeBrew.brewMode)
                            tipVersion += 1
                        },
                        onSaveNextDialInTip = { tip ->
                            if (tip != null) {
                                nextDialInPreferences.saveTip(tip)
                            } else {
                                nextDialInPreferences.clearTip(activeBrew.selectedBeanId, activeBrew.brewMode)
                            }
                            tipVersion += 1
                        },
                        onNavigateToPourSchedule = {
                            settingsSubTab = 0
                            scrollToPourScheduleTrigger += 1
                            selectedTab = BrewTab.GUIDE
                        },
                        onSelectBean = { bean -> viewModel.selectBeanForBrewing(bean) },
                        onNavigateToBeans = { selectedTab = BrewTab.BEANS },
                        onSelectShotProfile = viewModel::selectShotProfile,
                        onSaveShotProfile = { updated, selectAfter, syncToMachine, edits ->
                            viewModel.saveShotProfile(updated, selectAfter, syncToMachine, edits)
                        },
                        onDeleteShotProfile = viewModel::deleteShotProfile,
                        onReorderShotProfiles = viewModel::reorderShotProfiles,
                        onSelectPressureProfile = viewModel::selectPressureProfile,
                        onSelectDrinkType = viewModel::selectDrinkType,
                        onSelectMilkType = viewModel::selectMilkType,
                        onSelectFilterDripper = viewModel::selectFilterDripper,
                        onSelectFilterPaper = viewModel::selectFilterPaper,
                        onUpdatePourCount = viewModel::updatePourCount,
                        onUpdateGrindSize = viewModel::updateGrindSize,
                        onStepGrindSize = viewModel::stepGrindSize,
                        onUpdateDose = viewModel::updateDose,
                        onUpdateYield = viewModel::updateYield,
                        onApplyRatio = viewModel::applyTargetRatio,
                        onUpdatePreInfusion = viewModel::updatePreInfusionSeconds,
                        onUpdateTime = viewModel::updateTimeSeconds,
                        onUpdateTemp = viewModel::updateTemperature,
                        onToggleFrozenDose = viewModel::toggleFrozenDose,
                        onTogglePuckPrepTag = viewModel::togglePuckPrepTag,
                        onSelectExtraction = viewModel::setExtractionLevel,
                        onApplySuggestedTweak = viewModel::applySuggestedTweak,
                        onSetSensoryScore = viewModel::setSensoryScore,
                        onToggleFavorite = viewModel::toggleActiveFavorite,
                        onToggleDialedIn = viewModel::toggleActiveDialedIn,
                        onUpdateDryAroma = viewModel::updateDryAromaNotes,
                        onUpdateNotes = viewModel::updateTastingNotes,
                        onUpdateTds = viewModel::updateTdsInput,
                        onPrimaryTimerAction = viewModel::primaryTimerAction,
                        onStopTimer = { viewModel.stopShotTimer() },
                        onResetTimer = viewModel::resetShotTimer,
                        onDismissStirReminder = viewModel::dismissStirReminder,
                        onGoToEvaluation = viewModel::goToEvaluation,
                        onGoToExtraction = viewModel::goToExtraction,
                        onLogShot = {
                            viewModel.logCurrentShot {
                                selectedTab = BrewTab.LEDGER
                            }
                        }
                    ),
                    modifier = Modifier
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                        .imePadding()
                )
            }

            BrewTab.LEDGER -> LedgerHistoryScreen(
                allBrews = allBrews,
                filteredBrews = filteredBrews,
                beans = allBeans,
                uiState = ledgerState,
                onSearchChange = viewModel::updateLedgerSearch,
                onFilterChange = viewModel::setLedgerFilter,
                onMethodFilterChange = viewModel::setLedgerMethodFilter,
                onBeanFilterChange = viewModel::setLedgerBeanFilter,
                onProcessFilterChange = viewModel::setLedgerProcessFilter,
                onLocationFilterChange = viewModel::setLedgerLocationFilter,
                onClearAllFilters = viewModel::clearAllLedgerFilters,
                onToggleFavorite = viewModel::toggleBrewFavorite,
                onToggleDialedIn = viewModel::toggleBrewDialedIn,
                onRepeatBrew = { entry ->
                    viewModel.loadBrewIntoTracker(entry)
                    selectedTab = BrewTab.BREW
                },
                onUpdateBrew = viewModel::updateBrewEntry,
                onDeleteBrew = viewModel::deleteBrewEntry,
                onLogCoffeeShopDrink = viewModel::logCoffeeShopDrink,
                meticulousEnabled = meticulousConfig.isEnabled,
                onOpenMeticulousImport = { showMeticulousImportSheet = true },
                onRateMeticulousShot = viewModel::rateMeticulousShot,
                observeShotTelemetry = viewModel::observeShotTelemetry,
                modifier = Modifier
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
            )

            BrewTab.BEANS -> BeansAndGearScreen(
                beans = allBeans,
                brews = allBrews,
                equipment = equipment,
                customPourSchedule = customPourSchedule,
                scrollToPourScheduleTrigger = 0,
                bagScanCoordinator = bagScanCoordinator,
                onSavePourSchedule = { steps ->
                    onSavePourSchedule(steps)
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(strings.scheduleSavedMsg)
                    }
                },
                onResetPourSchedule = {
                    onResetPourSchedule()
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(strings.scheduleSavedMsg)
                    }
                },
                onBrewWithBean = { bean ->
                    viewModel.selectBeanForBrewing(bean, autoLoadRecipe = true)
                    selectedTab = BrewTab.BREW
                },
                onSaveBean = viewModel::saveBean,
                onDeleteBean = viewModel::deleteBean,
                onAddBeanToShelf = viewModel::addBeanToShelf,
                onRemoveBeanFromShelf = viewModel::removeBeanFromShelf,
                onUpdateBeanRemainingGrams = viewModel::updateBeanRemainingGrams,
                onSaveEquipment = viewModel::saveEquipment,
                meticulousConfig = meticulousConfig,
                meticulousLiveState = meticulousLiveState,
                discoveredMachines = discoveredMachines,
                isScanningMachines = isScanningMachines,
                isLoadingMeticulous = isLoadingMeticulous,
                meticulousTestMessage = meticulousTestMessage,
                onToggleMeticulousEnabled = viewModel::setMeticulousEnabled,
                onToggleMeticulousAutoFill = viewModel::setMeticulousAutoFill,
                onSaveMeticulousUrl = viewModel::setMeticulousBaseUrl,
                onTestMeticulousConnection = viewModel::testMeticulousConnection,
                onStartMeticulousScan = viewModel::startMeticulousDiscovery,
                onStopMeticulousScan = viewModel::stopMeticulousDiscovery,
                onSyncMeticulousProfiles = viewModel::syncProfilesFromMeticulous,
                onCreateCadencePourOverProfile = viewModel::createCadencePourOverProfileOnMeticulous,
                onOpenMeticulousImport = { showMeticulousImportSheet = true },
                onPickMeticulousShotFile = {
                    shotFilePickerLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme,
                showSection = 0,
                modifier = Modifier
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
            )

            BrewTab.GUIDE -> Column(
                modifier = Modifier
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
                    .fillMaxWidth()
            ) {
                // Settings sub-tab switcher: Gear & Setup | Guide (M3 SegmentedButton)
                val subTabs = listOf(strings.subTabGearAndSetup, strings.tabGuide)
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    subTabs.forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = settingsSubTab == idx,
                            onClick = { settingsSubTab = idx },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = subTabs.size),
                            label = {
                                Text(
                                    text = label,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }

                if (settingsSubTab == 0) {
                    BeansAndGearScreen(
                        beans = allBeans,
                        brews = allBrews,
                        equipment = equipment,
                        customPourSchedule = customPourSchedule,
                        scrollToPourScheduleTrigger = scrollToPourScheduleTrigger,
                        bagScanCoordinator = bagScanCoordinator,
                        onSavePourSchedule = { steps ->
                            onSavePourSchedule(steps)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(strings.scheduleSavedMsg)
                            }
                        },
                        onResetPourSchedule = {
                            onResetPourSchedule()
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(strings.scheduleSavedMsg)
                            }
                        },
                        onBrewWithBean = { bean ->
                            viewModel.selectBeanForBrewing(bean, autoLoadRecipe = true)
                            selectedTab = BrewTab.BREW
                        },
                        onSaveBean = viewModel::saveBean,
                        onDeleteBean = viewModel::deleteBean,
                        onAddBeanToShelf = viewModel::addBeanToShelf,
                        onRemoveBeanFromShelf = viewModel::removeBeanFromShelf,
                        onUpdateBeanRemainingGrams = viewModel::updateBeanRemainingGrams,
                        onSaveEquipment = viewModel::saveEquipment,
                        meticulousConfig = meticulousConfig,
                        meticulousLiveState = meticulousLiveState,
                        discoveredMachines = discoveredMachines,
                        isScanningMachines = isScanningMachines,
                        isLoadingMeticulous = isLoadingMeticulous,
                        meticulousTestMessage = meticulousTestMessage,
                        onToggleMeticulousEnabled = viewModel::setMeticulousEnabled,
                        onToggleMeticulousAutoFill = viewModel::setMeticulousAutoFill,
                        onSaveMeticulousUrl = viewModel::setMeticulousBaseUrl,
                        onTestMeticulousConnection = viewModel::testMeticulousConnection,
                        onStartMeticulousScan = viewModel::startMeticulousDiscovery,
                        onStopMeticulousScan = viewModel::stopMeticulousDiscovery,
                        onSyncMeticulousProfiles = viewModel::syncProfilesFromMeticulous,
                onCreateCadencePourOverProfile = viewModel::createCadencePourOverProfileOnMeticulous,
                        onOpenMeticulousImport = { showMeticulousImportSheet = true },
                        onPickMeticulousShotFile = {
                            shotFilePickerLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = onToggleTheme,
                        appSettings = com.brewledger.app.ui.screens.AppSettingsUi(
                            currentLanguage = currentLanguage,
                            onSelectLanguage = onSelectLanguage,
                            currentVersionName = BuildConfig.VERSION_NAME,
                            updateState = updateState,
                            onCheckForUpdates = { checkForUpdates(silent = false) },
                            onOpenUpdateDialog = { showUpdateDialog = true },
                            onOpenBackupSheet = { showSyncSheet = true }
                        ),
                        showSection = 1,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    BaristaGuideScreen(
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

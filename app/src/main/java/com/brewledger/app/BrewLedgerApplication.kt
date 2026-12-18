package com.brewledger.app

import android.app.Application
import com.brewledger.app.data.BrewLedgerDatabase
import com.brewledger.app.data.BrewRepository
import com.brewledger.app.data.SubstanceCatalogLoader
import com.brewledger.app.sync.GoogleAuthManager
import com.brewledger.app.sync.GoogleSheetsApiClient
import com.brewledger.app.sync.SecureSyncPreferences
import com.brewledger.app.alerts.AlertPreferences
import com.brewledger.app.alerts.BrewAlertEngine
import com.brewledger.app.data.BrewModePreferences
import com.brewledger.app.data.NextDialInPreferences
import com.brewledger.app.data.PourSchedulePreferences
import com.brewledger.app.meticulous.MeticulousApiClient
import com.brewledger.app.meticulous.MeticulousLiveMonitor
import com.brewledger.app.meticulous.MeticulousNsdDiscovery
import com.brewledger.app.meticulous.MeticulousPreferences
import com.brewledger.app.backup.AndroidAppPreferencesBackupAdapter
import com.brewledger.app.backup.LocalBackupManager
import com.brewledger.app.sync.SheetsSyncEngine
import com.brewledger.app.sync.SyncScheduler
import com.brewledger.app.sync.SyncStatus
import com.brewledger.app.ui.i18n.BeanLocalizer
import com.brewledger.app.ui.i18n.LanguagePreferences
import com.brewledger.app.update.AppUpdateManager

class BrewLedgerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val processName = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            getProcessName()
        } else {
            ""
        }
        if (processName.endsWith(":crash")) {
            return
        }
        installCrashRecorder()
        BeanLocalizer.initialize(this)
    }

    private fun installCrashRecorder() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val trace = buildString {
                appendLine("Thread: ${thread.name}")
                appendLine("App: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                appendLine("Android: ${android.os.Build.VERSION.RELEASE} (SDK ${android.os.Build.VERSION.SDK_INT})")
                appendLine()
                append(android.util.Log.getStackTraceString(throwable))
            }.take(8_000)

            runCatching {
                getSharedPreferences(CRASH_PREFS, MODE_PRIVATE)
                    .edit()
                    .putString(KEY_LAST_CRASH, trace)
                    .commit()
            }
            val launched = runCatching {
                val intent = android.content.Intent(this, CrashReportActivity::class.java).apply {
                    addFlags(
                        android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                            android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
                    )
                    putExtra(CrashReportActivity.EXTRA_STACK_TRACE, trace)
                }
                startActivity(intent)
                true
            }.getOrDefault(false)

            if (launched) {
                android.os.Process.killProcess(android.os.Process.myPid())
                kotlin.system.exitProcess(10)
            } else {
                previous?.uncaughtException(thread, throwable)
            }
        }
    }

    fun consumeLastCrashLog(): String? {
        val prefs = getSharedPreferences(CRASH_PREFS, MODE_PRIVATE)
        val trace = prefs.getString(KEY_LAST_CRASH, null)
        if (trace != null) {
            prefs.edit().remove(KEY_LAST_CRASH).apply()
        }
        return trace
    }

    companion object {
        private const val CRASH_PREFS = "cadence_crash_log"
        private const val KEY_LAST_CRASH = "last_crash_trace"
    }

    val database: BrewLedgerDatabase by lazy {
        BrewLedgerDatabase.getInstance(this)
    }

    val languagePreferences: LanguagePreferences by lazy {
        LanguagePreferences(this)
    }

    val alertPreferences: AlertPreferences by lazy {
        AlertPreferences(this)
    }

    val alertEngine: BrewAlertEngine by lazy {
        BrewAlertEngine(this)
    }

    val pourSchedulePreferences: PourSchedulePreferences by lazy {
        PourSchedulePreferences(this)
    }

    val nextDialInPreferences: NextDialInPreferences by lazy {
        NextDialInPreferences(this)
    }

    val brewModePreferences: BrewModePreferences by lazy {
        BrewModePreferences(this)
    }

    val updateManager: AppUpdateManager by lazy {
        AppUpdateManager()
    }

    val syncPreferences: SecureSyncPreferences by lazy {
        SecureSyncPreferences(this)
    }

    val googleAuthManager: GoogleAuthManager by lazy {
        GoogleAuthManager(this) { syncPreferences.state.value.accountEmail }
    }

    val sheetsApiClient: GoogleSheetsApiClient by lazy {
        GoogleSheetsApiClient()
    }

    val syncScheduler: SyncScheduler by lazy {
        SyncScheduler(this)
    }

    val meticulousPreferences: MeticulousPreferences by lazy {
        MeticulousPreferences(this)
    }

    val meticulousApiClient: MeticulousApiClient by lazy {
        MeticulousApiClient()
    }

    val meticulousNsdDiscovery: MeticulousNsdDiscovery by lazy {
        MeticulousNsdDiscovery(this)
    }

    val meticulousLiveMonitor: MeticulousLiveMonitor by lazy {
        MeticulousLiveMonitor(meticulousApiClient)
    }

    val metProfilesClient: com.brewledger.app.meticulous.MetProfilesClient by lazy {
        com.brewledger.app.meticulous.MetProfilesClient()
    }

    val preferencesBackupAdapter: AndroidAppPreferencesBackupAdapter by lazy {
        AndroidAppPreferencesBackupAdapter(
            languagePreferences = languagePreferences,
            alertPreferences = alertPreferences,
            pourSchedulePreferences = pourSchedulePreferences,
            nextDialInPreferences = nextDialInPreferences,
            brewModePreferences = brewModePreferences,
            meticulousPreferences = meticulousPreferences
        )
    }

    private fun triggerAutoSyncOnMutation() {
        if (syncPreferences.state.value.isAutoSyncEnabled) {
            syncPreferences.update {
                if (it.syncStatus == SyncStatus.IDLE) {
                    it.copy(syncStatus = SyncStatus.OFFLINE_QUEUED)
                } else {
                    it
                }
            }
            syncScheduler.enqueueImmediateSync()
        }
    }

    val localBackupManager: LocalBackupManager by lazy {
        LocalBackupManager(
            beanDao = database.coffeeBeanDao(),
            brewDao = database.brewEntryDao(),
            equipmentDao = database.equipmentDao(),
            shotProfileDao = database.shotProfileDao(),
            shotTelemetryDao = database.shotTelemetryDao(),
            preferencesAdapter = preferencesBackupAdapter,
            onDataMutated = { triggerAutoSyncOnMutation() }
        )
    }

    val sheetsSyncEngine: SheetsSyncEngine by lazy {
        SheetsSyncEngine(
            beanDao = database.coffeeBeanDao(),
            brewDao = database.brewEntryDao(),
            configStore = syncPreferences,
            tokenProvider = googleAuthManager,
            sheetsApi = sheetsApiClient,
            equipmentDao = database.equipmentDao(),
            shotProfileDao = database.shotProfileDao(),
            shotTelemetryDao = database.shotTelemetryDao(),
            preferencesAdapter = preferencesBackupAdapter
        )
    }

    val coffeeBagScanCoordinator: com.brewledger.app.scanner.CoffeeBagScanCoordinator by lazy {
        com.brewledger.app.scanner.CoffeeBagScanCoordinator(this)
    }

    val repository: BrewRepository by lazy {
        BrewRepository(
            beanDao = database.coffeeBeanDao(),
            equipmentDao = database.equipmentDao(),
            brewDao = database.brewEntryDao(),
            shotProfileDao = database.shotProfileDao(),
            shotTelemetryDao = database.shotTelemetryDao(),
            substanceCatalogProvider = { SubstanceCatalogLoader.loadFromAssets(this) },
            onDataMutated = { triggerAutoSyncOnMutation() }
        )
    }
}

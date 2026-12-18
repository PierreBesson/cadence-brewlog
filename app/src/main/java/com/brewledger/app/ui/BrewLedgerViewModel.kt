package com.brewledger.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.brewledger.app.data.BeanStorageState
import com.brewledger.app.data.BrewEntryEntity
import com.brewledger.app.data.BrewLocationType
import com.brewledger.app.data.BrewMath
import com.brewledger.app.data.BrewMode
import com.brewledger.app.data.BrewModeStore
import com.brewledger.app.data.BrewRepository
import com.brewledger.app.data.CoffeeBeanEntity
import com.brewledger.app.data.DialInGuideData
import com.brewledger.app.data.DrinkType
import com.brewledger.app.data.EquipmentProfileEntity
import com.brewledger.app.data.ExtractionLevel
import com.brewledger.app.data.FilterDripper
import com.brewledger.app.data.FilterPaper
import com.brewledger.app.data.MilkType
import com.brewledger.app.data.NextDialInTip
import com.brewledger.app.data.PourStep
import com.brewledger.app.data.PressureProfile
import com.brewledger.app.data.ShotProfileEntity
import com.brewledger.app.data.ShotStyle
import com.brewledger.app.data.ShotTelemetryEntity
import com.brewledger.app.data.SuggestedTweak
import com.brewledger.app.meticulous.DiscoveredMachine
import com.brewledger.app.meticulous.FilterScaleRecorder
import com.brewledger.app.meticulous.MeticulousApiClient
import com.brewledger.app.meticulous.MeticulousConfigState
import com.brewledger.app.meticulous.MeticulousConfigStore
import com.brewledger.app.meticulous.MeticulousConnectionStatus
import com.brewledger.app.meticulous.MeticulousHistoryEntry
import com.brewledger.app.meticulous.MeticulousLiveMonitor
import com.brewledger.app.meticulous.MeticulousLiveState
import com.brewledger.app.meticulous.MeticulousNsdDiscovery
import com.brewledger.app.meticulous.MeticulousPourOverEntry
import com.brewledger.app.meticulous.MeticulousProfilePatcher
import com.brewledger.app.meticulous.MeticulousShotMapper
import com.brewledger.app.meticulous.MetProfilesClient
import com.brewledger.app.meticulous.ParsedMeticulousShot
import com.brewledger.app.meticulous.ParsedPourOverSession
import com.brewledger.app.backup.AppBackupSnapshot
import com.brewledger.app.backup.LocalBackupManager
import com.brewledger.app.sync.GoogleSheetsApiClient
import com.brewledger.app.sync.SheetsSyncEngine
import com.brewledger.app.sync.SyncConfigState
import com.brewledger.app.sync.SyncConfigStore
import com.brewledger.app.sync.SyncOutcome
import com.brewledger.app.sync.SyncStatus
import com.brewledger.app.sync.SyncWorkScheduler
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

data class BrewCompletionNotification(
    val mode: BrewMode,
    val beanName: String,
    val summary: String
)

enum class LedgerFilter {
    ALL, FAVORITES, DIALED_IN
}

enum class LedgerMethodFilter(val label: String) {
    ALL("All Methods"),
    ESPRESSO("Espresso"),
    FILTER("Filter")
}

enum class TimerPhase {
    IDLE, PRE_INFUSION, EXTRACTING, DONE
}

enum class BrewStep {
    EXTRACTION, EVALUATION
}

data class ActiveBrewState(
    val brewMode: BrewMode = BrewMode.ESPRESSO,
    val brewStep: BrewStep = BrewStep.EXTRACTION,
    val selectedBeanId: Long? = null,
    val customCoffeeName: String = "",
    val shotStyle: ShotStyle = ShotStyle.SUBSTANCE_BLOOMING,
    val selectedProfileKey: String = ShotStyle.SUBSTANCE_BLOOMING.name,
    val selectedProfileName: String = ShotStyle.SUBSTANCE_BLOOMING.label,
    val selectedProfileDescription: String = ShotStyle.SUBSTANCE_BLOOMING.description,
    val targetMinSec: Double = ShotStyle.SUBSTANCE_BLOOMING.targetMinSec,
    val targetMaxSec: Double = ShotStyle.SUBSTANCE_BLOOMING.targetMaxSec,
    val ringScaleMaxSec: Double = ShotStyle.SUBSTANCE_BLOOMING.ringScaleMaxSec,
    val pressureProfile: PressureProfile = PressureProfile.BLOOMING,
    val drinkType: DrinkType = DrinkType.ESPRESSO,
    val milkType: MilkType = MilkType.FRESH_WHOLE,
    val filterDripper: FilterDripper = FilterDripper.HARIO_V60_01,
    val filterPaper: FilterPaper = FilterPaper.CAFEC_ABACA,
    val pourCount: Int = 5,
    val grindSize: String = "17.0",
    val doseGrams: Double = 20.0,
    val yieldGrams: Double = 54.0,
    val preInfusionSeconds: Double = 18.0,
    val timeSeconds: Double = 28.0,
    val temperatureCelsius: Double = 91.0,
    val frozenDose: Boolean = false,
    val puckPrepTags: Set<String> = setOf("WDT"),
    val extractionLevel: ExtractionLevel = ExtractionLevel.BALANCED,
    val sweetness: Int = 0,
    val clarity: Int = 0,
    val acidity: Int = 0,
    val body: Int = 0,
    val isFavorite: Boolean = false,
    val isDialedIn: Boolean = false,
    val dryAromaNotes: String = "",
    val tastingNotes: String = "",
    val cooledNotes: String = "",
    val tdsInput: String = "",
    val timerPhase: TimerPhase = TimerPhase.IDLE,
    val timerElapsedMillis: Long = 0L,
    val showStirReminder: Boolean = false,
    val loadedFromLabel: String? = null,
    val pendingShotTelemetry: ShotTelemetryEntity? = null,
    val pendingMeticulousShotId: String? = null,
    val locationType: BrewLocationType = BrewLocationType.HOME,
    val locationName: String = ""
) {
    val isTimerRunning: Boolean
        get() = timerPhase == TimerPhase.PRE_INFUSION || timerPhase == TimerPhase.EXTRACTING

    val parsedTds: Double?
        get() = tdsInput.replace(',', '.').toDoubleOrNull()

    val computedEyPercent: Double?
        get() = BrewMath.extractionYieldPercent(parsedTds, doseGrams, yieldGrams)
}

data class LedgerUiState(
    val searchQuery: String = "",
    val filter: LedgerFilter = LedgerFilter.ALL,
    val methodFilter: LedgerMethodFilter = LedgerMethodFilter.ALL,
    val selectedBeanFilterId: Long? = null,
    val selectedProcessFilter: String? = null,
    val locationFilter: BrewLocationType? = null
)

class BrewLedgerViewModel(
    private val repository: BrewRepository,
    private val syncConfigStore: SyncConfigStore? = null,
    private val syncEngine: SheetsSyncEngine? = null,
    private val syncScheduler: SyncWorkScheduler? = null,
    private val meticulousConfigStore: MeticulousConfigStore? = null,
    private val meticulousApiClient: MeticulousApiClient = MeticulousApiClient(),
    private val meticulousDiscovery: MeticulousNsdDiscovery? = null,
    private val meticulousMonitor: MeticulousLiveMonitor? = null,
    private val brewModeStore: BrewModeStore? = null,
    private val localBackupManager: LocalBackupManager? = null,
    private val metProfilesClient: MetProfilesClient = MetProfilesClient()
) : ViewModel() {

    private fun defaultActiveBrewStateFor(mode: BrewMode): ActiveBrewState =
        if (mode == BrewMode.FILTER) {
            ActiveBrewState(
                brewMode = BrewMode.FILTER,
                grindSize = "19.0",
                doseGrams = 12.0,
                yieldGrams = 200.0,
                temperatureCelsius = 91.0,
                pourCount = 5,
                timeSeconds = 190.0,
                filterDripper = FilterDripper.HARIO_V60_01,
                filterPaper = FilterPaper.CAFEC_ABACA,
                loadedFromLabel = "V60 preset • 12g / 200g • 5 pours"
            )
        } else {
            ActiveBrewState()
        }

    val activeBeans: StateFlow<List<CoffeeBeanEntity>> = repository.activeBeans
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allBeans: StateFlow<List<CoffeeBeanEntity>> = repository.allBeans
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val equipment: StateFlow<EquipmentProfileEntity?> = repository.defaultEquipment
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val allBrews: StateFlow<List<BrewEntryEntity>> = repository.allBrews
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val shotProfiles: StateFlow<List<ShotProfileEntity>> = repository.shotProfiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val syncConfig: StateFlow<SyncConfigState> = syncConfigStore?.state
        ?: MutableStateFlow(SyncConfigState()).asStateFlow()

    val meticulousConfig: StateFlow<MeticulousConfigState> = meticulousConfigStore?.state
        ?: MutableStateFlow(MeticulousConfigState()).asStateFlow()

    val meticulousLiveState: StateFlow<MeticulousLiveState> = meticulousMonitor?.liveState
        ?: MutableStateFlow(MeticulousLiveState()).asStateFlow()

    private val _discoveredMachines = MutableStateFlow<List<DiscoveredMachine>>(emptyList())
    val discoveredMachines: StateFlow<List<DiscoveredMachine>> = _discoveredMachines.asStateFlow()

    private val _isScanningMachines = MutableStateFlow(false)
    val isScanningMachines: StateFlow<Boolean> = _isScanningMachines.asStateFlow()

    private val _meticulousHistory = MutableStateFlow<List<MeticulousHistoryEntry>>(emptyList())
    val meticulousHistory: StateFlow<List<MeticulousHistoryEntry>> = _meticulousHistory.asStateFlow()

    private val _meticulousPourOverHistory = MutableStateFlow<List<MeticulousPourOverEntry>>(emptyList())
    val meticulousPourOverHistory: StateFlow<List<MeticulousPourOverEntry>> = _meticulousPourOverHistory.asStateFlow()

    private val _filterAutoStartArmed = MutableStateFlow(false)
    val filterAutoStartArmed: StateFlow<Boolean> = _filterAutoStartArmed.asStateFlow()

    private val _meticulousShotPrepActive = MutableStateFlow(false)
    val meticulousShotPrepActive: StateFlow<Boolean> = _meticulousShotPrepActive.asStateFlow()

    private val _meticulousAutoBrewArmed = MutableStateFlow(false)
    val meticulousAutoBrewArmed: StateFlow<Boolean> = _meticulousAutoBrewArmed.asStateFlow()

    private companion object {
        const val METICULOUS_KEEP_ALIVE_TIMEOUT_MS = 15 * 60_000L
    }

    private val _importedMeticulousShotIds = MutableStateFlow<Set<String>>(emptySet())
    val importedMeticulousShotIds: StateFlow<Set<String>> = _importedMeticulousShotIds.asStateFlow()

    private val _isLoadingMeticulous = MutableStateFlow(false)
    val isLoadingMeticulous: StateFlow<Boolean> = _isLoadingMeticulous.asStateFlow()

    private val _meticulousTestMessage = MutableStateFlow<String?>(null)
    val meticulousTestMessage: StateFlow<String?> = _meticulousTestMessage.asStateFlow()

    val pendingSyncCount: StateFlow<Int> = repository.pendingSyncCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _activeBrew = MutableStateFlow(
        defaultActiveBrewStateFor(brewModeStore?.load() ?: BrewMode.ESPRESSO)
    )
    val activeBrew: StateFlow<ActiveBrewState> = _activeBrew.asStateFlow()

    private val _ledgerState = MutableStateFlow(LedgerUiState())
    val ledgerState: StateFlow<LedgerUiState> = _ledgerState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _isBackupBusy = MutableStateFlow(false)
    val isBackupBusy: StateFlow<Boolean> = _isBackupBusy.asStateFlow()

    private val _pendingRestoreBackup = MutableStateFlow<AppBackupSnapshot?>(null)
    val pendingRestoreBackup: StateFlow<AppBackupSnapshot?> = _pendingRestoreBackup.asStateFlow()

    private val _preferencesRestoredSignal = MutableStateFlow(0)
    val preferencesRestoredSignal: StateFlow<Int> = _preferencesRestoredSignal.asStateFlow()

    val filteredBrews: StateFlow<List<BrewEntryEntity>> = combine(
        allBrews,
        allBeans,
        _ledgerState
    ) { brews, beans, filterState ->
        val beansById = beans.associateBy { it.id }
        val beansByNameLower = beans.associateBy { it.name.lowercase(Locale.ROOT) }
        brews.filter { brew ->
            val matchesFilter = when (filterState.filter) {
                LedgerFilter.ALL -> true
                LedgerFilter.FAVORITES -> brew.isFavorite
                LedgerFilter.DIALED_IN -> brew.isDialedIn
            }
            val brewMode = BrewMode.fromNameOrDefault(brew.brewMethod)
            val matchesMethod = when (filterState.methodFilter) {
                LedgerMethodFilter.ALL -> true
                LedgerMethodFilter.ESPRESSO -> brewMode == BrewMode.ESPRESSO
                LedgerMethodFilter.FILTER -> brewMode == BrewMode.FILTER
            }
            val matchesBean = filterState.selectedBeanFilterId == null ||
                brew.coffeeBeanId == filterState.selectedBeanFilterId
            val matchesProcess = filterState.selectedProcessFilter == null || run {
                val matchedBean = brew.coffeeBeanId?.let { beansById[it] }
                    ?: beansByNameLower[brew.coffeeNameSnapshot.lowercase(Locale.ROOT)]
                matchedBean != null &&
                    com.brewledger.app.ui.i18n.BeanLocalizer.localize(
                        matchedBean,
                        com.brewledger.app.ui.i18n.AppLanguage.ENGLISH
                    ).processCategory == filterState.selectedProcessFilter
            }
            val brewLocation = BrewLocationType.fromNameOrDefault(brew.locationType)
            val matchesLocation = filterState.locationFilter == null || brewLocation == filterState.locationFilter
            val query = filterState.searchQuery.trim().lowercase(Locale.ROOT)
            val matchesQuery = query.isEmpty() ||
                brew.coffeeNameSnapshot.lowercase(Locale.ROOT).contains(query) ||
                com.brewledger.app.ui.i18n.BeanLocalizer.allSearchableTextFor(brew.coffeeNameSnapshot)
                    .lowercase(Locale.ROOT).contains(query) ||
                brew.roasterSnapshot.lowercase(Locale.ROOT).contains(query) ||
                brew.tastingNotes.lowercase(Locale.ROOT).contains(query) ||
                brew.dryAromaNotes.lowercase(Locale.ROOT).contains(query) ||
                brew.cooledNotes.lowercase(Locale.ROOT).contains(query) ||
                brew.grindSize.lowercase(Locale.ROOT).contains(query) ||
                brew.locationName.lowercase(Locale.ROOT).contains(query) ||
                brewLocation.label.lowercase(Locale.ROOT).contains(query) ||
                ((brew.meticulousShotId != null || brew.hasShotGraph) && "meticulous".contains(query))
            matchesFilter && matchesMethod && matchesBean && matchesProcess && matchesLocation && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var timerJob: Job? = null
    private var timerBaseMillis: Long = 0L
    private var discoveryJob: Job? = null
    private val filterScaleRecorder = FilterScaleRecorder()
    private var currentPourSchedule: List<PourStep> = BrewMath.buildJoachimPourSchedule(200.0, 5)
    private var pendingPatchedMeticulousProfileJson: String? = null
    @Volatile
    private var suppressNextMeticulousShotPull: Boolean = false
    private var lastDialTriggerMillis: Long = 0L

    init {
        viewModelScope.launch {
            repository.seedInitialDataIfEmpty()
            activeBeans.collect { beans ->
                val shelfBean = beans.firstOrNull { it.isOnShelf }
                if (_activeBrew.value.selectedBeanId == null && shelfBean != null) {
                    selectBeanForBrewing(shelfBean, autoLoadRecipe = true)
                }
            }
        }
        meticulousMonitor?.let { monitor ->
            viewModelScope.launch {
                monitor.shotCompletedEvents.collect {
                    _meticulousShotPrepActive.value = false
                    _meticulousAutoBrewArmed.value = false
                    if (suppressNextMeticulousShotPull) {
                        suppressNextMeticulousShotPull = false
                        return@collect
                    }
                    val cfg = meticulousConfig.value
                    if (cfg.isEnabled && cfg.autoFillOnShotComplete && _activeBrew.value.brewMode == BrewMode.ESPRESSO) {
                        pullLastShotAfterExtraction()
                    }
                }
            }
            viewModelScope.launch {
                monitor.liveState.collect { live ->
                    val cfg = meticulousConfig.value
                    val active = _activeBrew.value
                    if (!cfg.isEnabled) return@collect
                    val isConnected = live.status == MeticulousConnectionStatus.CONNECTED ||
                        live.status == MeticulousConnectionStatus.EXTRACTING
                    if (!isConnected) return@collect

                    if (live.status == MeticulousConnectionStatus.EXTRACTING) {
                        _meticulousAutoBrewArmed.value = false
                    } else if (_meticulousAutoBrewArmed.value && active.brewMode == BrewMode.ESPRESSO) {
                        // Background AutoBrew: start extraction once the machine is hot, even if the phone is asleep.
                        val m = live.machineState.lowercase(Locale.ROOT)
                        val sn = live.stageName.lowercase(Locale.ROOT)
                        val target = live.targetTempC ?: active.temperatureCelsius
                        val ready = m.contains("click") || m.contains("ready") ||
                            sn.contains("click") || sn.contains("ready") ||
                            (live.temperatureC > 40.0 && (target - live.temperatureC) <= 0.8)
                        if (ready) {
                            _meticulousAutoBrewArmed.value = false
                            pushToBrewMeticulous()
                        }
                    }

                    // One-tap / long-press on Meticulous dial with "Cadence Pour-Over" profile:
                    // start Filter brew on phone immediately without requiring arming, and stop
                    // the dummy machine profile so Meticulous stays idle with scale streaming.
                    if (live.status == MeticulousConnectionStatus.EXTRACTING &&
                        MeticulousProfilePatcher.isCadencePourOverProfile(live.activeProfileName)
                    ) {
                        val now = System.currentTimeMillis()
                        if (!active.isTimerRunning &&
                            active.timerPhase != TimerPhase.DONE &&
                            now - lastDialTriggerMillis > 4_000L
                        ) {
                            lastDialTriggerMillis = now
                            suppressNextMeticulousShotPull = true
                            _filterAutoStartArmed.value = false
                            filterScaleRecorder.reset()
                            if (active.brewMode != BrewMode.FILTER) {
                                setBrewMode(BrewMode.FILTER)
                            }
                            if (cfg.baseUrl.isNotBlank()) {
                                viewModelScope.launch {
                                    meticulousApiClient.executeAction(cfg.baseUrl, "stop")
                                }
                            }
                            primaryTimerAction()
                            _snackbarMessage.value = "Pour-over started from Meticulous dial"
                        }
                        return@collect
                    }

                    if (active.brewMode != BrewMode.FILTER) return@collect

                    if (_filterAutoStartArmed.value && !active.isTimerRunning && active.timerPhase != TimerPhase.DONE) {
                        if (filterScaleRecorder.shouldAutoStart(live.weightGrams)) {
                            _filterAutoStartArmed.value = false
                            filterScaleRecorder.reset()
                            primaryTimerAction()
                        }
                    } else if (active.isTimerRunning) {
                        val schedule = currentPourSchedule.ifEmpty {
                            BrewMath.buildJoachimPourSchedule(active.yieldGrams, active.pourCount)
                        }
                        val autoStop = filterScaleRecorder.onScaleReading(
                            elapsedSec = active.timeSeconds,
                            weightGrams = live.weightGrams,
                            gravimetricFlowGps = live.flowMlPerSec,
                            targetWaterGrams = active.yieldGrams,
                            schedule = schedule,
                            profileName = "${active.filterDripper.label} Pour-Over"
                        )
                        if (autoStop != null) {
                            timerJob?.cancel()
                            timerJob = null
                            filterScaleRecorder.reset()
                            _activeBrew.update { st ->
                                st.copy(
                                    brewStep = BrewStep.EVALUATION,
                                    timerPhase = TimerPhase.DONE,
                                    timeSeconds = autoStop.finalTimeSeconds,
                                    yieldGrams = if (autoStop.finalWaterGrams >= 10.0) autoStop.finalWaterGrams else st.yieldGrams,
                                    pendingShotTelemetry = autoStop.telemetry,
                                    showStirReminder = autoStop.finalTimeSeconds >= 5.0,
                                    loadedFromLabel = "Meticulous Scale • ${BrewMath.formatGrams(autoStop.finalWaterGrams)}"
                                )
                            }
                            emitBrewCompleted(
                                mode = BrewMode.FILTER,
                                yieldGrams = autoStop.finalWaterGrams,
                                timeSeconds = autoStop.finalTimeSeconds
                            )
                            val stopPrefix = if (autoStop.reason == FilterScaleRecorder.AutoStopReason.DRAWDOWN_COMPLETE) {
                                "Drawdown complete"
                            } else {
                                "Pour-over auto-stopped"
                            }
                            _snackbarMessage.value = "$stopPrefix (${BrewMath.formatGrams(autoStop.finalWaterGrams)} in ${BrewMath.formatMinSec(autoStop.finalTimeSeconds)})"
                        }
                    }
                }
            }
        }
    }

    private val _brewCompletedEvents = MutableSharedFlow<BrewCompletionNotification>(extraBufferCapacity = 4)
    val brewCompletedEvents: SharedFlow<BrewCompletionNotification> = _brewCompletedEvents.asSharedFlow()

    private fun emitBrewCompleted(mode: BrewMode, yieldGrams: Double, timeSeconds: Double) {
        val state = _activeBrew.value
        val beanName = allBeans.value.firstOrNull { it.id == state.selectedBeanId }?.name
            ?: state.customCoffeeName
        val timeText = if (mode == BrewMode.FILTER) {
            BrewMath.formatMinSec(timeSeconds)
        } else {
            BrewMath.formatSeconds(timeSeconds)
        }
        val summary = "${BrewMath.formatGrams(yieldGrams)} in $timeText"
        _brewCompletedEvents.tryEmit(
            BrewCompletionNotification(
                mode = mode,
                beanName = beanName,
                summary = summary
            )
        )
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun toggleBrewMode() {
        val next = if (_activeBrew.value.brewMode == BrewMode.ESPRESSO) {
            BrewMode.FILTER
        } else {
            BrewMode.ESPRESSO
        }
        setBrewMode(next)
    }

    fun setBrewMode(mode: BrewMode) {
        if (_activeBrew.value.brewMode == mode) return
        brewModeStore?.save(mode)
        stopTimerInternal(resetElapsed = true)
        if (mode == BrewMode.FILTER) {
            // Joachim Morceau's Substance Café V60 defaults: 12g / 200g / 91°C / 5 pours / 3:00-3:15
            _activeBrew.update {
                it.copy(
                    brewMode = BrewMode.FILTER,
                    grindSize = "19.0",
                    doseGrams = 12.0,
                    yieldGrams = 200.0,
                    temperatureCelsius = 91.0,
                    pourCount = 5,
                    timeSeconds = 190.0,
                    filterDripper = FilterDripper.HARIO_V60_01,
                    filterPaper = FilterPaper.CAFEC_ABACA,
                    showStirReminder = false,
                    loadedFromLabel = "V60 preset • 12g / 200g • 5 pours"
                )
            }
        } else {
            // User's preferred Substance Bloom espresso defaults
            _activeBrew.update {
                it.copy(
                    brewMode = BrewMode.ESPRESSO,
                    shotStyle = ShotStyle.SUBSTANCE_BLOOMING,
                    pressureProfile = PressureProfile.BLOOMING,
                    drinkType = DrinkType.ESPRESSO,
                    grindSize = "17.0",
                    doseGrams = 20.0,
                    yieldGrams = 54.0,
                    preInfusionSeconds = 18.0,
                    timeSeconds = 28.0,
                    temperatureCelsius = 91.0,
                    showStirReminder = false,
                    loadedFromLabel = "Substance Bloom espresso defaults"
                )
            }
        }
    }

    fun selectBeanForBrewing(bean: CoffeeBeanEntity, autoLoadRecipe: Boolean = true) {
        viewModelScope.launch {
            val currentMode = _activeBrew.value.brewMode
            val dialedIn = if (autoLoadRecipe) repository.getDialedInBrewForBean(bean.id) else null
            val latest = if (autoLoadRecipe && dialedIn == null) {
                repository.getLatestBrewForBean(bean.id)
            } else {
                null
            }
            val candidate = dialedIn ?: latest
            val template = candidate?.takeIf { BrewMode.fromNameOrDefault(it.brewMethod) == currentMode }

            stopTimerInternal(resetElapsed = true)

            if (template != null) {
                applyTemplateToState(template, bean.id, bean.name, if (dialedIn != null) "Loaded Dialed-In recipe" else "Loaded last brew")
            } else {
                val isFrozenBag = BeanStorageState.fromNameOrDefault(bean.storageState) == BeanStorageState.FROZEN
                if (currentMode == BrewMode.FILTER) {
                    _activeBrew.update {
                        it.copy(
                            selectedBeanId = bean.id,
                            customCoffeeName = bean.name,
                            grindSize = "19.0",
                            doseGrams = 12.0,
                            yieldGrams = 200.0,
                            temperatureCelsius = 91.0,
                            pourCount = 5,
                            timeSeconds = 190.0,
                            frozenDose = isFrozenBag,
                            dryAromaNotes = "",
                            tastingNotes = "",
                            cooledNotes = "",
                            tdsInput = "",
                            sweetness = 0,
                            clarity = 0,
                            acidity = 0,
                            body = 0,
                            isFavorite = false,
                            isDialedIn = false,
                            showStirReminder = false,
                            loadedFromLabel = "V60 preset • 12g / 200g • 5 pours"
                        )
                    }
                } else {
                    _activeBrew.update {
                        it.copy(
                            selectedBeanId = bean.id,
                            customCoffeeName = bean.name,
                            shotStyle = ShotStyle.SUBSTANCE_BLOOMING,
                            pressureProfile = PressureProfile.BLOOMING,
                            drinkType = DrinkType.ESPRESSO,
                            grindSize = "17.0",
                            doseGrams = 20.0,
                            yieldGrams = 54.0,
                            preInfusionSeconds = 18.0,
                            timeSeconds = 28.0,
                            temperatureCelsius = 91.0,
                            frozenDose = isFrozenBag,
                            dryAromaNotes = "",
                            tastingNotes = "",
                            cooledNotes = "",
                            tdsInput = "",
                            sweetness = 0,
                            clarity = 0,
                            acidity = 0,
                            body = 0,
                            isFavorite = false,
                            isDialedIn = false,
                            showStirReminder = false,
                            loadedFromLabel = "Substance Bloom preset • 20g → 54g • 91°C"
                        )
                    }
                }
            }
        }
    }

    private fun applyTemplateToState(
        entry: BrewEntryEntity,
        beanId: Long?,
        coffeeName: String,
        label: String
    ) {
        val parsedTags = entry.puckPrepTags
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        val entryMode = BrewMode.fromNameOrDefault(entry.brewMethod)
        brewModeStore?.save(entryMode)
        _activeBrew.update {
            it.copy(
                brewStep = BrewStep.EXTRACTION,
                brewMode = entryMode,
                selectedBeanId = beanId,
                customCoffeeName = coffeeName,
                shotStyle = ShotStyle.fromNameOrDefault(entry.shotStyle),
                pressureProfile = PressureProfile.fromNameOrDefault(entry.pressureProfile),
                drinkType = DrinkType.fromNameOrDefault(entry.drinkType),
                milkType = MilkType.fromNameOrDefault(entry.milkType)
                    .takeIf { m -> m != MilkType.NONE } ?: MilkType.FRESH_WHOLE,
                filterDripper = FilterDripper.fromNameOrDefault(entry.dripper),
                filterPaper = FilterPaper.fromNameOrDefault(entry.filterPaper),
                pourCount = if (entry.pourCount > 0) entry.pourCount else 5,
                grindSize = entry.grindSize,
                doseGrams = entry.doseGrams,
                yieldGrams = entry.yieldGrams,
                preInfusionSeconds = entry.preInfusionSeconds,
                timeSeconds = entry.timeSeconds,
                temperatureCelsius = entry.temperatureCelsius,
                frozenDose = entry.frozenDose,
                puckPrepTags = parsedTags,
                extractionLevel = ExtractionLevel.fromNameOrDefault(entry.extractionLevel),
                sweetness = 0,
                clarity = 0,
                acidity = 0,
                body = 0,
                isFavorite = false,
                isDialedIn = false,
                dryAromaNotes = "",
                tastingNotes = "",
                cooledNotes = "",
                tdsInput = "",
                showStirReminder = false,
                loadedFromLabel = label
            )
        }
    }

    fun loadBrewIntoTracker(entry: BrewEntryEntity) {
        stopTimerInternal(resetElapsed = true)
        applyTemplateToState(entry, entry.coffeeBeanId, entry.coffeeNameSnapshot, "Loaded from Ledger")
        _snackbarMessage.value = "Recipe loaded into Brew tracker"
    }

    fun selectShotStyle(style: ShotStyle) {
        _activeBrew.update { state ->
            state.copy(
                shotStyle = style,
                selectedProfileKey = style.name,
                selectedProfileName = style.label,
                selectedProfileDescription = style.description,
                targetMinSec = style.targetMinSec,
                targetMaxSec = style.targetMaxSec,
                ringScaleMaxSec = style.ringScaleMaxSec,
                pressureProfile = style.defaultPressure,
                yieldGrams = BrewMath.yieldForRatio(state.doseGrams, style.defaultRatio),
                preInfusionSeconds = style.defaultPreInfusionSec
            )
        }
    }

    fun selectShotProfile(profile: ShotProfileEntity) {
        pendingPatchedMeticulousProfileJson = null
        val parsedMet = profile.meticulousProfileJson
            ?.takeIf { it.isNotBlank() }
            ?.let { MeticulousProfilePatcher.extractEditableProfile(it).getOrNull() }
        _activeBrew.update { state ->
            val nextYield = parsedMet?.finalWeightG?.takeIf { it in 5.0..500.0 }
                ?: BrewMath.yieldForRatio(state.doseGrams, profile.defaultRatio)
            val nextTemp = parsedMet?.temperatureC?.takeIf { it in 70.0..100.0 }
                ?: state.temperatureCelsius
            state.copy(
                shotStyle = ShotStyle.fromNameOrDefault(profile.profileKey),
                selectedProfileKey = profile.profileKey,
                selectedProfileName = profile.name,
                selectedProfileDescription = profile.description,
                targetMinSec = profile.targetMinSec,
                targetMaxSec = profile.targetMaxSec,
                ringScaleMaxSec = profile.ringScaleMaxSec,
                pressureProfile = PressureProfile.fromNameOrDefault(profile.defaultPressure),
                yieldGrams = nextYield,
                temperatureCelsius = nextTemp,
                preInfusionSeconds = profile.defaultPreInfusionSec
            )
        }
    }

    fun saveShotProfile(
        profile: ShotProfileEntity,
        selectAfterSave: Boolean = true,
        syncToMeticulous: Boolean = false,
        meticulousEdits: MeticulousProfilePatcher.MeticulousProfileEdits? = null
    ) {
        viewModelScope.launch {
            val id = repository.saveShotProfile(profile)
            val saved = profile.copy(id = id)
            if (selectAfterSave || _activeBrew.value.selectedProfileKey == saved.profileKey) {
                selectShotProfile(saved)
            }
            val baseUrl = meticulousConfig.value.baseUrl
            if (syncToMeticulous && !saved.meticulousProfileJson.isNullOrBlank()) {
                if (baseUrl.isBlank()) {
                    _snackbarMessage.value = "Saved \"${saved.name}\" locally (Meticulous not configured)"
                    return@launch
                }
                _isLoadingMeticulous.value = true
                val remoteRaw = saved.meticulousProfileId
                    ?.takeIf { it.isNotBlank() }
                    ?.let { metId -> meticulousApiClient.getProfileRaw(baseUrl, metId).getOrNull() }
                val payloadToSave = when {
                    remoteRaw != null && meticulousEdits != null ->
                        MeticulousProfilePatcher.applyEdits(remoteRaw, meticulousEdits)
                            .getOrNull()?.patchedJson ?: saved.meticulousProfileJson
                    else -> saved.meticulousProfileJson
                }
                val saveRes = meticulousApiClient.saveProfile(baseUrl, payloadToSave)
                if (saveRes.isSuccess && _activeBrew.value.selectedProfileKey == saved.profileKey) {
                    pendingPatchedMeticulousProfileJson = null
                    meticulousApiClient.loadProfileFromJson(baseUrl, payloadToSave)
                }
                _isLoadingMeticulous.value = false
                _snackbarMessage.value = if (saveRes.isSuccess) {
                    "Saved \"${saved.name}\" & updated Meticulous"
                } else {
                    "Saved \"${saved.name}\" locally (Meticulous sync failed)"
                }
            } else {
                _snackbarMessage.value = if (profile.id == 0L) {
                    "Added profile \"${saved.name}\""
                } else {
                    "Updated profile \"${saved.name}\""
                }
            }
        }
    }

    fun deleteShotProfile(profile: ShotProfileEntity) {
        if (profile.id == 0L) return
        viewModelScope.launch {
            repository.deleteShotProfile(profile)
            if (_activeBrew.value.selectedProfileKey == profile.profileKey) {
                val fallback = shotProfiles.value.firstOrNull { it.id != profile.id }
                if (fallback != null) {
                    selectShotProfile(fallback)
                } else {
                    selectShotStyle(ShotStyle.SUBSTANCE_BLOOMING)
                }
            }
            _snackbarMessage.value = "Deleted profile \"${profile.name}\""
        }
    }

    fun reorderShotProfiles(orderedIds: List<Long>) {
        viewModelScope.launch {
            repository.reorderShotProfiles(orderedIds)
        }
    }

    fun selectPressureProfile(profile: PressureProfile) {
        _activeBrew.update { it.copy(pressureProfile = profile) }
    }

    fun selectDrinkType(drink: DrinkType) {
        _activeBrew.update { it.copy(drinkType = drink) }
    }

    fun selectMilkType(milk: MilkType) {
        _activeBrew.update { it.copy(milkType = milk) }
    }

    fun selectFilterDripper(dripper: FilterDripper) {
        _activeBrew.update { it.copy(filterDripper = dripper) }
    }

    fun selectFilterPaper(paper: FilterPaper) {
        _activeBrew.update { it.copy(filterPaper = paper) }
    }

    fun updatePourCount(count: Int) {
        _activeBrew.update { it.copy(pourCount = count.coerceIn(1, 8)) }
    }

    fun updateGrindSize(value: String) {
        _activeBrew.update { it.copy(grindSize = value) }
    }

    fun stepGrindSize(delta: Double) {
        val current = _activeBrew.value.grindSize.toDoubleOrNull()
        if (current != null) {
            val next = (((current + delta).coerceAtLeast(0.0)) * 10.0).roundToInt() / 10.0
            _activeBrew.update { it.copy(grindSize = String.format(Locale.US, "%.1f", next)) }
        }
    }

    fun updateDose(grams: Double) {
        val clamped = ((grams.coerceIn(5.0, 50.0)) * 10.0).roundToInt() / 10.0
        _activeBrew.update { it.copy(doseGrams = clamped) }
    }

    fun updateYield(grams: Double) {
        val maxYield = if (_activeBrew.value.brewMode == BrewMode.FILTER) 1000.0 else 180.0
        val clamped = ((grams.coerceIn(5.0, maxYield)) * 10.0).roundToInt() / 10.0
        _activeBrew.update { it.copy(yieldGrams = clamped) }
    }

    fun applyTargetRatio(ratio: Double) {
        _activeBrew.update { state ->
            state.copy(yieldGrams = BrewMath.yieldForRatio(state.doseGrams, ratio))
        }
    }

    fun updatePreInfusionSeconds(seconds: Double) {
        val clamped = ((seconds.coerceIn(0.0, 90.0)) * 10.0).roundToInt() / 10.0
        _activeBrew.update { state ->
            state.copy(
                preInfusionSeconds = clamped,
                timeSeconds = state.timeSeconds.coerceAtLeast(clamped)
            )
        }
    }

    fun updateTimeSeconds(seconds: Double) {
        val maxSec = if (_activeBrew.value.brewMode == BrewMode.FILTER) 600.0 else 180.0
        val clamped = ((seconds.coerceIn(0.0, maxSec)) * 10.0).roundToInt() / 10.0
        _activeBrew.update {
            it.copy(
                timeSeconds = clamped,
                timerElapsedMillis = (clamped * 1000L).toLong()
            )
        }
    }

    fun updateTemperature(celsius: Double) {
        val clamped = ((celsius.coerceIn(80.0, 100.0)) * 2.0).roundToInt() / 2.0
        _activeBrew.update { it.copy(temperatureCelsius = clamped) }
    }

    fun toggleFrozenDose() {
        _activeBrew.update { it.copy(frozenDose = !it.frozenDose) }
    }

    fun togglePuckPrepTag(tag: String) {
        _activeBrew.update { state ->
            val updated = if (tag in state.puckPrepTags) {
                state.puckPrepTags - tag
            } else {
                state.puckPrepTags + tag
            }
            state.copy(puckPrepTags = updated)
        }
    }

    fun setExtractionLevel(level: ExtractionLevel) {
        _activeBrew.update { it.copy(extractionLevel = level) }
    }

    fun applySuggestedTweak(tweak: SuggestedTweak, label: String) {
        val state = _activeBrew.value
        when (tweak) {
            is SuggestedTweak.GrindDelta -> stepGrindSize(tweak.delta)
            is SuggestedTweak.YieldDelta -> updateYield(state.yieldGrams + tweak.deltaGrams)
            is SuggestedTweak.TempDelta -> updateTemperature(state.temperatureCelsius + tweak.deltaCelsius)
            is SuggestedTweak.BloomDelta -> updatePreInfusionSeconds(state.preInfusionSeconds + tweak.deltaSeconds)
            is SuggestedTweak.PourCountDelta -> updatePourCount(state.pourCount + tweak.deltaPours)
        }
        _snackbarMessage.value = "Applied: $label"
    }

    fun setSensoryScore(dimension: String, score: Int) {
        _activeBrew.update { state ->
            when (dimension) {
                "sweetness" -> state.copy(sweetness = if (state.sweetness == score) 0 else score)
                "clarity" -> state.copy(clarity = if (state.clarity == score) 0 else score)
                "acidity" -> state.copy(acidity = if (state.acidity == score) 0 else score)
                "body" -> state.copy(body = if (state.body == score) 0 else score)
                else -> state
            }
        }
    }

    fun toggleActiveFavorite() {
        _activeBrew.update { it.copy(isFavorite = !it.isFavorite) }
    }

    fun toggleActiveDialedIn() {
        _activeBrew.update { it.copy(isDialedIn = !it.isDialedIn) }
    }

    fun updateDryAromaNotes(notes: String) {
        _activeBrew.update { it.copy(dryAromaNotes = notes) }
    }

    fun updateTastingNotes(notes: String) {
        _activeBrew.update { it.copy(tastingNotes = notes) }
    }

    fun updateCooledNotes(notes: String) {
        _activeBrew.update { it.copy(cooledNotes = notes) }
    }

    fun updateTdsInput(value: String) {
        val cleaned = value.filter { it.isDigit() || it == '.' || it == ',' }
        if (cleaned.length <= 5) {
            _activeBrew.update { it.copy(tdsInput = cleaned) }
        }
    }

    fun dismissStirReminder() {
        _activeBrew.update { it.copy(showStirReminder = false) }
    }

    fun primaryTimerAction() {
        val state = _activeBrew.value
        if (state.brewMode == BrewMode.FILTER) {
            if (state.isTimerRunning) {
                stopShotTimer()
            } else {
                startFilterTimer()
            }
            return
        }

        when (state.timerPhase) {
            TimerPhase.IDLE, TimerPhase.DONE -> startPreInfusionTimer()
            TimerPhase.PRE_INFUSION -> markFirstDrop()
            TimerPhase.EXTRACTING -> stopShotTimer()
        }
    }

    private fun startFilterTimer() {
        val startOffset = if (_activeBrew.value.timerPhase == TimerPhase.DONE) 0L else _activeBrew.value.timerElapsedMillis
        timerBaseMillis = System.currentTimeMillis() - startOffset
        _activeBrew.update {
            it.copy(
                timerPhase = TimerPhase.EXTRACTING,
                timerElapsedMillis = startOffset,
                timeSeconds = ((startOffset / 100.0).roundToInt()) / 10.0,
                showStirReminder = false
            )
        }
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                val elapsed = System.currentTimeMillis() - timerBaseMillis
                val seconds = ((elapsed / 100.0).roundToInt()) / 10.0
                _activeBrew.update { state ->
                    state.copy(
                        timerElapsedMillis = elapsed,
                        timeSeconds = seconds
                    )
                }
                delay(100L)
            }
        }
    }

    private fun startPreInfusionTimer() {
        val startOffset = if (_activeBrew.value.timerPhase == TimerPhase.DONE) 0L else _activeBrew.value.timerElapsedMillis
        timerBaseMillis = System.currentTimeMillis() - startOffset
        _activeBrew.update {
            it.copy(
                timerPhase = TimerPhase.PRE_INFUSION,
                timerElapsedMillis = startOffset,
                preInfusionSeconds = 0.0,
                timeSeconds = 0.0,
                showStirReminder = false
            )
        }
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                val elapsed = System.currentTimeMillis() - timerBaseMillis
                val seconds = ((elapsed / 100.0).roundToInt()) / 10.0
                _activeBrew.update { state ->
                    state.copy(
                        timerElapsedMillis = elapsed,
                        timeSeconds = seconds,
                        preInfusionSeconds = if (state.timerPhase == TimerPhase.PRE_INFUSION) {
                            seconds
                        } else {
                            state.preInfusionSeconds
                        }
                    )
                }
                delay(100L)
            }
        }
    }

    fun markFirstDrop() {
        if (_activeBrew.value.timerPhase != TimerPhase.PRE_INFUSION) return
        _activeBrew.update { state ->
            state.copy(
                timerPhase = TimerPhase.EXTRACTING,
                preInfusionSeconds = state.timeSeconds
            )
        }
    }

    fun stopShotTimer(autoAdvanceToEvaluation: Boolean = true) {
        timerJob?.cancel()
        timerJob = null
        val current = _activeBrew.value
        val filterResult = if (current.brewMode == BrewMode.FILTER && filterScaleRecorder.sampleCount() >= 2) {
            val schedule = currentPourSchedule.ifEmpty {
                BrewMath.buildJoachimPourSchedule(current.yieldGrams, current.pourCount)
            }
            val liveWeight = meticulousLiveState.value.weightGrams
            filterScaleRecorder.finishManual(
                elapsedSec = current.timeSeconds,
                currentWeightGrams = liveWeight,
                targetWaterGrams = current.yieldGrams,
                schedule = schedule,
                profileName = "${current.filterDripper.label} Pour-Over"
            ).also { filterScaleRecorder.reset() }
        } else {
            null
        }
        val finalYield = if (filterResult != null && filterResult.finalWaterGrams >= 10.0) {
            filterResult.finalWaterGrams
        } else {
            current.yieldGrams
        }
        _activeBrew.update {
            it.copy(
                brewStep = if (autoAdvanceToEvaluation) BrewStep.EVALUATION else it.brewStep,
                timerPhase = TimerPhase.DONE,
                showStirReminder = it.timeSeconds >= 5.0,
                yieldGrams = finalYield,
                pendingShotTelemetry = filterResult?.telemetry ?: it.pendingShotTelemetry,
                loadedFromLabel = if (filterResult != null) {
                    "Meticulous Scale • ${BrewMath.formatGrams(filterResult.finalWaterGrams)}"
                } else {
                    it.loadedFromLabel
                }
            )
        }
        if (autoAdvanceToEvaluation && current.timeSeconds >= 3.0) {
            emitBrewCompleted(
                mode = current.brewMode,
                yieldGrams = finalYield,
                timeSeconds = current.timeSeconds
            )
        }
    }

    fun resetShotTimer() {
        stopTimerInternal(resetElapsed = true)
        filterScaleRecorder.reset()
        _filterAutoStartArmed.value = false
        _activeBrew.update {
            it.copy(
                preInfusionSeconds = if (it.brewMode == BrewMode.ESPRESSO) 0.0 else it.preInfusionSeconds,
                timeSeconds = 0.0,
                showStirReminder = false
            )
        }
    }

    private fun stopTimerInternal(resetElapsed: Boolean) {
        timerJob?.cancel()
        timerJob = null
        _activeBrew.update {
            it.copy(
                timerPhase = TimerPhase.IDLE,
                timerElapsedMillis = if (resetElapsed) 0L else it.timerElapsedMillis
            )
        }
    }

    fun setBrewLocationType(locationType: BrewLocationType) {
        _activeBrew.update { it.copy(locationType = locationType) }
    }

    fun updateBrewLocationName(locationName: String) {
        _activeBrew.update { it.copy(locationName = locationName) }
    }

    fun goToEvaluation() {
        if (_activeBrew.value.isTimerRunning) {
            stopShotTimer(autoAdvanceToEvaluation = false)
        }
        _activeBrew.update {
            it.copy(
                brewStep = BrewStep.EVALUATION,
                showStirReminder = it.timeSeconds >= 5.0
            )
        }
    }

    fun goToExtraction() {
        _activeBrew.update { it.copy(brewStep = BrewStep.EXTRACTION) }
    }

    fun logCurrentShot(onLogged: () -> Unit = {}) {
        val state = _activeBrew.value
        val selectedBean = allBeans.value.firstOrNull { it.id == state.selectedBeanId }
        val equip = equipment.value
        val isFilter = state.brewMode == BrewMode.FILTER

        stopTimerInternal(resetElapsed = true)
        filterScaleRecorder.reset()
        _filterAutoStartArmed.value = false

        val espressoWaterLabel = buildList {
            equip?.waterProfile?.takeIf { it.isNotBlank() }?.let { add(it) }
            equip?.waterTdsPpm?.let { add("$it ppm") }
        }.joinToString(" • ")

        val filterWaterLabel = buildList {
            equip?.filterWaterProfile?.takeIf { it.isNotBlank() }?.let { add(it) }
            equip?.filterWaterTdsPpm?.let { add("$it ppm") }
        }.joinToString(" • ").ifBlank { espressoWaterLabel }

        val waterLabel = if (isFilter) filterWaterLabel else espressoWaterLabel
        val grinderLabel = if (isFilter) {
            equip?.filterGrinder?.takeIf { it.isNotBlank() } ?: equip?.grinder.orEmpty()
        } else {
            equip?.grinder.orEmpty()
        }

        val resolvedLocationType = state.locationType
        val resolvedLocationName = if (resolvedLocationType == BrewLocationType.COFFEE_SHOP) {
            state.locationName.trim()
        } else {
            ""
        }

        val entry = BrewEntryEntity(
            coffeeBeanId = selectedBean?.id,
            coffeeNameSnapshot = selectedBean?.name ?: state.customCoffeeName.ifBlank { "House Coffee" },
            roasterSnapshot = selectedBean?.roaster.orEmpty(),
            brewMethod = state.brewMode.name,
            shotStyle = if (ShotStyle.entries.any { it.name == state.selectedProfileKey }) {
                state.selectedProfileKey
            } else {
                state.selectedProfileName.ifBlank { state.shotStyle.name }
            },
            pressureProfile = state.pressureProfile.name,
            drinkType = if (isFilter) DrinkType.ESPRESSO.name else state.drinkType.name,
            milkType = if (!isFilter && state.drinkType.usesMilk) state.milkType.name else MilkType.NONE.name,
            pourCount = if (isFilter) state.pourCount else 0,
            dripper = if (isFilter) state.filterDripper.label else "",
            filterPaper = if (isFilter) state.filterPaper.label else "",
            grindSize = state.grindSize.ifBlank { "—" },
            doseGrams = state.doseGrams,
            yieldGrams = state.yieldGrams,
            preInfusionSeconds = if (isFilter) 30.0 else state.preInfusionSeconds,
            timeSeconds = state.timeSeconds,
            temperatureCelsius = state.temperatureCelsius,
            paperFilter = false,
            puckScreen = false,
            frozenDose = state.frozenDose,
            puckPrepTags = if (isFilter) "High Agitation Spirals" else state.puckPrepTags.joinToString(","),
            extractionLevel = state.extractionLevel.name,
            sweetness = state.sweetness,
            clarity = state.clarity,
            acidity = state.acidity,
            body = state.body,
            isFavorite = state.isFavorite,
            isDialedIn = state.isDialedIn,
            dryAromaNotes = state.dryAromaNotes.trim(),
            tastingNotes = state.tastingNotes.trim(),
            cooledNotes = state.cooledNotes.trim(),
            tdsPercent = state.parsedTds,
            extractionYieldPercent = state.computedEyPercent,
            machineSnapshot = if (isFilter) state.filterDripper.label else equip?.machine.orEmpty(),
            grinderSnapshot = grinderLabel,
            basketSnapshot = if (isFilter) state.filterPaper.label else equip?.basket.orEmpty(),
            waterSnapshot = waterLabel,
            createdAt = System.currentTimeMillis(),
            meticulousShotId = state.pendingMeticulousShotId,
            hasShotGraph = state.pendingShotTelemetry != null,
            locationType = resolvedLocationType.name,
            locationName = resolvedLocationName
        )

        viewModelScope.launch {
            pendingPatchedMeticulousProfileJson = null
            if (state.pendingShotTelemetry != null) {
                repository.logBrewWithTelemetry(entry, state.pendingShotTelemetry)
            } else {
                repository.logBrew(entry)
            }
            pushMeticulousRatingIfApplicable(entry, showFeedback = false)
            // Auto-decrement remaining bag weight on Shelf beans (skip when drinking at a Coffee Shop)
            if (selectedBean != null &&
                selectedBean.isOnShelf &&
                selectedBean.remainingGrams != null &&
                resolvedLocationType != BrewLocationType.COFFEE_SHOP
            ) {
                val updatedRemaining = ((selectedBean.remainingGrams - state.doseGrams).coerceAtLeast(0.0) * 10.0)
                    .roundToInt() / 10.0
                repository.saveBean(selectedBean.copy(remainingGrams = updatedRemaining))
            }
            _activeBrew.value = if (isFilter) {
                ActiveBrewState(
                    brewMode = BrewMode.FILTER,
                    brewStep = BrewStep.EXTRACTION,
                    selectedBeanId = selectedBean?.id,
                    customCoffeeName = selectedBean?.name ?: state.customCoffeeName,
                    grindSize = "19.0",
                    doseGrams = 12.0,
                    yieldGrams = 200.0,
                    temperatureCelsius = 91.0,
                    pourCount = 5,
                    timeSeconds = 190.0,
                    filterDripper = FilterDripper.HARIO_V60_01,
                    filterPaper = FilterPaper.CAFEC_ABACA,
                    loadedFromLabel = "V60 preset • 12g / 200g • 5 pours"
                )
            } else {
                ActiveBrewState(
                    brewMode = BrewMode.ESPRESSO,
                    brewStep = BrewStep.EXTRACTION,
                    selectedBeanId = selectedBean?.id,
                    customCoffeeName = selectedBean?.name ?: state.customCoffeeName,
                    loadedFromLabel = "Substance Bloom preset • 20g → 54g • 91°C"
                )
            }
            _snackbarMessage.value = when {
                entry.isDialedIn -> "Dialed-in ${state.brewMode.label.lowercase()} saved ✓"
                resolvedLocationType == BrewLocationType.COFFEE_SHOP && resolvedLocationName.isNotBlank() ->
                    "Coffee shop brew saved ($resolvedLocationName)"
                isFilter -> "Filter brew saved to Cadence"
                else -> "Espresso shot saved to Cadence"
            }
            onLogged()
        }
    }

    fun logCoffeeShopDrink(
        locationName: String,
        coffeeName: String,
        roaster: String,
        brewMode: BrewMode,
        drinkType: DrinkType,
        milkType: MilkType,
        extractionLevel: ExtractionLevel,
        isFavorite: Boolean,
        tastingNotes: String,
        createdAt: Long = System.currentTimeMillis()
    ) {
        val trimmedShop = locationName.trim()
        val trimmedCoffee = coffeeName.trim().ifBlank {
            if (trimmedShop.isNotBlank()) trimmedShop else "Coffee Shop Drink"
        }
        val isFilter = brewMode == BrewMode.FILTER
        val entry = BrewEntryEntity(
            coffeeBeanId = null,
            coffeeNameSnapshot = trimmedCoffee,
            roasterSnapshot = roaster.trim(),
            brewMethod = brewMode.name,
            shotStyle = if (isFilter) "Filter" else ShotStyle.CLASSIC_9_BAR.name,
            pressureProfile = PressureProfile.BAR_9.name,
            drinkType = if (isFilter) DrinkType.ESPRESSO.name else drinkType.name,
            milkType = if (!isFilter && drinkType.usesMilk) milkType.name else MilkType.NONE.name,
            pourCount = 0,
            dripper = "",
            filterPaper = "",
            grindSize = "—",
            doseGrams = 0.0,
            yieldGrams = 0.0,
            preInfusionSeconds = 0.0,
            timeSeconds = 0.0,
            temperatureCelsius = 0.0,
            extractionLevel = extractionLevel.name,
            isFavorite = isFavorite,
            isDialedIn = false,
            tastingNotes = tastingNotes.trim(),
            createdAt = createdAt,
            locationType = BrewLocationType.COFFEE_SHOP.name,
            locationName = trimmedShop
        )
        viewModelScope.launch {
            repository.logBrew(entry)
            _snackbarMessage.value = if (trimmedShop.isNotBlank()) {
                "Coffee shop drink saved ($trimmedShop)"
            } else {
                "Coffee shop drink saved"
            }
        }
    }

    fun updateLedgerSearch(query: String) {
        _ledgerState.update { it.copy(searchQuery = query) }
    }

    fun setLedgerFilter(filter: LedgerFilter) {
        _ledgerState.update { it.copy(filter = filter) }
    }

    fun setLedgerMethodFilter(methodFilter: LedgerMethodFilter) {
        _ledgerState.update { it.copy(methodFilter = methodFilter) }
    }

    fun setLedgerBeanFilter(beanId: Long?) {
        _ledgerState.update { it.copy(selectedBeanFilterId = beanId, selectedProcessFilter = null) }
    }

    fun setLedgerProcessFilter(processCategory: String?) {
        _ledgerState.update { it.copy(selectedProcessFilter = processCategory, selectedBeanFilterId = null) }
    }

    fun setLedgerLocationFilter(locationType: BrewLocationType?) {
        _ledgerState.update { it.copy(locationFilter = locationType) }
    }

    fun clearAllLedgerFilters() {
        _ledgerState.update {
            it.copy(
                filter = LedgerFilter.ALL,
                methodFilter = LedgerMethodFilter.ALL,
                selectedBeanFilterId = null,
                selectedProcessFilter = null,
                locationFilter = null
            )
        }
    }

    fun addBeanToShelf(bean: CoffeeBeanEntity, bagWeightGrams: Double) {
        val safeWeight = bagWeightGrams.coerceAtLeast(0.0)
        viewModelScope.launch {
            repository.saveBean(
                bean.copy(
                    isOnShelf = true,
                    remainingGrams = safeWeight,
                    bagWeightGrams = safeWeight
                )
            )
            _snackbarMessage.value = "${bean.name} added to Shelf (${BrewMath.formatGrams(safeWeight)})"
        }
    }

    fun removeBeanFromShelf(bean: CoffeeBeanEntity) {
        viewModelScope.launch {
            repository.saveBean(
                bean.copy(
                    isOnShelf = false,
                    remainingGrams = null
                )
            )
            _snackbarMessage.value = "${bean.name} removed from Shelf"
        }
    }

    fun updateBeanRemainingGrams(bean: CoffeeBeanEntity, remainingGrams: Double) {
        val safeWeight = (remainingGrams.coerceAtLeast(0.0) * 10.0).roundToInt() / 10.0
        viewModelScope.launch {
            repository.saveBean(
                bean.copy(
                    isOnShelf = true,
                    remainingGrams = safeWeight,
                    bagWeightGrams = bean.bagWeightGrams?.let { maxOf(it, safeWeight) } ?: safeWeight
                )
            )
        }
    }

    fun toggleBrewFavorite(entry: BrewEntryEntity) {
        viewModelScope.launch {
            val nextFav = !entry.isFavorite
            repository.toggleFavorite(entry.id, nextFav)
            pushMeticulousRatingIfApplicable(entry.copy(isFavorite = nextFav), showFeedback = false)
        }
    }

    fun toggleBrewDialedIn(entry: BrewEntryEntity) {
        viewModelScope.launch {
            val nextDialed = !entry.isDialedIn
            repository.toggleDialedIn(entry.id, nextDialed)
            pushMeticulousRatingIfApplicable(entry.copy(isDialedIn = nextDialed), showFeedback = false)
        }
    }

    fun updateBrewEntry(entry: BrewEntryEntity) {
        viewModelScope.launch {
            repository.updateBrew(entry)
            pushMeticulousRatingIfApplicable(entry, showFeedback = false)
            _snackbarMessage.value = "BrewLog entry updated"
        }
    }

    fun deleteBrewEntry(entry: BrewEntryEntity) {
        viewModelScope.launch {
            repository.deleteBrew(entry)
            _snackbarMessage.value = "Brew removed from BrewLog"
        }
    }

    fun saveBean(bean: CoffeeBeanEntity, selectForBrewing: Boolean = false) {
        viewModelScope.launch {
            val id = repository.saveBean(bean)
            val saved = bean.copy(id = id)
            if (selectForBrewing || _activeBrew.value.selectedBeanId == null) {
                selectBeanForBrewing(saved, autoLoadRecipe = false)
            }
            _snackbarMessage.value = if (bean.id == 0L) "Added ${bean.name}" else "Updated ${bean.name}"
        }
    }

    fun deleteBean(bean: CoffeeBeanEntity) {
        viewModelScope.launch {
            repository.deleteBean(bean)
            _snackbarMessage.value = "Removed ${bean.name}"
        }
    }

    fun saveEquipment(profile: EquipmentProfileEntity) {
        viewModelScope.launch {
            repository.saveEquipment(profile)
            _snackbarMessage.value = "Equipment & water profile saved"
        }
    }

    // ---- Google Sheets Auto-Sync Actions ----

    fun enableAutoSyncAfterAuth(accountEmail: String? = null) {
        viewModelScope.launch {
            val previousEmail = syncConfig.value.accountEmail
            val normalizedNewEmail = accountEmail?.trim()?.takeIf { it.isNotBlank() }
            val isSwitchingAccount = normalizedNewEmail != null &&
                !previousEmail.isNullOrBlank() &&
                !normalizedNewEmail.equals(previousEmail, ignoreCase = true)

            if (isSwitchingAccount) {
                syncScheduler?.cancelAllSyncWork()
                repository.resetAllSyncMetadata()
            }

            syncConfigStore?.update { current ->
                if (isSwitchingAccount) {
                    SyncConfigState(
                        isAutoSyncEnabled = true,
                        accountEmail = normalizedNewEmail,
                        syncStatus = SyncStatus.IDLE,
                        lastErrorMessage = null
                    )
                } else {
                    current.copy(
                        isAutoSyncEnabled = true,
                        accountEmail = normalizedNewEmail ?: current.accountEmail,
                        syncStatus = SyncStatus.IDLE,
                        lastErrorMessage = null
                    )
                }
            }
            syncScheduler?.schedulePeriodicSync()
            triggerManualSync(showSnackbarOnSuccess = true)
        }
    }

    fun disableAutoSync() {
        syncScheduler?.cancelAllSyncWork()
        syncConfigStore?.update {
            it.copy(
                isAutoSyncEnabled = false,
                syncStatus = SyncStatus.DISABLED,
                lastErrorMessage = null
            )
        }
        _snackbarMessage.value = "Google Sheets auto-sync paused"
    }

    fun reportSyncError(message: String) {
        syncConfigStore?.update {
            it.copy(
                syncStatus = if (it.isAutoSyncEnabled) SyncStatus.ERROR else SyncStatus.DISABLED,
                lastErrorMessage = message
            )
        }
        _snackbarMessage.value = message
    }

    fun triggerManualSync(
        showSnackbarOnSuccess: Boolean = true,
        skipDiscovery: Boolean = false
    ) {
        val engine = syncEngine ?: return
        viewModelScope.launch {
            when (val outcome = engine.sync(forceEvenIfDisabled = true, skipDiscovery = skipDiscovery)) {
                is SyncOutcome.Success -> {
                    if (outcome.stats.pulled > 0) {
                        _preferencesRestoredSignal.update { it + 1 }
                    }
                    if (showSnackbarOnSuccess) {
                        _snackbarMessage.value = "Google Sheets synced: ${outcome.stats.formatSummary()}"
                    }
                }
                SyncOutcome.ReauthRequired -> {
                    _snackbarMessage.value = "Google authorization needed to sync"
                }
                SyncOutcome.SpreadsheetMissing -> {
                    _snackbarMessage.value = "Linked spreadsheet missing — tap Recreate Sheet"
                }
                is SyncOutcome.RetryLater -> {
                    syncScheduler?.enqueueImmediateSync()
                    if (showSnackbarOnSuccess) {
                        _snackbarMessage.value = "Offline — queued to sync automatically when online"
                    }
                }
                is SyncOutcome.PermanentError -> {
                    _snackbarMessage.value = outcome.reason
                }
                SyncOutcome.Disabled -> Unit
            }
        }
    }

    fun syncOnForegroundIfEnabled() {
        val config = syncConfig.value
        if (!config.isAutoSyncEnabled) return
        if (config.syncStatus == SyncStatus.REAUTH_REQUIRED ||
            config.syncStatus == SyncStatus.SPREADSHEET_MISSING ||
            config.syncStatus == SyncStatus.SYNCING
        ) {
            return
        }
        syncScheduler?.enqueueImmediateSync()
    }

    fun linkExistingSpreadsheet(rawInput: String) {
        val sheetId = GoogleSheetsApiClient.extractSpreadsheetIdFromInput(rawInput)
        if (sheetId == null) {
            _snackbarMessage.value = "Invalid Google Sheets URL or ID"
            return
        }
        viewModelScope.launch {
            repository.resetAllSyncMetadata()
            syncConfigStore?.update {
                it.copy(
                    isAutoSyncEnabled = true,
                    spreadsheetId = sheetId,
                    spreadsheetUrl = "https://docs.google.com/spreadsheets/d/$sheetId",
                    lastSyncedAtMillis = null,
                    lastStateHashes = emptyMap(),
                    syncStatus = SyncStatus.IDLE,
                    lastErrorMessage = null
                )
            }
            syncScheduler?.schedulePeriodicSync()
            triggerManualSync(showSnackbarOnSuccess = true, skipDiscovery = true)
        }
    }

    fun recreateSpreadsheet() {
        viewModelScope.launch {
            repository.resetAllSyncMetadata()
            syncConfigStore?.update {
                it.copy(
                    spreadsheetId = null,
                    spreadsheetUrl = null,
                    spreadsheetTitle = null,
                    lastStateHashes = emptyMap(),
                    syncStatus = SyncStatus.IDLE,
                    lastErrorMessage = null
                )
            }
            triggerManualSync(showSnackbarOnSuccess = true, skipDiscovery = true)
        }
    }

    fun disconnectGoogleSheets(onRevoke: (suspend () -> Unit)? = null) {
        viewModelScope.launch {
            syncScheduler?.cancelAllSyncWork()
            runCatching { onRevoke?.invoke() }
            repository.resetAllSyncMetadata()
            syncConfigStore?.clearConnection()
            _snackbarMessage.value = "Disconnected from Google Sheets (your spreadsheet remains in Drive)"
        }
    }

    // ---- Local Backup (JSON & CSV) ----

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun exportBackupJson(appVersion: String, onReady: (String) -> Unit) {
        val manager = localBackupManager ?: return
        viewModelScope.launch {
            _isBackupBusy.value = true
            try {
                val payload = manager.exportJson(appVersion)
                onReady(payload)
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "Failed to build JSON backup"
            } finally {
                _isBackupBusy.value = false
            }
        }
    }

    fun exportBrewsCsv(onReady: (String) -> Unit) {
        val manager = localBackupManager ?: return
        viewModelScope.launch {
            _isBackupBusy.value = true
            try {
                val csv = manager.exportBrewsCsv()
                onReady(csv)
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "Failed to build brews CSV"
            } finally {
                _isBackupBusy.value = false
            }
        }
    }

    fun exportBeansCsv(onReady: (String) -> Unit) {
        val manager = localBackupManager ?: return
        viewModelScope.launch {
            _isBackupBusy.value = true
            try {
                val csv = manager.exportBeansCsv()
                onReady(csv)
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "Failed to build beans CSV"
            } finally {
                _isBackupBusy.value = false
            }
        }
    }

    fun prepareJsonRestore(rawJson: String) {
        val manager = localBackupManager ?: return
        val result = manager.parseJsonBackup(rawJson)
        result.onSuccess { snapshot ->
            _pendingRestoreBackup.value = snapshot
        }.onFailure { err ->
            _snackbarMessage.value = err.message ?: "Invalid Cadence JSON backup file"
        }
    }

    fun cancelJsonRestore() {
        _pendingRestoreBackup.value = null
    }

    fun confirmJsonRestore(replaceExisting: Boolean) {
        val manager = localBackupManager ?: return
        val snapshot = _pendingRestoreBackup.value ?: return
        _pendingRestoreBackup.value = null
        viewModelScope.launch {
            _isBackupBusy.value = true
            try {
                val stats = manager.restoreJsonBackup(snapshot, replaceExisting = replaceExisting)
                if (stats.preferencesRestored) {
                    _preferencesRestoredSignal.update { it + 1 }
                }
                val parts = buildList {
                    add("${stats.brewsRestored} brews")
                    add("${stats.beansRestored} beans")
                    if (stats.telemetryRestored > 0) add("${stats.telemetryRestored} graphs")
                    if (stats.profilesRestored > 0) add("${stats.profilesRestored} profiles")
                }
                _snackbarMessage.value = "Restored ${parts.joinToString(", ")}"
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "Failed to restore JSON backup"
            } finally {
                _isBackupBusy.value = false
            }
        }
    }

    fun importBrewsCsv(rawCsv: String) {
        val manager = localBackupManager ?: return
        viewModelScope.launch {
            _isBackupBusy.value = true
            try {
                val result = manager.importBrewsCsv(rawCsv)
                result.onSuccess { stats ->
                    _snackbarMessage.value = "CSV imported: ${stats.brewsImported} added, ${stats.brewsUpdated} updated"
                }.onFailure { err ->
                    _snackbarMessage.value = err.message ?: "Failed to import CSV"
                }
            } finally {
                _isBackupBusy.value = false
            }
        }
    }

    // === Meticulous Espresso Integration ===

    fun observeShotTelemetry(brewId: Long): Flow<ShotTelemetryEntity?> =
        repository.observeTelemetryForBrew(brewId)

    fun clearPendingShotTelemetry() {
        val dismissedId = _activeBrew.value.pendingMeticulousShotId
        if (!dismissedId.isNullOrBlank()) {
            meticulousConfigStore?.update { it.copy(lastAutoFilledShotId = dismissedId) }
        }
        _activeBrew.update {
            it.copy(pendingShotTelemetry = null, pendingMeticulousShotId = null)
        }
    }

    private fun isMeticulousKeepAwakeActive(): Boolean =
        _activeBrew.value.isTimerRunning ||
            _filterAutoStartArmed.value ||
            _meticulousShotPrepActive.value ||
            _meticulousAutoBrewArmed.value

    private var keepAliveWatchdog: Job? = null

    /**
     * Safety net: a forgotten armed / preheat state must not keep the Meticulous awake forever.
     * After [METICULOUS_KEEP_ALIVE_TIMEOUT_MS] without an extraction, AutoBrew and prep are cleared.
     */
    private fun restartKeepAliveWatchdog() {
        keepAliveWatchdog?.cancel()
        keepAliveWatchdog = viewModelScope.launch {
            delay(METICULOUS_KEEP_ALIVE_TIMEOUT_MS)
            if (meticulousLiveState.value.status != MeticulousConnectionStatus.EXTRACTING &&
                (_meticulousAutoBrewArmed.value || _meticulousShotPrepActive.value)
            ) {
                _meticulousAutoBrewArmed.value = false
                _meticulousShotPrepActive.value = false
                _snackbarMessage.value = "AutoBrew / preheat timed out after 15 min"
            }
        }
    }

    fun setMeticulousAutoBrewArmed(armed: Boolean) {
        _meticulousAutoBrewArmed.value = armed
        if (armed) {
            _meticulousShotPrepActive.value = true
            restartKeepAliveWatchdog()
        }
    }

    fun shouldKeepMeticulousAliveInBackground(): Boolean =
        _activeBrew.value.isTimerRunning ||
            _meticulousShotPrepActive.value ||
            _meticulousAutoBrewArmed.value ||
            meticulousLiveState.value.status == MeticulousConnectionStatus.EXTRACTING

    fun notifyMeticulousUserActivity() {
        meticulousMonitor?.notifyUserActivity()
    }

    fun wakeMeticulousConnection() {
        startMeticulousMonitoringIfEnabled()
    }

    fun startMeticulousMonitoringIfEnabled() {
        val cfg = meticulousConfig.value
        if (cfg.isEnabled && cfg.baseUrl.isNotBlank()) {
            meticulousMonitor?.start(
                scope = viewModelScope,
                baseUrl = cfg.baseUrl,
                isKeepAwakeActive = ::isMeticulousKeepAwakeActive
            )
            if (cfg.autoFillOnShotComplete) {
                checkAndAutoPullFreshShotOnForeground()
            }
        } else {
            meticulousMonitor?.stop(disabled = !cfg.isEnabled)
        }
    }

    private fun checkAndAutoPullFreshShotOnForeground() {
        val cfg = meticulousConfig.value
        val active = _activeBrew.value
        if (!cfg.isEnabled || !cfg.autoFillOnShotComplete || cfg.baseUrl.isBlank()) return
        if (active.brewMode != BrewMode.ESPRESSO || active.isTimerRunning || active.pendingShotTelemetry != null) return

        viewModelScope.launch {
            val entry = meticulousApiClient.getLastShot(cfg.baseUrl).getOrNull() ?: return@launch
            val parsed = MeticulousShotMapper.mapHistoryEntry(entry, _activeBrew.value.doseGrams)
            val shotId = parsed.shotId ?: return@launch
            if (shotId == meticulousConfig.value.lastAutoFilledShotId) return@launch
            if (repository.hasMeticulousShot(shotId)) return@launch
            if (!MeticulousShotMapper.isFreshShot(parsed.timestampMillis)) return@launch

            meticulousConfigStore?.update { it.copy(lastAutoFilledShotId = shotId) }
            applyParsedShotToActiveBrew(parsed, sourceLabel = "Meticulous • ${parsed.profileName}")
            _snackbarMessage.value = "Auto-filled latest shot (${parsed.profileName} • ${BrewMath.formatGrams(parsed.yieldGrams)} in ${BrewMath.formatSeconds(parsed.timeSeconds)})"
        }
    }

    private fun pullLastShotAfterExtraction() {
        val cfg = meticulousConfig.value
        if (cfg.baseUrl.isBlank()) return
        val previousSeenId = cfg.lastAutoFilledShotId ?: _activeBrew.value.pendingMeticulousShotId

        viewModelScope.launch {
            // Meticulous backend can take ~0.5–2s after `extracting=false` to commit the shot to SQLite.
            val retryDelaysMs = listOf(800L, 1_200L, 1_800L)
            for (waitMs in retryDelaysMs) {
                delay(waitMs)
                val entry = meticulousApiClient.getLastShot(cfg.baseUrl).getOrNull() ?: continue
                val parsed = MeticulousShotMapper.mapHistoryEntry(entry, _activeBrew.value.doseGrams)
                val shotId = parsed.shotId
                if (shotId != null && shotId == previousSeenId) continue
                if (shotId != null && repository.hasMeticulousShot(shotId)) return@launch

                if (shotId != null) {
                    meticulousConfigStore?.update { it.copy(lastAutoFilledShotId = shotId) }
                }
                applyParsedShotToActiveBrew(parsed, sourceLabel = "Meticulous • ${parsed.profileName}")
                _activeBrew.update {
                    it.copy(
                        brewStep = BrewStep.EVALUATION,
                        timerPhase = TimerPhase.DONE,
                        showStirReminder = parsed.timeSeconds >= 5.0
                    )
                }
                emitBrewCompleted(
                    mode = BrewMode.ESPRESSO,
                    yieldGrams = parsed.yieldGrams,
                    timeSeconds = parsed.timeSeconds
                )
                _snackbarMessage.value = "Auto-filled from Meticulous (${parsed.profileName} • ${BrewMath.formatGrams(parsed.yieldGrams)} in ${BrewMath.formatSeconds(parsed.timeSeconds)})"
                return@launch
            }
        }
    }

    fun stopMeticulousMonitoring() {
        stopMeticulousDiscovery()
        meticulousMonitor?.stop(disabled = !meticulousConfig.value.isEnabled)
    }

    fun setMeticulousEnabled(enabled: Boolean) {
        meticulousConfigStore?.update { it.copy(isEnabled = enabled) }
        if (enabled) {
            startMeticulousMonitoringIfEnabled()
        } else {
            stopMeticulousDiscovery()
            meticulousMonitor?.stop(disabled = true)
            clearPendingShotTelemetry()
        }
    }

    fun setMeticulousAutoFill(enabled: Boolean) {
        meticulousConfigStore?.update { it.copy(autoFillOnShotComplete = enabled) }
    }

    fun setMeticulousBaseUrl(rawUrl: String, machineName: String? = null) {
        val normalized = meticulousApiClient.normalizeAndValidateBaseUrl(rawUrl).getOrElse {
            rawUrl.trim()
        }
        meticulousConfigStore?.update {
            it.copy(
                baseUrl = normalized,
                machineName = machineName ?: it.machineName
            )
        }
    }

    fun startMeticulousDiscovery() {
        val discovery = meticulousDiscovery ?: return
        discoveryJob?.cancel()
        _isScanningMachines.value = true
        discoveryJob = viewModelScope.launch {
            try {
                discovery.discoverMachines().collect { machines ->
                    _discoveredMachines.value = machines
                }
            } finally {
                _isScanningMachines.value = false
            }
        }
    }

    fun stopMeticulousDiscovery() {
        discoveryJob?.cancel()
        discoveryJob = null
        _isScanningMachines.value = false
    }

    fun testMeticulousConnection(urlOverride: String? = null) {
        val targetUrl = urlOverride ?: meticulousConfig.value.baseUrl
        viewModelScope.launch {
            _isLoadingMeticulous.value = true
            _meticulousTestMessage.value = null
            val normalized = meticulousApiClient.normalizeAndValidateBaseUrl(targetUrl).getOrElse { err ->
                _isLoadingMeticulous.value = false
                _meticulousTestMessage.value = err.message ?: "Invalid URL"
                _snackbarMessage.value = err.message ?: "Invalid Meticulous address"
                return@launch
            }
            val result = meticulousApiClient.getDeviceInfo(normalized)
            _isLoadingMeticulous.value = false
            result.onSuccess { info ->
                val name = info.name.ifBlank { info.hostname.ifBlank { "Meticulous" } }
                val fw = info.softwareVersion ?: info.firmware ?: ""
                meticulousConfigStore?.update {
                    it.copy(
                        baseUrl = normalized,
                        machineName = name,
                        lastConnectedAtMillis = System.currentTimeMillis()
                    )
                }
                _meticulousTestMessage.value = buildString {
                    append("Connected to $name")
                    if (fw.isNotBlank()) append(" ($fw)")
                }
                _snackbarMessage.value = _meticulousTestMessage.value
            }.onFailure { err ->
                val msg = err.message ?: "Could not reach Meticulous machine"
                _meticulousTestMessage.value = msg
                _snackbarMessage.value = msg
            }
        }
    }

    fun pullLastShotFromMeticulous(silentIfEmpty: Boolean = false) {
        val baseUrl = meticulousConfig.value.baseUrl
        if (baseUrl.isBlank()) {
            if (!silentIfEmpty) _snackbarMessage.value = "Set your Meticulous machine address in Beans & Gear first"
            return
        }
        viewModelScope.launch {
            _isLoadingMeticulous.value = true
            val result = meticulousApiClient.getLastShot(baseUrl)
            _isLoadingMeticulous.value = false
            result.onSuccess { entry ->
                if (entry == null) {
                    if (!silentIfEmpty) _snackbarMessage.value = "No recent shot found on Meticulous"
                    return@onSuccess
                }
                val parsed = MeticulousShotMapper.mapHistoryEntry(entry, _activeBrew.value.doseGrams)
                parsed.shotId?.let { id ->
                    meticulousConfigStore?.update { it.copy(lastAutoFilledShotId = id) }
                }
                applyParsedShotToActiveBrew(parsed, sourceLabel = "Meticulous • ${parsed.profileName}")
                _snackbarMessage.value = "Auto-filled from Meticulous (${parsed.profileName} • ${BrewMath.formatGrams(parsed.yieldGrams)} in ${BrewMath.formatSeconds(parsed.timeSeconds)})"
            }.onFailure { err ->
                if (!silentIfEmpty) {
                    _snackbarMessage.value = err.message ?: "Failed to fetch last shot from Meticulous"
                }
            }
        }
    }

    fun syncProfilesFromMeticulous() {
        val baseUrl = meticulousConfig.value.baseUrl
        if (baseUrl.isBlank()) {
            _snackbarMessage.value = "Set your Meticulous machine address first"
            return
        }
        viewModelScope.launch {
            _isLoadingMeticulous.value = true
            val result = meticulousApiClient.fetchAllProfilesWithRaw(baseUrl)
            _isLoadingMeticulous.value = false
            result.onSuccess { pairs ->
                val dose = _activeBrew.value.doseGrams
                var count = 0
                pairs.filter { (profile, _) -> profile.name.isNotBlank() }
                    .forEachIndexed { idx, (profile, rawJson) ->
                        val entity = MeticulousShotMapper.mapProfileToEntity(
                            profile = profile,
                            defaultDoseGrams = dose,
                            sortOrder = 200 + idx,
                            rawProfileJson = rawJson
                        )
                        repository.upsertMeticulousProfile(entity)
                        count++
                    }
                _snackbarMessage.value = "Synced $count Meticulous profile${if (count == 1) "" else "s"}"
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Failed to sync profiles from Meticulous"
            }
        }
    }

    suspend fun importMetProfilesProfile(
        urlOrUuid: String,
        pushToMachine: Boolean = true
    ): Result<ShotProfileEntity> {
        _isLoadingMeticulous.value = true
        return try {
            val rawJson = metProfilesClient.downloadProfileJson(urlOrUuid).getOrElse { err ->
                _snackbarMessage.value = err.message ?: "Failed to download profile from metprofiles.link"
                return Result.failure(err)
            }
            importProfileJsonInternal(rawJson, pushToMachine)
        } finally {
            _isLoadingMeticulous.value = false
        }
    }

    fun importLocalMeticulousProfileFile(rawJson: String, pushToMachine: Boolean = true) {
        viewModelScope.launch {
            _isLoadingMeticulous.value = true
            try {
                importProfileJsonInternal(rawJson, pushToMachine)
            } finally {
                _isLoadingMeticulous.value = false
            }
        }
    }

    private suspend fun importProfileJsonInternal(
        rawFullJson: String,
        pushToMachine: Boolean
    ): Result<ShotProfileEntity> {
        val (_, mappedEntity) = MeticulousShotMapper.parseProfileJson(
            rawJson = rawFullJson,
            defaultDoseGrams = _activeBrew.value.doseGrams,
            sortOrder = 200 + shotProfiles.value.size
        ).getOrElse { err ->
            _snackbarMessage.value = err.message ?: "Invalid Meticulous profile JSON"
            return Result.failure(err)
        }

        val saved = repository.upsertMeticulousProfile(mappedEntity)
        val baseUrl = meticulousConfig.value.baseUrl
        if (pushToMachine && baseUrl.isNotBlank()) {
            val pushRes = meticulousApiClient.saveProfile(baseUrl, rawFullJson)
            _snackbarMessage.value = if (pushRes.isSuccess) {
                "Imported \"${saved.name}\" to Cadence & Meticulous"
            } else {
                "Imported \"${saved.name}\" to Cadence (machine offline)"
            }
        } else {
            _snackbarMessage.value = "Imported \"${saved.name}\" to Cadence"
        }
        return Result.success(saved)
    }

    fun pushProfileToMeticulous(profile: ShotProfileEntity) {
        val baseUrl = meticulousConfig.value.baseUrl
        if (baseUrl.isBlank()) {
            _snackbarMessage.value = "Set your Meticulous machine address first"
            return
        }
        val jsonPayload = profile.meticulousProfileJson?.takeIf { it.isNotBlank() }
        if (jsonPayload == null) {
            _snackbarMessage.value = "Profile has no Meticulous JSON payload"
            return
        }
        viewModelScope.launch {
            _isLoadingMeticulous.value = true
            val res = meticulousApiClient.saveProfile(baseUrl, jsonPayload)
            _isLoadingMeticulous.value = false
            _snackbarMessage.value = if (res.isSuccess) {
                "Saved \"${profile.name}\" onto Meticulous"
            } else {
                res.exceptionOrNull()?.message ?: "Failed to send profile to Meticulous"
            }
        }
    }

    fun loadMeticulousHistory() {
        val baseUrl = meticulousConfig.value.baseUrl
        if (baseUrl.isBlank()) return
        viewModelScope.launch {
            _isLoadingMeticulous.value = true
            _importedMeticulousShotIds.value = repository.getImportedMeticulousShotIds()
            val result = meticulousApiClient.listHistory(baseUrl, maxResults = 30)
            _isLoadingMeticulous.value = false
            result.onSuccess { list ->
                _meticulousHistory.value = list
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Could not load Meticulous shot history"
            }
        }
    }

    fun importMeticulousHistoryShot(summaryEntry: MeticulousHistoryEntry, loadIntoBrewInstead: Boolean = false) {
        val baseUrl = meticulousConfig.value.baseUrl
        viewModelScope.launch {
            _isLoadingMeticulous.value = true
            val fullEntry = if (!summaryEntry.data.isNullOrEmpty()) {
                summaryEntry
            } else {
                val idToFetch = summaryEntry.id.ifBlank { summaryEntry.dbKey?.toString().orEmpty() }
                if (idToFetch.isBlank() || baseUrl.isBlank()) {
                    summaryEntry
                } else {
                    meticulousApiClient.fetchShotsByIds(baseUrl, listOf(idToFetch))
                        .getOrNull()
                        ?.firstOrNull()
                        ?: summaryEntry
                }
            }
            _isLoadingMeticulous.value = false

            val parsed = MeticulousShotMapper.mapHistoryEntry(fullEntry, _activeBrew.value.doseGrams)
            if (loadIntoBrewInstead) {
                applyParsedShotToActiveBrew(parsed, sourceLabel = "Meticulous • ${parsed.profileName}")
                _snackbarMessage.value = "Loaded ${parsed.profileName} into Brew tab"
            } else {
                saveParsedShotDirectly(parsed)
                _importedMeticulousShotIds.value = repository.getImportedMeticulousShotIds()
            }
        }
    }

    fun importAllMeticulousHistoryShots() {
        val baseUrl = meticulousConfig.value.baseUrl
        val history = _meticulousHistory.value
        if (history.isEmpty()) return
        viewModelScope.launch {
            _isLoadingMeticulous.value = true
            val alreadyImported = repository.getImportedMeticulousShotIds()
            val pendingEntries = history.filter { entry ->
                val key = entry.id.ifBlank { entry.dbKey?.toString().orEmpty() }
                key.isBlank() || key !in alreadyImported
            }
            if (pendingEntries.isEmpty()) {
                _isLoadingMeticulous.value = false
                _snackbarMessage.value = "All Meticulous shots are already imported"
                return@launch
            }

            val withData = pendingEntries.filter { !it.data.isNullOrEmpty() }
            val needFetch = pendingEntries.filter { it.data.isNullOrEmpty() }
            val fetchedByKey = mutableMapOf<String, MeticulousHistoryEntry>()
            if (baseUrl.isNotBlank() && needFetch.isNotEmpty()) {
                val idsToFetch = needFetch.mapNotNull { entry ->
                    entry.id.ifBlank { entry.dbKey?.toString().orEmpty() }.takeIf { it.isNotBlank() }
                }
                idsToFetch.chunked(10).forEach { batch ->
                    meticulousApiClient.fetchShotsByIds(baseUrl, batch)
                        .getOrNull()
                        ?.forEach { full ->
                            val key = full.id.ifBlank { full.dbKey?.toString().orEmpty() }
                            if (key.isNotBlank()) fetchedByKey[key] = full
                        }
                }
            }

            val resolvedEntries = buildList {
                addAll(withData)
                needFetch.forEach { summary ->
                    val key = summary.id.ifBlank { summary.dbKey?.toString().orEmpty() }
                    add(fetchedByKey[key] ?: summary)
                }
            }

            var importedCount = 0
            val currentDose = _activeBrew.value.doseGrams
            resolvedEntries.forEach { fullEntry ->
                val parsed = MeticulousShotMapper.mapHistoryEntry(fullEntry, currentDose)
                if (saveParsedShotDirectly(parsed, emitSnackbar = false)) {
                    importedCount += 1
                }
            }
            _importedMeticulousShotIds.value = repository.getImportedMeticulousShotIds()
            _isLoadingMeticulous.value = false
            _snackbarMessage.value = if (importedCount > 0) {
                "Imported $importedCount Meticulous shot${if (importedCount == 1) "" else "s"}"
            } else {
                "All Meticulous shots are already imported"
            }
        }
    }

    fun importMeticulousShotFile(rawJson: String, loadIntoBrewInstead: Boolean = false) {
        viewModelScope.launch {
            val parsedResult = MeticulousShotMapper.parseShotFile(rawJson, _activeBrew.value.doseGrams)
            parsedResult.onSuccess { parsed ->
                if (loadIntoBrewInstead) {
                    applyParsedShotToActiveBrew(parsed, sourceLabel = "Imported log • ${parsed.profileName}")
                    _snackbarMessage.value = "Loaded ${parsed.profileName} into Brew tab"
                } else {
                    saveParsedShotDirectly(parsed)
                    _importedMeticulousShotIds.value = repository.getImportedMeticulousShotIds()
                }
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Could not parse Meticulous shot file"
            }
        }
    }

    private suspend fun applyParsedShotToActiveBrew(parsed: ParsedMeticulousShot, sourceLabel: String) {
        val savedProfile = parsed.mappedProfile?.let { repository.upsertMeticulousProfile(it) }
        _activeBrew.update { state ->
            state.copy(
                brewMode = BrewMode.ESPRESSO,
                selectedProfileKey = savedProfile?.profileKey ?: state.selectedProfileKey,
                selectedProfileName = savedProfile?.name ?: parsed.profileName,
                selectedProfileDescription = savedProfile?.description ?: state.selectedProfileDescription,
                pressureProfile = parsed.pressureProfile,
                yieldGrams = parsed.yieldGrams,
                timeSeconds = parsed.timeSeconds,
                preInfusionSeconds = parsed.preInfusionSeconds,
                temperatureCelsius = parsed.temperatureCelsius,
                timerPhase = TimerPhase.DONE,
                timerElapsedMillis = (parsed.timeSeconds * 1000.0).toLong(),
                loadedFromLabel = sourceLabel,
                pendingShotTelemetry = parsed.telemetry,
                pendingMeticulousShotId = parsed.shotId
            )
        }
    }

    private suspend fun saveParsedShotDirectly(
        parsed: ParsedMeticulousShot,
        emitSnackbar: Boolean = true
    ): Boolean {
        val shotId = parsed.shotId
        if (shotId != null && repository.hasMeticulousShot(shotId)) {
            if (emitSnackbar) {
                _snackbarMessage.value = "Shot already imported in Past Brews"
            }
            return false
        }
        val savedProfile = parsed.mappedProfile?.let { repository.upsertMeticulousProfile(it) }
        val state = _activeBrew.value
        val selectedBean = allBeans.value.firstOrNull { it.id == state.selectedBeanId }
        val equip = equipment.value
        val waterLabel = buildList {
            equip?.waterProfile?.takeIf { it.isNotBlank() }?.let { add(it) }
            equip?.waterTdsPpm?.let { add("$it ppm") }
        }.joinToString(" • ")

        val machineName = meticulousConfig.value.machineName.ifBlank {
            equip?.machine?.ifBlank { "Meticulous Espresso" } ?: "Meticulous Espresso"
        }

        val entry = BrewEntryEntity(
            coffeeBeanId = selectedBean?.id,
            coffeeNameSnapshot = selectedBean?.name ?: state.customCoffeeName.ifBlank { "House Coffee" },
            roasterSnapshot = selectedBean?.roaster.orEmpty(),
            brewMethod = BrewMode.ESPRESSO.name,
            shotStyle = savedProfile?.name ?: parsed.profileName,
            pressureProfile = parsed.pressureProfile.name,
            drinkType = DrinkType.ESPRESSO.name,
            milkType = MilkType.NONE.name,
            grindSize = state.grindSize.ifBlank { "—" },
            doseGrams = state.doseGrams,
            yieldGrams = parsed.yieldGrams,
            preInfusionSeconds = parsed.preInfusionSeconds,
            timeSeconds = parsed.timeSeconds,
            temperatureCelsius = parsed.temperatureCelsius,
            machineSnapshot = machineName,
            grinderSnapshot = equip?.grinder.orEmpty(),
            basketSnapshot = equip?.basket.orEmpty(),
            waterSnapshot = waterLabel,
            createdAt = parsed.timestampMillis,
            meticulousShotId = shotId,
            hasShotGraph = parsed.telemetry.samplesJson.length > 2
        )
        repository.logBrewWithTelemetry(entry, parsed.telemetry)
        if (emitSnackbar) {
            _snackbarMessage.value = "Imported ${parsed.profileName} (${BrewMath.formatGrams(parsed.yieldGrams)} in ${BrewMath.formatSeconds(parsed.timeSeconds)})"
        }
        return true
    }

    // === Meticulous Scale (Tare, Bean Weighing, Filter Pour-Over) ===

    fun updateActivePourSchedule(schedule: List<PourStep>) {
        if (schedule.isNotEmpty()) {
            currentPourSchedule = schedule
        }
    }

    fun tareMeticulousScale() {
        val baseUrl = meticulousConfig.value.baseUrl
        if (baseUrl.isBlank()) {
            _snackbarMessage.value = "Set your Meticulous machine address in Beans & Gear first"
            return
        }
        viewModelScope.launch {
            val res = meticulousApiClient.tareScale(baseUrl)
            res.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Failed to tare Meticulous scale"
            }
        }
    }

    fun prepareMeticulousShot(profile: ShotProfileEntity) {
        val baseUrl = meticulousConfig.value.baseUrl
        val profileId = profile.meticulousProfileId?.takeIf { it.isNotBlank() }
        val storedJson = profile.meticulousProfileJson?.takeIf { it.isNotBlank() }
        val patchedJson = pendingPatchedMeticulousProfileJson
        if (baseUrl.isBlank()) {
            _snackbarMessage.value = "Set your Meticulous machine address in Beans & Gear first"
            return
        }
        if (profileId == null && storedJson == null && patchedJson == null) {
            _snackbarMessage.value = "Select a Meticulous-synced profile (M) to start a shot"
            return
        }
        viewModelScope.launch {
            _isLoadingMeticulous.value = true
            val loadRes = when {
                patchedJson != null -> meticulousApiClient.loadProfileFromJson(baseUrl, patchedJson)
                profileId != null -> {
                    val byIdRes = meticulousApiClient.loadProfileById(baseUrl, profileId)
                    if (byIdRes.isFailure && storedJson != null) {
                        meticulousApiClient.loadProfileFromJson(baseUrl, storedJson)
                    } else {
                        byIdRes
                    }
                }
                else -> meticulousApiClient.loadProfileFromJson(baseUrl, storedJson!!)
            }
            if (loadRes.isFailure) {
                _isLoadingMeticulous.value = false
                _snackbarMessage.value = loadRes.exceptionOrNull()?.message ?: "Failed to load profile on Meticulous"
                return@launch
            }
            val preheatRes = meticulousApiClient.executeAction(baseUrl, "preheat")
            if (preheatRes.isFailure) {
                // Fallback to start action if preheat endpoint is not separately supported
                meticulousApiClient.executeAction(baseUrl, "start")
            }
            _isLoadingMeticulous.value = false
            _meticulousShotPrepActive.value = true
            restartKeepAliveWatchdog()
            val suffix = if (patchedJson != null) " (dial-in adjusted)" else ""
            _snackbarMessage.value = "Heating ${profile.name}$suffix on Meticulous…"
        }
    }

    /**
     * Applies a saved dial-in prescription to the active Cadence brew AND, when Meticulous is
     * connected in Espresso mode, patches the active Meticulous profile JSON (`temperature`,
     * `final_weight`, pre-infusion `time` exit trigger) and loads it onto the machine via
     * `POST /api/v1/profile/load` without overwriting the user's saved profile library.
     */
    fun applyDialInPrescriptionToMeticulous(
        tip: NextDialInTip,
        selectedProfile: ShotProfileEntity?,
        localAppliedMessage: String
    ) {
        tip.suggestedGrind?.let { updateGrindSize(it) }
        tip.suggestedTempC?.let { updateTemperature(it) }
        tip.suggestedBloomSec?.let { updatePreInfusionSeconds(it) }
        tip.suggestedYieldGrams?.let { updateYield(it) }

        val cfg = meticulousConfig.value
        val active = _activeBrew.value
        val canPushToMachine = cfg.isEnabled &&
            cfg.baseUrl.isNotBlank() &&
            active.brewMode == BrewMode.ESPRESSO &&
            MeticulousProfilePatcher.hasMachineAdjustableParams(tip)

        if (!canPushToMachine) {
            _snackbarMessage.value = localAppliedMessage
            return
        }

        viewModelScope.launch {
            _isLoadingMeticulous.value = true
            val baseJson = selectedProfile?.meticulousProfileJson?.takeIf { it.isNotBlank() }
                ?: meticulousApiClient.getLastProfile(cfg.baseUrl).getOrNull()?.let { prof ->
                    runCatching {
                        MeticulousShotMapper.json.encodeToString(
                            com.brewledger.app.meticulous.MeticulousProfile.serializer(),
                            prof
                        )
                    }.getOrNull()
                }

            if (baseJson.isNullOrBlank()) {
                _isLoadingMeticulous.value = false
                _snackbarMessage.value = localAppliedMessage
                return@launch
            }

            val patched = MeticulousProfilePatcher.patchProfileJson(
                rawProfileJson = baseJson,
                temperatureC = tip.suggestedTempC,
                finalWeightG = tip.suggestedYieldGrams,
                preInfusionSec = tip.suggestedBloomSec
            ).getOrNull()

            if (patched == null) {
                _isLoadingMeticulous.value = false
                _snackbarMessage.value = localAppliedMessage
                return@launch
            }

            val pushRes = meticulousApiClient.loadProfileFromJson(cfg.baseUrl, patched.patchedJson)
            _isLoadingMeticulous.value = false
            if (pushRes.isSuccess) {
                pendingPatchedMeticulousProfileJson = patched.patchedJson
                val deltaText = patched.appliedChanges.joinToString(" · ")
                _snackbarMessage.value = if (deltaText.isNotBlank()) {
                    "Applied & loaded on Meticulous ($deltaText)"
                } else {
                    "Applied & loaded on Meticulous"
                }
            } else {
                _snackbarMessage.value = "$localAppliedMessage (Meticulous offline)"
            }
        }
    }

    /**
     * Explicitly pushes a `"like"`, `"dislike"`, or `null` rating to the Meticulous shot history.
     */
    fun rateMeticulousShot(entry: BrewEntryEntity, rating: String?) {
        viewModelScope.launch {
            pushMeticulousRatingIfApplicable(entry, explicitRating = rating, showFeedback = true)
        }
    }

    private suspend fun pushMeticulousRatingIfApplicable(
        entry: BrewEntryEntity,
        explicitRating: String? = null,
        showFeedback: Boolean = false
    ) {
        val cfg = meticulousConfig.value
        val shotId = entry.meticulousShotId?.takeIf { it.isNotBlank() && !it.startsWith("pourover:") }
        if (!cfg.isEnabled || cfg.baseUrl.isBlank() || shotId == null) return

        val rating = if (explicitRating != null || showFeedback) {
            explicitRating
        } else {
            val avg = DialInGuideData.averageSensoryScore(
                sweetness = entry.sweetness,
                clarity = entry.clarity,
                acidity = entry.acidity,
                body = entry.body
            )
            MeticulousShotMapper.computeMeticulousRating(
                isDialedIn = entry.isDialedIn,
                isFavorite = entry.isFavorite,
                extractionLevel = ExtractionLevel.fromNameOrDefault(entry.extractionLevel),
                avgSensoryScore = avg
            )
        }

        if (rating == null && !showFeedback) return
        val res = meticulousApiClient.rateShot(cfg.baseUrl, shotId, rating)
        if (showFeedback) {
            _snackbarMessage.value = if (res.isSuccess) {
                when (rating) {
                    "like" -> "Synced 👍 rating to Meticulous"
                    "dislike" -> "Synced 👎 rating to Meticulous"
                    else -> "Cleared rating on Meticulous"
                }
            } else {
                res.exceptionOrNull()?.message ?: "Failed to sync rating to Meticulous"
            }
        }
    }

    fun pushToBrewMeticulous() {
        val baseUrl = meticulousConfig.value.baseUrl
        _meticulousAutoBrewArmed.value = false
        if (baseUrl.isBlank()) return
        viewModelScope.launch {
            _isLoadingMeticulous.value = true
            val res = meticulousApiClient.executeAction(baseUrl, "continue")
                .recoverCatching {
                    meticulousApiClient.executeAction(baseUrl, "start").getOrThrow()
                }
            _isLoadingMeticulous.value = false
            res.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Failed to start brew on Meticulous"
            }
        }
    }

    fun stopMeticulousShot() {
        val baseUrl = meticulousConfig.value.baseUrl
        _meticulousShotPrepActive.value = false
        _meticulousAutoBrewArmed.value = false
        if (baseUrl.isBlank()) return
        viewModelScope.launch {
            meticulousApiClient.executeAction(baseUrl, "stop").onFailure { err ->
                _snackbarMessage.value = err.message ?: "Failed to stop Meticulous shot"
            }
        }
    }

    fun cancelMeticulousShotPrep() {
        _meticulousShotPrepActive.value = false
        _meticulousAutoBrewArmed.value = false
    }

    fun applyMeasuredWeightToDose() {
        val active = _activeBrew.value
        val live = meticulousLiveState.value
        if (active.isTimerRunning || live.status == MeticulousConnectionStatus.EXTRACTING) return
        val w = live.weightGrams
        if (!FilterScaleRecorder.isValidDoseWeight(w)) {
            _snackbarMessage.value = "Place coffee dose (0.5g–50g) on Meticulous scale"
            return
        }
        val rounded = (w * 10.0).roundToInt() / 10.0
        _activeBrew.update { it.copy(doseGrams = rounded) }
        _snackbarMessage.value = "Dose set to ${BrewMath.formatGrams(rounded)} from Meticulous scale"
    }

    fun toggleFilterAutoStartArmed() {
        val next = !_filterAutoStartArmed.value
        if (!next) {
            _filterAutoStartArmed.value = false
            return
        }
        filterScaleRecorder.reset()
        val cfg = meticulousConfig.value
        val live = meticulousLiveState.value
        val needsTare = cfg.isEnabled &&
            cfg.baseUrl.isNotBlank() &&
            live.status == MeticulousConnectionStatus.CONNECTED &&
            kotlin.math.abs(live.weightGrams) > 0.3
        if (needsTare) {
            viewModelScope.launch {
                meticulousApiClient.tareScale(cfg.baseUrl)
                delay(350L)
                filterScaleRecorder.reset()
                _filterAutoStartArmed.value = true
            }
        } else {
            _filterAutoStartArmed.value = true
        }
    }

    /**
     * One-time setup: saves the zero-heat, zero-flow "Cadence Pour-Over" trigger profile
     * onto the Meticulous machine so long-pressing it on the dial starts pour-over on the phone.
     */
    fun createCadencePourOverProfileOnMeticulous() {
        val baseUrl = meticulousConfig.value.baseUrl
        if (baseUrl.isBlank()) {
            _snackbarMessage.value = "Set your Meticulous machine address first"
            return
        }
        viewModelScope.launch {
            _isLoadingMeticulous.value = true
            val json = MeticulousProfilePatcher.buildCadencePourOverProfileJson()
            val res = meticulousApiClient.saveProfile(baseUrl, json)
            _isLoadingMeticulous.value = false
            res.onSuccess {
                _snackbarMessage.value = "\"${MeticulousProfilePatcher.CADENCE_POUROVER_PROFILE_NAME}\" saved on Meticulous"
            }.onFailure { err ->
                _snackbarMessage.value = "Failed to save profile: ${err.message ?: "error"}"
            }
        }
    }

    fun pullLastPourOverFromMeticulous() {
        val baseUrl = meticulousConfig.value.baseUrl
        if (baseUrl.isBlank()) {
            _snackbarMessage.value = "Set your Meticulous machine address in Beans & Gear first"
            return
        }
        viewModelScope.launch {
            _isLoadingMeticulous.value = true
            val res = meticulousApiClient.getLastPourOver(baseUrl)
            _isLoadingMeticulous.value = false
            res.onSuccess { entry ->
                if (entry == null) {
                    _snackbarMessage.value = "No Pour-Over session found on Meticulous"
                    return@onSuccess
                }
                val parsed = MeticulousShotMapper.mapPourOverEntry(entry)
                applyParsedPourOverToActiveBrew(parsed)
                _snackbarMessage.value = "Loaded Pour-Over (${BrewMath.formatGrams(parsed.waterGrams)} in ${BrewMath.formatMinSec(parsed.timeSeconds)})"
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Failed to fetch Pour-Over from Meticulous"
            }
        }
    }

    fun loadMeticulousPourOverHistory() {
        val baseUrl = meticulousConfig.value.baseUrl
        if (baseUrl.isBlank()) return
        viewModelScope.launch {
            _importedMeticulousShotIds.value = repository.getImportedMeticulousShotIds()
            meticulousApiClient.listPourOverHistory(baseUrl, maxResults = 25).onSuccess { list ->
                _meticulousPourOverHistory.value = list
            }
        }
    }

    fun importMeticulousPourOver(entry: MeticulousPourOverEntry, loadIntoBrewInstead: Boolean = false) {
        viewModelScope.launch {
            val parsed = MeticulousShotMapper.mapPourOverEntry(entry)
            if (loadIntoBrewInstead) {
                applyParsedPourOverToActiveBrew(parsed)
                _snackbarMessage.value = "Loaded ${parsed.profileName} into Filter Brew"
            } else {
                saveParsedPourOverDirectly(parsed)
                _importedMeticulousShotIds.value = repository.getImportedMeticulousShotIds()
            }
        }
    }

    private fun applyParsedPourOverToActiveBrew(parsed: ParsedPourOverSession) {
        _activeBrew.update { state ->
            state.copy(
                brewMode = BrewMode.FILTER,
                doseGrams = parsed.doseGrams ?: state.doseGrams,
                yieldGrams = parsed.waterGrams,
                timeSeconds = parsed.timeSeconds,
                temperatureCelsius = parsed.temperatureCelsius ?: state.temperatureCelsius,
                pourCount = parsed.pourCount.coerceIn(1, 8),
                timerPhase = TimerPhase.DONE,
                timerElapsedMillis = (parsed.timeSeconds * 1000.0).toLong(),
                loadedFromLabel = "Meticulous Pour-Over • ${parsed.profileName}",
                pendingShotTelemetry = parsed.telemetry,
                pendingMeticulousShotId = parsed.shotId
            )
        }
    }

    private suspend fun saveParsedPourOverDirectly(parsed: ParsedPourOverSession) {
        val shotId = parsed.shotId
        if (shotId != null && repository.hasMeticulousShot(shotId)) {
            _snackbarMessage.value = "Pour-Over already imported in Past Brews"
            return
        }
        val state = _activeBrew.value
        val selectedBean = allBeans.value.firstOrNull { it.id == state.selectedBeanId }
        val equip = equipment.value
        val waterLabel = buildList {
            equip?.waterProfile?.takeIf { it.isNotBlank() }?.let { add(it) }
            equip?.waterTdsPpm?.let { add("$it ppm") }
        }.joinToString(" • ")

        val entry = BrewEntryEntity(
            coffeeBeanId = selectedBean?.id,
            coffeeNameSnapshot = selectedBean?.name ?: state.customCoffeeName.ifBlank { "House Coffee" },
            roasterSnapshot = selectedBean?.roaster.orEmpty(),
            brewMethod = BrewMode.FILTER.name,
            shotStyle = parsed.profileName,
            pressureProfile = PressureProfile.FLOW_PROFILE.name,
            drinkType = DrinkType.ESPRESSO.name,
            milkType = MilkType.NONE.name,
            pourCount = parsed.pourCount,
            dripper = state.filterDripper.label,
            filterPaper = state.filterPaper.label,
            grindSize = state.grindSize.ifBlank { "—" },
            doseGrams = parsed.doseGrams ?: state.doseGrams,
            yieldGrams = parsed.waterGrams,
            preInfusionSeconds = 30.0,
            timeSeconds = parsed.timeSeconds,
            temperatureCelsius = parsed.temperatureCelsius ?: state.temperatureCelsius,
            machineSnapshot = state.filterDripper.label,
            grinderSnapshot = equip?.grinder.orEmpty(),
            basketSnapshot = state.filterPaper.label,
            waterSnapshot = waterLabel,
            createdAt = parsed.timestampMillis,
            meticulousShotId = shotId,
            hasShotGraph = parsed.telemetry.samplesJson.length > 2
        )
        repository.logBrewWithTelemetry(entry, parsed.telemetry)
        _snackbarMessage.value = "Imported Pour-Over (${BrewMath.formatGrams(parsed.waterGrams)} in ${BrewMath.formatMinSec(parsed.timeSeconds)})"
    }

    override fun onCleared() {
        super.onCleared()
        stopMeticulousMonitoring()
    }

    class Factory(
        private val repository: BrewRepository,
        private val syncConfigStore: SyncConfigStore? = null,
        private val syncEngine: SheetsSyncEngine? = null,
        private val syncScheduler: SyncWorkScheduler? = null,
        private val meticulousConfigStore: MeticulousConfigStore? = null,
        private val meticulousApiClient: MeticulousApiClient = MeticulousApiClient(),
        private val meticulousDiscovery: MeticulousNsdDiscovery? = null,
        private val meticulousMonitor: MeticulousLiveMonitor? = null,
        private val brewModeStore: BrewModeStore? = null,
        private val localBackupManager: LocalBackupManager? = null,
        private val metProfilesClient: MetProfilesClient = MetProfilesClient()
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BrewLedgerViewModel(
                repository = repository,
                syncConfigStore = syncConfigStore,
                syncEngine = syncEngine,
                syncScheduler = syncScheduler,
                meticulousConfigStore = meticulousConfigStore,
                meticulousApiClient = meticulousApiClient,
                meticulousDiscovery = meticulousDiscovery,
                meticulousMonitor = meticulousMonitor,
                brewModeStore = brewModeStore,
                localBackupManager = localBackupManager,
                metProfilesClient = metProfilesClient
            ) as T
        }
    }
}

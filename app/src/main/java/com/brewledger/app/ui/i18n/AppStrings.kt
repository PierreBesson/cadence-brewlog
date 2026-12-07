package com.brewledger.app.ui.i18n

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import com.brewledger.app.data.BeanStorageState
import com.brewledger.app.data.BrewLocationType
import com.brewledger.app.data.BrewMode
import com.brewledger.app.data.DrinkType
import com.brewledger.app.data.ExtractionLevel
import com.brewledger.app.data.MilkType
import com.brewledger.app.data.RoastLevel
import com.brewledger.app.ui.LedgerMethodFilter
import java.util.Locale

enum class AppLanguage(val code: String, val nativeName: String) {
    ENGLISH("en", "English"),
    FRENCH("fr", "Français"),
    CHINESE("zh", "中文");

    companion object {
        fun fromCode(code: String?): AppLanguage? =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) }

        fun systemDefault(): AppLanguage {
            val lang = Locale.getDefault().language.lowercase(Locale.ROOT)
            return when {
                lang.startsWith("fr") -> FRENCH
                lang.startsWith("zh") -> CHINESE
                else -> ENGLISH
            }
        }
    }
}

class LanguagePreferences(context: Context) {
    private val prefs = context.getSharedPreferences("brewlog_prefs", Context.MODE_PRIVATE)

    fun load(): AppLanguage {
        val saved = prefs.getString(KEY_LANGUAGE, null)
        return AppLanguage.fromCode(saved) ?: AppLanguage.systemDefault()
    }

    fun save(language: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.code).apply()
    }

    companion object {
        private const val KEY_LANGUAGE = "app_language"
    }
}

data class GuideDiagnosisText(
    val title: String,
    val symptom: String,
    val steps: List<String>
)

data class AppStrings(
    val language: AppLanguage,
    // Navigation & Top Bar
    val tabBrew: String,
    val tabLog: String,
    val tabBeans: String,
    val tabGuide: String,
    val titlePastBrews: String,
    val titleBeansAndGear: String,
    val titleDialInGuide: String,
    val modeEspresso: String,
    val modeFilter: String,
    // Brew Tracker — Step 1: Extraction
    val coffeeLabel: String,
    val selectCoffee: String,
    val noCoffeeSelected: String,
    val addOrManageBeans: String,
    val shotProfileHeader: String,
    val customProfile: String,
    val newProfileTitle: String,
    val editProfileTitle: String,
    val profileNameLabel: String,
    val profileDescriptionLabel: String,
    val profileRatioLabel: String,
    val profileBloomLabel: String,
    val profileMinSecLabel: String,
    val profileMaxSecLabel: String,
    val deleteLabel: String,
    val cancelLabel: String,
    val saveLabel: String,
    val startBloom: String,
    val startPull: String,
    val startTimer: String,
    val finishShot: String,
    val finishBrew: String,
    val resetLabel: String,
    val grindLabel: String,
    val tempLabel: String,
    val doseLabel: String,
    val yieldLabel: String,
    val waterLabel: String,
    val bloomLabel: String,
    val totalTimeLabel: String,
    val poursLabel: String,
    val ratioLabel: String,
    val pressureProfileLabel: String,
    val drinkStyleLabel: String,
    val milkLabel: String,
    val dripperLabel: String,
    val filterPaperLabel: String,
    val puckPrepLabel: String,
    val frozenDoseLabel: String,
    val extractionCompleteCta: String,
    // Brew Tracker — Step 2: Evaluation
    val brewSummaryTitle: String,
    val editLabel: String,
    val stirRitualTitle: String,
    val stirRitualBody: String,
    val dismissLabel: String,
    val extractionAndTasteTitle: String,
    val applyNextBrew: String,
    val favoriteLabel: String,
    val dialedInLabel: String,
    val notesSectionTitle: String,
    val notesPlaceholder: String,
    val speakNotesContentDesc: String,
    val sensoryOptionalHeader: String,
    val sweetnessLabel: String,
    val clarityLabel: String,
    val acidityLabel: String,
    val bodyLabel: String,
    val dryAromaLabel: String,
    val dryAromaPlaceholder: String,
    val cooledSipLabel: String,
    val cooledSipPlaceholder: String,
    val technicalOptionalHeader: String,
    val tdsInputLabel: String,
    val extractionYieldLabel: String,
    val backLabel: String,
    val logShotCta: String,
    // Past Brews / Ledger
    val totalBrewsMetric: String,
    val dialedInMetric: String,
    val favoritesMetric: String,
    val searchPlaceholder: String,
    val filterAllBrews: String,
    val filterAllBeans: String,
    val filterAllMethods: String,
    val noMatchingBrewsTitle: String,
    val noMatchingBrewsBody: String,
    val todayLabel: String,
    val yesterdayLabel: String,
    val brewSingular: String,
    val brewPlural: String,
    val vsPrevLabel: String,
    val setupAndRitualHeader: String,
    val notesLabel: String,
    val saveNotesCta: String,
    val repeatRecipeCta: String,
    val statGrind: String,
    val statDose: String,
    val statYield: String,
    val statWater: String,
    val statRatio: String,
    val statBloom: String,
    val statPours: String,
    val statTotal: String,
    val statFlow: String,
    val statTaste: String,
    val statTemp: String,
    val statSweet: String,
    val statClarity: String,
    val statAcidity: String,
    val statBody: String,
    // Beans & Gear
    val coffeeShelfTitle: String,
    val coffeeShelfSubtitle: String,
    val addBeanCta: String,
    val substanceCoffeesTitle: String,
    val lotsSuffix: String,
    val searchBeansPlaceholder: String,
    val noMatchingBeansTitle: String,
    val clearFiltersCta: String,
    val equipmentAndWaterTitle: String,
    val equipmentSubtitle: String,
    val espressoMachineLabel: String,
    val grinderLabel: String,
    val basketLabel: String,
    val waterProfileLabel: String,
    val waterTdsLabel: String,
    val accessoriesLabel: String,
    val saveEquipmentCta: String,
    val brewCta: String,
    val addBeanSheetTitle: String,
    val editBeanSheetTitle: String,
    val coffeeNameLabel: String,
    val roasterLabel: String,
    val originLabel: String,
    val varietalLabel: String,
    val processLabel: String,
    val roastLevelLabel: String,
    val storageStateLabel: String,
    val roastDateLabel: String,
    val tastingNotesBeanLabel: String,
    val saveBeanCta: String,
    // Barista Guide
    val guideHeadline: String,
    val guideSubtitle: String,
    val adjustByTasteEyebrow: String,
    val guideDiagnoses: List<GuideDiagnosisText>,
    val sensoryScaleEyebrow: String,
    val sensoryScaleTitle: String,
    val sensoryScaleRows: List<Pair<String, String>>,
    val filterMethodEyebrow: String,
    val filterMethodTitle: String,
    val filterMethodRows: List<Pair<String, String>>,
    val espressoMethodEyebrow: String,
    val espressoMethodTitle: String,
    val espressoMethodRows: List<Pair<String, String>>,
    // App Settings (Hidden inside Guide) & Auto-Updater
    val appSettingsEyebrow: String,
    val languageLabel: String,
    val appUpdatesLabel: String,
    val currentVersionPrefix: String,
    val checkForUpdatesCta: String,
    val checkingUpdatesLabel: String,
    val upToDateLabel: String,
    val updateAvailableTitle: String,
    val downloadAndInstallCta: String,
    val downloadingUpdateLabel: String,
    val installNowCta: String,
    val laterLabel: String,
    val allowUnknownSourcesHint: String,
    // Enums
    val extractionUnder: String,
    val extractionSlightlyUnder: String,
    val extractionBalanced: String,
    val extractionSlightlyOver: String,
    val extractionOver: String,
    val extractionUnderShort: String,
    val extractionSlightlyUnderShort: String,
    val extractionBalancedShort: String,
    val extractionSlightlyOverShort: String,
    val extractionOverShort: String,
    // Wake Lock, Alerts & Custom Pour Schedule
    val screenAwakeLabel: String,
    val alertSoundLabel: String,
    val alertVoiceLabel: String,
    val alertHapticLabel: String,
    val pourScheduleTitle: String,
    val pourScheduleSubtitle: String,
    val editScheduleCta: String,
    val stepTimeSecLabel: String,
    val stepTargetGramsLabel: String,
    val stepNoteLabel: String,
    val addPourStepCta: String,
    val saveScheduleCta: String,
    val resetScheduleCta: String,
    val scheduleSavedMsg: String,
    val nextStagePrefix: String,
    val countdownInPrefix: String,
    val bloomEndsInPrefix: String,
    // Interactive Sensory & Next-Brew Dial-In Loop
    val saveNextBrewReminderLabel: String,
    val lastDiagnosisPrefix: String,
    val applyTipCta: String,
    val tipAppliedMsg: String,
    val overallScorePrefix: String,
    val quickTagHot: String,
    val quickTagWarm: String,
    val quickTagCool: String,
    // Brew Location (Home / Coffee Shop / Meticulous)
    val locationLabel: String,
    val locationHome: String,
    val locationCoffeeShop: String,
    val locationMeticulous: String,
    val coffeeShopNameLabel: String,
    val coffeeShopNamePlaceholder: String,
    // Compact Log Filters & Voice Search
    val filterMethodLabel: String,
    val filterBeansLabel: String,
    val filterLocationLabel: String,
    val speakSearchContentDesc: String,
    // Shelf vs Catalog & Bag Weight
    val shelfTabLabel: String,
    val catalogTabLabel: String,
    val remainingWeightLabel: String,
    val bagWeightLabel: String,
    val leftSuffix: String,
    val addToShelfCta: String,
    val onShelfBadge: String,
    val removeFromShelfCta: String,
    val manageShelfCta: String,
    val emptyShelfTitle: String,
    val emptyShelfBody: String,
    val browseCatalogCta: String,
    // Meticulous Live Strip & UX Polish (v1.27.0)
    val meticulousAutoStart: String,
    val meticulousReadyForBrew: String,
    val meticulousHeatingPrefix: String,
    val meticulousReadyCheck: String,
    val meticulousBrewAction: String,
    val meticulousStopAction: String,
    val meticulousOffline: String,
    val meticulousSetIpHint: String,
    val meticulousStandbyTapToWake: String,
    val subTabBeans: String,
    val subTabGearAndSetup: String,
    val themeLabel: String,
    val darkThemeLabel: String,
    val lightThemeLabel: String,
    val markEmptyCta: String,
    val brewOptionsHeader: String
)

fun AppStrings.locationTypeLabel(type: BrewLocationType): String = when (type) {
    BrewLocationType.HOME -> locationHome
    BrewLocationType.COFFEE_SHOP -> locationCoffeeShop
}

fun AppStrings.brewModeLabel(mode: BrewMode): String = when (mode) {
    BrewMode.ESPRESSO -> modeEspresso
    BrewMode.FILTER -> modeFilter
}

fun AppStrings.ledgerMethodLabel(filter: LedgerMethodFilter): String = when (filter) {
    LedgerMethodFilter.ALL -> filterAllMethods
    LedgerMethodFilter.ESPRESSO -> modeEspresso
    LedgerMethodFilter.FILTER -> modeFilter
}

fun AppStrings.extractionLabel(level: ExtractionLevel): String = when (level) {
    ExtractionLevel.UNDER -> extractionUnder
    ExtractionLevel.SLIGHTLY_UNDER -> extractionSlightlyUnder
    ExtractionLevel.BALANCED -> extractionBalanced
    ExtractionLevel.SLIGHTLY_OVER -> extractionSlightlyOver
    ExtractionLevel.OVER -> extractionOver
}

fun AppStrings.extractionShortLabel(level: ExtractionLevel): String = when (level) {
    ExtractionLevel.UNDER -> extractionUnderShort
    ExtractionLevel.SLIGHTLY_UNDER -> extractionSlightlyUnderShort
    ExtractionLevel.BALANCED -> extractionBalancedShort
    ExtractionLevel.SLIGHTLY_OVER -> extractionSlightlyOverShort
    ExtractionLevel.OVER -> extractionOverShort
}

fun AppStrings.storageStateLabel(state: BeanStorageState): String = when (language) {
    AppLanguage.ENGLISH -> state.label
    AppLanguage.FRENCH -> when (state) {
        BeanStorageState.RESTING -> "Repos"
        BeanStorageState.PEAK_OPEN -> "Pic / Ouvert"
        BeanStorageState.FROZEN -> "Congelé"
    }
    AppLanguage.CHINESE -> when (state) {
        BeanStorageState.RESTING -> "养豆中"
        BeanStorageState.PEAK_OPEN -> "赏味期 / 已开封"
        BeanStorageState.FROZEN -> "冷冻保存"
    }
}

fun AppStrings.roastLevelLabel(level: RoastLevel): String = when (language) {
    AppLanguage.ENGLISH -> level.label
    AppLanguage.FRENCH -> when (level) {
        RoastLevel.ULTRA_LIGHT -> "Ultra-claire"
        RoastLevel.LIGHT -> "Claire"
        RoastLevel.MEDIUM_LIGHT -> "Claire-Moyenne"
        RoastLevel.MEDIUM -> "Moyenne"
        RoastLevel.MEDIUM_DARK -> "Moyenne-Foncée"
        RoastLevel.DARK -> "Foncée"
    }
    AppLanguage.CHINESE -> when (level) {
        RoastLevel.ULTRA_LIGHT -> "极浅烘"
        RoastLevel.LIGHT -> "浅烘"
        RoastLevel.MEDIUM_LIGHT -> "中浅烘"
        RoastLevel.MEDIUM -> "中烘"
        RoastLevel.MEDIUM_DARK -> "中深烘"
        RoastLevel.DARK -> "深烘"
    }
}

fun AppStrings.drinkTypeLabel(drink: DrinkType): String = when (language) {
    AppLanguage.ENGLISH -> drink.label
    AppLanguage.FRENCH -> when (drink) {
        DrinkType.ESPRESSO -> "Espresso"
        DrinkType.CORTADO -> "Cortado"
        DrinkType.FLAT_WHITE -> "Flat White"
        DrinkType.MILK_DRINK -> "Boisson lactée"
    }
    AppLanguage.CHINESE -> when (drink) {
        DrinkType.ESPRESSO -> "浓缩"
        DrinkType.CORTADO -> "可塔朵"
        DrinkType.FLAT_WHITE -> "澳白"
        DrinkType.MILK_DRINK -> "奶咖"
    }
}

fun AppStrings.milkTypeLabel(milk: MilkType): String = when (language) {
    AppLanguage.ENGLISH -> milk.label
    AppLanguage.FRENCH -> when (milk) {
        MilkType.NONE -> "Aucun"
        MilkType.FRESH_WHOLE -> "Lait entier frais"
        MilkType.FREEZE_DISTILLED -> "Cryo-distillé"
        MilkType.OAT -> "Avoine"
        MilkType.OTHER -> "Autre"
    }
    AppLanguage.CHINESE -> when (milk) {
        MilkType.NONE -> "无奶"
        MilkType.FRESH_WHOLE -> "鲜全脂奶"
        MilkType.FREEZE_DISTILLED -> "冰博克"
        MilkType.OAT -> "燕麦奶"
        MilkType.OTHER -> "其他"
    }
}

val EnglishStrings = AppStrings(
    language = AppLanguage.ENGLISH,
    tabBrew = "Brew",
    tabLog = "Log",
    tabBeans = "Beans",
    tabGuide = "Guide",
    titlePastBrews = "Past Brews",
    titleBeansAndGear = "Beans & Gear",
    titleDialInGuide = "Dial-In Guide",
    modeEspresso = "Espresso",
    modeFilter = "Filter",
    coffeeLabel = "COFFEE",
    selectCoffee = "Select Coffee",
    noCoffeeSelected = "No coffee selected",
    addOrManageBeans = "Add / Manage Beans",
    shotProfileHeader = "SHOT PROFILE",
    customProfile = "Custom",
    newProfileTitle = "New Shot Profile",
    editProfileTitle = "Edit Shot Profile",
    profileNameLabel = "Profile Name",
    profileDescriptionLabel = "Description",
    profileRatioLabel = "Default Ratio (1:x)",
    profileBloomLabel = "Bloom (s)",
    profileMinSecLabel = "Min Time (s)",
    profileMaxSecLabel = "Max Time (s)",
    deleteLabel = "Delete",
    cancelLabel = "Cancel",
    saveLabel = "Save",
    startBloom = "Start Bloom",
    startPull = "Start Pull",
    startTimer = "Start Timer",
    finishShot = "Finish Shot",
    finishBrew = "Finish Brew",
    resetLabel = "Reset",
    grindLabel = "GRIND",
    tempLabel = "TEMP",
    doseLabel = "DOSE",
    yieldLabel = "YIELD",
    waterLabel = "WATER",
    bloomLabel = "BLOOM",
    totalTimeLabel = "TIME",
    poursLabel = "POURS",
    ratioLabel = "RATIO",
    pressureProfileLabel = "PRESSURE PROFILE",
    drinkStyleLabel = "DRINK",
    milkLabel = "MILK",
    dripperLabel = "DRIPPER",
    filterPaperLabel = "FILTER PAPER",
    puckPrepLabel = "PUCK PREP",
    frozenDoseLabel = "Frozen Dose",
    extractionCompleteCta = "Extraction Complete",
    brewSummaryTitle = "BREW SUMMARY",
    editLabel = "Edit",
    stirRitualTitle = "Stir & Let Cool",
    stirRitualBody = "Give the cup a thorough stir and taste as it cools — florals and sweetness open up around 50–60°C.",
    dismissLabel = "Got it",
    extractionAndTasteTitle = "EXTRACTION & TASTE",
    applyNextBrew = "Apply for next brew",
    favoriteLabel = "Favorite",
    dialedInLabel = "Dialed In",
    notesSectionTitle = "Notes",
    notesPlaceholder = "Flavor notes, texture, or what to adjust next...",
    speakNotesContentDesc = "Dictate notes",
    sensoryOptionalHeader = "SENSORY",
    sweetnessLabel = "Sweetness",
    clarityLabel = "Clarity",
    acidityLabel = "Acidity",
    bodyLabel = "Body",
    dryAromaLabel = "Dry Grounds Aroma",
    dryAromaPlaceholder = "e.g., jasmine, bergamot, cocoa...",
    cooledSipLabel = "Cooled Sip Evolution",
    cooledSipPlaceholder = "How did sweetness & clarity open up as it cooled?",
    technicalOptionalHeader = "TECHNICAL DATA — TDS & EY%",
    tdsInputLabel = "TDS % (Refractometer)",
    extractionYieldLabel = "Extraction Yield",
    backLabel = "Back",
    logShotCta = "Log Shot",
    totalBrewsMetric = "Total Brews",
    dialedInMetric = "Dialed In",
    favoritesMetric = "Favorites",
    searchPlaceholder = "Beans, grind, aroma, location…",
    filterAllBrews = "All Brews",
    filterAllBeans = "All Beans",
    filterAllMethods = "All",
    noMatchingBrewsTitle = "No matching brews yet",
    noMatchingBrewsBody = "Log a brew in the Brew tab or adjust your filters to see past entries.",
    todayLabel = "Today",
    yesterdayLabel = "Yesterday",
    brewSingular = "shot",
    brewPlural = "shots",
    vsPrevLabel = "vs prev:",
    setupAndRitualHeader = "SETUP & RITUAL",
    notesLabel = "Notes",
    saveNotesCta = "Save",
    repeatRecipeCta = "Repeat Recipe",
    statGrind = "GRIND",
    statDose = "DOSE",
    statYield = "YIELD",
    statWater = "WATER",
    statRatio = "RATIO",
    statBloom = "BLOOM",
    statPours = "POURS",
    statTotal = "TOTAL",
    statFlow = "FLOW",
    statTaste = "TASTE",
    statTemp = "TEMP",
    statSweet = "SWEET",
    statClarity = "CLARITY",
    statAcidity = "ACIDITY",
    statBody = "BODY",
    coffeeShelfTitle = "Coffee Shelf",
    coffeeShelfSubtitle = "Track roast dates & dialed-in recipes",
    addBeanCta = "Add Bean",
    substanceCoffeesTitle = "Substance Café",
    lotsSuffix = "lots",
    searchBeansPlaceholder = "Coffee, origin, notes…",
    noMatchingBeansTitle = "No beans match your filters",
    clearFiltersCta = "Clear filters",
    equipmentAndWaterTitle = "Equipment & Water",
    equipmentSubtitle = "Auto-attached to every brew you log",
    espressoMachineLabel = "Espresso Machine",
    grinderLabel = "Grinder",
    basketLabel = "Basket",
    waterProfileLabel = "Water Profile",
    waterTdsLabel = "Water TDS (ppm)",
    accessoriesLabel = "Other Accessories",
    saveEquipmentCta = "Save Equipment",
    brewCta = "Brew",
    addBeanSheetTitle = "Add Coffee Bean",
    editBeanSheetTitle = "Edit Coffee Bean",
    coffeeNameLabel = "Coffee Name",
    roasterLabel = "Roaster",
    originLabel = "Origin",
    varietalLabel = "Varietal",
    processLabel = "Process",
    roastLevelLabel = "Roast Level",
    storageStateLabel = "Storage State",
    roastDateLabel = "Roast Date",
    tastingNotesBeanLabel = "Notes",
    saveBeanCta = "Save Bean",
    guideHeadline = "Barista Dial-In Guide",
    guideSubtitle = "Espresso & Filter craft inspired by Joachim Morceau (Substance Café).",
    adjustByTasteEyebrow = "ADJUST BY TASTE",
    guideDiagnoses = listOf(
        GuideDiagnosisText(
            title = "Sour / Fast",
            symptom = "Sharp acidity, thin body, or under-developed sweetness.",
            steps = listOf(
                "1. Espresso: Extend pre-wetting bloom (18–20s) or push ratio toward 1:2.7–1:3.",
                "2. Filter: Grind slightly finer or increase spiral agitation to reach 3:00–3:15 drawdown.",
                "3. Raise water temperature 1–2°C if beans are ultra-dense."
            )
        ),
        GuideDiagnosisText(
            title = "Bitter / Slow",
            symptom = "Harsh, dry, astringent finish, or stalled drawdown.",
            steps = listOf(
                "1. Grind coarser so flow opens up cleanly.",
                "2. Filter: Use fast CAFEC Abaca papers and avoid pouring too high.",
                "3. Drop water temperature 1–2°C (e.g., 91°C → 89°C) or shorten ratio."
            )
        ),
        GuideDiagnosisText(
            title = "Sour + Bitter",
            symptom = "Both sharp and astringent at once — uneven extraction / channeling.",
            steps = listOf(
                "1. Espresso: Use palm tap + Hog puck irrigator once before tamping level.",
                "2. Filter: Pour big horizontal spirals all the way to the bed edges to prevent cratering.",
                "3. Ensure a slow, even pre-wetting bloom so water saturates uniformly."
            )
        ),
        GuideDiagnosisText(
            title = "Muted / Flat",
            symptom = "Balanced timing, yet lacking clarity, florals, or sparkle.",
            steps = listOf(
                "1. Check water chemistry — aim for soft water with 2GH/1KH or 1GH/1KH ratio.",
                "2. Rest beans properly: 1 week after roast for filter, 10+ days for espresso.",
                "3. Stir well and taste hot, warm, and cool — florals & sweetness open up as it cools."
            )
        )
    ),
    sensoryScaleEyebrow = "SENSORY SCALE (1–5)",
    sensoryScaleTitle = "How to Score Your Cup",
    sensoryScaleRows = listOf(
        "Sweetness" to "1–2: Chalky, hollow, or harsh • 3: Balanced caramel/cane • 4–5: Syrupy, ripe fruit, honey, lingering sweet finish",
        "Clarity" to "1–2: Muddy, blended together • 3: 1–2 distinct notes • 4–5: Transparent & layered — clear florals, fruit, and finish",
        "Acidity" to "1–2: Flat or muted • 3: Soft, rounded • 4–5: Vivid, juicy, sparkling (good acidity makes your mouth water; sour puckers)",
        "Body" to "1–2: Tea-like, crisp, light • 3: Silky, juicy medium • 4–5: Creamy, syrupy, velvety heavy weight"
    ),
    filterMethodEyebrow = "SUBSTANCE FILTER METHOD",
    filterMethodTitle = "Substance V60 • 12g / 200g • 5 Pours",
    filterMethodRows = listOf(
        "Gear & Water" to "Hario V60 ceramic, CAFEC Abaca paper (rinse with 100g), 91°C water (2GH/1KH)",
        "5-Pour Clock" to "0:00 → 30g bloom • 0:30 → 70g • 1:00 → 110g • 1:30 → 160g • 2:00 → 200g",
        "Agitation" to "Fast 3–4s pours with big horizontal spirals reaching the edges of the coffee bed",
        "Drawdown" to "Target 3:00–3:15 total; remove dripper 10s after water disappears from the top bed"
    ),
    espressoMethodEyebrow = "SUBSTANCE ESPRESSO METHOD",
    espressoMethodTitle = "Long Pre-Wetting & Clarity",
    espressoMethodRows = listOf(
        "Recipe" to "20g dose at 91°C, 18–20s pre-wetting bloom, then pull to 1:2.2–1:2.7 (~28s total)",
        "Puck Prep" to "Clean dry basket, palm tap distribution, Hog puck irrigator once in & out, then tamp",
        "Resting" to "Rest 1 week after roasting for filter and 10+ days for espresso; freeze doses at peak",
        "Tasting Ritual" to "Smell dry grounds, stir the cup well, and evaluate hot → warm → cold"
    ),
    appSettingsEyebrow = "APP SETTINGS",
    languageLabel = "Language",
    appUpdatesLabel = "App Updates",
    currentVersionPrefix = "Installed version",
    checkForUpdatesCta = "Check for Updates",
    checkingUpdatesLabel = "Checking GitHub Releases...",
    upToDateLabel = "You're up to date",
    updateAvailableTitle = "Update Available",
    downloadAndInstallCta = "Download & Install",
    downloadingUpdateLabel = "Downloading APK...",
    installNowCta = "Install Now",
    laterLabel = "Later",
    allowUnknownSourcesHint = "Allow installing apps from Cadence in Settings, then tap Install Now.",
    extractionUnder = "Under-Extracted (Sour)",
    extractionSlightlyUnder = "Slightly Under",
    extractionBalanced = "Balanced (Sweet)",
    extractionSlightlyOver = "Slightly Over",
    extractionOver = "Over-Extracted (Bitter)",
    extractionUnderShort = "Under",
    extractionSlightlyUnderShort = "Sl. Under",
    extractionBalancedShort = "Balanced",
    extractionSlightlyOverShort = "Sl. Over",
    extractionOverShort = "Over",
    screenAwakeLabel = "Screen Awake",
    alertSoundLabel = "Chime",
    alertVoiceLabel = "Voice",
    alertHapticLabel = "Vibrate",
    pourScheduleTitle = "Filter Pour Schedule",
    pourScheduleSubtitle = "Customize pour timings & weights (scales automatically with total water)",
    editScheduleCta = "Edit",
    stepTimeSecLabel = "Sec",
    stepTargetGramsLabel = "Target (g)",
    stepNoteLabel = "Note",
    addPourStepCta = "Add Pour",
    saveScheduleCta = "Save Schedule",
    resetScheduleCta = "Reset Default",
    scheduleSavedMsg = "Pour schedule saved",
    nextStagePrefix = "Next",
    countdownInPrefix = "in",
    bloomEndsInPrefix = "Bloom ends in",
    saveNextBrewReminderLabel = "Save as next-brew reminder for this bean",
    lastDiagnosisPrefix = "Last time",
    applyTipCta = "Apply",
    tipAppliedMsg = "Next-brew adjustment applied",
    overallScorePrefix = "Avg",
    quickTagHot = "Hot",
    quickTagWarm = "Warm",
    quickTagCool = "Cool",
    locationLabel = "LOCATION",
    locationHome = "Home",
    locationCoffeeShop = "Coffee Shop",
    locationMeticulous = "Meticulous",
    coffeeShopNameLabel = "Coffee shop / Location",
    coffeeShopNamePlaceholder = "e.g., Substance Café, Paris",
    filterMethodLabel = "Method",
    filterBeansLabel = "Beans",
    filterLocationLabel = "Location",
    speakSearchContentDesc = "Voice search",
    shelfTabLabel = "Shelf",
    catalogTabLabel = "Catalog",
    remainingWeightLabel = "Remaining (g)",
    bagWeightLabel = "Bag size (g)",
    leftSuffix = "left",
    addToShelfCta = "Add to Shelf",
    onShelfBadge = "On Shelf",
    removeFromShelfCta = "Remove from Shelf",
    manageShelfCta = "Manage Shelf",
    emptyShelfTitle = "Your shelf is empty",
    emptyShelfBody = "Add a bag you own or pick one from the Catalog to track remaining grams.",
    browseCatalogCta = "Browse Catalog",
    meticulousAutoStart = "Auto Start",
    meticulousReadyForBrew = "Ready for brew",
    meticulousHeatingPrefix = "Heating",
    meticulousReadyCheck = "Ready ✓",
    meticulousBrewAction = "Brew",
    meticulousStopAction = "Stop",
    meticulousOffline = "Offline",
    meticulousSetIpHint = "Set IP in Gear & Setup",
    meticulousStandbyTapToWake = "Standby · Tap to wake",
    subTabBeans = "Beans",
    subTabGearAndSetup = "Gear & Setup",
    themeLabel = "Appearance",
    darkThemeLabel = "Dark",
    lightThemeLabel = "Light",
    markEmptyCta = "Empty",
    brewOptionsHeader = "Brew Options"
)

val FrenchStrings = AppStrings(
    language = AppLanguage.FRENCH,
    tabBrew = "Extraire",
    tabLog = "Journal",
    tabBeans = "Grains",
    tabGuide = "Guide",
    titlePastBrews = "Historique",
    titleBeansAndGear = "Grains & Matériel",
    titleDialInGuide = "Guide Barista",
    modeEspresso = "Espresso",
    modeFilter = "Filtre",
    coffeeLabel = "CAFÉ",
    selectCoffee = "Choisir un café",
    noCoffeeSelected = "Aucun café sélectionné",
    addOrManageBeans = "Ajouter / Gérer les grains",
    shotProfileHeader = "PROFIL D'EXTRACTION",
    customProfile = "Perso",
    newProfileTitle = "Nouveau profil",
    editProfileTitle = "Modifier le profil",
    profileNameLabel = "Nom du profil",
    profileDescriptionLabel = "Description",
    profileRatioLabel = "Ratio par défaut (1:x)",
    profileBloomLabel = "Bloom (s)",
    profileMinSecLabel = "Temps min (s)",
    profileMaxSecLabel = "Temps max (s)",
    deleteLabel = "Supprimer",
    cancelLabel = "Annuler",
    saveLabel = "Enregistrer",
    startBloom = "Démarrer Bloom",
    startPull = "Démarrer",
    startTimer = "Démarrer",
    finishShot = "Arrêter",
    finishBrew = "Terminer",
    resetLabel = "Réinit.",
    grindLabel = "MOUTURE",
    tempLabel = "TEMP",
    doseLabel = "DOSE",
    yieldLabel = "RENDEMENT",
    waterLabel = "EAU",
    bloomLabel = "BLOOM",
    totalTimeLabel = "TEMPS",
    poursLabel = "VERSEMENTS",
    ratioLabel = "RATIO",
    pressureProfileLabel = "PROFIL DE PRESSION",
    drinkStyleLabel = "BOISSON",
    milkLabel = "LAIT",
    dripperLabel = "DRIPPER",
    filterPaperLabel = "FILTRE PAPIER",
    puckPrepLabel = "PRÉPARATION",
    frozenDoseLabel = "Dose congelée",
    extractionCompleteCta = "Extraction terminée",
    brewSummaryTitle = "RÉSUMÉ DE L'EXTRACTION",
    editLabel = "Modifier",
    stirRitualTitle = "Mélanger & Laisser tiédir",
    stirRitualBody = "Mélangez bien la tasse et goûtez en refroidissant — les notes florales et la douceur s'ouvrent vers 50–60°C.",
    dismissLabel = "Compris",
    extractionAndTasteTitle = "EXTRACTION & GOÛT",
    applyNextBrew = "Appliquer pour la prochaine",
    favoriteLabel = "Favori",
    dialedInLabel = "Réglé",
    notesSectionTitle = "Notes",
    notesPlaceholder = "Arômes, texture ou prochain ajustement...",
    speakNotesContentDesc = "Dicter les notes",
    sensoryOptionalHeader = "SENSORIEL",
    sweetnessLabel = "Douceur",
    clarityLabel = "Clarté",
    acidityLabel = "Acidité",
    bodyLabel = "Corps",
    dryAromaLabel = "Arôme à sec",
    dryAromaPlaceholder = "ex. jasmin, bergamote, cacao...",
    cooledSipLabel = "Évolution en refroidissant",
    cooledSipPlaceholder = "Comment la douceur et la clarté ont-elles évolué ?",
    technicalOptionalHeader = "DONNÉES TECHNIQUES — TDS & EY%",
    tdsInputLabel = "TDS % (Réfractomètre)",
    extractionYieldLabel = "Taux d'extraction",
    backLabel = "Retour",
    logShotCta = "Enregistrer",
    totalBrewsMetric = "Extractions",
    dialedInMetric = "Réglés",
    favoritesMetric = "Favoris",
    searchPlaceholder = "Café, mouture, arômes, lieu…",
    filterAllBrews = "Tous",
    filterAllBeans = "Tous les grains",
    filterAllMethods = "Tout",
    noMatchingBrewsTitle = "Aucune extraction trouvée",
    noMatchingBrewsBody = "Enregistrez une extraction dans l'onglet Extraire ou ajustez vos filtres.",
    todayLabel = "Aujourd'hui",
    yesterdayLabel = "Hier",
    brewSingular = "shot",
    brewPlural = "shots",
    vsPrevLabel = "vs préc. :",
    setupAndRitualHeader = "MATÉRIEL & RITUEL",
    notesLabel = "Notes",
    saveNotesCta = "Enregistrer",
    repeatRecipeCta = "Répéter la recette",
    statGrind = "MOUTURE",
    statDose = "DOSE",
    statYield = "REND.",
    statWater = "EAU",
    statRatio = "RATIO",
    statBloom = "BLOOM",
    statPours = "VERSEMENTS",
    statTotal = "TOTAL",
    statFlow = "DÉBIT",
    statTaste = "GOÛT",
    statTemp = "TEMP",
    statSweet = "DOUCEUR",
    statClarity = "CLARTÉ",
    statAcidity = "ACIDITÉ",
    statBody = "CORPS",
    coffeeShelfTitle = "Étagère à cafés",
    coffeeShelfSubtitle = "Suivez les dates de torréfaction et recettes",
    addBeanCta = "Ajouter",
    substanceCoffeesTitle = "Substance Café",
    lotsSuffix = "lots",
    searchBeansPlaceholder = "Café, origine, notes…",
    noMatchingBeansTitle = "Aucun café ne correspond aux filtres",
    clearFiltersCta = "Réinitialiser",
    equipmentAndWaterTitle = "Matériel & Eau",
    equipmentSubtitle = "Attaché automatiquement à chaque extraction",
    espressoMachineLabel = "Machine Espresso",
    grinderLabel = "Moulin",
    basketLabel = "Panier / Filtre",
    waterProfileLabel = "Profil d'eau",
    waterTdsLabel = "TDS de l'eau (ppm)",
    accessoriesLabel = "Autres accessoires",
    saveEquipmentCta = "Enregistrer le matériel",
    brewCta = "Extraire",
    addBeanSheetTitle = "Ajouter un café",
    editBeanSheetTitle = "Modifier le café",
    coffeeNameLabel = "Nom du café",
    roasterLabel = "Torréfacteur",
    originLabel = "Origine",
    varietalLabel = "Variété",
    processLabel = "Process",
    roastLevelLabel = "Torréfaction",
    storageStateLabel = "État de conservation",
    roastDateLabel = "Date de torréfaction",
    tastingNotesBeanLabel = "Notes",
    saveBeanCta = "Enregistrer",
    guideHeadline = "Guide Barista",
    guideSubtitle = "Savoir-faire Espresso & Filtre inspiré par Joachim Morceau (Substance Café).",
    adjustByTasteEyebrow = "AJUSTER AU GOÛT",
    guideDiagnoses = listOf(
        GuideDiagnosisText(
            title = "Acide / Rapide",
            symptom = "Acidité vive, corps fin ou douceur sous-développée.",
            steps = listOf(
                "1. Espresso : Allongez le bloom (18–20s) ou poussez le ratio vers 1:2.7–1:3.",
                "2. Filtre : Moulez un peu plus fin ou augmentez l'agitation en spirale pour viser 3:00–3:15.",
                "3. Montez la température de 1–2°C pour les grains très denses."
            )
        ),
        GuideDiagnosisText(
            title = "Amer / Lent",
            symptom = "Finale sèche, astringente ou écoulement bloqué.",
            steps = listOf(
                "1. Moulez plus gros pour libérer le débit.",
                "2. Filtre : Utilisez des filtres rapides CAFEC Abaca et versez plus bas.",
                "3. Baissez la température de 1–2°C (ex. 91°C → 89°C) ou réduisez le ratio."
            )
        ),
        GuideDiagnosisText(
            title = "Acide + Amer",
            symptom = "À la fois vif et astringent — extraction inégale / channeling.",
            steps = listOf(
                "1. Espresso : Tapotez à la paume + un passage d'irrigateur Hog avant de tasser droit.",
                "2. Filtre : Versez en grandes spirales horizontales jusqu'aux bords du lit.",
                "3. Assurez un bloom lent et homogène pour saturer toute la mouture."
            )
        ),
        GuideDiagnosisText(
            title = "Terne / Plat",
            symptom = "Temps équilibré, mais manque de clarté, de floralité ou d'éclat.",
            steps = listOf(
                "1. Vérifiez l'eau — visez une eau douce en ratio 2GH/1KH ou 1GH/1KH.",
                "2. Laissez reposer : 1 semaine après torréfaction en filtre, 10+ jours en espresso.",
                "3. Mélangez bien et goûtez chaud, tiède puis froid — les arômes s'ouvrent en refroidissant."
            )
        )
    ),
    sensoryScaleEyebrow = "ÉCHELLE SENSORIELLE (1–5)",
    sensoryScaleTitle = "Comment noter votre tasse",
    sensoryScaleRows = listOf(
        "Douceur" to "1–2 : Crayeux, creux ou sec • 3 : Caramel/sucre de canne équilibré • 4–5 : Sirupeux, fruit mûr, miel, finale douce persistante",
        "Clarté" to "1–2 : Brouillon, confus • 3 : 1–2 notes distinctes • 4–5 : Transparent et précis — fleurs, fruits et finale bien définis",
        "Acidité" to "1–2 : Plate ou terne • 3 : Douce, arrondie • 4–5 : Vive, juteuse, pétillante (une belle acidité fait saliver)",
        "Corps" to "1–2 : Léger, type thé • 3 : Soyeux, moyen • 4–5 : Crémeux, sirupeux, velouté"
    ),
    filterMethodEyebrow = "MÉTHODE FILTRE SUBSTANCE",
    filterMethodTitle = "Substance V60 • 12g / 200g • 5 Versements",
    filterMethodRows = listOf(
        "Matériel & Eau" to "Hario V60 céramique, filtre CAFEC Abaca (rincer avec 100g), eau à 91°C (2GH/1KH)",
        "Chrono 5 Versements" to "0:00 → 30g bloom • 0:30 → 70g • 1:00 → 110g • 1:30 → 160g • 2:00 → 200g",
        "Agitation" to "Versements rapides de 3–4s en grandes spirales horizontales jusqu'aux bords",
        "Écoulement" to "Objectif 3:00–3:15 au total ; retirer le dripper 10s après la fin de l'eau en surface"
    ),
    espressoMethodEyebrow = "MÉTHODE ESPRESSO SUBSTANCE",
    espressoMethodTitle = "Pré-infusion longue & Clarté",
    espressoMethodRows = listOf(
        "Recette" to "Dose 20g à 91°C, pré-infusion 18–20s, puis extraction vers 1:2.2–1:2.7 (~28s total)",
        "Préparation" to "Panier propre et sec, répartition à la paume, irrigateur Hog une fois, puis tassage",
        "Repos" to "1 semaine après torréfaction en filtre, 10+ jours en espresso ; congelez vos doses au pic",
        "Rituel" to "Sentez la mouture sèche, mélangez la tasse et goûtez chaud → tiède → froid"
    ),
    appSettingsEyebrow = "PARAMÈTRES DE L'APPLICATION",
    languageLabel = "Langue",
    appUpdatesLabel = "Mises à jour",
    currentVersionPrefix = "Version installée",
    checkForUpdatesCta = "Vérifier les mises à jour",
    checkingUpdatesLabel = "Vérification sur GitHub...",
    upToDateLabel = "Application à jour",
    updateAvailableTitle = "Mise à jour disponible",
    downloadAndInstallCta = "Télécharger & Installer",
    downloadingUpdateLabel = "Téléchargement de l'APK...",
    installNowCta = "Installer maintenant",
    laterLabel = "Plus tard",
    allowUnknownSourcesHint = "Autorisez l'installation depuis Cadence dans les Paramètres, puis appuyez à nouveau sur Installer.",
    extractionUnder = "Sous-extrait (Acide)",
    extractionSlightlyUnder = "Légèrement sous-extrait",
    extractionBalanced = "Équilibré (Doux)",
    extractionSlightlyOver = "Légèrement sur-extrait",
    extractionOver = "Sur-extrait (Amer)",
    extractionUnderShort = "Sous-ext.",
    extractionSlightlyUnderShort = "Lég. sous",
    extractionBalancedShort = "Équilibré",
    extractionSlightlyOverShort = "Lég. sur",
    extractionOverShort = "Sur-ext.",
    screenAwakeLabel = "Écran actif",
    alertSoundLabel = "Son",
    alertVoiceLabel = "Voix",
    alertHapticLabel = "Vibreur",
    pourScheduleTitle = "Programme de versements",
    pourScheduleSubtitle = "Personnalisez les temps et poids (s'adapte au volume d'eau total)",
    editScheduleCta = "Modifier",
    stepTimeSecLabel = "Sec",
    stepTargetGramsLabel = "Cible (g)",
    stepNoteLabel = "Note",
    addPourStepCta = "Ajouter",
    saveScheduleCta = "Enregistrer",
    resetScheduleCta = "Réinitialiser",
    scheduleSavedMsg = "Programme enregistré",
    nextStagePrefix = "Suivant",
    countdownInPrefix = "dans",
    bloomEndsInPrefix = "Fin du bloom dans",
    saveNextBrewReminderLabel = "Enregistrer comme rappel pour ce café",
    lastDiagnosisPrefix = "Dernière fois",
    applyTipCta = "Appliquer",
    tipAppliedMsg = "Ajustement appliqué",
    overallScorePrefix = "Moy.",
    quickTagHot = "Chaud",
    quickTagWarm = "Tiède",
    quickTagCool = "Froid",
    locationLabel = "LIEU",
    locationHome = "Maison",
    locationCoffeeShop = "Coffee Shop",
    locationMeticulous = "Meticulous",
    coffeeShopNameLabel = "Coffee shop / Lieu",
    coffeeShopNamePlaceholder = "ex. Substance Café, Paris",
    filterMethodLabel = "Méthode",
    filterBeansLabel = "Grains",
    filterLocationLabel = "Localisation",
    speakSearchContentDesc = "Recherche vocale",
    shelfTabLabel = "Étagère",
    catalogTabLabel = "Catalogue",
    remainingWeightLabel = "Restant (g)",
    bagWeightLabel = "Sachet (g)",
    leftSuffix = "restant",
    addToShelfCta = "Ajouter à l'étagère",
    onShelfBadge = "Sur l'étagère",
    removeFromShelfCta = "Retirer de l'étagère",
    manageShelfCta = "Gérer l'étagère",
    emptyShelfTitle = "Votre étagère est vide",
    emptyShelfBody = "Ajoutez un paquet ou choisissez un café du Catalogue pour suivre le poids restant.",
    browseCatalogCta = "Parcourir le catalogue",
    meticulousAutoStart = "Départ auto",
    meticulousReadyForBrew = "Prêt à extraire",
    meticulousHeatingPrefix = "Chauffe",
    meticulousReadyCheck = "Prêt ✓",
    meticulousBrewAction = "Extraire",
    meticulousStopAction = "Arrêter",
    meticulousOffline = "Hors ligne",
    meticulousSetIpHint = "Configurer l'IP dans Matériel",
    meticulousStandbyTapToWake = "En veille · Toucher pour réveiller",
    subTabBeans = "Cafés",
    subTabGearAndSetup = "Matériel & Réglages",
    themeLabel = "Apparence",
    darkThemeLabel = "Sombre",
    lightThemeLabel = "Clair",
    markEmptyCta = "Vide",
    brewOptionsHeader = "Options d'extraction"
)

val ChineseStrings = AppStrings(
    language = AppLanguage.CHINESE,
    tabBrew = "冲煮",
    tabLog = "记录",
    tabBeans = "咖啡豆",
    tabGuide = "指南",
    titlePastBrews = "历史记录",
    titleBeansAndGear = "咖啡豆与器具",
    titleDialInGuide = "萃取指南",
    modeEspresso = "意式浓缩",
    modeFilter = "手冲",
    coffeeLabel = "咖啡豆",
    selectCoffee = "选择咖啡豆",
    noCoffeeSelected = "未选择咖啡豆",
    addOrManageBeans = "添加 / 管理咖啡豆",
    shotProfileHeader = "萃取曲线",
    customProfile = "自定义",
    newProfileTitle = "新建萃取曲线",
    editProfileTitle = "编辑萃取曲线",
    profileNameLabel = "曲线名称",
    profileDescriptionLabel = "说明",
    profileRatioLabel = "默认粉液比 (1:x)",
    profileBloomLabel = "预浸泡 / 闷蒸 (秒)",
    profileMinSecLabel = "最短时间 (秒)",
    profileMaxSecLabel = "最长时间 (秒)",
    deleteLabel = "删除",
    cancelLabel = "取消",
    saveLabel = "保存",
    startBloom = "开始预浸",
    startPull = "开始萃取",
    startTimer = "开始计时",
    finishShot = "结束萃取",
    finishBrew = "结束冲煮",
    resetLabel = "重置",
    grindLabel = "研磨度",
    tempLabel = "水温",
    doseLabel = "粉量",
    yieldLabel = "液重",
    waterLabel = "水量",
    bloomLabel = "预浸",
    totalTimeLabel = "总时长",
    poursLabel = "段数",
    ratioLabel = "粉液比",
    pressureProfileLabel = "压力曲线",
    drinkStyleLabel = "饮品",
    milkLabel = "牛奶",
    dripperLabel = "滤杯",
    filterPaperLabel = "滤纸",
    puckPrepLabel = "粉饼准备",
    frozenDoseLabel = "冷冻单份豆",
    extractionCompleteCta = "萃取完成",
    brewSummaryTitle = "萃取参数总览",
    editLabel = "编辑",
    stirRitualTitle = "搅拌并稍作降温",
    stirRitualBody = "充分搅拌咖啡液，随温度下降品尝 —— 50–60°C 时花香与甜感会明显展开。",
    dismissLabel = "知道了",
    extractionAndTasteTitle = "萃取与风味评价",
    applyNextBrew = "应用到下一次冲煮",
    favoriteLabel = "收藏",
    dialedInLabel = "已调好",
    notesSectionTitle = "笔记",
    notesPlaceholder = "风味描述、口感或下次想调整的参数...",
    speakNotesContentDesc = "语音输入笔记",
    sensoryOptionalHeader = "感官评分",
    sweetnessLabel = "甜度",
    clarityLabel = "干净度",
    acidityLabel = "酸质",
    bodyLabel = "醇厚度",
    dryAromaLabel = "干香",
    dryAromaPlaceholder = "如：茉莉花、佛手柑、可可...",
    cooledSipLabel = "降温后变化",
    cooledSipPlaceholder = "冷却后甜感和干净度有什么变化？",
    technicalOptionalHeader = "技术数据 — TDS 与萃取率",
    tdsInputLabel = "TDS %（浓度计）",
    extractionYieldLabel = "萃取率 EY%",
    backLabel = "返回",
    logShotCta = "保存记录",
    totalBrewsMetric = "总冲煮数",
    dialedInMetric = "已调好",
    favoritesMetric = "收藏",
    searchPlaceholder = "咖啡豆、研磨度、香气、地点…",
    filterAllBrews = "全部记录",
    filterAllBeans = "全部豆子",
    filterAllMethods = "全部",
    noMatchingBrewsTitle = "暂无匹配的记录",
    noMatchingBrewsBody = "在冲煮页保存一次记录，或调整筛选条件查看历史。",
    todayLabel = "今天",
    yesterdayLabel = "昨天",
    brewSingular = "杯",
    brewPlural = "杯",
    vsPrevLabel = "较上次：",
    setupAndRitualHeader = "器具与仪式",
    notesLabel = "笔记",
    saveNotesCta = "保存",
    repeatRecipeCta = "复刻此配方",
    statGrind = "研磨",
    statDose = "粉量",
    statYield = "液重",
    statWater = "水量",
    statRatio = "比例",
    statBloom = "预浸",
    statPours = "段数",
    statTotal = "时长",
    statFlow = "流速",
    statTaste = "风味",
    statTemp = "水温",
    statSweet = "甜度",
    statClarity = "干净度",
    statAcidity = "酸质",
    statBody = "醇厚",
    coffeeShelfTitle = "咖啡豆架",
    coffeeShelfSubtitle = "记录烘焙日期与已调好的配方",
    addBeanCta = "添加豆子",
    substanceCoffeesTitle = "Substance Café",
    lotsSuffix = "款",
    searchBeansPlaceholder = "豆名、产地、风味…",
    noMatchingBeansTitle = "没有符合筛选条件的咖啡豆",
    clearFiltersCta = "清除筛选",
    equipmentAndWaterTitle = "器具与水质",
    equipmentSubtitle = "自动关联到每次保存的冲煮记录",
    espressoMachineLabel = "意式咖啡机",
    grinderLabel = "磨豆机",
    basketLabel = "粉碗",
    waterProfileLabel = "水质配方",
    waterTdsLabel = "水质 TDS (ppm)",
    accessoriesLabel = "其他配件",
    saveEquipmentCta = "保存器具配置",
    brewCta = "去冲煮",
    addBeanSheetTitle = "添加咖啡豆",
    editBeanSheetTitle = "编辑咖啡豆",
    coffeeNameLabel = "咖啡名称",
    roasterLabel = "烘焙商",
    originLabel = "产地",
    varietalLabel = "豆种",
    processLabel = "处理法",
    roastLevelLabel = "烘焙度",
    storageStateLabel = "保存状态",
    roastDateLabel = "烘焙日期",
    tastingNotesBeanLabel = "笔记",
    saveBeanCta = "保存咖啡豆",
    guideHeadline = "咖啡师调参指南",
    guideSubtitle = "灵感源自 Joachim Morceau (Substance Café) 的意式与手冲理念。",
    adjustByTasteEyebrow = "按风味调参",
    guideDiagnoses = listOf(
        GuideDiagnosisText(
            title = "偏酸 / 流速过快",
            symptom = "尖锐酸感、口感单薄或甜感发展不足。",
            steps = listOf(
                "1. 意式：延长预浸泡（18–20秒），或将粉液比拉长至 1:2.7–1:3。",
                "2. 手冲：稍微调细研磨，或增加螺旋绕圈扰动，使总时间达到 3:00–3:15。",
                "3. 面对极高密度豆子，可将水温提高 1–2°C。"
            )
        ),
        GuideDiagnosisText(
            title = "偏苦 / 流速过慢",
            symptom = "尾韵干涩、焦苦或下水堵塞。",
            steps = listOf(
                "1. 调粗研磨度，让水流顺畅释放。",
                "2. 手冲：使用流速较快的 CAFEC 麻滤纸，降低注水高度。",
                "3. 将水温降低 1–2°C（如 91°C → 89°C）或缩短粉液比。"
            )
        ),
        GuideDiagnosisText(
            title = "又酸又苦",
            symptom = "尖酸与干涩并存 —— 萃取不均或出现通道效应。",
            steps = listOf(
                "1. 意式：手掌轻拍布粉 + 使用 Hog 布粉针一次，再水平压粉。",
                "2. 手冲：注水时大范围水平画圈至粉床边缘，避免中心冲坑。",
                "3. 保持缓慢均匀的预浸/闷蒸，让水充分润湿粉层。"
            )
        ),
        GuideDiagnosisText(
            title = "平淡 / 发闷",
            symptom = "时间正常，但缺乏干净度、花香或明亮感。",
            steps = listOf(
                "1. 检查水质 —— 建议使用 2GH/1KH 或 1GH/1KH 的软水。",
                "2. 充分养豆：手冲烘焙后养豆 1 周，意式养豆 10 天以上。",
                "3. 充分搅拌并分热、温、凉三个温度段品尝 —— 降温后花香与甜感更突出。"
            )
        )
    ),
    sensoryScaleEyebrow = "感官评分标准（1–5分）",
    sensoryScaleTitle = "如何给一杯咖啡打分",
    sensoryScaleRows = listOf(
        "甜度" to "1–2：粉感、空洞或尖锐 • 3：平衡的焦糖/蔗糖甜 • 4–5：糖浆感、熟果、蜂蜜，余韵持久回甘",
        "干净度" to "1–2：浑浊、风味混杂 • 3：可辨识 1–2 种风味 • 4–5：通透有层次 —— 花香、果香与尾韵清晰分明",
        "酸质" to "1–2：平淡沉闷 • 3：柔和圆润 • 4–5：明亮、多汁、生津（好酸质令人垂涎，尖酸则发涩）",
        "醇厚度" to "1–2：茶感、清爽轻盈 • 3：丝滑、多汁中等 • 4–5：奶油般顺滑、糖浆厚重质感"
    ),
    filterMethodEyebrow = "SUBSTANCE 手冲法",
    filterMethodTitle = "Substance V60 • 12g / 200g • 五段注水",
    filterMethodRows = listOf(
        "器具与水" to "Hario V60 陶瓷滤杯、CAFEC 麻滤纸（100g 热水润湿）、91°C 水（2GH/1KH）",
        "五段时间轴" to "0:00 → 30g 闷蒸 • 0:30 → 70g • 1:00 → 110g • 1:30 → 160g • 2:00 → 200g",
        "绕圈扰动" to "每段快速 3–4 秒注水，大范围水平螺旋绕圈至粉床边缘",
        "下水时间" to "目标总时长 3:00–3:15；液面消失后等待 10 秒移开滤杯"
    ),
    espressoMethodEyebrow = "SUBSTANCE 意式法",
    espressoMethodTitle = "长预浸与高干净度",
    espressoMethodRows = listOf(
        "配方" to "20g 粉、91°C 水温、18–20 秒预浸泡，萃取至 1:2.2–1:2.7（总时长约 28 秒）",
        "粉饼准备" to "保持粉碗干燥洁净，手掌轻拍布粉，Hog 针一次进出后水平压粉",
        "养豆建议" to "手冲养豆 1 周、意式 10 天以上；在巅峰赏味期冷冻分装单份豆",
        "品鉴仪式" to "先闻干香，充分搅拌咖啡液，按热 → 温 → 凉顺序品尝"
    ),
    appSettingsEyebrow = "应用设置",
    languageLabel = "语言 / Language",
    appUpdatesLabel = "应用更新",
    currentVersionPrefix = "当前版本",
    checkForUpdatesCta = "检查更新",
    checkingUpdatesLabel = "正在检查 GitHub 发布...",
    upToDateLabel = "已是最新版本",
    updateAvailableTitle = "发现新版本",
    downloadAndInstallCta = "下载并安装",
    downloadingUpdateLabel = "正在下载 APK...",
    installNowCta = "立即安装",
    laterLabel = "稍后",
    allowUnknownSourcesHint = "请在系统设置中允许 Cadence 安装应用，然后再次点击「立即安装」。",
    extractionUnder = "萃取不足（偏酸）",
    extractionSlightlyUnder = "略微不足",
    extractionBalanced = "平衡（甜感佳）",
    extractionSlightlyOver = "略微过度",
    extractionOver = "萃取过度（偏苦）",
    extractionUnderShort = "不足",
    extractionSlightlyUnderShort = "略不足",
    extractionBalancedShort = "平衡",
    extractionSlightlyOverShort = "略过度",
    extractionOverShort = "过度",
    screenAwakeLabel = "屏幕常亮中",
    alertSoundLabel = "提示音",
    alertVoiceLabel = "语音",
    alertHapticLabel = "震动",
    pourScheduleTitle = "手冲分段注水计划",
    pourScheduleSubtitle = "自定义每段注水时间与目标水量（按总水量自动等比缩放）",
    editScheduleCta = "编辑",
    stepTimeSecLabel = "秒",
    stepTargetGramsLabel = "目标(g)",
    stepNoteLabel = "备注",
    addPourStepCta = "添加分段",
    saveScheduleCta = "保存计划",
    resetScheduleCta = "恢复默认",
    scheduleSavedMsg = "注水计划已保存",
    nextStagePrefix = "下一段",
    countdownInPrefix = "还有",
    bloomEndsInPrefix = "预浸泡剩余",
    saveNextBrewReminderLabel = "将此建议设为该豆子下次冲煮提醒",
    lastDiagnosisPrefix = "上次诊断",
    applyTipCta = "一键应用",
    tipAppliedMsg = "已应用下次冲煮建议",
    overallScorePrefix = "综合",
    quickTagHot = "热饮",
    quickTagWarm = "温凉",
    quickTagCool = "冷饮",
    locationLabel = "地点",
    locationHome = "在家",
    locationCoffeeShop = "咖啡馆",
    locationMeticulous = "Meticulous",
    coffeeShopNameLabel = "咖啡馆 / 地点",
    coffeeShopNamePlaceholder = "如：Substance Café, 巴黎",
    filterMethodLabel = "方式",
    filterBeansLabel = "豆子",
    filterLocationLabel = "地点",
    speakSearchContentDesc = "语音搜索",
    shelfTabLabel = "豆架",
    catalogTabLabel = "目录",
    remainingWeightLabel = "剩余克重 (g)",
    bagWeightLabel = "整袋克重 (g)",
    leftSuffix = "剩余",
    addToShelfCta = "加入豆架",
    onShelfBadge = "在豆架",
    removeFromShelfCta = "移出豆架",
    manageShelfCta = "管理豆架",
    emptyShelfTitle = "豆架暂无咖啡豆",
    emptyShelfBody = "添加您手头的豆子或从目录加入，即可追踪剩余克重。",
    browseCatalogCta = "浏览目录",
    meticulousAutoStart = "自动开始",
    meticulousReadyForBrew = "准备就绪",
    meticulousHeatingPrefix = "加热中",
    meticulousReadyCheck = "已就绪 ✓",
    meticulousBrewAction = "萃取",
    meticulousStopAction = "停止",
    meticulousOffline = "离线",
    meticulousSetIpHint = "请在设备与设置中填写 IP",
    meticulousStandbyTapToWake = "待机中 · 点击唤醒",
    subTabBeans = "咖啡豆",
    subTabGearAndSetup = "设备与设置",
    themeLabel = "外观",
    darkThemeLabel = "深色",
    lightThemeLabel = "浅色",
    markEmptyCta = "已喝完",
    brewOptionsHeader = "冲煮选项"
)

fun stringsForLanguage(language: AppLanguage): AppStrings = when (language) {
    AppLanguage.ENGLISH -> EnglishStrings
    AppLanguage.FRENCH -> FrenchStrings
    AppLanguage.CHINESE -> ChineseStrings
}

val LocalStrings = staticCompositionLocalOf { EnglishStrings }

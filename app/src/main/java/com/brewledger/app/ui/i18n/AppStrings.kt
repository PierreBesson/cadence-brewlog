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

interface AppStrings {
    val language: AppLanguage
    // Navigation & Top Bar
    val tabBrew: String
    val tabLog: String
    val tabBeans: String
    val tabGuide: String
    val titlePastBrews: String
    val titleBeansAndGear: String
    val titleDialInGuide: String
    val modeEspresso: String
    val modeFilter: String
    // Brew Tracker — Step 1: Extraction
    val coffeeLabel: String
    val selectCoffee: String
    val noCoffeeSelected: String
    val addOrManageBeans: String
    val shotProfileHeader: String
    val customProfile: String
    val newProfileTitle: String
    val editProfileTitle: String
    val profileNameLabel: String
    val profileDescriptionLabel: String
    val profileRatioLabel: String
    val profileBloomLabel: String
    val profileMinSecLabel: String
    val profileMaxSecLabel: String
    val deleteLabel: String
    val cancelLabel: String
    val saveLabel: String
    val startBloom: String
    val startPull: String
    val startTimer: String
    val finishShot: String
    val finishBrew: String
    val resetLabel: String
    val grindLabel: String
    val tempLabel: String
    val doseLabel: String
    val yieldLabel: String
    val waterLabel: String
    val bloomLabel: String
    val totalTimeLabel: String
    val poursLabel: String
    val ratioLabel: String
    val pressureProfileLabel: String
    val drinkStyleLabel: String
    val milkLabel: String
    val dripperLabel: String
    val filterPaperLabel: String
    val puckPrepLabel: String
    val frozenDoseLabel: String
    val extractionCompleteCta: String
    // Brew Tracker — Step 2: Evaluation
    val brewSummaryTitle: String
    val editLabel: String
    val stirRitualTitle: String
    val stirRitualBody: String
    val filterSwirlRitualTitle: String
    val filterSwirlRitualBody: String
    val dismissLabel: String
    val extractionAndTasteTitle: String
    val applyNextBrew: String
    val favoriteLabel: String
    val dialedInLabel: String
    val notesSectionTitle: String
    val notesPlaceholder: String
    val speakNotesContentDesc: String
    val sensoryOptionalHeader: String
    val sweetnessLabel: String
    val clarityLabel: String
    val acidityLabel: String
    val bodyLabel: String
    val dryAromaLabel: String
    val dryAromaPlaceholder: String
    val cooledSipLabel: String
    val cooledSipPlaceholder: String
    val technicalOptionalHeader: String
    val tdsInputLabel: String
    val extractionYieldLabel: String
    val backLabel: String
    val logShotCta: String
    // Past Brews / Ledger
    val totalBrewsMetric: String
    val dialedInMetric: String
    val favoritesMetric: String
    val searchPlaceholder: String
    val filterAllBrews: String
    val filterAllBeans: String
    val filterAllMethods: String
    val noMatchingBrewsTitle: String
    val noMatchingBrewsBody: String
    val todayLabel: String
    val yesterdayLabel: String
    val brewSingular: String
    val brewPlural: String
    val vsPrevLabel: String
    val setupAndRitualHeader: String
    val notesLabel: String
    val saveNotesCta: String
    val repeatRecipeCta: String
    val statGrind: String
    val statDose: String
    val statYield: String
    val statWater: String
    val statRatio: String
    val statBloom: String
    val statPours: String
    val statTotal: String
    val statFlow: String
    val statTaste: String
    val statTemp: String
    val statSweet: String
    val statClarity: String
    val statAcidity: String
    val statBody: String
    // Beans & Gear
    val coffeeShelfTitle: String
    val coffeeShelfSubtitle: String
    val addBeanCta: String
    val substanceCoffeesTitle: String
    val lotsSuffix: String
    val searchBeansPlaceholder: String
    val noMatchingBeansTitle: String
    val clearFiltersCta: String
    val equipmentAndWaterTitle: String
    val equipmentSubtitle: String
    val espressoMachineLabel: String
    val grinderLabel: String
    val basketLabel: String
    val waterProfileLabel: String
    val waterTdsLabel: String
    val accessoriesLabel: String
    val saveEquipmentCta: String
    val brewCta: String
    val addBeanSheetTitle: String
    val editBeanSheetTitle: String
    val coffeeNameLabel: String
    val roasterLabel: String
    val originLabel: String
    val varietalLabel: String
    val processLabel: String
    val roastLevelLabel: String
    val storageStateLabel: String
    val roastDateLabel: String
    val tastingNotesBeanLabel: String
    val saveBeanCta: String
    // Bag Scanner
    val scanBagCta: String
    val scanBagTitle: String
    val scanBagSubtitle: String
    val bagFrontLabel: String
    val bagBackLabel: String
    val bagBackOptionalHint: String
    val takePhotoCta: String
    val pickGalleryCta: String
    val analyzeBagCta: String
    val scanningReadingLabels: String
    val scanningAnalyzingAi: String
    val scanningParsingProfile: String
    val scanNoTextFound: String
    val scanFilledWithGeminiNano: String
    val scanFilledWithOcr: String
    val scanRawTextToggle: String
    // Barista Guide
    val guideHeadline: String
    val guideSubtitle: String
    val adjustByTasteEyebrow: String
    val guideDiagnoses: List<GuideDiagnosisText>
    val sensoryScaleEyebrow: String
    val sensoryScaleTitle: String
    val sensoryScaleRows: List<Pair<String, String>>
    val filterMethodEyebrow: String
    val filterMethodTitle: String
    val filterMethodRows: List<Pair<String, String>>
    val espressoMethodEyebrow: String
    val espressoMethodTitle: String
    val espressoMethodRows: List<Pair<String, String>>
    // App Settings (Hidden inside Guide) & Auto-Updater
    val appSettingsEyebrow: String
    val languageLabel: String
    val appUpdatesLabel: String
    val currentVersionPrefix: String
    val checkForUpdatesCta: String
    val checkingUpdatesLabel: String
    val upToDateLabel: String
    val updateAvailableTitle: String
    val downloadAndInstallCta: String
    val downloadingUpdateLabel: String
    val installNowCta: String
    val laterLabel: String
    val allowUnknownSourcesHint: String
    // Enums
    val extractionUnder: String
    val extractionSlightlyUnder: String
    val extractionBalanced: String
    val extractionSlightlyOver: String
    val extractionOver: String
    val extractionUnderShort: String
    val extractionSlightlyUnderShort: String
    val extractionBalancedShort: String
    val extractionSlightlyOverShort: String
    val extractionOverShort: String
    // Wake Lock, Alerts & Custom Pour Schedule
    val screenAwakeLabel: String
    val alertSoundLabel: String
    val alertVoiceLabel: String
    val alertHapticLabel: String
    val pourScheduleTitle: String
    val pourScheduleSubtitle: String
    val editScheduleCta: String
    val stepTimeSecLabel: String
    val stepTargetGramsLabel: String
    val stepNoteLabel: String
    val addPourStepCta: String
    val saveScheduleCta: String
    val resetScheduleCta: String
    val scheduleSavedMsg: String
    val nextStagePrefix: String
    val countdownInPrefix: String
    val bloomEndsInPrefix: String
    // Interactive Sensory & Next-Brew Dial-In Loop
    val saveNextBrewReminderLabel: String
    val lastDiagnosisPrefix: String
    val applyTipCta: String
    val tipAppliedMsg: String
    val overallScorePrefix: String
    val quickTagHot: String
    val quickTagWarm: String
    val quickTagCool: String
    // Brew Location (Home / Coffee Shop / Meticulous)
    val locationLabel: String
    val locationHome: String
    val locationCoffeeShop: String
    val locationMeticulous: String
    val coffeeShopNameLabel: String
    val coffeeShopNamePlaceholder: String
    // Compact Log Filters & Voice Search
    val filterMethodLabel: String
    val filterBeansLabel: String
    val filterLocationLabel: String
    val speakSearchContentDesc: String
    // Shelf vs Catalog & Bag Weight
    val shelfTabLabel: String
    val catalogTabLabel: String
    val remainingWeightLabel: String
    val bagWeightLabel: String
    val leftSuffix: String
    val addToShelfCta: String
    val onShelfBadge: String
    val removeFromShelfCta: String
    val manageShelfCta: String
    val emptyShelfTitle: String
    val emptyShelfBody: String
    val browseCatalogCta: String
    // Meticulous Live Strip & UX Polish (v1.27.0)
    val meticulousAutoStart: String
    val meticulousReadyForBrew: String
    val meticulousHeatingPrefix: String
    val meticulousReadyCheck: String
    val meticulousBrewAction: String
    val meticulousAutoBrew: String
    val meticulousAutoBrewArmed: String
    val meticulousAutoBrewPopupTitle: String
    val meticulousAutoBrewPopupBody: String
    val meticulousStartAction: String
    val sinceBrewPrefix: String
    val meticulousStopAction: String
    val meticulousOffline: String
    val meticulousSetIpHint: String
    val meticulousStandbyTapToWake: String
    val subTabBeans: String
    val subTabGearAndSetup: String
    val themeLabel: String
    val darkThemeLabel: String
    val lightThemeLabel: String
    val markEmptyCta: String
    val brewOptionsHeader: String
    // Brew Reminder Popup, 2-Tab Logs & Profiles, metprofiles.link & Rich Profile Editor
    val brewReminderTitle: String
    val meticulousLogsTab: String
    val meticulousProfilesTab: String
    val meticulousBrowseCommunityCta: String
    val meticulousCommunitySubtitle: String
    val meticulousImportByLinkHint: String
    val meticulousImportProfileCta: String
    val meticulousSaveToMachineLabel: String
    val meticulousSyncMachineCta: String
    val meticulousImportProfileJsonCta: String
    val meticulousImportShotJsonCta: String
    val meticulousPushToMachineCta: String
    val profileTempLabel: String
    val profileYieldCalcTitle: String
    val profileTargetWeightLabel: String
    val profileVariablesTitle: String
    val profileStagesTitle: String
    val profileStageTempDeltaLabel: String
    val profileExitTriggersLabel: String
    val profileLimitsLabel: String
}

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

object EnglishStrings : AppStrings {
    override val language = AppLanguage.ENGLISH
    override val tabBrew = "Brew"
    override val tabLog = "Log"
    override val tabBeans = "Beans"
    override val tabGuide = "Guide"
    override val titlePastBrews = "Past Brews"
    override val titleBeansAndGear = "Beans & Gear"
    override val titleDialInGuide = "Dial-In Guide"
    override val modeEspresso = "Espresso"
    override val modeFilter = "Filter"
    override val coffeeLabel = "COFFEE"
    override val selectCoffee = "Select Coffee"
    override val noCoffeeSelected = "No coffee selected"
    override val addOrManageBeans = "Add / Manage Beans"
    override val shotProfileHeader = "SHOT PROFILE"
    override val customProfile = "Custom"
    override val newProfileTitle = "New Shot Profile"
    override val editProfileTitle = "Edit Shot Profile"
    override val profileNameLabel = "Profile Name"
    override val profileDescriptionLabel = "Description"
    override val profileRatioLabel = "Default Ratio (1:x)"
    override val profileBloomLabel = "Bloom (s)"
    override val profileMinSecLabel = "Min Time (s)"
    override val profileMaxSecLabel = "Max Time (s)"
    override val deleteLabel = "Delete"
    override val cancelLabel = "Cancel"
    override val saveLabel = "Save"
    override val startBloom = "Start Bloom"
    override val startPull = "Start Pull"
    override val startTimer = "Start Timer"
    override val finishShot = "Finish Shot"
    override val finishBrew = "Finish Brew"
    override val resetLabel = "Reset"
    override val grindLabel = "GRIND"
    override val tempLabel = "TEMP"
    override val doseLabel = "DOSE"
    override val yieldLabel = "YIELD"
    override val waterLabel = "WATER"
    override val bloomLabel = "BLOOM"
    override val totalTimeLabel = "TIME"
    override val poursLabel = "POURS"
    override val ratioLabel = "RATIO"
    override val pressureProfileLabel = "PRESSURE PROFILE"
    override val drinkStyleLabel = "DRINK"
    override val milkLabel = "MILK"
    override val dripperLabel = "DRIPPER"
    override val filterPaperLabel = "FILTER PAPER"
    override val puckPrepLabel = "PUCK PREP"
    override val frozenDoseLabel = "Frozen Dose"
    override val extractionCompleteCta = "Extraction Complete"
    override val brewSummaryTitle = "BREW SUMMARY"
    override val editLabel = "Edit"
    override val stirRitualTitle = "Stir & Let Cool"
    override val stirRitualBody = "Give the cup a thorough stir and taste as it cools — florals and sweetness open up around 50–60°C."
    override val filterSwirlRitualTitle = "Gentle Swirl & Let Cool"
    override val filterSwirlRitualBody = "Just give the carafe or cup a gentle swirl and taste as it cools — aromatics and sweetness open up around 50–60°C."
    override val dismissLabel = "Got it"
    override val extractionAndTasteTitle = "EXTRACTION & TASTE"
    override val applyNextBrew = "Apply for next brew"
    override val favoriteLabel = "Favorite"
    override val dialedInLabel = "Dialed In"
    override val notesSectionTitle = "Notes"
    override val notesPlaceholder = "Flavor notes, texture, or what to adjust next..."
    override val speakNotesContentDesc = "Dictate notes"
    override val sensoryOptionalHeader = "SENSORY"
    override val sweetnessLabel = "Sweetness"
    override val clarityLabel = "Clarity"
    override val acidityLabel = "Acidity"
    override val bodyLabel = "Body"
    override val dryAromaLabel = "Dry Grounds Aroma"
    override val dryAromaPlaceholder = "e.g., jasmine, bergamot, cocoa..."
    override val cooledSipLabel = "Cooled Sip Evolution"
    override val cooledSipPlaceholder = "How did sweetness & clarity open up as it cooled?"
    override val technicalOptionalHeader = "TECHNICAL DATA — TDS & EY%"
    override val tdsInputLabel = "TDS % (Refractometer)"
    override val extractionYieldLabel = "Extraction Yield"
    override val backLabel = "Back"
    override val logShotCta = "Log Shot"
    override val totalBrewsMetric = "Total Brews"
    override val dialedInMetric = "Dialed In"
    override val favoritesMetric = "Favorites"
    override val searchPlaceholder = "Beans, grind, aroma, location…"
    override val filterAllBrews = "All Brews"
    override val filterAllBeans = "All Beans"
    override val filterAllMethods = "All"
    override val noMatchingBrewsTitle = "No matching brews yet"
    override val noMatchingBrewsBody = "Log a brew in the Brew tab or adjust your filters to see past entries."
    override val todayLabel = "Today"
    override val yesterdayLabel = "Yesterday"
    override val brewSingular = "shot"
    override val brewPlural = "shots"
    override val vsPrevLabel = "vs prev:"
    override val setupAndRitualHeader = "SETUP & RITUAL"
    override val notesLabel = "Notes"
    override val saveNotesCta = "Save"
    override val repeatRecipeCta = "Repeat Recipe"
    override val statGrind = "GRIND"
    override val statDose = "DOSE"
    override val statYield = "YIELD"
    override val statWater = "WATER"
    override val statRatio = "RATIO"
    override val statBloom = "BLOOM"
    override val statPours = "POURS"
    override val statTotal = "TOTAL"
    override val statFlow = "FLOW"
    override val statTaste = "TASTE"
    override val statTemp = "TEMP"
    override val statSweet = "SWEET"
    override val statClarity = "CLARITY"
    override val statAcidity = "ACIDITY"
    override val statBody = "BODY"
    override val coffeeShelfTitle = "Coffee Shelf"
    override val coffeeShelfSubtitle = "Track roast dates & dialed-in recipes"
    override val addBeanCta = "Add Bean"
    override val substanceCoffeesTitle = "Substance Café"
    override val lotsSuffix = "lots"
    override val searchBeansPlaceholder = "Coffee, origin, notes…"
    override val noMatchingBeansTitle = "No beans match your filters"
    override val clearFiltersCta = "Clear filters"
    override val equipmentAndWaterTitle = "Equipment & Water"
    override val equipmentSubtitle = "Auto-attached to every brew you log"
    override val espressoMachineLabel = "Espresso Machine"
    override val grinderLabel = "Grinder"
    override val basketLabel = "Basket"
    override val waterProfileLabel = "Water Profile"
    override val waterTdsLabel = "Water TDS (ppm)"
    override val accessoriesLabel = "Other Accessories"
    override val saveEquipmentCta = "Save Equipment"
    override val brewCta = "Brew"
    override val addBeanSheetTitle = "Add Coffee Bean"
    override val editBeanSheetTitle = "Edit Coffee Bean"
    override val coffeeNameLabel = "Coffee Name"
    override val roasterLabel = "Roaster"
    override val originLabel = "Origin"
    override val varietalLabel = "Varietal"
    override val processLabel = "Process"
    override val roastLevelLabel = "Roast Level"
    override val storageStateLabel = "Storage State"
    override val roastDateLabel = "Roast Date"
    override val tastingNotesBeanLabel = "Notes"
    override val saveBeanCta = "Save Bean"
    override val scanBagCta = "Scan Bag"
    override val scanBagTitle = "Scan Coffee Bag"
    override val scanBagSubtitle = "Snap front & back labels to auto-fill bean details offline"
    override val bagFrontLabel = "Front of Bag"
    override val bagBackLabel = "Back of Bag"
    override val bagBackOptionalHint = "Optional • date & weight"
    override val takePhotoCta = "Camera"
    override val pickGalleryCta = "Gallery"
    override val analyzeBagCta = "Analyze Bag"
    override val scanningReadingLabels = "Reading front & back labels…"
    override val scanningAnalyzingAi = "Analyzing with on-device Gemini Nano…"
    override val scanningParsingProfile = "Extracting coffee profile…"
    override val scanNoTextFound = "Couldn't read text from the photo. Try a sharper, well-lit shot."
    override val scanFilledWithGeminiNano = "Auto-filled on-device with Gemini Nano"
    override val scanFilledWithOcr = "Auto-filled on-device with ML Kit OCR"
    override val scanRawTextToggle = "Scanned label text"
    override val guideHeadline = "Barista Dial-In Guide"
    override val guideSubtitle = "Espresso & Filter craft inspired by Joachim Morceau (Substance Café)."
    override val adjustByTasteEyebrow = "ADJUST BY TASTE"
    override val guideDiagnoses = listOf(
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
    )
    override val sensoryScaleEyebrow = "SENSORY SCALE (1–5)"
    override val sensoryScaleTitle = "How to Score Your Cup"
    override val sensoryScaleRows = listOf(
        "Sweetness" to "1–2: Chalky, hollow, or harsh • 3: Balanced caramel/cane • 4–5: Syrupy, ripe fruit, honey, lingering sweet finish",
        "Clarity" to "1–2: Muddy, blended together • 3: 1–2 distinct notes • 4–5: Transparent & layered — clear florals, fruit, and finish",
        "Acidity" to "1–2: Flat or muted • 3: Soft, rounded • 4–5: Vivid, juicy, sparkling (good acidity makes your mouth water; sour puckers)",
        "Body" to "1–2: Tea-like, crisp, light • 3: Silky, juicy medium • 4–5: Creamy, syrupy, velvety heavy weight"
    )
    override val filterMethodEyebrow = "SUBSTANCE FILTER METHOD"
    override val filterMethodTitle = "Substance V60 • 12g / 200g • 5 Pours"
    override val filterMethodRows = listOf(
        "Gear & Water" to "Hario V60 ceramic, CAFEC Abaca paper (rinse with 100g), 91°C water (2GH/1KH)",
        "5-Pour Clock" to "0:00 → 30g bloom • 0:30 → 70g • 1:00 → 110g • 1:30 → 160g • 2:00 → 200g",
        "Agitation" to "Fast 3–4s pours with big horizontal spirals reaching the edges of the coffee bed",
        "Drawdown" to "Target 3:00–3:15 total; remove dripper 10s after water disappears from the top bed"
    )
    override val espressoMethodEyebrow = "SUBSTANCE ESPRESSO METHOD"
    override val espressoMethodTitle = "Long Pre-Wetting & Clarity"
    override val espressoMethodRows = listOf(
        "Recipe" to "20g dose at 91°C, 18–20s pre-wetting bloom, then pull to 1:2.2–1:2.7 (~28s total)",
        "Puck Prep" to "Clean dry basket, palm tap distribution, Hog puck irrigator once in & out, then tamp",
        "Resting" to "Rest 1 week after roasting for filter and 10+ days for espresso; freeze doses at peak",
        "Tasting Ritual" to "Smell dry grounds, stir the cup well, and evaluate hot → warm → cold"
    )
    override val appSettingsEyebrow = "APP SETTINGS"
    override val languageLabel = "Language"
    override val appUpdatesLabel = "App Updates"
    override val currentVersionPrefix = "Installed version"
    override val checkForUpdatesCta = "Check for Updates"
    override val checkingUpdatesLabel = "Checking GitHub Releases..."
    override val upToDateLabel = "You're up to date"
    override val updateAvailableTitle = "Update Available"
    override val downloadAndInstallCta = "Download & Install"
    override val downloadingUpdateLabel = "Downloading APK..."
    override val installNowCta = "Install Now"
    override val laterLabel = "Later"
    override val allowUnknownSourcesHint = "Allow installing apps from Cadence in Settings, then tap Install Now."
    override val extractionUnder = "Under-Extracted (Sour)"
    override val extractionSlightlyUnder = "Slightly Under"
    override val extractionBalanced = "Balanced (Sweet)"
    override val extractionSlightlyOver = "Slightly Over"
    override val extractionOver = "Over-Extracted (Bitter)"
    override val extractionUnderShort = "Under"
    override val extractionSlightlyUnderShort = "Sl. Under"
    override val extractionBalancedShort = "Balanced"
    override val extractionSlightlyOverShort = "Sl. Over"
    override val extractionOverShort = "Over"
    override val screenAwakeLabel = "Screen Awake"
    override val alertSoundLabel = "Chime"
    override val alertVoiceLabel = "Voice"
    override val alertHapticLabel = "Vibrate"
    override val pourScheduleTitle = "Filter Pour Schedule"
    override val pourScheduleSubtitle = "Customize pour timings & weights (scales automatically with total water)"
    override val editScheduleCta = "Edit"
    override val stepTimeSecLabel = "Sec"
    override val stepTargetGramsLabel = "Target (g)"
    override val stepNoteLabel = "Note"
    override val addPourStepCta = "Add Pour"
    override val saveScheduleCta = "Save Schedule"
    override val resetScheduleCta = "Reset Default"
    override val scheduleSavedMsg = "Pour schedule saved"
    override val nextStagePrefix = "Next"
    override val countdownInPrefix = "in"
    override val bloomEndsInPrefix = "Bloom ends in"
    override val saveNextBrewReminderLabel = "Save as next-brew reminder for this bean"
    override val lastDiagnosisPrefix = "Last time"
    override val applyTipCta = "Apply"
    override val tipAppliedMsg = "Next-brew adjustment applied"
    override val overallScorePrefix = "Avg"
    override val quickTagHot = "Hot"
    override val quickTagWarm = "Warm"
    override val quickTagCool = "Cool"
    override val locationLabel = "LOCATION"
    override val locationHome = "Home"
    override val locationCoffeeShop = "Coffee Shop"
    override val locationMeticulous = "Meticulous"
    override val coffeeShopNameLabel = "Coffee shop / Location"
    override val coffeeShopNamePlaceholder = "e.g., Substance Café, Paris"
    override val filterMethodLabel = "Method"
    override val filterBeansLabel = "Beans"
    override val filterLocationLabel = "Location"
    override val speakSearchContentDesc = "Voice search"
    override val shelfTabLabel = "Shelf"
    override val catalogTabLabel = "Catalog"
    override val remainingWeightLabel = "Remaining (g)"
    override val bagWeightLabel = "Bag size (g)"
    override val leftSuffix = "left"
    override val addToShelfCta = "Add to Shelf"
    override val onShelfBadge = "On Shelf"
    override val removeFromShelfCta = "Remove from Shelf"
    override val manageShelfCta = "Manage Shelf"
    override val emptyShelfTitle = "Your shelf is empty"
    override val emptyShelfBody = "Add a bag you own or pick one from the Catalog to track remaining grams."
    override val browseCatalogCta = "Browse Catalog"
    override val meticulousAutoStart = "Auto Start"
    override val meticulousReadyForBrew = "Ready for brew"
    override val meticulousHeatingPrefix = "Heating"
    override val meticulousReadyCheck = "Ready ✓"
    override val meticulousBrewAction = "Brew"
    override val meticulousAutoBrew = "AutoBrew"
    override val meticulousAutoBrewArmed = "AutoBrew ON"
    override val meticulousAutoBrewPopupTitle = "AutoBrew Armed"
    override val meticulousAutoBrewPopupBody = "Extraction will start automatically as soon as the Meticulous finishes heating and is ready. Make sure your portafilter and cup are in place."
    override val meticulousStartAction = "Start"
    override val sinceBrewPrefix = "Since brew"
    override val meticulousStopAction = "Stop"
    override val meticulousOffline = "Offline"
    override val meticulousSetIpHint = "Set IP in Gear & Setup"
    override val meticulousStandbyTapToWake = "Standby · Tap to wake"
    override val subTabBeans = "Beans"
    override val subTabGearAndSetup = "Gear & Setup"
    override val themeLabel = "Appearance"
    override val darkThemeLabel = "Dark"
    override val lightThemeLabel = "Light"
    override val markEmptyCta = "Empty"
    override val brewOptionsHeader = "Brew Options"
    override val brewReminderTitle = "Brew Reminder"
    override val meticulousLogsTab = "Extraction Logs"
    override val meticulousProfilesTab = "Profiles"
    override val meticulousBrowseCommunityCta = "Browse metprofiles.link"
    override val meticulousCommunitySubtitle = "Explore & import community profiles in one tap"
    override val meticulousImportByLinkHint = "Paste metprofiles.link URL or ID"
    override val meticulousImportProfileCta = "Import Profile"
    override val meticulousSaveToMachineLabel = "Also save to Meticulous"
    override val meticulousSyncMachineCta = "Sync Machine"
    override val meticulousImportProfileJsonCta = "Import profile .json"
    override val meticulousImportShotJsonCta = "Import .shot.json"
    override val meticulousPushToMachineCta = "Send to machine"
    override val profileTempLabel = "Temperature (°C)"
    override val profileYieldCalcTitle = "Yield & Ratio Calculator"
    override val profileTargetWeightLabel = "Target weight (g)"
    override val profileVariablesTitle = "Profile Variables"
    override val profileStagesTitle = "Profile Stages"
    override val profileStageTempDeltaLabel = "Temp offset (°C)"
    override val profileExitTriggersLabel = "Exit triggers"
    override val profileLimitsLabel = "Limits"
}

object FrenchStrings : AppStrings {
    override val language = AppLanguage.FRENCH
    override val tabBrew = "Extraire"
    override val tabLog = "Journal"
    override val tabBeans = "Grains"
    override val tabGuide = "Guide"
    override val titlePastBrews = "Historique"
    override val titleBeansAndGear = "Grains & Matériel"
    override val titleDialInGuide = "Guide Barista"
    override val modeEspresso = "Espresso"
    override val modeFilter = "Filtre"
    override val coffeeLabel = "CAFÉ"
    override val selectCoffee = "Choisir un café"
    override val noCoffeeSelected = "Aucun café sélectionné"
    override val addOrManageBeans = "Ajouter / Gérer les grains"
    override val shotProfileHeader = "PROFIL D'EXTRACTION"
    override val customProfile = "Perso"
    override val newProfileTitle = "Nouveau profil"
    override val editProfileTitle = "Modifier le profil"
    override val profileNameLabel = "Nom du profil"
    override val profileDescriptionLabel = "Description"
    override val profileRatioLabel = "Ratio par défaut (1:x)"
    override val profileBloomLabel = "Bloom (s)"
    override val profileMinSecLabel = "Temps min (s)"
    override val profileMaxSecLabel = "Temps max (s)"
    override val deleteLabel = "Supprimer"
    override val cancelLabel = "Annuler"
    override val saveLabel = "Enregistrer"
    override val startBloom = "Démarrer Bloom"
    override val startPull = "Démarrer"
    override val startTimer = "Démarrer"
    override val finishShot = "Arrêter"
    override val finishBrew = "Terminer"
    override val resetLabel = "Réinit."
    override val grindLabel = "MOUTURE"
    override val tempLabel = "TEMP"
    override val doseLabel = "DOSE"
    override val yieldLabel = "RENDEMENT"
    override val waterLabel = "EAU"
    override val bloomLabel = "BLOOM"
    override val totalTimeLabel = "TEMPS"
    override val poursLabel = "VERSEMENTS"
    override val ratioLabel = "RATIO"
    override val pressureProfileLabel = "PROFIL DE PRESSION"
    override val drinkStyleLabel = "BOISSON"
    override val milkLabel = "LAIT"
    override val dripperLabel = "DRIPPER"
    override val filterPaperLabel = "FILTRE PAPIER"
    override val puckPrepLabel = "PRÉPARATION"
    override val frozenDoseLabel = "Dose congelée"
    override val extractionCompleteCta = "Extraction terminée"
    override val brewSummaryTitle = "RÉSUMÉ DE L'EXTRACTION"
    override val editLabel = "Modifier"
    override val stirRitualTitle = "Mélanger & Laisser tiédir"
    override val stirRitualBody = "Mélangez bien la tasse et goûtez en refroidissant — les notes florales et la douceur s'ouvrent vers 50–60°C."
    override val filterSwirlRitualTitle = "Tourbillonner légèrement & Laisser tiédir"
    override val filterSwirlRitualBody = "Faites simplement tourner légèrement la carafe ou la tasse (sans mélanger) et goûtez en refroidissant — les arômes s'ouvrent vers 50–60°C."
    override val dismissLabel = "Compris"
    override val extractionAndTasteTitle = "EXTRACTION & GOÛT"
    override val applyNextBrew = "Appliquer pour la prochaine"
    override val favoriteLabel = "Favori"
    override val dialedInLabel = "Réglé"
    override val notesSectionTitle = "Notes"
    override val notesPlaceholder = "Arômes, texture ou prochain ajustement..."
    override val speakNotesContentDesc = "Dicter les notes"
    override val sensoryOptionalHeader = "SENSORIEL"
    override val sweetnessLabel = "Douceur"
    override val clarityLabel = "Clarté"
    override val acidityLabel = "Acidité"
    override val bodyLabel = "Corps"
    override val dryAromaLabel = "Arôme à sec"
    override val dryAromaPlaceholder = "ex. jasmin, bergamote, cacao..."
    override val cooledSipLabel = "Évolution en refroidissant"
    override val cooledSipPlaceholder = "Comment la douceur et la clarté ont-elles évolué ?"
    override val technicalOptionalHeader = "DONNÉES TECHNIQUES — TDS & EY%"
    override val tdsInputLabel = "TDS % (Réfractomètre)"
    override val extractionYieldLabel = "Taux d'extraction"
    override val backLabel = "Retour"
    override val logShotCta = "Enregistrer"
    override val totalBrewsMetric = "Extractions"
    override val dialedInMetric = "Réglés"
    override val favoritesMetric = "Favoris"
    override val searchPlaceholder = "Café, mouture, arômes, lieu…"
    override val filterAllBrews = "Tous"
    override val filterAllBeans = "Tous les grains"
    override val filterAllMethods = "Tout"
    override val noMatchingBrewsTitle = "Aucune extraction trouvée"
    override val noMatchingBrewsBody = "Enregistrez une extraction dans l'onglet Extraire ou ajustez vos filtres."
    override val todayLabel = "Aujourd'hui"
    override val yesterdayLabel = "Hier"
    override val brewSingular = "shot"
    override val brewPlural = "shots"
    override val vsPrevLabel = "vs préc. :"
    override val setupAndRitualHeader = "MATÉRIEL & RITUEL"
    override val notesLabel = "Notes"
    override val saveNotesCta = "Enregistrer"
    override val repeatRecipeCta = "Répéter la recette"
    override val statGrind = "MOUTURE"
    override val statDose = "DOSE"
    override val statYield = "REND."
    override val statWater = "EAU"
    override val statRatio = "RATIO"
    override val statBloom = "BLOOM"
    override val statPours = "VERSEMENTS"
    override val statTotal = "TOTAL"
    override val statFlow = "DÉBIT"
    override val statTaste = "GOÛT"
    override val statTemp = "TEMP"
    override val statSweet = "DOUCEUR"
    override val statClarity = "CLARTÉ"
    override val statAcidity = "ACIDITÉ"
    override val statBody = "CORPS"
    override val coffeeShelfTitle = "Étagère à cafés"
    override val coffeeShelfSubtitle = "Suivez les dates de torréfaction et recettes"
    override val addBeanCta = "Ajouter"
    override val substanceCoffeesTitle = "Substance Café"
    override val lotsSuffix = "lots"
    override val searchBeansPlaceholder = "Café, origine, notes…"
    override val noMatchingBeansTitle = "Aucun café ne correspond aux filtres"
    override val clearFiltersCta = "Réinitialiser"
    override val equipmentAndWaterTitle = "Matériel & Eau"
    override val equipmentSubtitle = "Attaché automatiquement à chaque extraction"
    override val espressoMachineLabel = "Machine Espresso"
    override val grinderLabel = "Moulin"
    override val basketLabel = "Panier / Filtre"
    override val waterProfileLabel = "Profil d'eau"
    override val waterTdsLabel = "TDS de l'eau (ppm)"
    override val accessoriesLabel = "Autres accessoires"
    override val saveEquipmentCta = "Enregistrer le matériel"
    override val brewCta = "Extraire"
    override val addBeanSheetTitle = "Ajouter un café"
    override val editBeanSheetTitle = "Modifier le café"
    override val coffeeNameLabel = "Nom du café"
    override val roasterLabel = "Torréfacteur"
    override val originLabel = "Origine"
    override val varietalLabel = "Variété"
    override val processLabel = "Process"
    override val roastLevelLabel = "Torréfaction"
    override val storageStateLabel = "État de conservation"
    override val roastDateLabel = "Date de torréfaction"
    override val tastingNotesBeanLabel = "Notes"
    override val saveBeanCta = "Enregistrer"
    override val scanBagCta = "Scanner"
    override val scanBagTitle = "Scanner un paquet"
    override val scanBagSubtitle = "Photographiez le recto et le verso pour pré-remplir hors ligne"
    override val bagFrontLabel = "Recto du paquet"
    override val bagBackLabel = "Verso du paquet"
    override val bagBackOptionalHint = "Optionnel • date & poids"
    override val takePhotoCta = "Photo"
    override val pickGalleryCta = "Galerie"
    override val analyzeBagCta = "Analyser le paquet"
    override val scanningReadingLabels = "Lecture des étiquettes recto & verso…"
    override val scanningAnalyzingAi = "Analyse locale avec Gemini Nano…"
    override val scanningParsingProfile = "Extraction du profil du café…"
    override val scanNoTextFound = "Aucun texte détecté. Essayez une photo plus nette et bien éclairée."
    override val scanFilledWithGeminiNano = "Pré-rempli en local avec Gemini Nano"
    override val scanFilledWithOcr = "Pré-rempli en local avec ML Kit OCR"
    override val scanRawTextToggle = "Texte scanné"
    override val guideHeadline = "Guide Barista"
    override val guideSubtitle = "Savoir-faire Espresso & Filtre inspiré par Joachim Morceau (Substance Café)."
    override val adjustByTasteEyebrow = "AJUSTER AU GOÛT"
    override val guideDiagnoses = listOf(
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
    )
    override val sensoryScaleEyebrow = "ÉCHELLE SENSORIELLE (1–5)"
    override val sensoryScaleTitle = "Comment noter votre tasse"
    override val sensoryScaleRows = listOf(
        "Douceur" to "1–2 : Crayeux, creux ou sec • 3 : Caramel/sucre de canne équilibré • 4–5 : Sirupeux, fruit mûr, miel, finale douce persistante",
        "Clarté" to "1–2 : Brouillon, confus • 3 : 1–2 notes distinctes • 4–5 : Transparent et précis — fleurs, fruits et finale bien définis",
        "Acidité" to "1–2 : Plate ou terne • 3 : Douce, arrondie • 4–5 : Vive, juteuse, pétillante (une belle acidité fait saliver)",
        "Corps" to "1–2 : Léger, type thé • 3 : Soyeux, moyen • 4–5 : Crémeux, sirupeux, velouté"
    )
    override val filterMethodEyebrow = "MÉTHODE FILTRE SUBSTANCE"
    override val filterMethodTitle = "Substance V60 • 12g / 200g • 5 Versements"
    override val filterMethodRows = listOf(
        "Matériel & Eau" to "Hario V60 céramique, filtre CAFEC Abaca (rincer avec 100g), eau à 91°C (2GH/1KH)",
        "Chrono 5 Versements" to "0:00 → 30g bloom • 0:30 → 70g • 1:00 → 110g • 1:30 → 160g • 2:00 → 200g",
        "Agitation" to "Versements rapides de 3–4s en grandes spirales horizontales jusqu'aux bords",
        "Écoulement" to "Objectif 3:00–3:15 au total ; retirer le dripper 10s après la fin de l'eau en surface"
    )
    override val espressoMethodEyebrow = "MÉTHODE ESPRESSO SUBSTANCE"
    override val espressoMethodTitle = "Pré-infusion longue & Clarté"
    override val espressoMethodRows = listOf(
        "Recette" to "Dose 20g à 91°C, pré-infusion 18–20s, puis extraction vers 1:2.2–1:2.7 (~28s total)",
        "Préparation" to "Panier propre et sec, répartition à la paume, irrigateur Hog une fois, puis tassage",
        "Repos" to "1 semaine après torréfaction en filtre, 10+ jours en espresso ; congelez vos doses au pic",
        "Rituel" to "Sentez la mouture sèche, mélangez la tasse et goûtez chaud → tiède → froid"
    )
    override val appSettingsEyebrow = "PARAMÈTRES DE L'APPLICATION"
    override val languageLabel = "Langue"
    override val appUpdatesLabel = "Mises à jour"
    override val currentVersionPrefix = "Version installée"
    override val checkForUpdatesCta = "Vérifier les mises à jour"
    override val checkingUpdatesLabel = "Vérification sur GitHub..."
    override val upToDateLabel = "Application à jour"
    override val updateAvailableTitle = "Mise à jour disponible"
    override val downloadAndInstallCta = "Télécharger & Installer"
    override val downloadingUpdateLabel = "Téléchargement de l'APK..."
    override val installNowCta = "Installer maintenant"
    override val laterLabel = "Plus tard"
    override val allowUnknownSourcesHint = "Autorisez l'installation depuis Cadence dans les Paramètres, puis appuyez à nouveau sur Installer."
    override val extractionUnder = "Sous-extrait (Acide)"
    override val extractionSlightlyUnder = "Légèrement sous-extrait"
    override val extractionBalanced = "Équilibré (Doux)"
    override val extractionSlightlyOver = "Légèrement sur-extrait"
    override val extractionOver = "Sur-extrait (Amer)"
    override val extractionUnderShort = "Sous-ext."
    override val extractionSlightlyUnderShort = "Lég. sous"
    override val extractionBalancedShort = "Équilibré"
    override val extractionSlightlyOverShort = "Lég. sur"
    override val extractionOverShort = "Sur-ext."
    override val screenAwakeLabel = "Écran actif"
    override val alertSoundLabel = "Son"
    override val alertVoiceLabel = "Voix"
    override val alertHapticLabel = "Vibreur"
    override val pourScheduleTitle = "Programme de versements"
    override val pourScheduleSubtitle = "Personnalisez les temps et poids (s'adapte au volume d'eau total)"
    override val editScheduleCta = "Modifier"
    override val stepTimeSecLabel = "Sec"
    override val stepTargetGramsLabel = "Cible (g)"
    override val stepNoteLabel = "Note"
    override val addPourStepCta = "Ajouter"
    override val saveScheduleCta = "Enregistrer"
    override val resetScheduleCta = "Réinitialiser"
    override val scheduleSavedMsg = "Programme enregistré"
    override val nextStagePrefix = "Suivant"
    override val countdownInPrefix = "dans"
    override val bloomEndsInPrefix = "Fin du bloom dans"
    override val saveNextBrewReminderLabel = "Enregistrer comme rappel pour ce café"
    override val lastDiagnosisPrefix = "Dernière fois"
    override val applyTipCta = "Appliquer"
    override val tipAppliedMsg = "Ajustement appliqué"
    override val overallScorePrefix = "Moy."
    override val quickTagHot = "Chaud"
    override val quickTagWarm = "Tiède"
    override val quickTagCool = "Froid"
    override val locationLabel = "LIEU"
    override val locationHome = "Maison"
    override val locationCoffeeShop = "Coffee Shop"
    override val locationMeticulous = "Meticulous"
    override val coffeeShopNameLabel = "Coffee shop / Lieu"
    override val coffeeShopNamePlaceholder = "ex. Substance Café, Paris"
    override val filterMethodLabel = "Méthode"
    override val filterBeansLabel = "Grains"
    override val filterLocationLabel = "Localisation"
    override val speakSearchContentDesc = "Recherche vocale"
    override val shelfTabLabel = "Étagère"
    override val catalogTabLabel = "Catalogue"
    override val remainingWeightLabel = "Restant (g)"
    override val bagWeightLabel = "Sachet (g)"
    override val leftSuffix = "restant"
    override val addToShelfCta = "Ajouter à l'étagère"
    override val onShelfBadge = "Sur l'étagère"
    override val removeFromShelfCta = "Retirer de l'étagère"
    override val manageShelfCta = "Gérer l'étagère"
    override val emptyShelfTitle = "Votre étagère est vide"
    override val emptyShelfBody = "Ajoutez un paquet ou choisissez un café du Catalogue pour suivre le poids restant."
    override val browseCatalogCta = "Parcourir le catalogue"
    override val meticulousAutoStart = "Départ auto"
    override val meticulousReadyForBrew = "Prêt à extraire"
    override val meticulousHeatingPrefix = "Chauffe"
    override val meticulousReadyCheck = "Prêt ✓"
    override val meticulousBrewAction = "Extraire"
    override val meticulousAutoBrew = "AutoExtraction"
    override val meticulousAutoBrewArmed = "AutoExtraction ON"
    override val meticulousAutoBrewPopupTitle = "AutoExtraction armée"
    override val meticulousAutoBrewPopupBody = "L'extraction démarrera automatiquement dès que la Meticulous aura fini de chauffer et sera prête. Assurez-vous que le porte-filtre et la tasse sont en place."
    override val meticulousStartAction = "Démarrer"
    override val sinceBrewPrefix = "Depuis extraction"
    override val meticulousStopAction = "Arrêter"
    override val meticulousOffline = "Hors ligne"
    override val meticulousSetIpHint = "Configurer l'IP dans Matériel"
    override val meticulousStandbyTapToWake = "En veille · Toucher pour réveiller"
    override val subTabBeans = "Cafés"
    override val subTabGearAndSetup = "Matériel & Réglages"
    override val themeLabel = "Apparence"
    override val darkThemeLabel = "Sombre"
    override val lightThemeLabel = "Clair"
    override val markEmptyCta = "Vide"
    override val brewOptionsHeader = "Options d'extraction"
    override val brewReminderTitle = "Rappel d'extraction"
    override val meticulousLogsTab = "Logs d'extraction"
    override val meticulousProfilesTab = "Profils"
    override val meticulousBrowseCommunityCta = "Parcourir metprofiles.link"
    override val meticulousCommunitySubtitle = "Naviguez et importez des profils communautaires en un clic"
    override val meticulousImportByLinkHint = "Coller un lien ou ID metprofiles.link"
    override val meticulousImportProfileCta = "Importer ce profil"
    override val meticulousSaveToMachineLabel = "Enregistrer aussi sur la Meticulous"
    override val meticulousSyncMachineCta = "Synchro machine"
    override val meticulousImportProfileJsonCta = "Importer profil .json"
    override val meticulousImportShotJsonCta = "Importer .shot.json"
    override val meticulousPushToMachineCta = "Envoyer sur machine"
    override val profileTempLabel = "Température (°C)"
    override val profileYieldCalcTitle = "Calculateur de rendement"
    override val profileTargetWeightLabel = "Poids cible (g)"
    override val profileVariablesTitle = "Variables du profil"
    override val profileStagesTitle = "Étapes du profil"
    override val profileStageTempDeltaLabel = "Décalage temp (°C)"
    override val profileExitTriggersLabel = "Conditions de sortie"
    override val profileLimitsLabel = "Limites"
}

object ChineseStrings : AppStrings {
    override val language = AppLanguage.CHINESE
    override val tabBrew = "冲煮"
    override val tabLog = "记录"
    override val tabBeans = "咖啡豆"
    override val tabGuide = "指南"
    override val titlePastBrews = "历史记录"
    override val titleBeansAndGear = "咖啡豆与器具"
    override val titleDialInGuide = "萃取指南"
    override val modeEspresso = "意式浓缩"
    override val modeFilter = "手冲"
    override val coffeeLabel = "咖啡豆"
    override val selectCoffee = "选择咖啡豆"
    override val noCoffeeSelected = "未选择咖啡豆"
    override val addOrManageBeans = "添加 / 管理咖啡豆"
    override val shotProfileHeader = "萃取曲线"
    override val customProfile = "自定义"
    override val newProfileTitle = "新建萃取曲线"
    override val editProfileTitle = "编辑萃取曲线"
    override val profileNameLabel = "曲线名称"
    override val profileDescriptionLabel = "说明"
    override val profileRatioLabel = "默认粉液比 (1:x)"
    override val profileBloomLabel = "预浸泡 / 闷蒸 (秒)"
    override val profileMinSecLabel = "最短时间 (秒)"
    override val profileMaxSecLabel = "最长时间 (秒)"
    override val deleteLabel = "删除"
    override val cancelLabel = "取消"
    override val saveLabel = "保存"
    override val startBloom = "开始预浸"
    override val startPull = "开始萃取"
    override val startTimer = "开始计时"
    override val finishShot = "结束萃取"
    override val finishBrew = "结束冲煮"
    override val resetLabel = "重置"
    override val grindLabel = "研磨度"
    override val tempLabel = "水温"
    override val doseLabel = "粉量"
    override val yieldLabel = "液重"
    override val waterLabel = "水量"
    override val bloomLabel = "预浸"
    override val totalTimeLabel = "总时长"
    override val poursLabel = "段数"
    override val ratioLabel = "粉液比"
    override val pressureProfileLabel = "压力曲线"
    override val drinkStyleLabel = "饮品"
    override val milkLabel = "牛奶"
    override val dripperLabel = "滤杯"
    override val filterPaperLabel = "滤纸"
    override val puckPrepLabel = "粉饼准备"
    override val frozenDoseLabel = "冷冻单份豆"
    override val extractionCompleteCta = "萃取完成"
    override val brewSummaryTitle = "萃取参数总览"
    override val editLabel = "编辑"
    override val stirRitualTitle = "搅拌并稍作降温"
    override val stirRitualBody = "充分搅拌咖啡液，随温度下降品尝 —— 50–60°C 时花香与甜感会明显展开。"
    override val filterSwirlRitualTitle = "轻轻摇匀并稍作降温"
    override val filterSwirlRitualBody = "只需轻轻晃动分享壶或咖啡杯即可（无需搅拌），随温度下降品尝 —— 50–60°C 时香气与甜感会明显展开。"
    override val dismissLabel = "知道了"
    override val extractionAndTasteTitle = "萃取与风味评价"
    override val applyNextBrew = "应用到下一次冲煮"
    override val favoriteLabel = "收藏"
    override val dialedInLabel = "已调好"
    override val notesSectionTitle = "笔记"
    override val notesPlaceholder = "风味描述、口感或下次想调整的参数..."
    override val speakNotesContentDesc = "语音输入笔记"
    override val sensoryOptionalHeader = "感官评分"
    override val sweetnessLabel = "甜度"
    override val clarityLabel = "干净度"
    override val acidityLabel = "酸质"
    override val bodyLabel = "醇厚度"
    override val dryAromaLabel = "干香"
    override val dryAromaPlaceholder = "如：茉莉花、佛手柑、可可..."
    override val cooledSipLabel = "降温后变化"
    override val cooledSipPlaceholder = "冷却后甜感和干净度有什么变化？"
    override val technicalOptionalHeader = "技术数据 — TDS 与萃取率"
    override val tdsInputLabel = "TDS %（浓度计）"
    override val extractionYieldLabel = "萃取率 EY%"
    override val backLabel = "返回"
    override val logShotCta = "保存记录"
    override val totalBrewsMetric = "总冲煮数"
    override val dialedInMetric = "已调好"
    override val favoritesMetric = "收藏"
    override val searchPlaceholder = "咖啡豆、研磨度、香气、地点…"
    override val filterAllBrews = "全部记录"
    override val filterAllBeans = "全部豆子"
    override val filterAllMethods = "全部"
    override val noMatchingBrewsTitle = "暂无匹配的记录"
    override val noMatchingBrewsBody = "在冲煮页保存一次记录，或调整筛选条件查看历史。"
    override val todayLabel = "今天"
    override val yesterdayLabel = "昨天"
    override val brewSingular = "杯"
    override val brewPlural = "杯"
    override val vsPrevLabel = "较上次："
    override val setupAndRitualHeader = "器具与仪式"
    override val notesLabel = "笔记"
    override val saveNotesCta = "保存"
    override val repeatRecipeCta = "复刻此配方"
    override val statGrind = "研磨"
    override val statDose = "粉量"
    override val statYield = "液重"
    override val statWater = "水量"
    override val statRatio = "比例"
    override val statBloom = "预浸"
    override val statPours = "段数"
    override val statTotal = "时长"
    override val statFlow = "流速"
    override val statTaste = "风味"
    override val statTemp = "水温"
    override val statSweet = "甜度"
    override val statClarity = "干净度"
    override val statAcidity = "酸质"
    override val statBody = "醇厚"
    override val coffeeShelfTitle = "咖啡豆架"
    override val coffeeShelfSubtitle = "记录烘焙日期与已调好的配方"
    override val addBeanCta = "添加豆子"
    override val substanceCoffeesTitle = "Substance Café"
    override val lotsSuffix = "款"
    override val searchBeansPlaceholder = "豆名、产地、风味…"
    override val noMatchingBeansTitle = "没有符合筛选条件的咖啡豆"
    override val clearFiltersCta = "清除筛选"
    override val equipmentAndWaterTitle = "器具与水质"
    override val equipmentSubtitle = "自动关联到每次保存的冲煮记录"
    override val espressoMachineLabel = "意式咖啡机"
    override val grinderLabel = "磨豆机"
    override val basketLabel = "粉碗"
    override val waterProfileLabel = "水质配方"
    override val waterTdsLabel = "水质 TDS (ppm)"
    override val accessoriesLabel = "其他配件"
    override val saveEquipmentCta = "保存器具配置"
    override val brewCta = "去冲煮"
    override val addBeanSheetTitle = "添加咖啡豆"
    override val editBeanSheetTitle = "编辑咖啡豆"
    override val coffeeNameLabel = "咖啡名称"
    override val roasterLabel = "烘焙商"
    override val originLabel = "产地"
    override val varietalLabel = "豆种"
    override val processLabel = "处理法"
    override val roastLevelLabel = "烘焙度"
    override val storageStateLabel = "保存状态"
    override val roastDateLabel = "烘焙日期"
    override val tastingNotesBeanLabel = "笔记"
    override val saveBeanCta = "保存咖啡豆"
    override val scanBagCta = "扫描豆袋"
    override val scanBagTitle = "扫描咖啡豆袋"
    override val scanBagSubtitle = "拍摄豆袋正反面，离线自动识别并填充信息"
    override val bagFrontLabel = "豆袋正面"
    override val bagBackLabel = "豆袋背面"
    override val bagBackOptionalHint = "可选 • 烘焙日期与净重"
    override val takePhotoCta = "拍照"
    override val pickGalleryCta = "相册"
    override val analyzeBagCta = "开始识别"
    override val scanningReadingLabels = "正在读取正反面标签…"
    override val scanningAnalyzingAi = "正在使用端侧 Gemini Nano 分析…"
    override val scanningParsingProfile = "正在提取咖啡豆信息…"
    override val scanNoTextFound = "未识别到清晰文字，请在光线充足处重新拍摄。"
    override val scanFilledWithGeminiNano = "已通过端侧 Gemini Nano 自动填充"
    override val scanFilledWithOcr = "已通过端侧 ML Kit OCR 自动填充"
    override val scanRawTextToggle = "查看识别原文"
    override val guideHeadline = "咖啡师调参指南"
    override val guideSubtitle = "灵感源自 Joachim Morceau (Substance Café) 的意式与手冲理念。"
    override val adjustByTasteEyebrow = "按风味调参"
    override val guideDiagnoses = listOf(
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
    )
    override val sensoryScaleEyebrow = "感官评分标准（1–5分）"
    override val sensoryScaleTitle = "如何给一杯咖啡打分"
    override val sensoryScaleRows = listOf(
        "甜度" to "1–2：粉感、空洞或尖锐 • 3：平衡的焦糖/蔗糖甜 • 4–5：糖浆感、熟果、蜂蜜，余韵持久回甘",
        "干净度" to "1–2：浑浊、风味混杂 • 3：可辨识 1–2 种风味 • 4–5：通透有层次 —— 花香、果香与尾韵清晰分明",
        "酸质" to "1–2：平淡沉闷 • 3：柔和圆润 • 4–5：明亮、多汁、生津（好酸质令人垂涎，尖酸则发涩）",
        "醇厚度" to "1–2：茶感、清爽轻盈 • 3：丝滑、多汁中等 • 4–5：奶油般顺滑、糖浆厚重质感"
    )
    override val filterMethodEyebrow = "SUBSTANCE 手冲法"
    override val filterMethodTitle = "Substance V60 • 12g / 200g • 五段注水"
    override val filterMethodRows = listOf(
        "器具与水" to "Hario V60 陶瓷滤杯、CAFEC 麻滤纸（100g 热水润湿）、91°C 水（2GH/1KH）",
        "五段时间轴" to "0:00 → 30g 闷蒸 • 0:30 → 70g • 1:00 → 110g • 1:30 → 160g • 2:00 → 200g",
        "绕圈扰动" to "每段快速 3–4 秒注水，大范围水平螺旋绕圈至粉床边缘",
        "下水时间" to "目标总时长 3:00–3:15；液面消失后等待 10 秒移开滤杯"
    )
    override val espressoMethodEyebrow = "SUBSTANCE 意式法"
    override val espressoMethodTitle = "长预浸与高干净度"
    override val espressoMethodRows = listOf(
        "配方" to "20g 粉、91°C 水温、18–20 秒预浸泡，萃取至 1:2.2–1:2.7（总时长约 28 秒）",
        "粉饼准备" to "保持粉碗干燥洁净，手掌轻拍布粉，Hog 针一次进出后水平压粉",
        "养豆建议" to "手冲养豆 1 周、意式 10 天以上；在巅峰赏味期冷冻分装单份豆",
        "品鉴仪式" to "先闻干香，充分搅拌咖啡液，按热 → 温 → 凉顺序品尝"
    )
    override val appSettingsEyebrow = "应用设置"
    override val languageLabel = "语言 / Language"
    override val appUpdatesLabel = "应用更新"
    override val currentVersionPrefix = "当前版本"
    override val checkForUpdatesCta = "检查更新"
    override val checkingUpdatesLabel = "正在检查 GitHub 发布..."
    override val upToDateLabel = "已是最新版本"
    override val updateAvailableTitle = "发现新版本"
    override val downloadAndInstallCta = "下载并安装"
    override val downloadingUpdateLabel = "正在下载 APK..."
    override val installNowCta = "立即安装"
    override val laterLabel = "稍后"
    override val allowUnknownSourcesHint = "请在系统设置中允许 Cadence 安装应用，然后再次点击「立即安装」。"
    override val extractionUnder = "萃取不足（偏酸）"
    override val extractionSlightlyUnder = "略微不足"
    override val extractionBalanced = "平衡（甜感佳）"
    override val extractionSlightlyOver = "略微过度"
    override val extractionOver = "萃取过度（偏苦）"
    override val extractionUnderShort = "不足"
    override val extractionSlightlyUnderShort = "略不足"
    override val extractionBalancedShort = "平衡"
    override val extractionSlightlyOverShort = "略过度"
    override val extractionOverShort = "过度"
    override val screenAwakeLabel = "屏幕常亮中"
    override val alertSoundLabel = "提示音"
    override val alertVoiceLabel = "语音"
    override val alertHapticLabel = "震动"
    override val pourScheduleTitle = "手冲分段注水计划"
    override val pourScheduleSubtitle = "自定义每段注水时间与目标水量（按总水量自动等比缩放）"
    override val editScheduleCta = "编辑"
    override val stepTimeSecLabel = "秒"
    override val stepTargetGramsLabel = "目标(g)"
    override val stepNoteLabel = "备注"
    override val addPourStepCta = "添加分段"
    override val saveScheduleCta = "保存计划"
    override val resetScheduleCta = "恢复默认"
    override val scheduleSavedMsg = "注水计划已保存"
    override val nextStagePrefix = "下一段"
    override val countdownInPrefix = "还有"
    override val bloomEndsInPrefix = "预浸泡剩余"
    override val saveNextBrewReminderLabel = "将此建议设为该豆子下次冲煮提醒"
    override val lastDiagnosisPrefix = "上次诊断"
    override val applyTipCta = "一键应用"
    override val tipAppliedMsg = "已应用下次冲煮建议"
    override val overallScorePrefix = "综合"
    override val quickTagHot = "热饮"
    override val quickTagWarm = "温凉"
    override val quickTagCool = "冷饮"
    override val locationLabel = "地点"
    override val locationHome = "在家"
    override val locationCoffeeShop = "咖啡馆"
    override val locationMeticulous = "Meticulous"
    override val coffeeShopNameLabel = "咖啡馆 / 地点"
    override val coffeeShopNamePlaceholder = "如：Substance Café, 巴黎"
    override val filterMethodLabel = "方式"
    override val filterBeansLabel = "豆子"
    override val filterLocationLabel = "地点"
    override val speakSearchContentDesc = "语音搜索"
    override val shelfTabLabel = "豆架"
    override val catalogTabLabel = "目录"
    override val remainingWeightLabel = "剩余克重 (g)"
    override val bagWeightLabel = "整袋克重 (g)"
    override val leftSuffix = "剩余"
    override val addToShelfCta = "加入豆架"
    override val onShelfBadge = "在豆架"
    override val removeFromShelfCta = "移出豆架"
    override val manageShelfCta = "管理豆架"
    override val emptyShelfTitle = "豆架暂无咖啡豆"
    override val emptyShelfBody = "添加您手头的豆子或从目录加入，即可追踪剩余克重。"
    override val browseCatalogCta = "浏览目录"
    override val meticulousAutoStart = "自动开始"
    override val meticulousReadyForBrew = "准备就绪"
    override val meticulousHeatingPrefix = "加热中"
    override val meticulousReadyCheck = "已就绪 ✓"
    override val meticulousBrewAction = "萃取"
    override val meticulousAutoBrew = "自动萃取"
    override val meticulousAutoBrewArmed = "自动萃取已开"
    override val meticulousAutoBrewPopupTitle = "自动萃取已就绪"
    override val meticulousAutoBrewPopupBody = "Meticulous 预热就绪后将自动开始萃取，请确保手柄与咖啡杯已放置到位。"
    override val meticulousStartAction = "开始"
    override val sinceBrewPrefix = "萃取后"
    override val meticulousStopAction = "停止"
    override val meticulousOffline = "离线"
    override val meticulousSetIpHint = "请在设备与设置中填写 IP"
    override val meticulousStandbyTapToWake = "待机中 · 点击唤醒"
    override val subTabBeans = "咖啡豆"
    override val subTabGearAndSetup = "设备与设置"
    override val themeLabel = "外观"
    override val darkThemeLabel = "深色"
    override val lightThemeLabel = "浅色"
    override val markEmptyCta = "已喝完"
    override val brewOptionsHeader = "冲煮选项"
    override val brewReminderTitle = "冲煮提醒"
    override val meticulousLogsTab = "萃取记录"
    override val meticulousProfilesTab = "配置文件"
    override val meticulousBrowseCommunityCta = "浏览 metprofiles.link"
    override val meticulousCommunitySubtitle = "一键浏览并导入社区配置文件"
    override val meticulousImportByLinkHint = "粘贴 metprofiles.link 链接或 ID"
    override val meticulousImportProfileCta = "导入此配置"
    override val meticulousSaveToMachineLabel = "同时保存到 Meticulous 机器"
    override val meticulousSyncMachineCta = "同步机器配置"
    override val meticulousImportProfileJsonCta = "导入配置 .json"
    override val meticulousImportShotJsonCta = "导入 .shot.json"
    override val meticulousPushToMachineCta = "发送到机器"
    override val profileTempLabel = "水温 (°C)"
    override val profileYieldCalcTitle = "液重与粉液比计算器"
    override val profileTargetWeightLabel = "目标液重 (g)"
    override val profileVariablesTitle = "配置变量"
    override val profileStagesTitle = "萃取阶段"
    override val profileStageTempDeltaLabel = "温度偏移 (°C)"
    override val profileExitTriggersLabel = "退出条件"
    override val profileLimitsLabel = "限制"
}

fun stringsForLanguage(language: AppLanguage): AppStrings = when (language) {
    AppLanguage.ENGLISH -> EnglishStrings
    AppLanguage.FRENCH -> FrenchStrings
    AppLanguage.CHINESE -> ChineseStrings
}

val LocalStrings = staticCompositionLocalOf<AppStrings> { EnglishStrings }

package com.brewledger.app.backup

import com.brewledger.app.alerts.AlertPreferences
import com.brewledger.app.alerts.AlertSettings
import com.brewledger.app.data.BeanStorageState
import com.brewledger.app.data.BrewEntryEntity
import com.brewledger.app.data.BrewLocationType
import com.brewledger.app.data.BrewMode
import com.brewledger.app.data.BrewModePreferences
import com.brewledger.app.data.CoffeeBeanEntity
import com.brewledger.app.data.DrinkType
import com.brewledger.app.data.EquipmentProfileEntity
import com.brewledger.app.data.ExtractionLevel
import com.brewledger.app.data.MilkType
import com.brewledger.app.data.NextDialInPreferences
import com.brewledger.app.data.NextDialInTip
import com.brewledger.app.data.PourSchedulePreferences
import com.brewledger.app.data.PressureProfile
import com.brewledger.app.data.RoastLevel
import com.brewledger.app.data.SavedPourStep
import com.brewledger.app.data.ShotProfileEntity
import com.brewledger.app.data.ShotStyle
import com.brewledger.app.data.ShotTelemetryEntity
import com.brewledger.app.meticulous.MeticulousConfigState
import com.brewledger.app.meticulous.MeticulousConfigStore
import com.brewledger.app.ui.i18n.AppLanguage
import com.brewledger.app.ui.i18n.LanguagePreferences
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class AppBackupSnapshot(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val appName: String = "Cadence",
    val appVersion: String = "",
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val beans: List<BeanBackupDto> = emptyList(),
    val brews: List<BrewBackupDto> = emptyList(),
    val telemetry: List<TelemetryBackupDto> = emptyList(),
    val equipment: List<EquipmentBackupDto> = emptyList(),
    val shotProfiles: List<ShotProfileBackupDto> = emptyList(),
    val preferences: PreferencesBackupDto? = null
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
data class BeanBackupDto(
    val syncUuid: String,
    val name: String,
    val roaster: String = "",
    val origin: String = "",
    val altitude: String = "",
    val roastLevel: String = RoastLevel.MEDIUM.name,
    val roastDateEpochMillis: Long? = null,
    val storageState: String = BeanStorageState.PEAK_OPEN.name,
    val frozenDateEpochMillis: Long? = null,
    val variety: String = "",
    val process: String = "",
    val tastingNotes: String = "",
    val comments: String = "",
    val isSubstanceCatalog: Boolean = false,
    val isOnShelf: Boolean = true,
    val remainingGrams: Double? = null,
    val bagWeightGrams: Double? = null,
    val catalogSource: String = "",
    val isArchived: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

@Serializable
data class BrewBackupDto(
    val syncUuid: String,
    val beanSyncUuid: String? = null,
    val coffeeNameSnapshot: String,
    val roasterSnapshot: String = "",
    val brewMethod: String = BrewMode.ESPRESSO.name,
    val shotStyle: String = ShotStyle.SUBSTANCE_BLOOMING.name,
    val pressureProfile: String = PressureProfile.BLOOMING.name,
    val drinkType: String = DrinkType.ESPRESSO.name,
    val milkType: String = MilkType.NONE.name,
    val pourCount: Int = 0,
    val dripper: String = "",
    val filterPaper: String = "",
    val grindSize: String = "",
    val doseGrams: Double = 18.0,
    val yieldGrams: Double = 36.0,
    val preInfusionSeconds: Double = 0.0,
    val timeSeconds: Double = 28.0,
    val temperatureCelsius: Double = 93.0,
    val paperFilter: Boolean = false,
    val puckScreen: Boolean = false,
    val frozenDose: Boolean = false,
    val puckPrepTags: String = "",
    val extractionLevel: String = ExtractionLevel.BALANCED.name,
    val sweetness: Int = 0,
    val clarity: Int = 0,
    val acidity: Int = 0,
    val body: Int = 0,
    val isFavorite: Boolean = false,
    val isDialedIn: Boolean = false,
    val dryAromaNotes: String = "",
    val tastingNotes: String = "",
    val cooledNotes: String = "",
    val tdsPercent: Double? = null,
    val extractionYieldPercent: Double? = null,
    val machineSnapshot: String = "",
    val grinderSnapshot: String = "",
    val basketSnapshot: String = "",
    val waterSnapshot: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val meticulousShotId: String? = null,
    val hasShotGraph: Boolean = false,
    val locationType: String = BrewLocationType.HOME.name,
    val locationName: String = ""
)

@Serializable
data class TelemetryBackupDto(
    val brewSyncUuid: String,
    val meticulousShotId: String? = null,
    val profileName: String = "",
    val profileAuthor: String = "",
    val profileTemperatureC: Double? = null,
    val profileFinalWeightG: Double? = null,
    val profileJson: String? = null,
    val samplesJson: String = "[]",
    val peakPressureBar: Double? = null,
    val peakFlowMlPerSec: Double? = null,
    val avgTemperatureC: Double? = null
)

@Serializable
data class EquipmentBackupDto(
    val name: String = "Home Bar",
    val machine: String = "",
    val grinder: String = "",
    val basket: String = "",
    val waterProfile: String = "",
    val waterTdsPpm: Int? = null,
    val otherAccessories: String = "",
    val isDefault: Boolean = true
)

@Serializable
data class ShotProfileBackupDto(
    val profileKey: String,
    val name: String,
    val description: String = "",
    val defaultRatio: Double = 2.0,
    val defaultPreInfusionSec: Double = 4.0,
    val targetMinSec: Double = 24.0,
    val targetMaxSec: Double = 34.0,
    val defaultPressure: String = PressureProfile.BAR_9.name,
    val isBuiltIn: Boolean = false,
    val sortOrder: Int = 100,
    val meticulousProfileId: String? = null,
    val meticulousProfileJson: String? = null
)

@Serializable
data class NextDialInTipBackupDto(
    val beanSyncUuid: String,
    val brewMode: String,
    val diagnosisKey: String = "",
    val summaryText: String = "",
    val suggestedGrind: String? = null,
    val suggestedTempC: Double? = null,
    val suggestedBloomSec: Double? = null,
    val suggestedYieldGrams: Double? = null
)

@Serializable
data class PreferencesBackupDto(
    val languageCode: String = AppLanguage.ENGLISH.code,
    val lastBrewMode: String = BrewMode.ESPRESSO.name,
    val alertSoundEnabled: Boolean = true,
    val alertVoiceEnabled: Boolean = false,
    val alertHapticEnabled: Boolean = true,
    val customPourSchedule: List<SavedPourStep>? = null,
    val nextDialInTips: List<NextDialInTipBackupDto> = emptyList(),
    val meticulousConfig: MeticulousConfigState? = null
)

// ---- Entity <-> DTO Mappers ----

fun CoffeeBeanEntity.toBackupDto(): BeanBackupDto = BeanBackupDto(
    syncUuid = syncUuid,
    name = name,
    roaster = roaster,
    origin = origin,
    altitude = altitude,
    roastLevel = roastLevel,
    roastDateEpochMillis = roastDateEpochMillis,
    storageState = storageState,
    frozenDateEpochMillis = frozenDateEpochMillis,
    variety = variety,
    process = process,
    tastingNotes = tastingNotes,
    comments = comments,
    isSubstanceCatalog = isSubstanceCatalog,
    isOnShelf = isOnShelf,
    remainingGrams = remainingGrams,
    bagWeightGrams = bagWeightGrams,
    catalogSource = catalogSource,
    isArchived = isArchived,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun BeanBackupDto.toEntity(existingId: Long = 0L, nowMillis: Long = System.currentTimeMillis()): CoffeeBeanEntity =
    CoffeeBeanEntity(
        id = existingId,
        name = name,
        roaster = roaster,
        origin = origin,
        altitude = altitude,
        roastLevel = roastLevel,
        roastDateEpochMillis = roastDateEpochMillis,
        storageState = storageState,
        frozenDateEpochMillis = frozenDateEpochMillis,
        variety = variety,
        process = process,
        tastingNotes = tastingNotes,
        comments = comments,
        isSubstanceCatalog = isSubstanceCatalog,
        isOnShelf = isOnShelf,
        remainingGrams = remainingGrams,
        bagWeightGrams = bagWeightGrams,
        catalogSource = catalogSource,
        isArchived = isArchived,
        createdAt = if (createdAt > 0L) createdAt else nowMillis,
        syncUuid = syncUuid.ifBlank { UUID.randomUUID().toString() },
        updatedAt = if (updatedAt > 0L) updatedAt else nowMillis,
        isDeleted = false
    )

fun BrewEntryEntity.toBackupDto(beanSyncUuid: String?): BrewBackupDto = BrewBackupDto(
    syncUuid = syncUuid,
    beanSyncUuid = beanSyncUuid,
    coffeeNameSnapshot = coffeeNameSnapshot,
    roasterSnapshot = roasterSnapshot,
    brewMethod = brewMethod,
    shotStyle = shotStyle,
    pressureProfile = pressureProfile,
    drinkType = drinkType,
    milkType = milkType,
    pourCount = pourCount,
    dripper = dripper,
    filterPaper = filterPaper,
    grindSize = grindSize,
    doseGrams = doseGrams,
    yieldGrams = yieldGrams,
    preInfusionSeconds = preInfusionSeconds,
    timeSeconds = timeSeconds,
    temperatureCelsius = temperatureCelsius,
    paperFilter = paperFilter,
    puckScreen = puckScreen,
    frozenDose = frozenDose,
    puckPrepTags = puckPrepTags,
    extractionLevel = extractionLevel,
    sweetness = sweetness,
    clarity = clarity,
    acidity = acidity,
    body = body,
    isFavorite = isFavorite,
    isDialedIn = isDialedIn,
    dryAromaNotes = dryAromaNotes,
    tastingNotes = tastingNotes,
    cooledNotes = cooledNotes,
    tdsPercent = tdsPercent,
    extractionYieldPercent = extractionYieldPercent,
    machineSnapshot = machineSnapshot,
    grinderSnapshot = grinderSnapshot,
    basketSnapshot = basketSnapshot,
    waterSnapshot = waterSnapshot,
    createdAt = createdAt,
    updatedAt = updatedAt,
    meticulousShotId = meticulousShotId,
    hasShotGraph = hasShotGraph,
    locationType = locationType,
    locationName = locationName
)

fun BrewBackupDto.toEntity(
    existingId: Long = 0L,
    resolvedBeanId: Long?,
    nowMillis: Long = System.currentTimeMillis()
): BrewEntryEntity = BrewEntryEntity(
    id = existingId,
    coffeeBeanId = resolvedBeanId,
    coffeeNameSnapshot = coffeeNameSnapshot,
    roasterSnapshot = roasterSnapshot,
    brewMethod = brewMethod,
    shotStyle = shotStyle,
    pressureProfile = pressureProfile,
    drinkType = drinkType,
    milkType = milkType,
    pourCount = pourCount,
    dripper = dripper,
    filterPaper = filterPaper,
    grindSize = grindSize,
    doseGrams = doseGrams,
    yieldGrams = yieldGrams,
    preInfusionSeconds = preInfusionSeconds,
    timeSeconds = timeSeconds,
    temperatureCelsius = temperatureCelsius,
    paperFilter = paperFilter,
    puckScreen = puckScreen,
    frozenDose = frozenDose,
    puckPrepTags = puckPrepTags,
    extractionLevel = extractionLevel,
    sweetness = sweetness,
    clarity = clarity,
    acidity = acidity,
    body = body,
    isFavorite = isFavorite,
    isDialedIn = isDialedIn,
    dryAromaNotes = dryAromaNotes,
    tastingNotes = tastingNotes,
    cooledNotes = cooledNotes,
    tdsPercent = tdsPercent,
    extractionYieldPercent = extractionYieldPercent,
    machineSnapshot = machineSnapshot,
    grinderSnapshot = grinderSnapshot,
    basketSnapshot = basketSnapshot,
    waterSnapshot = waterSnapshot,
    createdAt = if (createdAt > 0L) createdAt else nowMillis,
    syncUuid = syncUuid.ifBlank { UUID.randomUUID().toString() },
    updatedAt = if (updatedAt > 0L) updatedAt else nowMillis,
    isDeleted = false,
    meticulousShotId = meticulousShotId,
    hasShotGraph = hasShotGraph,
    locationType = locationType,
    locationName = locationName
)

fun ShotTelemetryEntity.toBackupDto(brewSyncUuid: String): TelemetryBackupDto = TelemetryBackupDto(
    brewSyncUuid = brewSyncUuid,
    meticulousShotId = meticulousShotId,
    profileName = profileName,
    profileAuthor = profileAuthor,
    profileTemperatureC = profileTemperatureC,
    profileFinalWeightG = profileFinalWeightG,
    profileJson = profileJson,
    samplesJson = samplesJson,
    peakPressureBar = peakPressureBar,
    peakFlowMlPerSec = peakFlowMlPerSec,
    avgTemperatureC = avgTemperatureC
)

fun TelemetryBackupDto.toEntity(brewEntryId: Long): ShotTelemetryEntity = ShotTelemetryEntity(
    brewEntryId = brewEntryId,
    meticulousShotId = meticulousShotId,
    profileName = profileName,
    profileAuthor = profileAuthor,
    profileTemperatureC = profileTemperatureC,
    profileFinalWeightG = profileFinalWeightG,
    profileJson = profileJson,
    samplesJson = samplesJson,
    peakPressureBar = peakPressureBar,
    peakFlowMlPerSec = peakFlowMlPerSec,
    avgTemperatureC = avgTemperatureC
)

fun EquipmentProfileEntity.toBackupDto(): EquipmentBackupDto = EquipmentBackupDto(
    name = name,
    machine = machine,
    grinder = grinder,
    basket = basket,
    waterProfile = waterProfile,
    waterTdsPpm = waterTdsPpm,
    otherAccessories = otherAccessories,
    isDefault = isDefault
)

fun EquipmentBackupDto.toEntity(existingId: Long = 0L): EquipmentProfileEntity = EquipmentProfileEntity(
    id = existingId,
    name = name,
    machine = machine,
    grinder = grinder,
    basket = basket,
    waterProfile = waterProfile,
    waterTdsPpm = waterTdsPpm,
    otherAccessories = otherAccessories,
    isDefault = isDefault
)

fun ShotProfileEntity.toBackupDto(): ShotProfileBackupDto = ShotProfileBackupDto(
    profileKey = profileKey,
    name = name,
    description = description,
    defaultRatio = defaultRatio,
    defaultPreInfusionSec = defaultPreInfusionSec,
    targetMinSec = targetMinSec,
    targetMaxSec = targetMaxSec,
    defaultPressure = defaultPressure,
    isBuiltIn = isBuiltIn,
    sortOrder = sortOrder,
    meticulousProfileId = meticulousProfileId,
    meticulousProfileJson = meticulousProfileJson
)

fun ShotProfileBackupDto.toEntity(existingId: Long = 0L): ShotProfileEntity = ShotProfileEntity(
    id = existingId,
    profileKey = profileKey,
    name = name,
    description = description,
    defaultRatio = defaultRatio,
    defaultPreInfusionSec = defaultPreInfusionSec,
    targetMinSec = targetMinSec,
    targetMaxSec = targetMaxSec,
    defaultPressure = defaultPressure,
    isBuiltIn = isBuiltIn,
    sortOrder = sortOrder,
    meticulousProfileId = meticulousProfileId,
    meticulousProfileJson = meticulousProfileJson
)

/**
 * Abstraction for exporting/restoring all SharedPreferences-backed user settings
 * (language, alerts, custom pour schedule, next dial-in tips, brew mode, Meticulous config).
 */
interface AppPreferencesBackupAdapter {
    fun exportPreferences(beanSyncUuidById: Map<Long, String>): PreferencesBackupDto
    fun restorePreferences(
        dto: PreferencesBackupDto,
        beanIdBySyncUuid: Map<String, Long>,
        replaceExisting: Boolean
    )
}

class AndroidAppPreferencesBackupAdapter(
    private val languagePreferences: LanguagePreferences,
    private val alertPreferences: AlertPreferences,
    private val pourSchedulePreferences: PourSchedulePreferences,
    private val nextDialInPreferences: NextDialInPreferences,
    private val brewModePreferences: BrewModePreferences,
    private val meticulousPreferences: MeticulousConfigStore
) : AppPreferencesBackupAdapter {

    override fun exportPreferences(beanSyncUuidById: Map<Long, String>): PreferencesBackupDto {
        val alerts = alertPreferences.load()
        val tips = nextDialInPreferences.getAllTips().mapNotNull { tip ->
            val uuid = beanSyncUuidById[tip.beanId] ?: return@mapNotNull null
            NextDialInTipBackupDto(
                beanSyncUuid = uuid,
                brewMode = tip.brewMode,
                diagnosisKey = tip.diagnosisKey,
                summaryText = tip.summaryText,
                suggestedGrind = tip.suggestedGrind,
                suggestedTempC = tip.suggestedTempC,
                suggestedBloomSec = tip.suggestedBloomSec,
                suggestedYieldGrams = tip.suggestedYieldGrams
            )
        }
        return PreferencesBackupDto(
            languageCode = languagePreferences.load().code,
            lastBrewMode = brewModePreferences.load().name,
            alertSoundEnabled = alerts.soundEnabled,
            alertVoiceEnabled = alerts.voiceEnabled,
            alertHapticEnabled = alerts.hapticEnabled,
            customPourSchedule = pourSchedulePreferences.loadCustomSchedule(),
            nextDialInTips = tips,
            meticulousConfig = meticulousPreferences.state.value
        )
    }

    override fun restorePreferences(
        dto: PreferencesBackupDto,
        beanIdBySyncUuid: Map<String, Long>,
        replaceExisting: Boolean
    ) {
        AppLanguage.fromCode(dto.languageCode)?.let { languagePreferences.save(it) }
        brewModePreferences.save(BrewMode.fromNameOrDefault(dto.lastBrewMode))
        alertPreferences.save(
            AlertSettings(
                soundEnabled = dto.alertSoundEnabled,
                voiceEnabled = dto.alertVoiceEnabled,
                hapticEnabled = dto.alertHapticEnabled
            )
        )
        if (!dto.customPourSchedule.isNullOrEmpty()) {
            pourSchedulePreferences.saveCustomSchedule(dto.customPourSchedule)
        } else if (replaceExisting) {
            pourSchedulePreferences.clearCustomSchedule()
        }
        if (replaceExisting) {
            nextDialInPreferences.clearAllTips()
        }
        dto.nextDialInTips.forEach { tipDto ->
            val beanId = beanIdBySyncUuid[tipDto.beanSyncUuid] ?: return@forEach
            nextDialInPreferences.saveTip(
                NextDialInTip(
                    beanId = beanId,
                    brewMode = tipDto.brewMode,
                    diagnosisKey = tipDto.diagnosisKey,
                    summaryText = tipDto.summaryText,
                    suggestedGrind = tipDto.suggestedGrind,
                    suggestedTempC = tipDto.suggestedTempC,
                    suggestedBloomSec = tipDto.suggestedBloomSec,
                    suggestedYieldGrams = tipDto.suggestedYieldGrams
                )
            )
        }
        dto.meticulousConfig?.let { restoredMeticulous ->
            meticulousPreferences.update { restoredMeticulous }
        }
    }
}

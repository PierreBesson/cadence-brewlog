package com.brewledger.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "coffee_beans",
    indices = [Index(value = ["syncUuid"], unique = true)]
)
data class CoffeeBeanEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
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
    val createdAt: Long = System.currentTimeMillis(),
    val syncUuid: String = UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastSyncedAt: Long? = null,
    val lastSyncedHash: String? = null,
    val isDeleted: Boolean = false
)

@Entity(tableName = "equipment_profiles")
data class EquipmentProfileEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String = "Home Bar",
    val machine: String = "Meticulous",
    val grinder: String = "",
    val basket: String = "",
    val waterProfile: String = "",
    val waterTdsPpm: Int? = null,
    val filterDripper: String = "Hario V60",
    val filterGrinder: String = "",
    val filterWaterProfile: String = "",
    val filterWaterTdsPpm: Int? = null,
    val otherAccessories: String = "",
    val isDefault: Boolean = true
)

@Entity(tableName = "shot_profiles")
data class ShotProfileEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val profileKey: String = "CUSTOM_${UUID.randomUUID()}",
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
) {
    val ringScaleMaxSec: Double
        get() = (targetMaxSec + 6.0).coerceAtLeast(30.0)
}

@Entity(
    tableName = "brew_entries",
    foreignKeys = [
        ForeignKey(
            entity = CoffeeBeanEntity::class,
            parentColumns = ["id"],
            childColumns = ["coffeeBeanId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["coffeeBeanId"]),
        Index(value = ["createdAt"]),
        Index(value = ["syncUuid"], unique = true),
        Index(value = ["meticulousShotId"])
    ]
)
data class BrewEntryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val coffeeBeanId: Long? = null,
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
    val grindSize: String,
    val doseGrams: Double,
    val yieldGrams: Double,
    val preInfusionSeconds: Double = 0.0,
    val timeSeconds: Double,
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
    val createdAt: Long = System.currentTimeMillis(),
    val syncUuid: String = UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastSyncedAt: Long? = null,
    val lastSyncedHash: String? = null,
    val isDeleted: Boolean = false,
    val meticulousShotId: String? = null,
    val hasShotGraph: Boolean = false,
    val locationType: String = BrewLocationType.HOME.name,
    val locationName: String = ""
)

@Entity(
    tableName = "shot_telemetry",
    foreignKeys = [
        ForeignKey(
            entity = BrewEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["brewEntryId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ShotTelemetryEntity(
    @PrimaryKey
    val brewEntryId: Long,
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

package com.brewledger.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class BrewRepository(
    private val beanDao: CoffeeBeanDao,
    private val equipmentDao: EquipmentDao,
    private val brewDao: BrewEntryDao,
    private val shotProfileDao: ShotProfileDao,
    private val shotTelemetryDao: ShotTelemetryDao? = null,
    private val substanceCatalogProvider: () -> List<CoffeeBeanEntity> = { emptyList() },
    private val onDataMutated: () -> Unit = {}
) {
    val activeBeans: Flow<List<CoffeeBeanEntity>> = beanDao.observeActiveBeans()
    val allBeans: Flow<List<CoffeeBeanEntity>> = beanDao.observeAllBeans()
    val defaultEquipment: Flow<EquipmentProfileEntity?> = equipmentDao.observeDefaultEquipment()
    val allBrews: Flow<List<BrewEntryEntity>> = brewDao.observeAllBrews()
    val shotProfiles: Flow<List<ShotProfileEntity>> = shotProfileDao.observeAllProfiles()
    val pendingSyncCount: Flow<Int> = combine(
        brewDao.observePendingBrewSyncCount(),
        beanDao.observePendingBeanSyncCount()
    ) { brews, beans -> brews + beans }

    suspend fun saveShotProfile(profile: ShotProfileEntity): Long {
        val id = if (profile.id == 0L) {
            shotProfileDao.insert(profile)
        } else {
            shotProfileDao.update(profile)
            profile.id
        }
        onDataMutated()
        return id
    }

    suspend fun upsertMeticulousProfile(profile: ShotProfileEntity): ShotProfileEntity {
        val existing = profile.meticulousProfileId
            ?.takeIf { it.isNotBlank() }
            ?.let { shotProfileDao.getByMeticulousProfileId(it) }
            ?: shotProfileDao.getByName(profile.name)
        val result = if (existing != null) {
            val merged = existing.copy(
                name = profile.name,
                description = profile.description.ifBlank { existing.description },
                defaultRatio = profile.defaultRatio,
                defaultPreInfusionSec = profile.defaultPreInfusionSec,
                targetMinSec = profile.targetMinSec,
                targetMaxSec = profile.targetMaxSec,
                defaultPressure = profile.defaultPressure,
                meticulousProfileId = profile.meticulousProfileId ?: existing.meticulousProfileId,
                meticulousProfileJson = profile.meticulousProfileJson ?: existing.meticulousProfileJson
            )
            shotProfileDao.update(merged)
            merged
        } else {
            val id = shotProfileDao.insert(profile)
            profile.copy(id = id)
        }
        onDataMutated()
        return result
    }

    suspend fun deleteShotProfile(profile: ShotProfileEntity) {
        shotProfileDao.delete(profile)
        onDataMutated()
    }

    suspend fun reorderShotProfiles(orderedIds: List<Long>) {
        orderedIds.forEachIndexed { index, id ->
            shotProfileDao.updateSortOrder(id, index)
        }
        onDataMutated()
    }

    suspend fun saveBean(bean: CoffeeBeanEntity): Long {
        val now = System.currentTimeMillis()
        val id = if (bean.id == 0L) {
            beanDao.insert(bean.copy(updatedAt = now, isDeleted = false))
        } else {
            beanDao.update(bean.copy(updatedAt = now, isDeleted = false))
            bean.id
        }
        onDataMutated()
        return id
    }

    suspend fun deleteBean(bean: CoffeeBeanEntity) {
        if (bean.lastSyncedAt != null) {
            beanDao.softDelete(bean.id, System.currentTimeMillis())
        } else {
            beanDao.delete(bean)
        }
        onDataMutated()
    }

    suspend fun saveEquipment(profile: EquipmentProfileEntity): Long {
        val id = if (profile.id == 0L) {
            equipmentDao.insert(profile)
        } else {
            equipmentDao.update(profile)
            profile.id
        }
        onDataMutated()
        return id
    }

    suspend fun logBrew(entry: BrewEntryEntity): Long {
        val now = System.currentTimeMillis()
        val id = brewDao.insert(entry.copy(updatedAt = now, isDeleted = false))
        onDataMutated()
        return id
    }

    suspend fun logBrewWithTelemetry(
        entry: BrewEntryEntity,
        telemetry: ShotTelemetryEntity?
    ): Long {
        val now = System.currentTimeMillis()
        val hasGraph = telemetry != null && telemetry.samplesJson.length > 2
        val id = brewDao.insert(
            entry.copy(
                updatedAt = now,
                isDeleted = false,
                hasShotGraph = hasGraph,
                meticulousShotId = entry.meticulousShotId ?: telemetry?.meticulousShotId
            )
        )
        if (telemetry != null) {
            shotTelemetryDao?.upsert(telemetry.copy(brewEntryId = id))
        }
        onDataMutated()
        return id
    }

    fun observeTelemetryForBrew(brewId: Long): Flow<ShotTelemetryEntity?> {
        return shotTelemetryDao?.observeByBrewId(brewId) ?: kotlinx.coroutines.flow.flowOf(null)
    }

    suspend fun getImportedMeticulousShotIds(): Set<String> {
        return brewDao.getAllMeticulousShotIds().toSet()
    }

    suspend fun hasMeticulousShot(shotId: String): Boolean {
        return brewDao.getByMeticulousShotId(shotId) != null
    }

    suspend fun updateBrew(entry: BrewEntryEntity) {
        brewDao.update(entry.copy(updatedAt = System.currentTimeMillis()))
        onDataMutated()
    }

    suspend fun deleteBrew(entry: BrewEntryEntity) {
        if (entry.lastSyncedAt != null) {
            brewDao.softDelete(entry.id, System.currentTimeMillis())
        } else {
            brewDao.delete(entry)
        }
        onDataMutated()
    }

    suspend fun toggleFavorite(id: Long, favorite: Boolean) {
        brewDao.setFavorite(id, favorite, System.currentTimeMillis())
        onDataMutated()
    }

    suspend fun toggleDialedIn(id: Long, dialedIn: Boolean) {
        brewDao.setDialedIn(id, dialedIn, System.currentTimeMillis())
        onDataMutated()
    }

    suspend fun getLatestBrewForBean(beanId: Long): BrewEntryEntity? =
        brewDao.getLatestBrewForBean(beanId)

    suspend fun getDialedInBrewForBean(beanId: Long): BrewEntryEntity? =
        brewDao.getDialedInBrewForBean(beanId)

    suspend fun resetAllSyncMetadata() {
        brewDao.resetSyncMetadata()
        beanDao.resetSyncMetadata()
    }

    suspend fun seedInitialDataIfEmpty() {
        if (shotProfileDao.countProfiles() == 0) {
            ShotStyle.entries.forEachIndexed { idx, style ->
                shotProfileDao.insert(
                    ShotProfileEntity(
                        profileKey = style.name,
                        name = style.label,
                        description = style.description,
                        defaultRatio = style.defaultRatio,
                        defaultPreInfusionSec = style.defaultPreInfusionSec,
                        targetMinSec = style.targetMinSec,
                        targetMaxSec = style.targetMaxSec,
                        defaultPressure = style.defaultPressure.name,
                        isBuiltIn = true,
                        sortOrder = idx
                    )
                )
            }
        }

        if (equipmentDao.countEquipment() == 0) {
            equipmentDao.insert(
                EquipmentProfileEntity(
                    name = "Home Espresso Bar",
                    machine = "Meticulous",
                    grinder = "Niche Zero",
                    basket = "18g IMS Precision",
                    waterProfile = "Soft Remineralized (Low KH)",
                    waterTdsPpm = 45,
                    filterDripper = "Hario V60",
                    filterGrinder = "",
                    filterWaterProfile = "Soft Remineralized (Low KH)",
                    filterWaterTdsPpm = 45,
                    otherAccessories = "WDT tool, 58.5mm tamper, bottom paper filters",
                    isDefault = true
                )
            )
        }

        if (beanDao.countBeans() > 0) return

        substanceCatalogProvider().forEach { coffee ->
            beanDao.insert(coffee)
        }
    }
}

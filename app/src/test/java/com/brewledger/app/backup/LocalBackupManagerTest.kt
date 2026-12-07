package com.brewledger.app.backup

import com.brewledger.app.data.BeanStorageState
import com.brewledger.app.data.BrewEntryDao
import com.brewledger.app.data.BrewEntryEntity
import com.brewledger.app.data.BrewLocationType
import com.brewledger.app.data.BrewMode
import com.brewledger.app.data.CoffeeBeanDao
import com.brewledger.app.data.CoffeeBeanEntity
import com.brewledger.app.data.EquipmentDao
import com.brewledger.app.data.EquipmentProfileEntity
import com.brewledger.app.data.RoastLevel
import com.brewledger.app.data.SavedPourStep
import com.brewledger.app.data.ShotProfileDao
import com.brewledger.app.data.ShotProfileEntity
import com.brewledger.app.data.ShotTelemetryDao
import com.brewledger.app.data.ShotTelemetryEntity
import com.brewledger.app.meticulous.MeticulousConfigState
import com.brewledger.app.sync.GoogleSheetsApiClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class LocalBackupManagerTest {

    private val utc = ZoneId.of("UTC")

    @Test
    fun jsonBackupAndRestore_roundTrips100PercentOfAppData() = runTest {
        val beanDaoSrc = FakeBeanDao()
        val brewDaoSrc = FakeBrewDao()
        val equipDaoSrc = FakeEquipDao()
        val profileDaoSrc = FakeProfileDao()
        val telemetryDaoSrc = FakeTelemetryDao()
        val prefsSrc = FakePrefsAdapter(
            PreferencesBackupDto(
                languageCode = "fr",
                lastBrewMode = BrewMode.FILTER.name,
                alertSoundEnabled = true,
                alertVoiceEnabled = true,
                alertHapticEnabled = false,
                customPourSchedule = listOf(
                    SavedPourStep(0, 35, "Bloom"),
                    SavedPourStep(35, 200, "Final")
                ),
                nextDialInTips = listOf(
                    NextDialInTipBackupDto(
                        beanSyncUuid = "bean-1",
                        brewMode = BrewMode.ESPRESSO.name,
                        diagnosisKey = "SOUR_FAST",
                        summaryText = "Try +1°C next time",
                        suggestedTempC = 92.0
                    )
                ),
                meticulousConfig = MeticulousConfigState(
                    isEnabled = true,
                    baseUrl = "http://meticulous.local:8080",
                    machineName = "Meticulous Bar"
                )
            )
        )

        val beanId = beanDaoSrc.insert(
            CoffeeBeanEntity(
                name = "Ethiopia Bedaye",
                roaster = "Substance Café",
                origin = "Guji",
                roastLevel = RoastLevel.ULTRA_LIGHT.name,
                storageState = BeanStorageState.FROZEN.name,
                isSubstanceCatalog = true,
                isOnShelf = true,
                remainingGrams = 125.0,
                bagWeightGrams = 200.0,
                catalogSource = "Substance Café",
                tastingNotes = "Bergamote, pêche blanche",
                syncUuid = "bean-1"
            )
        )
        val brewId = brewDaoSrc.insert(
            BrewEntryEntity(
                coffeeBeanId = beanId,
                coffeeNameSnapshot = "Ethiopia Bedaye",
                roasterSnapshot = "Substance Café",
                brewMethod = BrewMode.ESPRESSO.name,
                shotStyle = "CUSTOM_TURBO",
                grindSize = "16.5",
                doseGrams = 20.0,
                yieldGrams = 54.0,
                timeSeconds = 27.5,
                paperFilter = true,
                puckScreen = true,
                tastingNotes = "Très sucré, \"jasmin\", finale nette",
                locationType = BrewLocationType.COFFEE_SHOP.name,
                locationName = "Substance Café",
                meticulousShotId = "shot-99",
                hasShotGraph = true,
                createdAt = 1_760_000_045_500L,
                syncUuid = "brew-1"
            )
        )
        telemetryDaoSrc.upsert(
            ShotTelemetryEntity(
                brewEntryId = brewId,
                meticulousShotId = "shot-99",
                profileName = "Blooming Espresso",
                samplesJson = """[{"t":0,"p":2.0},{"t":15,"p":8.5}]""",
                peakPressureBar = 8.5
            )
        )
        equipDaoSrc.insert(
            EquipmentProfileEntity(
                name = "Home Bar",
                machine = "Meticulous",
                grinder = "Lagom 01",
                waterTdsPpm = 50
            )
        )
        profileDaoSrc.insert(
            ShotProfileEntity(
                profileKey = "CUSTOM_TURBO",
                name = "Turbo 6-Bar",
                defaultRatio = 3.0,
                sortOrder = 0,
                meticulousProfileId = "mp-1"
            )
        )

        val srcManager = LocalBackupManager(
            beanDao = beanDaoSrc,
            brewDao = brewDaoSrc,
            equipmentDao = equipDaoSrc,
            shotProfileDao = profileDaoSrc,
            shotTelemetryDao = telemetryDaoSrc,
            preferencesAdapter = prefsSrc,
            clockMillis = { 999_000L }
        )

        val exportedJson = srcManager.exportJson(appVersion = "1.23.0")
        assertTrue(exportedJson.contains("Ethiopia Bedaye"))
        assertTrue(exportedJson.contains("CUSTOM_TURBO"))
        assertTrue(exportedJson.contains("Blooming Espresso"))

        // Restore onto a completely fresh database
        val beanDaoDst = FakeBeanDao()
        val brewDaoDst = FakeBrewDao()
        val equipDaoDst = FakeEquipDao()
        val profileDaoDst = FakeProfileDao()
        val telemetryDaoDst = FakeTelemetryDao()
        val prefsDst = FakePrefsAdapter(PreferencesBackupDto())

        val dstManager = LocalBackupManager(
            beanDao = beanDaoDst,
            brewDao = brewDaoDst,
            equipmentDao = equipDaoDst,
            shotProfileDao = profileDaoDst,
            shotTelemetryDao = telemetryDaoDst,
            preferencesAdapter = prefsDst,
            clockMillis = { 1_000_000L }
        )

        val parsed = dstManager.parseJsonBackup(exportedJson).getOrThrow()
        val stats = dstManager.restoreJsonBackup(parsed, replaceExisting = true)

        assertEquals(1, stats.beansRestored)
        assertEquals(1, stats.brewsRestored)
        assertEquals(1, stats.telemetryRestored)
        assertEquals(1, stats.equipmentRestored)
        assertEquals(1, stats.profilesRestored)
        assertTrue(stats.preferencesRestored)

        val restoredBean = beanDaoDst.getAllBeansIncludingDeleted().single()
        assertEquals("bean-1", restoredBean.syncUuid)
        assertEquals(125.0, restoredBean.remainingGrams!!, 0.01)
        assertEquals(200.0, restoredBean.bagWeightGrams!!, 0.01)
        assertTrue(restoredBean.isOnShelf)

        val restoredBrew = brewDaoDst.getAllBrewsIncludingDeleted().single()
        assertEquals(restoredBean.id, restoredBrew.coffeeBeanId)
        assertEquals("CUSTOM_TURBO", restoredBrew.shotStyle)
        assertEquals("Substance Café", restoredBrew.locationName)
        assertEquals("shot-99", restoredBrew.meticulousShotId)
        assertTrue(restoredBrew.paperFilter)
        assertTrue(restoredBrew.puckScreen)

        val restoredTelemetry = telemetryDaoDst.getByBrewId(restoredBrew.id)
        assertNotNull(restoredTelemetry)
        assertEquals(8.5, restoredTelemetry!!.peakPressureBar!!, 0.01)

        assertEquals("fr", prefsDst.current.languageCode)
        assertEquals("http://meticulous.local:8080", prefsDst.current.meticulousConfig?.baseUrl)
        assertEquals(1, prefsDst.restoredTipsByBeanId[restoredBean.id]?.size)
    }

    @Test
    fun csvExportAndImport_handlesUtf8BomQuotesCommasNewlinesAndBeansCsv() = runTest {
        val beanDao = FakeBeanDao()
        val brewDao = FakeBrewDao()
        val manager = LocalBackupManager(
            beanDao = beanDao,
            brewDao = brewDao,
            equipmentDao = FakeEquipDao(),
            shotProfileDao = FakeProfileDao(),
            shotTelemetryDao = FakeTelemetryDao(),
            clockMillis = { 1_760_054_400_000L }
        )

        val beanId = beanDao.insert(
            CoffeeBeanEntity(
                name = "Colombia Pink Bourbon",
                roaster = "Substance Café",
                isOnShelf = true,
                remainingGrams = 180.0,
                bagWeightGrams = 250.0,
                syncUuid = "bean-csv-1"
            )
        )
        brewDao.insert(
            BrewEntryEntity(
                coffeeBeanId = beanId,
                coffeeNameSnapshot = "Colombia Pink Bourbon",
                roasterSnapshot = "Substance Café",
                grindSize = "17.5",
                doseGrams = 18.0,
                yieldGrams = 45.0,
                timeSeconds = 28.0,
                tastingNotes = "Fraise, \"fleur d'oranger\"\nFinale douce",
                locationType = BrewLocationType.COFFEE_SHOP.name,
                locationName = "Café Belleville",
                createdAt = 1_760_000_040_000L,
                syncUuid = "brew-csv-1"
            )
        )

        val brewsCsv = manager.exportBrewsCsv(utc)
        assertTrue(brewsCsv.startsWith("\uFEFF"))
        assertTrue(brewsCsv.contains("Colombia Pink Bourbon"))
        assertTrue(brewsCsv.contains("\"Fraise, \"\"fleur d'oranger\"\"\nFinale douce\""))
        assertTrue(brewsCsv.contains("2.50")) // computed ratio 45/18

        val beansCsv = manager.exportBeansCsv(utc)
        assertTrue(beansCsv.startsWith("\uFEFF"))
        assertTrue(beansCsv.contains("Colombia Pink Bourbon"))
        assertTrue(beansCsv.contains("180"))
        assertTrue(beansCsv.contains("250"))

        // Import Brews CSV into a fresh DB
        val brewDaoDst = FakeBrewDao()
        val dstManager = LocalBackupManager(
            beanDao = beanDao,
            brewDao = brewDaoDst,
            equipmentDao = FakeEquipDao(),
            shotProfileDao = FakeProfileDao(),
            shotTelemetryDao = FakeTelemetryDao()
        )
        val importRes = dstManager.importBrewsCsv(brewsCsv, utc).getOrThrow()
        assertEquals(1, importRes.brewsImported)
        assertEquals(0, importRes.brewsUpdated)

        val imported = brewDaoDst.getAllBrewsIncludingDeleted().single()
        assertEquals("brew-csv-1", imported.syncUuid)
        assertEquals(beanId, imported.coffeeBeanId)
        assertEquals("Fraise, \"fleur d'oranger\"\nFinale douce", imported.tastingNotes)
        assertEquals("Café Belleville", imported.locationName)
    }

    @Test
    fun extractSpreadsheetIdFromInput_parsesFullUrlAndRawId() {
        assertEquals(
            "1BxiMVs0XRA5nFMdKvBdBZjgmUUqptlbs74OgvE2upms",
            GoogleSheetsApiClient.extractSpreadsheetIdFromInput(
                "https://docs.google.com/spreadsheets/d/1BxiMVs0XRA5nFMdKvBdBZjgmUUqptlbs74OgvE2upms/edit#gid=0"
            )
        )
        assertEquals(
            "1BxiMVs0XRA5nFMdKvBdBZjgmUUqptlbs74OgvE2upms",
            GoogleSheetsApiClient.extractSpreadsheetIdFromInput("1BxiMVs0XRA5nFMdKvBdBZjgmUUqptlbs74OgvE2upms")
        )
        assertNull(GoogleSheetsApiClient.extractSpreadsheetIdFromInput("not a valid id"))
        assertNull(GoogleSheetsApiClient.extractSpreadsheetIdFromInput("   "))
    }

    // ---- Lightweight Fakes ----

    private class FakeBeanDao : CoffeeBeanDao {
        private val items = MutableStateFlow<List<CoffeeBeanEntity>>(emptyList())
        private var nextId = 1L
        override fun observeActiveBeans(): Flow<List<CoffeeBeanEntity>> = items
        override fun observeAllBeans(): Flow<List<CoffeeBeanEntity>> = items
        override suspend fun getAllBeansIncludingDeleted(): List<CoffeeBeanEntity> = items.value
        override suspend fun getBySyncUuid(syncUuid: String): CoffeeBeanEntity? = items.value.firstOrNull { it.syncUuid == syncUuid }
        override suspend fun countBeans(): Int = items.value.size
        override fun observePendingBeanSyncCount(): Flow<Int> = items.map { 0 }
        override suspend fun insert(bean: CoffeeBeanEntity): Long {
            val id = if (bean.id == 0L) nextId++ else bean.id
            items.value = items.value.filterNot { it.id == id } + bean.copy(id = id)
            return id
        }
        override suspend fun update(bean: CoffeeBeanEntity) {
            items.value = items.value.map { if (it.id == bean.id) bean else it }
        }
        override suspend fun delete(bean: CoffeeBeanEntity) { items.value = items.value.filterNot { it.id == bean.id } }
        override suspend fun softDelete(id: Long, updatedAt: Long) {}
        override suspend fun hardDeleteById(id: Long) { items.value = items.value.filterNot { it.id == id } }
        override suspend fun resetSyncMetadata() {}
        override suspend fun deleteAll() { items.value = emptyList() }
    }

    private class FakeBrewDao : BrewEntryDao {
        private val items = MutableStateFlow<List<BrewEntryEntity>>(emptyList())
        private var nextId = 1L
        override fun observeAllBrews(): Flow<List<BrewEntryEntity>> = items
        override suspend fun getAllBrewsIncludingDeleted(): List<BrewEntryEntity> = items.value
        override suspend fun getBySyncUuid(syncUuid: String): BrewEntryEntity? = items.value.firstOrNull { it.syncUuid == syncUuid }
        override suspend fun getByMeticulousShotId(shotId: String): BrewEntryEntity? = items.value.firstOrNull { it.meticulousShotId == shotId }
        override suspend fun getAllMeticulousShotIds(): List<String> = items.value.mapNotNull { it.meticulousShotId }
        override fun observePendingBrewSyncCount(): Flow<Int> = items.map { 0 }
        override suspend fun getLatestBrewForBean(beanId: Long): BrewEntryEntity? = null
        override suspend fun getDialedInBrewForBean(beanId: Long): BrewEntryEntity? = null
        override suspend fun insert(entry: BrewEntryEntity): Long {
            val id = if (entry.id == 0L) nextId++ else entry.id
            items.value = items.value.filterNot { it.id == id } + entry.copy(id = id)
            return id
        }
        override suspend fun update(entry: BrewEntryEntity) {
            items.value = items.value.map { if (it.id == entry.id) entry else it }
        }
        override suspend fun delete(entry: BrewEntryEntity) { items.value = items.value.filterNot { it.id == entry.id } }
        override suspend fun softDelete(id: Long, updatedAt: Long) {}
        override suspend fun hardDeleteById(id: Long) { items.value = items.value.filterNot { it.id == id } }
        override suspend fun setFavorite(id: Long, favorite: Boolean, updatedAt: Long) {}
        override suspend fun setDialedIn(id: Long, dialedIn: Boolean, updatedAt: Long) {}
        override suspend fun resetSyncMetadata() {}
        override suspend fun deleteAll() { items.value = emptyList() }
    }

    private class FakeEquipDao : EquipmentDao {
        private val items = MutableStateFlow<List<EquipmentProfileEntity>>(emptyList())
        private var nextId = 1L
        override fun observeDefaultEquipment(): Flow<EquipmentProfileEntity?> = items.map { it.firstOrNull() }
        override suspend fun getAllEquipment(): List<EquipmentProfileEntity> = items.value
        override suspend fun countEquipment(): Int = items.value.size
        override suspend fun insert(profile: EquipmentProfileEntity): Long {
            val id = if (profile.id == 0L) nextId++ else profile.id
            items.value = items.value.filterNot { it.id == id } + profile.copy(id = id)
            return id
        }
        override suspend fun update(profile: EquipmentProfileEntity) {
            items.value = items.value.map { if (it.id == profile.id) profile else it }
        }
        override suspend fun deleteAll() { items.value = emptyList() }
    }

    private class FakeProfileDao : ShotProfileDao {
        private val items = MutableStateFlow<List<ShotProfileEntity>>(emptyList())
        private var nextId = 1L
        override fun observeAllProfiles(): Flow<List<ShotProfileEntity>> = items
        override suspend fun getAllProfiles(): List<ShotProfileEntity> = items.value
        override suspend fun getByMeticulousProfileId(profileId: String): ShotProfileEntity? =
            items.value.firstOrNull { it.meticulousProfileId == profileId }
        override suspend fun getByName(name: String): ShotProfileEntity? =
            items.value.firstOrNull { it.name.equals(name, ignoreCase = true) }
        override suspend fun countProfiles(): Int = items.value.size
        override suspend fun insert(profile: ShotProfileEntity): Long {
            val id = if (profile.id == 0L) nextId++ else profile.id
            items.value = items.value.filterNot { it.id == id } + profile.copy(id = id)
            return id
        }
        override suspend fun update(profile: ShotProfileEntity) {
            items.value = items.value.map { if (it.id == profile.id) profile else it }
        }
        override suspend fun updateSortOrder(id: Long, sortOrder: Int) {}
        override suspend fun delete(profile: ShotProfileEntity) { items.value = items.value.filterNot { it.id == profile.id } }
        override suspend fun deleteAll() { items.value = emptyList() }
    }

    private class FakeTelemetryDao : ShotTelemetryDao {
        private val items = MutableStateFlow<Map<Long, ShotTelemetryEntity>>(emptyMap())
        override fun observeByBrewId(brewEntryId: Long): Flow<ShotTelemetryEntity?> = items.map { it[brewEntryId] }
        override suspend fun getByBrewId(brewEntryId: Long): ShotTelemetryEntity? = items.value[brewEntryId]
        override suspend fun getAllTelemetry(): List<ShotTelemetryEntity> = items.value.values.toList()
        override suspend fun upsert(telemetry: ShotTelemetryEntity) { items.value = items.value + (telemetry.brewEntryId to telemetry) }
        override suspend fun deleteByBrewId(brewEntryId: Long) { items.value = items.value - brewEntryId }
        override suspend fun deleteAll() { items.value = emptyMap() }
    }

    private class FakePrefsAdapter(var current: PreferencesBackupDto) : AppPreferencesBackupAdapter {
        val restoredTipsByBeanId = mutableMapOf<Long, MutableList<NextDialInTipBackupDto>>()
        override fun exportPreferences(beanSyncUuidById: Map<Long, String>): PreferencesBackupDto = current
        override fun restorePreferences(
            dto: PreferencesBackupDto,
            beanIdBySyncUuid: Map<String, Long>,
            replaceExisting: Boolean
        ) {
            current = dto
            if (replaceExisting) restoredTipsByBeanId.clear()
            dto.nextDialInTips.forEach { tip ->
                val beanId = beanIdBySyncUuid[tip.beanSyncUuid] ?: return@forEach
                restoredTipsByBeanId.getOrPut(beanId) { mutableListOf() }.add(tip)
            }
        }
    }
}

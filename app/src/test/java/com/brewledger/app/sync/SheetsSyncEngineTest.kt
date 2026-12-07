package com.brewledger.app.sync

import com.brewledger.app.data.BrewEntryDao
import com.brewledger.app.data.BrewEntryEntity
import com.brewledger.app.data.CoffeeBeanDao
import com.brewledger.app.data.CoffeeBeanEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class SheetsSyncEngineTest {

    private val utc = ZoneId.of("UTC")

    @Test
    fun firstSync_autoCreatesWorkbookAndPushesLocalBrewsAndCustomBeansOnly() = runTest {
        val beanDao = FakeCoffeeBeanDao()
        val brewDao = FakeBrewEntryDao()
        val configStore = InMemorySyncConfigStore(SyncConfigState(isAutoSyncEnabled = true))
        val sheetsApi = FakeSheetsApi()

        // Untouched catalog bean should NOT be pushed; custom bean + brewed catalog bean SHOULD
        val untouchedCatalog = CoffeeBeanEntity(
            id = 1L, name = "Catalog Untouched", isSubstanceCatalog = true, isOnShelf = false,
            createdAt = 1000L, updatedAt = 1000L, syncUuid = "bean-cat-1"
        )
        val customBean = CoffeeBeanEntity(
            id = 2L, name = "Ethiopia Guji", roaster = "Substance", isSubstanceCatalog = false,
            createdAt = 2000L, updatedAt = 2000L, syncUuid = "bean-custom-1"
        )
        beanDao.insert(untouchedCatalog)
        beanDao.insert(customBean)

        val brew = BrewEntryEntity(
            id = 10L, coffeeBeanId = 2L, coffeeNameSnapshot = "Ethiopia Guji", roasterSnapshot = "Substance",
            grindSize = "17.0", doseGrams = 20.0, yieldGrams = 54.0, timeSeconds = 28.0,
            createdAt = 1_760_000_040_000L, syncUuid = "brew-1"
        )
        brewDao.insert(brew)

        val engine = SheetsSyncEngine(
            beanDao = beanDao,
            brewDao = brewDao,
            configStore = configStore,
            tokenProvider = FakeTokenProvider(GoogleAuthResult.Authorized("token-1")),
            sheetsApi = sheetsApi,
            clockMillis = { 5_000L },
            zoneId = utc
        )

        val outcome = engine.sync()
        assertTrue(outcome is SyncOutcome.Success)
        val stats = (outcome as SyncOutcome.Success).stats
        assertEquals(2, stats.pushed) // 1 custom bean + 1 brew
        assertEquals(0, stats.pulled)
        assertEquals(1, sheetsApi.createCount)
        assertNotNull(configStore.state.value.spreadsheetId)
        assertEquals(1, sheetsApi.beanRows.size)
        assertEquals(1, sheetsApi.brewRows.size)

        // Second sync with no changes must be a complete no-op (no duplicates)
        val second = engine.sync() as SyncOutcome.Success
        assertEquals(0, second.stats.pushed)
        assertEquals(0, second.stats.pulled)
        assertEquals(1, sheetsApi.brewRows.size)
    }

    @Test
    fun twoWaySync_pullsRemoteSheetEditAndNewManualRowAndPushesLocalDelete() = runTest {
        val beanDao = FakeCoffeeBeanDao()
        val brewDao = FakeBrewEntryDao()
        val configStore = InMemorySyncConfigStore(SyncConfigState(isAutoSyncEnabled = true))
        val sheetsApi = FakeSheetsApi()

        val brew1 = BrewEntryEntity(
            id = 1L, coffeeNameSnapshot = "Kenya AA", grindSize = "16.5",
            doseGrams = 18.0, yieldGrams = 45.0, timeSeconds = 27.0,
            tastingNotes = "Initial note", createdAt = 1_760_000_040_000L, syncUuid = "brew-1"
        )
        val brew2 = BrewEntryEntity(
            id = 2L, coffeeNameSnapshot = "Brazil Santos", grindSize = "17.5",
            doseGrams = 18.0, yieldGrams = 36.0, timeSeconds = 26.0,
            createdAt = 1_760_003_640_000L, syncUuid = "brew-2"
        )
        brewDao.insert(brew1)
        brewDao.insert(brew2)

        val engine = SheetsSyncEngine(
            beanDao = beanDao,
            brewDao = brewDao,
            configStore = configStore,
            tokenProvider = FakeTokenProvider(GoogleAuthResult.Authorized("token-1")),
            sheetsApi = sheetsApi,
            clockMillis = { 10_000L },
            zoneId = utc
        )

        // Initial push
        engine.sync()
        assertEquals(2, sheetsApi.brewRows.size)

        // 1) User edits brew1's tasting notes & Favorite directly in Google Sheets
        sheetsApi.brewRows[0][31] = "Edited in Google Sheets!"
        sheetsApi.brewRows[0][29] = "TRUE"

        // 2) User manually adds a brand-new row in Google Sheets with blank Sync ID
        val manualRow = MutableList(SyncRowMapper.BREW_HEADERS.size) { "" }.apply {
            this[0] = "2026-06-01"
            this[1] = "09:15"
            this[2] = "Panama Geisha"
            this[4] = "Filter"
            this[9] = "19.0"
            this[10] = "12"
            this[11] = "200"
            this[14] = "190"
            this[16] = "91"
            this[31] = "Jasmine bomb"
        }
        sheetsApi.brewRows.add(manualRow)

        // 3) User deletes brew2 offline in the app (soft-delete tombstone)
        brewDao.softDelete(2L, 12_000L)

        // Sync again when back online
        val res = engine.sync() as SyncOutcome.Success
        assertEquals(2, res.stats.pulled) // brew1 edit + new Panama Geisha row
        assertEquals(1, res.stats.deletedRemote) // brew2 deleted from Sheet

        val localBrews = brewDao.getAllBrewsIncludingDeleted()
        assertEquals(2, localBrews.size)
        val updatedBrew1 = localBrews.first { it.syncUuid == "brew-1" }
        assertEquals("Edited in Google Sheets!", updatedBrew1.tastingNotes)
        assertTrue(updatedBrew1.isFavorite)

        val pulledGeisha = localBrews.first { it.coffeeNameSnapshot == "Panama Geisha" }
        assertEquals("Jasmine bomb", pulledGeisha.tastingNotes)
        assertTrue(pulledGeisha.syncUuid.isNotBlank())
        // UUID was written back to the Sheet row!
        assertTrue(sheetsApi.brewRows.any { it[SyncRowMapper.BREW_COL_SYNC_ID] == pulledGeisha.syncUuid })
        // brew-2 was removed from the Sheet!
        assertTrue(sheetsApi.brewRows.none { it[SyncRowMapper.BREW_COL_SYNC_ID] == "brew-2" })
    }

    @Test
    fun simultaneousConflict_prefersLocalEditAndReportsConflict() = runTest {
        val beanDao = FakeCoffeeBeanDao()
        val brewDao = FakeBrewEntryDao()
        val configStore = InMemorySyncConfigStore(SyncConfigState(isAutoSyncEnabled = true))
        val sheetsApi = FakeSheetsApi()

        brewDao.insert(
            BrewEntryEntity(
                id = 1L, coffeeNameSnapshot = "Colombia Huila", grindSize = "17.0",
                doseGrams = 20.0, yieldGrams = 50.0, timeSeconds = 29.0,
                tastingNotes = "Original", createdAt = 1_760_000_040_000L, syncUuid = "brew-conflict"
            )
        )

        val engine = SheetsSyncEngine(
            beanDao = beanDao,
            brewDao = brewDao,
            configStore = configStore,
            tokenProvider = FakeTokenProvider(GoogleAuthResult.Authorized("token")),
            sheetsApi = sheetsApi,
            clockMillis = { 20_000L },
            zoneId = utc
        )
        engine.sync()

        // Edit both locally AND remotely between syncs
        val currentLocal = brewDao.getBySyncUuid("brew-conflict")!!
        brewDao.update(currentLocal.copy(tastingNotes = "Local phone edit", updatedAt = 25_000L))
        sheetsApi.brewRows[0][31] = "Remote browser edit"

        val res = engine.sync() as SyncOutcome.Success
        assertEquals(1, res.stats.conflictsResolvedLocal)
        assertEquals("Local phone edit", sheetsApi.brewRows[0][31])
        assertEquals("Local phone edit", brewDao.getBySyncUuid("brew-conflict")!!.tastingNotes)
    }

    @Test
    fun remoteDelete_deletesUnchangedLocalBrew() = runTest {
        val beanDao = FakeCoffeeBeanDao()
        val brewDao = FakeBrewEntryDao()
        val configStore = InMemorySyncConfigStore(SyncConfigState(isAutoSyncEnabled = true))
        val sheetsApi = FakeSheetsApi()

        brewDao.insert(
            BrewEntryEntity(
                id = 1L, coffeeNameSnapshot = "Rwanda Bourbon", grindSize = "17.0",
                doseGrams = 18.0, yieldGrams = 40.0, timeSeconds = 28.0,
                createdAt = 1_760_000_040_000L, syncUuid = "brew-del"
            )
        )

        val engine = SheetsSyncEngine(
            beanDao = beanDao,
            brewDao = brewDao,
            configStore = configStore,
            tokenProvider = FakeTokenProvider(GoogleAuthResult.Authorized("token")),
            sheetsApi = sheetsApi,
            clockMillis = { 30_000L },
            zoneId = utc
        )
        engine.sync()

        // User removes row directly in Google Sheets
        sheetsApi.brewRows.clear()

        val res = engine.sync() as SyncOutcome.Success
        assertEquals(1, res.stats.deletedLocal)
        assertTrue(brewDao.getAllBrewsIncludingDeleted().isEmpty())
    }

    @Test
    fun errorHandling_mapsTransientAuthAndMissingSpreadsheetCleanly() = runTest {
        val beanDao = FakeCoffeeBeanDao()
        val brewDao = FakeBrewEntryDao()
        val configStore = InMemorySyncConfigStore(
            SyncConfigState(isAutoSyncEnabled = true, spreadsheetId = "sheet-123")
        )

        val transientApi = FakeSheetsApi().apply { nextError = TransientSyncException("Offline") }
        val transientEngine = SheetsSyncEngine(
            beanDao, brewDao, configStore,
            FakeTokenProvider(GoogleAuthResult.Authorized("token")),
            transientApi, { 1L }, utc
        )
        assertTrue(transientEngine.sync() is SyncOutcome.RetryLater)
        assertEquals(SyncStatus.OFFLINE_QUEUED, configStore.state.value.syncStatus)

        val authApi = FakeSheetsApi().apply { nextError = AuthExpiredException("401") }
        val authEngine = SheetsSyncEngine(
            beanDao, brewDao, configStore,
            FakeTokenProvider(GoogleAuthResult.Authorized("token")),
            authApi, { 2L }, utc
        )
        assertEquals(SyncOutcome.ReauthRequired, authEngine.sync())
        assertEquals(SyncStatus.REAUTH_REQUIRED, configStore.state.value.syncStatus)

        val missingApi = FakeSheetsApi().apply { nextError = SpreadsheetNotFoundException("404") }
        val missingEngine = SheetsSyncEngine(
            beanDao, brewDao, configStore,
            FakeTokenProvider(GoogleAuthResult.Authorized("token")),
            missingApi, { 3L }, utc
        )
        assertEquals(SyncOutcome.SpreadsheetMissing, missingEngine.sync())
        assertEquals(SyncStatus.SPREADSHEET_MISSING, configStore.state.value.syncStatus)
    }

    @Test
    fun newPhoneWithSameGoogleAccount_autoDiscoversSheetAndRestores100PercentWithoutDuplicates() = runTest {
        val sharedCloudApi = FakeSheetsApi()

        // ---- PHONE A (Old Phone) ----
        val beanDaoA = FakeCoffeeBeanDao()
        val brewDaoA = FakeBrewEntryDao()
        val equipDaoA = FakeEquipmentDao()
        val profileDaoA = FakeShotProfileDao()
        val telemetryDaoA = FakeShotTelemetryDao()
        val prefsA = FakePreferencesBackupAdapter(
            com.brewledger.app.backup.PreferencesBackupDto(
                languageCode = "fr",
                lastBrewMode = com.brewledger.app.data.BrewMode.FILTER.name,
                alertSoundEnabled = false,
                alertVoiceEnabled = true,
                alertHapticEnabled = true,
                customPourSchedule = listOf(
                    com.brewledger.app.data.SavedPourStep(0, 40, "Bloom"),
                    com.brewledger.app.data.SavedPourStep(45, 220, "Main pour")
                ),
                nextDialInTips = listOf(
                    com.brewledger.app.backup.NextDialInTipBackupDto(
                        beanSyncUuid = "bean-sub-1",
                        brewMode = com.brewledger.app.data.BrewMode.ESPRESSO.name,
                        diagnosisKey = "SOUR_FAST",
                        summaryText = "Grind 0.5 finer next time",
                        suggestedGrind = "16.5"
                    )
                )
            )
        )
        val configA = InMemorySyncConfigStore(SyncConfigState(isAutoSyncEnabled = true))

        val subBeanA = CoffeeBeanEntity(
            id = 1L, name = "Ethiopia Bedaye", roaster = "Substance Café",
            isSubstanceCatalog = true, isOnShelf = true, remainingGrams = 140.0, bagWeightGrams = 200.0,
            catalogSource = "Substance Café", syncUuid = "bean-sub-1", createdAt = 1000L, updatedAt = 2000L
        )
        val customBeanA = CoffeeBeanEntity(
            id = 2L, name = "Panama Esmeralda", roaster = "Tanat",
            isSubstanceCatalog = false, isOnShelf = true, remainingGrams = 85.5, bagWeightGrams = 100.0,
            syncUuid = "bean-custom-2", createdAt = 1500L, updatedAt = 1500L
        )
        beanDaoA.insert(subBeanA)
        beanDaoA.insert(customBeanA)

        val brewA = BrewEntryEntity(
            id = 10L, coffeeBeanId = 1L, coffeeNameSnapshot = "Ethiopia Bedaye", roasterSnapshot = "Substance Café",
            shotStyle = "CUSTOM_LEVER_BLOOM", grindSize = "17.0", doseGrams = 20.0, yieldGrams = 54.0,
            timeSeconds = 29.0, paperFilter = true, puckScreen = true,
            locationType = com.brewledger.app.data.BrewLocationType.COFFEE_SHOP.name,
            locationName = "Home Bar", meticulousShotId = "met-shot-42", hasShotGraph = true,
            createdAt = 1_760_000_045_123L, syncUuid = "brew-uuid-10"
        )
        brewDaoA.insert(brewA)
        telemetryDaoA.upsert(
            com.brewledger.app.data.ShotTelemetryEntity(
                brewEntryId = 10L,
                meticulousShotId = "met-shot-42",
                profileName = "Substance Lever",
                samplesJson = """[{"t":0.0,"p":2.0,"f":1.5,"w":0.0},{"t":10.0,"p":6.5,"f":2.1,"w":22.5}]""",
                peakPressureBar = 6.5
            )
        )
        equipDaoA.insert(
            com.brewledger.app.data.EquipmentProfileEntity(
                id = 1L, name = "Atelier", machine = "Meticulous Espresso", grinder = "Lagom P64",
                basket = "20g Weber Unibasket", waterProfile = "Volvic + Lotus", waterTdsPpm = 55
            )
        )
        profileDaoA.insert(
            com.brewledger.app.data.ShotProfileEntity(
                id = 1L, profileKey = "CUSTOM_LEVER_BLOOM", name = "Custom Lever Bloom",
                defaultRatio = 2.7, defaultPreInfusionSec = 18.0, sortOrder = 0,
                meticulousProfileId = "met-prof-1"
            )
        )

        val engineA = SheetsSyncEngine(
            beanDao = beanDaoA,
            brewDao = brewDaoA,
            configStore = configA,
            tokenProvider = FakeTokenProvider(GoogleAuthResult.Authorized("token-A")),
            sheetsApi = sharedCloudApi,
            equipmentDao = equipDaoA,
            shotProfileDao = profileDaoA,
            shotTelemetryDao = telemetryDaoA,
            preferencesAdapter = prefsA,
            clockMillis = { 100_000L },
            zoneId = utc
        )
        val syncA = engineA.sync()
        assertTrue(syncA is SyncOutcome.Success)
        assertEquals(1, sharedCloudApi.createCount)

        // ---- PHONE B (Brand-New Phone with same Google account, fresh seeded DB, empty SyncConfig) ----
        val beanDaoB = FakeCoffeeBeanDao()
        val brewDaoB = FakeBrewEntryDao()
        val equipDaoB = FakeEquipmentDao()
        val profileDaoB = FakeShotProfileDao()
        val telemetryDaoB = FakeShotTelemetryDao()
        val prefsB = FakePreferencesBackupAdapter(com.brewledger.app.backup.PreferencesBackupDto())
        val configB = InMemorySyncConfigStore(SyncConfigState(isAutoSyncEnabled = true)) // spreadsheetId == null!

        // Simulate fresh app install seeding defaults + Substance catalog with a DIFFERENT random UUID
        beanDaoB.insert(
            CoffeeBeanEntity(
                id = 1L, name = "Ethiopia Bedaye", roaster = "Substance Café",
                isSubstanceCatalog = true, isOnShelf = false, catalogSource = "Substance Café",
                syncUuid = "fresh-random-uuid-phone-b", createdAt = 200_000L, updatedAt = 200_000L
            )
        )
        equipDaoB.insert(com.brewledger.app.data.EquipmentProfileEntity(id = 1L, name = "Home Espresso Bar", machine = "Default"))
        profileDaoB.insert(com.brewledger.app.data.ShotProfileEntity(id = 1L, profileKey = "SUBSTANCE_BLOOMING", name = "Default", isBuiltIn = true))

        val engineB = SheetsSyncEngine(
            beanDao = beanDaoB,
            brewDao = brewDaoB,
            configStore = configB,
            tokenProvider = FakeTokenProvider(GoogleAuthResult.Authorized("token-B")),
            sheetsApi = sharedCloudApi,
            equipmentDao = equipDaoB,
            shotProfileDao = profileDaoB,
            shotTelemetryDao = telemetryDaoB,
            preferencesAdapter = prefsB,
            clockMillis = { 250_000L },
            zoneId = utc
        )

        val syncB = engineB.sync()
        assertTrue(syncB is SyncOutcome.Success)
        // MUST discover Phone A's spreadsheet — MUST NOT create a second spreadsheet!
        assertEquals(1, sharedCloudApi.createCount)
        assertEquals(configA.state.value.spreadsheetId, configB.state.value.spreadsheetId)

        // Verify 100% restoration on Phone B:
        // 1) Beans: zero duplicate Substance catalog beans, bag weights & shelf status restored
        val beansB = beanDaoB.getAllBeansIncludingDeleted()
        assertEquals(2, beansB.size)
        val restoredSub = beansB.first { it.name == "Ethiopia Bedaye" }
        assertEquals("bean-sub-1", restoredSub.syncUuid)
        assertTrue(restoredSub.isOnShelf)
        assertEquals(140.0, restoredSub.remainingGrams!!, 0.01)
        assertEquals(200.0, restoredSub.bagWeightGrams!!, 0.01)

        // 2) Brews: all extended fields + FK coffeeBeanId + exact createdAt preserved
        val brewsB = brewDaoB.getAllBrewsIncludingDeleted()
        assertEquals(1, brewsB.size)
        val restoredBrew = brewsB.first()
        assertEquals(restoredSub.id, restoredBrew.coffeeBeanId)
        assertEquals("CUSTOM_LEVER_BLOOM", restoredBrew.shotStyle)
        assertEquals(com.brewledger.app.data.BrewLocationType.COFFEE_SHOP.name, restoredBrew.locationType)
        assertEquals("Home Bar", restoredBrew.locationName)
        assertEquals("met-shot-42", restoredBrew.meticulousShotId)
        assertTrue(restoredBrew.hasShotGraph)
        assertTrue(restoredBrew.paperFilter)
        assertTrue(restoredBrew.puckScreen)
        assertEquals(1_760_000_045_123L, restoredBrew.createdAt)

        // 3) Shot telemetry graph restored and linked to Phone B's brewEntryId
        val telemetryB = telemetryDaoB.getByBrewId(restoredBrew.id)
        assertNotNull(telemetryB)
        assertEquals("Substance Lever", telemetryB!!.profileName)
        assertEquals(6.5, telemetryB.peakPressureBar!!, 0.01)
        assertTrue(telemetryB.samplesJson.contains("22.5"))

        // 4) Equipment restored (overwriting fresh default)
        val equipB = equipDaoB.getAllEquipment()
        assertEquals(1, equipB.size)
        assertEquals("Meticulous Espresso", equipB.first().machine)
        assertEquals("Lagom P64", equipB.first().grinder)
        assertEquals(55, equipB.first().waterTdsPpm)

        // 5) Shot profiles restored
        val profilesB = profileDaoB.getAllProfiles()
        assertEquals(1, profilesB.size)
        assertEquals("CUSTOM_LEVER_BLOOM", profilesB.first().profileKey)
        assertEquals("met-prof-1", profilesB.first().meticulousProfileId)

        // 6) Preferences restored (language, pour schedule, dial-in tips linked to Phone B's bean ID!)
        assertEquals("fr", prefsB.current.languageCode)
        assertEquals(2, prefsB.current.customPourSchedule?.size)
        assertEquals(1, prefsB.restoredTipsByBeanId[restoredSub.id]?.size)
    }

    // ---- Test Fakes ----

    private class InMemorySyncConfigStore(initial: SyncConfigState) : SyncConfigStore {
        private val _state = MutableStateFlow(initial)
        override val state: StateFlow<SyncConfigState> = _state.asStateFlow()
        override fun update(transform: (SyncConfigState) -> SyncConfigState) {
            _state.value = transform(_state.value)
        }
        override fun clearConnection() {
            _state.value = SyncConfigState()
        }
    }

    private class FakeTokenProvider(private val result: GoogleAuthResult) : GoogleTokenProvider {
        override suspend fun getAccessTokenSilently(): GoogleAuthResult = result
    }

    private class FakeSheetsApi : SheetsApi {
        var createCount = 0
        var lastCreatedId: String? = null
        var nextError: Exception? = null
        val beanRows = mutableListOf<MutableList<String>>()
        val brewRows = mutableListOf<MutableList<String>>()
        val stateRows = mutableListOf<MutableList<String>>()

        override suspend fun findExistingSpreadsheet(
            accessToken: String,
            preferredTitle: String
        ): DiscoveredSpreadsheet? {
            nextError?.let { throw it }
            val id = lastCreatedId ?: return null
            return DiscoveredSpreadsheet(
                spreadsheetId = id,
                spreadsheetUrl = "https://docs.google.com/spreadsheets/d/$id",
                title = preferredTitle
            )
        }

        override suspend fun createSpreadsheet(accessToken: String, createPayload: JsonObject): CreatedSpreadsheet {
            nextError?.let { throw it }
            createCount++
            val id = "fake-sheet-$createCount"
            lastCreatedId = id
            return CreatedSpreadsheet(
                spreadsheetId = id,
                spreadsheetUrl = "https://docs.google.com/spreadsheets/d/$id",
                title = BrewWorkbookBuilder.DEFAULT_TITLE,
                sheetIdsByTitle = mapOf(
                    SyncRowMapper.TAB_DASHBOARD to BrewWorkbookBuilder.SHEET_ID_DASHBOARD,
                    SyncRowMapper.TAB_EXPLORER to BrewWorkbookBuilder.SHEET_ID_EXPLORER,
                    SyncRowMapper.TAB_BREW_LOG to BrewWorkbookBuilder.SHEET_ID_BREW_LOG,
                    SyncRowMapper.TAB_BEANS_SHELF to BrewWorkbookBuilder.SHEET_ID_BEANS_SHELF,
                    SyncRowMapper.TAB_APP_STATE to BrewWorkbookBuilder.SHEET_ID_APP_STATE
                )
            )
        }

        override suspend fun getSpreadsheetMetadata(accessToken: String, spreadsheetId: String): SpreadsheetMetadata {
            nextError?.let { throw it }
            return SpreadsheetMetadata(
                spreadsheetId = spreadsheetId,
                title = BrewWorkbookBuilder.DEFAULT_TITLE,
                sheetIdsByTitle = mapOf(
                    SyncRowMapper.TAB_DASHBOARD to BrewWorkbookBuilder.SHEET_ID_DASHBOARD,
                    SyncRowMapper.TAB_EXPLORER to BrewWorkbookBuilder.SHEET_ID_EXPLORER,
                    SyncRowMapper.TAB_BREW_LOG to BrewWorkbookBuilder.SHEET_ID_BREW_LOG,
                    SyncRowMapper.TAB_BEANS_SHELF to BrewWorkbookBuilder.SHEET_ID_BEANS_SHELF,
                    SyncRowMapper.TAB_APP_STATE to BrewWorkbookBuilder.SHEET_ID_APP_STATE
                ),
                sheetColumnCountsByTitle = mapOf(
                    SyncRowMapper.TAB_BREW_LOG to SyncRowMapper.BREW_HEADERS.size,
                    SyncRowMapper.TAB_BEANS_SHELF to SyncRowMapper.BEAN_HEADERS.size,
                    SyncRowMapper.TAB_APP_STATE to SyncRowMapper.APP_STATE_HEADERS.size
                )
            )
        }

        override suspend fun batchGetValues(
            accessToken: String,
            spreadsheetId: String,
            ranges: List<String>
        ): Map<String, List<List<String>>> {
            nextError?.let { throw it }
            val result = LinkedHashMap<String, List<List<String>>>()
            ranges.forEach { range ->
                result[range] = when {
                    range.contains(SyncRowMapper.TAB_BEANS_SHELF) -> beanRows.map { it.toList() }
                    range.contains(SyncRowMapper.TAB_BREW_LOG) -> brewRows.map { it.toList() }
                    range.contains(SyncRowMapper.TAB_APP_STATE) -> stateRows.map { it.toList() }
                    else -> emptyList()
                }
            }
            return result
        }

        override suspend fun batchUpdate(
            accessToken: String,
            spreadsheetId: String,
            requests: List<JsonObject>
        ) {
            nextError?.let { throw it }
            requests.forEach { req ->
                when {
                    req.containsKey("appendCells") -> {
                        val append = req["appendCells"]!!.jsonObject
                        val sheetId = append["sheetId"]!!.jsonPrimitive.int
                        val target = targetList(sheetId) ?: return@forEach
                        append["rows"]!!.jsonArray.forEach { rowElem ->
                            target.add(extractRowStrings(rowElem.jsonObject))
                        }
                    }
                    req.containsKey("updateCells") -> {
                        val upd = req["updateCells"]!!.jsonObject
                        val start = upd["start"]!!.jsonObject
                        val sheetId = start["sheetId"]!!.jsonPrimitive.int
                        val rowIndex0 = start["rowIndex"]!!.jsonPrimitive.int
                        if (rowIndex0 == 0) return@forEach // header row
                        val target = targetList(sheetId) ?: return@forEach
                        val dataIdx = rowIndex0 - 1
                        val newRow = extractRowStrings(upd["rows"]!!.jsonArray[0].jsonObject)
                        if (dataIdx in target.indices) {
                            target[dataIdx] = newRow
                        }
                    }
                    req.containsKey("deleteDimension") -> {
                        val range = req["deleteDimension"]!!.jsonObject["range"]!!.jsonObject
                        val sheetId = range["sheetId"]!!.jsonPrimitive.int
                        val startIndex = range["startIndex"]!!.jsonPrimitive.int
                        val target = targetList(sheetId) ?: return@forEach
                        val dataIdx = startIndex - 1
                        if (dataIdx in target.indices) {
                            target.removeAt(dataIdx)
                        }
                    }
                }
            }
        }

        private fun targetList(sheetId: Int): MutableList<MutableList<String>>? = when (sheetId) {
            BrewWorkbookBuilder.SHEET_ID_BEANS_SHELF -> beanRows
            BrewWorkbookBuilder.SHEET_ID_BREW_LOG -> brewRows
            BrewWorkbookBuilder.SHEET_ID_APP_STATE -> stateRows
            else -> null
        }

        private fun extractRowStrings(rowObj: JsonObject): MutableList<String> {
            return rowObj["values"]!!.jsonArray.map { cellElem ->
                val v = cellElem.jsonObject["userEnteredValue"]!!.jsonObject
                when {
                    v.containsKey("stringValue") -> v["stringValue"]!!.jsonPrimitive.content
                    v.containsKey("numberValue") -> v["numberValue"]!!.jsonPrimitive.content
                    v.containsKey("boolValue") -> if (v["boolValue"]!!.jsonPrimitive.content == "true") "TRUE" else "FALSE"
                    else -> ""
                }
            }.toMutableList()
        }
    }

    private class FakeCoffeeBeanDao : CoffeeBeanDao {
        private val items = MutableStateFlow<List<CoffeeBeanEntity>>(emptyList())
        private var nextId = 1L

        override fun observeActiveBeans(): Flow<List<CoffeeBeanEntity>> =
            items.map { list -> list.filter { !it.isArchived && !it.isDeleted } }

        override fun observeAllBeans(): Flow<List<CoffeeBeanEntity>> =
            items.map { list -> list.filter { !it.isDeleted } }

        override suspend fun getAllBeansIncludingDeleted(): List<CoffeeBeanEntity> = items.value

        override suspend fun getBySyncUuid(syncUuid: String): CoffeeBeanEntity? =
            items.value.firstOrNull { it.syncUuid == syncUuid }

        override suspend fun countBeans(): Int = items.value.count { !it.isDeleted }

        override fun observePendingBeanSyncCount(): Flow<Int> = items.map { 0 }

        override suspend fun insert(bean: CoffeeBeanEntity): Long {
            val id = if (bean.id == 0L) nextId++ else {
                nextId = maxOf(nextId, bean.id + 1)
                bean.id
            }
            val saved = bean.copy(id = id)
            items.value = items.value.filterNot { it.id == id } + saved
            return id
        }

        override suspend fun update(bean: CoffeeBeanEntity) {
            items.value = items.value.map { if (it.id == bean.id) bean else it }
        }

        override suspend fun delete(bean: CoffeeBeanEntity) {
            items.value = items.value.filterNot { it.id == bean.id }
        }

        override suspend fun softDelete(id: Long, updatedAt: Long) {
            items.value = items.value.map { if (it.id == id) it.copy(isDeleted = true, updatedAt = updatedAt) else it }
        }

        override suspend fun hardDeleteById(id: Long) {
            items.value = items.value.filterNot { it.id == id }
        }

        override suspend fun resetSyncMetadata() {
            items.value = items.value.map { it.copy(lastSyncedAt = null, lastSyncedHash = null) }
        }

        override suspend fun deleteAll() {
            items.value = emptyList()
        }
    }

    private class FakeBrewEntryDao : BrewEntryDao {
        private val items = MutableStateFlow<List<BrewEntryEntity>>(emptyList())
        private var nextId = 1L

        override fun observeAllBrews(): Flow<List<BrewEntryEntity>> =
            items.map { list -> list.filter { !it.isDeleted } }

        override suspend fun getAllBrewsIncludingDeleted(): List<BrewEntryEntity> = items.value

        override suspend fun getBySyncUuid(syncUuid: String): BrewEntryEntity? =
            items.value.firstOrNull { it.syncUuid == syncUuid }

        override suspend fun getByMeticulousShotId(shotId: String): BrewEntryEntity? =
            items.value.firstOrNull { it.meticulousShotId == shotId && !it.isDeleted }

        override suspend fun getAllMeticulousShotIds(): List<String> =
            items.value.filter { !it.isDeleted }.mapNotNull { it.meticulousShotId }

        override fun observePendingBrewSyncCount(): Flow<Int> = items.map { 0 }

        override suspend fun getLatestBrewForBean(beanId: Long): BrewEntryEntity? =
            items.value.filter { it.coffeeBeanId == beanId && !it.isDeleted }.maxByOrNull { it.createdAt }

        override suspend fun getDialedInBrewForBean(beanId: Long): BrewEntryEntity? =
            items.value.filter { it.coffeeBeanId == beanId && it.isDialedIn && !it.isDeleted }.maxByOrNull { it.createdAt }

        override suspend fun insert(entry: BrewEntryEntity): Long {
            val id = if (entry.id == 0L) nextId++ else {
                nextId = maxOf(nextId, entry.id + 1)
                entry.id
            }
            val saved = entry.copy(id = id)
            items.value = items.value.filterNot { it.id == id } + saved
            return id
        }

        override suspend fun update(entry: BrewEntryEntity) {
            items.value = items.value.map { if (it.id == entry.id) entry else it }
        }

        override suspend fun delete(entry: BrewEntryEntity) {
            items.value = items.value.filterNot { it.id == entry.id }
        }

        override suspend fun softDelete(id: Long, updatedAt: Long) {
            items.value = items.value.map { if (it.id == id) it.copy(isDeleted = true, updatedAt = updatedAt) else it }
        }

        override suspend fun hardDeleteById(id: Long) {
            items.value = items.value.filterNot { it.id == id }
        }

        override suspend fun setFavorite(id: Long, favorite: Boolean, updatedAt: Long) {
            items.value = items.value.map { if (it.id == id) it.copy(isFavorite = favorite, updatedAt = updatedAt) else it }
        }

        override suspend fun setDialedIn(id: Long, dialedIn: Boolean, updatedAt: Long) {
            items.value = items.value.map { if (it.id == id) it.copy(isDialedIn = dialedIn, updatedAt = updatedAt) else it }
        }

        override suspend fun resetSyncMetadata() {
            items.value = items.value.map { it.copy(lastSyncedAt = null, lastSyncedHash = null) }
        }

        override suspend fun deleteAll() {
            items.value = emptyList()
        }
    }

    private class FakeEquipmentDao : com.brewledger.app.data.EquipmentDao {
        private val items = MutableStateFlow<List<com.brewledger.app.data.EquipmentProfileEntity>>(emptyList())
        private var nextId = 1L

        override fun observeDefaultEquipment(): Flow<com.brewledger.app.data.EquipmentProfileEntity?> =
            items.map { it.firstOrNull() }

        override suspend fun getAllEquipment(): List<com.brewledger.app.data.EquipmentProfileEntity> = items.value

        override suspend fun countEquipment(): Int = items.value.size

        override suspend fun insert(profile: com.brewledger.app.data.EquipmentProfileEntity): Long {
            val id = if (profile.id == 0L) nextId++ else {
                nextId = maxOf(nextId, profile.id + 1)
                profile.id
            }
            val saved = profile.copy(id = id)
            items.value = items.value.filterNot { it.id == id } + saved
            return id
        }

        override suspend fun update(profile: com.brewledger.app.data.EquipmentProfileEntity) {
            items.value = items.value.map { if (it.id == profile.id) profile else it }
        }

        override suspend fun deleteAll() {
            items.value = emptyList()
        }
    }

    private class FakeShotProfileDao : com.brewledger.app.data.ShotProfileDao {
        private val items = MutableStateFlow<List<com.brewledger.app.data.ShotProfileEntity>>(emptyList())
        private var nextId = 1L

        override fun observeAllProfiles(): Flow<List<com.brewledger.app.data.ShotProfileEntity>> = items

        override suspend fun getAllProfiles(): List<com.brewledger.app.data.ShotProfileEntity> = items.value

        override suspend fun getByMeticulousProfileId(profileId: String): com.brewledger.app.data.ShotProfileEntity? =
            items.value.firstOrNull { it.meticulousProfileId == profileId }

        override suspend fun getByName(name: String): com.brewledger.app.data.ShotProfileEntity? =
            items.value.firstOrNull { it.name.equals(name, ignoreCase = true) }

        override suspend fun countProfiles(): Int = items.value.size

        override suspend fun insert(profile: com.brewledger.app.data.ShotProfileEntity): Long {
            val id = if (profile.id == 0L) nextId++ else {
                nextId = maxOf(nextId, profile.id + 1)
                profile.id
            }
            val saved = profile.copy(id = id)
            items.value = items.value.filterNot { it.id == id } + saved
            return id
        }

        override suspend fun update(profile: com.brewledger.app.data.ShotProfileEntity) {
            items.value = items.value.map { if (it.id == profile.id) profile else it }
        }

        override suspend fun updateSortOrder(id: Long, sortOrder: Int) {
            items.value = items.value.map { if (it.id == id) it.copy(sortOrder = sortOrder) else it }
        }

        override suspend fun delete(profile: com.brewledger.app.data.ShotProfileEntity) {
            items.value = items.value.filterNot { it.id == profile.id }
        }

        override suspend fun deleteAll() {
            items.value = emptyList()
        }
    }

    private class FakeShotTelemetryDao : com.brewledger.app.data.ShotTelemetryDao {
        private val items = MutableStateFlow<Map<Long, com.brewledger.app.data.ShotTelemetryEntity>>(emptyMap())

        override fun observeByBrewId(brewEntryId: Long): Flow<com.brewledger.app.data.ShotTelemetryEntity?> =
            items.map { it[brewEntryId] }

        override suspend fun getByBrewId(brewEntryId: Long): com.brewledger.app.data.ShotTelemetryEntity? =
            items.value[brewEntryId]

        override suspend fun getAllTelemetry(): List<com.brewledger.app.data.ShotTelemetryEntity> =
            items.value.values.toList()

        override suspend fun upsert(telemetry: com.brewledger.app.data.ShotTelemetryEntity) {
            items.value = items.value + (telemetry.brewEntryId to telemetry)
        }

        override suspend fun deleteByBrewId(brewEntryId: Long) {
            items.value = items.value - brewEntryId
        }

        override suspend fun deleteAll() {
            items.value = emptyMap()
        }
    }

    private class FakePreferencesBackupAdapter(
        var current: com.brewledger.app.backup.PreferencesBackupDto
    ) : com.brewledger.app.backup.AppPreferencesBackupAdapter {
        val restoredTipsByBeanId = mutableMapOf<Long, MutableList<com.brewledger.app.backup.NextDialInTipBackupDto>>()

        override fun exportPreferences(beanSyncUuidById: Map<Long, String>): com.brewledger.app.backup.PreferencesBackupDto =
            current

        override fun restorePreferences(
            dto: com.brewledger.app.backup.PreferencesBackupDto,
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

package com.brewledger.app.sync

import com.brewledger.app.backup.AppPreferencesBackupAdapter
import com.brewledger.app.backup.EquipmentBackupDto
import com.brewledger.app.backup.PreferencesBackupDto
import com.brewledger.app.backup.ShotProfileBackupDto
import com.brewledger.app.backup.TelemetryBackupDto
import com.brewledger.app.backup.toBackupDto
import com.brewledger.app.backup.toEntity
import com.brewledger.app.data.BrewEntryDao
import com.brewledger.app.data.BrewEntryEntity
import com.brewledger.app.data.CoffeeBeanDao
import com.brewledger.app.data.CoffeeBeanEntity
import com.brewledger.app.data.EquipmentDao
import com.brewledger.app.data.ShotProfileDao
import com.brewledger.app.data.ShotTelemetryDao
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.security.MessageDigest
import java.time.ZoneId
import java.util.Locale

data class SyncStats(
    val pushed: Int = 0,
    val pulled: Int = 0,
    val deletedRemote: Int = 0,
    val deletedLocal: Int = 0,
    val conflictsResolvedLocal: Int = 0
) {
    fun formatSummary(): String {
        val parts = mutableListOf<String>()
        if (pushed > 0) parts += "↑$pushed pushed"
        if (pulled > 0) parts += "↓$pulled pulled"
        val totalDeleted = deletedRemote + deletedLocal
        if (totalDeleted > 0) parts += "$totalDeleted removed"
        if (conflictsResolvedLocal > 0) parts += "$conflictsResolvedLocal conflict(s) kept local"
        return if (parts.isEmpty()) "Up to date" else parts.joinToString(" • ")
    }
}

sealed class SyncOutcome {
    data class Success(val stats: SyncStats, val spreadsheetUrl: String) : SyncOutcome()
    data object Disabled : SyncOutcome()
    data object ReauthRequired : SyncOutcome()
    data object SpreadsheetMissing : SyncOutcome()
    data class RetryLater(val reason: String) : SyncOutcome()
    data class PermanentError(val reason: String) : SyncOutcome()
}

/**
 * Offline-first, 3-way hash-diff two-way sync engine between Room and Google Sheets.
 *
 * Syncs `Beans Shelf` first, then `Brew Log`, then `Cadence State` (equipment, shot profiles,
 * Meticulous/filter shot telemetry graphs, and user preferences). On a brand-new phone signed
 * into the same Google account, automatically discovers the existing workbook in Google Drive
 * (via least-privilege `drive.file` scope) and performs a 100% full restoration.
 */
class SheetsSyncEngine(
    private val beanDao: CoffeeBeanDao,
    private val brewDao: BrewEntryDao,
    private val configStore: SyncConfigStore,
    private val tokenProvider: GoogleTokenProvider,
    private val sheetsApi: SheetsApi,
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val equipmentDao: EquipmentDao? = null,
    private val shotProfileDao: ShotProfileDao? = null,
    private val shotTelemetryDao: ShotTelemetryDao? = null,
    private val preferencesAdapter: AppPreferencesBackupAdapter? = null
) {
    private val mutex = Mutex()
    private val stateJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun sync(
        forceEvenIfDisabled: Boolean = false,
        skipDiscovery: Boolean = false
    ): SyncOutcome = mutex.withLock {
        val config = configStore.state.value
        if (!forceEvenIfDisabled && !config.isAutoSyncEnabled) {
            return SyncOutcome.Disabled
        }

        val isFirstSyncOnDevice = config.lastSyncedAtMillis == null

        configStore.update { it.copy(syncStatus = SyncStatus.SYNCING, lastErrorMessage = null) }

        val token = when (val auth = tokenProvider.getAccessTokenSilently()) {
            is GoogleAuthResult.Authorized -> auth.accessToken
            is GoogleAuthResult.NeedsConsent -> {
                configStore.update {
                    it.copy(
                        syncStatus = SyncStatus.REAUTH_REQUIRED,
                        lastErrorMessage = "Google authorization required. Tap Reconnect to continue syncing."
                    )
                }
                return SyncOutcome.ReauthRequired
            }
            is GoogleAuthResult.Error -> {
                if (auth.isTransient) {
                    configStore.update {
                        it.copy(syncStatus = SyncStatus.OFFLINE_QUEUED, lastErrorMessage = auth.message)
                    }
                    return SyncOutcome.RetryLater(auth.message)
                } else {
                    configStore.update {
                        it.copy(syncStatus = SyncStatus.ERROR, lastErrorMessage = auth.message)
                    }
                    return SyncOutcome.PermanentError(auth.message)
                }
            }
        }

        return try {
            val now = clockMillis()

            // 1. Ensure workbook exists (auto-discover on new phone, upgrade schema if needed, or create)
            val (spreadsheetId, spreadsheetUrl, sheetIds) = ensureWorkbook(token, config, skipDiscovery)

            // 2. Read all data tabs in a single batchGet call
            val beansRange = "'${SyncRowMapper.TAB_BEANS_SHELF}'!A2:U"
            val brewsRange = "'${SyncRowMapper.TAB_BREW_LOG}'!A2:AU"
            val hasStateTab = sheetIds.containsKey(SyncRowMapper.TAB_APP_STATE)
            val stateRange = "'${SyncRowMapper.TAB_APP_STATE}'!A2:L"
            val ranges = buildList {
                add(beansRange)
                add(brewsRange)
                if (hasStateTab) add(stateRange)
            }
            val valuesMap = sheetsApi.batchGetValues(token, spreadsheetId, ranges)
            val remoteBeanRows = valuesMap[beansRange].orEmpty()
            val remoteBrewRows = valuesMap[brewsRange].orEmpty()
            val remoteStateRows = if (hasStateTab) valuesMap[stateRange].orEmpty() else emptyList()

            // 3. Two-way sync Beans Shelf first
            val beansSheetId = sheetIds[SyncRowMapper.TAB_BEANS_SHELF] ?: BrewWorkbookBuilder.SHEET_ID_BEANS_SHELF
            val beanStats = syncBeans(token, spreadsheetId, beansSheetId, remoteBeanRows, now)

            // 4. Two-way sync Brew Log second (with freshly synced bean lookup)
            val brewsSheetId = sheetIds[SyncRowMapper.TAB_BREW_LOG] ?: BrewWorkbookBuilder.SHEET_ID_BREW_LOG
            val brewStats = syncBrews(token, spreadsheetId, brewsSheetId, remoteBrewRows, now)

            // 5. Two-way sync Cadence State third (equipment, shot profiles, telemetry graphs, preferences)
            val (stateStats, updatedStateHashes) = if (hasStateTab && hasAppStateProviders()) {
                val stateSheetId = sheetIds[SyncRowMapper.TAB_APP_STATE] ?: BrewWorkbookBuilder.SHEET_ID_APP_STATE
                syncAppState(
                    token = token,
                    spreadsheetId = spreadsheetId,
                    sheetId = stateSheetId,
                    remoteRows = remoteStateRows,
                    previousHashes = config.lastStateHashes,
                    isFirstSyncOnDevice = isFirstSyncOnDevice,
                    now = now
                )
            } else {
                SyncStats() to config.lastStateHashes
            }

            val combined = SyncStats(
                pushed = beanStats.pushed + brewStats.pushed + stateStats.pushed,
                pulled = beanStats.pulled + brewStats.pulled + stateStats.pulled,
                deletedRemote = beanStats.deletedRemote + brewStats.deletedRemote + stateStats.deletedRemote,
                deletedLocal = beanStats.deletedLocal + brewStats.deletedLocal + stateStats.deletedLocal,
                conflictsResolvedLocal = beanStats.conflictsResolvedLocal +
                    brewStats.conflictsResolvedLocal +
                    stateStats.conflictsResolvedLocal
            )

            configStore.update {
                it.copy(
                    spreadsheetId = spreadsheetId,
                    spreadsheetUrl = spreadsheetUrl,
                    lastSyncedAtMillis = now,
                    lastSyncSummary = combined.formatSummary(),
                    syncStatus = SyncStatus.IDLE,
                    lastErrorMessage = null,
                    lastStateHashes = updatedStateHashes
                )
            }
            SyncOutcome.Success(combined, spreadsheetUrl)
        } catch (e: AuthExpiredException) {
            configStore.update {
                it.copy(
                    syncStatus = SyncStatus.REAUTH_REQUIRED,
                    lastErrorMessage = e.message ?: "Google authorization expired."
                )
            }
            SyncOutcome.ReauthRequired
        } catch (e: SpreadsheetNotFoundException) {
            configStore.update {
                it.copy(
                    syncStatus = SyncStatus.SPREADSHEET_MISSING,
                    lastErrorMessage = "The linked spreadsheet was deleted or moved in Google Drive. Tap Recreate Sheet to create a new one."
                )
            }
            SyncOutcome.SpreadsheetMissing
        } catch (e: TransientSyncException) {
            configStore.update {
                it.copy(
                    syncStatus = SyncStatus.OFFLINE_QUEUED,
                    lastErrorMessage = e.message ?: "Offline — changes will sync automatically when connected."
                )
            }
            SyncOutcome.RetryLater(e.message ?: "Transient sync failure")
        } catch (e: Exception) {
            configStore.update {
                it.copy(
                    syncStatus = SyncStatus.ERROR,
                    lastErrorMessage = e.localizedMessage ?: "Unexpected sync error."
                )
            }
            SyncOutcome.PermanentError(e.localizedMessage ?: "Unexpected sync error")
        }
    }

    private fun hasAppStateProviders(): Boolean =
        equipmentDao != null || shotProfileDao != null || shotTelemetryDao != null || preferencesAdapter != null

    private suspend fun ensureWorkbook(
        token: String,
        config: SyncConfigState,
        skipDiscovery: Boolean
    ): Triple<String, String, Map<String, Int>> {
        val existingId = config.spreadsheetId
        if (!existingId.isNullOrBlank()) {
            val meta = sheetsApi.getSpreadsheetMetadata(token, existingId)
            val upgradedSheetIds = upgradeWorkbookIfNeeded(token, meta)
            val url = config.spreadsheetUrl ?: "https://docs.google.com/spreadsheets/d/$existingId"
            return Triple(existingId, url, upgradedSheetIds)
        }

        // New phone or fresh install: automatically discover existing workbook in Google Drive
        if (!skipDiscovery) {
            val discovered = sheetsApi.findExistingSpreadsheet(token, BrewWorkbookBuilder.DEFAULT_TITLE)
            if (discovered != null) {
                val meta = sheetsApi.getSpreadsheetMetadata(token, discovered.spreadsheetId)
                val upgradedSheetIds = upgradeWorkbookIfNeeded(token, meta)
                configStore.update {
                    it.copy(
                        spreadsheetId = discovered.spreadsheetId,
                        spreadsheetUrl = discovered.spreadsheetUrl,
                        spreadsheetTitle = meta.title
                    )
                }
                return Triple(discovered.spreadsheetId, discovered.spreadsheetUrl, upgradedSheetIds)
            }
        }

        val created = sheetsApi.createSpreadsheet(
            accessToken = token,
            createPayload = BrewWorkbookBuilder.buildCreateSpreadsheetPayload()
        )
        val setupRequests = BrewWorkbookBuilder.buildInitialSetupRequests(created.sheetIdsByTitle)
        sheetsApi.batchUpdate(token, created.spreadsheetId, setupRequests)

        configStore.update {
            it.copy(
                spreadsheetId = created.spreadsheetId,
                spreadsheetUrl = created.spreadsheetUrl,
                spreadsheetTitle = created.title
            )
        }
        return Triple(created.spreadsheetId, created.spreadsheetUrl, created.sheetIdsByTitle)
    }

    private suspend fun upgradeWorkbookIfNeeded(
        token: String,
        meta: SpreadsheetMetadata
    ): Map<String, Int> {
        val upgradeRequests = BrewWorkbookBuilder.buildUpgradeWorkbookRequests(meta)
        if (upgradeRequests.isEmpty()) return meta.sheetIdsByTitle

        sheetsApi.batchUpdate(token, meta.spreadsheetId, upgradeRequests)
        val updatedIds = LinkedHashMap(meta.sheetIdsByTitle)
        if (!updatedIds.containsKey(SyncRowMapper.TAB_APP_STATE)) {
            updatedIds[SyncRowMapper.TAB_APP_STATE] = BrewWorkbookBuilder.SHEET_ID_APP_STATE
        }
        return updatedIds
    }

    private data class RemoteBeanRow(
        val rowIndex0Based: Int,
        val entity: CoffeeBeanEntity,
        val hash: String,
        val hadBlankUuid: Boolean
    )

    private suspend fun syncBeans(
        token: String,
        spreadsheetId: String,
        sheetId: Int,
        remoteRows: List<List<String>>,
        now: Long
    ): SyncStats {
        val allLocalBeans = beanDao.getAllBeansIncludingDeleted()
        val allBrews = brewDao.getAllBrewsIncludingDeleted()
        val brewedBeanIds = allBrews.mapNotNull { it.coffeeBeanId }.toSet()

        val localByUuid = allLocalBeans.associateBy { it.syncUuid }
        // Used to deduplicate freshly seeded Substance catalog beans on a new phone
        val localUntouchedCatalogByNameRoaster = allLocalBeans
            .filter { it.isSubstanceCatalog && !it.isDeleted && it.lastSyncedAt == null }
            .associateBy { it.name.trim().lowercase(Locale.US) to it.roaster.trim().lowercase(Locale.US) }

        // Parse remote rows
        val remoteByUuid = LinkedHashMap<String, RemoteBeanRow>()
        remoteRows.forEachIndexed { idx, row ->
            val rawUuid = row.getOrNull(SyncRowMapper.BEAN_COL_SYNC_ID).orEmpty().trim()
            val existing = localByUuid[rawUuid]
            val parsed = SyncRowMapper.fromBeanSheetRow(row, existing, zoneId, now) ?: return@forEachIndexed
            val hash = SyncRowMapper.computeBeanHash(parsed, zoneId)
            remoteByUuid[parsed.syncUuid] = RemoteBeanRow(
                rowIndex0Based = idx + 1, // row 0 is header
                entity = parsed,
                hash = hash,
                hadBlankUuid = rawUuid.isEmpty()
            )
        }

        // Only sync custom beans + catalog beans that are on shelf, have bag weight, brewed, edited, deleted, or already in Sheet
        val eligibleLocalByUuid = allLocalBeans.filter { bean ->
            !bean.isSubstanceCatalog ||
                bean.isOnShelf ||
                bean.remainingGrams != null ||
                bean.bagWeightGrams != null ||
                bean.lastSyncedAt != null ||
                bean.isDeleted ||
                bean.id in brewedBeanIds ||
                bean.updatedAt > bean.createdAt ||
                bean.syncUuid in remoteByUuid
        }.associateBy { it.syncUuid }

        val updateRequests = mutableListOf<JsonObject>()
        val deleteRowIndices = mutableListOf<Int>()
        val beansToAppend = mutableListOf<Pair<CoffeeBeanEntity, String>>()

        val roomInserts = mutableListOf<CoffeeBeanEntity>()
        val roomUpdates = mutableListOf<CoffeeBeanEntity>()
        val roomHardDeletes = mutableListOf<Long>()

        var pushed = 0
        var pulled = 0
        var deletedRemote = 0
        var deletedLocal = 0
        var conflicts = 0

        val allUuids = LinkedHashSet<String>().apply {
            addAll(eligibleLocalByUuid.keys)
            addAll(remoteByUuid.keys)
        }

        for (uuid in allUuids) {
            val local = eligibleLocalByUuid[uuid]
            val remote = remoteByUuid[uuid]

            when {
                local != null && local.isDeleted -> {
                    if (remote != null) {
                        deleteRowIndices += remote.rowIndex0Based
                        deletedRemote++
                    }
                    roomHardDeletes += local.id
                }

                local != null && remote == null -> {
                    val localHash = SyncRowMapper.computeBeanHash(local, zoneId)
                    if (local.lastSyncedAt != null && localHash == local.lastSyncedHash) {
                        // Removed in Google Sheets while unchanged locally -> pull delete
                        roomHardDeletes += local.id
                        deletedLocal++
                    } else {
                        beansToAppend += local to localHash
                        pushed++
                    }
                }

                local == null && remote != null -> {
                    val nameKey = remote.entity.name.trim().lowercase(Locale.US) to
                        remote.entity.roaster.trim().lowercase(Locale.US)
                    val matchingCatalog = localUntouchedCatalogByNameRoaster[nameKey]
                    if (matchingCatalog != null) {
                        // Adopt the freshly seeded local catalog row instead of creating a duplicate
                        roomUpdates += remote.entity.copy(
                            id = matchingCatalog.id,
                            isSubstanceCatalog = true,
                            catalogSource = remote.entity.catalogSource.ifBlank { matchingCatalog.catalogSource },
                            lastSyncedAt = maxOf(now, remote.entity.updatedAt),
                            lastSyncedHash = remote.hash
                        )
                    } else {
                        roomInserts += remote.entity.copy(
                            lastSyncedAt = now,
                            lastSyncedHash = remote.hash
                        )
                    }
                    if (remote.hadBlankUuid) {
                        val rowNum1Based = remote.rowIndex0Based + 1
                        updateRequests += BrewWorkbookBuilder.buildUpdateRowRequest(
                            sheetId,
                            remote.rowIndex0Based,
                            SyncRowMapper.toBeanSheetCells(remote.entity, rowNum1Based, zoneId)
                        )
                    }
                    pulled++
                }

                local != null && remote != null -> {
                    val localHash = SyncRowMapper.computeBeanHash(local, zoneId)
                    val localChanged = local.lastSyncedHash == null || localHash != local.lastSyncedHash
                    val remoteChanged = local.lastSyncedHash != null && remote.hash != local.lastSyncedHash

                    when {
                        localHash == remote.hash -> {
                            if (local.lastSyncedAt == null || local.lastSyncedHash != localHash || local.updatedAt > local.lastSyncedAt) {
                                roomUpdates += local.copy(
                                    lastSyncedAt = maxOf(now, local.updatedAt),
                                    lastSyncedHash = localHash
                                )
                            }
                        }
                        localChanged && !remoteChanged -> {
                            val rowNum1Based = remote.rowIndex0Based + 1
                            updateRequests += BrewWorkbookBuilder.buildUpdateRowRequest(
                                sheetId,
                                remote.rowIndex0Based,
                                SyncRowMapper.toBeanSheetCells(local, rowNum1Based, zoneId)
                            )
                            roomUpdates += local.copy(
                                lastSyncedAt = maxOf(now, local.updatedAt),
                                lastSyncedHash = localHash
                            )
                            pushed++
                        }
                        !localChanged && remoteChanged -> {
                            roomUpdates += remote.entity.copy(
                                id = local.id,
                                lastSyncedAt = maxOf(now, remote.entity.updatedAt),
                                lastSyncedHash = remote.hash
                            )
                            pulled++
                        }
                        else -> {
                            // Simultaneous conflict: local app edit wins
                            val rowNum1Based = remote.rowIndex0Based + 1
                            updateRequests += BrewWorkbookBuilder.buildUpdateRowRequest(
                                sheetId,
                                remote.rowIndex0Based,
                                SyncRowMapper.toBeanSheetCells(local, rowNum1Based, zoneId)
                            )
                            roomUpdates += local.copy(
                                lastSyncedAt = maxOf(now, local.updatedAt),
                                lastSyncedHash = localHash
                            )
                            pushed++
                            conflicts++
                        }
                    }
                }
            }
        }

        // Batch Sheet mutations: updates first, then deletes (descending), then appends
        val batchRequests = mutableListOf<JsonObject>()
        batchRequests += updateRequests
        deleteRowIndices.sortedDescending().forEach { rowIdx ->
            batchRequests += BrewWorkbookBuilder.buildDeleteRowRequest(sheetId, rowIdx)
        }
        if (beansToAppend.isNotEmpty()) {
            val baseRowNumber = 2 + remoteRows.size - deleteRowIndices.size
            val appendCellRows = beansToAppend.mapIndexed { idx, (bean, _) ->
                SyncRowMapper.toBeanSheetCells(bean, baseRowNumber + idx, zoneId)
            }
            batchRequests += BrewWorkbookBuilder.buildAppendRowsRequest(sheetId, appendCellRows)
            beansToAppend.forEach { (bean, hash) ->
                roomUpdates += bean.copy(
                    lastSyncedAt = maxOf(now, bean.updatedAt),
                    lastSyncedHash = hash
                )
            }
        }

        if (batchRequests.isNotEmpty()) {
            sheetsApi.batchUpdate(token, spreadsheetId, batchRequests)
        }

        // Apply Room mutations only after remote write succeeds
        roomInserts.forEach { beanDao.insert(it) }
        roomUpdates.forEach { beanDao.update(it) }
        roomHardDeletes.forEach { beanDao.hardDeleteById(it) }

        return SyncStats(pushed, pulled, deletedRemote, deletedLocal, conflicts)
    }

    private data class RemoteBrewRow(
        val rowIndex0Based: Int,
        val entity: BrewEntryEntity,
        val hash: String,
        val hadBlankUuid: Boolean
    )

    private suspend fun syncBrews(
        token: String,
        spreadsheetId: String,
        sheetId: Int,
        remoteRows: List<List<String>>,
        now: Long
    ): SyncStats {
        val currentBeans = beanDao.getAllBeansIncludingDeleted().filter { !it.isDeleted }
        val beanById = currentBeans.associateBy { it.id }
        val beanBySyncUuid = currentBeans.associateBy { it.syncUuid }
        val beanByNameRoaster = currentBeans.associateBy {
            it.name.trim().lowercase(Locale.US) to it.roaster.trim().lowercase(Locale.US)
        }

        val allLocalBrews = brewDao.getAllBrewsIncludingDeleted()
        val localByUuid = allLocalBrews.associateBy { it.syncUuid }

        val remoteByUuid = LinkedHashMap<String, RemoteBrewRow>()
        remoteRows.forEachIndexed { idx, row ->
            val rawUuid = row.getOrNull(SyncRowMapper.BREW_COL_SYNC_ID).orEmpty().trim()
            val existing = localByUuid[rawUuid]
            val parsed = SyncRowMapper.fromBrewSheetRow(
                row = row,
                existingLocal = existing,
                beanBySyncUuid = beanBySyncUuid,
                beanByNameRoaster = beanByNameRoaster,
                zoneId = zoneId,
                nowMillis = now
            ) ?: return@forEachIndexed
            val hash = SyncRowMapper.computeBrewHash(parsed, zoneId)
            remoteByUuid[parsed.syncUuid] = RemoteBrewRow(
                rowIndex0Based = idx + 1,
                entity = parsed,
                hash = hash,
                hadBlankUuid = rawUuid.isEmpty()
            )
        }

        val updateRequests = mutableListOf<JsonObject>()
        val deleteRowIndices = mutableListOf<Int>()
        val brewsToAppend = mutableListOf<Pair<BrewEntryEntity, String>>()

        val roomInserts = mutableListOf<BrewEntryEntity>()
        val roomUpdates = mutableListOf<BrewEntryEntity>()
        val roomHardDeletes = mutableListOf<Long>()

        var pushed = 0
        var pulled = 0
        var deletedRemote = 0
        var deletedLocal = 0
        var conflicts = 0

        val allUuids = LinkedHashSet<String>().apply {
            addAll(localByUuid.keys)
            addAll(remoteByUuid.keys)
        }

        for (uuid in allUuids) {
            val local = localByUuid[uuid]
            val remote = remoteByUuid[uuid]

            when {
                local != null && local.isDeleted -> {
                    if (remote != null) {
                        deleteRowIndices += remote.rowIndex0Based
                        deletedRemote++
                    }
                    roomHardDeletes += local.id
                }

                local != null && remote == null -> {
                    val localHash = SyncRowMapper.computeBrewHash(local, zoneId)
                    if (local.lastSyncedAt != null && localHash == local.lastSyncedHash) {
                        // Deleted in Google Sheets while unchanged locally -> pull delete
                        roomHardDeletes += local.id
                        deletedLocal++
                    } else {
                        brewsToAppend += local to localHash
                        pushed++
                    }
                }

                local == null && remote != null -> {
                    roomInserts += remote.entity.copy(
                        lastSyncedAt = maxOf(now, remote.entity.updatedAt),
                        lastSyncedHash = remote.hash
                    )
                    if (remote.hadBlankUuid) {
                        val rowNum1Based = remote.rowIndex0Based + 1
                        val beanSyncId = remote.entity.coffeeBeanId?.let { beanById[it]?.syncUuid }.orEmpty()
                        updateRequests += BrewWorkbookBuilder.buildUpdateRowRequest(
                            sheetId,
                            remote.rowIndex0Based,
                            SyncRowMapper.toBrewSheetCells(remote.entity, rowNum1Based, beanSyncId, zoneId)
                        )
                    }
                    pulled++
                }

                local != null && remote != null -> {
                    val localHash = SyncRowMapper.computeBrewHash(local, zoneId)
                    val localChanged = local.lastSyncedHash == null || localHash != local.lastSyncedHash
                    val remoteChanged = local.lastSyncedHash != null && remote.hash != local.lastSyncedHash

                    when {
                        localHash == remote.hash -> {
                            if (local.lastSyncedAt == null || local.lastSyncedHash != localHash || local.updatedAt > local.lastSyncedAt) {
                                roomUpdates += local.copy(
                                    lastSyncedAt = maxOf(now, local.updatedAt),
                                    lastSyncedHash = localHash
                                )
                            }
                        }
                        localChanged && !remoteChanged -> {
                            val rowNum1Based = remote.rowIndex0Based + 1
                            val beanSyncId = local.coffeeBeanId?.let { beanById[it]?.syncUuid }.orEmpty()
                            updateRequests += BrewWorkbookBuilder.buildUpdateRowRequest(
                                sheetId,
                                remote.rowIndex0Based,
                                SyncRowMapper.toBrewSheetCells(local, rowNum1Based, beanSyncId, zoneId)
                            )
                            roomUpdates += local.copy(
                                lastSyncedAt = maxOf(now, local.updatedAt),
                                lastSyncedHash = localHash
                            )
                            pushed++
                        }
                        !localChanged && remoteChanged -> {
                            roomUpdates += remote.entity.copy(
                                id = local.id,
                                lastSyncedAt = maxOf(now, remote.entity.updatedAt),
                                lastSyncedHash = remote.hash
                            )
                            pulled++
                        }
                        else -> {
                            // Simultaneous conflict: local app edit wins
                            val rowNum1Based = remote.rowIndex0Based + 1
                            val beanSyncId = local.coffeeBeanId?.let { beanById[it]?.syncUuid }.orEmpty()
                            updateRequests += BrewWorkbookBuilder.buildUpdateRowRequest(
                                sheetId,
                                remote.rowIndex0Based,
                                SyncRowMapper.toBrewSheetCells(local, rowNum1Based, beanSyncId, zoneId)
                            )
                            roomUpdates += local.copy(
                                lastSyncedAt = maxOf(now, local.updatedAt),
                                lastSyncedHash = localHash
                            )
                            pushed++
                            conflicts++
                        }
                    }
                }
            }
        }

        val batchRequests = mutableListOf<JsonObject>()
        batchRequests += updateRequests
        deleteRowIndices.sortedDescending().forEach { rowIdx ->
            batchRequests += BrewWorkbookBuilder.buildDeleteRowRequest(sheetId, rowIdx)
        }
        if (brewsToAppend.isNotEmpty()) {
            val baseRowNumber = 2 + remoteRows.size - deleteRowIndices.size
            val appendCellRows = brewsToAppend.mapIndexed { idx, (brew, _) ->
                val beanSyncId = brew.coffeeBeanId?.let { beanById[it]?.syncUuid }.orEmpty()
                SyncRowMapper.toBrewSheetCells(brew, baseRowNumber + idx, beanSyncId, zoneId)
            }
            batchRequests += BrewWorkbookBuilder.buildAppendRowsRequest(sheetId, appendCellRows)
            brewsToAppend.forEach { (brew, hash) ->
                roomUpdates += brew.copy(
                    lastSyncedAt = maxOf(now, brew.updatedAt),
                    lastSyncedHash = hash
                )
            }
        }

        if (batchRequests.isNotEmpty()) {
            sheetsApi.batchUpdate(token, spreadsheetId, batchRequests)
        }

        roomInserts.forEach { brewDao.insert(it) }
        roomUpdates.forEach { brewDao.update(it) }
        roomHardDeletes.forEach { brewDao.hardDeleteById(it) }

        return SyncStats(pushed, pulled, deletedRemote, deletedLocal, conflicts)
    }

    // ---- Cadence State Tab Sync (Equipment, Shot Profiles, Telemetry Graphs, Preferences) ----

    private data class RemoteStateRow(
        val rowIndex0Based: Int,
        val type: String,
        val key: String,
        val hash: String,
        val payload: String
    )

    private suspend fun syncAppState(
        token: String,
        spreadsheetId: String,
        sheetId: Int,
        remoteRows: List<List<String>>,
        previousHashes: Map<String, String>,
        isFirstSyncOnDevice: Boolean,
        now: Long
    ): Pair<SyncStats, Map<String, String>> {
        val remoteByTypeKey = LinkedHashMap<String, RemoteStateRow>()
        remoteRows.forEachIndexed { idx, row ->
            val type = row.getOrNull(0).orEmpty().trim()
            val key = row.getOrNull(1).orEmpty().trim()
            if (type.isEmpty() || key.isEmpty()) return@forEachIndexed
            val payload = (4 until SyncRowMapper.APP_STATE_HEADERS.size)
                .joinToString("") { col -> row.getOrNull(col).orEmpty() }
            val hash = row.getOrNull(3).orEmpty().trim().ifEmpty { sha256(payload) }
            remoteByTypeKey["$type:$key"] = RemoteStateRow(
                rowIndex0Based = idx + 1,
                type = type,
                key = key,
                hash = hash,
                payload = payload
            )
        }

        val updateRequests = mutableListOf<JsonObject>()
        val deleteRowIndices = mutableListOf<Int>()
        val appendRows = mutableListOf<List<SheetCell>>()
        val nextHashes = LinkedHashMap(previousHashes)

        var pushed = 0
        var pulled = 0
        var deletedRemote = 0

        fun queueUpsert(type: String, key: String, payload: String, hash: String, existingRemote: RemoteStateRow?) {
            val cells = buildStateCells(type, key, now, hash, payload)
            if (existingRemote != null) {
                updateRequests += BrewWorkbookBuilder.buildUpdateRowRequest(
                    sheetId,
                    existingRemote.rowIndex0Based,
                    cells
                )
            } else {
                appendRows += cells
            }
            nextHashes["$type:$key"] = hash
            pushed++
        }

        // 1. Equipment profiles
        if (equipmentDao != null) {
            val stateId = "$STATE_TYPE_EQUIPMENT:$STATE_KEY_DEFAULT"
            val remote = remoteByTypeKey[stateId]
            val localList = equipmentDao.getAllEquipment().map { it.toBackupDto() }
            val localPayload = stateJson.encodeToString(localList)
            val localHash = sha256(localPayload)
            val lastHash = previousHashes[stateId]

            val shouldPullRemote = remote != null && (
                isFirstSyncOnDevice ||
                    (lastHash != null && localHash == lastHash && remote.hash != lastHash)
                )

            if (shouldPullRemote) {
                val restored = runCatching {
                    stateJson.decodeFromString<List<EquipmentBackupDto>>(remote!!.payload)
                }.getOrNull()
                if (!restored.isNullOrEmpty()) {
                    equipmentDao.deleteAll()
                    restored.forEach { equipmentDao.insert(it.toEntity()) }
                    nextHashes[stateId] = remote!!.hash
                    pulled++
                }
            } else if (localList.isNotEmpty() && (remote == null || localHash != remote.hash)) {
                queueUpsert(STATE_TYPE_EQUIPMENT, STATE_KEY_DEFAULT, localPayload, localHash, remote)
            } else if (remote != null) {
                nextHashes[stateId] = remote.hash
            }
        }

        // 2. Shot profiles (custom profiles, order, and Meticulous profiles)
        if (shotProfileDao != null) {
            val stateId = "$STATE_TYPE_SHOT_PROFILES:$STATE_KEY_ALL"
            val remote = remoteByTypeKey[stateId]
            val localList = shotProfileDao.getAllProfiles().map { it.toBackupDto() }
            val localPayload = stateJson.encodeToString(localList)
            val localHash = sha256(localPayload)
            val lastHash = previousHashes[stateId]

            val shouldPullRemote = remote != null && (
                isFirstSyncOnDevice ||
                    (lastHash != null && localHash == lastHash && remote.hash != lastHash)
                )

            if (shouldPullRemote) {
                val restored = runCatching {
                    stateJson.decodeFromString<List<ShotProfileBackupDto>>(remote!!.payload)
                }.getOrNull()
                if (!restored.isNullOrEmpty()) {
                    shotProfileDao.deleteAll()
                    restored.forEach { shotProfileDao.insert(it.toEntity()) }
                    nextHashes[stateId] = remote!!.hash
                    pulled++
                }
            } else if (localList.isNotEmpty() && (remote == null || localHash != remote.hash)) {
                queueUpsert(STATE_TYPE_SHOT_PROFILES, STATE_KEY_ALL, localPayload, localHash, remote)
            } else if (remote != null) {
                nextHashes[stateId] = remote.hash
            }
        }

        // 3. User preferences (pour schedule, dial-in tips, alerts, language, brew mode, Meticulous config)
        if (preferencesAdapter != null) {
            val stateId = "$STATE_TYPE_PREFERENCES:$STATE_KEY_APP_PREFS"
            val remote = remoteByTypeKey[stateId]
            val currentBeans = beanDao.getAllBeansIncludingDeleted().filter { !it.isDeleted }
            val beanSyncUuidById = currentBeans.associate { it.id to it.syncUuid }
            val beanIdBySyncUuid = currentBeans.associate { it.syncUuid to it.id }

            val localDto = preferencesAdapter.exportPreferences(beanSyncUuidById)
            val localPayload = stateJson.encodeToString(localDto)
            val localHash = sha256(localPayload)
            val lastHash = previousHashes[stateId]

            val shouldPullRemote = remote != null && (
                isFirstSyncOnDevice ||
                    (lastHash != null && localHash == lastHash && remote.hash != lastHash)
                )

            if (shouldPullRemote) {
                val restored = runCatching {
                    stateJson.decodeFromString<PreferencesBackupDto>(remote!!.payload)
                }.getOrNull()
                if (restored != null) {
                    preferencesAdapter.restorePreferences(
                        dto = restored,
                        beanIdBySyncUuid = beanIdBySyncUuid,
                        replaceExisting = isFirstSyncOnDevice
                    )
                    nextHashes[stateId] = remote!!.hash
                    pulled++
                }
            } else if (remote == null || localHash != remote.hash) {
                queueUpsert(STATE_TYPE_PREFERENCES, STATE_KEY_APP_PREFS, localPayload, localHash, remote)
            } else {
                nextHashes[stateId] = remote.hash
            }
        }

        // 4. Shot telemetry graphs (keyed per brewSyncUuid, chunked across cells for large curves)
        if (shotTelemetryDao != null) {
            val currentBrews = brewDao.getAllBrewsIncludingDeleted().filter { !it.isDeleted }
            val brewSyncUuidById = currentBrews.associate { it.id to it.syncUuid }
            val brewIdBySyncUuid = currentBrews.associate { it.syncUuid to it.id }

            val localTelemetryByBrewUuid = shotTelemetryDao.getAllTelemetry().mapNotNull { t ->
                val uuid = brewSyncUuidById[t.brewEntryId] ?: return@mapNotNull null
                uuid to t.toBackupDto(uuid)
            }.toMap()

            val remoteTelemetryByBrewUuid = remoteByTypeKey.values
                .filter { it.type == STATE_TYPE_TELEMETRY }
                .associateBy { it.key }

            val allTelemetryBrewUuids = LinkedHashSet<String>().apply {
                addAll(localTelemetryByBrewUuid.keys)
                addAll(remoteTelemetryByBrewUuid.keys)
            }

            for (brewUuid in allTelemetryBrewUuids) {
                val localDto = localTelemetryByBrewUuid[brewUuid]
                val remote = remoteTelemetryByBrewUuid[brewUuid]
                val localBrewId = brewIdBySyncUuid[brewUuid]
                val stateId = "$STATE_TYPE_TELEMETRY:$brewUuid"

                when {
                    localBrewId == null -> {
                        // Brew was deleted -> clean up orphaned remote telemetry row
                        if (remote != null) {
                            deleteRowIndices += remote.rowIndex0Based
                            nextHashes.remove(stateId)
                            deletedRemote++
                        }
                    }
                    localDto != null && remote == null -> {
                        val payload = stateJson.encodeToString(localDto)
                        val hash = sha256(payload)
                        queueUpsert(STATE_TYPE_TELEMETRY, brewUuid, payload, hash, null)
                    }
                    localDto == null && remote != null -> {
                        val restored = runCatching {
                            stateJson.decodeFromString<TelemetryBackupDto>(remote.payload)
                        }.getOrNull()
                        if (restored != null) {
                            shotTelemetryDao.upsert(restored.toEntity(brewEntryId = localBrewId))
                            nextHashes[stateId] = remote.hash
                            pulled++
                        }
                    }
                    localDto != null && remote != null -> {
                        val payload = stateJson.encodeToString(localDto)
                        val hash = sha256(payload)
                        if (hash != remote.hash) {
                            queueUpsert(STATE_TYPE_TELEMETRY, brewUuid, payload, hash, remote)
                        } else {
                            nextHashes[stateId] = hash
                        }
                    }
                }
            }
        }

        val batchRequests = mutableListOf<JsonObject>()
        batchRequests += updateRequests
        deleteRowIndices.sortedDescending().forEach { rowIdx ->
            batchRequests += BrewWorkbookBuilder.buildDeleteRowRequest(sheetId, rowIdx)
        }
        if (appendRows.isNotEmpty()) {
            batchRequests += BrewWorkbookBuilder.buildAppendRowsRequest(sheetId, appendRows)
        }
        if (batchRequests.isNotEmpty()) {
            sheetsApi.batchUpdate(token, spreadsheetId, batchRequests)
        }

        return SyncStats(
            pushed = pushed,
            pulled = pulled,
            deletedRemote = deletedRemote
        ) to nextHashes
    }

    private fun buildStateCells(
        type: String,
        key: String,
        updatedAtMillis: Long,
        hash: String,
        payload: String
    ): List<SheetCell> {
        val maxChunks = SyncRowMapper.APP_STATE_HEADERS.size - 4 // 8 cells * 40,000 chars = 320 KB per row
        val chunks = payload.chunked(CELL_CHUNK_SIZE).take(maxChunks)
        val cells = mutableListOf<SheetCell>(
            SheetCell.Str(type),
            SheetCell.Str(key),
            SheetCell.Str(updatedAtMillis.toString()),
            SheetCell.Str(hash)
        )
        for (i in 0 until maxChunks) {
            val chunk = chunks.getOrNull(i)
            cells += if (chunk != null) SheetCell.Str(chunk) else SheetCell.Empty
        }
        return cells
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val STATE_TYPE_EQUIPMENT = "EQUIPMENT"
        private const val STATE_TYPE_SHOT_PROFILES = "SHOT_PROFILES"
        private const val STATE_TYPE_PREFERENCES = "PREFERENCES"
        private const val STATE_TYPE_TELEMETRY = "TELEMETRY"

        private const val STATE_KEY_DEFAULT = "default"
        private const val STATE_KEY_ALL = "all"
        private const val STATE_KEY_APP_PREFS = "app_prefs"

        // Google Sheets caps individual cell strings at 50,000 chars; 40,000 leaves comfortable headroom.
        private const val CELL_CHUNK_SIZE = 40_000
    }
}

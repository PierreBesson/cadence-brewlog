package com.brewledger.app.backup

import com.brewledger.app.data.BrewEntryDao
import com.brewledger.app.data.BrewMath
import com.brewledger.app.data.CoffeeBeanDao
import com.brewledger.app.data.EquipmentDao
import com.brewledger.app.data.ShotProfileDao
import com.brewledger.app.data.ShotTelemetryDao
import com.brewledger.app.sync.SheetCell
import com.brewledger.app.sync.SyncRowMapper
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

data class RestoreStats(
    val beansRestored: Int = 0,
    val brewsRestored: Int = 0,
    val telemetryRestored: Int = 0,
    val equipmentRestored: Int = 0,
    val profilesRestored: Int = 0,
    val preferencesRestored: Boolean = false
)

data class CsvImportStats(
    val brewsImported: Int = 0,
    val brewsUpdated: Int = 0,
    val rowsSkipped: Int = 0
)

/**
 * Full-fidelity local JSON backup/restore and RFC 4180 CSV export/import manager.
 *
 * - JSON backup captures 100% of app data: beans (shelf/catalog/bag weights), brews,
 *   Meticulous & filter telemetry graphs, equipment, shot profiles, and preferences.
 * - CSV export uses UTF-8 BOM and RFC 4180 escaping so Excel, Numbers, and Google Sheets
 *   open accented French/Chinese tasting notes cleanly.
 */
class LocalBackupManager(
    private val beanDao: CoffeeBeanDao,
    private val brewDao: BrewEntryDao,
    private val equipmentDao: EquipmentDao,
    private val shotProfileDao: ShotProfileDao,
    private val shotTelemetryDao: ShotTelemetryDao,
    private val preferencesAdapter: AppPreferencesBackupAdapter? = null,
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
    private val onDataMutated: () -> Unit = {}
) {
    private val prettyJson = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun exportJson(appVersion: String = ""): String {
        val beans = beanDao.getAllBeansIncludingDeleted().filter { !it.isDeleted }
        val beanSyncUuidById = beans.associate { it.id to it.syncUuid }

        val brews = brewDao.getAllBrewsIncludingDeleted().filter { !it.isDeleted }
        val brewSyncUuidById = brews.associate { it.id to it.syncUuid }

        val telemetry = shotTelemetryDao.getAllTelemetry().mapNotNull { t ->
            val brewUuid = brewSyncUuidById[t.brewEntryId] ?: return@mapNotNull null
            t.toBackupDto(brewUuid)
        }
        val equipment = equipmentDao.getAllEquipment().map { it.toBackupDto() }
        val profiles = shotProfileDao.getAllProfiles().map { it.toBackupDto() }
        val prefs = preferencesAdapter?.exportPreferences(beanSyncUuidById)

        val snapshot = AppBackupSnapshot(
            schemaVersion = AppBackupSnapshot.CURRENT_SCHEMA_VERSION,
            appName = "Cadence",
            appVersion = appVersion,
            exportedAtMillis = clockMillis(),
            beans = beans.map { it.toBackupDto() },
            brews = brews.map { b -> b.toBackupDto(b.coffeeBeanId?.let { beanSyncUuidById[it] }) },
            telemetry = telemetry,
            equipment = equipment,
            shotProfiles = profiles,
            preferences = prefs
        )
        return prettyJson.encodeToString(snapshot)
    }

    fun parseJsonBackup(rawJson: String): Result<AppBackupSnapshot> {
        val trimmed = rawJson.trimStart('\uFEFF').trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Backup file is empty."))
        }
        return runCatching {
            val snapshot = lenientJson.decodeFromString<AppBackupSnapshot>(trimmed)
            if (snapshot.schemaVersion <= 0) {
                throw IllegalArgumentException("Invalid backup schema version.")
            }
            snapshot
        }
    }

    suspend fun restoreJsonBackup(
        snapshot: AppBackupSnapshot,
        replaceExisting: Boolean
    ): RestoreStats {
        val now = clockMillis()

        if (replaceExisting) {
            shotTelemetryDao.deleteAll()
            brewDao.deleteAll()
            beanDao.deleteAll()
            if (snapshot.equipment.isNotEmpty()) {
                equipmentDao.deleteAll()
            }
            if (snapshot.shotProfiles.isNotEmpty()) {
                shotProfileDao.deleteAll()
            }
        }

        // 1. Restore beans (match by syncUuid, or by (name, roaster) for Substance catalog beans to avoid duplicates)
        val existingBeans = beanDao.getAllBeansIncludingDeleted()
        val existingBeanByUuid = existingBeans.associateBy { it.syncUuid }.toMutableMap()
        val existingCatalogByNameRoaster = existingBeans
            .filter { it.isSubstanceCatalog }
            .associateBy { it.name.trim().lowercase(Locale.US) to it.roaster.trim().lowercase(Locale.US) }
            .toMutableMap()

        var beansRestored = 0
        val beanIdBySyncUuid = HashMap<String, Long>()
        existingBeans.filter { !it.isDeleted }.forEach { beanIdBySyncUuid[it.syncUuid] = it.id }

        for (dto in snapshot.beans) {
            val match = existingBeanByUuid[dto.syncUuid]
                ?: if (dto.isSubstanceCatalog) {
                    existingCatalogByNameRoaster[dto.name.trim().lowercase(Locale.US) to dto.roaster.trim().lowercase(Locale.US)]
                } else {
                    null
                }
            val entity = dto.toEntity(existingId = match?.id ?: 0L, nowMillis = now)
            val savedId = if (match != null) {
                beanDao.update(entity)
                match.id
            } else {
                beanDao.insert(entity)
            }
            val saved = entity.copy(id = savedId)
            existingBeanByUuid[saved.syncUuid] = saved
            beanIdBySyncUuid[saved.syncUuid] = savedId
            beansRestored++
        }

        val allBeansAfter = beanDao.getAllBeansIncludingDeleted().filter { !it.isDeleted }
        val beanByNameRoaster = allBeansAfter.associateBy {
            it.name.trim().lowercase(Locale.US) to it.roaster.trim().lowercase(Locale.US)
        }

        // 2. Restore brews (match by syncUuid, or by meticulousShotId if present)
        val existingBrews = brewDao.getAllBrewsIncludingDeleted()
        val existingBrewByUuid = existingBrews.associateBy { it.syncUuid }.toMutableMap()
        val existingBrewByMeticulousId = existingBrews
            .filter { !it.meticulousShotId.isNullOrBlank() }
            .associateBy { it.meticulousShotId!! }
            .toMutableMap()

        var brewsRestored = 0
        val brewIdBySyncUuid = HashMap<String, Long>()
        existingBrews.filter { !it.isDeleted }.forEach { brewIdBySyncUuid[it.syncUuid] = it.id }

        for (dto in snapshot.brews) {
            val resolvedBeanId = dto.beanSyncUuid?.let { beanIdBySyncUuid[it] }
                ?: beanByNameRoaster[dto.coffeeNameSnapshot.trim().lowercase(Locale.US) to dto.roasterSnapshot.trim().lowercase(Locale.US)]?.id
            val match = existingBrewByUuid[dto.syncUuid]
                ?: dto.meticulousShotId?.takeIf { it.isNotBlank() }?.let { existingBrewByMeticulousId[it] }
            val entity = dto.toEntity(
                existingId = match?.id ?: 0L,
                resolvedBeanId = resolvedBeanId,
                nowMillis = now
            )
            val savedId = if (match != null) {
                brewDao.update(entity)
                match.id
            } else {
                brewDao.insert(entity)
            }
            val saved = entity.copy(id = savedId)
            existingBrewByUuid[saved.syncUuid] = saved
            brewIdBySyncUuid[saved.syncUuid] = savedId
            brewsRestored++
        }

        // 3. Restore shot telemetry graphs
        var telemetryRestored = 0
        for (dto in snapshot.telemetry) {
            val brewId = brewIdBySyncUuid[dto.brewSyncUuid] ?: continue
            shotTelemetryDao.upsert(dto.toEntity(brewEntryId = brewId))
            telemetryRestored++
        }

        // 4. Restore equipment profiles
        var equipmentRestored = 0
        if (snapshot.equipment.isNotEmpty()) {
            val currentEquipment = equipmentDao.getAllEquipment()
            snapshot.equipment.forEachIndexed { idx, dto ->
                val existing = currentEquipment.getOrNull(idx)
                val entity = dto.toEntity(existingId = existing?.id ?: 0L)
                if (existing != null) {
                    equipmentDao.update(entity)
                } else {
                    equipmentDao.insert(entity)
                }
                equipmentRestored++
            }
        }

        // 5. Restore shot profiles
        var profilesRestored = 0
        if (snapshot.shotProfiles.isNotEmpty()) {
            val currentProfiles = shotProfileDao.getAllProfiles()
            val byKey = currentProfiles.associateBy { it.profileKey }
            val byMeticulousId = currentProfiles
                .filter { !it.meticulousProfileId.isNullOrBlank() }
                .associateBy { it.meticulousProfileId!! }
            for (dto in snapshot.shotProfiles) {
                val existing = byKey[dto.profileKey]
                    ?: dto.meticulousProfileId?.takeIf { it.isNotBlank() }?.let { byMeticulousId[it] }
                val entity = dto.toEntity(existingId = existing?.id ?: 0L)
                if (existing != null) {
                    shotProfileDao.update(entity)
                } else {
                    shotProfileDao.insert(entity)
                }
                profilesRestored++
            }
        }

        // 6. Restore preferences
        val prefsRestored = if (snapshot.preferences != null && preferencesAdapter != null) {
            preferencesAdapter.restorePreferences(
                dto = snapshot.preferences,
                beanIdBySyncUuid = beanIdBySyncUuid,
                replaceExisting = replaceExisting
            )
            true
        } else {
            false
        }

        onDataMutated()

        return RestoreStats(
            beansRestored = beansRestored,
            brewsRestored = brewsRestored,
            telemetryRestored = telemetryRestored,
            equipmentRestored = equipmentRestored,
            profilesRestored = profilesRestored,
            preferencesRestored = prefsRestored
        )
    }

    // ---- CSV Export ----

    suspend fun exportBrewsCsv(zoneId: ZoneId = ZoneId.systemDefault()): String {
        val beans = beanDao.getAllBeansIncludingDeleted().filter { !it.isDeleted }
        val beanSyncUuidById = beans.associate { it.id to it.syncUuid }
        val brews = brewDao.getAllBrewsIncludingDeleted()
            .filter { !it.isDeleted }
            .sortedByDescending { it.createdAt }

        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.appendLine(formatCsvRow(SyncRowMapper.BREW_HEADERS))

        brews.forEachIndexed { idx, brew ->
            val beanSyncUuid = brew.coffeeBeanId?.let { beanSyncUuidById[it] }.orEmpty()
            val cells = SyncRowMapper.toBrewSheetCells(brew, idx + 2, beanSyncUuid, zoneId)
            val ratio = if (brew.doseGrams > 0.0) {
                String.format(Locale.US, "%.2f", brew.yieldGrams / brew.doseGrams)
            } else ""
            val flow = if (brew.timeSeconds > 0.0) {
                String.format(Locale.US, "%.2f", brew.yieldGrams / brew.timeSeconds)
            } else ""
            val scores = listOf(brew.sweetness, brew.clarity, brew.acidity, brew.body).filter { it > 0 }
            val avgScore = if (scores.isNotEmpty()) {
                String.format(Locale.US, "%.2f", scores.average())
            } else ""

            val values = cells.mapIndexed { colIdx, cell ->
                when (colIdx) {
                    12 -> ratio
                    15 -> flow
                    25 -> avgScore
                    else -> sheetCellToCsvString(cell)
                }
            }
            sb.appendLine(formatCsvRow(values))
        }
        return sb.toString()
    }

    suspend fun exportBeansCsv(zoneId: ZoneId = ZoneId.systemDefault()): String {
        val beans = beanDao.getAllBeansIncludingDeleted()
            .filter { !it.isDeleted }
            .sortedByDescending { it.isOnShelf }
        val brews = brewDao.getAllBrewsIncludingDeleted().filter { !it.isDeleted }
        val brewCountByBeanId = brews.groupingBy { it.coffeeBeanId }.eachCount()
        val today = Instant.ofEpochMilli(clockMillis()).atZone(zoneId).toLocalDate()

        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.appendLine(formatCsvRow(SyncRowMapper.BEAN_HEADERS))

        beans.forEachIndexed { idx, bean ->
            val cells = SyncRowMapper.toBeanSheetCells(bean, idx + 2, zoneId)
            val daysOffRoast = bean.roastDateEpochMillis?.let { roastMs ->
                val roastDate = Instant.ofEpochMilli(roastMs).atZone(zoneId).toLocalDate()
                val endDate = if (bean.storageState == "FROZEN" && bean.frozenDateEpochMillis != null) {
                    Instant.ofEpochMilli(bean.frozenDateEpochMillis).atZone(zoneId).toLocalDate()
                } else {
                    today
                }
                ChronoUnit.DAYS.between(roastDate, endDate).coerceAtLeast(0).toString()
            }.orEmpty()
            val brewCount = (brewCountByBeanId[bean.id] ?: 0).toString()

            val values = cells.mapIndexed { colIdx, cell ->
                when (colIdx) {
                    10 -> daysOffRoast
                    11 -> brewCount
                    else -> sheetCellToCsvString(cell)
                }
            }
            sb.appendLine(formatCsvRow(values))
        }
        return sb.toString()
    }

    // ---- CSV Import (Brew Log) ----

    suspend fun importBrewsCsv(
        rawCsv: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Result<CsvImportStats> {
        val cleaned = rawCsv.trimStart('\uFEFF')
        if (cleaned.isBlank()) {
            return Result.failure(IllegalArgumentException("CSV file is empty."))
        }
        return runCatching {
            val delimiter = detectCsvDelimiter(cleaned)
            val rows = parseCsvRows(cleaned, delimiter)
            if (rows.size < 2) {
                throw IllegalArgumentException("CSV file has no data rows.")
            }

            val headers = rows.first().map { it.trim() }
            val headerIndexByLower = headers.withIndex().associate { (i, h) ->
                h.lowercase(Locale.US) to i
            }
            val useHeaderMapping = headerIndexByLower.containsKey("coffee") ||
                headerIndexByLower.containsKey("date")

            val beans = beanDao.getAllBeansIncludingDeleted().filter { !it.isDeleted }
            val beanBySyncUuid = beans.associateBy { it.syncUuid }
            val beanByNameRoaster = beans.associateBy {
                it.name.trim().lowercase(Locale.US) to it.roaster.trim().lowercase(Locale.US)
            }
            val existingByUuid = brewDao.getAllBrewsIncludingDeleted().associateBy { it.syncUuid }
            val now = clockMillis()

            var imported = 0
            var updated = 0
            var skipped = 0

            for (rawRow in rows.drop(1)) {
                if (rawRow.all { it.isBlank() }) {
                    skipped++
                    continue
                }
                val canonicalRow = if (useHeaderMapping) {
                    SyncRowMapper.BREW_HEADERS.mapIndexed { canonicalIdx, headerName ->
                        val srcIdx = headerIndexByLower[headerName.lowercase(Locale.US)]
                        if (srcIdx != null) rawRow.getOrNull(srcIdx).orEmpty()
                        else rawRow.getOrNull(canonicalIdx).orEmpty()
                    }
                } else {
                    rawRow
                }

                val rawSyncUuid = canonicalRow.getOrNull(SyncRowMapper.BREW_COL_SYNC_ID).orEmpty().trim()
                val existing = existingByUuid[rawSyncUuid]
                val parsed = SyncRowMapper.fromBrewSheetRow(
                    row = canonicalRow,
                    existingLocal = existing,
                    beanBySyncUuid = beanBySyncUuid,
                    beanByNameRoaster = beanByNameRoaster,
                    zoneId = zoneId,
                    nowMillis = now
                )
                if (parsed == null) {
                    skipped++
                    continue
                }
                if (existing != null) {
                    brewDao.update(parsed.copy(id = existing.id))
                    updated++
                } else {
                    brewDao.insert(parsed)
                    imported++
                }
            }

            if (imported > 0 || updated > 0) {
                onDataMutated()
            }
            CsvImportStats(brewsImported = imported, brewsUpdated = updated, rowsSkipped = skipped)
        }
    }

    companion object {
        private const val UTF8_BOM = "\uFEFF"

        fun formatCsvRow(values: List<String>): String =
            values.joinToString(",") { escapeCsvField(it) }

        fun escapeCsvField(value: String): String {
            val needsQuotes = value.contains(',') ||
                value.contains('"') ||
                value.contains('\n') ||
                value.contains('\r')
            return if (needsQuotes) {
                "\"${value.replace("\"", "\"\"")}\""
            } else {
                value
            }
        }

        private fun sheetCellToCsvString(cell: SheetCell): String = when (cell) {
            is SheetCell.Str -> cell.value
            is SheetCell.Num -> {
                if (cell.value % 1.0 == 0.0) cell.value.toLong().toString()
                else String.format(Locale.US, "%.2f", cell.value).trimEnd('0').trimEnd('.')
            }
            is SheetCell.Bool -> if (cell.value) "TRUE" else "FALSE"
            is SheetCell.Formula -> ""
            SheetCell.Empty -> ""
        }

        fun detectCsvDelimiter(content: String): Char {
            val firstLine = content.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
            val commas = firstLine.count { it == ',' }
            val semicolons = firstLine.count { it == ';' }
            return if (semicolons > commas) ';' else ','
        }

        /**
         * RFC 4180 compliant CSV parser supporting quoted fields, escaped quotes (`""`),
         * and embedded newlines.
         */
        fun parseCsvRows(content: String, delimiter: Char = ','): List<List<String>> {
            val rows = mutableListOf<List<String>>()
            var currentRow = mutableListOf<String>()
            val field = StringBuilder()
            var inQuotes = false
            var i = 0
            val len = content.length

            while (i < len) {
                val c = content[i]
                if (inQuotes) {
                    if (c == '"') {
                        if (i + 1 < len && content[i + 1] == '"') {
                            field.append('"')
                            i += 2
                        } else {
                            inQuotes = false
                            i++
                        }
                    } else {
                        field.append(c)
                        i++
                    }
                } else {
                    when (c) {
                        '"' -> {
                            inQuotes = true
                            i++
                        }
                        delimiter -> {
                            currentRow.add(field.toString())
                            field.clear()
                            i++
                        }
                        '\r' -> {
                            currentRow.add(field.toString())
                            field.clear()
                            rows.add(currentRow)
                            currentRow = mutableListOf()
                            i += if (i + 1 < len && content[i + 1] == '\n') 2 else 1
                        }
                        '\n' -> {
                            currentRow.add(field.toString())
                            field.clear()
                            rows.add(currentRow)
                            currentRow = mutableListOf()
                            i++
                        }
                        else -> {
                            field.append(c)
                            i++
                        }
                    }
                }
            }
            if (field.isNotEmpty() || currentRow.isNotEmpty()) {
                currentRow.add(field.toString())
                rows.add(currentRow)
            }
            return rows
        }
    }
}

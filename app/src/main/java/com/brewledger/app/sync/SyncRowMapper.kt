package com.brewledger.app.sync

import com.brewledger.app.data.BeanStorageState
import com.brewledger.app.data.BrewEntryEntity
import com.brewledger.app.data.BrewLocationType
import com.brewledger.app.data.BrewMath
import com.brewledger.app.data.BrewMode
import com.brewledger.app.data.CoffeeBeanEntity
import com.brewledger.app.data.DrinkType
import com.brewledger.app.data.ExtractionLevel
import com.brewledger.app.data.MilkType
import com.brewledger.app.data.PressureProfile
import com.brewledger.app.data.RoastLevel
import com.brewledger.app.data.ShotStyle
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Typed cell value for Google Sheets `CellData.userEnteredValue`.
 * Using explicit `Str` vs `Formula` eliminates spreadsheet formula injection:
 * user text beginning with `=`, `+`, `-`, or `@` is always written as `stringValue`.
 */
sealed class SheetCell {
    data class Str(val value: String) : SheetCell()
    data class Num(val value: Double) : SheetCell()
    data class Bool(val value: Boolean) : SheetCell()
    data class Formula(val formula: String) : SheetCell()
    data object Empty : SheetCell()

    fun toCellDataJson(): JsonObject = buildJsonObject {
        when (this@SheetCell) {
            is Str -> put("userEnteredValue", buildJsonObject { put("stringValue", value) })
            is Num -> put("userEnteredValue", buildJsonObject { put("numberValue", value) })
            is Bool -> put("userEnteredValue", buildJsonObject { put("boolValue", value) })
            is Formula -> put("userEnteredValue", buildJsonObject { put("formulaValue", formula) })
            Empty -> put("userEnteredValue", buildJsonObject {})
        }
    }
}

object SyncRowMapper {
    const val TAB_DASHBOARD = "Dashboard"
    const val TAB_EXPLORER = "Dial-In Explorer"
    const val TAB_BREW_LOG = "Brew Log"
    const val TAB_BEANS_SHELF = "Beans Shelf"
    const val TAB_APP_STATE = "Cadence State"

    val APP_STATE_HEADERS = listOf(
        "Type",
        "Key",
        "Updated At",
        "Hash",
        "Payload",
        "Chunk 2",
        "Chunk 3",
        "Chunk 4",
        "Chunk 5",
        "Chunk 6",
        "Chunk 7",
        "Chunk 8"
    )

    val BREW_HEADERS = listOf(
        "Date",
        "Time",
        "Coffee",
        "Roaster",
        "Method",
        "Shot Style / Dripper",
        "Pressure / Paper",
        "Drink",
        "Milk",
        "Grind",
        "Dose (g)",
        "Yield (g)",
        "Ratio (1:X)",
        "Bloom / PI (s)",
        "Time (s)",
        "Flow (g/s)",
        "Temp (°C)",
        "Pours",
        "Frozen Dose",
        "Puck Prep",
        "Extraction",
        "Sweetness",
        "Clarity",
        "Acidity",
        "Body",
        "Avg Score",
        "TDS (%)",
        "EY (%)",
        "Dialed In",
        "Favorite",
        "Dry Aroma",
        "Tasting Notes",
        "Cooled Notes",
        "Machine",
        "Grinder",
        "Basket",
        "Water",
        "Sync ID",
        "Bean Sync ID",
        // Extended full-fidelity columns (AN..AU) — appended so existing formulas stay intact
        "Location Type",
        "Location Name",
        "Meticulous Shot ID",
        "Has Shot Graph",
        "Paper Filter",
        "Puck Screen",
        "Raw Shot Style",
        "Created Epoch Ms"
    )

    val BEAN_HEADERS = listOf(
        "Coffee Name",
        "Roaster",
        "Origin",
        "Variety",
        "Process",
        "Altitude",
        "Roast Level",
        "Roast Date",
        "Storage State",
        "Frozen Date",
        "Days Off Roast",
        "Brews Logged",
        "Tasting Notes",
        "Comments",
        "Archived",
        "Sync ID",
        // Extended full-fidelity columns (Q..U) — appended so existing formulas stay intact
        "On Shelf",
        "Remaining (g)",
        "Bag Weight (g)",
        "Catalog Source",
        "Substance Catalog"
    )

    const val BREW_COL_SYNC_ID = 37 // AL
    const val BREW_COL_BEAN_SYNC_ID = 38 // AM
    const val BREW_COL_LOCATION_TYPE = 39 // AN
    const val BREW_COL_LOCATION_NAME = 40 // AO
    const val BREW_COL_METICULOUS_SHOT_ID = 41 // AP
    const val BREW_COL_HAS_SHOT_GRAPH = 42 // AQ
    const val BREW_COL_PAPER_FILTER = 43 // AR
    const val BREW_COL_PUCK_SCREEN = 44 // AS
    const val BREW_COL_RAW_SHOT_STYLE = 45 // AT
    const val BREW_COL_CREATED_EPOCH_MS = 46 // AU

    const val BEAN_COL_SYNC_ID = 15 // P
    const val BEAN_COL_ON_SHELF = 16 // Q
    const val BEAN_COL_REMAINING_GRAMS = 17 // R
    const val BEAN_COL_BAG_WEIGHT_GRAMS = 18 // S
    const val BEAN_COL_CATALOG_SOURCE = 19 // T
    const val BEAN_COL_IS_SUBSTANCE_CATALOG = 20 // U

    private val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    fun toBrewSheetCells(
        entry: BrewEntryEntity,
        sheetRowNumber: Int,
        beanSyncUuid: String = "",
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<SheetCell> {
        val mode = BrewMode.fromNameOrDefault(entry.brewMethod)
        val isFilter = mode == BrewMode.FILTER
        val dateTime = Instant.ofEpochMilli(entry.createdAt).atZone(zoneId)
        val builtInShotStyle = ShotStyle.entries.firstOrNull { it.name == entry.shotStyle }
        val styleOrDripper = if (isFilter) {
            entry.dripper.ifBlank { "Hario V60-01" }
        } else {
            builtInShotStyle?.label ?: entry.shotStyle.ifBlank { ShotStyle.SUBSTANCE_BLOOMING.label }
        }
        val pressureOrPaper = if (isFilter) {
            entry.filterPaper.ifBlank { "CAFEC Abaca" }
        } else {
            PressureProfile.fromNameOrDefault(entry.pressureProfile).label
        }
        val r = sheetRowNumber
        val ey = entry.extractionYieldPercent
            ?: BrewMath.extractionYieldPercent(entry.tdsPercent, entry.doseGrams, entry.yieldGrams)

        return listOf(
            SheetCell.Str(dateTime.toLocalDate().format(dateFormatter)),
            SheetCell.Str(dateTime.toLocalTime().format(timeFormatter)),
            SheetCell.Str(entry.coffeeNameSnapshot.trim()),
            SheetCell.Str(entry.roasterSnapshot.trim()),
            SheetCell.Str(mode.label),
            SheetCell.Str(styleOrDripper),
            SheetCell.Str(pressureOrPaper),
            SheetCell.Str(DrinkType.fromNameOrDefault(entry.drinkType).label),
            SheetCell.Str(MilkType.fromNameOrDefault(entry.milkType).label),
            SheetCell.Str(entry.grindSize.trim()),
            SheetCell.Num(round1(entry.doseGrams)),
            SheetCell.Num(round1(entry.yieldGrams)),
            SheetCell.Formula("=IFERROR(ROUND(L$r/K$r,2),\"\")"),
            SheetCell.Num(round1(entry.preInfusionSeconds)),
            SheetCell.Num(round1(entry.timeSeconds)),
            SheetCell.Formula("=IFERROR(ROUND(L$r/O$r,2),\"\")"),
            SheetCell.Num(round1(entry.temperatureCelsius)),
            SheetCell.Num(entry.pourCount.toDouble()),
            SheetCell.Bool(entry.frozenDose),
            SheetCell.Str(entry.puckPrepTags.trim()),
            SheetCell.Str(ExtractionLevel.fromNameOrDefault(entry.extractionLevel).label),
            SheetCell.Num(entry.sweetness.coerceIn(0, 5).toDouble()),
            SheetCell.Num(entry.clarity.coerceIn(0, 5).toDouble()),
            SheetCell.Num(entry.acidity.coerceIn(0, 5).toDouble()),
            SheetCell.Num(entry.body.coerceIn(0, 5).toDouble()),
            SheetCell.Formula("=IFERROR(AVERAGE(FILTER(V$r:Y$r,V$r:Y$r>0)),\"\")"),
            entry.tdsPercent?.let { SheetCell.Num(round2(it)) } ?: SheetCell.Empty,
            ey?.let { SheetCell.Num(round1(it)) } ?: SheetCell.Empty,
            SheetCell.Bool(entry.isDialedIn),
            SheetCell.Bool(entry.isFavorite),
            SheetCell.Str(entry.dryAromaNotes.trim()),
            SheetCell.Str(entry.tastingNotes.trim()),
            SheetCell.Str(entry.cooledNotes.trim()),
            SheetCell.Str(entry.machineSnapshot.trim()),
            SheetCell.Str(entry.grinderSnapshot.trim()),
            SheetCell.Str(entry.basketSnapshot.trim()),
            SheetCell.Str(entry.waterSnapshot.trim()),
            SheetCell.Str(entry.syncUuid),
            SheetCell.Str(beanSyncUuid),
            // Extended columns AN..AU
            SheetCell.Str(BrewLocationType.fromNameOrDefault(entry.locationType).name),
            SheetCell.Str(entry.locationName.trim()),
            SheetCell.Str(entry.meticulousShotId.orEmpty().trim()),
            SheetCell.Bool(entry.hasShotGraph),
            SheetCell.Bool(entry.paperFilter),
            SheetCell.Bool(entry.puckScreen),
            SheetCell.Str(entry.shotStyle.trim()),
            SheetCell.Str(entry.createdAt.toString())
        )
    }

    fun fromBrewSheetRow(
        row: List<String>,
        existingLocal: BrewEntryEntity?,
        beanBySyncUuid: Map<String, CoffeeBeanEntity>,
        beanByNameRoaster: Map<Pair<String, String>, CoffeeBeanEntity>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        nowMillis: Long = System.currentTimeMillis()
    ): BrewEntryEntity? {
        val coffeeName = row.cell(2).trim()
        val syncUuidRaw = row.cell(BREW_COL_SYNC_ID).trim()
        // Skip completely blank rows
        if (coffeeName.isEmpty() && syncUuidRaw.isEmpty()) return null

        val dateStr = row.cell(0).trim()
        val timeStr = row.cell(1).trim()
        val roaster = row.cell(3).trim()
        val mode = BrewMode.fromNameOrDefault(row.cell(4).trim())
        val isFilter = mode == BrewMode.FILTER
        val styleOrDripper = row.cell(5).trim()
        val pressureOrPaper = row.cell(6).trim()
        val drinkType = parseDrinkType(row.cell(7))
        val milkType = parseMilkType(row.cell(8))
        val grindSize = row.cell(9).trim().ifEmpty { existingLocal?.grindSize ?: "—" }
        val doseGrams = parseDouble(row.cell(10)) ?: existingLocal?.doseGrams ?: if (isFilter) 12.0 else 18.0
        val yieldGrams = parseDouble(row.cell(11)) ?: existingLocal?.yieldGrams ?: if (isFilter) 200.0 else 36.0
        val preInfusion = parseDouble(row.cell(13)) ?: existingLocal?.preInfusionSeconds ?: 0.0
        val timeSeconds = parseDouble(row.cell(14)) ?: existingLocal?.timeSeconds ?: 28.0
        val tempC = parseDouble(row.cell(16)) ?: existingLocal?.temperatureCelsius ?: 92.0
        val pourCount = parseDouble(row.cell(17))?.roundToInt()?.coerceAtLeast(0)
            ?: existingLocal?.pourCount ?: if (isFilter) 5 else 0
        val frozenDose = parseBool(row.cell(18))
        val puckPrep = row.cell(19).trim()
        val extraction = parseExtractionLevel(row.cell(20))
        val sweetness = parseScore(row.cell(21))
        val clarity = parseScore(row.cell(22))
        val acidity = parseScore(row.cell(23))
        val body = parseScore(row.cell(24))
        val tds = parseDouble(row.cell(26))?.takeIf { it > 0.0 }
        val ey = parseDouble(row.cell(27))?.takeIf { it > 0.0 }
            ?: BrewMath.extractionYieldPercent(tds, doseGrams, yieldGrams)
        val isDialedIn = parseBool(row.cell(28))
        val isFavorite = parseBool(row.cell(29))
        val dryAroma = row.cell(30).trim()
        val tastingNotes = row.cell(31).trim()
        val cooledNotes = row.cell(32).trim()
        val machine = row.cell(33).trim()
        val grinder = row.cell(34).trim()
        val basket = row.cell(35).trim()
        val water = row.cell(36).trim()
        val syncUuid = syncUuidRaw.ifEmpty { existingLocal?.syncUuid ?: UUID.randomUUID().toString() }
        val beanSyncUuid = row.cell(BREW_COL_BEAN_SYNC_ID).trim()

        // Extended columns AN..AU (backwards-compatible with older 39-col rows)
        val rawLocationType = row.cell(BREW_COL_LOCATION_TYPE).trim()
        val locationType = if (rawLocationType.isNotEmpty()) {
            BrewLocationType.fromNameOrDefault(rawLocationType).name
        } else {
            existingLocal?.locationType ?: BrewLocationType.HOME.name
        }
        val locationName = if (row.size > BREW_COL_LOCATION_NAME) {
            row.cell(BREW_COL_LOCATION_NAME).trim()
        } else {
            existingLocal?.locationName.orEmpty()
        }
        val meticulousShotId = if (row.size > BREW_COL_METICULOUS_SHOT_ID) {
            row.cell(BREW_COL_METICULOUS_SHOT_ID).trim().ifEmpty { null }
        } else {
            existingLocal?.meticulousShotId
        }
        val hasShotGraph = if (row.size > BREW_COL_HAS_SHOT_GRAPH && row.cell(BREW_COL_HAS_SHOT_GRAPH).isNotBlank()) {
            parseBool(row.cell(BREW_COL_HAS_SHOT_GRAPH))
        } else {
            existingLocal?.hasShotGraph ?: false
        }
        val paperFilter = if (row.size > BREW_COL_PAPER_FILTER && row.cell(BREW_COL_PAPER_FILTER).isNotBlank()) {
            parseBool(row.cell(BREW_COL_PAPER_FILTER))
        } else {
            existingLocal?.paperFilter ?: false
        }
        val puckScreen = if (row.size > BREW_COL_PUCK_SCREEN && row.cell(BREW_COL_PUCK_SCREEN).isNotBlank()) {
            parseBool(row.cell(BREW_COL_PUCK_SCREEN))
        } else {
            existingLocal?.puckScreen ?: false
        }
        val rawShotStyle = row.cell(BREW_COL_RAW_SHOT_STYLE).trim()
        val rawCreatedEpochMs = row.cell(BREW_COL_CREATED_EPOCH_MS).trim().toLongOrNull()

        val resolvedBean = beanBySyncUuid[beanSyncUuid]
            ?: beanByNameRoaster[coffeeName.lowercase(Locale.US) to roaster.lowercase(Locale.US)]
            ?: existingLocal?.coffeeBeanId?.let { id -> beanBySyncUuid.values.firstOrNull { it.id == id } }

        val fallbackCreatedAt = rawCreatedEpochMs ?: existingLocal?.createdAt ?: nowMillis
        val createdAt = parseDateTimeMillis(dateStr, timeStr, zoneId, fallbackCreatedAt)

        val resolvedShotStyle = when {
            rawShotStyle.isNotEmpty() -> {
                // If human edited column F to a different built-in style, honor the edit
                if (!isFilter && styleOrDripper.isNotEmpty()) {
                    val builtInFromRaw = ShotStyle.entries.firstOrNull { it.name == rawShotStyle }
                    val expectedDisplay = builtInFromRaw?.label ?: rawShotStyle
                    if (!styleOrDripper.equals(expectedDisplay, ignoreCase = true)) {
                        parseShotStyle(styleOrDripper).name
                    } else {
                        rawShotStyle
                    }
                } else {
                    rawShotStyle
                }
            }
            isFilter -> existingLocal?.shotStyle ?: ShotStyle.SUBSTANCE_BLOOMING.name
            else -> parseShotStyle(styleOrDripper).name
        }

        return BrewEntryEntity(
            id = existingLocal?.id ?: 0L,
            coffeeBeanId = resolvedBean?.id ?: existingLocal?.coffeeBeanId,
            coffeeNameSnapshot = coffeeName.ifEmpty { existingLocal?.coffeeNameSnapshot ?: "House Coffee" },
            roasterSnapshot = roaster,
            brewMethod = mode.name,
            shotStyle = resolvedShotStyle,
            pressureProfile = if (isFilter) {
                existingLocal?.pressureProfile ?: PressureProfile.BLOOMING.name
            } else {
                parsePressureProfile(pressureOrPaper).name
            },
            drinkType = drinkType.name,
            milkType = milkType.name,
            pourCount = pourCount,
            dripper = if (isFilter) styleOrDripper else "",
            filterPaper = if (isFilter) pressureOrPaper else "",
            grindSize = grindSize,
            doseGrams = round1(doseGrams),
            yieldGrams = round1(yieldGrams),
            preInfusionSeconds = round1(preInfusion),
            timeSeconds = round1(timeSeconds),
            temperatureCelsius = round1(tempC),
            paperFilter = paperFilter,
            puckScreen = puckScreen,
            frozenDose = frozenDose,
            puckPrepTags = puckPrep,
            extractionLevel = extraction.name,
            sweetness = sweetness,
            clarity = clarity,
            acidity = acidity,
            body = body,
            isFavorite = isFavorite,
            isDialedIn = isDialedIn,
            dryAromaNotes = dryAroma,
            tastingNotes = tastingNotes,
            cooledNotes = cooledNotes,
            tdsPercent = tds?.let(::round2),
            extractionYieldPercent = ey?.let(::round1),
            machineSnapshot = machine,
            grinderSnapshot = grinder,
            basketSnapshot = basket,
            waterSnapshot = water,
            createdAt = createdAt,
            syncUuid = syncUuid,
            updatedAt = nowMillis,
            lastSyncedAt = existingLocal?.lastSyncedAt,
            lastSyncedHash = existingLocal?.lastSyncedHash,
            isDeleted = false,
            meticulousShotId = meticulousShotId,
            hasShotGraph = hasShotGraph,
            locationType = locationType,
            locationName = locationName
        )
    }

    fun toBeanSheetCells(
        bean: CoffeeBeanEntity,
        sheetRowNumber: Int,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<SheetCell> {
        val r = sheetRowNumber
        val roastDate = bean.roastDateEpochMillis?.let {
            Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate().format(dateFormatter)
        }.orEmpty()
        val frozenDate = bean.frozenDateEpochMillis?.let {
            Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate().format(dateFormatter)
        }.orEmpty()

        return listOf(
            SheetCell.Str(bean.name.trim()),
            SheetCell.Str(bean.roaster.trim()),
            SheetCell.Str(bean.origin.trim()),
            SheetCell.Str(bean.variety.trim()),
            SheetCell.Str(bean.process.trim()),
            SheetCell.Str(bean.altitude.trim()),
            SheetCell.Str(RoastLevel.fromNameOrDefault(bean.roastLevel).label),
            if (roastDate.isEmpty()) SheetCell.Empty else SheetCell.Str(roastDate),
            SheetCell.Str(BeanStorageState.fromNameOrDefault(bean.storageState).label),
            if (frozenDate.isEmpty()) SheetCell.Empty else SheetCell.Str(frozenDate),
            SheetCell.Formula(
                "=IF(H$r=\"\",\"\",IF(AND(I$r=\"Frozen\",J$r<>\"\"),MAX(0,DATEVALUE(J$r)-DATEVALUE(H$r)),MAX(0,TODAY()-DATEVALUE(H$r))))"
            ),
            SheetCell.Formula("=COUNTIF('$TAB_BREW_LOG'!\$C\$2:\$C,A$r)"),
            SheetCell.Str(bean.tastingNotes.trim()),
            SheetCell.Str(bean.comments.trim()),
            SheetCell.Bool(bean.isArchived),
            SheetCell.Str(bean.syncUuid),
            // Extended columns Q..U
            SheetCell.Bool(bean.isOnShelf),
            bean.remainingGrams?.let { SheetCell.Num(round1(it)) } ?: SheetCell.Empty,
            bean.bagWeightGrams?.let { SheetCell.Num(round1(it)) } ?: SheetCell.Empty,
            SheetCell.Str(bean.catalogSource.trim()),
            SheetCell.Bool(bean.isSubstanceCatalog)
        )
    }

    fun fromBeanSheetRow(
        row: List<String>,
        existingLocal: CoffeeBeanEntity?,
        zoneId: ZoneId = ZoneId.systemDefault(),
        nowMillis: Long = System.currentTimeMillis()
    ): CoffeeBeanEntity? {
        val name = row.cell(0).trim()
        val syncUuidRaw = row.cell(BEAN_COL_SYNC_ID).trim()
        if (name.isEmpty() && syncUuidRaw.isEmpty()) return null

        val roastDateMillis = parseDateOnlyMillis(row.cell(7).trim(), zoneId)
        val storageState = parseStorageState(row.cell(8))
        val frozenDateMillis = parseDateOnlyMillis(row.cell(9).trim(), zoneId)
        val syncUuid = syncUuidRaw.ifEmpty { existingLocal?.syncUuid ?: UUID.randomUUID().toString() }

        val isSubstanceCatalog = if (row.size > BEAN_COL_IS_SUBSTANCE_CATALOG && row.cell(BEAN_COL_IS_SUBSTANCE_CATALOG).isNotBlank()) {
            parseBool(row.cell(BEAN_COL_IS_SUBSTANCE_CATALOG))
        } else {
            existingLocal?.isSubstanceCatalog ?: false
        }
        val isOnShelf = if (row.size > BEAN_COL_ON_SHELF && row.cell(BEAN_COL_ON_SHELF).isNotBlank()) {
            parseBool(row.cell(BEAN_COL_ON_SHELF))
        } else {
            existingLocal?.isOnShelf ?: !isSubstanceCatalog
        }
        val remainingGrams = if (row.size > BEAN_COL_REMAINING_GRAMS) {
            parseDouble(row.cell(BEAN_COL_REMAINING_GRAMS))?.let(::round1)
        } else {
            existingLocal?.remainingGrams
        }
        val bagWeightGrams = if (row.size > BEAN_COL_BAG_WEIGHT_GRAMS) {
            parseDouble(row.cell(BEAN_COL_BAG_WEIGHT_GRAMS))?.let(::round1)
        } else {
            existingLocal?.bagWeightGrams
        }
        val catalogSource = if (row.size > BEAN_COL_CATALOG_SOURCE) {
            row.cell(BEAN_COL_CATALOG_SOURCE).trim()
        } else {
            existingLocal?.catalogSource.orEmpty()
        }

        return CoffeeBeanEntity(
            id = existingLocal?.id ?: 0L,
            name = name.ifEmpty { existingLocal?.name ?: "Untitled Coffee" },
            roaster = row.cell(1).trim(),
            origin = row.cell(2).trim(),
            variety = row.cell(3).trim(),
            process = row.cell(4).trim(),
            altitude = row.cell(5).trim(),
            roastLevel = parseRoastLevel(row.cell(6)).name,
            roastDateEpochMillis = roastDateMillis,
            storageState = storageState.name,
            frozenDateEpochMillis = frozenDateMillis,
            tastingNotes = row.cell(12).trim(),
            comments = row.cell(13).trim(),
            isSubstanceCatalog = isSubstanceCatalog,
            isOnShelf = isOnShelf,
            remainingGrams = remainingGrams,
            bagWeightGrams = bagWeightGrams,
            catalogSource = catalogSource,
            isArchived = parseBool(row.cell(14)),
            createdAt = existingLocal?.createdAt ?: nowMillis,
            syncUuid = syncUuid,
            updatedAt = nowMillis,
            lastSyncedAt = existingLocal?.lastSyncedAt,
            lastSyncedHash = existingLocal?.lastSyncedHash,
            isDeleted = false
        )
    }

    /**
     * Deterministic SHA-256 content hash over the canonical synced fields of a brew.
     * Guarantees `computeBrewHash(fromBrewSheetRow(toBrewSheetCells(x))) == computeBrewHash(x)`.
     */
    fun computeBrewHash(entry: BrewEntryEntity, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val mode = BrewMode.fromNameOrDefault(entry.brewMethod)
        val isFilter = mode == BrewMode.FILTER
        val dt = Instant.ofEpochMilli(entry.createdAt).atZone(zoneId)
        val ey = entry.extractionYieldPercent
            ?: BrewMath.extractionYieldPercent(entry.tdsPercent, entry.doseGrams, entry.yieldGrams)
        val canonical = listOf(
            dt.toLocalDate().format(dateFormatter),
            dt.toLocalTime().format(timeFormatter),
            entry.coffeeNameSnapshot.trim(),
            entry.roasterSnapshot.trim(),
            mode.name,
            if (isFilter) entry.dripper.trim() else entry.shotStyle.trim(),
            if (isFilter) entry.filterPaper.trim() else PressureProfile.fromNameOrDefault(entry.pressureProfile).name,
            DrinkType.fromNameOrDefault(entry.drinkType).name,
            MilkType.fromNameOrDefault(entry.milkType).name,
            entry.grindSize.trim(),
            formatNum(round1(entry.doseGrams)),
            formatNum(round1(entry.yieldGrams)),
            formatNum(round1(entry.preInfusionSeconds)),
            formatNum(round1(entry.timeSeconds)),
            formatNum(round1(entry.temperatureCelsius)),
            entry.pourCount.toString(),
            entry.frozenDose.toString(),
            entry.puckPrepTags.trim(),
            ExtractionLevel.fromNameOrDefault(entry.extractionLevel).name,
            entry.sweetness.coerceIn(0, 5).toString(),
            entry.clarity.coerceIn(0, 5).toString(),
            entry.acidity.coerceIn(0, 5).toString(),
            entry.body.coerceIn(0, 5).toString(),
            entry.tdsPercent?.let { formatNum(round2(it)) }.orEmpty(),
            ey?.let { formatNum(round1(it)) }.orEmpty(),
            entry.isDialedIn.toString(),
            entry.isFavorite.toString(),
            entry.dryAromaNotes.trim(),
            entry.tastingNotes.trim(),
            entry.cooledNotes.trim(),
            entry.machineSnapshot.trim(),
            entry.grinderSnapshot.trim(),
            entry.basketSnapshot.trim(),
            entry.waterSnapshot.trim(),
            BrewLocationType.fromNameOrDefault(entry.locationType).name,
            entry.locationName.trim(),
            entry.meticulousShotId.orEmpty().trim(),
            entry.hasShotGraph.toString(),
            entry.paperFilter.toString(),
            entry.puckScreen.toString()
        ).joinToString("|")
        return sha256(canonical)
    }

    /**
     * Deterministic SHA-256 content hash over the canonical synced fields of a bean.
     */
    fun computeBeanHash(bean: CoffeeBeanEntity, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val roastDate = bean.roastDateEpochMillis?.let {
            Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate().format(dateFormatter)
        }.orEmpty()
        val frozenDate = bean.frozenDateEpochMillis?.let {
            Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate().format(dateFormatter)
        }.orEmpty()
        val canonical = listOf(
            bean.name.trim(),
            bean.roaster.trim(),
            bean.origin.trim(),
            bean.variety.trim(),
            bean.process.trim(),
            bean.altitude.trim(),
            RoastLevel.fromNameOrDefault(bean.roastLevel).name,
            roastDate,
            BeanStorageState.fromNameOrDefault(bean.storageState).name,
            frozenDate,
            bean.tastingNotes.trim(),
            bean.comments.trim(),
            bean.isArchived.toString(),
            bean.isOnShelf.toString(),
            bean.remainingGrams?.let { formatNum(round1(it)) }.orEmpty(),
            bean.bagWeightGrams?.let { formatNum(round1(it)) }.orEmpty(),
            bean.catalogSource.trim(),
            bean.isSubstanceCatalog.toString()
        ).joinToString("|")
        return sha256(canonical)
    }

    private fun List<String>.cell(index: Int): String = getOrNull(index).orEmpty()

    private fun parseDouble(raw: String): Double? {
        val cleaned = raw.trim()
            .replace("%", "")
            .replace("g", "", ignoreCase = true)
            .replace("°C", "", ignoreCase = true)
            .replace(",", ".")
            .trim()
        return cleaned.toDoubleOrNull()
    }

    private fun parseBool(raw: String): Boolean {
        return when (raw.trim().lowercase(Locale.US)) {
            "true", "yes", "1", "✓", "y" -> true
            else -> false
        }
    }

    private fun parseScore(raw: String): Int =
        parseDouble(raw)?.roundToInt()?.coerceIn(0, 5) ?: 0

    private fun parseShotStyle(raw: String): ShotStyle {
        val t = raw.trim()
        return ShotStyle.entries.firstOrNull {
            it.name.equals(t, ignoreCase = true) ||
                it.label.equals(t, ignoreCase = true) ||
                it.shortLabel.equals(t, ignoreCase = true)
        } ?: ShotStyle.SUBSTANCE_BLOOMING
    }

    private fun parsePressureProfile(raw: String): PressureProfile {
        val t = raw.trim()
        return PressureProfile.entries.firstOrNull {
            it.name.equals(t, ignoreCase = true) || it.label.equals(t, ignoreCase = true)
        } ?: PressureProfile.BLOOMING
    }

    private fun parseDrinkType(raw: String): DrinkType {
        val t = raw.trim()
        return DrinkType.entries.firstOrNull {
            it.name.equals(t, ignoreCase = true) || it.label.equals(t, ignoreCase = true)
        } ?: DrinkType.ESPRESSO
    }

    private fun parseMilkType(raw: String): MilkType {
        val t = raw.trim()
        return MilkType.entries.firstOrNull {
            it.name.equals(t, ignoreCase = true) || it.label.equals(t, ignoreCase = true)
        } ?: MilkType.NONE
    }

    private fun parseExtractionLevel(raw: String): ExtractionLevel {
        val t = raw.trim()
        return ExtractionLevel.entries.firstOrNull {
            it.name.equals(t, ignoreCase = true) ||
                it.label.equals(t, ignoreCase = true) ||
                it.shortLabel.equals(t, ignoreCase = true)
        } ?: ExtractionLevel.BALANCED
    }

    private fun parseRoastLevel(raw: String): RoastLevel {
        val t = raw.trim()
        return RoastLevel.entries.firstOrNull {
            it.name.equals(t, ignoreCase = true) || it.label.equals(t, ignoreCase = true)
        } ?: RoastLevel.MEDIUM
    }

    private fun parseStorageState(raw: String): BeanStorageState {
        val t = raw.trim()
        return BeanStorageState.entries.firstOrNull {
            it.name.equals(t, ignoreCase = true) || it.label.equals(t, ignoreCase = true)
        } ?: BeanStorageState.PEAK_OPEN
    }

    private fun parseDateOnlyMillis(raw: String, zoneId: ZoneId): Long? {
        if (raw.isBlank()) return null
        return try {
            LocalDate.parse(raw, dateFormatter).atStartOfDay(zoneId).toInstant().toEpochMilli()
        } catch (_: Exception) {
            null
        }
    }

    private fun parseDateTimeMillis(
        dateRaw: String,
        timeRaw: String,
        zoneId: ZoneId,
        fallbackMillis: Long
    ): Long {
        if (dateRaw.isBlank()) return fallbackMillis
        return try {
            val date = LocalDate.parse(dateRaw, dateFormatter)
            val time = if (timeRaw.isNotBlank()) {
                try {
                    LocalTime.parse(timeRaw, timeFormatter)
                } catch (_: Exception) {
                    LocalTime.NOON
                }
            } else {
                LocalTime.NOON
            }
            // Preserve seconds/millis if the date & minute match existingLocal to avoid spurious drift
            val fallbackDt = Instant.ofEpochMilli(fallbackMillis).atZone(zoneId)
            if (fallbackDt.toLocalDate() == date &&
                fallbackDt.hour == time.hour &&
                fallbackDt.minute == time.minute
            ) {
                fallbackMillis
            } else {
                LocalDateTime.of(date, time).atZone(zoneId).toInstant().toEpochMilli()
            }
        } catch (_: Exception) {
            fallbackMillis
        }
    }

    private fun round1(value: Double): Double = (value * 10.0).roundToInt() / 10.0
    private fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0
    private fun formatNum(value: Double): String = String.format(Locale.US, "%.2f", value)

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

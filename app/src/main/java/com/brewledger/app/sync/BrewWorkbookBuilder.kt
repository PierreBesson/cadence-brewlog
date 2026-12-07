package com.brewledger.app.sync

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Builds the Google Sheets API v4 payloads for an auto-created, formatted 4-tab BrewLog workbook:
 *  1. Dashboard        — Executive KPIs, extraction & style charts, bean leaderboard, dialed-in recipes
 *  2. Dial-In Explorer — Interactive single-bean dropdown + chronological shot comparison
 *  3. Brew Log         — 39 typed columns, frozen headers, auto-filter, banding, conditional formatting
 *  4. Beans Shelf      — 16 typed columns, live aging & brew count formulas, storage state badges
 *
 * Palette mirrors BrewLog's Material 3 theme (Color.kt):
 *  - Espresso Ink (#2B1D14), Parchment (#FAF6F0 / #F5EFE6), Antique Gold (#A67830),
 *  - Dialed-In Green (#2E7D52), Under-Extracted Amber (#D97706), Over-Extracted Terracotta (#B83B2E).
 */
object BrewWorkbookBuilder {
    const val DEFAULT_TITLE = "BrewLog — Coffee Dial-In Ledger"

    const val SHEET_ID_DASHBOARD = 100
    const val SHEET_ID_EXPLORER = 200
    const val SHEET_ID_BREW_LOG = 300
    const val SHEET_ID_BEANS_SHELF = 400
    const val SHEET_ID_APP_STATE = 500

    private val COLOR_ESPRESSO_INK = rgb(0x2B, 0x1D, 0x14)
    private val COLOR_PARCHMENT = rgb(0xFA, 0xF6, 0xF0)
    private val COLOR_PARCHMENT_ALT = rgb(0xF5, 0xEF, 0xE6)
    private val COLOR_CREMA = rgb(0xEA, 0xD9, 0xC0)
    private val COLOR_WHITE = rgb(0xFF, 0xFF, 0xFF)
    private val COLOR_GOLD = rgb(0xA6, 0x78, 0x30)
    private val COLOR_GOLD_SOFT = rgb(0xF6, 0xE7, 0xCB)
    private val COLOR_TERRACOTTA = rgb(0x8C, 0x4A, 0x2F)
    private val COLOR_MUTED_TEXT = rgb(0x5D, 0x4D, 0x42)
    private val COLOR_BORDER = rgb(0xD8, 0xCB, 0xBF)
    private val COLOR_GREEN = rgb(0x2E, 0x7D, 0x52)
    private val COLOR_GREEN_SOFT = rgb(0xE3, 0xF2, 0xEA)
    private val COLOR_AMBER = rgb(0xB4, 0x53, 0x09)
    private val COLOR_AMBER_SOFT = rgb(0xFE, 0xF3, 0xC7)
    private val COLOR_RED = rgb(0xB8, 0x3B, 0x2E)
    private val COLOR_RED_SOFT = rgb(0xFD, 0xE8, 0xE6)
    private val COLOR_FROZEN_BLUE = rgb(0x1D, 0x4E, 0x89)
    private val COLOR_FROZEN_SOFT = rgb(0xE0, 0xEE, 0xFA)

    fun buildCreateSpreadsheetPayload(title: String = DEFAULT_TITLE): JsonObject = buildJsonObject {
        put("properties", buildJsonObject {
            put("title", title)
            put("locale", "en_US")
        })
        put("sheets", buildJsonArray {
            add(sheetSpec(SHEET_ID_DASHBOARD, SyncRowMapper.TAB_DASHBOARD, 0, 55, 14, hideGridLines = true, tabColor = COLOR_GOLD))
            add(sheetSpec(SHEET_ID_EXPLORER, SyncRowMapper.TAB_EXPLORER, 1, 45, 12, hideGridLines = true, tabColor = COLOR_TERRACOTTA))
            add(
                sheetSpec(
                    SHEET_ID_BREW_LOG,
                    SyncRowMapper.TAB_BREW_LOG,
                    2,
                    500,
                    SyncRowMapper.BREW_HEADERS.size,
                    frozenRowCount = 1,
                    frozenColCount = 3,
                    tabColor = COLOR_ESPRESSO_INK
                )
            )
            add(
                sheetSpec(
                    SHEET_ID_BEANS_SHELF,
                    SyncRowMapper.TAB_BEANS_SHELF,
                    3,
                    200,
                    SyncRowMapper.BEAN_HEADERS.size,
                    frozenRowCount = 1,
                    frozenColCount = 1,
                    tabColor = COLOR_GREEN
                )
            )
            add(
                sheetSpec(
                    SHEET_ID_APP_STATE,
                    SyncRowMapper.TAB_APP_STATE,
                    4,
                    500,
                    SyncRowMapper.APP_STATE_HEADERS.size,
                    frozenRowCount = 1,
                    hidden = true,
                    tabColor = COLOR_MUTED_TEXT
                )
            )
        })
    }

    fun buildInitialSetupRequests(sheetIds: Map<String, Int>): List<JsonObject> {
        val dashboardId = sheetIds[SyncRowMapper.TAB_DASHBOARD] ?: SHEET_ID_DASHBOARD
        val explorerId = sheetIds[SyncRowMapper.TAB_EXPLORER] ?: SHEET_ID_EXPLORER
        val brewLogId = sheetIds[SyncRowMapper.TAB_BREW_LOG] ?: SHEET_ID_BREW_LOG
        val beansId = sheetIds[SyncRowMapper.TAB_BEANS_SHELF] ?: SHEET_ID_BEANS_SHELF
        val appStateId = sheetIds[SyncRowMapper.TAB_APP_STATE] ?: SHEET_ID_APP_STATE

        val requests = mutableListOf<JsonObject>()
        requests += buildBrewLogSetupRequests(brewLogId)
        requests += buildBeansShelfSetupRequests(beansId)
        requests += buildDashboardSetupRequests(dashboardId)
        requests += buildExplorerSetupRequests(explorerId)
        requests += headerRowRequest(appStateId, SyncRowMapper.APP_STATE_HEADERS)
        return requests
    }

    /**
     * Upgrades an existing workbook created by an older version of Cadence in-place:
     * - Expands `Brew Log` / `Beans Shelf` columns and writes new header labels if missing
     * - Adds the hidden `Cadence State` tab for equipment, shot profiles, telemetry & preferences
     */
    fun buildUpgradeWorkbookRequests(meta: SpreadsheetMetadata): List<JsonObject> {
        val requests = mutableListOf<JsonObject>()

        val brewSheetId = meta.sheetIdsByTitle[SyncRowMapper.TAB_BREW_LOG]
        val brewCols = meta.sheetColumnCountsByTitle[SyncRowMapper.TAB_BREW_LOG]
        if (brewSheetId != null && brewCols != null && brewCols < SyncRowMapper.BREW_HEADERS.size) {
            requests += expandColumnCountRequest(brewSheetId, SyncRowMapper.BREW_HEADERS.size)
            requests += headerRowRequest(brewSheetId, SyncRowMapper.BREW_HEADERS)
        }

        val beansSheetId = meta.sheetIdsByTitle[SyncRowMapper.TAB_BEANS_SHELF]
        val beansCols = meta.sheetColumnCountsByTitle[SyncRowMapper.TAB_BEANS_SHELF]
        if (beansSheetId != null && beansCols != null && beansCols < SyncRowMapper.BEAN_HEADERS.size) {
            requests += expandColumnCountRequest(beansSheetId, SyncRowMapper.BEAN_HEADERS.size)
            requests += headerRowRequest(beansSheetId, SyncRowMapper.BEAN_HEADERS)
        }

        if (!meta.sheetIdsByTitle.containsKey(SyncRowMapper.TAB_APP_STATE)) {
            requests += buildJsonObject {
                put("addSheet", buildJsonObject {
                    put("properties", buildJsonObject {
                        put("sheetId", SHEET_ID_APP_STATE)
                        put("title", SyncRowMapper.TAB_APP_STATE)
                        put("hidden", true)
                        put("tabColor", COLOR_MUTED_TEXT)
                        put("gridProperties", buildJsonObject {
                            put("rowCount", 500)
                            put("columnCount", SyncRowMapper.APP_STATE_HEADERS.size)
                            put("frozenRowCount", 1)
                        })
                    })
                })
            }
            requests += headerRowRequest(SHEET_ID_APP_STATE, SyncRowMapper.APP_STATE_HEADERS)
        }

        return requests
    }

    private fun expandColumnCountRequest(sheetId: Int, targetColumnCount: Int): JsonObject =
        buildJsonObject {
            put("updateSheetProperties", buildJsonObject {
                put("properties", buildJsonObject {
                    put("sheetId", sheetId)
                    put("gridProperties", buildJsonObject {
                        put("columnCount", targetColumnCount)
                    })
                })
                put("fields", "gridProperties.columnCount")
            })
        }

    /**
     * Helper to build an `updateCells` request for writing a single row of typed [SheetCell]s.
     */
    fun buildUpdateRowRequest(sheetId: Int, rowIndex0Based: Int, cells: List<SheetCell>): JsonObject =
        buildJsonObject {
            put("updateCells", buildJsonObject {
                put("start", gridCoord(sheetId, rowIndex0Based, 0))
                put("fields", "userEnteredValue")
                put("rows", buildJsonArray {
                    add(buildJsonObject {
                        put("values", JsonArray(cells.map { it.toCellDataJson() }))
                    })
                })
            })
        }

    /**
     * Helper to build an `appendCells` request for appending one or more rows of typed [SheetCell]s.
     */
    fun buildAppendRowsRequest(sheetId: Int, rows: List<List<SheetCell>>): JsonObject =
        buildJsonObject {
            put("appendCells", buildJsonObject {
                put("sheetId", sheetId)
                put("fields", "userEnteredValue")
                put("rows", buildJsonArray {
                    rows.forEach { row ->
                        add(buildJsonObject {
                            put("values", JsonArray(row.map { it.toCellDataJson() }))
                        })
                    }
                })
            })
        }

    /**
     * Helper to build a `deleteDimension` request for removing a 0-based row index.
     * Callers MUST sort row indices descending before batching so indices do not shift.
     */
    fun buildDeleteRowRequest(sheetId: Int, rowIndex0Based: Int): JsonObject =
        buildJsonObject {
            put("deleteDimension", buildJsonObject {
                put("range", buildJsonObject {
                    put("sheetId", sheetId)
                    put("dimension", "ROWS")
                    put("startIndex", rowIndex0Based)
                    put("endIndex", rowIndex0Based + 1)
                })
            })
        }

    private fun buildBrewLogSetupRequests(sheetId: Int): List<JsonObject> {
        val requests = mutableListOf<JsonObject>()
        val colCount = SyncRowMapper.BREW_HEADERS.size

        // Styled header row
        requests += headerRowRequest(sheetId, SyncRowMapper.BREW_HEADERS)

        // Alternating parchment banding
        requests += bandingRequest(sheetId, 0, 500, 0, colCount)

        // Enable auto-filter
        requests += buildJsonObject {
            put("setBasicFilter", buildJsonObject {
                put("filter", buildJsonObject {
                    put("range", gridRange(sheetId, 0, 500, 0, colCount))
                })
            })
        }

        // Column widths (in pixels)
        val widths = listOf(
            98, 68, 190, 140, 88, 145, 125, 95, 115, 72,
            78, 78, 86, 95, 78, 82, 82, 62, 92, 160,
            132, 82, 74, 74, 72, 84, 74, 74, 80, 76,
            190, 240, 200, 150, 130, 130, 165, 110, 110,
            110, 140, 130, 95, 90, 90, 140, 130
        )
        widths.forEachIndexed { idx, px ->
            requests += columnWidthRequest(sheetId, idx, idx + 1, px)
        }

        // Numeric formats for decimal columns
        listOf(10, 11, 13, 14, 16, 27).forEach { col ->
            requests += numberFormatRequest(sheetId, 1, 500, col, col + 1, "NUMBER", "0.0")
        }
        listOf(12, 15, 25, 26).forEach { col ->
            requests += numberFormatRequest(sheetId, 1, 500, col, col + 1, "NUMBER", "0.00")
        }

        // Conditional formatting: Extraction column (col 20 = U)
        requests += conditionalTextEquals(sheetId, 1, 500, 20, "Balanced", COLOR_GREEN_SOFT, COLOR_GREEN, bold = true)
        requests += conditionalTextEquals(sheetId, 1, 500, 20, "Under-Extracted", COLOR_AMBER_SOFT, COLOR_AMBER, bold = true)
        requests += conditionalTextEquals(sheetId, 1, 500, 20, "Slightly Under", COLOR_AMBER_SOFT, COLOR_AMBER, bold = false)
        requests += conditionalTextEquals(sheetId, 1, 500, 20, "Over-Extracted", COLOR_RED_SOFT, COLOR_RED, bold = true)
        requests += conditionalTextEquals(sheetId, 1, 500, 20, "Slightly Over", COLOR_RED_SOFT, COLOR_RED, bold = false)

        // Conditional formatting: Dialed In (col 28 = AC) & Favorite (col 29 = AD)
        requests += conditionalTextEquals(sheetId, 1, 500, 28, "TRUE", COLOR_GREEN_SOFT, COLOR_GREEN, bold = true)
        requests += conditionalTextEquals(sheetId, 1, 500, 29, "TRUE", COLOR_GOLD_SOFT, COLOR_GOLD, bold = true)

        // Conditional formatting: EY% sweet spot 18..22 (col 27 = AB)
        requests += buildJsonObject {
            put("addConditionalFormatRule", buildJsonObject {
                put("index", 0)
                put("rule", buildJsonObject {
                    put("ranges", buildJsonArray { add(gridRange(sheetId, 1, 500, 27, 28)) })
                    put("booleanRule", buildJsonObject {
                        put("condition", buildJsonObject {
                            put("type", "NUMBER_BETWEEN")
                            put("values", buildJsonArray {
                                add(buildJsonObject { put("userEnteredValue", "18") })
                                add(buildJsonObject { put("userEnteredValue", "22") })
                            })
                        })
                        put("format", buildJsonObject {
                            put("backgroundColor", COLOR_GREEN_SOFT)
                            put("textFormat", buildJsonObject {
                                put("foregroundColor", COLOR_GREEN)
                                put("bold", true)
                            })
                        })
                    })
                })
            })
        }

        return requests
    }

    private fun buildBeansShelfSetupRequests(sheetId: Int): List<JsonObject> {
        val requests = mutableListOf<JsonObject>()
        val colCount = SyncRowMapper.BEAN_HEADERS.size

        requests += headerRowRequest(sheetId, SyncRowMapper.BEAN_HEADERS)
        requests += bandingRequest(sheetId, 0, 200, 0, colCount)
        requests += buildJsonObject {
            put("setBasicFilter", buildJsonObject {
                put("filter", buildJsonObject {
                    put("range", gridRange(sheetId, 0, 200, 0, colCount))
                })
            })
        }

        val widths = listOf(190, 145, 130, 120, 115, 95, 110, 100, 115, 100, 105, 100, 230, 210, 80, 110, 85, 100, 100, 130, 110)
        widths.forEachIndexed { idx, px ->
            requests += columnWidthRequest(sheetId, idx, idx + 1, px)
        }

        // Storage State badges (col 8 = I)
        requests += conditionalTextEquals(sheetId, 1, 200, 8, "Peak / Open", COLOR_GREEN_SOFT, COLOR_GREEN, bold = true)
        requests += conditionalTextEquals(sheetId, 1, 200, 8, "Resting", COLOR_AMBER_SOFT, COLOR_AMBER, bold = true)
        requests += conditionalTextEquals(sheetId, 1, 200, 8, "Frozen", COLOR_FROZEN_SOFT, COLOR_FROZEN_BLUE, bold = true)

        return requests
    }

    private fun buildDashboardSetupRequests(sheetId: Int): List<JsonObject> {
        val requests = mutableListOf<JsonObject>()
        val brewTab = "'${SyncRowMapper.TAB_BREW_LOG}'"

        // Parchment canvas fill
        requests += repeatCellFormat(
            sheetId, 0, 55, 0, 14,
            bgColor = COLOR_PARCHMENT,
            fgColor = COLOR_ESPRESSO_INK,
            fontSize = 10
        )

        // Banner merge & styling (A1:L2)
        requests += mergeCells(sheetId, 0, 1, 0, 12)
        requests += mergeCells(sheetId, 1, 2, 0, 12)
        requests += writeStyledCell(
            sheetId, 0, 0,
            SheetCell.Str("BrewLog — Coffee Dial-In Dashboard"),
            bgColor = COLOR_ESPRESSO_INK, fgColor = COLOR_PARCHMENT, fontSize = 18, bold = true
        )
        requests += writeStyledCell(
            sheetId, 1, 0,
            SheetCell.Str("Two-way synced with BrewLog Android  •  Edit Brew Log or Beans Shelf freely — changes sync back"),
            bgColor = COLOR_ESPRESSO_INK, fgColor = COLOR_CREMA, fontSize = 10, italic = true
        )
        requests += rowHeightRequest(sheetId, 0, 1, 38)
        requests += rowHeightRequest(sheetId, 1, 2, 24)
        requests += rowHeightRequest(sheetId, 3, 4, 22)
        requests += rowHeightRequest(sheetId, 4, 5, 36)

        // 6 KPI Cards across cols A..L (2 cols each)
        data class KpiCard(val col: Int, val label: String, val formula: String, val numFmt: String? = null)
        val kpis = listOf(
            KpiCard(0, "TOTAL BREWS", "=COUNTA($brewTab!C2:C)", "#,##0"),
            KpiCard(2, "DIALED IN ✓", "=COUNTIF($brewTab!AC2:AC,TRUE)", "#,##0"),
            KpiCard(4, "FAVORITES ★", "=COUNTIF($brewTab!AD2:AD,TRUE)", "#,##0"),
            KpiCard(6, "AVG EY %", "=IFERROR(AVERAGE($brewTab!AB2:AB),\"—\")", "0.0\"%\""),
            KpiCard(8, "AVG SENSORY", "=IFERROR(AVERAGE($brewTab!Z2:Z),\"—\")", "0.00"),
            KpiCard(10, "ESPRESSO / FILTER", "=COUNTIF($brewTab!E2:E,\"Espresso\")&\" / \"&COUNTIF($brewTab!E2:E,\"Filter\")")
        )
        kpis.forEach { kpi ->
            requests += mergeCells(sheetId, 3, 4, kpi.col, kpi.col + 2)
            requests += mergeCells(sheetId, 4, 5, kpi.col, kpi.col + 2)
            requests += writeStyledCell(
                sheetId, 3, kpi.col,
                SheetCell.Str(kpi.label),
                bgColor = COLOR_WHITE, fgColor = COLOR_GOLD, fontSize = 9, bold = true, hAlign = "CENTER"
            )
            requests += writeStyledCell(
                sheetId, 4, kpi.col,
                SheetCell.Formula(kpi.formula),
                bgColor = COLOR_WHITE, fgColor = COLOR_ESPRESSO_INK, fontSize = 16, bold = true, hAlign = "CENTER",
                numFormatPattern = kpi.numFmt
            )
            requests += boxBorderRequest(sheetId, 3, 5, kpi.col, kpi.col + 2, COLOR_BORDER)
        }

        // Extraction Balance Table (A8:B14)
        requests += mergeCells(sheetId, 7, 8, 0, 3)
        requests += writeStyledCell(
            sheetId, 7, 0, SheetCell.Str("Extraction Balance"),
            bgColor = COLOR_ESPRESSO_INK, fgColor = COLOR_PARCHMENT, fontSize = 11, bold = true
        )
        requests += writeStyledCell(sheetId, 8, 0, SheetCell.Str("Extraction"), bgColor = COLOR_CREMA, fgColor = COLOR_ESPRESSO_INK, fontSize = 10, bold = true)
        requests += writeStyledCell(sheetId, 8, 1, SheetCell.Str("Brews"), bgColor = COLOR_CREMA, fgColor = COLOR_ESPRESSO_INK, fontSize = 10, bold = true, hAlign = "RIGHT")
        requests += writeStyledCell(sheetId, 8, 2, SheetCell.Str("Share"), bgColor = COLOR_CREMA, fgColor = COLOR_ESPRESSO_INK, fontSize = 10, bold = true, hAlign = "RIGHT")

        val extractionLevels = listOf("Under-Extracted", "Slightly Under", "Balanced", "Slightly Over", "Over-Extracted")
        extractionLevels.forEachIndexed { idx, label ->
            val r = 9 + idx
            val rowNum = r + 1
            requests += writeStyledCell(sheetId, r, 0, SheetCell.Str(label), bgColor = COLOR_WHITE, fgColor = COLOR_ESPRESSO_INK, fontSize = 10)
            requests += writeStyledCell(sheetId, r, 1, SheetCell.Formula("=COUNTIF($brewTab!U2:U,A$rowNum)"), bgColor = COLOR_WHITE, fgColor = COLOR_ESPRESSO_INK, fontSize = 10, hAlign = "RIGHT")
            requests += writeStyledCell(sheetId, r, 2, SheetCell.Formula("=IFERROR(B$rowNum/\$A\$5,0)"), bgColor = COLOR_WHITE, fgColor = COLOR_MUTED_TEXT, fontSize = 10, hAlign = "RIGHT", numFormatPattern = "0%")
        }
        requests += boxBorderRequest(sheetId, 8, 14, 0, 3, COLOR_BORDER)

        // Brew Style Breakdown Table (A16:C22)
        requests += mergeCells(sheetId, 15, 16, 0, 3)
        requests += writeStyledCell(
            sheetId, 15, 0, SheetCell.Str("Brew Styles & Methods"),
            bgColor = COLOR_ESPRESSO_INK, fgColor = COLOR_PARCHMENT, fontSize = 11, bold = true
        )
        requests += writeStyledCell(sheetId, 16, 0, SheetCell.Str("Style"), bgColor = COLOR_CREMA, fgColor = COLOR_ESPRESSO_INK, fontSize = 10, bold = true)
        requests += writeStyledCell(sheetId, 16, 1, SheetCell.Str("Brews"), bgColor = COLOR_CREMA, fgColor = COLOR_ESPRESSO_INK, fontSize = 10, bold = true, hAlign = "RIGHT")
        requests += writeStyledCell(sheetId, 16, 2, SheetCell.Str("Share"), bgColor = COLOR_CREMA, fgColor = COLOR_ESPRESSO_INK, fontSize = 10, bold = true, hAlign = "RIGHT")

        val styles = listOf(
            "Substance Bloom" to "=COUNTIF($brewTab!F2:F,\"Substance Bloom\")",
            "Classic 9-Bar" to "=COUNTIF($brewTab!F2:F,\"Classic 9-Bar\")",
            "Turbo Shot" to "=COUNTIF($brewTab!F2:F,\"Turbo Shot\")",
            "Filter Concentrate" to "=COUNTIF($brewTab!F2:F,\"Filter Concentrate\")",
            "Filter / Pour-Over" to "=COUNTIF($brewTab!E2:E,\"Filter\")"
        )
        styles.forEachIndexed { idx, (label, formula) ->
            val r = 17 + idx
            val rowNum = r + 1
            requests += writeStyledCell(sheetId, r, 0, SheetCell.Str(label), bgColor = COLOR_WHITE, fgColor = COLOR_ESPRESSO_INK, fontSize = 10)
            requests += writeStyledCell(sheetId, r, 1, SheetCell.Formula(formula), bgColor = COLOR_WHITE, fgColor = COLOR_ESPRESSO_INK, fontSize = 10, hAlign = "RIGHT")
            requests += writeStyledCell(sheetId, r, 2, SheetCell.Formula("=IFERROR(B$rowNum/\$A\$5,0)"), bgColor = COLOR_WHITE, fgColor = COLOR_MUTED_TEXT, fontSize = 10, hAlign = "RIGHT", numFormatPattern = "0%")
        }
        requests += boxBorderRequest(sheetId, 16, 22, 0, 3, COLOR_BORDER)

        // Chart 1: Extraction Balance Column Chart (anchored at D8)
        requests += buildJsonObject {
            put("addChart", buildJsonObject {
                put("chart", buildJsonObject {
                    put("spec", buildJsonObject {
                        put("title", "Extraction Balance Distribution")
                        put("backgroundColor", COLOR_WHITE)
                        put("basicChart", buildJsonObject {
                            put("chartType", "COLUMN")
                            put("legendPosition", "NO_LEGEND")
                            put("headerCount", 1)
                            put("domains", buildJsonArray {
                                add(buildJsonObject {
                                    put("domain", buildJsonObject {
                                        put("sourceRange", buildJsonObject {
                                            put("sources", buildJsonArray { add(gridRange(sheetId, 8, 14, 0, 1)) })
                                        })
                                    })
                                })
                            })
                            put("series", buildJsonArray {
                                add(buildJsonObject {
                                    put("series", buildJsonObject {
                                        put("sourceRange", buildJsonObject {
                                            put("sources", buildJsonArray { add(gridRange(sheetId, 8, 14, 1, 2)) })
                                        })
                                    })
                                    put("color", COLOR_GOLD)
                                })
                            })
                        })
                    })
                    put("position", buildJsonObject {
                        put("overlayPosition", buildJsonObject {
                            put("anchorCell", gridCoord(sheetId, 7, 3))
                            put("widthPixels", 420)
                            put("heightPixels", 295)
                        })
                    })
                })
            })
        }

        // Chart 2: Brew Style Donut Chart (anchored at I8)
        requests += buildJsonObject {
            put("addChart", buildJsonObject {
                put("chart", buildJsonObject {
                    put("spec", buildJsonObject {
                        put("title", "Brew Styles Breakdown")
                        put("backgroundColor", COLOR_WHITE)
                        put("pieChart", buildJsonObject {
                            put("legendPosition", "RIGHT_LEGEND")
                            put("pieHole", 0.45)
                            put("domain", buildJsonObject {
                                put("sourceRange", buildJsonObject {
                                    put("sources", buildJsonArray { add(gridRange(sheetId, 16, 22, 0, 1)) })
                                })
                            })
                            put("series", buildJsonObject {
                                put("sourceRange", buildJsonObject {
                                    put("sources", buildJsonArray { add(gridRange(sheetId, 16, 22, 1, 2)) })
                                })
                            })
                        })
                    })
                    put("position", buildJsonObject {
                        put("overlayPosition", buildJsonObject {
                            put("anchorCell", gridCoord(sheetId, 7, 8))
                            put("widthPixels", 400)
                            put("heightPixels", 295)
                        })
                    })
                })
            })
        }

        // Top Coffees Leaderboard (Row 24 header, Row 25 subheaders, Row 26 QUERY)
        requests += mergeCells(sheetId, 23, 24, 0, 6)
        requests += writeStyledCell(
            sheetId, 23, 0, SheetCell.Str("Top Coffees Leaderboard"),
            bgColor = COLOR_ESPRESSO_INK, fgColor = COLOR_PARCHMENT, fontSize = 11, bold = true
        )
        listOf("Coffee", "Roaster", "Brews", "Avg Ratio", "Avg Score", "Avg EY %").forEachIndexed { idx, h ->
            requests += writeStyledCell(sheetId, 24, idx, SheetCell.Str(h), bgColor = COLOR_CREMA, fgColor = COLOR_ESPRESSO_INK, fontSize = 10, bold = true)
        }
        requests += writeStyledCell(
            sheetId, 25, 0,
            SheetCell.Formula(
                "=IFERROR(QUERY($brewTab!C2:AB,\"SELECT C, D, COUNT(C), AVG(M), AVG(Z), AVG(AB) WHERE C IS NOT NULL GROUP BY C, D ORDER BY COUNT(C) DESC LIMIT 10 LABEL COUNT(C) '', AVG(M) '', AVG(Z) '', AVG(AB) ''\",0),\"Log your first brew to see top coffees\")"
            ),
            bgColor = COLOR_WHITE, fgColor = COLOR_ESPRESSO_INK, fontSize = 10
        )

        // Dialed-In Recipes Quick Reference (Row 38 header, Row 39 subheaders, Row 40 QUERY)
        requests += mergeCells(sheetId, 37, 38, 0, 10)
        requests += writeStyledCell(
            sheetId, 37, 0, SheetCell.Str("Dialed-In Recipes Quick Reference"),
            bgColor = COLOR_GREEN, fgColor = COLOR_WHITE, fontSize = 11, bold = true
        )
        listOf("Coffee", "Method", "Grind", "Dose (g)", "Yield (g)", "Ratio", "Time (s)", "Temp (°C)", "Score", "Tasting Notes")
            .forEachIndexed { idx, h ->
                requests += writeStyledCell(sheetId, 38, idx, SheetCell.Str(h), bgColor = COLOR_GREEN_SOFT, fgColor = COLOR_ESPRESSO_INK, fontSize = 10, bold = true)
            }
        requests += writeStyledCell(
            sheetId, 39, 0,
            SheetCell.Formula(
                "=IFERROR(QUERY($brewTab!A2:AF,\"SELECT C, E, J, K, L, M, O, Q, Z, AF WHERE AC = TRUE ORDER BY A DESC LIMIT 12 LABEL C '', E '', J '', K '', L '', M '', O '', Q '', Z '', AF ''\",0),\"Mark a brew Dialed In to pin its recipe here\")"
            ),
            bgColor = COLOR_WHITE, fgColor = COLOR_ESPRESSO_INK, fontSize = 10
        )

        // Dashboard column widths
        val dashWidths = listOf(165, 115, 85, 85, 85, 85, 85, 85, 85, 220, 95, 95)
        dashWidths.forEachIndexed { idx, px ->
            requests += columnWidthRequest(sheetId, idx, idx + 1, px)
        }

        return requests
    }

    private fun buildExplorerSetupRequests(sheetId: Int): List<JsonObject> {
        val requests = mutableListOf<JsonObject>()
        val brewTab = "'${SyncRowMapper.TAB_BREW_LOG}'"

        requests += repeatCellFormat(sheetId, 0, 45, 0, 12, bgColor = COLOR_PARCHMENT, fgColor = COLOR_ESPRESSO_INK, fontSize = 10)
        requests += mergeCells(sheetId, 0, 1, 0, 11)
        requests += mergeCells(sheetId, 1, 2, 0, 11)
        requests += writeStyledCell(
            sheetId, 0, 0, SheetCell.Str("Dial-In Explorer — Single Coffee Progression"),
            bgColor = COLOR_ESPRESSO_INK, fgColor = COLOR_PARCHMENT, fontSize = 16, bold = true
        )
        requests += writeStyledCell(
            sheetId, 1, 0, SheetCell.Str("Choose any coffee below to compare every shot's grind, ratio, bloom, time, and tasting notes"),
            bgColor = COLOR_ESPRESSO_INK, fgColor = COLOR_CREMA, fontSize = 10, italic = true
        )
        requests += rowHeightRequest(sheetId, 0, 1, 34)
        requests += rowHeightRequest(sheetId, 1, 2, 22)

        // Interactive dropdown selector at B4 (row 3, col 1)
        requests += writeStyledCell(
            sheetId, 3, 0, SheetCell.Str("Select Coffee:"),
            bgColor = COLOR_PARCHMENT, fgColor = COLOR_ESPRESSO_INK, fontSize = 11, bold = true, hAlign = "RIGHT"
        )
        requests += mergeCells(sheetId, 3, 4, 1, 5)
        requests += writeStyledCell(
            sheetId, 3, 1, SheetCell.Str(""),
            bgColor = COLOR_GOLD_SOFT, fgColor = COLOR_ESPRESSO_INK, fontSize = 11, bold = true
        )
        requests += boxBorderRequest(sheetId, 3, 4, 1, 5, COLOR_GOLD)
        requests += buildJsonObject {
            put("setDataValidation", buildJsonObject {
                put("range", gridRange(sheetId, 3, 4, 1, 2))
                put("rule", buildJsonObject {
                    put("condition", buildJsonObject {
                        put("type", "ONE_OF_RANGE")
                        put("values", buildJsonArray {
                            add(buildJsonObject { put("userEnteredValue", "=$brewTab!C2:C") })
                        })
                    })
                    put("showCustomUi", true)
                    put("strict", false)
                })
            })
        }

        // Selected-coffee KPI strip (rows 5..6)
        val explorerKpis = listOf(
            Triple(0, "SHOTS LOGGED", "=IF(B4=\"\",\"—\",COUNTIF($brewTab!C2:C,B4))"),
            Triple(2, "DIALED IN", "=IF(B4=\"\",\"—\",COUNTIFS($brewTab!C2:C,B4,$brewTab!AC2:AC,TRUE))"),
            Triple(4, "BEST SCORE", "=IF(B4=\"\",\"—\",IFERROR(MAXIFS($brewTab!Z2:Z,$brewTab!C2:C,B4),\"—\"))"),
            Triple(6, "AVG EY %", "=IF(B4=\"\",\"—\",IFERROR(AVERAGEIFS($brewTab!AB2:AB,$brewTab!C2:C,B4),\"—\"))")
        )
        explorerKpis.forEach { (col, label, formula) ->
            requests += mergeCells(sheetId, 5, 6, col, col + 2)
            requests += mergeCells(sheetId, 6, 7, col, col + 2)
            requests += writeStyledCell(sheetId, 5, col, SheetCell.Str(label), bgColor = COLOR_WHITE, fgColor = COLOR_GOLD, fontSize = 9, bold = true, hAlign = "CENTER")
            requests += writeStyledCell(sheetId, 6, col, SheetCell.Formula(formula), bgColor = COLOR_WHITE, fgColor = COLOR_ESPRESSO_INK, fontSize = 14, bold = true, hAlign = "CENTER")
            requests += boxBorderRequest(sheetId, 5, 7, col, col + 2, COLOR_BORDER)
        }

        // Chronological shot comparison table (Row 8 header, Row 9 QUERY)
        val headers = listOf("Date", "Method", "Grind", "Dose (g)", "Yield (g)", "Ratio", "Bloom (s)", "Time (s)", "Temp (°C)", "Extraction", "Tasting Notes")
        headers.forEachIndexed { idx, h ->
            requests += writeStyledCell(sheetId, 8, idx, SheetCell.Str(h), bgColor = COLOR_ESPRESSO_INK, fgColor = COLOR_PARCHMENT, fontSize = 10, bold = true)
        }
        requests += writeStyledCell(
            sheetId, 9, 0,
            SheetCell.Formula(
                "=IF(B4=\"\",\"Pick a coffee above to inspect its dial-in progression\",IFERROR(QUERY($brewTab!A2:AF,\"SELECT A, E, J, K, L, M, N, O, Q, U, AF WHERE C = '\"&SUBSTITUTE(B4,\"'\",\"''\")&\"' ORDER BY A DESC, B DESC LABEL A '', E '', J '', K '', L '', M '', N '', O '', Q '', U '', AF ''\",0),\"No brews logged for this coffee yet\"))"
            ),
            bgColor = COLOR_WHITE, fgColor = COLOR_ESPRESSO_INK, fontSize = 10
        )

        val widths = listOf(105, 88, 76, 78, 78, 78, 82, 78, 82, 130, 260)
        widths.forEachIndexed { idx, px ->
            requests += columnWidthRequest(sheetId, idx, idx + 1, px)
        }

        return requests
    }

    // ---- JSON Builder Helpers ----

    private fun rgb(r: Int, g: Int, b: Int): JsonObject = buildJsonObject {
        put("red", r / 255.0)
        put("green", g / 255.0)
        put("blue", b / 255.0)
    }

    private fun sheetSpec(
        sheetId: Int,
        title: String,
        index: Int,
        rowCount: Int,
        colCount: Int,
        frozenRowCount: Int = 0,
        frozenColCount: Int = 0,
        hideGridLines: Boolean = false,
        hidden: Boolean = false,
        tabColor: JsonObject
    ): JsonObject = buildJsonObject {
        put("properties", buildJsonObject {
            put("sheetId", sheetId)
            put("title", title)
            put("index", index)
            if (hidden) put("hidden", true)
            put("tabColor", tabColor)
            put("gridProperties", buildJsonObject {
                put("rowCount", rowCount)
                put("columnCount", colCount)
                put("frozenRowCount", frozenRowCount)
                put("frozenColumnCount", frozenColCount)
                put("hideGridlines", hideGridLines)
            })
        })
    }

    private fun gridRange(sheetId: Int, startRow: Int, endRow: Int, startCol: Int, endCol: Int): JsonObject =
        buildJsonObject {
            put("sheetId", sheetId)
            put("startRowIndex", startRow)
            put("endRowIndex", endRow)
            put("startColumnIndex", startCol)
            put("endColumnIndex", endCol)
        }

    private fun gridCoord(sheetId: Int, row: Int, col: Int): JsonObject = buildJsonObject {
        put("sheetId", sheetId)
        put("rowIndex", row)
        put("columnIndex", col)
    }

    private fun headerRowRequest(sheetId: Int, headers: List<String>): JsonObject = buildJsonObject {
        put("updateCells", buildJsonObject {
            put("start", gridCoord(sheetId, 0, 0))
            put("fields", "userEnteredValue,userEnteredFormat")
            put("rows", buildJsonArray {
                add(buildJsonObject {
                    put("values", buildJsonArray {
                        headers.forEach { title ->
                            add(buildJsonObject {
                                put("userEnteredValue", buildJsonObject { put("stringValue", title) })
                                put("userEnteredFormat", buildJsonObject {
                                    put("backgroundColor", COLOR_ESPRESSO_INK)
                                    put("verticalAlignment", "MIDDLE")
                                    put("wrapStrategy", "WRAP")
                                    put("textFormat", buildJsonObject {
                                        put("foregroundColor", COLOR_PARCHMENT)
                                        put("bold", true)
                                        put("fontSize", 10)
                                    })
                                })
                            })
                        }
                    })
                })
            })
        })
    }

    private fun bandingRequest(sheetId: Int, startRow: Int, endRow: Int, startCol: Int, endCol: Int): JsonObject =
        buildJsonObject {
            put("addBanding", buildJsonObject {
                put("bandedRange", buildJsonObject {
                    put("range", gridRange(sheetId, startRow, endRow, startCol, endCol))
                    put("rowProperties", buildJsonObject {
                        put("headerColor", COLOR_ESPRESSO_INK)
                        put("firstBandColor", COLOR_PARCHMENT)
                        put("secondBandColor", COLOR_PARCHMENT_ALT)
                    })
                })
            })
        }

    private fun columnWidthRequest(sheetId: Int, startCol: Int, endCol: Int, pixelSize: Int): JsonObject =
        buildJsonObject {
            put("updateDimensionProperties", buildJsonObject {
                put("range", buildJsonObject {
                    put("sheetId", sheetId)
                    put("dimension", "COLUMNS")
                    put("startIndex", startCol)
                    put("endIndex", endCol)
                })
                put("properties", buildJsonObject { put("pixelSize", pixelSize) })
                put("fields", "pixelSize")
            })
        }

    private fun rowHeightRequest(sheetId: Int, startRow: Int, endRow: Int, pixelSize: Int): JsonObject =
        buildJsonObject {
            put("updateDimensionProperties", buildJsonObject {
                put("range", buildJsonObject {
                    put("sheetId", sheetId)
                    put("dimension", "ROWS")
                    put("startIndex", startRow)
                    put("endIndex", endRow)
                })
                put("properties", buildJsonObject { put("pixelSize", pixelSize) })
                put("fields", "pixelSize")
            })
        }

    private fun numberFormatRequest(
        sheetId: Int,
        startRow: Int,
        endRow: Int,
        startCol: Int,
        endCol: Int,
        type: String,
        pattern: String
    ): JsonObject = buildJsonObject {
        put("repeatCell", buildJsonObject {
            put("range", gridRange(sheetId, startRow, endRow, startCol, endCol))
            put("cell", buildJsonObject {
                put("userEnteredFormat", buildJsonObject {
                    put("numberFormat", buildJsonObject {
                        put("type", type)
                        put("pattern", pattern)
                    })
                })
            })
            put("fields", "userEnteredFormat.numberFormat")
        })
    }

    private fun conditionalTextEquals(
        sheetId: Int,
        startRow: Int,
        endRow: Int,
        col: Int,
        value: String,
        bgColor: JsonObject,
        fgColor: JsonObject,
        bold: Boolean
    ): JsonObject = buildJsonObject {
        put("addConditionalFormatRule", buildJsonObject {
            put("index", 0)
            put("rule", buildJsonObject {
                put("ranges", buildJsonArray { add(gridRange(sheetId, startRow, endRow, col, col + 1)) })
                put("booleanRule", buildJsonObject {
                    put("condition", buildJsonObject {
                        put("type", "TEXT_EQ")
                        put("values", buildJsonArray {
                            add(buildJsonObject { put("userEnteredValue", value) })
                        })
                    })
                    put("format", buildJsonObject {
                        put("backgroundColor", bgColor)
                        put("textFormat", buildJsonObject {
                            put("foregroundColor", fgColor)
                            put("bold", bold)
                        })
                    })
                })
            })
        })
    }

    private fun repeatCellFormat(
        sheetId: Int,
        startRow: Int,
        endRow: Int,
        startCol: Int,
        endCol: Int,
        bgColor: JsonObject,
        fgColor: JsonObject,
        fontSize: Int
    ): JsonObject = buildJsonObject {
        put("repeatCell", buildJsonObject {
            put("range", gridRange(sheetId, startRow, endRow, startCol, endCol))
            put("cell", buildJsonObject {
                put("userEnteredFormat", buildJsonObject {
                    put("backgroundColor", bgColor)
                    put("textFormat", buildJsonObject {
                        put("foregroundColor", fgColor)
                        put("fontSize", fontSize)
                    })
                })
            })
            put("fields", "userEnteredFormat(backgroundColor,textFormat)")
        })
    }

    private fun mergeCells(sheetId: Int, startRow: Int, endRow: Int, startCol: Int, endCol: Int): JsonObject =
        buildJsonObject {
            put("mergeCells", buildJsonObject {
                put("range", gridRange(sheetId, startRow, endRow, startCol, endCol))
                put("mergeType", "MERGE_ALL")
            })
        }

    private fun writeStyledCell(
        sheetId: Int,
        row: Int,
        col: Int,
        cell: SheetCell,
        bgColor: JsonObject,
        fgColor: JsonObject,
        fontSize: Int,
        bold: Boolean = false,
        italic: Boolean = false,
        hAlign: String = "LEFT",
        numFormatPattern: String? = null
    ): JsonObject = buildJsonObject {
        put("updateCells", buildJsonObject {
            put("start", gridCoord(sheetId, row, col))
            put("fields", "userEnteredValue,userEnteredFormat")
            put("rows", buildJsonArray {
                add(buildJsonObject {
                    put("values", buildJsonArray {
                        add(buildJsonObject {
                            put("userEnteredValue", cell.toCellDataJson()["userEnteredValue"]!!)
                            put("userEnteredFormat", buildJsonObject {
                                put("backgroundColor", bgColor)
                                put("horizontalAlignment", hAlign)
                                put("verticalAlignment", "MIDDLE")
                                put("textFormat", buildJsonObject {
                                    put("foregroundColor", fgColor)
                                    put("fontSize", fontSize)
                                    put("bold", bold)
                                    put("italic", italic)
                                })
                                if (numFormatPattern != null) {
                                    put("numberFormat", buildJsonObject {
                                        put("type", "NUMBER")
                                        put("pattern", numFormatPattern)
                                    })
                                }
                            })
                        })
                    })
                })
            })
        })
    }

    private fun boxBorderRequest(
        sheetId: Int,
        startRow: Int,
        endRow: Int,
        startCol: Int,
        endCol: Int,
        color: JsonObject
    ): JsonObject {
        val border = buildJsonObject {
            put("style", "SOLID")
            put("color", color)
        }
        return buildJsonObject {
            put("updateBorders", buildJsonObject {
                put("range", gridRange(sheetId, startRow, endRow, startCol, endCol))
                put("top", border)
                put("bottom", border)
                put("left", border)
                put("right", border)
            })
        }
    }
}

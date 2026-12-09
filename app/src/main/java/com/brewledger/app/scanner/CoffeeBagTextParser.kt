package com.brewledger.app.scanner

import com.brewledger.app.data.RoastLevel
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pure-Kotlin, layout-aware specialty coffee bag parser.
 * Combines front + back OCR pages using spatial typography (line height / position),
 * multilingual EN/FR label keys, regexes (dates, weights, altitudes), and specialty
 * coffee lexicons (origins, varietals, processes, roast levels, tasting notes).
 */
object CoffeeBagTextParser {

    private data class IndexedLine(
        val side: BagSide,
        val index: Int,
        val line: OcrLine,
        val normalized: String
    )

    fun parse(
        frontPage: OcrPage?,
        backPage: OcrPage?,
        zoneId: ZoneId = ZoneId.systemDefault(),
        referenceYear: Int = LocalDate.now(zoneId).year
    ): ScannedBagDraft {
        val allIndexed = buildList {
            frontPage?.lines?.forEachIndexed { idx, line ->
                add(IndexedLine(BagSide.FRONT, idx, line, cleanLine(line.text)))
            }
            backPage?.lines?.forEachIndexed { idx, line ->
                add(IndexedLine(BagSide.BACK, idx, line, cleanLine(line.text)))
            }
        }.filter { it.normalized.isNotBlank() }

        if (allIndexed.isEmpty()) return ScannedBagDraft()

        val allLines = allIndexed.map { it.normalized }
        val combinedText = allLines.joinToString("\n")
        val usedIndices = mutableSetOf<Pair<BagSide, Int>>()

        // 1. Key-value label extraction (handles "Origin: Ethiopia" or "Origin\nEthiopia")
        val kvPairs = extractKeyValues(allIndexed, usedIndices)

        // 2. Bag weight (grams, kg, oz, lb)
        val bagWeightGrams = extractBagWeightGrams(allLines)

        // 3. Roast date
        val roastDateEpochMillis = extractRoastDateMillis(allLines, zoneId, referenceYear)

        // 4. Altitude
        val altitude = kvPairs["altitude"]?.let { normalizeAltitude(it) }
            ?: extractAltitude(allLines)

        // 5. Process
        val process = kvPairs["process"]?.let { cleanMetadataValue(it) }
            ?: extractProcess(allIndexed, usedIndices)

        // 6. Variety / Varietal
        val variety = kvPairs["variety"]?.let { cleanMetadataValue(it) }
            ?: extractVariety(allIndexed, usedIndices)

        // 7. Origin (country + optional region)
        val origin = kvPairs["origin"]?.let { cleanMetadataValue(it) }
            ?: extractOrigin(allIndexed, usedIndices)

        // 8. Roast level
        val roastLevel = kvPairs["roast"]?.let { inferRoastLevel(it) }
            ?: inferRoastLevel(combinedText)

        // 9. Tasting notes
        val tastingNotes = kvPairs["notes"]?.let { normalizeTastingNotes(it) }
            ?: extractTastingNotes(allIndexed, usedIndices)

        // 10. Producer / Farm (optional extra context for comments or name)
        val producer = kvPairs["producer"]?.let { cleanMetadataValue(it) }.orEmpty()

        // 11. Roaster & Coffee Name (front-bag spatial prominence + roaster keywords)
        val (roaster, name) = extractRoasterAndName(
            frontPage = frontPage,
            allIndexed = allIndexed,
            usedIndices = usedIndices,
            kvRoaster = kvPairs["roaster"]?.let { cleanMetadataValue(it) },
            kvName = kvPairs["name"]?.let { cleanMetadataValue(it) },
            origin = origin,
            producer = producer
        )

        val comments = buildString {
            if (producer.isNotBlank() &&
                !name.contains(producer, ignoreCase = true) &&
                !origin.contains(producer, ignoreCase = true)
            ) {
                append("Producer: ").append(producer)
            }
        }

        return ScannedBagDraft(
            name = name,
            roaster = roaster,
            origin = origin,
            altitude = altitude,
            roastLevelName = roastLevel?.name,
            roastDateEpochMillis = roastDateEpochMillis,
            variety = variety,
            process = process,
            tastingNotes = tastingNotes,
            bagWeightGrams = bagWeightGrams,
            comments = comments
        )
    }

    // -------------------------------------------------------------------------
    // Key-Value Label Extraction
    // -------------------------------------------------------------------------

    private val labelKeyMatchers: List<Pair<String, Regex>> = listOf(
        "roaster" to Regex("^(roaster|roasted\\s+by|torr[ée]facteur|torr[ée]fi[ée]\\s+par)(?=\\s|[:\\-–]|$)(?:\\s*[:\\-–]\\s*(.+)|\\s*)$", RegexOption.IGNORE_CASE),
        "name" to Regex("^(coffee|lot|name|nom|caf[ée])(?=\\s|[:\\-–]|$)\\s*[:\\-–]\\s*(.+)$", RegexOption.IGNORE_CASE),
        "origin" to Regex("^(origine|origin|country|pays|r[ée]gion|region|terroir|provenance)(?=\\s|[:\\-–]|$)(?:\\s*[:\\-–]\\s*(.+)|\\s*)$", RegexOption.IGNORE_CASE),
        "altitude" to Regex("^(altitude|elevation|[ée]l[ée]vation|alt\\.?)(?=\\s|[:\\-–]|$)(?:\\s*[:\\-–]\\s*(.+)|\\s*)$", RegexOption.IGNORE_CASE),
        "process" to Regex("^(processing|process|proc[ée]d[ée]|traitement|m[ée]thode|method)(?=\\s|[:\\-–]|$)(?:\\s*[:\\-–]\\s*(.+)|\\s*)$", RegexOption.IGNORE_CASE),
        "variety" to Regex("^(variet(?:ies|al|y)|vari[ée]t[ée]s?|cultivar)(?=\\s|[:\\-–]|$)(?:\\s*[:\\-–]\\s*(.+)|\\s*)$", RegexOption.IGNORE_CASE),
        "roast" to Regex("^(roast\\s*(?:level|profile|style)?|torr[ée]faction)(?=\\s|[:\\-–]|$)(?:\\s*[:\\-–]\\s*(.+)|\\s*)$", RegexOption.IGNORE_CASE),
        "notes" to Regex("^(tasting\\s*notes?|flavou?r\\s*notes?|cup\\s*notes?|notes?\\s*de\\s*d[ée]gustation|ar[ôo]mes?|taste\\s*notes?|notes?)(?=\\s|[:\\-–]|$)(?:\\s*[:\\-–]\\s*(.+)|\\s*)$", RegexOption.IGNORE_CASE),
        "producer" to Regex("^(producer|producteur|farm|ferme|finca|estate|washing\\s*station|station|coop[ée]rative|cooperative)(?=\\s|[:\\-–]|$)(?:\\s*[:\\-–]\\s*(.+)|\\s*)$", RegexOption.IGNORE_CASE)
    )

    private fun extractKeyValues(
        lines: List<IndexedLine>,
        usedIndices: MutableSet<Pair<BagSide, Int>>
    ): Map<String, String> {
        val result = mutableMapOf<String, String>()
        var i = 0
        while (i < lines.size) {
            val current = lines[i]
            var matched = false
            for ((key, regex) in labelKeyMatchers) {
                val match = regex.matchEntire(current.normalized) ?: continue
                val inlineValue = match.groupValues.getOrNull(2)?.trim().orEmpty()
                if (inlineValue.isNotEmpty()) {
                    if (key !in result) {
                        result[key] = inlineValue
                        usedIndices.add(current.side to current.index)
                    }
                    matched = true
                    break
                } else if (i + 1 < lines.size && lines[i + 1].side == current.side) {
                    val next = lines[i + 1]
                    if (!isStandaloneLabelHeader(next.normalized)) {
                        if (key !in result) {
                            result[key] = next.normalized
                            usedIndices.add(current.side to current.index)
                            usedIndices.add(next.side to next.index)
                        }
                        i += 1
                        matched = true
                        break
                    }
                }
            }
            if (!matched) {
                // Continue scanning
            }
            i += 1
        }
        return result
    }

    private fun isStandaloneLabelHeader(text: String): Boolean {
        return labelKeyMatchers.any { (_, regex) ->
            val m = regex.matchEntire(text)
            m != null && m.groupValues.getOrNull(2)?.isBlank() == true
        }
    }

    // -------------------------------------------------------------------------
    // Weight Extraction
    // -------------------------------------------------------------------------

    private val weightGramsRegex = Regex(
        "(?:net\\s*(?:wt\\.?|weight)?|poids\\s*net|e\\s*)?\\b(\\d{2,4}(?:[.,]\\d)?)\\s*(g|gr|grams?|grammes?)\\b",
        RegexOption.IGNORE_CASE
    )
    private val weightKgRegex = Regex(
        "\\b(\\d(?:[.,]\\d{1,2})?)\\s*(kg|kilos?)\\b",
        RegexOption.IGNORE_CASE
    )
    private val weightOzRegex = Regex(
        "\\b(\\d{1,2}(?:[.,]\\d)?)\\s*(oz|ounces?)\\b",
        RegexOption.IGNORE_CASE
    )
    private val weightLbRegex = Regex(
        "\\b(\\d(?:[.,]\\d{1,2})?)\\s*(lb|lbs|pounds?)\\b",
        RegexOption.IGNORE_CASE
    )

    internal fun extractBagWeightGrams(lines: List<String>): Double? {
        val candidates = mutableListOf<Pair<Double, Int>>() // grams to priority
        for (line in lines) {
            val lower = line.lowercase(Locale.ROOT)
            val hasWeightCue = lower.contains("net") || lower.contains("weight") ||
                lower.contains("poids") || lower.contains("wt")
            val bonus = if (hasWeightCue) 10 else 0

            weightGramsRegex.findAll(line).forEach { m ->
                val value = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return@forEach
                if (value in 50.0..5000.0) {
                    val commonBagBonus = if (value in setOf(100.0, 125.0, 150.0, 200.0, 227.0, 250.0, 300.0, 340.0, 350.0, 454.0, 500.0, 1000.0)) 5 else 0
                    candidates.add(value to (bonus + commonBagBonus + 3))
                }
            }
            weightKgRegex.findAll(line).forEach { m ->
                val kg = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return@forEach
                val grams = (kg * 1000.0).roundToInt().toDouble()
                if (grams in 250.0..5000.0) {
                    candidates.add(grams to (bonus + 6))
                }
            }
            weightOzRegex.findAll(line).forEach { m ->
                val oz = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return@forEach
                if (oz in 2.0..80.0) {
                    val grams = (oz * 28.3495).roundToInt().toDouble()
                    candidates.add(grams to (bonus + 4))
                }
            }
            weightLbRegex.findAll(line).forEach { m ->
                val lb = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return@forEach
                if (lb in 0.25..10.0) {
                    val grams = (lb * 453.592).roundToInt().toDouble()
                    candidates.add(grams to (bonus + 4))
                }
            }
        }
        return candidates.maxByOrNull { it.second }?.first
    }

    // -------------------------------------------------------------------------
    // Roast Date Extraction
    // -------------------------------------------------------------------------

    private val isoDateRegex = Regex("\\b(20\\d{2})[-/.](0?[1-9]|1[0-2])[-/.](0?[1-9]|[12]\\d|3[01])\\b")
    private val dmyOrMdyRegex = Regex("\\b(0?[1-9]|[12]\\d|3[01])[-/.](0?[1-9]|[12]\\d|3[01])[-/.](20\\d{2}|\\d{2})\\b")
    private val dayMonthYearRegex = Regex(
        "\\b(0?[1-9]|[12]\\d|3[01])\\s+(jan(?:uary|vier)?|feb(?:ruary)?|f[ée]v(?:rier)?|mar(?:ch|s)?|apr(?:il)?|avr(?:il)?|may|mai|jun(?:e)?|juin|jul(?:y)?|juil(?:let)?|aug(?:ust)?|ao[ûu]t|sep(?:t(?:ember|embre)?)?|oct(?:ober|obre)?|nov(?:ember|embre)?|dec(?:ember)?|d[ée]c(?:embre)?)\\.?\\s*(20\\d{2}|\\d{2})?\\b",
        RegexOption.IGNORE_CASE
    )
    private val monthDayYearRegex = Regex(
        "\\b(jan(?:uary|vier)?|feb(?:ruary)?|f[ée]v(?:rier)?|mar(?:ch|s)?|apr(?:il)?|avr(?:il)?|may|mai|jun(?:e)?|juin|jul(?:y)?|juil(?:let)?|aug(?:ust)?|ao[ûu]t|sep(?:t(?:ember|embre)?)?|oct(?:ober|obre)?|nov(?:ember|embre)?|dec(?:ember)?|d[ée]c(?:embre)?)\\.?\\s+(0?[1-9]|[12]\\d|3[01])(?:st|nd|rd|th)?(?:,?\\s*(20\\d{2}|\\d{2}))?\\b",
        RegexOption.IGNORE_CASE
    )

    internal fun extractRoastDateMillis(
        lines: List<String>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        referenceYear: Int = LocalDate.now(zoneId).year
    ): Long? {
        val candidates = mutableListOf<Pair<LocalDate, Int>>() // date to priority

        lines.forEachIndexed { idx, line ->
            val lower = line.lowercase(Locale.ROOT)
            val prevLower = lines.getOrNull(idx - 1)?.lowercase(Locale.ROOT).orEmpty()
            val contextText = "$prevLower $lower"

            val isBestBefore = contextText.contains("best before") ||
                contextText.contains("use by") ||
                contextText.contains("exp") ||
                contextText.contains("ddm") ||
                contextText.contains("dluo") ||
                contextText.contains("à consommer") ||
                contextText.contains("a consommer")
            val isRoastDate = contextText.contains("roast") ||
                contextText.contains("torr") ||
                contextText.contains("röst") ||
                contextText.contains("tost")

            val baseScore = when {
                isRoastDate && !isBestBefore -> 20
                isBestBefore -> -10
                else -> 5
            }

            extractDatesFromLine(line, referenceYear).forEach { date ->
                if (date.year in (referenceYear - 2)..(referenceYear + 1)) {
                    candidates.add(date to baseScore)
                }
            }
        }

        val best = candidates.filter { it.second > 0 }.maxByOrNull { it.second }?.first ?: return null
        return best.atStartOfDay(zoneId).toInstant().toEpochMilli()
    }

    private fun extractDatesFromLine(line: String, referenceYear: Int): List<LocalDate> {
        val out = mutableListOf<LocalDate>()

        isoDateRegex.findAll(line).forEach { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return@forEach
            val mo = m.groupValues[2].toIntOrNull() ?: return@forEach
            val d = m.groupValues[3].toIntOrNull() ?: return@forEach
            safeLocalDate(y, mo, d)?.let { out.add(it) }
        }

        dmyOrMdyRegex.findAll(line).forEach { m ->
            val first = m.groupValues[1].toIntOrNull() ?: return@forEach
            val second = m.groupValues[2].toIntOrNull() ?: return@forEach
            val rawYear = m.groupValues[3].toIntOrNull() ?: return@forEach
            val year = if (rawYear < 100) 2000 + rawYear else rawYear
            // Disambiguate DD/MM vs MM/DD: default EU/international DD/MM unless second > 12
            val date = when {
                first > 12 && second <= 12 -> safeLocalDate(year, second, first)
                second > 12 && first <= 12 -> safeLocalDate(year, first, second)
                else -> safeLocalDate(year, second, first)
            }
            date?.let { out.add(it) }
        }

        dayMonthYearRegex.findAll(line).forEach { m ->
            val d = m.groupValues[1].toIntOrNull() ?: return@forEach
            val mo = parseMonthName(m.groupValues[2]) ?: return@forEach
            val rawY = m.groupValues[3].toIntOrNull()
            val y = when {
                rawY == null -> referenceYear
                rawY < 100 -> 2000 + rawY
                else -> rawY
            }
            safeLocalDate(y, mo, d)?.let { out.add(it) }
        }

        monthDayYearRegex.findAll(line).forEach { m ->
            val mo = parseMonthName(m.groupValues[1]) ?: return@forEach
            val d = m.groupValues[2].toIntOrNull() ?: return@forEach
            val rawY = m.groupValues[3].toIntOrNull()
            val y = when {
                rawY == null -> referenceYear
                rawY < 100 -> 2000 + rawY
                else -> rawY
            }
            safeLocalDate(y, mo, d)?.let { out.add(it) }
        }

        return out
    }

    private fun parseMonthName(raw: String): Int? {
        val s = raw.lowercase(Locale.ROOT).trimEnd('.')
        return when {
            s.startsWith("jan") -> 1
            s.startsWith("feb") || s.startsWith("fév") || s.startsWith("fev") -> 2
            s.startsWith("mar") -> 3
            s.startsWith("apr") || s.startsWith("avr") -> 4
            s == "may" || s == "mai" -> 5
            s.startsWith("jun") || s == "juin" -> 6
            s.startsWith("jul") || s.startsWith("juil") -> 7
            s.startsWith("aug") || s.startsWith("aoû") || s.startsWith("aou") -> 8
            s.startsWith("sep") -> 9
            s.startsWith("oct") -> 10
            s.startsWith("nov") -> 11
            s.startsWith("dec") || s.startsWith("déc") -> 12
            else -> null
        }
    }

    private fun safeLocalDate(year: Int, month: Int, day: Int): LocalDate? =
        runCatching { LocalDate.of(year, month, day) }.getOrNull()

    // -------------------------------------------------------------------------
    // Altitude Extraction
    // -------------------------------------------------------------------------

    private val altitudeRangeRegex = Regex(
        "\\b([12][,.]?\\d{3})\\s*[-–—to/]+\\s*([12][,.]?\\d{3})\\s*(?:m\\.?a\\.?s\\.?l\\.?|masl|m\\b|meters?|m[èe]tres?)",
        RegexOption.IGNORE_CASE
    )
    private val altitudeSingleRegex = Regex(
        "\\b([12][,.]?\\d{3})\\s*(?:m\\.?a\\.?s\\.?l\\.?|masl|m\\b|meters?|m[èe]tres?)",
        RegexOption.IGNORE_CASE
    )

    internal fun extractAltitude(lines: List<String>): String {
        for (line in lines) {
            altitudeRangeRegex.find(line)?.let { m ->
                val a = m.groupValues[1].replace(".", "").replace(",", "")
                val b = m.groupValues[2].replace(".", "").replace(",", "")
                return "${a}–${b}m"
            }
            altitudeSingleRegex.find(line)?.let { m ->
                val a = m.groupValues[1].replace(".", "").replace(",", "")
                return "${a}m"
            }
        }
        return ""
    }

    private fun normalizeAltitude(raw: String): String {
        val extracted = extractAltitude(listOf(raw))
        return extracted.ifBlank { cleanMetadataValue(raw) }
    }

    // -------------------------------------------------------------------------
    // Process, Variety, Origin, Roast Level, Tasting Notes
    // -------------------------------------------------------------------------

    private val processPatterns: List<Pair<Regex, String>> = listOf(
        Regex("\\bthermal\\s*shock\\b", RegexOption.IGNORE_CASE) to "Thermal Shock",
        Regex("\\bcarbonic\\s*maceration\\b|\\bmac[ée]ration\\s*carbonique\\b", RegexOption.IGNORE_CASE) to "Carbonic Maceration",
        Regex("\\banaerobic\\s*natural\\b|\\bnaturel\\s*ana[ée]robie\\b", RegexOption.IGNORE_CASE) to "Anaerobic Natural",
        Regex("\\banaerobic\\s*washed\\b|\\blav[ée]\\s*ana[ée]robie\\b", RegexOption.IGNORE_CASE) to "Anaerobic Washed",
        Regex("\\banaerobic\\s*honey\\b", RegexOption.IGNORE_CASE) to "Anaerobic Honey",
        Regex("\\banaerobic\\b|\\bana[ée]robie\\b", RegexOption.IGNORE_CASE) to "Anaerobic",
        Regex("\\bco[-\\s]?ferment(?:ed|ation)?\\b", RegexOption.IGNORE_CASE) to "Co-Fermented",
        Regex("\\bkoji\\b", RegexOption.IGNORE_CASE) to "Koji Fermented",
        Regex("\\bblack\\s*honey\\b", RegexOption.IGNORE_CASE) to "Black Honey",
        Regex("\\bred\\s*honey\\b", RegexOption.IGNORE_CASE) to "Red Honey",
        Regex("\\byellow\\s*honey\\b", RegexOption.IGNORE_CASE) to "Yellow Honey",
        Regex("\\bwhite\\s*honey\\b", RegexOption.IGNORE_CASE) to "White Honey",
        Regex("\\bhoney\\b|\\bmiel\\b", RegexOption.IGNORE_CASE) to "Honey",
        Regex("\\bwet[-\\s]?hulled\\b|\\bgiling\\s*basah\\b", RegexOption.IGNORE_CASE) to "Wet-Hulled",
        Regex("\\bsemi[-\\s]?washed\\b|\\bpulped\\s*natural\\b", RegexOption.IGNORE_CASE) to "Pulped Natural",
        Regex("\\bdouble\\s*washed\\b", RegexOption.IGNORE_CASE) to "Double Washed",
        Regex("\\bfully\\s*washed\\b|\\bwashed\\b|\\blav[ée]e?\\b", RegexOption.IGNORE_CASE) to "Washed",
        Regex("\\bnatural\\b|\\bnaturel(?:le)?\\b", RegexOption.IGNORE_CASE) to "Natural",
        Regex("\\bswiss\\s*water\\b|\\bea\\s*decaf\\b|\\bsugarcane\\s*decaf\\b", RegexOption.IGNORE_CASE) to "Decaf"
    )

    private fun extractProcess(
        lines: List<IndexedLine>,
        usedIndices: MutableSet<Pair<BagSide, Int>>
    ): String {
        for (item in lines) {
            for ((regex, label) in processPatterns) {
                if (regex.containsMatchIn(item.normalized)) {
                    if (item.normalized.split(' ').size <= 4) {
                        usedIndices.add(item.side to item.index)
                    }
                    return label
                }
            }
        }
        return ""
    }

    private val knownVarieties: List<Pair<Regex, String>> = listOf(
        Regex("\\bpink\\s*bourbon\\b|\\bbourbon\\s*rose\\b", RegexOption.IGNORE_CASE) to "Pink Bourbon",
        Regex("\\bred\\s*bourbon\\b|\\bbourbon\\s*rouge\\b", RegexOption.IGNORE_CASE) to "Red Bourbon",
        Regex("\\byellow\\s*bourbon\\b|\\bbourbon\\s*jaune\\b", RegexOption.IGNORE_CASE) to "Yellow Bourbon",
        Regex("\\bgesha\\b|\\bgeisha\\b", RegexOption.IGNORE_CASE) to "Geisha",
        Regex("\\bsl\\s*28\\b", RegexOption.IGNORE_CASE) to "SL28",
        Regex("\\bsl\\s*34\\b", RegexOption.IGNORE_CASE) to "SL34",
        Regex("\\bheirloom\\b|\\bethiopian\\s*landraces?\\b", RegexOption.IGNORE_CASE) to "Heirloom",
        Regex("\\bpacamara\\b", RegexOption.IGNORE_CASE) to "Pacamara",
        Regex("\\bpacas\\b", RegexOption.IGNORE_CASE) to "Pacas",
        Regex("\\bcaturra\\b", RegexOption.IGNORE_CASE) to "Caturra",
        Regex("\\bcatua[íi]\\b", RegexOption.IGNORE_CASE) to "Catuaí",
        Regex("\\bcastillo\\b", RegexOption.IGNORE_CASE) to "Castillo",
        Regex("\\btypica\\b", RegexOption.IGNORE_CASE) to "Typica",
        Regex("\\bbourbon\\b", RegexOption.IGNORE_CASE) to "Bourbon",
        Regex("\\bsidra\\b", RegexOption.IGNORE_CASE) to "Sidra",
        Regex("\\bchiroso\\b", RegexOption.IGNORE_CASE) to "Chiroso",
        Regex("\\bsudan\\s*rume\\b", RegexOption.IGNORE_CASE) to "Sudan Rume",
        Regex("\\bmaragog[iy]pe\\b", RegexOption.IGNORE_CASE) to "Maragogipe",
        Regex("\\bmaracaturra\\b", RegexOption.IGNORE_CASE) to "Maracaturra",
        Regex("\\blaurina\\b", RegexOption.IGNORE_CASE) to "Laurina",
        Regex("\\bwush\\s*wush\\b", RegexOption.IGNORE_CASE) to "Wush Wush",
        Regex("\\bmundo\\s*novo\\b", RegexOption.IGNORE_CASE) to "Mundo Novo",
        Regex("\\bjava\\b", RegexOption.IGNORE_CASE) to "Java",
        Regex("\\b74110\\b|\\b74112\\b|\\b74158\\b", RegexOption.IGNORE_CASE) to "Ethiopian 74110/74158"
    )

    private fun extractVariety(
        lines: List<IndexedLine>,
        usedIndices: MutableSet<Pair<BagSide, Int>>
    ): String {
        val found = linkedSetOf<String>()
        for (item in lines) {
            for ((regex, label) in knownVarieties) {
                if (regex.containsMatchIn(item.normalized)) {
                    found.add(label)
                    if (item.normalized.split(' ').size <= 4) {
                        usedIndices.add(item.side to item.index)
                    }
                }
            }
        }
        return found.take(3).joinToString(", ")
    }

    private val originCountries: List<Pair<Regex, String>> = listOf(
        Regex("\\bethiopia\\b|\\b[ée]thiopie\\b", RegexOption.IGNORE_CASE) to "Ethiopia",
        Regex("\\bcolombia\\b|\\bcolombie\\b", RegexOption.IGNORE_CASE) to "Colombia",
        Regex("\\bkenya\\b", RegexOption.IGNORE_CASE) to "Kenya",
        Regex("\\bpanama\\b", RegexOption.IGNORE_CASE) to "Panama",
        Regex("\\bcosta\\s*rica\\b", RegexOption.IGNORE_CASE) to "Costa Rica",
        Regex("\\bguatemala\\b", RegexOption.IGNORE_CASE) to "Guatemala",
        Regex("\\bperu\\b|\\bp[ée]rou\\b", RegexOption.IGNORE_CASE) to "Peru",
        Regex("\\bhonduras\\b", RegexOption.IGNORE_CASE) to "Honduras",
        Regex("\\bbrazil\\b|\\bbr[ée]sil\\b", RegexOption.IGNORE_CASE) to "Brazil",
        Regex("\\brwanda\\b", RegexOption.IGNORE_CASE) to "Rwanda",
        Regex("\\bburundi\\b", RegexOption.IGNORE_CASE) to "Burundi",
        Regex("\\bel\\s*salvador\\b", RegexOption.IGNORE_CASE) to "El Salvador",
        Regex("\\becuador\\b|\\b[ée]quateur\\b", RegexOption.IGNORE_CASE) to "Ecuador",
        Regex("\\bbolivia\\b|\\bbolivie\\b", RegexOption.IGNORE_CASE) to "Bolivia",
        Regex("\\bmexico\\b|\\bmexique\\b", RegexOption.IGNORE_CASE) to "Mexico",
        Regex("\\byemen\\b|\\by[ée]men\\b", RegexOption.IGNORE_CASE) to "Yemen",
        Regex("\\bnicaragua\\b", RegexOption.IGNORE_CASE) to "Nicaragua",
        Regex("\\bindonesia\\b|\\bindon[ée]sie\\b|\\bsumatra\\b", RegexOption.IGNORE_CASE) to "Indonesia",
        Regex("\\bindia\\b|\\binde\\b", RegexOption.IGNORE_CASE) to "India",
        Regex("\\btanzania\\b|\\btanzanie\\b", RegexOption.IGNORE_CASE) to "Tanzania",
        Regex("\\buganda\\b|\\bouganda\\b", RegexOption.IGNORE_CASE) to "Uganda",
        Regex("\\bchina\\b|\\bchine\\b|\\byunnan\\b", RegexOption.IGNORE_CASE) to "China, Yunnan",
        Regex("\\bpapua\\s*new\\s*guinea\\b", RegexOption.IGNORE_CASE) to "Papua New Guinea"
    )

    private val originRegions: List<String> = listOf(
        "Yirgacheffe", "Guji", "Sidama", "Sidamo", "Gedeb", "Bensa", "Harrar",
        "Huila", "Cauca", "Tolima", "Nariño", "Narino", "Antioquia", "Quindio", "Caldas",
        "Nyeri", "Kirinyaga", "Murang'a", "Kiambu", "Embu",
        "Boquete", "Volcán", "Tarrazú", "Tarrazu", "West Valley",
        "Antigua", "Huehuetenango", "Acatenango", "Atitlán",
        "Cajamarca", "Cusco", "Santa Bárbara", "Copán", "Sul de Minas", "Cerrado", "Mogiana"
    )

    private fun extractOrigin(
        lines: List<IndexedLine>,
        usedIndices: MutableSet<Pair<BagSide, Int>>
    ): String {
        var detectedCountry = ""
        var detectedRegion = ""
        for (item in lines) {
            if (detectedCountry.isEmpty()) {
                for ((regex, canonical) in originCountries) {
                    if (regex.containsMatchIn(item.normalized)) {
                        detectedCountry = canonical
                        if (item.normalized.split(' ').size <= 3) {
                            usedIndices.add(item.side to item.index)
                        }
                        break
                    }
                }
            }
            if (detectedRegion.isEmpty()) {
                for (region in originRegions) {
                    if (item.normalized.contains(region, ignoreCase = true)) {
                        detectedRegion = region
                        break
                    }
                }
            }
        }
        return when {
            detectedCountry.isNotEmpty() && detectedRegion.isNotEmpty() &&
                !detectedCountry.contains(detectedRegion, ignoreCase = true) ->
                "$detectedCountry, $detectedRegion"
            detectedCountry.isNotEmpty() -> detectedCountry
            detectedRegion.isNotEmpty() -> detectedRegion
            else -> ""
        }
    }

    fun inferRoastLevel(text: String): RoastLevel? {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            lower.contains("ultra-light") || lower.contains("ultra light") ||
                lower.contains("nordic roast") || lower.contains("extra light") -> RoastLevel.ULTRA_LIGHT
            lower.contains("medium-dark") || lower.contains("medium dark") ||
                lower.contains("full city") || lower.contains("mi-fonc") -> RoastLevel.MEDIUM_DARK
            lower.contains("medium-light") || lower.contains("medium light") ||
                lower.contains("omni roast") || lower.contains("omni-roast") ||
                lower.contains("claire à moyenne") -> RoastLevel.MEDIUM_LIGHT
            lower.contains("dark roast") || lower.contains("french roast") ||
                lower.contains("italian roast") || lower.contains("torréfaction foncée") ||
                lower.contains("torrefaction foncee") -> RoastLevel.DARK
            lower.contains("light roast") || lower.contains("filter roast") ||
                lower.contains("torréfaction claire") || lower.contains("torrefaction claire") ||
                lower.contains("filtre") -> RoastLevel.LIGHT
            lower.contains("medium roast") || lower.contains("espresso roast") ||
                lower.contains("torréfaction moyenne") || lower.contains("torrefaction moyenne") -> RoastLevel.MEDIUM
            else -> null
        }
    }

    private val flavorLexicon: Set<String> = setOf(
        // Floral
        "jasmine", "jasmin", "bergamot", "bergamote", "blossom", "fleur", "rose", "hibiscus",
        "lavender", "lavande", "chamomile", "camomille", "elderflower", "honeysuckle", "floral",
        "violet", "orange blossom", "tea", "black tea", "earl grey", "oolong", "green tea",
        // Fruit
        "peach", "pêche", "peche", "apricot", "abricot", "nectarine", "plum", "prune",
        "cherry", "cerise", "strawberry", "fraise", "raspberry", "framboise", "blueberry", "myrtille",
        "blackberry", "mûre", "cranberry", "redcurrant", "groseille", "blackcurrant", "cassis",
        "mango", "mangue", "pineapple", "ananas", "passion fruit", "passionfruit", "papaya",
        "lychee", "litchi", "guava", "goyave", "kiwi", "melon", "watermelon", "grape", "raisin",
        "apple", "pomme", "pear", "poire", "fig", "figue", "pomegranate", "grenade",
        "lemon", "citron", "lime", "grapefruit", "pamplemousse", "mandarin", "mandarine",
        "tangerine", "blood orange", "orange", "citrus", "agrumes", "yuzu", "rhubarb", "rhubarbe",
        "tropical", "stone fruit", "berry", "berries", "fruity",
        // Sweet / Chocolate / Nut / Spice
        "chocolate", "chocolat", "cocoa", "cacao", "caramel", "toffee", "butterscotch", "fudge",
        "honey", "miel", "maple", "érable", "brown sugar", "panela", "molasses", "vanilla", "vanille",
        "nougat", "praline", "praliné", "marzipan", "hazelnut", "noisette", "almond", "amande",
        "walnut", "pecan", "peanut", "pistachio", "pistache", "cinnamon", "cannelle",
        "cardamom", "cardamome", "clove", "ginger", "gingembre", "spice", "sweet", "syrupy", "juicy", "creamy"
    )

    private fun extractTastingNotes(
        lines: List<IndexedLine>,
        usedIndices: MutableSet<Pair<BagSide, Int>>
    ): String {
        var bestLine: IndexedLine? = null
        var bestHits = 0

        for (item in lines) {
            if ((item.side to item.index) in usedIndices) continue
            val lower = item.normalized.lowercase(Locale.ROOT)
            val hits = flavorLexicon.count { token ->
                Regex("\\b${Regex.escape(token)}\\b").containsMatchIn(lower)
            }
            val hasSeparator = item.normalized.contains(",") ||
                item.normalized.contains("•") ||
                item.normalized.contains("·") ||
                item.normalized.contains("/") ||
                item.normalized.contains("|") ||
                item.normalized.contains(" - ")

            val score = hits * 2 + if (hasSeparator && hits >= 1) 1 else 0
            if (hits >= 2 && score > bestHits) {
                bestHits = score
                bestLine = item
            }
        }

        val chosen = bestLine ?: return ""
        usedIndices.add(chosen.side to chosen.index)
        return normalizeTastingNotes(chosen.normalized)
    }

    private fun normalizeTastingNotes(raw: String): String {
        return raw
            .replace(Regex("[•·|/]"), ", ")
            .replace(Regex("\\s*,\\s*"), ", ")
            .replace(Regex("\\s+"), " ")
            .trim(' ', ',', '-', '–', '.', ':')
    }

    // -------------------------------------------------------------------------
    // Roaster & Coffee Name Heuristics
    // -------------------------------------------------------------------------

    private val roasterCueRegex = Regex(
        "\\b(roasters?|roastery|coffee\\s*co\\.?|torr[ée]facteur|caf[ée]s?|kaffee|kaffeer[öo]sterei|substance)\\b",
        RegexOption.IGNORE_CASE
    )

    private val nonTitleNoiseRegex = Regex(
        "^(whole\\s*bean|grains?\\s*entiers?|100%\\s*arabica|specialty\\s*coffee|caf[ée]\\s*de\\s*sp[ée]cialit[ée]|single\\s*origin|filter|espresso|roasted\\s+on|best\\s+before|net\\s+wt|poids\\s+net|www\\.|http|@)",
        RegexOption.IGNORE_CASE
    )

    private fun extractRoasterAndName(
        frontPage: OcrPage?,
        allIndexed: List<IndexedLine>,
        usedIndices: Set<Pair<BagSide, Int>>,
        kvRoaster: String?,
        kvName: String?,
        origin: String,
        producer: String
    ): Pair<String, String> {
        var roaster = kvRoaster.orEmpty()
        var name = kvName.orEmpty()

        val frontCandidates = allIndexed
            .filter { it.side == BagSide.FRONT }
            .filter { (it.side to it.index) !in usedIndices }
            .filter { isPlausibleTitleLine(it.normalized) }

        val candidatePool = frontCandidates.ifEmpty {
            allIndexed
                .filter { (it.side to it.index) !in usedIndices }
                .filter { isPlausibleTitleLine(it.normalized) }
        }

        if (roaster.isBlank()) {
            // Prefer a line with an explicit roaster cue ("Coffee Roasters", "Café", etc.)
            val cueMatch = candidatePool.firstOrNull { roasterCueRegex.containsMatchIn(it.normalized) }
            if (cueMatch != null) {
                roaster = cleanTitleCaseIfAllCaps(cueMatch.normalized)
            }
        }

        if (name.isBlank()) {
            val remainingForName = candidatePool.filterNot {
                roaster.isNotBlank() && it.normalized.equals(roaster, ignoreCase = true)
            }
            // Pick the visually largest prominent line on the front bag (by OCR bounding box height)
            val prominent = remainingForName.maxByOrNull { item ->
                val heightScore = item.line.height
                val topBonus = if (frontPage != null && frontPage.imageHeight > 0 &&
                    item.line.top < frontPage.imageHeight * 0.65
                ) 25 else 0
                heightScore + topBonus
            }

            name = when {
                prominent != null -> cleanTitleCaseIfAllCaps(prominent.normalized)
                producer.isNotBlank() && origin.isNotBlank() -> "$origin — $producer"
                producer.isNotBlank() -> producer
                origin.isNotBlank() -> origin
                else -> ""
            }
        }

        // If roaster is still blank, check if there is a top-of-front line above the coffee name
        if (roaster.isBlank() && candidatePool.size >= 2) {
            val topCandidate = candidatePool.firstOrNull {
                !it.normalized.equals(name, ignoreCase = true) &&
                    !it.normalized.equals(origin, ignoreCase = true)
            }
            if (topCandidate != null) {
                roaster = cleanTitleCaseIfAllCaps(topCandidate.normalized)
            }
        }

        return roaster to name
    }

    private fun isPlausibleTitleLine(line: String): Boolean {
        if (line.length < 3 || line.length > 52) return false
        if (nonTitleNoiseRegex.containsMatchIn(line)) return false
        if (weightGramsRegex.containsMatchIn(line) || weightOzRegex.containsMatchIn(line)) return false
        if (altitudeSingleRegex.containsMatchIn(line)) return false
        if (isoDateRegex.containsMatchIn(line) || dmyOrMdyRegex.containsMatchIn(line)) return false
        val letterCount = line.count { it.isLetter() }
        return letterCount >= 3
    }

    private fun cleanTitleCaseIfAllCaps(text: String): String {
        val letters = text.filter { it.isLetter() }
        if (letters.length >= 4 && letters.all { it.isUpperCase() }) {
            return text.lowercase(Locale.ROOT)
                .split(" ")
                .joinToString(" ") { word ->
                    word.replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
                    }
                }
        }
        return text
    }

    private fun cleanLine(text: String): String =
        text.replace(Regex("\\s+"), " ").trim()

    private fun cleanMetadataValue(text: String): String =
        text.replace(Regex("\\s+"), " ").trim(' ', ':', '-', '–', '•', '·')
}

package com.brewledger.app.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class BrewMode(val label: String) {
    ESPRESSO("Espresso"),
    FILTER("Filter");

    companion object {
        fun fromNameOrDefault(name: String): BrewMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) || it.label.equals(name, ignoreCase = true) }
                ?: ESPRESSO
    }
}

enum class BrewLocationType(val label: String) {
    HOME("Home"),
    COFFEE_SHOP("Coffee Shop"),
    METICULOUS("Meticulous");

    companion object {
        fun fromNameOrDefault(name: String?): BrewLocationType =
            entries.firstOrNull {
                it.name.equals(name, ignoreCase = true) || it.label.equals(name, ignoreCase = true)
            } ?: HOME
    }
}

enum class FilterDripper(val label: String) {
    HARIO_V60_01("Hario V60"),
    ORIGAMI("Origami"),
    OREA("Orea Flat"),
    KALITA("Kalita Wave"),
    CHEMEX("Chemex");

    companion object {
        fun fromNameOrDefault(name: String): FilterDripper =
            entries.firstOrNull {
                it.name == name || it.label == name || (name == "Hario V60-01" && it == HARIO_V60_01)
            } ?: HARIO_V60_01
    }
}

enum class FilterPaper(val label: String) {
    CAFEC_ABACA("CAFEC Abaca"),
    HARIO("Hario Paper"),
    SIBARIST("Sibarist Fast"),
    KALITA_WAVE("Kalita Wave");

    companion object {
        fun fromNameOrDefault(name: String): FilterPaper =
            entries.firstOrNull { it.name == name || it.label == name } ?: CAFEC_ABACA
    }
}

data class PourStep(
    val number: Int,
    val startSeconds: Int,
    val targetGrams: Int,
    val deltaGrams: Int,
    val note: String
)

enum class ExtractionLevel(
    val label: String,
    val shortLabel: String,
    val hint: String
) {
    UNDER(
        label = "Under-Extracted",
        shortLabel = "Sour",
        hint = "Sharp, hollow, or watery."
    ),
    SLIGHTLY_UNDER(
        label = "Slightly Under",
        shortLabel = "Sharp",
        hint = "Lively but slightly sharp or thin."
    ),
    BALANCED(
        label = "Balanced",
        shortLabel = "Sweet Spot",
        hint = "Sweet, transparent, and structured. Stir well, taste as it cools, and mark Dialed In!"
    ),
    SLIGHTLY_OVER(
        label = "Slightly Over",
        shortLabel = "Dry",
        hint = "Slightly dry or roasty finish."
    ),
    OVER(
        label = "Over-Extracted",
        shortLabel = "Bitter",
        hint = "Bitter, astringent, or stalled."
    );

    companion object {
        fun fromNameOrDefault(name: String): ExtractionLevel =
            entries.firstOrNull { it.name == name } ?: BALANCED
    }
}

sealed class SuggestedTweak {
    data class GrindDelta(val delta: Double) : SuggestedTweak()
    data class YieldDelta(val deltaGrams: Double) : SuggestedTweak()
    data class TempDelta(val deltaCelsius: Double) : SuggestedTweak()
    data class BloomDelta(val deltaSeconds: Double) : SuggestedTweak()
    data class PourCountDelta(val deltaPours: Int) : SuggestedTweak()
}

data class BrewRecommendation(
    val advice: String,
    val actionLabel: String? = null,
    val action: SuggestedTweak? = null
)

object BrewAdvisor {
    fun advise(
        mode: BrewMode,
        level: ExtractionLevel,
        timeSeconds: Double,
        targetMinSec: Double,
        targetMaxSec: Double,
        doseGrams: Double,
        yieldGrams: Double,
        temperatureCelsius: Double,
        pourCount: Int,
        grindSize: String
    ): BrewRecommendation {
        if (level == ExtractionLevel.BALANCED) {
            return BrewRecommendation(
                advice = if (mode == BrewMode.FILTER) {
                    "Clean, sweet, and transparent. Taste hot → warm → cool and mark Dialed In!"
                } else {
                    "Sweet, transparent, and structured. Stir well, taste as it cools, and mark Dialed In!"
                }
            )
        }

        val hasNumericGrind = grindSize.toDoubleOrNull() != null
        val ratio = BrewMath.ratio(doseGrams, yieldGrams)

        return if (mode == BrewMode.FILTER) {
            adviseFilter(
                level = level,
                timeSeconds = timeSeconds,
                targetMinSec = 175.0,
                targetMaxSec = 200.0,
                temperatureCelsius = temperatureCelsius,
                pourCount = pourCount,
                hasNumericGrind = hasNumericGrind
            )
        } else {
            adviseEspresso(
                level = level,
                timeSeconds = timeSeconds,
                targetMinSec = targetMinSec,
                targetMaxSec = targetMaxSec,
                ratio = ratio,
                temperatureCelsius = temperatureCelsius,
                hasNumericGrind = hasNumericGrind
            )
        }
    }

    private fun adviseEspresso(
        level: ExtractionLevel,
        timeSeconds: Double,
        targetMinSec: Double,
        targetMaxSec: Double,
        ratio: Double,
        temperatureCelsius: Double,
        hasNumericGrind: Boolean
    ): BrewRecommendation {
        val isFast = timeSeconds > 0.0 && timeSeconds < targetMinSec
        val isSlow = timeSeconds > targetMaxSec
        val timeLabel = BrewMath.formatSeconds(timeSeconds)

        return when (level) {
            ExtractionLevel.UNDER -> when {
                isSlow -> BrewRecommendation(
                    advice = "Slow ($timeLabel) & sour points to channeling — don't grind finer. Coarsen slightly and check Hog/WDT prep.",
                    actionLabel = if (hasNumericGrind) "Coarsen +0.5" else null,
                    action = if (hasNumericGrind) SuggestedTweak.GrindDelta(0.5) else null
                )
                isFast -> BrewRecommendation(
                    advice = "Shot ran fast ($timeLabel). Grind finer or add bloom time to build resistance and sweetness.",
                    actionLabel = if (hasNumericGrind) "Finer -0.5" else "Bloom +2s",
                    action = if (hasNumericGrind) SuggestedTweak.GrindDelta(-0.5) else SuggestedTweak.BloomDelta(2.0)
                )
                ratio < 2.6 -> BrewRecommendation(
                    advice = "On-time but sour — pull a longer ratio (+4g yield) to unlock sweetness.",
                    actionLabel = "Yield +4g",
                    action = SuggestedTweak.YieldDelta(4.0)
                )
                temperatureCelsius < 93.0 -> BrewRecommendation(
                    advice = "Already long & on-time — raise brew temperature to boost extraction.",
                    actionLabel = "Temp +1.5°C",
                    action = SuggestedTweak.TempDelta(1.5)
                )
                else -> BrewRecommendation(
                    advice = "Extend pre-wetting bloom (+2s) for more even puck saturation.",
                    actionLabel = "Bloom +2s",
                    action = SuggestedTweak.BloomDelta(2.0)
                )
            }

            ExtractionLevel.SLIGHTLY_UNDER -> when {
                isFast -> BrewRecommendation(
                    advice = "Slightly fast ($timeLabel) & sharp — nudge grind finer or add +1–2s bloom.",
                    actionLabel = if (hasNumericGrind) "Finer -0.5" else "Bloom +2s",
                    action = if (hasNumericGrind) SuggestedTweak.GrindDelta(-0.5) else SuggestedTweak.BloomDelta(2.0)
                )
                ratio < 2.8 -> BrewRecommendation(
                    advice = "Almost there — pull 3g longer to round out the sharp acidity.",
                    actionLabel = "Yield +3g",
                    action = SuggestedTweak.YieldDelta(3.0)
                )
                else -> BrewRecommendation(
                    advice = "Raise temperature +1°C or add +2s bloom to deepen sweetness.",
                    actionLabel = "Temp +1°C",
                    action = SuggestedTweak.TempDelta(1.0)
                )
            }

            ExtractionLevel.SLIGHTLY_OVER -> when {
                isSlow -> BrewRecommendation(
                    advice = "Slightly slow ($timeLabel) & dry — open the grind up a touch.",
                    actionLabel = if (hasNumericGrind) "Coarsen +0.5" else null,
                    action = if (hasNumericGrind) SuggestedTweak.GrindDelta(0.5) else null
                )
                ratio > 2.2 -> BrewRecommendation(
                    advice = "Slightly dry finish — stop 3g earlier to keep the cup sweet.",
                    actionLabel = "Yield -3g",
                    action = SuggestedTweak.YieldDelta(-3.0)
                )
                else -> BrewRecommendation(
                    advice = "Drop temperature 1°C to soften the dry/roasty finish.",
                    actionLabel = "Temp -1°C",
                    action = SuggestedTweak.TempDelta(-1.0)
                )
            }

            ExtractionLevel.OVER -> when {
                isSlow -> BrewRecommendation(
                    advice = "Shot ran slow ($timeLabel) & bitter. Grind coarser to open flow.",
                    actionLabel = if (hasNumericGrind) "Coarsen +0.5" else null,
                    action = if (hasNumericGrind) SuggestedTweak.GrindDelta(0.5) else null
                )
                temperatureCelsius >= 91.0 -> BrewRecommendation(
                    advice = "Bitter or astringent — drop water temp 1.5°C or shorten yield.",
                    actionLabel = "Temp -1.5°C",
                    action = SuggestedTweak.TempDelta(-1.5)
                )
                else -> BrewRecommendation(
                    advice = "Pull a shorter ratio (-4g) to cut late bitter compounds, or drop to 6 bar.",
                    actionLabel = "Yield -4g",
                    action = SuggestedTweak.YieldDelta(-4.0)
                )
            }

            ExtractionLevel.BALANCED -> BrewRecommendation(level.hint)
        }
    }

    private fun adviseFilter(
        level: ExtractionLevel,
        timeSeconds: Double,
        targetMinSec: Double,
        targetMaxSec: Double,
        temperatureCelsius: Double,
        pourCount: Int,
        hasNumericGrind: Boolean
    ): BrewRecommendation {
        val isFast = timeSeconds > 0.0 && timeSeconds < targetMinSec
        val isSlow = timeSeconds > targetMaxSec
        val timeLabel = BrewMath.formatMinSec(timeSeconds)

        return when (level) {
            ExtractionLevel.UNDER -> when {
                isSlow -> BrewRecommendation(
                    advice = "Slow drawdown ($timeLabel) + sour suggests fines clogging/bypass. Coarsen slightly and pour gentler.",
                    actionLabel = if (hasNumericGrind) "Coarsen +0.5" else null,
                    action = if (hasNumericGrind) SuggestedTweak.GrindDelta(0.5) else null
                )
                isFast -> BrewRecommendation(
                    advice = "Fast drawdown ($timeLabel). Grind finer or use faster horizontal spirals for higher agitation.",
                    actionLabel = if (hasNumericGrind) "Finer -0.5" else null,
                    action = if (hasNumericGrind) SuggestedTweak.GrindDelta(-0.5) else null
                )
                temperatureCelsius < 93.0 -> BrewRecommendation(
                    advice = "On-time but sour — raise water temp +2°C to extract more sweetness.",
                    actionLabel = "Temp +2°C",
                    action = SuggestedTweak.TempDelta(2.0)
                )
                else -> BrewRecommendation(
                    advice = "Tighten ratio slightly (-10g water) or grind finer for fuller sweetness.",
                    actionLabel = "Water -10g",
                    action = SuggestedTweak.YieldDelta(-10.0)
                )
            }

            ExtractionLevel.SLIGHTLY_UNDER -> when {
                isFast -> BrewRecommendation(
                    advice = "Slightly fast drawdown ($timeLabel) — nudge grind finer.",
                    actionLabel = if (hasNumericGrind) "Finer -0.5" else null,
                    action = if (hasNumericGrind) SuggestedTweak.GrindDelta(-0.5) else null
                )
                temperatureCelsius < 93.0 -> BrewRecommendation(
                    advice = "Almost there — raise water temp +1.5°C to round out the acidity.",
                    actionLabel = "Temp +1.5°C",
                    action = SuggestedTweak.TempDelta(1.5)
                )
                else -> BrewRecommendation(
                    advice = "Pour wider spirals to the bed edges or nudge grind finer.",
                    actionLabel = if (hasNumericGrind) "Finer -0.5" else null,
                    action = if (hasNumericGrind) SuggestedTweak.GrindDelta(-0.5) else null
                )
            }

            ExtractionLevel.SLIGHTLY_OVER -> when {
                isSlow -> BrewRecommendation(
                    advice = "Drawdown ran long ($timeLabel) — grind slightly coarser.",
                    actionLabel = if (hasNumericGrind) "Coarsen +0.5" else null,
                    action = if (hasNumericGrind) SuggestedTweak.GrindDelta(0.5) else null
                )
                temperatureCelsius > 89.5 -> BrewRecommendation(
                    advice = "Slightly dry finish — drop water temp 1°C and pour gentler.",
                    actionLabel = "Temp -1°C",
                    action = SuggestedTweak.TempDelta(-1.0)
                )
                else -> BrewRecommendation(
                    advice = "Grind a touch coarser or reduce spiral agitation.",
                    actionLabel = if (hasNumericGrind) "Coarsen +0.5" else null,
                    action = if (hasNumericGrind) SuggestedTweak.GrindDelta(0.5) else null
                )
            }

            ExtractionLevel.OVER -> when {
                isSlow -> BrewRecommendation(
                    advice = "Stalled drawdown ($timeLabel) & bitter. Grind coarser and check filter paper flow.",
                    actionLabel = if (hasNumericGrind) "Coarsen +0.5" else null,
                    action = if (hasNumericGrind) SuggestedTweak.GrindDelta(0.5) else null
                )
                pourCount > 3 -> BrewRecommendation(
                    advice = "Over-extracted — try ${pourCount - 1} pours to cut agitation, or coarsen grind.",
                    actionLabel = "Use ${pourCount - 1} pours",
                    action = SuggestedTweak.PourCountDelta(-1)
                )
                else -> BrewRecommendation(
                    advice = "Drop water temp 2°C and pour gently in the center.",
                    actionLabel = "Temp -2°C",
                    action = SuggestedTweak.TempDelta(-2.0)
                )
            }

            ExtractionLevel.BALANCED -> BrewRecommendation(level.hint)
        }
    }
}

enum class RoastLevel(
    val label: String,
    val recommendedTempC: Double,
    val recommendedRestLabel: String
) {
    ULTRA_LIGHT("Ultra-Light", 91.0, "Rest 1 wk filter • 10d+ espresso"),
    LIGHT("Light", 92.0, "Rest 1–2 weeks"),
    MEDIUM_LIGHT("Medium-Light", 92.0, "Rest 10–14 days"),
    MEDIUM("Medium", 91.0, "Rest 7–14 days"),
    MEDIUM_DARK("Medium-Dark", 90.0, "Rest 5–12 days"),
    DARK("Dark", 89.0, "Rest 5–10 days");

    companion object {
        fun fromNameOrDefault(name: String): RoastLevel =
            entries.firstOrNull { it.name == name } ?: MEDIUM
    }
}

enum class ShotStyle(
    val label: String,
    val shortLabel: String,
    val targetMinSec: Double,
    val targetMaxSec: Double,
    val ringScaleMaxSec: Double,
    val defaultRatio: Double,
    val defaultPreInfusionSec: Double,
    val defaultPressure: PressureProfile,
    val description: String
) {
    CLASSIC_9_BAR(
        label = "Classic 9-Bar",
        shortLabel = "Classic",
        targetMinSec = 24.0,
        targetMaxSec = 34.0,
        ringScaleMaxSec = 40.0,
        defaultRatio = 2.0,
        defaultPreInfusionSec = 4.0,
        defaultPressure = PressureProfile.BAR_9,
        description = "Balanced 1:2 body in 24–34s."
    ),
    SUBSTANCE_BLOOMING(
        label = "Substance Bloom",
        shortLabel = "Bloom",
        targetMinSec = 25.0,
        targetMaxSec = 40.0,
        ringScaleMaxSec = 45.0,
        defaultRatio = 2.7,
        defaultPreInfusionSec = 18.0,
        defaultPressure = PressureProfile.BLOOMING,
        description = "Long pre-infusion bloom + high clarity 1:2.5–1:3+."
    ),
    TURBO(
        label = "Turbo Shot",
        shortLabel = "Turbo",
        targetMinSec = 14.0,
        targetMaxSec = 22.0,
        ringScaleMaxSec = 30.0,
        defaultRatio = 2.5,
        defaultPreInfusionSec = 3.0,
        defaultPressure = PressureProfile.BAR_6,
        description = "Coarser grind, 6 bar, juicy fast pull in 14–22s."
    ),
    FILTER_CONCENTRATE(
        label = "Filter Concentrate",
        shortLabel = "Concentrate",
        targetMinSec = 25.0,
        targetMaxSec = 50.0,
        ringScaleMaxSec = 60.0,
        defaultRatio = 4.0,
        defaultPreInfusionSec = 15.0,
        defaultPressure = PressureProfile.FLOW_PROFILE,
        description = "High-ratio 1:3.5–1:4+ soup/concentrate for ultra-lights."
    );

    companion object {
        fun fromNameOrDefault(name: String): ShotStyle =
            entries.firstOrNull { it.name == name } ?: SUBSTANCE_BLOOMING

        fun displayLabel(raw: String): String =
            entries.firstOrNull { it.name == raw }?.label ?: raw.ifBlank { SUBSTANCE_BLOOMING.label }
    }
}

enum class PressureProfile(val label: String) {
    BAR_9("9 bar"),
    BAR_6("6 bar"),
    LEVER_DECLINE("Lever Decline"),
    BLOOMING("Blooming"),
    FLOW_PROFILE("Flow Profile");

    companion object {
        fun fromNameOrDefault(name: String): PressureProfile =
            entries.firstOrNull { it.name == name } ?: BLOOMING
    }
}

enum class BeanStorageState(val label: String) {
    RESTING("Resting"),
    PEAK_OPEN("Peak / Open"),
    FROZEN("Frozen");

    companion object {
        fun fromNameOrDefault(name: String): BeanStorageState =
            entries.firstOrNull { it.name == name } ?: PEAK_OPEN
    }
}

enum class DrinkType(val label: String, val usesMilk: Boolean) {
    ESPRESSO("Espresso", false),
    CORTADO("Cortado", true),
    FLAT_WHITE("Flat White", true),
    MILK_DRINK("Milk Drink", true);

    companion object {
        fun fromNameOrDefault(name: String): DrinkType =
            entries.firstOrNull { it.name == name } ?: ESPRESSO
    }
}

enum class MilkType(val label: String) {
    NONE("None"),
    FRESH_WHOLE("Fresh Whole"),
    FREEZE_DISTILLED("Freeze-Distilled"),
    OAT("Oat"),
    OTHER("Other");

    companion object {
        fun fromNameOrDefault(name: String): MilkType =
            entries.firstOrNull { it.name == name } ?: NONE
    }
}

object BrewMath {
    fun ratio(doseGrams: Double, yieldGrams: Double): Double {
        if (doseGrams <= 0.0 || yieldGrams <= 0.0) return 0.0
        return yieldGrams / doseGrams
    }

    fun formatRatio(doseGrams: Double, yieldGrams: Double): String {
        val r = ratio(doseGrams, yieldGrams)
        if (r <= 0.0) return "1 : —"
        return String.format(Locale.US, "1 : %.1f", r)
    }

    fun formatRatioDetailed(doseGrams: Double, yieldGrams: Double): String {
        val r = ratio(doseGrams, yieldGrams)
        if (r <= 0.0) return "1 : —"
        return String.format(Locale.US, "1 : %.2f", r)
    }

    fun yieldForRatio(doseGrams: Double, targetRatio: Double): Double {
        return ((doseGrams * targetRatio) * 10.0).roundToInt() / 10.0
    }

    fun flowRateGramsPerSec(yieldGrams: Double, timeSeconds: Double): Double {
        if (yieldGrams <= 0.0 || timeSeconds <= 0.0) return 0.0
        return yieldGrams / timeSeconds
    }

    fun extractionYieldPercent(tdsPercent: Double?, doseGrams: Double, yieldGrams: Double): Double? {
        if (tdsPercent == null || tdsPercent <= 0.0 || doseGrams <= 0.0 || yieldGrams <= 0.0) return null
        val ey = (yieldGrams * tdsPercent) / doseGrams
        return (ey * 10.0).roundToInt() / 10.0
    }

    fun formatGrams(value: Double): String {
        return if (value % 1.0 == 0.0) {
            String.format(Locale.US, "%.0fg", value)
        } else {
            String.format(Locale.US, "%.1fg", value)
        }
    }

    fun formatSeconds(seconds: Double): String {
        return if (seconds % 1.0 == 0.0) {
            String.format(Locale.US, "%.0fs", seconds)
        } else {
            String.format(Locale.US, "%.1fs", seconds)
        }
    }

    fun formatMinSec(seconds: Double): String {
        val total = seconds.roundToInt().coerceAtLeast(0)
        val mins = total / 60
        val secs = total % 60
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }

    fun formatTemp(celsius: Double): String {
        return if (celsius % 1.0 == 0.0) {
            String.format(Locale.US, "%.0f°C", celsius)
        } else {
            String.format(Locale.US, "%.1f°C", celsius)
        }
    }

    /**
     * Joachim Morceau's Substance Café V60 5-pour schedule (default 12g -> 200g):
     * 0:00 -> 30g (Bloom), 0:30 -> 70g, 1:00 -> 110g, 1:30 -> 160g, 2:00 -> 200g.
     * Scales proportionally if the user changes water weight or pour count.
     */
    fun buildJoachimPourSchedule(totalWaterGrams: Double, pourCount: Int): List<PourStep> {
        val count = pourCount.coerceIn(1, 8)
        val water = totalWaterGrams.roundToInt().coerceAtLeast(30)

        if (count == 5) {
            // Exact Joachim proportions: 30, 70, 110, 160, 200 out of 200g
            val fractions = listOf(0.15, 0.35, 0.55, 0.80, 1.0)
            val times = listOf(0, 30, 60, 90, 120)
            val notes = listOf(
                "Bloom • fast spiral",
                "Big horizontal spiral",
                "High agitation spiral",
                "Push to bed edges",
                "Final spiral • draw down 3:00–3:15"
            )
            var prev = 0
            return fractions.mapIndexed { idx, frac ->
                val target = if (idx == 4) water else (water * frac).roundToInt()
                val delta = (target - prev).coerceAtLeast(1)
                prev = target
                PourStep(
                    number = idx + 1,
                    startSeconds = times[idx],
                    targetGrams = target,
                    deltaGrams = delta,
                    note = notes[idx]
                )
            }
        }

        // Generic even schedule starting with 15% bloom at 0:00, every 30s
        val bloom = (water * 0.15).roundToInt().coerceAtLeast(15)
        if (count == 1) {
            return listOf(PourStep(1, 0, water, water, "Single pour"))
        }
        val remaining = (water - bloom).coerceAtLeast(1)
        val steps = mutableListOf(PourStep(1, 0, bloom, bloom, "Bloom • fast spiral"))
        var prev = bloom
        for (i in 2..count) {
            val target = if (i == count) {
                water
            } else {
                bloom + (remaining * (i - 1).toDouble() / (count - 1)).roundToInt()
            }
            val delta = (target - prev).coerceAtLeast(1)
            prev = target
            steps.add(
                PourStep(
                    number = i,
                    startSeconds = (i - 1) * 30,
                    targetGrams = target,
                    deltaGrams = delta,
                    note = if (i == count) "Final spiral pour" else "Spiral pour"
                )
            )
        }
        return steps
    }

    fun daysOffRoast(
        roastDateEpochMillis: Long?,
        nowMillis: Long = System.currentTimeMillis()
    ): Long? {
        if (roastDateEpochMillis == null) return null
        val zone = ZoneId.systemDefault()
        val roastDate = Instant.ofEpochMilli(roastDateEpochMillis).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        return ChronoUnit.DAYS.between(roastDate, today).coerceAtLeast(0)
    }

    fun effectiveDaysOffRoast(
        roastDateEpochMillis: Long?,
        frozenDateEpochMillis: Long?,
        storageState: BeanStorageState,
        nowMillis: Long = System.currentTimeMillis()
    ): Long? {
        if (roastDateEpochMillis == null) return null
        val endMillis = if (storageState == BeanStorageState.FROZEN && frozenDateEpochMillis != null) {
            frozenDateEpochMillis
        } else {
            nowMillis
        }
        return daysOffRoast(roastDateEpochMillis, endMillis)
    }

    fun epochMillisForDaysAgo(daysAgo: Long): Long {
        val date = LocalDate.now().minusDays(daysAgo)
        return date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    fun computeShotDeltas(current: BrewEntryEntity, previous: BrewEntryEntity): List<String> {
        val deltas = mutableListOf<String>()

        val curGrind = current.grindSize.toDoubleOrNull()
        val prevGrind = previous.grindSize.toDoubleOrNull()
        if (curGrind != null && prevGrind != null && abs(curGrind - prevGrind) >= 0.05) {
            val diff = curGrind - prevGrind
            val sign = if (diff > 0) "+" else ""
            deltas.add(String.format(Locale.US, "Grind %s%.1f", sign, diff))
        } else if (current.grindSize != previous.grindSize) {
            deltas.add("Grind ${previous.grindSize}→${current.grindSize}")
        }

        val doseDiff = current.doseGrams - previous.doseGrams
        if (abs(doseDiff) >= 0.05) {
            val sign = if (doseDiff > 0) "+" else ""
            deltas.add(String.format(Locale.US, "Dose %s%.1fg", sign, doseDiff))
        }

        val yieldDiff = current.yieldGrams - previous.yieldGrams
        if (abs(yieldDiff) >= 0.5) {
            val sign = if (yieldDiff > 0) "+" else ""
            deltas.add(String.format(Locale.US, "Yield %s%.0fg", sign, yieldDiff))
        }

        val piDiff = current.preInfusionSeconds - previous.preInfusionSeconds
        if (abs(piDiff) >= 1.0) {
            val sign = if (piDiff > 0) "+" else ""
            deltas.add(String.format(Locale.US, "Bloom %s%.0fs", sign, piDiff))
        }

        if (current.pourCount != previous.pourCount && (current.pourCount > 0 || previous.pourCount > 0)) {
            deltas.add("${current.pourCount} pours")
        }

        val tempDiff = current.temperatureCelsius - previous.temperatureCelsius
        if (abs(tempDiff) >= 0.4) {
            val sign = if (tempDiff > 0) "+" else ""
            deltas.add(String.format(Locale.US, "Temp %s%.1f°C", sign, tempDiff))
        }

        if (current.frozenDose != previous.frozenDose) {
            deltas.add(if (current.frozenDose) "+Frozen" else "-Frozen")
        }

        return deltas.take(4)
    }
}

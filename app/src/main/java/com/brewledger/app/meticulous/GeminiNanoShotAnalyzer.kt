package com.brewledger.app.meticulous

import com.brewledger.app.data.BrewMode
import com.brewledger.app.data.NextDialInTip
import com.brewledger.app.data.ShotTelemetryEntity
import com.brewledger.app.ui.i18n.AppLanguage
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

enum class GrindVerdict {
    TOO_FINE,
    SLIGHTLY_FINE,
    ON_TARGET,
    SLIGHTLY_COARSE,
    TOO_COARSE,
    CHANNELING,
    POUR_STEADY,
    POUR_TOO_FAST,
    POUR_IRREGULAR,
    BLOOM_SHORT,
    CONTACT_LONG,
    CONTACT_SHORT;

    val isPositive: Boolean
        get() = this == ON_TARGET || this == POUR_STEADY

    fun localizedLabel(language: AppLanguage): String = when (language) {
        AppLanguage.FRENCH -> when (this) {
            TOO_FINE -> "Trop fin"
            SLIGHTLY_FINE -> "Un peu fin"
            ON_TARGET -> "Bien réglé"
            SLIGHTLY_COARSE -> "Un peu grossier"
            TOO_COARSE -> "Trop grossier"
            CHANNELING -> "Channeling"
            POUR_STEADY -> "Versement régulier"
            POUR_TOO_FAST -> "Versement brusque"
            POUR_IRREGULAR -> "Cadence irrégulière"
            BLOOM_SHORT -> "Bloom court"
            CONTACT_LONG -> "Temps long"
            CONTACT_SHORT -> "Temps court"
        }
        AppLanguage.CHINESE -> when (this) {
            TOO_FINE -> "研磨过细"
            SLIGHTLY_FINE -> "略微偏细"
            ON_TARGET -> "研磨适中"
            SLIGHTLY_COARSE -> "略微偏粗"
            TOO_COARSE -> "研磨过粗"
            CHANNELING -> "存在通道效应"
            POUR_STEADY -> "注水稳定"
            POUR_TOO_FAST -> "注水过急"
            POUR_IRREGULAR -> "节奏不均"
            BLOOM_SHORT -> "闷蒸偏短"
            CONTACT_LONG -> "总时长偏长"
            CONTACT_SHORT -> "总时长偏短"
        }
        AppLanguage.ENGLISH -> when (this) {
            TOO_FINE -> "Too Fine"
            SLIGHTLY_FINE -> "Slightly Fine"
            ON_TARGET -> "On Target"
            SLIGHTLY_COARSE -> "Slightly Coarse"
            TOO_COARSE -> "Too Coarse"
            CHANNELING -> "Channeling"
            POUR_STEADY -> "Steady Pour"
            POUR_TOO_FAST -> "Fast Pour"
            POUR_IRREGULAR -> "Uneven Pours"
            BLOOM_SHORT -> "Short Bloom"
            CONTACT_LONG -> "Long Time"
            CONTACT_SHORT -> "Short Time"
        }
    }
}

data class ShotCurveAnalysis(
    val verdict: GrindVerdict,
    val summary: String,
    val recommendation: String,
    val grindDeltaSteps: Double? = null
)

data class EspressoCurveDiagnostics(
    val preInfusionSec: Double,
    val mainExtractionSec: Double,
    val mainPeakPressureBar: Double,
    val mainAvgFlowMlps: Double,
    val mainPeakFlowMlps: Double,
    val isLowResistanceTooCoarse: Boolean,
    val isChokedTooFine: Boolean,
    val hasChanneling: Boolean,
    val hasEndOfShotChanneling: Boolean,
    val endChannelingTimeSec: Double?,
    val endChannelingPeakFlowMlps: Double?,
    val suggestedVerdict: GrindVerdict
)

data class DetectedPourPulse(
    val number: Int,
    val startSec: Double,
    val endSec: Double,
    val targetWeightGrams: Double,
    val deltaGrams: Double,
    val peakPourRateGps: Double
)

data class FilterPourDiagnostics(
    val detectedPours: List<DetectedPourPulse>,
    val plannedPourCount: Int?,
    val bloomWaterGrams: Double?,
    val bloomWaitSec: Double?,
    val activePourAvgRateGps: Double,
    val activePourPeakRateGps: Double,
    val totalWaterGrams: Double,
    val totalTimeSec: Double,
    val isAggressivePour: Boolean,
    val isShortBloom: Boolean,
    val isLongContact: Boolean,
    val isShortContact: Boolean,
    val suggestedVerdict: GrindVerdict
)

@Serializable
internal data class GeminiShotAnalysisJson(
    val verdict: String? = null,
    val summary: String? = null,
    val recommendation: String? = null,
    val grindDeltaSteps: Double? = null
)

/**
 * Pure-Kotlin physics diagnostics, prompt builder, JSON response parser, and
 * NextDialInTip adjuster for on-device Gemini Nano telemetry curve analysis.
 */
object ShotCurveAnalysisParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    /**
     * Extracts deterministic phase & channeling diagnostics from the full-resolution
     * espresso telemetry curve so small on-device models (Gemini Nano) never miss
     * high-pressure flow surges or end-of-shot channeling spikes.
     */
    fun extractEspressoDiagnostics(
        samples: List<ShotTelemetryPoint>,
        profileName: String = ""
    ): EspressoCurveDiagnostics? {
        if (samples.size < 4) return null
        val peakP = samples.maxOfOrNull { it.p } ?: 0.0
        if (peakP < 1.5) return null

        val isTurboProfile = profileName.lowercase(Locale.ROOT).let {
            it.contains("turbo") || it.contains("allong") || it.contains("soup")
        }

        // Separate pre-infusion from main pressurized extraction
        val pressureThreshold = max(2.5, peakP * 0.45)
        val mainStartIdx = samples.indexOfFirst { it.p >= pressureThreshold }.takeIf { it >= 0 } ?: 0
        val mainEndIdx = samples.indexOfLast { it.p >= pressureThreshold }.takeIf { it >= mainStartIdx } ?: samples.lastIndex

        val preInfusionSec = (samples[mainStartIdx].t - samples.first().t).coerceAtLeast(0.0)
        val mainExtractionSec = (samples[mainEndIdx].t - samples[mainStartIdx].t).coerceAtLeast(0.1)

        // Include up to +1.0s past mainEndIdx to capture late-cutoff flow spikes
        val cutoffTime = samples[mainEndIdx].t + 1.0
        val mainSamples = samples.subList(mainStartIdx, samples.size).filter { it.t <= cutoffTime }
        if (mainSamples.size < 2) return null

        val mainPeakP = mainSamples.maxOfOrNull { it.p } ?: peakP
        val mainPeakFlow = mainSamples.maxOfOrNull { it.f } ?: 0.0
        val mainAvgFlow = mainSamples.map { it.f }.average().takeIf { it.isFinite() } ?: 0.0

        // Detect low resistance (too coarse): high flow under high pressure
        val highFlowThreshold = if (isTurboProfile) 6.5 else 4.2
        val avgFlowCoarseThreshold = if (isTurboProfile) 4.8 else 3.0
        val isLowResistanceTooCoarse = mainPeakP >= 5.5 && (
            mainPeakFlow >= highFlowThreshold ||
                mainAvgFlow >= avgFlowCoarseThreshold ||
                (!isTurboProfile && mainExtractionSec < 11.5 && mainPeakFlow >= 3.5)
            )

        // Detect choked (too fine): very low flow despite high pressure
        val isChokedTooFine = mainPeakP >= 6.0 &&
            mainAvgFlow <= 0.95 &&
            mainPeakFlow <= 1.5 &&
            mainExtractionSec >= 22.0

        // Detect channeling:
        // 1) End-of-shot channeling: in the final 45% of pressurized extraction, flow dips then spikes again
        //    OR surges sharply (>= +1.0 mL/s) near the end of the shot.
        var hasEndOfShotChanneling = false
        var endChannelingTimeSec: Double? = null
        var endChannelingPeakFlow: Double? = null

        val splitIdx = (mainSamples.size * 0.45).toInt().coerceIn(1, mainSamples.lastIndex)
        val firstHalf = mainSamples.subList(0, splitIdx)
        val secondHalf = mainSamples.subList(splitIdx, mainSamples.size)

        val firstHalfPeak = firstHalf.maxOfOrNull { it.f } ?: 0.0
        val midMinFlow = mainSamples.subList(
            (mainSamples.size * 0.30).toInt().coerceIn(0, mainSamples.lastIndex),
            (mainSamples.size * 0.85).toInt().coerceIn(1, mainSamples.size)
        ).minOfOrNull { it.f } ?: 0.0
        val secondHalfPeakPt = secondHalf.maxByOrNull { it.f }

        if (secondHalfPeakPt != null) {
            val lateSurgeAboveDip = secondHalfPeakPt.f - midMinFlow
            val lateSurgeAboveEarly = secondHalfPeakPt.f - firstHalfPeak
            if ((lateSurgeAboveDip >= 0.9 && secondHalfPeakPt.f >= 3.2) ||
                (lateSurgeAboveEarly >= 1.5 && secondHalfPeakPt.f >= 4.0)
            ) {
                hasEndOfShotChanneling = true
                endChannelingTimeSec = secondHalfPeakPt.t
                endChannelingPeakFlow = secondHalfPeakPt.f
            }
        }

        // 2) Rapid mid-shot flow surge while pressure is steady or dropping
        var hasMidChanneling = false
        for (i in 1 until mainSamples.size) {
            val prev = mainSamples[i - 1]
            val curr = mainSamples[i]
            val dt = (curr.t - prev.t).coerceAtLeast(0.1)
            val df = curr.f - prev.f
            val dp = curr.p - prev.p
            if (df >= 1.8 && dt <= 2.5 && curr.f >= 3.8 && dp <= 0.6) {
                hasMidChanneling = true
                break
            }
        }

        val hasChanneling = hasEndOfShotChanneling || hasMidChanneling || (mainPeakP >= 6.0 && mainPeakFlow >= 6.0)

        val suggestedVerdict = when {
            isLowResistanceTooCoarse && hasChanneling -> GrindVerdict.TOO_COARSE
            hasChanneling -> GrindVerdict.CHANNELING
            isLowResistanceTooCoarse -> GrindVerdict.TOO_COARSE
            isChokedTooFine -> GrindVerdict.TOO_FINE
            mainPeakP >= 6.0 && mainPeakFlow >= 3.6 && !isTurboProfile -> GrindVerdict.SLIGHTLY_COARSE
            mainPeakP >= 6.0 && mainAvgFlow <= 1.2 && mainExtractionSec >= 24.0 -> GrindVerdict.SLIGHTLY_FINE
            else -> GrindVerdict.ON_TARGET
        }

        return EspressoCurveDiagnostics(
            preInfusionSec = preInfusionSec,
            mainExtractionSec = mainExtractionSec,
            mainPeakPressureBar = mainPeakP,
            mainAvgFlowMlps = mainAvgFlow,
            mainPeakFlowMlps = mainPeakFlow,
            isLowResistanceTooCoarse = isLowResistanceTooCoarse,
            isChokedTooFine = isChokedTooFine,
            hasChanneling = hasChanneling,
            hasEndOfShotChanneling = hasEndOfShotChanneling,
            endChannelingTimeSec = endChannelingTimeSec,
            endChannelingPeakFlowMlps = endChannelingPeakFlow,
            suggestedVerdict = suggestedVerdict
        )
    }

    /**
     * Extracts manual kettle pour-pulse diagnostics for Filter pour-over sessions.
     * On a pour-over scale, weight `w` is cumulative water poured from the kettle and `f` (`dw/dt`)
     * is the barista's manual pouring speed — NOT percolation or extraction flow out of the filter bed.
     */
    fun extractFilterPourDiagnostics(
        samples: List<ShotTelemetryPoint>,
        doseGrams: Double,
        targetWaterGrams: Double,
        fallbackTotalTimeSec: Double,
        plannedPourCount: Int? = null
    ): FilterPourDiagnostics? {
        if (samples.size < 3) return null
        val totalW = (samples.maxOfOrNull { it.w } ?: targetWaterGrams).coerceAtLeast(0.0)
        val totalT = (samples.lastOrNull()?.t?.takeIf { it > 1.0 } ?: fallbackTotalTimeSec).coerceAtLeast(1.0)

        // Segment active manual kettle pour pulses (pour rate >= 1.1 g/s or noticeable weight climb)
        val pulses = mutableListOf<DetectedPourPulse>()
        var inPour = false
        var pourStartSec = 0.0
        var pourStartWeight = 0.0
        var lastActiveSec = 0.0
        var lastActiveWeight = 0.0
        var pulsePeakRate = 0.0

        for (i in samples.indices) {
            val pt = samples[i]
            val prevW = if (i > 0) samples[i - 1].w else 0.0
            val dt = if (i > 0) (pt.t - samples[i - 1].t).coerceAtLeast(0.1) else 1.0
            val derivedRate = ((pt.w - prevW) / dt).coerceAtLeast(0.0)
            val rate = max(pt.f, derivedRate)
            val isActivelyPouring = rate >= 1.1 && (i == 0 || pt.w >= prevW - 0.3)

            if (isActivelyPouring) {
                if (!inPour) {
                    inPour = true
                    pourStartSec = pt.t
                    pourStartWeight = prevW
                    pulsePeakRate = rate
                } else {
                    pulsePeakRate = max(pulsePeakRate, rate)
                }
                lastActiveSec = pt.t
                lastActiveWeight = pt.w
            } else if (inPour && (pt.t - lastActiveSec) >= 4.5) {
                val delta = lastActiveWeight - pourStartWeight
                if (delta >= 8.0) {
                    pulses += DetectedPourPulse(
                        number = pulses.size + 1,
                        startSec = pourStartSec,
                        endSec = lastActiveSec,
                        targetWeightGrams = lastActiveWeight,
                        deltaGrams = delta,
                        peakPourRateGps = pulsePeakRate
                    )
                }
                inPour = false
            }
        }
        if (inPour) {
            val delta = lastActiveWeight - pourStartWeight
            if (delta >= 8.0) {
                pulses += DetectedPourPulse(
                    number = pulses.size + 1,
                    startSec = pourStartSec,
                    endSec = lastActiveSec,
                    targetWeightGrams = lastActiveWeight,
                    deltaGrams = delta,
                    peakPourRateGps = pulsePeakRate
                )
            }
        }

        val activeRates = samples.map { it.f }.filter { it >= 1.1 }
        val activeAvgRate = activeRates.average().takeIf { it.isFinite() }
            ?: pulses.map { it.peakPourRateGps * 0.7 }.average().takeIf { it.isFinite() }
            ?: 0.0
        val activePeakRate = max(
            activeRates.maxOrNull() ?: 0.0,
            pulses.maxOfOrNull { it.peakPourRateGps } ?: 0.0
        )

        val bloomWater = pulses.firstOrNull()?.targetWeightGrams
        val bloomWaitSec = if (pulses.size >= 2) {
            (pulses[1].startSec - pulses[0].startSec).coerceAtLeast(0.0)
        } else {
            null
        }

        val isAggressivePour = activePeakRate >= 11.0 || activeAvgRate >= 8.2
        val isShortBloom = bloomWaitSec != null && bloomWaitSec < 22.0
        val isLongContact = totalT > 235.0
        val isShortContact = totalT in 20.0..135.0
        val isIrregularCadence = plannedPourCount != null &&
            pulses.isNotEmpty() &&
            kotlin.math.abs(pulses.size - plannedPourCount) >= 2

        val verdict = when {
            isAggressivePour -> GrindVerdict.POUR_TOO_FAST
            isShortBloom -> GrindVerdict.BLOOM_SHORT
            isLongContact -> GrindVerdict.CONTACT_LONG
            isShortContact -> GrindVerdict.CONTACT_SHORT
            isIrregularCadence -> GrindVerdict.POUR_IRREGULAR
            else -> GrindVerdict.POUR_STEADY
        }

        return FilterPourDiagnostics(
            detectedPours = pulses,
            plannedPourCount = plannedPourCount,
            bloomWaterGrams = bloomWater,
            bloomWaitSec = bloomWaitSec,
            activePourAvgRateGps = activeAvgRate,
            activePourPeakRateGps = activePeakRate,
            totalWaterGrams = totalW,
            totalTimeSec = totalT,
            isAggressivePour = isAggressivePour,
            isShortBloom = isShortBloom,
            isLongContact = isLongContact,
            isShortContact = isShortContact,
            suggestedVerdict = verdict
        )
    }

    fun buildPrompt(
        telemetry: ShotTelemetryEntity,
        brewMode: BrewMode,
        doseGrams: Double,
        yieldGrams: Double,
        timeSeconds: Double,
        temperatureC: Double,
        grindSize: String,
        roastLevel: String?,
        language: AppLanguage,
        espressoDiagnostics: EspressoCurveDiagnostics? = null,
        filterDiagnostics: FilterPourDiagnostics? = null
    ): String {
        val samples = MeticulousShotMapper.decodeSamples(telemetry.samplesJson)
        if (brewMode == BrewMode.FILTER) {
            val filterMeta = MeticulousShotMapper.decodeFilterTelemetryMeta(telemetry.profileJson)
            val resolvedFilterDiag = filterDiagnostics ?: extractFilterPourDiagnostics(
                samples = samples,
                doseGrams = doseGrams,
                targetWaterGrams = yieldGrams,
                fallbackTotalTimeSec = timeSeconds,
                plannedPourCount = filterMeta?.pourMarkers?.size?.takeIf { it > 0 }
            )
            return buildFilterPrompt(
                telemetry = telemetry,
                samples = samples,
                filterMeta = filterMeta,
                filterDiagnostics = resolvedFilterDiag,
                doseGrams = doseGrams,
                yieldGrams = yieldGrams,
                timeSeconds = timeSeconds,
                temperatureC = temperatureC,
                grindSize = grindSize,
                roastLevel = roastLevel,
                language = language
            )
        }

        val diagnostics = espressoDiagnostics ?: extractEspressoDiagnostics(samples, telemetry.profileName)
        val sampledPoints = downsampleEvenly(samples, maxPoints = 16)

        val firstDropSec = samples.firstOrNull { it.w >= 0.5 }?.t
        val peakP = samples.maxOfOrNull { it.p } ?: telemetry.peakPressureBar ?: 0.0
        val peakF = samples.maxOfOrNull { it.f } ?: telemetry.peakFlowMlPerSec ?: 0.0
        val finalW = samples.maxOfOrNull { it.w } ?: yieldGrams
        val totalT = samples.lastOrNull()?.t?.takeIf { it > 0.5 } ?: timeSeconds
        val avgFlow = if (totalT > 1.0) finalW / totalT else 0.0

        val langName = when (language) {
            AppLanguage.FRENCH -> "French (use 'extraction' or 'espresso', NEVER use the word 'tir')"
            AppLanguage.CHINESE -> "Simplified Chinese"
            AppLanguage.ENGLISH -> "English"
        }

        return buildString {
            appendLine("You are an expert specialty coffee barista analyzing a real espresso extraction telemetry curve.")
            appendLine("Write 'summary' and 'recommendation' in $langName.")
            appendLine("Style: concise, insightful, grounded in the actual phases (pre-infusion, pressure ramp, flow peaks, channeling).")
            appendLine("Keep 'summary' to 1-2 short sentences (max 32 words) and 'recommendation' to 1 short sentence (max 22 words).")
            appendLine("Return ONLY a valid JSON object:")
            appendLine("""{"verdict":"TOO_FINE|SLIGHTLY_FINE|ON_TARGET|SLIGHTLY_COARSE|TOO_COARSE|CHANNELING","summary":"","recommendation":"","grindDeltaSteps":0.0}""")
            appendLine("Rules:")
            appendLine("- Recommend the MOST impactful improvement — NOT necessarily grind size! Consider puck prep (WDT, level tamp, paper filter), pre-infusion duration, pressure decline/ramp, dose, ratio, or temperature.")
            appendLine("- Only set non-zero grindDeltaSteps if grind size is genuinely the primary fix (0.0 if puck prep, pre-infusion, or profile is the real fix).")
            appendLine("- Never say ON_TARGET if high-pressure flow surged above 4.5 mL/s or channeling was detected.")
            appendLine("- If channeling is detected (mid-shot or end-of-shot), prioritize puck prep (WDT, even tamping) and/or gentler pressure decline or shorter bloom before blaming grind alone.")
            appendLine()
            appendLine("Brew context:")
            appendLine("- Mode: Espresso")
            if (telemetry.profileName.isNotBlank()) appendLine("- Profile: ${telemetry.profileName}")
            if (!roastLevel.isNullOrBlank()) appendLine("- Roast: $roastLevel")
            appendLine(
                String.format(
                    Locale.US,
                    "- Dose: %.1fg -> Yield: %.1fg (1:%.2f) | Total time: %.1fs | Temp: %.1fC | Grind: %s",
                    doseGrams,
                    finalW,
                    if (doseGrams > 0.1) finalW / doseGrams else 0.0,
                    totalT,
                    temperatureC,
                    grindSize.ifBlank { "unknown" }
                )
            )
            appendLine(
                String.format(
                    Locale.US,
                    "- First drop: %s | Peak P: %.1f bar | Peak F: %.1f mL/s | Overall avg F: %.1f mL/s",
                    firstDropSec?.let { String.format(Locale.US, "%.1fs", it) } ?: "n/a",
                    peakP,
                    peakF,
                    avgFlow
                )
            )
            if (diagnostics != null) {
                appendLine("Verified phase & physics diagnostics:")
                appendLine(
                    String.format(
                        Locale.US,
                        "- Pre-infusion: %.1fs | Main pressurized phase: %.1fs at %.1f bar (avg flow %.1f mL/s, peak flow %.1f mL/s)",
                        diagnostics.preInfusionSec,
                        diagnostics.mainExtractionSec,
                        diagnostics.mainPeakPressureBar,
                        diagnostics.mainAvgFlowMlps,
                        diagnostics.mainPeakFlowMlps
                    )
                )
                if (diagnostics.isLowResistanceTooCoarse) {
                    appendLine("- ANOMALY: Puck resistance is too low under high pressure (flow surged to ${String.format(Locale.US, "%.1f", diagnostics.mainPeakFlowMlps)} mL/s) -> grind is too coarse.")
                }
                if (diagnostics.isChokedTooFine) {
                    appendLine("- ANOMALY: Puck is choked under high pressure (avg flow ${String.format(Locale.US, "%.1f", diagnostics.mainAvgFlowMlps)} mL/s) -> grind is too fine.")
                }
                if (diagnostics.hasEndOfShotChanneling) {
                    val atT = diagnostics.endChannelingTimeSec?.let { String.format(Locale.US, " at %.1fs", it) }.orEmpty()
                    val peakTxt = diagnostics.endChannelingPeakFlowMlps?.let { String.format(Locale.US, " (%.1f mL/s)", it) }.orEmpty()
                    appendLine("- ANOMALY: Channeling spike detected near the end of the extraction$atT$peakTxt.")
                } else if (diagnostics.hasChanneling) {
                    appendLine("- ANOMALY: Sudden flow spike detected during pressurized extraction (channeling).")
                }
                appendLine("- Expected verdict: ${diagnostics.suggestedVerdict.name}")
            }
            val stages = MeticulousShotMapper.parseProfileStages(telemetry.profileJson)
            if (stages.isNotEmpty()) {
                appendLine("- Profile stages: ${stages.take(5).joinToString(" -> ") { "${it.name} (${it.targetSummary})" }}")
            }
            appendLine("- Curve (t_s, P_bar, F_mlps, W_g):")
            sampledPoints.forEach { pt ->
                appendLine(String.format(Locale.US, "  %.1fs: %.1fbar, %.1fmL/s, %.1fg", pt.t, pt.p, pt.f, pt.w))
            }
        }
    }

    private fun buildFilterPrompt(
        telemetry: ShotTelemetryEntity,
        samples: List<ShotTelemetryPoint>,
        filterMeta: FilterTelemetryMeta?,
        filterDiagnostics: FilterPourDiagnostics?,
        doseGrams: Double,
        yieldGrams: Double,
        timeSeconds: Double,
        temperatureC: Double,
        grindSize: String,
        roastLevel: String?,
        language: AppLanguage
    ): String {
        val sampledPoints = downsampleEvenly(samples, maxPoints = 16)
        val finalW = filterDiagnostics?.totalWaterGrams ?: samples.maxOfOrNull { it.w } ?: yieldGrams
        val totalT = filterDiagnostics?.totalTimeSec ?: samples.lastOrNull()?.t?.takeIf { it > 0.5 } ?: timeSeconds
        val langName = when (language) {
            AppLanguage.FRENCH -> "French (talk about manual kettle pours 'versements', bloom, agitation, and total brew time; NEVER mention pressure, galette, channeling, or machine flow)"
            AppLanguage.CHINESE -> "Simplified Chinese (仅讨论手冲注水节奏、闷蒸、注水力度/扰动与总时长，绝不提及压力、粉饼或机器流速)"
            AppLanguage.ENGLISH -> "English (talk about manual kettle pours, bloom, pour gentleness/agitation, and total brew time; NEVER mention pressure, puck, channeling, or machine flow)"
        }

        return buildString {
            appendLine("You are a specialty filter coffee coach analyzing a MANUAL pour-over session recorded on a scale.")
            appendLine("CRITICAL PHYSICS: The dripper sits on the server on top of the scale. Therefore:")
            appendLine("1) 'water_poured_g' is total water poured FROM THE KETTLE, NOT liquid exited into the server.")
            appendLine("2) 'kettle_pour_rate_gps' is the barista's MANUAL KETTLE POURING SPEED (0.0 g/s simply means the barista paused between pours while water draws down).")
            appendLine("3) The scale CANNOT see internal filter bed percolation speed, extraction rate, pressure, or channeling. NEVER claim to know how fast water flowed through the coffee bed!")
            appendLine("Write 'summary' and 'recommendation' in $langName.")
            appendLine("Keep 'summary' to 1-2 short sentences (max 32 words) and 'recommendation' to 1 short sentence (max 22 words).")
            appendLine("Return ONLY a valid JSON object:")
            appendLine("""{"verdict":"POUR_STEADY|POUR_TOO_FAST|POUR_IRREGULAR|BLOOM_SHORT|CONTACT_LONG|CONTACT_SHORT","summary":"","recommendation":"","grindDeltaSteps":0.0}""")
            appendLine("Rules:")
            appendLine("- Evaluate ONLY manual pouring technique: bloom weight & bloom wait time (~30-45s ideal), number & spacing of pour pulses vs schedule, kettle pour gentleness (4-7 g/s is gentle/steady; >10 g/s causes high agitation & fines migration), and total brew duration.")
            appendLine("- Keep grindDeltaSteps = 0.0 unless total brew time is strongly outside 2:15-3:55 (135s-235s), and even then frame grind tweaks conditionally on cup taste.")
            appendLine()
            appendLine("Pour-over context:")
            appendLine("- Dripper / Recipe: ${telemetry.profileName.ifBlank { "Filter Pour-Over" }}")
            if (!roastLevel.isNullOrBlank()) appendLine("- Roast: $roastLevel")
            appendLine(
                String.format(
                    Locale.US,
                    "- Dose: %.1fg -> Total water poured: %.1fg (1:%.1f) | Total brew time: %.0fs | Water temp: %.1fC | Grind: %s",
                    doseGrams,
                    finalW,
                    if (doseGrams > 0.1) finalW / doseGrams else 0.0,
                    totalT,
                    temperatureC,
                    grindSize.ifBlank { "unknown" }
                )
            )
            filterMeta?.pourMarkers?.take(6)?.takeIf { it.isNotEmpty() }?.let { markers ->
                val plan = markers.joinToString(", ") { m ->
                    "${m.label}@${m.timeSec.roundToInt()}s->${m.targetGrams ?: "?"}g"
                }
                appendLine("- Planned pour schedule: $plan")
            }
            if (filterDiagnostics != null) {
                appendLine("Measured manual kettle pouring diagnostics:")
                appendLine(
                    String.format(
                        Locale.US,
                        "- Detected manual pours: %d | Active kettle pour speed: avg %.1f g/s, peak %.1f g/s",
                        filterDiagnostics.detectedPours.size,
                        filterDiagnostics.activePourAvgRateGps,
                        filterDiagnostics.activePourPeakRateGps
                    )
                )
                if (filterDiagnostics.bloomWaterGrams != null) {
                    val waitTxt = filterDiagnostics.bloomWaitSec?.let { String.format(Locale.US, " (wait %.0fs before P2)", it) }.orEmpty()
                    appendLine(String.format(Locale.US, "- Bloom pour: %.0fg%s", filterDiagnostics.bloomWaterGrams, waitTxt))
                }
                if (filterDiagnostics.detectedPours.isNotEmpty()) {
                    val pulsesTxt = filterDiagnostics.detectedPours.take(6).joinToString(", ") { p ->
                        String.format(Locale.US, "P%d@%.0fs(+%.0fg -> %.0fg, peak %.1fg/s)", p.number, p.startSec, p.deltaGrams, p.targetWeightGrams, p.peakPourRateGps)
                    }
                    appendLine("- Actual pours: $pulsesTxt")
                }
                appendLine("- Suggested pour verdict: ${filterDiagnostics.suggestedVerdict.name}")
            }
            appendLine("- Scale log (t_s, water_poured_g, kettle_pour_rate_gps):")
            sampledPoints.forEach { pt ->
                appendLine(String.format(Locale.US, "  %.0fs: %.1fg poured, %.1fg/s kettle rate", pt.t, pt.w, pt.f))
            }
        }
    }

    fun parseResponse(
        rawResponse: String,
        diagnostics: EspressoCurveDiagnostics? = null,
        language: AppLanguage = AppLanguage.ENGLISH,
        isFilter: Boolean = false,
        filterDiagnostics: FilterPourDiagnostics? = null
    ): ShotCurveAnalysis? {
        val jsonSlice = extractJsonObject(rawResponse) ?: return null
        val decoded = runCatching {
            json.decodeFromString(GeminiShotAnalysisJson.serializer(), jsonSlice)
        }.getOrNull() ?: return null

        val parsedVerdict = parseVerdict(decoded.verdict, isFilter = isFilter) ?: return null
        var summary = decoded.summary?.trim().orEmpty()
        if (summary.isBlank()) return null
        var recommendation = decoded.recommendation?.trim().orEmpty()
        var delta = decoded.grindDeltaSteps
            ?.takeIf { it.isFinite() && it in -5.0..5.0 }
            ?.let { (it * 10.0).roundToInt() / 10.0 }

        var finalVerdict = parsedVerdict

        if (isFilter) {
            val combinedLower = "$summary $recommendation".lowercase(Locale.ROOT)
            val hallucinatedEspressoPhysics = listOf(
                "channel", "galette", "puck", " bar", "pression", "pressure",
                "粉饼", "通道效应", "高压"
            ).any { token -> combinedLower.contains(token) }

            if (filterDiagnostics != null) {
                val filterIssue = filterDiagnostics.isAggressivePour ||
                    filterDiagnostics.isShortBloom ||
                    filterDiagnostics.isLongContact ||
                    filterDiagnostics.isShortContact
                if (hallucinatedEspressoPhysics || (filterIssue && finalVerdict.isPositive)) {
                    finalVerdict = filterDiagnostics.suggestedVerdict
                    summary = buildFilterFallbackSummary(filterDiagnostics, language)
                    recommendation = buildFilterFallbackRecommendation(filterDiagnostics, language)
                    delta = null
                }
            } else if (hallucinatedEspressoPhysics) {
                return null
            }
            if (!filterDiagnostics.let { it != null && (it.isLongContact || it.isShortContact) }) {
                delta = null
            }
            return ShotCurveAnalysis(
                verdict = finalVerdict,
                summary = summary,
                recommendation = recommendation,
                grindDeltaSteps = delta
            )
        }

        // Espresso physics guardrail: prevent small on-device models from falsely reporting ON_TARGET
        // when the full-resolution curve clearly shows low puck resistance or channeling.
        if (diagnostics != null) {
            val severeAnomaly = diagnostics.isLowResistanceTooCoarse ||
                diagnostics.isChokedTooFine ||
                diagnostics.hasEndOfShotChanneling ||
                diagnostics.hasChanneling
            if (severeAnomaly && finalVerdict == GrindVerdict.ON_TARGET) {
                finalVerdict = diagnostics.suggestedVerdict
                summary = buildFallbackSummary(diagnostics, language)
                recommendation = buildFallbackRecommendation(diagnostics, language)
                delta = when (finalVerdict) {
                    GrindVerdict.TOO_COARSE -> -0.5
                    GrindVerdict.TOO_FINE -> 0.5
                    else -> delta
                }
            } else if (diagnostics.hasEndOfShotChanneling &&
                !summary.lowercase(Locale.ROOT).contains("channel") &&
                !summary.contains("通道")
            ) {
                val suffix = when (language) {
                    AppLanguage.FRENCH -> " Pic de channeling détecté en fin d'extraction."
                    AppLanguage.CHINESE -> " 萃取末段检测到明显通道效应。"
                    AppLanguage.ENGLISH -> " End-of-shot channeling spike detected."
                }
                summary = summary.trimEnd('.') + "." + suffix
            }
        }

        return ShotCurveAnalysis(
            verdict = finalVerdict,
            summary = summary,
            recommendation = recommendation,
            grindDeltaSteps = delta
        )
    }

    internal fun buildFallbackSummary(
        d: EspressoCurveDiagnostics,
        language: AppLanguage
    ): String = when (language) {
        AppLanguage.FRENCH -> when {
            d.isLowResistanceTooCoarse && d.hasEndOfShotChanneling ->
                String.format(
                    Locale.US,
                    "Résistance trop faible sous %.1f bar (pic à %.1f mL/s) avec un pic de channeling en fin d'extraction.",
                    d.mainPeakPressureBar,
                    d.mainPeakFlowMlps
                )
            d.isLowResistanceTooCoarse ->
                String.format(
                    Locale.US,
                    "Envolée du débit à %.1f mL/s sous %.1f bar : résistance de la galette trop faible (mouture trop grossière).",
                    d.mainPeakFlowMlps,
                    d.mainPeakPressureBar
                )
            d.hasEndOfShotChanneling ->
                String.format(
                    Locale.US,
                    "Pic brutal de débit à %.1f mL/s en fin d'extraction indiquant du channeling.",
                    d.endChannelingPeakFlowMlps ?: d.mainPeakFlowMlps
                )
            d.isChokedTooFine ->
                String.format(
                    Locale.US,
                    "Débit très faible (%.1f mL/s) sous %.1f bar : la galette freine trop l'extraction.",
                    d.mainAvgFlowMlps,
                    d.mainPeakPressureBar
                )
            else -> "Anomalie de débit détectée sur la courbe d'extraction."
        }
        AppLanguage.CHINESE -> when {
            d.isLowResistanceTooCoarse && d.hasEndOfShotChanneling ->
                String.format(
                    Locale.US,
                    "%.1f bar 高压下流速飙升至 %.1f mL/s，粉饼阻力偏低且末段出现通道效应。",
                    d.mainPeakPressureBar,
                    d.mainPeakFlowMlps
                )
            d.isLowResistanceTooCoarse ->
                String.format(
                    Locale.US,
                    "%.1f bar 下峰值流速达 %.1f mL/s，粉饼阻力不足，研磨偏粗。",
                    d.mainPeakPressureBar,
                    d.mainPeakFlowMlps
                )
            d.hasEndOfShotChanneling ->
                String.format(
                    Locale.US,
                    "萃取末段流速突增至 %.1f mL/s，存在通道效应。",
                    d.endChannelingPeakFlowMlps ?: d.mainPeakFlowMlps
                )
            d.isChokedTooFine ->
                String.format(
                    Locale.US,
                    "%.1f bar 下平均流速仅 %.1f mL/s，粉饼过细导致堵水。",
                    d.mainPeakPressureBar,
                    d.mainAvgFlowMlps
                )
            else -> "萃取曲线检测到流速异常。"
        }
        AppLanguage.ENGLISH -> when {
            d.isLowResistanceTooCoarse && d.hasEndOfShotChanneling ->
                String.format(
                    Locale.US,
                    "Low puck resistance under %.1f bar (flow surged to %.1f mL/s) with an end-of-shot channeling spike.",
                    d.mainPeakPressureBar,
                    d.mainPeakFlowMlps
                )
            d.isLowResistanceTooCoarse ->
                String.format(
                    Locale.US,
                    "Flow surged to %.1f mL/s under %.1f bar, pointing to low puck resistance (grind too coarse).",
                    d.mainPeakFlowMlps,
                    d.mainPeakPressureBar
                )
            d.hasEndOfShotChanneling ->
                String.format(
                    Locale.US,
                    "Sharp flow spike to %.1f mL/s near the end of extraction indicates channeling.",
                    d.endChannelingPeakFlowMlps ?: d.mainPeakFlowMlps
                )
            d.isChokedTooFine ->
                String.format(
                    Locale.US,
                    "Very slow flow (%.1f mL/s avg) under %.1f bar indicates a choked puck (too fine).",
                    d.mainAvgFlowMlps,
                    d.mainPeakPressureBar
                )
            else -> "Flow anomaly detected during extraction."
        }
    }

    internal fun buildFallbackRecommendation(
        d: EspressoCurveDiagnostics,
        language: AppLanguage
    ): String = when (language) {
        AppLanguage.FRENCH -> when {
            d.isLowResistanceTooCoarse && d.hasChanneling ->
                "Affinez la mouture et soignez le WDT / tassage pour limiter le channeling en fin d'extraction."
            d.isLowResistanceTooCoarse ->
                "Affinez la mouture (ou augmentez légèrement la dose) pour freiner le débit."
            d.hasChanneling ->
                "Vérifiez la répartition (WDT) et le tassage avant d'ajuster la mouture."
            d.isChokedTooFine ->
                "Grossissez légèrement la mouture pour libérer le débit."
            else -> "Ajustez légèrement la mouture selon le goût en tasse."
        }
        AppLanguage.CHINESE -> when {
            d.isLowResistanceTooCoarse && d.hasChanneling ->
                "调细研磨并加强布粉(WDT)与压粉均匀度，减少末段通道效应。"
            d.isLowResistanceTooCoarse ->
                "适当调细研磨或微增粉量以增加粉饼阻力。"
            d.hasChanneling ->
                "重点检查布粉(WDT)和压粉平整度，避免通道效应。"
            d.isChokedTooFine ->
                "适当调粗研磨以加快流速。"
            else -> "结合口感微调研磨度。"
        }
        AppLanguage.ENGLISH -> when {
            d.isLowResistanceTooCoarse && d.hasChanneling ->
                "Grind finer and tighten WDT / tamp prep to prevent end-of-shot channeling."
            d.isLowResistanceTooCoarse ->
                "Grind finer (or increase dose slightly) to build puck resistance."
            d.hasChanneling ->
                "Focus on even WDT distribution and level tamping before changing grind."
            d.isChokedTooFine ->
                "Grind coarser to open up flow and avoid choking."
            else -> "Adjust grind slightly based on taste."
        }
    }

    internal fun buildFilterFallbackSummary(
        d: FilterPourDiagnostics,
        language: AppLanguage
    ): String = when (language) {
        AppLanguage.FRENCH -> when {
            d.isAggressivePour -> String.format(
                Locale.US,
                "Versement manuel rapide (pic à %.1f g/s sur %d versements) pouvant créer trop d'agitation dans le lit de café.",
                d.activePourPeakRateGps,
                d.detectedPours.size.coerceAtLeast(1)
            )
            d.isShortBloom -> String.format(
                Locale.US,
                "Temps de bloom court (%.0fs avant le 2e versement) pour %.0fg d'eau versée.",
                d.bloomWaitSec ?: 0.0,
                d.bloomWaterGrams ?: 0.0
            )
            d.isLongContact -> String.format(
                Locale.US,
                "Durée totale longue (%.0fs pour %.0fg versés en %d versements).",
                d.totalTimeSec,
                d.totalWaterGrams,
                d.detectedPours.size.coerceAtLeast(1)
            )
            d.isShortContact -> String.format(
                Locale.US,
                "Durée totale courte (%.0fs pour %.0fg versés en %d versements).",
                d.totalTimeSec,
                d.totalWaterGrams,
                d.detectedPours.size.coerceAtLeast(1)
            )
            else -> String.format(
                Locale.US,
                "%d versements réguliers (débit bouilloire ~%.1f g/s) pour %.0fg en %.0fs.",
                d.detectedPours.size.coerceAtLeast(1),
                d.activePourAvgRateGps,
                d.totalWaterGrams,
                d.totalTimeSec
            )
        }
        AppLanguage.CHINESE -> when {
            d.isAggressivePour -> String.format(
                Locale.US,
                "手冲注水速度偏急（%d 段注水峰值 %.1f g/s），可能增加粉层扰动与细粉堵塞风险。",
                d.detectedPours.size.coerceAtLeast(1),
                d.activePourPeakRateGps
            )
            d.isShortBloom -> String.format(
                Locale.US,
                "闷蒸等待时间偏短（约 %.0fs 后即开始第二段注水）。",
                d.bloomWaitSec ?: 0.0
            )
            d.isLongContact -> String.format(
                Locale.US,
                "总冲煮时长偏长（%d 段共注水 %.0fg，耗时 %.0fs）。",
                d.detectedPours.size.coerceAtLeast(1),
                d.totalWaterGrams,
                d.totalTimeSec
            )
            d.isShortContact -> String.format(
                Locale.US,
                "总冲煮时长偏短（%d 段共注水 %.0fg，耗时 %.0fs）。",
                d.detectedPours.size.coerceAtLeast(1),
                d.totalWaterGrams,
                d.totalTimeSec
            )
            else -> String.format(
                Locale.US,
                "%d 段注水节奏平稳（平均注水速率 %.1f g/s），总耗时 %.0fs。",
                d.detectedPours.size.coerceAtLeast(1),
                d.activePourAvgRateGps,
                d.totalTimeSec
            )
        }
        AppLanguage.ENGLISH -> when {
            d.isAggressivePour -> String.format(
                Locale.US,
                "Fast kettle pouring (%.1f g/s peak across %d pours), which increases bed agitation.",
                d.activePourPeakRateGps,
                d.detectedPours.size.coerceAtLeast(1)
            )
            d.isShortBloom -> String.format(
                Locale.US,
                "Short bloom pause (%.0fs before pour 2) after %.0fg bloom water.",
                d.bloomWaitSec ?: 0.0,
                d.bloomWaterGrams ?: 0.0
            )
            d.isLongContact -> String.format(
                Locale.US,
                "Long total brew duration (%.0fs for %.0fg across %d pours).",
                d.totalTimeSec,
                d.totalWaterGrams,
                d.detectedPours.size.coerceAtLeast(1)
            )
            d.isShortContact -> String.format(
                Locale.US,
                "Short total brew duration (%.0fs for %.0fg across %d pours).",
                d.totalTimeSec,
                d.totalWaterGrams,
                d.detectedPours.size.coerceAtLeast(1)
            )
            else -> String.format(
                Locale.US,
                "%d steady manual pours (~%.1f g/s kettle rate) reaching %.0fg in %.0fs.",
                d.detectedPours.size.coerceAtLeast(1),
                d.activePourAvgRateGps,
                d.totalWaterGrams,
                d.totalTimeSec
            )
        }
    }

    internal fun buildFilterFallbackRecommendation(
        d: FilterPourDiagnostics,
        language: AppLanguage
    ): String = when (language) {
        AppLanguage.FRENCH -> when {
            d.isAggressivePour ->
                "Versez plus doucement (4–6 g/s) près de la surface pour limiter l'agitation des fines."
            d.isShortBloom ->
                "Laissez dégazer le bloom 30–40s avant de lancer le deuxième versement."
            d.isLongContact ->
                "Si la tasse est astringente, grossissez un peu la mouture ou versez plus doucement."
            d.isShortContact ->
                "Si la tasse manque de corps, affinez légèrement la mouture ou fractionnez davantage vos versements."
            else ->
                "Cadence de versement propre — ajustez uniquement selon l'équilibre en tasse."
        }
        AppLanguage.CHINESE -> when {
            d.isAggressivePour ->
                "建议放缓水柱至 4–6 g/s 并降低注水高度，减少粉层过度扰动。"
            d.isShortBloom ->
                "建议将闷蒸时间延长至 30–40 秒，让咖啡粉充分排气。"
            d.isLongContact ->
                "若口感偏涩，可略微调粗研磨或减少注水扰动。"
            d.isShortContact ->
                "若风味偏淡偏酸，可略微调细研磨或适当增加分段。"
            else ->
                "注水节奏理想，仅需根据杯中风味微调即可。"
        }
        AppLanguage.ENGLISH -> when {
            d.isAggressivePour ->
                "Pour more gently (4–6 g/s) closer to the bed to reduce agitation and fines migration."
            d.isShortBloom ->
                "Allow a full 30–40s bloom pause for degassing before starting pour 2."
            d.isLongContact ->
                "If the cup tastes drying, grind slightly coarser or pour with gentler agitation."
            d.isShortContact ->
                "If the cup tastes thin or sharp, grind slightly finer or space out your pour pulses."
            else ->
                "Clean pouring cadence — only tweak grind or ratio based on taste in the cup."
        }
    }

    /**
     * Adjusts a [NextDialInTip] using the Gemini Nano curve analysis so the saved next-brew
     * recommendation reflects both taste diagnosis and physical extraction curve behavior.
     */
    fun adjustNextDialInTip(
        baseTip: NextDialInTip?,
        analysis: ShotCurveAnalysis?,
        beanId: Long?,
        mode: BrewMode,
        currentGrindSize: String
    ): NextDialInTip? {
        if (analysis == null || analysis.verdict.isPositive) return baseTip
        if (beanId == null) return baseTip

        val numericGrind = currentGrindSize.trim().replace(',', '.').toDoubleOrNull()
        val aiDelta = analysis.grindDeltaSteps?.takeIf { kotlin.math.abs(it) >= 0.1 }
        val adjustedGrind = if (numericGrind != null && aiDelta != null) {
            val nextVal = (numericGrind + aiDelta).coerceAtLeast(0.0)
            String.format(Locale.US, "%.1f", nextVal)
        } else {
            baseTip?.suggestedGrind
        }

        val combinedSummary = when {
            analysis.recommendation.isNotBlank() && baseTip != null && baseTip.summaryText.isNotBlank() ->
                "${analysis.recommendation} · ${baseTip.summaryText}"
            analysis.recommendation.isNotBlank() -> analysis.recommendation
            else -> baseTip?.summaryText.orEmpty()
        }

        return (baseTip ?: NextDialInTip(
            beanId = beanId,
            brewMode = mode.name,
            diagnosisKey = "AI_${analysis.verdict.name}",
            summaryText = combinedSummary
        )).copy(
            summaryText = combinedSummary,
            suggestedGrind = adjustedGrind
        )
    }

    private fun parseVerdict(raw: String?, isFilter: Boolean = false): GrindVerdict? {
        val normalized = raw?.trim()?.uppercase(Locale.ROOT)?.replace(' ', '_')?.replace('-', '_')
            ?: return null
        val matched = GrindVerdict.entries.firstOrNull { it.name == normalized } ?: when {
            normalized.contains("BLOOM") -> GrindVerdict.BLOOM_SHORT
            normalized.contains("IRREGULAR") || normalized.contains("UNEVEN") -> GrindVerdict.POUR_IRREGULAR
            normalized.contains("POUR") && normalized.contains("FAST") -> GrindVerdict.POUR_TOO_FAST
            normalized.contains("STEADY") -> GrindVerdict.POUR_STEADY
            normalized.contains("LONG") -> GrindVerdict.CONTACT_LONG
            normalized.contains("SHORT") -> GrindVerdict.CONTACT_SHORT
            normalized.contains("CHANNEL") -> GrindVerdict.CHANNELING
            normalized.contains("SLIGHT") && normalized.contains("FINE") -> GrindVerdict.SLIGHTLY_FINE
            normalized.contains("FINE") || normalized.contains("CHOK") -> GrindVerdict.TOO_FINE
            normalized.contains("SLIGHT") && normalized.contains("COARSE") -> GrindVerdict.SLIGHTLY_COARSE
            normalized.contains("COARSE") || normalized.contains("FAST") || normalized.contains("GUSH") -> GrindVerdict.TOO_COARSE
            normalized.contains("TARGET") || normalized.contains("BALANCED") || normalized.contains("GOOD") -> GrindVerdict.ON_TARGET
            else -> null
        } ?: return null

        if (!isFilter) return matched
        return when (matched) {
            GrindVerdict.ON_TARGET -> GrindVerdict.POUR_STEADY
            GrindVerdict.CHANNELING -> GrindVerdict.POUR_IRREGULAR
            GrindVerdict.TOO_FINE, GrindVerdict.SLIGHTLY_FINE -> GrindVerdict.CONTACT_LONG
            GrindVerdict.TOO_COARSE, GrindVerdict.SLIGHTLY_COARSE -> GrindVerdict.CONTACT_SHORT
            else -> matched
        }
    }

    private fun downsampleEvenly(points: List<ShotTelemetryPoint>, maxPoints: Int): List<ShotTelemetryPoint> {
        if (points.size <= maxPoints || maxPoints < 2) return points
        val result = ArrayList<ShotTelemetryPoint>(maxPoints)
        val step = (points.size - 1).toDouble() / (maxPoints - 1).toDouble()
        for (i in 0 until maxPoints) {
            val idx = (i * step).roundToInt().coerceIn(0, points.lastIndex)
            result.add(points[idx])
        }
        return result
    }

    internal fun extractJsonObject(raw: String): String? {
        val cleaned = raw
            .replace(Regex("```(?:json)?", RegexOption.IGNORE_CASE), "")
            .replace("```", "")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return cleaned.substring(start, end + 1)
    }
}

/**
 * On-device Gemini Nano telemetry curve analyzer backed by Android's AICore
 * (ML Kit GenAI Prompt API). Grounded with deterministic curve physics diagnostics
 * for both Espresso (pressure/flow/channeling) and manual Filter Pour-Over (kettle pour pulses).
 */
class GeminiNanoShotAnalyzer {
    @Volatile
    private var client: GenerativeModel? = null

    private fun getOrCreateClient(): GenerativeModel? = runCatching {
        client ?: Generation.getClient().also { client = it }
    }.getOrNull()

    suspend fun isAvailable(): Boolean = withContext(Dispatchers.IO) {
        val model = getOrCreateClient() ?: return@withContext false
        runCatching {
            model.checkStatus() == FeatureStatus.AVAILABLE
        }.getOrDefault(false)
    }

    suspend fun analyze(
        telemetry: ShotTelemetryEntity,
        brewMode: BrewMode,
        doseGrams: Double,
        yieldGrams: Double,
        timeSeconds: Double,
        temperatureC: Double,
        grindSize: String,
        roastLevel: String?,
        language: AppLanguage
    ): ShotCurveAnalysis? = withContext(Dispatchers.IO) {
        val model = getOrCreateClient() ?: return@withContext null
        val available = runCatching {
            model.checkStatus() == FeatureStatus.AVAILABLE
        }.getOrDefault(false)
        if (!available) return@withContext null

        val isFilter = brewMode == BrewMode.FILTER
        val samples = MeticulousShotMapper.decodeSamples(telemetry.samplesJson)
        val espressoDiag = if (!isFilter) {
            ShotCurveAnalysisParser.extractEspressoDiagnostics(samples, telemetry.profileName)
        } else {
            null
        }
        val filterDiag = if (isFilter) {
            val filterMeta = MeticulousShotMapper.decodeFilterTelemetryMeta(telemetry.profileJson)
            ShotCurveAnalysisParser.extractFilterPourDiagnostics(
                samples = samples,
                doseGrams = doseGrams,
                targetWaterGrams = yieldGrams,
                fallbackTotalTimeSec = timeSeconds,
                plannedPourCount = filterMeta?.pourMarkers?.size?.takeIf { it > 0 }
            )
        } else {
            null
        }

        val prompt = ShotCurveAnalysisParser.buildPrompt(
            telemetry = telemetry,
            brewMode = brewMode,
            doseGrams = doseGrams,
            yieldGrams = yieldGrams,
            timeSeconds = timeSeconds,
            temperatureC = temperatureC,
            grindSize = grindSize,
            roastLevel = roastLevel,
            language = language,
            espressoDiagnostics = espressoDiag,
            filterDiagnostics = filterDiag
        )
        return@withContext try {
            val response = model.generateContent(
                generateContentRequest(TextPart(prompt)) {}
            )
            val outputText = response.candidates.firstOrNull()?.text.orEmpty()
            ShotCurveAnalysisParser.parseResponse(
                rawResponse = outputText,
                diagnostics = espressoDiag,
                language = language,
                isFilter = isFilter,
                filterDiagnostics = filterDiag
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun close() {
        runCatching { client?.close() }
        client = null
    }
}

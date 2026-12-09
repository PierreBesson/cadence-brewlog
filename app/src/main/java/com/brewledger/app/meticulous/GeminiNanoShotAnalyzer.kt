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
    CHANNELING;

    fun localizedLabel(language: AppLanguage): String = when (language) {
        AppLanguage.FRENCH -> when (this) {
            TOO_FINE -> "Trop fin"
            SLIGHTLY_FINE -> "Un peu fin"
            ON_TARGET -> "Bien réglé"
            SLIGHTLY_COARSE -> "Un peu grossier"
            TOO_COARSE -> "Trop grossier"
            CHANNELING -> "Channeling"
        }
        AppLanguage.CHINESE -> when (this) {
            TOO_FINE -> "研磨过细"
            SLIGHTLY_FINE -> "略微偏细"
            ON_TARGET -> "研磨适中"
            SLIGHTLY_COARSE -> "略微偏粗"
            TOO_COARSE -> "研磨过粗"
            CHANNELING -> "存在通道效应"
        }
        AppLanguage.ENGLISH -> when (this) {
            TOO_FINE -> "Too Fine"
            SLIGHTLY_FINE -> "Slightly Fine"
            ON_TARGET -> "On Target"
            SLIGHTLY_COARSE -> "Slightly Coarse"
            TOO_COARSE -> "Too Coarse"
            CHANNELING -> "Channeling"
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
        espressoDiagnostics: EspressoCurveDiagnostics? = null
    ): String {
        val samples = MeticulousShotMapper.decodeSamples(telemetry.samplesJson)
        val isFilter = brewMode == BrewMode.FILTER
        val diagnostics = espressoDiagnostics ?: if (!isFilter) {
            extractEspressoDiagnostics(samples, telemetry.profileName)
        } else {
            null
        }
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
            appendLine("You are an expert specialty coffee barista analyzing a real extraction telemetry curve.")
            appendLine("Write 'summary' and 'recommendation' in $langName.")
            appendLine("Style: concise, insightful, grounded in the actual phases (pre-infusion, pressure ramp, flow peaks, channeling).")
            appendLine("Keep 'summary' to 1-2 short sentences (max 32 words) and 'recommendation' to 1 short sentence (max 22 words).")
            appendLine("Return ONLY a valid JSON object:")
            appendLine("""{"verdict":"TOO_FINE|SLIGHTLY_FINE|ON_TARGET|SLIGHTLY_COARSE|TOO_COARSE|CHANNELING","summary":"","recommendation":"","grindDeltaSteps":0.0}""")
            appendLine("Rules:")
            appendLine("- Recommend the MOST impactful improvement — NOT necessarily grind size! Consider puck prep (WDT, level tamp, paper filter), pre-infusion duration, pressure decline/ramp, dose, ratio, temperature, or pour rate/agitation (for filter).")
            appendLine("- Only set non-zero grindDeltaSteps if grind size is genuinely the primary fix (0.0 if puck prep, pre-infusion, or profile is the real fix).")
            appendLine("- Never say ON_TARGET if high-pressure flow surged above 4.5 mL/s or channeling was detected.")
            appendLine("- If channeling is detected (mid-shot or end-of-shot), prioritize puck prep (WDT, even tamping) and/or gentler pressure decline or shorter bloom before blaming grind alone.")
            appendLine()
            appendLine("Brew context:")
            appendLine("- Mode: ${if (isFilter) "Filter Pour-Over" else "Espresso"}")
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
            if (isFilter) {
                val filterMeta = MeticulousShotMapper.decodeFilterTelemetryMeta(telemetry.profileJson)
                appendLine(String.format(Locale.US, "- Peak flow: %.1f g/s | Avg flow: %.1f g/s", peakF, avgFlow))
                filterMeta?.pourMarkers?.take(6)?.takeIf { it.isNotEmpty() }?.let { markers ->
                    val plan = markers.joinToString(", ") { m ->
                        "${m.label}@${m.timeSec.roundToInt()}s->${m.targetGrams ?: "?"}g"
                    }
                    appendLine("- Planned pours: $plan")
                }
                appendLine("- Curve (t_s, water_g, flow_gps):")
                sampledPoints.forEach { pt ->
                    appendLine(String.format(Locale.US, "  %.0fs: %.1fg, %.1fg/s", pt.t, pt.w, pt.f))
                }
            } else {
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
    }

    fun parseResponse(
        rawResponse: String,
        diagnostics: EspressoCurveDiagnostics? = null,
        language: AppLanguage = AppLanguage.ENGLISH
    ): ShotCurveAnalysis? {
        val jsonSlice = extractJsonObject(rawResponse) ?: return null
        val decoded = runCatching {
            json.decodeFromString(GeminiShotAnalysisJson.serializer(), jsonSlice)
        }.getOrNull() ?: return null

        val parsedVerdict = parseVerdict(decoded.verdict) ?: return null
        var summary = decoded.summary?.trim().orEmpty()
        if (summary.isBlank()) return null
        var recommendation = decoded.recommendation?.trim().orEmpty()
        var delta = decoded.grindDeltaSteps
            ?.takeIf { it.isFinite() && it in -5.0..5.0 }
            ?.let { (it * 10.0).roundToInt() / 10.0 }

        var finalVerdict = parsedVerdict

        // Physics guardrail: prevent small on-device models from falsely reporting ON_TARGET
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
        if (analysis == null || analysis.verdict == GrindVerdict.ON_TARGET) return baseTip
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

    private fun parseVerdict(raw: String?): GrindVerdict? {
        val normalized = raw?.trim()?.uppercase(Locale.ROOT)?.replace(' ', '_')?.replace('-', '_')
            ?: return null
        return GrindVerdict.entries.firstOrNull { it.name == normalized } ?: when {
            normalized.contains("CHANNEL") -> GrindVerdict.CHANNELING
            normalized.contains("SLIGHT") && normalized.contains("FINE") -> GrindVerdict.SLIGHTLY_FINE
            normalized.contains("FINE") || normalized.contains("CHOK") -> GrindVerdict.TOO_FINE
            normalized.contains("SLIGHT") && normalized.contains("COARSE") -> GrindVerdict.SLIGHTLY_COARSE
            normalized.contains("COARSE") || normalized.contains("FAST") || normalized.contains("GUSH") -> GrindVerdict.TOO_COARSE
            normalized.contains("TARGET") || normalized.contains("BALANCED") || normalized.contains("GOOD") -> GrindVerdict.ON_TARGET
            else -> null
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
 * so small on-device models accurately catch low puck resistance and end-of-shot channeling.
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
        val diagnostics = if (!isFilter) {
            val samples = MeticulousShotMapper.decodeSamples(telemetry.samplesJson)
            ShotCurveAnalysisParser.extractEspressoDiagnostics(samples, telemetry.profileName)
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
            espressoDiagnostics = diagnostics
        )
        return@withContext try {
            val response = model.generateContent(
                generateContentRequest(TextPart(prompt)) {}
            )
            val outputText = response.candidates.firstOrNull()?.text.orEmpty()
            ShotCurveAnalysisParser.parseResponse(
                rawResponse = outputText,
                diagnostics = diagnostics,
                language = language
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

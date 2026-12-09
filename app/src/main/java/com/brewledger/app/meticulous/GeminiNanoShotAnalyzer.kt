package com.brewledger.app.meticulous

import com.brewledger.app.data.BrewMath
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
            SLIGHTLY_COARSE -> "Un peu gros"
            TOO_COARSE -> "Trop gros"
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

@Serializable
internal data class GeminiShotAnalysisJson(
    val verdict: String? = null,
    val summary: String? = null,
    val recommendation: String? = null,
    val grindDeltaSteps: Double? = null
)

/**
 * Pure-Kotlin prompt builder, JSON response parser, and NextDialInTip adjuster
 * for on-device Gemini Nano telemetry curve analysis.
 */
object ShotCurveAnalysisParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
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
        language: AppLanguage
    ): String {
        val samples = MeticulousShotMapper.decodeSamples(telemetry.samplesJson)
        val isFilter = brewMode == BrewMode.FILTER || MeticulousShotMapper.isFilterTelemetry(telemetry)
        val sampledPoints = downsampleEvenly(samples, maxPoints = 14)

        val firstDropSec = samples.firstOrNull { it.w >= 0.5 }?.t
        val peakP = samples.maxOfOrNull { it.p } ?: telemetry.peakPressureBar ?: 0.0
        val peakF = samples.maxOfOrNull { it.f } ?: telemetry.peakFlowMlPerSec ?: 0.0
        val finalW = samples.maxOfOrNull { it.w } ?: yieldGrams
        val totalT = samples.lastOrNull()?.t?.takeIf { it > 0.5 } ?: timeSeconds
        val avgFlow = if (totalT > 1.0) finalW / totalT else 0.0

        val langName = when (language) {
            AppLanguage.FRENCH -> "French"
            AppLanguage.CHINESE -> "Simplified Chinese"
            AppLanguage.ENGLISH -> "English"
        }

        return buildString {
            appendLine("You are an expert specialty coffee barista analyzing a real extraction telemetry curve.")
            appendLine("Judge grind size RELATIVE to the specific brew mode & profile (e.g. a 16-20s Turbo shot is NOT too coarse; a 35s blooming shot is NOT too fine).")
            appendLine("Write 'summary' and 'recommendation' in $langName. Keep each to 1 short sentence (max 20 words).")
            appendLine("Return ONLY a valid JSON object:")
            appendLine("""{"verdict":"TOO_FINE|SLIGHTLY_FINE|ON_TARGET|SLIGHTLY_COARSE|TOO_COARSE|CHANNELING","summary":"","recommendation":"","grindDeltaSteps":0.0}""")
            appendLine("Rules:")
            appendLine("- grindDeltaSteps: negative means grind finer (e.g. -0.5), positive means grind coarser (e.g. +0.5), 0.0 if on target.")
            appendLine("- Use CHANNELING if flow suddenly surges mid-shot while pressure drops.")
            appendLine()
            appendLine("Brew context:")
            appendLine("- Mode: ${if (isFilter) "Filter Pour-Over" else "Espresso"}")
            if (telemetry.profileName.isNotBlank()) appendLine("- Profile: ${telemetry.profileName}")
            if (!roastLevel.isNullOrBlank()) appendLine("- Roast: $roastLevel")
            appendLine(
                String.format(
                    Locale.US,
                    "- Dose: %.1fg -> Yield: %.1fg (1:%.2f) | Time: %.1fs | Temp: %.1fC | Grind: %s",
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
                        "- First drop: %s | Peak P: %.1f bar | Peak F: %.1f mL/s | Avg F: %.1f mL/s",
                        firstDropSec?.let { String.format(Locale.US, "%.1fs", it) } ?: "n/a",
                        peakP,
                        peakF,
                        avgFlow
                    )
                )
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

    fun parseResponse(rawResponse: String): ShotCurveAnalysis? {
        val jsonSlice = extractJsonObject(rawResponse) ?: return null
        val decoded = runCatching {
            json.decodeFromString(GeminiShotAnalysisJson.serializer(), jsonSlice)
        }.getOrNull() ?: return null

        val verdict = parseVerdict(decoded.verdict) ?: return null
        val summary = decoded.summary?.trim().orEmpty()
        if (summary.isBlank()) return null
        val recommendation = decoded.recommendation?.trim().orEmpty()
        val delta = decoded.grindDeltaSteps
            ?.takeIf { it.isFinite() && it in -5.0..5.0 }
            ?.let { (it * 10.0).roundToInt() / 10.0 }

        return ShotCurveAnalysis(
            verdict = verdict,
            summary = summary,
            recommendation = recommendation,
            grindDeltaSteps = delta
        )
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
 * (ML Kit GenAI Prompt API). Returns null silently on unsupported devices.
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

        val prompt = ShotCurveAnalysisParser.buildPrompt(
            telemetry = telemetry,
            brewMode = brewMode,
            doseGrams = doseGrams,
            yieldGrams = yieldGrams,
            timeSeconds = timeSeconds,
            temperatureC = temperatureC,
            grindSize = grindSize,
            roastLevel = roastLevel,
            language = language
        )
        return@withContext try {
            val response = model.generateContent(
                generateContentRequest(TextPart(prompt)) {}
            )
            val outputText = response.candidates.firstOrNull()?.text.orEmpty()
            ShotCurveAnalysisParser.parseResponse(outputText)
        } catch (_: Throwable) {
            null
        }
    }

    fun close() {
        runCatching { client?.close() }
        client = null
    }
}

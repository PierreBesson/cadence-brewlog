package com.brewledger.app.scanner

import android.graphics.Bitmap
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.ImagePart
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.ZoneId

@Serializable
internal data class GeminiBagJsonResponse(
    val name: String? = null,
    val roaster: String? = null,
    val origin: String? = null,
    val altitude: String? = null,
    val roastLevel: String? = null,
    val roastDate: String? = null,
    val variety: String? = null,
    val process: String? = null,
    val tastingNotes: String? = null,
    val bagWeightGrams: Double? = null,
    val comments: String? = null
)

/**
 * Pure-Kotlin helper that parses JSON returned by Gemini Nano and merges it with
 * the deterministic OCR baseline so dates/weights/altitudes are never lost.
 */
object GeminiNanoResponseParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun parseJsonToDraft(
        rawResponse: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ScannedBagDraft? {
        val jsonSlice = extractJsonObject(rawResponse) ?: return null
        val decoded = runCatching {
            json.decodeFromString(GeminiBagJsonResponse.serializer(), jsonSlice)
        }.getOrNull() ?: return null

        val roastDateMillis = decoded.roastDate
            ?.takeIf { it.isNotBlank() }
            ?.let { CoffeeBagTextParser.extractRoastDateMillis(listOf("Roasted $it"), zoneId) }

        val roastLevelName = decoded.roastLevel
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { raw ->
                com.brewledger.app.data.RoastLevel.entries.firstOrNull {
                    it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true)
                }?.name ?: CoffeeBagTextParser.inferRoastLevel(raw)?.name
            }

        return ScannedBagDraft(
            name = decoded.name?.trim().orEmpty(),
            roaster = decoded.roaster?.trim().orEmpty(),
            origin = decoded.origin?.trim().orEmpty(),
            altitude = decoded.altitude?.trim().orEmpty(),
            roastLevelName = roastLevelName,
            roastDateEpochMillis = roastDateMillis,
            variety = decoded.variety?.trim().orEmpty(),
            process = decoded.process?.trim().orEmpty(),
            tastingNotes = decoded.tastingNotes?.trim().orEmpty(),
            bagWeightGrams = decoded.bagWeightGrams?.takeIf { it in 20.0..5000.0 },
            comments = decoded.comments?.trim().orEmpty()
        )
    }

    fun mergeWithOcrFallback(
        aiDraft: ScannedBagDraft,
        ocrBaseline: ScannedBagDraft
    ): ScannedBagDraft {
        return ScannedBagDraft(
            name = aiDraft.name.ifBlank { ocrBaseline.name },
            roaster = aiDraft.roaster.ifBlank { ocrBaseline.roaster },
            origin = aiDraft.origin.ifBlank { ocrBaseline.origin },
            altitude = aiDraft.altitude.ifBlank { ocrBaseline.altitude },
            roastLevelName = aiDraft.roastLevelName ?: ocrBaseline.roastLevelName,
            roastDateEpochMillis = aiDraft.roastDateEpochMillis ?: ocrBaseline.roastDateEpochMillis,
            variety = aiDraft.variety.ifBlank { ocrBaseline.variety },
            process = aiDraft.process.ifBlank { ocrBaseline.process },
            tastingNotes = aiDraft.tastingNotes.ifBlank { ocrBaseline.tastingNotes },
            bagWeightGrams = aiDraft.bagWeightGrams ?: ocrBaseline.bagWeightGrams,
            comments = aiDraft.comments.ifBlank { ocrBaseline.comments }
        )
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
 * Progressive-enhancement on-device analyzer backed by Android's system-embedded
 * Gemini Nano via ML Kit GenAI Prompt API (AICore). Adds 0 MB of model weights
 * to the APK and gracefully returns null on unsupported devices so the scanner
 * falls back seamlessly to ML Kit OCR + CoffeeBagTextParser.
 */
class GeminiNanoBagAnalyzer {
    @Volatile
    private var client: GenerativeModel? = null

    private fun getOrCreateClient(): GenerativeModel? = runCatching {
        client ?: Generation.getClient().also { client = it }
    }.getOrNull()

    suspend fun isAvailable(): Boolean {
        val model = getOrCreateClient() ?: return false
        return runCatching {
            model.checkStatus() == FeatureStatus.AVAILABLE
        }.getOrDefault(false)
    }

    suspend fun analyze(
        frontBitmap: Bitmap?,
        backBitmap: Bitmap?,
        rawOcrTranscript: String
    ): ScannedBagDraft? {
        val model = getOrCreateClient() ?: return null
        val available = runCatching {
            model.checkStatus() == FeatureStatus.AVAILABLE
        }.getOrDefault(false)
        if (!available) return null

        val promptText = buildPrompt(rawOcrTranscript)
        val combinedBitmap = buildCompositeImage(frontBitmap, backBitmap)

        return try {
            val response = if (combinedBitmap != null) {
                model.generateContent(
                    generateContentRequest(
                        ImagePart(combinedBitmap),
                        TextPart(promptText)
                    ) {}
                )
            } else {
                model.generateContent(
                    generateContentRequest(TextPart(promptText)) {}
                )
            }
            val outputText = response.candidates.firstOrNull()?.text.orEmpty()
            GeminiNanoResponseParser.parseJsonToDraft(outputText)
        } catch (_: Throwable) {
            null
        } finally {
            if (combinedBitmap != null &&
                combinedBitmap !== frontBitmap &&
                combinedBitmap !== backBitmap
            ) {
                combinedBitmap.recycle()
            }
        }
    }

    private fun buildCompositeImage(front: Bitmap?, back: Bitmap?): Bitmap? {
        if (front == null && back == null) return null
        if (front != null && back == null) return BagImageLoader.downscaleBitmap(front, MAX_AI_IMAGE_PX)
        if (back != null && front == null) return BagImageLoader.downscaleBitmap(back, MAX_AI_IMAGE_PX)

        val scaledFront = BagImageLoader.downscaleBitmap(front!!, MAX_AI_HALF_PX)
        val scaledBack = BagImageLoader.downscaleBitmap(back!!, MAX_AI_HALF_PX)
        return try {
            val gap = 12
            val width = scaledFront.width + gap + scaledBack.width
            val height = maxOf(scaledFront.height, scaledBack.height)
            val canvasBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(canvasBitmap)
            canvas.drawColor(android.graphics.Color.BLACK)
            canvas.drawBitmap(scaledFront, 0f, (height - scaledFront.height) / 2f, null)
            canvas.drawBitmap(
                scaledBack,
                (scaledFront.width + gap).toFloat(),
                (height - scaledBack.height) / 2f,
                null
            )
            canvasBitmap
        } finally {
            if (scaledFront !== front) scaledFront.recycle()
            if (scaledBack !== back) scaledBack.recycle()
        }
    }

    fun close() {
        runCatching { client?.close() }
        client = null
    }

    private fun buildPrompt(rawOcrTranscript: String): String = buildString {
        appendLine("Extract specialty coffee bean details from these coffee bag front/back photos and OCR text.")
        appendLine("Return ONLY a valid JSON object with keys:")
        appendLine("""{"name":"","roaster":"","origin":"","altitude":"","roastLevel":"","roastDate":"","variety":"","process":"","tastingNotes":"","bagWeightGrams":null,"comments":""}""")
        appendLine("Rules:")
        appendLine("- roastLevel must be one of: ULTRA_LIGHT, LIGHT, MEDIUM_LIGHT, MEDIUM, MEDIUM_DARK, DARK, or empty.")
        appendLine("- roastDate must be YYYY-MM-DD if printed, else empty.")
        appendLine("- bagWeightGrams must be a number in grams (convert oz/kg to grams), else null.")
        appendLine("- Leave unknown fields as empty string or null. Do not invent values.")
        if (rawOcrTranscript.isNotBlank()) {
            appendLine()
            appendLine("OCR transcript:")
            appendLine(rawOcrTranscript.take(1800))
        }
    }

    companion object {
        private const val MAX_AI_IMAGE_PX = 768
        private const val MAX_AI_HALF_PX = 512
    }
}

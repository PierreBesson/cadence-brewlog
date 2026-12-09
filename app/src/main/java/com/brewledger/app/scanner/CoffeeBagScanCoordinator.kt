package com.brewledger.app.scanner

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext

/**
 * Orchestrates 100% offline coffee bag scanning:
 * 1. Decodes front/back images safely with EXIF rotation.
 * 2. Runs bundled ML Kit OCR v2 on front & back in parallel (~4 MB, <500ms).
 * 3. Parses structured fields via CoffeeBagTextParser as baseline.
 * 4. If Android's system-embedded Gemini Nano (AICore) is available on-device,
 *    refines the extraction multimodally and merges with OCR deterministic fields.
 */
class CoffeeBagScanCoordinator(
    private val context: Context
) {
    private val textRecognizer = MlKitBagTextRecognizer()
    private val geminiNanoAnalyzer = GeminiNanoBagAnalyzer()

    suspend fun scanBag(
        frontUri: Uri?,
        backUri: Uri?,
        onStageChanged: (BagScanStage) -> Unit = {}
    ): BagScanResult = withContext(Dispatchers.Default) {
        onStageChanged(BagScanStage.READING_LABELS)

        val frontBitmap = frontUri?.let {
            withContext(Dispatchers.IO) { BagImageLoader.decodeScaledBitmap(context, it, MAX_OCR_IMAGE_PX) }
        }
        val backBitmap = backUri?.let {
            withContext(Dispatchers.IO) { BagImageLoader.decodeScaledBitmap(context, it, MAX_OCR_IMAGE_PX) }
        }

        try {
            val frontDeferred = async {
                frontBitmap?.let { textRecognizer.recognize(it, BagSide.FRONT) }
            }
            val backDeferred = async {
                backBitmap?.let { textRecognizer.recognize(it, BagSide.BACK) }
            }
            val frontPage = frontDeferred.await()
            val backPage = backDeferred.await()

            val rawFront = frontPage?.fullText.orEmpty()
            val rawBack = backPage?.fullText.orEmpty()
            val combinedTranscript = buildString {
                if (rawFront.isNotBlank()) {
                    appendLine("FRONT:")
                    appendLine(rawFront)
                }
                if (rawBack.isNotBlank()) {
                    appendLine("BACK:")
                    appendLine(rawBack)
                }
            }.trim()

            onStageChanged(BagScanStage.PARSING_PROFILE)
            val ocrDraft = CoffeeBagTextParser.parse(frontPage, backPage)

            val aiDraft = if (geminiNanoAnalyzer.isAvailable()) {
                onStageChanged(BagScanStage.ANALYZING_AI)
                geminiNanoAnalyzer.analyze(
                    frontBitmap = frontBitmap,
                    backBitmap = backBitmap,
                    rawOcrTranscript = combinedTranscript
                )
            } else {
                null
            }

            val finalDraft = if (aiDraft != null && aiDraft.populatedFieldCount() > 0) {
                GeminiNanoResponseParser.mergeWithOcrFallback(aiDraft, ocrDraft)
            } else {
                ocrDraft
            }
            val engine = if (aiDraft != null && aiDraft.populatedFieldCount() > 0) {
                BagScanEngine.GEMINI_NANO
            } else {
                BagScanEngine.ON_DEVICE_OCR
            }

            BagScanResult(
                draft = finalDraft,
                engine = engine,
                rawFrontText = rawFront,
                rawBackText = rawBack
            )
        } finally {
            frontBitmap?.recycle()
            backBitmap?.recycle()
        }
    }

    fun cleanupTempFiles() {
        BagImageLoader.cleanupScanCache(context)
    }

    fun close() {
        textRecognizer.close()
        geminiNanoAnalyzer.close()
    }

    companion object {
        private const val MAX_OCR_IMAGE_PX = 1600
    }
}

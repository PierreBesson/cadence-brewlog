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
    ): BagScanResult = scanBagImages(
        imageUris = listOfNotNull(frontUri, backUri),
        onStageChanged = onStageChanged
    )

    suspend fun scanBagImages(
        imageUris: List<Uri>,
        onStageChanged: (BagScanStage) -> Unit = {}
    ): BagScanResult = withContext(Dispatchers.Default) {
        onStageChanged(BagScanStage.READING_LABELS)

        val bitmaps = imageUris.mapNotNull { uri ->
            withContext(Dispatchers.IO) { BagImageLoader.decodeScaledBitmap(context, uri, MAX_OCR_IMAGE_PX) }
        }

        try {
            val pages = bitmaps.mapIndexed { idx, bmp ->
                async {
                    val side = if (idx == 0) BagSide.FRONT else BagSide.BACK
                    textRecognizer.recognize(bmp, side)
                }
            }.map { it.await() }

            val firstPage = pages.firstOrNull()
            val extraPages = pages.drop(1)
            val mergedExtraPage = if (extraPages.isEmpty()) {
                null
            } else {
                OcrPage(
                    side = BagSide.BACK,
                    fullText = extraPages.map { it.fullText }.filter { it.isNotBlank() }.joinToString("\n"),
                    lines = extraPages.flatMap { it.lines },
                    imageHeight = extraPages.maxOfOrNull { it.imageHeight } ?: 0
                )
            }

            val rawFirst = firstPage?.fullText.orEmpty()
            val rawRest = mergedExtraPage?.fullText.orEmpty()
            val combinedTranscript = pages.mapIndexedNotNull { idx, page ->
                page.fullText.takeIf { it.isNotBlank() }?.let { "IMAGE ${idx + 1}:\n$it" }
            }.joinToString("\n\n").trim()

            onStageChanged(BagScanStage.PARSING_PROFILE)
            val ocrDraft = CoffeeBagTextParser.parse(firstPage, mergedExtraPage)

            val aiDraft = if (geminiNanoAnalyzer.isAvailable()) {
                onStageChanged(BagScanStage.ANALYZING_AI)
                geminiNanoAnalyzer.analyze(
                    frontBitmap = bitmaps.getOrNull(0),
                    backBitmap = bitmaps.getOrNull(1),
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
                rawFrontText = rawFirst,
                rawBackText = rawRest
            )
        } finally {
            bitmaps.forEach { it.recycle() }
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

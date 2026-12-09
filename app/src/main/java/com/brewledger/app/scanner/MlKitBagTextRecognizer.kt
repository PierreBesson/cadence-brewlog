package com.brewledger.app.scanner

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

/**
 * Bundled on-device ML Kit Text Recognition v2 wrapper (~4 MB, 100% offline).
 * Preserves bounding boxes and line heights so downstream parsing can infer
 * visual hierarchy (e.g. prominent front-bag roaster/coffee title vs fine print).
 */
class MlKitBagTextRecognizer {
    private val recognizer: TextRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun recognize(bitmap: Bitmap, side: BagSide): OcrPage {
        val image = InputImage.fromBitmap(bitmap, 0)
        val result = recognizer.process(image).await()
        val lines = result.textBlocks
            .flatMap { block -> block.lines }
            .mapNotNull { line ->
                val text = line.text.trim()
                if (text.isEmpty()) return@mapNotNull null
                val box = line.boundingBox
                OcrLine(
                    text = text,
                    top = box?.top ?: 0,
                    left = box?.left ?: 0,
                    height = box?.height() ?: 0,
                    width = box?.width() ?: 0
                )
            }
            .sortedWith(compareBy<OcrLine> { it.top }.thenBy { it.left })

        return OcrPage(
            side = side,
            fullText = result.text.trim(),
            lines = lines,
            imageHeight = bitmap.height
        )
    }

    fun close() {
        runCatching { recognizer.close() }
    }
}

package com.brewledger.app.scanner

import com.brewledger.app.data.BeanStorageState
import com.brewledger.app.data.CoffeeBeanEntity
import com.brewledger.app.data.RoastLevel
import kotlinx.serialization.Serializable

enum class BagSide {
    FRONT,
    BACK
}

enum class BagScanEngine {
    GEMINI_NANO,
    ON_DEVICE_OCR
}

enum class BagScanStage {
    IDLE,
    READING_LABELS,
    ANALYZING_AI,
    PARSING_PROFILE
}

data class OcrLine(
    val text: String,
    val top: Int,
    val left: Int,
    val height: Int,
    val width: Int
)

data class OcrPage(
    val side: BagSide,
    val fullText: String,
    val lines: List<OcrLine>,
    val imageHeight: Int = 0
)

@Serializable
data class ScannedBagDraft(
    val name: String = "",
    val roaster: String = "",
    val origin: String = "",
    val altitude: String = "",
    val roastLevelName: String? = null,
    val roastDateEpochMillis: Long? = null,
    val variety: String = "",
    val process: String = "",
    val tastingNotes: String = "",
    val bagWeightGrams: Double? = null,
    val comments: String = ""
) {
    fun resolvedRoastLevel(): RoastLevel {
        val raw = roastLevelName?.trim().orEmpty()
        if (raw.isEmpty()) return RoastLevel.LIGHT
        return RoastLevel.entries.firstOrNull {
            it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true)
        } ?: CoffeeBagTextParser.inferRoastLevel(raw) ?: RoastLevel.MEDIUM
    }

    fun toCoffeeBeanEntity(): CoffeeBeanEntity {
        val weight = bagWeightGrams?.takeIf { it in 20.0..5000.0 } ?: 250.0
        return CoffeeBeanEntity(
            name = name.trim(),
            roaster = roaster.trim(),
            origin = origin.trim(),
            altitude = altitude.trim(),
            roastLevel = resolvedRoastLevel().name,
            roastDateEpochMillis = roastDateEpochMillis,
            storageState = BeanStorageState.PEAK_OPEN.name,
            variety = variety.trim(),
            process = process.trim(),
            tastingNotes = tastingNotes.trim(),
            comments = comments.trim(),
            isSubstanceCatalog = false,
            isOnShelf = true,
            remainingGrams = weight,
            bagWeightGrams = weight
        )
    }

    fun populatedFieldCount(): Int {
        var count = 0
        if (name.isNotBlank()) count++
        if (roaster.isNotBlank()) count++
        if (origin.isNotBlank()) count++
        if (altitude.isNotBlank()) count++
        if (variety.isNotBlank()) count++
        if (process.isNotBlank()) count++
        if (tastingNotes.isNotBlank()) count++
        if (roastDateEpochMillis != null) count++
        if (bagWeightGrams != null) count++
        if (!roastLevelName.isNullOrBlank()) count++
        return count
    }
}

data class BagScanResult(
    val draft: ScannedBagDraft,
    val engine: BagScanEngine,
    val rawFrontText: String,
    val rawBackText: String
) {
    val combinedRawText: String
        get() = buildString {
            if (rawFrontText.isNotBlank()) {
                appendLine("[FRONT]")
                appendLine(rawFrontText.trim())
            }
            if (rawBackText.isNotBlank()) {
                if (isNotEmpty()) appendLine()
                appendLine("[BACK]")
                appendLine(rawBackText.trim())
            }
        }.trim()
}

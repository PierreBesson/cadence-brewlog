package com.brewledger.app.data

import android.content.Context
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId

object SubstanceCatalogLoader {
    private const val ASSET_FILE = "substance_coffees.json"

    fun loadFromAssets(context: Context): List<CoffeeBeanEntity> {
        val rawJson = runCatching {
            context.assets.open(ASSET_FILE).bufferedReader().use { it.readText() }
        }.getOrNull() ?: return emptyList()

        return parseJson(rawJson)
    }

    fun parseJson(rawJson: String): List<CoffeeBeanEntity> {
        val root = JSONObject(rawJson)
        val coffeesArray = root.optJSONArray("coffees") ?: return emptyList()
        val now = System.currentTimeMillis()
        val result = mutableListOf<CoffeeBeanEntity>()

        for (i in 0 until coffeesArray.length()) {
            val item = coffeesArray.optJSONObject(i) ?: continue
            val name = item.optString("name").trim()
            if (name.isEmpty()) continue

            val roastDateStr = item.optString("roastDate").trim()
            val roastDateMillis = parseIsoDateToEpochMillis(roastDateStr)

            result.add(
                CoffeeBeanEntity(
                    name = name,
                    roaster = item.optString("roaster", "Substance Café").ifBlank { "Substance Café" },
                    origin = item.optString("origin").trim(),
                    altitude = item.optString("altitude").trim(),
                    roastLevel = item.optString("roastLevel", RoastLevel.ULTRA_LIGHT.name)
                        .ifBlank { RoastLevel.ULTRA_LIGHT.name },
                    roastDateEpochMillis = roastDateMillis,
                    storageState = BeanStorageState.PEAK_OPEN.name,
                    variety = item.optString("variety").trim(),
                    process = item.optString("process").trim(),
                    tastingNotes = item.optString("tastingNotes").trim(),
                    comments = item.optString("comments").trim(),
                    isSubstanceCatalog = true,
                    isOnShelf = false,
                    catalogSource = "Substance Café",
                    // Preserve boutique ordering when sorted by createdAt DESC
                    createdAt = now - (i * 1_000L)
                )
            )
        }
        return result
    }

    private fun parseIsoDateToEpochMillis(isoDate: String): Long? {
        if (isoDate.isBlank() || isoDate == "null") return null
        return runCatching {
            LocalDate.parse(isoDate)
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        }.getOrNull()
    }
}

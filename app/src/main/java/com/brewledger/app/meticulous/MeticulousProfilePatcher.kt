package com.brewledger.app.meticulous

import com.brewledger.app.data.BrewMath
import com.brewledger.app.data.NextDialInTip
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class PatchedProfileResult(
    val patchedJson: String,
    val appliedChanges: List<String>
)

/**
 * Losslessly patches a Meticulous profile JSON (temperature, final_weight, and/or
 * pre-infusion/bloom stage time exit_trigger) while preserving all other Meticulous
 * schema fields (`variables`, `display`, `author_id`, `dynamics`, `limits`, etc.).
 */
object MeticulousProfilePatcher {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun hasMachineAdjustableParams(tip: NextDialInTip): Boolean =
        tip.suggestedTempC != null || tip.suggestedYieldGrams != null || tip.suggestedBloomSec != null

    fun patchProfileJson(
        rawProfileJson: String,
        temperatureC: Double? = null,
        finalWeightG: Double? = null,
        preInfusionSec: Double? = null
    ): Result<PatchedProfileResult> = runCatching {
        val root = json.parseToJsonElement(rawProfileJson) as? JsonObject
            ?: throw IllegalArgumentException("Profile JSON is not an object")

        val mutableRoot = root.toMutableMap()
        val changes = mutableListOf<String>()

        if (temperatureC != null && temperatureC in 70.0..100.0) {
            val rounded = round1(temperatureC)
            val prev = root["temperature"]?.jsonPrimitive?.doubleOrNull
            if (prev == null || abs(prev - rounded) >= 0.05) {
                mutableRoot["temperature"] = JsonPrimitive(rounded)
                changes += "Temp ${BrewMath.formatTemp(rounded)}"
            }
        }

        if (finalWeightG != null && finalWeightG in 5.0..200.0) {
            val rounded = round1(finalWeightG)
            val prev = root["final_weight"]?.jsonPrimitive?.doubleOrNull
            if (prev == null || abs(prev - rounded) >= 0.05) {
                mutableRoot["final_weight"] = JsonPrimitive(rounded)
                changes += "Yield ${BrewMath.formatGrams(rounded)}"
            }
        }

        if (preInfusionSec != null && preInfusionSec in 1.0..60.0) {
            val rounded = round1(preInfusionSec)
            val stagesEl = root["stages"] as? JsonArray
            if (stagesEl != null && stagesEl.isNotEmpty()) {
                var patchedBloom = false
                val updatedStages = stagesEl.map { stageEl ->
                    val stageObj = stageEl as? JsonObject
                    if (!patchedBloom && stageObj != null && isPreInfusionStage(stageObj)) {
                        val triggers = stageObj["exit_triggers"] as? JsonArray
                        if (triggers != null) {
                            var triggerPatched = false
                            val updatedTriggers = triggers.map { trigEl ->
                                val trigObj = trigEl as? JsonObject
                                val trigType = trigObj?.get("type")?.jsonPrimitive?.content.orEmpty()
                                if (!triggerPatched && trigObj != null && trigType.equals("time", ignoreCase = true)) {
                                    val prevVal = trigObj["value"]?.jsonPrimitive?.doubleOrNull
                                    triggerPatched = true
                                    patchedBloom = true
                                    if (prevVal == null || abs(prevVal - rounded) >= 0.05) {
                                        changes += "Bloom ${BrewMath.formatSeconds(rounded)}"
                                    }
                                    JsonObject(trigObj.toMutableMap().apply {
                                        put("value", JsonPrimitive(rounded))
                                    })
                                } else {
                                    trigEl
                                }
                            }
                            if (triggerPatched) {
                                JsonObject(stageObj.toMutableMap().apply {
                                    put("exit_triggers", JsonArray(updatedTriggers))
                                })
                            } else {
                                stageEl
                            }
                        } else {
                            stageEl
                        }
                    } else {
                        stageEl
                    }
                }
                if (patchedBloom) {
                    mutableRoot["stages"] = JsonArray(updatedStages)
                }
            }
        }

        PatchedProfileResult(
            patchedJson = JsonObject(mutableRoot).toString(),
            appliedChanges = changes
        )
    }

    /**
     * Removes large base64 `display.image` data URLs when storing profiles in local Room DB / Google Sheets sync
     * so we stay well below SQLite CursorWindow and Sheets 50k-character cell limits while preserving
     * `accentColor`, `shortDescription`, `description`, `variables`, `stages`, and all other fields.
     */
    fun stripLargeBase64Image(rawProfileJson: String, maxImageChars: Int = 4096): String = runCatching {
        val root = json.parseToJsonElement(rawProfileJson) as? JsonObject ?: return@runCatching rawProfileJson
        val displayObj = root["display"] as? JsonObject ?: return@runCatching rawProfileJson
        val imagePrim = displayObj["image"] as? JsonPrimitive ?: return@runCatching rawProfileJson
        val content = if (imagePrim.isString) imagePrim.content else return@runCatching rawProfileJson
        if (!content.startsWith("data:", ignoreCase = true) && content.length <= maxImageChars) {
            return@runCatching rawProfileJson
        }
        val updatedDisplay = JsonObject(displayObj.toMutableMap().apply { remove("image") })
        val updatedRoot = root.toMutableMap().apply { put("display", updatedDisplay) }
        JsonObject(updatedRoot).toString()
    }.getOrDefault(rawProfileJson)

    data class EditableProfileVariable(
        val key: String,
        val name: String,
        val type: String,
        val value: Double
    )

    data class EditableStageTrigger(
        val index: Int,
        val type: String,
        val value: Double?,
        val variableRef: String?,
        val relative: Boolean?,
        val comparison: String?
    )

    data class EditableStageLimit(
        val index: Int,
        val type: String,
        val value: Double?,
        val variableRef: String?
    )

    data class EditableProfileStage(
        val index: Int,
        val key: String,
        val name: String,
        val type: String,
        val temperatureDelta: Double?,
        val startTarget: Double?,
        val endTarget: Double?,
        val hasVariableTarget: Boolean,
        val triggers: List<EditableStageTrigger>,
        val limits: List<EditableStageLimit>
    )

    data class EditableMeticulousProfile(
        val name: String,
        val author: String,
        val shortDescription: String,
        val description: String,
        val accentColor: String?,
        val temperatureC: Double,
        val finalWeightG: Double,
        val variables: List<EditableProfileVariable>,
        val stages: List<EditableProfileStage>
    )

    data class MeticulousProfileEdits(
        val name: String? = null,
        val shortDescription: String? = null,
        val temperatureC: Double? = null,
        val finalWeightG: Double? = null,
        val variableValues: Map<String, Double> = emptyMap(),
        val stageTargetUpdates: Map<Int, Pair<Double?, Double?>> = emptyMap(),
        val stageTempDeltaUpdates: Map<Int, Double?> = emptyMap(),
        val stageTriggerUpdates: Map<Pair<Int, Int>, Double> = emptyMap(),
        val stageLimitUpdates: Map<Pair<Int, Int>, Double> = emptyMap()
    )

    fun extractEditableProfile(rawProfileJson: String): Result<EditableMeticulousProfile> = runCatching {
        val root = json.parseToJsonElement(rawProfileJson) as? JsonObject
            ?: throw IllegalArgumentException("Profile JSON is not an object")

        val name = root["name"]?.jsonPrimitive?.content.orEmpty()
        val author = root["author"]?.jsonPrimitive?.content.orEmpty()
        val displayObj = root["display"] as? JsonObject
        val shortDescription = displayObj?.get("shortDescription")?.jsonPrimitive?.content.orEmpty()
        val description = displayObj?.get("description")?.jsonPrimitive?.content.orEmpty()
        val accentColor = displayObj?.get("accentColor")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        val temperatureC = root["temperature"]?.jsonPrimitive?.doubleOrNull ?: 93.0
        val finalWeightG = root["final_weight"]?.jsonPrimitive?.doubleOrNull ?: 36.0

        val variables = (root["variables"] as? JsonArray).orEmpty().mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val key = obj["key"]?.jsonPrimitive?.content.orEmpty()
            val vName = obj["name"]?.jsonPrimitive?.content.orEmpty()
            val type = obj["type"]?.jsonPrimitive?.content.orEmpty()
            val value = obj["value"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            if (key.isBlank() && vName.isBlank()) return@mapNotNull null
            EditableProfileVariable(
                key = key,
                name = vName.ifBlank { key },
                type = type,
                value = value
            )
        }

        val stages = (root["stages"] as? JsonArray).orEmpty().mapIndexedNotNull { sIdx, el ->
            val stageObj = el as? JsonObject ?: return@mapIndexedNotNull null
            val sName = stageObj["name"]?.jsonPrimitive?.content.orEmpty()
            val sKey = stageObj["key"]?.jsonPrimitive?.content.orEmpty()
            val sType = stageObj["type"]?.jsonPrimitive?.content.orEmpty()
            val tempDelta = stageObj["temperature_delta"]?.jsonPrimitive?.doubleOrNull

            val dynamicsObj = stageObj["dynamics"] as? JsonObject
            val points = dynamicsObj?.get("points") as? JsonArray
            var hasVarTarget = false
            val pointYValues = points.orEmpty().map { ptEl ->
                val ptArr = ptEl as? JsonArray
                val yPrim = ptArr?.getOrNull(1) as? JsonPrimitive
                if (yPrim != null && yPrim.isString && yPrim.content.startsWith("$")) {
                    hasVarTarget = true
                    null
                } else {
                    yPrim?.doubleOrNull
                }
            }
            val startTarget = pointYValues.firstOrNull()
            val endTarget = if (pointYValues.size >= 2) pointYValues.lastOrNull() else null

            val triggers = (stageObj["exit_triggers"] as? JsonArray).orEmpty().mapIndexedNotNull { tIdx, trigEl ->
                val trigObj = trigEl as? JsonObject ?: return@mapIndexedNotNull null
                val tType = trigObj["type"]?.jsonPrimitive?.content.orEmpty()
                val valPrim = trigObj["value"] as? JsonPrimitive
                val isVar = valPrim?.isString == true && valPrim.content.startsWith("$")
                val numVal = if (!isVar) valPrim?.doubleOrNull else null
                val varRef = if (isVar) valPrim?.content else null
                val relative = trigObj["relative"]?.jsonPrimitive?.content?.toBooleanStrictOrNull()
                val comparison = trigObj["comparison"]?.jsonPrimitive?.content
                EditableStageTrigger(
                    index = tIdx,
                    type = tType,
                    value = numVal,
                    variableRef = varRef,
                    relative = relative,
                    comparison = comparison
                )
            }

            val limits = (stageObj["limits"] as? JsonArray).orEmpty().mapIndexedNotNull { lIdx, limEl ->
                val limObj = limEl as? JsonObject ?: return@mapIndexedNotNull null
                val lType = limObj["type"]?.jsonPrimitive?.content.orEmpty()
                val valPrim = limObj["value"] as? JsonPrimitive
                val isVar = valPrim?.isString == true && valPrim.content.startsWith("$")
                val numVal = if (!isVar) valPrim?.doubleOrNull else null
                val varRef = if (isVar) valPrim?.content else null
                EditableStageLimit(
                    index = lIdx,
                    type = lType,
                    value = numVal,
                    variableRef = varRef
                )
            }

            EditableProfileStage(
                index = sIdx,
                key = sKey,
                name = sName.ifBlank { sKey.ifBlank { "Stage ${sIdx + 1}" } },
                type = sType,
                temperatureDelta = tempDelta,
                startTarget = startTarget,
                endTarget = endTarget,
                hasVariableTarget = hasVarTarget,
                triggers = triggers,
                limits = limits
            )
        }

        EditableMeticulousProfile(
            name = name,
            author = author,
            shortDescription = shortDescription,
            description = description,
            accentColor = accentColor,
            temperatureC = temperatureC,
            finalWeightG = finalWeightG,
            variables = variables,
            stages = stages
        )
    }

    fun applyEdits(
        rawProfileJson: String,
        edits: MeticulousProfileEdits
    ): Result<PatchedProfileResult> = runCatching {
        val root = json.parseToJsonElement(rawProfileJson) as? JsonObject
            ?: throw IllegalArgumentException("Profile JSON is not an object")

        val mutableRoot = root.toMutableMap()
        val changes = mutableListOf<String>()

        edits.name?.trim()?.takeIf { it.isNotEmpty() }?.let { newName ->
            val prevName = root["name"]?.jsonPrimitive?.content.orEmpty()
            if (newName != prevName) {
                mutableRoot["name"] = JsonPrimitive(newName)
                changes += "Name"
            }
        }

        edits.shortDescription?.let { rawDesc ->
            val trimmed = rawDesc.trim().take(100)
            val displayObj = root["display"] as? JsonObject
            val prevDesc = displayObj?.get("shortDescription")?.jsonPrimitive?.content.orEmpty()
            if (trimmed != prevDesc) {
                val updatedDisplay = (displayObj?.toMutableMap() ?: mutableMapOf()).apply {
                    if (trimmed.isEmpty()) remove("shortDescription")
                    else put("shortDescription", JsonPrimitive(trimmed))
                }
                if (updatedDisplay.isNotEmpty()) {
                    mutableRoot["display"] = JsonObject(updatedDisplay)
                } else {
                    mutableRoot.remove("display")
                }
                changes += "Description"
            }
        }

        if (edits.temperatureC != null && edits.temperatureC in 70.0..100.0) {
            val rounded = round1(edits.temperatureC)
            val prev = root["temperature"]?.jsonPrimitive?.doubleOrNull
            if (prev == null || abs(prev - rounded) >= 0.05) {
                mutableRoot["temperature"] = JsonPrimitive(rounded)
                changes += "Temp ${BrewMath.formatTemp(rounded)}"
            }
        }

        if (edits.finalWeightG != null && edits.finalWeightG in 5.0..500.0) {
            val rounded = round1(edits.finalWeightG)
            val prev = root["final_weight"]?.jsonPrimitive?.doubleOrNull
            if (prev == null || abs(prev - rounded) >= 0.05) {
                mutableRoot["final_weight"] = JsonPrimitive(rounded)
                changes += "Yield ${BrewMath.formatGrams(rounded)}"
            }
        }

        if (edits.variableValues.isNotEmpty()) {
            val varsEl = root["variables"] as? JsonArray
            if (varsEl != null && varsEl.isNotEmpty()) {
                var anyVarChanged = false
                val updatedVars = varsEl.map { varEl ->
                    val varObj = varEl as? JsonObject ?: return@map varEl
                    val key = varObj["key"]?.jsonPrimitive?.content.orEmpty()
                    val newValueRaw = edits.variableValues[key] ?: return@map varEl
                    val newVal = round2(newValueRaw)
                    val prevVal = varObj["value"]?.jsonPrimitive?.doubleOrNull
                    if (prevVal == null || abs(prevVal - newVal) >= 0.01) {
                        anyVarChanged = true
                        val vLabel = varObj["name"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: key
                        changes += "$vLabel ${formatCompactNumber(newVal)}"
                        JsonObject(varObj.toMutableMap().apply {
                            put("value", toNumericPrimitive(newVal))
                        })
                    } else {
                        varEl
                    }
                }
                if (anyVarChanged) {
                    mutableRoot["variables"] = JsonArray(updatedVars)
                }
            }
        }

        val hasStageUpdates = edits.stageTargetUpdates.isNotEmpty() ||
            edits.stageTempDeltaUpdates.isNotEmpty() ||
            edits.stageTriggerUpdates.isNotEmpty() ||
            edits.stageLimitUpdates.isNotEmpty()

        if (hasStageUpdates) {
            val stagesEl = root["stages"] as? JsonArray
            if (stagesEl != null && stagesEl.isNotEmpty()) {
                var anyStageChanged = false
                val updatedStages = stagesEl.mapIndexed { sIdx, stageEl ->
                    val stageObj = stageEl as? JsonObject ?: return@mapIndexed stageEl
                    val stageMutable = stageObj.toMutableMap()
                    var thisStageChanged = false
                    val sLabel = stageObj["name"]?.jsonPrimitive?.content.orEmpty().ifBlank { "Stage ${sIdx + 1}" }

                    if (edits.stageTempDeltaUpdates.containsKey(sIdx)) {
                        val nextDelta = edits.stageTempDeltaUpdates[sIdx]?.let { round1(it).coerceIn(-20.0, 20.0) }
                        val prevDelta = stageObj["temperature_delta"]?.jsonPrimitive?.doubleOrNull
                        if (nextDelta == null || abs(nextDelta) < 0.05) {
                            if (prevDelta != null && abs(prevDelta) >= 0.05) {
                                stageMutable.remove("temperature_delta")
                                thisStageChanged = true
                                changes += "$sLabel temp offset 0°C"
                            }
                        } else if (prevDelta == null || abs(prevDelta - nextDelta) >= 0.05) {
                            stageMutable["temperature_delta"] = toNumericPrimitive(nextDelta)
                            thisStageChanged = true
                            changes += "$sLabel ${if (nextDelta > 0) "+" else ""}${formatCompactNumber(nextDelta)}°C"
                        }
                    }

                    edits.stageTargetUpdates[sIdx]?.let { (newStartRaw, newEndRaw) ->
                        val dynamicsObj = stageObj["dynamics"] as? JsonObject
                        val pointsArr = dynamicsObj?.get("points") as? JsonArray
                        if (dynamicsObj != null && pointsArr != null && pointsArr.isNotEmpty()) {
                            var pointsChanged = false
                            val updatedPoints = pointsArr.mapIndexed { pIdx, ptEl ->
                                val ptArr = ptEl as? JsonArray ?: return@mapIndexed ptEl
                                if (ptArr.size < 2) return@mapIndexed ptEl
                                val yPrim = ptArr[1] as? JsonPrimitive ?: return@mapIndexed ptEl
                                if (yPrim.isString && yPrim.content.startsWith("$")) return@mapIndexed ptEl
                                val desired = when {
                                    pIdx == 0 && newStartRaw != null -> round2(newStartRaw)
                                    pointsArr.size >= 2 && pIdx == pointsArr.lastIndex && newEndRaw != null -> round2(newEndRaw)
                                    else -> null
                                } ?: return@mapIndexed ptEl
                                val prevY = yPrim.doubleOrNull
                                if (prevY == null || abs(prevY - desired) >= 0.01) {
                                    pointsChanged = true
                                    JsonArray(ptArr.toMutableList().apply { set(1, toNumericPrimitive(desired)) })
                                } else {
                                    ptEl
                                }
                            }
                            if (pointsChanged) {
                                stageMutable["dynamics"] = JsonObject(dynamicsObj.toMutableMap().apply {
                                    put("points", JsonArray(updatedPoints))
                                })
                                thisStageChanged = true
                                changes += "$sLabel target"
                            }
                        }
                    }

                    val stageTriggerEdits = edits.stageTriggerUpdates.filterKeys { it.first == sIdx }
                    if (stageTriggerEdits.isNotEmpty()) {
                        val triggersArr = stageObj["exit_triggers"] as? JsonArray
                        if (triggersArr != null && triggersArr.isNotEmpty()) {
                            var trigChanged = false
                            val updatedTrigs = triggersArr.mapIndexed { tIdx, trigEl ->
                                val desiredRaw = stageTriggerEdits[sIdx to tIdx] ?: return@mapIndexed trigEl
                                val trigObj = trigEl as? JsonObject ?: return@mapIndexed trigEl
                                val valPrim = trigObj["value"] as? JsonPrimitive
                                if (valPrim != null && valPrim.isString && valPrim.content.startsWith("$")) {
                                    return@mapIndexed trigEl
                                }
                                val desired = round2(desiredRaw)
                                val prev = valPrim?.doubleOrNull
                                if (prev == null || abs(prev - desired) >= 0.01) {
                                    trigChanged = true
                                    val tType = trigObj["type"]?.jsonPrimitive?.content.orEmpty()
                                    changes += "$sLabel $tType ${formatCompactNumber(desired)}"
                                    JsonObject(trigObj.toMutableMap().apply {
                                        put("value", toNumericPrimitive(desired))
                                    })
                                } else {
                                    trigEl
                                }
                            }
                            if (trigChanged) {
                                stageMutable["exit_triggers"] = JsonArray(updatedTrigs)
                                thisStageChanged = true
                            }
                        }
                    }

                    val stageLimitEdits = edits.stageLimitUpdates.filterKeys { it.first == sIdx }
                    if (stageLimitEdits.isNotEmpty()) {
                        val limitsArr = stageObj["limits"] as? JsonArray
                        if (limitsArr != null && limitsArr.isNotEmpty()) {
                            var limChanged = false
                            val updatedLimits = limitsArr.mapIndexed { lIdx, limEl ->
                                val desiredRaw = stageLimitEdits[sIdx to lIdx] ?: return@mapIndexed limEl
                                val limObj = limEl as? JsonObject ?: return@mapIndexed limEl
                                val valPrim = limObj["value"] as? JsonPrimitive
                                if (valPrim != null && valPrim.isString && valPrim.content.startsWith("$")) {
                                    return@mapIndexed limEl
                                }
                                val desired = round2(desiredRaw)
                                val prev = valPrim?.doubleOrNull
                                if (prev == null || abs(prev - desired) >= 0.01) {
                                    limChanged = true
                                    val lType = limObj["type"]?.jsonPrimitive?.content.orEmpty()
                                    changes += "$sLabel $lType limit ${formatCompactNumber(desired)}"
                                    JsonObject(limObj.toMutableMap().apply {
                                        put("value", toNumericPrimitive(desired))
                                    })
                                } else {
                                    limEl
                                }
                            }
                            if (limChanged) {
                                stageMutable["limits"] = JsonArray(updatedLimits)
                                thisStageChanged = true
                            }
                        }
                    }

                    if (thisStageChanged) {
                        anyStageChanged = true
                        JsonObject(stageMutable)
                    } else {
                        stageEl
                    }
                }
                if (anyStageChanged) {
                    mutableRoot["stages"] = JsonArray(updatedStages)
                }
            }
        }

        if (changes.isNotEmpty()) {
            mutableRoot["last_changed"] = JsonPrimitive(System.currentTimeMillis() / 1000.0)
        }

        PatchedProfileResult(
            patchedJson = JsonObject(mutableRoot).toString(),
            appliedChanges = changes
        )
    }

    private fun isPreInfusionStage(stageObj: JsonObject): Boolean {
        val name = stageObj["name"]?.jsonPrimitive?.content.orEmpty().lowercase(Locale.US)
        val key = stageObj["key"]?.jsonPrimitive?.content.orEmpty().lowercase(Locale.US)
        return listOf("pre", "bloom", "fill", "soak", "wet").any { token ->
            name.contains(token) || key.contains(token)
        }
    }

    private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0
    private fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0

    private fun toNumericPrimitive(v: Double): JsonPrimitive =
        if (v % 1.0 == 0.0) JsonPrimitive(v.toLong()) else JsonPrimitive(v)

    private fun formatCompactNumber(v: Double): String =
        if (v % 1.0 == 0.0) String.format(Locale.US, "%.0f", v)
        else String.format(Locale.US, "%.1f", v)

    const val CADENCE_POUROVER_PROFILE_NAME = "Cadence Pour-Over"
    const val CADENCE_POUROVER_PROFILE_ID = "cadence-pour-over-trigger"

    fun isCadencePourOverProfile(profileName: String?): Boolean {
        val norm = profileName?.trim()?.lowercase(Locale.US).orEmpty()
        return norm == "cadence pour-over" || norm.contains("cadence pour")
    }

    /**
     * Builds a zero-heat, zero-flow Meticulous profile JSON used as a one-tap / long-press
     * dial trigger to start a Pour-Over session in Cadence on the phone.
     */
    fun buildCadencePourOverProfileJson(): String = """
        {
          "id": "$CADENCE_POUROVER_PROFILE_ID",
          "name": "$CADENCE_POUROVER_PROFILE_NAME",
          "author": "Cadence",
          "author_id": "cadence-brewlog",
          "temperature": 20.0,
          "final_weight": 200.0,
          "display": {
            "shortDescription": "Start pour-over in Cadence",
            "description": "Long-press dial to start Pour-Over brew in Cadence app",
            "accentColor": "#B36A3E"
          },
          "stages": [
            {
              "name": "Cadence Trigger",
              "key": "cadence_trigger",
              "type": "flow",
              "dynamics": {
                "points": [[0, 0]],
                "over": "time",
                "interpolation": "linear"
              },
              "exit_triggers": [
                {
                  "type": "time",
                  "value": 1,
                  "relative": true,
                  "comparison": ">="
                }
              ]
            }
          ]
        }
    """.trimIndent()
}

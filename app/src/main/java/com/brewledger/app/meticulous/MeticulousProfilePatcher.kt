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

    private fun isPreInfusionStage(stageObj: JsonObject): Boolean {
        val name = stageObj["name"]?.jsonPrimitive?.content.orEmpty().lowercase(Locale.US)
        val key = stageObj["key"]?.jsonPrimitive?.content.orEmpty().lowercase(Locale.US)
        return listOf("pre", "bloom", "fill", "soak", "wet").any { token ->
            name.contains(token) || key.contains(token)
        }
    }

    private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0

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

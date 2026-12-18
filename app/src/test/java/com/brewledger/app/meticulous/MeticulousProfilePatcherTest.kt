package com.brewledger.app.meticulous

import com.brewledger.app.data.ExtractionLevel
import com.brewledger.app.data.NextDialInTip
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeticulousProfilePatcherTest {

    private val sampleProfileJson = """
        {
          "id": "prof-123",
          "name": "Substance Bloom",
          "author": "Pierre",
          "author_id": "auth-1",
          "temperature": 91.0,
          "final_weight": 50.0,
          "display": { "accentColor": "#C47D3B" },
          "variables": [{ "name": "Peak", "key": "peak", "type": "pressure", "value": 8.0 }],
          "stages": [
            {
              "name": "Pre-infusion Bloom",
              "key": "bloom",
              "type": "flow",
              "dynamics": { "points": [[0, 3.0]], "over": "time", "interpolation": "linear" },
              "exit_triggers": [
                { "type": "time", "value": 16.0, "relative": true },
                { "type": "pressure", "value": 3.0, "comparison": "over" }
              ]
            },
            {
              "name": "Extract",
              "key": "extract",
              "type": "pressure",
              "exit_triggers": [
                { "type": "weight", "value": 50.0 }
              ]
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `patchProfileJson updates temp, final_weight, and bloom time while preserving schema fields`() {
        val result = MeticulousProfilePatcher.patchProfileJson(
            rawProfileJson = sampleProfileJson,
            temperatureC = 92.5,
            finalWeightG = 54.0,
            preInfusionSec = 18.0
        ).getOrThrow()

        val root = Json.parseToJsonElement(result.patchedJson).jsonObject
        assertEquals(92.5, root["temperature"]!!.jsonPrimitive.double, 0.01)
        assertEquals(54.0, root["final_weight"]!!.jsonPrimitive.double, 0.01)
        // Preserves unknown fields like variables & display
        assertEquals("#C47D3B", root["display"]!!.jsonObject["accentColor"]!!.jsonPrimitive.content)
        assertEquals(1, root["variables"]!!.jsonArray.size)

        val bloomTriggers = root["stages"]!!.jsonArray[0].jsonObject["exit_triggers"]!!.jsonArray
        assertEquals(18.0, bloomTriggers[0].jsonObject["value"]!!.jsonPrimitive.double, 0.01)
        assertEquals(3.0, bloomTriggers[1].jsonObject["value"]!!.jsonPrimitive.double, 0.01)

        assertEquals(3, result.appliedChanges.size)
    }

    @Test
    fun `hasMachineAdjustableParams detects machine-controllable dial-in tips`() {
        val grindOnly = NextDialInTip(
            beanId = 1L,
            brewMode = "ESPRESSO",
            diagnosisKey = "bitter_slow",
            summaryText = "Grind 5.5 (+0.5)",
            suggestedGrind = "5.5"
        )
        assertFalse(MeticulousProfilePatcher.hasMachineAdjustableParams(grindOnly))

        val withTemp = grindOnly.copy(suggestedTempC = 90.0)
        assertTrue(MeticulousProfilePatcher.hasMachineAdjustableParams(withTemp))
    }

    @Test
    fun `computeMeticulousRating maps dialed-in, favorite, sensory avg, and extraction level`() {
        assertEquals(
            "like",
            MeticulousShotMapper.computeMeticulousRating(
                isDialedIn = true,
                isFavorite = false,
                extractionLevel = ExtractionLevel.UNDER,
                avgSensoryScore = 2.0
            )
        )
        assertEquals(
            "like",
            MeticulousShotMapper.computeMeticulousRating(
                isDialedIn = false,
                isFavorite = false,
                extractionLevel = ExtractionLevel.BALANCED,
                avgSensoryScore = 4.25
            )
        )
        assertEquals(
            "dislike",
            MeticulousShotMapper.computeMeticulousRating(
                isDialedIn = false,
                isFavorite = false,
                extractionLevel = ExtractionLevel.BALANCED,
                avgSensoryScore = 2.0
            )
        )
        assertNull(
            MeticulousShotMapper.computeMeticulousRating(
                isDialedIn = false,
                isFavorite = false,
                extractionLevel = ExtractionLevel.BALANCED,
                avgSensoryScore = 3.25
            )
        )
        assertEquals(
            "dislike",
            MeticulousShotMapper.computeMeticulousRating(
                isDialedIn = false,
                isFavorite = false,
                extractionLevel = ExtractionLevel.OVER,
                avgSensoryScore = null
            )
        )
    }

    @Test
    fun `buildCadencePourOverProfileJson produces zero-flow trigger profile and matches name`() {
        val raw = MeticulousProfilePatcher.buildCadencePourOverProfileJson()
        val root = Json.parseToJsonElement(raw).jsonObject
        assertEquals(MeticulousProfilePatcher.CADENCE_POUROVER_PROFILE_NAME, root["name"]!!.jsonPrimitive.content)
        assertEquals(20.0, root["temperature"]!!.jsonPrimitive.double, 0.01)
        val stage = root["stages"]!!.jsonArray.first().jsonObject
        assertEquals("flow", stage["type"]!!.jsonPrimitive.content)
        assertTrue(MeticulousProfilePatcher.isCadencePourOverProfile("Cadence Pour-Over"))
        assertTrue(MeticulousProfilePatcher.isCadencePourOverProfile("cadence pour"))
        assertFalse(MeticulousProfilePatcher.isCadencePourOverProfile("Rao Bloom"))
    }

    @Test
    fun `extractEditableProfile and applyEdits update rich fields while preserving image and unknown fields`() {
        val largeDataUri = "data:image/png;base64," + "A".repeat(400)
        val richJson = """
            {
              "id": "soup-1",
              "name": "Soup v1.2",
              "author": "Community",
              "temperature": 91.5,
              "final_weight": 42.0,
              "display": {
                "shortDescription": "Turbo profile",
                "accentColor": "#2A9D8F",
                "image": "$largeDataUri"
              },
              "variables": [
                { "name": "Peak Flow", "key": "peak_flow", "type": "flow", "value": 4.0 }
              ],
              "stages": [
                {
                  "name": "Pre-fill",
                  "key": "prefill",
                  "type": "flow",
                  "temperature_delta": -1.5,
                  "dynamics": { "points": [[0, 3.0], [10, 4.5]], "over": "time" },
                  "exit_triggers": [{ "type": "time", "value": 10.0 }],
                  "limits": [{ "type": "pressure", "value": 2.5 }]
                }
              ],
              "custom_schema_flag": true
            }
        """.trimIndent()

        val editable = MeticulousProfilePatcher.extractEditableProfile(richJson).getOrThrow()
        assertEquals("Soup v1.2", editable.name)
        assertEquals(91.5, editable.temperatureC, 0.01)
        assertEquals(42.0, editable.finalWeightG, 0.01)
        assertEquals(1, editable.variables.size)
        assertEquals(1, editable.stages.size)
        assertEquals(-1.5, editable.stages[0].temperatureDelta!!, 0.01)
        assertEquals(3.0, editable.stages[0].startTarget!!, 0.01)
        assertEquals(4.5, editable.stages[0].endTarget!!, 0.01)
        assertEquals(2.5, editable.stages[0].limits[0].value!!, 0.01)

        val edits = MeticulousProfilePatcher.MeticulousProfileEdits(
            name = "Soup v1.3",
            shortDescription = "Light roast dial",
            temperatureC = 93.0,
            finalWeightG = 50.0,
            variableValues = mapOf("peak_flow" to 4.8),
            stageTargetUpdates = mapOf(0 to (3.5 to 5.0)),
            stageTempDeltaUpdates = mapOf(0 to 0.5),
            stageTriggerUpdates = mapOf((0 to 0) to 12.0),
            stageLimitUpdates = mapOf((0 to 0) to 3.0)
        )
        val patched = MeticulousProfilePatcher.applyEdits(richJson, edits).getOrThrow().patchedJson
        val root = Json.parseToJsonElement(patched).jsonObject

        assertEquals("Soup v1.3", root["name"]!!.jsonPrimitive.content)
        assertEquals(93.0, root["temperature"]!!.jsonPrimitive.double, 0.01)
        assertEquals(50.0, root["final_weight"]!!.jsonPrimitive.double, 0.01)
        assertEquals("true", root["custom_schema_flag"]!!.jsonPrimitive.content)
        assertEquals(largeDataUri, root["display"]!!.jsonObject["image"]!!.jsonPrimitive.content)
        assertEquals("Light roast dial", root["display"]!!.jsonObject["shortDescription"]!!.jsonPrimitive.content)
        assertEquals("#2A9D8F", root["display"]!!.jsonObject["accentColor"]!!.jsonPrimitive.content)
        assertEquals(4.8, root["variables"]!!.jsonArray[0].jsonObject["value"]!!.jsonPrimitive.double, 0.01)

        val stage0 = root["stages"]!!.jsonArray[0].jsonObject
        assertEquals(0.5, stage0["temperature_delta"]!!.jsonPrimitive.double, 0.01)
        assertEquals(3.5, stage0["dynamics"]!!.jsonObject["points"]!!.jsonArray[0].jsonArray[1].jsonPrimitive.double, 0.01)
        assertEquals(5.0, stage0["dynamics"]!!.jsonObject["points"]!!.jsonArray[1].jsonArray[1].jsonPrimitive.double, 0.01)
        assertEquals(12.0, stage0["exit_triggers"]!!.jsonArray[0].jsonObject["value"]!!.jsonPrimitive.double, 0.01)
        assertEquals(3.0, stage0["limits"]!!.jsonArray[0].jsonObject["value"]!!.jsonPrimitive.double, 0.01)

        val stripped = MeticulousProfilePatcher.stripLargeBase64Image(patched)
        val strippedDisplay = Json.parseToJsonElement(stripped).jsonObject["display"]!!.jsonObject
        assertNull(strippedDisplay["image"])
        assertEquals("#2A9D8F", strippedDisplay["accentColor"]!!.jsonPrimitive.content)
    }

    @Test
    fun `parseProfileJson assigns UUID if missing, rejects shot logs, and extracts summary`() {
        val noIdProfile = """
            {
              "name": "No ID Profile",
              "author": "Tester",
              "temperature": 92.0,
              "final_weight": 40.0,
              "stages": [{ "name": "Pull", "key": "pull", "type": "pressure" }]
            }
        """.trimIndent()
        val (decoded, entity) = MeticulousShotMapper.parseProfileJson(noIdProfile, defaultDoseGrams = 20.0).getOrThrow()
        assertEquals("No ID Profile", decoded.name)
        assertTrue(!entity.meticulousProfileId.isNullOrBlank())
        assertEquals(2.0, entity.defaultRatio, 0.01)

        val summary = MeticulousShotMapper.extractProfileSummary(entity.meticulousProfileJson)!!
        assertEquals(92.0, summary.temperatureC!!, 0.01)
        assertEquals(40.0, summary.finalWeightG!!, 0.01)
        assertEquals(1, summary.stageCount)

        val shotLogJson = """{ "id": "shot-1", "time": 1700000, "data": [{}] }"""
        assertTrue(MeticulousShotMapper.parseProfileJson(shotLogJson).isFailure)
    }
}

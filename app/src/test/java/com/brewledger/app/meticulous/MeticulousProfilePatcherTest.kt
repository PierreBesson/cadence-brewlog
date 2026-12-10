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
}

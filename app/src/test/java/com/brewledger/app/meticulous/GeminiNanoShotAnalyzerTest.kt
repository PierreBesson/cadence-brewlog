package com.brewledger.app.meticulous

import com.brewledger.app.data.BrewMode
import com.brewledger.app.data.NextDialInTip
import com.brewledger.app.data.ShotTelemetryEntity
import com.brewledger.app.ui.i18n.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiNanoShotAnalyzerTest {

    @Test
    fun parseResponseHandlesMarkdownFencedJson() {
        val raw = """
            ```json
            {
              "verdict": "TOO_FINE",
              "summary": "Pressure held at 9 bar with flow stuck below 0.7 mL/s for 25s.",
              "recommendation": "Coarsen grind by 0.5 step to open up flow.",
              "grindDeltaSteps": 0.5
            }
            ```
        """.trimIndent()

        val parsed = ShotCurveAnalysisParser.parseResponse(raw)
        assertNotNull(parsed)
        assertEquals(GrindVerdict.TOO_FINE, parsed!!.verdict)
        assertTrue(parsed.summary.contains("9 bar"))
        assertEquals(0.5, parsed.grindDeltaSteps!!, 0.01)
    }

    @Test
    fun parseResponseReturnsNullOnInvalidPayload() {
        assertNull(ShotCurveAnalysisParser.parseResponse("not json"))
        assertNull(ShotCurveAnalysisParser.parseResponse("""{"verdict":"UNKNOWN","summary":""}"""))
    }

    @Test
    fun buildPromptIncludesProfileAndCurvePoints() {
        val telemetry = ShotTelemetryEntity(
            brewEntryId = 0L,
            profileName = "Turbo 6-Bar",
            samplesJson = """[{"t":0.0,"p":0.5,"f":2.0,"w":0.0},{"t":8.0,"p":6.0,"f":3.2,"w":14.0},{"t":18.0,"p":5.8,"f":3.5,"w":45.0}]""",
            peakPressureBar = 6.0,
            peakFlowMlPerSec = 3.5
        )
        val prompt = ShotCurveAnalysisParser.buildPrompt(
            telemetry = telemetry,
            brewMode = BrewMode.ESPRESSO,
            doseGrams = 18.0,
            yieldGrams = 45.0,
            timeSeconds = 18.0,
            temperatureC = 92.0,
            grindSize = "17.5",
            roastLevel = "Light",
            language = AppLanguage.ENGLISH
        )
        assertTrue(prompt.contains("Turbo 6-Bar"))
        assertTrue(prompt.contains("18.0g"))
        assertTrue(prompt.contains("6.0bar"))
    }

    @Test
    fun detectsLowResistanceAndEndOfShotChannelingOnHighFlowShot() {
        // Mirrors real Substance shot: 14s zero-pressure bloom, 8.5 bar ramp with 7.2 mL/s peak,
        // brief dip to 6.0 mL/s, then sharp second channeling spike to 8.1 mL/s at end of shot
        val samples = listOf(
            ShotTelemetryPoint(t = 0.0, p = 0.0, f = 0.0, w = 0.0),
            ShotTelemetryPoint(t = 6.0, p = 0.0, f = 1.4, w = 2.0),
            ShotTelemetryPoint(t = 12.0, p = 0.0, f = 1.5, w = 7.0),
            ShotTelemetryPoint(t = 14.5, p = 0.5, f = 1.6, w = 10.0),
            ShotTelemetryPoint(t = 17.0, p = 8.0, f = 5.5, w = 18.0),
            ShotTelemetryPoint(t = 19.5, p = 8.3, f = 7.2, w = 28.0),
            ShotTelemetryPoint(t = 21.5, p = 8.4, f = 6.0, w = 36.0),
            ShotTelemetryPoint(t = 23.5, p = 8.5, f = 8.1, w = 46.0),
            ShotTelemetryPoint(t = 25.0, p = 2.0, f = 4.0, w = 49.1)
        )
        val diag = ShotCurveAnalysisParser.extractEspressoDiagnostics(samples, "Substance shot")
        assertNotNull(diag)
        assertTrue(diag!!.isLowResistanceTooCoarse)
        assertTrue(diag.hasEndOfShotChanneling)
        assertEquals(GrindVerdict.TOO_COARSE, diag.suggestedVerdict)

        // Guardrail must override a hallucinated ON_TARGET verdict from Gemini Nano
        val badModelOutput = """{"verdict":"ON_TARGET","summary":"Bien équilibré.","recommendation":"Gardez cette mouture.","grindDeltaSteps":0.0}"""
        val guarded = ShotCurveAnalysisParser.parseResponse(badModelOutput, diag, AppLanguage.FRENCH)
        assertNotNull(guarded)
        assertEquals(GrindVerdict.TOO_COARSE, guarded!!.verdict)
        assertTrue(guarded.summary.lowercase().contains("channeling"))
        assertTrue(guarded.grindDeltaSteps!! < 0.0)
    }

    @Test
    fun adjustNextDialInTipAppliesAiGrindDeltaAndRecommendation() {
        val base = NextDialInTip(
            beanId = 7L,
            brewMode = BrewMode.ESPRESSO.name,
            diagnosisKey = "OVER",
            summaryText = "Grind coarser",
            suggestedGrind = "17.2"
        )
        val analysis = ShotCurveAnalysis(
            verdict = GrindVerdict.TOO_FINE,
            summary = "Choked extraction at 9 bar.",
            recommendation = "Coarsen grind by 0.5.",
            grindDeltaSteps = 0.5
        )
        val adjusted = ShotCurveAnalysisParser.adjustNextDialInTip(
            baseTip = base,
            analysis = analysis,
            beanId = 7L,
            mode = BrewMode.ESPRESSO,
            currentGrindSize = "17.0"
        )
        assertNotNull(adjusted)
        assertEquals("17.5", adjusted!!.suggestedGrind)
        assertTrue(adjusted.summaryText.startsWith("Coarsen grind by 0.5."))
    }

    @Test
    fun espressoProfileJsonIsNotMisclassifiedAsFilter() {
        val espressoTelemetry = ShotTelemetryEntity(
            brewEntryId = 1L,
            profileName = "Substance shot",
            profileAuthor = "meticulous",
            profileJson = """{"id":"sub-1","name":"Substance shot","stages":[{"name":"Preinfusion"},{"name":"Extract"}]}""",
            samplesJson = """[{"t":0.0,"p":0.0,"f":0.0,"w":0.0},{"t":10.0,"p":0.0,"f":1.2,"w":4.0},{"t":15.0,"p":9.0,"f":7.4,"w":25.0},{"t":25.0,"p":9.0,"f":3.5,"w":49.3}]""",
            peakPressureBar = 9.0,
            peakFlowMlPerSec = 7.4
        )
        assertEquals(false, MeticulousShotMapper.isFilterTelemetry(espressoTelemetry))
        val prompt = ShotCurveAnalysisParser.buildPrompt(
            telemetry = espressoTelemetry,
            brewMode = BrewMode.ESPRESSO,
            doseGrams = 20.0,
            yieldGrams = 49.3,
            timeSeconds = 35.3,
            temperatureC = 91.0,
            grindSize = "17.0",
            roastLevel = "Light",
            language = AppLanguage.FRENCH
        )
        assertTrue(prompt.contains("Mode: Espresso"))
        assertTrue(prompt.contains("Verified phase & physics diagnostics:"))
        assertTrue(prompt.contains("ANOMALY:"))
    }

    private fun filterSamples(): String {
        // bloom 50g by 0:10, wait, pour to 120g, pour to 200g with steady kettle flow
        val pts = StringBuilder("[")
        var t = 0.0
        var w = 0.0
        fun add() { pts.append("""{"t":$t,"p":0.0,"f":0.0,"w":$w},""") }
        while (t < 10.0) { add(); t += 1.0; w += 5.0 }
        while (t < 40.0) { add(); t += 1.0 }
        while (t < 60.0) { add(); t += 1.0; w += 4.0 }
        while (t < 90.0) { add(); t += 1.0 }
        pts.setLength(pts.length - 1)
        pts.append("]")
        return pts.toString()
    }

    @Test
    fun filterPromptDescribesKettlePouringNotEspressoPhysics() {
        val telemetry = ShotTelemetryEntity(
            brewEntryId = 0L,
            profileName = "Pour-Over",
            samplesJson = filterSamples(),
            peakPressureBar = 0.0,
            peakFlowMlPerSec = 0.0
        )
        val prompt = ShotCurveAnalysisParser.buildPrompt(
            telemetry = telemetry,
            brewMode = BrewMode.FILTER,
            doseGrams = 12.0,
            yieldGrams = 200.0,
            timeSeconds = 90.0,
            temperatureC = 92.0,
            grindSize = "19",
            roastLevel = null,
            language = AppLanguage.ENGLISH
        )
        assertTrue(prompt.contains("kettle", ignoreCase = true))
    }

    @Test
    fun filterParseOverridesEspressoVocabulary() {
        val raw = """{"verdict":"ON_TARGET","summary":"Slight channeling at 9 bar through the puck.","recommendation":"Grind coarser to avoid channeling."}"""
        val parsed = ShotCurveAnalysisParser.parseResponse(raw, isFilter = true)
        if (parsed != null) {
            val text = (parsed.summary + " " + parsed.recommendation).lowercase()
            assertTrue(!text.contains("channel"))
            assertTrue(!text.contains("puck"))
            assertTrue(!text.contains(" bar"))
        }
    }
}

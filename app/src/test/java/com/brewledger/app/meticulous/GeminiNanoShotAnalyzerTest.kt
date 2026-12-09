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
}

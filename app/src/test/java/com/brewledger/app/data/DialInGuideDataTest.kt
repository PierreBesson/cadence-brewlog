package com.brewledger.app.data

import com.brewledger.app.ui.i18n.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DialInGuideDataTest {

    @Test
    fun averageSensoryScore_ignoresUnscoredZeroDimensions() {
        assertNull(DialInGuideData.averageSensoryScore(0, 0, 0, 0))
        assertEquals(4.5, DialInGuideData.averageSensoryScore(4, 5, 0, 0)!!, 0.001)
        assertEquals(4.25, DialInGuideData.averageSensoryScore(4, 5, 4, 4)!!, 0.001)
    }

    @Test
    fun computeNextDialInTip_filterSourFast_suggestsFinerGrindAndHigherTemp() {
        val tip = DialInGuideData.computeNextDialInTip(
            beanId = 42L,
            mode = BrewMode.FILTER,
            diagnosis = TasteDiagnosis.SOUR_FAST,
            grindSize = "19.0",
            temperatureCelsius = 91.0,
            doseGrams = 12.0,
            yieldGrams = 200.0,
            preInfusionSeconds = 0.0,
            lang = AppLanguage.ENGLISH
        )
        assertNotNull(tip)
        assertEquals("18.5", tip!!.suggestedGrind)
        assertEquals(92.0, tip.suggestedTempC!!, 0.001)
        assertTrue(tip.summaryText.contains("18.5"))
    }

    @Test
    fun computeNextDialInTip_espressoSourFast_suggestsLongerBloom() {
        val tip = DialInGuideData.computeNextDialInTip(
            beanId = 7L,
            mode = BrewMode.ESPRESSO,
            diagnosis = TasteDiagnosis.SOUR_FAST,
            grindSize = "4.0",
            temperatureCelsius = 91.0,
            doseGrams = 20.0,
            yieldGrams = 48.0,
            preInfusionSeconds = 18.0,
            lang = AppLanguage.CHINESE
        )
        assertNotNull(tip)
        assertEquals(20.0, tip!!.suggestedBloomSec!!, 0.001)
        assertTrue(tip.summaryText.contains("预浸泡"))
    }

    @Test
    fun computeNextDialInTip_balanced_returnsNull() {
        val tip = DialInGuideData.computeNextDialInTip(
            beanId = 7L,
            mode = BrewMode.FILTER,
            diagnosis = TasteDiagnosis.BALANCED,
            grindSize = "19.0",
            temperatureCelsius = 91.0,
            doseGrams = 12.0,
            yieldGrams = 200.0,
            preInfusionSeconds = 0.0,
            lang = AppLanguage.FRENCH
        )
        assertNull(tip)
    }

    @Test
    fun computeNextDialInTip_includesClearFinerAndCoarserPrefixes() {
        val frFiner = DialInGuideData.computeNextDialInTip(
            beanId = 1L,
            mode = BrewMode.ESPRESSO,
            diagnosis = TasteDiagnosis.SOUR_FAST,
            grindSize = "4.5",
            temperatureCelsius = 92.0,
            doseGrams = 18.0,
            yieldGrams = 36.0,
            preInfusionSeconds = 20.0,
            lang = AppLanguage.FRENCH
        )!!
        assertTrue(frFiner.summaryText.contains("Plus fin"))

        val frCoarser = DialInGuideData.computeNextDialInTip(
            beanId = 1L,
            mode = BrewMode.ESPRESSO,
            diagnosis = TasteDiagnosis.BITTER_SLOW,
            grindSize = "4.5",
            temperatureCelsius = 92.0,
            doseGrams = 18.0,
            yieldGrams = 36.0,
            preInfusionSeconds = 10.0,
            lang = AppLanguage.FRENCH
        )!!
        assertTrue(frCoarser.summaryText.contains("Plus grossier"))

        val enFiner = DialInGuideData.computeNextDialInTip(
            beanId = 1L,
            mode = BrewMode.FILTER,
            diagnosis = TasteDiagnosis.SOUR_FAST,
            grindSize = "19.0",
            temperatureCelsius = 92.0,
            doseGrams = 12.0,
            yieldGrams = 200.0,
            preInfusionSeconds = 0.0,
            lang = AppLanguage.ENGLISH
        )!!
        assertTrue(enFiner.summaryText.contains("Grind finer"))

        val enCoarser = DialInGuideData.computeNextDialInTip(
            beanId = 1L,
            mode = BrewMode.FILTER,
            diagnosis = TasteDiagnosis.BITTER_SLOW,
            grindSize = "19.0",
            temperatureCelsius = 92.0,
            doseGrams = 12.0,
            yieldGrams = 200.0,
            preInfusionSeconds = 0.0,
            lang = AppLanguage.ENGLISH
        )!!
        assertTrue(enCoarser.summaryText.contains("Grind coarser"))
    }

    @Test
    fun resolveTipDiagnosisTitle_handlesTasteDiagnosisAndAiVerdictKeys() {
        val sourTitle = DialInGuideData.resolveTipDiagnosisTitle(TasteDiagnosis.SOUR_FAST.key, AppLanguage.ENGLISH)
        assertTrue(sourTitle.isNotBlank())

        val aiTooFineFr = DialInGuideData.resolveTipDiagnosisTitle("AI_TOO_FINE", AppLanguage.FRENCH)
        val aiTooCoarseFr = DialInGuideData.resolveTipDiagnosisTitle("AI_TOO_COARSE", AppLanguage.FRENCH)
        assertEquals("Trop fin", aiTooFineFr)
        assertEquals("Trop grossier", aiTooCoarseFr)
    }
}

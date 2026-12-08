package com.brewledger.app.meticulous

import com.brewledger.app.data.BrewMath
import com.brewledger.app.data.PourStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FilterScaleRecorderTest {

    @Test
    fun doseWeightGuard_acceptsRealisticBeanDosesAndRejectsWaterOrZero() {
        assertFalse(FilterScaleRecorder.isValidDoseWeight(0.0))
        assertFalse(FilterScaleRecorder.isValidDoseWeight(0.3))
        assertTrue(FilterScaleRecorder.isValidDoseWeight(12.0))
        assertTrue(FilterScaleRecorder.isValidDoseWeight(18.5))
        assertTrue(FilterScaleRecorder.isValidDoseWeight(50.0))
        assertFalse(FilterScaleRecorder.isValidDoseWeight(180.0))
    }

    @Test
    fun autoStart_triggersAboveThreshold() {
        val recorder = FilterScaleRecorder()
        assertFalse(recorder.shouldAutoStart(0.4))
        assertFalse(recorder.shouldAutoStart(1.4))
        assertTrue(recorder.shouldAutoStart(1.5))
        assertTrue(recorder.shouldAutoStart(3.2))
    }

    @Test
    fun antiSwirlRemoval_ignoresBriefSwirlLiftAndTriggersOnSustainedRemoval() {
        val recorder = FilterScaleRecorder()
        val schedule = BrewMath.buildJoachimPourSchedule(200.0, 5)

        // Simulate pouring up to 198g by 120s
        for (sec in 0..120 step 5) {
            val w = (sec / 120.0) * 198.0
            val res = recorder.onScaleReading(
                elapsedSec = sec.toDouble(),
                weightGrams = w,
                gravimetricFlowGps = 4.0,
                targetWaterGrams = 200.0,
                schedule = schedule
            )
            assertNull("Should not auto-stop while pouring at ${sec}s", res)
        }

        // Brief 0.8s swirl lift (weight drops to 0g then returns to 198g) -> must NOT stop!
        assertNull(recorder.onScaleReading(121.0, 0.0, 0.0, 200.0, schedule))
        assertNull(recorder.onScaleReading(121.8, 0.0, 0.0, 200.0, schedule))
        assertNull(recorder.onScaleReading(122.2, 198.0, 0.0, 200.0, schedule))

        // Now sustained removal of server for >= 1.5s -> MUST auto-stop with stabilized ~198g!
        assertNull(recorder.onScaleReading(130.0, 0.0, 0.0, 200.0, schedule))
        assertNull(recorder.onScaleReading(131.0, 0.0, 0.0, 200.0, schedule))
        val stopped = recorder.onScaleReading(131.6, 0.0, 0.0, 200.0, schedule)
        assertNotNull("Expected auto-stop after >= 1.5s sustained removal", stopped)
        assertEquals(198.0, stopped!!.finalWaterGrams, 0.5)
        assertTrue(MeticulousShotMapper.isFilterTelemetry(stopped.telemetry))
        val meta = MeticulousShotMapper.decodeFilterTelemetryMeta(stopped.telemetry.profileJson)
        assertNotNull(meta)
        assertTrue(meta!!.pourMarkers.isNotEmpty())
    }

    @Test
    fun smoothFlow_reducesSpikeNoiseInPourOverCurve() {
        val noisy = listOf(
            ShotTelemetryPoint(0.0, 0.0, 0.0, 0.0),
            ShotTelemetryPoint(1.0, 0.0, 12.0, 10.0),
            ShotTelemetryPoint(2.0, 0.0, 2.0, 12.0),
            ShotTelemetryPoint(3.0, 0.0, 10.0, 22.0),
            ShotTelemetryPoint(4.0, 0.0, 2.0, 24.0)
        )
        val smoothed = MeticulousShotMapper.smoothFlow(noisy, windowSize = 5)
        assertEquals(5, smoothed.size)
        assertTrue("Smoothed peak should be damped below raw 12.0 spike", smoothed.maxOf { it.f } < 10.0)
    }

    @Test
    fun mapPourOverEntry_mapsDialSessionToFilterTelemetry() {
        val entry = MeticulousPourOverEntry(
            id = "po-99",
            time = 1735689600.0,
            recipe = MeticulousPourOverRecipe(
                profileName = "Substance 5-Pour",
                doseG = 12.0,
                temperatureC = 91.0,
                targetWaterG = 200.0
            ),
            measurements = MeticulousPourOverMeasurements(
                doseG = 12.1,
                waterTemperatureC = 91.0,
                waterPouredG = 201.4
            ),
            pours = listOf(
                MeticulousPourOverPour(number = 1, startTimeMs = 0.0, endTimeMs = 15000.0, endWeightG = 30.0),
                MeticulousPourOverPour(number = 2, startTimeMs = 30000.0, endTimeMs = 45000.0, endWeightG = 70.0)
            ),
            samples = listOf(
                MeticulousPourOverSample(t = 0.0, w = 0.0, f = 0.0, p = 1),
                MeticulousPourOverSample(t = 15000.0, w = 30.0, f = 3.5, p = 1),
                MeticulousPourOverSample(t = 45000.0, w = 70.0, f = 4.2, p = 2),
                MeticulousPourOverSample(t = 185000.0, w = 201.4, f = 0.0, p = 2)
            )
        )
        val parsed = MeticulousShotMapper.mapPourOverEntry(entry)
        assertEquals("pourover:po-99", parsed.shotId)
        assertEquals("Substance 5-Pour", parsed.profileName)
        assertEquals(12.1, parsed.doseGrams!!, 0.05)
        assertEquals(201.4, parsed.waterGrams, 0.05)
        assertEquals(185.0, parsed.timeSeconds, 0.1)
        assertEquals(2, parsed.pourCount)
        assertTrue(MeticulousShotMapper.isFilterTelemetry(parsed.telemetry))
    }

    @Test
    fun drawdownCompletionAutoStopsAfterSustainedZeroFlowNearTarget() {
        val recorder = FilterScaleRecorder()
        val schedule = BrewMath.buildJoachimPourSchedule(250.0, 3)
        // Pour up to 249.5g by 110s with active flow
        assertNull(recorder.onScaleReading(10.0, 50.0, 5.0, 250.0, schedule))
        assertNull(recorder.onScaleReading(55.0, 150.0, 5.5, 250.0, schedule))
        assertNull(recorder.onScaleReading(110.0, 249.5, 3.0, 250.0, schedule))

        // Settled flow (< 0.2 g/s) for 3.5s should NOT stop yet
        assertNull(recorder.onScaleReading(140.0, 249.8, 0.1, 250.0, schedule))
        assertNull(recorder.onScaleReading(142.0, 249.8, 0.05, 250.0, schedule))
        assertNull(recorder.onScaleReading(143.5, 249.8, 0.02, 250.0, schedule))

        // At 144.2s (>= 4.0s settled), drawdown auto-stop should fire
        val result = recorder.onScaleReading(144.2, 249.8, 0.01, 250.0, schedule)
        assertNotNull(result)
        assertEquals(FilterScaleRecorder.AutoStopReason.DRAWDOWN_COMPLETE, result!!.reason)
        assertEquals(249.8, result.finalWaterGrams, 0.1)
        assertEquals(144.2, result.finalTimeSeconds, 0.1)
    }
}

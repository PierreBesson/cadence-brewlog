package com.brewledger.app.meticulous

import com.brewledger.app.data.PourStep
import com.brewledger.app.data.ShotTelemetryEntity
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure, unit-testable state machine for Filter (pour-over) live scale recording on the Meticulous.
 *
 * Handles:
 * - Optional auto-start when weight rises above [AUTO_START_THRESHOLD_G] (1.5g).
 * - Live capture of `(t, weight, flow, pourStep)` with fallback `Δw/Δt` flow calculation.
 * - Anti-swirl auto-stop when the dripper/server is removed: requires a sustained weight drop
 *   of `> 15g` for at least `1.5s` consecutively after `>= 30s` and `>= 50%` of target water
 *   (or `>= 25g`), freezing the stabilized weight from just before the lift so a quick Rao spin
 *   never falsely stops the brew and lifting the server never records `0g`.
 */
class FilterScaleRecorder {
    enum class AutoStopReason {
        SERVER_REMOVED,
        DRAWDOWN_COMPLETE
    }

    data class AutoStopResult(
        val finalWaterGrams: Double,
        val finalTimeSeconds: Double,
        val telemetry: ShotTelemetryEntity,
        val reason: AutoStopReason = AutoStopReason.SERVER_REMOVED
    )

    private val rawSamples = mutableListOf<ShotTelemetryPoint>()
    private var lastSampleTimeSec: Double = -1.0
    private var lastSampleWeightG: Double = 0.0

    // Stabilized peak tracking for anti-swirl removal detection
    private var peakWeightG: Double = 0.0
    private var preDropWeightG: Double = 0.0
    private var preDropTimeSec: Double = 0.0
    private var dropStartedAtSec: Double? = null

    // Drawdown completion tracking (weight near target yield & flow < 0.2 g/s for 4s)
    private var drawdownSettledStartSec: Double? = null

    fun reset() {
        rawSamples.clear()
        lastSampleTimeSec = -1.0
        lastSampleWeightG = 0.0
        peakWeightG = 0.0
        preDropWeightG = 0.0
        preDropTimeSec = 0.0
        dropStartedAtSec = null
        drawdownSettledStartSec = null
    }

    fun sampleCount(): Int = rawSamples.size

    fun shouldAutoStart(weightGrams: Double): Boolean = weightGrams >= AUTO_START_THRESHOLD_G

    /**
     * Feeds a live scale reading while the Filter timer is running.
     * Returns an [AutoStopResult] if a sustained server/dripper removal was detected, or `null` otherwise.
     */
    fun onScaleReading(
        elapsedSec: Double,
        weightGrams: Double,
        gravimetricFlowGps: Double,
        targetWaterGrams: Double,
        schedule: List<PourStep>,
        profileName: String = "Pour-Over"
    ): AutoStopResult? {
        val safeWeight = weightGrams.coerceAtLeast(0.0)
        val safeElapsed = elapsedSec.coerceAtLeast(0.0)

        // Check for sustained server/dripper removal (anti-swirl)
        val minWaterForAutoStop = max(MIN_WATER_FOR_AUTO_STOP_G, targetWaterGrams * 0.5)
        val eligibleForAutoStop = safeElapsed >= MIN_ELAPSED_FOR_AUTO_STOP_SEC && peakWeightG >= minWaterForAutoStop
        val isDropped = eligibleForAutoStop && (peakWeightG - safeWeight) >= REMOVAL_DROP_THRESHOLD_G

        if (isDropped) {
            val dropStart = dropStartedAtSec
            if (dropStart == null) {
                dropStartedAtSec = safeElapsed
            } else if (safeElapsed - dropStart >= REMOVAL_SUSTAIN_SEC) {
                val finalWater = round1(preDropWeightG.coerceAtLeast(peakWeightG))
                val finalTime = round1(preDropTimeSec.takeIf { it > 0.0 } ?: dropStart)
                val trimmed = rawSamples.filter { it.t <= finalTime + 0.1 }
                val telemetry = MeticulousShotMapper.buildFilterTelemetry(
                    rawPoints = trimmed,
                    pourSteps = schedule,
                    profileName = profileName,
                    targetWaterGrams = targetWaterGrams
                )
                return AutoStopResult(
                    finalWaterGrams = finalWater,
                    finalTimeSeconds = finalTime,
                    telemetry = telemetry
                )
            }
            // Don't pollute the curve with post-lift 0g points while confirming removal
            return null
        } else {
            dropStartedAtSec = null
            if (safeWeight >= peakWeightG - 2.0) {
                if (safeWeight > peakWeightG) peakWeightG = safeWeight
                preDropWeightG = safeWeight
                preDropTimeSec = safeElapsed
            }
        }

        // Throttle sample recording to ~5 Hz (every 0.2s)
        if (lastSampleTimeSec >= 0.0 && (safeElapsed - lastSampleTimeSec) < SAMPLE_INTERVAL_SEC) {
            return null
        }

        val computedFlow = if (gravimetricFlowGps > 0.05) {
            gravimetricFlowGps
        } else if (lastSampleTimeSec >= 0.0 && safeElapsed > lastSampleTimeSec) {
            ((safeWeight - lastSampleWeightG) / (safeElapsed - lastSampleTimeSec)).coerceAtLeast(0.0)
        } else {
            0.0
        }

        val activeStepNum = schedule.indexOfLast { safeElapsed >= it.startSeconds }
            .takeIf { it >= 0 }
            ?.let { "P${schedule[it].number}" }

        rawSamples.add(
            ShotTelemetryPoint(
                t = round2(safeElapsed),
                p = 0.0,
                f = round2(computedFlow),
                w = round2(safeWeight),
                temp = null,
                s = activeStepNum
            )
        )
        lastSampleTimeSec = safeElapsed
        lastSampleWeightG = safeWeight

        // Check for drawdown completion: total water within tolerance of target & flow settled < 0.2 g/s for 4s
        val nearTargetWater = targetWaterGrams >= MIN_TARGET_FOR_DRAWDOWN_G &&
            safeWeight >= (targetWaterGrams - DRAWDOWN_WEIGHT_TOLERANCE_G)
        if (safeElapsed >= MIN_ELAPSED_FOR_DRAWDOWN_SEC && nearTargetWater && computedFlow < DRAWDOWN_MAX_FLOW_GPS) {
            val settledStart = drawdownSettledStartSec
            if (settledStart == null) {
                drawdownSettledStartSec = safeElapsed
            } else if (safeElapsed - settledStart >= DRAWDOWN_SUSTAIN_SEC) {
                val finalWater = round1(max(safeWeight, peakWeightG))
                val finalTime = round1(safeElapsed)
                val telemetry = MeticulousShotMapper.buildFilterTelemetry(
                    rawPoints = rawSamples.toList(),
                    pourSteps = schedule,
                    profileName = profileName,
                    targetWaterGrams = targetWaterGrams
                )
                return AutoStopResult(
                    finalWaterGrams = finalWater,
                    finalTimeSeconds = finalTime,
                    telemetry = telemetry,
                    reason = AutoStopReason.DRAWDOWN_COMPLETE
                )
            }
        } else {
            drawdownSettledStartSec = null
        }

        return null
    }

    /**
     * Finalizes the recording on manual Finish Brew.
     */
    fun finishManual(
        elapsedSec: Double,
        currentWeightGrams: Double,
        targetWaterGrams: Double,
        schedule: List<PourStep>,
        profileName: String = "Pour-Over"
    ): AutoStopResult? {
        if (rawSamples.size < 2) return null
        val stabilizedWater = when {
            preDropWeightG > 1.0 && dropStartedAtSec != null -> preDropWeightG
            peakWeightG > 1.0 -> max(currentWeightGrams.coerceAtLeast(0.0), peakWeightG)
            else -> currentWeightGrams.coerceAtLeast(0.0)
        }
        val telemetry = MeticulousShotMapper.buildFilterTelemetry(
            rawPoints = rawSamples.toList(),
            pourSteps = schedule,
            profileName = profileName,
            targetWaterGrams = targetWaterGrams
        )
        return AutoStopResult(
            finalWaterGrams = round1(stabilizedWater),
            finalTimeSeconds = round1(elapsedSec),
            telemetry = telemetry
        )
    }

    private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0
    private fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0

    companion object {
        const val AUTO_START_THRESHOLD_G = 1.5
        const val MIN_ELAPSED_FOR_AUTO_STOP_SEC = 30.0
        const val MIN_WATER_FOR_AUTO_STOP_G = 25.0
        const val REMOVAL_DROP_THRESHOLD_G = 15.0
        const val REMOVAL_SUSTAIN_SEC = 1.5
        const val MIN_TARGET_FOR_DRAWDOWN_G = 50.0
        const val MIN_ELAPSED_FOR_DRAWDOWN_SEC = 60.0
        const val DRAWDOWN_WEIGHT_TOLERANCE_G = 2.5
        const val DRAWDOWN_MAX_FLOW_GPS = 0.2
        const val DRAWDOWN_SUSTAIN_SEC = 4.0
        const val SAMPLE_INTERVAL_SEC = 0.2
        const val MIN_DOSE_WEIGH_G = 0.5
        const val MAX_DOSE_WEIGH_G = 50.0

        fun isValidDoseWeight(weightGrams: Double): Boolean =
            weightGrams > MIN_DOSE_WEIGH_G && weightGrams <= MAX_DOSE_WEIGH_G
    }
}

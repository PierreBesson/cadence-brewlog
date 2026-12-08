package com.brewledger.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brewledger.app.data.BrewMath
import com.brewledger.app.data.ShotTelemetryEntity
import com.brewledger.app.meticulous.MeticulousShotMapper
import com.brewledger.app.meticulous.PourMarker
import com.brewledger.app.meticulous.ShotTelemetryPoint
import java.util.Locale
import kotlin.math.roundToInt

private val PressureColor = Color(0xFF4CAF50)
private val FlowColor = Color(0xFF2196F3)
private val WeightColor = Color(0xFFD4A054)
private val TempColor = Color(0xFFE57373)

@Composable
fun ShotGraphCard(
    telemetry: ShotTelemetryEntity,
    modifier: Modifier = Modifier,
    title: String = "Meticulous Shot Graph",
    isFilterBrew: Boolean? = null,
    onDismiss: (() -> Unit)? = null
) {
    val samples = remember(telemetry.samplesJson) {
        MeticulousShotMapper.decodeSamples(telemetry.samplesJson)
    }
    val filterMeta = remember(telemetry.profileJson) {
        MeticulousShotMapper.decodeFilterTelemetryMeta(telemetry.profileJson)
    }
    val isFilter = isFilterBrew ?: MeticulousShotMapper.isFilterTelemetry(telemetry)
    val stages = remember(telemetry.profileJson, isFilter) {
        if (isFilter) emptyList() else MeticulousShotMapper.parseProfileStages(telemetry.profileJson)
    }
    val pourMarkers = remember(filterMeta) { filterMeta?.pourMarkers.orEmpty() }

    var showPressure by remember(isFilter) { mutableStateOf(!isFilter) }
    var showFlow by remember { mutableStateOf(true) }
    var showWeight by remember { mutableStateOf(true) }
    var showTemp by remember { mutableStateOf(false) }
    var scrubbedIndex by remember(telemetry.samplesJson) { mutableStateOf<Int?>(null) }
    var stagesExpanded by remember { mutableStateOf(false) }

    val hasTemp = remember(samples, isFilter) { !isFilter && samples.any { it.temp != null } }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ShowChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = telemetry.profileName.ifBlank {
                                if (isFilter) "Pour-Over Curve" else title
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sub = if (isFilter) {
                            val finalW = samples.maxOfOrNull { it.w } ?: telemetry.profileFinalWeightG
                            val totalSec = samples.lastOrNull()?.t
                            val avgFlow = if (finalW != null && totalSec != null && totalSec > 1.0) {
                                finalW / totalSec
                            } else {
                                null
                            }
                            buildList {
                                finalW?.let { add(BrewMath.formatGrams(it)) }
                                totalSec?.takeIf { it > 0.0 }?.let { add(BrewMath.formatMinSec(it)) }
                                telemetry.peakFlowMlPerSec?.let { add(String.format(Locale.US, "Peak %.1f g/s", it)) }
                                avgFlow?.let { add(String.format(Locale.US, "Avg %.1f g/s", it)) }
                            }.joinToString(" • ")
                        } else {
                            buildList {
                                telemetry.profileAuthor.takeIf { it.isNotBlank() }?.let { add("by $it") }
                                telemetry.peakPressureBar?.let { add(String.format(Locale.US, "Peak %.1f bar", it)) }
                                telemetry.peakFlowMlPerSec?.let { add(String.format(Locale.US, "%.1f mL/s", it)) }
                                telemetry.avgTemperatureC?.let { add(String.format(Locale.US, "%.1f°C", it)) }
                            }.joinToString(" • ")
                        }
                        if (sub.isNotBlank()) {
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (onDismiss != null) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear shot graph",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (samples.size >= 2) {
                // Scrub readout bar
                val activePoint = scrubbedIndex?.let { samples.getOrNull(it) }
                if (activePoint != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = buildString {
                                    append(
                                        if (isFilter) BrewMath.formatMinSec(activePoint.t)
                                        else String.format(Locale.US, "%.1fs", activePoint.t)
                                    )
                                    activePoint.s?.takeIf { it.isNotBlank() }?.let { append(" • $it") }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (isFilter) {
                                    String.format(Locale.US, "%.1fg  •  %.1f g/s", activePoint.w, activePoint.f)
                                } else {
                                    buildString {
                                        append(String.format(Locale.US, "%.1f bar", activePoint.p))
                                        append(String.format(Locale.US, "  %.1f mL/s", activePoint.f))
                                        append(String.format(Locale.US, "  %.1fg", activePoint.w))
                                        activePoint.temp?.let { append(String.format(Locale.US, "  %.1f°C", it)) }
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Multi-series Canvas
                val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                val markerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                val cursorColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                ShotGraphCanvas(
                    samples = samples,
                    pourMarkers = if (isFilter) pourMarkers else emptyList(),
                    showPressure = !isFilter && showPressure,
                    showFlow = showFlow,
                    showWeight = showWeight,
                    showTemp = !isFilter && showTemp && hasTemp,
                    scrubbedIndex = scrubbedIndex,
                    gridColor = gridColor,
                    markerColor = markerColor,
                    cursorColor = cursorColor,
                    onScrub = { idx -> scrubbedIndex = idx }
                )

                // Pour Marker Chips for Filter (Actual vs. Planned per pour)
                val hasPlannedTargets = remember(pourMarkers) { pourMarkers.any { (it.targetGrams ?: 0) > 0 } }
                if (isFilter && pourMarkers.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        pourMarkers.take(8).forEachIndexed { idx, marker ->
                            val nextTime = pourMarkers.getOrNull(idx + 1)?.timeSec ?: Double.MAX_VALUE
                            val actualAtStepEnd = samples
                                .lastOrNull { it.t < nextTime }
                                ?.w
                            val targetG = marker.targetGrams?.takeIf { it > 0 }
                            val diffG = if (targetG != null && actualAtStepEnd != null) {
                                actualAtStepEnd - targetG
                            } else {
                                null
                            }
                            val label = buildString {
                                append(marker.label)
                                append(" ")
                                append(BrewMath.formatMinSec(marker.timeSec))
                                if (targetG != null && actualAtStepEnd != null) {
                                    append(" · ${actualAtStepEnd.roundToInt()}/${targetG}g")
                                } else if (targetG != null) {
                                    append(" · ${targetG}g")
                                }
                            }
                            val onTarget = diffG != null && kotlin.math.abs(diffG) <= 3.5
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (onTarget) {
                                    WeightColor.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = if (onTarget) WeightColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                // Legend toggles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isFilter) {
                        SeriesToggleChip("Pressure", PressureColor, showPressure) { showPressure = !showPressure }
                    }
                    SeriesToggleChip(if (isFilter) "Flow (g/s)" else "Flow", FlowColor, showFlow) {
                        showFlow = !showFlow
                    }
                    SeriesToggleChip(if (isFilter) "Water (g)" else "Weight", WeightColor, showWeight) {
                        showWeight = !showWeight
                    }
                    if (isFilter && hasPlannedTargets && showWeight) {
                        Text(
                            text = "--- Planned",
                            style = MaterialTheme.typography.labelSmall,
                            color = WeightColor.copy(alpha = 0.7f),
                            maxLines = 1
                        )
                    }
                    if (hasTemp) {
                        SeriesToggleChip("Temp", TempColor, showTemp) { showTemp = !showTemp }
                    }
                }
            } else {
                Text(
                    text = "No time-series points in this brew log.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Collapsible Profile Stages (Espresso)
            if (stages.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { stagesExpanded = !stagesExpanded }
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Profile Stages (${stages.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Icon(
                        imageVector = if (stagesExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = "Toggle profile stages",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                AnimatedVisibility(visible = stagesExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        stages.forEachIndexed { idx, stage ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${idx + 1}. ${stage.name}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (stage.exitSummary.isNotBlank()) {
                                            Text(
                                                text = "Exit: ${stage.exitSummary}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = stage.targetSummary,
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShotGraphCanvas(
    samples: List<ShotTelemetryPoint>,
    pourMarkers: List<PourMarker>,
    showPressure: Boolean,
    showFlow: Boolean,
    showWeight: Boolean,
    showTemp: Boolean,
    scrubbedIndex: Int?,
    gridColor: Color,
    markerColor: Color,
    cursorColor: Color,
    onScrub: (Int?) -> Unit
) {
    val maxTime = remember(samples) { (samples.lastOrNull()?.t ?: 1.0).coerceAtLeast(1.0) }
    val maxPressure = remember(samples) { (samples.maxOfOrNull { it.p } ?: 10.0).coerceAtLeast(10.0) }
    val maxFlow = remember(samples) { (samples.maxOfOrNull { it.f } ?: 4.0).coerceAtLeast(4.0) }
    val maxWeight = remember(samples, pourMarkers) {
        val sampleMax = samples.maxOfOrNull { it.w } ?: 40.0
        val plannedMax = pourMarkers.maxOfOrNull { (it.targetGrams ?: 0).toDouble() } ?: 0.0
        maxOf(sampleMax, plannedMax, 20.0)
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(155.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .pointerInput(samples) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onScrub((frac * (samples.size - 1)).roundToInt().coerceIn(0, samples.lastIndex))
                }
            }
            .pointerInput(samples) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onScrub((frac * (samples.size - 1)).roundToInt().coerceIn(0, samples.lastIndex))
                }
            }
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Horizontal reference grid lines
        for (i in 0..3) {
            val y = h * (i / 3f)
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        // Subtle vertical dashed pour-step markers + planned water step-ramp overlay for Filter brews
        if (pourMarkers.isNotEmpty()) {
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            pourMarkers.forEach { marker ->
                if (marker.timeSec > 0.0 && marker.timeSec < maxTime) {
                    val x = ((marker.timeSec / maxTime).toFloat().coerceIn(0f, 1f)) * w
                    drawLine(
                        color = markerColor,
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = dash
                    )
                }
            }

            val plannedMarkers = pourMarkers.filter { (it.targetGrams ?: 0) > 0 }
            if (showWeight && plannedMarkers.isNotEmpty()) {
                val plannedPath = Path()
                val plannedColor = WeightColor.copy(alpha = 0.55f)
                var prevY = h
                plannedPath.moveTo(0f, h)
                plannedMarkers.forEachIndexed { idx, marker ->
                    val targetG = (marker.targetGrams ?: 0).toDouble()
                    val startX = ((marker.timeSec / maxTime).toFloat().coerceIn(0f, 1f)) * w
                    val nextTime = plannedMarkers.getOrNull(idx + 1)?.timeSec ?: maxTime
                    val pourRampEndSec = minOf(marker.timeSec + 12.0, nextTime).coerceAtMost(maxTime)
                    val rampEndX = ((pourRampEndSec / maxTime).toFloat().coerceIn(0f, 1f)) * w
                    val holdEndX = ((nextTime / maxTime).toFloat().coerceIn(0f, 1f)) * w
                    val targetY = h - ((targetG / maxWeight).toFloat().coerceIn(0f, 1f)) * h

                    plannedPath.lineTo(startX, prevY)
                    plannedPath.lineTo(rampEndX, targetY)
                    plannedPath.lineTo(holdEndX, targetY)
                    drawCircle(
                        color = plannedColor,
                        radius = 3.dp.toPx(),
                        center = Offset(rampEndX, targetY)
                    )
                    prevY = targetY
                }
                drawPath(
                    path = plannedPath,
                    color = plannedColor,
                    style = Stroke(
                        width = 1.6.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f)
                    )
                )
            }
        }

        fun drawSeries(
            color: Color,
            strokeWidthDp: Float,
            valueOf: (ShotTelemetryPoint) -> Double?,
            minVal: Double,
            maxVal: Double
        ) {
            val range = (maxVal - minVal).coerceAtLeast(0.001)
            val path = Path()
            var started = false
            samples.forEach { pt ->
                val v = valueOf(pt) ?: return@forEach
                val x = ((pt.t / maxTime).toFloat().coerceIn(0f, 1f)) * w
                val normY = ((v - minVal) / range).toFloat().coerceIn(0f, 1f)
                val y = h - normY * h
                if (!started) {
                    path.moveTo(x, y)
                    started = true
                } else {
                    path.lineTo(x, y)
                }
            }
            if (started) {
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(
                        width = strokeWidthDp.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }

        if (showWeight) {
            drawSeries(WeightColor, 2.4f, { it.w }, 0.0, maxWeight)
        }
        if (showTemp) {
            drawSeries(TempColor, 1.6f, { it.temp }, 75.0, 100.0)
        }
        if (showFlow) {
            drawSeries(FlowColor, 2.2f, { it.f }, 0.0, maxFlow)
        }
        if (showPressure) {
            drawSeries(PressureColor, 2.5f, { it.p }, 0.0, maxPressure)
        }

        // Scrub cursor
        scrubbedIndex?.let { idx ->
            val pt = samples.getOrNull(idx) ?: return@let
            val x = ((pt.t / maxTime).toFloat().coerceIn(0f, 1f)) * w
            drawLine(
                color = cursorColor,
                start = Offset(x, 0f),
                end = Offset(x, h),
                strokeWidth = 1.5.dp.toPx()
            )
        }
    }
}

@Composable
private fun SeriesToggleChip(
    label: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) color.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (selected) color.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (selected) color else color.copy(alpha = 0.35f))
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

/**
 * Dual-shot overlay graph comparing Shot A (solid lines) against Shot B (dashed lines)
 * on shared time, pressure, flow, and weight axes with synchronized scrub readouts.
 */
@Composable
fun ShotCompareGraphCard(
    telemetryA: ShotTelemetryEntity?,
    telemetryB: ShotTelemetryEntity?,
    labelA: String,
    labelB: String,
    isFilterBrew: Boolean,
    modifier: Modifier = Modifier
) {
    val samplesA = remember(telemetryA?.samplesJson) {
        telemetryA?.let { MeticulousShotMapper.decodeSamples(it.samplesJson) }.orEmpty()
    }
    val samplesB = remember(telemetryB?.samplesJson) {
        telemetryB?.let { MeticulousShotMapper.decodeSamples(it.samplesJson) }.orEmpty()
    }
    if (samplesA.size < 2 && samplesB.size < 2) return

    var showPressure by remember(isFilterBrew) { mutableStateOf(!isFilterBrew) }
    var showFlow by remember { mutableStateOf(true) }
    var showWeight by remember { mutableStateOf(true) }
    var scrubbedTimeSec by remember(telemetryA?.samplesJson, telemetryB?.samplesJson) {
        mutableStateOf<Double?>(null)
    }

    val maxTime = remember(samplesA, samplesB) {
        maxOf(samplesA.lastOrNull()?.t ?: 0.0, samplesB.lastOrNull()?.t ?: 0.0).coerceAtLeast(1.0)
    }
    val maxPressure = remember(samplesA, samplesB) {
        maxOf(
            samplesA.maxOfOrNull { it.p } ?: 0.0,
            samplesB.maxOfOrNull { it.p } ?: 0.0
        ).coerceAtLeast(10.0)
    }
    val maxFlow = remember(samplesA, samplesB) {
        maxOf(
            samplesA.maxOfOrNull { it.f } ?: 0.0,
            samplesB.maxOfOrNull { it.f } ?: 0.0
        ).coerceAtLeast(4.0)
    }
    val maxWeight = remember(samplesA, samplesB) {
        maxOf(
            samplesA.maxOfOrNull { it.w } ?: 0.0,
            samplesB.maxOfOrNull { it.w } ?: 0.0
        ).coerceAtLeast(20.0)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Legend header: solid A vs dashed B
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "━━",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = labelA,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "╌╌",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = labelB,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Synchronized scrub readout
            scrubbedTimeSec?.let { t ->
                val ptA = samplesA.minByOrNull { kotlin.math.abs(it.t - t) }
                val ptB = samplesB.minByOrNull { kotlin.math.abs(it.t - t) }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (isFilterBrew) BrewMath.formatMinSec(t) else String.format(Locale.US, "t = %.1fs", t),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold
                        )
                        if (ptA != null) {
                            Text(
                                text = "A: " + formatPointSummary(ptA, isFilterBrew),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (ptB != null) {
                            Text(
                                text = "B: " + formatPointSummary(ptB, isFilterBrew),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Dual-series Canvas
            val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            val cursorColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .pointerInput(maxTime) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            scrubbedTimeSec = frac * maxTime
                        }
                    }
                    .pointerInput(maxTime) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            scrubbedTimeSec = frac * maxTime
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas

                for (i in 0..3) {
                    val y = h * (i / 3f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)

                fun drawCurve(
                    points: List<ShotTelemetryPoint>,
                    color: Color,
                    strokeWidthDp: Float,
                    dashed: Boolean,
                    valueOf: (ShotTelemetryPoint) -> Double,
                    maxVal: Double
                ) {
                    if (points.size < 2) return
                    val safeMax = maxVal.coerceAtLeast(0.001)
                    val path = Path()
                    points.forEachIndexed { idx, pt ->
                        val x = ((pt.t / maxTime).toFloat().coerceIn(0f, 1f)) * w
                        val normY = (valueOf(pt) / safeMax).toFloat().coerceIn(0f, 1f)
                        val y = h - normY * h
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = if (dashed) color.copy(alpha = 0.65f) else color,
                        style = Stroke(
                            width = strokeWidthDp.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = if (dashed) dashEffect else null
                        )
                    )
                }

                // Draw Shot B first (dashed), then Shot A on top (solid)
                if (showWeight) {
                    drawCurve(samplesB, WeightColor, 2.0f, dashed = true, { it.w }, maxWeight)
                    drawCurve(samplesA, WeightColor, 2.5f, dashed = false, { it.w }, maxWeight)
                }
                if (showFlow) {
                    drawCurve(samplesB, FlowColor, 1.9f, dashed = true, { it.f }, maxFlow)
                    drawCurve(samplesA, FlowColor, 2.3f, dashed = false, { it.f }, maxFlow)
                }
                if (!isFilterBrew && showPressure) {
                    drawCurve(samplesB, PressureColor, 2.0f, dashed = true, { it.p }, maxPressure)
                    drawCurve(samplesA, PressureColor, 2.6f, dashed = false, { it.p }, maxPressure)
                }

                scrubbedTimeSec?.let { t ->
                    val x = ((t / maxTime).toFloat().coerceIn(0f, 1f)) * w
                    drawLine(
                        color = cursorColor,
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
            }

            // Legend toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isFilterBrew) {
                    SeriesToggleChip("Pressure", PressureColor, showPressure) { showPressure = !showPressure }
                }
                SeriesToggleChip(if (isFilterBrew) "Flow (g/s)" else "Flow", FlowColor, showFlow) {
                    showFlow = !showFlow
                }
                SeriesToggleChip(if (isFilterBrew) "Water (g)" else "Weight", WeightColor, showWeight) {
                    showWeight = !showWeight
                }
            }
        }
    }
}

private fun formatPointSummary(pt: ShotTelemetryPoint, isFilter: Boolean): String =
    if (isFilter) {
        String.format(Locale.US, "%.1fg • %.1f g/s", pt.w, pt.f)
    } else {
        String.format(Locale.US, "%.1f bar • %.1f mL/s • %.1fg", pt.p, pt.f, pt.w)
    }


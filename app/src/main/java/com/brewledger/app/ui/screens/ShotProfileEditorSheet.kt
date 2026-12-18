package com.brewledger.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brewledger.app.data.BrewMath
import com.brewledger.app.data.PressureProfile
import com.brewledger.app.data.ShotProfileEntity
import com.brewledger.app.meticulous.MeticulousProfilePatcher
import com.brewledger.app.meticulous.MeticulousProfilePatcher.MeticulousProfileEdits
import com.brewledger.app.ui.components.MeticulousLogoIcon
import com.brewledger.app.ui.i18n.LocalStrings
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShotProfileEditorSheet(
    initialProfile: ShotProfileEntity,
    currentDoseGrams: Double = 20.0,
    meticulousConfigured: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (ShotProfileEntity, Boolean, MeticulousProfileEdits?) -> Unit,
    onDelete: (() -> Unit)?
) {
    val strings = LocalStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNew = initialProfile.id == 0L
    val isMeticulous = !initialProfile.meticulousProfileId.isNullOrBlank() ||
        !initialProfile.meticulousProfileJson.isNullOrBlank()
    val editableMet = remember(initialProfile.id, initialProfile.meticulousProfileJson) {
        initialProfile.meticulousProfileJson?.let {
            MeticulousProfilePatcher.extractEditableProfile(it).getOrNull()
        }
    }

    var name by remember(initialProfile.id) { mutableStateOf(initialProfile.name) }
    var description by remember(initialProfile.id) {
        mutableStateOf(
            editableMet?.shortDescription?.takeIf { it.isNotBlank() } ?: initialProfile.description
        )
    }
    var ratioText by remember(initialProfile.id) {
        mutableStateOf(String.format(Locale.US, "%.1f", initialProfile.defaultRatio))
    }
    var bloomText by remember(initialProfile.id) {
        mutableStateOf(String.format(Locale.US, "%.0f", initialProfile.defaultPreInfusionSec))
    }
    var minSecText by remember(initialProfile.id) {
        mutableStateOf(String.format(Locale.US, "%.0f", initialProfile.targetMinSec))
    }
    var maxSecText by remember(initialProfile.id) {
        mutableStateOf(String.format(Locale.US, "%.0f", initialProfile.targetMaxSec))
    }
    var pressure by remember(initialProfile.id) {
        mutableStateOf(PressureProfile.fromNameOrDefault(initialProfile.defaultPressure))
    }

    // Meticulous-specific rich configuration state
    var tempC by remember(initialProfile.id, editableMet) {
        mutableDoubleStateOf((editableMet?.temperatureC ?: 93.0).coerceIn(70.0, 100.0))
    }
    var calcDoseG by remember(initialProfile.id) {
        mutableDoubleStateOf(currentDoseGrams.coerceIn(5.0, 50.0))
    }
    var finalWeightG by remember(initialProfile.id, editableMet) {
        mutableDoubleStateOf((editableMet?.finalWeightG ?: 36.0).coerceIn(5.0, 500.0))
    }
    var syncToMeticulous by remember(initialProfile.id, meticulousConfigured) {
        mutableStateOf(meticulousConfigured)
    }

    val variableEdits = remember(initialProfile.id, editableMet) {
        mutableStateMapOf<String, Double>().apply {
            editableMet?.variables?.forEach { v -> put(v.key, v.value) }
        }
    }
    val stageStartEdits = remember(initialProfile.id, editableMet) {
        mutableStateMapOf<Int, Double>().apply {
            editableMet?.stages?.forEach { st ->
                st.startTarget?.let { put(st.index, it) }
            }
        }
    }
    val stageEndEdits = remember(initialProfile.id, editableMet) {
        mutableStateMapOf<Int, Double>().apply {
            editableMet?.stages?.forEach { st ->
                st.endTarget?.let { put(st.index, it) }
            }
        }
    }
    val stageTempDeltaEdits = remember(initialProfile.id, editableMet) {
        mutableStateMapOf<Int, Double>().apply {
            editableMet?.stages?.forEach { st ->
                put(st.index, st.temperatureDelta ?: 0.0)
            }
        }
    }
    val stageTriggerEdits = remember(initialProfile.id, editableMet) {
        mutableStateMapOf<Pair<Int, Int>, Double>().apply {
            editableMet?.stages?.forEach { st ->
                st.triggers.forEach { trig ->
                    trig.value?.let { put(st.index to trig.index, it) }
                }
            }
        }
    }
    val stageLimitEdits = remember(initialProfile.id, editableMet) {
        mutableStateMapOf<Pair<Int, Int>, Double>().apply {
            editableMet?.stages?.forEach { st ->
                st.limits.forEach { lim ->
                    lim.value?.let { put(st.index to lim.index, it) }
                }
            }
        }
    }
    val expandedStages = remember(initialProfile.id) { mutableStateMapOf<Int, Boolean>() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isMeticulous) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = MeticulousLogoIcon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    Column {
                        Text(
                            text = if (isNew) strings.newProfileTitle else strings.editProfileTitle,
                            style = MaterialTheme.typography.headlineSmall
                        )
                        val author = editableMet?.author?.takeIf { it.isNotBlank() }
                        if (isMeticulous && author != null) {
                            Text(
                                text = "by $author",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = strings.deleteLabel,
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("${strings.profileNameLabel} *") },
                placeholder = { Text("e.g., Slayer 1:2.5, Allongé, Soup Shot") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(strings.profileDescriptionLabel) },
                placeholder = { Text("e.g., 15s low-flow bloom then 6 bar decline") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (isMeticulous && editableMet != null) {
                // === 1. Temperature Control + Quick Presets ===
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.profileTempLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            CompactValueStepper(
                                value = tempC,
                                suffix = "°C",
                                step = 0.5,
                                min = 70.0,
                                max = 100.0,
                                decimals = 1,
                                onValueChange = { tempC = it }
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(88.0, 90.0, 91.0, 92.0, 93.0, 94.0, 96.0).forEach { preset ->
                                val selected = abs(tempC - preset) < 0.05
                                FilterChip(
                                    selected = selected,
                                    onClick = { tempC = preset },
                                    label = {
                                        Text(
                                            text = BrewMath.formatTemp(preset),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                // === 2. Yield & Ratio Calculator ===
                val liveRatio = BrewMath.ratio(calcDoseG, finalWeightG)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.profileYieldCalcTitle,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "${BrewMath.formatRatioDetailed(calcDoseG, finalWeightG)} • ${BrewMath.formatGrams(calcDoseG)} → ${BrewMath.formatGrams(finalWeightG)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = strings.doseLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    CompactValueStepper(
                                        value = calcDoseG,
                                        suffix = "g",
                                        step = 0.5,
                                        min = 5.0,
                                        max = 50.0,
                                        decimals = 1,
                                        onValueChange = { calcDoseG = it }
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = strings.profileTargetWeightLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    CompactValueStepper(
                                        value = finalWeightG,
                                        suffix = "g",
                                        step = 1.0,
                                        min = 5.0,
                                        max = 500.0,
                                        decimals = 1,
                                        onValueChange = { finalWeightG = it }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.ratioLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            listOf(
                                1.5 to "1:1.5",
                                2.0 to "1:2",
                                2.5 to "1:2.5",
                                2.7 to "1:2.7",
                                3.0 to "1:3",
                                4.0 to "1:4",
                                5.0 to "1:5"
                            ).forEach { (ratioPreset, label) ->
                                val isSel = abs(liveRatio - ratioPreset) < 0.08
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSel) MaterialTheme.colorScheme.secondaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainer,
                                    border = if (isSel) BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)) else null,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            finalWeightG = BrewMath.yieldForRatio(calcDoseG, ratioPreset)
                                                .coerceIn(5.0, 500.0)
                                        }
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSel) MaterialTheme.colorScheme.onSecondaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // === 3. Profile Variables (if defined in schema) ===
                if (editableMet.variables.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = strings.profileVariablesTitle,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            editableMet.variables.forEachIndexed { idx, variable ->
                                val (unit, step, maxVal) = variableMeta(variable.type)
                                val currentVal = variableEdits[variable.key] ?: variable.value
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = variable.name,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (variable.type.isNotBlank()) {
                                            Text(
                                                text = variable.type.lowercase(Locale.US),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    CompactValueStepper(
                                        value = currentVal,
                                        suffix = unit,
                                        step = step,
                                        min = 0.0,
                                        max = maxVal,
                                        decimals = if (step < 1.0) 1 else 0,
                                        onValueChange = { variableEdits[variable.key] = it }
                                    )
                                }
                                if (idx < editableMet.variables.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                }
                            }
                        }
                    }
                }

                // === 4. Profile Stages (collapsible per stage) ===
                if (editableMet.stages.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${strings.profileStagesTitle} (${editableMet.stages.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            editableMet.stages.forEach { stage ->
                                val isExpanded = expandedStages[stage.index] == true
                                val stageUnit = stageUnitFor(stage.type)
                                val curStart = stageStartEdits[stage.index]
                                val curEnd = stageEndEdits[stage.index]
                                val curDelta = stageTempDeltaEdits[stage.index] ?: 0.0

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { expandedStages[stage.index] = !isExpanded },
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${stage.index + 1}. ${stage.name}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val targetDesc = when {
                                                    curStart != null && curEnd != null && abs(curStart - curEnd) >= 0.05 ->
                                                        "${formatNum(curStart)} → ${formatNum(curEnd)} $stageUnit".trim()
                                                    curStart != null ->
                                                        "${formatNum(curStart)} $stageUnit".trim()
                                                    stage.hasVariableTarget -> "${stage.type} (\$var)"
                                                    else -> stage.type
                                                }
                                                val deltaDesc = if (abs(curDelta) >= 0.05) {
                                                    " • ${if (curDelta > 0) "+" else ""}${formatNum(curDelta)}°C"
                                                } else ""
                                                Text(
                                                    text = "$targetDesc$deltaDesc",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Icon(
                                                imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        AnimatedVisibility(visible = isExpanded) {
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                                if (curStart != null) {
                                                    val step = if (stage.type.equals("power", ignoreCase = true)) 5.0 else 0.5
                                                    val maxV = if (stage.type.equals("power", ignoreCase = true)) 100.0 else 20.0
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = if (curEnd != null) "Start (${stage.type})" else "Target (${stage.type})",
                                                            style = MaterialTheme.typography.bodySmall
                                                        )
                                                        CompactValueStepper(
                                                            value = curStart,
                                                            suffix = stageUnit,
                                                            step = step,
                                                            min = 0.0,
                                                            max = maxV,
                                                            decimals = if (step < 1.0) 1 else 0,
                                                            onValueChange = { stageStartEdits[stage.index] = it }
                                                        )
                                                    }
                                                }
                                                if (curEnd != null) {
                                                    val step = if (stage.type.equals("power", ignoreCase = true)) 5.0 else 0.5
                                                    val maxV = if (stage.type.equals("power", ignoreCase = true)) 100.0 else 20.0
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = "End (${stage.type})",
                                                            style = MaterialTheme.typography.bodySmall
                                                        )
                                                        CompactValueStepper(
                                                            value = curEnd,
                                                            suffix = stageUnit,
                                                            step = step,
                                                            min = 0.0,
                                                            max = maxV,
                                                            decimals = if (step < 1.0) 1 else 0,
                                                            onValueChange = { stageEndEdits[stage.index] = it }
                                                        )
                                                    }
                                                }
                                                if (stage.hasVariableTarget) {
                                                    Text(
                                                        text = "Dynamic target uses \$variables (edit in Profile Variables above)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }

                                                // Stage temperature_delta
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = strings.profileStageTempDeltaLabel,
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                    CompactValueStepper(
                                                        value = curDelta,
                                                        suffix = "°C",
                                                        step = 0.5,
                                                        min = -15.0,
                                                        max = 15.0,
                                                        decimals = 1,
                                                        onValueChange = { stageTempDeltaEdits[stage.index] = it }
                                                    )
                                                }

                                                // Exit triggers
                                                if (stage.triggers.isNotEmpty()) {
                                                    Text(
                                                        text = strings.profileExitTriggersLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.secondary,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    stage.triggers.forEach { trig ->
                                                        val trigKey = stage.index to trig.index
                                                        val trigVal = stageTriggerEdits[trigKey]
                                                        val (tUnit, tStep, tMax) = variableMeta(trig.type)
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            val cmp = trig.comparison?.let { " $it" }.orEmpty()
                                                            Text(
                                                                text = "${trig.type}$cmp",
                                                                style = MaterialTheme.typography.bodySmall
                                                            )
                                                            if (trigVal != null) {
                                                                CompactValueStepper(
                                                                    value = trigVal,
                                                                    suffix = tUnit,
                                                                    step = tStep,
                                                                    min = 0.0,
                                                                    max = tMax,
                                                                    decimals = if (tStep < 1.0) 1 else 0,
                                                                    onValueChange = { stageTriggerEdits[trigKey] = it }
                                                                )
                                                            } else if (trig.variableRef != null) {
                                                                Text(
                                                                    text = trig.variableRef,
                                                                    style = MaterialTheme.typography.labelMedium,
                                                                    color = MaterialTheme.colorScheme.secondary
                                                                )
                                                            }
                                                        }
                                                    }
                                                }

                                                // Limits
                                                if (stage.limits.isNotEmpty()) {
                                                    Text(
                                                        text = strings.profileLimitsLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.secondary,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    stage.limits.forEach { lim ->
                                                        val limKey = stage.index to lim.index
                                                        val limVal = stageLimitEdits[limKey]
                                                        val (lUnit, lStep, lMax) = variableMeta(lim.type)
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = lim.type,
                                                                style = MaterialTheme.typography.bodySmall
                                                            )
                                                            if (limVal != null) {
                                                                CompactValueStepper(
                                                                    value = limVal,
                                                                    suffix = lUnit,
                                                                    step = lStep,
                                                                    min = 0.0,
                                                                    max = lMax,
                                                                    decimals = if (lStep < 1.0) 1 else 0,
                                                                    onValueChange = { stageLimitEdits[limKey] = it }
                                                                )
                                                            } else if (lim.variableRef != null) {
                                                                Text(
                                                                    text = lim.variableRef,
                                                                    style = MaterialTheme.typography.labelMedium,
                                                                    color = MaterialTheme.colorScheme.secondary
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
                        }
                    }
                }

                // Target timing for Cadence shot ring
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = minSecText,
                        onValueChange = { minSecText = it.filter(Char::isDigit) },
                        label = { Text(strings.profileMinSecLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxSecText,
                        onValueChange = { maxSecText = it.filter(Char::isDigit) },
                        label = { Text(strings.profileMaxSecLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                if (meticulousConfigured) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { syncToMeticulous = !syncToMeticulous }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = syncToMeticulous,
                            onCheckedChange = { syncToMeticulous = it }
                        )
                        Text(
                            text = strings.meticulousSaveToMachineLabel,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            } else {
                // === Manual / Non-Meticulous Profile Editor ===
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = ratioText,
                        onValueChange = { ratioText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                        label = { Text(strings.profileRatioLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = bloomText,
                        onValueChange = { bloomText = it.filter(Char::isDigit) },
                        label = { Text(strings.profileBloomLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = minSecText,
                        onValueChange = { minSecText = it.filter(Char::isDigit) },
                        label = { Text(strings.profileMinSecLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxSecText,
                        onValueChange = { maxSecText = it.filter(Char::isDigit) },
                        label = { Text(strings.profileMaxSecLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = strings.pressureProfileLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PressureProfile.entries.forEach { p ->
                        FilterChip(
                            selected = pressure == p,
                            onClick = { pressure = p },
                            label = { Text(p.label) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(strings.cancelLabel)
                }
                Button(
                    onClick = {
                        val trimmedName = name.trim()
                        if (trimmedName.isEmpty()) return@Button
                        val minSec = minSecText.toDoubleOrNull()?.coerceIn(5.0, 120.0)
                            ?: initialProfile.targetMinSec
                        val maxSec = maxSecText.toDoubleOrNull()?.coerceIn(minSec + 2.0, 150.0)
                            ?: (minSec + 10.0)

                        if (isMeticulous && editableMet != null && !initialProfile.meticulousProfileJson.isNullOrBlank()) {
                            val stageTargets = mutableMapOf<Int, Pair<Double?, Double?>>()
                            editableMet.stages.forEach { st ->
                                val newStart = stageStartEdits[st.index]
                                val newEnd = stageEndEdits[st.index]
                                if (newStart != null || newEnd != null) {
                                    stageTargets[st.index] = newStart to newEnd
                                }
                            }
                            val edits = MeticulousProfileEdits(
                                name = trimmedName,
                                shortDescription = description.trim(),
                                temperatureC = tempC,
                                finalWeightG = finalWeightG,
                                variableValues = variableEdits.toMap(),
                                stageTargetUpdates = stageTargets,
                                stageTempDeltaUpdates = stageTempDeltaEdits.toMap(),
                                stageTriggerUpdates = stageTriggerEdits.toMap(),
                                stageLimitUpdates = stageLimitEdits.toMap()
                            )
                            val patchedRaw = MeticulousProfilePatcher.applyEdits(
                                initialProfile.meticulousProfileJson,
                                edits
                            ).getOrNull()?.patchedJson ?: initialProfile.meticulousProfileJson
                            val localCleanJson = MeticulousProfilePatcher.stripLargeBase64Image(patchedRaw)

                            val computedRatio = ((finalWeightG / calcDoseG.coerceAtLeast(1.0))
                                .coerceIn(1.0, 10.0) * 100.0).roundToInt() / 100.0

                            // Update bloom estimate if a pre-infusion stage has an edited time trigger
                            val updatedPreInfusion = editableMet.stages.firstOrNull { st ->
                                val n = st.name.lowercase(Locale.US)
                                n.contains("pre") || n.contains("bloom") || n.contains("fill") || n.contains("soak")
                            }?.let { preSt ->
                                val timeTrig = preSt.triggers.firstOrNull { it.type.equals("time", ignoreCase = true) }
                                timeTrig?.let { stageTriggerEdits[preSt.index to it.index] }
                            }?.coerceIn(0.0, 90.0) ?: initialProfile.defaultPreInfusionSec

                            val updated = initialProfile.copy(
                                name = trimmedName,
                                description = description.trim(),
                                defaultRatio = computedRatio,
                                defaultPreInfusionSec = updatedPreInfusion,
                                targetMinSec = minSec,
                                targetMaxSec = maxSec,
                                meticulousProfileJson = localCleanJson
                            )
                            onSave(updated, syncToMeticulous && meticulousConfigured, edits)
                        } else {
                            val ratio = ratioText.replace(',', '.').toDoubleOrNull()?.coerceIn(1.0, 6.0)
                                ?: initialProfile.defaultRatio
                            val bloom = bloomText.toDoubleOrNull()?.coerceIn(0.0, 90.0)
                                ?: initialProfile.defaultPreInfusionSec
                            val updated = initialProfile.copy(
                                name = trimmedName,
                                description = description.trim(),
                                defaultRatio = ratio,
                                defaultPreInfusionSec = bloom,
                                targetMinSec = minSec,
                                targetMaxSec = maxSec,
                                defaultPressure = pressure.name
                            )
                            onSave(updated, false, null)
                        }
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.weight(1.2f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(strings.saveLabel)
                }
            }

            if (onDelete != null) {
                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(strings.deleteLabel)
                }
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun CompactValueStepper(
    value: Double,
    suffix: String,
    step: Double,
    min: Double,
    max: Double,
    decimals: Int,
    onValueChange: (Double) -> Unit
) {
    fun formatStepper(v: Double): String =
        if (decimals <= 0 || v % 1.0 == 0.0) String.format(Locale.US, "%.0f", v)
        else String.format(Locale.US, "%.1f", v)

    var textValue by remember { mutableStateOf(formatStepper(value)) }
    androidx.compose.runtime.LaunchedEffect(value) {
        val parsed = textValue.toDoubleOrNull()
        if (parsed == null || abs(parsed - value) >= 0.005) {
            textValue = formatStepper(value)
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        FilledIconButton(
            onClick = {
                val next = (((value - step).coerceIn(min, max)) * 100.0).roundToInt() / 100.0
                textValue = formatStepper(next)
                onValueChange(next)
            },
            modifier = Modifier.size(30.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        ) {
            Icon(Icons.Filled.Remove, contentDescription = "Decrease", modifier = Modifier.size(13.dp))
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            BasicTextField(
                value = textValue,
                onValueChange = { raw ->
                    val cleaned = raw.replace(',', '.').filter { it.isDigit() || it == '.' || it == '-' }
                    if (cleaned.count { it == '.' } <= 1 && cleaned.length <= 6) {
                        textValue = cleaned
                        cleaned.toDoubleOrNull()?.let { parsed ->
                            onValueChange(parsed.coerceIn(min, max))
                        }
                    }
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.labelLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    fontFeatureSettings = "tnum"
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.width(44.dp)
            )
            if (suffix.isNotBlank()) {
                Text(
                    text = suffix,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        FilledIconButton(
            onClick = {
                val next = (((value + step).coerceIn(min, max)) * 100.0).roundToInt() / 100.0
                textValue = formatStepper(next)
                onValueChange(next)
            },
            modifier = Modifier.size(30.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Increase", modifier = Modifier.size(13.dp))
        }
    }
}

private fun variableMeta(type: String): Triple<String, Double, Double> = when (type.lowercase(Locale.US)) {
    "pressure" -> Triple("bar", 0.5, 15.0)
    "flow" -> Triple("mL/s", 0.5, 20.0)
    "weight" -> Triple("g", 1.0, 500.0)
    "time" -> Triple("s", 1.0, 300.0)
    "power" -> Triple("%", 5.0, 100.0)
    "piston_position" -> Triple("mm", 1.0, 100.0)
    else -> Triple("", 0.5, 500.0)
}

private fun stageUnitFor(type: String): String = when (type.lowercase(Locale.US)) {
    "pressure" -> "bar"
    "flow" -> "mL/s"
    "power" -> "%"
    else -> ""
}

private fun formatNum(value: Double): String =
    if (value % 1.0 == 0.0) String.format(Locale.US, "%.0f", value)
    else String.format(Locale.US, "%.1f", value)

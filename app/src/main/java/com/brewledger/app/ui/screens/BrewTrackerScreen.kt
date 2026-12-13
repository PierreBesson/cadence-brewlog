package com.brewledger.app.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ExposureZero
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import android.view.WindowManager
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VoiceOverOff
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brewledger.app.alerts.AlertSettings
import com.brewledger.app.alerts.BrewAlertEngine
import com.brewledger.app.alerts.BrewTimerAlertTracker
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.animation.animateContentSize
import com.brewledger.app.data.BeanStorageState
import com.brewledger.app.data.BrewAdvisor
import com.brewledger.app.data.BrewLocationType
import com.brewledger.app.data.BrewMath
import com.brewledger.app.data.BrewMode
import com.brewledger.app.data.CoffeeBeanEntity
import com.brewledger.app.data.DialInGuideData
import com.brewledger.app.data.DrinkType
import com.brewledger.app.data.ExtractionLevel
import com.brewledger.app.data.FilterDripper
import com.brewledger.app.data.FilterPaper
import com.brewledger.app.data.MilkType
import com.brewledger.app.data.NextDialInTip
import com.brewledger.app.data.PourSchedulePreferences
import com.brewledger.app.data.PourStep
import com.brewledger.app.data.PressureProfile
import com.brewledger.app.data.SavedPourStep
import com.brewledger.app.data.SensoryDimension
import com.brewledger.app.data.ShotProfileEntity
import com.brewledger.app.data.ShotStyle
import com.brewledger.app.data.SuggestedTweak
import com.brewledger.app.data.TasteDiagnosis
import com.brewledger.app.ui.ActiveBrewState
import com.brewledger.app.ui.BrewStep
import com.brewledger.app.ui.TimerPhase
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.brewledger.app.ui.components.CoffeeBeansIcon
import com.brewledger.app.ui.components.CoffeeShopLogoIcon
import com.brewledger.app.ui.components.DoseInIcon
import com.brewledger.app.ui.components.HomeLogoIcon
import com.brewledger.app.ui.components.MeticulousLogoIcon
import com.brewledger.app.ui.components.TareScaleIcon
import com.brewledger.app.ui.i18n.LocalStrings
import com.brewledger.app.ui.i18n.drinkTypeLabel
import com.brewledger.app.ui.i18n.extractionLabel
import com.brewledger.app.ui.i18n.extractionShortLabel
import com.brewledger.app.ui.i18n.locationTypeLabel
import com.brewledger.app.ui.i18n.milkTypeLabel
import com.brewledger.app.ui.theme.DialedInGreen
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Sensors
import com.brewledger.app.meticulous.MeticulousConfigState
import com.brewledger.app.meticulous.MeticulousConnectionStatus
import com.brewledger.app.meticulous.MeticulousLiveState
import com.brewledger.app.ui.components.ShotGraphCard
import com.brewledger.app.ui.theme.ExtractionBalancedColor
import com.brewledger.app.ui.theme.ExtractionOverColor
import com.brewledger.app.ui.theme.ExtractionUnderColor
import com.brewledger.app.ui.theme.GoldStarColor
import java.util.Locale

private val PUCK_PREP_OPTIONS = listOf("WDT", "Hog", "Cold Portafilter")

data class BrewMeticulousUi(
    val meticulousConfig: MeticulousConfigState = MeticulousConfigState(),
    val meticulousLiveState: MeticulousLiveState = MeticulousLiveState(),
    val isLoadingMeticulous: Boolean = false,
    val filterAutoStartArmed: Boolean = false,
    val meticulousShotPrepActive: Boolean = false,
    val meticulousAutoBrewArmed: Boolean = false,
    val onSetAutoBrewArmed: (Boolean) -> Unit = {},
    val onPullLastMeticulousShot: () -> Unit = {},
    val onPullLastPourOver: () -> Unit = {},
    val onOpenMeticulousImport: () -> Unit = {},
    val onClearPendingShotTelemetry: () -> Unit = {},
    val onTareMeticulousScale: () -> Unit = {},
    val onApplyMeasuredWeightToDose: () -> Unit = {},
    val onToggleFilterAutoStart: () -> Unit = {},
    val onPourScheduleChanged: (List<PourStep>) -> Unit = {},
    val onPrepareMeticulousShot: (ShotProfileEntity) -> Unit = {},
    val onPushToBrewMeticulous: () -> Unit = {},
    val onStopMeticulousShot: () -> Unit = {},
    val onCancelMeticulousShotPrep: () -> Unit = {},
    val onWakeMeticulous: () -> Unit = {},
    val onMeticulousUserActivity: () -> Unit = {}
)

data class BrewTrackerCallbacks(
    val onUpdateAlertSettings: (AlertSettings) -> Unit,
    val onApplyNextDialInTip: (NextDialInTip) -> Unit,
    val onDismissNextDialInTip: () -> Unit,
    val onSaveNextDialInTip: (NextDialInTip?) -> Unit,
    val onNavigateToPourSchedule: () -> Unit,
    val onSelectBean: (CoffeeBeanEntity) -> Unit,
    val onNavigateToBeans: () -> Unit,
    val onSelectShotProfile: (ShotProfileEntity) -> Unit,
    val onSaveShotProfile: (ShotProfileEntity, Boolean) -> Unit,
    val onDeleteShotProfile: (ShotProfileEntity) -> Unit,
    val onReorderShotProfiles: (List<Long>) -> Unit = {},
    val onSelectPressureProfile: (PressureProfile) -> Unit,
    val onSelectDrinkType: (DrinkType) -> Unit,
    val onSelectMilkType: (MilkType) -> Unit,
    val onSelectFilterDripper: (FilterDripper) -> Unit,
    val onSelectFilterPaper: (FilterPaper) -> Unit,
    val onUpdatePourCount: (Int) -> Unit,
    val onUpdateGrindSize: (String) -> Unit,
    val onStepGrindSize: (Double) -> Unit,
    val onUpdateDose: (Double) -> Unit,
    val onUpdateYield: (Double) -> Unit,
    val onApplyRatio: (Double) -> Unit,
    val onUpdatePreInfusion: (Double) -> Unit,
    val onUpdateTime: (Double) -> Unit,
    val onUpdateTemp: (Double) -> Unit,
    val onToggleFrozenDose: () -> Unit,
    val onTogglePuckPrepTag: (String) -> Unit,
    val onSelectExtraction: (ExtractionLevel) -> Unit,
    val onApplySuggestedTweak: (SuggestedTweak, String) -> Unit,
    val onSetSensoryScore: (String, Int) -> Unit,
    val onToggleFavorite: () -> Unit,
    val onToggleDialedIn: () -> Unit,
    val onUpdateDryAroma: (String) -> Unit,
    val onUpdateNotes: (String) -> Unit,
    val onUpdateTds: (String) -> Unit,
    val onPrimaryTimerAction: () -> Unit,
    val onStopTimer: () -> Unit,
    val onResetTimer: () -> Unit,
    val onDismissStirReminder: () -> Unit,
    val onGoToEvaluation: () -> Unit,
    val onGoToExtraction: () -> Unit,
    val onLogShot: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrewTrackerScreen(
    state: ActiveBrewState,
    beans: List<CoffeeBeanEntity>,
    shotProfiles: List<ShotProfileEntity>,
    alertEngine: BrewAlertEngine,
    alertSettings: AlertSettings,
    customPourSchedule: List<SavedPourStep>?,
    nextDialInTip: NextDialInTip?,
    meticulous: BrewMeticulousUi = BrewMeticulousUi(),
    callbacks: BrewTrackerCallbacks,
    modifier: Modifier = Modifier
) = with(callbacks) { with(meticulous) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val selectedBean = beans.firstOrNull { it.id == state.selectedBeanId }
    val selectedProfile = remember(shotProfiles, state.selectedProfileKey) {
        shotProfiles.firstOrNull { it.profileKey == state.selectedProfileKey }
    }
    val isFilter = state.brewMode == BrewMode.FILTER

    val resolvedPourSchedule = remember(state.yieldGrams, state.pourCount, customPourSchedule) {
        PourSchedulePreferences.resolveSchedule(state.yieldGrams, state.pourCount, customPourSchedule)
    }
    LaunchedEffect(resolvedPourSchedule) {
        onPourScheduleChanged(resolvedPourSchedule)
    }

    // Meticulous scale target-weight beep (fires once when live weight reaches within ±0.1g of target)
    val scaleConnectedForBeep = meticulousConfig.isEnabled && (
        meticulousLiveState.status == MeticulousConnectionStatus.CONNECTED ||
            meticulousLiveState.status == MeticulousConnectionStatus.EXTRACTING
        )
    val activeFilterStepTarget = if (isFilter && state.isTimerRunning) {
        val idx = resolvedPourSchedule.indexOfLast { state.timeSeconds >= it.startSeconds }.coerceAtLeast(0)
        resolvedPourSchedule.getOrNull(idx)?.targetGrams?.toDouble() ?: state.yieldGrams
    } else {
        null
    }
    val expectedScaleTargetG = when {
        !scaleConnectedForBeep -> null
        meticulousLiveState.status == MeticulousConnectionStatus.EXTRACTING -> state.yieldGrams.takeIf { it >= 1.0 }
        isFilter && state.isTimerRunning -> activeFilterStepTarget?.takeIf { it >= 1.0 }
        !state.isTimerRunning -> state.doseGrams.takeIf { it >= 1.0 }
        else -> null
    }
    var lastBeepedTargetKey by remember { mutableStateOf<String?>(null) }
    var weightLeftTargetBand by remember { mutableStateOf(true) }
    LaunchedEffect(meticulousLiveState.weightGrams, expectedScaleTargetG) {
        val target = expectedScaleTargetG
        if (target == null) {
            lastBeepedTargetKey = null
            weightLeftTargetBand = true
            return@LaunchedEffect
        }
        val key = String.format(Locale.US, "%.1f", target)
        val diff = kotlin.math.abs(meticulousLiveState.weightGrams - target)
        if (diff > 0.5) {
            weightLeftTargetBand = true
            if (lastBeepedTargetKey == key) {
                lastBeepedTargetKey = null
            }
        } else if (diff <= 0.1 && (weightLeftTargetBand || lastBeepedTargetKey != key)) {
            weightLeftTargetBand = false
            lastBeepedTargetKey = key
            alertEngine.playTargetWeightBeep(alertSettings)
        }
    }

    // Meticulous pre-heat / boiler-ready chime + haptic pulse on heating -> Ready transition
    val metStateLower = meticulousLiveState.machineState.lowercase(Locale.ROOT)
    val metStageLower = meticulousLiveState.stageName.lowercase(Locale.ROOT)
    val metConnectedNotExtracting = meticulousConfig.isEnabled &&
        meticulousLiveState.status == MeticulousConnectionStatus.CONNECTED
    val metTargetTempC = meticulousLiveState.targetTempC ?: state.temperatureCelsius
    val metTempDeltaC = (metTargetTempC - meticulousLiveState.temperatureC).coerceAtLeast(0.0)
    val metHeatingNow = metConnectedNotExtracting && (
        metStateLower.contains("heat") ||
            metStateLower.contains("warm") ||
            metStageLower.contains("heat") ||
            metStageLower.contains("preheat") ||
            (meticulousShotPrepActive && metTempDeltaC > 0.8)
        )
    val metReadyNow = metConnectedNotExtracting && (
        metStateLower.contains("click") ||
            metStateLower.contains("ready") ||
            metStageLower.contains("click") ||
            metStageLower.contains("ready") ||
            (meticulousShotPrepActive && meticulousLiveState.temperatureC > 40.0 && metTempDeltaC <= 0.8)
        )
    var wasMeticulousHeating by remember { mutableStateOf(false) }
    LaunchedEffect(metHeatingNow, metReadyNow) {
        when {
            metHeatingNow && !metReadyNow -> wasMeticulousHeating = true
            metReadyNow && wasMeticulousHeating -> {
                wasMeticulousHeating = false
                alertEngine.playMachineReadyChime(alertSettings)
            }
            !metHeatingNow && !metReadyNow -> wasMeticulousHeating = false
        }
    }

    // Screen Wake Lock: keep screen awake while timer is actively running, release on stop/reset/dispose
    DisposableEffect(state.isTimerRunning) {
        val window = (context as? Activity)?.window
        if (state.isTimerRunning) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Keep target bloom duration captured for the Espresso countdown badge
    var targetBloomSecForRun by remember { mutableStateOf(state.preInfusionSeconds) }
    LaunchedEffect(state.isTimerRunning) {
        if (state.isTimerRunning) {
            targetBloomSecForRun = state.preInfusionSeconds
        }
    }

    // Sticky target-weight lock with hysteresis (locks <= 0.15g, holds until > 0.35g) to prevent checkmark flicker
    var isAtTargetWeight by remember(expectedScaleTargetG) { mutableStateOf(false) }
    LaunchedEffect(meticulousLiveState.weightGrams, expectedScaleTargetG) {
        val target = expectedScaleTargetG
        if (target == null) {
            isAtTargetWeight = false
        } else {
            val diff = kotlin.math.abs(meticulousLiveState.weightGrams - target)
            if (diff <= 0.15) {
                isAtTargetWeight = true
            } else if (diff > 0.35) {
                isAtTargetWeight = false
            }
        }
    }

    val shotAnalyzer = remember { com.brewledger.app.meticulous.GeminiNanoShotAnalyzer() }
    DisposableEffect(shotAnalyzer) {
        onDispose { shotAnalyzer.close() }
    }
    var aiCurveAnalysis by remember { mutableStateOf<com.brewledger.app.meticulous.ShotCurveAnalysis?>(null) }
    var isAnalyzingCurve by remember { mutableStateOf(false) }

    LaunchedEffect(state.brewStep, state.pendingShotTelemetry?.samplesJson, strings.language) {
        val telemetry = state.pendingShotTelemetry
        if (state.brewStep != BrewStep.EVALUATION || telemetry == null || telemetry.samplesJson.length <= 2) {
            aiCurveAnalysis = null
            isAnalyzingCurve = false
            return@LaunchedEffect
        }
        if (!shotAnalyzer.isAvailable()) {
            aiCurveAnalysis = null
            isAnalyzingCurve = false
            return@LaunchedEffect
        }
        isAnalyzingCurve = true
        aiCurveAnalysis = null
        val result = shotAnalyzer.analyze(
            telemetry = telemetry,
            brewMode = state.brewMode,
            doseGrams = state.doseGrams,
            yieldGrams = state.yieldGrams,
            timeSeconds = state.timeSeconds,
            temperatureC = state.temperatureCelsius,
            grindSize = state.grindSize,
            roastLevel = selectedBean?.roastLevel,
            language = strings.language
        )
        aiCurveAnalysis = result
        isAnalyzingCurve = false
    }

    val selectedDiagnosis = TasteDiagnosis.fromExtraction(state.extractionLevel)
    val hasAiAdjustment = aiCurveAnalysis != null &&
        aiCurveAnalysis?.verdict?.isPositive == false
    var saveNextBrewReminder by remember(state.brewStep, selectedDiagnosis, hasAiAdjustment) {
        mutableStateOf(selectedDiagnosis != TasteDiagnosis.BALANCED || hasAiAdjustment)
    }
    val baseNextTip = remember(
        state.selectedBeanId,
        state.brewMode,
        selectedDiagnosis,
        state.grindSize,
        state.temperatureCelsius,
        state.doseGrams,
        state.yieldGrams,
        state.preInfusionSeconds,
        strings.language
    ) {
        state.selectedBeanId?.let { beanId ->
            DialInGuideData.computeNextDialInTip(
                beanId = beanId,
                mode = state.brewMode,
                diagnosis = selectedDiagnosis,
                grindSize = state.grindSize,
                temperatureCelsius = state.temperatureCelsius,
                doseGrams = state.doseGrams,
                yieldGrams = state.yieldGrams,
                preInfusionSeconds = state.preInfusionSeconds,
                lang = strings.language
            )
        }
    }
    val computedNextTip = remember(baseNextTip, aiCurveAnalysis, state.selectedBeanId, state.brewMode, state.grindSize) {
        com.brewledger.app.meticulous.ShotCurveAnalysisParser.adjustNextDialInTip(
            baseTip = baseNextTip,
            analysis = aiCurveAnalysis,
            beanId = state.selectedBeanId,
            mode = state.brewMode,
            currentGrindSize = state.grindSize
        )
    }

    val scrollState = rememberScrollState()
    LaunchedEffect(state.brewStep) {
        scrollState.scrollTo(0)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Final)
                        if (event.changes.isNotEmpty()) {
                            onMeticulousUserActivity()
                        }
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (state.brewStep == BrewStep.EXTRACTION) {
                BrewExtractionStepContent(
                    state = state,
                    beans = beans,
                    shotProfiles = shotProfiles,
                    alertSettings = alertSettings,
                    selectedBean = selectedBean,
                    selectedProfile = selectedProfile,
                    resolvedPourSchedule = resolvedPourSchedule,
                    nextDialInTip = nextDialInTip,
                    isAtTargetWeight = isAtTargetWeight,
                    targetBloomSecForRun = targetBloomSecForRun,
                    meticulous = meticulous,
                    callbacks = callbacks
                )
            } else {
                BrewEvaluationStepContent(
                    state = state,
                    selectedBean = selectedBean,
                    selectedDiagnosis = selectedDiagnosis,
                    saveNextBrewReminder = saveNextBrewReminder,
                    onSaveNextBrewReminderChange = { saveNextBrewReminder = it },
                    computedNextTip = computedNextTip,
                    aiCurveAnalysis = aiCurveAnalysis,
                    isAnalyzingCurve = isAnalyzingCurve,
                    onClearPendingShotTelemetry = onClearPendingShotTelemetry,
                    callbacks = callbacks
                )
            }

            Spacer(Modifier.height(8.dp))
        }

        // Sticky Bottom CTA Bar (M3 tonal surfaceContainer)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    if (state.brewStep == BrewStep.EXTRACTION) {
                        Button(
                            onClick = onGoToEvaluation,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text(
                                text = strings.extractionCompleteCta,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onGoToExtraction,
                                modifier = Modifier
                                    .weight(0.9f)
                                    .height(50.dp),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.backLabel)
                            }
                            Button(
                                onClick = {
                                    if (selectedDiagnosis == TasteDiagnosis.BALANCED && !hasAiAdjustment) {
                                        onSaveNextDialInTip(null)
                                    } else if (saveNextBrewReminder && computedNextTip != null) {
                                        onSaveNextDialInTip(computedNextTip)
                                    }
                                    onLogShot()
                                },
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(50.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = strings.logShotCta,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
} }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrewExtractionStepContent(
    state: ActiveBrewState,
    beans: List<CoffeeBeanEntity>,
    shotProfiles: List<ShotProfileEntity>,
    alertSettings: AlertSettings,
    selectedBean: CoffeeBeanEntity?,
    selectedProfile: ShotProfileEntity?,
    resolvedPourSchedule: List<PourStep>,
    nextDialInTip: NextDialInTip?,
    isAtTargetWeight: Boolean,
    targetBloomSecForRun: Double,
    meticulous: BrewMeticulousUi,
    callbacks: BrewTrackerCallbacks
) = with(callbacks) { with(meticulous) {
    val strings = LocalStrings.current
    val isFilter = state.brewMode == BrewMode.FILTER
    val shelfBeans = remember(beans) { beans.filter { it.isOnShelf } }
    var beanMenuExpanded by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<ShotProfileEntity?>(null) }
    var brewOptionsExpanded by remember { mutableStateOf(false) }
    val isMeticulousConnected = meticulousConfig.isEnabled && (
        meticulousLiveState.status == MeticulousConnectionStatus.CONNECTED ||
            meticulousLiveState.status == MeticulousConnectionStatus.EXTRACTING
        )
    val isFilterActiveMeticulousBrew = isFilter && state.isTimerRunning && isMeticulousConnected

    if (!isFilterActiveMeticulousBrew) {
        // Active Coffee Bean Selector Card
        Card(
            onClick = { beanMenuExpanded = true },
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            border = null
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CoffeeBeansIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    val localizedSelected = selectedBean?.let {
                        com.brewledger.app.ui.i18n.BeanLocalizer.localize(it, strings.language)
                    }
                    Text(
                        text = localizedSelected?.name
                            ?: com.brewledger.app.ui.i18n.BeanLocalizer.localizeCoffeeName(
                                state.customCoffeeName,
                                strings.language
                            ).ifBlank { strings.selectCoffee },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitleParts = buildList {
                        localizedSelected?.roaster?.takeIf { it.isNotBlank() }?.let { add(it) }
                        if (selectedBean != null) {
                            selectedBean.remainingGrams?.let { rem ->
                                add("${BrewMath.formatGrams(rem)} ${strings.leftSuffix}")
                            }
                            val storage = BeanStorageState.fromNameOrDefault(selectedBean.storageState)
                            val days = BrewMath.effectiveDaysOffRoast(
                                selectedBean.roastDateEpochMillis,
                                selectedBean.frozenDateEpochMillis,
                                storage
                            )
                            if (days != null) {
                                add(
                                    com.brewledger.app.ui.i18n.BeanLocalizer.roastAgeLabel(
                                        days,
                                        storage,
                                        strings.language
                                    )
                                )
                            }
                        }
                    }
                    if (subtitleParts.isNotEmpty()) {
                        Text(
                            text = subtitleParts.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    state.loadedFromLabel?.let { label ->
                        Text(
                            text = com.brewledger.app.ui.i18n.BeanLocalizer.localizeLoadedFromLabel(label, strings.language),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = strings.selectCoffee,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (beanMenuExpanded) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { beanMenuExpanded = false },
                sheetState = sheetState
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = CoffeeBeansIcon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = strings.shelfTabLabel,
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        Text(
                            text = "${shelfBeans.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (shelfBeans.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = strings.emptyShelfTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.emptyShelfBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        shelfBeans.forEachIndexed { index, bean ->
                            val isSelected = bean.id == state.selectedBeanId
                            val localizedItem = com.brewledger.app.ui.i18n.BeanLocalizer.localize(bean, strings.language)
                            val storage = BeanStorageState.fromNameOrDefault(bean.storageState)
                            val days = BrewMath.effectiveDaysOffRoast(
                                bean.roastDateEpochMillis,
                                bean.frozenDateEpochMillis,
                                storage
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
                                        else Color.Transparent
                                    )
                                    .clickable {
                                        beanMenuExpanded = false
                                        onSelectBean(bean)
                                    }
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = localizedItem.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                    val meta = buildList {
                                        if (localizedItem.roaster.isNotBlank()) add(localizedItem.roaster)
                                        if (localizedItem.origin.isNotBlank()) add(localizedItem.origin)
                                        if (days != null) {
                                            add(
                                                com.brewledger.app.ui.i18n.BeanLocalizer.roastAgeLabel(
                                                    days,
                                                    storage,
                                                    strings.language
                                                )
                                            )
                                        }
                                    }.joinToString(" • ")
                                    if (meta.isNotBlank()) {
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                bean.remainingGrams?.let { rem ->
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (rem <= 40.0) ExtractionUnderColor.copy(alpha = 0.16f)
                                        else MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Text(
                                            text = BrewMath.formatGrams(rem),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (rem <= 40.0) ExtractionUnderColor
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Spacer(Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (index < shelfBeans.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                beanMenuExpanded = false
                                onNavigateToBeans()
                            }
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = strings.manageShelfCta,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

        // Next-Brew Dial-In Recommendation Banner (Closed-Loop from previous evaluation)
        AnimatedVisibility(visible = nextDialInTip != null && !isFilterActiveMeticulousBrew) {
            nextDialInTip?.let { tip ->
                val diag = TasteDiagnosis.fromKey(tip.diagnosisKey)
                val diagTitle = DialInGuideData.diagnosisTitle(diag, strings.language)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "💡 ${strings.lastDiagnosisPrefix}: $diagTitle",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            if (tip.summaryText.isNotBlank()) {
                                Text(
                                    text = tip.summaryText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            if (!isFilter &&
                                meticulousConfig.isEnabled &&
                                meticulousConfig.baseUrl.isNotBlank() &&
                                com.brewledger.app.meticulous.MeticulousProfilePatcher.hasMachineAdjustableParams(tip)
                            ) {
                                Text(
                                    text = when (strings.language) {
                                        com.brewledger.app.ui.i18n.AppLanguage.FRENCH -> "⚡ Met à jour le profil sur Meticulous"
                                        com.brewledger.app.ui.i18n.AppLanguage.CHINESE -> "⚡ 将同步推送参数至 Meticulous"
                                        com.brewledger.app.ui.i18n.AppLanguage.ENGLISH -> "⚡ Also loads adjusted profile on Meticulous"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = { onApplyNextDialInTip(tip) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = strings.applyTipCta,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(
                            onClick = onDismissNextDialInTip,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = strings.dismissLabel,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        if (meticulousConfig.isEnabled) {
            MeticulousLiveStrip(
                config = meticulousConfig,
                liveState = meticulousLiveState,
                isFilterMode = isFilter,
                isTimerRunning = state.isTimerRunning,
                filterAutoStartArmed = if (isFilter) filterAutoStartArmed else false,
                isLoading = isLoadingMeticulous,
                selectedProfile = selectedProfile,
                shotProfiles = shotProfiles,
                resolvedPourSchedule = resolvedPourSchedule,
                elapsedTimerSeconds = state.timeSeconds,
                targetTempC = state.temperatureCelsius,
                shotPrepActive = meticulousShotPrepActive,
                autoBrewArmed = meticulousAutoBrewArmed,
                onSetAutoBrewArmed = onSetAutoBrewArmed,
                isAtTargetWeight = isAtTargetWeight,
                onSelectProfile = onSelectShotProfile,
                onPullLast = if (isFilter) onPullLastPourOver else onPullLastMeticulousShot,
                onOpenImport = onOpenMeticulousImport,
                onTareScale = onTareMeticulousScale,
                onApplyWeightToDose = onApplyMeasuredWeightToDose,
                onToggleAutoStart = if (isFilter) onToggleFilterAutoStart else ({}),
                onPrepareShot = onPrepareMeticulousShot,
                onPushToBrew = onPushToBrewMeticulous,
                onStopShot = onStopMeticulousShot,
                onCancelShotPrep = onCancelMeticulousShotPrep,
                onWake = onWakeMeticulous
            )
        }

        if (isFilter) {
            // === FILTER MODE (Pour-Over Timer, Core Params & Schedule) ===
            FilterPourTimerHeroCard(
                state = state,
                schedule = resolvedPourSchedule,
                alertSettings = alertSettings,
                onUpdateAlertSettings = onUpdateAlertSettings,
                onEditPourSchedule = onNavigateToPourSchedule,
                onPrimaryAction = {
                    if (isMeticulousConnected && !state.isTimerRunning && !filterAutoStartArmed) {
                        onToggleFilterAutoStart()
                    } else {
                        if (filterAutoStartArmed) onToggleFilterAutoStart()
                        onPrimaryTimerAction()
                    }
                },
                onResetTimer = onResetTimer,
                onUpdateTime = onUpdateTime,
                onUpdateGrindSize = onUpdateGrindSize,
                onStepGrindSize = onStepGrindSize,
                onUpdateTemp = onUpdateTemp,
                onUpdateDose = onUpdateDose,
                onUpdateYield = onUpdateYield,
                onUpdatePourCount = onUpdatePourCount,
                onApplyRatio = onApplyRatio,
                meticulousConnected = isMeticulousConnected,
                meticulousLiveState = meticulousLiveState,
                filterAutoStartArmed = filterAutoStartArmed
            )
        } else {
            // === ESPRESSO MODE ===
            DraggableShotProfileRow(
                shotProfiles = shotProfiles,
                selectedProfileKey = state.selectedProfileKey,
                onSelect = onSelectShotProfile,
                onEdit = { editingProfile = it },
                onAddNew = {
                    val currentRatio = BrewMath.ratio(state.doseGrams, state.yieldGrams)
                        .takeIf { it > 0.5 } ?: 2.0
                    editingProfile = ShotProfileEntity(
                        name = "",
                        description = "",
                        defaultRatio = ((currentRatio * 10.0).toInt() / 10.0),
                        defaultPreInfusionSec = state.preInfusionSeconds,
                        targetMinSec = state.targetMinSec,
                        targetMaxSec = state.targetMaxSec,
                        defaultPressure = state.pressureProfile.name,
                        isBuiltIn = false,
                        sortOrder = shotProfiles.size + 10
                    )
                },
                onReorder = onReorderShotProfiles
            )

            val startableProfile = selectedProfile?.takeIf {
                isMeticulousConnected &&
                    meticulousLiveState.status != MeticulousConnectionStatus.EXTRACTING &&
                    !meticulousShotPrepActive &&
                    !it.meticulousProfileId.isNullOrBlank()
            }
            val machineControlled = meticulousConfig.isEnabled && (
                !selectedProfile?.meticulousProfileId.isNullOrBlank() ||
                    meticulousShotPrepActive ||
                    meticulousLiveState.status == MeticulousConnectionStatus.EXTRACTING
                )
            ShotTimerHeroCard(
                state = state,
                machineControlled = machineControlled,
                targetBloomSec = if (state.isTimerRunning) targetBloomSecForRun else state.preInfusionSeconds,
                isMeticulousEnabled = meticulousConfig.isEnabled,
                meticulousLiveState = meticulousLiveState,
                meticulousShotPrepActive = meticulousShotPrepActive,
                alertSettings = alertSettings,
                onUpdateAlertSettings = onUpdateAlertSettings,
                onPrimaryAction = {
                    if (!state.isTimerRunning && startableProfile != null) {
                        onPrepareMeticulousShot(startableProfile)
                    } else {
                        onPrimaryTimerAction()
                    }
                },
                onStopTimer = onStopTimer,
                onResetTimer = onResetTimer,
                onUpdatePreInfusion = onUpdatePreInfusion,
                onUpdateTime = onUpdateTime,
                onUpdateGrindSize = onUpdateGrindSize,
                onStepGrindSize = onStepGrindSize,
                onUpdateTemp = onUpdateTemp,
                onUpdateDose = onUpdateDose,
                onUpdateYield = onUpdateYield,
                onApplyRatio = onApplyRatio
            )
        }

        editingProfile?.let { profileToEdit ->
            ShotProfileEditorSheet(
                initialProfile = profileToEdit,
                onDismiss = { editingProfile = null },
                onSave = { updated ->
                    onSaveShotProfile(updated, true)
                    editingProfile = null
                },
                onDelete = if (profileToEdit.id != 0L && shotProfiles.size > 1) {
                    {
                        onDeleteShotProfile(profileToEdit)
                        editingProfile = null
                    }
                } else {
                    null
                }
            )
        }

        val isMeticulousProfileSelected = !selectedProfile?.meticulousProfileId.isNullOrBlank()
        val optionsSummary = remember(
            isFilter,
            state.filterDripper,
            state.filterPaper,
            state.pressureProfile,
            state.drinkType,
            state.milkType,
            state.frozenDose,
            state.puckPrepTags,
            isMeticulousProfileSelected,
            strings.language
        ) {
            buildList {
                if (isFilter) {
                    add(state.filterDripper.label)
                    add(state.filterPaper.label)
                } else {
                    if (!isMeticulousProfileSelected) add(state.pressureProfile.label)
                    add(
                        if (state.drinkType.usesMilk && state.milkType != MilkType.NONE) {
                            "${strings.drinkTypeLabel(state.drinkType)} (${strings.milkTypeLabel(state.milkType)})"
                        } else {
                            strings.drinkTypeLabel(state.drinkType)
                        }
                    )
                    if (state.puckPrepTags.isNotEmpty()) {
                        add(state.puckPrepTags.joinToString(" · "))
                    }
                }
                if (state.frozenDose) add(strings.frozenDoseLabel)
            }.joinToString(" • ")
        }

        // Collapsible Brew Options Card (compact 1-line summary by default)
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            border = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { brewOptionsExpanded = !brewOptionsExpanded },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.brewOptionsHeader,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = optionsSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = if (brewOptionsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AnimatedVisibility(visible = brewOptionsExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        if (isFilter) {
                            Text(
                                text = strings.dripperLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterDripper.entries.forEach { dripper ->
                                    FilterChip(
                                        selected = state.filterDripper == dripper,
                                        onClick = { onSelectFilterDripper(dripper) },
                                        label = { Text(dripper.label) }
                                    )
                                }
                            }

                            Text(
                                text = strings.filterPaperLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterPaper.entries.forEach { paper ->
                                    FilterChip(
                                        selected = state.filterPaper == paper,
                                        onClick = { onSelectFilterPaper(paper) },
                                        label = { Text(paper.label) }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = state.frozenDose,
                                    onClick = onToggleFrozenDose,
                                    leadingIcon = {
                                        Icon(Icons.Filled.AcUnit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text(strings.frozenDoseLabel) }
                                )
                            }
                        } else {
                            if (!isMeticulousProfileSelected) {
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
                                    PressureProfile.entries.forEach { profile ->
                                        FilterChip(
                                            selected = state.pressureProfile == profile,
                                            onClick = { onSelectPressureProfile(profile) },
                                            label = { Text(profile.label) }
                                        )
                                    }
                                }
                            }

                            Text(
                                text = strings.drinkStyleLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DrinkType.entries.forEach { drink ->
                                    FilterChip(
                                        selected = state.drinkType == drink,
                                        onClick = { onSelectDrinkType(drink) },
                                        label = { Text(strings.drinkTypeLabel(drink)) }
                                    )
                                }
                            }

                            AnimatedVisibility(visible = state.drinkType.usesMilk) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MilkType.entries.filter { it != MilkType.NONE }.forEach { milk ->
                                        FilterChip(
                                            selected = state.milkType == milk,
                                            onClick = { onSelectMilkType(milk) },
                                            label = { Text(strings.milkTypeLabel(milk)) }
                                        )
                                    }
                                }
                            }

                            Text(
                                text = strings.puckPrepLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = state.frozenDose,
                                    onClick = onToggleFrozenDose,
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.AcUnit,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text(strings.frozenDoseLabel) }
                                )
                                PUCK_PREP_OPTIONS.forEach { tag ->
                                    FilterChip(
                                        selected = tag in state.puckPrepTags,
                                        onClick = { onTogglePuckPrepTag(tag) },
                                        label = { Text(tag) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
} }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrewEvaluationStepContent(
    state: ActiveBrewState,
    selectedBean: CoffeeBeanEntity?,
    selectedDiagnosis: TasteDiagnosis,
    saveNextBrewReminder: Boolean,
    onSaveNextBrewReminderChange: (Boolean) -> Unit,
    computedNextTip: NextDialInTip?,
    aiCurveAnalysis: com.brewledger.app.meticulous.ShotCurveAnalysis? = null,
    isAnalyzingCurve: Boolean = false,
    onClearPendingShotTelemetry: () -> Unit,
    callbacks: BrewTrackerCallbacks
) = with(callbacks) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val isFilter = state.brewMode == BrewMode.FILTER
    var sensoryExpanded by remember { mutableStateOf(false) }
    var technicalExpanded by remember { mutableStateOf(false) }
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                val combined = if (state.tastingNotes.isBlank()) {
                    spoken
                } else {
                    "${state.tastingNotes.trimEnd()} $spoken"
                }
                onUpdateNotes(combined)
            }
        }
    }

        // === STEP 2: EVALUATION ===

        // Non-editable Brew Parameters Reminder Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ),
            border = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = selectedBean?.let {
                        com.brewledger.app.ui.i18n.BeanLocalizer.localizeCoffeeName(it.name, strings.language)
                    } ?: com.brewledger.app.ui.i18n.BeanLocalizer.localizeCoffeeName(
                        state.customCoffeeName,
                        strings.language
                    ).ifBlank { strings.brewSummaryTitle },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val timeDisplay = if (isFilter) BrewMath.formatMinSec(state.timeSeconds) else BrewMath.formatSeconds(state.timeSeconds)
                val ratioDisplay = BrewMath.formatRatio(state.doseGrams, state.yieldGrams)
                Text(
                    text = "${strings.grindLabel} ${state.grindSize} • ${BrewMath.formatGrams(state.doseGrams)} → ${BrewMath.formatGrams(state.yieldGrams)} ($ratioDisplay) • $timeDisplay • ${BrewMath.formatTemp(state.temperatureCelsius)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Final Extraction / Pour-Over Graph (displayed on Evaluation screen)
        state.pendingShotTelemetry?.let { pendingTelemetry ->
            ShotGraphCard(
                telemetry = pendingTelemetry,
                isFilterBrew = isFilter,
                onDismiss = onClearPendingShotTelemetry
            )
        }

        // Automatic On-Device Gemini Nano Shot Curve Analysis (shown only when graph is present & Gemini Nano is available)
        if (isAnalyzingCurve || aiCurveAnalysis != null) {
            AiShotAnalysisCard(
                analysis = aiCurveAnalysis,
                isAnalyzing = isAnalyzingCurve,
                isFilterBrew = isFilter
            )
        }

        // Substance Café Tasting Ritual Banner
        AnimatedVisibility(visible = state.showStirReminder) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = null
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isFilter) strings.filterSwirlRitualTitle else strings.stirRitualTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isFilter) strings.filterSwirlRitualBody else strings.stirRitualBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    IconButton(onClick = onDismissStirReminder, modifier = Modifier.size(28.dp)) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = strings.dismissLabel,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Instant Taste Diagnosis & Mode-Specific Prescription Card (shared DialInGuideData)
        val activePrescription = remember(selectedDiagnosis, state.brewMode, strings.language) {
            DialInGuideData.prescription(selectedDiagnosis, state.brewMode, strings.language)
        }
        val hasAiTip = aiCurveAnalysis != null && !aiCurveAnalysis.verdict.isPositive

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            border = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.extractionAndTasteTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = activePrescription.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = extractionColor(state.extractionLevel),
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // 5 Single-Select Symptom Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TasteDiagnosis.entries.forEach { diag ->
                        val selected = selectedDiagnosis == diag
                        val accent = extractionColor(diag.mappedExtraction)
                        val bgColor by animateColorAsState(
                            targetValue = if (selected) accent.copy(alpha = 0.2f)
                            else MaterialTheme.colorScheme.surfaceContainer,
                            label = "diagnosisBg"
                        )
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectExtraction(diag.mappedExtraction) },
                            shape = RoundedCornerShape(12.dp),
                            color = bgColor,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Text(
                                text = DialInGuideData.diagnosisTitle(diag, strings.language),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                modifier = Modifier.padding(vertical = 9.dp, horizontal = 10.dp)
                            )
                        }
                    }
                }

                // Mode-Specific Substance Café Prescription Card (adjusted by Gemini Nano when available)
                val showAdjustedTip = (selectedDiagnosis != TasteDiagnosis.BALANCED || hasAiTip) &&
                    computedNextTip != null &&
                    computedNextTip.summaryText.isNotBlank()
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selectedDiagnosis == TasteDiagnosis.BALANCED && !hasAiTip) {
                        MaterialTheme.colorScheme.surfaceContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (selectedDiagnosis == TasteDiagnosis.BALANCED && !hasAiTip) MaterialTheme.colorScheme.outlineVariant
                        else MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = activePrescription.symptom,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (selectedDiagnosis != TasteDiagnosis.BALANCED) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            activePrescription.steps.forEach { step ->
                                Text(
                                    text = step,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (showAdjustedTip && computedNextTip != null) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (hasAiTip) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Text(
                                    text = "→ ${computedNextTip.summaryText}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSaveNextBrewReminderChange(!saveNextBrewReminder) },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = saveNextBrewReminder,
                                    onCheckedChange = onSaveNextBrewReminderChange
                                )
                                Text(
                                    text = strings.saveNextBrewReminderLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Favorite & Dialed In Marks
        LedgerMarkRow(
            isFavorite = state.isFavorite,
            isDialedIn = state.isDialedIn,
            onToggleFavorite = onToggleFavorite,
            onToggleDialedIn = onToggleDialedIn
        )

        // Notes Input with Quick-Insert Temperature Tags + Speech-to-Text Mic
        val notesFocusRequester = remember { FocusRequester() }
        var notesFieldValue by remember {
            mutableStateOf(
                TextFieldValue(
                    text = state.tastingNotes,
                    selection = TextRange(state.tastingNotes.length)
                )
            )
        }
        LaunchedEffect(state.tastingNotes) {
            if (state.tastingNotes != notesFieldValue.text) {
                notesFieldValue = TextFieldValue(
                    text = state.tastingNotes,
                    selection = TextRange(state.tastingNotes.length)
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    strings.quickTagHot,
                    strings.quickTagWarm,
                    strings.quickTagCool
                ).forEach { tag ->
                    AssistChip(
                        onClick = {
                            val prefix = if (notesFieldValue.text.isBlank()) "" else "${notesFieldValue.text.trimEnd()}\n"
                            val updated = "$prefix[$tag] "
                            notesFieldValue = TextFieldValue(
                                text = updated,
                                selection = TextRange(updated.length)
                            )
                            onUpdateNotes(updated)
                            notesFocusRequester.requestFocus()
                        },
                        label = {
                            Text(
                                text = "+ $tag",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }
            }
            OutlinedTextField(
                value = notesFieldValue,
                onValueChange = { updated ->
                    notesFieldValue = updated
                    if (updated.text != state.tastingNotes) {
                        onUpdateNotes(updated.text)
                    }
                },
                label = { Text(strings.notesSectionTitle) },
                placeholder = { Text(strings.notesPlaceholder) },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                )
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                putExtra(RecognizerIntent.EXTRA_PROMPT, strings.speakNotesContentDesc)
                            }
                            try {
                                speechLauncher.launch(intent)
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(
                                    context,
                                    "Speech recognition not available on this device",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = strings.speakNotesContentDesc,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(notesFocusRequester)
            )
        }

        // Folded-by-default Card 1: Sensory & Cooling (with live overall average + inline rubric hints)
        val overallAvg = DialInGuideData.averageSensoryScore(
            state.sweetness,
            state.clarity,
            state.acidity,
            state.body
        )
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            border = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { sensoryExpanded = !sensoryExpanded },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = strings.sensoryOptionalHeader,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                            if (overallAvg != null) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = GoldStarColor.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "★ %s %.1f/5",
                                            strings.overallScorePrefix,
                                            overallAvg
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GoldStarColor,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${strings.sweetnessLabel} • ${strings.clarityLabel} • ${strings.acidityLabel} • ${strings.bodyLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = if (sensoryExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null
                    )
                }

                AnimatedVisibility(visible = sensoryExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        SensoryRatingRowWithHint(
                            dimension = SensoryDimension.SWEETNESS,
                            label = strings.sweetnessLabel,
                            value = state.sweetness,
                            onSelect = { onSetSensoryScore("sweetness", it) }
                        )
                        SensoryRatingRowWithHint(
                            dimension = SensoryDimension.CLARITY,
                            label = strings.clarityLabel,
                            value = state.clarity,
                            onSelect = { onSetSensoryScore("clarity", it) }
                        )
                        SensoryRatingRowWithHint(
                            dimension = SensoryDimension.ACIDITY,
                            label = strings.acidityLabel,
                            value = state.acidity,
                            onSelect = { onSetSensoryScore("acidity", it) }
                        )
                        SensoryRatingRowWithHint(
                            dimension = SensoryDimension.BODY,
                            label = strings.bodyLabel,
                            value = state.body,
                            onSelect = { onSetSensoryScore("body", it) }
                        )

                        OutlinedTextField(
                            value = state.dryAromaNotes,
                            onValueChange = onUpdateDryAroma,
                            label = { Text(strings.dryAromaLabel) },
                            placeholder = { Text(strings.dryAromaPlaceholder) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Folded-by-default Card 2: Technical Data (TDS & EY%)
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            border = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { technicalExpanded = !technicalExpanded },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.technicalOptionalHeader,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = state.computedEyPercent?.let {
                                "TDS ${state.tdsInput}% • EY ${String.format(Locale.US, "%.1f%%", it)}"
                            } ?: "${strings.tdsInputLabel} • ${strings.extractionYieldLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = if (technicalExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null
                    )
                }

                AnimatedVisibility(visible = technicalExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = state.tdsInput,
                                onValueChange = onUpdateTds,
                                label = { Text("TDS %") },
                                placeholder = { Text(if (isFilter) "e.g., 1.35" else "e.g., 8.5") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = strings.extractionYieldLabel.uppercase(Locale.ROOT),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = state.computedEyPercent?.let {
                                            String.format(Locale.US, "%.1f%%", it)
                                        } ?: "—",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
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

@Composable
private fun LedgerMarkRow(
    isFavorite: Boolean,
    isDialedIn: Boolean,
    onToggleFavorite: () -> Unit,
    onToggleDialedIn: () -> Unit
) {
    val strings = LocalStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = isFavorite,
            onClick = onToggleFavorite,
            leadingIcon = {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = null,
                    tint = if (isFavorite) GoldStarColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            },
            label = { Text(strings.favoriteLabel) },
            modifier = Modifier.weight(1f)
        )
        FilterChip(
            selected = isDialedIn,
            onClick = onToggleDialedIn,
            leadingIcon = {
                Icon(
                    imageVector = if (isDialedIn) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = if (isDialedIn) DialedInGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            },
            label = { Text(strings.dialedInLabel) },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = DialedInGreen.copy(alpha = 0.16f)
            ),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TimerAlertControlsRow(
    isTimerRunning: Boolean,
    alertSettings: AlertSettings,
    onUpdateAlertSettings: (AlertSettings) -> Unit
) {
    val strings = LocalStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AlertTogglePill(
            enabled = alertSettings.hapticEnabled,
            icon = Icons.Filled.Vibration,
            label = strings.alertHapticLabel,
            onClick = { onUpdateAlertSettings(alertSettings.copy(hapticEnabled = !alertSettings.hapticEnabled)) }
        )
        AlertTogglePill(
            enabled = alertSettings.soundEnabled,
            icon = if (alertSettings.soundEnabled) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
            label = strings.alertSoundLabel,
            onClick = { onUpdateAlertSettings(alertSettings.copy(soundEnabled = !alertSettings.soundEnabled)) }
        )
        AlertTogglePill(
            enabled = alertSettings.voiceEnabled,
            icon = if (alertSettings.voiceEnabled) Icons.Filled.RecordVoiceOver else Icons.Filled.VoiceOverOff,
            label = strings.alertVoiceLabel,
            onClick = { onUpdateAlertSettings(alertSettings.copy(voiceEnabled = !alertSettings.voiceEnabled)) }
        )
    }
}

@Composable
private fun AlertTogglePill(
    enabled: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (enabled) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                fontWeight = if (enabled) FontWeight.SemiBold else FontWeight.Normal,
                color = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FilterPourTimerHeroCard(
    state: ActiveBrewState,
    schedule: List<PourStep>,
    alertSettings: AlertSettings,
    onUpdateAlertSettings: (AlertSettings) -> Unit,
    onEditPourSchedule: () -> Unit,
    onPrimaryAction: () -> Unit,
    onResetTimer: () -> Unit,
    onUpdateTime: (Double) -> Unit,
    onUpdateGrindSize: (String) -> Unit,
    onStepGrindSize: (Double) -> Unit,
    onUpdateTemp: (Double) -> Unit,
    onUpdateDose: (Double) -> Unit,
    onUpdateYield: (Double) -> Unit,
    onUpdatePourCount: (Int) -> Unit,
    onApplyRatio: (Double) -> Unit,
    meticulousConnected: Boolean = false,
    meticulousLiveState: MeticulousLiveState = MeticulousLiveState(),
    filterAutoStartArmed: Boolean = false
) {
    val strings = LocalStrings.current
    val elapsedSec = state.timeSeconds
    val inTargetWindow = elapsedSec in 175.0..200.0
    val ringTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val ringProgressColor = if (inTargetWindow) DialedInGreen else MaterialTheme.colorScheme.secondary
    val progress = (elapsedSec / 195.0).toFloat().coerceIn(0f, 1f)

    val activeStepIndex = if (state.isTimerRunning || state.timerPhase == TimerPhase.DONE) {
        schedule.indexOfLast { elapsedSec >= it.startSeconds }.coerceAtLeast(0)
    } else {
        -1
    }
    val activeStepTargetG = schedule.getOrNull(activeStepIndex)?.targetGrams
    val nextStep = if (state.isTimerRunning) {
        schedule.firstOrNull { it.startSeconds > elapsedSec }
    } else {
        null
    }

    if (meticulousConnected && state.isTimerRunning) {
        // === OPTION B2: ULTRA-MINIMAL KETTLE MODE ===
        // Scale & current pour target live exclusively in MeticulousLiveStrip above.
        // Here we show only: subtle elapsed + alert/reset, hero next-pour countdown, and 3-step window.
        val windowStart = when {
            schedule.size <= 3 -> 0
            activeStepIndex <= 0 -> 0
            activeStepIndex >= schedule.lastIndex -> (schedule.size - 3).coerceAtLeast(0)
            else -> activeStepIndex - 1
        }
        val windowSteps = schedule.subList(
            windowStart,
            (windowStart + 3).coerceAtMost(schedule.size)
        )

        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ),
            border = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Subtle top bar: elapsed time + single alert toggle + reset
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = BrewMath.formatMinSec(elapsedSec),
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val anyAlertOn = alertSettings.soundEnabled || alertSettings.voiceEnabled || alertSettings.hapticEnabled
                        FilledTonalIconButton(
                            onClick = {
                                val next = !anyAlertOn
                                onUpdateAlertSettings(
                                    alertSettings.copy(
                                        soundEnabled = next,
                                        hapticEnabled = next,
                                        voiceEnabled = if (next) alertSettings.voiceEnabled else false
                                    )
                                )
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = if (anyAlertOn) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                                contentDescription = "Toggle alerts",
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        FilledTonalIconButton(
                            onClick = onResetTimer,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = strings.resetLabel,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }

                // Hero Next-Pour Countdown Card (no timestamp, just countdown + target + delta)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (nextStep != null) {
                            val inSec = kotlin.math.ceil(nextStep.startSeconds - elapsedSec).toInt().coerceAtLeast(0)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${strings.nextStagePrefix.uppercase(Locale.ROOT)} · P${nextStep.number} (${nextStep.targetGrams}g)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f)
                                )
                                Text(
                                    text = "${strings.countdownInPrefix} ${inSec}s",
                                    style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Text(
                                text = "+${nextStep.deltaGrams}g",
                                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "DRAWDOWN",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = BrewMath.formatMinSec(elapsedSec),
                                    style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Text(
                                text = BrewMath.formatGrams(state.yieldGrams),
                                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                // 3-Step Sliding Window (Done / Current / Next)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = null
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        windowSteps.forEach { step ->
                            val idx = schedule.indexOf(step)
                            val isCurrent = idx == activeStepIndex
                            val isDone = activeStepIndex > idx
                            val prefix = when {
                                isDone -> "✓"
                                isCurrent -> "▶"
                                else -> "•"
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isCurrent) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
                                else Color.Transparent,
                                border = if (isCurrent) BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary) else null,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = if (isCurrent) 8.dp else 5.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "$prefix P${step.number}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                        color = when {
                                            isCurrent -> MaterialTheme.colorScheme.onSecondaryContainer
                                            isDone -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    Text(
                                        text = com.brewledger.app.ui.i18n.BeanLocalizer.localizePourNote(
                                            step.note,
                                            strings.language
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isCurrent) MaterialTheme.colorScheme.onSecondaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 8.dp)
                                    )
                                    Text(
                                        text = "${step.targetGrams}g",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCurrent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TimerAlertControlsRow(
                isTimerRunning = state.isTimerRunning,
                alertSettings = alertSettings,
                onUpdateAlertSettings = onUpdateAlertSettings
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier.size(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 9.dp.toPx()
                        drawArc(
                            color = ringTrackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = ringProgressColor,
                            startAngle = -90f,
                            sweepAngle = 360f * progress,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = BrewMath.formatMinSec(elapsedSec),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (state.isTimerRunning) "BREWING" else "TARGET 3:00–3:15",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.isTimerRunning) ringProgressColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 10.sp
                        )
                    }
                }

                Spacer(Modifier.width(14.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = strings.ratioLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = BrewMath.formatRatio(state.doseGrams, state.yieldGrams),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = strings.poursLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${schedule.size}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val startBrewLabel = when (strings.language) {
                            com.brewledger.app.ui.i18n.AppLanguage.FRENCH -> "Lancer"
                            com.brewledger.app.ui.i18n.AppLanguage.CHINESE -> "开始冲煮"
                            else -> "Start Brew"
                        }
                        val armedPourLabel = when (strings.language) {
                            com.brewledger.app.ui.i18n.AppLanguage.FRENCH -> "Prêt · Versez"
                            com.brewledger.app.ui.i18n.AppLanguage.CHINESE -> "已就绪 · 注水开始"
                            else -> "Ready · Pour"
                        }
                        Button(
                            onClick = onPrimaryAction,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 10.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = when {
                                    state.isTimerRunning -> MaterialTheme.colorScheme.tertiary
                                    filterAutoStartArmed -> ExtractionUnderColor
                                    else -> MaterialTheme.colorScheme.primary
                                }
                            )
                        ) {
                            Icon(
                                imageVector = if (state.isTimerRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = when {
                                    state.isTimerRunning -> strings.finishBrew
                                    filterAutoStartArmed -> armedPourLabel
                                    else -> startBrewLabel
                                },
                                maxLines = 1
                            )
                        }

                        FilledTonalIconButton(
                            onClick = onResetTimer,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = strings.resetLabel,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (nextStep != null) {
                        val inSec = kotlin.math.ceil(nextStep.startSeconds - elapsedSec).toInt().coerceAtLeast(0)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "${strings.nextStagePrefix} ${BrewMath.formatMinSec(nextStep.startSeconds.toDouble())} · ${strings.countdownInPrefix} ${inSec}s (${nextStep.targetGrams}g)",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Live Pour Schedule Card with Edit shortcut to Equipment section
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = null
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${strings.pourScheduleTitle.uppercase(Locale.ROOT)} (${BrewMath.formatGrams(state.doseGrams)} → ${BrewMath.formatGrams(state.yieldGrams)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onEditPourSchedule)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = strings.editScheduleCta,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = strings.editScheduleCta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    schedule.forEachIndexed { idx, step ->
                        val isCurrent = idx == activeStepIndex
                        val isDone = activeStepIndex > idx
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isCurrent) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)
                            else Color.Transparent,
                            border = if (isCurrent) BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary) else null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "P${step.number} • ${BrewMath.formatMinSec(step.startSeconds.toDouble())}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                    color = when {
                                        isCurrent -> MaterialTheme.colorScheme.onSecondaryContainer
                                        isDone -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    text = com.brewledger.app.ui.i18n.BeanLocalizer.localizePourNote(
                                        step.note,
                                        strings.language
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isCurrent) MaterialTheme.colorScheme.onSecondaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 8.dp)
                                )
                                Text(
                                    text = "${step.targetGrams}g (+${step.deltaGrams}g)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCurrent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallStepChip("-5s") { onUpdateTime(state.timeSeconds - 5.0) }
                    SmallStepChip("+5s") { onUpdateTime(state.timeSeconds + 5.0) }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

            BrewCoreParametersSection(
                state = state,
                isFilter = true,
                onUpdateGrindSize = onUpdateGrindSize,
                onStepGrindSize = onStepGrindSize,
                onUpdateTemp = onUpdateTemp,
                onUpdateDose = onUpdateDose,
                onUpdateYield = onUpdateYield,
                onUpdatePourCount = onUpdatePourCount,
                onApplyRatio = onApplyRatio
            )
        }
    }
}

@Composable
private fun SensoryRatingRowWithHint(
    @Suppress("UNUSED_PARAMETER") dimension: SensoryDimension,
    label: String,
    value: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.width(84.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..5).forEach { score ->
                val selected = value >= score
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelect(score) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = score.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShotTimerHeroCard(
    state: ActiveBrewState,
    targetBloomSec: Double,
    isMeticulousEnabled: Boolean,
    meticulousLiveState: MeticulousLiveState,
    meticulousShotPrepActive: Boolean,
    alertSettings: AlertSettings,
    onUpdateAlertSettings: (AlertSettings) -> Unit,
    onPrimaryAction: () -> Unit,
    onStopTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onUpdatePreInfusion: (Double) -> Unit,
    onUpdateTime: (Double) -> Unit,
    onUpdateGrindSize: (String) -> Unit,
    onStepGrindSize: (Double) -> Unit,
    onUpdateTemp: (Double) -> Unit,
    onUpdateDose: (Double) -> Unit,
    onUpdateYield: (Double) -> Unit,
    onApplyRatio: (Double) -> Unit,
    machineControlled: Boolean = false
) {
    val strings = LocalStrings.current
    val ringTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    val isMeticulousExtracting = meticulousLiveState.status == MeticulousConnectionStatus.EXTRACTING
    val isMeticulousConnected = meticulousLiveState.status == MeticulousConnectionStatus.CONNECTED || isMeticulousExtracting
    val machineStateLower = meticulousLiveState.machineState.lowercase(Locale.ROOT)
    val stageNameLower = meticulousLiveState.stageName.lowercase(Locale.ROOT)
    val effectiveTargetTempC = meticulousLiveState.targetTempC ?: state.temperatureCelsius
    val isMeticulousHeating = isMeticulousConnected && !isMeticulousExtracting && (
        machineStateLower.contains("heat") ||
            machineStateLower.contains("preheat") ||
            machineStateLower.contains("warm") ||
            stageNameLower.contains("heat") ||
            stageNameLower.contains("preheat") ||
            stageNameLower.contains("warm") ||
            (meticulousShotPrepActive && effectiveTargetTempC > 0.0 &&
                meticulousLiveState.temperatureC > 1.0 &&
                meticulousLiveState.temperatureC < effectiveTargetTempC - 1.5)
        )
    val isMeticulousReady = isMeticulousConnected && !isMeticulousExtracting && !isMeticulousHeating && (
        stageNameLower.contains("click to start") ||
            stageNameLower.contains("ready") ||
            machineStateLower.contains("click to start") ||
            machineStateLower.contains("ready") ||
            (meticulousShotPrepActive && meticulousLiveState.temperatureC > 1.0)
        )
    val isMeticulousBlooming = isMeticulousExtracting && (
        stageNameLower.contains("bloom") ||
            stageNameLower.contains("pre") ||
            stageNameLower.contains("infus") ||
            stageNameLower.contains("soak") ||
            stageNameLower.contains("wet") ||
            (targetBloomSec > 0.0 &&
                meticulousLiveState.elapsedSeconds <= targetBloomSec &&
                meticulousLiveState.weightGrams < 1.5)
        )

    val displayTimeSeconds = if (isMeticulousExtracting) {
        meticulousLiveState.elapsedSeconds
    } else {
        state.timeSeconds
    }
    val displayYieldGrams = if (isMeticulousExtracting && meticulousLiveState.weightGrams > 0.1) {
        meticulousLiveState.weightGrams
    } else {
        state.yieldGrams
    }
    val inTargetWindow = displayTimeSeconds in state.targetMinSec..state.targetMaxSec

    val ringProgressColor = when {
        isMeticulousHeating -> ExtractionUnderColor
        isMeticulousReady -> DialedInGreen
        isMeticulousBlooming -> MaterialTheme.colorScheme.tertiary
        isMeticulousExtracting && inTargetWindow -> DialedInGreen
        isMeticulousExtracting -> MaterialTheme.colorScheme.secondary
        state.timerPhase == TimerPhase.PRE_INFUSION -> MaterialTheme.colorScheme.tertiary
        inTargetWindow -> DialedInGreen
        else -> MaterialTheme.colorScheme.secondary
    }

    val progress = when {
        isMeticulousHeating -> {
            if (effectiveTargetTempC > 25.0 && meticulousLiveState.temperatureC > 1.0) {
                ((meticulousLiveState.temperatureC - 25.0) / (effectiveTargetTempC - 25.0))
                    .toFloat()
                    .coerceIn(0.06f, 0.96f)
            } else {
                0.25f
            }
        }
        isMeticulousReady -> 1f
        else -> (displayTimeSeconds / 60.0).toFloat().coerceIn(0f, 1f)
    }

    val flowRate = when {
        isMeticulousExtracting -> {
            if (meticulousLiveState.flowMlPerSec > 0.01) {
                meticulousLiveState.flowMlPerSec
            } else {
                BrewMath.flowRateGramsPerSec(meticulousLiveState.weightGrams, displayTimeSeconds)
            }
        }
        else -> BrewMath.flowRateGramsPerSec(state.yieldGrams, state.timeSeconds)
    }

    val isLiveActive = isMeticulousHeating || isMeticulousReady || isMeticulousExtracting || state.isTimerRunning

    // Track when a shot finishes so we can show a discreet "time since brew" (m:ss) cooldown counter
    var wasExtracting by remember { mutableStateOf(false) }
    var shotFinishedAtMillis by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Long?>(null) }
    var elapsedSinceBrewSec by remember { mutableStateOf(0L) }

    LaunchedEffect(isMeticulousExtracting, state.timerPhase) {
        if (isMeticulousExtracting || state.isTimerRunning) {
            shotFinishedAtMillis = null
            elapsedSinceBrewSec = 0L
        } else if (wasExtracting || (state.timerPhase == TimerPhase.DONE && shotFinishedAtMillis == null && state.timeSeconds > 0.0)) {
            shotFinishedAtMillis = System.currentTimeMillis()
            elapsedSinceBrewSec = 0L
        }
        wasExtracting = isMeticulousExtracting
    }

    LaunchedEffect(shotFinishedAtMillis) {
        val finishedAt = shotFinishedAtMillis ?: return@LaunchedEffect
        while (true) {
            elapsedSinceBrewSec = ((System.currentTimeMillis() - finishedAt) / 1000L).coerceAtLeast(0L)
            kotlinx.coroutines.delay(1000L)
        }
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TimerAlertControlsRow(
                isTimerRunning = state.isTimerRunning || isMeticulousExtracting,
                alertSettings = alertSettings,
                onUpdateAlertSettings = onUpdateAlertSettings
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier.size(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 9.dp.toPx()
                        drawArc(
                            color = ringTrackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = ringProgressColor,
                            startAngle = -90f,
                            sweepAngle = 360f * progress,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        Text(
                            text = when {
                                (isMeticulousHeating || isMeticulousReady) && meticulousLiveState.temperatureC > 1.0 ->
                                    String.format(Locale.US, "%.1f°C", meticulousLiveState.temperatureC)
                                else ->
                                    String.format(Locale.US, "%.1fs", displayTimeSeconds)
                            },
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = when {
                                isMeticulousHeating -> strings.meticulousHeatingPrefix.uppercase(Locale.ROOT)
                                isMeticulousReady -> strings.meticulousReadyCheck
                                isMeticulousExtracting -> meticulousLiveState.stageName
                                    .ifBlank { if (isMeticulousBlooming) "BLOOMING" else "EXTRACTING" }
                                state.timerPhase == TimerPhase.IDLE ->
                                    "${strings.bloomLabel} ${BrewMath.formatSeconds(state.preInfusionSeconds)}"
                                state.timerPhase == TimerPhase.PRE_INFUSION -> "BLOOMING"
                                state.timerPhase == TimerPhase.EXTRACTING -> "EXTRACTING"
                                else -> "PI ${BrewMath.formatSeconds(state.preInfusionSeconds)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isLiveActive) FontWeight.Bold else FontWeight.Medium,
                            color = if (isLiveActive) ringProgressColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(14.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = strings.ratioLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = BrewMath.formatRatioDetailed(state.doseGrams, displayYieldGrams),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = strings.statFlow,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (flowRate > 0.0) String.format(Locale.US, "%.1f g/s", flowRate) else "—",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isMeticulousExtracting) ringProgressColor else MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    val isMeticulousLiveSession = isMeticulousEnabled &&
                        (isMeticulousHeating || isMeticulousReady || isMeticulousExtracting)
                    if (isMeticulousLiveSession) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isMeticulousExtracting) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, ringProgressColor.copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "%.1f bar · %.1fg",
                                            meticulousLiveState.pressureBar,
                                            meticulousLiveState.weightGrams
                                        ),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            } else if (isMeticulousHeating && effectiveTargetTempC > 0.0) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ExtractionUnderColor.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, ExtractionUnderColor.copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "%.0f°C → %.0f°C",
                                            meticulousLiveState.temperatureC,
                                            effectiveTargetTempC
                                        ),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.SemiBold,
                                        color = ExtractionUnderColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            } else if (shotFinishedAtMillis != null) {
                                val mins = elapsedSinceBrewSec / 60L
                                val secs = elapsedSinceBrewSec % 60L
                                Text(
                                    text = String.format(Locale.US, "%s %d:%02d", strings.sinceBrewPrefix, mins, secs),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            } else {
                                Spacer(Modifier.width(1.dp))
                            }

                            FilledTonalButton(
                                onClick = {
                                    shotFinishedAtMillis = null
                                    elapsedSinceBrewSec = 0L
                                    onResetTimer()
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = strings.resetLabel,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = strings.resetLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = onPrimaryAction,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(vertical = 10.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = when (state.timerPhase) {
                                        TimerPhase.PRE_INFUSION -> MaterialTheme.colorScheme.secondary
                                        TimerPhase.EXTRACTING -> MaterialTheme.colorScheme.tertiary
                                        else -> MaterialTheme.colorScheme.primary
                                    }
                                )
                            ) {
                                Icon(
                                    imageVector = when (state.timerPhase) {
                                        TimerPhase.PRE_INFUSION -> Icons.Filled.WaterDrop
                                        TimerPhase.EXTRACTING -> Icons.Filled.Stop
                                        else -> Icons.Filled.PlayArrow
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                val startBrewLabel = when (strings.language) {
                                    com.brewledger.app.ui.i18n.AppLanguage.FRENCH -> "Lancer"
                                    com.brewledger.app.ui.i18n.AppLanguage.CHINESE -> "开始萃取"
                                    else -> "Start Brew"
                                }
                                Text(
                                    text = when (state.timerPhase) {
                                        TimerPhase.PRE_INFUSION -> "1st Drop"
                                        TimerPhase.EXTRACTING -> strings.finishShot
                                        else -> startBrewLabel
                                    },
                                    maxLines = 1
                                )
                            }

                            if (state.timerPhase == TimerPhase.PRE_INFUSION) {
                                FilledTonalIconButton(
                                    onClick = onStopTimer,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Stop,
                                        contentDescription = strings.finishShot,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                FilledTonalIconButton(
                                    onClick = {
                                        shotFinishedAtMillis = null
                                        elapsedSinceBrewSec = 0L
                                        onResetTimer()
                                    },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = strings.resetLabel,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        if (shotFinishedAtMillis != null && !state.isTimerRunning) {
                            val mins = elapsedSinceBrewSec / 60L
                            val secs = elapsedSinceBrewSec % 60L
                            Text(
                                text = String.format(Locale.US, "%s %d:%02d", strings.sinceBrewPrefix, mins, secs),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if ((state.timerPhase == TimerPhase.PRE_INFUSION || isMeticulousBlooming) &&
                        targetBloomSec > displayTimeSeconds
                    ) {
                        val rem = kotlin.math.ceil(targetBloomSec - displayTimeSeconds).toInt().coerceAtLeast(0)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "${strings.bloomEndsInPrefix} ${rem}s",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Bloom / total / temp / yield are driven by the Meticulous profile: manual mode only.
            if (!machineControlled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${strings.bloomLabel} ${BrewMath.formatSeconds(state.preInfusionSeconds)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SmallStepChip("-1s") { onUpdatePreInfusion(state.preInfusionSeconds - 1.0) }
                        SmallStepChip("+1s") { onUpdatePreInfusion(state.preInfusionSeconds + 1.0) }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.statTotal,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SmallStepChip("-1s") { onUpdateTime(state.timeSeconds - 1.0) }
                        SmallStepChip("+1s") { onUpdateTime(state.timeSeconds + 1.0) }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

            BrewCoreParametersSection(
                state = state,
                isFilter = false,
                onUpdateGrindSize = onUpdateGrindSize,
                onStepGrindSize = onStepGrindSize,
                onUpdateTemp = onUpdateTemp,
                onUpdateDose = onUpdateDose,
                onUpdateYield = onUpdateYield,
                onUpdatePourCount = {},
                onApplyRatio = onApplyRatio,
                machineControlled = machineControlled
            )
        }
    }
}

@Composable
private fun BrewCoreParametersSection(
    state: ActiveBrewState,
    isFilter: Boolean,
    onUpdateGrindSize: (String) -> Unit,
    onStepGrindSize: (Double) -> Unit,
    onUpdateTemp: (Double) -> Unit,
    onUpdateDose: (Double) -> Unit,
    onUpdateYield: (Double) -> Unit,
    onUpdatePourCount: (Int) -> Unit,
    onApplyRatio: (Double) -> Unit,
    machineControlled: Boolean = false
) {
    val strings = LocalStrings.current
    if (machineControlled) {
        // Meticulous profile owns temperature, yield and timing: only grind & dose stay adjustable.
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GrindStepperCard(
                    grindSize = state.grindSize,
                    onValueChange = onUpdateGrindSize,
                    onStep = onStepGrindSize,
                    modifier = Modifier.weight(1f)
                )
                NumericStepperCard(
                    label = strings.doseLabel,
                    valueText = BrewMath.formatGrams(state.doseGrams),
                    onDecrement = { onUpdateDose(state.doseGrams - 0.5) },
                    onIncrement = { onUpdateDose(state.doseGrams + 0.5) },
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = when (strings.language) {
                    com.brewledger.app.ui.i18n.AppLanguage.FRENCH -> "Température, rendement et temps : gérés par le profil Meticulous"
                    com.brewledger.app.ui.i18n.AppLanguage.CHINESE -> "温度、出液量与时间由 Meticulous 配置文件控制"
                    else -> "Temp, yield & timing set by the Meticulous profile"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GrindStepperCard(
                grindSize = state.grindSize,
                onValueChange = onUpdateGrindSize,
                onStep = onStepGrindSize,
                modifier = Modifier.weight(1f)
            )
            NumericStepperCard(
                label = strings.tempLabel,
                valueText = BrewMath.formatTemp(state.temperatureCelsius),
                onDecrement = { onUpdateTemp(state.temperatureCelsius - 0.5) },
                onIncrement = { onUpdateTemp(state.temperatureCelsius + 0.5) },
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NumericStepperCard(
                label = strings.doseLabel,
                valueText = BrewMath.formatGrams(state.doseGrams),
                onDecrement = { onUpdateDose(state.doseGrams - 0.5) },
                onIncrement = { onUpdateDose(state.doseGrams + 0.5) },
                modifier = Modifier.weight(1f)
            )
            NumericStepperCard(
                label = if (isFilter) strings.waterLabel else strings.yieldLabel,
                valueText = BrewMath.formatGrams(state.yieldGrams),
                onDecrement = { onUpdateYield(state.yieldGrams - if (isFilter) 10.0 else 1.0) },
                onIncrement = { onUpdateYield(state.yieldGrams + if (isFilter) 10.0 else 1.0) },
                modifier = Modifier.weight(1f)
            )
        }

        if (isFilter) {
            NumericStepperCard(
                label = strings.poursLabel,
                valueText = "${state.pourCount}",
                onDecrement = { onUpdatePourCount(state.pourCount - 1) },
                onIncrement = { onUpdatePourCount(state.pourCount + 1) },
                modifier = Modifier.fillMaxWidth()
            )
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
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 2.dp)
            )
            val currentRatio = BrewMath.ratio(state.doseGrams, state.yieldGrams)
            val ratioPresets = if (isFilter) {
                listOf(
                    15.0 to "1:15",
                    16.0 to "1:16",
                    (200.0 / 12.0) to "1:16.7",
                    17.0 to "1:17",
                    18.0 to "1:18"
                )
            } else {
                listOf(
                    1.5 to "1:1.5",
                    2.0 to "1:2",
                    2.5 to "1:2.5",
                    2.7 to "1:2.7",
                    3.0 to "1:3",
                    4.0 to "1:4"
                )
            }
            ratioPresets.forEach { (target, label) ->
                val isSelected = kotlin.math.abs(currentRatio - target) < if (isFilter) 0.25 else 0.08
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)) else null,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onApplyRatio(target) }
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SmallStepChip(label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun NumericStepperCard(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledIconButton(
                    onClick = onDecrement,
                    modifier = Modifier.size(36.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "Decrease $label", modifier = Modifier.size(14.dp))
                }
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.Bold
                )
                FilledIconButton(
                    onClick = onIncrement,
                    modifier = Modifier.size(36.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Increase $label", modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

@Composable
private fun GrindStepperCard(
    grindSize: String,
    onValueChange: (String) -> Unit,
    onStep: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val isNumeric = grindSize.toDoubleOrNull() != null
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = strings.grindLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledIconButton(
                    onClick = { onStep(-0.5) },
                    enabled = isNumeric,
                    modifier = Modifier.size(36.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "Finer grind", modifier = Modifier.size(14.dp))
                }

                BasicTextField(
                    value = grindSize,
                    onValueChange = { raw ->
                        val cleaned = raw.replace(',', '.').filter { it.isDigit() || it == '.' }
                        if (cleaned.count { it == '.' } <= 1 && cleaned.length <= 6) {
                            onValueChange(cleaned)
                        }
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        fontSize = 17.sp
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.width(62.dp)
                )

                FilledIconButton(
                    onClick = { onStep(0.5) },
                    enabled = isNumeric,
                    modifier = Modifier.size(36.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Coarser grind", modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

fun extractionColor(level: ExtractionLevel): Color = when (level) {
    ExtractionLevel.UNDER, ExtractionLevel.SLIGHTLY_UNDER -> ExtractionUnderColor
    ExtractionLevel.BALANCED -> ExtractionBalancedColor
    ExtractionLevel.SLIGHTLY_OVER, ExtractionLevel.OVER -> ExtractionOverColor
}

@Composable
private fun DraggableShotProfileRow(
    shotProfiles: List<ShotProfileEntity>,
    selectedProfileKey: String,
    onSelect: (ShotProfileEntity) -> Unit,
    onEdit: (ShotProfileEntity) -> Unit,
    onAddNew: () -> Unit,
    onReorder: (List<Long>) -> Unit
) {
    val listState = rememberLazyListState()
    val haptics = LocalHapticFeedback.current
    var localProfiles by remember { mutableStateOf(shotProfiles) }
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragOffsetX by remember { mutableStateOf(0f) }

    LaunchedEffect(shotProfiles, draggingId) {
        if (draggingId == null) {
            localProfiles = shotProfiles
        }
    }

    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(localProfiles, key = { it.id }) { profile ->
            val isSelected = selectedProfileKey == profile.profileKey
            val isDragging = draggingId == profile.id

            Box(
                modifier = Modifier
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer {
                        translationX = if (isDragging) dragOffsetX else 0f
                        scaleX = if (isDragging) 1.06f else 1f
                        scaleY = if (isDragging) 1.06f else 1f
                        shadowElevation = if (isDragging) 10f else 0f
                    }
                    .pointerInput(profile.id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                draggingId = profile.id
                                dragOffsetX = 0f
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetX += dragAmount.x
                                val list = localProfiles
                                val fromIdx = list.indexOfFirst { it.id == profile.id }
                                if (fromIdx == -1) return@detectDragGesturesAfterLongPress
                                val visible = listState.layoutInfo.visibleItemsInfo
                                val currentItem = visible.firstOrNull { it.key == profile.id }
                                    ?: return@detectDragGesturesAfterLongPress
                                val draggedCenter = currentItem.offset + currentItem.size / 2f + dragOffsetX

                                if (dragAmount.x > 0f && fromIdx + 1 < list.size) {
                                    val nextKey = list[fromIdx + 1].id
                                    val nextItem = visible.firstOrNull { it.key == nextKey }
                                    if (nextItem != null && draggedCenter > nextItem.offset + nextItem.size / 2f) {
                                        val mutable = list.toMutableList()
                                        val moved = mutable.removeAt(fromIdx)
                                        mutable.add(fromIdx + 1, moved)
                                        localProfiles = mutable
                                        dragOffsetX -= (nextItem.offset - currentItem.offset)
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                } else if (dragAmount.x < 0f && fromIdx - 1 >= 0) {
                                    val prevKey = list[fromIdx - 1].id
                                    val prevItem = visible.firstOrNull { it.key == prevKey }
                                    if (prevItem != null && draggedCenter < prevItem.offset + prevItem.size / 2f) {
                                        val mutable = list.toMutableList()
                                        val moved = mutable.removeAt(fromIdx)
                                        mutable.add(fromIdx - 1, moved)
                                        localProfiles = mutable
                                        dragOffsetX += (currentItem.offset - prevItem.offset)
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            },
                            onDragEnd = {
                                val orderedIds = localProfiles.map { it.id }
                                draggingId = null
                                dragOffsetX = 0f
                                onReorder(orderedIds)
                            },
                            onDragCancel = {
                                localProfiles = shotProfiles
                                draggingId = null
                                dragOffsetX = 0f
                            }
                        )
                    }
            ) {
                val isMeticulousProfile = !profile.meticulousProfileId.isNullOrBlank()
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        if (draggingId == null) {
                            if (isSelected) {
                                onEdit(profile)
                            } else {
                                onSelect(profile)
                            }
                        }
                    },
                    leadingIcon = if (isMeticulousProfile) {
                        {
                            Surface(
                                shape = CircleShape,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                                modifier = Modifier.size(18.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = MeticulousLogoIcon,
                                        contentDescription = "Meticulous profile",
                                        tint = if (isSelected) {
                                            MaterialTheme.colorScheme.onSecondary
                                        } else {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        },
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        null
                    },
                    label = { Text(profile.name, style = MaterialTheme.typography.labelMedium) },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit ${profile.name}",
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    } else {
                        null
                    }
                )
            }
        }

        item(key = "add_new_profile") {
            FilterChip(
                selected = false,
                onClick = onAddNew,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Add custom profile",
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text("New", style = MaterialTheme.typography.labelMedium) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShotProfileEditorSheet(
    initialProfile: ShotProfileEntity,
    onDismiss: () -> Unit,
    onSave: (ShotProfileEntity) -> Unit,
    onDelete: (() -> Unit)?
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNew = initialProfile.id == 0L

    var name by remember(initialProfile.id) { mutableStateOf(initialProfile.name) }
    var description by remember(initialProfile.id) { mutableStateOf(initialProfile.description) }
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
                Text(
                    text = if (isNew) "New Espresso Profile" else "Edit Profile",
                    style = MaterialTheme.typography.headlineSmall
                )
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Delete profile",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Profile Name *") },
                placeholder = { Text("e.g., Slayer 1:2.5, Allongé, Soup Shot") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Short Note") },
                placeholder = { Text("e.g., 15s low-flow bloom then 6 bar decline") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = ratioText,
                    onValueChange = { ratioText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                    label = { Text("Default Ratio (1:X)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = bloomText,
                    onValueChange = { bloomText = it.filter(Char::isDigit) },
                    label = { Text("Bloom (s)") },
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
                    label = { Text("Target Min (s)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = maxSecText,
                    onValueChange = { maxSecText = it.filter(Char::isDigit) },
                    label = { Text("Target Max (s)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = "DEFAULT PRESSURE / FLOW",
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val trimmedName = name.trim()
                        if (trimmedName.isNotEmpty()) {
                            val ratio = ratioText.replace(',', '.').toDoubleOrNull()?.coerceIn(1.0, 6.0)
                                ?: initialProfile.defaultRatio
                            val bloom = bloomText.toDoubleOrNull()?.coerceIn(0.0, 90.0)
                                ?: initialProfile.defaultPreInfusionSec
                            val minSec = minSecText.toDoubleOrNull()?.coerceIn(5.0, 120.0)
                                ?: initialProfile.targetMinSec
                            val maxSec = (maxSecText.toDoubleOrNull()?.coerceIn(minSec + 2.0, 150.0))
                                ?: (minSec + 10.0)
                            onSave(
                                initialProfile.copy(
                                    name = trimmedName,
                                    description = description.trim(),
                                    defaultRatio = ratio,
                                    defaultPreInfusionSec = bloom,
                                    targetMinSec = minSec,
                                    targetMaxSec = maxSec,
                                    defaultPressure = pressure.name
                                )
                            )
                        }
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.weight(1.2f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(if (isNew) "Add Profile" else "Save Changes")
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
                    Text("Delete Profile")
                }
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun MeticulousLiveStrip(
    config: MeticulousConfigState,
    liveState: MeticulousLiveState,
    isFilterMode: Boolean,
    isTimerRunning: Boolean,
    filterAutoStartArmed: Boolean,
    isLoading: Boolean,
    selectedProfile: ShotProfileEntity?,
    shotProfiles: List<ShotProfileEntity> = emptyList(),
    resolvedPourSchedule: List<PourStep> = emptyList(),
    elapsedTimerSeconds: Double = 0.0,
    targetTempC: Double,
    shotPrepActive: Boolean,
    autoBrewArmed: Boolean = false,
    onSetAutoBrewArmed: (Boolean) -> Unit = {},
    isAtTargetWeight: Boolean = false,
    onSelectProfile: (ShotProfileEntity) -> Unit = {},
    onPullLast: () -> Unit,
    onOpenImport: () -> Unit,
    onTareScale: () -> Unit,
    onApplyWeightToDose: () -> Unit,
    onToggleAutoStart: () -> Unit,
    onPrepareShot: (ShotProfileEntity) -> Unit,
    onPushToBrew: () -> Unit,
    onStopShot: () -> Unit,
    onCancelShotPrep: () -> Unit,
    onWake: () -> Unit = {}
) {
    val strings = LocalStrings.current
    val isExtracting = liveState.status == MeticulousConnectionStatus.EXTRACTING
    val isConnected = liveState.status == MeticulousConnectionStatus.CONNECTED || isExtracting
    val isStandby = liveState.status == MeticulousConnectionStatus.STANDBY
    val machineStateLower = liveState.machineState.lowercase(Locale.ROOT)
    val stageLower = liveState.stageName.lowercase(Locale.ROOT)
    val isMachineHeating = isConnected && !isExtracting && (
        machineStateLower.contains("heat") ||
            machineStateLower.contains("warm") ||
            stageLower.contains("heat") ||
            stageLower.contains("preheat")
        )
    val isMachineClickToStart = isConnected && !isExtracting && (
        machineStateLower.contains("click") ||
            machineStateLower.contains("ready") ||
            stageLower.contains("click") ||
            stageLower.contains("ready")
        )
    val effectiveTargetTemp = liveState.targetTempC ?: targetTempC
    val tempDeltaC = (effectiveTargetTemp - liveState.temperatureC).coerceAtLeast(0.0)
    val estimatedHeatSec = if (liveState.temperatureC > 15.0 && tempDeltaC > 0.8) {
        kotlin.math.round(tempDeltaC / 0.75).toInt().coerceAtLeast(1)
    } else {
        0
    }
    val isReadyToBrew = isConnected && !isExtracting && (
        isMachineClickToStart ||
            (shotPrepActive && liveState.temperatureC > 40.0 && tempDeltaC <= 0.8)
        )
    val showLiveShotLine = !isFilterMode && isConnected && (
        shotPrepActive || isMachineHeating || isMachineClickToStart || isExtracting
        )

    var showAutoBrewDialog by remember { mutableStateOf(false) }
    // AutoBrew trigger lives in the ViewModel (works with the screen off); UI only reflects it.
    LaunchedEffect(autoBrewArmed, isExtracting, showLiveShotLine) {
        if (isExtracting || (!showLiveShotLine && !autoBrewArmed)) {
            showAutoBrewDialog = false
        }
    }

    val startableMeticulousProfile = selectedProfile?.takeIf {
        !isFilterMode && isConnected && !isExtracting && !it.meticulousProfileId.isNullOrBlank()
    }

    val targetStatusColor = when {
        isAtTargetWeight && isConnected -> DialedInGreen
        // Filter mode never uses espresso "heating / extracting" orange.
        isFilterMode -> if (isConnected) DialedInGreen else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        isExtracting -> ExtractionUnderColor
        isReadyToBrew -> DialedInGreen
        shotPrepActive || isMachineHeating -> ExtractionUnderColor
        isConnected -> DialedInGreen
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    }
    val statusDotColor by animateColorAsState(targetValue = targetStatusColor, label = "metStatusColor")
    val barBgColor by animateColorAsState(
        targetValue = when {
            isAtTargetWeight && isConnected -> DialedInGreen.copy(alpha = 0.14f)
            isExtracting -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "metBarBg"
    )
    val canApplyDose = isConnected && !isExtracting && !isTimerRunning &&
        com.brewledger.app.meticulous.FilterScaleRecorder.isValidDoseWeight(liveState.weightGrams)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = barBgColor,
        border = if (isAtTargetWeight && isConnected) BorderStroke(1.5.dp, statusDotColor.copy(alpha = 0.85f)) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Tappable Meticulous M badge -> opens Import sheet (replaces Cloud button)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenImport)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isConnected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = MeticulousLogoIcon,
                                contentDescription = "Import Meticulous log",
                                tint = if (isConnected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusDotColor)
                    )
                }

                when {
                    isExtracting -> {
                        Text(
                            text = String.format(
                                Locale.US,
                                "%.1f bar · %.1f mL/s · %.1fg · %.0fs",
                                liveState.pressureBar,
                                liveState.flowMlPerSec,
                                liveState.weightGrams,
                                liveState.elapsedSeconds
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    isConnected -> {
                        val activePourStep = if (isFilterMode && isTimerRunning && resolvedPourSchedule.isNotEmpty()) {
                            val activeIdx = resolvedPourSchedule.indexOfLast { elapsedTimerSeconds >= it.startSeconds }.coerceAtLeast(0)
                            resolvedPourSchedule.getOrNull(activeIdx)
                        } else {
                            null
                        }
                        if (isFilterMode && isTimerRunning) {
                            val stepReached = activePourStep != null && liveState.weightGrams >= activePourStep.targetGrams - 1.0
                            val weightColor by animateColorAsState(
                                targetValue = if (stepReached || isAtTargetWeight) DialedInGreen else MaterialTheme.colorScheme.onSurface,
                                label = "metFilterWeightColor"
                            )
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%.1fg", liveState.weightGrams.coerceAtLeast(0.0)),
                                    style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = weightColor,
                                    maxLines = 1
                                )
                                if (activePourStep != null) {
                                    Text(
                                        text = "/ ${activePourStep.targetGrams}g",
                                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary,
                                        maxLines = 1
                                    )
                                }
                            }
                            FilledTonalIconButton(
                                onClick = onTareScale,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = TareScaleIcon,
                                    contentDescription = "Tare scale",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            // Prominent Tare button (stands out when connected/pressable)
                            FilledTonalIconButton(
                                onClick = onTareScale,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = TareScaleIcon,
                                    contentDescription = "Tare scale",
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            // Live weight with visual green lock when within ±0.1g of target
                            val weightColor by animateColorAsState(
                                targetValue = if (isAtTargetWeight) DialedInGreen else MaterialTheme.colorScheme.onSurface,
                                label = "metWeightColor"
                            )
                            Text(
                                text = if (isAtTargetWeight) {
                                    String.format(Locale.US, "%.1fg ✓", liveState.weightGrams)
                                } else {
                                    String.format(Locale.US, "%.1fg", liveState.weightGrams)
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = weightColor,
                                maxLines = 1
                            )

                            // Dose-in icon (downward arrow into dosing basket)
                            FilledTonalIconButton(
                                onClick = onApplyWeightToDose,
                                enabled = canApplyDose,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = DialedInGreen.copy(alpha = 0.22f),
                                    contentColor = DialedInGreen,
                                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = DoseInIcon,
                                    contentDescription = "Set dose from scale",
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            Spacer(Modifier.weight(1f))
                        }
                    }

                    isStandby -> {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onWake)
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = strings.meticulousStandbyTapToWake,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    else -> {
                        Text(
                            text = if (config.baseUrl.isBlank()) strings.meticulousSetIpHint else strings.meticulousOffline,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (isFilterMode) {
                    if (filterAutoStartArmed) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ExtractionUnderColor.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, ExtractionUnderColor.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = strings.meticulousReadyForBrew,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ExtractionUnderColor,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                } else {
                    // Pull Last button without label (icon-only)
                    FilledTonalIconButton(
                        onClick = onPullLast,
                        enabled = !isLoading && config.baseUrl.isNotBlank(),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Sensors,
                            contentDescription = "Pull last shot",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Live shot heating / ready / extracting bar with Push-to-Brew button & live extraction sparkline
            AnimatedVisibility(visible = showLiveShotLine) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    )
                    if (isExtracting && liveState.liveSamples.size >= 2) {
                        MeticulousLiveSparkline(samples = liveState.liveSamples)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val statusText = when {
                                isExtracting -> liveState.stageName.ifBlank { strings.meticulousBrewAction }
                                isReadyToBrew -> strings.meticulousReadyCheck
                                estimatedHeatSec > 0 -> "${strings.meticulousHeatingPrefix} ~${estimatedHeatSec}s"
                                else -> "${strings.meticulousHeatingPrefix}…"
                            }
                            val headline = if (liveState.temperatureC > 1.0) {
                                String.format(Locale.US, "%.1f°C · %s", liveState.temperatureC, statusText)
                            } else {
                                statusText
                            }
                            Text(
                                text = headline,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = when {
                                    isReadyToBrew -> DialedInGreen
                                    isExtracting -> MaterialTheme.colorScheme.onSecondaryContainer
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val profileLabel = liveState.activeProfileName.ifBlank {
                                selectedProfile?.name.orEmpty()
                            }
                            if (profileLabel.isNotBlank()) {
                                Text(
                                    text = profileLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (isExtracting) {
                            FilledTonalButton(
                                onClick = onStopShot,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text(
                                    text = strings.meticulousStopAction,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            if (isReadyToBrew) {
                                Button(
                                    onClick = onPushToBrew,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = DialedInGreen,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Text(
                                        text = strings.meticulousBrewAction,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                // Offer AutoBrew while machine is heating / not yet ready
                                FilledTonalButton(
                                    onClick = {
                                        if (autoBrewArmed) {
                                            onSetAutoBrewArmed(false)
                                        } else {
                                            onSetAutoBrewArmed(true)
                                            showAutoBrewDialog = true
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    colors = if (autoBrewArmed) {
                                        ButtonDefaults.filledTonalButtonColors(
                                            containerColor = DialedInGreen,
                                            contentColor = Color.White
                                        )
                                    } else {
                                        ButtonDefaults.filledTonalButtonColors(
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    if (autoBrewArmed) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = if (autoBrewArmed) strings.meticulousAutoBrewArmed else strings.meticulousAutoBrew,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (shotPrepActive) {
                                IconButton(
                                    onClick = {
                                        onSetAutoBrewArmed(false)
                                        onCancelShotPrep()
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Dismiss shot prep",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showAutoBrewDialog) {
                LaunchedEffect(Unit) {
                    kotlinx.coroutines.delay(3000)
                    showAutoBrewDialog = false
                }
                androidx.compose.ui.window.Dialog(
                    onDismissRequest = { showAutoBrewDialog = false }
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.5.dp, DialedInGreen),
                        tonalElevation = 6.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { showAutoBrewDialog = false }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = DialedInGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = strings.meticulousAutoBrewPopupTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = DialedInGreen
                                )
                            }
                            Text(
                                text = strings.meticulousAutoBrewPopupBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Espresso Two-Way Profile Sync: warn when machine's loaded profile differs from selected Cadence profile
            val machineProfileName = liveState.activeProfileName.trim()
            val showProfileMismatch = !isFilterMode && isConnected && !isExtracting && !showLiveShotLine &&
                machineProfileName.isNotBlank() &&
                selectedProfile != null &&
                !machineProfileName.equals(selectedProfile.name.trim(), ignoreCase = true)
            AnimatedVisibility(visible = showProfileMismatch) {
                val matchingLocalProfile = remember(shotProfiles, machineProfileName) {
                    shotProfiles.firstOrNull { it.name.trim().equals(machineProfileName, ignoreCase = true) }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Machine: $machineProfileName",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ExtractionUnderColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (matchingLocalProfile != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ExtractionUnderColor.copy(alpha = 0.16f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSelectProfile(matchingLocalProfile) }
                            ) {
                                Text(
                                    text = "Use",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ExtractionUnderColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        } else if (startableMeticulousProfile != null) {
                            FilledTonalButton(
                                onClick = { onPrepareShot(startableMeticulousProfile) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text(
                                    text = strings.meticulousStartAction,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Filter Live Pour-Target Progress Bar
            val showFilterPourGuide = isFilterMode && isConnected && isTimerRunning && resolvedPourSchedule.isNotEmpty()
            AnimatedVisibility(visible = showFilterPourGuide) {
                val activeIdx = resolvedPourSchedule.indexOfLast { elapsedTimerSeconds >= it.startSeconds }.coerceAtLeast(0)
                val currentStep = resolvedPourSchedule.getOrNull(activeIdx)
                if (currentStep != null) {
                    val prevTarget = if (activeIdx > 0) resolvedPourSchedule[activeIdx - 1].targetGrams.toDouble() else 0.0
                    val stepTarget = currentStep.targetGrams.toDouble().coerceAtLeast(1.0)
                    val stepSpan = (stepTarget - prevTarget).coerceAtLeast(1.0)
                    val stepProgress = ((liveState.weightGrams - prevTarget) / stepSpan).toFloat().coerceIn(0f, 1f)
                    val stepReached = liveState.weightGrams >= stepTarget - 1.0
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { stepProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (stepReached) DialedInGreen else MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                }
            }
        }
    }
}

@Composable
private fun MeticulousLiveSparkline(
    samples: List<com.brewledger.app.meticulous.ShotTelemetryPoint>
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    val pressureColor = Color(0xFFD95F38)
    val flowColor = Color(0xFF2A9D8F)
    val weightColor = Color(0xFFE9A825)
    val maxTime = (samples.lastOrNull()?.t ?: 1.0).coerceAtLeast(5.0)
    val maxPressure = (samples.maxOfOrNull { it.p } ?: 10.0).coerceAtLeast(10.0)
    val maxFlow = (samples.maxOfOrNull { it.f } ?: 4.0).coerceAtLeast(4.0)
    val maxWeight = (samples.maxOfOrNull { it.w } ?: 40.0).coerceAtLeast(25.0)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f || samples.size < 2) return@Canvas

        for (i in 1..2) {
            val y = h * (i / 3f)
            drawLine(
                color = gridColor,
                start = androidx.compose.ui.geometry.Offset(0f, y),
                end = androidx.compose.ui.geometry.Offset(w, y),
                strokeWidth = 0.8.dp.toPx()
            )
        }

        fun drawLiveCurve(color: Color, strokeDp: Float, valueOf: (com.brewledger.app.meticulous.ShotTelemetryPoint) -> Double, maxVal: Double) {
            val path = androidx.compose.ui.graphics.Path()
            samples.forEachIndexed { idx, pt ->
                val x = ((pt.t / maxTime).toFloat().coerceIn(0f, 1f)) * w
                val y = h - ((valueOf(pt) / maxVal).toFloat().coerceIn(0f, 1f)) * h
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(
                    width = strokeDp.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round
                )
            )
        }

        drawLiveCurve(weightColor, 1.8f, { it.w }, maxWeight)
        drawLiveCurve(flowColor, 1.8f, { it.f }, maxFlow)
        drawLiveCurve(pressureColor, 2.2f, { it.p }, maxPressure)
    }
}

@Composable
private fun MeticulousFilterPourGuide(
    weightGrams: Double,
    flowGps: Double,
    elapsedSeconds: Double,
    schedule: List<PourStep>
) {
    val activeIdx = schedule.indexOfLast { elapsedSeconds >= it.startSeconds }.coerceAtLeast(0)
    val currentStep = schedule.getOrNull(activeIdx) ?: return
    val prevTarget = if (activeIdx > 0) schedule[activeIdx - 1].targetGrams.toDouble() else 0.0
    val stepTarget = currentStep.targetGrams.toDouble().coerceAtLeast(1.0)
    val stepSpan = (stepTarget - prevTarget).coerceAtLeast(1.0)
    val stepProgress = ((weightGrams - prevTarget) / stepSpan).toFloat().coerceIn(0f, 1f)
    val stepReached = weightGrams >= stepTarget - 1.0

    val stepName = if (currentStep.number == 1) {
        "Bloom"
    } else {
        "Pour ${currentStep.number}/${schedule.size}"
    }
    val (rateLabel, rateColor) = when {
        flowGps < 0.4 -> "Drawdown" to MaterialTheme.colorScheme.onSurfaceVariant
        flowGps in 3.5..8.0 -> String.format(Locale.US, "%.1f g/s · Steady", flowGps) to DialedInGreen
        flowGps > 8.0 -> String.format(Locale.US, "%.1f g/s · Fast", flowGps) to ExtractionUnderColor
        else -> String.format(Locale.US, "%.1f g/s · Slow", flowGps) to ExtractionUnderColor
    }

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = String.format(Locale.US, "%s · %.0f / %dg", stepName, weightGrams.coerceAtLeast(0.0), currentStep.targetGrams),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = if (stepReached) DialedInGreen else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = rateColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = rateLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = rateColor,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        androidx.compose.material3.LinearProgressIndicator(
            progress = { stepProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = if (stepReached) DialedInGreen else MaterialTheme.colorScheme.secondary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    }
}

@Composable
internal fun AiShotAnalysisCard(
    analysis: com.brewledger.app.meticulous.ShotCurveAnalysis?,
    isAnalyzing: Boolean,
    isFilterBrew: Boolean = false
) {
    val strings = LocalStrings.current
    val titleText = when (strings.language) {
        com.brewledger.app.ui.i18n.AppLanguage.FRENCH -> if (isFilterBrew) "Analyse du versement" else "Analyse de l'extraction"
        com.brewledger.app.ui.i18n.AppLanguage.CHINESE -> if (isFilterBrew) "手冲注水分析" else "曲线分析"
        else -> if (isFilterBrew) "Pour-Over Analysis" else "Shot Analysis"
    }
    val loadingText = when (strings.language) {
        com.brewledger.app.ui.i18n.AppLanguage.FRENCH -> if (isFilterBrew) "Analyse des versements en cours…" else "Analyse de la courbe en cours…"
        com.brewledger.app.ui.i18n.AppLanguage.CHINESE -> if (isFilterBrew) "正在分析注水过程…" else "正在分析萃取曲线…"
        else -> if (isFilterBrew) "Analyzing your pours…" else "Analyzing shot curve…"
    }
    val verdictColor = when {
        analysis == null -> ExtractionUnderColor
        analysis.verdict.isPositive -> DialedInGreen
        !isFilterBrew && (
            analysis.verdict == com.brewledger.app.meticulous.GrindVerdict.TOO_FINE ||
                analysis.verdict == com.brewledger.app.meticulous.GrindVerdict.TOO_COARSE ||
                analysis.verdict == com.brewledger.app.meticulous.GrindVerdict.CHANNELING
            ) -> ExtractionOverColor
        else -> ExtractionUnderColor
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = if (analysis != null) verdictColor else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (isAnalyzing) {
                    androidx.compose.material3.CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(14.dp),
                        color = MaterialTheme.colorScheme.secondary
                    )
                } else if (analysis != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = verdictColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = analysis.verdict.localizedLabel(strings.language),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = verdictColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (isAnalyzing) {
                Text(
                    text = loadingText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (analysis != null) {
                Text(
                    text = analysis.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (analysis.recommendation.isNotBlank()) {
                    Text(
                        text = "→ ${analysis.recommendation}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = verdictColor
                    )
                }
            }
        }
    }
}

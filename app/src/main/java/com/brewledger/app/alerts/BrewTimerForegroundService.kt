package com.brewledger.app.alerts

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.brewledger.app.BrewLedgerApplication
import com.brewledger.app.MainActivity
import com.brewledger.app.R
import com.brewledger.app.data.BrewMath
import com.brewledger.app.data.BrewMode
import com.brewledger.app.data.PourSchedulePreferences
import com.brewledger.app.data.PourStep
import com.brewledger.app.ui.TimerPhase
import com.brewledger.app.ui.i18n.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service that keeps the brew timer alert engine (synthesized chimes,
 * localized TTS voice prompts, and haptic feedback) running reliably in the background
 * when the user switches apps or locks the screen, and posts an actionable "Brew Complete"
 * notification that finishes the brew and jumps directly to Evaluation when tapped.
 */
class BrewTimerForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickJob: Job? = null
    private val tracker = BrewTimerAlertTracker()

    @Volatile
    private var currentPhase: TimerPhase = TimerPhase.EXTRACTING

    @Volatile
    private var isTimerActive: Boolean = false

    @Volatile
    private var isPreheatActive: Boolean = false

    @Volatile
    private var activeYieldGrams: Double = 0.0

    @Volatile
    private var activeTargetMaxSec: Double = 0.0

    private var preheatJob: Job? = null

    @Volatile
    private var preheatProfileName: String = ""

    @Volatile
    private var preheatTargetTempC: Double = 93.0

    @Volatile
    private var preheatAutoBrew: Boolean = false

    @Volatile
    private var preheatReadyDispatched: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent?.getDoubleExtra(EXTRA_PREHEAT_YIELD, 0.0)?.takeIf { it > 0.0 && !isTimerActive }?.let {
            activeYieldGrams = it
        }
        when (intent?.action) {
            ACTION_START -> {
                isTimerActive = true
                isPreheatActive = false
                val mode = BrewMode.fromNameOrDefault(intent.getStringExtra(EXTRA_MODE).orEmpty())
                val startRealtimeMs = intent.getLongExtra(EXTRA_START_REALTIME_MS, SystemClock.elapsedRealtime())
                val yieldGrams = intent.getDoubleExtra(EXTRA_YIELD_GRAMS, 200.0)
                val pourCount = intent.getIntExtra(EXTRA_POUR_COUNT, 5)
                val bloomSec = intent.getDoubleExtra(EXTRA_BLOOM_SEC, 18.0)
                val targetMaxSec = intent.getDoubleExtra(EXTRA_TARGET_MAX_SEC, if (mode == BrewMode.FILTER) 180.0 else 32.0)
                activeYieldGrams = yieldGrams
                activeTargetMaxSec = targetMaxSec
                val beanName = intent.getStringExtra(EXTRA_BEAN_NAME).orEmpty()
                val phaseName = intent.getStringExtra(EXTRA_PHASE).orEmpty()
                currentPhase = TimerPhase.entries.firstOrNull { it.name == phaseName }
                    ?: if (mode == BrewMode.FILTER) TimerPhase.EXTRACTING else TimerPhase.PRE_INFUSION

                ensureChannels()
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                runCatching {
                    nm.cancel(NOTIF_ID_PREHEAT)
                    nm.cancel(NOTIF_ID_PREHEAT_READY)
                }
                val app = application as BrewLedgerApplication
                val language = app.languagePreferences.load()
                val customSchedule = app.pourSchedulePreferences.loadCustomSchedule()
                val schedule = PourSchedulePreferences.resolveSchedule(yieldGrams, pourCount, customSchedule)

                val initialNotification = buildOngoingNotification(
                    mode = mode,
                    beanName = beanName,
                    elapsedSec = ((SystemClock.elapsedRealtime() - startRealtimeMs).coerceAtLeast(0L)) / 1000.0,
                    schedule = schedule,
                    language = language
                )
                startForegroundCompat(NOTIF_ID_ONGOING, initialNotification)

                startTickLoop(
                    mode = mode,
                    beanName = beanName,
                    startRealtimeMs = startRealtimeMs,
                    schedule = schedule,
                    bloomSec = bloomSec,
                    targetMaxSec = targetMaxSec
                )
            }

            ACTION_UPDATE_PHASE -> {
                val phaseName = intent.getStringExtra(EXTRA_PHASE).orEmpty()
                TimerPhase.entries.firstOrNull { it.name == phaseName }?.let {
                    currentPhase = it
                }
            }

            ACTION_START_PREHEAT, ACTION_UPDATE_PREHEAT -> {
                val profileName = intent.getStringExtra(EXTRA_PROFILE_NAME).orEmpty()
                val currentTempC = intent.getDoubleExtra(EXTRA_CURRENT_TEMP_C, 0.0)
                val targetTempC = intent.getDoubleExtra(EXTRA_TARGET_TEMP_C, 93.0)
                val isReady = intent.getBooleanExtra(EXTRA_PREHEAT_READY, false)
                val autoBrew = intent.getBooleanExtra(EXTRA_AUTOBREW, false)
                ensureChannels()
                val app = application as BrewLedgerApplication
                val language = app.languagePreferences.load()
                if (intent.action == ACTION_START_PREHEAT) preheatReadyDispatched = isReady
                preheatProfileName = profileName
                preheatTargetTempC = targetTempC
                preheatAutoBrew = autoBrew
                val notif = buildPreheatNotification(
                    profileName = profileName,
                    currentTempC = currentTempC,
                    targetTempC = targetTempC,
                    isReady = isReady,
                    language = language,
                    autoBrewArmed = autoBrew
                )
                isPreheatActive = true
                startPreheatLoop()
                if (!isTimerActive) {
                    if (intent.action == ACTION_START_PREHEAT) {
                        startForegroundCompat(NOTIF_ID_PREHEAT, notif)
                    } else {
                        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        runCatching { nm.notify(NOTIF_ID_PREHEAT, notif) }
                    }
                } else {
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    runCatching { nm.notify(NOTIF_ID_PREHEAT, notif) }
                }
            }

            ACTION_PREHEAT_READY -> {
                val profileName = intent.getStringExtra(EXTRA_PROFILE_NAME).orEmpty()
                val currentTempC = intent.getDoubleExtra(EXTRA_CURRENT_TEMP_C, 93.0)
                val targetTempC = intent.getDoubleExtra(EXTRA_TARGET_TEMP_C, 93.0)
                val autoBrew = intent.getBooleanExtra(EXTRA_AUTOBREW, false)
                ensureChannels()
                val app = application as BrewLedgerApplication
                val language = app.languagePreferences.load()
                val settings = app.alertPreferences.load()
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

                if (!preheatReadyDispatched) {
                    preheatReadyDispatched = true
                    app.alertEngine.dispatch(
                        event = BrewAlertEvent.MeticulousPreheatReady(profileName),
                        settings = settings,
                        language = language
                    )
                }
                preheatProfileName = profileName
                preheatTargetTempC = targetTempC
                preheatAutoBrew = autoBrew

                val ongoingReady = buildPreheatNotification(
                    profileName = profileName,
                    currentTempC = currentTempC,
                    targetTempC = targetTempC,
                    isReady = true,
                    language = language,
                    autoBrewArmed = autoBrew
                )
                isPreheatActive = true
                startPreheatLoop()
                if (!isTimerActive) {
                    startForegroundCompat(NOTIF_ID_PREHEAT, ongoingReady)
                } else {
                    runCatching { nm.notify(NOTIF_ID_PREHEAT, ongoingReady) }
                }
                postPreheatReadyNotification(
                    notificationManager = nm,
                    profileName = profileName,
                    currentTempC = currentTempC,
                    language = language
                )
            }

            ACTION_STOP_PREHEAT -> {
                isPreheatActive = false
                preheatJob?.cancel()
                preheatJob = null
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                runCatching {
                    nm.cancel(NOTIF_ID_PREHEAT)
                    nm.cancel(NOTIF_ID_PREHEAT_READY)
                }
                if (!isTimerActive) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }

            ACTION_STOP -> {
                stopTickingAndSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun finishPreheatFromLoop() {
        isPreheatActive = false
        preheatJob = null
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching {
            nm.cancel(NOTIF_ID_PREHEAT)
            nm.cancel(NOTIF_ID_PREHEAT_READY)
        }
        if (!isTimerActive) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    /**
     * Keeps the preheat / AutoBrew / extraction card live straight from the Meticulous monitor,
     * so progress keeps updating (and AutoBrew stays visible) while the phone is asleep.
     */
    private fun startPreheatLoop() {
        if (preheatJob?.isActive == true) return
        val app = application as BrewLedgerApplication
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        preheatJob = serviceScope.launch {
            var sawExtracting = false
            var offlineTicks = 0
            val startedAt = SystemClock.elapsedRealtime()
            while (isActive && isPreheatActive) {
                delay(1_000L)
                if (!isActive || !isPreheatActive) break
                val live = app.meticulousLiveMonitor.liveState.value
                val extracting = live.status == com.brewledger.app.meticulous.MeticulousConnectionStatus.EXTRACTING
                val connected = extracting ||
                    live.status == com.brewledger.app.meticulous.MeticulousConnectionStatus.CONNECTED
                if (connected) offlineTicks = 0 else offlineTicks++
                if (extracting) {
                    sawExtracting = true
                } else if (sawExtracting) {
                    finishPreheatFromLoop()
                    break
                }
                if (offlineTicks > 60 || SystemClock.elapsedRealtime() - startedAt > 15 * 60_000L) {
                    finishPreheatFromLoop()
                    break
                }
                if (!connected || isTimerActive) continue

                val language = app.languagePreferences.load()
                val target = live.targetTempC ?: preheatTargetTempC
                val mState = live.machineState.lowercase(java.util.Locale.ROOT)
                val sName = live.stageName.lowercase(java.util.Locale.ROOT)
                val isReady = mState.contains("click") || mState.contains("ready") ||
                    sName.contains("click") || sName.contains("ready") ||
                    (live.temperatureC > 40.0 && live.temperatureC >= target - 0.8)
                if (isReady && !preheatReadyDispatched && !extracting) {
                    preheatReadyDispatched = true
                    app.alertEngine.dispatch(
                        event = BrewAlertEvent.MeticulousPreheatReady(
                            live.activeProfileName.ifBlank { preheatProfileName }
                        ),
                        settings = app.alertPreferences.load(),
                        language = language
                    )
                    postPreheatReadyNotification(
                        notificationManager = nm,
                        profileName = live.activeProfileName.ifBlank { preheatProfileName },
                        currentTempC = live.temperatureC,
                        language = language
                    )
                }
                val notif = if (extracting) {
                    buildMeticulousExtractionNotification(live, language)
                } else {
                    buildPreheatNotification(
                        profileName = live.activeProfileName.ifBlank { preheatProfileName },
                        currentTempC = live.temperatureC,
                        targetTempC = target,
                        isReady = isReady,
                        language = language,
                        autoBrewArmed = preheatAutoBrew
                    )
                }
                runCatching { nm.notify(NOTIF_ID_PREHEAT, notif) }
            }
        }
    }

    private fun tr(language: AppLanguage, en: String, fr: String, zh: String): String = when (language) {
        AppLanguage.FRENCH -> fr
        AppLanguage.CHINESE -> zh
        AppLanguage.ENGLISH -> en
    }

    private fun liveSnapshot(): com.brewledger.app.meticulous.MeticulousLiveState? {
        val live = (application as? BrewLedgerApplication)?.meticulousLiveMonitor?.liveState?.value ?: return null
        val ok = live.status == com.brewledger.app.meticulous.MeticulousConnectionStatus.CONNECTED ||
            live.status == com.brewledger.app.meticulous.MeticulousConnectionStatus.EXTRACTING
        return if (ok) live else null
    }

    private fun buildMeticulousExtractionNotification(
        live: com.brewledger.app.meticulous.MeticulousLiveState,
        language: AppLanguage
    ): Notification {
        val openPending = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val yieldG = activeYieldGrams
        val pct = if (yieldG > 0.0) {
            ((live.weightGrams / yieldG) * 100.0).toInt().coerceIn(0, 100)
        } else 0
        val telemetry = "${String.format(java.util.Locale.US, "%.1f", live.pressureBar)} bar • " +
            "${String.format(java.util.Locale.US, "%.1f", live.flowMlPerSec)} mL/s • " +
            BrewMath.formatTemp(live.temperatureC)
        val weightLine = if (yieldG > 0.0) {
            "${BrewMath.formatGrams(live.weightGrams)} / ${BrewMath.formatGrams(yieldG)}"
        } else BrewMath.formatGrams(live.weightGrams)
        val title = "Meticulous • " + tr(language, "Extracting", "Extraction", "萃取中") +
            " " + BrewMath.formatSeconds(live.elapsedSeconds)
        val big = buildString {
            if (live.activeProfileName.isNotBlank()) appendLine(live.activeProfileName)
            if (live.stageName.isNotBlank()) appendLine("▶ ${live.stageName}")
            appendLine(telemetry)
            append(weightLine)
        }
        return NotificationCompat.Builder(this, CHANNEL_ONGOING)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText("$weightLine • $telemetry")
            .setSubText(if (yieldG > 0.0) "$pct%" else null)
            .setStyle(NotificationCompat.BigTextStyle().bigText(big))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, pct, yieldG <= 0.0)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(openPending)
            .build()
    }

    private fun startForegroundCompat(notificationId: Int, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(notificationId, notification)
        }
    }

    private fun startTickLoop(
        mode: BrewMode,
        beanName: String,
        startRealtimeMs: Long,
        schedule: List<PourStep>,
        bloomSec: Double,
        targetMaxSec: Double
    ) {
        tickJob?.cancel()
        tracker.reset()
        val app = application as BrewLedgerApplication
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        tickJob = serviceScope.launch {
            var lastNotifSec = -1L
            while (isActive) {
                val elapsedMs = (SystemClock.elapsedRealtime() - startRealtimeMs).coerceAtLeast(0L)
                val elapsedSec = elapsedMs / 1000.0
                val settings = app.alertPreferences.load()
                val language = app.languagePreferences.load()

                val events = if (mode == BrewMode.FILTER) {
                    tracker.evaluateFilterTick(
                        elapsedSeconds = elapsedSec,
                        schedule = schedule,
                        targetDrawdownSeconds = targetMaxSec
                    )
                } else {
                    tracker.evaluateEspressoTick(
                        elapsedSeconds = elapsedSec,
                        phase = currentPhase,
                        configuredBloomSeconds = bloomSec,
                        targetMaxSeconds = targetMaxSec
                    )
                }

                events.forEach { event ->
                    app.alertEngine.dispatch(event, settings, language)
                    when (event) {
                        is BrewAlertEvent.FilterStageStart -> {
                            postBrewStepNotification(
                                notificationManager = notificationManager,
                                title = formatFilterStepNotifTitle(event.step, schedule.size, language),
                                body = formatFilterStepNotifBody(event.step, beanName, language),
                                timeoutMs = 12_000L
                            )
                        }
                        is BrewAlertEvent.EspressoBloomEnd -> {
                            postBrewStepNotification(
                                notificationManager = notificationManager,
                                title = when (language) {
                                    AppLanguage.FRENCH -> "Pré-infusion terminée"
                                    AppLanguage.CHINESE -> "预浸泡完成"
                                    AppLanguage.ENGLISH -> "Bloom complete"
                                },
                                body = buildString {
                                    if (beanName.isNotBlank()) append("$beanName • ")
                                    append(
                                        when (language) {
                                            AppLanguage.FRENCH -> "Extraction en cours"
                                            AppLanguage.CHINESE -> "正在萃取"
                                            AppLanguage.ENGLISH -> "Extracting"
                                        }
                                    )
                                },
                                timeoutMs = 8_000L
                            )
                        }
                        is BrewAlertEvent.FilterTargetReached,
                        is BrewAlertEvent.EspressoTargetReached -> {
                            postBrewCompleteNotification(
                                notificationManager = notificationManager,
                                mode = mode,
                                beanName = beanName,
                                language = language
                            )
                        }
                        else -> Unit
                    }
                }

                val wholeSec = elapsedMs / 1000L
                if (wholeSec != lastNotifSec) {
                    lastNotifSec = wholeSec
                    val notif = buildOngoingNotification(
                        mode = mode,
                        beanName = beanName,
                        elapsedSec = elapsedSec,
                        schedule = schedule,
                        language = language
                    )
                    runCatching { notificationManager.notify(NOTIF_ID_ONGOING, notif) }
                }

                delay(150L)
            }
        }
    }

    private fun stopTickingAndSelf() {
        isTimerActive = false
        tickJob?.cancel()
        tickJob = null
        tracker.reset()
        (application as? BrewLedgerApplication)?.alertEngine?.stopSpeaking()
        if (!isPreheatActive) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            runCatching { nm.cancel(NOTIF_ID_ONGOING) }
        }
    }

    override fun onDestroy() {
        tickJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureChannels() {
        ensureChannelsStatic(this)
    }

    private fun buildOngoingNotification(
        mode: BrewMode,
        beanName: String,
        elapsedSec: Double,
        schedule: List<PourStep>,
        language: AppLanguage
    ): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val finishIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_FINISH_BREW, true)
        }
        val finishPending = PendingIntent.getActivity(
            this,
            REQ_FINISH_BREW,
            finishIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val timeText = if (mode == BrewMode.FILTER) {
            BrewMath.formatMinSec(elapsedSec)
        } else {
            BrewMath.formatSeconds(elapsedSec)
        }

        val modeTitle = when (language) {
            AppLanguage.FRENCH -> if (mode == BrewMode.FILTER) "Filtre" else "Espresso"
            AppLanguage.CHINESE -> if (mode == BrewMode.FILTER) "手冲" else "意式"
            AppLanguage.ENGLISH -> if (mode == BrewMode.FILTER) "Filter" else "Espresso"
        }
        val title = buildString {
            append("Cadence • $modeTitle $timeText")
            if (beanName.isNotBlank()) append(" • $beanName")
        }

        val live = liveSnapshot()
        val finishActionLabel = when (language) {
            AppLanguage.FRENCH -> "Terminer"
            AppLanguage.CHINESE -> "完成萃取"
            AppLanguage.ENGLISH -> "Finish Brew"
        }

        val contentText: String
        val bigText: String
        val subText: String?
        val progressPct: Int

        if (mode == BrewMode.FILTER) {
            val total = schedule.size
            val active = schedule.lastOrNull { it.startSeconds <= elapsedSec }
            val next = schedule.firstOrNull { it.startSeconds > elapsedSec }
            val rem = next?.let { kotlin.math.ceil(it.startSeconds - elapsedSec).toInt().coerceAtLeast(0) }
            val waterTarget = if (activeYieldGrams > 0.0) activeYieldGrams else schedule.lastOrNull()?.targetGrams?.toDouble() ?: 0.0
            val stepLabel = active?.let {
                if (it.number == 1) tr(language, "Bloom", "Bloom", "闷蒸") +
                    " P1/$total" else tr(language, "Pour", "Versement", "注水") + " P${it.number}/$total"
            }
            val weightPart = live?.let {
                "${BrewMath.formatGrams(it.weightGrams)} / ${BrewMath.formatGrams(waterTarget)}"
            }
            val nextPart = if (next != null && rem != null) {
                tr(language, "Next P${next.number} (${next.targetGrams}g) in ${rem}s",
                    "Prochain P${next.number} (${next.targetGrams}g) dans ${rem}s",
                    "下一段 P${next.number} (${next.targetGrams}g) · ${rem}s")
            } else {
                tr(language, "Drawdown in progress…", "Écoulement en cours…", "正在滴滤下水…")
            }
            contentText = buildString {
                append(stepLabel ?: tr(language, "Get ready", "Préparation", "准备"))
                if (active != null) append(" → ${active.targetGrams}g")
                if (weightPart != null) append(" • $weightPart")
                append(" • ")
                append(nextPart)
            }
            val track = schedule.joinToString(" · ") {
                when {
                    active == null -> "•P${it.number}"
                    it.number < active.number -> "✓P${it.number}"
                    it.number == active.number -> "▶P${it.number}"
                    else -> "•P${it.number}"
                }
            }
            bigText = buildString {
                if (active != null) {
                    appendLine("▶ $stepLabel → ${active.targetGrams}g (+${active.deltaGrams}g)")
                }
                if (live != null) {
                    appendLine(
                        tr(language, "Scale", "Balance", "秤") + " $weightPart • " +
                            String.format(java.util.Locale.US, "%.1f", live.flowMlPerSec) + " g/s"
                    )
                }
                appendLine(nextPart)
                append(track)
            }
            subText = active?.let { "P${it.number}/$total" }
            progressPct = if (live != null && waterTarget > 0.0) {
                ((live.weightGrams / waterTarget) * 100.0).toInt().coerceIn(0, 100)
            } else {
                val max = if (activeTargetMaxSec > 0.0) activeTargetMaxSec else 180.0
                ((elapsedSec / max) * 100.0).toInt().coerceIn(0, 100)
            }
        } else {
            val phaseText = if (currentPhase == TimerPhase.PRE_INFUSION) {
                tr(language, "Blooming", "Pré-infusion en cours", "预浸泡中")
            } else {
                tr(language, "Extracting", "Extraction en cours", "萃取中")
            }
            val yieldG = activeYieldGrams
            val extracting = live?.status == com.brewledger.app.meticulous.MeticulousConnectionStatus.EXTRACTING
            val weightPart = if (live != null && extracting) {
                if (yieldG > 0.0) "${BrewMath.formatGrams(live.weightGrams)} / ${BrewMath.formatGrams(yieldG)}"
                else BrewMath.formatGrams(live.weightGrams)
            } else null
            val telemetry = if (live != null && extracting) {
                String.format(java.util.Locale.US, "%.1f bar • %.1f mL/s • ", live.pressureBar, live.flowMlPerSec) +
                    BrewMath.formatTemp(live.temperatureC)
            } else null
            contentText = listOfNotNull(phaseText, weightPart, telemetry).joinToString(" • ")
            bigText = buildString {
                appendLine("▶ $phaseText")
                if (weightPart != null) appendLine(weightPart)
                if (telemetry != null) appendLine(telemetry)
                if (live != null && extracting && live.stageName.isNotBlank()) appendLine(live.stageName)
                append(
                    tr(language, "Time", "Temps", "时间") + " ${BrewMath.formatSeconds(elapsedSec)}" +
                        if (activeTargetMaxSec > 0.0) " / ${BrewMath.formatSeconds(activeTargetMaxSec)}" else ""
                )
            }.trimEnd()
            subText = phaseText
            progressPct = if (live != null && extracting && yieldG > 0.0) {
                ((live.weightGrams / yieldG) * 100.0).toInt().coerceIn(0, 100)
            } else {
                val max = if (activeTargetMaxSec > 0.0) activeTargetMaxSec else 32.0
                ((elapsedSec / max) * 100.0).toInt().coerceIn(0, 100)
            }
        }

        return NotificationCompat.Builder(this, CHANNEL_ONGOING)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(contentText)
            .setSubText(subText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setProgress(100, progressPct, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setContentIntent(openPending)
            .addAction(0, finishActionLabel, finishPending)
            .build()
    }

    private fun postBrewCompleteNotification(
        notificationManager: NotificationManager,
        mode: BrewMode,
        beanName: String,
        language: AppLanguage
    ) {
        val finishIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_FINISH_BREW, true)
        }
        val finishPending = PendingIntent.getActivity(
            this,
            REQ_COMPLETE_TAP,
            finishIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = when (language) {
            AppLanguage.FRENCH -> if (mode == BrewMode.FILTER) "Extraction filtre terminée" else "Extraction terminée"
            AppLanguage.CHINESE -> if (mode == BrewMode.FILTER) "手冲时间已到" else "意式目标时长已到"
            AppLanguage.ENGLISH -> if (mode == BrewMode.FILTER) "Filter brew complete" else "Target shot time reached"
        }
        val body = when (language) {
            AppLanguage.FRENCH -> buildString {
                if (beanName.isNotBlank()) append("$beanName • ")
                append("Appuyez pour terminer et évaluer.")
            }
            AppLanguage.CHINESE -> buildString {
                if (beanName.isNotBlank()) append("$beanName • ")
                append("点击直接结束并进入风味评价。")
            }
            AppLanguage.ENGLISH -> buildString {
                if (beanName.isNotBlank()) append("$beanName • ")
                append("Tap to finish brew and evaluate.")
            }
        }

        val notification = NotificationCompat.Builder(this, CHANNEL_COMPLETE)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(finishPending)
            .build()

        runCatching { notificationManager.notify(NOTIF_ID_COMPLETE, notification) }
    }

    private fun buildPreheatNotification(
        profileName: String,
        currentTempC: Double,
        targetTempC: Double,
        isReady: Boolean,
        language: AppLanguage,
        autoBrewArmed: Boolean = false
    ): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            REQ_PREHEAT_OPEN,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(this, BrewTimerForegroundService::class.java).apply {
            action = ACTION_STOP_PREHEAT
        }
        val dismissPending = PendingIntent.getService(
            this,
            REQ_PREHEAT_DISMISS,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val safeTarget = targetTempC.coerceIn(70.0, 100.0)
        val progressPct = if (isReady) {
            100
        } else if (currentTempC <= 20.0) {
            0
        } else {
            (((currentTempC - 20.0) / (safeTarget - 20.0).coerceAtLeast(1.0)) * 100.0)
                .toInt()
                .coerceIn(0, 99)
        }

        val title = when (language) {
            AppLanguage.FRENCH -> if (isReady) {
                "Meticulous • Prêt ✓"
            } else {
                buildString {
                    append("Meticulous • Chauffe")
                    if (profileName.isNotBlank()) append(" • $profileName")
                }
            }
            AppLanguage.CHINESE -> if (isReady) {
                "Meticulous • 已就绪 ✓"
            } else {
                buildString {
                    append("Meticulous • 预热中")
                    if (profileName.isNotBlank()) append(" • $profileName")
                }
            }
            AppLanguage.ENGLISH -> if (isReady) {
                "Meticulous • Ready ✓"
            } else {
                buildString {
                    append("Meticulous • Heating")
                    if (profileName.isNotBlank()) append(" • $profileName")
                }
            }
        }

        val tempProgressText = if (currentTempC > 1.0) {
            "${BrewMath.formatTemp(currentTempC)} → ${BrewMath.formatTemp(safeTarget)}"
        } else {
            BrewMath.formatTemp(safeTarget)
        }

        val body = if (isReady) {
            when (language) {
                AppLanguage.FRENCH -> buildString {
                    if (profileName.isNotBlank()) append("$profileName • ")
                    append("${BrewMath.formatTemp(currentTempC.takeIf { it > 1.0 } ?: safeTarget)} • Prêt à extraire")
                }
                AppLanguage.CHINESE -> buildString {
                    if (profileName.isNotBlank()) append("$profileName • ")
                    append("${BrewMath.formatTemp(currentTempC.takeIf { it > 1.0 } ?: safeTarget)} • 准备就绪")
                }
                AppLanguage.ENGLISH -> buildString {
                    if (profileName.isNotBlank()) append("$profileName • ")
                    append("${BrewMath.formatTemp(currentTempC.takeIf { it > 1.0 } ?: safeTarget)} • Ready to brew")
                }
            }
        } else {
            "$tempProgressText ($progressPct%)"
        }

        val dismissLabel = when (language) {
            AppLanguage.FRENCH -> "Masquer"
            AppLanguage.CHINESE -> "关闭"
            AppLanguage.ENGLISH -> "Dismiss"
        }

        val autoBrewLabel = tr(language, "AutoBrew ON — starts when hot", "AutoBrew activé — démarre à température", "自动萃取已开启 — 升温后自动开始")
        val bigBody = buildString {
            append(body)
            if (autoBrewArmed && !isReady) append("\n⚡ $autoBrewLabel")
            if (autoBrewArmed && isReady) append("\n⚡ AutoBrew")
        }
        return NotificationCompat.Builder(this, CHANNEL_ONGOING)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(if (autoBrewArmed) "⚡ AutoBrew • $body" else body)
            .setSubText(if (autoBrewArmed) "AutoBrew ON" else null)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigBody))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progressPct, !isReady && currentTempC <= 1.0)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(openPending)
            .addAction(0, dismissLabel, dismissPending)
            .build()
    }

    private fun postPreheatReadyNotification(
        notificationManager: NotificationManager,
        profileName: String,
        currentTempC: Double,
        language: AppLanguage
    ) {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            REQ_PREHEAT_READY_TAP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = when (language) {
            AppLanguage.FRENCH -> "Meticulous prête à extraire ✓"
            AppLanguage.CHINESE -> "Meticulous 预热完成 ✓"
            AppLanguage.ENGLISH -> "Meticulous Ready to Brew ✓"
        }
        val body = buildString {
            if (profileName.isNotBlank()) append("$profileName • ")
            if (currentTempC > 1.0) append("${BrewMath.formatTemp(currentTempC)} • ")
            append(
                when (language) {
                    AppLanguage.FRENCH -> "Appuyez pour ouvrir Cadence et lancer l'extraction."
                    AppLanguage.CHINESE -> "点击打开 Cadence 开始萃取。"
                    AppLanguage.ENGLISH -> "Tap to open Cadence and start your shot."
                }
            )
        }

        val notification = NotificationCompat.Builder(this, CHANNEL_COMPLETE)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(openPending)
            .build()

        runCatching { notificationManager.notify(NOTIF_ID_PREHEAT_READY, notification) }
    }

    private fun postBrewStepNotification(
        notificationManager: NotificationManager,
        title: String,
        body: String,
        timeoutMs: Long
    ) {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            REQ_STEP_TAP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_STEP)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setTimeoutAfter(timeoutMs)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openPending)
            .build()
        runCatching { notificationManager.notify(NOTIF_ID_STEP, notification) }
    }

    private fun formatFilterStepNotifTitle(step: PourStep, totalPours: Int, language: AppLanguage): String = when (language) {
        AppLanguage.FRENCH -> if (step.number == 1) {
            "Bloom • ${step.targetGrams}g"
        } else {
            "Versement ${step.number}/$totalPours • ${step.targetGrams}g"
        }
        AppLanguage.CHINESE -> if (step.number == 1) {
            "闷蒸 • ${step.targetGrams}g"
        } else {
            "第 ${step.number}/$totalPours 段注水 • ${step.targetGrams}g"
        }
        AppLanguage.ENGLISH -> if (step.number == 1) {
            "Bloom • ${step.targetGrams}g"
        } else {
            "Pour ${step.number}/$totalPours • ${step.targetGrams}g"
        }
    }

    private fun formatFilterStepNotifBody(step: PourStep, beanName: String, language: AppLanguage): String = buildString {
        if (beanName.isNotBlank()) append("$beanName • ")
        append(
            when (language) {
                AppLanguage.FRENCH -> "Versez +${step.deltaGrams}g jusqu'à ${step.targetGrams}g"
                AppLanguage.CHINESE -> "注水 +${step.deltaGrams}g 至 ${step.targetGrams}g"
                AppLanguage.ENGLISH -> "Pour +${step.deltaGrams}g to ${step.targetGrams}g"
            }
        )
    }

    companion object {
        const val EXTRA_FINISH_BREW = "com.brewledger.app.EXTRA_FINISH_BREW"

        private const val ACTION_START = "com.brewledger.app.action.START_BREW_TIMER"
        private const val ACTION_UPDATE_PHASE = "com.brewledger.app.action.UPDATE_BREW_PHASE"
        private const val ACTION_STOP = "com.brewledger.app.action.STOP_BREW_TIMER"
        private const val ACTION_START_PREHEAT = "com.brewledger.app.action.START_PREHEAT"
        private const val ACTION_UPDATE_PREHEAT = "com.brewledger.app.action.UPDATE_PREHEAT"
        private const val ACTION_PREHEAT_READY = "com.brewledger.app.action.PREHEAT_READY"
        private const val ACTION_STOP_PREHEAT = "com.brewledger.app.action.STOP_PREHEAT"

        private const val EXTRA_MODE = "extra_mode"
        private const val EXTRA_START_REALTIME_MS = "extra_start_realtime_ms"
        private const val EXTRA_YIELD_GRAMS = "extra_yield_grams"
        private const val EXTRA_POUR_COUNT = "extra_pour_count"
        private const val EXTRA_BLOOM_SEC = "extra_bloom_sec"
        private const val EXTRA_TARGET_MAX_SEC = "extra_target_max_sec"
        private const val EXTRA_BEAN_NAME = "extra_bean_name"
        private const val EXTRA_PHASE = "extra_phase"
        private const val EXTRA_PROFILE_NAME = "extra_profile_name"
        private const val EXTRA_CURRENT_TEMP_C = "extra_current_temp_c"
        private const val EXTRA_TARGET_TEMP_C = "extra_target_temp_c"
        private const val EXTRA_PREHEAT_READY = "extra_preheat_ready"
        private const val EXTRA_AUTOBREW = "extra_autobrew"
        private const val EXTRA_PREHEAT_YIELD = "extra_preheat_yield"

        private const val CHANNEL_ONGOING = "cadence_brew_timer_ongoing"
        private const val CHANNEL_STEP = "cadence_brew_step_cues"
        private const val CHANNEL_COMPLETE = "cadence_brew_timer_complete"
        private const val NOTIF_ID_ONGOING = 4001
        private const val NOTIF_ID_COMPLETE = 4002
        private const val NOTIF_ID_PREHEAT = 4003
        private const val NOTIF_ID_PREHEAT_READY = 4004
        private const val NOTIF_ID_STEP = 4005
        private const val REQ_OPEN_APP = 5001
        private const val REQ_FINISH_BREW = 5002
        private const val REQ_COMPLETE_TAP = 5003
        private const val REQ_PREHEAT_OPEN = 5004
        private const val REQ_PREHEAT_DISMISS = 5005
        private const val REQ_PREHEAT_READY_TAP = 5006
        private const val REQ_STEP_TAP = 5007

        private fun ensureChannelsStatic(context: Context) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val ongoingChannel = NotificationChannel(
                CHANNEL_ONGOING,
                "Active Brew Timer",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps the Cadence brew timer and stage alerts active in the background"
                setShowBadge(false)
            }

            val stepChannel = NotificationChannel(
                CHANNEL_STEP,
                "Brew Step Cues (Watch)",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Light vibrating notifications for each pour and bloom step so paired watches rumble"
                setShowBadge(false)
                setSound(null, null)
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 140L)
            }

            val completeChannel = NotificationChannel(
                CHANNEL_COMPLETE,
                "Brew Complete Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifies when your brew is complete and ready to evaluate"
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 180L, 90L, 220L)
            }

            manager.createNotificationChannel(ongoingChannel)
            manager.createNotificationChannel(stepChannel)
            manager.createNotificationChannel(completeChannel)
        }

        fun notifyBrewCompleted(
            context: Context,
            mode: BrewMode,
            beanName: String,
            summary: String,
            language: AppLanguage
        ) {
            runCatching {
                ensureChannelsStatic(context)
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(NOTIF_ID_STEP)

                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val openPending = PendingIntent.getActivity(
                    context,
                    REQ_COMPLETE_TAP,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val title = when (language) {
                    AppLanguage.FRENCH -> if (mode == BrewMode.FILTER) "Filtre terminé ✓" else "Espresso terminé ✓"
                    AppLanguage.CHINESE -> if (mode == BrewMode.FILTER) "手冲完成 ✓" else "意式萃取完成 ✓"
                    AppLanguage.ENGLISH -> if (mode == BrewMode.FILTER) "Filter Brew Complete ✓" else "Espresso Complete ✓"
                }
                val body = buildString {
                    if (beanName.isNotBlank()) append("$beanName • ")
                    if (summary.isNotBlank()) append("$summary • ")
                    append(
                        when (language) {
                            AppLanguage.FRENCH -> "Prêt à évaluer"
                            AppLanguage.CHINESE -> "已跳转至评价页面"
                            AppLanguage.ENGLISH -> "Ready to evaluate"
                        }
                    )
                }
                val notification = NotificationCompat.Builder(context, CHANNEL_COMPLETE)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(false)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setContentIntent(openPending)
                    .build()
                nm.notify(NOTIF_ID_COMPLETE, notification)
            }
        }

        fun start(
            context: Context,
            mode: BrewMode,
            beanName: String,
            elapsedOffsetMs: Long,
            yieldGrams: Double,
            pourCount: Int,
            bloomSec: Double,
            targetMaxSec: Double,
            phase: TimerPhase
        ) {
            val intent = Intent(context, BrewTimerForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MODE, mode.name)
                putExtra(EXTRA_BEAN_NAME, beanName)
                putExtra(EXTRA_START_REALTIME_MS, SystemClock.elapsedRealtime() - elapsedOffsetMs)
                putExtra(EXTRA_YIELD_GRAMS, yieldGrams)
                putExtra(EXTRA_POUR_COUNT, pourCount)
                putExtra(EXTRA_BLOOM_SEC, bloomSec)
                putExtra(EXTRA_TARGET_MAX_SEC, targetMaxSec)
                putExtra(EXTRA_PHASE, phase.name)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun updatePhase(context: Context, phase: TimerPhase) {
            val intent = Intent(context, BrewTimerForegroundService::class.java).apply {
                action = ACTION_UPDATE_PHASE
                putExtra(EXTRA_PHASE, phase.name)
            }
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, BrewTimerForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
            runCatching {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(NOTIF_ID_STEP)
            }
        }

        fun startPreheat(
            context: Context,
            profileName: String,
            currentTempC: Double,
            targetTempC: Double,
            isReady: Boolean = false,
            autoBrewArmed: Boolean = false,
            yieldGrams: Double = 0.0
        ) {
            val intent = Intent(context, BrewTimerForegroundService::class.java).apply {
                action = ACTION_START_PREHEAT
                putExtra(EXTRA_PROFILE_NAME, profileName)
                putExtra(EXTRA_CURRENT_TEMP_C, currentTempC)
                putExtra(EXTRA_TARGET_TEMP_C, targetTempC)
                putExtra(EXTRA_PREHEAT_READY, isReady)
                putExtra(EXTRA_AUTOBREW, autoBrewArmed)
                putExtra(EXTRA_PREHEAT_YIELD, yieldGrams)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun updatePreheat(
            context: Context,
            profileName: String,
            currentTempC: Double,
            targetTempC: Double,
            isReady: Boolean,
            autoBrewArmed: Boolean = false,
            yieldGrams: Double = 0.0
        ) {
            val intent = Intent(context, BrewTimerForegroundService::class.java).apply {
                action = ACTION_UPDATE_PREHEAT
                putExtra(EXTRA_PROFILE_NAME, profileName)
                putExtra(EXTRA_CURRENT_TEMP_C, currentTempC)
                putExtra(EXTRA_TARGET_TEMP_C, targetTempC)
                putExtra(EXTRA_PREHEAT_READY, isReady)
                putExtra(EXTRA_AUTOBREW, autoBrewArmed)
                putExtra(EXTRA_PREHEAT_YIELD, yieldGrams)
            }
            runCatching { context.startService(intent) }
        }

        fun notifyPreheatReady(
            context: Context,
            profileName: String,
            currentTempC: Double,
            targetTempC: Double,
            autoBrewArmed: Boolean = false,
            yieldGrams: Double = 0.0
        ) {
            val intent = Intent(context, BrewTimerForegroundService::class.java).apply {
                action = ACTION_PREHEAT_READY
                putExtra(EXTRA_AUTOBREW, autoBrewArmed)
                putExtra(EXTRA_PREHEAT_YIELD, yieldGrams)
                putExtra(EXTRA_PROFILE_NAME, profileName)
                putExtra(EXTRA_CURRENT_TEMP_C, currentTempC)
                putExtra(EXTRA_TARGET_TEMP_C, targetTempC)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stopPreheat(context: Context) {
            val intent = Intent(context, BrewTimerForegroundService::class.java).apply {
                action = ACTION_STOP_PREHEAT
            }
            runCatching { context.startService(intent) }
            runCatching {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(NOTIF_ID_PREHEAT)
                nm.cancel(NOTIF_ID_PREHEAT_READY)
            }
        }
    }
}

package com.brewledger.app.meticulous

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

/**
 * Monitors a Meticulous Espresso machine over local Wi-Fi:
 * 1. Connects to Engine.IO v4 / Socket.IO v4 WebSocket (`/socket.io/?EIO=4&transport=websocket`)
 *    for real-time `status` sensor events (pressure, flow, weight, temperature, extracting state).
 * 2. Automatically falls back to lightweight REST polling (`/api/v1/history/current` & `/api/v1/history/last`)
 *    if WebSocket is unavailable, and emits [shotCompletedEvents] whenever an extraction completes.
 * 3. Automatically enters [MeticulousConnectionStatus.STANDBY] after [DEFAULT_IDLE_TIMEOUT_MILLIS]
 *    of user & machine inactivity, closing the WebSocket and evicting pooled HTTP keep-alive sockets
 *    so the Meticulous machine can enter sleep mode cleanly.
 */
class MeticulousLiveMonitor(
    private val apiClient: MeticulousApiClient,
    private val wsClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val _liveState = MutableStateFlow(MeticulousLiveState())
    val liveState: StateFlow<MeticulousLiveState> = _liveState.asStateFlow()

    private val _shotCompletedEvents = MutableSharedFlow<String?>(extraBufferCapacity = 4)
    val shotCompletedEvents: SharedFlow<String?> = _shotCompletedEvents.asSharedFlow()

    private val sessionGeneration = AtomicLong(0L)
    private var monitorJob: Job? = null
    @Volatile
    private var activeBaseUrl: String? = null
    @Volatile
    private var activeWebSocket: WebSocket? = null
    @Volatile
    private var wasExtracting: Boolean = false
    @Volatile
    private var lastActivityMillis: Long = System.currentTimeMillis()
    @Volatile
    private var lastObservedWeightGrams: Double = 0.0
    private var lastObservedShotId: String? = null
    private var lastWsAttemptMillis: Long = 0L
    private val liveExtractionSamples = ArrayList<ShotTelemetryPoint>(256)
    private var lastLiveSampleElapsedSec: Double = -1.0

    private val teardownScope = CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
    private val monitorExceptionHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, _ ->
        _liveState.value = _liveState.value.copy(status = MeticulousConnectionStatus.DISCONNECTED)
    }

    fun notifyUserActivity() {
        lastActivityMillis = System.currentTimeMillis()
    }

    fun start(
        scope: CoroutineScope,
        baseUrl: String,
        isKeepAwakeActive: () -> Boolean = { false },
        idleTimeoutMillis: Long = DEFAULT_IDLE_TIMEOUT_MILLIS
    ) {
        val validBase = apiClient.normalizeAndValidateBaseUrl(baseUrl).getOrElse { err ->
            stop()
            _liveState.value = MeticulousLiveState(
                status = MeticulousConnectionStatus.ERROR,
                errorMessage = err.message
            )
            return
        }
        // Already live on the same machine: keep the socket (no teardown, no CONNECTING flash).
        val st = _liveState.value.status
        if (monitorJob?.isActive == true && activeBaseUrl == validBase && activeWebSocket != null &&
            (st == MeticulousConnectionStatus.CONNECTED || st == MeticulousConnectionStatus.EXTRACTING)
        ) {
            notifyUserActivity()
            return
        }
        stop()
        activeBaseUrl = validBase
        val generation = sessionGeneration.incrementAndGet()

        lastActivityMillis = System.currentTimeMillis()
        lastObservedWeightGrams = 0.0
        synchronized(liveExtractionSamples) {
            liveExtractionSamples.clear()
            lastLiveSampleElapsedSec = -1.0
        }
        _liveState.value = MeticulousLiveState(status = MeticulousConnectionStatus.CONNECTING)

        monitorJob = scope.launch(Dispatchers.IO + monitorExceptionHandler) {
            // Initial device handshake & baseline last-shot ID + active loaded profile
            val deviceInfo = apiClient.getDeviceInfo(validBase).getOrNull()
            if (!isActive || sessionGeneration.get() != generation) return@launch
            val loadedProfileName = apiClient.getLastProfile(validBase).getOrNull()?.name.orEmpty()
            if (!isActive || sessionGeneration.get() != generation) return@launch
            if (deviceInfo != null) {
                _liveState.value = _liveState.value.copy(
                    status = MeticulousConnectionStatus.CONNECTED,
                    machineName = deviceInfo.name.ifBlank { deviceInfo.hostname },
                    firmware = deviceInfo.softwareVersion ?: deviceInfo.firmware.orEmpty(),
                    activeProfileName = loadedProfileName.ifBlank { _liveState.value.activeProfileName },
                    errorMessage = null
                )
            } else {
                _liveState.value = _liveState.value.copy(status = MeticulousConnectionStatus.DISCONNECTED)
            }
            lastObservedShotId = apiClient.getLastShot(validBase).getOrNull()?.id
            if (!isActive || sessionGeneration.get() != generation) return@launch

            lastWsAttemptMillis = System.currentTimeMillis()
            openSocketIo(validBase, generation)

            // Companion loop: enforces inactivity auto-sleep, serves as fallback if WS drops,
            // and automatically re-attempts WebSocket every 15s when the machine wakes back up.
            while (isActive && sessionGeneration.get() == generation) {
                delay(2_500L)
                if (!isActive || sessionGeneration.get() != generation) break

                val now = System.currentTimeMillis()
                val currentState = _liveState.value
                val machineBusy = wasExtracting ||
                    currentState.status == MeticulousConnectionStatus.EXTRACTING ||
                    isMachineHeatingOrReady(currentState) ||
                    isKeepAwakeActive()

                if (machineBusy) {
                    lastActivityMillis = now
                } else if (idleTimeoutMillis > 0L && now - lastActivityMillis >= idleTimeoutMillis) {
                    enterStandby(generation)
                    break
                }

                if (activeWebSocket == null && sessionGeneration.get() == generation) {
                    val current = apiClient.getCurrentShot(validBase)
                    if (!isActive || sessionGeneration.get() != generation) break
                    if (current.isSuccess) {
                        val pollNow = System.currentTimeMillis()
                        if (pollNow - lastWsAttemptMillis >= WS_RECONNECT_INTERVAL_MILLIS) {
                            lastWsAttemptMillis = pollNow
                            openSocketIo(validBase, generation)
                        }
                        val entry = current.getOrNull()
                        if (entry != null) {
                            val latest = entry.data?.lastOrNull()
                            wasExtracting = true
                            lastActivityMillis = pollNow
                            _liveState.value = _liveState.value.copy(
                                status = MeticulousConnectionStatus.EXTRACTING,
                                activeProfileName = entry.profile?.name ?: entry.name,
                                pressureBar = latest?.shot?.pressure ?: 0.0,
                                flowMlPerSec = latest?.shot?.gravimetricFlow ?: latest?.shot?.flow ?: 0.0,
                                weightGrams = latest?.shot?.weight ?: 0.0,
                                temperatureC = latest?.shot?.temperature ?: entry.profile?.temperature ?: 0.0,
                                elapsedSeconds = (latest?.time ?: 0L) / 1000.0,
                                errorMessage = null
                            )
                        } else {
                            val lastShot = apiClient.getLastShot(validBase).getOrNull()
                            if (!isActive || sessionGeneration.get() != generation) break
                            val newId = lastShot?.id
                            if (wasExtracting || (newId != null && lastObservedShotId != null && newId != lastObservedShotId)) {
                                wasExtracting = false
                                lastObservedShotId = newId
                                lastActivityMillis = pollNow
                                _shotCompletedEvents.tryEmit(newId)
                            } else if (lastObservedShotId == null && newId != null) {
                                lastObservedShotId = newId
                            }
                            _liveState.value = _liveState.value.copy(
                                status = MeticulousConnectionStatus.CONNECTED,
                                errorMessage = null
                            )
                        }
                    } else {
                        _liveState.value = _liveState.value.copy(
                            status = MeticulousConnectionStatus.DISCONNECTED,
                            errorMessage = current.exceptionOrNull()?.message
                        )
                    }
                }
            }
        }
    }

    private fun enterStandby(expectedGeneration: Long) {
        if (!sessionGeneration.compareAndSet(expectedGeneration, expectedGeneration + 1L)) return
        teardownSockets()
        wasExtracting = false
        _liveState.value = MeticulousLiveState(status = MeticulousConnectionStatus.STANDBY)
    }

    fun stop(disabled: Boolean = false) {
        sessionGeneration.incrementAndGet()
        monitorJob?.cancel()
        monitorJob = null
        activeBaseUrl = null
        teardownSockets()
        wasExtracting = false
        _liveState.value = MeticulousLiveState(
            status = if (disabled) MeticulousConnectionStatus.DISABLED else MeticulousConnectionStatus.DISCONNECTED
        )
    }

    private fun teardownSockets() {
        val ws = activeWebSocket
        activeWebSocket = null
        teardownScope.launch {
            runCatching { ws?.close(1000, "Stopped") }
            runCatching { wsClient.connectionPool.evictAll() }
            runCatching { apiClient.evictIdleConnections() }
        }
    }

    private fun isMachineHeatingOrReady(state: MeticulousLiveState): Boolean {
        val m = state.machineState.lowercase(Locale.ROOT)
        val s = state.stageName.lowercase(Locale.ROOT)
        return m.contains("heat") || m.contains("warm") || m.contains("click") || m.contains("ready") ||
            s.contains("heat") || s.contains("preheat") || s.contains("click") || s.contains("ready")
    }

    private fun openSocketIo(validBase: String, generation: Long) {
        if (sessionGeneration.get() != generation) return
        val wsUrl = validBase
            .replaceFirst("https://", "wss://")
            .replaceFirst("http://", "ws://") + "/socket.io/?EIO=4&transport=websocket"

        val request = Request.Builder().url(wsUrl).build()
        val ws = wsClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (sessionGeneration.get() != generation) {
                    webSocket.close(1000, "Stale session")
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (sessionGeneration.get() != generation) {
                    webSocket.close(1000, "Stale session")
                    return
                }
                when {
                    text.startsWith("0") -> {
                        // Engine.IO OPEN -> send Socket.IO CONNECT to default namespace
                        webSocket.send("40")
                    }
                    text == "2" -> {
                        // Engine.IO PING -> PONG
                        webSocket.send("3")
                    }
                    text.startsWith("40") -> {
                        _liveState.value = _liveState.value.copy(
                            status = MeticulousConnectionStatus.CONNECTED,
                            errorMessage = null
                        )
                    }
                    text.startsWith("42") -> {
                        handleSocketIoEvent(text.substring(2), generation)
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (activeWebSocket === webSocket) {
                    activeWebSocket = null
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (activeWebSocket === webSocket) {
                    activeWebSocket = null
                }
            }
        })
        if (sessionGeneration.get() != generation) {
            ws.close(1000, "Stale session")
        } else {
            activeWebSocket = ws
        }
    }

    private fun handleSocketIoEvent(payloadJson: String, generation: Long) {
        if (sessionGeneration.get() != generation) return
        try {
            val array = json.parseToJsonElement(payloadJson) as? JsonArray ?: return
            if (array.size < 2) return
            val eventName = array[0].jsonPrimitive.content
            if (eventName != "status") return

            val statusData = json.decodeFromJsonElement(MeticulousLiveStatus.serializer(), array[1])
            val nowExtracting = statusData.extracting
            val prevExtracting = wasExtracting
            wasExtracting = nowExtracting

            // Reset inactivity timer if scale weight changes noticeably (> 0.3g) or machine is extracting
            val newWeight = statusData.sensors.w
            if (nowExtracting || abs(newWeight - lastObservedWeightGrams) > SCALE_ACTIVITY_DELTA_G) {
                lastObservedWeightGrams = newWeight
                lastActivityMillis = System.currentTimeMillis()
            }

            val elapsedSec = (if (statusData.profileTime > 0L) statusData.profileTime else statusData.time) / 1000.0
            val flowVal = if (statusData.sensors.g > 0.0) statusData.sensors.g else statusData.sensors.f
            val updatedSamples: List<ShotTelemetryPoint> = synchronized(liveExtractionSamples) {
                if (nowExtracting) {
                    if (!prevExtracting || elapsedSec < lastLiveSampleElapsedSec - 1.0) {
                        liveExtractionSamples.clear()
                        lastLiveSampleElapsedSec = -1.0
                    }
                    if (lastLiveSampleElapsedSec < 0.0 || (elapsedSec - lastLiveSampleElapsedSec) >= LIVE_SAMPLE_INTERVAL_SEC) {
                        if (liveExtractionSamples.size >= MAX_LIVE_SAMPLES) {
                            liveExtractionSamples.removeAt(0)
                        }
                        liveExtractionSamples.add(
                            ShotTelemetryPoint(
                                t = elapsedSec,
                                p = statusData.sensors.p.coerceAtLeast(0.0),
                                f = flowVal.coerceAtLeast(0.0),
                                w = newWeight.coerceAtLeast(0.0),
                                temp = statusData.sensors.t.takeIf { it > 1.0 },
                                s = statusData.name.takeIf { it.isNotBlank() }
                            )
                        )
                        lastLiveSampleElapsedSec = elapsedSec
                    }
                    liveExtractionSamples.toList()
                } else {
                    if (liveExtractionSamples.isNotEmpty()) {
                        liveExtractionSamples.clear()
                        lastLiveSampleElapsedSec = -1.0
                    }
                    emptyList()
                }
            }

            val resolvedProfile = statusData.profile.ifBlank { statusData.loadedProfile.orEmpty() }
                .ifBlank { _liveState.value.activeProfileName }

            _liveState.value = _liveState.value.copy(
                status = if (nowExtracting) MeticulousConnectionStatus.EXTRACTING else MeticulousConnectionStatus.CONNECTED,
                activeProfileName = resolvedProfile,
                machineState = statusData.state.ifBlank { if (nowExtracting) "brewing" else "idle" },
                stageName = statusData.name,
                pressureBar = statusData.sensors.p,
                flowMlPerSec = flowVal,
                weightGrams = newWeight,
                temperatureC = statusData.sensors.t,
                elapsedSeconds = elapsedSec,
                liveSamples = updatedSamples,
                errorMessage = null
            )

            if (prevExtracting && !nowExtracting) {
                lastActivityMillis = System.currentTimeMillis()
                _shotCompletedEvents.tryEmit(statusData.id)
            }
        } catch (_: Exception) {
            // Ignore malformed or unrecognized event payloads
        }
    }

    companion object {
        private const val WS_RECONNECT_INTERVAL_MILLIS = 15_000L
        /** Default inactivity timeout before dropping the live connection so Meticulous can sleep. */
        const val DEFAULT_IDLE_TIMEOUT_MILLIS = 3 * 60 * 1000L
        private const val SCALE_ACTIVITY_DELTA_G = 0.3
        private const val LIVE_SAMPLE_INTERVAL_SEC = 0.25
        private const val MAX_LIVE_SAMPLES = 240
    }
}

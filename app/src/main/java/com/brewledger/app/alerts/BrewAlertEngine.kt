package com.brewledger.app.alerts

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import com.brewledger.app.data.PourStep
import com.brewledger.app.ui.TimerPhase
import com.brewledger.app.ui.i18n.AppLanguage
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

data class AlertSettings(
    val soundEnabled: Boolean = true,
    val voiceEnabled: Boolean = false,
    val hapticEnabled: Boolean = true
)

class AlertPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("brewlog_prefs", Context.MODE_PRIVATE)

    fun load(): AlertSettings = AlertSettings(
        soundEnabled = prefs.getBoolean(KEY_SOUND, true),
        voiceEnabled = prefs.getBoolean(KEY_VOICE, false),
        hapticEnabled = prefs.getBoolean(KEY_HAPTIC, true)
    )

    fun save(settings: AlertSettings) {
        prefs.edit()
            .putBoolean(KEY_SOUND, settings.soundEnabled)
            .putBoolean(KEY_VOICE, settings.voiceEnabled)
            .putBoolean(KEY_HAPTIC, settings.hapticEnabled)
            .apply()
    }

    companion object {
        private const val KEY_SOUND = "alert_sound_enabled"
        private const val KEY_VOICE = "alert_voice_enabled"
        private const val KEY_HAPTIC = "alert_haptic_enabled"
    }
}

sealed interface BrewAlertEvent {
    data class CountdownTick(val secondsRemaining: Int) : BrewAlertEvent
    data class FilterStageStart(val step: PourStep) : BrewAlertEvent
    data object FilterTargetReached : BrewAlertEvent
    data object EspressoBloomStart : BrewAlertEvent
    data object EspressoBloomEnd : BrewAlertEvent
    data object EspressoTargetReached : BrewAlertEvent
    data class MeticulousPreheatReady(val profileName: String) : BrewAlertEvent
}

/**
 * Pure, de-duplicated alert tracker so a 100ms timer loop never fires the same
 * stage, countdown second, or target-reached cue twice.
 */
class BrewTimerAlertTracker {
    private var lastFilterStageIndex: Int = -1
    private var lastCountdownKey: String? = null
    private var filterTargetFired: Boolean = false

    private var espressoBloomStartFired: Boolean = false
    private var espressoBloomEndFired: Boolean = false
    private var espressoTargetFired: Boolean = false

    fun reset() {
        lastFilterStageIndex = -1
        lastCountdownKey = null
        filterTargetFired = false
        espressoBloomStartFired = false
        espressoBloomEndFired = false
        espressoTargetFired = false
    }

    fun evaluateFilterTick(
        elapsedSeconds: Double,
        schedule: List<PourStep>,
        targetDrawdownSeconds: Double = 180.0
    ): List<BrewAlertEvent> {
        if (schedule.isEmpty()) return emptyList()
        val events = mutableListOf<BrewAlertEvent>()

        val currentStageIdx = schedule.indexOfLast { elapsedSeconds >= it.startSeconds }
        if (currentStageIdx > lastFilterStageIndex && currentStageIdx >= 0) {
            lastFilterStageIndex = currentStageIdx
            events.add(BrewAlertEvent.FilterStageStart(schedule[currentStageIdx]))
        }

        val nextStep = schedule.firstOrNull { it.startSeconds > elapsedSeconds }
        if (nextStep != null) {
            val remaining = nextStep.startSeconds - elapsedSeconds
            if (remaining > 0.0 && remaining <= 3.0) {
                val secBucket = kotlin.math.ceil(remaining).toInt().coerceIn(1, 3)
                val key = "${nextStep.number}:$secBucket"
                if (key != lastCountdownKey) {
                    lastCountdownKey = key
                    events.add(BrewAlertEvent.CountdownTick(secBucket))
                }
            }
        }

        if (!filterTargetFired && targetDrawdownSeconds > 0.0 && elapsedSeconds >= targetDrawdownSeconds) {
            filterTargetFired = true
            events.add(BrewAlertEvent.FilterTargetReached)
        }

        return events
    }

    fun evaluateEspressoTick(
        elapsedSeconds: Double,
        phase: TimerPhase,
        configuredBloomSeconds: Double,
        targetMaxSeconds: Double
    ): List<BrewAlertEvent> {
        val events = mutableListOf<BrewAlertEvent>()

        if (phase == TimerPhase.PRE_INFUSION && !espressoBloomStartFired) {
            espressoBloomStartFired = true
            events.add(BrewAlertEvent.EspressoBloomStart)
        }

        if (phase == TimerPhase.PRE_INFUSION && configuredBloomSeconds > 0.0) {
            val remaining = configuredBloomSeconds - elapsedSeconds
            if (remaining > 0.0 && remaining <= 3.0) {
                val secBucket = kotlin.math.ceil(remaining).toInt().coerceIn(1, 3)
                val key = "bloom:$secBucket"
                if (key != lastCountdownKey) {
                    lastCountdownKey = key
                    events.add(BrewAlertEvent.CountdownTick(secBucket))
                }
            }
            if (!espressoBloomEndFired && elapsedSeconds >= configuredBloomSeconds) {
                espressoBloomEndFired = true
                events.add(BrewAlertEvent.EspressoBloomEnd)
            }
        }

        if (!espressoTargetFired && targetMaxSeconds > 0.0 && elapsedSeconds >= targetMaxSeconds) {
            espressoTargetFired = true
            events.add(BrewAlertEvent.EspressoTargetReached)
        }

        return events
    }
}

/**
 * Zero-dependency native Android alert engine:
 * - Synthesizes warm chimes & ticks via AudioTrack PCM (no external audio files)
 * - Speaks localized cues via Android TextToSpeech (EN / FR / ZH)
 * - Triggers haptic feedback via Vibrator / VibratorManager
 */
class BrewAlertEngine(context: Context) {
    private val appContext = context.applicationContext
    private val audioExecutor = Executors.newSingleThreadExecutor()

    @Volatile
    private var ttsReady = false
    private var tts: TextToSpeech? = null

    init {
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                ttsReady = (status == TextToSpeech.SUCCESS)
            }
        }
    }

    fun dispatch(
        event: BrewAlertEvent,
        settings: AlertSettings,
        language: AppLanguage
    ) {
        when (event) {
            is BrewAlertEvent.CountdownTick -> {
                if (settings.soundEnabled) playCountdownTick()
                if (settings.hapticEnabled) vibrateTick()
            }
            is BrewAlertEvent.FilterStageStart -> {
                if (settings.soundEnabled) playStageChime()
                if (settings.hapticEnabled) vibrateStageStart()
                if (settings.voiceEnabled) {
                    speak(filterStageVoiceText(event.step, language), language)
                }
            }
            BrewAlertEvent.FilterTargetReached -> {
                if (settings.soundEnabled) playTargetReachedChime()
                if (settings.hapticEnabled) vibrateTargetReached()
                if (settings.voiceEnabled) {
                    speak(filterTargetVoiceText(language), language)
                }
            }
            BrewAlertEvent.EspressoBloomStart -> {
                if (settings.soundEnabled) playStageChime()
                if (settings.hapticEnabled) vibrateStageStart()
                if (settings.voiceEnabled) {
                    speak(espressoBloomStartVoiceText(language), language)
                }
            }
            BrewAlertEvent.EspressoBloomEnd -> {
                if (settings.soundEnabled) playStageChime()
                if (settings.hapticEnabled) vibrateStageStart()
                if (settings.voiceEnabled) {
                    speak(espressoBloomEndVoiceText(language), language)
                }
            }
            BrewAlertEvent.EspressoTargetReached -> {
                if (settings.soundEnabled) playTargetReachedChime()
                if (settings.hapticEnabled) vibrateTargetReached()
                if (settings.voiceEnabled) {
                    speak(espressoTargetVoiceText(language), language)
                }
            }
            is BrewAlertEvent.MeticulousPreheatReady -> {
                if (settings.soundEnabled) playTargetReachedChime()
                if (settings.hapticEnabled) vibrateTargetReached()
                if (settings.voiceEnabled) {
                    val voice = when (language) {
                        AppLanguage.FRENCH -> "Meticulous prête à extraire."
                        AppLanguage.CHINESE -> "Meticulous 预热完成，可以萃取。"
                        AppLanguage.ENGLISH -> "Meticulous is ready to brew."
                    }
                    speak(voice, language)
                }
            }
        }
    }

    /**
     * Crisp scale target-weight confirmation beep (triggered when Meticulous scale weight is within ±0.1g of target).
     */
    fun playTargetWeightBeep(settings: AlertSettings) {
        if (settings.soundEnabled) {
            audioExecutor.execute {
                val first = synthesizeTone(freqHz = 1318.51, durationMs = 75, volume = 0.72, decayRate = 18.0, addHarmonic = true)
                val gap = ShortArray((SAMPLE_RATE * 0.025).toInt())
                val second = synthesizeTone(freqHz = 1760.0, durationMs = 115, volume = 0.78, decayRate = 14.0, addHarmonic = true)
                playPcm(first + gap + second)
            }
        }
        if (settings.hapticEnabled) {
            vibrateTick()
        }
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
    }

    private fun speak(text: String, language: AppLanguage) {
        if (!ttsReady) return
        val engine = tts ?: return
        runCatching {
            val locale = when (language) {
                AppLanguage.CHINESE -> Locale.SIMPLIFIED_CHINESE
                AppLanguage.FRENCH -> Locale.FRENCH
                AppLanguage.ENGLISH -> Locale.US
            }
            engine.language = locale
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "brew_cue_${System.nanoTime()}")
        }
    }

    private fun filterStageVoiceText(step: PourStep, language: AppLanguage): String = when (language) {
        AppLanguage.CHINESE -> if (step.number == 1) {
            "开始闷蒸，注水至 ${step.targetGrams} 克"
        } else {
            "第 ${step.number} 段注水，目标 ${step.targetGrams} 克"
        }
        AppLanguage.FRENCH -> if (step.number == 1) {
            "Début du bloom, versez jusqu'à ${step.targetGrams} grammes"
        } else {
            "Versement ${step.number}, objectif ${step.targetGrams} grammes"
        }
        AppLanguage.ENGLISH -> if (step.number == 1) {
            "Start bloom, pour to ${step.targetGrams} grams"
        } else {
            "Pour ${step.number}, target ${step.targetGrams} grams"
        }
    }

    private fun filterTargetVoiceText(language: AppLanguage): String = when (language) {
        AppLanguage.CHINESE -> "已达目标萃取时间"
        AppLanguage.FRENCH -> "Temps d'extraction cible atteint"
        AppLanguage.ENGLISH -> "Target brew time reached"
    }

    private fun espressoBloomStartVoiceText(language: AppLanguage): String = when (language) {
        AppLanguage.CHINESE -> "开始预浸泡"
        AppLanguage.FRENCH -> "Début du bloom"
        AppLanguage.ENGLISH -> "Start bloom"
    }

    private fun espressoBloomEndVoiceText(language: AppLanguage): String = when (language) {
        AppLanguage.CHINESE -> "预浸泡结束，开始萃取"
        AppLanguage.FRENCH -> "Fin du bloom, début de l'extraction"
        AppLanguage.ENGLISH -> "Bloom complete, start extraction"
    }

    private fun espressoTargetVoiceText(language: AppLanguage): String = when (language) {
        AppLanguage.CHINESE -> "已达目标时长"
        AppLanguage.FRENCH -> "Temps cible atteint"
        AppLanguage.ENGLISH -> "Target time reached"
    }

    // === Synthesized PCM Audio (Zero External Assets, USAGE_MEDIA + MODE_STREAM) ===

    fun playPreviewChime() {
        playStageChime()
    }

    /** Subtle ascending chime + double haptic pulse when Meticulous finishes pre-heating and is ready to brew. */
    fun playMachineReadyChime(settings: AlertSettings) {
        if (settings.soundEnabled) {
            playStageChime()
        }
        if (settings.hapticEnabled) {
            vibrateStageStart()
        }
    }

    private fun playCountdownTick() {
        audioExecutor.execute {
            val pcm = synthesizeTone(freqHz = 720.0, durationMs = 55, volume = 0.55, decayRate = 32.0)
            playPcm(pcm)
        }
    }

    private fun playStageChime() {
        audioExecutor.execute {
            val first = synthesizeTone(freqHz = 523.25, durationMs = 130, volume = 0.78, decayRate = 10.0, addHarmonic = true)
            val gap = ShortArray((SAMPLE_RATE * 0.035).toInt())
            val second = synthesizeTone(freqHz = 783.99, durationMs = 240, volume = 0.85, decayRate = 7.5, addHarmonic = true)
            playPcm(first + gap + second)
        }
    }

    private fun playTargetReachedChime() {
        audioExecutor.execute {
            val chord = synthesizeChord(
                freqsHz = doubleArrayOf(523.25, 659.25, 783.99),
                durationMs = 440,
                volume = 0.82
            )
            playPcm(chord)
        }
    }

    private fun synthesizeTone(
        freqHz: Double,
        durationMs: Int,
        volume: Double,
        decayRate: Double,
        addHarmonic: Boolean = false
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs / 1000.0).toInt().coerceAtLeast(1)
        val samples = ShortArray(count)
        val attackSamples = (SAMPLE_RATE * 0.006).toInt().coerceAtLeast(1)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val attack = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
            val env = attack * exp(-decayRate * t)
            var wave = sin(2.0 * PI * freqHz * t)
            if (addHarmonic) {
                wave = 0.8 * wave + 0.2 * sin(2.0 * PI * (freqHz * 2.0) * t)
            }
            val value = (wave * env * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            samples[i] = value.toShort()
        }
        return samples
    }

    private fun synthesizeChord(
        freqsHz: DoubleArray,
        durationMs: Int,
        volume: Double
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs / 1000.0).toInt().coerceAtLeast(1)
        val samples = ShortArray(count)
        val attackSamples = (SAMPLE_RATE * 0.010).toInt().coerceAtLeast(1)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val attack = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
            val env = attack * exp(-5.5 * t)
            var sum = 0.0
            for (f in freqsHz) {
                sum += sin(2.0 * PI * f * t)
            }
            val normalized = sum / freqsHz.size
            val value = (normalized * env * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            samples[i] = value.toShort()
        }
        return samples
    }

    private fun playPcm(samples: ShortArray) {
        var track: AudioTrack? = null
        runCatching {
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)
            val bufferSize = maxOf(minBuf, samples.size * 2)

            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            track?.play()
            track?.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
            // Brief tail pad so hardware buffer finishes draining before stop()
            val tailSilence = ShortArray((SAMPLE_RATE * 0.06).toInt())
            track?.write(tailSilence, 0, tailSilence.size, AudioTrack.WRITE_BLOCKING)
            val waitMs = (samples.size * 1000L / SAMPLE_RATE) + 80L
            Thread.sleep(waitMs)
        }
        runCatching {
            track?.stop()
            track?.release()
        }
    }

    // === Haptics ===

    private fun vibrator(): Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    private fun vibrateTick() {
        runCatching {
            val v = vibrator() ?: return
            if (!v.hasVibrator()) return
            v.vibrate(VibrationEffect.createOneShot(40L, 120))
        }
    }

    private fun vibrateStageStart() {
        runCatching {
            val v = vibrator() ?: return
            if (!v.hasVibrator()) return
            v.vibrate(VibrationEffect.createWaveform(longArrayOf(0L, 120L, 60L, 120L), -1))
        }
    }

    private fun vibrateTargetReached() {
        runCatching {
            val v = vibrator() ?: return
            if (!v.hasVibrator()) return
            v.vibrate(VibrationEffect.createWaveform(longArrayOf(0L, 100L, 60L, 100L, 60L, 180L), -1))
        }
    }

    companion object {
        private const val SAMPLE_RATE = 44100
    }
}

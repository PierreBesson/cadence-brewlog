package com.brewledger.app.meticulous

import com.brewledger.app.data.PressureProfile
import com.brewledger.app.data.ShotProfileEntity
import com.brewledger.app.data.ShotTelemetryEntity
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class MeticulousDeviceInfo(
    val name: String = "",
    val hostname: String = "",
    val serial: String = "",
    val firmware: String? = null,
    @SerialName("software_version") val softwareVersion: String? = null,
    @SerialName("image_version") val imageVersion: String? = null,
    val color: String = ""
)

@Serializable
data class MeticulousProfileDisplay(
    val shortDescription: String? = null,
    val description: String? = null,
    val accentColor: String? = null,
    val image: String? = null
)

@Serializable
data class MeticulousVariable(
    val name: String = "",
    val key: String = "",
    val type: String = "",
    val value: Double = 0.0
)

@Serializable
data class MeticulousDynamics(
    val points: List<List<JsonElement>> = emptyList(),
    val over: String = "time",
    val interpolation: String = "linear"
)

@Serializable
data class MeticulousExitTrigger(
    val type: String = "",
    val value: JsonElement? = null,
    val relative: Boolean? = null,
    val comparison: String? = null
)

@Serializable
data class MeticulousLimit(
    val type: String = "",
    val value: JsonElement? = null
)

@Serializable
data class MeticulousStage(
    val name: String = "",
    val key: String = "",
    val type: String = "",
    @SerialName("temperature_delta") val temperatureDelta: Double? = null,
    val dynamics: MeticulousDynamics? = null,
    @SerialName("exit_triggers") val exitTriggers: List<MeticulousExitTrigger> = emptyList(),
    val limits: List<MeticulousLimit>? = null
)

@Serializable
data class MeticulousProfile(
    val id: String = "",
    val name: String = "",
    val author: String = "",
    @SerialName("author_id") val authorId: String = "",
    val display: MeticulousProfileDisplay? = null,
    @SerialName("last_changed") val lastChanged: Double? = null,
    val temperature: Double = 93.0,
    @SerialName("final_weight") val finalWeight: Double = 36.0,
    val variables: List<MeticulousVariable> = emptyList(),
    val stages: List<MeticulousStage> = emptyList()
)

data class ProfileQuickSummary(
    val temperatureC: Double?,
    val finalWeightG: Double?,
    val stageCount: Int,
    val variableCount: Int,
    val author: String,
    val accentColor: String?
)

@Serializable
data class MeticulousLastProfile(
    @SerialName("load_time") val loadTime: Double? = null,
    val profile: MeticulousProfile? = null
)

@Serializable
data class MeticulousShotSample(
    val pressure: Double? = null,
    val flow: Double? = null,
    val weight: Double? = null,
    val temperature: Double? = null,
    @SerialName("gravimetric_flow") val gravimetricFlow: Double? = null
)

@Serializable
data class MeticulousHistoryDataPoint(
    val shot: MeticulousShotSample = MeticulousShotSample(),
    val time: Long = 0L,
    val status: String = ""
)

@Serializable
data class MeticulousHistoryEntry(
    val id: String = "",
    @SerialName("db_key") val dbKey: Long? = null,
    val time: Double = 0.0,
    val file: String? = null,
    val name: String = "",
    val profile: MeticulousProfile? = null,
    val rating: String? = null,
    val data: List<MeticulousHistoryDataPoint>? = null
)

@Serializable
data class MeticulousHistoryResponse(
    val history: List<MeticulousHistoryEntry> = emptyList()
)

@Serializable
data class MeticulousLiveSensors(
    val p: Double = 0.0,
    val f: Double = 0.0,
    val w: Double = 0.0,
    val t: Double = 0.0,
    val g: Double = 0.0
)

@Serializable
data class MeticulousLiveStatus(
    val name: String = "",
    val sensors: MeticulousLiveSensors = MeticulousLiveSensors(),
    val time: Long = 0L,
    @SerialName("profile_time") val profileTime: Long = 0L,
    val profile: String = "",
    @SerialName("loaded_profile") val loadedProfile: String? = null,
    val id: String? = null,
    val state: String = "idle",
    val extracting: Boolean = false
)

/**
 * Compact internal time-series point serialized into ShotTelemetryEntity.samplesJson.
 */
@Serializable
data class ShotTelemetryPoint(
    val t: Double,
    val p: Double,
    val f: Double,
    val w: Double,
    val temp: Double? = null,
    val s: String? = null
)

data class ProfileStageSummary(
    val name: String,
    val type: String,
    val targetSummary: String,
    val exitSummary: String
)

data class ParsedMeticulousShot(
    val shotId: String?,
    val timestampMillis: Long,
    val profileName: String,
    val profileAuthor: String,
    val yieldGrams: Double,
    val timeSeconds: Double,
    val preInfusionSeconds: Double,
    val temperatureCelsius: Double,
    val pressureProfile: PressureProfile,
    val telemetry: ShotTelemetryEntity,
    val mappedProfile: ShotProfileEntity?
)

data class DiscoveredMachine(
    val name: String,
    val host: String,
    val port: Int,
    val baseUrl: String
)

enum class MeticulousConnectionStatus {
    DISABLED,
    DISCONNECTED,
    STANDBY,
    CONNECTING,
    CONNECTED,
    EXTRACTING,
    ERROR
}

data class MeticulousLiveState(
    val status: MeticulousConnectionStatus = MeticulousConnectionStatus.DISABLED,
    val machineName: String = "",
    val firmware: String = "",
    val activeProfileName: String = "",
    val machineState: String = "idle",
    val stageName: String = "",
    val targetTempC: Double? = null,
    val pressureBar: Double = 0.0,
    val flowMlPerSec: Double = 0.0,
    val weightGrams: Double = 0.0,
    val temperatureC: Double = 0.0,
    val elapsedSeconds: Double = 0.0,
    val liveSamples: List<ShotTelemetryPoint> = emptyList(),
    val errorMessage: String? = null
)

// === Meticulous Pour-Over Models ===

@Serializable
data class MeticulousPourOverSample(
    val t: Double = 0.0,
    val w: Double = 0.0,
    val f: Double = 0.0,
    val p: Int = 0
)

@Serializable
data class MeticulousPourOverPour(
    val number: Int = 1,
    val startTimeMs: Double = 0.0,
    val endTimeMs: Double = 0.0,
    val startWeightG: Double = 0.0,
    val endWeightG: Double = 0.0,
    val waterG: Double = 0.0,
    val averageFlowGps: Double = 0.0,
    val peakFlowGps: Double = 0.0
)

@Serializable
data class MeticulousPourOverRecipe(
    val profileId: String? = null,
    val profileName: String = "",
    val doseG: Double? = null,
    val temperatureC: Double? = null,
    val targetWaterG: Double? = null,
    val targetDurationMs: Double? = null
)

@Serializable
data class MeticulousPourOverMeasurements(
    val doseG: Double? = null,
    val waterTemperatureC: Double? = null,
    val waterPouredG: Double? = null,
    val beverageG: Double? = null
)

@Serializable
data class MeticulousPourOverEntry(
    val id: String = "",
    @SerialName("db_key") val dbKey: Long? = null,
    val time: Double = 0.0,
    val name: String = "",
    val recipe: MeticulousPourOverRecipe? = null,
    val measurements: MeticulousPourOverMeasurements? = null,
    val pours: List<MeticulousPourOverPour> = emptyList(),
    val samples: List<MeticulousPourOverSample> = emptyList()
)

@Serializable
data class MeticulousPourOverResponse(
    val history: List<MeticulousPourOverEntry> = emptyList()
)

@Serializable
data class PourMarker(
    val label: String,
    val timeSec: Double,
    val targetGrams: Int? = null
)

@Serializable
data class FilterTelemetryMeta(
    val mode: String = "",
    val pourMarkers: List<PourMarker> = emptyList()
)

data class ParsedPourOverSession(
    val shotId: String?,
    val timestampMillis: Long,
    val profileName: String,
    val doseGrams: Double?,
    val waterGrams: Double,
    val timeSeconds: Double,
    val temperatureCelsius: Double?,
    val pourCount: Int,
    val telemetry: ShotTelemetryEntity
)

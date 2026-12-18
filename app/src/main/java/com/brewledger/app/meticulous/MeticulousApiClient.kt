package com.brewledger.app.meticulous

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.util.Locale
import java.util.concurrent.TimeUnit

class MeticulousApiClient(
    private val httpClient: OkHttpClient = defaultClient()
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    /** Closes all idle HTTP keep-alive connections so the Meticulous machine can enter sleep mode. */
    fun evictIdleConnections() {
        runCatching { httpClient.connectionPool.evictAll() }
    }

    /**
     * Normalizes user input (e.g., `192.168.1.42`, `meticulous.local`, `http://192.168.1.42:8080/`)
     * and enforces that plain HTTP is only allowed for private LAN IPs, localhost, or `.local` mDNS hostnames.
     */
    fun normalizeAndValidateBaseUrl(rawInput: String): Result<String> {
        val trimmed = rawInput.trim().trimEnd('/')
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Machine address cannot be empty."))
        }
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "http://$trimmed"
        }
        val parsed = withScheme.toHttpUrlOrNull()
            ?: return Result.failure(IllegalArgumentException("Invalid machine URL: $rawInput"))

        if (parsed.scheme.equals("http", ignoreCase = true) && !isLocalNetworkHost(parsed.host)) {
            return Result.failure(
                IllegalArgumentException(
                    "Plain HTTP is restricted to local network addresses (192.168.x.x, 10.x.x.x, 172.16-31.x.x, localhost, or *.local)."
                )
            )
        }

        val portSuffix = if ((parsed.scheme == "http" && parsed.port == 80) ||
            (parsed.scheme == "https" && parsed.port == 443)
        ) {
            ""
        } else {
            ":${parsed.port}"
        }
        return Result.success("${parsed.scheme}://${parsed.host}$portSuffix")
    }

    suspend fun getDeviceInfo(baseUrl: String): Result<MeticulousDeviceInfo> = withContext(Dispatchers.IO) {
        val validBase = normalizeAndValidateBaseUrl(baseUrl).getOrElse { return@withContext Result.failure(it) }
        executeGet("$validBase/api/v1/machine") { body ->
            json.decodeFromString(MeticulousDeviceInfo.serializer(), body)
        }
    }

    suspend fun getLastShot(baseUrl: String): Result<MeticulousHistoryEntry?> = withContext(Dispatchers.IO) {
        val validBase = normalizeAndValidateBaseUrl(baseUrl).getOrElse { return@withContext Result.failure(it) }
        executeGet("$validBase/api/v1/history/last") { body ->
            val trimmed = body.trim()
            if (trimmed.isEmpty() || trimmed == "null") null
            else json.decodeFromString(MeticulousHistoryEntry.serializer(), trimmed)
        }
    }

    suspend fun getCurrentShot(baseUrl: String): Result<MeticulousHistoryEntry?> = withContext(Dispatchers.IO) {
        val validBase = normalizeAndValidateBaseUrl(baseUrl).getOrElse { return@withContext Result.failure(it) }
        executeGet("$validBase/api/v1/history/current") { body ->
            val trimmed = body.trim()
            if (trimmed.isEmpty() || trimmed == "null") null
            else json.decodeFromString(MeticulousHistoryEntry.serializer(), trimmed)
        }
    }

    suspend fun listHistory(baseUrl: String, maxResults: Int = 30): Result<List<MeticulousHistoryEntry>> =
        withContext(Dispatchers.IO) {
            val validBase = normalizeAndValidateBaseUrl(baseUrl).getOrElse { return@withContext Result.failure(it) }
            val url = "$validBase/api/v1/history?max_results=$maxResults&dump_data=false"
            executeGet(url) { body ->
                json.decodeFromString(MeticulousHistoryResponse.serializer(), body).history
            }
        }

    suspend fun fetchShotsByIds(
        baseUrl: String,
        shotIds: List<String>
    ): Result<List<MeticulousHistoryEntry>> = withContext(Dispatchers.IO) {
        if (shotIds.isEmpty()) return@withContext Result.success(emptyList())
        val validBase = normalizeAndValidateBaseUrl(baseUrl).getOrElse { return@withContext Result.failure(it) }
        val payload = buildJsonObject {
            putJsonArray("ids") {
                shotIds.forEach { id -> add(kotlinx.serialization.json.JsonPrimitive(id)) }
            }
            put("dump_data", true)
        }.toString()

        executePost("$validBase/api/v1/history", payload) { body ->
            json.decodeFromString(MeticulousHistoryResponse.serializer(), body).history
        }
    }

    suspend fun fetchAllProfiles(baseUrl: String): Result<List<MeticulousProfile>> = withContext(Dispatchers.IO) {
        val validBase = normalizeAndValidateBaseUrl(baseUrl).getOrElse { return@withContext Result.failure(it) }
        executeGet("$validBase/api/v1/profile/list?full=true") { body ->
            json.decodeFromString(ListSerializer(MeticulousProfile.serializer()), body)
        }
    }

    suspend fun fetchAllProfilesWithRaw(baseUrl: String): Result<List<Pair<MeticulousProfile, String>>> =
        withContext(Dispatchers.IO) {
            val validBase = normalizeAndValidateBaseUrl(baseUrl).getOrElse { return@withContext Result.failure(it) }
            executeGet("$validBase/api/v1/profile/list?full=true") { body ->
                val arr = json.parseToJsonElement(body) as? kotlinx.serialization.json.JsonArray
                    ?: throw IOException("Expected JSON array from /api/v1/profile/list?full=true")
                arr.mapNotNull { el ->
                    runCatching {
                        val profile = json.decodeFromJsonElement(MeticulousProfile.serializer(), el)
                        val cleanRaw = MeticulousProfilePatcher.stripLargeBase64Image(el.toString())
                        profile to cleanRaw
                    }.getOrNull()
                }
            }
        }

    suspend fun getProfileRaw(baseUrl: String, profileId: String): Result<String> = withContext(Dispatchers.IO) {
        val validBase = normalizeAndValidateBaseUrl(baseUrl).getOrElse { return@withContext Result.failure(it) }
        val encodedId = java.net.URLEncoder.encode(profileId.trim(), "UTF-8")
        executeGet("$validBase/api/v1/profile/get/$encodedId") { body -> body }
    }

    suspend fun getLastProfile(baseUrl: String): Result<MeticulousProfile?> = withContext(Dispatchers.IO) {
        val validBase = normalizeAndValidateBaseUrl(baseUrl).getOrElse { return@withContext Result.failure(it) }
        executeGet("$validBase/api/v1/profile/last") { body ->
            val trimmed = body.trim()
            if (trimmed.isEmpty() || trimmed == "null") null
            else json.decodeFromString(MeticulousLastProfile.serializer(), trimmed).profile
        }
    }

    suspend fun tareScale(baseUrl: String): Result<Unit> = withContext(Dispatchers.IO) {
        val validBase = normalizeAndValidateBaseUrl(baseUrl).getOrElse { return@withContext Result.failure(it) }
        executeGet("$validBase/api/v1/action/tare") { Unit }
    }

    suspend fun loadProfileById(baseUrl: String, profileId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val validBase = normalizeAndValidateBaseUrl(baseUrl).getOrElse { return@withContext Result.failure(it) }
        val encodedId = java.net.URLEncoder.encode(profileId.trim(), "UTF-8")
        executeGet("$validBase/api/v1/profile/load/$encodedId") { Unit }
    }

    /**
     * Loads an arbitrary / patched Meticulous profile JSON onto the machine without overwriting
     * the saved profile library (`POST /api/v1/profile/load`).
     */
    suspend fun loadProfileFromJson(baseUrl: String, profileJson: String): Result<Unit> = withContext(Dispatchers.IO) {
        val validBase = normalizeAndValidateBaseUrl(baseUrl).getOrElse { return@withContext Result.failure(it) }
        executePost("$validBase/api/v1/profile/load", profileJson) { Unit }
    }

    /**
     * Saves a profile JSON into the Meticulous machine's profile library (`POST /api/v1/profile/save`).
     */
    suspend fun saveProfile(baseUrl: String, profileJson: String): Result<Unit> = withContext(Dispatchers.IO) {
        val validBase = normalizeAndValidateBaseUrl(baseUrl).getOrElse { return@withContext Result.failure(it) }
        executePost("$validBase/api/v1/profile/save", profileJson) { Unit }
    }

    /**
     * Pushes a shot rating (`"like"`, `"dislike"`, or `null` to clear) to Meticulous history
     * (`POST /api/v1/history/rating/{shot_id}`).
     */
    suspend fun rateShot(baseUrl: String, shotId: String, rating: String?): Result<Unit> = withContext(Dispatchers.IO) {
        val validBase = normalizeAndValidateBaseUrl(baseUrl).getOrElse { return@withContext Result.failure(it) }
        val cleanId = shotId.trim()
        if (cleanId.isEmpty() || cleanId.startsWith("pourover:")) {
            return@withContext Result.failure(IllegalArgumentException("Unsupported shot ID for rating: $shotId"))
        }
        val normalizedRating = when (rating?.lowercase(Locale.US)) {
            "like" -> "like"
            "dislike" -> "dislike"
            null, "" -> null
            else -> return@withContext Result.failure(IllegalArgumentException("Invalid rating: $rating"))
        }
        val encodedId = java.net.URLEncoder.encode(cleanId, "UTF-8")
        val payload = buildJsonObject {
            if (normalizedRating == null) {
                put("rating", kotlinx.serialization.json.JsonNull)
            } else {
                put("rating", normalizedRating)
            }
        }.toString()
        executePost("$validBase/api/v1/history/rating/$encodedId", payload) { Unit }
    }

    suspend fun executeAction(baseUrl: String, action: String): Result<Unit> = withContext(Dispatchers.IO) {
        val validBase = normalizeAndValidateBaseUrl(baseUrl).getOrElse { return@withContext Result.failure(it) }
        val cleanAction = action.trim().lowercase(Locale.US)
        executeGet("$validBase/api/v1/action/$cleanAction") { Unit }
    }

    suspend fun getLastPourOver(baseUrl: String): Result<MeticulousPourOverEntry?> = withContext(Dispatchers.IO) {
        val validBase = normalizeAndValidateBaseUrl(baseUrl).getOrElse { return@withContext Result.failure(it) }
        executeGet("$validBase/api/v1/history/pour-over/last") { body ->
            val trimmed = body.trim()
            if (trimmed.isEmpty() || trimmed == "null") null
            else json.decodeFromString(MeticulousPourOverEntry.serializer(), trimmed)
        }
    }

    suspend fun listPourOverHistory(
        baseUrl: String,
        maxResults: Int = 20
    ): Result<List<MeticulousPourOverEntry>> = withContext(Dispatchers.IO) {
        val validBase = normalizeAndValidateBaseUrl(baseUrl).getOrElse { return@withContext Result.failure(it) }
        executeGet("$validBase/api/v1/history/pour-over?max_results=$maxResults") { body ->
            val trimmed = body.trim()
            if (trimmed.isEmpty() || trimmed == "null") {
                emptyList()
            } else if (trimmed.startsWith("[")) {
                json.decodeFromString(ListSerializer(MeticulousPourOverEntry.serializer()), trimmed)
            } else {
                json.decodeFromString(MeticulousPourOverResponse.serializer(), trimmed).history
            }
        }
    }

    private fun <T> executeGet(url: String, parser: (String) -> T): Result<T> {
        val request = Request.Builder()
            .url(url)
            .get()
            .build()
        return executeRequest(request, parser)
    }

    private fun <T> executePost(url: String, jsonBody: String, parser: (String) -> T): Result<T> {
        val request = Request.Builder()
            .url(url)
            .post(jsonBody.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return executeRequest(request, parser)
    }

    private fun <T> executeRequest(request: Request, parser: (String) -> T): Result<T> {
        return try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return Result.failure(
                        IOException("Meticulous API HTTP ${response.code}: ${body.take(160)}")
                    )
                }
                Result.success(parser(body))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .build()

        fun isLocalNetworkHost(host: String): Boolean {
            val lower = host.lowercase(Locale.US).trim('[', ']')
            if (lower == "localhost" || lower == "127.0.0.1" || lower == "::1") return true
            if (lower.endsWith(".local")) return true
            val ipv4Regex = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")
            val match = ipv4Regex.matchEntire(lower) ?: return false
            val octets = match.groupValues.drop(1).mapNotNull { it.toIntOrNull() }
            if (octets.size != 4 || octets.any { it !in 0..255 }) return false
            val (a, b, _, _) = octets
            return a == 10 ||
                (a == 172 && b in 16..31) ||
                (a == 192 && b == 168) ||
                (a == 169 && b == 254) ||
                a == 127
        }
    }
}

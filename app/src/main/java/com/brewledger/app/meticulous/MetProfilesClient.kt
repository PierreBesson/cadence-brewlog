package com.brewledger.app.meticulous

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Client for downloading community Meticulous espresso profiles from https://metprofiles.link/.
 */
class MetProfilesClient(
    private val httpClient: OkHttpClient = defaultClient(),
    private val baseUrl: String = DEFAULT_BASE_URL
) {

    suspend fun downloadProfileJson(urlOrUuid: String): Result<String> = withContext(Dispatchers.IO) {
        val uuid = extractProfileUuid(urlOrUuid)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Invalid metprofiles.link profile URL or UUID.")
            )
        val downloadUrl = buildDownloadUrl(uuid, baseUrl)
        val request = Request.Builder()
            .url(downloadUrl)
            .header("Accept", "application/json")
            .header("User-Agent", "Cadence-Android")
            .get()
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IOException("metprofiles.link HTTP ${response.code}")
                    )
                }
                val parsed = MeticulousShotMapper.parseProfileJson(body)
                if (parsed.isFailure) {
                    return@withContext Result.failure(
                        parsed.exceptionOrNull()
                            ?: IllegalArgumentException("Invalid Meticulous profile JSON from metprofiles.link.")
                    )
                }
                Result.success(body)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://metprofiles.link"

        private val UUID_REGEX = Regex(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"
        )

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

        /**
         * Extracts a profile UUID from:
         * - a bare UUID (`83d1643d-c835-4c59-8ff5-e3debeafc5b0`)
         * - `https://metprofiles.link/profile/<uuid>` (with optional query/fragment/trailing slash)
         * - `https://metprofiles.link/api/profiles/<uuid>/download`
         */
        fun extractProfileUuid(input: String): String? {
            val trimmed = input.trim()
            if (trimmed.isEmpty()) return null
            if (UUID_REGEX.matches(trimmed)) {
                return trimmed.lowercase(Locale.US)
            }
            val parsed = trimmed.toHttpUrlOrNull() ?: return null
            val hostLower = parsed.host.lowercase(Locale.US)
            val isAllowedHost = hostLower == "metprofiles.link" ||
                hostLower == "www.metprofiles.link" ||
                hostLower == "localhost" ||
                hostLower == "127.0.0.1"
            if (!isAllowedHost) return null

            val segments = parsed.pathSegments.filter { it.isNotBlank() }
            return when {
                segments.size >= 2 && segments[0].equals("profile", ignoreCase = true) -> {
                    segments[1].takeIf { UUID_REGEX.matches(it) }?.lowercase(Locale.US)
                }
                segments.size >= 4 &&
                    segments[0].equals("api", ignoreCase = true) &&
                    segments[1].equals("profiles", ignoreCase = true) &&
                    segments[3].equals("download", ignoreCase = true) -> {
                    segments[2].takeIf { UUID_REGEX.matches(it) }?.lowercase(Locale.US)
                }
                else -> null
            }
        }

        fun buildDownloadUrl(uuid: String, baseUrl: String = DEFAULT_BASE_URL): String {
            return "${baseUrl.trimEnd('/')}/api/profiles/${uuid.lowercase(Locale.US)}/download"
        }
    }
}

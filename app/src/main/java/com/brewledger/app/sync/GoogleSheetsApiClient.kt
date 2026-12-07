package com.brewledger.app.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

data class CreatedSpreadsheet(
    val spreadsheetId: String,
    val spreadsheetUrl: String,
    val title: String,
    val sheetIdsByTitle: Map<String, Int>
)

data class SpreadsheetMetadata(
    val spreadsheetId: String,
    val title: String,
    val sheetIdsByTitle: Map<String, Int>,
    val sheetColumnCountsByTitle: Map<String, Int> = emptyMap()
)

data class DiscoveredSpreadsheet(
    val spreadsheetId: String,
    val spreadsheetUrl: String,
    val title: String
)

class AuthExpiredException(message: String) : Exception(message)
class SpreadsheetNotFoundException(message: String) : Exception(message)
class TransientSyncException(message: String, cause: Throwable? = null) : Exception(message, cause)

interface SheetsApi {
    suspend fun createSpreadsheet(accessToken: String, createPayload: JsonObject): CreatedSpreadsheet
    suspend fun getSpreadsheetMetadata(accessToken: String, spreadsheetId: String): SpreadsheetMetadata
    suspend fun findExistingSpreadsheet(
        accessToken: String,
        preferredTitle: String = BrewWorkbookBuilder.DEFAULT_TITLE
    ): DiscoveredSpreadsheet? = null

    suspend fun batchGetValues(
        accessToken: String,
        spreadsheetId: String,
        ranges: List<String>
    ): Map<String, List<List<String>>>

    suspend fun batchUpdate(
        accessToken: String,
        spreadsheetId: String,
        requests: List<JsonObject>
    )
}

/**
 * Lightweight HTTPS-only Google Sheets API v4 & Drive API v3 REST client built on OkHttp + kotlinx.serialization.
 */
class GoogleSheetsApiClient(
    private val baseUrl: String = "https://sheets.googleapis.com",
    private val driveBaseUrl: String = "https://www.googleapis.com",
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
) : SheetsApi {

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    override suspend fun findExistingSpreadsheet(
        accessToken: String,
        preferredTitle: String
    ): DiscoveredSpreadsheet? = withContext(Dispatchers.IO) {
        // Under the least-privilege `drive.file` scope, Drive API v3 returns ONLY files
        // created or opened by this app for the signed-in Google account — enabling
        // automatic discovery on a brand-new phone with just the same Google account.
        val url = "$driveBaseUrl/drive/v3/files".toHttpUrl()
            .newBuilder()
            .addQueryParameter(
                "q",
                "mimeType='application/vnd.google-apps.spreadsheet' and trashed=false"
            )
            .addQueryParameter("orderBy", "modifiedTime desc")
            .addQueryParameter("pageSize", "15")
            .addQueryParameter("fields", "files(id,name,webViewLink,modifiedTime)")
            .build()

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        val responseJson = try {
            executeForJson(request)
        } catch (e: AuthExpiredException) {
            // If Drive API isn't enabled on the GCP project (403 accessNotConfigured),
            // do not block Sheets sync — gracefully fall back to creating or manual linking.
            if (e.message?.contains("403") == true) {
                return@withContext null
            }
            throw e
        } catch (_: SpreadsheetNotFoundException) {
            return@withContext null
        } catch (_: TransientSyncException) {
            return@withContext null
        }

        val files = responseJson["files"]?.jsonArray ?: return@withContext null
        if (files.isEmpty()) return@withContext null

        val candidates = files.mapNotNull { elem ->
            val obj = elem.jsonObject
            val id = obj["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val name = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val link = obj["webViewLink"]?.jsonPrimitive?.contentOrNull
                ?: "https://docs.google.com/spreadsheets/d/$id"
            DiscoveredSpreadsheet(id, link, name.ifBlank { preferredTitle })
        }

        // Prefer exact title match first, then any spreadsheet created by Cadence that has the Brew Log tab
        val ordered = candidates.sortedByDescending { it.title == preferredTitle }
        for (candidate in ordered) {
            val meta = try {
                getSpreadsheetMetadata(accessToken, candidate.spreadsheetId)
            } catch (_: Exception) {
                null
            }
            if (meta != null && meta.sheetIdsByTitle.containsKey(SyncRowMapper.TAB_BREW_LOG)) {
                return@withContext candidate.copy(title = meta.title)
            }
        }
        null
    }

    override suspend fun createSpreadsheet(
        accessToken: String,
        createPayload: JsonObject
    ): CreatedSpreadsheet = withContext(Dispatchers.IO) {
        val url = "$baseUrl/v4/spreadsheets".toHttpUrl()
        val body = createPayload.toString().toRequestBody(jsonMediaType)
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .post(body)
            .build()

        val responseJson = executeForJson(request)
        val id = responseJson["spreadsheetId"]?.jsonPrimitive?.contentOrNull
            ?: throw TransientSyncException("Sheets API create response missing spreadsheetId")
        val sheetUrl = responseJson["spreadsheetUrl"]?.jsonPrimitive?.contentOrNull
            ?: "https://docs.google.com/spreadsheets/d/$id"
        val title = responseJson["properties"]?.jsonObject?.get("title")?.jsonPrimitive?.contentOrNull
            ?: BrewWorkbookBuilder.DEFAULT_TITLE
        val sheetIds = parseSheetIds(responseJson)
        CreatedSpreadsheet(id, sheetUrl, title, sheetIds)
    }

    override suspend fun getSpreadsheetMetadata(
        accessToken: String,
        spreadsheetId: String
    ): SpreadsheetMetadata = withContext(Dispatchers.IO) {
        val url = "$baseUrl/v4/spreadsheets/$spreadsheetId".toHttpUrl()
            .newBuilder()
            .addQueryParameter(
                "fields",
                "spreadsheetId,properties.title,sheets.properties(sheetId,title,gridProperties.columnCount)"
            )
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        val responseJson = executeForJson(request)
        val title = responseJson["properties"]?.jsonObject?.get("title")?.jsonPrimitive?.contentOrNull
            ?: BrewWorkbookBuilder.DEFAULT_TITLE
        SpreadsheetMetadata(
            spreadsheetId = spreadsheetId,
            title = title,
            sheetIdsByTitle = parseSheetIds(responseJson),
            sheetColumnCountsByTitle = parseSheetColumnCounts(responseJson)
        )
    }

    override suspend fun batchGetValues(
        accessToken: String,
        spreadsheetId: String,
        ranges: List<String>
    ): Map<String, List<List<String>>> = withContext(Dispatchers.IO) {
        if (ranges.isEmpty()) return@withContext emptyMap()
        val urlBuilder = "$baseUrl/v4/spreadsheets/$spreadsheetId/values:batchGet".toHttpUrl()
            .newBuilder()
            .addQueryParameter("valueRenderOption", "FORMATTED_VALUE")
            .addQueryParameter("majorDimension", "ROWS")
        ranges.forEach { range -> urlBuilder.addQueryParameter("ranges", range) }

        val request = Request.Builder()
            .url(urlBuilder.build())
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        val responseJson = executeForJson(request)
        val valueRanges = responseJson["valueRanges"]?.jsonArray ?: JsonArray(emptyList())
        val result = LinkedHashMap<String, List<List<String>>>()
        valueRanges.forEachIndexed { idx, element ->
            val obj = element.jsonObject
            val key = ranges.getOrElse(idx) {
                obj["range"]?.jsonPrimitive?.contentOrNull ?: idx.toString()
            }
            val rows = obj["values"]?.jsonArray?.map { rowElem ->
                rowElem.jsonArray.map { cellElem ->
                    cellElem.jsonPrimitive.contentOrNull.orEmpty()
                }
            }.orEmpty()
            result[key] = rows
        }
        result
    }

    override suspend fun batchUpdate(
        accessToken: String,
        spreadsheetId: String,
        requests: List<JsonObject>
    ) = withContext(Dispatchers.IO) {
        if (requests.isEmpty()) return@withContext
        val url = "$baseUrl/v4/spreadsheets/$spreadsheetId:batchUpdate".toHttpUrl()
        val payload = buildJsonObject {
            put("requests", JsonArray(requests))
        }
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        executeForJson(request)
        Unit
    }

    private fun executeForJson(request: Request): JsonObject {
        val response = try {
            client.newCall(request).execute()
        } catch (e: IOException) {
            throw TransientSyncException("Network error contacting Google Sheets: ${e.localizedMessage}", e)
        }

        response.use { res ->
            val bodyStr = res.body?.string().orEmpty()
            when (res.code) {
                in 200..299 -> {
                    if (bodyStr.isBlank()) return JsonObject(emptyMap())
                    return json.parseToJsonElement(bodyStr).jsonObject
                }
                401, 403 -> throw AuthExpiredException(
                    "Google Sheets authorization expired or revoked (HTTP ${res.code})."
                )
                404 -> throw SpreadsheetNotFoundException(
                    "BrewLog spreadsheet was not found in Google Drive (HTTP 404)."
                )
                429, in 500..599 -> throw TransientSyncException(
                    "Google Sheets temporarily unavailable (HTTP ${res.code})."
                )
                else -> throw TransientSyncException(
                    "Google Sheets API error (HTTP ${res.code}): ${bodyStr.take(200)}"
                )
            }
        }
    }

    private fun parseSheetIds(root: JsonObject): Map<String, Int> {
        val sheets = root["sheets"]?.jsonArray ?: return emptyMap()
        val map = LinkedHashMap<String, Int>()
        sheets.forEach { sheetElem ->
            val props = sheetElem.jsonObject["properties"]?.jsonObject ?: return@forEach
            val title = props["title"]?.jsonPrimitive?.contentOrNull ?: return@forEach
            val id = props["sheetId"]?.jsonPrimitive?.intOrNull ?: return@forEach
            map[title] = id
        }
        return map
    }

    private fun parseSheetColumnCounts(root: JsonObject): Map<String, Int> {
        val sheets = root["sheets"]?.jsonArray ?: return emptyMap()
        val map = LinkedHashMap<String, Int>()
        sheets.forEach { sheetElem ->
            val props = sheetElem.jsonObject["properties"]?.jsonObject ?: return@forEach
            val title = props["title"]?.jsonPrimitive?.contentOrNull ?: return@forEach
            val colCount = props["gridProperties"]?.jsonObject?.get("columnCount")?.jsonPrimitive?.intOrNull
                ?: return@forEach
            map[title] = colCount
        }
        return map
    }

    companion object {
        private val SHEET_URL_REGEX = Regex("/spreadsheets/d/([a-zA-Z0-9-_]+)")
        private val RAW_ID_REGEX = Regex("^[a-zA-Z0-9-_]{20,80}$")

        fun extractSpreadsheetIdFromInput(rawInput: String): String? {
            val trimmed = rawInput.trim()
            if (trimmed.isEmpty()) return null
            SHEET_URL_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
            if (RAW_ID_REGEX.matches(trimmed)) return trimmed
            return null
        }
    }
}

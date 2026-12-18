package com.brewledger.app.meticulous

import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MetProfilesClientTest {
    private lateinit var server: MockWebServer
    private lateinit var client: MetProfilesClient

    private val sampleUuid = "83D1643D-C835-4C59-8FF5-E3DEBEAFC5B0"
    private val normalizedUuid = "83d1643d-c835-4c59-8ff5-e3debeafc5b0"

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = MetProfilesClient(
            baseUrl = server.url("/").toString().trimEnd('/')
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun extractProfileUuid_parsesUrlsDownloadsAndBareUuid() {
        assertEquals(normalizedUuid, MetProfilesClient.extractProfileUuid(sampleUuid))
        assertEquals(
            normalizedUuid,
            MetProfilesClient.extractProfileUuid("https://metprofiles.link/profile/$sampleUuid")
        )
        assertEquals(
            normalizedUuid,
            MetProfilesClient.extractProfileUuid("https://www.metprofiles.link/profile/$normalizedUuid/?tab=json")
        )
        assertEquals(
            normalizedUuid,
            MetProfilesClient.extractProfileUuid("https://metprofiles.link/api/profiles/$normalizedUuid/download")
        )

        assertNull(MetProfilesClient.extractProfileUuid(""))
        assertNull(MetProfilesClient.extractProfileUuid("https://metprofiles.link/"))
        assertNull(MetProfilesClient.extractProfileUuid("https://metprofiles.link/profile/not-a-uuid"))
        assertNull(MetProfilesClient.extractProfileUuid("https://evil.example.com/profile/$normalizedUuid"))
    }

    @Test
    fun buildDownloadUrl_buildsCanonicalEndpoint() {
        assertEquals(
            "https://metprofiles.link/api/profiles/$normalizedUuid/download",
            MetProfilesClient.buildDownloadUrl(normalizedUuid)
        )
        assertEquals(
            "http://localhost:8080/api/profiles/$normalizedUuid/download",
            MetProfilesClient.buildDownloadUrl(normalizedUuid, "http://localhost:8080/")
        )
    }

    @Test
    fun downloadProfileJson_downloadsAndValidatesProfile() = runTest {
        val profileJson = """
            {
              "id": "$normalizedUuid",
              "name": "Soup v1.2",
              "author": "Community",
              "temperature": 93.0,
              "final_weight": 36.0,
              "stages": [
                {
                  "name": "Pre-fill",
                  "key": "prefill",
                  "type": "flow",
                  "dynamics": { "points": [[0, 3.0]], "over": "time" },
                  "exit_triggers": [{ "type": "time", "value": 10.0 }]
                }
              ]
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(profileJson))

        val result = client.downloadProfileJson("https://metprofiles.link/profile/$normalizedUuid")
        assertTrue(result.isSuccess)
        assertEquals(profileJson, result.getOrThrow())

        val recorded = server.takeRequest()
        assertEquals("/api/profiles/$normalizedUuid/download", recorded.path)
    }

    @Test
    fun downloadProfileJson_handlesHttpErrorsAndInvalidInputs() = runTest {
        server.enqueue(MockResponse().setResponseCode(404).setBody("Not found"))
        val notFoundRes = client.downloadProfileJson(normalizedUuid)
        assertTrue(notFoundRes.isFailure)
        assertTrue(notFoundRes.exceptionOrNull()?.message?.contains("404") == true)

        val invalidUuidRes = client.downloadProfileJson("https://metprofiles.link/browse")
        assertTrue(invalidUuidRes.isFailure)
        assertEquals(1, server.requestCount)
    }
}

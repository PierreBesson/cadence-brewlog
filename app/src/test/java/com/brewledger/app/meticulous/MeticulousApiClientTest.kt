package com.brewledger.app.meticulous

import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MeticulousApiClientTest {
    private lateinit var server: MockWebServer
    private lateinit var client: MeticulousApiClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = MeticulousApiClient()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun normalizeAndValidateBaseUrl_allowsPrivateLanAndLocalMdnsOnlyForHttp() {
        assertEquals("http://192.168.1.42", client.normalizeAndValidateBaseUrl("192.168.1.42").getOrThrow())
        assertEquals("http://10.0.0.15:8080", client.normalizeAndValidateBaseUrl("http://10.0.0.15:8080/").getOrThrow())
        assertEquals("http://meticulous.local", client.normalizeAndValidateBaseUrl("meticulous.local").getOrThrow())
        assertEquals("http://localhost:8080", client.normalizeAndValidateBaseUrl("localhost:8080").getOrThrow())

        // Reject public internet hosts over plain HTTP
        assertTrue(client.normalizeAndValidateBaseUrl("http://example.com").isFailure)
        assertTrue(client.normalizeAndValidateBaseUrl("8.8.8.8").isFailure)
        assertTrue(client.normalizeAndValidateBaseUrl("   ").isFailure)
    }

    @Test
    fun getDeviceInfo_and_getLastShot_parseExpectedPayloads() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"name":"AromaticEspresso","hostname":"meticulous.local","serial":"MET-001","software_version":"2026M1469"}""")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("null")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    [
                      {
                        "id": "p-1",
                        "name": "Simple",
                        "author": "Lance Hedrick",
                        "author_id": "lh",
                        "temperature": 93.0,
                        "final_weight": 40.0,
                        "stages": []
                      }
                    ]
                    """.trimIndent()
                )
        )

        val baseUrl = server.url("/").toString().trimEnd('/')

        val device = client.getDeviceInfo(baseUrl).getOrThrow()
        assertEquals("AromaticEspresso", device.name)
        assertEquals("2026M1469", device.softwareVersion)

        val lastShot = client.getLastShot(baseUrl).getOrThrow()
        assertNull(lastShot)

        val profiles = client.fetchAllProfiles(baseUrl).getOrThrow()
        assertEquals(1, profiles.size)
        assertEquals("Simple", profiles[0].name)
        assertEquals("Lance Hedrick", profiles[0].author)
    }

    @Test
    fun listHistory_handlesHttpErrorGracefully() = runTest {
        server.enqueue(MockResponse().setResponseCode(500).setBody("internal error"))
        val baseUrl = server.url("/").toString().trimEnd('/')
        val res = client.listHistory(baseUrl)
        assertTrue(res.isFailure)
        assertNotNull(res.exceptionOrNull()?.message)
    }

    @Test
    fun tareScale_and_listPourOverHistory_succeed() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"action":"tare","status":"ok"}"""))
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "history": [
                        {
                          "id": "po-1",
                          "time": 1735689600.0,
                          "recipe": { "profileName": "V60 5-Pour", "doseG": 12.0, "targetWaterG": 200.0 },
                          "measurements": { "waterPouredG": 200.5 },
                          "pours": [],
                          "samples": []
                        }
                      ]
                    }
                    """.trimIndent()
                )
        )

        val baseUrl = server.url("/").toString().trimEnd('/')
        assertTrue(client.tareScale(baseUrl).isSuccess)
        val poList = client.listPourOverHistory(baseUrl).getOrThrow()
        assertEquals(1, poList.size)
        assertEquals("po-1", poList[0].id)
        assertEquals("V60 5-Pour", poList[0].recipe?.profileName)
    }

    @Test
    fun fetchAllProfilesWithRaw_and_getProfileRaw_preserveSchemaAndStripOversizedImage() = runTest {
        val bigImage = "data:image/png;base64," + "X".repeat(400)
        val rawSingle = """{"id":"prof-raw","name":"Blooming","temperature":93.0,"final_weight":45.0,"display":{"accentColor":"#123456","image":"$bigImage"},"stages":[]}"""
        server.enqueue(MockResponse().setResponseCode(200).setBody("[$rawSingle]"))
        server.enqueue(MockResponse().setResponseCode(200).setBody(rawSingle))

        val baseUrl = server.url("/").toString().trimEnd('/')
        val pairs = client.fetchAllProfilesWithRaw(baseUrl).getOrThrow()
        assertEquals(1, pairs.size)
        assertEquals("Blooming", pairs[0].first.name)
        assertTrue(!pairs[0].second.contains(bigImage))
        assertTrue(pairs[0].second.contains("#123456"))

        val singleRaw = client.getProfileRaw(baseUrl, "prof-raw").getOrThrow()
        assertEquals(rawSingle, singleRaw)
    }
}

package com.brewledger.app.scanner

import com.brewledger.app.data.RoastLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class GeminiNanoResponseParserTest {

    @Test
    fun parsesMarkdownFencedJsonResponse() {
        val raw = """
            ```json
            {
              "name": "Gasharu Lot 42",
              "roaster": "Dak Coffee Roasters",
              "origin": "Rwanda, Nyamasheke",
              "altitude": "1900m",
              "roastLevel": "LIGHT",
              "roastDate": "2026-05-02",
              "variety": "Red Bourbon",
              "process": "Natural",
              "tastingNotes": "Strawberry, Hibiscus, Milk Chocolate",
              "bagWeightGrams": 250,
              "comments": "Direct trade"
            }
            ```
        """.trimIndent()

        val draft = GeminiNanoResponseParser.parseJsonToDraft(raw, ZoneOffset.UTC)
        assertNotNull(draft)
        draft!!
        assertEquals("Gasharu Lot 42", draft.name)
        assertEquals("Dak Coffee Roasters", draft.roaster)
        assertEquals("Rwanda, Nyamasheke", draft.origin)
        assertEquals("1900m", draft.altitude)
        assertEquals(RoastLevel.LIGHT.name, draft.roastLevelName)
        assertEquals("Red Bourbon", draft.variety)
        assertEquals("Natural", draft.process)
        assertEquals("Strawberry, Hibiscus, Milk Chocolate", draft.tastingNotes)
        assertEquals(250.0, draft.bagWeightGrams ?: 0.0, 0.01)

        val date = Instant.ofEpochMilli(draft.roastDateEpochMillis!!).atZone(ZoneOffset.UTC).toLocalDate()
        assertEquals(LocalDate.of(2026, 5, 2), date)
    }

    @Test
    fun returnsNullForMalformedOutput() {
        assertNull(GeminiNanoResponseParser.parseJsonToDraft("Sorry, I could not read that image."))
        assertNull(GeminiNanoResponseParser.parseJsonToDraft("{ broken json"))
    }

    @Test
    fun mergesAiSemanticsWithDeterministicOcrFallback() {
        val aiDraft = ScannedBagDraft(
            name = "Milky Cake",
            roaster = "Dak Coffee Roasters",
            origin = "Colombia, Cauca",
            tastingNotes = "Cardamom, Pistachio, Honey Cake"
        )
        val ocrBaseline = ScannedBagDraft(
            name = "MILKY",
            roaster = "",
            origin = "Colombia",
            altitude = "1850m",
            process = "Thermal Shock",
            bagWeightGrams = 250.0,
            roastDateEpochMillis = 1775001600000L
        )

        val merged = GeminiNanoResponseParser.mergeWithOcrFallback(aiDraft, ocrBaseline)
        assertEquals("Milky Cake", merged.name)
        assertEquals("Dak Coffee Roasters", merged.roaster)
        assertEquals("Colombia, Cauca", merged.origin)
        assertEquals("1850m", merged.altitude)
        assertEquals("Thermal Shock", merged.process)
        assertEquals(250.0, merged.bagWeightGrams ?: 0.0, 0.01)
        assertEquals(1775001600000L, merged.roastDateEpochMillis)
    }
}

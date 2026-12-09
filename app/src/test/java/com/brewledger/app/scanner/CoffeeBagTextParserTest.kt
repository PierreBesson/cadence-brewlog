package com.brewledger.app.scanner

import com.brewledger.app.data.RoastLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class CoffeeBagTextParserTest {

    private fun page(side: BagSide, vararg lines: Pair<String, Int>, imageHeight: Int = 1000): OcrPage {
        var top = 60
        val ocrLines = lines.map { (text, height) ->
            val item = OcrLine(text = text, top = top, left = 40, height = height, width = 400)
            top += height + 30
            item
        }
        return OcrPage(
            side = side,
            fullText = lines.joinToString("\n") { it.first },
            lines = ocrLines,
            imageHeight = imageHeight
        )
    }

    @Test
    fun parsesEnglishSpecialtyBagFrontAndBack() {
        val front = page(
            BagSide.FRONT,
            "LA CABRA COFFEE ROASTERS" to 42,
            "FINCA EL PARAISO" to 78,
            "Jasmine • White Peach • Bergamot" to 32,
            "Filter Roast" to 26
        )
        val back = page(
            BagSide.BACK,
            "Origin: Colombia, Huila" to 28,
            "Variety: Pink Bourbon" to 28,
            "Process: Thermal Shock" to 28,
            "Altitude: 1,920m" to 28,
            "Roasted on: 2026-03-14" to 28,
            "Net Weight 250g" to 26
        )

        val draft = CoffeeBagTextParser.parse(front, back, ZoneOffset.UTC, referenceYear = 2026)

        assertEquals("La Cabra Coffee Roasters", draft.roaster)
        assertEquals("Finca El Paraiso", draft.name)
        assertEquals("Colombia, Huila", draft.origin)
        assertEquals("Pink Bourbon", draft.variety)
        assertEquals("Thermal Shock", draft.process)
        assertEquals("1920m", draft.altitude)
        assertEquals(RoastLevel.LIGHT.name, draft.roastLevelName)
        assertEquals("Jasmine, White Peach, Bergamot", draft.tastingNotes)
        assertEquals(250.0, draft.bagWeightGrams ?: 0.0, 0.01)

        assertNotNull(draft.roastDateEpochMillis)
        val date = Instant.ofEpochMilli(draft.roastDateEpochMillis!!).atZone(ZoneOffset.UTC).toLocalDate()
        assertEquals(LocalDate.of(2026, 3, 14), date)
    }

    @Test
    fun parsesFrenchSpecialtyBagLabels() {
        val front = page(
            BagSide.FRONT,
            "SUBSTANCE CAFÉ" to 44,
            "ETHIOPIA BEDAYE" to 76,
            "Torréfaction claire" to 26
        )
        val back = page(
            BagSide.BACK,
            "Origine : Éthiopie, Yirgacheffe" to 26,
            "Variété : Heirloom" to 26,
            "Procédé : Lavé" to 26,
            "Altitude : 1950-2100m" to 26,
            "Notes de dégustation : Jasmin, pêche, bergamote" to 26,
            "Torréfié le 18 mars 2026" to 26,
            "Poids net 200g" to 24
        )

        val draft = CoffeeBagTextParser.parse(front, back, ZoneOffset.UTC, referenceYear = 2026)

        assertEquals("Substance Café", draft.roaster)
        assertEquals("Ethiopia Bedaye", draft.name)
        assertEquals("Éthiopie, Yirgacheffe", draft.origin)
        assertEquals("Heirloom", draft.variety)
        assertEquals("Lavé", draft.process)
        assertEquals("1950–2100m", draft.altitude)
        assertEquals(RoastLevel.LIGHT.name, draft.roastLevelName)
        assertEquals("Jasmin, pêche, bergamote", draft.tastingNotes)
        assertEquals(200.0, draft.bagWeightGrams ?: 0.0, 0.01)

        val date = Instant.ofEpochMilli(draft.roastDateEpochMillis!!).atZone(ZoneOffset.UTC).toLocalDate()
        assertEquals(LocalDate.of(2026, 3, 18), date)
    }

    @Test
    fun convertsOunceBagWeightAndParsesUsDate() {
        val front = page(
            BagSide.FRONT,
            "SEY COFFEE" to 40,
            "Bensa Sidama" to 72,
            "Ethiopia" to 30,
            "Washed" to 28,
            "Blueberry, Lemon, Black Tea" to 28
        )
        val back = page(
            BagSide.BACK,
            "Roasted 04/22/2026" to 26,
            "Best Before 04/22/2027" to 24,
            "Net Wt 12 oz" to 26
        )

        val draft = CoffeeBagTextParser.parse(front, back, ZoneOffset.UTC, referenceYear = 2026)

        assertEquals("Bensa Sidama", draft.name)
        assertEquals("Ethiopia, Sidama", draft.origin)
        assertEquals("Washed", draft.process)
        assertEquals(340.0, draft.bagWeightGrams ?: 0.0, 1.0)
        assertEquals("Blueberry, Lemon, Black Tea", draft.tastingNotes)

        val date = Instant.ofEpochMilli(draft.roastDateEpochMillis!!).atZone(ZoneOffset.UTC).toLocalDate()
        assertEquals(LocalDate.of(2026, 4, 22), date)
    }

    @Test
    fun handlesFrontOnlyMinimalistBag() {
        val front = page(
            BagSide.FRONT,
            "TIM WENDELBOE" to 40,
            "Finca Tamana" to 80,
            "Colombia" to 30,
            "Caturra" to 28,
            "Washed" to 28,
            "Redcurrant, Caramel, Citrus" to 26,
            "250g" to 22
        )

        val draft = CoffeeBagTextParser.parse(front, null, ZoneOffset.UTC, referenceYear = 2026)

        assertEquals("Finca Tamana", draft.name)
        assertEquals("Tim Wendelboe", draft.roaster)
        assertEquals("Colombia", draft.origin)
        assertEquals("Caturra", draft.variety)
        assertEquals("Washed", draft.process)
        assertEquals("Redcurrant, Caramel, Citrus", draft.tastingNotes)
        assertEquals(250.0, draft.bagWeightGrams ?: 0.0, 0.01)
    }

    @Test
    fun ignoresBestBeforeDateWhenNoRoastDateExists() {
        val back = page(
            BagSide.BACK,
            "Best before: 12/12/2027" to 24,
            "100% Arabica" to 24
        )
        val draft = CoffeeBagTextParser.parse(null, back, ZoneOffset.UTC, referenceYear = 2026)
        assertNull(draft.roastDateEpochMillis)
    }

    @Test
    fun mapsDraftToCoffeeBeanEntityWithSensibleDefaults() {
        val entity = ScannedBagDraft(
            name = "Panama Boquete",
            roaster = "Dak Coffee Roasters",
            origin = "Panama, Boquete",
            variety = "Geisha",
            process = "Natural",
            bagWeightGrams = 150.0
        ).toCoffeeBeanEntity()

        assertEquals("Panama Boquete", entity.name)
        assertEquals("Dak Coffee Roasters", entity.roaster)
        assertEquals(150.0, entity.bagWeightGrams ?: 0.0, 0.01)
        assertEquals(150.0, entity.remainingGrams ?: 0.0, 0.01)
        assertTrue(entity.isOnShelf)
    }
}

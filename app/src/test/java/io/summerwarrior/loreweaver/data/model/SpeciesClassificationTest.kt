package io.summerwarrior.loreweaver.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeciesClassificationTest {

    @Test
    fun official_acceptsAutoExpandingPositiveDexNumbersWithNo1025Cap() {
        val dexNumbers = listOf(1, 25, 1025, 1026, 2500, 99999)
        for (dex in dexNumbers) {
            val species = SpeciesClassification.Official(dex = dex, form = "Mega")
            assertEquals(SpeciesTierType.OFFICIAL, species.tier)
            assertEquals("OFFICIAL:$dex:Mega", species.serialize())
            assertEquals(species, SpeciesClassification.parse(species.serialize()))
        }

        val defaultForm = SpeciesClassification.Official(dex = 1026)
        assertEquals("Base", defaultForm.normalizedForm)
        assertEquals("OFFICIAL:1026:Base", defaultForm.serialize())
        assertEquals("#1026 (Base)", defaultForm.displayBadge())

        val lowDex = SpeciesClassification.Official(dex = 25, form = "Alolan")
        assertEquals("#025 (Alolan)", lowDex.displayBadge())
    }

    @Test(expected = IllegalArgumentException::class)
    fun official_rejectsZeroDex() {
        SpeciesClassification.Official(dex = 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun official_rejectsNegativeDex() {
        SpeciesClassification.Official(dex = -42)
    }

    @Test
    fun fusion_acceptsAutoExpandingPositiveHeadAndBodyDexWithNo1025Cap() {
        val classic = SpeciesClassification.Fusion(headDex = 6, bodyDex = 150)
        assertEquals(SpeciesTierType.FUSION, classic.tier)
        assertEquals("FUSION:6/150", classic.serialize())
        assertEquals("Fusion #006 / #150", classic.displayBadge())
        assertEquals(classic, SpeciesClassification.parse(classic.serialize()))

        val expanded = SpeciesClassification.Fusion(headDex = 1500, bodyDex = 2048)
        assertEquals("FUSION:1500/2048", expanded.serialize())
        assertEquals("Fusion #1500 / #2048", expanded.displayBadge())
        assertEquals(expanded, SpeciesClassification.parse(expanded.serialize()))
    }

    @Test(expected = IllegalArgumentException::class)
    fun fusion_rejectsZeroHeadDex() {
        SpeciesClassification.Fusion(headDex = 0, bodyDex = 150)
    }

    @Test(expected = IllegalArgumentException::class)
    fun fusion_rejectsNegativeBodyDex() {
        SpeciesClassification.Fusion(headDex = 6, bodyDex = -1)
    }

    @Test
    fun uniqueFakemon_normalizesAndRoundTripsAndAutoGeneratesNextCode() {
        val f1 = SpeciesClassification.UniqueFakemon("f-007")
        assertEquals(SpeciesTierType.UNIQUE_FAKEMON, f1.tier)
        assertEquals("F-007", f1.normalizedCode)
        assertEquals("FAKEMON:F-007", f1.serialize())
        assertEquals("Fakemon F-007", f1.displayBadge())
        assertEquals(SpeciesClassification.UniqueFakemon("F-007"), SpeciesClassification.parse(f1.serialize()))

        val f1000 = SpeciesClassification.UniqueFakemon("F-1000")
        assertEquals("F-1000", f1000.normalizedCode)
        assertEquals("FAKEMON:F-1000", f1000.serialize())

        assertTrue(SpeciesClassification.isValidFakemonCode("F-001"))
        assertTrue(SpeciesClassification.isValidFakemonCode("F-12345"))
        assertFalse(SpeciesClassification.isValidFakemonCode("F-000"))
        assertFalse(SpeciesClassification.isValidFakemonCode("F-12"))
        assertFalse(SpeciesClassification.isValidFakemonCode("X-001"))

        assertEquals("F-001", SpeciesClassification.nextUniqueFakemonCode(emptyList()))
        assertEquals(
            "F-010",
            SpeciesClassification.nextUniqueFakemonCode(
                listOf("OFFICIAL:1026:Base", "FUSION:6/150", "FAKEMON:F-001", "F-009", "")
            )
        )
        assertEquals(
            "F-1000",
            SpeciesClassification.nextUniqueFakemonCode(listOf("FAKEMON:F-999"))
        )
    }

    @Test
    fun parse_supportsFriendlyShorthandsAndRejectsMalformedInputSafely() {
        assertEquals(SpeciesClassification.Official(25, "Base"), SpeciesClassification.parse("#25"))
        assertEquals(SpeciesClassification.Official(1200, "Mega"), SpeciesClassification.parse("#1200 (Mega)"))
        assertEquals(SpeciesClassification.Fusion(6, 150), SpeciesClassification.parse("6/150"))
        assertEquals(SpeciesClassification.UniqueFakemon("F-042"), SpeciesClassification.parse("f-042"))

        assertNull(SpeciesClassification.parse(null))
        assertNull(SpeciesClassification.parse(""))
        assertNull(SpeciesClassification.parse("   "))
        assertNull(SpeciesClassification.parse("OFFICIAL:0:Base"))
        assertNull(SpeciesClassification.parse("OFFICIAL:-3:Base"))
        assertNull(SpeciesClassification.parse("FUSION:0/150"))
        assertNull(SpeciesClassification.parse("FAKEMON:F-000"))
        assertNull(SpeciesClassification.parse("FAKEMON:F-12"))
        assertNull(SpeciesClassification.parse("Dragon-Type"))
    }
}

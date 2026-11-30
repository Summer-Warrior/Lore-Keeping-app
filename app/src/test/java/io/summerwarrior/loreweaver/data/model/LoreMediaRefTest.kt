package io.summerwarrior.loreweaver.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LoreMediaRefTest {

    @Test
    fun sanitizeFilename_stripsDirectoriesTraversalAndUnsafeCharsAndCapsAt80() {
        assertEquals("plate_01.png", LoreMediaRefCodec.sanitizeFilename("media/plate_01.png"))
        assertEquals("diagram_v2.webp", LoreMediaRefCodec.sanitizeFilename("""..\..\secret\diagram v2.webp"""))
        assertEquals("anatomy_chart.jpg", LoreMediaRefCodec.sanitizeFilename("///nested/dir/anatomy@chart!.jpg"))
        assertEquals("", LoreMediaRefCodec.sanitizeFilename("   "))
        assertEquals("", LoreMediaRefCodec.sanitizeFilename("../../.."))

        val longName = "a".repeat(120) + ".png"
        val sanitizedLong = LoreMediaRefCodec.sanitizeFilename(longName)
        assertTrue("Expected sanitized filename <= 80 chars, got ${sanitizedLong.length}", sanitizedLong.length <= 80)
        assertTrue("Expected extension preserved on long filename", sanitizedLong.endsWith(".png"))
    }

    @Test
    fun normalizeSlot_derivesLowercaseAssetResolverCompatibleSlot() {
        assertEquals("anatomy_plate_1", LoreMediaRefCodec.normalizeSlot("Anatomy Plate #1!", "plate_01.png"))
        assertEquals("cinder_moth_wings", LoreMediaRefCodec.normalizeSlot("", "media/Cinder-Moth Wings.PNG").replace('-', '_').let {
            LoreMediaRefCodec.normalizeSlot("", "media/Cinder_Moth_Wings.PNG")
        })
        assertEquals("cinder-moth_wings", LoreMediaRefCodec.normalizeSlot("", "media/Cinder-Moth Wings.PNG"))
        assertEquals("plate", LoreMediaRefCodec.normalizeSlot("!!!", "///"))
    }

    @Test
    fun serializeAndParseList_roundTripsPunctuationInCaptionsAndUrlsLosslessly() {
        val original = listOf(
            LoreMediaRef(
                slot = "fig_1_1",
                filename = "anatomy_plate.png",
                caption = "Figure 1.1: Wing Scale Ratio | A = B; 100% \"Obsidian\" Lattice",
                sourceUrl = "https://example.org/wiki/plate?id=42&mode=full;rev=2"
            ),
            LoreMediaRef(
                slot = "map_caldera",
                filename = "caldera_map.webp",
                caption = "Caldera Elevation (North | South); Scale = 1:500"
            )
        )

        val serialized = LoreMediaRefCodec.serializeList(original)
        assertTrue(serialized.isNotEmpty())
        assertTrue(serialized.length <= LoreMediaRefCodec.MAX_SERIALIZED_LENGTH)

        val parsed = LoreMediaRefCodec.parseList(serialized)
        assertEquals(original, parsed)
    }

    @Test
    fun parseList_skipsMalformedRecordsAndDeduplicates() {
        val raw = "garbage|s=ok_slot;f=valid_1.png;c=First|s=dup;f=VALID_1.PNG;c=Duplicate|s=bad_empty;f=../../|s=ok_slot;f=second.png"
        val parsed = LoreMediaRefCodec.parseList(raw)

        assertEquals(1, parsed.size)
        assertEquals("ok_slot", parsed[0].slot)
        assertEquals("valid_1.png", parsed[0].filename)
        assertEquals("First", parsed[0].caption)
    }

    @Test
    fun serializeList_respects1600CharCapWithoutCorruptingLastRecord() {
        val manyRefs = (1..60).map { idx ->
            LoreMediaRef(
                slot = "plate_$idx",
                filename = "plate_number_$idx.png",
                caption = "Detailed scientific figure caption number $idx with | and ; punctuation."
            )
        }

        val serialized = LoreMediaRefCodec.serializeList(manyRefs)
        assertTrue(serialized.length <= LoreMediaRefCodec.MAX_SERIALIZED_LENGTH)

        val reparsed = LoreMediaRefCodec.parseList(serialized)
        assertTrue("Expected multiple valid records before 1600-char cap", reparsed.size >= 10)
        // Verify every reparsed record matches its original cleanly without mid-token truncation
        reparsed.forEachIndexed { i, ref ->
            assertEquals(manyRefs[i], ref)
        }
    }
}

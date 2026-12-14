package com.example

import com.example.model.BrushSizeOption
import com.example.model.ColoringCatalog
import com.example.model.ColoringTemplateMode
import com.example.model.CreatureJournalRepository
import com.example.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ColoringModeTest {

    @Test
    fun creaturesJson_hasColoringAssetFieldAndParsesAllEntries() {
        val assetFile = listOf(
            File("app/src/main/assets/creatures.json"),
            File("src/main/assets/creatures.json"),
        ).firstOrNull { it.exists() }
        assertNotNull("creatures.json asset must exist", assetFile)

        val rawJson = assetFile!!.readText(Charsets.UTF_8)
        assertTrue("creatures.json must declare coloringAsset", rawJson.contains("\"coloringAsset\""))

        val entries = CreatureJournalRepository.parseJson(rawJson)
        assertEquals(39, entries.size)
        entries.forEach { entry ->
            assertNull("Default creatures.json entries should start in vector fallback mode", entry.coloringAsset)
        }
    }

    @Test
    fun parseJson_readsNullAndCustomColoringAssetPaths() {
        val json = """
            [
              {
                "id": "frog_green",
                "name": "Ếch xanh",
                "zone": "Suối Nguồn Tri Thức",
                "description": "Bạn ếch xanh",
                "tapeColor": "#74C69D",
                "rotateDeg": -2.0,
                "image": "sprite_frog_green",
                "unlocked": true,
                "coloringAsset": null
              },
              {
                "id": "koi_carp",
                "name": "Cá chép",
                "zone": "Suối Nguồn Tri Thức",
                "description": "Chú cá chép",
                "tapeColor": "#4FC3F7",
                "rotateDeg": 1.5,
                "image": "sprite_koi_carp",
                "unlocked": true,
                "coloringAsset": "coloring/koi_carp.png"
              }
            ]
        """.trimIndent()

        val entries = CreatureJournalRepository.parseJson(json)
        assertEquals(2, entries.size)
        assertNull(entries[0].coloringAsset)
        assertEquals("coloring/koi_carp.png", entries[1].coloringAsset)
        assertNotNull(CreatureJournalRepository.findById(entries, "koi_carp"))
        assertNull(CreatureJournalRepository.findById(entries, "missing_id"))
    }

    @Test
    fun resolveColoringAssetPath_normalizesFilenamesAndNulls() {
        assertNull(CreatureJournalRepository.resolveColoringAssetPath(null))
        assertNull(CreatureJournalRepository.resolveColoringAssetPath(""))
        assertNull(CreatureJournalRepository.resolveColoringAssetPath("   "))
        assertNull(CreatureJournalRepository.resolveColoringAssetPath("null"))
        assertEquals(
            "coloring/frog_green.png",
            CreatureJournalRepository.resolveColoringAssetPath("frog_green.png"),
        )
        assertEquals(
            "coloring/frog_green.png",
            CreatureJournalRepository.resolveColoringAssetPath("coloring/frog_green.png"),
        )
        assertEquals(
            "coloring/frog_green.png",
            CreatureJournalRepository.resolveColoringAssetPath("/coloring/frog_green.png"),
        )
    }

    @Test
    fun resolveTemplateMode_switchesCleanlyBetweenVectorFallbackAndPngLineArt() {
        assertEquals(
            ColoringTemplateMode.VECTOR_FALLBACK,
            ColoringCatalog.resolveTemplateMode(null) { true },
        )
        assertEquals(
            ColoringTemplateMode.VECTOR_FALLBACK,
            ColoringCatalog.resolveTemplateMode("coloring/frog_green.png") { false },
        )
        assertEquals(
            ColoringTemplateMode.PNG_LINE_ART,
            ColoringCatalog.resolveTemplateMode("coloring/frog_green.png") { path ->
                path == "coloring/frog_green.png"
            },
        )
        assertEquals(
            ColoringTemplateMode.PNG_LINE_ART,
            ColoringCatalog.resolveTemplateMode("frog_green.png") { path ->
                path == "coloring/frog_green.png"
            },
        )
    }

    @Test
    fun catalog_providesNineBrightCrayonsEraserAndThreeBrushSizes() {
        assertEquals(9, ColoringCatalog.crayonColors.size)
        assertTrue(ColoringCatalog.crayonColors.none { it.isEraser })
        assertTrue(ColoringCatalog.eraserTool.isEraser)
        assertEquals(ColoringCatalog.PAPER_WHITE_ARGB, ColoringCatalog.eraserTool.colorArgb)
        assertEquals(10, ColoringCatalog.allPaletteTools.size)
        assertEquals(0.28f, ColoringCatalog.VECTOR_GUIDE_ALPHA, 0.0001f)

        val sizes = BrushSizeOption.entries
        assertEquals(3, sizes.size)
        assertTrue(BrushSizeOption.SMALL.strokeWidthDp < BrushSizeOption.MEDIUM.strokeWidthDp)
        assertTrue(BrushSizeOption.MEDIUM.strokeWidthDp < BrushSizeOption.LARGE.strokeWidthDp)
    }

    @Test
    fun strokeReducers_supportClampingDeduplicationUndoAndClear() {
        val red = ColoringCatalog.crayonColors.first()
        val eraser = ColoringCatalog.eraserTool

        var strokes = ColoringCatalog.startStroke(
            strokes = emptyList(),
            startPoint = StrokePoint(-0.2f, 1.4f),
            tool = red,
            brushSize = BrushSizeOption.MEDIUM,
        )
        assertEquals(1, strokes.size)
        assertEquals(0f, strokes[0].points[0].xNorm, 0.0001f)
        assertEquals(1f, strokes[0].points[0].yNorm, 0.0001f)
        assertFalse(strokes[0].isEraser)

        // Tiny micro-jitter below threshold is ignored
        strokes = ColoringCatalog.appendPointToLastStroke(strokes, StrokePoint(0.0005f, 0.9998f))
        assertEquals(1, strokes[0].points.size)

        // Meaningful drag point is appended
        strokes = ColoringCatalog.appendPointToLastStroke(strokes, StrokePoint(0.5f, 0.5f))
        assertEquals(2, strokes[0].points.size)

        // Add second stroke (eraser)
        strokes = ColoringCatalog.startStroke(
            strokes = strokes,
            startPoint = StrokePoint(0.3f, 0.4f),
            tool = eraser,
            brushSize = BrushSizeOption.LARGE,
        )
        assertEquals(2, strokes.size)
        assertTrue(strokes[1].isEraser)
        assertEquals(BrushSizeOption.LARGE.strokeWidthDp, strokes[1].strokeWidthDp, 0.0001f)

        // Undo removes exactly 1 stroke
        strokes = ColoringCatalog.undoLastStroke(strokes)
        assertEquals(1, strokes.size)
        assertFalse(strokes[0].isEraser)

        // Clear removes all strokes
        strokes = ColoringCatalog.clearAllStrokes()
        assertTrue(strokes.isEmpty())

        // Undo on empty list stays empty safely
        assertTrue(ColoringCatalog.undoLastStroke(strokes).isEmpty())
    }

    @Test
    fun coloringMaskExtractor_vectorCreature_producesOpaqueWhiteMaskAndDarkOutlines() {
        val w = 24
        val h = 24
        val pixels = IntArray(w * h)
        val greenBody = 0xFF74C69D.toInt()
        val darkPupil = 0xFF1A1D21.toInt()

        // Draw a creature body square [6..17] x [6..17] with a dark pupil at (11, 11)
        for (y in 6..17) {
            for (x in 6..17) {
                pixels[y * w + x] = greenBody
            }
        }
        pixels[11 * w + 11] = darkPupil

        val result = com.example.model.ColoringMaskExtractor.extractVectorMaskAndOutline(pixels, w, h)

        // Outside body must remain transparent in both mask and outline (zero out-of-bounds bleed)
        assertEquals(0x00000000, result.maskPixels[2 * w + 2])
        assertEquals(0x00000000, result.outlinePixels[2 * w + 2])

        // Interior center away from boundary & dark pupil must be opaque white in mask and transparent in outline
        assertEquals(0xFFFFFFFF.toInt(), result.maskPixels[9 * w + 9])
        assertEquals(0x00000000, result.outlinePixels[9 * w + 9])

        // Outer perimeter pixel must be opaque white in mask AND dark outline on top layer
        assertEquals(0xFFFFFFFF.toInt(), result.maskPixels[6 * w + 10])
        assertTrue(((result.outlinePixels[6 * w + 10] ushr 24) and 0xFF) == 0xFF)

        // Dark pupil must stay crisp in outline layer
        assertTrue(((result.outlinePixels[11 * w + 11] ushr 24) and 0xFF) == 0xFF)
    }

    @Test
    fun coloringMaskExtractor_lineArtPng_fillsOnlyEnclosedInterior() {
        val w = 20
        val h = 20
        val pixels = IntArray(w * h)
        val blackInk = 0xFF111111.toInt()

        // Draw closed black box [5..14] x [5..14] on transparent background
        for (x in 5..14) {
            pixels[5 * w + x] = blackInk
            pixels[14 * w + x] = blackInk
        }
        for (y in 5..14) {
            pixels[y * w + 5] = blackInk
            pixels[y * w + 14] = blackInk
        }

        val mask = com.example.model.ColoringMaskExtractor.extractLineArtInteriorMask(pixels, w, h)

        // Exterior outside the box stays transparent so strokes outside are clipped away
        assertEquals(0x00000000, mask[1 * w + 1])
        assertEquals(0x00000000, mask[18 * w + 18])

        // Enclosed interior inside the box becomes opaque white fillable mask
        assertEquals(0xFFFFFFFF.toInt(), mask[9 * w + 9])
        assertEquals(0xFFFFFFFF.toInt(), mask[6 * w + 12])
        // Ink line border itself is also part of the mask so edges never show white halos
        assertEquals(0xFFFFFFFF.toInt(), mask[5 * w + 9])
    }
}

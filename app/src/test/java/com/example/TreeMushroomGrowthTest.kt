package com.example

import com.example.model.MushroomGrowthRules
import com.example.model.MushroomSizeStage
import com.example.model.TreeGeometryHelper
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TreeMushroomGrowthTest {

    @Test
    fun treeMushroomPlatforms_includeLeftRightAndCenterPositionsClearingMouth() {
        for (level in 6..16) {
            val stage = TreeGeometryHelper.specForLevel(level).stage
            val mouthY = TreeGeometryHelper.treeMouthYNorm(stage, level)
            val platforms = TreeGeometryHelper.treeMushroomPlatforms(
                treeLevel = level,
                aspectRatio = 1.78f,
                screenHeightPx = 1080f,
                density = 3f,
                growthProgress = 0.5f,
            )

            assertTrue("Lv $level must have left-side mushroom (side == -1)", platforms.any { it.side < 0 })
            assertTrue("Lv $level must have right-side mushroom (side == +1)", platforms.any { it.side > 0 })
            assertTrue("Lv $level must have center mushroom (side == 0)", platforms.any { it.side == 0 })

            platforms.forEach { p ->
                assertEquals(0.5f, p.growthProgress, 0.001f)
                if (p.side == 0) {
                    assertEquals(
                        "Center mushroom must sit at TREE_CENTER_X",
                        TreeGeometryHelper.TREE_CENTER_X,
                        p.worldNormX,
                        0.001f,
                    )
                    assertTrue(
                        "Center mushroom on Lv $level (y=${p.worldNormY}) must clear Tree Mouth (mouthY=$mouthY)",
                        abs(p.worldNormY - mouthY) >= 0.14f,
                    )
                } else if (p.side < 0) {
                    assertTrue("Left mushroom must sit left of trunk center", p.worldNormX < TreeGeometryHelper.TREE_CENTER_X)
                } else {
                    assertTrue("Right mushroom must sit right of trunk center", p.worldNormX > TreeGeometryHelper.TREE_CENTER_X)
                }
            }
        }
    }

    @Test
    fun treeMushroomPlatforms_plantedTiersFilterAndPerTierGrowth() {
        // Before any mushroom seed is planted -> empty list
        val unplanted = TreeGeometryHelper.treeMushroomPlatforms(
            treeLevel = 8,
            plantedTiers = emptySet(),
        )
        assertTrue("No mushrooms should appear before planting seeds", unplanted.isEmpty())

        // Plant left (tier 0) and center (tier 2) with independent growth values
        val planted = TreeGeometryHelper.treeMushroomPlatforms(
            treeLevel = 8,
            plantedTiers = setOf(0, 2),
            growthByTier = mapOf(0 to 0.90f, 2 to 0.10f),
        )
        assertEquals(2, planted.size)
        val left = planted.first { it.tierIndex == 0 }
        val center = planted.first { it.tierIndex == 2 }
        assertTrue(left.side < 0)
        assertEquals(0, center.side)
        assertTrue("Tier 0 at 0.90 should use large sprite", MushroomGrowthRules.isLargeSprite(left.growthProgress))
        assertFalse("Tier 2 at 0.10 should use small sprite", MushroomGrowthRules.isLargeSprite(center.growthProgress))
    }

    @Test
    fun mushroomGrowth_maturesFromSmallToLargeInTwoMinutes() {
        var growth = 0f
        var wasRaining = false

        assertEquals(MushroomSizeStage.SMALL, MushroomGrowthRules.sizeStageFor(growth))
        assertFalse(MushroomGrowthRules.isLargeSprite(growth))

        repeat(60) {
            val res = MushroomGrowthRules.stepGrowth(
                currentGrowth = growth,
                wasRaining = wasRaining,
                isRainingNow = false,
                dt = 1f,
            )
            growth = res.nextGrowth
            wasRaining = res.nextWasRaining
            assertFalse(res.bloomedFromRain)
        }
        assertEquals(0.5f, growth, 0.01f)
        assertEquals(MushroomSizeStage.MEDIUM, MushroomGrowthRules.sizeStageFor(growth))

        repeat(60) {
            val res = MushroomGrowthRules.stepGrowth(
                currentGrowth = growth,
                wasRaining = wasRaining,
                isRainingNow = false,
                dt = 1f,
            )
            growth = res.nextGrowth
            wasRaining = res.nextWasRaining
        }
        assertEquals(1f, growth, 0.001f)
        assertEquals(MushroomSizeStage.LARGE, MushroomGrowthRules.sizeStageFor(growth))
        assertTrue(MushroomGrowthRules.isLargeSprite(growth))
        assertTrue(
            "Visual scale must grow significantly from small to large",
            MushroomGrowthRules.visualScaleFor(1f) > MushroomGrowthRules.visualScaleFor(0f) + 0.40f,
        )
    }

    @Test
    fun mushroomGrowth_perTierMapBloomsAfterRainAndRoundTripsPersistence() {
        val planted = setOf(0, 1, 2)
        var map = mapOf(0 to 0.70f, 1 to 0.10f, 2 to 0.0f)
        var wasRaining = false

        // Rain falls for 4 seconds
        repeat(4) {
            val step = MushroomGrowthRules.stepTierGrowthMap(
                plantedTiers = planted,
                growthByTier = map,
                wasRaining = wasRaining,
                isRainingNow = true,
                dt = 1f,
            )
            map = step.nextGrowthByTier
            wasRaining = step.nextWasRaining
            assertFalse(step.bloomedFromRain)
        }
        assertTrue(wasRaining)
        assertTrue(map.getValue(2) < 0.25f)

        // Rain stops -> all planted mushrooms bloom immediately to 1.0f (LARGE)
        val afterRain = MushroomGrowthRules.stepTierGrowthMap(
            plantedTiers = planted,
            growthByTier = map,
            wasRaining = wasRaining,
            isRainingNow = false,
            dt = 0.05f,
        )
        assertTrue(afterRain.bloomedFromRain)
        assertFalse(afterRain.nextWasRaining)
        planted.forEach { tier ->
            assertEquals(1f, afterRain.nextGrowthByTier.getValue(tier), 0.001f)
            assertTrue(MushroomGrowthRules.isLargeSprite(afterRain.nextGrowthByTier.getValue(tier)))
        }

        // Verify persistence codec round-trip
        val encoded = MushroomGrowthRules.encodeTierGrowthMap(mapOf(0 to 0.25f, 2 to 1f))
        val decoded = MushroomGrowthRules.decodeTierGrowthMap(encoded)
        assertEquals(0.25f, decoded.getValue(0), 0.002f)
        assertEquals(1f, decoded.getValue(2), 0.002f)
    }
}

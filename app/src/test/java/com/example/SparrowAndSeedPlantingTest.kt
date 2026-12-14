package com.example

import com.example.model.EcosystemEngine
import com.example.model.EcosystemState
import com.example.model.SeedKind
import com.example.model.SparrowPhase
import com.example.model.TreeCameraView
import com.example.model.TreeGeometryHelper
import com.example.model.planting.FloraRenderLod
import com.example.model.planting.MeadowFloraEngine
import com.example.model.planting.PlantAnimationController
import com.example.model.planting.PlantAnimationPhase
import com.example.model.planting.PlantSeedType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SparrowAndSeedPlantingTest {

    @Test
    fun ecosystemSpawnsSinglePerchingAndHoppingSparrow_landsHopsAndDropsOnce() {
        val zooms = listOf(1.80f, 1.54f, 1.22f, 1.08f, 0.90f, 0.85f)
        val levels = listOf(1, 5, 8, 10, 12, 16)
        var uid = 1L

        for ((idx, level) in levels.withIndex()) {
            val zoom = zooms[idx]
            val stage = TreeGeometryHelper.specForLevel(level).stage
            val rng = Random(700 + level)
            var state = EcosystemState(
                sparrowCooldownSec = 0.01f,
                groundSpawnCooldownSec = 999f,
                eggSpawnCooldownSec = 999f,
                woodpeckerCooldownSec = 999f,
                eagleCooldownSec = 999f,
                trunkBeastCooldownSec = 999f,
                snakeCooldownSec = 999f,
                bearCooldownSec = 999f,
                giraffeCooldownSec = 999f,
                elephantCooldownSec = 999f,
                rhinoCooldownSec = 999f,
            )
            var sawFlyingIn = false
            var sawPerched = false
            var sawHopMotion = false
            var dropCount = 0
            var exited = false

            // Simulate up to 27.5s (550 steps @ 50ms) to cover wide Lv 12..16 FLYING_IN -> PERCHED (12.5s) + hops -> LEAVING_HAPPY -> exit
            for (stepIdx in 0 until 550) {
                val res = EcosystemEngine.step(
                    current = state,
                    treeLevel = level,
                    treeStage = stage,
                    activeBugs = emptyList(),
                    dt = 0.05f,
                    isDuelActive = false,
                    cameraZoom = zoom,
                    treeCameraView = TreeCameraView.LOWER_ROOT,
                    activeWorldScale = if (zoom >= 2.2f) zoom else 1f,
                    random = rng,
                    aspectRatio = 1.78f,
                    nextUid = { uid++ },
                )
                state = res.state
                if (res.spawnedRewardSeedAt != null) {
                    dropCount++
                }
                val sp = state.sparrow
                if (sp != null) {
                    assertTrue(sp.normX.isFinite() && sp.normY.isFinite())
                    when (sp.phase) {
                        SparrowPhase.FLYING_IN -> sawFlyingIn = true
                        SparrowPhase.PERCHED -> {
                            sawPerched = true
                            if (sp.hopAltitudeNormY > 0.001f || sp.hopStartX != sp.hopTargetX) {
                                sawHopMotion = true
                            }
                        }
                        else -> Unit
                    }
                } else if (sawPerched && !exited) {
                    exited = true
                    break
                }
            }

            assertTrue("Lv $level must spawn FLYING_IN sparrow", sawFlyingIn)
            assertTrue("Lv $level sparrow must land and perch", sawPerched)
            assertTrue("Lv $level perched sparrow must hop", sawHopMotion)
            assertEquals("Lv $level perched sparrow must drop reward seed once", 1, dropCount)
            assertTrue("Lv $level sparrow must leave cleanly after perching", exited)
        }
    }

    @Test
    fun rollSparrowDropSeed_hasFiftyPercentPlantSeedDropRateAcrossAllFiveTypes() {
        val rng = Random(12345)
        var plantCount = 0
        var letterCount = 0
        var treeCount = 0
        val seenPlantTypes = mutableSetOf<PlantSeedType>()
        val total = 10_000

        repeat(total) {
            val roll = MeadowFloraEngine.rollSparrowDropSeed(isTreeDead = false, random = rng)
            when (roll.kind) {
                SeedKind.OTHER_PLANT -> {
                    plantCount++
                    val pt = roll.plantSeedType
                    assertNotNull("Plant seed drop must carry a PlantSeedType", pt)
                    seenPlantTypes += pt!!
                }
                SeedKind.LETTER_SEED -> {
                    letterCount++
                    assertNull(roll.plantSeedType)
                }
                SeedKind.KNOWLEDGE_TREE -> {
                    treeCount++
                    assertNull(roll.plantSeedType)
                }
            }
        }

        val plantRatio = plantCount.toFloat() / total.toFloat()
        assertTrue("Plant seed drop rate must be ~50% (was $plantRatio)", plantRatio in 0.47f..0.53f)
        assertEquals("All 5 PlantSeedTypes must appear", PlantSeedType.entries.toSet(), seenPlantTypes)
        assertTrue(letterCount > 3500 && treeCount > 700)

        // Dead tree always drops KNOWLEDGE_TREE to help player revive
        val deadRoll = MeadowFloraEngine.rollSparrowDropSeed(isTreeDead = true, random = rng)
        assertEquals(SeedKind.KNOWLEDGE_TREE, deadRoll.kind)
        assertNull(deadRoll.plantSeedType)
    }

    @Test
    fun meadowFlowerPlanting_clustersNearbyIntoLushClumpsAndSeparatesFarSpots() {
        var nextId = 100L
        val first = MeadowFloraEngine.plantMeadowFlora(
            existing = emptyList(),
            type = PlantSeedType.MEADOW_FLOWER,
            rawNormX = 0.25f,
            rawNormY = 0.72f,
            treeLevel = 5,
            nextId = { nextId++ },
        )
        assertFalse(first.mergedIntoCluster)
        assertEquals(1, first.flora.size)
        assertEquals(1, first.affectedItem.clusterLevel)

        // Plant nearby -> merges and upgrades clusterLevel to 2!
        val second = MeadowFloraEngine.plantMeadowFlora(
            existing = first.flora,
            type = PlantSeedType.MEADOW_FLOWER,
            rawNormX = 0.27f,
            rawNormY = 0.73f,
            treeLevel = 5,
            nextId = { nextId++ },
        )
        assertTrue(second.mergedIntoCluster)
        assertEquals(1, second.flora.size)
        assertEquals(2, second.affectedItem.clusterLevel)
        assertEquals(PlantAnimationPhase.CLUSTER_UPGRADE_BURST, second.affectedItem.animationPhase)

        // Plant far away on right meadow -> creates distinct second clump
        val third = MeadowFloraEngine.plantMeadowFlora(
            existing = second.flora,
            type = PlantSeedType.MEADOW_FLOWER,
            rawNormX = 0.78f,
            rawNormY = 0.74f,
            treeLevel = 5,
            nextId = { nextId++ },
        )
        assertFalse(third.mergedIntoCluster)
        assertEquals(2, third.flora.size)
    }

    @Test
    fun flowerAndDandelionScaling_shrinksRelativeToTreeAndDandelionSwitchesToWhiteDotAtLv11() {
        var prevFlowerH = Float.MAX_VALUE
        for (level in 1..16) {
            val flowerH = MeadowFloraEngine.flowerVisualHeightDp(treeLevel = level, normY = 0.74f, clusterLevel = 1)
            val dandelionH = MeadowFloraEngine.dandelionVisualHeightDp(treeLevel = level, normY = 0.74f, clusterLevel = 1)
            assertTrue("Lv $level flower height must decrease or stay smaller as tree grows", flowerH <= prevFlowerH)
            assertTrue("Lv $level dandelion ($dandelionH) must be strictly smaller than flower ($flowerH)", dandelionH < flowerH)
            prevFlowerH = flowerH

            val expectedLod = if (level >= 11) FloraRenderLod.TINY_WHITE_DOT else FloraRenderLod.DETAILED
            assertEquals("Lv $level dandelion LOD mismatch", expectedLod, MeadowFloraEngine.dandelionRenderLod(level))
        }
        assertTrue(MeadowFloraEngine.dandelionWhiteDotRadiusDp(11, 0.75f) in 1.2f..3.2f)
        assertTrue(MeadowFloraEngine.dandelionWhiteDotRadiusDp(16, 0.75f) <= MeadowFloraEngine.dandelionWhiteDotRadiusDp(11, 0.75f))
    }

    @Test
    fun guidingArrows_supportTwoRootSpotsForVineAndArbitrarySlotOrderForMushroom() {
        val vineArrows = MeadowFloraEngine.computeSuggestedArrows(
            seedType = PlantSeedType.CLIMBING_VINE,
            treeLevel = 9,
            isVinePlanted = false,
        )
        assertEquals(2, vineArrows.size)
        assertEquals(setOf(-1, 1), vineArrows.mapNotNull { it.rootSide }.toSet())

        // Plant tier 2 first (arbitrary order!), ensure tier 0 & tier 1 & tier 3 remain selectable
        val mushArrows = MeadowFloraEngine.computeSuggestedArrows(
            seedType = PlantSeedType.WOOD_SHELF_MUSHROOM,
            treeLevel = 9,
            plantedMushroomTiers = setOf(2),
        )
        val remainingTiers = mushArrows.mapNotNull { it.tierIndex }.toSet()
        assertFalse(2 in remainingTiers)
        assertTrue(0 in remainingTiers && 1 in remainingTiers && 3 in remainingTiers)
    }

    @Test
    fun plantAnimationController_advancesPhasesAndProducesFiniteTransforms() {
        var nextId = 1L
        var items = MeadowFloraEngine.plantMeadowFlora(
            existing = emptyList(),
            type = PlantSeedType.REED_GRASS,
            rawNormX = 0.28f,
            rawNormY = 0.70f,
            treeLevel = 6,
            nextId = { nextId++ },
        ).flora
        assertEquals(PlantAnimationPhase.SEED_FALLING, items.first().animationPhase)

        // Advance past SEED_FALLING (0.34s) -> SPROUTING
        repeat(8) {
            items = MeadowFloraEngine.stepFloraAnimations(items, dt = 0.05f, isRaining = false, wasRaining = false)
        }
        assertEquals(PlantAnimationPhase.SPROUTING, items.first().animationPhase)

        // Advance past SPROUTING (0.60s) -> GROWING
        repeat(15) {
            items = MeadowFloraEngine.stepFloraAnimations(items, dt = 0.05f, isRaining = false, wasRaining = false)
        }
        assertEquals(PlantAnimationPhase.GROWING, items.first().animationPhase)

        // Rain stops -> immediate bloom to 1.0f & IDLE_SWAY
        items = MeadowFloraEngine.stepFloraAnimations(items, dt = 0.05f, isRaining = false, wasRaining = true)
        assertEquals(1f, items.first().growthProgress, 0.001f)
        assertEquals(PlantAnimationPhase.IDLE_SWAY, items.first().animationPhase)

        val transform = PlantAnimationController.computeTransform(
            flora = items.first(),
            treeLevel = 6,
            windPhase = 1.2f,
            windStrength = 0.5f,
            windDirection = 1f,
        )
        assertTrue(transform.scaleX.isFinite() && transform.scaleY.isFinite() && transform.swayDegrees.isFinite())
    }

    @Test
    fun persistenceCodecs_roundTripSeedsLegacyMigrationAndPlantedFlora() {
        val migrated = MeadowFloraEngine.decodePlantSeedCounts(raw = null, legacyOtherSeeds = 3)
        assertEquals(3, migrated[PlantSeedType.MEADOW_FLOWER])

        val counts = mapOf(
            PlantSeedType.WOOD_SHELF_MUSHROOM to 2,
            PlantSeedType.CLIMBING_VINE to 1,
            PlantSeedType.MEADOW_FLOWER to 5,
            PlantSeedType.REED_GRASS to 4,
            PlantSeedType.MEADOW_DANDELION to 3,
        )
        val encodedCounts = MeadowFloraEngine.encodePlantSeedCounts(counts)
        val decodedCounts = MeadowFloraEngine.decodePlantSeedCounts(encodedCounts, legacyOtherSeeds = 99)
        assertEquals(counts, decodedCounts)

        var id = 10L
        val flora = MeadowFloraEngine.plantMeadowFlora(
            existing = emptyList(),
            type = PlantSeedType.MEADOW_DANDELION,
            rawNormX = 0.71f,
            rawNormY = 0.77f,
            treeLevel = 12,
            nextId = { id++ },
            variantSeed = 42,
        ).flora
        val encodedFlora = MeadowFloraEngine.encodePlantedFlora(flora)
        val decodedFlora = MeadowFloraEngine.decodePlantedFlora(encodedFlora)
        assertEquals(1, decodedFlora.size)
        assertEquals(PlantSeedType.MEADOW_DANDELION, decodedFlora.first().type)
        assertEquals(42, decodedFlora.first().variantSeed)
        assertEquals(flora.first().normX, decodedFlora.first().normX, 0.001f)
        assertEquals(flora.first().normY, decodedFlora.first().normY, 0.001f)
    }
}

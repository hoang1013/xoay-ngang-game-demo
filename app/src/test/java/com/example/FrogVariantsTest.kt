package com.example

import com.example.model.ActiveBug
import com.example.model.ActiveFrog
import com.example.model.DepthLane
import com.example.model.DroppedToken
import com.example.model.EcosystemCreature
import com.example.model.EcosystemCreatureKind
import com.example.model.EcosystemState
import com.example.model.FallenBeehive
import com.example.model.FrogDuelRules
import com.example.model.FrogMotionEngine
import com.example.model.FrogVariant
import com.example.model.FrogVariantRules
import com.example.model.PurpleToadPreyType
import com.example.model.RewardSparrowState
import com.example.model.SparrowPhase
import com.example.model.SpeciesId
import com.example.model.TreeGeometryHelper
import com.example.model.TreeStage
import com.example.model.WorldEagle
import com.example.model.WorldEagleState
import com.example.model.YellowTreeFrogPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class FrogVariantsTest {

    @Test
    fun redMadFrog_unlocksStrictlyOnLastFiveLevels_12Through16() {
        for (lv in 1..11) {
            assertFalse("Lv $lv must not unlock Red Mad Frog", FrogVariantRules.isRedMadUnlockedForLevel(lv))
        }
        for (lv in 12..16) {
            assertTrue("Lv $lv must unlock Red Mad Frog", FrogVariantRules.isRedMadUnlockedForLevel(lv))
        }
    }

    @Test
    fun redMadFrog_hopsContinuously_andSpeedEatMinigameAllowsSwattingAnyWaveBug() {
        val redMad = FrogVariantRules.spawnRedMadFrog(uid = 1L, fromLeft = true, random = Random(7))
            .copy(
                normX = 0.35f,
                hopStartX = 0.35f,
                hopTargetX = 0.35f,
                isHopping = false,
                hopProgress = 1f,
                hopCooldownSec = 0.05f,
            )
        val stepped = FrogMotionEngine.stepFrogs(
            frogs = listOf(redMad),
            dt = 0.1f,
            stage = TreeStage.ANCIENT,
            treeLevel = 14,
            random = Random(7),
        )
        assertEquals(1, stepped.size)
        assertTrue("Red Mad Frog must launch hops continuously", stepped.first().isHopping)

        val angryRedMad = redMad.copy(isAngry = true, angryRemainingSec = 18f)
        assertTrue(FrogVariantRules.isSpeedEatMinigameActive(listOf(angryRedMad)))

        val unlockedWaveBug = ActiveBug(
            uid = 10L,
            species = SpeciesId.BUTTERFLY,
            normX = 0.50f,
            normY = 0.55f,
            vx = 0f,
            vy = 0f,
            assignedNumber = 3,
            isWaveBug = true,
            lockedByFrogUid = null,
        )
        assertTrue(
            "Speed-eat minigame must let player swat ANY wave bug",
            FrogDuelRules.canSwatBug(unlockedWaveBug, listOf(angryRedMad)),
        )
        assertTrue(
            "Player must score for swatting any wave bug during Red Mad speed-eat minigame",
            FrogDuelRules.doesPlayerScoreInDuel(unlockedWaveBug, listOf(angryRedMad)),
        )
    }

    @Test
    fun yellowTreeFrog_livesOnMushroomsTreetopCanopy_peeksAndDislodgesOnShake() {
        val level = 10
        val stage = TreeStage.WOODY_MATURE
        val platforms = TreeGeometryHelper.treeMushroomPlatforms(treeLevel = level)
        assertTrue(platforms.isNotEmpty())

        val yellow = FrogVariantRules.spawnYellowTreeFrog(
            uid = 2L,
            treeStage = stage,
            treeLevel = level,
            mushroomPlatforms = platforms,
            random = Random(3),
        )
        assertEquals(FrogVariant.YELLOW_TREE, yellow.variant)
        assertFalse("Yellow Tree Frog must match small frog size", yellow.isLarge)
        assertTrue(
            yellow.yellowTreePhase in setOf(
                YellowTreeFrogPhase.ON_MUSHROOM,
                YellowTreeFrogPhase.ON_TREETOP,
                YellowTreeFrogPhase.PEEKING_IN_CANOPY,
            ),
        )

        // Canopy hide -> peek cycle
        val hidingInCanopy = yellow.copy(
            perchedMushroomId = null,
            yellowTreePhase = YellowTreeFrogPhase.HIDING_IN_CANOPY,
            yellowPhaseTimerSec = 0.05f,
            yellowPeekProgress = 0f,
            isHopping = false,
        )
        val peeking = FrogVariantRules.stepYellowTreeFrog(
            frog = hidingInCanopy,
            dt = 0.10f,
            stage = stage,
            treeLevel = level,
            mushroomPlatforms = platforms,
            occupiedMushroomIds = emptySet(),
            random = Random(1),
        )
        assertEquals(YellowTreeFrogPhase.PEEKING_IN_CANOPY, peeking.yellowTreePhase)
        assertTrue(peeking.yellowPeekProgress > 0f)

        // Shake tree -> falls to grass, then either leaves or hides behind root
        val falling = FrogVariantRules.dislodgeYellowTreeFrogOnShake(yellow, random = Random(2))
        assertEquals(YellowTreeFrogPhase.SHAKEN_FALLING, falling.yellowTreePhase)
        assertTrue(falling.isHopping)

        var sawLeave = false
        var sawHideBehindRoot = false
        for (seed in 0 until 40) {
            var f = falling
            repeat(20) {
                f = FrogVariantRules.stepYellowTreeFrog(
                    frog = f,
                    dt = 0.05f,
                    stage = stage,
                    treeLevel = level,
                    mushroomPlatforms = platforms,
                    occupiedMushroomIds = emptySet(),
                    random = Random(seed),
                )
            }
            if (f.isLeaving) sawLeave = true
            if (f.yellowTreePhase == YellowTreeFrogPhase.HIDING_BEHIND_ROOT) sawHideBehindRoot = true
        }
        assertTrue("Shaken Yellow Tree Frog must sometimes leave after falling", sawLeave)
        assertTrue("Shaken Yellow Tree Frog must occasionally hide behind tree roots", sawHideBehindRoot)
    }

    @Test
    fun purpleGiantToad_is1_5xLargeFrog_eatsPreyAndNumbersWhenRampaging_andLeavesOnlyOnRepellent() {
        assertEquals(1.5f, FrogVariantRules.visualSizeMultiplier(FrogVariant.PURPLE_GIANT_TOAD), 0.001f)
        assertEquals(2, FrogVariantRules.PURPLE_TOAD_PROVOKE_TAPS)

        val calmToad = FrogVariantRules.spawnPurpleGiantToad(uid = 100L, fromLeft = true, random = Random(5))
            .copy(
                normX = 0.45f,
                normY = DepthLane.FOREGROUND.groundY,
                isHopping = false,
                hopProgress = 1f,
                toadPredationCooldownSec = 0f,
                toadCenterLashCooldownSec = 0f,
                isToadRampaging = false,
            )

        // Calm toad does NOT eat meadow numbers
        val numberToken = DroppedToken(
            uid = 50L,
            isNumber = true,
            numberValue = 7,
            normX = 0.50f,
            normY = DepthLane.FOREGROUND.groundY,
            depthLane = DepthLane.FOREGROUND,
        )
        val calmNumRes = FrogVariantRules.stepPurpleToadPredation(
            toad = calmToad,
            allFrogs = listOf(calmToad),
            ecosystem = EcosystemState(),
            tokens = listOf(numberToken),
            dt = 0.05f,
            random = Random(1),
        )
        assertEquals(PurpleToadPreyType.NONE, calmNumRes.preyType)
        assertNull(calmNumRes.eatenNumberTokenUid)

        // Rampaging toad DOES eat meadow numbers!
        val rampageToad = calmToad.copy(isToadRampaging = true)
        val angryNumRes = FrogVariantRules.stepPurpleToadPredation(
            toad = rampageToad,
            allFrogs = listOf(rampageToad),
            ecosystem = EcosystemState(),
            tokens = listOf(numberToken),
            dt = 0.05f,
            random = Random(1),
        )
        assertEquals(PurpleToadPreyType.MEADOW_NUMBER, angryNumRes.preyType)
        assertEquals(50L, angryNumRes.eatenNumberTokenUid)
        assertEquals(7, angryNumRes.eatenNumberValue)

        // Toad eats small frog
        val smallFrog = ActiveFrog(
            uid = 101L,
            isLarge = false,
            normX = 0.52f,
            normY = DepthLane.FOREGROUND.groundY,
        )
        val eatFrogRes = FrogVariantRules.stepPurpleToadPredation(
            toad = calmToad,
            allFrogs = listOf(calmToad, smallFrog),
            ecosystem = EcosystemState(),
            tokens = emptyList(),
            dt = 0.05f,
            random = Random(1),
        )
        assertEquals(PurpleToadPreyType.SMALL_FROG, eatFrogRes.preyType)
        assertEquals(101L, eatFrogRes.eatenFrogUid)

        // Toad eats sparrow
        val ecoWithSparrow = EcosystemState(
            sparrow = RewardSparrowState(
                uid = 201L,
                phase = SparrowPhase.PERCHED,
                normX = 0.52f,
                normY = 0.62f,
                targetX = 0.52f,
                targetY = 0.62f,
            ),
        )
        val eatSparrowRes = FrogVariantRules.stepPurpleToadPredation(
            toad = calmToad,
            allFrogs = listOf(calmToad),
            ecosystem = ecoWithSparrow,
            tokens = emptyList(),
            dt = 0.05f,
            random = Random(1),
        )
        assertEquals(PurpleToadPreyType.SPARROW, eatSparrowRes.preyType)
        assertTrue(eatSparrowRes.eatenSparrow)

        // Toad eats woodpecker
        val ecoWithWoodpecker = EcosystemState(
            creatures = listOf(
                EcosystemCreature(
                    uid = 301L,
                    kind = EcosystemCreatureKind.WOODPECKER,
                    normX = 0.50f,
                    normY = 0.55f,
                    depthLane = DepthLane.TREE_LEVEL,
                ),
            ),
        )
        val eatWpRes = FrogVariantRules.stepPurpleToadPredation(
            toad = calmToad,
            allFrogs = listOf(calmToad),
            ecosystem = ecoWithWoodpecker,
            tokens = emptyList(),
            dt = 0.05f,
            random = Random(1),
        )
        assertEquals(PurpleToadPreyType.WOODPECKER, eatWpRes.preyType)
        assertEquals(301L, eatWpRes.eatenWoodpeckerUid)

        // Rampaging toad lashes tongue into center of screen when no prey is in range
        val centerLashRes = FrogVariantRules.stepPurpleToadPredation(
            toad = rampageToad,
            allFrogs = listOf(rampageToad),
            ecosystem = EcosystemState(),
            tokens = emptyList(),
            dt = 0.05f,
            random = Random(1),
        )
        assertEquals(PurpleToadPreyType.CENTER_SCREEN_LASH, centerLashRes.preyType)
        assertTrue(centerLashRes.updatedToad.tongueTargetX in 0.45f..0.55f)
        assertTrue(centerLashRes.updatedToad.tongueTargetY in 0.43f..0.55f)
        assertTrue(centerLashRes.updatedToad.centerLashPulseSec > 0f)

        // Repellents: Snake, Tiger/Leopard, Eagle, Fallen Beehive on ground
        assertFalse(FrogVariantRules.hasPurpleToadRepellent(EcosystemState(), WorldEagleState(), emptyList()))
        assertTrue(
            FrogVariantRules.hasPurpleToadRepellent(
                EcosystemState(
                    creatures = listOf(
                        EcosystemCreature(
                            uid = 1L,
                            kind = EcosystemCreatureKind.SNAKE,
                            normX = 0.2f,
                            normY = 0.78f,
                            depthLane = DepthLane.FOREGROUND,
                        ),
                    ),
                ),
                WorldEagleState(),
                emptyList(),
            ),
        )
        assertTrue(
            FrogVariantRules.hasPurpleToadRepellent(
                EcosystemState(
                    creatures = listOf(
                        EcosystemCreature(
                            uid = 2L,
                            kind = EcosystemCreatureKind.TIGER_LEOPARD,
                            normX = 0.2f,
                            normY = 0.78f,
                            depthLane = DepthLane.FOREGROUND,
                        ),
                    ),
                ),
                WorldEagleState(),
                emptyList(),
            ),
        )
        assertTrue(
            FrogVariantRules.hasPurpleToadRepellent(
                EcosystemState(),
                WorldEagleState(activeEagle = WorldEagle(uid = 3L, normX = 0.5f, normY = 0.2f)),
                emptyList(),
            ),
        )
        // Airborne beehive does not repel yet; once it lands on the ground it repels!
        val fallingHive = FallenBeehive(uid = 4L, normX = 0.45f, normY = 0.35f, vx = 0.05f, vy = 0.1f, hasLanded = false)
        assertFalse(FrogVariantRules.hasPurpleToadRepellent(EcosystemState(), WorldEagleState(), listOf(fallingHive)))
        var hives = listOf(fallingHive)
        var landed = false
        repeat(40) {
            val (next, hit) = FrogVariantRules.stepFallenBeehives(hives, 0.05f)
            hives = next
            if (hit) landed = true
        }
        assertTrue("Fallen beehive must land on grass", landed)
        assertNotNull(hives.firstOrNull { it.hasLanded })
        assertTrue(FrogVariantRules.hasPurpleToadRepellent(EcosystemState(), WorldEagleState(), hives))
    }
}

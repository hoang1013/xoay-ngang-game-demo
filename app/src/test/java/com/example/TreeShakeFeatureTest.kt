package com.example

import com.example.model.CreatureBehaviorState
import com.example.model.DepthLane
import com.example.model.EcosystemCreature
import com.example.model.EcosystemCreatureKind
import com.example.model.EcosystemEngine
import com.example.model.EcosystemState
import com.example.model.RewardSparrowState
import com.example.model.SparrowPhase
import com.example.model.SpeciesId
import com.example.model.TreeCritterShakePhase
import com.example.model.TreeGeometryHelper
import com.example.model.TreeNest
import com.example.model.TreeNestKind
import com.example.model.TreeShakeReactionEngine
import com.example.model.TreeShakeReactionState
import com.example.model.TreeStage
import com.example.sensor.ShakeCycleDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class TreeShakeFeatureTest {

    @Test
    fun landscapeVerticalTwoCycleShakeTriggersAndRejectsHorizontalOrDepthAxes() {
        val detector = ShakeCycleDetector()

        // Horizontal-only (ly) side-to-side shakes in landscape must not trigger
        assertNull(detector.onLinearSample(0.0f, 14.0f, 0.0f, 1_000L))
        assertNull(detector.onLinearSample(0.0f, -14.0f, 0.0f, 1_120L))
        assertNull(detector.onLinearSample(0.0f, 14.0f, 0.0f, 1_240L))
        assertNull(detector.onLinearSample(0.0f, -14.0f, 0.0f, 1_360L))

        // Screen-normal (lz) taps must not trigger
        assertNull(detector.onLinearSample(0.0f, 0.0f, 15.0f, 2_000L))
        assertNull(detector.onLinearSample(0.0f, 0.0f, -15.0f, 2_120L))

        // Gyro rotational twists must not trigger
        assertNull(detector.onGyroSample(4.0f, -4.0f, 3.0f, 2_300L))

        // 2 continuous vertical (lx) up-down cycles in landscape:
        assertNull(detector.onLinearSample(9.8f, 0.5f, 0.2f, 3_000L))
        val preview = detector.onLinearSample(-10.1f, -0.4f, 0.1f, 3_140L)
        assertNotNull("Cycle 1 should emit subtle rustle preview", preview)
        assertFalse("Cycle 1 must be preview only", preview!!.isFullTrigger)
        assertEquals(1, preview.completedCycles)

        assertNull(detector.onLinearSample(10.3f, 0.3f, 0.0f, 3_280L))
        val full = detector.onLinearSample(-10.5f, -0.2f, 0.0f, 3_420L)
        assertNotNull("Cycle 2 should emit full tree shake", full)
        assertTrue("Cycle 2 must be full trigger", full!!.isFullTrigger)
        assertEquals(2, full.completedCycles)

        // Cooldown (< 1100ms) suppresses immediate re-trigger
        assertNull(detector.onLinearSample(11.0f, 0.0f, 0.0f, 3_600L))
        assertNull(detector.onLinearSample(-11.0f, 0.0f, 0.0f, 3_720L))
        assertNull(detector.onLinearSample(11.0f, 0.0f, 0.0f, 3_840L))
        assertNull(detector.onLinearSample(-11.0f, 0.0f, 0.0f, 3_960L))
    }

    @Test
    fun owlStartlesFliesOffAndReturnsToExactLiveAnchor() {
        val owlAnchor = TreeGeometryHelper.owlAnchor(TreeStage.ANCIENT, level = 8)
        val chamAnchor = TreeGeometryHelper.chameleonAnchor(TreeStage.ANCIENT, level = 8)
        val sqAnchor = TreeGeometryHelper.squirrelCanopyAnchor(TreeStage.ANCIENT, level = 8)

        var state = TreeShakeReactionEngine.triggerShake(
            current = TreeShakeReactionState(),
            owlVisible = true,
            owlAnchor = owlAnchor,
            chameleonVisible = false,
            chameleonAnchor = chamAnchor,
            squirrelOnTree = false,
            squirrelPosition = sqAnchor,
            random = Random(42),
        )

        assertEquals(TreeCritterShakePhase.STARTLED_FLYING, state.owl.phase)
        assertTrue(state.owl.isActive)

        var sawReturning = false
        var maxDistFromAnchor = 0f
        repeat(80) {
            state = TreeShakeReactionEngine.step(
                current = state,
                dt = 0.05f,
                owlAnchor = owlAnchor,
                chameleonAnchor = chamAnchor,
                squirrelAnchor = sqAnchor,
            )
            val dist = abs(state.owl.normX - owlAnchor.first) + abs(state.owl.normY - owlAnchor.second)
            if (dist > maxDistFromAnchor) maxDistFromAnchor = dist
            if (state.owl.phase == TreeCritterShakePhase.RETURNING_TO_PERCH) {
                sawReturning = true
            }
        }

        assertTrue("Owl must visibly fly off its perch", maxDistFromAnchor > 0.12f)
        assertTrue("Owl must transition through RETURNING_TO_PERCH", sawReturning)
        assertEquals(TreeCritterShakePhase.PERCHED, state.owl.phase)
        assertEquals(owlAnchor.first, state.owl.normX, 0.0005f)
        assertEquals(owlAnchor.second, state.owl.normY, 0.0005f)
        assertEquals(0f, state.owl.rotationDeg, 0.0005f)
    }

    @Test
    fun chameleonAndSquirrelTumbleBounceOnGrassAndClimbBackToExactAnchors() {
        val owlAnchor = TreeGeometryHelper.owlAnchor(TreeStage.WOODY_MATURE, level = 6)
        val chamAnchor = TreeGeometryHelper.chameleonAnchor(TreeStage.WOODY_MATURE, level = 6)
        val sqAnchor = TreeGeometryHelper.squirrelCanopyAnchor(TreeStage.WOODY_MATURE, level = 6)

        var state = TreeShakeReactionEngine.triggerShake(
            current = TreeShakeReactionState(),
            owlVisible = false,
            owlAnchor = owlAnchor,
            chameleonVisible = true,
            chameleonAnchor = chamAnchor,
            squirrelOnTree = true,
            squirrelPosition = sqAnchor,
            random = Random(7),
        )

        assertEquals(TreeCritterShakePhase.FALLING, state.chameleon.phase)
        assertEquals(TreeCritterShakePhase.FALLING, state.squirrel.phase)

        var chamHitGround = false
        var chamClimbed = false
        var sqHitGround = false
        var sqClimbed = false

        repeat(100) {
            state = TreeShakeReactionEngine.step(
                current = state,
                dt = 0.05f,
                owlAnchor = owlAnchor,
                chameleonAnchor = chamAnchor,
                squirrelAnchor = sqAnchor,
            )
            if (state.chameleon.phase == TreeCritterShakePhase.BOUNCED_ON_GROUND) chamHitGround = true
            if (state.chameleon.phase == TreeCritterShakePhase.CLIMBING_BACK) chamClimbed = true
            if (state.squirrel.phase == TreeCritterShakePhase.BOUNCED_ON_GROUND) sqHitGround = true
            if (state.squirrel.phase == TreeCritterShakePhase.CLIMBING_BACK) sqClimbed = true
        }

        assertTrue("Chameleon must reach ground bounce phase", chamHitGround)
        assertTrue("Chameleon must climb back up trunk", chamClimbed)
        assertEquals(TreeCritterShakePhase.PERCHED, state.chameleon.phase)
        assertEquals(chamAnchor.first, state.chameleon.normX, 0.0005f)
        assertEquals(chamAnchor.second, state.chameleon.normY, 0.0005f)

        assertTrue("Squirrel must reach ground bounce phase", sqHitGround)
        assertTrue("Squirrel must climb back up trunk", sqClimbed)
        assertEquals(TreeCritterShakePhase.PERCHED, state.squirrel.phase)
        assertEquals(sqAnchor.first, state.squirrel.normX, 0.0005f)
        assertEquals(sqAnchor.second, state.squirrel.normY, 0.0005f)
    }

    @Test
    fun fallingTrunkCrittersBounceFadeAndSpiderSwayDecaysToZero() {
        val anchor = 0.5f to 0.35f
        var uidCounter = 100L
        var state = TreeShakeReactionEngine.triggerShake(
            current = TreeShakeReactionState(),
            owlVisible = false,
            owlAnchor = anchor,
            chameleonVisible = false,
            chameleonAnchor = anchor,
            squirrelOnTree = false,
            squirrelPosition = anchor,
            dislodgedCritters = listOf(
                SpeciesId.CATERPILLAR to (0.48f to 0.42f),
                SpeciesId.LADYBUG to (0.53f to 0.38f),
            ),
            nextUid = { ++uidCounter },
            random = Random(99),
        )

        assertEquals(2, state.fallingCritters.size)
        assertTrue("Spider shake sway should activate immediately", state.spiderShakeTimerSec > 0f && abs(state.spiderShakeSwayDeg) > 1f)

        var sawBounce = false
        repeat(60) {
            state = TreeShakeReactionEngine.step(
                current = state,
                dt = 0.05f,
                owlAnchor = anchor,
                chameleonAnchor = anchor,
                squirrelAnchor = anchor,
            )
            if (state.fallingCritters.any { it.bounced }) {
                sawBounce = true
            }
        }

        assertTrue("Dislodged trunk critters must hit grass and bounce", sawBounce)
        assertTrue("Falling critters must fade out cleanly after max age", state.fallingCritters.isEmpty())
        assertEquals(0f, state.spiderShakeTimerSec, 0.0001f)
        assertEquals(0f, state.spiderShakeSwayDeg, 0.0001f)
    }

    @Test
    fun ecosystemOnTreeShakeFleesTreeClimbersAndCanopySparrowWhileKeepingGroundSparrow() {
        val wood = EcosystemCreature(
            uid = 1L,
            kind = EcosystemCreatureKind.WOODPECKER,
            depthLane = DepthLane.TREE_LEVEL,
            normX = 0.47f,
            normY = 0.45f,
            behavior = CreatureBehaviorState.ATTACKING_TREE,
        )
        val climbingSnake = EcosystemCreature(
            uid = 2L,
            kind = EcosystemCreatureKind.SNAKE,
            depthLane = DepthLane.TREE_LEVEL,
            normX = 0.52f,
            normY = 0.54f,
            behavior = CreatureBehaviorState.CLIMBING_TRUNK,
        )
        val groundSnake = EcosystemCreature(
            uid = 3L,
            kind = EcosystemCreatureKind.SNAKE,
            depthLane = DepthLane.FOREGROUND,
            normX = 0.25f,
            normY = 0.72f,
            behavior = CreatureBehaviorState.ROAMING,
        )
        val canopySparrow = RewardSparrowState(
            uid = 10L,
            normX = 0.56f,
            normY = 0.30f,
            targetX = 0.56f,
            targetY = 0.30f,
            phase = SparrowPhase.PERCHED,
            isGroundPerchedBehindTree = false,
        )
        val eggs = TreeNest(
            uid = 20L,
            kind = TreeNestKind.BUTTERFLY_EGGS,
            normX = 0.50f,
            normY = 0.36f,
        )

        val afterCanopy = EcosystemEngine.onTreeShake(
            EcosystemState(
                creatures = listOf(wood, climbingSnake, groundSnake),
                sparrow = canopySparrow,
                nests = listOf(eggs),
            ),
        )

        assertEquals(CreatureBehaviorState.FLEEING, afterCanopy.creatures.first { it.uid == 1L }.behavior)
        assertEquals(CreatureBehaviorState.FLEEING, afterCanopy.creatures.first { it.uid == 2L }.behavior)
        assertEquals(CreatureBehaviorState.ROAMING, afterCanopy.creatures.first { it.uid == 3L }.behavior)
        assertEquals(SparrowPhase.SCARED_AWAY, afterCanopy.sparrow?.phase)
        assertTrue("Butterfly eggs should be shaken off the tree", afterCanopy.nests.none { it.kind == TreeNestKind.BUTTERFLY_EGGS })

        // Lv 1-3 ground-perched behind-tree sparrow should NOT be scared off by canopy shake
        val groundSparrow = RewardSparrowState(
            uid = 11L,
            normX = 0.44f,
            normY = 0.71f,
            targetX = 0.44f,
            targetY = 0.71f,
            phase = SparrowPhase.PERCHED,
            isGroundPerchedBehindTree = true,
        )
        val afterGround = EcosystemEngine.onTreeShake(EcosystemState(sparrow = groundSparrow))
        assertEquals(SparrowPhase.PERCHED, afterGround.sparrow?.phase)
    }
}

package com.example

import com.example.model.CreatureBehaviorState
import com.example.model.CreatureScaleTier
import com.example.model.DepthLane
import com.example.model.EcosystemCreature
import com.example.model.EcosystemCreatureKind
import com.example.model.EcosystemEngine
import com.example.model.EcosystemState
import com.example.model.EntityWorldScaleConfig
import com.example.model.MeadowAnimalSeparator
import com.example.model.TreeGeometryHelper
import com.example.model.TreeStage
import com.example.model.WorldEntityKey
import com.example.model.rhino.RhinoBehaviorEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RhinoBehaviorEngineTest {

    @Test
    fun rhinoScale_isSlightlyLargerThanTigerAcrossAllSixZoomLevels() {
        assertTrue(
            "RHINO baseWorldUnits must be slightly larger than TIGER",
            EntityWorldScaleConfig.RHINO > EntityWorldScaleConfig.TIGER,
        )
        assertTrue(
            "RHINO must remain smaller than ELEPHANT",
            EntityWorldScaleConfig.RHINO < EntityWorldScaleConfig.ELEPHANT,
        )
        assertEquals(
            CreatureScaleTier.TIER_4_LARGE,
            EntityWorldScaleConfig.scaleTierFor(EntityWorldScaleConfig.RHINO),
        )
        assertEquals(
            WorldEntityKey.RHINO,
            EntityWorldScaleConfig.entityKeyFor(EcosystemCreatureKind.RHINO),
        )

        val zooms = listOf(1.80f, 1.54f, 1.22f, 1.08f, 0.90f, 0.85f)
        zooms.forEach { zoom ->
            val tigerDp = EntityWorldScaleConfig.computeDisplaySizeDp(
                entity = WorldEntityKey.TIGER,
                cameraZoom = zoom,
                screenHeightDp = 360f,
                depthLane = DepthLane.TREE_LEVEL,
            )
            val rhinoDp = EntityWorldScaleConfig.computeDisplaySizeDp(
                entity = WorldEntityKey.RHINO,
                cameraZoom = zoom,
                screenHeightDp = 360f,
                depthLane = DepthLane.TREE_LEVEL,
            )
            assertTrue("Rhino dp ($rhinoDp) > Tiger dp ($tigerDp) at zoom=$zoom", rhinoDp > tigerDp)
            assertTrue("Rhino dp ($rhinoDp) <= Tiger dp * 1.15f at zoom=$zoom", rhinoDp <= tigerDp * 1.15f)
        }
    }

    @Test
    fun activeFrontPatrolMode_spawnsAtLv10InFrontOfTreeWalksBackAndForthDealsZeroDamageAndExits() {
        assertFalse(
            "Until horn-ramming spritesheet is ready, HORN_RAM_ATTACK_ENABLED defaults to false",
            RhinoBehaviorEngine.HORN_RAM_ATTACK_ENABLED,
        )
        assertFalse(EcosystemEngine.isKindUnlockedForLevel(EcosystemCreatureKind.RHINO, 9))
        assertTrue(EcosystemEngine.isKindUnlockedForLevel(EcosystemCreatureKind.RHINO, 10))

        var uidCounter = 100L
        val nextUid = { uidCounter++ }
        val rng = Random(7)

        // Spawns at Level 10 when rhinoCooldownSec expires
        val initialState = EcosystemState(
            groundSpawnCooldownSec = 99f,
            eggSpawnCooldownSec = 99f,
            sparrowCooldownSec = 99f,
            woodpeckerCooldownSec = 99f,
            eagleCooldownSec = 99f,
            trunkBeastCooldownSec = 99f,
            snakeCooldownSec = 99f,
            bearCooldownSec = 99f,
            giraffeCooldownSec = 99f,
            elephantCooldownSec = 99f,
            rhinoCooldownSec = 0f,
        )
        val spawnedStep = EcosystemEngine.step(
            current = initialState,
            treeLevel = 10,
            treeStage = TreeStage.WOODY_MATURE,
            activeBugs = emptyList(),
            dt = 0.05f,
            isDuelActive = false,
            cameraZoom = 1.08f,
            nextUid = nextUid,
            random = rng,
        )
        val spawnedRhino = spawnedStep.state.creatures.firstOrNull { it.kind == EcosystemCreatureKind.RHINO }
        assertNotNull("Rhino should spawn at Lv 10+", spawnedRhino)
        spawnedRhino!!
        assertEquals(DepthLane.TREE_LEVEL, spawnedRhino.depthLane)
        assertEquals(RhinoBehaviorEngine.FRONT_PATROL_GROUND_Y, spawnedRhino.normY, 0.001f)
        assertEquals(CreatureBehaviorState.ROAMING, spawnedRhino.behavior)
        assertFalse(spawnedRhino.isActivelyDamagingTree)

        // Renders cleanly in front of tree (z > 3.0f)
        val zIndex = MeadowAnimalSeparator.groundAnimalZIndex(
            depthLane = spawnedRhino.depthLane,
            effectiveFootY = spawnedRhino.normY,
            isAtTreeRoot = false,
            tieBreakerUid = spawnedRhino.uid,
        )
        assertTrue("Front-patrol rhino zIndex ($zIndex) must be > tree z (3f)", zIndex > 3.0f)

        // Walk across patrol zone, bounce at right bound, deal 0 damage
        var patrolling = spawnedRhino.copy(normX = 0.80f, facingRight = true, ageSec = 2.0f)
        var flippedLeft = false
        for (i in 1..25) {
            val stepRes = EcosystemEngine.step(
                current = EcosystemState(
                    creatures = listOf(patrolling),
                    groundSpawnCooldownSec = 99f,
                    eggSpawnCooldownSec = 99f,
                    sparrowCooldownSec = 99f,
                    woodpeckerCooldownSec = 99f,
                    eagleCooldownSec = 99f,
                    trunkBeastCooldownSec = 99f,
                    snakeCooldownSec = 99f,
                    bearCooldownSec = 99f,
                    giraffeCooldownSec = 99f,
                    elephantCooldownSec = 99f,
                    rhinoCooldownSec = 99f,
                ),
                treeLevel = 10,
                treeStage = TreeStage.WOODY_MATURE,
                activeBugs = emptyList(),
                dt = 0.1f,
                isDuelActive = false,
                cameraZoom = 1.08f,
                nextUid = nextUid,
                random = rng,
            )
            assertEquals(0f, stepRes.damageDealtThisStep, 0.0001f)
            assertFalse(stepRes.triggerTreeShake)
            val updated = stepRes.state.creatures.first { it.kind == EcosystemCreatureKind.RHINO }
            if (!updated.facingRight) flippedLeft = true
            patrolling = updated
        }
        assertTrue("Patrolling rhino must turn around at right patrol bound", flippedLeft)

        // Tapping rhino shoos it into FLEEING
        val tapRes = EcosystemEngine.onTapCreature(
            current = EcosystemState(creatures = listOf(patrolling)),
            uid = patrolling.uid,
            cameraZoom = 1.08f,
        )
        assertTrue(tapRes.handled)
        assertEquals(CreatureBehaviorState.FLEEING, tapRes.state.creatures.first().behavior)

        // After PATROL_MAX_DURATION_SEC at outer edge, rhino enters rear-3/4 forest exit and despawns
        var retiring = patrolling.copy(
            normX = 0.94f,
            facingRight = true,
            ageSec = RhinoBehaviorEngine.PATROL_MAX_DURATION_SEC + 0.1f,
        )
        var sawExitProg = false
        var despawned = false
        for (i in 1..30) {
            val res = RhinoBehaviorEngine.step(
                creature = retiring,
                dt = 0.1f,
                attackDt = 0.1f,
                newAge = retiring.ageSec + 0.1f,
                nextPulse = 0f,
                isDuelActive = false,
                ecoSpeedScale = 1f,
                aspectScaleX = 1f,
                safeAspect = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
                trunkHalfW = 0.04f,
                contactOffset = 0.03f,
                groundTreeY = TreeGeometryHelper.TREE_GROUND_Y,
                minExitX = -0.18f,
                maxExitX = 1.18f,
                forestHorizonTargetY = 0.56f,
                forestExitDurationSec = EcosystemEngine.FOREST_EXIT_DURATION_SEC,
                hornRamAttackEnabled = false,
            )
            val next = res.creature
            if (next == null) {
                despawned = true
                break
            }
            if (next.forestExitProgress > 0f) sawExitProg = true
            retiring = next
        }
        assertTrue("Retiring rhino must enter forestExitProgress", sawExitProg)
        assertTrue("Retiring rhino must despawn cleanly", despawned)
    }

    @Test
    fun hornRamAttackMode_chargesTrunkRamsWithHornAndGuardsInvalidDt() {
        var rhino = EcosystemCreature(
            uid = 55L,
            kind = EcosystemCreatureKind.RHINO,
            depthLane = DepthLane.TREE_LEVEL,
            normX = 0.30f,
            normY = TreeGeometryHelper.TREE_GROUND_Y,
            facingRight = true,
            behavior = CreatureBehaviorState.APPROACHING_TREE,
            isLeftSideOfTree = true,
            actionTimerSec = RhinoBehaviorEngine.HORN_RAM_INTERVAL_SEC,
        )

        // Guard invalid dt
        val nanStep = RhinoBehaviorEngine.step(
            creature = rhino,
            dt = Float.NaN,
            attackDt = 0.1f,
            newAge = 1f,
            nextPulse = 0f,
            isDuelActive = false,
            ecoSpeedScale = 1f,
            aspectScaleX = 1f,
            safeAspect = 1.77f,
            trunkHalfW = 0.04f,
            contactOffset = 0.03f,
            groundTreeY = TreeGeometryHelper.TREE_GROUND_Y,
            minExitX = -0.18f,
            maxExitX = 1.18f,
            forestHorizonTargetY = 0.56f,
            forestExitDurationSec = 1.25f,
            hornRamAttackEnabled = true,
        )
        assertEquals(rhino, nanStep.creature)
        assertEquals(0f, nanStep.damageDealt, 0.0001f)

        // Charge toward trunk until first horn ram impact
        var firstImpactDamage = 0f
        var sawCharge = false
        var sawShake = false
        var sawHeavyImpact = false
        for (i in 1..25) {
            val res = RhinoBehaviorEngine.step(
                creature = rhino,
                dt = 0.1f,
                attackDt = 0.1f,
                newAge = rhino.ageSec + 0.1f,
                nextPulse = 0f,
                isDuelActive = false,
                ecoSpeedScale = 1f,
                aspectScaleX = 1f,
                safeAspect = 1.77f,
                trunkHalfW = 0.04f,
                contactOffset = 0.03f,
                groundTreeY = TreeGeometryHelper.TREE_GROUND_Y,
                minExitX = -0.18f,
                maxExitX = 1.18f,
                forestHorizonTargetY = 0.56f,
                forestExitDurationSec = 1.25f,
                hornRamAttackEnabled = true,
            )
            rhino = res.creature!!
            if (rhino.behavior == CreatureBehaviorState.AGITATED_CHARGE) sawCharge = true
            if (res.damageDealt > 0f) {
                firstImpactDamage = res.damageDealt
                sawShake = res.triggerTreeShake
                sawHeavyImpact = res.playHeavyImpact
                break
            }
        }
        assertTrue("Rhino must enter AGITATED_CHARGE when approaching trunk", sawCharge)
        assertEquals(CreatureBehaviorState.ATTACKING_TREE, rhino.behavior)
        assertEquals(RhinoBehaviorEngine.HORN_RAM_DAMAGE, firstImpactDamage, 0.001f)
        assertTrue(sawShake)
        assertTrue(sawHeavyImpact)

        // Duel pauses attack countdown
        val pausedRes = RhinoBehaviorEngine.step(
            creature = rhino,
            dt = 0.5f,
            attackDt = 0.5f,
            newAge = rhino.ageSec + 0.5f,
            nextPulse = 0.5f,
            isDuelActive = true,
            ecoSpeedScale = 1f,
            aspectScaleX = 1f,
            safeAspect = 1.77f,
            trunkHalfW = 0.04f,
            contactOffset = 0.03f,
            groundTreeY = TreeGeometryHelper.TREE_GROUND_Y,
            minExitX = -0.18f,
            maxExitX = 1.18f,
            forestHorizonTargetY = 0.56f,
            forestExitDurationSec = 1.25f,
            hornRamAttackEnabled = true,
        )
        assertEquals(0f, pausedRes.damageDealt, 0.0001f)
        assertEquals(rhino.actionTimerSec, pausedRes.creature!!.actionTimerSec, 0.001f)

        // Subsequent horn ram fires after HORN_RAM_INTERVAL_SEC
        var repeatDamage = 0f
        for (i in 1..40) {
            val res = RhinoBehaviorEngine.step(
                creature = rhino,
                dt = 0.1f,
                attackDt = 0.1f,
                newAge = rhino.ageSec + 0.1f,
                nextPulse = 0f,
                isDuelActive = false,
                ecoSpeedScale = 1f,
                aspectScaleX = 1f,
                safeAspect = 1.77f,
                trunkHalfW = 0.04f,
                contactOffset = 0.03f,
                groundTreeY = TreeGeometryHelper.TREE_GROUND_Y,
                minExitX = -0.18f,
                maxExitX = 1.18f,
                forestHorizonTargetY = 0.56f,
                forestExitDurationSec = 1.25f,
                hornRamAttackEnabled = true,
            )
            rhino = res.creature!!
            if (res.damageDealt > 0f) {
                repeatDamage = res.damageDealt
                break
            }
        }
        assertEquals(RhinoBehaviorEngine.HORN_RAM_DAMAGE, repeatDamage, 0.001f)
    }
}

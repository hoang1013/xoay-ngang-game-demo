package com.example

import com.example.model.ActiveBug
import com.example.model.EcosystemEngine
import com.example.model.EcosystemState
import com.example.model.FallenBeehive
import com.example.model.SpeciesId
import com.example.model.TreeNest
import com.example.model.TreeNestKind
import com.example.model.TreeStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BeehiveLevelingTest {

    private fun makeHoneyBee(
        uid: Long,
        spawnDelaySec: Float = 0f,
        isFakeDecoyBee: Boolean = false,
    ): ActiveBug = ActiveBug(
        uid = uid,
        species = SpeciesId.HONEY_BEE,
        normX = 0.45f,
        normY = 0.35f,
        vx = 0.05f,
        vy = 0.01f,
        spawnDelaySec = spawnDelaySec,
        isFakeDecoyBee = isFakeDecoyBee,
    )

    private fun quietBaseState(): EcosystemState = EcosystemState(
        hiddenHealth = 100f,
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
    )

    @Test
    fun beehiveSpawnsEveryTimeThreeDistinctLodHoneyBeesAppear() {
        var uidCounter = 1000L
        val nextUid = { ++uidCounter }
        val rng = Random(42)
        var state = quietBaseState()

        // 1. Non-LOD zoom (cameraZoom = 1.20f) with 3 bees must NOT spawn a beehive
        val nonLodBees = listOf(makeHoneyBee(1L), makeHoneyBee(2L), makeHoneyBee(3L))
        repeat(10) {
            state = EcosystemEngine.step(
                current = state,
                treeLevel = 12,
                treeStage = TreeStage.ANCIENT,
                activeBugs = nonLodBees,
                dt = 0.2f,
                isDuelActive = false,
                cameraZoom = 1.20f,
                random = rng,
                nextUid = nextUid,
            ).state
        }
        assertEquals(0, state.nests.count { it.kind == TreeNestKind.BEEHIVE })
        assertEquals(0, state.lodBeeAppearanceCount)

        // 2. LOD zoom (cameraZoom = 0.90f): 2 real LOD bees + 1 fake decoy + 1 delayed bee must NOT spawn a hive yet
        val twoRealPlusIgnored = listOf(
            makeHoneyBee(10L),
            makeHoneyBee(11L),
            makeHoneyBee(12L, isFakeDecoyBee = true),
            makeHoneyBee(13L, spawnDelaySec = 1.0f),
        )
        repeat(10) {
            state = EcosystemEngine.step(
                current = state,
                treeLevel = 12,
                treeStage = TreeStage.ANCIENT,
                activeBugs = twoRealPlusIgnored,
                dt = 0.1f,
                isDuelActive = false,
                cameraZoom = 0.90f,
                random = rng,
                nextUid = nextUid,
            ).state
        }
        assertEquals("Only 2 real LOD bees appeared; must not double-count across frames", 2, state.lodBeeAppearanceCount)
        assertEquals(0, state.nests.count { it.kind == TreeNestKind.BEEHIVE })

        // 3. Delayed bee #13 now enters screen (spawnDelaySec = 0f) -> 3rd LOD bee triggers 1st beehive!
        val thirdArrived = listOf(
            makeHoneyBee(10L),
            makeHoneyBee(11L),
            makeHoneyBee(13L, spawnDelaySec = 0f),
        )
        val spawnRes1 = EcosystemEngine.step(
            current = state,
            treeLevel = 12,
            treeStage = TreeStage.ANCIENT,
            activeBugs = thirdArrived,
            dt = 0.1f,
            isDuelActive = false,
            cameraZoom = 0.90f,
            random = rng,
            nextUid = nextUid,
        )
        state = spawnRes1.state
        assertEquals("3 LOD honey bees must spawn 1 beehive", 1, state.nests.count { it.kind == TreeNestKind.BEEHIVE })
        assertEquals("Counter must reset to 0 after spawning", 0, state.lodBeeAppearanceCount)
        assertEquals(1, state.nests.first { it.kind == TreeNestKind.BEEHIVE }.level)

        // 4. 3 more distinct LOD bees appear -> 2nd beehive spawns!
        val nextThreeBees = listOf(makeHoneyBee(20L), makeHoneyBee(21L), makeHoneyBee(22L))
        state = EcosystemEngine.step(
            current = state,
            treeLevel = 12,
            treeStage = TreeStage.ANCIENT,
            activeBugs = nextThreeBees,
            dt = 0.1f,
            isDuelActive = false,
            cameraZoom = 0.90f,
            random = rng,
            nextUid = nextUid,
        ).state
        assertEquals("6 total LOD bees must spawn 2 beehives", 2, state.nests.count { it.kind == TreeNestKind.BEEHIVE })

        // 5. 6 more distinct LOD bees appear -> fills up to MAX_ACTIVE_BEEHIVES (4)
        val sixMoreBees = (30L..35L).map { makeHoneyBee(it) }
        state = EcosystemEngine.step(
            current = state,
            treeLevel = 12,
            treeStage = TreeStage.ANCIENT,
            activeBugs = sixMoreBees,
            dt = 0.1f,
            isDuelActive = false,
            cameraZoom = 0.90f,
            random = rng,
            nextUid = nextUid,
        ).state
        assertEquals(EcosystemEngine.MAX_ACTIVE_BEEHIVES, state.nests.count { it.kind == TreeNestKind.BEEHIVE })

        // 6. Another 3 LOD bees at cap powers up an existing hive instead of exceeding cap
        val levelSumBefore = state.nests.filter { it.kind == TreeNestKind.BEEHIVE }.sumOf { it.level }
        val bonusThreeBees = (40L..42L).map { makeHoneyBee(it) }
        state = EcosystemEngine.step(
            current = state,
            treeLevel = 12,
            treeStage = TreeStage.ANCIENT,
            activeBugs = bonusThreeBees,
            dt = 0.1f,
            isDuelActive = false,
            cameraZoom = 0.90f,
            random = rng,
            nextUid = nextUid,
        ).state
        assertEquals(EcosystemEngine.MAX_ACTIVE_BEEHIVES, state.nests.count { it.kind == TreeNestKind.BEEHIVE })
        val levelSumAfter = state.nests.filter { it.kind == TreeNestKind.BEEHIVE }.sumOf { it.level }
        assertTrue("3 LOD bees at hive cap should upgrade an existing hive", levelSumAfter > levelSumBefore)
    }

    @Test
    fun beehiveGrowsBiggerAndLevelsUpTheLongerItStaysOnTree() {
        var uidCounter = 2000L
        val nextUid = { ++uidCounter }
        val rng = Random(7)
        val initialHive = TreeNest(
            uid = 1L,
            kind = TreeNestKind.BEEHIVE,
            normX = 0.58f,
            normY = 0.42f,
            level = 1,
            growthSec = 0f,
        )
        var state = quietBaseState().copy(nests = listOf(initialHive))
        var previousScale = EcosystemEngine.beehiveVisualScale(initialHive)
        var previousGrowth = initialHive.growthSec

        // Step 50 seconds on Lv 14 tree -> hive must steadily grow larger and reach max level 5
        repeat(500) {
            state = EcosystemEngine.step(
                current = state,
                treeLevel = 14,
                treeStage = TreeStage.GIANT_GREAT,
                activeBugs = emptyList(),
                dt = 0.1f,
                isDuelActive = false,
                cameraZoom = 0.85f,
                minHealthFloor = 50f,
                random = rng,
                nextUid = nextUid,
            ).state
            val hive = state.nests.first { it.kind == TreeNestKind.BEEHIVE }
            val currentScale = EcosystemEngine.beehiveVisualScale(hive)
            assertTrue("Beehive scale must never shrink", currentScale >= previousScale - 0.0001f)
            assertTrue("Beehive growthSec must never decrease", hive.growthSec >= previousGrowth - 0.0001f)
            previousScale = currentScale
            previousGrowth = hive.growthSec
        }

        val finalHive = state.nests.first { it.kind == TreeNestKind.BEEHIVE }
        assertEquals("Long-lived beehive should reach max level 3 (Cấp 3)", EcosystemEngine.BEEHIVE_MAX_LEVEL, finalHive.level)
        assertEquals(3, finalHive.level)
        assertTrue(
            "Level 3 beehive visual scale must be dramatically larger than fresh Level 1",
            EcosystemEngine.beehiveVisualScale(finalHive) > EcosystemEngine.beehiveVisualScale(initialHive) * 2.0f,
        )
    }

    @Test
    fun largerTreeGrowsBeehiveStrictlyFaster() {
        // Verify monotonic growth rate across all 16 tree levels
        for (lvl in 1 until 16) {
            val rateLower = EcosystemEngine.beehiveGrowthRateMultiplier(lvl)
            val rateHigher = EcosystemEngine.beehiveGrowthRateMultiplier(lvl + 1)
            assertTrue(
                "Tree Lv ${lvl + 1} ($rateHigher) must grow beehives faster than Lv $lvl ($rateLower)",
                rateHigher > rateLower,
            )
        }

        // Simulate identical Lv 1 beehives for 15 seconds on Lv 12 vs Lv 16
        fun simulateFor(treeLevel: Int, stage: TreeStage, zoom: Float): TreeNest {
            var uid = 3000L
            var state = quietBaseState().copy(
                nests = listOf(
                    TreeNest(
                        uid = 99L,
                        kind = TreeNestKind.BEEHIVE,
                        normX = 0.58f,
                        normY = 0.42f,
                        level = 1,
                        growthSec = 0f,
                    ),
                ),
            )
            repeat(150) { // 15.0s
                state = EcosystemEngine.step(
                    current = state,
                    treeLevel = treeLevel,
                    treeStage = stage,
                    activeBugs = emptyList(),
                    dt = 0.1f,
                    isDuelActive = false,
                    cameraZoom = zoom,
                    minHealthFloor = 50f,
                    random = Random(123),
                    nextUid = { ++uid },
                ).state
            }
            return state.nests.first { it.kind == TreeNestKind.BEEHIVE }
        }

        val hiveOnLv12 = simulateFor(12, TreeStage.ANCIENT, 0.90f)
        val hiveOnLv16 = simulateFor(16, TreeStage.GIANT_GREAT, 0.85f)

        assertTrue(
            "Lv 16 hive growth (${hiveOnLv16.growthSec}) must exceed Lv 12 hive growth (${hiveOnLv12.growthSec})",
            hiveOnLv16.growthSec > hiveOnLv12.growthSec * 1.3f,
        )
        assertTrue(
            "Lv 16 hive visual scale must exceed Lv 12 hive visual scale after equal elapsed time",
            EcosystemEngine.beehiveVisualScale(hiveOnLv16) > EcosystemEngine.beehiveVisualScale(hiveOnLv12),
        )
        assertTrue(
            "Lv 16 hive level (${hiveOnLv16.level}) must be >= Lv 12 hive level (${hiveOnLv12.level})",
            hiveOnLv16.level >= hiveOnLv12.level,
        )
    }

    @Test
    fun fallenBeehiveCarriesGrownLevelAndVisualScale() {
        val grownHive = TreeNest(
            uid = 77L,
            kind = TreeNestKind.BEEHIVE,
            normX = 0.60f,
            normY = 0.40f,
            level = 3,
            growthSec = EcosystemEngine.BEEHIVE_BASE_SEC_PER_LEVEL * 2f,
        )
        val scale = EcosystemEngine.beehiveVisualScale(grownHive)
        val fallen = FallenBeehive(
            uid = 88L,
            normX = grownHive.normX,
            normY = grownHive.normY,
            vx = 0.1f,
            vy = 0.05f,
            hiveLevel = grownHive.level,
            scaleMultiplier = scale,
        )
        assertEquals(3, fallen.hiveLevel)
        assertEquals(scale, fallen.scaleMultiplier, 0.001f)
        assertTrue("Grown Cấp 3 fallen beehive scale should exceed 1.7f", fallen.scaleMultiplier > 1.7f)
    }
}

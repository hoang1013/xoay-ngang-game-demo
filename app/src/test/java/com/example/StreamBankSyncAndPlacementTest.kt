package com.example

import com.example.model.EvolutionKeystoneConfig
import com.example.model.FrogWaterClipMode
import com.example.model.ParentDifficultyMode
import com.example.model.SmartAnswerMagnet
import com.example.model.scenes.StreamBitmapTerrainMask
import com.example.model.scenes.StreamFrog
import com.example.model.scenes.StreamFrogMode
import com.example.model.scenes.StreamLessonKind
import com.example.model.scenes.StreamLilyPad
import com.example.model.scenes.StreamMeadowEngine
import com.example.model.scenes.StreamMeadowGeometry
import com.example.model.scenes.StreamMeadowState
import com.example.model.stream.StreamAquaticEcosystemEngine
import com.example.model.stream.StreamAquaticSpecies
import com.example.model.stream.StreamBankGeometry
import com.example.model.stream.StreamBankProfileCatalog
import com.example.model.stream.StreamBankSide
import com.example.model.stream.StreamLeftBankLogGame
import com.example.model.stream.StreamLilyPadPlacer
import com.example.model.stream.StreamTurtlePhase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

class StreamBankSyncAndPlacementTest {

    @After
    fun tearDown() {
        StreamBitmapTerrainMask.resetForTesting()
    }

    @Test
    fun singleBankProfiles_coverTwentyToThirtyFivePercentDisplayAreaAndLeaveWideWater() {
        assertNotEquals(StreamBankSide.LEFT.drawableResId, StreamBankSide.RIGHT.drawableResId)
        assertTrue(StreamBankSide.LEFT.drawableResId != 0)
        assertTrue(StreamBankSide.RIGHT.drawableResId != 0)

        for (side in StreamBankSide.entries) {
            assertTrue(
                "$side declared display area (${side.displayBankAreaFraction}) must be in 20%..35%",
                side.displayBankAreaFraction in StreamBankProfileCatalog.MIN_BANK_DISPLAY_AREA_FRACTION..StreamBankProfileCatalog.MAX_BANK_DISPLAY_AREA_FRACTION,
            )
            val estimated = StreamBankProfileCatalog.estimatedDisplayBankAreaFraction(side)
            assertTrue(
                "$side contour estimated display area ($estimated) must be in 20%..35%",
                estimated in StreamBankProfileCatalog.MIN_BANK_DISPLAY_AREA_FRACTION..StreamBankProfileCatalog.MAX_BANK_DISPLAY_AREA_FRACTION,
            )
            // Water must remain wide (>= 55% width) across all 12 axes
            for (axis in 0 until StreamMeadowGeometry.AXIS_COUNT) {
                val y = StreamMeadowGeometry.axisNormY(axis)
                val (waterL, waterR) = StreamMeadowGeometry.riverBoundsAt(y, bankSide = side)
                assertTrue("Water span monotonic on $side axis $axis", waterL <= waterR)
                assertTrue("Water wide on $side axis $axis (w=${waterR - waterL})", waterR - waterL >= 0.55f)
            }
        }

        // Invalid / non-finite t inputs safely clamped via safeCoerceIn
        val (nanL, nanR) = StreamBankProfileCatalog.waterBoundsUAtT(StreamBankSide.LEFT, Float.NaN)
        assertTrue(nanL.isFinite() && nanR.isFinite() && nanL <= nanR)
        val (infL, infR) = StreamBankProfileCatalog.waterBoundsUAtT(StreamBankSide.RIGHT, Float.POSITIVE_INFINITY)
        assertTrue(infL.isFinite() && infR.isFinite() && infL <= infR)
    }

    @Test
    fun upToTenFrogsOnSingleBank_staySeparatedOnLandAcrossBothBankSidesAndAspects() {
        assertEquals(10, StreamBankProfileCatalog.MAX_FROGS_ON_BANK)
        val aspects = listOf(16f / 9f, 20f / 9f)
        val rng = Random(202604)
        var uid = 800_000L

        for (side in StreamBankSide.entries) {
            for (aspect in aspects) {
                var state = StreamMeadowEngine.buildRound(
                    parentMode = ParentDifficultyMode.SUPER,
                    treeLevel = 14,
                    roundNumber = 3, // COUNT_ORDER with 10 frogs
                    startUid = uid,
                    random = rng,
                    aspectRatio = aspect,
                    bankSide = side,
                )
                uid += 20L
                assertEquals(StreamLessonKind.COUNT_ORDER, state.lessonKind)
                assertEquals(side, state.activeBankSide)
                assertEquals(10, state.frogs.size)

                // Verify initial 10 frogs have zero stacking and sit cleanly on the active bank
                for (i in state.frogs.indices) {
                    val a = state.frogs[i]
                    assertFalse(
                        "Frog ${a.uid} on $side must stay out of water",
                        StreamMeadowGeometry.isInWater(a.normX, a.normY, bankSide = side),
                    )
                    if (side == StreamBankSide.LEFT) {
                        assertTrue("Left-bank frog must stay on left side (x=${a.normX})", a.normX < 0.42f)
                        if (a.axisIndex <= 2) {
                            assertTrue("Upper left frog clears top-left HUD (x=${a.normX})", a.normX >= 0.21f)
                        }
                    } else {
                        assertTrue("Right-bank frog must stay on right side (x=${a.normX})", a.normX > 0.56f)
                    }
                    for (j in i + 1 until state.frogs.size) {
                        val b = state.frogs[j]
                        val ratio = StreamMeadowGeometry.frogSeparationRatio(
                            a.normX, a.normY, a.axisIndex, a.isLarge,
                            b.normX, b.normY, b.axisIndex, b.isLarge,
                            aspectRatio = aspect,
                        )
                        assertTrue(
                            "10 frogs on $side (ar=$aspect) must not overlap (pair ${a.uid}-${b.uid}, ratio=$ratio)",
                            ratio >= 0.95f,
                        )
                    }
                }

                // Step simulation and ensure all 10 frogs stay on the active bank without entering water
                repeat(35) {
                    state = StreamMeadowEngine.stepWithEvents(
                        state = state,
                        dt = 0.05f,
                        nextUid = { ++uid },
                        parentMode = ParentDifficultyMode.SUPER,
                        treeLevel = 14,
                        random = rng,
                        aspectRatio = aspect,
                    ).nextState
                }
                state.frogs.filter { it.mode == StreamFrogMode.IDLE_GRASS }.forEach { frog ->
                    assertFalse(
                        "After hopping on $side, frog must stay on bank (x=${frog.normX}, y=${frog.normY})",
                        StreamMeadowGeometry.isInWater(frog.normX, frog.normY, bankSide = side),
                    )
                }
            }
        }
    }

    @Test
    fun depthScaling_growsClearlyFromFarHorizonToNearForegroundWithoutHighDpiFlatClamp() {
        var prev = 0f
        for (axis in 0 until StreamMeadowGeometry.AXIS_COUNT) {
            val scale = StreamMeadowGeometry.axisDepthScale(axis)
            assertTrue("Depth scale must strictly increase at axis $axis ($scale > $prev)", scale > prev)
            prev = scale
        }
        val farScale = StreamMeadowGeometry.axisDepthScale(0)
        val nearScale = StreamMeadowGeometry.axisDepthScale(StreamMeadowGeometry.AXIS_COUNT - 1)
        assertTrue("Clear near/far perspective ratio >= 2.8x (actual=${nearScale / farScale})", nearScale / farScale >= 2.8f)

        // Verify dp-aware pixel sizing keeps clear near/far distinction on high-DPI phones (3.0x density)
        val density = 3.0f
        val viewH = 1080f
        val farPx = StreamBankProfileCatalog.computeFrogVisualSizePx(true, farScale, viewH, density)
        val midPx = StreamBankProfileCatalog.computeFrogVisualSizePx(true, StreamMeadowGeometry.axisDepthScale(6), viewH, density)
        val nearPx = StreamBankProfileCatalog.computeFrogVisualSizePx(true, nearScale, viewH, density)
        assertTrue("Near frog ($nearPx) must be visibly larger than mid frog ($midPx)", nearPx > midPx * 1.25f)
        assertTrue("Mid frog ($midPx) must be visibly larger than far frog ($farPx)", midPx > farPx * 1.35f)
        assertTrue("Near/far rendered ratio >= 2.5x (${nearPx / farPx})", nearPx / farPx >= 2.5f)

        // Non-finite and negative inputs safely handled via safeCoerceIn
        val safeNan = StreamBankProfileCatalog.computeFrogVisualSizePx(false, Float.NaN, -100f, Float.POSITIVE_INFINITY)
        assertTrue("Non-finite visual size must stay finite & positive ($safeNan)", safeNan.isFinite() && safeNan > 0f)
    }

    @Test
    fun randomLilyPadPlacer_producesDistinctNonOverlappingValidLayoutsAcrossSeedsAndBothBanks() {
        for (side in StreamBankSide.entries) {
            val layouts = (1..8).map { seed ->
                StreamMeadowGeometry.generateRandomLilyPads(
                    bankSide = side,
                    aspectRatio = 20f / 9f,
                    random = Random(seed * 97),
                )
            }
            layouts.forEachIndexed { idx, pads ->
                assertEquals(10, pads.size)
                assertFalse(
                    "Bank $side seed #${idx + 1} must have zero abnormal overlap",
                    StreamLilyPadPlacer.hasAbnormalOverlap(pads, aspectRatio = 20f / 9f, minEuclideanDist = 0.075f),
                )
                for (i in pads.indices) {
                    val p = pads[i]
                    val x = p.centerNormX()
                    assertTrue("Pad ${p.id} must sit in water on $side", StreamMeadowGeometry.isInWater(x, p.normY, bankSide = side))
                    for (j in i + 1 until pads.size) {
                        val q = pads[j]
                        assertTrue(
                            "Pads ${p.id}-${q.id} too close on $side",
                            hypot(x - q.centerNormX(), p.normY - q.normY) >= 0.075f,
                        )
                    }
                }
            }
            val diff = layouts.first().zip(layouts.last()).sumOf { (a, b) ->
                abs(a.centerNormX() - b.centerNormX()).toDouble() + abs(a.normY - b.normY).toDouble()
            }
            assertTrue("Layouts on $side must randomize across seeds (diff=$diff)", diff > 0.25)
        }
    }

    @Test
    fun buildSingleBankMaskGrid_extractsLeftAndRightBankAndWideWaterAccurately() {
        val grassArgb = (0xFF shl 24) or (170 shl 16) or (200 shl 8) or 110
        val transparentArgb = 0x00000000

        val leftGrid = StreamBankGeometry.buildSingleBankMaskGrid(
            srcWidth = 160,
            srcHeight = 80,
            bankSide = StreamBankSide.LEFT,
            sampleBankArgb = { px, _ -> if (px < 44) grassArgb else transparentArgb }, // ~27.5% ground width
        )
        val leftWater = StreamBankGeometry.waterBoundsAtV(leftGrid, 0.5f)
        assertTrue("Left single-bank water starts near 0.275..0.30 and reaches 1.0", leftWater != null && leftWater.first in 0.25f..0.32f && leftWater.second >= 0.98f)

        val rightGrid = StreamBankGeometry.buildSingleBankMaskGrid(
            srcWidth = 160,
            srcHeight = 80,
            bankSide = StreamBankSide.RIGHT,
            sampleBankArgb = { px, _ -> if (px >= 112) grassArgb else transparentArgb }, // ~30% ground width
        )
        val rightWater = StreamBankGeometry.waterBoundsAtV(rightGrid, 0.5f)
        assertTrue("Right single-bank water starts at 0.0 and ends near 0.68..0.72", rightWater != null && rightWater.first <= 0.02f && rightWater.second in 0.66f..0.74f)
    }

    @Test
    fun pedestalTurtleAndArrowBankSwitch_enforcesRightDefaultLv10LockAndIndependentPerBankGames() {
        // 1. Default entry is RIGHT bank (adjacent to Cây Tri Thức); two banks have distinct pedestals
        assertEquals(StreamBankSide.RIGHT, StreamBankProfileCatalog.DEFAULT_ENTRY_BANK_SIDE)
        assertEquals(10, StreamBankProfileCatalog.LEFT_BANK_UNLOCK_LEVEL)
        assertNotEquals(StreamBankSide.LEFT.pedestalStyleId, StreamBankSide.RIGHT.pedestalStyleId)
        assertTrue(StreamBankSide.LEFT.pedestalPerchNormX < 0.35f)
        assertTrue(StreamBankSide.RIGHT.pedestalPerchNormX > 0.60f)

        val rng = Random(202609)
        var uid = 910_000L

        // 2. Below Lv 10: entry defaults to RIGHT bank and switching to LEFT bank is LOCKED with clear feedback
        val lv9State = StreamMeadowEngine.buildRound(
            parentMode = ParentDifficultyMode.DEFAULT,
            treeLevel = 9,
            roundNumber = 1,
            startUid = 900_000L,
            random = rng,
        )
        assertEquals(StreamBankSide.RIGHT, lv9State.activeBankSide)
        assertFalse("Left bank must be locked at Lv 9", lv9State.isLeftBankUnlocked)
        val blockedAttempt = StreamMeadowEngine.requestBankSwitch(lv9State, treeLevel = 9) { ++uid }
        assertFalse("Switching to LEFT bank below Lv 10 must be blocked", blockedAttempt.started)
        assertTrue("Locked bank switch must return Vietnamese Lv 10 unlock message", blockedAttempt.lockedSpeechVi?.contains("10") == true)
        assertEquals(StreamTurtlePhase.PERCHED_ON_PEDESTAL, blockedAttempt.nextState.bankTurtle.phase)

        // Requesting LEFT bank directly below Lv 10 also resolves safely to RIGHT bank
        val forcedBelowLv10 = StreamMeadowEngine.buildRound(
            parentMode = ParentDifficultyMode.DEFAULT,
            treeLevel = 8,
            roundNumber = 1,
            bankSide = StreamBankSide.LEFT,
            random = rng,
        )
        assertEquals(StreamBankSide.RIGHT, forcedBelowLv10.activeBankSide)

        // 3. At Lv 10+: default entry is STILL RIGHT bank, and LEFT bank is UNLOCKED
        var state = StreamMeadowEngine.buildRound(
            parentMode = ParentDifficultyMode.DEFAULT,
            treeLevel = 10,
            roundNumber = 1,
            startUid = 905_000L,
            random = rng,
        )
        assertEquals(StreamBankSide.RIGHT, state.activeBankSide)
        assertTrue("Left bank must unlock at Lv 10", state.isLeftBankUnlocked)
        assertEquals(StreamLessonKind.COUNT_ORDER, state.lessonKind)
        assertEquals(StreamBankSide.RIGHT.pedestalPerchNormX, state.bankTurtle.normX, 0.001f)

        // Play part of Right Bank's COUNT_ORDER game (tap frog #1 and frog #2 -> nextExpectedNumber becomes 3)
        val frog1 = state.frogs.first { it.assignedNumber == 1 }
        state = StreamMeadowEngine.onTapFrog(state, frog1.uid, { ++uid }, rng)!!.nextState
        val frog2 = state.frogs.first { it.assignedNumber == 2 }
        state = StreamMeadowEngine.onTapFrog(state, frog2.uid, { ++uid }, rng)!!.nextState
        assertEquals(3, state.nextExpectedNumber)
        val rightBankFrogUids = state.frogs.map { it.uid }.toSet()

        // 4. Switch RIGHT -> LEFT via arrow/turtle at Lv 10+:
        //    View switches IMMEDIATELY to LEFT bank, and turtle slowly swims in from the right screen edge!
        assertTrue(
            "Turtle swim-in duration must be calm & slow (>= 4.5s, actual=${StreamAquaticEcosystemEngine.SWIM_IN_DURATION_SEC})",
            StreamAquaticEcosystemEngine.SWIM_IN_DURATION_SEC >= 4.5f,
        )
        val switchReq = StreamMeadowEngine.requestBankSwitch(state, treeLevel = 10, random = rng) { ++uid }
        assertTrue("Bank switch must start at Lv 10+", switchReq.started)
        assertEquals("View must switch IMMEDIATELY to LEFT bank upon pressing arrow", StreamBankSide.LEFT, switchReq.nextState.activeBankSide)
        assertEquals("Turtle must begin SWIMMING_IN after view switch", StreamTurtlePhase.SWIMMING_IN, switchReq.nextState.bankTurtle.phase)
        assertTrue(
            "Turtle must enter LEFT view from outside the right screen edge (startX > 1.0, actual=${switchReq.nextState.bankTurtle.startX})",
            switchReq.nextState.bankTurtle.startX > 1.0f,
        )
        assertEquals(StreamBankSide.LEFT, switchReq.nextState.bankTurtle.targetBankSide)

        // Duplicate tap mid-crossing is ignored safely
        assertFalse(StreamMeadowEngine.requestBankSwitch(switchReq.nextState, treeLevel = 10, random = rng) { ++uid }.started)

        state = switchReq.nextState
        // 5. Left Bank IMMEDIATELY runs its own COMPLETELY INDEPENDENT floating-log 5-frog game (not Right Bank's half-played game!)
        assertEquals(StreamLessonKind.LEFT_BANK_LOG_FROGS, state.lessonKind)
        assertEquals("Left bank starts with 5 frogs seated on the floating log", 5, state.frogs.size)
        assertTrue("All 5 Left-bank frogs sit on log slots 0..4", state.frogs.map { it.logSlotIndex }.toSet() == setOf(0, 1, 2, 3, 4))
        assertEquals("Left bank starts fresh at round 1", 1, state.roundNumber)
        assertEquals("Left bank must NOT inherit Right bank's nextExpectedNumber=3", 1, state.nextExpectedNumber)
        assertTrue(
            "Left bank frogs must be a fresh independent set (no frog UID overlap with Right bank)",
            state.frogs.map { it.uid }.toSet().intersect(rightBankFrogUids).isEmpty(),
        )
        assertEquals(10, state.lilyPads.size)
        assertFalse(
            "Left bank randomized lily pads must have zero abnormal overlap",
            StreamLilyPadPlacer.hasAbnormalOverlap(state.lilyPads, minEuclideanDist = 0.075f),
        )

        // After 1.5s, turtle must STILL be calmly swimming in (not rushed!)
        repeat(35) {
            state = StreamMeadowEngine.stepWithEvents(
                state = state,
                dt = 0.04f,
                nextUid = { ++uid },
                treeLevel = 10,
                random = rng,
            ).nextState
        }
        assertEquals("Turtle must still be swimming calmly at 1.4s", StreamTurtlePhase.SWIMMING_IN, state.bankTurtle.phase)

        // Finish the calm ~5.4s swim-in onto the LEFT bank stone pedestal
        repeat(120) {
            state = StreamMeadowEngine.stepWithEvents(
                state = state,
                dt = 0.04f,
                nextUid = { ++uid },
                treeLevel = 10,
                random = rng,
            ).nextState
        }

        assertEquals(StreamBankSide.LEFT, state.activeBankSide)
        assertEquals(StreamTurtlePhase.PERCHED_ON_PEDESTAL, state.bankTurtle.phase)
        assertEquals(StreamBankSide.LEFT.pedestalPerchNormX, state.bankTurtle.normX, 0.001f)
        assertEquals(StreamBankSide.LEFT.pedestalPerchNormY, state.bankTurtle.normY, 0.001f)

        // 6. Switching back LEFT -> RIGHT immediately swaps view to RIGHT bank, restores saved game,
        //    and spawns turtle outside left screen edge (startX < 0) to swim slowly in!
        val backReq = StreamMeadowEngine.requestBankSwitch(state, treeLevel = 10, random = rng) { ++uid }
        assertTrue(backReq.started)
        state = backReq.nextState
        assertEquals("View must switch IMMEDIATELY back to RIGHT bank", StreamBankSide.RIGHT, state.activeBankSide)
        assertEquals(StreamTurtlePhase.SWIMMING_IN, state.bankTurtle.phase)
        assertTrue(
            "Turtle must enter RIGHT view from outside the left screen edge (startX < 0, actual=${state.bankTurtle.startX})",
            state.bankTurtle.startX < 0f,
        )
        assertEquals(StreamLessonKind.COUNT_ORDER, state.lessonKind)
        assertEquals("Right bank restores its own isolated progress (nextExpectedNumber=3)", 3, state.nextExpectedNumber)
        assertEquals("Right bank restores its own frog set", rightBankFrogUids, state.frogs.map { it.uid }.toSet())

        repeat(155) {
            state = StreamMeadowEngine.stepWithEvents(
                state = state,
                dt = 0.04f,
                nextUid = { ++uid },
                treeLevel = 10,
                random = rng,
            ).nextState
        }
        assertEquals(StreamTurtlePhase.PERCHED_ON_PEDESTAL, state.bankTurtle.phase)
        assertEquals(StreamBankSide.RIGHT.pedestalPerchNormX, state.bankTurtle.normX, 0.001f)
    }

    @Test
    fun level10EvolutionKeystone_requiresTypingRuaUsingExistingMechanism() {
        val spec = EvolutionKeystoneConfig.specForTransition(fromLevel = 9)
        assertTrue("Lv 9 -> Lv 10 evolution milestone must exist", spec != null)
        assertEquals(10, spec!!.toLevel)
        assertEquals("turtle", spec.creatureId)
        assertEquals("Rùa", spec.displayName)
        assertEquals(listOf("R", "Ù", "A"), spec.letters)
        assertEquals("baby_turtle", spec.notebookCreatureId)

        assertTrue("Typing \"rùa \" (with trailing space) must match Lv 9 -> 10 gate", EvolutionKeystoneConfig.matchesTypedWord(9, "rùa "))
        assertTrue("Typing \"Rùa\" must match Lv 9 -> 10 gate", EvolutionKeystoneConfig.matchesTypedWord(9, "Rùa"))
        assertFalse("Old word \"Hươu\" must no longer satisfy Lv 9 -> 10 gate", EvolutionKeystoneConfig.matchesTypedWord(9, "Hươu"))
        assertFalse("Blank input must not satisfy gate", EvolutionKeystoneConfig.matchesTypedWord(9, "   "))
    }

    @Test
    fun expandedOpenWater_hostsDiverseAquaticWildlifeInsideWaterWithSafeCoerceInGuards() {
        val rng = Random(202612)
        var uid = 950_000L
        var state = StreamMeadowEngine.buildRound(
            parentMode = ParentDifficultyMode.DEFAULT,
            treeLevel = 10,
            roundNumber = 1,
            startUid = 940_000L,
            random = rng,
            bankSide = StreamBankSide.LEFT,
        )

        assertTrue(
            "Open water must host >= 6 aquatic creatures (actual=${state.aquaticWildlife.size})",
            state.aquaticWildlife.size >= StreamAquaticEcosystemEngine.MIN_AQUATIC_WILDLIFE_COUNT,
        )
        val speciesSet = state.aquaticWildlife.map { it.species }.toSet()
        assertTrue(
            "Aquatic wildlife must include fish, crocodile, hippo, and beaver",
            speciesSet.containsAll(
                setOf(
                    StreamAquaticSpecies.KOI_FISH,
                    StreamAquaticSpecies.BLUE_FISH,
                    StreamAquaticSpecies.CROCODILE,
                    StreamAquaticSpecies.HIPPO,
                    StreamAquaticSpecies.BEAVER,
                ),
            ),
        )

        // Step simulation and verify every aquatic creature stays inside wide open water
        repeat(45) {
            state = StreamMeadowEngine.stepWithEvents(
                state = state,
                dt = 0.05f,
                nextUid = { ++uid },
                random = rng,
            ).nextState
            state.aquaticWildlife.forEach { c ->
                assertTrue("Aquatic ${c.species} X finite", c.normX.isFinite())
                assertTrue("Aquatic ${c.species} Y finite", c.normY.isFinite())
                assertTrue(
                    "Aquatic ${c.species} at (${c.normX}, ${c.normY}) must stay inside open water",
                    StreamMeadowGeometry.isInWater(c.normX, c.normY, bankSide = state.activeBankSide),
                )
            }
        }

        // Tapping an aquatic creature gives playful splash + Vietnamese narration
        val firstCreature = state.aquaticWildlife.first()
        val tapResult = StreamMeadowEngine.onTapAquaticCreature(state, firstCreature.uid) { ++uid }
        assertTrue("Tap on aquatic creature must return result", tapResult != null)
        assertTrue("Tapped creature enters happy boost", tapResult!!.nextState.aquaticWildlife.first { it.uid == firstCreature.uid }.happyTimerSec > 0f)
        assertTrue("Narration must name the creature", tapResult.speechVi.contains(firstCreature.species.displayNameVi))

        // Non-finite dt guards via safeCoerceIn never throw
        val nanStep = StreamAquaticEcosystemEngine.stepTurtle(state.bankTurtle, Float.NaN)
        assertTrue(nanStep.nextTurtle.normX.isFinite() && nanStep.nextTurtle.normY.isFinite())
        val negWildlife = StreamAquaticEcosystemEngine.stepAquaticWildlife(
            creatures = state.aquaticWildlife,
            waterBoundsAtY = { y -> StreamMeadowGeometry.riverBoundsAt(y, StreamBankSide.LEFT) },
            dtSec = Float.NEGATIVE_INFINITY,
        )
        assertEquals(state.aquaticWildlife.size, negWildlife.size)
    }

    @Test
    fun sharpCoveBends_rejectWaterCrossingHopsAndKeepGrassFrogsStrictlyOutOfWater() {
        // 1. Jumping directly between upper headland and lower headland across the indented LEFT cove must be rejected
        val leftCoveHopAllowed = StreamBankGeometry.isGrassHopPathSafe(
            startX = 0.24f,
            startY = 0.34f,
            targetX = 0.26f,
            targetY = 0.65f,
            samples = 8,
        ) { px, py ->
            val axis = StreamMeadowGeometry.nearestAxisForY(py)
            StreamMeadowGeometry.isOnSafeGrassBank(px, py, onLeftBank = true, axisIndex = axis, isLarge = false, bankSide = StreamBankSide.LEFT) &&
                !StreamMeadowGeometry.isInWater(px, py, insetMargin = 0f, bankSide = StreamBankSide.LEFT)
        }
        assertFalse("Grass hop cutting across sharp LEFT cove water must be rejected", leftCoveHopAllowed)

        // 2. Jumping directly across the indented RIGHT cove must also be rejected
        val rightCoveHopAllowed = StreamBankGeometry.isGrassHopPathSafe(
            startX = 0.74f,
            startY = 0.36f,
            targetX = 0.72f,
            targetY = 0.60f,
            samples = 8,
        ) { px, py ->
            val axis = StreamMeadowGeometry.nearestAxisForY(py)
            StreamMeadowGeometry.isOnSafeGrassBank(px, py, onLeftBank = false, axisIndex = axis, isLarge = false, bankSide = StreamBankSide.RIGHT) &&
                !StreamMeadowGeometry.isInWater(px, py, insetMargin = 0f, bankSide = StreamBankSide.RIGHT)
        }
        assertFalse("Grass hop cutting across sharp RIGHT cove water must be rejected", rightCoveHopAllowed)

        // 3. Single-bank mask excludes pale-cyan water rim & vertical brown dirt cliff at a sharp cove
        val grassArgb = (0xFF shl 24) or (165 shl 16) or (202 shl 8) or 108
        val dirtCliffArgb = (0xFF shl 24) or (188 shl 16) or (146 shl 8) or 100
        val cyanRimArgb = (0xFF shl 24) or (200 shl 16) or (235 shl 8) or 240
        val transparentArgb = 0x00000000
        val coveMask = StreamBankGeometry.buildSingleBankMaskGrid(
            srcWidth = 160,
            srcHeight = 80,
            bankSide = StreamBankSide.LEFT,
            sampleBankArgb = { px, py ->
                val shore = if (py in 24..42) 18 else 48 // deep sharp cove in the middle rows
                when {
                    px < shore -> grassArgb
                    px < shore + 4 -> dirtCliffArgb
                    px < shore + 7 -> cyanRimArgb
                    else -> transparentArgb
                }
            },
        )
        val coveWater = StreamBankGeometry.waterBoundsAtV(coveMask, 0.41f)
        assertTrue(
            "Sharp cove water boundary must start right at walkable grass edge (~0.12), not past dirt cliff/rim (actual=$coveWater)",
            coveWater != null && coveWater.first <= 0.14f,
        )

        // 4. Stepping 10 grass frogs on BOTH banks never produces a grass hop crossing over water
        val rng = Random(202699)
        var uid = 970_000L
        for (side in StreamBankSide.entries) {
            var state = StreamMeadowEngine.buildRound(
                parentMode = ParentDifficultyMode.SUPER,
                treeLevel = 12,
                roundNumber = 3,
                startUid = uid,
                random = rng,
                bankSide = side,
            )
            uid += 20L
            repeat(90) {
                state = StreamMeadowEngine.stepWithEvents(
                    state = state,
                    dt = 0.05f,
                    nextUid = { ++uid },
                    random = rng,
                ).nextState
                state.frogs.filter { it.mode == StreamFrogMode.HOPPING_GRASS }.forEach { frog ->
                    val pathClean = StreamBankGeometry.isGrassHopPathSafe(
                        startX = frog.startX,
                        startY = frog.startY,
                        targetX = frog.targetX,
                        targetY = frog.targetY,
                        samples = 8,
                    ) { px, py ->
                        !StreamMeadowGeometry.isInWater(px, py, insetMargin = 0f, bankSide = side)
                    }
                    assertTrue(
                        "Grass frog on $side must never hop over water (${frog.startX},${frog.startY})->(${frog.targetX},${frog.targetY})",
                        pathClean,
                    )
                }
            }
        }
    }

    @Test
    fun frogPlungingIntoWater_hopsShortDistanceToNearestWaterBesideBankThenSwims() {
        val aspect = 16f / 9f
        // Test BOTH banks: inland frog hops to shoreline edge first, then takes ONE short plunge hop
        // into the nearest water spot beside the bank (never leaping far across the river), then swims to lily pad!
        val cases = listOf(
            Triple(StreamBankSide.RIGHT, 0.84f to 0.65f, 0.18f to 0.65f),
            Triple(StreamBankSide.LEFT, 0.18f to 0.72f, 0.86f to 0.72f),
        )

        var uid = 980_000L
        val rng = Random(77)

        for ((side, startPos, padPos) in cases) {
            val farPad = StreamLilyPad(
                id = 7,
                normY = padPos.second,
                relRiverOffset = 0.35f,
                baseRadiusPx = 24f,
                hasLotusFlower = false,
                fixedNormX = padPos.first,
            )
            val startAxis = StreamMeadowGeometry.nearestAxisForY(startPos.second)
            val bankFrog = StreamFrog(
                uid = 101L,
                isLarge = false,
                axisIndex = startAxis,
                targetAxisIndex = startAxis,
                normX = startPos.first,
                normY = startPos.second,
                startX = startPos.first,
                startY = startPos.second,
                targetX = startPos.first,
                targetY = startPos.second,
                mode = StreamFrogMode.IDLE_GRASS,
                facingRight = side.isLeftBank,
                assignedNumber = 1,
            )
            var state = StreamMeadowState(
                frogs = listOf(bankFrog),
                lessonKind = StreamLessonKind.COUNT_ORDER,
                nextExpectedNumber = 1,
                totalNumbersInRound = 1,
                activeBankSide = side,
                lilyPads = listOf(farPad),
            )

            val tapRes = StreamMeadowEngine.onTapFrog(state, bankFrog.uid, { ++uid }, rng, aspectRatio = aspect)!!
            assertTrue(tapRes.matched)
            state = tapRes.nextState

            var sawPlungeIntoNearestWater = false
            var sawSwimming = false
            var sawFinalWaterToLilyJump = false
            var landedOnLilyPad = false

            repeat(220) {
                val f = state.frogs.first()
                if (f.mode == StreamFrogMode.HOPPING_TO_LILY) {
                    val hopDistH = hypot((f.targetX - f.startX) * aspect, f.targetY - f.startY)
                    assertTrue(
                        "On $side, frog hop must stay short & realistic (hopDistH=$hopDistH <= 0.25H)",
                        hopDistH <= 0.25f,
                    )
                    if (!f.launchedFromWater && !f.isFinalLilyHopLeg && f.targetIsWater) {
                        sawPlungeIntoNearestWater = true
                        assertEquals(FrogWaterClipMode.SUBMERGING_INTO_WATER, f.waterClipMode)
                        val (waterL, waterR) = StreamMeadowGeometry.riverBoundsAt(f.targetY, side)
                        val shoreX = if (side.isLeftBank) waterL else waterR
                        val distFromShore = abs(f.targetX - shoreX)
                        assertTrue(
                            "On $side, frog plunge must enter water right next to the bank (distFromShore=$distFromShore <= 0.085)",
                            distFromShore <= 0.085f,
                        )
                    }
                    if (f.launchedFromWater) {
                        assertTrue(
                            "Frog jumping from water must only leap directly onto lily pad",
                            f.isFinalLilyHopLeg,
                        )
                        assertEquals(FrogWaterClipMode.EMERGING_FROM_WATER, f.waterClipMode)
                        sawFinalWaterToLilyJump = true
                    }
                }
                if (f.mode == StreamFrogMode.SWIMMING) {
                    sawSwimming = true
                    assertEquals(FrogWaterClipMode.SUBMERGED_SWIMMING, f.waterClipMode)
                }
                if (f.mode == StreamFrogMode.ON_LILY_PAD) {
                    landedOnLilyPad = true
                    assertEquals(farPad.centerNormX(), f.normX, 0.01f)
                    assertEquals(farPad.normY, f.normY, 0.01f)
                    return@repeat
                }

                state = StreamMeadowEngine.stepWithEvents(
                    state = state,
                    dt = 0.04f,
                    nextUid = { ++uid },
                    random = rng,
                    aspectRatio = aspect,
                ).nextState
            }

            assertTrue("On $side, frog must plunge into nearest water beside bank", sawPlungeIntoNearestWater)
            assertTrue("On $side, frog must transition to SWIMMING across the stream", sawSwimming)
            assertTrue("On $side, swimming frog must perform one short leap onto the lily pad", sawFinalWaterToLilyJump)
            assertTrue("On $side, frog must arrive safely on ON_LILY_PAD", landedOnLilyPad)
        }
    }

    @Test
    fun leftBankFloatingLog_floatsInWaterWithVariedFrogFacingAndShortPlungeIntoSwim() {
        // 1. Out-of-range slot indices & buoyancy helpers safely clamped via safeCoerceIn
        val clampedLow = StreamLeftBankLogGame.slotNormX(-5)
        val clampedHigh = StreamLeftBankLogGame.slotNormX(99)
        assertTrue(clampedLow in StreamLeftBankLogGame.LOG_LEFT_X..StreamLeftBankLogGame.LOG_RIGHT_X)
        assertTrue(clampedHigh in StreamLeftBankLogGame.LOG_LEFT_X..StreamLeftBankLogGame.LOG_RIGHT_X)
        assertTrue(clampedHigh > clampedLow)
        assertEquals(0f, StreamLeftBankLogGame.floatingBobOffsetNormY(Float.NaN), 0.0001f)
        assertEquals(0f, StreamLeftBankLogGame.floatingTiltDeg(Float.POSITIVE_INFINITY), 0.0001f)

        // Entire floating wooden log MUST sit inside Left-bank open water (not on the grass bank!)
        val logSampleXs = listOf(
            StreamLeftBankLogGame.LOG_LEFT_X,
            (StreamLeftBankLogGame.LOG_LEFT_X + StreamLeftBankLogGame.LOG_RIGHT_X) * 0.5f,
            StreamLeftBankLogGame.LOG_RIGHT_X,
        )
        logSampleXs.forEach { lx ->
            assertTrue(
                "Floating log point ($lx, ${StreamLeftBankLogGame.LOG_CENTER_Y}) must float inside Left-bank open water",
                StreamMeadowGeometry.isInWater(lx, StreamLeftBankLogGame.LOG_CENTER_Y, bankSide = StreamBankSide.LEFT),
            )
        }

        val rng = Random(202655)
        var uid = 990_000L
        var state = StreamMeadowEngine.buildRound(
            parentMode = ParentDifficultyMode.DEFAULT,
            treeLevel = 12,
            roundNumber = 1,
            startUid = 985_000L,
            random = rng,
            bankSide = StreamBankSide.LEFT,
            forcedLessonKind = StreamLessonKind.LEFT_BANK_LOG_FROGS,
        )
        assertEquals(StreamBankSide.LEFT, state.activeBankSide)
        assertEquals(StreamLessonKind.LEFT_BANK_LOG_FROGS, state.lessonKind)
        assertEquals(5, state.frogs.size)
        assertEquals(5, state.spatialTargetCount)

        // The 5 frogs on the floating log must NOT all face the same direction!
        val facingSet = state.frogs.map { it.facingRight }.toSet()
        assertEquals("Seated log frogs must face mixed directions (both left and right)", setOf(true, false), facingSet)

        // All 5 frogs sit neatly along the floating log and stay seated across idle ticks until tapped
        state.frogs.forEachIndexed { idx, f ->
            assertEquals(idx, f.logSlotIndex)
            assertEquals(StreamFrogMode.IDLE_GRASS, f.mode)
            assertTrue(f.normX in StreamLeftBankLogGame.LOG_LEFT_X..StreamLeftBankLogGame.LOG_RIGHT_X)
            assertEquals(StreamLeftBankLogGame.FROG_PERCH_NORM_Y, f.normY, 0.001f)
        }
        repeat(20) {
            state = StreamMeadowEngine.stepWithEvents(state, dt = 0.05f, nextUid = { ++uid }, random = rng).nextState
        }
        assertTrue("Untapped log frogs must remain seated on the floating log", state.frogs.all { it.mode == StreamFrogMode.IDLE_GRASS && it.logSlotIndex != null })

        // 2. Tap specifically frog #3 (slot 2) -> ONLY frog #3 makes a short plunge hop into nearby water & switches to SWIMMING!
        val middleFrog = state.frogs[2]
        val resolvedUid = SmartAnswerMagnet.resolveStreamFrogTouch(
            touchXPx = middleFrog.normX * 1920f,
            touchYPx = middleFrog.normY * 1080f,
            screenWidthPx = 1920f,
            screenHeightPx = 1080f,
            stream = state,
            directFrogUid = middleFrog.uid,
            magnetRadiusPx = 120f,
        )
        assertEquals("SmartAnswerMagnet must preserve exact tapped log frog", middleFrog.uid, resolvedUid)

        val tapMid = StreamMeadowEngine.onTapFrog(state, middleFrog.uid, { ++uid }, rng)!!
        assertTrue(tapMid.matched)
        assertFalse(tapMid.roundCompleted)
        state = tapMid.nextState

        val jumpingMid = state.frogs.first { it.uid == middleFrog.uid }
        assertEquals(StreamFrogMode.JUMPING_INTO_WATER, jumpingMid.mode)
        assertEquals(FrogWaterClipMode.SUBMERGING_INTO_WATER, jumpingMid.waterClipMode)
        val plungeDistH = hypot((jumpingMid.targetX - jumpingMid.startX) * (16f / 9f), jumpingMid.targetY - jumpingMid.startY)
        assertTrue("Log frog plunge into adjacent water must stay short (distH=$plungeDistH <= 0.22H)", plungeDistH <= 0.22f)
        val otherFour = state.frogs.filter { it.uid != middleFrog.uid }
        assertTrue("Other 4 frogs must remain calmly seated on the floating log", otherFour.all { it.mode == StreamFrogMode.IDLE_GRASS && it.logSlotIndex != null })

        // Advance simulation -> frog #3 splashes into open water and immediately enters SWIMMING
        repeat(25) {
            state = StreamMeadowEngine.stepWithEvents(state, dt = 0.04f, nextUid = { ++uid }, random = rng).nextState
        }
        val swimmingMid = state.frogs.first { it.uid == middleFrog.uid }
        assertEquals(StreamFrogMode.SWIMMING, swimmingMid.mode)
        assertEquals(FrogWaterClipMode.SUBMERGED_SWIMMING, swimmingMid.waterClipMode)
        assertTrue(
            "Jumped log frog must be swimming inside Left-bank open water",
            StreamMeadowGeometry.isInWater(swimmingMid.normX, swimmingMid.normY, bankSide = StreamBankSide.LEFT),
        )
        assertTrue("Other 4 frogs still sit on the floating log", state.frogs.filter { it.uid != middleFrog.uid }.all { it.mode == StreamFrogMode.IDLE_GRASS && it.logSlotIndex != null })

        // 3. Tap remaining 4 frogs in arbitrary order -> all plunge shortly into water and complete the round with +15 XP / +10 HP
        val remainingOrder = listOf(state.frogs[4].uid, state.frogs[0].uid, state.frogs[1].uid, state.frogs[3].uid)
        var lastTap: com.example.model.scenes.StreamTapFrogResult? = null
        for (targetUid in remainingOrder) {
            val res = StreamMeadowEngine.onTapFrog(state, targetUid, { ++uid }, rng)!!
            assertTrue(res.matched)
            assertEquals(StreamFrogMode.JUMPING_INTO_WATER, res.nextState.frogs.first { it.uid == targetUid }.mode)
            state = res.nextState
            lastTap = res
        }
        assertTrue("All 5 log frogs tapped must complete the round", lastTap!!.roundCompleted)
        assertEquals(StreamMeadowEngine.ROUND_COMPLETION_XP, lastTap.completionXp)
        assertEquals(StreamMeadowEngine.ROUND_COMPLETION_TREE_HP, lastTap.treeHpHeal, 0.01f)
    }
}

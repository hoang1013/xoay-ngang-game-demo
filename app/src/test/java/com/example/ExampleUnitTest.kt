package com.example

import com.example.audio.SpeechFuzzyMatcher
import com.example.model.ActiveBug
import com.example.model.ActiveFrog
import com.example.model.BugDepthLayer
import com.example.model.BugFlightEngine
import com.example.model.BugSpawnStyle
import com.example.model.BugSweepKind
import com.example.model.DepthLane
import com.example.model.EnvironmentCycleEngine
import com.example.model.FrogDuelRules
import com.example.model.KnowledgeCatalog
import com.example.model.MeadowLanePlacer
import com.example.model.NumberWavePlanner
import com.example.model.ParentDifficultyMode
import com.example.model.SpeciesId
import com.example.model.TreeGeometryHelper
import com.example.model.TreeStage
import com.example.model.WeatherAutoPhase
import com.example.model.tuning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class ExampleUnitTest {

  @Test
  fun catalogHasFull29VietnameseLettersWithDiacritics() {
    val letters = KnowledgeCatalog.vietnameseAlphabet29
    assertEquals(29, letters.size)

    val uppercaseSet = letters.toSet()
    val requiredDiacritics = listOf("Ă", "Â", "Đ", "Ê", "Ô", "Ơ", "Ư")
    requiredDiacritics.forEach { glyph ->
      assertTrue("Missing diacritic letter $glyph", glyph in uppercaseSet)
    }
  }

  @Test
  fun catalogHasNumbers1To20() {
    val words = KnowledgeCatalog.numberWordsVi
    assertEquals(20, words.size)
    assertEquals((1..20).toSet(), words.keys)
    assertEquals("Một", KnowledgeCatalog.numberWord(1))
    assertEquals("Hai mươi", KnowledgeCatalog.numberWord(20))
  }

  @Test
  fun catalogCoversAll25SpeciesAnd5TreeStages() {
    assertEquals(25, SpeciesId.entries.size)
    assertEquals(5, TreeStage.entries.size)
    assertEquals(TreeStage.SEEDLING, KnowledgeCatalog.treeStageForXp(0))
    assertEquals(TreeStage.SAPLING, KnowledgeCatalog.treeStageForXp(500))
    assertEquals(TreeStage.WOODY_MATURE, KnowledgeCatalog.treeStageForXp(1600))
    assertEquals(TreeStage.ANCIENT, KnowledgeCatalog.treeStageForXp(3500))
    assertEquals(TreeStage.GIANT_GREAT, KnowledgeCatalog.treeStageForXp(5000))
  }

  @Test
  fun speechFuzzyMatcherMatchesToddlerPronunciationAt65Percent() {
    val exact = SpeechFuzzyMatcher.matchKeywords(
      spokenCandidates = listOf("con ếch"),
      keywords = SpeciesId.SMALL_FROG.keywords,
    )
    assertTrue(exact.matched)
    assertEquals(1.0f, exact.score, 0.001f)

    // Toddler says "con ech" without diacritics or slight lisp "con êt"
    val toddlerNoAccent = SpeechFuzzyMatcher.matchKeywords(
      spokenCandidates = listOf("con ech"),
      keywords = SpeciesId.SMALL_FROG.keywords,
    )
    assertTrue("Expected >= 65% match for 'con ech', got ${toddlerNoAccent.score}", toddlerNoAccent.matched)

    val unrelated = SpeechFuzzyMatcher.matchKeywords(
      spokenCandidates = listOf("xe ô tô"),
      keywords = SpeciesId.SMALL_FROG.keywords,
    )
    assertFalse(unrelated.matched)
  }

  @Test
  fun depthLanesAreOrderedBackToFrontWithDepthScaling() {
    val ordered = listOf(DepthLane.FAR_BACK, DepthLane.BACK, DepthLane.TREE_LEVEL, DepthLane.FOREGROUND)
    for (i in 0 until ordered.lastIndex) {
      assertTrue(ordered[i].groundY < ordered[i + 1].groundY)
      assertTrue(ordered[i].depthScale < ordered[i + 1].depthScale)
      assertTrue(ordered[i].zTier < ordered[i + 1].zTier)
    }
  }

  @Test
  fun meadowLanePlacerAvoidsTreeOcclusionInRearLanes() {
    assertTrue(MeadowLanePlacer.isOccludedByTree(0.50f, DepthLane.BACK, TreeStage.WOODY_MATURE))
    assertTrue(MeadowLanePlacer.isOccludedByTree(0.50f, DepthLane.FAR_BACK, TreeStage.SEEDLING))
    assertFalse(MeadowLanePlacer.isOccludedByTree(0.50f, DepthLane.FOREGROUND, TreeStage.GIANT_GREAT))

    val safeXLeft = MeadowLanePlacer.resolveSafeX(
      rawX = 0.47f,
      lane = DepthLane.BACK,
      stage = TreeStage.WOODY_MATURE,
      existingXInSameLane = emptyList(),
    )
    assertFalse(MeadowLanePlacer.isOccludedByTree(safeXLeft, DepthLane.BACK, TreeStage.WOODY_MATURE))

    val safeSeparated = MeadowLanePlacer.resolveSafeX(
      rawX = safeXLeft,
      lane = DepthLane.BACK,
      stage = TreeStage.WOODY_MATURE,
      existingXInSameLane = listOf(safeXLeft),
    )
    assertTrue(abs(safeSeparated - safeXLeft) >= 0.08f)
    assertFalse(MeadowLanePlacer.isOccludedByTree(safeSeparated, DepthLane.BACK, TreeStage.WOODY_MATURE))
  }

  @Test
  fun meadowLanePlacerBalancesCountsAndClampsTiltTo45Degrees() {
    val counts = mapOf(
      DepthLane.FAR_BACK to 3,
      DepthLane.BACK to 3,
      DepthLane.TREE_LEVEL to 2,
      DepthLane.FOREGROUND to 0,
    )
    val chosen = MeadowLanePlacer.pickBalancedLane(
      laneCounts = counts,
      preferredX = 0.50f,
      stage = TreeStage.WOODY_MATURE,
      random = Random(42),
    )
    assertEquals(DepthLane.FOREGROUND, chosen)

    val rng = Random(7)
    repeat(100) {
      val tilt = MeadowLanePlacer.randomTiltZ(rng)
      assertTrue("Tilt $tilt exceeded ±45°", tilt in -45f..45f)
    }
  }

  @Test
  fun dayNightAutoCycleTakes10MinutesToNightAnd4MinutesToDay() {
    val rng = Random(123)
    var cycle = EnvironmentCycleEngine.createInitialState(rng)
    var dayNight = 0f
    var weather = 0f

    // After 70% of 4 minutes (168s), progress should be ~0.70 (evening dark)
    repeat(168) {
      val res = EnvironmentCycleEngine.step(1f, dayNight, weather, cycle, rng)
      dayNight = res.dayNightProgress
      weather = res.weatherProgress
      cycle = res.cycleState
    }
    assertEquals(0.70f, dayNight, 0.01f)
    assertTrue(cycle.dayNightIncreasing)

    // Remaining 72s -> total 4 minutes (240s) reaches 1.0f night and reverses
    repeat(72) {
      val res = EnvironmentCycleEngine.step(1f, dayNight, weather, cycle, rng)
      dayNight = res.dayNightProgress
      weather = res.weatherProgress
      cycle = res.cycleState
    }
    assertEquals(1.0f, dayNight, 0.01f)
    assertFalse(cycle.dayNightIncreasing)

    // 4 minutes (240s) returns cleanly from 1.0f back to 0.0f full day
    repeat(240) {
      val res = EnvironmentCycleEngine.step(1f, dayNight, weather, cycle, rng)
      dayNight = res.dayNightProgress
      weather = res.weatherProgress
      cycle = res.cycleState
    }
    assertEquals(0.0f, dayNight, 0.01f)
    assertTrue(cycle.dayNightIncreasing)
  }

  @Test
  fun weatherBuildsIn20sClearsIn60sAndBalancesDayVsNightRain() {
    val rng = Random(99)
    var cycle = EnvironmentCycleEngine.createInitialState(rng)
    var dayNight = 0f
    var weather = 0f

    // Simulate 120 minutes (7200s) at 1s ticks
    var sawBuildup20s = false
    var sawClear60s = false
    var buildupStartSec = -1
    var clearStartSec = -1
    var prevPhase = cycle.weatherAutoPhase

    for (sec in 1..7200) {
      val res = EnvironmentCycleEngine.step(1f, dayNight, weather, cycle, rng)
      dayNight = res.dayNightProgress
      weather = res.weatherProgress
      cycle = res.cycleState

      if (prevPhase == WeatherAutoPhase.SUNNY && cycle.weatherAutoPhase == WeatherAutoPhase.RAIN_INCREASING) {
        buildupStartSec = sec
      }
      if (prevPhase == WeatherAutoPhase.RAIN_INCREASING && cycle.weatherAutoPhase == WeatherAutoPhase.RAIN_CLEARING) {
        assertEquals(20, sec - buildupStartSec)
        sawBuildup20s = true
        clearStartSec = sec
      }
      if (prevPhase == WeatherAutoPhase.RAIN_CLEARING && cycle.weatherAutoPhase == WeatherAutoPhase.SUNNY) {
        assertEquals(60, sec - clearStartSec)
        sawClear60s = true
      }
      prevPhase = cycle.weatherAutoPhase
    }

    assertTrue(sawBuildup20s)
    assertTrue(sawClear60s)
    assertTrue("Expected both day and night rain", cycle.dayRainCount >= 3 && cycle.nightRainCount >= 3)
    assertTrue(
      "Expected balanced day (${cycle.dayRainCount}) vs night (${cycle.nightRainCount}) rain",
      abs(cycle.dayRainCount - cycle.nightRainCount) <= 1,
    )
  }

  @Test
  fun treeCritterAnchorsAndPerchZonesStayAttachedToActualTree() {
    TreeStage.entries.forEach { stage ->
      val (owlX, owlY) = TreeGeometryHelper.owlAnchor(stage)
      assertTrue(owlX in 0.40f..0.60f)
      assertTrue(owlY in (TreeGeometryHelper.crownYNorm(stage) - 0.12f)..TreeGeometryHelper.TREE_GROUND_Y)

      val minCatY = TreeGeometryHelper.caterpillarMinY(stage)
      val maxCatY = TreeGeometryHelper.caterpillarMaxY(stage)
      assertTrue(minCatY > TreeGeometryHelper.crownYNorm(stage))
      assertTrue(maxCatY < TreeGeometryHelper.TREE_GROUND_Y)

      if (stage.level >= TreeStage.SAPLING.level) {
        val (chamX, chamY) = TreeGeometryHelper.chameleonAnchor(stage)
        assertTrue(TreeGeometryHelper.isInsideCanopyForPerch(chamX, chamY, stage))
      }

      if (stage.level >= TreeStage.WOODY_MATURE.level) {
        val (woodX, woodY) = TreeGeometryHelper.woodpeckerAnchor(stage)
        assertTrue(woodX in 0.32f..0.49f)
        assertTrue(woodY in TreeGeometryHelper.crownYNorm(stage)..TreeGeometryHelper.TREE_GROUND_Y)
        assertTrue(TreeGeometryHelper.isInsideCanopyForPerch(0.50f, TreeGeometryHelper.canopyCenterYNorm(stage), stage))
        assertFalse(TreeGeometryHelper.isInsideCanopyForPerch(0.20f, 0.30f, stage))
      }
    }
  }

  @Test
  fun frogDuelRestrictsSwattingToTargetedBugCapsAt10AndAwards10BugNumberBag() {
    val calmFrogs = listOf(ActiveFrog(uid = 1L, isLarge = false, normX = 0.2f, normY = 0.8f, isAngry = false))
    val angryFrogs = listOf(ActiveFrog(uid = 1L, isLarge = true, normX = 0.8f, normY = 0.8f, isAngry = true, angryRemainingSec = 20f))

    val untargetedBug = ActiveBug(uid = 10L, species = SpeciesId.LADYBUG, normX = 0.3f, normY = 0.4f, vx = 0f, vy = 0f, lockedByFrogUid = null)
    val targetedBug = ActiveBug(uid = 11L, species = SpeciesId.LADYBUG, normX = 0.6f, normY = 0.4f, vx = 0f, vy = 0f, lockedByFrogUid = 1L)

    // Calm frogs: any bug can be swatted
    assertFalse(FrogDuelRules.isDuelActive(calmFrogs))
    assertTrue(FrogDuelRules.canSwatBug(untargetedBug, calmFrogs))
    assertTrue(FrogDuelRules.canSwatBug(targetedBug, calmFrogs))

    // Angry duel mode: ONLY frog-targeted bug can be swatted!
    assertTrue(FrogDuelRules.isDuelActive(angryFrogs))
    assertFalse(FrogDuelRules.canSwatBug(untargetedBug, angryFrogs))
    assertTrue(FrogDuelRules.canSwatBug(targetedBug, angryFrogs))

    // Win check & 10-bug NumberBag XP value
    assertTrue(FrogDuelRules.didPlayerWinDuel(playerScore = 3, frogScore = 2))
    assertFalse(FrogDuelRules.didPlayerWinDuel(playerScore = 2, frogScore = 2))
    assertFalse(FrogDuelRules.didPlayerWinDuel(playerScore = 1, frogScore = 3))
    assertEquals(100, FrogDuelRules.numberBagXpReward(hasGrowthBoost = false))
    assertEquals(150, FrogDuelRules.numberBagXpReward(hasGrowthBoost = true))

    // Max 10 bugs cap invariant
    val fourteenBugs = (1..14).map { idx ->
      ActiveBug(uid = idx.toLong(), species = SpeciesId.BUTTERFLY, normX = 0.5f, normY = 0.4f, vx = 0f, vy = 0f)
    }
    assertEquals(10, FrogDuelRules.capBugsOnScreen(fourteenBugs).size)
  }

  @Test
  fun bugSpawnSupportsEdgeEntryAndFarApproachZoomIn() {
    val rng = Random(12)
    val edgeBug = BugFlightEngine.createFlyingBug(
      uid = 101L,
      species = SpeciesId.HONEY_BEE,
      assignedNumber = 1,
      depthLayer = BugDepthLayer.NEAR,
      forcedSpawnStyle = BugSpawnStyle.EDGE_FLY_IN,
      random = rng,
    )
    assertTrue(edgeBug.normX < 0f || edgeBug.normX > 1f || edgeBug.normY < 0f)

    var bEdge = edgeBug
    repeat(150) {
      bEdge = BugFlightEngine.stepFlyingBug(bEdge, 1f / 60f, it / 60f, TreeStage.SAPLING, false, rng).bug
    }
    assertEquals(1f, bEdge.entryProgress, 0.01f)
    assertTrue(bEdge.normX in 0.06f..0.94f && bEdge.normY in 0.16f..0.68f)

    val farBug = BugFlightEngine.createFlyingBug(
      uid = 102L,
      species = SpeciesId.BUTTERFLY,
      assignedNumber = 2,
      depthLayer = BugDepthLayer.MID,
      forcedSpawnStyle = BugSpawnStyle.FAR_APPROACH,
      random = rng,
    )
    assertTrue("Far approach should start tiny", farBug.flightScale <= 0.30f)

    var bFar = farBug
    repeat(150) {
      bFar = BugFlightEngine.stepFlyingBug(bFar, 1f / 60f, it / 60f, TreeStage.SAPLING, false, rng).bug
    }
    assertTrue("Far approach should scale up close to MID layer size", bFar.flightScale >= 0.75f)
    assertEquals(1f, bFar.entryProgress, 0.01f)
  }

  @Test
  fun bugDepthLayersDefine4DistinctTiersAndVariableSweepSpeed() {
    // Verify 4 depth tiers: NEAR -> MID -> FAR -> FAR_HAZY
    assertTrue(BugDepthLayer.NEAR.speedMultiplier < BugDepthLayer.MID.speedMultiplier)
    assertTrue(BugDepthLayer.MID.speedMultiplier < BugDepthLayer.FAR.speedMultiplier)
    assertTrue(BugDepthLayer.FAR.speedMultiplier < BugDepthLayer.FAR_HAZY.speedMultiplier)

    assertTrue(BugDepthLayer.NEAR.baseScale > BugDepthLayer.MID.baseScale)
    assertTrue(BugDepthLayer.MID.baseScale > BugDepthLayer.FAR.baseScale)
    assertTrue(BugDepthLayer.FAR.baseScale > BugDepthLayer.FAR_HAZY.baseScale)

    assertEquals(0f, BugDepthLayer.NEAR.blurDp, 0.001f)
    assertEquals(0f, BugDepthLayer.MID.blurDp, 0.001f)
    assertTrue(BugDepthLayer.FAR.blurDp in 0.4f..1.2f)
    assertTrue(BugDepthLayer.FAR_HAZY.blurDp > BugDepthLayer.FAR.blurDp && BugDepthLayer.FAR_HAZY.blurDp <= 2.0f)

    assertEquals(0f, BugDepthLayer.NEAR.paleFactor, 0.001f)
    assertEquals(0f, BugDepthLayer.MID.paleFactor, 0.001f)
    assertTrue(BugDepthLayer.MID.paleFactor < BugDepthLayer.FAR.paleFactor)
    assertTrue(BugDepthLayer.FAR.paleFactor < BugDepthLayer.FAR_HAZY.paleFactor)

    assertTrue(BugDepthLayer.NEAR.isSwattable)
    assertTrue(BugDepthLayer.MID.isSwattable)
    assertFalse(BugDepthLayer.FAR.isSwattable)
    assertFalse(BugDepthLayer.FAR_HAZY.isSwattable)

    // Front 2 layers stay in front of tree (zIndex 3.1f), back 2 layers can be occluded by tree (< 3.0f)
    assertTrue(BugDepthLayer.NEAR.zIndex > BugDepthLayer.MID.zIndex)
    assertTrue(BugDepthLayer.MID.zIndex > 3.1f)
    assertTrue(BugDepthLayer.FAR.zIndex < 3.0f)
    assertTrue(BugDepthLayer.FAR_HAZY.zIndex < BugDepthLayer.FAR.zIndex)

    val rng = Random(42)
    var sweepBug = BugFlightEngine.createFlyingBug(
      uid = 201L,
      species = SpeciesId.DRAGONFLY,
      assignedNumber = 3,
      depthLayer = BugDepthLayer.MID,
      forcedSpawnStyle = BugSpawnStyle.EDGE_FLY_IN,
      forcedSweepKind = BugSweepKind.ZIGZAG_WAVE,
      random = rng,
    ).copy(entryProgress = 1f)

    val sweepSpeeds = mutableListOf<Float>()
    repeat(240) { idx ->
      sweepBug = BugFlightEngine.stepFlyingBug(sweepBug, 1f / 60f, idx / 60f, TreeStage.SEEDLING, false, rng).bug
      sweepSpeeds += sweepBug.currentSpeedFactor
    }
    assertTrue("Curved sweep speed should accelerate & decelerate", sweepSpeeds.max() - sweepSpeeds.min() >= 0.25f)
  }

  @Test
  fun bugLayersEnforceMax7FrontAndStopPromotingAt10GroundNumbers() {
    val layersFor10 = BugFlightEngine.assignInitialLayers(
      totalCount = 10,
      existingNearCount = 0,
      existingMidCount = 0,
      groundNumberCount = 0,
    )
    val nearCount = layersFor10.count { it == BugDepthLayer.NEAR }
    val midCount = layersFor10.count { it == BugDepthLayer.MID }
    val farCount = layersFor10.count { it == BugDepthLayer.FAR }
    val hazyCount = layersFor10.count { it == BugDepthLayer.FAR_HAZY }
    assertTrue("Nearer layers should stay sparser", nearCount <= midCount && midCount <= farCount && farCount <= hazyCount)
    assertTrue("Front 2 layers capped at 7", nearCount + midCount <= FrogDuelRules.MAX_FRONT_SWATTABLE_BUGS)

    // When 10 numbers are already on the ground, FAR bugs must NOT promote to MID/NEAR
    val rng = Random(7)
    val blockedFarBug = BugFlightEngine.createFlyingBug(
      uid = 501L,
      species = SpeciesId.BUTTERFLY,
      assignedNumber = 5,
      depthLayer = BugDepthLayer.FAR,
      random = rng,
    ).copy(entryProgress = 1f, spawnDelaySec = 0f, layerHoldSec = 0f)

    val afterAt10 = BugFlightEngine.stepLayerTransitions(
      bugs = listOf(blockedFarBug),
      dt = 0.1f,
      groundNumberCount = 10,
      isDuelActive = false,
      random = rng,
    )
    assertFalse("Must stop moving FAR bugs to front layers when 10 numbers are on ground", afterAt10.first().depthLayer.isSwattable)

    // When < 10 numbers on ground and front is empty, FAR bug promotes promptly to MID
    val afterUnder10 = BugFlightEngine.stepLayerTransitions(
      bugs = listOf(blockedFarBug),
      dt = 0.1f,
      groundNumberCount = 4,
      isDuelActive = false,
      random = rng,
    )
    assertEquals(BugDepthLayer.MID, afterUnder10.first().depthLayer)

    // Front swattable count must never exceed 7
    val sevenFront = (1..7).map { idx ->
      BugFlightEngine.createFlyingBug(
        uid = 600L + idx,
        species = SpeciesId.HONEY_BEE,
        assignedNumber = idx,
        depthLayer = if (idx <= 2) BugDepthLayer.NEAR else BugDepthLayer.MID,
        random = rng,
      ).copy(entryProgress = 1f, spawnDelaySec = 0f)
    }
    val extraFar = blockedFarBug.copy(uid = 699L, assignedNumber = 8)
    val capped = BugFlightEngine.stepLayerTransitions(
      bugs = sevenFront + extraFar,
      dt = 0.1f,
      groundNumberCount = 2,
      isDuelActive = false,
      random = rng,
    )
    assertTrue(FrogDuelRules.frontSwattableCount(capped) <= FrogDuelRules.MAX_FRONT_SWATTABLE_BUGS)
  }

  @Test
  fun earlyTreeStagesDropSequentialNumbersAndMatureUsesRandom1To10NoDuplicates() {
    // Seedling & Sapling: strictly ascending 1..10 wave numbers and sequential swat drops
    val seedlingWave = NumberWavePlanner.planWaveNumbers(
      stage = TreeStage.SEEDLING,
      desiredCount = 4,
      usedOnScreen = emptySet(),
      nextSequentialStart = 1,
    )
    assertEquals(listOf(1, 2, 3, 4), seedlingWave)

    val bugs = seedlingWave.mapIndexed { idx, num ->
      BugFlightEngine.createFlyingBug(
        uid = 700L + idx,
        species = SpeciesId.LADYBUG,
        assignedNumber = num,
        depthLayer = BugDepthLayer.MID,
      )
    }
    // Even if user taps the 3rd bug (holding #3) first, Seedling drops #1 and syncs remaining bugs cleanly!
    val firstSwat = NumberWavePlanner.resolveSwattedDrop(
      stage = TreeStage.SEEDLING,
      swattedBug = bugs[2],
      remainingBugs = bugs.filterNot { it.uid == bugs[2].uid },
      groundNumbers = emptySet(),
      nextSequentialStart = 1,
    )
    assertEquals(1, firstSwat.droppedNumber)
    assertEquals(2, firstSwat.nextSequentialCursor)
    val remainingNumsAfterFirst = firstSwat.updatedRemainingBugs.map { it.assignedNumber }
    assertFalse("Dropped number must not duplicate any flying bug number", 1 in remainingNumsAfterFirst)
    assertEquals(remainingNumsAfterFirst.size, remainingNumsAfterFirst.distinct().size)

    // Sapling continues sequentially without duplicating ground numbers
    val saplingWave = NumberWavePlanner.planWaveNumbers(
      stage = TreeStage.SAPLING,
      desiredCount = 4,
      usedOnScreen = setOf(2, 5),
      nextSequentialStart = 5,
    )
    assertEquals(listOf(6, 7, 8, 9), saplingWave)

    // Woody Mature: random numbers from 1..10 without duplicates or requiring sequence
    val matureWave = NumberWavePlanner.planWaveNumbers(
      stage = TreeStage.WOODY_MATURE,
      desiredCount = 8,
      usedOnScreen = setOf(3, 7),
      nextSequentialStart = 1,
      random = Random(99),
    )
    assertEquals(8, matureWave.size)
    assertEquals(matureWave.size, matureWave.distinct().size)
    assertTrue(matureWave.all { it in 1..10 && it != 3 && it != 7 })
  }

  @Test
  fun bugDeceleratesSmoothlyBeforePerchingOnWoodyMatureCanopy() {
    val rng = Random(9)
    val stage = TreeStage.WOODY_MATURE
    val canopyY = TreeGeometryHelper.canopyCenterYNorm(stage)
    var bug = BugFlightEngine.createFlyingBug(
      uid = 301L,
      species = SpeciesId.HONEY_BEE,
      assignedNumber = 5,
      depthLayer = BugDepthLayer.MID,
      forcedSpawnStyle = BugSpawnStyle.EDGE_FLY_IN,
      random = rng,
    ).copy(
      normX = TreeGeometryHelper.TREE_CENTER_X - 0.06f,
      normY = canopyY,
      entryProgress = 1f,
      perchCooldownSec = 0f,
      isApproachingPerch = true,
      perchTargetX = TreeGeometryHelper.TREE_CENTER_X,
      perchTargetY = canopyY,
    )

    val approachSpeeds = mutableListOf<Float>()
    var landed = false
    for (idx in 0 until 300) {
      val res = BugFlightEngine.stepFlyingBug(bug, 1f / 60f, idx / 60f, stage, true, rng)
      bug = res.bug
      approachSpeeds += bug.currentSpeedFactor
      if (res.startedPerching || bug.isPerchedOnTree) {
        landed = true
        break
      }
    }
    assertTrue("Bug should come to rest on canopy", landed)
    assertTrue("Speed before landing should decelerate from start to 0", approachSpeeds.first() > approachSpeeds.last())
    assertEquals(0f, bug.currentSpeedFactor, 0.001f)
  }

  @Test
  fun shakeCycleDetectorTriggersOnTwoCycleGentleShakeAndRejectsNoise() {
    val detector = com.example.sensor.ShakeCycleDetector()

    // Rest noise & gentle bumps (< 8.5 m/s²) must not trigger
    assertEquals(null, detector.onLinearSample(0.3f, 0.2f, 0.1f, 1_000L))
    assertEquals(null, detector.onLinearSample(4.4f, 0.0f, 0.0f, 1_100L))

    // Horizontal-only (ly) side-to-side shakes in landscape must be rejected
    assertEquals(null, detector.onLinearSample(0.0f, 12.4f, 0.0f, 1_150L))
    assertEquals(null, detector.onLinearSample(0.0f, -12.6f, 0.0f, 1_260L))

    // Single strong vertical (lx) half-beat & ringdown < 55ms later must not trigger
    assertEquals(null, detector.onLinearSample(10.4f, 0.0f, 0.0f, 1_400L))
    assertEquals(null, detector.onLinearSample(-10.6f, 0.0f, 0.0f, 1_430L))

    // Cycle 1 (+ -> -) emits subtle canopy preview (isFullTrigger = false)
    val cycle1 = detector.onLinearSample(-10.6f, 0.0f, 0.0f, 1_520L)
    assertTrue("Cycle 1 should emit preview shake", cycle1 != null && !cycle1.isFullTrigger && cycle1.completedCycles == 1)

    // Cycle 2 (+ -> -) triggers full tree shake (isFullTrigger = true)
    assertEquals(null, detector.onLinearSample(10.8f, 0.0f, 0.0f, 1_640L))
    val fullTrigger = detector.onLinearSample(-11.0f, 0.0f, 0.0f, 1_760L)
    assertTrue("2-cycle landscape vertical shake >= 8.5 m/s² must trigger full shake event", fullTrigger != null && fullTrigger.isFullTrigger && fullTrigger.completedCycles == 2)

    // Immediate cooldown (< 1100ms) prevents duplicate firing right after
    assertEquals(null, detector.onLinearSample(11.5f, 0.0f, 0.0f, 1_900L))
    assertEquals(null, detector.onLinearSample(-11.5f, 0.0f, 0.0f, 2_020L))

    // Rotational gyro twists are ignored so tilting/angling the phone never drops letters unintentionally
    assertEquals(null, detector.onGyroSample(0.0f, 3.0f, 0.0f, 3_500L))
    assertEquals(null, detector.onGyroSample(0.0f, -3.1f, 0.0f, 3_660L))
  }

  @Test
  fun frogEntersFromOffScreenHopsAcross4LanesAndOnlyKnocksSameLayerItems() {
    val rng = Random(77)
    // 1. Off-screen entrance
    val leftFrog = com.example.model.FrogMotionEngine.spawnEnteringFrog(
      uid = 1L,
      isLarge = false,
      fromLeft = true,
      initialLane = DepthLane.FOREGROUND,
      random = rng,
    )
    val rightFrog = com.example.model.FrogMotionEngine.spawnEnteringFrog(
      uid = 2L,
      isLarge = true,
      fromLeft = false,
      initialLane = DepthLane.TREE_LEVEL,
      random = rng,
    )
    assertTrue("Left frog must spawn off-screen left", leftFrog.normX < 0f)
    assertTrue("Right frog must spawn off-screen right", rightFrog.normX > 1f)
    assertTrue(leftFrog.isHopping && rightFrog.isHopping)

    // Step 1 second so entering frog lands smoothly on meadow
    var frogs = listOf(leftFrog)
    repeat(60) {
      frogs = com.example.model.FrogMotionEngine.stepFrogs(frogs, 1f / 60f, TreeStage.SAPLING, rng)
    }
    assertFalse(frogs.first().isHopping)
    assertTrue(frogs.first().normX in 0.14f..0.86f)

    // 2. Multi-layer & horizontal random hopping over 90 seconds (calm frog hops ~every 10s)
    val visitedLanes = mutableSetOf<DepthLane>()
    val visitedX = mutableListOf<Float>()
    repeat(5400) {
      frogs = com.example.model.FrogMotionEngine.stepFrogs(frogs, 1f / 60f, TreeStage.SAPLING, rng)
      visitedLanes += frogs.first().depthLane
      if (!frogs.first().isHopping) visitedX += frogs.first().normX
    }
    assertTrue("Frog should jump across multiple ground lanes, saw $visitedLanes", visitedLanes.size >= 3)
    assertTrue("Frog should move left & right horizontally", visitedX.max() - visitedX.min() >= 0.15f)

    // 3. Same-layer-only soft-push collision: stationary resting frog never disturbs numbers,
    //    while actively hopping frog gently nudges same-layer number horizontally (zero vertical bounce / spin)
    val hoppingFrog = frogs.first().copy(
      normX = 0.49f,
      normY = DepthLane.TREE_LEVEL.groundY,
      depthLane = DepthLane.TREE_LEVEL,
      hopStartLane = DepthLane.TREE_LEVEL,
      hopStartX = 0.40f,
      hopTargetX = 0.56f,
      hopProgress = 0.72f,
      isHopping = true,
      facingRight = true,
    )
    val sameLayerToken = com.example.model.DroppedToken(
      uid = 10L,
      isNumber = true,
      numberValue = 7,
      normX = 0.52f,
      normY = DepthLane.TREE_LEVEL.groundY,
      depthLane = DepthLane.TREE_LEVEL,
      tiltZDeg = 12f,
      isSettled = true,
    )
    val otherLayerToken = com.example.model.DroppedToken(
      uid = 11L,
      isNumber = true,
      numberValue = 3,
      normX = 0.52f,
      normY = DepthLane.FOREGROUND.groundY,
      depthLane = DepthLane.FOREGROUND,
      tiltZDeg = -14f,
      isSettled = true,
    )
    val collision = com.example.model.FrogMotionEngine.resolveSameLayerCollisions(
      frogs = listOf(hoppingFrog),
      tokens = listOf(sameLayerToken, otherLayerToken),
      seeds = emptyList(),
      bags = emptyList(),
      nowMs = 5_000L,
      random = rng,
    )
    assertTrue(collision.hadCollision)
    val afterSame = collision.tokens.first { it.uid == 10L }
    val afterOther = collision.tokens.first { it.uid == 11L }
    assertEquals("Same-layer number must stay grounded with zero upward bounce", 0f, afterSame.vy, 0.0001f)
    assertTrue(
      "Same-layer number nudged by hopping frog must get a gentle horizontal slide (vx=${afterSame.vx})",
      abs(afterSame.vx) in 0.10f..0.18f && !afterSame.isSettled,
    )
    assertEquals("Number resting tilt must stay locked (zero spin)", 12f, afterSame.tiltZDeg, 0.0001f)
    assertEquals("Different-layer item at same X must NOT be touched by frog", 0f, afterOther.vx, 0.001f)
    assertEquals("Different-layer item at same X must NOT be bounced by frog", 0f, afterOther.vy, 0.001f)
    assertTrue(afterOther.isSettled)
  }

  @Test
  fun meadowLanePlacerAvoidsHudMarginsAndInteractiveObstacles() {
    val obs = listOf(
      com.example.model.MeadowObstacle(normX = 0.36f, lane = DepthLane.TREE_LEVEL, halfWidth = 0.10f),
    )
    val safeFromMushroom = MeadowLanePlacer.resolveSafeX(
      rawX = 0.36f,
      lane = DepthLane.TREE_LEVEL,
      stage = TreeStage.SEEDLING,
      existingXInSameLane = emptyList(),
      obstacles = obs,
    )
    assertTrue("Item should clear mushroom obstacle", abs(safeFromMushroom - 0.36f) >= 0.09f)

    // Foreground spans [0.20..0.85] on landscape so drops stay clear of corner HUD buttons
    val fgSafeLeft = MeadowLanePlacer.resolveSafeX(0.05f, DepthLane.FOREGROUND, TreeStage.WOODY_MATURE, emptyList())
    val fgSafeRight = MeadowLanePlacer.resolveSafeX(0.95f, DepthLane.FOREGROUND, TreeStage.WOODY_MATURE, emptyList())
    assertTrue(fgSafeLeft >= 0.20f)
    assertTrue(fgSafeRight <= 0.85f)
    assertEquals(0.20f, MeadowLanePlacer.minXForLane(DepthLane.FOREGROUND), 0.0001f)
    assertEquals(0.85f, MeadowLanePlacer.maxXForLane(DepthLane.FOREGROUND), 0.0001f)
    assertTrue(MeadowLanePlacer.isBlockedByBottomHud(0.10f, DepthLane.FOREGROUND))
    assertTrue(MeadowLanePlacer.isBlockedByBottomHud(0.90f, DepthLane.FOREGROUND))
    assertFalse(MeadowLanePlacer.isBlockedByBottomHud(0.42f, DepthLane.FOREGROUND))
  }

  @Test
  fun frogStepSizesFollowLayerPerspectiveAndFrogSize() {
    // Verify isotropic compact landscape step division per layer: (0.13, 0.105, 0.085, 0.065) / aspectRatio; 1 large = 1.35x small
    val aspect16x9 = com.example.model.TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT
    assertEquals(0.13f / aspect16x9, com.example.model.FrogMotionEngine.smallStepForLane(DepthLane.FOREGROUND, aspect16x9), 0.0001f)
    assertEquals(0.105f / aspect16x9, com.example.model.FrogMotionEngine.smallStepForLane(DepthLane.TREE_LEVEL, aspect16x9), 0.0001f)
    assertEquals(0.085f / aspect16x9, com.example.model.FrogMotionEngine.smallStepForLane(DepthLane.BACK, aspect16x9), 0.0001f)
    assertEquals(0.065f / aspect16x9, com.example.model.FrogMotionEngine.smallStepForLane(DepthLane.FAR_BACK, aspect16x9), 0.0001f)
    assertEquals(0.20f, com.example.model.FrogMotionEngine.minFrogX(DepthLane.FOREGROUND), 0.0001f)
    assertEquals(0.85f, com.example.model.FrogMotionEngine.maxFrogX(DepthLane.FOREGROUND), 0.0001f)
    assertEquals(0.22f / aspect16x9, com.example.model.FrogMotionEngine.minSameLayerFrogSepX(aspect16x9), 0.0001f)

    // Physical dp step must stay identical between 16:9 (1.78 * 360dp) and 20:9 (800dp x 360dp)
    val aspect20x9 = 800f / 360f
    val dpTravel16x9 = com.example.model.FrogMotionEngine.smallStepForLane(DepthLane.FOREGROUND, aspect16x9) * (360f * aspect16x9)
    val dpTravel20x9 = com.example.model.FrogMotionEngine.smallStepForLane(DepthLane.FOREGROUND, aspect20x9) * (360f * aspect20x9)
    assertEquals(dpTravel16x9, dpTravel20x9, 0.01f)

    DepthLane.entries.forEach { lane ->
      val small = com.example.model.FrogMotionEngine.stepDistanceForLane(lane, com.example.model.FrogHopSize.SMALL, aspect16x9)
      val large = com.example.model.FrogMotionEngine.stepDistanceForLane(lane, com.example.model.FrogHopSize.LARGE, aspect16x9)
      assertEquals(small * 1.35f, large, 0.0001f)
      val smallPeak = com.example.model.FrogMotionEngine.hopPeakFor(lane, com.example.model.FrogHopSize.SMALL)
      val largePeak = com.example.model.FrogMotionEngine.hopPeakFor(lane, com.example.model.FrogHopSize.LARGE)
      assertEquals(0.65f * com.example.model.FrogMotionEngine.smallStepHeightUnits(lane), smallPeak, 0.0001f)
      assertEquals(smallPeak * 1.25f, largePeak, 0.0001f)
    }

    // Small frog must NEVER jump farther than 1 small step of its target layer (nor skip > 1 layer)
    val rngSmall = Random(2026)
    var smallFrog = ActiveFrog(
      uid = 10L,
      isLarge = false,
      normX = 0.28f,
      normY = DepthLane.FOREGROUND.groundY,
      depthLane = DepthLane.FOREGROUND,
      isHopping = false,
      hopCooldownSec = 0f,
    )
    repeat(80) {
      val startLane = smallFrog.depthLane
      val jumped = com.example.model.FrogMotionEngine.launchRandomHop(smallFrog, TreeStage.SAPLING, rngSmall)
      val maxSmallDist = com.example.model.FrogMotionEngine.smallStepForLane(jumped.depthLane) + 0.001f
      val actualDx = abs(jumped.hopTargetX - jumped.hopStartX)
      assertTrue(
        "Small frog jumped $actualDx on ${jumped.depthLane} exceeding small step $maxSmallDist",
        actualDx <= maxSmallDist,
      )
      assertTrue(
        "Small frog skipped more than 1 layer ($startLane -> ${jumped.depthLane})",
        abs(jumped.depthLane.zTier - startLane.zTier) <= 1,
      )
      smallFrog = jumped.copy(normX = jumped.hopTargetX, normY = jumped.depthLane.groundY, isHopping = false)
    }

    // Large frog performs BOTH small steps and large steps (<= 1.35x small step)
    val rngLarge = Random(2027)
    var largeFrog = ActiveFrog(
      uid = 20L,
      isLarge = true,
      normX = 0.25f,
      normY = DepthLane.FOREGROUND.groundY,
      depthLane = DepthLane.FOREGROUND,
      isHopping = false,
      hopCooldownSec = 0f,
    )
    var sawSmallHop = false
    var sawLargeHop = false
    repeat(120) {
      val jumped = com.example.model.FrogMotionEngine.launchRandomHop(largeFrog, TreeStage.SEEDLING, rngLarge)
      val smallStep = com.example.model.FrogMotionEngine.smallStepForLane(jumped.depthLane)
      val largeStep = com.example.model.FrogMotionEngine.stepDistanceForLane(jumped.depthLane, com.example.model.FrogHopSize.LARGE)
      val actualDx = abs(jumped.hopTargetX - jumped.hopStartX)
      assertTrue(
        "Large frog jumped $actualDx on ${jumped.depthLane} exceeding large step $largeStep",
        actualDx <= largeStep + 0.001f,
      )
      if (jumped.hopStartLane == jumped.depthLane) {
        if (abs(actualDx - smallStep) < 0.002f) sawSmallHop = true
        if (abs(actualDx - largeStep) < 0.002f) sawLargeHop = true
      }
      largeFrog = jumped.copy(normX = jumped.hopTargetX, normY = jumped.depthLane.groundY, isHopping = false)
    }
    assertTrue("Large frog should perform small hops", sawSmallHop)
    assertTrue("Large frog should perform large (1.35x) hops", sawLargeHop)
  }

  @Test
  fun droppedItemsHaveHeavyWeightLowReboundAndShortKnockbackTravel() {
    val rng = Random(3030)
    // 1. High drop onto grass: falls heavily, bounces gently (<= 2 times, low rebound), and settles cleanly
    var token = com.example.model.DroppedToken(
      uid = 99L,
      isNumber = true,
      numberValue = 5,
      normX = 0.30f,
      normY = 0.32f,
      vx = 0.14f,
      vy = -0.18f,
      depthLane = DepthLane.FOREGROUND,
      isSettled = false,
    )
    val laneCounts = DepthLane.entries.associateWith { 0 }.toMutableMap()
    var hitGroundOnce = false
    var maxReboundHeight = 0f
    var bounceEvents = 0

    repeat(180) {
      val res = com.example.model.GroundPhysicsEngine.stepToken(
        token = token,
        dt = 1f / 60f,
        stage = TreeStage.SEEDLING,
        laneCounts = laneCounts,
        existingSettledInLane = emptyList(),
        obstacles = emptyList(),
        random = rng,
      )
      token = res.token
      if (res.bounced) {
        hitGroundOnce = true
        bounceEvents += 1
      }
      if (hitGroundOnce) {
        val heightAboveGround = (token.depthLane.groundY - token.normY).coerceAtLeast(0f)
        if (heightAboveGround > maxReboundHeight) maxReboundHeight = heightAboveGround
      }
    }

    assertTrue("Heavy item should still have at least 1 subtle bounce from high drop", bounceEvents in 1..2)
    assertTrue(
      "Rebound height ($maxReboundHeight) must feel heavy (<= 5% of screen height), not rubber-ball bouncy",
      maxReboundHeight in 0.005f..0.055f,
    )
    assertTrue("Heavy item should come to rest cleanly on grass", token.isSettled)

    // 2. Actively hopping frog softly nudges number horizontally with damped settle and zero bounce/spin
    val startX = 0.40f
    val nudgingFrog = ActiveFrog(
      uid = 50L,
      isLarge = true,
      normX = 0.38f,
      normY = DepthLane.FOREGROUND.groundY,
      depthLane = DepthLane.FOREGROUND,
      hopStartLane = DepthLane.FOREGROUND,
      hopStartX = 0.30f,
      hopTargetX = 0.48f,
      hopProgress = 0.72f,
      isHopping = true,
      facingRight = true,
    )
    val restingToken = com.example.model.DroppedToken(
      uid = 100L,
      isNumber = true,
      numberValue = 4,
      normX = startX,
      normY = DepthLane.FOREGROUND.groundY,
      depthLane = DepthLane.FOREGROUND,
      tiltZDeg = -18f,
      isSettled = true,
    )
    var nudged = com.example.model.FrogMotionEngine.resolveSameLayerCollisions(
      frogs = listOf(nudgingFrog),
      tokens = listOf(restingToken),
      seeds = emptyList(),
      bags = emptyList(),
      nowMs = 10_000L,
      random = rng,
    ).tokens.first()

    var maxLift = 0f
    repeat(120) {
      val res = com.example.model.GroundPhysicsEngine.stepToken(
        token = nudged,
        dt = 1f / 60f,
        stage = TreeStage.SEEDLING,
        laneCounts = DepthLane.entries.associateWith { 0 }.toMutableMap(),
        existingSettledInLane = emptyList(),
        obstacles = emptyList(),
        random = rng,
      )
      nudged = res.token
      val h = (nudged.depthLane.groundY - nudged.normY).coerceAtLeast(0f)
      if (h > maxLift) maxLift = h
    }

    assertEquals("Soft push must keep number flat on grass (zero lift)", 0f, maxLift, 0.001f)
    assertTrue(
      "Soft push horizontal travel (${abs(nudged.normX - startX)}) should nudge smoothly and stay nearby (0.008..0.06)",
      abs(nudged.normX - startX) in 0.008f..0.06f,
    )
    assertEquals("Number tilt must stay strictly locked (-18f)", -18f, nudged.tiltZDeg, 0.0001f)
    assertTrue("Soft-pushed number should settle firmly", nudged.isSettled)
  }

  @Test
  fun calmFrogsHopEveryTenSecondsStaggeredAndNeverOverlapOnSameLayer() {
    val rng = Random(4040)
    val small = com.example.model.FrogMotionEngine.spawnEnteringFrog(
      uid = 1L,
      isLarge = false,
      fromLeft = true,
      initialLane = DepthLane.FOREGROUND,
      initialHopCooldownSec = com.example.model.FrogMotionEngine.CALM_HOP_INTERVAL_SEC * 0.5f,
      random = rng,
    )
    val large = com.example.model.FrogMotionEngine.spawnEnteringFrog(
      uid = 2L,
      isLarge = true,
      fromLeft = false,
      initialLane = DepthLane.TREE_LEVEL,
      initialHopCooldownSec = com.example.model.FrogMotionEngine.CALM_HOP_INTERVAL_SEC,
      random = rng,
    )
    var frogs = listOf(small, large)
    val dt = 1f / 60f
    var simTime = 0f
    val smallHopTimes = mutableListOf<Float>()
    val largeHopTimes = mutableListOf<Float>()
    var prevSmallHopping = true
    var prevLargeHopping = true

    // Simulate 55 seconds of calm hopping
    repeat(3300) {
      simTime += dt
      frogs = com.example.model.FrogMotionEngine.stepFrogs(frogs, dt, TreeStage.SAPLING, rng)
      val s = frogs.first { it.uid == 1L }
      val l = frogs.first { it.uid == 2L }

      if (!prevSmallHopping && s.isHopping) smallHopTimes += simTime
      if (!prevLargeHopping && l.isHopping) largeHopTimes += simTime
      prevSmallHopping = s.isHopping
      prevLargeHopping = l.isHopping

      // 2 frogs must never overlap on the same layer once landed
      if (simTime > 1.0f) {
        assertFalse(
          "Two frogs overlapped on the same layer at t=$simTime: $s vs $l",
          com.example.model.FrogMotionEngine.areFrogsOverlappingOnSameLayer(frogs),
        )
      }
    }

    assertTrue("Small calm frog should hop ~4-5 times in 55s, saw ${smallHopTimes.size}", smallHopTimes.size in 4..6)
    assertTrue("Large calm frog should hop ~4-5 times in 55s, saw ${largeHopTimes.size}", largeHopTimes.size in 4..6)

    // Verify ~10s interval between consecutive hops of each calm frog
    for (i in 1 until smallHopTimes.size) {
      val gap = smallHopTimes[i] - smallHopTimes[i - 1]
      assertTrue("Calm hop interval ($gap s) should be around ~10s", gap in 9.2f..11.2f)
    }
    for (i in 1 until largeHopTimes.size) {
      val gap = largeHopTimes[i] - largeHopTimes[i - 1]
      assertTrue("Calm hop interval ($gap s) should be around ~10s", gap in 9.2f..11.2f)
    }

    // Verify hop cycles of the two calm frogs stay staggered (never synchronous)
    for (ts in smallHopTimes) {
      val nearestLargeGap = largeHopTimes.minOf { abs(it - ts) }
      assertTrue(
        "Two calm frogs must stay out of phase (>= 3.0s apart), nearest gap was $nearestLargeGap s",
        nearestLargeGap >= 3.0f,
      )
    }
  }

  @Test
  fun angryFrogHopsEveryOneSecondPausesOneSecondToAimAndLeavesContinuouslyAfterMinigame() {
    val rng = Random(5050)
    // Start 2 frogs near the same X on different layers, one angry and one calm
    val angryFrog = ActiveFrog(
      uid = 10L,
      isLarge = true,
      normX = 0.45f,
      normY = DepthLane.FOREGROUND.groundY,
      depthLane = DepthLane.FOREGROUND,
      isAngry = true,
      angryRemainingSec = 15f,
      isHopping = false,
      hopCooldownSec = 0.05f,
    )
    val calmOther = ActiveFrog(
      uid = 20L,
      isLarge = false,
      normX = 0.46f,
      normY = DepthLane.TREE_LEVEL.groundY,
      depthLane = DepthLane.TREE_LEVEL,
      isAngry = false,
      isHopping = false,
      hopCooldownSec = 8.0f,
    )

    // 1. Angry hopping every ~1s
    var frogs = listOf(angryFrog, calmOther)
    val dt = 1f / 60f
    var simTime = 0f
    val angryHopTimes = mutableListOf<Float>()
    var prevHopping = false
    repeat(300) { // 5 seconds
      simTime += dt
      frogs = com.example.model.FrogMotionEngine.stepFrogs(frogs, dt, TreeStage.SEEDLING, rng)
      val a = frogs.first { it.uid == 10L }
      if (!prevHopping && a.isHopping) angryHopTimes += simTime
      prevHopping = a.isHopping
      assertFalse(
        "Angry frog and calm frog must never overlap on same layer",
        com.example.model.FrogMotionEngine.areFrogsOverlappingOnSameLayer(frogs),
      )
    }
    assertTrue("Angry frog should hop continuously ~3-4 times in 5s, saw ${angryHopTimes.size}", angryHopTimes.size >= 3)
    for (i in 1 until angryHopTimes.size) {
      val gap = angryHopTimes[i] - angryHopTimes[i - 1]
      // Hop duration (~0.62..0.70s) + 1.0s interval
      assertTrue("Angry hop spacing ($gap s) should reflect 1s pause + hop duration", gap in 1.45f..1.78f)
    }

    // 2. Stationary 1s pre-aim pause prevents any hopping while isPreparingAim == true
    val groundedAngry = frogs.first { it.uid == 10L }.copy(
      isHopping = false,
      hopCooldownSec = 0f,
      isPreparingAim = true,
      preAimRemainingSec = com.example.model.FrogMotionEngine.ANGRY_PRE_AIM_PAUSE_SEC,
    )
    val frozenX = groundedAngry.normX
    var preAimList = listOf(groundedAngry)
    repeat(60) { // 1 full second
      preAimList = com.example.model.FrogMotionEngine.stepFrogs(preAimList, dt, TreeStage.SEEDLING, rng)
      assertFalse("Frog must stay completely still during 1s pre-aim pause", preAimList.first().isHopping)
      assertEquals(frozenX, preAimList.first().normX, 0.0001f)
    }

    // 3. Post-minigame continuous hop exit removes ONLY the finished frog while the other stays on screen
    val leavingFrog = groundedAngry.copy(
      normX = 0.50f,
      isAngry = false,
      isPreparingAim = false,
      preAimRemainingSec = 0f,
      isLeaving = true,
      leaveTowardRight = true,
      hopCooldownSec = com.example.model.FrogMotionEngine.LEAVING_HOP_INTERVAL_SEC,
    )
    var exitFrogs = listOf(leavingFrog, calmOther)
    var leavingHopCount = 0
    var prevLeavingHop = false
    repeat(420) { // up to 7 seconds
      exitFrogs = com.example.model.FrogMotionEngine.stepFrogs(exitFrogs, dt, TreeStage.SEEDLING, rng)
      val lf = exitFrogs.find { it.uid == 10L }
      if (lf != null) {
        if (!prevLeavingHop && lf.isHopping) leavingHopCount += 1
        prevLeavingHop = lf.isHopping
      }
    }
    assertTrue("Leaving frog should perform continuous hops off-screen ($leavingHopCount hops)", leavingHopCount >= 2)
    assertTrue("Finished minigame frog must be removed once off-screen", exitFrogs.none { it.uid == 10L })
    assertTrue("Other frog that did not finish a minigame must remain on screen", exitFrogs.any { it.uid == 20L })
  }

  @Test
  fun numberBagSettlesCleanlyWithoutSlidingOrJittering() {
    // 1. Reproduce exact scenario where bag is included in obstacles with its own ownerUid
    var bag = com.example.model.NumberBagItem(
      uid = 777L,
      normX = 0.50f,
      normY = 0.62f,
      vx = 0f,
      vy = 0.12f,
      bugsEquivalent = 10,
      depthLane = DepthLane.FOREGROUND,
      isSettled = false,
    )
    repeat(180) {
      val obstacles = listOf(
        com.example.model.MeadowObstacle(
          normX = bag.normX,
          lane = bag.depthLane,
          halfWidth = 0.095f,
          ownerUid = bag.uid,
        ),
        com.example.model.MeadowObstacle(
          normX = 0.24f,
          lane = DepthLane.FOREGROUND,
          halfWidth = 0.065f,
        ),
      )
      bag = com.example.model.GroundPhysicsEngine.stepNumberBag(
        bag = bag,
        dt = 1f / 60f,
        stage = TreeStage.WOODY_MATURE,
        obstacles = obstacles,
      )
    }
    assertTrue("Reward bag must settle cleanly without self-collision", bag.isSettled)
    assertEquals(0f, bag.vx, 0.0001f)
    assertEquals(0f, bag.vy, 0.0001f)
    assertEquals("Bag should stay centered at 0.50 without sliding right", 0.50f, bag.normX, 0.02f)

    // 2. Crowded foreground lane near right edge must settle monotonically without oscillating back and forth
    var crowdedBag = com.example.model.NumberBagItem(
      uid = 778L,
      normX = 0.76f,
      normY = DepthLane.FOREGROUND.groundY,
      vx = 0.05f,
      vy = 0f,
      depthLane = DepthLane.FOREGROUND,
      isSettled = false,
    )
    val crowdedObstacles = listOf(
      com.example.model.MeadowObstacle(normX = 0.74f, lane = DepthLane.FOREGROUND, halfWidth = 0.085f),
      com.example.model.MeadowObstacle(normX = 0.60f, lane = DepthLane.FOREGROUND, halfWidth = 0.085f),
      com.example.model.MeadowObstacle(normX = 0.36f, lane = DepthLane.FOREGROUND, halfWidth = 0.085f),
    )
    var directionFlips = 0
    var prevSign = 0
    repeat(180) {
      val prevX = crowdedBag.normX
      crowdedBag = com.example.model.GroundPhysicsEngine.stepNumberBag(
        bag = crowdedBag,
        dt = 1f / 60f,
        stage = TreeStage.WOODY_MATURE,
        obstacles = crowdedObstacles + com.example.model.MeadowObstacle(
          normX = crowdedBag.normX,
          lane = crowdedBag.depthLane,
          halfWidth = 0.095f,
          ownerUid = crowdedBag.uid,
        ),
      )
      val dx = crowdedBag.normX - prevX
      val sign = when {
        dx > 0.0005f -> 1
        dx < -0.0005f -> -1
        else -> 0
      }
      if (sign != 0 && prevSign != 0 && sign != prevSign) {
        directionFlips += 1
      }
      if (sign != 0) prevSign = sign
    }
    assertTrue("Bag on crowded lane must settle cleanly", crowdedBag.isSettled)
    assertTrue("Bag must not jitter/oscillate back and forth (flips=$directionFlips)", directionFlips <= 1)
  }

  @Test
  fun bugsCannotPerchOrStayPerchedDuringMinigameDuel() {
    val rng = Random(6060)
    val canopyY = TreeGeometryHelper.canopyCenterYNorm(TreeStage.WOODY_MATURE)

    // 1. Already-perched bug launches immediately when forbidPerch = true (duel active)
    val perchedBug = BugFlightEngine.createFlyingBug(
      uid = 1L,
      species = SpeciesId.BUTTERFLY,
      assignedNumber = 3,
      depthLayer = BugDepthLayer.NEAR,
      random = rng,
    ).copy(
      normX = 0.50f,
      normY = canopyY,
      entryProgress = 1f,
      isPerchedOnTree = true,
      perchCooldownSec = 0f,
    )
    val unperched = BugFlightEngine.stepFlyingBug(
      bug = perchedBug,
      dt = 1f / 60f,
      simTimeSec = 10f,
      treeStage = TreeStage.WOODY_MATURE,
      canPerchNow = false,
      forbidPerch = true,
      random = rng,
    ).bug
    assertFalse("Perched bug must launch off tree during minigame", unperched.isPerchedOnTree)
    assertFalse("Launched bug must not immediately re-approach perch", unperched.isApproachingPerch)

    // 2. Bug already approaching canopy aborts landing when minigame starts (forbidPerch = true)
    val approachingBug = perchedBug.copy(
      uid = 2L,
      isPerchedOnTree = false,
      isApproachingPerch = true,
      perchTargetX = 0.50f,
      perchTargetY = canopyY,
    )
    val aborted = BugFlightEngine.stepFlyingBug(
      bug = approachingBug,
      dt = 1f / 60f,
      simTimeSec = 10f,
      treeStage = TreeStage.WOODY_MATURE,
      canPerchNow = false,
      forbidPerch = true,
      random = rng,
    ).bug
    assertFalse("Approaching bug must abort perch during minigame", aborted.isApproachingPerch)
    assertFalse("Approaching bug must never land on tree during minigame", aborted.isPerchedOnTree)

    // 3. Flying bug cruising directly across canopy with 0 perch cooldown never perches while forbidPerch = true
    var cruisingBug = BugFlightEngine.createFlyingBug(
      uid = 3L,
      species = SpeciesId.HONEY_BEE,
      assignedNumber = 5,
      depthLayer = BugDepthLayer.MID,
      random = rng,
    ).copy(
      normX = 0.50f,
      normY = canopyY,
      entryProgress = 1f,
      perchCooldownSec = 0f,
    )
    repeat(180) { i ->
      val res = BugFlightEngine.stepFlyingBug(
        bug = cruisingBug,
        dt = 1f / 60f,
        simTimeSec = 10f + i / 60f,
        treeStage = TreeStage.WOODY_MATURE,
        canPerchNow = true, // even if caller forgets to flip canPerchNow, forbidPerch guarantees safety
        forbidPerch = true,
        random = rng,
      )
      cruisingBug = res.bug
      assertFalse("No bug may perch on tree during minigame", cruisingBug.isPerchedOnTree)
      assertFalse("No bug may start approaching perch during minigame", cruisingBug.isApproachingPerch)
    }
  }

  @Test
  fun gentleHintEngineShowsSmallestNumberAfter5SecondsAndResetsWhenInactive() {
    val token5 = com.example.model.DroppedToken(
      uid = 501L,
      isNumber = true,
      numberValue = 5,
      normX = 0.65f,
      normY = DepthLane.FOREGROUND.groundY,
      depthLane = DepthLane.FOREGROUND,
      isSettled = true,
    )
    val token2 = com.example.model.DroppedToken(
      uid = 502L,
      isNumber = true,
      numberValue = 2,
      normX = 0.35f,
      normY = DepthLane.TREE_LEVEL.groundY,
      depthLane = DepthLane.TREE_LEVEL,
      isSettled = true,
    )
    val letterToken = com.example.model.DroppedToken(
      uid = 503L,
      isNumber = false,
      letterChar = "A",
      normX = 0.25f,
      normY = DepthLane.FOREGROUND.groundY,
      depthLane = DepthLane.FOREGROUND,
      isSettled = true,
    )
    val tokens = listOf(token5, token2, letterToken)

    // In SUPER mode, hint is completely disabled even after 15 seconds
    var superTracker = com.example.model.GentleHintTracker()
    repeat(15) {
      superTracker = com.example.model.GentleHintEngine.step(
        tracker = superTracker,
        mode = com.example.model.ParentDifficultyMode.SUPER,
        isActiveMeadow = true,
        isTreeDead = false,
        isDuelActive = false,
        tokens = tokens,
        dt = 1.0f,
      )
    }
    assertEquals(null, superTracker.showHintForTokenUid)

    // In DEFAULT mode, hint stays hidden before 7.0s and appears at >= 7.0s
    var defaultTracker = com.example.model.GentleHintTracker()
    repeat(6) {
      defaultTracker = com.example.model.GentleHintEngine.step(
        tracker = defaultTracker,
        mode = com.example.model.ParentDifficultyMode.DEFAULT,
        isActiveMeadow = true,
        isTreeDead = false,
        isDuelActive = false,
        tokens = tokens,
        dt = 1.0f,
      )
      assertEquals(null, defaultTracker.showHintForTokenUid)
    }
    defaultTracker = com.example.model.GentleHintEngine.step(
      tracker = defaultTracker,
      mode = com.example.model.ParentDifficultyMode.DEFAULT,
      isActiveMeadow = true,
      isTreeDead = false,
      isDuelActive = false,
      tokens = tokens,
      dt = 1.0f,
    )
    assertEquals(502L, defaultTracker.showHintForTokenUid)

    // In GENTLE mode (Lv 6+), halo & callout stay hidden before 2.0s and highlight smallest number (#2 -> uid 502) at >= 2.0s
    var gentleTracker = com.example.model.GentleHintTracker()
    gentleTracker = com.example.model.GentleHintEngine.step(
      tracker = gentleTracker,
      mode = com.example.model.ParentDifficultyMode.GENTLE,
      isActiveMeadow = true,
      isTreeDead = false,
      isDuelActive = false,
      tokens = tokens,
      dt = 1.0f,
      treeLevel = 6,
    )
    assertEquals(null, gentleTracker.showHintForTokenUid)
    assertEquals(null, gentleTracker.showHaloForTokenUid)

    gentleTracker = com.example.model.GentleHintEngine.step(
      tracker = gentleTracker,
      mode = com.example.model.ParentDifficultyMode.GENTLE,
      isActiveMeadow = true,
      isTreeDead = false,
      isDuelActive = false,
      tokens = tokens,
      dt = 0.85f,
      treeLevel = 6,
    )
    assertEquals(null, gentleTracker.showHintForTokenUid)
    assertEquals(null, gentleTracker.showHaloForTokenUid)

    gentleTracker = com.example.model.GentleHintEngine.step(
      tracker = gentleTracker,
      mode = com.example.model.ParentDifficultyMode.GENTLE,
      isActiveMeadow = true,
      isTreeDead = false,
      isDuelActive = false,
      tokens = tokens,
      dt = 0.25f,
      treeLevel = 6,
    )
    assertEquals(502L, gentleTracker.showHintForTokenUid)
    assertEquals(502L, gentleTracker.showHaloForTokenUid)

    // Dragging any number, starting a frog duel, or opening an overlay clears the hint & halo immediately
    val draggingState = com.example.model.GentleHintEngine.step(
      tracker = gentleTracker,
      mode = com.example.model.ParentDifficultyMode.GENTLE,
      isActiveMeadow = true,
      isTreeDead = false,
      isDuelActive = false,
      tokens = listOf(token5, token2.copy(isDragging = true)),
      dt = 0.1f,
      treeLevel = 6,
    )
    assertEquals(null, draggingState.showHintForTokenUid)
    assertEquals(null, draggingState.showHaloForTokenUid)

    val duelState = com.example.model.GentleHintEngine.step(
      tracker = gentleTracker,
      mode = com.example.model.ParentDifficultyMode.GENTLE,
      isActiveMeadow = true,
      isTreeDead = false,
      isDuelActive = true,
      tokens = tokens,
      dt = 0.1f,
      treeLevel = 6,
    )
    assertEquals(null, duelState.showHintForTokenUid)
    assertEquals(null, duelState.showHaloForTokenUid)
  }

  @Test
  fun profileDisplayNameDefaultsToToiWhenBlank() {
    assertEquals("Tôi", com.example.model.WorldUiState(profileName = "").displayProfileName)
    assertEquals("Tôi", com.example.model.WorldUiState(profileName = "   ").displayProfileName)
    assertEquals("Bé Bông", com.example.model.WorldUiState(profileName = "  Bé Bông  ").displayProfileName)
  }

  @Test
  fun frogDuelOnlyCountsAngryFrogAndAngryFrogTarget() {
    val angryFrog = ActiveFrog(uid = 1L, isLarge = true, normX = 0.72f, normY = 0.80f, isAngry = true, angryRemainingSec = 20f)
    val calmFrog = ActiveFrog(uid = 2L, isLarge = false, normX = 0.25f, normY = 0.86f, isAngry = false)
    val mixedFrogs = listOf(angryFrog, calmFrog)

    val angryLockedBug = ActiveBug(uid = 101L, species = SpeciesId.LADYBUG, normX = 0.6f, normY = 0.4f, vx = 0f, vy = 0f, lockedByFrogUid = 1L)
    val calmLockedBug = ActiveBug(uid = 102L, species = SpeciesId.LADYBUG, normX = 0.3f, normY = 0.4f, vx = 0f, vy = 0f, lockedByFrogUid = 2L)
    val unlockedBug = ActiveBug(uid = 103L, species = SpeciesId.BUTTERFLY, normX = 0.5f, normY = 0.4f, vx = 0f, vy = 0f, lockedByFrogUid = null)

    // Only the angry frog scores when eating a bug
    assertTrue(FrogDuelRules.doesFrogScoreInDuel(angryFrog))
    assertFalse(FrogDuelRules.doesFrogScoreInDuel(calmFrog))

    // During a duel, ONLY the bug targeted by the angry frog can be swatted & awards player points
    assertTrue(FrogDuelRules.canSwatBug(angryLockedBug, mixedFrogs))
    assertTrue(FrogDuelRules.doesPlayerScoreInDuel(angryLockedBug, mixedFrogs))

    assertFalse(FrogDuelRules.canSwatBug(calmLockedBug, mixedFrogs))
    assertFalse(FrogDuelRules.doesPlayerScoreInDuel(calmLockedBug, mixedFrogs))

    assertFalse(FrogDuelRules.canSwatBug(unlockedBug, mixedFrogs))
    assertFalse(FrogDuelRules.doesPlayerScoreInDuel(unlockedBug, mixedFrogs))

    // Outside a duel (only calm frogs), swatting a calm-frog-locked bug does not award duel points
    assertFalse(FrogDuelRules.doesPlayerScoreInDuel(calmLockedBug, listOf(calmFrog)))
  }

  @Test
  fun gyroscopeShakeDetectorTriggersOnNaturalWristRockAndRejectsTiltOrSingleSpike() {
    val detector = com.example.sensor.ShakeCycleDetector()

    // 1. Slow tilt, wrist rock, and brisk rotational gyro spikes must NOT trigger tree shakes
    assertEquals(null, detector.onGyroSample(0.0f, 0.0f, 1.65f, 1_000L))
    assertEquals(null, detector.onGyroSample(0.0f, 0.0f, 0.40f, 1_120L))
    assertEquals(null, detector.onGyroSample(0.0f, 0.0f, 0.05f, 1_250L))
    assertEquals(null, detector.onGyroSample(0.0f, 0.0f, 1.65f, 2_500L))
    assertEquals(null, detector.onGyroSample(0.0f, 0.0f, -1.70f, 2_640L))
    assertEquals(null, detector.onGyroSample(0.0f, 5.2f, 0.0f, 4_000L))
    assertEquals(null, detector.onGyroSample(0.0f, 5.0f, 0.0f, 4_020L))

    // 2. Concurrent gyro readings do not interfere with an authentic 2-cycle landscape vertical shake
    assertEquals(null, detector.onLinearSample(10.2f, 0.0f, 0.0f, 5_000L))
    assertEquals(null, detector.onGyroSample(0.0f, 0.0f, 1.8f, 5_050L))
    val c1 = detector.onLinearSample(-10.4f, 0.0f, 0.0f, 5_120L)
    assertTrue("Cycle 1 preview expected", c1 != null && !c1.isFullTrigger && c1.completedCycles == 1)
    assertEquals(null, detector.onLinearSample(10.6f, 0.0f, 0.0f, 5_240L))
    val full = detector.onLinearSample(-10.9f, 0.0f, 0.0f, 5_360L)
    assertTrue("2-cycle vertical linear shake must trigger full ACCELEROMETER shake", full != null && full.isFullTrigger && full.completedCycles == 2)
    assertEquals(com.example.sensor.ShakeSource.ACCELEROMETER, full!!.source)
  }

  @Test
  fun sixteenLevelTreeSpecsZoomStagesAndMeadowSyncAreExact() {
    // Bottom-center anchor at 32% from bottom (1.0 - 0.32 = 0.68) for spacious landscape meadow
    assertEquals(0.50f, TreeGeometryHelper.TREE_CENTER_X, 0.0001f)
    assertEquals(0.68f, TreeGeometryHelper.TREE_GROUND_Y, 0.0001f)
    assertEquals(0.56f, DepthLane.FAR_BACK.groundY, 0.0001f)
    assertEquals(0.64f, DepthLane.BACK.groundY, 0.0001f)
    assertEquals(0.72f, DepthLane.TREE_LEVEL.groundY, 0.0001f)
    assertEquals(0.80f, DepthLane.FOREGROUND.groundY, 0.0001f)
    assertEquals(
      listOf(
        com.example.model.WorldScene.CENTRAL_MEADOW,
        com.example.model.WorldScene.STREAM_OF_KNOWLEDGE,
        com.example.model.WorldScene.CROSSROADS_OF_KNOWLEDGE,
        com.example.model.WorldScene.SKY_OF_KNOWLEDGE,
        com.example.model.WorldScene.HILL_OF_KNOWLEDGE,
      ),
      com.example.model.WorldScene.entries,
    )
    assertEquals(1500, TreeGeometryHelper.STAGE_ZOOM_TRANSITION_MS)
    assertEquals(600, TreeGeometryHelper.LEVEL_UP_GLOW_DURATION_MS)

    val specs = TreeGeometryHelper.levelSpecs
    assertEquals(16, specs.size)
    assertEquals((1..16).toList(), specs.map { it.level })

    val expectedDrawables = listOf(
      R.drawable.tree_01, R.drawable.tree_02, R.drawable.tree_03,
      R.drawable.tree_04, R.drawable.tree_05, R.drawable.tree_06, R.drawable.tree_07,
      R.drawable.tree_08, R.drawable.tree_09, R.drawable.tree_10, R.drawable.tree_11,
      R.drawable.tree_12, R.drawable.tree_13,
      R.drawable.tree_14, R.drawable.tree_15, R.drawable.tree_16,
    )
    assertEquals(expectedDrawables, specs.map { it.drawableResId })

    val expectedZooms = listOf(
      1.80f, 1.70f, 1.62f,
      1.54f, 1.46f, 1.38f, 1.30f,
      1.22f, 1.22f,
      1.08f, 1.08f,
      0.90f, 0.90f,
      0.85f, 0.85f, 0.85f,
    )
    specs.forEachIndexed { idx, spec ->
      assertEquals("Zoom mismatch at level ${spec.level}", expectedZooms[idx], spec.stageZoom, 0.0001f)
    }

    val expectedHeights = listOf(
      0.30f, 0.36f, 0.42f,
      0.47f, 0.52f, 0.57f, 0.62f,
      1.16f, 1.22f,
      1.28f, 1.34f,
      1.46f, 1.48f,
      1.50f, 1.53f, 1.56f,
    )
    specs.forEachIndexed { idx, spec ->
      assertEquals("Height fraction mismatch at level ${spec.level}", expectedHeights[idx], spec.screenHeightFraction, 0.0001f)
    }

    // 1-View (Lv 1..7) fits in a single frame (<= 0.62f), 2-View Mature (Lv 8..11) spans 1.16..1.34f, Ancient/Giant (Lv 12..16) spans 1.46..1.56f
    assertEquals(0.62f, TreeGeometryHelper.specForLevel(7).screenHeightFraction, 0.0001f)
    assertEquals(1.34f, TreeGeometryHelper.specForLevel(11).screenHeightFraction, 0.0001f)
    assertEquals(1.56f, TreeGeometryHelper.specForLevel(16).screenHeightFraction, 0.0001f)

    // Zoom-out transitions happen whenever consecutive levels step to a lower stageZoom
    val expectedTransitions = setOf(1, 2, 3, 4, 5, 6, 7, 9, 11, 13)
    for (lvl in 1..15) {
      val changed = TreeGeometryHelper.isStageZoomOutTransition(lvl, lvl + 1)
      assertEquals("Transition $lvl -> ${lvl + 1}", lvl in expectedTransitions, changed)
    }

    // 2.5D rear lane exclusion zones widen smoothly across all 6 zoom branches (including 1.6f & 1.2f)
    val stageZooms = listOf(3.50f, 2.20f, 1.60f, 1.20f, 0.95f, 0.65f)
    listOf(DepthLane.TREE_LEVEL, DepthLane.BACK, DepthLane.FAR_BACK).forEach { rearLane ->
      val halfWidths = stageZooms.map { z ->
        MeadowLanePlacer.occlusionHalfWidth(rearLane, TreeStage.GIANT_GREAT, cameraZoom = z)
      }
      for (i in 0 until halfWidths.lastIndex) {
        assertTrue(
          "Rear lane $rearLane exclusion should widen when zooming out (${stageZooms[i]} -> ${stageZooms[i + 1]})",
          halfWidths[i] < halfWidths[i + 1],
        )
      }
    }
    stageZooms.forEach { z ->
      assertEquals(0f, MeadowLanePlacer.occlusionHalfWidth(DepthLane.FOREGROUND, TreeStage.GIANT_GREAT, z), 0.0001f)
    }

    // Distinct occlusion corridors for Mature 3A (1.6f) vs 3B (1.2f) in resolveSafeX / isOccludedByTree
    val half3A = MeadowLanePlacer.occlusionHalfWidth(DepthLane.BACK, TreeStage.WOODY_MATURE, cameraZoom = 1.60f)
    val half3B = MeadowLanePlacer.occlusionHalfWidth(DepthLane.BACK, TreeStage.WOODY_MATURE, cameraZoom = 1.20f)
    assertTrue("3B (1.2f) rear exclusion ($half3B) must be wider than 3A (1.6f) ($half3A)", half3B > half3A)
    val probeX = 0.50f + (half3A + half3B) * 0.5f
    assertFalse("Point outside 3A (1.6f) trunk corridor must be clear", MeadowLanePlacer.isOccludedByTree(probeX, DepthLane.BACK, TreeStage.WOODY_MATURE, cameraZoom = 1.60f))
    assertTrue("Same point inside wider 3B (1.2f) trunk corridor must be occluded", MeadowLanePlacer.isOccludedByTree(probeX, DepthLane.BACK, TreeStage.WOODY_MATURE, cameraZoom = 1.20f))
    val safe3B = MeadowLanePlacer.resolveSafeX(probeX, DepthLane.BACK, TreeStage.WOODY_MATURE, emptyList(), cameraZoom = 1.20f)
    assertTrue("resolveSafeX at 1.2f must push item clear of 3B corridor", safe3B > 0.50f + half3B)
  }

  @Test
  fun deadTreeColorMatrixTurnsFoliageWitheredBrownOrangeAndDimmed() {
    val deadMatrix = TreeGeometryHelper.treeColorMatrixValues(
      isTreeDead = true,
      healthRatio = 0f,
      dayNightProgress = 0f,
    )!!
    assertEquals(20, deadMatrix.size)

    fun applyMatrix(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
      val outR = (deadMatrix[0] * r + deadMatrix[1] * g + deadMatrix[2] * b + deadMatrix[4] / 255f).coerceIn(0f, 1f)
      val outG = (deadMatrix[5] * r + deadMatrix[6] * g + deadMatrix[7] * b + deadMatrix[9] / 255f).coerceIn(0f, 1f)
      val outB = (deadMatrix[10] * r + deadMatrix[11] * g + deadMatrix[12] * b + deadMatrix[14] / 255f).coerceIn(0f, 1f)
      return Triple(outR, outG, outB)
    }

    // Lush green leaf -> withered brown-orange (R > G > B) and noticeably dimmed
    val (leafR, leafG, leafB) = applyMatrix(90f / 255f, 200f / 255f, 75f / 255f)
    assertTrue("Withered leaf must be brown-orange (R=$leafR > G=$leafG > B=$leafB)", leafR > leafG && leafG > leafB)
    assertTrue("Withered leaf G/R ratio ($leafG/$leafR) should be warm orange-brown", leafG / leafR in 0.42f..0.65f)
    val origLuma = 0.213f * (90f / 255f) + 0.715f * (200f / 255f) + 0.072f * (75f / 255f)
    val deadLuma = 0.213f * leafR + 0.715f * leafG + 0.072f * leafB
    assertTrue("Dead tree must be darkened/dimmed ($deadLuma < $origLuma)", deadLuma < origLuma * 0.70f)

    // Healthy full-leaf tree in daytime needs no tint matrix
    assertEquals(null, TreeGeometryHelper.treeColorMatrixValues(isTreeDead = false, healthRatio = 1f, dayNightProgress = 0f))
  }

  @Test
  fun creatureZoomScaleFollowsAll5CameraStagesSmoothlyAndMeadowItemsWinTouchPriority() {
    // 1. Smooth monotonic creature zoom scale across the 2-View cameraZoom range (0.85f..1.80f -> 0.72f..1.28f)
    assertEquals(1.28f, TreeGeometryHelper.creatureZoomScaleForCameraZoom(1.80f), 0.0001f)
    assertEquals(1.00f, TreeGeometryHelper.creatureZoomScaleForCameraZoom(1.325f), 0.001f)
    assertEquals(0.72f, TreeGeometryHelper.creatureZoomScaleForCameraZoom(0.85f), 0.0001f)

    val s1 = TreeGeometryHelper.creatureZoomScaleForCameraZoom(1.62f)
    val s2 = TreeGeometryHelper.creatureZoomScaleForCameraZoom(1.22f)
    val s3 = TreeGeometryHelper.creatureZoomScaleForCameraZoom(0.98f)
    assertTrue("Creature scale must decrease monotonically with cameraZoom ($s1 > $s2 > $s3)", s1 > s2 && s2 > s3)

    // Clamping outside bounds
    assertEquals(1.28f, TreeGeometryHelper.creatureZoomScaleForCameraZoom(5.0f), 0.0001f)
    assertEquals(0.72f, TreeGeometryHelper.creatureZoomScaleForCameraZoom(0.3f), 0.0001f)

    // 2. Meadow item touch exclusion priority over tree taps
    val rearItemNearTree = listOf(0.46f to 0.70f, 0.56f to 0.74f)
    assertTrue(
      "Tap on or near rear grass item behind tree must defer to meadow item",
      TreeGeometryHelper.isPointNearAnyMeadowItem(0.48f, 0.71f, rearItemNearTree),
    )
    assertFalse(
      "Tap on upper tree canopy well clear of meadow items should tap tree",
      TreeGeometryHelper.isPointNearAnyMeadowItem(0.50f, 0.42f, rearItemNearTree),
    )
    assertFalse(
      "Tap on trunk when no meadow items are nearby should tap tree",
      TreeGeometryHelper.isPointNearAnyMeadowItem(0.50f, 0.66f, emptyList()),
    )
  }

  @Test
  fun treeHealthColorMatrixSyncsAllFourBandsAndDryDeadGrayBrown() {
    // Band 1 (100f..70f): lush original PNG -> null in daytime
    assertEquals(
      null,
      TreeGeometryHelper.treeHealthColorMatrixValues(
        hiddenHealth = 100f,
        isTreeDead = false,
        canopyWeight = 1.0f,
        dayNightProgress = 0f,
      ),
    )
    assertEquals(
      null,
      TreeGeometryHelper.treeHealthColorMatrixValues(
        hiddenHealth = 70f,
        isTreeDead = false,
        canopyWeight = 1.0f,
        dayNightProgress = 0f,
      ),
    )
    // Lower trunk (canopyWeight = 0f) stays untouched while alive
    assertEquals(
      null,
      TreeGeometryHelper.treeHealthColorMatrixValues(
        hiddenHealth = 45f,
        isTreeDead = false,
        canopyWeight = 0.0f,
        dayNightProgress = 0f,
      ),
    )

    val r = 85f / 255f
    val g = 195f / 255f
    val b = 70f / 255f
    fun applyRgb(m: FloatArray): Triple<Float, Float, Float> {
      val outR = (m[0] * r + m[1] * g + m[2] * b + m[4] / 255f).coerceIn(0f, 1f)
      val outG = (m[5] * r + m[6] * g + m[7] * b + m[9] / 255f).coerceIn(0f, 1f)
      val outB = (m[10] * r + m[11] * g + m[12] * b + m[14] / 255f).coerceIn(0f, 1f)
      return Triple(outR, outG, outB)
    }

    // Band 2 (69f..35f): canopy gradually shifts light yellow
    val lightYellow = TreeGeometryHelper.treeHealthColorMatrixValues(
      hiddenHealth = 45f,
      isTreeDead = false,
      canopyWeight = 1.0f,
      dayNightProgress = 0f,
    )!!
    val (lyR, lyG, lyB) = applyRgb(lightYellow)
    assertTrue("Band 2 light yellow should warm red channel ($lyR > $r)", lyR > r + 0.15f)
    assertTrue("Band 2 light yellow should stay bright ($lyG > 0.60f)", lyG > 0.60f)
    assertTrue("Band 2 light yellow should reduce blue ($lyB < $b)", lyB < b)

    // Band 3 (34f..1f): canopy shifts deep dark yellow / withered brown
    val deepWithered = TreeGeometryHelper.treeHealthColorMatrixValues(
      hiddenHealth = 12f,
      isTreeDead = false,
      canopyWeight = 1.0f,
      dayNightProgress = 0f,
    )!!
    val (dwR, dwG, dwB) = applyRgb(deepWithered)
    assertTrue("Band 3 withered brown should be darker than light yellow ($dwG < $lyG)", dwG < lyG)
    assertTrue("Band 3 withered brown should keep warm brownish hue ($dwR >= $dwG * 0.90f)", dwR >= dwG * 0.90f)
    assertTrue("Band 3 withered brown should suppress blue ($dwB < $b * 0.65f)", dwB < b * 0.65f)

    // Band 4 (<= 0f / isTreeDead): ENTIRE tree (even canopyWeight = 0f) turns dry grayish-brown
    val deadTrunk = TreeGeometryHelper.treeHealthColorMatrixValues(
      hiddenHealth = 0f,
      isTreeDead = true,
      canopyWeight = 0.0f,
      dayNightProgress = 0f,
    )!!
    val deadCanopy = TreeGeometryHelper.treeHealthColorMatrixValues(
      hiddenHealth = 0f,
      isTreeDead = true,
      canopyWeight = 1.0f,
      dayNightProgress = 0f,
    )!!
    assertEquals(20, deadTrunk.size)
    val (dR, dG, dB) = applyRgb(deadCanopy)
    val deadSat = maxOf(dR, dG, dB) - minOf(dR, dG, dB)
    assertTrue("Dead tree must look dry desaturated gray-brown (sat=$deadSat)", deadSat < 0.22f)
    assertTrue("Dead tree must lose vibrant green ($dG < $g * 0.72f)", dG < g * 0.72f)
    assertTrue("Dead tree should lean warm gray-brown ($dR >= $dB)", dR >= dB)
  }

  @Test
  fun ecosystemStagesUnlockCreaturesCorrectlyAndScaleBearFrequency() {
    // Stage 1 & 2 (Lv 1..7): Inchworm, Ant, Snail, Butterfly Eggs only
    assertTrue(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.INCHWORM, 1))
    assertTrue(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.ANT, 1))
    assertTrue(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.SNAIL, 1))
    assertTrue(com.example.model.EcosystemEngine.isNestUnlockedForLevel(com.example.model.TreeNestKind.BUTTERFLY_EGGS, 1))
    assertFalse(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.WOODPECKER, 7))

    // Branch 3A (Lv 8..9, zoom = 1.6f): Woodpecker unlocks at Lv 8; Eagle first unlocks at Lv 9 (decoupled from Woodpecker)
    listOf(8, 9).forEach { lvl ->
      assertTrue("Woodpecker must unlock at Lv $lvl", com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.WOODPECKER, lvl))
      assertEquals("Eagle must first unlock at Lv 9", lvl >= 9, com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.EAGLE, lvl))
      assertFalse("Ant Nest must stay locked in Branch 3A Lv $lvl", com.example.model.EcosystemEngine.isNestUnlockedForLevel(com.example.model.TreeNestKind.ANT_NEST, lvl))
      assertFalse("Beehive must stay locked in Branch 3A Lv $lvl", com.example.model.EcosystemEngine.isNestUnlockedForLevel(com.example.model.TreeNestKind.BEEHIVE, lvl))
      assertFalse("Honey Bee must stay locked in Branch 3A Lv $lvl", com.example.model.EcosystemEngine.isHoneyBeeUnlockedForLevel(lvl))
      assertFalse("Wild Boar must stay locked in Branch 3A Lv $lvl", com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.WILD_BOAR, lvl))
      assertFalse("Beaver must stay locked in Branch 3A Lv $lvl", com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.BEAVER, lvl))
      assertFalse("Tiger/Leopard must stay locked in Branch 3A Lv $lvl", com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.TIGER_LEOPARD, lvl))
      assertFalse("Snake must stay locked in Branch 3A Lv $lvl", com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.SNAKE, lvl))
      assertFalse("Forest Bear must stay locked in Branch 3A Lv $lvl", com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.FOREST_BEAR, lvl))
      assertEquals("Bear probability must be 0 in Branch 3A Lv $lvl", 0f, com.example.model.EcosystemEngine.bearSpawnProbability(lvl), 0.0001f)
    }

    // Branch 3B (Lv 10..11, zoom = 1.2f): Ant Nest, Beehive + Honey Bee, Boar, Beaver, Tiger/Leopard, Snake, rare Bear unlock
    listOf(
      com.example.model.EcosystemCreatureKind.WILD_BOAR,
      com.example.model.EcosystemCreatureKind.BEAVER,
      com.example.model.EcosystemCreatureKind.TIGER_LEOPARD,
      com.example.model.EcosystemCreatureKind.SNAKE,
      com.example.model.EcosystemCreatureKind.FOREST_BEAR,
    ).forEach { kind ->
      assertTrue("$kind must unlock at Branch 3B Lv 10", com.example.model.EcosystemEngine.isKindUnlockedForLevel(kind, 10))
    }
    assertTrue(com.example.model.EcosystemEngine.isNestUnlockedForLevel(com.example.model.TreeNestKind.ANT_NEST, 10))
    assertTrue(com.example.model.EcosystemEngine.isNestUnlockedForLevel(com.example.model.TreeNestKind.BEEHIVE, 10))
    assertTrue(com.example.model.EcosystemEngine.isHoneyBeeUnlockedForLevel(10))
    assertFalse(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.GIRAFFE, 7))
    assertTrue(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.GIRAFFE, 8))
    assertFalse(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.FOREST_ELEPHANT, 11))

    // Stage 4 & 5 (Lv 12..16): Forest Elephant unlocks alongside Giraffe; Bear probability increases strongly
    assertTrue(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.GIRAFFE, 12))
    assertTrue(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.FOREST_ELEPHANT, 12))

    val rareBearProb = com.example.model.EcosystemEngine.bearSpawnProbability(10)
    val frequentBearProb = com.example.model.EcosystemEngine.bearSpawnProbability(14)
    assertTrue("Bear should be rare at Branch 3B Lv 10-11 ($rareBearProb)", rareBearProb in 0.05f..0.25f)
    assertTrue("Bear should appear much more often at Lv 12-16 ($frequentBearProb > $rareBearProb)", frequentBearProb > rareBearProb * 2.5f)
  }

  @Test
  fun ecosystemReactionChainsAntNestSummonsWoodpeckersAndSnakeHuntsSparrow() {
    var uidSeq = 1000L
    val nextUid = { ++uidSeq }
    val rng = Random(8080)

    // 1. Five burrowing Ants in Branch 3B (Lv 10) form ANT_NEST -> summons multiple WOODPECKERs
    val fiveAnts = (0 until com.example.model.EcosystemEngine.ANTS_REQUIRED_FOR_NEST).map { idx ->
      com.example.model.EcosystemCreature(
        uid = nextUid(),
        kind = com.example.model.EcosystemCreatureKind.ANT,
        depthLane = DepthLane.TREE_LEVEL,
        normX = 0.36f + idx * 0.015f,
        normY = DepthLane.TREE_LEVEL.groundY,
        facingRight = true,
        behavior = com.example.model.CreatureBehaviorState.APPROACHING_TREE,
        isLeftSideOfTree = true,
      )
    }
    var antState = com.example.model.EcosystemState(
      creatures = fiveAnts,
      woodpeckerCooldownSec = 0.5f,
      eagleCooldownSec = 99f,
      trunkBeastCooldownSec = 99f,
      snakeCooldownSec = 99f,
      bearCooldownSec = 99f,
      sparrowCooldownSec = 99f,
      groundSpawnCooldownSec = 99f,
      eggSpawnCooldownSec = 99f,
    )
    var burrowedCount = 0
    repeat(240) { // 24 seconds at 0.1s dt
      val res = com.example.model.EcosystemEngine.step(
        current = antState,
        treeLevel = 10,
        treeStage = TreeStage.WOODY_MATURE,
        activeBugs = emptyList(),
        dt = 0.1f,
        isDuelActive = false,
        minHealthFloor = 10f,
        random = rng,
        nextUid = nextUid,
      )
      burrowedCount += res.antBurrowedAt.size
      antState = res.state
    }
    assertEquals("All 5 ants must burrow into the roots", 5, burrowedCount)
    assertTrue("5 burrowed ants at Branch 3B Lv 10+ must form an Ant Nest", com.example.model.EcosystemEngine.hasActiveAntNest(antState))
    val woodpeckerCount = antState.creatures.count { it.kind == com.example.model.EcosystemCreatureKind.WOODPECKER }
    assertTrue("Ant Nest must summon multiple Woodpeckers (saw $woodpeckerCount)", woodpeckerCount >= 2)

    // 1b. Eagle counter in Branch 3A (Lv 8, zoom = 1.6f) chases away active Woodpecker & deals 0 tree damage
    val wpUid = nextUid()
    val eagleUid = nextUid()
    val eagleVsWpState = com.example.model.EcosystemState(
      creatures = listOf(
        com.example.model.EcosystemCreature(
          uid = wpUid,
          kind = com.example.model.EcosystemCreatureKind.WOODPECKER,
          depthLane = DepthLane.TREE_LEVEL,
          normX = 0.42f,
          normY = 0.56f,
          behavior = com.example.model.CreatureBehaviorState.ATTACKING_TREE,
        ),
        com.example.model.EcosystemCreature(
          uid = eagleUid,
          kind = com.example.model.EcosystemCreatureKind.EAGLE,
          depthLane = DepthLane.TREE_LEVEL,
          normX = 0.36f,
          normY = 0.48f,
          behavior = com.example.model.CreatureBehaviorState.APPROACHING_TREE,
        ),
      ),
      woodpeckerCooldownSec = 99f,
      eagleCooldownSec = 99f,
      groundSpawnCooldownSec = 99f,
      eggSpawnCooldownSec = 99f,
      sparrowCooldownSec = 99f,
    )
    val eagleTapRes = com.example.model.EcosystemEngine.onTapCreature(eagleVsWpState, eagleUid, cameraZoom = 1.60f)
    assertTrue("Tapping Eagle must trigger counter chase", eagleTapRes.handled)
    assertEquals(
      "Tapping Eagle must immediately chase active Woodpecker into FLEEING",
      com.example.model.CreatureBehaviorState.FLEEING,
      eagleTapRes.state.creatures.first { it.uid == wpUid }.behavior,
    )
    val expectedEaglePx = com.example.model.EntityWorldScaleConfig.computeDisplaySizePx(
      baseWorldUnits = com.example.model.EntityWorldScaleConfig.EAGLE,
      cameraZoom = 1.60f,
      screenHeightPx = 1080f,
      depthScaleFactor = DepthLane.TREE_LEVEL.scaleFactor,
      density = 3.0f,
    )
    assertEquals(
      "Eagle scales with EAGLE baseWorldUnits = 328f at 1.6f & dp-based reference",
      expectedEaglePx,
      com.example.model.EntityWorldScaleConfig.computeDisplaySizePx(
        entity = com.example.model.EntityWorldScaleConfig.entityKeyFor(com.example.model.EcosystemCreatureKind.EAGLE),
        cameraZoom = 1.60f,
        screenHeightPx = 1080f,
        depthLane = DepthLane.TREE_LEVEL,
        density = 3.0f,
      ),
      0.01f,
    )

    // 2. Snake climbs trunk and scares perched Reward Sparrow -> player loses reward (and deals 0 direct tree damage)
    val perchedSparrow = com.example.model.RewardSparrowState(
      uid = nextUid(),
      normX = 0.56f,
      normY = 0.52f,
      targetX = 0.56f,
      targetY = 0.52f,
      phase = com.example.model.SparrowPhase.PERCHED,
      perchRemainingSec = 25f,
    )
    val huntingSnake = com.example.model.EcosystemCreature(
      uid = nextUid(),
      kind = com.example.model.EcosystemCreatureKind.SNAKE,
      depthLane = DepthLane.TREE_LEVEL,
      normX = 0.42f,
      normY = DepthLane.TREE_LEVEL.groundY,
      behavior = com.example.model.CreatureBehaviorState.APPROACHING_TREE,
      isLeftSideOfTree = true,
    )
    var snakeState = com.example.model.EcosystemState(
      creatures = listOf(huntingSnake),
      sparrow = perchedSparrow,
      groundSpawnCooldownSec = 99f,
      eggSpawnCooldownSec = 99f,
      woodpeckerCooldownSec = 99f,
      trunkBeastCooldownSec = 99f,
      eagleCooldownSec = 99f,
      bearCooldownSec = 99f,
      snakeCooldownSec = 99f,
      giraffeCooldownSec = 99f,
      elephantCooldownSec = 99f,
    )
    var sparrowWasScared = false
    var droppedRewardSeed = false
    repeat(220) { // up to 22 seconds to climb Lv 10 2-View trunk to canopy
      val res = com.example.model.EcosystemEngine.step(
        current = snakeState,
        treeLevel = 10,
        treeStage = TreeStage.WOODY_MATURE,
        activeBugs = emptyList(),
        dt = 0.1f,
        isDuelActive = false,
        random = rng,
        nextUid = nextUid,
      )
      snakeState = res.state
      if (res.sparrowScaredAway) sparrowWasScared = true
      if (res.spawnedRewardSeedAt != null) droppedRewardSeed = true
    }
    assertTrue("Snake reaching perched sparrow must scare it away", sparrowWasScared)
    assertFalse("Scared sparrow must NOT drop reward seed", droppedRewardSeed)
    assertEquals("Snake must deal zero direct damage to hiddenHealth", 100f, snakeState.hiddenHealth, 0.001f)

    // 3. Tapping Snake shoos it away and tapping perched Sparrow grants reward seed
    val savedTap = com.example.model.EcosystemEngine.onTapCreature(
      com.example.model.EcosystemState(creatures = listOf(huntingSnake), sparrow = perchedSparrow),
      huntingSnake.uid,
    )
    assertTrue(savedTap.handled)
    assertEquals(com.example.model.CreatureBehaviorState.FLEEING, savedTap.state.creatures.first().behavior)
    val sparrowTap = com.example.model.EcosystemEngine.onTapSparrow(savedTap.state)
    assertTrue(sparrowTap.handled)
    assertTrue("Tapping safe perched sparrow should drop bonus seed", sparrowTap.spawnedRewardSeedAt != null)
  }

  @Test
  fun ecosystemHiddenHealthExactPerSpeciesDamageCadenceAndHealingRules() {
    var uidSeq = 3000L
    val nextUid = { ++uidSeq }
    val rng = Random(31415)

    // Verify exact per-species attack damage and interval spec for every attacking species
    data class AttackSpec(
      val kind: com.example.model.EcosystemCreatureKind,
      val expectedDamage: Float,
      val expectedIntervalSec: Float,
      val level: Int,
      val stage: TreeStage,
      val lane: DepthLane,
      val needsBeehive: Boolean = false,
    )
    val specs = listOf(
      AttackSpec(com.example.model.EcosystemCreatureKind.SNAIL, 1.5f, 3.0f, 3, TreeStage.SEEDLING, DepthLane.TREE_LEVEL),
      AttackSpec(com.example.model.EcosystemCreatureKind.INCHWORM, 2.0f, 2.5f, 3, TreeStage.SEEDLING, DepthLane.TREE_LEVEL),
      AttackSpec(com.example.model.EcosystemCreatureKind.WOODPECKER, 3.5f, 1.5f, 8, TreeStage.WOODY_MATURE, DepthLane.TREE_LEVEL),
      AttackSpec(com.example.model.EcosystemCreatureKind.BEAVER, 4.5f, 2.0f, 10, TreeStage.WOODY_MATURE, DepthLane.TREE_LEVEL),
      AttackSpec(com.example.model.EcosystemCreatureKind.WILD_BOAR, 5.0f, 2.5f, 10, TreeStage.WOODY_MATURE, DepthLane.TREE_LEVEL),
      AttackSpec(com.example.model.EcosystemCreatureKind.GIRAFFE, 6.0f, 2.5f, 13, TreeStage.ANCIENT, DepthLane.TREE_LEVEL),
      AttackSpec(com.example.model.EcosystemCreatureKind.TIGER_LEOPARD, 7.0f, 3.0f, 10, TreeStage.WOODY_MATURE, DepthLane.TREE_LEVEL),
      AttackSpec(com.example.model.EcosystemCreatureKind.FOREST_BEAR, 8.0f, 3.0f, 13, TreeStage.ANCIENT, DepthLane.TREE_LEVEL),
      AttackSpec(com.example.model.EcosystemCreatureKind.FOREST_ELEPHANT, 15.0f, 4.0f, 15, TreeStage.GIANT_GREAT, DepthLane.TREE_LEVEL, needsBeehive = true),
    )

    specs.forEach { spec ->
      assertEquals("Damage mismatch for ${spec.kind}", spec.expectedDamage, spec.kind.attackDamage, 0.001f)
      assertEquals("Interval mismatch for ${spec.kind}", spec.expectedIntervalSec, spec.kind.attackIntervalSec, 0.001f)

      val creature = com.example.model.EcosystemCreature(
        uid = nextUid(),
        kind = spec.kind,
        depthLane = spec.lane,
        normX = 0.43f,
        normY = spec.lane.groundY,
        behavior = com.example.model.CreatureBehaviorState.ATTACKING_TREE,
        isAgitated = spec.needsBeehive,
        actionTimerSec = spec.expectedIntervalSec,
      )
      val nests = if (spec.needsBeehive) {
        listOf(
          com.example.model.TreeNest(
            uid = nextUid(),
            kind = com.example.model.TreeNestKind.BEEHIVE,
            normX = 0.58f,
            normY = 0.44f,
            actionTimerSec = com.example.model.TreeNestKind.BEEHIVE.damageIntervalSec,
          ),
        )
      } else {
        emptyList()
      }
      var state = com.example.model.EcosystemState(
        hiddenHealth = 100f,
        creatures = listOf(creature),
        nests = nests,
        groundSpawnCooldownSec = 99f,
        eggSpawnCooldownSec = 99f,
        woodpeckerCooldownSec = 99f,
        trunkBeastCooldownSec = 99f,
        sparrowCooldownSec = 99f,
        giraffeCooldownSec = 99f,
        elephantCooldownSec = 99f,
      )
      val ticks = (spec.expectedIntervalSec * 10f).toInt()
      repeat(ticks) {
        state = com.example.model.EcosystemEngine.step(
          current = state,
          treeLevel = spec.level,
          treeStage = spec.stage,
          activeBugs = emptyList(),
          dt = 0.1f,
          isDuelActive = false,
          random = rng,
          nextUid = nextUid,
        ).state
      }
      // For Elephant with Beehive, Beehive also ticks -1.0f at 4.0s
      val extraHiveDamage = if (spec.needsBeehive && spec.expectedIntervalSec >= 4.0f) 1.0f else 0f
      val expectedHealth = 100f - spec.expectedDamage - extraHiveDamage
      assertEquals(
        "After ${spec.expectedIntervalSec}s, ${spec.kind} should bring hiddenHealth to $expectedHealth",
        expectedHealth,
        state.hiddenHealth,
        0.02f,
      )
    }

    // Verify Beehive alone deals -1.0f every 4.0s, while Ant Nest deals 0f directly
    var hiveOnly = com.example.model.EcosystemState(
      hiddenHealth = 100f,
      nests = listOf(
        com.example.model.TreeNest(uid = nextUid(), kind = com.example.model.TreeNestKind.BEEHIVE, normX = 0.56f, normY = 0.45f),
        com.example.model.TreeNest(uid = nextUid(), kind = com.example.model.TreeNestKind.ANT_NEST, normX = 0.48f, normY = 0.62f),
      ),
      groundSpawnCooldownSec = 99f,
      eggSpawnCooldownSec = 99f,
      woodpeckerCooldownSec = 99f,
      trunkBeastCooldownSec = 99f,
      sparrowCooldownSec = 99f,
    )
    repeat(40) { // 4.0s
      hiveOnly = com.example.model.EcosystemEngine.step(
        current = hiveOnly,
        treeLevel = 9,
        treeStage = TreeStage.WOODY_MATURE,
        activeBugs = emptyList(),
        dt = 0.1f,
        isDuelActive = false,
        random = rng,
        nextUid = nextUid,
      ).state
    }
    assertEquals("Beehive deals -1.0f/4.0s and Ant Nest deals 0f", 99.0f, hiveOnly.hiddenHealth, 0.02f)

    // Verify external beetle / trunk caterpillar constants & damage application (-2.0f every 2.5s)
    assertEquals(2.0f, com.example.model.EcosystemEngine.BEETLE_CATERPILLAR_DAMAGE, 0.001f)
    assertEquals(2.5f, com.example.model.EcosystemEngine.BEETLE_CATERPILLAR_INTERVAL_SEC, 0.001f)
    val beetleHit = com.example.model.EcosystemEngine.step(
      current = com.example.model.EcosystemState(
        hiddenHealth = 100f,
        groundSpawnCooldownSec = 99f,
        eggSpawnCooldownSec = 99f,
        woodpeckerCooldownSec = 99f,
        trunkBeastCooldownSec = 99f,
        sparrowCooldownSec = 99f,
      ),
      treeLevel = 5,
      treeStage = TreeStage.SAPLING,
      activeBugs = emptyList(),
      dt = 0.1f,
      isDuelActive = false,
      random = rng,
      nextUid = nextUid,
      externalAttackDamage = com.example.model.EcosystemEngine.BEETLE_CATERPILLAR_DAMAGE,
      externalAttackHits = 1,
    ).state
    assertEquals("1 trunk beetle/caterpillar hit must deal -2.0f", 98.0f, beetleHit.hiddenHealth, 0.02f)

    // Verify passive recovery (+1.5f / sec when no attackers) & active feeding (+10.0f instant capped at 100f)
    var calmHeal = com.example.model.EcosystemState(
      hiddenHealth = 50f,
      groundSpawnCooldownSec = 99f,
      eggSpawnCooldownSec = 99f,
      woodpeckerCooldownSec = 99f,
      trunkBeastCooldownSec = 99f,
      sparrowCooldownSec = 99f,
    )
    repeat(40) { // 4.0s -> +6.0f
      calmHeal = com.example.model.EcosystemEngine.step(
        current = calmHeal,
        treeLevel = 4,
        treeStage = TreeStage.SAPLING,
        activeBugs = emptyList(),
        dt = 0.1f,
        isDuelActive = false,
        random = rng,
        nextUid = nextUid,
      ).state
    }
    assertEquals("Passive regen must heal +1.5f/s when safe", 56.0f, calmHeal.hiddenHealth, 0.05f)

    val fedOnce = com.example.model.EcosystemEngine.healFromFeeding(calmHeal)
    assertEquals("Feeding a valid item must heal +10f immediately", 66.0f, fedOnce.hiddenHealth, 0.01f)
    val fedCapped = com.example.model.EcosystemEngine.healFromFeeding(calmHeal.copy(hiddenHealth = 95f))
    assertEquals("Feeding must cap hiddenHealth at 100f", 100f, fedCapped.hiddenHealth, 0.01f)

    // Verify level-up resets hiddenHealth to 100f
    val leveledUp = com.example.model.EcosystemEngine.onTreeLevelChanged(fedOnce, newTreeLevel = 5)
    assertEquals("Level-up must reset hiddenHealth to 100f", 100f, leveledUp.hiddenHealth, 0.001f)
  }

  @Test
  fun ecosystemBeehiveAgitatesElephantAndDeathTriggersDryBurstAndScatterRebirth() {
    var uidSeq = 2000L
    val nextUid = { ++uidSeq }
    val rng = Random(9090)

    // 1. Without Beehive, Forest Elephant strolls peacefully in FAR_BACK/BACK with zero tree damage
    val calmElephant = com.example.model.EcosystemCreature(
      uid = nextUid(),
      kind = com.example.model.EcosystemCreatureKind.FOREST_ELEPHANT,
      depthLane = DepthLane.FAR_BACK,
      normX = 0.20f,
      normY = DepthLane.FAR_BACK.groundY,
      facingRight = true,
      behavior = com.example.model.CreatureBehaviorState.ROAMING,
      isAgitated = false,
    )
    var calmState = com.example.model.EcosystemState(
      hiddenHealth = 100f,
      creatures = listOf(calmElephant),
      groundSpawnCooldownSec = 99f,
      eggSpawnCooldownSec = 99f,
      woodpeckerCooldownSec = 99f,
      trunkBeastCooldownSec = 99f,
      sparrowCooldownSec = 99f,
      giraffeCooldownSec = 99f,
      elephantCooldownSec = 99f,
    )
    repeat(30) {
      val res = com.example.model.EcosystemEngine.step(
        current = calmState,
        treeLevel = 14,
        treeStage = TreeStage.GIANT_GREAT,
        activeBugs = emptyList(),
        dt = 0.1f,
        isDuelActive = false,
        random = rng,
        nextUid = nextUid,
      )
      calmState = res.state
      assertFalse("Calm background elephant must not trigger impact", res.playHeavyImpact)
    }
    val steppedCalm = calmState.creatures.first()
    assertFalse(steppedCalm.isAgitated)
    assertTrue(steppedCalm.depthLane == DepthLane.FAR_BACK || steppedCalm.depthLane == DepthLane.BACK)
    assertEquals(100f, calmState.hiddenHealth, 0.001f)

    // 2. Adding a Beehive agitates the Elephant to charge TREE_LEVEL and ram the trunk (-15f / 4s) until hiddenHealth <= 0f
    val hiveUid = nextUid()
    val hive = com.example.model.TreeNest(
      uid = hiveUid,
      kind = com.example.model.TreeNestKind.BEEHIVE,
      normX = 0.58f,
      normY = 0.44f,
    )
    var dyingState = calmState.copy(hiddenHealth = 14f, nests = listOf(hive))
    var sawImpact = false
    var sawTreeDeath = false
    var dryDeathBurstLeaves = 0
    repeat(100) { // up to 10 seconds -> elephant reaches trunk & delivers lethal -15f hit
      val res = com.example.model.EcosystemEngine.step(
        current = dyingState,
        treeLevel = 14,
        treeStage = TreeStage.GIANT_GREAT,
        activeBugs = emptyList(),
        dt = 0.1f,
        isDuelActive = false,
        random = rng,
        nextUid = nextUid,
      )
      dyingState = res.state
      if (res.playHeavyImpact) sawImpact = true
      if (res.treeDiedThisStep) {
        sawTreeDeath = true
        dryDeathBurstLeaves = res.spawnedYellowLeaves.count { it.isDryBrown }
        return@repeat
      }
    }
    assertTrue("Agitated Elephant must ram trunk with heavy impact", sawImpact)
    assertTrue("Lethal damage must trigger treeDiedThisStep", sawTreeDeath)
    assertTrue("Dead tree must set isTreeDead = true & hiddenHealth = 0f", dyingState.isTreeDead && dyingState.hiddenHealth == 0f)
    assertTrue("Tree death must shed final burst of dry leaves ($dryDeathBurstLeaves)", dryDeathBurstLeaves >= 12)
    assertTrue("All nests must clear when tree dies", dyingState.nests.isEmpty())
    assertTrue(
      "All remaining creatures must scatter away (FLEEING) when tree dies",
      dyingState.creatures.all { it.behavior == com.example.model.CreatureBehaviorState.FLEEING },
    )

    // 3. Stepping fleeing creatures clears them smoothly out of the frame for rebirth
    var scattering = com.example.model.EcosystemEngine.scatterAllCreatures(dyingState)
    repeat(60) { // 6 seconds -> all fleeing creatures walk off-screen
      scattering = com.example.model.EcosystemEngine.stepFleeingOnly(scattering, dt = 0.1f)
    }
    assertTrue("All scattering creatures must exit the frame", scattering.creatures.isEmpty())
  }

  @Test
  fun entityWorldScaleConfigMatchesExactTableFormulaAndAnchors() {
    // 1. Verify exact baseWorldUnits table & dp reference height 360dp
    assertEquals(360f, com.example.model.EntityWorldScaleConfig.REFERENCE_SCREEN_HEIGHT_DP, 0.001f)
    assertEquals(0.42f, com.example.model.EntityWorldScaleConfig.WORLD_UNIT_TO_DP, 0.001f)
    val expectedUnits = mapOf(
      com.example.model.WorldEntityKey.BEE to 57f,
      com.example.model.WorldEntityKey.ANT to 60f,
      com.example.model.WorldEntityKey.CATERPILLAR to 64f,
      com.example.model.WorldEntityKey.BEETLE to 71f,
      com.example.model.WorldEntityKey.SNAIL to 76f,
      com.example.model.WorldEntityKey.BUTTERFLY to 81f,
      com.example.model.WorldEntityKey.FROG to 112f,
      com.example.model.WorldEntityKey.GECKO to 112f,
      com.example.model.WorldEntityKey.SPARROW to 118f,
      com.example.model.WorldEntityKey.MOUSE to 114f,
      com.example.model.WorldEntityKey.WOODPECKER to 121f,
      com.example.model.WorldEntityKey.BEEHIVE to 124f,
      com.example.model.WorldEntityKey.ANT_NEST to 124f,
      com.example.model.WorldEntityKey.BEAVER to 208f,
      com.example.model.WorldEntityKey.SNAKE to 214f,
      com.example.model.WorldEntityKey.BOAR to 222f,
      com.example.model.WorldEntityKey.WOLF to 228f,
      com.example.model.WorldEntityKey.EAGLE to 328f,
      com.example.model.WorldEntityKey.TIGER to 336f,
      com.example.model.WorldEntityKey.LION to 344f,
      com.example.model.WorldEntityKey.BEAR to 352f,
      com.example.model.WorldEntityKey.ELEPHANT to 456f,
      com.example.model.WorldEntityKey.GIRAFFE to 590f,
    )
    assertEquals(23, expectedUnits.size)
    expectedUnits.forEach { (key, expected) ->
      assertEquals("Base units mismatch for $key", expected, key.baseWorldUnits, 0.001f)
    }

    // 2. Verify dp-normalized formula across 0.85f..1.80f zoom range: Frog at Lv 8–9 (~45dp) and per-tier height caps
    val smallFrogAt122 = com.example.model.EntityWorldScaleConfig.computeDisplaySizeDp(
      entity = com.example.model.WorldEntityKey.FROG,
      cameraZoom = 1.22f,
      screenHeightDp = 360f,
      depthLane = DepthLane.TREE_LEVEL,
    )
    assertTrue("Small frog at zoom=1.22f / 360dp / TREE_LEVEL ($smallFrogAt122 dp) must stay in 34..50dp", smallFrogAt122 in 34f..50f)

    // At Lv 1 (zoom=1.80f, 360dp), per-tier caps keep insects <= 14% H, Tier 2 small <= 22% H, tall giant <= 68% H
    val lv1FrogDp = com.example.model.EntityWorldScaleConfig.computeDisplaySizeDp(com.example.model.WorldEntityKey.FROG, 1.80f, 360f, DepthLane.FOREGROUND)
    val lv1SparrowDp = com.example.model.EntityWorldScaleConfig.computeDisplaySizeDp(com.example.model.WorldEntityKey.SPARROW, 1.80f, 360f, DepthLane.FOREGROUND)
    val lv1ButterflyDp = com.example.model.EntityWorldScaleConfig.computeDisplaySizeDp(com.example.model.WorldEntityKey.BUTTERFLY, 1.80f, 360f, DepthLane.FOREGROUND)
    val lv1GiraffeDp = com.example.model.EntityWorldScaleConfig.computeDisplaySizeDp(com.example.model.WorldEntityKey.GIRAFFE, 1.80f, 360f, DepthLane.FOREGROUND)
    assertTrue("Insect must be capped <= 14% H ($lv1ButterflyDp)", lv1ButterflyDp <= 360f * 0.14f + 0.01f)
    assertTrue("Frog must be capped <= 22% H ($lv1FrogDp)", lv1FrogDp <= 360f * 0.22f + 0.01f)
    assertTrue("Sparrow must be capped <= 22% H ($lv1SparrowDp)", lv1SparrowDp <= 360f * 0.22f + 0.01f)
    assertTrue("Giraffe must be capped <= 68% H ($lv1GiraffeDp)", lv1GiraffeDp <= 360f * 0.68f + 0.01f)

    val screenHeightDp = 360f
    val density = 3.0f
    val screenH = screenHeightDp * density
    val zoom = 0.90f
    val giraffePx = com.example.model.EntityWorldScaleConfig.computeDisplaySizePx(
      entity = com.example.model.WorldEntityKey.GIRAFFE,
      cameraZoom = zoom,
      screenHeightPx = screenH,
      depthLane = DepthLane.TREE_LEVEL,
      density = density,
    )
    val effZoom = com.example.model.EntityWorldScaleConfig.effectiveCreatureZoom(zoom)
    val rawGiraffeDp = 590f * 0.42f * effZoom * (screenHeightDp / 360f) * DepthLane.TREE_LEVEL.scaleFactor
    val expectedGiraffeDp = rawGiraffeDp.coerceIn(14f, screenHeightDp * 0.68f)
    assertEquals(expectedGiraffeDp * density, giraffePx, 0.05f)

    // Verify scaling across DepthLanes increases monotonically from FAR_BACK -> FOREGROUND
    val elephantFar = com.example.model.EntityWorldScaleConfig.computeDisplaySizePx(
      entity = com.example.model.WorldEntityKey.ELEPHANT,
      cameraZoom = 0.85f,
      screenHeightPx = 1080f,
      depthLane = DepthLane.FAR_BACK,
      density = 3.0f,
    )
    val elephantFront = com.example.model.EntityWorldScaleConfig.computeDisplaySizePx(
      entity = com.example.model.WorldEntityKey.ELEPHANT,
      cameraZoom = 0.85f,
      screenHeightPx = 1080f,
      depthLane = DepthLane.FOREGROUND,
      density = 3.0f,
    )
    assertTrue(elephantFront > elephantFar)

    // Verify camera zoom scaling shrinks monotonically across the new 2-View curve: 1.80 -> 1.54 -> 1.30 -> 1.22 -> 1.08 -> 0.98 -> 0.85
    val beeZooms = listOf(1.80f, 1.54f, 1.30f, 1.22f, 1.08f, 0.98f, 0.85f).map { z ->
      com.example.model.EntityWorldScaleConfig.computeDisplaySizePx(
        entity = com.example.model.WorldEntityKey.BEE,
        cameraZoom = z,
        screenHeightPx = 1080f,
        depthLane = DepthLane.TREE_LEVEL,
        density = 3.0f,
      )
    }
    for (i in 0 until beeZooms.lastIndex) {
      assertTrue("Bee size must shrink monotonically as cameraZoom decreases", beeZooms[i] > beeZooms[i + 1])
    }

    // 3. Verify Bottom-Center anchor for ground animals vs Center anchor for flying creatures & nests
    assertEquals(com.example.model.EntityAnchor.BOTTOM_CENTER, com.example.model.EntityWorldScaleConfig.anchorFor(com.example.model.EcosystemCreatureKind.GIRAFFE))
    assertEquals(com.example.model.EntityAnchor.BOTTOM_CENTER, com.example.model.EntityWorldScaleConfig.anchorFor(com.example.model.EcosystemCreatureKind.FOREST_ELEPHANT))
    assertEquals(com.example.model.EntityAnchor.BOTTOM_CENTER, com.example.model.EntityWorldScaleConfig.anchorFor(com.example.model.EcosystemCreatureKind.SNAKE, isClimbingTrunk = false))
    assertEquals(com.example.model.EntityAnchor.CENTER, com.example.model.EntityWorldScaleConfig.anchorFor(com.example.model.EcosystemCreatureKind.SNAKE, isClimbingTrunk = true))
    assertEquals(com.example.model.EntityAnchor.CENTER, com.example.model.EntityWorldScaleConfig.anchorFor(com.example.model.EcosystemCreatureKind.WOODPECKER))
    assertEquals(com.example.model.EntityAnchor.CENTER, com.example.model.EntityWorldScaleConfig.anchorFor(com.example.model.TreeNestKind.BEEHIVE))
    assertEquals(com.example.model.EntityAnchor.CENTER, com.example.model.EntityWorldScaleConfig.anchorFor(com.example.model.TreeNestKind.ANT_NEST))
    assertEquals(com.example.model.EntityAnchor.BOTTOM_CENTER, com.example.model.EntityWorldScaleConfig.anchorFor(SpeciesId.SMALL_FROG))
    assertEquals(com.example.model.EntityAnchor.CENTER, com.example.model.EntityWorldScaleConfig.anchorFor(SpeciesId.HONEY_BEE))
    assertEquals(com.example.model.EntityAnchor.CENTER, com.example.model.EntityWorldScaleConfig.anchorFor(SpeciesId.SPARROW))

    val (bcLeft, bcTop) = com.example.model.EntityWorldScaleConfig.computeTopLeftPx(
      anchorXPx = 500f,
      anchorYPx = 1400f,
      boxWidthPx = 200f,
      boxHeightPx = 200f,
      anchor = com.example.model.EntityAnchor.BOTTOM_CENTER,
    )
    assertEquals(400f, bcLeft, 0.001f)
    assertEquals(1200f, bcTop, 0.001f) // bottom edge = 1200 + 200 = 1400f

    val (cLeft, cTop) = com.example.model.EntityWorldScaleConfig.computeTopLeftPx(
      anchorXPx = 500f,
      anchorYPx = 600f,
      boxWidthPx = 120f,
      boxHeightPx = 120f,
      anchor = com.example.model.EntityAnchor.CENTER,
    )
    assertEquals(440f, cLeft, 0.001f)
    assertEquals(540f, cTop, 0.001f) // center = (440+60, 540+60) = (500, 600)
  }

  @Test
  fun insectLodActivatesAtOrBelow100fZeroesInsectDamageAndPreservesNestsAndLargeAnimals() {
    // 1. Exact zoom threshold (<= 1.00f active in LOWER_ROOT: Lv 12..16 0.98f / 0.85f; detailed >= 1.08f: Lv 1..11; ALWAYS disabled in UPPER_CANOPY)
    assertTrue(com.example.model.EntityWorldScaleConfig.isInsectLodActive(0.85f))
    assertTrue(com.example.model.EntityWorldScaleConfig.isInsectLodActive(0.98f))
    assertTrue(com.example.model.EntityWorldScaleConfig.isInsectLodActive(1.00f))
    assertFalse(com.example.model.EntityWorldScaleConfig.isInsectLodActive(1.08f))
    assertFalse(com.example.model.EntityWorldScaleConfig.isInsectLodActive(1.22f))
    assertFalse(com.example.model.EntityWorldScaleConfig.isInsectLodActive(1.80f))
    assertTrue(
      "UPPER_CANOPY synchronizes Insect LOD with LOWER_ROOT at Lv 12..16 (zoom <= 1.00f)",
      com.example.model.EntityWorldScaleConfig.isInsectLodActive(0.85f, com.example.model.TreeCameraView.UPPER_CANOPY),
    )

    // 2. Exactly the 6 individual insects participate in LOD; nests, woodpecker, snake & all large/small animals do NOT
    val lodKeys = listOf(
      com.example.model.WorldEntityKey.ANT,
      com.example.model.WorldEntityKey.CATERPILLAR,
      com.example.model.WorldEntityKey.BEETLE,
      com.example.model.WorldEntityKey.SNAIL,
      com.example.model.WorldEntityKey.BUTTERFLY,
      com.example.model.WorldEntityKey.BEE,
    )
    lodKeys.forEach { key ->
      assertTrue("$key must use LOD at 0.98f", com.example.model.EntityWorldScaleConfig.shouldUseInsectLod(key, 0.98f))
      assertTrue("$key must use LOD at 0.85f", com.example.model.EntityWorldScaleConfig.shouldUseInsectLod(key, 0.85f))
      assertFalse("$key must NOT use LOD at 1.08f", com.example.model.EntityWorldScaleConfig.shouldUseInsectLod(key, 1.08f))
      assertTrue(
        "$key must synchronize LOD in UPPER_CANOPY at 0.85f",
        com.example.model.EntityWorldScaleConfig.shouldUseInsectLod(key, 0.85f, com.example.model.TreeCameraView.UPPER_CANOPY),
      )

      listOf(0.85f, 0.98f, 1.00f).forEach { z ->
        DepthLane.entries.forEach { lane ->
          val dotDp = com.example.model.EntityWorldScaleConfig.computeInsectLodDotDp(key, z, lane.scaleFactor)
          assertTrue("LOD dot dp ($dotDp) for $key at zoom $z must stay in 3.5..6.5dp", dotDp in 3.5f..6.5f)
        }
      }
    }

    val preservedKeys = listOf(
      com.example.model.WorldEntityKey.BEEHIVE,
      com.example.model.WorldEntityKey.ANT_NEST,
      com.example.model.WorldEntityKey.WOODPECKER,
      com.example.model.WorldEntityKey.SNAKE,
      com.example.model.WorldEntityKey.FROG,
      com.example.model.WorldEntityKey.SPARROW,
      com.example.model.WorldEntityKey.BEAVER,
      com.example.model.WorldEntityKey.BOAR,
      com.example.model.WorldEntityKey.TIGER,
      com.example.model.WorldEntityKey.BEAR,
      com.example.model.WorldEntityKey.ELEPHANT,
      com.example.model.WorldEntityKey.GIRAFFE,
    )
    preservedKeys.forEach { key ->
      assertFalse("$key must NEVER turn into LOD dot at 0.85f", com.example.model.EntityWorldScaleConfig.shouldUseInsectLod(key, 0.85f))
    }

    // 3. At cameraZoom = 0.98f (Ancient Lv 12) and 0.85f (Giant Lv 15) in LOWER_ROOT:
    //    ANT / SNAIL / INCHWORM deal 0f damage, do NOT block +1.5f/s passive regen, and ignore taps
    var uidSeq = 5000L
    val nextUid = { ++uidSeq }
    val rng = Random(777)

    val antUid = nextUid()
    val snailUid = nextUid()
    val inchUid = nextUid()
    var lodInsectsState = com.example.model.EcosystemState(
      hiddenHealth = 60f,
      creatures = listOf(
        com.example.model.EcosystemCreature(
          uid = antUid,
          kind = com.example.model.EcosystemCreatureKind.ANT,
          depthLane = DepthLane.TREE_LEVEL,
          normX = 0.25f,
          normY = DepthLane.TREE_LEVEL.groundY,
          behavior = com.example.model.CreatureBehaviorState.APPROACHING_TREE,
        ),
        com.example.model.EcosystemCreature(
          uid = snailUid,
          kind = com.example.model.EcosystemCreatureKind.SNAIL,
          depthLane = DepthLane.TREE_LEVEL,
          normX = 0.55f,
          normY = DepthLane.TREE_LEVEL.groundY,
          behavior = com.example.model.CreatureBehaviorState.ATTACKING_TREE,
        ),
        com.example.model.EcosystemCreature(
          uid = inchUid,
          kind = com.example.model.EcosystemCreatureKind.INCHWORM,
          depthLane = DepthLane.TREE_LEVEL,
          normX = 0.47f,
          normY = 0.45f,
          behavior = com.example.model.CreatureBehaviorState.ATTACKING_TREE,
        ),
      ),
      groundSpawnCooldownSec = 99f,
      eggSpawnCooldownSec = 99f,
      woodpeckerCooldownSec = 99f,
      trunkBeastCooldownSec = 99f,
      sparrowCooldownSec = 99f,
      giraffeCooldownSec = 99f,
      elephantCooldownSec = 99f,
    )
    // Tapping LOD insects at 0.98f / 0.85f in LOWER_ROOT is disabled (handled = false)
    assertFalse(com.example.model.EcosystemEngine.onTapCreature(lodInsectsState, antUid, cameraZoom = 0.98f).handled)
    assertFalse(com.example.model.EcosystemEngine.onTapCreature(lodInsectsState, snailUid, cameraZoom = 0.85f).handled)
    assertFalse(com.example.model.EcosystemEngine.onTapCreature(lodInsectsState, inchUid, cameraZoom = 0.85f).handled)
    // In UPPER_CANOPY at 0.85f, LOD stays synchronized (taps pass through); at Lv 1..11 zoom (>= 1.08f), tapping works!
    assertFalse(com.example.model.EcosystemEngine.onTapCreature(lodInsectsState, inchUid, cameraZoom = 0.85f, treeCameraView = com.example.model.TreeCameraView.UPPER_CANOPY).handled)
    assertTrue(com.example.model.EcosystemEngine.onTapCreature(lodInsectsState, antUid, cameraZoom = 1.08f).handled)
    assertTrue(com.example.model.EcosystemEngine.onTapCreature(lodInsectsState, snailUid, cameraZoom = 1.62f).handled)

    // Step 4.0s at cameraZoom = 0.98f (Lv 12 LOWER_ROOT) -> 0 damage dealt, passive heal +6.0f applied cleanly!
    repeat(40) {
      val res = com.example.model.EcosystemEngine.step(
        current = lodInsectsState,
        treeLevel = 12,
        treeStage = TreeStage.ANCIENT,
        activeBugs = emptyList(),
        dt = 0.1f,
        isDuelActive = false,
        cameraZoom = 0.98f,
        random = rng,
        nextUid = nextUid,
      )
      assertEquals("LOD insects must deal 0f damage at 0.98f", 0f, res.damageDealtThisStep, 0.001f)
      lodInsectsState = res.state
    }
    assertEquals("With only LOD insects present at 0.98f, passive regen +1.5f/s must heal 60 -> 66", 66.0f, lodInsectsState.hiddenHealth, 0.05f)

    // 4. At cameraZoom = 0.65f, BEEHIVE (-1f/4s), WOODPECKER (-3.5f/1.5s), GIRAFFE (-6f/2.5s), and BEAR (-8f/3s) STILL deal exact damage & remain tappable!
    val wpUid = nextUid()
    val hiveUid = nextUid()
    var preservedState = com.example.model.EcosystemState(
      hiddenHealth = 100f,
      creatures = listOf(
        com.example.model.EcosystemCreature(
          uid = wpUid,
          kind = com.example.model.EcosystemCreatureKind.WOODPECKER,
          depthLane = DepthLane.TREE_LEVEL,
          normX = 0.44f,
          normY = 0.52f,
          behavior = com.example.model.CreatureBehaviorState.ATTACKING_TREE,
          actionTimerSec = 1.5f,
        ),
      ),
      nests = listOf(
        com.example.model.TreeNest(uid = hiveUid, kind = com.example.model.TreeNestKind.BEEHIVE, normX = 0.56f, normY = 0.44f),
      ),
      groundSpawnCooldownSec = 99f,
      eggSpawnCooldownSec = 99f,
      woodpeckerCooldownSec = 99f,
      eagleCooldownSec = 99f,
      trunkBeastCooldownSec = 99f,
      sparrowCooldownSec = 99f,
      giraffeCooldownSec = 99f,
      elephantCooldownSec = 99f,
    )
    assertTrue("Woodpecker must remain tappable at 0.65f", com.example.model.EcosystemEngine.onTapCreature(preservedState, wpUid, cameraZoom = 0.65f).handled)
    assertTrue("Beehive must remain tappable at 0.65f", com.example.model.EcosystemEngine.onTapNest(preservedState, hiveUid).handled)

    repeat(15) { // 1.5s -> Woodpecker deals exact -3.5f
      preservedState = com.example.model.EcosystemEngine.step(
        current = preservedState,
        treeLevel = 15,
        treeStage = TreeStage.GIANT_GREAT,
        activeBugs = emptyList(),
        dt = 0.1f,
        isDuelActive = false,
        cameraZoom = 0.65f,
        random = rng,
        nextUid = nextUid,
      ).state
    }
    assertEquals("Woodpecker must still deal -3.5f every 1.5s at 0.65f zoom", 96.5f, preservedState.hiddenHealth, 0.02f)

    // 5. At Branch 3A (1.6f), SNAIL stays detailed, tappable, deals -1.5f/3.0s; at both 1.6f & 1.2f,
    // EntityWorldScaleConfig scales all creatures proportionally via baseWorldUnits * cameraZoom * (h/1800) * lane.scaleFactor
    val branchSnailUid = nextUid()
    var branchSnailState = com.example.model.EcosystemState(
      hiddenHealth = 100f,
      creatures = listOf(
        com.example.model.EcosystemCreature(
          uid = branchSnailUid,
          kind = com.example.model.EcosystemCreatureKind.SNAIL,
          depthLane = DepthLane.TREE_LEVEL,
          normX = 0.46f,
          normY = DepthLane.TREE_LEVEL.groundY,
          behavior = com.example.model.CreatureBehaviorState.ATTACKING_TREE,
          actionTimerSec = 3.0f,
        ),
      ),
      groundSpawnCooldownSec = 99f,
      eggSpawnCooldownSec = 99f,
      woodpeckerCooldownSec = 99f,
      eagleCooldownSec = 99f,
      trunkBeastCooldownSec = 99f,
      sparrowCooldownSec = 99f,
    )
    assertTrue(
      "Snail must remain tappable at cameraZoom = 1.60f",
      com.example.model.EcosystemEngine.onTapCreature(branchSnailState, branchSnailUid, cameraZoom = 1.60f).handled,
    )
    repeat(30) { // 3.0s
      branchSnailState = com.example.model.EcosystemEngine.step(
        current = branchSnailState,
        treeLevel = 8,
        treeStage = TreeStage.WOODY_MATURE,
        activeBugs = emptyList(),
        dt = 0.1f,
        isDuelActive = false,
        cameraZoom = 1.60f,
        random = rng,
        nextUid = nextUid,
      ).state
    }
    assertEquals("Snail must still deal -1.5f every 3.0s at cameraZoom = 1.60f", 98.5f, branchSnailState.hiddenHealth, 0.02f)

    listOf(1.60f, 1.20f).forEach { branchZoom ->
      com.example.model.WorldEntityKey.entries.forEach { entityKey ->
        val expectedPx = com.example.model.EntityWorldScaleConfig.computeDisplaySizeDp(
          entity = entityKey,
          cameraZoom = branchZoom,
          screenHeightDp = 400f,
          depthLane = DepthLane.TREE_LEVEL,
        ) * 3.0f
        assertEquals(
          "Scale mismatch for $entityKey at zoom=$branchZoom",
          expectedPx,
          com.example.model.EntityWorldScaleConfig.computeDisplaySizePx(
            entity = entityKey,
            cameraZoom = branchZoom,
            screenHeightPx = 1200f,
            depthLane = DepthLane.TREE_LEVEL,
            density = 3.0f,
          ),
          0.01f,
        )
      }
    }

    // 6. Verify exact Branch 3A (Lv 8-9, zoom=1.6f) vs Branch 3B (Lv 10-11, zoom=1.2f) creature & nest unlocks
    listOf(8, 9).forEach { lv3A ->
      assertTrue(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.WOODPECKER, lv3A))
      assertEquals(lv3A >= 9, com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.EAGLE, lv3A))
      assertFalse(com.example.model.EcosystemEngine.isHoneyBeeUnlockedForLevel(lv3A))
      assertFalse(com.example.model.EcosystemEngine.isNestUnlockedForLevel(com.example.model.TreeNestKind.ANT_NEST, lv3A))
      assertFalse(com.example.model.EcosystemEngine.isNestUnlockedForLevel(com.example.model.TreeNestKind.BEEHIVE, lv3A))
      assertFalse(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.WILD_BOAR, lv3A))
      assertFalse(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.BEAVER, lv3A))
      assertFalse(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.TIGER_LEOPARD, lv3A))
      assertFalse(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.SNAKE, lv3A))
      assertFalse(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.FOREST_BEAR, lv3A))
    }
    listOf(10, 11).forEach { lv3B ->
      assertTrue(com.example.model.EcosystemEngine.isHoneyBeeUnlockedForLevel(lv3B))
      assertTrue(com.example.model.EcosystemEngine.isNestUnlockedForLevel(com.example.model.TreeNestKind.ANT_NEST, lv3B))
      assertTrue(com.example.model.EcosystemEngine.isNestUnlockedForLevel(com.example.model.TreeNestKind.BEEHIVE, lv3B))
      assertTrue(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.WILD_BOAR, lv3B))
      assertTrue(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.BEAVER, lv3B))
      assertTrue(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.TIGER_LEOPARD, lv3B))
      assertTrue(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.SNAKE, lv3B))
      assertTrue(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.FOREST_BEAR, lv3B))
      assertTrue("Bear should be rare in Branch 3B", com.example.model.EcosystemEngine.bearSpawnProbability(lv3B) in 0.05f..0.25f)
      assertTrue(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.GIRAFFE, lv3B))
      assertFalse(com.example.model.EcosystemEngine.isKindUnlockedForLevel(com.example.model.EcosystemCreatureKind.FOREST_ELEPHANT, lv3B))
    }
  }

  @Test
  fun unifiedCaterpillarCrawlsClimbsTrunkDamagesCanopyCocoonsAndHatchesButterfly() {
    var uidSeq = 8000L
    val nextUid = { ++uidSeq }
    val rng = Random(4242)

    val wormUid = nextUid()
    var state = com.example.model.EcosystemState(
      hiddenHealth = 100f,
      creatures = listOf(
        com.example.model.EcosystemCreature(
          uid = wormUid,
          kind = com.example.model.EcosystemCreatureKind.INCHWORM,
          depthLane = DepthLane.TREE_LEVEL,
          normX = 0.04f,
          normY = DepthLane.TREE_LEVEL.groundY,
          facingRight = true,
          behavior = com.example.model.CreatureBehaviorState.ROAMING,
          isLeftSideOfTree = true,
        ),
      ),
      groundSpawnCooldownSec = 999f,
      eggSpawnCooldownSec = 999f,
      woodpeckerCooldownSec = 999f,
      eagleCooldownSec = 999f,
      trunkBeastCooldownSec = 999f,
      sparrowCooldownSec = 999f,
    )

    var sawClimbing = false
    var sawCanopyAttack = false
    var sawDamageOnCanopy = false
    var sawCocoon = false
    var cocoonTicks = 0
    var hatchedButterflyPos: Pair<Float, Float>? = null

    repeat(450) { // up to 45s total
      val res = com.example.model.EcosystemEngine.step(
        current = state,
        treeLevel = 5,
        treeStage = TreeStage.SAPLING,
        activeBugs = emptyList(),
        dt = 0.1f,
        isDuelActive = false,
        cameraZoom = 2.2f,
        random = rng,
        nextUid = nextUid,
      )
      state = res.state
      val worm = state.creatures.firstOrNull { it.uid == wormUid }
      if (worm != null) {
        when (worm.behavior) {
          com.example.model.CreatureBehaviorState.CLIMBING_TRUNK -> {
            sawClimbing = true
            assertTrue("Left-arriving worm must keep isLeftSideOfTree = true while climbing", worm.isLeftSideOfTree)
          }
          com.example.model.CreatureBehaviorState.ATTACKING_TREE -> {
            sawCanopyAttack = true
            if (res.damageDealtThisStep > 0f) sawDamageOnCanopy = true
          }
          com.example.model.CreatureBehaviorState.COCOONING -> {
            sawCocoon = true
            cocoonTicks++
          }
          else -> Unit
        }
      }
      if (res.hatchedButterfliesAt.isNotEmpty()) {
        hatchedButterflyPos = res.hatchedButterfliesAt.first()
        return@repeat
      }
    }

    assertTrue("Unified caterpillar must transition to vertical CLIMBING_TRUNK", sawClimbing)
    assertTrue("Unified caterpillar must reach canopy and crawl in ATTACKING_TREE", sawCanopyAttack)
    assertTrue("Canopy caterpillar must deal damage during its ~5s crawl", sawDamageOnCanopy)
    assertTrue("Canopy caterpillar must transition to COCOONING after ~5s", sawCocoon)
    assertTrue("Cocoon phase should last around ~20s (ticks=$cocoonTicks)", cocoonTicks in 190..210)
    assertTrue("Cocoon must hatch into a Butterfly and remove the caterpillar", hatchedButterflyPos != null)
    assertTrue("Caterpillar must be removed upon hatching", state.creatures.none { it.uid == wormUid })
  }

  @Test
  fun antsBurrowWithDirtBurstFiveFormNestAndGreenWoodpeckerBlocksFiftyPercent() {
    var uidSeq = 9000L
    val nextUid = { ++uidSeq }
    val rng = Random(5151)

    // With tamed Green Woodpecker active, send 10 ants -> 5 blocked (50%), 5 burrow -> 1 Ant Nest forms!
    val tenAnts = (0 until 10).map { i ->
      com.example.model.EcosystemCreature(
        uid = nextUid(),
        kind = com.example.model.EcosystemCreatureKind.ANT,
        depthLane = DepthLane.TREE_LEVEL,
        normX = 0.30f + i * 0.01f,
        normY = DepthLane.TREE_LEVEL.groundY,
        facingRight = true,
        behavior = com.example.model.CreatureBehaviorState.APPROACHING_TREE,
        isLeftSideOfTree = true,
      )
    }
    var state = com.example.model.EcosystemState(
      creatures = tenAnts,
      groundSpawnCooldownSec = 999f,
      eggSpawnCooldownSec = 999f,
      woodpeckerCooldownSec = 999f,
      eagleCooldownSec = 999f,
      trunkBeastCooldownSec = 999f,
      sparrowCooldownSec = 999f,
    )

    var burrowedEvents = 0
    var woodpeckerPeckPulses = 0
    repeat(80) { // 8 seconds
      val res = com.example.model.EcosystemEngine.step(
        current = state,
        treeLevel = 10,
        treeStage = TreeStage.WOODY_MATURE,
        activeBugs = emptyList(),
        dt = 0.1f,
        isDuelActive = false,
        cameraZoom = 1.2f,
        hasTamedGreenWoodpecker = true,
        random = rng,
        nextUid = nextUid,
      )
      burrowedEvents += res.antBurrowedAt.size
      if (res.playWoodpeckerKnock) woodpeckerPeckPulses++
      state = res.state
    }

    assertEquals("Tamed green woodpecker must block 50% of 10 incoming ants, allowing 5 to burrow", 5, burrowedEvents)
    assertTrue("Tamed green woodpecker must visibly peck when blocking ants", woodpeckerPeckPulses >= 1)
    assertTrue("5 burrowed ants must form an Ant Nest at Lv 10+", com.example.model.EcosystemEngine.hasActiveAntNest(state))
    assertTrue("All 10 incoming ants should be resolved (blocked or burrowed)", state.creatures.none { it.kind == com.example.model.EcosystemCreatureKind.ANT })
  }

  @Test
  fun tamedFrogScoringRulesExcludeBeesScaleByLevelAndThrottleNonInsectThreatsAtLodZoom() {
    // 1. Frogs NEVER catch honey bees (HONEY_BEE), perched bugs, or trunk bugs
    val bee = ActiveBug(uid = 1L, species = SpeciesId.HONEY_BEE, normX = 0.5f, normY = 0.7f, vx = 0f, vy = 0f)
    val butterfly = ActiveBug(uid = 2L, species = SpeciesId.BUTTERFLY, normX = 0.5f, normY = 0.7f, vx = 0f, vy = 0f)
    val perchedBug = ActiveBug(uid = 3L, species = SpeciesId.LADYBUG, normX = 0.5f, normY = 0.5f, vx = 0f, vy = 0f, isPerchedOnTree = true)
    assertFalse("Frogs must NEVER catch honey bees", com.example.model.FrogDuelRules.isFrogCatchableBug(bee))
    assertTrue("Frogs must catch non-bee flying/meadow bugs", com.example.model.FrogDuelRules.isFrogCatchableBug(butterfly))
    assertFalse("Frogs must not catch bugs still perched on the tree until player shakes", com.example.model.FrogDuelRules.isFrogCatchableBug(perchedBug))

    // 2. Bugs required per generated number scales up monotonically with tree level
    val lv5Req = com.example.model.FrogDuelRules.frogCatchesPerNumberForLevel(5)
    val lv9Req = com.example.model.FrogDuelRules.frogCatchesPerNumberForLevel(9)
    val lv11Req = com.example.model.FrogDuelRules.frogCatchesPerNumberForLevel(11)
    val lv13Req = com.example.model.FrogDuelRules.frogCatchesPerNumberForLevel(13)
    val lv15Req = com.example.model.FrogDuelRules.frogCatchesPerNumberForLevel(15)
    assertEquals(1, lv5Req)
    assertTrue("Higher tree levels require more bug catches per number", lv5Req < lv9Req && lv9Req < lv11Req && lv11Req < lv13Req && lv13Req < lv15Req)

    // 3. Shooing a non-insect animal returns its position and kind so ViewModel pops out a Number Token
    val boar = com.example.model.EcosystemCreature(
      uid = 44L,
      kind = com.example.model.EcosystemCreatureKind.WILD_BOAR,
      depthLane = DepthLane.TREE_LEVEL,
      normX = 0.42f,
      normY = DepthLane.TREE_LEVEL.groundY,
      behavior = com.example.model.CreatureBehaviorState.ATTACKING_TREE,
    )
    val tapBoar = com.example.model.EcosystemEngine.onTapCreature(
      com.example.model.EcosystemState(creatures = listOf(boar)),
      uid = 44L,
      cameraZoom = 1.2f,
    )
    assertTrue(tapBoar.handled)
    assertEquals(com.example.model.EcosystemCreatureKind.WILD_BOAR, tapBoar.shooedKind)
    assertTrue(tapBoar.shooedCreaturePos != null)

    // 4. At LOD zoom (<= 1.20f), simultaneous non-insect threats are throttled to <= MAX_NON_INSECT_ANIMALS_AT_LOD_ZOOM (2)
    var uidSeq = 9500L
    val nextUid = { ++uidSeq }
    val rng = Random(1337)
    var throttledState = com.example.model.EcosystemState(
      creatures = listOf(
        com.example.model.EcosystemCreature(
          uid = nextUid(),
          kind = com.example.model.EcosystemCreatureKind.WILD_BOAR,
          depthLane = DepthLane.TREE_LEVEL,
          normX = 0.43f,
          normY = DepthLane.TREE_LEVEL.groundY,
          behavior = com.example.model.CreatureBehaviorState.ATTACKING_TREE,
        ),
        com.example.model.EcosystemCreature(
          uid = nextUid(),
          kind = com.example.model.EcosystemCreatureKind.BEAVER,
          depthLane = DepthLane.TREE_LEVEL,
          normX = 0.57f,
          normY = DepthLane.TREE_LEVEL.groundY,
          behavior = com.example.model.CreatureBehaviorState.ATTACKING_TREE,
        ),
      ),
      woodpeckerCooldownSec = 0f,
      trunkBeastCooldownSec = 0f,
      giraffeCooldownSec = 0f,
      elephantCooldownSec = 0f,
      groundSpawnCooldownSec = 99f,
      eggSpawnCooldownSec = 99f,
      sparrowCooldownSec = 99f,
    )
    repeat(10) {
      throttledState = com.example.model.EcosystemEngine.step(
        current = throttledState,
        treeLevel = 14,
        treeStage = TreeStage.GIANT_GREAT,
        activeBugs = emptyList(),
        dt = 0.1f,
        isDuelActive = false,
        cameraZoom = 0.65f,
        groundNumberCount = 2,
        random = rng,
        nextUid = nextUid,
      ).state
    }
    val nonInsectCount = throttledState.creatures.count { com.example.model.EcosystemEngine.isNonInsectThreat(it.kind) }
    assertTrue(
      "Simultaneous non-insect animals at LOD zoom must be throttled to <= ${com.example.model.EcosystemEngine.MAX_NON_INSECT_ANIMALS_AT_LOD_ZOOM} (saw $nonInsectCount)",
      nonInsectCount <= com.example.model.EcosystemEngine.MAX_NON_INSECT_ANIMALS_AT_LOD_ZOOM,
    )
  }

  @Test
  fun letterDropPlannerPrioritizesTargetAnimalNameLettersAndRespects10PercentBugChance() {
    assertEquals(0.10f, com.example.model.LetterDropPlanner.BUG_SWAT_LETTER_DROP_CHANCE, 0.0001f)
    val rng = Random(2026)

    // 1. When target is ẾCH (Ê, C, H) and player has 0 letters, >= 58% of 1000 drops should be from {Ê, C, H}
    val frogLetters = setOf("Ê", "C", "H")
    var frogHits = 0
    val alphabetSet = KnowledgeCatalog.vietnameseAlphabet29.toSet()
    repeat(1000) {
      val ch = com.example.model.LetterDropPlanner.pickWeightedLetter(
        treeLevel = 7,
        tamedAnimalIds = emptySet(),
        letterCounts = emptyMap(),
        random = rng,
      )
      assertTrue("Dropped letter $ch must belong to 29-letter Vietnamese alphabet", ch in alphabetSet)
      if (ch in frogLetters) frogHits++
    }
    assertTrue("Target animal letters must have high drop rate (saw $frogHits / 1000)", frogHits >= 580)

    // 2. When player already owns Ê & C (missing only H), missing letter H should dominate (>= 55%)
    var missingHits = 0
    repeat(1000) {
      val ch = com.example.model.LetterDropPlanner.pickWeightedLetter(
        treeLevel = 7,
        tamedAnimalIds = emptySet(),
        letterCounts = mapOf("Ê" to 1, "C" to 1),
        random = rng,
      )
      if (ch == "H") missingHits++
    }
    assertTrue("Last missing letter of priority animal should have high drop rate (saw $missingHits / 1000)", missingHits >= 550)
  }

  @Test
  fun tamingCatalogUnlocksAtLevel7MatchesSlotsTracksDuplicatesAndEncodesLetterBag() {
    assertFalse("Taming must stay locked below Lv 7", com.example.model.TamingCatalog.isTamingUnlocked(6))
    assertTrue("Taming must unlock at Lv 7", com.example.model.TamingCatalog.isTamingUnlocked(7))

    val alphabetSet = KnowledgeCatalog.vietnameseAlphabet29.toSet()
    com.example.model.TamingCatalog.allAnimals.forEach { animal ->
      assertTrue("Animal ${animal.id} must require at least 2 letters", animal.requiredLetters.size >= 2)
      animal.requiredLetters.forEach { ch ->
        assertTrue("Letter $ch of ${animal.id} must be in vietnameseAlphabet29", ch in alphabetSet)
      }
    }

    // Slot matching & tray accounting for GÕ KIẾN (G-O-K-I-Ê-N)
    val woodpecker = com.example.model.TamingCatalog.byId("tame_woodpecker")!!
    val bag = mapOf("G" to 2, "O" to 1, "K" to 1, "I" to 1, "Ê" to 1, "N" to 1, "A" to 1)
    assertTrue(com.example.model.TamingCatalog.canCompleteTaming(woodpecker, bag))

    val slots = MutableList<String?>(woodpecker.requiredLetters.size) { null }
    val gIdx = com.example.model.TamingCatalog.findNextEmptySlotForLetter(woodpecker, slots, "G")
    assertEquals(0, gIdx)
    slots[gIdx] = "G"
    // Wrong letter 'A' returns -1
    assertEquals(-1, com.example.model.TamingCatalog.findNextEmptySlotForLetter(woodpecker, slots, "A"))
    // Tray decrements G from 2 -> 1 while placed in slot 0
    val tray = com.example.model.TamingCatalog.availableTrayLetters(bag, slots)
    assertEquals(1, tray["G"])
    assertEquals(1, tray["A"])

    // Lossless encoding/decoding of letter bag counts
    val encoded = com.example.model.TamingCatalog.encodeLetterCounts(bag)
    val decoded = com.example.model.TamingCatalog.decodeLetterCounts(encoded)
    assertEquals(bag, decoded)
  }

  @Test
  fun rebirthConvertsAllActiveTamedAnimalsToNameLettersAndPrioritizesRecallAtLevel7() {
    // Player had 2 tamed frogs, tamed Green Woodpecker, and a high-level Kitten (unlockAtLevel = 12)
    val (storedIds, returnedLetters) = com.example.model.TamingCatalog.collectLettersForRebirth(
      activeTamedAnimalIds = setOf("tame_frog", "tame_kitten"),
      activeTamedFrogCount = 2,
      hasActiveGreenWoodpecker = true,
    )

    assertEquals(setOf("tame_frog", "tame_woodpecker", "tame_kitten"), storedIds)
    // 2x ẾCH (Ê,C,H) + 1x GÕ KIẾN (G,O,K,I,Ê,N) + 1x MÈO (M,E,O) = 6 + 6 + 3 = 15 letters
    assertEquals(15, returnedLetters.size)
    assertEquals(3, returnedLetters.count { it == "Ê" })
    assertEquals(2, returnedLetters.count { it == "C" })
    assertEquals(2, returnedLetters.count { it == "H" })
    assertEquals(2, returnedLetters.count { it == "O" })
    assertTrue("Returned letters must include M for MÈO", "M" in returnedLetters)

    // Upon reaching Level 7 again, even high-level stored animal (tame_kitten, Lv 12) is immediately available & prioritized!
    val candidatesAtLv7 = com.example.model.TamingCatalog.availableUntamedAnimals(
      treeLevel = 7,
      tamedIds = emptySet(),
      storedTamedIds = setOf("tame_kitten"),
    )
    assertEquals("Stored old friend must appear first at Level 7", "tame_kitten", candidatesAtLv7.first().id)
    assertEquals(
      "tame_kitten",
      com.example.model.TamingCatalog.suggestedTarget(
        treeLevel = 7,
        tamedIds = emptySet(),
        storedTamedIds = setOf("tame_kitten"),
      )?.id,
    )
  }

  @Test
  fun frogEvolutionStartsAsSmallFrogAndEvolvesToLargeFrogAfterEatingEnoughBugs() {
    val threshold = com.example.model.AnimalEvolutionCatalog.FROG_BUGS_TO_EVOLVE
    assertTrue("Threshold must be positive", threshold > 0)

    // Newly tamed frog starts at tier 0 (Ếch con / SMALL_FROG)
    assertFalse(com.example.model.AnimalEvolutionCatalog.isFrogEvolved(0))
    assertFalse(com.example.model.AnimalEvolutionCatalog.isFrogEvolved(threshold - 1))
    val initialTier = com.example.model.AnimalEvolutionCatalog.currentTierFor("tame_frog", 0)
    assertEquals(SpeciesId.SMALL_FROG, initialTier?.species)
    assertEquals("Ếch con", initialTier?.titleVi)
    val nextTier = com.example.model.AnimalEvolutionCatalog.nextTierFor("tame_frog", 0)
    assertEquals(SpeciesId.LARGE_FROG, nextTier?.species)
    assertEquals("Ếch cụ", nextTier?.titleVi)

    // After eating enough bugs, evolves to tier 1 (Ếch cụ / LARGE_FROG)
    assertTrue(com.example.model.AnimalEvolutionCatalog.isFrogEvolved(threshold))
    assertTrue(com.example.model.AnimalEvolutionCatalog.isFrogEvolved(threshold + 5))
    val evolvedTier = com.example.model.AnimalEvolutionCatalog.currentTierFor("tame_frog", threshold)
    assertEquals(SpeciesId.LARGE_FROG, evolvedTier?.species)
    assertEquals("Ếch cụ", evolvedTier?.titleVi)
    assertEquals(null, com.example.model.AnimalEvolutionCatalog.nextTierFor("tame_frog", threshold))

    // Lossless encoding/decoding of per-frog eaten counts for persistence across rebirth & restart
    val eatenList = listOf(0, 5, threshold, 20)
    val encoded = com.example.model.TamingCatalog.encodeIntList(eatenList)
    assertEquals(eatenList, com.example.model.TamingCatalog.decodeIntList(encoded))
    assertEquals(emptyList<Int>(), com.example.model.TamingCatalog.decodeIntList(""))
  }

  @Test
  fun postRainLargeFrogUnlocksAtLevel8AndNightOwlUnlocksAtLevel7() {
    // 1. Post-rain frogs: Lv 1..7 only Small Frog; Lv 8+ unlocks Large Frog alongside Small Frog
    for (lvl in 1..7) {
      assertFalse(
        "Large wild frog must NOT spawn after rain at Lv $lvl",
        com.example.model.FrogDuelRules.isLargeWildFrogUnlockedForLevel(lvl),
      )
    }
    for (lvl in 8..16) {
      assertTrue(
        "Large wild frog MUST spawn alongside Small Frog after rain at Lv $lvl",
        com.example.model.FrogDuelRules.isLargeWildFrogUnlockedForLevel(lvl),
      )
    }

    // 2. Night Owl: perches only on trees at Level 7+
    for (lvl in 1..6) {
      assertFalse(
        "Night Owl must NOT perch on tree at Lv $lvl",
        com.example.model.EcosystemEngine.isNightOwlUnlockedForLevel(lvl),
      )
    }
    for (lvl in 7..16) {
      assertTrue(
        "Night Owl MUST be allowed to perch on tree at Lv $lvl",
        com.example.model.EcosystemEngine.isNightOwlUnlockedForLevel(lvl),
      )
    }
  }

  @Test
  fun tamedFrogCanBeDraggedWithoutPhysicsInterferenceAndHopsAwayOnTap() {
    val draggedFrog = ActiveFrog(
      uid = 501L,
      isLarge = false,
      isTamed = true,
      isDragging = true,
      normX = 0.35f,
      normY = 0.55f,
      depthLane = DepthLane.FOREGROUND,
      hopCooldownSec = 0f,
    )
    // Dragged frog stays pinned where user's finger holds it (stepFrogs does not launch hops or move it)
    val stepped = com.example.model.FrogMotionEngine.stepFrogs(
      frogs = listOf(draggedFrog),
      dt = 0.5f,
      stage = TreeStage.WOODY_MATURE,
      random = Random(42),
    )
    assertEquals(1, stepped.size)
    assertEquals(0.35f, stepped.first().normX, 0.0001f)
    assertEquals(0.55f, stepped.first().normY, 0.0001f)
    assertFalse("Dragged frog must not autonomously start hopping", stepped.first().isHopping)

    // Dragged frog does not knock away ground tokens underneath while lifted
    val tokenUnderFrog = com.example.model.DroppedToken(
      uid = 601L,
      isNumber = true,
      numberValue = 3,
      normX = 0.35f,
      normY = DepthLane.FOREGROUND.groundY,
      depthLane = DepthLane.FOREGROUND,
      isSettled = true,
    )
    val collision = com.example.model.FrogMotionEngine.resolveSameLayerCollisions(
      frogs = listOf(draggedFrog),
      tokens = listOf(tokenUnderFrog),
      seeds = emptyList(),
      bags = emptyList(),
      nowMs = 10_000L,
    )
    assertFalse("Dragged frog must not collide with ground tokens", collision.hadCollision)

    // Tapping a settled tamed frog launches an immediate hop to a different spot
    val settledFrog = draggedFrog.copy(isDragging = false, normY = DepthLane.FOREGROUND.groundY)
    val hopped = com.example.model.FrogMotionEngine.launchRandomHop(
      frog = settledFrog,
      stage = TreeStage.WOODY_MATURE,
      random = Random(99),
      otherFrogs = emptyList(),
      cameraZoom = 1.6f,
    )
    assertTrue("Tapping tamed frog must launch a hop immediately", hopped.isHopping)
    assertTrue(
      "Hop target must move frog to a different position",
      kotlin.math.abs(hopped.hopTargetX - settledFrog.normX) > 0.05f || hopped.depthLane != settledFrog.depthLane,
    )
  }

  @Test
  fun tamedFrogCanBeSummonedRepeatedlyUpToCapAndAlwaysStartsAsSmallFrog() {
    val maxFrogs = com.example.model.FrogDuelRules.MAX_TAMED_FROGS
    assertTrue(com.example.model.TamingCatalog.isRepeatableAnimal("tame_frog"))
    assertFalse(com.example.model.TamingCatalog.isRepeatableAnimal("tame_woodpecker"))

    // Already tamed 1 frog -> tame_frog remains available alongside untamed animals (and prioritized after untamed animals)
    val atLv8WithOneFrog = com.example.model.TamingCatalog.availableUntamedAnimals(
      treeLevel = 8,
      tamedIds = setOf("tame_frog"),
      storedTamedIds = emptySet(),
      tamedFrogCount = 1,
    )
    assertTrue("tame_frog must remain callable while below MAX_TAMED_FROGS", atLv8WithOneFrog.any { it.id == "tame_frog" })
    assertEquals("Untamed Woodpecker should be suggested before repeating frog", "tame_woodpecker", atLv8WithOneFrog.first().id)

    // Once all other animals at Lv 7 (woodpecker, rabbit, squirrel) are tamed, tame_frog is suggested again until reaching MAX_TAMED_FROGS
    val lv7AllTamed = setOf("tame_frog", "tame_woodpecker", "tame_rabbit", "tame_squirrel")
    val atLv7Repeat = com.example.model.TamingCatalog.suggestedTarget(
      treeLevel = 7,
      tamedIds = lv7AllTamed,
      storedTamedIds = emptySet(),
      tamedFrogCount = 2,
    )
    assertEquals("tame_frog", atLv7Repeat?.id)

    // Reaching MAX_TAMED_FROGS stops offering tame_frog
    val atCap = com.example.model.TamingCatalog.availableUntamedAnimals(
      treeLevel = 7,
      tamedIds = lv7AllTamed,
      storedTamedIds = emptySet(),
      tamedFrogCount = maxFrogs,
    )
    assertFalse("tame_frog must NOT be offered once tamedFrogCount == MAX_TAMED_FROGS", atCap.any { it.id == "tame_frog" })

    // Every newly summoned or post-rebirth recalled frog starts at bugsEaten = 0 (Ếch con, NOT Ếch cụ)
    assertFalse(com.example.model.AnimalEvolutionCatalog.isFrogEvolved(0))
  }

  @Test
  fun inchwormAntSnailDropNoNumbersSpawnStrictlyOneAtATimeAnd10NumberCapMakesAnimalsLeave() {
    // 1. Inchworm, Ant, Snail, and Eagle NEVER drop numbers when shooed; larger animals DO
    assertFalse(com.example.model.EcosystemEngine.dropsNumberWhenShooed(com.example.model.EcosystemCreatureKind.INCHWORM))
    assertFalse(com.example.model.EcosystemEngine.dropsNumberWhenShooed(com.example.model.EcosystemCreatureKind.ANT))
    assertFalse(com.example.model.EcosystemEngine.dropsNumberWhenShooed(com.example.model.EcosystemCreatureKind.SNAIL))
    assertFalse(com.example.model.EcosystemEngine.dropsNumberWhenShooed(com.example.model.EcosystemCreatureKind.EAGLE))
    assertTrue(com.example.model.EcosystemEngine.dropsNumberWhenShooed(com.example.model.EcosystemCreatureKind.WOODPECKER))
    assertTrue(com.example.model.EcosystemEngine.dropsNumberWhenShooed(com.example.model.EcosystemCreatureKind.WILD_BOAR))
    assertTrue(com.example.model.EcosystemEngine.dropsNumberWhenShooed(com.example.model.EcosystemCreatureKind.BEAVER))
    assertTrue(com.example.model.EcosystemEngine.dropsNumberWhenShooed(com.example.model.EcosystemCreatureKind.FOREST_BEAR))

    // 2. Inchworm, Ant, Snail NEVER appear simultaneously — strictly 1 at a time in frame (including Butterfly Eggs hatching)
    var uidSeq = 12_000L
    val nextUid = { ++uidSeq }
    val rng = Random(7777)
    val oneAnt = com.example.model.EcosystemCreature(
      uid = nextUid(),
      kind = com.example.model.EcosystemCreatureKind.ANT,
      depthLane = DepthLane.TREE_LEVEL,
      normX = 0.14f,
      normY = DepthLane.TREE_LEVEL.groundY,
      facingRight = true,
      behavior = com.example.model.CreatureBehaviorState.APPROACHING_TREE,
      isLeftSideOfTree = true,
    )
    val readyEggs = com.example.model.TreeNest(
      uid = nextUid(),
      kind = com.example.model.TreeNestKind.BUTTERFLY_EGGS,
      normX = 0.52f,
      normY = 0.44f,
      actionTimerSec = 0.05f,
    )
    var oneAtATimeState = com.example.model.EcosystemState(
      creatures = listOf(oneAnt),
      nests = listOf(readyEggs),
      groundSpawnCooldownSec = 0f,
      eggSpawnCooldownSec = 99f,
      woodpeckerCooldownSec = 99f,
      trunkBeastCooldownSec = 99f,
      sparrowCooldownSec = 99f,
    )
    repeat(12) {
      oneAtATimeState = com.example.model.EcosystemEngine.step(
        current = oneAtATimeState,
        treeLevel = 3,
        treeStage = TreeStage.SEEDLING,
        activeBugs = emptyList(),
        dt = 0.1f,
        isDuelActive = false,
        cameraZoom = 3.5f,
        groundNumberCount = 0,
        random = rng,
        nextUid = nextUid,
      ).state
      val smallPestCount = oneAtATimeState.creatures.count { it.kind in com.example.model.EcosystemEngine.SMALL_GROUND_PEST_KINDS }
      assertTrue(
        "Inchworm, Ant, and Snail must never appear simultaneously (saw $smallPestCount)",
        smallPestCount <= 1,
      )
    }

    // 3. Max 10 numbers on screen: active number-dropping animals leave (FLEEING) and no new ones spawn
    val boar = com.example.model.EcosystemCreature(
      uid = nextUid(),
      kind = com.example.model.EcosystemCreatureKind.WILD_BOAR,
      depthLane = DepthLane.TREE_LEVEL,
      normX = 0.42f,
      normY = DepthLane.TREE_LEVEL.groundY,
      behavior = com.example.model.CreatureBehaviorState.ATTACKING_TREE,
    )
    val woodpecker = com.example.model.EcosystemCreature(
      uid = nextUid(),
      kind = com.example.model.EcosystemCreatureKind.WOODPECKER,
      depthLane = DepthLane.TREE_LEVEL,
      normX = 0.56f,
      normY = 0.55f,
      behavior = com.example.model.CreatureBehaviorState.ATTACKING_TREE,
    )
    val fullNumbersState = com.example.model.EcosystemState(
      creatures = listOf(boar, woodpecker),
      groundSpawnCooldownSec = 99f,
      eggSpawnCooldownSec = 99f,
      woodpeckerCooldownSec = 0f,
      trunkBeastCooldownSec = 0f,
      giraffeCooldownSec = 0f,
      elephantCooldownSec = 0f,
      sparrowCooldownSec = 99f,
    )
    val cappedStep = com.example.model.EcosystemEngine.step(
      current = fullNumbersState,
      treeLevel = 14,
      treeStage = TreeStage.GIANT_GREAT,
      activeBugs = emptyList(),
      dt = 0.1f,
      isDuelActive = false,
      cameraZoom = 0.65f,
      groundNumberCount = com.example.model.FrogDuelRules.MAX_GROUND_NUMBERS,
      random = rng,
      nextUid = nextUid,
    ).state
    assertEquals(10, com.example.model.FrogDuelRules.MAX_GROUND_NUMBERS)
    assertTrue(
      "All active number-generating animals must start FLEEING when 10 numbers are on screen",
      cappedStep.creatures.all { it.behavior == com.example.model.CreatureBehaviorState.FLEEING },
    )
    assertEquals(
      "No new number-generating animals should spawn while 10 numbers are on screen",
      2,
      cappedStep.creatures.size,
    )
  }

  @Test
  fun worldPauseEngineFreezesImmediatelyAndHoldsExactOneSecondGraceAfterClosingOverlay() {
    var pause = com.example.model.WorldPauseState()
    assertFalse(pause.isSimulationFrozen)

    // Opening any overlay freezes simulation immediately
    pause = com.example.model.WorldPauseEngine.onOverlayPausedChanged(pause, true)
    assertTrue(pause.isOverlayPaused)
    assertTrue(pause.isSimulationFrozen)

    // Stepping while overlay remains open keeps simulation frozen indefinitely
    pause = com.example.model.WorldPauseEngine.step(pause, 3.0f)
    assertTrue(pause.isSimulationFrozen)

    // Closing last overlay arms exact 1.0s resume grace period
    pause = com.example.model.WorldPauseEngine.onOverlayPausedChanged(pause, false)
    assertFalse(pause.isOverlayPaused)
    assertEquals(com.example.model.WorldPauseEngine.RESUME_GRACE_SEC, pause.resumeGraceRemainingSec, 0.0001f)
    assertTrue("Simulation must remain frozen during 1.0s resume grace", pause.isSimulationFrozen)

    // Halfway through grace (0.5s): still frozen
    pause = com.example.model.WorldPauseEngine.step(pause, 0.5f)
    assertTrue(pause.isSimulationFrozen)
    assertEquals(0.5f, pause.resumeGraceRemainingSec, 0.001f)

    // Remaining 0.5s elapses: unfreezes cleanly
    pause = com.example.model.WorldPauseEngine.step(pause, 0.5f)
    assertFalse("Simulation must resume after 1.0s grace", pause.isSimulationFrozen)
    assertEquals(0f, pause.resumeGraceRemainingSec, 0.0001f)

    // Re-opening resets grace cleanly
    pause = com.example.model.WorldPauseEngine.onOverlayPausedChanged(pause, true)
    assertTrue(pause.isSimulationFrozen)
    assertEquals(0f, pause.resumeGraceRemainingSec, 0.0001f)
  }

  @Test
  fun tamingGridEntriesDistinguishReadyFullColorVsGrayMaskedAndFormatMissingLettersHint() {
    // Give enough letters for ẾCH (Ê, C, H) and SÓC (S, O, C), but NOT MÈO (M, E, O -> missing M, E)
    val letters = mapOf("Ê" to 1, "C" to 1, "H" to 1, "S" to 1, "O" to 1)
    val entries = com.example.model.TamingCatalog.buildGridEntries(
      tamedIds = emptySet(),
      storedTamedIds = setOf("tame_rabbit"), // stored old friend should still show ready for instant recall!
      letterCounts = letters,
      tamedFrogCount = 0,
    )

    val frogEntry = entries.first { it.animal.id == "tame_frog" }
    val squirrelEntry = entries.first { it.animal.id == "tame_squirrel" }
    val rabbitEntry = entries.first { it.animal.id == "tame_rabbit" }
    val catEntry = entries.first { it.animal.id == "tame_kitten" } // M, E, O -> missing M, E

    assertTrue("Ếch has all letters Ê, C, H -> ready full color", frogEntry.isReadyToSummon)
    assertTrue("Sóc has all letters S, O, C -> ready full color", squirrelEntry.isReadyToSummon)
    assertTrue("Thỏ is stored old friend -> ready for recall", rabbitEntry.isReadyToSummon && rabbitEntry.isStoredRecall)
    assertFalse("Mèo lacks M, E -> gray masked", catEntry.isReadyToSummon)
    assertEquals(listOf("M", "E"), catEntry.missingLetters)

    val hint = com.example.model.TamingCatalog.formatMissingLettersHint(catEntry.animal, letters)
    assertTrue("Missing hint must name animal and missing letters: $hint", hint.contains("Mèo") && hint.contains("M") && hint.contains("E"))
  }

  @Test
  fun squirrelEngineEnforcesLv7UnlockFourTapAngryDuelScrambleWinRuleAndCanopyHelperCycle() {
    // 1. Wild Squirrel unlocks strictly at Level 7+
    assertFalse(com.example.model.SquirrelEngine.isWildSquirrelUnlockedForLevel(6))
    assertTrue(com.example.model.SquirrelEngine.isWildSquirrelUnlockedForLevel(7))
    assertTrue(com.example.model.SquirrelEngine.isWildSquirrelUnlockedForLevel(12))

    // 2. >3 consecutive taps (4th tap) triggers Angry Minigame; 1..3 do not
    var sq = com.example.model.SquirrelEngine.spawnWildSquirrel(uid = 1L, fromLeft = true)
    repeat(3) { idx ->
      val tap = com.example.model.SquirrelEngine.onTapWildSquirrel(sq)
      assertFalse("Tap ${idx + 1} must NOT trigger angry duel yet", tap.triggeredAngryDuel)
      sq = tap.squirrel
    }
    val fourthTap = com.example.model.SquirrelEngine.onTapWildSquirrel(sq)
    assertTrue("4th consecutive tap (>3) must trigger Angry Squirrel Minigame", fourthTap.triggeredAngryDuel)
    assertTrue(fourthTap.squirrel.isAngry)
    assertEquals(com.example.model.SquirrelBehavior.ANGRY_HUNTING, fourthTap.squirrel.behavior)

    // 3. Scramble moves settled meadow numbers around
    val meadowNumbers = (1..6).map { num ->
      com.example.model.DroppedToken(
        uid = 500L + num,
        isNumber = true,
        numberValue = num,
        normX = 0.14f + num * 0.11f,
        normY = DepthLane.FOREGROUND.groundY,
        depthLane = DepthLane.FOREGROUND,
        isSettled = true,
      )
    }
    val (scrambled, didScramble) = com.example.model.SquirrelEngine.scrambleMeadowNumbers(
      tokens = meadowNumbers,
      stage = TreeStage.WOODY_MATURE,
      random = Random(2027),
    )
    assertTrue(didScramble)
    assertEquals(meadowNumbers.size, scrambled.size)
    assertTrue(
      "At least some numbers should shift X/lane when squirrel scrambles the meadow",
      meadowNumbers.indices.any { i -> abs(meadowNumbers[i].normX - scrambled[i].normX) > 0.02f },
    )

    // 4. 5-round win condition: player needs at least 3/5
    assertTrue(com.example.model.SquirrelEngine.didPlayerWinDuel(playerScore = 3, squirrelScore = 2))
    assertTrue(com.example.model.SquirrelEngine.didPlayerWinDuel(playerScore = 5, squirrelScore = 0))
    assertFalse(com.example.model.SquirrelEngine.didPlayerWinDuel(playerScore = 2, squirrelScore = 3))
    assertFalse(com.example.model.SquirrelEngine.didPlayerWinDuel(playerScore = 3, squirrelScore = 1)) // only 4 rounds finished

    // 5. Wild squirrel spawns & roams playfully even with 0 numbers on the grass, with 30s..120s steal timer
    var wildUid = 8000L
    val emptyGrassStep = com.example.model.SquirrelEngine.stepWildSquirrel(
      current = null,
      duel = com.example.model.SquirrelDuelState(),
      tokens = emptyList(),
      treeLevel = 7,
      treeStage = TreeStage.WOODY_MATURE,
      cameraZoom = 1.65f,
      isTreeDead = false,
      isRebirthingTree = false,
      isFrogDuelActive = false,
      spawnCooldownSec = 0.01f,
      dt = 0.05f,
      nextUid = { ++wildUid },
      random = Random(123),
    )
    val spawnedOnEmptyGrass = emptyGrassStep.squirrel
    assertTrue("Wild squirrel must spawn and hop around even when 0 numbers exist", spawnedOnEmptyGrass != null)
    assertTrue(
      "Default steal timer must be between 30s and 120s (2 minutes), got ${spawnedOnEmptyGrass!!.stealTimerSec}",
      spawnedOnEmptyGrass.stealTimerSec in com.example.model.SquirrelEngine.WILD_STEAL_MIN_SEC..com.example.model.SquirrelEngine.WILD_STEAL_MAX_SEC,
    )

    // 6. Squirrel isotropic hop kinematics: (0.105, 0.085, 0.070, 0.055) / aspectRatio, peak = 0.58 * step and < small frog peak, crisp 4-frame durations 0.15..0.21s
    val aspect16x9 = com.example.model.TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT
    assertEquals(0.105f / aspect16x9, com.example.model.SquirrelEngine.squirrelStepForLane(DepthLane.FOREGROUND, aspect16x9), 0.0001f)
    assertEquals(0.085f / aspect16x9, com.example.model.SquirrelEngine.squirrelStepForLane(DepthLane.TREE_LEVEL, aspect16x9), 0.0001f)
    assertEquals(0.070f / aspect16x9, com.example.model.SquirrelEngine.squirrelStepForLane(DepthLane.BACK, aspect16x9), 0.0001f)
    assertEquals(0.055f / aspect16x9, com.example.model.SquirrelEngine.squirrelStepForLane(DepthLane.FAR_BACK, aspect16x9), 0.0001f)
    assertEquals(0.20f, com.example.model.SquirrelEngine.minSquirrelX(DepthLane.FOREGROUND), 0.0001f)
    assertEquals(0.85f, com.example.model.SquirrelEngine.maxSquirrelX(DepthLane.FOREGROUND), 0.0001f)
    assertEquals(0.21f, com.example.model.SquirrelEngine.ROAM_HOP_DURATION_SEC, 0.0001f)
    assertEquals(0.17f, com.example.model.SquirrelEngine.SEEK_HOP_DURATION_SEC, 0.0001f)
    assertEquals(0.14f, com.example.model.SquirrelEngine.EXIT_HOP_DURATION_SEC, 0.0001f)
    assertEquals(0.145f, com.example.model.SquirrelEngine.ANGRY_HOP_DURATION_SEC, 0.0001f)
    assertEquals(0.18f, com.example.model.SquirrelEngine.TAMED_HOP_DURATION_SEC, 0.0001f)
    assertTrue(com.example.model.SquirrelEngine.squirrelHopPeakFor(DepthLane.FOREGROUND) * 360f >= 20f)
    for (lane in listOf(DepthLane.FOREGROUND, DepthLane.TREE_LEVEL, DepthLane.BACK, DepthLane.FAR_BACK)) {
      val smallFrogStep = com.example.model.FrogMotionEngine.smallStepForLane(lane, aspect16x9)
      val smallFrogPeak = com.example.model.FrogMotionEngine.hopPeakFor(lane, com.example.model.FrogHopSize.SMALL)
      val squirrelStep = com.example.model.SquirrelEngine.squirrelStepForLane(lane, aspect16x9)
      val squirrelPeak = com.example.model.SquirrelEngine.squirrelHopPeakFor(lane)
      assertTrue("Squirrel horizontal step ($squirrelStep) on $lane must stay compact <= small frog step ($smallFrogStep)", squirrelStep <= smallFrogStep)
      assertEquals(0.58f * com.example.model.SquirrelEngine.squirrelStepHeightUnits(lane), squirrelPeak, 0.0001f)
      assertTrue(
        "Squirrel hop peak ($squirrelPeak) on $lane must be strictly lower than small frog peak ($smallFrogPeak)",
        squirrelPeak < smallFrogPeak,
      )
    }

    // 7. Wild squirrel roams in multi-hop bursts while stealTimerSec > 0, then steals 1 number & hops off-screen once timer expires
    var wildSq: com.example.model.ActiveSquirrel? = com.example.model.SquirrelEngine.spawnWildSquirrel(
      uid = 99L,
      fromLeft = true,
      stealTimerSec = 2.2f,
      random = Random(42),
    )
    var wildTokens = listOf(
      com.example.model.DroppedToken(
        uid = 900L,
        isNumber = true,
        numberValue = 4,
        normX = 0.72f,
        normY = DepthLane.FOREGROUND.groundY,
        depthLane = DepthLane.FOREGROUND,
        isSettled = true,
      ),
    )
    var sawRoaming = false
    var completedRoamHops = 0
    var prevWasHopping = wildSq?.isHopping ?: false
    var stoleNum: Int? = null
    repeat(320) {
      val step = com.example.model.SquirrelEngine.stepWildSquirrel(
        current = wildSq,
        duel = com.example.model.SquirrelDuelState(),
        tokens = wildTokens,
        treeLevel = 7,
        treeStage = TreeStage.WOODY_MATURE,
        cameraZoom = 1.65f,
        isTreeDead = false,
        isRebirthingTree = false,
        isFrogDuelActive = false,
        spawnCooldownSec = 20f,
        dt = 0.05f,
        nextUid = { ++wildUid },
        random = Random(42),
      )
      val cur = step.squirrel
      if (cur != null && cur.behavior == com.example.model.SquirrelBehavior.ROAMING) {
        sawRoaming = true
        if (prevWasHopping && !cur.isHopping) completedRoamHops++
      }
      prevWasHopping = cur?.isHopping ?: false
      wildSq = cur
      wildTokens = step.tokens
      if (step.stoleNumberValue != null) stoleNum = step.stoleNumberValue
    }
    assertTrue("Wild squirrel must roam in the meadow before stealing", sawRoaming)
    assertTrue("Wild squirrel must perform multiple consecutive roaming hops, got $completedRoamHops", completedRoamHops >= 2)
    assertEquals("Wild squirrel should steal number 4 once its roam timer expires", 4, stoleNum)
    assertTrue("Stolen number must be removed from the grass", wildTokens.isEmpty())
    assertEquals("Wild squirrel should hop off-screen after stealing", null, wildSq)

    // 8. Tamed Squirrel full 5-phase cycle: PEEKING_IN_CANOPY -> CLIMBING_DOWN_TRUNK -> HOPPING_TO_NUMBER (smallest) -> HOPPING_BACK_TO_TRUNK -> CLIMBING_UP_TRUNK -> PEEKING_IN_CANOPY
    var tamed = com.example.model.SquirrelEngine.createTamedSquirrelAtCanopy(
      treeStage = TreeStage.WOODY_MATURE,
      treeLevel = 7,
      initialCooldownSec = 0.1f,
    )
    assertEquals(com.example.model.TamedSquirrelPhase.PEEKING_IN_CANOPY, tamed.phase)

    var tamedTokens = listOf(
      com.example.model.DroppedToken(
        uid = 1001L,
        isNumber = true,
        numberValue = 9,
        normX = 0.80f,
        normY = DepthLane.FOREGROUND.groundY,
        depthLane = DepthLane.FOREGROUND,
        isSettled = true,
      ),
      com.example.model.DroppedToken(
        uid = 1002L,
        isNumber = true,
        numberValue = 2,
        normX = 0.22f,
        normY = DepthLane.FOREGROUND.groundY,
        depthLane = DepthLane.FOREGROUND,
        isSettled = true,
      ),
    )
    val trunkX = TreeGeometryHelper.squirrelTrunkX(TreeStage.WOODY_MATURE, rightSide = true)
    var sawClimbingDown = false
    var sawHoppingToNumber = false
    var sawHoppingBackToTrunk = false
    var sawClimbingUp = false
    var sawAirborneMeadowHop = false
    var trunkHugViolations = 0
    var deliveredNum: Int? = null
    repeat(400) {
      val step = com.example.model.SquirrelEngine.stepTamedSquirrel(
        current = tamed,
        tokens = tamedTokens,
        treeStage = TreeStage.WOODY_MATURE,
        treeLevel = 7,
        isTreeDead = false,
        isRebirthingTree = false,
        isAnyMinigameActive = false,
        dt = 0.05f,
      )
      tamed = step.state
      tamedTokens = step.tokens
      when (tamed.phase) {
        com.example.model.TamedSquirrelPhase.CLIMBING_DOWN_TRUNK -> {
          sawClimbingDown = true
          // Once past the top 25% branch transition, squirrel must hug the trunk bark (never fly diagonally to X=0.22!)
          if (tamed.climbProgress >= 0.26f && abs(tamed.normX - trunkX) > 0.025f) {
            trunkHugViolations++
          }
        }
        com.example.model.TamedSquirrelPhase.HOPPING_TO_NUMBER -> {
          sawHoppingToNumber = true
          if (tamed.isHopping && tamed.normY < tamed.depthLane.groundY - 0.005f) {
            sawAirborneMeadowHop = true
          }
        }
        com.example.model.TamedSquirrelPhase.HOPPING_BACK_TO_TRUNK -> {
          sawHoppingBackToTrunk = true
        }
        com.example.model.TamedSquirrelPhase.CLIMBING_UP_TRUNK -> {
          sawClimbingUp = true
          if (tamed.climbProgress <= 0.72f && abs(tamed.normX - trunkX) > 0.025f) {
            trunkHugViolations++
          }
        }
        com.example.model.TamedSquirrelPhase.PEEKING_IN_CANOPY -> Unit
      }
      if (step.deliveredNumberValue != null && deliveredNum == null) {
        deliveredNum = step.deliveredNumberValue
      }
    }
    assertTrue("Tamed squirrel must climb down along the tree trunk", sawClimbingDown)
    assertTrue("Tamed squirrel must hop across the meadow to the target number", sawHoppingToNumber)
    assertTrue("Tamed squirrel must exhibit a real parabolic hop arc on the grass", sawAirborneMeadowHop)
    assertTrue("Tamed squirrel must hop back to the tree trunk base", sawHoppingBackToTrunk)
    assertTrue("Tamed squirrel must climb back up the tree trunk to the canopy", sawClimbingUp)
    assertEquals("Tamed squirrel must hug trunk bark during trunk climbs instead of flying diagonally", 0, trunkHugViolations)
    assertEquals("Tamed squirrel must pick & deliver the SMALLEST number (2) first!", 2, deliveredNum)
  }

  @Test
  fun angrySquirrelDuelMaintainsFiveNumbersLargestReplenishConfusedRoamingAndProbeEliminationAI() {
    // 1. Target meadow count is 5 numbers; trimming keeps 5 numbers and preserves letters
    assertEquals(5, com.example.model.SquirrelEngine.DUEL_TARGET_MEADOW_NUMBERS)
    val mixedStart = (1..8).map { n ->
      com.example.model.DroppedToken(
        uid = 2000L + n,
        isNumber = true,
        numberValue = n,
        normX = 0.12f + n * 0.09f,
        normY = DepthLane.FOREGROUND.groundY,
        depthLane = DepthLane.FOREGROUND,
        isSettled = true,
      )
    } + com.example.model.DroppedToken(
      uid = 2999L,
      isNumber = false,
      letterChar = "S",
      normX = 0.50f,
      normY = DepthLane.FOREGROUND.groundY,
      depthLane = DepthLane.FOREGROUND,
      isSettled = true,
    )
    val trimmed = com.example.model.SquirrelEngine.trimMeadowNumbersForDuelStart(mixedStart)
    assertEquals("Duel start must trim meadow numbers to 5", 5, trimmed.count { it.isNumber })
    assertEquals("Letter tokens must be preserved", 1, trimmed.count { !it.isNumber })

    // 2. Replenished number is always strictly LARGER than all current numbers on the meadow
    val fiveNumbers = listOf(3, 5, 7, 9, 11).mapIndexed { idx, value ->
      com.example.model.DroppedToken(
        uid = 3000L + idx,
        isNumber = true,
        numberValue = value,
        normX = 0.16f + idx * 0.16f,
        normY = DepthLane.FOREGROUND.groundY,
        depthLane = DepthLane.FOREGROUND,
        isSettled = true,
      )
    }
    val nextLargest = com.example.model.SquirrelEngine.nextLargestDuelNumber(fiveNumbers, Random(77))
    assertTrue("Replenished duel number ($nextLargest) must be strictly larger than max (11)", nextLargest > 11)

    // 3. When the player is dragging the true smallest number (3), angry squirrel roams confusedly and steals NOTHING
    val draggingSmallestTokens = fiveNumbers.map {
      if (it.numberValue == 3) it.copy(isDragging = true) else it
    }
    var angrySq: com.example.model.ActiveSquirrel? = com.example.model.SquirrelEngine.spawnWildSquirrel(
      uid = 4000L,
      fromLeft = true,
      random = Random(99),
    ).copy(
      normX = 0.50f,
      normY = DepthLane.FOREGROUND.groundY,
      isHopping = false,
      isAngry = true,
      behavior = com.example.model.SquirrelBehavior.ANGRY_HUNTING,
      probePauseSec = 0f,
    )
    var duel = com.example.model.SquirrelDuelState(
      isActive = true,
      totalRounds = 5,
      playerScore = 0,
      squirrelScore = 0,
      scrambleCooldownSec = com.example.model.SquirrelEngine.DUEL_SCRAMBLE_INTERVAL_SEC,
    )
    var nextId = 9000L
    var sawConfusedRoam = false
    var stoleWhileDraggingSmallest: Int? = null
    val initialX = angrySq!!.normX
    var maxXDeltaWhileDragging = 0f
    repeat(80) {
      val step = com.example.model.SquirrelEngine.stepWildSquirrel(
        current = angrySq,
        duel = duel,
        tokens = draggingSmallestTokens,
        treeLevel = 8,
        treeStage = TreeStage.WOODY_MATURE,
        cameraZoom = 1.60f,
        isTreeDead = false,
        isRebirthingTree = false,
        isFrogDuelActive = false,
        spawnCooldownSec = 20f,
        dt = 0.05f,
        nextUid = { ++nextId },
        random = Random(101),
      )
      angrySq = step.squirrel
      duel = step.duel
      if (angrySq?.isConfusedRoaming == true) sawConfusedRoam = true
      if (angrySq != null) {
        maxXDeltaWhileDragging = maxOf(maxXDeltaWhileDragging, abs(angrySq!!.normX - initialX))
      }
      if (step.stoleNumberValue != null) stoleWhileDraggingSmallest = step.stoleNumberValue
    }
    assertTrue("Angry squirrel must enter confused roaming while player drags the smallest number", sawConfusedRoam)
    assertTrue("Angry squirrel must keep hopping around the meadow while player drags smallest", maxXDeltaWhileDragging > 0.08f)
    assertEquals("Angry squirrel must NOT steal any other number while player drags the smallest", null, stoleWhileDraggingSmallest)

    // 4. Probe-and-eliminate AI: angry squirrel probes non-smallest numbers first, eliminates them, and ONLY steals when touching the true smallest (3)!
    var probeTokens = fiveNumbers
    var probeSq: com.example.model.ActiveSquirrel? = angrySq!!.copy(
      normX = 0.50f,
      normY = DepthLane.FOREGROUND.groundY,
      depthLane = DepthLane.FOREGROUND,
      hopStartLane = DepthLane.FOREGROUND,
      isHopping = false,
      hopCooldownSec = 0f,
      inspectedTokenUids = emptySet(),
      targetTokenUid = null,
      probePauseSec = 0f,
      isConfusedRoaming = false,
    )
    val probedWrongValues = mutableListOf<Int>()
    var stolenValue: Int? = null
    var requestedReplenishOnSteal = false
    repeat(400) {
      if (stolenValue != null) return@repeat
      val step = com.example.model.SquirrelEngine.stepWildSquirrel(
        current = probeSq,
        duel = duel,
        tokens = probeTokens,
        treeLevel = 8,
        treeStage = TreeStage.WOODY_MATURE,
        cameraZoom = 1.60f,
        isTreeDead = false,
        isRebirthingTree = false,
        isFrogDuelActive = false,
        spawnCooldownSec = 20f,
        dt = 0.05f,
        nextUid = { ++nextId },
        random = Random(2028),
      )
      probeSq = step.squirrel
      duel = step.duel
      probeTokens = step.tokens
      step.probedWrongNumberValue?.let { probedWrongValues += it }
      if (step.stoleNumberValue != null) {
        stolenValue = step.stoleNumberValue
        requestedReplenishOnSteal = step.needsDuelNumberReplenish
      }
    }
    assertTrue(
      "Angry squirrel must probe & eliminate at least 1 non-smallest number before finding the smallest, probed=$probedWrongValues",
      probedWrongValues.isNotEmpty() && probedWrongValues.all { it > 3 },
    )
    assertEquals("Angry squirrel must ONLY steal the true smallest number (3) once it finds it", 3, stolenValue)
    assertTrue("Stealing a number in duel must immediately request replenishing 1 new largest number", requestedReplenishOnSteal)
  }

  @Test
  fun cameraNavEngineRunsSymmetricTwoWayTrajectoriesAcrossAllFourSatellites() {
    val satellites = listOf(
      com.example.model.WorldScene.STREAM_OF_KNOWLEDGE,
      com.example.model.WorldScene.CROSSROADS_OF_KNOWLEDGE,
      com.example.model.WorldScene.SKY_OF_KNOWLEDGE,
      com.example.model.WorldScene.HILL_OF_KNOWLEDGE,
    )
    satellites.forEach { target ->
      // Verify outbound & return durations match exactly
      val outDur = com.example.model.CameraNavEngine.durationMsFor(
        com.example.model.WorldScene.CENTRAL_MEADOW,
        target,
      )
      val backDur = com.example.model.CameraNavEngine.durationMsFor(
        target,
        com.example.model.WorldScene.CENTRAL_MEADOW,
      )
      assertEquals("Symmetric duration for $target", outDur, backDur, 0.001f)
      assertTrue("Duration must be positive for $target", outDur > 0f)

      // Verify exact symmetry at p=0.25 vs return p=0.75
      val out25 = com.example.model.CameraNavEngine.computePose(
        com.example.model.WorldScene.CENTRAL_MEADOW,
        target,
        0.25f,
      )
      val back75 = com.example.model.CameraNavEngine.computePose(
        target,
        com.example.model.WorldScene.CENTRAL_MEADOW,
        0.75f,
      )
      if (target != com.example.model.WorldScene.SKY_OF_KNOWLEDGE) {
        assertEquals("panX symmetry for $target", out25.panX, back75.panX, 0.001f)
        assertEquals("panY symmetry for $target", out25.panY, back75.panY, 0.001f)
        assertEquals("zoom symmetry for $target", out25.zoomMultiplier, back75.zoomMultiplier, 0.001f)
        assertEquals("hillFade symmetry for $target", out25.hillDepthFade, back75.hillDepthFade, 0.001f)
      }
    }

    // Verify SKY_OF_KNOWLEDGE whip sign flips cleanly between ascent (>0) and descent (<0)
    val skyAscent = com.example.model.CameraNavEngine.computePose(
      com.example.model.WorldScene.CENTRAL_MEADOW,
      com.example.model.WorldScene.SKY_OF_KNOWLEDGE,
      0.5f,
    )
    val skyDescent = com.example.model.CameraNavEngine.computePose(
      com.example.model.WorldScene.SKY_OF_KNOWLEDGE,
      com.example.model.WorldScene.CENTRAL_MEADOW,
      0.5f,
    )
    assertTrue("Sky ascent whip must be positive", skyAscent.skyWhipIntensity > 0.8f)
    assertTrue("Sky descent whip must be negative", skyDescent.skyWhipIntensity < -0.8f)

    // Verify HILL_OF_KNOWLEDGE zooms navZoomMultiplier 1.0f -> 1.65f and hillDepthFade 0f -> 1f
    val hillMid = com.example.model.CameraNavEngine.computePose(
      com.example.model.WorldScene.CENTRAL_MEADOW,
      com.example.model.WorldScene.HILL_OF_KNOWLEDGE,
      0.5f,
    )
    assertTrue("Hill zoom mid > 1.0f", hillMid.zoomMultiplier > 1.25f && hillMid.zoomMultiplier < 1.65f)
    assertEquals(0.5f, hillMid.hillDepthFade, 0.02f)
    val hillEnd = com.example.model.CameraNavEngine.sceneRestPose(com.example.model.WorldScene.HILL_OF_KNOWLEDGE)
    assertEquals(1.65f, hillEnd.zoomMultiplier, 0.001f)
    assertEquals(1.0f, hillEnd.hillDepthFade, 0.001f)
  }

  @Test
  fun cameraNavChoreographyHidesEntitiesLocksInputAndResetsOnReturn() {
    var nav = com.example.model.CameraNavState()
    assertFalse(nav.isInputLocked)
    assertEquals(1.0f, nav.entityVisibilityAlpha, 0.001f)

    // 1. Opening scene picker via toggleScenePicker locks world input & fades entities out over ~220ms
    nav = com.example.model.CameraNavEngine.toggleScenePicker(nav)
    assertTrue(nav.isScenePickerOpen)
    assertTrue(nav.isInputLocked)
    // Mid-fade (~100ms): entities are smoothly fading (~0.54 alpha), not hard-cut
    repeat(2) { nav = com.example.model.CameraNavEngine.step(nav, 0.05f) } // 100ms
    assertTrue("Entities must smoothly fade rather than hard-cut", nav.entityVisibilityAlpha in 0.25f..0.75f)
    repeat(3) { nav = com.example.model.CameraNavEngine.step(nav, 0.05f) } // +150ms = 250ms > 220ms
    assertEquals(0f, nav.entityVisibilityAlpha, 0.001f)

    // 2. Canceling scene picker via toggleScenePicker closes picker and fades entities back in over ~220ms
    nav = com.example.model.CameraNavEngine.toggleScenePicker(nav)
    assertFalse(nav.isScenePickerOpen)
    repeat(5) { nav = com.example.model.CameraNavEngine.step(nav, 0.05f) } // 250ms > 220ms
    assertEquals(1.0f, nav.entityVisibilityAlpha, 0.001f)
    assertFalse(nav.isInputLocked)

    // 3. Direct navigation (without picker open, e.g. from Back or immediate arrow) runs 150ms fade-out BEFORE panning
    nav = com.example.model.CameraNavEngine.startNavigation(nav, com.example.model.WorldScene.HILL_OF_KNOWLEDGE)
    assertTrue("Must lock input immediately during pre-pan fade-out", nav.isInputLocked)
    assertFalse("Panning must not start until entities finish fading out", nav.isTransitioning)
    repeat(4) { nav = com.example.model.CameraNavEngine.step(nav, 0.05f) } // 200ms -> fade complete, panning active
    assertTrue("Camera must enter panning after entities reach 0 alpha", nav.isTransitioning)
    assertEquals(0f, nav.entityVisibilityAlpha, 0.001f)

    // Toggling scene picker during active transition must be ignored
    val ignoredToggle = com.example.model.CameraNavEngine.toggleScenePicker(nav)
    assertFalse("Picker must not open while camera is transitioning", ignoredToggle.isScenePickerOpen)

    // Advance partway through the 1150ms hill zoom -> entities stay hidden, input stays locked
    repeat(10) { nav = com.example.model.CameraNavEngine.step(nav, 0.05f) }
    assertTrue(nav.isTransitioning)
    assertTrue(nav.isInputLocked)
    assertEquals(0f, nav.entityVisibilityAlpha, 0.001f)
    assertTrue(nav.navZoomMultiplier > 1.0f)

    // Finish panning -> transitionProgress == 1f, isTransitioning == false, then 220ms fade-in runs
    repeat(20) { nav = com.example.model.CameraNavEngine.step(nav, 0.05f) }
    assertFalse(nav.isTransitioning)
    assertEquals(com.example.model.WorldScene.HILL_OF_KNOWLEDGE, nav.currentScene)
    assertEquals(1.0f, nav.transitionProgress, 0.001f)
    assertEquals(1.0f, nav.entityVisibilityAlpha, 0.001f)
    assertFalse(nav.isInputLocked)
    assertEquals(1.65f, nav.navZoomMultiplier, 0.001f)

    // 4. Symmetric return from HILL_OF_KNOWLEDGE back to CENTRAL_MEADOW (simulating BackHandler)
    nav = com.example.model.CameraNavEngine.startNavigation(nav, com.example.model.WorldScene.CENTRAL_MEADOW)
    assertTrue(nav.isReturningToTree)
    repeat(4) { nav = com.example.model.CameraNavEngine.step(nav, 0.05f) } // 150ms fade-out
    assertTrue(nav.isTransitioning)
    assertTrue(nav.isReturningToTree)
    repeat(30) { nav = com.example.model.CameraNavEngine.step(nav, 0.05f) } // 1150ms return + 220ms fade-in

    // Must cleanly restore all nav values so 16-level cameraZoom remains intact
    assertEquals(com.example.model.WorldScene.CENTRAL_MEADOW, nav.currentScene)
    assertFalse(nav.isTransitioning)
    assertFalse(nav.isReturningToTree)
    assertEquals(0f, nav.navPanX, 0.0001f)
    assertEquals(0f, nav.navPanY, 0.0001f)
    assertEquals(1.0f, nav.navZoomMultiplier, 0.0001f)
    assertEquals(0f, nav.hillDepthFade, 0.0001f)
    assertEquals(0f, nav.skyWhipIntensity, 0.0001f)
    assertEquals(1.0f, nav.entityVisibilityAlpha, 0.0001f)
    assertFalse(nav.isInputLocked)
  }

  @Test
  fun boulevardTwoLaneOppositeCarsAndColorLessonWorkCorrectly() {
    assertEquals("Đại Lộ Tri Thức", com.example.model.WorldScene.CROSSROADS_OF_KNOWLEDGE.titleVi)
    var uid = 1_000L
    var state = com.example.model.BoulevardColorEngine.createInitialState(
      random = kotlin.random.Random(42),
      startUid = 100L,
    )
    assertTrue("Should start with cars in left lane (goingDown)", state.cars.any { it.goingDown })
    assertTrue("Should start with cars in right lane (goingUp)", state.cars.any { !it.goingDown })

    val beforeLeftDepth = state.cars.first { it.goingDown }.depthT
    val beforeRightDepth = state.cars.first { !it.goingDown }.depthT

    state = com.example.model.BoulevardColorEngine.step(
      state = state,
      dt = 0.5f,
      nextUid = { uid++ },
      random = kotlin.random.Random(42),
    )

    val afterLeft = state.cars.first { it.goingDown }
    val afterRight = state.cars.first { !it.goingDown }
    assertTrue("Left lane cars drive downward (depthT increases)", afterLeft.depthT > beforeLeftDepth)
    assertTrue("Right lane cars drive upward (depthT decreases)", afterRight.depthT < beforeRightDepth)

    val leftProj = com.example.model.BoulevardColorEngine.projectCar(afterLeft)
    val rightProj = com.example.model.BoulevardColorEngine.projectCar(afterRight)
    val leftRoadT = ((leftProj.normY - com.example.model.BoulevardColorEngine.HORIZON_NORM_Y) /
      (1f - com.example.model.BoulevardColorEngine.HORIZON_NORM_Y)).coerceIn(0f, 1.25f)
    val rightRoadT = ((rightProj.normY - com.example.model.BoulevardColorEngine.HORIZON_NORM_Y) /
      (1f - com.example.model.BoulevardColorEngine.HORIZON_NORM_Y)).coerceIn(0f, 1.25f)
    assertTrue(
      "Left lane stays strictly between left road curb and center dashed line",
      leftProj.normX > com.example.model.BoulevardColorEngine.roadLeftEdgeXAt(leftRoadT) &&
        leftProj.normX < com.example.model.BoulevardColorEngine.roadCenterXAt(leftRoadT),
    )
    assertTrue(
      "Right lane stays strictly between center dashed line and right road curb",
      rightProj.normX > com.example.model.BoulevardColorEngine.roadCenterXAt(rightRoadT) &&
        rightProj.normX < com.example.model.BoulevardColorEngine.roadRightEdgeXAt(rightRoadT),
    )

    // Verify S-curve containment across the entire visible road depth [0.05..0.98]
    for (stepIdx in 1..10) {
      val d = stepIdx * 0.095f
      val lCar = afterLeft.copy(depthT = d, goingDown = true)
      val rCar = afterRight.copy(depthT = d, goingDown = false)
      val lp = com.example.model.BoulevardColorEngine.projectCar(lCar)
      val rp = com.example.model.BoulevardColorEngine.projectCar(rCar)
      val rt = ((lp.normY - com.example.model.BoulevardColorEngine.HORIZON_NORM_Y) /
        (1f - com.example.model.BoulevardColorEngine.HORIZON_NORM_Y)).coerceIn(0f, 1f)
      assertTrue(lp.normX > com.example.model.BoulevardColorEngine.roadLeftEdgeXAt(rt))
      assertTrue(lp.normX < com.example.model.BoulevardColorEngine.roadCenterXAt(rt))
      assertTrue(rp.normX > com.example.model.BoulevardColorEngine.roadCenterXAt(rt))
      assertTrue(rp.normX < com.example.model.BoulevardColorEngine.roadRightEdgeXAt(rt))
      assertTrue("Curve steering lean stays gentle", kotlin.math.abs(lp.curveLeanDeg) <= 7.5f)
    }

    // Tapping a car matching targetColor must match and advance to a new targetColor
    val targetCar = state.cars.first { it.color == state.targetColor }
    val tapMatch = com.example.model.BoulevardColorEngine.onTapCar(
      state = state,
      carUid = targetCar.uid,
      random = kotlin.random.Random(42),
    )
    assertTrue(tapMatch != null)
    assertTrue("Tapping matching car must register match", tapMatch!!.matchedTarget)
    assertTrue("Target color must advance after match", tapMatch.nextState.targetColor != targetCar.color)
  }

  @Test
  fun streamMeadowHas20Sky80Meadow12AxesAndFrogsHopAndSwim() {
    // Horizon locks 1:1 with STREAM_PAN_Y (0.64 - 0.42 = 0.22 => 22% sky, 78% meadow+river)
    assertEquals(0.22f, 0.64f - com.example.model.CameraNavEngine.STREAM_PAN_Y, 0.0001f)
    assertEquals(0.22f, com.example.model.scenes.StreamMeadowGeometry.SKY_RATIO, 0.0001f)
    assertEquals(12, com.example.model.scenes.StreamMeadowGeometry.AXIS_COUNT)

    // Verify all 12 axes span strictly inside the 80% meadow region [0.20 .. 1.00]
    val axisYs = (0 until 12).map { com.example.model.scenes.StreamMeadowGeometry.axisNormY(it) }
    assertEquals(12, axisYs.size)
    assertTrue("First axis below 20% sky line", axisYs.first() > 0.20f)
    assertTrue("Last axis inside bottom meadow", axisYs.last() < 0.98f)
    for (i in 1 until axisYs.size) {
      assertTrue("Axes strictly increase downward", axisYs[i] > axisYs[i - 1])
    }

    // Verify wide open water and default featured RIGHT riverbank (adjacent to Cây Tri Thức, 20%–35% display area)
    val bankArea = com.example.model.stream.StreamBankProfileCatalog.estimatedDisplayBankAreaFraction(
      com.example.model.stream.StreamBankSide.RIGHT,
    )
    assertTrue("Featured right bank area ($bankArea) must stay within 20%..35%", bankArea in 0.20f..0.35f)
    axisYs.forEach { y ->
      val (leftBank, rightBank) = com.example.model.scenes.StreamMeadowGeometry.riverBoundsAt(y)
      assertTrue("Open water channel must stay wide at y=$y (width=${rightBank - leftBank})", rightBank - leftBank >= 0.58f)
      assertTrue("Center of river must be water", com.example.model.scenes.StreamMeadowGeometry.isInWater((leftBank + rightBank) * 0.5f, y))
      assertFalse("Far right edge must be grass on default RIGHT bank", com.example.model.scenes.StreamMeadowGeometry.isInWater(0.98f, y))
      assertFalse("Far left edge must be grass on LEFT bank", com.example.model.scenes.StreamMeadowGeometry.isInWater(0.02f, y, bankSide = com.example.model.stream.StreamBankSide.LEFT))
    }

    // Initial round (COUNT_ORDER) spawns numbered frogs on the grass banks; spatial rounds (round 2 at Lv 6+)
    // spawn both grass frogs and swimming frogs so kids can count/tap across land and water.
    val initialState = com.example.model.scenes.StreamMeadowEngine.createInitialState(random = kotlin.random.Random(7))
    assertTrue("Initial COUNT_ORDER stream round starts with grass frogs", initialState.frogs.any { it.mode != com.example.model.scenes.StreamFrogMode.SWIMMING })

    var state = com.example.model.scenes.StreamMeadowEngine.buildRound(
      parentMode = com.example.model.ParentDifficultyMode.DEFAULT,
      treeLevel = 6,
      roundNumber = 2,
      random = kotlin.random.Random(7),
    )
    assertTrue("Spatial stream round starts with grass frogs", state.frogs.any { it.mode != com.example.model.scenes.StreamFrogMode.SWIMMING })
    assertTrue("Spatial stream round starts with swimming frogs", state.frogs.any { it.mode == com.example.model.scenes.StreamFrogMode.SWIMMING })

    var sawHopping = false
    var sawSwimming = false
    val rng = kotlin.random.Random(7)
    repeat(120) {
      state = com.example.model.scenes.StreamMeadowEngine.step(state, 0.05f, rng)
      if (state.frogs.any { it.mode == com.example.model.scenes.StreamFrogMode.HOPPING_GRASS }) sawHopping = true
      if (state.frogs.any { it.mode == com.example.model.scenes.StreamFrogMode.SWIMMING }) sawSwimming = true
      state.frogs.forEach { f ->
        assertTrue("Frog axis stays within 0..11", f.axisIndex in 0 until 12)
      }
    }
    assertTrue("Frogs must hop across axes on grass", sawHopping)
    assertTrue("Frogs must swim in the river", sawSwimming)
  }

  @Test
  fun allTreeInteractingAnimalsAlignToRaisedTreeRootY() {
    val rootY = TreeGeometryHelper.TREE_GROUND_Y
    assertEquals(0.68f, rootY, 0.0001f)
    var uidSeq = 50_000L
    val nextUid = { ++uidSeq }
    val rng = Random(2028)

    // 1. Ant marching from FOREGROUND (0.91f) converges smoothly to rootY (0.71f) and burrows at rootY
    val ant = com.example.model.EcosystemCreature(
      uid = nextUid(),
      kind = com.example.model.EcosystemCreatureKind.ANT,
      depthLane = DepthLane.FOREGROUND,
      normX = 0.15f,
      normY = DepthLane.FOREGROUND.groundY,
      facingRight = true,
      behavior = com.example.model.CreatureBehaviorState.ROAMING,
      isLeftSideOfTree = true,
    )
    var antState = com.example.model.EcosystemState(
      creatures = listOf(ant),
      groundSpawnCooldownSec = 999f,
      eggSpawnCooldownSec = 999f,
      sparrowCooldownSec = 999f,
    )
    var burrowedPos: Pair<Float, Float>? = null
    for (tick in 0 until 80) {
      val res = com.example.model.EcosystemEngine.step(
        current = antState,
        treeLevel = 6,
        treeStage = TreeStage.SAPLING,
        activeBugs = emptyList(),
        dt = 0.1f,
        isDuelActive = false,
        cameraZoom = 2.2f,
        random = rng,
        nextUid = nextUid,
      )
      antState = res.state
      if (res.antBurrowedAt.isNotEmpty()) {
        burrowedPos = res.antBurrowedAt.first()
        break
      }
    }
    assertTrue("Ant must burrow into tree root", burrowedPos != null)
    assertEquals("Ant burrow Y must match raised tree root (0.71f)", rootY, burrowedPos!!.second, 0.005f)

    // 2. Inchworm crawling from FOREGROUND (0.91f) arrives smoothly at rootY (0.71f) before climbing trunk
    val wormUid = nextUid()
    var wormState = com.example.model.EcosystemState(
      creatures = listOf(
        com.example.model.EcosystemCreature(
          uid = wormUid,
          kind = com.example.model.EcosystemCreatureKind.INCHWORM,
          depthLane = DepthLane.FOREGROUND,
          normX = 0.15f,
          normY = DepthLane.FOREGROUND.groundY,
          facingRight = true,
          behavior = com.example.model.CreatureBehaviorState.ROAMING,
          isLeftSideOfTree = true,
        ),
      ),
      groundSpawnCooldownSec = 999f,
      eggSpawnCooldownSec = 999f,
      sparrowCooldownSec = 999f,
    )
    var climbStartY: Float? = null
    for (tick in 0 until 100) {
      wormState = com.example.model.EcosystemEngine.step(
        current = wormState,
        treeLevel = 6,
        treeStage = TreeStage.SAPLING,
        activeBugs = emptyList(),
        dt = 0.1f,
        isDuelActive = false,
        cameraZoom = 2.2f,
        random = rng,
        nextUid = nextUid,
      ).state
      val w = wormState.creatures.firstOrNull { it.uid == wormUid }
      if (w != null && w.behavior == com.example.model.CreatureBehaviorState.CLIMBING_TRUNK) {
        climbStartY = w.normY
        break
      }
    }
    assertTrue("Inchworm must start climbing trunk", climbStartY != null)
    assertEquals("Inchworm climb start Y must match raised tree root (0.71f)", rootY, climbStartY!!, 0.005f)

    // 3. Snail, Wild Boar, Beaver, Tiger/Leopard, Forest Bear, Giraffe, and Agitated Elephant all attack at rootY (0.71f)
    val groundAttackers = listOf(
      com.example.model.EcosystemCreatureKind.SNAIL,
      com.example.model.EcosystemCreatureKind.WILD_BOAR,
      com.example.model.EcosystemCreatureKind.BEAVER,
      com.example.model.EcosystemCreatureKind.TIGER_LEOPARD,
      com.example.model.EcosystemCreatureKind.FOREST_BEAR,
      com.example.model.EcosystemCreatureKind.GIRAFFE,
      com.example.model.EcosystemCreatureKind.FOREST_ELEPHANT,
    )
    val hive = com.example.model.TreeNest(uid = nextUid(), kind = com.example.model.TreeNestKind.BEEHIVE, normX = 0.56f, normY = 0.42f)
    groundAttackers.forEach { kind ->
      val uid = nextUid()
      var st = com.example.model.EcosystemState(
        creatures = listOf(
          com.example.model.EcosystemCreature(
            uid = uid,
            kind = kind,
            depthLane = DepthLane.FOREGROUND,
            normX = 0.25f,
            normY = DepthLane.FOREGROUND.groundY,
            facingRight = true,
            behavior = com.example.model.CreatureBehaviorState.APPROACHING_TREE,
            isLeftSideOfTree = true,
          ),
        ),
        nests = listOf(hive),
        groundSpawnCooldownSec = 999f,
        eggSpawnCooldownSec = 999f,
        woodpeckerCooldownSec = 999f,
        trunkBeastCooldownSec = 999f,
        bearCooldownSec = 999f,
        giraffeCooldownSec = 999f,
        elephantCooldownSec = 999f,
        sparrowCooldownSec = 999f,
      )
      for (tick in 0 until 120) {
        st = com.example.model.EcosystemEngine.step(
          current = st,
          treeLevel = 14,
          treeStage = TreeStage.GIANT_GREAT,
          activeBugs = emptyList(),
          dt = 0.1f,
          isDuelActive = false,
          cameraZoom = 0.65f,
          random = rng,
          nextUid = nextUid,
        ).state
        val c = st.creatures.firstOrNull { it.uid == uid }
        if (c != null && c.behavior == com.example.model.CreatureBehaviorState.ATTACKING_TREE && abs(c.normY - rootY) <= 0.005f) {
          break
        }
      }
      val finalCreature = st.creatures.firstOrNull { it.uid == uid }
      assertTrue("$kind must reach ATTACKING_TREE", finalCreature != null && finalCreature.behavior == com.example.model.CreatureBehaviorState.ATTACKING_TREE)
      assertEquals("$kind must attack at raised tree root Y (0.71f), not 0.83f", rootY, finalCreature!!.normY, 0.01f)
    }

    // 4. Tamed Squirrel climbs down to rootY (0.71f), hops smoothly to a FOREGROUND number (0.91f), and hops back to rootY (0.71f) before climbing up
    var tamed = com.example.model.SquirrelEngine.createTamedSquirrelAtCanopy(
      treeStage = TreeStage.WOODY_MATURE,
      treeLevel = 8,
      initialCooldownSec = 0.05f,
    )
    var tokens = listOf(
      com.example.model.DroppedToken(
        uid = 7777L,
        isNumber = true,
        numberValue = 1,
        normX = 0.24f,
        normY = DepthLane.FOREGROUND.groundY,
        depthLane = DepthLane.FOREGROUND,
        isSettled = true,
      ),
    )
    var climbDownEndY: Float? = null
    var climbUpStartY: Float? = null
    var prevPhase = tamed.phase
    repeat(300) {
      val step = com.example.model.SquirrelEngine.stepTamedSquirrel(
        current = tamed,
        tokens = tokens,
        treeStage = TreeStage.WOODY_MATURE,
        treeLevel = 8,
        isTreeDead = false,
        isRebirthingTree = false,
        isAnyMinigameActive = false,
        dt = 0.05f,
      )
      tamed = step.state
      tokens = step.tokens
      if (prevPhase == com.example.model.TamedSquirrelPhase.CLIMBING_DOWN_TRUNK &&
        tamed.phase == com.example.model.TamedSquirrelPhase.HOPPING_TO_NUMBER
      ) {
        climbDownEndY = tamed.normY
      }
      if (prevPhase == com.example.model.TamedSquirrelPhase.HOPPING_BACK_TO_TRUNK &&
        tamed.phase == com.example.model.TamedSquirrelPhase.CLIMBING_UP_TRUNK
      ) {
        climbUpStartY = tamed.normY
      }
      prevPhase = tamed.phase
    }
    assertTrue("Tamed squirrel must finish climbing down trunk", climbDownEndY != null)
    assertEquals("Tamed squirrel must reach exact tree root (0.71f) at bottom of trunk", rootY, climbDownEndY!!, 0.005f)
    assertTrue("Tamed squirrel must hop back to trunk and begin climbing up", climbUpStartY != null)
    assertEquals("Tamed squirrel must start climbing up from exact tree root (0.71f)", rootY, climbUpStartY!!, 0.005f)
  }

  @Test
  fun sixteenLevelLessonSpecsMatchXpMilestonesAndFourWavePacing() {
    assertEquals(5, TreeGeometryHelper.FEED_NUMBER_BASE_XP)
    assertEquals(8, TreeGeometryHelper.FEED_NUMBER_BOOST_XP)
    assertEquals(10, TreeGeometryHelper.WAVE_CLEAR_BONUS_XP)
    assertEquals(5, TreeGeometryHelper.feedXpReward(hasGrowthBoost = false))
    assertEquals(8, TreeGeometryHelper.feedXpReward(hasGrowthBoost = true))

    val expectedMinXp = listOf(
      0, 100, 260,
      500, 700, 950, 1250,
      1600, 2000,
      2450, 2950,
      3500, 4200,
      5000, 5900, 7000,
    )
    assertEquals(expectedMinXp, TreeGeometryHelper.levelSpecs.map { it.minXp })
    assertEquals(expectedMinXp, TreeGeometryHelper.levelSpecs.map { it.lesson.minXp })

    // Verify exact 4-wave XP math for Lv 1 -> 2 -> 3 -> 4
    val lv1WaveXp = TreeGeometryHelper.lessonForLevel(1).maxNumbersPerWave * TreeGeometryHelper.FEED_NUMBER_BASE_XP +
      TreeGeometryHelper.WAVE_CLEAR_BONUS_XP
    assertEquals(25, lv1WaveXp)
    assertEquals(100, lv1WaveXp * 4) // 4 waves reach Lv 2 (100 XP)

    val lv2WaveXp = TreeGeometryHelper.lessonForLevel(2).maxNumbersPerWave * TreeGeometryHelper.FEED_NUMBER_BASE_XP +
      TreeGeometryHelper.WAVE_CLEAR_BONUS_XP
    assertEquals(40, lv2WaveXp)
    assertEquals(260, 100 + lv2WaveXp * 4) // 4 waves reach Lv 3 (260 XP)

    val lv3WaveXp = TreeGeometryHelper.lessonForLevel(3).maxNumbersPerWave * TreeGeometryHelper.FEED_NUMBER_BASE_XP +
      TreeGeometryHelper.WAVE_CLEAR_BONUS_XP
    assertEquals(60, lv3WaveXp)
    assertEquals(500, 260 + lv3WaveXp * 4) // 4 waves reach Lv 4 (500 XP)

    // Satellite scenes unlock at Lv 4; Taming unlocks at Lv 7; LOD bugs start at Lv 12
    assertFalse(TreeGeometryHelper.areSatelliteScenesUnlocked(3))
    assertTrue(TreeGeometryHelper.areSatelliteScenesUnlocked(4))
    assertTrue(TreeGeometryHelper.lessonForLevel(4).unlocksSatelliteScenes)
    assertTrue(TreeGeometryHelper.lessonForLevel(7).unlocksTaming)
    assertFalse(TreeGeometryHelper.lessonForLevel(11).usesLodDotBugs)
    assertTrue(TreeGeometryHelper.lessonForLevel(12).usesLodDotBugs)
  }

  @Test
  fun lessonWavePlannerEnforcesAll16LevelRulesAndFeedValidation() {
    val rng = Random(42)

    // Lv 1: strictly 3 consecutive numbers in 1..10, all immediately swattable in front layers
    val lv1 = NumberWavePlanner.planLessonWave(treeLevel = 1, waveIndex = 0, random = rng)
    assertEquals(listOf(1, 2, 3), lv1.entries.map { it.value })
    assertEquals(com.example.model.FeedRuleMode.ASCENDING, lv1.feedRule)
    val lv1Layers = BugFlightEngine.assignInitialLayers(totalCount = lv1.entries.size)
    assertTrue("All 3 Lv 1 bugs must start swattable", lv1Layers.all { it.isSwattable })

    // Lv 2: 6 consecutive numbers in 1..10
    val lv2a = NumberWavePlanner.planLessonWave(treeLevel = 2, waveIndex = 0, random = rng)
    val lv2b = NumberWavePlanner.planLessonWave(treeLevel = 2, waveIndex = 1, random = rng)
    assertEquals(listOf(1, 2, 3, 4, 5, 6), lv2a.entries.map { it.value })
    assertEquals(listOf(5, 6, 7, 8, 9, 10), lv2b.entries.map { it.value })

    // Lv 3: full 1..10
    val lv3 = NumberWavePlanner.planLessonWave(treeLevel = 3, waveIndex = 0, random = rng)
    assertEquals((1..10).toList(), lv3.entries.map { it.value })

    // Lv 4: 6 gapped numbers in 1..10 with at least 2 gaps
    val lv4 = NumberWavePlanner.planLessonWave(treeLevel = 4, waveIndex = 0, random = rng)
    val lv4Vals = lv4.entries.map { it.value }
    assertEquals(6, lv4Vals.size)
    assertTrue(lv4Vals.all { it in 1..10 })
    assertTrue("Lv 4 wave must have non-consecutive gaps", lv4Vals.zipWithNext().count { (a, b) -> b - a > 1 } >= 2)

    // Lv 5: 6..8 numbers in 6..15
    val lv5 = NumberWavePlanner.planLessonWave(treeLevel = 5, waveIndex = 0, random = rng)
    assertTrue(lv5.entries.size in 6..8)
    assertTrue(lv5.entries.all { it.value in 6..15 })

    // Lv 6: 8..10 numbers in 1..20
    val lv6 = NumberWavePlanner.planLessonWave(treeLevel = 6, waveIndex = 0, random = rng)
    assertTrue(lv6.entries.size in 8..10)
    assertTrue(lv6.entries.all { it.value in 1..20 })

    // Lv 7: skip-by-2 (even on wave 0, odd on wave 1)
    val lv7Even = NumberWavePlanner.planLessonWave(treeLevel = 7, waveIndex = 0, random = rng).entries.map { it.value }
    val lv7Odd = NumberWavePlanner.planLessonWave(treeLevel = 7, waveIndex = 1, random = rng).entries.map { it.value }
    assertTrue(lv7Even.size in 6..8 && lv7Even.all { it % 2 == 0 })
    assertTrue(lv7Odd.size in 6..8 && lv7Odd.all { it % 2 == 1 })
    assertTrue(lv7Even.zipWithNext().all { (a, b) -> b - a == 2 })

    // Lv 9: alternates ASCENDING (wave 0) and DESCENDING (wave 1)
    val lv9Asc = NumberWavePlanner.planLessonWave(treeLevel = 9, waveIndex = 0, random = rng)
    val lv9Desc = NumberWavePlanner.planLessonWave(treeLevel = 9, waveIndex = 1, random = rng)
    assertEquals(com.example.model.FeedRuleMode.ASCENDING, lv9Asc.feedRule)
    assertEquals(com.example.model.FeedRuleMode.DESCENDING, lv9Desc.feedRule)

    // Lv 10: Default mode renders addition expressions; Gentle mode uses counting dots instead
    val lv10Default = NumberWavePlanner.planLessonWave(
      treeLevel = 10,
      waveIndex = 0,
      parentMode = com.example.model.ParentDifficultyMode.DEFAULT,
      random = Random(7),
    )
    assertTrue("Lv 10 Default must include addition cards", lv10Default.entries.any { it.displayLabel?.contains("+") == true })
    val lv10Gentle = NumberWavePlanner.planLessonWave(
      treeLevel = 10,
      waveIndex = 0,
      parentMode = com.example.model.ParentDifficultyMode.GENTLE,
      random = Random(7),
    )
    assertTrue("Lv 10 Gentle should avoid raw expression cards", lv10Gentle.entries.all { it.displayLabel == null })
    assertTrue("Lv 10 Gentle should not show counting dots", lv10Gentle.entries.none { it.showCountingDots })

    // Lv 11: step patterns (+5, +3, +2)
    val lv11Step5 = NumberWavePlanner.planLessonWave(treeLevel = 11, waveIndex = 0, random = rng).entries.map { it.value }
    assertEquals(listOf(5, 10, 15, 20), lv11Step5)

    // Lv 12: EVEN_ONLY (wave 0) and ODD_ONLY (wave 1) filters
    val lv12Even = NumberWavePlanner.planLessonWave(treeLevel = 12, waveIndex = 0, random = rng)
    val lv12Odd = NumberWavePlanner.planLessonWave(treeLevel = 12, waveIndex = 1, random = rng)
    assertEquals(com.example.model.FeedRuleMode.EVEN_ONLY, lv12Even.feedRule)
    assertEquals(com.example.model.FeedRuleMode.ODD_ONLY, lv12Odd.feedRule)
    assertTrue(lv12Even.entries.count { it.value % 2 == 0 } >= 3)
    assertTrue(lv12Odd.entries.count { it.value % 2 == 1 } >= 3)

    // FeedValidation across all 4 FeedRuleModes
    val ground = listOf(2, 5, 8, 9)
    assertTrue(NumberWavePlanner.evaluateTreeFeed(2, ground, com.example.model.FeedRuleMode.ASCENDING).accepted)
    assertFalse(NumberWavePlanner.evaluateTreeFeed(5, ground, com.example.model.FeedRuleMode.ASCENDING).accepted)

    assertTrue(NumberWavePlanner.evaluateTreeFeed(9, ground, com.example.model.FeedRuleMode.DESCENDING).accepted)
    assertFalse(NumberWavePlanner.evaluateTreeFeed(8, ground, com.example.model.FeedRuleMode.DESCENDING).accepted)

    val evenAccept = NumberWavePlanner.evaluateTreeFeed(2, ground, com.example.model.FeedRuleMode.EVEN_ONLY)
    assertTrue(evenAccept.accepted)
    val evenRejectOdd = NumberWavePlanner.evaluateTreeFeed(5, ground, com.example.model.FeedRuleMode.EVEN_ONLY)
    assertFalse(evenRejectOdd.accepted)
    assertTrue(evenRejectOdd.isWrongParity)

    val oddAccept = NumberWavePlanner.evaluateTreeFeed(5, ground, com.example.model.FeedRuleMode.ODD_ONLY)
    assertTrue(oddAccept.accepted)
    val oddRejectEven = NumberWavePlanner.evaluateTreeFeed(2, ground, com.example.model.FeedRuleMode.ODD_ONLY)
    assertFalse(oddRejectEven.accepted)
    assertTrue(oddRejectEven.isWrongParity)
  }

  @Test
  fun letterDropPlannerEnforcesThreeStageVietnameseProgression() {
    val stage1Set = com.example.model.LetterDropPlanner.STAGE_1_VOWELS_12.toSet()
    val stage2Set = com.example.model.LetterDropPlanner.STAGE_2_LETTERS_21.toSet()
    val stage3Set = KnowledgeCatalog.vietnameseAlphabet29.toSet()

    assertEquals(12, stage1Set.size)
    assertEquals(21, stage2Set.size)
    assertEquals(29, stage3Set.size)

    val rng = Random(1234)
    // Stage 1 (Lv 1..5): strictly ONLY 12 vowels
    for (lvl in 1..5) {
      repeat(200) {
        val ch = com.example.model.LetterDropPlanner.pickWeightedLetter(
          treeLevel = lvl,
          tamedAnimalIds = emptySet(),
          letterCounts = emptyMap(),
          random = rng,
        )
        assertTrue("Lv $lvl must only drop 12 vowels (saw $ch)", ch in stage1Set)
      }
    }

    // Stage 2 (Lv 6..10): strictly within 21 letters (12 vowels + 9 familiar consonants)
    val stage3OnlyLetters = stage3Set - stage2Set
    for (lvl in 6..10) {
      repeat(250) {
        val ch = com.example.model.LetterDropPlanner.pickWeightedLetter(
          treeLevel = lvl,
          tamedAnimalIds = emptySet(),
          letterCounts = emptyMap(),
          random = rng,
        )
        assertTrue("Lv $lvl must stay within 21 letters (saw $ch)", ch in stage2Set)
        assertFalse("Lv $lvl must not drop Stage 3 consonant $ch", ch in stage3OnlyLetters)
      }
    }

    // Stage 3 (Lv 11..16): full 29 letters unlocked
    assertEquals(stage3Set, com.example.model.LetterDropPlanner.allowedLettersForLevel(11).toSet())
    assertEquals(stage3Set, com.example.model.LetterDropPlanner.allowedLettersForLevel(16).toSet())
  }

  @Test
  fun difficultyTuningCatalogCoversAllThreePedagogicalAgeModesAccurately() {
    val gentle = com.example.model.DifficultyTuningCatalog.forMode(com.example.model.ParentDifficultyMode.GENTLE)
    val def = com.example.model.DifficultyTuningCatalog.forMode(com.example.model.ParentDifficultyMode.DEFAULT)
    val sup = com.example.model.DifficultyTuningCatalog.forMode(com.example.model.ParentDifficultyMode.SUPER)

    // Age tags in SettingsModal
    assertEquals("1.5–2.5 tuổi: Chậm, không chết cây", com.example.model.ParentDifficultyMode.GENTLE.ageTagVi)
    assertEquals("2.5–5 tuổi: Chuẩn mầm non", com.example.model.ParentDifficultyMode.DEFAULT.ageTagVi)
    assertEquals("5+ tuổi: Tính nhẩm & thử thách", com.example.model.ParentDifficultyMode.SUPER.ageTagVi)

    // Key pedagogical constants
    assertEquals(5, gentle.maxNumbersOnMeadow)
    assertEquals(2.0f, gentle.hintDelaySec!!, 0.001f)
    assertEquals(0.28f, gentle.treeMouthDropRadius, 0.001f)
    assertEquals(35f, gentle.minHiddenHealthFloor, 0.001f)
    assertEquals(0.60f, gentle.bugSpeedMultiplier, 0.001f)
    assertEquals(1.15f, gentle.bugSizeMultiplier, 0.001f)
    assertTrue(gentle.softRejectWrongNumber)
    assertTrue(gentle.singleTapShoosAllPests)
    assertFalse(gentle.alwaysShowCountingDots)
    assertEquals(0.45f, com.example.audio.SpeechFuzzyMatcher.thresholdForMode(com.example.model.ParentDifficultyMode.GENTLE), 0.001f)

    assertEquals(10, def.maxNumbersOnMeadow)
    assertEquals(7.0f, def.hintDelaySec!!, 0.001f)
    assertEquals(0.19f, def.treeMouthDropRadius, 0.001f)
    assertEquals(0f, def.minHiddenHealthFloor, 0.001f)
    assertEquals(1.00f, def.bugSpeedMultiplier, 0.001f)
    assertEquals(0.65f, com.example.audio.SpeechFuzzyMatcher.thresholdForMode(com.example.model.ParentDifficultyMode.DEFAULT), 0.001f)

    assertEquals(null, sup.hintDelaySec)
    assertEquals(0.15f, sup.treeMouthDropRadius, 0.001f)
    assertEquals(1.35f, sup.bugSpeedMultiplier, 0.001f)
    assertEquals(1.50f, sup.pestDamageMultiplier, 0.001f)
    assertEquals(2, sup.maxSimultaneousEcoThreatsLv10Plus)
    assertFalse(sup.tamingShowGhostLetters)
    assertFalse(sup.tamingShowWordHeader)
    assertEquals(7, sup.squirrelDuelNumberCount)
    assertEquals(1.60f, sup.squirrelDuelSearchSpeedMultiplier, 0.001f)
    assertTrue(sup.frogDuelFakeDecoyBees)
    assertEquals(0.80f, com.example.audio.SpeechFuzzyMatcher.thresholdForMode(com.example.model.ParentDifficultyMode.SUPER), 0.001f)
  }

  @Test
  fun gentleModeCapsWavesToThreeToFiveRangeTenDisablesDeathAndSlowsBugs() {
    val rng = Random(4242)
    // Across ALL 16 levels, GENTLE stays locked to 1..10, ASCENDING, no expressions, always counting dots,
    // and enforces exact per-level wave lengths (including Lv 7 full 1..10 staggered pool).
    for (lvl in 1..16) {
      val wave = NumberWavePlanner.planLessonWave(
        treeLevel = lvl,
        waveIndex = lvl % 3,
        parentMode = com.example.model.ParentDifficultyMode.GENTLE,
        random = rng,
      )
      val expectedCountRange = when (lvl) {
        1 -> 3..3
        2 -> 4..4
        3 -> 5..5
        4 -> 4..5
        5 -> 5..5
        6 -> 5..6
        7 -> 10..10
        else -> 5..6
      }
      assertTrue(
        "GENTLE Lv $lvl count ${wave.entries.size} must be in $expectedCountRange",
        wave.entries.size in expectedCountRange,
      )
      assertEquals("GENTLE Lv $lvl must stay ASCENDING", com.example.model.FeedRuleMode.ASCENDING, wave.feedRule)
      assertTrue("GENTLE Lv $lvl values must be 1..10", wave.entries.all { it.value in 1..10 })
      assertTrue("GENTLE Lv $lvl must disable math expressions", wave.entries.all { it.displayLabel == null })
      assertTrue("GENTLE Lv $lvl must disable counting dots", wave.entries.none { it.showCountingDots })
    }

    // GENTLE Ecosystem health floor >= 35f: tree never dies even under extreme damage
    val ecoRes = com.example.model.EcosystemEngine.step(
      current = com.example.model.EcosystemState(
        hiddenHealth = 40f,
        groundSpawnCooldownSec = 99f,
        eggSpawnCooldownSec = 99f,
        woodpeckerCooldownSec = 99f,
        trunkBeastCooldownSec = 99f,
        sparrowCooldownSec = 99f,
      ),
      treeLevel = 14,
      treeStage = TreeStage.GIANT_GREAT,
      activeBugs = emptyList(),
      dt = 0.1f,
      isDuelActive = false,
      externalAttackDamage = 90f,
      externalAttackHits = 5,
      minHealthFloor = com.example.model.DifficultyTuningCatalog.GENTLE.minHiddenHealthFloor,
      damageMultiplier = com.example.model.DifficultyTuningCatalog.GENTLE.pestDamageMultiplier,
      nextUid = { 999L },
    )
    assertFalse("GENTLE mode must never let the tree die", ecoRes.treeDiedThisStep)
    assertFalse("GENTLE mode must keep isTreeDead = false", ecoRes.state.isTreeDead)
    assertEquals("GENTLE mode must clamp hiddenHealth at >= 35f", 35f, ecoRes.state.hiddenHealth, 0.001f)
  }

  @Test
  fun superModeMentalMathExpandsToFiftyInjectsTamingDecoysAndEnablesFakeDecoyBee() {
    fun evalSimpleExpr(label: String): Int {
      return if (label.contains("+")) {
        val parts = label.split("+")
        parts[0].toInt() + parts[1].toInt()
      } else {
        val parts = label.split("-")
        parts[0].toInt() - parts[1].toInt()
      }
    }

    val rng = Random(7777)
    // SUPER Lv 4..16: 40%..70% expressions that evaluate exactly to entry.value, expanding ranges to 20 / 30 / 50
    var sawOver20 = false
    var sawOver30 = false
    for (lvl in listOf(4, 6, 8, 10, 12, 15, 16)) {
      val wave = NumberWavePlanner.planLessonWave(
        treeLevel = lvl,
        waveIndex = 0,
        parentMode = com.example.model.ParentDifficultyMode.SUPER,
        random = rng,
      )
      val exprEntries = wave.entries.filter { it.displayLabel != null }
      val ratio = exprEntries.size.toFloat() / wave.entries.size.coerceAtLeast(1).toFloat()
      assertTrue("SUPER Lv $lvl expression ratio ($ratio) should be around 40%..75%", ratio in 0.35f..0.75f)
      exprEntries.forEach { e ->
        assertEquals(
          "Expression ${e.displayLabel} must equal value ${e.value}",
          e.value,
          evalSimpleExpr(e.displayLabel!!),
        )
      }
      if (lvl >= 8 && wave.entries.any { it.value > 20 }) sawOver20 = true
      if (lvl >= 12 && wave.entries.any { it.value > 30 }) sawOver30 = true
      val expectedMax = com.example.model.DifficultyTuningCatalog.SUPER.superExpandedRangeMaxForLevel(lvl)!!
      assertTrue("SUPER Lv $lvl values must be <= $expectedMax", wave.entries.all { it.value in 1..expectedMax })
    }
    assertTrue("SUPER Lv 8+ should expand results beyond 20", sawOver20)
    assertTrue("SUPER Lv 12+ should expand results beyond 30 up to 50", sawOver30)

    // Vietnamese number pronunciation works up to 50+
    assertEquals("Hai mươi mốt", KnowledgeCatalog.numberWord(21))
    assertEquals("Hai mươi lăm", KnowledgeCatalog.numberWord(25))
    assertEquals("Ba mươi", KnowledgeCatalog.numberWord(30))
    assertEquals("Bốn mươi tư", KnowledgeCatalog.numberWord(44))
    assertEquals("Năm mươi", KnowledgeCatalog.numberWord(50))

    // SUPER Taming tray injects 2..3 confusable diacritic decoy letters not required by target
    val frogTarget = com.example.model.TamingCatalog.byId(com.example.model.TamingCatalog.REPEATABLE_FROG_ID)!!
    val ownedLetters = frogTarget.requiredLetters.groupingBy { it }.eachCount()
    val defaultTray = com.example.model.TamingCatalog.buildDisplayTrayLetters(
      target = frogTarget,
      letterCounts = ownedLetters,
      filledSlots = List(frogTarget.requiredLetters.size) { null },
      mode = com.example.model.ParentDifficultyMode.DEFAULT,
    )
    val defaultExtraLetters = defaultTray.map { it.first }.filter { it !in ownedLetters.keys }
    assertTrue("DEFAULT tray must not contain fake decoy letters", defaultExtraLetters.isEmpty())

    val superTray = com.example.model.TamingCatalog.buildDisplayTrayLetters(
      target = frogTarget,
      letterCounts = ownedLetters,
      filledSlots = List(frogTarget.requiredLetters.size) { null },
      mode = com.example.model.ParentDifficultyMode.SUPER,
    )
    val decoys = superTray.map { it.first }.filter { it !in ownedLetters.keys }
    assertTrue("SUPER tray must inject 2..3 decoy letters (got ${decoys.size})", decoys.size in 2..3)
    assertTrue("Decoy letters must not belong to target's required letters", decoys.all { it !in frogTarget.requiredLetters })

    // SUPER Frog Duel Fake Decoy Bee: frog ignores it, player CAN tap it (triggering -1 penalty), doesPlayerScoreInDuel is false
    val angryFrog = ActiveFrog(uid = 1L, isLarge = false, normX = 0.3f, normY = 0.85f, isAngry = true, angryRemainingSec = 15f)
    val fakeBee = ActiveBug(
      uid = 901L,
      species = SpeciesId.HONEY_BEE,
      normX = 0.55f,
      normY = 0.42f,
      vx = 0f,
      vy = 0f,
      isWaveBug = false,
      isFakeDecoyBee = true,
      depthLayer = com.example.model.BugDepthLayer.NEAR,
    )
    assertFalse("Frog must never target Fake Decoy Bee", FrogDuelRules.isFrogCatchableBug(fakeBee, isTamedFrog = false))
    assertTrue("Player must be able to accidentally swat Fake Decoy Bee in duel", FrogDuelRules.canSwatBug(fakeBee, listOf(angryFrog)))
    assertFalse("Swatting Fake Decoy Bee must NOT award a player point", FrogDuelRules.doesPlayerScoreInDuel(fakeBee, listOf(angryFrog)))

    // SUPER pest damage multiplier (1.5x) & bug flight speed difference (0.60x vs 1.35x)
    val baseEco = com.example.model.EcosystemState(
      hiddenHealth = 100f,
      groundSpawnCooldownSec = 99f,
      eggSpawnCooldownSec = 99f,
      woodpeckerCooldownSec = 99f,
      trunkBeastCooldownSec = 99f,
      sparrowCooldownSec = 99f,
    )
    val superDamageStep = com.example.model.EcosystemEngine.step(
      current = baseEco,
      treeLevel = 12,
      treeStage = TreeStage.ANCIENT,
      activeBugs = emptyList(),
      dt = 0.1f,
      isDuelActive = false,
      externalAttackDamage = 10f,
      externalAttackHits = 1,
      damageMultiplier = com.example.model.DifficultyTuningCatalog.SUPER.pestDamageMultiplier,
      nextUid = { 998L },
    )
    assertEquals("SUPER 1.5x pest damage turns 10f into 15f loss", 85f, superDamageStep.state.hiddenHealth, 0.05f)

    val rawBug = com.example.model.BugFlightEngine.createFlyingBug(
      uid = 700L,
      species = SpeciesId.BUTTERFLY,
      assignedNumber = 3,
      depthLayer = com.example.model.BugDepthLayer.MID,
      spawnDelaySec = 0f,
      forcedSpawnStyle = com.example.model.BugSpawnStyle.FAR_APPROACH,
      forcedSweepKind = com.example.model.BugSweepKind.HORIZONTAL_ARC,
      random = kotlin.random.Random(101),
    ).copy(
      entryProgress = 1f,
      flightPhase = 0.30f,
    )
    val testBug = com.example.model.BugFlightEngine.stepFlyingBug(
      bug = rawBug,
      dt = 0.01f,
      simTimeSec = 1.0f,
      treeStage = TreeStage.SAPLING,
      canPerchNow = false,
      forbidPerch = true,
      speedMultiplier = 1.0f,
      random = kotlin.random.Random(101),
    ).bug
    val slowStep = com.example.model.BugFlightEngine.stepFlyingBug(
      bug = testBug,
      dt = 0.25f,
      simTimeSec = 1.01f,
      treeStage = TreeStage.SAPLING,
      canPerchNow = false,
      forbidPerch = true,
      speedMultiplier = com.example.model.DifficultyTuningCatalog.GENTLE.bugSpeedMultiplier,
      random = kotlin.random.Random(102),
    ).bug
    val fastStep = com.example.model.BugFlightEngine.stepFlyingBug(
      bug = testBug,
      dt = 0.25f,
      simTimeSec = 1.01f,
      treeStage = TreeStage.SAPLING,
      canPerchNow = false,
      forbidPerch = true,
      speedMultiplier = com.example.model.DifficultyTuningCatalog.SUPER.bugSpeedMultiplier,
      random = kotlin.random.Random(102),
    ).bug
    val slowDist = kotlin.math.hypot(slowStep.normX - testBug.normX, slowStep.normY - testBug.normY)
    val fastDist = kotlin.math.hypot(fastStep.normX - testBug.normX, fastStep.normY - testBug.normY)
    assertTrue(
      "SUPER flightPhase delta (${fastStep.flightPhase - testBug.flightPhase}) must advance > 2x faster than GENTLE (${slowStep.flightPhase - testBug.flightPhase})",
      (fastStep.flightPhase - testBug.flightPhase) > (slowStep.flightPhase - testBug.flightPhase) * 2.0f,
    )
    assertTrue(
      "SUPER bug movement ($fastDist) must be noticeably faster than GENTLE ($slowDist)",
      fastDist > slowDist * 1.8f,
    )
  }

  @Test
  fun boulevardDifficultyColorTiersSpeedCountTwoAndLetterSeedRewardWork() {
    // 1. Progressive 3-tier color palette by mode & tree level
    assertEquals(
      4,
      com.example.model.BoulevardColorEngine.availableColorsFor(ParentDifficultyMode.GENTLE, 12).size,
    )
    assertEquals(
      4,
      com.example.model.BoulevardColorEngine.availableColorsFor(ParentDifficultyMode.DEFAULT, 6).size,
    )
    assertEquals(
      8,
      com.example.model.BoulevardColorEngine.availableColorsFor(ParentDifficultyMode.DEFAULT, 7).size,
    )
    val superColors = com.example.model.BoulevardColorEngine.availableColorsFor(ParentDifficultyMode.SUPER, 4)
    assertEquals(11, superColors.size)
    assertTrue(com.example.model.BoulevardCarColor.BROWN in superColors)
    assertTrue(com.example.model.BoulevardCarColor.BLACK in superColors)
    assertTrue(com.example.model.BoulevardCarColor.GRAY in superColors)

    // 2. Speed multiplier scaling: GENTLE < DEFAULT < SUPER
    assertTrue(
      com.example.model.BoulevardColorEngine.speedMultiplierFor(ParentDifficultyMode.GENTLE) <
        com.example.model.BoulevardColorEngine.speedMultiplierFor(ParentDifficultyMode.DEFAULT),
    )
    assertTrue(
      com.example.model.BoulevardColorEngine.speedMultiplierFor(ParentDifficultyMode.SUPER) >
        com.example.model.BoulevardColorEngine.speedMultiplierFor(ParentDifficultyMode.DEFAULT),
    )

    // 3. Wrong tap shakes gently with 0 XP; 5 correct taps award +10 XP each and 1 Hạt Chữ Cái on the 5th
    var uid = 20_000L
    val rng = kotlin.random.Random(77)
    var blvd = com.example.model.BoulevardColorEngine.createInitialState(
      random = rng,
      startUid = 1_000L,
      parentMode = ParentDifficultyMode.GENTLE,
      treeLevel = 5,
    )
    val wrongCar = blvd.cars.first { it.color != blvd.targetColor }
    val wrongTap = com.example.model.BoulevardColorEngine.onTapCar(
      state = blvd,
      carUid = wrongCar.uid,
      parentMode = ParentDifficultyMode.GENTLE,
      treeLevel = 5,
      random = rng,
    )!!
    assertFalse(wrongTap.matchedTarget)
    assertEquals(0, wrongTap.xpReward)
    assertTrue(wrongTap.nextState.cars.first { it.uid == wrongCar.uid }.shakeSec > 0f)
    blvd = wrongTap.nextState

    var earnedSeedCount = 0
    repeat(5) { stepIdx ->
      if (blvd.cars.none { it.color == blvd.targetColor && !it.alreadyCountedInRound }) {
        blvd = blvd.copy(
          cars = blvd.cars + com.example.model.BoulevardCar(
            uid = ++uid,
            color = blvd.targetColor,
            goingDown = true,
            depthT = 0.50f,
            speed = 0.20f,
            carStyle = stepIdx % 3,
          ),
        )
      }
      val matchCar = blvd.cars.first { it.color == blvd.targetColor && !it.alreadyCountedInRound }
      val res = com.example.model.BoulevardColorEngine.onTapCar(
        state = blvd,
        carUid = matchCar.uid,
        parentMode = ParentDifficultyMode.GENTLE,
        treeLevel = 5,
        random = rng,
      )!!
      assertTrue(res.matchedTarget)
      assertEquals(10, res.xpReward)
      assertTrue(res.nextState.cars.first { it.uid == matchCar.uid }.blinkLightSec > 0f)
      if (res.earnedLetterSeed) earnedSeedCount++
      blvd = res.nextState
    }
    assertEquals("Every 5 correct cars awards 1 Hạt Chữ Cái", 1, earnedSeedCount)
    assertEquals("Streak resets to 0 after earning seed", 0, blvd.correctStreakForSeed)

    // 4. SUPER mode count-2 mission requires 2 distinct cars of targetColor and ignores double-tap on same car
    var superState = com.example.model.BoulevardColorEngine.createInitialState(
      random = rng,
      startUid = 5_000L,
      parentMode = ParentDifficultyMode.SUPER,
      treeLevel = 8,
    )
    assertEquals(2, superState.requiredMatchCount)
    val firstRed = superState.cars.first { it.color == superState.targetColor }
    val secondRedUid = ++uid
    superState = superState.copy(
      cars = superState.cars + com.example.model.BoulevardCar(
        uid = secondRedUid,
        color = superState.targetColor,
        goingDown = false,
        depthT = 0.65f,
        speed = 0.20f,
        carStyle = 1,
      ),
    )
    val tap1 = com.example.model.BoulevardColorEngine.onTapCar(superState, firstRed.uid, ParentDifficultyMode.SUPER, 8, rng)!!
    assertTrue(tap1.matchedTarget)
    assertFalse("Round should NOT complete after 1 of 2 cars", tap1.roundCompleted)
    assertEquals(1, tap1.nextState.matchedInRound)

    val doubleTapSame = com.example.model.BoulevardColorEngine.onTapCar(tap1.nextState, firstRed.uid, ParentDifficultyMode.SUPER, 8, rng)!!
    assertFalse("Re-tapping already-counted car must not double-score", doubleTapSame.matchedTarget)
    assertEquals(0, doubleTapSame.xpReward)

    val tap2 = com.example.model.BoulevardColorEngine.onTapCar(doubleTapSame.nextState, secondRedUid, ParentDifficultyMode.SUPER, 8, rng)!!
    assertTrue(tap2.matchedTarget)
    assertTrue("Second distinct matching car completes SUPER count-2 round", tap2.roundCompleted)
    assertEquals(0, tap2.nextState.matchedInRound)
  }

  @Test
  fun streamLessonsCountingOrderSpatialClassificationAndTreeRewardsWork() {
    val rng = kotlin.random.Random(99)
    var uid = 30_000L

    // 1. GENTLE mode uses COUNT_ORDER 1..5
    var gentleStream = com.example.model.scenes.StreamMeadowEngine.buildRound(
      parentMode = ParentDifficultyMode.GENTLE,
      treeLevel = 10,
      roundNumber = 1,
      startUid = 1_000L,
      random = rng,
    )
    assertEquals(com.example.model.scenes.StreamLessonKind.COUNT_ORDER, gentleStream.lessonKind)
    assertEquals(5, gentleStream.totalNumbersInRound)

    // Out-of-order tap shakes gently without advancing
    val frog3 = gentleStream.frogs.first { it.assignedNumber == 3 }
    val wrongOrder = com.example.model.scenes.StreamMeadowEngine.onTapFrog(gentleStream, frog3.uid, { ++uid }, rng)!!
    assertFalse(wrongOrder.matched)
    assertTrue(wrongOrder.nextState.frogs.first { it.uid == frog3.uid }.shakeSec > 0f)
    assertEquals(1, wrongOrder.nextState.nextExpectedNumber)
    gentleStream = wrongOrder.nextState

    // Ascending taps 1..5 launch frogs onto lily pads with splashes and reward +15 XP & +10 HP on 5th
    var lastTap: com.example.model.scenes.StreamTapFrogResult? = null
    for (n in 1..5) {
      val f = gentleStream.frogs.first { it.assignedNumber == n }
      val res = com.example.model.scenes.StreamMeadowEngine.onTapFrog(gentleStream, f.uid, { ++uid }, rng)!!
      assertTrue("Frog #$n must match", res.matched)
      assertEquals(com.example.model.scenes.StreamFrogMode.HOPPING_TO_LILY, res.nextState.frogs.first { it.uid == f.uid }.mode)
      assertTrue(res.nextState.splashes.isNotEmpty())
      gentleStream = res.nextState
      lastTap = res
    }
    assertTrue(lastTap!!.roundCompleted)
    assertEquals(15, lastTap.completionXp)
    assertEquals(10f, lastTap.treeHpHeal, 0.01f)

    // 2. SPATIAL_TAP_SWIMMING in DEFAULT Lv 6+ round 2 keeps habitats stable and rewards +15 XP / +10 HP
    var swimRound = com.example.model.scenes.StreamMeadowEngine.buildRound(
      parentMode = ParentDifficultyMode.DEFAULT,
      treeLevel = 7,
      roundNumber = 2,
      startUid = 2_000L,
      random = rng,
    )
    assertEquals(com.example.model.scenes.StreamLessonKind.SPATIAL_TAP_SWIMMING, swimRound.lessonKind)
    val initialSwimCount = swimRound.frogs.count { it.isInWaterHabitat }
    assertEquals(initialSwimCount, swimRound.spatialTargetCount)
    repeat(30) {
      swimRound = com.example.model.scenes.StreamMeadowEngine.stepWithEvents(
        state = swimRound,
        dt = 0.05f,
        nextUid = { ++uid },
        parentMode = ParentDifficultyMode.DEFAULT,
        treeLevel = 7,
        random = rng,
      ).nextState
    }
    assertEquals(
      "Swimming count must remain fair & stable during SPATIAL_TAP_SWIMMING",
      initialSwimCount,
      swimRound.frogs.count { it.isInWaterHabitat },
    )
    val grassFrog = swimRound.frogs.first { it.isInGrassHabitat }
    val wrongGrassTap = com.example.model.scenes.StreamMeadowEngine.onTapFrog(swimRound, grassFrog.uid, { ++uid }, rng)!!
    assertFalse(wrongGrassTap.matched)
    swimRound = wrongGrassTap.nextState

    var swimFinish: com.example.model.scenes.StreamTapFrogResult? = null
    swimRound.frogs.filter { it.isInWaterHabitat }.forEach { sf ->
      val r = com.example.model.scenes.StreamMeadowEngine.onTapFrog(swimRound, sf.uid, { ++uid }, rng)!!
      assertTrue(r.matched)
      swimRound = r.nextState
      swimFinish = r
    }
    assertTrue(swimFinish!!.roundCompleted)
    assertEquals(15, swimFinish!!.completionXp)
    assertEquals(10f, swimFinish!!.treeHpHeal, 0.01f)

    // 3. SPATIAL_COUNT_GRASS in SUPER round 2 provides 4 choices containing exact grass count and rewards +15 XP / +10 HP
    val grassRound = com.example.model.scenes.StreamMeadowEngine.buildRound(
      parentMode = ParentDifficultyMode.SUPER,
      treeLevel = 9,
      roundNumber = 2,
      startUid = 3_000L,
      random = rng,
    )
    assertEquals(com.example.model.scenes.StreamLessonKind.SPATIAL_COUNT_GRASS, grassRound.lessonKind)
    val exactGrass = grassRound.frogs.count { it.isInGrassHabitat }
    assertEquals(exactGrass, grassRound.spatialTargetCount)
    assertTrue("Exact grass count must appear in answer choices", exactGrass in grassRound.countChoices)

    val wrongChoice = grassRound.countChoices.first { it != exactGrass }
    val wrongAns = com.example.model.scenes.StreamMeadowEngine.onSelectGrassCountAnswer(grassRound, wrongChoice) { ++uid }
    assertFalse(wrongAns.matched)
    assertEquals(0, wrongAns.completionXp)

    val rightAns = com.example.model.scenes.StreamMeadowEngine.onSelectGrassCountAnswer(wrongAns.nextState, exactGrass) { ++uid }
    assertTrue(rightAns.matched)
    assertTrue(rightAns.roundCompleted)
    assertEquals(15, rightAns.completionXp)
    assertEquals(10f, rightAns.treeHpHeal, 0.01f)
  }

  @Test
  fun reverseOrderWaveActivatesCrownRuleAndAcceptsOnlyMaxNumber() {
    // 1. Lv 9+ in DEFAULT & SUPER activates DESCENDING on odd waveIndex (isReverseOrderWave == true),
    //    returns to normal ASCENDING on the following wave, and stays disabled in GENTLE.
    val defaultLv9Reverse = com.example.model.NumberWavePlanner.planLessonWave(
      treeLevel = 9,
      parentMode = ParentDifficultyMode.DEFAULT,
      waveIndex = 1,
      random = Random(91),
    )
    assertEquals(com.example.model.FeedRuleMode.DESCENDING, defaultLv9Reverse.feedRule)
    assertTrue(
      "WorldUiState.isReverseOrderWave must be true when DESCENDING",
      com.example.model.WorldUiState(currentFeedRule = defaultLv9Reverse.feedRule).isReverseOrderWave,
    )

    val defaultLv9Normal = com.example.model.NumberWavePlanner.planLessonWave(
      treeLevel = 9,
      parentMode = ParentDifficultyMode.DEFAULT,
      waveIndex = 2,
      random = Random(91),
    )
    assertEquals(com.example.model.FeedRuleMode.ASCENDING, defaultLv9Normal.feedRule)
    assertFalse(
      "WorldUiState.isReverseOrderWave must return false once back to ASCENDING",
      com.example.model.WorldUiState(currentFeedRule = defaultLv9Normal.feedRule).isReverseOrderWave,
    )

    val gentleLv9 = com.example.model.NumberWavePlanner.planLessonWave(
      treeLevel = 9,
      parentMode = ParentDifficultyMode.GENTLE,
      waveIndex = 1,
      random = Random(91),
    )
    assertEquals(com.example.model.FeedRuleMode.ASCENDING, gentleLv9.feedRule)
    assertFalse(
      "GENTLE mode must keep isReverseOrderWave disabled",
      com.example.model.WorldUiState(currentFeedRule = gentleLv9.feedRule).isReverseOrderWave,
    )

    // 2. Under DESCENDING, tree ONLY accepts value >= max(numbers on grass)
    val groundNumbers = listOf(4, 9, 12, 7)
    val rejectSmaller = com.example.model.NumberWavePlanner.evaluateTreeFeed(
      tokenValue = 9,
      groundNumberValues = groundNumbers,
      feedRule = com.example.model.FeedRuleMode.DESCENDING,
    )
    assertFalse("Value 9 must be rejected when max on grass is 12", rejectSmaller.accepted)
    assertEquals(12, rejectSmaller.expectedValue)

    val acceptLargest = com.example.model.NumberWavePlanner.evaluateTreeFeed(
      tokenValue = 12,
      groundNumberValues = groundNumbers,
      feedRule = com.example.model.FeedRuleMode.DESCENDING,
    )
    assertTrue("Value 12 (>= max) must be accepted in Reverse Order Wave", acceptLargest.accepted)
  }

  @Test
  fun rainMelodyEngineSpawnsCloudsPlaysPentatonicScaleAndHealsTreeWithRainbowRain() {
    var uid = 9_000L
    val rng = Random(2026)

    // 1. Verify exact 5-note pentatonic marimba frequencies (C5, D5, E5, G5, A5)
    assertEquals(
      listOf(523.25, 587.33, 659.25, 783.99, 880.00),
      com.example.audio.AudioFeedbackManager.PENTATONIC_MARIMBA_HZ.toList(),
    )

    // 2. Does NOT spawn when hiddenHealth >= 55f, raining, or during duel
    val healthyState = com.example.model.RainMelodyEngine.step(
      state = com.example.model.RainMelodyState(),
      dt = 0.05f,
      hiddenHealth = 60f,
      weatherProgress = 0.10f,
      isTreeDead = false,
      isRebirthingTree = false,
      isDuelActive = false,
      parentMode = ParentDifficultyMode.DEFAULT,
      nextUid = { ++uid },
      random = rng,
    )
    assertTrue("Should not spawn when hiddenHealth >= 55f", healthyState.clouds.isEmpty())

    val rainyState = com.example.model.RainMelodyEngine.step(
      state = com.example.model.RainMelodyState(),
      dt = 0.05f,
      hiddenHealth = 40f,
      weatherProgress = 0.60f,
      isTreeDead = false,
      isRebirthingTree = false,
      isDuelActive = false,
      parentMode = ParentDifficultyMode.DEFAULT,
      nextUid = { ++uid },
      random = rng,
    )
    assertTrue("Should not spawn while already raining", rainyState.clouds.isEmpty())

    // 3. Difficulty cloud ranges: GENTLE (disabled / empty), DEFAULT (4 distinct in 1..9), SUPER (4 +/- expressions)
    val gentleClouds = com.example.model.RainMelodyEngine.buildClouds(ParentDifficultyMode.GENTLE, { ++uid }, rng)
    assertTrue("GENTLE mode must disable number-showing clouds", gentleClouds.isEmpty())
    val gentleStep = com.example.model.RainMelodyEngine.step(
      state = com.example.model.RainMelodyState(),
      dt = 0.05f,
      hiddenHealth = 35f,
      weatherProgress = 0.10f,
      isTreeDead = false,
      isRebirthingTree = false,
      isDuelActive = false,
      parentMode = ParentDifficultyMode.GENTLE,
      nextUid = { ++uid },
      random = rng,
    )
    assertTrue("GENTLE RainMelodyEngine.step must never spawn number clouds", gentleStep.clouds.isEmpty())

    val defaultClouds = com.example.model.RainMelodyEngine.buildClouds(ParentDifficultyMode.DEFAULT, { ++uid }, rng)
    assertEquals(4, defaultClouds.map { it.numericValue }.distinct().size)
    assertTrue(defaultClouds.all { it.numericValue in 1..9 })

    val superClouds = com.example.model.RainMelodyEngine.buildClouds(ParentDifficultyMode.SUPER, { ++uid }, rng)
    assertEquals(4, superClouds.map { it.numericValue }.distinct().size)
    assertTrue("SUPER clouds must display +/- math expressions", superClouds.all { it.displayLabel.contains('+') || it.displayLabel.contains('-') })

    // 4. Spawns when hiddenHealth < 55f & sunny, wrong tap shakes without reset, ascending 4 taps trigger 10s Rainbow Rain & +25 HP
    var melodyState = com.example.model.RainMelodyEngine.step(
      state = com.example.model.RainMelodyState(),
      dt = 0.05f,
      hiddenHealth = 42f,
      weatherProgress = 0.12f,
      isTreeDead = false,
      isRebirthingTree = false,
      isDuelActive = false,
      parentMode = ParentDifficultyMode.DEFAULT,
      nextUid = { ++uid },
      random = rng,
    )
    assertEquals(4, melodyState.clouds.size)

    val sortedClouds = melodyState.clouds.sortedBy { it.numericValue }
    val wrongTap = com.example.model.RainMelodyEngine.onTapCloud(melodyState, sortedClouds[2].uid)!!
    assertFalse(wrongTap.matched)
    assertTrue(wrongTap.nextState.clouds.first { it.uid == sortedClouds[2].uid }.shakeSec > 0f)
    melodyState = wrongTap.nextState

    val playedNotes = mutableListOf<Int>()
    var completionResult: com.example.model.RainMelodyTapResult? = null
    sortedClouds.forEach { cloud ->
      val res = com.example.model.RainMelodyEngine.onTapCloud(melodyState, cloud.uid)!!
      assertTrue(res.matched)
      playedNotes += res.pentatonicNoteIndex!!
      melodyState = res.nextState
      completionResult = res
    }
    assertEquals(listOf(0, 1, 2, 4), playedNotes)
    assertTrue(completionResult!!.completedAllFour)
    assertEquals(25f, completionResult!!.treeHpHeal, 0.01f)
    assertEquals(10f, melodyState.rainbowRainRemainingSec, 0.01f)
    assertTrue(melodyState.isRainbowRainActive)
    assertTrue(melodyState.clouds.isEmpty())
  }

  @Test
  fun nightFireflyFlashlightActivatesAtNightLv5BoostsWithOwlAndDropsRareLettersFor10Xp() {
    var uid = 11_000L
    val rng = Random(77)

    // 1. Inactive during daytime or below Lv 5
    assertFalse(
      com.example.model.NightFireflyEngine.isNightFireflyActive(
        dayNightProgress = 0.25f,
        treeLevel = 8,
        isTreeDead = false,
        isRebirthingTree = false,
        isDuelActive = false,
      ),
    )
    assertFalse(
      com.example.model.NightFireflyEngine.isNightFireflyActive(
        dayNightProgress = 0.80f,
        treeLevel = 4,
        isTreeDead = false,
        isRebirthingTree = false,
        isDuelActive = false,
      ),
    )
    assertTrue(
      com.example.model.NightFireflyEngine.isNightFireflyActive(
        dayNightProgress = 0.72f,
        treeLevel = 5,
        isTreeDead = false,
        isRebirthingTree = false,
        isDuelActive = false,
      ),
    )

    // 2. Spawns 3 fireflies normally vs 4 fireflies + wider flashlight beam when Cú Đêm ("tame_owl") is tamed
    val normalSpawn = com.example.model.NightFireflyEngine.step(
      state = com.example.model.NightFlashlightState(spawnCooldownSec = 0f),
      dt = 0.05f,
      dayNightProgress = 0.85f,
      treeLevel = 6,
      treeStage = TreeStage.SAPLING,
      hasTamedOwl = false,
      isTreeDead = false,
      isRebirthingTree = false,
      isDuelActive = false,
      nextUid = { ++uid },
      pickRareLetter = { "Ă" },
      random = rng,
    )
    assertEquals(3, normalSpawn.nextState.fireflies.size)

    val owlSpawn = com.example.model.NightFireflyEngine.step(
      state = com.example.model.NightFlashlightState(spawnCooldownSec = 0f),
      dt = 0.05f,
      dayNightProgress = 0.85f,
      treeLevel = 8,
      treeStage = TreeStage.WOODY_MATURE,
      hasTamedOwl = true,
      isTreeDead = false,
      isRebirthingTree = false,
      isDuelActive = false,
      nextUid = { ++uid },
      pickRareLetter = { "Ư" },
      random = rng,
    )
    assertEquals(4, owlSpawn.nextState.fireflies.size)
    assertTrue(
      "Tamed Owl must widen the golden flashlight beam radius",
      com.example.model.NightFireflyEngine.beamRadiusNorm(hasTamedOwl = true) >
        com.example.model.NightFireflyEngine.beamRadiusNorm(hasTamedOwl = false),
    )

    // 3. Shining the finger flashlight beam over a hidden firefly illuminates it and drops its rare letter (+10 XP)
    val targetFirefly = owlSpawn.nextState.fireflies.first()
    val aimedState = com.example.model.NightFireflyEngine.updateFlashlight(
      state = owlSpawn.nextState,
      active = true,
      normX = targetFirefly.normX,
      normY = targetFirefly.normY,
    )
    val revealed = com.example.model.NightFireflyEngine.step(
      state = aimedState,
      dt = 0.05f,
      dayNightProgress = 0.85f,
      treeLevel = 8,
      treeStage = TreeStage.WOODY_MATURE,
      hasTamedOwl = true,
      isTreeDead = false,
      isRebirthingTree = false,
      isDuelActive = false,
      nextUid = { ++uid },
      pickRareLetter = { "Ư" },
      random = rng,
    )
    assertTrue("Illuminating a firefly must emit a NightFireflyDropEvent", revealed.revealedDrops.isNotEmpty())
    assertEquals("Ư", revealed.revealedDrops.first().letterChar)
    assertEquals(10, com.example.model.NightFireflyEngine.FIREFLY_LETTER_XP)
    assertTrue(
      "Illuminated firefly must transition into bursting flare state",
      revealed.nextState.fireflies.first { it.uid == targetFirefly.uid }.isBursting,
    )
  }

  @Test
  fun birdCanvasControllerLocksDeltaTimeFpsPreservesLandingFrameAndAnchorsBottomCenter() {
    // 1. Object-style resource configuration for updated 4000x1600 (5x2) /assets/bird/fly.png, perch.png, hop.png
    val flySpec = com.example.model.BirdSpriteAssetsConfig.specFor(com.example.model.BirdAnimationState.FLYING)
    val landSpec = com.example.model.BirdSpriteAssetsConfig.specFor(com.example.model.BirdAnimationState.LANDING)
    val perchSpec = com.example.model.BirdSpriteAssetsConfig.specFor(com.example.model.BirdAnimationState.PERCHED)
    val hopSpec = com.example.model.BirdSpriteAssetsConfig.specFor(com.example.model.BirdAnimationState.HOPPING)
    assertEquals("/assets/bird/fly.png", flySpec.assetPath)
    assertEquals(5, flySpec.columns)
    assertEquals(2, flySpec.rows)
    assertEquals(10, flySpec.totalFrames)
    assertEquals(46, flySpec.fps)
    assertEquals(0..8, flySpec.startFrame..flySpec.endFrame)
    assertTrue(flySpec.pingPong)
    assertEquals(0.82f, flySpec.footBaselineFraction, 0.001f)
    assertEquals(60, landSpec.fps)
    assertEquals(0..8, landSpec.startFrame..landSpec.endFrame)
    assertTrue(landSpec.pingPong)
    assertEquals(0.82f, landSpec.footBaselineFraction, 0.001f)
    assertEquals("/assets/bird/jump.png", perchSpec.assetPath)
    assertEquals("/assets/bird/fly.png", perchSpec.effectivePath(hasCustomAsset = false))
    assertEquals(3, perchSpec.effectiveStartFrame(hasCustomAsset = false))
    assertEquals(0.82f, perchSpec.effectiveFootBaselineFraction(hasCustomAsset = false), 0.001f)
    assertEquals("/assets/bird/jump.png", perchSpec.effectivePath(hasCustomAsset = true))
    assertEquals("/assets/bird/jump.png", hopSpec.assetPath)

    // 2. Refresh-rate invariance (60Hz vs 120Hz dtMs) + ping-pong 0..8..0 never enters blank cell 9
    var s60 = com.example.model.BirdCanvasController.startFlight(
      fromXPx = 0f,
      fromYPx = 300f,
      toXPx = 600f,
      toYPx = 300f,
      cruiseSpeedPxPerSec = 300f,
    )
    var s120 = s60
    val seenFrames = mutableSetOf<Int>()
    val frameTrace = mutableListOf<Int>()
    repeat(30) {
      s60 = com.example.model.BirdCanvasController.step(s60, dtMs = 1000f / 60f)
      seenFrames += s60.currentFrame
      frameTrace += s60.currentFrame
    }
    repeat(60) {
      s120 = com.example.model.BirdCanvasController.step(s120, dtMs = 1000f / 120f)
    }
    assertTrue("FLYING must never enter blank cell 9: $seenFrames", seenFrames.none { it >= 9 })
    assertTrue("Ping-pong flap must reach upstroke peak 8 and bounce smoothly: $frameTrace", 8 in seenFrames && 7 in seenFrames)
    assertEquals(s60.currentFrame, s120.currentFrame)
    assertEquals(s60.frameDirection, s120.frameDirection)
    assertEquals(s60.xPx, s120.xPx, 1.5f)

    // Explicit ping-pong bounce check: 8 -> 7 (reverses) and 0 -> 1 (reverses)
    assertEquals(7 to -1, com.example.model.BirdCanvasController.advanceFrameIndex(8, 1, 0, 8, loop = true, pingPong = true))
    assertEquals(1 to 1, com.example.model.BirdCanvasController.advanceFrameIndex(0, -1, 0, 8, loop = true, pingPong = true))

    // 3. Entering <=100px landing zone triggers LANDING, eases out smoothly, preserves currentFrame, and perches at frame 3
    var approaching = com.example.model.BirdCanvasController.startFlight(
      fromXPx = 200f,
      fromYPx = 240f,
      toXPx = 400f,
      toYPx = 240f,
      cruiseSpeedPxPerSec = 320f,
      initialFrame = 4,
    )
    var sawLanding = false
    var landingInitialFrame = -1
    var steps = 0
    while (approaching.state != com.example.model.BirdAnimationState.PERCHED && steps < 200) {
      val prevFrame = approaching.currentFrame
      val prevState = approaching.state
      approaching = com.example.model.BirdCanvasController.step(approaching, dtMs = 16.6667f)
      if (prevState == com.example.model.BirdAnimationState.FLYING &&
        approaching.state == com.example.model.BirdAnimationState.LANDING
      ) {
        sawLanding = true
        landingInitialFrame = prevFrame
        // Seamless transition preserves wing phase (at most 1 frame step along ping-pong direction)
        assertTrue(
          "FLYING->LANDING must preserve seamless wing phase (prev=$prevFrame, next=${approaching.currentFrame})",
          kotlin.math.abs(approaching.currentFrame - prevFrame) <= 1,
        )
      }
      steps += 1
    }
    assertTrue("Bird must pass through 100px LANDING ease-out phase ($landingInitialFrame)", sawLanding)
    assertEquals(com.example.model.BirdAnimationState.PERCHED, approaching.state)
    assertEquals(3, approaching.currentFrame)
    assertEquals(400f, approaching.xPx, 0.01f)
    assertEquals(240f, approaching.yPx, 0.01f)

    // 4. Source crop for 4000x1600 (5x2) yields exact 800x800 tiles & bottom-center foot baseline anchors claws cleanly
    val srcFrame8 = com.example.model.BirdCanvasController.computeFrameSourceRect(
      frameIndex = 8,
      sheetWidthPx = 4000,
      sheetHeightPx = 1600,
      columns = 5,
      rows = 2,
    )
    assertEquals(2400, srcFrame8.x)
    assertEquals(800, srcFrame8.y)
    assertEquals(800, srcFrame8.width)
    assertEquals(800, srcFrame8.height)

    val dst = com.example.model.BirdCanvasController.computeBottomCenterDstRect(
      anchorXPx = 400f,
      anchorYPx = 240f,
      drawWidthPx = 100f,
      drawHeightPx = 100f,
      footBaselineFraction = 0.82f,
    )
    assertEquals(350, dst.left)
    assertEquals(158, dst.top)
    assertEquals(400, dst.left + dst.width / 2)

    // Beak tip aligns with fly.png (0.780, 0.464) shifted by footBaselineFraction=0.82f and mirrors when facing left
    val (beakRightX, beakRightY) = com.example.model.BirdCanvasController.computeBeakPointPx(dst, flipHorizontally = false)
    val (beakLeftX, beakLeftY) = com.example.model.BirdCanvasController.computeBeakPointPx(dst, flipHorizontally = true)
    assertEquals(350f + 78.0f, beakRightX, 0.05f)
    assertEquals(158f + 46.4f, beakRightY, 0.05f)
    assertEquals(350f + 22.0f, beakLeftX, 0.05f)
    assertEquals(beakRightY, beakLeftY, 0.05f)

    // 5. Hopping placeholder state ready for hop.png
    val hopping = com.example.model.BirdCanvasController.triggerHopOnBranch(approaching, toXPx = 445f, toYPx = 232f)
    assertEquals(com.example.model.BirdAnimationState.HOPPING, hopping.state)
  }

  @Test
  fun level9BugsFlyBelowTallCanopyAndFrogsObeySubCanopyAndZoomedViewportLimits() {
    val rng = Random(9101)
    // 1. Default BugFlightBounds spans y in 0.17f..0.58f; Level 9 tall canopy pushes minY down below canopy (>= 0.38f)
    assertEquals(0.17f, com.example.model.BugFlightBounds.DEFAULT.minY, 0.0001f)
    assertEquals(0.58f, com.example.model.BugFlightBounds.DEFAULT.maxY, 0.0001f)
    val lv9Bounds = BugFlightEngine.flightBoundsFor(treeLevel = 9, treeStage = TreeStage.WOODY_MATURE)
    assertTrue("Lv 9 bug ceiling (${lv9Bounds.minY}) must stay below tall canopy", lv9Bounds.minY >= 0.38f)
    val lv9Bug = BugFlightEngine.createFlyingBug(
      uid = 1L,
      species = SpeciesId.BUTTERFLY,
      assignedNumber = 3,
      depthLayer = BugDepthLayer.MID,
      flightBounds = lv9Bounds,
      random = rng,
    )
    assertTrue("Lv 9 bug spawn Y (${lv9Bug.normY}) must stay below canopy", lv9Bug.normY >= lv9Bounds.minY)
    // Verify isotropic flight distance: horizontal normX advance scales inversely with aspectRatio (16:9 vs 20:9)
    val horizontalBug = lv9Bug.copy(
      spawnDelaySec = 0f,
      entryProgress = 1f,
      isApproachingPerch = false,
      isPerchedOnTree = false,
      onTreeTrunk = false,
      flightPhase = 0f,
      curveStartX = 0.25f,
      curveStartY = 0.50f,
      curveCtrl1X = 0.40f,
      curveCtrl1Y = 0.50f,
      curveCtrl2X = 0.60f,
      curveCtrl2Y = 0.50f,
      curveEndX = 0.75f,
      curveEndY = 0.50f,
    )
    val step16x9 = BugFlightEngine.stepFlyingBug(
      bug = horizontalBug,
      dt = 0.10f,
      simTimeSec = 1.0f,
      treeStage = TreeStage.SAPLING,
      canPerchNow = false,
      random = rng,
      flightBounds = lv9Bounds,
      aspectRatio = 1.78f,
    )
    val step20x9 = BugFlightEngine.stepFlyingBug(
      bug = horizontalBug,
      dt = 0.10f,
      simTimeSec = 1.0f,
      treeStage = TreeStage.SAPLING,
      canPerchNow = false,
      random = rng,
      flightBounds = lv9Bounds,
      aspectRatio = 800f / 360f,
    )
    assertTrue("20:9 normalized horizontal flight phase must be narrower than 16:9 to keep dp speed isotropic", step20x9.bug.flightPhase < step16x9.bug.flightPhase)

    // High-canopy bug is rejected for frogs at Lv 9
    val highCanopyBug = lv9Bug.copy(normY = 0.24f, isWaveBug = true, spawnDelaySec = 0f)
    assertFalse(
      "Frog must not target high-canopy bugs at Level 9",
      FrogDuelRules.isFrogCatchableBug(
        bug = highCanopyBug,
        frogNormX = 0.42f,
        frogNormY = DepthLane.FOREGROUND.groundY,
        treeLevel = 9,
      ),
    )

    // 2. Lv 10+ zoomed Frog Duel viewport centers near trunk/roots and excludes out-of-frame bugs from frogs
    val duelVp = com.example.model.FrogDuelCameraViewport.forState(
      isDuelActive = true,
      treeLevel = 12,
      cameraZoom = 1.20f,
    )
    assertTrue("Lv 10+ Frog Duel must activate zoomed camera viewport", duelVp != null && duelVp.zoomScale > 1.5f)
    val zoomedBounds = BugFlightEngine.flightBoundsFor(
      treeLevel = 12,
      treeStage = TreeStage.ANCIENT,
      duelViewport = duelVp,
    )
    val duelBug = BugFlightEngine.createFlyingBug(
      uid = 2L,
      species = SpeciesId.LADYBUG,
      assignedNumber = 5,
      depthLayer = BugDepthLayer.NEAR,
      flightBounds = zoomedBounds,
      random = rng,
    )
    assertTrue(
      "Lv 10+ duel bug end waypoint (${duelBug.curveEndX}, ${duelBug.curveEndY}) must stay inside zoomed viewport",
      duelVp!!.visibleBounds.contains(duelBug.curveEndX, duelBug.curveEndY),
    )

    val outOfFrameBug = duelBug.copy(normX = 0.04f, normY = 0.20f, spawnDelaySec = 0f, entryProgress = 1f)
    assertFalse(
      "Frog must NOT catch bugs outside the zoomed visible screen",
      FrogDuelRules.isFrogCatchableBug(
        bug = outOfFrameBug,
        frogNormX = 0.50f,
        frogNormY = DepthLane.FOREGROUND.groundY,
        treeLevel = 12,
        visibleBounds = duelVp.visibleBounds,
        isFrogDuelZoomed = true,
      ),
    )
    val inFrameBug = duelBug.copy(
      normX = 0.50f,
      normY = (duelVp.visibleMinY + duelVp.visibleMaxY) * 0.50f,
      spawnDelaySec = 0f,
      entryProgress = 1f,
    )
    assertTrue(
      "Frog MUST catch detailed bugs inside the zoomed visible screen",
      FrogDuelRules.isFrogCatchableBug(
        bug = inFrameBug,
        frogNormX = 0.50f,
        frogNormY = DepthLane.FOREGROUND.groundY,
        treeLevel = 12,
        visibleBounds = duelVp.visibleBounds,
        isFrogDuelZoomed = true,
      ),
    )
  }

  @Test
  fun frogSpritesheetSyncs46FpsSmallHop1x3Takeoff3FpsIdleAndZoomScaling() {
    // 1. 5x5 Jump.png config: JUMPING @ 40 FPS (0..24), IDLE fallback @ 3 FPS (1x1, 2x1, 3x1 = 0..2), faces LEFT
    val jumpSpec = com.example.model.FrogSpriteAssetsConfig.specFor(com.example.model.FrogAnimationState.JUMPING)
    val idleSpec = com.example.model.FrogSpriteAssetsConfig.specFor(com.example.model.FrogAnimationState.IDLE)
    assertEquals("/assets/Frog/Jump.png", jumpSpec.assetPath)
    assertEquals("Frog/Jump.png", com.example.model.FrogSpriteAssetsConfig.resolveAndroidAssetPath(jumpSpec.assetPath))
    assertEquals(5, jumpSpec.columns)
    assertEquals(5, jumpSpec.rows)
    assertEquals(25, jumpSpec.totalFrames)
    assertEquals(40, jumpSpec.fps)
    assertEquals(0..24, jumpSpec.startFrame..jumpSpec.endFrame)
    assertFalse(jumpSpec.spritesheetFacesRight)

    assertEquals("/assets/Frog/Jump.png", idleSpec.effectivePath(hasCustomAsset = false))
    assertEquals(0..2, idleSpec.effectiveStartFrame(false)..idleSpec.effectiveEndFrame(false))
    assertEquals(3, idleSpec.effectiveFps(false))

    // 2. Exact grid coordinate mapping: 1x1=0, 2x1=1, 3x1=2, 5x2=9 (takeoff), 4x4=18 (touchdown)
    assertEquals(0, com.example.model.FrogCanvasController.frameIndexForGridCoord(1, 1))
    assertEquals(1, com.example.model.FrogCanvasController.frameIndexForGridCoord(2, 1))
    assertEquals(2, com.example.model.FrogCanvasController.frameIndexForGridCoord(3, 1))
    assertEquals(9, com.example.model.FrogCanvasController.frameIndexForGridCoord(5, 2))
    assertEquals(9, com.example.model.FrogCanvasController.TAKEOFF_FRAME_INDEX)
    assertEquals(18, com.example.model.FrogCanvasController.frameIndexForGridCoord(4, 4))
    assertEquals(18, com.example.model.FrogCanvasController.TOUCHDOWN_FRAME_INDEX)

    // 3. Before frame 9 (hopProgress <= 0.36f) frog feet stay planted on grass; airborne spans 0.36f..0.72f
    assertEquals(0f, com.example.model.FrogCanvasController.airborneProgress(0.00f), 0.0001f)
    assertEquals(0f, com.example.model.FrogCanvasController.airborneProgress(0.35f), 0.0001f)
    assertEquals(0f, com.example.model.FrogCanvasController.airborneProgress(0.36f), 0.0001f)
    assertEquals(9, com.example.model.FrogCanvasController.jumpFrameForProgress(0.36f))
    assertTrue(com.example.model.FrogCanvasController.airborneProgress(0.54f) in 0.45f..0.55f)
    assertEquals(1f, com.example.model.FrogCanvasController.airborneProgress(0.72f), 0.0001f)
    assertEquals(18, com.example.model.FrogCanvasController.jumpFrameForProgress(0.72f))

    // Verify FrogMotionEngine keeps frog planted during crouch (< 0.36f), lifts off after 0.36f, and uses 0.62s small / 0.68s large hop durations
    assertEquals(0.62f, com.example.model.FrogCanvasController.SMALL_HOP_DURATION_SEC, 0.0001f)
    assertEquals(0.68f, com.example.model.FrogCanvasController.LARGE_HOP_DURATION_SEC, 0.0001f)
    val smallFrog = ActiveFrog(
      uid = 99L,
      isLarge = false,
      normX = 0.30f,
      normY = DepthLane.FOREGROUND.groundY,
      depthLane = DepthLane.FOREGROUND,
      hopStartLane = DepthLane.FOREGROUND,
      hopStartX = 0.30f,
      hopTargetX = 0.50f,
      hopProgress = 0f,
      hopDurationSec = com.example.model.FrogCanvasController.SMALL_HOP_DURATION_SEC,
      hopPeakHeight = 0.07f,
      isHopping = true,
      facingRight = true,
    )
    assertEquals(0.62f, smallFrog.hopDurationSec, 0.0001f)
    // Advance ~0.18s (~29% progress, crouch < 0.36f) -> still planted firmly on grass!
    var stepped = listOf(smallFrog)
    repeat(11) {
      stepped = com.example.model.FrogMotionEngine.stepFrogs(stepped, 1f / 60f, TreeStage.SAPLING, Random(1))
    }
    assertTrue("Crouch phase must still be before 0.36f takeoff", stepped.first().hopProgress < 0.36f)
    assertEquals("Feet must not slide horizontally before takeoff", 0.30f, stepped.first().normX, 0.0001f)
    assertEquals("Feet must not lift off grass before takeoff", DepthLane.FOREGROUND.groundY, stepped.first().normY, 0.0001f)

    // Advance to mid-air (~53% progress) -> airborne!
    repeat(9) {
      stepped = com.example.model.FrogMotionEngine.stepFrogs(stepped, 1f / 60f, TreeStage.SAPLING, Random(1))
    }
    assertTrue("After takeoff, frog must travel forward in air", stepped.first().normX > 0.34f)
    assertTrue("After takeoff, frog must rise above groundY", stepped.first().normY < DepthLane.FOREGROUND.groundY - 0.03f)

    // 4. 3 FPS Delta-Time idle locks identically across 60Hz and 120Hz and cycles strictly 0 -> 1 -> 2 -> 0
    var f60 = 0
    var a60 = 0f
    var f120 = 0
    var a120 = 0f
    val seenIdle = mutableSetOf<Int>()
    repeat(70) { // ~1.167s (> 3 frames at 3 FPS)
      val r = com.example.model.FrogCanvasController.stepIdleFrame(f60, a60, dtMs = 1000f / 60f)
      f60 = r.first
      a60 = r.second
      seenIdle += f60
    }
    repeat(140) {
      val r = com.example.model.FrogCanvasController.stepIdleFrame(f120, a120, dtMs = 1000f / 120f)
      f120 = r.first
      a120 = r.second
    }
    assertEquals(setOf(0, 1, 2), seenIdle)
    assertEquals(f60, f120)

    // 5. Zoom-matched cell scaling preserves monotonic scaling across the 2-View zoom milestones for 4096x4096
    val zooms = listOf(1.80f, 1.54f, 1.30f, 1.22f, 1.08f, 0.90f, 0.85f)
    val widths4096 = zooms.map { z ->
      val visPx = com.example.model.EntityWorldScaleConfig.computeDisplaySizePx(
        baseWorldUnits = com.example.model.EntityWorldScaleConfig.baseWorldUnitsFor(SpeciesId.SMALL_FROG),
        cameraZoom = z,
        screenHeightPx = 1080f,
        depthLane = DepthLane.FOREGROUND,
        density = 3.0f,
      )
      com.example.model.FrogCanvasController.computeZoomScaledCellSizePx(visPx, isLarge = false, cellWidthPx = 819, cellHeightPx = 819).first
    }
    for (i in 1 until widths4096.size) {
      assertTrue("Frog sprite must scale down strictly across zoom levels", widths4096[i] < widths4096[i - 1])
    }
    val crop1x3 = com.example.model.FrogCanvasController.computeFrameSourceRect(10, sheetWidthPx = 4096, sheetHeightPx = 4096)
    assertEquals(0, crop1x3.x)
    assertEquals(1638, crop1x3.y)
    assertTrue(crop1x3.width in 818..820 && crop1x3.height in 818..820)
  }

  @Test
  fun woodpeckerControllerDrives21FpsFly20FpsStartThenContinuousKnockAnd1x1Stop() {
    val flySpec = com.example.model.WoodpeckerSpriteAssetsConfig.specFor(com.example.model.WoodpeckerAnimationState.FLYING)
    val startKnockSpec = com.example.model.WoodpeckerSpriteAssetsConfig.specFor(com.example.model.WoodpeckerAnimationState.START_KNOCKING)
    val contKnockSpec = com.example.model.WoodpeckerSpriteAssetsConfig.specFor(com.example.model.WoodpeckerAnimationState.CONTINUOUS_KNOCKING)
    val stopSpec = com.example.model.WoodpeckerSpriteAssetsConfig.specFor(com.example.model.WoodpeckerAnimationState.STOPPED)

    // 1. Verify exact grid layouts, frame rates, and natural facing direction (LEFT)
    assertEquals("/assets/gokien/fly.png", flySpec.assetPath)
    assertEquals(2, flySpec.columns)
    assertEquals(2, flySpec.rows)
    assertEquals(4, flySpec.totalFrames)
    assertEquals(21, flySpec.fps)
    assertFalse(flySpec.spritesheetFacesRight)

    assertEquals("/assets/gokien/knock.png", startKnockSpec.assetPath)
    assertEquals(3, startKnockSpec.columns)
    assertEquals(2, startKnockSpec.rows)
    assertEquals(6, startKnockSpec.totalFrames)
    assertEquals(0..5, startKnockSpec.startFrame..startKnockSpec.endFrame)
    assertEquals(20, startKnockSpec.fps)
    assertFalse(startKnockSpec.loop)

    assertEquals(3..5, contKnockSpec.startFrame..contKnockSpec.endFrame)
    assertEquals(20, contKnockSpec.fps)
    assertTrue(contKnockSpec.loop)

    assertEquals(0, stopSpec.startFrame)
    assertEquals(0, stopSpec.endFrame)

    // Verify 1-based row x col coordinate mapping on knock.png: 1x1=0, 2x1=3, 2x2=4, 2x3=5
    assertEquals(0, com.example.model.WoodpeckerCanvasController.knockFrameIndex(row1Based = 1, col1Based = 1))
    assertEquals(3, com.example.model.WoodpeckerCanvasController.knockFrameIndex(row1Based = 2, col1Based = 1))
    assertEquals(4, com.example.model.WoodpeckerCanvasController.knockFrameIndex(row1Based = 2, col1Based = 2))
    assertEquals(5, com.example.model.WoodpeckerCanvasController.knockFrameIndex(row1Based = 2, col1Based = 3))

    // 2. FLYING loops frames 0..3 identically across 60Hz and 120Hz Delta-Time ticks at 21 FPS
    var fly60 = com.example.model.WoodpeckerCanvasController.initialStateFor(com.example.model.WoodpeckerTargetMode.FLYING)
    var fly120 = com.example.model.WoodpeckerCanvasController.initialStateFor(com.example.model.WoodpeckerTargetMode.FLYING)
    val seenFly = mutableSetOf(fly60.currentFrame)
    repeat(30) { // 500ms (~10.5 frames at 21 FPS)
      fly60 = com.example.model.WoodpeckerCanvasController.step(fly60, dtMs = 1000f / 60f)
      seenFly += fly60.currentFrame
    }
    repeat(60) { // 500ms at 120Hz
      fly120 = com.example.model.WoodpeckerCanvasController.step(fly120, dtMs = 1000f / 120f)
    }
    assertEquals(setOf(0, 1, 2, 3), seenFly)
    assertEquals(fly60.currentFrame, fly120.currentFrame)

    // 3. KNOCKING runs full 6-frame START_KNOCKING (0,1,2,3,4,5) at 20 FPS (50ms/frame), then enters CONTINUOUS_KNOCKING (3,4,5)
    var knock = com.example.model.WoodpeckerCanvasController.transitionTo(fly60, com.example.model.WoodpeckerTargetMode.KNOCKING)
    assertEquals(com.example.model.WoodpeckerAnimationState.START_KNOCKING, knock.state)
    assertEquals(0, knock.currentFrame)

    val startSequence = mutableListOf(knock.currentFrame)
    repeat(5) {
      knock = com.example.model.WoodpeckerCanvasController.step(knock, dtMs = 50f)
      assertEquals(com.example.model.WoodpeckerAnimationState.START_KNOCKING, knock.state)
      startSequence += knock.currentFrame
    }
    assertEquals(listOf(0, 1, 2, 3, 4, 5), startSequence)

    // Next 50ms tick transitions seamlessly to CONTINUOUS_KNOCKING and repeats ONLY 2x1, 2x2, 2x3 (3, 4, 5)
    val contSequence = mutableListOf<Int>()
    repeat(7) {
      knock = com.example.model.WoodpeckerCanvasController.step(knock, dtMs = 50f)
      assertEquals(com.example.model.WoodpeckerAnimationState.CONTINUOUS_KNOCKING, knock.state)
      contSequence += knock.currentFrame
    }
    assertEquals(listOf(3, 4, 5, 3, 4, 5, 3), contSequence)

    // Calling transitionTo(KNOCKING) while already in CONTINUOUS_KNOCKING must NOT reset back to START_KNOCKING
    val preserved = com.example.model.WoodpeckerCanvasController.transitionTo(knock, com.example.model.WoodpeckerTargetMode.KNOCKING)
    assertEquals(com.example.model.WoodpeckerAnimationState.CONTINUOUS_KNOCKING, preserved.state)
    assertEquals(knock.currentFrame, preserved.currentFrame)

    // 4. STOPPED halts immediately on frame 0 (1x1) and stays fixed across further ticks
    var stopped = com.example.model.WoodpeckerCanvasController.transitionTo(knock, com.example.model.WoodpeckerTargetMode.STOPPED)
    assertEquals(com.example.model.WoodpeckerAnimationState.STOPPED, stopped.state)
    assertEquals(0, stopped.currentFrame)
    stopped = com.example.model.WoodpeckerCanvasController.step(stopped, dtMs = 120f)
    assertEquals(0, stopped.currentFrame)

    // Resuming KNOCKING from STOPPED plays the full 6-frame START_KNOCKING intro again
    val restarted = com.example.model.WoodpeckerCanvasController.transitionTo(stopped, com.example.model.WoodpeckerTargetMode.KNOCKING)
    assertEquals(com.example.model.WoodpeckerAnimationState.START_KNOCKING, restarted.state)
    assertEquals(0, restarted.currentFrame)

    // 5. Verify exact tile source rects for 500x382 fly.png (250x191) and 468x382 knock.png (156x191)
    val flyTile = com.example.model.WoodpeckerCanvasController.computeFrameSourceRect(
      frameIndex = 3,
      sheetWidthPx = 500,
      sheetHeightPx = 382,
      columns = 2,
      rows = 2,
    )
    assertEquals(250, flyTile.x)
    assertEquals(191, flyTile.y)
    assertEquals(250, flyTile.width)
    assertEquals(191, flyTile.height)

    val knockTile2x2 = com.example.model.WoodpeckerCanvasController.computeFrameSourceRect(
      frameIndex = 4,
      sheetWidthPx = 468,
      sheetHeightPx = 382,
      columns = 3,
      rows = 2,
    )
    assertEquals(156, knockTile2x2.x)
    assertEquals(191, knockTile2x2.y)
    assertEquals(156, knockTile2x2.width)
    assertEquals(191, knockTile2x2.height)
  }

  @Test
  fun eagleHunterDecouplesFromWoodpeckerAndFollowsRarity3LayersAndPreyPriority() {
    // 1. Level-gated rarity: Lv 1..8 never spawns; Lv 9 extremely rare; Lv 10..11 rare; Lv 12+ frequent in FAR_HAZY_SKY
    assertEquals(0f, com.example.model.EagleHunterEngine.spawnChanceForLevel(8), 0.0001f)
    assertTrue(com.example.model.EagleHunterEngine.spawnChanceForLevel(9) < com.example.model.EagleHunterEngine.spawnChanceForLevel(10))
    assertTrue(com.example.model.EagleHunterEngine.spawnChanceForLevel(11) < com.example.model.EagleHunterEngine.spawnChanceForLevel(12))
    assertTrue(com.example.model.EagleHunterEngine.spawnCooldownRangeForLevel(9).first > com.example.model.EagleHunterEngine.spawnCooldownRangeForLevel(10).first)
    assertTrue(com.example.model.EagleHunterEngine.spawnCooldownRangeForLevel(11).first > com.example.model.EagleHunterEngine.spawnCooldownRangeForLevel(12).first)

    // Verify EcosystemEngine no longer auto-spawns Eagle just because a Woodpecker exists!
    var uid = 7000L
    val nextUid = { ++uid }
    val wpPresentEco = com.example.model.EcosystemState(
      creatures = listOf(
        com.example.model.EcosystemCreature(
          uid = nextUid(),
          kind = com.example.model.EcosystemCreatureKind.WOODPECKER,
          depthLane = DepthLane.TREE_LEVEL,
          normX = 0.44f,
          normY = 0.42f,
          behavior = com.example.model.CreatureBehaviorState.ATTACKING_TREE,
        ),
      ),
      eagleCooldownSec = 0f,
    )
    val ecoAfter = com.example.model.EcosystemEngine.step(
      current = wpPresentEco,
      treeLevel = 9,
      treeStage = TreeStage.WOODY_MATURE,
      activeBugs = emptyList(),
      dt = 0.2f,
      isDuelActive = false,
      cameraZoom = 1.60f,
      nextUid = nextUid,
      random = Random(1),
    )
    assertTrue(
      "Eagle must NOT automatically spawn inside EcosystemEngine when a Woodpecker is active",
      ecoAfter.state.creatures.none { it.kind == com.example.model.EcosystemCreatureKind.EAGLE },
    )

    // 2. Dedicated 4-layer Eagle depth hierarchy:
    // Layer 4 (FAR_HAZY_SKY: very slow, strong blur, very small) -> Layer 3 (BEHIND_TREE: slow, light blur, small, behind tree)
    // -> Layer 2 (MID_APPROACH: normal speed, no blur, normal color, medium, tappable) -> Layer 1 (NEAR_HUNT: fast, no blur, large)
    assertEquals(4, com.example.model.EagleDepthLayer.entries.size)
    assertTrue(com.example.model.EagleDepthLayer.FAR_HAZY_SKY.scale < com.example.model.EagleDepthLayer.BEHIND_TREE.scale)
    assertTrue(com.example.model.EagleDepthLayer.BEHIND_TREE.scale < com.example.model.EagleDepthLayer.MID_APPROACH.scale)
    assertTrue(com.example.model.EagleDepthLayer.MID_APPROACH.scale < com.example.model.EagleDepthLayer.NEAR_HUNT.scale)
    assertTrue(com.example.model.EagleDepthLayer.FAR_HAZY_SKY.speedNormPerSec < com.example.model.EagleDepthLayer.BEHIND_TREE.speedNormPerSec)
    assertTrue(com.example.model.EagleDepthLayer.BEHIND_TREE.speedNormPerSec < com.example.model.EagleDepthLayer.MID_APPROACH.speedNormPerSec)
    assertTrue(com.example.model.EagleDepthLayer.MID_APPROACH.speedNormPerSec < com.example.model.EagleDepthLayer.NEAR_HUNT.speedNormPerSec)
    assertTrue(com.example.model.EagleDepthLayer.FAR_HAZY_SKY.blurDp > com.example.model.EagleDepthLayer.BEHIND_TREE.blurDp)
    assertTrue(com.example.model.EagleDepthLayer.BEHIND_TREE.blurDp > 0f)
    assertEquals(0f, com.example.model.EagleDepthLayer.MID_APPROACH.blurDp, 0.001f)
    assertEquals(0f, com.example.model.EagleDepthLayer.NEAR_HUNT.blurDp, 0.001f)
    assertEquals(0f, com.example.model.EagleDepthLayer.MID_APPROACH.paleFactor, 0.001f)
    assertEquals(0f, com.example.model.EagleDepthLayer.NEAR_HUNT.paleFactor, 0.001f)
    assertTrue(com.example.model.EagleDepthLayer.FAR_HAZY_SKY.zIndex < com.example.model.EagleDepthLayer.BEHIND_TREE.zIndex)
    assertTrue(com.example.model.EagleDepthLayer.BEHIND_TREE.zIndex < 3f)
    assertFalse(com.example.model.EagleDepthLayer.FAR_HAZY_SKY.isTappableForMinigame)
    assertFalse(com.example.model.EagleDepthLayer.BEHIND_TREE.isTappableForMinigame)
    assertTrue(com.example.model.EagleDepthLayer.MID_APPROACH.isTappableForMinigame)
    assertFalse(com.example.model.EagleDepthLayer.NEAR_HUNT.isTappableForMinigame)

    // 3. Non-minigame prey targeting priority (both wild & tamed):
    // Canopy-hiding tamed squirrel, rabbit near tree base, woodpecker near tree base, and frog near tree base are SAFE!
    val safeCandidates = com.example.model.EagleHunterEngine.collectWorldPreyCandidates(
      eagleX = 0.50f,
      eagleY = 0.20f,
      wildSquirrel = null,
      tamedSquirrel = com.example.model.TamedSquirrelHelperState(
        phase = com.example.model.TamedSquirrelPhase.PEEKING_IN_CANOPY,
        normX = 0.55f,
        normY = 0.42f,
      ),
      companions = listOf(
        com.example.model.CompanionCritter(uid = 1L, species = SpeciesId.WHITE_RABBIT, normX = 0.54f, normY = 0.90f),
      ),
      ecosystemCreatures = emptyList(),
      hasTamedGreenWoodpecker = true,
      tamedGreenWoodpeckerX = 0.44f,
      tamedGreenWoodpeckerY = TreeGeometryHelper.TREE_GROUND_Y,
      sparrow = null,
      activeFrogs = listOf(
        ActiveFrog(uid = 2L, isLarge = false, normX = 0.52f, normY = TreeGeometryHelper.TREE_GROUND_Y, isTamed = true),
      ),
      timeSinceLastCatchSec = 40f,
    )
    assertTrue("All sheltered/tree-base/canopy animals must be safe from Eagle", safeCandidates.isEmpty())

    // Exposed Frog away from tree base is NOT targeted unless Eagle has gone long without eating (>= 25s)
    val exposedFrog = ActiveFrog(uid = 3L, isLarge = false, normX = 0.84f, normY = DepthLane.FOREGROUND.groundY, isTamed = false)
    val notHungry = com.example.model.EagleHunterEngine.collectWorldPreyCandidates(
      eagleX = 0.50f,
      eagleY = 0.20f,
      wildSquirrel = null,
      tamedSquirrel = null,
      companions = emptyList(),
      ecosystemCreatures = emptyList(),
      hasTamedGreenWoodpecker = false,
      tamedGreenWoodpeckerX = 0.44f,
      tamedGreenWoodpeckerY = TreeGeometryHelper.TREE_GROUND_Y,
      sparrow = null,
      activeFrogs = listOf(exposedFrog),
      timeSinceLastCatchSec = 10f,
    )
    assertTrue("Frog must NOT be hunted before Eagle becomes hungry", notHungry.isEmpty())

    val hungryFrog = com.example.model.EagleHunterEngine.collectWorldPreyCandidates(
      eagleX = 0.50f,
      eagleY = 0.20f,
      wildSquirrel = null,
      tamedSquirrel = null,
      companions = emptyList(),
      ecosystemCreatures = emptyList(),
      hasTamedGreenWoodpecker = false,
      tamedGreenWoodpeckerX = 0.44f,
      tamedGreenWoodpeckerY = TreeGeometryHelper.TREE_GROUND_Y,
      sparrow = null,
      activeFrogs = listOf(exposedFrog),
      timeSinceLastCatchSec = 30f,
    )
    assertEquals(com.example.model.EaglePreyKind.FROG, com.example.model.EagleHunterEngine.selectBestPreyTarget(hungryFrog)?.preyKind)

    // Priority ranking: Squirrel on grass > Rabbit away from base > Wild Woodpecker > Perched Sparrow > Hungry Frog
    val mixedCandidates = com.example.model.EagleHunterEngine.collectWorldPreyCandidates(
      eagleX = 0.50f,
      eagleY = 0.20f,
      wildSquirrel = com.example.model.ActiveSquirrel(uid = 10L, normX = 0.24f, normY = 0.88f, behavior = com.example.model.SquirrelBehavior.ROAMING),
      tamedSquirrel = null,
      companions = listOf(com.example.model.CompanionCritter(uid = 11L, species = SpeciesId.WHITE_RABBIT, normX = 0.22f, normY = 0.90f)),
      ecosystemCreatures = listOf(
        com.example.model.EcosystemCreature(
          uid = 12L,
          kind = com.example.model.EcosystemCreatureKind.WOODPECKER,
          depthLane = DepthLane.TREE_LEVEL,
          normX = 0.44f,
          normY = 0.44f,
          behavior = com.example.model.CreatureBehaviorState.ATTACKING_TREE,
        ),
      ),
      hasTamedGreenWoodpecker = false,
      tamedGreenWoodpeckerX = 0.44f,
      tamedGreenWoodpeckerY = TreeGeometryHelper.TREE_GROUND_Y,
      sparrow = com.example.model.RewardSparrowState(uid = 13L, normX = 0.62f, normY = 0.44f, targetX = 0.62f, targetY = 0.44f, phase = com.example.model.SparrowPhase.PERCHED),
      activeFrogs = listOf(exposedFrog),
      timeSinceLastCatchSec = 35f,
    )
    assertEquals(com.example.model.EaglePreyKind.SQUIRREL, com.example.model.EagleHunterEngine.selectBestPreyTarget(mixedCandidates)?.preyKind)

    // Flying Sparrow colliding with Eagle's path triggers Priority 0 instant intercept!
    val midAirCollision = com.example.model.EagleHunterEngine.collectWorldPreyCandidates(
      eagleX = 0.50f,
      eagleY = 0.20f,
      wildSquirrel = com.example.model.ActiveSquirrel(uid = 10L, normX = 0.24f, normY = 0.88f, behavior = com.example.model.SquirrelBehavior.ROAMING),
      tamedSquirrel = null,
      companions = emptyList(),
      ecosystemCreatures = emptyList(),
      hasTamedGreenWoodpecker = false,
      tamedGreenWoodpeckerX = 0.44f,
      tamedGreenWoodpeckerY = TreeGeometryHelper.TREE_GROUND_Y,
      sparrow = com.example.model.RewardSparrowState(uid = 14L, normX = 0.54f, normY = 0.22f, targetX = 0.62f, targetY = 0.44f, phase = com.example.model.SparrowPhase.FLYING_IN),
      activeFrogs = emptyList(),
      timeSinceLastCatchSec = 0f,
    )
    assertEquals(com.example.model.EaglePreyKind.SPARROW, com.example.model.EagleHunterEngine.selectBestPreyTarget(midAirCollision)?.preyKind)
    assertTrue(com.example.model.EagleHunterEngine.selectBestPreyTarget(midAirCollision)?.isMidAirCollision == true)

    // 4. Layer 1 ~10s countdown dives and snatches exposed prey!
    var worldEagle = com.example.model.WorldEagleState(
      activeEagle = com.example.model.WorldEagle(
        uid = 500L,
        normX = 0.50f,
        normY = 0.22f,
        layer = com.example.model.EagleDepthLayer.NEAR_HUNT,
        phase = com.example.model.WorldEaglePhase.HUNTING_NEAR,
        huntCountdownSec = com.example.model.EagleHunterEngine.NEAR_HUNT_DURATION_SEC,
      ),
    )
    var caught: com.example.model.WorldPreyCandidate? = null
    repeat(120) { // 12 seconds in 0.1s steps
      val step = com.example.model.EagleHunterEngine.stepWorldEagle(
        current = worldEagle,
        treeLevel = 12,
        isAnyMinigameActive = false,
        isTreeDead = false,
        preyCandidates = mixedCandidates,
        dt = 0.1f,
        nextUid = nextUid,
        random = Random(3),
      )
      worldEagle = step.state
      if (step.caughtPrey != null) caught = step.caughtPrey
    }
    assertEquals(com.example.model.EaglePreyKind.SQUIRREL, caught?.preyKind)
  }

  @Test
  fun eagleProtectionMinigameEnforcesSingleShelterSlot5RoundsAndExactLossRules() {
    // 1. Starts with all 5 prey species, prioritizing player's tamed pets
    var mg = com.example.model.EagleHunterEngine.startProtectionMinigame(
      tamedAnimalIds = setOf("tame_rabbit", "tame_squirrel"),
      hasTamedGreenWoodpecker = true,
      tamedFrogCount = 1,
      mode = ParentDifficultyMode.DEFAULT,
    )
    assertTrue(mg.isActive)
    assertEquals(5, mg.preySlots.size)
    assertTrue(mg.preySlots.first { it.kind == com.example.model.EaglePreyKind.RABBIT }.isPlayerTamed)
    assertTrue(mg.preySlots.first { it.kind == com.example.model.EaglePreyKind.SQUIRREL }.isPlayerTamed)
    assertTrue(mg.preySlots.first { it.kind == com.example.model.EaglePreyKind.WOODPECKER }.isPlayerTamed)
    assertTrue(mg.preySlots.first { it.kind == com.example.model.EaglePreyKind.FROG }.isPlayerTamed)
    assertFalse(mg.preySlots.first { it.kind == com.example.model.EaglePreyKind.SPARROW }.isPlayerTamed)

    // Advance past intro to Round 1 SHOWING_INTENT
    repeat(12) {
      mg = com.example.model.EagleHunterEngine.stepMinigame(mg, dt = 0.1f, mode = ParentDifficultyMode.DEFAULT, random = Random(42)).state
    }
    assertEquals(com.example.model.EagleMinigamePhase.SHOWING_INTENT, mg.phase)
    assertEquals(1, mg.currentRound)
    val round1Target = mg.targetKind!!

    // 2. Wrong tap sends wrong prey into the ONLY tree-base shelter spot, leaving target exposed -> Eagle catches target!
    val wrongPrey = com.example.model.EaglePreyKind.entries.first { it != round1Target }
    val wrongTap = com.example.model.EagleHunterEngine.onTapMinigamePrey(mg, wrongPrey)
    assertTrue(wrongTap.handled)
    assertFalse(wrongTap.tappedCorrectTarget)
    assertEquals(wrongPrey, wrongTap.state.shelteredKind)
    assertTrue(wrongTap.state.preySlots.first { it.kind == wrongPrey }.isInShelter)
    assertFalse(wrongTap.state.preySlots.first { it.kind == round1Target }.isInShelter)

    // Step through swoop -> Round 1 ends with round1Target caught, then ALL 5 prey return for Round 2!
    mg = wrongTap.state
    repeat(15) {
      mg = com.example.model.EagleHunterEngine.stepMinigame(mg, dt = 0.1f, mode = ParentDifficultyMode.DEFAULT, random = Random(42)).state
    }
    assertEquals(1, mg.caughtCount)
    assertEquals(listOf(round1Target), mg.caughtHistory)
    assertEquals(5, mg.preySlots.size)
    assertTrue("All 5 prey must return to meadow for the next round", mg.preySlots.none { it.isInShelter || it.isCaughtThisRound })

    // 3. Exact win & loss outcome rules:
    // Case A: Win 3/5 with 2 DIFFERENT prey caught -> Win + Score Bag + Repel + NO prey lost!
    val winNoRepeat = com.example.model.EagleHunterEngine.computeMinigameOutcome(
      savedCount = 3,
      caughtHistory = listOf(com.example.model.EaglePreyKind.RABBIT, com.example.model.EaglePreyKind.SQUIRREL),
    )
    assertTrue(winNoRepeat.didWin)
    assertTrue(winNoRepeat.rewardScoreBag)
    assertTrue(winNoRepeat.repelledDurationSec > 0f)
    assertTrue("Winning 3/5 with distinct catches must lose 0 animals", winNoRepeat.permanentlyLostPrey.isEmpty())

    // Case B: Win 3/5 BUT same prey caught TWICE -> Still wins Score Bag + Repel, YET loses that repeated prey!
    val winWithRepeat = com.example.model.EagleHunterEngine.computeMinigameOutcome(
      savedCount = 3,
      caughtHistory = listOf(com.example.model.EaglePreyKind.RABBIT, com.example.model.EaglePreyKind.RABBIT),
    )
    assertTrue(winWithRepeat.didWin)
    assertTrue(winWithRepeat.rewardScoreBag)
    assertEquals(setOf(com.example.model.EaglePreyKind.RABBIT), winWithRepeat.permanentlyLostPrey)

    // Case C: Lose 2/5 -> NO Score Bag, NO repel, ALL previously caught prey vanish!
    val lossAllGone = com.example.model.EagleHunterEngine.computeMinigameOutcome(
      savedCount = 2,
      caughtHistory = listOf(
        com.example.model.EaglePreyKind.RABBIT,
        com.example.model.EaglePreyKind.SQUIRREL,
        com.example.model.EaglePreyKind.FROG,
      ),
    )
    assertFalse(lossAllGone.didWin)
    assertFalse(lossAllGone.rewardScoreBag)
    assertEquals(0f, lossAllGone.repelledDurationSec, 0.0001f)
    assertEquals(
      setOf(
        com.example.model.EaglePreyKind.RABBIT,
        com.example.model.EaglePreyKind.SQUIRREL,
        com.example.model.EaglePreyKind.FROG,
      ),
      lossAllGone.permanentlyLostPrey,
    )
  }

  @Test
  fun eagleLayerVisualScaleCooldownSyncAndFrogTreeBaseDropPlacementWorkCorrectly() {
    // 1. Dragging a tamed frog onto the Knowledge Tree base snaps cleanly onto the roots (DepthLane.BACK, NOT FOREGROUND grass)
    val baseDrop = com.example.model.EagleHunterEngine.resolveFrogDropPlacement(
      normX = 0.50f,
      normY = 0.72f,
    )
    assertTrue("Dropping frog near tree base must be recognized as at tree base", baseDrop.isAtTreeBase)
    assertEquals(DepthLane.TREE_LEVEL, baseDrop.lane)
    assertEquals(com.example.model.EagleHunterEngine.SHELTER_Y, baseDrop.normY, 0.0001f)
    assertTrue(
      "Snapped frog X must lie strictly within TREE_BASE_SAFE_RADIUS",
      abs(baseDrop.normX - TreeGeometryHelper.TREE_CENTER_X) <= com.example.model.EagleHunterEngine.TREE_BASE_SAFE_RADIUS,
    )

    // Verify a frog placed via resolveFrogDropPlacement at the tree base is completely SAFE even when the Eagle is hungry!
    val shelteredFrog = ActiveFrog(
      uid = 808L,
      isLarge = false,
      isTamed = true,
      normX = baseDrop.normX,
      normY = baseDrop.normY,
      depthLane = baseDrop.lane,
    )
    val exposedCheck = com.example.model.EagleHunterEngine.collectWorldPreyCandidates(
      eagleX = 0.50f,
      eagleY = 0.25f,
      wildSquirrel = null,
      tamedSquirrel = null,
      companions = emptyList(),
      ecosystemCreatures = emptyList(),
      hasTamedGreenWoodpecker = false,
      tamedGreenWoodpeckerX = 0.5f,
      tamedGreenWoodpeckerY = 0.7f,
      sparrow = null,
      activeFrogs = listOf(shelteredFrog),
      timeSinceLastCatchSec = 60f,
    )
    assertTrue("Frog dropped into the tree base must be 100% protected from hungry Eagle", exposedCheck.isEmpty())

    // Dropping frog far out on the meadow grass picks the nearest grass lane without forcing tree base
    val meadowDrop = com.example.model.EagleHunterEngine.resolveFrogDropPlacement(
      normX = 0.20f,
      normY = 0.90f,
    )
    assertFalse(meadowDrop.isAtTreeBase)
    assertEquals(DepthLane.FOREGROUND, meadowDrop.lane)
    assertEquals(DepthLane.FOREGROUND.groundY, meadowDrop.normY, 0.0001f)

    // 2. onTreeLevelChanged caps cooldown cleanly at Lv 12+ and clears Eagle below Lv 9
    val initial = com.example.model.WorldEagleState(spawnCooldownSec = 60f)
    val lv12Synced = com.example.model.EagleHunterEngine.onTreeLevelChanged(initial, 12)
    assertTrue("Lv 12+ cooldown must be capped to <= 4.0s for immediate far-sky visibility", lv12Synced.spawnCooldownSec <= 4.0f)
    val lv5Synced = com.example.model.EagleHunterEngine.onTreeLevelChanged(
      com.example.model.WorldEagleState(
        activeEagle = com.example.model.WorldEagle(uid = 1L, normX = 0.5f, normY = 0.2f),
        spawnCooldownSec = 2f,
      ),
      5,
    )
    assertEquals(null, lv5Synced.activeEagle)

    // 3. Full 4-layer progression: Layer 4 (FAR_HAZY_SKY) -> Layer 3 (BEHIND_TREE) -> Layer 2 (MID_APPROACH) -> Layer 1 (NEAR_HUNT)
    assertTrue(com.example.model.EagleDepthLayer.MID_APPROACH.zIndex > 10f)
    assertTrue(com.example.model.EagleDepthLayer.NEAR_HUNT.zIndex > com.example.model.EagleDepthLayer.MID_APPROACH.zIndex)

    var eagleState = com.example.model.WorldEagleState(
      activeEagle = com.example.model.WorldEagle(
        uid = 99L,
        normX = 0.48f,
        normY = 0.16f,
        layer = com.example.model.EagleDepthLayer.FAR_HAZY_SKY,
        visualScale = com.example.model.EagleDepthLayer.FAR_HAZY_SKY.scale,
        phase = com.example.model.WorldEaglePhase.SOARING_FAR,
        layerTimerSec = 0.05f,
        willDescendToMid = true,
      ),
    )
    val farScale = eagleState.activeEagle!!.visualScale
    // Step 0.5s -> enters Layer 3 (BEHIND_TREE)
    repeat(6) {
      eagleState = com.example.model.EagleHunterEngine.stepWorldEagle(
        current = eagleState,
        treeLevel = 12,
        isAnyMinigameActive = false,
        isTreeDead = false,
        preyCandidates = emptyList(),
        dt = 0.1f,
        nextUid = { 100L },
        random = Random(7),
      ).state
    }
    assertEquals(com.example.model.EagleDepthLayer.BEHIND_TREE, eagleState.activeEagle?.layer)
    assertFalse("Layer 3 behind tree must not be tappable for minigame yet", com.example.model.EagleHunterEngine.canStartMinigameFromEagleTap(eagleState))
    val behindTreeScale = eagleState.activeEagle!!.visualScale
    assertTrue("visualScale must grow smoothly from Layer 4 ($farScale) into Layer 3 ($behindTreeScale)", behindTreeScale > farScale + 0.08f)

    // Step through Layer 3 timer into Layer 2 (MID_APPROACH)
    repeat(65) {
      eagleState = com.example.model.EagleHunterEngine.stepWorldEagle(
        current = eagleState,
        treeLevel = 12,
        isAnyMinigameActive = false,
        isTreeDead = false,
        preyCandidates = emptyList(),
        dt = 0.1f,
        nextUid = { 100L },
        random = Random(7),
      ).state
    }
    assertEquals(com.example.model.EagleDepthLayer.MID_APPROACH, eagleState.activeEagle?.layer)
    assertTrue(com.example.model.EagleHunterEngine.canStartMinigameFromEagleTap(eagleState))
    val midScale = eagleState.activeEagle!!.visualScale
    assertTrue("visualScale must grow smoothly from Layer 3 ($behindTreeScale) into Layer 2 ($midScale)", midScale > behindTreeScale + 0.15f)
  }

  @Test
  fun squirrelSpritesheets_specsFramerateBreathingAndMouthAnchor() {
    // 1. Exact user asset specs: Jump.png (2x2 @ 20 FPS), run.png (2x2 @ 20 FPS), ontree.png (1x1)
    val jumpSpec = com.example.model.SquirrelSpriteAssetsConfig.specFor(com.example.model.SquirrelAnimationState.JUMP_GRASS)
    assertEquals("/assets/Squirl/Jump.png", jumpSpec.assetPath)
    assertEquals("Squirl/Jump.png", com.example.model.SquirrelSpriteAssetsConfig.resolveAndroidAssetPath(jumpSpec.assetPath))
    assertEquals(2, jumpSpec.columns)
    assertEquals(2, jumpSpec.rows)
    assertEquals(4, jumpSpec.totalFrames)
    assertEquals(20, jumpSpec.fps)
    assertEquals(50f, jumpSpec.frameDurationMs(), 0.01f)

    val runSpec = com.example.model.SquirrelSpriteAssetsConfig.specFor(com.example.model.SquirrelAnimationState.CLIMB_TRUNK)
    assertEquals("/assets/Squirl/Run.png", runSpec.assetPath)
    assertEquals("Squirl/Run.png", com.example.model.SquirrelSpriteAssetsConfig.resolveAndroidAssetPath(runSpec.assetPath))
    assertEquals(2, runSpec.columns)
    assertEquals(2, runSpec.rows)
    assertEquals(4, runSpec.totalFrames)
    assertEquals(20, runSpec.fps)
    assertEquals(50f, runSpec.frameDurationMs(), 0.01f)
    assertFalse("Jump.png native artwork faces LEFT", jumpSpec.spritesheetFacesRight)
    assertFalse("Run.png native artwork faces LEFT", runSpec.spritesheetFacesRight)

    val onTreeSpec = com.example.model.SquirrelSpriteAssetsConfig.specFor(com.example.model.SquirrelAnimationState.ON_TREE)
    assertEquals("/assets/Squirl/ontree.png", onTreeSpec.assetPath)
    assertEquals("Squirl/ontree.png", com.example.model.SquirrelSpriteAssetsConfig.resolveAndroidAssetPath(onTreeSpec.assetPath))
    assertEquals(1, onTreeSpec.columns)
    assertEquals(1, onTreeSpec.rows)
    assertEquals(1, onTreeSpec.totalFrames)

    // 2. Delta-time 20 FPS frame advance (50ms per frame) for Jump.png and Run.png
    var jumpPlayback = com.example.model.SquirrelCanvasController.initialStateFor(com.example.model.SquirrelAnimationState.JUMP_GRASS)
    assertEquals(0, jumpPlayback.currentFrame)
    jumpPlayback = com.example.model.SquirrelCanvasController.step(jumpPlayback, dtMs = 50f, isMoving = true)
    assertEquals(1, jumpPlayback.currentFrame)
    jumpPlayback = com.example.model.SquirrelCanvasController.step(jumpPlayback, dtMs = 50f, isMoving = true)
    assertEquals(2, jumpPlayback.currentFrame)
    jumpPlayback = com.example.model.SquirrelCanvasController.step(jumpPlayback, dtMs = 50f, isMoving = true)
    assertEquals(3, jumpPlayback.currentFrame)
    jumpPlayback = com.example.model.SquirrelCanvasController.step(jumpPlayback, dtMs = 50f, isMoving = true)
    assertEquals(0, jumpPlayback.currentFrame)
    // Stationary grass squirrel settles cleanly at frame 0
    val restingJump = com.example.model.SquirrelCanvasController.step(
      jumpPlayback.copy(currentFrame = 2),
      dtMs = 50f,
      isMoving = false,
    )
    assertEquals(0, restingJump.currentFrame)

    // 2b. Single-hop 1-to-1 Jump.png frame locking by hopProgress
    assertEquals(0, com.example.model.SquirrelCanvasController.jumpFrameForProgress(0.0f))
    assertEquals(0, com.example.model.SquirrelCanvasController.jumpFrameForProgress(0.219f))
    assertEquals(1, com.example.model.SquirrelCanvasController.jumpFrameForProgress(0.22f))
    assertEquals(1, com.example.model.SquirrelCanvasController.jumpFrameForProgress(0.519f))
    assertEquals(2, com.example.model.SquirrelCanvasController.jumpFrameForProgress(0.52f))
    assertEquals(2, com.example.model.SquirrelCanvasController.jumpFrameForProgress(0.799f))
    assertEquals(3, com.example.model.SquirrelCanvasController.jumpFrameForProgress(0.80f))
    assertEquals(3, com.example.model.SquirrelCanvasController.jumpFrameForProgress(1.0f))

    var runPlayback = com.example.model.SquirrelCanvasController.initialStateFor(com.example.model.SquirrelAnimationState.CLIMB_TRUNK)
    runPlayback = com.example.model.SquirrelCanvasController.step(runPlayback, dtMs = 150f, isMoving = true)
    assertEquals(3, runPlayback.currentFrame)

    // 3. Rhythmic breathing transform for ontree.png (level foliage seam -> swayDeg == 0f)
    val exhale = com.example.model.SquirrelCanvasController.computeOnTreeBreathingTransform(breathPhaseRad = 0f, peekPulse = 0f)
    val inhalePeak = com.example.model.SquirrelCanvasController.computeOnTreeBreathingTransform(breathPhaseRad = kotlin.math.PI.toFloat(), peekPulse = 0f)
    val perked = com.example.model.SquirrelCanvasController.computeOnTreeBreathingTransform(breathPhaseRad = kotlin.math.PI.toFloat(), peekPulse = 1f)
    assertEquals(1f, exhale.scaleY, 0.001f)
    assertEquals(0f, inhalePeak.swayDeg, 0.001f)
    assertTrue("Inhale peak must gently expand scaleY", inhalePeak.scaleY > 1.04f)
    assertTrue("Inhale peak must slightly compress scaleX for natural chest breathing", inhalePeak.scaleX < 0.99f)
    assertTrue("Inhale peak must lift slightly upward", inhalePeak.offsetYFraction < -0.02f)
    assertTrue("Peek pulse must perk squirrel higher", perked.offsetYFraction < inhalePeak.offsetYFraction - 0.05f)

    // 4. Mouth anchor for native LEFT-facing spritesheets flips cleanly to right when facingRight=true and rotates with trunk climb
    val dst = com.example.model.SquirrelDstRect(left = 0, top = 0, width = 100, height = 100)
    val (jumpF0X, jumpF0Y) = jumpSpec.mouthFractionForFrame(0)
    val (leftMx, leftMy) = com.example.model.SquirrelCanvasController.computeMouthPointPx(
      dstRect = dst,
      mouthFractionX = jumpF0X,
      mouthFractionY = jumpF0Y,
      flipHorizontally = false,
    )
    val (rightMx, rightMy) = com.example.model.SquirrelCanvasController.computeMouthPointPx(
      dstRect = dst,
      mouthFractionX = jumpF0X,
      mouthFractionY = jumpF0Y,
      flipHorizontally = true,
    )
    assertTrue("Native left-facing Jump.png places mouth on left side ($leftMx)", leftMx < 25f)
    assertTrue("Mirrored right-facing Jump.png places mouth on right side ($rightMx)", rightMx > 75f)
    assertEquals(100f, rightMx + leftMx, 0.01f)
    assertEquals(rightMy, leftMy, 0.01f)

    // Climbing UP trunk on right side (facingRight=false -> flip=false, bodyTiltDeg=+82deg) swings left-facing mouth UPWARD!
    val (runF0X, runF0Y) = runSpec.mouthFractionForFrame(0)
    val (_, climbUpMy) = com.example.model.SquirrelCanvasController.computeMouthPointPx(
      dstRect = dst,
      mouthFractionX = runF0X,
      mouthFractionY = runF0Y,
      flipHorizontally = false,
      pivotXPx = 50f,
      pivotYPx = 50f,
      rotationDeg = 82f,
    )
    assertTrue("Climbing UP trunk (+82deg, native left-facing) must place mouth near top ($climbUpMy)", climbUpMy < 20f)
  }

  @Test
  fun woodpeckerPerchLevels7To11StayLockedToBarkAndRequiresWordToTame() {
    // 1. Levels 7..11 must keep woodpecker claws flush on the actual slender bark (never floating in mid-air)
    // and strictly inside the bare woody trunk vertical band below the leafy canopy fork.
    for (level in 7..11) {
      val spec = TreeGeometryHelper.specForLevel(level)
      val barkHalfW = TreeGeometryHelper.trunkBarkHalfWidthNorm(level)
      val (leftX, leftY) = TreeGeometryHelper.woodpeckerPerchAnchor(level = level, isLeftSide = true, slotIndex = 1)
      val (rightX, rightY) = TreeGeometryHelper.woodpeckerPerchAnchor(level = level, isLeftSide = false, slotIndex = 1)

      // Left & right anchors stay symmetric around TREE_CENTER_X (0.50f)
      assertEquals(TreeGeometryHelper.TREE_CENTER_X * 2f, leftX + rightX, 0.001f)
      assertEquals(leftY, rightY, 0.0001f)

      // Slender trunks at Levels 8..11 must pull woodpecker strictly closer to trunk center than old floating offset (~0.093..0.104)
      val distFromCenter = TreeGeometryHelper.TREE_CENTER_X - leftX
      assertTrue(
        "Level $level woodpecker distance from center ($distFromCenter) must sit right outside barkHalfW ($barkHalfW)",
        distFromCenter > barkHalfW && distFromCenter < barkHalfW + 0.060f,
      )
      if (level in 8..11) {
        assertTrue(
          "Level $level slender trunk perch ($distFromCenter) must not float out at old thick-trunk radius",
          distFromCenter <= 0.085f,
        )
      }

      // Vertical perch must stay strictly within bare trunk band below canopy fork (especially Level 7!)
      val minBareY = TreeGeometryHelper.TREE_GROUND_Y - spec.screenHeightFraction * spec.trunkPerchMaxHeightFrac - 0.001f
      val maxBareY = TreeGeometryHelper.TREE_GROUND_Y - spec.screenHeightFraction * spec.trunkPerchMinHeightFrac + 0.001f
      for (slot in 0..2) {
        val (_, slotY) = TreeGeometryHelper.woodpeckerPerchAnchor(level = level, isLeftSide = true, slotIndex = slot)
        assertTrue("Level $level slot $slot Y=$slotY must stay in bare trunk [$minBareY..$maxBareY]", slotY in minBareY..maxBareY)
      }
      if (level == 7) {
        // Level 7 canopy starts around 31% of visible tree height -> perch must stay below canopy fork
        val canopyForkY = TreeGeometryHelper.TREE_GROUND_Y - spec.screenHeightFraction * 0.32f
        assertTrue("Level 7 woodpecker Y=$leftY must perch below canopy fork ($canopyForkY)", leftY >= canopyForkY)
      }

      // Live-pixel bark anchor stays symmetric and flush across both portrait phone and wide tablet viewports
      val phoneLeftPx = TreeGeometryHelper.computeWoodpeckerBarkAnchorXPx(
        screenWidthPx = 1080f,
        screenHeightPx = 2340f,
        treeLevel = level,
        cameraZoom = spec.stageZoom,
        isLeftSide = true,
        visualSizePx = 110f,
      )
      val phoneRightPx = TreeGeometryHelper.computeWoodpeckerBarkAnchorXPx(
        screenWidthPx = 1080f,
        screenHeightPx = 2340f,
        treeLevel = level,
        cameraZoom = spec.stageZoom,
        isLeftSide = false,
        visualSizePx = 110f,
      )
      assertEquals(1080f, phoneLeftPx + phoneRightPx, 0.5f)
      assertTrue("Phone Level $level left anchor ($phoneLeftPx) must stay cleanly beside trunk center 540px", phoneLeftPx in 300f..520f)
    }

    // 2. EcosystemEngine wild WOODPECKER attacking trunk at Levels 7..11 uses the exact TreeGeometryHelper perch anchor
    for (level in 7..11) {
      val expected = TreeGeometryHelper.woodpeckerPerchAnchor(level = level, isLeftSide = true, slotIndex = 1)
      val approachingWp = com.example.model.EcosystemCreature(
        uid = 1L,
        kind = com.example.model.EcosystemCreatureKind.WOODPECKER,
        normX = expected.first,
        normY = expected.second,
        depthLane = DepthLane.TREE_LEVEL,
        isLeftSideOfTree = true,
        behavior = com.example.model.CreatureBehaviorState.APPROACHING_TREE,
      )
      val step = com.example.model.EcosystemEngine.step(
        current = com.example.model.EcosystemState(creatures = listOf(approachingWp)),
        treeLevel = level,
        treeStage = TreeGeometryHelper.specForLevel(level).stage,
        activeBugs = emptyList(),
        dt = 0.05f,
        isDuelActive = false,
        random = Random(1),
        nextUid = { 99L },
      )
      val landed = step.state.creatures.first()
      assertEquals(com.example.model.CreatureBehaviorState.ATTACKING_TREE, landed.behavior)
      assertEquals(expected.first, landed.normX, 0.002f)
      assertEquals(expected.second, landed.normY, 0.002f)
    }

    // 3. Woodpecker taming entry requires spelling "GÕ KIẾN" (`tame_woodpecker`) — default world state has NO tamed woodpecker
    val defaultUi = com.example.model.WorldUiState()
    assertFalse("Fresh world must NOT have tamed green woodpecker", defaultUi.hasTamedGreenWoodpecker)
    assertFalse("tame_woodpecker must not be in default tamedAnimalIds", "tame_woodpecker" in defaultUi.tamedAnimalIds)
    val wpEntry = com.example.model.TamingCatalog.allAnimals.first { it.id == "tame_woodpecker" }
    assertEquals("GÕ KIẾN", wpEntry.spellingWordDisplay)
    assertEquals(7, wpEntry.unlockAtLevel)
  }

  @Test
  fun ecosystemTrunkContactAlignsSnoutsAndClawsFlushAcrossAspectRatios() {
    var uidSeq = 9100L
    val nextUid = { ++uidSeq }
    val rng = Random(77)
    val aspect16x9 = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT
    val aspect20x9 = 800f / 360f

    // 1. trunkBarkHalfWidthNorm syncs 1:1 with worldHeightFrac and stays slender at Lv 8..11
    val barkLv10_16x9 = TreeGeometryHelper.trunkBarkHalfWidthNorm(10, aspect16x9)
    val barkLv10_20x9 = TreeGeometryHelper.trunkBarkHalfWidthNorm(10, aspect20x9)
    assertEquals(barkLv10_16x9 * aspect16x9, barkLv10_20x9 * aspect20x9, 0.0001f)
    assertTrue("Lv 10 slender bark halfW must stay < 0.045f, got $barkLv10_16x9", barkLv10_16x9 < 0.045f)
    val barkLv10Taller = TreeGeometryHelper.trunkBarkHalfWidthNorm(10, aspect16x9, heightFraction = 2.00f)
    assertTrue("Taller worldHeightFrac expands bark halfW proportionally", barkLv10Taller > barkLv10_16x9)

    // 2. Boar, Beaver, Tiger, Bear, Elephant contact positions preserve exact physical dp distance from bark across 16:9 & 20:9
    val trunkAttackers = listOf(
      com.example.model.EcosystemCreatureKind.WILD_BOAR to 10,
      com.example.model.EcosystemCreatureKind.BEAVER to 10,
      com.example.model.EcosystemCreatureKind.TIGER_LEOPARD to 11,
      com.example.model.EcosystemCreatureKind.FOREST_BEAR to 13,
      com.example.model.EcosystemCreatureKind.FOREST_ELEPHANT to 15,
    )
    for ((kind, level) in trunkAttackers) {
      val stage = TreeGeometryHelper.specForLevel(level).stage
      val zoom = TreeGeometryHelper.cameraZoomForLevel(level)
      val bark16 = TreeGeometryHelper.trunkBarkHalfWidthNorm(level, aspect16x9, zoom)
      val bark20 = TreeGeometryHelper.trunkBarkHalfWidthNorm(level, aspect20x9, zoom)
      val nests = if (kind == com.example.model.EcosystemCreatureKind.FOREST_BEAR ||
        kind == com.example.model.EcosystemCreatureKind.FOREST_ELEPHANT
      ) {
        listOf(com.example.model.TreeNest(uid = nextUid(), kind = com.example.model.TreeNestKind.BEEHIVE, normX = 0.56f, normY = 0.40f))
      } else {
        emptyList()
      }

      fun settleX(aspect: Float): com.example.model.EcosystemCreature {
        val c = com.example.model.EcosystemCreature(
          uid = nextUid(),
          kind = kind,
          depthLane = DepthLane.TREE_LEVEL,
          normX = 0.25f,
          normY = TreeGeometryHelper.TREE_GROUND_Y,
          facingRight = true,
          isLeftSideOfTree = true,
          behavior = com.example.model.CreatureBehaviorState.APPROACHING_TREE,
          isAgitated = kind == com.example.model.EcosystemCreatureKind.FOREST_ELEPHANT,
        )
        var state = com.example.model.EcosystemState(
          creatures = listOf(c),
          nests = nests,
          groundSpawnCooldownSec = 99f,
          eggSpawnCooldownSec = 99f,
          woodpeckerCooldownSec = 99f,
          trunkBeastCooldownSec = 99f,
          snakeCooldownSec = 99f,
          bearCooldownSec = 99f,
          giraffeCooldownSec = 99f,
          elephantCooldownSec = 99f,
          sparrowCooldownSec = 99f,
        )
        val settleTicks = if (kind == com.example.model.EcosystemCreatureKind.FOREST_ELEPHANT) 55 else 80
        repeat(settleTicks) {
          state = com.example.model.EcosystemEngine.step(
            current = state,
            treeLevel = level,
            treeStage = stage,
            activeBugs = emptyList(),
            dt = 0.05f,
            isDuelActive = false,
            cameraZoom = zoom,
            random = rng,
            aspectRatio = aspect,
            nextUid = nextUid,
          ).state
        }
        return state.creatures.first()
      }

      val settled16 = settleX(aspect16x9)
      val settled20 = settleX(aspect20x9)
      assertEquals(com.example.model.CreatureBehaviorState.ATTACKING_TREE, settled16.behavior)
      assertEquals(TreeGeometryHelper.TREE_GROUND_Y, settled16.normY, 0.001f)
      assertEquals(TreeGeometryHelper.TREE_GROUND_Y, settled20.normY, 0.001f)

      val distFromBark16 = (TreeGeometryHelper.TREE_CENTER_X - bark16) - settled16.normX
      val distFromBark20 = (TreeGeometryHelper.TREE_CENTER_X - bark20) - settled20.normX
      val expectedOff16 = com.example.model.EcosystemEngine.trunkContactOffsetNormX(kind, zoom, aspect16x9)
      assertEquals("Contact offset for $kind at Lv$level (16:9)", expectedOff16, distFromBark16, 0.002f)
      // Isotropic physical dp from bark must match between 16:9 and 20:9
      assertEquals(
        "Physical dp offset for $kind must stay isotropic between 16:9 and 20:9",
        distFromBark16 * aspect16x9,
        distFromBark20 * aspect20x9,
        0.006f,
      )
    }

    // 3. Giraffe stands at TREE_GROUND_Y with head nibbling inside high canopy
    val giraffeStart = com.example.model.EcosystemCreature(
      uid = nextUid(),
      kind = com.example.model.EcosystemCreatureKind.GIRAFFE,
      depthLane = DepthLane.TREE_LEVEL,
      normX = 0.20f,
      normY = TreeGeometryHelper.TREE_GROUND_Y,
      facingRight = true,
      isLeftSideOfTree = true,
      behavior = com.example.model.CreatureBehaviorState.APPROACHING_TREE,
    )
    var gState = com.example.model.EcosystemState(
      creatures = listOf(giraffeStart),
      groundSpawnCooldownSec = 99f,
      eggSpawnCooldownSec = 99f,
      woodpeckerCooldownSec = 99f,
      trunkBeastCooldownSec = 99f,
      giraffeCooldownSec = 99f,
      elephantCooldownSec = 99f,
      sparrowCooldownSec = 99f,
    )
    repeat(100) {
      gState = com.example.model.EcosystemEngine.step(
        current = gState,
        treeLevel = 13,
        treeStage = TreeStage.ANCIENT,
        activeBugs = emptyList(),
        dt = 0.05f,
        isDuelActive = false,
        aspectRatio = aspect16x9,
        random = rng,
        nextUid = nextUid,
      ).state
    }
    val gSettled = gState.creatures.first()
    val gHeadX = gSettled.normX + com.example.model.EcosystemEngine.trunkContactOffsetNormX(
      com.example.model.EcosystemCreatureKind.GIRAFFE,
      TreeGeometryHelper.cameraZoomForLevel(13),
      aspect16x9,
    )
    val canopyRx13 = TreeGeometryHelper.canopyRadiusXNorm(TreeStage.ANCIENT, 13, aspect16x9)
    assertEquals(TreeGeometryHelper.TREE_GROUND_Y, gSettled.normY, 0.001f)
    assertTrue("Giraffe head ($gHeadX) must reach inside canopy edge (${TreeGeometryHelper.TREE_CENTER_X - canopyRx13})", gHeadX >= TreeGeometryHelper.TREE_CENTER_X - canopyRx13)

    // 4. Snake & Inchworm align flush with barkHalfW instead of legacy hardcoded 0.025f/0.014f offsets
    val snakeStart = com.example.model.EcosystemCreature(
      uid = nextUid(),
      kind = com.example.model.EcosystemCreatureKind.SNAKE,
      depthLane = DepthLane.TREE_LEVEL,
      normX = 0.46f,
      normY = TreeGeometryHelper.TREE_GROUND_Y,
      facingRight = true,
      isLeftSideOfTree = true,
      behavior = com.example.model.CreatureBehaviorState.APPROACHING_TREE,
    )
    val sparrowTarget = com.example.model.RewardSparrowState(
      uid = nextUid(),
      normX = 0.50f,
      normY = 0.40f,
      targetX = 0.50f,
      targetY = 0.40f,
      phase = com.example.model.SparrowPhase.PERCHED,
    )
    val snakeStep = com.example.model.EcosystemEngine.step(
      current = com.example.model.EcosystemState(creatures = listOf(snakeStart), sparrow = sparrowTarget),
      treeLevel = 10,
      treeStage = TreeStage.WOODY_MATURE,
      activeBugs = emptyList(),
      dt = 0.05f,
      isDuelActive = false,
      aspectRatio = aspect16x9,
      random = rng,
      nextUid = nextUid,
    ).state.creatures.first()
    val expectedSnakeX = TreeGeometryHelper.TREE_CENTER_X - (barkLv10_16x9 + com.example.model.EcosystemEngine.trunkContactOffsetNormX(
      com.example.model.EcosystemCreatureKind.SNAKE,
      TreeGeometryHelper.cameraZoomForLevel(10),
      aspect16x9,
    ))
    assertEquals(com.example.model.CreatureBehaviorState.CLIMBING_TRUNK, snakeStep.behavior)
    assertEquals(expectedSnakeX, snakeStep.normX, 0.001f)
  }

  @Test
  fun sparrowMatchesWoodpeckerSizeAndPerchesOnGroundBehindTreeAtLevelsOneToThree() {
    // 1. Sparrow shares Tier 2 Small scale closely with Woodpecker plus visual body-match multiplier
    assertTrue(
      "Sparrow and Woodpecker must sit closely in Tier 2 Small scale",
      abs(com.example.model.WorldEntityKey.WOODPECKER.baseWorldUnits - com.example.model.WorldEntityKey.SPARROW.baseWorldUnits) <= 5f,
    )
    assertEquals(118f, com.example.model.WorldEntityKey.SPARROW.baseWorldUnits, 0.001f)
    assertTrue(
      "Sparrow spritesheet body-match scale must compensate for wing margin",
      com.example.model.EntityWorldScaleConfig.SPARROW_VISUAL_BODY_MATCH_SCALE >= 1.5f,
    )

    // 2. Levels 1..3: Reward Sparrow spawns targeting ground behind tree (DepthLane.FAR_BACK)
    val rng = Random(42)
    for (level in 1..3) {
      val step = com.example.model.EcosystemEngine.step(
        current = com.example.model.EcosystemState(
          sparrowCooldownSec = 0.01f,
          groundSpawnCooldownSec = 999f,
          eggSpawnCooldownSec = 999f,
          woodpeckerCooldownSec = 999f,
          trunkBeastCooldownSec = 999f,
        ),
        treeLevel = level,
        treeStage = TreeGeometryHelper.specForLevel(level).stage,
        activeBugs = emptyList(),
        dt = 0.1f,
        isDuelActive = false,
        random = rng,
        nextUid = { 500L + level },
      )
      val sp = step.state.sparrow
      assertTrue("Level $level must spawn Reward Sparrow", sp != null)
      assertEquals(com.example.model.SparrowPhase.FLYING_IN, sp!!.phase)
      assertTrue("Level $level Sparrow must perch on ground behind tree", sp.isGroundPerchedBehindTree)
      assertEquals(DepthLane.FAR_BACK.groundY, sp.targetY, 0.001f)
      assertTrue("Level $level Sparrow targetX=${sp.targetX} must sit beside trunk in frame", sp.targetX in 0.20f..0.80f)
    }

    // 3. Level 4+: Reward Sparrow perches in the upper canopy (not behind-tree ground perch)
    val stepLv4 = com.example.model.EcosystemEngine.step(
      current = com.example.model.EcosystemState(
        sparrowCooldownSec = 0.01f,
        groundSpawnCooldownSec = 999f,
        eggSpawnCooldownSec = 999f,
        woodpeckerCooldownSec = 999f,
        trunkBeastCooldownSec = 999f,
      ),
      treeLevel = 4,
      treeStage = TreeGeometryHelper.specForLevel(4).stage,
      activeBugs = emptyList(),
      dt = 0.1f,
      isDuelActive = false,
      random = rng,
      nextUid = { 504L },
    )
    val spLv4 = stepLv4.state.sparrow
    assertTrue("Level 4 must spawn Reward Sparrow", spLv4 != null)
    assertFalse("Level 4+ Sparrow perches in canopy, not behind-tree ground", spLv4!!.isGroundPerchedBehindTree)
  }

  @Test
  fun meadowPhysicsEnforcesTenPercentSameLayerSeparationAllowsCrossLayerOcclusionAndDecayingMomentum() {
    // 1. Same-layer overlap cap <= 10%
    val w = com.example.model.MeadowLanePlacer.tokenVisualWidthNorm(DepthLane.TREE_LEVEL, isExpression = false)
    val minCenter = com.example.model.MeadowLanePlacer.minCenterDistanceForMaxOverlap(w, w)
    assertEquals(w * 0.90f, minCenter, 0.0005f)

    // Two overlapping tokens on the SAME layer must be separated to <= 10% overlap
    val t1 = com.example.model.DroppedToken(
      uid = 1L, isNumber = true, numberValue = 1,
      normX = 0.40f, normY = DepthLane.TREE_LEVEL.groundY,
      depthLane = DepthLane.TREE_LEVEL, isSettled = true,
    )
    val t2 = com.example.model.DroppedToken(
      uid = 2L, isNumber = true, numberValue = 2,
      normX = 0.41f, normY = DepthLane.TREE_LEVEL.groundY,
      depthLane = DepthLane.TREE_LEVEL, isSettled = true,
    )
    val sameLayerRes = com.example.model.GroundPhysicsEngine.resolveSameLayerObjectInteractions(
      tokens = listOf(t1, t2),
      seeds = emptyList(),
      bags = emptyList(),
      stage = TreeStage.SAPLING,
    )
    val distSame = abs(sameLayerRes.tokens[1].normX - sameLayerRes.tokens[0].normX)
    assertTrue("Same-layer tokens must separate to >= $minCenter (actual=$distSame)", distSame >= minCenter - 0.002f)

    // 2. Different-layer tokens at identical X must NOT push each other (front layer freely occludes rear layer)
    val frontTok = t1.copy(uid = 10L, normX = 0.50f, normY = DepthLane.FOREGROUND.groundY, depthLane = DepthLane.FOREGROUND)
    val rearTok = t2.copy(uid = 11L, normX = 0.50f, normY = DepthLane.BACK.groundY, depthLane = DepthLane.BACK)
    val diffLayerRes = com.example.model.GroundPhysicsEngine.resolveSameLayerObjectInteractions(
      tokens = listOf(frontTok, rearTok),
      seeds = emptyList(),
      bags = emptyList(),
      stage = TreeStage.SAPLING,
    )
    assertFalse("Different layers must not register collision", diffLayerRes.hadImpact)
    assertEquals(0.50f, diffLayerRes.tokens[0].normX, 0.0001f)
    assertEquals(0.50f, diffLayerRes.tokens[1].normX, 0.0001f)

    // 3. Moving token colliding into stationary same-layer token: striker rebounds backward lighter, struck slides forward lighter
    val striker = t1.copy(
      uid = 20L, normX = 0.42f, vx = 0.24f, vy = 0f, isSettled = false,
    )
    val target = t2.copy(
      uid = 21L, normX = 0.42f + minCenter * 0.55f, vx = 0f, vy = 0f, isSettled = true,
    )
    val impactRes = com.example.model.GroundPhysicsEngine.resolveSameLayerObjectInteractions(
      tokens = listOf(striker, target),
      seeds = emptyList(),
      bags = emptyList(),
      stage = TreeStage.SAPLING,
    )
    assertTrue("Same-layer moving impact must trigger collision", impactRes.hadImpact)
    val afterStriker = impactRes.tokens[0]
    val afterTarget = impactRes.tokens[1]
    assertTrue("Striker must rebound backward (vx=${afterStriker.vx} < 0)", afterStriker.vx < 0f)
    assertTrue("Striker rebound speed must be lighter than initial speed", abs(afterStriker.vx) < 0.24f)
    assertTrue("Target must slide forward (vx=${afterTarget.vx} > 0)", afterTarget.vx > 0f)
    assertTrue("Target transferred speed must be lighter than initial speed", afterTarget.vx < 0.24f)

    // Both objects must gradually decelerate to rest on grass
    var curA = afterStriker
    var curB = afterTarget
    val laneCounts = mutableMapOf(DepthLane.TREE_LEVEL to 2)
    repeat(60) {
      curA = com.example.model.GroundPhysicsEngine.stepToken(
        token = curA, dt = 0.05f, stage = TreeStage.SAPLING,
        laneCounts = laneCounts, existingSettledInLane = listOf(curB.normX), obstacles = emptyList(),
      ).token
      curB = com.example.model.GroundPhysicsEngine.stepToken(
        token = curB, dt = 0.05f, stage = TreeStage.SAPLING,
        laneCounts = laneCounts, existingSettledInLane = listOf(curA.normX), obstacles = emptyList(),
      ).token
    }
    assertTrue("Striker must come to rest (vx=${curA.vx})", abs(curA.vx) < 0.001f && curA.isSettled)
    assertTrue("Target must come to rest (vx=${curB.vx})", abs(curB.vx) < 0.001f && curB.isSettled)

    // 4. Frog hopping into the MIDDLE of a token -> NO upward jump (vy == 0f), only short horizontal slide
    val hoppingFrog = com.example.model.ActiveFrog(
      uid = 30L,
      isLarge = true,
      normX = 0.45f,
      normY = DepthLane.TREE_LEVEL.groundY - 0.01f,
      depthLane = DepthLane.TREE_LEVEL,
      hopStartLane = DepthLane.TREE_LEVEL,
      hopStartX = 0.35f,
      hopTargetX = 0.48f,
      hopProgress = 0.85f,
      isHopping = true,
      facingRight = true,
    )
    val centerToken = com.example.model.DroppedToken(
      uid = 31L, isNumber = false, letterChar = "A",
      normX = 0.455f, normY = DepthLane.TREE_LEVEL.groundY,
      depthLane = DepthLane.TREE_LEVEL, isSettled = true,
    )
    val centerHitRes = com.example.model.FrogMotionEngine.resolveSameLayerCollisions(
      frogs = listOf(hoppingFrog),
      tokens = listOf(centerToken),
      seeds = emptyList(),
      bags = emptyList(),
      nowMs = 1000L,
      random = Random(3),
    )
    assertTrue("Frog center hit must register collision", centerHitRes.hadCollision)
    assertEquals("Center hit must NOT jump upward (vy == 0f)", 0f, centerHitRes.tokens[0].vy, 0.0001f)
    assertTrue("Center hit must slide horizontally in frog direction (vx > 0)", centerHitRes.tokens[0].vx > 0f)

    // 5. Frog hopping forward into a token ahead (off-center) -> bounces forward with upward impulse (vy < 0f)
    val aheadToken = centerToken.copy(uid = 32L, normX = 0.50f)
    val forwardHitRes = com.example.model.FrogMotionEngine.resolveSameLayerCollisions(
      frogs = listOf(hoppingFrog),
      tokens = listOf(aheadToken),
      seeds = emptyList(),
      bags = emptyList(),
      nowMs = 2000L,
      random = Random(3),
    )
    assertTrue("Forward hit must register collision", forwardHitRes.hadCollision)
    assertTrue("Forward hit must pop upward (vy < 0f)", forwardHitRes.tokens[0].vy < 0f)
    assertTrue("Forward hit must propel forward (vx > 0f)", forwardHitRes.tokens[0].vx > 0f)
  }

  @Test
  fun knowledgeStreamHasTenLilyPadsBankRocksWidenedBottomPerspectiveBankOverhangFallAndJumpExit() {
    // 1. 10 lily pads (enough for 10 frogs) + riverbank rocks + strong near-to-far stream widening
    assertEquals(10, com.example.model.scenes.StreamMeadowGeometry.LILY_PADS.size)
    assertTrue("Stream must include riverbank rocks", com.example.model.scenes.StreamMeadowGeometry.BANK_ROCKS.size >= 8)

    val (topL, topR) = com.example.model.scenes.StreamMeadowGeometry.riverBoundsAt(com.example.model.scenes.StreamMeadowGeometry.axisNormY(0))
    val (botL, botR) = com.example.model.scenes.StreamMeadowGeometry.riverBoundsAt(com.example.model.scenes.StreamMeadowGeometry.axisNormY(11))
    val topW = topR - topL
    val botW = botR - botL
    assertTrue("Open water channel must remain generously wide (topW=$topW, botW=$botW)", topW >= 0.58f && botW >= 0.58f)
    val farScale = com.example.model.scenes.StreamMeadowGeometry.axisDepthScale(0)
    val nearScale = com.example.model.scenes.StreamMeadowGeometry.axisDepthScale(11)
    assertTrue("Near frogs must scale clearly larger than far frogs ($nearScale / $farScale >= 2.8x)", nearScale / farScale >= 2.8f)

    // 2. Bank overhang > 50% causes frog landing on the lip to fall into the water (FALLING_INTO_WATER -> SWIMMING + splash)
    val axis = 6
    val axisY = com.example.model.scenes.StreamMeadowGeometry.axisNormY(axis)
    val (_, rightBank) = com.example.model.scenes.StreamMeadowGeometry.riverBoundsAt(axisY)
    val footHalfW = com.example.model.scenes.StreamMeadowGeometry.frogFootHalfWidthNorm(axis, isLarge = true)
    // Place frog center slightly past rightBank into water so >50% (here ~65%) of its feet are past the bank lip
    val slipX = rightBank - footHalfW * 0.30f
    val overhang = com.example.model.scenes.StreamMeadowGeometry.footOverhangPastBankFraction(slipX, axisY, footHalfW)
    assertTrue("Overhang ($overhang) must exceed 50% threshold", overhang > 0.50f)

    val landingFrog = com.example.model.scenes.StreamFrog(
      uid = 1L,
      assignedNumber = 1,
      axisIndex = axis,
      targetAxisIndex = axis,
      normX = slipX + 0.04f,
      normY = axisY,
      startX = slipX + 0.04f,
      startY = axisY,
      targetX = slipX,
      targetY = axisY,
      mode = com.example.model.scenes.StreamFrogMode.HOPPING_GRASS,
      facingRight = false,
      isLarge = true,
      actionProgress = 0.96f,
    )
    var state = com.example.model.scenes.StreamMeadowState(
      lessonKind = com.example.model.scenes.StreamLessonKind.COUNT_ORDER,
      frogs = listOf(landingFrog),
    )
    val fallStep = com.example.model.scenes.StreamMeadowEngine.stepWithEvents(
      state = state,
      dt = 0.08f,
      parentMode = com.example.model.ParentDifficultyMode.DEFAULT,
      nextUid = { 901L },
      random = Random(5),
    )
    state = fallStep.nextState
    assertEquals(
      "Frog with >50% feet over riverbank must enter FALLING_INTO_WATER",
      com.example.model.scenes.StreamFrogMode.FALLING_INTO_WATER,
      state.frogs.first().mode,
    )

    // Complete fall -> enters SWIMMING and triggers splash sound
    var splashed = false
    repeat(12) {
      val s = com.example.model.scenes.StreamMeadowEngine.stepWithEvents(
        state = state,
        dt = 0.05f,
        parentMode = com.example.model.ParentDifficultyMode.DEFAULT,
        nextUid = { 910L + it },
        random = Random(5),
      )
      state = s.nextState
      if (s.splashSoundTriggered) splashed = true
    }
    assertTrue("Falling into stream must trigger splash", splashed)
    assertEquals(
      "Frog must enter SWIMMING after falling into water",
      com.example.model.scenes.StreamFrogMode.SWIMMING,
      state.frogs.first().mode,
    )

    // 3. Frog hopping out of water onto bank uses HOPPING_TO_BANK (reusing jump animation) then lands in IDLE_GRASS
    val bankLandX = (rightBank + 0.08f).coerceAtMost(0.92f)
    val exitingFrog = com.example.model.scenes.StreamFrog(
      uid = 2L,
      assignedNumber = 2,
      axisIndex = axis,
      targetAxisIndex = axis,
      normX = rightBank - 0.03f,
      normY = axisY,
      startX = rightBank - 0.03f,
      startY = axisY,
      targetX = bankLandX,
      targetY = axisY,
      mode = com.example.model.scenes.StreamFrogMode.HOPPING_TO_BANK,
      facingRight = true,
      isLarge = true,
      actionProgress = 0.20f,
    )
    var exitState = com.example.model.scenes.StreamMeadowState(
      lessonKind = com.example.model.scenes.StreamLessonKind.COUNT_ORDER,
      frogs = listOf(exitingFrog),
    )
    assertTrue("HOPPING_TO_BANK should report grass habitat target", exitingFrog.isInGrassHabitat)
    repeat(16) {
      exitState = com.example.model.scenes.StreamMeadowEngine.stepWithEvents(
        state = exitState,
        dt = 0.05f,
        parentMode = com.example.model.ParentDifficultyMode.DEFAULT,
        nextUid = { 950L + it },
        random = Random(7),
      ).nextState
    }
    assertEquals(
      "Frog must settle on bank in IDLE_GRASS after HOPPING_TO_BANK",
      com.example.model.scenes.StreamFrogMode.IDLE_GRASS,
      exitState.frogs.first().mode,
    )
  }

  @Test
  fun streamFrogSwimsToBankBeforeJumpingAndAppliesJumpSheetWaterlineClipping() {
    // 1. SWIMMING loops Jump.png Row 1 frames 1x1..1x5 (indices 0..4) with lower 50% of frog body clipped
    val swimSpec = com.example.model.FrogSpriteAssetsConfig.specFor(com.example.model.FrogAnimationState.SWIMMING)
    assertEquals(0, swimSpec.effectiveStartFrame(hasCustomAsset = false))
    assertEquals(4, swimSpec.effectiveEndFrame(hasCustomAsset = false))
    assertEquals(
      1f,
      com.example.model.FrogCanvasController.computeWaterSubmergeFactor(
        com.example.model.FrogWaterClipMode.SUBMERGED_SWIMMING,
        hopProgress = 0.5f,
      ),
      0.0001f,
    )
    // For Row 1 sitting frames (body top 0.28..bottom 0.98), 50% lower body cut lands at 0.63 of cell height
    val swimVisibleBottom = com.example.model.FrogCanvasController.computeWaterVisibleBottomCellFraction(
      frameIndex = 0,
      submergeFactor = 1f,
    )
    assertEquals(0.63f, swimVisibleBottom, 0.005f)

    // 2. Jumping UP out of water (EMERGING_FROM_WATER):
    //    - Frames 1..9 (index 0..8, progress < 0.36): lower half stays fully clipped (submergeFactor == 1f)
    //    - Frame 10 (2x5 = index 9, progress == 0.36): begins emerging smoothly to 0f (full body visible)
    assertEquals(9, com.example.model.FrogCanvasController.WATER_EMERGE_FRAME_INDEX)
    assertEquals(9, com.example.model.FrogCanvasController.jumpFrameForProgress(com.example.model.FrogCanvasController.WATER_EMERGE_PROGRESS))
    assertEquals(
      1f,
      com.example.model.FrogCanvasController.computeWaterSubmergeFactor(
        com.example.model.FrogWaterClipMode.EMERGING_FROM_WATER,
        hopProgress = 0.35f,
      ),
      0.0001f,
    )
    val midEmerge = com.example.model.FrogCanvasController.computeWaterSubmergeFactor(
      com.example.model.FrogWaterClipMode.EMERGING_FROM_WATER,
      hopProgress = 0.44f,
    )
    assertTrue("During frames 10..14 frog must be partially emerging (actual=$midEmerge)", midEmerge in 0.10f..0.75f)
    assertEquals(
      0f,
      com.example.model.FrogCanvasController.computeWaterSubmergeFactor(
        com.example.model.FrogWaterClipMode.EMERGING_FROM_WATER,
        hopProgress = 0.56f,
      ),
      0.0001f,
    )

    // 3. Jumping DOWN into water (SUBMERGING_INTO_WATER):
    //    - Frames 1..16 (index 0..15, progress < 0.64): full body visible (submergeFactor == 0f)
    //    - Frame 17 (4x2 = index 16, progress == 0.64): begins progressively clipping lower half up to 1f
    assertEquals(16, com.example.model.FrogCanvasController.WATER_SUBMERGE_FRAME_INDEX)
    assertEquals(16, com.example.model.FrogCanvasController.jumpFrameForProgress(com.example.model.FrogCanvasController.WATER_SUBMERGE_PROGRESS))
    assertEquals(
      0f,
      com.example.model.FrogCanvasController.computeWaterSubmergeFactor(
        com.example.model.FrogWaterClipMode.SUBMERGING_INTO_WATER,
        hopProgress = 0.63f,
      ),
      0.0001f,
    )
    val midSubmerge = com.example.model.FrogCanvasController.computeWaterSubmergeFactor(
      com.example.model.FrogWaterClipMode.SUBMERGING_INTO_WATER,
      hopProgress = 0.76f,
    )
    assertTrue("After frame 17 frog must progressively clip lower half (actual=$midSubmerge)", midSubmerge in 0.25f..0.90f)
    assertEquals(
      1f,
      com.example.model.FrogCanvasController.computeWaterSubmergeFactor(
        com.example.model.FrogWaterClipMode.SUBMERGING_INTO_WATER,
        hopProgress = 0.95f,
      ),
      0.0001f,
    )

    // 4. Mid-stream frog MUST swim close to riverbank before jumping out (never leaps straight from middle of wide river)
    val wideAxis = 9 // Lower wide section of stream where center is far (> 0.055f) from both banks
    val wideY = com.example.model.scenes.StreamMeadowGeometry.axisNormY(wideAxis)
    val (leftB, rightB) = com.example.model.scenes.StreamMeadowGeometry.riverBoundsAt(wideY)
    val centerX = (leftB + rightB) * 0.5f
    assertFalse(
      "Center of wide stream must NOT be considered near bank",
      com.example.model.scenes.StreamMeadowGeometry.isNearBankForExit(centerX, wideY),
    )

    val midStreamFrog = com.example.model.scenes.StreamFrog(
      uid = 50L,
      assignedNumber = 1,
      axisIndex = wideAxis,
      targetAxisIndex = wideAxis,
      normX = centerX,
      normY = wideY,
      startX = centerX,
      startY = wideY,
      targetX = centerX,
      targetY = wideY,
      mode = com.example.model.scenes.StreamFrogMode.SWIMMING,
      facingRight = true,
      isLarge = true,
      actionProgress = 0.99f,
      wantsToExitToBank = true,
    )
    var midState = com.example.model.scenes.StreamMeadowState(
      lessonKind = com.example.model.scenes.StreamLessonKind.COUNT_ORDER,
      frogs = listOf(midStreamFrog),
    )
    // StreamMeadowEngine.stepWithEvents hard-locks `allowShoreCrossing = false`: swimming frogs stay in the
    // river and grass frogs stay on their banks. A stale `wantsToExitToBank` intent must be cleared and the
    // frog must keep SWIMMING (never HOPPING_TO_BANK straight out of the middle of a wide river).
    midState = com.example.model.scenes.StreamMeadowEngine.stepWithEvents(
      state = midState,
      dt = 0.05f,
      nextUid = { 501L },
      random = Random(11),
    ).nextState
    val nextStroke = midState.frogs.first()
    assertEquals(
      "Mid-stream frog must keep SWIMMING while shore crossing is locked",
      com.example.model.scenes.StreamFrogMode.SWIMMING,
      nextStroke.mode,
    )
    assertFalse("Stale exit intent must be cleared while shore crossing is locked", nextStroke.wantsToExitToBank)
    assertTrue(
      "Next swim stroke target (${nextStroke.targetX}, ${nextStroke.targetY}) must stay inside the river",
      com.example.model.scenes.StreamMeadowGeometry.isInWater(nextStroke.targetX, nextStroke.targetY),
    )

    repeat(40) {
      midState = com.example.model.scenes.StreamMeadowEngine.stepWithEvents(
        state = midState,
        dt = 0.05f,
        nextUid = { 520L + it },
        random = Random(11),
      ).nextState
      val f = midState.frogs.first()
      assertTrue(
        "Swimming frog must never leap out onto a bank while shore crossing is locked (mode=${f.mode})",
        f.mode != com.example.model.scenes.StreamFrogMode.HOPPING_TO_BANK,
      )
    }
  }

  @Test
  fun overcrowdedSameLaneTokensSpillOverWithNoHeavyOverlap() {
    // Drop 9 tokens at the exact same X on FOREGROUND (width ~0.099 each, landscape foreground span 0.65 -> must spill over!)
    val stackedTokens = (1..9).map { idx ->
      com.example.model.DroppedToken(
        uid = 9100L + idx,
        isNumber = true,
        numberValue = idx,
        normX = 0.38f,
        normY = com.example.model.DepthLane.FOREGROUND.groundY,
        depthLane = com.example.model.DepthLane.FOREGROUND,
        isSettled = true,
      )
    }

    var tokens = stackedTokens
    repeat(3) {
      tokens = com.example.model.GroundPhysicsEngine.resolveSameLayerObjectInteractions(
        tokens = tokens,
        seeds = emptyList(),
        bags = emptyList(),
        stage = com.example.model.TreeStage.SAPLING,
      ).tokens
    }

    // At least 1 token must have spilled over into another open depth lane
    val distinctLanes = tokens.map { it.depthLane }.toSet()
    assertTrue("Overcrowded tokens must spill over across multiple lanes (lanes=$distinctLanes)", distinctLanes.size >= 2)

    // Every pair remaining on the SAME lane must satisfy <= 10% overlap tolerance
    tokens.groupBy { it.depthLane }.forEach { (lane, laneTokens) ->
      val w = com.example.model.MeadowLanePlacer.tokenVisualWidthNorm(lane)
      val minDist = com.example.model.MeadowLanePlacer.minCenterDistanceForMaxOverlap(w, w)
      for (i in laneTokens.indices) {
        for (j in i + 1 until laneTokens.size) {
          val dist = kotlin.math.abs(laneTokens[i].normX - laneTokens[j].normX)
          assertTrue(
            "Tokens on $lane must not stack/overlap >10% (dist=$dist, minDist=$minDist)",
            dist >= minDist - 0.015f,
          )
        }
      }
    }
  }

  @Test
  fun tokensRestingOnSameLayerAnimalObstacleSeparateCleanly() {
    val token = com.example.model.DroppedToken(
      uid = 9201L,
      isNumber = false,
      letterChar = "A",
      normX = 0.36f,
      normY = com.example.model.DepthLane.FOREGROUND.groundY,
      depthLane = com.example.model.DepthLane.FOREGROUND,
      isSettled = true,
    )
    val animalObstacle = com.example.model.MeadowObstacle(
      normX = 0.36f,
      lane = com.example.model.DepthLane.FOREGROUND,
      halfWidth = 0.11f,
      ownerUid = 888L,
    )

    val result = com.example.model.GroundPhysicsEngine.resolveSameLayerObjectInteractions(
      tokens = listOf(token),
      seeds = emptyList(),
      bags = emptyList(),
      stage = com.example.model.TreeStage.SAPLING,
      obstacles = listOf(animalObstacle),
    )

    val moved = result.tokens.first()
    val separatedOnSameLane = moved.depthLane == com.example.model.DepthLane.FOREGROUND &&
      kotlin.math.abs(moved.normX - animalObstacle.normX) >= 0.14f
    val migratedToOtherLane = moved.depthLane != com.example.model.DepthLane.FOREGROUND
    assertTrue(
      "Token sitting on a same-layer animal must be pushed clear or migrated away (lane=${moved.depthLane}, x=${moved.normX})",
      separatedOnSameLane || migratedToOtherLane,
    )
  }

  @Test
  fun smartAnswerMagnetPrioritizesCorrectAnswerOnMeadowAndStream() {
    val w = 1000f
    val h = 2000f
    val magnetRadiusPx = 180f

    val tokCorrect2 = com.example.model.DroppedToken(
      uid = 101L,
      isNumber = true,
      numberValue = 2,
      normX = 0.40f,
      normY = 0.85f,
      depthLane = com.example.model.DepthLane.FOREGROUND,
    )
    val tokWrong5 = com.example.model.DroppedToken(
      uid = 102L,
      isNumber = true,
      numberValue = 5,
      normX = 0.50f,
      normY = 0.85f,
      depthLane = com.example.model.DepthLane.FOREGROUND,
    )
    val tokFarLetter = com.example.model.DroppedToken(
      uid = 103L,
      isNumber = false,
      letterChar = "M",
      normX = 0.85f,
      normY = 0.72f,
      depthLane = com.example.model.DepthLane.BACK,
    )
    val tokens = listOf(tokCorrect2, tokWrong5, tokFarLetter)

    // 1. Tapping empty grass near correct answer (2) under ASCENDING silently grabs uid 101
    val emptyNearCorrect = com.example.model.SmartAnswerMagnet.resolveMeadowTokenTouch(
      touchXPx = 0.34f * w,
      touchYPx = 0.85f * h,
      screenWidthPx = w,
      screenHeightPx = h,
      tokens = tokens,
      feedRule = com.example.model.FeedRuleMode.ASCENDING,
      directTokenUid = null,
      magnetRadiusPx = magnetRadiusPx,
    )
    assertEquals(101L, emptyNearCorrect)

    // 2. Ambiguous edge tap on wrong neighbor (5) right beside correct (2) redirects to 2
    val edgeTapOnWrong = com.example.model.SmartAnswerMagnet.resolveMeadowTokenTouch(
      touchXPx = 0.46f * w,
      touchYPx = 0.85f * h,
      screenWidthPx = w,
      screenHeightPx = h,
      tokens = tokens,
      feedRule = com.example.model.FeedRuleMode.ASCENDING,
      directTokenUid = 102L,
      magnetRadiusPx = magnetRadiusPx,
    )
    assertEquals(101L, edgeTapOnWrong)

    // 3. Deliberate direct tap on far-away letter M stays on letter M (103L)
    val deliberateLetterTap = com.example.model.SmartAnswerMagnet.resolveMeadowTokenTouch(
      touchXPx = 0.85f * w,
      touchYPx = 0.72f * h,
      screenWidthPx = w,
      screenHeightPx = h,
      tokens = tokens,
      feedRule = com.example.model.FeedRuleMode.ASCENDING,
      directTokenUid = 103L,
      magnetRadiusPx = magnetRadiusPx,
    )
    assertEquals(103L, deliberateLetterTap)

    // 4. DESCENDING rule prioritizes 5 (102L), whereas Squirrel Duel overrides to ASCENDING (2 -> 101L)
    val descendingPick = com.example.model.SmartAnswerMagnet.resolveMeadowTokenTouch(
      touchXPx = 0.47f * w,
      touchYPx = 0.85f * h,
      screenWidthPx = w,
      screenHeightPx = h,
      tokens = tokens,
      feedRule = com.example.model.FeedRuleMode.DESCENDING,
      isSquirrelDuelActive = false,
      directTokenUid = null,
      magnetRadiusPx = magnetRadiusPx,
    )
    assertEquals(102L, descendingPick)

    val duelOverridePick = com.example.model.SmartAnswerMagnet.resolveMeadowTokenTouch(
      touchXPx = 0.45f * w,
      touchYPx = 0.85f * h,
      screenWidthPx = w,
      screenHeightPx = h,
      tokens = tokens,
      feedRule = com.example.model.FeedRuleMode.DESCENDING,
      isSquirrelDuelActive = true,
      directTokenUid = null,
      magnetRadiusPx = magnetRadiusPx,
    )
    assertEquals(101L, duelOverridePick)

    // 5. Knowledge Stream COUNT_ORDER magnet prioritizes the frog carrying nextExpectedNumber
    val frogExpected = com.example.model.scenes.StreamFrog(
      uid = 201L,
      assignedNumber = 3,
      axisIndex = 6,
      targetAxisIndex = 6,
      normX = 0.42f,
      normY = 0.70f,
      startX = 0.42f,
      startY = 0.70f,
      targetX = 0.42f,
      targetY = 0.70f,
      mode = com.example.model.scenes.StreamFrogMode.IDLE_GRASS,
      isLarge = true,
    )
    val frogWrong = frogExpected.copy(uid = 202L, assignedNumber = 7, normX = 0.50f, startX = 0.50f, targetX = 0.50f)
    val streamState = com.example.model.scenes.StreamMeadowState(
      lessonKind = com.example.model.scenes.StreamLessonKind.COUNT_ORDER,
      nextExpectedNumber = 3,
      frogs = listOf(frogExpected, frogWrong),
    )
    val resolvedStreamFrog = com.example.model.SmartAnswerMagnet.resolveStreamFrogTouch(
      touchXPx = 0.47f * w,
      touchYPx = 0.70f * h,
      screenWidthPx = w,
      screenHeightPx = h,
      stream = streamState,
      directFrogUid = 202L,
      magnetRadiusPx = 160f,
    )
    assertEquals(201L, resolvedStreamFrog)
  }

  @Test
  fun streamFrogsStayVisuallySeparatedAcrossSpawnMovementAndCrowding() {
    val rng = Random(42)
    var uid = 70_000L

    // 1. 10-frog COUNT_ORDER round must spawn all 10 frogs cleanly separated with zero visual stacking
    var state10 = com.example.model.scenes.StreamMeadowEngine.buildRound(
      parentMode = ParentDifficultyMode.SUPER,
      treeLevel = 12,
      roundNumber = 3, // COUNT_ORDER with 10 frogs
      startUid = 71_000L,
      random = rng,
    )
    assertEquals(com.example.model.scenes.StreamLessonKind.COUNT_ORDER, state10.lessonKind)
    assertEquals(10, state10.frogs.size)
    for (i in state10.frogs.indices) {
      for (j in i + 1 until state10.frogs.size) {
        val a = state10.frogs[i]
        val b = state10.frogs[j]
        val ratio = com.example.model.scenes.StreamMeadowGeometry.frogSeparationRatio(
          a.normX, a.normY, a.axisIndex, a.isLarge,
          b.normX, b.normY, b.axisIndex, b.isLarge,
        )
        assertTrue(
          "Initial 10 stream frogs must not overlap (pair ${a.uid}-${b.uid}, ratio=$ratio)",
          ratio >= 0.95f,
        )
      }
    }

    // 2. Two frogs intentionally stacked on top of each other (both on grass and in water) must immediately separate
    val grassAxis = 4
    val grassY = com.example.model.scenes.StreamMeadowGeometry.axisNormY(grassAxis)
    val (_, gRight) = com.example.model.scenes.StreamMeadowGeometry.riverBoundsAt(grassY)
    val grassX = (gRight + 0.06f).coerceAtMost(0.92f)
    val waterAxis = 8
    val waterY = com.example.model.scenes.StreamMeadowGeometry.axisNormY(waterAxis)
    val waterX = com.example.model.scenes.StreamMeadowGeometry.riverCenterAt(waterY)

    val stackedState = com.example.model.scenes.StreamMeadowState(
      lessonKind = com.example.model.scenes.StreamLessonKind.SPATIAL_TAP_SWIMMING,
      spatialTargetCount = 2,
      frogs = listOf(
        com.example.model.scenes.StreamFrog(
          uid = 1L, isLarge = true, axisIndex = grassAxis, targetAxisIndex = grassAxis,
          normX = grassX, normY = grassY, startX = grassX, startY = grassY, targetX = grassX, targetY = grassY,
          mode = com.example.model.scenes.StreamFrogMode.IDLE_GRASS, idleTimerSec = 5f,
        ),
        com.example.model.scenes.StreamFrog(
          uid = 2L, isLarge = true, axisIndex = grassAxis, targetAxisIndex = grassAxis,
          normX = grassX, normY = grassY, startX = grassX, startY = grassY, targetX = grassX, targetY = grassY,
          mode = com.example.model.scenes.StreamFrogMode.IDLE_GRASS, idleTimerSec = 5f,
        ),
        com.example.model.scenes.StreamFrog(
          uid = 3L, isLarge = false, axisIndex = waterAxis, targetAxisIndex = waterAxis,
          normX = waterX, normY = waterY, startX = waterX, startY = waterY, targetX = waterX, targetY = waterY,
          mode = com.example.model.scenes.StreamFrogMode.SWIMMING,
        ),
        com.example.model.scenes.StreamFrog(
          uid = 4L, isLarge = false, axisIndex = waterAxis, targetAxisIndex = waterAxis,
          normX = waterX, normY = waterY, startX = waterX, startY = waterY, targetX = waterX, targetY = waterY,
          mode = com.example.model.scenes.StreamFrogMode.SWIMMING,
        ),
      ),
    )
    var separated = stackedState
    repeat(4) {
      separated = com.example.model.scenes.StreamMeadowEngine.stepWithEvents(
        state = separated,
        dt = 0.04f,
        nextUid = { ++uid },
        random = rng,
      ).nextState
    }
    val g1 = separated.frogs.first { it.uid == 1L }
    val g2 = separated.frogs.first { it.uid == 2L }
    val grassRatio = com.example.model.scenes.StreamMeadowGeometry.frogSeparationRatio(
      g1.normX, g1.normY, g1.axisIndex, g1.isLarge,
      g2.normX, g2.normY, g2.axisIndex, g2.isLarge,
    )
    assertTrue("Stacked grass frogs must push apart cleanly (ratio=$grassRatio)", grassRatio >= 0.95f)
    assertFalse("Separated grass frog 1 stays out of water", com.example.model.scenes.StreamMeadowGeometry.isInWater(g1.normX, g1.normY))
    assertFalse("Separated grass frog 2 stays out of water", com.example.model.scenes.StreamMeadowGeometry.isInWater(g2.normX, g2.normY))

    val w1 = separated.frogs.first { it.uid == 3L }
    val w2 = separated.frogs.first { it.uid == 4L }
    val waterRatio = com.example.model.scenes.StreamMeadowGeometry.frogSeparationRatio(
      w1.normX, w1.normY, w1.axisIndex, w1.isLarge,
      w2.normX, w2.normY, w2.axisIndex, w2.isLarge,
    )
    assertTrue("Stacked swimming frogs must push apart cleanly (ratio=$waterRatio)", waterRatio >= 0.95f)
    assertTrue("Separated swimming frog 1 stays in water", com.example.model.scenes.StreamMeadowGeometry.isInWater(w1.normX, w1.normY))
    assertTrue("Separated swimming frog 2 stays in water", com.example.model.scenes.StreamMeadowGeometry.isInWater(w2.normX, w2.normY))

    // 3. After 100 simulation steps of 10-frog COUNT_ORDER, resting & swimming frogs never stack on top of each other
    repeat(100) {
      state10 = com.example.model.scenes.StreamMeadowEngine.stepWithEvents(
        state = state10,
        dt = 0.05f,
        nextUid = { ++uid },
        random = rng,
      ).nextState
    }
    val steadyFrogs = state10.frogs.filter {
      it.mode == com.example.model.scenes.StreamFrogMode.IDLE_GRASS ||
        it.mode == com.example.model.scenes.StreamFrogMode.SWIMMING ||
        it.mode == com.example.model.scenes.StreamFrogMode.ON_LILY_PAD
    }
    for (i in steadyFrogs.indices) {
      for (j in i + 1 until steadyFrogs.size) {
        val a = steadyFrogs[i]
        val b = steadyFrogs[j]
        val ratio = com.example.model.scenes.StreamMeadowGeometry.frogSeparationRatio(
          a.normX, a.normY, a.axisIndex, a.isLarge,
          b.normX, b.normY, b.axisIndex, b.isLarge,
        )
        assertTrue(
          "Steady/swimming frogs must stay separated after 100 steps (pair ${a.uid}-${b.uid}, ratio=$ratio)",
          ratio >= 0.90f,
        )
      }
    }
  }

  @Test
  fun squirrelCanTouchProbeAndPickNumbersAlongsidePhysicsAndAnimalSeparation() {
    val rng = kotlin.random.Random(2026)
    var uid = 5000L

    // 1. Angry Squirrel in minigame must be able to touch wrong numbers (probing them) AND steal the smallest number
    //    even while GroundPhysicsEngine.resolveSameLayerObjectInteractions and MeadowAnimalSeparator run every frame.
    val stationaryObstacles = listOf(
      com.example.model.MeadowObstacle(normX = 0.39f, lane = com.example.model.DepthLane.BACK, halfWidth = 0.085f),
    )
    var tokens = listOf(
      com.example.model.DroppedToken(
        uid = 101L,
        isNumber = true,
        numberValue = 3,
        normX = 0.25f,
        normY = com.example.model.DepthLane.FOREGROUND.groundY,
        depthLane = com.example.model.DepthLane.FOREGROUND,
        isSettled = true,
      ),
      com.example.model.DroppedToken(
        uid = 102L,
        isNumber = true,
        numberValue = 7,
        normX = 0.56f,
        normY = com.example.model.DepthLane.FOREGROUND.groundY,
        depthLane = com.example.model.DepthLane.FOREGROUND,
        isSettled = true,
      ),
      com.example.model.DroppedToken(
        uid = 103L,
        isNumber = true,
        numberValue = 9,
        normX = 0.80f,
        normY = com.example.model.DepthLane.TREE_LEVEL.groundY,
        depthLane = com.example.model.DepthLane.TREE_LEVEL,
        isSettled = true,
      ),
    )
    var squirrel: com.example.model.ActiveSquirrel? = com.example.model.ActiveSquirrel(
      uid = 201L,
      normX = 0.48f,
      normY = com.example.model.DepthLane.FOREGROUND.groundY,
      depthLane = com.example.model.DepthLane.FOREGROUND,
      hopStartLane = com.example.model.DepthLane.FOREGROUND,
      behavior = com.example.model.SquirrelBehavior.ANGRY_HUNTING,
      isAngry = true,
      hopCooldownSec = 0f,
      probePauseSec = 0f,
    )
    var duel = com.example.model.SquirrelDuelState(
      isActive = true,
      playerScore = 0,
      squirrelScore = 0,
      scrambleCooldownSec = 20f,
    )
    var frogs = listOf(
      com.example.model.ActiveFrog(
        uid = 301L,
        normX = 0.26f,
        normY = com.example.model.DepthLane.FOREGROUND.groundY,
        depthLane = com.example.model.DepthLane.FOREGROUND,
        hopStartLane = com.example.model.DepthLane.FOREGROUND,
        isLarge = false,
      ),
    )

    var probedAnyWrong = false
    var stoleSmallest = false
    repeat(320) {
      if (stoleSmallest) return@repeat
      val physics = com.example.model.GroundPhysicsEngine.resolveSameLayerObjectInteractions(
        tokens = tokens,
        seeds = emptyList(),
        bags = emptyList(),
        stage = com.example.model.TreeStage.WOODY_MATURE,
        obstacles = stationaryObstacles,
      )
      tokens = physics.tokens

      val step = com.example.model.SquirrelEngine.stepWildSquirrel(
        current = squirrel,
        duel = duel,
        tokens = tokens,
        treeLevel = 9,
        treeStage = com.example.model.TreeStage.WOODY_MATURE,
        cameraZoom = 1f,
        isTreeDead = false,
        isRebirthingTree = false,
        isFrogDuelActive = false,
        spawnCooldownSec = 0f,
        dt = 0.04f,
        nextUid = { ++uid },
        random = rng,
      )
      squirrel = step.squirrel
      duel = step.duel
      tokens = step.tokens
      if (step.probedWrongNumberValue != null) probedAnyWrong = true
      if (step.stoleNumberValue == 3) stoleSmallest = true

      val sep = com.example.model.MeadowAnimalSeparator.resolveSameLayerAnimalOverlap(
        frogs = frogs,
        ecosystemCreatures = emptyList(),
        wildSquirrel = squirrel,
        tamedSquirrel = null,
        sparrow = null,
        companions = emptyList(),
        stage = com.example.model.TreeStage.WOODY_MATURE,
      )
      frogs = sep.frogs
      squirrel = sep.wildSquirrel
    }

    assertTrue("Angry Squirrel must be able to touch & probe wrong numbers first", probedAnyWrong)
    assertTrue("Angry Squirrel must be able to touch & steal the smallest number (3)", stoleSmallest)
    assertEquals("Squirrel score increments after stealing smallest number", 1, duel.squirrelScore)

    // 2. Tamed Squirrel must also touch & pick up a target meadow number without numbers being repelled away
    var tamed = com.example.model.TamedSquirrelHelperState(
      phase = com.example.model.TamedSquirrelPhase.HOPPING_TO_NUMBER,
      normX = 0.50f,
      normY = com.example.model.DepthLane.TREE_LEVEL.groundY,
      depthLane = com.example.model.DepthLane.TREE_LEVEL,
      hopStartLane = com.example.model.DepthLane.TREE_LEVEL,
      targetTokenUid = 401L,
      hopCooldownSec = 0f,
    )
    var tamedTokens = listOf(
      com.example.model.DroppedToken(
        uid = 401L,
        isNumber = true,
        numberValue = 5,
        normX = 0.74f,
        normY = com.example.model.DepthLane.TREE_LEVEL.groundY,
        depthLane = com.example.model.DepthLane.TREE_LEVEL,
        isSettled = true,
      ),
    )
    var tamedPicked = false
    repeat(120) {
      if (tamedPicked) return@repeat
      val physics = com.example.model.GroundPhysicsEngine.resolveSameLayerObjectInteractions(
        tokens = tamedTokens,
        seeds = emptyList(),
        bags = emptyList(),
        stage = com.example.model.TreeStage.WOODY_MATURE,
        obstacles = stationaryObstacles,
      )
      tamedTokens = physics.tokens

      val step = com.example.model.SquirrelEngine.stepTamedSquirrel(
        current = tamed,
        tokens = tamedTokens,
        treeStage = com.example.model.TreeStage.WOODY_MATURE,
        treeLevel = 9,
        isTreeDead = false,
        isRebirthingTree = false,
        isAnyMinigameActive = false,
        dt = 0.04f,
      )
      tamed = step.state
      tamedTokens = step.tokens
      if (step.pickedNumberValue == 5) tamedPicked = true
    }
    assertTrue("Tamed Squirrel must reach, touch, and pick up number 5 cleanly", tamedPicked)
  }

  @Test
  fun meadowAnimalSeparatorPreventsSameLayerOverlapWhileAllowingCrossLayerOcclusion() {
    // (a1) Two IDLE frogs stopped right on top of each other on FOREGROUND:
    //      the veteran (earlier uid = 1L) actively launches a smooth evade hop to an open DepthLane,
    //      leaving both frogs cleanly separated without teleporting.
    var idleFrogs = listOf(
      com.example.model.ActiveFrog(
        uid = 1L,
        normX = 0.45f,
        normY = com.example.model.DepthLane.FOREGROUND.groundY,
        depthLane = com.example.model.DepthLane.FOREGROUND,
        hopStartLane = com.example.model.DepthLane.FOREGROUND,
        isLarge = false,
      ),
      com.example.model.ActiveFrog(
        uid = 2L,
        normX = 0.46f,
        normY = com.example.model.DepthLane.FOREGROUND.groundY,
        depthLane = com.example.model.DepthLane.FOREGROUND,
        hopStartLane = com.example.model.DepthLane.FOREGROUND,
        isLarge = true,
      ),
    )

    val firstTick = com.example.model.MeadowAnimalSeparator.resolveSameLayerAnimalOverlap(
      frogs = idleFrogs,
      ecosystemCreatures = emptyList(),
      wildSquirrel = null,
      tamedSquirrel = null,
      sparrow = null,
      companions = emptyList(),
      stage = com.example.model.TreeStage.WOODY_MATURE,
      dt = 0.04f,
    )
    idleFrogs = firstTick.frogs
    val veteran = idleFrogs.first { it.uid == 1L }
    val newcomer = idleFrogs.first { it.uid == 2L }
    assertTrue("Veteran idle frog (smaller uid) must launch a real smooth hop off the crowded lane", veteran.isHopping)
    assertTrue("Veteran frog hops to a different open DepthLane", veteran.depthLane != com.example.model.DepthLane.FOREGROUND)
    assertEquals("Newcomer frog stays smoothly on FOREGROUND", com.example.model.DepthLane.FOREGROUND, newcomer.depthLane)

    // Complete the veteran's parabolic hop
    repeat(25) {
      idleFrogs = com.example.model.FrogMotionEngine.stepFrogs(
        frogs = idleFrogs,
        dt = 0.04f,
        stage = com.example.model.TreeStage.WOODY_MATURE,
      )
    }
    val landedVeteran = idleFrogs.first { it.uid == 1L }
    val landedNewcomer = idleFrogs.first { it.uid == 2L }
    assertFalse("Veteran frog finishes its evade hop smoothly", landedVeteran.isHopping)
    assertTrue("Veteran and newcomer rest on separate lanes", landedVeteran.depthLane != landedNewcomer.depthLane)

    // (a2) Two IDLE ground companions (cannot hop lanes) stopped close on FOREGROUND:
    //      smooth dt-scaled slide separates them gradually without single-frame teleporting.
    var companions = listOf(
      com.example.model.CompanionCritter(
        uid = 21L,
        species = com.example.model.SpeciesId.WHITE_RABBIT,
        normX = 0.44f,
        normY = com.example.model.DepthLane.FOREGROUND.groundY,
      ),
      com.example.model.CompanionCritter(
        uid = 22L,
        species = com.example.model.SpeciesId.KITTEN,
        normX = 0.48f,
        normY = com.example.model.DepthLane.FOREGROUND.groundY,
      ),
    )
    val afterOneTick = com.example.model.MeadowAnimalSeparator.resolveSameLayerAnimalOverlap(
      frogs = emptyList(),
      ecosystemCreatures = emptyList(),
      wildSquirrel = null,
      tamedSquirrel = null,
      sparrow = null,
      companions = companions,
      stage = com.example.model.TreeStage.WOODY_MATURE,
      dt = 0.02f,
    ).companions
    val stepDelta = kotlin.math.abs(afterOneTick[0].normX - 0.44f)
    assertTrue("Idle separation slides smoothly per tick (no teleport jump: delta=$stepDelta)", stepDelta in 0.001f..0.015f)

    companions = afterOneTick
    repeat(40) {
      companions = com.example.model.MeadowAnimalSeparator.resolveSameLayerAnimalOverlap(
        frogs = emptyList(),
        ecosystemCreatures = emptyList(),
        wildSquirrel = null,
        tamedSquirrel = null,
        sparrow = null,
        companions = companions,
        stage = com.example.model.TreeStage.WOODY_MATURE,
        dt = 0.04f,
      ).companions
    }
    val compGap = kotlin.math.abs(companions[1].normX - companions[0].normX)
    val expectedCompGap = ((0.086f / com.example.model.TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT) * com.example.model.DepthLane.FOREGROUND.depthScale * 2f) * 0.90f
    assertTrue("Two idle companions finish cleanly separated (gap=$compGap, req=$expectedCompGap)", compGap >= expectedCompGap)

    // (b) A MOVING ground animal walking past an IDLE/BUSY animal on the SAME DepthLane:
    //     NEVER gets pushed back or blocked in X, smoothly weaves subDepthOffsetY within [-0.012f..+0.012f],
    //     reaches its target, and relaxes subDepthOffsetY back toward 0f once past.
    val stationaryBusyFrog = com.example.model.ActiveFrog(
      uid = 50L,
      normX = 0.30f,
      normY = com.example.model.DepthLane.TREE_LEVEL.groundY,
      depthLane = com.example.model.DepthLane.TREE_LEVEL,
      hopStartLane = com.example.model.DepthLane.TREE_LEVEL,
      isLarge = true,
      isPreparingAim = true,
      preAimRemainingSec = 5f,
    )
    var walkingBoar = com.example.model.EcosystemCreature(
      uid = 60L,
      kind = com.example.model.EcosystemCreatureKind.WILD_BOAR,
      depthLane = com.example.model.DepthLane.TREE_LEVEL,
      normX = 0.10f,
      normY = com.example.model.DepthLane.TREE_LEVEL.groundY,
      facingRight = true,
      behavior = com.example.model.CreatureBehaviorState.APPROACHING_TREE,
      isLeftSideOfTree = true,
    )

    var prevBoarX = walkingBoar.normX
    var peakAbsWeave = 0f
    repeat(85) {
      // Advance boar steadily rightward toward 0.65f past the busy frog at 0.30f
      val nextX = (walkingBoar.normX + 0.007f).coerceAtMost(0.68f)
      walkingBoar = walkingBoar.copy(normX = nextX)

      val sep = com.example.model.MeadowAnimalSeparator.resolveSameLayerAnimalOverlap(
        frogs = listOf(stationaryBusyFrog),
        ecosystemCreatures = listOf(walkingBoar),
        wildSquirrel = null,
        tamedSquirrel = null,
        sparrow = null,
        companions = emptyList(),
        stage = com.example.model.TreeStage.WOODY_MATURE,
        dt = 0.04f,
      )
      walkingBoar = sep.ecosystemCreatures.first()
      assertTrue(
        "Moving boar must NEVER be blocked or pushed backward (prevX=$prevBoarX, nowX=${walkingBoar.normX})",
        walkingBoar.normX >= prevBoarX - 0.0001f,
      )
      assertEquals("Moving boar stays on its DepthLane while passing", com.example.model.DepthLane.TREE_LEVEL, walkingBoar.depthLane)
      assertTrue(
        "Micro depth-weave stays strictly within [-0.012f, +0.012f] (actual=${walkingBoar.subDepthOffsetY})",
        kotlin.math.abs(walkingBoar.subDepthOffsetY) <= com.example.model.MeadowAnimalSeparator.MAX_SUB_DEPTH_OFFSET_Y + 0.0001f,
      )
      if (kotlin.math.abs(walkingBoar.subDepthOffsetY) > peakAbsWeave) {
        peakAbsWeave = kotlin.math.abs(walkingBoar.subDepthOffsetY)
      }
      prevBoarX = walkingBoar.normX
    }
    assertTrue("Moving boar smoothly reached past the stationary frog to its destination (x=${walkingBoar.normX})", walkingBoar.normX >= 0.65f)
    assertTrue("Moving boar actively wove subDepthOffsetY when passing same-lane frog (peak=$peakAbsWeave)", peakAbsWeave >= 0.005f)
    assertTrue(
      "Moving boar relaxed subDepthOffsetY back near 0f after passing (final=${walkingBoar.subDepthOffsetY})",
      kotlin.math.abs(walkingBoar.subDepthOffsetY) < 0.003f,
    )

    // (c) Animals on DIFFERENT DepthLanes at the exact same X never push each other
    val crossLayerFrogs = listOf(
      com.example.model.ActiveFrog(
        uid = 10L,
        normX = 0.62f,
        normY = com.example.model.DepthLane.FOREGROUND.groundY,
        depthLane = com.example.model.DepthLane.FOREGROUND,
        hopStartLane = com.example.model.DepthLane.FOREGROUND,
        isLarge = false,
      ),
      com.example.model.ActiveFrog(
        uid = 11L,
        normX = 0.62f,
        normY = com.example.model.DepthLane.BACK.groundY,
        depthLane = com.example.model.DepthLane.BACK,
        hopStartLane = com.example.model.DepthLane.BACK,
        isLarge = true,
      ),
    )
    val crossResult = com.example.model.MeadowAnimalSeparator.resolveSameLayerAnimalOverlap(
      frogs = crossLayerFrogs,
      ecosystemCreatures = emptyList(),
      wildSquirrel = null,
      tamedSquirrel = null,
      sparrow = null,
      companions = emptyList(),
      stage = com.example.model.TreeStage.WOODY_MATURE,
      dt = 0.04f,
    )
    assertEquals("Foreground frog keeps X across layers", 0.62f, crossResult.frogs[0].normX, 0.0005f)
    assertEquals("Back frog keeps X across layers", 0.62f, crossResult.frogs[1].normX, 0.0005f)

    // (d) Foot-Y Z-ordering inside a DepthLane & airborne parabolic jump priority
    val backFootZ = com.example.model.MeadowAnimalSeparator.groundAnimalZIndex(
      depthLane = com.example.model.DepthLane.TREE_LEVEL,
      effectiveFootY = com.example.model.DepthLane.TREE_LEVEL.groundY - 0.010f,
      isAirborneHopping = false,
      tieBreakerUid = 1L,
    )
    val frontFootZ = com.example.model.MeadowAnimalSeparator.groundAnimalZIndex(
      depthLane = com.example.model.DepthLane.TREE_LEVEL,
      effectiveFootY = com.example.model.DepthLane.TREE_LEVEL.groundY + 0.010f,
      isAirborneHopping = false,
      tieBreakerUid = 2L,
    )
    val airborneHopZ = com.example.model.MeadowAnimalSeparator.groundAnimalZIndex(
      depthLane = com.example.model.DepthLane.TREE_LEVEL,
      effectiveFootY = com.example.model.DepthLane.TREE_LEVEL.groundY,
      isAirborneHopping = true,
      tieBreakerUid = 3L,
    )
    val nextLaneGroundedZ = com.example.model.MeadowAnimalSeparator.groundAnimalZIndex(
      depthLane = com.example.model.DepthLane.FOREGROUND,
      effectiveFootY = com.example.model.DepthLane.FOREGROUND.groundY - 0.012f,
      isAirborneHopping = false,
      tieBreakerUid = 4L,
    )
    assertTrue("Larger foot Y inside same DepthLane renders in front ($frontFootZ > $backFootZ)", frontFootZ > backFootZ)
    assertTrue("Airborne hopping frog/squirrel renders in front of grounded same-lane neighbors ($airborneHopZ > $frontFootZ)", airborneHopZ > frontFootZ)
    assertTrue("Airborne hopping stays cleanly behind the next closer DepthLane ($airborneHopZ < $nextLaneGroundedZ)", airborneHopZ < nextLaneGroundedZ)
  }

  @Test
  fun optionBFrogNumberPhysicsHasZeroJitterSpinOrBoundaryOscillation() {
    val dt = 1f / 60f
    val rng = Random(77)

    // 1. Stationary wild frog and tamed halo/bubble frog resting directly on numbers -> ZERO jitter, spin, or bounce over 5s
    val wildResting = ActiveFrog(
      uid = 9001L,
      isLarge = true,
      normX = 0.36f,
      normY = DepthLane.FOREGROUND.groundY,
      depthLane = DepthLane.FOREGROUND,
      isHopping = false,
      isTamed = false,
    )
    val tamedBubbleResting = ActiveFrog(
      uid = 9002L,
      isLarge = false,
      normX = 0.44f,
      normY = DepthLane.TREE_LEVEL.groundY,
      depthLane = DepthLane.TREE_LEVEL,
      isHopping = false,
      isTamed = true,
    )
    var numA = com.example.model.DroppedToken(
      uid = 101L, isNumber = true, numberValue = 2,
      normX = 0.365f, normY = DepthLane.FOREGROUND.groundY,
      depthLane = DepthLane.FOREGROUND, tiltZDeg = 17f, isSettled = true,
    )
    var numB = com.example.model.DroppedToken(
      uid = 102L, isNumber = true, numberValue = 8,
      normX = 0.445f, normY = DepthLane.TREE_LEVEL.groundY,
      depthLane = DepthLane.TREE_LEVEL, tiltZDeg = -21f, isSettled = true,
    )
    repeat(300) { frame ->
      val nowMs = 1_000L + frame * 16L
      val col = com.example.model.FrogMotionEngine.resolveSameLayerCollisions(
        frogs = listOf(wildResting, tamedBubbleResting),
        tokens = listOf(numA, numB),
        seeds = emptyList(),
        bags = emptyList(),
        nowMs = nowMs,
        random = rng,
      )
      assertFalse("Resting wild/bubble frogs must never collide with numbers (frame=$frame)", col.hadCollision)
      val lc = DepthLane.entries.associateWith { 0 }.toMutableMap()
      numA = com.example.model.GroundPhysicsEngine.stepToken(col.tokens[0], dt, TreeStage.SAPLING, lc, emptyList(), emptyList(), rng).token
      numB = com.example.model.GroundPhysicsEngine.stepToken(col.tokens[1], dt, TreeStage.SAPLING, lc, emptyList(), emptyList(), rng).token
      val inter = com.example.model.GroundPhysicsEngine.resolveSameLayerObjectInteractions(
        tokens = listOf(numA, numB), seeds = emptyList(), bags = emptyList(), stage = TreeStage.SAPLING,
      )
      numA = inter.tokens[0]
      numB = inter.tokens[1]
    }
    assertEquals(0.365f, numA.normX, 0.0001f)
    assertEquals(0.445f, numB.normX, 0.0001f)
    assertEquals(17f, numA.tiltZDeg, 0.0001f)
    assertEquals(-21f, numB.tiltZDeg, 0.0001f)
    assertTrue(numA.isSettled && numB.isSettled)

    // 2. Boundary corner + sibling trap: frog hopping into a number pinned against FOREGROUND right edge (0.85f)
    //    must absorb contact without oscillating, spinning, or leaving the lane.
    var trappedNum = com.example.model.DroppedToken(
      uid = 201L, isNumber = true, numberValue = 5,
      normX = 0.845f, normY = DepthLane.FOREGROUND.groundY,
      depthLane = DepthLane.FOREGROUND, tiltZDeg = 9f, isSettled = true,
    )
    var siblingNum = com.example.model.DroppedToken(
      uid = 202L, isNumber = true, numberValue = 6,
      normX = 0.71f, normY = DepthLane.FOREGROUND.groundY,
      depthLane = DepthLane.FOREGROUND, tiltZDeg = -9f, isSettled = true,
    )
    val boundaryHopper = ActiveFrog(
      uid = 9003L,
      isLarge = true,
      normX = 0.82f,
      normY = DepthLane.FOREGROUND.groundY,
      depthLane = DepthLane.FOREGROUND,
      hopStartLane = DepthLane.FOREGROUND,
      hopStartX = 0.74f,
      hopTargetX = 0.90f,
      hopProgress = 0.78f,
      isHopping = true,
      facingRight = true,
    )
    val initialPinnedX = trappedNum.normX
    repeat(180) { frame ->
      val nowMs = 10_000L + frame * 16L
      val col = com.example.model.FrogMotionEngine.resolveSameLayerCollisions(
        frogs = listOf(boundaryHopper),
        tokens = listOf(trappedNum, siblingNum),
        seeds = emptyList(),
        bags = emptyList(),
        nowMs = nowMs,
        random = rng,
      )
      val lc = DepthLane.entries.associateWith { 0 }.toMutableMap().apply { put(DepthLane.FOREGROUND, 2) }
      val s1 = com.example.model.GroundPhysicsEngine.stepToken(col.tokens[0], dt, TreeStage.SAPLING, lc, listOf(col.tokens[1].normX), emptyList(), rng).token
      val s2 = com.example.model.GroundPhysicsEngine.stepToken(col.tokens[1], dt, TreeStage.SAPLING, lc, listOf(s1.normX), emptyList(), rng).token
      val inter = com.example.model.GroundPhysicsEngine.resolveSameLayerObjectInteractions(
        tokens = listOf(s1, s2), seeds = emptyList(), bags = emptyList(), stage = TreeStage.SAPLING,
      )
      trappedNum = inter.tokens[0]
      siblingNum = inter.tokens[1]
      assertEquals("Boundary-pinned number must stay grounded (vy == 0)", 0f, trappedNum.vy, 0.0001f)
      assertEquals("Boundary-pinned number must never spin", 9f, trappedNum.tiltZDeg, 0.0001f)
    }
    assertTrue("Boundary-pinned number must stay settled without oscillating", abs(trappedNum.normX - initialPinnedX) <= 0.01f)
    assertTrue(trappedNum.isSettled && siblingNum.isSettled)

    // 3. Seeds keep their existing frog collision behavior untouched (Option B applied only to numbers)
    val seed = com.example.model.DroppedSeed(
      uid = 301L,
      kind = com.example.model.SeedKind.KNOWLEDGE_TREE,
      normX = 0.45f,
      normY = DepthLane.TREE_LEVEL.groundY,
      depthLane = DepthLane.TREE_LEVEL,
      isSettled = true,
    )
    val frogNearSeed = wildResting.copy(normX = 0.42f, normY = DepthLane.TREE_LEVEL.groundY, depthLane = DepthLane.TREE_LEVEL)
    val seedCol = com.example.model.FrogMotionEngine.resolveSameLayerCollisions(
      frogs = listOf(frogNearSeed),
      tokens = emptyList(),
      seeds = listOf(seed),
      bags = emptyList(),
      nowMs = 20_000L,
      random = rng,
    )
    assertTrue("Seeds must still preserve existing frog collision behavior", seedCol.hadCollision)
    assertTrue("Seeds must still pop gently on frog contact", seedCol.seeds[0].vy < 0f)
  }

  @Test
  fun dynamicAnimalGroundShadowsFollowSunMoonAndMotion() {
    val w = 1080f
    val h = 2340f
    val animalX = 0.50f
    val groundY = DepthLane.FOREGROUND.groundY

    // 1. Morning sun on the left casts shadow to the RIGHT; late afternoon sun on the right casts shadow to the LEFT
    val morningLight = com.example.model.GroundShadowEngine.computeCelestialLight(dayNightProgress = 0.04f, weatherProgress = 0f)
    val noonLight = com.example.model.GroundShadowEngine.computeCelestialLight(dayNightProgress = 0.29f, weatherProgress = 0f)
    val eveningLight = com.example.model.GroundShadowEngine.computeCelestialLight(dayNightProgress = 0.56f, weatherProgress = 0f)
    assertFalse("Daytime light must be sunlight", morningLight.isMoonlight)
    assertTrue("Morning sun sits left of center (${morningLight.lightNormX})", morningLight.lightNormX < 0.35f)
    assertTrue("Evening sun sits right of center (${eveningLight.lightNormX})", eveningLight.lightNormX > 0.70f)

    val morningShadow = com.example.model.GroundShadowEngine.computeAnimalShadow(
      animalNormX = animalX, groundNormY = groundY, altitudeNorm = 0f,
      visualSizePx = 140f, screenWidthPx = w, screenHeightPx = h, light = morningLight,
    )
    val noonShadow = com.example.model.GroundShadowEngine.computeAnimalShadow(
      animalNormX = animalX, groundNormY = groundY, altitudeNorm = 0f,
      visualSizePx = 140f, screenWidthPx = w, screenHeightPx = h, light = noonLight,
    )
    val eveningShadow = com.example.model.GroundShadowEngine.computeAnimalShadow(
      animalNormX = animalX, groundNormY = groundY, altitudeNorm = 0f,
      visualSizePx = 140f, screenWidthPx = w, screenHeightPx = h, light = eveningLight,
    )
    val footX = animalX * w
    assertTrue("Morning sun on left must cast shadow to the right (${morningShadow.centerXPx} > $footX)", morningShadow.centerXPx > footX + 8f)
    assertTrue("Evening sun on right must cast shadow to the left (${eveningShadow.centerXPx} < $footX)", eveningShadow.centerXPx < footX - 8f)
    assertTrue("Noon shadow must be closer to feet than evening shadow", abs(noonShadow.centerXPx - footX) < abs(eveningShadow.centerXPx - footX))

    // 2. Moonlight activates at night and flips cast direction cleanly across the lunar arc
    val earlyMoon = com.example.model.GroundShadowEngine.computeCelestialLight(dayNightProgress = 0.72f, weatherProgress = 0f)
    val lateMoon = com.example.model.GroundShadowEngine.computeCelestialLight(dayNightProgress = 0.96f, weatherProgress = 0f)
    assertTrue("Night light must switch to moonlight", earlyMoon.isMoonlight && lateMoon.isMoonlight)
    val earlyMoonShadow = com.example.model.GroundShadowEngine.computeAnimalShadow(
      animalNormX = animalX, groundNormY = groundY, altitudeNorm = 0f,
      visualSizePx = 140f, screenWidthPx = w, screenHeightPx = h, light = earlyMoon,
    )
    val lateMoonShadow = com.example.model.GroundShadowEngine.computeAnimalShadow(
      animalNormX = animalX, groundNormY = groundY, altitudeNorm = 0f,
      visualSizePx = 140f, screenWidthPx = w, screenHeightPx = h, light = lateMoon,
    )
    assertTrue("Moon shadows must be tagged as moonlight", earlyMoonShadow.isMoonlight && lateMoonShadow.isMoonlight)
    assertTrue("Moon rising left casts shadow right (${earlyMoonShadow.centerXPx} > $footX)", earlyMoonShadow.centerXPx > footX)
    assertTrue("Moon setting right casts shadow left (${lateMoonShadow.centerXPx} < $footX)", lateMoonShadow.centerXPx < footX)

    // 3. Airborne jump shrinks & softens shadow while shifting further away from light along the ground
    val jumpingShadow = com.example.model.GroundShadowEngine.computeAnimalShadow(
      animalNormX = animalX, groundNormY = groundY, altitudeNorm = 0.08f,
      visualSizePx = 140f, screenWidthPx = w, screenHeightPx = h, light = morningLight,
    )
    assertTrue("Jumping shadow must shrink (${jumpingShadow.radiusXPx} < ${morningShadow.radiusXPx})", jumpingShadow.radiusXPx < morningShadow.radiusXPx)
    assertTrue("Jumping shadow must soften (${jumpingShadow.castAlpha} < ${morningShadow.castAlpha})", jumpingShadow.castAlpha < morningShadow.castAlpha)
    assertTrue("Jumping shadow must detach contact core (${jumpingShadow.contactAlpha} < ${morningShadow.contactAlpha})", jumpingShadow.contactAlpha < morningShadow.contactAlpha)

    // 4. Rainy overcast softens directional cast shadow vs clear sun, and crouch/stride deforms shadow width
    val rainyLight = com.example.model.GroundShadowEngine.computeCelestialLight(dayNightProgress = 0.04f, weatherProgress = 1f)
    assertTrue("Rain must soften cast shadow strength", rainyLight.shadowStrength < morningLight.shadowStrength)
    val crouchStretch = com.example.model.GroundShadowEngine.hoppingMotionStretch(isHopping = true, hopProgress = 0.20f, idleBreathPhase = 0f)
    val airStretch = com.example.model.GroundShadowEngine.hoppingMotionStretch(isHopping = true, hopProgress = 0.70f, idleBreathPhase = 0f)
    assertTrue("Pre-jump crouch widens shadow ($crouchStretch > 0)", crouchStretch > 0f)
    assertTrue("Mid-air stretch narrows shadow ($airStretch < $crouchStretch)", airStretch < crouchStretch)
  }

  @Test
  fun creatureJournalJsonParsesSixSampleCreaturesWithValidFields() {
    val assetFile = java.io.File("src/main/assets/creatures.json")
      .takeIf { it.exists() }
      ?: java.io.File("app/src/main/assets/creatures.json")
    assertTrue("creatures.json asset file must exist at ${assetFile.path}", assetFile.exists())

    val rawJson = assetFile.readText(Charsets.UTF_8)
    val entries = com.example.model.CreatureJournalRepository.parseJson(rawJson)
    // Synced with CreatureJournalTest: 39 creatures, variants & plants (jungle animals, mushrooms, support vine added)
    assertEquals("creatures.json must contain all 39 creatures, bugs & plants across levels", 39, entries.size)

    val expectedCoreNames = listOf("Ếch xanh", "Cá chép", "Chim sơn ca", "Bướm vàng", "Rùa con", "Ong mật", "Bọ rùa", "Kiến nhỏ", "Chuồn chuồn", "Sâu bướm")
    assertTrue(
      "creatures.json must include all core creatures and bugs",
      entries.map { it.name }.containsAll(expectedCoreNames),
    )
    assertEquals("Creature IDs must be unique", entries.size, entries.map { it.id }.toSet().size)
    assertTrue("Starter frog_green must default unlocked=true", entries.first { it.id == "frog_green" }.unlocked)
    assertEquals(
      "Non-starter entries must default unlocked=false",
      entries.size - 1,
      entries.count { !it.unlocked },
    )

    entries.forEach { entry ->
      assertTrue("id must be non-blank", entry.id.isNotBlank())
      assertTrue("name must be non-blank", entry.name.isNotBlank())
      assertTrue("zone must be non-blank", entry.zone.isNotBlank())
      assertTrue("description must be non-blank", entry.description.isNotBlank())
      assertTrue("image must be non-blank", entry.image.isNotBlank())
      assertTrue(
        "tapeColor ${entry.tapeColor} must be valid hex",
        com.example.model.CreatureJournalRepository.isValidHexColor(entry.tapeColor),
      )
      assertTrue(
        "rotateDeg ${entry.rotateDeg} for ${entry.id} must be within -2.4..2.2",
        entry.rotateDeg in -2.4f..2.2f,
      )
      val argb = com.example.model.CreatureJournalRepository.parseHexColorArgb(entry.tapeColor)
      assertTrue("Parsed ARGB color must be opaque", (argb ushr 24) == 0xFFL)
    }

    // Also verify default fallback when unlocked key is omitted in custom JSON
    val omittedUnlockedJson = """[{"id":"test_c","name":"Test","zone":"Z","description":"D","tapeColor":"#FFFFFF","rotateDeg":0.5,"image":"sprite_frog_green"}]"""
    val parsedOmitted = com.example.model.CreatureJournalRepository.parseJson(omittedUnlockedJson)
    assertEquals(1, parsedOmitted.size)
    assertTrue("Omitted unlocked field must safely default to true", parsedOmitted.first().unlocked)
  }

  @Test
  fun pageTurnPaperRustlePcmSynthesisProducesSmoothBoundedAudio() {
    val pcm = com.example.audio.AudioFeedbackManager.generatePaperRustlePcm(
      durationMs = 155,
      volume = 0.24f,
      sampleRate = 22050,
      random = Random(469),
    )
    assertTrue("PCM buffer length should match ~155ms at 22050Hz (${pcm.size})", pcm.size in 3300..3500)
    val peak = pcm.maxOf { abs(it.toInt()) }
    assertTrue("Synthesized paper rustle must contain audible non-zero energy (peak=$peak)", peak > 300)
    assertTrue("Synthesized paper rustle must stay gentle and never clip (peak=$peak)", peak < 32767)
    // First and last samples taper smoothly to ~0 to avoid speaker clicks
    assertTrue("First sample must taper near zero (${pcm.first()})", abs(pcm.first().toInt()) < 25)
    assertTrue("Last sample must taper near zero (${pcm.last()})", abs(pcm.last().toInt()) < 25)
  }

  @Test
  fun physicsPageFlipEngineStripMathSpringPaginationAndRapidTapTests() {
    // 1. Dynamic pagination: Front cover spread (0) + dynamic pairs + WaitingDiscovery when odd
    val sixEntries = com.example.model.CreatureJournalRepository.defaultEntries.take(6)
    val evenSpreads = com.example.model.PageFlipPhysics.buildJournalSpreads(sixEntries)
    assertEquals("Front cover + 3 pairs = 4 spreads for 6 entries", 4, evenSpreads.size)
    assertTrue(evenSpreads[0].left is com.example.model.JournalPageContent.InsideCover)
    assertTrue(evenSpreads[0].right is com.example.model.JournalPageContent.FrontCover)
    assertTrue(evenSpreads[3].right is com.example.model.JournalPageContent.Creature)

    val fiveEntries = sixEntries.take(5)
    val oddSpreads = com.example.model.PageFlipPhysics.buildJournalSpreads(fiveEntries)
    assertEquals("Front cover + 3 spreads for 5 entries", 4, oddSpreads.size)
    assertTrue(
      "Odd creature count must place WaitingDiscovery on last right page",
      oddSpreads.last().right is com.example.model.JournalPageContent.WaitingDiscovery,
    )

    // 2. 6-strip kinematics & face-flip + paper shading equations
    val flatStart = com.example.model.PageFlipPhysics.computeStrips(progress = 0f, direction = 1, pageWidthPx = 300f)
    assertEquals(6, flatStart.strips.size)
    flatStart.strips.forEach { strip ->
      assertEquals(0f, strip.worldAngleDeg, 0.001f)
      assertFalse(strip.showBackFace)
      assertEquals(0f, strip.paperShadeAlpha, 0.001f)
    }

    val midTurn = com.example.model.PageFlipPhysics.computeStrips(progress = 0.5f, direction = 1, pageWidthPx = 300f)
    // Outer strips curl smoothly via sin(PI * q) and CURL = 11f
    assertTrue(
      "Outer strip must lag behind spine via curl (${midTurn.strips[4].worldAngleDeg} > ${midTurn.strips[0].worldAngleDeg})",
      midTurn.strips[4].worldAngleDeg > midTurn.strips[0].worldAngleDeg,
    )

    val pastNinety = com.example.model.PageFlipPhysics.computeStrips(progress = 0.78f, direction = 1, pageWidthPx = 300f)
    assertTrue("Past 90 deg (cos < 0) strips must switch to back face", pastNinety.strips.first().showBackFace)
    val backStrip = pastNinety.strips.first()
    assertEquals(
      "Back face shading must follow (1 + cos) * 0.2f",
      ((1f + backStrip.cosAngle) * 0.2f).coerceIn(0f, 0.45f),
      backStrip.paperShadeAlpha,
      0.001f,
    )

    // 3. Spring equation (acc = 48*(t-p) - 12.6*v, bounce 0.2) converges cleanly to target 1.0f
    var p = 0.4f
    var v = 2.5f
    repeat(180) {
      val next = com.example.model.PageFlipPhysics.stepSpring(p = p, v = v, target = 1f, dtSec = 1f / 60f)
      p = next.first
      v = next.second
      assertTrue("Progress must remain clamped within 0..1", p in 0f..1f)
    }
    assertEquals("Spring must settle at 1.0f", 1f, p, 0.005f)
    assertEquals("Velocity must damp to ~0", 0f, v, 0.02f)

    // Boundary bounce test: overshooting past 1.0 bounces velocity back with -0.2f factor
    val bounced = com.example.model.PageFlipPhysics.stepSpring(p = 0.99f, v = 6f, target = 1f, dtSec = 1f / 60f)
    assertEquals(1f, bounced.first, 0.0001f)
    assertTrue("Overshoot velocity must reverse cleanly with 0.2 bounce", bounced.second < 0f)

    // 4. Rapid consecutive taps never get stuck or go out of bounds
    val ctrl = com.example.model.PageFlipController(spreadCount = evenSpreads.size)
    val callbacks = mutableListOf<Int>()
    repeat(12) {
      ctrl.onTapSide(isRightSide = true, reducedMotion = false)?.let { callbacks += it }
      ctrl.stepFrame(1f / 60f)?.let { callbacks += it }
    }
    assertTrue("Rapid taps forward must stay within 0..3", ctrl.currentSpread in 0..3)
    repeat(120) {
      ctrl.stepFrame(1f / 60f)?.let { callbacks += it }
    }
    assertEquals("After rapid forward taps settle, spread must rest at last spread (3)", 3, ctrl.currentSpread)
    assertFalse("Controller must not remain stuck turning", ctrl.isTurning)
    assertTrue("onPageTurn callback must fire cleanly on turns", callbacks.isNotEmpty())

    // Reduced motion snaps immediately without physics loop
    val rmCtrl = com.example.model.PageFlipController(spreadCount = evenSpreads.size)
    assertEquals(1, rmCtrl.onTapSide(isRightSide = true, reducedMotion = true))
    assertFalse("Reduced motion must not leave turning animation active", rmCtrl.isTurning)

    // 5. Responsive sizing maintains 264:172 aspect ratio & ~86% width without vertical overflow
    val phonePortrait = com.example.model.PageFlipPhysics.computeResponsiveBookSize(
      screenWidthDp = 360f,
      maxWidthDp = 340f,
      maxHeightDp = 500f,
    )
    assertEquals(360f * 0.86f, phonePortrait.widthDp, 0.5f)
    assertEquals(264f / 172f, phonePortrait.widthDp / phonePortrait.heightDp, 0.01f)

    val shortLandscape = com.example.model.PageFlipPhysics.computeResponsiveBookSize(
      screenWidthDp = 800f,
      maxWidthDp = 760f,
      maxHeightDp = 240f,
    )
    assertTrue("Short landscape height must never overflow maxHeightDp", shortLandscape.heightDp <= 240.01f)
    assertEquals(264f / 172f, shortLandscape.widthDp / shortLandscape.heightDp, 0.01f)
  }

  @Test
  fun landscapeConversion_bookSizingDiagonalStreamAndHudSafeSpawns_verified() {
    // 1. Landscape Creature Journal modal sizing: header + frame subtracted FIRST, zero vertical overflow across 16:9 & 20:9
    val viewports = listOf(
      640f to 360f, // Compact 16:9 landscape
      731f to 411f, // Standard 16:9 landscape
      800f to 360f, // Compact 20:9 landscape
      915f to 412f, // Tall phone 20:9 landscape
    )
    viewports.forEach { (vw, vh) ->
      val outerV = 16f
      val outerH = 20f
      val headerH = 32f
      val frameV = 22f
      val frameH = 24f
      val size = com.example.model.PageFlipPhysics.computeLandscapeModalBookSize(
        viewportWidthDp = vw,
        viewportHeightDp = vh,
        verticalOuterPaddingDp = outerV,
        horizontalOuterPaddingDp = outerH,
        headerChromeHeightDp = headerH,
        frameVerticalChromeDp = frameV,
        frameHorizontalChromeDp = frameH,
      )
      val totalH = outerV + headerH + frameV + size.heightDp
      val totalW = outerH + frameH + size.widthDp
      assertTrue("Total modal height ($totalH) must fit within ${vh}dp on ${vw}x${vh}", totalH <= vh + 0.05f)
      assertTrue("Total modal width ($totalW) must fit within ${vw}dp on ${vw}x${vh}", totalW <= vw + 0.05f)
      assertEquals(
        "Book aspect ratio must stay strictly 264:172 on ${vw}x${vh}",
        264f / 172f,
        size.widthDp / size.heightDp,
        0.015f,
      )
    }

    // 2. 16:9 / 20:9 Single-Bank Stream geometry (`bg_stream_bank_left` / `bg_stream_bank_right`):
    //    each featured bank occupies ~20%–35% of display area, leaving wide open water (~65%–80%)
    val axisCount = com.example.model.scenes.StreamMeadowGeometry.AXIS_COUNT
    for (side in com.example.model.stream.StreamBankSide.entries) {
      val estArea = com.example.model.stream.StreamBankProfileCatalog.estimatedDisplayBankAreaFraction(side)
      assertTrue("Bank $side display area ($estArea) must stay within 20%..35%", estArea in 0.20f..0.35f)
      for (axis in 0 until axisCount) {
        val (waterL, waterR) = com.example.model.scenes.StreamMeadowGeometry.riverBoundsAt(
          com.example.model.scenes.StreamMeadowGeometry.axisNormY(axis),
          bankSide = side,
        )
        assertTrue("Water must stay wide on $side axis $axis (width=${waterR - waterL})", waterR - waterL >= 0.58f)
      }
    }

    // 3. Stream frog spawn slots in upper axes stay clear of Top-Left Avatar + Journal HUD (x >= 0.21f)
    val rng = kotlin.random.Random(42)
    repeat(10) { idx ->
      val round = com.example.model.scenes.StreamMeadowEngine.buildRound(
        parentMode = com.example.model.ParentDifficultyMode.DEFAULT,
        treeLevel = 8,
        roundNumber = idx + 1,
        startUid = (idx * 20 + 1).toLong(),
        random = rng,
      )
      round.frogs.filter { it.axisIndex <= 2 && it.mode == com.example.model.scenes.StreamFrogMode.IDLE_GRASS }.forEach { frog ->
        assertTrue(
          "Upper-axis grass frog must not hide behind Top-Left Avatar+Journal HUD (axis=${frog.axisIndex}, x=${frog.normX})",
          frog.normX >= 0.21f,
        )
      }
    }
  }

  @Test
  fun streamIsotropicGrassHopsAndMainFrogTongueReachWithMultiHopChase_verified() {
    // 1. Stream of Knowledge: isotropic grass hop distance & arc peak across 16:9 and 20:9
    val aspect16x9 = 16f / 9f
    val aspect20x9 = 20f / 9f
    val nearAxis = com.example.model.scenes.StreamMeadowGeometry.AXIS_COUNT - 2
    val farAxis = 1
    val step16x9 = com.example.model.scenes.StreamMeadowEngine.grassHopStepNormX(0.13f, nearAxis, aspect16x9)
    val step20x9 = com.example.model.scenes.StreamMeadowEngine.grassHopStepNormX(0.13f, nearAxis, aspect20x9)
    assertEquals(step16x9 * aspect16x9, step20x9 * aspect20x9, 0.0005f)
    assertTrue(
      "Far-axis grass hop step must be strictly smaller than near-axis hop step",
      com.example.model.scenes.StreamMeadowEngine.grassHopStepNormX(0.13f, farAxis, aspect20x9) < step20x9,
    )
    assertEquals(
      0.55f * (0.13f * com.example.model.scenes.StreamMeadowGeometry.axisDepthScale(nearAxis)),
      com.example.model.scenes.StreamMeadowEngine.grassHopPeakNormY(0.13f, nearAxis),
      0.0001f,
    )

    // Verify simulated StreamMeadowEngine grass hop launches compact horizontal travel & parabolic peak
    val streamFrog = com.example.model.scenes.StreamFrog(
      uid = 10L,
      isLarge = false,
      axisIndex = nearAxis,
      targetAxisIndex = nearAxis,
      normX = 0.78f,
      normY = com.example.model.scenes.StreamMeadowGeometry.axisNormY(nearAxis),
      startX = 0.78f,
      startY = com.example.model.scenes.StreamMeadowGeometry.axisNormY(nearAxis),
      targetX = 0.78f,
      targetY = com.example.model.scenes.StreamMeadowGeometry.axisNormY(nearAxis),
      mode = com.example.model.scenes.StreamFrogMode.IDLE_GRASS,
      idleTimerSec = 0.01f,
    )
    val streamInitial = com.example.model.scenes.StreamMeadowState(
      frogs = listOf(streamFrog),
      lessonKind = com.example.model.scenes.StreamLessonKind.SPATIAL_COUNT_GRASS,
      spatialTargetCount = 1,
    )
    val streamAfterHopLaunch = com.example.model.scenes.StreamMeadowEngine.step(
      state = streamInitial,
      dt = 0.05f,
      random = kotlin.random.Random(7),
      aspectRatio = aspect20x9,
    )
    val hoppedStreamFrog = streamAfterHopLaunch.frogs.first()
    assertEquals(com.example.model.scenes.StreamFrogMode.HOPPING_GRASS, hoppedStreamFrog.mode)
    val streamHorizNormX = kotlin.math.abs(hoppedStreamFrog.targetX - hoppedStreamFrog.startX)
    val maxAllowedStreamHoriz = com.example.model.scenes.StreamMeadowEngine.grassHopStepNormX(
      com.example.model.scenes.StreamMeadowEngine.GRASS_MAX_BASE_STEP_H,
      hoppedStreamFrog.targetAxisIndex,
      aspect20x9,
    ) + 0.001f
    assertTrue("Stream grass hop travel ($streamHorizNormX) must stay <= $maxAllowedStreamHoriz on 20:9", streamHorizNormX <= maxAllowedStreamHoriz)
    assertTrue("Stream grass hop peak must be > 0", hoppedStreamFrog.hopPeakNormY > 0f)

    // 2. Main-meadow frog tongue reach limit (MAX_TONGUE_REACH_H = 0.44f) & visual pixel clamping
    assertEquals(0.44f, com.example.model.FrogMotionEngine.MAX_TONGUE_REACH_H, 0.0001f)
    assertTrue(
      com.example.model.FrogMotionEngine.isWithinTongueReach(
        frogX = 0.50f,
        frogY = 0.72f,
        targetX = 0.62f,
        targetY = 0.50f,
        aspectRatio = aspect16x9,
      ),
    )
    assertFalse(
      com.example.model.FrogMotionEngine.isWithinTongueReach(
        frogX = 0.22f,
        frogY = 0.88f,
        targetX = 0.82f,
        targetY = 0.30f,
        aspectRatio = aspect16x9,
      ),
    )
    val (clampedNormX, clampedNormY) = com.example.model.FrogMotionEngine.clampTongueTarget(
      frogX = 0.22f,
      frogY = 0.88f,
      targetX = 0.82f,
      targetY = 0.30f,
      aspectRatio = aspect16x9,
    )
    val clampedNormDist = com.example.model.FrogMotionEngine.isotropicDistanceH(0.22f, 0.88f, clampedNormX, clampedNormY, aspect16x9)
    assertEquals(0.44f, clampedNormDist, 0.002f)

    val (tipPxX, tipPxY) = com.example.model.FrogCanvasController.clampTongueTipPx(
      startXPx = 200f,
      startYPx = 600f,
      targetXPx = 1200f,
      targetYPx = 100f,
      screenHeightPx = 1000f,
    )
    assertEquals(440f, kotlin.math.hypot(tipPxX - 200f, tipPxY - 600f), 0.5f)

    // 3. Out-of-reach prey triggers multi-hop chasing in FrogMotionEngine.stepFrogs until within 0.44f
    val preyX = 0.78f
    val preyY = 0.56f
    var frogs = listOf(
      com.example.model.ActiveFrog(
        uid = 500L,
        isLarge = false,
        normX = 0.22f,
        normY = DepthLane.FOREGROUND.groundY,
        depthLane = DepthLane.FOREGROUND,
        hopStartLane = DepthLane.FOREGROUND,
        hopCooldownSec = 0f,
        facingRight = false,
        chaseBugUid = 999L,
        chaseTargetX = preyX,
        chaseTargetY = preyY,
      ),
    )
    val chaseRng = kotlin.random.Random(11)
    var reachedInRange = false
    repeat(320) {
      frogs = com.example.model.FrogMotionEngine.stepFrogs(
        frogs = frogs,
        dt = 0.03f,
        stage = TreeStage.WOODY_MATURE,
        random = chaseRng,
        aspectRatio = aspect16x9,
      )
      val f = frogs.first()
      assertTrue(
        "Chasing frog must stay inside safe grass X bounds (${f.normX})",
        f.normX in 0.10f..0.90f,
      )
      if (!f.isHopping && com.example.model.FrogMotionEngine.isWithinTongueReach(f.normX, f.normY, preyX, preyY, aspect16x9)) {
        reachedInRange = true
      }
    }
    assertTrue("Chasing frog must hop closer until prey is within 0.44H tongue reach", reachedInRange)
    val arrived = frogs.first()
    assertFalse("Frog must stop hopping once within tongue reach", arrived.isHopping)
    assertTrue("Frog must face toward the prey when stopped in reach", arrived.facingRight)
  }

  @Test
  fun sprintA1TwoViewCameraCurveMaxPanAndAutoResetOnLowLevels() {
    // Lv 1..7: 1-View mode, maxCameraPanY == 0f, auto-reset to LOWER_ROOT, no cloud drift gap
    for (level in 1..7) {
      assertFalse("Lv $level must be 1-View", TreeGeometryHelper.isTwoViewLevel(level))
      assertFalse("Lv $level must not show Cloud Drift Gap", TreeGeometryHelper.hasCloudDriftGap(level))
      assertEquals("Lv $level maxCameraPanY must be 0f", 0f, TreeGeometryHelper.maxCameraPanY(level), 0.0001f)
      assertEquals(
        com.example.model.TreeCameraView.LOWER_ROOT,
        TreeGeometryHelper.resolveCameraViewForLevel(com.example.model.TreeCameraView.UPPER_CANOPY, level),
      )
      assertEquals(
        com.example.model.TreeCameraView.LOWER_ROOT,
        TreeGeometryHelper.resolveCameraViewForLevel(com.example.model.TreeCameraView.PANORAMA_OVERVIEW, level),
      )
      val zoom = TreeGeometryHelper.cameraZoomForLevel(level)
      val hFrac = TreeGeometryHelper.worldHeightFraction(level)
      assertTrue("Lv $level zoom ($zoom) must stay in 1.30..1.80", zoom in 1.30f..1.80f)
      assertTrue("Lv $level worldHeightFrac ($hFrac) must stay in 0.30..0.62", hFrac in 0.30f..0.62f)
    }

    // Lv 8..11: 2-View Mature, maxCameraPanY > 0, no cloud drift gap
    var prevPan = 0f
    for (level in 8..11) {
      assertTrue("Lv $level must be 2-View", TreeGeometryHelper.isTwoViewLevel(level))
      assertFalse("Lv $level must not show Cloud Drift Gap", TreeGeometryHelper.hasCloudDriftGap(level))
      val pan = TreeGeometryHelper.maxCameraPanY(level)
      assertTrue("Lv $level maxCameraPanY ($pan) must increase monotonically", pan > prevPan)
      prevPan = pan
      val zoom = TreeGeometryHelper.cameraZoomForLevel(level)
      val hFrac = TreeGeometryHelper.worldHeightFraction(level)
      assertTrue("Lv $level zoom ($zoom) must stay in 1.08..1.22", zoom in 1.08f..1.22f)
      assertTrue("Lv $level worldHeightFrac ($hFrac) must stay in 1.16..1.34", hFrac in 1.16f..1.34f)
      assertEquals(
        com.example.model.TreeCameraView.UPPER_CANOPY,
        TreeGeometryHelper.resolveCameraViewForLevel(com.example.model.TreeCameraView.UPPER_CANOPY, level),
      )
    }

    // Lv 12..16: 2-View Ancient/Giant with Cloud Drift Gap, taller maxCameraPanY
    for (level in 12..16) {
      assertTrue("Lv $level must be 2-View", TreeGeometryHelper.isTwoViewLevel(level))
      assertTrue("Lv $level must activate Cloud Drift Gap", TreeGeometryHelper.hasCloudDriftGap(level))
      val pan = TreeGeometryHelper.maxCameraPanY(level)
      assertTrue("Lv $level maxCameraPanY ($pan) must exceed previous ($prevPan)", pan > prevPan)
      prevPan = pan
      val zoom = TreeGeometryHelper.cameraZoomForLevel(level)
      val hFrac = TreeGeometryHelper.worldHeightFraction(level)
      assertTrue("Lv $level zoom ($zoom) must stay in 0.85..0.90", zoom in 0.85f..0.90f)
      assertTrue("Lv $level worldHeightFrac ($hFrac) must stay in 1.46..1.56", hFrac in 1.46f..1.56f)
    }
  }

  @Test
  fun sprintA1WorldScreenRoundtripHighCanopyAndLowerRootMouth() {
    // 1. WorldSpace <-> ScreenSpace exact roundtrip for positive and negative worldNormY
    val testYs = listOf(-1.65f, -0.75f, -0.10f, 0.0f, 0.42f, 0.68f, 0.90f)
    val testPans = listOf(0f, 0.79f, 1.09f, 1.35f, 1.75f)
    for (pan in testPans) {
      for (wy in testYs) {
        val sy = TreeGeometryHelper.worldToScreenNormY(wy, pan)
        val roundtrip = TreeGeometryHelper.screenToWorldNormY(sy, pan)
        assertEquals("Roundtrip mismatch for wy=$wy pan=$pan", wy, roundtrip, 0.0001f)
      }
    }

    // 2. Lv 8..16: treeMouthYNorm stays firmly inside LOWER_ROOT (0.36..0.46), while high canopy reaches worldNormY < 0f
    for (level in 8..16) {
      val stage = TreeGeometryHelper.specForLevel(level).stage
      val mouthY = TreeGeometryHelper.treeMouthYNorm(stage, level)
      assertTrue("Lv $level treeMouthYNorm ($mouthY) must stay reachable in LOWER_ROOT 0.36..0.46", mouthY in 0.36f..0.46f)

      val canopyY = TreeGeometryHelper.canopyCenterYNorm(stage, level)
      assertTrue("Lv $level canopyCenterYNorm ($canopyY) must reach worldNormY < 0f", canopyY < 0f)
      val (_, sqY) = TreeGeometryHelper.squirrelCanopyAnchor(stage, level)
      assertTrue("Lv $level squirrel canopy anchor ($sqY) must reach worldNormY < 0f", sqY < 0f)

      // When panned to UPPER_CANOPY, the tree crown top lands cleanly below top HUD (~0.08..0.12f)
      val panY = TreeGeometryHelper.maxCameraPanY(level)
      val treeTopWorldY = TreeGeometryHelper.TREE_GROUND_Y - TreeGeometryHelper.worldHeightFraction(level)
      val treeTopScreenY = TreeGeometryHelper.worldToScreenNormY(treeTopWorldY, panY)
      assertTrue("Lv $level UPPER_CANOPY top ($treeTopScreenY) must sit cleanly below HUD", treeTopScreenY in 0.06f..0.14f)
    }
  }

  @Test
  fun sprintA1EntityScaleBounds34To50DpAndGiantCapAcrossAll16Levels() {
    val screenHeightDp = 360f
    for (level in 1..16) {
      val zoom = TreeGeometryHelper.cameraZoomForLevel(level)
      val frogDp = com.example.model.EntityWorldScaleConfig.computeDisplaySizeDp(
        com.example.model.WorldEntityKey.FROG, zoom, screenHeightDp, DepthLane.TREE_LEVEL,
      )
      val squirrelDp = com.example.model.EntityWorldScaleConfig.computeDisplaySizeDp(
        com.example.model.EntityWorldScaleConfig.baseWorldUnitsFor(SpeciesId.SQUIRREL),
        zoom, screenHeightDp, DepthLane.TREE_LEVEL,
      )
      val sparrowDp = com.example.model.EntityWorldScaleConfig.computeDisplaySizeDp(
        com.example.model.WorldEntityKey.SPARROW, zoom, screenHeightDp, DepthLane.TREE_LEVEL,
      )
      val woodpeckerDp = com.example.model.EntityWorldScaleConfig.computeDisplaySizeDp(
        com.example.model.WorldEntityKey.WOODPECKER, zoom, screenHeightDp, DepthLane.TREE_LEVEL,
      )
      assertTrue("Lv $level Frog ($frogDp dp) must stay in 36..55dp", frogDp in 36f..55f)
      assertTrue("Lv $level Squirrel ($squirrelDp dp) must stay in 36..55dp", squirrelDp in 36f..55f)
      assertTrue("Lv $level Sparrow ($sparrowDp dp) must stay in 36..55dp", sparrowDp in 36f..55f)
      assertTrue("Lv $level Woodpecker ($woodpeckerDp dp) must stay in 36..55dp", woodpeckerDp in 36f..55f)

      listOf(
        com.example.model.WorldEntityKey.BEAR to com.example.model.EntityWorldScaleConfig.LARGE_ANIMAL_MAX_HEIGHT_FRACTION,
        com.example.model.WorldEntityKey.ELEPHANT to com.example.model.EntityWorldScaleConfig.GIANT_HEAVY_MAX_HEIGHT_FRACTION,
        com.example.model.WorldEntityKey.GIRAFFE to com.example.model.EntityWorldScaleConfig.GIANT_TALL_MAX_HEIGHT_FRACTION,
      ).forEach { (giant, maxFrac) ->
        val maxGiantDp = screenHeightDp * maxFrac + 0.01f
        val giantDp = com.example.model.EntityWorldScaleConfig.computeDisplaySizeDp(
          giant, zoom, screenHeightDp, DepthLane.FOREGROUND,
        )
        assertTrue("Lv $level $giant ($giantDp dp) must stay <= ${(maxFrac * 100).toInt()}% H ($maxGiantDp dp)", giantDp <= maxGiantDp)
      }
    }
  }

  @Test
  fun sprintA1InsectLodLv12LowerRootOnlyAndUpperCanopyBugFlightBounds() {
    for (level in 1..16) {
      val zoom = TreeGeometryHelper.cameraZoomForLevel(level)
      val expectedLod = level >= 12
      assertEquals(
        "Lv $level LOWER_ROOT Insect LOD mismatch at zoom=$zoom",
        expectedLod,
        com.example.model.EntityWorldScaleConfig.isInsectLodActive(zoom, com.example.model.TreeCameraView.LOWER_ROOT),
      )
      assertEquals(
        "Lv $level UPPER_CANOPY Insect LOD must match LOWER_ROOT at zoom=$zoom",
        expectedLod,
        com.example.model.EntityWorldScaleConfig.isInsectLodActive(zoom, com.example.model.TreeCameraView.UPPER_CANOPY),
      )
    }

    // View 2 (UPPER_CANOPY) and perched/trunk bugs must share a uniform TREE_LEVEL scale factor
    val treeLevelFactor = DepthLane.TREE_LEVEL.scaleFactor
    listOf(0.24f, 0.36f, 0.56f, 0.86f, 1.18f).forEach { rawFlightScale ->
      assertEquals(
        "UPPER_CANOPY flying bug scale ($rawFlightScale) must unify to TREE_LEVEL ($treeLevelFactor)",
        treeLevelFactor,
        com.example.model.EntityWorldScaleConfig.effectiveActiveBugDepthFactor(
          onTreeTrunk = false,
          isPerchedOnTree = false,
          flightScale = rawFlightScale,
          treeCameraView = com.example.model.TreeCameraView.UPPER_CANOPY,
        ),
        0.0001f,
      )
      assertEquals(
        "Perched bug scale ($rawFlightScale) in LOWER_ROOT must unify to TREE_LEVEL ($treeLevelFactor)",
        treeLevelFactor,
        com.example.model.EntityWorldScaleConfig.effectiveActiveBugDepthFactor(
          onTreeTrunk = false,
          isPerchedOnTree = true,
          flightScale = rawFlightScale,
          treeCameraView = com.example.model.TreeCameraView.LOWER_ROOT,
        ),
        0.0001f,
      )
    }

    // UPPER_CANOPY expands flying bug bounds upward into negative worldNormY around the high canopy
    for (level in 8..16) {
      val stage = TreeGeometryHelper.specForLevel(level).stage
      val upperBounds = BugFlightEngine.flightBoundsFor(
        treeLevel = level,
        treeStage = stage,
        treeCameraView = com.example.model.TreeCameraView.UPPER_CANOPY,
      )
      assertTrue("Lv $level UPPER_CANOPY bug minY (${upperBounds.minY}) must reach < 0f", upperBounds.minY < 0f)
      assertTrue("Lv $level UPPER_CANOPY bug band must have generous vertical span", upperBounds.maxY - upperBounds.minY >= 0.55f)
    }
  }

  @Test
  fun sprintA1PanoramaOverviewPanZeroAndFullTreeFraming() {
    for (level in 1..16) {
      assertEquals(
        "PANORAMA_OVERVIEW must always target cameraPanY == 0f at Lv $level",
        0f,
        TreeGeometryHelper.targetCameraPanY(com.example.model.TreeCameraView.PANORAMA_OVERVIEW, level),
        0.0001f,
      )
    }

    // For Lv 8..16, scaling around PANORAMA_PIVOT_Y = 0.86f fits the full tree top-to-root inside one frame
    val pivotY = TreeGeometryHelper.PANORAMA_PIVOT_Y
    for (level in 8..16) {
      val scale = TreeGeometryHelper.panoramaOverviewScale(level)
      assertTrue("Lv $level panoramaOverviewScale ($scale) must zoom out (< 1f)", scale in 0.28f..0.78f)
      val treeTopWorldY = TreeGeometryHelper.TREE_GROUND_Y - TreeGeometryHelper.worldHeightFraction(level)
      val projectedTopY = pivotY + (treeTopWorldY - pivotY) * scale
      val projectedRootY = pivotY + (TreeGeometryHelper.TREE_GROUND_Y - pivotY) * scale
      assertTrue("Lv $level panorama tree top ($projectedTopY) must fit cleanly inside screen", projectedTopY in 0.04f..0.20f)
      assertTrue("Lv $level panorama tree root ($projectedRootY) must stay cleanly above bottom edge", projectedRootY in 0.65f..0.86f)
    }
  }

  @Test
  fun gentleModeLevelDesignLv1To16WavesStaggeredLv7AndLivelierFlight() {
    val rng = Random(2027)
    val gentleTuning = com.example.model.DifficultyTuningCatalog.GENTLE

    // Lv 1: range 1..5, 3 consecutive numbers
    for (w in 0..5) {
      val wave = NumberWavePlanner.planLessonWave(1, waveIndex = w, parentMode = ParentDifficultyMode.GENTLE, random = rng)
      val nums = wave.entries.map { it.value }
      assertEquals(3, nums.size)
      assertTrue("Lv 1 values $nums must be in 1..5", nums.all { it in 1..5 })
      assertEquals("Lv 1 must be consecutive", listOf(nums[0], nums[0] + 1, nums[0] + 2), nums)
    }

    // Lv 2: range 1..5, 4 consecutive numbers
    for (w in 0..3) {
      val wave = NumberWavePlanner.planLessonWave(2, waveIndex = w, parentMode = ParentDifficultyMode.GENTLE, random = rng)
      val nums = wave.entries.map { it.value }
      assertEquals(4, nums.size)
      assertTrue("Lv 2 values $nums must be in 1..5", nums.all { it in 1..5 })
      assertEquals((nums[0] until nums[0] + 4).toList(), nums)
    }

    // Lv 3: full 1..5 consecutive
    val lv3Nums = NumberWavePlanner.planLessonWave(3, waveIndex = 0, parentMode = ParentDifficultyMode.GENTLE, random = rng)
      .entries.map { it.value }
    assertEquals(listOf(1, 2, 3, 4, 5), lv3Nums)

    // Lv 4: range 6..10, 4-5 consecutive
    for (w in 0..5) {
      val nums = NumberWavePlanner.planLessonWave(4, waveIndex = w, parentMode = ParentDifficultyMode.GENTLE, random = rng)
        .entries.map { it.value }
      assertTrue("Lv 4 size ${nums.size} must be 4..5", nums.size in 4..5)
      assertTrue("Lv 4 values $nums must be in 6..10", nums.all { it in 6..10 })
      assertEquals((nums.first()..nums.last()).toList(), nums)
    }

    // Lv 5: range 1..10, 5 consecutive bridging 5-6
    for (w in 0..5) {
      val nums = NumberWavePlanner.planLessonWave(5, waveIndex = w, parentMode = ParentDifficultyMode.GENTLE, random = rng)
        .entries.map { it.value }
      assertEquals(5, nums.size)
      assertTrue("Lv 5 bridge wave $nums must include both 5 and 6", 5 in nums && 6 in nums)
      assertEquals((nums.first()..nums.last()).toList(), nums)
    }

    // Lv 6: range 1..10, 5-6 consecutive
    for (w in 0..5) {
      val nums = NumberWavePlanner.planLessonWave(6, waveIndex = w, parentMode = ParentDifficultyMode.GENTLE, random = rng)
        .entries.map { it.value }
      assertTrue("Lv 6 size ${nums.size} must be 5..6", nums.size in 5..6)
      assertTrue("Lv 6 values $nums must be in 1..10", nums.all { it in 1..10 })
      assertEquals((nums.first()..nums.last()).toList(), nums)
    }

    // Lv 7: full 1..10, max 5 simultaneous on meadow + staggered bug drops without duplicates
    val lv7Wave = NumberWavePlanner.planLessonWave(7, waveIndex = 0, parentMode = ParentDifficultyMode.GENTLE, random = rng)
    assertEquals((1..10).toList(), lv7Wave.entries.map { it.value })
    assertEquals(5, gentleTuning.maxNumbersOnMeadowForLevel(7))

    val initialLayers = BugFlightEngine.assignInitialLayers(totalCount = 10, groundNumberCount = 0, maxGroundNumbers = 5)
    assertTrue("Initial front swattable bugs <= 3", initialLayers.count { it.isSwattable } <= 3)
    assertTrue("Remaining Lv 7 bugs wait in FAR/FAR_HAZY", initialLayers.count { !it.isSwattable } >= 7)

    // Swat bugs sequentially 1..10 while verifying Lv 7 staggered layer transitions
    var lv7Bugs = lv7Wave.entries.mapIndexed { idx, entry ->
      BugFlightEngine.createFlyingBug(
        uid = 100L + idx,
        species = SpeciesId.BUTTERFLY,
        assignedNumber = entry.value,
        isWaveBug = true,
        depthLayer = initialLayers[idx],
        spawnDelaySec = 0f,
      ).copy(entryProgress = 1f, layerHoldSec = 0f)
    }
    // When meadow already has 5 numbers, front bugs retreat to FAR and do not promote
    val retreated = BugFlightEngine.stepLayerTransitions(
      bugs = lv7Bugs,
      dt = 0.05f,
      groundNumberCount = 5,
      isDuelActive = false,
      maxGroundNumbers = 5,
      retreatFrontWhenFull = true,
    )
    assertEquals(0, retreated.count { it.isWaveBug && it.depthLayer.isSwattable })
    assertEquals(10, retreated.size)

    // Once player feeds numbers so groundNumberCount drops to 3, bugs promote back to swattable front layers
    val promoted = BugFlightEngine.stepLayerTransitions(
      bugs = retreated,
      dt = 0.05f,
      groundNumberCount = 3,
      isDuelActive = false,
      maxGroundNumbers = 5,
      retreatFrontWhenFull = true,
    )
    assertTrue("Waiting Lv 7 bugs must promote back when grass has room (< 5)", promoted.any { it.isWaveBug && it.depthLayer.isSwattable })

    // Sequential swat resolution on Lv 7 yields 1..10 without duplicate numbers
    val droppedSet = mutableSetOf<Int>()
    var seqCursor = 1
    while (lv7Bugs.isNotEmpty()) {
      val swatted = lv7Bugs.first()
      val res = NumberWavePlanner.resolveLessonSwattedDrop(
        treeLevel = 7,
        swattedBug = swatted,
        remainingBugs = lv7Bugs.drop(1),
        groundNumbers = droppedSet,
        nextSequentialStart = seqCursor,
        parentMode = ParentDifficultyMode.GENTLE,
      )
      assertTrue("Lv 7 must never drop duplicate ${res.droppedNumber}", droppedSet.add(res.droppedNumber))
      seqCursor = res.nextSequentialCursor
      lv7Bugs = res.updatedRemainingBugs
    }
    assertEquals((1..10).toSet(), droppedSet)

    // Lv 8..11: gapped random 5-6 numbers in 1..10, unique, non-fixed-parity
    for (lvl in 8..11) {
      for (w in 0..4) {
        val nums = NumberWavePlanner.planLessonWave(lvl, waveIndex = w, parentMode = ParentDifficultyMode.GENTLE, random = rng)
          .entries.map { it.value }
        assertTrue("Lv $lvl size ${nums.size} must be 5..6", nums.size in 5..6)
        assertEquals("Lv $lvl must have unique values", nums.size, nums.toSet().size)
        assertTrue("Lv $lvl must stay in 1..10", nums.all { it in 1..10 })
        assertTrue("Lv $lvl gapped selection must mix even & odd (got $nums)", nums.any { it % 2 == 0 } && nums.any { it % 2 != 0 })
        assertTrue("Lv $lvl must contain gaps (>1) rather than purely consecutive block", nums.zipWithNext { a, b -> b - a }.any { it > 1 })
      }
    }

    // Lv 12..16: full random mix 5-6 numbers in 1..10, grass cap 6, bug speed livelier progressively
    var prevSpeed = BugFlightEngine.effectiveSpeedMultiplier(gentleTuning.bugSpeedMultiplier, ParentDifficultyMode.GENTLE, 11)
    assertEquals(0.60f, prevSpeed, 0.001f)
    for (lvl in 12..16) {
      assertEquals(6, gentleTuning.maxNumbersOnMeadowForLevel(lvl))
      val nums = NumberWavePlanner.planLessonWave(lvl, waveIndex = lvl, parentMode = ParentDifficultyMode.GENTLE, random = rng)
        .entries.map { it.value }
      assertTrue("Lv $lvl size ${nums.size} must be 5..6", nums.size in 5..6)
      assertEquals(nums.size, nums.toSet().size)
      assertTrue("Lv $lvl must stay in 1..10", nums.all { it in 1..10 })
      val spd = BugFlightEngine.effectiveSpeedMultiplier(gentleTuning.bugSpeedMultiplier, ParentDifficultyMode.GENTLE, lvl)
      assertTrue("Lv $lvl bug speed ($spd) must increase over Lv ${lvl - 1} ($prevSpeed)", spd > prevSpeed)
      assertTrue("Lv $lvl bug speed ($spd) must remain gentler than DEFAULT (1.0f)", spd < 1.0f)
      prevSpeed = spd
    }

    // DEFAULT & SUPER modes remain completely unaffected by Gentle speed ramp and wave rules
    assertEquals(1.00f, BugFlightEngine.effectiveSpeedMultiplier(1.00f, ParentDifficultyMode.DEFAULT, 16), 0.001f)
    assertEquals(1.35f, BugFlightEngine.effectiveSpeedMultiplier(1.35f, ParentDifficultyMode.SUPER, 16), 0.001f)
    val defaultLv12 = NumberWavePlanner.planLessonWave(12, waveIndex = 2, parentMode = ParentDifficultyMode.DEFAULT, random = rng)
    assertTrue("DEFAULT Lv 12 still supports EVEN_ONLY/ODD_ONLY", defaultLv12.feedRule == com.example.model.FeedRuleMode.EVEN_ONLY || defaultLv12.feedRule == com.example.model.FeedRuleMode.ODD_ONLY)
  }

  @Test
  fun gentleModeWeatherCycleContinuesAndNumberTokensUseTwoNearestLanesWithDoubleSpacing() {
    // 1. Natural weather & day/night cycle in EnvironmentCycleEngine remains untouched
    var cycle = com.example.model.EnvironmentCycleEngine.createInitialState(Random(42))
    var dayNight = 0f
    var weather = 0f
    var maxWeatherSeen = 0f
    var maxNightSeen = 0f
    repeat(400) {
      val step = EnvironmentCycleEngine.step(
        dt = 2.0f,
        currentDayNight = dayNight,
        currentWeather = weather,
        cycle = cycle,
        random = Random(42),
      )
      cycle = step.cycleState
      dayNight = step.dayNightProgress
      weather = step.weatherProgress
      maxWeatherSeen = maxOf(maxWeatherSeen, step.weatherProgress)
      maxNightSeen = maxOf(maxNightSeen, step.dayNightProgress)
    }
    assertTrue("Natural rain cycle must still occur normally (maxWeather=$maxWeatherSeen)", maxWeatherSeen > 0.55f)
    assertTrue("Natural night cycle must still occur normally (maxNight=$maxNightSeen)", maxNightSeen > 0.70f)

    // 2. MeadowLanePlacer restricts GENTLE number tokens to TREE_LEVEL & FOREGROUND only (never BACK / FAR_BACK)
    val allowedLanes = com.example.model.DifficultyTuningCatalog.GENTLE.allowedNumberLanes()
    assertEquals(listOf(DepthLane.TREE_LEVEL, DepthLane.FOREGROUND), allowedLanes)

    val crowdedCounts = mutableMapOf(
      DepthLane.FOREGROUND to 2,
      DepthLane.TREE_LEVEL to 2,
      DepthLane.BACK to 0,
      DepthLane.FAR_BACK to 0,
    )
    for (xSample in listOf(0.18f, 0.32f, 0.50f, 0.68f, 0.84f)) {
      val picked = MeadowLanePlacer.pickBalancedLane(
        laneCounts = crowdedCounts,
        preferredX = xSample,
        stage = TreeStage.ANCIENT,
        allowedLanes = allowedLanes,
        tokenScale = MeadowLanePlacer.GENTLE_NUMBER_SCALE,
      )
      assertTrue("GENTLE number lane ($picked) must be TREE_LEVEL or FOREGROUND", picked in allowedLanes)
    }
    // nearestLaneForY when dragging near top grass (BACK/FAR_BACK Y) must still clamp number tokens to TREE_LEVEL or FOREGROUND
    val snappedUpper = MeadowLanePlacer.nearestLaneForY(
      normY = DepthLane.FAR_BACK.groundY,
      normX = 0.25f,
      stage = TreeStage.SAPLING,
      allowedLanes = allowedLanes,
    )
    assertTrue("Dragged GENTLE number near FAR_BACK must snap to TREE_LEVEL/FOREGROUND (got $snappedUpper)", snappedUpper in allowedLanes)

    // Letters in GENTLE still use all 4 lanes normally
    val letterPicked = MeadowLanePlacer.pickBalancedLane(
      laneCounts = crowdedCounts,
      preferredX = 0.25f,
      stage = TreeStage.SAPLING,
      allowedLanes = DepthLane.entries,
      tokenScale = 1.0f,
    )
    assertTrue("Letter tokens in GENTLE may still use BACK/FAR_BACK when front lanes are fuller", letterPicked == DepthLane.BACK || letterPicked == DepthLane.FAR_BACK)

    // 3. 1.35x token width scales horizontal visual footprint & physics/squirrel keep GENTLE numbers in 2 nearest lanes with non-overlapping separation
    val width1x = MeadowLanePlacer.tokenVisualWidthNorm(DepthLane.FOREGROUND, tokenScale = 1.0f)
    val widthGentle = MeadowLanePlacer.tokenVisualWidthNorm(DepthLane.FOREGROUND, tokenScale = MeadowLanePlacer.GENTLE_NUMBER_SCALE)
    assertEquals(width1x * 1.35f, widthGentle, 0.0001f)

    val minDist2x = MeadowLanePlacer.minCenterDistanceForMaxOverlap(widthGentle, widthGentle)
    val existingOnForeground = mutableListOf(0.30f)
    val secondSafeX = MeadowLanePlacer.resolveSafeX(
      rawX = 0.31f,
      lane = DepthLane.FOREGROUND,
      stage = TreeStage.SEEDLING,
      existingXInSameLane = existingOnForeground,
      tokenScale = MeadowLanePlacer.GENTLE_NUMBER_SCALE,
    )
    assertTrue(
      "2.0x token separation (${abs(secondSafeX - 0.30f)}) must be >= minCenterDistance ($minDist2x)",
      abs(secondSafeX - 0.30f) + 0.0005f >= minDist2x,
    )

    // GroundPhysicsEngine.stepToken moves any rogue BACK/FAR_BACK number onto TREE_LEVEL/FOREGROUND in Gentle Mode
    val rogueBackNumber = com.example.model.DroppedToken(
      uid = 5001L,
      isNumber = true,
      numberValue = 3,
      normX = 0.25f,
      normY = DepthLane.FAR_BACK.groundY - 0.01f,
      vx = 0f,
      vy = 0.02f,
      depthLane = DepthLane.FAR_BACK,
      isSettled = false,
    )
    val steppedRogue = com.example.model.GroundPhysicsEngine.stepToken(
      token = rogueBackNumber,
      dt = 0.03f,
      stage = TreeStage.SAPLING,
      laneCounts = mutableMapOf(),
      existingSettledInLane = emptyList(),
      obstacles = emptyList(),
      isGentleMode = true,
    )
    assertTrue(
      "Gentle GroundPhysicsEngine must clamp number lane to TREE_LEVEL/FOREGROUND (got ${steppedRogue.token.depthLane})",
      steppedRogue.token.depthLane in allowedLanes,
    )

    // Same-layer interactions separate overlapping 2.0x numbers in GENTLE mode cleanly
    val overlappingPair = listOf(
      com.example.model.DroppedToken(
        uid = 6001L,
        isNumber = true,
        numberValue = 1,
        normX = 0.42f,
        normY = DepthLane.FOREGROUND.groundY,
        depthLane = DepthLane.FOREGROUND,
        isSettled = true,
      ),
      com.example.model.DroppedToken(
        uid = 6002L,
        isNumber = true,
        numberValue = 2,
        normX = 0.43f,
        normY = DepthLane.FOREGROUND.groundY,
        depthLane = DepthLane.FOREGROUND,
        isSettled = true,
      ),
    )
    val separated = com.example.model.GroundPhysicsEngine.resolveSameLayerObjectInteractions(
      tokens = overlappingPair,
      seeds = emptyList(),
      bags = emptyList(),
      stage = TreeStage.SAPLING,
      isGentleMode = true,
    )
    val sepTokens = separated.tokens
    assertTrue("All GENTLE number tokens remain on 2 nearest lanes", sepTokens.all { it.depthLane in allowedLanes })
    if (sepTokens[0].depthLane == sepTokens[1].depthLane) {
      val wLane = MeadowLanePlacer.tokenVisualWidthNorm(sepTokens[0].depthLane, tokenScale = MeadowLanePlacer.GENTLE_NUMBER_SCALE)
      val reqDist = MeadowLanePlacer.minCenterDistanceForMaxOverlap(wLane, wLane)
      assertTrue(
        "Same-lane 2.0x tokens must separate by >= $reqDist (actual ${abs(sepTokens[0].normX - sepTokens[1].normX)})",
        abs(sepTokens[0].normX - sepTokens[1].normX) + 0.002f >= reqDist,
      )
    }

    // SquirrelEngine.scrambleMeadowNumbers in Gentle Mode keeps all numbers on TREE_LEVEL/FOREGROUND
    val scrambleInput = (1..5).map { idx ->
      com.example.model.DroppedToken(
        uid = 7000L + idx,
        isNumber = true,
        numberValue = idx,
        normX = 0.20f + idx * 0.12f,
        normY = DepthLane.FOREGROUND.groundY,
        depthLane = DepthLane.FOREGROUND,
        isSettled = true,
      )
    }
    val (scrambledGentle, didScramble) = com.example.model.SquirrelEngine.scrambleMeadowNumbers(
      tokens = scrambleInput,
      stage = TreeStage.WOODY_MATURE,
      isGentleMode = true,
      random = Random(88),
    )
    assertTrue(didScramble)
    assertTrue(
      "Scrambled GENTLE numbers must stay strictly on TREE_LEVEL/FOREGROUND",
      scrambledGentle.filter { it.isNumber }.all { it.depthLane in allowedLanes },
    )
  }

  @Test
  fun gentleModeTokenScaleConfigDoublesDisplayAndHitboxOnlyForGentleNumbers() {
    assertEquals(
      1.35f,
      com.example.model.EntityWorldScaleConfig.numberTokenScaleMultiplier(ParentDifficultyMode.GENTLE, isNumber = true),
      0.001f,
    )
    assertEquals(
      1.0f,
      com.example.model.EntityWorldScaleConfig.numberTokenScaleMultiplier(ParentDifficultyMode.GENTLE, isNumber = false),
      0.001f,
    )
    assertEquals(
      1.0f,
      com.example.model.EntityWorldScaleConfig.numberTokenScaleMultiplier(ParentDifficultyMode.DEFAULT, isNumber = true),
      0.001f,
    )
    assertEquals(
      1.0f,
      com.example.model.EntityWorldScaleConfig.numberTokenScaleMultiplier(ParentDifficultyMode.SUPER, isNumber = true),
      0.001f,
    )

    val gentleWidthDp = com.example.model.EntityWorldScaleConfig.tokenBoxWidthDp(
      isExpression = false,
      parentMode = ParentDifficultyMode.GENTLE,
      isNumber = true,
    )
    val gentleHeightDp = com.example.model.EntityWorldScaleConfig.tokenBoxHeightDp(
      parentMode = ParentDifficultyMode.GENTLE,
      isNumber = true,
    )
    assertEquals(81f, gentleWidthDp, 0.01f)
    assertEquals(81f, gentleHeightDp, 0.01f)
    val (hitW, hitH) = com.example.model.EntityWorldScaleConfig.tokenHitboxSizeDp(gentleWidthDp, gentleHeightDp)
    assertEquals(81f, hitW, 0.01f)
    assertEquals(81f, hitH, 0.01f)

    // Letters and DEFAULT/SUPER numbers keep standard 60dp bounds
    assertEquals(
      60f,
      com.example.model.EntityWorldScaleConfig.tokenBoxWidthDp(false, ParentDifficultyMode.GENTLE, isNumber = false),
      0.01f,
    )
    assertEquals(
      60f,
      com.example.model.EntityWorldScaleConfig.tokenBoxWidthDp(false, ParentDifficultyMode.DEFAULT, isNumber = true),
      0.01f,
    )
  }

  @Test
  fun gentleModeHaloImmediateOnLv1To5AndDelayed2SecOnLv6To16WithImmediateReset() {
    val smallest = com.example.model.DroppedToken(
      uid = 801L,
      isNumber = true,
      numberValue = 1,
      normX = 0.35f,
      normY = DepthLane.FOREGROUND.groundY,
      depthLane = DepthLane.FOREGROUND,
      isSettled = true,
    )
    val larger = com.example.model.DroppedToken(
      uid = 802L,
      isNumber = true,
      numberValue = 3,
      normX = 0.68f,
      normY = DepthLane.FOREGROUND.groundY,
      depthLane = DepthLane.FOREGROUND,
      isSettled = true,
    )
    val tokens = listOf(larger, smallest)

    // Lv 1..5: Halo is ALWAYS shown immediately (dt = 0.016f, even while still falling/unsettled),
    // while Callout waits full 2.0s idle!
    for (lv in 1..5) {
      val unsettledTokens = listOf(larger, smallest.copy(isSettled = false))
      val instant = com.example.model.GentleHintEngine.step(
        tracker = com.example.model.GentleHintTracker(),
        mode = ParentDifficultyMode.GENTLE,
        isActiveMeadow = true,
        isTreeDead = false,
        isDuelActive = false,
        tokens = unsettledTokens,
        dt = 0.016f,
        treeLevel = lv,
      )
      assertEquals("Lv $lv halo must illuminate smallest immediately", 801L, instant.showHaloForTokenUid)
      assertEquals("Lv $lv callout must wait 2.0s", null, instant.showHintForTokenUid)

      var settledTracker = com.example.model.GentleHintEngine.step(
        tracker = com.example.model.GentleHintTracker(),
        mode = ParentDifficultyMode.GENTLE,
        isActiveMeadow = true,
        isTreeDead = false,
        isDuelActive = false,
        tokens = tokens,
        dt = 1.9f,
        treeLevel = lv,
      )
      assertEquals(801L, settledTracker.showHaloForTokenUid)
      assertEquals(null, settledTracker.showHintForTokenUid)

      settledTracker = com.example.model.GentleHintEngine.step(
        tracker = settledTracker,
        mode = ParentDifficultyMode.GENTLE,
        isActiveMeadow = true,
        isTreeDead = false,
        isDuelActive = false,
        tokens = tokens,
        dt = 0.15f,
        treeLevel = lv,
      )
      assertEquals(801L, settledTracker.showHaloForTokenUid)
      assertEquals(801L, settledTracker.showHintForTokenUid)

      // Interaction immediately clears callout while keeping Lv 1..5 Halo
      val afterTap = com.example.model.GentleHintEngine.resetKeepingLevelHalo(
        mode = ParentDifficultyMode.GENTLE,
        treeLevel = lv,
        isActiveMeadow = true,
        isTreeDead = false,
        isDuelActive = false,
        isOverlayPaused = false,
        tokens = tokens,
      )
      assertEquals(null, afterTap.showHintForTokenUid)
      assertEquals(801L, afterTap.showHaloForTokenUid)
    }

    // Lv 6..16: Halo stays OFF before 2.0s and turns ON together with Callout at >= 2.0s
    for (lv in listOf(6, 10, 16)) {
      val early = com.example.model.GentleHintEngine.step(
        tracker = com.example.model.GentleHintTracker(),
        mode = ParentDifficultyMode.GENTLE,
        isActiveMeadow = true,
        isTreeDead = false,
        isDuelActive = false,
        tokens = tokens,
        dt = 1.5f,
        treeLevel = lv,
      )
      assertEquals("Lv $lv halo must wait 2.0s", null, early.showHaloForTokenUid)
      assertEquals("Lv $lv callout must wait 2.0s", null, early.showHintForTokenUid)

      val ready = com.example.model.GentleHintEngine.step(
        tracker = early,
        mode = ParentDifficultyMode.GENTLE,
        isActiveMeadow = true,
        isTreeDead = false,
        isDuelActive = false,
        tokens = tokens,
        dt = 0.55f,
        treeLevel = lv,
      )
      assertEquals(801L, ready.showHaloForTokenUid)
      assertEquals(801L, ready.showHintForTokenUid)

      // Opening any overlay immediately clears both Callout and Halo
      val overlayPaused = com.example.model.GentleHintEngine.step(
        tracker = ready,
        mode = ParentDifficultyMode.GENTLE,
        isActiveMeadow = true,
        isTreeDead = false,
        isDuelActive = false,
        tokens = tokens,
        dt = 0.5f,
        treeLevel = lv,
        isOverlayPaused = true,
      )
      assertEquals(null, overlayPaused.showHaloForTokenUid)
      assertEquals(null, overlayPaused.showHintForTokenUid)

      // Starting parabolic auto-feed clears idle hints immediately
      val autoFeeding = com.example.model.GentleHintEngine.step(
        tracker = ready,
        mode = ParentDifficultyMode.GENTLE,
        isActiveMeadow = true,
        isTreeDead = false,
        isDuelActive = false,
        tokens = listOf(larger, smallest.copy(isAutoFeedingToTree = true)),
        dt = 0.5f,
        treeLevel = lv,
      )
      assertEquals(null, autoFeeding.showHintForTokenUid)
    }
  }

  @Test
  fun gentleModeParabolicAutoFeedTrajectorySwellsAndExcludesMidFlightCollisions() {
    assertEquals(0.42f, com.example.model.GentleTokenFlight.PARABOLA_DURATION_SEC, 0.001f)
    val startPose = com.example.model.GentleTokenFlight.evaluateParabola(
      startX = 0.22f,
      startY = 0.80f,
      targetX = 0.50f,
      targetY = 0.48f,
      progress = 0f,
    )
    val midPose = com.example.model.GentleTokenFlight.evaluateParabola(
      startX = 0.22f,
      startY = 0.80f,
      targetX = 0.50f,
      targetY = 0.48f,
      progress = 0.45f,
    )
    val endPose = com.example.model.GentleTokenFlight.evaluateParabola(
      startX = 0.22f,
      startY = 0.80f,
      targetX = 0.50f,
      targetY = 0.48f,
      progress = 1f,
    )

    assertEquals(0.22f, startPose.normX, 0.001f)
    assertEquals(0.80f, startPose.normY, 0.001f)
    assertEquals(0.50f, endPose.normX, 0.001f)
    assertEquals(0.48f, endPose.normY, 0.001f)

    // Parabolic arch lifts Y visibly higher (smaller Y) than straight line midpoint, swells mid-flight, shrinks cleanly into mouth
    val linearMidY = 0.80f + (0.48f - 0.80f) * 0.45f
    assertTrue("Parabolic midY (${midPose.normY}) should arc upward above linear ($linearMidY)", midPose.normY < linearMidY - 0.08f)
    assertTrue("Token should swell slightly mid-flight (${midPose.scale})", midPose.scale > 1.05f)
    assertTrue("Token should shrink smoothly into tree mouth (${endPose.scale})", endPose.scale < 0.35f)

    // Reject jump into tree stays 100% visible, arcs upward, and squashes gently on impact before bouncing back out
    val rejectMid = com.example.model.GentleTokenFlight.evaluateRejectJump(
      startX = 0.22f,
      startY = 0.80f,
      targetX = 0.50f,
      targetY = 0.48f,
      progress = 0.45f,
    )
    val rejectImpact = com.example.model.GentleTokenFlight.evaluateRejectJump(
      startX = 0.22f,
      startY = 0.80f,
      targetX = 0.50f,
      targetY = 0.48f,
      progress = 1.0f,
    )
    assertEquals(1.0f, rejectMid.alpha, 0.001f)
    assertEquals(1.0f, rejectImpact.alpha, 0.001f)
    assertTrue("Reject jump should arc upward above linear midpoint", rejectMid.normY < linearMidY - 0.07f)
    assertTrue("Reject jump should gently squash on impact (${rejectImpact.scale})", rejectImpact.scale in 0.80f..0.92f)

    // Flying tokens are shielded from physics/frogs/magnet interference
    val flyingSmallest = com.example.model.DroppedToken(
      uid = 901L,
      isNumber = true,
      numberValue = 1,
      normX = midPose.normX,
      normY = midPose.normY,
      depthLane = DepthLane.FOREGROUND,
      isAutoFeedingToTree = true,
    )
    val nextGround = com.example.model.DroppedToken(
      uid = 902L,
      isNumber = true,
      numberValue = 2,
      normX = 0.65f,
      normY = DepthLane.FOREGROUND.groundY,
      depthLane = DepthLane.FOREGROUND,
      isSettled = true,
    )
    val stepRes = com.example.model.GroundPhysicsEngine.stepToken(
      token = flyingSmallest,
      dt = 0.016f,
      stage = TreeStage.SAPLING,
      laneCounts = mutableMapOf(),
      existingSettledInLane = emptyList(),
      obstacles = emptyList(),
      isGentleMode = true,
    )
    assertEquals(midPose.normX, stepRes.token.normX, 0.0001f)
    assertEquals(midPose.normY, stepRes.token.normY, 0.0001f)

    val correctUids = com.example.model.SmartAnswerMagnet.correctMeadowNumberUids(
      tokens = listOf(flyingSmallest, nextGround),
      feedRule = com.example.model.FeedRuleMode.ASCENDING,
    )
    assertEquals(setOf(902L), correctUids)
  }

  @Test
  fun gentleModeEcosystemCapsAnimalsAtTwoForcesSequentialGapSlowsSpeedAndHalvesPestAttackRate() {
    var uid = 1000L
    val nextUid = { uid += 1L; uid }

    // 1. Sequential spawn gap (7..11s) and max 2 non-fleeing creatures in GENTLE mode
    val snail = com.example.model.EcosystemCreature(
      uid = 1L,
      kind = com.example.model.EcosystemCreatureKind.SNAIL,
      depthLane = DepthLane.FOREGROUND,
      normX = 0.08f,
      normY = DepthLane.FOREGROUND.groundY,
      facingRight = true,
      behavior = com.example.model.CreatureBehaviorState.ROAMING,
    )
    val zeroCooldowns = com.example.model.EcosystemState(
      creatures = listOf(snail),
      groundSpawnCooldownSec = 0f,
      eggSpawnCooldownSec = 10f,
      sparrowCooldownSec = 10f,
      woodpeckerCooldownSec = 0f,
      eagleCooldownSec = 0f,
      trunkBeastCooldownSec = 0f,
      snakeCooldownSec = 0f,
      bearCooldownSec = 0f,
      giraffeCooldownSec = 0f,
      elephantCooldownSec = 0f,
      sequentialSpawnGapSec = 0f,
    )
    val firstSpawnRes = com.example.model.EcosystemEngine.step(
      current = zeroCooldowns,
      treeLevel = 12,
      treeStage = TreeStage.ANCIENT,
      activeBugs = emptyList(),
      dt = 0.05f,
      isDuelActive = false,
      nextUid = nextUid,
      isGentleMode = true,
      random = Random(42),
    )
    val activeAfterFirst = firstSpawnRes.state.creatures.count { it.behavior != com.example.model.CreatureBehaviorState.FLEEING }
    assertTrue("Sequential gap must allow at most 1 new creature in a step (total <= 2, got $activeAfterFirst)", activeAfterFirst <= 2)
    assertTrue("Sequential spawn rest gap should be >= 7.0s (got ${firstSpawnRes.state.sequentialSpawnGapSec})", firstSpawnRes.state.sequentialSpawnGapSec in 6.9f..11.1f)

    // With 2 active creatures, even if sequentialSpawnGapSec is manually zeroed, GENTLE cap prevents spawning a 3rd
    val twoCreatures = firstSpawnRes.state.copy(
      creatures = listOf(
        snail,
        snail.copy(uid = 2L, kind = com.example.model.EcosystemCreatureKind.WILD_BOAR, normX = 0.85f, facingRight = false),
      ),
      groundSpawnCooldownSec = 0f,
      woodpeckerCooldownSec = 0f,
      trunkBeastCooldownSec = 0f,
      sequentialSpawnGapSec = 0f,
    )
    val cappedRes = com.example.model.EcosystemEngine.step(
      current = twoCreatures,
      treeLevel = 12,
      treeStage = TreeStage.ANCIENT,
      activeBugs = emptyList(),
      dt = 0.05f,
      isDuelActive = false,
      nextUid = nextUid,
      isGentleMode = true,
      random = Random(99),
    )
    assertEquals(2, cappedRes.state.creatures.count { it.behavior != com.example.model.CreatureBehaviorState.FLEEING })

    // 2. Ecosystem movement speed is ~68% in GENTLE mode vs DEFAULT
    val walkState = com.example.model.EcosystemState(
      creatures = listOf(snail.copy(normX = 0.02f, isLeftSideOfTree = true)),
      groundSpawnCooldownSec = 20f,
    )
    val defaultMove = com.example.model.EcosystemEngine.step(
      current = walkState,
      treeLevel = 1,
      treeStage = TreeStage.SEEDLING,
      activeBugs = emptyList(),
      dt = 0.25f,
      isDuelActive = false,
      nextUid = nextUid,
      isGentleMode = false,
    ).state.creatures.first().normX - 0.02f
    val gentleMove = com.example.model.EcosystemEngine.step(
      current = walkState,
      treeLevel = 1,
      treeStage = TreeStage.SEEDLING,
      activeBugs = emptyList(),
      dt = 0.25f,
      isDuelActive = false,
      nextUid = nextUid,
      isGentleMode = true,
    ).state.creatures.first().normX - 0.02f
    assertTrue("Default move should be positive", defaultMove > 0f)
    assertEquals(0.68f, gentleMove / defaultMove, 0.03f)

    // 3. Doubled attack interval (timer decays at 0.5x) & mild 0.45f pest damage
    val attackingBoar = com.example.model.EcosystemCreature(
      uid = 3L,
      kind = com.example.model.EcosystemCreatureKind.WILD_BOAR,
      depthLane = DepthLane.TREE_LEVEL,
      normX = 0.44f,
      normY = DepthLane.TREE_LEVEL.groundY,
      behavior = com.example.model.CreatureBehaviorState.ATTACKING_TREE,
      actionTimerSec = 0.60f,
    )
    val boarRes = com.example.model.EcosystemEngine.step(
      current = com.example.model.EcosystemState(creatures = listOf(attackingBoar), hiddenHealth = 100f),
      treeLevel = 10,
      treeStage = TreeStage.WOODY_MATURE,
      activeBugs = emptyList(),
      dt = 0.80f,
      isDuelActive = false,
      damageMultiplier = ParentDifficultyMode.GENTLE.tuning.pestDamageMultiplier,
      nextUid = nextUid,
      isGentleMode = true,
    )
    // With 0.5x timer rate: 0.60 - 0.80 * 0.5 = 0.20s remaining -> NO hit yet!
    assertEquals(100f, boarRes.state.hiddenHealth, 0.001f)
    val boarAfterHit = com.example.model.EcosystemEngine.step(
      current = boarRes.state,
      treeLevel = 10,
      treeStage = TreeStage.WOODY_MATURE,
      activeBugs = emptyList(),
      dt = 0.60f,
      isDuelActive = false,
      damageMultiplier = ParentDifficultyMode.GENTLE.tuning.pestDamageMultiplier,
      nextUid = nextUid,
      isGentleMode = true,
    )
    val expectedHealth = 100f - com.example.model.EcosystemCreatureKind.WILD_BOAR.attackDamage * 0.45f
    assertEquals(expectedHealth, boarAfterHit.state.hiddenHealth, 0.05f)
  }

  @Test
  fun gentleModePlayfulLv9To16NumberDistractionNudgesWithoutDeletingOrLeavingTwoLanes() {
    var uid = 2000L
    val nextUid = { uid += 1L; uid }
    val tokens = listOf(
      com.example.model.DroppedToken(
        uid = 101L,
        isNumber = true,
        numberValue = 3,
        normX = 0.30f,
        normY = DepthLane.FOREGROUND.groundY,
        depthLane = DepthLane.FOREGROUND,
        isSettled = true,
      ),
      com.example.model.DroppedToken(
        uid = 102L,
        isNumber = true,
        numberValue = 7,
        normX = 0.72f,
        normY = DepthLane.TREE_LEVEL.groundY,
        depthLane = DepthLane.TREE_LEVEL,
        isSettled = true,
      ),
    )

    // Disabled below Lv 9
    val lv8Res = com.example.model.EcosystemEngine.stepGentlePlayfulNumberDistraction(
      ecosystem = com.example.model.EcosystemState(gentlePlayfulNudgeCooldownSec = 0f),
      tokens = tokens,
      treeLevel = 8,
      treeStage = TreeStage.WOODY_MATURE,
      cameraZoom = 1.22f,
      isGentleMode = true,
      isDuelActive = false,
      dt = 0.5f,
      nextUid = nextUid,
    )
    assertEquals(null, lv8Res.nudgedTokenUid)

    // Triggered at Lv 9+ in GENTLE mode: keeps all tokens, keeps strictly inside FOREGROUND/TREE_LEVEL, spawns 1 harmless passer
    val lv10Res = com.example.model.EcosystemEngine.stepGentlePlayfulNumberDistraction(
      ecosystem = com.example.model.EcosystemState(gentlePlayfulNudgeCooldownSec = 0.1f),
      tokens = tokens,
      treeLevel = 10,
      treeStage = TreeStage.WOODY_MATURE,
      cameraZoom = 1.08f,
      isGentleMode = true,
      isDuelActive = false,
      dt = 0.2f,
      nextUid = nextUid,
      random = Random(7),
    )
    assertTrue("Expected a waiting number to be nudged at Lv 10", lv10Res.nudgedTokenUid != null)
    assertEquals("Playful distraction must NEVER delete number tokens", tokens.size, lv10Res.tokens.size)
    lv10Res.tokens.forEach { t ->
      assertTrue("Token must stay in 2 near lanes", t.depthLane == DepthLane.TREE_LEVEL || t.depthLane == DepthLane.FOREGROUND)
    }
    val passer = lv10Res.ecosystem.creatures.single()
    assertTrue(passer.isPlayfulMeadowPasser)
    assertFalse("Playful passer must never damage the tree", passer.isActivelyDamagingTree)
  }

  @Test
  fun gentleModeSlowsFrogsAndEaglesAndEnforces100PercentSquirrelInspection() {
    // 1. Frog aiming & 65% tongue speed
    assertTrue(com.example.model.FrogMotionEngine.preAimPauseDurationSec(true) in 2.0f..2.4f)
    assertEquals(1.0f, com.example.model.FrogMotionEngine.preAimPauseDurationSec(false), 0.001f)
    assertTrue(com.example.model.FrogMotionEngine.warningDelayDurationSec(0.85f, true) in 2.0f..2.4f)
    assertEquals(0.85f, com.example.model.FrogMotionEngine.warningDelayDurationSec(0.85f, false), 0.001f)
    assertEquals(3.2f * 0.65f, com.example.model.FrogMotionEngine.tongueProgressDecayRate(true), 0.001f)

    // 2. Eagle minigame swoop speed slowed to 60%
    val defaultSwoop = com.example.model.EagleHunterEngine.minigameSwoopDurationForMode(ParentDifficultyMode.DEFAULT)
    val gentleSwoop = com.example.model.EagleHunterEngine.minigameSwoopDurationForMode(ParentDifficultyMode.GENTLE)
    assertEquals(defaultSwoop / 0.60f, gentleSwoop, 0.01f)

    // 3. Smart & brisk Angry Squirrel AI: probes 1-2 nearest decoys then locks & steals smallest quickly (< 4.0s)
    //    AND range-capped duel replenishment strictly keeps all numbers in 1..10 without duplicates!
    var uid = 3000L
    val nextUid = { uid += 1L; uid }
    val spreadTokens = listOf(
      com.example.model.DroppedToken(uid = 10L, isNumber = true, numberValue = 2, normX = 0.84f, normY = DepthLane.TREE_LEVEL.groundY, depthLane = DepthLane.TREE_LEVEL, isSettled = true),
      com.example.model.DroppedToken(uid = 20L, isNumber = true, numberValue = 5, normX = 0.24f, normY = DepthLane.FOREGROUND.groundY, depthLane = DepthLane.FOREGROUND, isSettled = true),
      com.example.model.DroppedToken(uid = 30L, isNumber = true, numberValue = 7, normX = 0.44f, normY = DepthLane.FOREGROUND.groundY, depthLane = DepthLane.FOREGROUND, isSettled = true),
      com.example.model.DroppedToken(uid = 40L, isNumber = true, numberValue = 9, normX = 0.64f, normY = DepthLane.TREE_LEVEL.groundY, depthLane = DepthLane.TREE_LEVEL, isSettled = true),
      com.example.model.DroppedToken(uid = 50L, isNumber = true, numberValue = 10, normX = 0.72f, normY = DepthLane.FOREGROUND.groundY, depthLane = DepthLane.FOREGROUND, isSettled = true),
    )

    var sq: com.example.model.ActiveSquirrel? = com.example.model.ActiveSquirrel(
      uid = 99L,
      normX = 0.14f,
      normY = DepthLane.FOREGROUND.groundY,
      depthLane = DepthLane.FOREGROUND,
      hopStartLane = DepthLane.FOREGROUND,
      behavior = com.example.model.SquirrelBehavior.ANGRY_HUNTING,
      isAngry = true,
      isHopping = false,
      hopCooldownSec = 0f,
      probePauseSec = 0f,
    )
    var duel = com.example.model.SquirrelDuelState(
      isActive = true,
      scrambleCooldownSec = com.example.model.SquirrelEngine.DUEL_SCRAMBLE_INTERVAL_SEC,
    )
    var tokens = spreadTokens
    var elapsedSec = 0f
    var stolenVal: Int? = null
    val probed = mutableListOf<Int>()
    val dt = 0.04f
    while (elapsedSec < 12.0f && stolenVal == null) {
      val step = com.example.model.SquirrelEngine.stepWildSquirrel(
        current = sq,
        duel = duel,
        tokens = tokens,
        treeLevel = 7,
        treeStage = TreeStage.SAPLING,
        cameraZoom = 1.3f,
        isTreeDead = false,
        isRebirthingTree = false,
        isFrogDuelActive = false,
        spawnCooldownSec = 10f,
        dt = dt,
        nextUid = nextUid,
        duelMinMeadowNumbers = 5,
        angrySearchSpeedMultiplier = ParentDifficultyMode.GENTLE.tuning.squirrelDuelSearchSpeedMultiplier,
        isGentleMode = true,
        random = Random(77),
      )
      sq = step.squirrel
      duel = step.duel
      tokens = step.tokens
      step.probedWrongNumberValue?.let { probed += it }
      if (step.stoleNumberValue != null) stolenVal = step.stoleNumberValue
      elapsedSec += dt
    }
    assertEquals("Angry squirrel in Gentle Mode must probe 3 nearby decoys before locking onto smallest", 3, probed.size)
    assertEquals("Angry squirrel must steal the true smallest number (2)", 2, stolenVal)
    assertTrue("Gentle Mode angry squirrel should give children a fair reaction window (>= 4.5s, took ${elapsedSec}s)", elapsedSec >= 4.5f)
    assertTrue("Gentle Mode angry squirrel must still reliably catch smallest within 12.0s (took ${elapsedSec}s)", elapsedSec < 12.0f)

    // 4. Range-capped replenishment strictly stays inside 1..10 across 25 consecutive rounds even when {7,8,9,10} are present
    var deck = listOf(6, 7, 8, 9, 10).mapIndexed { i, v ->
      com.example.model.DroppedToken(
        uid = 500L + i,
        isNumber = true,
        numberValue = v,
        normX = 0.20f + i * 0.14f,
        normY = DepthLane.FOREGROUND.groundY,
        depthLane = DepthLane.FOREGROUND,
        isSettled = true,
      )
    }
    val rng = Random(1234)
    repeat(25) { round ->
      val smallest = deck.minBy { it.numberValue }
      deck = deck.filterNot { it.uid == smallest.uid }
      val nextVal = com.example.model.SquirrelEngine.nextDuelReplenishmentNumber(
        tokens = deck,
        allowedRange = 1..10,
        recentlyRemovedValue = smallest.numberValue,
        random = rng,
      )
      assertTrue("Replenished value ($nextVal) must be non-null and strictly in 1..10 at round $round", nextVal != null && nextVal in 1..10)
      assertTrue("Replenished value ($nextVal) must not duplicate existing meadow numbers", deck.none { it.numberValue == nextVal })
      deck = deck + smallest.copy(uid = 900L + round, numberValue = nextVal!!)
    }
  }

  @Test
  fun gentleModeTamingPanelTracksNextRequiredLetterPromptsAndDeduplicatesRapidTts() {
    val frog = com.example.model.TamingCatalog.byId("tame_frog")!! // ẾCH: ["Ê", "C", "H"]
    val initialSlots = listOf<String?>(null, null, null)

    // 1. Leftmost empty slot & nextRequiredLetter tracking
    assertEquals(0, com.example.model.TamingCatalog.nextEmptySlotIndex(frog, initialSlots))
    assertEquals("Ê", com.example.model.TamingCatalog.nextRequiredLetter(frog, initialSlots))

    val afterFirst = listOf("Ê", null, null)
    assertEquals(1, com.example.model.TamingCatalog.nextEmptySlotIndex(frog, afterFirst))
    assertEquals("C", com.example.model.TamingCatalog.nextRequiredLetter(frog, afterFirst))

    // Out-of-order fill (slot 2 filled while slot 1 still empty) still points to leftmost unfilled slot 1 ("C")
    val outOfOrder = listOf("Ê", null, "H")
    assertEquals(1, com.example.model.TamingCatalog.nextEmptySlotIndex(frog, outOfOrder))
    assertEquals("C", com.example.model.TamingCatalog.nextRequiredLetter(frog, outOfOrder))

    val completed = listOf("Ê", "C", "H")
    assertEquals(-1, com.example.model.TamingCatalog.nextEmptySlotIndex(frog, completed))
    assertEquals(null, com.example.model.TamingCatalog.nextRequiredLetter(frog, completed))

    // 2. Prompt uses KnowledgeCatalog spoken Vietnamese names without duplicating "chữ"
    assertEquals("Bé tìm chữ Ê đội mũ nhé!", com.example.model.TamingCatalog.formatFindLetterPromptVi("Ê"))
    assertEquals("Bé tìm chữ Cờ nhé!", com.example.model.TamingCatalog.formatFindLetterPromptVi("C"))
    assertEquals("Bé tìm chữ A nhé!", com.example.model.TamingCatalog.formatFindLetterPromptVi("A"))

    // 3. Anti-duplicate TTS guard on rapid sequential taps, panel close, mode switch, and rapid speaker mashing
    val guard = com.example.model.TamingTtsHintGuard()
    assertEquals(450L, guard.nextLetterDelayMs)

    val gen1 = guard.invalidatePending()
    assertTrue(
      guard.shouldDeliverDelayedPrompt(
        scheduledGen = gen1,
        scheduledLetter = "C",
        currentNextLetter = "C",
        isBoardActive = true,
        isGentleMode = true,
      ),
    )
    // Only enabled in GENTLE mode
    assertFalse(
      guard.shouldDeliverDelayedPrompt(
        scheduledGen = gen1,
        scheduledLetter = "C",
        currentNextLetter = "C",
        isBoardActive = true,
        isGentleMode = false,
      ),
    )
    // Rapid next tap advances generation -> stale gen1 prompt MUST NOT fire
    val gen2 = guard.invalidatePending()
    assertFalse(
      guard.shouldDeliverDelayedPrompt(
        scheduledGen = gen1,
        scheduledLetter = "C",
        currentNextLetter = "H",
        isBoardActive = true,
        isGentleMode = true,
      ),
    )
    assertTrue(
      guard.shouldDeliverDelayedPrompt(
        scheduledGen = gen2,
        scheduledLetter = "H",
        currentNextLetter = "H",
        isBoardActive = true,
        isGentleMode = true,
      ),
    )
    // Closing board or completing word suppresses prompt
    assertFalse(
      guard.shouldDeliverDelayedPrompt(
        scheduledGen = gen2,
        scheduledLetter = "H",
        currentNextLetter = null,
        isBoardActive = true,
        isGentleMode = true,
      ),
    )
    assertFalse(
      guard.shouldDeliverDelayedPrompt(
        scheduledGen = gen2,
        scheduledLetter = "H",
        currentNextLetter = "H",
        isBoardActive = false,
        isGentleMode = true,
      ),
    )

    // Manual speaker/slot replay debounce suppresses duplicate rapid taps within 380ms
    assertTrue(guard.tryAcquireManualReplay("C", 1_000L))
    assertFalse(guard.tryAcquireManualReplay("C", 1_120L))
    assertFalse(guard.tryAcquireManualReplay("C", 1_300L))
    assertTrue(guard.tryAcquireManualReplay("C", 1_420L))
    // Advancing to a different target letter immediately allows replay without waiting
    assertTrue(guard.tryAcquireManualReplay("H", 1_450L))
  }

  @Test
  fun boarCanvasControllerWalkRunAndContinuousTuskGrindAttack() {
    // 1. Verify asset paths, grid layouts, orientations, and updated FPS targets
    val walkSpec = com.example.model.BoarSpriteAssetsConfig.specFor(com.example.model.BoarAnimationState.WALKING)
    val fleeSpec = com.example.model.BoarSpriteAssetsConfig.specFor(com.example.model.BoarAnimationState.FLEEING)
    val attackSpec = com.example.model.BoarSpriteAssetsConfig.specFor(com.example.model.BoarAnimationState.ATTACKING)
    assertEquals("boar/walk.png", com.example.model.BoarSpriteAssetsConfig.resolveAndroidAssetPath(walkSpec.assetPath))
    assertEquals("boar/attack.png", com.example.model.BoarSpriteAssetsConfig.resolveAndroidAssetPath(attackSpec.assetPath))

    assertEquals(2, walkSpec.columns)
    assertEquals(5, walkSpec.rows)
    assertEquals(10, walkSpec.totalFrames)
    assertEquals(14, walkSpec.fps)
    assertEquals(32, fleeSpec.fps)
    assertFalse("Walk spritesheet faces left", walkSpec.spritesheetFacesRight)

    assertEquals(2, attackSpec.columns)
    assertEquals(4, attackSpec.rows)
    assertEquals(8, attackSpec.totalFrames)
    assertTrue("Attack FPS (${attackSpec.fps}) must be 16 or 17", attackSpec.fps in 16..17)
    assertTrue("Attack tusk-grinding loops continuously", attackSpec.loop)
    assertFalse("Attack spritesheet faces left", attackSpec.spritesheetFacesRight)

    // 2. Stride-locked movement calibration: distance per 10-frame stride cycle stays matched between 14 FPS walk & 32 FPS flee
    val walkCycleSec = walkSpec.totalFrames.toFloat() / walkSpec.fps.toFloat()
    val fleeCycleSec = fleeSpec.totalFrames.toFloat() / fleeSpec.fps.toFloat()
    val walkDistPerCycle = com.example.model.BoarCanvasController.WALK_APPROACH_SPEED_NORM_X * walkCycleSec
    val fleeDistPerCycle = com.example.model.BoarCanvasController.FLEE_RUN_SPEED_NORM_X * fleeCycleSec
    assertEquals(
      "Walk & flee distance per 10-frame leg cycle must stay closely locked to prevent foot sliding",
      walkDistPerCycle,
      fleeDistPerCycle,
      0.008f,
    )

    // 3. Frame-rate-independent walking loop (60Hz vs 120Hz advance identically across frames 0..9)
    var walk60 = com.example.model.BoarCanvasController.initialStateFor(com.example.model.BoarTargetMode.WALKING)
    var walk120 = com.example.model.BoarCanvasController.initialStateFor(com.example.model.BoarTargetMode.WALKING)
    repeat(60) {
      walk60 = com.example.model.BoarCanvasController.step(walk60, dtMs = 1000f / 60f)
    }
    repeat(120) {
      walk120 = com.example.model.BoarCanvasController.step(walk120, dtMs = 1000f / 120f)
    }
    assertEquals(walk60.currentFrame, walk120.currentFrame)
    assertTrue(walk60.currentFrame in 0..9)

    // Transitioning WALKING -> FLEEING preserves current stride frame without visual pop
    val fled = com.example.model.BoarCanvasController.transitionTo(walk60, com.example.model.BoarTargetMode.FLEEING)
    assertEquals(com.example.model.BoarAnimationState.FLEEING, fled.state)
    assertEquals(walk60.currentFrame, fled.currentFrame)

    // 4. Continuous tusk-grinding attack: loops all 8 frames 0..7 -> 0 without any pause or hesitation
    var atk = com.example.model.BoarCanvasController.transitionTo(walk60, com.example.model.BoarTargetMode.ATTACKING)
    assertEquals(com.example.model.BoarAnimationState.ATTACKING, atk.state)
    assertEquals(0, atk.currentFrame)

    val grindFrameDurMs = attackSpec.frameDurationMs()
    val observedFrames = mutableListOf(atk.currentFrame)
    repeat(8) {
      atk = com.example.model.BoarCanvasController.step(atk, dtMs = grindFrameDurMs + 0.1f)
      assertEquals(com.example.model.BoarAnimationState.ATTACKING, atk.state)
      observedFrames += atk.currentFrame
    }
    assertEquals(listOf(0, 1, 2, 3, 4, 5, 6, 7, 0), observedFrames)

    // Redundant transitionTo(ATTACKING) preserves active loop without resetting
    val midGrind = com.example.model.BoarCanvasController.step(atk, dtMs = grindFrameDurMs * 2f + 0.2f)
    assertEquals(midGrind, com.example.model.BoarCanvasController.transitionTo(midGrind, com.example.model.BoarTargetMode.ATTACKING))

    // STOPPED holds neutral frame 2x2 (index 3)
    val stopped = com.example.model.BoarCanvasController.transitionTo(midGrind, com.example.model.BoarTargetMode.STOPPED)
    assertEquals(com.example.model.BoarAnimationState.STOPPED, stopped.state)
    assertEquals(com.example.model.BoarCanvasController.ATTACK_STOP_FRAME, stopped.currentFrame)

    // 5. Source crop verification against actual updated PNG dimensions (920x1790 & 1036x1800)
    val walkCell = com.example.model.BoarCanvasController.computeFrameSourceRect(
      frameIndex = 9,
      sheetWidthPx = 920,
      sheetHeightPx = 1790,
      columns = 2,
      rows = 5,
      totalFrames = 10,
    )
    assertEquals(460, walkCell.x)
    assertEquals(460, walkCell.width)
    assertEquals(358, walkCell.height)

    val attackCell4x2 = com.example.model.BoarCanvasController.computeFrameSourceRect(
      frameIndex = 7,
      sheetWidthPx = 1036,
      sheetHeightPx = 1800,
      columns = 2,
      rows = 4,
      totalFrames = 8,
    )
    assertEquals(518, attackCell4x2.x)
    assertEquals(1350, attackCell4x2.y)
    assertEquals(518, attackCell4x2.width)
    assertEquals(450, attackCell4x2.height)
  }

  @Test
  fun sparrowJumpSpritesheetFollowsExactSequenceAndHopsOnGroundAndCanopy() {
    // 1. 5x3 (5 rows x 3 cols = 15 frames) grid indices match 1-based Row x Col coordinates
    assertEquals(0, com.example.model.BirdSpriteAssetsConfig.jumpFrameIndex(1, 1))
    assertEquals(3, com.example.model.BirdSpriteAssetsConfig.jumpFrameIndex(2, 1))
    assertEquals(13, com.example.model.BirdSpriteAssetsConfig.jumpFrameIndex(5, 2))
    assertEquals(14, com.example.model.BirdSpriteAssetsConfig.jumpFrameIndex(5, 3))

    val perchSpec = com.example.model.BirdSpriteAssetsConfig.specFor(com.example.model.BirdAnimationState.PERCHED)
    assertEquals("/assets/bird/jump.png", perchSpec.assetPath)
    assertEquals(3, perchSpec.columns)
    assertEquals(5, perchSpec.rows)
    assertEquals(15, perchSpec.totalFrames)
    assertEquals(0, perchSpec.startFrame)
    assertEquals(0, perchSpec.endFrame)

    // 2. Standing idle holds 1x1 (frame 0)
    val frameMs = 1000f / com.example.model.BirdSpriteAssetsConfig.JUMP_FPS.toFloat()
    var jump = com.example.model.BirdJumpPlaybackState()
    repeat(5) {
      jump = com.example.model.BirdJumpStateMachine.step(jump, dtMs = frameMs, keepHopping = false).state
      assertEquals(com.example.model.BirdJumpAnimPhase.IDLE_STANDING, jump.phase)
      assertEquals(0, jump.currentFrame)
    }

    // 3. Continuous hopping starts with ALL frames except 5x3 (0..13), then repeats 2x1..5x2 (3..13)
    val startFrames = mutableListOf<Int>()
    jump = com.example.model.BirdJumpStateMachine.step(jump, dtMs = 0f, keepHopping = true).state
    assertEquals(com.example.model.BirdJumpAnimPhase.HOP_START, jump.phase)
    startFrames += jump.currentFrame
    repeat(13) {
      jump = com.example.model.BirdJumpStateMachine.step(jump, dtMs = frameMs, keepHopping = true).state
      assertEquals(com.example.model.BirdJumpAnimPhase.HOP_START, jump.phase)
      startFrames += jump.currentFrame
    }
    assertEquals((0..13).toList(), startFrames)
    assertFalse("Start hop must exclude frame 5x3 (14)", 14 in startFrames)

    val loopFrames = mutableListOf<Int>()
    repeat(11) {
      jump = com.example.model.BirdJumpStateMachine.step(jump, dtMs = frameMs, keepHopping = true).state
      assertEquals(com.example.model.BirdJumpAnimPhase.HOP_LOOP, jump.phase)
      loopFrames += jump.currentFrame
    }
    assertEquals((3..13).toList(), loopFrames)

    // Repeat a second continuous loop to verify wrap 13 -> 3
    jump = com.example.model.BirdJumpStateMachine.step(jump, dtMs = frameMs, keepHopping = true).state
    assertEquals(com.example.model.BirdJumpAnimPhase.HOP_LOOP, jump.phase)
    assertEquals(3, jump.currentFrame)

    // 4. Stopping hopping finishes current cycle then plays 2x1..5x3 (3..14) and returns to 1x1 (0) idle
    var guard = 0
    while (jump.phase != com.example.model.BirdJumpAnimPhase.HOP_STOP && guard < 20) {
      jump = com.example.model.BirdJumpStateMachine.step(jump, dtMs = frameMs, keepHopping = false).state
      guard++
    }
    assertEquals(com.example.model.BirdJumpAnimPhase.HOP_STOP, jump.phase)
    val stopFrames = mutableListOf(jump.currentFrame)
    repeat(11) {
      jump = com.example.model.BirdJumpStateMachine.step(jump, dtMs = frameMs, keepHopping = false).state
      assertEquals(com.example.model.BirdJumpAnimPhase.HOP_STOP, jump.phase)
      stopFrames += jump.currentFrame
    }
    assertEquals((3..14).toList(), stopFrames)

    // Next frame settles back to 1x1 (0) in IDLE_STANDING
    val settled = com.example.model.BirdJumpStateMachine.step(jump, dtMs = frameMs, keepHopping = false)
    assertTrue(settled.finishedBurstToIdle)
    assertEquals(com.example.model.BirdJumpAnimPhase.IDLE_STANDING, settled.state.phase)
    assertEquals(0, settled.state.currentFrame)

    // 5. Randomized ground hopping (Lv 2) and canopy hopping (Lv 5) move organically and return to 1x1
    val groundStart = com.example.model.RewardSparrowState(
      uid = 901L,
      normX = 0.28f,
      normY = DepthLane.FAR_BACK.groundY,
      targetX = 0.28f,
      targetY = DepthLane.FAR_BACK.groundY,
      facingRight = true,
      phase = com.example.model.SparrowPhase.PERCHED,
      perchRemainingSec = 12f,
      isGroundPerchedBehindTree = true,
      hopPauseRemainingSec = 0.05f,
    )
    var ecoGround = com.example.model.EcosystemState(
      sparrow = groundStart,
      groundSpawnCooldownSec = 999f,
      eggSpawnCooldownSec = 999f,
      woodpeckerCooldownSec = 999f,
      trunkBeastCooldownSec = 999f,
    )
    val rngGround = Random(77)
    var sawGroundHopPhase = false
    var sawGroundAirborne = false
    var sawGroundSettledIdle = false
    repeat(90) {
      ecoGround = com.example.model.EcosystemEngine.step(
        current = ecoGround,
        treeLevel = 2,
        treeStage = TreeGeometryHelper.specForLevel(2).stage,
        activeBugs = emptyList(),
        dt = 0.04f,
        isDuelActive = false,
        random = rngGround,
        nextUid = { 950L },
      ).state
      val sp = ecoGround.sparrow ?: return@repeat
      if (sp.jumpPlayback.phase != com.example.model.BirdJumpAnimPhase.IDLE_STANDING) sawGroundHopPhase = true
      if (sp.hopAltitudeNormY > 0.002f) sawGroundAirborne = true
      if (sawGroundHopPhase && sp.jumpPlayback.phase == com.example.model.BirdJumpAnimPhase.IDLE_STANDING && sp.jumpPlayback.currentFrame == 0) {
        sawGroundSettledIdle = true
      }
    }
    assertTrue("Ground sparrow must enter hopping state", sawGroundHopPhase)
    assertTrue("Ground sparrow must lift cleanly during airborne hop frames", sawGroundAirborne)
    assertTrue("Ground sparrow must settle back to 1x1 idle after hop burst", sawGroundSettledIdle)
    assertTrue("Ground sparrow must displace horizontally while hopping", kotlin.math.abs((ecoGround.sparrow?.normX ?: 0.28f) - 0.28f) > 0.02f)

    val canopyStart = com.example.model.RewardSparrowState(
      uid = 902L,
      normX = 0.56f,
      normY = 0.44f,
      targetX = 0.56f,
      targetY = 0.44f,
      facingRight = false,
      phase = com.example.model.SparrowPhase.PERCHED,
      perchRemainingSec = 12f,
      isGroundPerchedBehindTree = false,
      hopPauseRemainingSec = 0.05f,
    )
    var ecoCanopy = com.example.model.EcosystemState(
      sparrow = canopyStart,
      groundSpawnCooldownSec = 999f,
      eggSpawnCooldownSec = 999f,
      woodpeckerCooldownSec = 999f,
      trunkBeastCooldownSec = 999f,
    )
    val rngCanopy = Random(88)
    var sawCanopyHop = false
    var sawCanopySettled = false
    repeat(90) {
      ecoCanopy = com.example.model.EcosystemEngine.step(
        current = ecoCanopy,
        treeLevel = 5,
        treeStage = TreeGeometryHelper.specForLevel(5).stage,
        activeBugs = emptyList(),
        dt = 0.04f,
        isDuelActive = false,
        random = rngCanopy,
        nextUid = { 960L },
      ).state
      val sp = ecoCanopy.sparrow ?: return@repeat
      if (sp.jumpPlayback.phase != com.example.model.BirdJumpAnimPhase.IDLE_STANDING) sawCanopyHop = true
      if (sawCanopyHop && sp.jumpPlayback.phase == com.example.model.BirdJumpAnimPhase.IDLE_STANDING && sp.jumpPlayback.currentFrame == 0) {
        sawCanopySettled = true
      }
    }
    assertTrue("Canopy sparrow must hop across canopy branches", sawCanopyHop)
    assertTrue("Canopy sparrow must settle back to 1x1 idle after burst", sawCanopySettled)
    assertTrue("Canopy sparrow must move across canopy while hopping", kotlin.math.abs((ecoCanopy.sparrow?.normX ?: 0.56f) - 0.56f) > 0.02f)
  }
}








package com.example

import com.example.model.DroppedSeed
import com.example.model.DroppedToken
import com.example.model.EnvCombinedIconState
import com.example.model.EnvironmentCycleEngine
import com.example.model.FallingLeaf
import com.example.model.NumberBagItem
import com.example.model.SeedKind
import com.example.model.WindEngine
import com.example.model.WindLevel
import com.example.model.WindState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class WindAndEnvTest {

    @Test
    fun resolveCombinedIconStateCoversAllSixWeatherAndTimeCombinations() {
        assertEquals(
            EnvCombinedIconState.SUNNY_MORNING,
            EnvironmentCycleEngine.resolveCombinedIconState(dayNightProgress = 0.10f, weatherProgress = 0.0f),
        )
        assertEquals(
            EnvCombinedIconState.SUNNY_AFTERNOON,
            EnvironmentCycleEngine.resolveCombinedIconState(dayNightProgress = 0.45f, weatherProgress = 0.20f),
        )
        assertEquals(
            EnvCombinedIconState.RAIN_MORNING,
            EnvironmentCycleEngine.resolveCombinedIconState(dayNightProgress = 0.15f, weatherProgress = 0.70f),
        )
        assertEquals(
            EnvCombinedIconState.RAIN_AFTERNOON,
            EnvironmentCycleEngine.resolveCombinedIconState(dayNightProgress = 0.50f, weatherProgress = 0.80f),
        )
        assertEquals(
            EnvCombinedIconState.CLEAR_NIGHT,
            EnvironmentCycleEngine.resolveCombinedIconState(dayNightProgress = 0.85f, weatherProgress = 0.10f),
        )
        assertEquals(
            EnvCombinedIconState.RAIN_NIGHT,
            EnvironmentCycleEngine.resolveCombinedIconState(dayNightProgress = 0.90f, weatherProgress = 0.65f),
        )
    }

    @Test
    fun windEngineFourLevelsBehaveCorrectlyAcrossLightModerateStrongAndGale() {
        // 1. LIGHT wind: never triggers item hits (minLevel = MODERATE), never sheds leaves
        val lightWind = WindState(
            windLevel = WindLevel.LIGHT,
            windStrength = 0.26f,
            windDirection = 1f,
            gustActive = true,
            gustLevel = WindLevel.LIGHT,
            gustProgress = 0.5f,
            gustCenterY = 0.50f,
            gustFrontX = 0.50f,
        )
        assertFalse(WindEngine.isPointHitByGust(lightWind, 0.50f, 0.50f, minLevel = WindLevel.MODERATE))

        // 2. MODERATE wind: gently drifts seeds and leaves WITHOUT blowing them completely off-screen
        val moderateWind = WindState(
            windLevel = WindLevel.MODERATE,
            windStrength = 0.45f,
            windDirection = 1f,
            gustActive = true,
            gustLevel = WindLevel.MODERATE,
            gustProgress = 0.5f,
            gustCenterY = 0.72f,
            gustFrontX = 0.55f,
        )
        assertTrue(WindEngine.isPointHitByGust(moderateWind, 0.55f, 0.72f, minLevel = WindLevel.MODERATE))
        assertFalse(WindEngine.isPointHitByGust(moderateWind, 0.55f, 0.72f, minLevel = WindLevel.STRONG))

        var seed = DroppedSeed(uid = 10L, kind = SeedKind.KNOWLEDGE_TREE, normX = 0.55f, normY = 0.74f)
        repeat(60) { idx ->
            seed = WindEngine.stepGentleDriftingSeed(seed, moderateWind, dt = 0.04f, simTimeSec = idx * 0.04f)
        }
        assertTrue("Moderate wind should gently shift seed rightward", seed.normX > 0.60f)
        assertTrue("Moderate wind must keep seed on-screen (<= 0.88f)", seed.normX <= 0.881f)
        assertFalse(seed.isBlownByWind)

        var modLeaf: FallingLeaf? = FallingLeaf(uid = 11L, normX = 0.88f, normY = 0.25f, vx = 0.2f, vy = 0.04f)
        repeat(30) { idx ->
            modLeaf = modLeaf?.let {
                WindEngine.stepFallingLeafWithWind(it, moderateWind.copy(gustCenterY = 0.30f), dt = 0.03f, simTimeSec = idx * 0.03f, groundY = 0.90f)
            }
        }
        assertNotNull("Moderate wind should drift leaf gently without blowing it off-screen", modLeaf)
        assertTrue(modLeaf!!.normX <= 0.941f)

        // 3. STRONG wind: blows leaves off-screen AND gently slides letters without blowing them off-screen
        val strongWind = WindState(
            windLevel = WindLevel.STRONG,
            windStrength = 0.72f,
            windDirection = 1f,
            gustActive = true,
            gustLevel = WindLevel.STRONG,
            gustProgress = 0.5f,
            gustCenterY = 0.70f,
            gustFrontX = 0.55f,
        )
        assertTrue(WindEngine.isPointHitByGust(strongWind, 0.55f, 0.70f, minLevel = WindLevel.STRONG))
        assertFalse(WindEngine.isPointHitByGust(strongWind, 0.55f, 0.70f, minLevel = WindLevel.GALE))

        var letter = DroppedToken(uid = 20L, isNumber = false, letterChar = "A", normX = 0.55f, normY = 0.72f)
        repeat(50) { idx ->
            letter = WindEngine.stepGentleDriftingToken(letter, strongWind, dt = 0.04f, simTimeSec = idx * 0.04f)
        }
        assertTrue("Strong wind should gently move letters", letter.normX > 0.60f)
        assertTrue("Strong wind must keep letters inside meadow bounds", letter.normX <= 0.901f)
        assertFalse(letter.isBlownByWind)

        var strongLeaf: FallingLeaf? = FallingLeaf(uid = 21L, normX = 0.55f, normY = 0.30f, vx = 0.25f, vy = 0.04f)
        var leafIter = 0
        while (strongLeaf != null && leafIter < 80) {
            strongLeaf = WindEngine.stepFallingLeafWithWind(
                leaf = strongLeaf,
                wind = strongWind.copy(gustCenterY = 0.32f),
                dt = 0.03f,
                simTimeSec = leafIter * 0.03f,
                groundY = 0.85f,
            )
            leafIter++
        }
        assertNull("Strong wind should blow falling leaf off-screen", strongLeaf)

        // 4. GALE (Cuồng phong): sweeps ALL grass items (numbers, letters, seeds, number bags) off-screen
        val galeWind = WindState(
            windLevel = WindLevel.GALE,
            windStrength = 0.95f,
            windDirection = 1f,
            gustActive = true,
            gustLevel = WindLevel.GALE,
            gustProgress = 0.5f,
            gustCenterY = 0.54f,
            gustBandHalfHeight = 0.44f,
            gustFrontX = 0.55f,
        )
        assertTrue(WindEngine.isPointHitByGust(galeWind, 0.55f, 0.76f, minLevel = WindLevel.GALE))

        var sweptNum: DroppedToken? = DroppedToken(uid = 30L, isNumber = true, numberValue = 5, normX = 0.55f, normY = 0.74f, isBlownByWind = true)
        var sweptSeed: DroppedSeed? = DroppedSeed(uid = 31L, kind = SeedKind.KNOWLEDGE_TREE, normX = 0.55f, normY = 0.74f, isBlownByWind = true)
        var sweptBag: NumberBagItem? = NumberBagItem(uid = 32L, normX = 0.55f, normY = 0.74f, isBlownByWind = true)
        repeat(80) { idx ->
            val t = idx * 0.03f
            sweptNum = sweptNum?.let { WindEngine.stepWindSweptToken(it, galeWind, 0.03f, t) }
            sweptSeed = sweptSeed?.let { WindEngine.stepWindSweptSeed(it, galeWind, 0.03f, t) }
            sweptBag = sweptBag?.let { WindEngine.stepWindSweptNumberBag(it, galeWind, 0.03f, t) }
        }
        assertNull("Gale must sweep numbers completely off-screen", sweptNum)
        assertNull("Gale must sweep seeds completely off-screen", sweptSeed)
        assertNull("Gale must sweep number bags completely off-screen", sweptBag)
    }

    @Test
    fun preRainHasFrequentStrongWindAndStormGalesAreCappedAtOneOrTwoPerRainstorm() {
        // 1. Pre-rain window produces frequent STRONG gusts and ZERO GALE gusts
        val preRainRng = Random(123)
        var preWind = WindState(nextGustCooldownSec = 0.01f)
        var strongCount = 0
        var galeInPreRain = 0
        var totalPreGusts = 0
        repeat(2400) { // 120 seconds of pre-rain simulation
            val res = WindEngine.step(
                current = preWind,
                dt = 0.05f,
                weatherProgress = 0.25f,
                treeLevel = 8,
                isTreeDead = false,
                isMinigameActive = false,
                isPreRain = true,
                random = preRainRng,
            )
            preWind = res.wind
            if (res.gustStartedThisStep) {
                totalPreGusts++
                if (preWind.gustLevel == WindLevel.STRONG) strongCount++
                if (preWind.gustLevel == WindLevel.GALE) galeInPreRain++
            }
        }
        assertEquals("Gale must never occur before rainstorm", 0, galeInPreRain)
        assertTrue("Pre-rain should produce frequent gusts ($totalPreGusts)", totalPreGusts >= 8)
        assertTrue("Strong wind should dominate pre-rain ($strongCount / $totalPreGusts)", strongCount * 2 >= totalPreGusts)

        // 2. Heavy rainstorm produces strictly at most 1..2 GALE episodes even across a long storm
        for (seedVal in 1..6) {
            val stormRng = Random(seedVal * 31)
            var stormWind = WindState(nextGustCooldownSec = 0.01f)
            var galeCount = 0
            repeat(3000) { // 150 seconds of heavy rainstorm
                val res = WindEngine.step(
                    current = stormWind,
                    dt = 0.05f,
                    weatherProgress = 0.85f,
                    treeLevel = 10,
                    isTreeDead = false,
                    isMinigameActive = false,
                    isPreRain = false,
                    random = stormRng,
                )
                stormWind = res.wind
                if (res.gustStartedThisStep && stormWind.gustLevel == WindLevel.GALE) {
                    galeCount++
                }
            }
            assertTrue("Gale count per storm must be in 1..2 (was $galeCount for seed $seedVal)", galeCount in 1..2)
        }
    }

    @Test
    fun bigTreeSpiderSwaysWithWindAndLv1SeedlingShedsNoLeaves() {
        val rng = Random(42)
        var wind = WindState(nextGustCooldownSec = 0.02f)

        // Trigger a gust on Lv 10 big tree
        val started = WindEngine.step(
            current = wind,
            dt = 0.05f,
            weatherProgress = 0.80f,
            treeLevel = 10,
            isTreeDead = false,
            isMinigameActive = false,
            random = rng,
        )
        assertTrue(started.gustStartedThisStep)
        wind = started.wind
        repeat(35) {
            wind = WindEngine.step(
                current = wind,
                dt = 0.04f,
                weatherProgress = 0.80f,
                treeLevel = 10,
                isTreeDead = false,
                isMinigameActive = false,
                random = rng,
            ).wind
        }
        assertTrue("Big tree spider should sway in wind", abs(wind.spiderSwayDeg) > 1f)
        assertTrue("Big tree spider sway should align with wind direction", wind.spiderSwayDeg * wind.windDirection > 0f)

        // Small tree (Lv 4) has 0 spider sway
        val smallTreeWind = WindEngine.step(
            current = WindState(),
            dt = 0.05f,
            weatherProgress = 0.80f,
            treeLevel = 4,
            isTreeDead = false,
            isMinigameActive = false,
            random = rng,
        ).wind
        assertEquals(0f, smallTreeWind.spiderSwayDeg, 0.001f)

        // Lv 1 seedling (no canopy yet) sheds 0 leaves even during a strong gust
        var seedlingWind = WindState(
            windLevel = WindLevel.STRONG,
            windStrength = 0.72f,
            windDirection = 1f,
            gustActive = true,
            gustLevel = WindLevel.STRONG,
            gustProgress = 0.45f,
            gustFrontX = 0.45f,
            gustPeakStrength = 0.72f,
        )
        var leavesShedOnSeedling = 0
        repeat(20) {
            val step = WindEngine.step(
                current = seedlingWind,
                dt = 0.04f,
                weatherProgress = 0.25f,
                treeLevel = 1,
                isTreeDead = false,
                isMinigameActive = false,
                random = rng,
            )
            seedlingWind = step.wind
            leavesShedOnSeedling += step.shouldSpawnGustLeaves
        }
        assertEquals("Lv 1 seedling has no canopy and must not shed leaves", 0, leavesShedOnSeedling)
    }
}

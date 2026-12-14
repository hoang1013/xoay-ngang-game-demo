package com.example.model

import kotlin.random.Random

enum class WeatherAutoPhase {
    SUNNY,
    RAIN_INCREASING,
    RAIN_CLEARING,
}

data class EnvironmentCycleState(
    val dayNightIncreasing: Boolean = true,
    val dayNightManualPauseSec: Float = 0f,
    val weatherAutoPhase: WeatherAutoPhase = WeatherAutoPhase.SUNNY,
    val sunnyElapsedSec: Float = 0f,
    val nextRainMinSec: Float = 180f,
    val preferRainAtNight: Boolean = false,
    val dayRainCount: Int = 0,
    val nightRainCount: Int = 0,
    val weatherManualPauseSec: Float = 0f,
    val dayNightExact: Double? = null,
    val weatherExact: Double? = null,
)

data class EnvironmentStepResult(
    val dayNightProgress: Float,
    val weatherProgress: Float,
    val cycleState: EnvironmentCycleState,
    val unlockedNightThisStep: Boolean,
    val unlockedRainThisStep: Boolean,
)

enum class EnvCombinedIconState {
    SUNNY_MORNING,
    SUNNY_AFTERNOON,
    RAIN_MORNING,
    RAIN_AFTERNOON,
    CLEAR_NIGHT,
    RAIN_NIGHT,
}

object EnvironmentCycleEngine {
    const val MORNING_MAX_PROGRESS = 0.30f
    const val AFTERNOON_MAX_PROGRESS = 0.62f
    const val RAIN_ACTIVE_THRESHOLD = 0.35f

    fun resolveCombinedIconState(
        dayNightProgress: Float,
        weatherProgress: Float,
    ): EnvCombinedIconState {
        val isRaining = weatherProgress > RAIN_ACTIVE_THRESHOLD
        return when {
            dayNightProgress < MORNING_MAX_PROGRESS -> {
                if (isRaining) EnvCombinedIconState.RAIN_MORNING else EnvCombinedIconState.SUNNY_MORNING
            }
            dayNightProgress < AFTERNOON_MAX_PROGRESS -> {
                if (isRaining) EnvCombinedIconState.RAIN_AFTERNOON else EnvCombinedIconState.SUNNY_AFTERNOON
            }
            else -> {
                if (isRaining) EnvCombinedIconState.RAIN_NIGHT else EnvCombinedIconState.CLEAR_NIGHT
            }
        }
    }

    const val DAY_TO_NIGHT_DURATION_SEC = 240.0 // 4 minutes: 0f -> 1f
    const val NIGHT_TO_DAY_DURATION_SEC = 240.0 // 4 minutes: 1f -> 0f
    const val RAIN_BUILD_DURATION_SEC = 20.0    // 20 seconds: 0f -> 1f
    const val RAIN_CLEAR_DURATION_SEC = 60.0    // 1 minute: 1f -> 0f
    const val RAIN_WAIT_MIN_SEC = 180f          // 3 minutes fixed sunny interval
    const val RAIN_WAIT_MAX_SEC = 180f          // 3 minutes fixed sunny interval

    fun createInitialState(random: Random = Random): EnvironmentCycleState {
        return EnvironmentCycleState(
            dayNightIncreasing = true,
            weatherAutoPhase = WeatherAutoPhase.SUNNY,
            sunnyElapsedSec = 0f,
            nextRainMinSec = RAIN_WAIT_MIN_SEC,
            preferRainAtNight = random.nextBoolean(),
            dayNightExact = 0.0,
            weatherExact = 0.0,
        )
    }

    fun step(
        dt: Float,
        currentDayNight: Float,
        currentWeather: Float,
        cycle: EnvironmentCycleState,
        random: Random = Random,
    ): EnvironmentStepResult {
        var nextDayNight = cycle.dayNightExact ?: currentDayNight.toDouble()
        var dayNightDirUp = cycle.dayNightIncreasing
        val dnPause = (cycle.dayNightManualPauseSec - dt).coerceAtLeast(0f)

        if (dnPause <= 0f) {
            if (dayNightDirUp) {
                nextDayNight += dt.toDouble() / DAY_TO_NIGHT_DURATION_SEC
                if (nextDayNight >= 1.0 - 1e-9) {
                    nextDayNight = 1.0
                    dayNightDirUp = false
                }
            } else {
                nextDayNight -= dt.toDouble() / NIGHT_TO_DAY_DURATION_SEC
                if (nextDayNight <= 1e-9) {
                    nextDayNight = 0.0
                    dayNightDirUp = true
                }
            }
        }

        var nextWeather = cycle.weatherExact ?: currentWeather.toDouble()
        var phase = cycle.weatherAutoPhase
        var sunnyElapsed = cycle.sunnyElapsedSec
        var nextRainMin = cycle.nextRainMinSec
        var preferNight = cycle.preferRainAtNight
        var dayRains = cycle.dayRainCount
        var nightRains = cycle.nightRainCount
        val wPause = (cycle.weatherManualPauseSec - dt).coerceAtLeast(0f)

        if (wPause <= 0f) {
            when (phase) {
                WeatherAutoPhase.SUNNY -> {
                    nextWeather = 0.0
                    sunnyElapsed += dt
                    val isNightNow = nextDayNight >= 0.5
                    if (sunnyElapsed >= nextRainMin || sunnyElapsed >= RAIN_WAIT_MAX_SEC) {
                        phase = WeatherAutoPhase.RAIN_INCREASING
                        sunnyElapsed = 0f
                        if (isNightNow) nightRains += 1 else dayRains += 1
                    }
                }

                WeatherAutoPhase.RAIN_INCREASING -> {
                    nextWeather += dt.toDouble() / RAIN_BUILD_DURATION_SEC
                    if (nextWeather >= 1.0 - 1e-9) {
                        nextWeather = 1.0
                        phase = WeatherAutoPhase.RAIN_CLEARING
                    }
                }

                WeatherAutoPhase.RAIN_CLEARING -> {
                    nextWeather -= dt.toDouble() / RAIN_CLEAR_DURATION_SEC
                    if (nextWeather <= 1e-9) {
                        nextWeather = 0.0
                        phase = WeatherAutoPhase.SUNNY
                        sunnyElapsed = 0f
                        nextRainMin = RAIN_WAIT_MIN_SEC
                        preferNight = when {
                            dayRains > nightRains -> true
                            nightRains > dayRains -> false
                            else -> random.nextBoolean()
                        }
                    }
                }
            }
        }

        val dayNightFloat = nextDayNight.toFloat().coerceIn(0f, 1f)
        val weatherFloat = nextWeather.toFloat().coerceIn(0f, 1f)
        val unlockedNight = currentDayNight <= 0.7f && dayNightFloat > 0.7f
        val unlockedRain = currentWeather <= 0.55f && weatherFloat > 0.55f

        return EnvironmentStepResult(
            dayNightProgress = dayNightFloat,
            weatherProgress = weatherFloat,
            cycleState = cycle.copy(
                dayNightIncreasing = dayNightDirUp,
                dayNightManualPauseSec = dnPause,
                weatherAutoPhase = phase,
                sunnyElapsedSec = sunnyElapsed,
                nextRainMinSec = nextRainMin,
                preferRainAtNight = preferNight,
                dayRainCount = dayRains,
                nightRainCount = nightRains,
                weatherManualPauseSec = wPause,
                dayNightExact = nextDayNight.coerceIn(0.0, 1.0),
                weatherExact = nextWeather.coerceIn(0.0, 1.0),
            ),
            unlockedNightThisStep = unlockedNight,
            unlockedRainThisStep = unlockedRain,
        )
    }
}

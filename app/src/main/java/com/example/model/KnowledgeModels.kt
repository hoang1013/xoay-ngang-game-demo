package com.example.model

import com.example.model.planting.PlantSeedType
import com.example.model.planting.PlantedMeadowFlora
import com.example.model.planting.SeedPlantingSessionState
import com.example.model.scenes.StreamMeadowEngine
import com.example.model.scenes.StreamMeadowState
import com.example.model.stone.CameraTransition
import com.example.model.stone.GameStateGuard
import com.example.model.stone.SnailTraceEngine
import kotlin.math.PI
import kotlin.math.sin

enum class SpeciesId(
    val code: String,
    val nameVi: String,
    val nameEn: String,
    val groupVi: String,
    val keywords: List<String>,
    val soundPhrase: String,
) {
    KNOWLEDGE_TREE(
        code = "FL-01",
        nameVi = "Cây Tri Thức",
        nameEn = "Knowledge Tree",
        groupVi = "Thực vật",
        keywords = listOf("cây", "cái cây", "cây tri thức", "mầm cây"),
        soundPhrase = "Cây Tri Thức lớn nhanh từng ngày!",
    ),
    MEADOW_GRASS(
        code = "FL-02",
        nameVi = "Thảm cỏ xanh",
        nameEn = "Meadow",
        groupVi = "Thực vật",
        keywords = listOf("cỏ", "bãi cỏ", "rừng cây", "thảm cỏ"),
        soundPhrase = "Thảm cỏ xanh êm ái!",
    ),
    SUPPORT_VINE(
        code = "FL-03",
        nameVi = "Cây Leo Bổ Trợ",
        nameEn = "Support Vine",
        groupVi = "Thực vật",
        keywords = listOf("cây leo", "dây leo", "hoa"),
        soundPhrase = "Dây leo xanh bảo vệ Cây Tri Thức!",
    ),
    KNOWLEDGE_MUSHROOM(
        code = "FL-04",
        nameVi = "Nấm Tri Thức",
        nameEn = "Knowledge Mushroom",
        groupVi = "Thực vật",
        keywords = listOf("cây nấm", "nấm", "nấm đỏ"),
        soundPhrase = "Bụp! Nấm đỏ mọc sau cơn mưa!",
    ),
    BUTTERFLY(
        code = "IN-01",
        nameVi = "Bướm sặc sỡ",
        nameEn = "Butterfly",
        groupVi = "Côn trùng",
        keywords = listOf("con bướm", "bướm", "bươm bướm"),
        soundPhrase = "Bướm xinh bay lượn quanh hoa!",
    ),
    HONEY_BEE(
        code = "IN-02",
        nameVi = "Ong mật",
        nameEn = "Honey Bee",
        groupVi = "Côn trùng",
        keywords = listOf("con ong", "ong", "ong mật", "vo ve"),
        soundPhrase = "Vo ve vo ve! Ong mật hút hoa!",
    ),
    LADYBUG(
        code = "IN-03",
        nameVi = "Bọ rùa",
        nameEn = "Ladybug",
        groupVi = "Côn trùng",
        keywords = listOf("bọ rùa", "con bọ", "bọ cánh cứng"),
        soundPhrase = "Bọ rùa có những chấm đen trên lưng!",
    ),
    FIREFLY(
        code = "IN-04",
        nameVi = "Đom đóm",
        nameEn = "Firefly",
        groupVi = "Côn trùng",
        keywords = listOf("đom đóm", "con đom đóm"),
        soundPhrase = "Đom đóm phát sáng trong đêm tối!",
    ),
    DRAGONFLY(
        code = "IN-05",
        nameVi = "Chuồn chuồn",
        nameEn = "Dragonfly",
        groupVi = "Côn trùng",
        keywords = listOf("chuồn chuồn", "con chuồn chuồn"),
        soundPhrase = "Chuồn chuồn bay thấp thì mưa!",
    ),
    CATERPILLAR(
        code = "IN-06",
        nameVi = "Sâu bướm",
        nameEn = "Caterpillar",
        groupVi = "Côn trùng",
        keywords = listOf("con sâu", "sâu", "sâu róm", "sâu bướm", "con bọ"),
        soundPhrase = "Nhóp nhép! Đẩy sâu khỏi cây nào!",
    ),
    ANTS(
        code = "IN-07",
        nameVi = "Đàn kiến",
        nameEn = "Ants",
        groupVi = "Côn trùng",
        keywords = listOf("con kiến", "kiến", "đàn kiến"),
        soundPhrase = "Kiến nhỏ chăm chỉ khiêng chữ về tổ!",
    ),
    SPARROW(
        code = "BD-01",
        nameVi = "Chim sẻ đồng",
        nameEn = "Sparrow",
        groupVi = "Loài chim",
        keywords = listOf("con chim", "chim sẻ", "chim", "chíp chíp"),
        soundPhrase = "Chíp chíp! Chim sẻ gieo hạt giống!",
    ),
    WOODPECKER(
        code = "BD-02",
        nameVi = "Chim gõ kiến",
        nameEn = "Woodpecker",
        groupVi = "Loài chim",
        keywords = listOf("gõ kiến", "chim gõ kiến", "cốc cốc"),
        soundPhrase = "Cốc cốc cốc! Bác sĩ gõ kiến bắt sâu!",
    ),
    OWL(
        code = "BD-03",
        nameVi = "Cú mèo",
        nameEn = "Owl",
        groupVi = "Loài chim",
        keywords = listOf("con cú", "cú mèo", "chim cú"),
        soundPhrase = "Cú cú! Cú mèo thức đêm canh cây!",
    ),
    PARROT(
        code = "BD-04",
        nameVi = "Chim vẹt",
        nameEn = "Parrot",
        groupVi = "Loài chim",
        keywords = listOf("con vẹt", "chim vẹt", "vẹt"),
        soundPhrase = "Xin chào! Chim vẹt thích tập nói cùng bé!",
    ),
    SMALL_FROG(
        code = "RP-01A",
        nameVi = "Ếch con",
        nameEn = "Small Green Frog",
        groupVi = "Lưỡng cư",
        keywords = listOf("con ếch", "ếch nhỏ", "ếch con", "ếch xanh", "con ết"),
        soundPhrase = "Ộp ộp! Ếch con thi bắt bọ!",
    ),
    LARGE_FROG(
        code = "RP-01B",
        nameVi = "Ếch cụ",
        nameEn = "Large Green Frog",
        groupVi = "Lưỡng cư",
        keywords = listOf("con ếch", "ếch to", "ếch bự", "ếch cụ"),
        soundPhrase = "ỘP ỘP! Ếch cụ nhanh như chớp!",
    ),
    SNAIL(
        code = "RP-02",
        nameVi = "Ốc sên",
        nameEn = "Snail",
        groupVi = "Lưỡng cư",
        keywords = listOf("ốc sên", "con ốc", "ốc"),
        soundPhrase = "Ốc sên vẽ chữ cái lấp lánh sau mưa!",
    ),
    TORTOISE(
        code = "RP-03",
        nameVi = "Rùa cạn",
        nameEn = "Tortoise",
        groupVi = "Bò sát",
        keywords = listOf("con rùa", "rùa", "rùa bò"),
        soundPhrase = "Rùa cạn mang chữ số trên mai!",
    ),
    CHAMELEON(
        code = "RP-04",
        nameVi = "Tắc kè hoa",
        nameEn = "Chameleon",
        groupVi = "Bò sát",
        keywords = listOf("tắc kè", "con tắc kè", "thằn lằn"),
        soundPhrase = "Tắc kè đổi màu sắc cầu vồng!",
    ),
    SQUIRREL(
        code = "MM-01",
        nameVi = "Sóc nâu",
        nameEn = "Squirrel",
        groupVi = "Động vật có vú",
        keywords = listOf("con sóc", "sóc", "sóc nâu"),
        soundPhrase = "Chít chít! Sóc nâu đuôi xù hái hạt!",
    ),
    KITTEN(
        code = "MM-02",
        nameVi = "Mèo con",
        nameEn = "Kitten",
        groupVi = "Động vật có vú",
        keywords = listOf("con mèo", "mèo", "meo meo", "mèo con"),
        soundPhrase = "Meo meo! Mèo con đáng yêu quá!",
    ),
    PUPPY(
        code = "MM-03",
        nameVi = "Cún con",
        nameEn = "Puppy",
        groupVi = "Động vật có vú",
        keywords = listOf("con chó", "chó", "cún", "cún con", "gâu gâu"),
        soundPhrase = "Gâu gâu! Cún con vẫy đuôi chào bé!",
    ),
    WHITE_RABBIT(
        code = "MM-04",
        nameVi = "Thỏ trắng",
        nameEn = "White Rabbit",
        groupVi = "Động vật có vú",
        keywords = listOf("con thỏ", "thỏ", "thỏ trắng"),
        soundPhrase = "Thỏ trắng tai dài nhảy tưng tưng!",
    ),
    FIELD_MOUSE(
        code = "MM-05",
        nameVi = "Chuột đồng",
        nameEn = "Field Mouse",
        groupVi = "Động vật có vú",
        keywords = listOf("con chuột", "chuột", "chít chít"),
        soundPhrase = "Ú òa! Chuột đồng thò đầu khỏi hang!",
    ),
}

enum class TreeStage(
    val level: Int,
    val titleVi: String,
    val minXp: Int,
    val maxLeaves: Int,
) {
    SEEDLING(1, "Mầm Non", 0, 6),
    SAPLING(2, "Cây Non", 500, 10),
    WOODY_MATURE(3, "Cây Trưởng Thành Thân Gỗ", 1600, 16),
    ANCIENT(4, "Cây Cổ Thụ", 3500, 22),
    GIANT_GREAT(5, "Cây Đại Thụ", 5000, 28),
}

enum class SeedKind(val titleVi: String) {
    KNOWLEDGE_TREE("Hạt giống Cây Tri Thức"),
    OTHER_PLANT("Hạt giống Hoa Thần Kỳ"),
    LETTER_SEED("Hạt giống Chữ Cái"),
}

enum class WorldScene(val titleVi: String) {
    CENTRAL_MEADOW("Cây Tri Thức"),
    STREAM_OF_KNOWLEDGE("Suối Nguồn Tri Thức"),
    CROSSROADS_OF_KNOWLEDGE("Đại Lộ Tri Thức"),
    SKY_OF_KNOWLEDGE("Bầu Trời Tri Thức"),
    HILL_OF_KNOWLEDGE("Ngọn Đồi Tri Thức"),
}

enum class WorldPhase {
    SPLASH_PLAY,
    ONBOARDING_BUGS,
    ONBOARDING_BIRD_SEED,
    ONBOARDING_RAIN_5S,
    ACTIVE_WORLD,
}

enum class TreeCameraView {
    LOWER_ROOT,
    UPPER_CANOPY,
    PANORAMA_OVERVIEW,
}

enum class DepthLane(
    val groundY: Float,
    val depthScale: Float,
    val zTier: Int,
) {
    FAR_BACK(groundY = 0.56f, depthScale = 0.78f, zTier = 0),
    BACK(groundY = 0.64f, depthScale = 0.87f, zTier = 1),
    TREE_LEVEL(groundY = 0.72f, depthScale = 0.96f, zTier = 2),
    FOREGROUND(groundY = 0.80f, depthScale = 1.06f, zTier = 3);

    /** Scale multiplier used in EntityWorldScaleConfig: depthLane.scaleFactor */
    val scaleFactor: Float get() = depthScale
}

data class DroppedToken(
    val uid: Long,
    val isNumber: Boolean,
    val numberValue: Int = 0,
    val letterChar: String = "",
    val normX: Float,
    val normY: Float,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val bounceCount: Int = 0,
    val isDragging: Boolean = false,
    val rejectedUntilMs: Long = 0L,
    val colorIndex: Int = 0,
    val isGlowing: Boolean = false,
    val remainingLifetimeSec: Float = 300f,
    val depthLane: DepthLane = DepthLane.FOREGROUND,
    val tiltZDeg: Float = 0f,
    val isSettled: Boolean = false,
    val lastFrogBumpMs: Long = 0L,
    val lastFrogBumpUid: Long = 0L,
    val displayLabel: String? = null,
    val showCountingDots: Boolean = false,
    val bonusXpReward: Int = 5,
    val isAutoFeedingToTree: Boolean = false,
    val isAutoFeedRejecting: Boolean = false,
    val feedStartX: Float = 0f,
    val feedStartY: Float = 0f,
    val feedProgress: Float = 0f,
    val gentleShakeSec: Float = 0f,
    val gentlePulseSec: Float = 0f,
    /** Post-stone-merge celebratory pop + soft guiding halo timer (counts down 2.0s -> 0f). */
    val stoneGuideGlowSec: Float = 0f,
    val isBlownByWind: Boolean = false,
) {
    val isBusyInMotion: Boolean
        get() = isDragging || isAutoFeedingToTree || isBlownByWind
}

data class DroppedSeed(
    val uid: Long,
    val kind: SeedKind,
    val normX: Float,
    val normY: Float,
    val vx: Float = 0f,
    val vy: Float = 0.25f,
    val bounceCount: Int = 0,
    val depthLane: DepthLane = DepthLane.FOREGROUND,
    val tiltZDeg: Float = 0f,
    val isSettled: Boolean = false,
    val isDragging: Boolean = false,
    val lastFrogBumpMs: Long = 0L,
    val isBlownByWind: Boolean = false,
    val plantSeedType: PlantSeedType? = null,
)

enum class BugSpawnStyle {
    EDGE_FLY_IN,
    FAR_APPROACH,
}

enum class BugDepthLayer(
    val depthIndex: Int,
    val speedMultiplier: Float,
    val baseScale: Float,
    val blurDp: Float,
    val paleFactor: Float,
    val isSwattable: Boolean,
    val zIndex: Float,
    val maxDesiredCount: Int,
) {
    NEAR(
        depthIndex = 0,
        speedMultiplier = 0.58f,
        baseScale = 1.18f,
        blurDp = 0.0f,
        paleFactor = 0.00f,
        isSwattable = true,
        zIndex = 7.8f,
        maxDesiredCount = 2,
    ),
    MID(
        depthIndex = 1,
        speedMultiplier = 1.00f,
        baseScale = 0.88f,
        blurDp = 0.0f,
        paleFactor = 0.00f,
        isSwattable = true,
        zIndex = 4.2f,
        maxDesiredCount = 5,
    ),
    FAR(
        depthIndex = 2,
        speedMultiplier = 1.48f,
        baseScale = 0.58f,
        blurDp = 0.8f,
        paleFactor = 0.48f,
        isSwattable = false,
        zIndex = 2.5f,
        maxDesiredCount = 4,
    ),
    FAR_HAZY(
        depthIndex = 3,
        speedMultiplier = 2.05f,
        baseScale = 0.36f,
        blurDp = 1.5f,
        paleFactor = 0.72f,
        isSwattable = false,
        zIndex = 1.6f,
        maxDesiredCount = 5,
    ),
}

enum class BugSweepKind {
    HORIZONTAL_ARC,
    DIAGONAL_ARC,
    ZIGZAG_WAVE,
    TOP_DIVE_SWEEP,
}

data class ActiveBug(
    val uid: Long,
    val species: SpeciesId,
    val normX: Float,
    val normY: Float,
    val vx: Float,
    val vy: Float,
    val spotCount: Int = 3,
    val assignedNumber: Int = 1,
    val onTreeTrunk: Boolean = false,
    val isWaveBug: Boolean = true,
    val isPerchedOnTree: Boolean = false,
    val perchCooldownSec: Float = 4f,
    val ageSec: Float = 0f,
    val eatLeafTimerSec: Float = 8f,
    val leavesEatenCount: Int = 0,
    val lockedByFrogUid: Long? = null,
    val warningRemainingSec: Float = 0f,
    val warningTotalSec: Float = 1.5f,
    val spawnStyle: BugSpawnStyle = BugSpawnStyle.EDGE_FLY_IN,
    val depthLayer: BugDepthLayer = BugDepthLayer.MID,
    val sweepKind: BugSweepKind = BugSweepKind.HORIZONTAL_ARC,
    val flightScale: Float = 0.88f,
    val layerBlurDp: Float = 0.0f,
    val layerPale: Float = 0.0f,
    val spawnDelaySec: Float = 0f,
    val layerHoldSec: Float = 4f,
    val baseSpeed: Float = 0.14f,
    val currentSpeedFactor: Float = 1f,
    val entryProgress: Float = 1f,
    val flightPhase: Float = 0f,
    val curveStartX: Float = 0.15f,
    val curveStartY: Float = 0.35f,
    val curveCtrl1X: Float = 0.38f,
    val curveCtrl1Y: Float = 0.22f,
    val curveCtrl2X: Float = 0.65f,
    val curveCtrl2Y: Float = 0.58f,
    val curveEndX: Float = 0.86f,
    val curveEndY: Float = 0.38f,
    val isApproachingPerch: Boolean = false,
    val perchTargetX: Float = 0.5f,
    val perchTargetY: Float = 0.42f,
    val facingRight: Boolean = true,
    val tiltDeg: Float = 0f,
    val isScatteringAway: Boolean = false,
    val displayLabel: String? = null,
    val showCountingDots: Boolean = false,
    val isFakeDecoyBee: Boolean = false,
)

data class ActiveFrog(
    val uid: Long,
    val isLarge: Boolean,
    val normX: Float,
    val normY: Float,
    val targetBugUid: Long? = null,
    val nextHuntCooldownSec: Float = 9f,
    val isAngry: Boolean = false,
    val angryRemainingSec: Float = 0f,
    val tapCount: Int = 0,
    val tapResetCooldownSec: Float = 0f,
    val tongueProgress: Float = 0f,
    val tongueTargetX: Float = 0.5f,
    val tongueTargetY: Float = 0.7f,
    val isMiss: Boolean = false,
    val depthLane: DepthLane = DepthLane.FOREGROUND,
    val hopStartLane: DepthLane = DepthLane.FOREGROUND,
    val hopStartX: Float = normX,
    val hopTargetX: Float = normX,
    val hopProgress: Float = 1f,
    val hopDurationSec: Float = 0.55f,
    val hopPeakHeight: Float = 0.10f,
    val isHopping: Boolean = false,
    val hopCooldownSec: Float = 10.0f,
    val facingRight: Boolean = true,
    val isPreparingAim: Boolean = false,
    val preAimRemainingSec: Float = 0f,
    val isLeaving: Boolean = false,
    val leaveTowardRight: Boolean = false,
    val isTamed: Boolean = false,
    val bugsEaten: Int = 0,
    val evolutionFlashSec: Float = 0f,
    val isDragging: Boolean = false,
    val subDepthOffsetY: Float = 0f,
    val chaseBugUid: Long? = null,
    val chaseTargetX: Float? = null,
    val chaseTargetY: Float? = null,
    val chaseElapsedSec: Float = 0f,
    val perchedMushroomId: String? = null,
    val targetMushroomId: String? = null,
    val hopStartNormY: Float? = null,
    val hopTargetNormY: Float? = null,
    val mushroomPerchRemainingSec: Float = 0f,
    val mushroomBounceSec: Float = 0f,
    val variant: FrogVariant = FrogVariant.GREEN_DEFAULT,
    val yellowTreePhase: YellowTreeFrogPhase = YellowTreeFrogPhase.NONE,
    val yellowPhaseTimerSec: Float = 0f,
    val yellowPeekProgress: Float = 0f,
    val yellowCanopySide: Float = -1f,
    val isToadRampaging: Boolean = false,
    val toadPredationCooldownSec: Float = 2.8f,
    val toadCenterLashCooldownSec: Float = 3.2f,
    val centerLashPulseSec: Float = 0f,
)

data class TreeMushroomPlatform(
    val id: String,
    val side: Int, // -1 left, 0 center, +1 right
    val worldNormX: Float,
    val worldNormY: Float,
    val widthNorm: Float,
    val tierIndex: Int,
    val bounceProgress: Float = 0f,
    val widthDp: Float = 48f,
    val growthProgress: Float = 1f, // 0f = small sprout (NẤM NHỎ), 1f = full size (NẤM TO)
)

enum class MushroomSizeStage {
    SMALL,
    MEDIUM,
    LARGE,
}

/**
 * Pure growth lifecycle rules for tree-mounted shelf mushrooms:
 * - Mushrooms sprout small (`0f` -> [MushroomSizeStage.SMALL]) and mature to full size
 *   (`1f` -> [MushroomSizeStage.LARGE]) over [GROWTH_DURATION_SEC] (~120 seconds / 2 minutes).
 * - Rain accelerates growth ([RAIN_GROWTH_SPEED_MULTIPLIER]) and completing a rain shower
 *   (`wasRaining && !isRainingNow`) blooms mushrooms immediately to full [MushroomSizeStage.LARGE] size (`1f`).
 */
object MushroomGrowthRules {
    const val GROWTH_DURATION_SEC: Float = 120f
    const val RAIN_GROWTH_SPEED_MULTIPLIER: Float = 2.0f
    const val SMALL_TO_MEDIUM_THRESHOLD: Float = 0.40f
    const val MEDIUM_TO_LARGE_THRESHOLD: Float = 0.80f

    data class GrowthStepResult(
        val nextGrowth: Float,
        val nextWasRaining: Boolean,
        val bloomedFromRain: Boolean,
    )

    fun stepGrowth(
        currentGrowth: Float,
        wasRaining: Boolean,
        isRainingNow: Boolean,
        dt: Float,
    ): GrowthStepResult {
        val safeGrowth = currentGrowth.coerceIn(0f, 1f)
        val safeDt = dt.coerceAtLeast(0f)
        if (wasRaining && !isRainingNow) {
            return GrowthStepResult(
                nextGrowth = 1f,
                nextWasRaining = false,
                bloomedFromRain = safeGrowth < 0.999f,
            )
        }
        val rateMultiplier = if (isRainingNow) RAIN_GROWTH_SPEED_MULTIPLIER else 1f
        val nextGrowth = (safeGrowth + (safeDt * rateMultiplier) / GROWTH_DURATION_SEC).coerceIn(0f, 1f)
        return GrowthStepResult(
            nextGrowth = nextGrowth,
            nextWasRaining = isRainingNow || wasRaining,
            bloomedFromRain = false,
        )
    }

    fun sizeStageFor(growthProgress: Float): MushroomSizeStage {
        val p = growthProgress.coerceIn(0f, 1f)
        return when {
            p < SMALL_TO_MEDIUM_THRESHOLD -> MushroomSizeStage.SMALL
            p < MEDIUM_TO_LARGE_THRESHOLD -> MushroomSizeStage.MEDIUM
            else -> MushroomSizeStage.LARGE
        }
    }

    /** Returns true once the mushroom has matured from its small sprout sprite into its large mature sprite. */
    fun isLargeSprite(growthProgress: Float): Boolean =
        growthProgress.coerceIn(0f, 1f) >= 0.55f

    fun visualScaleFor(growthProgress: Float): Float {
        val p = growthProgress.coerceIn(0f, 1f)
        return (0.58f + 0.54f * p).coerceIn(0.58f, 1.12f)
    }

    data class TierGrowthStepResult(
        val nextGrowthByTier: Map<Int, Float>,
        val nextWasRaining: Boolean,
        val bloomedFromRain: Boolean,
    )

    /**
     * Advances growth independently for every planted mushroom tier (`0f -> 1f` over ~2 minutes,
     * or straight to `1f` when a rain shower ends).
     */
    fun stepTierGrowthMap(
        plantedTiers: Set<Int>,
        growthByTier: Map<Int, Float>,
        wasRaining: Boolean,
        isRainingNow: Boolean,
        dt: Float,
    ): TierGrowthStepResult {
        if (plantedTiers.isEmpty()) {
            return TierGrowthStepResult(
                nextGrowthByTier = emptyMap(),
                nextWasRaining = isRainingNow,
                bloomedFromRain = false,
            )
        }
        val safeDt = dt.coerceAtLeast(0f)
        if (wasRaining && !isRainingNow) {
            var anyBloomed = false
            val bloomedMap = buildMap {
                plantedTiers.forEach { tier ->
                    val prev = (growthByTier[tier] ?: 0f).coerceIn(0f, 1f)
                    if (prev < 0.999f) anyBloomed = true
                    put(tier, 1f)
                }
            }
            return TierGrowthStepResult(
                nextGrowthByTier = bloomedMap,
                nextWasRaining = false,
                bloomedFromRain = anyBloomed,
            )
        }
        val rateMultiplier = if (isRainingNow) RAIN_GROWTH_SPEED_MULTIPLIER else 1f
        val delta = (safeDt * rateMultiplier) / GROWTH_DURATION_SEC
        val nextMap = buildMap {
            plantedTiers.forEach { tier ->
                val prev = (growthByTier[tier] ?: 0f).coerceIn(0f, 1f)
                put(tier, (prev + delta).coerceIn(0f, 1f))
            }
        }
        return TierGrowthStepResult(
            nextGrowthByTier = nextMap,
            nextWasRaining = isRainingNow || wasRaining,
            bloomedFromRain = false,
        )
    }

    fun encodeTierGrowthMap(growthByTier: Map<Int, Float>): String =
        growthByTier.entries
            .sortedBy { it.key }
            .joinToString(",") { (tier, prog) ->
                "$tier:${(prog.coerceIn(0f, 1f) * 1000f).toInt()}"
            }

    fun decodeTierGrowthMap(raw: String?): Map<Int, Float> {
        if (raw.isNullOrBlank()) return emptyMap()
        return buildMap {
            raw.split(",").forEach { token ->
                val parts = token.split(":")
                if (parts.size == 2) {
                    val tier = parts[0].trim().toIntOrNull()
                    val millis = parts[1].trim().toIntOrNull()
                    if (tier != null && millis != null) {
                        put(tier, (millis / 1000f).coerceIn(0f, 1f))
                    }
                }
            }
        }
    }
}

data class MushroomSporeParticle(
    val uid: Long,
    val normX: Float,
    val normY: Float,
    val vx: Float,
    val vy: Float,
    val lifeSec: Float,
    val maxLifeSec: Float = 0.56f,
    val sizeDp: Float = 4.2f,
    val phaseOffset: Float = 0f,
)

/**
 * Pure spring curve helper for mushroom cap squash & bounce (`~0.38s` cycle:
 * `scaleY: 1.0 -> 0.74 -> 1.12 -> 1.0`, dipping slightly downward on impact).
 */
object MushroomBounceSpring {
    const val BOUNCE_DURATION_SEC: Float = 0.38f

    fun scaleYForProgress(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        if (p <= 0f || p >= 1f) return 1f
        return when {
            p < 0.28f -> {
                val u = p / 0.28f
                val eased = sin(u * (PI / 2.0)).toFloat()
                1f - 0.26f * eased // 1.00f -> 0.74f
            }
            p < 0.64f -> {
                val u = (p - 0.28f) / 0.36f
                val smooth = u * u * (3f - 2f * u)
                0.74f + 0.38f * smooth // 0.74f -> 1.12f
            }
            else -> {
                val u = (p - 0.64f) / 0.36f
                val smooth = u * u * (3f - 2f * u)
                1.12f - 0.12f * smooth // 1.12f -> 1.00f
            }
        }
    }

    fun scaleXForProgress(progress: Float): Float {
        val sy = scaleYForProgress(progress)
        return (1f + (1f - sy) * 0.42f).coerceIn(0.92f, 1.14f)
    }

    /** Vertical cap-top offset in dp (+downward during squash, -upward during rebound). */
    fun offsetYDpForProgress(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        if (p <= 0f || p >= 1f) return 0f
        return when {
            p < 0.28f -> {
                val u = p / 0.28f
                4.4f * sin(u * (PI / 2.0)).toFloat()
            }
            p < 0.64f -> {
                val u = (p - 0.28f) / 0.36f
                val smooth = u * u * (3f - 2f * u)
                4.4f - 6.4f * smooth // +4.4dp -> -2.0dp
            }
            else -> {
                val u = (p - 0.64f) / 0.36f
                val smooth = u * u * (3f - 2f * u)
                -2.0f * (1f - smooth) // -2.0dp -> 0dp
            }
        }
    }
}

data class FallingFruit(
    val uid: Long,
    val normX: Float,
    val normY: Float,
    val vy: Float,
    val isLetter: Boolean,
    val letterChar: String,
    val numberValue: Int,
    val colorIndex: Int = 0,
    val targetLane: DepthLane = DepthLane.FOREGROUND,
    val tiltZDeg: Float = 0f,
    val vx: Float = 0f,
)

data class FallingLeaf(
    val uid: Long,
    val normX: Float,
    val normY: Float,
    val vx: Float,
    val vy: Float,
    val alpha: Float = 1f,
    val isYellowed: Boolean = false,
    val isDryBrown: Boolean = false,
    val rotationDeg: Float = 0f,
)

data class DirtDigParticle(
    val uid: Long,
    val normX: Float,
    val normY: Float,
    val vx: Float,
    val vy: Float,
    val lifeSec: Float,
    val maxLifeSec: Float = 0.65f,
    val sizeDp: Float = 4.5f,
    val shadeIndex: Int = 0,
)

data class SnailTraceState(
    val letterChar: String,
    val waypoints: List<Pair<Float, Float>>,
    val progressIndex: Int = 0,
    val completed: Boolean = false,
)

data class SlingshotState(
    val letterChar: String,
    val pullX: Float = 0f,
    val pullY: Float = 0f,
    val isFlying: Boolean = false,
    val projectileX: Float = 0.2f,
    val projectileY: Float = 0.56f,
    val vx: Float = 0f,
    val vy: Float = 0f,
)

data class DandelionSeed(
    val uid: Long,
    val letterChar: String,
    val normX: Float,
    val normY: Float,
    val vx: Float,
    val vy: Float,
)

data class NumberBagItem(
    val uid: Long,
    val normX: Float,
    val normY: Float,
    val vx: Float = 0f,
    val vy: Float = 0.1f,
    val bugsEquivalent: Int = 10,
    val isDragging: Boolean = false,
    val isSettled: Boolean = false,
    val depthLane: DepthLane = DepthLane.FOREGROUND,
    val lastFrogBumpMs: Long = 0L,
    val isBlownByWind: Boolean = false,
)

data class CompanionCritter(
    val uid: Long,
    val species: SpeciesId,
    val normX: Float,
    val normY: Float,
    val colorHueIndex: Int = 0,
    val subDepthOffsetY: Float = 0f,
)

enum class ParentDifficultyMode(
    val titleVi: String,
    val ageTagVi: String,
    val descriptionVi: String,
) {
    GENTLE(
        titleVi = "Nhẹ nhàng",
        ageTagVi = "1.5–2.5 tuổi: Chậm, không chết cây",
        descriptionVi = "Tối đa 3–5 số (1–10) kèm chấm đếm trực quan, gợi ý phát sáng sau 2.5s, bọ bay chậm & dễ đập, không bao giờ chết cây.",
    ),
    DEFAULT(
        titleVi = "Mặc định",
        ageTagVi = "2.5–5 tuổi: Chuẩn mầm non",
        descriptionVi = "Trọn bộ lộ trình 16 cấp độ (1–20), gợi ý dịu dàng sau 7s, đầy đủ sinh thái, Cây Héo Hồi Sinh & minigame cân bằng.",
    ),
    SUPER(
        titleVi = "Siêu cấp",
        ageTagVi = "5+ tuổi: Tính nhẩm & thử thách",
        descriptionVi = "Tính nhẩm cộng trừ tới 50 từ cấp 4, tắt gợi ý, bọ nhanh, ghép chữ có chữ nhiễu dấu, Ong giả trừ điểm & Sóc AI siêu tốc.",
    ),
}

data class SavedProgress(
    val xp: Int = 0,
    val highestTreeStageLevel: Int = TreeStage.SEEDLING.level,
    val onboardingDone: Boolean = false,
    val chestLetters: Set<String> = emptySet(),
    val chestSeeds: Int = 1,
    val chestOtherSeeds: Int = 0,
    val chestUnseenCount: Int = 0,
    val unlockedSpecies: Set<String> = setOf(
        SpeciesId.SPARROW.name,
        SpeciesId.BUTTERFLY.name,
        SpeciesId.CATERPILLAR.name,
    ),
    val spokenMasteredSpecies: Set<String> = emptySet(),
    val profileName: String = "",
    val selectedAvatar: String = SpeciesId.WHITE_RABBIT.name,
    val customAvatarPath: String? = null,
    val ttsEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val voiceVolume: Float = 1.0f,
    val musicVolume: Float = 0.85f,
    val bgmEnabled: Boolean = true,
    val bgmVolume: Float = 0.45f,
    val parentMode: String = ParentDifficultyMode.DEFAULT.name,
    val parentPin: String = "1234",
    val smallFrogDelaySec: Float = 1.5f,
    val largeFrogDelaySec: Float = 0.85f,
    val tamedFrogCount: Int = 0,
    val hasTamedGreenWoodpecker: Boolean = false,
    val wildWoodpeckersBefriended: Int = 0,
    val letterCounts: Map<String, Int> = emptyMap(),
    val tamedAnimalIds: Set<String> = emptySet(),
    val storedTamedAnimalIds: Set<String> = emptySet(),
    val storedTamedFrogCount: Int = 0,
    val tamedFrogEatenCounts: List<Int> = emptyList(),
    val unlockedKeystoneIds: Set<String> = emptySet(),
    val unlockedSongEntryIds: Set<String> = emptySet(),
    val isVinePlanted: Boolean = false,
    val vineGrowthProgress: Float = 0f,
    val vineRootSide: Int = -1,
    val plantedMushroomTiers: Set<Int> = emptySet(),
    val mushroomGrowthByTier: Map<Int, Float> = emptyMap(),
    val plantSeedCounts: Map<PlantSeedType, Int> = emptyMap(),
    val plantedMeadowFlora: List<PlantedMeadowFlora> = emptyList(),
)

enum class MeadowPatchKind {
    TRAMPLED_MUD,
}

data class MeadowDamagePatch(
    val id: String,
    val worldNormX: Float,
    val worldNormY: Float,
    val radiusNorm: Float,
    val intensity: Float,
    val kind: MeadowPatchKind = MeadowPatchKind.TRAMPLED_MUD,
)

enum class BarkScarKind {
    CLAW_SLASH,
    HORN_GOUGE,
    BEAVER_GNAW,
}

data class TreeBarkScar(
    val id: String,
    val side: Int, // -1 left flank, +1 right flank
    val heightFracFromBase: Float, // 0.08f..0.42f
    val kind: BarkScarKind,
    val intensity: Float, // 0f..1f
    val revealProgress: Float, // 0f..1f (~0.18s carve-in)
    val seed: Int,
)

data class BarkWoodChipParticle(
    val id: Long,
    val worldNormX: Float,
    val worldNormY: Float,
    val vx: Float,
    val vy: Float,
    val rotationDeg: Float,
    val angularVelDeg: Float,
    val sizeDp: Float,
    val lifeSec: Float = 0f,
    val maxLifeSec: Float = 0.65f,
    val isInnerWood: Boolean = true,
)

data class EvolutionLetterTile(
    val uid: String,
    val letter: String,
    val isUsed: Boolean = false,
)

data class EvolutionGateState(
    val spec: EvolutionKeystoneSpec,
    val placedLetters: List<String?> = List(spec.letters.size) { null },
    val trayTiles: List<EvolutionLetterTile> = createShuffledTiles(spec),
    val wrongAttemptCount: Int = 0,
    val isCompleted: Boolean = false,
) {
    companion object {
        fun create(spec: EvolutionKeystoneSpec): EvolutionGateState = EvolutionGateState(
            spec = spec,
            placedLetters = List(spec.letters.size) { null },
            trayTiles = createShuffledTiles(spec),
            wrongAttemptCount = 0,
            isCompleted = false,
        )

        private fun createShuffledTiles(spec: EvolutionKeystoneSpec): List<EvolutionLetterTile> {
            val combined = spec.letters + spec.decoyLetters
            val indexed = combined.mapIndexed { idx, ch ->
                EvolutionLetterTile(
                    uid = "evo_${spec.fromLevel}_${spec.toLevel}_${idx}_$ch",
                    letter = ch,
                    isUsed = false,
                )
            }
            var shuffled = indexed.shuffled()
            if (shuffled.size >= 2 && shuffled.take(spec.letters.size).map { it.letter } == spec.letters) {
                shuffled = shuffled.drop(1) + shuffled.first()
            }
            return shuffled
        }
    }
}

data class EvolutionCelebrationState(
    val spec: EvolutionKeystoneSpec,
    val isPanoramaZoom: Boolean,
    val progress: Float = 0f,
    val newlyUnlockedNotebookId: String? = null,
)

data class EvolutionRibbonState(
    val triggerId: Long,
    val toLevel: Int,
    val displayName: String,
    val newlyUnlockedNotebookId: String? = null,
)

/**
 * Distinguishes the two mutually exclusive modes sharing the faceted garden stone surface:
 * - [GUIDED_REMEDIAL]: auto-triggered on 2nd wrong answer (Lv 1–7), locked to current target number,
 *   full 4-phase return ending (spotlight -> speak -> zoom-out -> Bezier flight & merge into meadow token).
 * - [FREE_PLAY]: opened manually via 2-tap on the boulder at ANY level (Lv 1–16), offers a 0–9 digit
 *   picker + Back/Exit button, celebrates completed digits in-place without zooming out, and strictly
 *   isolates main-game `wrongAttempts` & current wave state.
 */
enum class StoneTraceMode {
    GUIDED_REMEDIAL,
    FREE_PLAY,
}

/**
 * Sequential post-completion celebration & return phases for the integrated stone snail mini-game:
 * 1. [STONE_FLASH] -> [DETACH_TO_CENTER] -> [CENTER_SPEAK_HOLD]: glowing target number detaches from
 *    stone, pops to center over soft backdrop, and speaks its Vietnamese name aloud.
 * 2a. ([StoneTraceMode.GUIDED_REMEDIAL]) [ZOOM_OUT_HOLDING_CENTER] -> [FLY_TO_MEADOW_TOKEN] -> [MERGE_IMPACT]:
 *     camera zooms out to main meadow while glowing number hovers at center, then curves via Quadratic Bezier
 *     into the matching ground number on the meadow, flashes/pops with *ting*, then unlocks in Phase 4.
 * 2b. ([StoneTraceMode.FREE_PLAY]) [FREE_PLAY_SPOTLIGHT_DISMISS]: softly dismisses the center spotlight
 *     right back onto the top-down stone so the child can keep choosing & tracing 0–9 digits until Exit.
 */
enum class StoneCompletionPhase {
    NONE,
    STONE_FLASH,
    DETACH_TO_CENTER,
    CENTER_SPEAK_HOLD,
    ZOOM_OUT_HOLDING_CENTER,
    FLY_TO_MEADOW_TOKEN,
    MERGE_IMPACT,
    FREE_PLAY_SPOTLIGHT_DISMISS,
}

/**
 * Integrated state for the "Ốc sên dọn cỏ trên tảng đá" world-object mini-game.
 * Supports both automatic remedial activation (Levels 1–7 on 2nd wrong attempt) and
 * manual 2-tap Free Play activation (all Levels 1–16) with full State Guard isolation.
 */
data class StoneSnailMinigameState(
    val activeMinigame: String? = null,
    val stoneMode: StoneTraceMode = StoneTraceMode.GUIDED_REMEDIAL,
    val isSceneTransitioning: Boolean = false,
    /** Two-tap armed cue state on the resting meadow boulder (Tap 1 sets true, Tap 2 launches FREE_PLAY). */
    val isStoneArmed: Boolean = false,
    val stoneArmedRemainingSec: Float = 0f,
    val stoneArmedBounceSec: Float = 0f,
    /** Symmetric two-tap exit armed state on the left Knowledge Tree inside FREE_PLAY (Tap 1 glows/rustles, Tap 2 exits). */
    val isTreeExitArmed: Boolean = false,
    val treeExitArmedRemainingSec: Float = 0f,
    val treeExitShakeSec: Float = 0f,
    val trackedTargetNumber: Int? = null,
    val wrongAttempts: Int = 0,
    val activeTargetNumber: Int = 1,
    val targetTokenUid: Long? = null,
    val targetTokenColorIndex: Int = 0,
    val camera: CameraTransition.CameraState = CameraTransition.CameraState(),
    val trace: SnailTraceEngine.TraceState = SnailTraceEngine.createForDigit(1),
    val completionPhase: StoneCompletionPhase = StoneCompletionPhase.NONE,
    val completionPhaseElapsedSec: Float = 0f,
    val completionSpeechDone: Boolean = false,
    val completionSessionId: Long = 0L,
) {
    val isStoneMinigameActive: Boolean
        get() = activeMinigame == GameStateGuard.MINIGAME_STONE_SNAIL_TRACE

    val isFreePlayMode: Boolean
        get() = stoneMode == StoneTraceMode.FREE_PLAY

    val isWorldInteractionLocked: Boolean
        get() = activeMinigame != null || isSceneTransitioning

    val isActiveOrTransitioning: Boolean
        get() = isStoneMinigameActive ||
            camera.phase != CameraTransition.Phase.MAIN_SCENE ||
            completionPhase != StoneCompletionPhase.NONE

    val isOverlayTakingOverStone: Boolean
        get() = camera.phase != CameraTransition.Phase.MAIN_SCENE &&
            camera.phase != CameraTransition.Phase.ACTIVATING_CUE

    val isEndingSpotlightOrFlightVisible: Boolean
        get() = completionPhase != StoneCompletionPhase.NONE &&
            completionPhase != StoneCompletionPhase.STONE_FLASH

    companion object {
        const val STONE_ARMED_TIMEOUT_SEC: Float = 3.8f
        const val STONE_ARMED_BOUNCE_SEC: Float = 0.36f
        const val TREE_EXIT_ARMED_TIMEOUT_SEC: Float = 3.5f
        const val TREE_EXIT_SHAKE_SEC: Float = 0.42f
        const val STONE_FLASH_DURATION_SEC: Float = 0.28f
        const val DETACH_TO_CENTER_DURATION_SEC: Float = 0.48f
        const val CENTER_SPEAK_MIN_HOLD_SEC: Float = 0.95f
        const val CENTER_SPEAK_MAX_HOLD_SEC: Float = 2.10f
        const val FREE_PLAY_CENTER_MIN_HOLD_SEC: Float = 1.20f
        const val FREE_PLAY_DISMISS_DURATION_SEC: Float = 0.28f
        const val FLY_TO_TOKEN_DURATION_SEC: Float = 0.66f
        const val MERGE_IMPACT_DURATION_SEC: Float = 0.34f
        const val TOKEN_POST_MERGE_GUIDE_SEC: Float = 2.0f
        const val TOKEN_MERGE_POP_SEC: Float = 0.42f
    }
}

data class WorldUiState(
    val phase: WorldPhase = WorldPhase.SPLASH_PLAY,
    val cameraPanProgress: Float = 0f,
    val onboardingBugsTapped: Int = 0,
    val onboardingRainTimerSec: Float = 0f,
    val activeScene: WorldScene = WorldScene.CENTRAL_MEADOW,
    val cameraNav: CameraNavState = CameraNavState(),
    val xp: Int = 0,
    val treeLevel: Int = 1,
    val treeStage: TreeStage = TreeStage.SEEDLING,
    val cameraZoom: Float = 1.80f,
    val treeCameraView: TreeCameraView = TreeCameraView.LOWER_ROOT,
    val previousTreeCameraView: TreeCameraView = TreeCameraView.LOWER_ROOT,
    val highestTreeStage: TreeStage = TreeStage.SEEDLING,
    val leafCount: Int = TreeStage.SEEDLING.maxLeaves,
    val hiddenHealth: Float = 100f,
    val isTreeDead: Boolean = false,
    val isRebirthingTree: Boolean = false,
    val isTreeHiddenForRebirth: Boolean = false,
    val waveNumber: Int = 1,
    val growthBoostSec: Float = 0f,
    val helperVineSec: Float = 0f,
    val isVinePlanted: Boolean = false,
    val vineGrowthProgress: Float = 0f,
    val vineRootSide: Int = -1,
    val vineWiggleSec: Float = 0f,
    val vinePlantSparkleTrigger: Int = 0,
    val gardenFlowersCount: Int = 0,
    val bugsSwattedTotal: Int = 0,
    val swoopingBirdSec: Float = 0f,
    val dayNightProgress: Float = 0f,
    val weatherProgress: Float = 0f,
    val autoRevertRemainingSec: Float = 0f,
    val treeBounceTrigger: Int = 0,
    val treeShakeTrigger: Int = 0,
    val treeLightRustleTrigger: Int = 0,
    val treeLevelUpTrigger: Int = 0,
    val treeSproutTrigger: Int = 0,
    val treeHalfSuckPhase: Float = 0f,
    val droppedTokens: List<DroppedToken> = emptyList(),
    val droppedSeeds: List<DroppedSeed> = emptyList(),
    val numberBags: List<NumberBagItem> = emptyList(),
    val activeBugs: List<ActiveBug> = emptyList(),
    val activeFrogs: List<ActiveFrog> = emptyList(),
    val ecosystem: EcosystemState = EcosystemState(),
    val fallingFruits: List<FallingFruit> = emptyList(),
    val fallingLeaves: List<FallingLeaf> = emptyList(),
    val dirtDigParticles: List<DirtDigParticle> = emptyList(),
    val frogWaveActive: Boolean = false,
    val frogsRemainingSec: Float = 0f,
    val frogWavePlayerScore: Int = 0,
    val frogWaveFrogScore: Int = 0,
    val tamedFrogCount: Int = 0,
    val tamedFrogBugProgress: Int = 0,
    val hasTamedGreenWoodpecker: Boolean = false,
    val wildWoodpeckersBefriended: Int = 0,
    val snailTrace: SnailTraceState? = null,
    val slingshot: SlingshotState = SlingshotState("A"),
    val dandelionSeeds: List<DandelionSeed> = emptyList(),
    val dandelionBlowLevel: Float = 0f,
    val companions: List<CompanionCritter> = emptyList(),
    val chameleonColorIdx: Int = 0,
    val mushroomVisible: Boolean = false,
    val confettiBurstKey: Int = 0,
    val chestLetters: Set<String> = emptySet(),
    val letterCounts: Map<String, Int> = emptyMap(),
    val tamedAnimalIds: Set<String> = emptySet(),
    val storedTamedAnimalIds: Set<String> = emptySet(),
    val storedTamedFrogCount: Int = 0,
    val tamedFrogEatenCounts: List<Int> = emptyList(),
    val tamingPanel: TamingPanelState = TamingPanelState(),
    val seedLetterPops: List<SeedLetterPop> = emptyList(),
    val chestSeeds: Int = 1,
    val chestOtherSeeds: Int = 0,
    val chestUnseenCount: Int = 0,
    val chestNewItemTrigger: Int = 0,
    val unlockedSpecies: Set<SpeciesId> = emptySet(),
    val spokenMasteredSpecies: Set<SpeciesId> = emptySet(),
    val unlockedSongEntryIds: Set<String> = emptySet(),
    val profileName: String = "",
    val selectedAvatar: SpeciesId = SpeciesId.WHITE_RABBIT,
    val customAvatarPath: String? = null,
    val ttsEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val voiceVolume: Float = 1.0f,
    val musicVolume: Float = 0.85f,
    val bgmEnabled: Boolean = true,
    val bgmVolume: Float = 0.45f,
    val parentMode: ParentDifficultyMode = ParentDifficultyMode.DEFAULT,
    val parentPin: String = "1234",
    val gentleHintTokenUid: Long? = null,
    val gentleHaloTokenUid: Long? = null,
    val smallFrogDelaySec: Float = 1.5f,
    val largeFrogDelaySec: Float = 0.85f,
    val isOverlayPaused: Boolean = false,
    val resumeGraceRemainingSec: Float = 0f,
    val wildSquirrel: ActiveSquirrel? = null,
    val squirrelDuel: SquirrelDuelState = SquirrelDuelState(),
    val tamedSquirrel: TamedSquirrelHelperState? = null,
    val boulevard: BoulevardState = BoulevardColorEngine.createInitialState(),
    val streamMeadow: StreamMeadowState = StreamMeadowEngine.createInitialState(),
    val currentFeedRule: FeedRuleMode = FeedRuleMode.ASCENDING,
    val waveTotalNumbers: Int = 3,
    val waveClearedNumbers: Int = 0,
    val wavesCompletedInLevel: Int = 0,
    val wavesTargetInLevel: Int = 4,
    val rainMelody: RainMelodyState = RainMelodyState(),
    val nightFlashlight: NightFlashlightState = NightFlashlightState(),
    val worldEagle: WorldEagleState = WorldEagleState(),
    val eagleMinigame: EagleMinigameState = EagleMinigameState(),
    val viewportAspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    val mushroomBounceById: Map<String, Float> = emptyMap(),
    val mushroomSporeParticles: List<MushroomSporeParticle> = emptyList(),
    val plantedMushroomTiers: Set<Int> = emptySet(),
    val mushroomGrowthByTier: Map<Int, Float> = emptyMap(),
    val lastPlantedMushroomTier: Int = -1,
    val mushroomPlantSparkleTrigger: Int = 0,
    val treeMushroomGrowth: Float = 0f,
    val wasRainingForMushrooms: Boolean = false,
    val meadowDamagePatches: List<MeadowDamagePatch> = emptyList(),
    val meadowRecoveryBoostSec: Float = 0f,
    val treeBarkScars: List<TreeBarkScar> = emptyList(),
    val barkWoodChipParticles: List<BarkWoodChipParticle> = emptyList(),
    val pendingEvolutionGate: EvolutionGateState? = null,
    val isEvolutionGateModalOpen: Boolean = false,
    val evolutionCelebration: EvolutionCelebrationState? = null,
    val evolutionRibbon: EvolutionRibbonState? = null,
    val notebookPulseHighlight: Boolean = false,
    val unlockedKeystoneIds: Set<String> = emptySet(),
    val unlockedJournalIds: Set<String> = CreatureJournalRepository.starterUnlockedIds,
    val skyParrot: SkyParrotMimicState = SkyParrotMimicState(),
    val stoneSnail: StoneSnailMinigameState = StoneSnailMinigameState(),
    val wind: WindState = WindState(),
    val treeShakeReactions: TreeShakeReactionState = TreeShakeReactionState(),
    val fallenBeehives: List<FallenBeehive> = emptyList(),
    val plantSeedCounts: Map<PlantSeedType, Int> = emptyMap(),
    val plantedMeadowFlora: List<PlantedMeadowFlora> = emptyList(),
    val seedPlanting: SeedPlantingSessionState = SeedPlantingSessionState(),
) {
    val displayProfileName: String
        get() = profileName.trim().ifBlank { "Tôi" }

    val isReverseOrderWave: Boolean
        get() = currentFeedRule == FeedRuleMode.DESCENDING
}

data class GentleHintTracker(
    val targetTokenUid: Long? = null,
    val idleSec: Float = 0f,
    val showHintForTokenUid: Long? = null,
    val showHaloForTokenUid: Long? = null,
)

data class GentleParabolaPose(
    val normX: Float,
    val normY: Float,
    val scale: Float,
    val alpha: Float,
)

object GentleTokenFlight {
    const val PARABOLA_DURATION_SEC: Float = 0.42f
    const val REJECT_JUMP_DURATION_SEC: Float = 0.36f
    const val WRONG_SHAKE_DURATION_SEC: Float = 0.38f
    const val SMALLEST_PULSE_DURATION_SEC: Float = 0.65f

    fun evaluateParabola(
        startX: Float,
        startY: Float,
        targetX: Float,
        targetY: Float,
        progress: Float,
    ): GentleParabolaPose {
        val rawT = progress.coerceIn(0f, 1f)
        // Smooth cubic ease-in-out for natural lift and crisp mouth entry
        val t = rawT * rawT * (3f - 2f * rawT)
        val x = startX + (targetX - startX) * t
        val baseLinearY = startY + (targetY - startY) * t
        val dx = kotlin.math.abs(targetX - startX)
        val arcPeak = (0.14f + dx * 0.12f).coerceIn(0.14f, 0.24f)
        val archLift = 4f * arcPeak * t * (1f - t)
        val y = (baseLinearY - archLift).coerceIn(0.05f, 0.92f)

        // Swell softly mid-flight, then shrink smoothly into the tree's mouth
        val swell = kotlin.math.sin(Math.PI.toFloat() * rawT).coerceAtLeast(0f) * 0.18f
        val shrink = if (rawT <= 0.55f) {
            1.0f
        } else {
            val s = ((rawT - 0.55f) / 0.45f).coerceIn(0f, 1f)
            1.0f - 0.72f * s * s
        }
        val scale = (shrink + swell * (1f - rawT * 0.5f)).coerceIn(0.28f, 1.24f)
        val alpha = if (rawT <= 0.78f) {
            1.0f
        } else {
            (1.0f - ((rawT - 0.78f) / 0.22f) * 0.72f).coerceIn(0.28f, 1.0f)
        }
        return GentleParabolaPose(
            normX = x,
            normY = y,
            scale = scale,
            alpha = alpha,
        )
    }

    /**
     * Playful parabolic jump into the tree mouth when a wrong number is tapped:
     * arcs eagerly toward the tree while staying 100% opaque, then briefly squashes on impact
     * right before the tree pushes it bouncing back out onto the grass.
     */
    fun evaluateRejectJump(
        startX: Float,
        startY: Float,
        targetX: Float,
        targetY: Float,
        progress: Float,
    ): GentleParabolaPose {
        val rawT = progress.coerceIn(0f, 1f)
        val t = rawT * rawT * (3f - 2f * rawT)
        val x = startX + (targetX - startX) * t
        val baseLinearY = startY + (targetY - startY) * t
        val dx = kotlin.math.abs(targetX - startX)
        val arcPeak = (0.13f + dx * 0.11f).coerceIn(0.13f, 0.22f)
        val archLift = 4f * arcPeak * t * (1f - t)
        val y = (baseLinearY - archLift).coerceIn(0.05f, 0.92f)

        val swell = kotlin.math.sin(Math.PI.toFloat() * rawT).coerceAtLeast(0f) * 0.14f
        val impactSquash = if (rawT >= 0.80f) {
            val s = ((rawT - 0.80f) / 0.20f).coerceIn(0f, 1f)
            1.0f - 0.16f * s
        } else {
            1.0f
        }
        return GentleParabolaPose(
            normX = x,
            normY = y,
            scale = (impactSquash + swell * (1f - rawT * 0.6f)).coerceIn(0.80f, 1.18f),
            alpha = 1.0f,
        )
    }
}

object GentleHintEngine {
    const val HINT_DELAY_SEC: Float = 2.0f
    const val DEFAULT_HINT_DELAY_SEC: Float = 7.0f
    const val GENTLE_IMMEDIATE_HALO_MAX_LEVEL: Int = 5

    fun resetKeepingLevelHalo(
        mode: ParentDifficultyMode,
        treeLevel: Int,
        isActiveMeadow: Boolean,
        isTreeDead: Boolean,
        isDuelActive: Boolean,
        isOverlayPaused: Boolean,
        tokens: List<DroppedToken>,
        feedRule: FeedRuleMode = FeedRuleMode.ASCENDING,
    ): GentleHintTracker {
        if (mode != ParentDifficultyMode.GENTLE ||
            treeLevel > GENTLE_IMMEDIATE_HALO_MAX_LEVEL ||
            !isActiveMeadow ||
            isTreeDead ||
            isDuelActive ||
            isOverlayPaused
        ) {
            return GentleHintTracker()
        }
        val activeNumbers = tokens.filter { it.isNumber && !it.isAutoFeedingToTree }
        if (activeNumbers.isEmpty() || activeNumbers.any { it.isDragging }) {
            return GentleHintTracker()
        }
        val requiredToken = NumberWavePlanner.nextValidTargetToken(activeNumbers, feedRule)
            ?: return GentleHintTracker()
        return GentleHintTracker(
            targetTokenUid = requiredToken.uid,
            idleSec = 0f,
            showHintForTokenUid = null,
            showHaloForTokenUid = requiredToken.uid,
        )
    }

    fun step(
        tracker: GentleHintTracker,
        mode: ParentDifficultyMode,
        isActiveMeadow: Boolean,
        isTreeDead: Boolean,
        isDuelActive: Boolean,
        tokens: List<DroppedToken>,
        dt: Float,
        feedRule: FeedRuleMode = FeedRuleMode.ASCENDING,
        treeLevel: Int = 6,
        isOverlayPaused: Boolean = false,
    ): GentleHintTracker {
        val delaySec = DifficultyTuningCatalog.forMode(mode).hintDelaySec
        if (delaySec == null || !isActiveMeadow || isTreeDead || isDuelActive || isOverlayPaused) {
            return GentleHintTracker()
        }
        val numberTokens = tokens.filter { it.isNumber && !it.isAutoFeedingToTree }
        if (numberTokens.isEmpty() || numberTokens.any { it.isDragging }) {
            return GentleHintTracker()
        }
        val requiredToken = NumberWavePlanner.nextValidTargetToken(numberTokens, feedRule)
            ?: return GentleHintTracker()
        val immediateGentleHalo = mode == ParentDifficultyMode.GENTLE && treeLevel in 1..GENTLE_IMMEDIATE_HALO_MAX_LEVEL
        if (!requiredToken.isSettled) {
            return GentleHintTracker(
                targetTokenUid = requiredToken.uid,
                idleSec = 0f,
                showHintForTokenUid = null,
                showHaloForTokenUid = if (immediateGentleHalo) requiredToken.uid else null,
            )
        }
        val nextIdle = if (tracker.targetTokenUid == requiredToken.uid) {
            tracker.idleSec + dt
        } else {
            dt
        }
        val idleReady = nextIdle >= delaySec
        val haloUid = when {
            immediateGentleHalo -> requiredToken.uid
            idleReady -> requiredToken.uid
            else -> null
        }
        return GentleHintTracker(
            targetTokenUid = requiredToken.uid,
            idleSec = nextIdle,
            showHintForTokenUid = if (idleReady) requiredToken.uid else null,
            showHaloForTokenUid = haloUid,
        )
    }
}

data class BugFlightBounds(
    val minX: Float = 0.14f,
    val maxX: Float = 0.88f,
    val minY: Float = 0.17f,
    val maxY: Float = 0.58f,
) {
    fun contains(normX: Float, normY: Float): Boolean =
        normX in minX..maxX && normY in minY..maxY

    companion object {
        val DEFAULT = BugFlightBounds()
    }
}

/**
 * Camera zoom viewport activated during Frog Duel at Tree Level 10+ (`cameraZoom <= 1.20f`,
 * including Insect LOD levels `cameraZoom <= 1.00f`).
 * Smoothly zooms the unified world container onto the lower trunk & meadow while preserving
 * generous horizontal hop range for the frog and a spacious sky arena for duel bugs.
 */
data class FrogDuelCameraViewport(
    val zoomScale: Float,
    val pivotX: Float,
    val pivotY: Float,
) {
    val visibleMinX: Float = (pivotX - pivotX / zoomScale).coerceIn(0f, 1f)
    val visibleMaxX: Float = (pivotX + (1f - pivotX) / zoomScale).coerceIn(0f, 1f)
    val visibleMinY: Float = (pivotY - pivotY / zoomScale).coerceIn(0f, 1f)
    val visibleMaxY: Float = (pivotY + (1f - pivotY) / zoomScale).coerceIn(0f, 1f)

    val visibleBounds: BugFlightBounds = BugFlightBounds(
        minX = visibleMinX,
        maxX = visibleMaxX,
        minY = visibleMinY,
        maxY = visibleMaxY,
    )

    val bugFlightBounds: BugFlightBounds = BugFlightBounds(
        minX = (visibleMinX + 0.045f).coerceIn(0.06f, 0.48f),
        maxX = (visibleMaxX - 0.045f).coerceIn(0.52f, 0.94f),
        minY = (visibleMinY + 0.055f).coerceIn(0.17f, 0.48f),
        maxY = minOf(visibleMaxY - 0.14f, 0.62f).coerceAtLeast(visibleMinY + 0.14f),
    )

    val frogXRange: ClosedFloatingPointRange<Float> =
        (visibleMinX + 0.055f).coerceIn(0.14f, 0.45f)..(visibleMaxX - 0.055f).coerceIn(0.55f, 0.86f)

    companion object {
        fun forState(
            isDuelActive: Boolean,
            treeLevel: Int,
            cameraZoom: Float = TreeGeometryHelper.cameraZoomForLevel(treeLevel),
        ): FrogDuelCameraViewport? {
            if (!isDuelActive) return null
            if (treeLevel < 10 && !EntityWorldScaleConfig.isInsectLodActive(cameraZoom)) return null
            val scale = when {
                cameraZoom <= 0.88f -> 1.52f
                cameraZoom <= 1.00f -> 1.44f
                else -> 1.55f
            }
            return FrogDuelCameraViewport(
                zoomScale = scale,
                pivotX = TreeGeometryHelper.TREE_CENTER_X,
                pivotY = 0.70f,
            )
        }
    }
}

object FrogDuelRules {
    const val MAX_ACTIVE_BUGS_ON_SCREEN = 10
    const val MAX_FRONT_SWATTABLE_BUGS = 7
    const val MAX_NEAR_LAYER_BUGS = 2
    const val MAX_GROUND_NUMBERS = 10
    const val NUMBER_BAG_BUGS_EQUIVALENT = 10
    const val MAX_TAMED_FROGS = 5
    const val MAX_TONGUE_VERTICAL_REACH_NORM = 0.44f
    const val MAX_TONGUE_RADIAL_REACH_NORM = 0.44f
    const val LEVEL_9_BUG_MIN_Y_NORM = 0.45f

    /** Post-rain Large Frog (Ếch cụ) only appears alongside Small Frog from Tree Level 8 onward; Levels 1..7 spawn Small Frog only. */
    fun isLargeWildFrogUnlockedForLevel(treeLevel: Int): Boolean = treeLevel >= 8

    fun isDuelActive(frogs: List<ActiveFrog>): Boolean = frogs.any { !it.isTamed && it.isAngry }

    fun isTargetedByAngryFrog(bug: ActiveBug, frogs: List<ActiveFrog>): Boolean {
        val lockerUid = bug.lockedByFrogUid ?: return false
        return frogs.any { it.uid == lockerUid && !it.isTamed && it.isAngry }
    }

    /**
     * Frogs NEVER catch Honey Bees (`HONEY_BEE`), trunk bugs, or perched bugs (player must shake
     * the tree to dislodge perched insects first). Also enforces:
     * - Lv 9 canopy exclusion and zoomed Frog Duel camera viewport containment.
     * - Optional isotropic tongue reach (`<= MAX_TONGUE_REACH_H = 0.44f`) when checking direct tongue strike.
     */
    fun isFrogCatchableBug(
        bug: ActiveBug,
        isTamedFrog: Boolean = false,
        isInsectLodZoom: Boolean = false,
        frogNormX: Float? = null,
        frogNormY: Float? = null,
        treeLevel: Int = 1,
        visibleBounds: BugFlightBounds? = null,
        isFrogDuelZoomed: Boolean = false,
        requireTongueReach: Boolean = false,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        isPerchedOnMushroom: Boolean = false,
        frogVariant: FrogVariant = FrogVariant.GREEN_DEFAULT,
    ): Boolean {
        if (bug.species == SpeciesId.HONEY_BEE || bug.isFakeDecoyBee) return false
        if (bug.lockedByFrogUid != null) return false
        if (bug.onTreeTrunk || bug.isPerchedOnTree || bug.isApproachingPerch || bug.isScatteringAway) return false
        if (bug.spawnDelaySec > 0f || !bug.isWaveBug) return false
        if (visibleBounds != null && !visibleBounds.contains(bug.normX, bug.normY)) return false
        if (!isPerchedOnMushroom && frogVariant != FrogVariant.YELLOW_TREE && treeLevel == 9 && bug.normY < LEVEL_9_BUG_MIN_Y_NORM) return false
        if (requireTongueReach && frogNormX != null && frogNormY != null) {
            val reachH = FrogVariantRules.maxTongueReachH(frogVariant)
            if (FrogMotionEngine.isotropicDistanceH(frogNormX, frogNormY, bug.normX, bug.normY, aspectRatio) > reachH) {
                return false
            }
        }
        if (isFrogDuelZoomed) {
            return bug.depthLayer.isSwattable && bug.entryProgress >= 0.65f
        }
        if ((isTamedFrog || frogVariant == FrogVariant.RED_MAD || frogVariant == FrogVariant.YELLOW_TREE) && isInsectLodZoom) {
            return bug.entryProgress >= 0.45f
        }
        return bug.depthLayer.isSwattable && bug.entryProgress >= 0.78f
    }

    /**
     * Number of bugs tamed frogs must catch to pop out 1 Number Token for the tree.
     * Scales up at higher tree levels so numbers stay balanced and rewarding.
     */
    fun frogCatchesPerNumberForLevel(treeLevel: Int): Int = when {
        treeLevel <= 7 -> 1
        treeLevel <= 9 -> 2
        treeLevel <= 11 -> 3
        treeLevel <= 13 -> 4
        else -> 5
    }

    fun canSwatBug(bug: ActiveBug, frogs: List<ActiveFrog>): Boolean =
        bug.depthLayer.isSwattable && (
            !isDuelActive(frogs) ||
                FrogVariantRules.isSpeedEatMinigameActive(frogs) ||
                isTargetedByAngryFrog(bug, frogs) ||
                bug.isFakeDecoyBee
            )

    fun doesPlayerScoreInDuel(bug: ActiveBug, frogs: List<ActiveFrog>): Boolean =
        isDuelActive(frogs) && !bug.isFakeDecoyBee && (
            FrogVariantRules.isSpeedEatMinigameActive(frogs) ||
                isTargetedByAngryFrog(bug, frogs)
            )

    fun doesFrogScoreInDuel(frog: ActiveFrog): Boolean = !frog.isTamed && frog.isAngry

    fun didPlayerWinDuel(playerScore: Int, frogScore: Int): Boolean = playerScore > frogScore

    fun numberBagXpReward(
        bugsEquivalent: Int = NUMBER_BAG_BUGS_EQUIVALENT,
        hasGrowthBoost: Boolean,
    ): Int = bugsEquivalent * if (hasGrowthBoost) 15 else 10

    fun capBugsOnScreen(
        bugs: List<ActiveBug>,
        maxCount: Int = MAX_ACTIVE_BUGS_ON_SCREEN,
    ): List<ActiveBug> = if (bugs.size <= maxCount) bugs else bugs.take(maxCount)

    fun frontSwattableCount(bugs: List<ActiveBug>): Int =
        bugs.count { it.isWaveBug && !it.onTreeTrunk && it.depthLayer.isSwattable }

    fun canMoveToFrontLayers(
        bugs: List<ActiveBug>,
        groundNumberCount: Int,
    ): Boolean =
        groundNumberCount < MAX_GROUND_NUMBERS &&
            frontSwattableCount(bugs) < MAX_FRONT_SWATTABLE_BUGS
}

/**
 * Tracks global overlay pause state (Chest, Settings, Taming/Summoning, Creature Journal, Profile)
 * and the 1.0-second post-close resume grace window before animals continue interrupted actions.
 */
data class WorldPauseState(
    val isOverlayPaused: Boolean = false,
    val resumeGraceRemainingSec: Float = 0f,
) {
    val isSimulationFrozen: Boolean
        get() = isOverlayPaused || resumeGraceRemainingSec > 0f
}

object WorldPauseEngine {
    const val RESUME_GRACE_SEC: Float = 1.0f

    fun onOverlayPausedChanged(
        current: WorldPauseState,
        paused: Boolean,
    ): WorldPauseState = when {
        paused -> WorldPauseState(isOverlayPaused = true, resumeGraceRemainingSec = 0f)
        current.isOverlayPaused -> WorldPauseState(isOverlayPaused = false, resumeGraceRemainingSec = RESUME_GRACE_SEC)
        else -> current
    }

    fun step(
        current: WorldPauseState,
        dt: Float,
    ): WorldPauseState {
        if (current.isOverlayPaused) return current
        if (current.resumeGraceRemainingSec <= 0f) return current
        return current.copy(
            resumeGraceRemainingSec = (current.resumeGraceRemainingSec - dt).coerceAtLeast(0f),
        )
    }
}

enum class CameraNavChoreoPhase {
    IDLE,
    PRE_FADE_OUT,
    PANNING,
    POST_FADE_IN,
}

data class CameraNavState(
    val currentScene: WorldScene = WorldScene.CENTRAL_MEADOW,
    val targetScene: WorldScene = WorldScene.CENTRAL_MEADOW,
    val isScenePickerOpen: Boolean = false,
    val isTransitioning: Boolean = false,
    val transitionProgress: Float = 0f,
    val isReturningToTree: Boolean = false,
    val navPanX: Float = 0f,
    val navPanY: Float = 0f,
    val navZoomMultiplier: Float = 1.0f,
    val skyWhipIntensity: Float = 0f,
    val hillDepthFade: Float = 0f,
    val entityVisibilityAlpha: Float = 1.0f,
    val choreoPhase: CameraNavChoreoPhase = CameraNavChoreoPhase.IDLE,
) {
    val isInputLocked: Boolean
        get() = isTransitioning || isScenePickerOpen || choreoPhase != CameraNavChoreoPhase.IDLE
}

data class CameraPose(
    val panX: Float,
    val panY: Float,
    val zoomMultiplier: Float,
    val skyWhipIntensity: Float,
    val hillDepthFade: Float,
)

object CameraNavEngine {
    const val PRE_FADE_OUT_MS: Float = 150f
    const val PICKER_FADE_OUT_MS: Float = 220f
    const val POST_FADE_IN_MS: Float = 220f

    const val DURATION_STREAM_MS: Float = 950f
    const val DURATION_CROSSROADS_MS: Float = 950f
    const val DURATION_SKY_MS: Float = 650f
    const val DURATION_HILL_MS: Float = 1150f

    const val STREAM_PAN_X: Float = -0.92f
    const val STREAM_PAN_Y: Float = 0.42f
    const val CROSSROADS_PAN_X: Float = 1.00f
    const val CROSSROADS_PAN_Y: Float = 0f
    const val SKY_PAN_X: Float = 0f
    const val SKY_PAN_Y: Float = -1.15f
    const val HILL_PAN_X: Float = 0.18f
    const val HILL_PAN_Y: Float = -0.09f
    const val HILL_ZOOM_MULTIPLIER: Float = 1.65f

    fun sceneRestPose(scene: WorldScene): CameraPose = when (scene) {
        WorldScene.CENTRAL_MEADOW -> CameraPose(
            panX = 0f,
            panY = 0f,
            zoomMultiplier = 1.0f,
            skyWhipIntensity = 0f,
            hillDepthFade = 0f,
        )
        WorldScene.STREAM_OF_KNOWLEDGE -> CameraPose(
            panX = STREAM_PAN_X,
            panY = STREAM_PAN_Y,
            zoomMultiplier = 1.0f,
            skyWhipIntensity = 0f,
            hillDepthFade = 0f,
        )
        WorldScene.CROSSROADS_OF_KNOWLEDGE -> CameraPose(
            panX = CROSSROADS_PAN_X,
            panY = CROSSROADS_PAN_Y,
            zoomMultiplier = 1.0f,
            skyWhipIntensity = 0f,
            hillDepthFade = 0f,
        )
        WorldScene.SKY_OF_KNOWLEDGE -> CameraPose(
            panX = SKY_PAN_X,
            panY = SKY_PAN_Y,
            zoomMultiplier = 1.0f,
            skyWhipIntensity = 0f,
            hillDepthFade = 0f,
        )
        WorldScene.HILL_OF_KNOWLEDGE -> CameraPose(
            panX = HILL_PAN_X,
            panY = HILL_PAN_Y,
            zoomMultiplier = HILL_ZOOM_MULTIPLIER,
            skyWhipIntensity = 0f,
            hillDepthFade = 1.0f,
        )
    }

    fun durationMsFor(fromScene: WorldScene, toScene: WorldScene): Float {
        if (fromScene == toScene) return 0f
        val satellite = if (toScene != WorldScene.CENTRAL_MEADOW) toScene else fromScene
        return when (satellite) {
            WorldScene.STREAM_OF_KNOWLEDGE -> DURATION_STREAM_MS
            WorldScene.CROSSROADS_OF_KNOWLEDGE -> DURATION_CROSSROADS_MS
            WorldScene.SKY_OF_KNOWLEDGE -> DURATION_SKY_MS
            WorldScene.HILL_OF_KNOWLEDGE -> DURATION_HILL_MS
            WorldScene.CENTRAL_MEADOW -> 0f
        }
    }

    fun cubicEaseInOut(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return if (x < 0.5f) {
            4f * x * x * x
        } else {
            val f = -2f * x + 2f
            1f - (f * f * f) / 2f
        }
    }

    /**
     * Rapid initial whip acceleration followed by smooth deceleration for vertical sky ascent/descent.
     * Evaluates cubic Bezier (0.20, 0.88, 0.32, 1.0) via 14-step monotonic binary search.
     */
    fun skyWhipEase(t: Float): Float {
        val targetX = t.coerceIn(0f, 1f)
        if (targetX <= 0f) return 0f
        if (targetX >= 1f) return 1f
        var lo = 0f
        var hi = 1f
        repeat(14) {
            val mid = (lo + hi) * 0.5f
            val inv = 1f - mid
            val x = 3f * inv * inv * mid * 0.20f +
                3f * inv * mid * mid * 0.32f +
                mid * mid * mid
            if (x < targetX) lo = mid else hi = mid
        }
        val u = (lo + hi) * 0.5f
        val inv = 1f - u
        return (
            3f * inv * inv * u * 0.88f +
                3f * inv * u * u * 1.00f +
                u * u * u
            ).coerceIn(0f, 1f)
    }

    fun computePose(
        fromScene: WorldScene,
        toScene: WorldScene,
        progress: Float,
    ): CameraPose {
        val p = progress.coerceIn(0f, 1f)
        val fromPose = sceneRestPose(fromScene)
        val toPose = sceneRestPose(toScene)
        if (fromScene == toScene) return toPose

        val isSkyMove = fromScene == WorldScene.SKY_OF_KNOWLEDGE || toScene == WorldScene.SKY_OF_KNOWLEDGE
        val eased = if (isSkyMove) skyWhipEase(p) else cubicEaseInOut(p)

        val panX = fromPose.panX + (toPose.panX - fromPose.panX) * eased
        val panY = fromPose.panY + (toPose.panY - fromPose.panY) * eased
        val zoom = fromPose.zoomMultiplier + (toPose.zoomMultiplier - fromPose.zoomMultiplier) * eased
        val hillFade = fromPose.hillDepthFade + (toPose.hillDepthFade - fromPose.hillDepthFade) * eased

        val whipIntensity = if (isSkyMove) {
            val envelope = sin(PI * p).toFloat().coerceIn(0f, 1f)
            // Positive while rising up toward sky (streaks fall TOP -> BOTTOM),
            // Negative while diving down to ground (streaks rush BOTTOM -> TOP).
            val sign = if (toScene == WorldScene.SKY_OF_KNOWLEDGE) 1f else -1f
            envelope * sign
        } else {
            0f
        }

        return CameraPose(
            panX = panX,
            panY = panY,
            zoomMultiplier = zoom,
            skyWhipIntensity = whipIntensity,
            hillDepthFade = hillFade,
        )
    }

    fun openScenePicker(current: CameraNavState): CameraNavState {
        if (current.isTransitioning || current.choreoPhase == CameraNavChoreoPhase.PANNING) {
            return current
        }
        if (current.isScenePickerOpen) return current
        return current.copy(
            isScenePickerOpen = true,
            choreoPhase = CameraNavChoreoPhase.PRE_FADE_OUT,
        )
    }

    fun closeScenePicker(current: CameraNavState): CameraNavState {
        if (!current.isScenePickerOpen || current.isTransitioning) return current
        return current.copy(
            isScenePickerOpen = false,
            choreoPhase = if (current.entityVisibilityAlpha < 1f) {
                CameraNavChoreoPhase.POST_FADE_IN
            } else {
                CameraNavChoreoPhase.IDLE
            },
        )
    }

    fun toggleScenePicker(current: CameraNavState): CameraNavState {
        if (current.isTransitioning || current.choreoPhase == CameraNavChoreoPhase.PANNING) {
            return current
        }
        return if (current.isScenePickerOpen) {
            closeScenePicker(current)
        } else {
            openScenePicker(current)
        }
    }

    fun startNavigation(
        current: CameraNavState,
        targetScene: WorldScene,
    ): CameraNavState {
        if (current.isTransitioning) return current
        if (current.choreoPhase == CameraNavChoreoPhase.PRE_FADE_OUT &&
            !current.isScenePickerOpen &&
            current.targetScene != current.currentScene
        ) {
            return current
        }
        if (targetScene == current.currentScene) {
            return if (current.isScenePickerOpen) closeScenePicker(current) else current
        }
        val returningToTree = targetScene == WorldScene.CENTRAL_MEADOW
        return if (current.entityVisibilityAlpha <= 0.01f) {
            current.copy(
                targetScene = targetScene,
                isScenePickerOpen = false,
                isTransitioning = true,
                transitionProgress = 0f,
                isReturningToTree = returningToTree,
                skyWhipIntensity = 0f,
                entityVisibilityAlpha = 0f,
                choreoPhase = CameraNavChoreoPhase.PANNING,
            )
        } else {
            current.copy(
                targetScene = targetScene,
                isScenePickerOpen = false,
                isTransitioning = false,
                transitionProgress = 0f,
                isReturningToTree = returningToTree,
                skyWhipIntensity = 0f,
                choreoPhase = CameraNavChoreoPhase.PRE_FADE_OUT,
            )
        }
    }

    fun step(
        current: CameraNavState,
        dt: Float,
    ): CameraNavState {
        val safeDt = dt.coerceAtLeast(0f)
        if (safeDt <= 0f) return current

        return when (current.choreoPhase) {
            CameraNavChoreoPhase.IDLE -> current

            CameraNavChoreoPhase.PRE_FADE_OUT -> {
                val fadeOutMs = if (current.isScenePickerOpen) PICKER_FADE_OUT_MS else PRE_FADE_OUT_MS
                val nextAlpha = (current.entityVisibilityAlpha - safeDt / (fadeOutMs / 1000f)).coerceIn(0f, 1f)
                if (current.isScenePickerOpen) {
                    current.copy(entityVisibilityAlpha = nextAlpha)
                } else if (nextAlpha <= 0f) {
                    current.copy(
                        entityVisibilityAlpha = 0f,
                        isTransitioning = true,
                        transitionProgress = 0f,
                        choreoPhase = CameraNavChoreoPhase.PANNING,
                    )
                } else {
                    current.copy(entityVisibilityAlpha = nextAlpha)
                }
            }

            CameraNavChoreoPhase.PANNING -> {
                val durationSec = durationMsFor(current.currentScene, current.targetScene) / 1000f
                val nextProgress = if (durationSec <= 0f) {
                    1f
                } else {
                    (current.transitionProgress + safeDt / durationSec).coerceIn(0f, 1f)
                }
                if (nextProgress >= 1f) {
                    val endPose = sceneRestPose(current.targetScene)
                    current.copy(
                        currentScene = current.targetScene,
                        isTransitioning = false,
                        transitionProgress = 1f,
                        isReturningToTree = false,
                        navPanX = endPose.panX,
                        navPanY = endPose.panY,
                        navZoomMultiplier = endPose.zoomMultiplier,
                        skyWhipIntensity = 0f,
                        hillDepthFade = endPose.hillDepthFade,
                        entityVisibilityAlpha = 0f,
                        choreoPhase = CameraNavChoreoPhase.POST_FADE_IN,
                    )
                } else {
                    val pose = computePose(
                        fromScene = current.currentScene,
                        toScene = current.targetScene,
                        progress = nextProgress,
                    )
                    current.copy(
                        isTransitioning = true,
                        transitionProgress = nextProgress,
                        navPanX = pose.panX,
                        navPanY = pose.panY,
                        navZoomMultiplier = pose.zoomMultiplier,
                        skyWhipIntensity = pose.skyWhipIntensity,
                        hillDepthFade = pose.hillDepthFade,
                        entityVisibilityAlpha = 0f,
                        choreoPhase = CameraNavChoreoPhase.PANNING,
                    )
                }
            }

            CameraNavChoreoPhase.POST_FADE_IN -> {
                val nextAlpha = (current.entityVisibilityAlpha + safeDt / (POST_FADE_IN_MS / 1000f)).coerceIn(0f, 1f)
                if (nextAlpha >= 1f) {
                    current.copy(
                        entityVisibilityAlpha = 1f,
                        choreoPhase = CameraNavChoreoPhase.IDLE,
                    )
                } else {
                    current.copy(entityVisibilityAlpha = nextAlpha)
                }
            }
        }
    }
}

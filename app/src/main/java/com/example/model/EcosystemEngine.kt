package com.example.model

import com.example.model.rhino.RhinoBehaviorEngine
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Ecological pest, wildlife, reaction-chain, and hidden-health (`hiddenHealth = 0f..100f`) engine
 * stratified across all 16 tree levels:
 * - Stage 1 & 2 (Lv 1..7): Inchworm, Ant, Snail crawling across all 4 DepthLanes; Butterflies laying
 *   leaf eggs; Reward Sparrow perching on branches to drop bonus seeds.
 * - Branch 3A (Lv 8..9, zoom = 1.6f): Woodpecker flies in to cling onto the trunk and peck holes,
 *   alongside its natural counter-predator Eagle soaring above to chase Woodpeckers away.
 * - Branch 3B (Lv 10..11, zoom = 1.2f): Reaction chains & Honey Bee unlock:
 *     - Lingering Ants -> Ant Nest on trunk -> summons multiple Woodpeckers continuously.
 *     - Honey Bees/bugs gathering -> Beehive hanging on branch -> unlocks rare Forest Bear shaking tree.
 *     - Trunk/root beasts on TREE_LEVEL beside roots: Wild Boar, Beaver, Tiger/Leopard.
 *     - Snake slithers from grass up trunk/branch to hunt Reward Sparrow (no direct tree damage).
 * - Stage 4 & 5 (Lv 12..16, zoom = 0.95f & 0.65f):
 *     - Giraffe stands beside tree and stretches neck into upper canopy to munch leaves.
 *     - Forest Bear visits much more frequently when a Beehive is present.
 *     - Forest Elephant strolls peacefully in background (FAR_BACK/BACK), EXCEPT when a Beehive exists:
 *       angry bees agitate the Elephant to charge and ram the trunk (-15f every 4.0s).
 *
 * Hidden health bands (ZERO HP bar UI — reflected strictly via foliage visuals):
 * - 100f..70f: Lush original green PNG.
 * - 69f..35f: Upper canopy shifts gradually toward light yellow; light yellow leaves fall on each hit.
 * - 34f..1f: Canopy turns deep yellow / withered brown; trunk droops gently; heavy leaf shedding.
 * - <= 0f (`isTreeDead = true`): Entire tree turns dry grayish-brown, final leaf burst falls, wind stops,
 *   new letter/number drops pause, and all predators/pests scatter away.
 */
enum class EcosystemCreatureKind(
    val minLevel: Int,
    val titleVi: String,
    val shooSpeechVi: String,
    val baseSizeDp: Float,
    val isGroundCreature: Boolean,
    val isHarmful: Boolean,
    val attackDamage: Float,
    val attackIntervalSec: Float,
) {
    INCHWORM(
        minLevel = 1,
        titleVi = "Sâu đo",
        shooSpeechVi = "Sâu đo uốn lưng đi mất rồi!",
        baseSizeDp = 50f,
        isGroundCreature = true,
        isHarmful = true,
        attackDamage = 2.0f,
        attackIntervalSec = 2.5f,
    ),
    ANT(
        minLevel = 1,
        titleVi = "Kiến nhỏ",
        shooSpeechVi = "Kiến nhỏ chạy về tổ rồi!",
        baseSizeDp = 44f,
        isGroundCreature = true,
        isHarmful = true,
        attackDamage = 1.5f,
        attackIntervalSec = 3.0f,
    ),
    SNAIL(
        minLevel = 1,
        titleVi = "Ốc sên",
        shooSpeechVi = "Ốc sên rụt vòi bò đi chỗ khác rồi!",
        baseSizeDp = 48f,
        isGroundCreature = true,
        isHarmful = true,
        attackDamage = 1.5f,
        attackIntervalSec = 3.0f,
    ),
    WOODPECKER(
        minLevel = 8,
        titleVi = "Chim gõ kiến",
        shooSpeechVi = "Chim gõ kiến bay đi rồi, thân cây hết đau!",
        baseSizeDp = 62f,
        isGroundCreature = false,
        isHarmful = true,
        attackDamage = 3.5f,
        attackIntervalSec = 1.5f,
    ),
    EAGLE(
        minLevel = 9,
        titleVi = "Đại bàng",
        shooSpeechVi = "Đại bàng sải cánh bay cao lên bầu trời!",
        baseSizeDp = 96f,
        isGroundCreature = false,
        isHarmful = false, // Managed independently by EagleHunterEngine (0 direct tree damage)
        attackDamage = 0f,
        attackIntervalSec = 0f,
    ),
    WILD_BOAR(
        minLevel = 10,
        titleVi = "Lợn rừng",
        shooSpeechVi = "Lợn rừng chạy về rừng rồi, gốc cây an toàn!",
        baseSizeDp = 82f,
        isGroundCreature = true,
        isHarmful = true,
        attackDamage = 5.0f,
        attackIntervalSec = 2.5f,
    ),
    BEAVER(
        minLevel = 10,
        titleVi = "Hải ly",
        shooSpeechVi = "Hải ly thôi gặm thân cây rồi!",
        baseSizeDp = 76f,
        isGroundCreature = true,
        isHarmful = true,
        attackDamage = 4.5f,
        attackIntervalSec = 2.0f,
    ),
    TIGER_LEOPARD(
        minLevel = 10,
        titleVi = "Báo đốm",
        shooSpeechVi = "Bạn báo thôi cào vỏ cây và chạy đi chơi rồi!",
        baseSizeDp = 86f,
        isGroundCreature = true,
        isHarmful = true,
        attackDamage = 7.0f,
        attackIntervalSec = 3.0f,
    ),
    SNAKE(
        minLevel = 10,
        titleVi = "Rắn xanh",
        shooSpeechVi = "Rắn xanh trườn đi rồi, chim sẻ an toàn!",
        baseSizeDp = 64f,
        isGroundCreature = true,
        isHarmful = false, // Hunts sparrow; does NOT damage tree hiddenHealth directly
        attackDamage = 0f,
        attackIntervalSec = 0f,
    ),
    FOREST_BEAR(
        minLevel = 10,
        titleVi = "Gấu rừng",
        shooSpeechVi = "Gấu rừng vẫy tay chào rồi đi tìm mật chỗ khác!",
        baseSizeDp = 104f,
        isGroundCreature = true,
        isHarmful = true,
        attackDamage = 8.0f,
        attackIntervalSec = 3.0f,
    ),
    RHINO(
        minLevel = RhinoBehaviorEngine.UNLOCK_TREE_LEVEL,
        titleVi = "Tê giác",
        shooSpeechVi = "Tê giác quay đầu chạy về rừng rồi, thân cây an toàn!",
        baseSizeDp = 108f,
        isGroundCreature = true,
        isHarmful = true,
        attackDamage = RhinoBehaviorEngine.HORN_RAM_DAMAGE,
        attackIntervalSec = RhinoBehaviorEngine.HORN_RAM_INTERVAL_SEC,
    ),
    GIRAFFE(
        minLevel = 8,
        titleVi = "Hươu cao cổ",
        shooSpeechVi = "Hươu cao cổ gật đầu cảm ơn rồi đi dạo chỗ khác!",
        baseSizeDp = 128f,
        isGroundCreature = true,
        isHarmful = true,
        attackDamage = 6.0f,
        attackIntervalSec = 2.5f,
    ),
    FOREST_ELEPHANT(
        minLevel = 12,
        titleVi = "Voi rừng",
        shooSpeechVi = "Voi rừng dịu lại và đi dạo ra xa rồi!",
        baseSizeDp = 136f,
        isGroundCreature = true,
        isHarmful = false, // Harmful ONLY when agitated by a Beehive (-15f every 4.0s)
        attackDamage = 15.0f,
        attackIntervalSec = 4.0f,
    ),
}

enum class CreatureBehaviorState {
    ROAMING,
    APPROACHING_TREE,
    CLIMBING_TRUNK,
    ATTACKING_TREE,
    COCOONING,
    AGITATED_CHARGE,
    FLEEING,
}

data class EcosystemCreature(
    val uid: Long,
    val kind: EcosystemCreatureKind,
    val depthLane: DepthLane,
    val normX: Float,
    val normY: Float,
    val facingRight: Boolean = true,
    val behavior: CreatureBehaviorState = CreatureBehaviorState.ROAMING,
    val ageSec: Float = 0f,
    val stateTimerSec: Float = 0f,
    val actionTimerSec: Float = kind.attackIntervalSec.takeIf { it > 0f } ?: 2.0f,
    val attackPulse: Float = 0f,
    val isLeftSideOfTree: Boolean = true,
    val isAgitated: Boolean = false,
    val subDepthOffsetY: Float = 0f,
    /** Deep-forest perspective exit progress (`0f` = normal on-meadow, `0f..1f` = retreating into background forest horizon). */
    val forestExitProgress: Float = 0f,
    /** World-space Y captured when the ground creature began retreating into the forest horizon. */
    val forestExitStartY: Float = depthLane.groundY,
    /** True when this animal is a harmless playful visitor passing across Lv 9..16 Gentle Mode grass numbers. */
    val isPlayfulMeadowPasser: Boolean = false,
) {
    val isActivelyDamagingTree: Boolean
        get() = when {
            isPlayfulMeadowPasser -> false
            behavior == CreatureBehaviorState.FLEEING || behavior == CreatureBehaviorState.COCOONING -> false
            kind == EcosystemCreatureKind.SNAKE || kind == EcosystemCreatureKind.EAGLE -> false
            kind == EcosystemCreatureKind.ANT -> false // Ants burrow into roots to build Ant Nest instead of standing still
            kind == EcosystemCreatureKind.FOREST_ELEPHANT -> isAgitated
            kind == EcosystemCreatureKind.RHINO -> RhinoBehaviorEngine.HORN_RAM_ATTACK_ENABLED &&
                behavior == CreatureBehaviorState.ATTACKING_TREE &&
                kind.attackDamage > 0f
            else -> behavior == CreatureBehaviorState.ATTACKING_TREE && kind.attackDamage > 0f
        }
}

enum class TreeNestKind(
    val minLevel: Int,
    val titleVi: String,
    val clearSpeechVi: String,
    val directDamage: Float,
    val damageIntervalSec: Float,
) {
    BUTTERFLY_EGGS(
        minLevel = 1,
        titleVi = "Trứng bướm",
        clearSpeechVi = "Bé đã dọn sạch trứng sâu trên lá!",
        directDamage = 0f,
        damageIntervalSec = 0f,
    ),
    ANT_NEST(
        minLevel = 10,
        titleVi = "Tổ kiến",
        clearSpeechVi = "Đã dọn sạch tổ kiến trên thân cây!",
        directDamage = 0f, // Summons woodpeckers; no direct hiddenHealth damage
        damageIntervalSec = 0f,
    ),
    BEEHIVE(
        minLevel = 10,
        titleVi = "Tổ ong",
        clearSpeechVi = "Đã gỡ tổ ong! Rừng cây lại yên bình rồi!",
        directDamage = 1.0f,
        damageIntervalSec = 4.0f,
    ),
}

data class TreeNest(
    val uid: Long,
    val kind: TreeNestKind,
    val normX: Float,
    val normY: Float,
    val ageSec: Float = 0f,
    val actionTimerSec: Float = when (kind) {
        TreeNestKind.BEEHIVE -> kind.damageIntervalSec
        TreeNestKind.ANT_NEST -> 5.5f
        TreeNestKind.BUTTERFLY_EGGS -> 6.0f
    },
    /** Growth tier for [TreeNestKind.BEEHIVE] (`1..3`: Cấp 1, Cấp 2, Cấp 3); remains `1` for other nest types. */
    val level: Int = 1,
    /** Accumulated tree-size-weighted growth seconds for [TreeNestKind.BEEHIVE]. */
    val growthSec: Float = 0f,
)

enum class SparrowPhase {
    FLYING_IN,
    PERCHED,
    SCARED_AWAY,
    LEAVING_HAPPY,
}

data class RewardSparrowState(
    val uid: Long,
    val normX: Float,
    val normY: Float,
    val targetX: Float,
    val targetY: Float,
    val facingRight: Boolean = true,
    val phase: SparrowPhase = SparrowPhase.FLYING_IN,
    val perchRemainingSec: Float = 12.5f,
    val hasDroppedReward: Boolean = false,
    val isGroundPerchedBehindTree: Boolean = false,
    val subDepthOffsetY: Float = 0f,
    val perchedMushroomId: String? = null,
    val jumpPlayback: BirdJumpPlaybackState = BirdJumpPlaybackState(),
    val hopStartX: Float = targetX,
    val hopStartY: Float = targetY,
    val hopTargetX: Float = targetX,
    val hopTargetY: Float = targetY,
    val hopAltitudeNormY: Float = 0f,
    val hopPauseRemainingSec: Float = 0.85f,
    val hopBurstLoopsRemaining: Int = 0,
    val hopPreferredDir: Int = if (facingRight) 1 else -1,
)

enum class TreeHealthBand {
    HEALTHY_GREEN,         // 100f .. 70f
    LIGHT_YELLOW_WILT,     // 69f .. 35f
    DEEP_BROWN_WILT,       // 34f .. 1f
    DEAD_DRY,              // <= 0f
}

data class EcosystemState(
    val creatures: List<EcosystemCreature> = emptyList(),
    val nests: List<TreeNest> = emptyList(),
    val sparrow: RewardSparrowState? = null,
    val hiddenHealth: Float = EcosystemEngine.MAX_HIDDEN_HEALTH,
    val groundSpawnCooldownSec: Float = 3.5f,
    val eggSpawnCooldownSec: Float = 8.5f,
    val sparrowCooldownSec: Float = 7.0f,
    val woodpeckerCooldownSec: Float = 5.0f,
    val eagleCooldownSec: Float = 6.0f,
    val trunkBeastCooldownSec: Float = 6.5f,
    val snakeCooldownSec: Float = 5.5f,
    val bearCooldownSec: Float = 8.0f,
    val giraffeCooldownSec: Float = 7.0f,
    val elephantCooldownSec: Float = 8.0f,
    val rhinoCooldownSec: Float = 7.5f,
    val beeGatheringSec: Float = 0f,
    val lodBeeAppearanceCount: Int = 0,
    val countedLodBeeUids: Set<Long> = emptySet(),
    val antLingerSec: Float = 0f,
    val burrowedAntCount: Int = 0,
    val greenWoodpeckerBlockToggle: Boolean = false,
    val greenWoodpeckerPeckPulse: Float = 0f,
    val yellowLeafCooldownSec: Float = 1.2f,
    val sequentialSpawnGapSec: Float = 0f,
    val gentlePlayfulNudgeCooldownSec: Float = 5.5f,
) {
    /** Normalized vitality `0f..1f` derived strictly from `hiddenHealth`. */
    val treeVitality: Float
        get() = (hiddenHealth / EcosystemEngine.MAX_HIDDEN_HEALTH).coerceIn(0f, 1f)

    val isTreeDead: Boolean
        get() = hiddenHealth <= 0f

    val healthBand: TreeHealthBand
        get() = EcosystemEngine.healthBandFor(hiddenHealth)
}

data class EcosystemStepResult(
    val state: EcosystemState,
    val spawnedYellowLeaves: List<FallingLeaf> = emptyList(),
    val spawnedRewardSeedAt: Pair<Float, Float>? = null,
    val sparrowScaredAway: Boolean = false,
    val triggerTreeShake: Boolean = false,
    val playWoodpeckerKnock: Boolean = false,
    val playHeavyImpact: Boolean = false,
    val hatchedCaterpillarAt: Pair<Float, Float>? = null,
    val hatchedButterfliesAt: List<Pair<Float, Float>> = emptyList(),
    val antBurrowedAt: List<Pair<Float, Float>> = emptyList(),
    val speechHint: String? = null,
    val damageDealtThisStep: Float = 0f,
    val sparrowLandedOnMushroomId: String? = null,
    val treeDiedThisStep: Boolean = false,
)

data class EcosystemTapResult(
    val state: EcosystemState,
    val handled: Boolean,
    val speechText: String? = null,
    val spawnedRewardSeedAt: Pair<Float, Float>? = null,
    val shooedCreaturePos: Pair<Float, Float>? = null,
    val shooedKind: EcosystemCreatureKind? = null,
    val isGiraffeCanopyPlayfulTap: Boolean = false,
)

object EcosystemEngine {

    const val MAX_HIDDEN_HEALTH = 100f
    const val MIN_HIDDEN_HEALTH = 0f

    /** Passive heal when no harmful creature/beehive/bug is attacking the tree. */
    const val PASSIVE_HEAL_PER_SEC = 1.5f

    /** Instant heal when feeding a valid Number, Letter, Seed, or NumberBag into the tree mouth. */
    const val FEED_HEAL_AMOUNT = 10.0f

    /** Trunk caterpillars & perched beetles/bugs attack cadence & damage. */
    const val BEETLE_CATERPILLAR_DAMAGE = 2.0f
    const val BEETLE_CATERPILLAR_INTERVAL_SEC = 2.5f

    /** Unified caterpillar canopy crawl duration before cocooning, and cocoon duration before hatching into Butterfly. */
    const val CATERPILLAR_CANOPY_BEFORE_COCOON_SEC = 5.0f
    const val CATERPILLAR_COCOON_HATCH_SEC = 20.0f

    /** Ants burrowing into the tree base accumulate to 5 to create an Ant Nest. */
    const val ANTS_REQUIRED_FOR_NEST = 5

    /** Throttled max simultaneous non-insect animals at LOD zoom (cameraZoom <= 1.20f) so grass numbers don't flood. */
    const val MAX_NON_INSECT_ANIMALS_AT_LOD_ZOOM = 2

    const val GENTLE_CREATURE_SPEED_MULTIPLIER = 0.68f
    const val GENTLE_EAGLE_SWOOP_SPEED_MULTIPLIER = 0.60f
    const val GENTLE_EAGLE_WINDUP_SEC = 1.15f
    const val GENTLE_MAX_ACTIVE_CREATURES = 2
    const val GENTLE_SPAWN_GAP_MIN_SEC = 7.0f
    const val GENTLE_SPAWN_GAP_MAX_SEC = 11.0f
    const val GENTLE_ATTACK_INTERVAL_MULTIPLIER = 2.0f

    const val ANT_NEST_FORM_SEC = 10.0f
    const val BEEHIVE_FORM_SEC = 11.0f
    const val EGG_HATCH_SEC = 14.0f

    /** Beehive 3-tier leveling (Cấp 1..3) & LOD-bee spawning constants. */
    const val BEEHIVE_MIN_LEVEL = 1
    const val BEEHIVE_MAX_LEVEL = 3
    const val BEEHIVE_BASE_SEC_PER_LEVEL = 26.0f
    const val BEEHIVE_LOD_BEES_PER_SPAWN = 3
    const val MAX_ACTIVE_BEEHIVES = 4
    private const val MAX_TRACKED_LOD_BEE_UIDS = 128

    private const val TIMER_EPS = 0.0005f

    data class GentleNumberDistractionResult(
        val ecosystem: EcosystemState,
        val tokens: List<DroppedToken>,
        val nudgedTokenUid: Long? = null,
        val visitorSpawned: Boolean = false,
    )

    /** Small ground pests that must never drop numbers on shoo and must only enter the frame strictly one at a time. */
    val SMALL_GROUND_PEST_KINDS: Set<EcosystemCreatureKind> = setOf(
        EcosystemCreatureKind.INCHWORM,
        EcosystemCreatureKind.ANT,
        EcosystemCreatureKind.SNAIL,
    )

    fun isNonInsectThreat(kind: EcosystemCreatureKind): Boolean = when (kind) {
        EcosystemCreatureKind.WOODPECKER,
        EcosystemCreatureKind.WILD_BOAR,
        EcosystemCreatureKind.BEAVER,
        EcosystemCreatureKind.TIGER_LEOPARD,
        EcosystemCreatureKind.SNAKE,
        EcosystemCreatureKind.FOREST_BEAR,
        EcosystemCreatureKind.GIRAFFE,
        EcosystemCreatureKind.FOREST_ELEPHANT,
        EcosystemCreatureKind.RHINO,
        -> true
        else -> false
    }

    /**
     * Only larger animals/birds drop a Number Token when shooed away.
     * Inchworm (sâu), Ant (kiến), Snail (ốc sên), and Eagle (diều hâu) NEVER generate numbers on shoo.
     */
    fun dropsNumberWhenShooed(kind: EcosystemCreatureKind): Boolean = when (kind) {
        EcosystemCreatureKind.INCHWORM,
        EcosystemCreatureKind.ANT,
        EcosystemCreatureKind.SNAIL,
        EcosystemCreatureKind.EAGLE,
        -> false
        EcosystemCreatureKind.WOODPECKER,
        EcosystemCreatureKind.WILD_BOAR,
        EcosystemCreatureKind.BEAVER,
        EcosystemCreatureKind.TIGER_LEOPARD,
        EcosystemCreatureKind.SNAKE,
        EcosystemCreatureKind.FOREST_BEAR,
        EcosystemCreatureKind.GIRAFFE,
        EcosystemCreatureKind.FOREST_ELEPHANT,
        EcosystemCreatureKind.RHINO,
        -> true
    }

    /** Night Owl only perches in the tree crown at Level 7 and above. */
    fun isNightOwlUnlockedForLevel(treeLevel: Int): Boolean = treeLevel >= 7

    fun healthBandFor(hiddenHealth: Float): TreeHealthBand = when {
        hiddenHealth <= 0f -> TreeHealthBand.DEAD_DRY
        hiddenHealth < 35f -> TreeHealthBand.DEEP_BROWN_WILT
        hiddenHealth < 70f -> TreeHealthBand.LIGHT_YELLOW_WILT
        else -> TreeHealthBand.HEALTHY_GREEN
    }

    /** Rare bear chance in Branch 3B (Lv 10..11) vs frequent in Ancient/Giant (Lv 12..16) when Beehive is present. */
    fun bearSpawnProbability(treeLevel: Int): Float = when {
        treeLevel < 10 -> 0f
        treeLevel <= 11 -> 0.18f
        else -> 0.62f
    }

    /** Honey Bee unlocks together with Beehive in Branch 3B (Lv 10..11, zoom = 1.2f) and above. */
    fun isHoneyBeeUnlockedForLevel(treeLevel: Int): Boolean = treeLevel >= 10

    fun isKindUnlockedForLevel(kind: EcosystemCreatureKind, treeLevel: Int): Boolean =
        treeLevel >= kind.minLevel

    fun isNestUnlockedForLevel(kind: TreeNestKind, treeLevel: Int): Boolean =
        treeLevel >= kind.minLevel

    fun hasActiveAntNest(state: EcosystemState): Boolean =
        state.nests.any { it.kind == TreeNestKind.ANT_NEST }

    fun hasActiveBeehive(state: EcosystemState): Boolean =
        state.nests.any { it.kind == TreeNestKind.BEEHIVE }

    /**
     * Growth speed multiplier for beehives based on the Knowledge Tree's current size (`treeLevel`
     * and world height fraction). Larger / higher-level trees grow beehives strictly faster.
     */
    fun beehiveGrowthRateMultiplier(treeLevel: Int): Float {
        val clamped = treeLevel.coerceIn(TreeGeometryHelper.MIN_TREE_LEVEL, TreeGeometryHelper.MAX_TREE_LEVEL)
        val heightFrac = TreeGeometryHelper.worldHeightFraction(clamped)
        val levelNorm = (clamped - TreeGeometryHelper.MIN_TREE_LEVEL).toFloat() /
            (TreeGeometryHelper.MAX_TREE_LEVEL - TreeGeometryHelper.MIN_TREE_LEVEL).toFloat()
        val giantBoost = levelNorm * levelNorm * 1.45f
        return 0.35f + heightFrac * 0.45f + levelNorm * 0.20f + giantBoost
    }

    /** Discrete beehive level (`1..BEEHIVE_MAX_LEVEL`) derived from accumulated weighted growth seconds. */
    fun beehiveLevelForGrowth(growthSec: Float): Int {
        if (growthSec <= 0f) return BEEHIVE_MIN_LEVEL
        return (BEEHIVE_MIN_LEVEL + (growthSec / BEEHIVE_BASE_SEC_PER_LEVEL).toInt())
            .coerceIn(BEEHIVE_MIN_LEVEL, BEEHIVE_MAX_LEVEL)
    }

    /** Smooth continuous beehive tier (`1.0f..BEEHIVE_MAX_LEVEL.toFloat()`) so hives visibly swell over time. */
    fun beehiveContinuousLevel(nest: TreeNest): Float {
        if (nest.kind != TreeNestKind.BEEHIVE) return 1f
        val fromGrowth = (BEEHIVE_MIN_LEVEL.toFloat() + nest.growthSec.coerceAtLeast(0f) / BEEHIVE_BASE_SEC_PER_LEVEL)
            .coerceIn(BEEHIVE_MIN_LEVEL.toFloat(), BEEHIVE_MAX_LEVEL.toFloat())
        return maxOf(fromGrowth, nest.level.coerceIn(BEEHIVE_MIN_LEVEL, BEEHIVE_MAX_LEVEL).toFloat())
    }

    /**
     * Visual size multiplier for a hanging or fallen 3-tier beehive:
     * - Cấp 1 (small pale-gold hive): `0.78f`
     * - Cấp 2 (medium golden hive): `~1.30f`
     * - Cấp 3 (large dripping honey hive): `1.82f`
     */
    fun beehiveVisualScale(nest: TreeNest): Float {
        if (nest.kind != TreeNestKind.BEEHIVE) return 1f
        val contLevel = beehiveContinuousLevel(nest)
        val progress = ((contLevel - BEEHIVE_MIN_LEVEL) / (BEEHIVE_MAX_LEVEL - BEEHIVE_MIN_LEVEL).toFloat())
            .coerceIn(0f, 1f)
        return 0.78f + progress * 1.04f
    }

    /** Direct damage per interval scales gently with beehive level (Cấp 1 = 1.0f, Cấp 2 = 1.75f, Cấp 3 = 2.5f). */
    fun beehiveDirectDamageForLevel(level: Int): Float {
        val clamped = level.coerceIn(BEEHIVE_MIN_LEVEL, BEEHIVE_MAX_LEVEL)
        return TreeNestKind.BEEHIVE.directDamage + (clamped - 1) * 0.75f
    }

    fun beehiveLevelTitleVi(level: Int): String =
        "Tổ ong cấp ${level.coerceIn(BEEHIVE_MIN_LEVEL, BEEHIVE_MAX_LEVEL)}"

    /** Picks a well-spaced branch anchor inside the tree canopy for a newly spawned beehive. */
    fun pickBeehiveBranchAnchor(
        existingBeehives: List<TreeNest>,
        canopyY: Float,
        canopyRx: Float,
        canopyRy: Float,
        crownY: Float,
        random: Random = Random.Default,
    ): Pair<Float, Float> {
        val lowerBranchY = (crownY + 0.015f).coerceAtMost(0.64f)
        val upperBranchY = (canopyY + canopyRy * 0.10f).coerceAtMost(lowerBranchY - 0.045f)
        val candidates = listOf(
            (TreeGeometryHelper.TREE_CENTER_X + canopyRx * 0.62f).coerceIn(0.26f, 0.74f) to lowerBranchY,
            (TreeGeometryHelper.TREE_CENTER_X - canopyRx * 0.62f).coerceIn(0.26f, 0.74f) to lowerBranchY,
            (TreeGeometryHelper.TREE_CENTER_X + canopyRx * 0.44f).coerceIn(0.28f, 0.72f) to upperBranchY,
            (TreeGeometryHelper.TREE_CENTER_X - canopyRx * 0.44f).coerceIn(0.28f, 0.72f) to upperBranchY,
        )
        if (existingBeehives.isEmpty()) {
            return candidates[if (random.nextBoolean()) 0 else 1]
        }
        return candidates.maxByOrNull { (cx, cy) ->
            existingBeehives.minOf { h -> hypot(cx - h.normX, cy - h.normY) }
        } ?: candidates.first()
    }

    fun hasAnyActiveAttacker(
        state: EcosystemState,
        hasExternalAttackers: Boolean = false,
        cameraZoom: Float = 1.6f,
        treeCameraView: TreeCameraView = TreeCameraView.LOWER_ROOT,
    ): Boolean {
        if (hasExternalAttackers) return true
        if (state.nests.any { it.kind.directDamage > 0f }) return true
        return state.creatures.any {
            it.isActivelyDamagingTree && !EntityWorldScaleConfig.shouldUseInsectLod(it.kind, cameraZoom, treeCameraView)
        }
    }

    /** Instant +10f hiddenHealth recovery when feeding numbers, letters, seeds, or reward bags. */
    fun healFromFeeding(
        current: EcosystemState,
        amount: Float = FEED_HEAL_AMOUNT,
    ): EcosystemState {
        if (current.isTreeDead || amount <= 0f) return current
        return current.copy(
            hiddenHealth = (current.hiddenHealth + amount).coerceIn(MIN_HIDDEN_HEALTH, MAX_HIDDEN_HEALTH),
        )
    }

    /** Scatters every active creature & sparrow outward toward screen edges and clears nests. */
    fun scatterAllCreatures(current: EcosystemState): EcosystemState {
        val fleeingCreatures = current.creatures.map { c ->
            c.copy(
                behavior = CreatureBehaviorState.FLEEING,
                facingRight = c.normX >= TreeGeometryHelper.TREE_CENTER_X,
                isAgitated = false,
                attackPulse = 0f,
            )
        }
        val leavingSparrow = current.sparrow?.copy(
            phase = SparrowPhase.LEAVING_HAPPY,
            facingRight = current.sparrow.normX >= TreeGeometryHelper.TREE_CENTER_X,
        )
        return current.copy(
            creatures = fleeingCreatures,
            nests = emptyList(),
            sparrow = leavingSparrow,
            beeGatheringSec = 0f,
            lodBeeAppearanceCount = 0,
            countedLodBeeUids = emptySet(),
            antLingerSec = 0f,
        )
    }

    const val FOREST_EXIT_DURATION_SEC = 1.85f
    const val FOREST_HORIZON_BASE_Y = 0.515f
    const val FOREST_EXIT_MIN_SCALE = 0.26f
    const val FOREST_EXIT_FADE_START_PROGRESS = 0.65f

    fun forestExitScale(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return 1f - (1f - FOREST_EXIT_MIN_SCALE) * p
    }

    fun forestExitAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return if (p <= FOREST_EXIT_FADE_START_PROGRESS) {
            1f
        } else {
            (1f - (p - FOREST_EXIT_FADE_START_PROGRESS) / (1f - FOREST_EXIT_FADE_START_PROGRESS))
                .coerceIn(0f, 1f)
        }
    }

    private fun forestHorizonTargetY(uid: Long): Float =
        FOREST_HORIZON_BASE_Y + (uid % 4L) * 0.008f

    /**
     * Advances ONLY fleeing creatures and departing sparrow while the tree is dead or rebirthing,
     * so scattered wildlife visibly walk/fly cleanly off-screen without spawning new threats.
     */
    fun stepFleeingOnly(
        current: EcosystemState,
        dt: Float,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        activeWorldScale: Float = 1f,
    ): EcosystemState {
        if (dt <= 0f) return current
        val aspectScaleX = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT / aspectRatio.coerceIn(1.2f, 2.5f)
        val boundsX = TreeGeometryHelper.visibleWorldBoundsX(activeWorldScale)
        val visibleTopY = TreeGeometryHelper.visibleWorldTopY(activeWorldScale)
        val minExitX = boundsX.minX - 0.18f
        val maxExitX = boundsX.maxX + 0.18f
        val birdTopExitY = minOf(-0.14f, visibleTopY - 0.18f)

        val nextCreatures = current.creatures.mapNotNull { c ->
            val fleeing = if (c.behavior == CreatureBehaviorState.FLEEING) {
                c
            } else {
                c.copy(
                    behavior = CreatureBehaviorState.FLEEING,
                    facingRight = c.normX >= TreeGeometryHelper.TREE_CENTER_X,
                    isAgitated = false,
                    attackPulse = 0f,
                )
            }
            val speed = fleeSpeedFor(fleeing.kind) * aspectScaleX
            val dir = if (fleeing.facingRight) 1f else -1f
            if (fleeing.kind == EcosystemCreatureKind.WOODPECKER || fleeing.kind == EcosystemCreatureKind.EAGLE) {
                val nx = fleeing.normX + dir * speed * dt
                val ny = fleeing.normY - 0.22f * dt
                if (nx in minExitX..maxExitX && ny > birdTopExitY) {
                    fleeing.copy(normX = nx, normY = ny, ageSec = fleeing.ageSec + dt, attackPulse = 0f)
                } else {
                    null
                }
            } else {
                val isExitingEdge = fleeing.forestExitProgress > 0f ||
                    (dir < 0f && fleeing.normX < 0.08f) ||
                    (dir > 0f && fleeing.normX > 0.92f)
                if (isExitingEdge) {
                    val startY = if (fleeing.forestExitProgress <= 0f) fleeing.normY else fleeing.forestExitStartY
                    val nextProg = (fleeing.forestExitProgress + dt / FOREST_EXIT_DURATION_SEC).coerceIn(0f, 1f)
                    val horizonY = forestHorizonTargetY(fleeing.uid)
                    val nx = fleeing.normX + dir * speed * (1f - 0.45f * nextProg) * dt
                    val ny = startY + (horizonY - startY) * nextProg
                    if (nextProg >= 1f || nx !in minExitX..maxExitX) {
                        null
                    } else {
                        fleeing.copy(
                            normX = nx,
                            normY = ny,
                            ageSec = fleeing.ageSec + dt,
                            attackPulse = 0f,
                            forestExitProgress = nextProg,
                            forestExitStartY = startY,
                        )
                    }
                } else {
                    val nx = fleeing.normX + dir * speed * dt
                    val ny = fleeing.depthLane.groundY
                    if (nx in minExitX..maxExitX) {
                        fleeing.copy(normX = nx, normY = ny, ageSec = fleeing.ageSec + dt, attackPulse = 0f)
                    } else {
                        null
                    }
                }
            }
        }
        val nextSparrow = current.sparrow?.let { sp ->
            val dir = if (sp.facingRight) 1f else -1f
            val nx = sp.normX + dir * 0.56f * aspectScaleX * dt
            val ny = sp.normY - 0.22f * dt
            if (nx < minExitX || nx > maxExitX || ny < birdTopExitY) null else sp.copy(normX = nx, normY = ny)
        }
        return current.copy(
            creatures = nextCreatures,
            nests = emptyList(),
            sparrow = nextSparrow,
        )
    }

    private fun fleeSpeedFor(kind: EcosystemCreatureKind): Float = when (kind) {
        EcosystemCreatureKind.EAGLE -> 0.64f
        EcosystemCreatureKind.WOODPECKER -> 0.58f
        EcosystemCreatureKind.TIGER_LEOPARD -> 0.48f
        EcosystemCreatureKind.WILD_BOAR -> BoarCanvasController.FLEE_RUN_SPEED_NORM_X
        EcosystemCreatureKind.RHINO -> RhinoBehaviorEngine.FLEE_SPEED_NORM_X
        EcosystemCreatureKind.FOREST_ELEPHANT, EcosystemCreatureKind.GIRAFFE, EcosystemCreatureKind.FOREST_BEAR -> 0.36f
        else -> 0.40f
    }

    fun step(
        current: EcosystemState,
        treeLevel: Int,
        treeStage: TreeStage,
        activeBugs: List<ActiveBug>,
        dt: Float,
        isDuelActive: Boolean,
        cameraZoom: Float = TreeGeometryHelper.cameraZoomForLevel(treeLevel),
        treeCameraView: TreeCameraView = TreeCameraView.LOWER_ROOT,
        externalAttackDamage: Float = 0f,
        externalAttackHits: Int = 0,
        hasExternalAttackers: Boolean = false,
        hasTamedGreenWoodpecker: Boolean = false,
        groundNumberCount: Int = 0,
        minHealthFloor: Float = MIN_HIDDEN_HEALTH,
        damageMultiplier: Float = 1.0f,
        maxSimultaneousThreatsLv10Plus: Int = 1,
        maxGroundNumbers: Int = FrogDuelRules.MAX_GROUND_NUMBERS,
        otherAnimals: List<AnimalOccupancy> = emptyList(),
        activeWorldScale: Float = 1f,
        random: Random = Random.Default,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        mushroomPlatforms: List<TreeMushroomPlatform> = emptyList(),
        frogOccupiedMushroomIds: Set<String> = emptySet(),
        nextUid: () -> Long,
        isGentleMode: Boolean = false,
    ): EcosystemStepResult {
        if (dt <= 0f) return EcosystemStepResult(state = current)

        // If tree is already dead, only step fleeing wildlife off-screen and pause all attacks/spawns
        if (current.isTreeDead) {
            return EcosystemStepResult(
                state = stepFleeingOnly(
                    current = current,
                    dt = dt,
                    aspectRatio = aspectRatio,
                    activeWorldScale = activeWorldScale,
                ),
            )
        }

        val boundsX = TreeGeometryHelper.visibleWorldBoundsX(activeWorldScale)
        val visibleTopY = TreeGeometryHelper.visibleWorldTopY(activeWorldScale)
        val minExitX = boundsX.minX - 0.18f
        val maxExitX = boundsX.maxX + 0.18f
        val birdSpawnMargin = if (activeWorldScale < 0.99f) 0.12f else 0.08f
        val groundSpawnMargin = if (activeWorldScale < 0.99f) 0.10f else 0f

        val safeAspect = aspectRatio.coerceIn(1.2f, 2.5f)
        val aspectScaleX = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT / safeAspect
        val insectLodActive = EntityWorldScaleConfig.isInsectLodActive(cameraZoom, treeCameraView)
        val ecoSpeedScale = if (isGentleMode) GENTLE_CREATURE_SPEED_MULTIPLIER else 1.0f
        val eagleSwoopScale = if (isGentleMode) GENTLE_EAGLE_SWOOP_SPEED_MULTIPLIER else 1.0f
        val attackDt = if (isGentleMode) dt / GENTLE_ATTACK_INTERVAL_MULTIPLIER else dt

        val creatures = current.creatures.toMutableList()
        val nests = current.nests.toMutableList()
        var sparrow = current.sparrow
        val spawnedLeaves = mutableListOf<FallingLeaf>()
        val hatchedButterflies = mutableListOf<Pair<Float, Float>>()
        val antBurrowedPositions = mutableListOf<Pair<Float, Float>>()
        var rewardSeedAt: Pair<Float, Float>? = null
        var sparrowScared = false
        var shakeTree = false
        var woodpeckerKnock = false
        var heavyImpact = false
        var hatchedCatAt: Pair<Float, Float>? = null
        var speechHint: String? = null
        var sparrowLandedMushroomId: String? = null

        var nextBurrowedAntCount = current.burrowedAntCount
        var nextGreenWpToggle = current.greenWoodpeckerBlockToggle
        var nextGreenWpPeckPulse = (current.greenWoodpeckerPeckPulse - dt * 3.0f).coerceAtLeast(0f)

        val safeDamageMult = damageMultiplier.coerceIn(0.25f, 3.0f)
        val safeHealthFloor = minHealthFloor.coerceIn(MIN_HIDDEN_HEALTH, MAX_HIDDEN_HEALTH)
        var ecoInternalDamageThisStep = 0f
        val externalDamageThisStep = if (isDuelActive) 0f else externalAttackDamage.coerceAtLeast(0f) * safeDamageMult
        var attackHitVisualEvents = if (isDuelActive) 0 else externalAttackHits.coerceAtLeast(0)
        var heavyHitVisualEvents = 0

        val crownY = TreeGeometryHelper.crownYNorm(treeStage, treeLevel)
        val canopyY = TreeGeometryHelper.canopyCenterYNorm(treeStage, treeLevel)
        val canopyRx = TreeGeometryHelper.canopyRadiusXNorm(treeStage, treeLevel, safeAspect)
        val canopyRy = TreeGeometryHelper.canopyRadiusYNorm(treeStage, treeLevel)
        val trunkHalfW = TreeGeometryHelper.trunkBarkHalfWidthNorm(
            level = treeLevel,
            viewportWidthOverHeight = safeAspect,
            cameraZoom = cameraZoom,
        )
        // Exact visual Bottom-Center anchor of the Knowledge Tree root (0.68f)
        val groundTreeY = TreeGeometryHelper.TREE_GROUND_Y

        val hasAntNest = nests.any { it.kind == TreeNestKind.ANT_NEST }
        val hasBeehive = nests.any { it.kind == TreeNestKind.BEEHIVE }

        // --- 1. Step Reward Sparrow (Lv 1+) ---
        var nextSparrowCd = (current.sparrowCooldownSec - dt).coerceAtLeast(0f)
        val mushroomById = mushroomPlatforms.associateBy { it.id }
        if (sparrow != null) {
            sparrow = when (sparrow.phase) {
                SparrowPhase.FLYING_IN -> {
                    val targetMush = sparrow.perchedMushroomId?.let { mushroomById[it] }
                    val resolvedTargetX = targetMush?.worldNormX ?: sparrow.targetX
                    val resolvedTargetY = targetMush?.worldNormY ?: sparrow.targetY
                    val dx = resolvedTargetX - sparrow.normX
                    val dy = resolvedTargetY - sparrow.normY
                    val dist = hypot(dx, dy)
                    if (dist <= 0.015f) {
                        val mushId = sparrow.perchedMushroomId
                        if (mushId != null) {
                            val mushStillFree = targetMush != null && mushId !in frogOccupiedMushroomIds
                            if (mushStillFree) {
                                sparrowLandedMushroomId = mushId
                                sparrow.copy(
                                    normX = resolvedTargetX,
                                    normY = resolvedTargetY,
                                    targetX = resolvedTargetX,
                                    targetY = resolvedTargetY,
                                    phase = SparrowPhase.PERCHED,
                                    perchRemainingSec = 1.8f + random.nextFloat() * 1.4f,
                                    jumpPlayback = BirdJumpPlaybackState(),
                                    hopStartX = resolvedTargetX,
                                    hopStartY = resolvedTargetY,
                                    hopTargetX = resolvedTargetX,
                                    hopTargetY = resolvedTargetY,
                                    hopAltitudeNormY = 0f,
                                    hopPauseRemainingSec = 1.2f,
                                    hopBurstLoopsRemaining = 0,
                                    hopPreferredDir = if (sparrow.facingRight) 1 else -1,
                                )
                            } else {
                                sparrow.copy(
                                    normX = resolvedTargetX,
                                    normY = resolvedTargetY,
                                    perchedMushroomId = null,
                                    phase = SparrowPhase.LEAVING_HAPPY,
                                    facingRight = resolvedTargetX >= TreeGeometryHelper.TREE_CENTER_X,
                                    jumpPlayback = BirdJumpPlaybackState(),
                                    hopAltitudeNormY = 0f,
                                )
                            }
                        } else {
                            sparrow.copy(
                                normX = resolvedTargetX,
                                normY = resolvedTargetY,
                                targetX = resolvedTargetX,
                                targetY = resolvedTargetY,
                                phase = SparrowPhase.PERCHED,
                                perchRemainingSec = 12.5f,
                                jumpPlayback = BirdJumpPlaybackState(),
                                hopStartX = resolvedTargetX,
                                hopStartY = resolvedTargetY,
                                hopTargetX = resolvedTargetX,
                                hopTargetY = resolvedTargetY,
                                hopAltitudeNormY = 0f,
                                hopPauseRemainingSec = 0.65f + random.nextFloat() * 0.70f,
                                hopBurstLoopsRemaining = 0,
                                hopPreferredDir = if (sparrow.facingRight) 1 else -1,
                            )
                        }
                    } else {
                        val approachBand = 0.095f
                        val easeFactor = if (dist < approachBand) {
                            val remFrac = (dist / approachBand).coerceIn(0.18f, 1f)
                            remFrac * 0.85f + 0.15f
                        } else {
                            1f
                        }
                        val speed = minOf(dist, 0.30f * easeFactor * dt)
                        sparrow.copy(
                            normX = sparrow.normX + (dx / dist) * speed,
                            normY = sparrow.normY + (dy / dist) * speed,
                            targetX = resolvedTargetX,
                            targetY = resolvedTargetY,
                            facingRight = dx >= 0f,
                        )
                    }
                }
                SparrowPhase.PERCHED -> {
                    val mushId = sparrow.perchedMushroomId
                    val mushStillValid = mushId == null || (mushId in mushroomById && mushId !in frogOccupiedMushroomIds)
                    val rem = sparrow.perchRemainingSec - dt
                    if (!mushStillValid || rem <= 0f) {
                        if (!sparrow.hasDroppedReward) {
                            rewardSeedAt = sparrow.normX to sparrow.normY
                        }
                        sparrow.copy(
                            phase = SparrowPhase.LEAVING_HAPPY,
                            hasDroppedReward = true,
                            perchedMushroomId = null,
                            facingRight = sparrow.normX >= 0.50f,
                            jumpPlayback = BirdJumpPlaybackState(),
                            hopAltitudeNormY = 0f,
                        )
                    } else if (mushId != null) {
                        val anchoredMush = mushroomById[mushId]
                        val mx = anchoredMush?.worldNormX ?: sparrow.normX
                        val my = anchoredMush?.worldNormY ?: sparrow.normY
                        sparrow.copy(
                            normX = mx,
                            normY = my,
                            targetX = mx,
                            targetY = my,
                            hopStartX = mx,
                            hopStartY = my,
                            hopTargetX = mx,
                            hopTargetY = my,
                            hopAltitudeNormY = 0f,
                            jumpPlayback = BirdJumpPlaybackState(),
                            perchRemainingSec = rem,
                        )
                    } else {
                        stepPerchedSparrowRandomHops(
                            sparrow = sparrow,
                            remSec = rem,
                            dt = dt,
                            minBoundX = boundsX.minX,
                            maxBoundX = boundsX.maxX,
                            trunkHalfW = trunkHalfW,
                            canopyY = canopyY,
                            canopyRx = canopyRx,
                            canopyRy = canopyRy,
                            otherAnimals = otherAnimals,
                            random = random,
                        )
                    }
                }
                SparrowPhase.SCARED_AWAY, SparrowPhase.LEAVING_HAPPY -> {
                    val dir = if (sparrow.facingRight) 1f else -1f
                    val nx = sparrow.normX + dir * 0.48f * dt
                    val ny = sparrow.normY - 0.18f * dt
                    val upperExitY = minOf(-0.10f, canopyY - canopyRy - 0.25f, visibleTopY - 0.18f)
                    if (nx < minExitX || nx > maxExitX || ny < upperExitY) {
                        nextSparrowCd = 14.0f + random.nextFloat() * 7.0f
                        null
                    } else {
                        sparrow.copy(
                            normX = nx,
                            normY = ny,
                            perchedMushroomId = null,
                            hopAltitudeNormY = 0f,
                        )
                    }
                }
            }
        } else if (!isDuelActive && nextSparrowCd <= 0f) {
            val fromLeft = random.nextBoolean()
            val branchSide = if (random.nextBoolean()) 1f else -1f

            // At Lv 6+, ~35% chance to pick an unoccupied mid/high mushroom shelf for a cozy brief rest (1.8s..3.2s)
            val chosenMushroom: TreeMushroomPlatform? = if (treeLevel >= 6 && mushroomPlatforms.isNotEmpty() && random.nextFloat() < 0.35f) {
                val freeMushrooms = mushroomPlatforms.filter { it.id !in frogOccupiedMushroomIds }
                val midHighMushrooms = freeMushrooms.filter { it.tierIndex >= 1 }
                val pool = if (midHighMushrooms.isNotEmpty()) midHighMushrooms else freeMushrooms
                if (pool.isNotEmpty()) pool[random.nextInt(pool.size)] else null
            } else {
                null
            }

            // Lv 1..3: always ground behind seedling; Lv 4: canopy; Lv 5+: randomized between ground (~42%) and canopy (~58%)
            val perchOnGround = chosenMushroom == null && (
                treeLevel <= 3 || (treeLevel >= 5 && random.nextFloat() < 0.42f)
                )

            val targetX = when {
                chosenMushroom != null -> chosenMushroom.worldNormX
                perchOnGround -> {
                    val farBackAnimals = otherAnimals.filter { it.lane == DepthLane.FAR_BACK }
                    val candidates = if (branchSide < 0f) {
                        listOf(0.28f, 0.22f, 0.34f, 0.72f, 0.78f, 0.66f)
                    } else {
                        listOf(0.72f, 0.78f, 0.66f, 0.28f, 0.22f, 0.34f)
                    }
                    val sparrowHalf = 0.074f * DepthLane.FAR_BACK.depthScale
                    candidates.firstOrNull { cx ->
                        farBackAnimals.none { occ -> abs(cx - occ.normX) < (sparrowHalf + occ.halfWidth) * 0.96f }
                    } ?: candidates.first()
                }
                else -> (TreeGeometryHelper.TREE_CENTER_X + branchSide * canopyRx * 0.58f).coerceIn(0.28f, 0.72f)
            }
            val targetY = when {
                chosenMushroom != null -> chosenMushroom.worldNormY
                perchOnGround -> DepthLane.FAR_BACK.groundY
                else -> (canopyY + canopyRy * 0.12f).coerceAtMost(0.64f)
            }
            sparrow = RewardSparrowState(
                uid = nextUid(),
                normX = if (fromLeft) boundsX.minX - birdSpawnMargin else boundsX.maxX + birdSpawnMargin,
                normY = if (perchOnGround) 0.44f else (targetY - 0.10f),
                targetX = targetX,
                targetY = targetY,
                facingRight = fromLeft,
                phase = SparrowPhase.FLYING_IN,
                perchRemainingSec = if (chosenMushroom != null) 2.4f else 12.5f,
                isGroundPerchedBehindTree = perchOnGround,
                perchedMushroomId = chosenMushroom?.id,
                hopStartX = targetX,
                hopStartY = targetY,
                hopTargetX = targetX,
                hopTargetY = targetY,
                hopPreferredDir = if (fromLeft) 1 else -1,
            )
            nextSparrowCd = 18.0f
        }

        // --- 2. Step Nests (Butterfly Eggs, Ant Nest [0 dmg], Beehive [-1.0f / 4.0s]) ---
        val updatedNests = mutableListOf<TreeNest>()
        var extraWoodpeckerRequested = false
        var spawnedByEggHatch = false
        for (nest in nests) {
            val newAge = nest.ageSec + dt
            when (nest.kind) {
                TreeNestKind.BUTTERFLY_EGGS -> {
                    val smallGroundFree = creatures.none { it.kind in SMALL_GROUND_PEST_KINDS }
                    val gentleSlotFree = !isGentleMode ||
                        (!spawnedByEggHatch &&
                            creatures.count { it.behavior != CreatureBehaviorState.FLEEING } < GENTLE_MAX_ACTIVE_CREATURES &&
                            current.sequentialSpawnGapSec <= 0f)
                    if (newAge >= EGG_HATCH_SEC && !isDuelActive && smallGroundFree && gentleSlotFree) {
                        hatchedCatAt = nest.normX to nest.normY
                        creatures += EcosystemCreature(
                            uid = nextUid(),
                            kind = EcosystemCreatureKind.INCHWORM,
                            depthLane = DepthLane.TREE_LEVEL,
                            normX = nest.normX,
                            normY = nest.normY,
                            facingRight = random.nextBoolean(),
                            behavior = CreatureBehaviorState.ATTACKING_TREE,
                            stateTimerSec = 0f,
                            actionTimerSec = EcosystemCreatureKind.INCHWORM.attackIntervalSec,
                            isLeftSideOfTree = nest.normX < TreeGeometryHelper.TREE_CENTER_X,
                        )
                        spawnedByEggHatch = true
                        speechHint = speechHint ?: "Trứng bướm nở thành sâu đo trên tán lá rồi!"
                    } else {
                        updatedNests += nest.copy(ageSec = newAge)
                    }
                }
                TreeNestKind.ANT_NEST -> {
                    // Ant Nest deals 0 direct damage; only summons Woodpeckers
                    val nextTimer = nest.actionTimerSec - attackDt
                    if (nextTimer <= TIMER_EPS && !isDuelActive) {
                        extraWoodpeckerRequested = true
                        updatedNests += nest.copy(ageSec = newAge, actionTimerSec = 5.5f)
                    } else {
                        updatedNests += nest.copy(ageSec = newAge, actionTimerSec = nextTimer)
                    }
                }
                TreeNestKind.BEEHIVE -> {
                    // Beehive grows continuously over time; larger trees grow beehives faster
                    val growthRate = beehiveGrowthRateMultiplier(treeLevel)
                    val maxGrowthSec = BEEHIVE_BASE_SEC_PER_LEVEL * (BEEHIVE_MAX_LEVEL - BEEHIVE_MIN_LEVEL)
                    val nextGrowthSec = (nest.growthSec + dt * growthRate).coerceAtMost(maxGrowthSec)
                    val nextLevel = maxOf(nest.level, beehiveLevelForGrowth(nextGrowthSec))
                        .coerceIn(BEEHIVE_MIN_LEVEL, BEEHIVE_MAX_LEVEL)
                    if (nextLevel > nest.level && speechHint == null) {
                        speechHint = "Tổ ong đã lớn lên Cấp $nextLevel rồi! Bé chạm gỡ hoặc lắc cây nhé!"
                    }
                    // Beehive deals scaled damage every 4.0s directly (Lv 1 = -1.0f)
                    if (isDuelActive) {
                        updatedNests += nest.copy(
                            ageSec = newAge,
                            level = nextLevel,
                            growthSec = nextGrowthSec,
                        )
                    } else {
                        val nextTimer = nest.actionTimerSec - attackDt
                        if (nextTimer <= TIMER_EPS) {
                            ecoInternalDamageThisStep += beehiveDirectDamageForLevel(nextLevel)
                            attackHitVisualEvents += 1
                            updatedNests += nest.copy(
                                ageSec = newAge,
                                level = nextLevel,
                                growthSec = nextGrowthSec,
                                actionTimerSec = (nextTimer + TreeNestKind.BEEHIVE.damageIntervalSec)
                                    .coerceAtLeast(0.1f),
                            )
                        } else {
                            updatedNests += nest.copy(
                                ageSec = newAge,
                                level = nextLevel,
                                growthSec = nextGrowthSec,
                                actionTimerSec = nextTimer,
                            )
                        }
                    }
                }
            }
        }
        nests.clear()
        nests.addAll(updatedNests)

        // --- 3. Step Existing Creatures & Apply Exact Per-Species Damage Cadences ---
        val steppedCreatures = mutableListOf<EcosystemCreature>()
        var eagleChasedWoodpeckers = false
        for (c in creatures) {
            val newAge = c.ageSec + dt
            val nextPulse = (c.attackPulse - dt * 2.8f).coerceAtLeast(0f)

            if (c.behavior == CreatureBehaviorState.FLEEING) {
                val speed = fleeSpeedFor(c.kind) * aspectScaleX
                val dir = if (c.facingRight) 1f else -1f
                if (c.kind == EcosystemCreatureKind.WOODPECKER || c.kind == EcosystemCreatureKind.EAGLE) {
                    val nx = c.normX + dir * speed * dt
                    val ny = c.normY - 0.18f * dt
                    val upperExitY = minOf(-0.14f, canopyY - canopyRy - 0.25f, visibleTopY - 0.18f)
                    if (nx in minExitX..maxExitX && ny > upperExitY) {
                        steppedCreatures += c.copy(normX = nx, normY = ny, ageSec = newAge, attackPulse = 0f)
                    }
                } else {
                    val needsDropToGround = c.forestExitProgress <= 0f &&
                        c.normY < groundTreeY - 0.005f &&
                        c.depthLane != DepthLane.FAR_BACK
                    val isExitingEdge = !needsDropToGround && (
                        c.forestExitProgress > 0f ||
                            (dir < 0f && c.normX < 0.08f) ||
                            (dir > 0f && c.normX > 0.92f)
                        )
                    if (isExitingEdge) {
                        val startY = if (c.forestExitProgress <= 0f) c.normY else c.forestExitStartY
                        val nextProg = (c.forestExitProgress + dt / FOREST_EXIT_DURATION_SEC).coerceIn(0f, 1f)
                        val horizonY = forestHorizonTargetY(c.uid)
                        val nx = c.normX + dir * speed * (1f - 0.45f * nextProg) * dt
                        val ny = startY + (horizonY - startY) * nextProg
                        if (nextProg < 1f && nx in minExitX..maxExitX) {
                            steppedCreatures += c.copy(
                                normX = nx,
                                normY = ny,
                                ageSec = newAge,
                                attackPulse = 0f,
                                forestExitProgress = nextProg,
                                forestExitStartY = startY,
                            )
                        }
                    } else {
                        val nx = c.normX + dir * speed * dt
                        val ny = if (needsDropToGround) {
                            (c.normY + 0.36f * dt).coerceAtMost(groundTreeY)
                        } else {
                            c.normY
                        }
                        if (nx in minExitX..maxExitX) {
                            steppedCreatures += c.copy(normX = nx, normY = ny, ageSec = newAge, attackPulse = 0f)
                        }
                    }
                }
                continue
            }

            if (c.isPlayfulMeadowPasser) {
                val passerDir = if (c.facingRight) 1f else -1f
                val basePasserSpeed = if (c.kind == EcosystemCreatureKind.WILD_BOAR) {
                    BoarCanvasController.WALK_APPROACH_SPEED_NORM_X
                } else {
                    0.16f
                }
                val passerSpeed = basePasserSpeed * ecoSpeedScale * aspectScaleX
                val nx = c.normX + passerDir * passerSpeed * dt
                if (nx in minExitX..maxExitX) {
                    steppedCreatures += c.copy(
                        normX = nx,
                        normY = c.depthLane.groundY,
                        behavior = CreatureBehaviorState.ROAMING,
                        ageSec = newAge,
                        attackPulse = 0f,
                    )
                }
                continue
            }

            when (c.kind) {
                EcosystemCreatureKind.INCHWORM -> {
                    // Unified Caterpillar lifecycle:
                    // 1. ROAMING/APPROACHING_TREE: crawl from off-screen grass edge inward to tree trunk base
                    // 2. CLIMBING_TRUNK: climb vertically up left/right trunk edge (back facing screen edge)
                    // 3. ATTACKING_TREE: crawl on canopy leaves dealing -2.0f/2.5s (0f when LOD <= 1.2f) for ~5.0s
                    // 4. COCOONING: form silk cocoon on canopy for ~20.0s, then hatch into a normal Butterfly!
                    val sideSign = if (c.isLeftSideOfTree) -1f else 1f
                    val inchwormOffset = trunkContactOffsetNormX(EcosystemCreatureKind.INCHWORM, cameraZoom, safeAspect)
                    val trunkEdgeX = (TreeGeometryHelper.TREE_CENTER_X + sideSign * (trunkHalfW + inchwormOffset)).coerceIn(0.28f, 0.72f)
                    when (c.behavior) {
                        CreatureBehaviorState.ROAMING, CreatureBehaviorState.APPROACHING_TREE -> {
                            val dx = trunkEdgeX - c.normX
                            if (abs(dx) <= 0.022f) {
                                steppedCreatures += c.copy(
                                    normX = trunkEdgeX,
                                    normY = groundTreeY,
                                    depthLane = DepthLane.TREE_LEVEL,
                                    facingRight = c.isLeftSideOfTree,
                                    behavior = CreatureBehaviorState.CLIMBING_TRUNK,
                                    ageSec = newAge,
                                    stateTimerSec = 0f,
                                    attackPulse = 0f,
                                )
                            } else {
                                val dir = if (dx >= 0f) 1f else -1f
                                val crawlSpeedX = 0.052f * ecoSpeedScale * aspectScaleX
                                val nx = (c.normX + dir * crawlSpeedX * dt).coerceIn(-0.08f, 1.08f)
                                val ny = convergeYTowardTarget(
                                    currentY = c.normY,
                                    targetY = groundTreeY,
                                    remainingAbsDx = abs(dx),
                                    speedX = crawlSpeedX,
                                    dt = dt,
                                )
                                steppedCreatures += c.copy(
                                    normX = nx,
                                    normY = ny,
                                    facingRight = dx >= 0f,
                                    behavior = CreatureBehaviorState.ROAMING,
                                    ageSec = newAge,
                                    stateTimerSec = 0f,
                                    attackPulse = 0f,
                                )
                            }
                        }

                        CreatureBehaviorState.CLIMBING_TRUNK -> {
                            // Climb vertically along trunk edge up into the real canopy (supports worldNormY < 0f on Lv 8-16)
                            val canopyTargetY = (crownY + 0.01f).coerceAtMost(groundTreeY - 0.05f)
                            val climbSpeedY = (if (TreeGeometryHelper.isTwoViewLevel(treeLevel)) 0.115f else 0.068f) * ecoSpeedScale
                            val ny = c.normY - climbSpeedY * dt
                            if (ny <= canopyTargetY) {
                                val minEntryY = canopyY - canopyRy * 0.45f
                                val maxEntryY = maxOf(minEntryY + 0.04f, crownY)
                                val canopyEntryY = (canopyY + (random.nextFloat() - 0.5f) * canopyRy * 0.35f)
                                    .safeCoerceIn(minEntryY, maxEntryY)
                                steppedCreatures += c.copy(
                                    normX = trunkEdgeX,
                                    normY = canopyEntryY,
                                    depthLane = DepthLane.TREE_LEVEL,
                                    facingRight = c.isLeftSideOfTree,
                                    behavior = CreatureBehaviorState.ATTACKING_TREE,
                                    ageSec = newAge,
                                    stateTimerSec = 0f,
                                    actionTimerSec = EcosystemCreatureKind.INCHWORM.attackIntervalSec,
                                    attackPulse = 0f,
                                )
                            } else {
                                steppedCreatures += c.copy(
                                    normX = trunkEdgeX,
                                    normY = ny,
                                    depthLane = DepthLane.TREE_LEVEL,
                                    facingRight = c.isLeftSideOfTree,
                                    behavior = CreatureBehaviorState.CLIMBING_TRUNK,
                                    ageSec = newAge,
                                    attackPulse = 0f,
                                )
                            }
                        }

                        CreatureBehaviorState.ATTACKING_TREE -> {
                            // Crawl on canopy leaves and deal damage (-2.0f / 2.5s, doubled interval in Gentle) for 5s before cocooning
                            val nextCanopySec = if (isDuelActive) c.stateTimerSec else c.stateTimerSec + dt
                            val minCanopyX = (TreeGeometryHelper.TREE_CENTER_X - canopyRx * 0.68f).coerceAtLeast(0.26f)
                            val maxCanopyX = (TreeGeometryHelper.TREE_CENTER_X + canopyRx * 0.68f).coerceAtMost(0.74f)
                            var crawlRight = c.facingRight
                            var nx = c.normX + (if (crawlRight) 1f else -1f) * 0.036f * ecoSpeedScale * dt
                            if (nx <= minCanopyX) {
                                nx = minCanopyX
                                crawlRight = true
                            } else if (nx >= maxCanopyX) {
                                nx = maxCanopyX
                                crawlRight = false
                            }
                            val minCrawlY = canopyY - canopyRy * 0.55f
                            val maxCrawlY = maxOf(minCrawlY + 0.04f, crownY)
                            val clampedY = c.normY.safeCoerceIn(minCrawlY, maxCrawlY)

                            val timer = if (insectLodActive) {
                                EcosystemCreatureKind.INCHWORM.attackIntervalSec
                            } else if (isDuelActive) {
                                c.actionTimerSec
                            } else {
                                c.actionTimerSec - attackDt
                            }
                            var nextActionTimer = timer
                            var pulse = if (insectLodActive) 0f else nextPulse
                            if (!insectLodActive && !isDuelActive && timer <= TIMER_EPS) {
                                ecoInternalDamageThisStep += EcosystemCreatureKind.INCHWORM.attackDamage
                                attackHitVisualEvents += 1
                                nextActionTimer = (timer + EcosystemCreatureKind.INCHWORM.attackIntervalSec).coerceAtLeast(0.1f)
                                pulse = 1f
                            }

                            if (!isDuelActive && nextCanopySec >= CATERPILLAR_CANOPY_BEFORE_COCOON_SEC) {
                                steppedCreatures += c.copy(
                                    normX = nx,
                                    normY = clampedY,
                                    depthLane = DepthLane.TREE_LEVEL,
                                    facingRight = crawlRight,
                                    behavior = CreatureBehaviorState.COCOONING,
                                    ageSec = newAge,
                                    stateTimerSec = 0f,
                                    actionTimerSec = EcosystemCreatureKind.INCHWORM.attackIntervalSec,
                                    attackPulse = 0f,
                                )
                            } else {
                                steppedCreatures += c.copy(
                                    normX = nx,
                                    normY = clampedY,
                                    depthLane = DepthLane.TREE_LEVEL,
                                    facingRight = crawlRight,
                                    behavior = CreatureBehaviorState.ATTACKING_TREE,
                                    ageSec = newAge,
                                    stateTimerSec = nextCanopySec,
                                    actionTimerSec = nextActionTimer,
                                    attackPulse = pulse,
                                )
                            }
                        }

                        CreatureBehaviorState.COCOONING -> {
                            // Silk cocoon hangs safely on canopy for 20s, then hatches into a normal Butterfly!
                            val nextCocoonSec = if (isDuelActive) c.stateTimerSec else c.stateTimerSec + dt
                            if (!isDuelActive && nextCocoonSec >= CATERPILLAR_COCOON_HATCH_SEC) {
                                hatchedButterflies += (c.normX to c.normY)
                                speechHint = speechHint ?: "Kén sâu đã nở thành bạn bướm xinh bay lên rồi!"
                            } else {
                                steppedCreatures += c.copy(
                                    depthLane = DepthLane.TREE_LEVEL,
                                    behavior = CreatureBehaviorState.COCOONING,
                                    ageSec = newAge,
                                    stateTimerSec = nextCocoonSec,
                                    attackPulse = 0f,
                                )
                            }
                        }

                        else -> Unit
                    }
                }

                EcosystemCreatureKind.ANT -> {
                    // Ants march all the way to the tree trunk base:
                    // - If Tamed Green Woodpecker guards the base, it intercepts exactly 50% of ants!
                    // - Otherwise ant disappears into the roots with brown digging pixels and counts toward 5-ant Ant Nest!
                    val distToTrunk = abs(c.normX - TreeGeometryHelper.TREE_CENTER_X)
                    val antReachX = trunkHalfW + trunkContactOffsetNormX(EcosystemCreatureKind.ANT, cameraZoom, safeAspect)
                    if (distToTrunk <= antReachX) {
                        val blockedByGreenWoodpecker = if (hasTamedGreenWoodpecker) {
                            nextGreenWpToggle = !nextGreenWpToggle
                            nextGreenWpToggle
                        } else {
                            false
                        }
                        if (blockedByGreenWoodpecker) {
                            nextGreenWpPeckPulse = 1f
                            woodpeckerKnock = true
                        } else {
                            val burrowX = (TreeGeometryHelper.TREE_CENTER_X + (if (c.normX < TreeGeometryHelper.TREE_CENTER_X) -1f else 1f) * (trunkHalfW * 0.85f))
                                .coerceIn(0.32f, 0.68f)
                            antBurrowedPositions += (burrowX to groundTreeY)
                            nextBurrowedAntCount += 1
                            if (nextBurrowedAntCount >= ANTS_REQUIRED_FOR_NEST) {
                                nextBurrowedAntCount = 0
                                if (isNestUnlockedForLevel(TreeNestKind.ANT_NEST, treeLevel) &&
                                    nests.none { it.kind == TreeNestKind.ANT_NEST }
                                ) {
                                    nests += TreeNest(
                                        uid = nextUid(),
                                        kind = TreeNestKind.ANT_NEST,
                                        normX = TreeGeometryHelper.TREE_CENTER_X + (if (random.nextBoolean()) -1f else 1f) * (trunkHalfW * 0.85f),
                                        normY = (TreeGeometryHelper.TREE_GROUND_Y - TreeGeometryHelper.trunkHeightNorm(treeStage, treeLevel) * 0.48f)
                                            .safeCoerceIn(crownY + 0.04f, TreeGeometryHelper.TREE_GROUND_Y - 0.08f),
                                        actionTimerSec = 1.5f,
                                    )
                                    speechHint = speechHint ?: "Đàn kiến đã đào hang tích đủ 5 con và tạo thành tổ kiến trên thân cây rồi!"
                                }
                            }
                        }
                        // Ant disappears upon reaching trunk base (either blocked or burrowed)
                    } else {
                        val dx = TreeGeometryHelper.TREE_CENTER_X - c.normX
                        val dir = if (dx >= 0f) 1f else -1f
                        val antSpeedX = 0.072f * ecoSpeedScale * aspectScaleX
                        val nx = (c.normX + dir * antSpeedX * dt).coerceIn(-0.08f, 1.08f)
                        val remainingToRootX = (abs(dx) - antReachX).coerceAtLeast(0.005f)
                        val ny = convergeYTowardTarget(
                            currentY = c.normY,
                            targetY = groundTreeY,
                            remainingAbsDx = remainingToRootX,
                            speedX = antSpeedX,
                            dt = dt,
                        )
                        steppedCreatures += c.copy(
                            normX = nx,
                            normY = ny,
                            facingRight = dx >= 0f,
                            behavior = CreatureBehaviorState.ROAMING,
                            ageSec = newAge,
                            attackPulse = 0f,
                        )
                    }
                }

                EcosystemCreatureKind.SNAIL -> {
                    val rootZoneHalfW = trunkHalfW + trunkContactOffsetNormX(EcosystemCreatureKind.SNAIL, cameraZoom, safeAspect)
                    val inRootZone = abs(c.normX - TreeGeometryHelper.TREE_CENTER_X) <= rootZoneHalfW
                    if (c.behavior == CreatureBehaviorState.ATTACKING_TREE || inRootZone) {
                        val facingTree = c.normX < TreeGeometryHelper.TREE_CENTER_X
                        val enteredJustNow = c.behavior != CreatureBehaviorState.ATTACKING_TREE
                        val settledY = if (abs(c.normY - groundTreeY) <= 0.004f) {
                            groundTreeY
                        } else {
                            c.normY + (groundTreeY - c.normY).safeCoerceIn(-0.18f * dt, 0.18f * dt)
                        }
                        val timer = if (enteredJustNow || insectLodActive) {
                            c.kind.attackIntervalSec
                        } else if (isDuelActive) {
                            c.actionTimerSec
                        } else {
                            c.actionTimerSec - attackDt
                        }
                        if (!insectLodActive && !enteredJustNow && !isDuelActive && timer <= TIMER_EPS) {
                            ecoInternalDamageThisStep += c.kind.attackDamage
                            attackHitVisualEvents += 1
                            steppedCreatures += c.copy(
                                normY = settledY,
                                facingRight = facingTree,
                                behavior = CreatureBehaviorState.ATTACKING_TREE,
                                ageSec = newAge,
                                actionTimerSec = (timer + c.kind.attackIntervalSec).coerceAtLeast(0.1f),
                                attackPulse = 1f,
                            )
                        } else {
                            steppedCreatures += c.copy(
                                normY = settledY,
                                facingRight = facingTree,
                                behavior = CreatureBehaviorState.ATTACKING_TREE,
                                ageSec = newAge,
                                actionTimerSec = timer,
                                attackPulse = if (insectLodActive) 0f else nextPulse,
                            )
                        }
                    } else {
                        val dx = TreeGeometryHelper.TREE_CENTER_X - c.normX
                        val dir = if (dx >= 0f) 1f else -1f
                        val snailSpeedX = 0.028f * ecoSpeedScale * aspectScaleX
                        val nx = (c.normX + dir * snailSpeedX * dt).coerceIn(-0.08f, 1.08f)
                        val remainingToRootX = (abs(dx) - rootZoneHalfW).coerceAtLeast(0.005f)
                        val ny = convergeYTowardTarget(
                            currentY = c.normY,
                            targetY = groundTreeY,
                            remainingAbsDx = remainingToRootX,
                            speedX = snailSpeedX,
                            dt = dt,
                        )
                        steppedCreatures += c.copy(
                            normX = nx,
                            normY = ny,
                            facingRight = dx >= 0f,
                            behavior = CreatureBehaviorState.ROAMING,
                            ageSec = newAge,
                            actionTimerSec = c.kind.attackIntervalSec,
                            attackPulse = nextPulse,
                        )
                    }
                }

                EcosystemCreatureKind.WOODPECKER -> {
                    // Woodpecker: -3.5f every 1.5s — perched flush on the exact measured bark edge & bare trunk band for every level (7..16)
                    val (targetX, targetY) = TreeGeometryHelper.woodpeckerPerchAnchor(
                        level = treeLevel,
                        isLeftSide = c.isLeftSideOfTree,
                        slotIndex = (c.uid % 3L).toInt(),
                        viewportWidthOverHeight = safeAspect,
                        cameraZoom = cameraZoom,
                    )
                    if (c.behavior == CreatureBehaviorState.APPROACHING_TREE) {
                        val dx = targetX - c.normX
                        val dy = targetY - c.normY
                        val dist = hypot(dx, dy)
                        if (dist <= 0.024f) {
                            woodpeckerKnock = true
                            steppedCreatures += c.copy(
                                normX = targetX,
                                normY = targetY,
                                facingRight = c.isLeftSideOfTree,
                                behavior = CreatureBehaviorState.ATTACKING_TREE,
                                ageSec = newAge,
                                actionTimerSec = EcosystemCreatureKind.WOODPECKER.attackIntervalSec,
                                attackPulse = 1f,
                            )
                        } else {
                            val stepDist = 0.34f * ecoSpeedScale * dt
                            steppedCreatures += c.copy(
                                normX = c.normX + (dx / dist) * stepDist,
                                normY = c.normY + (dy / dist) * stepDist,
                                facingRight = dx >= 0f,
                                ageSec = newAge,
                            )
                        }
                    } else {
                        val timer = if (isDuelActive) c.actionTimerSec else c.actionTimerSec - attackDt
                        if (!isDuelActive && timer <= TIMER_EPS) {
                            woodpeckerKnock = true
                            ecoInternalDamageThisStep += EcosystemCreatureKind.WOODPECKER.attackDamage
                            attackHitVisualEvents += 1
                            steppedCreatures += c.copy(
                                normX = targetX,
                                normY = targetY,
                                facingRight = c.isLeftSideOfTree,
                                ageSec = newAge,
                                actionTimerSec = (timer + EcosystemCreatureKind.WOODPECKER.attackIntervalSec).coerceAtLeast(0.1f),
                                attackPulse = 1f,
                            )
                        } else {
                            steppedCreatures += c.copy(
                                normX = targetX,
                                normY = targetY,
                                facingRight = c.isLeftSideOfTree,
                                ageSec = newAge,
                                actionTimerSec = timer,
                                attackPulse = nextPulse,
                            )
                        }
                    }
                }

                EcosystemCreatureKind.EAGLE -> {
                    // Natural Woodpecker counter (Branch 3A Lv 8+): swoops toward active Woodpecker and scares it away
                    val activeWp = creatures.firstOrNull {
                        it.kind == EcosystemCreatureKind.WOODPECKER && it.behavior != CreatureBehaviorState.FLEEING
                    }
                    if (activeWp != null) {
                        val tx = activeWp.normX
                        val ty = (activeWp.normY - 0.05f).coerceAtLeast(0.14f)
                        val dx = tx - c.normX
                        val dy = ty - c.normY
                        val dist = hypot(dx, dy)
                        if (isGentleMode && c.stateTimerSec < GENTLE_EAGLE_WINDUP_SEC) {
                            // Extra hovering/circling wind-up beat before swooping down in Gentle Mode
                            val hoverDir = if (dx >= 0f) 1f else -1f
                            val nextHoverX = (c.normX + hoverDir * 0.08f * dt).coerceIn(0.10f, 0.90f)
                            val nextHoverY = (c.normY + kotlin.math.sin((newAge * 3.0f).toDouble()).toFloat() * 0.025f * dt)
                                .coerceIn(0.12f, 0.34f)
                            steppedCreatures += c.copy(
                                normX = nextHoverX,
                                normY = nextHoverY,
                                facingRight = dx >= 0f,
                                behavior = CreatureBehaviorState.ROAMING,
                                ageSec = newAge,
                                stateTimerSec = c.stateTimerSec + dt,
                                attackPulse = nextPulse,
                            )
                        } else if (dist <= 0.11f) {
                            eagleChasedWoodpeckers = true
                            speechHint = speechHint ?: EcosystemCreatureKind.EAGLE.shooSpeechVi
                            steppedCreatures += c.copy(
                                normX = c.normX,
                                normY = c.normY,
                                behavior = CreatureBehaviorState.FLEEING,
                                facingRight = dx >= 0f,
                                ageSec = newAge,
                                attackPulse = 1f,
                            )
                        } else {
                            val stepDist = 0.42f * eagleSwoopScale * dt
                            steppedCreatures += c.copy(
                                normX = c.normX + (dx / dist) * stepDist,
                                normY = c.normY + (dy / dist) * stepDist,
                                facingRight = dx >= 0f,
                                behavior = CreatureBehaviorState.APPROACHING_TREE,
                                ageSec = newAge,
                                stateTimerSec = c.stateTimerSec + dt,
                                attackPulse = nextPulse,
                            )
                        }
                    } else {
                        // No active Woodpecker left -> glide gracefully across the upper sky and exit
                        val dir = if (c.facingRight) 1f else -1f
                        val nx = c.normX + dir * 0.26f * ecoSpeedScale * dt
                        val ny = (c.normY - 0.04f * ecoSpeedScale * dt).coerceAtLeast(minOf(0.10f, visibleTopY))
                        if (nx in minExitX..maxExitX && ny > visibleTopY - 0.18f) {
                            steppedCreatures += c.copy(
                                normX = nx,
                                normY = ny,
                                behavior = CreatureBehaviorState.ROAMING,
                                ageSec = newAge,
                                attackPulse = 0f,
                            )
                        }
                    }
                }

                EcosystemCreatureKind.WILD_BOAR,
                EcosystemCreatureKind.BEAVER,
                EcosystemCreatureKind.TIGER_LEOPARD,
                -> {
                    // Beaver (-4.5f / 2.0s), Wild Boar (-5.0f / 2.5s), Tiger/Leopard (-7.0f / 3.0s)
                    val sideSign = if (c.isLeftSideOfTree) -1f else 1f
                    val contactOffset = trunkContactOffsetNormX(c.kind, cameraZoom, safeAspect)
                    val targetX = (TreeGeometryHelper.TREE_CENTER_X + sideSign * (trunkHalfW + contactOffset)).coerceIn(0.20f, 0.80f)
                    if (c.behavior == CreatureBehaviorState.APPROACHING_TREE) {
                        val dx = targetX - c.normX
                        if (abs(dx) <= 0.022f) {
                            steppedCreatures += c.copy(
                                normX = targetX,
                                normY = groundTreeY,
                                depthLane = DepthLane.TREE_LEVEL,
                                facingRight = c.isLeftSideOfTree,
                                behavior = CreatureBehaviorState.ATTACKING_TREE,
                                ageSec = newAge,
                                actionTimerSec = c.kind.attackIntervalSec,
                                attackPulse = 1f,
                            )
                        } else {
                            val baseApproachSpeed = if (c.kind == EcosystemCreatureKind.WILD_BOAR) {
                                BoarCanvasController.WALK_APPROACH_SPEED_NORM_X
                            } else {
                                0.14f
                            }
                            val stepDist = baseApproachSpeed * ecoSpeedScale * aspectScaleX * dt * if (dx >= 0f) 1f else -1f
                            steppedCreatures += c.copy(
                                normX = c.normX + stepDist,
                                normY = groundTreeY,
                                depthLane = DepthLane.TREE_LEVEL,
                                facingRight = dx >= 0f,
                                ageSec = newAge,
                            )
                        }
                    } else {
                        val timer = if (isDuelActive) c.actionTimerSec else c.actionTimerSec - attackDt
                        if (!isDuelActive && timer <= TIMER_EPS) {
                            ecoInternalDamageThisStep += c.kind.attackDamage
                            attackHitVisualEvents += 1
                            steppedCreatures += c.copy(
                                normX = targetX,
                                normY = groundTreeY,
                                depthLane = DepthLane.TREE_LEVEL,
                                facingRight = c.isLeftSideOfTree,
                                ageSec = newAge,
                                actionTimerSec = (timer + c.kind.attackIntervalSec).coerceAtLeast(0.1f),
                                attackPulse = 1f,
                            )
                        } else {
                            steppedCreatures += c.copy(
                                normX = targetX,
                                normY = groundTreeY,
                                depthLane = DepthLane.TREE_LEVEL,
                                facingRight = c.isLeftSideOfTree,
                                ageSec = newAge,
                                actionTimerSec = timer,
                                attackPulse = nextPulse,
                            )
                        }
                    }
                }

                EcosystemCreatureKind.SNAKE -> {
                    // Snake hunts Sparrow; 0 direct tree hiddenHealth damage
                    val activeSparrow = sparrow?.takeIf { it.phase == SparrowPhase.PERCHED || it.phase == SparrowPhase.FLYING_IN }
                    if (activeSparrow == null) {
                        steppedCreatures += c.copy(
                            behavior = CreatureBehaviorState.FLEEING,
                            facingRight = c.normX >= 0.50f,
                            ageSec = newAge,
                        )
                    } else if (c.behavior == CreatureBehaviorState.APPROACHING_TREE || c.behavior == CreatureBehaviorState.ROAMING) {
                        val sideSign = if (c.isLeftSideOfTree) -1f else 1f
                        val snakeOffset = trunkContactOffsetNormX(EcosystemCreatureKind.SNAKE, cameraZoom, safeAspect)
                        val trunkBaseX = (TreeGeometryHelper.TREE_CENTER_X + sideSign * (trunkHalfW + snakeOffset)).coerceIn(0.32f, 0.68f)
                        val dx = trunkBaseX - c.normX
                        if (abs(dx) <= 0.028f) {
                            steppedCreatures += c.copy(
                                normX = trunkBaseX,
                                normY = groundTreeY,
                                depthLane = DepthLane.TREE_LEVEL,
                                behavior = CreatureBehaviorState.CLIMBING_TRUNK,
                                ageSec = newAge,
                            )
                        } else {
                            val snakeSpeedX = 0.12f * ecoSpeedScale * aspectScaleX
                            val stepDist = snakeSpeedX * dt * if (dx >= 0f) 1f else -1f
                            val ny = convergeYTowardTarget(
                                currentY = c.normY,
                                targetY = groundTreeY,
                                remainingAbsDx = abs(dx),
                                speedX = snakeSpeedX,
                                dt = dt,
                            )
                            steppedCreatures += c.copy(
                                normX = c.normX + stepDist,
                                normY = ny,
                                facingRight = dx >= 0f,
                                behavior = CreatureBehaviorState.APPROACHING_TREE,
                                ageSec = newAge,
                            )
                        }
                    } else {
                        val dx = activeSparrow.normX - c.normX
                        val dy = activeSparrow.normY - c.normY
                        val dist = hypot(dx, dy)
                        if (dist <= 0.055f) {
                            sparrow = activeSparrow.copy(
                                phase = SparrowPhase.SCARED_AWAY,
                                facingRight = activeSparrow.normX >= c.normX,
                            )
                            sparrowScared = true
                            speechHint = "Ôi! Rắn làm chim sẻ bay mất rồi, lần sau bé nhớ đuổi rắn sớm nhé!"
                            steppedCreatures += c.copy(
                                behavior = CreatureBehaviorState.FLEEING,
                                facingRight = c.normX >= 0.50f,
                                ageSec = newAge,
                            )
                        } else {
                            val climbSpeed = 0.075f * ecoSpeedScale * dt
                            steppedCreatures += c.copy(
                                normX = c.normX + (dx / dist) * climbSpeed,
                                normY = c.normY + (dy / dist) * climbSpeed,
                                facingRight = dx >= 0f,
                                behavior = CreatureBehaviorState.CLIMBING_TRUNK,
                                ageSec = newAge,
                            )
                        }
                    }
                }

                EcosystemCreatureKind.FOREST_BEAR -> {
                    // Forest Bear (shaking tree): -8.0f every 3.0s
                    val sideSign = if (c.isLeftSideOfTree) -1f else 1f
                    val bearOffset = trunkContactOffsetNormX(EcosystemCreatureKind.FOREST_BEAR, cameraZoom, safeAspect)
                    val targetX = (TreeGeometryHelper.TREE_CENTER_X + sideSign * (trunkHalfW + bearOffset)).coerceIn(0.18f, 0.82f)
                    if (!hasBeehive && c.ageSec > 5f) {
                        steppedCreatures += c.copy(
                            behavior = CreatureBehaviorState.FLEEING,
                            facingRight = !c.isLeftSideOfTree,
                            ageSec = newAge,
                        )
                    } else if (c.behavior == CreatureBehaviorState.APPROACHING_TREE) {
                        val dx = targetX - c.normX
                        if (abs(dx) <= 0.025f) {
                            shakeTree = true
                            steppedCreatures += c.copy(
                                normX = targetX,
                                normY = groundTreeY,
                                depthLane = DepthLane.TREE_LEVEL,
                                facingRight = c.isLeftSideOfTree,
                                behavior = CreatureBehaviorState.ATTACKING_TREE,
                                ageSec = newAge,
                                actionTimerSec = EcosystemCreatureKind.FOREST_BEAR.attackIntervalSec,
                                attackPulse = 1f,
                            )
                        } else {
                            steppedCreatures += c.copy(
                                normX = c.normX + 0.11f * ecoSpeedScale * aspectScaleX * dt * if (dx >= 0f) 1f else -1f,
                                normY = groundTreeY,
                                depthLane = DepthLane.TREE_LEVEL,
                                facingRight = dx >= 0f,
                                ageSec = newAge,
                            )
                        }
                    } else {
                        val timer = if (isDuelActive) c.actionTimerSec else c.actionTimerSec - attackDt
                        if (!isDuelActive && timer <= TIMER_EPS) {
                            shakeTree = true
                            ecoInternalDamageThisStep += EcosystemCreatureKind.FOREST_BEAR.attackDamage
                            heavyHitVisualEvents += 1
                            steppedCreatures += c.copy(
                                normX = targetX,
                                normY = groundTreeY,
                                depthLane = DepthLane.TREE_LEVEL,
                                facingRight = c.isLeftSideOfTree,
                                ageSec = newAge,
                                actionTimerSec = (timer + EcosystemCreatureKind.FOREST_BEAR.attackIntervalSec).coerceAtLeast(0.1f),
                                attackPulse = 1f,
                            )
                        } else {
                            steppedCreatures += c.copy(
                                normX = targetX,
                                normY = groundTreeY,
                                depthLane = DepthLane.TREE_LEVEL,
                                facingRight = c.isLeftSideOfTree,
                                ageSec = newAge,
                                actionTimerSec = timer,
                                attackPulse = nextPulse,
                            )
                        }
                    }
                }

                EcosystemCreatureKind.GIRAFFE -> {
                    // Giraffe eating high canopy: -6.0f every 2.5s (stands at tree root groundTreeY = 0.68f)
                    val sideSign = if (c.isLeftSideOfTree) -1f else 1f
                    val giraffeHeadReach = trunkContactOffsetNormX(EcosystemCreatureKind.GIRAFFE, cameraZoom, safeAspect)
                    val giraffeBodyClearance = trunkHalfW + (creatureVisualHeightNorm(EcosystemCreatureKind.GIRAFFE, cameraZoom) * 0.16f) / safeAspect
                    val giraffeDist = maxOf(giraffeBodyClearance, canopyRx * 0.78f + giraffeHeadReach)
                    val targetX = (TreeGeometryHelper.TREE_CENTER_X + sideSign * giraffeDist).coerceIn(0.16f, 0.84f)
                    if (c.behavior == CreatureBehaviorState.APPROACHING_TREE) {
                        val dx = targetX - c.normX
                        if (abs(dx) <= 0.025f) {
                            steppedCreatures += c.copy(
                                normX = targetX,
                                normY = groundTreeY,
                                depthLane = DepthLane.TREE_LEVEL,
                                facingRight = c.isLeftSideOfTree,
                                behavior = CreatureBehaviorState.ATTACKING_TREE,
                                ageSec = newAge,
                                actionTimerSec = EcosystemCreatureKind.GIRAFFE.attackIntervalSec,
                                attackPulse = 1f,
                            )
                        } else {
                            val giraffeSpeedX = 0.085f * ecoSpeedScale * aspectScaleX
                            val ny = convergeYTowardTarget(
                                currentY = c.normY,
                                targetY = groundTreeY,
                                remainingAbsDx = abs(dx),
                                speedX = giraffeSpeedX,
                                dt = dt,
                            )
                            steppedCreatures += c.copy(
                                normX = c.normX + giraffeSpeedX * dt * if (dx >= 0f) 1f else -1f,
                                normY = ny,
                                depthLane = DepthLane.TREE_LEVEL,
                                facingRight = dx >= 0f,
                                ageSec = newAge,
                                attackPulse = nextPulse,
                            )
                        }
                    } else {
                        val timer = if (isDuelActive) c.actionTimerSec else c.actionTimerSec - attackDt
                        if (!isDuelActive && timer <= TIMER_EPS) {
                            ecoInternalDamageThisStep += EcosystemCreatureKind.GIRAFFE.attackDamage
                            attackHitVisualEvents += 1
                            steppedCreatures += c.copy(
                                normX = targetX,
                                normY = groundTreeY,
                                depthLane = DepthLane.TREE_LEVEL,
                                facingRight = c.isLeftSideOfTree,
                                ageSec = newAge,
                                actionTimerSec = (timer + EcosystemCreatureKind.GIRAFFE.attackIntervalSec).coerceAtLeast(0.1f),
                                attackPulse = 1f,
                            )
                        } else {
                            steppedCreatures += c.copy(
                                normX = targetX,
                                normY = groundTreeY,
                                depthLane = DepthLane.TREE_LEVEL,
                                facingRight = c.isLeftSideOfTree,
                                ageSec = newAge,
                                actionTimerSec = timer,
                                attackPulse = nextPulse,
                            )
                        }
                    }
                }

                EcosystemCreatureKind.FOREST_ELEPHANT -> {
                    // Forest Elephant: peaceful in FAR_BACK/BACK when no Beehive; agitated by Beehive -> -15.0f every 4.0s
                    if (hasBeehive) {
                        val newlyAgitated = !c.isAgitated
                        if (newlyAgitated) {
                            speechHint = speechHint ?: "Ôi! Ong từ tổ ong làm voi rừng giật mình húc vào thân cây rồi!"
                        }
                        val sideSign = if (c.normX < TreeGeometryHelper.TREE_CENTER_X) -1f else 1f
                        val elephantOffset = trunkContactOffsetNormX(EcosystemCreatureKind.FOREST_ELEPHANT, cameraZoom, safeAspect)
                        val impactX = (TreeGeometryHelper.TREE_CENTER_X + sideSign * (trunkHalfW + elephantOffset)).coerceIn(0.20f, 0.80f)
                        val dx = impactX - c.normX
                        if (c.behavior == CreatureBehaviorState.ATTACKING_TREE) {
                            val timer = if (isDuelActive) c.actionTimerSec else c.actionTimerSec - attackDt
                            if (!isDuelActive && timer <= TIMER_EPS) {
                                shakeTree = true
                                heavyImpact = true
                                ecoInternalDamageThisStep += EcosystemCreatureKind.FOREST_ELEPHANT.attackDamage
                                heavyHitVisualEvents += 2
                                steppedCreatures += c.copy(
                                    normX = impactX,
                                    normY = groundTreeY,
                                    depthLane = DepthLane.TREE_LEVEL,
                                    facingRight = sideSign < 0f,
                                    behavior = CreatureBehaviorState.ATTACKING_TREE,
                                    isAgitated = true,
                                    isLeftSideOfTree = sideSign < 0f,
                                    ageSec = newAge,
                                    actionTimerSec = (timer + EcosystemCreatureKind.FOREST_ELEPHANT.attackIntervalSec).coerceAtLeast(0.1f),
                                    attackPulse = 1f,
                                )
                            } else {
                                // Subtle pullback wind-up before next ram while maintaining cadence
                                val windUpOffset = if (timer < 0.7f && timer > 0.12f) sideSign * (0.045f / safeAspect) * (1f - timer / 0.7f) else 0f
                                steppedCreatures += c.copy(
                                    normX = (impactX + windUpOffset).coerceIn(0.14f, 0.86f),
                                    normY = groundTreeY,
                                    depthLane = DepthLane.TREE_LEVEL,
                                    facingRight = sideSign < 0f,
                                    isAgitated = true,
                                    isLeftSideOfTree = sideSign < 0f,
                                    ageSec = newAge,
                                    actionTimerSec = timer,
                                    attackPulse = nextPulse,
                                )
                            }
                        } else if (abs(dx) <= 0.032f) {
                            // First heavy ram impact upon hitting the trunk!
                            shakeTree = true
                            heavyImpact = true
                            if (!isDuelActive) {
                                ecoInternalDamageThisStep += EcosystemCreatureKind.FOREST_ELEPHANT.attackDamage
                                heavyHitVisualEvents += 2
                            }
                            steppedCreatures += c.copy(
                                normX = impactX,
                                normY = groundTreeY,
                                depthLane = DepthLane.TREE_LEVEL,
                                facingRight = sideSign < 0f,
                                behavior = CreatureBehaviorState.ATTACKING_TREE,
                                isAgitated = true,
                                isLeftSideOfTree = sideSign < 0f,
                                ageSec = newAge,
                                actionTimerSec = EcosystemCreatureKind.FOREST_ELEPHANT.attackIntervalSec,
                                attackPulse = 1f,
                            )
                        } else {
                            val chargeSpeed = 0.24f * ecoSpeedScale * aspectScaleX * dt
                            val ny = c.normY + (groundTreeY - c.normY) * (dt * 4f * ecoSpeedScale).coerceIn(0f, 1f)
                            steppedCreatures += c.copy(
                                normX = c.normX + chargeSpeed * if (dx >= 0f) 1f else -1f,
                                normY = ny,
                                depthLane = DepthLane.TREE_LEVEL,
                                facingRight = dx >= 0f,
                                behavior = CreatureBehaviorState.AGITATED_CHARGE,
                                isAgitated = true,
                                isLeftSideOfTree = sideSign < 0f,
                                ageSec = newAge,
                            )
                        }
                    } else {
                        // Peaceful background stroll on FAR_BACK / BACK behind the tree (0 damage)
                        val bgLane = if (c.depthLane == DepthLane.FAR_BACK) DepthLane.FAR_BACK else DepthLane.BACK
                        val dir = if (c.facingRight) 1f else -1f
                        val isExitingEdge = c.forestExitProgress > 0f ||
                            (dir < 0f && c.normX < 0.08f) ||
                            (dir > 0f && c.normX > 0.92f)
                        if (isExitingEdge) {
                            val startY = if (c.forestExitProgress <= 0f) c.normY else c.forestExitStartY
                            val nextProg = (c.forestExitProgress + dt / FOREST_EXIT_DURATION_SEC).coerceIn(0f, 1f)
                            val horizonY = forestHorizonTargetY(c.uid)
                            val nx = c.normX + dir * 0.042f * ecoSpeedScale * aspectScaleX * dt
                            val ny = startY + (horizonY - startY) * nextProg
                            if (nextProg < 1f && nx in minExitX..maxExitX) {
                                steppedCreatures += c.copy(
                                    normX = nx,
                                    normY = ny,
                                    depthLane = bgLane,
                                    behavior = CreatureBehaviorState.ROAMING,
                                    isAgitated = false,
                                    ageSec = newAge,
                                    attackPulse = 0f,
                                    forestExitProgress = nextProg,
                                    forestExitStartY = startY,
                                )
                            }
                        } else {
                            val nx = c.normX + dir * 0.042f * ecoSpeedScale * aspectScaleX * dt
                            if (nx in minExitX..maxExitX) {
                                steppedCreatures += c.copy(
                                    normX = nx,
                                    normY = bgLane.groundY,
                                    depthLane = bgLane,
                                    behavior = CreatureBehaviorState.ROAMING,
                                    isAgitated = false,
                                    ageSec = newAge,
                                    attackPulse = 0f,
                                )
                            }
                        }
                    }
                }

                EcosystemCreatureKind.RHINO -> {
                    val rhinoRes = RhinoBehaviorEngine.step(
                        creature = c,
                        dt = dt,
                        attackDt = attackDt,
                        newAge = newAge,
                        nextPulse = nextPulse,
                        isDuelActive = isDuelActive,
                        ecoSpeedScale = ecoSpeedScale,
                        aspectScaleX = aspectScaleX,
                        safeAspect = safeAspect,
                        trunkHalfW = trunkHalfW,
                        contactOffset = trunkContactOffsetNormX(EcosystemCreatureKind.RHINO, cameraZoom, safeAspect),
                        groundTreeY = groundTreeY,
                        minExitX = minExitX,
                        maxExitX = maxExitX,
                        forestHorizonTargetY = forestHorizonTargetY(c.uid),
                        forestExitDurationSec = FOREST_EXIT_DURATION_SEC,
                    )
                    rhinoRes.creature?.let { steppedCreatures += it }
                    ecoInternalDamageThisStep += rhinoRes.damageDealt
                    if (rhinoRes.triggerTreeShake) shakeTree = true
                    if (rhinoRes.playHeavyImpact) heavyImpact = true
                    heavyHitVisualEvents += rhinoRes.heavyHitVisualEvents
                    speechHint = speechHint ?: rhinoRes.speechHint
                }
            }
        }

        if (eagleChasedWoodpeckers) {
            for (idx in steppedCreatures.indices) {
                val sc = steppedCreatures[idx]
                if (sc.kind == EcosystemCreatureKind.WOODPECKER && sc.behavior != CreatureBehaviorState.FLEEING) {
                    steppedCreatures[idx] = sc.copy(
                        behavior = CreatureBehaviorState.FLEEING,
                        facingRight = !sc.isLeftSideOfTree,
                        attackPulse = 0f,
                    )
                }
            }
        }

        // Dynamic meadow number cap (5 in GENTLE, 10 in DEFAULT/SUPER): when full,
        // all number-generating animals smoothly depart off-screen so no extra numbers can be created.
        val groundNumbersCapped = groundNumberCount >= maxGroundNumbers
        if (groundNumbersCapped) {
            for (idx in steppedCreatures.indices) {
                val sc = steppedCreatures[idx]
                if (dropsNumberWhenShooed(sc.kind) && sc.behavior != CreatureBehaviorState.FLEEING) {
                    steppedCreatures[idx] = sc.copy(
                        behavior = CreatureBehaviorState.FLEEING,
                        facingRight = sc.normX >= TreeGeometryHelper.TREE_CENTER_X,
                        isAgitated = false,
                        attackPulse = 0f,
                    )
                }
            }
        }

        // --- 4. Spawn New Stage-Specific Creatures & Reaction Chains ---
        var groundCd = (current.groundSpawnCooldownSec - dt).coerceAtLeast(0f)
        var eggCd = (current.eggSpawnCooldownSec - dt).coerceAtLeast(0f)
        var woodpeckerCd = (current.woodpeckerCooldownSec - dt).coerceAtLeast(0f)
        var eagleCd = (current.eagleCooldownSec - dt).coerceAtLeast(0f)
        var trunkBeastCd = (current.trunkBeastCooldownSec - dt).coerceAtLeast(0f)
        var snakeCd = (current.snakeCooldownSec - dt).coerceAtLeast(0f)
        var bearCd = (current.bearCooldownSec - dt).coerceAtLeast(0f)
        var giraffeCd = (current.giraffeCooldownSec - dt).coerceAtLeast(0f)
        var elephantCd = (current.elephantCooldownSec - dt).coerceAtLeast(0f)
        var rhinoCd = (current.rhinoCooldownSec - dt).coerceAtLeast(0f)
        var antLinger = current.antLingerSec
        var beeGather = 0f
        var lodBeeCount = current.lodBeeAppearanceCount
        val trackedLodBees = LinkedHashSet<Long>(current.countedLodBeeUids)
        var seqGap = (current.sequentialSpawnGapSec - dt).coerceAtLeast(0f)
        var spawnedInGentleThisStep = spawnedByEggHatch
        if (spawnedByEggHatch && isGentleMode) {
            seqGap = GENTLE_SPAWN_GAP_MIN_SEC + random.nextFloat() * (GENTLE_SPAWN_GAP_MAX_SEC - GENTLE_SPAWN_GAP_MIN_SEC)
            groundCd = maxOf(groundCd, seqGap)
        }

        if (!isDuelActive) {
            val lodCooldownMult = if (insectLodActive) 1.38f else 1.0f
            val threatSlotsLv10 = if (treeLevel >= 10) maxSimultaneousThreatsLv10Plus.coerceIn(1, 2) else 1
            fun activeTotalNonFleeingCount(): Int = steppedCreatures.count {
                it.behavior != CreatureBehaviorState.FLEEING
            }
            fun gentleCanSpawnAnother(): Boolean {
                if (!isGentleMode) return true
                return !spawnedInGentleThisStep &&
                    activeTotalNonFleeingCount() < GENTLE_MAX_ACTIVE_CREATURES &&
                    seqGap <= 0f
            }
            fun recordGentleSpawn() {
                if (!isGentleMode) return
                spawnedInGentleThisStep = true
                seqGap = GENTLE_SPAWN_GAP_MIN_SEC + random.nextFloat() * (GENTLE_SPAWN_GAP_MAX_SEC - GENTLE_SPAWN_GAP_MIN_SEC)
                groundCd = maxOf(groundCd, seqGap)
            }
            fun activeNonInsectCount(): Int = steppedCreatures.count {
                isNonInsectThreat(it.kind) && it.behavior != CreatureBehaviorState.FLEEING
            }
            fun canSpawnNonInsectAnimal(allowUrgentAntNestWoodpecker: Boolean = false): Boolean {
                if (!gentleCanSpawnAnother()) return false
                // Hard cap: never spawn any number-generating animal when meadow is full
                if (groundNumbersCapped) return false
                if (!insectLodActive) return true
                val baseMaxAnimals = maxOf(MAX_NON_INSECT_ANIMALS_AT_LOD_ZOOM, threatSlotsLv10)
                val maxAnimals = if (allowUrgentAntNestWoodpecker) {
                    baseMaxAnimals + 1
                } else {
                    baseMaxAnimals
                }
                if (activeNonInsectCount() >= maxAnimals) return false
                if (!allowUrgentAntNestWoodpecker && groundNumberCount >= (maxGroundNumbers - 2).coerceAtLeast(3)) return false
                return true
            }

            // 4a. Stage 1 & 2+ (Lv 1..16): Unified Caterpillar (INCHWORM), Ant, Snail entering from off-screen
            // Strictly ONE creature at a time across all 3 species (never simultaneous!)
            val anySmallGroundInFrame = steppedCreatures.any { it.kind in SMALL_GROUND_PEST_KINDS && !it.isPlayfulMeadowPasser }
            if (groundCd <= 0f && !anySmallGroundInFrame && gentleCanSpawnAnother()) {
                val pool = listOf(EcosystemCreatureKind.INCHWORM, EcosystemCreatureKind.ANT, EcosystemCreatureKind.SNAIL)
                val kind = if (treeLevel >= 10 && random.nextFloat() < 0.50f) {
                    EcosystemCreatureKind.ANT
                } else {
                    pool[random.nextInt(pool.size)]
                }
                val lane = DepthLane.entries
                    .shuffled(random)
                    .minByOrNull { candidateLane ->
                        otherAnimals.count { it.lane == candidateLane } +
                            steppedCreatures.count { it.kind.isGroundCreature && it.depthLane == candidateLane }
                    } ?: DepthLane.entries[random.nextInt(DepthLane.entries.size)]
                val fromLeft = random.nextBoolean()
                val spawnX = if (fromLeft) {
                    minOf(-0.05f, boundsX.minX - groundSpawnMargin)
                } else {
                    maxOf(1.05f, boundsX.maxX + groundSpawnMargin)
                }
                steppedCreatures += EcosystemCreature(
                    uid = nextUid(),
                    kind = kind,
                    depthLane = lane,
                    normX = spawnX,
                    normY = lane.groundY,
                    facingRight = fromLeft,
                    behavior = CreatureBehaviorState.ROAMING,
                    actionTimerSec = kind.attackIntervalSec,
                    isLeftSideOfTree = fromLeft,
                )
                groundCd = 7.0f + random.nextFloat() * 3.5f
                recordGentleSpawn()
            }

            // 4b. Stage 1 & 2+ (Lv 1..16): Butterfly lays egg cluster on canopy leaves
            val hasButterfly = activeBugs.any { it.species == SpeciesId.BUTTERFLY && !it.onTreeTrunk }
            val eggCount = nests.count { it.kind == TreeNestKind.BUTTERFLY_EGGS }
            if (eggCd <= 0f && eggCount < 2 && (hasButterfly || random.nextFloat() < 0.50f)) {
                val ex = (TreeGeometryHelper.TREE_CENTER_X + (random.nextFloat() - 0.5f) * canopyRx * 1.15f).coerceIn(0.30f, 0.70f)
                val minEggY = canopyY - canopyRy * 0.55f
                val maxEggY = maxOf(minEggY + 0.04f, crownY)
                val ey = (canopyY + (random.nextFloat() - 0.5f) * canopyRy * 0.90f).safeCoerceIn(minEggY, maxEggY)
                nests += TreeNest(
                    uid = nextUid(),
                    kind = TreeNestKind.BUTTERFLY_EGGS,
                    normX = ex,
                    normY = ey,
                )
                eggCd = 15.0f + random.nextFloat() * 6.0f
            }

            // 4c. Ant Nest now forms directly when 5 ants burrow into the tree base (see step ANT above);
            // keep antLinger decayed cleanly for backward compatibility.
            antLinger = 0f

            // 4d. Beehive spawning: every time 3 distinct LOD-mode honey bees appear, spawn a Beehive!
            val activeLodBeeUids = activeBugs.asSequence()
                .filter { bug ->
                    bug.species == SpeciesId.HONEY_BEE &&
                        !bug.isFakeDecoyBee &&
                        bug.spawnDelaySec <= 0f &&
                        EntityWorldScaleConfig.shouldUseInsectLod(bug.species, cameraZoom, treeCameraView)
                }
                .map { it.uid }
                .toList()
            var newlyAppearedLodBees = 0
            for (beeUid in activeLodBeeUids) {
                if (trackedLodBees.add(beeUid)) {
                    newlyAppearedLodBees += 1
                }
            }
            if (trackedLodBees.size > MAX_TRACKED_LOD_BEE_UIDS) {
                val activeUidSet = activeBugs.mapTo(HashSet()) { it.uid }
                val iter = trackedLodBees.iterator()
                while (trackedLodBees.size > MAX_TRACKED_LOD_BEE_UIDS && iter.hasNext()) {
                    val candidateUid = iter.next()
                    if (candidateUid !in activeUidSet) {
                        iter.remove()
                    }
                }
            }
            if (newlyAppearedLodBees > 0 && isNestUnlockedForLevel(TreeNestKind.BEEHIVE, treeLevel)) {
                lodBeeCount += newlyAppearedLodBees
                while (lodBeeCount >= BEEHIVE_LOD_BEES_PER_SPAWN) {
                    lodBeeCount -= BEEHIVE_LOD_BEES_PER_SPAWN
                    val existingBeehives = nests.filter { it.kind == TreeNestKind.BEEHIVE }
                    if (existingBeehives.size < MAX_ACTIVE_BEEHIVES) {
                        val (hx, hy) = pickBeehiveBranchAnchor(
                            existingBeehives = existingBeehives,
                            canopyY = canopyY,
                            canopyRx = canopyRx,
                            canopyRy = canopyRy,
                            crownY = crownY,
                            random = random,
                        )
                        nests += TreeNest(
                            uid = nextUid(),
                            kind = TreeNestKind.BEEHIVE,
                            normX = hx,
                            normY = hy,
                            actionTimerSec = TreeNestKind.BEEHIVE.damageIntervalSec,
                            level = BEEHIVE_MIN_LEVEL,
                            growthSec = 0f,
                        )
                        speechHint = speechHint ?: "3 chú ong đã kết thành tổ ong mới trên cành rồi!"
                    } else {
                        // Already at max beehives: power up the smallest hive by +1 tier's growth
                        val smallestIdx = nests.indices
                            .filter { nests[it].kind == TreeNestKind.BEEHIVE }
                            .minByOrNull { nests[it].growthSec }
                        if (smallestIdx != null) {
                            val targetHive = nests[smallestIdx]
                            val maxGrowthSec = BEEHIVE_BASE_SEC_PER_LEVEL * (BEEHIVE_MAX_LEVEL - BEEHIVE_MIN_LEVEL)
                            val boostedGrowth = (targetHive.growthSec + BEEHIVE_BASE_SEC_PER_LEVEL)
                                .coerceAtMost(maxGrowthSec)
                            val boostedLevel = maxOf(targetHive.level, beehiveLevelForGrowth(boostedGrowth))
                                .coerceIn(BEEHIVE_MIN_LEVEL, BEEHIVE_MAX_LEVEL)
                            nests[smallestIdx] = targetHive.copy(
                                growthSec = boostedGrowth,
                                level = boostedLevel,
                            )
                        }
                    }
                }
            }

            // 4e. Branch 3A+ (Lv 8..16): Woodpecker (1 normally; up to 3 when Ant Nest exists, throttled at LOD zoom)
            val activeWoodpeckers = steppedCreatures.count {
                it.kind == EcosystemCreatureKind.WOODPECKER && it.behavior != CreatureBehaviorState.FLEEING
            }
            val antNestPresentNow = nests.any { it.kind == TreeNestKind.ANT_NEST }
            val maxWoodpeckers = when {
                isGentleMode -> 1
                antNestPresentNow && insectLodActive -> 2
                antNestPresentNow -> 3
                else -> 1
            }
            if (treeLevel >= 8 &&
                (woodpeckerCd <= 0f || extraWoodpeckerRequested) &&
                activeWoodpeckers < maxWoodpeckers &&
                canSpawnNonInsectAnimal(allowUrgentAntNestWoodpecker = antNestPresentNow)
            ) {
                val leftSide = if (activeWoodpeckers % 2 == 0) random.nextBoolean() else steppedCreatures.none {
                    it.kind == EcosystemCreatureKind.WOODPECKER && it.isLeftSideOfTree
                }
                val (_, wpPerchY) = TreeGeometryHelper.woodpeckerPerchAnchor(
                    level = treeLevel,
                    isLeftSide = leftSide,
                    slotIndex = activeWoodpeckers % 3,
                    viewportWidthOverHeight = safeAspect,
                    cameraZoom = cameraZoom,
                )
                steppedCreatures += EcosystemCreature(
                    uid = nextUid(),
                    kind = EcosystemCreatureKind.WOODPECKER,
                    depthLane = DepthLane.TREE_LEVEL,
                    normX = if (leftSide) minOf(-0.06f, boundsX.minX - birdSpawnMargin) else maxOf(1.06f, boundsX.maxX + birdSpawnMargin),
                    normY = (wpPerchY - 0.08f),
                    facingRight = leftSide,
                    behavior = CreatureBehaviorState.APPROACHING_TREE,
                    isLeftSideOfTree = leftSide,
                    actionTimerSec = EcosystemCreatureKind.WOODPECKER.attackIntervalSec,
                )
                woodpeckerCd = (if (antNestPresentNow) 6.0f else 14.0f + random.nextFloat() * 6.0f) * lodCooldownMult
                recordGentleSpawn()
            }

            // Eagle spawning is now managed independently by EagleHunterEngine (Lv 9+ rarity, decoupled from Woodpecker).

            // 4f. Branch 3B+ (Lv 10..16, zoom <= 1.2f): Trunk/Root Beasts (Wild Boar, Beaver, Tiger/Leopard) on TREE_LEVEL
            val trunkBeastKinds = setOf(
                EcosystemCreatureKind.WILD_BOAR,
                EcosystemCreatureKind.BEAVER,
                EcosystemCreatureKind.TIGER_LEOPARD,
            )
            val activeTrunkBeasts = steppedCreatures.count {
                it.kind in trunkBeastKinds && it.behavior != CreatureBehaviorState.FLEEING
            }
            if (treeLevel >= 10 && trunkBeastCd <= 0f && activeTrunkBeasts < threatSlotsLv10 && canSpawnNonInsectAnimal()) {
                val chosen = listOf(
                    EcosystemCreatureKind.WILD_BOAR,
                    EcosystemCreatureKind.BEAVER,
                    EcosystemCreatureKind.TIGER_LEOPARD,
                )[random.nextInt(3)]
                val leftSide = if (activeTrunkBeasts == 1) {
                    steppedCreatures.none { it.kind in trunkBeastKinds && it.isLeftSideOfTree }
                } else {
                    random.nextBoolean()
                }
                steppedCreatures += EcosystemCreature(
                    uid = nextUid(),
                    kind = chosen,
                    depthLane = DepthLane.TREE_LEVEL,
                    normX = if (leftSide) minOf(-0.08f, boundsX.minX - groundSpawnMargin) else maxOf(1.08f, boundsX.maxX + groundSpawnMargin),
                    normY = groundTreeY,
                    facingRight = leftSide,
                    behavior = CreatureBehaviorState.APPROACHING_TREE,
                    isLeftSideOfTree = leftSide,
                    actionTimerSec = chosen.attackIntervalSec,
                )
                trunkBeastCd = (if (threatSlotsLv10 > 1) 10.0f + random.nextFloat() * 5.0f else 16.0f + random.nextFloat() * 7.0f) * lodCooldownMult
                recordGentleSpawn()
            }

            // 4g. Branch 3B+ (Lv 10..16, zoom <= 1.2f): Snake hunting perched Reward Sparrow
            val activeSnakes = steppedCreatures.count {
                it.kind == EcosystemCreatureKind.SNAKE && it.behavior != CreatureBehaviorState.FLEEING
            }
            if (treeLevel >= 10 &&
                sparrow != null &&
                sparrow.phase == SparrowPhase.PERCHED &&
                snakeCd <= 0f &&
                activeSnakes == 0 &&
                canSpawnNonInsectAnimal()
            ) {
                val leftSide = random.nextBoolean()
                steppedCreatures += EcosystemCreature(
                    uid = nextUid(),
                    kind = EcosystemCreatureKind.SNAKE,
                    depthLane = DepthLane.TREE_LEVEL,
                    normX = if (leftSide) 0.14f else 0.86f,
                    normY = groundTreeY,
                    facingRight = leftSide,
                    behavior = CreatureBehaviorState.APPROACHING_TREE,
                    isLeftSideOfTree = leftSide,
                )
                snakeCd = 16.0f * lodCooldownMult
                speechHint = speechHint ?: "Rắn xanh đang leo lên rình chim sẻ! Bé chạm đuổi rắn giúp chim sẻ nhé!"
                recordGentleSpawn()
            }

            // 4h. Branch 3B+ (Lv 10..16, zoom <= 1.2f): Forest Bear unlocked by Beehive (rare in 3B, frequent in Lv 12+)
            val activeBears = steppedCreatures.count {
                it.kind == EcosystemCreatureKind.FOREST_BEAR && it.behavior != CreatureBehaviorState.FLEEING
            }
            if (treeLevel >= 10 &&
                nests.any { it.kind == TreeNestKind.BEEHIVE } &&
                bearCd <= 0f &&
                activeBears == 0 &&
                canSpawnNonInsectAnimal()
            ) {
                if (random.nextFloat() < bearSpawnProbability(treeLevel)) {
                    val leftSide = random.nextBoolean()
                    steppedCreatures += EcosystemCreature(
                        uid = nextUid(),
                        kind = EcosystemCreatureKind.FOREST_BEAR,
                        depthLane = DepthLane.TREE_LEVEL,
                        normX = if (leftSide) minOf(-0.10f, boundsX.minX - groundSpawnMargin) else maxOf(1.10f, boundsX.maxX + groundSpawnMargin),
                        normY = groundTreeY,
                        facingRight = leftSide,
                        behavior = CreatureBehaviorState.APPROACHING_TREE,
                        isLeftSideOfTree = leftSide,
                        actionTimerSec = EcosystemCreatureKind.FOREST_BEAR.attackIntervalSec,
                    )
                    speechHint = speechHint ?: "Gấu rừng đánh hơi thấy tổ ong và tới rung cây tìm mật kìa!"
                    recordGentleSpawn()
                }
                bearCd = (if (treeLevel >= 12) 11.0f + random.nextFloat() * 4.0f else 18.0f + random.nextFloat() * 7.0f) * lodCooldownMult
            }

            // 4i. Stage 3..5 (Lv 8..16): Giraffe Living Ruler in Lv 8..11 (spanning 2-View) & ground giant in Lv 12..16
            val activeGiraffes = steppedCreatures.count {
                it.kind == EcosystemCreatureKind.GIRAFFE && it.behavior != CreatureBehaviorState.FLEEING
            }
            if (treeLevel >= 8 && giraffeCd <= 0f && activeGiraffes == 0 && canSpawnNonInsectAnimal()) {
                val leftSide = random.nextBoolean()
                steppedCreatures += EcosystemCreature(
                    uid = nextUid(),
                    kind = EcosystemCreatureKind.GIRAFFE,
                    depthLane = DepthLane.TREE_LEVEL,
                    normX = if (leftSide) minOf(-0.10f, boundsX.minX - groundSpawnMargin) else maxOf(1.10f, boundsX.maxX + groundSpawnMargin),
                    normY = groundTreeY,
                    facingRight = leftSide,
                    behavior = CreatureBehaviorState.APPROACHING_TREE,
                    isLeftSideOfTree = leftSide,
                    actionTimerSec = EcosystemCreatureKind.GIRAFFE.attackIntervalSec,
                )
                giraffeCd = (19.0f + random.nextFloat() * 7.0f) * lodCooldownMult
                recordGentleSpawn()
            }

            // 4j. Stage 4 & 5 (Lv 12..16): Forest Elephant strolling calmly behind the tree on FAR_BACK (0.67f < 0.71f)
            val activeElephants = steppedCreatures.count {
                it.kind == EcosystemCreatureKind.FOREST_ELEPHANT && it.behavior != CreatureBehaviorState.FLEEING
            }
            if (treeLevel >= 12 && elephantCd <= 0f && activeElephants == 0 && canSpawnNonInsectAnimal()) {
                val fromLeft = random.nextBoolean()
                val bgLane = DepthLane.FAR_BACK
                steppedCreatures += EcosystemCreature(
                    uid = nextUid(),
                    kind = EcosystemCreatureKind.FOREST_ELEPHANT,
                    depthLane = bgLane,
                    normX = if (fromLeft) minOf(-0.10f, boundsX.minX - groundSpawnMargin) else maxOf(1.10f, boundsX.maxX + groundSpawnMargin),
                    normY = bgLane.groundY,
                    facingRight = fromLeft,
                    behavior = CreatureBehaviorState.ROAMING,
                    isLeftSideOfTree = fromLeft,
                    isAgitated = false,
                    actionTimerSec = EcosystemCreatureKind.FOREST_ELEPHANT.attackIntervalSec,
                )
                elephantCd = (22.0f + random.nextFloat() * 8.0f) * lodCooldownMult
                recordGentleSpawn()
            }

            // 4k. Branch 3B+ (Lv 10..16): Rhinoceros patrolling in front of the tree (and ready for horn-ram attack)
            val activeRhinos = steppedCreatures.count {
                it.kind == EcosystemCreatureKind.RHINO && it.behavior != CreatureBehaviorState.FLEEING
            }
            if (treeLevel >= RhinoBehaviorEngine.UNLOCK_TREE_LEVEL && rhinoCd <= 0f && activeRhinos == 0 && canSpawnNonInsectAnimal()) {
                val fromLeft = random.nextBoolean()
                steppedCreatures += RhinoBehaviorEngine.createSpawnedRhino(
                    uid = nextUid(),
                    fromLeft = fromLeft,
                    boundsMinX = boundsX.minX,
                    boundsMaxX = boundsX.maxX,
                    groundSpawnMargin = groundSpawnMargin,
                    groundTreeY = groundTreeY,
                )
                rhinoCd = (17.0f + random.nextFloat() * 7.0f) * lodCooldownMult
                recordGentleSpawn()
            }
        }

        // --- 5. Update Hidden Health (100f max -> safeHealthFloor [35f in GENTLE, 0f in DEFAULT/SUPER]) ---
        val totalDamageThisStep = (ecoInternalDamageThisStep * safeDamageMult) + externalDamageThisStep
        val intermediate = current.copy(
            creatures = steppedCreatures,
            nests = nests,
            sparrow = sparrow,
        )
        val anyAttacker = !isDuelActive && hasAnyActiveAttacker(
            state = intermediate,
            hasExternalAttackers = hasExternalAttackers && !insectLodActive,
            cameraZoom = cameraZoom,
        )
        val nextHealth = when {
            isDuelActive -> current.hiddenHealth.safeCoerceIn(safeHealthFloor, MAX_HIDDEN_HEALTH)
            totalDamageThisStep > 0f -> (current.hiddenHealth - totalDamageThisStep).safeCoerceIn(safeHealthFloor, MAX_HIDDEN_HEALTH)
            !anyAttacker -> (current.hiddenHealth + PASSIVE_HEAL_PER_SEC * dt).safeCoerceIn(safeHealthFloor, MAX_HIDDEN_HEALTH)
            else -> current.hiddenHealth.safeCoerceIn(safeHealthFloor, MAX_HIDDEN_HEALTH)
        }

        val diedNow = safeHealthFloor <= 0f && nextHealth <= 0f
        var nextYellowLeafCd = (current.yellowLeafCooldownSec - dt).coerceAtLeast(0f)

        if (diedNow) {
            // Final burst of dry leaves fluttering down when tree dies (hiddenHealth <= 0f)
            repeat(16) {
                spawnedLeaves += createFallingFoliageLeaf(
                    nextUid = nextUid,
                    normX = TreeGeometryHelper.TREE_CENTER_X + (random.nextFloat() - 0.5f) * (canopyRx * 1.6f + 0.12f),
                    normY = canopyY + (random.nextFloat() - 0.5f) * (canopyRy * 1.4f + 0.08f),
                    isDryBrown = true,
                    random = random,
                )
            }
            // All predators & pests abandon the dead tree immediately!
            val fleeingAll = steppedCreatures.map { c ->
                c.copy(
                    behavior = CreatureBehaviorState.FLEEING,
                    facingRight = c.normX >= TreeGeometryHelper.TREE_CENTER_X,
                    isAgitated = false,
                    attackPulse = 0f,
                )
            }
            val leavingSparrow = sparrow?.copy(
                phase = SparrowPhase.LEAVING_HAPPY,
                facingRight = sparrow.normX >= TreeGeometryHelper.TREE_CENTER_X,
            )
            val deadState = EcosystemState(
                creatures = fleeingAll,
                nests = emptyList(),
                sparrow = leavingSparrow,
                hiddenHealth = 0f,
                groundSpawnCooldownSec = groundCd,
                eggSpawnCooldownSec = eggCd,
                sparrowCooldownSec = nextSparrowCd,
                woodpeckerCooldownSec = woodpeckerCd,
                eagleCooldownSec = eagleCd,
                trunkBeastCooldownSec = trunkBeastCd,
                snakeCooldownSec = snakeCd,
                bearCooldownSec = bearCd,
                giraffeCooldownSec = giraffeCd,
                elephantCooldownSec = elephantCd,
                rhinoCooldownSec = rhinoCd,
                beeGatheringSec = 0f,
                lodBeeAppearanceCount = 0,
                countedLodBeeUids = emptySet(),
                antLingerSec = 0f,
                yellowLeafCooldownSec = 1.5f,
                sequentialSpawnGapSec = seqGap,
                gentlePlayfulNudgeCooldownSec = current.gentlePlayfulNudgeCooldownSec,
            )
            return EcosystemStepResult(
                state = deadState,
                spawnedYellowLeaves = spawnedLeaves,
                spawnedRewardSeedAt = null,
                sparrowScaredAway = sparrowScared,
                triggerTreeShake = true,
                playWoodpeckerKnock = woodpeckerKnock,
                playHeavyImpact = true,
                hatchedCaterpillarAt = null,
                speechHint = "Cây héo khô mất rồi! Bé bấm Gieo Hạt Hồi Sinh để trồng lại mầm non nhé!",
                damageDealtThisStep = totalDamageThisStep,
                treeDiedThisStep = true,
            )
        }

        // Leaf shedding strictly synced to hiddenHealth bands:
        // - 100f..70f: Healthy green (only heavy ram shakes loose 1-2 green leaves)
        // - 69f..35f: Light yellow leaf shedding on each hit
        // - 34f..1f: Heavy dark yellow / dry-brown leaf shedding on each hit + ambient shedding
        val band = healthBandFor(nextHealth)
        val hitCount = attackHitVisualEvents + heavyHitVisualEvents
        if (hitCount > 0) {
            when (band) {
                TreeHealthBand.HEALTHY_GREEN -> {
                    if (heavyHitVisualEvents > 0) {
                        repeat(heavyHitVisualEvents.coerceAtMost(2)) {
                            spawnedLeaves += createFallingFoliageLeaf(
                                nextUid = nextUid,
                                normX = TreeGeometryHelper.TREE_CENTER_X + (random.nextFloat() - 0.5f) * canopyRx * 1.4f,
                                normY = canopyY + (random.nextFloat() - 0.5f) * canopyRy,
                                isYellowed = false,
                                isDryBrown = false,
                                random = random,
                            )
                        }
                    }
                }
                TreeHealthBand.LIGHT_YELLOW_WILT -> {
                    val count = (attackHitVisualEvents + heavyHitVisualEvents * 2).coerceIn(1, 5)
                    repeat(count) {
                        spawnedLeaves += createFallingFoliageLeaf(
                            nextUid = nextUid,
                            normX = TreeGeometryHelper.TREE_CENTER_X + (random.nextFloat() - 0.5f) * canopyRx * 1.5f,
                            normY = canopyY + (random.nextFloat() - 0.5f) * canopyRy,
                            isYellowed = true,
                            isDryBrown = false,
                            random = random,
                        )
                    }
                }
                TreeHealthBand.DEEP_BROWN_WILT -> {
                    val count = (attackHitVisualEvents * 2 + heavyHitVisualEvents * 3).coerceIn(2, 8)
                    repeat(count) {
                        spawnedLeaves += createFallingFoliageLeaf(
                            nextUid = nextUid,
                            normX = TreeGeometryHelper.TREE_CENTER_X + (random.nextFloat() - 0.5f) * canopyRx * 1.6f,
                            normY = canopyY + (random.nextFloat() - 0.5f) * canopyRy,
                            isYellowed = true,
                            isDryBrown = true,
                            random = random,
                        )
                    }
                }
                TreeHealthBand.DEAD_DRY -> Unit
            }
        }

        // Continuous ambient shedding in severe wilt (34f..1f)
        if (band == TreeHealthBand.DEEP_BROWN_WILT && nextYellowLeafCd <= 0f) {
            repeat(2) {
                spawnedLeaves += createFallingFoliageLeaf(
                    nextUid = nextUid,
                    normX = TreeGeometryHelper.TREE_CENTER_X + (random.nextFloat() - 0.5f) * canopyRx * 1.5f,
                    normY = canopyY + (random.nextFloat() - 0.5f) * canopyRy,
                    isYellowed = true,
                    isDryBrown = true,
                    random = random,
                )
            }
            nextYellowLeafCd = 0.85f
        }

        val finalState = EcosystemState(
            creatures = steppedCreatures,
            nests = nests,
            sparrow = sparrow,
            hiddenHealth = nextHealth,
            groundSpawnCooldownSec = groundCd,
            eggSpawnCooldownSec = eggCd,
            sparrowCooldownSec = nextSparrowCd,
            woodpeckerCooldownSec = woodpeckerCd,
            eagleCooldownSec = eagleCd,
            trunkBeastCooldownSec = trunkBeastCd,
            snakeCooldownSec = snakeCd,
            bearCooldownSec = bearCd,
            giraffeCooldownSec = giraffeCd,
            elephantCooldownSec = elephantCd,
            rhinoCooldownSec = rhinoCd,
            beeGatheringSec = beeGather,
            lodBeeAppearanceCount = lodBeeCount,
            countedLodBeeUids = trackedLodBees.toSet(),
            antLingerSec = antLinger,
            burrowedAntCount = nextBurrowedAntCount,
            greenWoodpeckerBlockToggle = nextGreenWpToggle,
            greenWoodpeckerPeckPulse = nextGreenWpPeckPulse,
            yellowLeafCooldownSec = nextYellowLeafCd,
            sequentialSpawnGapSec = seqGap,
            gentlePlayfulNudgeCooldownSec = current.gentlePlayfulNudgeCooldownSec,
        )

        return EcosystemStepResult(
            state = finalState,
            spawnedYellowLeaves = spawnedLeaves,
            spawnedRewardSeedAt = rewardSeedAt,
            sparrowScaredAway = sparrowScared,
            triggerTreeShake = shakeTree,
            playWoodpeckerKnock = woodpeckerKnock,
            playHeavyImpact = heavyImpact,
            hatchedCaterpillarAt = hatchedCatAt,
            hatchedButterfliesAt = hatchedButterflies,
            antBurrowedAt = antBurrowedPositions,
            speechHint = speechHint,
            damageDealtThisStep = totalDamageThisStep,
            treeDiedThisStep = false,
            sparrowLandedOnMushroomId = sparrowLandedMushroomId,
        )
    }

    /**
     * Gentle Mode Lv 9..16 playful distraction:
     * When settled numbers are sitting on the meadow and haven't been tapped yet, periodically
     * sends 1 harmless passing meadow animal near a waiting number and gently nudges that token
     * sideways (strictly staying inside `TREE_LEVEL` / `FOREGROUND` without ever deleting or penalizing).
     */
    fun stepGentlePlayfulNumberDistraction(
        ecosystem: EcosystemState,
        tokens: List<DroppedToken>,
        treeLevel: Int,
        treeStage: TreeStage,
        cameraZoom: Float,
        isGentleMode: Boolean,
        isDuelActive: Boolean,
        dt: Float,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        obstacles: List<MeadowObstacle> = emptyList(),
        nextUid: () -> Long,
        random: Random = Random.Default,
    ): GentleNumberDistractionResult {
        if (!isGentleMode || treeLevel < 9 || isDuelActive || ecosystem.isTreeDead || dt <= 0f) {
            return GentleNumberDistractionResult(ecosystem = ecosystem, tokens = tokens)
        }
        val settledNumbers = tokens.filter {
            it.isNumber &&
                it.isSettled &&
                !it.isBusyInMotion &&
                it.depthLane in MeadowLanePlacer.GENTLE_NUMBER_LANES
        }
        if (settledNumbers.isEmpty()) {
            return GentleNumberDistractionResult(
                ecosystem = ecosystem.copy(
                    gentlePlayfulNudgeCooldownSec = ecosystem.gentlePlayfulNudgeCooldownSec.coerceAtMost(4.5f),
                ),
                tokens = tokens,
            )
        }
        val nextCd = (ecosystem.gentlePlayfulNudgeCooldownSec - dt).coerceAtLeast(0f)
        if (nextCd > 0f) {
            return GentleNumberDistractionResult(
                ecosystem = ecosystem.copy(gentlePlayfulNudgeCooldownSec = nextCd),
                tokens = tokens,
            )
        }

        val chosen = settledNumbers[random.nextInt(settledNumbers.size)]
        val lane = chosen.depthLane
        val minX = MeadowLanePlacer.minXForLane(lane)
        val maxX = MeadowLanePlacer.maxXForLane(lane)
        val preferRight = when {
            chosen.normX <= minX + 0.08f -> true
            chosen.normX >= maxX - 0.08f -> false
            else -> random.nextBoolean()
        }
        val nudgeDir = if (preferRight) 1f else -1f
        val nudgeMag = 0.065f + random.nextFloat() * 0.025f
        val rawNudgedX = (chosen.normX + nudgeDir * nudgeMag).safeCoerceIn(minX, maxX)
        val otherXsInLane = tokens
            .filter { it.uid != chosen.uid && it.depthLane == lane }
            .map { it.normX }
        val safeNudgedX = MeadowLanePlacer.resolveSafeX(
            rawX = rawNudgedX,
            lane = lane,
            stage = treeStage,
            existingXInSameLane = otherXsInLane,
            obstacles = obstacles,
            cameraZoom = cameraZoom,
            aspectRatio = aspectRatio,
            tokenScale = MeadowLanePlacer.GENTLE_NUMBER_SCALE,
        ).safeCoerceIn(minX, maxX)

        val updatedTokens = tokens.map { t ->
            if (t.uid == chosen.uid) {
                t.copy(
                    normX = safeNudgedX,
                    normY = lane.groundY,
                    vx = nudgeDir * 0.10f,
                    vy = 0f,
                    depthLane = lane,
                    isSettled = false,
                    gentleShakeSec = GentleTokenFlight.WRONG_SHAKE_DURATION_SEC,
                )
            } else {
                t
            }
        }

        val activeCount = ecosystem.creatures.count { it.behavior != CreatureBehaviorState.FLEEING }
        val alreadyHasPasser = ecosystem.creatures.any { it.isPlayfulMeadowPasser && it.behavior != CreatureBehaviorState.FLEEING }
        val updatedCreatures = if (activeCount < GENTLE_MAX_ACTIVE_CREATURES && !alreadyHasPasser) {
            val passerKind = if (treeLevel >= 10) {
                listOf(EcosystemCreatureKind.WILD_BOAR, EcosystemCreatureKind.BEAVER, EcosystemCreatureKind.SNAIL)[random.nextInt(3)]
            } else {
                if (random.nextBoolean()) EcosystemCreatureKind.SNAIL else EcosystemCreatureKind.INCHWORM
            }
            val startX = (chosen.normX - nudgeDir * 0.14f).coerceIn(0.06f, 0.94f)
            ecosystem.creatures + EcosystemCreature(
                uid = nextUid(),
                kind = passerKind,
                depthLane = lane,
                normX = startX,
                normY = lane.groundY,
                facingRight = nudgeDir > 0f,
                behavior = CreatureBehaviorState.ROAMING,
                isPlayfulMeadowPasser = true,
            )
        } else {
            ecosystem.creatures
        }
        val didSpawnVisitor = updatedCreatures.size > ecosystem.creatures.size

        return GentleNumberDistractionResult(
            ecosystem = ecosystem.copy(
                creatures = updatedCreatures,
                gentlePlayfulNudgeCooldownSec = 6.0f + random.nextFloat() * 2.5f,
            ),
            tokens = updatedTokens,
            nudgedTokenUid = chosen.uid,
            visitorSpawned = didSpawnVisitor,
        )
    }

    fun onTapCreature(
        current: EcosystemState,
        uid: Long,
        cameraZoom: Float = 1.6f,
        treeCameraView: TreeCameraView = TreeCameraView.LOWER_ROOT,
        @Suppress("UNUSED_PARAMETER") treeLevel: Int = 1,
    ): EcosystemTapResult {
        val target = current.creatures.find { it.uid == uid } ?: return EcosystemTapResult(current, false)
        if (target.behavior == CreatureBehaviorState.FLEEING) return EcosystemTapResult(current, false)
        if (EntityWorldScaleConfig.shouldUseInsectLod(target.kind, cameraZoom, treeCameraView)) {
            return EcosystemTapResult(current, false)
        }

        val tappedEagle = target.kind == EcosystemCreatureKind.EAGLE
        val updated = current.creatures.mapNotNull { c ->
            when {
                c.uid == uid && c.behavior == CreatureBehaviorState.COCOONING -> null
                c.uid == uid -> {
                    val fleeRight = c.normX >= TreeGeometryHelper.TREE_CENTER_X
                    c.copy(
                        behavior = CreatureBehaviorState.FLEEING,
                        facingRight = fleeRight,
                        isAgitated = false,
                        attackPulse = 0f,
                    )
                }
                tappedEagle && c.kind == EcosystemCreatureKind.WOODPECKER && c.behavior != CreatureBehaviorState.FLEEING -> {
                    c.copy(
                        behavior = CreatureBehaviorState.FLEEING,
                        facingRight = !c.isLeftSideOfTree,
                        isAgitated = false,
                        attackPulse = 0f,
                    )
                }
                else -> c
            }
        }
        return EcosystemTapResult(
            state = current.copy(creatures = updated),
            handled = true,
            speechText = target.kind.shooSpeechVi,
            shooedCreaturePos = target.normX to target.normY,
            shooedKind = target.kind,
        )
    }

    fun onTapNest(current: EcosystemState, uid: Long): EcosystemTapResult {
        val target = current.nests.find { it.uid == uid } ?: return EcosystemTapResult(current, false)
        val remainingNests = current.nests.filterNot { it.uid == uid }
        val removedBeehive = target.kind == TreeNestKind.BEEHIVE &&
            remainingNests.none { it.kind == TreeNestKind.BEEHIVE }

        val updatedCreatures = if (removedBeehive) {
            current.creatures.map { c ->
                if (c.kind == EcosystemCreatureKind.FOREST_ELEPHANT && c.isAgitated) {
                    c.copy(
                        isAgitated = false,
                        depthLane = DepthLane.FAR_BACK,
                        normY = DepthLane.FAR_BACK.groundY,
                        behavior = CreatureBehaviorState.ROAMING,
                    )
                } else {
                    c
                }
            }
        } else {
            current.creatures
        }

        return EcosystemTapResult(
            state = current.copy(
                nests = remainingNests,
                creatures = updatedCreatures,
            ),
            handled = true,
            speechText = target.kind.clearSpeechVi,
        )
    }

    fun onTapSparrow(current: EcosystemState): EcosystemTapResult {
        val sp = current.sparrow ?: return EcosystemTapResult(current, false)
        if (sp.phase == SparrowPhase.SCARED_AWAY || sp.phase == SparrowPhase.LEAVING_HAPPY) {
            return EcosystemTapResult(current, false)
        }
        val rewardAt = if (!sp.hasDroppedReward) sp.normX to sp.normY else null
        return EcosystemTapResult(
            state = current.copy(
                sparrow = sp.copy(
                    phase = SparrowPhase.LEAVING_HAPPY,
                    hasDroppedReward = true,
                    perchedMushroomId = null,
                    facingRight = sp.normX >= 0.50f,
                ),
            ),
            handled = true,
            speechText = "Chíp chíp! Chim sẻ tặng bé hạt giống thưởng rồi!",
            spawnedRewardSeedAt = rewardAt,
        )
    }

    fun onTreeShake(current: EcosystemState): EcosystemState {
        val remainingNests = current.nests.filterNot { it.kind == TreeNestKind.BUTTERFLY_EGGS }
        val updatedCreatures = current.creatures.map { c ->
            val shouldFleeOnShake = (c.kind == EcosystemCreatureKind.WOODPECKER && c.behavior != CreatureBehaviorState.FLEEING) ||
                (c.kind == EcosystemCreatureKind.INCHWORM && (c.behavior == CreatureBehaviorState.ATTACKING_TREE || c.behavior == CreatureBehaviorState.CLIMBING_TRUNK)) ||
                (c.kind == EcosystemCreatureKind.SNAKE && c.behavior == CreatureBehaviorState.CLIMBING_TRUNK)
            if (shouldFleeOnShake) {
                c.copy(
                    behavior = CreatureBehaviorState.FLEEING,
                    facingRight = !c.isLeftSideOfTree,
                    attackPulse = 0f,
                )
            } else {
                c
            }
        }
        val updatedSparrow = current.sparrow?.let { sp ->
            if (sp.phase == SparrowPhase.PERCHED && (!sp.isGroundPerchedBehindTree || sp.perchedMushroomId != null)) {
                sp.copy(
                    phase = SparrowPhase.SCARED_AWAY,
                    perchedMushroomId = null,
                    facingRight = sp.normX >= TreeGeometryHelper.TREE_CENTER_X,
                )
            } else {
                sp
            }
        }
        return current.copy(
            creatures = updatedCreatures,
            nests = remainingNests,
            sparrow = updatedSparrow,
        )
    }

    /**
     * Resets `hiddenHealth = 100f` upon leveling up or stepping to a new tree level, pruning
     * higher-level species and shortening cooldowns so the new stage's creatures appear promptly.
     */
    fun onTreeLevelChanged(current: EcosystemState, newTreeLevel: Int): EcosystemState {
        val validCreatures = current.creatures.filter { isKindUnlockedForLevel(it.kind, newTreeLevel) }
        val validNests = current.nests.filter { isNestUnlockedForLevel(it.kind, newTreeLevel) }
        val beehiveUnlocked = isNestUnlockedForLevel(TreeNestKind.BEEHIVE, newTreeLevel)
        return current.copy(
            creatures = validCreatures,
            nests = validNests,
            hiddenHealth = MAX_HIDDEN_HEALTH,
            lodBeeAppearanceCount = if (beehiveUnlocked) current.lodBeeAppearanceCount else 0,
            countedLodBeeUids = if (beehiveUnlocked) current.countedLodBeeUids else emptySet(),
            groundSpawnCooldownSec = minOf(current.groundSpawnCooldownSec, 2.0f),
            woodpeckerCooldownSec = if (newTreeLevel >= 8) minOf(current.woodpeckerCooldownSec, 2.5f) else 5.0f,
            eagleCooldownSec = if (newTreeLevel >= 9) minOf(current.eagleCooldownSec, 24.0f) else 90.0f,
            trunkBeastCooldownSec = if (newTreeLevel >= 10) minOf(current.trunkBeastCooldownSec, 3.0f) else 6.5f,
            bearCooldownSec = if (newTreeLevel >= 10) minOf(current.bearCooldownSec, 3.5f) else 8.0f,
            giraffeCooldownSec = if (newTreeLevel >= 8) minOf(current.giraffeCooldownSec, 3.5f) else 7.0f,
            elephantCooldownSec = if (newTreeLevel >= 12) minOf(current.elephantCooldownSec, 3.0f) else 8.0f,
            rhinoCooldownSec = if (newTreeLevel >= RhinoBehaviorEngine.UNLOCK_TREE_LEVEL) minOf(current.rhinoCooldownSec, 3.0f) else 7.5f,
        )
    }

    fun creatureVisualHeightNorm(
        kind: EcosystemCreatureKind,
        cameraZoom: Float,
        lane: DepthLane = DepthLane.TREE_LEVEL,
    ): Float = EntityWorldScaleConfig.computeDisplaySizeDp(
        baseWorldUnits = EntityWorldScaleConfig.baseWorldUnitsFor(kind),
        cameraZoom = cameraZoom,
        screenHeightDp = EntityWorldScaleConfig.REFERENCE_SCREEN_HEIGHT_DP,
        depthScaleFactor = lane.scaleFactor,
    ) / EntityWorldScaleConfig.REFERENCE_SCREEN_HEIGHT_DP

    /**
     * Exact normalized horizontal distance from the tree bark edge (`TREE_CENTER_X ± trunkHalfW`)
     * to a creature's anchor center so its snout, teeth, tusks, claws, or body touches the bark
     * cleanly across any viewport aspect ratio without floating air gaps.
     */
    fun trunkContactOffsetNormX(
        kind: EcosystemCreatureKind,
        cameraZoom: Float,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        lane: DepthLane = DepthLane.TREE_LEVEL,
    ): Float {
        val safeAspect = aspectRatio.coerceIn(1.2f, 2.5f)
        val frontReachRatio = when (kind) {
            EcosystemCreatureKind.INCHWORM -> 0.18f
            EcosystemCreatureKind.ANT -> 0.24f
            EcosystemCreatureKind.SNAIL -> 0.30f
            EcosystemCreatureKind.WOODPECKER -> 0.175f
            EcosystemCreatureKind.SNAKE -> 0.10f
            EcosystemCreatureKind.BEAVER -> 0.27f
            EcosystemCreatureKind.WILD_BOAR -> 0.30f
            EcosystemCreatureKind.TIGER_LEOPARD -> 0.31f
            EcosystemCreatureKind.FOREST_BEAR -> 0.31f
            EcosystemCreatureKind.RHINO -> 0.32f
            EcosystemCreatureKind.FOREST_ELEPHANT -> 0.33f
            EcosystemCreatureKind.GIRAFFE -> 0.27f
            EcosystemCreatureKind.EAGLE -> 0.28f
        }
        return (creatureVisualHeightNorm(kind, cameraZoom, lane) * frontReachRatio) / safeAspect
    }

    private fun stepPerchedSparrowRandomHops(
        sparrow: RewardSparrowState,
        remSec: Float,
        dt: Float,
        minBoundX: Float,
        maxBoundX: Float,
        trunkHalfW: Float,
        canopyY: Float,
        canopyRx: Float,
        canopyRy: Float,
        otherAnimals: List<AnimalOccupancy>,
        random: Random,
    ): RewardSparrowState {
        val dtMs = (dt * 1000f).coerceIn(0f, 100f)
        val hopArcHeight = if (sparrow.isGroundPerchedBehindTree) 0.011f else 0.013f

        if (sparrow.jumpPlayback.phase == BirdJumpAnimPhase.IDLE_STANDING) {
            val nextPause = sparrow.hopPauseRemainingSec - dt
            if (nextPause > 0f) {
                val curiousTurn = sparrow.hopPauseRemainingSec > 0.45f &&
                    nextPause <= 0.45f &&
                    random.nextFloat() < 0.30f
                val nextFacing = if (curiousTurn) !sparrow.facingRight else sparrow.facingRight
                return sparrow.copy(
                    normX = sparrow.hopTargetX,
                    normY = sparrow.hopTargetY,
                    targetX = sparrow.hopTargetX,
                    targetY = sparrow.hopTargetY,
                    hopStartX = sparrow.hopTargetX,
                    hopStartY = sparrow.hopTargetY,
                    hopAltitudeNormY = 0f,
                    facingRight = nextFacing,
                    hopPreferredDir = if (nextFacing) 1 else -1,
                    hopPauseRemainingSec = nextPause,
                    perchRemainingSec = remSec,
                )
            }

            // Start a randomized continuous hop burst (0..2 repeat loops between HOP_START and HOP_STOP -> 2..4 hops)
            val repeatLoops = random.nextInt(3)
            val (nextTargetX, nextTargetY, chosenDir) = pickNextSparrowHopTarget(
                isGround = sparrow.isGroundPerchedBehindTree,
                fromX = sparrow.hopTargetX,
                fromY = sparrow.hopTargetY,
                preferredDir = sparrow.hopPreferredDir,
                isBurstStart = true,
                minBoundX = minBoundX,
                maxBoundX = maxBoundX,
                trunkHalfW = trunkHalfW,
                canopyY = canopyY,
                canopyRx = canopyRx,
                canopyRy = canopyRy,
                otherAnimals = otherAnimals,
                random = random,
            )
            val stepRes = BirdJumpStateMachine.step(
                current = sparrow.jumpPlayback,
                dtMs = dtMs,
                keepHopping = true,
            )
            val airT = BirdJumpStateMachine.airborneProgress(stepRes.state)
            val altY = if (airT > 0f && airT < 1f) {
                kotlin.math.sin(airT * Math.PI).toFloat() * hopArcHeight
            } else {
                0f
            }
            val startX = sparrow.hopTargetX
            val startY = sparrow.hopTargetY
            return sparrow.copy(
                normX = startX + (nextTargetX - startX) * airT,
                normY = startY + (nextTargetY - startY) * airT - altY,
                targetX = nextTargetX,
                targetY = nextTargetY,
                facingRight = chosenDir >= 0,
                jumpPlayback = stepRes.state,
                hopStartX = startX,
                hopStartY = startY,
                hopTargetX = nextTargetX,
                hopTargetY = nextTargetY,
                hopAltitudeNormY = altY,
                hopPauseRemainingSec = 0f,
                hopBurstLoopsRemaining = repeatLoops,
                hopPreferredDir = chosenDir,
                perchRemainingSec = remSec,
            )
        }

        val keepHopping = sparrow.hopBurstLoopsRemaining > 0
        val stepRes = BirdJumpStateMachine.step(
            current = sparrow.jumpPlayback,
            dtMs = dtMs,
            keepHopping = keepHopping,
        )

        if (stepRes.finishedBurstToIdle) {
            return sparrow.copy(
                normX = sparrow.hopTargetX,
                normY = sparrow.hopTargetY,
                targetX = sparrow.hopTargetX,
                targetY = sparrow.hopTargetY,
                jumpPlayback = stepRes.state,
                hopStartX = sparrow.hopTargetX,
                hopStartY = sparrow.hopTargetY,
                hopAltitudeNormY = 0f,
                hopPauseRemainingSec = 0.85f + random.nextFloat() * 1.25f,
                hopBurstLoopsRemaining = 0,
                perchRemainingSec = remSec,
            )
        }

        var startX = sparrow.hopStartX
        var startY = sparrow.hopStartY
        var targetX = sparrow.hopTargetX
        var targetY = sparrow.hopTargetY
        var facingRight = sparrow.facingRight
        var preferredDir = sparrow.hopPreferredDir
        var loopsRem = sparrow.hopBurstLoopsRemaining

        if (stepRes.startedNewHopCycle) {
            startX = sparrow.hopTargetX
            startY = sparrow.hopTargetY
            val (nextTargetX, nextTargetY, chosenDir) = pickNextSparrowHopTarget(
                isGround = sparrow.isGroundPerchedBehindTree,
                fromX = startX,
                fromY = startY,
                preferredDir = preferredDir,
                isBurstStart = false,
                minBoundX = minBoundX,
                maxBoundX = maxBoundX,
                trunkHalfW = trunkHalfW,
                canopyY = canopyY,
                canopyRx = canopyRx,
                canopyRy = canopyRy,
                otherAnimals = otherAnimals,
                random = random,
            )
            targetX = nextTargetX
            targetY = nextTargetY
            preferredDir = chosenDir
            facingRight = chosenDir >= 0
            if (stepRes.state.phase == BirdJumpAnimPhase.HOP_LOOP) {
                loopsRem = (loopsRem - 1).coerceAtLeast(0)
            }
        }

        val airT = BirdJumpStateMachine.airborneProgress(stepRes.state)
        val altY = if (airT > 0f && airT < 1f) {
            kotlin.math.sin(airT * Math.PI).toFloat() * hopArcHeight
        } else {
            0f
        }
        return sparrow.copy(
            normX = startX + (targetX - startX) * airT,
            normY = startY + (targetY - startY) * airT - altY,
            targetX = targetX,
            targetY = targetY,
            facingRight = facingRight,
            jumpPlayback = stepRes.state,
            hopStartX = startX,
            hopStartY = startY,
            hopTargetX = targetX,
            hopTargetY = targetY,
            hopAltitudeNormY = altY,
            hopBurstLoopsRemaining = loopsRem,
            hopPreferredDir = preferredDir,
            perchRemainingSec = remSec,
        )
    }

    internal fun pickNextSparrowHopTarget(
        isGround: Boolean,
        fromX: Float,
        fromY: Float,
        preferredDir: Int,
        isBurstStart: Boolean,
        minBoundX: Float,
        maxBoundX: Float,
        trunkHalfW: Float = 0.06f,
        canopyY: Float,
        canopyRx: Float,
        canopyRy: Float,
        otherAnimals: List<AnimalOccupancy>,
        random: Random,
    ): Triple<Float, Float, Int> {
        val baseDir = if (preferredDir >= 0) 1 else -1
        val safeFromX = if (fromX.isFinite()) fromX else TreeGeometryHelper.TREE_CENTER_X
        val safeFromY = if (fromY.isFinite()) fromY else DepthLane.FAR_BACK.groundY
        if (isGround) {
            val rawMinX = maxOf(minBoundX + 0.08f, 0.16f)
            val rawMaxX = minOf(maxBoundX - 0.08f, 0.84f)
            val (screenMinX, screenMaxX) = when {
                rawMaxX > rawMinX + 0.02f -> rawMinX to rawMaxX
                maxBoundX > minBoundX + 0.02f -> {
                    val fbMin = minBoundX.safeCoerceIn(0.16f, 0.84f)
                    val fbMax = maxBoundX.safeCoerceIn(0.16f, 0.84f)
                    if (fbMax > fbMin + 0.02f) fbMin to fbMax else 0.16f to 0.84f
                }
                else -> 0.16f to 0.84f
            }

            // Build valid left/right trunk-avoidance zones; only include a zone if max > min + 0.02f.
            val safeTrunkHalf = if (trunkHalfW.isFinite()) trunkHalfW.coerceAtLeast(0f) else 0f
            val leftMax = minOf(TreeGeometryHelper.TREE_CENTER_X - safeTrunkHalf - 0.03f, screenMaxX)
            val rightMin = maxOf(TreeGeometryHelper.TREE_CENTER_X + safeTrunkHalf + 0.03f, screenMinX)
            val validZones = buildList {
                if (leftMax > screenMinX + 0.02f) add(screenMinX to leftMax)
                if (screenMaxX > rightMin + 0.02f) add(rightMin to screenMaxX)
            }
            val (minX, maxX) = when {
                validZones.isEmpty() -> screenMinX to screenMaxX // Safe fallback inside [0.16f..0.84f]
                validZones.size == 1 -> validZones.first()
                else -> {
                    val leftZone = validZones[0]
                    val rightZone = validZones[1]
                    if (abs(safeFromX - (leftZone.first + leftZone.second) * 0.5f) <=
                        abs(safeFromX - (rightZone.first + rightZone.second) * 0.5f)
                    ) {
                        leftZone
                    } else {
                        rightZone
                    }
                }
            }

            val dir = when {
                safeFromX <= minX + 0.045f -> 1
                safeFromX >= maxX - 0.045f -> -1
                isBurstStart && random.nextFloat() < 0.35f -> -baseDir
                !isBurstStart && random.nextFloat() < 0.12f -> -baseDir
                else -> baseDir
            }
            val stride = 0.052f + random.nextFloat() * 0.040f
            val farBackAnimals = otherAnimals.filter { it.lane == DepthLane.FAR_BACK }
            val sparrowHalf = 0.070f * DepthLane.FAR_BACK.depthScale
            val primaryX = (safeFromX + dir * stride).safeCoerceIn(minX, maxX)
            val primaryClear = farBackAnimals.none { occ ->
                abs(primaryX - occ.normX) < (sparrowHalf + occ.halfWidth) * 0.82f
            }
            val (resolvedX, resolvedDir) = if (primaryClear) {
                primaryX to dir
            } else {
                val revDir = -dir
                val revX = (safeFromX + revDir * stride).safeCoerceIn(minX, maxX)
                val revClear = farBackAnimals.none { occ ->
                    abs(revX - occ.normX) < (sparrowHalf + occ.halfWidth) * 0.82f
                }
                if (revClear) revX to revDir else ((safeFromX + dir * stride * 0.55f).safeCoerceIn(minX, maxX) to dir)
            }
            return Triple(resolvedX, DepthLane.FAR_BACK.groundY, resolvedDir)
        }

        // Canopy branch hopping inside lush foliage ellipse (supports negative WorldSpace canopyY on Lv 8..16!)
        val safeRx = if (canopyRx.isFinite()) canopyRx.coerceAtLeast(0.14f) else 0.14f
        val safeRy = if (canopyRy.isFinite()) canopyRy.coerceAtLeast(0.10f) else 0.10f
        val safeCanopyY = if (canopyY.isFinite()) canopyY else safeFromY
        val rawMinX = (TreeGeometryHelper.TREE_CENTER_X - safeRx * 0.68f).coerceAtLeast(0.20f)
        val rawMaxX = (TreeGeometryHelper.TREE_CENTER_X + safeRx * 0.68f).coerceAtMost(0.80f)
        val (minX, maxX) = if (rawMaxX > rawMinX + 0.02f) rawMinX to rawMaxX else 0.16f to 0.84f

        val rawMinY = safeCanopyY - safeRy * 0.26f
        val rawMaxY = (safeCanopyY + safeRy * 0.28f).coerceAtMost(TreeGeometryHelper.TREE_GROUND_Y - 0.14f)
        val (minY, maxY) = if (rawMaxY > rawMinY + 0.02f) {
            rawMinY to rawMaxY
        } else {
            val anchorY = safeCanopyY.coerceAtMost(TreeGeometryHelper.TREE_GROUND_Y - 0.16f)
            (anchorY - 0.02f) to (anchorY + 0.02f)
        }

        val dir = when {
            safeFromX <= minX + 0.040f -> 1
            safeFromX >= maxX - 0.040f -> -1
            isBurstStart && random.nextFloat() < 0.35f -> -baseDir
            !isBurstStart && random.nextFloat() < 0.15f -> -baseDir
            else -> baseDir
        }
        val strideX = 0.044f + random.nextFloat() * 0.042f
        val deltaY = (random.nextFloat() * 2f - 1f) * (safeRy * 0.18f).safeCoerceIn(0.010f, 0.030f)
        var candX = (safeFromX + dir * strideX).safeCoerceIn(minX, maxX)
        var candY = (safeFromY + deltaY).safeCoerceIn(minY, maxY)

        // Keep comfortably inside canopy silhouette
        val nx = (candX - TreeGeometryHelper.TREE_CENTER_X) / safeRx
        val ny = (candY - safeCanopyY) / safeRy
        val ellipSq = nx * nx + ny * ny
        if (ellipSq > 0.76f) {
            val shrink = kotlin.math.sqrt(0.76f / ellipSq)
            candX = (TreeGeometryHelper.TREE_CENTER_X + (candX - TreeGeometryHelper.TREE_CENTER_X) * shrink).safeCoerceIn(minX, maxX)
            candY = (safeCanopyY + (candY - safeCanopyY) * shrink).safeCoerceIn(minY, maxY)
        }
        return Triple(candX, candY, dir)
    }

    private fun convergeYTowardTarget(
        currentY: Float,
        targetY: Float,
        remainingAbsDx: Float,
        speedX: Float,
        dt: Float,
    ): Float {
        val dy = targetY - currentY
        if (abs(dy) <= 0.002f) return targetY
        val remTime = (remainingAbsDx / speedX.coerceAtLeast(0.01f)).coerceAtLeast(dt)
        val stepFrac = (dt / remTime).coerceIn(0f, 1f)
        return currentY + dy * stepFrac
    }

    private fun createFallingFoliageLeaf(
        nextUid: () -> Long,
        normX: Float,
        normY: Float,
        isYellowed: Boolean = true,
        isDryBrown: Boolean = false,
        random: Random,
    ): FallingLeaf = FallingLeaf(
        uid = nextUid(),
        normX = normX.coerceIn(0.16f, 0.84f),
        normY = normY.coerceIn(-2.20f, 0.70f),
        vx = (random.nextFloat() - 0.5f) * 0.16f,
        vy = 0.13f + random.nextFloat() * 0.09f,
        alpha = 1f,
        isYellowed = isYellowed,
        isDryBrown = isDryBrown,
    )
}

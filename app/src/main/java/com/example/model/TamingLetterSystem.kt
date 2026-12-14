package com.example.model

import kotlin.random.Random

/**
 * Defines a tameable animal unlocked from Tree Level 7 onward.
 * Players spell [requiredLetters] (from the 29-letter Vietnamese alphabet) in the right-edge mini panel
 * to tame the animal and welcome it permanently under the Knowledge Tree.
 */
data class TameableAnimal(
    val id: String,
    val species: SpeciesId,
    val displayNameVi: String,
    val spellingWordDisplay: String,
    val requiredLetters: List<String>,
    val wordBreakAfterIndex: Int? = null,
    val unlockAtLevel: Int = TamingCatalog.UNLOCK_TREE_LEVEL,
    val perkHintVi: String,
)

enum class TamingPanelMode {
    GRID,
    SPELLING,
}

/**
 * UI state for the two-step right-edge animal taming/summoning panel (Icon Grid -> Spelling Board).
 */
data class TamingPanelState(
    val isOpen: Boolean = false,
    val panelMode: TamingPanelMode = TamingPanelMode.GRID,
    val targetAnimalId: String = "",
    val filledSlots: List<String?> = emptyList(),
    val lastFilledSlotIndex: Int? = null,
    val lastFilledTrigger: Int = 0,
    val wrongTapLetter: String? = null,
    val wrongTapTrigger: Int = 0,
    val lockedShakeAnimalId: String? = null,
    val lockedShakeTrigger: Int = 0,
    val lockedMissingHintVi: String? = null,
    val successAnimal: TameableAnimal? = null,
    val nextRequiredLetter: String? = null,
)

/**
 * Computed presentation status for one animal cell inside the Taming/Summoning icon grid.
 */
data class TamingGridEntry(
    val animal: TameableAnimal,
    val isReadyToSummon: Boolean,
    val isStoredRecall: Boolean,
    val isAlreadyTamed: Boolean,
    val isRepeatableAvailable: Boolean,
    val matchedCount: Int,
    val missingLetters: List<String>,
)

/**
 * Brief floating letter burst shown when a Sparrow-dropped magic seed pops open into a random letter.
 */
data class SeedLetterPop(
    val uid: Long,
    val letterChar: String,
    val normX: Float,
    val normY: Float,
    val lifeSec: Float = 0f,
    val maxLifeSec: Float = 1.35f,
)

object TamingCatalog {
    const val UNLOCK_TREE_LEVEL = 7

    val allAnimals: List<TameableAnimal> = listOf(
        TameableAnimal(
            id = "tame_frog",
            species = SpeciesId.SMALL_FROG,
            displayNameVi = "Ếch xanh",
            spellingWordDisplay = "ẾCH",
            requiredLetters = listOf("Ê", "C", "H"),
            unlockAtLevel = 7,
            perkHintVi = "Bắt bọ rơi số giúp Cây Tri Thức lớn nhanh!",
        ),
        TameableAnimal(
            id = "tame_woodpecker",
            species = SpeciesId.WOODPECKER,
            displayNameVi = "Gõ kiến xanh",
            spellingWordDisplay = "GÕ KIẾN",
            requiredLetters = listOf("G", "O", "K", "I", "Ê", "N"),
            wordBreakAfterIndex = 1,
            unlockAtLevel = 7,
            perkHintVi = "Canh gốc cây và chặn 50% đàn kiến đào rễ!",
        ),
        TameableAnimal(
            id = "tame_rabbit",
            species = SpeciesId.WHITE_RABBIT,
            displayNameVi = "Thỏ trắng",
            spellingWordDisplay = "THỎ",
            requiredLetters = listOf("T", "H", "O"),
            unlockAtLevel = 7,
            perkHintVi = "Bạn thỏ dễ thương vui đùa dưới gốc cây!",
        ),
        TameableAnimal(
            id = "tame_squirrel",
            species = SpeciesId.SQUIRREL,
            displayNameVi = "Sóc nâu",
            spellingWordDisplay = "SÓC",
            requiredLetters = listOf("S", "O", "C"),
            unlockAtLevel = 7,
            perkHintVi = "Ngồi trên tán lá, định kỳ chạy xuống nhặt đúng số nhỏ nhất nạp vào cây!",
        ),
        TameableAnimal(
            id = "tame_turtle",
            species = SpeciesId.TORTOISE,
            displayNameVi = "Rùa cạn",
            spellingWordDisplay = "RÙA",
            requiredLetters = listOf("R", "U", "A"),
            unlockAtLevel = 9,
            perkHintVi = "Cụ rùa hiền hậu bảo vệ thảm cỏ xanh!",
        ),
        TameableAnimal(
            id = "tame_parrot",
            species = SpeciesId.PARROT,
            displayNameVi = "Chim vẹt",
            spellingWordDisplay = "VẸT",
            requiredLetters = listOf("V", "E", "T"),
            unlockAtLevel = 10,
            perkHintVi = "Chim vẹt rực rỡ hót vang quanh tán lá!",
        ),
        TameableAnimal(
            id = "tame_owl",
            species = SpeciesId.OWL,
            displayNameVi = "Cú mèo",
            spellingWordDisplay = "CÚ MÈO",
            requiredLetters = listOf("C", "U", "M", "E", "O"),
            wordBreakAfterIndex = 1,
            unlockAtLevel = 11,
            perkHintVi = "Cú mèo thông thái canh gác Cây Tri Thức!",
        ),
        TameableAnimal(
            id = "tame_kitten",
            species = SpeciesId.KITTEN,
            displayNameVi = "Mèo con",
            spellingWordDisplay = "MÈO",
            requiredLetters = listOf("M", "E", "O"),
            unlockAtLevel = 12,
            perkHintVi = "Mèo con tinh nghịch nô đùa dưới gốc cây!",
        ),
        TameableAnimal(
            id = "tame_puppy",
            species = SpeciesId.PUPPY,
            displayNameVi = "Cún con",
            spellingWordDisplay = "CÚN",
            requiredLetters = listOf("C", "U", "N"),
            unlockAtLevel = 13,
            perkHintVi = "Cún con trung thành vẫy đuôi chào bé!",
        ),
        TameableAnimal(
            id = "tame_chameleon",
            species = SpeciesId.CHAMELEON,
            displayNameVi = "Tắc kè hoa",
            spellingWordDisplay = "TẮC KÈ",
            requiredLetters = listOf("T", "Ă", "C", "K", "E"),
            wordBreakAfterIndex = 2,
            unlockAtLevel = 14,
            perkHintVi = "Tắc kè đổi màu sắc cầu vồng mỗi khi chạm!",
        ),
    )

    /** All unique letters appearing across every tameable / summonable animal name. */
    val allAnimalNameLetters: List<String> = allAnimals
        .flatMap { it.requiredLetters }
        .distinct()

    const val REPEATABLE_FROG_ID = "tame_frog"

    fun isRepeatableAnimal(animalId: String): Boolean = animalId == REPEATABLE_FROG_ID

    fun isTamingUnlocked(treeLevel: Int): Boolean = treeLevel >= UNLOCK_TREE_LEVEL

    fun byId(id: String): TameableAnimal? = allAnimals.find { it.id == id }

    /**
     * Returns untamed animals unlocked at [treeLevel], placing any previously tamed animals stored as letters
     * after tree rebirth ([storedTamedIds]) first so they can be recalled immediately once Level 7 unlocks.
     * Also keeps `"tame_frog"` repeatable whenever [tamedFrogCount] < [maxTamedFrogs] so players can summon
     * multiple tamed frogs (always starting fresh as Ếch con).
     */
    fun availableUntamedAnimals(
        treeLevel: Int,
        tamedIds: Set<String>,
        storedTamedIds: Set<String> = emptySet(),
        tamedFrogCount: Int = 0,
        maxTamedFrogs: Int = FrogDuelRules.MAX_TAMED_FROGS,
    ): List<TameableAnimal> {
        val storedRecall = allAnimals.filter { it.id in storedTamedIds && it.id !in tamedIds }
        val unlocked = allAnimals.filter {
            it.unlockAtLevel <= treeLevel && it.id !in tamedIds && it.id !in storedTamedIds
        }
        val extraFrog = if (
            treeLevel >= UNLOCK_TREE_LEVEL &&
            REPEATABLE_FROG_ID in tamedIds &&
            REPEATABLE_FROG_ID !in storedTamedIds &&
            tamedFrogCount < maxTamedFrogs
        ) {
            byId(REPEATABLE_FROG_ID)
        } else {
            null
        }
        val combined = storedRecall + unlocked + listOfNotNull(extraFrog)
        if (combined.isNotEmpty()) return combined
        val nextUpcoming = allAnimals.firstOrNull { it.id !in tamedIds }
        return listOfNotNull(nextUpcoming)
    }

    /**
     * Primary suggested target animal for the right-edge icon & weighted letter drops.
     * Even before Level 7, returns the first untamed milestone animal so letter drops already prepare the player.
     */
    fun suggestedTarget(
        treeLevel: Int,
        tamedIds: Set<String>,
        storedTamedIds: Set<String> = emptySet(),
        tamedFrogCount: Int = 0,
        maxTamedFrogs: Int = FrogDuelRules.MAX_TAMED_FROGS,
    ): TameableAnimal? {
        val effectiveLevel = maxOf(treeLevel, UNLOCK_TREE_LEVEL)
        return availableUntamedAnimals(
            treeLevel = effectiveLevel,
            tamedIds = tamedIds,
            storedTamedIds = storedTamedIds,
            tamedFrogCount = tamedFrogCount,
            maxTamedFrogs = maxTamedFrogs,
        ).firstOrNull()
    }

    /** Returns the list of letters still needed to spell [animal], respecting duplicate counts. */
    fun missingLettersFor(animal: TameableAnimal, letterCounts: Map<String, Int>): List<String> {
        val remaining = letterCounts.toMutableMap()
        val missing = mutableListOf<String>()
        for (req in animal.requiredLetters) {
            val have = remaining[req] ?: 0
            if (have > 0) {
                remaining[req] = have - 1
            } else {
                missing += req
            }
        }
        return missing
    }

    /** Number of slots of [animal] that can currently be filled from [letterCounts]. */
    fun matchedLetterCount(animal: TameableAnimal, letterCounts: Map<String, Int>): Int =
        animal.requiredLetters.size - missingLettersFor(animal, letterCounts).size

    fun canCompleteTaming(animal: TameableAnimal, letterCounts: Map<String, Int>): Boolean =
        missingLettersFor(animal, letterCounts).isEmpty()

    /**
     * Builds the complete icon grid for the Taming/Summoning panel:
     * - Full color when the player already has enough letters (or stored old friend after rebirth) to summon/tame.
     * - Uniform gray mask when letters are still missing (tapping shakes & announces missing letters without opening board).
     */
    fun buildGridEntries(
        tamedIds: Set<String>,
        storedTamedIds: Set<String>,
        letterCounts: Map<String, Int>,
        tamedFrogCount: Int = 0,
        maxTamedFrogs: Int = FrogDuelRules.MAX_TAMED_FROGS,
    ): List<TamingGridEntry> {
        val raw = allAnimals.mapIndexed { index, animal ->
            val isStoredRecall = animal.id in storedTamedIds && animal.id !in tamedIds
            val isRepeatableAvailable = isRepeatableAnimal(animal.id) &&
                animal.id in tamedIds &&
                tamedFrogCount < maxTamedFrogs
            val isAlreadyTamed = animal.id in tamedIds && !isRepeatableAvailable
            val missing = missingLettersFor(animal, letterCounts)
            val matched = animal.requiredLetters.size - missing.size
            val isReady = !isAlreadyTamed && (isStoredRecall || missing.isEmpty())
            index to TamingGridEntry(
                animal = animal,
                isReadyToSummon = isReady,
                isStoredRecall = isStoredRecall,
                isAlreadyTamed = isAlreadyTamed,
                isRepeatableAvailable = isRepeatableAvailable,
                matchedCount = matched,
                missingLetters = missing,
            )
        }
        return raw
            .sortedWith(
                compareByDescending<Pair<Int, TamingGridEntry>> { it.second.isStoredRecall }
                    .thenByDescending { it.second.isReadyToSummon }
                    .thenBy { it.second.isAlreadyTamed }
                    .thenBy { it.first },
            )
            .map { it.second }
    }

    fun formatMissingLettersHint(animal: TameableAnimal, letterCounts: Map<String, Int>): String {
        val missing = missingLettersFor(animal, letterCounts)
        if (missing.isEmpty()) return "Đã đủ chữ để gọi ${animal.displayNameVi}!"
        return "Còn thiếu chữ ${missing.joinToString(", ")} để gọi ${animal.displayNameVi}!"
    }

    /** Computes remaining available letters in the mini tray after subtracting letters placed in [filledSlots]. */
    fun availableTrayLetters(
        letterCounts: Map<String, Int>,
        filledSlots: List<String?>,
    ): Map<String, Int> {
        val available = letterCounts.filterValues { it > 0 }.toMutableMap()
        filledSlots.filterNotNull().forEach { placed ->
            val current = available[placed] ?: 0
            if (current <= 1) {
                available.remove(placed)
            } else {
                available[placed] = current - 1
            }
        }
        return available
    }

    /** Confusable Vietnamese diacritic letter groups for SUPER-mode spelling challenges. */
    private val diacriticSiblingMap: Map<String, List<String>> = mapOf(
        "A" to listOf("Ă", "Â"),
        "Ă" to listOf("A", "Â"),
        "Â" to listOf("A", "Ă"),
        "E" to listOf("Ê"),
        "Ê" to listOf("E"),
        "O" to listOf("Ô", "Ơ"),
        "Ô" to listOf("O", "Ơ"),
        "Ơ" to listOf("O", "Ô"),
        "U" to listOf("Ư"),
        "Ư" to listOf("U"),
        "D" to listOf("Đ"),
        "Đ" to listOf("D"),
        "C" to listOf("K", "G"),
        "K" to listOf("C", "H"),
        "S" to listOf("X"),
        "X" to listOf("S"),
        "T" to listOf("Đ", "H"),
        "N" to listOf("M", "L"),
        "M" to listOf("N"),
    )

    private val fallbackSuperDecoys: List<String> = listOf("Ă", "Â", "Ê", "Ô", "Ơ", "Ư", "Đ", "X", "P", "Q")

    /**
     * Builds the ordered list of `(letter, count)` entries shown in the Animal Taming spelling tray:
     * - GENTLE / DEFAULT: player's available letters, with needed letters sorted first for clarity.
     * - SUPER: injects 2–3 confusable decoy letters (prioritizing Vietnamese diacritic lookalikes
     *   such as Ă/Â/Ê/Ô/Ơ/Ư/Đ not belonging to [target]) and shuffles deterministically so children
     *   must identify exact letters and diacritics without hints.
     */
    fun buildDisplayTrayLetters(
        target: TameableAnimal,
        letterCounts: Map<String, Int>,
        filledSlots: List<String?>,
        mode: ParentDifficultyMode = ParentDifficultyMode.DEFAULT,
    ): List<Pair<String, Int>> {
        val available = availableTrayLetters(letterCounts, filledSlots)
        val tuning = DifficultyTuningCatalog.forMode(mode)
        if (tuning.tamingDecoyLetterCount <= 0) {
            val neededSet = target.requiredLetters.toSet()
            return available.entries
                .sortedWith(
                    compareByDescending<Map.Entry<String, Int>> { it.key in neededSet }
                        .thenBy { it.key },
                )
                .map { it.key to it.value }
        }

        val combined = available.toMutableMap()
        val forbidden = target.requiredLetters.toSet() + combined.keys
        val preferredDecoys = target.requiredLetters
            .flatMap { diacriticSiblingMap[it].orEmpty() }
            .distinct()
            .filter { it !in forbidden }
        val extraDecoys = fallbackSuperDecoys.filter { it !in forbidden && it !in preferredDecoys }
        val decoyPool = (preferredDecoys + extraDecoys).take(tuning.tamingDecoyLetterCount)
        decoyPool.forEach { decoy ->
            combined[decoy] = 1
        }
        val seed = target.id.hashCode().toLong() * 31L + 7919L
        return combined.entries
            .sortedBy { it.key }
            .map { it.key to it.value }
            .shuffled(Random(seed))
    }

    /** Finds the first empty slot index in [animal] matching [letter], or -1 if none. */
    fun findNextEmptySlotForLetter(
        animal: TameableAnimal,
        filledSlots: List<String?>,
        letter: String,
    ): Int {
        val normalized = letter.uppercase()
        for (i in animal.requiredLetters.indices) {
            if (filledSlots.getOrNull(i) == null && animal.requiredLetters[i] == normalized) {
                return i
            }
        }
        return -1
    }

    /** Returns the 0-based index of the leftmost unfilled slot for [animal], or -1 if all slots are filled. */
    fun nextEmptySlotIndex(
        animal: TameableAnimal,
        filledSlots: List<String?>,
    ): Int {
        for (i in animal.requiredLetters.indices) {
            if (filledSlots.getOrNull(i) == null) return i
        }
        return -1
    }

    /** Returns the target letter corresponding to the leftmost unfilled slot, or null if complete. */
    fun nextRequiredLetter(
        animal: TameableAnimal,
        filledSlots: List<String?>,
    ): String? {
        val idx = nextEmptySlotIndex(animal, filledSlots)
        return if (idx in animal.requiredLetters.indices) animal.requiredLetters[idx] else null
    }

    /** Formats the gentle Vietnamese TTS prompt for finding [letter] using [KnowledgeCatalog.letterSpokenName]. */
    fun formatFindLetterPromptVi(letter: String): String {
        val spoken = KnowledgeCatalog.letterSpokenName(letter)
        val normalizedBody = spoken.replaceFirstChar { it.lowercase() }
        return "Bé tìm $normalizedBody nhé!"
    }

    /**
     * Collects all name letters for every currently active tamed animal when the dead tree is replanted,
     * so every tamed animal turns cleanly into the letters of its name.
     */
    fun collectLettersForRebirth(
        activeTamedAnimalIds: Set<String>,
        activeTamedFrogCount: Int,
        hasActiveGreenWoodpecker: Boolean,
    ): Pair<Set<String>, List<String>> {
        val storedIds = activeTamedAnimalIds.toMutableSet()
        if (activeTamedFrogCount > 0) storedIds += "tame_frog"
        if (hasActiveGreenWoodpecker) storedIds += "tame_woodpecker"

        val returnedLetters = mutableListOf<String>()
        storedIds.forEach { id ->
            val animal = byId(id) ?: return@forEach
            val repeatCount = if (id == "tame_frog") maxOf(1, activeTamedFrogCount) else 1
            repeat(repeatCount) {
                returnedLetters += animal.requiredLetters
            }
        }
        return storedIds to returnedLetters
    }

    fun encodeIntList(values: List<Int>): String =
        values.joinToString(",") { it.coerceAtLeast(0).toString() }

    fun decodeIntList(raw: String?): List<Int> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(",").mapNotNull { it.trim().toIntOrNull()?.coerceAtLeast(0) }
    }

    fun encodeLetterCounts(counts: Map<String, Int>): String =
        counts.entries
            .filter { it.key.isNotBlank() && it.value > 0 }
            .sortedBy { it.key }
            .joinToString(",") { "${it.key}:${it.value}" }

    fun decodeLetterCounts(raw: String?, fallbackSet: Set<String> = emptySet()): Map<String, Int> {
        if (raw.isNullOrBlank()) {
            return fallbackSet.filter { it.isNotBlank() }.associateWith { 1 }
        }
        val result = linkedMapOf<String, Int>()
        raw.split(",").forEach { entry ->
            val parts = entry.split(":")
            if (parts.size == 2) {
                val key = parts[0].trim().uppercase()
                val count = parts[1].trim().toIntOrNull() ?: 0
                if (key.isNotEmpty() && count > 0) {
                    result[key] = count
                }
            }
        }
        // Merge any legacy letters present only in fallbackSet
        fallbackSet.forEach { legacy ->
            val key = legacy.trim().uppercase()
            if (key.isNotEmpty() && key !in result) {
                result[key] = 1
            }
        }
        return result
    }
}

/**
 * Extensible evolution stages for tamed animals that have growth tiers.
 * Currently defines Frog evolution (`Ếch con` -> `Ếch cụ` after eating enough bugs);
 * additional species tiers can be registered here in the future.
 */
data class AnimalEvolutionTier(
    val tierIndex: Int,
    val species: SpeciesId,
    val titleVi: String,
    val requiredProgress: Int,
)

object AnimalEvolutionCatalog {
    /** Number of bugs a tamed Small Frog (`Ếch con`) must eat to evolve into a Large Frog (`Ếch cụ`). */
    const val FROG_BUGS_TO_EVOLVE = 12

    val frogTiers: List<AnimalEvolutionTier> = listOf(
        AnimalEvolutionTier(
            tierIndex = 0,
            species = SpeciesId.SMALL_FROG,
            titleVi = "Ếch con",
            requiredProgress = 0,
        ),
        AnimalEvolutionTier(
            tierIndex = 1,
            species = SpeciesId.LARGE_FROG,
            titleVi = "Ếch cụ",
            requiredProgress = FROG_BUGS_TO_EVOLVE,
        ),
    )

    fun tiersForAnimal(animalId: String): List<AnimalEvolutionTier> = when (animalId) {
        "tame_frog" -> frogTiers
        else -> emptyList()
    }

    fun isFrogEvolved(bugsEaten: Int): Boolean = bugsEaten >= FROG_BUGS_TO_EVOLVE

    fun currentTierFor(animalId: String, progress: Int): AnimalEvolutionTier? =
        tiersForAnimal(animalId).lastOrNull { progress >= it.requiredProgress }

    fun nextTierFor(animalId: String, progress: Int): AnimalEvolutionTier? =
        tiersForAnimal(animalId).firstOrNull { progress < it.requiredProgress }
}

/**
 * Weighted letter drop generator:
 * - High probability (~65%) of dropping letters belonging to the priority animal that needs to be tamed
 *   (strongly prioritizing still-missing letters so players can finish spelling & unlock future tree tiers faster).
 * - Secondary probability (~25%) of dropping letters from other tameable/summonable animal names.
 * - Fallback probability (~10%) from the general 29-letter Vietnamese alphabet.
 */
object LetterDropPlanner {
    const val BUG_SWAT_LETTER_DROP_CHANCE = 0.10f
    const val TARGET_ANIMAL_WEIGHT = 0.65f
    const val OTHER_ANIMALS_WEIGHT = 0.25f
    const val GENERAL_ALPHABET_WEIGHT = 0.10f

    /** Stage 1 (Lv 1–5): 12 Vietnamese Vowels */
    val STAGE_1_VOWELS_12: List<String> = listOf(
        "A", "Ă", "Â", "E", "Ê", "I", "O", "Ô", "Ơ", "U", "Ư", "Y",
    )

    /** Stage 2 additions (Lv 6–10): 9 familiar Consonants */
    val STAGE_2_FAMILIAR_CONSONANTS_9: List<String> = listOf(
        "B", "M", "N", "C", "L", "T", "D", "Đ", "H",
    )

    /** Stage 2 combined pool (Lv 6–10): 21 letters */
    val STAGE_2_LETTERS_21: List<String> = STAGE_1_VOWELS_12 + STAGE_2_FAMILIAR_CONSONANTS_9

    /** Stage 3 combined pool (Lv 11–16): all 29 Vietnamese letters (adds P, Q, S, X, R, G, K, V) */
    val STAGE_3_LETTERS_29: List<String> = KnowledgeCatalog.vietnameseAlphabet29

    fun allowedLettersForLevel(treeLevel: Int): List<String> = when {
        treeLevel <= 5 -> STAGE_1_VOWELS_12
        treeLevel <= 10 -> STAGE_2_LETTERS_21
        else -> STAGE_3_LETTERS_29
    }

    fun pickWeightedLetter(
        treeLevel: Int,
        tamedAnimalIds: Set<String>,
        letterCounts: Map<String, Int>,
        preferredTargetId: String? = null,
        tamedFrogCount: Int = 0,
        random: Random = Random.Default,
    ): String {
        val allowedPool = allowedLettersForLevel(treeLevel)
        val allowedSet = allowedPool.toSet()

        val target = preferredTargetId
            ?.let { TamingCatalog.byId(it) }
            ?.takeIf {
                it.id !in tamedAnimalIds ||
                    (TamingCatalog.isRepeatableAnimal(it.id) && tamedFrogCount < FrogDuelRules.MAX_TAMED_FROGS)
            }
            ?: TamingCatalog.suggestedTarget(treeLevel, tamedAnimalIds, tamedFrogCount = tamedFrogCount)

        val roll = random.nextFloat()

        // 1. High priority (65%): allowed letters for the current priority animal to tame (missing letters first!)
        if (target != null && roll < TARGET_ANIMAL_WEIGHT) {
            val missingAllowed = TamingCatalog.missingLettersFor(target, letterCounts).filter { it in allowedSet }
            val requiredAllowed = target.requiredLetters.filter { it in allowedSet }
            val pool = when {
                missingAllowed.isNotEmpty() -> missingAllowed
                requiredAllowed.isNotEmpty() -> requiredAllowed
                else -> allowedPool
            }
            return pool[random.nextInt(pool.size)]
        }

        // 2. Medium priority (25%): allowed letters from other untamed / summonable animal names
        if (roll < TARGET_ANIMAL_WEIGHT + OTHER_ANIMALS_WEIGHT) {
            val otherUntamedAllowed = TamingCatalog.allAnimals
                .filter { it.id !in tamedAnimalIds && it.id != target?.id }
                .flatMap { it.requiredLetters }
                .filter { it in allowedSet }
            val allAnimalAllowed = TamingCatalog.allAnimalNameLetters.filter { it in allowedSet }
            val pool = when {
                otherUntamedAllowed.isNotEmpty() -> otherUntamedAllowed
                allAnimalAllowed.isNotEmpty() -> allAnimalAllowed
                else -> allowedPool
            }
            return pool[random.nextInt(pool.size)]
        }

        // 3. General pool (10%): strictly within the active learning stage's allowed letter pool
        return allowedPool[random.nextInt(allowedPool.size)]
    }
}

/**
 * Coordinates Gentle Mode taming hint scheduling & anti-duplicate TTS guards
 * so rapid sequential letter taps or repeated speaker taps never stack or speak stale letters.
 */
class TamingTtsHintGuard(
    val nextLetterDelayMs: Long = NEXT_LETTER_AUTO_PROMPT_DELAY_MS,
    val manualReplayDebounceMs: Long = MANUAL_REPLAY_DEBOUNCE_MS,
) {
    var generation: Long = 0L
        private set
    private var lastManualSpokenAtMs: Long = Long.MIN_VALUE
    private var lastManualLetter: String? = null

    /** Cancels any pending scheduled hint by advancing [generation]. */
    fun invalidatePending(): Long {
        generation += 1L
        return generation
    }

    /** Validates whether a delayed auto-prompt scheduled at [scheduledGen] is still fresh for [currentNextLetter]. */
    fun shouldDeliverDelayedPrompt(
        scheduledGen: Long,
        scheduledLetter: String,
        currentNextLetter: String?,
        isBoardActive: Boolean,
        isGentleMode: Boolean,
    ): Boolean =
        isGentleMode &&
            isBoardActive &&
            scheduledGen == generation &&
            currentNextLetter != null &&
            scheduledLetter.equals(currentNextLetter, ignoreCase = true)

    /** Debounces rapid repeated manual taps (speaker button / waiting empty slot) for the same letter. */
    fun tryAcquireManualReplay(letter: String, nowMs: Long): Boolean {
        val normalized = letter.trim().uppercase()
        if (normalized.isEmpty()) return false
        invalidatePending()
        val elapsed = if (lastManualSpokenAtMs == Long.MIN_VALUE) Long.MAX_VALUE else nowMs - lastManualSpokenAtMs
        val withinDebounce = lastManualLetter == normalized && elapsed in 0L until manualReplayDebounceMs
        if (withinDebounce) return false
        lastManualSpokenAtMs = nowMs
        lastManualLetter = normalized
        return true
    }

    fun reset() {
        generation += 1L
        lastManualSpokenAtMs = Long.MIN_VALUE
        lastManualLetter = null
    }

    companion object {
        const val NEXT_LETTER_AUTO_PROMPT_DELAY_MS: Long = 450L
        const val MANUAL_REPLAY_DEBOUNCE_MS: Long = 380L
    }
}


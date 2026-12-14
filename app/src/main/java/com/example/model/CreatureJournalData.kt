package com.example.model

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.Normalizer

/**
 * Strongly typed record representing a single creature entry inside the Creature Journal
 * scrapbook (`assets/creatures.json`).
 */
data class CreatureJournalEntry(
    val id: String,
    val name: String,
    val zone: String,
    val description: String,
    val tapeColor: String,
    val rotateDeg: Float,
    val image: String,
    val unlocked: Boolean = true,
    val coloringAsset: String? = null,
) {
    /**
     * Maps journal entries to matching in-world [SpeciesId] sound profiles where available.
     */
    fun linkedSpeciesId(): SpeciesId? = when (id) {
        "frog_green" -> SpeciesId.SMALL_FROG
        "frog_yellow_tree" -> SpeciesId.SMALL_FROG
        "frog_red_mad" -> SpeciesId.SMALL_FROG
        "toad_purple_giant" -> SpeciesId.LARGE_FROG
        "caterpillar" -> SpeciesId.CATERPILLAR
        "golden_butterfly" -> SpeciesId.BUTTERFLY
        "honey_bee" -> SpeciesId.HONEY_BEE
        "ladybug" -> SpeciesId.LADYBUG
        "dragonfly" -> SpeciesId.DRAGONFLY
        "firefly" -> SpeciesId.FIREFLY
        "ant" -> SpeciesId.ANTS
        "snail" -> SpeciesId.SNAIL
        "baby_turtle" -> SpeciesId.TORTOISE
        "sparrow", "skylark" -> SpeciesId.SPARROW
        "woodpecker" -> SpeciesId.WOODPECKER
        "owl" -> SpeciesId.OWL
        "parrot" -> SpeciesId.PARROT
        "squirrel" -> SpeciesId.SQUIRREL
        "white_rabbit" -> SpeciesId.WHITE_RABBIT
        "kitten" -> SpeciesId.KITTEN
        "puppy" -> SpeciesId.PUPPY
        "field_mouse" -> SpeciesId.FIELD_MOUSE
        "chameleon" -> SpeciesId.CHAMELEON
        "mushroom_knowledge" -> SpeciesId.KNOWLEDGE_MUSHROOM
        "support_vine" -> SpeciesId.SUPPORT_VINE
        else -> when (image) {
            "sprite_frog_green", "sprite_frog_yellow_tree", "sprite_frog_red_mad" -> SpeciesId.SMALL_FROG
            "sprite_toad_purple_giant" -> SpeciesId.LARGE_FROG
            "sprite_golden_butterfly" -> SpeciesId.BUTTERFLY
            "sprite_baby_turtle" -> SpeciesId.TORTOISE
            "sprite_honey_bee" -> SpeciesId.HONEY_BEE
            "sprite_skylark" -> SpeciesId.SPARROW
            "sprite_mushroom_knowledge" -> SpeciesId.KNOWLEDGE_MUSHROOM
            "sprite_support_vine" -> SpeciesId.SUPPORT_VINE
            else -> null
        }
    }
}

/**
 * Centralized persistent state manager & catalog for the Creature Journal ("Sổ Tay Sinh Vật").
 *
 * - Persists unlocked creature IDs durably in `SharedPreferences` (`cay_tri_thuc_creature_journal`)
 *   and broadcasts updates live through [unlockedCreatureIds] (`StateFlow<Set<String>>`).
 * - Exposes [unlockCreature], [unlockCreatures], [unlockCreatureBySpecies],
 *   [unlockCreatureByEcosystemKind], and [unlockCreatureByTypedWord] so both:
 *   1. Word typing / spelling completions, and
 *   2. Creature & bug appearances across all game levels
 *   unlock the exact matching scrapbook page automatically.
 * - Uses a lightweight pure-Kotlin JSON parser so it runs identically on Android runtime and
 *   JVM unit tests with zero external dependencies.
 */
object CreatureJournalRepository {
    const val ASSET_FILE_NAME = "creatures.json"
    const val PREFS_NAME = "cay_tri_thuc_creature_journal"
    const val KEY_UNLOCKED_CREATURE_IDS = "unlocked_creature_ids"
    const val MIN_ROTATE_DEG = -2.4f
    const val MAX_ROTATE_DEG = 2.2f

    private val lock = Any()
    @Volatile
    private var prefs: SharedPreferences? = null
    @Volatile
    private var cachedEntries: List<CreatureJournalEntry>? = null

    val starterUnlockedIds: Set<String> = setOf("frog_green")

    private val _unlockedCreatureIds = MutableStateFlow(starterUnlockedIds)
    val unlockedCreatureIds: StateFlow<Set<String>> = _unlockedCreatureIds.asStateFlow()

    /**
     * Initializes durable `SharedPreferences` storage and hydrates [unlockedCreatureIds].
     * Safe to call multiple times across Activity/ViewModel lifecycles.
     */
    fun initialize(context: Context): Set<String> {
        synchronized(lock) {
            val appCtx = context.applicationContext ?: context
            val sp = prefs ?: appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).also {
                prefs = it
            }
            val entries = loadFromAssets(appCtx)
            val defaultsFromCatalog = entries.filter { it.unlocked }.map { it.id }.toSet()
            val saved = sp.getStringSet(KEY_UNLOCKED_CREATURE_IDS, null)
                ?.mapNotNull { resolveCanonicalEntryId(it) }
                ?.toSet()
                .orEmpty()
            val merged = starterUnlockedIds + defaultsFromCatalog + saved
            if (merged != _unlockedCreatureIds.value) {
                _unlockedCreatureIds.value = merged
            }
            if (saved != merged) {
                sp.edit().putStringSet(KEY_UNLOCKED_CREATURE_IDS, merged.toSet()).apply()
            }
            return merged
        }
    }

    /**
     * Persistently unlocks a single creature by canonical ID, alias, species enum name,
     * ecosystem kind name, or Vietnamese typed word. Returns `true` if newly unlocked.
     */
    fun unlockCreature(creatureId: String): Boolean {
        val canonical = resolveCanonicalEntryId(creatureId) ?: return false
        return unlockCreatures(listOf(canonical)).isNotEmpty()
    }

    /**
     * Batch-unlocks multiple creatures with a single `SharedPreferences` commit and single
     * [StateFlow] update. Returns the subset of IDs that were newly unlocked.
     */
    fun unlockCreatures(rawIds: Collection<String>): Set<String> {
        if (rawIds.isEmpty()) return emptySet()
        synchronized(lock) {
            val current = _unlockedCreatureIds.value
            val newlyUnlocked = linkedSetOf<String>()
            for (raw in rawIds) {
                val canonical = resolveCanonicalEntryId(raw) ?: continue
                if (canonical !in current) {
                    newlyUnlocked += canonical
                }
            }
            if (newlyUnlocked.isEmpty()) return emptySet()
            val updated = current + newlyUnlocked
            _unlockedCreatureIds.value = updated
            prefs?.edit()?.putStringSet(KEY_UNLOCKED_CREATURE_IDS, updated.toSet())?.apply()
            return newlyUnlocked
        }
    }

    fun unlockCreatureBySpecies(species: SpeciesId): String? {
        val id = canonicalIdForSpecies(species) ?: return null
        unlockCreature(id)
        return id
    }

    fun unlockCreatureByEcosystemKind(kind: EcosystemCreatureKind): String? {
        val id = canonicalIdForEcosystemKind(kind) ?: return null
        unlockCreature(id)
        return id
    }

    fun unlockCreatureByTypedWord(typedWord: String): String? {
        val id = canonicalIdForTypedWord(typedWord) ?: return null
        unlockCreature(id)
        return id
    }

    fun isUnlocked(creatureId: String): Boolean {
        val canonical = resolveCanonicalEntryId(creatureId) ?: return false
        return canonical in _unlockedCreatureIds.value
    }

    /**
     * Resets persisted journal unlocks back to starter defaults (used when user resets world).
     */
    fun resetUnlocked(context: Context? = null) {
        synchronized(lock) {
            if (context != null && prefs == null) {
                val appCtx = context.applicationContext ?: context
                prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            }
            _unlockedCreatureIds.value = starterUnlockedIds
            prefs?.edit()?.putStringSet(KEY_UNLOCKED_CREATURE_IDS, starterUnlockedIds.toSet())?.apply()
        }
    }

    /**
     * Applies centralized unlocked IDs onto base catalog entries, keeping starter unlocks active.
     */
    fun applyUnlockedState(
        entries: List<CreatureJournalEntry>,
        unlockedIds: Set<String>,
    ): List<CreatureJournalEntry> {
        if (unlockedIds.isEmpty()) return entries
        val normalizedUnlocked = unlockedIds.mapNotNull { resolveCanonicalEntryId(it) }.toSet()
        return entries.map { entry ->
            if (!entry.unlocked && entry.id in normalizedUnlocked) {
                entry.copy(unlocked = true)
            } else {
                entry
            }
        }
    }

    /**
     * Maps any in-world [SpeciesId] (including bugs/insects, birds, amphibians, mammals) to its
     * canonical journal entry ID. Returns `null` for non-creature flora like trees/grass.
     */
    fun canonicalIdForSpecies(species: SpeciesId): String? = when (species) {
        SpeciesId.SMALL_FROG, SpeciesId.LARGE_FROG -> "frog_green"
        SpeciesId.CATERPILLAR -> "caterpillar"
        SpeciesId.BUTTERFLY -> "golden_butterfly"
        SpeciesId.HONEY_BEE -> "honey_bee"
        SpeciesId.LADYBUG -> "ladybug"
        SpeciesId.DRAGONFLY -> "dragonfly"
        SpeciesId.FIREFLY -> "firefly"
        SpeciesId.ANTS -> "ant"
        SpeciesId.SNAIL -> "snail"
        SpeciesId.TORTOISE -> "baby_turtle"
        SpeciesId.SPARROW -> "sparrow"
        SpeciesId.WOODPECKER -> "woodpecker"
        SpeciesId.OWL -> "owl"
        SpeciesId.PARROT -> "parrot"
        SpeciesId.SQUIRREL -> "squirrel"
        SpeciesId.WHITE_RABBIT -> "white_rabbit"
        SpeciesId.KITTEN -> "kitten"
        SpeciesId.PUPPY -> "puppy"
        SpeciesId.FIELD_MOUSE -> "field_mouse"
        SpeciesId.CHAMELEON -> "chameleon"
        SpeciesId.KNOWLEDGE_MUSHROOM -> "mushroom_knowledge"
        SpeciesId.SUPPORT_VINE -> "support_vine"
        SpeciesId.KNOWLEDGE_TREE,
        SpeciesId.MEADOW_GRASS,
        -> null
    }

    /** Maps a specific color-tinted [FrogVariant] to its dedicated journal entry ID. */
    fun canonicalIdForFrogVariant(variant: FrogVariant): String = when (variant) {
        FrogVariant.GREEN_DEFAULT -> "frog_green"
        FrogVariant.YELLOW_TREE -> "frog_yellow_tree"
        FrogVariant.RED_MAD -> "frog_red_mad"
        FrogVariant.PURPLE_GIANT_TOAD -> "toad_purple_giant"
    }

    /**
     * Maps every [EcosystemCreatureKind] (pests, bugs, birds, wildlife across levels 1..16) to its
     * canonical journal entry ID.
     */
    fun canonicalIdForEcosystemKind(kind: EcosystemCreatureKind): String = when (kind) {
        EcosystemCreatureKind.INCHWORM -> "caterpillar"
        EcosystemCreatureKind.ANT -> "ant"
        EcosystemCreatureKind.SNAIL -> "snail"
        EcosystemCreatureKind.WOODPECKER -> "woodpecker"
        EcosystemCreatureKind.EAGLE -> "eagle"
        EcosystemCreatureKind.WILD_BOAR -> "wild_boar"
        EcosystemCreatureKind.BEAVER -> "beaver"
        EcosystemCreatureKind.TIGER_LEOPARD -> "tiger_leopard"
        EcosystemCreatureKind.SNAKE -> "snake"
        EcosystemCreatureKind.FOREST_BEAR -> "forest_bear"
        EcosystemCreatureKind.GIRAFFE -> "giraffe"
        EcosystemCreatureKind.FOREST_ELEPHANT -> "elephant"
        EcosystemCreatureKind.RHINO -> "rhino"
    }

    /**
     * Maps a Vietnamese creature name typed/spelled by the child (accented or accent-stripped) to
     * its canonical journal entry ID.
     */
    fun canonicalIdForTypedWord(rawWord: String): String? {
        val norm = normalizeLookupKey(rawWord)
        if (norm.isEmpty()) return null
        typedWordToEntryId[norm]?.let { return it }
        val withoutPrefix = norm
            .removePrefix("con ")
            .removePrefix("ban ")
            .removePrefix("chu ")
            .removePrefix("chim ")
            .trim()
        return typedWordToEntryId[withoutPrefix]
    }

    /**
     * Resolves any identifier (entry ID, keystone ID, taming ID, `SpeciesId.name`,
     * `EcosystemCreatureKind.name`, or Vietnamese word) into a canonical entry ID present in
     * [defaultEntries].
     */
    fun resolveCanonicalEntryId(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase()
        if (lower in canonicalIdSet) return lower
        aliasToEntryId[lower]?.let { return it }
        runCatching { SpeciesId.valueOf(trimmed.uppercase()) }.getOrNull()?.let { sp ->
            canonicalIdForSpecies(sp)?.let { return it }
        }
        runCatching { EcosystemCreatureKind.valueOf(trimmed.uppercase()) }.getOrNull()?.let { eco ->
            return canonicalIdForEcosystemKind(eco)
        }
        return canonicalIdForTypedWord(trimmed)
    }

    /**
     * Loads creature entries from Android assets (`creatures.json`), falling back gracefully
     * to [defaultEntries] if the asset stream is unavailable.
     */
    fun loadFromAssets(context: Context): List<CreatureJournalEntry> {
        cachedEntries?.let { return it }
        val raw = runCatching {
            context.assets.open(ASSET_FILE_NAME).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull() ?: return defaultEntries
        val parsed = runCatching { parseJson(raw) }.getOrDefault(emptyList())
        val resolved = parsed.ifEmpty { defaultEntries }
        cachedEntries = resolved
        return resolved
    }

    /**
     * Parses a JSON array of creature objects into a list of [CreatureJournalEntry].
     */
    fun parseJson(rawJson: String): List<CreatureJournalEntry> {
        val parser = SimpleJsonArrayParser(rawJson)
        val objects = parser.parseArrayOfObjects()
        return objects.mapNotNull { obj ->
            val id = obj["id"]?.toString()?.trim().orEmpty()
            val name = obj["name"]?.toString()?.trim().orEmpty()
            val zone = obj["zone"]?.toString()?.trim().orEmpty()
            val description = obj["description"]?.toString()?.trim().orEmpty()
            val tapeColor = obj["tapeColor"]?.toString()?.trim().orEmpty()
            val rotateDeg = (obj["rotateDeg"] as? Number)?.toFloat()
                ?: obj["rotateDeg"]?.toString()?.toFloatOrNull()
                ?: return@mapNotNull null
            val image = obj["image"]?.toString()?.trim().orEmpty()
            val coloringAsset = obj["coloringAsset"]
                ?.toString()
                ?.trim()
                ?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
            val unlocked = when (val rawUnlocked = obj["unlocked"]) {
                is Boolean -> rawUnlocked
                is String -> rawUnlocked.trim().lowercase().toBooleanStrictOrNull() ?: true
                else -> true
            }

            if (id.isEmpty() || name.isEmpty() || image.isEmpty()) {
                return@mapNotNull null
            }

            CreatureJournalEntry(
                id = id,
                name = name,
                zone = zone.ifEmpty { "Cây Tri Thức" },
                description = description,
                tapeColor = if (isValidHexColor(tapeColor)) tapeColor else "#74C69D",
                rotateDeg = rotateDeg.coerceIn(MIN_ROTATE_DEG, MAX_ROTATE_DEG),
                image = image,
                unlocked = unlocked,
                coloringAsset = coloringAsset,
            )
        }
    }

    /**
     * Normalizes an optional `coloringAsset` path from `creatures.json` into a relative Android
     * asset path under `assets/` (for example `"coloring/frog_green.png"`). Returns `null` when
     * no custom line-art asset is configured so the screen seamlessly uses the vector fallback.
     */
    fun resolveColoringAssetPath(rawPath: String?): String? {
        val cleaned = rawPath?.trim()?.trimStart('/').orEmpty()
        if (cleaned.isEmpty() || cleaned.equals("null", ignoreCase = true)) return null
        return if ('/' in cleaned) cleaned else "coloring/$cleaned"
    }

    fun findById(entries: List<CreatureJournalEntry>, id: String): CreatureJournalEntry? {
        entries.firstOrNull { it.id == id }?.let { return it }
        val canonical = resolveCanonicalEntryId(id) ?: return null
        return entries.firstOrNull { it.id == canonical }
    }

    /**
     * Validates `#RRGGBB` or `#AARRGGBB` hex color strings.
     */
    fun isValidHexColor(hex: String): Boolean {
        val cleaned = hex.trim()
        if (!cleaned.startsWith("#")) return false
        val digits = cleaned.substring(1)
        if (digits.length != 6 && digits.length != 8) return false
        return digits.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    }

    /**
     * Converts `#RRGGBB` or `#AARRGGBB` into an ARGB `Long` suitable for Compose `Color(argb)`.
     */
    fun parseHexColorArgb(hex: String, fallbackArgb: Long = 0xFF74C69D): Long {
        val cleaned = hex.trim()
        if (!isValidHexColor(cleaned)) return fallbackArgb
        val digits = cleaned.substring(1)
        val parsed = digits.toLongOrNull(16) ?: return fallbackArgb
        return if (digits.length == 6) {
            0xFF000000L or parsed
        } else {
            parsed
        }
    }

    private fun normalizeLookupKey(input: String): String {
        val lowered = input.trim().lowercase()
        val decomposed = Normalizer.normalize(lowered, Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace('đ', 'd')
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    val defaultEntries: List<CreatureJournalEntry> = listOf(
        CreatureJournalEntry(
            id = "frog_green",
            name = "Ếch xanh",
            zone = "Suối Nguồn Tri Thức",
            description = "Bạn ếch xanh thích nhảy tưng tưng trên lá sen và hát vang ộp ộp mỗi khi trời mát.",
            tapeColor = "#74C69D",
            rotateDeg = -2.1f,
            image = "sprite_frog_green",
            unlocked = true,
        ),
        CreatureJournalEntry(
            id = "frog_yellow_tree",
            name = "Nhái vàng",
            zone = "Cây Tri Thức",
            description = "Bạn nhái vàng rực rỡ thích leo cao đậu trên tán lá và bệ nấm thân cây.",
            tapeColor = "#FFD54F",
            rotateDeg = 1.8f,
            image = "sprite_frog_yellow_tree",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "frog_red_mad",
            name = "Ếch điên",
            zone = "Cây Tri Thức",
            description = "Bạn ếch đỏ nhanh nhẹn nhảy tưng bừng khắp bãi cỏ và bắt sâu cực siêu.",
            tapeColor = "#EF5350",
            rotateDeg = -1.9f,
            image = "sprite_frog_red_mad",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "toad_purple_giant",
            name = "Cóc đại",
            zone = "Cây Tri Thức",
            description = "Bác cóc đại tím to lớn bước nhảy oai phong và thích săn côn trùng dưới gốc cây.",
            tapeColor = "#AB47BC",
            rotateDeg = 1.5f,
            image = "sprite_toad_purple_giant",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "caterpillar",
            name = "Sâu bướm",
            zone = "Cây Tri Thức",
            description = "Bạn sâu nhỏ uốn lưng bò chầm chậm trên lá xanh tìm bữa sáng.",
            tapeColor = "#8BC34A",
            rotateDeg = 1.6f,
            image = "sprite_caterpillar",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "golden_butterfly",
            name = "Bướm vàng",
            zone = "Cây Tri Thức",
            description = "Đôi cánh vàng rực rỡ của bạn bướm khẽ rung rinh khi dạo chơi quanh tán cây nở hoa.",
            tapeColor = "#FF9F68",
            rotateDeg = 2.2f,
            image = "sprite_golden_butterfly",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "honey_bee",
            name = "Ong mật",
            zone = "Ngọn Đồi Tri Thức",
            description = "Chị ong mật vo ve bay từ bông hoa này sang bông hoa khác để góp nhặt giọt mật ngọt.",
            tapeColor = "#F4A261",
            rotateDeg = -1.4f,
            image = "sprite_honey_bee",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "ladybug",
            name = "Bọ rùa",
            zone = "Cây Tri Thức",
            description = "Bạn bọ rùa áo đỏ chấm đen rất chăm chỉ bay quanh đồng cỏ xanh.",
            tapeColor = "#EF5350",
            rotateDeg = 1.9f,
            image = "sprite_ladybug",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "dragonfly",
            name = "Chuồn chuồn",
            zone = "Suối Nguồn Tri Thức",
            description = "Bạn chuồn chuồn cánh mỏng bay lượn nhẹ nhàng trên mặt nước trong.",
            tapeColor = "#29B6F6",
            rotateDeg = -1.8f,
            image = "sprite_dragonfly",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "firefly",
            name = "Đom đóm",
            zone = "Cây Tri Thức",
            description = "Bạn đom đóm thắp sáng chiếc đèn nhỏ lung linh giữa bầu trời đêm.",
            tapeColor = "#FFD54F",
            rotateDeg = 1.5f,
            image = "sprite_firefly",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "ant",
            name = "Kiến nhỏ",
            zone = "Cây Tri Thức",
            description = "Bạn kiến nhỏ chăm chỉ nối đuôi nhau khiêng hạt về tổ dưới gốc cây.",
            tapeColor = "#C68B59",
            rotateDeg = -2.0f,
            image = "sprite_ant",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "snail",
            name = "Ốc sên",
            zone = "Cây Tri Thức",
            description = "Bạn ốc sên mang vỏ xoắn ốc xinh xắn chậm rãi vẽ chữ sau cơn mưa.",
            tapeColor = "#CE93D8",
            rotateDeg = 1.7f,
            image = "sprite_snail",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "spider",
            name = "Nhện nhỏ",
            zone = "Cây Tri Thức",
            description = "Bạn nhện nhỏ vui tính đu dây tơ mềm đưa bé ngắm tán cây cao.",
            tapeColor = "#90A4AE",
            rotateDeg = -1.6f,
            image = "sprite_spider",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "koi_carp",
            name = "Cá chép",
            zone = "Suối Nguồn Tri Thức",
            description = "Chú cá chép cam óng ánh bơi lội tung tăng dưới dòng suối trong, vẫy đuôi chào bé.",
            tapeColor = "#4FC3F7",
            rotateDeg = 1.8f,
            image = "sprite_koi_carp",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "baby_turtle",
            name = "Rùa con",
            zone = "Đại Lộ Tri Thức",
            description = "Bạn rùa con bước đi chậm rãi nhưng rất chăm chỉ, luôn mang ngôi nhà nhỏ xinh trên lưng.",
            tapeColor = "#A5D6A7",
            rotateDeg = -2.4f,
            image = "sprite_baby_turtle",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "sparrow",
            name = "Chim sẻ",
            zone = "Cây Tri Thức",
            description = "Bạn chim sẻ ríu rít đậu trên cành cây và mang tặng bé những hạt giống kỳ diệu.",
            tapeColor = "#BCAAA4",
            rotateDeg = 1.4f,
            image = "sprite_sparrow",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "skylark",
            name = "Chim sơn ca",
            zone = "Bầu Trời Tri Thức",
            description = "Chim sơn ca có giọng hót líu lo trong trẻo, thích sải cánh bay cao đón nắng sớm.",
            tapeColor = "#FFD166",
            rotateDeg = -1.5f,
            image = "sprite_skylark",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "woodpecker",
            name = "Chim gõ kiến",
            zone = "Cây Tri Thức",
            description = "Bác sĩ chim gõ kiến gõ cốc cốc trên thân cây để bảo vệ cây khỏi sâu hại.",
            tapeColor = "#66BB6A",
            rotateDeg = 2.0f,
            image = "sprite_woodpecker",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "owl",
            name = "Cú mèo",
            zone = "Cây Tri Thức",
            description = "Bạn cú mèo mắt tròn xoe thức canh cho Cây Tri Thức suốt đêm.",
            tapeColor = "#9FA8DA",
            rotateDeg = -1.9f,
            image = "sprite_owl",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "parrot",
            name = "Chim vẹt",
            zone = "Bầu Trời Tri Thức",
            description = "Bạn chim vẹt sặc sỡ thích bay giữa trời mây và tập nói cùng bé.",
            tapeColor = "#26C6DA",
            rotateDeg = 1.6f,
            image = "sprite_parrot",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "eagle",
            name = "Đại bàng",
            zone = "Bầu Trời Tri Thức",
            description = "Chú đại bàng sải rộng đôi cánh oai phong chao liệng trên bầu trời xanh.",
            tapeColor = "#A1887F",
            rotateDeg = -1.7f,
            image = "sprite_eagle",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "squirrel",
            name = "Sóc nâu",
            zone = "Cây Tri Thức",
            description = "Bạn sóc nâu đuôi xù nhanh nhẹn leo cành và phụ bé nhặt hạt số.",
            tapeColor = "#FFAB76",
            rotateDeg = 2.1f,
            image = "sprite_squirrel",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "white_rabbit",
            name = "Thỏ trắng",
            zone = "Cây Tri Thức",
            description = "Bạn thỏ trắng tai dài nhảy tưng tưng thật vui vẻ dưới gốc cây.",
            tapeColor = "#F48FB1",
            rotateDeg = -2.2f,
            image = "sprite_white_rabbit",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "kitten",
            name = "Mèo con",
            zone = "Cây Tri Thức",
            description = "Bạn mèo con kêu meo meo dễ thương và thích nô đùa trên bãi cỏ.",
            tapeColor = "#FFCC80",
            rotateDeg = 1.5f,
            image = "sprite_kitten",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "puppy",
            name = "Cún con",
            zone = "Cây Tri Thức",
            description = "Bạn cún con vẫy đuôi rối rít và sủa gâu gâu chào đón bé.",
            tapeColor = "#FFE082",
            rotateDeg = -1.4f,
            image = "sprite_puppy",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "field_mouse",
            name = "Chuột đồng",
            zone = "Cây Tri Thức",
            description = "Bạn chuột đồng bé xíu thò đầu khỏi hang cỏ chơi trốn tìm cùng bé.",
            tapeColor = "#B0BEC5",
            rotateDeg = 1.8f,
            image = "sprite_field_mouse",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "chameleon",
            name = "Tắc kè hoa",
            zone = "Cây Tri Thức",
            description = "Bạn tắc kè hoa kỳ diệu biết đổi sang đủ bảy sắc cầu vồng.",
            tapeColor = "#80CBC4",
            rotateDeg = -2.0f,
            image = "sprite_chameleon",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "snake",
            name = "Rắn xanh",
            zone = "Cây Tri Thức",
            description = "Bạn rắn xanh uốn lượn nhẹ nhàng qua đám cỏ mượt mà.",
            tapeColor = "#81C784",
            rotateDeg = 1.3f,
            image = "sprite_snake",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "wild_boar",
            name = "Lợn rừng",
            zone = "Cây Tri Thức",
            description = "Chú lợn rừng nâu khỏe khoắn thích chạy nhảy bên bìa rừng.",
            tapeColor = "#BCAAA4",
            rotateDeg = -1.8f,
            image = "sprite_wild_boar",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "beaver",
            name = "Hải ly",
            zone = "Suối Nguồn Tri Thức",
            description = "Bạn hải ly đuôi dẹt chăm chỉ xây đập gỗ bên dòng suối nhỏ.",
            tapeColor = "#D7CCC8",
            rotateDeg = 1.7f,
            image = "sprite_beaver",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "tiger_leopard",
            name = "Báo đốm",
            zone = "Cây Tri Thức",
            description = "Bạn báo đốm nhanh nhẹn với bộ lông vàng điểm hoa văn thật đẹp.",
            tapeColor = "#FFB74D",
            rotateDeg = -1.5f,
            image = "sprite_tiger_leopard",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "forest_bear",
            name = "Gấu rừng",
            zone = "Cây Tri Thức",
            description = "Bác gấu rừng to lớn nhưng hiền lành rất mê mùi mật ong thơm.",
            tapeColor = "#A1887F",
            rotateDeg = 2.0f,
            image = "sprite_forest_bear",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "giraffe",
            name = "Hươu cao cổ",
            zone = "Cây Tri Thức",
            description = "Bạn hươu cao cổ vươn chiếc cổ dài chạm tới tận tán lá cao nhất.",
            tapeColor = "#FFD54F",
            rotateDeg = -2.1f,
            image = "sprite_giraffe",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "monkey",
            name = "Khỉ con",
            zone = "Cây Tri Thức",
            description = "Bạn khỉ con tinh nghịch thích đánh đu từ cành này sang cành khác.",
            tapeColor = "#FFAB91",
            rotateDeg = 1.6f,
            image = "sprite_monkey",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "elephant",
            name = "Voi rừng",
            zone = "Cây Tri Thức",
            description = "Bạn voi rừng tai to vòi dài bước đi thong dong qua khu rừng xanh.",
            tapeColor = "#90CAF9",
            rotateDeg = -1.7f,
            image = "sprite_elephant",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "rhino",
            name = "Tê giác",
            zone = "Cây Tri Thức",
            description = "Bạn tê giác xám khỏe khoắn có chiếc sừng cứng cáp thích đi dạo quanh khu rừng xanh.",
            tapeColor = "#90A4AE",
            rotateDeg = 1.6f,
            image = "sprite_rhino",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "mushroom_knowledge",
            name = "Nấm đỏ",
            zone = "Cây Tri Thức",
            description = "Cây nấm đỏ chấm trắng xinh xắn mọc lên sau cơn mưa mát lành dưới gốc cây.",
            tapeColor = "#E57373",
            rotateDeg = -1.6f,
            image = "sprite_mushroom_knowledge",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "mushroom_shelf",
            name = "Nấm bệ gỗ",
            zone = "Cây Tri Thức",
            description = "Nấm bệ gỗ mọc bám trên thân Cây Tri Thức, làm chiếc nệm nhún êm ái cho các bạn nhỏ.",
            tapeColor = "#D7A86E",
            rotateDeg = 1.9f,
            image = "sprite_mushroom_shelf",
            unlocked = false,
        ),
        CreatureJournalEntry(
            id = "support_vine",
            name = "Cây leo",
            zone = "Cây Tri Thức",
            description = "Dây leo xanh mướt quấn quanh thân cây nở hoa rực rỡ giúp bảo vệ Cây Tri Thức.",
            tapeColor = "#66BB6A",
            rotateDeg = -1.4f,
            image = "sprite_support_vine",
            unlocked = false,
        ),
    )

    private val canonicalIdSet: Set<String> = defaultEntries.map { it.id }.toSet()

    private val aliasToEntryId: Map<String, String> = mapOf(
        "frog" to "frog_green",
        "tame_frog" to "frog_green",
        "small_frog" to "frog_green",
        "large_frog" to "frog_green",
        "yellow_frog" to "frog_yellow_tree",
        "yellow_tree_frog" to "frog_yellow_tree",
        "red_frog" to "frog_red_mad",
        "mad_frog" to "frog_red_mad",
        "purple_toad" to "toad_purple_giant",
        "giant_toad" to "toad_purple_giant",
        "toad" to "toad_purple_giant",
        "inchworm" to "caterpillar",
        "butterfly" to "golden_butterfly",
        "bee" to "honey_bee",
        "ants" to "ant",
        "turtle" to "baby_turtle",
        "tortoise" to "baby_turtle",
        "tame_turtle" to "baby_turtle",
        "bird" to "sparrow",
        "tame_woodpecker" to "woodpecker",
        "tame_owl" to "owl",
        "tame_parrot" to "parrot",
        "tame_squirrel" to "squirrel",
        "rabbit" to "white_rabbit",
        "tame_rabbit" to "white_rabbit",
        "tame_kitten" to "kitten",
        "cat" to "kitten",
        "tame_puppy" to "puppy",
        "dog" to "puppy",
        "mouse" to "field_mouse",
        "tame_chameleon" to "chameleon",
        "boar" to "wild_boar",
        "leopard" to "tiger_leopard",
        "tiger" to "tiger_leopard",
        "bear" to "forest_bear",
        "forest_elephant" to "elephant",
        "rhinoceros" to "rhino",
        "koi" to "koi_carp",
        "fish" to "koi_carp",
        "knowledge_mushroom" to "mushroom_knowledge",
        "red_mushroom" to "mushroom_knowledge",
        "shelf_mushroom" to "mushroom_shelf",
        "tree_mushroom" to "mushroom_shelf",
        "vine" to "support_vine",
        "climbing_vine" to "support_vine",
    )

    private val typedWordToEntryId: Map<String, String> = mapOf(
        "ech" to "frog_green",
        "ech xanh" to "frog_green",
        "ech con" to "frog_green",
        "ech cu" to "frog_green",
        "nhai" to "frog_yellow_tree",
        "nhai vang" to "frog_yellow_tree",
        "nhai cay" to "frog_yellow_tree",
        "ech vang" to "frog_yellow_tree",
        "ech dien" to "frog_red_mad",
        "ech do" to "frog_red_mad",
        "coc" to "toad_purple_giant",
        "coc dai" to "toad_purple_giant",
        "coc tim" to "toad_purple_giant",
        "coc bu" to "toad_purple_giant",
        "sau" to "caterpillar",
        "sau buom" to "caterpillar",
        "sau do" to "caterpillar",
        "sau rom" to "caterpillar",
        "buom" to "golden_butterfly",
        "buom vang" to "golden_butterfly",
        "buom sac so" to "golden_butterfly",
        "buom buom" to "golden_butterfly",
        "ong" to "honey_bee",
        "ong mat" to "honey_bee",
        "bo rua" to "ladybug",
        "chuon chuon" to "dragonfly",
        "dom dom" to "firefly",
        "kien" to "ant",
        "kien nho" to "ant",
        "dan kien" to "ant",
        "oc" to "snail",
        "oc sen" to "snail",
        "nhen" to "spider",
        "nhen nho" to "spider",
        "ca" to "koi_carp",
        "ca chep" to "koi_carp",
        "ca koi" to "koi_carp",
        "rua" to "baby_turtle",
        "rua con" to "baby_turtle",
        "rua can" to "baby_turtle",
        "chim" to "sparrow",
        "se" to "sparrow",
        "chim se" to "sparrow",
        "chim se dong" to "sparrow",
        "son ca" to "skylark",
        "chim son ca" to "skylark",
        "go kien" to "woodpecker",
        "chim go kien" to "woodpecker",
        "go kien xanh" to "woodpecker",
        "cu" to "owl",
        "cu meo" to "owl",
        "vet" to "parrot",
        "chim vet" to "parrot",
        "dai bang" to "eagle",
        "soc" to "squirrel",
        "soc nau" to "squirrel",
        "tho" to "white_rabbit",
        "tho trang" to "white_rabbit",
        "meo" to "kitten",
        "meo con" to "kitten",
        "cun" to "puppy",
        "cun con" to "puppy",
        "cho" to "puppy",
        "cho con" to "puppy",
        "chuot" to "field_mouse",
        "chuot dong" to "field_mouse",
        "tac ke" to "chameleon",
        "tac ke hoa" to "chameleon",
        "ran" to "snake",
        "ran xanh" to "snake",
        "lon" to "wild_boar",
        "lon rung" to "wild_boar",
        "heo rung" to "wild_boar",
        "hai ly" to "beaver",
        "bao" to "tiger_leopard",
        "bao dom" to "tiger_leopard",
        "ho" to "tiger_leopard",
        "gau" to "forest_bear",
        "gau rung" to "forest_bear",
        "huou" to "giraffe",
        "huou cao co" to "giraffe",
        "khi" to "monkey",
        "khi con" to "monkey",
        "voi" to "elephant",
        "voi rung" to "elephant",
        "te giac" to "rhino",
        "con te giac" to "rhino",
        "nam" to "mushroom_knowledge",
        "nam do" to "mushroom_knowledge",
        "cay nam" to "mushroom_knowledge",
        "nam tri thuc" to "mushroom_knowledge",
        "nam be go" to "mushroom_shelf",
        "nam go" to "mushroom_shelf",
        "nam than cay" to "mushroom_shelf",
        "cay leo" to "support_vine",
        "day leo" to "support_vine",
    )
}

/**
 * Minimal RFC-8259 subset parser for flat JSON arrays of objects (`creatures.json`).
 */
private class SimpleJsonArrayParser(private val src: String) {
    private var idx = 0

    fun parseArrayOfObjects(): List<Map<String, Any?>> {
        skipWhitespace()
        if (idx >= src.length || src[idx] != '[') return emptyList()
        idx++
        val result = mutableListOf<Map<String, Any?>>()
        skipWhitespace()
        if (idx < src.length && src[idx] == ']') {
            idx++
            return result
        }
        while (idx < src.length) {
            skipWhitespace()
            if (idx < src.length && src[idx] == '{') {
                result += parseObject()
            } else {
                break
            }
            skipWhitespace()
            if (idx < src.length && src[idx] == ',') {
                idx++
                continue
            }
            if (idx < src.length && src[idx] == ']') {
                idx++
            }
            break
        }
        return result
    }

    private fun parseObject(): Map<String, Any?> {
        val map = linkedMapOf<String, Any?>()
        if (idx >= src.length || src[idx] != '{') return map
        idx++
        skipWhitespace()
        if (idx < src.length && src[idx] == '}') {
            idx++
            return map
        }
        while (idx < src.length) {
            skipWhitespace()
            if (idx >= src.length || src[idx] != '"') break
            val key = parseString()
            skipWhitespace()
            if (idx >= src.length || src[idx] != ':') break
            idx++
            skipWhitespace()
            map[key] = parseValue()
            skipWhitespace()
            if (idx < src.length && src[idx] == ',') {
                idx++
                continue
            }
            if (idx < src.length && src[idx] == '}') {
                idx++
            }
            break
        }
        return map
    }

    private fun parseValue(): Any? {
        if (idx >= src.length) return null
        return when (val ch = src[idx]) {
            '"' -> parseString()
            '-', in '0'..'9' -> parseNumber()
            't' -> if (src.startsWith("true", idx)) { idx += 4; true } else null
            'f' -> if (src.startsWith("false", idx)) { idx += 5; false } else null
            'n' -> if (src.startsWith("null", idx)) { idx += 4; null } else null
            else -> {
                idx++
                ch.toString()
            }
        }
    }

    private fun parseString(): String {
        val sb = StringBuilder()
        idx++ // opening quote
        while (idx < src.length) {
            val ch = src[idx++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (idx >= src.length) break
                    when (val esc = src[idx++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (idx + 4 <= src.length) {
                                val code = src.substring(idx, idx + 4).toIntOrNull(16)
                                if (code != null) sb.append(code.toChar())
                                idx += 4
                            }
                        }
                        else -> sb.append(esc)
                    }
                }
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun parseNumber(): Double? {
        val start = idx
        if (idx < src.length && src[idx] == '-') idx++
        while (idx < src.length && src[idx] in "0123456789.eE+-") {
            idx++
        }
        return src.substring(start, idx).toDoubleOrNull()
    }

    private fun skipWhitespace() {
        while (idx < src.length && src[idx].isWhitespace()) {
            idx++
        }
    }
}

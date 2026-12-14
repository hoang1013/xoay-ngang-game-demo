package com.example.audio

import com.example.model.DifficultyTuningCatalog
import com.example.model.ParentDifficultyMode
import com.example.model.SpeciesId
import java.text.Normalizer
import kotlin.math.max
import kotlin.math.min

enum class MatchKind {
    EXACT_OR_NAME,
    ANIMAL_SOUND,
    NO_MATCH,
}

data class FuzzyMatchResult(
    val matched: Boolean,
    val score: Float,
    val matchedKeyword: String,
)

data class RecognizedSpeechCandidate(
    val text: String,
    val confidence: Float? = null,
)

data class SpeciesSpeechMatchResult(
    val matched: Boolean,
    val kind: MatchKind,
    val score: Float,
    val matchedKeyword: String,
    val bestSpokenCandidate: String,
)

data class SpeciesVoiceProfile(
    val nameKeywords: List<String>,
    val soundKeywords: List<String>,
    val primaryKeywords: List<String> = emptyList(),
)

object SpeechFuzzyMatcher {

    const val STRICT_FULL_SIMILARITY_THRESHOLD = 0.75f
    const val STRICT_CORE_SYLLABLE_THRESHOLD = 0.85f
    const val MIN_CONFIDENCE_SCORE = 0.45f
    const val SUPER_FULL_SIMILARITY_THRESHOLD = 0.82f
    const val SUPER_CORE_SYLLABLE_THRESHOLD = 0.90f

    const val DEFAULT_THRESHOLD = STRICT_FULL_SIMILARITY_THRESHOLD
    const val SUPER_THRESHOLD = SUPER_FULL_SIMILARITY_THRESHOLD

    private const val RELATED_OTHER_SYLLABLE_THRESHOLD = 0.65f

    /**
     * Natural Vietnamese classifiers that toddlers commonly prepend to a creature's name
     * (e.g. "con ếch", "bạn sâu", "chú cún") without adding unrelated/nonsense content.
     */
    private val HARMLESS_CLASSIFIERS: Set<String> = setOf(
        "con", "bạn", "chú", "bé", "cái", "bác", "cô", "anh", "chị", "em",
    )

    private val speciesProfiles: Map<SpeciesId, SpeciesVoiceProfile> = mapOf(
        SpeciesId.KNOWLEDGE_TREE to SpeciesVoiceProfile(
            nameKeywords = listOf("cây tri thức", "cái cây", "mầm cây", "cây cổ thụ"),
            soundKeywords = listOf("xào xạc", "rì rào"),
            primaryKeywords = listOf("cây tri thức", "cây"),
        ),
        SpeciesId.MEADOW_GRASS to SpeciesVoiceProfile(
            nameKeywords = listOf("thảm cỏ xanh", "thảm cỏ", "bãi cỏ", "cỏ xanh"),
            soundKeywords = listOf("xào xạc", "vi vu"),
            primaryKeywords = listOf("cỏ"),
        ),
        SpeciesId.SUPPORT_VINE to SpeciesVoiceProfile(
            nameKeywords = listOf("cây leo", "dây leo", "cây leo bổ trợ"),
            soundKeywords = listOf("xào xạc", "rì rào"),
            primaryKeywords = listOf("dây leo", "cây leo"),
        ),
        SpeciesId.KNOWLEDGE_MUSHROOM to SpeciesVoiceProfile(
            nameKeywords = listOf("nấm tri thức", "cây nấm", "nấm đỏ"),
            soundKeywords = listOf("bụp bụp"),
            primaryKeywords = listOf("nấm"),
        ),
        SpeciesId.BUTTERFLY to SpeciesVoiceProfile(
            nameKeywords = listOf("bướm vàng", "con bướm vàng", "con bướm", "bươm bướm"),
            soundKeywords = listOf("vỗ cánh", "phấp phới"),
            primaryKeywords = listOf("bướm"),
        ),
        SpeciesId.HONEY_BEE to SpeciesVoiceProfile(
            nameKeywords = listOf("ong mật", "con ong mật", "con ong", "bạn ong"),
            soundKeywords = listOf("vo ve", "vo vo"),
            primaryKeywords = listOf("ong"),
        ),
        SpeciesId.LADYBUG to SpeciesVoiceProfile(
            nameKeywords = listOf("bọ rùa", "con bọ rùa", "bọ cánh cứng"),
            soundKeywords = listOf("rè rè"),
            primaryKeywords = listOf("bọ rùa", "bọ"),
        ),
        SpeciesId.FIREFLY to SpeciesVoiceProfile(
            nameKeywords = listOf("đom đóm", "con đom đóm", "bạn đom đóm"),
            soundKeywords = listOf("lấp lánh", "nhấp nháy"),
            primaryKeywords = listOf("đom đóm"),
        ),
        SpeciesId.DRAGONFLY to SpeciesVoiceProfile(
            nameKeywords = listOf("chuồn chuồn", "con chuồn chuồn"),
            soundKeywords = listOf("vù vù"),
            primaryKeywords = listOf("chuồn chuồn", "chuồn"),
        ),
        SpeciesId.CATERPILLAR to SpeciesVoiceProfile(
            nameKeywords = listOf("sâu bướm", "con sâu bướm", "con sâu", "sâu róm"),
            soundKeywords = listOf("nhóp nhép"),
            primaryKeywords = listOf("sâu"),
        ),
        SpeciesId.ANTS to SpeciesVoiceProfile(
            nameKeywords = listOf("kiến nhỏ", "con kiến nhỏ", "con kiến", "đàn kiến"),
            soundKeywords = listOf("rúc rích"),
            primaryKeywords = listOf("kiến"),
        ),
        SpeciesId.SPARROW to SpeciesVoiceProfile(
            nameKeywords = listOf("chim sẻ", "con chim sẻ", "chim sẻ đồng"),
            soundKeywords = listOf("chíp chíp", "chiếp chiếp"),
            primaryKeywords = listOf("chim sẻ", "sẻ"),
        ),
        SpeciesId.WOODPECKER to SpeciesVoiceProfile(
            nameKeywords = listOf("chim gõ kiến", "con chim gõ kiến", "gõ kiến"),
            soundKeywords = listOf("cốc cốc", "cốc cốc cốc"),
            primaryKeywords = listOf("gõ kiến"),
        ),
        SpeciesId.OWL to SpeciesVoiceProfile(
            nameKeywords = listOf("cú mèo", "con cú mèo", "con cú", "chim cú"),
            soundKeywords = listOf("hú hú", "cú cú"),
            primaryKeywords = listOf("cú mèo", "cú"),
        ),
        SpeciesId.PARROT to SpeciesVoiceProfile(
            nameKeywords = listOf("chim vẹt", "con chim vẹt", "con vẹt", "bạn vẹt"),
            soundKeywords = listOf("chíp chíp", "xin chào"),
            primaryKeywords = listOf("vẹt"),
        ),
        SpeciesId.SMALL_FROG to SpeciesVoiceProfile(
            nameKeywords = listOf("ếch xanh", "con ếch xanh", "con ếch", "ếch con", "ếch nhỏ"),
            soundKeywords = listOf("ộp ộp", "ọp ẹp"),
            primaryKeywords = listOf("ếch"),
        ),
        SpeciesId.LARGE_FROG to SpeciesVoiceProfile(
            nameKeywords = listOf("ếch xanh", "ếch cụ", "con ếch", "ếch to", "ếch bự"),
            soundKeywords = listOf("ộp ộp", "ọp ẹp"),
            primaryKeywords = listOf("ếch"),
        ),
        SpeciesId.SNAIL to SpeciesVoiceProfile(
            nameKeywords = listOf("ốc sên", "con ốc sên", "con ốc"),
            soundKeywords = listOf("sột soạt"),
            primaryKeywords = listOf("ốc sên", "ốc"),
        ),
        SpeciesId.TORTOISE to SpeciesVoiceProfile(
            nameKeywords = listOf("rùa con", "con rùa con", "con rùa", "rùa cạn"),
            soundKeywords = listOf("lục cục"),
            primaryKeywords = listOf("rùa"),
        ),
        SpeciesId.CHAMELEON to SpeciesVoiceProfile(
            nameKeywords = listOf("tắc kè hoa", "con tắc kè hoa", "tắc kè", "con tắc kè"),
            soundKeywords = listOf("tắc kè tắc kè"),
            primaryKeywords = listOf("tắc kè"),
        ),
        SpeciesId.SQUIRREL to SpeciesVoiceProfile(
            nameKeywords = listOf("sóc nâu", "con sóc nâu", "con sóc", "bạn sóc"),
            soundKeywords = listOf("chít chít"),
            primaryKeywords = listOf("sóc"),
        ),
        SpeciesId.KITTEN to SpeciesVoiceProfile(
            nameKeywords = listOf("mèo con", "con mèo con", "con mèo", "bé mèo"),
            soundKeywords = listOf("meo meo"),
            primaryKeywords = listOf("mèo"),
        ),
        SpeciesId.PUPPY to SpeciesVoiceProfile(
            nameKeywords = listOf("cún con", "con cún con", "con cún", "chó con", "con chó"),
            soundKeywords = listOf("gâu gâu"),
            primaryKeywords = listOf("cún", "chó"),
        ),
        SpeciesId.WHITE_RABBIT to SpeciesVoiceProfile(
            nameKeywords = listOf("thỏ trắng", "con thỏ trắng", "con thỏ", "bé thỏ"),
            soundKeywords = listOf("tưng tưng"),
            primaryKeywords = listOf("thỏ"),
        ),
        SpeciesId.FIELD_MOUSE to SpeciesVoiceProfile(
            nameKeywords = listOf("chuột đồng", "con chuột đồng", "con chuột", "bé chuột"),
            soundKeywords = listOf("chít chít"),
            primaryKeywords = listOf("chuột"),
        ),
    )

    private val extraEntryProfiles: Map<String, SpeciesVoiceProfile> = mapOf(
        "frog_green" to speciesProfiles.getValue(SpeciesId.SMALL_FROG),
        "frog_yellow_tree" to SpeciesVoiceProfile(
            nameKeywords = listOf("nhái vàng", "con nhái vàng", "nhái cây", "nhái", "ếch vàng"),
            soundKeywords = listOf("réc réc", "ộp ộp"),
            primaryKeywords = listOf("nhái vàng", "nhái"),
        ),
        "frog_red_mad" to SpeciesVoiceProfile(
            nameKeywords = listOf("ếch điên", "con ếch điên", "ếch đỏ", "con ếch đỏ"),
            soundKeywords = listOf("ộp ộp", "ọp ẹp"),
            primaryKeywords = listOf("ếch điên", "ếch đỏ", "ếch"),
        ),
        "toad_purple_giant" to SpeciesVoiceProfile(
            nameKeywords = listOf("cóc đại", "con cóc đại", "cóc tím", "con cóc", "bác cóc"),
            soundKeywords = listOf("ồm ộp", "ộp ộp"),
            primaryKeywords = listOf("cóc đại", "cóc"),
        ),
        "mushroom_knowledge" to SpeciesVoiceProfile(
            nameKeywords = listOf("nấm đỏ", "cây nấm đỏ", "cây nấm", "nấm tri thức", "nấm"),
            soundKeywords = emptyList(),
            primaryKeywords = listOf("nấm đỏ", "nấm"),
        ),
        "mushroom_shelf" to SpeciesVoiceProfile(
            nameKeywords = listOf("nấm bệ gỗ", "nấm gỗ", "nấm thân cây", "cây nấm gỗ"),
            soundKeywords = emptyList(),
            primaryKeywords = listOf("nấm bệ gỗ", "nấm gỗ", "nấm"),
        ),
        "support_vine" to SpeciesVoiceProfile(
            nameKeywords = listOf("cây leo", "dây leo", "dây leo xanh", "cây dây leo"),
            soundKeywords = emptyList(),
            primaryKeywords = listOf("cây leo", "dây leo"),
        ),
        "caterpillar" to speciesProfiles.getValue(SpeciesId.CATERPILLAR),
        "golden_butterfly" to speciesProfiles.getValue(SpeciesId.BUTTERFLY),
        "honey_bee" to speciesProfiles.getValue(SpeciesId.HONEY_BEE),
        "ladybug" to speciesProfiles.getValue(SpeciesId.LADYBUG),
        "dragonfly" to speciesProfiles.getValue(SpeciesId.DRAGONFLY),
        "firefly" to speciesProfiles.getValue(SpeciesId.FIREFLY),
        "ant" to speciesProfiles.getValue(SpeciesId.ANTS),
        "snail" to speciesProfiles.getValue(SpeciesId.SNAIL),
        "baby_turtle" to speciesProfiles.getValue(SpeciesId.TORTOISE),
        "sparrow" to speciesProfiles.getValue(SpeciesId.SPARROW),
        "woodpecker" to speciesProfiles.getValue(SpeciesId.WOODPECKER),
        "owl" to speciesProfiles.getValue(SpeciesId.OWL),
        "parrot" to speciesProfiles.getValue(SpeciesId.PARROT),
        "squirrel" to speciesProfiles.getValue(SpeciesId.SQUIRREL),
        "white_rabbit" to speciesProfiles.getValue(SpeciesId.WHITE_RABBIT),
        "kitten" to speciesProfiles.getValue(SpeciesId.KITTEN),
        "puppy" to speciesProfiles.getValue(SpeciesId.PUPPY),
        "field_mouse" to speciesProfiles.getValue(SpeciesId.FIELD_MOUSE),
        "chameleon" to speciesProfiles.getValue(SpeciesId.CHAMELEON),
        "spider" to SpeciesVoiceProfile(
            nameKeywords = listOf("nhện nhỏ", "con nhện nhỏ", "con nhện", "bạn nhện"),
            soundKeywords = emptyList(),
            primaryKeywords = listOf("nhện"),
        ),
        "koi_carp" to SpeciesVoiceProfile(
            nameKeywords = listOf("cá chép", "con cá chép", "cá chép đỏ", "cá koi", "cá vàng"),
            soundKeywords = emptyList(),
            primaryKeywords = listOf("cá chép", "cá"),
        ),
        "skylark" to SpeciesVoiceProfile(
            nameKeywords = listOf("chim sơn ca", "con chim sơn ca", "sơn ca"),
            soundKeywords = listOf("líu lo"),
            primaryKeywords = listOf("sơn ca"),
        ),
        "bear" to SpeciesVoiceProfile(
            nameKeywords = listOf("gấu rừng", "con gấu rừng", "gấu nâu", "con gấu"),
            soundKeywords = listOf("gừ gừ"),
            primaryKeywords = listOf("gấu"),
        ),
        "forest_bear" to SpeciesVoiceProfile(
            nameKeywords = listOf("gấu rừng", "con gấu rừng", "gấu nâu", "con gấu"),
            soundKeywords = listOf("gừ gừ"),
            primaryKeywords = listOf("gấu"),
        ),
        "elephant" to SpeciesVoiceProfile(
            nameKeywords = listOf("voi rừng", "con voi rừng", "voi con", "con voi"),
            soundKeywords = listOf("huýt huýt"),
            primaryKeywords = listOf("voi"),
        ),
        "rhino" to SpeciesVoiceProfile(
            nameKeywords = listOf("tê giác", "con tê giác", "bạn tê giác"),
            soundKeywords = emptyList(),
            primaryKeywords = listOf("tê giác"),
        ),
        "boar" to SpeciesVoiceProfile(
            nameKeywords = listOf("lợn rừng", "con lợn rừng", "heo rừng", "con lợn", "con heo"),
            soundKeywords = listOf("ủn ỉn"),
            primaryKeywords = listOf("lợn", "heo"),
        ),
        "wild_boar" to SpeciesVoiceProfile(
            nameKeywords = listOf("lợn rừng", "con lợn rừng", "heo rừng", "con lợn", "con heo"),
            soundKeywords = listOf("ủn ỉn"),
            primaryKeywords = listOf("lợn", "heo"),
        ),
        "beaver" to SpeciesVoiceProfile(
            nameKeywords = listOf("hải ly", "con hải ly", "bạn hải ly"),
            soundKeywords = emptyList(),
            primaryKeywords = listOf("hải ly"),
        ),
        "tiger_leopard" to SpeciesVoiceProfile(
            nameKeywords = listOf("báo đốm", "con báo đốm", "con báo", "con hổ"),
            soundKeywords = listOf("gừ gừ"),
            primaryKeywords = listOf("báo"),
        ),
        "giraffe" to SpeciesVoiceProfile(
            nameKeywords = listOf("hươu cao cổ", "con hươu cao cổ", "con hươu"),
            soundKeywords = emptyList(),
            primaryKeywords = listOf("hươu"),
        ),
        "monkey" to SpeciesVoiceProfile(
            nameKeywords = listOf("khỉ con", "con khỉ con", "con khỉ", "bạn khỉ"),
            soundKeywords = listOf("khẹc khẹc"),
            primaryKeywords = listOf("khỉ"),
        ),
        "snake" to SpeciesVoiceProfile(
            nameKeywords = listOf("rắn xanh", "con rắn xanh", "con rắn"),
            soundKeywords = listOf("xì xì"),
            primaryKeywords = listOf("rắn"),
        ),
        "eagle" to SpeciesVoiceProfile(
            nameKeywords = listOf("đại bàng", "con đại bàng", "chim đại bàng", "chim ưng"),
            soundKeywords = emptyList(),
            primaryKeywords = listOf("đại bàng"),
        ),
    )

    fun thresholdForMode(mode: ParentDifficultyMode): Float =
        DifficultyTuningCatalog.forMode(mode).speechMatchThreshold

    fun speciesThresholdForMode(mode: ParentDifficultyMode): Float = when (mode) {
        ParentDifficultyMode.GENTLE -> STRICT_FULL_SIMILARITY_THRESHOLD
        ParentDifficultyMode.DEFAULT -> STRICT_FULL_SIMILARITY_THRESHOLD
        ParentDifficultyMode.SUPER -> SUPER_FULL_SIMILARITY_THRESHOLD
    }

    fun coreSyllableThresholdForMode(mode: ParentDifficultyMode): Float = when (mode) {
        ParentDifficultyMode.SUPER -> SUPER_CORE_SYLLABLE_THRESHOLD
        else -> STRICT_CORE_SYLLABLE_THRESHOLD
    }

    fun profileForSpecies(species: SpeciesId): SpeciesVoiceProfile =
        speciesProfiles[species] ?: SpeciesVoiceProfile(
            nameKeywords = (listOf(species.nameVi, "con ${species.nameVi}")).distinct(),
            soundKeywords = emptyList(),
            primaryKeywords = derivePrimaryKeywords(species.nameVi),
        )

    fun profileForEntry(
        entryId: String,
        displayName: String = "",
        linkedSpecies: SpeciesId? = null,
    ): SpeciesVoiceProfile {
        val normalizedId = entryId.trim().lowercase()
        val extra = extraEntryProfiles[normalizedId]
        val base = extra ?: linkedSpecies?.let { profileForSpecies(it) }
        val cleanDisplay = displayName.trim()
        val targetNames = buildList {
            if (cleanDisplay.isNotBlank()) {
                add(cleanDisplay)
                add("con $cleanDisplay")
            }
            if (base != null) addAll(base.nameKeywords)
        }.distinct()
        val primary = buildList {
            if (base != null) addAll(base.primaryKeywords)
            if (isEmpty() && cleanDisplay.isNotBlank()) addAll(derivePrimaryKeywords(cleanDisplay))
        }.distinct()
        return SpeciesVoiceProfile(
            nameKeywords = targetNames.ifEmpty { listOf(entryId) },
            soundKeywords = base?.soundKeywords.orEmpty(),
            primaryKeywords = primary,
        )
    }

    private fun derivePrimaryKeywords(displayName: String): List<String> {
        val tokens = normalizeText(displayName).split(' ').filter { it.isNotBlank() }
        if (tokens.size < 2) return emptyList()
        val first = tokens.first()
        return if (first in HARMLESS_CLASSIFIERS || first == "chim") {
            listOf(tokens.drop(1).joinToString(" "))
        } else {
            listOf(first)
        }
    }

    fun matchSpeciesSpeech(
        spokenCandidates: List<String>,
        species: SpeciesId,
        mode: ParentDifficultyMode = ParentDifficultyMode.DEFAULT,
        confidenceScores: List<Float>? = null,
    ): SpeciesSpeechMatchResult {
        val profile = profileForSpecies(species)
        val candidates = pairCandidatesWithConfidence(spokenCandidates, confidenceScores)
        return matchProfileSpeechStrict(
            candidates = candidates,
            profile = profile,
            samplePhrase = species.nameVi,
            mode = mode,
        )
    }

    fun matchEntrySpeech(
        spokenCandidates: List<String>,
        entryId: String,
        displayName: String = "",
        linkedSpecies: SpeciesId? = null,
        mode: ParentDifficultyMode = ParentDifficultyMode.DEFAULT,
        confidenceScores: List<Float>? = null,
    ): SpeciesSpeechMatchResult {
        val profile = profileForEntry(
            entryId = entryId,
            displayName = displayName,
            linkedSpecies = linkedSpecies,
        )
        val candidates = pairCandidatesWithConfidence(spokenCandidates, confidenceScores)
        val samplePhrase = displayName.ifBlank { profile.nameKeywords.firstOrNull().orEmpty() }
        return matchProfileSpeechStrict(
            candidates = candidates,
            profile = profile,
            samplePhrase = samplePhrase,
            mode = mode,
        )
    }

    fun matchProfileSpeech(
        spokenCandidates: List<String>,
        profile: SpeciesVoiceProfile,
        mode: ParentDifficultyMode = ParentDifficultyMode.DEFAULT,
        confidenceScores: List<Float>? = null,
    ): SpeciesSpeechMatchResult {
        val candidates = pairCandidatesWithConfidence(spokenCandidates, confidenceScores)
        val samplePhrase = profile.nameKeywords.firstOrNull().orEmpty()
        return matchProfileSpeechStrict(
            candidates = candidates,
            profile = profile,
            samplePhrase = samplePhrase,
            mode = mode,
        )
    }

    private fun pairCandidatesWithConfidence(
        spokenCandidates: List<String>,
        confidenceScores: List<Float>?,
    ): List<RecognizedSpeechCandidate> {
        return spokenCandidates.mapIndexed { idx, raw ->
            val conf = if (confidenceScores != null && idx < confidenceScores.size) {
                confidenceScores[idx]
            } else {
                null
            }
            RecognizedSpeechCandidate(text = raw.trim(), confidence = conf)
        }
    }

    /**
     * Strict Vietnamese speech matcher:
     * 1. Normalizes all candidates & target names (lowercase, remove punctuation, collapse spaces,
     *    Unicode NFC) while preserving Vietnamese diacritics (`có xét dấu tiếng Việt`).
     * 2. Filters out candidates with reported confidence `< 0.45f` unless exact string match.
     * 3. Passes ONLY if:
     *    - Full-phrase Normalized Levenshtein Similarity against target name/phrase `>= 0.75f`
     *      (or `>= 0.82f` in `SUPER`), OR
     *    - For multi-syllable names (`>= 2` syllables), a primary keyword syllable/core achieves
     *      `>= 0.85f` (`>= 0.90f` in `SUPER`) AND there are NO unrelated/nonsense extra words.
     * 4. Rejects empty results, unrelated words (`"con gà"`, `"a lô"`), or noise transcriptions.
     */
    fun matchProfileSpeechStrict(
        candidates: List<RecognizedSpeechCandidate>,
        profile: SpeciesVoiceProfile,
        samplePhrase: String,
        mode: ParentDifficultyMode = ParentDifficultyMode.DEFAULT,
    ): SpeciesSpeechMatchResult {
        val nonBlankCandidates = candidates.filter { it.text.isNotBlank() }
        val topRawSpoken = nonBlankCandidates.firstOrNull()?.text.orEmpty()
        val primaryDisplay = samplePhrase.ifBlank { profile.nameKeywords.firstOrNull().orEmpty() }

        if (nonBlankCandidates.isEmpty()) {
            return SpeciesSpeechMatchResult(
                matched = false,
                kind = MatchKind.NO_MATCH,
                score = 0f,
                matchedKeyword = primaryDisplay,
                bestSpokenCandidate = "",
            )
        }

        val fullThreshold = speciesThresholdForMode(mode)
        val coreThreshold = coreSyllableThresholdForMode(mode)

        val normalizedTargets = buildList {
            if (samplePhrase.isNotBlank()) add(normalizeText(samplePhrase))
            profile.nameKeywords.forEach { kw ->
                val norm = normalizeText(kw)
                if (norm.isNotBlank()) add(norm)
            }
        }.distinct()

        val allTargetTokens: Set<String> = normalizedTargets
            .flatMap { it.split(' ') }
            .filter { it.isNotBlank() }
            .toSet()

        val primaryNormList = profile.primaryKeywords
            .map { normalizeText(it) }
            .filter { it.isNotBlank() }
            .distinct()

        val isMultiSyllableTarget = normalizedTargets.any { it.split(' ').count { t -> t.isNotBlank() } >= 2 }

        var bestRejectedScore = 0f
        var bestRejectedKeyword = primaryDisplay

        for (candidate in nonBlankCandidates) {
            val spokenNorm = normalizeText(candidate.text)
            if (spokenNorm.isBlank()) continue

            val isExactStringMatch = normalizedTargets.any { it == spokenNorm }
            val conf = candidate.confidence
            // Confidence gate: discard candidates with < 0.45f UNLESS exact character-for-character match
            if (conf != null && conf >= 0f && conf < MIN_CONFIDENCE_SCORE && !isExactStringMatch) {
                continue
            }

            if (isExactStringMatch) {
                return SpeciesSpeechMatchResult(
                    matched = true,
                    kind = MatchKind.EXACT_OR_NAME,
                    score = 1.0f,
                    matchedKeyword = primaryDisplay,
                    bestSpokenCandidate = candidate.text,
                )
            }

            // Criterion A: Full-phrase Normalized Levenshtein Similarity >= 0.75f (with Vietnamese diacritics)
            var bestFullForCandidate = 0f
            var bestTargetForCandidate = primaryDisplay
            for (targetNorm in normalizedTargets) {
                val sim = similarity(spokenNorm, targetNorm)
                if (sim > bestFullForCandidate) {
                    bestFullForCandidate = sim
                    bestTargetForCandidate = targetNorm
                }
            }
            if (bestFullForCandidate >= fullThreshold) {
                return SpeciesSpeechMatchResult(
                    matched = true,
                    kind = MatchKind.EXACT_OR_NAME,
                    score = bestFullForCandidate,
                    matchedKeyword = bestTargetForCandidate,
                    bestSpokenCandidate = candidate.text,
                )
            }

            // Criterion B: Multi-syllable names (>= 2 syllables) -> core primary keyword >= 0.85f
            // AND no completely unrelated/nonsense words around it.
            var bestCoreForCandidate = 0f
            if (isMultiSyllableTarget && primaryNormList.isNotEmpty()) {
                val spokenTokens = spokenNorm.split(' ').filter { it.isNotBlank() }
                for (primaryNorm in primaryNormList) {
                    val primaryTokens = primaryNorm.split(' ').filter { it.isNotBlank() }
                    val windowSize = primaryTokens.size
                    if (windowSize == 0 || spokenTokens.size < windowSize) continue

                    for (start in 0..(spokenTokens.size - windowSize)) {
                        val windowStr = spokenTokens.subList(start, start + windowSize).joinToString(" ")
                        val windowSim = similarity(windowStr, primaryNorm)
                        if (windowSim >= coreThreshold) {
                            val extraTokens = spokenTokens.filterIndexed { idx, _ ->
                                idx < start || idx >= start + windowSize
                            }
                            val hasUnrelatedWord = extraTokens.any { tok ->
                                val isClassifier = tok in HARMLESS_CLASSIFIERS
                                val matchesTargetPart = allTargetTokens.any { targetTok ->
                                    similarity(tok, targetTok) >= RELATED_OTHER_SYLLABLE_THRESHOLD
                                }
                                !isClassifier && !matchesTargetPart
                            }
                            if (!hasUnrelatedWord) {
                                if (windowSim > bestCoreForCandidate) {
                                    bestCoreForCandidate = windowSim
                                }
                            }
                        }
                    }
                }
            }

            if (bestCoreForCandidate >= coreThreshold) {
                return SpeciesSpeechMatchResult(
                    matched = true,
                    kind = MatchKind.EXACT_OR_NAME,
                    score = bestCoreForCandidate,
                    matchedKeyword = primaryDisplay,
                    bestSpokenCandidate = candidate.text,
                )
            }

            if (bestFullForCandidate > bestRejectedScore) {
                bestRejectedScore = bestFullForCandidate
                bestRejectedKeyword = bestTargetForCandidate
            }
        }

        return SpeciesSpeechMatchResult(
            matched = false,
            kind = MatchKind.NO_MATCH,
            score = bestRejectedScore,
            matchedKeyword = bestRejectedKeyword,
            bestSpokenCandidate = topRawSpoken,
        )
    }

    /**
     * Legacy keyword helper retained for backward-compatible unit utility checks.
     */
    fun matchKeywords(
        spokenCandidates: List<String>,
        keywords: List<String>,
        threshold: Float = 0.65f,
    ): FuzzyMatchResult {
        val eval = evaluateKeywordGroup(spokenCandidates, keywords)
        return FuzzyMatchResult(
            matched = eval.score >= threshold,
            score = eval.score,
            matchedKeyword = eval.matchedKeyword.ifBlank { keywords.firstOrNull().orEmpty() },
        )
    }

    private data class CandidateEval(
        val score: Float,
        val matchedKeyword: String,
        val spokenCandidate: String,
    )

    private fun evaluateKeywordGroup(
        spokenCandidates: List<String>,
        keywords: List<String>,
    ): CandidateEval {
        var bestScore = 0f
        var bestKeyword = keywords.firstOrNull().orEmpty()
        var bestSpoken = spokenCandidates.firstOrNull().orEmpty()

        for (rawSpoken in spokenCandidates) {
            val spokenNorm = normalizeText(rawSpoken)
            val spokenAscii = stripDiacritics(spokenNorm)
            if (spokenNorm.isBlank()) continue

            for (rawKw in keywords) {
                val kwNorm = normalizeText(rawKw)
                val kwAscii = stripDiacritics(kwNorm)
                if (kwNorm.isBlank()) continue

                if (kwNorm == spokenNorm) {
                    return CandidateEval(1.0f, rawKw, rawSpoken)
                }

                val exactDiacriticScore = similarity(spokenNorm, kwNorm)
                val asciiScore = if (kwAscii == spokenAscii) {
                    if (kwAscii.length <= 2) 0.86f else 0.94f
                } else {
                    similarity(spokenAscii, kwAscii) * 0.90f
                }
                val candidateScore = max(exactDiacriticScore, asciiScore)
                if (candidateScore > bestScore) {
                    bestScore = candidateScore
                    bestKeyword = rawKw
                    bestSpoken = rawSpoken
                }
            }
        }

        return CandidateEval(
            score = bestScore,
            matchedKeyword = bestKeyword,
            spokenCandidate = bestSpoken,
        )
    }

    fun similarity(a: String, b: String): Float {
        if (a.isEmpty() && b.isEmpty()) return 1f
        val maxLen = max(a.length, b.length)
        if (maxLen == 0) return 1f
        val dist = levenshtein(a, b)
        return (1f - dist.toFloat() / maxLen.toFloat()).coerceIn(0f, 1f)
    }

    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length

        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)

        for (i in a.indices) {
            curr[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                curr[j + 1] = min(
                    min(curr[j] + 1, prev[j + 1] + 1),
                    prev[j] + cost,
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }

    fun normalizeText(input: String): String {
        val nfc = Normalizer.normalize(input.trim(), Normalizer.Form.NFC)
        return nfc
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun stripDiacritics(input: String): String {
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace('đ', 'd')
    }
}

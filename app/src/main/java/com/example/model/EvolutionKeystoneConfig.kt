package com.example.model

data class EvolutionKeystoneSpec(
    val fromLevel: Int,
    val toLevel: Int,
    val creatureId: String,
    val displayName: String,
    val letters: List<String>,
    val decoyLetters: List<String>,
    val showGhostHints: Boolean,
    val speechText: String,
    val notebookCreatureId: String? = null,
    val linkedSpeciesId: SpeciesId? = null,
)

object EvolutionKeystoneConfig {
    val milestones: List<EvolutionKeystoneSpec> = listOf(
        EvolutionKeystoneSpec(
            fromLevel = 1,
            toLevel = 2,
            creatureId = "ant",
            displayName = "Kiến",
            letters = listOf("K", "I", "Ế", "N"),
            decoyLetters = emptyList(),
            showGhostHints = true,
            speechText = "Kiến! Bé hãy ghép tên bạn Kiến để Cây Tri Thức lớn lên cấp 2 nhé!",
            notebookCreatureId = "ant",
            linkedSpeciesId = SpeciesId.ANTS,
        ),
        EvolutionKeystoneSpec(
            fromLevel = 3,
            toLevel = 4,
            creatureId = "frog",
            displayName = "Ếch",
            letters = listOf("Ế", "C", "H"),
            decoyLetters = emptyList(),
            showGhostHints = true,
            speechText = "Ếch! Bé hãy ghép tên bạn Ếch để Cây Tri Thức lớn lên cấp 4 nhé!",
            notebookCreatureId = "frog_green",
            linkedSpeciesId = SpeciesId.SMALL_FROG,
        ),
        EvolutionKeystoneSpec(
            fromLevel = 5,
            toLevel = 6,
            creatureId = "squirrel",
            displayName = "Sóc",
            letters = listOf("S", "Ó", "C"),
            decoyLetters = emptyList(),
            showGhostHints = true,
            speechText = "Sóc! Bé hãy ghép tên bạn Sóc để Cây Tri Thức lớn lên cấp 6 nhé!",
            notebookCreatureId = "squirrel",
            linkedSpeciesId = SpeciesId.SQUIRREL,
        ),
        EvolutionKeystoneSpec(
            fromLevel = 7,
            toLevel = 8,
            creatureId = "spider",
            displayName = "Nhện",
            letters = listOf("N", "H", "Ệ", "N"),
            decoyLetters = listOf("M"),
            showGhostHints = false,
            speechText = "Nhện! Bé hãy ghép tên bạn Nhện để Cây Tri Thức lớn lên cấp 8 nhé!",
            notebookCreatureId = "spider",
            linkedSpeciesId = null,
        ),
        EvolutionKeystoneSpec(
            fromLevel = 9,
            toLevel = 10,
            creatureId = "turtle",
            displayName = "Rùa",
            letters = listOf("R", "Ù", "A"),
            decoyLetters = listOf("C"),
            showGhostHints = false,
            speechText = "Rùa! Bé hãy ghép tên bạn Rùa để Cây Tri Thức lớn lên cấp 10 nhé!",
            notebookCreatureId = "baby_turtle",
            linkedSpeciesId = SpeciesId.TORTOISE,
        ),
        EvolutionKeystoneSpec(
            fromLevel = 11,
            toLevel = 12,
            creatureId = "monkey",
            displayName = "Khỉ",
            letters = listOf("K", "H", "Ỉ"),
            decoyLetters = listOf("T", "A"),
            showGhostHints = false,
            speechText = "Khỉ! Bé hãy ghép tên bạn Khỉ để Cây Tri Thức lớn lên cấp 12 nhé!",
            notebookCreatureId = "monkey",
            linkedSpeciesId = null,
        ),
        EvolutionKeystoneSpec(
            fromLevel = 13,
            toLevel = 14,
            creatureId = "bird",
            displayName = "Chim",
            letters = listOf("C", "H", "I", "M"),
            decoyLetters = listOf("N", "Ô"),
            showGhostHints = false,
            speechText = "Chim! Bé hãy ghép tên bạn Chim để Cây Tri Thức lớn lên cấp 14 nhé!",
            notebookCreatureId = "sparrow",
            linkedSpeciesId = SpeciesId.SPARROW,
        ),
        EvolutionKeystoneSpec(
            fromLevel = 15,
            toLevel = 16,
            creatureId = "elephant",
            displayName = "Voi",
            letters = listOf("V", "O", "I"),
            decoyLetters = listOf("B", "A"),
            showGhostHints = false,
            speechText = "Voi! Bé hãy ghép tên bạn Voi để Cây Tri Thức lớn lên cấp 16 nhé!",
            notebookCreatureId = "elephant",
            linkedSpeciesId = null,
        ),
    )

    private val byFromLevel: Map<Int, EvolutionKeystoneSpec> = milestones.associateBy { it.fromLevel }
    private val byCreatureId: Map<String, EvolutionKeystoneSpec> = milestones.associateBy { it.creatureId }

    fun specForTransition(fromLevel: Int): EvolutionKeystoneSpec? = byFromLevel[fromLevel]

    fun resolveNotebookCreatureId(creatureId: String): String? =
        byCreatureId[creatureId]?.notebookCreatureId

    fun resolveSpeciesId(creatureId: String): SpeciesId? =
        byCreatureId[creatureId]?.linkedSpeciesId

    /**
     * Checks whether [typedWord] (e.g. `"rùa "` or `"Rùa"` for Lv 9 -> Lv 10) matches the
     * configured animal name for the evolution milestone starting at [fromLevel], trimming
     * leading/trailing spaces and comparing case-insensitively.
     */
    fun matchesTypedWord(fromLevel: Int, typedWord: String): Boolean {
        val spec = specForTransition(fromLevel) ?: return false
        val normalized = typedWord.trim()
        if (normalized.isEmpty()) return false
        return normalized.equals(spec.displayName.trim(), ignoreCase = true) ||
            normalized.equals(spec.letters.joinToString(""), ignoreCase = true)
    }
}

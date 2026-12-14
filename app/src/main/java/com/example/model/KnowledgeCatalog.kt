package com.example.model

object KnowledgeCatalog {

    val vietnameseAlphabet29: List<String> = listOf(
        "A", "Ă", "Â", "B", "C", "D", "Đ",
        "E", "Ê", "G", "H", "I", "K", "L",
        "M", "N", "O", "Ô", "Ơ", "P", "Q",
        "R", "S", "T", "U", "Ư", "V", "X", "Y",
    )

    val numberWordsVi: Map<Int, String> = mapOf(
        1 to "Một",
        2 to "Hai",
        3 to "Ba",
        4 to "Bốn",
        5 to "Năm",
        6 to "Sáu",
        7 to "Bảy",
        8 to "Tám",
        9 to "Chín",
        10 to "Mười",
        11 to "Mười một",
        12 to "Mười hai",
        13 to "Mười ba",
        14 to "Mười bốn",
        15 to "Mười lăm",
        16 to "Mười sáu",
        17 to "Mười bảy",
        18 to "Mười tám",
        19 to "Mười chín",
        20 to "Hai mươi",
    )

    fun numberWord(value: Int): String {
        numberWordsVi[value]?.let { return it }
        if (value in 21..99) {
            val tens = value / 10
            val units = value % 10
            val tensWord = when (tens) {
                2 -> "Hai mươi"
                3 -> "Ba mươi"
                4 -> "Bốn mươi"
                5 -> "Năm mươi"
                6 -> "Sáu mươi"
                7 -> "Bảy mươi"
                8 -> "Tám mươi"
                9 -> "Chín mươi"
                else -> tens.toString()
            }
            val unitWord = when (units) {
                0 -> ""
                1 -> " mốt"
                4 -> " tư"
                5 -> " lăm"
                else -> " " + (numberWordsVi[units]?.lowercase() ?: units.toString())
            }
            return "$tensWord$unitWord"
        }
        return value.toString()
    }

    fun letterSpokenName(letter: String): String = when (letter.uppercase()) {
        "A" -> "Chữ A"
        "Ă" -> "Chữ Á có dấu trăng"
        "Â" -> "Chữ Ớ đội mũ"
        "B" -> "Chữ Bờ"
        "C" -> "Chữ Cờ"
        "D" -> "Chữ Dờ"
        "Đ" -> "Chữ Đờ có gạch ngang"
        "E" -> "Chữ E"
        "Ê" -> "Chữ Ê đội mũ"
        "G" -> "Chữ Gờ"
        "H" -> "Chữ Hờ"
        "I" -> "Chữ I ngắn"
        "K" -> "Chữ Ca"
        "L" -> "Chữ E Lờ"
        "M" -> "Chữ Em Mờ"
        "N" -> "Chữ En Nờ"
        "O" -> "Chữ O tròn"
        "Ô" -> "Chữ Ô đội mũ"
        "Ơ" -> "Chữ Ơ có râu"
        "P" -> "Chữ Pờ"
        "Q" -> "Chữ Cu"
        "R" -> "Chữ E Rờ"
        "S" -> "Chữ Ét Sì"
        "T" -> "Chữ Tờ"
        "U" -> "Chữ U"
        "Ư" -> "Chữ Ư có râu"
        "V" -> "Chữ Vờ"
        "X" -> "Chữ Ích Xì"
        "Y" -> "Chữ I dài"
        else -> "Chữ $letter"
    }

    fun speciesForLetter(letter: String): SpeciesId = when (letter.uppercase()) {
        "A", "Ă", "Â" -> SpeciesId.LADYBUG
        "B" -> SpeciesId.BUTTERFLY
        "C", "U" -> SpeciesId.OWL
        "D", "Đ" -> SpeciesId.DRAGONFLY
        "E", "Ê" -> SpeciesId.SMALL_FROG
        "G" -> SpeciesId.WOODPECKER
        "H" -> SpeciesId.CHAMELEON
        "I", "K" -> SpeciesId.ANTS
        "L" -> SpeciesId.SUPPORT_VINE
        "M" -> SpeciesId.KITTEN
        "N" -> SpeciesId.KNOWLEDGE_MUSHROOM
        "O", "Ô", "Ơ" -> SpeciesId.HONEY_BEE
        "P" -> SpeciesId.PUPPY
        "Q" -> SpeciesId.TORTOISE
        "R" -> SpeciesId.TORTOISE
        "S" -> SpeciesId.SQUIRREL
        "T" -> SpeciesId.WHITE_RABBIT
        "Ư" -> SpeciesId.SNAIL
        "V" -> SpeciesId.PARROT
        "X", "Y" -> SpeciesId.FIELD_MOUSE
        else -> SpeciesId.SPARROW
    }

    fun treeStageForXp(xp: Int): TreeStage = when {
        xp >= TreeStage.GIANT_GREAT.minXp -> TreeStage.GIANT_GREAT
        xp >= TreeStage.ANCIENT.minXp -> TreeStage.ANCIENT
        xp >= TreeStage.WOODY_MATURE.minXp -> TreeStage.WOODY_MATURE
        xp >= TreeStage.SAPLING.minXp -> TreeStage.SAPLING
        else -> TreeStage.SEEDLING
    }

    fun traceWaypointsForLetter(letter: String): List<Pair<Float, Float>> = when (letter.uppercase()) {
        "O", "Ô", "Ơ" -> listOf(
            0.35f to 0.78f,
            0.26f to 0.83f,
            0.35f to 0.89f,
            0.46f to 0.84f,
            0.36f to 0.78f,
        )
        "C" -> listOf(
            0.44f to 0.78f,
            0.31f to 0.79f,
            0.28f to 0.84f,
            0.33f to 0.89f,
            0.45f to 0.88f,
        )
        "S" -> listOf(
            0.44f to 0.78f,
            0.30f to 0.80f,
            0.37f to 0.84f,
            0.44f to 0.87f,
            0.29f to 0.89f,
        )
        "U", "Ư" -> listOf(
            0.29f to 0.78f,
            0.30f to 0.86f,
            0.37f to 0.89f,
            0.44f to 0.86f,
            0.45f to 0.78f,
        )
        else -> listOf( // "A", "Ă", "Â" peak shape
            0.28f to 0.89f,
            0.33f to 0.83f,
            0.37f to 0.77f,
            0.42f to 0.83f,
            0.47f to 0.89f,
        )
    }

    val avatarChoices: List<SpeciesId> = listOf(
        SpeciesId.WHITE_RABBIT,
        SpeciesId.KITTEN,
        SpeciesId.PUPPY,
        SpeciesId.SQUIRREL,
        SpeciesId.PARROT,
        SpeciesId.SMALL_FROG,
    )

    val journalSpecies: List<SpeciesId> = SpeciesId.entries.filter {
        it != SpeciesId.MEADOW_GRASS
    }

    val colorNamesVi: List<String> = com.example.model.chameleon.ChameleonAnimationEngine.allColorNamesVi
}

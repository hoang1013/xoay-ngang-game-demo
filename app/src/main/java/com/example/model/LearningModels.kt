package com.example.model

enum class AnimalKind(
    val displayName: String,
    val stickerId: String,
    val greeting: String,
) {
    FOX("Cáo Cam", "sticker_fox", "Chào bé! Tớ là Cáo Cam tinh nghịch!"),
    BEAR("Gấu Nâu", "sticker_bear", "Ùm ba la! Gấu Nâu thích ăn mật ong lắm!"),
    RABBIT("Thỏ Bông", "sticker_rabbit", "Nhảy tưng tưng! Thỏ Bông chào bạn nhỏ!"),
    COW("Bò Sữa", "sticker_cow", "Ùm bò! Bò Sữa tặng bé ly sữa thơm nè!"),
    CAT("Mèo Mướp", "sticker_cat", "Meo meo! Mèo Mướp thích chơi chữ cái lắm!"),
    DOG("Cún Vàng", "sticker_dog", "Gâu gâu! Cún Vàng vẫy đuôi mừng bé!"),
    DUCK("Vịt Vàng", "sticker_duck", "Cạp cạp! Vịt Vàng bơi tung tăng dưới hồ!"),
    FROG("Ếch Xanh", "sticker_frog", "Ộp ộp! Ếch Xanh nhảy qua lá sen nè!"),
    MONKEY("Khỉ Con", "sticker_monkey", "Khẹc khẹc! Khỉ Con leo cây hái chuối!"),
    SQUIRREL("Sóc Nâu", "sticker_squirrel", "Chít chít! Sóc Nâu chạy nhanh lắm đó!"),
    TURTLE("Rùa Xanh", "sticker_turtle", "Chậm mà chắc! Rùa Xanh vẫy chào bé!"),
    BEE("Ong Mật", "sticker_bee", "Vo ve! Ong Mật chăm chỉ tìm hoa ngọt!"),
    TIGER("Hổ Con", "sticker_tiger", "Gầm gừ nhẹ! Hổ Con hiền khô à!"),
    ELEPHANT("Voi Con", "sticker_elephant", "Ò e! Voi Con vẫy chiếc vòi dài nè!"),
    ROOSTER("Gà Trống", "sticker_rooster", "Ò ó o! Gà Trống gọi mặt trời thức dậy!"),
    PIG("Heo Hồng", "sticker_pig", "Ủn ỉn! Heo Hồng tròn vo đáng yêu!"),
    DEER("Nai Vàng", "sticker_deer", "Chào bé! Nai Vàng dạo chơi trong rừng xanh!"),
    HEDGEHOG("Nhím Xù", "sticker_hedgehog", "Sột soạt! Nhím Xù đi nhặt táo chín!"),
}

data class ToneVariant(
    val toneName: String,
    val glyph: String,
    val exampleWord: String,
    val spokenPhrase: String,
)

data class LetterItem(
    val id: String,
    val uppercase: String,
    val lowercase: String,
    val hasDiacritic: Boolean,
    val diacriticHint: String,
    val word: String,
    val animalKind: AnimalKind,
    val spokenPhrase: String,
    val colorIndex: Int,
    val tones: List<ToneVariant> = emptyList(),
)

data class NumberItem(
    val id: String,
    val value: Int,
    val vietnameseName: String,
    val spokenPhrase: String,
    val animalKind: AnimalKind,
    val colorIndex: Int,
)

enum class TiltSensitivity(val label: String, val multiplier: Float) {
    GENTLE("Nhẹ nhàng", 0.7f),
    MEDIUM("Vừa phải", 1.05f),
    FAST("Nhanh nhạy", 1.45f),
}

data class ChildProgress(
    val stars: Int = 0,
    val discoveredIds: Set<String> = emptySet(),
    val unlockedStickers: Set<String> = setOf(AnimalKind.FOX.stickerId, AnimalKind.RABBIT.stickerId),
    val ttsEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val tiltSensitivity: TiltSensitivity = TiltSensitivity.MEDIUM,
)

object Routes {
    const val ROUTE_HUB = "hub"
    const val ROUTE_ALPHABET = "alphabet"
    const val ROUTE_APPLE_TREE = "apple_tree"
    const val ROUTE_MYSTERY_GIFT = "mystery_gift"
    const val ROUTE_GYRO_RACE = "gyro_race"
    const val ROUTE_STICKER_BOOK = "sticker_book"
}

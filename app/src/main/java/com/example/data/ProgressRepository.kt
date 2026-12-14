package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.KnowledgeCatalog
import com.example.model.ParentDifficultyMode
import com.example.model.SavedProgress
import com.example.model.SpeciesId
import com.example.model.TamingCatalog
import com.example.model.TreeStage
import com.example.model.planting.MeadowFloraEngine
import com.example.model.planting.PlantSeedType
import com.example.model.planting.PlantedMeadowFlora
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.knowledgeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cay_tri_thuc_progress",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class ProgressRepository(private val context: Context) {

    private object Keys {
        val XP = intPreferencesKey("xp")
        val HIGHEST_STAGE_LEVEL = intPreferencesKey("highest_stage_level")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val CHEST_LETTERS = stringSetPreferencesKey("chest_letters")
        val CHEST_SEEDS = intPreferencesKey("chest_seeds")
        val CHEST_OTHER_SEEDS = intPreferencesKey("chest_other_seeds")
        val CHEST_UNSEEN_COUNT = intPreferencesKey("chest_unseen_count")
        val UNLOCKED_SPECIES = stringSetPreferencesKey("unlocked_species")
        val SPOKEN_MASTERED = stringSetPreferencesKey("spoken_mastered")
        val PROFILE_NAME = stringPreferencesKey("profile_name")
        val SELECTED_AVATAR = stringPreferencesKey("selected_avatar")
        val CUSTOM_AVATAR_PATH = stringPreferencesKey("custom_avatar_path")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val SFX_ENABLED = booleanPreferencesKey("sfx_enabled")
        val VOICE_VOLUME = floatPreferencesKey("voice_volume")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val BGM_ENABLED = booleanPreferencesKey("bgm_enabled")
        val BGM_VOLUME = floatPreferencesKey("bgm_volume")
        val PARENT_MODE = stringPreferencesKey("parent_mode")
        val PARENT_PIN = stringPreferencesKey("parent_pin")
        val SMALL_FROG_DELAY = floatPreferencesKey("small_frog_delay")
        val LARGE_FROG_DELAY = floatPreferencesKey("large_frog_delay")
        val TAMED_FROG_COUNT = intPreferencesKey("tamed_frog_count")
        val HAS_TAMED_GREEN_WOODPECKER = booleanPreferencesKey("has_tamed_green_woodpecker")
        val WILD_WOODPECKERS_BEFRIENDED = intPreferencesKey("wild_woodpeckers_befriended")
        val LETTER_BAG_COUNTS = stringPreferencesKey("letter_bag_counts")
        val TAMED_ANIMAL_IDS = stringSetPreferencesKey("tamed_animal_ids")
        val STORED_TAMED_ANIMAL_IDS = stringSetPreferencesKey("stored_tamed_animal_ids")
        val STORED_TAMED_FROG_COUNT = intPreferencesKey("stored_tamed_frog_count")
        val TAMED_FROG_EATEN_COUNTS = stringPreferencesKey("tamed_frog_eaten_counts")
        val UNLOCKED_KEYSTONE_IDS = stringSetPreferencesKey("unlocked_keystone_ids")
        val UNLOCKED_SONG_ENTRY_IDS = stringSetPreferencesKey("unlocked_song_entry_ids")
        val VINE_PLANTED = booleanPreferencesKey("vine_planted")
        val VINE_GROWTH_PROGRESS = floatPreferencesKey("vine_growth_progress")
        val VINE_ROOT_SIDE = intPreferencesKey("vine_root_side")
        val PLANTED_MUSHROOM_TIERS = stringSetPreferencesKey("planted_mushroom_tiers")
        val MUSHROOM_GROWTH_BY_TIER = stringPreferencesKey("mushroom_growth_by_tier")
        val CHEST_PLANT_SEEDS = stringPreferencesKey("chest_plant_seeds")
        val PLANTED_MEADOW_FLORA = stringPreferencesKey("planted_meadow_flora")
    }

    private val defaultUnlocked = setOf(
        SpeciesId.SPARROW.name,
        SpeciesId.BUTTERFLY.name,
        SpeciesId.CATERPILLAR.name,
        SpeciesId.KNOWLEDGE_TREE.name,
    )

    val progressFlow: Flow<SavedProgress> = context.knowledgeDataStore.data
        .catch { cause ->
            if (cause is IOException) {
                emit(emptyPreferences())
            } else {
                emit(emptyPreferences())
            }
        }
        .map { prefs ->
        val xp = prefs[Keys.XP] ?: 0
        val currentStageLevel = KnowledgeCatalog.treeStageForXp(xp).level
        val savedHighest = prefs[Keys.HIGHEST_STAGE_LEVEL] ?: currentStageLevel
        val legacyChestLetters = prefs[Keys.CHEST_LETTERS] ?: emptySet()
        val decodedCounts = TamingCatalog.decodeLetterCounts(
            raw = prefs[Keys.LETTER_BAG_COUNTS],
            fallbackSet = legacyChestLetters,
        )
        SavedProgress(
            xp = xp,
            highestTreeStageLevel = maxOf(savedHighest, currentStageLevel),
            onboardingDone = prefs[Keys.ONBOARDING_DONE] ?: false,
            chestLetters = decodedCounts.keys,
            chestSeeds = prefs[Keys.CHEST_SEEDS] ?: 1,
            chestOtherSeeds = prefs[Keys.CHEST_OTHER_SEEDS] ?: 0,
            chestUnseenCount = prefs[Keys.CHEST_UNSEEN_COUNT] ?: 0,
            unlockedSpecies = prefs[Keys.UNLOCKED_SPECIES] ?: defaultUnlocked,
            spokenMasteredSpecies = prefs[Keys.SPOKEN_MASTERED] ?: emptySet(),
            profileName = prefs[Keys.PROFILE_NAME] ?: "",
            selectedAvatar = prefs[Keys.SELECTED_AVATAR] ?: SpeciesId.WHITE_RABBIT.name,
            customAvatarPath = prefs[Keys.CUSTOM_AVATAR_PATH]?.takeIf { it.isNotBlank() },
            ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true,
            sfxEnabled = prefs[Keys.SFX_ENABLED] ?: true,
            voiceVolume = (prefs[Keys.VOICE_VOLUME] ?: 1.0f).coerceIn(0f, 1f),
            musicVolume = (prefs[Keys.MUSIC_VOLUME] ?: 0.85f).coerceIn(0f, 1f),
            bgmEnabled = prefs[Keys.BGM_ENABLED] ?: true,
            bgmVolume = (prefs[Keys.BGM_VOLUME] ?: 0.45f).coerceIn(0f, 1f),
            parentMode = prefs[Keys.PARENT_MODE] ?: ParentDifficultyMode.DEFAULT.name,
            parentPin = (prefs[Keys.PARENT_PIN] ?: "1234").takeIf { it.length == 4 && it.all(Char::isDigit) } ?: "1234",
            smallFrogDelaySec = prefs[Keys.SMALL_FROG_DELAY] ?: 1.5f,
            largeFrogDelaySec = prefs[Keys.LARGE_FROG_DELAY] ?: 0.85f,
            tamedFrogCount = (prefs[Keys.TAMED_FROG_COUNT] ?: 0).coerceIn(0, 5),
            hasTamedGreenWoodpecker = prefs[Keys.HAS_TAMED_GREEN_WOODPECKER] ?: false,
            wildWoodpeckersBefriended = (prefs[Keys.WILD_WOODPECKERS_BEFRIENDED] ?: 0).coerceAtLeast(0),
            letterCounts = decodedCounts,
            tamedAnimalIds = prefs[Keys.TAMED_ANIMAL_IDS] ?: emptySet(),
            storedTamedAnimalIds = prefs[Keys.STORED_TAMED_ANIMAL_IDS] ?: emptySet(),
            storedTamedFrogCount = (prefs[Keys.STORED_TAMED_FROG_COUNT] ?: 0).coerceIn(0, 5),
            tamedFrogEatenCounts = TamingCatalog.decodeIntList(prefs[Keys.TAMED_FROG_EATEN_COUNTS]),
            unlockedKeystoneIds = prefs[Keys.UNLOCKED_KEYSTONE_IDS] ?: emptySet(),
            unlockedSongEntryIds = prefs[Keys.UNLOCKED_SONG_ENTRY_IDS] ?: emptySet(),
            isVinePlanted = prefs[Keys.VINE_PLANTED] ?: false,
            vineGrowthProgress = (prefs[Keys.VINE_GROWTH_PROGRESS] ?: 0f).coerceIn(0f, 1f),
            vineRootSide = if ((prefs[Keys.VINE_ROOT_SIDE] ?: -1) >= 0) 1 else -1,
            plantedMushroomTiers = (prefs[Keys.PLANTED_MUSHROOM_TIERS] ?: emptySet())
                .mapNotNull { it.toIntOrNull() }
                .toSet(),
            mushroomGrowthByTier = com.example.model.MushroomGrowthRules.decodeTierGrowthMap(
                prefs[Keys.MUSHROOM_GROWTH_BY_TIER],
            ),
            plantSeedCounts = MeadowFloraEngine.decodePlantSeedCounts(
                raw = prefs[Keys.CHEST_PLANT_SEEDS],
                legacyOtherSeeds = prefs[Keys.CHEST_OTHER_SEEDS] ?: 0,
            ),
            plantedMeadowFlora = MeadowFloraEngine.decodePlantedFlora(
                raw = prefs[Keys.PLANTED_MEADOW_FLORA],
            ),
        )
    }

    suspend fun saveWorldUpdate(
        xpDelta: Int = 0,
        resetXpToZero: Boolean = false,
        onboardingDone: Boolean? = null,
        addLetter: String? = null,
        addLetters: List<String> = emptyList(),
        consumeLetter: String? = null,
        consumeLetters: List<String> = emptyList(),
        seedDelta: Int = 0,
        otherSeedDelta: Int = 0,
        unlockSpecies: SpeciesId? = null,
        masterSpokenSpecies: SpeciesId? = null,
        tamedFrogCountDelta: Int = 0,
        setTamedFrogCountExact: Int? = null,
        tameGreenWoodpecker: Boolean? = null,
        wildWoodpeckersBefriendedDelta: Int = 0,
        addTamedAnimalId: String? = null,
        addTamedAnimalIds: Set<String> = emptySet(),
        removeTamedAnimalIds: Set<String> = emptySet(),
        clearActiveTamedForRebirth: Boolean = false,
        addStoredTamedAnimalIds: Set<String> = emptySet(),
        removeStoredTamedAnimalIds: Set<String> = emptySet(),
        setStoredTamedFrogCount: Int? = null,
        setTamedFrogEatenCounts: List<Int>? = null,
        unlockKeystoneIds: Set<String> = emptySet(),
        unlockSongEntryId: String? = null,
        setVinePlanted: Boolean? = null,
        setVineGrowthProgress: Float? = null,
        setVineRootSide: Int? = null,
        resetVineForRebirth: Boolean = false,
        setPlantedMushroomTiers: Set<Int>? = null,
        setMushroomGrowthByTier: Map<Int, Float>? = null,
        resetMushroomsForRebirth: Boolean = false,
        plantSeedDeltas: Map<PlantSeedType, Int> = emptyMap(),
        setPlantedMeadowFlora: List<PlantedMeadowFlora>? = null,
    ) {
        context.knowledgeDataStore.edit { prefs ->
            val nextXp = when {
                resetXpToZero -> 0
                xpDelta != 0 -> ((prefs[Keys.XP] ?: 0) + xpDelta).coerceAtLeast(0)
                else -> prefs[Keys.XP] ?: 0
            }
            if (resetXpToZero || xpDelta != 0) {
                prefs[Keys.XP] = nextXp
                val reachedLevel = KnowledgeCatalog.treeStageForXp(nextXp).level
                val prevHighest = prefs[Keys.HIGHEST_STAGE_LEVEL] ?: TreeStage.SEEDLING.level
                if (reachedLevel > prevHighest) {
                    prefs[Keys.HIGHEST_STAGE_LEVEL] = reachedLevel
                }
            }
            if (resetXpToZero || resetVineForRebirth) {
                prefs[Keys.VINE_PLANTED] = false
                prefs[Keys.VINE_GROWTH_PROGRESS] = 0f
                prefs[Keys.VINE_ROOT_SIDE] = -1
            } else {
                if (setVinePlanted != null) {
                    prefs[Keys.VINE_PLANTED] = setVinePlanted
                }
                if (setVineGrowthProgress != null) {
                    prefs[Keys.VINE_GROWTH_PROGRESS] = setVineGrowthProgress.coerceIn(0f, 1f)
                }
                if (setVineRootSide != null) {
                    prefs[Keys.VINE_ROOT_SIDE] = if (setVineRootSide >= 0) 1 else -1
                }
            }
            if (resetXpToZero || resetMushroomsForRebirth) {
                prefs[Keys.PLANTED_MUSHROOM_TIERS] = emptySet()
                prefs[Keys.MUSHROOM_GROWTH_BY_TIER] = ""
            } else {
                if (setPlantedMushroomTiers != null) {
                    prefs[Keys.PLANTED_MUSHROOM_TIERS] = setPlantedMushroomTiers.map { it.toString() }.toSet()
                }
                if (setMushroomGrowthByTier != null) {
                    prefs[Keys.MUSHROOM_GROWTH_BY_TIER] =
                        com.example.model.MushroomGrowthRules.encodeTierGrowthMap(setMushroomGrowthByTier)
                }
            }
            if (onboardingDone != null) {
                prefs[Keys.ONBOARDING_DONE] = onboardingDone
            }

            var addedChestItems = 0
            val counts = TamingCatalog.decodeLetterCounts(
                raw = prefs[Keys.LETTER_BAG_COUNTS],
                fallbackSet = prefs[Keys.CHEST_LETTERS] ?: emptySet(),
            ).toMutableMap()
            val toAdd = buildList {
                if (addLetter != null) add(addLetter)
                addAll(addLetters)
            }
            toAdd.forEach { rawLetter ->
                val key = rawLetter.trim().uppercase()
                if (key.isNotEmpty()) {
                    counts[key] = ((counts[key] ?: 0) + 1).coerceAtMost(99)
                    addedChestItems += 1
                }
            }
            val toConsume = buildList {
                if (consumeLetter != null) add(consumeLetter)
                addAll(consumeLetters)
            }
            toConsume.forEach { rawLetter ->
                val key = rawLetter.trim().uppercase()
                val cur = counts[key] ?: 0
                if (cur <= 1) counts.remove(key) else counts[key] = cur - 1
            }
            prefs[Keys.LETTER_BAG_COUNTS] = TamingCatalog.encodeLetterCounts(counts)
            prefs[Keys.CHEST_LETTERS] = counts.keys

            if (seedDelta != 0) {
                prefs[Keys.CHEST_SEEDS] = ((prefs[Keys.CHEST_SEEDS] ?: 1) + seedDelta).coerceAtLeast(0)
                if (seedDelta > 0) addedChestItems += seedDelta
            }
            if (otherSeedDelta != 0) {
                prefs[Keys.CHEST_OTHER_SEEDS] = ((prefs[Keys.CHEST_OTHER_SEEDS] ?: 0) + otherSeedDelta).coerceAtLeast(0)
                if (otherSeedDelta > 0) addedChestItems += otherSeedDelta
            }
            if (plantSeedDeltas.isNotEmpty()) {
                val nextPlantCounts = MeadowFloraEngine.decodePlantSeedCounts(
                    raw = prefs[Keys.CHEST_PLANT_SEEDS],
                    legacyOtherSeeds = prefs[Keys.CHEST_OTHER_SEEDS] ?: 0,
                ).toMutableMap()
                plantSeedDeltas.forEach { (seedType, delta) ->
                    if (delta != 0) {
                        val updatedQty = ((nextPlantCounts[seedType] ?: 0) + delta).coerceIn(0, 99)
                        if (updatedQty > 0) {
                            nextPlantCounts[seedType] = updatedQty
                        } else {
                            nextPlantCounts.remove(seedType)
                        }
                        if (delta > 0) addedChestItems += delta
                    }
                }
                prefs[Keys.CHEST_PLANT_SEEDS] = MeadowFloraEngine.encodePlantSeedCounts(nextPlantCounts)
                prefs[Keys.CHEST_OTHER_SEEDS] = nextPlantCounts.values.sum()
            }
            if (setPlantedMeadowFlora != null) {
                prefs[Keys.PLANTED_MEADOW_FLORA] = MeadowFloraEngine.encodePlantedFlora(setPlantedMeadowFlora)
            }
            if (addedChestItems > 0) {
                prefs[Keys.CHEST_UNSEEN_COUNT] = ((prefs[Keys.CHEST_UNSEEN_COUNT] ?: 0) + addedChestItems).coerceAtMost(99)
            }

            if (unlockSpecies != null) {
                val set = (prefs[Keys.UNLOCKED_SPECIES] ?: defaultUnlocked).toMutableSet()
                set += unlockSpecies.name
                prefs[Keys.UNLOCKED_SPECIES] = set
            }
            if (masterSpokenSpecies != null) {
                val set = (prefs[Keys.SPOKEN_MASTERED] ?: emptySet()).toMutableSet()
                set += masterSpokenSpecies.name
                prefs[Keys.SPOKEN_MASTERED] = set
            }
            if (clearActiveTamedForRebirth) {
                prefs[Keys.TAMED_ANIMAL_IDS] = emptySet()
                prefs[Keys.TAMED_FROG_COUNT] = 0
                prefs[Keys.HAS_TAMED_GREEN_WOODPECKER] = false
            }
            if (setTamedFrogCountExact != null) {
                prefs[Keys.TAMED_FROG_COUNT] = setTamedFrogCountExact.coerceIn(0, 5)
            } else if (tamedFrogCountDelta != 0) {
                prefs[Keys.TAMED_FROG_COUNT] = ((prefs[Keys.TAMED_FROG_COUNT] ?: 0) + tamedFrogCountDelta).coerceIn(0, 5)
            }
            if (tameGreenWoodpecker != null) {
                prefs[Keys.HAS_TAMED_GREEN_WOODPECKER] = tameGreenWoodpecker
            }
            if (wildWoodpeckersBefriendedDelta != 0) {
                prefs[Keys.WILD_WOODPECKERS_BEFRIENDED] = ((prefs[Keys.WILD_WOODPECKERS_BEFRIENDED] ?: 0) + wildWoodpeckersBefriendedDelta).coerceAtLeast(0)
            }
            if (addTamedAnimalId != null || addTamedAnimalIds.isNotEmpty() || removeTamedAnimalIds.isNotEmpty()) {
                val set = (prefs[Keys.TAMED_ANIMAL_IDS] ?: emptySet()).toMutableSet()
                if (addTamedAnimalId != null) set += addTamedAnimalId
                set += addTamedAnimalIds
                set -= removeTamedAnimalIds
                prefs[Keys.TAMED_ANIMAL_IDS] = set
            }
            if (addStoredTamedAnimalIds.isNotEmpty() || removeStoredTamedAnimalIds.isNotEmpty()) {
                val stored = (prefs[Keys.STORED_TAMED_ANIMAL_IDS] ?: emptySet()).toMutableSet()
                stored += addStoredTamedAnimalIds
                stored -= removeStoredTamedAnimalIds
                prefs[Keys.STORED_TAMED_ANIMAL_IDS] = stored
            }
            if (setStoredTamedFrogCount != null) {
                prefs[Keys.STORED_TAMED_FROG_COUNT] = setStoredTamedFrogCount.coerceIn(0, 5)
            }
            if (setTamedFrogEatenCounts != null) {
                prefs[Keys.TAMED_FROG_EATEN_COUNTS] = TamingCatalog.encodeIntList(setTamedFrogEatenCounts)
            }
            if (unlockKeystoneIds.isNotEmpty()) {
                val existing = (prefs[Keys.UNLOCKED_KEYSTONE_IDS] ?: emptySet()).toMutableSet()
                existing += unlockKeystoneIds
                prefs[Keys.UNLOCKED_KEYSTONE_IDS] = existing
            }
            if (!unlockSongEntryId.isNullOrBlank()) {
                val songs = (prefs[Keys.UNLOCKED_SONG_ENTRY_IDS] ?: emptySet()).toMutableSet()
                songs += unlockSongEntryId
                prefs[Keys.UNLOCKED_SONG_ENTRY_IDS] = songs
            }
        }
    }

    suspend fun clearChestUnseenCount() {
        context.knowledgeDataStore.edit { it[Keys.CHEST_UNSEEN_COUNT] = 0 }
    }

    suspend fun setProfileName(name: String) {
        context.knowledgeDataStore.edit { it[Keys.PROFILE_NAME] = name.trim().take(24) }
    }

    suspend fun setAvatar(species: SpeciesId) {
        context.knowledgeDataStore.edit {
            it[Keys.SELECTED_AVATAR] = species.name
            it.remove(Keys.CUSTOM_AVATAR_PATH)
        }
    }

    suspend fun setCustomAvatarPath(path: String?) {
        context.knowledgeDataStore.edit {
            if (path.isNullOrBlank()) {
                it.remove(Keys.CUSTOM_AVATAR_PATH)
            } else {
                it[Keys.CUSTOM_AVATAR_PATH] = path
            }
        }
    }

    suspend fun setTtsEnabled(enabled: Boolean) {
        context.knowledgeDataStore.edit { it[Keys.TTS_ENABLED] = enabled }
    }

    suspend fun setSfxEnabled(enabled: Boolean) {
        context.knowledgeDataStore.edit { it[Keys.SFX_ENABLED] = enabled }
    }

    suspend fun setVoiceVolume(volume: Float) {
        context.knowledgeDataStore.edit { it[Keys.VOICE_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setMusicVolume(volume: Float) {
        context.knowledgeDataStore.edit { it[Keys.MUSIC_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setBgmEnabled(enabled: Boolean) {
        context.knowledgeDataStore.edit { it[Keys.BGM_ENABLED] = enabled }
    }

    suspend fun setBgmVolume(volume: Float) {
        context.knowledgeDataStore.edit { it[Keys.BGM_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setParentMode(mode: ParentDifficultyMode) {
        context.knowledgeDataStore.edit { it[Keys.PARENT_MODE] = mode.name }
    }

    suspend fun setParentPin(pin: String) {
        if (pin.length == 4 && pin.all(Char::isDigit)) {
            context.knowledgeDataStore.edit { it[Keys.PARENT_PIN] = pin }
        }
    }

    suspend fun setFrogDelays(smallSec: Float, largeSec: Float) {
        context.knowledgeDataStore.edit {
            it[Keys.SMALL_FROG_DELAY] = smallSec.coerceIn(0.8f, 2.5f)
            it[Keys.LARGE_FROG_DELAY] = largeSec.coerceIn(0.5f, 1.5f)
        }
    }

    suspend fun setExactXp(xp: Int) {
        val clamped = xp.coerceAtLeast(0)
        context.knowledgeDataStore.edit { prefs ->
            prefs[Keys.XP] = clamped
            val reachedStageLevel = KnowledgeCatalog.treeStageForXp(clamped).level
            val prevHighest = prefs[Keys.HIGHEST_STAGE_LEVEL] ?: TreeStage.SEEDLING.level
            if (reachedStageLevel > prevHighest) {
                prefs[Keys.HIGHEST_STAGE_LEVEL] = reachedStageLevel
            }
        }
    }

    suspend fun resetAll() {
        context.knowledgeDataStore.edit { prefs ->
            prefs[Keys.XP] = 0
            prefs[Keys.ONBOARDING_DONE] = false
            prefs[Keys.CHEST_LETTERS] = emptySet()
            prefs[Keys.CHEST_SEEDS] = 1
            prefs[Keys.CHEST_OTHER_SEEDS] = 0
            prefs[Keys.CHEST_UNSEEN_COUNT] = 0
            prefs[Keys.UNLOCKED_SPECIES] = defaultUnlocked
            prefs[Keys.SPOKEN_MASTERED] = emptySet()
            prefs[Keys.TAMED_FROG_COUNT] = 0
            prefs[Keys.HAS_TAMED_GREEN_WOODPECKER] = false
            prefs[Keys.WILD_WOODPECKERS_BEFRIENDED] = 0
            prefs[Keys.LETTER_BAG_COUNTS] = ""
            prefs[Keys.TAMED_ANIMAL_IDS] = emptySet()
            prefs[Keys.STORED_TAMED_ANIMAL_IDS] = emptySet()
            prefs[Keys.STORED_TAMED_FROG_COUNT] = 0
            prefs[Keys.TAMED_FROG_EATEN_COUNTS] = ""
            prefs[Keys.UNLOCKED_KEYSTONE_IDS] = emptySet()
            prefs[Keys.UNLOCKED_SONG_ENTRY_IDS] = emptySet()
            prefs[Keys.VINE_PLANTED] = false
            prefs[Keys.VINE_GROWTH_PROGRESS] = 0f
            prefs[Keys.VINE_ROOT_SIDE] = -1
            prefs[Keys.PLANTED_MUSHROOM_TIERS] = emptySet()
            prefs[Keys.MUSHROOM_GROWTH_BY_TIER] = ""
            prefs[Keys.CHEST_PLANT_SEEDS] = ""
            prefs[Keys.PLANTED_MEADOW_FLORA] = ""
        }
    }
}

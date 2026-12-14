package com.example.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioFeedbackManager
import com.example.audio.BackgroundMusicPlayer
import com.example.audio.BlowDetector
import com.example.audio.ParrotVoiceMimicEngine
import com.example.data.ProgressRepository
import com.example.model.ActiveBug
import com.example.model.ActiveFrog
import com.example.model.AnimalEvolutionCatalog
import com.example.model.BugDepthLayer
import com.example.model.BugFlightBounds
import com.example.model.BugFlightEngine
import com.example.model.BugSpawnStyle
import com.example.model.CameraNavChoreoPhase
import com.example.model.CameraNavEngine
import com.example.model.CompanionCritter
import com.example.model.CreatureBehaviorState
import com.example.model.CreatureJournalRepository
import com.example.model.DandelionSeed
import com.example.model.DepthLane
import com.example.model.DifficultyTuningCatalog
import com.example.model.DirtDigParticle
import com.example.model.DroppedSeed
import com.example.model.DroppedToken
import com.example.model.tuning
import com.example.model.EagleHunterEngine
import com.example.model.EagleMinigameOutcome
import com.example.model.EagleMinigameState
import com.example.model.EaglePreyKind
import com.example.model.EaglePreySource
import com.example.model.EcosystemCreatureKind
import com.example.model.EcosystemEngine
import com.example.model.EcosystemState
import com.example.model.EntityAnchor
import com.example.model.EntityWorldScaleConfig
import com.example.model.EnvironmentCycleEngine
import com.example.model.EvolutionCelebrationState
import com.example.model.EvolutionGateState
import com.example.model.EvolutionKeystoneConfig
import com.example.model.EvolutionKeystoneSpec
import com.example.model.EvolutionRibbonState
import com.example.model.FallenBeehive
import com.example.model.FallingFruit
import com.example.model.FallingLeaf
import com.example.model.FeedRuleMode
import com.example.model.FrogDuelCameraViewport
import com.example.model.FrogDuelRules
import com.example.model.FrogMotionEngine
import com.example.model.FrogVariant
import com.example.model.FrogVariantRules
import com.example.model.PurpleToadPreyType
import com.example.model.TreeNestKind
import com.example.model.YellowTreeFrogPhase
import com.example.model.BoulevardColorEngine
import com.example.model.GentleHintEngine
import com.example.model.GentleHintTracker
import com.example.model.GentleTokenFlight
import com.example.model.scenes.StreamFrogMode
import com.example.model.scenes.StreamMeadowEngine
import com.example.model.GroundPhysicsEngine
import com.example.model.KnowledgeCatalog
import com.example.model.LetterDropPlanner
import com.example.model.safeCoerceIn
import com.example.model.MeadowAnimalSeparator
import com.example.model.BarkScarKind
import com.example.model.BarkWoodChipParticle
import com.example.model.MeadowDamagePatch
import com.example.model.TreeBarkScar
import com.example.model.MeadowLanePlacer
import com.example.model.MeadowObstacle
import com.example.model.MeadowPatchKind
import com.example.model.MushroomBounceSpring
import com.example.model.MushroomGrowthRules
import com.example.model.MushroomSporeParticle
import com.example.model.NightFireflyEngine
import com.example.model.NightFireflyStepResult
import com.example.model.NumberBagItem
import com.example.model.NumberWavePlanner
import com.example.model.ParentDifficultyMode
import com.example.model.TreeCameraView
import com.example.model.RainMelodyEngine
import com.example.model.ActiveSquirrel
import com.example.model.SeedKind
import com.example.model.SeedLetterPop
import com.example.model.SkyParrotEngine
import com.example.model.SkyParrotPhase
import com.example.model.SlingshotState
import com.example.model.SparrowPhase
import com.example.model.SpeciesId
import com.example.model.SquirrelBehavior
import com.example.model.SquirrelDuelState
import com.example.model.SquirrelEngine
import com.example.model.TameableAnimal
import com.example.model.TamedSquirrelHelperState
import com.example.model.TamedSquirrelPhase
import com.example.model.TamingCatalog
import com.example.model.TamingPanelMode
import com.example.model.TamingPanelState
import com.example.model.TamingTtsHintGuard
import com.example.model.TreeGeometryHelper
import com.example.model.TreeShakeReactionEngine
import com.example.model.TreeShakeReactionState
import com.example.model.TreeStage
import com.example.model.WaveRule
import com.example.model.WeatherAutoPhase
import com.example.model.planting.MeadowFloraEngine
import com.example.model.planting.PlantSeedType
import com.example.model.planting.PlantedMeadowFlora
import com.example.model.planting.SeedPlantingSessionState
import com.example.model.WindEngine
import com.example.model.WindLevel
import com.example.model.WindState
import com.example.model.WindStepResult
import com.example.model.WorldEagleState
import com.example.model.WorldPauseEngine
import com.example.model.WorldPauseState
import com.example.model.WorldPhase
import com.example.model.WorldPreyCandidate
import com.example.model.WorldScene
import com.example.model.WorldUiState
import com.example.sensor.MotionSensorManager
import com.example.ui.components.savePickedAvatarPhoto
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.example.model.StoneCompletionPhase
import com.example.model.StoneSnailMinigameState
import com.example.model.StoneTraceMode
import com.example.model.stone.CameraTransition
import com.example.model.stone.GameStateGuard
import com.example.model.stone.NormalizedPoint
import com.example.model.stone.SnailTraceEngine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class WorldViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ProgressRepository(application)
    val audioManager = AudioFeedbackManager(application)
    val bgmPlayer = BackgroundMusicPlayer(application)
    val sensorManager = MotionSensorManager(application)
    val blowDetector = BlowDetector()
    val parrotVoiceEngine = ParrotVoiceMimicEngine()

    private val _uiState = MutableStateFlow(
        WorldUiState(
            bgmEnabled = bgmPlayer.isEnabled(),
            bgmVolume = bgmPlayer.getVolume(),
        ),
    )
    val uiState: StateFlow<WorldUiState> = _uiState.asStateFlow()

    val isVietnameseTtsAvailable: StateFlow<Boolean> = audioManager.isVietnameseVoiceAvailable
    val blowIntensity: StateFlow<Float> = blowDetector.blowIntensity
    val isBlowListening: StateFlow<Boolean> = blowDetector.isListening

    private var uidCounter = 1L
    private fun nextUid(): Long = uidCounter++

    private var simAccumulator = 0f
    private var caterpillarSpawnCooldown = 7f
    private var wavePendingCooldown = 0f
    private var rainDurationSec = 0f
    private var rainFrogPending = false
    private var rainHealAccumulator = 0f
    private var shakeHeat = 0f
    private var lastStageSeen = TreeStage.SEEDLING
    private var lastTreeLevelSeen = 1
    private var hasLoadedInitialProgress = false
    private var lastPersistedVineGrowth = 0f
    private var lastPersistedMushroomGrowthSum = 0f
    private var savedOnboardingDone = false
    private var isStartingFromSplash = false
    private var envCycleState = EnvironmentCycleEngine.createInitialState()
    private var lastDuelBlockHintMs = 0L
    private var nextSequentialDropNumber = 1
    private var lessonWaveCounter = 0
    private var activeWaveHasStarted = false
    private var waveNumbersLostToWind = 0
    private var gentleHintTracker = GentleHintTracker()
    private var pauseState = WorldPauseState()
    private var wildSquirrelSpawnCooldown = 14f
    private var yellowTreeFrogSpawnCooldownSec = 9f
    private var redMadFrogSpawnCooldownSec = 11f
    private var purpleToadSpawnCooldownSec = 14f
    private var evolutionCelebrationJob: Job? = null
    private var evolutionRibbonJob: Job? = null
    private var evolutionRibbonSeq: Long = 0L
    private var tamingPromptJob: Job? = null
    private val tamingTtsGuard = TamingTtsHintGuard()
    private var isActivityPaused = false
    private var lastHandledParrotMimicEventId = 0L
    private val notebookEntriesDefaultUnlocked: Map<String, Boolean> by lazy {
        runCatching {
            CreatureJournalRepository.loadFromAssets(getApplication())
                .associate { it.id to it.unlocked }
        }.getOrDefault(emptyMap())
    }

    companion object {
        const val GROUND_Y = 0.78f
        const val GRAVITY = GroundPhysicsEngine.TOKEN_GRAVITY
        const val RESTITUTION = GroundPhysicsEngine.TOKEN_RESTITUTION
        const val TREE_CENTER_X = 0.50f
        const val TREE_MOUTH_Y = 0.57f
        const val TOKEN_LIFETIME_SEC = 300f // 5 minutes per requirement #4
        const val STONE_MINIGAME_MIN_LEVEL = 1
        const val STONE_MINIGAME_MAX_LEVEL = 7

        /**
         * Explicit 1-based display-level eligibility check (`1..7` inclusive).
         * Levels 8–16 keep the stone visible on the meadow (scaled down with tree growth)
         * but do NOT auto-trigger the stone mini-game (reserved for trunk mechanics).
         */
        fun isStoneMinigameEligibleLevel(displayTreeLevel: Int): Boolean =
            displayTreeLevel in STONE_MINIGAME_MIN_LEVEL..STONE_MINIGAME_MAX_LEVEL
    }

    fun setViewportAspectRatio(aspectRatio: Float) {
        val clamped = aspectRatio.coerceIn(1.2f, 2.5f)
        if (abs(_uiState.value.viewportAspectRatio - clamped) > 0.005f) {
            _uiState.update { it.copy(viewportAspectRatio = clamped) }
        }
    }

    init {
        val initialJournalUnlocked = CreatureJournalRepository.initialize(getApplication())
        _uiState.update { it.copy(unlockedJournalIds = initialJournalUnlocked) }
        viewModelScope.launch {
            CreatureJournalRepository.unlockedCreatureIds.collect { unlockedIds ->
                _uiState.update { current ->
                    if (current.unlockedJournalIds == unlockedIds) current
                    else current.copy(unlockedJournalIds = unlockedIds)
                }
            }
        }
        viewModelScope.launch {
            parrotVoiceEngine.snapshot.collect { snap ->
                var unlockParrotNow = false
                _uiState.update { current ->
                    val isNewMimic = snap.phase == SkyParrotPhase.MIMICKING &&
                        snap.mimicEventId > lastHandledParrotMimicEventId
                    val updatedParrot = if (isNewMimic) {
                        lastHandledParrotMimicEventId = snap.mimicEventId
                        unlockParrotNow = SpeciesId.PARROT !in current.unlockedSpecies
                        SkyParrotEngine.onStartMimicking(
                            state = current.skyParrot,
                            peakVoiceLevel = snap.peakVoiceLevel,
                            nextUid = { nextUid() },
                        ).copy(
                            micLevel = snap.micLevel,
                            playbackLevel = snap.playbackLevel,
                        )
                    } else {
                        current.skyParrot.copy(
                            phase = snap.phase,
                            micLevel = snap.micLevel,
                            playbackLevel = snap.playbackLevel,
                            peakVoiceLevel = if (snap.phase == SkyParrotPhase.IDLE_GLIDING) {
                                0f
                            } else {
                                maxOf(current.skyParrot.peakVoiceLevel, snap.peakVoiceLevel)
                            },
                        )
                    }
                    current.copy(skyParrot = updatedParrot)
                }
                if (unlockParrotNow) {
                    viewModelScope.launch {
                        repository.saveWorldUpdate(unlockSpecies = SpeciesId.PARROT)
                    }
                }
            }
        }
        viewModelScope.launch {
            repository.progressFlow.collect { saved ->
                audioManager.ttsEnabled = saved.ttsEnabled
                audioManager.sfxEnabled = saved.sfxEnabled
                audioManager.voiceVolume = saved.voiceVolume
                audioManager.musicVolume = saved.musicVolume
                bgmPlayer.applySettings(
                    enabled = saved.bgmEnabled,
                    volume = saved.bgmVolume,
                    persistToPrefs = true,
                )
                parrotVoiceEngine.playbackVolume = saved.voiceVolume
                val parsedUnlocked = saved.unlockedSpecies.mapNotNull { name ->
                    SpeciesId.entries.find { it.name == name }
                }.toSet()
                val parsedSpoken = saved.spokenMasteredSpecies.mapNotNull { name ->
                    SpeciesId.entries.find { it.name == name }
                }.toSet()
                val avatar = SpeciesId.entries.find { it.name == saved.selectedAvatar }
                    ?: SpeciesId.WHITE_RABBIT
                val parentMode = ParentDifficultyMode.entries.find { it.name == saved.parentMode }
                    ?: ParentDifficultyMode.DEFAULT
                val rawNewLevel = TreeGeometryHelper.levelForXp(saved.xp)
                val highestStage = TreeStage.entries.find { it.level == saved.highestTreeStageLevel }
                    ?: maxOf(KnowledgeCatalog.treeStageForXp(saved.xp), TreeStage.SEEDLING, compareBy { it.level })

                var newlyTriggeredGate: EvolutionKeystoneSpec? = null
                var newlyAutoOpenedGate = false
                var levelUpVineGrowthToPersist: Float? = null
                _uiState.update { current ->
                    newlyTriggeredGate = null
                    newlyAutoOpenedGate = false
                    levelUpVineGrowthToPersist = null
                    val isFirstEmission = !hasLoadedInitialProgress
                    hasLoadedInitialProgress = true
                    savedOnboardingDone = saved.onboardingDone

                    var triggeredGateSpec: EvolutionKeystoneSpec? = null
                    val newLevel = when {
                        isFirstEmission -> rawNewLevel
                        current.pendingEvolutionGate != null || current.evolutionCelebration != null -> current.treeLevel
                        current.phase == WorldPhase.ACTIVE_WORLD && rawNewLevel > current.treeLevel -> {
                            var resolved = current.treeLevel
                            while (resolved < rawNewLevel) {
                                val gate = EvolutionKeystoneConfig.specForTransition(resolved)
                                if (gate != null) {
                                    triggeredGateSpec = gate
                                    break
                                }
                                resolved += 1
                            }
                            resolved
                        }
                        else -> rawNewLevel
                    }
                    val newStage = TreeGeometryHelper.specForLevel(newLevel).stage
                    val newZoom = TreeGeometryHelper.cameraZoomForLevel(newLevel)

                    if (isFirstEmission) {
                        lastStageSeen = newStage
                        lastTreeLevelSeen = newLevel
                    }
                    val evolvedUp = !isFirstEmission && newStage.level > lastStageSeen.level
                    val leveledUp = !isFirstEmission &&
                        newLevel > lastTreeLevelSeen &&
                        current.phase == WorldPhase.ACTIVE_WORLD
                    lastStageSeen = newStage
                    lastTreeLevelSeen = newLevel

                    val nextPendingGate = current.pendingEvolutionGate
                        ?: triggeredGateSpec?.let { EvolutionGateState.create(it) }
                    val canAutoOpenGate = triggeredGateSpec != null &&
                        !current.isOverlayPaused &&
                        !current.tamingPanel.isOpen &&
                        !current.cameraNav.isScenePickerOpen &&
                        !current.cameraNav.isTransitioning &&
                        current.treeCameraView != TreeCameraView.PANORAMA_OVERVIEW &&
                        !FrogDuelRules.isDuelActive(current.activeFrogs) &&
                        !current.squirrelDuel.isActive &&
                        !current.eagleMinigame.isActive
                    val nextGateModalOpen = when {
                        nextPendingGate == null -> false
                        triggeredGateSpec != null -> canAutoOpenGate
                        else -> current.isEvolutionGateModalOpen
                    }
                    newlyTriggeredGate = triggeredGateSpec
                    newlyAutoOpenedGate = canAutoOpenGate

                    val adjustedLeaves = when {
                        current.isTreeDead -> 0
                        evolvedUp || leveledUp -> newStage.maxLeaves
                        else -> current.leafCount.safeCoerceIn(0, newStage.maxLeaves)
                    }
                    val updatedEco = if (leveledUp && !current.isTreeDead && !current.isRebirthingTree) {
                        EcosystemEngine.onTreeLevelChanged(current.ecosystem, newLevel)
                    } else {
                        current.ecosystem
                    }
                    val updatedWorldEagle = if (isFirstEmission || leveledUp) {
                        EagleHunterEngine.onTreeLevelChanged(current.worldEagle, newLevel)
                    } else {
                        current.worldEagle
                    }
                    val receivedNewChestItem = current.phase == WorldPhase.ACTIVE_WORLD &&
                        saved.chestUnseenCount > current.chestUnseenCount
                    val syncedCompanions = if (current.isRebirthingTree) {
                        emptyList()
                    } else {
                        ensureTamedCompanionsPresent(
                            existing = current.companions,
                            tamedAnimalIds = saved.tamedAnimalIds,
                        )
                    }
                    val syncedTamedSquirrel = if (
                        "tame_squirrel" in saved.tamedAnimalIds &&
                        !current.isRebirthingTree &&
                        !current.isTreeDead
                    ) {
                        val baseTamed = current.tamedSquirrel ?: SquirrelEngine.createTamedSquirrelAtCanopy(
                            treeStage = newStage,
                            treeLevel = newLevel,
                            aspectRatio = current.viewportAspectRatio,
                        )
                        if (leveledUp) {
                            SquirrelEngine.clampTamedCooldownForLevel(baseTamed, newLevel)
                        } else {
                            baseTamed
                        }
                    } else {
                        null
                    }
                    val lessonForNewLevel = TreeGeometryHelper.lessonForLevel(newLevel)
                    val resolvedView = when {
                        current.isRebirthingTree -> TreeCameraView.LOWER_ROOT
                        current.evolutionCelebration?.isPanoramaZoom == true -> TreeCameraView.PANORAMA_OVERVIEW
                        else -> TreeGeometryHelper.resolveCameraViewForLevel(current.treeCameraView, newLevel)
                    }
                    val resolvedPrevView = if (current.isRebirthingTree || !TreeGeometryHelper.isTwoViewLevel(newLevel)) {
                        TreeCameraView.LOWER_ROOT
                    } else {
                        TreeGeometryHelper.resolveCameraViewForLevel(current.previousTreeCameraView, newLevel)
                    }
                    val syncedVinePlanted = when {
                        current.isRebirthingTree -> false
                        isFirstEmission -> saved.isVinePlanted
                        else -> current.isVinePlanted || saved.isVinePlanted
                    }
                    val syncedVineRootSide = if (isFirstEmission) saved.vineRootSide else current.vineRootSide
                    val baseVineGrowth = when {
                        !syncedVinePlanted -> 0f
                        isFirstEmission -> saved.vineGrowthProgress
                        else -> maxOf(current.vineGrowthProgress, saved.vineGrowthProgress)
                    }
                    val boostedVineGrowth = if (syncedVinePlanted && leveledUp && baseVineGrowth < 1f) {
                        val boosted = (baseVineGrowth + 0.18f).coerceAtMost(1f)
                        levelUpVineGrowthToPersist = boosted
                        boosted
                    } else {
                        baseVineGrowth
                    }
                    val syncedVineWiggle = if (syncedVinePlanted && leveledUp && baseVineGrowth < 1f) {
                        maxOf(current.vineWiggleSec, 0.7f)
                    } else if (!syncedVinePlanted) {
                        0f
                    } else {
                        current.vineWiggleSec
                    }
                    if (isFirstEmission) {
                        lastPersistedVineGrowth = saved.vineGrowthProgress
                    }
                    val syncedPlantedMushroomTiers = when {
                        current.isRebirthingTree || newLevel < 6 -> emptySet()
                        isFirstEmission -> saved.plantedMushroomTiers
                        else -> current.plantedMushroomTiers + saved.plantedMushroomTiers
                    }
                    val syncedMushroomGrowthByTier = when {
                        syncedPlantedMushroomTiers.isEmpty() -> emptyMap()
                        isFirstEmission -> syncedPlantedMushroomTiers.associateWith { tier ->
                            (saved.mushroomGrowthByTier[tier] ?: 0f).coerceIn(0f, 1f)
                        }
                        else -> syncedPlantedMushroomTiers.associateWith { tier ->
                            maxOf(
                                current.mushroomGrowthByTier[tier] ?: 0f,
                                saved.mushroomGrowthByTier[tier] ?: 0f,
                            ).coerceIn(0f, 1f)
                        }
                    }
                    if (isFirstEmission) {
                        lastPersistedMushroomGrowthSum = syncedMushroomGrowthByTier.values.sum()
                    }
                    val syncedFlora = if (isFirstEmission) {
                        saved.plantedMeadowFlora
                    } else {
                        val liveById = current.plantedMeadowFlora.associateBy { it.id }
                        saved.plantedMeadowFlora.map { item -> liveById[item.id] ?: item }
                    }
                    current.copy(
                        xp = saved.xp,
                        treeLevel = newLevel,
                        treeStage = newStage,
                        cameraZoom = if (current.isRebirthingTree) TreeGeometryHelper.cameraZoomForLevel(1) else newZoom,
                        treeCameraView = resolvedView,
                        previousTreeCameraView = resolvedPrevView,
                        highestTreeStage = if (highestStage.level >= newStage.level) highestStage else newStage,
                        leafCount = adjustedLeaves,
                        hiddenHealth = updatedEco.hiddenHealth,
                        ecosystem = updatedEco,
                        worldEagle = updatedWorldEagle,
                        treeLevelUpTrigger = if (leveledUp) current.treeLevelUpTrigger + 1 else current.treeLevelUpTrigger,
                        isVinePlanted = syncedVinePlanted,
                        vineGrowthProgress = boostedVineGrowth,
                        vineRootSide = syncedVineRootSide,
                        vineWiggleSec = syncedVineWiggle,
                        plantedMushroomTiers = syncedPlantedMushroomTiers,
                        mushroomGrowthByTier = syncedMushroomGrowthByTier,
                        treeMushroomGrowth = syncedMushroomGrowthByTier.values.maxOrNull() ?: 0f,
                        wavesCompletedInLevel = if (leveledUp) 0 else current.wavesCompletedInLevel,
                        wavesTargetInLevel = lessonForNewLevel.wavesTargetForLevel,
                        chestLetters = saved.chestLetters,
                        letterCounts = saved.letterCounts,
                        tamedAnimalIds = saved.tamedAnimalIds,
                        storedTamedAnimalIds = saved.storedTamedAnimalIds,
                        storedTamedFrogCount = saved.storedTamedFrogCount,
                        tamedFrogEatenCounts = saved.tamedFrogEatenCounts,
                        companions = syncedCompanions,
                        tamedSquirrel = syncedTamedSquirrel,
                        chestSeeds = saved.chestSeeds,
                        chestOtherSeeds = saved.chestOtherSeeds,
                        plantSeedCounts = saved.plantSeedCounts,
                        plantedMeadowFlora = syncedFlora,
                        chestUnseenCount = saved.chestUnseenCount,
                        chestNewItemTrigger = if (receivedNewChestItem) current.chestNewItemTrigger + 1 else current.chestNewItemTrigger,
                        unlockedSpecies = parsedUnlocked,
                        spokenMasteredSpecies = parsedSpoken,
                        unlockedSongEntryIds = saved.unlockedSongEntryIds,
                        profileName = saved.profileName,
                        selectedAvatar = avatar,
                        customAvatarPath = saved.customAvatarPath,
                        ttsEnabled = saved.ttsEnabled,
                        sfxEnabled = saved.sfxEnabled,
                        voiceVolume = saved.voiceVolume,
                        musicVolume = saved.musicVolume,
                        bgmEnabled = saved.bgmEnabled,
                        bgmVolume = saved.bgmVolume,
                        parentMode = parentMode,
                        parentPin = saved.parentPin,
                        smallFrogDelaySec = saved.smallFrogDelaySec,
                        largeFrogDelaySec = saved.largeFrogDelaySec,
                        tamedFrogCount = saved.tamedFrogCount,
                        // Only active when the player genuinely assembled the letters for GÕ KIẾN (`tame_woodpecker`)!
                        hasTamedGreenWoodpecker = "tame_woodpecker" in saved.tamedAnimalIds,
                        wildWoodpeckersBefriended = saved.wildWoodpeckersBefriended,
                        pendingEvolutionGate = nextPendingGate,
                        isEvolutionGateModalOpen = nextGateModalOpen,
                        unlockedKeystoneIds = saved.unlockedKeystoneIds,
                    )
                }
                levelUpVineGrowthToPersist?.let { persisted ->
                    if (abs(persisted - saved.vineGrowthProgress) > 0.005f) {
                        lastPersistedVineGrowth = persisted
                        repository.saveWorldUpdate(setVineGrowthProgress = persisted)
                    }
                }
                newlyTriggeredGate?.let { gateSpec ->
                    audioManager.playSparkle()
                    if (!newlyAutoOpenedGate) {
                        audioManager.speak(gateSpec.speechText)
                    }
                }
                if (saved.unlockedKeystoneIds.isNotEmpty()) {
                    CreatureJournalRepository.unlockCreatures(saved.unlockedKeystoneIds)
                }
                if (saved.hasTamedGreenWoodpecker && "tame_woodpecker" !in saved.tamedAnimalIds) {
                    repository.saveWorldUpdate(tameGreenWoodpecker = false)
                }
            }
        }

        // Listen to phone shakes (landscape up-down): cycle 1 rustles canopy lightly; cycle 2 triggers full tree shake
        viewModelScope.launch {
            sensorManager.shakes.collect { shakeEvent ->
                if (shakeEvent.isFullTrigger) {
                    onDeviceShake()
                } else {
                    onDeviceShakeCyclePreview()
                }
            }
        }
    }

    fun onPlayPressed() {
        if (_uiState.value.phase != WorldPhase.SPLASH_PLAY || isStartingFromSplash) return
        isStartingFromSplash = true
        audioManager.playCelebrate()
        audioManager.speak("Chào bé yêu đến với Cây Tri Thức!")
        viewModelScope.launch {
            try {
                for (i in 1..20) {
                    _uiState.update { it.copy(cameraPanProgress = i / 20f) }
                    delay(22)
                }
                val alreadyOnboarded = savedOnboardingDone || _uiState.value.xp >= 10
                if (alreadyOnboarded) {
                    enterActiveWorld()
                } else {
                    startOnboardingBugs()
                }
            } finally {
                isStartingFromSplash = false
            }
        }
    }

    private fun startOnboardingBugs() {
        val bugs = listOf(
            BugFlightEngine.createFlyingBug(
                uid = nextUid(),
                species = SpeciesId.BUTTERFLY,
                assignedNumber = 1,
                depthLayer = BugDepthLayer.MID,
                spawnDelaySec = 0f,
                forcedSpawnStyle = BugSpawnStyle.EDGE_FLY_IN,
            ),
            BugFlightEngine.createFlyingBug(
                uid = nextUid(),
                species = SpeciesId.LADYBUG,
                assignedNumber = 2,
                depthLayer = BugDepthLayer.NEAR,
                spawnDelaySec = 0.25f,
                forcedSpawnStyle = BugSpawnStyle.FAR_APPROACH,
            ),
            BugFlightEngine.createFlyingBug(
                uid = nextUid(),
                species = SpeciesId.HONEY_BEE,
                assignedNumber = 3,
                depthLayer = BugDepthLayer.MID,
                spawnDelaySec = 0.50f,
                forcedSpawnStyle = BugSpawnStyle.EDGE_FLY_IN,
            ),
            BugFlightEngine.createFlyingBug(
                uid = nextUid(),
                species = SpeciesId.DRAGONFLY,
                assignedNumber = 4,
                depthLayer = BugDepthLayer.NEAR,
                spawnDelaySec = 0.75f,
                forcedSpawnStyle = BugSpawnStyle.FAR_APPROACH,
            ),
        )
        _uiState.update {
            it.copy(
                phase = WorldPhase.ONBOARDING_BUGS,
                onboardingBugsTapped = 0,
                activeBugs = bugs,
            )
        }
        syncAppearedCreaturesToJournal(_uiState.value)
    }

    fun onTapBug(bugUid: Long) {
        val state = _uiState.value
        val bug = state.activeBugs.find { it.uid == bugUid } ?: return

        if (state.phase == WorldPhase.ONBOARDING_BUGS) {
            val newCount = state.onboardingBugsTapped + 1
            audioManager.playPop()
            audioManager.speak(KnowledgeCatalog.numberWord(newCount))
            val remaining = state.activeBugs.filterNot { it.uid == bugUid }
            _uiState.update {
                it.copy(onboardingBugsTapped = newCount, activeBugs = remaining)
            }
            if (remaining.isEmpty()) {
                triggerOnboardingSparrowAndRain()
            }
            return
        }

        if (state.phase != WorldPhase.ACTIVE_WORLD) return
        if (state.treeCameraView == TreeCameraView.PANORAMA_OVERVIEW) return
        onUserMeadowInteraction()

        // Insect LOD optimization (Lv 12+, cameraZoom <= 1.00f in LOWER_ROOT): disabled in UPPER_CANOPY or zoomed Frog Duel
        val activeDuelViewport = FrogDuelCameraViewport.forState(
            isDuelActive = FrogDuelRules.isDuelActive(state.activeFrogs),
            treeLevel = state.treeLevel,
            cameraZoom = state.cameraZoom,
        )
        val allowZoomedDuelBugTap = activeDuelViewport != null &&
            activeDuelViewport.visibleBounds.contains(bug.normX, bug.normY) &&
            bug.depthLayer.isSwattable
        val isLockedTargetBug = bug.lockedByFrogUid != null
        if (!allowZoomedDuelBugTap && !isLockedTargetBug && EntityWorldScaleConfig.shouldUseInsectLod(bug.species, state.cameraZoom, state.treeCameraView)) return

        // Background FAR / FAR_HAZY bugs cannot be swatted
        if (!bug.depthLayer.isSwattable) return

        val tuning = state.parentMode.tuning

        // While any frog is in Angry Duel Mini-Game, player can ONLY swat the bug currently targeted by a frog (or fake decoy bee in SUPER)!
        if (!FrogDuelRules.canSwatBug(bug, state.activeFrogs)) {
            audioManager.playPop()
            val nowMs = System.currentTimeMillis()
            if (nowMs - lastDuelBlockHintMs > 3000L) {
                lastDuelBlockHintMs = nowMs
                audioManager.speak("Đang thi đấu! Bé chỉ được đập chú bọ mà ếch đang nhắm tới thôi nhé!")
            }
            return
        }

        // SUPER Frog Duel Decoy Bee penalty: tapping a fake bee deducts 1 point!
        if (bug.isFakeDecoyBee) {
            audioManager.playBoing(0)
            audioManager.speak("Ôi! Đó là ong giả rồi! Bé bị trừ 1 điểm, cẩn thận nhé!")
            _uiState.update { s ->
                s.copy(
                    activeBugs = s.activeBugs.filterNot { it.uid == bugUid },
                    frogWavePlayerScore = (s.frogWavePlayerScore - 1).coerceAtLeast(0),
                )
            }
            return
        }

        // Requirement #3: Flying bug perched on Woody Mature+ tree cannot be swatted until shaken off (except in GENTLE 1-tap mode)!
        if (bug.isPerchedOnTree && !tuning.singleTapShoosAllPests) {
            audioManager.playRustle()
            audioManager.speak("Bạn bọ đang đậu trên cây! Bé lắc cây một cái để bạn ấy bay ra nhé!")
            _uiState.update { it.copy(treeBounceTrigger = it.treeBounceTrigger + 1) }
            return
        }

        val wasAngryFrogTarget = FrogDuelRules.doesPlayerScoreInDuel(bug, state.activeFrogs)
        val frogId = bug.lockedByFrogUid

        audioManager.playBoing()

        // If tree is dead, swatting bugs doesn't drop numbers; ground numbers are also capped by DifficultyTuning
        val maxMeadowNumbers = tuning.maxNumbersOnMeadowForLevel(state.treeLevel)
        val groundNumbers = state.droppedTokens.filter { it.isNumber }.map { it.numberValue }.toSet()
        if (state.parentMode == ParentDifficultyMode.GENTLE &&
            state.treeLevel == 7 &&
            !state.isTreeDead &&
            bug.isWaveBug &&
            groundNumbers.size >= maxMeadowNumbers
        ) {
            audioManager.playPop()
            audioManager.speak("Mặt cỏ đủ $maxMeadowNumbers số rồi! Bé kéo số vào cây trước nhé!")
            _uiState.update { s ->
                s.copy(
                    activeBugs = s.activeBugs.map { b ->
                        if (b.uid == bugUid && b.depthLayer.isSwattable) {
                            b.copy(
                                depthLayer = BugDepthLayer.FAR,
                                layerHoldSec = 2.5f,
                                flightScale = BugDepthLayer.FAR.baseScale,
                                lockedByFrogUid = null,
                            )
                        } else {
                            b
                        }
                    },
                )
            }
            return
        }
        val remainingBugsAfterTap = state.activeBugs.filterNot { it.uid == bugUid }
        val shouldDropNumber = !state.isTreeDead &&
            bug.isWaveBug &&
            groundNumbers.size < maxMeadowNumbers

        val dropResolution = if (shouldDropNumber) {
            val res = NumberWavePlanner.resolveLessonSwattedDrop(
                treeLevel = state.treeLevel,
                swattedBug = bug,
                remainingBugs = remainingBugsAfterTap,
                groundNumbers = groundNumbers,
                nextSequentialStart = nextSequentialDropNumber,
                parentMode = state.parentMode,
            )
            nextSequentialDropNumber = res.nextSequentialCursor
            res
        } else {
            null
        }
        val dropNumber = dropResolution?.droppedNumber ?: bug.assignedNumber.coerceIn(1, 50)
        val dropDisplayLabel = dropResolution?.displayLabel
        val dropShowDots = dropResolution?.showCountingDots ?: (tuning.alwaysShowCountingDots && dropNumber in 1..10)
        val syncedRemainingBugs = dropResolution?.updatedRemainingBugs ?: remainingBugsAfterTap

        if (shouldDropNumber) {
            if (!dropDisplayLabel.isNullOrBlank()) {
                val spokenExpr = dropDisplayLabel.replace("+", " cộng ").replace("-", " trừ ")
                audioManager.speak("Phép tính $spokenExpr!")
            } else {
                audioManager.speak(KnowledgeCatalog.numberWord(dropNumber))
            }
        } else if (!state.isTreeDead && bug.isWaveBug && groundNumbers.size >= maxMeadowNumbers) {
            audioManager.speak("Mặt cỏ đủ $maxMeadowNumbers số rồi! Bé kéo số vào cây trước nhé!")
        } else {
            audioManager.speak("Đập trúng rồi!")
        }

        val laneCounts = laneCountsOf(state.droppedTokens, state.droppedSeeds)
        val obstacles = buildMeadowObstacles(state)
        val newToken = if (shouldDropNumber) {
            val targetLane = MeadowLanePlacer.pickBalancedLane(
                laneCounts = laneCounts,
                preferredX = bug.normX,
                stage = state.treeStage,
                obstacles = obstacles,
                cameraZoom = state.cameraZoom,
                allowedLanes = tuning.allowedNumberLanes(),
                tokenScale = tuning.numberTokenScaleMultiplier,
            )
            val existingInLane = state.droppedTokens.filter { it.depthLane == targetLane }.map { it.normX }
            val targetSafeX = MeadowLanePlacer.resolveSafeX(
                rawX = bug.normX,
                lane = targetLane,
                stage = state.treeStage,
                existingXInSameLane = existingInLane,
                obstacles = obstacles,
                cameraZoom = state.cameraZoom,
                tokenScale = tuning.numberTokenScaleMultiplier,
            )
            val vxDir = ((targetSafeX - bug.normX) * 0.55f).coerceIn(-0.22f, 0.22f) + (Random.nextFloat() - 0.5f) * 0.08f
            DroppedToken(
                uid = nextUid(),
                isNumber = true,
                numberValue = dropNumber,
                normX = bug.normX.coerceIn(0.12f, 0.88f),
                normY = bug.normY.safeCoerceIn(0.25f, targetLane.groundY - 0.05f),
                vx = vxDir,
                vy = -0.18f,
                colorIndex = dropNumber % 8,
                isGlowing = state.dayNightProgress > 0.55f,
                remainingLifetimeSec = TOKEN_LIFETIME_SEC,
                depthLane = targetLane,
                tiltZDeg = MeadowLanePlacer.randomTiltZ(),
                isSettled = false,
                displayLabel = dropDisplayLabel,
                showCountingDots = dropShowDots,
            )
        } else {
            null
        }

        // Source 3: ~10% chance when swatting a bug to pop out 1 weighted letter for animal taming
        val droppedBonusLetter = if (!state.isTreeDead && Random.nextFloat() < LetterDropPlanner.BUG_SWAT_LETTER_DROP_CHANCE) {
            val pickedLetter = pickWeightedLetterForState(state)
            val letterLane = MeadowLanePlacer.pickBalancedLane(
                laneCounts = laneCounts,
                preferredX = (bug.normX + 0.08f).coerceIn(0.14f, 0.86f),
                stage = state.treeStage,
                obstacles = obstacles,
                cameraZoom = state.cameraZoom,
            )
            val letterSafeX = MeadowLanePlacer.resolveSafeX(
                rawX = (bug.normX + 0.08f).coerceIn(0.14f, 0.86f),
                lane = letterLane,
                stage = state.treeStage,
                existingXInSameLane = state.droppedTokens.filter { it.depthLane == letterLane }.map { it.normX },
                obstacles = obstacles,
                cameraZoom = state.cameraZoom,
            )
            DroppedToken(
                uid = nextUid(),
                isNumber = false,
                letterChar = pickedLetter,
                normX = bug.normX.coerceIn(0.14f, 0.86f),
                normY = bug.normY.safeCoerceIn(0.24f, letterLane.groundY - 0.06f),
                vx = ((letterSafeX - bug.normX) * 0.55f).coerceIn(-0.24f, 0.24f),
                vy = -0.22f,
                colorIndex = pickedLetter.hashCode().let { if (it < 0) -it else it } % 8,
                isGlowing = true,
                remainingLifetimeSec = TOKEN_LIFETIME_SEC,
                depthLane = letterLane,
                tiltZDeg = MeadowLanePlacer.randomTiltZ(),
                isSettled = false,
            )
        } else {
            null
        }

        val totalSwatted = state.bugsSwattedTotal + 1
        val isTenthBug = totalSwatted % 10 == 0
        val rolledSeed = MeadowFloraEngine.rollSparrowDropSeed(
            isTreeDead = state.isTreeDead,
            random = Random,
        )
        val rolledSeedKind = rolledSeed.kind

        _uiState.update { s ->
            val updatedFrogs = s.activeFrogs.map { f ->
                if (f.uid == frogId) {
                    val (clampedMissX, clampedMissY) = FrogMotionEngine.clampTongueTarget(
                        frogX = f.normX,
                        frogY = f.normY,
                        targetX = bug.normX,
                        targetY = bug.normY,
                        aspectRatio = s.viewportAspectRatio,
                    )
                    f.copy(
                        targetBugUid = null,
                        chaseBugUid = null,
                        chaseTargetX = null,
                        chaseTargetY = null,
                        chaseElapsedSec = 0f,
                        isPreparingAim = false,
                        preAimRemainingSec = 0f,
                        tongueProgress = 0.8f,
                        isMiss = true,
                        tongueTargetX = clampedMissX,
                        tongueTargetY = clampedMissY,
                        hopCooldownSec = if (f.isAngry) FrogMotionEngine.ANGRY_HOP_INTERVAL_SEC else f.hopCooldownSec,
                        nextHuntCooldownSec = if (f.isAngry) Random.nextFloat() * 1.4f + 2.4f else Random.nextFloat() * 7f + 8f,
                    )
                } else {
                    f
                }
            }
            val nextSeeds = if (isTenthBug) {
                val seedCounts = laneCountsOf(s.droppedTokens, s.droppedSeeds)
                val seedObstacles = buildMeadowObstacles(s)
                val seedLane = MeadowLanePlacer.pickBalancedLane(seedCounts, 0.54f, s.treeStage, obstacles = seedObstacles, cameraZoom = s.cameraZoom)
                val seedSafeX = MeadowLanePlacer.resolveSafeX(0.54f, seedLane, s.treeStage, emptyList(), obstacles = seedObstacles, cameraZoom = s.cameraZoom)
                s.droppedSeeds + DroppedSeed(
                    uid = nextUid(),
                    kind = rolledSeedKind,
                    normX = 0.54f,
                    normY = 0.25f,
                    vx = ((seedSafeX - 0.54f) * 0.48f).coerceIn(-0.18f, 0.18f),
                    vy = 0.16f,
                    depthLane = seedLane,
                    tiltZDeg = MeadowLanePlacer.randomTiltZ(),
                    isSettled = false,
                    plantSeedType = rolledSeed.plantSeedType,
                )
            } else {
                s.droppedSeeds
            }

            val addedTokens = buildList {
                if (newToken != null) add(newToken)
                if (droppedBonusLetter != null) add(droppedBonusLetter)
            }

            // Single perching & hopping sparrow: summon it on the next tick if none is currently present
            val nextEcoForSwat = if (isTenthBug && s.ecosystem.sparrow == null && !s.isTreeDead) {
                s.ecosystem.copy(sparrowCooldownSec = 0f)
            } else {
                s.ecosystem
            }

            s.copy(
                activeBugs = syncedRemainingBugs,
                activeFrogs = updatedFrogs,
                ecosystem = nextEcoForSwat,
                droppedTokens = if (addedTokens.isNotEmpty()) s.droppedTokens + addedTokens else s.droppedTokens,
                droppedSeeds = nextSeeds.takeLast(5),
                bugsSwattedTotal = totalSwatted,
                swoopingBirdSec = 0f,
                confettiBurstKey = if (isTenthBug || droppedBonusLetter != null) s.confettiBurstKey + 1 else s.confettiBurstKey,
                frogWavePlayerScore = if (wasAngryFrogTarget) s.frogWavePlayerScore + 1 else s.frogWavePlayerScore,
            )
        }

        viewModelScope.launch {
            repository.saveWorldUpdate(unlockSpecies = bug.species)
        }

        // Every 10 bugs, summon the single perching sparrow & drop a seed (50% plant seed, 40% letter, 10% tree seed)
        if (isTenthBug) {
            audioManager.playCelebrate()
            val seedLabel = rolledSeed.plantSeedType?.titleVi ?: rolledSeedKind.titleVi
            val speech = if (rolledSeedKind == SeedKind.LETTER_SEED) {
                "Chim sẻ thả hạt giống bí mật! Bé chạm vào hạt giống để nhận chữ cái ngẫu nhiên nhé!"
            } else {
                "Chim sẻ ghé thăm và tặng bé $seedLabel! Chạm vào hạt giống nhé!"
            }
            audioManager.speak(speech)
        }
    }

    fun onTapDroppedSeed(uid: Long) {
        val state = _uiState.value
        val seed = state.droppedSeeds.find { it.uid == uid } ?: return
        if (seed.kind == SeedKind.LETTER_SEED) {
            val pickedLetter = pickWeightedLetterForState(state)
            val pop = SeedLetterPop(
                uid = nextUid(),
                letterChar = pickedLetter,
                normX = seed.normX.coerceIn(0.14f, 0.86f),
                normY = (seed.normY - 0.05f).coerceIn(0.20f, 0.78f),
            )
            _uiState.update { s ->
                s.copy(
                    droppedSeeds = s.droppedSeeds.filterNot { it.uid == uid },
                    seedLetterPops = (s.seedLetterPops + pop).takeLast(6),
                    confettiBurstKey = s.confettiBurstKey + 1,
                )
            }
            onCollectLetter(
                letter = pickedLetter,
                sourceSpeech = "Hạt giống chim sẻ nở ra ${KnowledgeCatalog.letterSpokenName(pickedLetter)}!",
            )
            return
        }
        _uiState.update { s ->
            s.copy(
                droppedSeeds = s.droppedSeeds.filterNot { it.uid == uid },
                confettiBurstKey = s.confettiBurstKey + 1,
            )
        }
        if (seed.kind == SeedKind.KNOWLEDGE_TREE && state.isTreeDead) {
            onReviveDeadTreePressed()
        } else if (seed.kind == SeedKind.OTHER_PLANT || seed.plantSeedType != null) {
            val plantType = seed.plantSeedType ?: PlantSeedType.MEADOW_FLOWER
            audioManager.playSparkle()
            audioManager.speak("Bé đã nhặt ${plantType.titleVi} vào rương!")
            _uiState.update { s ->
                val cur = s.plantSeedCounts[plantType] ?: 0
                s.copy(
                    plantSeedCounts = s.plantSeedCounts + (plantType to (cur + 1).coerceAtMost(99)),
                )
            }
            viewModelScope.launch {
                repository.saveWorldUpdate(plantSeedDeltas = mapOf(plantType to 1))
            }
        } else {
            audioManager.playSparkle()
            audioManager.speak("Bé đã nhặt ${seed.kind.titleVi} vào rương!")
            viewModelScope.launch {
                repository.saveWorldUpdate(seedDelta = 1)
            }
        }
    }

    fun startDraggingSeed(uid: Long) {
        _uiState.update { s ->
            s.copy(
                droppedSeeds = s.droppedSeeds.map {
                    if (it.uid == uid) it.copy(isDragging = true, isSettled = false, vx = 0f, vy = 0f) else it
                },
            )
        }
    }

    fun moveDraggingSeed(uid: Long, deltaNormX: Float, deltaNormY: Float) {
        _uiState.update { s ->
            s.copy(
                droppedSeeds = s.droppedSeeds.map {
                    if (it.uid == uid) {
                        it.copy(
                            normX = (it.normX + deltaNormX).coerceIn(0.06f, 0.94f),
                            normY = (it.normY + deltaNormY).coerceIn(0.14f, 0.90f),
                        )
                    } else {
                        it
                    }
                },
            )
        }
    }

    fun endDraggingSeed(uid: Long) {
        val state = _uiState.value
        val seed = state.droppedSeeds.find { it.uid == uid } ?: return
        val mouthY = TreeGeometryHelper.treeMouthYNorm(state.treeStage, state.treeLevel)
        val nearTree = hypot((seed.normX - TREE_CENTER_X) * state.viewportAspectRatio, seed.normY - mouthY) < 0.22f

        if (nearTree && !state.isTreeDead && !state.isRebirthingTree) {
            audioManager.playSuckInAndGulp()
            audioManager.playSparkle()
            audioManager.speak("Cây hấp thụ hạt mầm và khỏe hơn hẳn rồi!")
            _uiState.update { s ->
                val healedEco = EcosystemEngine.healFromFeeding(s.ecosystem)
                s.copy(
                    droppedSeeds = s.droppedSeeds.filterNot { it.uid == uid },
                    ecosystem = healedEco,
                    hiddenHealth = healedEco.hiddenHealth,
                    leafCount = (s.leafCount + 2).coerceAtMost(s.treeStage.maxLeaves),
                    growthBoostSec = (s.growthBoostSec + 20f).coerceAtMost(60f),
                    treeBounceTrigger = s.treeBounceTrigger + 1,
                    confettiBurstKey = s.confettiBurstKey + 1,
                )
            }
            viewModelScope.launch { repository.saveWorldUpdate(xpDelta = 10) }
            return
        }

        if (nearTree && state.isTreeDead) {
            _uiState.update { s -> s.copy(droppedSeeds = s.droppedSeeds.filterNot { it.uid == uid }) }
            onReviveDeadTreePressed()
            return
        }

        val dropLane = MeadowLanePlacer.nearestLaneForY(
            normY = seed.normY,
            normX = seed.normX,
            stage = state.treeStage,
            cameraZoom = state.cameraZoom,
            aspectRatio = state.viewportAspectRatio,
        )
        _uiState.update { s ->
            s.copy(
                droppedSeeds = s.droppedSeeds.map {
                    if (it.uid == uid) {
                        it.copy(
                            isDragging = false,
                            isSettled = false,
                            vx = 0f,
                            vy = 0f,
                            normY = it.normY.coerceAtMost(dropLane.groundY - 0.01f),
                            depthLane = dropLane,
                        )
                    } else {
                        it
                    }
                },
            )
        }
    }

    private fun triggerOnboardingSparrowAndRain() {
        viewModelScope.launch {
            _uiState.update { it.copy(phase = WorldPhase.ONBOARDING_BIRD_SEED) }
            audioManager.playSparkle()
            audioManager.speak("Chim sẻ gieo hạt giống Cây Tri Thức rồi!")
            delay(1600)
            _uiState.update {
                it.copy(
                    phase = WorldPhase.ONBOARDING_RAIN_5S,
                    weatherProgress = 0.85f,
                    onboardingRainTimerSec = 5.0f,
                )
            }
            audioManager.speak("Mưa rơi tưới mát cho hạt nảy mầm nhé!")
            for (step in 50 downTo 1) {
                delay(100)
                _uiState.update { it.copy(onboardingRainTimerSec = step / 10f) }
            }
            repository.saveWorldUpdate(xpDelta = 0, onboardingDone = true, unlockSpecies = SpeciesId.KNOWLEDGE_TREE)
            enterActiveWorld()
        }
    }

    private fun enterActiveWorld() {
        val nextLetter = KnowledgeCatalog.vietnameseAlphabet29.random()
        val stage = _uiState.value.treeStage
        lastStageSeen = stage
        nextSequentialDropNumber = 1
        envCycleState = EnvironmentCycleEngine.createInitialState()
        _uiState.update {
            it.copy(
                phase = WorldPhase.ACTIVE_WORLD,
                weatherProgress = 0f,
                dayNightProgress = 0f,
                leafCount = stage.maxLeaves,
                hiddenHealth = EcosystemEngine.MAX_HIDDEN_HEALTH,
                ecosystem = EcosystemState(hiddenHealth = EcosystemEngine.MAX_HIDDEN_HEALTH),
                isTreeDead = false,
                isRebirthingTree = false,
                isTreeHiddenForRebirth = false,
                slingshot = SlingshotState(letterChar = nextLetter),
                confettiBurstKey = it.confettiBurstKey + 1,
            )
        }
        spawnWaveAndInitialCritters()
        audioManager.playCelebrate()
        audioManager.speak("Mầm Cây Tri Thức đã mọc rồi! Bé chạm vào bọ để lấy số ghép cho cây nhé!")
    }

    private data class BuiltWaveResult(
        val bugs: List<ActiveBug>,
        val feedRule: FeedRuleMode,
        val totalPlanned: Int,
    )

    private fun spawnWaveAndInitialCritters() {
        val cur = _uiState.value
        val lesson = TreeGeometryHelper.lessonForLevel(cur.treeLevel)
        // Inchworm/Ant/Snail are managed exclusively by EcosystemEngine (strictly 1 at a time in frame)
        val built = buildLessonWave(
            treeLevel = cur.treeLevel,
            dayNight = cur.dayNightProgress,
            weather = cur.weatherProgress,
            parentMode = cur.parentMode,
            waveIndex = lessonWaveCounter,
            maxAllowed = FrogDuelRules.MAX_ACTIVE_BUGS_ON_SCREEN,
            existingBugs = emptyList(),
            groundTokens = emptyList(),
        )
        activeWaveHasStarted = built.bugs.isNotEmpty()
        waveNumbersLostToWind = 0
        _uiState.update {
            it.copy(
                activeBugs = FrogDuelRules.capBugsOnScreen(built.bugs),
                droppedTokens = emptyList(),
                currentFeedRule = built.feedRule,
                waveTotalNumbers = built.totalPlanned.coerceAtLeast(1),
                waveClearedNumbers = 0,
                wavesTargetInLevel = lesson.wavesTargetForLevel,
            )
        }
        syncAppearedCreaturesToJournal(_uiState.value)
    }

    private fun buildLessonWave(
        treeLevel: Int,
        dayNight: Float,
        weather: Float,
        parentMode: ParentDifficultyMode,
        waveIndex: Int,
        maxAllowed: Int = FrogDuelRules.MAX_ACTIVE_BUGS_ON_SCREEN,
        existingBugs: List<ActiveBug> = emptyList(),
        groundTokens: List<DroppedToken> = emptyList(),
        flightBounds: BugFlightBounds = BugFlightEngine.flightBoundsFor(
            treeLevel = treeLevel,
            treeStage = TreeGeometryHelper.specForLevel(treeLevel).stage,
        ),
        activeWorldScale: Float = 1f,
        duelMode: Boolean = false,
    ): BuiltWaveResult {
        val groundNumbers = groundTokens.filter { it.isNumber }.map { it.numberValue }.toSet()
        val usedOnScreen = groundNumbers + existingBugs.filter { it.isWaveBug }.map { it.assignedNumber }.toSet()
        val planned = NumberWavePlanner.planLessonWave(
            treeLevel = treeLevel,
            waveIndex = waveIndex,
            parentMode = parentMode,
            usedOnScreen = usedOnScreen,
            nextSequentialStart = nextSequentialDropNumber,
            maxAllowed = maxAllowed,
        )
        nextSequentialDropNumber = planned.nextSequentialCursor
        if (planned.entries.isEmpty()) {
            return BuiltWaveResult(emptyList(), planned.feedRule, 0)
        }

        val tuning = parentMode.tuning
        val layers = BugFlightEngine.assignInitialLayers(
            totalCount = planned.entries.size,
            existingNearCount = existingBugs.count { it.isWaveBug && it.depthLayer == BugDepthLayer.NEAR },
            existingMidCount = existingBugs.count { it.isWaveBug && it.depthLayer == BugDepthLayer.MID },
            groundNumberCount = if (duelMode) 0 else groundNumbers.size,
            maxGroundNumbers = tuning.maxNumbersOnMeadowForLevel(treeLevel),
        )

        val isNightLodWave = dayNight > 0.55f && activeWorldScale <= 1.0f
        val speciesPool = when {
            duelMode -> listOf(SpeciesId.BUTTERFLY, SpeciesId.LADYBUG, SpeciesId.DRAGONFLY, SpeciesId.FIREFLY)
            isNightLodWave -> listOf(
                SpeciesId.FIREFLY,
                SpeciesId.FIREFLY,
                SpeciesId.FIREFLY,
                SpeciesId.BUTTERFLY,
                SpeciesId.LADYBUG,
            )
            dayNight > 0.55f -> listOf(SpeciesId.FIREFLY, SpeciesId.BUTTERFLY, SpeciesId.LADYBUG)
            weather > 0.45f -> listOf(SpeciesId.DRAGONFLY, SpeciesId.LADYBUG, SpeciesId.BUTTERFLY)
            TreeGeometryHelper.lessonForLevel(treeLevel).usesLodDotBugs ->
                listOf(SpeciesId.BUTTERFLY, SpeciesId.HONEY_BEE, SpeciesId.LADYBUG, SpeciesId.HONEY_BEE, SpeciesId.DRAGONFLY)
            EcosystemEngine.isHoneyBeeUnlockedForLevel(treeLevel) ->
                listOf(SpeciesId.BUTTERFLY, SpeciesId.HONEY_BEE, SpeciesId.LADYBUG, SpeciesId.DRAGONFLY)
            else -> listOf(SpeciesId.BUTTERFLY, SpeciesId.LADYBUG, SpeciesId.DRAGONFLY)
        }

        val staggerSec = if (duelMode) 0.25f else 0.55f
        val bugs = planned.entries.mapIndexed { idx, entry ->
            val sp = speciesPool[idx % speciesPool.size]
            val layer = layers.getOrElse(idx) { BugDepthLayer.FAR_HAZY }
            BugFlightEngine.createFlyingBug(
                uid = nextUid(),
                species = sp,
                assignedNumber = entry.value,
                isWaveBug = true,
                depthLayer = layer,
                spawnDelaySec = idx * staggerSec,
                displayLabel = entry.displayLabel,
                showCountingDots = entry.showCountingDots,
                flightBounds = flightBounds,
                activeWorldScale = activeWorldScale,
            )
        }
        return BuiltWaveResult(
            bugs = bugs,
            feedRule = planned.feedRule,
            totalPlanned = planned.entries.size,
        )
    }

    private fun buildWaveBugs(
        stage: TreeStage,
        treeLevel: Int,
        dayNight: Float,
        weather: Float,
        maxAllowed: Int = FrogDuelRules.MAX_ACTIVE_BUGS_ON_SCREEN,
        existingBugs: List<ActiveBug> = emptyList(),
        groundTokens: List<DroppedToken> = emptyList(),
        flightBounds: BugFlightBounds = BugFlightEngine.flightBoundsFor(treeLevel, stage),
        activeWorldScale: Float = 1f,
        duelMode: Boolean = false,
    ): List<ActiveBug> = buildLessonWave(
        treeLevel = treeLevel,
        dayNight = dayNight,
        weather = weather,
        parentMode = _uiState.value.parentMode,
        waveIndex = lessonWaveCounter,
        maxAllowed = maxAllowed,
        existingBugs = existingBugs,
        groundTokens = groundTokens,
        flightBounds = flightBounds,
        activeWorldScale = activeWorldScale,
        duelMode = duelMode,
    ).bugs

    private fun createRewardNumberToken(
        originX: Float,
        originY: Float,
        state: WorldUiState,
        existingTokens: List<DroppedToken>,
        existingSeeds: List<DroppedSeed>,
        obstacles: List<MeadowObstacle>,
    ): DroppedToken? {
        if (state.isTreeDead || state.isRebirthingTree) return null
        val tuning = state.parentMode.tuning
        val groundNumbers = existingTokens.filter { it.isNumber }.map { it.numberValue }.toSet()
        if (groundNumbers.size >= tuning.maxNumbersOnMeadowForLevel(state.treeLevel)) return null

        val planned = NumberWavePlanner.planWaveNumbers(
            stage = state.treeStage,
            desiredCount = 1,
            usedOnScreen = groundNumbers,
            nextSequentialStart = nextSequentialDropNumber,
        )
        val rawDrop = planned.firstOrNull()
        val dropNumber = if (tuning.forceNumberRangeMax != null) {
            if (rawDrop != null && rawDrop <= tuning.forceNumberRangeMax && rawDrop !in groundNumbers) {
                rawDrop
            } else {
                (1..tuning.forceNumberRangeMax).firstOrNull { it !in groundNumbers } ?: return null
            }
        } else {
            rawDrop ?: return null
        }
        if (state.treeStage == TreeStage.SEEDLING) {
            nextSequentialDropNumber = if (dropNumber >= 5) 1 else dropNumber + 1
        }

        val laneCounts = laneCountsOf(existingTokens, existingSeeds)
        val targetLane = MeadowLanePlacer.pickBalancedLane(
            laneCounts = laneCounts,
            preferredX = originX,
            stage = state.treeStage,
            obstacles = obstacles,
            cameraZoom = state.cameraZoom,
            allowedLanes = tuning.allowedNumberLanes(),
            tokenScale = tuning.numberTokenScaleMultiplier,
        )
        val existingInLane = existingTokens.filter { it.depthLane == targetLane }.map { it.normX }
        val targetSafeX = MeadowLanePlacer.resolveSafeX(
            rawX = originX,
            lane = targetLane,
            stage = state.treeStage,
            existingXInSameLane = existingInLane,
            obstacles = obstacles,
            cameraZoom = state.cameraZoom,
            tokenScale = tuning.numberTokenScaleMultiplier,
        )
        val vxDir = ((targetSafeX - originX) * 0.55f).coerceIn(-0.22f, 0.22f) + (Random.nextFloat() - 0.5f) * 0.08f
        return DroppedToken(
            uid = nextUid(),
            isNumber = true,
            numberValue = dropNumber,
            normX = originX.coerceIn(0.12f, 0.88f),
            normY = originY.safeCoerceIn(0.25f, targetLane.groundY - 0.05f),
            vx = vxDir,
            vy = -0.20f,
            colorIndex = dropNumber % 8,
            isGlowing = state.dayNightProgress > 0.55f,
            remainingLifetimeSec = TOKEN_LIFETIME_SEC,
            depthLane = targetLane,
            tiltZDeg = MeadowLanePlacer.randomTiltZ(),
            isSettled = false,
            showCountingDots = tuning.alwaysShowCountingDots && dropNumber in 1..10,
        )
    }

    private fun spawnTamedFrogInstance(
        index: Int,
        bugsEaten: Int = 0,
        fromLeft: Boolean = index % 2 == 0,
    ): ActiveFrog {
        val lanes = listOf(DepthLane.FOREGROUND, DepthLane.TREE_LEVEL, DepthLane.BACK)
        val lane = lanes[index % lanes.size]
        val evolvedToLarge = AnimalEvolutionCatalog.isFrogEvolved(bugsEaten)
        return FrogMotionEngine.spawnEnteringFrog(
            uid = nextUid(),
            isLarge = evolvedToLarge,
            fromLeft = fromLeft,
            initialLane = lane,
            initialHopCooldownSec = 3.5f + index * 1.1f,
            aspectRatio = _uiState.value.viewportAspectRatio,
        ).copy(
            isTamed = true,
            bugsEaten = bugsEaten.coerceAtLeast(0),
            evolutionFlashSec = 0f,
            nextHuntCooldownSec = (if (evolvedToLarge) 1.6f else 2.4f) + index * 0.8f,
        )
    }

    private fun spawnDirtDigBurst(normX: Float, normY: Float): List<DirtDigParticle> =
        (0 until 10).map { idx ->
            val spread = (idx / 9f - 0.5f) * 0.34f + (Random.nextFloat() - 0.5f) * 0.08f
            val upVy = -(0.22f + Random.nextFloat() * 0.24f)
            DirtDigParticle(
                uid = nextUid(),
                normX = (normX + (Random.nextFloat() - 0.5f) * 0.03f).coerceIn(0.10f, 0.90f),
                normY = (normY - 0.008f).coerceIn(0.45f, 0.96f),
                vx = spread,
                vy = upVy,
                lifeSec = 0.55f + Random.nextFloat() * 0.25f,
                maxLifeSec = 0.80f,
                sizeDp = 3.5f + Random.nextFloat() * 2.5f,
                shadeIndex = idx % 3,
            )
        }

    /**
     * Global overlay pause: opening any modal (Chest, Settings, Taming, Journal, Profile) freezes world
     * motion, physics, timers, and tree damage immediately while keeping idle breathing alive.
     * Closing the last open modal starts a 1.0s grace period before animals resume interrupted activities.
     */
    fun setOverlayPaused(paused: Boolean) {
        pauseState = WorldPauseEngine.onOverlayPausedChanged(pauseState, paused)
        val cur = _uiState.value
        gentleHintTracker = if (paused) {
            GentleHintTracker()
        } else {
            GentleHintEngine.resetKeepingLevelHalo(
                mode = cur.parentMode,
                treeLevel = cur.treeLevel,
                isActiveMeadow = cur.phase == WorldPhase.ACTIVE_WORLD && cur.activeScene == WorldScene.CENTRAL_MEADOW,
                isTreeDead = cur.isTreeDead,
                isDuelActive = FrogDuelRules.isDuelActive(cur.activeFrogs) || cur.squirrelDuel.isActive,
                isOverlayPaused = false,
                tokens = cur.droppedTokens,
                feedRule = cur.currentFeedRule,
            )
        }
        _uiState.update { s ->
            s.copy(
                isOverlayPaused = pauseState.isOverlayPaused,
                resumeGraceRemainingSec = pauseState.resumeGraceRemainingSec,
                gentleHintTokenUid = null,
                gentleHaloTokenUid = if (paused) null else gentleHintTracker.showHaloForTokenUid,
            )
        }
        syncSkyParrotVoiceEngine()
    }

    /**
     * Immediately cancels the resting meadow boulder's 2-tap armed glow state whenever
     * the child interacts with any number, meadow entity, or HUD button.
     */
    fun disarmMeadowStone() {
        val stone = _uiState.value.stoneSnail
        if (!stone.isStoneArmed && stone.stoneArmedRemainingSec <= 0f && stone.stoneArmedBounceSec <= 0f) return
        _uiState.update { s ->
            s.copy(
                stoneSnail = s.stoneSnail.copy(
                    isStoneArmed = false,
                    stoneArmedRemainingSec = 0f,
                    stoneArmedBounceSec = 0f,
                ),
            )
        }
    }

    /**
     * Resets the 2.0s idle callout/hint timer immediately whenever the toddler interacts on the meadow,
     * while preserving the continuous Lv 1..5 guiding halo around the smallest number and disarming
     * any pending 2-tap highlight on the resting garden boulder.
     */
    fun onUserMeadowInteraction() {
        val cur = _uiState.value
        val nextTracker = GentleHintEngine.resetKeepingLevelHalo(
            mode = cur.parentMode,
            treeLevel = cur.treeLevel,
            isActiveMeadow = cur.phase == WorldPhase.ACTIVE_WORLD && cur.activeScene == WorldScene.CENTRAL_MEADOW,
            isTreeDead = cur.isTreeDead,
            isDuelActive = FrogDuelRules.isDuelActive(cur.activeFrogs) || cur.squirrelDuel.isActive,
            isOverlayPaused = pauseState.isOverlayPaused,
            tokens = cur.droppedTokens,
            feedRule = cur.currentFeedRule,
        )
        gentleHintTracker = nextTracker
        val needsDisarm = cur.stoneSnail.isStoneArmed ||
            cur.stoneSnail.stoneArmedRemainingSec > 0f ||
            cur.stoneSnail.stoneArmedBounceSec > 0f
        if (cur.gentleHintTokenUid != nextTracker.showHintForTokenUid ||
            cur.gentleHaloTokenUid != nextTracker.showHaloForTokenUid ||
            needsDisarm
        ) {
            _uiState.update { s ->
                s.copy(
                    gentleHintTokenUid = nextTracker.showHintForTokenUid,
                    gentleHaloTokenUid = nextTracker.showHaloForTokenUid,
                    stoneSnail = if (needsDisarm) {
                        s.stoneSnail.copy(
                            isStoneArmed = false,
                            stoneArmedRemainingSec = 0f,
                            stoneArmedBounceSec = 0f,
                        )
                    } else {
                        s.stoneSnail
                    },
                )
            }
        }
    }

    // Main 60fps simulation loop
    fun stepSimulation(dt: Float) {
        val state = _uiState.value
        if (state.phase != WorldPhase.ACTIVE_WORLD && state.phase != WorldPhase.ONBOARDING_BUGS) return

        val nextCamNav = CameraNavEngine.step(state.cameraNav, dt)
        val camNavChanged = nextCamNav != state.cameraNav
        val justArrivedAtSatellite = state.cameraNav.isTransitioning &&
            !nextCamNav.isTransitioning &&
            nextCamNav.currentScene != WorldScene.CENTRAL_MEADOW

        if (camNavChanged) {
            var arrivalSpeech: String? = null
            _uiState.update { s ->
                val syncedBlvd = if (justArrivedAtSatellite && nextCamNav.currentScene == WorldScene.CROSSROADS_OF_KNOWLEDGE) {
                    val synced = BoulevardColorEngine.syncForDifficulty(s.boulevard, s.parentMode, s.treeLevel)
                    arrivalSpeech = BoulevardColorEngine.missionSpeechVi(synced)
                    synced
                } else {
                    s.boulevard
                }
                val syncedStream = if (justArrivedAtSatellite && nextCamNav.currentScene == WorldScene.STREAM_OF_KNOWLEDGE) {
                    val rebuilt = if (s.streamMeadow.activeDifficultyMode != s.parentMode ||
                        s.streamMeadow.activeTreeLevel != s.treeLevel ||
                        s.streamMeadow.frogs.isEmpty()
                    ) {
                        StreamMeadowEngine.buildRound(
                            parentMode = s.parentMode,
                            treeLevel = s.treeLevel,
                            roundNumber = s.streamMeadow.roundNumber.coerceAtLeast(1),
                            startUid = nextUid(),
                        )
                    } else {
                        s.streamMeadow
                    }
                    arrivalSpeech = StreamMeadowEngine.missionSpeechVi(rebuilt)
                    rebuilt
                } else {
                    s.streamMeadow
                }
                s.copy(
                    cameraNav = nextCamNav,
                    activeScene = nextCamNav.currentScene,
                    boulevard = syncedBlvd,
                    streamMeadow = syncedStream,
                )
            }
            arrivalSpeech?.let { audioManager.speak(it, interrupt = false) }
            if (justArrivedAtSatellite && nextCamNav.currentScene == WorldScene.SKY_OF_KNOWLEDGE) {
                parrotVoiceEngine.notifyExternalSoundCooldown(0.45f)
            }
            if (justArrivedAtSatellite) {
                syncAppearedCreaturesToJournal(_uiState.value)
            }
            syncSkyParrotVoiceEngine()
        }

        val nextPause = WorldPauseEngine.step(pauseState, dt)
        val pauseStateChanged = nextPause.isOverlayPaused != state.isOverlayPaused ||
            abs(nextPause.resumeGraceRemainingSec - state.resumeGraceRemainingSec) > 0.001f
        pauseState = nextPause
        val isCamFrozen = nextCamNav.isInputLocked || nextCamNav.currentScene != WorldScene.CENTRAL_MEADOW
        if (pauseState.isSimulationFrozen || isCamFrozen) {
            val shouldStepSatellite = !pauseState.isSimulationFrozen &&
                !nextCamNav.isInputLocked &&
                nextCamNav.currentScene != WorldScene.CENTRAL_MEADOW
            if (shouldStepSatellite) {
                val liveState = _uiState.value
                when (nextCamNav.currentScene) {
                    WorldScene.CROSSROADS_OF_KNOWLEDGE -> {
                        val nextBoulevard = BoulevardColorEngine.step(
                            state = liveState.boulevard,
                            dt = dt,
                            nextUid = { nextUid() },
                            parentMode = liveState.parentMode,
                            treeLevel = liveState.treeLevel,
                        )
                        _uiState.update { s ->
                            s.copy(
                                boulevard = nextBoulevard,
                                isOverlayPaused = pauseState.isOverlayPaused,
                                resumeGraceRemainingSec = pauseState.resumeGraceRemainingSec,
                            )
                        }
                    }

                    WorldScene.STREAM_OF_KNOWLEDGE -> {
                        val stepResult = StreamMeadowEngine.stepWithEvents(
                            state = liveState.streamMeadow,
                            dt = dt,
                            nextUid = { nextUid() },
                            parentMode = liveState.parentMode,
                            treeLevel = liveState.treeLevel,
                            aspectRatio = liveState.viewportAspectRatio,
                        )
                        _uiState.update { s ->
                            s.copy(
                                streamMeadow = stepResult.nextState,
                                isOverlayPaused = pauseState.isOverlayPaused,
                                resumeGraceRemainingSec = pauseState.resumeGraceRemainingSec,
                            )
                        }
                        if (stepResult.splashSoundTriggered) {
                            audioManager.playWaterSplash()
                        }
                        if (stepResult.roundAutoAdvanced || stepResult.bankSwitched) {
                            audioManager.speak(StreamMeadowEngine.missionSpeechVi(stepResult.nextState), interrupt = false)
                        }
                    }

                    WorldScene.SKY_OF_KNOWLEDGE -> {
                        val nextParrot = SkyParrotEngine.step(liveState.skyParrot, dt)
                        _uiState.update { s ->
                            s.copy(
                                skyParrot = nextParrot,
                                isOverlayPaused = pauseState.isOverlayPaused,
                                resumeGraceRemainingSec = pauseState.resumeGraceRemainingSec,
                            )
                        }
                    }

                    else -> {
                        if (pauseStateChanged) {
                            _uiState.update { s ->
                                s.copy(
                                    isOverlayPaused = pauseState.isOverlayPaused,
                                    resumeGraceRemainingSec = pauseState.resumeGraceRemainingSec,
                                )
                            }
                        }
                    }
                }
            } else if (pauseStateChanged) {
                _uiState.update { s ->
                    s.copy(
                        isOverlayPaused = pauseState.isOverlayPaused,
                        resumeGraceRemainingSec = pauseState.resumeGraceRemainingSec,
                    )
                }
            }
            return
        }

        // 00. Active Seed Planting Mode: freeze meadow creatures/items while animating flora & countdown
        if (state.seedPlanting.isActive) {
            val isRainingNow = state.weatherProgress > 0.35f
            val nextFlora = MeadowFloraEngine.stepFloraAnimations(
                items = state.plantedMeadowFlora,
                dt = dt,
                isRaining = isRainingNow,
                wasRaining = state.wasRainingForMushrooms,
            )
            val steppedSpores = state.mushroomSporeParticles.mapNotNull { sp ->
                val nextLife = sp.lifeSec - dt
                if (nextLife <= 0f) null else sp.copy(normX = sp.normX + sp.vx * dt, normY = sp.normY + sp.vy * dt, lifeSec = nextLife)
            }
            val nextVineWiggle = (state.vineWiggleSec - dt).coerceAtLeast(0f)
            val prevCountdown = state.seedPlanting.exitCountdownSec
            val nextCountdown = if (prevCountdown > 0f) (prevCountdown - dt).coerceAtLeast(0f) else 0f
            val shouldAutoExit = prevCountdown > 0f && nextCountdown <= 0f
            _uiState.update { s ->
                s.copy(
                    plantedMeadowFlora = nextFlora,
                    mushroomSporeParticles = steppedSpores,
                    vineWiggleSec = if (s.isVinePlanted) nextVineWiggle else 0f,
                    seedPlanting = if (shouldAutoExit) {
                        SeedPlantingSessionState()
                    } else {
                        s.seedPlanting.copy(exitCountdownSec = nextCountdown)
                    },
                )
            }
            if (shouldAutoExit) {
                pauseState = WorldPauseState(isOverlayPaused = false, resumeGraceRemainingSec = WorldPauseEngine.RESUME_GRACE_SEC)
                _uiState.update { it.copy(resumeGraceRemainingSec = pauseState.resumeGraceRemainingSec) }
            }
            return
        }

        simAccumulator += dt
        shakeHeat = (shakeHeat - dt * 0.085f).coerceAtLeast(0f)

        // 0. Active Eagle Protection Minigame pauses unrelated world threats & ticks the 5-round defense loop
        if (state.eagleMinigame.isActive) {
            val mgStep = EagleHunterEngine.stepMinigame(
                current = state.eagleMinigame,
                dt = dt,
                mode = state.parentMode,
            )
            if (mgStep.newRoundStartedKind != null) {
                audioManager.playWarningTing()
            }
            if (mgStep.roundSavedThisStep) {
                audioManager.playSparkle()
            } else if (mgStep.roundCaughtKindThisStep != null) {
                audioManager.playBoing(0)
            }
            val outcome = mgStep.outcome
            if (outcome != null) {
                handleEagleMinigameOutcome(state, mgStep.state, outcome)
            } else {
                mgStep.speechHint?.let { audioManager.speak(it) }
                _uiState.update { s -> s.copy(eagleMinigame = mgStep.state) }
            }
            return
        }

        // 0b. Active Integrated Stone Snail Trace Minigame (Lv 1–7):
        // Freezes unrelated world threats/timers while smoothly stepping activation cue,
        // oblique-to-top-down camera transition, grass-clearing particles, and return zoom.
        if (state.stoneSnail.isActiveOrTransitioning) {
            stepStoneSnailMinigame(state, dt)
            return
        }

        // 0c. Step dynamic Wind & Gust simulation (CENTRAL_MEADOW only)
        val windActiveForScene = state.phase == WorldPhase.ACTIVE_WORLD &&
            state.activeScene == WorldScene.CENTRAL_MEADOW
        val isMinigameLockingWind = FrogDuelRules.isDuelActive(state.activeFrogs) ||
            state.squirrelDuel.isActive ||
            state.eagleMinigame.isActive ||
            state.stoneSnail.isActiveOrTransitioning
        val isPreRainWindow = (envCycleState.weatherAutoPhase == WeatherAutoPhase.RAIN_INCREASING &&
            state.weatherProgress <= EnvironmentCycleEngine.RAIN_ACTIVE_THRESHOLD) ||
            (envCycleState.weatherAutoPhase == WeatherAutoPhase.SUNNY &&
                envCycleState.sunnyElapsedSec >= (envCycleState.nextRainMinSec - 45f).coerceAtLeast(0f)) ||
            (state.weatherProgress in 0.14f..EnvironmentCycleEngine.RAIN_ACTIVE_THRESHOLD)
        val windStep = if (windActiveForScene) {
            WindEngine.step(
                current = state.wind,
                dt = dt,
                weatherProgress = state.weatherProgress,
                treeLevel = state.treeLevel,
                isTreeDead = state.isTreeDead || state.isRebirthingTree,
                isMinigameActive = isMinigameLockingWind,
                isPreRain = isPreRainWindow,
            )
        } else {
            WindStepResult(wind = state.wind.copy(gustActive = false, spiderSwayDeg = 0f))
        }
        val nextWind = windStep.wind
        val activeWindLevel = WindEngine.effectiveLevel(nextWind)
        if (windStep.gustStartedThisStep &&
            windActiveForScene &&
            !state.isTreeDead &&
            nextWind.gustLevel >= WindLevel.STRONG
        ) {
            audioManager.playSwoosh()
        }

        val ar = state.viewportAspectRatio
        val nextTreeShakeReactions = if (
            windActiveForScene &&
            !state.isTreeDead &&
            !state.isTreeHiddenForRebirth &&
            state.treeShakeReactions.hasActiveReactions
        ) {
            TreeShakeReactionEngine.step(
                current = state.treeShakeReactions,
                dt = dt,
                owlAnchor = TreeGeometryHelper.owlAnchor(state.treeStage, state.treeLevel, ar),
                chameleonAnchor = TreeGeometryHelper.chameleonAnchor(state.treeStage, state.treeLevel, ar),
                squirrelAnchor = TreeGeometryHelper.squirrelCanopyAnchor(state.treeStage, state.treeLevel, ar),
            )
        } else if (state.isTreeDead || state.isTreeHiddenForRebirth || !windActiveForScene) {
            TreeShakeReactionState()
        } else {
            state.treeShakeReactions
        }

        // 1. Update dropped tokens across 4 hidden depth axes (cross-lane bounce + HUD/critter occlusion avoidance + 5-min expiry)
        val obstacles = buildMeadowObstacles(state)
        val laneCounts = laneCountsOf(state.droppedTokens, state.droppedSeeds).toMutableMap()
        var bouncedThisFrame = false
        var bounceToneStep = 0
        val tokenPositionsByLane = DepthLane.entries.associateWith { mutableListOf<Pair<Long, Float>>() }
        state.droppedTokens.filter { !it.isDragging }.forEach {
            tokenPositionsByLane[it.depthLane]?.add(it.uid to it.normX)
        }

        val targetMouthYForParabola = TreeGeometryHelper.treeMouthYNorm(state.treeStage, state.treeLevel)
        val updatedTokens = state.droppedTokens.mapNotNull { token ->
            val nextShakeSec = (token.gentleShakeSec - dt).coerceAtLeast(0f)
            val nextPulseSec = (token.gentlePulseSec - dt).coerceAtLeast(0f)
            val nextStoneGuideSec = (token.stoneGuideGlowSec - dt).coerceAtLeast(0f)
            if (token.isAutoFeedingToTree) {
                val duration = if (token.isAutoFeedRejecting) {
                    GentleTokenFlight.REJECT_JUMP_DURATION_SEC
                } else {
                    GentleTokenFlight.PARABOLA_DURATION_SEC
                }
                val nextProgress = (token.feedProgress + dt / duration)
                    .coerceIn(0f, 1f)
                val pose = if (token.isAutoFeedRejecting) {
                    GentleTokenFlight.evaluateRejectJump(
                        startX = token.feedStartX,
                        startY = token.feedStartY,
                        targetX = TREE_CENTER_X,
                        targetY = targetMouthYForParabola,
                        progress = nextProgress,
                    )
                } else {
                    GentleTokenFlight.evaluateParabola(
                        startX = token.feedStartX,
                        startY = token.feedStartY,
                        targetX = TREE_CENTER_X,
                        targetY = targetMouthYForParabola,
                        progress = nextProgress,
                    )
                }
                return@mapNotNull token.copy(
                    normX = pose.normX,
                    normY = pose.normY,
                    vx = 0f,
                    vy = 0f,
                    isDragging = false,
                    isSettled = false,
                    isBlownByWind = false,
                    tiltZDeg = 0f,
                    feedProgress = nextProgress,
                    gentleShakeSec = 0f,
                    gentlePulseSec = 0f,
                    stoneGuideGlowSec = 0f,
                )
            }

            val nextLifetime = token.remainingLifetimeSec - dt
            if (nextLifetime <= 0f && !token.isDragging) {
                return@mapNotNull null // Vanish after 5 minutes (300s)
            }
            if (token.isDragging) {
                return@mapNotNull token.copy(
                    remainingLifetimeSec = nextLifetime,
                    isSettled = false,
                    isBlownByWind = false,
                    gentleShakeSec = nextShakeSec,
                    gentlePulseSec = nextPulseSec,
                    stoneGuideGlowSec = 0f,
                )
            }

            val windCanAffectMeadow = windActiveForScene &&
                !isMinigameLockingWind &&
                !state.isTreeDead &&
                !state.isRebirthingTree
            // Cuồng phong (GALE) sweeps ALL tokens (both numbers & letters) off the meadow grass
            val caughtByGale = !token.isBlownByWind &&
                windCanAffectMeadow &&
                WindEngine.isPointHitByGust(nextWind, token.normX, token.normY, minLevel = WindLevel.GALE)
            if (token.isBlownByWind || caughtByGale) {
                val preBlown = if (caughtByGale) {
                    token.copy(
                        remainingLifetimeSec = nextLifetime,
                        isSettled = false,
                        isBlownByWind = true,
                        vx = nextWind.windDirection * 0.62f,
                        vy = -0.22f,
                        gentleShakeSec = nextShakeSec,
                        gentlePulseSec = nextPulseSec,
                        stoneGuideGlowSec = nextStoneGuideSec,
                    )
                } else {
                    token.copy(
                        remainingLifetimeSec = nextLifetime,
                        gentleShakeSec = nextShakeSec,
                        gentlePulseSec = nextPulseSec,
                        stoneGuideGlowSec = nextStoneGuideSec,
                    )
                }
                val swept = WindEngine.stepWindSweptToken(
                    token = preBlown,
                    wind = nextWind,
                    dt = dt,
                    simTimeSec = simAccumulator,
                )
                if (swept == null) {
                    if (token.isNumber) {
                        waveNumbersLostToWind += 1
                    }
                    tokenPositionsByLane[token.depthLane]?.removeAll { it.first == token.uid }
                    return@mapNotNull null
                }
                tokenPositionsByLane[token.depthLane]?.removeAll { it.first == token.uid }
                tokenPositionsByLane[swept.depthLane]?.add(swept.uid to swept.normX)
                return@mapNotNull swept
            }

            // Gió mạnh (STRONG): letters begin drifting gently along the grass without disappearing off-screen
            val letterNudgedByStrongWind = !token.isNumber &&
                windCanAffectMeadow &&
                activeWindLevel == WindLevel.STRONG &&
                WindEngine.isPointHitByGust(nextWind, token.normX, token.normY, minLevel = WindLevel.STRONG)
            if (letterNudgedByStrongWind) {
                val drifted = WindEngine.stepGentleDriftingToken(
                    token = token.copy(
                        remainingLifetimeSec = nextLifetime,
                        gentleShakeSec = nextShakeSec,
                        gentlePulseSec = nextPulseSec,
                        stoneGuideGlowSec = nextStoneGuideSec,
                    ),
                    wind = nextWind,
                    dt = dt,
                    simTimeSec = simAccumulator,
                )
                tokenPositionsByLane[token.depthLane]?.removeAll { it.first == token.uid }
                tokenPositionsByLane[drifted.depthLane]?.add(drifted.uid to drifted.normX)
                return@mapNotNull drifted
            }

            val existingInLane = tokenPositionsByLane[token.depthLane]
                ?.filter { it.first != token.uid }
                ?.map { it.second }
                .orEmpty()
            val stepped = GroundPhysicsEngine.stepToken(
                token = token.copy(
                    remainingLifetimeSec = nextLifetime,
                    gentleShakeSec = nextShakeSec,
                    gentlePulseSec = nextPulseSec,
                    stoneGuideGlowSec = nextStoneGuideSec,
                ),
                dt = dt,
                stage = state.treeStage,
                laneCounts = laneCounts,
                existingSettledInLane = existingInLane,
                obstacles = obstacles,
                cameraZoom = state.cameraZoom,
                aspectRatio = ar,
                isGentleMode = state.parentMode == ParentDifficultyMode.GENTLE,
            )
            if (stepped.bounced) {
                bouncedThisFrame = true
                bounceToneStep = stepped.bounceToneStep
            }
            tokenPositionsByLane[token.depthLane]?.removeAll { it.first == token.uid }
            tokenPositionsByLane[stepped.token.depthLane]?.add(stepped.token.uid to stepped.token.normX)
            stepped.token
        }

        if (bouncedThisFrame) {
            audioManager.playBoing(bounceToneStep)
        }

        val windCanAffectMeadowItems = windActiveForScene &&
            !isMinigameLockingWind &&
            !state.isTreeDead &&
            !state.isRebirthingTree

        // 2. Update dropped seeds with 4-tier wind physics:
        //    - MODERATE/STRONG: drift gently across grass without blowing off-screen
        //    - GALE (Cuồng phong): lifted and swept completely off-screen
        val updatedDroppedSeeds = state.droppedSeeds.mapNotNull { seed ->
            if (seed.isDragging) {
                seed.copy(isBlownByWind = false)
            } else {
                val seedCaughtByGale = !seed.isBlownByWind &&
                    windCanAffectMeadowItems &&
                    WindEngine.isPointHitByGust(nextWind, seed.normX, seed.normY, minLevel = WindLevel.GALE)
                if (seed.isBlownByWind || seedCaughtByGale) {
                    val preBlown = if (seedCaughtByGale) {
                        seed.copy(
                            isSettled = false,
                            isBlownByWind = true,
                            vx = nextWind.windDirection * 0.65f,
                            vy = -0.22f,
                        )
                    } else {
                        seed
                    }
                    WindEngine.stepWindSweptSeed(
                        seed = preBlown,
                        wind = nextWind,
                        dt = dt,
                        simTimeSec = simAccumulator,
                    )
                } else if (
                    windCanAffectMeadowItems &&
                    WindEngine.isPointHitByGust(nextWind, seed.normX, seed.normY, minLevel = WindLevel.MODERATE)
                ) {
                    WindEngine.stepGentleDriftingSeed(
                        seed = seed,
                        wind = nextWind,
                        dt = dt,
                        simTimeSec = simAccumulator,
                    )
                } else {
                    GroundPhysicsEngine.stepSeed(
                        seed = seed,
                        dt = dt,
                        stage = state.treeStage,
                        existingSettledInLane = tokenPositionsByLane[seed.depthLane]?.map { it.second }.orEmpty(),
                        obstacles = obstacles,
                        cameraZoom = state.cameraZoom,
                        aspectRatio = ar,
                    )
                }
            }
        }

        // 2b. Update NumberBag reward physics (swept off-screen only during GALE Cuồng phong)
        val updatedNumberBags = state.numberBags.mapNotNull { bag ->
            if (bag.isDragging) {
                bag.copy(isBlownByWind = false)
            } else {
                val bagCaughtByGale = !bag.isBlownByWind &&
                    windCanAffectMeadowItems &&
                    WindEngine.isPointHitByGust(nextWind, bag.normX, bag.normY, minLevel = WindLevel.GALE)
                if (bag.isBlownByWind || bagCaughtByGale) {
                    val preBlown = if (bagCaughtByGale) {
                        bag.copy(
                            isSettled = false,
                            isBlownByWind = true,
                            vx = nextWind.windDirection * 0.56f,
                            vy = -0.18f,
                        )
                    } else {
                        bag
                    }
                    WindEngine.stepWindSweptNumberBag(
                        bag = preBlown,
                        wind = nextWind,
                        dt = dt,
                        simTimeSec = simAccumulator,
                    )
                } else {
                    GroundPhysicsEngine.stepNumberBag(
                        bag = bag,
                        dt = dt,
                        stage = state.treeStage,
                        obstacles = obstacles,
                        cameraZoom = state.cameraZoom,
                        aspectRatio = ar,
                    )
                }
            }
        }

        // 3. Slingshot & Dandelion temporarily disabled per user request
        val slingshot = state.slingshot
        val updatedDandelion = emptyList<DandelionSeed>()

        // 5. Update falling fruits & falling leaves
        val landedFruits = mutableListOf<FallingFruit>()
        val activeFruits = mutableListOf<FallingFruit>()
        for (fruit in state.fallingFruits) {
            val hitByGale = windCanAffectMeadowItems &&
                WindEngine.isPointHitByGust(nextWind, fruit.normX, fruit.normY, extraHalfHeight = 0.08f, minLevel = WindLevel.GALE)
            val hitByStrongLetterDrift = !hitByGale &&
                fruit.isLetter &&
                windCanAffectMeadowItems &&
                WindEngine.isPointHitByGust(nextWind, fruit.normX, fruit.normY, extraHalfHeight = 0.08f, minLevel = WindLevel.STRONG)
            val pushedVx = when {
                hitByGale -> fruit.vx + nextWind.windDirection * 2.35f * dt
                hitByStrongLetterDrift -> fruit.vx + nextWind.windDirection * 0.52f * dt
                else -> fruit.vx
            }
            val ny = fruit.normY + (fruit.vy - if (hitByGale) 0.14f * nextWind.windStrength * dt else 0f) * dt
            val nvy = fruit.vy + GroundPhysicsEngine.FRUIT_GRAVITY * (if (hitByGale) 0.45f else 1f) * dt
            val rawNx = fruit.normX + pushedVx * dt
            if (hitByGale && (rawNx < WindEngine.OFF_SCREEN_LEFT_X || rawNx > WindEngine.OFF_SCREEN_RIGHT_X)) {
                if (!fruit.isLetter) {
                    waveNumbersLostToWind += 1
                }
                continue
            }
            val minX = MeadowLanePlacer.minXForLane(fruit.targetLane)
            val maxX = MeadowLanePlacer.maxXForLane(fruit.targetLane)
            val nx = if (hitByGale) rawNx else rawNx.safeCoerceIn(minX, maxX)
            if (ny >= fruit.targetLane.groundY) {
                val safeLandX = nx.safeCoerceIn(minX, maxX)
                landedFruits += fruit.copy(normX = safeLandX, normY = fruit.targetLane.groundY)
            } else {
                activeFruits += fruit.copy(normX = nx, normY = ny, vx = pushedVx, vy = nvy)
            }
        }

        val spawnedFromFruit = landedFruits.map { fruit ->
            val fruitUid = nextUid()
            val isGentleNumberFruit = !fruit.isLetter && state.parentMode == ParentDifficultyMode.GENTLE
            val fruitLane = if (isGentleNumberFruit && fruit.targetLane !in MeadowLanePlacer.GENTLE_NUMBER_LANES) {
                DepthLane.TREE_LEVEL
            } else {
                fruit.targetLane
            }
            val safeX = MeadowLanePlacer.resolveSafeX(
                rawX = fruit.normX,
                lane = fruitLane,
                stage = state.treeStage,
                existingXInSameLane = tokenPositionsByLane[fruitLane]?.map { it.second }.orEmpty(),
                obstacles = obstacles,
                cameraZoom = state.cameraZoom,
                aspectRatio = ar,
                tokenScale = if (isGentleNumberFruit) MeadowLanePlacer.GENTLE_NUMBER_SCALE else 1.0f,
            )
            tokenPositionsByLane[fruitLane]?.add(fruitUid to safeX)
            DroppedToken(
                uid = fruitUid,
                isNumber = !fruit.isLetter,
                numberValue = fruit.numberValue,
                letterChar = fruit.letterChar,
                normX = safeX,
                normY = fruitLane.groundY,
                vx = (Random.nextFloat() - 0.5f) * 0.08f,
                vy = -0.18f,
                bounceCount = 1,
                colorIndex = fruit.colorIndex,
                remainingLifetimeSec = TOKEN_LIFETIME_SEC,
                depthLane = fruitLane,
                tiltZDeg = fruit.tiltZDeg,
                isSettled = false,
            )
        }

        val updatedFallingLeaves = state.fallingLeaves.mapNotNull { leaf ->
            WindEngine.stepFallingLeafWithWind(
                leaf = leaf,
                wind = nextWind,
                dt = dt,
                simTimeSec = simAccumulator,
                groundY = GROUND_Y,
            )
        }.toMutableList()
        if (windActiveForScene && windStep.shouldSpawnGustLeaves > 0 && !state.isTreeDead && !state.isTreeHiddenForRebirth && updatedFallingLeaves.size < 30) {
            val canopyY = TreeGeometryHelper.canopyCenterYNorm(state.treeStage, state.treeLevel)
            val leafInitialSpeed = when (nextWind.gustLevel) {
                WindLevel.LIGHT -> 0.08f
                WindLevel.MODERATE -> 0.16f + Random.nextFloat() * 0.10f
                WindLevel.STRONG -> 0.32f + Random.nextFloat() * 0.20f
                WindLevel.GALE -> 0.54f + Random.nextFloat() * 0.28f
            }
            repeat(windStep.shouldSpawnGustLeaves) {
                updatedFallingLeaves += FallingLeaf(
                    uid = nextUid(),
                    normX = (TREE_CENTER_X + (Random.nextFloat() - 0.5f) * 0.24f).coerceIn(0.18f, 0.82f),
                    normY = (canopyY + (Random.nextFloat() - 0.5f) * 0.14f).coerceIn(0.10f, 0.58f),
                    vx = nextWind.windDirection * leafInitialSpeed,
                    vy = 0.07f + Random.nextFloat() * 0.07f,
                    isYellowed = state.hiddenHealth in 35f..69f,
                    isDryBrown = state.hiddenHealth <= 34f,
                    rotationDeg = Random.nextFloat() * 360f,
                )
            }
        }

        val updatedDirtParticles = state.dirtDigParticles.mapNotNull { p ->
            val rem = p.lifeSec - dt
            if (rem <= 0f) {
                null
            } else {
                val nextVy = p.vy + 1.35f * dt
                p.copy(
                    normX = (p.normX + p.vx * dt).coerceIn(0.02f, 0.98f),
                    normY = (p.normY + nextVy * dt).coerceIn(0.20f, 0.98f),
                    vy = nextVy,
                    lifeSec = rem,
                )
            }
        }.toMutableList()

        // 6. Move bugs, handle perching (Woody Mature+, skipped at Lv 9 tall canopy), -2.0f/2.5s damage from trunk caterpillars & perched beetles (0f in Insect LOD), and scatter on rebirth
        val isFrogDuelActiveNow = FrogDuelRules.isDuelActive(state.activeFrogs)
        val isSquirrelDuelActiveNow = state.squirrelDuel.isActive
        val tuning = state.parentMode.tuning
        val isGentleMode = state.parentMode == ParentDifficultyMode.GENTLE
        val pestAttackDt = if (isGentleMode) dt * 0.5f else dt
        val isDuelActiveNow = isFrogDuelActiveNow || isSquirrelDuelActiveNow
        val insectLodActive = EntityWorldScaleConfig.isInsectLodActive(state.cameraZoom, state.treeCameraView)
        val activeFrogDuelViewport = FrogDuelCameraViewport.forState(
            isDuelActive = isFrogDuelActiveNow,
            treeLevel = state.treeLevel,
            cameraZoom = state.cameraZoom,
        )
        val bugFlightBounds = BugFlightEngine.flightBoundsFor(
            treeLevel = state.treeLevel,
            treeStage = state.treeStage,
            duelViewport = activeFrogDuelViewport,
            treeCameraView = state.treeCameraView,
        )
        val isEagleDiveCinemaNow = EagleHunterEngine.isEagleDiveCinemaActive(
            eagleState = state.worldEagle,
            treeLevel = state.treeLevel,
            isMinigameActive = state.eagleMinigame.isActive,
        )
        val activeWorldScale = TreeGeometryHelper.activeWorldOverviewScale(
            treeLevel = state.treeLevel,
            treeCameraView = state.treeCameraView,
            isScenePickerOpen = state.cameraNav.isScenePickerOpen,
            isEagleDiveCinema = isEagleDiveCinemaNow,
        )
        val visibleBoundsX = TreeGeometryHelper.visibleWorldBoundsX(activeWorldScale)
        val visibleTopY = TreeGeometryHelper.visibleWorldTopY(activeWorldScale)
        var leavesDelta = 0
        var externalBugDamage = 0f
        var externalBugHits = 0
        var metamorphosedMessage = false
        var perchedCount = state.activeBugs.count { it.isPerchedOnTree }

        val movedBugs = state.activeBugs.mapNotNull { bug ->
            val newAge = bug.ageSec + dt
            if (bug.isScatteringAway) {
                val dir = if (bug.facingRight) 1f else -1f
                val nx = bug.normX + dir * 0.92f * dt
                val ny = bug.normY - 0.24f * dt
                val upperExitY = minOf(-0.16f, bugFlightBounds.minY - 0.25f, visibleTopY - 0.18f)
                if (nx < visibleBoundsX.minX - 0.18f || nx > visibleBoundsX.maxX + 0.18f || ny < upperExitY) null
                else bug.copy(normX = nx, normY = ny, ageSec = newAge)
            } else if (bug.onTreeTrunk) {
                if (state.isTreeDead || state.isRebirthingTree) {
                    val dirRight = bug.normX >= TREE_CENTER_X
                    bug.copy(
                        onTreeTrunk = false,
                        isScatteringAway = true,
                        facingRight = dirRight,
                        ageSec = newAge,
                    )
                } else {
                    // Caterpillar crawls along tree trunk bark and deals -2.0f every 2.5s (0f when cameraZoom <= 0.95f LOD)
                    val minY = TreeGeometryHelper.caterpillarMinY(state.treeStage, state.treeLevel)
                    val maxY = TreeGeometryHelper.caterpillarMaxY(state.treeStage, state.treeLevel)
                    val ny = (bug.normY - 0.018f * dt).safeCoerceIn(minY, maxY)
                    val trunkX = TreeGeometryHelper.caterpillarTrunkX(state.treeStage, bug.normX >= TREE_CENTER_X, ar)
                    val bugIsLod = insectLodActive && EntityWorldScaleConfig.isLodInsect(bug.species)
                    var nextEat = if (!isDuelActiveNow && !bugIsLod) bug.eatLeafTimerSec - pestAttackDt else bug.eatLeafTimerSec
                    var eaten = bug.leavesEatenCount
                    if (nextEat <= 0.0005f && !isDuelActiveNow && !bugIsLod) {
                        nextEat = EcosystemEngine.BEETLE_CATERPILLAR_INTERVAL_SEC
                        externalBugDamage += EcosystemEngine.BEETLE_CATERPILLAR_DAMAGE
                        externalBugHits += 1
                        leavesDelta -= 1
                        eaten += 1
                    }

                    if (state.treeStage.level >= TreeStage.WOODY_MATURE.level &&
                        newAge >= 20f &&
                        eaten >= 2
                    ) {
                        metamorphosedMessage = true
                        BugFlightEngine.launchFromPerch(
                            bug.copy(
                                species = SpeciesId.BUTTERFLY,
                                onTreeTrunk = false,
                                isWaveBug = false,
                                normX = TREE_CENTER_X,
                                normY = TreeGeometryHelper.crownYNorm(state.treeStage, state.treeLevel),
                                ageSec = 0f,
                                flightScale = 0.92f,
                            ),
                        )
                    } else {
                        bug.copy(
                            normX = trunkX,
                            normY = ny,
                            ageSec = newAge,
                            eatLeafTimerSec = nextEat,
                            leavesEatenCount = eaten,
                        )
                    }
                }
            } else if (bug.isPerchedOnTree) {
                if (state.isTreeDead || state.isRebirthingTree) {
                    BugFlightEngine.launchFromPerch(bug).copy(
                        isScatteringAway = state.isRebirthingTree,
                        facingRight = bug.normX >= TREE_CENTER_X,
                    )
                } else if (isDuelActiveNow) {
                    BugFlightEngine.launchFromPerch(bug)
                } else {
                    // Perched beetle/bug deals -2.0f every 2.5s until shaken off (0f when cameraZoom <= 0.95f LOD)
                    val stillOnCanopy = TreeGeometryHelper.isInsideCanopyForPerch(bug.normX, bug.normY, state.treeStage, state.treeLevel, ar)
                    val bugIsLod = insectLodActive && EntityWorldScaleConfig.isLodInsect(bug.species)
                    var nextEat = if (!bugIsLod) bug.eatLeafTimerSec - pestAttackDt else bug.eatLeafTimerSec
                    if (nextEat <= 0.0005f && !bugIsLod) {
                        nextEat = EcosystemEngine.BEETLE_CATERPILLAR_INTERVAL_SEC
                        externalBugDamage += EcosystemEngine.BEETLE_CATERPILLAR_DAMAGE
                        externalBugHits += 1
                        leavesDelta -= 1
                    }
                    if (stillOnCanopy) {
                        bug.copy(ageSec = newAge, eatLeafTimerSec = nextEat)
                    } else {
                        bug.copy(
                            normX = TREE_CENTER_X,
                            normY = TreeGeometryHelper.canopyCenterYNorm(state.treeStage, state.treeLevel),
                            ageSec = newAge,
                            eatLeafTimerSec = nextEat,
                        )
                    }
                }
            } else {
                if (!bug.isWaveBug && newAge >= 24f) {
                    return@mapNotNull bug.copy(
                        isScatteringAway = true,
                        facingRight = bug.normX >= TREE_CENTER_X,
                        ageSec = newAge,
                    )
                }

                val canPerchNow = state.phase == WorldPhase.ACTIVE_WORLD &&
                    !isDuelActiveNow &&
                    state.treeLevel != 9 &&
                    state.treeStage.level >= TreeStage.WOODY_MATURE.level &&
                    !state.isTreeDead &&
                    !state.isRebirthingTree &&
                    bug.isWaveBug &&
                    bug.depthLayer.isSwattable &&
                    bug.spawnDelaySec <= 0f &&
                    perchedCount < 3

                val stepResult = BugFlightEngine.stepFlyingBug(
                    bug = bug,
                    dt = dt,
                    simTimeSec = simAccumulator,
                    treeStage = state.treeStage,
                    canPerchNow = canPerchNow,
                    forbidPerch = isDuelActiveNow || state.treeLevel == 9 || state.isTreeDead || state.isRebirthingTree,
                    speedMultiplier = BugFlightEngine.effectiveSpeedMultiplier(
                        baseMultiplier = tuning.bugSpeedMultiplier,
                        parentMode = state.parentMode,
                        treeLevel = state.treeLevel,
                    ),
                    flightBounds = bugFlightBounds,
                    aspectRatio = ar,
                    treeLevel = state.treeLevel,
                )
                if (stepResult.startedPerching) {
                    perchedCount += 1
                    stepResult.bug.copy(eatLeafTimerSec = EcosystemEngine.BEETLE_CATERPILLAR_INTERVAL_SEC)
                } else {
                    stepResult.bug
                }
            }
        }

        val groundNumberCountNow = updatedTokens.count { it.isNumber } + spawnedFromFruit.count { it.isNumber }
        val maxMeadowNumbersForLevel = tuning.maxNumbersOnMeadowForLevel(state.treeLevel)
        val layeredBugs = BugFlightEngine.stepLayerTransitions(
            bugs = movedBugs,
            dt = dt,
            groundNumberCount = groundNumberCountNow,
            isDuelActive = isDuelActiveNow,
            maxGroundNumbers = maxMeadowNumbersForLevel,
            retreatFrontWhenFull = state.parentMode == ParentDifficultyMode.GENTLE && state.treeLevel == 7,
        )

        if (metamorphosedMessage) {
            audioManager.playSparkle()
            audioManager.speak("Ồ! Bạn sâu đã hóa thành bướm xinh bay lên trời rồi!")
            viewModelScope.launch { repository.saveWorldUpdate(unlockSpecies = SpeciesId.BUTTERFLY) }
        }

        // 7. Frog AI: Tamed Helper Frogs (permanent, catch non-bee bugs -> spawn Numbers) + Post-Rain Wild Frogs / Angry Duel
        val wasDuelActive = FrogDuelRules.isDuelActive(state.activeFrogs)
        var frogs = state.activeFrogs
        if (state.phase == WorldPhase.ACTIVE_WORLD && !state.isTreeDead && !state.isRebirthingTree) {
            val activeTamedCount = frogs.count { it.isTamed && !it.isLeaving }
            if (activeTamedCount < state.tamedFrogCount) {
                val toAdd = (activeTamedCount until state.tamedFrogCount).map { idx ->
                    val savedEaten = state.tamedFrogEatenCounts.getOrElse(idx) { 0 }
                    spawnTamedFrogInstance(index = idx, bugsEaten = savedEaten)
                }
                frogs = frogs + toAdd
            }
        }

        var bugsAfterFrogs = layeredBugs
        var frogScoreDelta = 0
        var warningSound = false
        var snapSound = false
        var frogsRem = state.frogsRemainingSec
        var frogWaveStillActive = state.frogWaveActive
        var nextTamedFrogBugProgress = state.tamedFrogBugProgress
        var anyTamedFrogAteBug = false
        var anyFrogEvolvedThisStep = false
        val tamedFrogSpawnedTokens = mutableListOf<DroppedToken>()
        val pendingMushroomLandings = mutableListOf<String>()

        if (state.phase == WorldPhase.ACTIVE_WORLD && (state.frogWaveActive || frogs.isNotEmpty())) {
            if (state.frogWaveActive) {
                frogsRem = (frogsRem - dt).coerceAtLeast(0f)
            }
            val waveExpired = state.frogWaveActive && frogsRem <= 0f
            val nextBugs = bugsAfterFrogs.toMutableList()
            val catchesRequiredPerNum = FrogDuelRules.frogCatchesPerNumberForLevel(state.treeLevel)
            val chasedBugUidsByOtherFrogs = mutableSetOf<Long>()
            frogs.forEach { it.chaseBugUid?.let { cid -> chasedBugUidsByOtherFrogs += cid } }

            fun executeFrogStrikeOnBug(
                frog: ActiveFrog,
                bugIdx: Int,
                stillAngry: Boolean,
                nextAngryRem: Float,
                nextTapCount: Int,
                nextTapCd: Float,
            ): ActiveFrog {
                val b = nextBugs.removeAt(bugIdx)
                if (FrogDuelRules.doesFrogScoreInDuel(frog) && stillAngry) {
                    frogScoreDelta += 1
                }
                var nextBugsEaten = frog.bugsEaten
                var nextIsLarge = frog.isLarge
                var nextEvolutionFlash = frog.evolutionFlashSec
                if (frog.isTamed && !state.isTreeDead && !state.isRebirthingTree) {
                    anyTamedFrogAteBug = true
                    nextBugsEaten = frog.bugsEaten + 1
                    if (!frog.isLarge && AnimalEvolutionCatalog.isFrogEvolved(nextBugsEaten)) {
                        nextIsLarge = true
                        nextEvolutionFlash = 2.0f
                        anyFrogEvolvedThisStep = true
                    }
                    nextTamedFrogBugProgress += 1
                    if (nextTamedFrogBugProgress >= catchesRequiredPerNum) {
                        val currentTokenPool = updatedTokens + spawnedFromFruit + tamedFrogSpawnedTokens
                        val rewardToken = createRewardNumberToken(
                            originX = b.normX,
                            originY = b.normY,
                            state = state,
                            existingTokens = currentTokenPool,
                            existingSeeds = updatedDroppedSeeds,
                            obstacles = obstacles,
                        )
                        if (rewardToken != null) {
                            nextTamedFrogBugProgress -= catchesRequiredPerNum
                            tamedFrogSpawnedTokens += rewardToken
                        } else {
                            nextTamedFrogBugProgress = catchesRequiredPerNum - 1
                        }
                    }
                }
                snapSound = true
                val cooldown = when {
                    frog.variant == FrogVariant.RED_MAD && stillAngry -> Random.nextFloat() * 0.45f + 0.60f
                    frog.variant == FrogVariant.RED_MAD -> Random.nextFloat() * 0.8f + 1.3f
                    stillAngry -> Random.nextFloat() * 1.4f + 2.4f
                    frog.isTamed && nextIsLarge -> Random.nextFloat() * 1.1f + 2.0f
                    frog.isTamed -> Random.nextFloat() * 1.8f + 3.2f
                    frog.variant == FrogVariant.YELLOW_TREE -> Random.nextFloat() * 3.5f + 4.5f
                    else -> Random.nextFloat() * 7f + 8f
                }
                val (clampedTipX, clampedTipY) = FrogMotionEngine.clampTongueTarget(
                    frogX = frog.normX,
                    frogY = frog.normY,
                    targetX = b.normX,
                    targetY = b.normY,
                    aspectRatio = ar,
                    maxReachH = FrogVariantRules.maxTongueReachH(frog.variant),
                )
                val postStrikeHopCd = when {
                    frog.variant == FrogVariant.RED_MAD -> if (stillAngry) {
                        FrogVariantRules.RED_MAD_MINIGAME_HOP_INTERVAL_SEC
                    } else {
                        FrogVariantRules.RED_MAD_HOP_INTERVAL_SEC
                    }
                    stillAngry -> FrogMotionEngine.ANGRY_HOP_INTERVAL_SEC
                    else -> frog.hopCooldownSec
                }
                return frog.copy(
                    isLarge = nextIsLarge,
                    bugsEaten = nextBugsEaten,
                    evolutionFlashSec = nextEvolutionFlash,
                    targetBugUid = null,
                    chaseBugUid = null,
                    chaseTargetX = null,
                    chaseTargetY = null,
                    chaseElapsedSec = 0f,
                    nextHuntCooldownSec = cooldown,
                    isAngry = stillAngry,
                    angryRemainingSec = nextAngryRem,
                    tapCount = nextTapCount,
                    tapResetCooldownSec = nextTapCd,
                    isPreparingAim = false,
                    preAimRemainingSec = 0f,
                    facingRight = b.normX >= frog.normX,
                    hopCooldownSec = postStrikeHopCd,
                    tongueProgress = 1f,
                    tongueTargetX = clampedTipX,
                    tongueTargetY = clampedTipY,
                    isMiss = false,
                )
            }

            fun pickCatchablePreyIndex(frog: ActiveFrog): Int {
                // Yellow Tree Frog only catches bugs while on mushrooms, treetop, or peeking out of canopy
                if (frog.variant == FrogVariant.YELLOW_TREE &&
                    frog.yellowTreePhase !in setOf(
                        YellowTreeFrogPhase.ON_MUSHROOM,
                        YellowTreeFrogPhase.ON_TREETOP,
                        YellowTreeFrogPhase.PEEKING_IN_CANOPY,
                    )
                ) {
                    return -1
                }
                val eligible = nextBugs.indices.filter { idx ->
                    val candidateBug = nextBugs[idx]
                    val withinTreePerchRange = if (frog.variant == FrogVariant.YELLOW_TREE) {
                        FrogMotionEngine.isWithinTongueReach(
                            frogX = frog.normX,
                            frogY = frog.normY,
                            targetX = candidateBug.normX,
                            targetY = candidateBug.normY,
                            aspectRatio = ar,
                            maxReachH = FrogMotionEngine.MAX_TONGUE_REACH_H,
                        )
                    } else {
                        true
                    }
                    withinTreePerchRange && FrogDuelRules.isFrogCatchableBug(
                        bug = candidateBug,
                        isTamedFrog = frog.isTamed,
                        isInsectLodZoom = insectLodActive,
                        frogNormX = frog.normX,
                        frogNormY = frog.normY,
                        treeLevel = state.treeLevel,
                        visibleBounds = if (frog.isAngry) activeFrogDuelViewport?.visibleBounds else null,
                        isFrogDuelZoomed = frog.isAngry && activeFrogDuelViewport != null,
                        requireTongueReach = false,
                        aspectRatio = ar,
                        isPerchedOnMushroom = frog.perchedMushroomId != null || frog.variant == FrogVariant.YELLOW_TREE,
                        frogVariant = frog.variant,
                    )
                }
                if (eligible.isEmpty()) return -1
                val unchased = eligible.filter { nextBugs[it].uid !in chasedBugUidsByOtherFrogs }
                val pool = if (unchased.isNotEmpty()) unchased else eligible
                return pool.minByOrNull { idx ->
                    val b = nextBugs[idx]
                    FrogMotionEngine.isotropicDistanceH(frog.normX, frog.normY, b.normX, b.normY, ar)
                } ?: -1
            }

            fun lockBugForWarningStrike(
                frog: ActiveFrog,
                bugIdx: Int,
                stillAngry: Boolean,
                nextAngryRem: Float,
                nextTapCount: Int,
                nextTapCd: Float,
                playWarningSound: Boolean,
            ): ActiveFrog {
                val b = nextBugs[bugIdx]
                val delaySec = when {
                    frog.variant == FrogVariant.RED_MAD && stillAngry -> if (isGentleMode) 1.15f else 0.65f
                    frog.variant == FrogVariant.RED_MAD -> if (isGentleMode) 1.45f else 0.80f
                    frog.isAngry -> if (frog.isLarge) state.largeFrogDelaySec else state.smallFrogDelaySec
                    frog.isTamed && insectLodActive -> FrogMotionEngine.warningDelayDurationSec(0.42f, isGentleMode)
                    frog.isLarge -> FrogMotionEngine.warningDelayDurationSec(state.largeFrogDelaySec, isGentleMode)
                    else -> FrogMotionEngine.warningDelayDurationSec(state.smallFrogDelaySec, isGentleMode)
                }
                nextBugs[bugIdx] = b.copy(
                    lockedByFrogUid = frog.uid,
                    warningRemainingSec = delaySec,
                    warningTotalSec = delaySec,
                )
                if (playWarningSound) {
                    warningSound = true
                }
                return frog.copy(
                    targetBugUid = b.uid,
                    chaseBugUid = null,
                    chaseTargetX = null,
                    chaseTargetY = null,
                    chaseElapsedSec = 0f,
                    isPreparingAim = false,
                    preAimRemainingSec = 0f,
                    facingRight = b.normX >= frog.normX,
                    isAngry = stillAngry,
                    angryRemainingSec = nextAngryRem,
                    tapCount = nextTapCount,
                    tapResetCooldownSec = nextTapCd,
                )
            }

            fun lockOrChaseSelectedBug(
                frog: ActiveFrog,
                bugIdx: Int,
                stillAngry: Boolean,
                nextAngryRem: Float,
                nextTapCount: Int,
                nextTapCd: Float,
                playCalmWarning: Boolean,
            ): ActiveFrog {
                val b = nextBugs[bugIdx]
                val inReach = FrogMotionEngine.isWithinTongueReach(
                    frogX = frog.normX,
                    frogY = frog.normY,
                    targetX = b.normX,
                    targetY = b.normY,
                    aspectRatio = ar,
                    maxReachH = FrogVariantRules.maxTongueReachH(frog.variant),
                )
                return if (inReach) {
                    lockBugForWarningStrike(
                        frog = frog,
                        bugIdx = bugIdx,
                        stillAngry = stillAngry,
                        nextAngryRem = nextAngryRem,
                        nextTapCount = nextTapCount,
                        nextTapCd = nextTapCd,
                        playWarningSound = playCalmWarning,
                    )
                } else if (frog.variant == FrogVariant.YELLOW_TREE) {
                    // Yellow Tree Frog never leaves the tree to chase grass bugs
                    frog.copy(
                        nextHuntCooldownSec = 1.6f,
                        isAngry = stillAngry,
                        angryRemainingSec = nextAngryRem,
                        tapCount = nextTapCount,
                        tapResetCooldownSec = nextTapCd,
                    )
                } else {
                    chasedBugUidsByOtherFrogs += b.uid
                    frog.copy(
                        targetBugUid = null,
                        chaseBugUid = b.uid,
                        chaseTargetX = b.normX,
                        chaseTargetY = b.normY,
                        chaseElapsedSec = 0f,
                        isPreparingAim = false,
                        preAimRemainingSec = 0f,
                        hopCooldownSec = if (frog.isHopping) frog.hopCooldownSec else 0f,
                        facingRight = b.normX >= frog.normX,
                        isAngry = stillAngry,
                        angryRemainingSec = nextAngryRem,
                        tapCount = nextTapCount,
                        tapResetCooldownSec = nextTapCd,
                    )
                }
            }

            frogs = frogs.map { rawFrog ->
                val frog = if (rawFrog.evolutionFlashSec > 0f) {
                    rawFrog.copy(evolutionFlashSec = (rawFrog.evolutionFlashSec - dt).coerceAtLeast(0f))
                } else {
                    rawFrog
                }
                val speedEatTongueBoost = if (frog.variant == FrogVariant.RED_MAD && frog.isAngry) 1.45f else 1f
                val tongueDecay = dt * FrogMotionEngine.tongueProgressDecayRate(isGentleMode) * speedEatTongueBoost
                if (frog.isLeaving || frog.isDragging) {
                    return@map frog.copy(
                        chaseBugUid = null,
                        chaseTargetX = null,
                        chaseTargetY = null,
                        chaseElapsedSec = 0f,
                        tongueProgress = (frog.tongueProgress - tongueDecay).coerceAtLeast(0f),
                    )
                }

                // Wild post-rain frogs leave smoothly when frog wave expires; tamed frogs, Yellow Tree Frogs
                // (leave ONLY on tree shake), and Purple Giant Toads (leave ONLY on predator / fallen beehive) stay!
                val expiresWithWave = !frog.isTamed &&
                    frog.variant != FrogVariant.YELLOW_TREE &&
                    frog.variant != FrogVariant.PURPLE_GIANT_TOAD
                if (expiresWithWave && waveExpired) {
                    for (idx in nextBugs.indices) {
                        if (nextBugs[idx].lockedByFrogUid == frog.uid) {
                            nextBugs[idx] = nextBugs[idx].copy(lockedByFrogUid = null)
                        }
                    }
                    return@map frog.copy(
                        isAngry = false,
                        angryRemainingSec = 0f,
                        isLeaving = true,
                        leaveTowardRight = frog.normX >= 0.50f,
                        targetBugUid = null,
                        chaseBugUid = null,
                        chaseTargetX = null,
                        chaseTargetY = null,
                        chaseElapsedSec = 0f,
                        isPreparingAim = false,
                        preAimRemainingSec = 0f,
                        tapCount = 0,
                        tapResetCooldownSec = 0f,
                        tongueProgress = (frog.tongueProgress - tongueDecay).coerceAtLeast(0f),
                        hopCooldownSec = if (frog.isHopping) frog.hopCooldownSec else FrogMotionEngine.LEAVING_HOP_INTERVAL_SEC,
                    )
                }

                val nextAngryRem = if (frog.isTamed) 0f else (frog.angryRemainingSec - dt).coerceAtLeast(0f)
                val endedAngryJustNow = !frog.isTamed && frog.isAngry && nextAngryRem <= 0f
                if (endedAngryJustNow) {
                    for (idx in nextBugs.indices) {
                        if (nextBugs[idx].lockedByFrogUid == frog.uid) {
                            nextBugs[idx] = nextBugs[idx].copy(lockedByFrogUid = null)
                        }
                    }
                    return@map frog.copy(
                        isAngry = false,
                        angryRemainingSec = 0f,
                        isLeaving = true,
                        leaveTowardRight = frog.normX >= 0.50f,
                        targetBugUid = null,
                        chaseBugUid = null,
                        chaseTargetX = null,
                        chaseTargetY = null,
                        chaseElapsedSec = 0f,
                        isPreparingAim = false,
                        preAimRemainingSec = 0f,
                        tapCount = 0,
                        tapResetCooldownSec = 0f,
                        tongueProgress = (frog.tongueProgress - tongueDecay).coerceAtLeast(0f),
                        hopCooldownSec = if (frog.isHopping) frog.hopCooldownSec else FrogMotionEngine.LEAVING_HOP_INTERVAL_SEC,
                    )
                }

                val stillAngry = !frog.isTamed && frog.isAngry && nextAngryRem > 0f
                val nextTapCd = (frog.tapResetCooldownSec - dt).coerceAtLeast(0f)
                val nextTapCount = if (stillAngry || nextTapCd > 0f) frog.tapCount else 0

                if (frog.tongueProgress > 0f) {
                    val decayed = (frog.tongueProgress - tongueDecay).coerceAtLeast(0f)
                    return@map frog.copy(
                        tongueProgress = decayed,
                        chaseBugUid = null,
                        chaseTargetX = null,
                        chaseTargetY = null,
                        chaseElapsedSec = 0f,
                        isAngry = stillAngry,
                        angryRemainingSec = nextAngryRem,
                        tapCount = nextTapCount,
                        tapResetCooldownSec = nextTapCd,
                        isPreparingAim = false,
                        preAimRemainingSec = 0f,
                    )
                }

                val lockedIdx = nextBugs.indexOfFirst { it.uid == frog.targetBugUid }
                if (lockedIdx >= 0) {
                    val b = nextBugs[lockedIdx]
                    val outOfLv9SubCanopy = frog.perchedMushroomId == null &&
                        state.treeLevel == 9 &&
                        b.normY < FrogDuelRules.LEVEL_9_BUG_MIN_Y_NORM
                    val outOfZoomedDuelFrame = frog.isAngry &&
                        activeFrogDuelViewport != null &&
                        !activeFrogDuelViewport.visibleBounds.contains(b.normX, b.normY)
                    // Safety check: frogs never eat Honey Bees, Lv 9 high-canopy bugs, or bugs outside zoomed duel viewport
                    if (b.species == SpeciesId.HONEY_BEE || outOfLv9SubCanopy || outOfZoomedDuelFrame) {
                        nextBugs[lockedIdx] = b.copy(lockedByFrogUid = null)
                        return@map frog.copy(
                            targetBugUid = null,
                            chaseBugUid = null,
                            chaseTargetX = null,
                            chaseTargetY = null,
                            chaseElapsedSec = 0f,
                            nextHuntCooldownSec = if (frog.isAngry) 0.55f else 1.5f,
                            isAngry = stillAngry,
                            angryRemainingSec = nextAngryRem,
                        )
                    }
                    // If prey flew out of tongue reach before the tongue fired, switch into multi-hop chase
                    val frogReachH = FrogVariantRules.maxTongueReachH(frog.variant)
                    if (!FrogMotionEngine.isWithinTongueReach(frog.normX, frog.normY, b.normX, b.normY, ar, frogReachH)) {
                        nextBugs[lockedIdx] = b.copy(lockedByFrogUid = null)
                        if (frog.variant == FrogVariant.YELLOW_TREE) {
                            return@map frog.copy(
                                targetBugUid = null,
                                nextHuntCooldownSec = 1.6f,
                                isAngry = stillAngry,
                                angryRemainingSec = nextAngryRem,
                                tapCount = nextTapCount,
                                tapResetCooldownSec = nextTapCd,
                            )
                        }
                        chasedBugUidsByOtherFrogs += b.uid
                        return@map frog.copy(
                            targetBugUid = null,
                            chaseBugUid = b.uid,
                            chaseTargetX = b.normX,
                            chaseTargetY = b.normY,
                            chaseElapsedSec = 0f,
                            isPreparingAim = false,
                            preAimRemainingSec = 0f,
                            facingRight = b.normX >= frog.normX,
                            hopCooldownSec = if (frog.isHopping) frog.hopCooldownSec else 0f,
                            isAngry = stillAngry,
                            angryRemainingSec = nextAngryRem,
                            tapCount = nextTapCount,
                            tapResetCooldownSec = nextTapCd,
                        )
                    }
                    val rem = b.warningRemainingSec - dt
                    if (rem <= 0f) {
                        executeFrogStrikeOnBug(
                            frog = frog,
                            bugIdx = lockedIdx,
                            stillAngry = stillAngry,
                            nextAngryRem = nextAngryRem,
                            nextTapCount = nextTapCount,
                            nextTapCd = nextTapCd,
                        )
                    } else {
                        nextBugs[lockedIdx] = b.copy(warningRemainingSec = rem)
                        frog.copy(
                            facingRight = b.normX >= frog.normX,
                            isAngry = stillAngry,
                            angryRemainingSec = nextAngryRem,
                            tapCount = nextTapCount,
                            tapResetCooldownSec = nextTapCd,
                        )
                    }
                } else if (frog.chaseBugUid != null) {
                    val chaseIdx = nextBugs.indexOfFirst { it.uid == frog.chaseBugUid }
                    val nextChaseElapsed = frog.chaseElapsedSec + dt
                    val chasedBug = if (chaseIdx >= 0) nextBugs[chaseIdx] else null
                    val stillValidChase = chasedBug != null &&
                        nextChaseElapsed <= FrogMotionEngine.MAX_CHASE_DURATION_SEC &&
                        FrogDuelRules.isFrogCatchableBug(
                            bug = chasedBug,
                            isTamedFrog = frog.isTamed,
                            isInsectLodZoom = insectLodActive,
                            frogNormX = frog.normX,
                            frogNormY = frog.normY,
                            treeLevel = state.treeLevel,
                            visibleBounds = if (frog.isAngry) activeFrogDuelViewport?.visibleBounds else null,
                            isFrogDuelZoomed = frog.isAngry && activeFrogDuelViewport != null,
                            requireTongueReach = false,
                            aspectRatio = ar,
                            isPerchedOnMushroom = frog.perchedMushroomId != null || frog.variant == FrogVariant.YELLOW_TREE,
                            frogVariant = frog.variant,
                        )
                    if (!stillValidChase || chasedBug == null) {
                        frog.copy(
                            chaseBugUid = null,
                            chaseTargetX = null,
                            chaseTargetY = null,
                            chaseElapsedSec = 0f,
                            nextHuntCooldownSec = if (stillAngry) 0.45f else 1.2f,
                            hopCooldownSec = if (frog.isHopping) {
                                frog.hopCooldownSec
                            } else if (frog.variant == FrogVariant.RED_MAD) {
                                if (stillAngry) FrogVariantRules.RED_MAD_MINIGAME_HOP_INTERVAL_SEC else FrogVariantRules.RED_MAD_HOP_INTERVAL_SEC
                            } else if (stillAngry) {
                                FrogMotionEngine.ANGRY_HOP_INTERVAL_SEC
                            } else {
                                FrogMotionEngine.CALM_HOP_INTERVAL_SEC
                            },
                            isAngry = stillAngry,
                            angryRemainingSec = nextAngryRem,
                            tapCount = nextTapCount,
                            tapResetCooldownSec = nextTapCd,
                        )
                    } else if (!frog.isHopping && FrogMotionEngine.isWithinTongueReach(
                            frogX = frog.normX,
                            frogY = frog.normY,
                            targetX = chasedBug.normX,
                            targetY = chasedBug.normY,
                            aspectRatio = ar,
                            maxReachH = FrogVariantRules.maxTongueReachH(frog.variant),
                        )
                    ) {
                        // Lock onto the chased bug with a visible red countdown ring before firing tongue
                        lockBugForWarningStrike(
                            frog = frog,
                            bugIdx = chaseIdx,
                            stillAngry = stillAngry,
                            nextAngryRem = nextAngryRem,
                            nextTapCount = nextTapCount,
                            nextTapCd = nextTapCd,
                            playWarningSound = !frog.isTamed,
                        )
                    } else {
                        frog.copy(
                            chaseTargetX = chasedBug.normX,
                            chaseTargetY = chasedBug.normY,
                            chaseElapsedSec = nextChaseElapsed,
                            facingRight = if (!frog.isHopping) chasedBug.normX >= frog.normX else frog.facingRight,
                            isAngry = stillAngry,
                            angryRemainingSec = nextAngryRem,
                            tapCount = nextTapCount,
                            tapResetCooldownSec = nextTapCd,
                        )
                    }
                } else if (frog.isPreparingAim) {
                    val nextPreAim = (frog.preAimRemainingSec - dt).coerceAtLeast(0f)
                    if (nextPreAim <= 0f) {
                        val unlockedIdx = pickCatchablePreyIndex(frog)
                        if (unlockedIdx >= 0) {
                            lockOrChaseSelectedBug(
                                frog = frog,
                                bugIdx = unlockedIdx,
                                stillAngry = stillAngry,
                                nextAngryRem = nextAngryRem,
                                nextTapCount = nextTapCount,
                                nextTapCd = nextTapCd,
                                playCalmWarning = true,
                            )
                        } else {
                            frog.copy(
                                isPreparingAim = true,
                                preAimRemainingSec = 0.25f,
                                isAngry = stillAngry,
                                angryRemainingSec = nextAngryRem,
                                tapCount = nextTapCount,
                                tapResetCooldownSec = nextTapCd,
                            )
                        }
                    } else {
                        frog.copy(
                            isPreparingAim = true,
                            preAimRemainingSec = nextPreAim,
                            isAngry = stillAngry,
                            angryRemainingSec = nextAngryRem,
                            tapCount = nextTapCount,
                            tapResetCooldownSec = nextTapCd,
                        )
                    }
                } else {
                    val nextHuntCd = (frog.nextHuntCooldownSec - dt).coerceAtLeast(0f)
                    if (nextHuntCd <= 0f) {
                        if (stillAngry) {
                            if (frog.isHopping) {
                                frog.copy(
                                    nextHuntCooldownSec = 0f,
                                    isAngry = stillAngry,
                                    angryRemainingSec = nextAngryRem,
                                    tapCount = nextTapCount,
                                    tapResetCooldownSec = nextTapCd,
                                )
                            } else {
                                val preAimSec = if (frog.variant == FrogVariant.RED_MAD) {
                                    if (isGentleMode) 0.95f else 0.38f
                                } else {
                                    FrogMotionEngine.preAimPauseDurationSec(isGentleMode)
                                }
                                frog.copy(
                                    nextHuntCooldownSec = 0f,
                                    isPreparingAim = true,
                                    preAimRemainingSec = preAimSec,
                                    isAngry = stillAngry,
                                    angryRemainingSec = nextAngryRem,
                                    tapCount = nextTapCount,
                                    tapResetCooldownSec = nextTapCd,
                                )
                            }
                        } else if (
                            frog.isHopping ||
                            ((wasDuelActive || isSquirrelDuelActiveNow) && frog.isTamed) ||
                            (frog.isTamed && (groundNumberCountNow + tamedFrogSpawnedTokens.size) >= maxMeadowNumbersForLevel)
                        ) {
                            frog.copy(
                                nextHuntCooldownSec = 0f,
                                isAngry = stillAngry,
                                angryRemainingSec = nextAngryRem,
                                tapCount = nextTapCount,
                                tapResetCooldownSec = nextTapCd,
                            )
                        } else {
                            val unlockedIdx = pickCatchablePreyIndex(frog)
                            if (unlockedIdx >= 0) {
                                lockOrChaseSelectedBug(
                                    frog = frog,
                                    bugIdx = unlockedIdx,
                                    stillAngry = stillAngry,
                                    nextAngryRem = nextAngryRem,
                                    nextTapCount = nextTapCount,
                                    nextTapCd = nextTapCd,
                                    playCalmWarning = !wasDuelActive && !frog.isTamed,
                                )
                            } else {
                                frog.copy(
                                    nextHuntCooldownSec = 1.2f,
                                    isAngry = stillAngry,
                                    angryRemainingSec = nextAngryRem,
                                    tapCount = nextTapCount,
                                    tapResetCooldownSec = nextTapCd,
                                )
                            }
                        }
                    } else {
                        frog.copy(
                            nextHuntCooldownSec = nextHuntCd,
                            isAngry = stillAngry,
                            angryRemainingSec = nextAngryRem,
                            tapCount = nextTapCount,
                            tapResetCooldownSec = nextTapCd,
                        )
                    }
                }
            }
            bugsAfterFrogs = nextBugs
            val frogOtherAnimals = MeadowAnimalSeparator.buildAnimalOccupancies(
                frogs = emptyList(),
                ecosystemCreatures = state.ecosystem.creatures,
                wildSquirrel = state.wildSquirrel,
                tamedSquirrel = state.tamedSquirrel,
                sparrow = state.ecosystem.sparrow,
                companions = state.companions,
                aspectRatio = ar,
            )
            val activeMushroomPlatforms = if (
                state.phase == WorldPhase.ACTIVE_WORLD &&
                !state.isTreeDead &&
                !state.isTreeHiddenForRebirth &&
                !state.isRebirthingTree &&
                state.treeLevel >= 6
            ) {
                TreeGeometryHelper.treeMushroomPlatforms(
                    treeLevel = state.treeLevel,
                    aspectRatio = ar,
                    cameraZoom = state.cameraZoom,
                    bounceById = state.mushroomBounceById,
                    plantedTiers = state.plantedMushroomTiers,
                    growthByTier = state.mushroomGrowthByTier,
                )
            } else {
                emptyList()
            }
            val allowMushroomClimbing = activeMushroomPlatforms.isNotEmpty() &&
                !wasDuelActive &&
                !state.eagleMinigame.isActive &&
                state.worldEagle.activeEagle == null &&
                !state.squirrelDuel.isActive
            val sparrowOccupiedMushId = state.ecosystem.sparrow
                ?.takeIf { it.phase == SparrowPhase.PERCHED || it.phase == SparrowPhase.FLYING_IN }
                ?.perchedMushroomId
            val frogLandedMushroomIds = mutableListOf<String>()
            frogs = FrogMotionEngine.stepFrogs(
                frogs = frogs,
                dt = dt,
                stage = state.treeStage,
                cameraZoom = state.cameraZoom,
                angryAllowedXRange = activeFrogDuelViewport?.frogXRange,
                otherAnimals = frogOtherAnimals,
                aspectRatio = ar,
                mushroomPlatforms = activeMushroomPlatforms,
                sparrowOccupiedMushroomId = sparrowOccupiedMushId,
                allowMushroomClimbing = allowMushroomClimbing,
                activeBugs = bugsAfterFrogs,
                onLandedOnMushroom = { mushId -> frogLandedMushroomIds += mushId },
                isGentleMode = isGentleMode,
                treeLevel = state.treeLevel,
            )
            if (frogLandedMushroomIds.isNotEmpty()) {
                pendingMushroomLandings += frogLandedMushroomIds
            }
            if (state.frogWaveActive && frogs.none {
                    !it.isTamed &&
                        it.variant != FrogVariant.YELLOW_TREE &&
                        it.variant != FrogVariant.PURPLE_GIANT_TOAD
                }
            ) {
                frogWaveStillActive = false
                frogsRem = 0f
            }
        }

        if (warningSound) audioManager.playWarningTing()
        if (snapSound) audioManager.playTongueSnap()

        var nextFrogEatenCounts = state.tamedFrogEatenCounts
        if (anyTamedFrogAteBug) {
            nextFrogEatenCounts = frogs.filter { it.isTamed && !it.isLeaving }.map { it.bugsEaten }
            viewModelScope.launch {
                repository.saveWorldUpdate(
                    setTamedFrogEatenCounts = nextFrogEatenCounts,
                    unlockSpecies = if (anyFrogEvolvedThisStep) SpeciesId.LARGE_FROG else null,
                )
            }
            if (anyFrogEvolvedThisStep) {
                audioManager.playCelebrate()
                audioManager.speak("Tuyệt vời! Ếch con ăn đủ no và đã tiến hoá thành Ếch cụ bắt bọ siêu nhanh rồi!")
            }
        }

        val stillDuelActive = FrogDuelRules.isDuelActive(frogs)
        val duelEndedThisStep = wasDuelActive && !stillDuelActive
        if (duelEndedThisStep) {
            bugsAfterFrogs = bugsAfterFrogs.filterNot { it.isFakeDecoyBee }
        } else if (stillDuelActive && tuning.frogDuelFakeDecoyBees) {
            val activeDecoys = bugsAfterFrogs.count { it.isFakeDecoyBee }
            val freeSlots = (FrogDuelRules.MAX_ACTIVE_BUGS_ON_SCREEN - bugsAfterFrogs.size).coerceAtLeast(0)
            if (activeDecoys < 1 && freeSlots > 0) {
                val decoyBee = BugFlightEngine.createFlyingBug(
                    uid = nextUid(),
                    species = SpeciesId.HONEY_BEE,
                    assignedNumber = 0,
                    isWaveBug = false,
                    depthLayer = if (Random.nextBoolean()) BugDepthLayer.NEAR else BugDepthLayer.MID,
                    spawnDelaySec = 0f,
                    isFakeDecoyBee = true,
                    flightBounds = bugFlightBounds,
                )
                bugsAfterFrogs = bugsAfterFrogs + decoyBee
            }
        }
        val nextFrogScoreTotal = state.frogWaveFrogScore + frogScoreDelta
        val duelWonThisStep = duelEndedThisStep &&
            FrogDuelRules.didPlayerWinDuel(state.frogWavePlayerScore, nextFrogScoreTotal)

        val nextTamedFrogCount = state.tamedFrogCount
        val spawnedRewardBags = if (duelWonThisStep) {
            audioManager.playCelebrate()
            audioManager.speak(
                "Hoan hô! Bé thắng ếch ${state.frogWavePlayerScore} trên $nextFrogScoreTotal và nhận được Túi Số năng lượng bằng 10 chú bọ! Kéo vào cây nhé!",
            )
            val bagSpawnX = MeadowLanePlacer.resolveSafeX(
                rawX = 0.44f,
                lane = DepthLane.FOREGROUND,
                stage = state.treeStage,
                existingXInSameLane = emptyList(),
                obstacles = obstacles,
                cameraZoom = state.cameraZoom,
                aspectRatio = ar,
            )
            listOf(
                NumberBagItem(
                    uid = nextUid(),
                    normX = bagSpawnX,
                    normY = 0.62f,
                    vx = 0f,
                    vy = 0.12f,
                    bugsEquivalent = FrogDuelRules.NUMBER_BAG_BUGS_EQUIVALENT,
                    depthLane = DepthLane.FOREGROUND,
                ),
            )
        } else {
            if (duelEndedThisStep) {
                audioManager.playBoing(0)
                audioManager.speak(
                    "Hết giờ thi đấu ${state.frogWavePlayerScore} trên $nextFrogScoreTotal rồi! Lần sau bé cố lên nhé!",
                )
            }
            emptyList()
        }
        val finalNumberBags = (updatedNumberBags + spawnedRewardBags).takeLast(3)

        // 8. Rain tracking -> Post-rain Frog Summon (wild frogs jump in alongside any tamed frogs!)
        if (state.phase == WorldPhase.ACTIVE_WORLD) {
            if (state.weatherProgress > 0.45f) {
                rainDurationSec += dt
                rainFrogPending = true
                if (!state.isTreeDead && state.leafCount < state.treeStage.maxLeaves) {
                    rainHealAccumulator += dt
                    if (rainHealAccumulator >= 6f) {
                        rainHealAccumulator = 0f
                        leavesDelta += 1
                    }
                }
            } else if (rainFrogPending && state.weatherProgress <= 0.38f && rainDurationSec >= 1.2f) {
                rainFrogPending = false
                rainDurationSec = 0f
                if (!frogWaveStillActive) {
                    frogWaveStillActive = true
                    frogsRem = Random.nextFloat() * 60f + 120f
                    val allowLargeWildFrog = FrogDuelRules.isLargeWildFrogUnlockedForLevel(state.treeLevel)
                    val allowRedMad = FrogVariantRules.isRedMadUnlockedForLevel(state.treeLevel)
                    val wildArrival = buildList {
                        add(
                            FrogMotionEngine.spawnEnteringFrog(
                                uid = nextUid(),
                                isLarge = false,
                                fromLeft = true,
                                initialLane = DepthLane.FOREGROUND,
                                initialHopCooldownSec = FrogMotionEngine.CALM_HOP_INTERVAL_SEC * 0.5f,
                                aspectRatio = ar,
                            ),
                        )
                        if (allowLargeWildFrog) {
                            add(
                                FrogMotionEngine.spawnEnteringFrog(
                                    uid = nextUid(),
                                    isLarge = true,
                                    fromLeft = false,
                                    initialLane = DepthLane.TREE_LEVEL,
                                    initialHopCooldownSec = FrogMotionEngine.CALM_HOP_INTERVAL_SEC,
                                    aspectRatio = ar,
                                ),
                            )
                        }
                        if (allowRedMad && frogs.none { it.variant == FrogVariant.RED_MAD && !it.isLeaving }) {
                            add(
                                FrogVariantRules.spawnRedMadFrog(
                                    uid = nextUid(),
                                    fromLeft = Random.nextBoolean(),
                                    aspectRatio = ar,
                                ),
                            )
                        }
                    }
                    frogs = frogs.filter {
                        it.isTamed ||
                            it.variant == FrogVariant.YELLOW_TREE ||
                            it.variant == FrogVariant.PURPLE_GIANT_TOAD
                    } + wildArrival
                    audioManager.playFrogCroak(isLarge = allowLargeWildFrog)
                    when {
                        allowRedMad -> audioManager.speak("Sau cơn mưa, ếch xanh và Ếch điên màu đỏ nhảy vào giành bọ rồi!")
                        allowLargeWildFrog -> audioManager.speak("Sau cơn mưa, ếch con và ếch cụ nhảy vào rồi!")
                        else -> audioManager.speak("Sau cơn mưa, bạn ếch con nhảy vào rồi!")
                    }
                    viewModelScope.launch {
                        repository.saveWorldUpdate(unlockSpecies = SpeciesId.SMALL_FROG)
                        if (allowLargeWildFrog) {
                            repository.saveWorldUpdate(unlockSpecies = SpeciesId.LARGE_FROG)
                        }
                    }
                }
            }
        }

        // 8b. Ambient Frog Variant Spawns (Yellow Tree Frog Lv 6+, Purple Giant Toad Lv 10+, Red Mad Frog Lv 12..16)
        if (state.phase == WorldPhase.ACTIVE_WORLD &&
            state.activeScene == WorldScene.CENTRAL_MEADOW &&
            !state.isTreeDead &&
            !state.isTreeHiddenForRebirth &&
            !state.isRebirthingTree
        ) {
            if (FrogVariantRules.isYellowTreeUnlockedForLevel(state.treeLevel) &&
                frogs.none { it.variant == FrogVariant.YELLOW_TREE }
            ) {
                yellowTreeFrogSpawnCooldownSec -= dt
                if (yellowTreeFrogSpawnCooldownSec <= 0f) {
                    yellowTreeFrogSpawnCooldownSec = 26f + Random.nextFloat() * 14f
                    val availMush = TreeGeometryHelper.treeMushroomPlatforms(
                        treeLevel = state.treeLevel,
                        aspectRatio = ar,
                        cameraZoom = state.cameraZoom,
                        bounceById = state.mushroomBounceById,
                        plantedTiers = state.plantedMushroomTiers,
                        growthByTier = state.mushroomGrowthByTier,
                    )
                    val occupiedIds = frogs.mapNotNull { it.perchedMushroomId }.toSet()
                    val yellow = FrogVariantRules.spawnYellowTreeFrog(
                        uid = nextUid(),
                        treeStage = state.treeStage,
                        treeLevel = state.treeLevel,
                        mushroomPlatforms = availMush,
                        occupiedMushroomIds = occupiedIds,
                        aspectRatio = ar,
                    )
                    frogs = frogs + yellow
                    audioManager.playFrogCroak(isLarge = false)
                }
            }

            if (FrogVariantRules.isRedMadUnlockedForLevel(state.treeLevel) &&
                !stillDuelActive &&
                !state.squirrelDuel.isActive &&
                frogs.none { it.variant == FrogVariant.RED_MAD }
            ) {
                redMadFrogSpawnCooldownSec -= dt
                if (redMadFrogSpawnCooldownSec <= 0f) {
                    redMadFrogSpawnCooldownSec = 28f + Random.nextFloat() * 16f
                    val redMad = FrogVariantRules.spawnRedMadFrog(
                        uid = nextUid(),
                        fromLeft = Random.nextBoolean(),
                        aspectRatio = ar,
                    )
                    frogs = frogs + redMad
                    frogWaveStillActive = true
                    frogsRem = maxOf(frogsRem, 95f)
                    audioManager.playFrogCroak(isLarge = false)
                    audioManager.speak("Ồ! Ếch điên màu đỏ nhảy vào giành bọ liên tục rồi! Ấn liên tục vào nó để chơi tăng tốc ăn bọ nhé!")
                }
            }

            if (FrogVariantRules.isPurpleToadUnlockedForLevel(state.treeLevel) &&
                !stillDuelActive &&
                !state.squirrelDuel.isActive &&
                frogs.none { it.variant == FrogVariant.PURPLE_GIANT_TOAD } &&
                !FrogVariantRules.hasPurpleToadRepellent(state.ecosystem, state.worldEagle, state.fallenBeehives)
            ) {
                purpleToadSpawnCooldownSec -= dt
                if (purpleToadSpawnCooldownSec <= 0f) {
                    purpleToadSpawnCooldownSec = 36f + Random.nextFloat() * 16f
                    val toad = FrogVariantRules.spawnPurpleGiantToad(
                        uid = nextUid(),
                        fromLeft = Random.nextBoolean(),
                        aspectRatio = ar,
                    )
                    frogs = frogs + toad
                    audioManager.playFrogCroak(isLarge = true)
                    audioManager.speak("Úi! Cóc đại màu tím khổng lồ nhảy vào thảm cỏ rồi! Chạm 2 cái là nó nổi giận đấy!")
                }
            }
        }

        // 9. Unified Caterpillar lives exclusively in EcosystemEngine (crawls from off-screen -> climbs trunk -> canopy -> 5s cocoon -> 20s butterfly).

        // 10. Wave Gating & Duel Replenishment (hard-capped so activeBugs.size <= 10 and front <= 7 at all times!)
        val combinedTokens = updatedTokens + spawnedFromFruit + tamedFrogSpawnedTokens
        val frogCollision = FrogMotionEngine.resolveSameLayerCollisions(
            frogs = frogs,
            tokens = combinedTokens,
            seeds = updatedDroppedSeeds,
            bags = finalNumberBags,
            nowMs = System.currentTimeMillis(),
            aspectRatio = ar,
        )
        val objectInteraction = GroundPhysicsEngine.resolveSameLayerObjectInteractions(
            tokens = frogCollision.tokens,
            seeds = frogCollision.seeds,
            bags = frogCollision.bags,
            stage = state.treeStage,
            cameraZoom = state.cameraZoom,
            obstacles = obstacles,
            aspectRatio = ar,
            isGentleMode = state.parentMode == ParentDifficultyMode.GENTLE,
        )
        if (frogCollision.hadCollision || objectInteraction.hadImpact) {
            audioManager.playBoing(0)
        }
        val tokensAfterFrogs = objectInteraction.tokens
        val seedsAfterFrogs = objectInteraction.seeds
        val bagsAfterFrogs = objectInteraction.bags

        // 10a. Step Wild/Angry Squirrel (Lv 7+ thief & 5-round smallest-number duel) and Tamed Canopy Squirrel helper
        var tokensAfterSquirrels = tokensAfterFrogs
        var bagsAfterSquirrels = bagsAfterFrogs
        var nextWildSquirrel = state.wildSquirrel
        var nextSquirrelDuel = state.squirrelDuel
        var nextTamedSquirrel = state.tamedSquirrel
        var nextTamedAnimalIds = state.tamedAnimalIds
        var squirrelXpDelta = 0
        var squirrelTreeBounceDelta = 0
        var squirrelConfettiDelta = 0
        var squirrelHealedTree = false
        val squirrelRewardPops = mutableListOf<SeedLetterPop>()

        if (state.phase == WorldPhase.ACTIVE_WORLD) {
            val squirrelOtherAnimals = MeadowAnimalSeparator.buildAnimalOccupancies(
                frogs = frogs,
                ecosystemCreatures = state.ecosystem.creatures,
                wildSquirrel = null,
                tamedSquirrel = state.tamedSquirrel,
                sparrow = state.ecosystem.sparrow,
                companions = state.companions,
                aspectRatio = ar,
            )
            val wildStep = SquirrelEngine.stepWildSquirrel(
                current = state.wildSquirrel,
                duel = state.squirrelDuel,
                tokens = tokensAfterSquirrels,
                treeLevel = state.treeLevel,
                treeStage = state.treeStage,
                cameraZoom = state.cameraZoom,
                isTreeDead = state.isTreeDead,
                isRebirthingTree = state.isRebirthingTree,
                isFrogDuelActive = stillDuelActive,
                spawnCooldownSec = wildSquirrelSpawnCooldown,
                dt = dt,
                nextUid = ::nextUid,
                duelMinMeadowNumbers = tuning.squirrelDuelNumberCount,
                angrySearchSpeedMultiplier = tuning.squirrelDuelSearchSpeedMultiplier,
                otherAnimals = squirrelOtherAnimals,
                activeWorldScale = activeWorldScale,
                aspectRatio = ar,
                isGentleMode = isGentleMode,
            )
            wildSquirrelSpawnCooldown = wildStep.spawnCooldownSec
            nextWildSquirrel = wildStep.squirrel
            nextSquirrelDuel = wildStep.duel
            tokensAfterSquirrels = wildStep.tokens

            wildStep.stoleNumberValue?.let { stolen ->
                audioManager.playBoing(0)
                if (wildStep.duel.isActive) {
                    audioManager.speak("Ôi! Sóc nhanh chân lấy mất số ${KnowledgeCatalog.numberWord(stolen)} rồi!")
                } else {
                    audioManager.speak("Úi! Sóc tự nhiên trộm mất số ${KnowledgeCatalog.numberWord(stolen)} rồi! Chạm liên tiếp vào Sóc để thách đấu nhé!")
                }
            }
            if (wildStep.probedWrongNumberValue != null) {
                audioManager.playPop()
            }
            if (wildStep.scrambledNumbers) {
                audioManager.playRustle()
            }
            if (wildStep.needsDuelNumberReplenish && nextSquirrelDuel.isActive && !nextSquirrelDuel.isFinished) {
                val countBeforeReplenish = tokensAfterSquirrels.count { it.isNumber }
                tokensAfterSquirrels = replenishSquirrelDuelNumbers(
                    existingTokens = tokensAfterSquirrels,
                    existingSeeds = seedsAfterFrogs,
                    state = state,
                    obstacles = obstacles,
                    targetMinNumbers = tuning.squirrelDuelNumberCount,
                    recentlyRemovedValue = wildStep.stoleNumberValue,
                )
                if (tokensAfterSquirrels.count { it.isNumber } > countBeforeReplenish) {
                    nextWildSquirrel = nextWildSquirrel?.copy(
                        inspectedTokenUids = emptySet(),
                        targetTokenUid = null,
                    )
                }
            }
            if (wildStep.duelFinishedThisStep) {
                val playerWonSquirrelDuel = SquirrelEngine.didPlayerWinDuel(
                    playerScore = nextSquirrelDuel.playerScore,
                    squirrelScore = nextSquirrelDuel.squirrelScore,
                )
                if (playerWonSquirrelDuel) {
                    val bagSpawnX = MeadowLanePlacer.resolveSafeX(
                        rawX = 0.44f,
                        lane = DepthLane.FOREGROUND,
                        stage = state.treeStage,
                        existingXInSameLane = emptyList(),
                        obstacles = obstacles,
                        cameraZoom = state.cameraZoom,
                        aspectRatio = ar,
                    )
                    bagsAfterSquirrels = (
                        bagsAfterSquirrels + NumberBagItem(
                            uid = nextUid(),
                            normX = bagSpawnX,
                            normY = 0.62f,
                            vx = 0f,
                            vy = 0.12f,
                            bugsEquivalent = FrogDuelRules.NUMBER_BAG_BUGS_EQUIVALENT,
                            depthLane = DepthLane.FOREGROUND,
                        )
                        ).takeLast(3)
                    val (socTokens, socPops) = spawnSquirrelRewardLetters(
                        originX = nextWildSquirrel?.normX ?: TREE_CENTER_X,
                        originY = nextWildSquirrel?.normY ?: DepthLane.TREE_LEVEL.groundY,
                        state = state,
                        existingTokens = tokensAfterSquirrels,
                        existingSeeds = seedsAfterFrogs,
                        obstacles = obstacles,
                    )
                    tokensAfterSquirrels = tokensAfterSquirrels + socTokens
                    squirrelRewardPops += socPops
                    squirrelConfettiDelta += 3
                    audioManager.playCelebrate()
                    audioManager.speak(
                        "Hoan hô! Bé thắng Sóc ${nextSquirrelDuel.playerScore} trên ${nextSquirrelDuel.totalRounds}, nhận Túi Số và rơi ra bộ chữ S, O, C! Hãy nhặt đủ chữ để ghép thuần hoá Sóc nhé!",
                    )
                    viewModelScope.launch {
                        repository.saveWorldUpdate(
                            unlockSpecies = SpeciesId.SQUIRREL,
                        )
                    }
                } else {
                    audioManager.playBoing(0)
                    audioManager.speak(
                        "Hết 5 lượt đua với Sóc (${nextSquirrelDuel.playerScore} trên ${nextSquirrelDuel.totalRounds}) rồi! Lần sau bé cố lên nhé!",
                    )
                }
                nextSquirrelDuel = SquirrelDuelState()
                nextWildSquirrel = null
            }

            if (nextTamedSquirrel != null) {
                val tamedStep = SquirrelEngine.stepTamedSquirrel(
                    current = nextTamedSquirrel,
                    tokens = tokensAfterSquirrels,
                    treeStage = state.treeStage,
                    treeLevel = state.treeLevel,
                    isTreeDead = state.isTreeDead,
                    isRebirthingTree = state.isRebirthingTree,
                    isAnyMinigameActive = stillDuelActive || nextSquirrelDuel.isActive,
                    dt = dt,
                    feedRule = state.currentFeedRule,
                    aspectRatio = ar,
                    isGentleMode = isGentleMode,
                )
                nextTamedSquirrel = tamedStep.state
                tokensAfterSquirrels = tamedStep.tokens
                if (tamedStep.pickedNumberValue != null) {
                    audioManager.playPop()
                }
                tamedStep.deliveredNumberValue?.let { deliveredNum ->
                    squirrelXpDelta = TreeGeometryHelper.feedXpReward(hasGrowthBoost = state.growthBoostSec > 0f)
                    squirrelTreeBounceDelta += 1
                    squirrelConfettiDelta += 1
                    squirrelHealedTree = true
                    leavesDelta += 1
                    audioManager.playSuckInAndGulp()
                    audioManager.playSparkle()
                    audioManager.speak("Sóc nâu nhặt số ${KnowledgeCatalog.numberWord(deliveredNum)} lên cho Cây Tri Thức rồi!")
                }
            }
        }

        val anyDuelActiveAfterStep = stillDuelActive || nextSquirrelDuel.isActive
        var nextWaveNumber = state.waveNumber
        var nextFeedRule = state.currentFeedRule
        var nextWaveTotal = state.waveTotalNumbers
        var nextWaveCleared = state.waveClearedNumbers + if (squirrelXpDelta > 0) 1 else 0
        var nextWavesCompletedInLevel = state.wavesCompletedInLevel
        var waveBonusXpThisTick = 0

        // Handle wave completion via tamed squirrel or parity-filter decoy cleanup
        if (state.phase == WorldPhase.ACTIVE_WORLD && !state.isTreeDead && !state.isRebirthingTree && !anyDuelActiveAfterStep && activeWaveHasStarted) {
            val remainingWaveBugsNow = bugsAfterFrogs.count { it.isWaveBug }
            val hasValidRemaining = NumberWavePlanner.hasAnyValidNumberForRule(tokensAfterSquirrels, nextFeedRule)
            if (remainingWaveBugsNow == 0 && !hasValidRemaining) {
                // Remove any leftover wrong-parity decoys (Lv 12+ EVEN_ONLY / ODD_ONLY)
                tokensAfterSquirrels = tokensAfterSquirrels.filterNot { it.isNumber }
                activeWaveHasStarted = false
                val lostAllToWind = waveNumbersLostToWind > 0 && nextWaveCleared == 0
                if (!lostAllToWind) {
                    waveBonusXpThisTick = TreeGeometryHelper.WAVE_CLEAR_BONUS_XP
                    nextWavesCompletedInLevel = (nextWavesCompletedInLevel + 1).coerceAtMost(state.wavesTargetInLevel)
                    squirrelConfettiDelta += 2
                    audioManager.playCelebrate()
                }
                waveNumbersLostToWind = 0
            }
        }

        if (squirrelXpDelta + waveBonusXpThisTick > 0) {
            val totalTickXp = squirrelXpDelta + waveBonusXpThisTick
            viewModelScope.launch {
                repository.saveWorldUpdate(xpDelta = totalTickXp)
            }
        }

        val groundNumberCountAfterFrogs = tokensAfterSquirrels.count { it.isNumber }
        val keepStaggeredWaveBugs = state.parentMode == ParentDifficultyMode.GENTLE && state.treeLevel == 7
        if (state.phase == WorldPhase.ACTIVE_WORLD && !state.isTreeDead && !state.isRebirthingTree && !nextSquirrelDuel.isActive) {
            if (groundNumberCountAfterFrogs >= maxMeadowNumbersForLevel && !stillDuelActive && !keepStaggeredWaveBugs) {
                // Ground number cap from DifficultyTuning: wave bugs leave cleanly so no extra numbers spawn
                bugsAfterFrogs = bugsAfterFrogs.map { b ->
                    if (b.isWaveBug && !b.isScatteringAway && b.lockedByFrogUid == null) {
                        b.copy(
                            isPerchedOnTree = false,
                            isApproachingPerch = false,
                            isScatteringAway = true,
                            facingRight = b.normX >= TREE_CENTER_X,
                        )
                    } else {
                        b
                    }
                }
                wavePendingCooldown = 0f
            } else {
                val waveBugsCount = bugsAfterFrogs.count { it.isWaveBug }
                val numbersLeft = groundNumberCountAfterFrogs > 0
                val remainingSlots = (FrogDuelRules.MAX_ACTIVE_BUGS_ON_SCREEN - bugsAfterFrogs.size).coerceAtLeast(0)
                val allowLodFrogReplenish = insectLodActive &&
                    frogs.any { it.isTamed } &&
                    waveBugsCount < 3 &&
                    groundNumberCountAfterFrogs < maxMeadowNumbersForLevel
                val postStepDuelVp = FrogDuelCameraViewport.forState(
                    isDuelActive = stillDuelActive,
                    treeLevel = state.treeLevel,
                    cameraZoom = state.cameraZoom,
                )
                val postStepBugBounds = BugFlightEngine.flightBoundsFor(
                    treeLevel = state.treeLevel,
                    treeStage = state.treeStage,
                    duelViewport = postStepDuelVp,
                    treeCameraView = state.treeCameraView,
                )
                val catchableDuelBugsCount = bugsAfterFrogs.count {
                    it.isWaveBug && it.species != SpeciesId.HONEY_BEE
                }
                val isSpeedEatDuel = FrogVariantRules.isSpeedEatMinigameActive(frogs)
                val minDuelWaveBugs = if (isSpeedEatDuel) 7 else 4
                val minDuelCatchable = if (isSpeedEatDuel) 6 else 3
                val targetDuelWaveBugs = if (isSpeedEatDuel) 8 else 5
                if (stillDuelActive && (waveBugsCount < minDuelWaveBugs || catchableDuelBugsCount < minDuelCatchable) && remainingSlots > 0) {
                    val targetCount = maxOf(targetDuelWaveBugs - waveBugsCount, minDuelCatchable - catchableDuelBugsCount).coerceAtLeast(1)
                    val duelBugs = buildWaveBugs(
                        stage = state.treeStage,
                        treeLevel = state.treeLevel,
                        dayNight = state.dayNightProgress,
                        weather = state.weatherProgress,
                        maxAllowed = minOf(targetCount, remainingSlots),
                        existingBugs = bugsAfterFrogs,
                        groundTokens = tokensAfterFrogs,
                        flightBounds = postStepBugBounds,
                        activeWorldScale = activeWorldScale,
                        duelMode = true,
                    )
                    bugsAfterFrogs = bugsAfterFrogs + duelBugs
                } else if ((waveBugsCount == 0 && !numbersLeft || allowLodFrogReplenish) && remainingSlots > 0) {
                    wavePendingCooldown += dt
                    if (wavePendingCooldown >= 1.4f) {
                        wavePendingCooldown = 0f
                        nextWaveNumber += 1
                        lessonWaveCounter += 1
                        val built = buildLessonWave(
                            treeLevel = state.treeLevel,
                            dayNight = state.dayNightProgress,
                            weather = state.weatherProgress,
                            parentMode = state.parentMode,
                            waveIndex = lessonWaveCounter,
                            maxAllowed = remainingSlots,
                            existingBugs = bugsAfterFrogs,
                            groundTokens = tokensAfterSquirrels,
                            flightBounds = postStepBugBounds,
                            activeWorldScale = activeWorldScale,
                        )
                        bugsAfterFrogs = bugsAfterFrogs + built.bugs
                        if (waveBugsCount == 0 && !numbersLeft && built.bugs.isNotEmpty()) {
                            activeWaveHasStarted = true
                            waveNumbersLostToWind = 0
                            nextFeedRule = built.feedRule
                            nextWaveTotal = built.totalPlanned.coerceAtLeast(1)
                            nextWaveCleared = 0
                            when (built.feedRule) {
                                FeedRuleMode.DESCENDING -> audioManager.speak("Cây muốn ăn số LỚN NHẤT trước nhé!")
                                FeedRuleMode.EVEN_ONLY -> audioManager.speak("Màn mới! Lần này cây chỉ ăn Số Chẵn 2, 4, 6 nhé!")
                                FeedRuleMode.ODD_ONLY -> audioManager.speak("Màn mới! Lần này cây chỉ ăn Số Lẻ 1, 3, 5 nhé!")
                                FeedRuleMode.ASCENDING -> Unit
                            }
                        }
                    }
                } else {
                    wavePendingCooldown = 0f
                }
            }
        } else {
            wavePendingCooldown = 0f
        }
        bugsAfterFrogs = FrogDuelRules.capBugsOnScreen(bugsAfterFrogs)

        // 10b. Step 5-Stage Ecological Pest, Reaction-Chain & Hidden Health Engine
        var nextEcosystem = state.ecosystem
        var ecosystemShakeDelta = 0
        var nextIsTreeDead = state.isTreeDead
        val ecosystemSeedsToAdd = mutableListOf<DroppedSeed>()
        val bearKnockedBeehives = mutableListOf<FallenBeehive>()
        val hasTrunkOrPerchedBug = bugsAfterFrogs.any {
            (it.onTreeTrunk || it.isPerchedOnTree) && !EntityWorldScaleConfig.shouldUseInsectLod(it.species, state.cameraZoom, state.treeCameraView)
        }

        if (state.phase == WorldPhase.ACTIVE_WORLD) {
            if (state.isTreeDead || state.isRebirthingTree) {
                // Keep stepping fleeing wildlife so scattered creatures visibly leave the screen
                nextEcosystem = EcosystemEngine.stepFleeingOnly(
                    current = state.ecosystem,
                    dt = dt,
                    aspectRatio = ar,
                    activeWorldScale = activeWorldScale,
                )
            } else {
                val ecoOtherAnimals = MeadowAnimalSeparator.buildAnimalOccupancies(
                    frogs = frogs,
                    ecosystemCreatures = state.ecosystem.creatures,
                    wildSquirrel = nextWildSquirrel,
                    tamedSquirrel = nextTamedSquirrel,
                    sparrow = null,
                    companions = state.companions,
                    aspectRatio = ar,
                )
                val ecoMushroomPlatforms = TreeGeometryHelper.treeMushroomPlatforms(
                    treeLevel = state.treeLevel,
                    aspectRatio = ar,
                    cameraZoom = state.cameraZoom,
                    bounceById = state.mushroomBounceById,
                    plantedTiers = state.plantedMushroomTiers,
                    growthByTier = state.mushroomGrowthByTier,
                )
                val frogOccupiedMushIds = buildSet {
                    frogs.forEach { f ->
                        f.perchedMushroomId?.let { add(it) }
                        f.targetMushroomId?.let { add(it) }
                    }
                }
                val ecoStep = EcosystemEngine.step(
                    current = state.ecosystem,
                    treeLevel = state.treeLevel,
                    treeStage = state.treeStage,
                    activeBugs = bugsAfterFrogs,
                    dt = dt,
                    isDuelActive = anyDuelActiveAfterStep,
                    cameraZoom = state.cameraZoom,
                    treeCameraView = state.treeCameraView,
                    externalAttackDamage = externalBugDamage,
                    externalAttackHits = externalBugHits,
                    hasExternalAttackers = hasTrunkOrPerchedBug,
                    hasTamedGreenWoodpecker = state.hasTamedGreenWoodpecker,
                    groundNumberCount = tokensAfterSquirrels.count { it.isNumber },
                    nextUid = ::nextUid,
                    minHealthFloor = tuning.minHiddenHealthFloor,
                    damageMultiplier = tuning.pestDamageMultiplier,
                    maxSimultaneousThreatsLv10Plus = tuning.maxSimultaneousEcoThreatsLv10Plus,
                    maxGroundNumbers = maxMeadowNumbersForLevel,
                    otherAnimals = ecoOtherAnimals,
                    activeWorldScale = activeWorldScale,
                    aspectRatio = ar,
                    mushroomPlatforms = ecoMushroomPlatforms,
                    frogOccupiedMushroomIds = frogOccupiedMushIds,
                    isGentleMode = isGentleMode,
                )
                ecoStep.sparrowLandedOnMushroomId?.let { landedId ->
                    pendingMushroomLandings += landedId
                }
                nextEcosystem = if (squirrelHealedTree) {
                    EcosystemEngine.healFromFeeding(ecoStep.state)
                } else {
                    ecoStep.state
                }
                val distractionStep = EcosystemEngine.stepGentlePlayfulNumberDistraction(
                    ecosystem = nextEcosystem,
                    tokens = tokensAfterSquirrels,
                    treeLevel = state.treeLevel,
                    treeStage = state.treeStage,
                    cameraZoom = state.cameraZoom,
                    isGentleMode = isGentleMode,
                    isDuelActive = anyDuelActiveAfterStep,
                    dt = dt,
                    aspectRatio = ar,
                    obstacles = obstacles,
                    nextUid = ::nextUid,
                )
                nextEcosystem = distractionStep.ecosystem
                tokensAfterSquirrels = distractionStep.tokens
                if (distractionStep.nudgedTokenUid != null) {
                    audioManager.playPop()
                }
                if (ecoStep.spawnedYellowLeaves.isNotEmpty()) {
                    updatedFallingLeaves.addAll(ecoStep.spawnedYellowLeaves)
                }
                if (ecoStep.antBurrowedAt.isNotEmpty()) {
                    ecoStep.antBurrowedAt.forEach { (ax, ay) ->
                        updatedDirtParticles.addAll(spawnDirtDigBurst(ax, ay))
                    }
                }
                if (ecoStep.hatchedButterfliesAt.isNotEmpty()) {
                    val hatchedButterflies = ecoStep.hatchedButterfliesAt.map { (bx, by) ->
                        BugFlightEngine.createFlyingBug(
                            uid = nextUid(),
                            species = SpeciesId.BUTTERFLY,
                            assignedNumber = Random.nextInt(1, 10),
                            isWaveBug = true,
                            depthLayer = BugDepthLayer.MID,
                            spawnDelaySec = 0f,
                            forcedSpawnStyle = BugSpawnStyle.EDGE_FLY_IN,
                        ).copy(
                            normX = bx,
                            normY = by,
                            entryProgress = 1f,
                        )
                    }
                    bugsAfterFrogs = FrogDuelRules.capBugsOnScreen(bugsAfterFrogs + hatchedButterflies)
                    audioManager.playSparkle()
                    viewModelScope.launch { repository.saveWorldUpdate(unlockSpecies = SpeciesId.BUTTERFLY) }
                }
                if (ecoStep.triggerTreeShake) {
                    ecosystemShakeDelta += 1
                    frogs = frogs.map { f ->
                        if (f.variant == FrogVariant.YELLOW_TREE) {
                            FrogVariantRules.dislodgeYellowTreeFrogOnShake(f)
                        } else {
                            f
                        }
                    }
                    val fallingHives = nextEcosystem.nests.filter { it.kind == TreeNestKind.BEEHIVE }
                    if (fallingHives.isNotEmpty()) {
                        nextEcosystem = nextEcosystem.copy(
                            nests = nextEcosystem.nests.filterNot { it.kind == TreeNestKind.BEEHIVE },
                        )
                        bearKnockedBeehives += fallingHives.map { h ->
                            val dir = if (h.normX >= TREE_CENTER_X) 1f else -1f
                            FallenBeehive(
                                uid = nextUid(),
                                normX = h.normX,
                                normY = h.normY,
                                vx = dir * (0.08f + Random.nextFloat() * 0.05f),
                                vy = 0.06f,
                                hiveLevel = h.level,
                                scaleMultiplier = EcosystemEngine.beehiveVisualScale(h),
                            )
                        }
                    }
                }
                if (ecoStep.playWoodpeckerKnock) {
                    audioManager.playWoodpeckerKnock()
                }
                if (ecoStep.playHeavyImpact) {
                    audioManager.playRustle()
                    audioManager.playBoing(0)
                }
                if (ecoStep.treeDiedThisStep) {
                    nextIsTreeDead = true
                    bugsAfterFrogs = bugsAfterFrogs.map { b ->
                        if (b.onTreeTrunk || b.isPerchedOnTree) {
                            b.copy(
                                onTreeTrunk = false,
                                isPerchedOnTree = false,
                                isScatteringAway = true,
                                facingRight = b.normX >= TREE_CENTER_X,
                            )
                        } else {
                            b
                        }
                    }
                    audioManager.playRustle()
                }
                ecoStep.spawnedRewardSeedAt?.let { (sx, sy) ->
                    val counts = laneCountsOf(tokensAfterFrogs, seedsAfterFrogs)
                    val targetLane = MeadowLanePlacer.pickBalancedLane(counts, sx, state.treeStage, obstacles = obstacles, cameraZoom = state.cameraZoom, aspectRatio = ar)
                    val safeX = MeadowLanePlacer.resolveSafeX(sx, targetLane, state.treeStage, emptyList(), obstacles = obstacles, cameraZoom = state.cameraZoom, aspectRatio = ar)
                    ecosystemSeedsToAdd += buildRolledDroppedSeed(
                        isTreeDead = nextIsTreeDead,
                        x = safeX,
                        y = sy,
                        vx = (Random.nextFloat() - 0.5f) * 0.08f,
                        vy = 0.16f,
                        lane = targetLane,
                    )
                    audioManager.playSparkle()
                }
                if (ecoStep.sparrowScaredAway) {
                    audioManager.playWarningTing()
                }
                ecoStep.speechHint?.let { hint ->
                    audioManager.speak(hint, interrupt = ecoStep.treeDiedThisStep)
                }
            }
        }

        // 10b. Independent 3-Layer Roaming Eagle (Lv 9+ rarity, Layer 3 Far Hazy -> Layer 2 Tappable -> Layer 1 10s Hunt)
        var nextWorldEagle = state.worldEagle
        var startedTwoViewDiveCinema = false
        var nextCompanions = state.companions
        var nextHasTamedGreenWoodpecker = state.hasTamedGreenWoodpecker
        var nextTamedFrogCountAfterEagle = nextTamedFrogCount
        var nextFrogEatenAfterEagle = nextFrogEatenCounts
        var frogsAfterEagle = frogs
        if (state.phase == WorldPhase.ACTIVE_WORLD && state.activeScene == WorldScene.CENTRAL_MEADOW) {
            val trunkHalfW = (0.048f + (state.treeLevel / 16f) * 0.055f).coerceIn(0.05f, 0.11f)
            val guardWpX = (TREE_CENTER_X - trunkHalfW - 0.025f).coerceIn(0.18f, 0.44f)
            val guardWpY = TreeGeometryHelper.TREE_GROUND_Y + 0.004f
            val activeEaglePos = state.worldEagle.activeEagle
            val preyCandidates = EagleHunterEngine.collectWorldPreyCandidates(
                eagleX = activeEaglePos?.normX ?: 0.5f,
                eagleY = activeEaglePos?.normY ?: 0.18f,
                wildSquirrel = nextWildSquirrel,
                tamedSquirrel = nextTamedSquirrel,
                companions = nextCompanions,
                ecosystemCreatures = nextEcosystem.creatures,
                hasTamedGreenWoodpecker = nextHasTamedGreenWoodpecker,
                tamedGreenWoodpeckerX = guardWpX,
                tamedGreenWoodpeckerY = guardWpY,
                sparrow = nextEcosystem.sparrow,
                activeFrogs = frogsAfterEagle,
                timeSinceLastCatchSec = state.worldEagle.timeSinceLastCatchSec,
            )
            val eagleStep = EagleHunterEngine.stepWorldEagle(
                current = state.worldEagle,
                treeLevel = state.treeLevel,
                isAnyMinigameActive = anyDuelActiveAfterStep,
                isTreeDead = nextIsTreeDead || state.isRebirthingTree,
                preyCandidates = preyCandidates,
                dt = dt,
                nextUid = ::nextUid,
                activeWorldScale = activeWorldScale,
                isGentleMode = isGentleMode,
            )
            nextWorldEagle = eagleStep.state
            if (eagleStep.enteredMidLayerThisStep || eagleStep.enteredNearLayerThisStep || eagleStep.startedDiveThisStep) {
                audioManager.playWarningTing()
            }
            startedTwoViewDiveCinema = eagleStep.startedDiveThisStep && TreeGeometryHelper.isTwoViewLevel(state.treeLevel)
            eagleStep.caughtPrey?.let { caught ->
                audioManager.playBoing(0)
                when (caught.source) {
                    EaglePreySource.WILD_SQUIRREL -> {
                        nextWildSquirrel = null
                    }
                    EaglePreySource.TAMED_SQUIRREL -> {
                        nextTamedSquirrel = null
                        nextTamedAnimalIds = nextTamedAnimalIds - "tame_squirrel"
                        viewModelScope.launch {
                            repository.saveWorldUpdate(removeTamedAnimalIds = setOf("tame_squirrel"))
                        }
                    }
                    EaglePreySource.TAMED_RABBIT -> {
                        nextCompanions = nextCompanions.filterNot { it.uid == caught.uid }
                        nextTamedAnimalIds = nextTamedAnimalIds - "tame_rabbit"
                        viewModelScope.launch {
                            repository.saveWorldUpdate(removeTamedAnimalIds = setOf("tame_rabbit"))
                        }
                    }
                    EaglePreySource.WILD_WOODPECKER -> {
                        nextEcosystem = nextEcosystem.copy(
                            creatures = nextEcosystem.creatures.filterNot { it.uid == caught.uid },
                        )
                    }
                    EaglePreySource.TAMED_WOODPECKER -> {
                        nextHasTamedGreenWoodpecker = false
                        nextTamedAnimalIds = nextTamedAnimalIds - "tame_woodpecker"
                        viewModelScope.launch {
                            repository.saveWorldUpdate(
                                tameGreenWoodpecker = false,
                                removeTamedAnimalIds = setOf("tame_woodpecker"),
                            )
                        }
                    }
                    EaglePreySource.WILD_SPARROW -> {
                        nextEcosystem = nextEcosystem.copy(sparrow = null)
                    }
                    EaglePreySource.WILD_FROG -> {
                        frogsAfterEagle = frogsAfterEagle.filterNot { it.uid == caught.uid }
                    }
                    EaglePreySource.TAMED_FROG -> {
                        frogsAfterEagle = frogsAfterEagle.filterNot { it.uid == caught.uid }
                        nextTamedFrogCountAfterEagle = (nextTamedFrogCountAfterEagle - 1).coerceAtLeast(0)
                        nextFrogEatenAfterEagle = frogsAfterEagle.filter { it.isTamed && !it.isLeaving }.map { it.bugsEaten }
                        val removeFrogId = if (nextTamedFrogCountAfterEagle <= 0) setOf("tame_frog") else emptySet()
                        if (removeFrogId.isNotEmpty()) {
                            nextTamedAnimalIds = nextTamedAnimalIds - "tame_frog"
                        }
                        viewModelScope.launch {
                            repository.saveWorldUpdate(
                                setTamedFrogCountExact = nextTamedFrogCountAfterEagle,
                                setTamedFrogEatenCounts = nextFrogEatenAfterEagle,
                                removeTamedAnimalIds = removeFrogId,
                            )
                        }
                    }
                }
            }
            eagleStep.speechHint?.let { audioManager.speak(it) }
        }

        // 10b2. Fallen Beehives physics + Purple Giant Toad Repellent & Predation
        val (steppedFallenBeehives, beehiveLandedThisStep) = FrogVariantRules.stepFallenBeehives(
            beehives = state.fallenBeehives + bearKnockedBeehives,
            dt = dt,
        )
        val nextFallenBeehives = steppedFallenBeehives
        if (beehiveLandedThisStep) {
            audioManager.playBoing(0)
            audioManager.playRustle()
        }

        if (state.phase == WorldPhase.ACTIVE_WORLD && state.activeScene == WorldScene.CENTRAL_MEADOW) {
            // Repellent check: Purple Giant Toad ONLY leaves when Snake, Tiger/Leopard, Eagle, or Fallen Beehive on ground appears!
            val hasRepellent = FrogVariantRules.hasPurpleToadRepellent(
                ecosystem = nextEcosystem,
                worldEagle = nextWorldEagle,
                fallenBeehives = nextFallenBeehives,
            )
            if (hasRepellent && frogsAfterEagle.any { it.variant == FrogVariant.PURPLE_GIANT_TOAD && !it.isLeaving }) {
                frogsAfterEagle = frogsAfterEagle.map { f ->
                    if (f.variant == FrogVariant.PURPLE_GIANT_TOAD && !f.isLeaving) {
                        f.copy(
                            isLeaving = true,
                            isToadRampaging = false,
                            isAngry = false,
                            leaveTowardRight = f.normX >= 0.50f,
                            facingRight = f.normX >= 0.50f,
                            targetBugUid = null,
                            chaseBugUid = null,
                            hopCooldownSec = FrogMotionEngine.LEAVING_HOP_INTERVAL_SEC,
                        )
                    } else {
                        f
                    }
                }
                audioManager.playFrogCroak(isLarge = true)
                audioManager.speak(
                    FrogVariantRules.describeRepellentVi(nextEcosystem, nextWorldEagle, nextFallenBeehives),
                )
            } else if (frogsAfterEagle.any { it.variant == FrogVariant.PURPLE_GIANT_TOAD && !it.isLeaving }) {
                val toadUids = frogsAfterEagle
                    .filter { it.variant == FrogVariant.PURPLE_GIANT_TOAD && !it.isLeaving }
                    .map { it.uid }
                for (toadUid in toadUids) {
                    val currentToad = frogsAfterEagle.find { it.uid == toadUid } ?: continue
                    val pred = FrogVariantRules.stepPurpleToadPredation(
                        toad = currentToad,
                        allFrogs = frogsAfterEagle,
                        ecosystem = nextEcosystem,
                        tokens = tokensAfterSquirrels,
                        dt = dt,
                        aspectRatio = ar,
                    )
                    frogsAfterEagle = frogsAfterEagle.map { if (it.uid == toadUid) pred.updatedToad else it }
                    if (pred.preyType != PurpleToadPreyType.NONE) {
                        audioManager.playTongueSnap()
                        if (pred.preyType != PurpleToadPreyType.CENTER_SCREEN_LASH) {
                            audioManager.playBoing(0)
                        }
                        pred.eatenFrogUid?.let { victimUid ->
                            val eatenVictim = frogsAfterEagle.find { it.uid == victimUid }
                            frogsAfterEagle = frogsAfterEagle.filterNot { it.uid == victimUid }
                            if (eatenVictim?.isTamed == true) {
                                nextTamedFrogCountAfterEagle = (nextTamedFrogCountAfterEagle - 1).coerceAtLeast(0)
                                nextFrogEatenAfterEagle = frogsAfterEagle.filter { it.isTamed && !it.isLeaving }.map { it.bugsEaten }
                                val removeFrogId = if (nextTamedFrogCountAfterEagle <= 0) setOf("tame_frog") else emptySet()
                                if (removeFrogId.isNotEmpty()) {
                                    nextTamedAnimalIds = nextTamedAnimalIds - "tame_frog"
                                }
                                viewModelScope.launch {
                                    repository.saveWorldUpdate(
                                        setTamedFrogCountExact = nextTamedFrogCountAfterEagle,
                                        setTamedFrogEatenCounts = nextFrogEatenAfterEagle,
                                        removeTamedAnimalIds = removeFrogId,
                                    )
                                }
                            }
                        }
                        if (pred.eatenSparrow) {
                            nextEcosystem = nextEcosystem.copy(sparrow = null)
                        }
                        pred.eatenWoodpeckerUid?.let { wpUid ->
                            nextEcosystem = nextEcosystem.copy(
                                creatures = nextEcosystem.creatures.filterNot { it.uid == wpUid },
                            )
                        }
                        pred.eatenNumberTokenUid?.let { numUid ->
                            tokensAfterSquirrels = tokensAfterSquirrels.filterNot { it.uid == numUid }
                            // Respawn a replacement wave bug for the eaten number so the math wave is never soft-locked!
                            pred.eatenNumberValue?.let { lostVal ->
                                val replacementBug = BugFlightEngine.createFlyingBug(
                                    uid = nextUid(),
                                    species = SpeciesId.BUTTERFLY,
                                    assignedNumber = lostVal,
                                    isWaveBug = true,
                                    depthLayer = BugDepthLayer.MID,
                                    spawnDelaySec = 0.25f,
                                    flightBounds = bugFlightBounds,
                                    activeWorldScale = activeWorldScale,
                                )
                                bugsAfterFrogs = FrogDuelRules.capBugsOnScreen(bugsAfterFrogs + replacementBug)
                            }
                        }
                        pred.speechAnnouncement?.let { audioManager.speak(it) }
                    }
                }
            }
        }

        // 10c. Smart non-blocking animal avoidance ("Đi thì lách, Dừng mới tách"):
        // Moving/jumping animals weave micro subDepthOffsetY smoothly without ever getting blocked;
        // stationary pairs slide apart smoothly or let the veteran idle animal hop to an open lane.
        if (state.phase == WorldPhase.ACTIVE_WORLD && state.activeScene == WorldScene.CENTRAL_MEADOW) {
            val separatedAnimals = MeadowAnimalSeparator.resolveSameLayerAnimalOverlap(
                frogs = frogsAfterEagle,
                ecosystemCreatures = nextEcosystem.creatures,
                wildSquirrel = nextWildSquirrel,
                tamedSquirrel = nextTamedSquirrel,
                sparrow = nextEcosystem.sparrow,
                companions = nextCompanions,
                stage = state.treeStage,
                cameraZoom = state.cameraZoom,
                dt = dt,
                aspectRatio = ar,
            )
            frogsAfterEagle = separatedAnimals.frogs
            nextEcosystem = nextEcosystem.copy(creatures = separatedAnimals.ecosystemCreatures)
            nextWildSquirrel = separatedAnimals.wildSquirrel
            nextTamedSquirrel = separatedAnimals.tamedSquirrel
            nextCompanions = separatedAnimals.companions
        }

        val finalSeedsAfterEco = seedsAfterFrogs + ecosystemSeedsToAdd
        val updatedSeedLetterPops = state.seedLetterPops.mapNotNull { pop ->
            val nextLife = pop.lifeSec + dt
            if (nextLife >= pop.maxLifeSec) {
                null
            } else {
                pop.copy(
                    normY = (pop.normY - 0.085f * dt).coerceAtLeast(0.10f),
                    lifeSec = nextLife,
                )
            }
        }

        // 11. Leaf count synced cleanly with hiddenHealth & isTreeDead
        val newLeafCount = if (nextIsTreeDead) {
            0
        } else {
            val healthRatio = nextEcosystem.treeVitality
            val targetFromHealth = (state.treeStage.maxLeaves * healthRatio).toInt().safeCoerceIn(1, state.treeStage.maxLeaves)
            maxOf(targetFromHealth, (state.leafCount + leavesDelta).safeCoerceIn(1, state.treeStage.maxLeaves))
                .safeCoerceIn(1, state.treeStage.maxLeaves)
        }

        // 12. Automatic Day/Night (4m -> Night, 4m -> Day) & Rain every 3 minutes (20s -> Rain, 60s -> Sunny)
        var dayNight = state.dayNightProgress
        var weather = state.weatherProgress
        if (state.phase == WorldPhase.ACTIVE_WORLD) {
            val envStep = EnvironmentCycleEngine.step(
                dt = dt,
                currentDayNight = state.dayNightProgress,
                currentWeather = state.weatherProgress,
                cycle = envCycleState,
            )
            envCycleState = envStep.cycleState
            dayNight = envStep.dayNightProgress
            weather = envStep.weatherProgress

            if (envStep.unlockedNightThisStep) {
                viewModelScope.launch {
                    if (EcosystemEngine.isNightOwlUnlockedForLevel(state.treeLevel)) {
                        repository.saveWorldUpdate(unlockSpecies = SpeciesId.OWL)
                    }
                    repository.saveWorldUpdate(unlockSpecies = SpeciesId.FIREFLY)
                }
            }
            if (envStep.unlockedRainThisStep) {
                viewModelScope.launch {
                    repository.saveWorldUpdate(unlockSpecies = SpeciesId.KNOWLEDGE_MUSHROOM)
                }
            }
        }

        // 12b. Active Recovery "Giai Điệu Gọi Mưa" & Nighttime "Đèn Pin Đom Đóm Ban Đêm" (CENTRAL_MEADOW Lv 5..16)
        val nextRainMelody = if (state.phase == WorldPhase.ACTIVE_WORLD) {
            RainMelodyEngine.step(
                state = state.rainMelody,
                dt = dt,
                hiddenHealth = nextEcosystem.hiddenHealth,
                weatherProgress = weather,
                isTreeDead = nextIsTreeDead,
                isRebirthingTree = state.isRebirthingTree,
                isDuelActive = anyDuelActiveAfterStep,
                parentMode = state.parentMode,
                nextUid = ::nextUid,
            )
        } else {
            state.rainMelody
        }

        val hasTamedOwl = NightFireflyEngine.TAMED_OWL_ID in nextTamedAnimalIds
        val nightFireflyStep = if (state.phase == WorldPhase.ACTIVE_WORLD) {
            NightFireflyEngine.step(
                state = state.nightFlashlight,
                dt = dt,
                dayNightProgress = dayNight,
                treeLevel = state.treeLevel,
                treeStage = state.treeStage,
                hasTamedOwl = hasTamedOwl,
                isTreeDead = nextIsTreeDead,
                isRebirthingTree = state.isRebirthingTree,
                isDuelActive = anyDuelActiveAfterStep,
                nextUid = ::nextUid,
                pickRareLetter = { pickWeightedLetterForState(state) },
                isLodMode = insectLodActive,
            )
        } else {
            NightFireflyStepResult(state.nightFlashlight, emptyList())
        }

        val fireflyLetterPops = mutableListOf<SeedLetterPop>()
        if (nightFireflyStep.revealedDrops.isNotEmpty()) {
            audioManager.playSparkle()
            val laneCounts = laneCountsOf(tokensAfterSquirrels, finalSeedsAfterEco).toMutableMap()
            nightFireflyStep.revealedDrops.forEach { drop ->
                val targetLane = MeadowLanePlacer.pickBalancedLane(
                    laneCounts = laneCounts,
                    preferredX = drop.normX,
                    stage = state.treeStage,
                    obstacles = obstacles,
                    cameraZoom = state.cameraZoom,
                    aspectRatio = ar,
                )
                laneCounts[targetLane] = (laneCounts[targetLane] ?: 0) + 1
                val safeX = MeadowLanePlacer.resolveSafeX(
                    rawX = drop.normX,
                    lane = targetLane,
                    stage = state.treeStage,
                    existingXInSameLane = tokensAfterSquirrels.filter { it.depthLane == targetLane }.map { it.normX },
                    obstacles = obstacles,
                    cameraZoom = state.cameraZoom,
                    aspectRatio = ar,
                )
                tokensAfterSquirrels = tokensAfterSquirrels + DroppedToken(
                    uid = nextUid(),
                    isNumber = false,
                    letterChar = drop.letterChar,
                    normX = safeX,
                    normY = drop.normY,
                    vx = (Random.nextFloat() - 0.5f) * 0.06f,
                    vy = 0.09f,
                    colorIndex = Random.nextInt(8),
                    isGlowing = true,
                    depthLane = targetLane,
                    tiltZDeg = MeadowLanePlacer.randomTiltZ(),
                    bonusXpReward = NightFireflyEngine.FIREFLY_LETTER_XP,
                )
                fireflyLetterPops += SeedLetterPop(
                    uid = nextUid(),
                    letterChar = drop.letterChar,
                    normX = drop.normX,
                    normY = drop.normY,
                )
            }
        }

        val nextRejectPhase = (state.treeHalfSuckPhase - dt * 2.2f).coerceAtLeast(0f)
        val nextBoost = (state.growthBoostSec - dt).coerceAtLeast(0f)
        val nextVine = (state.helperVineSec - dt).coerceAtLeast(0f)
        val nextBirdSec = 0f

        // 13. Gentle parent mode Halo (Lv 1-5 always / Lv 6-16 after 2.0s) & comic callout (after 2.0s idle)
        gentleHintTracker = GentleHintEngine.step(
            tracker = gentleHintTracker,
            mode = state.parentMode,
            isActiveMeadow = state.phase == WorldPhase.ACTIVE_WORLD && state.activeScene == WorldScene.CENTRAL_MEADOW,
            isTreeDead = nextIsTreeDead,
            isDuelActive = anyDuelActiveAfterStep,
            tokens = tokensAfterSquirrels,
            dt = dt,
            feedRule = nextFeedRule,
            treeLevel = state.treeLevel,
            isOverlayPaused = pauseState.isOverlayPaused,
        )
        val completedAutoFeedTokens = tokensAfterSquirrels.filter { it.isAutoFeedingToTree && it.feedProgress >= 1f }

        val isRainingNow = weather > 0.35f
        val nextPlantedMeadowFlora = MeadowFloraEngine.stepFloraAnimations(
            items = state.plantedMeadowFlora,
            dt = dt,
            isRaining = isRainingNow,
            wasRaining = state.wasRainingForMushrooms,
        )
        val nextVineWiggleSec = (state.vineWiggleSec - dt).coerceAtLeast(0f)
        val nextVineGrowthFromRain = if (
            state.isVinePlanted &&
            state.vineGrowthProgress < 1f &&
            isRainingNow &&
            !nextIsTreeDead &&
            !state.isTreeHiddenForRebirth &&
            !state.isRebirthingTree
        ) {
            (state.vineGrowthProgress + 0.025f * dt).coerceAtMost(1f)
        } else {
            state.vineGrowthProgress
        }
        if (state.isVinePlanted &&
            (nextVineGrowthFromRain - lastPersistedVineGrowth >= 0.05f ||
                (nextVineGrowthFromRain >= 1f && lastPersistedVineGrowth < 1f))
        ) {
            lastPersistedVineGrowth = nextVineGrowthFromRain
            viewModelScope.launch {
                repository.saveWorldUpdate(setVineGrowthProgress = nextVineGrowthFromRain)
            }
        }
        val mushroomTierStep = if (
            state.treeLevel >= 6 &&
            state.plantedMushroomTiers.isNotEmpty() &&
            !nextIsTreeDead &&
            !state.isTreeHiddenForRebirth &&
            !state.isRebirthingTree
        ) {
            MushroomGrowthRules.stepTierGrowthMap(
                plantedTiers = state.plantedMushroomTiers,
                growthByTier = state.mushroomGrowthByTier,
                wasRaining = state.wasRainingForMushrooms,
                isRainingNow = isRainingNow,
                dt = dt,
            )
        } else {
            MushroomGrowthRules.TierGrowthStepResult(
                nextGrowthByTier = if (nextIsTreeDead || state.isTreeHiddenForRebirth || state.isRebirthingTree) emptyMap() else state.mushroomGrowthByTier,
                nextWasRaining = false,
                bloomedFromRain = false,
            )
        }
        val nextPlantedMushroomTiers = if (nextIsTreeDead || state.isTreeHiddenForRebirth || state.isRebirthingTree) {
            emptySet()
        } else {
            state.plantedMushroomTiers
        }
        val nextMushroomGrowthByTier = mushroomTierStep.nextGrowthByTier
        val nextTreeMushroomGrowth = nextMushroomGrowthByTier.values.maxOrNull() ?: 0f
        val nextWasRainingForMushrooms = mushroomTierStep.nextWasRaining

        val currentMushroomGrowthSum = nextMushroomGrowthByTier.values.sum()
        if (nextPlantedMushroomTiers.isNotEmpty() &&
            (mushroomTierStep.bloomedFromRain ||
                kotlin.math.abs(currentMushroomGrowthSum - lastPersistedMushroomGrowthSum) >= 0.12f)
        ) {
            lastPersistedMushroomGrowthSum = currentMushroomGrowthSum
            viewModelScope.launch {
                repository.saveWorldUpdate(setMushroomGrowthByTier = nextMushroomGrowthByTier)
            }
        }

        if (pendingMushroomLandings.isNotEmpty() || mushroomTierStep.bloomedFromRain) {
            audioManager.playPop()
        }
        val tickMushroomPlatforms = if (
            (pendingMushroomLandings.isNotEmpty() || mushroomTierStep.bloomedFromRain) &&
            !nextIsTreeDead &&
            !state.isTreeHiddenForRebirth &&
            state.treeLevel >= 6 &&
            nextPlantedMushroomTiers.isNotEmpty()
        ) {
            TreeGeometryHelper.treeMushroomPlatforms(
                treeLevel = state.treeLevel,
                aspectRatio = ar,
                cameraZoom = state.cameraZoom,
                growthProgress = nextTreeMushroomGrowth,
                plantedTiers = nextPlantedMushroomTiers,
                growthByTier = nextMushroomGrowthByTier,
            )
        } else {
            emptyList()
        }
        val nextMushroomBounceById = buildMap {
            state.mushroomBounceById.forEach { (id, prog) ->
                val nextP = prog + dt / MushroomBounceSpring.BOUNCE_DURATION_SEC
                if (nextP < 1f) put(id, nextP)
            }
            pendingMushroomLandings.forEach { id ->
                put(id, 0.001f)
            }
            if (mushroomTierStep.bloomedFromRain) {
                tickMushroomPlatforms.forEach { p -> put(p.id, 0.001f) }
            }
        }
        val tickPlatformsById = tickMushroomPlatforms.associateBy { it.id }
        val newLandingSpores = pendingMushroomLandings.flatMap { id ->
            val p = tickPlatformsById[id] ?: return@flatMap emptyList()
            spawnMushroomSporeBurst(p.worldNormX, p.worldNormY, count = 3)
        }
        val postRainBloomSpores = if (mushroomTierStep.bloomedFromRain) {
            tickMushroomPlatforms.flatMap { p ->
                spawnMushroomSporeBurst(p.worldNormX, p.worldNormY, count = 4)
            }
        } else {
            emptyList()
        }
        val steppedSpores = state.mushroomSporeParticles.mapNotNull { sp ->
            val nextLife = sp.lifeSec - dt
            if (nextLife <= 0f) {
                null
            } else {
                sp.copy(
                    normX = sp.normX + sp.vx * dt,
                    normY = sp.normY + sp.vy * dt,
                    lifeSec = nextLife,
                )
            }
        }
        val finalSpores = if (nextIsTreeDead || state.isTreeHiddenForRebirth) {
            emptyList()
        } else {
            (steppedSpores + newLandingSpores + postRainBloomSpores).takeLast(32)
        }

        val nextMeadowRecoveryBoostSec = (state.meadowRecoveryBoostSec - dt).coerceAtLeast(0f)
        val nextMeadowDamagePatches = if (state.isTreeHiddenForRebirth || state.isRebirthingTree) {
            emptyList()
        } else {
            stepMeadowDamagePatches(
                existing = state.meadowDamagePatches,
                creatures = nextEcosystem.creatures,
                dt = dt,
                isRaining = isRainingNow,
                hasFeedRecoveryBoost = nextMeadowRecoveryBoostSec > 0f,
            )
        }
        val (nextBarkScars, nextBarkWoodChips) = if (nextIsTreeDead || state.isTreeHiddenForRebirth || state.isRebirthingTree) {
            emptyList<TreeBarkScar>() to emptyList<BarkWoodChipParticle>()
        } else {
            stepTreeBarkDamage(
                existingScars = state.treeBarkScars,
                existingChips = state.barkWoodChipParticles,
                creatures = nextEcosystem.creatures,
                treeLevel = state.treeLevel,
                cameraZoom = state.cameraZoom,
                aspectRatio = state.viewportAspectRatio,
                dt = dt,
                isRaining = isRainingNow,
                hasFeedRecoveryBoost = nextMeadowRecoveryBoostSec > 0f,
            )
        }

        val nextRestingStoneSnail = if (state.stoneSnail.isStoneArmed || state.stoneSnail.stoneArmedBounceSec > 0f) {
            val nextArmedSec = (state.stoneSnail.stoneArmedRemainingSec - dt).coerceAtLeast(0f)
            val nextBounceSec = (state.stoneSnail.stoneArmedBounceSec - dt).coerceAtLeast(0f)
            val keepArmed = state.stoneSnail.isStoneArmed &&
                nextArmedSec > 0f &&
                !startedTwoViewDiveCinema &&
                !frogWaveStillActive &&
                !nextSquirrelDuel.isActive &&
                canStartStoneMinigameByGuard(state)
            state.stoneSnail.copy(
                isStoneArmed = keepArmed,
                stoneArmedRemainingSec = if (keepArmed) nextArmedSec else 0f,
                stoneArmedBounceSec = if (keepArmed) nextBounceSec else 0f,
            )
        } else {
            state.stoneSnail
        }

        _uiState.update { s ->
            s.copy(
                waveNumber = nextWaveNumber,
                currentFeedRule = nextFeedRule,
                waveTotalNumbers = nextWaveTotal,
                waveClearedNumbers = nextWaveCleared,
                wavesCompletedInLevel = nextWavesCompletedInLevel,
                leafCount = newLeafCount,
                hiddenHealth = nextEcosystem.hiddenHealth,
                isTreeDead = nextIsTreeDead,
                droppedTokens = if (startedTwoViewDiveCinema) tokensAfterSquirrels.map { it.copy(isDragging = false) } else tokensAfterSquirrels,
                droppedSeeds = if (startedTwoViewDiveCinema) finalSeedsAfterEco.map { it.copy(isDragging = false) } else finalSeedsAfterEco,
                numberBags = if (startedTwoViewDiveCinema) bagsAfterSquirrels.map { it.copy(isDragging = false) } else bagsAfterSquirrels,
                activeBugs = bugsAfterFrogs,
                activeFrogs = frogsAfterEagle,
                fallenBeehives = nextFallenBeehives,
                ecosystem = nextEcosystem,
                worldEagle = nextWorldEagle,
                treeCameraView = if (startedTwoViewDiveCinema) TreeCameraView.LOWER_ROOT else s.treeCameraView,
                previousTreeCameraView = if (startedTwoViewDiveCinema) TreeCameraView.LOWER_ROOT else s.previousTreeCameraView,
                companions = nextCompanions,
                hasTamedGreenWoodpecker = nextHasTamedGreenWoodpecker,
                wildSquirrel = nextWildSquirrel,
                squirrelDuel = nextSquirrelDuel,
                tamedSquirrel = nextTamedSquirrel,
                tamedAnimalIds = nextTamedAnimalIds,
                isOverlayPaused = pauseState.isOverlayPaused,
                resumeGraceRemainingSec = pauseState.resumeGraceRemainingSec,
                fallingFruits = if (nextIsTreeDead) emptyList() else activeFruits,
                fallingLeaves = updatedFallingLeaves.takeLast(32),
                dirtDigParticles = updatedDirtParticles.takeLast(48),
                seedLetterPops = (updatedSeedLetterPops + fireflyLetterPops + squirrelRewardPops).takeLast(16),
                slingshot = slingshot,
                dandelionSeeds = updatedDandelion,
                snailTrace = null,
                stoneSnail = if (s.stoneSnail.isActiveOrTransitioning) s.stoneSnail else nextRestingStoneSnail,
                dayNightProgress = dayNight,
                weatherProgress = weather,
                wind = nextWind,
                treeShakeReactions = if (nextIsTreeDead) TreeShakeReactionState() else nextTreeShakeReactions,
                rainMelody = nextRainMelody,
                nightFlashlight = nightFireflyStep.nextState,
                treeBounceTrigger = s.treeBounceTrigger + squirrelTreeBounceDelta,
                treeShakeTrigger = s.treeShakeTrigger + ecosystemShakeDelta,
                treeHalfSuckPhase = nextRejectPhase,
                growthBoostSec = nextBoost,
                helperVineSec = nextVine,
                vineGrowthProgress = if (s.isVinePlanted) maxOf(s.vineGrowthProgress, nextVineGrowthFromRain) else 0f,
                vineWiggleSec = if (s.isVinePlanted) nextVineWiggleSec else 0f,
                swoopingBirdSec = nextBirdSec,
                frogWaveActive = frogWaveStillActive,
                frogsRemainingSec = frogsRem,
                frogWaveFrogScore = if (!frogWaveStillActive || duelEndedThisStep) 0 else s.frogWaveFrogScore + frogScoreDelta,
                frogWavePlayerScore = if (!frogWaveStillActive || duelEndedThisStep) 0 else s.frogWavePlayerScore,
                tamedFrogCount = nextTamedFrogCountAfterEagle,
                tamedFrogEatenCounts = nextFrogEatenAfterEagle,
                tamedFrogBugProgress = nextTamedFrogBugProgress,
                mushroomVisible = weather > 0.45f,
                mushroomBounceById = if (nextIsTreeDead || state.isTreeHiddenForRebirth) emptyMap() else nextMushroomBounceById,
                mushroomSporeParticles = finalSpores,
                plantedMushroomTiers = nextPlantedMushroomTiers,
                mushroomGrowthByTier = nextMushroomGrowthByTier,
                treeMushroomGrowth = nextTreeMushroomGrowth,
                wasRainingForMushrooms = nextWasRainingForMushrooms,
                plantedMeadowFlora = nextPlantedMeadowFlora,
                meadowDamagePatches = nextMeadowDamagePatches,
                meadowRecoveryBoostSec = nextMeadowRecoveryBoostSec,
                treeBarkScars = nextBarkScars,
                barkWoodChipParticles = nextBarkWoodChips,
                gentleHintTokenUid = gentleHintTracker.showHintForTokenUid,
                gentleHaloTokenUid = gentleHintTracker.showHaloForTokenUid,
                confettiBurstKey = s.confettiBurstKey + (if (duelWonThisStep) 2 else 0) + (if (anyFrogEvolvedThisStep) 2 else 0) + squirrelConfettiDelta,
            )
        }

        syncAppearedCreaturesToJournal(_uiState.value)

        if (completedAutoFeedTokens.isNotEmpty()) {
            completedAutoFeedTokens.forEach { arrivedToken ->
                if (arrivedToken.isAutoFeedRejecting) {
                    bounceRejectedNumberFromTree(arrivedToken)
                } else {
                    acceptValidNumberFeed(arrivedToken)
                }
            }
        }
    }

    /**
     * Public hook for typing/spelling mini-games: unlocks the matching creature in
     * [CreatureJournalRepository] when the child completes typing its Vietnamese name.
     */
    fun onTypedCreatureWordCompleted(typedWord: String): String? {
        val unlockedId = CreatureJournalRepository.unlockCreatureByTypedWord(typedWord) ?: return null
        val isNew = unlockedId !in _uiState.value.unlockedJournalIds
        if (isNew) {
            _uiState.update { it.copy(notebookPulseHighlight = true) }
        }
        return unlockedId
    }

    private fun unlockJournalCreatureFromTyping(
        typedWord: String,
        species: SpeciesId? = null,
        explicitId: String? = null,
    ) {
        val idsToUnlock = buildList {
            explicitId?.let { add(it) }
            species?.let { CreatureJournalRepository.canonicalIdForSpecies(it)?.let(::add) }
            CreatureJournalRepository.canonicalIdForTypedWord(typedWord)?.let(::add)
        }
        val newlyUnlocked = CreatureJournalRepository.unlockCreatures(idsToUnlock)
        if (newlyUnlocked.isNotEmpty()) {
            _uiState.update { it.copy(notebookPulseHighlight = true) }
        }
    }

    /**
     * Automatically unlocks every creature & bug currently visible in the active level or scene
     * inside [CreatureJournalRepository]. Runs in O(visible entities) with zero disk writes when
     * no new creature appeared.
     */
    private fun syncAppearedCreaturesToJournal(state: WorldUiState) {
        if (state.phase == WorldPhase.SPLASH_PLAY) return
        val known = CreatureJournalRepository.unlockedCreatureIds.value
        var candidates: MutableList<String>? = null
        fun collect(id: String?) {
            if (id == null || id in known) return
            val list = candidates ?: mutableListOf<String>().also { candidates = it }
            list += id
        }

        // 1. All flying/meadow bugs & insects in the level
        for (bug in state.activeBugs) {
            if (bug.spawnDelaySec <= 0f || state.phase == WorldPhase.ONBOARDING_BUGS) {
                collect(CreatureJournalRepository.canonicalIdForSpecies(bug.species))
            }
        }

        // 2. Ecosystem wildlife, pests, insects, and Reward Sparrow
        for (eco in state.ecosystem.creatures) {
            collect(CreatureJournalRepository.canonicalIdForEcosystemKind(eco.kind))
        }
        if (state.ecosystem.sparrow != null) {
            collect("sparrow")
        }

        // 3. Meadow & stream frogs (including color-tinted species variants), squirrels, eagles, companions, woodpecker, snail, night fireflies
        for (frog in state.activeFrogs) {
            collect(CreatureJournalRepository.canonicalIdForFrogVariant(frog.variant))
        }
        if (state.streamMeadow.frogs.isNotEmpty()) {
            collect("frog_green")
        }
        if (state.wildSquirrel != null || state.tamedSquirrel != null) {
            collect("squirrel")
        }
        if (state.worldEagle.activeEagle != null || state.eagleMinigame.isActive) {
            collect("eagle")
        }
        for (comp in state.companions) {
            collect(CreatureJournalRepository.canonicalIdForSpecies(comp.species))
        }
        if (state.hasTamedGreenWoodpecker) {
            collect("woodpecker")
        }
        if (state.stoneSnail.isActiveOrTransitioning || state.snailTrace != null) {
            collect("snail")
        }
        if (state.nightFlashlight.fireflies.isNotEmpty()) {
            collect("firefly")
        }

        // 3.5. Appearing flora (2 mushroom species & climbing vine)
        if (state.mushroomVisible || SpeciesId.KNOWLEDGE_MUSHROOM in state.unlockedSpecies) {
            collect("mushroom_knowledge")
        }
        if (state.treeLevel >= 8 && state.treeMushroomGrowth > 0.05f) {
            collect("mushroom_shelf")
        }
        if (state.helperVineSec > 0f || SpeciesId.SUPPORT_VINE in state.unlockedSpecies) {
            collect("support_vine")
        }

        // 4. Transition Spider appears from Tree Level 8+ on Central Meadow
        if (state.phase == WorldPhase.ACTIVE_WORLD &&
            state.treeLevel >= 8 &&
            state.activeScene == WorldScene.CENTRAL_MEADOW
        ) {
            collect("spider")
        }

        // 5. Satellite scene native creatures (Sky Parrot/Skylark & Stream Koi/Frogs)
        when (state.activeScene) {
            WorldScene.SKY_OF_KNOWLEDGE -> {
                collect("parrot")
                collect("skylark")
            }
            WorldScene.STREAM_OF_KNOWLEDGE -> {
                collect("frog_green")
                collect("koi_carp")
            }
            else -> Unit
        }

        val toUnlock = candidates ?: return
        val newlyUnlocked = CreatureJournalRepository.unlockCreatures(toUnlock)
        if (newlyUnlocked.isNotEmpty()) {
            _uiState.update { it.copy(notebookPulseHighlight = true) }
        }
    }

    private fun stepMeadowDamagePatches(
        existing: List<MeadowDamagePatch>,
        creatures: List<com.example.model.EcosystemCreature>,
        dt: Float,
        isRaining: Boolean,
        hasFeedRecoveryBoost: Boolean,
    ): List<MeadowDamagePatch> {
        val patches = existing.toMutableList()
        val trampledIds = mutableSetOf<String>()

        creatures.forEach { creature ->
            if (creature.behavior != CreatureBehaviorState.ATTACKING_TREE) return@forEach
            val patchRadius = when (creature.kind) {
                EcosystemCreatureKind.FOREST_ELEPHANT -> 0.082f
                EcosystemCreatureKind.RHINO -> 0.076f
                EcosystemCreatureKind.FOREST_BEAR -> 0.074f
                EcosystemCreatureKind.WILD_BOAR,
                EcosystemCreatureKind.TIGER_LEOPARD,
                EcosystemCreatureKind.BEAVER,
                -> 0.062f
                else -> return@forEach
            }
            val footX = creature.normX.coerceIn(0.24f, 0.76f)
            val footY = creature.normY.coerceIn(0.64f, 0.74f)
            val nearestIdx = patches.indexOfFirst { p ->
                p.kind == MeadowPatchKind.TRAMPLED_MUD &&
                    hypot(p.worldNormX - footX, (p.worldNormY - footY) * 1.45f) < 0.095f
            }
            if (nearestIdx >= 0) {
                val p = patches[nearestIdx]
                trampledIds += p.id
                patches[nearestIdx] = p.copy(
                    intensity = (p.intensity + dt * 0.28f).coerceAtMost(1f),
                    radiusNorm = maxOf(p.radiusNorm, patchRadius),
                )
            } else if (patches.size < 6) {
                val newId = "mud_${nextUid()}"
                trampledIds += newId
                patches += MeadowDamagePatch(
                    id = newId,
                    worldNormX = footX,
                    worldNormY = footY,
                    radiusNorm = patchRadius,
                    intensity = 0.24f,
                    kind = MeadowPatchKind.TRAMPLED_MUD,
                )
            }
        }

        val recoveryRate = if (isRaining || hasFeedRecoveryBoost) 0.11f else 0.035f
        return patches.mapNotNull { patch ->
            if (patch.id in trampledIds) {
                patch
            } else {
                val nextIntensity = patch.intensity - recoveryRate * dt
                if (nextIntensity <= 0.02f) null else patch.copy(intensity = nextIntensity)
            }
        }
    }

    private fun stepTreeBarkDamage(
        existingScars: List<TreeBarkScar>,
        existingChips: List<BarkWoodChipParticle>,
        creatures: List<com.example.model.EcosystemCreature>,
        treeLevel: Int,
        cameraZoom: Float,
        aspectRatio: Float,
        dt: Float,
        isRaining: Boolean,
        hasFeedRecoveryBoost: Boolean,
    ): Pair<List<TreeBarkScar>, List<BarkWoodChipParticle>> {
        // 1. Advance carve-in reveal (0f -> 1f in ~0.18s)
        val scars = existingScars.map { s ->
            if (s.revealProgress < 1f) {
                s.copy(revealProgress = (s.revealProgress + dt / 0.18f).coerceAtMost(1f))
            } else {
                s
            }
        }.toMutableList()

        // 2. Step existing flying bark/wood chip particles with gravity arc
        val chips = existingChips.mapNotNull { chip ->
            val nextLife = chip.lifeSec + dt
            if (nextLife >= chip.maxLifeSec) {
                null
            } else {
                val nextVy = chip.vy + 1.45f * dt
                chip.copy(
                    worldNormX = chip.worldNormX + chip.vx * dt,
                    worldNormY = chip.worldNormY + nextVy * dt,
                    vy = nextVy,
                    rotationDeg = chip.rotationDeg + chip.angularVelDeg * dt,
                    lifeSec = nextLife,
                )
            }
        }.toMutableList()

        val trunkHalfW = TreeGeometryHelper.trunkBarkHalfWidthNorm(
            level = treeLevel,
            viewportWidthOverHeight = aspectRatio,
            cameraZoom = cameraZoom,
        )
        val worldTreeH = TreeGeometryHelper.specForLevel(treeLevel).screenHeightFraction
        var hasAnyAttackerOnBark = false

        fun emitWoodChips(side: Int, heightFracFromBase: Float) {
            val count = 3 + ((nextUid() % 2L).toInt()) // 3..4 chips
            val originX = TreeGeometryHelper.TREE_CENTER_X + side * trunkHalfW * 0.78f
            val originY = (TreeGeometryHelper.TREE_GROUND_Y - worldTreeH * heightFracFromBase * 0.72f)
                .safeCoerceIn(0.18f, TreeGeometryHelper.TREE_GROUND_Y - 0.02f)
            repeat(count) { i ->
                val uid = nextUid()
                val spread = ((uid % 100L) / 100f)
                val outSpeed = 0.08f + spread * 0.14f
                val upSpeed = -(0.22f + ((uid / 7L) % 100L) / 100f * 0.24f)
                chips += BarkWoodChipParticle(
                    id = uid,
                    worldNormX = originX,
                    worldNormY = originY,
                    vx = side * outSpeed,
                    vy = upSpeed,
                    rotationDeg = spread * 360f,
                    angularVelDeg = side * (220f + spread * 260f),
                    sizeDp = 3.6f + (i % 3) * 1.1f,
                    lifeSec = 0f,
                    maxLifeSec = 0.52f + spread * 0.22f,
                    isInnerWood = (i % 2 == 0),
                )
            }
        }

        creatures.forEach { creature ->
            val isBarkAttack = creature.isActivelyDamagingTree ||
                creature.behavior == CreatureBehaviorState.ATTACKING_TREE ||
                creature.behavior == CreatureBehaviorState.AGITATED_CHARGE
            if (!isBarkAttack) return@forEach

            val scarKind = when (creature.kind) {
                EcosystemCreatureKind.TIGER_LEOPARD,
                EcosystemCreatureKind.FOREST_BEAR,
                -> BarkScarKind.CLAW_SLASH
                EcosystemCreatureKind.WILD_BOAR,
                EcosystemCreatureKind.RHINO,
                EcosystemCreatureKind.FOREST_ELEPHANT,
                -> BarkScarKind.HORN_GOUGE
                EcosystemCreatureKind.BEAVER -> BarkScarKind.BEAVER_GNAW
                else -> return@forEach
            }
            if (creature.kind == EcosystemCreatureKind.FOREST_ELEPHANT && !creature.isAgitated) return@forEach

            hasAnyAttackerOnBark = true
            val side = if (creature.normX < TreeGeometryHelper.TREE_CENTER_X) -1 else 1
            val uidJitter = (((creature.uid % 11L) / 10f) - 0.5f) * 0.06f
            val targetHeight = when (creature.kind) {
                EcosystemCreatureKind.BEAVER -> 0.13f + uidJitter * 0.6f
                EcosystemCreatureKind.WILD_BOAR -> 0.16f + uidJitter
                EcosystemCreatureKind.TIGER_LEOPARD -> 0.24f + uidJitter
                EcosystemCreatureKind.RHINO -> 0.24f + uidJitter
                EcosystemCreatureKind.FOREST_ELEPHANT -> 0.27f + uidJitter
                EcosystemCreatureKind.FOREST_BEAR -> 0.32f + uidJitter
                else -> 0.20f
            }.coerceIn(0.08f, 0.42f)

            val matchIdx = scars.indexOfFirst { s ->
                s.side == side &&
                    s.kind == scarKind &&
                    kotlin.math.abs(s.heightFracFromBase - targetHeight) < 0.09f
            }
            if (matchIdx >= 0) {
                val existing = scars[matchIdx]
                scars[matchIdx] = existing.copy(
                    intensity = (existing.intensity + dt * 0.32f).coerceAtMost(1f),
                )
                if (creature.attackPulse > 0.88f && chips.size < 10) {
                    emitWoodChips(side, existing.heightFracFromBase)
                }
            } else if (scars.size < 5) {
                val uid = nextUid()
                scars += TreeBarkScar(
                    id = "scar_$uid",
                    side = side,
                    heightFracFromBase = targetHeight,
                    kind = scarKind,
                    intensity = 0.48f,
                    revealProgress = 0f,
                    seed = (uid % 997L).toInt(),
                )
                emitWoodChips(side, targetHeight)
            }
        }

        // 3. Auto-healing when no creature is attacking the bark (3x faster in rain or after feeding!)
        val finalScars = if (hasAnyAttackerOnBark) {
            scars
        } else {
            val healRate = if (isRaining || hasFeedRecoveryBoost) 0.09f else 0.028f
            scars.mapNotNull { scar ->
                val nextIntensity = scar.intensity - healRate * dt
                if (nextIntensity <= 0.02f) null else scar.copy(intensity = nextIntensity)
            }
        }

        return finalScars.take(5) to chips.takeLast(12)
    }

    private fun spawnSquirrelRewardLetters(
        originX: Float,
        originY: Float,
        state: WorldUiState,
        existingTokens: List<DroppedToken>,
        existingSeeds: List<DroppedSeed>,
        obstacles: List<MeadowObstacle>,
    ): Pair<List<DroppedToken>, List<SeedLetterPop>> {
        val letters = listOf("S", "O", "C")
        val laneCounts = laneCountsOf(existingTokens, existingSeeds).toMutableMap()
        val runningInLane = DepthLane.entries.associateWith { lane ->
            existingTokens.filter { it.depthLane == lane }.map { it.normX }.toMutableList()
        }
        val tokensOut = mutableListOf<DroppedToken>()
        val popsOut = mutableListOf<SeedLetterPop>()
        letters.forEachIndexed { idx, ch ->
            val preferredX = (0.28f + idx * 0.14f).coerceIn(0.22f, 0.56f)
            val lane = MeadowLanePlacer.pickBalancedLane(
                laneCounts = laneCounts,
                preferredX = preferredX,
                stage = state.treeStage,
                obstacles = obstacles,
                cameraZoom = state.cameraZoom,
                aspectRatio = state.viewportAspectRatio,
            )
            val safeX = MeadowLanePlacer.resolveSafeX(
                rawX = preferredX,
                lane = lane,
                stage = state.treeStage,
                existingXInSameLane = runningInLane[lane].orEmpty(),
                obstacles = obstacles,
                cameraZoom = state.cameraZoom,
                aspectRatio = state.viewportAspectRatio,
            )
            laneCounts[lane] = (laneCounts[lane] ?: 0) + 1
            runningInLane[lane]?.add(safeX)
            val startX = originX.safeCoerceIn(MeadowLanePlacer.minXForLane(lane), MeadowLanePlacer.maxXForLane(lane))
            val startY = originY.safeCoerceIn(0.45f, lane.groundY - 0.04f)
            val vxDir = ((safeX - startX) * 0.58f).coerceIn(-0.22f, 0.22f)
            tokensOut += DroppedToken(
                uid = nextUid(),
                isNumber = false,
                letterChar = ch,
                normX = startX,
                normY = startY,
                vx = vxDir,
                vy = -0.22f - idx * 0.03f,
                colorIndex = (idx + 2) % 8,
                isGlowing = true,
                remainingLifetimeSec = TOKEN_LIFETIME_SEC,
                depthLane = lane,
                tiltZDeg = MeadowLanePlacer.randomTiltZ(),
                isSettled = false,
            )
            popsOut += SeedLetterPop(
                uid = nextUid(),
                letterChar = ch,
                normX = safeX,
                normY = (startY - 0.06f).coerceIn(0.22f, 0.78f),
            )
        }
        return tokensOut to popsOut
    }

    private fun resolveSquirrelDuelNumberRange(state: WorldUiState): IntRange {
        val tuning = state.parentMode.tuning
        val forcedMax = tuning.forceNumberRangeMax
        if (forcedMax != null) {
            return 1..forcedMax
        }
        val lessonRange = TreeGeometryHelper.lessonForLevel(state.treeLevel).numberRange
        val superMax = tuning.superExpandedRangeMaxForLevel(state.treeLevel)
        val upper = maxOf(lessonRange.last, superMax ?: lessonRange.last)
        return lessonRange.first..upper
    }

    private fun replenishSquirrelDuelNumbers(
        existingTokens: List<DroppedToken>,
        existingSeeds: List<DroppedSeed>,
        state: WorldUiState,
        obstacles: List<MeadowObstacle>,
        targetMinNumbers: Int = SquirrelEngine.DUEL_TARGET_MEADOW_NUMBERS,
        recentlyRemovedValue: Int? = null,
    ): List<DroppedToken> {
        val currentTokens = existingTokens.toMutableList()
        val currentCount = currentTokens.count { it.isNumber }
        val targetCount = targetMinNumbers.coerceAtMost(FrogDuelRules.MAX_GROUND_NUMBERS)
        val needed = (targetCount - currentCount).coerceAtLeast(0)
        if (needed <= 0) return currentTokens

        val tuning = state.parentMode.tuning
        val allowedRange = resolveSquirrelDuelNumberRange(state)
        val laneCounts = laneCountsOf(currentTokens, existingSeeds).toMutableMap()
        repeat(needed) { idx ->
            // Replenish strictly inside the mode/level allowed range (e.g. 1..10 in Gentle Mode)
            // so numbers never overflow > 10 during the Squirrel Minigame.
            val num = SquirrelEngine.nextDuelReplenishmentNumber(
                tokens = currentTokens,
                allowedRange = allowedRange,
                recentlyRemovedValue = recentlyRemovedValue,
            ) ?: return@repeat
            val rawX = (0.14f + ((idx + 0.5f) / needed.coerceAtLeast(1)) * 0.72f + (Random.nextFloat() - 0.5f) * 0.14f)
                .coerceIn(0.12f, 0.88f)
            val lane = MeadowLanePlacer.pickBalancedLane(
                laneCounts = laneCounts,
                preferredX = rawX,
                stage = state.treeStage,
                obstacles = obstacles,
                cameraZoom = state.cameraZoom,
                aspectRatio = state.viewportAspectRatio,
                allowedLanes = tuning.allowedNumberLanes(),
                tokenScale = tuning.numberTokenScaleMultiplier,
            )
            val existingInLane = currentTokens.filter { it.depthLane == lane }.map { it.normX }
            val safeX = MeadowLanePlacer.resolveSafeX(
                rawX = rawX,
                lane = lane,
                stage = state.treeStage,
                existingXInSameLane = existingInLane,
                obstacles = obstacles,
                cameraZoom = state.cameraZoom,
                aspectRatio = state.viewportAspectRatio,
                tokenScale = tuning.numberTokenScaleMultiplier,
            )
            laneCounts[lane] = (laneCounts[lane] ?: 0) + 1
            currentTokens += DroppedToken(
                uid = nextUid(),
                isNumber = true,
                numberValue = num,
                normX = safeX,
                normY = (lane.groundY - 0.08f).coerceAtLeast(0.42f),
                vx = (Random.nextFloat() - 0.5f) * 0.14f,
                vy = -0.14f,
                colorIndex = num % 8,
                isGlowing = state.dayNightProgress > 0.55f,
                remainingLifetimeSec = TOKEN_LIFETIME_SEC,
                depthLane = lane,
                tiltZDeg = MeadowLanePlacer.randomTiltZ(),
                isSettled = false,
                showCountingDots = state.parentMode.tuning.alwaysShowCountingDots && num in 1..10,
            )
        }
        return currentTokens
    }

    fun onTapWildSquirrel() {
        if (pauseState.isOverlayPaused) return
        val state = _uiState.value
        val ws = state.wildSquirrel ?: return
        if (ws.behavior == SquirrelBehavior.LEAVING) return

        val tapRes = SquirrelEngine.onTapWildSquirrel(ws)
        val frogDuelBusy = FrogDuelRules.isDuelActive(state.activeFrogs)

        if (tapRes.triggeredAngryDuel && !frogDuelBusy) {
            val obstacles = buildMeadowObstacles(state)
            val nextTokens = state.droppedTokens.toMutableList()

            // Return any number the squirrel was currently carrying back onto the grass
            tapRes.droppedCarriedNumber?.let { (valNum, colorIdx) ->
                if (nextTokens.count { it.isNumber } < FrogDuelRules.MAX_GROUND_NUMBERS &&
                    nextTokens.none { it.isNumber && it.numberValue == valNum }
                ) {
                    val allowedLanes = state.parentMode.tuning.allowedNumberLanes()
                    val lane = if (ws.depthLane in allowedLanes) ws.depthLane else DepthLane.TREE_LEVEL
                    nextTokens += DroppedToken(
                        uid = nextUid(),
                        isNumber = true,
                        numberValue = valNum,
                        normX = ws.normX.coerceIn(0.14f, 0.86f),
                        normY = (lane.groundY - 0.04f).coerceAtLeast(0.45f),
                        vx = (Random.nextFloat() - 0.5f) * 0.16f,
                        vy = -0.22f,
                        colorIndex = colorIdx,
                        isGlowing = state.dayNightProgress > 0.55f,
                        remainingLifetimeSec = TOKEN_LIFETIME_SEC,
                        depthLane = lane,
                        tiltZDeg = MeadowLanePlacer.randomTiltZ(),
                        isSettled = false,
                    )
                }
            }

            // Every active wave bug drops a number onto the grass (up to 10) and scatters away
            state.activeBugs.filter { it.isWaveBug && !it.isScatteringAway }.forEach { bug ->
                if (nextTokens.count { it.isNumber } < FrogDuelRules.MAX_GROUND_NUMBERS) {
                    val dropped = createRewardNumberToken(
                        originX = bug.normX,
                        originY = bug.normY,
                        state = state,
                        existingTokens = nextTokens,
                        existingSeeds = state.droppedSeeds,
                        obstacles = obstacles,
                    )
                    if (dropped != null) nextTokens += dropped
                }
            }

            // Every active number-generating ecosystem animal drops a number onto the grass (up to 10) and leaves
            state.ecosystem.creatures
                .filter { EcosystemEngine.dropsNumberWhenShooed(it.kind) && it.behavior != CreatureBehaviorState.FLEEING }
                .forEach { creature ->
                    if (nextTokens.count { it.isNumber } < FrogDuelRules.MAX_GROUND_NUMBERS) {
                        val dropped = createRewardNumberToken(
                            originX = creature.normX,
                            originY = creature.normY,
                            state = state,
                            existingTokens = nextTokens,
                            existingSeeds = state.droppedSeeds,
                            obstacles = obstacles,
                        )
                        if (dropped != null) nextTokens += dropped
                    }
                }

            val duelTuning = state.parentMode.tuning
            val duelAllowedRange = resolveSquirrelDuelNumberRange(state)
            val duelTargetNumbers = duelTuning.squirrelDuelNumberCount
            val duelScrambleInterval = (SquirrelEngine.DUEL_SCRAMBLE_INTERVAL_SEC / duelTuning.squirrelDuelSearchSpeedMultiplier)
                .coerceAtLeast(10.0f)

            // Keep only numbers strictly inside the active mode/level range (e.g., 1..10 in Gentle Mode)
            nextTokens.removeAll { it.isNumber && it.numberValue !in duelAllowedRange }

            // Normalize meadow to DifficultyTuning target number count (5 in GENTLE/DEFAULT, 7 in SUPER), then scramble!
            val trimmedForDuel = SquirrelEngine.trimMeadowNumbersForDuelStart(
                tokens = nextTokens,
                maxNumbers = duelTargetNumbers,
            )
            val toppedUp = replenishSquirrelDuelNumbers(
                existingTokens = trimmedForDuel,
                existingSeeds = state.droppedSeeds,
                state = state,
                obstacles = obstacles,
                targetMinNumbers = duelTargetNumbers,
            )
            val (scrambledTokens, _) = SquirrelEngine.scrambleMeadowNumbers(
                tokens = toppedUp,
                stage = state.treeStage,
                cameraZoom = state.cameraZoom,
                aspectRatio = state.viewportAspectRatio,
                isGentleMode = state.parentMode == ParentDifficultyMode.GENTLE,
            )

            // All other bugs & ecosystem animals scatter cleanly off-screen so only numbers & angry squirrel remain
            val scatteringBugs = state.activeBugs.map { b ->
                b.copy(
                    onTreeTrunk = false,
                    isPerchedOnTree = false,
                    isApproachingPerch = false,
                    isScatteringAway = true,
                    lockedByFrogUid = null,
                    facingRight = b.normX >= TREE_CENTER_X,
                )
            }
            val scatteredEco = EcosystemEngine.scatterAllCreatures(state.ecosystem)

            audioManager.playWarningTing()
            audioManager.playBoing(1)
            audioManager.speak("Ái chà! Sóc tức giận rồi! Các con vật khác chạy mất và rơi hết số ra cỏ! Bé tìm nhanh số nhỏ nhất kéo vào cây trước Sóc trong 5 lượt nhé!")

            _uiState.update { s ->
                s.copy(
                    wildSquirrel = tapRes.squirrel,
                    squirrelDuel = SquirrelDuelState(
                        isActive = true,
                        totalRounds = SquirrelEngine.DUEL_TOTAL_ROUNDS,
                        playerScore = 0,
                        squirrelScore = 0,
                        scrambleCooldownSec = duelScrambleInterval,
                    ),
                    treeCameraView = TreeCameraView.LOWER_ROOT,
                    previousTreeCameraView = TreeCameraView.LOWER_ROOT,
                    droppedTokens = scrambledTokens,
                    activeBugs = scatteringBugs,
                    ecosystem = scatteredEco,
                    confettiBurstKey = s.confettiBurstKey + 1,
                )
            }
            return
        }

        audioManager.playBoing(1)
        if (!ws.isAngry) {
            if (tapRes.squirrel.tapCount == 3) {
                audioManager.speak("Sóc sắp nổi giận rồi! Chạm thêm một lần nữa là vào đua nhặt số nhỏ nhất nhé!")
            } else {
                audioManager.speak("Chít chít! Sóc nâu đang chạy đi lấy số kìa!")
            }
        }
        _uiState.update { s ->
            s.copy(wildSquirrel = tapRes.squirrel)
        }
    }

    fun onTapTamedSquirrel() {
        if (pauseState.isOverlayPaused) return
        val ts = _uiState.value.tamedSquirrel ?: return
        audioManager.playPop()
        audioManager.speak("Chít chít! Sóc nâu đang ngồi trên tán cây canh chạy xuống nhặt số nhỏ nhất lên cho Cây Tri Thức đó!")
        _uiState.update { s ->
            s.copy(tamedSquirrel = ts.copy(peekPulse = 1.0f))
        }
    }

    fun onTapEcosystemCreature(uid: Long) {
        val state = _uiState.value
        if (state.treeCameraView == TreeCameraView.PANORAMA_OVERVIEW) return
        val result = EcosystemEngine.onTapCreature(
            current = state.ecosystem,
            uid = uid,
            cameraZoom = state.cameraZoom,
            treeCameraView = state.treeCameraView,
            treeLevel = state.treeLevel,
        )
        if (!result.handled) return

        // Sprint D1: Playful View 2 (UPPER_CANOPY) Giraffe head tap at Lv 8..11 ->
        // joyful pop sound, gentle canopy shake, and 1..2 small falling leaves while staying in View 2.
        if (result.isGiraffeCanopyPlayfulTap) {
            audioManager.playPop()
            val leafOriginX = (result.shooedCreaturePos?.first ?: TreeGeometryHelper.TREE_CENTER_X)
                .coerceIn(0.18f, 0.82f)
            val treeHeightFrac = TreeGeometryHelper.worldHeightFraction(state.treeLevel)
            val canopyLeafY = (TreeGeometryHelper.TREE_GROUND_Y - treeHeightFrac * 0.72f)
                .coerceAtLeast(-0.65f)
            val leafCount = if (Random.nextBoolean()) 2 else 1
            val playfulLeaves = List(leafCount) { idx ->
                FallingLeaf(
                    uid = nextUid(),
                    normX = (leafOriginX + (idx - 0.5f) * 0.055f + (Random.nextFloat() - 0.5f) * 0.03f)
                        .coerceIn(0.14f, 0.86f),
                    normY = canopyLeafY + (Random.nextFloat() - 0.5f) * 0.05f,
                    vx = (Random.nextFloat() - 0.5f) * 0.10f,
                    vy = 0.08f + Random.nextFloat() * 0.05f,
                    alpha = 1f,
                    isYellowed = false,
                    isDryBrown = false,
                )
            }
            _uiState.update { s ->
                s.copy(
                    ecosystem = result.state,
                    treeShakeTrigger = s.treeShakeTrigger + 1,
                    treeBounceTrigger = s.treeBounceTrigger + 1,
                    fallingLeaves = (s.fallingLeaves + playfulLeaves).takeLast(24),
                )
            }
            return
        }

        val obstacles = buildMeadowObstacles(state)
        val shouldSpawnNumber = result.shooedKind != null &&
            EcosystemEngine.dropsNumberWhenShooed(result.shooedKind)
        val poppedToken = if (shouldSpawnNumber && result.shooedCreaturePos != null) {
            createRewardNumberToken(
                originX = result.shooedCreaturePos.first,
                originY = result.shooedCreaturePos.second,
                state = state,
                existingTokens = state.droppedTokens,
                existingSeeds = state.droppedSeeds,
                obstacles = obstacles,
            )
        } else {
            null
        }

        // Shooing a wild woodpecker awards a number & unlocks journal sighting, but NEVER auto-tames
        // the guardian woodpecker — players must assemble the letters "GÕ KIẾN" (`tame_woodpecker`)!
        val isWildWoodpecker = result.shooedKind == EcosystemCreatureKind.WOODPECKER
        if (isWildWoodpecker) {
            viewModelScope.launch { repository.saveWorldUpdate(unlockSpecies = SpeciesId.WOODPECKER) }
        }
        audioManager.playBoing()
        if (poppedToken != null) {
            audioManager.speak(KnowledgeCatalog.numberWord(poppedToken.numberValue))
        } else {
            result.speechText?.let { audioManager.speak(it) }
        }

        _uiState.update { s ->
            s.copy(
                ecosystem = result.state,
                droppedTokens = if (poppedToken != null) s.droppedTokens + poppedToken else s.droppedTokens,
            )
        }
    }

    fun onTapTamedGreenWoodpecker() {
        audioManager.playWoodpeckerKnock()
        audioManager.speak("Cốc cốc! Chim gõ kiến màu xanh đang canh gốc cây giúp ngăn 50% đàn kiến đó!")
    }

    /** Proactively tapping the roaming Eagle when it enters Layer 2 launches the 5-round Protection Minigame. */
    fun onTapWorldEagle() {
        val state = _uiState.value
        if (state.eagleMinigame.isActive) return
        val active = state.worldEagle.activeEagle ?: return
        if (FrogDuelRules.isDuelActive(state.activeFrogs) || state.squirrelDuel.isActive) return
        if (EagleHunterEngine.isEagleDiveCinemaActive(state.worldEagle, state.treeLevel, state.eagleMinigame.isActive)) return

        // In 2-View mode (Lv 8+), L3/L2/L1 exist exclusively in View 2 (UPPER_CANOPY) and cannot be tapped from View 1
        val isTwoView = TreeGeometryHelper.isTwoViewLevel(state.treeLevel)
        if (isTwoView && active.layer != com.example.model.EagleDepthLayer.FAR_HAZY_SKY && state.treeCameraView != TreeCameraView.UPPER_CANOPY) {
            return
        }

        if (EagleHunterEngine.canStartMinigameFromEagleTap(state.worldEagle)) {
            val mg = EagleHunterEngine.startProtectionMinigame(
                tamedAnimalIds = state.tamedAnimalIds,
                hasTamedGreenWoodpecker = state.hasTamedGreenWoodpecker,
                tamedFrogCount = state.tamedFrogCount,
                mode = state.parentMode,
                startEagleX = active.normX,
                startEagleY = active.normY,
                treeLevel = state.treeLevel,
            )
            audioManager.playWarningTing()
            audioManager.speak("Đại bàng bay vào rồi! Bé hãy chạm vào đúng con thú đại bàng nhắm vào để gọi vào gốc cây trốn nhé!")
            _uiState.update { s ->
                s.copy(
                    worldEagle = s.worldEagle.copy(activeEagle = null),
                    eagleMinigame = mg,
                    treeCameraView = TreeCameraView.LOWER_ROOT,
                    previousTreeCameraView = TreeCameraView.LOWER_ROOT,
                )
            }
        } else if (active.layer == com.example.model.EagleDepthLayer.NEAR_HUNT) {
            audioManager.playBoing(0)
            audioManager.speak("Không thể tấn công đại bàng! Cẩn thận đại bàng sắp xà xuống rồi!")
        } else {
            audioManager.playPop()
            audioManager.speak("Đại bàng đang bay ở tít trên cao! Bé chờ đại bàng bay lại gần cây hơn nhé!")
        }
    }

    fun onTapEagleMinigamePrey(kind: EaglePreyKind) {
        val state = _uiState.value
        val res = EagleHunterEngine.onTapMinigamePrey(state.eagleMinigame, kind)
        if (!res.handled) return
        if (res.tappedCorrectTarget) {
            audioManager.playSparkle()
        } else {
            audioManager.playBoing(0)
        }
        res.speechHint?.let { audioManager.speak(it, interrupt = true) }
        _uiState.update { s -> s.copy(eagleMinigame = res.state) }
    }

    fun onTapEagleMinigameEagle() {
        val state = _uiState.value
        if (!state.eagleMinigame.isActive) return
        audioManager.playBoing(0)
        audioManager.speak("Bé không thể tấn công đại bàng! Hãy nhanh tay chạm vào con thú để gọi vào gốc cây trốn nhé!")
    }

    private fun handleEagleMinigameOutcome(
        state: WorldUiState,
        finishedState: EagleMinigameState,
        outcome: EagleMinigameOutcome,
    ) {
        val obstacles = buildMeadowObstacles(state)
        var nextCompanions = state.companions
        var nextTamedSquirrel = state.tamedSquirrel
        var nextWildSquirrel = state.wildSquirrel
        var nextHasTamedWp = state.hasTamedGreenWoodpecker
        var nextEcosystem = state.ecosystem
        var nextFrogs = state.activeFrogs
        var nextTamedFrogCount = state.tamedFrogCount
        var nextFrogEaten = state.tamedFrogEatenCounts
        val removedTamedIds = mutableSetOf<String>()
        var removeTamedWp = false
        var frogCountChanged = false

        outcome.permanentlyLostPrey.forEach { lostKind ->
            when (lostKind) {
                EaglePreyKind.RABBIT -> {
                    nextCompanions = nextCompanions.filterNot { it.species == SpeciesId.WHITE_RABBIT }
                    if ("tame_rabbit" in state.tamedAnimalIds) removedTamedIds += "tame_rabbit"
                }
                EaglePreyKind.SQUIRREL -> {
                    nextTamedSquirrel = null
                    nextWildSquirrel = null
                    if ("tame_squirrel" in state.tamedAnimalIds) removedTamedIds += "tame_squirrel"
                }
                EaglePreyKind.WOODPECKER -> {
                    if (nextHasTamedWp) {
                        nextHasTamedWp = false
                        removeTamedWp = true
                    }
                    if ("tame_woodpecker" in state.tamedAnimalIds) removedTamedIds += "tame_woodpecker"
                    nextEcosystem = nextEcosystem.copy(
                        creatures = nextEcosystem.creatures.filterNot { it.kind == EcosystemCreatureKind.WOODPECKER },
                    )
                }
                EaglePreyKind.SPARROW -> {
                    nextEcosystem = nextEcosystem.copy(sparrow = null)
                }
                EaglePreyKind.FROG -> {
                    val tamedFrog = nextFrogs.firstOrNull { it.isTamed && !it.isLeaving }
                    if (tamedFrog != null) {
                        nextFrogs = nextFrogs.filterNot { it.uid == tamedFrog.uid }
                        nextTamedFrogCount = (nextTamedFrogCount - 1).coerceAtLeast(0)
                        nextFrogEaten = nextFrogs.filter { it.isTamed && !it.isLeaving }.map { it.bugsEaten }
                        frogCountChanged = true
                        if (nextTamedFrogCount <= 0 && "tame_frog" in state.tamedAnimalIds) {
                            removedTamedIds += "tame_frog"
                        }
                    } else {
                        val wildFrog = nextFrogs.firstOrNull { !it.isTamed }
                        if (wildFrog != null) {
                            nextFrogs = nextFrogs.filterNot { it.uid == wildFrog.uid }
                        }
                    }
                }
            }
        }

        if (removedTamedIds.isNotEmpty() || removeTamedWp || frogCountChanged) {
            viewModelScope.launch {
                repository.saveWorldUpdate(
                    removeTamedAnimalIds = removedTamedIds,
                    tameGreenWoodpecker = if (removeTamedWp) false else null,
                    setTamedFrogCountExact = if (frogCountChanged) nextTamedFrogCount else null,
                    setTamedFrogEatenCounts = if (frogCountChanged) nextFrogEaten else null,
                )
            }
        }

        val rewardBags = if (outcome.rewardScoreBag) {
            val bagX = MeadowLanePlacer.resolveSafeX(
                rawX = 0.44f,
                lane = DepthLane.FOREGROUND,
                stage = state.treeStage,
                existingXInSameLane = emptyList(),
                obstacles = obstacles,
                cameraZoom = state.cameraZoom,
            )
            listOf(
                NumberBagItem(
                    uid = nextUid(),
                    normX = bagX,
                    normY = 0.62f,
                    vx = 0f,
                    vy = 0.12f,
                    bugsEquivalent = FrogDuelRules.NUMBER_BAG_BUGS_EQUIVALENT,
                    depthLane = DepthLane.FOREGROUND,
                ),
            )
        } else {
            emptyList()
        }

        val lostNamesVi = outcome.permanentlyLostPrey.joinToString(", ") { it.titleVi }
        if (outcome.didWin) {
            audioManager.playCelebrate()
            val msg = if (outcome.permanentlyLostPrey.isNotEmpty()) {
                "Hoan hô! Bé bảo vệ được ${outcome.savedCount} trên ${outcome.totalRounds} lượt, nhận Túi Điểm và đuổi đại bàng đi xa! Tiếc quá, $lostNamesVi bị bắt lặp lại 2 lần nên đã mất rồi!"
            } else {
                "Hoan hô! Bé bảo vệ xuất sắc ${outcome.savedCount} trên ${outcome.totalRounds} lượt, nhận 1 Túi Điểm và đuổi đại bàng đi thật xa!"
            }
            audioManager.speak(msg, interrupt = true)
        } else {
            audioManager.playBoing(0)
            val msg = if (outcome.permanentlyLostPrey.isNotEmpty()) {
                "Ôi không! Bé chỉ bảo vệ được ${outcome.savedCount} trên ${outcome.totalRounds} lượt nên $lostNamesVi đã bị đại bàng mang đi mất rồi!"
            } else {
                "Hết 5 lượt rồi! Lần sau bé cố bảo vệ ít nhất 3 bạn thú nhé!"
            }
            audioManager.speak(msg, interrupt = true)
        }

        val (minCd, maxCd) = EagleHunterEngine.spawnCooldownRangeForLevel(state.treeLevel)
        val nextCd = minCd + Random.nextFloat() * (maxCd - minCd)
        _uiState.update { s ->
            s.copy(
                eagleMinigame = EagleMinigameState(),
                worldEagle = s.worldEagle.copy(
                    activeEagle = null,
                    spawnCooldownSec = nextCd,
                    repelledRemainingSec = outcome.repelledDurationSec,
                    timeSinceLastCatchSec = if (outcome.caughtCount > 0) 0f else s.worldEagle.timeSinceLastCatchSec,
                ),
                numberBags = (s.numberBags + rewardBags).takeLast(3),
                companions = nextCompanions,
                tamedSquirrel = nextTamedSquirrel,
                wildSquirrel = nextWildSquirrel,
                hasTamedGreenWoodpecker = nextHasTamedWp,
                ecosystem = nextEcosystem,
                activeFrogs = nextFrogs,
                tamedFrogCount = nextTamedFrogCount,
                tamedFrogEatenCounts = nextFrogEaten,
                tamedAnimalIds = s.tamedAnimalIds - removedTamedIds,
                confettiBurstKey = s.confettiBurstKey + if (outcome.didWin) 3 else 0,
            )
        }
    }

    fun onTapTreeNest(uid: Long) {
        val state = _uiState.value
        val tappedNest = state.ecosystem.nests.find { it.uid == uid }
        val result = EcosystemEngine.onTapNest(state.ecosystem, uid)
        if (!result.handled) return
        val addedFallenHive = if (tappedNest?.kind == TreeNestKind.BEEHIVE) {
            val dir = if (tappedNest.normX >= TREE_CENTER_X) 1f else -1f
            listOf(
                FallenBeehive(
                    uid = nextUid(),
                    normX = tappedNest.normX,
                    normY = tappedNest.normY,
                    vx = dir * (0.08f + Random.nextFloat() * 0.04f),
                    vy = 0.08f,
                    hiveLevel = tappedNest.level,
                    scaleMultiplier = EcosystemEngine.beehiveVisualScale(tappedNest),
                ),
            )
        } else {
            emptyList()
        }
        audioManager.playSparkle()
        result.speechText?.let { audioManager.speak(it) }
        _uiState.update {
            it.copy(
                ecosystem = result.state,
                fallenBeehives = (it.fallenBeehives + addedFallenHive).takeLast(4),
            )
        }
    }

    fun onTapRewardSparrow() {
        val state = _uiState.value
        val result = EcosystemEngine.onTapSparrow(state.ecosystem)
        if (!result.handled) return
        val addedSeeds = result.spawnedRewardSeedAt?.let { (sx, sy) ->
            val counts = laneCountsOf(state.droppedTokens, state.droppedSeeds)
            val obstacles = buildMeadowObstacles(state)
            val targetLane = MeadowLanePlacer.pickBalancedLane(counts, sx, state.treeStage, obstacles = obstacles, cameraZoom = state.cameraZoom, aspectRatio = state.viewportAspectRatio)
            val safeX = MeadowLanePlacer.resolveSafeX(sx, targetLane, state.treeStage, emptyList(), obstacles = obstacles, cameraZoom = state.cameraZoom, aspectRatio = state.viewportAspectRatio)
            listOf(
                buildRolledDroppedSeed(
                    isTreeDead = state.isTreeDead,
                    x = safeX,
                    y = sy,
                    vx = (Random.nextFloat() - 0.5f) * 0.08f,
                    vy = 0.16f,
                    lane = targetLane,
                ),
            )
        }.orEmpty()
        audioManager.playSparkle()
        val dropped = addedSeeds.firstOrNull()
        val sparrowSpeech = if (!state.isTreeDead && dropped != null) {
            when {
                dropped.plantSeedType != null -> "Chim sẻ tặng bé ${dropped.plantSeedType.titleVi}! Chạm để nhặt vào rương nhé!"
                dropped.kind == SeedKind.LETTER_SEED -> "Chim sẻ thả hạt giống bí mật! Bé chạm vào hạt giống để nhận chữ cái ngẫu nhiên nhé!"
                else -> "Chim sẻ tặng bé ${dropped.kind.titleVi}! Chạm vào hạt giống nhé!"
            }
        } else {
            result.speechText
        }
        sparrowSpeech?.let { audioManager.speak(it) }
        _uiState.update {
            it.copy(
                ecosystem = result.state,
                droppedSeeds = it.droppedSeeds + addedSeeds,
            )
        }
    }

    private fun spawnMushroomSporeBurst(
        normX: Float,
        normY: Float,
        count: Int = 4,
    ): List<MushroomSporeParticle> = (0 until count).map { idx ->
        val spread = (idx - (count - 1) * 0.5f) * 0.018f + (Random.nextFloat() - 0.5f) * 0.012f
        val maxLife = 0.46f + Random.nextFloat() * 0.20f
        MushroomSporeParticle(
            uid = nextUid(),
            normX = normX + spread,
            normY = normY - 0.008f - Random.nextFloat() * 0.012f,
            vx = spread * 1.15f,
            vy = -(0.075f + Random.nextFloat() * 0.055f),
            lifeSec = maxLife,
            maxLifeSec = maxLife,
            sizeDp = 3.4f + Random.nextFloat() * 1.8f,
            phaseOffset = Random.nextFloat() * 6.28f,
        )
    }

    /**
     * Triggered when the child directly taps a trunk mushroom shelf:
     * - Plays a gentle pop sound, squashes & springs the mushroom cap, and emits 3–4 glowing spores.
     * - If a frog is perched on this shelf, gives the frog a playful in-place spring bounce.
     * - If the reward sparrow is resting on this shelf, startles it gracefully into flight.
     */
    fun onTapMushroomPlatform(platformId: String) {
        val state = _uiState.value
        if (state.phase != WorldPhase.ACTIVE_WORLD ||
            state.isTreeDead ||
            state.isTreeHiddenForRebirth ||
            state.isRebirthingTree ||
            state.cameraNav.isInputLocked ||
            state.treeCameraView == TreeCameraView.PANORAMA_OVERVIEW
        ) {
            return
        }
        val platforms = TreeGeometryHelper.treeMushroomPlatforms(
            treeLevel = state.treeLevel,
            aspectRatio = state.viewportAspectRatio,
            cameraZoom = state.cameraZoom,
            plantedTiers = state.plantedMushroomTiers,
            growthByTier = state.mushroomGrowthByTier,
        )
        val platform = platforms.firstOrNull { it.id == platformId } ?: return
        val spores = spawnMushroomSporeBurst(platform.worldNormX, platform.worldNormY, count = 4)

        audioManager.playPop()

        val sparrowOnPlatform = state.ecosystem.sparrow?.takeIf {
            it.perchedMushroomId == platformId && it.phase == SparrowPhase.PERCHED
        }
        if (sparrowOnPlatform != null) {
            onTapRewardSparrow()
        }

        _uiState.update { s ->
            val updatedFrogs = s.activeFrogs.map { f ->
                if (f.perchedMushroomId == platformId && !f.isHopping && !f.isDragging) {
                    f.copy(mushroomBounceSec = 0.36f)
                } else {
                    f
                }
            }
            s.copy(
                activeFrogs = updatedFrogs,
                mushroomBounceById = s.mushroomBounceById + (platformId to 0.001f),
                mushroomSporeParticles = (s.mushroomSporeParticles + spores).takeLast(32),
            )
        }
    }

    // Requirement #5 & #6: Tapping a wild frog 3x within 4s triggers Angry Duel; tamed frogs stay friendly helpers!
    fun onTapFrog(frogUid: Long) {
        val state = _uiState.value
        val frog = state.activeFrogs.find { it.uid == frogUid } ?: return
        if (frog.isLeaving) return
        if (frog.isTamed) {
            audioManager.playFrogCroak(isLarge = frog.isLarge)
            _uiState.update { s ->
                val targetFrog = s.activeFrogs.find { it.uid == frogUid } ?: return@update s
                val otherFrogs = s.activeFrogs.filter { it.uid != frogUid }
                val tapOtherAnimals = MeadowAnimalSeparator.buildAnimalOccupancies(
                    frogs = emptyList(),
                    ecosystemCreatures = s.ecosystem.creatures,
                    wildSquirrel = s.wildSquirrel,
                    tamedSquirrel = s.tamedSquirrel,
                    sparrow = s.ecosystem.sparrow,
                    companions = s.companions,
                    aspectRatio = s.viewportAspectRatio,
                )
                val hopped = FrogMotionEngine.launchRandomHop(
                    frog = targetFrog.copy(
                        targetBugUid = null,
                        chaseBugUid = null,
                        chaseTargetX = null,
                        chaseTargetY = null,
                        chaseElapsedSec = 0f,
                        isPreparingAim = false,
                        preAimRemainingSec = 0f,
                        isDragging = false,
                    ),
                    stage = s.treeStage,
                    random = Random.Default,
                    otherFrogs = otherFrogs,
                    cameraZoom = s.cameraZoom,
                    otherAnimals = tapOtherAnimals,
                    aspectRatio = s.viewportAspectRatio,
                )
                s.copy(
                    activeFrogs = s.activeFrogs.map { if (it.uid == frogUid) hopped else it },
                    activeBugs = s.activeBugs.map { b ->
                        if (b.lockedByFrogUid == frogUid) b.copy(lockedByFrogUid = null) else b
                    },
                )
            }
            if (frog.isLarge) {
                audioManager.speak("Ộp ộp! Ếch cụ nhảy sang chỗ khác bắt bọ tiếp nào!")
            } else {
                audioManager.speak(
                    "Ếch con nhảy vui quá! Đã ăn ${frog.bugsEaten} trên ${AnimalEvolutionCatalog.FROG_BUGS_TO_EVOLVE} chú bọ rồi!",
                )
            }
            return
        }
        // Variant 1: Yellow Tree Frog (Nhái vàng) — NO minigame; only leaves when the tree is shaken!
        if (frog.variant == FrogVariant.YELLOW_TREE) {
            audioManager.playFrogCroak(isLarge = false)
            if (frog.yellowTreePhase == YellowTreeFrogPhase.HIDING_BEHIND_ROOT) {
                audioManager.speak("Úi! Bé phát hiện Nhái vàng trốn sau gốc cây rồi, bạn ấy nhảy đi mất tiêu!")
                _uiState.update { s ->
                    s.copy(
                        activeFrogs = s.activeFrogs.map { f ->
                            if (f.uid == frogUid) {
                                FrogVariantRules.dislodgeYellowTreeFrogOnShake(f)
                            } else {
                                f
                            }
                        },
                    )
                }
            } else {
                audioManager.speak("Nhái vàng thích đậu trên nấm và trốn trong tán lá! Bé lắc cây để bạn ấy nhảy xuống nhé!")
                _uiState.update { s ->
                    val platforms = TreeGeometryHelper.treeMushroomPlatforms(
                        treeLevel = s.treeLevel,
                        aspectRatio = s.viewportAspectRatio,
                        cameraZoom = s.cameraZoom,
                        bounceById = s.mushroomBounceById,
                        plantedTiers = s.plantedMushroomTiers,
                        growthByTier = s.mushroomGrowthByTier,
                    )
                    s.copy(
                        activeFrogs = s.activeFrogs.map { f ->
                            if (f.uid == frogUid && !f.isHopping) {
                                val nextSide = -f.yellowCanopySide
                                val otherMush = platforms.firstOrNull { it.id != f.perchedMushroomId }
                                if (f.yellowTreePhase == YellowTreeFrogPhase.PEEKING_IN_CANOPY ||
                                    f.yellowTreePhase == YellowTreeFrogPhase.ON_TREETOP
                                ) {
                                    FrogVariantRules.launchYellowHopIntoCanopy(
                                        frog = f,
                                        stage = s.treeStage,
                                        treeLevel = s.treeLevel,
                                        sideSign = nextSide,
                                        aspectRatio = s.viewportAspectRatio,
                                    )
                                } else if (otherMush != null) {
                                    FrogMotionEngine.launchHopToMushroom(f, otherMush, s.viewportAspectRatio)
                                } else {
                                    FrogVariantRules.launchYellowHopToTreetop(
                                        frog = f,
                                        stage = s.treeStage,
                                        treeLevel = s.treeLevel,
                                        aspectRatio = s.viewportAspectRatio,
                                    )
                                }
                            } else {
                                f
                            }
                        },
                    )
                }
            }
            return
        }

        // Variant 2: Purple Giant Toad (Cóc đại tím) — tapping 2 times provokes it into meadow rampage + center tongue lashes!
        if (frog.variant == FrogVariant.PURPLE_GIANT_TOAD) {
            val newTaps = frog.tapCount + 1
            audioManager.playFrogCroak(isLarge = true)
            val triggerRampage = !frog.isToadRampaging && newTaps >= FrogVariantRules.PURPLE_TOAD_PROVOKE_TAPS
            if (triggerRampage) {
                audioManager.playWarningTing()
                audioManager.speak("Ối! Cóc đại tím nổi giận rồi! Nó đang nhảy khắp thảm cỏ săn mồi và phóng lưỡi đấy! Dùng rắn, hổ, đại bàng hoặc làm rơi tổ ong để đuổi nó đi nhé!")
            } else if (!frog.isToadRampaging) {
                audioManager.speak("Cóc đại tím hung dữ lắm! Chạm thêm một cái nữa là nó nổi giận nhảy khắp nơi đấy!")
            }
            _uiState.update { s ->
                s.copy(
                    activeFrogs = s.activeFrogs.map { f ->
                        if (f.uid == frogUid) {
                            if (triggerRampage) {
                                f.copy(
                                    tapCount = newTaps,
                                    tapResetCooldownSec = 4f,
                                    isToadRampaging = true,
                                    isAngry = false,
                                    hopCooldownSec = if (f.isHopping) f.hopCooldownSec else 0.18f,
                                    toadPredationCooldownSec = 0.75f,
                                    toadCenterLashCooldownSec = 1.25f,
                                )
                            } else if (f.isToadRampaging) {
                                f.copy(
                                    tapCount = newTaps,
                                    tapResetCooldownSec = 4f,
                                    hopCooldownSec = if (f.isHopping) f.hopCooldownSec else 0.12f,
                                )
                            } else {
                                f.copy(
                                    tapCount = newTaps,
                                    tapResetCooldownSec = 4f,
                                )
                            }
                        } else {
                            f
                        }
                    },
                )
            }
            return
        }

        val tuning = state.parentMode.tuning
        val wasDuelActive = FrogDuelRules.isDuelActive(state.activeFrogs)
        val isRedMad = frog.variant == FrogVariant.RED_MAD
        val newTaps = frog.tapCount + 1
        val neededTaps = if (isRedMad) FrogVariantRules.RED_MAD_PROVOKE_TAPS else 3
        val triggerAngry = !frog.isAngry && newTaps >= neededTaps && !state.squirrelDuel.isActive
        val angryDurationSec = if (triggerAngry) {
            if (isRedMad) 20f else Random.nextFloat() * 10f + 20f
        } else {
            frog.angryRemainingSec
        }

        audioManager.playFrogCroak(isLarge = frog.isLarge)
        if (triggerAngry) {
            if (isRedMad) {
                audioManager.speak("Tăng tốc ăn bọ! Bé hãy đập thật nhanh tất cả các chú bọ trước Ếch điên màu đỏ nhé!")
            } else if (tuning.frogDuelFakeDecoyBees) {
                audioManager.speak("Ộp ộp! Ếch nổi giận thi đấu rồi! Bé chỉ đập chú bọ ếch đang nhắm tới và cẩn thận Ong giả trừ điểm nhé!")
            } else {
                audioManager.speak("Ộp ộp! Ếch nổi giận thi đấu rồi! Bé chỉ được đập chú bọ mà ếch đang nhắm tới nhé!")
            }
        }

        _uiState.update { s ->
            val duelViewportOnStart = if (triggerAngry) {
                FrogDuelCameraViewport.forState(
                    isDuelActive = true,
                    treeLevel = s.treeLevel,
                    cameraZoom = s.cameraZoom,
                )
            } else {
                null
            }
            val duelBounds = BugFlightEngine.flightBoundsFor(
                treeLevel = s.treeLevel,
                treeStage = s.treeStage,
                duelViewport = duelViewportOnStart,
            )
            val updatedFrogs = s.activeFrogs.map { f ->
                if (f.uid == frogUid) {
                    if (triggerAngry) {
                        val clampedX = if (duelViewportOnStart != null) {
                            f.normX.safeCoerceIn(duelViewportOnStart.frogXRange)
                        } else {
                            f.normX
                        }
                        f.copy(
                            normX = clampedX,
                            hopTargetX = clampedX,
                            perchedMushroomId = null,
                            targetMushroomId = null,
                            hopStartNormY = null,
                            hopTargetNormY = null,
                            mushroomBounceSec = 0f,
                            tapCount = newTaps,
                            tapResetCooldownSec = 4f,
                            isAngry = true,
                            angryRemainingSec = angryDurationSec,
                            targetBugUid = null,
                            chaseBugUid = null,
                            chaseTargetX = null,
                            chaseTargetY = null,
                            chaseElapsedSec = 0f,
                            isPreparingAim = false,
                            preAimRemainingSec = 0f,
                            hopCooldownSec = if (f.isHopping) f.hopCooldownSec else 0.22f,
                            nextHuntCooldownSec = if (isRedMad) 0.55f else 1.4f,
                        )
                    } else {
                        f.copy(
                            tapCount = newTaps,
                            tapResetCooldownSec = 4f,
                        )
                    }
                } else {
                    f
                }
            }
            val bugsAfterPerchFlush = if (triggerAngry) {
                s.activeBugs.map { b ->
                    val unlocked = if (b.lockedByFrogUid == frogUid) b.copy(lockedByFrogUid = null) else b
                    val unperched = if (unlocked.isPerchedOnTree || unlocked.isApproachingPerch) {
                        BugFlightEngine.launchFromPerch(unlocked)
                    } else {
                        unlocked
                    }
                    BugFlightEngine.retargetBugIntoBounds(unperched, duelBounds)
                }
            } else {
                s.activeBugs
            }
            val currentWaveBugs = bugsAfterPerchFlush.count { it.isWaveBug }
            val catchableWaveBugs = bugsAfterPerchFlush.count {
                it.isWaveBug && it.species != SpeciesId.HONEY_BEE
            }
            val slotsFree = (FrogDuelRules.MAX_ACTIVE_BUGS_ON_SCREEN - bugsAfterPerchFlush.size).coerceAtLeast(0)
            val desiredWaveCount = if (isRedMad) 8 else 5
            val desiredCatchableCount = if (isRedMad) 7 else 4
            val addedDuelBugs = if (triggerAngry && (currentWaveBugs < desiredWaveCount || catchableWaveBugs < desiredCatchableCount) && slotsFree > 0) {
                val needed = maxOf(desiredWaveCount - currentWaveBugs, desiredCatchableCount - catchableWaveBugs).coerceAtLeast(1)
                buildWaveBugs(
                    stage = s.treeStage,
                    treeLevel = s.treeLevel,
                    dayNight = s.dayNightProgress,
                    weather = s.weatherProgress,
                    maxAllowed = minOf(needed, slotsFree),
                    existingBugs = bugsAfterPerchFlush,
                    groundTokens = s.droppedTokens,
                    flightBounds = duelBounds,
                    duelMode = true,
                )
            } else {
                emptyList()
            }
            val decoyBees = if (triggerAngry && tuning.frogDuelFakeDecoyBees) {
                val existingDecoys = bugsAfterPerchFlush.count { it.isFakeDecoyBee }
                val decoyBudget = (2 - existingDecoys)
                    .coerceAtMost((FrogDuelRules.MAX_ACTIVE_BUGS_ON_SCREEN - bugsAfterPerchFlush.size - addedDuelBugs.size).coerceAtLeast(0))
                (0 until decoyBudget).map { idx ->
                    BugFlightEngine.createFlyingBug(
                        uid = nextUid(),
                        species = SpeciesId.HONEY_BEE,
                        assignedNumber = 0,
                        isWaveBug = false,
                        depthLayer = if (idx == 0) BugDepthLayer.NEAR else BugDepthLayer.MID,
                        spawnDelaySec = idx * 0.4f,
                        isFakeDecoyBee = true,
                        flightBounds = duelBounds,
                    )
                }
            } else {
                emptyList()
            }
            s.copy(
                activeFrogs = updatedFrogs,
                activeBugs = FrogDuelRules.capBugsOnScreen(bugsAfterPerchFlush + addedDuelBugs + decoyBees),
                frogsRemainingSec = if (triggerAngry) maxOf(s.frogsRemainingSec, angryDurationSec + 2f) else s.frogsRemainingSec,
                frogWavePlayerScore = if (triggerAngry && !wasDuelActive) 0 else s.frogWavePlayerScore,
                frogWaveFrogScore = if (triggerAngry && !wasDuelActive) 0 else s.frogWaveFrogScore,
                treeCameraView = if (triggerAngry) TreeCameraView.LOWER_ROOT else s.treeCameraView,
                previousTreeCameraView = if (triggerAngry) TreeCameraView.LOWER_ROOT else s.previousTreeCameraView,
            )
        }
    }

    // Drag & Drop Tamed Frog across the meadow just like letters/numbers
    fun startDraggingFrog(uid: Long) {
        _uiState.update { s ->
            val target = s.activeFrogs.find { it.uid == uid } ?: return@update s
            if (!target.isTamed || target.isLeaving) return@update s
            s.copy(
                activeFrogs = s.activeFrogs.map { f ->
                    if (f.uid == uid) {
                        f.copy(
                            isDragging = true,
                            isHopping = false,
                            isPreparingAim = false,
                            preAimRemainingSec = 0f,
                            targetBugUid = null,
                            chaseBugUid = null,
                            chaseTargetX = null,
                            chaseTargetY = null,
                            chaseElapsedSec = 0f,
                            perchedMushroomId = null,
                            targetMushroomId = null,
                            hopStartNormY = null,
                            hopTargetNormY = null,
                            mushroomPerchRemainingSec = 0f,
                            mushroomBounceSec = 0f,
                        )
                    } else {
                        f
                    }
                },
                activeBugs = s.activeBugs.map { b ->
                    if (b.lockedByFrogUid == uid) b.copy(lockedByFrogUid = null) else b
                },
            )
        }
    }

    fun moveDraggingFrog(uid: Long, deltaNormX: Float, deltaNormY: Float) {
        _uiState.update { s ->
            val panY = TreeGeometryHelper.targetCameraPanY(s.treeCameraView, s.treeLevel)
            val minWorldY = TreeGeometryHelper.screenToWorldNormY(0.14f, panY)
            val maxWorldY = TreeGeometryHelper.screenToWorldNormY(0.92f, panY)
            s.copy(
                activeFrogs = s.activeFrogs.map { f ->
                    if (f.uid == uid && f.isDragging) {
                        val nextX = (f.normX + deltaNormX).coerceIn(0.08f, 0.92f)
                        val nextY = (f.normY + deltaNormY).safeCoerceIn(minWorldY, maxWorldY)
                        f.copy(
                            normX = nextX,
                            normY = nextY,
                            facingRight = when {
                                deltaNormX > 0.002f -> true
                                deltaNormX < -0.002f -> false
                                else -> f.facingRight
                            },
                        )
                    } else {
                        f
                    }
                },
            )
        }
    }

    fun endDraggingFrog(uid: Long) {
        val state = _uiState.value
        val frog = state.activeFrogs.find { it.uid == uid } ?: return
        if (!frog.isDragging) return
        val placement = EagleHunterEngine.resolveFrogDropPlacement(
            normX = frog.normX,
            normY = frog.normY,
        )
        if (placement.isAtTreeBase) {
            audioManager.playSparkle()
            if (state.worldEagle.activeEagle != null) {
                audioManager.speak("Bạn ếch đã trốn an toàn dưới gốc cây rồi!")
            }
        } else {
            audioManager.playBoing(1)
        }
        _uiState.update { s ->
            s.copy(
                activeFrogs = s.activeFrogs.map { f ->
                    if (f.uid == uid) {
                        f.copy(
                            normX = placement.normX,
                            normY = placement.normY,
                            depthLane = placement.lane,
                            hopStartLane = placement.lane,
                            isDragging = false,
                            isHopping = false,
                            hopProgress = 0f,
                            perchedMushroomId = null,
                            targetMushroomId = null,
                            hopStartNormY = null,
                            hopTargetNormY = null,
                            mushroomBounceSec = 0f,
                            hopCooldownSec = if (placement.isAtTreeBase) {
                                EagleHunterEngine.TREE_BASE_FROGS_HOLD_SEC
                            } else {
                                FrogMotionEngine.CALM_HOP_INTERVAL_SEC
                            },
                        )
                    } else {
                        f
                    }
                },
            )
        }
    }

    // Drag & Drop 10-Bug Number Bag Reward directly into Knowledge Tree
    fun startDraggingBag(uid: Long) {
        _uiState.update { s ->
            s.copy(
                numberBags = s.numberBags.map {
                    if (it.uid == uid) it.copy(isDragging = true, isSettled = false, vy = 0f) else it
                },
            )
        }
    }

    fun moveDraggingBag(uid: Long, deltaNormX: Float, deltaNormY: Float) {
        _uiState.update { s ->
            s.copy(
                numberBags = s.numberBags.map {
                    if (it.uid == uid) {
                        it.copy(
                            normX = (it.normX + deltaNormX).coerceIn(0.08f, 0.92f),
                            normY = (it.normY + deltaNormY).coerceIn(0.16f, 0.90f),
                        )
                    } else {
                        it
                    }
                },
            )
        }
    }

    fun endDraggingBag(uid: Long) {
        val state = _uiState.value
        val bag = state.numberBags.find { it.uid == uid } ?: return
        val mouthY = TreeGeometryHelper.treeMouthYNorm(state.treeStage, state.treeLevel)
        val nearTree = hypot((bag.normX - TREE_CENTER_X) * state.viewportAspectRatio, bag.normY - mouthY) < 0.24f

        if (nearTree && !state.isTreeDead) {
            audioManager.playSuckInAndGulp()
            audioManager.playCelebrate()
            val xpGain = FrogDuelRules.numberBagXpReward(
                bugsEquivalent = bag.bugsEquivalent,
                hasGrowthBoost = state.growthBoostSec > 0f,
            )
            val oldStage = state.treeStage
            val newStage = KnowledgeCatalog.treeStageForXp(state.xp + xpGain)
            val evolved = newStage != oldStage

            audioManager.speak(
                if (evolved) {
                    "Tuyệt vời! Túi Số giúp cây lớn thành ${newStage.titleVi}!"
                } else {
                    "Tuyệt vời! Cây Tri Thức hấp thụ Túi Số bằng 10 chú bọ!"
                },
            )

            var bagVineGrowthToSave: Float? = null
            _uiState.update { s ->
                val newLevel = TreeGeometryHelper.levelForXp(s.xp + xpGain)
                val leveledUp = newLevel > s.treeLevel
                val healedEco = if (leveledUp) {
                    EcosystemEngine.onTreeLevelChanged(s.ecosystem, newLevel)
                } else {
                    EcosystemEngine.healFromFeeding(s.ecosystem)
                }
                val healedLeaves = (s.leafCount + 5).coerceAtMost(newStage.maxLeaves)
                val nextVineGrowth = if (s.isVinePlanted && s.vineGrowthProgress < 1f) {
                    (s.vineGrowthProgress + 0.16f).coerceAtMost(1f).also { bagVineGrowthToSave = it }
                } else {
                    s.vineGrowthProgress
                }
                val nextVineWiggle = if (s.isVinePlanted && s.vineGrowthProgress < 1f) {
                    maxOf(s.vineWiggleSec, 0.7f)
                } else {
                    s.vineWiggleSec
                }
                s.copy(
                    numberBags = s.numberBags.filterNot { it.uid == uid },
                    ecosystem = healedEco,
                    hiddenHealth = healedEco.hiddenHealth,
                    tamedSquirrel = if (leveledUp) {
                        SquirrelEngine.clampTamedCooldownForLevel(s.tamedSquirrel, newLevel)
                    } else {
                        s.tamedSquirrel
                    },
                    treeBounceTrigger = s.treeBounceTrigger + 1,
                    leafCount = if (evolved) newStage.maxLeaves else healedLeaves,
                    growthBoostSec = (s.growthBoostSec + 20f).coerceAtMost(60f),
                    meadowRecoveryBoostSec = maxOf(s.meadowRecoveryBoostSec, 6.5f),
                    vineGrowthProgress = nextVineGrowth,
                    vineWiggleSec = nextVineWiggle,
                    confettiBurstKey = s.confettiBurstKey + 2,
                )
            }
            bagVineGrowthToSave?.let { lastPersistedVineGrowth = it }
            viewModelScope.launch {
                repository.saveWorldUpdate(
                    xpDelta = xpGain,
                    setVineGrowthProgress = bagVineGrowthToSave,
                )
            }
            return
        }

        if (nearTree && state.isTreeDead) {
            audioManager.playBoing(0)
            audioManager.speak("Cây đang héo rồi! Bé hãy gieo hạt giống trồng lại cây trước nhé!")
        }

        _uiState.update { s ->
            s.copy(
                numberBags = s.numberBags.map {
                    if (it.uid == uid) {
                        it.copy(
                            isDragging = false,
                            isSettled = false,
                            normY = it.normY.coerceAtMost(it.depthLane.groundY),
                            vy = 0f,
                        )
                    } else {
                        it
                    }
                },
            )
        }
    }

    fun onTapBag(uid: Long) {
        _uiState.value.numberBags.find { it.uid == uid } ?: return
        audioManager.playSparkle()
        audioManager.speak("Túi Số tương đương 10 chú bọ! Bé kéo túi vào Cây Tri Thức nhé!")
    }

    // Drag & Drop Numbers/Letters into Knowledge Tree
    fun startDraggingToken(uid: Long) {
        onUserMeadowInteraction()
        _uiState.update { s ->
            s.copy(
                droppedTokens = s.droppedTokens.map {
                    if (it.uid == uid && !it.isAutoFeedingToTree) {
                        it.copy(
                            isDragging = true,
                            isSettled = false,
                            isBlownByWind = false,
                            vx = 0f,
                            vy = 0f,
                            gentleShakeSec = 0f,
                        )
                    } else {
                        it
                    }
                },
            )
        }
    }

    fun moveDraggingToken(uid: Long, deltaNormX: Float, deltaNormY: Float) {
        onUserMeadowInteraction()
        _uiState.update { s ->
            s.copy(
                droppedTokens = s.droppedTokens.map {
                    if (it.uid == uid && !it.isAutoFeedingToTree) {
                        it.copy(
                            normX = (it.normX + deltaNormX).coerceIn(0.06f, 0.94f),
                            normY = (it.normY + deltaNormY).coerceIn(0.14f, 0.90f),
                        )
                    } else {
                        it
                    }
                },
            )
        }
    }

    fun endDraggingToken(uid: Long) {
        val state = _uiState.value
        val token = state.droppedTokens.find { it.uid == uid } ?: return
        if (token.isAutoFeedingToTree) return

        val tuning = state.parentMode.tuning
        val mouthY = TreeGeometryHelper.treeMouthYNorm(state.treeStage, state.treeLevel)
        val nearTree = hypot((token.normX - TREE_CENTER_X) * state.viewportAspectRatio, token.normY - mouthY) < tuning.treeMouthDropRadius

        if (nearTree && !state.isTreeDead) {
            if (!token.isNumber) {
                audioManager.playSuckInAndGulp()
                var letterVineGrowthToSave: Float? = null
                _uiState.update {
                    val healedEco = EcosystemEngine.healFromFeeding(it.ecosystem)
                    val nextVineGrowth = if (it.isVinePlanted && it.vineGrowthProgress < 1f) {
                        (it.vineGrowthProgress + 0.16f).coerceAtMost(1f).also { g -> letterVineGrowthToSave = g }
                    } else {
                        it.vineGrowthProgress
                    }
                    val nextVineWiggle = if (it.isVinePlanted && it.vineGrowthProgress < 1f) {
                        maxOf(it.vineWiggleSec, 0.7f)
                    } else {
                        it.vineWiggleSec
                    }
                    it.copy(
                        droppedTokens = it.droppedTokens.filterNot { t -> t.uid == uid },
                        ecosystem = healedEco,
                        hiddenHealth = healedEco.hiddenHealth,
                        treeBounceTrigger = it.treeBounceTrigger + 1,
                        meadowRecoveryBoostSec = maxOf(it.meadowRecoveryBoostSec, 6.5f),
                        vineGrowthProgress = nextVineGrowth,
                        vineWiggleSec = nextVineWiggle,
                        confettiBurstKey = it.confettiBurstKey + 1,
                    )
                }
                letterVineGrowthToSave?.let { g ->
                    lastPersistedVineGrowth = g
                    viewModelScope.launch {
                        repository.saveWorldUpdate(setVineGrowthProgress = g)
                    }
                }
                onCollectLetter(token.letterChar, sourceSpeech = "Cây hấp thụ ${KnowledgeCatalog.letterSpokenName(token.letterChar)}!")
                return
            }

            // Rule-aware validation (ASCENDING / DESCENDING / EVEN_ONLY / ODD_ONLY)
            val groundNumbers = state.droppedTokens.filter { it.isNumber && !it.isAutoFeedingToTree }
            val feedCheck = NumberWavePlanner.evaluateTreeFeed(
                tokenValue = token.numberValue,
                groundNumberValues = groundNumbers.map { it.numberValue },
                feedRule = state.currentFeedRule,
            )

            if (feedCheck.accepted) {
                acceptValidNumberFeed(token)
                return
            } else if (tuning.softRejectWrongNumber) {
                val (nextStoneState, launchedStoneMinigame) = evaluateWrongNumberForStoneMinigame(
                    state = state,
                    expectedNumber = feedCheck.expectedValue,
                )
                val dir = if (token.normX >= TREE_CENTER_X) 1f else -1f
                val softLane = if (token.depthLane in tuning.allowedNumberLanes()) {
                    token.depthLane
                } else {
                    DepthLane.FOREGROUND
                }
                if (launchedStoneMinigame) {
                    audioManager.playStoneActivationChime()
                    val safeSettleX = MeadowLanePlacer.resolveSafeX(
                        rawX = (TREE_CENTER_X + dir * 0.16f).coerceIn(0.22f, 0.78f),
                        lane = softLane,
                        stage = state.treeStage,
                        existingXInSameLane = state.droppedTokens.filter { it.uid != uid && it.depthLane == softLane }.map { it.normX },
                        obstacles = buildMeadowObstacles(state),
                        cameraZoom = state.cameraZoom,
                        aspectRatio = state.viewportAspectRatio,
                        tokenScale = tuning.numberTokenScaleMultiplier,
                    )
                    _uiState.update { s ->
                        s.copy(
                            stoneSnail = nextStoneState,
                            droppedTokens = s.droppedTokens.map { t ->
                                if (t.uid == uid) {
                                    t.copy(
                                        isDragging = false,
                                        isAutoFeedingToTree = false,
                                        isAutoFeedRejecting = false,
                                        feedProgress = 0f,
                                        isSettled = true,
                                        normX = safeSettleX,
                                        normY = softLane.groundY,
                                        vx = 0f,
                                        vy = 0f,
                                        depthLane = softLane,
                                        gentleShakeSec = 0f,
                                        rejectedUntilMs = 0L,
                                    )
                                } else {
                                    t
                                }
                            },
                        )
                    }
                    return
                }
                // GENTLE mode: tree playfully pushes the wrong number bouncing back out onto the grass & highlights the smallest!
                audioManager.playBoing(0)
                audioManager.speak("Tìm số bé hơn nhé!")
                val expectedSmallest = feedCheck.expectedValue
                _uiState.update { s ->
                    s.copy(
                        stoneSnail = nextStoneState,
                        treeBounceTrigger = s.treeBounceTrigger + 1,
                        treeHalfSuckPhase = 1.0f,
                        droppedTokens = s.droppedTokens.map { t ->
                            when {
                                t.uid == uid -> t.copy(
                                    isDragging = false,
                                    isAutoFeedingToTree = false,
                                    isAutoFeedRejecting = false,
                                    feedProgress = 0f,
                                    isSettled = false,
                                    normX = (TREE_CENTER_X + dir * 0.06f).safeCoerceIn(
                                        MeadowLanePlacer.minXForLane(softLane),
                                        MeadowLanePlacer.maxXForLane(softLane),
                                    ),
                                    normY = (mouthY + 0.02f).coerceAtMost(softLane.groundY - 0.04f),
                                    vx = dir * (0.28f + Random.nextFloat() * 0.08f),
                                    vy = -0.32f,
                                    bounceCount = 0,
                                    depthLane = softLane,
                                    tiltZDeg = dir * (16f + Random.nextFloat() * 14f),
                                    gentleShakeSec = GentleTokenFlight.WRONG_SHAKE_DURATION_SEC,
                                    rejectedUntilMs = 0L,
                                )
                                t.isNumber && !t.isAutoFeedingToTree && expectedSmallest != null && t.numberValue == expectedSmallest -> {
                                    t.copy(gentlePulseSec = GentleTokenFlight.SMALLEST_PULSE_DURATION_SEC)
                                }
                                else -> t
                            }
                        },
                    )
                }
                return
            } else {
                val (nextStoneState, launchedStoneMinigame) = evaluateWrongNumberForStoneMinigame(
                    state = state,
                    expectedNumber = feedCheck.expectedValue,
                )
                val dir = if (Random.nextBoolean()) 1f else -1f
                val rejectLane = if (Random.nextBoolean()) DepthLane.FOREGROUND else DepthLane.TREE_LEVEL
                if (launchedStoneMinigame) {
                    audioManager.playStoneActivationChime()
                    val safeSettleX = MeadowLanePlacer.resolveSafeX(
                        rawX = (TREE_CENTER_X + dir * 0.16f).coerceIn(0.22f, 0.78f),
                        lane = rejectLane,
                        stage = state.treeStage,
                        existingXInSameLane = state.droppedTokens.filter { it.uid != uid && it.depthLane == rejectLane }.map { it.normX },
                        obstacles = buildMeadowObstacles(state),
                        cameraZoom = state.cameraZoom,
                        aspectRatio = state.viewportAspectRatio,
                        tokenScale = tuning.numberTokenScaleMultiplier,
                    )
                    _uiState.update { s ->
                        s.copy(
                            stoneSnail = nextStoneState,
                            droppedTokens = s.droppedTokens.map { t ->
                                if (t.uid == uid) {
                                    t.copy(
                                        isDragging = false,
                                        isSettled = true,
                                        normX = safeSettleX,
                                        normY = rejectLane.groundY,
                                        vx = 0f,
                                        vy = 0f,
                                        depthLane = rejectLane,
                                        rejectedUntilMs = 0L,
                                    )
                                } else {
                                    t
                                }
                            },
                        )
                    }
                    return
                }
                // Half-absorb reject bounce onto a balanced non-occluded lane
                audioManager.playBoing(0)
                val expected = feedCheck.expectedValue
                val rejectSpeech = when (state.currentFeedRule) {
                    FeedRuleMode.DESCENDING -> if (expected != null) {
                        "Lần này tìm số lớn nhất trước nhé! Số $expected lớn hơn ${token.numberValue} đó!"
                    } else {
                        "Lần này tìm số lớn nhất trước nhé!"
                    }
                    FeedRuleMode.EVEN_ONLY -> if (feedCheck.isWrongParity) {
                        "Cây đang tìm Số Chẵn (2, 4, 6...) cơ! Số ${token.numberValue} là số lẻ rồi!"
                    } else {
                        "Tìm số chẵn nhỏ hơn trước nhé!"
                    }
                    FeedRuleMode.ODD_ONLY -> if (feedCheck.isWrongParity) {
                        "Cây đang tìm Số Lẻ (1, 3, 5...) cơ! Số ${token.numberValue} là số chẵn rồi!"
                    } else {
                        "Tìm số lẻ nhỏ hơn trước nhé!"
                    }
                    FeedRuleMode.ASCENDING -> if (expected != null) {
                        "Tìm số nhỏ hơn trước nhé! Số $expected nhỏ hơn ${token.numberValue} đó!"
                    } else {
                        "Tìm số nhỏ hơn trước nhé!"
                    }
                }
                audioManager.speak(rejectSpeech)
                _uiState.update { s ->
                    s.copy(
                        stoneSnail = nextStoneState,
                        treeHalfSuckPhase = 1.0f,
                        droppedTokens = s.droppedTokens.map { t ->
                            if (t.uid == uid) {
                                t.copy(
                                    isDragging = false,
                                    isSettled = false,
                                    normX = TREE_CENTER_X + dir * 0.08f,
                                    normY = mouthY + 0.04f,
                                    vx = dir * (0.20f + Random.nextFloat() * 0.08f),
                                    vy = -0.32f,
                                    bounceCount = 0,
                                    depthLane = rejectLane,
                                    tiltZDeg = MeadowLanePlacer.randomTiltZ(),
                                    rejectedUntilMs = System.currentTimeMillis() + 900L,
                                )
                            } else {
                                t
                            }
                        },
                    )
                }
                return
            }
        }

        // Released elsewhere -> assign nearest safe depth lane & let it settle smoothly at 30° on the grass (away from bottom HUD)
        val dropLane = MeadowLanePlacer.nearestLaneForY(
            normY = token.normY,
            normX = token.normX,
            stage = state.treeStage,
            cameraZoom = state.cameraZoom,
            aspectRatio = state.viewportAspectRatio,
            allowedLanes = if (token.isNumber) state.parentMode.tuning.allowedNumberLanes() else DepthLane.entries,
        )
        val alreadyNearGrass = token.normY >= dropLane.groundY - 0.04f
        val clampedY = token.normY.coerceAtMost(dropLane.groundY - 0.01f)
        val clampedX = token.normX.safeCoerceIn(
            MeadowLanePlacer.minXForLane(dropLane),
            MeadowLanePlacer.maxXForLane(dropLane),
        )
        _uiState.update { s ->
            s.copy(
                droppedTokens = s.droppedTokens.map {
                    if (it.uid == uid) {
                        it.copy(
                            isDragging = false,
                            isSettled = false,
                            bounceCount = if (alreadyNearGrass) 4 else 0,
                            vx = 0f,
                            vy = 0f,
                            normX = clampedX,
                            normY = clampedY,
                            depthLane = dropLane,
                            tiltZDeg = MeadowLanePlacer.randomTiltZ(),
                        )
                    } else {
                        it
                    }
                },
            )
        }
    }

    /**
     * Subtle canopy rustle on shake cycle 1 before reaching the full 2-cycle landscape up-down threshold:
     * gives tactile feedback that the phone registered the first beat without dropping letters/fruits.
     */
    private fun onDeviceShakeCyclePreview() {
        if (pauseState.isOverlayPaused) return
        val state = _uiState.value
        if (state.phase != WorldPhase.ACTIVE_WORLD ||
            state.isTreeDead ||
            state.cameraNav.isInputLocked ||
            state.cameraNav.currentScene != WorldScene.CENTRAL_MEADOW
        ) {
            return
        }
        _uiState.update {
            it.copy(treeLightRustleTrigger = it.treeLightRustleTrigger + 1)
        }
    }

    // Requirement #2 & #3: Shake dislodges perched/trunk critters, startles owl/chameleon/squirrel/frogs; over-shaking sheds leaves!
    fun onDeviceShake() {
        if (pauseState.isOverlayPaused) return
        val state = _uiState.value
        if (state.phase != WorldPhase.ACTIVE_WORLD ||
            state.isTreeDead ||
            state.cameraNav.isInputLocked ||
            state.cameraNav.currentScene != WorldScene.CENTRAL_MEADOW
        ) {
            return
        }

        onUserMeadowInteraction()
        audioManager.playRustle()
        val hadPerchedBugs = state.activeBugs.any { it.isPerchedOnTree || it.isApproachingPerch || it.onTreeTrunk }
        shakeHeat += 1f

        val dislodgedCritters = mutableListOf<Pair<SpeciesId, Pair<Float, Float>>>()
        state.activeBugs.forEach { bug ->
            if (bug.onTreeTrunk) {
                dislodgedCritters += bug.species to (bug.normX to bug.normY)
            }
        }
        state.ecosystem.creatures.forEach { creature ->
            if (creature.kind == EcosystemCreatureKind.INCHWORM &&
                (creature.behavior == CreatureBehaviorState.CLIMBING_TRUNK || creature.behavior == CreatureBehaviorState.ATTACKING_TREE)
            ) {
                dislodgedCritters += SpeciesId.CATERPILLAR to (creature.normX to creature.normY)
            }
        }

        val unperchedBugs = state.activeBugs.map { bug ->
            when {
                bug.isPerchedOnTree || bug.isApproachingPerch -> BugFlightEngine.launchFromPerch(bug)
                bug.onTreeTrunk -> {
                    val side = if (bug.normX >= TREE_CENTER_X) 1f else -1f
                    bug.copy(
                        onTreeTrunk = false,
                        isPerchedOnTree = false,
                        isApproachingPerch = false,
                        isScatteringAway = true,
                        facingRight = side > 0f,
                        vx = side * 0.24f,
                        vy = 0.08f,
                    )
                }
                else -> bug
            }
        }

        var dislodgedMushroomFrog = false
        var dislodgedYellowTreeFrog = false
        val updatedFrogs = state.activeFrogs.map { frog ->
            if (frog.variant == FrogVariant.YELLOW_TREE && !frog.isLeaving && !frog.isDragging) {
                val dislodged = FrogVariantRules.dislodgeYellowTreeFrogOnShake(frog)
                if (dislodged != frog) {
                    dislodgedYellowTreeFrog = true
                    dislodgedMushroomFrog = true
                }
                dislodged
            } else if (frog.perchedMushroomId != null && !frog.isDragging) {
                dislodgedMushroomFrog = true
                val side = if (frog.normX >= TREE_CENTER_X) 1f else -1f
                val targetX = (frog.normX + side * (0.07f + Random.nextFloat() * 0.05f)).coerceIn(0.14f, 0.86f)
                frog.copy(
                    perchedMushroomId = null,
                    targetMushroomId = null,
                    mushroomPerchRemainingSec = 0f,
                    isHopping = true,
                    hopStartLane = DepthLane.TREE_LEVEL,
                    depthLane = DepthLane.TREE_LEVEL,
                    hopStartX = frog.normX,
                    hopTargetX = targetX,
                    hopStartNormY = frog.normY,
                    hopTargetNormY = DepthLane.TREE_LEVEL.groundY,
                    hopProgress = 0f,
                    hopDurationSec = 0.44f,
                    hopPeakHeight = 0.05f,
                    facingRight = side > 0f,
                )
            } else {
                frog
            }
        }

        // Excessive shaking sheds leaves!
        val leavesLost = when {
            shakeHeat >= 2.8f -> 2
            !hadPerchedBugs && shakeHeat >= 1.6f -> 1
            else -> 0
        }

        val ar = state.viewportAspectRatio
        val canopyRx = TreeGeometryHelper.canopyRadiusXNorm(state.treeStage, state.treeLevel, ar)
        val canopyCy = TreeGeometryHelper.canopyCenterYNorm(state.treeStage, state.treeLevel)
        val canopyRy = TreeGeometryHelper.canopyRadiusYNorm(state.treeStage, state.treeLevel)
        val aspectScaleX = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT / ar.coerceIn(1.2f, 2.5f)

        val spawnedLeaves = (0 until leavesLost).map {
            FallingLeaf(
                uid = nextUid(),
                normX = (TREE_CENTER_X + (Random.nextFloat() * 2f - 1f) * canopyRx * 0.85f).coerceIn(0.10f, 0.90f),
                normY = (canopyCy + (Random.nextFloat() * 2f - 1f) * canopyRy * 0.55f)
                    .coerceAtMost(TreeGeometryHelper.TREE_GROUND_Y - 0.08f),
                vx = (Random.nextFloat() - 0.5f) * 0.24f * aspectScaleX,
                vy = 0.22f,
            )
        }

        val nextLeafCount = (state.leafCount - leavesLost).coerceAtLeast(1)
        val rawShakenEco = EcosystemEngine.onTreeShake(state.ecosystem)
        val shakenBeehives = rawShakenEco.nests.filter { it.kind == TreeNestKind.BEEHIVE }
        val shakenEco = if (shakenBeehives.isNotEmpty()) {
            rawShakenEco.copy(nests = rawShakenEco.nests.filterNot { it.kind == TreeNestKind.BEEHIVE })
        } else {
            rawShakenEco
        }
        val droppedBeehivesOnShake = shakenBeehives.map { h ->
            val dir = if (h.normX >= TREE_CENTER_X) 1f else -1f
            FallenBeehive(
                uid = nextUid(),
                normX = h.normX,
                normY = h.normY,
                vx = dir * (0.08f + Random.nextFloat() * 0.05f),
                vy = 0.06f,
                hiveLevel = h.level,
                scaleMultiplier = EcosystemEngine.beehiveVisualScale(h),
            )
        }

        if (droppedBeehivesOnShake.isNotEmpty()) {
            audioManager.playBoing(0)
            audioManager.speak("Ồ! Tổ ong rơi xuống đất rồi!")
        } else if (dislodgedYellowTreeFrog) {
            audioManager.speak("Nhái vàng rơi xuống thảm cỏ rồi kìa!")
        } else if (hadPerchedBugs) {
            if (EntityWorldScaleConfig.isInsectLodActive(state.cameraZoom, state.treeCameraView)) {
                audioManager.speak("Côn trùng bay ra khỏi tán cây rồi! Các bạn ếch bắt bọ nào!")
            } else {
                audioManager.speak("Bọ bay ra khỏi tán cây rồi! Nhanh tay đập nào!")
            }
        } else if (leavesLost > 0) {
            audioManager.speak("Nhẹ tay thôi bé ơi, rụng lá cây rồi!")
        }

        // Source 1: Drop a weighted letter fruit on EVERY tree shake — spawns strictly inside real canopy oval (supports worldNormY < 0f on Lv 8-16) and steers to safeX via vx!
        val newFruits = if (state.fallingFruits.size < 6) {
            val letter = pickWeightedLetterForState(state)
            val counts = laneCountsOf(state.droppedTokens, state.droppedSeeds)
            val obstacles = buildMeadowObstacles(state)
            val side = if (Random.nextBoolean()) -1f else 1f
            val spawnX = (TREE_CENTER_X + side * canopyRx * (0.28f + Random.nextFloat() * 0.54f))
                .coerceIn(0.14f, 0.86f)
            val spawnY = (canopyCy + canopyRy * (0.15f + Random.nextFloat() * 0.35f))
                .coerceAtMost(TreeGeometryHelper.TREE_GROUND_Y - 0.12f)
            val preferredLandingX = (TREE_CENTER_X + side * (canopyRx * 0.95f + (0.10f + Random.nextFloat() * 0.14f) / ar.coerceIn(1.2f, 2.5f)))
                .coerceIn(0.14f, 0.86f)
            val targetLane = MeadowLanePlacer.pickBalancedLane(
                laneCounts = counts,
                preferredX = preferredLandingX,
                stage = state.treeStage,
                obstacles = obstacles,
                cameraZoom = state.cameraZoom,
                aspectRatio = ar,
            )
            val safeX = MeadowLanePlacer.resolveSafeX(
                rawX = preferredLandingX,
                lane = targetLane,
                stage = state.treeStage,
                existingXInSameLane = emptyList(),
                obstacles = obstacles,
                cameraZoom = state.cameraZoom,
                aspectRatio = ar,
            )
            val vy0 = 0.14f
            val dyFall = (targetLane.groundY - spawnY).coerceAtLeast(0.08f)
            val g = GroundPhysicsEngine.FRUIT_GRAVITY
            val tFall = ((-vy0 + sqrt(vy0 * vy0 + 2f * g * dyFall)) / g).coerceIn(0.28f, 3.2f)
            val fruitVx = ((safeX - spawnX) / tFall).coerceIn(-0.45f, 0.45f)
            listOf(
                FallingFruit(
                    uid = nextUid(),
                    normX = spawnX,
                    normY = spawnY,
                    vy = vy0,
                    isLetter = true,
                    letterChar = letter,
                    numberValue = 1,
                    colorIndex = Random.nextInt(8),
                    targetLane = targetLane,
                    tiltZDeg = MeadowLanePlacer.randomTiltZ(),
                    vx = fruitVx,
                ),
            )
        } else {
            emptyList()
        }

        val owlVisible = !state.isTreeHiddenForRebirth &&
            state.dayNightProgress > 0.55f &&
            EcosystemEngine.isNightOwlUnlockedForLevel(state.treeLevel)
        val owlAnchor = TreeGeometryHelper.owlAnchor(state.treeStage, state.treeLevel, ar)
        val chameleonVisible = !state.isTreeHiddenForRebirth &&
            state.treeStage.level >= TreeStage.SAPLING.level
        val chameleonAnchor = TreeGeometryHelper.chameleonAnchor(state.treeStage, state.treeLevel, ar)
        val squirrelOnTree = !state.isTreeHiddenForRebirth &&
            state.tamedSquirrel?.let { ts ->
                ts.phase == TamedSquirrelPhase.PEEKING_IN_CANOPY ||
                    ts.phase == TamedSquirrelPhase.CLIMBING_DOWN_TRUNK ||
                    ts.phase == TamedSquirrelPhase.CLIMBING_UP_TRUNK
            } == true
        val squirrelPos = state.tamedSquirrel?.let { it.normX to it.normY }
            ?: TreeGeometryHelper.squirrelCanopyAnchor(state.treeStage, state.treeLevel, ar)
        val nextShakeReactions = TreeShakeReactionEngine.triggerShake(
            current = state.treeShakeReactions,
            owlVisible = owlVisible,
            owlAnchor = owlAnchor,
            chameleonVisible = chameleonVisible,
            chameleonAnchor = chameleonAnchor,
            squirrelOnTree = squirrelOnTree,
            squirrelPosition = squirrelPos,
            dislodgedCritters = dislodgedCritters,
            nextUid = { nextUid() },
        )
        if (owlVisible || chameleonVisible || squirrelOnTree || dislodgedMushroomFrog || dislodgedCritters.isNotEmpty()) {
            audioManager.playBoing(0)
        }

        _uiState.update {
            it.copy(
                treeBounceTrigger = it.treeBounceTrigger + 1,
                treeShakeTrigger = it.treeShakeTrigger + 1,
                activeBugs = unperchedBugs,
                activeFrogs = updatedFrogs,
                fallenBeehives = (it.fallenBeehives + droppedBeehivesOnShake).takeLast(4),
                ecosystem = shakenEco,
                treeShakeReactions = nextShakeReactions,
                leafCount = nextLeafCount,
                fallingLeaves = (it.fallingLeaves + spawnedLeaves).takeLast(24),
                fallingFruits = (it.fallingFruits + newFruits).takeLast(6),
            )
        }
    }

    /**
     * Shared tree-feeding acceptance pipeline used by both drag-and-drop and Gentle Mode tap-to-feed
     * parabolic auto-flight so audio, Vietnamese TTS, XP, wave completion, tree heal, and squirrel duel
     * behave identically.
     */
    private fun acceptValidNumberFeed(token: DroppedToken) {
        val state = _uiState.value
        val liveToken = state.droppedTokens.find { it.uid == token.uid } ?: return
        val uid = liveToken.uid
        val tuning = state.parentMode.tuning

        audioManager.playSuckInAndGulp()
        val baseFeedXp = TreeGeometryHelper.feedXpReward(hasGrowthBoost = state.growthBoostSec > 0f)
        val inSquirrelDuel = state.squirrelDuel.isActive
        val remainingTokensPreview = state.droppedTokens.filterNot { t -> t.uid == uid }
        val remainingWaveBugs = state.activeBugs.count { it.isWaveBug }
        val completedWaveNow = !inSquirrelDuel &&
            activeWaveHasStarted &&
            remainingWaveBugs == 0 &&
            !NumberWavePlanner.hasAnyValidNumberForRule(remainingTokensPreview, state.currentFeedRule)
        if (completedWaveNow) {
            activeWaveHasStarted = false
            waveNumbersLostToWind = 0
        }
        val waveBonusXp = if (completedWaveNow) TreeGeometryHelper.WAVE_CLEAR_BONUS_XP else 0
        val xpGain = baseFeedXp + waveBonusXp
        val oldStage = state.treeStage
        val previewLevel = resolveLevelWithEvolutionGate(
            currentLevel = state.treeLevel,
            hasPendingGate = state.pendingEvolutionGate != null,
            candidateXp = state.xp + xpGain,
        )
        val newStage = TreeGeometryHelper.specForLevel(previewLevel).stage
        val evolved = newStage != oldStage

        val advancedDuel = if (inSquirrelDuel) {
            state.squirrelDuel.copy(playerScore = state.squirrelDuel.playerScore + 1)
        } else {
            state.squirrelDuel
        }
        val finishedSquirrelDuelNow = inSquirrelDuel && advancedDuel.isFinished
        val wonSquirrelDuelNow = finishedSquirrelDuelNow &&
            SquirrelEngine.didPlayerWinDuel(advancedDuel.playerScore, advancedDuel.squirrelScore)

        if (completedWaveNow) {
            audioManager.playCelebrate()
            audioManager.playSparkle()
        }

        if (wonSquirrelDuelNow) {
            audioManager.playCelebrate()
            audioManager.speak(
                "Hoan hô! Bé thắng Sóc ${advancedDuel.playerScore} trên ${advancedDuel.totalRounds}, nhận Túi Số và rơi ra bộ chữ S, O, C! Hãy nhặt đủ chữ để ghép thuần hoá Sóc nhé!",
            )
        } else if (finishedSquirrelDuelNow) {
            audioManager.speak(
                "Hết 5 lượt đua với Sóc (${advancedDuel.playerScore} trên ${advancedDuel.totalRounds}) rồi! Lần sau bé cố lên nhé!",
            )
        } else {
            audioManager.speak(
                if (evolved) {
                    "Tuyệt vời! Số ${KnowledgeCatalog.numberWord(liveToken.numberValue)}! Cây đã lớn thành ${newStage.titleVi}!"
                } else if (completedWaveNow) {
                    "Xuất sắc! Bé hoàn thành trọn màn này rồi! Thưởng thêm mười điểm cho cây lớn nhanh nhé!"
                } else if (inSquirrelDuel) {
                    "Nhanh quá! Bé lấy được số ${KnowledgeCatalog.numberWord(liveToken.numberValue)} trước Sóc rồi!"
                } else {
                    "Đúng rồi! Số ${KnowledgeCatalog.numberWord(liveToken.numberValue)}!"
                },
            )
        }

        if (inSquirrelDuel && !finishedSquirrelDuelNow) {
            audioManager.playRustle()
        }

        _uiState.update { s ->
            val newLevel = resolveLevelWithEvolutionGate(
                currentLevel = s.treeLevel,
                hasPendingGate = s.pendingEvolutionGate != null,
                candidateXp = s.xp + xpGain,
            )
            val resolvedStage = TreeGeometryHelper.specForLevel(newLevel).stage
            val leveledUp = newLevel > s.treeLevel
            val healedEco = if (leveledUp) {
                EcosystemEngine.onTreeLevelChanged(s.ecosystem, newLevel)
            } else {
                EcosystemEngine.healFromFeeding(s.ecosystem)
            }
            val healedLeaves = (s.leafCount + 1).coerceAtMost(resolvedStage.maxLeaves)
            var remainingTokens = s.droppedTokens.filterNot { t -> t.uid == uid }
            if (completedWaveNow) {
                remainingTokens = remainingTokens.filterNot { it.isNumber }
            }
            val obstaclesNow = buildMeadowObstacles(s)
            if (inSquirrelDuel && !finishedSquirrelDuelNow) {
                remainingTokens = replenishSquirrelDuelNumbers(
                    existingTokens = remainingTokens,
                    existingSeeds = s.droppedSeeds,
                    state = s,
                    obstacles = obstaclesNow,
                    targetMinNumbers = tuning.squirrelDuelNumberCount,
                    recentlyRemovedValue = liveToken.numberValue,
                )
                val (scrambledAfterFeed, didScramble) = SquirrelEngine.scrambleMeadowNumbers(
                    tokens = remainingTokens,
                    stage = newStage,
                    cameraZoom = s.cameraZoom,
                    aspectRatio = s.viewportAspectRatio,
                    isGentleMode = s.parentMode == ParentDifficultyMode.GENTLE,
                )
                if (didScramble) {
                    remainingTokens = scrambledAfterFeed
                }
            }
            val socPopsAfterWin = if (wonSquirrelDuelNow) {
                val (socTokens, socPops) = spawnSquirrelRewardLetters(
                    originX = s.wildSquirrel?.normX ?: TREE_CENTER_X,
                    originY = s.wildSquirrel?.normY ?: DepthLane.TREE_LEVEL.groundY,
                    state = s,
                    existingTokens = remainingTokens,
                    existingSeeds = s.droppedSeeds,
                    obstacles = obstaclesNow,
                )
                remainingTokens = remainingTokens + socTokens
                socPops
            } else {
                emptyList()
            }
            val nextBags = if (wonSquirrelDuelNow) {
                val bagSpawnX = MeadowLanePlacer.resolveSafeX(
                    rawX = 0.44f,
                    lane = DepthLane.FOREGROUND,
                    stage = newStage,
                    existingXInSameLane = emptyList(),
                    obstacles = obstaclesNow,
                    cameraZoom = s.cameraZoom,
                    aspectRatio = s.viewportAspectRatio,
                )
                (
                    s.numberBags + NumberBagItem(
                        uid = nextUid(),
                        normX = bagSpawnX,
                        normY = 0.62f,
                        vx = 0f,
                        vy = 0.12f,
                        bugsEquivalent = FrogDuelRules.NUMBER_BAG_BUGS_EQUIVALENT,
                        depthLane = DepthLane.FOREGROUND,
                    )
                    ).takeLast(3)
            } else {
                s.numberBags
            }
            val nextWildSq = when {
                finishedSquirrelDuelNow -> s.wildSquirrel?.copy(
                    isAngry = false,
                    behavior = SquirrelBehavior.LEAVING,
                    leaveTowardRight = (s.wildSquirrel.normX >= TREE_CENTER_X),
                    facingRight = (s.wildSquirrel.normX >= TREE_CENTER_X),
                    targetTokenUid = null,
                    inspectedTokenUids = emptySet(),
                    isConfusedRoaming = false,
                    speed = SquirrelEngine.ANGRY_EXIT_SPEED,
                    isHopping = false,
                    hopCooldownSec = 0f,
                    hopStartLane = s.wildSquirrel.depthLane,
                )
                inSquirrelDuel -> s.wildSquirrel?.copy(
                    targetTokenUid = null,
                    inspectedTokenUids = emptySet(),
                    probePauseSec = 0.25f,
                    isConfusedRoaming = false,
                )
                else -> s.wildSquirrel
            }
            val updatedWavesCompleted = when {
                leveledUp -> 0
                completedWaveNow -> (s.wavesCompletedInLevel + 1).coerceAtMost(s.wavesTargetInLevel)
                else -> s.wavesCompletedInLevel
            }
            val nextTracker = GentleHintEngine.resetKeepingLevelHalo(
                mode = s.parentMode,
                treeLevel = newLevel,
                isActiveMeadow = s.phase == WorldPhase.ACTIVE_WORLD && s.activeScene == WorldScene.CENTRAL_MEADOW,
                isTreeDead = s.isTreeDead,
                isDuelActive = FrogDuelRules.isDuelActive(s.activeFrogs) || (if (finishedSquirrelDuelNow) false else inSquirrelDuel),
                isOverlayPaused = pauseState.isOverlayPaused,
                tokens = remainingTokens,
                feedRule = s.currentFeedRule,
            )
            gentleHintTracker = nextTracker
            s.copy(
                droppedTokens = remainingTokens,
                numberBags = nextBags,
                seedLetterPops = (s.seedLetterPops + socPopsAfterWin).takeLast(16),
                ecosystem = healedEco,
                hiddenHealth = healedEco.hiddenHealth,
                wildSquirrel = nextWildSq,
                tamedSquirrel = if (leveledUp) {
                    SquirrelEngine.clampTamedCooldownForLevel(s.tamedSquirrel, newLevel)
                } else {
                    s.tamedSquirrel
                },
                squirrelDuel = if (finishedSquirrelDuelNow) {
                    SquirrelDuelState()
                } else if (inSquirrelDuel) {
                    val nextScramble = (SquirrelEngine.DUEL_SCRAMBLE_INTERVAL_SEC / tuning.squirrelDuelSearchSpeedMultiplier)
                        .coerceAtLeast(10.0f)
                    advancedDuel.copy(scrambleCooldownSec = nextScramble)
                } else {
                    advancedDuel
                },
                waveClearedNumbers = s.waveClearedNumbers + 1,
                wavesCompletedInLevel = updatedWavesCompleted,
                wavesTargetInLevel = TreeGeometryHelper.lessonForLevel(newLevel).wavesTargetForLevel,
                treeBounceTrigger = s.treeBounceTrigger + 1,
                leafCount = if (evolved) newStage.maxLeaves else healedLeaves,
                growthBoostSec = (s.growthBoostSec + 12f).coerceAtMost(60f),
                meadowRecoveryBoostSec = maxOf(s.meadowRecoveryBoostSec, 6.5f),
                vineGrowthProgress = if (s.isVinePlanted && s.vineGrowthProgress < 1f) {
                    (s.vineGrowthProgress + 0.16f).coerceAtMost(1f)
                } else {
                    s.vineGrowthProgress
                },
                vineWiggleSec = if (s.isVinePlanted && s.vineGrowthProgress < 1f) {
                    maxOf(s.vineWiggleSec, 0.7f)
                } else {
                    s.vineWiggleSec
                },
                gentleHintTokenUid = nextTracker.showHintForTokenUid,
                gentleHaloTokenUid = nextTracker.showHaloForTokenUid,
                stoneSnail = s.stoneSnail.copy(
                    wrongAttempts = 0,
                    trackedTargetNumber = null,
                ),
                confettiBurstKey = s.confettiBurstKey +
                    (if (evolved) 2 else 1) +
                    (if (completedWaveNow) 2 else 0) +
                    (if (wonSquirrelDuelNow) 3 else 0),
            )
        }
        val persistedVineGrowth = _uiState.value.let { st ->
            if (st.isVinePlanted) {
                lastPersistedVineGrowth = st.vineGrowthProgress
                st.vineGrowthProgress
            } else {
                null
            }
        }
        viewModelScope.launch {
            repository.saveWorldUpdate(
                xpDelta = xpGain,
                unlockSpecies = if (wonSquirrelDuelNow) SpeciesId.SQUIRREL else null,
                setVineGrowthProgress = persistedVineGrowth,
            )
        }
    }

    private fun bounceRejectedNumberFromTree(rejectedToken: DroppedToken) {
        val state = _uiState.value
        val liveToken = state.droppedTokens.find {
            it.uid == rejectedToken.uid && it.isAutoFeedingToTree && it.isAutoFeedRejecting
        } ?: return

        val mouthY = TreeGeometryHelper.treeMouthYNorm(state.treeStage, state.treeLevel)
        val tuning = state.parentMode.tuning
        val dir = when {
            liveToken.feedStartX > TREE_CENTER_X + 0.03f -> 1f
            liveToken.feedStartX < TREE_CENTER_X - 0.03f -> -1f
            else -> if (Random.nextBoolean()) 1f else -1f
        }
        val bounceLane = if (liveToken.depthLane in tuning.allowedNumberLanes()) {
            liveToken.depthLane
        } else {
            DepthLane.FOREGROUND
        }
        val activeGroundNumbers = state.droppedTokens.filter {
            it.isNumber && (!it.isAutoFeedingToTree || it.uid == liveToken.uid)
        }
        val expectedSmallest = NumberWavePlanner.evaluateTreeFeed(
            tokenValue = liveToken.numberValue,
            groundNumberValues = activeGroundNumbers.map { it.numberValue },
            feedRule = state.currentFeedRule,
        ).expectedValue

        val (nextStoneState, launchedStoneMinigame) = evaluateWrongNumberForStoneMinigame(
            state = state,
            expectedNumber = expectedSmallest,
        )
        if (launchedStoneMinigame) {
            audioManager.playStoneActivationChime()
            val safeSettleX = MeadowLanePlacer.resolveSafeX(
                rawX = liveToken.feedStartX.coerceIn(0.22f, 0.78f),
                lane = bounceLane,
                stage = state.treeStage,
                existingXInSameLane = state.droppedTokens.filter { it.uid != liveToken.uid && it.depthLane == bounceLane }.map { it.normX },
                obstacles = buildMeadowObstacles(state),
                cameraZoom = state.cameraZoom,
                aspectRatio = state.viewportAspectRatio,
                tokenScale = tuning.numberTokenScaleMultiplier,
            )
            _uiState.update { s ->
                s.copy(
                    stoneSnail = nextStoneState,
                    droppedTokens = s.droppedTokens.map { t ->
                        if (t.uid == liveToken.uid) {
                            t.copy(
                                isAutoFeedingToTree = false,
                                isAutoFeedRejecting = false,
                                feedProgress = 0f,
                                isDragging = false,
                                isSettled = true,
                                normX = safeSettleX,
                                normY = bounceLane.groundY,
                                vx = 0f,
                                vy = 0f,
                                depthLane = bounceLane,
                                gentleShakeSec = 0f,
                                rejectedUntilMs = 0L,
                            )
                        } else {
                            t
                        }
                    },
                )
            }
            return
        }

        audioManager.playBoing(0)
        audioManager.speak("Tìm số bé hơn nhé!")

        _uiState.update { s ->
            val updatedTokens = s.droppedTokens.map { t ->
                when {
                    t.uid == liveToken.uid -> t.copy(
                        isAutoFeedingToTree = false,
                        isAutoFeedRejecting = false,
                        feedProgress = 0f,
                        isDragging = false,
                        isSettled = false,
                        normX = (TREE_CENTER_X + dir * 0.06f).safeCoerceIn(
                            MeadowLanePlacer.minXForLane(bounceLane),
                            MeadowLanePlacer.maxXForLane(bounceLane),
                        ),
                        normY = (mouthY + 0.02f).coerceAtMost(bounceLane.groundY - 0.04f),
                        vx = dir * (0.28f + Random.nextFloat() * 0.08f),
                        vy = -0.34f,
                        bounceCount = 0,
                        depthLane = bounceLane,
                        tiltZDeg = dir * (18f + Random.nextFloat() * 14f),
                        gentleShakeSec = GentleTokenFlight.WRONG_SHAKE_DURATION_SEC,
                        rejectedUntilMs = 0L,
                    )
                    t.isNumber && !t.isAutoFeedingToTree && expectedSmallest != null && t.numberValue == expectedSmallest -> {
                        t.copy(gentlePulseSec = GentleTokenFlight.SMALLEST_PULSE_DURATION_SEC)
                    }
                    else -> t
                }
            }
            val nextTracker = GentleHintEngine.resetKeepingLevelHalo(
                mode = s.parentMode,
                treeLevel = s.treeLevel,
                isActiveMeadow = s.phase == WorldPhase.ACTIVE_WORLD && s.activeScene == WorldScene.CENTRAL_MEADOW,
                isTreeDead = s.isTreeDead,
                isDuelActive = FrogDuelRules.isDuelActive(s.activeFrogs) || s.squirrelDuel.isActive,
                isOverlayPaused = pauseState.isOverlayPaused,
                tokens = updatedTokens,
                feedRule = s.currentFeedRule,
            )
            gentleHintTracker = nextTracker
            s.copy(
                stoneSnail = nextStoneState,
                treeBounceTrigger = s.treeBounceTrigger + 1,
                treeHalfSuckPhase = 1.0f,
                droppedTokens = updatedTokens,
                gentleHintTokenUid = nextTracker.showHintForTokenUid,
                gentleHaloTokenUid = nextTracker.showHaloForTokenUid,
            )
        }
    }

    // -------------------------------------------------------------------------
    // Integrated Stone Snail Trace ("Ốc Sên Ăn Cỏ") Mini-Game
    // - GUIDED_REMEDIAL: Auto-triggers on 2nd wrong attempt in Levels 1–7.
    // - FREE_PLAY: Manual 2-tap interaction on the meadow boulder across ALL Levels 1–16.
    // -------------------------------------------------------------------------

    /**
     * Shared anti-overlap State Guard for entering the stone surface (both remedial & Free Play).
     * Does NOT restrict by tree level so 2-tap Free Play works across all Levels 1–16.
     */
    private fun canStartStoneMinigameByGuard(state: WorldUiState): Boolean {
        // Only block on active/hostile squirrel events (duel, angry hunting, or escaping with a stolen number),
        // NOT ambient peacefully roaming wild squirrels unlocked at Level 7.
        val ws = state.wildSquirrel
        val isWildSquirrelEventActive = ws != null && (
            ws.isAngry ||
                ws.behavior == SquirrelBehavior.ANGRY_HUNTING ||
                ws.behavior == SquirrelBehavior.CARRYING_NUMBER_TO_EXIT
            )
        // Only block on active Rain Melody participation or active Rainbow Rain celebration, not idle sky clouds.
        val isRainMelodyEventActive = state.rainMelody.isRainbowRainActive ||
            state.rainMelody.nextOrderIndex > 0

        return state.stoneSnail.activeMinigame == null &&
            !state.stoneSnail.isSceneTransitioning &&
            state.phase == WorldPhase.ACTIVE_WORLD &&
            state.activeScene == WorldScene.CENTRAL_MEADOW &&
            state.cameraNav.currentScene == WorldScene.CENTRAL_MEADOW &&
            !state.cameraNav.isTransitioning &&
            !state.cameraNav.isScenePickerOpen &&
            state.treeCameraView == TreeCameraView.LOWER_ROOT &&
            !state.isTreeDead &&
            !state.isRebirthingTree &&
            !state.isOverlayPaused &&
            !state.tamingPanel.isOpen &&
            !state.isEvolutionGateModalOpen &&
            state.evolutionCelebration == null &&
            !FrogDuelRules.isDuelActive(state.activeFrogs) &&
            !state.frogWaveActive &&
            !state.squirrelDuel.isActive &&
            !isWildSquirrelEventActive &&
            !state.eagleMinigame.isActive &&
            state.worldEagle.activeEagle == null &&
            state.snailTrace == null &&
            !isRainMelodyEventActive
    }

    private fun canTriggerStoneSnailMinigame(state: WorldUiState): Boolean =
        isStoneMinigameEligibleLevel(state.treeLevel) && canStartStoneMinigameByGuard(state)

    /**
     * Two-tap proactive interaction on the resting meadow garden boulder (ALL levels 1–16):
     * - Tap 1 (when State Guard passes): arms the stone (`isStoneArmed = true`) with a warm pulsing glow,
     *   1-beat hop bounce, crystal chime, and miniature glowing snail cue (~3.8s auto-disarm).
     * - Tap 2 (while `isStoneArmed == true`): disarms, locks State Guard into [StoneTraceMode.FREE_PLAY],
     *   strictly preserves main-game `trackedTargetNumber` / `wrongAttempts`, picks a non-spoiling default
     *   digit (0 or 1), and runs the smooth zoom + top-down transition.
     */
    fun onTapMeadowStone() {
        val state = _uiState.value
        if (!canStartStoneMinigameByGuard(state)) return

        if (!state.stoneSnail.isStoneArmed) {
            audioManager.playStoneArmedChime()
            _uiState.update { s ->
                if (!canStartStoneMinigameByGuard(s)) return@update s
                s.copy(
                    stoneSnail = s.stoneSnail.copy(
                        isStoneArmed = true,
                        stoneArmedRemainingSec = StoneSnailMinigameState.STONE_ARMED_TIMEOUT_SEC,
                        stoneArmedBounceSec = StoneSnailMinigameState.STONE_ARMED_BOUNCE_SEC,
                    ),
                )
            }
            return
        }

        // Tap 2 while armed -> enter FREE_PLAY with a neutral default digit (0 or 1) that does not spoil the meadow answer
        val activeGroundValues = state.droppedTokens
            .filter { it.isNumber && !it.isAutoFeedingToTree }
            .map { it.numberValue }
        val expectedMeadowNumber = if (activeGroundValues.isNotEmpty()) {
            NumberWavePlanner.evaluateTreeFeed(
                tokenValue = activeGroundValues.first(),
                groundNumberValues = activeGroundValues,
                feedRule = state.currentFeedRule,
            ).expectedValue
        } else {
            null
        }
        val defaultFreePlayDigit = if (expectedMeadowNumber == 1) 0 else 1

        audioManager.playStoneActivationChime()
        _uiState.update { s ->
            if (!canStartStoneMinigameByGuard(s) || !s.stoneSnail.isStoneArmed) return@update s
            s.copy(
                stoneSnail = s.stoneSnail.copy(
                    activeMinigame = GameStateGuard.MINIGAME_STONE_SNAIL_TRACE,
                    stoneMode = StoneTraceMode.FREE_PLAY,
                    isSceneTransitioning = true,
                    isStoneArmed = false,
                    stoneArmedRemainingSec = 0f,
                    stoneArmedBounceSec = 0f,
                    // Strictly preserve trackedTargetNumber & wrongAttempts for complete main-game isolation
                    activeTargetNumber = defaultFreePlayDigit,
                    targetTokenUid = null,
                    targetTokenColorIndex = defaultFreePlayDigit % 8,
                    camera = CameraTransition.startActivationAndEnter(CameraTransition.CameraState()),
                    trace = SnailTraceEngine.createForDigit(defaultFreePlayDigit),
                    completionPhase = StoneCompletionPhase.NONE,
                    completionPhaseElapsedSec = 0f,
                    completionSpeechDone = false,
                    completionSessionId = nextUid(),
                ),
            )
        }
    }

    /**
     * Switches the active digit (0–9) immediately inside [StoneTraceMode.FREE_PLAY],
     * cancelling any ongoing celebration, pending auto-advance, or armed tree exit cue,
     * resetting the groove, sprouting fresh grass tufts (~0.25s), and placing the snail at start.
     */
    fun selectFreePlayStoneDigit(digit: Int) {
        val stone = _uiState.value.stoneSnail
        if (!stone.isStoneMinigameActive ||
            !stone.isFreePlayMode ||
            !stone.camera.isTopDownReady
        ) return
        val safeDigit = digit.coerceIn(0, 9)
        audioManager.playPop()
        audioManager.speak(
            text = "Số ${KnowledgeCatalog.numberWord(safeDigit)}",
            interrupt = true,
        )
        _uiState.update { s ->
            s.copy(
                stoneSnail = s.stoneSnail.copy(
                    isSceneTransitioning = false,
                    isTreeExitArmed = false,
                    treeExitArmedRemainingSec = 0f,
                    treeExitShakeSec = 0f,
                    activeTargetNumber = safeDigit,
                    targetTokenColorIndex = safeDigit % 8,
                    trace = SnailTraceEngine.createForDigit(safeDigit, animateGrassSprout = true),
                    completionPhase = StoneCompletionPhase.NONE,
                    completionPhaseElapsedSec = 0f,
                    completionSpeechDone = false,
                    completionSessionId = nextUid(),
                ),
            )
        }
    }

    /**
     * Symmetric two-tap exit interaction on the Knowledge Tree along the left edge of [StoneTraceMode.FREE_PLAY]:
     * - Tap 1: sets `isTreeExitArmed = true` (warm golden glow + 1-beat leaf rustle + crystal *ting*, 3.5s auto-disarm).
     * - Tap 2 (while armed): cancels any celebration/auto-advance, hides 0–9 bar, and zooms smoothly back to main scene.
     */
    fun onTapFreePlayTreeExit() {
        val stone = _uiState.value.stoneSnail
        if (!stone.isStoneMinigameActive ||
            !stone.isFreePlayMode ||
            !stone.camera.isTopDownReady
        ) return

        if (!stone.isTreeExitArmed) {
            audioManager.playStoneArmedChime()
            _uiState.update { s ->
                val cur = s.stoneSnail
                if (!cur.isStoneMinigameActive || !cur.isFreePlayMode || !cur.camera.isTopDownReady) return@update s
                s.copy(
                    treeLightRustleTrigger = s.treeLightRustleTrigger + 1,
                    stoneSnail = cur.copy(
                        isTreeExitArmed = true,
                        treeExitArmedRemainingSec = StoneSnailMinigameState.TREE_EXIT_ARMED_TIMEOUT_SEC,
                        treeExitShakeSec = StoneSnailMinigameState.TREE_EXIT_SHAKE_SEC,
                    ),
                )
            }
            return
        }

        exitFreePlayStoneMinigame()
    }

    /**
     * Initiates smooth zoom-out from [StoneTraceMode.FREE_PLAY] back to the paused main meadow,
     * cancelling any ongoing celebration or pending auto-advance while preserving all main-game
     * target & wrongAttempts state untouched.
     */
    fun exitFreePlayStoneMinigame() {
        val stone = _uiState.value.stoneSnail
        if (!stone.isStoneMinigameActive ||
            !stone.isFreePlayMode ||
            !stone.camera.isTopDownReady
        ) return
        audioManager.playPop()
        audioManager.stopSpeaking()
        _uiState.update { s ->
            s.copy(
                stoneSnail = s.stoneSnail.copy(
                    isSceneTransitioning = true,
                    isTreeExitArmed = false,
                    treeExitArmedRemainingSec = 0f,
                    treeExitShakeSec = 0f,
                    completionPhase = StoneCompletionPhase.NONE,
                    completionPhaseElapsedSec = 0f,
                    completionSpeechDone = false,
                    completionSessionId = nextUid(),
                    camera = CameraTransition.startExit(s.stoneSnail.camera),
                ),
            )
        }
    }

    /**
     * Tracks organic wrong number attempts for the current expected number on the main meadow.
     * Triggers STONE_SNAIL_TRACE strictly on the 2nd wrong attempt (`wrongAttempts == 2`)
     * across ALL Levels 1–7 inclusive (`displayLevel >= 1 && displayLevel <= 7`) whenever the
     * anti-overlap State Guard passes.
     */
    private fun evaluateWrongNumberForStoneMinigame(
        state: WorldUiState,
        expectedNumber: Int?,
    ): Pair<StoneSnailMinigameState, Boolean> {
        val current = state.stoneSnail
        if (!isStoneMinigameEligibleLevel(state.treeLevel) || expectedNumber == null || expectedNumber !in 0..20) {
            return current.copy(wrongAttempts = 0, trackedTargetNumber = null) to false
        }
        val nextWrong = if (current.trackedTargetNumber == expectedNumber) {
            (current.wrongAttempts + 1).coerceAtMost(GameStateGuard.TRIGGER_WRONG_ATTEMPT_COUNT)
        } else {
            1
        }
        if (nextWrong < GameStateGuard.TRIGGER_WRONG_ATTEMPT_COUNT) {
            return current.copy(
                trackedTargetNumber = expectedNumber,
                wrongAttempts = nextWrong,
            ) to false
        }
        if (!canTriggerStoneSnailMinigame(state)) {
            return current.copy(
                trackedTargetNumber = expectedNumber,
                wrongAttempts = nextWrong,
            ) to false
        }
        val matchingGroundToken = state.droppedTokens.firstOrNull {
            it.isNumber && !it.isAutoFeedingToTree && it.numberValue == expectedNumber
        }
        val launching = current.copy(
            activeMinigame = GameStateGuard.MINIGAME_STONE_SNAIL_TRACE,
            stoneMode = StoneTraceMode.GUIDED_REMEDIAL,
            isSceneTransitioning = true,
            isStoneArmed = false,
            stoneArmedRemainingSec = 0f,
            stoneArmedBounceSec = 0f,
            trackedTargetNumber = expectedNumber,
            wrongAttempts = nextWrong,
            activeTargetNumber = expectedNumber,
            targetTokenUid = matchingGroundToken?.uid,
            targetTokenColorIndex = matchingGroundToken?.colorIndex ?: (expectedNumber % 8),
            camera = CameraTransition.startActivationAndEnter(CameraTransition.CameraState()),
            trace = SnailTraceEngine.createForDigit(expectedNumber),
            completionPhase = StoneCompletionPhase.NONE,
            completionPhaseElapsedSec = 0f,
            completionSpeechDone = false,
            completionSessionId = nextUid(),
        )
        return launching to true
    }

    private fun markStoneCenterSpeechDone(sessionId: Long) {
        _uiState.update { s ->
            if (s.stoneSnail.completionSessionId == sessionId &&
                s.stoneSnail.completionPhase == StoneCompletionPhase.CENTER_SPEAK_HOLD
            ) {
                s.copy(stoneSnail = s.stoneSnail.copy(completionSpeechDone = true))
            } else {
                s
            }
        }
    }

    private fun stepStoneSnailMinigame(state: WorldUiState, dt: Float) {
        val stone = state.stoneSnail
        val camStep = CameraTransition.step(stone.camera, dt)
        var nextCam = camStep.nextState
        var nextActiveMinigame = stone.activeMinigame
        var nextTransitioning = stone.isSceneTransitioning
        var nextWrongAttempts = stone.wrongAttempts
        var nextTrackedTarget = stone.trackedTargetNumber
        var nextActiveTargetNumber = stone.activeTargetNumber
        var nextTargetColorIndex = stone.targetTokenColorIndex
        var nextCompletionPhase = stone.completionPhase
        var nextCompletionElapsed = stone.completionPhaseElapsedSec
        var nextSpeechDone = stone.completionSpeechDone
        var triggerMergeOnTargetToken = false

        // Tick down Free Play left-tree 2-tap exit armed glow & leaf-rustle timers (3.5s auto-disarm)
        val nextTreeArmedSec = if (stone.isTreeExitArmed && stone.isFreePlayMode && nextCam.isTopDownReady) {
            (stone.treeExitArmedRemainingSec - dt).coerceAtLeast(0f)
        } else {
            0f
        }
        val nextTreeExitArmed = stone.isTreeExitArmed && stone.isFreePlayMode && nextCam.isTopDownReady && nextTreeArmedSec > 0f
        val nextTreeShakeSec = if (nextTreeExitArmed) {
            (stone.treeExitShakeSec - dt).coerceAtLeast(0f)
        } else {
            0f
        }

        if (camStep.justFinishedEntering) {
            nextTransitioning = false
            val prompt = if (stone.isFreePlayMode) {
                "Bé kéo bạn ốc sên vẽ số ${KnowledgeCatalog.numberWord(stone.activeTargetNumber)} hoặc chọn số bé thích nhé!"
            } else {
                "Bé kéo bạn ốc sên ăn cỏ theo nét số ${KnowledgeCatalog.numberWord(stone.activeTargetNumber)} nhé!"
            }
            audioManager.speak(prompt)
        }

        val allowAutoCrawl = nextCam.isTopDownReady &&
            stone.isStoneMinigameActive &&
            !nextTransitioning &&
            stone.completionPhase == StoneCompletionPhase.NONE
        val traceTick = SnailTraceEngine.step(
            state = stone.trace,
            dtSec = dt,
            allowAutoCrawl = allowAutoCrawl,
        )
        var nextTrace = traceTick.nextState
        var nextTargetTokenUid = stone.targetTokenUid
        var nextCompletionSessionId = stone.completionSessionId

        val totalStepAte = traceTick.autoAteGrassCount + traceTick.playerChaseAteCount
        if (totalStepAte > 0) {
            audioManager.playPop()
            if (traceTick.playerChaseAteCount > 0 && nextTrace.eatenTuftCount % 3 == 0) {
                audioManager.playSparkle()
            }
        }
        if (traceTick.justCompletedDigit && stone.completionPhase == StoneCompletionPhase.NONE) {
            audioManager.playCelebrate()
            audioManager.playSparkle()
            val isFreePlay = stone.isFreePlayMode
            val matchedToken = if (isFreePlay) {
                null
            } else {
                stone.targetTokenUid?.let { uid ->
                    state.droppedTokens.firstOrNull { it.uid == uid && it.isNumber && !it.isAutoFeedingToTree }
                } ?: state.droppedTokens.firstOrNull {
                    it.isNumber && !it.isAutoFeedingToTree && it.numberValue == stone.activeTargetNumber
                }
            }
            nextTransitioning = true
            nextTargetTokenUid = if (isFreePlay) null else (matchedToken?.uid ?: stone.targetTokenUid)
            nextTargetColorIndex = if (isFreePlay) {
                stone.activeTargetNumber % 8
            } else {
                matchedToken?.colorIndex ?: stone.targetTokenColorIndex
            }
            nextCompletionPhase = StoneCompletionPhase.STONE_FLASH
            nextCompletionElapsed = 0f
            nextSpeechDone = false
            nextCompletionSessionId = nextUid()
        }

        // Drive post-completion flow:
        // - GUIDED_REMEDIAL: full 4-phase spotlight -> voice -> zoom-out -> curved flight -> merge -> reset wrongAttempts
        // - FREE_PLAY: brief center spotlight + voice -> shrink/fade out -> auto-advance to (N + 1) % 10 with fresh grass sprout
        when (stone.completionPhase) {
            StoneCompletionPhase.NONE -> {
                if (stone.isFreePlayMode &&
                    (camStep.justFinishedExiting || (stone.camera.phase == CameraTransition.Phase.EXITING_STONE && nextCam.phase == CameraTransition.Phase.MAIN_SCENE))
                ) {
                    // Manual Free Play exit completed -> unlock main world while strictly preserving wrongAttempts & trackedTargetNumber
                    nextActiveMinigame = null
                    nextTransitioning = false
                    nextCompletionPhase = StoneCompletionPhase.NONE
                    nextCompletionElapsed = 0f
                    nextSpeechDone = false
                    nextCam = CameraTransition.snapToMain()
                }
            }
            StoneCompletionPhase.STONE_FLASH -> {
                nextTransitioning = true
                nextCompletionElapsed += dt
                if (nextCompletionElapsed >= StoneSnailMinigameState.STONE_FLASH_DURATION_SEC) {
                    nextCompletionPhase = StoneCompletionPhase.DETACH_TO_CENTER
                    nextCompletionElapsed = 0f
                }
            }
            StoneCompletionPhase.DETACH_TO_CENTER -> {
                nextTransitioning = true
                nextCompletionElapsed += dt
                if (nextCompletionElapsed >= StoneSnailMinigameState.DETACH_TO_CENTER_DURATION_SEC) {
                    nextCompletionPhase = StoneCompletionPhase.CENTER_SPEAK_HOLD
                    nextCompletionElapsed = 0f
                    nextSpeechDone = false
                    val sessionId = stone.completionSessionId
                    val spokenNum = KnowledgeCatalog.numberWord(stone.activeTargetNumber)
                    audioManager.speak(
                        text = "Số $spokenNum",
                        interrupt = true,
                        onDone = { markStoneCenterSpeechDone(sessionId) },
                    )
                }
            }
            StoneCompletionPhase.CENTER_SPEAK_HOLD -> {
                nextTransitioning = true
                nextCompletionElapsed += dt
                val minHoldSec = if (stone.isFreePlayMode) {
                    StoneSnailMinigameState.FREE_PLAY_CENTER_MIN_HOLD_SEC
                } else {
                    StoneSnailMinigameState.CENTER_SPEAK_MIN_HOLD_SEC
                }
                val readyAfterSpeech = nextCompletionElapsed >= minHoldSec && nextSpeechDone
                val reachedSafetyCap = nextCompletionElapsed >= StoneSnailMinigameState.CENTER_SPEAK_MAX_HOLD_SEC
                if (readyAfterSpeech || reachedSafetyCap) {
                    if (stone.isFreePlayMode) {
                        // FREE_PLAY: shrink/fade center spotlight out right over top-down stone (no zoom-out, no flight)
                        nextCompletionPhase = StoneCompletionPhase.FREE_PLAY_SPOTLIGHT_DISMISS
                        nextCompletionElapsed = 0f
                    } else {
                        nextCompletionPhase = StoneCompletionPhase.ZOOM_OUT_HOLDING_CENTER
                        nextCompletionElapsed = 0f
                        nextCam = CameraTransition.startExit(nextCam)
                    }
                }
            }
            StoneCompletionPhase.FREE_PLAY_SPOTLIGHT_DISMISS -> {
                nextTransitioning = true
                nextCompletionElapsed += dt
                if (nextCompletionElapsed >= StoneSnailMinigameState.FREE_PLAY_DISMISS_DURATION_SEC) {
                    // Auto-advance sequentially (0 -> 1 -> ... -> 9 -> 0) with fresh 0.25s grass sprout on the stone
                    val nextDigit = (stone.activeTargetNumber + 1) % 10
                    nextActiveTargetNumber = nextDigit
                    nextTargetColorIndex = nextDigit % 8
                    nextTrace = SnailTraceEngine.createForDigit(nextDigit, animateGrassSprout = true)
                    nextTransitioning = false
                    nextCompletionPhase = StoneCompletionPhase.NONE
                    nextCompletionElapsed = 0f
                    nextSpeechDone = false
                    audioManager.playPop()
                }
            }
            StoneCompletionPhase.ZOOM_OUT_HOLDING_CENTER -> {
                nextTransitioning = true
                nextCompletionElapsed += dt
                if (camStep.justFinishedExiting || nextCam.phase == CameraTransition.Phase.MAIN_SCENE) {
                    nextCompletionPhase = StoneCompletionPhase.FLY_TO_MEADOW_TOKEN
                    nextCompletionElapsed = 0f
                }
            }
            StoneCompletionPhase.FLY_TO_MEADOW_TOKEN -> {
                nextTransitioning = true
                nextCompletionElapsed += dt
                if (nextCompletionElapsed >= StoneSnailMinigameState.FLY_TO_TOKEN_DURATION_SEC) {
                    nextCompletionPhase = StoneCompletionPhase.MERGE_IMPACT
                    nextCompletionElapsed = 0f
                    triggerMergeOnTargetToken = true
                    audioManager.playNumberMergeTing()
                }
            }
            StoneCompletionPhase.MERGE_IMPACT -> {
                nextTransitioning = true
                nextCompletionElapsed += dt
                if (nextCompletionElapsed >= StoneSnailMinigameState.MERGE_IMPACT_DURATION_SEC) {
                    // Phase 4: Unlock main world interaction & reset wrongAttempts strictly after merge impact completes
                    nextActiveMinigame = null
                    nextTransitioning = false
                    nextWrongAttempts = 0
                    nextTrackedTarget = null
                    nextCompletionPhase = StoneCompletionPhase.NONE
                    nextCompletionElapsed = 0f
                    nextSpeechDone = false
                    nextCam = CameraTransition.snapToMain()
                }
            }
        }

        _uiState.update { s ->
            val updatedTokens = when {
                triggerMergeOnTargetToken -> {
                    val matchedUid = stone.targetTokenUid?.takeIf { uid ->
                        s.droppedTokens.any { it.uid == uid && it.isNumber && !it.isAutoFeedingToTree }
                    } ?: s.droppedTokens.firstOrNull {
                        it.isNumber && !it.isAutoFeedingToTree && it.numberValue == stone.activeTargetNumber
                    }?.uid
                    s.droppedTokens.map { t ->
                        if (matchedUid != null && t.uid == matchedUid) {
                            t.copy(
                                stoneGuideGlowSec = StoneSnailMinigameState.TOKEN_POST_MERGE_GUIDE_SEC,
                                gentlePulseSec = 0f,
                            )
                        } else {
                            t
                        }
                    }
                }
                stone.completionPhase == StoneCompletionPhase.MERGE_IMPACT -> {
                    // Step the newly merged ground token's pop animation live during MERGE_IMPACT
                    s.droppedTokens.map { t ->
                        if (t.stoneGuideGlowSec > 0f) {
                            t.copy(stoneGuideGlowSec = (t.stoneGuideGlowSec - dt).coerceAtLeast(0f))
                        } else {
                            t
                        }
                    }
                }
                else -> s.droppedTokens
            }
            s.copy(
                droppedTokens = updatedTokens,
                stoneSnail = s.stoneSnail.copy(
                    activeMinigame = nextActiveMinigame,
                    isSceneTransitioning = nextTransitioning,
                    isTreeExitArmed = nextTreeExitArmed,
                    treeExitArmedRemainingSec = nextTreeArmedSec,
                    treeExitShakeSec = nextTreeShakeSec,
                    trackedTargetNumber = nextTrackedTarget,
                    wrongAttempts = nextWrongAttempts,
                    activeTargetNumber = nextActiveTargetNumber,
                    targetTokenUid = nextTargetTokenUid,
                    targetTokenColorIndex = nextTargetColorIndex,
                    camera = nextCam,
                    trace = nextTrace,
                    completionPhase = nextCompletionPhase,
                    completionPhaseElapsedSec = nextCompletionElapsed,
                    completionSpeechDone = nextSpeechDone,
                    completionSessionId = nextCompletionSessionId,
                ),
            )
        }
    }

    fun onStoneSnailPointerDown(norm: NormalizedPoint) {
        val stone = _uiState.value.stoneSnail
        if (!stone.camera.isTopDownReady ||
            !stone.isStoneMinigameActive ||
            stone.isSceneTransitioning ||
            stone.completionPhase != StoneCompletionPhase.NONE
        ) return
        val baseTrace = if (stone.isFreePlayMode && stone.trace.isCompleted) {
            SnailTraceEngine.createForDigit(stone.activeTargetNumber, animateGrassSprout = true)
        } else {
            stone.trace
        }
        val nextTrace = SnailTraceEngine.onPointerDown(baseTrace, norm)
        val shouldDisarmTree = stone.isTreeExitArmed || stone.treeExitArmedRemainingSec > 0f
        if (nextTrace !== stone.trace || shouldDisarmTree) {
            _uiState.update { s ->
                s.copy(
                    stoneSnail = s.stoneSnail.copy(
                        trace = nextTrace,
                        isTreeExitArmed = false,
                        treeExitArmedRemainingSec = 0f,
                        treeExitShakeSec = 0f,
                    ),
                )
            }
        }
    }

    fun onStoneSnailPointerMove(norm: NormalizedPoint) {
        val stone = _uiState.value.stoneSnail
        if (!stone.camera.isTopDownReady ||
            !stone.isStoneMinigameActive ||
            stone.isSceneTransitioning ||
            stone.completionPhase != StoneCompletionPhase.NONE
        ) return
        val res = SnailTraceEngine.onPointerMove(stone.trace, norm)
        if (res.ateGrassCount > 0) {
            audioManager.playPop()
            if (res.nextState.eatenTuftCount % 3 == 0) {
                audioManager.playSparkle()
            }
        }
        if (res.justCompletedDigit) {
            audioManager.playCelebrate()
            audioManager.playSparkle()
            val newSessionId = nextUid()
            _uiState.update { s ->
                val isFreePlay = s.stoneSnail.isFreePlayMode
                val matchedToken = if (isFreePlay) {
                    null
                } else {
                    s.stoneSnail.targetTokenUid?.let { uid ->
                        s.droppedTokens.firstOrNull { it.uid == uid && it.isNumber && !it.isAutoFeedingToTree }
                    } ?: s.droppedTokens.firstOrNull {
                        it.isNumber && !it.isAutoFeedingToTree && it.numberValue == s.stoneSnail.activeTargetNumber
                    }
                }
                s.copy(
                    stoneSnail = s.stoneSnail.copy(
                        isSceneTransitioning = true,
                        trace = res.nextState,
                        targetTokenUid = if (isFreePlay) null else (matchedToken?.uid ?: s.stoneSnail.targetTokenUid),
                        targetTokenColorIndex = if (isFreePlay) {
                            s.stoneSnail.activeTargetNumber % 8
                        } else {
                            matchedToken?.colorIndex ?: s.stoneSnail.targetTokenColorIndex
                        },
                        completionPhase = StoneCompletionPhase.STONE_FLASH,
                        completionPhaseElapsedSec = 0f,
                        completionSpeechDone = false,
                        completionSessionId = newSessionId,
                    ),
                )
            }
            return
        }
        _uiState.update { s -> s.copy(stoneSnail = s.stoneSnail.copy(trace = res.nextState)) }
    }

    fun onStoneSnailPointerUp() {
        val stone = _uiState.value.stoneSnail
        if (!stone.trace.isDragging) return
        _uiState.update { s ->
            s.copy(stoneSnail = s.stoneSnail.copy(trace = SnailTraceEngine.onPointerUp(s.stoneSnail.trace)))
        }
    }

    fun onTapToken(uid: Long) {
        onUserMeadowInteraction()
        val state = _uiState.value
        val token = state.droppedTokens.find { it.uid == uid } ?: return
        if (token.isAutoFeedingToTree) return

        if (token.isNumber) {
            if (state.parentMode == ParentDifficultyMode.GENTLE && !state.isTreeDead && !state.isRebirthingTree) {
                val activeNumbers = state.droppedTokens.filter { it.isNumber && !it.isAutoFeedingToTree }
                val feedCheck = NumberWavePlanner.evaluateTreeFeed(
                    tokenValue = token.numberValue,
                    groundNumberValues = activeNumbers.map { it.numberValue },
                    feedRule = state.currentFeedRule,
                )
                if (feedCheck.accepted) {
                    // Gentle Mode correct tap: launch smooth ~420ms parabolic flight straight into tree mouth
                    audioManager.playPop()
                    _uiState.update { s ->
                        val updated = s.droppedTokens.map { t ->
                            if (t.uid == uid) {
                                t.copy(
                                    isAutoFeedingToTree = true,
                                    isAutoFeedRejecting = false,
                                    isDragging = false,
                                    isSettled = false,
                                    isBlownByWind = false,
                                    feedStartX = t.normX,
                                    feedStartY = t.normY,
                                    feedProgress = 0f,
                                    vx = 0f,
                                    vy = 0f,
                                    tiltZDeg = 0f,
                                    gentleShakeSec = 0f,
                                    gentlePulseSec = 0f,
                                )
                            } else {
                                t
                            }
                        }
                        val nextTracker = GentleHintEngine.resetKeepingLevelHalo(
                            mode = s.parentMode,
                            treeLevel = s.treeLevel,
                            isActiveMeadow = s.phase == WorldPhase.ACTIVE_WORLD && s.activeScene == WorldScene.CENTRAL_MEADOW,
                            isTreeDead = s.isTreeDead,
                            isDuelActive = FrogDuelRules.isDuelActive(s.activeFrogs) || s.squirrelDuel.isActive,
                            isOverlayPaused = pauseState.isOverlayPaused,
                            tokens = updated,
                            feedRule = s.currentFeedRule,
                        )
                        gentleHintTracker = nextTracker
                        s.copy(
                            droppedTokens = updated,
                            gentleHintTokenUid = nextTracker.showHintForTokenUid,
                            gentleHaloTokenUid = nextTracker.showHaloForTokenUid,
                        )
                    }
                    return
                } else {
                    // Gentle Mode wrong tap: number eagerly jumps into the tree, then gets pushed bouncing right back out on impact!
                    audioManager.playPop()
                    _uiState.update { s ->
                        s.copy(
                            droppedTokens = s.droppedTokens.map { t ->
                                if (t.uid == uid) {
                                    t.copy(
                                        isAutoFeedingToTree = true,
                                        isAutoFeedRejecting = true,
                                        isDragging = false,
                                        isSettled = false,
                                        isBlownByWind = false,
                                        feedStartX = t.normX,
                                        feedStartY = t.normY,
                                        feedProgress = 0f,
                                        vx = 0f,
                                        vy = 0f,
                                        tiltZDeg = 0f,
                                        gentleShakeSec = 0f,
                                        gentlePulseSec = 0f,
                                        rejectedUntilMs = 0L,
                                    )
                                } else {
                                    t
                                }
                            },
                        )
                    }
                    return
                }
            }

            if (token.isBlownByWind) {
                _uiState.update { s ->
                    s.copy(
                        droppedTokens = s.droppedTokens.map { t ->
                            if (t.uid == uid) {
                                t.copy(
                                    isBlownByWind = false,
                                    vx = 0f,
                                    vy = -0.10f,
                                    tiltZDeg = 0f,
                                )
                            } else {
                                t
                            }
                        },
                    )
                }
            }
            audioManager.playPop()
            if (!token.displayLabel.isNullOrBlank()) {
                val spokenExpr = token.displayLabel.replace("+", " cộng ").replace("-", " trừ ")
                audioManager.speak("Phép tính $spokenExpr!")
            } else {
                audioManager.speak("Số ${KnowledgeCatalog.numberWord(token.numberValue)}")
            }
        } else {
            audioManager.playPop()
            val spoken = if (token.bonusXpReward >= NightFireflyEngine.FIREFLY_LETTER_XP) {
                "Chữ ${KnowledgeCatalog.letterSpokenName(token.letterChar)} đom đóm lấp lánh! Cộng ${token.bonusXpReward} điểm!"
            } else {
                KnowledgeCatalog.letterSpokenName(token.letterChar)
            }
            onCollectLetter(
                letter = token.letterChar,
                sourceSpeech = spoken,
                xpDelta = token.bonusXpReward,
            )
            _uiState.update { s ->
                s.copy(droppedTokens = s.droppedTokens.filterNot { it.uid == uid })
            }
        }
    }

    fun onTapTree() {
        val state = _uiState.value
        if (state.phase != WorldPhase.ACTIVE_WORLD || state.isRebirthingTree) return
        onUserMeadowInteraction()
        if (state.isTreeDead) {
            audioManager.playRustle()
            audioManager.speak("Cây héo khô rồi! Bé bấm nút Gieo Hạt Hồi Sinh để trồng mầm non mới nhé!")
            return
        }

        _uiState.update {
            it.copy(
                treeBounceTrigger = it.treeBounceTrigger + 1,
                chameleonColorIdx = (it.chameleonColorIdx + 1) % KnowledgeCatalog.colorNamesVi.size,
            )
        }
        audioManager.playBoing()
        if (state.treeStage.level >= TreeStage.WOODY_MATURE.level && Random.nextInt(3) == 0) {
            audioManager.playWoodpeckerKnock()
            audioManager.speak("Cốc cốc! Bác sĩ gõ kiến bắt sâu bảo vệ lá cây!")
            val firstCanopyCaterpillar = state.ecosystem.creatures.firstOrNull {
                it.kind == EcosystemCreatureKind.INCHWORM &&
                    (it.behavior == CreatureBehaviorState.CLIMBING_TRUNK || it.behavior == CreatureBehaviorState.ATTACKING_TREE)
            }
            if (firstCanopyCaterpillar != null) {
                _uiState.update { s ->
                    s.copy(
                        ecosystem = s.ecosystem.copy(
                            creatures = s.ecosystem.creatures.map { c ->
                                if (c.uid == firstCanopyCaterpillar.uid) {
                                    c.copy(behavior = CreatureBehaviorState.FLEEING, facingRight = !c.isLeftSideOfTree)
                                } else {
                                    c
                                }
                            },
                        ),
                    )
                }
            }
            viewModelScope.launch { repository.saveWorldUpdate(unlockSpecies = SpeciesId.WOODPECKER) }
        } else {
            audioManager.speak("Cây Tri Thức giai đoạn ${state.treeStage.titleVi}!")
        }
    }

    /**
     * Triggered by the friendly "Gieo Hạt Hồi Sinh" button on the dead-tree card:
     * 1. Old withered tree disappears immediately.
     * 2. All active tamed animals transform into the letters of their names and are safely stored for instant recall at Level 7+
     *    (keeping the 3.5x zoomed-in Seedling meadow clean and uncrowded).
     * 3. All wild creatures, bugs, sparrow, and wild frogs scatter outward and leave the frame.
     * 4. Camera zooms smoothly back into the exact Seedling zoom (`3.50f`).
     * 5. A fresh Level 1 Seedling sprouts up from the ground with `hiddenHealth = 100f`.
     */
    fun onReviveDeadTreePressed() {
        val state = _uiState.value
        if (!state.isTreeDead || state.isRebirthingTree) return

        val (rebirthStoredIds, returnedLetters) = TamingCatalog.collectLettersForRebirth(
            activeTamedAnimalIds = state.tamedAnimalIds,
            activeTamedFrogCount = state.tamedFrogCount,
            hasActiveGreenWoodpecker = state.hasTamedGreenWoodpecker,
        )
        // Every recalled frog after tree rebirth starts fresh as Ếch con (bugsEaten = 0)
        val resetFrogEatenCounts = emptyList<Int>()
        val nextStoredFrogCount = maxOf(state.storedTamedFrogCount, state.tamedFrogCount)
        val nextStoredIds = state.storedTamedAnimalIds + rebirthStoredIds
        val nextLetterCounts = state.letterCounts.toMutableMap().apply {
            returnedLetters.forEach { ch ->
                this[ch] = ((this[ch] ?: 0) + 1).coerceAtMost(99)
            }
        }
        val rebirthLetterPops = returnedLetters.take(12).mapIndexed { idx, ch ->
            val col = idx % 6
            val row = idx / 6
            SeedLetterPop(
                uid = nextUid(),
                letterChar = ch,
                normX = (0.16f + col * 0.135f).coerceIn(0.12f, 0.88f),
                normY = (0.64f - row * 0.11f).coerceIn(0.28f, 0.78f),
                lifeSec = 0f,
                maxLifeSec = 1.65f,
            )
        }

        audioManager.playSparkle()
        if (rebirthStoredIds.isNotEmpty()) {
            audioManager.speak("Các bạn thú đã hoá thành chữ cái tên của mình! Khi cây lên cấp 7 bé gọi lại các bạn ấy ngay nhé!")
        } else {
            audioManager.speak("Gieo hạt hồi sinh nào! Mầm non mới sắp mọc lên rồi!")
        }

        _uiState.update { s ->
            val scatteredEco = EcosystemEngine.scatterAllCreatures(s.ecosystem)
            // Tamed frogs have transformed into their name letters; only wild frogs hop off-screen
            val leavingWildFrogs = s.activeFrogs
                .filterNot { it.isTamed }
                .map { f ->
                    f.copy(
                        isAngry = false,
                        angryRemainingSec = 0f,
                        isLeaving = true,
                        leaveTowardRight = f.normX >= TREE_CENTER_X,
                        targetBugUid = null,
                        chaseBugUid = null,
                        chaseTargetX = null,
                        chaseTargetY = null,
                        chaseElapsedSec = 0f,
                        isPreparingAim = false,
                        preAimRemainingSec = 0f,
                        hopCooldownSec = 0.08f,
                    )
                }
            val scatteringBugs = s.activeBugs.map { b ->
                b.copy(
                    onTreeTrunk = false,
                    isPerchedOnTree = false,
                    isApproachingPerch = false,
                    isScatteringAway = true,
                    facingRight = b.normX >= TREE_CENTER_X,
                )
            }
            s.copy(
                isRebirthingTree = true,
                isTreeHiddenForRebirth = true,
                isVinePlanted = false,
                vineGrowthProgress = 0f,
                vineRootSide = -1,
                vineWiggleSec = 0f,
                plantedMushroomTiers = emptySet(),
                mushroomGrowthByTier = emptyMap(),
                lastPlantedMushroomTier = -1,
                treeMushroomGrowth = 0f,
                wasRainingForMushrooms = false,
                cameraZoom = TreeGeometryHelper.cameraZoomForLevel(1),
                treeCameraView = TreeCameraView.LOWER_ROOT,
                previousTreeCameraView = TreeCameraView.LOWER_ROOT,
                ecosystem = scatteredEco,
                activeFrogs = leavingWildFrogs,
                activeBugs = scatteringBugs,
                droppedTokens = emptyList(),
                droppedSeeds = emptyList(),
                fallingFruits = emptyList(),
                numberBags = emptyList(),
                companions = emptyList(),
                wildSquirrel = null,
                squirrelDuel = SquirrelDuelState(),
                tamedSquirrel = null,
                tamedAnimalIds = emptySet(),
                tamedFrogCount = 0,
                hasTamedGreenWoodpecker = false,
                storedTamedAnimalIds = nextStoredIds,
                storedTamedFrogCount = nextStoredFrogCount,
                tamedFrogEatenCounts = resetFrogEatenCounts,
                letterCounts = nextLetterCounts,
                chestLetters = nextLetterCounts.keys,
                seedLetterPops = (s.seedLetterPops + rebirthLetterPops).takeLast(14),
                tamingPanel = TamingPanelState(),
            )
        }

        lastPersistedVineGrowth = 0f
        lastPersistedMushroomGrowthSum = 0f
        viewModelScope.launch {
            // Immediately persist the rebirth letter conversion & vine/mushroom reset so stale items never re-appear
            repository.saveWorldUpdate(
                clearActiveTamedForRebirth = rebirthStoredIds.isNotEmpty() || state.tamedAnimalIds.isNotEmpty() || state.tamedFrogCount > 0 || state.hasTamedGreenWoodpecker,
                addLetters = returnedLetters,
                addStoredTamedAnimalIds = rebirthStoredIds,
                setStoredTamedFrogCount = if (rebirthStoredIds.isNotEmpty() || state.tamedFrogCount > 0) nextStoredFrogCount else null,
                setTamedFrogEatenCounts = if (rebirthStoredIds.isNotEmpty() || state.tamedFrogCount > 0) resetFrogEatenCounts else null,
                resetVineForRebirth = true,
                resetMushroomsForRebirth = true,
            )
            // Wait for scattered creatures to exit frame & camera zoom-in to Seedling framing (3.50x)
            delay(1350L)
            lastStageSeen = TreeStage.SEEDLING
            lastTreeLevelSeen = 1
            nextSequentialDropNumber = 1
            val freshEco = EcosystemState(hiddenHealth = EcosystemEngine.MAX_HIDDEN_HEALTH)
            _uiState.update { s ->
                s.copy(
                    isTreeDead = false,
                    isRebirthingTree = false,
                    isTreeHiddenForRebirth = false,
                    isVinePlanted = false,
                    vineGrowthProgress = 0f,
                    vineRootSide = -1,
                    vineWiggleSec = 0f,
                    plantedMushroomTiers = emptySet(),
                    mushroomGrowthByTier = emptyMap(),
                    lastPlantedMushroomTier = -1,
                    xp = 0,
                    treeLevel = 1,
                    treeStage = TreeStage.SEEDLING,
                    cameraZoom = TreeGeometryHelper.cameraZoomForLevel(1),
                    treeCameraView = TreeCameraView.LOWER_ROOT,
                    previousTreeCameraView = TreeCameraView.LOWER_ROOT,
                    leafCount = TreeStage.SEEDLING.maxLeaves,
                    hiddenHealth = EcosystemEngine.MAX_HIDDEN_HEALTH,
                    ecosystem = freshEco,
                    activeBugs = emptyList(),
                    activeFrogs = emptyList(),
                    companions = emptyList(),
                    frogWaveActive = false,
                    frogsRemainingSec = 0f,
                    fallingLeaves = emptyList(),
                    meadowDamagePatches = emptyList(),
                    meadowRecoveryBoostSec = 0f,
                    treeMushroomGrowth = 0f,
                    wasRainingForMushrooms = false,
                    treeBarkScars = emptyList(),
                    barkWoodChipParticles = emptyList(),
                    treeSproutTrigger = s.treeSproutTrigger + 1,
                    treeBounceTrigger = s.treeBounceTrigger + 1,
                    confettiBurstKey = s.confettiBurstKey + 2,
                    pendingEvolutionGate = null,
                    isEvolutionGateModalOpen = false,
                )
            }
            repository.saveWorldUpdate(resetXpToZero = true, resetVineForRebirth = true)
            audioManager.playCelebrate()
            audioManager.speak("Tuyệt vời! Một mầm non xanh tươi đã mọc lên rồi!")
            spawnWaveAndInitialCritters()
        }
    }

    /**
     * Plants the Climbing Vine Seed ("Hạt Giống Dây Leo") at the left (`-1`) or right (`+1`) root edge
     * of the Lv 8–16 Knowledge Tree, starting growth at `0.16f` with a joyful wiggle & sparkle cue.
     */
    fun plantClimbingVine(rootSide: Int) {
        val state = _uiState.value
        if (state.treeLevel < TreeGeometryHelper.TWO_VIEW_MIN_LEVEL ||
            state.isVinePlanted ||
            state.isTreeDead ||
            state.isRebirthingTree ||
            state.isTreeHiddenForRebirth
        ) {
            return
        }
        val normalizedSide = if (rootSide >= 0) 1 else -1
        val initialGrowth = 0.16f
        lastPersistedVineGrowth = initialGrowth
        val consumeFromPlantingMode = state.seedPlanting.isActive &&
            state.seedPlanting.selectedSeedType == PlantSeedType.CLIMBING_VINE &&
            (state.plantSeedCounts[PlantSeedType.CLIMBING_VINE] ?: 0) > 0
        audioManager.playPop()
        audioManager.playSparkle()
        _uiState.update { s ->
            val nextCounts = if (consumeFromPlantingMode) {
                val cur = s.plantSeedCounts[PlantSeedType.CLIMBING_VINE] ?: 0
                if (cur > 1) s.plantSeedCounts + (PlantSeedType.CLIMBING_VINE to cur - 1)
                else s.plantSeedCounts - PlantSeedType.CLIMBING_VINE
            } else {
                s.plantSeedCounts
            }
            val nextPlanting = if (consumeFromPlantingMode) {
                s.seedPlanting.copy(
                    sparkleTrigger = s.seedPlanting.sparkleTrigger + 1,
                    exitCountdownSec = 0.65f,
                )
            } else {
                s.seedPlanting
            }
            s.copy(
                isVinePlanted = true,
                vineRootSide = normalizedSide,
                vineGrowthProgress = initialGrowth,
                vineWiggleSec = 0.9f,
                vinePlantSparkleTrigger = s.vinePlantSparkleTrigger + 1,
                plantSeedCounts = nextCounts,
                seedPlanting = nextPlanting,
            )
        }
        viewModelScope.launch {
            repository.saveWorldUpdate(
                setVinePlanted = true,
                setVineGrowthProgress = initialGrowth,
                setVineRootSide = normalizedSide,
                plantSeedDeltas = if (consumeFromPlantingMode) mapOf(PlantSeedType.CLIMBING_VINE to -1) else emptyMap(),
            )
        }
    }

    /**
     * Plants a Mushroom Spore Seed ("Hạt Giống Nấm") onto a specific bark tier (`0..5`, covering
     * left, center, and right trunk positions) on the Lv 6–16 Knowledge Tree.
     * Freshly planted mushrooms sprout small (`0f`) and grow to full size over ~2 minutes or
     * immediately after a rain shower.
     */
    fun plantMushroomAtTier(tierIndex: Int) {
        val state = _uiState.value
        if (state.seedPlanting.isActive &&
            state.seedPlanting.selectedSeedType == PlantSeedType.WOOD_SHELF_MUSHROOM &&
            (state.plantSeedCounts[PlantSeedType.WOOD_SHELF_MUSHROOM] ?: 0) <= 0
        ) {
            return
        }
        if (state.treeLevel < 6 ||
            state.isTreeDead ||
            state.isRebirthingTree ||
            state.isTreeHiddenForRebirth ||
            tierIndex in state.plantedMushroomTiers
        ) {
            return
        }
        val allSlots = TreeGeometryHelper.treeMushroomPlatforms(
            treeLevel = state.treeLevel,
            aspectRatio = state.viewportAspectRatio,
            cameraZoom = state.cameraZoom,
            plantedTiers = null,
        )
        val targetSlot = allSlots.firstOrNull { it.tierIndex == tierIndex } ?: return
        val nextPlantedTiers = state.plantedMushroomTiers + tierIndex
        val nextGrowthByTier = state.mushroomGrowthByTier + (tierIndex to 0f)
        val burstSpores = spawnMushroomSporeBurst(targetSlot.worldNormX, targetSlot.worldNormY, count = 5)
        lastPersistedMushroomGrowthSum = nextGrowthByTier.values.sum()
        val consumeFromPlantingMode = state.seedPlanting.isActive &&
            state.seedPlanting.selectedSeedType == PlantSeedType.WOOD_SHELF_MUSHROOM &&
            (state.plantSeedCounts[PlantSeedType.WOOD_SHELF_MUSHROOM] ?: 0) > 0
        val hasMoreSlots = allSlots.any { it.tierIndex !in nextPlantedTiers }

        audioManager.playPop()
        audioManager.playSparkle()
        _uiState.update { s ->
            val curQty = s.plantSeedCounts[PlantSeedType.WOOD_SHELF_MUSHROOM] ?: 0
            val nextQty = if (consumeFromPlantingMode) (curQty - 1).coerceAtLeast(0) else curQty
            val nextCounts = if (!consumeFromPlantingMode) {
                s.plantSeedCounts
            } else if (nextQty > 0) {
                s.plantSeedCounts + (PlantSeedType.WOOD_SHELF_MUSHROOM to nextQty)
            } else {
                s.plantSeedCounts - PlantSeedType.WOOD_SHELF_MUSHROOM
            }
            val nextPlanting = if (consumeFromPlantingMode) {
                s.seedPlanting.copy(
                    lastPlantedWorldX = targetSlot.worldNormX,
                    lastPlantedWorldY = targetSlot.worldNormY,
                    sparkleTrigger = s.seedPlanting.sparkleTrigger + 1,
                    exitCountdownSec = if (nextQty <= 0 || !hasMoreSlots) 0.65f else 0f,
                )
            } else {
                s.seedPlanting
            }
            s.copy(
                plantedMushroomTiers = nextPlantedTiers,
                mushroomGrowthByTier = nextGrowthByTier,
                treeMushroomGrowth = nextGrowthByTier.values.maxOrNull() ?: 0f,
                lastPlantedMushroomTier = tierIndex,
                mushroomPlantSparkleTrigger = s.mushroomPlantSparkleTrigger + 1,
                mushroomBounceById = s.mushroomBounceById + (targetSlot.id to 0.001f),
                mushroomSporeParticles = (s.mushroomSporeParticles + burstSpores).takeLast(32),
                plantSeedCounts = nextCounts,
                seedPlanting = nextPlanting,
            )
        }
        viewModelScope.launch {
            repository.saveWorldUpdate(
                setPlantedMushroomTiers = nextPlantedTiers,
                setMushroomGrowthByTier = nextGrowthByTier,
                plantSeedDeltas = if (consumeFromPlantingMode) mapOf(PlantSeedType.WOOD_SHELF_MUSHROOM to -1) else emptyMap(),
            )
        }
    }

    // Replant / revive tree from Chest or tapped Knowledge Seed
    fun reviveTreeWithSeed() {
        val state = _uiState.value
        if (state.isTreeDead) {
            onReviveDeadTreePressed()
            return
        }
        if (state.chestSeeds <= 0) return
        audioManager.playCelebrate()
        audioManager.speak("Hạt giống thần kỳ giúp Cây Tri Thức xanh tốt và lớn nhanh!")
        _uiState.update {
            val healedEco = EcosystemEngine.healFromFeeding(it.ecosystem)
            it.copy(
                leafCount = it.treeStage.maxLeaves,
                ecosystem = healedEco,
                hiddenHealth = healedEco.hiddenHealth,
                growthBoostSec = it.growthBoostSec + 45f,
                confettiBurstKey = it.confettiBurstKey + 1,
            )
        }
        viewModelScope.launch {
            repository.saveWorldUpdate(xpDelta = 20, seedDelta = -1)
        }
    }

    private fun buildRolledDroppedSeed(
        isTreeDead: Boolean,
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        lane: DepthLane,
    ): DroppedSeed {
        val rolled = MeadowFloraEngine.rollSparrowDropSeed(isTreeDead = isTreeDead, random = Random)
        return DroppedSeed(
            uid = nextUid(),
            kind = rolled.kind,
            normX = x,
            normY = y,
            vx = vx,
            vy = vy,
            depthLane = lane,
            tiltZDeg = MeadowLanePlacer.randomTiltZ(),
            plantSeedType = rolled.plantSeedType,
        )
    }

    /**
     * Enters interactive Seed Planting Mode on the Knowledge Tree meadow, hiding creatures & dropped
     * items and displaying animated guiding arrows for the chosen [seedType].
     */
    fun startSeedPlanting(seedType: PlantSeedType) {
        val state = _uiState.value
        val qty = state.plantSeedCounts[seedType] ?: 0
        if (qty <= 0 || state.isRebirthingTree || state.isTreeHiddenForRebirth) return
        if (state.isTreeDead) {
            audioManager.speak("Cây đang héo rồi, bé hãy hồi sinh cây trước khi gieo hạt mầm nhé!")
            return
        }
        if (state.treeLevel < seedType.minTreeLevel) {
            audioManager.speak("${seedType.titleVi} cần Cây Tri Thức đạt cấp ${seedType.minTreeLevel} mới trồng được nhé!")
            return
        }
        if (seedType == PlantSeedType.CLIMBING_VINE && state.isVinePlanted) {
            audioManager.speak("Cây dây leo đã mọc xanh tốt trên cây rồi!")
            return
        }
        if (seedType == PlantSeedType.WOOD_SHELF_MUSHROOM) {
            val allSlots = TreeGeometryHelper.treeMushroomPlatforms(
                treeLevel = state.treeLevel,
                aspectRatio = state.viewportAspectRatio,
                cameraZoom = state.cameraZoom,
                plantedTiers = null,
            )
            val unplanted = allSlots.filter { it.tierIndex !in state.plantedMushroomTiers }
            if (unplanted.isEmpty()) {
                audioManager.speak("Thân cây đã đầy nấm bệ gỗ rồi!")
                return
            }
        }

        if (state.cameraNav.currentScene != WorldScene.CENTRAL_MEADOW) {
            navigateToScene(WorldScene.CENTRAL_MEADOW)
        }

        val targetView = if (seedType == PlantSeedType.WOOD_SHELF_MUSHROOM && TreeGeometryHelper.isTwoViewLevel(state.treeLevel)) {
            val allSlots = TreeGeometryHelper.treeMushroomPlatforms(
                treeLevel = state.treeLevel,
                aspectRatio = state.viewportAspectRatio,
                cameraZoom = state.cameraZoom,
                plantedTiers = null,
            )
            val panY = TreeGeometryHelper.maxCameraPanY(state.treeLevel)
            val hasLowerUnplanted = allSlots.any { slot ->
                slot.tierIndex !in state.plantedMushroomTiers &&
                    TreeGeometryHelper.worldToScreenNormY(slot.worldNormY, 0f) in 0.10f..0.82f
            }
            val hasUpperUnplanted = allSlots.any { slot ->
                slot.tierIndex !in state.plantedMushroomTiers &&
                    TreeGeometryHelper.worldToScreenNormY(slot.worldNormY, panY) in 0.10f..0.82f
            }
            if (!hasLowerUnplanted && hasUpperUnplanted) TreeCameraView.UPPER_CANOPY else TreeCameraView.LOWER_ROOT
        } else {
            TreeCameraView.LOWER_ROOT
        }

        _uiState.update { s ->
            s.copy(
                treeCameraView = targetView,
                previousTreeCameraView = if (targetView == TreeCameraView.PANORAMA_OVERVIEW) s.previousTreeCameraView else targetView,
                seedPlanting = SeedPlantingSessionState(
                    isActive = true,
                    selectedSeedType = seedType,
                ),
            )
        }
        audioManager.playPop()
        val prompt = when (seedType) {
            PlantSeedType.CLIMBING_VINE -> "Chạm vào mũi tên ở gốc cây để trồng dây leo nhé!"
            PlantSeedType.WOOD_SHELF_MUSHROOM -> "Bé chọn vị trí trên thân cây để trồng nấm bệ gỗ nhé!"
            PlantSeedType.MEADOW_FLOWER -> "Chạm vào thảm cỏ để gieo hoa! Gieo cùng chỗ sẽ thành khóm hoa thật đẹp!"
            PlantSeedType.REED_GRASS -> "Chạm vào thảm cỏ để trồng bông lau đung đưa nhé!"
            PlantSeedType.MEADOW_DANDELION -> "Chạm vào thảm cỏ để gieo hoa bồ công anh nhé!"
        }
        audioManager.speak(prompt)
    }

    fun cancelSeedPlanting() {
        exitSeedPlantingMode()
    }

    private fun exitSeedPlantingMode() {
        if (!_uiState.value.seedPlanting.isActive) return
        pauseState = WorldPauseState(isOverlayPaused = false, resumeGraceRemainingSec = WorldPauseEngine.RESUME_GRACE_SEC)
        _uiState.update { s ->
            s.copy(
                seedPlanting = SeedPlantingSessionState(),
                resumeGraceRemainingSec = pauseState.resumeGraceRemainingSec,
            )
        }
    }

    fun togglePlantingTreeView() {
        val state = _uiState.value
        if (!state.seedPlanting.isActive || !TreeGeometryHelper.isTwoViewLevel(state.treeLevel)) return
        val nextView = if (state.treeCameraView == TreeCameraView.UPPER_CANOPY) {
            TreeCameraView.LOWER_ROOT
        } else {
            TreeCameraView.UPPER_CANOPY
        }
        switchTreeCameraView(nextView)
    }

    fun plantSeedFromModeAtMeadow(normX: Float, normY: Float) {
        val state = _uiState.value
        val session = state.seedPlanting
        val seedType = session.selectedSeedType ?: return
        if (!session.isActive) return
        if (seedType != PlantSeedType.MEADOW_FLOWER &&
            seedType != PlantSeedType.REED_GRASS &&
            seedType != PlantSeedType.MEADOW_DANDELION
        ) {
            return
        }
        val curQty = state.plantSeedCounts[seedType] ?: 0
        if (curQty <= 0) {
            exitSeedPlantingMode()
            return
        }

        val result = MeadowFloraEngine.plantMeadowFlora(
            existing = state.plantedMeadowFlora,
            type = seedType,
            rawNormX = normX,
            rawNormY = normY,
            treeLevel = state.treeLevel,
            aspectRatio = state.viewportAspectRatio,
            nextId = ::nextUid,
            variantSeed = Random.nextInt(1, 10_000),
        )
        val nextQty = (curQty - 1).coerceAtLeast(0)
        audioManager.playPop()
        audioManager.playSparkle()
        if (result.mergedIntoCluster && seedType == PlantSeedType.MEADOW_FLOWER) {
            audioManager.speak("Khóm hoa thêm rực rỡ rồi!")
        }

        _uiState.update { s ->
            val nextCounts = if (nextQty > 0) {
                s.plantSeedCounts + (seedType to nextQty)
            } else {
                s.plantSeedCounts - seedType
            }
            s.copy(
                plantedMeadowFlora = result.flora,
                plantSeedCounts = nextCounts,
                confettiBurstKey = s.confettiBurstKey + 1,
                seedPlanting = s.seedPlanting.copy(
                    lastPlantedWorldX = result.affectedItem.normX,
                    lastPlantedWorldY = result.affectedItem.normY,
                    lastPlantedWasClusterUpgrade = result.mergedIntoCluster,
                    sparkleTrigger = s.seedPlanting.sparkleTrigger + 1,
                    exitCountdownSec = if (nextQty <= 0) 0.65f else 0f,
                ),
            )
        }

        viewModelScope.launch {
            repository.saveWorldUpdate(
                xpDelta = 12,
                plantSeedDeltas = mapOf(seedType to -1),
                setPlantedMeadowFlora = result.flora,
            )
        }
    }

    fun setDayNight(value: Float) {
        val v = value.coerceIn(0f, 1f)
        envCycleState = envCycleState.copy(
            dayNightManualPauseSec = 1.8f,
            dayNightExact = v.toDouble(),
            dayNightIncreasing = when {
                v >= 0.99f -> false
                v <= 0.01f -> true
                else -> envCycleState.dayNightIncreasing
            },
        )
        _uiState.update {
            it.copy(dayNightProgress = v)
        }
        if (v > 0.7f) {
            val currentTreeLevel = _uiState.value.treeLevel
            viewModelScope.launch {
                if (EcosystemEngine.isNightOwlUnlockedForLevel(currentTreeLevel)) {
                    repository.saveWorldUpdate(unlockSpecies = SpeciesId.OWL)
                }
                repository.saveWorldUpdate(unlockSpecies = SpeciesId.FIREFLY)
            }
        }
    }

    fun setWeather(value: Float) {
        val v = value.coerceIn(0f, 1f)
        envCycleState = envCycleState.copy(
            weatherManualPauseSec = 2.0f,
            weatherExact = v.toDouble(),
            weatherAutoPhase = when {
                v > 0.45f -> WeatherAutoPhase.RAIN_CLEARING
                v <= 0.05f -> WeatherAutoPhase.SUNNY
                else -> envCycleState.weatherAutoPhase
            },
            sunnyElapsedSec = if (v <= 0.05f) 0f else envCycleState.sunnyElapsedSec,
        )
        _uiState.update { s ->
            s.copy(
                weatherProgress = v,
                mushroomVisible = v > 0.45f,
                snailTrace = null,
            )
        }
        if (v > 0.55f) {
            viewModelScope.launch {
                repository.saveWorldUpdate(unlockSpecies = SpeciesId.KNOWLEDGE_MUSHROOM)
            }
        }
    }

    fun onTapMushroom() {
        onUserMeadowInteraction()
        audioManager.playPop()
        val state = _uiState.value
        if (state.isTreeDead) {
            audioManager.speak("Nấm Tri Thức cổ vũ bé trồng lại cây nhé!")
            return
        }
        val tuning = state.parentMode.tuning
        val maxMeadowNumbers = tuning.maxNumbersOnMeadowForLevel(state.treeLevel)
        val groundNumbers = state.droppedTokens.filter { it.isNumber }.map { it.numberValue }.toSet()
        val roomLeft = (maxMeadowNumbers - groundNumbers.size).coerceAtLeast(0)
        if (roomLeft <= 0) {
            audioManager.speak("Mặt cỏ đủ $maxMeadowNumbers số rồi! Bé kéo số vào cây trước nhé!")
            return
        }
        val usedOnScreen = groundNumbers + state.activeBugs.filter { it.isWaveBug }.map { it.assignedNumber }.toSet()
        val pickedNumbers = if (tuning.forceNumberRangeMax != null) {
            (1..tuning.forceNumberRangeMax)
                .filterNot { it in usedOnScreen }
                .take(minOf(3, roomLeft))
        } else {
            NumberWavePlanner.planWaveNumbers(
                stage = state.treeStage,
                desiredCount = minOf(3, roomLeft),
                usedOnScreen = usedOnScreen,
                nextSequentialStart = nextSequentialDropNumber,
            )
        }
        if (pickedNumbers.isEmpty()) {
            audioManager.speak("Nấm Tri Thức cổ vũ bé ghép hết số trên cỏ nhé!")
            return
        }
        audioManager.speak("Bụp! Nấm Tri Thức rắc số xuống cỏ!")
        val runningCounts = laneCountsOf(state.droppedTokens, state.droppedSeeds).toMutableMap()
        val runningXByLane = DepthLane.entries.associateWith { lane ->
            state.droppedTokens.filter { it.depthLane == lane }.map { it.normX }.toMutableList()
        }
        val obstacles = buildMeadowObstacles(state)
        val mushroomNumbers = pickedNumbers.mapIndexed { idx, v ->
            val rawX = 0.22f + (idx + 1) * 0.18f
            val lane = MeadowLanePlacer.pickBalancedLane(
                laneCounts = runningCounts,
                preferredX = rawX,
                stage = state.treeStage,
                obstacles = obstacles,
                cameraZoom = state.cameraZoom,
                allowedLanes = tuning.allowedNumberLanes(),
                tokenScale = tuning.numberTokenScaleMultiplier,
            )
            val safeX = MeadowLanePlacer.resolveSafeX(
                rawX = rawX,
                lane = lane,
                stage = state.treeStage,
                existingXInSameLane = runningXByLane[lane].orEmpty(),
                obstacles = obstacles,
                cameraZoom = state.cameraZoom,
                tokenScale = tuning.numberTokenScaleMultiplier,
            )
            runningCounts[lane] = (runningCounts[lane] ?: 0) + 1
            runningXByLane[lane]?.add(safeX)
            DroppedToken(
                uid = nextUid(),
                isNumber = true,
                numberValue = v,
                normX = safeX,
                normY = 0.68f,
                vx = (idx - 1) * 0.14f,
                vy = -0.34f,
                colorIndex = v % 8,
                remainingLifetimeSec = TOKEN_LIFETIME_SEC,
                depthLane = lane,
                tiltZDeg = MeadowLanePlacer.randomTiltZ(),
                isSettled = false,
                showCountingDots = tuning.alwaysShowCountingDots && v in 1..10,
            )
        }
        _uiState.update {
            it.copy(droppedTokens = it.droppedTokens + mushroomNumbers)
        }
    }

    private fun buildMeadowObstacles(state: WorldUiState): List<MeadowObstacle> = buildList {
        // Stationary meadow props only: moving/interacting animals (squirrels, frogs, ecosystem critters)
        // MUST NOT repel numbers so squirrels can touch/probe/pick numbers and frogs can bump/slide them naturally.
        if (state.mushroomVisible) {
            add(MeadowObstacle(normX = 0.39f, lane = DepthLane.BACK, halfWidth = 0.085f))
        }
        // Permanent natural garden boulder beside Knowledge Tree roots across ALL levels (scaled with tree growth)
        val stoneLayout = CameraTransition.stoneLayoutForLevel(state.treeLevel)
        add(MeadowObstacle(normX = stoneLayout.anchorNorm.x, lane = DepthLane.BACK, halfWidth = stoneLayout.obstacleHalfWidth))
        add(MeadowObstacle(normX = stoneLayout.anchorNorm.x, lane = DepthLane.TREE_LEVEL, halfWidth = stoneLayout.obstacleHalfWidth))
        state.companions.forEach { comp ->
            add(MeadowObstacle(normX = comp.normX, lane = DepthLane.TREE_LEVEL, halfWidth = 0.085f))
            add(MeadowObstacle(normX = comp.normX, lane = DepthLane.FOREGROUND, halfWidth = 0.085f))
        }
        state.numberBags.forEach { bag ->
            if (!bag.isDragging) {
                add(MeadowObstacle(normX = bag.normX, lane = bag.depthLane, halfWidth = 0.095f, ownerUid = bag.uid))
            }
        }
    }

    private fun laneCountsOf(
        tokens: List<DroppedToken>,
        seeds: List<DroppedSeed>,
    ): Map<DepthLane, Int> {
        val map = DepthLane.entries.associateWith { 0 }.toMutableMap()
        tokens.forEach { map[it.depthLane] = (map[it.depthLane] ?: 0) + 1 }
        seeds.forEach { map[it.depthLane] = (map[it.depthLane] ?: 0) + 1 }
        return map
    }

    fun updateSlingshotPull(dx: Float, dy: Float) {
        _uiState.update {
            it.copy(
                slingshot = it.slingshot.copy(
                    pullX = dx.coerceIn(-0.14f, 0.14f),
                    pullY = dy.coerceIn(0f, 0.18f),
                ),
            )
        }
    }

    fun releaseSlingshot() {
        val sl = _uiState.value.slingshot
        if (sl.pullY < 0.03f && abs(sl.pullX) < 0.03f) {
            _uiState.update { it.copy(slingshot = sl.copy(pullX = 0f, pullY = 0f)) }
            return
        }
        audioManager.playSlingshotTwang()
        _uiState.update {
            it.copy(
                slingshot = sl.copy(
                    isFlying = true,
                    projectileX = 0.18f,
                    projectileY = 0.56f,
                    vx = (-sl.pullX * 5.2f) + 0.65f,
                    vy = (-sl.pullY * 7.5f) - 0.55f,
                    pullX = 0f,
                    pullY = 0f,
                ),
            )
        }
    }

    fun triggerDandelionBlow() {
        audioManager.playSparkle()
        val chars = KnowledgeCatalog.vietnameseAlphabet29.shuffled().take(3)
        val seeds = chars.mapIndexed { idx, ch ->
            DandelionSeed(
                uid = nextUid(),
                letterChar = ch,
                normX = 0.78f + idx * 0.03f,
                normY = 0.66f,
                vx = -0.14f - idx * 0.04f,
                vy = -0.18f - idx * 0.03f,
            )
        }
        _uiState.update {
            it.copy(dandelionSeeds = (it.dandelionSeeds + seeds).takeLast(6))
        }
        audioManager.speak("Phù! Cánh hoa bồ công anh bay lên trời rồi!")
    }

    fun onTapDandelionSeed(uid: Long) {
        val seed = _uiState.value.dandelionSeeds.find { it.uid == uid } ?: return
        _uiState.update { s ->
            s.copy(
                dandelionSeeds = s.dandelionSeeds.filterNot { it.uid == uid },
                confettiBurstKey = s.confettiBurstKey + 1,
            )
        }
        onCollectLetter(seed.letterChar, sourceSpeech = "Bé bắt được ${KnowledgeCatalog.letterSpokenName(seed.letterChar)}!")
    }

    private fun pickWeightedLetterForState(state: WorldUiState): String =
        LetterDropPlanner.pickWeightedLetter(
            treeLevel = state.treeLevel,
            tamedAnimalIds = state.tamedAnimalIds,
            letterCounts = state.letterCounts,
            preferredTargetId = state.tamingPanel.targetAnimalId.ifBlank { null },
            tamedFrogCount = state.tamedFrogCount,
        )

    private fun ensureTamedCompanionsPresent(
        existing: List<CompanionCritter>,
        tamedAnimalIds: Set<String>,
    ): List<CompanionCritter> {
        val result = existing.toMutableList()
        val presentSpecies = result.map { it.species }.toMutableSet()
        var slot = 0
        tamedAnimalIds.forEach { id ->
            val animal = TamingCatalog.byId(id) ?: return@forEach
            if (animal.species == SpeciesId.SMALL_FROG ||
                animal.species == SpeciesId.WOODPECKER ||
                animal.species == SpeciesId.SQUIRREL
            ) return@forEach
            if (animal.species !in presentSpecies) {
                val occupiedGroundX = result
                    .filter { EntityWorldScaleConfig.anchorFor(it.species) == EntityAnchor.BOTTOM_CENTER }
                    .map { it.normX }
                result += buildTamedCompanionUnderTree(animal, slot, occupiedGroundX)
                presentSpecies += animal.species
            }
            slot++
        }
        return result.takeLast(12)
    }

    private fun buildTamedCompanionUnderTree(
        animal: TameableAnimal,
        slotIdx: Int,
        occupiedGroundX: List<Float> = emptyList(),
    ): CompanionCritter {
        // Place tamed animals harmoniously along the grass beneath the Knowledge Tree, avoiding occupied spots
        val groundSlotsX = listOf(0.26f, 0.74f, 0.34f, 0.66f, 0.18f, 0.82f, 0.41f, 0.59f)
        val isGround = EntityWorldScaleConfig.anchorFor(animal.species) == EntityAnchor.BOTTOM_CENTER
        val preferredX = groundSlotsX[slotIdx % groundSlotsX.size]
        val normX = if (isGround && occupiedGroundX.isNotEmpty()) {
            groundSlotsX.firstOrNull { cx ->
                occupiedGroundX.none { ox -> abs(cx - ox) < 0.14f }
            } ?: groundSlotsX.maxByOrNull { cx ->
                occupiedGroundX.minOf { ox -> abs(cx - ox) }
            } ?: preferredX
        } else {
            preferredX
        }
        val normY = when (animal.species) {
            SpeciesId.PARROT -> 0.48f
            SpeciesId.OWL -> 0.44f
            else -> DepthLane.FOREGROUND.groundY - 0.005f
        }
        return CompanionCritter(
            uid = nextUid(),
            species = animal.species,
            normX = normX,
            normY = normY,
            colorHueIndex = slotIdx % KnowledgeCatalog.colorNamesVi.size,
        )
    }

    private fun onCollectLetter(letter: String, sourceSpeech: String, xpDelta: Int = 5) {
        audioManager.playCelebrate()
        audioManager.speak(sourceSpeech)
        _uiState.update { s ->
            val updatedCounts = s.letterCounts.toMutableMap().apply {
                this[letter] = (this[letter] ?: 0) + 1
            }
            s.copy(
                letterCounts = updatedCounts,
                chestLetters = s.chestLetters + letter,
                chestUnseenCount = s.chestUnseenCount + 1,
                chestNewItemTrigger = s.chestNewItemTrigger + 1,
                confettiBurstKey = s.confettiBurstKey + if (xpDelta >= NightFireflyEngine.FIREFLY_LETTER_XP) 1 else 0,
            )
        }
        viewModelScope.launch {
            repository.saveWorldUpdate(xpDelta = xpDelta, addLetter = letter)
        }
    }

    /** Tapping one of the 4 sky clouds in "Giai Điệu Gọi Mưa" (active health recovery). */
    fun onTapRainMelodyCloud(cloudUid: Long) {
        val state = _uiState.value
        if (state.phase != WorldPhase.ACTIVE_WORLD ||
            state.activeScene != WorldScene.CENTRAL_MEADOW ||
            state.cameraNav.isInputLocked
        ) return

        val result = RainMelodyEngine.onTapCloud(state.rainMelody, cloudUid) ?: return
        when {
            result.completedAllFour -> {
                audioManager.playRainbowRainFanfare()
                result.speechVi?.let { audioManager.speak(it) }
                _uiState.update { s ->
                    val healedHp = (s.ecosystem.hiddenHealth + result.treeHpHeal).coerceIn(0f, 100f)
                    val healedEco = s.ecosystem.copy(hiddenHealth = healedHp)
                    val targetLeaves = (s.treeStage.maxLeaves * healedEco.treeVitality)
                        .toInt()
                        .safeCoerceIn(1, s.treeStage.maxLeaves)
                    s.copy(
                        rainMelody = result.nextState,
                        hiddenHealth = healedHp,
                        ecosystem = healedEco,
                        leafCount = maxOf(s.leafCount, targetLeaves).safeCoerceIn(1, s.treeStage.maxLeaves),
                        treeBounceTrigger = s.treeBounceTrigger + 1,
                        confettiBurstKey = s.confettiBurstKey + 2,
                    )
                }
            }
            result.matched -> {
                result.pentatonicNoteIndex?.let { audioManager.playPentatonicMarimba(it) }
                _uiState.update { s -> s.copy(rainMelody = result.nextState) }
            }
            result.pentatonicNoteIndex != null -> {
                // Re-tapping an already lit cloud playfully replays its pentatonic note
                audioManager.playPentatonicMarimba(result.pentatonicNoteIndex)
            }
            else -> {
                audioManager.playBoing(0)
                result.speechVi?.let { audioManager.speak(it, interrupt = false) }
                _uiState.update { s -> s.copy(rainMelody = result.nextState) }
            }
        }
    }

    /** Updates the nighttime golden finger-flashlight position to reveal hidden rare-letter fireflies. */
    fun onNightFlashlightMove(normX: Float, normY: Float) {
        val state = _uiState.value
        if (state.phase != WorldPhase.ACTIVE_WORLD ||
            state.activeScene != WorldScene.CENTRAL_MEADOW ||
            state.cameraNav.isInputLocked ||
            state.dayNightProgress < NightFireflyEngine.NIGHT_THRESHOLD ||
            state.treeLevel < NightFireflyEngine.MIN_LEVEL ||
            state.isTreeDead
        ) return
        _uiState.update { s ->
            s.copy(
                nightFlashlight = NightFireflyEngine.updateFlashlight(
                    state = s.nightFlashlight,
                    active = true,
                    normX = normX,
                    normY = normY,
                ),
            )
        }
    }

    fun onNightFlashlightEnd() {
        val current = _uiState.value.nightFlashlight
        if (!current.beamActive) return
        _uiState.update { s ->
            s.copy(
                nightFlashlight = NightFireflyEngine.updateFlashlight(
                    state = s.nightFlashlight,
                    active = false,
                ),
            )
        }
    }

    // --- Level 7+ Right-Edge Animal Taming / Summoning 2-Step Panel (Icon Grid -> Spelling Board) ---

    private fun cancelPendingTamingPrompts(resetManualDebounce: Boolean = false) {
        tamingPromptJob?.cancel()
        tamingPromptJob = null
        if (resetManualDebounce) {
            tamingTtsGuard.reset()
        } else {
            tamingTtsGuard.invalidatePending()
        }
    }

    private fun scheduleGentleTamingNextLetterPrompt(
        targetAnimalId: String,
        nextLetter: String?,
    ) {
        cancelPendingTamingPrompts()
        if (nextLetter == null) return
        val scheduledGen = tamingTtsGuard.generation
        tamingPromptJob = viewModelScope.launch {
            delay(tamingTtsGuard.nextLetterDelayMs)
            val live = _uiState.value
            val livePanel = live.tamingPanel
            val liveTarget = TamingCatalog.byId(livePanel.targetAnimalId)
            val liveNext = if (liveTarget != null) {
                TamingCatalog.nextRequiredLetter(liveTarget, livePanel.filledSlots)
            } else {
                null
            }
            val isBoardActive = livePanel.isOpen &&
                livePanel.panelMode == TamingPanelMode.SPELLING &&
                livePanel.successAnimal == null &&
                livePanel.targetAnimalId == targetAnimalId
            if (tamingTtsGuard.shouldDeliverDelayedPrompt(
                    scheduledGen = scheduledGen,
                    scheduledLetter = nextLetter,
                    currentNextLetter = liveNext,
                    isBoardActive = isBoardActive,
                    isGentleMode = live.parentMode == ParentDifficultyMode.GENTLE,
                )
            ) {
                audioManager.speak(TamingCatalog.formatFindLetterPromptVi(nextLetter), interrupt = false)
            }
        }
    }

    fun onReplayTamingNextLetterHint() {
        val state = _uiState.value
        if (state.parentMode != ParentDifficultyMode.GENTLE) return
        val panel = state.tamingPanel
        if (!panel.isOpen || panel.panelMode != TamingPanelMode.SPELLING || panel.successAnimal != null) return
        val target = TamingCatalog.byId(panel.targetAnimalId) ?: return
        val nextLetter = TamingCatalog.nextRequiredLetter(target, panel.filledSlots) ?: return
        if (!tamingTtsGuard.tryAcquireManualReplay(nextLetter, System.currentTimeMillis())) return
        tamingPromptJob?.cancel()
        tamingPromptJob = null
        audioManager.speak(TamingCatalog.formatFindLetterPromptVi(nextLetter), interrupt = true)
    }

    fun openTamingPanel() {
        val state = _uiState.value
        if (!TamingCatalog.isTamingUnlocked(state.treeLevel)) return
        cancelPendingTamingPrompts(resetManualDebounce = true)
        val entries = TamingCatalog.buildGridEntries(
            tamedIds = state.tamedAnimalIds,
            storedTamedIds = state.storedTamedAnimalIds,
            letterCounts = state.letterCounts,
            tamedFrogCount = state.tamedFrogCount,
        )
        val readyCount = entries.count { it.isReadyToSummon }

        audioManager.playPop()
        if (readyCount > 0) {
            audioManager.speak("Chọn bạn thú sáng màu để ghép chữ thuần hoá hoặc triệu hồi nhé!")
        } else if (entries.all { it.isAlreadyTamed }) {
            audioManager.speak("Tuyệt vời! Bé đã thuần hoá tất cả các bạn thú rồi!")
        } else {
            audioManager.speak("Các bạn thú đang bị che màu xám vì chưa đủ chữ cái! Bé rung cây và nhặt thêm chữ nhé!")
        }
        _uiState.update { s ->
            s.copy(
                tamingPanel = TamingPanelState(
                    isOpen = true,
                    panelMode = TamingPanelMode.GRID,
                    targetAnimalId = "",
                    filledSlots = emptyList(),
                    lastFilledSlotIndex = null,
                    lastFilledTrigger = 0,
                    wrongTapLetter = null,
                    wrongTapTrigger = 0,
                    lockedShakeAnimalId = null,
                    lockedShakeTrigger = 0,
                    lockedMissingHintVi = null,
                    successAnimal = null,
                    nextRequiredLetter = null,
                ),
            )
        }
    }

    fun closeTamingPanel() {
        cancelPendingTamingPrompts(resetManualDebounce = true)
        _uiState.update { s ->
            s.copy(
                tamingPanel = s.tamingPanel.copy(
                    isOpen = false,
                    panelMode = TamingPanelMode.GRID,
                    successAnimal = null,
                    lockedShakeAnimalId = null,
                    lockedMissingHintVi = null,
                    nextRequiredLetter = null,
                ),
            )
        }
    }

    fun onSelectTamingGridAnimal(animalId: String) {
        val state = _uiState.value
        val entries = TamingCatalog.buildGridEntries(
            tamedIds = state.tamedAnimalIds,
            storedTamedIds = state.storedTamedAnimalIds,
            letterCounts = state.letterCounts,
            tamedFrogCount = state.tamedFrogCount,
        )
        val entry = entries.find { it.animal.id == animalId } ?: return

        if (entry.isAlreadyTamed) {
            audioManager.playPop()
            audioManager.speak("Bạn ${entry.animal.displayNameVi} đã sống cùng Cây Tri Thức rồi!")
            return
        }

        if (!entry.isReadyToSummon) {
            // Gray-masked (insufficient letters): do NOT open spelling board — shake gently & announce missing letters!
            val hint = TamingCatalog.formatMissingLettersHint(entry.animal, state.letterCounts)
            audioManager.playBoing(0)
            audioManager.speak(hint)
            _uiState.update { s ->
                s.copy(
                    tamingPanel = s.tamingPanel.copy(
                        panelMode = TamingPanelMode.GRID,
                        lockedShakeAnimalId = animalId,
                        lockedShakeTrigger = s.tamingPanel.lockedShakeTrigger + 1,
                        lockedMissingHintVi = hint,
                    ),
                )
            }
            return
        }

        // Full-color (ready): open Spelling Board for this animal!
        cancelPendingTamingPrompts(resetManualDebounce = true)
        val initialSlots = List(entry.animal.requiredLetters.size) { null }
        val firstRequiredLetter = TamingCatalog.nextRequiredLetter(entry.animal, initialSlots)
        audioManager.playPop()
        if (state.parentMode == ParentDifficultyMode.GENTLE && firstRequiredLetter != null) {
            val prompt = TamingCatalog.formatFindLetterPromptVi(firstRequiredLetter)
            if (entry.isStoredRecall) {
                audioManager.speak("Bạn cũ ${entry.animal.displayNameVi} đang chờ! $prompt", interrupt = true)
            } else {
                audioManager.speak(prompt, interrupt = true)
            }
        } else if (entry.isStoredRecall) {
            audioManager.speak("Bạn cũ ${entry.animal.displayNameVi} đang chờ! Bé bấm Gọi lại ngay hoặc ghép chữ nhé!")
        } else {
            audioManager.speak("Ghép chữ để thuần hoá bạn ${entry.animal.displayNameVi} nhé!")
        }
        _uiState.update { s ->
            s.copy(
                tamingPanel = TamingPanelState(
                    isOpen = true,
                    panelMode = TamingPanelMode.SPELLING,
                    targetAnimalId = entry.animal.id,
                    filledSlots = initialSlots,
                    lastFilledSlotIndex = null,
                    lastFilledTrigger = 0,
                    wrongTapLetter = null,
                    wrongTapTrigger = 0,
                    lockedShakeAnimalId = null,
                    lockedShakeTrigger = 0,
                    lockedMissingHintVi = null,
                    successAnimal = null,
                    nextRequiredLetter = firstRequiredLetter,
                ),
            )
        }
    }

    fun returnToTamingGrid() {
        cancelPendingTamingPrompts(resetManualDebounce = true)
        audioManager.playPop()
        _uiState.update { s ->
            s.copy(
                tamingPanel = s.tamingPanel.copy(
                    panelMode = TamingPanelMode.GRID,
                    targetAnimalId = "",
                    filledSlots = emptyList(),
                    wrongTapLetter = null,
                    lockedShakeAnimalId = null,
                    lockedMissingHintVi = null,
                    successAnimal = null,
                    nextRequiredLetter = null,
                ),
            )
        }
    }

    /**
     * Immediately recalls a previously tamed animal that was stored as letters when the dead tree was replanted,
     * preserving its saved evolution progress (e.g. evolved Ếch cụ returns as Ếch cụ).
     */
    fun recallStoredTamedAnimal(animalId: String) {
        cancelPendingTamingPrompts(resetManualDebounce = true)
        val state = _uiState.value
        if (!TamingCatalog.isTamingUnlocked(state.treeLevel)) return
        if (animalId !in state.storedTamedAnimalIds || animalId in state.tamedAnimalIds) return
        val target = TamingCatalog.byId(animalId) ?: return

        val updatedLetterCounts = state.letterCounts.toMutableMap()
        val consumedLetters = mutableListOf<String>()
        val frogCopiesToRecall = if (target.species == SpeciesId.SMALL_FROG) {
            maxOf(1, state.storedTamedFrogCount).coerceAtMost(FrogDuelRules.MAX_TAMED_FROGS)
        } else {
            1
        }
        repeat(frogCopiesToRecall) {
            target.requiredLetters.forEach { req ->
                val cur = updatedLetterCounts[req] ?: 0
                if (cur > 0) {
                    if (cur <= 1) updatedLetterCounts.remove(req) else updatedLetterCounts[req] = cur - 1
                    consumedLetters += req
                }
            }
        }

        val nextTamedIds = state.tamedAnimalIds + target.id
        val nextStoredIds = state.storedTamedAnimalIds - target.id
        var nextFrogCount = state.tamedFrogCount
        var nextStoredFrogCount = state.storedTamedFrogCount
        var recalledFrogs = emptyList<ActiveFrog>()
        var nextFrogEatenCounts = state.tamedFrogEatenCounts
        var tameGreenWp = false
        var activateTamedSquirrel = false
        var newCompanion: CompanionCritter? = null

        when (target.species) {
            SpeciesId.SMALL_FROG -> {
                val targetTotalFrogs = maxOf(state.tamedFrogCount, frogCopiesToRecall)
                    .coerceAtMost(FrogDuelRules.MAX_TAMED_FROGS)
                val existingActiveTamed = state.activeFrogs.count { it.isTamed && !it.isLeaving }
                // Every frog recalled after tree rebirth starts fresh as Ếch con (bugsEaten = 0)
                recalledFrogs = (existingActiveTamed until targetTotalFrogs).map { idx ->
                    spawnTamedFrogInstance(index = idx, bugsEaten = 0)
                }
                nextFrogCount = targetTotalFrogs
                nextStoredFrogCount = 0
                nextFrogEatenCounts = List(targetTotalFrogs) { 0 }
            }
            SpeciesId.WOODPECKER -> {
                tameGreenWp = true
            }
            SpeciesId.SQUIRREL -> {
                activateTamedSquirrel = true
            }
            else -> {
                newCompanion = buildTamedCompanionUnderTree(target, nextTamedIds.size)
            }
        }

        audioManager.playCelebrate()
        if (activateTamedSquirrel) {
            audioManager.speak("Chào mừng bạn cũ Sóc nâu đã trở về ngồi trên tán Cây Tri Thức!")
        } else {
            audioManager.speak("Chào mừng bạn cũ ${target.displayNameVi} đã trở về sống dưới Cây Tri Thức!")
        }

        _uiState.update { s ->
            s.copy(
                letterCounts = updatedLetterCounts,
                chestLetters = updatedLetterCounts.keys,
                tamedAnimalIds = nextTamedIds,
                storedTamedAnimalIds = nextStoredIds,
                storedTamedFrogCount = nextStoredFrogCount,
                tamedFrogCount = nextFrogCount,
                tamedFrogEatenCounts = nextFrogEatenCounts,
                activeFrogs = if (recalledFrogs.isNotEmpty()) s.activeFrogs + recalledFrogs else s.activeFrogs,
                hasTamedGreenWoodpecker = s.hasTamedGreenWoodpecker || tameGreenWp,
                tamedSquirrel = if (activateTamedSquirrel) {
                    s.tamedSquirrel ?: SquirrelEngine.createTamedSquirrelAtCanopy(
                        treeStage = s.treeStage,
                        treeLevel = s.treeLevel,
                        aspectRatio = s.viewportAspectRatio,
                    )
                } else {
                    s.tamedSquirrel
                },
                companions = if (newCompanion != null) (s.companions + newCompanion).takeLast(12) else s.companions,
                confettiBurstKey = s.confettiBurstKey + 2,
                tamingPanel = s.tamingPanel.copy(
                    filledSlots = target.requiredLetters,
                    successAnimal = target,
                    nextRequiredLetter = null,
                ),
            )
        }

        viewModelScope.launch {
            repository.saveWorldUpdate(
                consumeLetters = consumedLetters,
                unlockSpecies = target.species,
                setTamedFrogCountExact = if (target.species == SpeciesId.SMALL_FROG) nextFrogCount else null,
                tameGreenWoodpecker = if (tameGreenWp) true else null,
                addTamedAnimalId = target.id,
                removeStoredTamedAnimalIds = setOf(target.id),
                setStoredTamedFrogCount = if (target.species == SpeciesId.SMALL_FROG) 0 else null,
                setTamedFrogEatenCounts = if (target.species == SpeciesId.SMALL_FROG) nextFrogEatenCounts else null,
            )
        }
    }

    /**
     * Immediately recalls ALL previously tamed animals stored as letters after tree rebirth in one tap.
     */
    fun recallAllStoredTamedAnimals() {
        cancelPendingTamingPrompts(resetManualDebounce = true)
        val state = _uiState.value
        if (!TamingCatalog.isTamingUnlocked(state.treeLevel)) return
        val idsToRecall = state.storedTamedAnimalIds.filter { it !in state.tamedAnimalIds }.toSet()
        if (idsToRecall.isEmpty()) return

        val updatedLetterCounts = state.letterCounts.toMutableMap()
        val consumedLetters = mutableListOf<String>()
        var nextFrogCount = state.tamedFrogCount
        var nextFrogEatenCounts = state.tamedFrogEatenCounts
        val addedFrogs = mutableListOf<ActiveFrog>()
        var tameGreenWp = state.hasTamedGreenWoodpecker
        var activateTamedSquirrel = state.tamedSquirrel != null
        val addedCompanions = mutableListOf<CompanionCritter>()
        var compSlot = state.companions.size

        idsToRecall.forEach { id ->
            val animal = TamingCatalog.byId(id) ?: return@forEach
            val repeatCount = if (animal.species == SpeciesId.SMALL_FROG) {
                maxOf(1, state.storedTamedFrogCount).coerceAtMost(FrogDuelRules.MAX_TAMED_FROGS)
            } else {
                1
            }
            repeat(repeatCount) {
                animal.requiredLetters.forEach { req ->
                    val cur = updatedLetterCounts[req] ?: 0
                    if (cur > 0) {
                        if (cur <= 1) updatedLetterCounts.remove(req) else updatedLetterCounts[req] = cur - 1
                        consumedLetters += req
                    }
                }
            }
            when (animal.species) {
                SpeciesId.SMALL_FROG -> {
                    val targetTotalFrogs = maxOf(nextFrogCount, repeatCount)
                        .coerceAtMost(FrogDuelRules.MAX_TAMED_FROGS)
                    val existingActive = state.activeFrogs.count { it.isTamed && !it.isLeaving } + addedFrogs.size
                    // Every frog recalled after tree rebirth starts fresh as Ếch con (bugsEaten = 0)
                    for (idx in existingActive until targetTotalFrogs) {
                        addedFrogs += spawnTamedFrogInstance(index = idx, bugsEaten = 0)
                    }
                    nextFrogCount = targetTotalFrogs
                    nextFrogEatenCounts = List(targetTotalFrogs) { 0 }
                }
                SpeciesId.WOODPECKER -> {
                    tameGreenWp = true
                }
                SpeciesId.SQUIRREL -> {
                    activateTamedSquirrel = true
                }
                else -> {
                    addedCompanions += buildTamedCompanionUnderTree(animal, compSlot++)
                }
            }
        }

        val nextTamedIds = state.tamedAnimalIds + idsToRecall
        audioManager.playCelebrate()
        audioManager.speak("Tuyệt vời! Tất cả ${idsToRecall.size} bạn thú cũ đã trở về cùng Cây Tri Thức!")

        _uiState.update { s ->
            s.copy(
                letterCounts = updatedLetterCounts,
                chestLetters = updatedLetterCounts.keys,
                tamedAnimalIds = nextTamedIds,
                storedTamedAnimalIds = emptySet(),
                storedTamedFrogCount = 0,
                tamedFrogCount = nextFrogCount,
                tamedFrogEatenCounts = nextFrogEatenCounts,
                activeFrogs = if (addedFrogs.isNotEmpty()) s.activeFrogs + addedFrogs else s.activeFrogs,
                hasTamedGreenWoodpecker = tameGreenWp,
                tamedSquirrel = if (activateTamedSquirrel) {
                    s.tamedSquirrel ?: SquirrelEngine.createTamedSquirrelAtCanopy(
                        treeStage = s.treeStage,
                        treeLevel = s.treeLevel,
                        aspectRatio = s.viewportAspectRatio,
                    )
                } else {
                    s.tamedSquirrel
                },
                companions = (s.companions + addedCompanions).takeLast(12),
                confettiBurstKey = s.confettiBurstKey + 3,
                tamingPanel = TamingPanelState(
                    isOpen = false,
                    panelMode = TamingPanelMode.GRID,
                ),
            )
        }

        viewModelScope.launch {
            repository.saveWorldUpdate(
                consumeLetters = consumedLetters,
                setTamedFrogCountExact = if ("tame_frog" in idsToRecall) nextFrogCount else null,
                tameGreenWoodpecker = if ("tame_woodpecker" in idsToRecall) true else null,
                addTamedAnimalIds = idsToRecall,
                removeStoredTamedAnimalIds = idsToRecall,
                setStoredTamedFrogCount = 0,
                setTamedFrogEatenCounts = if ("tame_frog" in idsToRecall) nextFrogEatenCounts else null,
            )
        }
    }

    fun onTapTamingLetter(letter: String) {
        val state = _uiState.value
        val panel = state.tamingPanel
        if (!panel.isOpen || panel.successAnimal != null) return
        val target = TamingCatalog.byId(panel.targetAnimalId) ?: return
        val normalized = letter.trim().uppercase()
        val isGentleMode = state.parentMode == ParentDifficultyMode.GENTLE

        val displayTray = TamingCatalog.buildDisplayTrayLetters(
            target = target,
            letterCounts = state.letterCounts,
            filledSlots = panel.filledSlots,
            mode = state.parentMode,
        )
        val trayCounts = TamingCatalog.availableTrayLetters(state.letterCounts, panel.filledSlots)
        val isDisplayedInTray = displayTray.any { it.first == normalized }
        val isDisplayedDecoy = isDisplayedInTray && (trayCounts[normalized] ?: 0) <= 0
        if (!isDisplayedInTray) return

        val slotIndex = if (isDisplayedDecoy) {
            -1
        } else {
            TamingCatalog.findNextEmptySlotForLetter(target, panel.filledSlots, normalized)
        }
        if (slotIndex < 0) {
            cancelPendingTamingPrompts()
            audioManager.playBoing()
            if (isDisplayedDecoy) {
                audioManager.speak("Chữ $normalized là chữ nhiễu đó! Bé chú ý đúng chữ và dấu tiếng Việt nhé!")
            }
            _uiState.update { s ->
                s.copy(
                    tamingPanel = s.tamingPanel.copy(
                        wrongTapLetter = normalized,
                        wrongTapTrigger = s.tamingPanel.wrongTapTrigger + 1,
                    ),
                )
            }
            return
        }

        cancelPendingTamingPrompts()
        val updatedSlots = panel.filledSlots.toMutableList().apply {
            while (size < target.requiredLetters.size) add(null)
            this[slotIndex] = normalized
        }
        val nextLetterAfterTap = TamingCatalog.nextRequiredLetter(target, updatedSlots)
        val isComplete = updatedSlots.size == target.requiredLetters.size && updatedSlots.none { it == null }

        if (!isComplete) {
            audioManager.playPop()
            if (isGentleMode) {
                audioManager.playSparkle()
                audioManager.speak(KnowledgeCatalog.letterSpokenName(normalized), interrupt = true)
                scheduleGentleTamingNextLetterPrompt(
                    targetAnimalId = target.id,
                    nextLetter = nextLetterAfterTap,
                )
            } else {
                audioManager.speak(KnowledgeCatalog.letterSpokenName(normalized))
            }
            _uiState.update { s ->
                s.copy(
                    tamingPanel = s.tamingPanel.copy(
                        filledSlots = updatedSlots,
                        lastFilledSlotIndex = slotIndex,
                        lastFilledTrigger = s.tamingPanel.lastFilledTrigger + 1,
                        wrongTapLetter = null,
                        nextRequiredLetter = nextLetterAfterTap,
                    ),
                )
            }
            return
        }

        // Completed all letters! Tame the animal, consume letters, celebrate, and place it under the Knowledge Tree!
        val wasStoredOldFriend = target.id in state.storedTamedAnimalIds
        val updatedLetterCounts = state.letterCounts.toMutableMap()
        target.requiredLetters.forEach { req ->
            val cur = updatedLetterCounts[req] ?: 0
            if (cur <= 1) updatedLetterCounts.remove(req) else updatedLetterCounts[req] = cur - 1
        }
        val nextTamedIds = state.tamedAnimalIds + target.id
        val nextStoredIds = state.storedTamedAnimalIds - target.id

        var nextFrogCount = state.tamedFrogCount
        var nextStoredFrogCount = state.storedTamedFrogCount
        var newFrogs = emptyList<ActiveFrog>()
        var nextFrogEatenCounts = state.tamedFrogEatenCounts
        var tameGreenWp = false
        var activateTamedSquirrel = false
        var newCompanion: CompanionCritter? = null

        when (target.species) {
            SpeciesId.SMALL_FROG -> {
                if (wasStoredOldFriend && state.storedTamedFrogCount > 0) {
                    val targetTotal = maxOf(state.tamedFrogCount, state.storedTamedFrogCount)
                        .coerceAtMost(FrogDuelRules.MAX_TAMED_FROGS)
                    val existingActive = state.activeFrogs.count { it.isTamed && !it.isLeaving }
                    // Every frog recalled after tree rebirth starts fresh as Ếch con (bugsEaten = 0)
                    newFrogs = (existingActive until targetTotal).map { idx ->
                        spawnTamedFrogInstance(index = idx, bugsEaten = 0)
                    }
                    nextFrogCount = targetTotal
                    nextStoredFrogCount = 0
                    nextFrogEatenCounts = List(targetTotal) { 0 }
                } else if (state.tamedFrogCount < FrogDuelRules.MAX_TAMED_FROGS) {
                    val newIdx = state.tamedFrogCount
                    newFrogs = listOf(spawnTamedFrogInstance(index = newIdx, bugsEaten = 0))
                    nextFrogCount = state.tamedFrogCount + 1
                    nextFrogEatenCounts = state.tamedFrogEatenCounts + 0
                }
            }
            SpeciesId.WOODPECKER -> {
                tameGreenWp = true
            }
            SpeciesId.SQUIRREL -> {
                activateTamedSquirrel = true
            }
            else -> {
                newCompanion = buildTamedCompanionUnderTree(target, nextTamedIds.size)
            }
        }

        audioManager.playCelebrate()
        if (activateTamedSquirrel) {
            audioManager.speak("Thuần hoá thành công! Bạn Sóc nâu đã lên sống trên tán Cây Tri Thức và sẽ giúp bé nhặt số nhỏ nhất lên cây!")
        } else {
            audioManager.speak("Thuần hoá thành công! Bạn ${target.displayNameVi} đã về sống dưới Cây Tri Thức!")
        }

        _uiState.update { s ->
            s.copy(
                letterCounts = updatedLetterCounts,
                chestLetters = updatedLetterCounts.keys,
                tamedAnimalIds = nextTamedIds,
                storedTamedAnimalIds = nextStoredIds,
                storedTamedFrogCount = nextStoredFrogCount,
                tamedFrogCount = nextFrogCount,
                tamedFrogEatenCounts = nextFrogEatenCounts,
                activeFrogs = if (newFrogs.isNotEmpty()) s.activeFrogs + newFrogs else s.activeFrogs,
                hasTamedGreenWoodpecker = s.hasTamedGreenWoodpecker || tameGreenWp,
                tamedSquirrel = if (activateTamedSquirrel) {
                    s.tamedSquirrel ?: SquirrelEngine.createTamedSquirrelAtCanopy(
                        treeStage = s.treeStage,
                        treeLevel = s.treeLevel,
                        aspectRatio = s.viewportAspectRatio,
                    )
                } else {
                    s.tamedSquirrel
                },
                companions = if (newCompanion != null) (s.companions + newCompanion).takeLast(12) else s.companions,
                confettiBurstKey = s.confettiBurstKey + 2,
                tamingPanel = s.tamingPanel.copy(
                    filledSlots = updatedSlots,
                    lastFilledSlotIndex = slotIndex,
                    lastFilledTrigger = s.tamingPanel.lastFilledTrigger + 1,
                    successAnimal = target,
                    nextRequiredLetter = null,
                ),
            )
        }

        // Auto-unlock in Creature Journal when child finishes spelling/typing the animal name
        unlockJournalCreatureFromTyping(
            typedWord = target.spellingWordDisplay,
            species = target.species,
            explicitId = target.id,
        )

        viewModelScope.launch {
            repository.saveWorldUpdate(
                xpDelta = 15,
                consumeLetters = target.requiredLetters,
                unlockSpecies = target.species,
                setTamedFrogCountExact = if (target.species == SpeciesId.SMALL_FROG) nextFrogCount else null,
                tameGreenWoodpecker = if (tameGreenWp) true else null,
                addTamedAnimalId = target.id,
                removeStoredTamedAnimalIds = if (wasStoredOldFriend) setOf(target.id) else emptySet(),
                setStoredTamedFrogCount = if (wasStoredOldFriend && target.species == SpeciesId.SMALL_FROG) 0 else null,
                setTamedFrogEatenCounts = if (target.species == SpeciesId.SMALL_FROG) nextFrogEatenCounts else null,
            )
        }
    }

    fun onTapFilledTamingSlot(slotIndex: Int) {
        val state = _uiState.value
        val panel = state.tamingPanel
        if (!panel.isOpen || panel.successAnimal != null) return
        if (slotIndex !in panel.filledSlots.indices || panel.filledSlots[slotIndex] == null) return
        cancelPendingTamingPrompts()
        audioManager.playPop()
        val updatedSlots = panel.filledSlots.toMutableList().apply { this[slotIndex] = null }
        val target = TamingCatalog.byId(panel.targetAnimalId)
        val nextLetter = if (target != null) TamingCatalog.nextRequiredLetter(target, updatedSlots) else null
        _uiState.update { s ->
            s.copy(
                tamingPanel = s.tamingPanel.copy(
                    filledSlots = updatedSlots,
                    nextRequiredLetter = nextLetter,
                ),
            )
        }
        if (state.parentMode == ParentDifficultyMode.GENTLE && target != null) {
            scheduleGentleTamingNextLetterPrompt(target.id, nextLetter)
        }
    }

    fun advanceTamingAfterSuccess() {
        cancelPendingTamingPrompts(resetManualDebounce = true)
        audioManager.playPop()
        _uiState.update { s ->
            s.copy(
                tamingPanel = TamingPanelState(
                    isOpen = true,
                    panelMode = TamingPanelMode.GRID,
                    targetAnimalId = "",
                    filledSlots = emptyList(),
                    successAnimal = null,
                    nextRequiredLetter = null,
                ),
            )
        }
    }

    /**
     * Tapping a letter inside the Wooden Chest ONLY pronounces the letter and reminds the child
     * to use the Taming Spelling Board (unlocked at Lv 7). Single-letter shortcut summoning is
     * intentionally removed so players cannot bypass the Lv 7 taming gate or spelling gameplay.
     */
    fun onTapChestLetter(letter: String) {
        val state = _uiState.value
        val spoken = KnowledgeCatalog.letterSpokenName(letter)
        audioManager.playPop()
        if (TamingCatalog.isTamingUnlocked(state.treeLevel)) {
            audioManager.speak("$spoken! Bé hãy mở Bảng Thuần Hóa để ghép tên bạn thú nhé!")
        } else {
            audioManager.speak("$spoken! Lên cấp 7 bé sẽ dùng chữ này trong Bảng Thuần Hóa bạn thú nhé!")
        }
    }

    fun onTapCompanion(uid: Long) {
        val comp = _uiState.value.companions.find { it.uid == uid } ?: return
        if (comp.species == SpeciesId.CHAMELEON) {
            val nextIdx = (comp.colorHueIndex + 1) % KnowledgeCatalog.colorNamesVi.size
            _uiState.update { s ->
                s.copy(companions = s.companions.map { if (it.uid == uid) it.copy(colorHueIndex = nextIdx) else it })
            }
            audioManager.playPop()
            audioManager.speak(KnowledgeCatalog.colorNamesVi[nextIdx])
        } else {
            audioManager.playSpeciesFeedback(comp.species)
        }
    }

    fun openScenePicker() {
        val state = _uiState.value
        val current = state.cameraNav
        if (current.currentScene == WorldScene.CENTRAL_MEADOW &&
            !TreeGeometryHelper.areSatelliteScenesUnlocked(state.treeLevel)
        ) {
            audioManager.playBoing(0)
            audioManager.speak("Lên cấp ${TreeGeometryHelper.SATELLITE_SCENES_UNLOCK_LEVEL} Cây Non sẽ mở khóa các vùng đất mới cho bé khám phá nhé!")
            return
        }
        val next = CameraNavEngine.openScenePicker(current)
        if (next == current) return
        _uiState.update { s ->
            s.copy(
                cameraNav = next,
                treeCameraView = if (s.treeCameraView == TreeCameraView.PANORAMA_OVERVIEW) TreeCameraView.LOWER_ROOT else s.treeCameraView,
                previousTreeCameraView = if (s.treeCameraView == TreeCameraView.PANORAMA_OVERVIEW) TreeCameraView.LOWER_ROOT else s.previousTreeCameraView,
            )
        }
        syncSkyParrotVoiceEngine()
        audioManager.playPop()
    }

    fun closeScenePicker() {
        val current = _uiState.value.cameraNav
        val next = CameraNavEngine.closeScenePicker(current)
        if (next == current) return
        _uiState.update { it.copy(cameraNav = next) }
        syncSkyParrotVoiceEngine()
        audioManager.playPop()
    }

    fun toggleScenePicker() {
        val current = _uiState.value.cameraNav
        if (current.isTransitioning) return
        if (current.isScenePickerOpen) {
            closeScenePicker()
        } else {
            openScenePicker()
        }
    }

    fun navigateToScene(scene: WorldScene) {
        val current = _uiState.value.cameraNav
        if (current.isTransitioning) return
        val next = CameraNavEngine.startNavigation(current, scene)
        if (next == current) return
        _uiState.update { s ->
            val resetTreeView = scene != WorldScene.CENTRAL_MEADOW || s.treeCameraView == TreeCameraView.PANORAMA_OVERVIEW
            s.copy(
                cameraNav = next,
                treeCameraView = if (resetTreeView) TreeCameraView.LOWER_ROOT else s.treeCameraView,
                previousTreeCameraView = if (resetTreeView) TreeCameraView.LOWER_ROOT else s.previousTreeCameraView,
            )
        }
        syncSkyParrotVoiceEngine()
        if (scene != current.currentScene) {
            audioManager.playSwoosh()
            audioManager.speak(scene.titleVi)
        } else {
            audioManager.playPop()
        }
    }

    // --- Offline Helium Parrot Mimic (SKY_OF_KNOWLEDGE) ---

    fun onAppPaused() {
        isActivityPaused = true
        bgmPlayer.onAppPaused()
        sensorManager.stop()
        blowDetector.stop()
        parrotVoiceEngine.stopAll()
        _uiState.update { s ->
            s.copy(skyParrot = SkyParrotEngine.resetTransientAudioState(s.skyParrot))
        }
    }

    fun onAppResumed() {
        isActivityPaused = false
        bgmPlayer.onAppResumed()
        sensorManager.start()
        syncSkyParrotVoiceEngine()
    }

    fun onUserTouchInteraction() {
        bgmPlayer.onUserInteraction()
    }

    fun setSkyMicPermissionGranted(granted: Boolean) {
        if (_uiState.value.skyParrot.isMicPermissionGranted != granted) {
            _uiState.update { s ->
                s.copy(skyParrot = s.skyParrot.copy(isMicPermissionGranted = granted))
            }
        }
        syncSkyParrotVoiceEngine()
    }

    private fun syncSkyParrotVoiceEngine() {
        val s = _uiState.value
        val nav = s.cameraNav
        val hasRuntimeMicPermission = runCatching {
            ContextCompat.checkSelfPermission(
                getApplication(),
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        val shouldListen = !isActivityPaused &&
            s.phase == WorldPhase.ACTIVE_WORLD &&
            nav.currentScene == WorldScene.SKY_OF_KNOWLEDGE &&
            nav.targetScene == WorldScene.SKY_OF_KNOWLEDGE &&
            !nav.isTransitioning &&
            !nav.isScenePickerOpen &&
            !s.isOverlayPaused &&
            s.skyParrot.isMicPermissionGranted &&
            hasRuntimeMicPermission

        bgmPlayer.setPausedForMicrophone(shouldListen)
        if (shouldListen) {
            parrotVoiceEngine.startListening()
        } else {
            parrotVoiceEngine.stopAll()
            if (s.skyParrot.phase != SkyParrotPhase.IDLE_GLIDING ||
                s.skyParrot.micLevel > 0f ||
                s.skyParrot.playbackLevel > 0f ||
                s.skyParrot.cloudPartOffset > 0f
            ) {
                _uiState.update { cur ->
                    cur.copy(skyParrot = SkyParrotEngine.resetTransientAudioState(cur.skyParrot))
                }
            }
        }
    }

    fun onTapSkyParrot() {
        val state = _uiState.value
        if (state.cameraNav.isInputLocked || state.cameraNav.currentScene != WorldScene.SKY_OF_KNOWLEDGE) return
        parrotVoiceEngine.notifyExternalSoundCooldown(0.45f)
        _uiState.update { s ->
            s.copy(skyParrot = SkyParrotEngine.onTapParrot(s.skyParrot))
        }
        audioManager.playParrotChirp()
    }

    fun onTapSkyMusicBubble(bubbleUid: Long) {
        val state = _uiState.value
        if (state.cameraNav.isInputLocked || state.cameraNav.currentScene != WorldScene.SKY_OF_KNOWLEDGE) return
        val result = SkyParrotEngine.popBubble(
            state = state.skyParrot,
            bubbleUid = bubbleUid,
            nextUid = { nextUid() },
        ) ?: return

        parrotVoiceEngine.notifyExternalSoundCooldown(0.35f)
        audioManager.playBubblePopNote(result.poppedBubble.colorIndex)
        _uiState.update { s ->
            applySatelliteRewardsToState(
                s = s.copy(skyParrot = result.nextState),
                xpDelta = result.xpReward,
                awardedLetter = null,
                treeHpHeal = 0f,
            )
        }
        if (result.xpReward > 0) {
            viewModelScope.launch {
                repository.saveWorldUpdate(xpDelta = result.xpReward)
            }
        }
    }

    fun selectScene(scene: WorldScene) {
        navigateToScene(scene)
    }

    // --- Sprint A1: 2-View Vertical Tree Camera (LOWER_ROOT <-> UPPER_CANOPY) & PANORAMA_OVERVIEW ---

    fun toggleTreeCameraView() {
        val state = _uiState.value
        val nextView = when (state.treeCameraView) {
            TreeCameraView.LOWER_ROOT -> TreeCameraView.UPPER_CANOPY
            TreeCameraView.UPPER_CANOPY -> TreeCameraView.LOWER_ROOT
            TreeCameraView.PANORAMA_OVERVIEW -> TreeCameraView.LOWER_ROOT
        }
        switchTreeCameraView(nextView)
    }

    fun switchTreeCameraView(targetView: TreeCameraView) {
        if (targetView == TreeCameraView.PANORAMA_OVERVIEW) {
            enterPanoramaOverview()
            return
        }
        val state = _uiState.value
        if (state.cameraNav.currentScene != WorldScene.CENTRAL_MEADOW || state.cameraNav.isTransitioning) return
        if (!TreeGeometryHelper.isTwoViewLevel(state.treeLevel)) return
        if (state.isTreeDead || state.isRebirthingTree) return
        val isMinigameActive = FrogDuelRules.isDuelActive(state.activeFrogs) ||
            state.squirrelDuel.isActive ||
            state.eagleMinigame.isActive
        if (isMinigameActive) return
        if (state.treeCameraView == targetView) return

        val nextBounds = BugFlightEngine.flightBoundsFor(
            treeLevel = state.treeLevel,
            treeStage = state.treeStage,
            treeCameraView = targetView,
        )
        _uiState.update { s ->
            val retargetedBugs = s.activeBugs.map { bug ->
                if (bug.onTreeTrunk || bug.isPerchedOnTree || bug.isScatteringAway || bug.lockedByFrogUid != null) {
                    bug
                } else {
                    BugFlightEngine.retargetBugIntoBounds(bug, nextBounds)
                }
            }
            s.copy(
                treeCameraView = targetView,
                previousTreeCameraView = targetView,
                activeBugs = retargetedBugs,
            )
        }
        audioManager.playSwoosh()
    }

    fun enterPanoramaOverview() {
        val state = _uiState.value
        if (state.cameraNav.currentScene != WorldScene.CENTRAL_MEADOW || state.cameraNav.isTransitioning) return
        if (!TreeGeometryHelper.isTwoViewLevel(state.treeLevel)) return
        if (state.isTreeDead || state.isRebirthingTree) return
        val isMinigameActive = FrogDuelRules.isDuelActive(state.activeFrogs) ||
            state.squirrelDuel.isActive ||
            state.eagleMinigame.isActive
        if (isMinigameActive) return
        if (state.treeCameraView == TreeCameraView.PANORAMA_OVERVIEW) return

        val returnView = if (state.treeCameraView == TreeCameraView.UPPER_CANOPY) {
            TreeCameraView.UPPER_CANOPY
        } else {
            TreeCameraView.LOWER_ROOT
        }
        _uiState.update { s ->
            s.copy(
                treeCameraView = TreeCameraView.PANORAMA_OVERVIEW,
                previousTreeCameraView = returnView,
                cameraNav = CameraNavEngine.closeScenePicker(s.cameraNav),
            )
        }
        audioManager.playPop()
    }

    fun exitPanoramaOverview(forceLowerRoot: Boolean = false) {
        val state = _uiState.value
        if (state.evolutionCelebration != null) return
        if (state.treeCameraView != TreeCameraView.PANORAMA_OVERVIEW) return
        val targetView = if (forceLowerRoot) {
            TreeCameraView.LOWER_ROOT
        } else {
            TreeGeometryHelper.resolveCameraViewForLevel(state.previousTreeCameraView, state.treeLevel)
                .takeUnless { it == TreeCameraView.PANORAMA_OVERVIEW }
                ?: TreeCameraView.LOWER_ROOT
        }
        _uiState.update { s ->
            s.copy(
                treeCameraView = targetView,
                previousTreeCameraView = targetView,
            )
        }
        audioManager.playPop()
    }

    fun onTapBoulevardCar(carUid: Long) {
        val state = _uiState.value
        if (state.cameraNav.isInputLocked || state.cameraNav.currentScene != WorldScene.CROSSROADS_OF_KNOWLEDGE) return
        val result = BoulevardColorEngine.onTapCar(
            state = state.boulevard,
            carUid = carUid,
            parentMode = state.parentMode,
            treeLevel = state.treeLevel,
        ) ?: return

        val awardedLetter = if (result.earnedLetterSeed) pickWeightedLetterForState(state) else null
        val updatedBoulevard = if (awardedLetter != null) {
            result.nextState.copy(
                lastAwardedLetter = awardedLetter,
                seedRewardBannerSec = 3.2f,
            )
        } else {
            result.nextState
        }

        _uiState.update { s ->
            applySatelliteRewardsToState(
                s = s.copy(
                    boulevard = updatedBoulevard,
                    confettiBurstKey = if (result.matchedTarget) s.confettiBurstKey + 1 else s.confettiBurstKey,
                ),
                xpDelta = result.xpReward,
                awardedLetter = awardedLetter,
                treeHpHeal = 0f,
            )
        }

        if (result.matchedTarget) {
            audioManager.playCarHorn()
            if (result.earnedLetterSeed && awardedLetter != null) {
                audioManager.playCelebrate()
                audioManager.speak(
                    "Đúng rồi! Ô tô màu ${result.previousTargetColor.shortNameVi}! Bé nhận được Hạt Chữ ${KnowledgeCatalog.letterSpokenName(awardedLetter)} mang về Cây Tri Thức!",
                )
            } else if (result.roundCompleted) {
                audioManager.playCelebrate()
                audioManager.speak(
                    "Đúng rồi! Ô tô màu ${result.previousTargetColor.shortNameVi}! ${BoulevardColorEngine.missionSpeechVi(updatedBoulevard)}",
                )
            } else {
                audioManager.playSparkle()
                audioManager.speak(
                    "Đúng rồi! Ô tô màu ${result.previousTargetColor.shortNameVi}! ${BoulevardColorEngine.missionSpeechVi(updatedBoulevard)}",
                )
            }
            if (result.xpReward > 0 || awardedLetter != null) {
                viewModelScope.launch {
                    repository.saveWorldUpdate(
                        xpDelta = result.xpReward,
                        addLetter = awardedLetter,
                    )
                }
            }
        } else if (result.tappedCar.color != result.previousTargetColor) {
            audioManager.playPop()
            audioManager.speak(
                "Đây là ô tô màu ${result.tappedCar.color.shortNameVi}, mình tìm màu ${result.previousTargetColor.shortNameVi} nhé!",
            )
        } else {
            audioManager.playCarHorn()
        }
    }

    fun onTapBoulevardPrompt() {
        val state = _uiState.value
        if (state.cameraNav.isInputLocked || state.cameraNav.currentScene != WorldScene.CROSSROADS_OF_KNOWLEDGE) return
        audioManager.playPop()
        audioManager.speak(BoulevardColorEngine.missionSpeechVi(state.boulevard))
    }

    fun onTapStreamFrog(frogUid: Long) {
        val state = _uiState.value
        if (state.cameraNav.isInputLocked || state.cameraNav.currentScene != WorldScene.STREAM_OF_KNOWLEDGE) return
        val result = StreamMeadowEngine.onTapFrog(
            state = state.streamMeadow,
            frogUid = frogUid,
            nextUid = { nextUid() },
            aspectRatio = state.viewportAspectRatio,
        ) ?: return

        val totalXp = result.stepXp + result.completionXp
        _uiState.update { s ->
            applySatelliteRewardsToState(
                s = s.copy(
                    streamMeadow = result.nextState,
                    confettiBurstKey = if (result.roundCompleted) s.confettiBurstKey + 1 else s.confettiBurstKey,
                ),
                xpDelta = totalXp,
                awardedLetter = null,
                treeHpHeal = result.treeHpHeal,
            )
        }

        if (result.roundCompleted) {
            audioManager.playWaterSplash()
            audioManager.playCelebrate()
        } else if (result.matched) {
            if (result.playSplash) audioManager.playWaterSplash()
            audioManager.playFrogCroak(isLarge = result.tappedFrog.isLarge)
        } else {
            if (result.playSplash) audioManager.playWaterSplash()
            audioManager.playBoing(0)
        }
        result.speechVi?.let { audioManager.speak(it) }

        if (totalXp > 0) {
            viewModelScope.launch {
                repository.saveWorldUpdate(xpDelta = totalXp)
            }
        }
    }

    fun onSelectStreamCountAnswer(chosenNumber: Int) {
        val state = _uiState.value
        if (state.cameraNav.isInputLocked || state.cameraNav.currentScene != WorldScene.STREAM_OF_KNOWLEDGE) return
        val result = StreamMeadowEngine.onSelectGrassCountAnswer(
            state = state.streamMeadow,
            chosenNumber = chosenNumber,
            nextUid = { nextUid() },
        )
        _uiState.update { s ->
            applySatelliteRewardsToState(
                s = s.copy(
                    streamMeadow = result.nextState,
                    confettiBurstKey = if (result.roundCompleted) s.confettiBurstKey + 1 else s.confettiBurstKey,
                ),
                xpDelta = result.completionXp,
                awardedLetter = null,
                treeHpHeal = result.treeHpHeal,
            )
        }
        if (result.matched) {
            audioManager.playWaterSplash()
            audioManager.playCelebrate()
            if (result.completionXp > 0) {
                viewModelScope.launch {
                    repository.saveWorldUpdate(xpDelta = result.completionXp)
                }
            }
        } else {
            audioManager.playBoing(0)
        }
        if (result.speechVi.isNotBlank()) {
            audioManager.speak(result.speechVi)
        }
    }

    fun onTapStreamPrompt() {
        val state = _uiState.value
        if (state.cameraNav.isInputLocked || state.cameraNav.currentScene != WorldScene.STREAM_OF_KNOWLEDGE) return
        audioManager.playPop()
        audioManager.speak(StreamMeadowEngine.missionSpeechVi(state.streamMeadow))
    }

    fun onSwitchStreamBank() {
        val state = _uiState.value
        if (state.cameraNav.isInputLocked || state.cameraNav.currentScene != WorldScene.STREAM_OF_KNOWLEDGE) return
        val res = StreamMeadowEngine.requestBankSwitch(
            state = state.streamMeadow,
            treeLevel = state.treeLevel,
            parentMode = state.parentMode,
            aspectRatio = state.viewportAspectRatio,
        ) { nextUid() }
        if (res.lockedSpeechVi != null) {
            _uiState.update { it.copy(streamMeadow = res.nextState) }
            audioManager.playBoing(0)
            audioManager.speak(res.lockedSpeechVi)
            return
        }
        if (!res.started) return
        _uiState.update { it.copy(streamMeadow = res.nextState) }
        audioManager.playWaterSplash()
        audioManager.speak(StreamMeadowEngine.missionSpeechVi(res.nextState), interrupt = false)
    }

    fun onTapStreamAquaticCreature(creatureUid: Long) {
        val state = _uiState.value
        if (state.cameraNav.isInputLocked || state.cameraNav.currentScene != WorldScene.STREAM_OF_KNOWLEDGE) return
        val result = StreamMeadowEngine.onTapAquaticCreature(state.streamMeadow, creatureUid) { nextUid() } ?: return
        _uiState.update { it.copy(streamMeadow = result.nextState) }
        audioManager.playWaterSplash()
        audioManager.speak(result.speechVi)
    }

    private fun applySatelliteRewardsToState(
        s: WorldUiState,
        xpDelta: Int,
        awardedLetter: String?,
        treeHpHeal: Float,
    ): WorldUiState {
        var next = s
        if (xpDelta > 0) {
            val newXp = s.xp + xpDelta
            val newLevel = resolveLevelWithEvolutionGate(
                currentLevel = s.treeLevel,
                hasPendingGate = s.pendingEvolutionGate != null,
                candidateXp = newXp,
            )
            val newStage = TreeGeometryHelper.specForLevel(newLevel).stage
            val leveledUp = newLevel > s.treeLevel
            val ecoAfterLevel = if (leveledUp) {
                EcosystemEngine.onTreeLevelChanged(s.ecosystem, newLevel)
            } else {
                s.ecosystem
            }
            next = next.copy(
                xp = newXp,
                treeLevel = newLevel,
                treeStage = newStage,
                ecosystem = ecoAfterLevel,
                hiddenHealth = ecoAfterLevel.hiddenHealth,
                tamedSquirrel = if (leveledUp) {
                    SquirrelEngine.clampTamedCooldownForLevel(s.tamedSquirrel, newLevel)
                } else {
                    s.tamedSquirrel
                },
                leafCount = if (newStage != s.treeStage) newStage.maxLeaves else s.leafCount,
            )
        }
        if (treeHpHeal > 0f && !next.isTreeDead) {
            val healedHp = (next.ecosystem.hiddenHealth + treeHpHeal).coerceAtMost(EcosystemEngine.MAX_HIDDEN_HEALTH)
            val healedEco = next.ecosystem.copy(hiddenHealth = healedHp)
            val healedLeaves = (next.leafCount + 4).coerceAtMost(next.treeStage.maxLeaves)
            next = next.copy(
                ecosystem = healedEco,
                hiddenHealth = healedHp,
                leafCount = healedLeaves,
            )
        }
        if (awardedLetter != null) {
            val key = awardedLetter.trim().uppercase()
            val updatedCounts = next.letterCounts.toMutableMap()
            updatedCounts[key] = ((updatedCounts[key] ?: 0) + 1).coerceAtMost(99)
            next = next.copy(
                letterCounts = updatedCounts,
                chestLetters = updatedCounts.keys,
                chestUnseenCount = (next.chestUnseenCount + 1).coerceAtMost(99),
                chestNewItemTrigger = next.chestNewItemTrigger + 1,
            )
        }
        return next
    }

    fun markSpeciesSpokenMastered(species: SpeciesId) {
        audioManager.playCelebrate()
        audioManager.speak("Giỏi quá! Bé đọc đúng ${species.nameVi} rồi!")
        _uiState.update {
            it.copy(
                confettiBurstKey = it.confettiBurstKey + 1,
                spokenMasteredSpecies = it.spokenMasteredSpecies + species,
            )
        }
        viewModelScope.launch {
            repository.saveWorldUpdate(
                xpDelta = 15,
                unlockSpecies = species,
                masterSpokenSpecies = species,
            )
        }
    }

    /**
     * Awards `+15 XP`, persists both `spokenMasteredSpecies` and `unlockedSongEntryIds` so the
     * Golden Music Note badge lights up on the creature card, plays celebratory fanfare, and
     * invokes [onTriggerAnimalSongReward] ready for Prompt V-3's musical song reward.
     */
    fun onJournalSpeciesSpoken(
        speciesId: SpeciesId?,
        entryId: String,
    ) {
        audioManager.playCelebrate()
        _uiState.update { current ->
            current.copy(
                confettiBurstKey = current.confettiBurstKey + 1,
                spokenMasteredSpecies = if (speciesId != null) {
                    current.spokenMasteredSpecies + speciesId
                } else {
                    current.spokenMasteredSpecies
                },
                unlockedSongEntryIds = if (entryId.isNotBlank()) {
                    current.unlockedSongEntryIds + entryId
                } else {
                    current.unlockedSongEntryIds
                },
            )
        }
        viewModelScope.launch {
            repository.saveWorldUpdate(
                xpDelta = 15,
                unlockSpecies = speciesId,
                masterSpokenSpecies = speciesId,
                unlockSongEntryId = entryId.takeIf { it.isNotBlank() },
            )
        }
        onTriggerAnimalSongReward(speciesId = speciesId, entryId = entryId)
    }

    /**
     * Clean reward hook ready for Prompt V-3's full animal song playback when a creature is
     * spoken-mastered with the Parrot in the Creature Journal.
     */
    fun onTriggerAnimalSongReward(
        speciesId: SpeciesId?,
        entryId: String,
    ) {
        // Play a warm golden sparkle arpeggio as immediate musical delight; Prompt V-3 plugs
        // the full per-species animal song synthesizer right into this hook.
        @Suppress("UNUSED_EXPRESSION")
        speciesId
        @Suppress("UNUSED_EXPRESSION")
        entryId
        audioManager.playSparkle()
    }

    fun onOpenChest() {
        audioManager.playChestOpen()
        _uiState.update { it.copy(chestUnseenCount = 0) }
        viewModelScope.launch { repository.clearChestUnseenCount() }
    }

    fun setProfileName(name: String) {
        _uiState.update { it.copy(profileName = name.take(24)) }
        viewModelScope.launch { repository.setProfileName(name) }
    }

    fun selectAvatar(species: SpeciesId) {
        audioManager.playBoing()
        audioManager.speak(species.soundPhrase)
        viewModelScope.launch { repository.setAvatar(species) }
    }

    fun pickAvatarPhoto(uri: Uri) {
        viewModelScope.launch {
            val savedPath = savePickedAvatarPhoto(getApplication(), uri)
            if (savedPath != null) {
                audioManager.playSparkle()
                repository.setCustomAvatarPath(savedPath)
            }
        }
    }

    fun setTtsEnabled(enabled: Boolean) {
        audioManager.ttsEnabled = enabled
        viewModelScope.launch { repository.setTtsEnabled(enabled) }
    }

    fun setSfxEnabled(enabled: Boolean) {
        audioManager.sfxEnabled = enabled
        viewModelScope.launch { repository.setSfxEnabled(enabled) }
    }

    fun setVoiceVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        audioManager.voiceVolume = v
        _uiState.update { it.copy(voiceVolume = v) }
        viewModelScope.launch { repository.setVoiceVolume(v) }
    }

    fun setMusicVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        audioManager.musicVolume = v
        _uiState.update { it.copy(musicVolume = v) }
        viewModelScope.launch { repository.setMusicVolume(v) }
    }

    fun setBgmEnabled(enabled: Boolean) {
        bgmPlayer.setEnabled(enabled)
        _uiState.update { it.copy(bgmEnabled = enabled) }
        viewModelScope.launch { repository.setBgmEnabled(enabled) }
    }

    fun toggleBgm() {
        setBgmEnabled(!_uiState.value.bgmEnabled)
    }

    fun setBgmVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        bgmPlayer.setVolume(v)
        _uiState.update { it.copy(bgmVolume = v) }
        viewModelScope.launch { repository.setBgmVolume(v) }
    }

    fun setParentMode(mode: ParentDifficultyMode) {
        val tuning = DifficultyTuningCatalog.forMode(mode)
        gentleHintTracker = GentleHintTracker()
        val cur = _uiState.value
        val inLiveMeadow = cur.phase == WorldPhase.ACTIVE_WORLD &&
            cur.activeScene == WorldScene.CENTRAL_MEADOW &&
            !cur.isTreeDead &&
            !cur.isRebirthingTree &&
            !FrogDuelRules.isDuelActive(cur.activeFrogs) &&
            !cur.squirrelDuel.isActive

        _uiState.update { s ->
            val flooredHealth = if (!s.isTreeDead && s.hiddenHealth < tuning.minHiddenHealthFloor) {
                tuning.minHiddenHealthFloor
            } else {
                s.hiddenHealth
            }
            val flooredEco = if (!s.isTreeDead && s.ecosystem.hiddenHealth < tuning.minHiddenHealthFloor) {
                s.ecosystem.copy(hiddenHealth = tuning.minHiddenHealthFloor)
            } else {
                s.ecosystem
            }
            val syncedBoulevard = BoulevardColorEngine.syncForDifficulty(s.boulevard, mode, s.treeLevel)
            val syncedStream = StreamMeadowEngine.buildRound(
                parentMode = mode,
                treeLevel = s.treeLevel,
                roundNumber = 1,
                startUid = nextUid(),
            )
            if (inLiveMeadow) {
                val nonWaveBugs = s.activeBugs.filter { !it.isWaveBug && !it.isFakeDecoyBee }
                val nonNumberTokens = s.droppedTokens.filterNot { it.isNumber }
                val rebuilt = buildLessonWave(
                    treeLevel = s.treeLevel,
                    dayNight = s.dayNightProgress,
                    weather = s.weatherProgress,
                    parentMode = mode,
                    waveIndex = lessonWaveCounter,
                    maxAllowed = (FrogDuelRules.MAX_ACTIVE_BUGS_ON_SCREEN - nonWaveBugs.size).coerceAtLeast(1),
                    existingBugs = nonWaveBugs,
                    groundTokens = nonNumberTokens,
                )
                activeWaveHasStarted = rebuilt.bugs.isNotEmpty()
                waveNumbersLostToWind = 0
                s.copy(
                    parentMode = mode,
                    gentleHintTokenUid = null,
                    gentleHaloTokenUid = null,
                    hiddenHealth = flooredHealth,
                    ecosystem = flooredEco,
                    boulevard = syncedBoulevard,
                    streamMeadow = syncedStream,
                    rainMelody = s.rainMelody.copy(clouds = emptyList(), nextOrderIndex = 0),
                    activeBugs = FrogDuelRules.capBugsOnScreen(nonWaveBugs + rebuilt.bugs),
                    droppedTokens = nonNumberTokens,
                    currentFeedRule = rebuilt.feedRule,
                    waveTotalNumbers = rebuilt.totalPlanned.coerceAtLeast(1),
                    waveClearedNumbers = 0,
                )
            } else {
                s.copy(
                    parentMode = mode,
                    gentleHintTokenUid = null,
                    gentleHaloTokenUid = null,
                    hiddenHealth = flooredHealth,
                    ecosystem = flooredEco,
                    boulevard = syncedBoulevard,
                    streamMeadow = syncedStream,
                    rainMelody = s.rainMelody.copy(clouds = emptyList(), nextOrderIndex = 0),
                    droppedTokens = s.droppedTokens.map { t ->
                        if (t.isNumber) {
                            t.copy(showCountingDots = tuning.alwaysShowCountingDots && t.numberValue in 1..10)
                        } else {
                            t
                        }
                    },
                )
            }
        }
        audioManager.playPop()
        if (inLiveMeadow && _uiState.value.currentFeedRule == FeedRuleMode.DESCENDING) {
            audioManager.speak("Cây muốn ăn số LỚN NHẤT trước nhé!")
        }
        viewModelScope.launch { repository.setParentMode(mode) }
    }

    fun setParentPin(pin: String) {
        if (pin.length == 4 && pin.all(Char::isDigit)) {
            audioManager.playSparkle()
            viewModelScope.launch { repository.setParentPin(pin) }
        }
    }

    fun setFrogDelays(smallSec: Float, largeSec: Float) {
        viewModelScope.launch { repository.setFrogDelays(smallSec, largeSec) }
    }

    fun stepQuickTestTreeLevel(delta: Int) {
        val current = _uiState.value
        val targetLevel = (current.treeLevel + delta)
            .coerceIn(TreeGeometryHelper.MIN_TREE_LEVEL, TreeGeometryHelper.MAX_TREE_LEVEL)
        if (targetLevel == current.treeLevel) return
        evolutionCelebrationJob?.cancel()
        evolutionCelebrationJob = null
        evolutionRibbonJob?.cancel()
        evolutionRibbonJob = null
        val targetSpec = TreeGeometryHelper.specForLevel(targetLevel)
        val targetLesson = targetSpec.lesson
        val stageChanged = targetSpec.stage != current.treeStage
        val zoomBranchChanged = TreeGeometryHelper.isStageZoomOutTransition(current.treeLevel, targetLevel)
        val movedUp = targetLevel > current.treeLevel

        lastStageSeen = targetSpec.stage
        lastTreeLevelSeen = targetLevel
        lessonWaveCounter = 0
        nextSequentialDropNumber = 1
        wavePendingCooldown = 0f

        val nonWaveBugs = current.activeBugs.filter { b ->
            !b.isWaveBug && (EcosystemEngine.isHoneyBeeUnlockedForLevel(targetLevel) || b.species != SpeciesId.HONEY_BEE)
        }
        val nonNumberTokens = current.droppedTokens.filterNot { it.isNumber }
        val builtWave = buildLessonWave(
            treeLevel = targetLevel,
            dayNight = current.dayNightProgress,
            weather = current.weatherProgress,
            parentMode = current.parentMode,
            waveIndex = 0,
            maxAllowed = (FrogDuelRules.MAX_ACTIVE_BUGS_ON_SCREEN - nonWaveBugs.size).coerceAtLeast(1),
            existingBugs = nonWaveBugs,
            groundTokens = nonNumberTokens,
        )
        activeWaveHasStarted = builtWave.bugs.isNotEmpty()
        waveNumbersLostToWind = 0

        yellowTreeFrogSpawnCooldownSec = 4.5f
        redMadFrogSpawnCooldownSec = 5.5f
        purpleToadSpawnCooldownSec = 6.5f

        _uiState.update { s ->
            val nextEco = EcosystemEngine.onTreeLevelChanged(s.ecosystem, targetLevel)
            val nextEagle = EagleHunterEngine.onTreeLevelChanged(s.worldEagle, targetLevel)
            val filteredFrogs = s.activeFrogs.filter { f ->
                f.isTamed || when (f.variant) {
                    FrogVariant.GREEN_DEFAULT -> true
                    FrogVariant.YELLOW_TREE -> FrogVariantRules.isYellowTreeUnlockedForLevel(targetLevel)
                    FrogVariant.PURPLE_GIANT_TOAD -> FrogVariantRules.isPurpleToadUnlockedForLevel(targetLevel)
                    FrogVariant.RED_MAD -> FrogVariantRules.isRedMadUnlockedForLevel(targetLevel)
                }
            }
            val resolvedView = TreeGeometryHelper.resolveCameraViewForLevel(s.treeCameraView, targetLevel)
            val resolvedPrevView = if (!TreeGeometryHelper.isTwoViewLevel(targetLevel)) {
                TreeCameraView.LOWER_ROOT
            } else {
                TreeGeometryHelper.resolveCameraViewForLevel(s.previousTreeCameraView, targetLevel)
            }
            s.copy(
                xp = targetSpec.minXp,
                treeLevel = targetLevel,
                treeStage = targetSpec.stage,
                cameraZoom = targetSpec.stageZoom,
                treeCameraView = resolvedView,
                previousTreeCameraView = resolvedPrevView,
                highestTreeStage = if (targetSpec.stage.level > s.highestTreeStage.level) {
                    targetSpec.stage
                } else {
                    s.highestTreeStage
                },
                isTreeDead = false,
                isRebirthingTree = false,
                isTreeHiddenForRebirth = false,
                hiddenHealth = nextEco.hiddenHealth,
                leafCount = targetSpec.stage.maxLeaves,
                activeBugs = FrogDuelRules.capBugsOnScreen(nonWaveBugs + builtWave.bugs),
                activeFrogs = filteredFrogs,
                fallenBeehives = emptyList(),
                droppedTokens = nonNumberTokens,
                currentFeedRule = builtWave.feedRule,
                waveTotalNumbers = builtWave.totalPlanned.coerceAtLeast(1),
                waveClearedNumbers = 0,
                wavesCompletedInLevel = 0,
                wavesTargetInLevel = targetLesson.wavesTargetForLevel,
                ecosystem = nextEco,
                worldEagle = nextEagle,
                tamedSquirrel = SquirrelEngine.clampTamedCooldownForLevel(s.tamedSquirrel, targetLevel),
                treeBounceTrigger = s.treeBounceTrigger + 1,
                treeLevelUpTrigger = if (movedUp) s.treeLevelUpTrigger + 1 else s.treeLevelUpTrigger,
                confettiBurstKey = if ((stageChanged || zoomBranchChanged) && movedUp) s.confettiBurstKey + 1 else s.confettiBurstKey,
                pendingEvolutionGate = null,
                isEvolutionGateModalOpen = false,
                evolutionCelebration = null,
                evolutionRibbon = null,
                stoneSnail = StoneSnailMinigameState(),
            )
        }
        audioManager.playPop()
        if (movedUp) {
            audioManager.playSparkle()
        }
        if (builtWave.feedRule == FeedRuleMode.DESCENDING) {
            audioManager.speak("Cây muốn ăn số LỚN NHẤT trước nhé!")
        }
        viewModelScope.launch {
            repository.setExactXp(targetSpec.minXp)
        }
    }

    private fun resolveLevelWithEvolutionGate(
        currentLevel: Int,
        hasPendingGate: Boolean,
        candidateXp: Int,
    ): Int {
        if (hasPendingGate) return currentLevel
        val rawLevel = TreeGeometryHelper.levelForXp(candidateXp)
        if (rawLevel <= currentLevel) return rawLevel
        var resolved = currentLevel
        while (resolved < rawLevel) {
            if (EvolutionKeystoneConfig.specForTransition(resolved) != null) {
                return resolved
            }
            resolved += 1
        }
        return resolved
    }

    fun openEvolutionGate() {
        if (_uiState.value.pendingEvolutionGate == null) return
        audioManager.playPop()
        _uiState.update { it.copy(isEvolutionGateModalOpen = true) }
    }

    fun closeEvolutionGate() {
        audioManager.playPop()
        _uiState.update { it.copy(isEvolutionGateModalOpen = false) }
    }

    fun speakEvolutionKeystoneWord() {
        val spec = _uiState.value.pendingEvolutionGate?.spec ?: return
        audioManager.playPop()
        audioManager.speak(spec.displayName)
    }

    fun onSelectOrDropEvolutionLetter(tileUid: String, targetSlotIndex: Int?) {
        val current = _uiState.value
        val gate = current.pendingEvolutionGate ?: return
        if (gate.isCompleted) return
        val tile = gate.trayTiles.find { it.uid == tileUid } ?: return
        if (tile.isUsed) return

        val slotIndex = targetSlotIndex ?: gate.placedLetters.indexOfFirst { it == null }
        if (slotIndex !in gate.placedLetters.indices) return
        if (gate.placedLetters[slotIndex] != null) return

        val expectedLetter = gate.spec.letters.getOrNull(slotIndex) ?: return
        val isMatch = tile.letter.equals(expectedLetter, ignoreCase = true)

        if (!isMatch) {
            audioManager.playBoing(0)
            _uiState.update { s ->
                val activeGate = s.pendingEvolutionGate ?: return@update s
                if (activeGate.spec != gate.spec || activeGate.isCompleted) return@update s
                s.copy(
                    pendingEvolutionGate = activeGate.copy(
                        wrongAttemptCount = activeGate.wrongAttemptCount + 1,
                    ),
                )
            }
            return
        }

        val updatedPlaced = gate.placedLetters.toMutableList().apply {
            this[slotIndex] = expectedLetter
        }
        val updatedTiles = gate.trayTiles.map { t ->
            if (t.uid == tileUid) t.copy(isUsed = true) else t
        }
        val allFilled = updatedPlaced.none { it == null }

        audioManager.playPop()
        _uiState.update { s ->
            val activeGate = s.pendingEvolutionGate ?: return@update s
            if (activeGate.spec != gate.spec || activeGate.isCompleted) return@update s
            s.copy(
                pendingEvolutionGate = activeGate.copy(
                    placedLetters = updatedPlaced,
                    trayTiles = updatedTiles,
                    isCompleted = allFilled,
                ),
                confettiBurstKey = if (allFilled) s.confettiBurstKey + 1 else s.confettiBurstKey,
            )
        }

        if (allFilled) {
            audioManager.playCelebrate()
            audioManager.speak("Giỏi quá! ${gate.spec.displayName}! Cây Tri Thức lên cấp ${gate.spec.toLevel}!")
            evolutionCelebrationJob?.cancel()
            evolutionCelebrationJob = viewModelScope.launch {
                runEvolutionCelebrationSequence(gate.spec)
            }
        }
    }

    fun clearNotebookPulseHighlight() {
        if (!_uiState.value.notebookPulseHighlight) return
        _uiState.update { it.copy(notebookPulseHighlight = false) }
    }

    private fun isReducedMotionEnabled(): Boolean = runCatching {
        Settings.Global.getFloat(
            getApplication<Application>().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }.getOrDefault(false)

    private fun showEvolutionRibbonBanner(
        spec: EvolutionKeystoneSpec,
        newlyUnlockedNotebookId: String?,
    ) {
        evolutionRibbonJob?.cancel()
        val triggerId = ++evolutionRibbonSeq
        val ribbon = EvolutionRibbonState(
            triggerId = triggerId,
            toLevel = spec.toLevel,
            displayName = spec.displayName,
            newlyUnlockedNotebookId = newlyUnlockedNotebookId,
        )
        _uiState.update { it.copy(evolutionRibbon = ribbon) }
        evolutionRibbonJob = viewModelScope.launch {
            delay(2800L)
            _uiState.update { s ->
                if (s.evolutionRibbon?.triggerId == triggerId) s.copy(evolutionRibbon = null) else s
            }
        }
    }

    private suspend fun runEvolutionCelebrationSequence(spec: EvolutionKeystoneSpec) {
        val reducedMotion = isReducedMotionEnabled()

        // 1. Brief celebratory glow on the completed spelling modal (~0.55s) before closing it
        if (!reducedMotion) {
            delay(550L)
        }

        val snapshot = _uiState.value
        val activeGate = snapshot.pendingEvolutionGate ?: return
        if (activeGate.spec != spec || !activeGate.isCompleted) return

        // Resolve notebook creature mapping safely against creatures.json and unlockedKeystoneIds
        val notebookId = spec.notebookCreatureId ?: EvolutionKeystoneConfig.resolveNotebookCreatureId(spec.creatureId)
        val hasNotebookEntry = notebookId != null && notebookEntriesDefaultUnlocked.containsKey(notebookId)
        val alreadyUnlockedInNotebook = if (hasNotebookEntry && notebookId != null) {
            (notebookEntriesDefaultUnlocked[notebookId] == true) ||
                (notebookId in snapshot.unlockedKeystoneIds) ||
                (spec.creatureId in snapshot.unlockedKeystoneIds)
        } else {
            spec.creatureId in snapshot.unlockedKeystoneIds
        }
        val newlyUnlockedId: String? = when {
            hasNotebookEntry && !alreadyUnlockedInNotebook -> notebookId
            !hasNotebookEntry && !alreadyUnlockedInNotebook -> spec.creatureId
            else -> null
        }
        val keystoneIdsToPersist = buildSet {
            add(spec.creatureId)
            if (hasNotebookEntry && notebookId != null) add(notebookId)
        }
        val linkedSpecies = spec.linkedSpeciesId ?: EvolutionKeystoneConfig.resolveSpeciesId(spec.creatureId)

        if (reducedMotion) {
            applyEvolutionLevelUpAndUnlock(
                spec = spec,
                keepPanoramaView = false,
                keystoneIdsToPersist = keystoneIdsToPersist,
                linkedSpecies = linkedSpecies,
                newlyUnlockedId = newlyUnlockedId,
                clearGateNow = true,
            )
            showEvolutionRibbonBanner(spec, newlyUnlockedId)
            return
        }

        val isPanoramaZoom = spec.toLevel >= 8
        val totalDurationMs = if (isPanoramaZoom) 2200L else 1400L
        val peakLevelUpMs = 450L

        // 2. Close gate modal & start Panorama/Canvas Evolution Celebration
        _uiState.update { s ->
            val nextCamView = if (isPanoramaZoom) TreeCameraView.PANORAMA_OVERVIEW else s.treeCameraView
            val nextPrevView = if (isPanoramaZoom) TreeCameraView.LOWER_ROOT else s.previousTreeCameraView
            s.copy(
                pendingEvolutionGate = null,
                isEvolutionGateModalOpen = false,
                treeCameraView = nextCamView,
                previousTreeCameraView = nextPrevView,
                cameraNav = CameraNavEngine.closeScenePicker(s.cameraNav),
                evolutionCelebration = EvolutionCelebrationState(
                    spec = spec,
                    isPanoramaZoom = isPanoramaZoom,
                    progress = 0f,
                    newlyUnlockedNotebookId = newlyUnlockedId,
                ),
            )
        }

        // Let EvolutionCelebrationCanvasOverlay drive its 0..1 progress locally inside Canvas draw scope
        // instead of emitting 60fps root WorldUiState updates during the heavy Level 8+ panorama zoom.
        delay(peakLevelUpMs)
        applyEvolutionLevelUpAndUnlock(
            spec = spec,
            keepPanoramaView = isPanoramaZoom,
            keystoneIdsToPersist = keystoneIdsToPersist,
            linkedSpecies = linkedSpecies,
            newlyUnlockedId = newlyUnlockedId,
            clearGateNow = false,
        )
        showEvolutionRibbonBanner(spec, newlyUnlockedId)

        val remainingMs = (totalDurationMs - peakLevelUpMs).coerceAtLeast(0L)
        if (remainingMs > 0L) {
            delay(remainingMs)
        }

        // 3. Finish celebration and glide smoothly back to LOWER_ROOT (unless a minigame took over)
        _uiState.update { s ->
            val inMinigame = FrogDuelRules.isDuelActive(s.activeFrogs) ||
                s.squirrelDuel.isActive ||
                s.eagleMinigame.isActive
            s.copy(
                evolutionCelebration = null,
                treeCameraView = if (inMinigame) s.treeCameraView else TreeCameraView.LOWER_ROOT,
                previousTreeCameraView = if (inMinigame) s.previousTreeCameraView else TreeCameraView.LOWER_ROOT,
            )
        }
        evolutionCelebrationJob = null
    }

    private fun applyEvolutionLevelUpAndUnlock(
        spec: EvolutionKeystoneSpec,
        keepPanoramaView: Boolean,
        keystoneIdsToPersist: Set<String>,
        linkedSpecies: SpeciesId?,
        newlyUnlockedId: String?,
        clearGateNow: Boolean,
    ) {
        val current = _uiState.value
        val targetLevel = spec.toLevel.coerceIn(TreeGeometryHelper.MIN_TREE_LEVEL, TreeGeometryHelper.MAX_TREE_LEVEL)
        val targetSpec = TreeGeometryHelper.specForLevel(targetLevel)
        val targetLesson = targetSpec.lesson

        lastStageSeen = targetSpec.stage
        lastTreeLevelSeen = targetLevel
        lessonWaveCounter = 0

        _uiState.update { s ->
            val nextEco = EcosystemEngine.onTreeLevelChanged(s.ecosystem, targetLevel)
            val nextEagle = EagleHunterEngine.onTreeLevelChanged(s.worldEagle, targetLevel)
            val resolvedView = if (keepPanoramaView) {
                TreeCameraView.PANORAMA_OVERVIEW
            } else {
                TreeCameraView.LOWER_ROOT
            }
            val resolvedPrevView = if (keepPanoramaView || !TreeGeometryHelper.isTwoViewLevel(targetLevel)) {
                TreeCameraView.LOWER_ROOT
            } else {
                TreeGeometryHelper.resolveCameraViewForLevel(s.previousTreeCameraView, targetLevel)
            }
            val updatedUnlockedSpecies = if (linkedSpecies != null) {
                s.unlockedSpecies + linkedSpecies
            } else {
                s.unlockedSpecies
            }
            val shouldPulseNotebook = newlyUnlockedId != null ||
                (spec.creatureId !in s.unlockedKeystoneIds)

            s.copy(
                xp = maxOf(s.xp, targetSpec.minXp),
                treeLevel = targetLevel,
                treeStage = targetSpec.stage,
                cameraZoom = targetSpec.stageZoom,
                treeCameraView = resolvedView,
                previousTreeCameraView = resolvedPrevView,
                highestTreeStage = if (targetSpec.stage.level > s.highestTreeStage.level) {
                    targetSpec.stage
                } else {
                    s.highestTreeStage
                },
                leafCount = targetSpec.stage.maxLeaves,
                hiddenHealth = nextEco.hiddenHealth,
                ecosystem = nextEco,
                worldEagle = nextEagle,
                tamedSquirrel = SquirrelEngine.clampTamedCooldownForLevel(s.tamedSquirrel, targetLevel),
                wavesCompletedInLevel = 0,
                wavesTargetInLevel = targetLesson.wavesTargetForLevel,
                treeBounceTrigger = s.treeBounceTrigger + 1,
                treeLevelUpTrigger = s.treeLevelUpTrigger + 1,
                confettiBurstKey = s.confettiBurstKey + 2,
                unlockedSpecies = updatedUnlockedSpecies,
                unlockedKeystoneIds = s.unlockedKeystoneIds + keystoneIdsToPersist,
                notebookPulseHighlight = s.notebookPulseHighlight || shouldPulseNotebook,
                pendingEvolutionGate = if (clearGateNow) null else s.pendingEvolutionGate,
                isEvolutionGateModalOpen = if (clearGateNow) false else s.isEvolutionGateModalOpen,
                evolutionCelebration = if (clearGateNow) null else s.evolutionCelebration,
            )
        }
        // Auto-unlock in Creature Journal when child finishes typing/spelling keystone creature name
        unlockJournalCreatureFromTyping(
            typedWord = spec.displayName,
            species = linkedSpecies,
            explicitId = spec.notebookCreatureId ?: spec.creatureId,
        )
        audioManager.playSparkle()
        audioManager.playCelebrate()
        viewModelScope.launch {
            if (current.xp < targetSpec.minXp) {
                repository.setExactXp(targetSpec.minXp)
            }
            repository.saveWorldUpdate(
                unlockSpecies = linkedSpecies,
                unlockKeystoneIds = keystoneIdsToPersist,
            )
        }
    }

    fun resetWorld() {
        evolutionCelebrationJob?.cancel()
        evolutionCelebrationJob = null
        evolutionRibbonJob?.cancel()
        evolutionRibbonJob = null
        parrotVoiceEngine.stopAll()
        viewModelScope.launch {
            repository.resetAll()
            CreatureJournalRepository.resetUnlocked(getApplication())
            lastStageSeen = TreeStage.SEEDLING
            lastTreeLevelSeen = 1
            lastPersistedVineGrowth = 0f
            lastPersistedMushroomGrowthSum = 0f
            nextSequentialDropNumber = 1
            lessonWaveCounter = 0
            activeWaveHasStarted = false
            waveNumbersLostToWind = 0
            gentleHintTracker = GentleHintTracker()
            pauseState = WorldPauseState()
            savedOnboardingDone = false
            isStartingFromSplash = false
            wildSquirrelSpawnCooldown = 14f
            envCycleState = EnvironmentCycleEngine.createInitialState()
            _uiState.update { current ->
                WorldUiState(
                    phase = WorldPhase.SPLASH_PLAY,
                    highestTreeStage = current.highestTreeStage,
                    profileName = current.profileName,
                    selectedAvatar = current.selectedAvatar,
                    customAvatarPath = current.customAvatarPath,
                    ttsEnabled = current.ttsEnabled,
                    sfxEnabled = current.sfxEnabled,
                    voiceVolume = current.voiceVolume,
                    musicVolume = current.musicVolume,
                    bgmEnabled = current.bgmEnabled,
                    bgmVolume = current.bgmVolume,
                    parentMode = current.parentMode,
                    parentPin = current.parentPin,
                    smallFrogDelaySec = current.smallFrogDelaySec,
                    largeFrogDelaySec = current.largeFrogDelaySec,
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        cancelPendingTamingPrompts(resetManualDebounce = true)
        bgmPlayer.release()
        sensorManager.stop()
        blowDetector.shutdown()
        parrotVoiceEngine.release()
        audioManager.shutdown()
    }
}

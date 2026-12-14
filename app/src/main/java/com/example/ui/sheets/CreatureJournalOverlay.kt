package com.example.ui.sheets

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.AudioFeedbackManager
import com.example.audio.ParrotVoiceMimicEngine
import com.example.model.CreatureBehaviorState
import com.example.model.CreatureJournalEntry
import com.example.model.CreatureJournalRepository
import com.example.model.DepthLane
import com.example.model.EcosystemCreature
import com.example.model.EcosystemCreatureKind
import com.example.model.JournalPageContent
import com.example.model.JournalParrotEffect
import com.example.model.JournalParrotPhase
import com.example.model.JournalParrotStateMachine
import com.example.model.JournalParrotTarget
import com.example.model.JournalParrotUiState
import com.example.model.PageFlipPhysics
import com.example.model.FrogVariant
import com.example.model.ParentDifficultyMode
import com.example.model.SpeciesId
import com.example.ui.components.EcosystemCreatureSprite
import com.example.ui.components.SpeciesSprite2D
import com.example.ui.theme.SkyBlue
import java.util.concurrent.atomic.AtomicLong

private val BookBackdropScrim = Color(0x8A0A1E10)

/**
 * Centered Modal Overlay for the Creature Journal ("Sổ Tay Sinh Vật").
 *
 * Hosts the 3D spiral-bound physics page-flip book inside a forest-green leather field journal,
 * with **Bạn Vẹt** perched right outside the open book cover (never covering either open page):
 * - Tapping the unlocked **Photo** closes the journal and launches Coloring Mode (`ColoringScreen`).
 * - Tapping the unlocked **Name** keeps the journal open, plays the creature's characteristic
 *   sound first (when that species has one), then Bạn Vẹt outside the book dances, speaks the
 *   creature's name, and immediately transitions to `LISTENING` for the child to repeat.
 */
@Composable
fun CreatureJournalBookOverlay(
    onPlaySpeciesSound: (SpeciesId) -> Unit,
    onSpeakPrompt: (String) -> Unit,
    onDismiss: () -> Unit,
    onPageTurn: (spreadIndex: Int) -> Unit = {},
    unlockedEntryIds: Set<String> = emptySet(),
    masteredEntryIds: Set<String> = emptySet(),
    spokenMasteredSpecies: Set<SpeciesId> = emptySet(),
    parentMode: ParentDifficultyMode = ParentDifficultyMode.DEFAULT,
    treePanoramaState: JournalTreePanoramaState = JournalTreePanoramaState(),
    parrotVoiceEngine: ParrotVoiceMimicEngine? = null,
    audioManager: AudioFeedbackManager? = null,
    onJournalSpeciesSpoken: (SpeciesId?, String) -> Unit = { _, _ -> },
    onOpenColoring: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val sessionToken = remember { AtomicLong(0L) }
    val activeRecognizer = remember { mutableStateOf<SpeechRecognizer?>(null) }

    val latestParentMode by rememberUpdatedState(parentMode)
    val latestOnJournalSpeciesSpoken by rememberUpdatedState(onJournalSpeciesSpoken)

    val persistedUnlockedIds by CreatureJournalRepository.unlockedCreatureIds.collectAsStateWithLifecycle()

    val baseEntries = remember(context) { CreatureJournalRepository.loadFromAssets(context) }
    val entries = remember(baseEntries, unlockedEntryIds, persistedUnlockedIds) {
        CreatureJournalRepository.applyUnlockedState(
            entries = baseEntries,
            unlockedIds = persistedUnlockedIds + unlockedEntryIds,
        )
    }
    val combinedMasteredEntryIds = remember(entries, masteredEntryIds, spokenMasteredSpecies) {
        buildSet {
            addAll(masteredEntryIds)
            entries.forEach { entry ->
                val sp = entry.linkedSpeciesId()
                if (sp != null && sp in spokenMasteredSpecies) {
                    add(entry.id)
                }
            }
        }
    }

    val spreads = remember(entries) { PageFlipPhysics.buildJournalSpreads(entries) }
    // Open directly on Spread 0 so Page 1 immediately showcases the Knowledge Tree current-stage panorama
    val initialSpread = 0
    var activeEntryId by remember(entries) { mutableStateOf(entries.firstOrNull()?.id.orEmpty()) }
    var visibleSpreadIndex by remember(initialSpread) { mutableIntStateOf(initialSpread) }
    var previousSpreadIndex by remember(initialSpread) { mutableIntStateOf(initialSpread) }
    var turnCommandSeq by remember { mutableIntStateOf(0) }
    var pendingTurnCommand by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    val initialMicGranted = remember(context) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }
    var isMicPermissionGranted by remember { mutableStateOf(initialMicGranted) }
    var hasDeniedMicPermission by remember { mutableStateOf(false) }
    var pendingPermissionRequest by remember { mutableStateOf<Pair<CreatureJournalEntry, Boolean>?>(null) }
    var parrotState by remember {
        mutableStateOf(JournalParrotUiState(isMicPermissionGranted = initialMicGranted))
    }

    fun isRecognizerAvailableOnDevice(): Boolean =
        runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)

    fun destroySpeechRecognizerOnMain() {
        val cleanup = {
            val sr = activeRecognizer.value
            activeRecognizer.value = null
            if (sr != null) {
                runCatching { sr.cancel() }
                runCatching { sr.destroy() }
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            cleanup()
        } else {
            mainHandler.post(cleanup)
        }
    }

    fun stopHardwareOnly() {
        destroySpeechRecognizerOnMain()
        parrotVoiceEngine?.stopAll()
        audioManager?.stopSpeaking()
    }

    fun stopAllJournalAudioAndMic() {
        sessionToken.incrementAndGet()
        stopHardwareOnly()
    }

    var startPracticeRef: ((CreatureJournalEntry, Boolean) -> Unit)? = null
    var dispatchEffectsRef: ((List<JournalParrotEffect>, Long) -> Unit)? = null

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        isMicPermissionGranted = granted
        val pending = pendingPermissionRequest
        pendingPermissionRequest = null
        if (granted) {
            hasDeniedMicPermission = false
            parrotState = parrotState.copy(
                isMicPermissionGranted = true,
                isFallbackMode = false,
            )
            if (pending != null) {
                startPracticeRef?.invoke(pending.first, pending.second)
            }
        } else {
            hasDeniedMicPermission = true
            val transition = JournalParrotStateMachine.onMicPermissionDenied(parrotState)
            parrotState = transition.state
            dispatchEffectsRef?.invoke(transition.effects, sessionToken.get())
        }
    }

    fun startSpeechRecognizerExclusive(token: Long) {
        parrotVoiceEngine?.stopAll()
        destroySpeechRecognizerOnMain()

        val hasMicPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMicPerm) {
            isMicPermissionGranted = false
            val transition = JournalParrotStateMachine.onMicPermissionDenied(parrotState)
            parrotState = transition.state
            dispatchEffectsRef?.invoke(transition.effects, sessionToken.get())
            return
        }

        if (!isRecognizerAvailableOnDevice()) {
            val transition = JournalParrotStateMachine.onRecognizerError(
                state = parrotState,
                isHardwareUnavailable = true,
            )
            parrotState = transition.state
            dispatchEffectsRef?.invoke(transition.effects, sessionToken.get())
            return
        }

        mainHandler.post {
            if (sessionToken.get() != token) return@post
            try {
                val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
                activeRecognizer.value = recognizer
                recognizer.setRecognitionListener(
                    object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) = Unit
                        override fun onBeginningOfSpeech() = Unit
                        override fun onBufferReceived(buffer: ByteArray?) = Unit
                        override fun onEndOfSpeech() = Unit
                        override fun onEvent(eventType: Int, params: Bundle?) = Unit
                        override fun onPartialResults(partialResults: Bundle?) {
                            if (sessionToken.get() != token) return
                            val partial = partialResults
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.firstOrNull()
                                .orEmpty()
                            if (partial.isNotBlank()) {
                                parrotState = JournalParrotStateMachine.onPartialTranscript(
                                    state = parrotState,
                                    partialText = partial,
                                )
                            }
                        }

                        override fun onRmsChanged(rmsdB: Float) {
                            if (sessionToken.get() != token) return
                            // Visual waveform level only — NEVER scores or awards mastery from volume
                            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                            parrotState = JournalParrotStateMachine.onMicLevelChanged(
                                state = parrotState,
                                level = normalized,
                            )
                        }

                        override fun onError(error: Int) {
                            if (sessionToken.get() != token) return
                            destroySpeechRecognizerOnMain()
                            if (error == SpeechRecognizer.ERROR_NO_MATCH ||
                                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                            ) {
                                val isTimeout = error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                                val reason = if (isTimeout) "(chưa nghe rõ)" else "(không nhận diện được)"
                                val transition = JournalParrotStateMachine.onRecognizerNoMatch(
                                    state = parrotState,
                                    reasonLabel = reason,
                                    isSilentTimeout = isTimeout,
                                )
                                parrotState = transition.state
                                dispatchEffectsRef?.invoke(transition.effects, sessionToken.get())
                            } else {
                                val unavailable = error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
                                    error == SpeechRecognizer.ERROR_CLIENT
                                val transition = JournalParrotStateMachine.onRecognizerError(
                                    state = parrotState,
                                    isHardwareUnavailable = unavailable,
                                )
                                parrotState = transition.state
                                dispatchEffectsRef?.invoke(transition.effects, sessionToken.get())
                            }
                        }

                        override fun onResults(results: Bundle?) {
                            if (sessionToken.get() != token) return
                            destroySpeechRecognizerOnMain()
                            val matches = results
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.toList()
                                .orEmpty()
                            val confidences = results
                                ?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
                                ?.toList()
                            val transition = JournalParrotStateMachine.onSpeechRecognizerResults(
                                state = parrotState,
                                candidates = matches,
                                mode = latestParentMode,
                                confidenceScores = confidences,
                            )
                            parrotState = transition.state
                            dispatchEffectsRef?.invoke(transition.effects, sessionToken.get())
                        }
                    },
                )
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "vi-VN")
                    putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                }
                recognizer.startListening(intent)
            } catch (_: Throwable) {
                destroySpeechRecognizerOnMain()
                val transition = JournalParrotStateMachine.onRecognizerError(
                    state = parrotState,
                    isHardwareUnavailable = true,
                )
                parrotState = transition.state
                dispatchEffectsRef?.invoke(transition.effects, sessionToken.get())
            }
        }
    }

    fun startGentleAudioRecordExclusive(maxListenSec: Float, token: Long) {
        destroySpeechRecognizerOnMain()
        val hasMicPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMicPerm) {
            isMicPermissionGranted = false
            val transition = JournalParrotStateMachine.onMicPermissionDenied(parrotState)
            parrotState = transition.state
            dispatchEffectsRef?.invoke(transition.effects, sessionToken.get())
            return
        }
        val engine = parrotVoiceEngine
        if (engine == null) {
            val transition = JournalParrotStateMachine.onRecognizerError(
                state = parrotState,
                isHardwareUnavailable = true,
            )
            parrotState = transition.state
            dispatchEffectsRef?.invoke(transition.effects, sessionToken.get())
            return
        }
        engine.listenSingleUtterance(
            maxListenSec = maxListenSec,
            onLevel = { level ->
                if (sessionToken.get() != token) return@listenSingleUtterance
                mainHandler.post {
                    if (sessionToken.get() != token) return@post
                    parrotState = JournalParrotStateMachine.onMicLevelChanged(parrotState, level)
                }
            },
            onMimicStarted = { _ ->
                if (sessionToken.get() != token) return@listenSingleUtterance
                mainHandler.post {
                    if (sessionToken.get() != token) return@post
                    val transition = JournalParrotStateMachine.onGentleMimicStarted(parrotState)
                    parrotState = transition.state
                    dispatchEffectsRef?.invoke(transition.effects, token)
                }
            },
            onFinished = { didSpeak ->
                if (sessionToken.get() != token) return@listenSingleUtterance
                mainHandler.post {
                    if (sessionToken.get() != token) return@post
                    val transition = JournalParrotStateMachine.onGentleMimicFinished(
                        state = parrotState,
                        didSpeak = didSpeak,
                    )
                    parrotState = transition.state
                    dispatchEffectsRef?.invoke(transition.effects, token)
                }
            },
        )
    }

    fun dispatchEffects(effects: List<JournalParrotEffect>, token: Long) {
        for (effect in effects) {
            if (sessionToken.get() != token) return
            when (effect) {
                JournalParrotEffect.StopAllAudioAndMic -> {
                    stopHardwareOnly()
                }

                JournalParrotEffect.RequestMicPermission -> {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }

                is JournalParrotEffect.SpeakPrompt -> {
                    if (audioManager != null) {
                        audioManager.speakAsParrot(effect.text) {
                            if (sessionToken.get() != token) return@speakAsParrot
                            val transition = JournalParrotStateMachine.onPromptFinished(
                                state = parrotState,
                                mode = latestParentMode,
                                isMicPermissionGranted = isMicPermissionGranted,
                                isRecognizerAvailable = isRecognizerAvailableOnDevice(),
                            )
                            parrotState = transition.state
                            dispatchEffects(transition.effects, token)
                        }
                    } else {
                        onSpeakPrompt(effect.text)
                    }
                }

                is JournalParrotEffect.StartGentleAudioRecord -> {
                    startGentleAudioRecordExclusive(effect.maxListenSec, token)
                }

                JournalParrotEffect.StartSpeechRecognizer -> {
                    startSpeechRecognizerExclusive(token)
                }

                is JournalParrotEffect.SpeakParrotReply -> {
                    if (audioManager != null) {
                        audioManager.speakAsParrot(effect.text) {
                            if (sessionToken.get() != token) return@speakAsParrot
                            val transition = JournalParrotStateMachine.onParrotReplyFinished(
                                state = parrotState,
                                celebrateAfter = effect.celebrateAfter,
                                retryPromptAfter = effect.retryPromptAfter,
                            )
                            parrotState = transition.state
                            dispatchEffects(transition.effects, token)
                        }
                    } else {
                        onSpeakPrompt(effect.text)
                    }
                }

                is JournalParrotEffect.AwardSpeciesMastery -> {
                    latestOnJournalSpeciesSpoken(
                        effect.target.linkedSpecies,
                        effect.target.entryId,
                    )
                }
            }
        }
    }
    dispatchEffectsRef = ::dispatchEffects

    fun startParrotPracticeForEntry(
        entry: CreatureJournalEntry,
        playAnimalSoundFirst: Boolean,
    ) {
        if (!entry.unlocked) return
        activeEntryId = entry.id
        val token = sessionToken.incrementAndGet()
        stopHardwareOnly()

        val target = JournalParrotTarget(
            entryId = entry.id,
            displayName = entry.name,
            linkedSpecies = entry.linkedSpeciesId(),
        )

        val currentGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        isMicPermissionGranted = currentGranted

        if (!currentGranted && !hasDeniedMicPermission) {
            pendingPermissionRequest = entry to playAnimalSoundFirst
            val transition = JournalParrotStateMachine.onTriggerParrot(
                state = parrotState,
                target = target,
                mode = latestParentMode,
                isMicPermissionGranted = false,
                isRecognizerAvailable = isRecognizerAvailableOnDevice(),
                hasUserDeniedMicPermission = false,
            )
            parrotState = transition.state
            dispatchEffects(transition.effects, token)
            return
        }

        fun triggerStep2SpeakAndListen() {
            if (sessionToken.get() != token) return
            val transition = JournalParrotStateMachine.onTriggerParrot(
                state = parrotState,
                target = target,
                mode = latestParentMode,
                isMicPermissionGranted = isMicPermissionGranted,
                isRecognizerAvailable = isRecognizerAvailableOnDevice(),
                hasUserDeniedMicPermission = hasDeniedMicPermission,
            )
            parrotState = transition.state
            dispatchEffects(transition.effects, token)
        }

        if (playAnimalSoundFirst && audioManager != null && AudioFeedbackManager.hasCharacteristicSound(entry.id)) {
            // Step 1: Play the creature's characteristic sound FIRST; immediately when done -> Step 2
            parrotState = JournalParrotStateMachine.onListeningAnimalSound(parrotState, target)
            audioManager.playCreatureCharacteristicSound(entry.id) {
                if (sessionToken.get() != token) return@playCreatureCharacteristicSound
                triggerStep2SpeakAndListen()
            }
        } else {
            // Silent creature (e.g. "Sâu bướm") or direct Mic tap: skip Step 1 -> Step 2 immediately
            triggerStep2SpeakAndListen()
        }
    }
    startPracticeRef = ::startParrotPracticeForEntry

    // Release any Sky Parrot AudioRecord immediately when opening the Creature Journal
    LaunchedEffect(Unit) {
        parrotVoiceEngine?.stopAll()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                stopAllJournalAudioAndMic()
                parrotState = JournalParrotStateMachine.onReset(parrotState).state
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            stopAllJournalAudioAndMic()
        }
    }

    // Track active unlocked creature on visible spread & cancel stale audio when flipping pages
    val visibleUnlockedEntries = remember(visibleSpreadIndex, spreads) {
        val spread = spreads.getOrNull(visibleSpreadIndex)
        buildList {
            val left = spread?.left
            val right = spread?.right
            if (left is JournalPageContent.Creature && left.entry.unlocked) add(left.entry)
            if (right is JournalPageContent.Creature && right.entry.unlocked) add(right.entry)
        }
    }
    LaunchedEffect(visibleSpreadIndex, visibleUnlockedEntries) {
        if (visibleSpreadIndex != previousSpreadIndex) {
            previousSpreadIndex = visibleSpreadIndex
            stopAllJournalAudioAndMic()
            parrotState = JournalParrotStateMachine.onReset(parrotState).state
        }
        val preferred = visibleUnlockedEntries.firstOrNull { it.id == activeEntryId }
            ?: visibleUnlockedEntries.firstOrNull()
        if (preferred != null) {
            activeEntryId = preferred.id
            parrotState = parrotState.copy(
                target = JournalParrotTarget(
                    entryId = preferred.id,
                    displayName = preferred.name,
                    linkedSpecies = preferred.linkedSpeciesId(),
                ),
            )
        }
    }

    fun requestTurn(direction: Int) {
        stopAllJournalAudioAndMic()
        parrotState = JournalParrotStateMachine.onReset(parrotState).state
        turnCommandSeq += 1
        pendingTurnCommand = turnCommandSeq to direction
    }

    fun dismissSafely() {
        stopAllJournalAudioAndMic()
        onDismiss()
    }

    Dialog(
        onDismissRequest = ::dismissSafely,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        BackHandler(onBack = ::dismissSafely)

        // Full-screen dimmed backdrop scrim + landscape-first responsive layout placing
        // Bạn Vẹt outside the leather book cover so both open pages remain 100% unobstructed.
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(BookBackdropScrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = ::dismissSafely,
                )
                .displayCutoutPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("journal_modal_backdrop"),
        ) {
            val isLandscape = maxWidth >= maxHeight
            val compactLayout = maxHeight < 390.dp || maxWidth < 680.dp
            val parrotDockWidthDp = if (compactLayout) 122.dp else 144.dp
            val parrotDockHeightDp = 122.dp
            val dockGapDp = if (compactLayout) 8.dp else 12.dp

            val sideLeatherMarginDp = if (maxWidth < 600.dp) 36.dp else 46.dp
            val topBottomLeatherMarginDp = if (maxHeight < 370.dp) 13.dp else 17.dp
            val horizontalChromeDp = sideLeatherMarginDp.value * 2f
            val verticalChromeDp = topBottomLeatherMarginDp.value * 2f

            val availableViewportWidthDp = if (isLandscape) {
                (maxWidth.value - parrotDockWidthDp.value - dockGapDp.value).coerceAtLeast(260f)
            } else {
                maxWidth.value
            }
            val availableViewportHeightDp = if (isLandscape) {
                maxHeight.value
            } else {
                (maxHeight.value - parrotDockHeightDp.value - dockGapDp.value).coerceAtLeast(180f)
            }

            val bookSize = PageFlipPhysics.computeLandscapeModalBookSize(
                viewportWidthDp = availableViewportWidthDp,
                viewportHeightDp = availableViewportHeightDp,
                verticalOuterPaddingDp = 8f,
                horizontalOuterPaddingDp = 8f,
                headerChromeHeightDp = 0f,
                frameVerticalChromeDp = verticalChromeDp,
                frameHorizontalChromeDp = horizontalChromeDp,
            )
            val bookWidthDp = bookSize.widthDp.dp
            val bookHeightDp = bookSize.heightDp.dp
            val coverWidthDp = bookWidthDp + sideLeatherMarginDp * 2f
            val coverHeightDp = bookHeightDp + topBottomLeatherMarginDp * 2f

            val density = LocalDensity.current
            val sideMarginPx = with(density) { sideLeatherMarginDp.toPx() }
            val topBottomMarginPx = with(density) { topBottomLeatherMarginDp.toPx() }

            val activeEntryForMic = remember(visibleUnlockedEntries, activeEntryId) {
                visibleUnlockedEntries.firstOrNull { it.id == activeEntryId }
                    ?: visibleUnlockedEntries.firstOrNull()
            }

            val bookCoverContent: @Composable () -> Unit = {
                // Forest-Green Leather Field Journal Container (swallows backdrop taps)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = coverWidthDp, height = coverHeightDp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .testTag("journal_modal_container"),
                ) {
                    // Layer 0: Custom Canvas Forest-Green Leather Cover, Embossed Vines,
                    // 4 Metallic Corner Protectors, and Layered Paper Stack Edges
                    JournalLeatherCoverCanvas(
                        sideMarginPx = sideMarginPx,
                        topBottomMarginPx = topBottomMarginPx,
                        modifier = Modifier.fillMaxSize(),
                    )

                    // Layer 1: Interactive 2-Page Spiral Physics Page-Flip Book
                    PhysicsPageFlipBook(
                        spreads = spreads,
                        bookWidthDp = bookWidthDp,
                        bookHeightDp = bookHeightDp,
                        activeEntryId = activeEntryId,
                        masteredEntryIds = combinedMasteredEntryIds,
                        treePanoramaState = treePanoramaState,
                        onOpenParrotPractice = { entry ->
                            // Keep book open! Run Step 1 (characteristic sound) -> Step 2 (Parrot speaks name -> LISTENING)
                            startParrotPracticeForEntry(entry, playAnimalSoundFirst = true)
                        },
                        onOpenColoring = { entry ->
                            if (entry.unlocked) {
                                activeEntryId = entry.id
                                stopAllJournalAudioAndMic()
                                onOpenColoring(entry.id)
                            }
                        },
                        onPageTurn = onPageTurn,
                        onSpreadChanged = { visibleSpreadIndex = it },
                        initialSpread = initialSpread,
                        externalTurnCommand = pendingTurnCommand,
                        modifier = Modifier.align(Alignment.Center),
                    )

                    // Layer 2a: Carved Wooden Left Arrow on the left leather border
                    JournalWoodenArrowButton(
                        isNext = false,
                        enabled = visibleSpreadIndex > 0,
                        contentDescription = stringResource(R.string.cd_journal_prev_page),
                        onClick = { requestTurn(-1) },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset(x = 1.dp)
                            .zIndex(20f)
                            .testTag("journal_prev_button"),
                    )

                    // Layer 2b: Leafy-Green Wood-Rimmed Right Arrow on the right leather border
                    JournalWoodenArrowButton(
                        isNext = true,
                        enabled = visibleSpreadIndex < spreads.lastIndex,
                        contentDescription = stringResource(R.string.cd_journal_next_page),
                        onClick = { requestTurn(1) },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .offset(x = (-1).dp)
                            .zIndex(20f)
                            .testTag("journal_next_button"),
                    )

                    // Layer 2c: Glossy 3D Crimson-Red Close (X) Button overlapping top-right metal corner
                    JournalRedCloseButton(
                        contentDescription = stringResource(R.string.cd_journal_close),
                        onClick = ::dismissSafely,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 6.dp, y = (-6).dp)
                            .zIndex(25f)
                            .testTag("journal_close_button"),
                    )
                }
            }

            if (isLandscape) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(dockGapDp, Alignment.CenterHorizontally),
                ) {
                    bookCoverContent()
                    // Bạn Vẹt perched right OUTSIDE the open leather book cover (never overlaps pages)
                    JournalParrotSideCompanion(
                        parrotState = parrotState,
                        hasActiveUnlockedCreature = activeEntryForMic != null,
                        compact = compactLayout,
                        verticalLayout = true,
                        onTapParrot = {
                            activeEntryForMic?.let { entry ->
                                startParrotPracticeForEntry(entry, playAnimalSoundFirst = false)
                            }
                        },
                        modifier = Modifier
                            .width(parrotDockWidthDp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            ),
                    )
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(dockGapDp, Alignment.CenterVertically),
                ) {
                    bookCoverContent()
                    JournalParrotSideCompanion(
                        parrotState = parrotState,
                        hasActiveUnlockedCreature = activeEntryForMic != null,
                        compact = compactLayout,
                        verticalLayout = false,
                        onTapParrot = {
                            activeEntryForMic?.let { entry ->
                                startParrotPracticeForEntry(entry, playAnimalSoundFirst = false)
                            }
                        },
                        modifier = Modifier
                            .height(parrotDockHeightDp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            ),
                    )
                }
            }
        }
    }
}

/**
 * Resolves each creature's `image` key from `creatures.json` into crisp vector/Compose artwork,
 * reusing existing in-world [SpeciesSprite2D] and [EcosystemCreatureSprite] art alongside dedicated
 * storybook vector illustrations for Koi Carp, Skylark, Spider, and Monkey.
 */
@Composable
fun CreatureJournalIllustration(
    imageKey: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    includeBackdropAccents: Boolean = true,
    useAnimatedSpritesheet: Boolean = false,
) {
    val accessibleModifier = modifier.semantics {
        this.contentDescription = contentDescription
    }
    when (imageKey) {
        "sprite_frog_green" -> if (useAnimatedSpritesheet) {
            JournalFrogJumpInPlaceSprite(
                variant = FrogVariant.GREEN_DEFAULT,
                animate = animate,
                modifier = accessibleModifier,
            )
        } else {
            SpeciesSprite2D(
                species = SpeciesId.SMALL_FROG,
                animate = animate,
                modifier = accessibleModifier,
            )
        }
        "sprite_frog_yellow_tree" -> if (useAnimatedSpritesheet) {
            JournalFrogJumpInPlaceSprite(
                variant = FrogVariant.YELLOW_TREE,
                animate = animate,
                modifier = accessibleModifier,
            )
        } else {
            SpeciesSprite2D(
                species = SpeciesId.SMALL_FROG,
                animate = animate,
                modifier = accessibleModifier,
            )
        }
        "sprite_frog_red_mad" -> if (useAnimatedSpritesheet) {
            JournalFrogJumpInPlaceSprite(
                variant = FrogVariant.RED_MAD,
                animate = animate,
                modifier = accessibleModifier,
            )
        } else {
            SpeciesSprite2D(
                species = SpeciesId.SMALL_FROG,
                animate = animate,
                modifier = accessibleModifier,
            )
        }
        "sprite_toad_purple_giant" -> if (useAnimatedSpritesheet) {
            JournalFrogJumpInPlaceSprite(
                variant = FrogVariant.PURPLE_GIANT_TOAD,
                animate = animate,
                modifier = accessibleModifier,
            )
        } else {
            SpeciesSprite2D(
                species = SpeciesId.LARGE_FROG,
                animate = animate,
                modifier = accessibleModifier,
            )
        }
        "sprite_caterpillar" -> SpeciesSprite2D(
            species = SpeciesId.CATERPILLAR,
            animate = animate,
            modifier = accessibleModifier,
        )
        "sprite_golden_butterfly" -> SpeciesSprite2D(
            species = SpeciesId.BUTTERFLY,
            animate = animate,
            modifier = accessibleModifier,
        )
        "sprite_honey_bee" -> SpeciesSprite2D(
            species = SpeciesId.HONEY_BEE,
            animate = animate,
            modifier = accessibleModifier,
        )
        "sprite_ladybug" -> SpeciesSprite2D(
            species = SpeciesId.LADYBUG,
            animate = animate,
            modifier = accessibleModifier,
        )
        "sprite_dragonfly" -> SpeciesSprite2D(
            species = SpeciesId.DRAGONFLY,
            animate = animate,
            modifier = accessibleModifier,
        )
        "sprite_firefly" -> SpeciesSprite2D(
            species = SpeciesId.FIREFLY,
            animate = animate,
            modifier = accessibleModifier,
        )
        "sprite_ant" -> SpeciesSprite2D(
            species = SpeciesId.ANTS,
            animate = animate,
            modifier = accessibleModifier,
        )
        "sprite_snail" -> SpeciesSprite2D(
            species = SpeciesId.SNAIL,
            animate = animate,
            modifier = accessibleModifier,
        )
        "sprite_spider" -> SpiderVectorIllustration(modifier = accessibleModifier)
        "sprite_koi_carp" -> KoiCarpVectorIllustration(
            includeWaterRipple = includeBackdropAccents,
            modifier = accessibleModifier,
        )
        "sprite_baby_turtle" -> SpeciesSprite2D(
            species = SpeciesId.TORTOISE,
            animate = animate,
            modifier = accessibleModifier,
        )
        "sprite_sparrow" -> if (useAnimatedSpritesheet) {
            JournalSparrowFlySprite(
                animate = animate,
                modifier = accessibleModifier,
            )
        } else {
            SpeciesSprite2D(
                species = SpeciesId.SPARROW,
                animate = animate,
                modifier = accessibleModifier,
            )
        }
        "sprite_skylark" -> SkylarkVectorIllustration(modifier = accessibleModifier)
        "sprite_woodpecker" -> if (useAnimatedSpritesheet) {
            JournalWoodpeckerFlySprite(
                animate = animate,
                modifier = accessibleModifier,
            )
        } else {
            SpeciesSprite2D(
                species = SpeciesId.WOODPECKER,
                animate = animate,
                modifier = accessibleModifier,
            )
        }
        "sprite_owl" -> SpeciesSprite2D(
            species = SpeciesId.OWL,
            animate = animate,
            modifier = accessibleModifier,
        )
        "sprite_parrot" -> SpeciesSprite2D(
            species = SpeciesId.PARROT,
            animate = animate,
            modifier = accessibleModifier,
        )
        "sprite_eagle" -> StaticEcosystemPortrait(
            kind = EcosystemCreatureKind.EAGLE,
            animate = animate,
            showGroundShadow = includeBackdropAccents,
            modifier = accessibleModifier,
        )
        "sprite_squirrel" -> if (useAnimatedSpritesheet) {
            JournalSquirrelJumpSprite(
                animate = animate,
                modifier = accessibleModifier,
            )
        } else {
            SpeciesSprite2D(
                species = SpeciesId.SQUIRREL,
                animate = animate,
                modifier = accessibleModifier,
            )
        }
        "sprite_white_rabbit" -> SpeciesSprite2D(
            species = SpeciesId.WHITE_RABBIT,
            animate = animate,
            modifier = accessibleModifier,
        )
        "sprite_kitten" -> SpeciesSprite2D(
            species = SpeciesId.KITTEN,
            animate = animate,
            modifier = accessibleModifier,
        )
        "sprite_puppy" -> SpeciesSprite2D(
            species = SpeciesId.PUPPY,
            animate = animate,
            modifier = accessibleModifier,
        )
        "sprite_field_mouse" -> SpeciesSprite2D(
            species = SpeciesId.FIELD_MOUSE,
            animate = animate,
            modifier = accessibleModifier,
        )
        "sprite_chameleon" -> SpeciesSprite2D(
            species = SpeciesId.CHAMELEON,
            animate = animate,
            modifier = accessibleModifier,
        )
        "sprite_snake" -> StaticEcosystemPortrait(
            kind = EcosystemCreatureKind.SNAKE,
            animate = animate,
            showGroundShadow = includeBackdropAccents,
            modifier = accessibleModifier,
        )
        "sprite_wild_boar" -> if (useAnimatedSpritesheet) {
            JournalBoarWalkSprite(
                animate = animate,
                modifier = accessibleModifier,
            )
        } else {
            StaticEcosystemPortrait(
                kind = EcosystemCreatureKind.WILD_BOAR,
                animate = animate,
                showGroundShadow = includeBackdropAccents,
                modifier = accessibleModifier,
            )
        }
        "sprite_beaver" -> StaticEcosystemPortrait(
            kind = EcosystemCreatureKind.BEAVER,
            animate = animate,
            showGroundShadow = includeBackdropAccents,
            modifier = accessibleModifier,
        )
        "sprite_tiger_leopard" -> StaticEcosystemPortrait(
            kind = EcosystemCreatureKind.TIGER_LEOPARD,
            animate = animate,
            showGroundShadow = includeBackdropAccents,
            modifier = accessibleModifier,
        )
        "sprite_forest_bear" -> StaticEcosystemPortrait(
            kind = EcosystemCreatureKind.FOREST_BEAR,
            animate = animate,
            showGroundShadow = includeBackdropAccents,
            modifier = accessibleModifier,
        )
        "sprite_giraffe" -> StaticEcosystemPortrait(
            kind = EcosystemCreatureKind.GIRAFFE,
            animate = animate,
            showGroundShadow = includeBackdropAccents,
            modifier = accessibleModifier,
        )
        "sprite_monkey" -> MonkeyVectorIllustration(modifier = accessibleModifier)
        "sprite_elephant" -> StaticEcosystemPortrait(
            kind = EcosystemCreatureKind.FOREST_ELEPHANT,
            animate = animate,
            showGroundShadow = includeBackdropAccents,
            modifier = accessibleModifier,
        )
        "sprite_rhino" -> StaticEcosystemPortrait(
            kind = EcosystemCreatureKind.RHINO,
            animate = animate,
            showGroundShadow = includeBackdropAccents,
            modifier = accessibleModifier,
        )
        "sprite_mushroom_knowledge" -> KnowledgeMushroomVectorIllustration(
            modifier = accessibleModifier,
        )
        "sprite_mushroom_shelf" -> ShelfMushroomJournalIllustration(
            useSpriteDrawable = useAnimatedSpritesheet,
            modifier = accessibleModifier,
        )
        "sprite_support_vine" -> ClimbingVineVectorIllustration(
            modifier = accessibleModifier,
        )
        else -> SpeciesSprite2D(
            species = SpeciesId.SPARROW,
            animate = animate,
            modifier = accessibleModifier,
        )
    }
}

@Composable
private fun StaticEcosystemPortrait(
    kind: EcosystemCreatureKind,
    animate: Boolean = true,
    showGroundShadow: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val sampleCreature = remember(kind) {
        EcosystemCreature(
            uid = -1L,
            kind = kind,
            depthLane = DepthLane.TREE_LEVEL,
            normX = 0.5f,
            normY = 0.5f,
            facingRight = true,
            behavior = CreatureBehaviorState.ROAMING,
        )
    }
    EcosystemCreatureSprite(
        creature = sampleCreature,
        animate = animate,
        showGroundShadow = showGroundShadow,
        modifier = modifier,
    )
}

@Composable
private fun SpiderVectorIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val legStroke = Stroke(width = w * 0.042f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val legColor = Color(0xFF455A64)

        // Silky thread dangling from top
        drawLine(
            color = Color(0xFFB0BEC5),
            start = Offset(w * 0.50f, h * 0.04f),
            end = Offset(w * 0.50f, h * 0.34f),
            strokeWidth = w * 0.022f,
            cap = StrokeCap.Round,
        )

        // 8 playful curved legs (4 left, 4 right)
        val legAnchorsY = listOf(0.46f, 0.54f, 0.62f, 0.70f)
        legAnchorsY.forEachIndexed { idx, yFrac ->
            val lift = (1.5f - idx) * 0.055f
            val leftLeg = Path().apply {
                moveTo(w * 0.38f, h * yFrac)
                quadraticTo(w * 0.16f, h * (yFrac - 0.10f - lift), w * 0.10f, h * (yFrac + 0.08f))
            }
            val rightLeg = Path().apply {
                moveTo(w * 0.62f, h * yFrac)
                quadraticTo(w * 0.84f, h * (yFrac - 0.10f - lift), w * 0.90f, h * (yFrac + 0.08f))
            }
            drawPath(leftLeg, color = legColor, style = legStroke)
            drawPath(rightLeg, color = legColor, style = legStroke)
        }

        // Plump friendly spider body
        drawCircle(
            color = Color(0xFF546E7A),
            radius = w * 0.22f,
            center = Offset(w * 0.50f, h * 0.58f),
        )
        drawCircle(
            color = Color(0xFF37474F),
            radius = w * 0.22f,
            center = Offset(w * 0.50f, h * 0.58f),
            style = Stroke(width = w * 0.025f),
        )

        // Cute belly highlight
        drawOval(
            color = Color(0xFF78909C).copy(alpha = 0.65f),
            topLeft = Offset(w * 0.37f, h * 0.43f),
            size = Size(w * 0.26f, h * 0.15f),
        )

        // Two big sparkling cartoon eyes + rosy cheeks + friendly smile
        drawCircle(color = Color.White, radius = w * 0.070f, center = Offset(w * 0.41f, h * 0.55f))
        drawCircle(color = Color.White, radius = w * 0.070f, center = Offset(w * 0.59f, h * 0.55f))
        drawCircle(color = Color(0xFF1E293B), radius = w * 0.042f, center = Offset(w * 0.42f, h * 0.55f))
        drawCircle(color = Color(0xFF1E293B), radius = w * 0.042f, center = Offset(w * 0.58f, h * 0.55f))
        drawCircle(color = Color.White, radius = w * 0.016f, center = Offset(w * 0.435f, h * 0.532f))
        drawCircle(color = Color.White, radius = w * 0.016f, center = Offset(w * 0.595f, h * 0.532f))

        drawCircle(color = Color(0xFFFF8FA3).copy(alpha = 0.68f), radius = w * 0.036f, center = Offset(w * 0.35f, h * 0.64f))
        drawCircle(color = Color(0xFFFF8FA3).copy(alpha = 0.68f), radius = w * 0.036f, center = Offset(w * 0.65f, h * 0.64f))

        val smile = Path().apply {
            moveTo(w * 0.43f, h * 0.66f)
            quadraticTo(w * 0.50f, h * 0.72f, w * 0.57f, h * 0.66f)
        }
        drawPath(smile, color = Color(0xFFECEFF1), style = Stroke(width = w * 0.026f, cap = StrokeCap.Round))
    }
}

@Composable
private fun MonkeyVectorIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val furBrown = Color(0xFF8D5524)
        val furOutline = Color(0xFF5D3616)
        val creamFace = Color(0xFFFFE0B2)

        // Curled playful tail on right
        val tail = Path().apply {
            moveTo(w * 0.64f, h * 0.74f)
            cubicTo(w * 0.90f, h * 0.72f, w * 0.92f, h * 0.44f, w * 0.80f, h * 0.42f)
            cubicTo(w * 0.73f, h * 0.41f, w * 0.72f, h * 0.50f, w * 0.78f, h * 0.52f)
        }
        drawPath(tail, color = furBrown, style = Stroke(width = w * 0.060f, cap = StrokeCap.Round))

        // Rounded seated body + warm cream belly
        drawOval(
            color = furBrown,
            topLeft = Offset(w * 0.28f, h * 0.52f),
            size = Size(w * 0.44f, h * 0.36f),
        )
        drawOval(
            color = creamFace,
            topLeft = Offset(w * 0.36f, h * 0.58f),
            size = Size(w * 0.28f, h * 0.24f),
        )

        // Little waving arms
        drawLine(
            color = furBrown,
            start = Offset(w * 0.31f, h * 0.60f),
            end = Offset(w * 0.16f, h * 0.46f),
            strokeWidth = w * 0.075f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = furBrown,
            start = Offset(w * 0.69f, h * 0.60f),
            end = Offset(w * 0.78f, h * 0.72f),
            strokeWidth = w * 0.075f,
            cap = StrokeCap.Round,
        )

        // Big round ears
        drawCircle(color = furBrown, radius = w * 0.11f, center = Offset(w * 0.24f, h * 0.34f))
        drawCircle(color = creamFace, radius = w * 0.068f, center = Offset(w * 0.24f, h * 0.34f))
        drawCircle(color = furBrown, radius = w * 0.11f, center = Offset(w * 0.76f, h * 0.34f))
        drawCircle(color = creamFace, radius = w * 0.068f, center = Offset(w * 0.76f, h * 0.34f))

        // Head
        drawCircle(color = furBrown, radius = w * 0.23f, center = Offset(w * 0.50f, h * 0.36f))
        drawCircle(
            color = furOutline,
            radius = w * 0.23f,
            center = Offset(w * 0.50f, h * 0.36f),
            style = Stroke(width = w * 0.022f),
        )

        // Heart-like cream face mask
        drawCircle(color = creamFace, radius = w * 0.105f, center = Offset(w * 0.42f, h * 0.34f))
        drawCircle(color = creamFace, radius = w * 0.105f, center = Offset(w * 0.58f, h * 0.34f))
        drawOval(
            color = creamFace,
            topLeft = Offset(w * 0.32f, h * 0.36f),
            size = Size(w * 0.36f, h * 0.21f),
        )

        // Bright eyes, rosy cheeks, and happy smile
        drawCircle(color = Color(0xFF1E293B), radius = w * 0.038f, center = Offset(w * 0.42f, h * 0.34f))
        drawCircle(color = Color(0xFF1E293B), radius = w * 0.038f, center = Offset(w * 0.58f, h * 0.34f))
        drawCircle(color = Color.White, radius = w * 0.014f, center = Offset(w * 0.432f, h * 0.326f))
        drawCircle(color = Color.White, radius = w * 0.014f, center = Offset(w * 0.592f, h * 0.326f))
        drawCircle(color = Color(0xFFFF8FA3).copy(alpha = 0.65f), radius = w * 0.036f, center = Offset(w * 0.35f, h * 0.44f))
        drawCircle(color = Color(0xFFFF8FA3).copy(alpha = 0.65f), radius = w * 0.036f, center = Offset(w * 0.65f, h * 0.44f))

        // Tiny nose + cheerful grin
        drawOval(
            color = furOutline,
            topLeft = Offset(w * 0.46f, h * 0.41f),
            size = Size(w * 0.08f, h * 0.045f),
        )
        val grin = Path().apply {
            moveTo(w * 0.40f, h * 0.48f)
            quadraticTo(w * 0.50f, h * 0.56f, w * 0.60f, h * 0.48f)
        }
        drawPath(grin, color = furOutline, style = Stroke(width = w * 0.026f, cap = StrokeCap.Round))

        // Feet
        drawOval(color = creamFace, topLeft = Offset(w * 0.30f, h * 0.80f), size = Size(w * 0.14f, h * 0.09f))
        drawOval(color = creamFace, topLeft = Offset(w * 0.56f, h * 0.80f), size = Size(w * 0.14f, h * 0.09f))
    }
}

@Composable
private fun KoiCarpVectorIllustration(
    includeWaterRipple: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Soft stream water ripples underneath (omitted during Coloring mask capture)
        if (includeWaterRipple) {
            drawOval(
                color = SkyBlue.copy(alpha = 0.28f),
                topLeft = Offset(w * 0.12f, h * 0.68f),
                size = Size(w * 0.76f, h * 0.18f),
            )
        }

        // Flowing forked orange tail fin (left)
        val tailPath = Path().apply {
            moveTo(w * 0.28f, h * 0.50f)
            quadraticTo(w * 0.10f, h * 0.24f, w * 0.06f, h * 0.34f)
            quadraticTo(w * 0.16f, h * 0.50f, w * 0.07f, h * 0.68f)
            quadraticTo(w * 0.13f, h * 0.76f, w * 0.28f, h * 0.54f)
            close()
        }
        drawPath(tailPath, color = Color(0xFFFF7A29))
        drawPath(tailPath, color = Color(0xFFD9531E), style = Stroke(width = w * 0.022f, join = StrokeJoin.Round))

        // Dorsal fin
        val dorsalPath = Path().apply {
            moveTo(w * 0.38f, h * 0.33f)
            quadraticTo(w * 0.50f, h * 0.14f, w * 0.64f, h * 0.31f)
            close()
        }
        drawPath(dorsalPath, color = Color(0xFFFFA84C))

        // Plump koi body
        drawOval(
            color = Color(0xFFFFF8EE),
            topLeft = Offset(w * 0.24f, h * 0.28f),
            size = Size(w * 0.62f, h * 0.44f),
        )

        // Calico bright vermilion-orange patches
        drawOval(
            color = Color(0xFFFF6B2B),
            topLeft = Offset(w * 0.30f, h * 0.30f),
            size = Size(w * 0.28f, h * 0.26f),
        )
        drawOval(
            color = Color(0xFFFF8833),
            topLeft = Offset(w * 0.58f, h * 0.31f),
            size = Size(w * 0.24f, h * 0.22f),
        )
        drawOval(
            color = Color(0xFFFFA447),
            topLeft = Offset(w * 0.44f, h * 0.48f),
            size = Size(w * 0.18f, h * 0.16f),
        )

        // Body outline
        drawOval(
            color = Color(0xFFC84B18),
            topLeft = Offset(w * 0.24f, h * 0.28f),
            size = Size(w * 0.62f, h * 0.44f),
            style = Stroke(width = w * 0.024f),
        )

        // Cute pectoral fin
        val sideFin = Path().apply {
            moveTo(w * 0.54f, h * 0.56f)
            quadraticTo(w * 0.44f, h * 0.78f, w * 0.62f, h * 0.72f)
            close()
        }
        drawPath(sideFin, color = Color(0xFFFFB76B))

        // Whiskers (barbels)
        val whisker = Path().apply {
            moveTo(w * 0.84f, h * 0.54f)
            quadraticTo(w * 0.91f, h * 0.60f, w * 0.89f, h * 0.66f)
        }
        drawPath(whisker, color = Color(0xFFD9531E), style = Stroke(width = w * 0.02f, cap = StrokeCap.Round))

        // Big sparkling eye & rosy cheek
        drawCircle(color = Color(0xFF1E293B), radius = w * 0.048f, center = Offset(w * 0.74f, h * 0.45f))
        drawCircle(color = Color.White, radius = w * 0.018f, center = Offset(w * 0.755f, h * 0.435f))
        drawCircle(color = Color(0xFFFF8FA3).copy(alpha = 0.65f), radius = w * 0.036f, center = Offset(w * 0.71f, h * 0.55f))

        // Tiny water bubbles
        drawCircle(color = Color.White.copy(alpha = 0.85f), radius = w * 0.026f, center = Offset(w * 0.91f, h * 0.34f))
        drawCircle(color = SkyBlue.copy(alpha = 0.55f), radius = w * 0.018f, center = Offset(w * 0.88f, h * 0.24f))
    }
}

@Composable
private fun SkylarkVectorIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Little singing musical note above beak
        drawCircle(color = Color(0xFFFF9800), radius = w * 0.030f, center = Offset(w * 0.82f, h * 0.26f))
        drawLine(
            color = Color(0xFFFF9800),
            start = Offset(w * 0.845f, h * 0.26f),
            end = Offset(w * 0.845f, h * 0.13f),
            strokeWidth = w * 0.022f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color(0xFFFF9800),
            start = Offset(w * 0.845f, h * 0.13f),
            end = Offset(w * 0.91f, h * 0.16f),
            strokeWidth = w * 0.024f,
            cap = StrokeCap.Round,
        )

        // Tail feathers (left)
        val tail = Path().apply {
            moveTo(w * 0.26f, h * 0.56f)
            lineTo(w * 0.08f, h * 0.48f)
            lineTo(w * 0.12f, h * 0.63f)
            lineTo(w * 0.28f, h * 0.64f)
            close()
        }
        drawPath(tail, color = Color(0xFFA97142))

        // Raised back wing
        val backWing = Path().apply {
            moveTo(w * 0.36f, h * 0.42f)
            quadraticTo(w * 0.22f, h * 0.14f, w * 0.52f, h * 0.28f)
            close()
        }
        drawPath(backWing, color = Color(0xFFC58B50))

        // Warm golden-cream bird body
        drawOval(
            color = Color(0xFFFFE6B8),
            topLeft = Offset(w * 0.24f, h * 0.38f),
            size = Size(w * 0.48f, h * 0.36f),
        )
        // Golden-brown back plumage
        drawOval(
            color = Color(0xFFD69A57),
            topLeft = Offset(w * 0.24f, h * 0.36f),
            size = Size(w * 0.44f, h * 0.22f),
        )

        // Head + playful skylark crest
        val crest = Path().apply {
            moveTo(w * 0.58f, h * 0.28f)
            lineTo(w * 0.52f, h * 0.16f)
            lineTo(w * 0.64f, h * 0.23f)
            lineTo(w * 0.62f, h * 0.14f)
            lineTo(w * 0.70f, h * 0.26f)
            close()
        }
        drawPath(crest, color = Color(0xFFC58B50))
        drawCircle(color = Color(0xFFE0A96D), radius = w * 0.155f, center = Offset(w * 0.65f, h * 0.36f))

        // Front fluttering wing
        val frontWing = Path().apply {
            moveTo(w * 0.34f, h * 0.48f)
            quadraticTo(w * 0.16f, h * 0.26f, w * 0.50f, h * 0.42f)
            quadraticTo(w * 0.44f, h * 0.58f, w * 0.34f, h * 0.48f)
            close()
        }
        drawPath(frontWing, color = Color(0xFFB5783D))
        drawPath(frontWing, color = Color(0xFF8C5A2B), style = Stroke(width = w * 0.02f, join = StrokeJoin.Round))

        // Open cheerful singing beak
        val beak = Path().apply {
            moveTo(w * 0.78f, h * 0.34f)
            lineTo(w * 0.90f, h * 0.32f)
            lineTo(w * 0.79f, h * 0.40f)
            close()
        }
        drawPath(beak, color = Color(0xFFFFB703))

        // Bright eye & blush
        drawCircle(color = Color(0xFF1F2937), radius = w * 0.036f, center = Offset(w * 0.69f, h * 0.34f))
        drawCircle(color = Color.White, radius = w * 0.013f, center = Offset(w * 0.702f, h * 0.328f))
        drawCircle(color = Color(0xFFFF8FA3).copy(alpha = 0.6f), radius = w * 0.032f, center = Offset(w * 0.68f, h * 0.41f))

        // Little feet
        drawLine(
            color = Color(0xFFD97706),
            start = Offset(w * 0.45f, h * 0.72f),
            end = Offset(w * 0.43f, h * 0.84f),
            strokeWidth = w * 0.024f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color(0xFFD97706),
            start = Offset(w * 0.55f, h * 0.72f),
            end = Offset(w * 0.57f, h * 0.84f),
            strokeWidth = w * 0.024f,
            cap = StrokeCap.Round,
        )
    }
}

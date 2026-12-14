package com.example

import com.example.audio.MatchKind
import com.example.audio.SpeechFuzzyMatcher
import com.example.model.JournalParrotEffect
import com.example.model.JournalParrotPhase
import com.example.model.JournalParrotStateMachine
import com.example.model.JournalParrotTarget
import com.example.model.JournalParrotUiState
import com.example.model.ParentDifficultyMode
import com.example.model.SpeciesId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalParrotTest {

    // -------------------------------------------------------------------------
    // 1. SpeechFuzzyMatcher: Strict Vietnamese diacritics, Levenshtein >= 0.75,
    //    core syllable >= 0.85 without unrelated words, CONFIDENCE_SCORES >= 0.45
    // -------------------------------------------------------------------------

    @Test
    fun strictSpeechMatcher_acceptsExactFullPhraseAndCleanCoreSyllableWithoutUnrelatedWords() {
        // Exact match with Vietnamese diacritics -> 1.0f
        val exactFrog = SpeechFuzzyMatcher.matchEntrySpeech(
            spokenCandidates = listOf("Ếch xanh!"),
            entryId = "frog_green",
            displayName = "Ếch xanh",
            linkedSpecies = SpeciesId.SMALL_FROG,
            mode = ParentDifficultyMode.DEFAULT,
        )
        assertTrue(exactFrog.matched)
        assertEquals(MatchKind.EXACT_OR_NAME, exactFrog.kind)
        assertEquals(1.0f, exactFrog.score, 0.001f)

        // Full phrase >= 0.75 similarity (1-char typo in 8 chars = 7/8 = 0.875)
        val nearFull = SpeechFuzzyMatcher.matchEntrySpeech(
            spokenCandidates = listOf("ếch xan"),
            entryId = "frog_green",
            displayName = "Ếch xanh",
            linkedSpecies = SpeciesId.SMALL_FROG,
            mode = ParentDifficultyMode.DEFAULT,
        )
        assertTrue("Expected >= 0.75 full similarity to pass, got ${nearFull.score}", nearFull.matched)

        // Multi-syllable name ("Ếch xanh", "Sâu bướm"): clean core keyword ("ếch", "sâu") >= 0.85
        val coreOnlyFrog = SpeechFuzzyMatcher.matchEntrySpeech(
            spokenCandidates = listOf("ếch"),
            entryId = "frog_green",
            displayName = "Ếch xanh",
            linkedSpecies = SpeciesId.SMALL_FROG,
            mode = ParentDifficultyMode.DEFAULT,
        )
        assertTrue("Expected core syllable 'ếch' to pass for 'Ếch xanh'", coreOnlyFrog.matched)

        val classifiedCoreFrog = SpeechFuzzyMatcher.matchEntrySpeech(
            spokenCandidates = listOf("con ếch"),
            entryId = "frog_green",
            displayName = "Ếch xanh",
            linkedSpecies = SpeciesId.SMALL_FROG,
            mode = ParentDifficultyMode.DEFAULT,
        )
        assertTrue("Expected 'con ếch' (classifier + core) to pass", classifiedCoreFrog.matched)

        val coreCaterpillar = SpeechFuzzyMatcher.matchEntrySpeech(
            spokenCandidates = listOf("sâu"),
            entryId = "caterpillar",
            displayName = "Sâu bướm",
            linkedSpecies = SpeciesId.CATERPILLAR,
            mode = ParentDifficultyMode.DEFAULT,
        )
        assertTrue("Expected core syllable 'sâu' to pass for 'Sâu bướm'", coreCaterpillar.matched)
    }

    @Test
    fun strictSpeechMatcher_rejectsRandomWordsNoiseAndMixedNonsense() {
        val randomWords = listOf(
            "con gà",
            "a lô",
            "cái bàn",
            "xe hơi",
            "ừ à",
            "ộp ộp",
            "xanh",
            "a lô ếch",
            "ếch con gà",
            "",
        )
        for (spoken in randomWords) {
            val res = SpeechFuzzyMatcher.matchEntrySpeech(
                spokenCandidates = listOf(spoken),
                entryId = "frog_green",
                displayName = "Ếch xanh",
                linkedSpecies = SpeciesId.SMALL_FROG,
                mode = ParentDifficultyMode.DEFAULT,
            )
            assertFalse("Expected '$spoken' to be REJECTED for 'Ếch xanh'", res.matched)
            assertEquals(MatchKind.NO_MATCH, res.kind)
        }

        // Empty list MUST NOT pass
        val emptyRes = SpeechFuzzyMatcher.matchEntrySpeech(
            spokenCandidates = emptyList(),
            entryId = "frog_green",
            displayName = "Ếch xanh",
            linkedSpecies = SpeciesId.SMALL_FROG,
            mode = ParentDifficultyMode.DEFAULT,
        )
        assertFalse(emptyRes.matched)
        assertEquals(MatchKind.NO_MATCH, emptyRes.kind)
    }

    @Test
    fun strictSpeechMatcher_filtersLowConfidenceExceptExactMatch() {
        // Confidence < 0.45f with non-exact text -> REJECTED
        val lowConfNonExact = SpeechFuzzyMatcher.matchEntrySpeech(
            spokenCandidates = listOf("ếch xan"),
            entryId = "frog_green",
            displayName = "Ếch xanh",
            linkedSpecies = SpeciesId.SMALL_FROG,
            mode = ParentDifficultyMode.DEFAULT,
            confidenceScores = listOf(0.32f),
        )
        assertFalse("Low confidence 0.32f non-exact match MUST be discarded", lowConfNonExact.matched)
        assertEquals("ếch xan", lowConfNonExact.bestSpokenCandidate)

        // Confidence < 0.45f with EXACT string match -> ALLOWED per rule
        val lowConfExact = SpeechFuzzyMatcher.matchEntrySpeech(
            spokenCandidates = listOf("ếch xanh"),
            entryId = "frog_green",
            displayName = "Ếch xanh",
            linkedSpecies = SpeciesId.SMALL_FROG,
            mode = ParentDifficultyMode.DEFAULT,
            confidenceScores = listOf(0.30f),
        )
        assertTrue("Exact string match is kept even if confidence < 0.45f", lowConfExact.matched)

        // High confidence (>= 0.45f) in candidate #2 succeeds when candidate #1 is discarded
        val secondCandidateAccepted = SpeechFuzzyMatcher.matchEntrySpeech(
            spokenCandidates = listOf("ếch xan", "ếch xanh"),
            entryId = "frog_green",
            displayName = "Ếch xanh",
            linkedSpecies = SpeciesId.SMALL_FROG,
            mode = ParentDifficultyMode.DEFAULT,
            confidenceScores = listOf(0.20f, 0.78f),
        )
        assertTrue(secondCandidateAccepted.matched)
        assertEquals("ếch xanh", secondCandidateAccepted.bestSpokenCandidate)
    }

    @Test
    fun strictSpeechMatcher_superMode_enforcesHigherThresholds() {
        assertEquals(0.75f, SpeechFuzzyMatcher.speciesThresholdForMode(ParentDifficultyMode.DEFAULT), 0.0001f)
        assertEquals(0.82f, SpeechFuzzyMatcher.speciesThresholdForMode(ParentDifficultyMode.SUPER), 0.0001f)

        val exactSuper = SpeechFuzzyMatcher.matchEntrySpeech(
            spokenCandidates = listOf("ếch xanh"),
            entryId = "frog_green",
            displayName = "Ếch xanh",
            linkedSpecies = SpeciesId.SMALL_FROG,
            mode = ParentDifficultyMode.SUPER,
        )
        assertTrue(exactSuper.matched)
        assertEquals(MatchKind.EXACT_OR_NAME, exactSuper.kind)

        val weakSuper = SpeechFuzzyMatcher.matchEntrySpeech(
            spokenCandidates = listOf("cái bàn"),
            entryId = "frog_green",
            displayName = "Ếch xanh",
            linkedSpecies = SpeciesId.SMALL_FROG,
            mode = ParentDifficultyMode.SUPER,
        )
        assertFalse(weakSuper.matched)
        assertEquals(MatchKind.NO_MATCH, weakSuper.kind)
    }

    // -------------------------------------------------------------------------
    // 2. JournalParrotStateMachine: Transitions, Exclusive Mic & Retry Flow
    // -------------------------------------------------------------------------

    @Test
    fun stateMachine_defaultMode_fullLifecycleAndExclusiveSpeechRecognizer() {
        val target = JournalParrotTarget(
            entryId = "frog_green",
            displayName = "Ếch xanh",
            linkedSpecies = SpeciesId.SMALL_FROG,
        )
        val initial = JournalParrotUiState(isMicPermissionGranted = true)

        // Step 1: Trigger Parrot -> SPEAKING_PROMPT (stops prior mic first)
        val t1 = JournalParrotStateMachine.onTriggerParrot(
            state = initial,
            target = target,
            mode = ParentDifficultyMode.DEFAULT,
            isMicPermissionGranted = true,
            isRecognizerAvailable = true,
        )
        assertEquals(JournalParrotPhase.SPEAKING_PROMPT, t1.state.phase)
        assertTrue(t1.effects.any { it is JournalParrotEffect.StopAllAudioAndMic })
        assertTrue(t1.effects.any { it is JournalParrotEffect.SpeakPrompt })

        // Step 2: Prompt finished -> LISTENING using SpeechRecognizer ONLY (no AudioRecord!)
        val t2 = JournalParrotStateMachine.onPromptFinished(
            state = t1.state,
            mode = ParentDifficultyMode.DEFAULT,
            isMicPermissionGranted = true,
            isRecognizerAvailable = true,
        )
        assertEquals(JournalParrotPhase.LISTENING, t2.state.phase)
        assertTrue(t2.effects.contains(JournalParrotEffect.StartSpeechRecognizer))
        assertFalse(t2.effects.any { it is JournalParrotEffect.StartGentleAudioRecord })

        // Step 3: Child says "ếch xanh" -> MIMICKING with celebratory helium reply
        val t3 = JournalParrotStateMachine.onSpeechRecognizerResults(
            state = t2.state,
            candidates = listOf("ếch xanh"),
            mode = ParentDifficultyMode.DEFAULT,
            confidenceScores = listOf(0.91f),
        )
        assertEquals(JournalParrotPhase.MIMICKING, t3.state.phase)
        assertEquals("ếch xanh", t3.state.lastSpokenText)
        assertFalse(t3.state.isShakingHead)
        val reply = t3.effects.filterIsInstance<JournalParrotEffect.SpeakParrotReply>().single()
        assertTrue(reply.celebrateAfter)
        assertFalse(reply.retryPromptAfter)

        // Step 4: Parrot finishes reply -> CELEBRATING + AwardSpeciesMastery!
        val t4 = JournalParrotStateMachine.onParrotReplyFinished(
            state = t3.state,
            celebrateAfter = reply.celebrateAfter,
            retryPromptAfter = reply.retryPromptAfter,
        )
        assertEquals(JournalParrotPhase.CELEBRATING, t4.state.phase)
        assertEquals(1, t4.state.masteredAwardCount)
        assertTrue(t4.effects.any { it is JournalParrotEffect.AwardSpeciesMastery })
    }

    @Test
    fun stateMachine_gentleMode_usesAudioRecordExclusivelyAndCelebratesOnVoice() {
        val target = JournalParrotTarget(
            entryId = "honey_bee",
            displayName = "Ong mật",
            linkedSpecies = SpeciesId.HONEY_BEE,
        )
        val initial = JournalParrotUiState(isMicPermissionGranted = true)

        val t1 = JournalParrotStateMachine.onTriggerParrot(
            state = initial,
            target = target,
            mode = ParentDifficultyMode.GENTLE,
            isMicPermissionGranted = true,
            isRecognizerAvailable = false,
        )
        assertEquals(JournalParrotPhase.SPEAKING_PROMPT, t1.state.phase)
        assertFalse(t1.state.isFallbackMode)

        val t2 = JournalParrotStateMachine.onPromptFinished(
            state = t1.state,
            mode = ParentDifficultyMode.GENTLE,
            isMicPermissionGranted = true,
            isRecognizerAvailable = false,
        )
        assertEquals(JournalParrotPhase.LISTENING, t2.state.phase)
        assertTrue(t2.effects.any { it is JournalParrotEffect.StartGentleAudioRecord })
        assertFalse(t2.effects.contains(JournalParrotEffect.StartSpeechRecognizer))

        val t3 = JournalParrotStateMachine.onGentleMimicStarted(t2.state)
        assertEquals(JournalParrotPhase.MIMICKING, t3.state.phase)

        val t4 = JournalParrotStateMachine.onGentleMimicFinished(t3.state, didSpeak = true)
        assertEquals(JournalParrotPhase.CELEBRATING, t4.state.phase)
        assertEquals(1, t4.state.masteredAwardCount)
        assertTrue(t4.effects.any { it is JournalParrotEffect.AwardSpeciesMastery })
    }

    @Test
    fun stateMachine_micPermissionDeniedOrRecognizerError_neverAutoAwardsMastery() {
        val target = JournalParrotTarget(
            entryId = "frog_green",
            displayName = "Ếch xanh",
            linkedSpecies = SpeciesId.SMALL_FROG,
        )
        val initial = JournalParrotUiState(isMicPermissionGranted = false)

        val req = JournalParrotStateMachine.onTriggerParrot(
            state = initial,
            target = target,
            mode = ParentDifficultyMode.DEFAULT,
            isMicPermissionGranted = false,
            isRecognizerAvailable = true,
            hasUserDeniedMicPermission = false,
        )
        assertTrue(req.effects.contains(JournalParrotEffect.RequestMicPermission))
        assertFalse(req.effects.any { it is JournalParrotEffect.AwardSpeciesMastery })
        assertEquals(0, req.state.masteredAwardCount)

        val denied = JournalParrotStateMachine.onMicPermissionDenied(req.state)
        assertEquals(JournalParrotPhase.IDLE, denied.state.phase)
        assertTrue(denied.state.isFallbackMode)
        assertFalse(denied.effects.any { it is JournalParrotEffect.AwardSpeciesMastery })

        val listening = JournalParrotUiState(
            phase = JournalParrotPhase.LISTENING,
            target = target,
            isMicPermissionGranted = true,
        )
        val errored = JournalParrotStateMachine.onRecognizerError(
            state = listening,
            isHardwareUnavailable = false,
        )
        assertEquals(JournalParrotPhase.IDLE, errored.state.phase)
        assertFalse(errored.effects.any { it is JournalParrotEffect.AwardSpeciesMastery })

        // ERROR_NO_MATCH MUST count as Chưa đạt and NEVER award mastery
        val noMatchErr = JournalParrotStateMachine.onRecognizerNoMatch(
            state = listening,
            reasonLabel = "(không nhận diện được)",
        )
        assertFalse(noMatchErr.effects.any { it is JournalParrotEffect.AwardSpeciesMastery })
        assertTrue(noMatchErr.state.isShakingHead)
        assertEquals(0, noMatchErr.state.masteredAwardCount)

        // GENTLE silence timeout -> returns to IDLE, NEVER awards mastery
        val gentleSilent = JournalParrotStateMachine.onGentleMimicFinished(
            state = listening,
            didSpeak = false,
        )
        assertEquals(JournalParrotPhase.IDLE, gentleSilent.state.phase)
        assertFalse(gentleSilent.effects.any { it is JournalParrotEffect.AwardSpeciesMastery })
    }

    @Test
    fun stateMachine_noMatch_shakesHeadSpeaksFriendlyEncouragementReReadsAndReopensMic() {
        val target = JournalParrotTarget(
            entryId = "frog_green",
            displayName = "Ếch xanh",
            linkedSpecies = SpeciesId.SMALL_FROG,
        )
        val listening = JournalParrotUiState(
            phase = JournalParrotPhase.LISTENING,
            target = target,
            isMicPermissionGranted = true,
        )

        // Child says unrelated "con gà" -> Chưa đạt
        val miss = JournalParrotStateMachine.onSpeechRecognizerResults(
            state = listening,
            candidates = listOf("con gà"),
            mode = ParentDifficultyMode.DEFAULT,
            confidenceScores = listOf(0.95f),
        )
        assertEquals(JournalParrotPhase.MIMICKING, miss.state.phase)
        assertTrue("Parrot should shake head on miss", miss.state.isShakingHead)
        assertEquals(1, miss.state.headShakeKey)
        assertEquals("con gà", miss.state.lastSpokenText)
        assertFalse(miss.effects.any { it is JournalParrotEffect.AwardSpeciesMastery })

        val reply = miss.effects.filterIsInstance<JournalParrotEffect.SpeakParrotReply>().single()
        assertFalse(reply.celebrateAfter)
        assertTrue(reply.retryPromptAfter)
        assertEquals("Chưa giống lắm rồi, bé nghe Vẹt đọc lại nhé: Ếch xanh", reply.text)

        // After encouragement finishes -> automatically speaks prompt word once
        val rePrompt = JournalParrotStateMachine.onParrotReplyFinished(
            state = miss.state,
            celebrateAfter = reply.celebrateAfter,
            retryPromptAfter = reply.retryPromptAfter,
        )
        assertEquals(JournalParrotPhase.SPEAKING_PROMPT, rePrompt.state.phase)
        assertFalse(rePrompt.state.isShakingHead)
        val promptEffect = rePrompt.effects.filterIsInstance<JournalParrotEffect.SpeakPrompt>().single()
        assertEquals("Ếch xanh", promptEffect.text)

        // After prompt finishes -> automatically reopens SpeechRecognizer mic!
        val reopenMic = JournalParrotStateMachine.onPromptFinished(
            state = rePrompt.state,
            mode = ParentDifficultyMode.DEFAULT,
            isMicPermissionGranted = true,
            isRecognizerAvailable = true,
        )
        assertEquals(JournalParrotPhase.LISTENING, reopenMic.state.phase)
        assertTrue(reopenMic.effects.contains(JournalParrotEffect.StartSpeechRecognizer))
        assertEquals(0, reopenMic.state.masteredAwardCount)
    }

    @Test
    fun creatureCharacteristicSounds_distinguishVocalAndSilentSpeciesAndSynthesizePcm() {
        assertTrue(com.example.audio.AudioFeedbackManager.hasCharacteristicSound("frog_green"))
        assertTrue(com.example.audio.AudioFeedbackManager.hasCharacteristicSound("honey_bee"))
        assertTrue(com.example.audio.AudioFeedbackManager.hasCharacteristicSound("kitten"))
        assertTrue(com.example.audio.AudioFeedbackManager.hasCharacteristicSound("sparrow"))

        assertFalse(com.example.audio.AudioFeedbackManager.hasCharacteristicSound("caterpillar"))
        assertFalse(com.example.audio.AudioFeedbackManager.hasCharacteristicSound("golden_butterfly"))
        assertFalse(com.example.audio.AudioFeedbackManager.hasCharacteristicSound("snail"))

        val frogPcm = com.example.audio.AudioFeedbackManager.synthesizeCreatureCharacteristicPcm("frog_green")
        assertTrue("Vocal creature must synthesize non-empty PCM clip", frogPcm.isNotEmpty())
        assertTrue("Frog PCM should have audible amplitude", frogPcm.any { it != 0.toShort() })

        val caterpillarPcm = com.example.audio.AudioFeedbackManager.synthesizeCreatureCharacteristicPcm("caterpillar")
        assertEquals(0, caterpillarPcm.size)
    }

    @Test
    fun twoStepJournalFlow_buildsConciseNamePromptAndSupportsAnimalSoundStep() {
        val target = JournalParrotTarget(
            entryId = "frog_green",
            displayName = "Ếch xanh",
            linkedSpecies = SpeciesId.SMALL_FROG,
        )

        assertEquals("Ếch xanh", JournalParrotStateMachine.buildPromptText(target.displayName))

        val step1 = JournalParrotStateMachine.onListeningAnimalSound(
            state = JournalParrotUiState(isMicPermissionGranted = true),
            target = target,
        )
        assertEquals(JournalParrotPhase.IDLE, step1.phase)
        assertEquals(target, step1.target)
        assertTrue(step1.statusMessage.contains("Ếch xanh"))

        val step2 = JournalParrotStateMachine.onTriggerParrot(
            state = step1,
            target = target,
            mode = ParentDifficultyMode.DEFAULT,
            isMicPermissionGranted = true,
            isRecognizerAvailable = true,
        )
        assertEquals(JournalParrotPhase.SPEAKING_PROMPT, step2.state.phase)
        val speakEffect = step2.effects.filterIsInstance<JournalParrotEffect.SpeakPrompt>().single()
        assertEquals("Ếch xanh", speakEffect.text)
    }
}

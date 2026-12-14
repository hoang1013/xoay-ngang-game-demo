package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.model.SpeciesId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class AudioFeedbackManager(context: Context) : TextToSpeech.OnInitListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val utteranceCallbacks = ConcurrentHashMap<String, () -> Unit>()
    private val parrotUtteranceIds = ConcurrentHashMap.newKeySet<String>()
    private var activeCreatureSoundJob: Job? = null
    private var tts: TextToSpeech? = runCatching {
        TextToSpeech(context.applicationContext, this)
    }.getOrNull()
    private var isTtsReady = false

    private val _isVietnameseVoiceAvailable = MutableStateFlow(tts != null)
    val isVietnameseVoiceAvailable: StateFlow<Boolean> = _isVietnameseVoiceAvailable.asStateFlow()

    @Volatile
    var ttsEnabled: Boolean = true

    @Volatile
    var sfxEnabled: Boolean = true

    @Volatile
    var voiceVolume: Float = 1.0f

    @Volatile
    var musicVolume: Float = 0.85f

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val engine = tts ?: return
            runCatching {
                val viLocale = Locale.forLanguageTag("vi-VN")
                val result = engine.setLanguage(viLocale)
                _isVietnameseVoiceAvailable.value =
                    result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
                engine.setSpeechRate(NORMAL_SPEECH_RATE)
                engine.setPitch(NORMAL_PITCH)
                engine.setOnUtteranceProgressListener(
                    object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) = Unit

                        override fun onDone(utteranceId: String?) {
                            handleUtteranceCompleted(utteranceId)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            handleUtteranceCompleted(utteranceId)
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            handleUtteranceCompleted(utteranceId)
                        }
                    },
                )
                isTtsReady = true
            }.onFailure {
                isTtsReady = false
                _isVietnameseVoiceAvailable.value = false
            }
        } else {
            isTtsReady = false
            _isVietnameseVoiceAvailable.value = false
        }
    }

    private fun handleUtteranceCompleted(utteranceId: String?) {
        if (utteranceId == null) return
        if (parrotUtteranceIds.remove(utteranceId)) {
            runCatching {
                tts?.setPitch(NORMAL_PITCH)
                tts?.setSpeechRate(NORMAL_SPEECH_RATE)
            }
        }
        val callback = utteranceCallbacks.remove(utteranceId) ?: return
        mainHandler.post { callback() }
    }

    fun speak(text: String, interrupt: Boolean = true, onDone: (() -> Unit)? = null) {
        if (text.isBlank()) {
            if (onDone != null) mainHandler.post { onDone() }
            return
        }
        val engine = tts
        if (!ttsEnabled || !isTtsReady || voiceVolume <= 0.01f || engine == null) {
            if (onDone != null) mainHandler.post { onDone() }
            return
        }
        if (interrupt) {
            utteranceCallbacks.clear()
            parrotUtteranceIds.clear()
        }
        val utteranceId = "ctt_${System.nanoTime()}"
        if (onDone != null) {
            utteranceCallbacks[utteranceId] = onDone
        }
        val queued = runCatching {
            engine.setPitch(NORMAL_PITCH)
            engine.setSpeechRate(NORMAL_SPEECH_RATE)
            val mode = if (interrupt) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val params = android.os.Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, voiceVolume.coerceIn(0f, 1f))
            }
            engine.speak(text, mode, params, utteranceId)
        }.getOrDefault(TextToSpeech.ERROR)
        if (queued != TextToSpeech.SUCCESS) {
            val fallback = utteranceCallbacks.remove(utteranceId)
            if (fallback != null) mainHandler.post { fallback() }
        }
    }

    /**
     * Speaks [text] in Vietnamese (`vi-VN`) using a cheerful helium-like high pitch (`1.65f`)
     * and lively rate (`1.15f`) for the Parrot companion, restoring normal `pitch = 1.0f` and
     * `speechRate = 1.0f` once completed and notifying [onDone] accurately via
     * [UtteranceProgressListener].
     */
    fun speakAsParrot(text: String, onDone: (() -> Unit)? = null) {
        if (text.isBlank()) {
            if (onDone != null) mainHandler.post { onDone() }
            return
        }
        val engine = tts
        if (!ttsEnabled || !isTtsReady || voiceVolume <= 0.01f || engine == null) {
            if (onDone != null) mainHandler.post { onDone() }
            return
        }
        utteranceCallbacks.clear()
        parrotUtteranceIds.clear()
        val utteranceId = "ctt_parrot_${System.nanoTime()}"
        parrotUtteranceIds.add(utteranceId)
        if (onDone != null) {
            utteranceCallbacks[utteranceId] = onDone
        }
        val queued = runCatching {
            engine.setLanguage(Locale.forLanguageTag("vi-VN"))
            engine.setPitch(PARROT_HELIUM_PITCH)
            engine.setSpeechRate(PARROT_SPEECH_RATE)
            val params = android.os.Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, voiceVolume.coerceIn(0f, 1f))
            }
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        }.getOrDefault(TextToSpeech.ERROR)
        if (queued != TextToSpeech.SUCCESS) {
            parrotUtteranceIds.remove(utteranceId)
            runCatching {
                engine.setPitch(NORMAL_PITCH)
                engine.setSpeechRate(NORMAL_SPEECH_RATE)
            }
            val fallback = utteranceCallbacks.remove(utteranceId)
            if (fallback != null) mainHandler.post { fallback() }
        }
    }

    /**
     * Immediately stops active TTS playback, restores normal pitch/rate, and cancels pending
     * completion callbacks so torn-down UI screens never receive late `onDone` triggers.
     */
    fun stopSpeaking() {
        activeCreatureSoundJob?.cancel()
        activeCreatureSoundJob = null
        utteranceCallbacks.clear()
        parrotUtteranceIds.clear()
        runCatching {
            tts?.stop()
            tts?.setPitch(NORMAL_PITCH)
            tts?.setSpeechRate(NORMAL_SPEECH_RATE)
        }
    }

    fun playChestOpen() {
        if (!sfxEnabled || musicVolume <= 0.01f) return
        scope.launch {
            playSweepTone(startFreq = 260.0, endFreq = 520.0, durationMs = 110, volume = 0.22f)
            delay(20)
            playTone(freq = 783.99, durationMs = 95, volume = 0.20f)
            delay(15)
            playTone(freq = 1046.50, durationMs = 140, volume = 0.22f)
        }
    }

    fun playBoing(bounceIndex: Int = 0) {
        if (!sfxEnabled || musicVolume <= 0.01f) return
        val base = 290.0 + bounceIndex * 55.0
        scope.launch {
            playSweepTone(startFreq = base, endFreq = base * 1.9, durationMs = 135, volume = 0.24f)
        }
    }

    fun playPop() {
        if (!sfxEnabled) return
        scope.launch {
            playSweepTone(startFreq = 450.0, endFreq = 900.0, durationMs = 85, volume = 0.25f)
        }
    }

    fun playSuckInAndGulp() {
        if (!sfxEnabled) return
        scope.launch {
            playSweepTone(startFreq = 260.0, endFreq = 860.0, durationMs = 160, volume = 0.25f)
            delay(35)
            playTone(freq = 660.0, durationMs = 110, volume = 0.25f)
        }
    }

    fun playWarningTing() {
        if (!sfxEnabled) return
        scope.launch {
            playTone(freq = 1174.66, durationMs = 95, volume = 0.2f)
        }
    }

    fun playFrogCroak(isLarge: Boolean) {
        if (!sfxEnabled) return
        scope.launch {
            val start = if (isLarge) 125.0 else 250.0
            val end = if (isLarge) 190.0 else 380.0
            playSweepTone(startFreq = start, endFreq = end, durationMs = 120, volume = 0.24f)
            delay(40)
            playSweepTone(startFreq = start * 1.05, endFreq = end * 1.1, durationMs = 130, volume = 0.24f)
        }
    }

    fun playTongueSnap() {
        if (!sfxEnabled) return
        scope.launch {
            playSweepTone(startFreq = 920.0, endFreq = 320.0, durationMs = 110, volume = 0.24f)
        }
    }

    fun playSlingshotTwang() {
        if (!sfxEnabled) return
        scope.launch {
            playSweepTone(startFreq = 220.0, endFreq = 760.0, durationMs = 170, volume = 0.26f)
        }
    }

    fun playSparkle() {
        if (!sfxEnabled) return
        scope.launch {
            val notes = listOf(880.0, 1174.66, 1396.91)
            for (f in notes) {
                playTone(freq = f, durationMs = 75, volume = 0.18f)
                delay(15)
            }
        }
    }

    /**
     * Cheerful, gentle wooden-bell & water-drop ascending transition chime (~400ms)
     * announcing the automatic stone zoom-in activation for "Ốc sên dọn cỏ trên tảng đá".
     */
    fun playStoneActivationChime() {
        if (!sfxEnabled || musicVolume <= 0.01f) return
        scope.launch {
            val sampleRate = 22050
            val durationSec = 0.42
            val totalSamples = (sampleRate * durationSec).toInt()
            val pcm = ShortArray(totalSamples)
            val scaledVol = (0.30f * musicVolume.coerceIn(0f, 1f)).coerceIn(0.05f, 0.36f)

            // 3 joyful ascending marimba / water-drop notes: D5 -> G5 -> B5 -> D6 sparkle
            data class NoteSpec(val startSec: Double, val freqHz: Double, val decay: Double, val amp: Double, val dropBend: Double)
            val notes = listOf(
                NoteSpec(0.00, 587.33, 14.0, 0.72, 1.18), // warm wooden-drop onset
                NoteSpec(0.095, 783.99, 13.0, 0.78, 1.10),
                NoteSpec(0.195, 987.77, 11.5, 0.82, 1.06),
                NoteSpec(0.280, 1174.66, 9.0, 0.90, 1.03),
            )

            for (i in 0 until totalSamples) {
                val t = i.toDouble() / sampleRate
                var mix = 0.0
                for (n in notes) {
                    val dt = t - n.startSec
                    if (dt < 0.0 || dt > 0.24) continue
                    val attack = (dt / 0.006).coerceIn(0.0, 1.0)
                    val env = attack * exp(-dt * n.decay)
                    // Gentle water-drop pitch glide settling onto wooden-chime fundamental + 2nd overtone
                    val glide = 1.0 + (n.dropBend - 1.0) * exp(-dt * 42.0)
                    val f = n.freqHz * glide
                    val phase = 2.0 * PI * f * dt
                    val woodWave = sin(phase) * 0.78 + sin(phase * 2.0) * 0.16 + sin(phase * 3.0) * 0.06
                    mix += woodWave * env * n.amp
                }
                val sample = (mix * scaledVol).coerceIn(-0.95, 0.95)
                pcm[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writeAndPlayPcm(pcm, sampleRate)
        }
    }

    /**
     * Gentle, playful 2-note bell-sparkle chime (~220ms) played on Tap 1 when arming the meadow
     * garden stone (`isStoneArmed = true`) so the child hears it wake up without startling them.
     */
    fun playStoneArmedChime() {
        if (!sfxEnabled || musicVolume <= 0.01f) return
        scope.launch {
            val sampleRate = 22050
            val durationSec = 0.24
            val totalSamples = (sampleRate * durationSec).toInt()
            val pcm = ShortArray(totalSamples)
            val scaledVol = (0.22f * musicVolume.coerceIn(0f, 1f)).coerceIn(0.04f, 0.28f)
            for (i in 0 until totalSamples) {
                val t = i.toDouble() / sampleRate
                // Soft G5 (783.99 Hz) -> cheerful B5 (987.77 Hz) crystal twinkle
                val env1 = ((t / 0.005).coerceIn(0.0, 1.0)) * exp(-t * 14.0)
                val t2 = (t - 0.065).coerceAtLeast(0.0)
                val env2 = if (t >= 0.065) ((t2 / 0.005).coerceIn(0.0, 1.0) * exp(-t2 * 13.0)) else 0.0
                val wave = (sin(2.0 * PI * 783.99 * t) * 0.72 + sin(2.0 * PI * 1567.98 * t) * 0.20) * env1 +
                    (sin(2.0 * PI * 987.77 * t2) * 0.78 + sin(2.0 * PI * 1975.53 * t2) * 0.18) * env2
                val sample = (wave * scaledVol).coerceIn(-0.95, 0.95)
                pcm[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writeAndPlayPcm(pcm, sampleRate)
        }
    }

    /**
     * Bright, cheerful crystal-bell *ting* harmonic chime (~300ms) played at the exact moment
     * the flying glowing number merges into the matching target number on the meadow grass.
     */
    fun playNumberMergeTing() {
        if (!sfxEnabled || musicVolume <= 0.01f) return
        scope.launch {
            val sampleRate = 22050
            val durationSec = 0.34
            val totalSamples = (sampleRate * durationSec).toInt()
            val pcm = ShortArray(totalSamples)
            val scaledVol = (0.28f * musicVolume.coerceIn(0f, 1f)).coerceIn(0.05f, 0.34f)
            for (i in 0 until totalSamples) {
                val t = i.toDouble() / sampleRate
                val attack = (t / 0.004).coerceIn(0.0, 1.0)
                // Primary bell E6 (1318.51 Hz) + shimmering harmonic B6 (1975.53 Hz) + octave sparkle E7 (2637.02 Hz)
                val env1 = attack * exp(-t * 10.5)
                val env2 = attack * exp(-t * 14.0)
                val tSpark = (t - 0.045).coerceAtLeast(0.0)
                val envSpark = if (t >= 0.045) ((tSpark / 0.004).coerceIn(0.0, 1.0) * exp(-tSpark * 12.5)) else 0.0
                val wave = sin(2.0 * PI * 1318.51 * t) * 0.62 * env1 +
                    sin(2.0 * PI * 2637.02 * t) * 0.22 * env2 +
                    sin(2.0 * PI * 1975.53 * tSpark) * 0.42 * envSpark
                val sample = (wave * scaledVol).coerceIn(-0.95, 0.95)
                pcm[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writeAndPlayPcm(pcm, sampleRate)
        }
    }

    fun playWoodpeckerKnock() {
        if (!sfxEnabled) return
        scope.launch {
            repeat(3) {
                playTone(freq = 440.0, durationMs = 55, volume = 0.28f)
                delay(75)
            }
        }
    }

    fun playRustle() {
        if (!sfxEnabled) return
        scope.launch {
            playSoftRattle(durationMs = 150, volume = 0.16f)
        }
    }

    fun playSwoosh() {
        if (!sfxEnabled || musicVolume <= 0.01f) return
        scope.launch {
            playGentleSwooshPcm(durationMs = 240, volume = 0.22f)
        }
    }

    fun playCarHorn() {
        if (!sfxEnabled || musicVolume <= 0.01f) return
        scope.launch {
            playTone(freq = 587.33, durationMs = 95, volume = 0.24f)
            delay(45)
            playTone(freq = 659.25, durationMs = 120, volume = 0.24f)
        }
    }

    fun playWaterSplash() {
        if (!sfxEnabled || musicVolume <= 0.01f) return
        scope.launch {
            playSweepTone(startFreq = 320.0, endFreq = 760.0, durationMs = 95, volume = 0.20f)
            delay(20)
            playSoftRattle(durationMs = 110, volume = 0.16f)
        }
    }

    fun playCelebrate() {
        if (!sfxEnabled) return
        scope.launch {
            val notes = listOf(523.25 to 95, 659.25 to 95, 783.99 to 95, 1046.50 to 230)
            for ((freq, dur) in notes) {
                playTone(freq = freq, durationMs = dur, volume = 0.25f)
                delay(24)
            }
        }
    }

    /**
     * Plays one of the 5 pentatonic marimba/xylophone notes (C5, D5, E5, G5, A5)
     * synthesized with warm short sine waves for the "Giai Điệu Gọi Mưa" cloud melody.
     */
    fun playPentatonicMarimba(noteIndex: Int) {
        if (!sfxEnabled || musicVolume <= 0.01f) return
        val freq = PENTATONIC_MARIMBA_HZ[noteIndex.coerceIn(0, PENTATONIC_MARIMBA_HZ.lastIndex)]
        scope.launch {
            playMarimbaSineNote(freq = freq, durationMs = 230, volume = 0.30f)
        }
    }

    /**
     * Plays the 4th ascending pentatonic note (G5) resolving into the triumphant 5th note (A5)
     * plus a gentle shimmering rainbow-rain chord when all 4 sky clouds are lit.
     */
    fun playRainbowRainFanfare() {
        if (!sfxEnabled || musicVolume <= 0.01f) return
        scope.launch {
            playMarimbaSineNote(freq = PENTATONIC_MARIMBA_HZ[3], durationMs = 175, volume = 0.30f)
            delay(40)
            playMarimbaSineNote(freq = PENTATONIC_MARIMBA_HZ[4], durationMs = 260, volume = 0.34f)
            delay(55)
            val sparkleChord = listOf(523.25, 659.25, 783.99, 880.00, 1046.50)
            for (freq in sparkleChord) {
                playMarimbaSineNote(freq = freq, durationMs = 140, volume = 0.21f)
                delay(30)
            }
            playSoftRattle(durationMs = 190, volume = 0.14f)
        }
    }

    /**
     * Bright, cheerful double "chíp chíp!" chirp when the toddler taps the Parrot in Sky of Knowledge.
     */
    fun playParrotChirp() {
        if (!sfxEnabled || musicVolume <= 0.01f) return
        scope.launch {
            playSweepTone(startFreq = 1120.0, endFreq = 1880.0, durationMs = 72, volume = 0.24f)
            delay(32)
            playSweepTone(startFreq = 1320.0, endFreq = 2160.0, durationMs = 82, volume = 0.25f)
        }
    }

    /**
     * Crisp soap-bubble pop paired with a joyful pentatonic marimba note when popping a SkyMusicBubble.
     */
    fun playBubblePopNote(colorIndex: Int) {
        if (!sfxEnabled || musicVolume <= 0.01f) return
        val noteIdx = colorIndex.mod(PENTATONIC_MARIMBA_HZ.size)
        val freq = PENTATONIC_MARIMBA_HZ[noteIdx]
        scope.launch {
            playSweepTone(startFreq = 440.0, endFreq = 980.0, durationMs = 68, volume = 0.24f)
            playMarimbaSineNote(freq = freq, durationMs = 200, volume = 0.30f)
        }
    }

    @Volatile
    private var lastDistantThunderMs: Long = 0L

    /**
     * Gentle, low-volume distant thunder rumble synced with distant rain lightning flashes
     * so it feels atmospheric without startling young children.
     */
    fun playDistantThunder() {
        if (!sfxEnabled || musicVolume <= 0.01f) return
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastDistantThunderMs < 3_200L) return
        lastDistantThunderMs = nowMs
        val scaledVol = (0.16f * musicVolume.coerceIn(0f, 1f))
        if (scaledVol <= 0.002f) return
        scope.launch {
            val sampleRate = SFX_SAMPLE_RATE
            val durationMs = 950
            val count = (sampleRate * (durationMs / 1000.0)).toInt().coerceAtLeast(1)
            val samples = ShortArray(count)
            var lp = 0.0
            var phase = 0.0
            for (i in 0 until count) {
                val p = i.toDouble() / count
                val fadeIn = (p / 0.14).coerceIn(0.0, 1.0)
                val fadeOut = ((1.0 - p) / 0.72).coerceIn(0.0, 1.0)
                val swell = 0.72 + 0.28 * sin(PI * (p * 3.0).coerceIn(0.0, 1.0))
                val env = fadeIn * fadeOut * fadeOut * swell
                val white = Random.nextDouble() * 2.0 - 1.0
                lp += (white - lp) * 0.032
                val rumbleFreq = 58.0 + 18.0 * (1.0 - p)
                phase += 2.0 * PI * rumbleFreq / sampleRate
                val mixed = (lp * 0.78 + sin(phase) * 0.28) * env * scaledVol
                samples[i] = (mixed * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writeAndPlayPcm(samples, sampleRate)
        }
    }

    private fun playMarimbaSineNote(freq: Double, durationMs: Int, volume: Float) {
        val scaledVol = (volume * musicVolume.coerceIn(0f, 1f))
        if (scaledVol <= 0.002f) return
        val sampleRate = SFX_SAMPLE_RATE
        val count = (sampleRate * (durationMs / 1000.0)).toInt().coerceAtLeast(1)
        val samples = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val progress = i.toDouble() / count
            val attack = if (i < 90) i / 90.0 else 1.0
            val fundamentalEnv = exp(-5.2 * progress)
            val overtoneEnv = exp(-14.0 * progress)
            // Pure sine fundamental + crisp short wooden marimba 4x overtone
            val wave = sin(2.0 * PI * freq * t) * fundamentalEnv +
                0.18 * sin(8.0 * PI * freq * t) * overtoneEnv
            samples[i] = (wave * attack * scaledVol * Short.MAX_VALUE)
                .toInt()
                .coerceIn(-32767, 32767)
                .toShort()
        }
        writeAndPlayPcm(samples, sampleRate)
    }

    fun playSpeciesFeedback(species: SpeciesId) {
        playSpeciesSoundEffect(species)
        speak(species.soundPhrase)
    }

    /**
     * Plays the synthesized species sound effect only (without queuing TTS), allowing the Creature
     * Journal to pair the creature's natural sound with its custom Vietnamese name and description.
     */
    fun playSpeciesSoundEffect(species: SpeciesId) {
        when (species) {
            SpeciesId.SMALL_FROG -> playFrogCroak(isLarge = false)
            SpeciesId.LARGE_FROG -> playFrogCroak(isLarge = true)
            SpeciesId.WOODPECKER -> playWoodpeckerKnock()
            SpeciesId.BUTTERFLY, SpeciesId.FIREFLY -> playSparkle()
            else -> playBoing()
        }
    }

    fun hasCharacteristicSound(entryId: String): Boolean =
        Companion.hasCharacteristicSound(entryId)

    /**
     * Step 1 of the Journal Parrot flow: plays the creature's characteristic sound effect (if that
     * species has a vocal sound) and invokes [onFinished] on the main thread immediately when done.
     * Silent creatures (e.g. `"caterpillar"`) skip Step 1 immediately and invoke [onFinished].
     * Canceling via [stopSpeaking] or starting a new sound aborts playback without firing [onFinished].
     */
    fun playCreatureCharacteristicSound(
        entryId: String,
        onFinished: () -> Unit,
    ) {
        activeCreatureSoundJob?.cancel()
        activeCreatureSoundJob = null

        val scaledVol = (0.28f * musicVolume.coerceIn(0f, 1f))
        if (!Companion.hasCharacteristicSound(entryId) || !sfxEnabled || scaledVol <= 0.005f) {
            mainHandler.post { onFinished() }
            return
        }

        activeCreatureSoundJob = scope.launch {
            val samples = synthesizeCreatureCharacteristicPcm(
                entryId = entryId,
                volume = scaledVol,
                sampleRate = SFX_SAMPLE_RATE,
            )
            if (samples.isNotEmpty()) {
                writeAndPlayPcmCancelable(samples, SFX_SAMPLE_RATE)
            }
            if (isActive) {
                mainHandler.post { onFinished() }
            }
        }
    }

    /**
     * Synthesizes a short, gentle, bandpass-filtered white-noise paper rustle in memory using
     * [AudioTrack] when flipping a page in the Creature Journal.
     */
    fun playPageTurnRustle() {
        if (!sfxEnabled || musicVolume <= 0.01f) return
        val scaledVol = (0.24f * musicVolume.coerceIn(0f, 1f))
        if (scaledVol <= 0.002f) return
        scope.launch {
            val samples = generatePaperRustlePcm(
                durationMs = 155,
                volume = scaledVol,
                sampleRate = SFX_SAMPLE_RATE,
            )
            writeAndPlayPcm(samples, SFX_SAMPLE_RATE)
        }
    }

    companion object {
        const val NORMAL_PITCH: Float = 1.0f
        const val NORMAL_SPEECH_RATE: Float = 1.0f
        const val PARROT_HELIUM_PITCH: Float = 1.65f
        const val PARROT_SPEECH_RATE: Float = 1.15f
        const val SFX_SAMPLE_RATE: Int = 24_000

        /** 5-note C Major pentatonic scale for "Giai Điệu Gọi Mưa": C5, D5, E5, G5, A5. */
        val PENTATONIC_MARIMBA_HZ: DoubleArray = doubleArrayOf(
            523.25,
            587.33,
            659.25,
            783.99,
            880.00,
        )

        private val VOCAL_CREATURE_IDS: Set<String> = setOf(
            "frog_green",
            "frog_yellow_tree",
            "frog_red_mad",
            "toad_purple_giant",
            "honey_bee",
            "sparrow",
            "skylark",
            "woodpecker",
            "owl",
            "parrot",
            "eagle",
            "kitten",
            "puppy",
            "field_mouse",
            "snake",
            "wild_boar",
            "tiger_leopard",
            "forest_bear",
            "monkey",
            "elephant",
            "rhino",
        )

        /**
         * Returns `true` when [entryId] represents a vocal/sound-producing creature that should play
         * a characteristic sound in Step 1 before Bạn Vẹt speaks its name, or `false` for silent
         * creatures (e.g., `"caterpillar"`, `"golden_butterfly"`, `"snail"`) which skip Step 1.
         */
        fun hasCharacteristicSound(entryId: String): Boolean = entryId in VOCAL_CREATURE_IDS

        /**
         * Synthesizes a friendly, gentle PCM sound clip for vocal creatures in [VOCAL_CREATURE_IDS].
         */
        fun synthesizeCreatureCharacteristicPcm(
            entryId: String,
            volume: Float = 0.26f,
            sampleRate: Int = SFX_SAMPLE_RATE,
        ): ShortArray {
            if (!hasCharacteristicSound(entryId)) return ShortArray(0)
            val safeVol = volume.coerceIn(0f, 0.45f)
            val durationMs = when (entryId) {
                "owl", "elephant", "skylark" -> 460
                "woodpecker", "monkey" -> 420
                else -> 360
            }
            val count = (sampleRate * (durationMs / 1000.0)).toInt().coerceAtLeast(1)
            val out = ShortArray(count)
            var phase = 0.0
            var phase2 = 0.0
            var lpNoise = 0.0
            val rng = Random(entryId.hashCode())

            for (i in 0 until count) {
                val p = i.toDouble() / count
                val t = i.toDouble() / sampleRate
                var sample = 0.0

                when (entryId) {
                    "frog_green", "frog_yellow_tree", "frog_red_mad", "toad_purple_giant" -> {
                        // Distinct pitched croaks per amphibian species
                        val pulseP = when (entryId) {
                            "frog_red_mad" -> when {
                                p < 0.28 -> p / 0.28
                                p in 0.34..0.62 -> (p - 0.34) / 0.28
                                p in 0.68..0.96 -> (p - 0.68) / 0.28
                                else -> -1.0
                            }
                            else -> when {
                                p < 0.38 -> p / 0.38
                                p in 0.50..0.95 -> (p - 0.50) / 0.45
                                else -> -1.0
                            }
                        }
                        if (pulseP >= 0.0) {
                            val freq = when (entryId) {
                                "frog_yellow_tree" -> 260.0 + 185.0 * pulseP
                                "frog_red_mad" -> 190.0 + 145.0 * pulseP
                                "toad_purple_giant" -> 86.0 + 54.0 * pulseP
                                else -> 140.0 + 95.0 * pulseP
                            }
                            phase += 2.0 * PI * freq / sampleRate
                            val env = sin(PI * pulseP)
                            sample = (sin(phase) * 0.72 + sin(phase * 2.0) * 0.28) * env
                        }
                    }

                    "honey_bee" -> {
                        // Gentle warm buzz "vo ve"
                        val env = sin(PI * p)
                        val flutter = 0.70 + 0.30 * sin(2.0 * PI * 26.0 * t)
                        phase += 2.0 * PI * 215.0 / sampleRate
                        sample = (sin(phase) * 0.55 + sin(phase * 2.0) * 0.30 + sin(phase * 3.0) * 0.15) * flutter * env
                    }

                    "sparrow", "parrot" -> {
                        // Cheerful double "chíp chíp"
                        val base = if (entryId == "sparrow") 1650.0 else 1180.0
                        val pulseP = when {
                            p < 0.36 -> p / 0.36
                            p in 0.48..0.92 -> (p - 0.48) / 0.44
                            else -> -1.0
                        }
                        if (pulseP >= 0.0) {
                            val freq = base * (1.0 + 0.55 * pulseP)
                            phase += 2.0 * PI * freq / sampleRate
                            sample = sin(phase) * sin(PI * pulseP)
                        }
                    }

                    "skylark" -> {
                        // 3-note melodic songbird trill "líu lo"
                        val (subP, fStart, fEnd) = when {
                            p < 0.30 -> Triple(p / 0.30, 1280.0, 1740.0)
                            p in 0.34..0.64 -> Triple((p - 0.34) / 0.30, 1660.0, 2080.0)
                            p in 0.68..0.98 -> Triple((p - 0.68) / 0.30, 1520.0, 1320.0)
                            else -> Triple(-1.0, 0.0, 0.0)
                        }
                        if (subP >= 0.0) {
                            val freq = fStart + (fEnd - fStart) * subP
                            phase += 2.0 * PI * freq / sampleRate
                            sample = (sin(phase) * 0.8 + sin(phase * 2.0) * 0.15) * sin(PI * subP)
                        }
                    }

                    "woodpecker" -> {
                        // Triple wooden knock "cốc cốc cốc"
                        val pulseStart = when {
                            p < 0.25 -> 0.0
                            p in 0.33..0.58 -> 0.33
                            p in 0.66..0.92 -> 0.66
                            else -> -1.0
                        }
                        if (pulseStart >= 0.0) {
                            val dt = (p - pulseStart) / 0.25
                            val env = (dt / 0.06).coerceIn(0.0, 1.0) * exp(-dt * 9.5)
                            phase += 2.0 * PI * 440.0 / sampleRate
                            sample = (sin(phase) * 0.78 + sin(phase * 2.0) * 0.22) * env
                        }
                    }

                    "owl" -> {
                        // Soft low hollow "hú... hú"
                        val (subP, freq) = when {
                            p < 0.34 -> p / 0.34 to 370.0
                            p in 0.44..0.96 -> (p - 0.44) / 0.52 to (350.0 - 45.0 * ((p - 0.44) / 0.52))
                            else -> -1.0 to 0.0
                        }
                        if (subP >= 0.0) {
                            phase += 2.0 * PI * freq / sampleRate
                            sample = sin(phase) * sin(PI * subP) * 0.90
                        }
                    }

                    "eagle" -> {
                        // High clear soaring whistle cry
                        val freq = 2080.0 - 820.0 * p
                        phase += 2.0 * PI * freq / sampleRate
                        val env = sin(PI * p) * exp(-p * 1.1)
                        sample = (sin(phase) * 0.78 + sin(phase * 2.0) * 0.18) * env
                    }

                    "kitten" -> {
                        // Sweet rising-falling "meo"
                        val freq = if (p < 0.38) {
                            520.0 + (780.0 - 520.0) * (p / 0.38)
                        } else {
                            780.0 - (780.0 - 470.0) * ((p - 0.38) / 0.62)
                        }
                        phase += 2.0 * PI * freq / sampleRate
                        val env = sin(PI * p)
                        sample = (sin(phase) * 0.68 + sin(phase * 2.0) * 0.24 + sin(phase * 3.0) * 0.08) * env
                    }

                    "puppy" -> {
                        // Playful double "gâu gâu"
                        val subP = when {
                            p < 0.38 -> p / 0.38
                            p in 0.50..0.92 -> (p - 0.50) / 0.42
                            else -> -1.0
                        }
                        if (subP >= 0.0) {
                            val freq = if (subP < 0.45) 310.0 + 210.0 * (subP / 0.45) else 520.0 - 230.0 * ((subP - 0.45) / 0.55)
                            phase += 2.0 * PI * freq / sampleRate
                            sample = (sin(phase) * 0.72 + sin(phase * 2.0) * 0.24) * sin(PI * subP)
                        }
                    }

                    "field_mouse" -> {
                        // Gentle high "chít chít"
                        val subP = when {
                            p < 0.32 -> p / 0.32
                            p in 0.46..0.82 -> (p - 0.46) / 0.36
                            else -> -1.0
                        }
                        if (subP >= 0.0) {
                            val freq = 2300.0 + 620.0 * subP
                            phase += 2.0 * PI * freq / sampleRate
                            sample = sin(phase) * sin(PI * subP) * 0.65
                        }
                    }

                    "snake" -> {
                        // Soft gentle filtered hiss "xì xì"
                        val subP = when {
                            p < 0.42 -> p / 0.42
                            p in 0.52..0.96 -> (p - 0.52) / 0.44
                            else -> -1.0
                        }
                        if (subP >= 0.0) {
                            val white = rng.nextDouble() * 2.0 - 1.0
                            lpNoise = lpNoise * 0.45 + white * 0.55
                            sample = (white - lpNoise * 0.6) * sin(PI * subP) * 0.65
                        }
                    }

                    "wild_boar" -> {
                        // Warm playful "ủn ỉn"
                        val subP = when {
                            p < 0.38 -> p / 0.38
                            p in 0.50..0.92 -> (p - 0.50) / 0.42
                            else -> -1.0
                        }
                        if (subP >= 0.0) {
                            val freq = 135.0 + 48.0 * subP
                            phase += 2.0 * PI * freq / sampleRate
                            sample = (sin(phase) * 0.70 + sin(phase * 2.0) * 0.28) * sin(PI * subP)
                        }
                    }

                    "tiger_leopard", "forest_bear", "rhino" -> {
                        // Friendly warm low rumble "gừm" / "gừ" / gentle rhino snort
                        val base = when (entryId) {
                            "rhino" -> 98.0
                            "forest_bear" -> 105.0
                            else -> 125.0
                        }
                        val freq = base - 25.0 * p
                        phase += 2.0 * PI * freq / sampleRate
                        phase2 += 2.0 * PI * 22.0 / sampleRate
                        val purr = 0.72 + 0.28 * sin(phase2)
                        sample = (sin(phase) * 0.70 + sin(phase * 2.0) * 0.24) * purr * sin(PI * p)
                    }

                    "monkey" -> {
                        // Playful 3-chirp "hú hú hẹc"
                        val subP = when {
                            p < 0.26 -> p / 0.26
                            p in 0.34..0.60 -> (p - 0.34) / 0.26
                            p in 0.68..0.96 -> (p - 0.68) / 0.28
                            else -> -1.0
                        }
                        if (subP >= 0.0) {
                            val freq = 580.0 + 420.0 * sin(PI * subP)
                            phase += 2.0 * PI * freq / sampleRate
                            sample = (sin(phase) * 0.75 + sin(phase * 2.0) * 0.20) * sin(PI * subP)
                        }
                    }

                    "elephant" -> {
                        // Joyful baby elephant trumpet
                        val freq = if (p < 0.32) {
                            250.0 + 410.0 * (p / 0.32)
                        } else {
                            660.0 - 150.0 * ((p - 0.32) / 0.68)
                        }
                        phase += 2.0 * PI * freq / sampleRate
                        val env = sin(PI * p)
                        sample = (sin(phase) * 0.56 + sin(phase * 2.0) * 0.28 + sin(phase * 3.0) * 0.16) * env
                    }
                }

                out[i] = (sample * safeVol * Short.MAX_VALUE)
                    .toInt()
                    .coerceIn(-32767, 32767)
                    .toShort()
            }
            return out
        }

        /**
         * Generates a soft, natural paper-turn rustle PCM buffer by passing white noise through a
         * sweeping bandpass filter (high-pass removes rumble + sweeping low-pass shapes crisp paper
         * friction) wrapped in an asymmetric attack-and-settle envelope.
         */
        fun generatePaperRustlePcm(
            durationMs: Int = 155,
            volume: Float = 0.24f,
            sampleRate: Int = 22050,
            random: Random = Random.Default,
        ): ShortArray {
            val safeVol = volume.coerceIn(0f, 1f)
            val count = (sampleRate * (durationMs.coerceAtLeast(30) / 1000.0)).toInt().coerceAtLeast(1)
            val samples = ShortArray(count)
            var lp = 0.0
            var hpState = 0.0
            var prevLp = 0.0
            for (i in 0 until count) {
                val progress = i.toDouble() / count
                // Fast soft paper lift peaking around ~36% followed by smooth settling tail
                val attack = (progress / 0.14).coerceIn(0.0, 1.0)
                val decay = exp(-2.8 * (progress - 0.18).coerceAtLeast(0.0))
                val crinkle = 0.84 + 0.16 * sin(2.0 * PI * 3.5 * progress)
                val endTaper = ((1.0 - progress) / 0.12).coerceIn(0.0, 1.0)
                val env = attack * decay * crinkle * endTaper

                val white = random.nextDouble() * 2.0 - 1.0
                // Sweeping low-pass cutoff (opens brighter mid-flip, settles warmer)
                val lpAlpha = 0.22 + 0.34 * sin(PI * progress)
                lp += (white - lp) * lpAlpha
                // One-pole high-pass (~900 Hz) removes muddy low frequencies
                hpState = 0.78 * (hpState + lp - prevLp)
                prevLp = lp

                val sample = (hpState * 1.65 * env * safeVol * Short.MAX_VALUE)
                    .toInt()
                    .coerceIn(-32767, 32767)
                    .toShort()
                samples[i] = sample
            }
            return samples
        }
    }

    private fun playTone(freq: Double, durationMs: Int, volume: Float) {
        val scaledVol = (volume * musicVolume.coerceIn(0f, 1f))
        if (scaledVol <= 0.002f) return
        val sampleRate = SFX_SAMPLE_RATE
        val count = (sampleRate * (durationMs / 1000.0)).toInt().coerceAtLeast(1)
        val samples = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-4.2 * i / count) * (if (i < 100) i / 100.0 else 1.0)
            val wave = sin(2.0 * PI * freq * t) + 0.22 * sin(4.0 * PI * freq * t)
            samples[i] = (wave * env * scaledVol * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writeAndPlayPcm(samples, sampleRate)
    }

    private fun playSweepTone(startFreq: Double, endFreq: Double, durationMs: Int, volume: Float) {
        val scaledVol = (volume * musicVolume.coerceIn(0f, 1f))
        if (scaledVol <= 0.002f) return
        val sampleRate = SFX_SAMPLE_RATE
        val count = (sampleRate * (durationMs / 1000.0)).toInt().coerceAtLeast(1)
        val samples = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val progress = i.toDouble() / count
            val freq = startFreq + (endFreq - startFreq) * progress
            phase += 2.0 * PI * freq / sampleRate
            val env = sin(PI * progress)
            samples[i] = (sin(phase) * env * scaledVol * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writeAndPlayPcm(samples, sampleRate)
    }

    private fun playSoftRattle(durationMs: Int, volume: Float) {
        val scaledVol = (volume * musicVolume.coerceIn(0f, 1f))
        if (scaledVol <= 0.002f) return
        val sampleRate = SFX_SAMPLE_RATE
        val count = (sampleRate * (durationMs / 1000.0)).toInt().coerceAtLeast(1)
        val samples = ShortArray(count)
        var last = 0.0
        for (i in 0 until count) {
            val progress = i.toDouble() / count
            val env = sin(PI * progress)
            val noise = Random.nextDouble() * 2.0 - 1.0
            last = last * 0.6 + noise * 0.4
            samples[i] = (last * env * scaledVol * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writeAndPlayPcm(samples, sampleRate)
    }

    private fun playGentleSwooshPcm(durationMs: Int, volume: Float) {
        val scaledVol = (volume * musicVolume.coerceIn(0f, 1f))
        if (scaledVol <= 0.002f) return
        val sampleRate = SFX_SAMPLE_RATE
        val count = (sampleRate * (durationMs / 1000.0)).toInt().coerceAtLeast(1)
        val samples = ShortArray(count)
        var lp = 0.0
        var prevLp = 0.0
        var phase = 0.0
        for (i in 0 until count) {
            val progress = i.toDouble() / count
            // Smooth airy bell envelope peaking slightly early for a pleasant breeze swoosh
            val env = sin(PI * progress) * (0.65 + 0.35 * sin(PI * progress))
            // Soft rising-then-settling pitch contour for friendly chime undertone
            val freq = 260.0 + 360.0 * sin(PI * progress)
            phase += 2.0 * PI * freq / sampleRate
            val white = Random.nextDouble() * 2.0 - 1.0
            val cutoff = 0.10 + 0.28 * sin(PI * progress)
            lp += (white - lp) * cutoff
            val airyNoise = (lp - prevLp * 0.45) * 1.35
            prevLp = lp
            val tone = sin(phase) * 0.28
            val mixed = (airyNoise * 0.72 + tone) * env * scaledVol
            samples[i] = (mixed * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writeAndPlayPcm(samples, sampleRate)
    }

    private fun writeAndPlayPcm(samples: ShortArray, sampleRate: Int) {
        if (samples.isEmpty() || sampleRate <= 0) return
        val minBytes = runCatching {
            AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
        }.getOrDefault(-1)
        if (minBytes <= 0) return

        val pcmBytes = samples.size * 2
        val bufferSizeBytes = maxOf(pcmBytes, minBytes)
        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(bufferSizeBytes)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            if (track.state != AudioTrack.STATE_INITIALIZED) {
                return
            }
            val written = track.write(samples, 0, samples.size)
            if (written <= 0) return
            track.play()
            Thread.sleep(((samples.size * 1000L) / sampleRate).coerceAtLeast(16L) + 20L)
        } catch (_: Throwable) {
        } finally {
            try {
                if (track?.state == AudioTrack.STATE_INITIALIZED) {
                    track.stop()
                }
            } catch (_: Throwable) {
            }
            try {
                track?.release()
            } catch (_: Throwable) {
            }
        }
    }

    private suspend fun writeAndPlayPcmCancelable(samples: ShortArray, sampleRate: Int) {
        if (samples.isEmpty() || sampleRate <= 0) return
        val minBytes = runCatching {
            AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
        }.getOrDefault(-1)
        if (minBytes <= 0) return

        val pcmBytes = samples.size * 2
        val bufferSizeBytes = maxOf(pcmBytes, minBytes)
        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(bufferSizeBytes)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            if (track.state != AudioTrack.STATE_INITIALIZED) {
                return
            }
            val written = track.write(samples, 0, samples.size)
            if (written <= 0) return
            track.play()
            val totalMs = ((samples.size * 1000L) / sampleRate).coerceAtLeast(24L) + 24L
            var elapsed = 0L
            while (elapsed < totalMs && coroutineContext.isActive) {
                val step = minOf(30L, totalMs - elapsed)
                delay(step)
                elapsed += step
            }
        } catch (_: Throwable) {
        } finally {
            try {
                if (track?.state == AudioTrack.STATE_INITIALIZED) {
                    track.stop()
                }
            } catch (_: Throwable) {
            }
            try {
                track?.release()
            } catch (_: Throwable) {
            }
        }
    }

    fun shutdown() {
        activeCreatureSoundJob?.cancel()
        activeCreatureSoundJob = null
        scope.cancel()
        utteranceCallbacks.clear()
        parrotUtteranceIds.clear()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}

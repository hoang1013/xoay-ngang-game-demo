package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import androidx.annotation.RawRes
import com.example.R

/**
 * Dedicated background music (BGM) player for "Cây Tri Thức".
 *
 * Completely independent from [AudioFeedbackManager]'s `AudioTrack`-based SFX and TTS so
 * background music never interferes with sound effects.
 *
 * Features:
 * - Default track: `res/raw/bgm_happytune_main.m4a` (`R.raw.bgm_happytune_main`)
 * - Seamless infinite loop (`isLooping = true` + completion fallback)
 * - Pleasant default volume (`0.45f` / 45%) so SFX & Vietnamese TTS stay crisp and prominent
 * - Android lifecycle aware (`onAppPaused` / `onAppResumed` / `release`)
 * - First-touch playback recovery (`onUserInteraction`) if system/focus deferred autoplay on launch
 * - Synchronous [android.content.SharedPreferences] persistence so muted state is respected on frame 0
 */
class BackgroundMusicPlayer(
    context: Context,
    @RawRes private val rawResId: Int = R.raw.bgm_happytune_main,
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val audioManager =
        runCatching { appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()

    private val lock = Any()
    private var mediaPlayer: MediaPlayer? = null
    private var isPrepared = false
    private var isPreparing = false
    private var isReleased = false
    private var isAppInForeground = false
    private var isPausedForMic = false
    private var isPausedForFocusLoss = false
    private var isDuckedForFocus = false
    private var needsUserInteractionFallback = false
    private var hasAudioFocus = false

    @Volatile
    private var bgmEnabled: Boolean = prefs.getBoolean(KEY_BGM_ENABLED, DEFAULT_BGM_ENABLED)

    @Volatile
    private var bgmVolume: Float = prefs.getFloat(KEY_BGM_VOLUME, DEFAULT_BGM_VOLUME).coerceIn(0f, 1f)

    private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        synchronized(lock) {
            if (isReleased) return@synchronized
            when (focusChange) {
                AudioManager.AUDIOFOCUS_GAIN -> {
                    hasAudioFocus = true
                    isPausedForFocusLoss = false
                    isDuckedForFocus = false
                    applyEffectiveVolumeLocked()
                    if (shouldBePlayingLocked()) {
                        startOrPrepareLocked()
                    }
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    isDuckedForFocus = true
                    applyEffectiveVolumeLocked()
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    isPausedForFocusLoss = true
                    pausePlaybackLocked()
                }
                AudioManager.AUDIOFOCUS_LOSS -> {
                    hasAudioFocus = false
                    isPausedForFocusLoss = true
                    needsUserInteractionFallback = true
                    pausePlaybackLocked()
                }
            }
        }
    }

    private val audioFocusRequest: AudioFocusRequest? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(audioAttributes)
                    .setAcceptsDelayedFocusGain(true)
                    .setOnAudioFocusChangeListener(audioFocusChangeListener)
                    .build()
            }.getOrNull()
        } else {
            null
        }

    fun isEnabled(): Boolean = bgmEnabled

    fun getVolume(): Float = bgmVolume

    /**
     * Synchronizes persisted settings from DataStore / ViewModel without causing a startup blip.
     */
    fun applySettings(enabled: Boolean, volume: Float, persistToPrefs: Boolean = true) {
        val clampedVol = volume.coerceIn(0f, 1f)
        synchronized(lock) {
            bgmEnabled = enabled
            bgmVolume = clampedVol
            if (persistToPrefs) {
                prefs.edit()
                    .putBoolean(KEY_BGM_ENABLED, enabled)
                    .putFloat(KEY_BGM_VOLUME, clampedVol)
                    .apply()
            }
            if (isReleased) return
            if (shouldBePlayingLocked()) {
                isPausedForFocusLoss = false
                applyEffectiveVolumeLocked()
                startOrPrepareLocked()
            } else {
                pausePlaybackLocked()
                if (!bgmEnabled) {
                    abandonAudioFocusLocked()
                }
            }
        }
    }

    fun setEnabled(enabled: Boolean) {
        applySettings(enabled = enabled, volume = bgmVolume, persistToPrefs = true)
    }

    fun setVolume(volume: Float) {
        applySettings(enabled = bgmEnabled, volume = volume, persistToPrefs = true)
    }

    /**
     * Temporarily pauses BGM while active microphone recording (e.g. Parrot voice mimic) is running
     * so background music does not bleed into the microphone, then resumes cleanly afterward.
     */
    fun setPausedForMicrophone(paused: Boolean) {
        synchronized(lock) {
            if (isPausedForMic == paused) return
            isPausedForMic = paused
            if (isReleased) return
            if (paused) {
                pausePlaybackLocked()
            } else if (shouldBePlayingLocked()) {
                startOrPrepareLocked()
            }
        }
    }

    /**
     * Called on Activity/Lifecycle `ON_RESUME`. Resumes playback automatically if BGM is enabled.
     */
    fun onAppResumed() {
        synchronized(lock) {
            if (isReleased) return
            isAppInForeground = true
            isPausedForFocusLoss = false
            if (shouldBePlayingLocked()) {
                startOrPrepareLocked()
            }
        }
    }

    /**
     * Called on Activity/Lifecycle `ON_PAUSE` (home button, app switcher, screen off).
     * Immediately pauses BGM while preserving playback position for seamless resume.
     */
    fun onAppPaused() {
        synchronized(lock) {
            isAppInForeground = false
            pausePlaybackLocked()
            abandonAudioFocusLocked()
        }
    }

    /**
     * Autoplay-policy / delayed-start recovery hook invoked on the player's first screen touch.
     * Fast no-op once BGM is already playing or if the user disabled BGM.
     */
    fun onUserInteraction() {
        if (!bgmEnabled || bgmVolume <= MIN_AUDIBLE_VOLUME || isReleased) return
        val currentlyPlaying = synchronized(lock) {
            val mp = mediaPlayer
            val playing = isPrepared && mp != null && runCatching { mp.isPlaying }.getOrDefault(false)
            if (playing && !needsUserInteractionFallback) {
                return
            }
            if (!isAppInForeground || isPausedForMic) {
                return
            }
            isPausedForFocusLoss = false
            needsUserInteractionFallback = false
            startOrPrepareLocked()
            true
        }
        if (!currentlyPlaying) return
    }

    fun release() {
        synchronized(lock) {
            isReleased = true
            isAppInForeground = false
            isPrepared = false
            isPreparing = false
            releasePlayerLocked()
            abandonAudioFocusLocked()
        }
    }

    private fun shouldBePlayingLocked(): Boolean {
        return !isReleased &&
            isAppInForeground &&
            bgmEnabled &&
            bgmVolume > MIN_AUDIBLE_VOLUME &&
            !isPausedForMic &&
            !isPausedForFocusLoss
    }

    private fun startOrPrepareLocked() {
        if (!shouldBePlayingLocked()) return
        val existing = mediaPlayer
        if (existing != null && isPrepared) {
            if (!requestAudioFocusLocked()) {
                needsUserInteractionFallback = true
                return
            }
            applyEffectiveVolumeLocked()
            val started = runCatching {
                existing.isLooping = true
                if (!existing.isPlaying) {
                    existing.start()
                }
                true
            }.getOrDefault(false)
            needsUserInteractionFallback = !started
            return
        }
        if (isPreparing) return

        releasePlayerLocked()
        isPreparing = true
        val created = runCatching {
            val mp = MediaPlayer()
            mp.setAudioAttributes(audioAttributes)
            appContext.resources.openRawResourceFd(rawResId).use { afd ->
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            mp.isLooping = true
            mp.setOnPreparedListener { preparedPlayer ->
                synchronized(lock) {
                    if (isReleased || mediaPlayer !== preparedPlayer) {
                        runCatching { preparedPlayer.release() }
                        return@synchronized
                    }
                    isPreparing = false
                    isPrepared = true
                    applyEffectiveVolumeLocked()
                    if (shouldBePlayingLocked()) {
                        if (requestAudioFocusLocked()) {
                            val ok = runCatching {
                                preparedPlayer.isLooping = true
                                preparedPlayer.start()
                                true
                            }.getOrDefault(false)
                            needsUserInteractionFallback = !ok
                        } else {
                            needsUserInteractionFallback = true
                        }
                    }
                }
            }
            mp.setOnCompletionListener { completedPlayer ->
                synchronized(lock) {
                    if (isReleased || mediaPlayer !== completedPlayer) return@synchronized
                    if (shouldBePlayingLocked()) {
                        runCatching {
                            completedPlayer.seekTo(0)
                            completedPlayer.isLooping = true
                            completedPlayer.start()
                        }
                    }
                }
            }
            mp.setOnErrorListener { erroredPlayer, _, _ ->
                synchronized(lock) {
                    if (mediaPlayer === erroredPlayer) {
                        releasePlayerLocked()
                        needsUserInteractionFallback = true
                    }
                }
                true
            }
            mediaPlayer = mp
            mp.prepareAsync()
            true
        }.getOrDefault(false)

        if (!created) {
            isPreparing = false
            isPrepared = false
            releasePlayerLocked()
            needsUserInteractionFallback = true
        }
    }

    private fun pausePlaybackLocked() {
        val mp = mediaPlayer ?: return
        if (!isPrepared) return
        runCatching {
            if (mp.isPlaying) {
                mp.pause()
            }
        }
    }

    private fun applyEffectiveVolumeLocked() {
        val mp = mediaPlayer ?: return
        if (!isPrepared) return
        val duckFactor = if (isDuckedForFocus) DUCK_MULTIPLIER else 1f
        val effective = (bgmVolume * duckFactor).coerceIn(0f, 1f)
        runCatching {
            mp.setVolume(effective, effective)
        }
    }

    @Suppress("DEPRECATION")
    private fun requestAudioFocusLocked(): Boolean {
        if (hasAudioFocus) return true
        val am = audioManager ?: return true
        val result = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
                am.requestAudioFocus(audioFocusRequest)
            } else {
                am.requestAudioFocus(
                    audioFocusChangeListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN,
                )
            }
        }.getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_GRANTED)

        return when (result) {
            AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> {
                hasAudioFocus = true
                isDuckedForFocus = false
                true
            }
            AudioManager.AUDIOFOCUS_REQUEST_DELAYED -> {
                hasAudioFocus = false
                false
            }
            else -> {
                hasAudioFocus = false
                false
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun abandonAudioFocusLocked() {
        if (!hasAudioFocus) return
        hasAudioFocus = false
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
                am.abandonAudioFocusRequest(audioFocusRequest)
            } else {
                am.abandonAudioFocus(audioFocusChangeListener)
            }
        }
    }

    private fun releasePlayerLocked() {
        val mp = mediaPlayer
        mediaPlayer = null
        isPrepared = false
        isPreparing = false
        if (mp != null) {
            runCatching {
                if (mp.isPlaying) {
                    mp.stop()
                }
            }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
    }

    companion object {
        const val PREFS_NAME = "cay_tri_thuc_bgm_prefs"
        const val KEY_BGM_ENABLED = "bgm_enabled"
        const val KEY_BGM_VOLUME = "bgm_volume"
        const val DEFAULT_BGM_ENABLED = true
        const val DEFAULT_BGM_VOLUME = 0.45f
        private const val MIN_AUDIBLE_VOLUME = 0.005f
        private const val DUCK_MULTIPLIER = 0.25f
    }
}

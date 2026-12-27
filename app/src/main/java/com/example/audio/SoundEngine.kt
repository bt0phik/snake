package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.AppleType
import com.example.model.AudioSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var musicJob: Job? = null
    private var isForeground = true

    @Volatile
    private var settings = AudioSettings()

    private val sampleRate = 22050

    fun updateSettings(newSettings: AudioSettings) {
        settings = newSettings
        BackgroundMusicPlayer.updateState(
            musicEnabled = newSettings.musicEnabled,
            musicVolume = newSettings.musicVolume,
            isForeground = isForeground
        )
    }

    fun selectMusicTrack(option: MusicTrackOption) {
        BackgroundMusicPlayer.selectTrack(option)
    }

    fun onForegroundChanged(foreground: Boolean) {
        isForeground = foreground
        BackgroundMusicPlayer.updateState(
            musicEnabled = settings.musicEnabled,
            musicVolume = settings.musicVolume,
            isForeground = foreground
        )
    }

    private fun stopAmbientMusic() {
        musicJob?.cancel()
        musicJob = null
    }

    fun playAppleCollect(type: AppleType) {
        if (!settings.sfxEnabled) return
        val freqs = when (type) {
            AppleType.RED -> floatArrayOf(523.25f, 659.25f)
            AppleType.GOLDEN -> floatArrayOf(659.25f, 880.00f, 1046.50f)
            AppleType.PURPLE -> floatArrayOf(493.88f, 739.99f, 987.77f)
            AppleType.BLUE -> floatArrayOf(587.33f, 440.00f, 659.25f)
            AppleType.FIRE -> floatArrayOf(587.33f, 783.99f, 1174.66f)
            AppleType.MUSHROOM -> floatArrayOf(440.00f, 554.37f, 659.25f, 880.00f)
            AppleType.CRYSTAL -> floatArrayOf(659.25f, 987.77f, 1318.51f)
            AppleType.SWAMP -> floatArrayOf(392.00f, 493.88f, 587.33f)
            AppleType.VOID -> floatArrayOf(329.63f, 493.88f, 739.99f, 987.77f)
            AppleType.SAKURA -> floatArrayOf(587.33f, 739.99f, 880.00f)
            AppleType.PEARL -> floatArrayOf(523.25f, 783.99f, 1046.50f, 1174.66f)
            AppleType.HONEY -> floatArrayOf(493.88f, 659.25f, 880.00f)
            AppleType.RAINBOW -> floatArrayOf(523.25f, 659.25f, 783.99f, 1046.50f, 1318.51f)
        }
        playToneSequence(freqs, noteDurationMs = 55, decay = 7.5f, gain = 0.28f)
    }

    fun playNewBiome() {
        if (!settings.sfxEnabled) return
        playToneSequence(
            floatArrayOf(392.00f, 493.88f, 587.33f, 783.99f),
            noteDurationMs = 95,
            decay = 5.0f,
            gain = 0.24f
        )
    }

    fun playDiscovery() {
        if (!settings.sfxEnabled) return
        playToneSequence(
            floatArrayOf(587.33f, 739.99f, 880.00f, 1174.66f),
            noteDurationMs = 80,
            decay = 4.5f,
            gain = 0.30f
        )
    }

    fun playGameOver() {
        if (!settings.sfxEnabled) return
        playToneSequence(
            floatArrayOf(329.63f, 277.18f, 220.00f, 164.81f),
            noteDurationMs = 115,
            decay = 4.5f,
            gain = 0.28f
        )
    }

    fun playUiClick() {
        if (!settings.sfxEnabled) return
        playToneSequence(
            floatArrayOf(640f),
            noteDurationMs = 35,
            decay = 14f,
            gain = 0.14f
        )
    }

    fun playPuzzleStep() {
        if (!settings.sfxEnabled) return
        playToneSequence(
            floatArrayOf(523.25f, 659.25f),
            noteDurationMs = 55,
            decay = 9f,
            gain = 0.20f
        )
    }

    fun playPuzzleSolved() {
        if (!settings.sfxEnabled) return
        playToneSequence(
            floatArrayOf(523.25f, 659.25f, 783.99f, 1046.50f),
            noteDurationMs = 95,
            decay = 4.2f,
            gain = 0.30f
        )
    }

    fun playDoorToggle() {
        if (!settings.sfxEnabled) return
        playToneSequence(
            floatArrayOf(310f, 390f),
            noteDurationMs = 45,
            decay = 12f,
            gain = 0.16f
        )
    }

    fun playBossWarning() {
        if (!settings.sfxEnabled) return
        playToneSequence(
            floatArrayOf(196f, 185f, 146.83f),
            noteDurationMs = 140,
            decay = 3.5f,
            gain = 0.32f
        )
    }

    fun playBossAttack() {
        if (!settings.sfxEnabled) return
        playToneSequence(
            floatArrayOf(246.94f, 174.61f),
            noteDurationMs = 80,
            decay = 7.5f,
            gain = 0.25f
        )
    }

    fun playLoopCollect() {
        if (!settings.sfxEnabled) return
        playToneSequence(
            floatArrayOf(440f, 587.33f, 880f, 1174.66f),
            noteDurationMs = 60,
            decay = 6.5f,
            gain = 0.28f
        )
    }

    fun playBarrierActivate() {
        if (!settings.sfxEnabled) return
        playToneSequence(
            floatArrayOf(493.88f, 659.25f, 987.77f),
            noteDurationMs = 55,
            decay = 7.0f,
            gain = 0.26f
        )
    }

    fun playBarrierExplosion() {
        if (!settings.sfxEnabled) return
        playToneSequence(
            floatArrayOf(220f, 164.81f, 329.63f, 523.25f),
            noteDurationMs = 50,
            decay = 6.2f,
            gain = 0.34f
        )
    }

    private fun playToneSequence(
        freqs: FloatArray,
        noteDurationMs: Int,
        decay: Float,
        gain: Float
    ) {
        val vol = (settings.sfxVolume * gain).coerceIn(0f, 0.5f)
        if (vol <= 0.001f) return

        scope.launch {
            var track: AudioTrack? = null
            try {
                val noteSamples = (sampleRate * noteDurationMs) / 1000
                val tailSamples = sampleRate / 6
                val totalSamples = freqs.size * noteSamples + tailSamples
                val pcm = ShortArray(totalSamples)

                for ((idx, freq) in freqs.withIndex()) {
                    val start = idx * noteSamples
                    val len = totalSamples - start
                    for (i in 0 until len) {
                        val t = i.toFloat() / sampleRate.toFloat()
                        val attack = (i / (sampleRate * 0.007f)).coerceIn(0f, 1f)
                        val env = attack * exp(-decay * t)
                        val wave = (
                            0.72 * sin(2.0 * PI * freq * t) +
                                0.20 * sin(3.0 * PI * freq * t) +
                                0.16 * sin(4.0 * PI * freq * t)
                            ).toFloat()
                        val added = (wave * env * vol * Short.MAX_VALUE).toInt()
                        val pos = start + i
                        pcm[pos] = (pcm[pos] + added).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                }

                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                kotlinx.coroutines.delay((totalSamples * 1000L) / sampleRate + 40L)
            } catch (_: Throwable) {
                // Ignore audio errors on headless devices
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun release() {
        stopAmbientMusic()
        scope.cancel()
    }
}

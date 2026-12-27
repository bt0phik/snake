package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

enum class MusicTrackOption(
    val id: String,
    val titleRu: String,
    val bpm: Float,
    val beatsPerBar: Int
) {
    AUTO(id = "auto", titleRu = "Авто", bpm = 78f, beatsPerBar = 4),
    MEADOW_MORNING(id = "meadow_morning", titleRu = "Утренний луг", bpm = 82f, beatsPerBar = 4),
    STARLIGHT_DRIFT(id = "starlight_drift", titleRu = "Звёздный бриз", bpm = 70f, beatsPerBar = 4),
    EMERALD_BREEZE(id = "emerald_breeze", titleRu = "Изумрудный лес", bpm = 76f, beatsPerBar = 3);

    companion object {
        fun fromId(id: String): MusicTrackOption = entries.firstOrNull { it.id == id } ?: AUTO
        val playableTracks: List<MusicTrackOption> = listOf(MEADOW_MORNING, STARLIGHT_DRIFT, EMERALD_BREEZE)
    }
}

private data class NoteEvent(
    val beatOffset: Float,
    val durationBeats: Float,
    val midiNote: Int,
    val velocity: Float,
    val timbre: Timbre
)

private enum class Timbre {
    PAD,
    FELT_PIANO,
    MUSIC_BOX,
    BASS
}

private class MusicTrackScore(
    val option: MusicTrackOption,
    val totalBeats: Float,
    val notes: List<NoteEvent>
)

private fun midiToFreq(midi: Int): Float = (440.0 * Math.pow(2.0, (midi - 69) / 12.0)).toFloat()

private object OriginalScores {

    val all: Map<MusicTrackOption, MusicTrackScore> = mapOf(
        MusicTrackOption.MEADOW_MORNING to buildMeadowMorning(),
        MusicTrackOption.STARLIGHT_DRIFT to buildStarlightDrift(),
        MusicTrackOption.EMERALD_BREEZE to buildEmeraldBreeze()
    )

    // Original peaceful Fmaj7 -> Dm7 -> Bbmaj7 -> C6 (8 bars, gentle felt-piano + warm pad)
    private fun buildMeadowMorning(): MusicTrackScore {
        val notes = ArrayList<NoteEvent>(96)
        val chords = listOf(
            listOf(53, 57, 60, 64), // Fmaj7
            listOf(50, 53, 57, 60), // Dm7
            listOf(46, 50, 53, 57), // Bbmaj7
            listOf(48, 52, 55, 57), // C6
            listOf(53, 57, 60, 64), // Fmaj7
            listOf(50, 53, 57, 62), // Dm9
            listOf(46, 50, 53, 60), // Bbmaj9
            listOf(48, 52, 55, 62)  // C9sus-like lift
        )
        val melodyPhrase1 = listOf(
            0f to 69, 1.5f to 72, 2.5f to 74, 3.0f to 72,
            4f to 69, 5.5f to 67, 6.5f to 65,
            8f to 69, 9.0f to 72, 10.5f to 74, 11.5f to 77,
            12f to 76, 13.5f to 74, 14.5f to 72
        )
        val melodyPhrase2 = listOf(
            16f to 72, 17.5f to 74, 18.5f to 77, 19.5f to 76,
            20f to 74, 21.5f to 72, 22.5f to 69,
            24f to 67, 25.0f to 69, 26.5f to 72, 27.5f to 74,
            28f to 72, 30.0f to 67
        )

        chords.forEachIndexed { bar, chord ->
            val b = bar * 4f
            notes.add(NoteEvent(b, 4.4f, chord[0] - 12, 0.30f, Timbre.BASS))
            chord.forEach { midi ->
                notes.add(NoteEvent(b, 4.2f, midi, 0.14f, Timbre.PAD))
            }
            // Gentle arpeggiated accompaniment
            val pattern = listOf(0, 2, 1, 3, 2, 1, 3, 2)
            pattern.forEachIndexed { step, idx ->
                notes.add(NoteEvent(b + step * 0.5f, 1.8f, chord[idx] + 12, 0.18f, Timbre.FELT_PIANO))
            }
        }
        (melodyPhrase1 + melodyPhrase2).forEach { (beat, midi) ->
            notes.add(NoteEvent(beat, 2.2f, midi, 0.28f, Timbre.FELT_PIANO))
        }
        return MusicTrackScore(MusicTrackOption.MEADOW_MORNING, 32f, notes)
    }

    // Original dreamy Am9 -> Fmaj7 -> Cmaj7 -> G6 (8 bars, soft music-box + silky pad)
    private fun buildStarlightDrift(): MusicTrackScore {
        val notes = ArrayList<NoteEvent>(96)
        val chords = listOf(
            listOf(45, 52, 55, 59), // Am9
            listOf(41, 48, 52, 55), // Fmaj7
            listOf(48, 55, 59, 62), // Cmaj9
            listOf(43, 50, 52, 59), // G6
            listOf(45, 52, 55, 60), // Am7
            listOf(41, 48, 52, 57), // Fmaj7
            listOf(43, 50, 55, 59), // Gadd9
            listOf(48, 52, 55, 59)  // Cmaj7
        )
        val chimes = listOf(
            0f to 76, 1.5f to 79, 2.5f to 83,
            4f to 81, 6.0f to 76,
            8f to 79, 9.5f to 83, 10.5f to 84,
            12f to 83, 14.0f to 79,
            16f to 76, 17.5f to 74, 19.0f to 72,
            20f to 76, 22.0f to 74,
            24f to 71, 25.5f to 74, 27.0f to 79,
            28f to 76, 30.0f to 79
        )

        chords.forEachIndexed { bar, chord ->
            val b = bar * 4f
            notes.add(NoteEvent(b, 4.6f, chord[0] - 12 + if (chord[0] < 43) 12 else 0, 0.28f, Timbre.BASS))
            chord.forEach { midi ->
                notes.add(NoteEvent(b, 4.4f, midi + 12, 0.13f, Timbre.PAD))
            }
            notes.add(NoteEvent(b + 0.5f, 2.4f, chord[1] + 12, 0.14f, Timbre.MUSIC_BOX))
            notes.add(NoteEvent(b + 2.0f, 2.4f, chord[2] + 12, 0.13f, Timbre.MUSIC_BOX))
            notes.add(NoteEvent(b + 3.0f, 2.2f, chord[3] + 12, 0.12f, Timbre.MUSIC_BOX))
        }
        chimes.forEach { (beat, midi) ->
            notes.add(NoteEvent(beat, 3.0f, midi, 0.24f, Timbre.MUSIC_BOX))
        }
        return MusicTrackScore(MusicTrackOption.STARLIGHT_DRIFT, 32f, notes)
    }

    // Original pastoral 3/4 waltz Gmaj7 -> Em7 -> Cmaj7 -> D6add9 (8 bars = 24 beats)
    private fun buildEmeraldBreeze(): MusicTrackScore {
        val notes = ArrayList<NoteEvent>(96)
        val chords = listOf(
            listOf(43, 50, 54, 59), // Gmaj7
            listOf(40, 47, 50, 55), // Em7
            listOf(48, 52, 55, 59), // Cmaj7
            listOf(50, 54, 57, 62), // D6/D
            listOf(43, 50, 54, 59), // Gmaj7
            listOf(45, 48, 52, 55), // Am7
            listOf(48, 52, 55, 62), // Cmaj9
            listOf(50, 54, 57, 61)  // Dmaj7 soft lift
        )
        val lead = listOf(
            0f to 74, 1.0f to 71, 2.0f to 74,
            3f to 76, 4.5f to 74,
            6f to 71, 7.0f to 72, 8.0f to 74,
            9f to 78, 10.5f to 74,
            12f to 79, 13.0f to 78, 14.0f to 74,
            15f to 76, 16.5f to 72,
            18f to 74, 19.0f to 76, 20.0f to 79,
            21f to 78, 22.5f to 74
        )

        chords.forEachIndexed { bar, chord ->
            val b = bar * 3f
            notes.add(NoteEvent(b, 3.3f, chord[0], 0.28f, Timbre.BASS))
            chord.drop(1).forEach { midi ->
                notes.add(NoteEvent(b, 3.2f, midi, 0.14f, Timbre.PAD))
            }
            notes.add(NoteEvent(b, 2.0f, chord[1] + 12, 0.17f, Timbre.FELT_PIANO))
            notes.add(NoteEvent(b + 1.0f, 1.9f, chord[2] + 12, 0.15f, Timbre.FELT_PIANO))
            notes.add(NoteEvent(b + 2.0f, 1.9f, chord[3] + 12, 0.15f, Timbre.FELT_PIANO))
        }
        lead.forEach { (beat, midi) ->
            notes.add(NoteEvent(beat, 2.4f, midi, 0.26f, Timbre.FELT_PIANO))
        }
        return MusicTrackScore(MusicTrackOption.EMERALD_BREEZE, 24f, notes)
    }
}

object BackgroundMusicPlayer {

    private const val SAMPLE_RATE = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playJob: Job? = null

    @Volatile
    private var enabled: Boolean = true

    @Volatile
    private var volume: Float = 0.55f

    @Volatile
    private var foreground: Boolean = true

    @Volatile
    private var selectedOption: MusicTrackOption = MusicTrackOption.AUTO

    private var trackCache = HashMap<MusicTrackOption, FloatArray>(3)

    fun updateState(musicEnabled: Boolean, musicVolume: Float, isForeground: Boolean) {
        enabled = musicEnabled
        volume = musicVolume.coerceIn(0f, 1f)
        foreground = isForeground
        syncPlayback()
    }

    fun selectTrack(option: MusicTrackOption) {
        if (selectedOption == option) return
        selectedOption = option
        if (playJob != null) {
            stopInternal()
            syncPlayback()
        }
    }

    fun currentTrackOption(): MusicTrackOption = selectedOption

    fun renderTrackSamplesForTest(option: MusicTrackOption): FloatArray {
        val score = OriginalScores.all[option] ?: OriginalScores.all.getValue(MusicTrackOption.MEADOW_MORNING)
        return synthesizeLoop(score)
    }

    private fun syncPlayback() {
        val shouldPlay = enabled && foreground && volume > 0.01f
        if (shouldPlay && playJob == null) {
            startInternal()
        } else if (!shouldPlay && playJob != null) {
            stopInternal()
        }
    }

    private fun startInternal() {
        playJob?.cancel()
        playJob = scope.launch {
            var track: AudioTrack? = null
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)

                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(SAMPLE_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                track.play()

                val playable = MusicTrackOption.playableTracks
                var autoIdx = 0
                var loopsPlayedOnTrack = 0
                var fadeInSamples = (SAMPLE_RATE * 1.1f).toInt()
                var fadeProgress = 0
                val chunkSize = 2048
                val outBuf = ShortArray(chunkSize)

                while (isActive && enabled && foreground) {
                    val activeOption = if (selectedOption == MusicTrackOption.AUTO) {
                        playable[autoIdx % playable.size]
                    } else {
                        selectedOption
                    }
                    val loop = synchronized(trackCache) {
                        trackCache.getOrPut(activeOption) {
                            synthesizeLoop(OriginalScores.all.getValue(activeOption))
                        }
                    }

                    var cursor = 0
                    while (cursor < loop.size && isActive && enabled && foreground) {
                        val currentOpt = selectedOption
                        if (currentOpt != MusicTrackOption.AUTO && currentOpt != activeOption) break
                        val curVol = volume
                        val count = minOf(chunkSize, loop.size - cursor)
                        val masterGain = (curVol * 0.42f).coerceIn(0f, 0.46f)
                        for (i in 0 until count) {
                            val env = if (fadeProgress < fadeInSamples) {
                                fadeProgress++
                                fadeProgress.toFloat() / fadeInSamples.toFloat()
                            } else 1f
                            val s = (loop[cursor + i] * masterGain * env)
                            outBuf[i] = (s * Short.MAX_VALUE).toInt()
                                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                                .toShort()
                        }
                        val written = track.write(outBuf, 0, count)
                        if (written < 0) {
                            delay(20L)
                            break
                        }
                        cursor += count
                    }

                    if (selectedOption == MusicTrackOption.AUTO) {
                        loopsPlayedOnTrack++
                        if (loopsPlayedOnTrack >= 2) {
                            loopsPlayedOnTrack = 0
                            autoIdx = (autoIdx + 1) % playable.size
                            fadeProgress = 0
                            fadeInSamples = (SAMPLE_RATE * 0.9f).toInt()
                        }
                    }
                }
            } catch (_: Throwable) {
                // Gracefully ignore audio errors on headless environments
            } finally {
                try {
                    track?.pause()
                    track?.flush()
                    track?.stop()
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun stopInternal() {
        playJob?.cancel()
        playJob = null
    }

    private fun synthesizeLoop(score: MusicTrackScore): FloatArray {
        val secPerBeat = 60f / score.option.bpm
        val loopSamples = (score.totalBeats * secPerBeat * SAMPLE_RATE).toInt()
        val tailSamples = (SAMPLE_RATE * 3.0f).toInt()
        val mix = FloatArray(loopSamples + tailSamples)

        for (ev in score.notes) {
            val start = (ev.beatOffset * secPerBeat * SAMPLE_RATE).toInt()
            val durSamples = (ev.durationBeats * secPerBeat * SAMPLE_RATE).toInt()
            val freq = midiToFreq(ev.midiNote)
            val twoPiF = (2.0 * PI * freq).toFloat()

            for (i in 0 until durSamples) {
                val idx = start + i
                if (idx >= mix.size) break
                val t = i.toFloat() / SAMPLE_RATE.toFloat()
                val progress = i.toFloat() / durSamples.toFloat()
                val sample = when (ev.timbre) {
                    Timbre.PAD -> {
                        val att = (t / 0.45f).coerceIn(0f, 1f)
                        val rel = ((1f - progress) / 0.28f).coerceIn(0f, 1f)
                        val env = att * att * rel
                        val w = (
                            0.62f * sin(twoPiF * t) +
                                0.22f * sin(twoPiF * 1.0025f * t) +
                                0.16f * sin(twoPiF * 0.9975f * t)
                            )
                        w * env * ev.velocity
                    }
                    Timbre.FELT_PIANO -> {
                        val att = (t / 0.016f).coerceIn(0f, 1f)
                        val env = att * exp(-1.55f * t)
                        val over = exp(-3.8f * t)
                        val w = 0.78f * sin(twoPiF * t) +
                            0.18f * over * sin(2f * twoPiF * t) +
                            0.06f * over * over * sin(3f * twoPiF * t)
                        w * env * ev.velocity
                    }
                    Timbre.MUSIC_BOX -> {
                        val att = (t / 0.008f).coerceIn(0f, 1f)
                        val env = att * exp(-1.85f * t)
                        val shimmer = exp(-4.5f * t)
                        val w = 0.74f * sin(twoPiF * t) +
                            0.20f * shimmer * sin(2f * twoPiF * t) +
                            0.08f * shimmer * sin(4f * twoPiF * t)
                        w * env * ev.velocity
                    }
                    Timbre.BASS -> {
                        val att = (t / 0.12f).coerceIn(0f, 1f)
                        val rel = ((1f - progress) / 0.25f).coerceIn(0f, 1f)
                        val env = att * rel * exp(-0.42f * t)
                        val w = 0.85f * sin(twoPiF * t) + 0.15f * sin(2f * twoPiF * t)
                        w * env * ev.velocity
                    }
                }
                mix[idx] += sample
            }
        }

        // Gentle warm feedback echo for spatial softness
        val delaySamples = (SAMPLE_RATE * 0.34f).toInt()
        val wet = FloatArray(mix.size)
        for (i in mix.indices) {
            val prev = if (i >= delaySamples) wet[i - delaySamples] else 0f
            val e = mix[i] + prev * 0.30f
            wet[i] = e
        }

        // Fold tail cleanly back onto the start for a seamless click-free loop + gentle 1-pole LP filter
        val out = FloatArray(loopSamples)
        var lpState = 0f
        for (i in 0 until loopSamples) {
            val tail = if (i < tailSamples) wet[loopSamples + i] else 0f
            val dryWet = mix[i] * 0.78f + (wet[i] + tail * 0.82f) * 0.26f
            lpState += (dryWet - lpState) * 0.38f
            out[i] = tanh(lpState.toDouble() * 1.15).toFloat() * 0.86f
        }
        return out
    }
}

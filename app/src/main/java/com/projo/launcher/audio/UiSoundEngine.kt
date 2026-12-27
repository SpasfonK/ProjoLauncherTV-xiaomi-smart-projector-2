package com.projo.launcher.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import com.projo.launcher.data.SoundProfile
import com.projo.launcher.data.SoundVolumeLevel
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Moteur de bruitages UI procéduraux (synthèse PCM 44.1 kHz -> SoundPool) :
 * - Latence quasi nulle (< 10 ms), aucun fichier MP3 lourd, aucune dépendance externe
 * - Enveloppes douces (attaque progressive 2-4 ms, décroissance exponentielle) sans clic sec ni fréquence aiguë agaçante
 * - Micro-variation de hauteur sur le défilement pour éviter l'effet robotique
 * - Utilise USAGE_ASSISTANCE_SONIFICATION (ne coupe jamais la musique ou un film en arrière-plan)
 */
class UiSoundEngine(context: Context) {

    private val appContext = context.applicationContext
    private val sfxDir = File(appContext.cacheDir, "projo_sfx_v1").apply { mkdirs() }

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private data class ProfileSounds(
        val moveId: Int,
        val clickId: Int,
        val backId: Int,
        val focusId: Int
    )

    private val loaded = mutableMapOf<SoundProfile, ProfileSounds>()
    @Volatile private var currentProfile: SoundProfile = SoundProfile.WOOD_SOFT
    @Volatile private var currentGain: Float = SoundVolumeLevel.MEDIUM.gain
    @Volatile private var ready: Boolean = false

    private var lastMoveAt = 0L
    private var moveAlternator = false
    private val bootTimestamp = SystemClock.elapsedRealtime()

    init {
        Thread {
            try {
                generateAndLoadAll()
                ready = true
            } catch (_: Exception) {
            }
        }.start()
    }

    fun configure(profile: SoundProfile, volume: SoundVolumeLevel) {
        currentProfile = profile
        currentGain = volume.gain
    }

    fun playMove() {
        if (!ready || currentProfile == SoundProfile.OFF) return
        val now = SystemClock.elapsedRealtime()
        // Ignore le focus initial au tout premier affichage pour éviter un bruit parasite à l'ouverture
        if (now - bootTimestamp < 450L) return
        if (now - lastMoveAt < 48L) return
        lastMoveAt = now

        val s = loaded[currentProfile] ?: return
        moveAlternator = !moveAlternator
        val pitch = if (moveAlternator) 1.0f else 1.035f
        soundPool.play(s.moveId, currentGain * 0.65f, currentGain * 0.65f, 1, 0, pitch)
    }

    fun playClick() {
        if (!ready || currentProfile == SoundProfile.OFF) return
        val s = loaded[currentProfile] ?: return
        soundPool.play(s.clickId, currentGain * 0.85f, currentGain * 0.85f, 2, 0, 1.0f)
    }

    fun playBack() {
        if (!ready || currentProfile == SoundProfile.OFF) return
        val s = loaded[currentProfile] ?: return
        soundPool.play(s.backId, currentGain * 0.72f, currentGain * 0.72f, 2, 0, 1.0f)
    }

    fun playFocusChime() {
        if (!ready || currentProfile == SoundProfile.OFF) return
        val s = loaded[currentProfile] ?: return
        soundPool.play(s.focusId, currentGain * 0.90f, currentGain * 0.90f, 3, 0, 1.0f)
    }

    fun release() {
        runCatching { soundPool.release() }
    }

    private fun generateAndLoadAll() {
        loaded[SoundProfile.WOOD_SOFT] = ProfileSounds(
            moveId = loadWav("wood_move.wav") { synthSweep(0.028, 350.0, 215.0, 0.38, decay = 95.0, harmonic2 = 0.14) },
            clickId = loadWav("wood_click.wav") { synthTwoNotes(0.085, 523.25, 783.99, 0.42, splitAt = 0.026, decay = 32.0) },
            backId = loadWav("wood_back.wav") { synthTwoNotes(0.065, 392.0, 293.66, 0.36, splitAt = 0.024, decay = 38.0) },
            focusId = loadWav("wood_focus.wav") { synthChord(0.16, doubleArrayOf(392.0, 587.33, 783.99), 0.34, decay = 18.0) }
        )

        loaded[SoundProfile.CINEMA_MINIMAL] = ProfileSounds(
            moveId = loadWav("cin_move.wav") { synthSweep(0.024, 185.0, 108.0, 0.46, decay = 115.0, harmonic2 = 0.08) },
            clickId = loadWav("cin_click.wav") { synthSweep(0.062, 460.0, 520.0, 0.36, decay = 48.0, harmonic2 = 0.18) },
            backId = loadWav("cin_back.wav") { synthSweep(0.050, 240.0, 145.0, 0.40, decay = 55.0, harmonic2 = 0.06) },
            focusId = loadWav("cin_focus.wav") { synthChord(0.18, doubleArrayOf(329.63, 493.88, 659.25), 0.34, decay = 16.0) }
        )

        loaded[SoundProfile.RETRO_SOFT] = ProfileSounds(
            moveId = loadWav("ret_move.wav") { synthSoftTriangle(0.026, 440.0, 490.0, 0.30, decay = 90.0) },
            clickId = loadWav("ret_click.wav") { synthTwoNotes(0.080, 587.33, 880.0, 0.34, splitAt = 0.028, decay = 34.0) },
            backId = loadWav("ret_back.wav") { synthTwoNotes(0.065, 440.0, 329.63, 0.30, splitAt = 0.025, decay = 38.0) },
            focusId = loadWav("ret_focus.wav") { synthChord(0.15, doubleArrayOf(440.0, 554.37, 659.25), 0.30, decay = 20.0) }
        )
    }

    private fun loadWav(fileName: String, generator: () -> ShortArray): Int {
        val file = File(sfxDir, fileName)
        if (!file.exists() || file.length() < 64L) {
            val pcm = generator()
            writeWavFile(file, pcm, SAMPLE_RATE)
        }
        return soundPool.load(file.absolutePath, 1)
    }

    private fun synthSweep(
        durationSec: Double,
        startHz: Double,
        endHz: Double,
        amp: Double,
        decay: Double,
        harmonic2: Double
    ): ShortArray {
        val n = (SAMPLE_RATE * durationSec).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        val attackSec = 0.0025
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val progress = i.toDouble() / n
            val freq = startHz + (endHz - startHz) * progress
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val attack = if (t < attackSec) (t / attackSec) else 1.0
            val tailFade = if (progress > 0.85) ((1.0 - progress) / 0.15) else 1.0
            val env = attack * exp(-decay * t) * tailFade
            val raw = sin(phase) + harmonic2 * sin(2.0 * phase)
            out[i] = (raw * env * amp * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthSoftTriangle(
        durationSec: Double,
        startHz: Double,
        endHz: Double,
        amp: Double,
        decay: Double
    ): ShortArray {
        val n = (SAMPLE_RATE * durationSec).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        val attackSec = 0.003
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val progress = i.toDouble() / n
            val freq = startHz + (endHz - startHz) * progress
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val attack = if (t < attackSec) (t / attackSec) else 1.0
            val env = attack * exp(-decay * t)
            // Doux mélange sinus + 3e harmonique légère (façon triangle filtré)
            val raw = 0.88 * sin(phase) - 0.12 * sin(3.0 * phase)
            out[i] = (raw * env * amp * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthTwoNotes(
        durationSec: Double,
        freq1: Double,
        freq2: Double,
        amp: Double,
        splitAt: Double,
        decay: Double
    ): ShortArray {
        val n = (SAMPLE_RATE * durationSec).toInt()
        val out = ShortArray(n)
        var p1 = 0.0
        var p2 = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            p1 += 2.0 * PI * freq1 / SAMPLE_RATE
            val env1 = (if (t < 0.003) t / 0.003 else 1.0) * exp(-decay * 1.3 * t)
            var sample = sin(p1) * env1 * 0.72
            if (t >= splitAt) {
                val t2 = t - splitAt
                p2 += 2.0 * PI * freq2 / SAMPLE_RATE
                val env2 = (if (t2 < 0.003) t2 / 0.003 else 1.0) * exp(-decay * t2)
                sample += (sin(p2) + 0.12 * sin(2.0 * p2)) * env2 * 0.78
            }
            out[i] = (sample * amp * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthChord(
        durationSec: Double,
        freqs: DoubleArray,
        amp: Double,
        decay: Double
    ): ShortArray {
        val n = (SAMPLE_RATE * durationSec).toInt()
        val out = ShortArray(n)
        val phases = DoubleArray(freqs.size)
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val progress = i.toDouble() / n
            var sum = 0.0
            for (k in freqs.indices) {
                val stagger = k * 0.018
                if (t >= stagger) {
                    val tk = t - stagger
                    phases[k] += 2.0 * PI * freqs[k] / SAMPLE_RATE
                    val atk = if (tk < 0.006) tk / 0.006 else 1.0
                    sum += sin(phases[k]) * atk * exp(-decay * tk)
                }
            }
            val tail = if (progress > 0.85) ((1.0 - progress) / 0.15) else 1.0
            val v = (sum / freqs.size) * tail * amp * Short.MAX_VALUE
            out[i] = v.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun writeWavFile(file: File, pcm: ShortArray, sampleRate: Int) {
        val dataSize = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }
        val body = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (s in pcm) body.putShort(s)
        FileOutputStream(file).use { fos ->
            fos.write(header.array())
            fos.write(body.array())
        }
    }

    companion object {
        private const val SAMPLE_RATE = 44100
    }
}

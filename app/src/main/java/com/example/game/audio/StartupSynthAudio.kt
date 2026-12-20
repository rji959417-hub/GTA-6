package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural PCM synthesizer for the original NS Arena startup sequence.
 * Generates a short neon whoosh (splash) and an energy burst sweep (intro) with zero
 * external audio files.
 */
object StartupSynthAudio {
  private const val SAMPLE_RATE = 22050

  fun playSplashWhoosh(volumeScale: Float = 0.55f) {
    val safeVol = volumeScale.coerceIn(0f, 1f)
    if (safeVol <= 0.01f) return
    playPcmAsync(durationSec = 0.92f) { t, progress, noiseState ->
      // Smooth bell envelope: gentle rise, tight crest, airy tail
      val attack = (progress / 0.24f).coerceIn(0f, 1f)
      val decay = exp(-((progress - 0.30f).coerceAtLeast(0f)) * 4.4f)
      val env = (attack * attack * (3f - 2f * attack)) * decay

      // Sweeped bandpass-like filtered noise for the whoosh body
      val rawNoise = noiseState.next()
      val cutoff = 0.04f + 0.34f * sin(progress * PI.toFloat()).coerceIn(0f, 1f)
      noiseState.lp1 += (rawNoise - noiseState.lp1) * cutoff
      noiseState.lp2 += (noiseState.lp1 - noiseState.lp2) * (cutoff * 0.72f)
      val airWhoosh = (noiseState.lp1 - noiseState.lp2 * 0.65f) * 1.35f

      // Subtle cyan/magenta harmonic neon shimmer
      val freqA = 135f + 290f * progress * (1.15f - 0.35f * progress)
      val freqB = 202f + 420f * progress * (1.10f - 0.30f * progress)
      val chime = (sin(2.0 * PI * freqA * t) * 0.14 + sin(2.0 * PI * freqB * t) * 0.07).toFloat()

      ((airWhoosh * 0.65f + chime * 0.45f) * env * safeVol).coerceIn(-0.92f, 0.92f)
    }
  }

  fun playIntroEnergyBurst(volumeScale: Float = 0.50f) {
    val safeVol = volumeScale.coerceIn(0f, 1f)
    if (safeVol <= 0.01f) return
    playPcmAsync(durationSec = 0.88f) { t, progress, noiseState ->
      // Fast punchy impact crest followed by shimmering sub-drop tail
      val attack = (progress / 0.08f).coerceIn(0f, 1f)
      val tail = exp(-progress * 3.8f)
      val env = attack * tail

      val subFreq = 180f * exp(-progress * 2.2f) + 48f
      val sub = sin(2.0 * PI * subFreq * t).toFloat() * 0.48f

      val rawNoise = noiseState.next()
      val cutoff = 0.42f * (1f - progress * 0.78f).coerceIn(0.05f, 0.45f)
      noiseState.lp1 += (rawNoise - noiseState.lp1) * cutoff
      val burstNoise = noiseState.lp1 * exp(-progress * 5.2f) * 0.95f

      val shimmer =
        (sin(2.0 * PI * (520f + 160f * progress) * t) * 0.09 * exp(-progress * 2.6f)).toFloat()

      ((sub + burstNoise + shimmer) * env * safeVol).coerceIn(-0.92f, 0.92f)
    }
  }

  private class NoiseState {
    private val rng = Random(0x4E53_2026)
    var lp1: Float = 0f
    var lp2: Float = 0f
    fun next(): Float = rng.nextFloat() * 2f - 1f
  }

  private fun playPcmAsync(
    durationSec: Float,
    sampleFn: (t: Double, progress: Float, noise: NoiseState) -> Float,
  ) {
    thread(isDaemon = true, name = "ns-startup-audio") {
      var track: AudioTrack? = null
      try {
        val count = (SAMPLE_RATE * durationSec).toInt().coerceAtLeast(1024)
        val samples = ShortArray(count)
        val noise = NoiseState()
        for (i in 0 until count) {
          val p = i.toFloat() / (count - 1).coerceAtLeast(1).toFloat()
          val t = i.toDouble() / SAMPLE_RATE.toDouble()
          val v = sampleFn(t, p, noise).coerceIn(-1f, 1f)
          samples[i] = (v * Short.MAX_VALUE).toInt().toShort()
        }
        val bytes = samples.size * 2
        val attrs =
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format =
          AudioFormat.Builder()
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .build()
        val created =
          AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setBufferSizeInBytes(bytes)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track = created
        created.write(samples, 0, samples.size)
        created.play()
        val sleepMs = (durationSec * 1000f).toLong() + 180L
        Thread.sleep(sleepMs)
      } catch (_: Throwable) {
        // Ignore audio device errors gracefully (e.g., muted / headless emulator)
      } finally {
        runCatching {
          track?.stop()
          track?.release()
        }
      }
    }
  }
}

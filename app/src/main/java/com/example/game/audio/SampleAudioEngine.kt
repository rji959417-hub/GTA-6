package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.example.game.state.WeaponType
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

data class PositionalFootstepActor(
  val id: String,
  val x: Float,
  val y: Float,
  val z: Float,
  val speed: Float,
  val runSpeed: Float,
  val isCrouching: Boolean,
)

data class PositionalVehicleActor(
  val id: String,
  val x: Float,
  val y: Float,
  val z: Float,
  val speed: Float,
  val maxSpeed: Float,
)

data class AudioFrameState(
  val isPlaying: Boolean = false,
  val listenerX: Float = 0f,
  val listenerY: Float = 0f,
  val listenerZ: Float = 0f,
  val listenerRightX: Float = 1f,
  val listenerRightZ: Float = 0f,
  val playerOnGround: Boolean = true,
  val playerInWater: Boolean = false,
  val playerInVehicle: Boolean = false,
  val playerCrouching: Boolean = false,
  val playerSpeed: Float = 0f,
  val playerRunSpeed: Float = 4.2f,
  val activeVehicleSpeed: Float = 0f,
  val activeVehicleMaxSpeed: Float = 24f,
  val insideHouse: Boolean = false,
  val isDaytime: Boolean = true,
  val nearbyBots: List<PositionalFootstepActor> = emptyList(),
  val nearbyVehicles: List<PositionalVehicleActor> = emptyList(),
)

/**
 * Sample-accurate stereo audio mixer implementing the audio.json architecture natively on Android:
 * - Single AudioTrack output with master, effects, and ambient gain buses
 * - Soft-knee DynamicsCompressor on the master bus (threshold, knee, ratio, attack, release)
 * - Voice-limited gunshot playback (maxGunshotVoices, stops oldest) with 3D panning + >60m lowpass
 * - Reload playback synced to weapon reloadDurationSec with immediate cancel support
 * - Smooth player/bot footsteps, vehicle engine/rev/horn, water splashes, and indoor/ducked ambience
 * - Mobile-autoplay equivalent: unlocks on first user touch and suspends when app goes to background
 */
class SampleAudioEngine(
  context: Context? = null,
) {
  companion object {
    const val SAMPLE_RATE = 22050
    private const val BUFFER_FRAMES = 512
    private const val TAG = "SampleAudioEngine"
    private const val MAX_BOT_FOOTSTEP_VOICES = 4
    private const val MAX_NEARBY_VEHICLE_VOICES = 2
    private const val BOT_FOOTSTEP_RANGE_M = 30f
    private const val NEARBY_VEHICLE_RANGE_M = 80f
    private const val GUNFIRE_DUCK_RANGE_M = 40f
  }

  private class Voice(
    val sampleId: String,
    val samples: FloatArray,
    val isLoop: Boolean,
    val isAmbient: Boolean,
    val isGunshot: Boolean,
    val isReload: Boolean,
    val positional: Boolean,
    var worldX: Float = 0f,
    var worldY: Float = 0f,
    var worldZ: Float = 0f,
    var baseGain: Float = 1f,
    var playbackRate: Float = 1f,
    var position: Double = 0.0,
    var lpState: Float = 0f,
    var currentLeftGain: Float = 1f,
    var currentRightGain: Float = 1f,
    var targetLeftGain: Float = 1f,
    var targetRightGain: Float = 1f,
    var applyLowpass: Boolean = false,
    var lowpassAlpha: Float = 1f,
    var finished: Boolean = false,
    val createdSeq: Long = 0L,
  )

  private val stateLock = Any()
  @Volatile private var hostContext: Context? = context?.applicationContext
  @Volatile private var config: AudioConfig = AudioConfig.defaultConfig()
  private val decodedSamples = HashMap<String, DecodedAudioSample>()

  @Volatile var loadProgress: Float = 0f
    private set
  @Volatile var isLoaded: Boolean = false
    private set

  @Volatile var isMuted: Boolean = false
  @Volatile var masterGain: Float = 1f
  @Volatile var effectsGain: Float = 1f
  @Volatile var ambientGain: Float = 1f
  @Volatile var appInBackground: Boolean = false
  @Volatile var activeInDeviceBackground: Boolean = false
  // Mobile autoplay policy equivalent: unlocked on the first user touch.
  @Volatile var userUnlocked: Boolean = false
    private set

  @Volatile private var running: Boolean = false
  private var decodeThread: Thread? = null
  private var mixThread: Thread? = null
  @Volatile private var frameState: AudioFrameState = AudioFrameState()

  private var voiceSeqCounter = 0L
  private val oneShotVoices = ArrayList<Voice>(24)
  private var activeReloadVoice: Voice? = null
  private var playerEngineVoice: Voice? = null
  private var natureLoopVoice: Voice? = null
  private var birdsLoopVoice: Voice? = null
  private val botFootstepVoices = HashMap<String, Voice>()
  private val nearbyVehicleVoices = HashMap<String, Voice>()
  private var footstepSlices: List<FloatArray> = emptyList()
  private var footstepSliceCursor: Int = 0

  private var lastRevElapsedMs: Long = 0L
  private var gunfireDuckRemainingSec: Float = 0f
  private var ambientSmoothGain: Float = 1f
  private var ambientBirdsSmooth: Float = 1f
  private var ambientLowpassMix: Float = 0f
  private var ambientLpStateL: Float = 0f
  private var ambientLpStateR: Float = 0f
  private var compressorEnvelope: Float = 0f

  fun setAppContext(context: Context?) {
    hostContext = context?.applicationContext
  }

  fun setBusVolumes(masterPct: Int, effectsPct: Int, ambientPct: Int) {
    masterGain = (masterPct.coerceIn(0, 100) / 100f)
    effectsGain = (effectsPct.coerceIn(0, 100) / 100f)
    ambientGain = (ambientPct.coerceIn(0, 100) / 100f)
  }

  fun unlockFromUserTouch() {
    userUnlocked = true
  }

  fun hasSample(id: String): Boolean = synchronized(stateLock) { decodedSamples.containsKey(id) }

  fun start() {
    if (running) return
    running = true
    startDecodeThread()
    startMixThread()
  }

  fun stop() {
    running = false
    decodeThread = null
    mixThread = null
    synchronized(stateLock) {
      oneShotVoices.clear()
      activeReloadVoice = null
      playerEngineVoice = null
      natureLoopVoice = null
      birdsLoopVoice = null
      botFootstepVoices.clear()
      nearbyVehicleVoices.clear()
      footstepSlices = emptyList()
      footstepSliceCursor = 0
    }
  }

  fun updateFrame(state: AudioFrameState) {
    frameState = state
  }

  fun playGunshot(
    weapon: WeaponType,
    isPlayer: Boolean,
    x: Float,
    y: Float,
    z: Float,
  ) {
    val cfg = config
    val frame = frameState
    val distToShot =
      if (isPlayer) 0f
      else hypot(hypot(x - frame.listenerX, z - frame.listenerZ), y - frame.listenerY)

    // Duck ambience after nearby gunfire (within 40 m)
    if (isPlayer || distToShot <= GUNFIRE_DUCK_RANGE_M) {
      synchronized(stateLock) {
        gunfireDuckRemainingSec = max(gunfireDuckRemainingSec, cfg.rules.ambient.duckAfterNearbyGunfire.seconds)
      }
    }

    if (!canEmitAudio()) return

    val weaponKey = AudioRuleMath.weaponAudioKey(weapon)
    val weaponEntry = cfg.weaponAudio[weaponKey] ?: cfg.weaponAudio["GUN"] ?: return
    val soundEntry = cfg.sounds[weaponEntry.sampleId] ?: return
    val decoded = synchronized(stateLock) { decodedSamples[weaponEntry.sampleId] } ?: return

    // ~3% random pitch variation per shot for organic automatic fire
    val randomPitch = 1f + (Random.nextFloat() * 0.06f - 0.03f)
    val rate = (weaponEntry.pitch * randomPitch).coerceIn(0.35f, 3.5f)
    val gain = soundEntry.gain * weaponEntry.gain

    synchronized(stateLock) {
      // Enforce maxGunshotVoices by stopping the oldest active gunshot
      val maxVoices = cfg.rules.mix.maxGunshotVoices.coerceAtLeast(1)
      var gunCount = 0
      var oldestGun: Voice? = null
      for (v in oneShotVoices) {
        if (v.isGunshot && !v.finished) {
          gunCount++
          if (oldestGun == null || v.createdSeq < oldestGun.createdSeq) {
            oldestGun = v
          }
        }
      }
      if (gunCount >= maxVoices && oldestGun != null) {
        oldestGun.finished = true
        oneShotVoices.remove(oldestGun)
      }

      val voice =
        Voice(
          sampleId = weaponEntry.sampleId,
          samples = decoded.samples,
          isLoop = false,
          isAmbient = false,
          isGunshot = true,
          isReload = false,
          positional = !isPlayer,
          worldX = x,
          worldY = y,
          worldZ = z,
          baseGain = gain,
          playbackRate = rate,
          createdSeq = ++voiceSeqCounter,
        )
      if (!isPlayer) {
        applyPositionalParams(voice, frame, cfg.rules.positional)
        voice.currentLeftGain = voice.targetLeftGain
        voice.currentRightGain = voice.targetRightGain
      } else {
        voice.currentLeftGain = gain
        voice.currentRightGain = gain
        voice.targetLeftGain = gain
        voice.targetRightGain = gain
      }
      oneShotVoices += voice
    }
  }

  fun startReload(weapon: WeaponType, reloadDurationSec: Float) {
    if (!canEmitAudio()) return
    val cfg = config
    val sampleId = AudioRuleMath.reloadSampleId(weapon, cfg.rules.reload)
    val soundEntry = cfg.sounds[sampleId] ?: return
    val decoded = synchronized(stateLock) { decodedSamples[sampleId] } ?: return
    val rate = AudioRuleMath.computeReloadPlaybackRate(decoded.durationSec, reloadDurationSec, cfg.rules.reload)

    synchronized(stateLock) {
      // Stop any previous reload immediately
      activeReloadVoice?.let {
        it.finished = true
        oneShotVoices.remove(it)
      }
      val voice =
        Voice(
          sampleId = sampleId,
          samples = decoded.samples,
          isLoop = false,
          isAmbient = false,
          isGunshot = false,
          isReload = true,
          positional = false,
          baseGain = soundEntry.gain,
          playbackRate = rate,
          currentLeftGain = soundEntry.gain,
          currentRightGain = soundEntry.gain,
          targetLeftGain = soundEntry.gain,
          targetRightGain = soundEntry.gain,
          createdSeq = ++voiceSeqCounter,
        )
      activeReloadVoice = voice
      oneShotVoices += voice
    }
  }

  fun stopReload() {
    synchronized(stateLock) {
      activeReloadVoice?.let {
        it.finished = true
        oneShotVoices.remove(it)
      }
      activeReloadVoice = null
    }
  }

  fun playWaterSplash(fallSpeed: Float, isPlayer: Boolean, x: Float, y: Float, z: Float) {
    if (!canEmitAudio()) return
    val cfg = config
    val pickA = Random.nextBoolean()
    val sampleId = if (pickA) "water_splash_a" else "water_splash_b"
    val fallbackId = if (pickA) "water_splash_b" else "water_splash_a"
    val (resolvedId, decoded) =
      synchronized(stateLock) {
        val d = decodedSamples[sampleId]
        if (d != null) sampleId to d
        else {
          val fb = decodedSamples[fallbackId]
          if (fb != null) fallbackId to fb else return
        }
      }
    val entry = cfg.sounds[resolvedId] ?: return
    val gain = AudioRuleMath.computeWaterSplashGain(entry.gain, fallSpeed)
    spawnOneShot(
      sampleId = resolvedId,
      decoded = decoded,
      gain = gain,
      rate = 1f + (Random.nextFloat() * 0.08f - 0.04f),
      positional = !isPlayer,
      x = x,
      y = y,
      z = z,
    )
  }

  fun playEngineRev(isPlayer: Boolean, x: Float, y: Float, z: Float, bypassCooldown: Boolean = false) {
    if (!canEmitAudio()) return
    val cfg = config
    val nowMs = System.currentTimeMillis()
    val cooldownMs = (cfg.rules.vehicle.revCooldownSec * 1000f).toLong()
    if (isPlayer && !bypassCooldown && nowMs - lastRevElapsedMs < cooldownMs) return
    if (isPlayer) lastRevElapsedMs = nowMs

    val entry = cfg.sounds["engine_rev"] ?: return
    val decoded = synchronized(stateLock) { decodedSamples["engine_rev"] } ?: return
    spawnOneShot(
      sampleId = "engine_rev",
      decoded = decoded,
      gain = entry.gain,
      rate = 1f,
      positional = !isPlayer,
      x = x,
      y = y,
      z = z,
    )
  }

  fun playCarHorn(isPlayer: Boolean, x: Float, y: Float, z: Float) {
    if (!canEmitAudio()) return
    val cfg = config
    val entry = cfg.sounds["car_horn"] ?: return
    val decoded = synchronized(stateLock) { decodedSamples["car_horn"] } ?: return
    spawnOneShot(
      sampleId = "car_horn",
      decoded = decoded,
      gain = entry.gain,
      rate = 1f,
      positional = !isPlayer,
      x = x,
      y = y,
      z = z,
    )
  }

  /**
   * Plays a single crisp footstep impulse synced directly to the character's actual foot-plant frame.
   */
  fun playPlayerFootstep(
    isLeftFoot: Boolean,
    speedNorm: Float,
    isSprinting: Boolean,
    isCrouching: Boolean,
    isProne: Boolean,
  ) {
    if (!canEmitAudio()) return
    val cfg = config
    val baseEntryGain = cfg.sounds["footsteps_run_loop"]?.gain ?: 0.7f
    val (slice, totalSlices) =
      synchronized(stateLock) {
        if (footstepSlices.isEmpty()) return
        val idx = footstepSliceCursor % footstepSlices.size
        footstepSliceCursor = (footstepSliceCursor + 1) % footstepSlices.size
        footstepSlices[idx] to footstepSlices.size
      }
    if (slice.isEmpty() || totalSlices == 0) return

    val stanceGain =
      when {
        isProne -> 0.28f
        isCrouching -> cfg.rules.footsteps.crouchGainMult
        isSprinting -> 1.10f
        else -> 0.78f + speedNorm.coerceIn(0f, 1f) * 0.22f
      }
    val gain = (baseEntryGain * stanceGain * (0.94f + Random.nextFloat() * 0.12f)).coerceIn(0.05f, 1.4f)
    val sidePitchBias = if (isLeftFoot) -0.025f else 0.025f
    val baseRate =
      when {
        isProne -> 0.78f
        isCrouching -> 0.86f
        isSprinting -> 1.04f
        else -> 0.90f + speedNorm.coerceIn(0f, 1f) * 0.12f
      }
    val rate = (baseRate + sidePitchBias + (Random.nextFloat() * 0.04f - 0.02f)).coerceIn(0.65f, 1.35f)
    // Subtle stereo separation matching left/right foot placement
    val leftGain = gain * (if (isLeftFoot) 1.04f else 0.88f)
    val rightGain = gain * (if (isLeftFoot) 0.88f else 1.04f)

    synchronized(stateLock) {
      val voice =
        Voice(
          sampleId = "footstep_strike",
          samples = slice,
          isLoop = false,
          isAmbient = false,
          isGunshot = false,
          isReload = false,
          positional = false,
          baseGain = gain,
          playbackRate = rate,
          currentLeftGain = leftGain,
          currentRightGain = rightGain,
          targetLeftGain = leftGain,
          targetRightGain = rightGain,
          createdSeq = ++voiceSeqCounter,
        )
      oneShotVoices += voice
    }
  }

  private fun extractFootstepSlices(samples: FloatArray, sampleRate: Int): List<FloatArray> {
    if (samples.isEmpty()) return emptyList()
    val preSamples = (sampleRate * 0.028f).toInt().coerceAtLeast(16)
    val postSamples = (sampleRate * 0.185f).toInt().coerceAtLeast(64)
    val minSpacing = (sampleRate * 0.19f).toInt().coerceAtLeast(128)
    val envWin = (sampleRate * 0.012f).toInt().coerceAtLeast(8)

    // Compute fast energy envelope to locate real footstep impact transients in footsteps_run_loop
    val env = FloatArray(samples.size)
    var acc = 0f
    var maxEnv = 0f
    for (i in samples.indices) {
      val s = abs(samples[i])
      acc += s
      if (i >= envWin) acc -= abs(samples[i - envWin])
      val v = acc / min(i + 1, envWin)
      env[i] = v
      if (v > maxEnv) maxEnv = v
    }

    val slices = ArrayList<FloatArray>(8)
    if (maxEnv > 0.015f) {
      val threshold = maxEnv * 0.34f
      var i = 0
      while (i < env.size && slices.size < 10) {
        if (env[i] >= threshold) {
          // Snap to local peak within next 50ms
          val peakEnd = min(env.size - 1, i + (sampleRate * 0.05f).toInt())
          var peakIdx = i
          var peakVal = env[i]
          for (j in i + 1..peakEnd) {
            if (env[j] > peakVal) {
              peakVal = env[j]
              peakIdx = j
            }
          }
          val start = max(0, peakIdx - preSamples)
          val end = min(samples.size, peakIdx + postSamples)
          if (end - start > sampleRate / 20) {
            slices += createFadedSlice(samples, start, end, sampleRate)
          }
          i = peakIdx + minSpacing
        } else {
          i++
        }
      }
    }

    // Fallback to clean even slices if the sample has uniform energy
    if (slices.isEmpty()) {
      val segLen = min(samples.size, (sampleRate * 0.23f).toInt().coerceAtLeast(128))
      var start = 0
      while (start + segLen / 2 < samples.size && slices.size < 6) {
        val end = min(samples.size, start + segLen)
        slices += createFadedSlice(samples, start, end, sampleRate)
        start += segLen
      }
    }
    return slices
  }

  private fun createFadedSlice(src: FloatArray, start: Int, end: Int, sampleRate: Int): FloatArray {
    val len = (end - start).coerceAtLeast(1)
    val out = FloatArray(len)
    val fadeIn = min(len / 4, (sampleRate * 0.005f).toInt().coerceAtLeast(8))
    val fadeOut = min(len / 2, (sampleRate * 0.032f).toInt().coerceAtLeast(24))
    for (i in 0 until len) {
      var amp = 1f
      if (i < fadeIn) {
        amp = i.toFloat() / fadeIn.toFloat()
      } else if (i >= len - fadeOut) {
        val rem = (len - 1 - i).coerceAtLeast(0)
        amp = rem.toFloat() / fadeOut.toFloat()
      }
      out[i] = src[start + i] * amp
    }
    return out
  }

  private fun spawnOneShot(
    sampleId: String,
    decoded: DecodedAudioSample,
    gain: Float,
    rate: Float,
    positional: Boolean,
    x: Float,
    y: Float,
    z: Float,
  ) {
    val cfg = config
    val frame = frameState
    synchronized(stateLock) {
      val voice =
        Voice(
          sampleId = sampleId,
          samples = decoded.samples,
          isLoop = false,
          isAmbient = false,
          isGunshot = false,
          isReload = false,
          positional = positional,
          worldX = x,
          worldY = y,
          worldZ = z,
          baseGain = gain,
          playbackRate = rate.coerceIn(0.4f, 2.5f),
          createdSeq = ++voiceSeqCounter,
        )
      if (positional) {
        applyPositionalParams(voice, frame, cfg.rules.positional)
        voice.currentLeftGain = voice.targetLeftGain
        voice.currentRightGain = voice.targetRightGain
      } else {
        voice.currentLeftGain = gain
        voice.currentRightGain = gain
        voice.targetLeftGain = gain
        voice.targetRightGain = gain
      }
      oneShotVoices += voice
    }
  }

  private fun canEmitAudio(): Boolean =
    running && !isMuted && userUnlocked && !(appInBackground && !activeInDeviceBackground)

  private fun startDecodeThread() {
    decodeThread =
      thread(start = true, isDaemon = true, name = "ViceAudioDecode") {
        val ctx = hostContext
        if (ctx == null) {
          loadProgress = 1f
          isLoaded = true
          return@thread
        }
        try {
          val loadedConfig = AudioSampleDecoder.loadAudioConfig(ctx)
          config = loadedConfig
          val assetPaths = AudioSampleDecoder.listAllAudioAssetPaths(ctx)
          val soundEntries = loadedConfig.sounds.values.toList()
          val total = max(1, soundEntries.size)
          var completed = 0
          AudioSampleDecoder.Session().use { session ->
            for (entry in soundEntries) {
              if (!running) return@thread
              val assetMatch = AudioRuleMath.resolveAssetName(assetPaths, entry.id, entry.file)
              if (assetMatch != null) {
                val decoded = session.decodeAsset(ctx, assetMatch, SAMPLE_RATE)
                if (decoded != null) {
                  synchronized(stateLock) {
                    decodedSamples[entry.id] = decoded
                  }
                } else {
                  Log.w(TAG, "Failed decoding ${entry.id} from $assetMatch; skipping")
                }
              } else {
                Log.w(TAG, "Missing audio file for ${entry.id} (${entry.file}); skipping")
              }
              completed++
              loadProgress = (completed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            }
          }
          initLoopVoicesLocked()
        } catch (t: Throwable) {
          Log.w(TAG, "Audio preload finished with fallback: ${t.message}")
        } finally {
          loadProgress = 1f
          isLoaded = true
        }
      }
  }

  private fun initLoopVoicesLocked() {
    synchronized(stateLock) {
      val cfg = config
      decodedSamples["footsteps_run_loop"]?.let { d ->
        footstepSlices = extractFootstepSlices(d.samples, d.sampleRate.coerceAtLeast(8000))
        footstepSliceCursor = 0
      }
      decodedSamples["engine_loop"]?.let { d ->
        playerEngineVoice =
          Voice(
            sampleId = "engine_loop",
            samples = d.samples,
            isLoop = true,
            isAmbient = false,
            isGunshot = false,
            isReload = false,
            positional = false,
            baseGain = cfg.sounds["engine_loop"]?.gain ?: 0.3f,
            currentLeftGain = 0f,
            currentRightGain = 0f,
            targetLeftGain = 0f,
            targetRightGain = 0f,
          )
      }
      decodedSamples["ambient_nature_loop"]?.let { d ->
        natureLoopVoice =
          Voice(
            sampleId = "ambient_nature_loop",
            samples = d.samples,
            isLoop = true,
            isAmbient = true,
            isGunshot = false,
            isReload = false,
            positional = false,
            baseGain = cfg.sounds["ambient_nature_loop"]?.gain ?: 1.2f,
            currentLeftGain = 1f,
            currentRightGain = 1f,
            targetLeftGain = 1f,
            targetRightGain = 1f,
          )
      }
      decodedSamples["ambient_birds_loop"]?.let { d ->
        birdsLoopVoice =
          Voice(
            sampleId = "ambient_birds_loop",
            samples = d.samples,
            isLoop = true,
            isAmbient = true,
            isGunshot = false,
            isReload = false,
            positional = false,
            baseGain = cfg.sounds["ambient_birds_loop"]?.gain ?: 1.1f,
            currentLeftGain = 1f,
            currentRightGain = 1f,
            targetLeftGain = 1f,
            targetRightGain = 1f,
          )
      }
    }
  }

  private fun startMixThread() {
    mixThread =
      thread(start = true, isDaemon = true, name = "ViceSampleMixer") {
        val minBuf =
          AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
          )
        val track =
          runCatching {
            AudioTrack.Builder()
              .setAudioAttributes(
                AudioAttributes.Builder()
                  .setUsage(AudioAttributes.USAGE_GAME)
                  .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                  .build()
              )
              .setAudioFormat(
                AudioFormat.Builder()
                  .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                  .setSampleRate(SAMPLE_RATE)
                  .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                  .build()
              )
              .setBufferSizeInBytes(max(minBuf, BUFFER_FRAMES * 4))
              .setTransferMode(AudioTrack.MODE_STREAM)
              .build()
          }.getOrNull() ?: return@thread

        try {
          track.play()
          val outPcm = ShortArray(BUFFER_FRAMES * 2)
          val blockDt = BUFFER_FRAMES.toFloat() / SAMPLE_RATE.toFloat()

          while (running) {
            val suspended = isMuted || !userUnlocked || (appInBackground && !activeInDeviceBackground)
            if (suspended) {
              outPcm.fill(0)
              runCatching { track.write(outPcm, 0, outPcm.size) }
              try {
                Thread.sleep(24)
              } catch (_: InterruptedException) {
                return@thread
              }
              continue
            }

            mixBlock(outPcm, blockDt)
            track.write(outPcm, 0, outPcm.size)
          }
        } catch (_: Throwable) {
          // Audio sink unavailable on headless/emulator environments
        } finally {
          runCatching { track.stop() }
          runCatching { track.release() }
        }
      }
  }

  private fun mixBlock(outPcm: ShortArray, blockDt: Float) {
    val cfg = config
    val frame = frameState
    val mGain = masterGain.coerceIn(0f, 1f)
    val fxGain = effectsGain.coerceIn(0f, 1f)
    val ambBusGain = ambientGain.coerceIn(0f, 1f)
    val comp = cfg.rules.mix.compressor
    val compAttackAlpha = AudioRuleMath.expSmoothingAlpha(1f / SAMPLE_RATE, comp.attackSec)
    val compReleaseAlpha = AudioRuleMath.expSmoothingAlpha(1f / SAMPLE_RATE, comp.releaseSec)

    val footFadeAlpha = AudioRuleMath.expSmoothingAlpha(blockDt, (cfg.rules.footsteps.fadeOutMs / 1000f).coerceAtLeast(0.01f))
    val engineFadeAlpha = AudioRuleMath.expSmoothingAlpha(blockDt, 0.14f)
    val ambientFadeAlpha = AudioRuleMath.expSmoothingAlpha(blockDt, (cfg.rules.ambient.fadeSeconds * 0.35f).coerceAtLeast(0.08f))
    val indoorLpAlpha = AudioRuleMath.onePoleLowpassAlpha(cfg.rules.ambient.insideHouseLowpassHz, SAMPLE_RATE)

    val fxLeft = FloatArray(BUFFER_FRAMES)
    val fxRight = FloatArray(BUFFER_FRAMES)
    val ambLeft = FloatArray(BUFFER_FRAMES)
    val ambRight = FloatArray(BUFFER_FRAMES)

    synchronized(stateLock) {
      // Update ambience ducking & crossfade targets
      if (gunfireDuckRemainingSec > 0f) {
        gunfireDuckRemainingSec = max(0f, gunfireDuckRemainingSec - blockDt)
      }
      val houseMult = if (frame.insideHouse) cfg.rules.ambient.insideHouseGainMult else 1f
      val duckMult = if (gunfireDuckRemainingSec > 0f) cfg.rules.ambient.duckAfterNearbyGunfire.gainMult else 1f
      val targetAmbMult = if (frame.isPlaying) (houseMult * duckMult) else 0.7f
      val targetBirds = if (frame.isDaytime) 1f else 0f
      val targetIndoorLp = if (frame.insideHouse) 1f else 0f

      ambientSmoothGain += (targetAmbMult - ambientSmoothGain) * ambientFadeAlpha
      ambientBirdsSmooth += (targetBirds - ambientBirdsSmooth) * ambientFadeAlpha
      ambientLowpassMix += (targetIndoorLp - ambientLowpassMix) * ambientFadeAlpha

      // 1. Ambient loops
      natureLoopVoice?.let { v ->
        v.targetLeftGain = v.baseGain * ambientSmoothGain
        v.targetRightGain = v.baseGain * ambientSmoothGain
        renderVoice(v, ambLeft, ambRight, gainSmoothAlpha = ambientFadeAlpha)
      }
      birdsLoopVoice?.let { v ->
        val g = v.baseGain * ambientSmoothGain * ambientBirdsSmooth
        v.targetLeftGain = g
        v.targetRightGain = g
        renderVoice(v, ambLeft, ambRight, gainSmoothAlpha = ambientFadeAlpha)
      }

      // Smoothly lowpass ambience when inside a house (600 Hz)
      if (ambientLowpassMix > 0.01f) {
        val mix = ambientLowpassMix.coerceIn(0f, 1f)
        for (i in 0 until BUFFER_FRAMES) {
          ambientLpStateL += indoorLpAlpha * (ambLeft[i] - ambientLpStateL)
          ambientLpStateR += indoorLpAlpha * (ambRight[i] - ambientLpStateR)
          ambLeft[i] = ambLeft[i] * (1f - mix) + ambientLpStateL * mix
          ambRight[i] = ambRight[i] * (1f - mix) + ambientLpStateR * mix
        }
      }

      // 2. Player footsteps are triggered sample-accurately per animation foot strike via playPlayerFootstep()

      // 3. Positional bot footsteps (within 30 m)
      val botDecoded = decodedSamples["footsteps_run_loop"]
      if (botDecoded != null) {
        val activeBotIds = HashSet<String>()
        val nearBots =
          frame.nearbyBots
            .asSequence()
            .filter { it.speed > 0.2f }
            .map { bot ->
              val d = hypot(hypot(bot.x - frame.listenerX, bot.z - frame.listenerZ), bot.y - frame.listenerY)
              bot to d
            }
            .filter { it.second <= BOT_FOOTSTEP_RANGE_M }
            .sortedBy { it.second }
            .take(MAX_BOT_FOOTSTEP_VOICES)
            .toList()
        for ((bot, _) in nearBots) {
          activeBotIds += bot.id
          val voice =
            botFootstepVoices.getOrPut(bot.id) {
              Voice(
                sampleId = "footsteps_run_loop",
                samples = botDecoded.samples,
                isLoop = true,
                isAmbient = false,
                isGunshot = false,
                isReload = false,
                positional = true,
                baseGain = (cfg.sounds["footsteps_run_loop"]?.gain ?: 0.7f) * 0.85f,
                currentLeftGain = 0f,
                currentRightGain = 0f,
              )
            }
          voice.worldX = bot.x
          voice.worldY = bot.y
          voice.worldZ = bot.z
          val baseG = AudioRuleMath.computeFootstepGain(voice.baseGain, bot.isCrouching, cfg.rules.footsteps)
          voice.playbackRate = AudioRuleMath.computeFootstepRate(bot.speed, bot.runSpeed, bot.isCrouching, cfg.rules.footsteps)
          val pos = AudioRuleMath.computePositionalMix(
            bot.x - frame.listenerX,
            bot.y - frame.listenerY,
            bot.z - frame.listenerZ,
            frame.listenerRightX,
            frame.listenerRightZ,
            cfg.rules.positional,
          )
          voice.targetLeftGain = pos.leftGain * baseG
          voice.targetRightGain = pos.rightGain * baseG
          voice.applyLowpass = pos.applyLowpass
          voice.lowpassAlpha = AudioRuleMath.onePoleLowpassAlpha(cfg.rules.positional.lowpassHz, SAMPLE_RATE)
        }
        val botIter = botFootstepVoices.entries.iterator()
        while (botIter.hasNext()) {
          val entry = botIter.next()
          val v = entry.value
          if (entry.key !in activeBotIds) {
            v.targetLeftGain = 0f
            v.targetRightGain = 0f
            if (v.currentLeftGain < 0.002f && v.currentRightGain < 0.002f) {
              botIter.remove()
              continue
            }
          }
          renderVoice(v, fxLeft, fxRight, gainSmoothAlpha = footFadeAlpha)
        }
      }

      // 4. Player vehicle engine loop
      playerEngineVoice?.let { v ->
        if (frame.isPlaying && frame.playerInVehicle) {
          val g = AudioRuleMath.computeVehicleEngineGain(v.baseGain, frame.activeVehicleSpeed, frame.activeVehicleMaxSpeed)
          v.targetLeftGain = g
          v.targetRightGain = g
          v.playbackRate = AudioRuleMath.computeVehicleEngineRate(frame.activeVehicleSpeed, frame.activeVehicleMaxSpeed)
        } else {
          v.targetLeftGain = 0f
          v.targetRightGain = 0f
        }
        if (frame.playerInVehicle || v.currentLeftGain > 0.002f) {
          renderVoice(v, fxLeft, fxRight, gainSmoothAlpha = engineFadeAlpha)
        }
      }

      // 5. Nearby positional vehicle engine loops
      val vehDecoded = decodedSamples["engine_loop"]
      if (vehDecoded != null) {
        val activeVehIds = HashSet<String>()
        val nearVehicles =
          frame.nearbyVehicles
            .asSequence()
            .filter { abs(it.speed) > 0.8f }
            .map { v ->
              val d = hypot(hypot(v.x - frame.listenerX, v.z - frame.listenerZ), v.y - frame.listenerY)
              v to d
            }
            .filter { it.second <= NEARBY_VEHICLE_RANGE_M }
            .sortedBy { it.second }
            .take(MAX_NEARBY_VEHICLE_VOICES)
            .toList()
        for ((veh, _) in nearVehicles) {
          activeVehIds += veh.id
          val voice =
            nearbyVehicleVoices.getOrPut(veh.id) {
              Voice(
                sampleId = "engine_loop",
                samples = vehDecoded.samples,
                isLoop = true,
                isAmbient = false,
                isGunshot = false,
                isReload = false,
                positional = true,
                baseGain = (cfg.sounds["engine_loop"]?.gain ?: 0.3f) * 0.9f,
                currentLeftGain = 0f,
                currentRightGain = 0f,
              )
            }
          voice.worldX = veh.x
          voice.worldY = veh.y
          voice.worldZ = veh.z
          val baseG = AudioRuleMath.computeVehicleEngineGain(voice.baseGain, veh.speed, veh.maxSpeed)
          voice.playbackRate = AudioRuleMath.computeVehicleEngineRate(veh.speed, veh.maxSpeed)
          val pos = AudioRuleMath.computePositionalMix(
            veh.x - frame.listenerX,
            veh.y - frame.listenerY,
            veh.z - frame.listenerZ,
            frame.listenerRightX,
            frame.listenerRightZ,
            cfg.rules.positional,
          )
          voice.targetLeftGain = pos.leftGain * baseG
          voice.targetRightGain = pos.rightGain * baseG
          voice.applyLowpass = pos.applyLowpass
          voice.lowpassAlpha = AudioRuleMath.onePoleLowpassAlpha(cfg.rules.positional.lowpassHz, SAMPLE_RATE)
        }
        val vehIter = nearbyVehicleVoices.entries.iterator()
        while (vehIter.hasNext()) {
          val entry = vehIter.next()
          val v = entry.value
          if (entry.key !in activeVehIds) {
            v.targetLeftGain = 0f
            v.targetRightGain = 0f
            if (v.currentLeftGain < 0.002f && v.currentRightGain < 0.002f) {
              vehIter.remove()
              continue
            }
          }
          renderVoice(v, fxLeft, fxRight, gainSmoothAlpha = engineFadeAlpha)
        }
      }

      // 6. Active one-shot voices (gunshots, reload, splashes, rev, horn)
      val oneIter = oneShotVoices.iterator()
      while (oneIter.hasNext()) {
        val v = oneIter.next()
        if (v.finished) {
          if (v === activeReloadVoice) activeReloadVoice = null
          oneIter.remove()
          continue
        }
        if (v.positional) {
          applyPositionalParams(v, frame, cfg.rules.positional)
        }
        renderVoice(v, fxLeft, fxRight, gainSmoothAlpha = 0.25f)
        if (v.finished) {
          if (v === activeReloadVoice) activeReloadVoice = null
          oneIter.remove()
        }
      }
    }

    // Sum effects + ambient buses -> Master Gain -> Soft-Knee DynamicsCompressor -> Int16 stereo PCM
    for (i in 0 until BUFFER_FRAMES) {
      val dryL = fxLeft[i] * fxGain + ambLeft[i] * ambBusGain
      val dryR = fxRight[i] * fxGain + ambRight[i] * ambBusGain
      val peak = max(abs(dryL), abs(dryR))
      val envAlpha = if (peak > compressorEnvelope) compAttackAlpha else compReleaseAlpha
      compressorEnvelope += (peak - compressorEnvelope) * envAlpha
      val compGain = AudioRuleMath.computeCompressorGainLinear(compressorEnvelope, comp)
      val finalGain = compGain * mGain
      val outL = (dryL * finalGain).coerceIn(-0.98f, 0.98f)
      val outR = (dryR * finalGain).coerceIn(-0.98f, 0.98f)
      val idx = i * 2
      outPcm[idx] = (outL * 32767f).toInt().toShort()
      outPcm[idx + 1] = (outR * 32767f).toInt().toShort()
    }
  }

  private fun applyPositionalParams(voice: Voice, frame: AudioFrameState, rules: PositionalRules) {
    val mix =
      AudioRuleMath.computePositionalMix(
        dx = voice.worldX - frame.listenerX,
        dy = voice.worldY - frame.listenerY,
        dz = voice.worldZ - frame.listenerZ,
        rightX = frame.listenerRightX,
        rightZ = frame.listenerRightZ,
        rules = rules,
      )
    voice.targetLeftGain = mix.leftGain * voice.baseGain
    voice.targetRightGain = mix.rightGain * voice.baseGain
    voice.applyLowpass = mix.applyLowpass
    if (mix.applyLowpass) {
      voice.lowpassAlpha = AudioRuleMath.onePoleLowpassAlpha(rules.lowpassHz, SAMPLE_RATE)
    }
  }

  private fun renderVoice(
    voice: Voice,
    outL: FloatArray,
    outR: FloatArray,
    gainSmoothAlpha: Float,
  ) {
    val data = voice.samples
    val len = data.size
    if (len == 0) {
      voice.finished = true
      return
    }
    val stepL = (voice.targetLeftGain - voice.currentLeftGain) * gainSmoothAlpha
    val stepR = (voice.targetRightGain - voice.currentRightGain) * gainSmoothAlpha
    val rate = voice.playbackRate.toDouble().coerceAtLeast(0.1)
    var pos = voice.position
    var gL = voice.currentLeftGain
    var gR = voice.currentRightGain
    var lp = voice.lpState
    val useLp = voice.applyLowpass
    val lpA = voice.lowpassAlpha

    for (i in 0 until BUFFER_FRAMES) {
      if (pos >= len) {
        if (voice.isLoop) {
          pos %= len
        } else {
          voice.finished = true
          break
        }
      }
      val idx = pos.toInt().coerceIn(0, len - 1)
      val nextIdx =
        if (idx + 1 < len) idx + 1
        else if (voice.isLoop) 0
        else idx
      val frac = (pos - idx).toFloat()
      var s = data[idx] + (data[nextIdx] - data[idx]) * frac
      if (useLp) {
        lp += lpA * (s - lp)
        s = lp
      }
      gL += stepL / BUFFER_FRAMES
      gR += stepR / BUFFER_FRAMES
      outL[i] += s * gL
      outR[i] += s * gR
      pos += rate
    }
    voice.position = pos
    voice.currentLeftGain = voice.currentLeftGain + stepL
    voice.currentRightGain = voice.currentRightGain + stepR
    voice.lpState = lp
  }
}

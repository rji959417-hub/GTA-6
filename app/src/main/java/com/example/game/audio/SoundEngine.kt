package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import com.example.game.state.AmbientAudioSnapshot
import com.example.game.state.WeaponType
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

enum class CombatSfxEvent {
  PUNCH,
  KICK,
  GUN_LIGHT,
  GUN_HEAVY,
  HIT,
  HEADSHOT,
  CASH,
  FRIEND,
  CLIMB,
  LAND_ROLL,
  LAND_HEAVY,
  ELIMINATION_STREAK,
  CHARACTER_VOICE,
  EMOTE_LOCAL,
  EMOTE_OTHER,
  HORN,
}

/**
 * Lightweight procedural synthesizer for vehicle engine hum, coastal breeze ambience,
 * and low-latency combat / gun / cash / companion SFX bursts with zero external audio assets.
 */
class SoundEngine(
  appContext: Context? = null,
) {
  val sampleAudio: SampleAudioEngine = SampleAudioEngine(appContext)

  @Volatile var isMuted: Boolean = false
    set(value) {
      field = value
      sampleAudio.isMuted = value
      refreshBgmPlayback()
    }

  @Volatile private var running: Boolean = false
  @Volatile private var isDriving: Boolean = false
  @Volatile private var speedRatio: Float = 0f
  @Volatile private var isDrifting: Boolean = false
  @Volatile private var isPlaying: Boolean = false
  @Volatile private var inMatch: Boolean = false
  @Volatile private var ambientSnapshot: AmbientAudioSnapshot = AmbientAudioSnapshot()

  @Volatile var masterVolume: Int = 100
    set(value) {
      field = value.coerceIn(0, 100)
      sampleAudio.setBusVolumes(field, effectsVolume, ambientVolume)
      refreshBgmPlayback()
    }

  @Volatile var effectsVolume: Int = 100
    set(value) {
      field = value.coerceIn(0, 100)
      sampleAudio.setBusVolumes(masterVolume, field, ambientVolume)
    }

  @Volatile var ambientVolume: Int = 100
    set(value) {
      field = value.coerceIn(0, 100)
      sampleAudio.setBusVolumes(masterVolume, effectsVolume, field)
    }

  @Volatile var musicVolume: Int = 25
    set(value) {
      field = value.coerceIn(0, 100)
      refreshBgmPlayback()
    }

  @Volatile var sfxVolume: Int = 22
  @Volatile var eliminationStreakVolume: Int = 24
  @Volatile var characterVoicesEnabled: Boolean = true
  @Volatile var playMyEmoteSoundsOnly: Boolean = false
  @Volatile var activeInDeviceBackground: Boolean = false
    set(value) {
      field = value
      sampleAudio.activeInDeviceBackground = value
    }
  @Volatile var appInBackground: Boolean = false
    set(value) {
      field = value
      sampleAudio.appInBackground = value
      refreshBgmPlayback()
    }

  val audioLoadProgress: Float get() = sampleAudio.loadProgress
  val audioReady: Boolean get() = sampleAudio.isLoaded

  private val bgmLock = Any()
  @Volatile private var hostContext: Context? = appContext?.applicationContext
  @Volatile private var hasExternalBgmTrack: Boolean = false
  private var bgmPlayer: MediaPlayer? = null
  private var loadedBgmKey: String? = null

  private val sfxLock = Any()
  private var punchTime = -1.0
  private var kickTime = -1.0
  private var gunTime = -1.0
  private var gunHeavy = false
  private var hitTime = -1.0
  private var cashTime = -1.0
  private var climbTime = -1.0
  private var landTime = -1.0
  private var landHeavy = false
  private var streakTime = -1.0
  private var voiceTime = -1.0
  private var emoteTime = -1.0
  private var hornTime = -1.0
  private var punchPhase = 0.0
  private var cashPhase = 0.0
  private var streakPhase = 0.0
  private var voicePhase = 0.0
  private var emotePhase = 0.0
  private var hornPhase = 0.0

  private var audioThread: Thread? = null

  fun setAppContext(context: Context?) {
    hostContext = context?.applicationContext
    sampleAudio.setAppContext(context)
    if (running) {
      ensureExternalBgmPrepared()
      refreshBgmPlayback()
    }
  }

  fun onUserTouch() {
    sampleAudio.unlockFromUserTouch()
  }

  fun setBusVolumes(masterVol: Int, effectsVol: Int, ambientVol: Int) {
    masterVolume = masterVol.coerceIn(0, 100)
    effectsVolume = effectsVol.coerceIn(0, 100)
    ambientVolume = ambientVol.coerceIn(0, 100)
    sampleAudio.setBusVolumes(masterVolume, effectsVolume, ambientVolume)
    refreshBgmPlayback()
  }

  fun updateMixSettings(
    musicVol: Int,
    sfxVol: Int,
    streakVol: Int,
    voicesEnabled: Boolean,
    myEmoteSoundsOnly: Boolean,
    activeInBackground: Boolean = activeInDeviceBackground,
    masterVol: Int = masterVolume,
    effectsVol: Int = effectsVolume,
    ambientVol: Int = ambientVolume,
  ) {
    masterVolume = masterVol.coerceIn(0, 100)
    effectsVolume = effectsVol.coerceIn(0, 100)
    ambientVolume = ambientVol.coerceIn(0, 100)
    musicVolume = musicVol.coerceIn(0, 100)
    sfxVolume = sfxVol.coerceIn(0, 100)
    eliminationStreakVolume = streakVol.coerceIn(0, 100)
    characterVoicesEnabled = voicesEnabled
    playMyEmoteSoundsOnly = myEmoteSoundsOnly
    activeInDeviceBackground = activeInBackground
    sampleAudio.setBusVolumes(masterVolume, effectsVolume, ambientVolume)
    refreshBgmPlayback()
  }

  fun playGunshot(weapon: WeaponType, isPlayer: Boolean, x: Float, y: Float, z: Float) {
    sampleAudio.playGunshot(weapon, isPlayer, x, y, z)
  }

  fun startReload(weapon: WeaponType, reloadDurationSec: Float) {
    sampleAudio.startReload(weapon, reloadDurationSec)
  }

  fun stopReload() {
    sampleAudio.stopReload()
  }

  fun playWaterSplash(fallSpeed: Float, isPlayer: Boolean, x: Float, y: Float, z: Float) {
    sampleAudio.playWaterSplash(fallSpeed, isPlayer, x, y, z)
  }

  fun playEngineRev(isPlayer: Boolean, x: Float, y: Float, z: Float, bypassCooldown: Boolean = false) {
    sampleAudio.playEngineRev(isPlayer, x, y, z, bypassCooldown)
  }

  fun playCarHorn(isPlayer: Boolean, x: Float, y: Float, z: Float) {
    sampleAudio.playCarHorn(isPlayer, x, y, z)
  }

  fun playPlayerFootstep(
    isLeftFoot: Boolean,
    speedNorm: Float,
    isSprinting: Boolean,
    isCrouching: Boolean,
    isProne: Boolean,
  ) {
    sampleAudio.playPlayerFootstep(isLeftFoot, speedNorm, isSprinting, isCrouching, isProne)
  }

  fun updateFrame(frame: AudioFrameState) {
    sampleAudio.updateFrame(frame)
  }

  fun playCombatSfx(event: CombatSfxEvent) {
    if (isMuted) return
    if (event == CombatSfxEvent.CHARACTER_VOICE && !characterVoicesEnabled) return
    if (event == CombatSfxEvent.EMOTE_OTHER && playMyEmoteSoundsOnly) return
    synchronized(sfxLock) {
      when (event) {
        CombatSfxEvent.PUNCH -> {
          punchTime = 0.0
          punchPhase = 0.0
        }
        CombatSfxEvent.KICK -> {
          kickTime = 0.0
          punchPhase = 0.0
        }
        CombatSfxEvent.GUN_LIGHT -> {
          if (!sampleAudio.hasSample("gunshot_auto")) {
            gunTime = 0.0
            gunHeavy = false
          }
        }
        CombatSfxEvent.GUN_HEAVY -> {
          if (!sampleAudio.hasSample("gunshot_auto") && !sampleAudio.hasSample("gunshot_single")) {
            gunTime = 0.0
            gunHeavy = true
          }
        }
        CombatSfxEvent.HIT -> hitTime = 0.0
        CombatSfxEvent.HEADSHOT -> {
          hitTime = 0.0
          punchTime = 0.0
        }
        CombatSfxEvent.CASH, CombatSfxEvent.FRIEND -> {
          cashTime = 0.0
          cashPhase = 0.0
        }
        CombatSfxEvent.CLIMB -> {
          climbTime = 0.0
        }
        CombatSfxEvent.LAND_ROLL -> {
          landTime = 0.0
          landHeavy = false
        }
        CombatSfxEvent.LAND_HEAVY -> {
          landTime = 0.0
          landHeavy = true
        }
        CombatSfxEvent.ELIMINATION_STREAK -> {
          streakTime = 0.0
          streakPhase = 0.0
        }
        CombatSfxEvent.CHARACTER_VOICE -> {
          voiceTime = 0.0
          voicePhase = 0.0
        }
        CombatSfxEvent.EMOTE_LOCAL, CombatSfxEvent.EMOTE_OTHER -> {
          emoteTime = 0.0
          emotePhase = 0.0
        }
        CombatSfxEvent.HORN -> {
          if (!sampleAudio.hasSample("car_horn")) {
            hornTime = 0.0
            hornPhase = 0.0
          }
        }
      }
    }
  }

  fun start() {
    if (running) return
    running = true
    sampleAudio.setBusVolumes(masterVolume, effectsVolume, ambientVolume)
    sampleAudio.isMuted = isMuted
    sampleAudio.appInBackground = appInBackground
    sampleAudio.activeInDeviceBackground = activeInDeviceBackground
    sampleAudio.start()
    audioThread =
      thread(start = true, isDaemon = true, name = "ViceAudioSynth") {
        // Let Activity startup and initial GL surface sync commit before probing MediaPlayer/AudioTrack
        try {
          Thread.sleep(350)
        } catch (_: InterruptedException) {
          return@thread
        }
        if (!running) return@thread
        // Wait for one-time sample decode session to release its MediaCodec before preparing MediaPlayer BGM
        var waitedMs = 0
        while (running && !sampleAudio.isLoaded && waitedMs < 6000) {
          try {
            Thread.sleep(80)
          } catch (_: InterruptedException) {
            return@thread
          }
          waitedMs += 80
        }
        if (!running) return@thread
        ensureExternalBgmPrepared()
        refreshBgmPlayback()
        val sampleRate = 22050
        val dt = 1.0 / sampleRate
        val bufferSamples = 512
        var track: AudioTrack? = null
        try {
          val minBuf =
            AudioTrack.getMinBufferSize(
              sampleRate,
              AudioFormat.CHANNEL_OUT_MONO,
              AudioFormat.ENCODING_PCM_16BIT,
            )
          track =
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
                  .setSampleRate(sampleRate)
                  .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                  .build()
              )
              .setBufferSizeInBytes(maxOf(minBuf, bufferSamples * 2))
              .setTransferMode(AudioTrack.MODE_STREAM)
              .build()
          track.play()

          val pcm = ShortArray(bufferSamples)
          var phase1 = 0.0
          var phase2 = 0.0
          var phaseTraffic = 0.0
          var phaseTrain = 0.0
          var phaseChopper = 0.0
          var phaseBird = 0.0
          var phaseMarket = 0.0
          var musicClock = 0.0
          var ambientClock = 0.0
          var surfFilter = 0.0
          var murmurFilter = 0.0
          var noiseSeed = 1234567
          val twoPi = 2.0 * PI

          while (running) {
            val pausedInBg = appInBackground && !activeInDeviceBackground
            val masterMult = masterVolume.coerceIn(0, 100) / 100.0
            val effectsMult = effectsVolume.coerceIn(0, 100) / 100.0
            val musicGain = if (isMuted || pausedInBg || inMatch) 0.0 else (musicVolume.coerceIn(0, 100) / 100.0) * masterMult
            val sfxGain = if (isMuted || pausedInBg) 0.0 else (sfxVolume.coerceIn(0, 100) / 100.0) * effectsMult * masterMult
            val streakGain =
              if (isMuted || pausedInBg) 0.0 else (eliminationStreakVolume.coerceIn(0, 100) / 100.0) * masterMult

            var localPunchT: Double
            var localKickT: Double
            var localGunT: Double
            var localGunHeavy: Boolean
            var localHitT: Double
            var localCashT: Double
            var localClimbT: Double
            var localLandT: Double
            var localLandHeavy: Boolean
            var localStreakT: Double
            var localVoiceT: Double
            var localEmoteT: Double
            var localHornT: Double
            synchronized(sfxLock) {
              localPunchT = punchTime
              localKickT = kickTime
              localGunT = gunTime
              localGunHeavy = gunHeavy
              localHitT = hitTime
              localCashT = cashTime
              localClimbT = climbTime
              localLandT = landTime
              localLandHeavy = landHeavy
              localStreakT = streakTime
              localVoiceT = voiceTime
              localEmoteT = emoteTime
              localHornT = hornTime
            }

            val hasActiveBurst =
              localPunchT >= 0.0 ||
                localKickT >= 0.0 ||
                localGunT >= 0.0 ||
                localHitT >= 0.0 ||
                localCashT >= 0.0 ||
                localClimbT >= 0.0 ||
                localLandT >= 0.0 ||
                localStreakT >= 0.0 ||
                localVoiceT >= 0.0 ||
                localEmoteT >= 0.0 ||
                localHornT >= 0.0

            if (isMuted || pausedInBg || (!isPlaying && musicGain <= 0.0 && !hasActiveBurst)) {
              pcm.fill(0)
              track.write(pcm, 0, pcm.size)
              Thread.sleep(20)
              continue
            }

            val spd = speedRatio.coerceIn(0f, 1f)
            val driving = isDriving && isPlaying
            val drifting = isDrifting && isPlaying
            val baseFreq = if (driving) 48.0 + spd * 115.0 else 0.0
            val playing = isPlaying

            val amb = ambientSnapshot
            for (i in 0 until bufferSamples) {
              noiseSeed = noiseSeed * 1664525 + 1013904223
              val white = ((noiseSeed ushr 16) and 0xFFFF) / 32768.0 - 1.0
              ambientClock += dt
              musicClock += dt

              var sfxSample = 0.0
              var musicSample = 0.0
              var streakSample = 0.0

              if (musicGain > 0.0 && !hasExternalBgmTrack) {
                val barBeat = musicClock % 4.0
                val rootFreq =
                  when {
                    barBeat < 1.0 -> 110.0 // A2
                    barBeat < 2.0 -> 130.81 // C3
                    barBeat < 3.0 -> 146.83 // D3
                    else -> 123.47 // B2
                  }
                val arpStep = ((musicClock * 4.0).toInt() % 4)
                val arpFreq =
                  when (arpStep) {
                    0 -> rootFreq * 2.0
                    1 -> rootFreq * 2.5
                    2 -> rootFreq * 3.0
                    else -> rootFreq * 4.0
                  }
                val pad = sin(twoPi * rootFreq * musicClock) * 0.48 + sin(twoPi * (rootFreq * 1.5) * musicClock) * 0.25
                val subPulse = exp(-(musicClock % 0.5) * 6.5) * sin(twoPi * (rootFreq * 0.5) * musicClock) * 0.35
                val arpEnv = exp(-(musicClock % 0.25) * 9.0) * sin(twoPi * arpFreq * musicClock) * 0.22
                musicSample = (pad + subPulse + arpEnv) * 0.24 * musicGain
              }

              if (playing) {
                if (driving && !sampleAudio.hasSample("engine_loop")) {
                  phase1 += twoPi * baseFreq * dt
                  phase2 += twoPi * (baseFreq * 1.98) * dt
                  if (phase1 > twoPi) phase1 -= twoPi
                  if (phase2 > twoPi) phase2 -= twoPi
                  val engine = sin(phase1) * 0.65 + sin(phase2) * 0.35
                  val rumble = engine * (0.14 + spd * 0.16)
                  val tireScreech = if (drifting) white * 0.12 else 0.0
                  sfxSample = rumble + tireScreech
                } else if (driving && drifting) {
                  sfxSample = white * 0.08
                }
              }

              val sampleOffsetBeforeAmb = sfxSample
              var sample = 0.0

              // Procedural Ambient Soundscape (traffic, train, helicopter, birds, market people, surf/waterfall, rain/thunder)
              surfFilter = surfFilter * 0.92 + white * 0.08
              murmurFilter = murmurFilter * 0.88 + white * 0.12
              if (playing) {
                sample = sampleOffsetBeforeAmb

              if (amb.waterSurfLevel > 0.02f) {
                val swell = 0.65 + 0.35 * sin(ambientClock * 1.45)
                sample += surfFilter * 0.16 * amb.waterSurfLevel * swell
              }
              if (amb.rainLevel > 0.02f) {
                sample += white * 0.095 * amb.rainLevel
              }
              if (amb.thunderPulse > 0.02f) {
                val thunderTone = sin(ambientClock * twoPi * 44.0) * 0.45 + surfFilter * 0.85
                sample += thunderTone * 0.24 * amb.thunderPulse
              }
              if (amb.trafficLevel > 0.02f) {
                phaseTraffic += twoPi * 68.0 * dt
                if (phaseTraffic > twoPi) phaseTraffic -= twoPi
                val trafficPurr = sin(phaseTraffic) * 0.55 + sin(phaseTraffic * 2.02) * 0.25
                sample += trafficPurr * 0.075 * amb.trafficLevel
              }
              if (amb.trainLevel > 0.02f) {
                phaseTrain += twoPi * 54.0 * dt
                if (phaseTrain > twoPi) phaseTrain -= twoPi
                val chug = 0.45 + 0.55 * sin(ambientClock * twoPi * 3.6)
                sample += (sin(phaseTrain) * 0.5 + surfFilter * 0.5) * 0.11 * amb.trainLevel * chug
              }
              if (amb.helicopterLevel > 0.02f) {
                phaseChopper += twoPi * 14.5 * dt
                if (phaseChopper > twoPi) phaseChopper -= twoPi
                val bladeThump = maxOf(0.0, sin(phaseChopper))
                sample += (bladeThump * 0.65 + surfFilter * 0.45) * 0.12 * amb.helicopterLevel
              }
              if (amb.birdLevel > 0.02f && !sampleAudio.hasSample("ambient_birds_loop")) {
                val chirpCycle = ambientClock % 2.4
                if (chirpCycle < 0.24) {
                  val f = 1550.0 + sin(chirpCycle * 46.0) * 480.0
                  phaseBird += twoPi * f * dt
                  if (phaseBird > twoPi) phaseBird -= twoPi
                  val env = sin((chirpCycle / 0.24) * PI)
                  sample += sin(phaseBird) * 0.055 * amb.birdLevel * env
                }
              }
              if (amb.marketPeopleLevel > 0.02f) {
                phaseMarket += twoPi * 210.0 * dt
                if (phaseMarket > twoPi) phaseMarket -= twoPi
                val chatterMod = 0.5 + 0.5 * sin(ambientClock * 5.3) * sin(ambientClock * 2.1)
                val crowdMurmur = murmurFilter * 0.8 + sin(phaseMarket) * 0.12 * chatterMod
                sample += crowdMurmur * 0.12 * amb.marketPeopleLevel
                val bellCycle = ambientClock % 4.6
                if (bellCycle < 0.18) {
                  val bellEnv = exp(-bellCycle * 18.0)
                  sample += sin(ambientClock * twoPi * 1046.0) * 0.04 * amb.marketPeopleLevel * bellEnv
                }
              }
              }

              // Procedural combat & gun bursts
              if (localPunchT in 0.0..0.14) {
                val env = exp(-localPunchT * 26.0)
                val freq = 175.0 * (1.0 - localPunchT * 3.8).coerceAtLeast(0.35)
                punchPhase += twoPi * freq * dt
                sample += (sin(punchPhase) * 0.45 + white * 0.22) * env
                localPunchT += dt
              }
              if (localKickT in 0.0..0.18) {
                val env = exp(-localKickT * 20.0)
                val freq = 130.0 * (1.0 - localKickT * 3.2).coerceAtLeast(0.32)
                punchPhase += twoPi * freq * dt
                sample += (sin(punchPhase) * 0.55 + white * 0.28) * env
                localKickT += dt
              }
              if (localGunT in 0.0..(if (localGunHeavy) 0.24 else 0.15)) {
                val decay = if (localGunHeavy) 16.0 else 28.0
                val env = exp(-localGunT * decay)
                val boom = sin(twoPi * (if (localGunHeavy) 78.0 else 115.0) * localGunT) * 0.42
                sample += (white * (if (localGunHeavy) 0.85 else 0.68) + boom) * env
                localGunT += dt
              }
              if (localHitT in 0.0..0.11) {
                val env = exp(-localHitT * 32.0)
                sample += (sin(twoPi * 105.0 * localHitT) * 0.48 + white * 0.30) * env
                localHitT += dt
              }
              if (localCashT in 0.0..0.24) {
                val tone = if (localCashT < 0.09) 880.0 else 1318.5
                cashPhase += twoPi * tone * dt
                val env = exp(-localCashT * 12.0) * 0.26
                sample += sin(cashPhase) * env
                localCashT += dt
              }
              if (localClimbT in 0.0..0.20) {
                val env = exp(-localClimbT * 16.0)
                val pullTone = sin(twoPi * (140.0 + localClimbT * 320.0) * localClimbT) * 0.24
                sample += (white * 0.28 + pullTone) * env
                localClimbT += dt
              }
              if (localLandT in 0.0..(if (localLandHeavy) 0.30 else 0.22)) {
                val decay = if (localLandHeavy) 11.0 else 16.0
                val thudFreq = if (localLandHeavy) 58.0 else 86.0
                val env = exp(-localLandT * decay)
                val bodyThud = sin(twoPi * thudFreq * localLandT) * (if (localLandHeavy) 0.72 else 0.48)
                sample += (bodyThud + white * (if (localLandHeavy) 0.45 else 0.26)) * env
                localLandT += dt
              }
              if (localVoiceT in 0.0..0.28 && characterVoicesEnabled) {
                val formant = if (localVoiceT < 0.11) 460.0 else if (localVoiceT < 0.19) 620.0 else 530.0
                voicePhase += twoPi * formant * dt
                val env = exp(-localVoiceT * 10.0) * 0.32
                sample += (sin(voicePhase) * 0.75 + sin(voicePhase * 2.0) * 0.25) * env
                localVoiceT += dt
              } else if (localVoiceT >= 0.0) {
                localVoiceT = -1.0
              }
              if (localEmoteT in 0.0..0.42) {
                val note =
                  when {
                    localEmoteT < 0.10 -> 587.33
                    localEmoteT < 0.20 -> 783.99
                    localEmoteT < 0.30 -> 880.0
                    else -> 1174.66
                  }
                emotePhase += twoPi * note * dt
                val env = exp(-localEmoteT * 6.5) * 0.28
                sample += sin(emotePhase) * env
                localEmoteT += dt
              }
              if (localStreakT in 0.0..0.55) {
                val freq =
                  when {
                    localStreakT < 0.12 -> 523.25
                    localStreakT < 0.24 -> 659.25
                    localStreakT < 0.36 -> 783.99
                    else -> 1046.50
                  }
                streakPhase += twoPi * freq * dt
                val env = exp(-localStreakT * 4.2) * 0.42
                streakSample = (sin(streakPhase) * 0.7 + sin(streakPhase * 1.5) * 0.3) * env * streakGain
                localStreakT += dt
              }
              if (localHornT in 0.0..0.30) {
                hornPhase += twoPi * 440.0 * dt
                val secondTone = sin(hornPhase * 1.2599) // Major third F#4/A4 dual car horn
                val attack = (localHornT / 0.02).coerceIn(0.0, 1.0)
                val decay = ((0.30 - localHornT) / 0.08).coerceIn(0.0, 1.0)
                val hornWave = (sin(hornPhase) * 0.55 + secondTone * 0.45)
                sample += hornWave * 0.34 * attack * decay
                localHornT += dt
              }

              val scaledSfx = sample * (sfxGain * 1.55).coerceIn(0.0, 1.55)
              val mixed = musicSample + scaledSfx + streakSample
              val clamped = (mixed.coerceIn(-0.95, 0.95) * 15500.0).toInt().toShort()
              pcm[i] = clamped
            }

            synchronized(sfxLock) {
              punchTime = if (localPunchT in 0.0..0.14) localPunchT else -1.0
              kickTime = if (localKickT in 0.0..0.18) localKickT else -1.0
              val maxGun = if (localGunHeavy) 0.24 else 0.15
              gunTime = if (localGunT in 0.0..maxGun) localGunT else -1.0
              hitTime = if (localHitT in 0.0..0.11) localHitT else -1.0
              cashTime = if (localCashT in 0.0..0.24) localCashT else -1.0
              climbTime = if (localClimbT in 0.0..0.20) localClimbT else -1.0
              val maxLand = if (localLandHeavy) 0.30 else 0.22
              landTime = if (localLandT in 0.0..maxLand) localLandT else -1.0
              streakTime = if (localStreakT in 0.0..0.55) localStreakT else -1.0
              voiceTime = if (localVoiceT in 0.0..0.28) localVoiceT else -1.0
              emoteTime = if (localEmoteT in 0.0..0.42) localEmoteT else -1.0
              hornTime = if (localHornT in 0.0..0.30) localHornT else -1.0
            }

            track.write(pcm, 0, pcm.size)
          }
        } catch (_: Throwable) {
          // Gracefully silent if device/emulator audio sink is unavailable
        } finally {
          try {
            track?.stop()
            track?.release()
          } catch (_: Throwable) {}
        }
      }
  }

  fun update(
    playing: Boolean,
    driving: Boolean,
    speedKmh: Int,
    drifting: Boolean,
    inMatch: Boolean = playing,
  ) {
    val matchStateChanged = this.inMatch != inMatch
    this.inMatch = inMatch
    isPlaying = playing
    isDriving = driving
    speedRatio = (speedKmh / 120f).coerceIn(0f, 1f)
    isDrifting = drifting
    if (matchStateChanged) {
      refreshBgmPlayback()
    }
  }

  fun updateAmbient(snapshot: AmbientAudioSnapshot) {
    ambientSnapshot = snapshot
  }

  fun stop() {
    running = false
    audioThread = null
    sampleAudio.stop()
    releaseExternalBgm()
  }

  private fun ensureExternalBgmPrepared() {
    val ctx = hostContext ?: return
    synchronized(bgmLock) {
      if (!running || bgmPlayer != null) return
      val assets = ctx.assets
      val candidateDirs = listOf("", "aistudio", "music", "audio")
      var assetMatch: String? = null
      for (dir in candidateDirs) {
        val entries = runCatching { assets.list(dir) ?: emptyArray() }.getOrDefault(emptyArray())
        val resolved = resolveBackgroundMusicAssetName(entries)
        if (resolved != null) {
          assetMatch = if (dir.isEmpty()) resolved else "$dir/$resolved"
          break
        }
      }
      if (assetMatch != null) {
        val created =
          runCatching {
            assets.openFd(assetMatch).use { afd ->
              MediaPlayer().apply {
                setAudioAttributes(
                  AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                )
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                isLooping = true
                prepare()
              }
            }
          }.getOrNull()
        if (created != null) {
          bgmPlayer = created
          loadedBgmKey = assetMatch
          hasExternalBgmTrack = true
          return
        }
      }

      // Secondary fallback: check res/raw/ for bundled music resource
      val rawCandidates = listOf("bagraund_music", "background_music", "bagraundmusic", "bgm")
      for (resName in rawCandidates) {
        val resId = ctx.resources.getIdentifier(resName, "raw", ctx.packageName)
        if (resId != 0) {
          val created =
            runCatching {
              MediaPlayer.create(ctx, resId)?.apply {
                isLooping = true
              }
            }.getOrNull()
          if (created != null) {
            bgmPlayer = created
            loadedBgmKey = "raw:$resName"
            hasExternalBgmTrack = true
            return
          }
        }
      }
      hasExternalBgmTrack = false
    }
  }

  private fun refreshBgmPlayback() {
    synchronized(bgmLock) {
      val player = bgmPlayer ?: return
      val gain =
        computeEffectiveBgmVolume(
          musicVolume = musicVolume,
          isMuted = isMuted,
          appInBackground = appInBackground,
          activeInDeviceBackground = activeInDeviceBackground,
          inMatch = inMatch,
        ) * (masterVolume.coerceIn(0, 100) / 100f)
      runCatching {
        if (!running || gain <= 0f) {
          player.setVolume(0f, 0f)
          if (player.isPlaying) {
            player.pause()
          }
        } else {
          player.setVolume(gain, gain)
          if (!player.isPlaying) {
            player.start()
          }
        }
      }
    }
  }

  private fun releaseExternalBgm() {
    synchronized(bgmLock) {
      val player = bgmPlayer
      bgmPlayer = null
      loadedBgmKey = null
      hasExternalBgmTrack = false
      if (player != null) {
        runCatching {
          if (player.isPlaying) player.stop()
        }
        runCatching {
          player.release()
        }
      }
    }
  }

  companion object {
    private val AUDIO_EXTENSIONS = setOf("mp3", "mpeg", "ogg", "m4a", "wav", "aac")
    private val NON_BGM_SAMPLE_KEYS = AudioConfig.ALL_SOUND_IDS.toSet()

    fun resolveBackgroundMusicAssetName(assetNames: Array<String>): String? {
      val audioFiles =
        assetNames.filter { name ->
          val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
          ext in AUDIO_EXTENSIONS && AudioRuleMath.normalizeAudioKey(name) !in NON_BGM_SAMPLE_KEYS
        }
      if (audioFiles.isEmpty()) return null

      // Priority 1: exact / fuzzy match for user's "bagraund music.mp3"
      audioFiles.firstOrNull { name ->
        val norm = name.lowercase(Locale.ROOT).replace("_", " ").replace("-", " ")
        norm.contains("bagraund") && norm.contains("music")
      }?.let { return it }

      // Priority 2: standard background / bgm / lobby music naming
      audioFiles.firstOrNull { name ->
        val norm = name.lowercase(Locale.ROOT).replace("_", " ").replace("-", " ")
        (norm.contains("background") && norm.contains("music")) ||
          norm.contains("bagraund") ||
          norm.startsWith("bgm") ||
          norm.contains("lobby")
      }?.let { return it }

      // Priority 3: any music mp3/audio bundled in assets
      return audioFiles.firstOrNull { it.lowercase(Locale.ROOT).contains("music") } ?: audioFiles.firstOrNull()
    }

    fun computeEffectiveBgmVolume(
      musicVolume: Int,
      isMuted: Boolean,
      appInBackground: Boolean,
      activeInDeviceBackground: Boolean,
      inMatch: Boolean = false,
    ): Float {
      val pausedInBg = appInBackground && !activeInDeviceBackground
      if (isMuted || pausedInBg || inMatch) return 0f
      val norm = (musicVolume.coerceIn(0, 100) / 100f)
      if (norm <= 0f) return 0f
      return norm.toDouble().pow(1.1).toFloat().coerceIn(0f, 1f)
    }
  }
}

package com.example.game.audio

import com.example.game.state.WeaponType
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import org.json.JSONObject

data class SoundEntry(
  val id: String,
  val file: String,
  val isLoop: Boolean,
  val bus: String,
  val gain: Float,
)

data class WeaponAudioEntry(
  val weaponKey: String,
  val sampleId: String,
  val pitch: Float,
  val gain: Float,
)

data class ReloadRules(
  val smgSample: String = "reload_smg",
  val rifleSample: String = "reload_rifle",
  val machinegunSample: String = "reload_rifle",
  val sniperSample: String = "reload_rifle",
  val shotgunSample: String = "reload_rifle",
  val minRate: Float = 0.8f,
  val maxRate: Float = 1.3f,
)

data class FootstepRules(
  val minRate: Float = 0.6f,
  val maxRate: Float = 1.2f,
  val crouchGainMult: Float = 0.4f,
  val crouchRateMult: Float = 0.75f,
  val fadeOutMs: Float = 80f,
)

data class VehicleRules(
  val revCooldownSec: Float = 6f,
)

data class AmbientDuckRule(
  val gainMult: Float = 0.5f,
  val seconds: Float = 1.5f,
)

data class AmbientRules(
  val insideHouseGainMult: Float = 0.4f,
  val insideHouseLowpassHz: Float = 600f,
  val duckAfterNearbyGunfire: AmbientDuckRule = AmbientDuckRule(),
  val fadeSeconds: Float = 1.0f,
)

data class PositionalRules(
  val refDistance: Float = 5f,
  val maxDistance: Float = 150f,
  val rolloff: Float = 1.2f,
  val lowpassBeyondMeters: Float = 60f,
  val lowpassHz: Float = 2500f,
)

data class CompressorConfig(
  val thresholdDb: Float = -12f,
  val kneeDb: Float = 24f,
  val ratio: Float = 6f,
  val attackSec: Float = 0.003f,
  val releaseSec: Float = 0.15f,
)

data class MixRules(
  val maxGunshotVoices: Int = 10,
  val compressor: CompressorConfig = CompressorConfig(),
)

data class AudioRules(
  val reload: ReloadRules = ReloadRules(),
  val footsteps: FootstepRules = FootstepRules(),
  val vehicle: VehicleRules = VehicleRules(),
  val ambient: AmbientRules = AmbientRules(),
  val positional: PositionalRules = PositionalRules(),
  val mix: MixRules = MixRules(),
)

data class AudioConfig(
  val sounds: Map<String, SoundEntry>,
  val weaponAudio: Map<String, WeaponAudioEntry>,
  val rules: AudioRules,
) {
  companion object {
    val ALL_SOUND_IDS =
      listOf(
        "footsteps_run_loop",
        "engine_loop",
        "engine_rev",
        "car_horn",
        "reload_rifle",
        "reload_smg",
        "gunshot_auto",
        "gunshot_single",
        "water_splash_a",
        "water_splash_b",
        "ambient_nature_loop",
        "ambient_birds_loop",
      )

    fun defaultConfig(): AudioConfig =
      AudioConfig(
        sounds =
          mapOf(
            "footsteps_run_loop" to SoundEntry("footsteps_run_loop", "footsteps_run_loop.mp3", true, "effects", 0.7f),
            "engine_loop" to SoundEntry("engine_loop", "engine_loop.mp3", true, "effects", 0.3f),
            "engine_rev" to SoundEntry("engine_rev", "engine_rev.mp3", false, "effects", 0.65f),
            "car_horn" to SoundEntry("car_horn", "car_horn.mp3", false, "effects", 0.75f),
            "reload_rifle" to SoundEntry("reload_rifle", "reload_rifle.mp3", false, "effects", 0.65f),
            "reload_smg" to SoundEntry("reload_smg", "reload_smg.mp3", false, "effects", 1.35f),
            "gunshot_auto" to SoundEntry("gunshot_auto", "gunshot_auto.mp3", false, "effects", 0.7f),
            "gunshot_single" to SoundEntry("gunshot_single", "gunshot_single.mp3", false, "effects", 1.45f),
            "water_splash_a" to SoundEntry("water_splash_a", "water_splash_a.mp3", false, "effects", 1.45f),
            "water_splash_b" to SoundEntry("water_splash_b", "water_splash_b.mp3", false, "effects", 1.45f),
            "ambient_nature_loop" to SoundEntry("ambient_nature_loop", "ambient_nature_loop.mp3", true, "ambient", 1.2f),
            "ambient_birds_loop" to SoundEntry("ambient_birds_loop", "ambient_birds_loop.mp3", true, "ambient", 1.1f),
          ),
        weaponAudio =
          mapOf(
            "AK47" to WeaponAudioEntry("AK47", "gunshot_auto", 1.0f, 1.0f),
            "HK_G3" to WeaponAudioEntry("HK_G3", "gunshot_auto", 0.88f, 1.05f),
            "M60" to WeaponAudioEntry("M60", "gunshot_auto", 0.78f, 1.15f),
            "RPK16" to WeaponAudioEntry("RPK16", "gunshot_auto", 0.92f, 1.0f),
            "GUN" to WeaponAudioEntry("GUN", "gunshot_auto", 1.05f, 0.9f),
            "TOMMY_GUN" to WeaponAudioEntry("TOMMY_GUN", "gunshot_auto", 0.95f, 0.95f),
            "MP5" to WeaponAudioEntry("MP5", "gunshot_auto", 1.2f, 0.8f),
            "MP40" to WeaponAudioEntry("MP40", "gunshot_auto", 1.12f, 0.85f),
            "BIZON" to WeaponAudioEntry("BIZON", "gunshot_auto", 1.15f, 0.8f),
            "TACTICAL_TOMMY" to WeaponAudioEntry("TACTICAL_TOMMY", "gunshot_auto", 1.18f, 0.8f),
            "SUBMACHINE_GUN" to WeaponAudioEntry("SUBMACHINE_GUN", "gunshot_auto", 1.3f, 0.75f),
            "AWM" to WeaponAudioEntry("AWM", "gunshot_single", 0.7f, 1.3f),
            "M1887" to WeaponAudioEntry("M1887", "gunshot_single", 0.75f, 1.3f),
          ),
        rules = AudioRules(),
      )

    fun parse(jsonText: String?): AudioConfig {
      if (jsonText.isNullOrBlank()) return defaultConfig()
      return runCatching {
        val root = JSONObject(jsonText)
        val defaults = defaultConfig()

        val soundsObj = root.optJSONObject("sounds")
        val sounds = LinkedHashMap<String, SoundEntry>(defaults.sounds)
        if (soundsObj != null) {
          val keys = soundsObj.keys()
          while (keys.hasNext()) {
            val id = keys.next()
            val obj = soundsObj.optJSONObject(id) ?: continue
            val def = defaults.sounds[id]
            sounds[id] =
              SoundEntry(
                id = id,
                file = obj.optString("file", def?.file ?: "$id.mp3"),
                isLoop = obj.optString("kind", if (def?.isLoop == true) "loop" else "oneshot") == "loop",
                bus = obj.optString("bus", def?.bus ?: "effects").lowercase(Locale.ROOT),
                gain = obj.optDouble("gain", (def?.gain ?: 1.0f).toDouble()).toFloat().coerceAtLeast(0f),
              )
          }
        }

        val weaponObj = root.optJSONObject("weaponAudio")
        val weapons = LinkedHashMap<String, WeaponAudioEntry>(defaults.weaponAudio)
        if (weaponObj != null) {
          val keys = weaponObj.keys()
          while (keys.hasNext()) {
            val key = keys.next()
            val obj = weaponObj.optJSONObject(key) ?: continue
            val def = defaults.weaponAudio[key]
            weapons[key] =
              WeaponAudioEntry(
                weaponKey = key,
                sampleId = obj.optString("sample", def?.sampleId ?: "gunshot_auto"),
                pitch = obj.optDouble("pitch", (def?.pitch ?: 1.0f).toDouble()).toFloat().coerceIn(0.25f, 4f),
                gain = obj.optDouble("gain", (def?.gain ?: 1.0f).toDouble()).toFloat().coerceAtLeast(0f),
              )
          }
        }

        val rulesObj = root.optJSONObject("rules")
        val reloadObj = rulesObj?.optJSONObject("reload")
        val footObj = rulesObj?.optJSONObject("footsteps")
        val vehObj = rulesObj?.optJSONObject("vehicle")
        val ambObj = rulesObj?.optJSONObject("ambient")
        val duckObj = ambObj?.optJSONObject("duckAfterNearbyGunfire")
        val posObj = rulesObj?.optJSONObject("positional")
        val mixObj = rulesObj?.optJSONObject("mix")
        val compObj = mixObj?.optJSONObject("compressor")

        val rules =
          AudioRules(
            reload =
              ReloadRules(
                smgSample = reloadObj?.optString("smg", "reload_smg") ?: "reload_smg",
                rifleSample = reloadObj?.optString("rifle", "reload_rifle") ?: "reload_rifle",
                machinegunSample = reloadObj?.optString("machinegun", "reload_rifle") ?: "reload_rifle",
                sniperSample = reloadObj?.optString("sniper", "reload_rifle") ?: "reload_rifle",
                shotgunSample = reloadObj?.optString("shotgun", "reload_rifle") ?: "reload_rifle",
              ),
            footsteps =
              FootstepRules(
                crouchGainMult = footObj?.optDouble("crouchGainMult", 0.4)?.toFloat()?.coerceIn(0f, 1f) ?: 0.4f,
                crouchRateMult = footObj?.optDouble("crouchRateMult", 0.75)?.toFloat()?.coerceIn(0.25f, 2f) ?: 0.75f,
                fadeOutMs = footObj?.optDouble("fadeOutMs", 80.0)?.toFloat()?.coerceAtLeast(5f) ?: 80f,
              ),
            vehicle =
              VehicleRules(
                revCooldownSec = vehObj?.optDouble("revCooldownSec", 6.0)?.toFloat()?.coerceAtLeast(0.5f) ?: 6f,
              ),
            ambient =
              AmbientRules(
                insideHouseGainMult = ambObj?.optDouble("insideHouseGainMult", 0.4)?.toFloat()?.coerceIn(0f, 1f) ?: 0.4f,
                insideHouseLowpassHz = ambObj?.optDouble("insideHouseLowpassHz", 600.0)?.toFloat()?.coerceIn(80f, 10000f) ?: 600f,
                duckAfterNearbyGunfire =
                  AmbientDuckRule(
                    gainMult = duckObj?.optDouble("gainMult", 0.5)?.toFloat()?.coerceIn(0f, 1f) ?: 0.5f,
                    seconds = duckObj?.optDouble("seconds", 1.5)?.toFloat()?.coerceAtLeast(0.1f) ?: 1.5f,
                  ),
                fadeSeconds = ambObj?.optDouble("fadeSeconds", 1.0)?.toFloat()?.coerceAtLeast(0.05f) ?: 1.0f,
              ),
            positional =
              PositionalRules(
                refDistance = posObj?.optDouble("refDistance", 5.0)?.toFloat()?.coerceAtLeast(0.5f) ?: 5f,
                maxDistance = posObj?.optDouble("maxDistance", 150.0)?.toFloat()?.coerceAtLeast(10f) ?: 150f,
                rolloff = posObj?.optDouble("rolloff", 1.2)?.toFloat()?.coerceAtLeast(0.1f) ?: 1.2f,
                lowpassBeyondMeters = posObj?.optDouble("lowpassBeyondMeters", 60.0)?.toFloat()?.coerceAtLeast(1f) ?: 60f,
                lowpassHz = posObj?.optDouble("lowpassHz", 2500.0)?.toFloat()?.coerceIn(200f, 10000f) ?: 2500f,
              ),
            mix =
              MixRules(
                maxGunshotVoices = mixObj?.optInt("maxGunshotVoices", 10)?.coerceIn(1, 32) ?: 10,
                compressor =
                  CompressorConfig(
                    thresholdDb = compObj?.optDouble("threshold", -12.0)?.toFloat() ?: -12f,
                    kneeDb = compObj?.optDouble("knee", 24.0)?.toFloat()?.coerceAtLeast(0f) ?: 24f,
                    ratio = compObj?.optDouble("ratio", 6.0)?.toFloat()?.coerceAtLeast(1f) ?: 6f,
                    attackSec = compObj?.optDouble("attack", 0.003)?.toFloat()?.coerceAtLeast(0.0005f) ?: 0.003f,
                    releaseSec = compObj?.optDouble("release", 0.15)?.toFloat()?.coerceAtLeast(0.01f) ?: 0.15f,
                  ),
              ),
          )

        AudioConfig(sounds = sounds, weaponAudio = weapons, rules = rules)
      }.getOrElse { defaultConfig() }
    }
  }
}

object AudioRuleMath {
  private val SUPPORTED_AUDIO_EXTS = setOf("mp3", "mpeg", "wav", "ogg", "m4a", "aac")

  fun normalizeAudioKey(name: String): String {
    val noPath = name.substringAfterLast('/')
    val base =
      if ('.' in noPath) {
        val ext = noPath.substringAfterLast('.').lowercase(Locale.ROOT)
        if (ext in SUPPORTED_AUDIO_EXTS) noPath.substringBeforeLast('.') else noPath
      } else {
        noPath
      }
    return base
      .trim()
      .lowercase(Locale.ROOT)
      .replace(Regex("[_\\-\\s]+"), "_")
  }

  /**
   * Matches logical sound id or JSON filename against available asset paths, handling
   * spaces vs underscores, capitalization differences, `.mpeg` vs `.mp3`, and subfolders.
   */
  fun resolveAssetName(
    assetPaths: Collection<String>,
    logicalId: String,
    jsonFile: String,
  ): String? {
    val targetLogical = normalizeAudioKey(logicalId)
    val targetJson = normalizeAudioKey(jsonFile)
    val audioCandidates =
      assetPaths.filter { path ->
        val ext = path.substringAfterLast('.', "").lowercase(Locale.ROOT)
        ext in SUPPORTED_AUDIO_EXTS
      }
    // 1. Exact filename match
    audioCandidates.firstOrNull { it.substringAfterLast('/').equals(jsonFile, ignoreCase = true) }?.let { return it }
    // 2. Normalized key match (e.g. "Footsteps run loop.mpeg" -> "footsteps_run_loop")
    audioCandidates.firstOrNull {
      val norm = normalizeAudioKey(it)
      norm == targetLogical || norm == targetJson
    }?.let { return it }
    // 3. Fallback containment match only when unambiguous
    val containing = audioCandidates.filter { normalizeAudioKey(it).contains(targetLogical) }
    return if (containing.size == 1) containing.first() else null
  }

  fun weaponAudioKey(weapon: WeaponType): String =
    when (weapon) {
      WeaponType.AK47 -> "AK47"
      WeaponType.HK_G3 -> "HK_G3"
      WeaponType.M60 -> "M60"
      WeaponType.RPK_16 -> "RPK16"
      WeaponType.CLASSIC_GUN -> "GUN"
      WeaponType.TOMMY_GUN -> "TOMMY_GUN"
      WeaponType.MP5 -> "MP5"
      WeaponType.MP40 -> "MP40"
      WeaponType.PP19_BIZON -> "BIZON"
      WeaponType.TACTICAL_TOMMY -> "TACTICAL_TOMMY"
      WeaponType.SUBMACHINE_GUN -> "SUBMACHINE_GUN"
      WeaponType.FISTS -> "GUN"
    }

  fun reloadSampleId(weapon: WeaponType, rules: ReloadRules): String =
    when {
      weapon.isSmg -> rules.smgSample
      weapon.isHeavyMg -> rules.machinegunSample
      else -> rules.rifleSample
    }

  fun computeReloadPlaybackRate(
    soundDurationSec: Float,
    weaponReloadSec: Float,
    rules: ReloadRules = ReloadRules(),
  ): Float {
    if (soundDurationSec <= 0.05f || weaponReloadSec <= 0.05f) return 1f
    return (soundDurationSec / weaponReloadSec).coerceIn(rules.minRate, rules.maxRate)
  }

  fun computeFootstepRate(
    speed: Float,
    runSpeed: Float,
    isCrouching: Boolean,
    rules: FootstepRules = FootstepRules(),
  ): Float {
    val ratio = if (runSpeed > 0.05f) speed / runSpeed else 0f
    val base = ratio.coerceIn(rules.minRate, rules.maxRate)
    return if (isCrouching) base * rules.crouchRateMult else base
  }

  fun computeFootstepGain(
    baseGain: Float,
    isCrouching: Boolean,
    rules: FootstepRules = FootstepRules(),
  ): Float = if (isCrouching) baseGain * rules.crouchGainMult else baseGain

  fun computeVehicleEngineRate(speed: Float, maxSpeed: Float): Float {
    val ratio = if (maxSpeed > 0.1f) (abs(speed) / maxSpeed).coerceIn(0f, 1.35f) else 0f
    return 0.8f + 0.9f * ratio
  }

  fun computeVehicleEngineGain(baseGain: Float, speed: Float, maxSpeed: Float): Float {
    val ratio = if (maxSpeed > 0.1f) (abs(speed) / maxSpeed).coerceIn(0f, 1.2f) else 0f
    return baseGain * (0.4f + 0.6f * ratio)
  }

  fun computeWaterSplashGain(baseGain: Float, fallSpeed: Float): Float {
    val mult = 0.5f + 0.5f * min((abs(fallSpeed) / 12f), 1f)
    return baseGain * mult
  }

  data class PositionalMix(
    val distance: Float,
    val leftGain: Float,
    val rightGain: Float,
    val attenuation: Float,
    val applyLowpass: Boolean,
  )

  fun computePositionalMix(
    dx: Float,
    dy: Float,
    dz: Float,
    rightX: Float,
    rightZ: Float,
    rules: PositionalRules,
  ): PositionalMix {
    val dist = hypot(hypot(dx, dz), dy)
    if (dist >= rules.maxDistance) {
      return PositionalMix(dist, 0f, 0f, 0f, dist > rules.lowpassBeyondMeters)
    }
    val ref = rules.refDistance.coerceAtLeast(0.5f)
    val clampedDist = dist.coerceAtLeast(ref)
    // Inverse-distance rolloff smoothly fading to 0 near maxDistance
    val invDist = ref / (ref + rules.rolloff * (clampedDist - ref))
    val maxFadeWindow = (rules.maxDistance * 0.2f).coerceAtLeast(10f)
    val endFade =
      if (dist > rules.maxDistance - maxFadeWindow) {
        ((rules.maxDistance - dist) / maxFadeWindow).coerceIn(0f, 1f)
      } else {
        1f
      }
    val atten = (invDist * endFade).coerceIn(0f, 1f)

    val horiz = hypot(dx, dz)
    val rightLen = hypot(rightX, rightZ)
    val pan =
      if (horiz > 0.05f && rightLen > 0.01f) {
        ((dx * rightX + dz * rightZ) / (horiz * rightLen)).coerceIn(-1f, 1f)
      } else {
        0f
      }
    // Equal-power stereo panning
    val angle = (pan + 1f) * (PI.toFloat() * 0.25f)
    val leftGain = cos(angle) * atten
    val rightGain = sin(angle) * atten
    return PositionalMix(
      distance = dist,
      leftGain = leftGain,
      rightGain = rightGain,
      attenuation = atten,
      applyLowpass = dist > rules.lowpassBeyondMeters,
    )
  }

  /**
   * Soft-knee dB gain reduction matching Web Audio DynamicsCompressorNode parameters.
   * Returns a linear gain multiplier in (0, 1].
   */
  fun computeCompressorGainLinear(levelLinear: Float, config: CompressorConfig): Float {
    val absLevel = abs(levelLinear)
    if (absLevel <= 1e-6f) return 1f
    val inputDb = 20f * log10(absLevel)
    val t = config.thresholdDb
    val k = config.kneeDb.coerceAtLeast(0f)
    val r = config.ratio.coerceAtLeast(1f)
    val halfK = k * 0.5f

    val outputDb =
      when {
        k <= 0.001f -> if (inputDb <= t) inputDb else t + (inputDb - t) / r
        inputDb <= t - halfK -> inputDb
        inputDb >= t + halfK -> t + (inputDb - t) / r
        else -> {
          val delta = inputDb - t + halfK
          inputDb + (1f / r - 1f) * (delta * delta) / (2f * k)
        }
      }
    val gainDb = (outputDb - inputDb).coerceAtMost(0f)
    return 10f.pow(gainDb / 20f).coerceIn(0f, 1f)
  }

  fun onePoleLowpassAlpha(cutoffHz: Float, sampleRate: Int): Float {
    val dt = 1f / sampleRate.coerceAtLeast(1)
    val rc = 1f / (2f * PI.toFloat() * cutoffHz.coerceAtLeast(20f))
    return (dt / (rc + dt)).coerceIn(0.001f, 1f)
  }

  fun expSmoothingAlpha(dtSec: Float, timeConstantSec: Float): Float {
    if (timeConstantSec <= 0.0005f) return 1f
    return (1.0 - kotlin.math.exp((-dtSec / timeConstantSec).toDouble())).toFloat().coerceIn(0f, 1f)
  }

  fun dbToLinear(db: Float): Float = (kotlin.math.exp((db / 20f) * ln(10f))).toFloat()
}

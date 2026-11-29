package com.example.game.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Log
import com.example.game.state.CombatMoveType
import com.example.game.state.LandingReactionType
import com.example.game.state.ParkourActionType
import com.example.game.state.WeaponType
import com.example.game.world.MaterialSurface
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.util.EnumMap
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class FbxAnimKey(
  val key: String,
  val primaryFileName: String,
  val fallbackFileNames: List<String>,
  val remoteUrl: String,
  val poseMode: FbxPoseMode,
) {
  RUN(
    key = "run",
    primaryFileName = "Fast Run.fbx",
    fallbackFileNames = listOf("Fast%20Run.fbx", "Running (1).fbx", "Running%20(1).fbx", "Running.fbx"),
    remoteUrl = "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/Fast%20Run.fbx",
    poseMode = FbxPoseMode.RUN,
  ),
  SHOOT(
    key = "shoot",
    primaryFileName = "Shooting (1).fbx",
    fallbackFileNames = listOf("Shooting%20(1).fbx", "Shooting.fbx"),
    remoteUrl = "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/Shooting%20(1).fbx",
    poseMode = FbxPoseMode.SHOOT,
  ),
  GAMEPLAY(
    key = "gameplay",
    primaryFileName = "Gunplay.fbx",
    fallbackFileNames = listOf("Gameplay.fbx", "Gameplay%20(1).fbx", "Gunplay%20(1).fbx", "Idle.fbx"),
    remoteUrl = "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/Gameplay.fbx",
    poseMode = FbxPoseMode.GAMEPLAY,
  ),
}

/**
 * Multi-clip FBX animation mixer matching Three.js AnimationMixer cross-fade semantics
 * for `run` (Fast Run.fbx), `shoot` (Shooting (1).fbx), and `gameplay` (Gameplay.fbx).
 */
class CharacterAnimationMixer(
  initialClips: Map<FbxAnimKey, FbxAnimationClip> = emptyMap(),
) {
  private val actions = ConcurrentHashMap<FbxAnimKey, FbxAnimationClip>().apply {
    putAll(initialClips)
  }
  private val clipTimesSec = EnumMap<FbxAnimKey, Float>(FbxAnimKey::class.java)

  var currentKey: FbxAnimKey? = null
    private set
  private var previousKey: FbxAnimKey? = null
  private var fadeElapsedSec = 0f
  private var fadeDurationSec = 0.2f
  private var overrideFadeWeight = 0f

  init {
    for (k in FbxAnimKey.entries) {
      clipTimesSec[k] = 0f
    }
    if (actions.containsKey(FbxAnimKey.GAMEPLAY)) {
      playAnim(FbxAnimKey.GAMEPLAY, fadeDurationSec = 0.1f)
    }
  }

  fun registerClip(key: FbxAnimKey, clip: FbxAnimationClip) {
    actions[key] = clip
    if (key == FbxAnimKey.GAMEPLAY && currentKey == null) {
      playAnim(FbxAnimKey.GAMEPLAY, fadeDurationSec = 0.1f)
    }
  }

  fun hasClip(key: FbxAnimKey): Boolean = actions.containsKey(key)

  fun clipCount(): Int = actions.size

  fun playAnim(key: FbxAnimKey, fadeDurationSec: Float = 0.2f) {
    if (key == currentKey) return
    previousKey = currentKey
    currentKey = key
    clipTimesSec[key] = 0f
    this.fadeDurationSec = fadeDurationSec.coerceAtLeast(0.01f)
    this.fadeElapsedSec = 0f
  }

  fun updateAndEvaluatePose(
    dtSec: Float,
    basePose: GlbCharacterPose,
    speedNorm: Float,
    isMovingOnFoot: Boolean,
    isShooting: Boolean,
    hasSpecialOverride: Boolean,
    equippedWeapon: WeaponType,
    aimNorm: Float,
    inLobby: Boolean = false,
  ): GlbCharacterPose {
    val safeDt = dtSec.coerceIn(0.001f, 0.1f)
    val desiredKey =
      when {
        isShooting -> FbxAnimKey.SHOOT
        isMovingOnFoot -> FbxAnimKey.RUN
        else -> FbxAnimKey.GAMEPLAY
      }

    val initialFade = if (currentKey == null && desiredKey == FbxAnimKey.GAMEPLAY) 0.1f else 0.2f
    playAnim(desiredKey, fadeDurationSec = initialFade)

    val fadeDur = fadeDurationSec.coerceAtLeast(0.01f)
    if (fadeElapsedSec < fadeDur) {
      fadeElapsedSec = (fadeElapsedSec + safeDt).coerceAtMost(fadeDur)
    }
    val crossAlpha = (fadeElapsedSec / fadeDur).coerceIn(0f, 1f)

    // Advance active & fading-out clip timers in LoopRepeat mode
    val activeK = currentKey
    if (activeK != null) {
      val clipDur = actions[activeK]?.durationSec?.coerceAtLeast(0.25f) ?: 0.60f
      val targetCycleHz = 1.15f + speedNorm.coerceIn(0f, 1.35f) * 0.62f
      val timeScale =
        when (activeK) {
          FbxAnimKey.RUN -> (clipDur * targetCycleHz).coerceIn(0.75f, 1.45f)
          FbxAnimKey.SHOOT -> 1.0f
          FbxAnimKey.GAMEPLAY -> 1.0f
        }
      clipTimesSec[activeK] = (clipTimesSec[activeK] ?: 0f) + safeDt * timeScale
    }
    val prevK = previousKey
    if (prevK != null && crossAlpha < 0.999f) {
      val prevScale = 1.0f
      clipTimesSec[prevK] = (clipTimesSec[prevK] ?: 0f) + safeDt * prevScale
    }

    // Smoothly blend out to procedural straight basePose during Lobby standing and special overrides
    val useBaseOverride = hasSpecialOverride || (inLobby && !isMovingOnFoot && !isShooting)
    val overrideStep = (safeDt / 0.18f).coerceIn(0f, 1f)
    overrideFadeWeight =
      if (useBaseOverride) (overrideFadeWeight + overrideStep).coerceIn(0f, 1f)
      else (overrideFadeWeight - overrideStep).coerceIn(0f, 1f)

    fun sampleKeyOrFallback(key: FbxAnimKey?): GlbCharacterPose {
      if (key == null) return basePose
      val clip = actions[key] ?: return basePose
      val rawPose = clip.sampleAsHumanPose(clipTimesSec[key] ?: 0f, mode = key.poseMode)
      return when {
        key == FbxAnimKey.RUN && equippedWeapon != WeaponType.FISTS -> {
          rawPose.copy(
            rightArmPitchDeg = basePose.rightArmPitchDeg,
            rightArmOutDeg = basePose.rightArmOutDeg,
            rightForearmBendDeg = basePose.rightForearmBendDeg,
            leftArmPitchDeg = if (aimNorm > 0.1f) basePose.leftArmPitchDeg else rawPose.leftArmPitchDeg,
            leftForearmBendDeg = if (aimNorm > 0.1f) basePose.leftForearmBendDeg else rawPose.leftForearmBendDeg,
          )
        }
        else -> rawPose
      }
    }

    val nextPose = sampleKeyOrFallback(activeK)
    val prevPose = sampleKeyOrFallback(prevK)
    val mixedFbxPose =
      if (prevK == null || crossAlpha >= 0.999f) nextPose
      else FbxAnimationClip.lerpPose(prevPose, nextPose, crossAlpha)

    return if (overrideFadeWeight <= 0.001f) {
      mixedFbxPose
    } else {
      FbxAnimationClip.lerpPose(mixedFbxPose, basePose, overrideFadeWeight)
    }
  }

  val activeBlendWeight: Float
    get() =
      if (overrideFadeWeight >= 0.999f) 0f
      else if (currentKey != null && actions.containsKey(currentKey)) (1f - overrideFadeWeight)
      else 0f
}

enum class EmbeddedHeroAnimSlot {
  RUN,
  IDLE,
  SIT,
  SHOOT,
}

class GlbGpuModel private constructor(
  private val gpuParts: List<GpuPart>,
  private val textureIds: IntArray,
  val stats: ParsedGlbModel,
  private val fbxClips: ConcurrentHashMap<FbxAnimKey, FbxAnimationClip> = ConcurrentHashMap(),
  val isPrimaryHeroAsset: Boolean = false,
) {
  data class PreloadedGlbData(
    val sourceLabel: String,
    val parsed: ParsedGlbModel,
    val fbxClips: Map<FbxAnimKey, FbxAnimationClip>,
    val decodedBitmaps: List<Bitmap?>,
    val missingPrimaryKeys: Set<FbxAnimKey> = emptySet(),
    val isPrimaryHeroAsset: Boolean = false,
  )

  private data class GpuPart(
    val mesh: Mesh,
    val material: GlbMaterialData,
    val textureId: Int,
  )

  private val poseWorkspace = GlbLoader.PoseWorkspace(stats)
  private val modelMat = FloatArray(16)
  val animMixer = CharacterAnimationMixer(fbxClips)
  val embeddedClips: Map<EmbeddedHeroAnimSlot, GlbAnimationClip> =
    classifyEmbeddedAnimations(stats.animations)
  private var embeddedClipTimeSec = 0f
  private var embeddedBlendWeight = 0f
  private var activeEmbeddedSlot: EmbeddedHeroAnimSlot? = null
  val rightHandLocalPos: FloatArray
    get() = poseWorkspace.rightHandPos

  val hasRunningFbxClip: Boolean
    get() = animMixer.hasClip(FbxAnimKey.RUN)

  fun hasFbxClip(key: FbxAnimKey): Boolean = animMixer.hasClip(key)

  val currentAnimKey: FbxAnimKey?
    get() = animMixer.currentKey

  val currentFbxBlendWeight: Float
    get() = animMixer.activeBlendWeight

  fun registerDownloadedClip(key: FbxAnimKey, clip: FbxAnimationClip) {
    fbxClips[key] = clip
    animMixer.registerClip(key, clip)
  }

  fun updateAnimation(
    walkCycle: Float,
    speedNorm: Float,
    isSprinting: Boolean,
    isSwimming: Boolean,
    fallProgress: Float,
    worldTimeSec: Float,
    dtSec: Float = 0.016f,
    sitProgress: Float = 0f,
    proneProgress: Float = 0f,
    attackMove: CombatMoveType? = null,
    attackProgress: Float = 0f,
    equippedWeapon: WeaponType = WeaponType.FISTS,
    aimNorm: Float = 0f,
    muzzleFlash: Float = 0f,
    isSkydiving: Boolean = false,
    isParachuting: Boolean = false,
    parkourType: ParkourActionType? = null,
    parkourProgress: Float = 0f,
    airborneFallNorm: Float = 0f,
    landingReaction: LandingReactionType? = null,
    landingProgress: Float = 0f,
    inLobby: Boolean = false,
    isDrivingCar: Boolean = false,
    carSteerAngleRad: Float = 0f,
  ) {
    if (!stats.rig.hasLocomotionRig && embeddedClips.isEmpty()) return
    val safeDt = dtSec.coerceIn(0.001f, 0.1f)

    if (isDrivingCar) {
      val sitClip = embeddedClips[EmbeddedHeroAnimSlot.SIT]
      if (stats.rig.hasLocomotionRig) {
        val drivingPose =
          buildDrivingPose(
            steerAngleRad = carSteerAngleRad,
            speedNorm = speedNorm,
            worldTimeSec = worldTimeSec,
          )
        embeddedBlendWeight = (embeddedBlendWeight - safeDt / 0.14f).coerceIn(0f, 1f)
        poseWorkspace.evaluatePose(drivingPose)
      } else if (sitClip != null) {
        embeddedClipTimeSec += safeDt
        poseWorkspace.evaluatePoseWithEmbeddedClip(
          pose = GlbCharacterPose(),
          embeddedClip = sitClip,
          embeddedTimeSec = embeddedClipTimeSec,
          embeddedWeight = 1f,
        )
      } else {
        return
      }
      for (i in gpuParts.indices) {
        gpuParts[i].mesh.updateVertices(poseWorkspace.partAnimatedVerts[i])
      }
      return
    }

    val basePose =
      buildHumanoidPose(
        walkCycle = walkCycle,
        speedNorm = speedNorm,
        isSprinting = isSprinting,
        isSwimming = isSwimming,
        fallProgress = fallProgress,
        worldTimeSec = worldTimeSec,
        sitProgress = sitProgress,
        proneProgress = proneProgress,
        attackMove = attackMove,
        attackProgress = attackProgress,
        equippedWeapon = equippedWeapon,
        aimNorm = aimNorm,
        muzzleFlash = muzzleFlash,
        isSkydiving = isSkydiving,
        isParachuting = isParachuting,
        parkourType = parkourType,
        parkourProgress = parkourProgress,
        airborneFallNorm = airborneFallNorm,
        landingReaction = landingReaction,
        landingProgress = landingProgress,
      )

    val hasSpecialOverride =
      isSwimming ||
        fallProgress >= 0.05f ||
        isSkydiving ||
        isParachuting ||
        sitProgress >= 0.15f ||
        proneProgress >= 0.15f ||
        attackMove != null ||
        parkourType != null ||
        airborneFallNorm >= 0.1f ||
        landingReaction != null

    val isShooting =
      !hasSpecialOverride &&
        equippedWeapon != WeaponType.FISTS &&
        (muzzleFlash > 0.01f || aimNorm > 0.1f)
    val isMovingOnFoot = !hasSpecialOverride && speedNorm > 0.08f

    val desiredEmbeddedSlot =
      when {
        sitProgress >= 0.15f && embeddedClips.containsKey(EmbeddedHeroAnimSlot.SIT) -> EmbeddedHeroAnimSlot.SIT
        hasSpecialOverride -> null
        isShooting && embeddedClips.containsKey(EmbeddedHeroAnimSlot.SHOOT) -> EmbeddedHeroAnimSlot.SHOOT
        isMovingOnFoot && embeddedClips.containsKey(EmbeddedHeroAnimSlot.RUN) -> EmbeddedHeroAnimSlot.RUN
        !isMovingOnFoot && !isShooting && embeddedClips.containsKey(EmbeddedHeroAnimSlot.IDLE) -> EmbeddedHeroAnimSlot.IDLE
        else -> null
      }

    val desiredClip = desiredEmbeddedSlot?.let { embeddedClips[it] }
    if (desiredEmbeddedSlot != null && desiredEmbeddedSlot != activeEmbeddedSlot) {
      activeEmbeddedSlot = desiredEmbeddedSlot
      embeddedClipTimeSec = 0f
    }
    if (desiredClip != null) {
      val embedScale =
        when (desiredEmbeddedSlot) {
          EmbeddedHeroAnimSlot.RUN -> 0.72f + speedNorm.coerceIn(0f, 1.35f) * 0.22f
          else -> 1.0f
        }
      embeddedClipTimeSec += safeDt * embedScale
      val targetWeight =
        if (desiredEmbeddedSlot == EmbeddedHeroAnimSlot.SIT) sitProgress.coerceIn(0f, 1f)
        else 1f
      val step = (safeDt / 0.18f).coerceIn(0f, 1f)
      embeddedBlendWeight =
        if (embeddedBlendWeight < targetWeight) (embeddedBlendWeight + step).coerceAtMost(targetWeight)
        else (embeddedBlendWeight - step).coerceAtLeast(targetWeight)
    } else {
      embeddedBlendWeight = (embeddedBlendWeight - (safeDt / 0.18f)).coerceIn(0f, 1f)
      if (embeddedBlendWeight <= 0.001f) {
        activeEmbeddedSlot = null
      }
    }

    val finalPose =
      if (stats.rig.hasLocomotionRig) {
        animMixer.updateAndEvaluatePose(
          dtSec = safeDt,
          basePose = basePose,
          speedNorm = speedNorm,
          isMovingOnFoot = isMovingOnFoot,
          isShooting = isShooting,
          hasSpecialOverride = hasSpecialOverride,
          equippedWeapon = equippedWeapon,
          aimNorm = aimNorm,
          inLobby = inLobby,
        )
      } else {
        basePose
      }

    val activeClip = activeEmbeddedSlot?.let { embeddedClips[it] }
    val effectiveEmbedWeight =
      if (activeClip != null && !stats.rig.hasLocomotionRig) 1f else embeddedBlendWeight
    poseWorkspace.evaluatePoseWithEmbeddedClip(
      pose = finalPose,
      embeddedClip = activeClip,
      embeddedTimeSec = embeddedClipTimeSec,
      embeddedWeight = effectiveEmbedWeight,
    )
    for (i in gpuParts.indices) {
      gpuParts[i].mesh.updateVertices(poseWorkspace.partAnimatedVerts[i])
    }
  }

  fun drawShadow(
    baseMatrix: FloatArray,
    lightViewProjMat: FloatArray,
    mvpMat: FloatArray,
    uLightMvp: Int,
  ) {
    Matrix.multiplyMM(mvpMat, 0, lightViewProjMat, 0, baseMatrix, 0)
    GLES20.glUniformMatrix4fv(uLightMvp, 1, false, mvpMat, 0)
    for (part in gpuParts) {
      part.mesh.draw()
    }
  }

  fun drawLit(
    baseMatrix: FloatArray,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
    uAlpha: Int,
    uUseBaseTex: Int,
    uBaseTex: Int,
  ) {
    System.arraycopy(baseMatrix, 0, modelMat, 0, 16)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)

    for (part in gpuParts) {
      val mat = part.material
      if (mat.doubleSided) {
        GLES20.glDisable(GLES20.GL_CULL_FACE)
      }
      GLES20.glUniform3fv(uBaseColor, 1, mat.baseColor, 0)
      GLES20.glUniform1i(uMaterialType, MaterialSurface.CLOTH.id)
      GLES20.glUniform1f(uEmissive, mat.emissive)
      GLES20.glUniform1f(uMetallic, mat.metallic)
      GLES20.glUniform1f(uRoughness, mat.roughness)
      GLES20.glUniform1f(uAlpha, mat.baseColor.getOrElse(3) { 1f })

      if (part.textureId != 0 && uUseBaseTex >= 0 && uBaseTex >= 0) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, part.textureId)
        GLES20.glUniform1i(uBaseTex, 1)
        GLES20.glUniform1f(uUseBaseTex, 1f)
      } else if (uUseBaseTex >= 0) {
        GLES20.glUniform1f(uUseBaseTex, 0f)
      }

      part.mesh.draw()

      if (mat.doubleSided) {
        GLES20.glEnable(GLES20.GL_CULL_FACE)
      }
    }

    if (uUseBaseTex >= 0) {
      GLES20.glUniform1f(uUseBaseTex, 0f)
      GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
      GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    }
    GLES20.glUniform1f(uEmissive, 0f)
    GLES20.glUniform1f(uAlpha, 1f)
  }

  fun release() {
    for (part in gpuParts) {
      part.mesh.release()
    }
    val nonZero = textureIds.filter { it != 0 }.toIntArray()
    if (nonZero.isNotEmpty()) {
      GLES20.glDeleteTextures(nonZero.size, nonZero, 0)
    }
  }

  companion object {
    private const val TAG = "ViceGlbLoader"
    const val PRIMARY_HERO_GLB_ASSET = "/assassins_run.glb"
    const val PRIMARY_HERO_GLB_URL =
      "https://cdn.jsdelivr.net/gh/rj959417-hub/GTA-6@main/public/assets/aistudio/assassins_run.glb"
    const val PRIMARY_HERO_GLB_RAW_URL =
      "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/assassins_run.glb"
    const val FALLBACK_HERO_GLB_ASSET = "/cyberpunk_character.glb"
    const val TARGET_HERO_HEIGHT_METERS = 1.92f
    private const val HERO_CACHE_DIR = "glb_model_cache"
    private const val HERO_CACHE_FILE = "assassins_run.glb"

    fun classifyEmbeddedAnimations(clips: List<GlbAnimationClip>): Map<EmbeddedHeroAnimSlot, GlbAnimationClip> {
      if (clips.isEmpty()) return emptyMap()
      fun isStaticPoseName(lc: String): Boolean =
        lc.contains("a-pose") ||
          lc.contains("apose") ||
          lc.contains("t-pose") ||
          lc.contains("tpose") ||
          lc == "bind" ||
          lc == "rest" ||
          lc == "pose"

      val mapped = EnumMap<EmbeddedHeroAnimSlot, GlbAnimationClip>(EmbeddedHeroAnimSlot::class.java)
      for (clip in clips) {
        val lc = clip.name.lowercase().trim()
        if (isStaticPoseName(lc)) continue
        when {
          !mapped.containsKey(EmbeddedHeroAnimSlot.RUN) &&
            clip.hasDynamicMotion &&
            clip.durationSec >= 0.20f &&
            (lc.contains("run") || lc.contains("sprint") || lc.contains("jog") || lc.contains("assassin") || lc.contains("walk")) ->
            mapped[EmbeddedHeroAnimSlot.RUN] = clip
          !mapped.containsKey(EmbeddedHeroAnimSlot.IDLE) &&
            clip.durationSec >= 0.25f &&
            (lc.contains("idle") || lc.contains("stand") || lc.contains("breath") || lc.contains("wait")) ->
            mapped[EmbeddedHeroAnimSlot.IDLE] = clip
          !mapped.containsKey(EmbeddedHeroAnimSlot.SIT) &&
            clip.durationSec >= 0.15f &&
            (lc.contains("sit") || lc.contains("crouch") || lc.contains("chair") || lc.contains("drive")) ->
            mapped[EmbeddedHeroAnimSlot.SIT] = clip
          !mapped.containsKey(EmbeddedHeroAnimSlot.SHOOT) &&
            clip.hasDynamicMotion &&
            clip.durationSec >= 0.15f &&
            (lc.contains("shoot") || lc.contains("fire") || lc.contains("aim") || lc.contains("gun")) ->
            mapped[EmbeddedHeroAnimSlot.SHOOT] = clip
        }
      }
      val dynamicClips = clips.filter { it.hasDynamicMotion && it.durationSec >= 0.20f && !isStaticPoseName(it.name.lowercase().trim()) }
      if (!mapped.containsKey(EmbeddedHeroAnimSlot.RUN) && dynamicClips.size == 1 && clips.size == 1) {
        mapped[EmbeddedHeroAnimSlot.RUN] = dynamicClips[0]
      } else if (!mapped.containsKey(EmbeddedHeroAnimSlot.RUN)) {
        val generic =
          dynamicClips.firstOrNull {
            val lc = it.name.lowercase()
            lc.contains("mixamo") || lc.contains("take 001") || lc.startsWith("clip_") || lc == "animation"
          }
        if (generic != null) mapped[EmbeddedHeroAnimSlot.RUN] = generic
      }
      return mapped
    }

    fun buildDrivingPose(
      steerAngleRad: Float,
      speedNorm: Float,
      worldTimeSec: Float,
    ): GlbCharacterPose {
      val steerDeg = Math.toDegrees(steerAngleRad.toDouble()).toFloat().coerceIn(-35f, 35f)
      val subtleBreath = sin(worldTimeSec * 2.1f)
      val roadVibration = sin(worldTimeSec * 16f) * 0.6f * speedNorm.coerceIn(0f, 1f)
      return GlbCharacterPose(
        pelvisBounceY = 0f,
        pelvisSwayX = 0f,
        pelvisYawDeg = 0f,
        pelvisRollDeg = 0f,
        rootPitchDeg = 0f,
        torsoYawDeg = steerDeg * 0.14f,
        torsoLeanDeg = -7f + subtleBreath * 0.8f + roadVibration,
        headPitchDeg = 3.5f + subtleBreath * 0.9f,
        headYawDeg = steerDeg * 0.35f,
        leftThighPitchDeg = -82f,
        leftKneeBendDeg = 84f,
        leftAnklePitchDeg = 6f,
        rightThighPitchDeg = -82f,
        rightThighOutDeg = 2f,
        rightKneeBendDeg = 84f,
        rightAnklePitchDeg = 10f,
        leftArmPitchDeg = -64f + steerDeg * 0.28f,
        leftArmOutDeg = 11f,
        leftForearmBendDeg = -28f,
        rightArmPitchDeg = -64f - steerDeg * 0.28f,
        rightArmOutDeg = 11f,
        rightForearmBendDeg = -28f,
      )
    }

    fun computeSeatedCarDriverTransform(
      outMatrix: FloatArray,
      carX: Float,
      carY: Float,
      carZ: Float,
      carYawRad: Float,
      carPitchRad: Float,
      carRollRad: Float,
      hasSkeletalRig: Boolean = true,
    ) {
      val yawDeg = Math.toDegrees(carYawRad.toDouble()).toFloat()
      val pitchDeg = Math.toDegrees(carPitchRad.toDouble()).toFloat()
      val rollDeg = Math.toDegrees(carRollRad.toDouble()).toFloat()
      Matrix.setIdentityM(outMatrix, 0)
      Matrix.translateM(outMatrix, 0, carX, carY + 0.04f, carZ)
      Matrix.rotateM(outMatrix, 0, yawDeg, 0f, 1f, 0f)
      Matrix.rotateM(outMatrix, 0, pitchDeg, 1f, 0f, 0f)
      Matrix.rotateM(outMatrix, 0, rollDeg, 0f, 0f, 1f)
      if (hasSkeletalRig) {
        // Bucket seat cushion top is at local (-0.36f, 0.88f, -0.18f); hero pelvis sits ~0.94*scale above model y=0
        Matrix.translateM(outMatrix, 0, -0.35f, 0.12f, -0.18f)
        Matrix.scaleM(outMatrix, 0, 0.80f, 0.80f, 0.80f)
      } else {
        Matrix.translateM(outMatrix, 0, -0.35f, 0.34f, -0.18f)
        Matrix.scaleM(outMatrix, 0, 0.68f, 0.68f, 0.68f)
      }
    }

    fun buildHumanoidPose(
      walkCycle: Float,
      speedNorm: Float,
      isSprinting: Boolean,
      isSwimming: Boolean,
      fallProgress: Float,
      worldTimeSec: Float,
      sitProgress: Float = 0f,
      proneProgress: Float = 0f,
      attackMove: CombatMoveType? = null,
      attackProgress: Float = 0f,
      equippedWeapon: WeaponType = WeaponType.FISTS,
      aimNorm: Float = 0f,
      muzzleFlash: Float = 0f,
      isSkydiving: Boolean = false,
      isParachuting: Boolean = false,
      parkourType: ParkourActionType? = null,
      parkourProgress: Float = 0f,
      airborneFallNorm: Float = 0f,
      landingReaction: LandingReactionType? = null,
      landingProgress: Float = 0f,
    ): GlbCharacterPose {
      val isClimbing = parkourType == ParkourActionType.CLIMB_LEDGE
      val isVaulting = parkourType == ParkourActionType.VAULT_OVER
      val isCombatRoll = landingReaction == LandingReactionType.COMBAT_ROLL && landingProgress < 0.96f
      val isHardStagger = landingReaction == LandingReactionType.HARD_STAGGER
      val isSoftLand = landingReaction == LandingReactionType.SOFT_LAND
      val parkourP = parkourProgress.coerceIn(0f, 1f)
      val landP = landingProgress.coerceIn(0f, 1f)
      val staggerCurve = if (isHardStagger) sin(landP * PI.toFloat()) else 0f
      val softLandCurve = if (isSoftLand) sin(landP * PI.toFloat()) else 0f
      val rollCurve = if (isCombatRoll) sin(landP * PI.toFloat()) else 0f
      val vaultCurve = if (isVaulting) sin(parkourP * PI.toFloat()) else 0f

      val activeOverride = isClimbing || isVaulting || isCombatRoll || isHardStagger
      val clampedSpeed =
        if (activeOverride) 0f
        else speedNorm.coerceIn(0f, 1.35f) * (1f - sitProgress * 0.9f)
      val strideAmp = clampedSpeed * (if (isSprinting) 1.22f else 1.0f)
      val idleFactor =
        if (activeOverride) 0f
        else ((1f - clampedSpeed) * (1f - sitProgress * 0.5f)).coerceIn(0f, 1f)
      val strikeCurve =
        if (attackMove != null) sin(attackProgress.coerceIn(0f, 1f) * PI.toFloat()) else 0f
      val breath = sin(worldTimeSec * 2.2f)

      val bounceY =
        if (isSwimming || fallProgress > 0.1f || sitProgress > 0.1f || activeOverride || airborneFallNorm > 0.1f) 0f
        else abs(sin(walkCycle)) * 0.020f * strideAmp + breath * 0.005f * idleFactor
      val pelvisSwayX = cos(walkCycle) * 0.008f * strideAmp + sin(worldTimeSec * 0.9f) * 0.004f * idleFactor
      val pelvisRollDeg =
        cos(walkCycle) * 1.4f * strideAmp +
          sin(worldTimeSec * 0.9f) * 0.45f * idleFactor +
          (if (isVaulting) 20f * vaultCurve else 0f) +
          (if (attackMove == CombatMoveType.KICK_ROUNDHOUSE) -16f * strikeCurve else 0f)
      val pelvisYawDeg =
        -sin(walkCycle) * 4.0f * strideAmp +
          (if (attackMove == CombatMoveType.KICK_ROUNDHOUSE) -46f * strikeCurve else 0f)

      val attackTorsoYaw =
        when (attackMove) {
          CombatMoveType.PUNCH_JAB -> -26f * strikeCurve
          CombatMoveType.PUNCH_HOOK -> -48f * strikeCurve
          CombatMoveType.PUNCH_UPPERCUT -> -22f * strikeCurve
          CombatMoveType.KICK_FRONT -> 12f * strikeCurve
          CombatMoveType.KICK_ROUNDHOUSE -> 32f * strikeCurve
          null -> 0f
        }
      val torsoYawDeg = sin(walkCycle) * 8.0f * strideAmp + attackTorsoYaw

      val torsoLeanDeg =
        when {
          fallProgress > 0.01f -> 0f
          isSkydiving -> 14f
          isParachuting -> 8f + sin(worldTimeSec * 2.2f) * 3f
          isClimbing -> if (parkourP <= 0.45f) 10f + (parkourP / 0.45f) * 18f else 28f * (1f - ((parkourP - 0.45f) / 0.55f))
          isVaulting -> 34f * vaultCurve
          isHardStagger -> 36f * staggerCurve
          airborneFallNorm > 0.05f -> -10f * airborneFallNorm
          isSwimming -> 18f
          attackMove == CombatMoveType.PUNCH_UPPERCUT -> 10f * strikeCurve
          attackMove != null && attackMove.isKick -> -14f * strikeCurve
          sitProgress > 0.05f -> 4.5f * sitProgress + breath * 0.8f
          isSprinting -> 9.5f
          clampedSpeed > 0.1f -> 4.0f * clampedSpeed
          aimNorm > 0.05f -> 6f * aimNorm
          else -> 0.5f + breath * 0.5f + 11f * softLandCurve
        }

      val proneP = proneProgress.coerceIn(0f, 1f)
      val rootPitchDeg =
        when {
          fallProgress > 0.01f -> -fallProgress * 86f
          isSkydiving -> 68f + sin(worldTimeSec * 4.5f) * 4f
          isSwimming -> 44f
          proneP > 0.01f -> 84f * proneP
          else -> 0f
        }

      // Legs (phase L = walkCycle, R = walkCycle + PI)
      fun calcLeg(phase: Float, isRight: Boolean): Triple<Float, Float, Float> {
        var thighPitch: Float
        var kneeBend: Float
        when {
          fallProgress > 0.1f -> {
            thighPitch = -24f * fallProgress
            kneeBend = 34f * fallProgress
          }
          isSkydiving -> {
            val s = if (isRight) 1f else -1f
            thighPitch = 16f + sin(worldTimeSec * 6.5f + s * 1.4f) * 14f
            kneeBend = 38f + cos(worldTimeSec * 6.5f + s) * 14f
          }
          isParachuting -> {
            val s = if (isRight) 1f else -1f
            thighPitch = -14f + sin(worldTimeSec * 2.5f + s) * 7f
            kneeBend = 24f + cos(worldTimeSec * 2.1f) * 5f
          }
          isCombatRoll -> {
            thighPitch = -86f * rollCurve
            kneeBend = 104f * rollCurve
          }
          isHardStagger -> {
            val s = if (isRight) 1f else -1f
            thighPitch = (-14f + s * 18f) * staggerCurve
            kneeBend = 42f * staggerCurve
          }
          isClimbing -> {
            thighPitch =
              if (parkourP <= 0.45f) {
                val t = (parkourP / 0.45f).coerceIn(0f, 1f)
                if (isRight) -84f * t else 14f - 38f * t
              } else {
                val t = ((parkourP - 0.45f) / 0.55f).coerceIn(0f, 1f)
                if (isRight) -84f * (1f - t) else -24f * (1f - t)
              }
            kneeBend =
              if (parkourP <= 0.45f) {
                val t = (parkourP / 0.45f).coerceIn(0f, 1f)
                if (isRight) 94f * t else 28f * t
              } else {
                val t = ((parkourP - 0.45f) / 0.55f).coerceIn(0f, 1f)
                if (isRight) 94f * (1f - t) else 28f * (1f - t)
              }
          }
          isVaulting -> {
            thighPitch = -74f * vaultCurve
            kneeBend = 100f * vaultCurve
          }
          airborneFallNorm > 0.05f -> {
            val s = if (isRight) 1f else -1f
            val cycle = sin(worldTimeSec * 12f + s * 1.8f) * 14f
            thighPitch = -30f * airborneFallNorm + cycle * airborneFallNorm
            kneeBend = 48f * airborneFallNorm
          }
          isSwimming -> {
            thighPitch = -sin(phase) * 28f
            kneeBend = max(6f, cos(phase) * 32f + 12f)
          }
          attackMove == CombatMoveType.KICK_FRONT && isRight -> {
            thighPitch = -98f * strikeCurve
            kneeBend = max(4f, 52f * (1f - strikeCurve))
          }
          attackMove == CombatMoveType.KICK_ROUNDHOUSE && isRight -> {
            thighPitch = -88f * strikeCurve
            kneeBend = max(6f, 38f * (1f - strikeCurve * 0.85f))
          }
          else -> {
            thighPitch = -sin(phase) * 33f * strideAmp
            val swingLift = max(0f, (cos(phase) + 0.30f) / 1.30f)
            kneeBend = 4.5f + swingLift * 48f * strideAmp + 32f * softLandCurve
          }
        }
        val sitThigh = -84f
        val sitKnee = 86f
        val proneCrawl = sin(phase) * 14f * speedNorm.coerceIn(0f, 1f)
        val proneThigh = 6f + proneCrawl
        val proneKnee = (16f - sin(phase) * 14f * speedNorm.coerceIn(0f, 1f)).coerceAtLeast(4f)
        val seatedThigh = thighPitch * (1f - sitProgress) + sitThigh * sitProgress
        val seatedKnee = kneeBend * (1f - sitProgress) + sitKnee * sitProgress
        val finalThigh = seatedThigh * (1f - proneP) + proneThigh * proneP
        val finalKnee = seatedKnee * (1f - proneP) + proneKnee * proneP
        val ankle = (((-finalThigh * 0.28f - finalKnee * 0.44f) * (1f - sitProgress)) * (1f - proneP) + (38f * proneP)).coerceIn(-24f, 42f)
        return Triple(finalThigh, finalKnee, ankle)
      }

      val (lThigh, lKnee, lAnkle) = calcLeg(walkCycle, isRight = false)
      val (rThigh, rKnee, rAnkle) = calcLeg(walkCycle + PI.toFloat(), isRight = true)
      val rThighOut = if (attackMove == CombatMoveType.KICK_ROUNDHOUSE) 34f * strikeCurve else 0f

      // Arms (opposite swing to legs: L arm swings opposite to L leg -> +sin(walkCycle))
      fun calcArm(legPhase: Float, isRight: Boolean): Triple<Float, Float, Float> {
        var armPitch: Float
        var armOut = 3f
        var forearmBend: Float
        val forwardSwing = max(0f, -sin(legPhase + PI.toFloat()))
        when {
          fallProgress > 0.1f -> {
            armPitch = -20f * fallProgress
            armOut = 18f * fallProgress
            forearmBend = -18f * fallProgress
          }
          isSkydiving -> {
            val s = if (isRight) 1f else -1f
            armPitch = -32f + sin(worldTimeSec * 5.2f + s) * 14f
            armOut = 42f
            forearmBend = -28f
          }
          isParachuting -> {
            armPitch = -112f
            armOut = 26f
            forearmBend = -22f
          }
          isCombatRoll -> {
            armPitch = -64f * rollCurve
            forearmBend = -84f * rollCurve
          }
          isSwimming -> {
            armPitch = -sin(legPhase) * 48f - 36f
            armOut = 22f
            forearmBend = -24f
          }
          attackMove == CombatMoveType.PUNCH_JAB && isRight -> {
            armPitch = -88f * strikeCurve
            forearmBend = -8f
          }
          attackMove == CombatMoveType.PUNCH_HOOK && !isRight -> {
            armPitch = -76f * strikeCurve
            armOut = 26f * strikeCurve
            forearmBend = -58f * strikeCurve
          }
          attackMove == CombatMoveType.PUNCH_UPPERCUT && isRight -> {
            armPitch = -96f * strikeCurve
            forearmBend = -68f * strikeCurve
          }
          else -> {
            armPitch = sin(legPhase) * 34f * strideAmp + breath * 1.4f * idleFactor
            forearmBend = -12f - 30f * strideAmp - forwardSwing * 24f * strideAmp
          }
        }

        // Aim or gun carry override on right arm (plus left support when aiming)
        if (equippedWeapon != WeaponType.FISTS && fallProgress < 0.1f && !isSkydiving && !isParachuting && !isCombatRoll) {
          val recoil = muzzleFlash * 10f
          if (isRight) {
            val carryPitch = -38f + sin(walkCycle) * 8f * strideAmp
            val carryBend = -54f
            val aimPitch = -84f + recoil
            val aimBend = -16f - recoil * 0.5f
            val aimBlend = aimNorm.coerceIn(0f, 1f)
            armPitch = carryPitch * (1f - aimBlend) + aimPitch * aimBlend
            forearmBend = carryBend * (1f - aimBlend) + aimBend * aimBlend
            armOut = 4f
          } else if (aimNorm > 0.1f) {
            val aimBlend = aimNorm.coerceIn(0f, 1f)
            armPitch = armPitch * (1f - aimBlend) + (-72f) * aimBlend
            forearmBend = forearmBend * (1f - aimBlend) + (-44f) * aimBlend
          }
        }

        if (sitProgress > 0.05f && !isRight && aimNorm < 0.1f) {
          armPitch = armPitch * (1f - sitProgress) + (-36f) * sitProgress
          forearmBend = forearmBend * (1f - sitProgress) + (-48f) * sitProgress
        }
        if (proneP > 0.05f) {
          val crawlSwing = sin(legPhase) * 18f * speedNorm.coerceIn(0f, 1f)
          val proneArmPitch = -114f + crawlSwing
          val proneForearm = -72f
          val proneOut = 14f
          armPitch = armPitch * (1f - proneP) + proneArmPitch * proneP
          forearmBend = forearmBend * (1f - proneP) + proneForearm * proneP
          armOut = armOut * (1f - proneP) + proneOut * proneP
        }

        return Triple(armPitch, armOut, forearmBend)
      }

      val (lArm, lOut, lForearm) = calcArm(walkCycle, isRight = false)
      val (rArm, rOut, rForearm) = calcArm(walkCycle + PI.toFloat(), isRight = true)

      return GlbCharacterPose(
        pelvisBounceY = bounceY * (1f - proneP),
        pelvisSwayX = pelvisSwayX * (1f - proneP * 0.6f),
        pelvisYawDeg = pelvisYawDeg * (1f - proneP),
        pelvisRollDeg = pelvisRollDeg * (1f - proneP),
        rootPitchDeg = rootPitchDeg,
        torsoYawDeg = torsoYawDeg * (1f - proneP),
        torsoLeanDeg = torsoLeanDeg * (1f - proneP) + (-14f * proneP),
        headPitchDeg = (sin(worldTimeSec * 1.4f) * 1.6f * idleFactor - (if (isSkydiving) 45f else 0f)) * (1f - proneP) + (-54f * proneP),
        headYawDeg = -torsoYawDeg * 0.45f * (1f - proneP),
        leftThighPitchDeg = lThigh,
        leftKneeBendDeg = lKnee,
        leftAnklePitchDeg = lAnkle,
        rightThighPitchDeg = rThigh,
        rightThighOutDeg = rThighOut,
        rightKneeBendDeg = rKnee,
        rightAnklePitchDeg = rAnkle,
        leftArmPitchDeg = lArm,
        leftArmOutDeg = lOut,
        leftForearmBendDeg = lForearm,
        rightArmPitchDeg = rArm,
        rightArmOutDeg = rOut,
        rightForearmBendDeg = rForearm,
      )
    }

    fun computePlayerTransform(
      outMatrix: FloatArray,
      x: Float,
      y: Float,
      z: Float,
      yawRad: Float,
      fallProgress: Float,
      sitProgress: Float,
      proneProgress: Float = 0f,
      landingReaction: LandingReactionType? = null,
      landingProgress: Float = 0f,
      hasSkeletalRig: Boolean = true,
      walkCycle: Float = 0f,
      speedNorm: Float = 0f,
      isSprinting: Boolean = false,
      isGrounded: Boolean = true,
    ) {
      val yawDeg = Math.toDegrees(yawRad.toDouble()).toFloat()
      val isCombatRoll = landingReaction == LandingReactionType.COMBAT_ROLL && landingProgress < 0.96f
      val landP = landingProgress.coerceIn(0f, 1f)
      val rollCurve = if (isCombatRoll) sin(landP * PI.toFloat()) else 0f
      val sitDropY = sitProgress * 0.36f * (1f - fallProgress)
      val proneDropY = proneProgress.coerceIn(0f, 1f) * 0.80f * (1f - fallProgress)
      val rollDropY = rollCurve * 0.28f
      val fallOffsetY = fallProgress * 0.16f
      val groundPlantDropY =
        if (hasSkeletalRig && isGrounded && fallProgress < 0.05f && sitProgress < 0.1f && proneProgress < 0.1f) {
          speedNorm.coerceIn(0f, 1f) * 0.036f
        } else {
          0f
        }
      val rigidBounceY =
        if (hasSkeletalRig || fallProgress > 0.1f || sitProgress > 0.1f || proneProgress > 0.1f) 0f
        else abs(sin(walkCycle)) * 0.028f * speedNorm.coerceIn(0f, 1.35f) * (if (isSprinting) 1.05f else 0.85f)

      Matrix.setIdentityM(outMatrix, 0)
      Matrix.translateM(outMatrix, 0, x, y + rigidBounceY + fallOffsetY - groundPlantDropY - sitDropY - proneDropY - rollDropY, z)
      Matrix.rotateM(outMatrix, 0, yawDeg, 0f, 1f, 0f)
      if (isCombatRoll) {
        Matrix.translateM(outMatrix, 0, 0f, 0.72f, 0f)
        Matrix.rotateM(outMatrix, 0, landP * 360f, 1f, 0f, 0f)
        Matrix.translateM(outMatrix, 0, 0f, -0.72f, 0f)
      }
      if (!hasSkeletalRig && fallProgress > 0.05f) {
        Matrix.rotateM(outMatrix, 0, -fallProgress * 86f, 1f, 0f, 0f)
      } else if (!hasSkeletalRig && proneProgress > 0.05f) {
        Matrix.translateM(outMatrix, 0, 0f, 0.22f, 0f)
        Matrix.rotateM(outMatrix, 0, proneProgress * 84f, 1f, 0f, 0f)
      }
    }

    fun preloadHeroWithFallback(
      context: Context?,
      targetHeightMeters: Float = TARGET_HERO_HEIGHT_METERS,
    ): PreloadedGlbData? {
      if (context == null) return null
      val cachedPrimary = File(File(context.filesDir, HERO_CACHE_DIR), HERO_CACHE_FILE)
      if (cachedPrimary.isFile && cachedPrimary.canRead()) {
        val bytes = runCatching { cachedPrimary.readBytes() }.getOrNull()
        if (bytes != null && isValidGlbHeader(bytes)) {
          val parsedPrimary =
            preloadFromBytes(
              context = context,
              bytes = bytes,
              sourceLabel = cachedPrimary.absolutePath,
              targetHeightMeters = targetHeightMeters,
              isPrimaryHeroAsset = true,
            )
          if (parsedPrimary != null) return parsedPrimary
        }
      }

      val bundledPrimary =
        preloadFromAssets(
          context = context,
          assetPath = PRIMARY_HERO_GLB_ASSET,
          targetHeightMeters = targetHeightMeters,
          isPrimaryHeroAsset = true,
        )
      if (bundledPrimary != null) return bundledPrimary

      return preloadFromAssets(
        context = context,
        assetPath = FALLBACK_HERO_GLB_ASSET,
        targetHeightMeters = targetHeightMeters,
        isPrimaryHeroAsset = false,
      )
    }

    fun startRemoteHeroGlbSync(
      context: Context?,
      targetHeightMeters: Float = TARGET_HERO_HEIGHT_METERS,
      onPreloadedReady: (PreloadedGlbData) -> Unit,
    ) {
      if (context == null) return
      val appCtx = context.applicationContext ?: context
      val cacheDir = File(appCtx.filesDir, HERO_CACHE_DIR).apply { mkdirs() }
      val cacheFile = File(cacheDir, HERO_CACHE_FILE)
      val worker =
        Thread(
          {
            val urls = listOf(PRIMARY_HERO_GLB_URL, PRIMARY_HERO_GLB_RAW_URL)
            for (url in urls) {
              val bytes = downloadBytesIfOk(url) ?: continue
              if (!isValidGlbHeader(bytes)) {
                Log.w(TAG, "Downloaded $url does not have valid glTF binary header")
                continue
              }
              val preloaded =
                preloadFromBytes(
                  context = appCtx,
                  bytes = bytes,
                  sourceLabel = "remote://$url",
                  targetHeightMeters = targetHeightMeters,
                  isPrimaryHeroAsset = true,
                )
              if (preloaded != null) {
                runCatching { cacheFile.writeBytes(bytes) }
                Log.i(
                  TAG,
                  "Synced primary hero GLB (${preloaded.parsed.totalTriangles} tris, anims=${preloaded.parsed.animations.map { it.name }}) from $url",
                )
                onPreloadedReady(preloaded)
                return@Thread
              }
            }
          },
          "ViceHeroGlbSync",
        )
      worker.isDaemon = true
      worker.start()
    }

    private fun isValidGlbHeader(bytes: ByteArray): Boolean =
      bytes.size >= 20 &&
        bytes[0] == 'g'.code.toByte() &&
        bytes[1] == 'l'.code.toByte() &&
        bytes[2] == 'T'.code.toByte() &&
        bytes[3] == 'F'.code.toByte()

    private fun downloadBytesIfOk(url: String): ByteArray? =
      runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
          connectTimeout = 6000
          readTimeout = 15000
          instanceFollowRedirects = true
          setRequestProperty("Accept", "model/gltf-binary,application/octet-stream,*/*")
        }
        try {
          val code = conn.responseCode
          if (code in 200..299) {
            conn.inputStream.use { it.readBytes() }
          } else {
            Log.i(TAG, "Remote hero GLB HTTP $code at $url; keeping fallback character active")
            null
          }
        } finally {
          conn.disconnect()
        }
      }.onFailure { err ->
        Log.i(TAG, "Remote hero GLB skipped (${err.javaClass.simpleName}); keeping fallback character active")
      }.getOrNull()

    fun preloadFromAssets(
      context: Context?,
      assetPath: String = "/cyberpunk_character.glb",
      targetHeightMeters: Float = 2.02f,
      isPrimaryHeroAsset: Boolean = assetPath.contains("assassins_run", ignoreCase = true),
    ): PreloadedGlbData? {
      if (context == null) return null
      val cleanName = assetPath.trimStart('/')
      val candidateAssetNames =
        listOf(cleanName, "assets/aistudio/$cleanName", "public/assets/aistudio/$cleanName", "public/$cleanName", "assets/$cleanName").distinct()

      var bytes: ByteArray? = null
      var sourceLabel = cleanName
      for (name in candidateAssetNames) {
        bytes =
          runCatching {
            context.assets.open(name).use { it.readBytes() }
          }.getOrNull()
        if (bytes != null) {
          sourceLabel = "asset://$name"
          break
        }
      }

      if (bytes == null) {
        val fileCandidates =
          listOf(
            File(context.filesDir, cleanName),
            File(context.filesDir, "public/$cleanName"),
            File(context.filesDir, "public/assets/aistudio/$cleanName"),
          )
        for (f in fileCandidates) {
          if (f.isFile && f.canRead()) {
            bytes = runCatching { f.readBytes() }.getOrNull()
            if (bytes != null) {
              sourceLabel = f.absolutePath
              break
            }
          }
        }
      }

      if (bytes == null) {
        Log.i(TAG, "GLB not found at $candidateAssetNames; using fallback hero character.")
        return null
      }

      return preloadFromBytes(
        context = context,
        bytes = bytes,
        sourceLabel = sourceLabel,
        targetHeightMeters = targetHeightMeters,
        isPrimaryHeroAsset = isPrimaryHeroAsset,
      )
    }

    fun preloadFromBytes(
      context: Context,
      bytes: ByteArray,
      sourceLabel: String,
      targetHeightMeters: Float = TARGET_HERO_HEIGHT_METERS,
      isPrimaryHeroAsset: Boolean = false,
    ): PreloadedGlbData? {
      return try {
        val parsed = GlbLoader.parseGlbBytes(bytes, targetHeightMeters = targetHeightMeters)
        val decodedBitmaps =
          parsed.images.map { img ->
            if (img.rawRgbaPixels != null) {
              null
            } else {
              val encoded = img.encodedBytes ?: return@map null
              val decoded = BitmapFactory.decodeByteArray(encoded, 0, encoded.size) ?: return@map null
              val pot = ensurePowerOfTwo(decoded, maxDim = 1024)
              if (pot !== decoded) decoded.recycle()
              pot
            }
          }
        val (fbxClips, missingPrimaryKeys) = loadLocalFbxClips(context)
        PreloadedGlbData(
          sourceLabel = sourceLabel,
          parsed = parsed,
          fbxClips = fbxClips,
          decodedBitmaps = decodedBitmaps,
          missingPrimaryKeys = missingPrimaryKeys,
          isPrimaryHeroAsset = isPrimaryHeroAsset,
        )
      } catch (t: Throwable) {
        Log.e(TAG, "Failed to preload GLB from $sourceLabel", t)
        null
      }
    }

    fun uploadPreloaded(preloaded: PreloadedGlbData, context: Context? = null): GlbGpuModel? {
      return try {
        val parsed = preloaded.parsed
        val isDynamic =
          parsed.rig.hasLocomotionRig ||
            parsed.animations.any { it.hasDynamicMotion && it.durationSec >= 0.15f }
        val texIds =
          IntArray(parsed.images.size) { idx ->
            uploadImageTexture(parsed.images[idx], preloaded.decodedBitmaps.getOrNull(idx))
          }
        val gpuParts =
          parsed.parts.map { part ->
            val texId = texIds.getOrElse(part.material.baseColorImageIndex) { 0 }
            GpuPart(
              mesh = Mesh(part.vertices, part.indices, isDynamic = isDynamic),
              material = part.material,
              textureId = texId,
            )
          }
        val clipMap = ConcurrentHashMap<FbxAnimKey, FbxAnimationClip>().apply {
          putAll(preloaded.fbxClips)
        }
        Log.i(
          TAG,
          "Uploaded ${preloaded.sourceLabel}: ${parsed.parts.size} parts, ${parsed.totalTriangles} tris, " +
            "rig=${parsed.rig.hasLocomotionRig}, rotated180Y=${parsed.rotated180Y}, " +
            "glbAnims=${parsed.animations.map { it.name }}, fbxClips=${clipMap.keys.map { it.key }}, " +
            "minY=${parsed.normalizedBounds.minY}, height=${"%.2f".format(parsed.normalizedBounds.height)}m",
        )
        val model =
          GlbGpuModel(
            gpuParts = gpuParts,
            textureIds = texIds,
            stats = parsed,
            fbxClips = clipMap,
            isPrimaryHeroAsset = preloaded.isPrimaryHeroAsset,
          )
        if (context != null && preloaded.missingPrimaryKeys.isNotEmpty()) {
          startRemoteFbxSync(context, model, preloaded.missingPrimaryKeys)
        }
        model
      } catch (t: Throwable) {
        Log.e(TAG, "Failed to upload preloaded GLB from ${preloaded.sourceLabel}", t)
        null
      }
    }

    fun tryLoadFromAssets(
      context: Context?,
      assetPath: String = "/cyberpunk_character.glb",
      targetHeightMeters: Float = 2.02f,
    ): GlbGpuModel? {
      val preloaded = preloadFromAssets(context, assetPath, targetHeightMeters) ?: return null
      return uploadPreloaded(preloaded, context = context)
    }

    private fun loadLocalFbxClips(context: Context): Pair<Map<FbxAnimKey, FbxAnimationClip>, Set<FbxAnimKey>> {
      val loaded = EnumMap<FbxAnimKey, FbxAnimationClip>(FbxAnimKey::class.java)
      val missingPrimary = linkedSetOf<FbxAnimKey>()
      val cacheDir = File(context.filesDir, "fbx_anim_cache")

      for (animKey in FbxAnimKey.entries) {
        var bytes: ByteArray? = null
        var source = ""
        var loadedPrimary = false

        // 1. Check primary filename in cache & bundled assets first
        val cachedPrimary = File(cacheDir, animKey.primaryFileName)
        if (cachedPrimary.isFile && cachedPrimary.canRead()) {
          bytes = runCatching { cachedPrimary.readBytes() }.getOrNull()
          if (bytes != null && bytes.size > 64) {
            source = cachedPrimary.absolutePath
            loadedPrimary = true
          }
        }

        if (bytes == null) {
          val primaryAssets =
            listOf(
              animKey.primaryFileName,
              "assets/aistudio/${animKey.primaryFileName}",
              "public/assets/aistudio/${animKey.primaryFileName}",
            )
          for (name in primaryAssets) {
            bytes = runCatching { context.assets.open(name).use { it.readBytes() } }.getOrNull()
            if (bytes != null) {
              source = "asset://$name"
              loadedPrimary = true
              break
            }
          }
        }

        // 2. Fallback filenames (e.g., Running (1).fbx for Fast Run.fbx until remote download succeeds)
        if (bytes == null) {
          val fallbackAssets =
            animKey.fallbackFileNames.flatMap { name ->
              listOf(name, "assets/aistudio/$name", "public/assets/aistudio/$name")
            }
          for (name in fallbackAssets) {
            bytes = runCatching { context.assets.open(name).use { it.readBytes() } }.getOrNull()
            if (bytes != null) {
              source = "asset://$name"
              break
            }
          }
        }

        if (bytes == null) {
          val fileFallbacks =
            (listOf(animKey.primaryFileName) + animKey.fallbackFileNames).flatMap { name ->
              listOf(
                File(context.filesDir, name),
                File(context.filesDir, "assets/aistudio/$name"),
                File(context.filesDir, "public/assets/aistudio/$name"),
              )
            }
          for (f in fileFallbacks) {
            if (f.isFile && f.canRead()) {
              bytes = runCatching { f.readBytes() }.getOrNull()
              if (bytes != null) {
                source = f.absolutePath
                if (f.name == animKey.primaryFileName) loadedPrimary = true
                break
              }
            }
          }
        }

        if (!loadedPrimary) {
          missingPrimary += animKey
        }

        if (bytes != null) {
          runCatching {
            FbxAnimLoader.parseFbxBytes(bytes, fallbackName = animKey.primaryFileName)
          }.onSuccess { clip ->
            loaded[animKey] = clip
            Log.i(
              TAG,
              "Loaded FBX clip [${animKey.key}] from $source: duration=${"%.2f".format(clip.durationSec)}s, bones=${clip.orderedBones.size}",
            )
          }.onFailure { err ->
            Log.e(TAG, "Failed to parse FBX clip [${animKey.key}] from $source", err)
          }
        } else {
          Log.i(TAG, "FBX clip [${animKey.key}] (${animKey.primaryFileName}) not yet bundled locally; will fetch from GitHub.")
        }
      }

      return loaded to missingPrimary
    }

    private fun startRemoteFbxSync(
      context: Context,
      model: GlbGpuModel,
      keysToFetch: Set<FbxAnimKey>,
    ) {
      val appCtx = context.applicationContext ?: context
      val cacheDir = File(appCtx.filesDir, "fbx_anim_cache").apply { mkdirs() }
      val worker =
        Thread(
          {
            for (animKey in keysToFetch) {
              runCatching {
                val conn = (URL(animKey.remoteUrl).openConnection() as HttpURLConnection).apply {
                  connectTimeout = 6000
                  readTimeout = 10000
                  instanceFollowRedirects = true
                  setRequestProperty("Accept", "application/octet-stream")
                }
                try {
                  val code = conn.responseCode
                  if (code in 200..299) {
                    val bytes = conn.inputStream.use { it.readBytes() }
                    if (bytes.size > 64) {
                      val clip = FbxAnimLoader.parseFbxBytes(bytes, fallbackName = animKey.primaryFileName)
                      if (clip.orderedBones.isNotEmpty()) {
                        File(cacheDir, animKey.primaryFileName).writeBytes(bytes)
                        model.registerDownloadedClip(animKey, clip)
                        Log.i(
                          TAG,
                          "Synced remote FBX [${animKey.key}] from GitHub: duration=${"%.2f".format(clip.durationSec)}s, bones=${clip.orderedBones.size}",
                        )
                      }
                    }
                  } else {
                    Log.w(TAG, "Remote FBX [${animKey.key}] HTTP $code (${animKey.remoteUrl})")
                  }
                } finally {
                  conn.disconnect()
                }
              }.onFailure { err ->
                Log.w(TAG, "Remote FBX [${animKey.key}] fetch skipped (${err.javaClass.simpleName})")
              }
            }
          },
          "ViceFbxAnimSync",
        )
      worker.isDaemon = true
      worker.start()
    }

    private fun uploadImageTexture(img: GlbImageData, preDecodedPot: Bitmap? = null): Int {
      val tex = IntArray(1)
      GLES20.glGenTextures(1, tex, 0)
      val texId = tex[0]
      if (texId == 0) return 0

      if (img.rawRgbaPixels != null && img.rawRgbaWidth > 0 && img.rawRgbaHeight > 0) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        val buf = ByteBuffer.allocateDirect(img.rawRgbaPixels.size).put(img.rawRgbaPixels)
        buf.position(0)
        GLES20.glTexImage2D(
          GLES20.GL_TEXTURE_2D,
          0,
          GLES20.GL_RGBA,
          img.rawRgbaWidth,
          img.rawRgbaHeight,
          0,
          GLES20.GL_RGBA,
          GLES20.GL_UNSIGNED_BYTE,
          buf,
        )
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        return texId
      }

      var ownsBitmap = false
      val potBitmap =
        if (preDecodedPot != null && !preDecodedPot.isRecycled) {
          preDecodedPot
        } else {
          val encoded = img.encodedBytes ?: run {
            GLES20.glDeleteTextures(1, tex, 0)
            return 0
          }
          val decoded = BitmapFactory.decodeByteArray(encoded, 0, encoded.size) ?: run {
            GLES20.glDeleteTextures(1, tex, 0)
            return 0
          }
          val scaled = ensurePowerOfTwo(decoded, maxDim = 1024)
          if (scaled !== decoded) decoded.recycle()
          ownsBitmap = true
          scaled
        }

      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
      GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
      GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
      GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
      GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
      GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, potBitmap, 0)
      GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)

      if (ownsBitmap || preDecodedPot != null) {
        potBitmap.recycle()
      }
      return texId
    }

    private fun ensurePowerOfTwo(src: Bitmap, maxDim: Int): Bitmap {
      val potW = nearestPow2(min(src.width, maxDim))
      val potH = nearestPow2(min(src.height, maxDim))
      return if (src.width == potW && src.height == potH) {
        src
      } else {
        Bitmap.createScaledBitmap(src, potW, potH, true)
      }
    }

    private fun nearestPow2(n: Int): Int {
      var p = 1
      while (p < n && p < 1024) p = p shl 1
      return p.coerceIn(1, 1024)
    }
  }
}

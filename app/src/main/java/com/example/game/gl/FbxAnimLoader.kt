package com.example.game.gl

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.Inflater
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// Developer toggle for the live jump-pose tuning panel.
const val DEV_JUMP: Boolean = true

// Additive per-bone rotation offsets (degrees) applied to Jump.fbx with w(t) = sin(pi * t / duration).
// q_new = q_original * offset, so the offset is 0 at takeoff/landing and full at the peak.
data class JumpBoneOffset(
  val x: Float = 0f,
  val y: Float = 0f,
  val z: Float = 0f,
)

data class JumpTweakParams(
  val leftArm: JumpBoneOffset = JumpBoneOffset(z = -35f),
  val rightArm: JumpBoneOffset = JumpBoneOffset(z = 35f),
  val leftForeArm: JumpBoneOffset = JumpBoneOffset(x = -20f),
  val rightForeArm: JumpBoneOffset = JumpBoneOffset(x = -20f),
  val leftUpLeg: JumpBoneOffset = JumpBoneOffset(x = 25f),
  val rightUpLeg: JumpBoneOffset = JumpBoneOffset(x = 25f),
  val leftLeg: JumpBoneOffset = JumpBoneOffset(x = 35f),
  val rightLeg: JumpBoneOffset = JumpBoneOffset(x = 35f),
) {
  fun offsetForBone(cleanLowerName: String): JumpBoneOffset? =
    when (cleanLowerName) {
      "leftarm" -> leftArm
      "rightarm" -> rightArm
      "leftforearm" -> leftForeArm
      "rightforearm" -> rightForeArm
      "leftupleg" -> leftUpLeg
      "rightupleg" -> rightUpLeg
      "leftleg" -> leftLeg
      "rightleg" -> rightLeg
      else -> null
    }

  fun formatJsObject(): String {
    fun fmt(v: Float): String {
      val rounded = kotlin.math.round(v * 10f) / 10f
      return if (rounded % 1f == 0f) rounded.toInt().toString() else rounded.toString()
    }
    return """JUMP_TWEAK = {
  LeftArm: {z: ${fmt(leftArm.z)}}, RightArm: {z: ${fmt(rightArm.z)}},
  LeftForeArm: {x: ${fmt(leftForeArm.x)}}, RightForeArm: {x: ${fmt(rightForeArm.x)}},
  LeftUpLeg: {x: ${fmt(leftUpLeg.x)}}, RightUpLeg: {x: ${fmt(rightUpLeg.x)}},
  LeftLeg: {x: ${fmt(leftLeg.x)}}, RightLeg: {x: ${fmt(rightLeg.x)}}
}"""
  }
}

val JUMP_TWEAK: JumpTweakParams = JumpTweakParams()

object JumpTweakStore {
  @Volatile
  var current: JumpTweakParams = JUMP_TWEAK
}

data class FbxKeyCurve(
  val timesSec: FloatArray,
  val valuesDeg: FloatArray,
) {
  fun sample(timeSec: Float, defaultDeg: Float): Float {
    if (timesSec.isEmpty() || valuesDeg.isEmpty()) return defaultDeg
    if (timesSec.size == 1 || timeSec <= timesSec[0]) return valuesDeg[0]
    val last = timesSec.lastIndex
    if (timeSec >= timesSec[last]) return valuesDeg[last]

    var lo = 0
    var hi = last
    while (lo + 1 < hi) {
      val mid = (lo + hi) ushr 1
      if (timesSec[mid] <= timeSec) lo = mid else hi = mid
    }
    val t0 = timesSec[lo]
    val t1 = timesSec[hi]
    val span = (t1 - t0).coerceAtLeast(1e-6f)
    val alpha = ((timeSec - t0) / span).coerceIn(0f, 1f)
    return valuesDeg[lo] + (valuesDeg[hi] - valuesDeg[lo]) * alpha
  }
}

data class FbxBoneTrack(
  val id: Long,
  val cleanName: String,
  var parentId: Long = -1L,
  val preRotationDeg: FloatArray = floatArrayOf(0f, 0f, 0f),
  val defaultLclRotationDeg: FloatArray = floatArrayOf(0f, 0f, 0f),
  val defaultLclTranslation: FloatArray = floatArrayOf(0f, 0f, 0f),
  var rotCurveX: FbxKeyCurve? = null,
  var rotCurveY: FbxKeyCurve? = null,
  var rotCurveZ: FbxKeyCurve? = null,
  var defaultCurveX: Float? = null,
  var defaultCurveY: Float? = null,
  var defaultCurveZ: Float? = null,
  var transCurveX: FbxKeyCurve? = null,
  var transCurveY: FbxKeyCurve? = null,
  var transCurveZ: FbxKeyCurve? = null,
  var defaultTransX: Float? = null,
  var defaultTransY: Float? = null,
  var defaultTransZ: Float? = null,
)

enum class FbxPoseMode {
  IDLE,
  RIFLE_IDLE,
  RUN,
  SHOOT,
  GAMEPLAY,
  SALUTE,
  JUMP,
  SWIM,
  CROUCH_IDLE,
  CROUCH_RUN,
  CROUCH_TO_PRONE,
  PRONE_TO_CROUCH,
}

/**
 * Full 3D character-space (+X left, +Y up, +Z forward) per-bone rotation delta sample extracted
 * directly from a Mixamo FBX clip without Euler-angle loss or robotic clamping.
 */
data class FbxDirectSkeletonSample(
  val localDeltaMats: Map<String, FloatArray>,
  val hipsDeltaY: Float = 0f,
  val hipsYawOffsetDeg: Float = 0f,
  val hipsRollOffsetDeg: Float = 0f,
  val preserveWeaponArms: Boolean = false,
  val weaponArmOverlayMats: Map<String, FloatArray>? = null,
)

data class FbxAnimationClip(
  val name: String,
  val durationSec: Float,
  val bones: Map<String, FbxBoneTrack>,
  val orderedBones: List<FbxBoneTrack>,
) {
  private val cachedRestWorld: Map<Long, FloatArray> by lazy {
    val map = HashMap<Long, FloatArray>(orderedBones.size * 2)
    val rotA = FloatArray(9)
    val rotB = FloatArray(9)
    val tmp9 = FloatArray(9)
    for (bone in orderedBones) {
      val pRest = map[bone.parentId] ?: IDENTITY_3X3
      eulerXyzToMat3(bone.preRotationDeg[0], bone.preRotationDeg[1], bone.preRotationDeg[2], rotA)
      eulerXyzToMat3(
        bone.defaultLclRotationDeg[0],
        bone.defaultLclRotationDeg[1],
        bone.defaultLclRotationDeg[2],
        rotB,
      )
      mulMat3(tmp9, rotA, rotB)
      val boneRest = FloatArray(9)
      mulMat3(boneRest, pRest, tmp9)
      map[bone.id] = boneRest
    }
    map
  }

  private val cachedRestWorldInv: Map<Long, FloatArray> by lazy {
    cachedRestWorld.mapValues { (_, m) -> transposeMat3(m) }
  }

  private val cachedPreRotMats: Map<Long, FloatArray> by lazy {
    val map = HashMap<Long, FloatArray>(orderedBones.size * 2)
    for (bone in orderedBones) {
      val m = FloatArray(9)
      eulerXyzToMat3(bone.preRotationDeg[0], bone.preRotationDeg[1], bone.preRotationDeg[2], m)
      map[bone.id] = m
    }
    map
  }

  private val cachedStandHipsY: Float by lazy {
    val hips = bones["hips"] ?: bones["pelvis"] ?: return@lazy 0f
    val raw = hips.transCurveY?.sample(0f, hips.defaultTransY ?: hips.defaultLclTranslation[1])
      ?: hips.defaultTransY ?: hips.defaultLclTranslation[1]
    normalizeFbxMeters(raw)
  }

  private fun normalizeFbxMeters(raw: Float): Float =
    if (abs(raw) > 10f) raw * 0.01f else raw

  private fun sampleHipsY(t: Float): Float {
    val hips = bones["hips"] ?: bones["pelvis"] ?: return 0f
    val raw = hips.transCurveY?.sample(t, hips.defaultTransY ?: hips.defaultLclTranslation[1])
      ?: hips.defaultTransY ?: hips.defaultLclTranslation[1]
    return normalizeFbxMeters(raw)
  }

  /**
   * Samples exact 3D per-bone rotation deltas (in character space +X left, +Y up, +Z forward)
   * directly from the FBX animation curves for faithful, non-robotic skeletal retargeting.
   */
  fun sampleDirectSkeleton(
    timeSec: Float,
    mode: FbxPoseMode,
    loop: Boolean = true,
    turnBankNorm: Float = 0f,
    preserveWeaponArms: Boolean = false,
  ): FbxDirectSkeletonSample {
    val dur = durationSec.coerceAtLeast(0.05f)
    val t =
      if (loop) ((timeSec % dur) + dur) % dur
      else timeSec.coerceIn(0f, dur)

    val restWorld = cachedRestWorld
    val restInv = cachedRestWorldInv
    val preMats = cachedPreRotMats
    val localDeltaMats = HashMap<String, FloatArray>(orderedBones.size * 2)
    val rotB = FloatArray(9)
    val animLocal = FloatArray(9)
    val worldAnimLocalOnly = FloatArray(9)

    val jumpBlendW =
      if (mode == FbxPoseMode.JUMP) sin(PI * (t / dur).coerceIn(0f, 1f)).toFloat().coerceIn(0f, 1f)
      else 0f
    val activeJumpTweak = if (jumpBlendW > 1e-4f) JumpTweakStore.current else null
    val qOrig = FloatArray(4)
    val qOff = FloatArray(4)
    val qNew = FloatArray(4)

    for (bone in orderedBones) {
      val pRest = restWorld[bone.parentId] ?: IDENTITY_3X3
      val rotA = preMats[bone.id] ?: IDENTITY_3X3
      val boneRestInv = restInv[bone.id] ?: IDENTITY_3X3

      val ax = bone.rotCurveX?.sample(t, bone.defaultCurveX ?: bone.defaultLclRotationDeg[0])
        ?: bone.defaultCurveX ?: bone.defaultLclRotationDeg[0]
      val ay = bone.rotCurveY?.sample(t, bone.defaultCurveY ?: bone.defaultLclRotationDeg[1])
        ?: bone.defaultCurveY ?: bone.defaultLclRotationDeg[1]
      val az = bone.rotCurveZ?.sample(t, bone.defaultCurveZ ?: bone.defaultLclRotationDeg[2])
        ?: bone.defaultCurveZ ?: bone.defaultLclRotationDeg[2]

      eulerXyzToMat3(ax, ay, az, rotB)

      val lowerName = bone.cleanName.lowercase()
      val boneOffset = activeJumpTweak?.offsetForBone(lowerName)
      if (boneOffset != null) {
        // Post-process jump clip with additive per-bone offset: q_new = q_original * offset(w)
        mat3ToQuat(rotB, qOrig)
        eulerXyzToQuat(
          boneOffset.x * jumpBlendW,
          boneOffset.y * jumpBlendW,
          boneOffset.z * jumpBlendW,
          qOff,
        )
        quatMul(qOrig, qOff, qNew)
        quatToMat3(qNew, rotB)
      }

      mulMat3(animLocal, rotA, rotB)
      mulMat3(worldAnimLocalOnly, pRest, animLocal)

      val localDeltaChar = FloatArray(9)
      mulMat3(localDeltaChar, worldAnimLocalOnly, boneRestInv)
      localDeltaMats[lowerName] = localDeltaChar
    }

    val clampedTurn = turnBankNorm.coerceIn(-1f, 1f)
    val hipsY = sampleHipsY(t)
    val rawDeltaY = hipsY - cachedStandHipsY
    val hipsDeltaY: Float
    val hipsRollOffsetDeg: Float
    when (mode) {
      FbxPoseMode.SWIM -> {
        // Align prone swimming hips on our 1.52m character so head (+10cm) & upper shoulders glide
        // cleanly at the -0.42m ocean waterline while chest, arms, and kicking legs slice through water.
        val subtleHeave = rawDeltaY.coerceIn(-0.045f, 0.045f)
        hipsDeltaY = -0.29f + subtleHeave
        hipsRollOffsetDeg = -clampedTurn * 14f
      }
      FbxPoseMode.JUMP -> {
        // Keep exact Mixamo Jump (1).fbx bone rotations unmodified (no artificial roll tilt);
        // keep only subtle downward crouch/landing dip while GameSimulation drives parabolic air height.
        hipsDeltaY =
          if (rawDeltaY < 0f) (rawDeltaY * 0.85f).coerceIn(-0.20f, 0f)
          else 0f
        hipsRollOffsetDeg = 0f
      }
      FbxPoseMode.IDLE -> {
        hipsDeltaY = 0f
        hipsRollOffsetDeg = 0f
        applyIdleLegNarrowing(localDeltaMats, IDLE_LEG_ADDUCTION_DEG)
      }
      FbxPoseMode.RIFLE_IDLE -> {
        // Exact unmodified Mixamo Rifle Idle.fbx pose (no narrowing, no clamping, no arm override)
        hipsDeltaY = 0f
        hipsRollOffsetDeg = 0f
      }
      FbxPoseMode.RUN -> {
        // Steady athletic hip drop keeps bent-knee running shoes planted cleanly on Y=0 with zero vertical bounce/shake.
        hipsDeltaY = -0.034f
        hipsRollOffsetDeg = -clampedTurn * 5f
      }
      FbxPoseMode.CROUCH_IDLE -> {
        // Anchor crouched stance squarely on Y=0 while preserving subtle Mixamo breathing/weight shift.
        hipsDeltaY = -0.24f + rawDeltaY.coerceIn(-0.04f, 0.04f)
        hipsRollOffsetDeg = 0f
      }
      FbxPoseMode.CROUCH_RUN -> {
        // Keep bent-knee crouched runner grounded with light turn banking.
        hipsDeltaY = -0.26f + rawDeltaY.coerceIn(-0.05f, 0.05f)
        hipsRollOffsetDeg = -clampedTurn * 6f
      }
      FbxPoseMode.CROUCH_TO_PRONE -> {
        // Starts at crouch height (-0.24m) and tracks downward FBX hip drop onto belly cleanly.
        hipsDeltaY = (-0.24f + rawDeltaY.coerceIn(-0.56f, 0.08f)).coerceIn(-0.72f, -0.14f)
        hipsRollOffsetDeg = 0f
      }
      FbxPoseMode.PRONE_TO_CROUCH -> {
        // Anchors end of clip (crouch) to -0.24m so rising from prone lands seamlessly in CROUCH_IDLE / CROUCH_RUN.
        val endHipsY = sampleHipsY(dur)
        val deltaFromCrouch = (hipsY - endHipsY).coerceIn(-0.56f, 0.08f)
        hipsDeltaY = (-0.24f + deltaFromCrouch).coerceIn(-0.72f, -0.14f)
        hipsRollOffsetDeg = 0f
      }
      else -> {
        hipsDeltaY = 0f
        hipsRollOffsetDeg = 0f
      }
    }

    return FbxDirectSkeletonSample(
      localDeltaMats = localDeltaMats,
      hipsDeltaY = hipsDeltaY,
      hipsYawOffsetDeg = 0f,
      hipsRollOffsetDeg = hipsRollOffsetDeg,
      preserveWeaponArms = preserveWeaponArms,
    )
  }
  fun hasCurveTracks(): Boolean =
    orderedBones.any {
      (it.rotCurveX?.timesSec?.isNotEmpty() == true) ||
        (it.rotCurveY?.timesSec?.isNotEmpty() == true) ||
        (it.rotCurveZ?.timesSec?.isNotEmpty() == true)
    }
  /**
   * Samples the Mixamo FBX animation clip at [timeSec] and retargets bone rotations into
   * character-root space (+Y up, +Z forward, +X left) matching [GlbCharacterPose].
   */
  fun sampleAsHumanPose(timeSec: Float, mode: FbxPoseMode = FbxPoseMode.RUN): GlbCharacterPose {
    val dur = durationSec.coerceAtLeast(0.05f)
    val t =
      if (mode == FbxPoseMode.JUMP) timeSec.coerceIn(0f, dur)
      else ((timeSec % dur) + dur) % dur

    val restWorld = HashMap<Long, FloatArray>(orderedBones.size * 2)
    val animWorld = HashMap<Long, FloatArray>(orderedBones.size * 2)
    val charDeltaMats = HashMap<String, FloatArray>(orderedBones.size * 2)
    val charDeltaEuler = HashMap<String, FloatArray>(orderedBones.size * 2)
    val rotA = FloatArray(9)
    val rotB = FloatArray(9)
    val tmp9 = FloatArray(9)

    for (bone in orderedBones) {
      val pRest = restWorld[bone.parentId] ?: IDENTITY_3X3
      val pAnim = animWorld[bone.parentId] ?: IDENTITY_3X3

      eulerXyzToMat3(bone.preRotationDeg[0], bone.preRotationDeg[1], bone.preRotationDeg[2], rotA)
      eulerXyzToMat3(
        bone.defaultLclRotationDeg[0],
        bone.defaultLclRotationDeg[1],
        bone.defaultLclRotationDeg[2],
        rotB,
      )
      mulMat3(tmp9, rotA, rotB)
      val boneRest = FloatArray(9)
      mulMat3(boneRest, pRest, tmp9)
      restWorld[bone.id] = boneRest

      val ax = bone.rotCurveX?.sample(t, bone.defaultCurveX ?: bone.defaultLclRotationDeg[0])
        ?: bone.defaultCurveX ?: bone.defaultLclRotationDeg[0]
      val ay = bone.rotCurveY?.sample(t, bone.defaultCurveY ?: bone.defaultLclRotationDeg[1])
        ?: bone.defaultCurveY ?: bone.defaultLclRotationDeg[1]
      val az = bone.rotCurveZ?.sample(t, bone.defaultCurveZ ?: bone.defaultLclRotationDeg[2])
        ?: bone.defaultCurveZ ?: bone.defaultLclRotationDeg[2]

      eulerXyzToMat3(ax, ay, az, rotB)
      val animLocal = FloatArray(9)
      mulMat3(animLocal, rotA, rotB)

      val fullAnim = FloatArray(9)
      mulMat3(fullAnim, pAnim, animLocal)
      animWorld[bone.id] = fullAnim

      val worldAnimLocalOnly = FloatArray(9)
      mulMat3(worldAnimLocalOnly, pRest, animLocal)

      val boneRestInv = transposeMat3(boneRest)
      val fullDeltaChar = FloatArray(9)
      mulMat3(fullDeltaChar, fullAnim, boneRestInv)
      val localDeltaChar = FloatArray(9)
      mulMat3(localDeltaChar, worldAnimLocalOnly, boneRestInv)

      val key = bone.cleanName.lowercase()
      charDeltaMats[key] = fullDeltaChar
      charDeltaEuler[key] = mat3ToEulerXyzDeg(localDeltaChar)
    }

    fun boneEuler(vararg names: String): FloatArray {
      for (n in names) {
        val hit = charDeltaEuler[n]
        if (hit != null) return hit
      }
      return ZERO_3
    }

    fun boneDir(vx: Float, vy: Float, vz: Float, vararg names: String): FloatArray? {
      for (n in names) {
        val m = charDeltaMats[n] ?: continue
        return floatArrayOf(
          m[0] * vx + m[3] * vy + m[6] * vz,
          m[1] * vx + m[4] * vy + m[7] * vz,
          m[2] * vx + m[5] * vy + m[8] * vz,
        )
      }
      return null
    }

    val radToDeg = 180f / PI.toFloat()

    fun downPitchDeg(dir: FloatArray?, fallbackDeg: Float): Float {
      if (dir == null) return fallbackDeg
      val dy = (-dir[1]).coerceAtLeast(1e-4f)
      return -atan2(dir[2], dy) * radToDeg
    }

    fun armPitchDeg(dir: FloatArray?, fallbackDeg: Float): Float {
      if (dir == null) return fallbackDeg
      val horiz = kotlin.math.sqrt(dir[1] * dir[1] + dir[0] * dir[0] * 0.25f).coerceAtLeast(1e-4f)
      return -atan2(dir[2], horiz) * radToDeg
    }

    fun jointFlexDeg(parentDir: FloatArray?, childDir: FloatArray?, fallbackDeg: Float): Float {
      if (parentDir == null || childDir == null) return fallbackDeg
      val dot = (parentDir[0] * childDir[0] + parentDir[1] * childDir[1] + parentDir[2] * childDir[2]).coerceIn(-1f, 1f)
      return kotlin.math.acos(dot) * radToDeg
    }

    val hips = boneEuler("hips", "pelvis")
    val spine1 = boneEuler("spine")
    val spine2 = boneEuler("spine1", "spine2")
    val neck = boneEuler("neck")
    val head = boneEuler("head")

    val lThigh = boneEuler("leftupleg", "leftthigh", "l_thigh", "l leg")
    val lKnee = boneEuler("leftleg", "leftknee", "leftshin", "l_calf", "l knee")
    val lFoot = boneEuler("leftfoot", "leftankle", "l_foot", "l foot")

    val rThigh = boneEuler("rightupleg", "rightthigh", "r_thigh", "r leg")
    val rKnee = boneEuler("rightleg", "rightknee", "rightshin", "r_calf", "r knee")
    val rFoot = boneEuler("rightfoot", "rightankle", "r_foot", "r foot")

    val lArm = boneEuler("leftarm", "leftupperarm", "l_upperarm", "l arm")
    val lFore = boneEuler("leftforearm", "leftlowerarm", "l_forearm", "l forearm")
    val rArm = boneEuler("rightarm", "rightupperarm", "r_upperarm", "r arm")
    val rFore = boneEuler("rightforearm", "rightlowerarm", "r_forearm", "r forearm")
    val lShoulder = boneEuler("leftshoulder", "leftclavicle", "l_clavicle", "l_shoulder")
    val rShoulder = boneEuler("rightshoulder", "rightclavicle", "r_clavicle", "r_shoulder")

    val lThighDir = boneDir(0f, -1f, 0f, "leftupleg", "leftthigh", "l_thigh", "l leg")
    val lShinDir = boneDir(0f, -1f, 0f, "leftleg", "leftknee", "leftshin", "l_calf", "l knee")
    val rThighDir = boneDir(0f, -1f, 0f, "rightupleg", "rightthigh", "r_thigh", "r leg")
    val rShinDir = boneDir(0f, -1f, 0f, "rightleg", "rightknee", "rightshin", "r_calf", "r knee")

    val lArmDir = boneDir(1f, 0f, 0f, "leftarm", "leftupperarm", "l_upperarm", "l arm")
    val lForeDir = boneDir(1f, 0f, 0f, "leftforearm", "leftlowerarm", "l_forearm", "l forearm")
    val rArmDir = boneDir(-1f, 0f, 0f, "rightarm", "rightupperarm", "r_upperarm", "r arm")
    val rForeDir = boneDir(-1f, 0f, 0f, "rightforearm", "rightlowerarm", "r_forearm", "r forearm")

    val lThighX: Float
    val rThighX: Float
    val lKneeX: Float
    val rKneeX: Float
    val lArmSwing: Float
    val rArmSwing: Float
    val lElbow: Float
    val rElbow: Float
    val lArmOut: Float
    val rArmOut: Float
    val torsoLean: Float
    val strideBounce: Float
    val pelvisSwayX: Float
    val pelvisYawDeg: Float
    val pelvisRollDeg: Float
    val torsoYawDeg: Float
    var neckPitchDeg = 0f
    val headPitchDeg: Float
    val headYawDeg: Float
    val lAnklePitch: Float
    val rAnklePitch: Float
    var runRootPitchOut = 0f
    var torsoRollOut = 0f
    var headRollOut = 0f
    var lArmYawOut = 0f
    var rArmYawOut = 0f
    var lForeYawOut = 0f
    var rForeYawOut = 0f
    var thighAdductOut = if (mode == FbxPoseMode.RUN) 3.4f else 1.5f
    var lShProtract = 0f
    var rShProtract = 0f
    var lShElevate = 0f
    var rShElevate = 0f
    var lShPitch = 0f
    var rShPitch = 0f
    var lPostDelt = 0f
    var rPostDelt = 0f

    val hipsDir = boneDir(0f, 1f, 0f, "hips", "pelvis")
    val hipForwardLeanDeg =
      if (hipsDir != null) (atan2(hipsDir[2], hipsDir[1].coerceAtLeast(1e-4f)) * radToDeg).coerceIn(-20f, 20f)
      else 0f

    when (mode) {
      FbxPoseMode.RUN -> {
        // Unified Free Fire video running posture: kamar/pelvis tilts 12.5° forward + spine curves 17.5° (~30° diagonal),
        // wide scissor legs with high rear heel-kick, fluid hip/shoulder counter-twist, and dynamic non-robotic elbows.
        val runRootPitch = 14.5f
        runRootPitchOut = runRootPitch
        val rawLT = downPitchDeg(lThighDir, lThigh[0])
        val rawRT = downPitchDeg(rThighDir, rThigh[0])
        lThighX = (rawLT - runRootPitch).coerceIn(-76f, 36f)
        rThighX = (rawRT - runRootPitch).coerceIn(-76f, 36f)
        lKneeX = jointFlexDeg(lThighDir, lShinDir, max(12f, lKnee[0] * 0.95f)).coerceIn(14f, 108f)
        rKneeX = jointFlexDeg(rThighDir, rShinDir, max(12f, rKnee[0] * 0.95f)).coerceIn(14f, 108f)
        torsoLean = 20.5f
        val rawLArm = armPitchDeg(lArmDir, lArm[0])
        val rawRArm = armPitchDeg(rArmDir, rArm[0])
        val armBias = -(runRootPitch + torsoLean) + 5.5f
        lArmSwing = (rawLArm * 0.86f + armBias).coerceIn(-68f, 18f)
        rArmSwing = (rawRArm * 0.86f + armBias).coerceIn(-68f, 18f)
        lElbow = (-jointFlexDeg(lArmDir, lForeDir, 76f).coerceIn(50f, 108f))
        rElbow = (-jointFlexDeg(rArmDir, rForeDir, 76f).coerceIn(50f, 108f))
        lArmOut = 7.0f
        rArmOut = 7.0f
        strideBounce = -0.014f
        pelvisSwayX = 0f
        pelvisYawDeg = 0f
        pelvisRollDeg = 0f
        torsoYawDeg = 0f
        neckPitchDeg = (2.4f + torsoLean * 0.06f).coerceIn(2.4f, 4.2f)
        headPitchDeg = (-(runRootPitch + torsoLean) * 0.80f - neckPitchDeg * 0.65f).coerceIn(-32f, -10f)
        headYawDeg = 0f
        val lPushOff = max(0f, lThighX + runRootPitch) * 0.42f
        val rPushOff = max(0f, rThighX + runRootPitch) * 0.42f
        lAnklePitch = (-lThighX * 0.22f - lKneeX * 0.24f + lPushOff + lFoot[0] * 0.22f).coerceIn(-22f, 34f)
        rAnklePitch = (-rThighX * 0.22f - rKneeX * 0.24f + rPushOff + rFoot[0] * 0.22f).coerceIn(-22f, 34f)

        // Calm shoulder girdle + posterior deltoid mass flex synced cleanly to arm swing without visible body shake
        val lArmDrive = (-(lArmSwing - armBias) / 40f).coerceIn(-1f, 1f)
        val rArmDrive = (-(rArmSwing - armBias) / 40f).coerceIn(-1f, 1f)
        lShProtract = (4.2f + lArmDrive * 4.5f - lShoulder[1] * 0.08f).coerceIn(-6.5f, 11.0f)
        rShProtract = (4.2f + rArmDrive * 4.5f + rShoulder[1] * 0.08f).coerceIn(-6.5f, 11.0f)
        lShElevate = (0.6f + lArmDrive * 0.9f).coerceIn(-1.8f, 2.5f)
        rShElevate = (0.6f + rArmDrive * 0.9f).coerceIn(-1.8f, 2.5f)
        lShPitch = (4.8f + lArmDrive * 1.2f).coerceIn(0f, 8.5f)
        rShPitch = (4.8f + rArmDrive * 1.2f).coerceIn(0f, 8.5f)
        lPostDelt = (-lArmDrive).coerceIn(-1f, 1f)
        rPostDelt = (-rArmDrive).coerceIn(-1f, 1f)
      }
      FbxPoseMode.SHOOT -> {
        lThighX = downPitchDeg(lThighDir, lThigh[0]).coerceIn(-75f, 75f)
        rThighX = downPitchDeg(rThighDir, rThigh[0]).coerceIn(-75f, 75f)
        lKneeX = jointFlexDeg(lThighDir, lShinDir, max(2f, lKnee[0])).coerceIn(0f, 125f)
        rKneeX = jointFlexDeg(rThighDir, rShinDir, max(2f, rKnee[0])).coerceIn(0f, 125f)
        val rawLArm = armPitchDeg(lArmDir, lArm[0] - lArm[1] * 0.35f)
        val rawRArm = armPitchDeg(rArmDir, rArm[0] + rArm[1] * 0.35f)
        lArmSwing = rawLArm.coerceIn(-115f, 45f)
        rArmSwing = (if (rawRArm > -25f) rawRArm - 52f else rawRArm).coerceIn(-115f, 45f)
        lElbow = (-jointFlexDeg(lArmDir, lForeDir, abs(lFore[1]) + 18f)).coerceIn(-115f, -8f)
        rElbow = (-jointFlexDeg(rArmDir, rForeDir, abs(rFore[1]) + 14f)).coerceIn(-115f, -8f)
        lArmOut = (6f + abs(lArm[2]) * 0.15f).coerceIn(2f, 24f)
        rArmOut = (4f + abs(rArm[2]) * 0.12f).coerceIn(2f, 20f)
        torsoLean = ((spine1[0] + spine2[0]) * 0.55f).coerceIn(-12f, 22f)
        strideBounce = (abs(sin((lThighX - rThighX) * (PI.toFloat() / 180f) * 0.5f)) * 0.025f).coerceIn(0f, 0.035f)
        pelvisSwayX = sin(hips[1] * (PI.toFloat() / 180f)) * 0.015f
        pelvisYawDeg = hips[1].coerceIn(-10f, 10f)
        pelvisRollDeg = hips[2].coerceIn(-4f, 4f)
        torsoYawDeg = (spine1[1] + spine2[1]).coerceIn(-16f, 16f)
        headPitchDeg = (neck[0] + head[0]).coerceIn(-12f, 12f)
        headYawDeg = (neck[1] + head[1]).coerceIn(-14f, 14f)
        lAnklePitch = lFoot[0].coerceIn(-24f, 24f)
        rAnklePitch = rFoot[0].coerceIn(-24f, 24f)
      }
      FbxPoseMode.IDLE,
      FbxPoseMode.RIFLE_IDLE,
      FbxPoseMode.GAMEPLAY -> {
        // Straight, upright standing posture without crouch or sideways hip tilt;
        // when playing Gunplay.fbx, preserve the directional two-handed/ready gunplay arm stance.
        val isGunplay = name.contains("gunplay", ignoreCase = true)
        lThighX = (lThigh[0] * 0.12f).coerceIn(-5f, 5f)
        rThighX = (rThigh[0] * 0.12f).coerceIn(-5f, 5f)
        lKneeX = max(2f, lKnee[0] * 0.15f).coerceIn(2f, 7f)
        rKneeX = max(2f, rKnee[0] * 0.15f).coerceIn(2f, 7f)
        if (isGunplay) {
          val rawLArm = armPitchDeg(lArmDir, lArm[0] - lArm[1] * 0.30f)
          val rawRArm = armPitchDeg(rArmDir, rArm[0] + rArm[1] * 0.30f)
          lArmSwing = rawLArm.coerceIn(-95f, 35f)
          rArmSwing = rawRArm.coerceIn(-95f, 35f)
          lElbow = (-jointFlexDeg(lArmDir, lForeDir, abs(lFore[1]) + 28f)).coerceIn(-110f, -18f)
          rElbow = (-jointFlexDeg(rArmDir, rForeDir, abs(rFore[1]) + 24f)).coerceIn(-110f, -18f)
          lArmOut = (5f + abs(lArm[2]) * 0.12f).coerceIn(3f, 20f)
          rArmOut = (4f + abs(rArm[2]) * 0.10f).coerceIn(3f, 18f)
        } else {
          lArmSwing = (lArm[0] * 0.12f).coerceIn(-8f, 6f)
          rArmSwing = (rArm[0] * 0.12f).coerceIn(-8f, 6f)
          lElbow = -12f
          rElbow = -12f
          lArmOut = 3f
          rArmOut = 3f
        }
        torsoLean = ((spine1[0] + spine2[0]) * 0.12f).coerceIn(-2f, 4f)
        strideBounce = 0f
        pelvisSwayX = 0f
        pelvisYawDeg = (hips[1] * 0.12f).coerceIn(-3f, 3f)
        pelvisRollDeg = 0f
        torsoYawDeg = ((spine1[1] + spine2[1]) * 0.12f).coerceIn(-4f, 4f)
        headPitchDeg = ((neck[0] + head[0]) * 0.12f).coerceIn(-5f, 5f)
        headYawDeg = ((neck[1] + head[1]) * 0.12f).coerceIn(-5f, 5f)
        lAnklePitch = (lFoot[0] * 0.2f).coerceIn(-8f, 8f)
        rAnklePitch = (rFoot[0] * 0.2f).coerceIn(-8f, 8f)
      }
      FbxPoseMode.SALUTE -> {
        // Upright proud military salute driven by Salute.fbx curves + clean right-arm brow salute clamp
        val rawRArmPitch = armPitchDeg(rArmDir, rArm[0] + rArm[1] * 0.35f)
        val rawRArmFlex = jointFlexDeg(rArmDir, rForeDir, 108f)
        val fbxWave = sin((t / dur) * PI.toFloat()).coerceIn(0f, 1f)
        val saluteEnvelope = (0.35f + 0.65f * fbxWave).coerceIn(0f, 1f)
        lThighX = (lThigh[0] * 0.08f).coerceIn(-4f, 4f)
        rThighX = (rThigh[0] * 0.08f).coerceIn(-4f, 4f)
        lKneeX = max(2f, lKnee[0] * 0.12f).coerceIn(2f, 6f)
        rKneeX = max(2f, rKnee[0] * 0.12f).coerceIn(2f, 6f)
        lArmSwing = (lArm[0] * 0.10f).coerceIn(-8f, 6f)
        rArmSwing = ((rawRArmPitch * 0.35f - 58f) * saluteEnvelope).coerceIn(-94f, -24f)
        lElbow = -14f
        rElbow = (-(rawRArmFlex.coerceIn(85f, 122f) * saluteEnvelope + 16f * (1f - saluteEnvelope))).coerceIn(-124f, -16f)
        lArmOut = 3.5f
        rArmOut = (28f * saluteEnvelope + 4f * (1f - saluteEnvelope)).coerceIn(4f, 36f)
        torsoLean = ((spine1[0] + spine2[0]) * 0.10f - 2.0f * saluteEnvelope).coerceIn(-6f, 4f)
        strideBounce = 0f
        pelvisSwayX = 0f
        pelvisYawDeg = (hips[1] * 0.10f).coerceIn(-4f, 4f)
        pelvisRollDeg = 0f
        torsoYawDeg = ((spine1[1] + spine2[1]) * 0.14f).coerceIn(-8f, 8f)
        headPitchDeg = ((neck[0] + head[0]) * 0.16f - 2.5f * saluteEnvelope).coerceIn(-8f, 6f)
        headYawDeg = ((neck[1] + head[1]) * 0.16f).coerceIn(-8f, 8f)
        lAnklePitch = (lFoot[0] * 0.15f).coerceIn(-6f, 6f)
        rAnklePitch = (rFoot[0] * 0.15f).coerceIn(-6f, 6f)
      }
      FbxPoseMode.JUMP -> {
        val rawHipsY = sampleHipsY(t) - cachedStandHipsY
        runRootPitchOut = hips[0].coerceIn(-16f, 38f)
        lThighX = (downPitchDeg(lThighDir, lThigh[0]) - runRootPitchOut * 0.85f).coerceIn(-118f, 55f)
        rThighX = (downPitchDeg(rThighDir, rThigh[0]) - runRootPitchOut * 0.85f).coerceIn(-118f, 55f)
        lKneeX = jointFlexDeg(lThighDir, lShinDir, max(6f, abs(lKnee[0]))).coerceIn(6f, 142f)
        rKneeX = jointFlexDeg(rThighDir, rShinDir, max(6f, abs(rKnee[0]))).coerceIn(6f, 142f)
        torsoLean = ((spine1[0] + spine2[0]) * 0.85f).coerceIn(-16f, 34f)
        torsoRollOut = ((spine1[2] + spine2[2]) * 0.75f).coerceIn(-16f, 16f)
        lArmSwing = armPitchDeg(lArmDir, lArm[0]).coerceIn(-145f, 75f)
        rArmSwing = armPitchDeg(rArmDir, rArm[0]).coerceIn(-145f, 75f)
        lArmOut = (if (lArmDir != null) (atan2(max(0f, lArmDir[0]), max(0.15f, -lArmDir[1])) * radToDeg) else 12f).coerceIn(4f, 78f)
        rArmOut = (if (rArmDir != null) (atan2(max(0f, -rArmDir[0]), max(0.15f, -rArmDir[1])) * radToDeg) else 12f).coerceIn(4f, 78f)
        lArmYawOut = lArm[1].coerceIn(-45f, 45f)
        rArmYawOut = rArm[1].coerceIn(-45f, 45f)
        lElbow = (-jointFlexDeg(lArmDir, lForeDir, abs(lFore[2])).coerceIn(6f, 120f))
        rElbow = (-jointFlexDeg(rArmDir, rForeDir, abs(rFore[2])).coerceIn(6f, 120f))
        strideBounce = if (rawHipsY < 0f) (rawHipsY * 0.85f).coerceIn(-0.20f, 0f) else (rawHipsY * 0.14f).coerceIn(0f, 0.045f)
        pelvisSwayX = 0f
        pelvisYawDeg = hips[1].coerceIn(-30f, 30f)
        pelvisRollDeg = hips[2].coerceIn(-14f, 14f)
        torsoYawDeg = (spine1[1] + spine2[1]).coerceIn(-22f, 22f)
        neckPitchDeg = neck[0].coerceIn(-18f, 24f)
        headPitchDeg = head[0].coerceIn(-48f, 20f)
        headYawDeg = (neck[1] + head[1]).coerceIn(-24f, 24f)
        headRollOut = (neck[2] + head[2]).coerceIn(-20f, 20f)
        lAnklePitch = lFoot[0].coerceIn(-34f, 36f)
        rAnklePitch = rFoot[0].coerceIn(-34f, 36f)
        thighAdductOut = 0.5f
      }
      FbxPoseMode.SWIM -> {
        val rawHipsY = sampleHipsY(t) - cachedStandHipsY
        val swimRootPitch =
          if (hipsDir != null) (atan2(hipsDir[2], hipsDir[1]) * radToDeg).coerceIn(58f, 88f)
          else hips[0].coerceIn(58f, 88f)
        runRootPitchOut = swimRootPitch
        // Express limb angles cleanly relative to the prone swimming body
        val lHipLoc = lThigh[0].coerceIn(-55f, 65f)
        val rHipLoc = rThigh[0].coerceIn(-55f, 65f)
        lThighX = lHipLoc
        rThighX = rHipLoc
        lKneeX = jointFlexDeg(lThighDir, lShinDir, abs(lKnee[0])).coerceIn(18f, 120f)
        rKneeX = jointFlexDeg(rThighDir, rShinDir, abs(rKnee[0])).coerceIn(18f, 120f)
        torsoLean = ((spine1[0] + spine2[0]) * 0.85f).coerceIn(-24f, 18f)
        torsoRollOut = ((spine1[2] + spine2[2]) * 0.85f).coerceIn(-18f, 18f)
        lArmSwing = (armPitchDeg(lArmDir, lArm[0]) - swimRootPitch * 0.9f).coerceIn(-168f, 48f)
        rArmSwing = (armPitchDeg(rArmDir, rArm[0]) - swimRootPitch * 0.9f).coerceIn(-168f, 48f)
        lArmOut = (if (lArmDir != null) (atan2(max(0f, lArmDir[0]), kotlin.math.hypot(lArmDir[1].toDouble(), lArmDir[2].toDouble()).toFloat().coerceAtLeast(0.15f)) * radToDeg) else 28f).coerceIn(8f, 82f)
        rArmOut = (if (rArmDir != null) (atan2(max(0f, -rArmDir[0]), kotlin.math.hypot(rArmDir[1].toDouble(), rArmDir[2].toDouble()).toFloat().coerceAtLeast(0.15f)) * radToDeg) else 28f).coerceIn(8f, 82f)
        lArmYawOut = lArm[1].coerceIn(-55f, 55f)
        rArmYawOut = rArm[1].coerceIn(-55f, 55f)
        lElbow = (-jointFlexDeg(lArmDir, lForeDir, abs(lFore[2])).coerceIn(12f, 120f))
        rElbow = (-jointFlexDeg(rArmDir, rForeDir, abs(rFore[2])).coerceIn(12f, 120f))
        lForeYawOut = lFore[1].coerceIn(-35f, 35f)
        rForeYawOut = rFore[1].coerceIn(-35f, 35f)
        strideBounce = -0.29f + rawHipsY.coerceIn(-0.045f, 0.045f)
        pelvisSwayX = 0f
        pelvisYawDeg = hips[1].coerceIn(-12f, 12f)
        pelvisRollDeg = hips[2].coerceIn(-16f, 16f)
        torsoYawDeg = (spine1[1] + spine2[1]).coerceIn(-18f, 18f)
        neckPitchDeg = (neck[0] - 10f).coerceIn(-32f, 10f)
        headPitchDeg = (head[0] - 18f).coerceIn(-42f, 12f)
        headYawDeg = (neck[1] + head[1]).coerceIn(-25f, 25f)
        headRollOut = (neck[2] + head[2]).coerceIn(-14f, 14f)
        lAnklePitch = (24f + lFoot[0] * 0.6f).coerceIn(-18f, 45f)
        rAnklePitch = (24f + rFoot[0] * 0.6f).coerceIn(-18f, 45f)
        thighAdductOut = -4f
      }
      FbxPoseMode.CROUCH_IDLE,
      FbxPoseMode.CROUCH_RUN,
      FbxPoseMode.CROUCH_TO_PRONE,
      FbxPoseMode.PRONE_TO_CROUCH -> {
        // Full 3D skeletal retargeting is driven by sampleDirectSkeleton() via activeDirectSample.
        val crouchBounce = if (mode == FbxPoseMode.CROUCH_TO_PRONE || mode == FbxPoseMode.PRONE_TO_CROUCH) -0.42f else -0.24f
        return GlbCharacterPose(pelvisBounceY = crouchBounce)
      }
    }

    val saluteBlend =
      if (mode == FbxPoseMode.SALUTE) sin((t / dur) * PI.toFloat()).coerceIn(0f, 1f) else 0f

    return GlbCharacterPose(
      pelvisBounceY = strideBounce,
      pelvisSwayX = pelvisSwayX,
      pelvisYawDeg = pelvisYawDeg,
      pelvisRollDeg = pelvisRollDeg,
      rootPitchDeg = runRootPitchOut,
      torsoYawDeg = torsoYawDeg,
      torsoLeanDeg = torsoLean,
      torsoRollDeg = torsoRollOut,
      neckPitchDeg = neckPitchDeg,
      headPitchDeg = headPitchDeg,
      headYawDeg = headYawDeg,
      headRollDeg = headRollOut,
      leftThighPitchDeg = lThighX,
      leftKneeBendDeg = lKneeX,
      leftAnklePitchDeg = lAnklePitch,
      rightThighPitchDeg = rThighX,
      thighAdductDeg = thighAdductOut,
      rightKneeBendDeg = rKneeX,
      rightAnklePitchDeg = rAnklePitch,
      leftShoulderProtractDeg = lShProtract,
      leftShoulderElevateDeg = lShElevate,
      leftShoulderPitchDeg = lShPitch,
      leftArmPitchDeg = lArmSwing,
      leftArmOutDeg = lArmOut,
      leftArmYawDeg = lArmYawOut,
      leftForearmBendDeg = lElbow,
      leftForearmYawDeg = lForeYawOut,
      rightShoulderProtractDeg = rShProtract,
      rightShoulderElevateDeg = rShElevate,
      rightShoulderPitchDeg = rShPitch,
      rightArmPitchDeg = rArmSwing,
      rightArmOutDeg = rArmOut,
      rightArmYawDeg = if (mode == FbxPoseMode.SALUTE) -22f * saluteBlend else rArmYawOut,
      rightForearmBendDeg = rElbow,
      rightForearmYawDeg = if (mode == FbxPoseMode.SALUTE) -34f * saluteBlend else rForeYawOut,
      leftPostDeltFlex = lPostDelt,
      rightPostDeltFlex = rPostDelt,
    )
  }

  companion object {
    private val ZERO_3 = floatArrayOf(0f, 0f, 0f)
    private val IDENTITY_3X3 = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)

    fun lerpPose(a: GlbCharacterPose, b: GlbCharacterPose, alpha: Float): GlbCharacterPose {
      val t = alpha.coerceIn(0f, 1f)
      if (t <= 0.001f) return a
      if (t >= 0.999f) return b
      fun mix(x: Float, y: Float) = x + (y - x) * t
      return GlbCharacterPose(
        pelvisBounceY = mix(a.pelvisBounceY, b.pelvisBounceY),
        pelvisSwayX = mix(a.pelvisSwayX, b.pelvisSwayX),
        pelvisSurgeZ = mix(a.pelvisSurgeZ, b.pelvisSurgeZ),
        pelvisYawDeg = mix(a.pelvisYawDeg, b.pelvisYawDeg),
        pelvisRollDeg = mix(a.pelvisRollDeg, b.pelvisRollDeg),
        rootPitchDeg = mix(a.rootPitchDeg, b.rootPitchDeg),
        torsoYawDeg = mix(a.torsoYawDeg, b.torsoYawDeg),
        torsoLeanDeg = mix(a.torsoLeanDeg, b.torsoLeanDeg),
        torsoRollDeg = mix(a.torsoRollDeg, b.torsoRollDeg),
        neckPitchDeg = mix(a.neckPitchDeg, b.neckPitchDeg),
        headPitchDeg = mix(a.headPitchDeg, b.headPitchDeg),
        headYawDeg = mix(a.headYawDeg, b.headYawDeg),
        headRollDeg = mix(a.headRollDeg, b.headRollDeg),
        leftThighPitchDeg = mix(a.leftThighPitchDeg, b.leftThighPitchDeg),
        leftKneeBendDeg = mix(a.leftKneeBendDeg, b.leftKneeBendDeg),
        leftAnklePitchDeg = mix(a.leftAnklePitchDeg, b.leftAnklePitchDeg),
        rightThighPitchDeg = mix(a.rightThighPitchDeg, b.rightThighPitchDeg),
        rightThighOutDeg = mix(a.rightThighOutDeg, b.rightThighOutDeg),
        thighAdductDeg = mix(a.thighAdductDeg, b.thighAdductDeg),
        rightKneeBendDeg = mix(a.rightKneeBendDeg, b.rightKneeBendDeg),
        rightAnklePitchDeg = mix(a.rightAnklePitchDeg, b.rightAnklePitchDeg),
        leftShoulderProtractDeg = mix(a.leftShoulderProtractDeg, b.leftShoulderProtractDeg),
        leftShoulderElevateDeg = mix(a.leftShoulderElevateDeg, b.leftShoulderElevateDeg),
        leftShoulderPitchDeg = mix(a.leftShoulderPitchDeg, b.leftShoulderPitchDeg),
        leftArmPitchDeg = mix(a.leftArmPitchDeg, b.leftArmPitchDeg),
        leftArmOutDeg = mix(a.leftArmOutDeg, b.leftArmOutDeg),
        leftArmYawDeg = mix(a.leftArmYawDeg, b.leftArmYawDeg),
        leftForearmBendDeg = mix(a.leftForearmBendDeg, b.leftForearmBendDeg),
        leftForearmYawDeg = mix(a.leftForearmYawDeg, b.leftForearmYawDeg),
        rightShoulderProtractDeg = mix(a.rightShoulderProtractDeg, b.rightShoulderProtractDeg),
        rightShoulderElevateDeg = mix(a.rightShoulderElevateDeg, b.rightShoulderElevateDeg),
        rightShoulderPitchDeg = mix(a.rightShoulderPitchDeg, b.rightShoulderPitchDeg),
        rightArmPitchDeg = mix(a.rightArmPitchDeg, b.rightArmPitchDeg),
        rightArmOutDeg = mix(a.rightArmOutDeg, b.rightArmOutDeg),
        rightArmYawDeg = mix(a.rightArmYawDeg, b.rightArmYawDeg),
        rightForearmBendDeg = mix(a.rightForearmBendDeg, b.rightForearmBendDeg),
        rightForearmYawDeg = mix(a.rightForearmYawDeg, b.rightForearmYawDeg),
        leftPostDeltFlex = mix(a.leftPostDeltFlex, b.leftPostDeltFlex),
        rightPostDeltFlex = mix(a.rightPostDeltFlex, b.rightPostDeltFlex),
        handGripCurlNorm = mix(a.handGripCurlNorm, b.handGripCurlNorm),
      )
    }

    private fun eulerXyzToMat3(rxDeg: Float, ryDeg: Float, rzDeg: Float, out: FloatArray) {
      val rad = PI.toFloat() / 180f
      val x = rxDeg * rad; val y = ryDeg * rad; val z = rzDeg * rad
      val cx = cos(x); val sx = sin(x)
      val cy = cos(y); val sy = sin(y)
      val cz = cos(z); val sz = sin(z)
      // Rz * Ry * Rx (FBX standard XYZ intrinsic / ZYX extrinsic column-major)
      out[0] = cy * cz
      out[1] = cy * sz
      out[2] = -sy
      out[3] = sx * sy * cz - cx * sz
      out[4] = sx * sy * sz + cx * cz
      out[5] = sx * cy
      out[6] = cx * sy * cz + sx * sz
      out[7] = cx * sy * sz - sx * cz
      out[8] = cx * cy
    }

    private const val IDLE_LEG_ADDUCTION_DEG = 8.0f

    private fun applyIdleLegNarrowing(
      deltas: MutableMap<String, FloatArray>,
      adductDeg: Float,
    ) {
      if (abs(adductDeg) < 0.01f) return
      val rotLeftIn = FloatArray(9)
      val rotRightIn = FloatArray(9)
      eulerXyzToMat3(0f, 0f, -adductDeg, rotLeftIn)
      eulerXyzToMat3(0f, 0f, adductDeg, rotRightIn)

      fun preMul(keys: Array<String>, rot: FloatArray) {
        for (k in keys) {
          val d = deltas[k] ?: continue
          val out = FloatArray(9)
          mulMat3(out, rot, d)
          deltas[k] = out
        }
      }
      // Pull left (+X) and right (-X) thighs gently inward, then counter-level feet so soles rest flat
      preMul(arrayOf("leftupleg", "leftthigh", "l_thigh", "l leg"), rotLeftIn)
      preMul(arrayOf("rightupleg", "rightthigh", "r_thigh", "r leg"), rotRightIn)
      preMul(arrayOf("leftfoot", "leftankle", "l_foot", "l foot"), rotRightIn)
      preMul(arrayOf("rightfoot", "rightankle", "r_foot", "r foot"), rotLeftIn)
    }

    private fun eulerXyzToQuat(rxDeg: Float, ryDeg: Float, rzDeg: Float, out: FloatArray) {
      val halfRad = (PI.toFloat() / 360f)
      val hx = rxDeg * halfRad
      val hy = ryDeg * halfRad
      val hz = rzDeg * halfRad
      val cx = cos(hx); val sx = sin(hx)
      val cy = cos(hy); val sy = sin(hy)
      val cz = cos(hz); val sz = sin(hz)
      // Matches R = Rz * Ry * Rx column-major convention used in eulerXyzToMat3
      val qx = sx * cy * cz - cx * sy * sz
      val qy = cx * sy * cz + sx * cy * sz
      val qz = cx * cy * sz - sx * sy * cz
      val qw = cx * cy * cz + sx * sy * sz
      val invLen = 1f / sqrt(qx * qx + qy * qy + qz * qz + qw * qw).coerceAtLeast(1e-8f)
      out[0] = qx * invLen
      out[1] = qy * invLen
      out[2] = qz * invLen
      out[3] = qw * invLen
    }

    private fun mat3ToQuat(m: FloatArray, out: FloatArray) {
      val m00 = m[0]; val m10 = m[1]; val m20 = m[2]
      val m01 = m[3]; val m11 = m[4]; val m21 = m[5]
      val m02 = m[6]; val m12 = m[7]; val m22 = m[8]
      val trace = m00 + m11 + m22
      val x: Float; val y: Float; val z: Float; val w: Float
      if (trace > 0f) {
        val s = sqrt(trace + 1f) * 2f
        w = 0.25f * s
        x = (m21 - m12) / s
        y = (m02 - m20) / s
        z = (m10 - m01) / s
      } else if (m00 > m11 && m00 > m22) {
        val s = sqrt(1f + m00 - m11 - m22) * 2f
        w = (m21 - m12) / s
        x = 0.25f * s
        y = (m01 + m10) / s
        z = (m02 + m20) / s
      } else if (m11 > m22) {
        val s = sqrt(1f + m11 - m00 - m22) * 2f
        w = (m02 - m20) / s
        x = (m01 + m10) / s
        y = 0.25f * s
        z = (m12 + m21) / s
      } else {
        val s = sqrt(1f + m22 - m00 - m11) * 2f
        w = (m10 - m01) / s
        x = (m02 + m20) / s
        y = (m12 + m21) / s
        z = 0.25f * s
      }
      val invLen = 1f / sqrt(x * x + y * y + z * z + w * w).coerceAtLeast(1e-8f)
      out[0] = x * invLen
      out[1] = y * invLen
      out[2] = z * invLen
      out[3] = w * invLen
    }

    private fun quatMul(a: FloatArray, b: FloatArray, out: FloatArray) {
      val ax = a[0]; val ay = a[1]; val az = a[2]; val aw = a[3]
      val bx = b[0]; val by = b[1]; val bz = b[2]; val bw = b[3]
      out[0] = aw * bx + ax * bw + ay * bz - az * by
      out[1] = aw * by - ax * bz + ay * bw + az * bx
      out[2] = aw * bz + ax * by - ay * bx + az * bw
      out[3] = aw * bw - ax * bx - ay * by - az * bz
    }

    private fun quatToMat3(q: FloatArray, out: FloatArray) {
      val x = q[0]; val y = q[1]; val z = q[2]; val w = q[3]
      val xx = x * x; val yy = y * y; val zz = z * z
      val xy = x * y; val xz = x * z; val yz = y * z
      val wx = w * x; val wy = w * y; val wz = w * z
      out[0] = 1f - 2f * (yy + zz)
      out[1] = 2f * (xy + wz)
      out[2] = 2f * (xz - wy)
      out[3] = 2f * (xy - wz)
      out[4] = 1f - 2f * (xx + zz)
      out[5] = 2f * (yz + wx)
      out[6] = 2f * (xz + wy)
      out[7] = 2f * (yz - wx)
      out[8] = 1f - 2f * (xx + yy)
    }

    private fun mulMat3(dst: FloatArray, a: FloatArray, b: FloatArray) {
      for (c in 0 until 3) {
        val c3 = c * 3
        val b0 = b[c3]; val b1 = b[c3 + 1]; val b2 = b[c3 + 2]
        dst[c3] = a[0] * b0 + a[3] * b1 + a[6] * b2
        dst[c3 + 1] = a[1] * b0 + a[4] * b1 + a[7] * b2
        dst[c3 + 2] = a[2] * b0 + a[5] * b1 + a[8] * b2
      }
    }

    private fun transposeMat3(m: FloatArray): FloatArray =
      floatArrayOf(
        m[0], m[3], m[6],
        m[1], m[4], m[7],
        m[2], m[5], m[8],
      )

    private fun mat3ToEulerXyzDeg(m: FloatArray): FloatArray {
      val sy = (-m[2]).coerceIn(-1f, 1f)
      val y = asin(sy)
      val x: Float
      val z: Float
      if (abs(m[2]) < 0.9999f) {
        x = atan2(m[5], m[8])
        z = atan2(m[1], m[0])
      } else {
        x = atan2(-m[7], m[4])
        z = 0f
      }
      val radToDeg = 180f / PI.toFloat()
      return floatArrayOf(x * radToDeg, y * radToDeg, z * radToDeg)
    }
  }
}

/**
 * Pure-Kotlin Kaydara FBX Binary (v7.1–v7.7) animation clip extractor.
 * Parses bone Models, AnimationCurveNodes, AnimationCurves (including zlib-compressed arrays),
 * and Connections, strips Mixamo prefixes ("mixamorig:" / "mixamorig"), and produces a retargeted
 * [FbxAnimationClip] without modifying any scene meshes or geometry.
 */
object FbxAnimLoader {
  private const val FBX_MAGIC_PREFIX = "Kaydara FBX Binary  "
  private const val KTIME_TICKS_PER_SEC = 46186158000.0

  private class CurveNodeInfo(
    val id: Long,
    var defX: Float? = null,
    var defY: Float? = null,
    var defZ: Float? = null,
  )

  private class Connection(
    val type: String,
    val srcId: Long,
    val dstId: Long,
    val propName: String,
  )

  fun stripMixamoPrefix(rawName: String): String {
    var clean = rawName.substringBefore('\u0000')
    clean = clean.substringAfterLast("::")
    clean = clean.replace(MIXAMO_PREFIX_REGEX, "")
    return clean.trim()
  }

  /** Strips trailing Blender/GLB numeric node suffixes like "_66", "_55", or ".001" while preserving anatomical digits like "Spine1" or "LeftHandThumb1". */
  fun stripNumericBoneSuffix(cleanName: String): String {
    return cleanName.replace(NUMERIC_BONE_SUFFIX_REGEX, "").trim()
  }

  fun normalizeBoneBaseName(rawName: String): String {
    return stripNumericBoneSuffix(stripMixamoPrefix(rawName))
  }

  /**
   * Builds a map from normalized base bone name (e.g. "Hips", "Spine1", "LeftHandThumb1")
   * to the real GLB bone node name (e.g. "Hips_66", "Spine1_54", "LeftHandThumb1_8").
   */
  fun buildBaseToRealBoneMap(glbBoneNames: Array<String>): Map<String, String> {
    val map = LinkedHashMap<String, String>(glbBoneNames.size * 2)
    for (rawName in glbBoneNames) {
      if (rawName.isBlank()) continue
      val base = normalizeBoneBaseName(rawName)
      if (base.isNotEmpty() && !map.containsKey(base)) {
        map[base] = rawName
      }
    }
    return map
  }

  /**
   * Strips "mixamorig:" / "mixamorig" from an FBX bone/track name and resolves it to the matching
   * real GLB bone name from [baseToRealBoneMap].
   */
  fun retargetTrackName(fbxTrackName: String, baseToRealBoneMap: Map<String, String>): String {
    val base = normalizeBoneBaseName(fbxTrackName)
    return baseToRealBoneMap[base]
      ?: baseToRealBoneMap.entries.firstOrNull { it.key.equals(base, ignoreCase = true) }?.value
      ?: base
  }

  private val MIXAMO_PREFIX_REGEX = Regex("mixamorig[:_]?", RegexOption.IGNORE_CASE)
  private val NUMERIC_BONE_SUFFIX_REGEX = Regex("(?:_[0-9]+|\\.[0-9]+)$")

  fun parseFbxBytes(bytes: ByteArray, fallbackName: String = "Running"): FbxAnimationClip {
    require(bytes.size >= 27) { "FBX file too small (${bytes.size} bytes)" }
    val magic = String(bytes, 0, 20, Charsets.US_ASCII)
    require(magic == FBX_MAGIC_PREFIX) { "Expected Binary FBX header (got '$magic')" }

    val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    val version = bb.getInt(23)
    val is64Bit = version >= 7500
    val sentinelBytes = if (is64Bit) 25 else 13

    val bonesById = LinkedHashMap<Long, FbxBoneTrack>()
    val curveNodesById = LinkedHashMap<Long, CurveNodeInfo>()
    val curvesById = LinkedHashMap<Long, FbxKeyCurve>()
    val connections = ArrayList<Connection>()
    val animationLayerIds = HashSet<Long>()
    val stackLocalStopSec = HashMap<Long, Float>()

    fun readHeader(pos: Int): Triple<Long, Long, Int> {
      return if (is64Bit) {
        val endOffset = bb.getLong(pos)
        val numProps = bb.getLong(pos + 8)
        // propListLen at pos + 16 (8 bytes)
        val nameLen = bb.get(pos + 24).toInt() and 0xFF
        Triple(endOffset, numProps, nameLen)
      } else {
        val endOffset = bb.getInt(pos).toLong() and 0xFFFFFFFFL
        val numProps = bb.getInt(pos + 4).toLong() and 0xFFFFFFFFL
        val nameLen = bb.get(pos + 12).toInt() and 0xFF
        Triple(endOffset, numProps, nameLen)
      }
    }

    val headerSize = if (is64Bit) 25 else 13

    fun readPropListEnd(pos: Int): Long {
      return if (is64Bit) bb.getLong(pos + 16) else (bb.getInt(pos + 8).toLong() and 0xFFFFFFFFL)
    }

    fun isZeroSentinel(pos: Int): Boolean {
      if (pos + sentinelBytes > bytes.size) return true
      for (k in 0 until sentinelBytes) {
        if (bytes[pos + k] != 0.toByte()) return false
      }
      return true
    }

    class PropCursor(var offset: Int)

    fun readProperty(cur: PropCursor): Any? {
      if (cur.offset >= bytes.size) return null
      val typeCode = bytes[cur.offset++].toInt().toChar()
      return when (typeCode) {
        'Y' -> bb.getShort(cur.offset).also { cur.offset += 2 }
        'C' -> (bytes[cur.offset++] != 0.toByte())
        'I' -> bb.getInt(cur.offset).also { cur.offset += 4 }
        'F' -> bb.getFloat(cur.offset).also { cur.offset += 4 }
        'D' -> bb.getDouble(cur.offset).also { cur.offset += 8 }
        'L' -> bb.getLong(cur.offset).also { cur.offset += 8 }
        'S', 'R' -> {
          val len = bb.getInt(cur.offset)
          cur.offset += 4
          val safeLen = len.coerceIn(0, bytes.size - cur.offset)
          val result =
            if (typeCode == 'S') String(bytes, cur.offset, safeLen, Charsets.UTF_8)
            else bytes.copyOfRange(cur.offset, cur.offset + safeLen)
          cur.offset += safeLen
          result
        }
        'f', 'd', 'l', 'i', 'b' -> {
          val arrayLen = bb.getInt(cur.offset)
          val encoding = bb.getInt(cur.offset + 4)
          val compLen = bb.getInt(cur.offset + 8)
          cur.offset += 12
          val safeCompLen = compLen.coerceIn(0, bytes.size - cur.offset)
          val rawPayload =
            if (encoding == 1) {
              inflateZlib(bytes, cur.offset, safeCompLen, arrayLen * elemByteSize(typeCode))
            } else {
              bytes.copyOfRange(cur.offset, cur.offset + safeCompLen)
            }
          cur.offset += safeCompLen
          decodeTypedArray(typeCode, arrayLen, rawPayload)
        }
        else -> null
      }
    }

    fun readAllProps(start: Int, count: Int): List<Any?> {
      val list = ArrayList<Any?>(count)
      val cur = PropCursor(start)
      repeat(count) {
        list.add(readProperty(cur))
      }
      return list
    }

    fun walkNodes(startPos: Int, endLimit: Int, section: String, parentObjectId: Long, parentType: String) {
      var pos = startPos
      while (pos + headerSize <= endLimit) {
        if (isZeroSentinel(pos)) break
        val (endOffsetLong, numPropsLong, nameLen) = readHeader(pos)
        val endOffset = endOffsetLong.toInt()
        if (endOffset <= pos || endOffset > bytes.size) break
        val propListLen = readPropListEnd(pos).toInt()
        val nameStart = pos + headerSize
        val propsStart = nameStart + nameLen
        val childrenStart = propsStart + propListLen
        val nodeName = String(bytes, nameStart, nameLen.coerceAtMost(bytes.size - nameStart), Charsets.UTF_8)
        val props = readAllProps(propsStart, numPropsLong.toInt().coerceIn(0, 64))

        when (section) {
          "" -> {
            if (nodeName == "Objects" || nodeName == "Connections") {
              walkNodes(childrenStart, endOffset, nodeName, -1L, "")
            }
          }
          "Objects" -> {
            val id = (props.getOrNull(0) as? Number)?.toLong() ?: -1L
            val rawObjName = props.getOrNull(1) as? String ?: ""
            when (nodeName) {
              "Model" -> {
                val bone = FbxBoneTrack(id = id, cleanName = stripMixamoPrefix(rawObjName))
                bonesById[id] = bone
                walkNodes(childrenStart, endOffset, "ObjectChildren", id, "Model")
              }
              "AnimationCurveNode" -> {
                val cn = CurveNodeInfo(id = id)
                curveNodesById[id] = cn
                walkNodes(childrenStart, endOffset, "ObjectChildren", id, "AnimationCurveNode")
              }
              "AnimationCurve" -> {
                var keyTimes: LongArray? = null
                var keyValues: FloatArray? = null
                var cPos = childrenStart
                while (cPos + headerSize <= endOffset && !isZeroSentinel(cPos)) {
                  val (cEndL, cNumP, cNameLen) = readHeader(cPos)
                  val cEnd = cEndL.toInt()
                  if (cEnd <= cPos || cEnd > endOffset) break
                  val cName = String(bytes, cPos + headerSize, cNameLen, Charsets.UTF_8)
                  val cProps = readAllProps(cPos + headerSize + cNameLen, cNumP.toInt().coerceIn(0, 8))
                  when (cName) {
                    "KeyTime" -> keyTimes = cProps.firstOrNull() as? LongArray
                    "KeyValueFloat" -> keyValues = cProps.firstOrNull() as? FloatArray
                  }
                  cPos = cEnd
                }
                if (keyTimes != null && keyValues != null && keyTimes.isNotEmpty() && keyValues.isNotEmpty()) {
                  val n = min(keyTimes.size, keyValues.size)
                  val timesSec = FloatArray(n) { i -> (keyTimes[i].toDouble() / KTIME_TICKS_PER_SEC).toFloat() }
                  val vals = if (keyValues.size == n) keyValues else keyValues.copyOf(n)
                  curvesById[id] = FbxKeyCurve(timesSec, vals)
                }
              }
              "AnimationStack" -> {
                stackLocalStopSec.putIfAbsent(id, 0f)
                walkNodes(childrenStart, endOffset, "ObjectChildren", id, "AnimationStack")
              }
              "AnimationLayer" -> {
                animationLayerIds.add(id)
              }
            }
          }
          "ObjectChildren" -> {
            if (nodeName == "Properties70" || nodeName == "Properties60") {
              walkNodes(childrenStart, endOffset, "Props", parentObjectId, parentType)
            }
          }
          "Props" -> {
            if (nodeName == "P" && props.size >= 5) {
              val pName = props[0] as? String ?: ""
              when (parentType) {
                "Model" -> {
                  val bone = bonesById[parentObjectId]
                  if (bone != null) {
                    val x = (props.getOrNull(4) as? Number)?.toFloat() ?: 0f
                    val y = (props.getOrNull(5) as? Number)?.toFloat() ?: 0f
                    val z = (props.getOrNull(6) as? Number)?.toFloat() ?: 0f
                    if (pName == "PreRotation") {
                      bone.preRotationDeg[0] = x; bone.preRotationDeg[1] = y; bone.preRotationDeg[2] = z
                    } else if (pName == "Lcl Rotation") {
                      bone.defaultLclRotationDeg[0] = x; bone.defaultLclRotationDeg[1] = y; bone.defaultLclRotationDeg[2] = z
                    } else if (pName == "Lcl Translation") {
                      bone.defaultLclTranslation[0] = x; bone.defaultLclTranslation[1] = y; bone.defaultLclTranslation[2] = z
                    }
                  }
                }
                "AnimationCurveNode" -> {
                  val cn = curveNodesById[parentObjectId]
                  val v = (props.getOrNull(4) as? Number)?.toFloat()
                  if (cn != null && v != null) {
                    when (pName) {
                      "d|X" -> cn.defX = v
                      "d|Y" -> cn.defY = v
                      "d|Z" -> cn.defZ = v
                    }
                  }
                }
                "AnimationStack" -> {
                  if (pName == "LocalStop") {
                    val ticks = (props.getOrNull(4) as? Number)?.toDouble() ?: 0.0
                    val sec = (ticks / KTIME_TICKS_PER_SEC).toFloat()
                    val prev = stackLocalStopSec[parentObjectId] ?: 0f
                    if (sec > prev) stackLocalStopSec[parentObjectId] = sec
                  }
                }
              }
            }
          }
          "Connections" -> {
            if (nodeName == "C" && props.size >= 3) {
              val cType = props[0] as? String ?: ""
              val srcId = (props[1] as? Number)?.toLong() ?: -1L
              val dstId = (props[2] as? Number)?.toLong() ?: -1L
              val propName = props.getOrNull(3) as? String ?: ""
              connections.add(Connection(cType, srcId, dstId, propName))
            }
          }
        }
        pos = endOffset
      }
    }

    walkNodes(27, bytes.size, "", -1L, "")

    // Resolve bone parenting, curveNode -> bone (rotation & translation), and layer/stack ownership
    val curveNodeToBone = HashMap<Long, FbxBoneTrack>()
    val transCurveNodeToBone = HashMap<Long, FbxBoneTrack>()
    val layerToStack = HashMap<Long, Long>()
    val curveNodeToLayer = HashMap<Long, Long>()
    for (c in connections) {
      val srcBone = bonesById[c.srcId]
      val dstBone = bonesById[c.dstId]
      if (c.type == "OO" && srcBone != null && dstBone != null) {
        srcBone.parentId = dstBone.id
      }
      if (c.type == "OO" && c.srcId in animationLayerIds && c.dstId in stackLocalStopSec) {
        layerToStack[c.srcId] = c.dstId
      }
      if (c.type == "OO" && c.srcId in curveNodesById && c.dstId in animationLayerIds) {
        curveNodeToLayer[c.srcId] = c.dstId
      }
      val srcCn = curveNodesById[c.srcId]
      if (srcCn != null && dstBone != null) {
        if (c.propName.contains("Rotation", ignoreCase = true)) {
          curveNodeToBone[srcCn.id] = dstBone
          if (srcCn.defX != null) dstBone.defaultCurveX = srcCn.defX
          if (srcCn.defY != null) dstBone.defaultCurveY = srcCn.defY
          if (srcCn.defZ != null) dstBone.defaultCurveZ = srcCn.defZ
        } else if (c.propName.contains("Translation", ignoreCase = true)) {
          transCurveNodeToBone[srcCn.id] = dstBone
          if (srcCn.defX != null) dstBone.defaultTransX = srcCn.defX
          if (srcCn.defY != null) dstBone.defaultTransY = srcCn.defY
          if (srcCn.defZ != null) dstBone.defaultTransZ = srcCn.defZ
        }
      }
    }

    var maxCurveTime = 0f
    val activeStackIds = HashSet<Long>()
    for (c in connections) {
      val curve = curvesById[c.srcId] ?: continue
      val rotBone = curveNodeToBone[c.dstId]
      val transBone = transCurveNodeToBone[c.dstId]
      if (rotBone == null && transBone == null) continue
      if (curve.timesSec.isNotEmpty()) {
        maxCurveTime = max(maxCurveTime, curve.timesSec.last())
      }
      curveNodeToLayer[c.dstId]?.let { layerId ->
        layerToStack[layerId]?.let { stackId -> activeStackIds.add(stackId) }
      }
      if (rotBone != null) {
        when {
          c.propName.endsWith("X", ignoreCase = true) -> rotBone.rotCurveX = curve
          c.propName.endsWith("Y", ignoreCase = true) -> rotBone.rotCurveY = curve
          c.propName.endsWith("Z", ignoreCase = true) -> rotBone.rotCurveZ = curve
        }
      } else if (transBone != null) {
        when {
          c.propName.endsWith("X", ignoreCase = true) -> transBone.transCurveX = curve
          c.propName.endsWith("Y", ignoreCase = true) -> transBone.transCurveY = curve
          c.propName.endsWith("Z", ignoreCase = true) -> transBone.transCurveZ = curve
        }
      }
    }

    // Topological parent-before-child ordering of bones
    val childrenMap = HashMap<Long, MutableList<FbxBoneTrack>>()
    val roots = ArrayList<FbxBoneTrack>()
    for (b in bonesById.values) {
      if (b.parentId !in bonesById) {
        roots.add(b)
      } else {
        childrenMap.getOrPut(b.parentId) { ArrayList() }.add(b)
      }
    }
    val ordered = ArrayList<FbxBoneTrack>(bonesById.size)
    val seen = HashSet<Long>()
    fun dfs(b: FbxBoneTrack) {
      if (!seen.add(b.id)) return
      ordered.add(b)
      childrenMap[b.id]?.forEach { dfs(it) }
    }
    roots.forEach { dfs(it) }
    bonesById.values.forEach { dfs(it) }

    val byCleanName = LinkedHashMap<String, FbxBoneTrack>()
    for (b in ordered) {
      byCleanName[b.cleanName.lowercase()] = b
    }

    val activeStackDur =
      if (activeStackIds.isNotEmpty()) {
        activeStackIds.mapNotNull { stackLocalStopSec[it] }.maxOrNull() ?: 0f
      } else {
        stackLocalStopSec.values.maxOrNull() ?: 0f
      }
    val duration = max(activeStackDur, maxCurveTime).coerceAtLeast(0.5f)
    return FbxAnimationClip(
      name = fallbackName,
      durationSec = duration,
      bones = byCleanName,
      orderedBones = ordered,
    )
  }

  private fun elemByteSize(typeCode: Char): Int =
    when (typeCode) {
      'f', 'i' -> 4
      'd', 'l' -> 8
      'b' -> 1
      else -> 1
    }

  private fun inflateZlib(src: ByteArray, offset: Int, len: Int, expectedBytes: Int): ByteArray {
    val inflater = Inflater()
    return try {
      inflater.setInput(src, offset, len)
      val out = ByteArray(max(expectedBytes, 64))
      var total = 0
      while (!inflater.finished()) {
        if (total == out.size) break
        val count = inflater.inflate(out, total, out.size - total)
        if (count == 0 && inflater.needsInput()) break
        total += count
      }
      if (total == out.size) out else out.copyOf(total)
    } finally {
      inflater.end()
    }
  }

  private fun decodeTypedArray(typeCode: Char, count: Int, payload: ByteArray): Any {
    val bb = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
    return when (typeCode) {
      'f' -> FloatArray(min(count, payload.size / 4)) { i -> bb.getFloat(i * 4) }
      'd' -> FloatArray(min(count, payload.size / 8)) { i -> bb.getDouble(i * 8).toFloat() }
      'l' -> LongArray(min(count, payload.size / 8)) { i -> bb.getLong(i * 8) }
      'i' -> IntArray(min(count, payload.size / 4)) { i -> bb.getInt(i * 4) }
      'b' -> BooleanArray(min(count, payload.size)) { i -> payload[i] != 0.toByte() }
      else -> payload
    }
  }
}

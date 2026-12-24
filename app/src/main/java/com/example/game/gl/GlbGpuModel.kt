package com.example.game.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Log
import com.example.game.state.CombatMoveType
import com.example.game.state.EmoteType
import com.example.game.state.LandingReactionType
import com.example.game.state.ParkourActionType
import com.example.game.state.WeaponType
import com.example.game.world.CharacterAppearance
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
import kotlin.math.exp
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
  IDLE(
    key = "idle",
    primaryFileName = "Idle.fbx",
    fallbackFileNames = listOf("idle.fbx"),
    remoteUrl = "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/Idle.fbx",
    poseMode = FbxPoseMode.IDLE,
  ),
  RIFLE_IDLE(
    key = "rifle_idle",
    primaryFileName = "Rifle Idle.fbx",
    fallbackFileNames = listOf("rifle_idle.fbx", "Rifle_Idle.fbx", "Rifle%20Idle.fbx"),
    remoteUrl = "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/Rifle%20Idle.fbx",
    poseMode = FbxPoseMode.RIFLE_IDLE,
  ),
  RUN(
    key = "run",
    primaryFileName = "Fast_Run.fbx",
    fallbackFileNames = listOf(
      "Fast%20Run%20.fbx",
      "fast_run.fbx",
      "Running (1).fbx",
      "Running%20(1).fbx",
      "running_1.fbx",
      "Running.fbx",
    ),
    remoteUrl = "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/Fast_Run.fbx",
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
    fallbackFileNames = listOf("Gameplay.fbx", "Gameplay%20(1).fbx", "Gunplay%20(1).fbx"),
    remoteUrl = "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/Gameplay.fbx",
    poseMode = FbxPoseMode.GAMEPLAY,
  ),
  SALUTE(
    key = "salute",
    primaryFileName = "Salute.fbx",
    fallbackFileNames = listOf("salute.fbx", "Salute%20.fbx"),
    remoteUrl = "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/Salute.fbx",
    poseMode = FbxPoseMode.SALUTE,
  ),
  JUMP(
    key = "jump",
    primaryFileName = "Jump (1).fbx",
    fallbackFileNames = listOf("Jump%20(1).fbx", "jump_1.fbx", "jump.fbx"),
    remoteUrl = "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/Jump%20(1).fbx",
    poseMode = FbxPoseMode.JUMP,
  ),
  SWIM(
    key = "swim",
    primaryFileName = "Swimming.fbx",
    fallbackFileNames = listOf("swimming.fbx", "Swimming%20(1).fbx", "Swim.fbx"),
    remoteUrl = "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/Swimming.fbx",
    poseMode = FbxPoseMode.SWIM,
  ),
  CROUCH_IDLE(
    key = "crouch_idle",
    primaryFileName = "Crouch Idle.fbx",
    fallbackFileNames = listOf("crouch_idle.fbx", "Crouch_Idle.fbx", "Crouch%20Idle.fbx"),
    remoteUrl = "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/Crouch%20Idle.fbx",
    poseMode = FbxPoseMode.CROUCH_IDLE,
  ),
  CROUCH_RUN(
    key = "crouch_run",
    primaryFileName = "Crouched Run.fbx",
    fallbackFileNames = listOf("crouched_run.fbx", "Crouched_Run.fbx", "Crouched%20Run.fbx", "Crouch Run.fbx"),
    remoteUrl = "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/Crouched%20Run.fbx",
    poseMode = FbxPoseMode.CROUCH_RUN,
  ),
  CROUCH_TO_PRONE(
    key = "crouch_to_prone",
    primaryFileName = "Crouch To Prone.fbx",
    fallbackFileNames = listOf("crouch_to_prone.fbx", "Crouch_To_Prone.fbx", "Crouch%20To%20Prone.fbx"),
    remoteUrl = "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/Crouch%20To%20Prone.fbx",
    poseMode = FbxPoseMode.CROUCH_TO_PRONE,
  ),
  PRONE_TO_CROUCH(
    key = "prone_to_crouch",
    primaryFileName = "Prone To Crouch Transition.fbx",
    fallbackFileNames = listOf("prone_to_crouch.fbx", "Prone_To_Crouch_Transition.fbx", "Prone%20To%20Crouch%20Transition.fbx"),
    remoteUrl = "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/Prone%20To%20Crouch%20Transition.fbx",
    poseMode = FbxPoseMode.PRONE_TO_CROUCH,
  ),
  CROUCH_FIRE(
    key = "crouch_fire",
    primaryFileName = "Crouch Rapid Fire.fbx",
    fallbackFileNames = listOf("crouch_rapid_fire.fbx", "Crouch_Rapid_Fire.fbx", "Crouch%20Rapid%20Fire.fbx", "Crouch Fire.fbx"),
    remoteUrl = "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/Crouch%20Rapid%20Fire.fbx",
    poseMode = FbxPoseMode.CROUCH_FIRE,
  ),
  SNIPER_FIRE(
    key = "sniper_fire",
    primaryFileName = "Fire Rifle.fbx",
    fallbackFileNames = listOf("fire_rifle.fbx", "Fire_Rifle.fbx", "Fire%20Rifle.fbx"),
    remoteUrl = "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/Fire%20Rifle.fbx",
    poseMode = FbxPoseMode.SNIPER_FIRE,
  ),
  GRENADE_THROW(
    key = "grenade_throw",
    primaryFileName = "Run And Throw Grenade.fbx",
    fallbackFileNames = listOf(
      "run_and_throw_grenade.fbx",
      "Run_And_Throw_Grenade.fbx",
      "Run%20And%20Throw%20Grenade.fbx",
    ),
    remoteUrl = "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/Run%20And%20Throw%20Grenade.fbx",
    poseMode = FbxPoseMode.GRENADE_THROW,
  ),
}

enum class LocomotionAnimState {
  IDLE,
  WALK,
  RUN,
  TURN_LEFT,
  TURN_RIGHT,
}

/**
 * Multi-clip & multi-state locomotion animation mixer matching Three.js AnimationMixer
 * cross-fade semantics across Idle, Walk, Run, Turn Left/Right, Shoot, Gunplay, and Salute.
 */
class CharacterAnimationMixer(
  initialClips: Map<FbxAnimKey, FbxAnimationClip> = emptyMap(),
) {
  private val actions = ConcurrentHashMap<FbxAnimKey, FbxAnimationClip>().apply {
    putAll(initialClips)
  }
  val actionsRef = ConcurrentHashMap<String, FbxAnimationClip>()
  private val clipTimesSec = EnumMap<FbxAnimKey, Float>(FbxAnimKey::class.java)

  var currentKey: FbxAnimKey? = null
    private set
  var locomotionState: LocomotionAnimState = LocomotionAnimState.IDLE
    private set
  var idleWeight: Float = 1f
    private set
  var walkWeight: Float = 0f
    private set
  var runWeight: Float = 0f
    private set
  var turnLeftWeight: Float = 0f
    private set
  var turnRightWeight: Float = 0f
    private set

  private var previousKey: FbxAnimKey? = null
  private var fadeElapsedSec = 0f
  private var fadeDurationSec = 0.2f
  private var overrideFadeWeight = 0f
  private var smoothedLocomotionPose: GlbCharacterPose? = null
  private var startTransitionPose: GlbCharacterPose? = null
  private var startTransitionElapsedSec = 0f
  private var smoothedTurnBank = 0f
  private var idleTransitionActive = false
  private var wasMovingOnFoot = false

  // Direct full-3D skeletal retargeting state for Idle.fbx, Rifle Idle.fbx, Fast_Run.fbx, Swimming.fbx & Jump (1).fbx
  var activeDirectSample: FbxDirectSkeletonSample? = null
    private set
  var prevDirectSample: FbxDirectSkeletonSample? = null
    private set
  var activeDirectWeight: Float = 0f
    private set
  var directCrossFadeAlpha: Float = 1f
    private set
  private var currentDirectKey: FbxAnimKey? = null
  private var fromDirectKey: FbxAnimKey? = null
  private var directCrossElapsedSec = 0f
  private var directCrossDurationSec = 0.20f
  private var lastDirectKey: FbxAnimKey? = null
  private var directFadeWeight = 0f
  private var wasJumpingLastFrame = false
  private var jumpLandingTailSec = 0f
  private var wasProneLastFrame = false
  private var wasSniperFiringLastFrame = false
  private var wasThrowingGrenadeLastFrame = false
  private var proneToCrouchActive = false
  private var proneToCrouchElapsedSec = 0f
  var isDirectCrouchOrProneActive: Boolean = false
    private set

  init {
    for (k in FbxAnimKey.entries) {
      clipTimesSec[k] = 0f
    }
    val idleClip = initialClips[FbxAnimKey.IDLE]
    if (idleClip != null) {
      actionsRef["idle"] = idleClip
      currentDirectKey = FbxAnimKey.IDLE
      lastDirectKey = FbxAnimKey.IDLE
      directFadeWeight = 1f
      activeDirectWeight = 1f
      directCrossFadeAlpha = 1f
      playAnim(FbxAnimKey.IDLE, fadeDurationSec = 0.01f)
    } else {
      initialClips[FbxAnimKey.GAMEPLAY]?.let { clip ->
        actionsRef["gunplay"] = clip
        playAnim(FbxAnimKey.GAMEPLAY, fadeDurationSec = 0.1f)
      }
    }
  }

  fun registerClip(key: FbxAnimKey, clip: FbxAnimationClip) {
    actions[key] = clip
    when (key) {
      FbxAnimKey.IDLE -> {
        actionsRef["idle"] = clip
        if (currentKey == null || currentKey == FbxAnimKey.GAMEPLAY) {
          currentDirectKey = FbxAnimKey.IDLE
          lastDirectKey = FbxAnimKey.IDLE
          directFadeWeight = 1f
          activeDirectWeight = 1f
          directCrossFadeAlpha = 1f
          playAnim(FbxAnimKey.IDLE, fadeDurationSec = 0.2f)
        }
      }
      FbxAnimKey.GAMEPLAY -> {
        actionsRef["gunplay"] = clip
        if (currentKey == null && !actions.containsKey(FbxAnimKey.IDLE)) {
          playAnim(FbxAnimKey.GAMEPLAY, fadeDurationSec = 0.1f)
        }
      }
      else -> actionsRef[key.key] = clip
    }
  }

  fun registerAction(actionName: String, key: FbxAnimKey, clip: FbxAnimationClip, forcePlay: Boolean = false) {
    actions[key] = clip
    actionsRef[actionName] = clip
    if (forcePlay) {
      clipTimesSec[key] = 0f
      if (currentKey == key) {
        previousKey = null
        fadeElapsedSec = fadeDurationSec
      } else {
        playAnim(key, fadeDurationSec = 0.1f)
      }
    } else if (key == FbxAnimKey.IDLE && (currentKey == null || currentKey == FbxAnimKey.GAMEPLAY)) {
      currentDirectKey = FbxAnimKey.IDLE
      lastDirectKey = FbxAnimKey.IDLE
      directFadeWeight = 1f
      activeDirectWeight = 1f
      playAnim(FbxAnimKey.IDLE, fadeDurationSec = 0.2f)
    } else if (key == FbxAnimKey.GAMEPLAY && currentKey == null && !actions.containsKey(FbxAnimKey.IDLE)) {
      playAnim(FbxAnimKey.GAMEPLAY, fadeDurationSec = 0.1f)
    }
  }

  fun hasClip(key: FbxAnimKey): Boolean = actions.containsKey(key)

  fun clipCount(): Int = actions.size

  fun clipTimeSec(key: FbxAnimKey): Float = clipTimesSec[key] ?: 0f

  fun playAnim(key: FbxAnimKey, fadeDurationSec: Float = 0.2f) {
    if (key == currentKey) return
    previousKey = currentKey
    currentKey = key
    // Reset SHOOT one-shot/trigger phase cleanly, but preserve RUN & GAMEPLAY cycle phase
    // so brief aim/sprint/idle transitions never snap the legs backward.
    if (key == FbxAnimKey.SHOOT || key == FbxAnimKey.SNIPER_FIRE || key == FbxAnimKey.GRENADE_THROW ||
      key == FbxAnimKey.SALUTE || key == FbxAnimKey.JUMP ||
      key == FbxAnimKey.CROUCH_TO_PRONE || key == FbxAnimKey.PRONE_TO_CROUCH || (clipTimesSec[key] ?: 0f) == 0f
    ) {
      clipTimesSec[key] = 0f
    }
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
    activeEmote: EmoteType = EmoteType.NONE,
    turnBankNorm: Float = 0f,
    isSwimming: Boolean = false,
    isJumping: Boolean = false,
    jumpVelYNorm: Float = 0f,
    isCrouching: Boolean = false,
    isProne: Boolean = false,
    isThrowingGrenade: Boolean = false,
  ): GlbCharacterPose {
    val safeDt = dtSec.coerceIn(0.001f, 0.1f)
    val clampedTurn = turnBankNorm.coerceIn(-1f, 1f)
    // Match THREE.MathUtils.lerp(spine.z, turnTilt, 0.15) at 60 FPS (frame-rate independent)
    val turnSmoothAlpha = (1f - exp(-9.75f * safeDt)).coerceIn(0f, 1f)
    smoothedTurnBank += (clampedTurn - smoothedTurnBank) * turnSmoothAlpha
    if (abs(clampedTurn) < 0.005f && abs(smoothedTurnBank) < 0.005f) {
      smoothedTurnBank = 0f
    }

    val hasSwimClip = actions.containsKey(FbxAnimKey.SWIM)
    val hasJumpClip = actions.containsKey(FbxAnimKey.JUMP)
    val hasRunClip = actions.containsKey(FbxAnimKey.RUN)
    val hasIdleClip = actions.containsKey(FbxAnimKey.IDLE)
    val hasRifleIdleClip = actions.containsKey(FbxAnimKey.RIFLE_IDLE)
    val hasCrouchIdleClip = actions.containsKey(FbxAnimKey.CROUCH_IDLE)
    val hasCrouchRunClip = actions.containsKey(FbxAnimKey.CROUCH_RUN)
    val hasCrouchFireClip = actions.containsKey(FbxAnimKey.CROUCH_FIRE)
    val hasSniperFireClip = actions.containsKey(FbxAnimKey.SNIPER_FIRE)
    val hasGrenadeThrowClip = actions.containsKey(FbxAnimKey.GRENADE_THROW)
    val hasCrouchToProneClip = actions.containsKey(FbxAnimKey.CROUCH_TO_PRONE)
    val hasProneToCrouchClip = actions.containsKey(FbxAnimKey.PRONE_TO_CROUCH)
    val movingOnFoot = isMovingOnFoot && speedNorm >= GlbGpuModel.RUN_STOP_SPEED_THRESHOLD
    val activeSwimFbx = isSwimming && !hasSpecialOverride && hasSwimClip
    val activeJumpAirFbx = isJumping && !isSwimming && !hasSpecialOverride && hasJumpClip

    // Trigger brief natural landing absorption tail from Jump (1).fbx on touchdown
    if (wasJumpingLastFrame && !activeJumpAirFbx && !activeSwimFbx && !hasSpecialOverride && hasJumpClip) {
      jumpLandingTailSec = if (movingOnFoot) 0.13f else 0.22f
    }
    if (activeJumpAirFbx || activeSwimFbx || hasSpecialOverride) {
      jumpLandingTailSec = 0f
    } else if (jumpLandingTailSec > 0f) {
      jumpLandingTailSec = (jumpLandingTailSec - safeDt).coerceAtLeast(0f)
    }
    val activeJumpFbx = activeJumpAirFbx || (jumpLandingTailSec > 0f && hasJumpClip)

    // Track Prone <-> Crouch one-shot transitions cleanly
    val activeProneState = isProne && !isSwimming && !hasSpecialOverride && hasCrouchToProneClip
    if (activeProneState && !wasProneLastFrame) {
      clipTimesSec[FbxAnimKey.CROUCH_TO_PRONE] = 0f
      proneToCrouchActive = false
      proneToCrouchElapsedSec = 0f
    } else if (!activeProneState && wasProneLastFrame && !isSwimming && !hasSpecialOverride && hasProneToCrouchClip) {
      proneToCrouchActive = true
      proneToCrouchElapsedSec = 0f
      clipTimesSec[FbxAnimKey.PRONE_TO_CROUCH] = 0f
    }
    if (proneToCrouchActive) {
      val riseDur = (actions[FbxAnimKey.PRONE_TO_CROUCH]?.durationSec ?: 0.75f).coerceIn(0.35f, 1.8f)
      proneToCrouchElapsedSec += safeDt
      if (isSwimming || isJumping || hasSpecialOverride || activeProneState || proneToCrouchElapsedSec >= riseDur) {
        proneToCrouchActive = false
      }
    }
    wasProneLastFrame = activeProneState

    val activeProneToCrouchFbx = proneToCrouchActive && !activeProneState && !isSwimming && !hasSpecialOverride && hasProneToCrouchClip
    val activeCrouchFireFbx = isCrouching && !activeProneState && !activeProneToCrouchFbx && !isSwimming && !activeJumpFbx && !hasSpecialOverride && isShooting && hasCrouchFireClip
    val activeCrouchRunFbx = isCrouching && !activeProneState && !activeProneToCrouchFbx && !activeCrouchFireFbx && !isSwimming && !activeJumpFbx && !hasSpecialOverride && movingOnFoot && hasCrouchRunClip
    val activeCrouchIdleFbx = isCrouching && !activeProneState && !activeProneToCrouchFbx && !activeCrouchFireFbx && !isSwimming && !activeJumpFbx && !hasSpecialOverride && !movingOnFoot && hasCrouchIdleClip
    val activeStanceFbx = activeProneState || activeProneToCrouchFbx || activeCrouchFireFbx || activeCrouchRunFbx || activeCrouchIdleFbx
    isDirectCrouchOrProneActive = activeStanceFbx
    val activeSniperFireFbx =
      isShooting && equippedWeapon.isMarksman && !isCrouching && !activeProneState && !activeProneToCrouchFbx && !isSwimming && !activeJumpFbx && !hasSpecialOverride && hasSniperFireClip
    if (activeSniperFireFbx && !wasSniperFiringLastFrame) {
      clipTimesSec[FbxAnimKey.SNIPER_FIRE] = 0f
    }
    wasSniperFiringLastFrame = activeSniperFireFbx
    val activeGrenadeThrowFbx =
      isThrowingGrenade && !isSwimming && !activeJumpFbx && !hasSpecialOverride && hasGrenadeThrowClip
    if (activeGrenadeThrowFbx && !wasThrowingGrenadeLastFrame) {
      clipTimesSec[FbxAnimKey.GRENADE_THROW] = 0f
    }
    wasThrowingGrenadeLastFrame = activeGrenadeThrowFbx

    val inAirOrWater = activeSwimFbx || activeJumpFbx

    // Smooth Three.js-style multi-state weights for Idle <-> Walk <-> Run <-> Turn Left/Right
    val spd = speedNorm.coerceIn(0f, 1.35f)
    val walkTier = if (!movingOnFoot || hasSpecialOverride || inAirOrWater) 0f else ((spd - 0.06f) / 0.34f).coerceIn(0f, 1f)
    val runTierRaw = if (!movingOnFoot || hasSpecialOverride || inAirOrWater) 0f else ((spd - 0.42f) / 0.38f).coerceIn(0f, 1f)
    val runTier = runTierRaw * runTierRaw * (3f - 2f * runTierRaw)
    val targetIdleW = if (!movingOnFoot || hasSpecialOverride || inAirOrWater) 1f else (1f - walkTier).coerceIn(0f, 1f)
    val targetWalkW = if (!movingOnFoot || hasSpecialOverride || inAirOrWater) 0f else (walkTier * (1f - runTier)).coerceIn(0f, 1f)
    val targetRunW = if (!movingOnFoot || hasSpecialOverride || inAirOrWater) 0f else runTier.coerceIn(0f, 1f)
    val turnMag = abs(smoothedTurnBank)
    val targetTurnLeftW = if (hasSpecialOverride || smoothedTurnBank <= 0.05f) 0f else ((smoothedTurnBank - 0.05f) / 0.65f).coerceIn(0f, 1f)
    val targetTurnRightW = if (hasSpecialOverride || smoothedTurnBank >= -0.05f) 0f else ((-smoothedTurnBank - 0.05f) / 0.65f).coerceIn(0f, 1f)

    val weightAlpha = (1f - exp(-12.5f * safeDt)).coerceIn(0f, 1f)
    idleWeight += (targetIdleW - idleWeight) * weightAlpha
    walkWeight += (targetWalkW - walkWeight) * weightAlpha
    runWeight += (targetRunW - runWeight) * weightAlpha
    turnLeftWeight += (targetTurnLeftW - turnLeftWeight) * weightAlpha
    turnRightWeight += (targetTurnRightW - turnRightWeight) * weightAlpha

    locomotionState =
      when {
        !movingOnFoot || hasSpecialOverride || inAirOrWater -> LocomotionAnimState.IDLE
        turnMag > 0.38f && smoothedTurnBank > 0f -> LocomotionAnimState.TURN_LEFT
        turnMag > 0.38f && smoothedTurnBank < 0f -> LocomotionAnimState.TURN_RIGHT
        runTier >= 0.45f -> LocomotionAnimState.RUN
        else -> LocomotionAnimState.WALK
      }

    val isSaluting = !hasSpecialOverride && !inAirOrWater && !isShooting && !movingOnFoot && activeEmote == EmoteType.SALUTE
    val activeRunFbx = movingOnFoot && !isShooting && !inAirOrWater && !hasSpecialOverride && hasRunClip
    val activeRifleIdleFbx =
      !movingOnFoot && !isShooting && !inAirOrWater && !hasSpecialOverride && !isSaluting &&
        equippedWeapon != WeaponType.FISTS && hasRifleIdleClip
    val activeIdleFbx =
      !movingOnFoot && !isShooting && !inAirOrWater && !hasSpecialOverride && !isSaluting &&
        !activeRifleIdleFbx && hasIdleClip
    val desiredKey =
      when {
        activeSwimFbx -> FbxAnimKey.SWIM
        activeJumpAirFbx -> FbxAnimKey.JUMP
        activeGrenadeThrowFbx -> FbxAnimKey.GRENADE_THROW
        activeProneState -> FbxAnimKey.CROUCH_TO_PRONE
        activeProneToCrouchFbx -> FbxAnimKey.PRONE_TO_CROUCH
        activeCrouchFireFbx -> FbxAnimKey.CROUCH_FIRE
        activeCrouchRunFbx -> FbxAnimKey.CROUCH_RUN
        activeCrouchIdleFbx -> FbxAnimKey.CROUCH_IDLE
        activeSniperFireFbx -> FbxAnimKey.SNIPER_FIRE
        isShooting -> FbxAnimKey.SHOOT
        movingOnFoot -> FbxAnimKey.RUN
        isSaluting -> FbxAnimKey.SALUTE
        activeRifleIdleFbx -> FbxAnimKey.RIFLE_IDLE
        hasIdleClip -> FbxAnimKey.IDLE
        else -> FbxAnimKey.GAMEPLAY
      }

    val initialFade =
      when {
        currentKey == null && desiredKey == FbxAnimKey.GAMEPLAY -> 0.10f
        desiredKey == FbxAnimKey.JUMP -> 0.08f
        desiredKey == FbxAnimKey.GRENADE_THROW -> 0.08f
        desiredKey == FbxAnimKey.SNIPER_FIRE -> 0.10f
        desiredKey == FbxAnimKey.CROUCH_FIRE -> 0.12f
        desiredKey == FbxAnimKey.CROUCH_TO_PRONE || desiredKey == FbxAnimKey.PRONE_TO_CROUCH -> 0.16f
        desiredKey == FbxAnimKey.CROUCH_IDLE || desiredKey == FbxAnimKey.CROUCH_RUN -> 0.18f
        desiredKey == FbxAnimKey.SWIM -> 0.24f
        desiredKey == FbxAnimKey.SHOOT -> 0.12f
        desiredKey == FbxAnimKey.SALUTE -> 0.16f
        desiredKey == FbxAnimKey.RUN || desiredKey == FbxAnimKey.IDLE || desiredKey == FbxAnimKey.RIFLE_IDLE -> 0.20f
        else -> 0.20f
      }
    playAnim(desiredKey, fadeDurationSec = initialFade)

    val fadeDur = fadeDurationSec.coerceAtLeast(0.01f)
    if (fadeElapsedSec < fadeDur) {
      fadeElapsedSec = (fadeElapsedSec + safeDt).coerceAtMost(fadeDur)
    }
    val rawAlpha = (fadeElapsedSec / fadeDur).coerceIn(0f, 1f)
    val crossAlpha = rawAlpha * rawAlpha * (3f - 2f * rawAlpha)

    // Advance Jump (1).fbx across 33%..42.5% and smoothly return before touchdown so the character lands
    // cleanly before the clip's right-leg fold behind the body (which begins at ~45% and peaks at 149° around 57.5%).
    val jumpClip = actions[FbxAnimKey.JUMP]
    if (jumpClip != null) {
      val jDur = jumpClip.durationSec.coerceAtLeast(0.45f)
      val jumpStartFrac = 0.33f
      val jumpPeakFrac = 0.425f
      if (activeJumpAirFbx) {
        if (!wasJumpingLastFrame) {
          clipTimesSec[FbxAnimKey.JUMP] = jDur * jumpStartFrac
        } else {
          val curT = clipTimesSec[FbxAnimKey.JUMP] ?: (jDur * jumpStartFrac)
          // Map real jump velocity (+1 launch -> 0 apex -> -1 descent) up to 42.5% at apex and back to 33% before landing
          val airProgress = ((1f - jumpVelYNorm.coerceIn(-1f, 1f)) * 0.5f).coerceIn(0f, 1f)
          val arcWeight = sin(airProgress * PI).toFloat().coerceIn(0f, 1f)
          val physicsTarget = jDur * (jumpStartFrac + arcWeight * (jumpPeakFrac - jumpStartFrac))
          val blend = (1f - exp(-18f * safeDt)).coerceIn(0f, 1f)
          val nextT = curT + (physicsTarget - curT) * blend
          clipTimesSec[FbxAnimKey.JUMP] = nextT.coerceIn(jDur * jumpStartFrac, jDur * jumpPeakFrac)
        }
      } else if (jumpLandingTailSec > 0f || (directFadeWeight > 0.01f && lastDirectKey == FbxAnimKey.JUMP)) {
        val curT = clipTimesSec[FbxAnimKey.JUMP] ?: (jDur * jumpStartFrac)
        val recoverTarget = jDur * 0.32f
        val blend = (1f - exp(-14f * safeDt)).coerceIn(0f, 1f)
        clipTimesSec[FbxAnimKey.JUMP] = (curT + (recoverTarget - curT) * blend).coerceIn(jDur * 0.31f, jDur * jumpPeakFrac)
      }
    }
    wasJumpingLastFrame = activeJumpAirFbx

    // Update direct full-3D skeletal retargeting target & true 0.20s crossFadeTo between Idle.fbx and Fast_Run.fbx
    val targetDirectKey: FbxAnimKey? =
      when {
        activeSwimFbx -> FbxAnimKey.SWIM
        activeJumpAirFbx -> FbxAnimKey.JUMP
        activeGrenadeThrowFbx -> FbxAnimKey.GRENADE_THROW
        activeProneState -> FbxAnimKey.CROUCH_TO_PRONE
        activeProneToCrouchFbx -> FbxAnimKey.PRONE_TO_CROUCH
        activeCrouchFireFbx -> FbxAnimKey.CROUCH_FIRE
        activeCrouchRunFbx -> FbxAnimKey.CROUCH_RUN
        activeCrouchIdleFbx -> FbxAnimKey.CROUCH_IDLE
        activeSniperFireFbx -> FbxAnimKey.SNIPER_FIRE
        jumpLandingTailSec > 0f && hasJumpClip && !isShooting -> FbxAnimKey.JUMP
        activeRunFbx -> FbxAnimKey.RUN
        activeRifleIdleFbx -> FbxAnimKey.RIFLE_IDLE
        activeIdleFbx -> FbxAnimKey.IDLE
        else -> null
      }
    if (targetDirectKey != null) {
      if (currentDirectKey == null) {
        currentDirectKey = targetDirectKey
        fromDirectKey = null
        directCrossDurationSec = 0.20f
        directCrossElapsedSec = directCrossDurationSec
        directCrossFadeAlpha = 1f
      } else if (targetDirectKey != currentDirectKey) {
        val reversingActiveCross = fromDirectKey == targetDirectKey && directCrossFadeAlpha < 0.999f
        val newDur =
          when (targetDirectKey) {
            FbxAnimKey.JUMP -> 0.08f
            FbxAnimKey.GRENADE_THROW -> 0.08f
            FbxAnimKey.SNIPER_FIRE -> 0.10f
            FbxAnimKey.SWIM -> 0.24f
            else -> 0.20f
          }
        val prevElapsedFrac = if (reversingActiveCross) (1f - directCrossFadeAlpha).coerceIn(0f, 1f) else 0f
        fromDirectKey = currentDirectKey
        currentDirectKey = targetDirectKey
        directCrossDurationSec = newDur
        directCrossElapsedSec = prevElapsedFrac * newDur
        if (!reversingActiveCross && targetDirectKey == FbxAnimKey.RUN) {
          clipTimesSec[FbxAnimKey.RUN] = 0f
        }
      }
      lastDirectKey = currentDirectKey
      if (fromDirectKey != null) {
        directCrossElapsedSec = (directCrossElapsedSec + safeDt).coerceAtMost(directCrossDurationSec)
        val raw = (directCrossElapsedSec / directCrossDurationSec.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
        directCrossFadeAlpha = raw * raw * (3f - 2f * raw)
        if (raw >= 1f) {
          fromDirectKey = null
          directCrossFadeAlpha = 1f
        }
      } else {
        directCrossFadeAlpha = 1f
      }
    } else {
      currentDirectKey = null
      fromDirectKey = null
      directCrossFadeAlpha = 1f
    }

    // Advance active & cross-fading clip timers:
    // While moving, run clip timeScale is clamped cleanly in [0.9, 1.2]; never slow down below 0.9x.
    val swimSpeedScale =
      if (speedNorm > 0.08f) (0.88f + speedNorm.coerceIn(0f, 1.2f) * 0.34f).coerceIn(0.85f, 1.28f)
      else 0.58f
    val clampedRunTimeScale = speedNorm.coerceIn(0.9f, 1.2f)
    fun scaleForKey(k: FbxAnimKey): Float =
      when (k) {
        FbxAnimKey.RUN -> clampedRunTimeScale
        FbxAnimKey.CROUCH_RUN -> speedNorm.coerceIn(0.85f, 1.25f)
        FbxAnimKey.SWIM -> swimSpeedScale
        FbxAnimKey.IDLE,
        FbxAnimKey.RIFLE_IDLE,
        FbxAnimKey.CROUCH_IDLE,
        FbxAnimKey.CROUCH_FIRE,
        FbxAnimKey.SNIPER_FIRE,
        FbxAnimKey.CROUCH_TO_PRONE,
        FbxAnimKey.PRONE_TO_CROUCH,
        FbxAnimKey.SHOOT,
        FbxAnimKey.GAMEPLAY,
        FbxAnimKey.SALUTE,
        FbxAnimKey.JUMP -> 1.0f
        FbxAnimKey.GRENADE_THROW -> 1.65f
      }

    val activeK = currentKey
    if (activeK != null && activeK != FbxAnimKey.JUMP) {
      clipTimesSec[activeK] = (clipTimesSec[activeK] ?: 0f) + safeDt * scaleForKey(activeK)
    }
    val prevK = previousKey
    if (prevK != null && prevK != FbxAnimKey.JUMP && prevK != activeK && crossAlpha < 0.999f) {
      clipTimesSec[prevK] = (clipTimesSec[prevK] ?: 0f) + safeDt * scaleForKey(prevK)
    }
    val fromDirK = fromDirectKey
    if (fromDirK != null && fromDirK != FbxAnimKey.JUMP && fromDirK != activeK && fromDirK != prevK) {
      clipTimesSec[fromDirK] = (clipTimesSec[fromDirK] ?: 0f) + safeDt * scaleForKey(fromDirK)
    }

    if (targetDirectKey != null) {
      val fadeInDur =
        when (targetDirectKey) {
          FbxAnimKey.JUMP -> 0.075f
          FbxAnimKey.GRENADE_THROW -> 0.08f
          FbxAnimKey.SNIPER_FIRE -> 0.10f
          FbxAnimKey.CROUCH_FIRE -> 0.12f
          FbxAnimKey.RUN, FbxAnimKey.IDLE, FbxAnimKey.RIFLE_IDLE -> 0.20f
          else -> 0.24f
        }
      val targetW =
        if (targetDirectKey == FbxAnimKey.JUMP && !activeJumpAirFbx) {
          // Softly taper landing crouch back into run/idle during the landing tail
          val maxTail = if (movingOnFoot) 0.13f else 0.22f
          ((jumpLandingTailSec / maxTail).coerceIn(0f, 1f) * 0.85f)
        } else {
          1f
        }
      val step = (safeDt / fadeInDur).coerceIn(0f, 1f)
      directFadeWeight =
        if (directFadeWeight < targetW) (directFadeWeight + step).coerceAtMost(targetW)
        else (directFadeWeight - (safeDt / 0.14f)).coerceAtLeast(targetW)
    } else {
      val fadeOutDur =
        when (lastDirectKey) {
          FbxAnimKey.JUMP -> 0.14f
          FbxAnimKey.RUN -> 0.20f
          else -> 0.20f
        }
      directFadeWeight = (directFadeWeight - (safeDt / fadeOutDur)).coerceIn(0f, 1f)
      if (directFadeWeight <= 0.001f) {
        lastDirectKey = null
      }
    }

    val sampledDirectKey = currentDirectKey ?: lastDirectKey
    val directClip = sampledDirectKey?.let { actions[it] }
    if (directClip != null && directFadeWeight > 0.001f) {
      val smoothW = directFadeWeight * directFadeWeight * (3f - 2f * directFadeWeight)
      val keepGunArms =
        (sampledDirectKey == FbxAnimKey.JUMP ||
          sampledDirectKey == FbxAnimKey.RUN ||
          sampledDirectKey == FbxAnimKey.IDLE ||
          sampledDirectKey == FbxAnimKey.CROUCH_IDLE ||
          sampledDirectKey == FbxAnimKey.CROUCH_RUN) &&
          equippedWeapon != WeaponType.FISTS
      val isLoopingDirect =
        sampledDirectKey == FbxAnimKey.SWIM ||
          sampledDirectKey == FbxAnimKey.RUN ||
          sampledDirectKey == FbxAnimKey.IDLE ||
          sampledDirectKey == FbxAnimKey.RIFLE_IDLE ||
          sampledDirectKey == FbxAnimKey.CROUCH_IDLE ||
          sampledDirectKey == FbxAnimKey.CROUCH_RUN ||
          sampledDirectKey == FbxAnimKey.CROUCH_FIRE ||
          sampledDirectKey == FbxAnimKey.SNIPER_FIRE
      val rifleIdleClip = actions[FbxAnimKey.RIFLE_IDLE]
      val useRifleArmOverlay = equippedWeapon != WeaponType.FISTS && aimNorm < 0.1f && rifleIdleClip != null
      val rifleOverlayMats =
        if (useRifleArmOverlay) {
          if (sampledDirectKey != FbxAnimKey.RIFLE_IDLE) {
            clipTimesSec[FbxAnimKey.RIFLE_IDLE] = (clipTimesSec[FbxAnimKey.RIFLE_IDLE] ?: 0f) + safeDt
          }
          rifleIdleClip.sampleDirectSkeleton(
            timeSec = clipTimesSec[FbxAnimKey.RIFLE_IDLE] ?: 0f,
            mode = FbxPoseMode.RIFLE_IDLE,
            loop = true,
          ).localDeltaMats
        } else {
          null
        }
      activeDirectSample =
        directClip.sampleDirectSkeleton(
          timeSec = clipTimesSec[sampledDirectKey] ?: 0f,
          mode = sampledDirectKey.poseMode,
          loop = isLoopingDirect,
          turnBankNorm = smoothedTurnBank,
          preserveWeaponArms = keepGunArms,
        ).let { baseSample ->
          if (keepGunArms && sampledDirectKey != FbxAnimKey.RIFLE_IDLE && rifleOverlayMats != null) {
            baseSample.copy(weaponArmOverlayMats = rifleOverlayMats)
          } else {
            baseSample
          }
        }
      val prevDirKeyActive = fromDirectKey
      val prevDirClip = if (directCrossFadeAlpha < 0.999f && prevDirKeyActive != null) actions[prevDirKeyActive] else null
      prevDirectSample =
        if (prevDirClip != null && prevDirKeyActive != null) {
          val prevKeepGun =
            (prevDirKeyActive == FbxAnimKey.JUMP ||
              prevDirKeyActive == FbxAnimKey.RUN ||
              prevDirKeyActive == FbxAnimKey.IDLE ||
              prevDirKeyActive == FbxAnimKey.CROUCH_IDLE ||
              prevDirKeyActive == FbxAnimKey.CROUCH_RUN) &&
              equippedWeapon != WeaponType.FISTS
          val prevLooping =
            prevDirKeyActive == FbxAnimKey.SWIM ||
              prevDirKeyActive == FbxAnimKey.RUN ||
              prevDirKeyActive == FbxAnimKey.IDLE ||
              prevDirKeyActive == FbxAnimKey.RIFLE_IDLE ||
              prevDirKeyActive == FbxAnimKey.CROUCH_IDLE ||
              prevDirKeyActive == FbxAnimKey.CROUCH_RUN ||
              prevDirKeyActive == FbxAnimKey.CROUCH_FIRE ||
              prevDirKeyActive == FbxAnimKey.SNIPER_FIRE
          prevDirClip.sampleDirectSkeleton(
            timeSec = clipTimesSec[prevDirKeyActive] ?: 0f,
            mode = prevDirKeyActive.poseMode,
            loop = prevLooping,
            turnBankNorm = smoothedTurnBank,
            preserveWeaponArms = prevKeepGun,
          ).let { prevSample ->
            if (prevKeepGun && prevDirKeyActive != FbxAnimKey.RIFLE_IDLE && rifleOverlayMats != null) {
              prevSample.copy(weaponArmOverlayMats = rifleOverlayMats)
            } else {
              prevSample
            }
          }
        } else {
          null
        }
      activeDirectWeight = smoothW
    } else {
      activeDirectSample = null
      prevDirectSample = null
      activeDirectWeight = 0f
      directCrossFadeAlpha = 1f
    }

    // Smoothly blend out to special overrides (skydive, combat, or procedural crouch/prone fallback when clips missing)
    val useBaseOverride =
      hasSpecialOverride || (!(hasIdleClip || (equippedWeapon != WeaponType.FISTS && hasRifleIdleClip)) && inLobby && !movingOnFoot && !isShooting && !isSaluting && !inAirOrWater && !activeStanceFbx)
    val overrideStep = (safeDt / if (useBaseOverride) 0.045f else 0.14f).coerceIn(0f, 1f)
    overrideFadeWeight =
      if (useBaseOverride) (overrideFadeWeight + overrideStep).coerceIn(0f, 1f)
      else (overrideFadeWeight - overrideStep).coerceIn(0f, 1f)

    fun sampleKeyOrFallback(key: FbxAnimKey?): GlbCharacterPose {
      if (key == FbxAnimKey.RUN || key == FbxAnimKey.IDLE || key == FbxAnimKey.RIFLE_IDLE ||
        key == FbxAnimKey.CROUCH_IDLE || key == FbxAnimKey.CROUCH_RUN || key == FbxAnimKey.CROUCH_FIRE ||
        key == FbxAnimKey.SNIPER_FIRE || key == FbxAnimKey.GRENADE_THROW ||
        key == FbxAnimKey.CROUCH_TO_PRONE || key == FbxAnimKey.PRONE_TO_CROUCH
      ) {
        // Driven directly by quaternion skeletal tracks via activeDirectSample.
        return basePose
      }
      val clip = key?.let { actions[it] } ?: return basePose

      val rawPose = clip.sampleAsHumanPose(clipTimesSec[key] ?: 0f, mode = key.poseMode)
      if (key == FbxAnimKey.SALUTE || key == FbxAnimKey.SWIM) {
        return rawPose
      }
      return when {
        equippedWeapon != WeaponType.FISTS && (abs(basePose.rightForearmBendDeg) > 10f || abs(basePose.leftForearmBendDeg) > 10f) -> {
          // Keep both arms & finger curl locked into the tactical two-handed grip across chest/aim whenever ANY gun is equipped
          rawPose.copy(
            torsoYawDeg = if (aimNorm > 0.1f) basePose.torsoYawDeg else rawPose.torsoYawDeg,
            torsoLeanDeg = if (aimNorm > 0.1f) basePose.torsoLeanDeg else rawPose.torsoLeanDeg,
            thighAdductDeg = basePose.thighAdductDeg,
            leftArmPitchDeg = basePose.leftArmPitchDeg,
            leftArmOutDeg = basePose.leftArmOutDeg,
            leftArmYawDeg = basePose.leftArmYawDeg,
            leftForearmBendDeg = basePose.leftForearmBendDeg,
            leftForearmYawDeg = basePose.leftForearmYawDeg,
            rightArmPitchDeg = basePose.rightArmPitchDeg,
            rightArmOutDeg = basePose.rightArmOutDeg,
            rightArmYawDeg = basePose.rightArmYawDeg,
            rightForearmBendDeg = basePose.rightForearmBendDeg,
            rightForearmYawDeg = basePose.rightForearmYawDeg,
            handGripCurlNorm = basePose.handGripCurlNorm,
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

    val targetPose =
      if (overrideFadeWeight <= 0.001f) {
        mixedFbxPose
      } else {
        FbxAnimationClip.lerpPose(mixedFbxPose, basePose, overrideFadeWeight)
      }

    // Smoothly blend ALL locomotion transitions (Idle <-> Walk <-> Run <-> Turn Left/Right)
    // without attenuating cyclic stride peaks during steady running.
    if (hasSpecialOverride || isShooting || inAirOrWater) {
      idleTransitionActive = false
      wasMovingOnFoot = false
      startTransitionPose = null
      startTransitionElapsedSec = 0f
      smoothedLocomotionPose = targetPose
      return targetPose
    }

    val prevSmoothed = smoothedLocomotionPose
    if (isMovingOnFoot) {
      val startingFromIdle = !wasMovingOnFoot && prevSmoothed != null
      idleTransitionActive = false
      wasMovingOnFoot = true
      if (startingFromIdle) {
        startTransitionPose = prevSmoothed
        startTransitionElapsedSec = 0f
      }
      val startPose = startTransitionPose
      if (startPose != null) {
        startTransitionElapsedSec += safeDt
        val rawT = (startTransitionElapsedSec / 0.16f).coerceIn(0f, 1f)
        val smoothT = rawT * rawT * (3f - 2f * rawT)
        val blendedStart = FbxAnimationClip.lerpPose(startPose, targetPose, smoothT)
        if (rawT >= 1f) {
          startTransitionPose = null
        }
        smoothedLocomotionPose = blendedStart
        return blendedStart
      }
      smoothedLocomotionPose = targetPose
      return targetPose
    }

    startTransitionPose = null
    if (wasMovingOnFoot) {
      wasMovingOnFoot = false
      idleTransitionActive = true
    }

    if (!idleTransitionActive || prevSmoothed == null) {
      smoothedLocomotionPose = targetPose
      return targetPose
    }

    val idleLerpAlpha = (1f - exp(-10.0f * safeDt)).coerceIn(0f, 1f)
    val lerped = FbxAnimationClip.lerpPose(prevSmoothed, targetPose, idleLerpAlpha)
    smoothedLocomotionPose = lerped
    val settled =
      abs(lerped.leftThighPitchDeg - targetPose.leftThighPitchDeg) < 0.25f &&
        abs(lerped.rightThighPitchDeg - targetPose.rightThighPitchDeg) < 0.25f &&
        abs(lerped.leftArmPitchDeg - targetPose.leftArmPitchDeg) < 0.25f &&
        abs(lerped.rightArmPitchDeg - targetPose.rightArmPitchDeg) < 0.25f &&
        abs(lerped.torsoLeanDeg - targetPose.torsoLeanDeg) < 0.2f &&
        abs(lerped.pelvisBounceY - targetPose.pelvisBounceY) < 0.002f
    if (settled) {
      idleTransitionActive = false
      smoothedLocomotionPose = targetPose
      return targetPose
    }
    return lerped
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
  private val ownsTextures: Boolean = true,
) {
  data class PreloadedGlbData(
    val sourceLabel: String,
    val parsed: ParsedGlbModel,
    val fbxClips: Map<FbxAnimKey, FbxAnimationClip>,
    val decodedBitmaps: List<Bitmap?>,
    val missingPrimaryKeys: Set<FbxAnimKey> = emptySet(),
    val isPrimaryHeroAsset: Boolean = false,
  ) {
    fun recycleBitmaps() {
      decodedBitmaps.forEach { bmp ->
        if (bmp != null && !bmp.isRecycled) bmp.recycle()
      }
    }
  }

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
  val leftHandLocalPos: FloatArray
    get() = poseWorkspace.leftHandPos

  private var needsInitialIdleUpload = false

  init {
    if (stats.rig.hasLocomotionRig && animMixer.hasClip(FbxAnimKey.IDLE)) {
      val initialPose =
        animMixer.updateAndEvaluatePose(
          dtSec = 0.016f,
          basePose = GlbCharacterPose(),
          speedNorm = 0f,
          isMovingOnFoot = false,
          isShooting = false,
          hasSpecialOverride = false,
          equippedWeapon = WeaponType.FISTS,
          aimNorm = 0f,
          inLobby = true,
        )
      poseWorkspace.evaluatePoseWithEmbeddedClip(
        pose = initialPose,
        embeddedClip = null,
        embeddedTimeSec = 0f,
        embeddedWeight = 0f,
        fbxDirectSample = animMixer.activeDirectSample,
        fbxDirectWeight = animMixer.activeDirectWeight,
        fbxPrevDirectSample = animMixer.prevDirectSample,
        fbxCrossFadeAlpha = animMixer.directCrossFadeAlpha,
      )
      needsInitialIdleUpload = true
    }
  }

  private fun flushInitialIdleUploadIfNeeded() {
    if (!needsInitialIdleUpload) return
    needsInitialIdleUpload = false
    for (i in gpuParts.indices) {
      gpuParts[i].mesh.updateVertices(poseWorkspace.partAnimatedVerts[i])
    }
  }

  val hasRunningFbxClip: Boolean
    get() = animMixer.hasClip(FbxAnimKey.RUN)

  val hasIdleFbxClip: Boolean
    get() = animMixer.hasClip(FbxAnimKey.IDLE)

  val hasRifleIdleFbxClip: Boolean
    get() = animMixer.hasClip(FbxAnimKey.RIFLE_IDLE)

  val hasCrouchOrProneFbxClip: Boolean
    get() =
      animMixer.hasClip(FbxAnimKey.CROUCH_IDLE) ||
        animMixer.hasClip(FbxAnimKey.CROUCH_RUN) ||
        animMixer.hasClip(FbxAnimKey.CROUCH_FIRE) ||
        animMixer.hasClip(FbxAnimKey.CROUCH_TO_PRONE) ||
        animMixer.hasClip(FbxAnimKey.PRONE_TO_CROUCH)

  val isDirectCrouchOrProneFbxActive: Boolean
    get() = animMixer.isDirectCrouchOrProneActive

  fun hasFbxClip(key: FbxAnimKey): Boolean = animMixer.hasClip(key)

  val currentAnimKey: FbxAnimKey?
    get() = animMixer.currentKey

  val currentFbxBlendWeight: Float
    get() = animMixer.activeBlendWeight

  fun registerDownloadedClip(key: FbxAnimKey, clip: FbxAnimationClip) {
    fbxClips[key] = clip
    animMixer.registerClip(key, clip)
  }

  /**
   * Loads `./assets/aistudio/Gunplay.fbx` (checking bundled assets and app cache),
   * strips Mixamo prefixes, and applies it to the character's AnimationMixer in LoopRepeat mode.
   */
  fun applyGunplayAnimation(
    context: Context?,
    actionsOut: MutableMap<String, FbxAnimationClip>? = null,
  ): Boolean {
    if (context == null) return false
    return try {
      val fileNames = listOf("Gunplay.fbx", "Gunplay%20(1).fbx")
      val assetPaths = fileNames.flatMap { name ->
        listOf("assets/aistudio/$name", name, "public/assets/aistudio/$name", "aistudio/$name")
      }
      var bytes: ByteArray? = null
      for (path in assetPaths) {
        bytes = runCatching { context.assets.open(path).use { it.readBytes() } }.getOrNull()
        if (bytes != null) break
      }
      if (bytes == null) {
        val fileCandidates = fileNames.flatMap { name ->
          listOf(
            File(context.filesDir, "fbx_anim_cache/$name"),
            File(context.filesDir, name),
            File(context.filesDir, "assets/aistudio/$name"),
            File(context.filesDir, "public/assets/aistudio/$name"),
          )
        }
        for (f in fileCandidates) {
          if (f.isFile && f.canRead()) {
            bytes = runCatching { f.readBytes() }.getOrNull()
            if (bytes != null) break
          }
        }
      }
      if (bytes == null || bytes.size <= 64) {
        Log.w(TAG, "Gunplay.fbx not found in assets/aistudio or cache.")
        return false
      }
      val clip = FbxAnimLoader.parseFbxBytes(bytes, fallbackName = "Gunplay.fbx")
      if (clip.orderedBones.isEmpty() || !clip.hasCurveTracks()) {
        Log.w(TAG, "Gunplay.fbx mein koi animation clip nahi mila.")
        return false
      }
      fbxClips[FbxAnimKey.GAMEPLAY] = clip
      animMixer.registerAction("gunplay", FbxAnimKey.GAMEPLAY, clip, forcePlay = true)
      actionsOut?.put("gunplay", clip)
      Log.i(TAG, "Gunplay animation character par apply ho gaya! (bones=${clip.orderedBones.size}, dur=${"%.2f".format(clip.durationSec)}s)")
      true
    } catch (t: Throwable) {
      Log.e(TAG, "Gunplay.fbx load karne mein error aaya", t)
      false
    }
  }

  /**
   * Loads `Fast_Run.fbx` from bundled assets or app cache,
   * retargets Mixamo bones onto the existing GLB skeleton, and registers it in `animMixer`
   * with smooth 0.2s fadeIn/fadeOut LoopRepeat playback.
   */
  fun applyFastRunAnimation(
    context: Context?,
    actionsOut: MutableMap<String, FbxAnimationClip>? = null,
    forcePlay: Boolean = false,
  ): Boolean {
    if (context == null) return false
    return try {
      val fileNames = listOf(
        "Fast_Run.fbx",
        "Fast%20Run%20.fbx",
        "fast_run.fbx",
        "Running (1).fbx",
        "Running%20(1).fbx",
        "running_1.fbx",
        "Running.fbx",
      )
      val assetPaths = fileNames.flatMap { name ->
        listOf(name, "assets/aistudio/$name", "public/assets/aistudio/$name", "aistudio/$name")
      }
      var bytes: ByteArray? = null
      var resolvedName = "Fast_Run.fbx"
      for (path in assetPaths) {
        bytes = runCatching { context.assets.open(path).use { it.readBytes() } }.getOrNull()
        if (bytes != null) {
          resolvedName = path.substringAfterLast('/')
          break
        }
      }
      if (bytes == null) {
        val fileCandidates = fileNames.flatMap { name ->
          listOf(
            File(context.filesDir, "fbx_anim_cache/$name"),
            File(context.filesDir, name),
            File(context.filesDir, "assets/aistudio/$name"),
            File(context.filesDir, "public/assets/aistudio/$name"),
          )
        }
        for (f in fileCandidates) {
          if (f.isFile && f.canRead()) {
            bytes = runCatching { f.readBytes() }.getOrNull()
            if (bytes != null) {
              resolvedName = f.name
              break
            }
          }
        }
      }
      if (bytes == null || bytes.size <= 64) {
        Log.w(TAG, "Fast_Run.fbx not found in assets or cache.")
        return false
      }
      val clip = FbxAnimLoader.parseFbxBytes(bytes, fallbackName = resolvedName)
      if (clip.orderedBones.isEmpty() || !clip.hasCurveTracks()) {
        Log.w(TAG, "$resolvedName contains no skeletal animation curves.")
        return false
      }
      fbxClips[FbxAnimKey.RUN] = clip
      animMixer.registerAction("run", FbxAnimKey.RUN, clip, forcePlay = forcePlay)
      actionsOut?.put("run", clip)
      Log.i(TAG, "Running animation loaded ($resolvedName, bones=${clip.orderedBones.size}, dur=${"%.2f".format(clip.durationSec)}s)")
      true
    } catch (t: Throwable) {
      Log.e(TAG, "Failed to load Fast_Run.fbx", t)
      false
    }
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
    aimPitchDeg: Float = 0f,
    muzzleFlash: Float = 0f,
    isSkydiving: Boolean = false,
    skydiveDiveBlend: Float = 0f,
    isParachuting: Boolean = false,
    parkourType: ParkourActionType? = null,
    parkourProgress: Float = 0f,
    airborneFallNorm: Float = 0f,
    jumpNorm: Float = 0f,
    jumpVelYNorm: Float = 0f,
    jumpLegLeadSign: Float = 1f,
    turnBankNorm: Float = 0f,
    landingReaction: LandingReactionType? = null,
    landingProgress: Float = 0f,
    inLobby: Boolean = false,
    isDrivingCar: Boolean = false,
    carSteerAngleRad: Float = 0f,
    activeEmote: EmoteType = EmoteType.NONE,
    extraHeadTurnYawDeg: Float = 0f,
    isThrowingGrenade: Boolean = false,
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
      needsInitialIdleUpload = false
      for (i in gpuParts.indices) {
        gpuParts[i].mesh.updateVertices(poseWorkspace.partAnimatedVerts[i])
      }
      return
    }

    val hasSwimFbx = animMixer.hasClip(FbxAnimKey.SWIM)
    val hasJumpFbx = animMixer.hasClip(FbxAnimKey.JUMP)
    val hasCrouchFbx =
      animMixer.hasClip(FbxAnimKey.CROUCH_IDLE) ||
        animMixer.hasClip(FbxAnimKey.CROUCH_RUN) ||
        animMixer.hasClip(FbxAnimKey.CROUCH_FIRE)
    val hasProneFbx = animMixer.hasClip(FbxAnimKey.CROUCH_TO_PRONE) || animMixer.hasClip(FbxAnimKey.PRONE_TO_CROUCH)
    val isCrouchPose = sitProgress >= 0.15f && proneProgress < 0.15f
    val isPronePose = proneProgress >= 0.15f
    val hasHeavyLandingOverride =
      landingReaction != null &&
        (!hasJumpFbx || landingReaction != LandingReactionType.SOFT_LAND)

    val hasHardSpecialOverride =
      fallProgress >= 0.05f ||
        isSkydiving ||
        isParachuting ||
        (isCrouchPose && !hasCrouchFbx) ||
        (isPronePose && !hasProneFbx) ||
        attackMove != null ||
        parkourType != null ||
        airborneFallNorm >= 0.1f ||
        hasHeavyLandingOverride

    val isJumpingOnFoot = !hasHardSpecialOverride && !isSwimming && jumpNorm >= 0.05f
    val hasSpecialOverride =
      hasHardSpecialOverride ||
        (isSwimming && !hasSwimFbx) ||
        (isJumpingOnFoot && !hasJumpFbx)

    val isShooting =
      !hasSpecialOverride &&
        !isSwimming &&
        !isJumpingOnFoot &&
        !isPronePose &&
        equippedWeapon != WeaponType.FISTS &&
        (muzzleFlash > 0.01f || aimNorm > 0.1f)
    val isMovingOnFoot = !hasSpecialOverride && !isSwimming && !isJumpingOnFoot && speedNorm >= RUN_STOP_SPEED_THRESHOLD
    val useFbxIdleOrRunInsteadOfProcedural =
      (hasRunningFbxClip || hasIdleFbxClip || hasRifleIdleFbxClip || hasCrouchFbx || hasProneFbx) &&
        stats.rig.hasLocomotionRig && !hasSpecialOverride && !isSwimming && !isJumpingOnFoot && !isShooting

    val basePose =
      buildHumanoidPose(
        walkCycle = if (useFbxIdleOrRunInsteadOfProcedural) 0f else walkCycle,
        speedNorm = if (useFbxIdleOrRunInsteadOfProcedural) 0f else speedNorm,
        isSprinting = if (useFbxIdleOrRunInsteadOfProcedural) false else isSprinting,
        isSwimming = isSwimming,
        fallProgress = fallProgress,
        worldTimeSec = worldTimeSec,
        sitProgress = sitProgress,
        proneProgress = proneProgress,
        attackMove = attackMove,
        attackProgress = attackProgress,
        equippedWeapon = equippedWeapon,
        aimNorm = aimNorm,
        aimPitchDeg = aimPitchDeg,
        muzzleFlash = muzzleFlash,
        isSkydiving = isSkydiving,
        skydiveDiveBlend = skydiveDiveBlend,
        isParachuting = isParachuting,
        parkourType = parkourType,
        parkourProgress = parkourProgress,
        airborneFallNorm = airborneFallNorm,
        jumpNorm = jumpNorm,
        jumpVelYNorm = jumpVelYNorm,
        jumpLegLeadSign = jumpLegLeadSign,
        turnBankNorm = if (useFbxIdleOrRunInsteadOfProcedural) 0f else turnBankNorm,
        landingReaction = landingReaction,
        landingProgress = landingProgress,
      )

    val desiredEmbeddedSlot =
      when {
        isCrouchPose && !hasCrouchFbx && embeddedClips.containsKey(EmbeddedHeroAnimSlot.SIT) -> EmbeddedHeroAnimSlot.SIT
        hasSpecialOverride || isSwimming || isJumpingOnFoot || isCrouchPose || isPronePose || activeEmote == EmoteType.SALUTE || isThrowingGrenade -> null
        isShooting && !(equippedWeapon.isMarksman && animMixer.hasClip(FbxAnimKey.SNIPER_FIRE)) && embeddedClips.containsKey(EmbeddedHeroAnimSlot.SHOOT) -> EmbeddedHeroAnimSlot.SHOOT
        isMovingOnFoot && !(hasRunningFbxClip && stats.rig.hasLocomotionRig) && embeddedClips.containsKey(EmbeddedHeroAnimSlot.RUN) -> EmbeddedHeroAnimSlot.RUN
        !isMovingOnFoot && !isShooting && !((hasIdleFbxClip || (equippedWeapon != WeaponType.FISTS && hasRifleIdleFbxClip)) && stats.rig.hasLocomotionRig) && embeddedClips.containsKey(EmbeddedHeroAnimSlot.IDLE) -> EmbeddedHeroAnimSlot.IDLE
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
          EmbeddedHeroAnimSlot.RUN -> {
            val clipDur = desiredClip.durationSec.coerceAtLeast(0.25f)
            val targetHz = 1.15f + speedNorm.coerceIn(0f, 1.35f) * (RUN_CYCLE_HZ - 1.15f)
            (clipDur * targetHz).coerceIn(0.60f, 3.10f)
          }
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
          activeEmote = activeEmote,
          turnBankNorm = turnBankNorm,
          isSwimming = isSwimming,
          isJumping = isJumpingOnFoot,
          jumpVelYNorm = jumpVelYNorm,
          isCrouching = isCrouchPose,
          isProne = isPronePose,
          isThrowingGrenade = isThrowingGrenade,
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
      fbxDirectSample = if (stats.rig.hasLocomotionRig) animMixer.activeDirectSample else null,
      fbxDirectWeight = if (stats.rig.hasLocomotionRig) animMixer.activeDirectWeight else 0f,
      fbxPrevDirectSample = if (stats.rig.hasLocomotionRig) animMixer.prevDirectSample else null,
      fbxCrossFadeAlpha = if (stats.rig.hasLocomotionRig) animMixer.directCrossFadeAlpha else 1f,
      extraHeadTurnYawDeg = extraHeadTurnYawDeg,
    )
    needsInitialIdleUpload = false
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
      if (part.material.doubleSided) {
        GLES20.glDisable(GLES20.GL_CULL_FACE)
      }
      part.mesh.draw()
      if (part.material.doubleSided) {
        GLES20.glEnable(GLES20.GL_CULL_FACE)
      }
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
    flushInitialIdleUploadIfNeeded()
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

  /** Draws raw animated part geometry with the currently bound shader (used for startup dual-rim lighting). */
  fun drawGeometryOnly() {
    flushInitialIdleUploadIfNeeded()
    for (part in gpuParts) {
      if (part.material.doubleSided) {
        GLES20.glDisable(GLES20.GL_CULL_FACE)
      }
      part.mesh.draw()
      if (part.material.doubleSided) {
        GLES20.glEnable(GLES20.GL_CULL_FACE)
      }
    }
  }

  fun drawLitWithAppearance(
    baseMatrix: FloatArray,
    appearance: CharacterAppearance,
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
    flushInitialIdleUploadIfNeeded()
    System.arraycopy(baseMatrix, 0, modelMat, 0, 16)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)

    val skinTint =
      floatArrayOf(
        (0.74f + appearance.skinColor[0] * 0.26f).coerceIn(0f, 1.05f),
        (0.74f + appearance.skinColor[1] * 0.26f).coerceIn(0f, 1.05f),
        (0.74f + appearance.skinColor[2] * 0.26f).coerceIn(0f, 1.05f),
      )

    for (idx in gpuParts.indices) {
      val part = gpuParts[idx]
      val mat = part.material
      if (mat.doubleSided) {
        GLES20.glDisable(GLES20.GL_CULL_FACE)
      }

      val slot = mat.outfitSlot
      val undersuitTint =
        appearance.vestColor?.let { v ->
          floatArrayOf(
            (v[0] * 0.28f + 0.08f).coerceIn(0f, 1f),
            (v[1] * 0.28f + 0.08f).coerceIn(0f, 1f),
            (v[2] * 0.28f + 0.10f).coerceIn(0f, 1f),
          )
        } ?: floatArrayOf(0.14f, 0.15f, 0.19f)

      val (partColor, texMode, surfaceType) =
        when (slot) {
          GlbOutfitSlot.SHOES -> Triple(appearance.shoeColor, 2f, MaterialSurface.CLOTH.id)
          GlbOutfitSlot.TUNIC -> Triple(appearance.tunicColor, 2f, MaterialSurface.CLOTH.id)
          GlbOutfitSlot.PANTS -> Triple(appearance.pantsColor, 2f, MaterialSurface.CLOTH.id)
          GlbOutfitSlot.VEST -> Triple(appearance.vestColor ?: appearance.tunicColor, 2f, MaterialSurface.CLOTH.id)
          GlbOutfitSlot.HEADGEAR -> Triple(appearance.headgearColor, 2f, MaterialSurface.CLOTH.id)
          GlbOutfitSlot.SKIN -> Triple(skinTint, 1f, MaterialSurface.SKIN.id)
          GlbOutfitSlot.UNDERSUIT -> Triple(undersuitTint, 2f, MaterialSurface.CLOTH.id)
          GlbOutfitSlot.KEEP_ORIGINAL -> Triple(mat.baseColor, 1f, MaterialSurface.SKIN.id)
          null ->
            when (idx) {
              0 -> Triple(appearance.shoeColor, 2f, MaterialSurface.CLOTH.id)
              1 -> Triple(appearance.tunicColor, 2f, MaterialSurface.CLOTH.id)
              2 -> Triple(appearance.pantsColor, 2f, MaterialSurface.CLOTH.id)
              3 -> Triple(appearance.vestColor ?: appearance.tunicColor, 2f, MaterialSurface.CLOTH.id)
              4 -> Triple(appearance.headgearColor, 2f, MaterialSurface.CLOTH.id)
              5 -> Triple(skinTint, 1f, MaterialSurface.SKIN.id)
              else -> Triple(appearance.tunicColor, 2f, MaterialSurface.CLOTH.id)
            }
        }

      GLES20.glUniform3fv(uBaseColor, 1, partColor, 0)
      GLES20.glUniform1i(uMaterialType, surfaceType)
      GLES20.glUniform1f(uEmissive, mat.emissive)
      GLES20.glUniform1f(uMetallic, mat.metallic)
      GLES20.glUniform1f(uRoughness, mat.roughness)
      GLES20.glUniform1f(uAlpha, mat.baseColor.getOrElse(3) { 1f })

      if (part.textureId != 0 && uUseBaseTex >= 0 && uBaseTex >= 0) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, part.textureId)
        GLES20.glUniform1i(uBaseTex, 1)
        GLES20.glUniform1f(uUseBaseTex, texMode)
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

  fun createSharedOutfitClone(): GlbGpuModel {
    val isDynamic =
      stats.rig.hasLocomotionRig ||
        stats.animations.any { it.hasDynamicMotion && it.durationSec >= 0.15f }
    val clonedParts =
      stats.parts.mapIndexed { idx, parsedPart ->
        val sharedTexId = gpuParts.getOrNull(idx)?.textureId ?: textureIds.getOrElse(parsedPart.material.baseColorImageIndex) { 0 }
        GpuPart(
          mesh = Mesh(parsedPart.vertices, parsedPart.indices, isDynamic = isDynamic),
          material = parsedPart.material,
          textureId = sharedTexId,
        )
      }
    return GlbGpuModel(
      gpuParts = clonedParts,
      textureIds = textureIds,
      stats = stats,
      fbxClips = fbxClips,
      isPrimaryHeroAsset = isPrimaryHeroAsset,
      ownsTextures = false,
    )
  }

  fun release() {
    for (part in gpuParts) {
      part.mesh.release()
    }
    if (ownsTextures) {
      val nonZero = textureIds.filter { it != 0 }.toIntArray()
      if (nonZero.isNotEmpty()) {
        GLES20.glDeleteTextures(nonZero.size, nonZero, 0)
      }
    }
  }

  companion object {
    private const val TAG = "ViceGlbLoader"
    @Volatile
    private var cachedLocalFbxClips: Pair<Map<FbxAnimKey, FbxAnimationClip>, Set<FbxAnimKey>>? = null
    private val localFbxCacheLock = Any()
    const val PRIMARY_HERO_GLB_ASSET = "/cyber_male_charector.glb"
    const val SHIFU_FF_GLB_ASSET = "/freefire_3d_model_shifu_ff.glb"
    const val NEYMAR_GLB_ASSET = "/neymar_runing.glb"
    // Slightly more compact natural human stature (~1.34 m tall, ~150-155 px x 60-65 px on screen with natural human proportions)
    const val TARGET_HERO_HEIGHT_METERS = 1.34f
    // Exact Free Fire reference video running biomechanics:
    // Natural 1.92 cycles/s (0.52 s/cycle) athletic sprint cadence at 4.2 m/s, unified 12.5 deg pelvis/kamar +
    // 17.5 deg spine (~30 deg continuous forward diagonal), fluid ±12 deg counter-twist, wide scissor stride
    // with high rear heel kick, and dynamic elbows (-112 deg forward chest fold opening to -40 deg on back-swing).
    const val RUN_STOP_SPEED_THRESHOLD = 0.10f
    const val RUN_SPEED_MPS = 4.2f
    const val RUN_CYCLE_DURATION_SEC = 0.52f
    const val RUN_CYCLE_HZ = 1.92f
    const val RUN_MAX_FOOT_SEPARATION_METERS = 0.96f
    const val RUN_LEG_SWING_ANGLE_DEG = 58f
    const val RUN_ARM_SWING_ANGLE_DEG = 38f
    const val RUN_ELBOW_BEND_DEG = 102f
    const val RUN_PELVIS_LEAN_DEG = 14.5f
    const val RUN_FORWARD_LEAN_DEG = 20.5f
    const val RUN_TORSO_TWIST_DEG = 0.0f
    const val RUN_TURN_TILT_DEG = 6.0f
    const val RUN_TURN_TILT_LERP_60FPS = 0.15f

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
      val roadVibration = sin(worldTimeSec * 16f) * 0.55f * speedNorm.coerceIn(0f, 1f)
      return GlbCharacterPose(
        pelvisBounceY = 0f,
        pelvisSwayX = 0f,
        pelvisYawDeg = 0f,
        pelvisRollDeg = 0f,
        rootPitchDeg = 0f,
        torsoYawDeg = steerDeg * 0.16f,
        torsoLeanDeg = -18f + subtleBreath * 0.6f + roadVibration,
        headPitchDeg = 14.5f + subtleBreath * 0.7f,
        headYawDeg = steerDeg * 0.42f,
        leftThighPitchDeg = -86f,
        leftKneeBendDeg = 82f,
        leftAnklePitchDeg = 8f,
        rightThighPitchDeg = -86f,
        rightThighOutDeg = 3f,
        rightKneeBendDeg = 82f,
        rightAnklePitchDeg = 10f,
        leftArmPitchDeg = -50f + steerDeg * 0.50f,
        leftArmOutDeg = 10f,
        leftForearmBendDeg = -36f,
        rightArmPitchDeg = -50f - steerDeg * 0.50f,
        rightArmOutDeg = 10f,
        rightForearmBendDeg = -36f,
      )
    }

    fun computeDualHandGunSocket(
      outLocalMatrix: FloatArray,
      rightHandPos: FloatArray,
      leftHandPos: FloatArray,
      weapon: WeaponType,
      aimNorm: Float,
      recoilNorm: Float = 0f,
    ) {
      val rx = rightHandPos[0]
      val ry = rightHandPos[1]
      val rz = rightHandPos[2]
      val lx = leftHandPos[0]
      val ly = leftHandPos[1]
      val lz = leftHandPos[2]

      var dx = lx - rx
      var dy = ly - ry
      var dz = lz - rz
      val dLen = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
      if (dLen > 1e-4f) {
        dx /= dLen
        dy /= dLen
        dz /= dLen
      } else {
        dx = 0.78f
        dy = -0.52f
        dz = 0.34f
      }
      if (dz < 0.16f) {
        dz = 0.24f
        val rLen = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-4f)
        dx /= rLen
        dy /= rLen
        dz /= rLen
      }

      val aim = aimNorm.coerceIn(0f, 1f)
      // Always track the true dual-palm vector (rear rightHandPos -> front leftHandPos) so both hands stay
      // physically attached to the gun's rear grip and front barrel during idle, walking, AND firing.
      var fx = dx
      var fy = dy + recoilNorm * 0.06f * aim
      var fz = dz
      if (aim > 0.5f && fz < 0.75f) {
        fx *= (1f - aim * 0.55f)
        fz = max(fz, 0.90f)
      }
      val fLen = kotlin.math.sqrt(fx * fx + fy * fy + fz * fz).coerceAtLeast(1e-4f)
      fx /= fLen
      fy /= fLen
      fz /= fLen

      val ux = -0.14f * (1f - aim)
      val uy = 1.0f
      val uz = 0.0f

      var xx = uy * fz - uz * fy
      var xy = uz * fx - ux * fz
      var xz = ux * fy - uy * fx
      val xLen = kotlin.math.sqrt(xx * xx + xy * xy + xz * xz).coerceAtLeast(1e-4f)
      xx /= xLen
      xy /= xLen
      xz /= xLen

      var yx = fy * xz - fz * xy
      var yy = fz * xx - fx * xz
      var yz = fx * xy - fy * xx
      val yLen = kotlin.math.sqrt(yx * yx + yy * yy + yz * yz).coerceAtLeast(1e-4f)
      yx /= yLen
      yy /= yLen
      yz /= yLen

      val spec = com.example.game.state.WeaponSpecConfig.byWeaponType(weapon)
      val compactBodyScale = TARGET_HERO_HEIGHT_METERS / 1.76f
      val gunScale =
        compactBodyScale *
          when (spec.holdStyle) {
            com.example.game.state.WeaponHoldStyle.MELEE -> 1.0f
            com.example.game.state.WeaponHoldStyle.LMG -> 0.96f
            com.example.game.state.WeaponHoldStyle.RIFLE -> 0.94f
            com.example.game.state.WeaponHoldStyle.SMG -> 0.92f
          }

      // Anchor gun-local rear pistol grip (origin from WeaponModelSpec) inside rightHandPos palm center,
      // biasing foregrip height/reach gently per weapon's leftGrip specs and holdStyle.
      val modelSpec = spec.model
      val rearGripZ =
        when (spec.holdStyle) {
          com.example.game.state.WeaponHoldStyle.LMG -> 0.010f
          com.example.game.state.WeaponHoldStyle.SMG -> 0.016f
          else -> 0.012f
        }
      val gripVerticalBias =
        if (modelSpec != null) ((modelSpec.leftGripHeightFrac - modelSpec.gripHeightFrac) * 0.045f).coerceIn(-0.024f, 0.024f)
        else 0f
      val rearGripY = -0.016f + gripVerticalBias
      val ax = rx - fx * rearGripZ * gunScale - yx * rearGripY * gunScale
      val ay = ry - fy * rearGripZ * gunScale - yy * rearGripY * gunScale
      val az = rz - fz * rearGripZ * gunScale - yz * rearGripY * gunScale

      outLocalMatrix[0] = xx * gunScale
      outLocalMatrix[1] = xy * gunScale
      outLocalMatrix[2] = xz * gunScale
      outLocalMatrix[3] = 0f
      outLocalMatrix[4] = yx * gunScale
      outLocalMatrix[5] = yy * gunScale
      outLocalMatrix[6] = yz * gunScale
      outLocalMatrix[7] = 0f
      outLocalMatrix[8] = fx * gunScale
      outLocalMatrix[9] = fy * gunScale
      outLocalMatrix[10] = fz * gunScale
      outLocalMatrix[11] = 0f
      outLocalMatrix[12] = ax
      outLocalMatrix[13] = ay
      outLocalMatrix[14] = az
      outLocalMatrix[15] = 1f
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
        // Seat cushion top sits around local y=0.36m; lower & scale hero so head stays safely below the ~1.22m GT roof
        Matrix.translateM(outMatrix, 0, -0.35f, -0.17f, -0.22f)
        Matrix.scaleM(outMatrix, 0, 0.80f, 0.80f, 0.80f)
      } else {
        Matrix.translateM(outMatrix, 0, -0.35f, -0.08f, -0.22f)
        Matrix.scaleM(outMatrix, 0, 0.70f, 0.70f, 0.70f)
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
      aimPitchDeg: Float = 0f,
      muzzleFlash: Float = 0f,
      isSkydiving: Boolean = false,
      skydiveDiveBlend: Float = 0f,
      isParachuting: Boolean = false,
      parkourType: ParkourActionType? = null,
      parkourProgress: Float = 0f,
      airborneFallNorm: Float = 0f,
      jumpNorm: Float = 0f,
      jumpVelYNorm: Float = 0f,
      jumpLegLeadSign: Float = 1f,
      turnBankNorm: Float = 0f,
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
      // Classic Battle Royale locomotion: graduated Walk (speed <= 0.58) -> Athletic Sprint (speed -> 1.0)
      val runAmp =
        when {
          clampedSpeed <= 0f -> 0f
          clampedSpeed <= 0.55f -> (clampedSpeed / 0.55f).coerceIn(0f, 1f) * 0.92f
          else -> (0.92f + ((clampedSpeed - 0.55f) / 0.45f).coerceIn(0f, 1f) * 0.08f).coerceAtMost(1.0f)
        }
      val sprintBlendRaw =
        if (isSprinting) ((clampedSpeed - 0.55f) / 0.35f).coerceIn(0f, 1f)
        else ((clampedSpeed - 0.72f) / 0.28f).coerceIn(0f, 1f)
      val runStyle = sprintBlendRaw * sprintBlendRaw * (3f - 2f * sprintBlendRaw)
      val jumpP =
        if (activeOverride || isSwimming || isSkydiving || isParachuting || fallProgress > 0.05f || sitProgress > 0.1f) 0f
        else jumpNorm.coerceIn(0f, 1f) * (1f - airborneFallNorm.coerceIn(0f, 1f))
      val descentPrepare = ((-jumpVelYNorm - 0.35f) / 0.65f).coerceIn(0f, 1f)
      val turnBank = turnBankNorm.coerceIn(-1f, 1f)
      val runLeanWeight = (clampedSpeed / 0.45f).coerceIn(0f, 1f)
      val idleFactor =
        if (activeOverride) 0f
        else ((1f - (clampedSpeed / 0.55f).coerceIn(0f, 1f)) * (1f - sitProgress * 0.5f) * (1f - jumpP)).coerceIn(0f, 1f)
      val strikeCurve =
        if (attackMove != null) sin(attackProgress.coerceIn(0f, 1f) * PI.toFloat()) else 0f
      val breath = sin(worldTimeSec * 2.2f)
      val stridePhase2 = walkCycle * 2f
      val flightWave = 0.5f - 0.5f * cos(stridePhase2 - 0.30f)

      val runBounceY =
        if (isSwimming || fallProgress > 0.1f || sitProgress > 0.1f || activeOverride || airborneFallNorm > 0.1f) 0f
        else -0.014f * runAmp * (1f - jumpP) + breath * 0.0025f * idleFactor
      val bounceY = runBounceY + 0.038f * jumpP * (1f - descentPrepare * 0.65f) - 0.050f * softLandCurve
      val pelvisSwayX = sin(worldTimeSec * 0.9f) * 0.003f * idleFactor
      val pelvisSurgeZ = 0f
      val pelvisRollDeg =
        sin(worldTimeSec * 0.9f) * 0.35f * idleFactor -
          turnBank * 2.2f * (1f - jumpP * 0.6f) +
          (if (isVaulting) 20f * vaultCurve else 0f) +
          (if (attackMove == CombatMoveType.KICK_ROUNDHOUSE) -16f * strikeCurve else 0f)
      val pelvisYawDeg =
        if (attackMove == CombatMoveType.KICK_ROUNDHOUSE) -46f * strikeCurve else 0f

      val attackTorsoYaw =
        when (attackMove) {
          CombatMoveType.PUNCH_JAB -> -26f * strikeCurve
          CombatMoveType.PUNCH_HOOK -> -48f * strikeCurve
          CombatMoveType.PUNCH_UPPERCUT -> -22f * strikeCurve
          CombatMoveType.KICK_FRONT -> 12f * strikeCurve
          CombatMoveType.KICK_ROUNDHOUSE -> 32f * strikeCurve
          null -> 0f
        }
      val aimBlendGlobal = if (equippedWeapon != WeaponType.FISTS) aimNorm.coerceIn(0f, 1f) else 0f
      val aimTorsoYaw =
        if (equippedWeapon != WeaponType.FISTS && attackMove == null) -13f * aimBlendGlobal
        else 0f
      val gunYawDamp = if (equippedWeapon != WeaponType.FISTS && aimBlendGlobal < 0.15f) 0.55f else 1.0f
      val torsoYawDeg =
        sin(walkCycle) * RUN_TORSO_TWIST_DEG * runAmp * (1f - jumpP * 0.7f) * gunYawDamp +
          turnBank * 4.5f * (1f - jumpP * 0.5f) +
          attackTorsoYaw +
          aimTorsoYaw
      val torsoRollDeg =
        (-turnBank * RUN_TURN_TILT_DEG * (1f - jumpP * 0.5f)) *
          (1f - sitProgress * 0.8f) *
          (1f - fallProgress)

      val recoilTorsoKick = muzzleFlash.coerceIn(0f, 1f) * 2.8f * aimBlendGlobal
      val idleTorsoLean = 0.8f + breath * 0.45f + 9f * softLandCurve
      // Unified Free Fire video forward lean: kamar/pelvis tilts 12.5° + spine curves 17.5° (~30° continuous diagonal), rock-steady
      val runRootPitchTarget = 4.5f * (1f - runStyle) + RUN_PELVIS_LEAN_DEG * runStyle
      val pelvisRunPitchDeg =
        if (activeOverride || isSwimming || isSkydiving || isParachuting || fallProgress > 0.01f || sitProgress > 0.05f || proneProgress > 0.05f) 0f
        else runRootPitchTarget * runLeanWeight * (1f - jumpP) * (1f - airborneFallNorm)
      val targetRunLean =
        (7.5f * (1f - runStyle) + RUN_FORWARD_LEAN_DEG * runStyle) +
          7f * softLandCurve
      val jumpTorsoLean = 7.0f - jumpVelYNorm.coerceIn(-1f, 1f) * 2.0f + descentPrepare * 4.5f
      val clampedAimPitchDeg = aimPitchDeg.coerceIn(-48f, 58f)
      val aimTorsoPitchComp = if (aimBlendGlobal > 0.05f) -clampedAimPitchDeg * 0.20f * aimBlendGlobal else 0f
      val baseGroundLean =
        if (isSprinting || clampedSpeed > 0.05f) {
          idleTorsoLean * (1f - runLeanWeight) + targetRunLean * runLeanWeight + (if (aimBlendGlobal > 0.05f) 2.5f * aimBlendGlobal else 0f) + aimTorsoPitchComp - recoilTorsoKick
        } else if (aimBlendGlobal > 0.05f) {
          8.5f * aimBlendGlobal + aimTorsoPitchComp - recoilTorsoKick
        } else {
          idleTorsoLean
        }
      val diveP = if (isSkydiving) skydiveDiveBlend.coerceIn(0f, 1f) else 0f
      val torsoLeanDeg =
        when {
          fallProgress > 0.01f -> 0f
          isSkydiving -> 14f * (1f - diveP) + 2f * diveP
          isParachuting -> 8f + sin(worldTimeSec * 2.2f) * 3f
          isClimbing -> if (parkourP <= 0.45f) 10f + (parkourP / 0.45f) * 18f else 28f * (1f - ((parkourP - 0.45f) / 0.55f))
          isVaulting -> 34f * vaultCurve
          isHardStagger -> 36f * staggerCurve
          airborneFallNorm > 0.05f -> -10f * airborneFallNorm + baseGroundLean * (1f - airborneFallNorm)
          isSwimming -> 18f
          attackMove == CombatMoveType.PUNCH_UPPERCUT -> 10f * strikeCurve
          attackMove != null && attackMove.isKick -> -14f * strikeCurve
          sitProgress > 0.05f -> 4.5f * sitProgress + breath * 0.8f
          jumpP > 0.02f -> baseGroundLean * (1f - jumpP) + jumpTorsoLean * jumpP
          else -> baseGroundLean
        }

      val proneP = proneProgress.coerceIn(0f, 1f)
      val rootPitchDeg =
        when {
          fallProgress > 0.01f -> -fallProgress * 86f
          isSkydiving ->
            (72f + sin(worldTimeSec * 4.5f) * 3.5f) * (1f - diveP) +
              (156f + sin(worldTimeSec * 9.5f) * 2.2f) * diveP
          isSwimming -> 44f
          proneP > 0.01f -> 84f * proneP
          else -> pelvisRunPitchDeg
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
            val glideThigh = 16f + sin(worldTimeSec * 6.5f + s * 1.4f) * 14f
            val glideKnee = 38f + cos(worldTimeSec * 6.5f + s) * 14f
            // Head-first dive: both legs straight & pointing skyward with subtle wind flutter
            val diveThigh = 2f + sin(worldTimeSec * 11f + s) * 2.5f
            val diveKnee = 6f + cos(worldTimeSec * 11f + s) * 2f
            thighPitch = glideThigh * (1f - diveP) + diveThigh * diveP
            kneeBend = glideKnee * (1f - diveP) + diveKnee * diveP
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
            // Exact Free Fire screenshot stride (pure C∞ harmonic — zero slope kink, zero jatka):
            // - Rear push-off (sin = -1): long straight trailing leg (+48° world thigh, ~14° straight knee)
            // - Front high-knee (sin = +1): thigh driven high forward (-60° world) with knee tightly tucked (~104°)
            val worldFrontAmp = 28.0f + (RUN_LEG_SWING_ANGLE_DEG - 28.0f) * runStyle // 58° at sprint
            val worldRearAmp = 22.0f + (46.0f - 22.0f) * runStyle // 46° at sprint
            val legHalfRange = (worldFrontAmp + worldRearAmp) * 0.5f
            val legFrontBias = (worldFrontAmp - worldRearAmp) * 0.5f
            val s = sin(phase)
            val c = cos(phase)
            val worldThighDeg = (-legHalfRange * s - legFrontBias) * runAmp
            val runThigh = (worldThighDeg - pelvisRunPitchDeg).coerceIn(-78.0f, 38.0f)
            val kneeBase = 24.0f + 32.0f * runStyle // 56°
            val kneeSinAmp = 8.0f + 8.0f * runStyle // 16° -> 93° tucked front photo pose, 19° straight rear push-off
            val kneeCosAmp = 18.0f + 18.0f * runStyle // 36° -> 92° tucked swing-through, 20° smooth stance contact
            val runKnee =
              (10.0f * (1f - runAmp) + (kneeBase + kneeSinAmp * s + kneeCosAmp * c) * runAmp + 26f * softLandCurve)
                .coerceIn(14f, 108f)
            if (jumpP > 0.02f) {
              val legSideSign = if (isRight) 1f else -1f
              val isLeadLeg = legSideSign * jumpLegLeadSign > 0f
              val jumpThigh =
                if (isLeadLeg) -58f + descentPrepare * 18f
                else 28f - descentPrepare * 16f
              val jumpKnee =
                if (isLeadLeg) 82f - descentPrepare * 26f
                else 70f - descentPrepare * 24f
              thighPitch = runThigh * (1f - jumpP) + jumpThigh * jumpP
              kneeBend = runKnee * (1f - jumpP) + jumpKnee * jumpP
            } else {
              thighPitch = runThigh
              kneeBend = runKnee
            }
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
        val smoothRunAnkle = (14.0f - 4.0f * sin(phase) + 16.0f * cos(phase)) * runAmp * (1f - jumpP)
        val jumpAnkle = if (jumpP > 0.02f) 10f * jumpP else 0f
        val softLandAnkle = -10f * softLandCurve
        val ankle = (((smoothRunAnkle + jumpAnkle + softLandAnkle) * (1f - sitProgress)) * (1f - proneP) + (38f * proneP)).coerceIn(-20f, 38f)
        return Triple(finalThigh, finalKnee, ankle)
      }

      val (lThigh, lKnee, lAnkle) = calcLeg(walkCycle, isRight = false)
      val (rThigh, rKnee, rAnkle) = calcLeg(walkCycle + PI.toFloat(), isRight = true)
      val rThighOut = if (attackMove == CombatMoveType.KICK_ROUNDHOUSE) 34f * strikeCurve else 0f
      val thighAdduct =
        if (isSkydiving && diveP > 0.01f) {
          4.5f * diveP
        } else if (
          attackMove != CombatMoveType.KICK_ROUNDHOUSE &&
          !isSkydiving &&
          !isParachuting &&
          !isSwimming &&
          fallProgress < 0.05f &&
          sitProgress < 0.05f &&
          proneP < 0.05f
        ) {
          ((3.8f + 2.6f * runStyle) * runAmp + 4.2f * idleFactor) * (1f - jumpP)
        } else {
          0f
        }

      // Arms (opposite swing to legs: L arm swings opposite to L leg -> +sin(walkCycle))
      data class ArmAngles(
        val pitch: Float,
        val out: Float,
        val armYaw: Float,
        val forearmBend: Float,
        val forearmYaw: Float,
      )

      fun calcArm(legPhase: Float, isRight: Boolean): ArmAngles {
        var armPitch: Float
        var armOut = 3f
        var armYaw = 0f
        var forearmBend: Float
        var forearmYaw = 0f
        // Forward arm swing occurs when sin(legPhase) < 0 (armPitch < 0)
        val forwardArmSwing = max(0f, -sin(legPhase))
        val sideSign = if (isRight) 1f else -1f
        when {
          fallProgress > 0.1f -> {
            armPitch = -20f * fallProgress
            armOut = 18f * fallProgress
            forearmBend = -18f * fallProgress
          }
          isSkydiving -> {
            val s = if (isRight) 1f else -1f
            val glidePitch = -32f + sin(worldTimeSec * 5.2f + s) * 14f
            val glideOut = 42f
            val glideForearm = -28f
            // Head-first dive: both hands/arms tucked tight close along the body sides
            val divePitch = 8f + sin(worldTimeSec * 10f + s) * 2f
            val diveOut = 1.5f
            val diveForearm = -8f
            armPitch = glidePitch * (1f - diveP) + divePitch * diveP
            armOut = glideOut * (1f - diveP) + diveOut * diveP
            armYaw = sideSign * (4f * diveP)
            forearmBend = glideForearm * (1f - diveP) + diveForearm * diveP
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
            // Exact Free Fire screenshot arm pump (pure C∞ sinusoidal — zero mid-swing snap/jatka):
            // Front arm folds at chest (-102°); back arm sweeps sleek & nearly straight behind hip (-26°)!
            val armSwingAmp = 18.0f + (RUN_ARM_SWING_ANGLE_DEG - 18.0f) * runStyle
            val totalRunBodyLean = (torsoLeanDeg + pelvisRunPitchDeg).coerceAtLeast(0f)
            val leanArmComp = (-totalRunBodyLean + 6.5f) * runLeanWeight * (1f - jumpP) * (1f - airborneFallNorm)
            val runPitch =
              ((sin(legPhase) * armSwingAmp) * runAmp)
                .coerceIn(-RUN_ARM_SWING_ANGLE_DEG, RUN_ARM_SWING_ANGLE_DEG) + leanArmComp + breath * 1.1f * idleFactor
            // Pure sinusoidal fwd01: 1 at peak forward arm swing (sin = -1), 0 at peak back-swing (sin = +1)
            val fwd01 = ((-sin(legPhase)) * 0.5f + 0.5f).coerceIn(0f, 1f)
            val runOut =
              5.5f * (1f - runAmp) +
                (8.8f * (1f - fwd01) + 5.5f * fwd01) * (0.65f + 0.35f * runStyle) * runAmp
            val runYaw = sideSign * (1.0f * (1f - fwd01) + (5.5f + 2.5f * runStyle) * fwd01) * runAmp
            val openBackElbow = -22.0f * (1f - runStyle) + (-26.0f) * runStyle
            val foldFrontElbow = -64.0f * (1f - runStyle) + (-RUN_ELBOW_BEND_DEG) * runStyle
            val dynamicRunElbow = openBackElbow * (1f - fwd01) + foldFrontElbow * fwd01
            val runForearmBend = -10.0f * (1f - runAmp) + dynamicRunElbow * runAmp
            val runForearmYaw = sideSign * (2.0f * (1f - fwd01) + (7.5f + 4.5f * runStyle) * fwd01) * runAmp
            if (jumpP > 0.02f) {
              // Signature Free Fire jump pose (00:03): wide wing-like outward-downward arm flare for air balance
              val jumpPitch = -14f + jumpVelYNorm.coerceIn(-1f, 1f) * 5f + descentPrepare * 8f
              val jumpOut = 60f - descentPrepare * 16f
              val jumpArmYaw = sideSign * 12f
              val jumpForearmBend = -22f
              val jumpForearmYaw = sideSign * 4f
              armPitch = runPitch * (1f - jumpP) + jumpPitch * jumpP
              armOut = runOut * (1f - jumpP) + jumpOut * jumpP
              armYaw = runYaw * (1f - jumpP) + jumpArmYaw * jumpP
              forearmBend = runForearmBend * (1f - jumpP) + jumpForearmBend * jumpP
              forearmYaw = runForearmYaw * (1f - jumpP) + jumpForearmYaw * jumpP
            } else {
              armPitch = runPitch
              armOut = runOut
              armYaw = runYaw
              forearmBend = runForearmBend
              forearmYaw = runForearmYaw
            }
          }
        }

        // Tactical two-handed cross-chest carry, dedicated gun-running pump, & shoulder-level firing stance
        if (equippedWeapon != WeaponType.FISTS && fallProgress < 0.1f && !isSkydiving && !isParachuting && !isCombatRoll) {
          val recoil = muzzleFlash * 12f
          val aimBlend = aimNorm.coerceIn(0f, 1f)
          val gunStridePump = sin(walkCycle) * (4.5f + 4.5f * runStyle) * runAmp * (1f - jumpP)
          val gunElbowPump = sin(walkCycle + 0.4f) * 5.0f * runStyle * runAmp * (1f - jumpP)
          val isPistol = equippedWeapon == WeaponType.CLASSIC_GUN
          val idleBreath = breath * 1.0f * idleFactor
          // Counter-pitch gun arms upward smoothly for the unified forward running lean so weapon stays aimed ahead
          val extraLeanAbove16 = (torsoLeanDeg + pelvisRunPitchDeg - 16f).coerceAtLeast(0f)
          val gunCarryLeanComp = -extraLeanAbove16 * 0.62f
          val gunAimLeanComp = -extraLeanAbove16 * 0.90f
          if (isRight) {
            val sprintCarryPitch = if (isPistol) -34f else -31f
            val carryPitch = (-28f * (1f - runStyle) + sprintCarryPitch * runStyle) + gunCarryLeanComp + gunStridePump + idleBreath - jumpP * 8f
            val carryBend = (-92f * (1f - runStyle) + -96f * runStyle) - abs(sin(walkCycle)) * 4f * runAmp * (1f - jumpP) + gunElbowPump
            val carryOut = (3.0f - 1.0f * runStyle) + jumpP * 4f
            val carryArmYaw = 11f + 2f * runStyle
            val carryForeYaw = 22f + 2f * runStyle

            // Shoulder-level trigger hand with snappy per-shot recoil kick & exact 3D vertical aim pitch
            val aimPitch = -62f + gunAimLeanComp - clampedAimPitchDeg + recoil * 1.25f + gunStridePump * 0.25f
            val aimBend = -60f - recoil * 0.55f
            val aimOut = 4.0f
            val aimArmYaw = 16f
            val aimForeYaw = 22f

            armPitch = carryPitch * (1f - aimBlend) + aimPitch * aimBlend
            forearmBend = carryBend * (1f - aimBlend) + aimBend * aimBlend
            armOut = carryOut * (1f - aimBlend) + aimOut * aimBlend
            armYaw = carryArmYaw * (1f - aimBlend) + aimArmYaw * aimBlend
            forearmYaw = carryForeYaw * (1f - aimBlend) + aimForeYaw * aimBlend
          } else {
            val carryPitch = (-32f * (1f - runStyle) + -36f * runStyle) + gunCarryLeanComp - gunStridePump * 0.72f + idleBreath - jumpP * 8f
            val carryBend = (-58f * (1f - runStyle) + -66f * runStyle) - abs(sin(walkCycle)) * 4f * runAmp * (1f - jumpP) - gunElbowPump * 0.6f
            val carryOut = (1.5f - 0.5f * runStyle) + jumpP * 4f
            val carryArmYaw = -10f - 2f * runStyle
            val carryForeYaw = -18f - 2f * runStyle

            // Front support hand extended under barrel/foregrip aligned with shoulder aim & vertical elevation
            val aimPitch = -84f + gunAimLeanComp - clampedAimPitchDeg * 0.92f + recoil * 0.75f - gunStridePump * 0.2f
            val aimBend = -14f
            val aimOut = 4.5f
            val aimArmYaw = -18f
            val aimForeYaw = -10f

            armPitch = carryPitch * (1f - aimBlend) + aimPitch * aimBlend
            forearmBend = carryBend * (1f - aimBlend) + aimBend * aimBlend
            armOut = carryOut * (1f - aimBlend) + aimOut * aimBlend
            armYaw = carryArmYaw * (1f - aimBlend) + aimArmYaw * aimBlend
            forearmYaw = carryForeYaw * (1f - aimBlend) + aimForeYaw * aimBlend
          }
        }

        if (sitProgress > 0.05f && !isRight && aimNorm < 0.1f && equippedWeapon == WeaponType.FISTS) {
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
          armYaw *= (1f - proneP)
          forearmYaw *= (1f - proneP)
        }

        return ArmAngles(armPitch, armOut, armYaw, forearmBend, forearmYaw)
      }

      val lAngles = calcArm(walkCycle, isRight = false)
      val rAngles = calcArm(walkCycle + PI.toFloat(), isRight = true)

      val totalForwardLean = torsoLeanDeg + pelvisRunPitchDeg
      val runningMotionMask =
        if (activeOverride || isSwimming || isSkydiving || isParachuting || fallProgress > 0.05f || sitProgress > 0.05f || proneP > 0.05f) 0f
        else runAmp * (1f - jumpP) * (1f - airborneFallNorm)
      val runNeckPitch = (1.6f + 1.8f * runStyle) * runLeanWeight * (1f - jumpP) * (1f - airborneFallNorm) * (1f - proneP) *
        (if (activeOverride || isSwimming || isSkydiving || isParachuting || fallProgress > 0.05f || sitProgress > 0.05f) 0f else 1f)
      val procGunGain = if (equippedWeapon != WeaponType.FISTS) 0.38f else 1.0f
      val lProcArmDrive = (-sin(walkCycle) * (0.65f + 0.35f * runStyle) * runningMotionMask * procGunGain).coerceIn(-1f, 1f)
      val rProcArmDrive = (sin(walkCycle) * (0.65f + 0.35f * runStyle) * runningMotionMask * procGunGain).coerceIn(-1f, 1f)
      val procShHunch = (3.6f + 2.4f * runStyle) * runningMotionMask
      val procShPitchBase = (4.2f + 2.6f * runStyle) * runningMotionMask
      return GlbCharacterPose(
        pelvisBounceY = bounceY * (1f - proneP),
        pelvisSwayX = pelvisSwayX * (1f - proneP * 0.6f),
        pelvisSurgeZ = pelvisSurgeZ * (1f - proneP),
        pelvisYawDeg = pelvisYawDeg * (1f - proneP),
        pelvisRollDeg = pelvisRollDeg * (1f - proneP),
        rootPitchDeg = rootPitchDeg,
        torsoYawDeg = torsoYawDeg * (1f - proneP),
        torsoLeanDeg = torsoLeanDeg * (1f - proneP) + (-14f * proneP),
        torsoRollDeg = torsoRollDeg * (1f - proneP),
        neckPitchDeg = runNeckPitch,
        headPitchDeg = (
          sin(worldTimeSec * 1.4f) * 1.6f * idleFactor -
            (totalForwardLean * 0.78f + runNeckPitch * 0.65f) * max(runLeanWeight, jumpP) +
            muzzleFlash.coerceIn(0f, 1f) * 2.2f * aimBlendGlobal -
            (if (isSkydiving) (45f * (1f - diveP) + 12f * diveP) else 0f)
          ) * (1f - proneP) + (-54f * proneP),
        headYawDeg = (-torsoYawDeg * 0.58f + turnBank * 12.5f * (1f - jumpP * 0.5f)) * (1f - proneP),
        headRollDeg = -(pelvisRollDeg + torsoRollDeg) * 0.45f * (1f - proneP),
        leftThighPitchDeg = lThigh,
        leftKneeBendDeg = lKnee,
        leftAnklePitchDeg = lAnkle,
        rightThighPitchDeg = rThigh,
        rightThighOutDeg = rThighOut,
        thighAdductDeg = thighAdduct,
        rightKneeBendDeg = rKnee,
        rightAnklePitchDeg = rAnkle,
        leftShoulderProtractDeg = (procShHunch + lProcArmDrive * 8.5f).coerceIn(-9.5f, 15.0f),
        leftShoulderElevateDeg = (0.8f * runningMotionMask + lProcArmDrive * 2.8f + abs(lProcArmDrive) * 0.8f).coerceIn(-3.5f, 5.5f),
        leftShoulderPitchDeg = (procShPitchBase + lProcArmDrive * 3.0f).coerceIn(0f, 11.5f),
        leftArmPitchDeg = lAngles.pitch,
        leftArmOutDeg = lAngles.out,
        leftArmYawDeg = lAngles.armYaw,
        leftForearmBendDeg = lAngles.forearmBend,
        leftForearmYawDeg = lAngles.forearmYaw,
        rightShoulderProtractDeg = (procShHunch + rProcArmDrive * 8.5f).coerceIn(-9.5f, 15.0f),
        rightShoulderElevateDeg = (0.8f * runningMotionMask + rProcArmDrive * 2.8f + abs(rProcArmDrive) * 0.8f).coerceIn(-3.5f, 5.5f),
        rightShoulderPitchDeg = (procShPitchBase + rProcArmDrive * 3.0f).coerceIn(0f, 11.5f),
        rightArmPitchDeg = rAngles.pitch,
        rightArmOutDeg = rAngles.out,
        rightArmYawDeg = rAngles.armYaw,
        rightForearmBendDeg = rAngles.forearmBend,
        rightForearmYawDeg = rAngles.forearmYaw,
        leftPostDeltFlex = (-lProcArmDrive).coerceIn(-1f, 1f),
        rightPostDeltFlex = (-rProcArmDrive).coerceIn(-1f, 1f),
        handGripCurlNorm =
          if (equippedWeapon != WeaponType.FISTS && fallProgress < 0.1f && !isSkydiving && !isParachuting && !isCombatRoll) {
            1.0f
          } else {
            0.90f * runningMotionMask
          },
      )
    }

    fun computePlayerGroundOffsetY(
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
      hasFbxDirectRun: Boolean = false,
      hasFbxDirectStance: Boolean = false,
    ): Float {
      val isCombatRoll = landingReaction == LandingReactionType.COMBAT_ROLL && landingProgress < 0.96f
      val isSoftLand = landingReaction == LandingReactionType.SOFT_LAND
      val landP = landingProgress.coerceIn(0f, 1f)
      val rollCurve = if (isCombatRoll) sin(landP * PI.toFloat()) else 0f
      val softLandDropY = if (isSoftLand) sin(landP * PI.toFloat()) * 0.055f else 0f
      // When Mixamo FBX crouch/prone clips are active, sample.hipsDeltaY handles grounding directly without double-drop.
      val sitDropY = if (hasFbxDirectStance) 0f else sitProgress * 0.28f * (1f - fallProgress)
      val proneDropY = if (hasFbxDirectStance) 0f else proneProgress.coerceIn(0f, 1f) * 0.61f * (1f - fallProgress)
      val rollDropY = rollCurve * 0.22f
      val fallOffsetY = fallProgress * 0.12f
      val sprintDropMix = if (isSprinting && !hasFbxDirectRun) ((speedNorm - 0.45f) / 0.55f).coerceIn(0f, 1f) else 0f
      val subtleScissorSeat = if (hasFbxDirectRun) 0f else abs(sin(walkCycle - 0.15f)) * 0.068f * sprintDropMix
      val groundPlantDropY =
        if (!hasFbxDirectRun && hasSkeletalRig && isGrounded && fallProgress < 0.05f && sitProgress < 0.1f && proneProgress < 0.1f) {
          speedNorm.coerceIn(0f, 1f) * (0.012f + 0.004f * sprintDropMix + subtleScissorSeat)
        } else {
          0f
        }
      val rigidBounceY = 0f
      return rigidBounceY + fallOffsetY - groundPlantDropY - sitDropY - proneDropY - rollDropY - softLandDropY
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
      hasFbxDirectRun: Boolean = false,
      hasFbxDirectStance: Boolean = false,
    ) {
      val yawDeg = Math.toDegrees(yawRad.toDouble()).toFloat()
      val isCombatRoll = landingReaction == LandingReactionType.COMBAT_ROLL && landingProgress < 0.96f
      val landP = landingProgress.coerceIn(0f, 1f)
      val offsetY =
        computePlayerGroundOffsetY(
          fallProgress = fallProgress,
          sitProgress = sitProgress,
          proneProgress = proneProgress,
          landingReaction = landingReaction,
          landingProgress = landingProgress,
          hasSkeletalRig = hasSkeletalRig,
          walkCycle = walkCycle,
          speedNorm = speedNorm,
          isSprinting = isSprinting,
          isGrounded = isGrounded,
          hasFbxDirectRun = hasFbxDirectRun,
          hasFbxDirectStance = hasFbxDirectStance,
        )

      Matrix.setIdentityM(outMatrix, 0)
      Matrix.translateM(outMatrix, 0, x, y + offsetY, z)
      Matrix.rotateM(outMatrix, 0, yawDeg, 0f, 1f, 0f)
      if (isCombatRoll) {
        Matrix.translateM(outMatrix, 0, 0f, 0.55f, 0f)
        Matrix.rotateM(outMatrix, 0, landP * 360f, 1f, 0f, 0f)
        Matrix.translateM(outMatrix, 0, 0f, -0.55f, 0f)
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
      return preloadFromAssets(
        context = context,
        assetPath = PRIMARY_HERO_GLB_ASSET,
        targetHeightMeters = targetHeightMeters,
        isPrimaryHeroAsset = true,
      )
    }

    fun preloadFromAssets(
      context: Context?,
      assetPath: String = PRIMARY_HERO_GLB_ASSET,
      targetHeightMeters: Float = TARGET_HERO_HEIGHT_METERS,
      isPrimaryHeroAsset: Boolean =
        assetPath.contains("cyber_male_charector", ignoreCase = true) ||
          assetPath.contains("freefire_3d_model_charector", ignoreCase = true),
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
        val parsed =
          if (FbxMeshLoader.isFbxBytes(bytes) || sourceLabel.endsWith(".fbx", ignoreCase = true)) {
            FbxMeshLoader.parseFbxSkinnedModel(bytes, targetHeightMeters = targetHeightMeters)
          } else {
            GlbLoader.parseGlbBytes(bytes, targetHeightMeters = targetHeightMeters)
          }
        val texMaxDim = if (isEmulatorEnvironment()) 512 else 1024
        val decodedBitmaps =
          parsed.images.map { img ->
            if (img.rawRgbaPixels != null) {
              null
            } else {
              val encoded = img.encodedBytes ?: return@map null
              decodeSampledPowerOfTwoBitmap(encoded, maxDim = texMaxDim, preferArgb8888 = true, tag = TAG)
            }
          }
        val (fbxClips, missingPrimaryKeys) =
          if (parsed.rig.hasLocomotionRig) loadLocalFbxClipsCached(context)
          else emptyMap<FbxAnimKey, FbxAnimationClip>() to emptySet()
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
        // Drop raw encoded PNG/JPEG byte arrays immediately after GPU texture upload
        val compactStats = parsed.copy(images = emptyList())
        val model =
          GlbGpuModel(
            gpuParts = gpuParts,
            textureIds = texIds,
            stats = compactStats,
            fbxClips = clipMap,
            isPrimaryHeroAsset = preloaded.isPrimaryHeroAsset,
          )
        if (context != null && parsed.rig.hasLocomotionRig && preloaded.missingPrimaryKeys.isNotEmpty()) {
          startRemoteFbxSync(context, model, preloaded.missingPrimaryKeys)
        }
        model
      } catch (t: Throwable) {
        preloaded.recycleBitmaps()
        Log.e(TAG, "Failed to upload preloaded GLB from ${preloaded.sourceLabel}", t)
        null
      }
    }

    fun tryLoadFromAssets(
      context: Context?,
      assetPath: String = PRIMARY_HERO_GLB_ASSET,
      targetHeightMeters: Float = TARGET_HERO_HEIGHT_METERS,
    ): GlbGpuModel? {
      val preloaded = preloadFromAssets(context, assetPath, targetHeightMeters) ?: return null
      return uploadPreloaded(preloaded, context = context)
    }

    private fun loadLocalFbxClipsCached(context: Context): Pair<Map<FbxAnimKey, FbxAnimationClip>, Set<FbxAnimKey>> {
      cachedLocalFbxClips?.let { return it }
      synchronized(localFbxCacheLock) {
        cachedLocalFbxClips?.let { return it }
        val result = loadLocalFbxClips(context)
        cachedLocalFbxClips = result
        return result
      }
    }

    private fun loadLocalFbxClips(context: Context): Pair<Map<FbxAnimKey, FbxAnimationClip>, Set<FbxAnimKey>> {
      val loaded = EnumMap<FbxAnimKey, FbxAnimationClip>(FbxAnimKey::class.java)
      val missingPrimary = linkedSetOf<FbxAnimKey>()
      val cacheDir = File(context.filesDir, "fbx_anim_cache")

      for (animKey in FbxAnimKey.entries) {
        var bytes: ByteArray? = null
        var source = ""
        var loadedPrimary = false
        var resolvedFileName = animKey.primaryFileName

        // 1. Check bundled APK assets FIRST so newly uploaded user FBX files always take priority over older cached clips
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
            resolvedFileName = animKey.primaryFileName
            loadedPrimary = true
            break
          }
        }

        if (bytes == null) {
          val cachedPrimary = File(cacheDir, animKey.primaryFileName)
          if (cachedPrimary.isFile && cachedPrimary.canRead()) {
            bytes = runCatching { cachedPrimary.readBytes() }.getOrNull()
            if (bytes != null && bytes.size > 64) {
              source = cachedPrimary.absolutePath
              resolvedFileName = animKey.primaryFileName
              loadedPrimary = true
            }
          }
        }

        // 2. Fallback filenames (check bundled assets before cache)
        if (bytes == null) {
          for (fallbackName in animKey.fallbackFileNames) {
            val isEquivalentPrimary =
              fallbackName.equals(animKey.primaryFileName, ignoreCase = true) ||
                (animKey == FbxAnimKey.RUN &&
                  (fallbackName.equals("Fast%20Run%20.fbx", ignoreCase = true) ||
                    fallbackName.equals("fast_run.fbx", ignoreCase = true)))
            val assetCandidates = listOf(fallbackName, "assets/aistudio/$fallbackName", "public/assets/aistudio/$fallbackName")
            for (assetPath in assetCandidates) {
              bytes = runCatching { context.assets.open(assetPath).use { it.readBytes() } }.getOrNull()
              if (bytes != null) {
                source = "asset://$assetPath"
                resolvedFileName = fallbackName
                if (isEquivalentPrimary) loadedPrimary = true
                break
              }
            }
            if (bytes != null) break
            val cachedFb = File(cacheDir, fallbackName)
            if (cachedFb.isFile && cachedFb.canRead()) {
              bytes = runCatching { cachedFb.readBytes() }.getOrNull()
              if (bytes != null && bytes.size > 64) {
                source = cachedFb.absolutePath
                resolvedFileName = fallbackName
                if (isEquivalentPrimary) loadedPrimary = true
                break
              }
            }
            if (bytes != null) break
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
                resolvedFileName = f.name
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
            FbxAnimLoader.parseFbxBytes(bytes, fallbackName = resolvedFileName)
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
            var consecutiveNetFailures = 0
            for (animKey in keysToFetch) {
              if (consecutiveNetFailures >= 2) {
                Log.w(TAG, "Skipping remaining remote FBX sync due to slow/offline network")
                break
              }
              val encodedPrimary = animKey.primaryFileName.replace(" ", "%20")
              val primaryRepoUrl =
                "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/$encodedPrimary"
              val candidateUrls = listOf(primaryRepoUrl, animKey.remoteUrl).distinct()
              for (url in candidateUrls) {
                if (consecutiveNetFailures >= 2) break
                var fetched = false
                runCatching {
                  val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 2000
                    readTimeout = 3000
                    instanceFollowRedirects = true
                    setRequestProperty("Accept", "application/octet-stream")
                  }
                  try {
                    val code = conn.responseCode
                    if (code in 200..299) {
                      consecutiveNetFailures = 0
                      val bytes = conn.inputStream.use { it.readBytes() }
                      if (bytes.size > 64) {
                        val fileName =
                          if (url == primaryRepoUrl) animKey.primaryFileName
                          else animKey.remoteUrl.substringAfterLast('/').replace("%20", " ")
                        val clip = FbxAnimLoader.parseFbxBytes(bytes, fallbackName = fileName)
                        if (clip.orderedBones.isNotEmpty()) {
                          File(cacheDir, fileName).writeBytes(bytes)
                          model.registerDownloadedClip(animKey, clip)
                          fetched = true
                          Log.i(
                            TAG,
                            "Synced remote FBX [${animKey.key}] ($fileName) from GitHub: duration=${"%.2f".format(clip.durationSec)}s, bones=${clip.orderedBones.size}",
                          )
                        }
                      }
                    } else {
                      Log.w(TAG, "Remote FBX [${animKey.key}] HTTP $code ($url)")
                    }
                  } finally {
                    conn.disconnect()
                  }
                }.onFailure { err ->
                  consecutiveNetFailures++
                  Log.w(TAG, "Remote FBX [${animKey.key}] fetch skipped (${err.javaClass.simpleName})")
                }
                if (fetched) break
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
          val texMaxDim = if (isEmulatorEnvironment()) 512 else 1024
          val scaled =
            decodeSampledPowerOfTwoBitmap(encoded, maxDim = texMaxDim, preferArgb8888 = true, tag = TAG) ?: run {
              GLES20.glDeleteTextures(1, tex, 0)
              return 0
            }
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
  }
}

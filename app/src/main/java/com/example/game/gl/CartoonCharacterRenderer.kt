package com.example.game.gl

import android.opengl.GLES20
import android.opengl.Matrix
import com.example.game.state.CombatMoveType
import com.example.game.state.GunSkin
import com.example.game.state.HitZone
import com.example.game.state.LandingReactionType
import com.example.game.state.ParkourActionType
import com.example.game.state.WeaponType
import com.example.game.world.BodyBuild
import com.example.game.world.CharacterAppearance
import com.example.game.world.MaterialSurface
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

internal class CartoonCharacterRenderer(
  private val meshes: CharacterMeshBuilder.CharacterMeshes,
) {
  private val headRenderer = CartoonHeadRenderer(meshes)

  private val tmpMat = FloatArray(16)
  private val modelMat = FloatArray(16)
  private val rootMat = FloatArray(16)
  private val pelvisMat = FloatArray(16)
  private val torsoMat = FloatArray(16)
  private val jointMat = FloatArray(16)
  private val lowerJointMat = FloatArray(16)
  private val wristMat = FloatArray(16)

  private val warmButtonColor = floatArrayOf(0.84f, 0.72f, 0.46f)
  private val gunMetalDark = floatArrayOf(0.14f, 0.15f, 0.18f)
  private val gunSteel = floatArrayOf(0.32f, 0.35f, 0.40f)
  private val gunWoodGrip = floatArrayOf(0.45f, 0.27f, 0.14f)
  private val scopeLensCyan = floatArrayOf(0.28f, 0.82f, 0.96f)
  private val muzzleGlow = floatArrayOf(1.0f, 0.78f, 0.24f)

  fun drawWalkingCharacter(
    x: Float,
    y: Float,
    z: Float,
    yawRad: Float,
    walkCycle: Float,
    speedNorm: Float,
    isSprinting: Boolean,
    isSwimming: Boolean,
    armReachNorm: Float,
    fallProgress: Float,
    worldTimeSec: Float,
    appearance: CharacterAppearance,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
    sitProgress: Float = 0f,
    armsUpNorm: Float = 0f,
    attackMove: CombatMoveType? = null,
    attackProgress: Float = 0f,
    equippedWeapon: WeaponType = WeaponType.FISTS,
    aimNorm: Float = 0f,
    muzzleFlash: Float = 0f,
    hitReactZone: HitZone = HitZone.NONE,
    hitReactProgress: Float = 0f,
    hitReactDirSign: Float = 1f,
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
    vestLevel: Int = 0,
    helmetLevel: Int = 0,
    gunSkin: GunSkin = GunSkin.STANDARD_STEEL,
    isHoldingGlooWall: Boolean = false,
  ) {
    val yawDeg = Math.toDegrees(yawRad.toDouble()).toFloat()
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

    val pReact = hitReactProgress.coerceIn(0f, 1f)
    val reactCurve =
      if (hitReactZone != HitZone.NONE && fallProgress < 0.25f) pReact * (2f - pReact) else 0f

    val strikeCurve =
      if (attackMove != null) sin(attackProgress.coerceIn(0f, 1f) * PI.toFloat()) else 0f

    val breath = sin(worldTimeSec * 2.2f)
    val idleShiftX = sin(worldTimeSec * 0.9f) * 0.014f * idleFactor
    val stridePhase2 = walkCycle * 2f
    val flightWave = 0.5f - 0.5f * cos(stridePhase2 - 0.30f)

    val bounceAmp = 0.016f * (1f - runStyle) + 0.032f * runStyle
    val bounceBase = 0.010f * (1f - runStyle) + 0.029f * runStyle
    val runBounceY =
      if (isSwimming || fallProgress > 0.1f || sitProgress > 0.1f || activeOverride || airborneFallNorm > 0.1f) 0f
      else (flightWave * bounceAmp - bounceBase) * runAmp * (1f - jumpP) + breath * 0.0035f * idleFactor
    val bounceY = runBounceY + 0.038f * jumpP * (1f - descentPrepare * 0.65f)
    val pelvisSwayX = cos(walkCycle + 0.18f) * (0.016f + 0.010f * runStyle) * runAmp * (1f - jumpP) + idleShiftX
    val pelvisSurgeZ =
      if (isSwimming || fallProgress > 0.1f || sitProgress > 0.1f || activeOverride || airborneFallNorm > 0.1f) 0f
      else sin(stridePhase2 - 0.30f) * (0.012f + 0.010f * runStyle) * runAmp * (1f - jumpP)
    val legHitRoll =
      if (hitReactZone == HitZone.LEGS) hitReactDirSign * 14f * reactCurve else 0f
    val pelvisRollDeg =
      cos(walkCycle + 0.15f) * (2.8f + 2.2f * runStyle) * runAmp * (1f - jumpP) +
        sin(worldTimeSec * 0.9f) * 1.1f * idleFactor -
        turnBank * 10.5f * (1f - jumpP * 0.6f) +
        legHitRoll +
        (if (isVaulting) 22f * vaultCurve else 0f) +
        (if (attackMove == CombatMoveType.KICK_ROUNDHOUSE) -16f * strikeCurve else 0f)
    val pelvisYawDeg =
      -sin(walkCycle) * (5.5f + 4.0f * runStyle) * runAmp * (1f - jumpP) +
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
    val hitTorsoYaw =
      if (hitReactZone == HitZone.HEAD) hitReactDirSign * 18f * reactCurve else 0f
    val gunYawDamp = if (equippedWeapon != WeaponType.FISTS && aimNorm < 0.15f) 0.68f else 1.0f
    val torsoCounterYawDeg =
      sin(walkCycle) * (4.8f + (GlbGpuModel.RUN_TORSO_TWIST_DEG - 4.8f) * runStyle) * runAmp * (1f - jumpP * 0.7f) * gunYawDamp +
        turnBank * 6.5f * (1f - jumpP * 0.5f) +
        attackTorsoYaw +
        hitTorsoYaw
    val torsoRollDeg =
      (-cos(walkCycle + 0.15f) * (1.8f + 1.2f * runStyle) * runAmp * (1f - jumpP) -
        turnBank * GlbGpuModel.RUN_TURN_TILT_DEG * (1f - jumpP * 0.5f)) *
        (1f - sitProgress * 0.8f) *
        (1f - fallProgress)

    val idleTorsoLean = 0.8f + breath * 0.6f + 9f * softLandCurve
    val runRootPitchTarget = 2.0f * (1f - runStyle) + 4.2f * runStyle
    val pelvisRunPitchDeg =
      if (activeOverride || isSwimming || isSkydiving || isParachuting || fallProgress > 0.01f || sitProgress > 0.05f) 0f
      else (runRootPitchTarget + cos(stridePhase2 - 0.35f) * (0.4f + 0.35f * runStyle)) * runLeanWeight * (1f - jumpP) * (1f - airborneFallNorm)
    val targetRunLean =
      (5.5f * (1f - runStyle) + GlbGpuModel.RUN_FORWARD_LEAN_DEG * runStyle) +
        cos(stridePhase2 - 0.35f) * (0.4f + 0.35f * runStyle) +
        abs(turnBank) * 1.2f +
        7f * softLandCurve
    val jumpTorsoLean = 7.0f - jumpVelYNorm.coerceIn(-1f, 1f) * 2.0f + descentPrepare * 4.5f
    val baseGroundLean =
      when {
        isSprinting || clampedSpeed > 0.05f ->
          idleTorsoLean * (1f - runLeanWeight) + targetRunLean * runLeanWeight + (if (aimNorm > 0.05f) 2f * aimNorm else 0f)
        armReachNorm > 0.05f -> 15f * armReachNorm
        aimNorm > 0.05f -> 6f * aimNorm
        else -> idleTorsoLean
      }
    val diveP = if (isSkydiving) skydiveDiveBlend.coerceIn(0f, 1f) else 0f
    val baseTorsoLean =
      when {
        fallProgress > 0.01f -> -fallProgress * 86f
        isSkydiving ->
          (72f + sin(worldTimeSec * 4.5f) * 4f) * (1f - diveP) +
            (156f + sin(worldTimeSec * 9.5f) * 2.2f) * diveP
        isParachuting -> 8f + sin(worldTimeSec * 2.2f) * 3f
        isClimbing ->
          if (parkourP <= 0.45f) 10f + (parkourP / 0.45f) * 18f
          else 28f * (1f - ((parkourP - 0.45f) / 0.55f))
        isVaulting -> 34f * vaultCurve
        isHardStagger -> 36f * staggerCurve
        airborneFallNorm > 0.05f -> -12f * airborneFallNorm + sin(worldTimeSec * 11f) * 4f * airborneFallNorm
        isSwimming -> 54f
        attackMove == CombatMoveType.PUNCH_UPPERCUT -> 10f * strikeCurve
        attackMove != null && attackMove.isKick -> -14f * strikeCurve
        sitProgress > 0.05f -> 4.5f * sitProgress + breath * 0.8f
        jumpP > 0.02f -> baseGroundLean * (1f - jumpP) + jumpTorsoLean * jumpP
        else -> baseGroundLean
      }
    val torsoLeanDeg =
      when {
        reactCurve > 0.02f && hitReactZone == HitZone.HEAD ->
          baseTorsoLean * (1f - reactCurve) + (-24f * reactCurve)
        reactCurve > 0.02f && hitReactZone == HitZone.TORSO ->
          baseTorsoLean * (1f - reactCurve) + (34f * reactCurve)
        reactCurve > 0.02f && hitReactZone == HitZone.LEGS ->
          baseTorsoLean * (1f - reactCurve) + (14f * reactCurve)
        else -> baseTorsoLean
      }

    val fallDropY = fallProgress * 0.22f
    val isChubby = appearance.build == BodyBuild.ROUND_CHUBBY
    val isTall = appearance.build == BodyBuild.TALL_LEAN

    val sitDropHeight = if (isChubby) 0.30f else if (isTall) 0.41f else 0.36f
    val sitDropY = sitProgress * sitDropHeight * (1f - fallProgress)
    val reactDropY = staggerCurve * 0.45f + softLandCurve * 0.06f + rollCurve * 0.28f

    val compactScale = 1.52f / 1.76f
    Matrix.setIdentityM(rootMat, 0)
    Matrix.translateM(
      rootMat,
      0,
      x,
      y + (bounceY + fallDropY - sitDropY - reactDropY) * compactScale,
      z,
    )
    Matrix.rotateM(rootMat, 0, yawDeg, 0f, 1f, 0f)
    Matrix.scaleM(rootMat, 0, compactScale, compactScale, compactScale)

    val legSpacing = if (isChubby) 0.165f else if (isTall) 0.105f else 0.108f
    val thighWidth = if (isChubby) 0.21f else if (isTall) 0.132f else 0.138f
    val calfWidth = thighWidth * 0.76f
    val hipY = if (isChubby) 0.62f else if (isTall) 0.87f else 0.86f
    val legLen = hipY - 0.07f

    Matrix.setIdentityM(tmpMat, 0)
    Matrix.translateM(tmpMat, 0, pelvisSwayX, 0f, pelvisSurgeZ)
    if (isCombatRoll) {
      val rollPivotY = hipY * 0.72f
      Matrix.translateM(tmpMat, 0, 0f, rollPivotY, 0f)
      Matrix.rotateM(tmpMat, 0, landP * 360f, 1f, 0f, 0f)
      Matrix.translateM(tmpMat, 0, 0f, -rollPivotY, 0f)
    } else if (isSkydiving) {
      Matrix.translateM(tmpMat, 0, 0f, hipY, 0f)
      Matrix.rotateM(tmpMat, 0, torsoLeanDeg, 1f, 0f, 0f)
      Matrix.translateM(tmpMat, 0, 0f, -hipY, 0f)
    } else if (fallProgress > 0.01f || isSwimming) {
      Matrix.rotateM(tmpMat, 0, torsoLeanDeg, 1f, 0f, 0f)
    } else if (abs(pelvisRunPitchDeg) > 0.05f) {
      Matrix.translateM(tmpMat, 0, 0f, hipY, 0f)
      Matrix.rotateM(tmpMat, 0, pelvisRunPitchDeg, 1f, 0f, 0f)
      Matrix.translateM(tmpMat, 0, 0f, -hipY, 0f)
    }
    Matrix.rotateM(tmpMat, 0, pelvisYawDeg, 0f, 1f, 0f)
    Matrix.rotateM(tmpMat, 0, pelvisRollDeg, 0f, 0f, 1f)
    Matrix.multiplyMM(pelvisMat, 0, rootMat, 0, tmpMat, 0)

    val shoulderX = if (isChubby) 0.365f else if (isTall) 0.220f else 0.228f
    val shoulderY = if (isChubby) 1.22f else if (isTall) 1.42f else 1.38f
    val armWidth = if (isChubby) 0.165f else if (isTall) 0.102f else 0.108f
    val armLen = if (isChubby) 0.50f else if (isTall) 0.55f else 0.53f
    val baseArmOutDeg = if (isChubby) 15f else 6f

    val headY = if (isChubby) 1.61f else if (isTall) 1.66f else 1.63f
    val headScaleX = if (isChubby) 0.46f else 0.235f
    val headScaleY = if (isChubby) 0.47f else 0.260f
    val headScaleZ = if (isChubby) 0.43f else 0.240f

    GLES20.glUniform1f(uEmissive, 0f)
    GLES20.glUniform1f(uMetallic, 0.02f)
    GLES20.glUniform1f(uRoughness, 0.68f)

    // 1. Articulated 2-Joint Legs (Walking, Kicking, Sitting, Leg-Stumble, Swimming, or Knocked Down)
    for (legSign in listOf(-1f, 1f)) {
      val phase = if (legSign < 0f) walkCycle else walkCycle + PI.toFloat()
      var baseThighPitch: Float
      var baseKneeBend: Float
      when {
        fallProgress > 0.1f -> {
          baseThighPitch = -24f * fallProgress
          baseKneeBend = 34f * fallProgress
        }
        isSkydiving -> {
          val glideThigh = 16f + sin(worldTimeSec * 6.5f + legSign * 1.4f) * 14f
          val glideKnee = 38f + cos(worldTimeSec * 6.5f + legSign) * 14f
          val diveThigh = 2f + sin(worldTimeSec * 11f + legSign) * 2.5f
          val diveKnee = 6f + cos(worldTimeSec * 11f + legSign) * 2f
          baseThighPitch = glideThigh * (1f - diveP) + diveThigh * diveP
          baseKneeBend = glideKnee * (1f - diveP) + diveKnee * diveP
        }
        isParachuting -> {
          baseThighPitch = -14f + sin(worldTimeSec * 2.5f + legSign) * 7f
          baseKneeBend = 24f + cos(worldTimeSec * 2.1f) * 5f
        }
        isCombatRoll -> {
          baseThighPitch = -86f * rollCurve
          baseKneeBend = 108f * rollCurve
        }
        isHardStagger -> {
          if (legSign > 0f) {
            baseThighPitch = -82f * staggerCurve
            baseKneeBend = 94f * staggerCurve
          } else {
            baseThighPitch = -48f * staggerCurve
            baseKneeBend = 108f * staggerCurve
          }
        }
        isClimbing -> {
          if (parkourP <= 0.45f) {
            val t = (parkourP / 0.45f).coerceIn(0f, 1f)
            baseThighPitch = if (legSign > 0f) -84f * t else 14f - 38f * t
            baseKneeBend = if (legSign > 0f) 94f * t else 28f * t
          } else {
            val t = ((parkourP - 0.45f) / 0.55f).coerceIn(0f, 1f)
            baseThighPitch = if (legSign > 0f) -84f * (1f - t) else -24f * (1f - t)
            baseKneeBend = if (legSign > 0f) 94f * (1f - t) else 28f * (1f - t)
          }
        }
        isVaulting -> {
          baseThighPitch = -74f * vaultCurve
          baseKneeBend = 100f * vaultCurve
        }
        airborneFallNorm > 0.05f -> {
          val cycle = sin(worldTimeSec * 12f + legSign * 1.8f) * 14f
          baseThighPitch = -30f * airborneFallNorm + cycle * airborneFallNorm
          baseKneeBend = 48f * airborneFallNorm
        }
        isSwimming -> {
          baseThighPitch = -sin(phase) * 28f
          baseKneeBend = max(6f, cos(phase) * 32f + 12f)
        }
        attackMove == CombatMoveType.KICK_FRONT && legSign > 0f -> {
          baseThighPitch = -98f * strikeCurve
          baseKneeBend = max(4f, 52f * (1f - strikeCurve))
        }
        attackMove == CombatMoveType.KICK_ROUNDHOUSE && legSign > 0f -> {
          baseThighPitch = -88f * strikeCurve
          baseKneeBend = max(6f, 38f * (1f - strikeCurve * 0.85f))
        }
        else -> {
          val baseThighBias = -1.6f * (1f - runStyle) + 1.8f * runStyle
          val thighAmp = 22.0f + (GlbGpuModel.RUN_LEG_SWING_ANGLE_DEG - 22.0f) * runStyle
          val runThigh =
            ((baseThighBias - sin(phase) * thighAmp - pelvisRunPitchDeg * 0.40f) * runAmp)
              .coerceIn(-GlbGpuModel.RUN_LEG_SWING_ANGLE_DEG, GlbGpuModel.RUN_LEG_SWING_ANGLE_DEG)
          val swingLift = ((cos(phase) + 0.25f) / 1.25f).coerceIn(0f, 1f)
          val swingKnee = (30.0f + 38.0f * runStyle) * (swingLift * swingLift * 0.35f + swingLift * 0.65f)
          val pushPrep = max(0f, -sin(phase)) * (14.0f * (1f - runStyle) + 26.0f * runStyle)
          val stanceFlex = max(0f, -cos(phase)) * (10.0f + 8.0f * runStyle)
          val runKnee = 4.0f + (8.0f + swingKnee + pushPrep + stanceFlex) * runAmp + 26f * softLandCurve
          if (jumpP > 0.02f) {
            val isLeadLeg = legSign * jumpLegLeadSign > 0f
            val jumpThigh =
              if (isLeadLeg) -58f + descentPrepare * 18f
              else 28f - descentPrepare * 16f
            val jumpKnee =
              if (isLeadLeg) 82f - descentPrepare * 26f
              else 70f - descentPrepare * 24f
            baseThighPitch = runThigh * (1f - jumpP) + jumpThigh * jumpP
            baseKneeBend = runKnee * (1f - jumpP) + jumpKnee * jumpP
          } else {
            baseThighPitch = runThigh
            baseKneeBend = runKnee
          }
        }
      }

      if (reactCurve > 0.02f) {
        when (hitReactZone) {
          HitZone.LEGS -> {
            if (legSign * hitReactDirSign > 0f) {
              baseThighPitch -= 24f * reactCurve
              baseKneeBend += 48f * reactCurve
            } else {
              baseKneeBend += 16f * reactCurve
            }
          }
          HitZone.TORSO -> {
            baseThighPitch -= 16f * reactCurve
            baseKneeBend += 24f * reactCurve
          }
          HitZone.HEAD -> {
            baseKneeBend += 12f * reactCurve
          }
          HitZone.NONE -> Unit
        }
      }

      // Smooth human sitting leg articulation: thighs horizontal (-84°), calves vertical down (+86°)
      val sitThigh = -84f
      val sitKnee = 86f
      val thighPitch = baseThighPitch * (1f - sitProgress) + sitThigh * sitProgress
      val kneeBend = baseKneeBend * (1f - sitProgress) + sitKnee * sitProgress
      val anklePitch =
        ((-thighPitch * 0.28f - kneeBend * 0.44f) * (1f - sitProgress)).coerceIn(-24f, 26f)
      val kickOutDeg =
        if (attackMove == CombatMoveType.KICK_ROUNDHOUSE && legSign > 0f) 34f * strikeCurve else 0f

      drawArticulatedLeg(
        parent = pelvisMat,
        hipX = legSign * legSpacing,
        hipY = hipY,
        thighW = thighWidth,
        calfW = calfWidth,
        legLen = legLen,
        thighPitchDeg = thighPitch,
        thighOutDeg = kickOutDeg,
        kneeBendDeg = kneeBend,
        anklePitchDeg = anklePitch,
        footYawDeg = legSign * (5.5f + sitProgress * 6.5f),
        pantsColor = appearance.pantsColor,
        shoeColor = appearance.shoeColor,
        uModel = uModel,
        uBaseColor = uBaseColor,
        uMaterialType = uMaterialType,
        uMetallic = uMetallic,
        uRoughness = uRoughness,
      )
    }

    // 2. Upper Spine & Torso
    val spineLean = if (fallProgress > 0.01f || isSwimming || isSkydiving) 0f else torsoLeanDeg
    Matrix.setIdentityM(tmpMat, 0)
    Matrix.translateM(tmpMat, 0, 0f, hipY, 0f)
    Matrix.rotateM(tmpMat, 0, torsoCounterYawDeg, 0f, 1f, 0f)
    Matrix.rotateM(tmpMat, 0, spineLean, 1f, 0f, 0f)
    Matrix.rotateM(tmpMat, 0, torsoRollDeg, 0f, 0f, 1f)
    Matrix.translateM(tmpMat, 0, 0f, -hipY + breath * 0.008f, 0f)
    Matrix.multiplyMM(torsoMat, 0, pelvisMat, 0, tmpMat, 0)

    drawTorsoAndVest(
      parent = torsoMat,
      appearance = appearance,
      isChubby = isChubby,
      isTall = isTall,
      hipY = hipY,
      shoulderY = shoulderY,
      vestLevel = vestLevel,
      uModel = uModel,
      uBaseColor = uBaseColor,
      uMaterialType = uMaterialType,
      uEmissive = uEmissive,
      uMetallic = uMetallic,
      uRoughness = uRoughness,
    )

    // 3. Articulated 2-Joint Arms + Hit-Zone Reactions + Held 3D Weapons
    val holdingGun =
      !isHoldingGlooWall &&
        equippedWeapon != WeaponType.FISTS &&
        fallProgress < 0.25f &&
        !isSwimming &&
        !isSkydiving &&
        !isParachuting &&
        !isClimbing &&
        !isVaulting &&
        !isCombatRoll
    for (armSign in listOf(-1f, 1f)) {
      val phase = if (armSign < 0f) walkCycle + PI.toFloat() else walkCycle
      var shoulderPitch: Float
      var elbowBend: Float
      var armOutDeg = baseArmOutDeg
      var shoulderYawDeg = 0f
      var elbowYawDeg = 0f

      when {
        isSkydiving -> {
          val glidePitch = -104f + sin(worldTimeSec * 5.2f + armSign) * 8f
          val glideElbow = -36f
          val glideOut = 54f
          val divePitch = 8f + sin(worldTimeSec * 10f + armSign) * 2f
          val diveElbow = -8f
          val diveOut = 2f
          shoulderPitch = glidePitch * (1f - diveP) + divePitch * diveP
          elbowBend = glideElbow * (1f - diveP) + diveElbow * diveP
          armOutDeg = glideOut * (1f - diveP) + diveOut * diveP
        }
        isParachuting -> {
          shoulderPitch = -152f
          elbowBend = -38f
          armOutDeg = 18f
        }
        isClimbing -> {
          // Phase 1: Reach BOTH hands high up to grab ledge edge -> pull chest up -> press body onto rim!
          if (parkourP <= 0.45f) {
            val t = (parkourP / 0.45f).coerceIn(0f, 1f)
            shoulderPitch = -164f + 36f * t
            elbowBend = -22f - 80f * t
            armOutDeg = 12f
          } else {
            val t = ((parkourP - 0.45f) / 0.55f).coerceIn(0f, 1f)
            shoulderPitch = -128f + 108f * t
            elbowBend = -102f + 84f * t
            armOutDeg = 12f
          }
        }
        isVaulting -> {
          // Two-hand plant downward onto railing/wall top then push off cleanly
          shoulderPitch = -76f * vaultCurve
          elbowBend = -26f * vaultCurve
          armOutDeg = baseArmOutDeg + 14f * vaultCurve
        }
        isCombatRoll -> {
          // Arms tucked across chest/head during combat roll
          shoulderPitch = -66f * rollCurve
          elbowBend = -98f * rollCurve
          armOutDeg = 4f
        }
        isHardStagger -> {
          // Hands brace downward against ground/knees after hard rooftop drop
          shoulderPitch = -64f * staggerCurve
          elbowBend = -28f * staggerCurve
          armOutDeg = baseArmOutDeg + 14f * staggerCurve
        }
        airborneFallNorm > 0.05f -> {
          // Arms flare out & flail while falling from rooftop height
          val wave = sin(worldTimeSec * 14f + armSign * 1.4f) * 14f * airborneFallNorm
          shoulderPitch = -126f * airborneFallNorm + wave
          elbowBend = -34f * airborneFallNorm
          armOutDeg = baseArmOutDeg + 38f * airborneFallNorm
        }
        armReachNorm > 0.05f -> {
          val reachMix = if (armSign > 0f) 1.0f else 0.72f
          shoulderPitch = -92f * armReachNorm * reachMix
          elbowBend = -28f * armReachNorm
        }
        fallProgress > 0.2f -> {
          shoulderPitch = if (armSign < 0f) -122f * fallProgress else -102f * fallProgress
          elbowBend = -30f
        }
        reactCurve > 0.12f && hitReactZone == HitZone.HEAD -> {
          // Both hands fly up to shield head/face on head punch/headshot!
          shoulderPitch = -114f * reactCurve
          elbowBend = -112f * reactCurve
          armOutDeg = baseArmOutDeg - 6f * reactCurve
        }
        reactCurve > 0.12f && hitReactZone == HitZone.TORSO -> {
          // Both arms clutch inward over injured stomach/ribs!
          shoulderPitch = -68f * reactCurve
          elbowBend = -88f * reactCurve
          armOutDeg = -9f * reactCurve
        }
        reactCurve > 0.12f && hitReactZone == HitZone.LEGS -> {
          // Arms fling out to keep balance during leg stumble
          shoulderPitch = -36f * reactCurve
          elbowBend = -28f * reactCurve
          armOutDeg = baseArmOutDeg + 34f * reactCurve
        }
        armsUpNorm > 0.1f -> {
          val panicWave = sin(worldTimeSec * 12f + armSign * 1.4f) * 14f * armsUpNorm
          shoulderPitch = (-146f * armsUpNorm) + panicWave
          armOutDeg = baseArmOutDeg + 20f * armsUpNorm
          elbowBend = -24f * armsUpNorm
        }
        attackMove != null && !attackMove.isKick -> {
          when (attackMove) {
            CombatMoveType.PUNCH_JAB ->
              if (armSign > 0f) {
                shoulderPitch = -92f * strikeCurve
                elbowBend = -10f
              } else {
                shoulderPitch = -48f * strikeCurve
                elbowBend = -75f * strikeCurve
              }
            CombatMoveType.PUNCH_HOOK ->
              if (armSign > 0f) {
                shoulderPitch = -80f * strikeCurve
                armOutDeg = baseArmOutDeg + 38f * strikeCurve
                elbowBend = -68f * strikeCurve
              } else {
                shoulderPitch = -50f * strikeCurve
                elbowBend = -72f * strikeCurve
              }
            else -> // PUNCH_UPPERCUT
              if (armSign > 0f) {
                shoulderPitch = -118f * strikeCurve
                elbowBend = -82f * strikeCurve
              } else {
                shoulderPitch = -46f * strikeCurve
                elbowBend = -70f * strikeCurve
              }
          }
        }
        isHoldingGlooWall && armSign < 0f -> {
          // Hold glowing cyan Gloo capsule forward in right hand ready to deploy
          val idleBob = sin(worldTimeSec * 3.0f) * 2.5f
          shoulderPitch = -56f + idleBob
          elbowBend = -64f
          armOutDeg = 12f
          shoulderYawDeg = 12f
        }
        holdingGun && armSign < 0f -> {
          // Right hand on trigger/grip across chest with energetic gun-running pump while sprinting
          val aimBlend = aimNorm.coerceIn(0f, 1f)
          val gunPump = sin(walkCycle) * (3.5f + 4.5f * runStyle) * runAmp * (1f - jumpP)
          val carryPitch = (-30f - 4f * runStyle) + gunPump
          val carryBend = (-76f - 6f * runStyle) + sin(walkCycle + 0.4f) * 4.5f * runStyle * runAmp * (1f - jumpP)
          shoulderPitch = carryPitch * (1f - aimBlend) + (-48f + gunPump * 0.25f) * aimBlend
          elbowBend = carryBend * (1f - aimBlend) + (-72f) * aimBlend
          armOutDeg = (8f - 1.5f * runStyle) * (1f - aimBlend) + 2f * aimBlend
          shoulderYawDeg = (14f + 2f * runStyle) * (1f - aimBlend) + 24f * aimBlend
          elbowYawDeg = 28f * (1f - aimBlend) + 28f * aimBlend
        }
        holdingGun && armSign > 0f -> {
          // Left hand supports front barrel/foregrip across chest and reaches under barrel when firing
          val aimBlend = aimNorm.coerceIn(0f, 1f)
          val gunPump = sin(walkCycle) * (3.5f + 4.5f * runStyle) * runAmp * (1f - jumpP)
          val carryPitch = (-38f - 4f * runStyle) - gunPump * 0.72f
          val carryBend = (-64f - 6f * runStyle) - sin(walkCycle + 0.4f) * 3.5f * runStyle * runAmp * (1f - jumpP)
          shoulderPitch = carryPitch * (1f - aimBlend) + (-80f - gunPump * 0.2f) * aimBlend
          elbowBend = carryBend * (1f - aimBlend) + (-14f) * aimBlend
          armOutDeg = (6f - 1f * runStyle) * (1f - aimBlend) + 1f * aimBlend
          shoulderYawDeg = (-20f - 2f * runStyle) * (1f - aimBlend) + (-27f) * aimBlend
          elbowYawDeg = -34f * (1f - aimBlend) + (-12f) * aimBlend
        }
        isSwimming -> {
          shoulderPitch = sin(phase) * 58f - 48f
          elbowBend = -38f - cos(phase) * 24f
        }
        else -> {
          val armSwingAmp = 18.0f + (GlbGpuModel.RUN_ARM_SWING_ANGLE_DEG - 18.0f) * runStyle
          val walkPitch =
            ((sin(phase) * armSwingAmp) * runAmp)
              .coerceIn(-GlbGpuModel.RUN_ARM_SWING_ANGLE_DEG, GlbGpuModel.RUN_ARM_SWING_ANGLE_DEG) + breath * 1.2f * idleFactor
          val fwdSwing = max(0f, -sin(phase))
          val walkOnlyElbow = -10.0f - 26.0f * runAmp - fwdSwing * 10.0f * runAmp - breath * 1.4f * idleFactor
          val sprintElbow = -10.0f * (1f - runAmp) + (-GlbGpuModel.RUN_ELBOW_BEND_DEG) * runAmp
          val walkElbow = walkOnlyElbow * (1f - runStyle) + sprintElbow * runStyle
          val walkOut = 4.2f + 2.5f * runAmp
          val walkYaw = -armSign * ((5.0f + 4.0f * runStyle) + fwdSwing * (4.0f + 4.0f * runStyle)) * runAmp
          val walkForeYaw = -armSign * ((5.0f + 4.0f * runStyle) + fwdSwing * (5.0f + 6.0f * runStyle)) * runAmp
          if (jumpP > 0.02f) {
            val jumpPitch = -14f + jumpVelYNorm.coerceIn(-1f, 1f) * 5f + descentPrepare * 8f
            val jumpOut = 60f - descentPrepare * 16f
            val jumpYaw = -armSign * 12f
            val jumpElbow = -22f
            val jumpForeYaw = -armSign * 4f
            shoulderPitch = walkPitch * (1f - jumpP) + jumpPitch * jumpP
            elbowBend = walkElbow * (1f - jumpP) + jumpElbow * jumpP
            armOutDeg = walkOut * (1f - jumpP) + jumpOut * jumpP
            shoulderYawDeg = walkYaw * (1f - jumpP) + jumpYaw * jumpP
            elbowYawDeg = walkForeYaw * (1f - jumpP) + jumpForeYaw * jumpP
          } else {
            // Sitting blends arms calmly resting over lap
            shoulderPitch = walkPitch * (1f - sitProgress) + (-22f) * sitProgress
            elbowBend = walkElbow * (1f - sitProgress) + (-48f) * sitProgress
            armOutDeg = (baseArmOutDeg + 1.5f * runAmp + sitProgress * 4f) * (1f - runAmp * 0.15f)
            shoulderYawDeg = walkYaw * (1f - sitProgress)
            elbowYawDeg = walkForeYaw * (1f - sitProgress)
          }
        }
      }

      drawArticulatedArm(
        parent = torsoMat,
        armSign = armSign,
        shoulderX = armSign * shoulderX,
        shoulderY = shoulderY,
        armW = armWidth,
        armLen = armLen,
        shoulderPitchDeg = shoulderPitch,
        armOutDeg = armOutDeg,
        elbowBendDeg = elbowBend,
        shoulderYawDeg = shoulderYawDeg,
        elbowYawDeg = elbowYawDeg,
        tunicColor = appearance.tunicColor,
        skinColor = appearance.skinColor,
        uModel = uModel,
        uBaseColor = uBaseColor,
        uMaterialType = uMaterialType,
        uRoughness = uRoughness,
        heldWeapon = if (armSign < 0f && holdingGun) equippedWeapon else WeaponType.FISTS,
        isGrippingGun = holdingGun,
        holdingGlooInHand = armSign < 0f && isHoldingGlooWall,
        muzzleFlash = if (armSign < 0f && holdingGun) muzzleFlash else 0f,
        aimNorm = aimNorm,
        uEmissive = uEmissive,
        uMetallic = uMetallic,
        gunSkin = gunSkin,
      )
    }

    // 4. Expressive Sculpted Head (with dramatic whip/flinch on head strikes & climb/fall looks!)
    val headHitYaw = if (hitReactZone == HitZone.HEAD) hitReactDirSign * 34f * reactCurve else 0f
    val headHitPitch =
      when {
        hitReactZone == HitZone.HEAD -> -40f * reactCurve
        isClimbing -> -26f * sin(parkourP * PI.toFloat())
        isCombatRoll -> 34f * rollCurve
        isHardStagger -> 24f * staggerCurve
        else -> 0f
      }
    val headHitRoll = if (hitReactZone == HitZone.HEAD) -hitReactDirSign * 18f * reactCurve else 0f

    val totalForwardLean = spineLean + pelvisRunPitchDeg * 0.85f
    val headYaw = -torsoCounterYawDeg * 0.65f + turnBank * 9.5f * (1f - jumpP * 0.5f) + sin(worldTimeSec * 0.85f) * 6.5f * idleFactor + headHitYaw
    val headPitch =
      -totalForwardLean * 0.68f +
        cos(stridePhase2 - 0.4f) * 1.4f * runAmp * (1f - jumpP) +
        cos(worldTimeSec * 1.1f) * 2.2f * idleFactor -
        breath * 1.1f +
        headHitPitch
    val headRoll = cos(worldTimeSec * 0.62f) * 2.5f * idleFactor - (pelvisRollDeg + torsoRollDeg) * 0.45f + headHitRoll

    headRenderer.drawExpressiveHead(
      parent = torsoMat,
      headX = 0f,
      headY = headY,
      headZ = 0.04f,
      sx = headScaleX,
      sy = headScaleY,
      sz = headScaleZ,
      headYawDeg = headYaw,
      headPitchDeg = headPitch,
      headRollDeg = headRoll,
      worldTimeSec = worldTimeSec,
      appearance = appearance,
      uModel = uModel,
      uBaseColor = uBaseColor,
      uMaterialType = uMaterialType,
      uEmissive = uEmissive,
      uMetallic = uMetallic,
      uRoughness = uRoughness,
      helmetLevel = helmetLevel,
    )
  }

  fun drawSeatedDriver(
    parent: FloatArray,
    seatX: Float,
    seatY: Float,
    seatZ: Float,
    worldTimeSec: Float,
    appearance: CharacterAppearance,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
  ) {
    val seatRoot = FloatArray(16)
    Matrix.setIdentityM(tmpMat, 0)
    Matrix.translateM(tmpMat, 0, seatX, seatY, seatZ)
    val scale = if (appearance.build == BodyBuild.ROUND_CHUBBY) 0.84f else 0.86f
    Matrix.scaleM(tmpMat, 0, scale, scale, scale)
    Matrix.multiplyMM(seatRoot, 0, parent, 0, tmpMat, 0)

    val isChubby = appearance.build == BodyBuild.ROUND_CHUBBY
    val breath = sin(worldTimeSec * 2.2f)

    GLES20.glUniform1i(uMaterialType, MaterialSurface.CLOTH.id)
    GLES20.glUniform1f(uEmissive, 0f)
    GLES20.glUniform1f(uMetallic, 0.02f)
    GLES20.glUniform1f(uRoughness, 0.74f)
    GLES20.glUniform3fv(uBaseColor, 1, appearance.tunicColor, 0)
    if (isChubby) {
      drawPart(seatRoot, 0f, 0.28f, 0.02f, 0.72f, 0.66f, 0.68f, uModel, meshes.kurtaTorsoMesh)
    } else {
      drawPart(seatRoot, 0f, 0.28f, 0.02f, 0.48f, 0.56f, 0.34f, uModel, meshes.capsuleMesh)
    }

    val vest = appearance.vestColor
    if (vest != null) {
      GLES20.glUniform3fv(uBaseColor, 1, vest, 0)
      val vx = if (isChubby) 0.74f else 0.54f
      val vz = if (isChubby) 0.71f else 0.42f
      drawPart(seatRoot, 0f, 0.31f, 0.01f, vx, 0.58f, vz, uModel, meshes.vestMesh)
      if (appearance.brassButtons) {
        GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
        GLES20.glUniform1f(uMetallic, 0.45f)
        GLES20.glUniform1f(uRoughness, 0.28f)
        GLES20.glUniform3fv(uBaseColor, 1, warmButtonColor, 0)
        drawPart(
          seatRoot,
          if (isChubby) -0.17f else -0.12f,
          0.28f,
          if (isChubby) 0.26f else 0.16f,
          0.050f,
          0.050f,
          0.028f,
          uModel,
          meshes.sphereMesh,
        )
      }
    }

    val armX = if (isChubby) 0.32f else 0.24f
    for (armSign in listOf(-1f, 1f)) {
      drawArticulatedArm(
        parent = seatRoot,
        armSign = armSign,
        shoulderX = armSign * armX,
        shoulderY = 0.50f,
        armW = 0.145f,
        armLen = 0.44f,
        shoulderPitchDeg = -46f,
        armOutDeg = 10f,
        elbowBendDeg = -42f,
        tunicColor = appearance.tunicColor,
        skinColor = appearance.skinColor,
        uModel = uModel,
        uBaseColor = uBaseColor,
        uMaterialType = uMaterialType,
        uRoughness = uRoughness,
        heldWeapon = WeaponType.FISTS,
        muzzleFlash = 0f,
        uEmissive = uEmissive,
        uMetallic = uMetallic,
      )
    }

    val headScaleX = if (isChubby) 0.46f else 0.37f
    val headScaleY = if (isChubby) 0.47f else 0.39f
    val headScaleZ = if (isChubby) 0.43f else 0.37f
    headRenderer.drawExpressiveHead(
      parent = seatRoot,
      headX = 0f,
      headY = 0.77f + breath * 0.006f,
      headZ = 0.03f,
      sx = headScaleX,
      sy = headScaleY,
      sz = headScaleZ,
      headYawDeg = sin(worldTimeSec * 0.75f) * 5.0f,
      headPitchDeg = 3.0f + breath * 1.2f,
      headRollDeg = cos(worldTimeSec * 0.6f) * 1.8f,
      worldTimeSec = worldTimeSec,
      appearance = appearance,
      uModel = uModel,
      uBaseColor = uBaseColor,
      uMaterialType = uMaterialType,
      uEmissive = uEmissive,
      uMetallic = uMetallic,
      uRoughness = uRoughness,
    )
  }

  private fun drawArticulatedLeg(
    parent: FloatArray,
    hipX: Float,
    hipY: Float,
    thighW: Float,
    calfW: Float,
    legLen: Float,
    thighPitchDeg: Float,
    thighOutDeg: Float,
    kneeBendDeg: Float,
    anklePitchDeg: Float,
    footYawDeg: Float,
    pantsColor: FloatArray,
    shoeColor: FloatArray,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uMetallic: Int,
    uRoughness: Int,
  ) {
    val thighLen = legLen * 0.54f
    val calfLen = legLen * 0.52f

    Matrix.setIdentityM(tmpMat, 0)
    Matrix.translateM(tmpMat, 0, hipX, hipY, 0f)
    if (abs(thighOutDeg) > 0.1f) Matrix.rotateM(tmpMat, 0, thighOutDeg, 0f, 0f, 1f)
    Matrix.rotateM(tmpMat, 0, thighPitchDeg, 1f, 0f, 0f)
    Matrix.multiplyMM(jointMat, 0, parent, 0, tmpMat, 0)

    GLES20.glUniform1i(uMaterialType, MaterialSurface.CLOTH.id)
    GLES20.glUniform1f(uMetallic, 0.01f)
    GLES20.glUniform1f(uRoughness, 0.72f)
    GLES20.glUniform3fv(uBaseColor, 1, pantsColor, 0)
    drawPart(jointMat, 0f, -thighLen * 0.48f, 0f, thighW, thighLen * 1.12f, thighW, uModel, meshes.capsuleMesh)

    Matrix.setIdentityM(tmpMat, 0)
    Matrix.translateM(tmpMat, 0, 0f, -thighLen * 0.92f, 0f)
    Matrix.rotateM(tmpMat, 0, kneeBendDeg, 1f, 0f, 0f)
    Matrix.multiplyMM(lowerJointMat, 0, jointMat, 0, tmpMat, 0)

    drawPart(lowerJointMat, 0f, -calfLen * 0.50f, 0f, calfW, calfLen * 1.10f, calfW, uModel, meshes.capsuleMesh)

    Matrix.setIdentityM(tmpMat, 0)
    Matrix.translateM(tmpMat, 0, 0f, -calfLen * 0.96f, 0.02f)
    Matrix.rotateM(tmpMat, 0, footYawDeg, 0f, 1f, 0f)
    Matrix.rotateM(tmpMat, 0, anklePitchDeg, 1f, 0f, 0f)
    Matrix.multiplyMM(wristMat, 0, lowerJointMat, 0, tmpMat, 0)

    GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
    GLES20.glUniform1f(uMetallic, 0.08f)
    GLES20.glUniform1f(uRoughness, 0.38f)
    GLES20.glUniform3fv(uBaseColor, 1, shoeColor, 0)
    drawPart(wristMat, 0f, -0.02f, 0.04f, calfW * 1.38f, 0.145f, 0.30f, uModel, meshes.shoeMesh)
  }

  private fun drawArticulatedArm(
    parent: FloatArray,
    armSign: Float,
    shoulderX: Float,
    shoulderY: Float,
    armW: Float,
    armLen: Float,
    shoulderPitchDeg: Float,
    armOutDeg: Float,
    elbowBendDeg: Float,
    tunicColor: FloatArray,
    skinColor: FloatArray,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uRoughness: Int,
    heldWeapon: WeaponType,
    isGrippingGun: Boolean = false,
    holdingGlooInHand: Boolean = false,
    muzzleFlash: Float,
    uEmissive: Int,
    uMetallic: Int,
    gunSkin: GunSkin = GunSkin.STANDARD_STEEL,
    shoulderYawDeg: Float = 0f,
    elbowYawDeg: Float = 0f,
    aimNorm: Float = 0f,
  ) {
    val upperLen = armLen * 0.56f
    val foreLen = armLen * 0.52f
    val foreW = armW * 0.86f

    Matrix.setIdentityM(tmpMat, 0)
    Matrix.translateM(tmpMat, 0, shoulderX, shoulderY, 0.02f)
    if (abs(shoulderYawDeg) > 0.01f) {
      Matrix.rotateM(tmpMat, 0, shoulderYawDeg, 0f, 1f, 0f)
    }
    Matrix.rotateM(tmpMat, 0, armSign * armOutDeg, 0f, 0f, 1f)
    Matrix.rotateM(tmpMat, 0, shoulderPitchDeg, 1f, 0f, 0f)
    Matrix.multiplyMM(jointMat, 0, parent, 0, tmpMat, 0)

    GLES20.glUniform1i(uMaterialType, MaterialSurface.CLOTH.id)
    GLES20.glUniform1f(uEmissive, 0f)
    GLES20.glUniform1f(uRoughness, 0.74f)
    GLES20.glUniform3fv(uBaseColor, 1, tunicColor, 0)
    drawPart(jointMat, -armSign * 0.025f, -0.02f, 0f, armW * 1.14f, armW * 1.12f, armW * 1.12f, uModel, meshes.sphereMesh)
    drawPart(jointMat, 0f, -upperLen * 0.50f, 0f, armW, upperLen * 1.14f, armW, uModel, meshes.capsuleMesh)

    Matrix.setIdentityM(tmpMat, 0)
    Matrix.translateM(tmpMat, 0, 0f, -upperLen * 0.92f, 0f)
    if (abs(elbowYawDeg) > 0.01f) {
      Matrix.rotateM(tmpMat, 0, elbowYawDeg, 0f, 1f, 0f)
    }
    Matrix.rotateM(tmpMat, 0, elbowBendDeg, 1f, 0f, 0f)
    Matrix.rotateM(tmpMat, 0, armSign * -4f, 0f, 0f, 1f)
    Matrix.multiplyMM(lowerJointMat, 0, jointMat, 0, tmpMat, 0)

    drawPart(lowerJointMat, 0f, -foreLen * 0.46f, 0f, foreW, foreLen * 1.06f, foreW, uModel, meshes.capsuleMesh)

    Matrix.setIdentityM(tmpMat, 0)
    Matrix.translateM(tmpMat, 0, 0f, -foreLen * 0.96f, 0f)
    Matrix.multiplyMM(wristMat, 0, lowerJointMat, 0, tmpMat, 0)

    GLES20.glUniform1i(uMaterialType, MaterialSurface.SKIN.id)
    GLES20.glUniform1f(uRoughness, 0.50f)
    GLES20.glUniform3fv(uBaseColor, 1, skinColor, 0)
    drawPart(wristMat, 0f, -0.02f, 0.008f, foreW * 0.98f, foreW * 1.08f, foreW * 1.08f, uModel, meshes.sphereMesh)
    drawRotatedPart(
      wristMat,
      -armSign * foreW * 0.42f,
      -0.01f,
      foreW * 0.34f,
      if (isGrippingGun) 42f else 28f,
      0f,
      armSign * (if (isGrippingGun) 34f else 22f),
      foreW * 0.42f,
      foreW * 0.65f,
      foreW * 0.42f,
      uModel,
      meshes.capsuleMesh,
    )
    if (isGrippingGun) {
      // Folded fingers wrapping cleanly around the rear pistol grip or front foregrip
      drawRotatedPart(
        wristMat,
        -armSign * foreW * 0.18f,
        -0.042f,
        foreW * 0.24f,
        54f,
        0f,
        armSign * 48f,
        foreW * 0.72f,
        foreW * 0.52f,
        foreW * 0.64f,
        uModel,
        meshes.capsuleMesh,
      )
    }

    if (holdingGlooInHand) {
      // Glowing cyan Gloo capsule held cleanly in right palm
      GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
      GLES20.glUniform1f(uEmissive, 0.85f)
      GLES20.glUniform1f(uMetallic, 0.35f)
      GLES20.glUniform1f(uRoughness, 0.16f)
      GLES20.glUniform3fv(uBaseColor, 1, floatArrayOf(0.24f, 0.92f, 1.0f), 0)
      drawPart(wristMat, 0f, -0.045f, 0.045f, 0.088f, 0.125f, 0.088f, uModel, meshes.capsuleMesh)
      GLES20.glUniform3fv(uBaseColor, 1, floatArrayOf(0.84f, 0.98f, 1.0f), 0)
      drawPart(wristMat, 0f, -0.045f, 0.045f, 0.102f, 0.026f, 0.102f, uModel, meshes.boxMesh)
      GLES20.glUniform1f(uEmissive, 0f)
    } else if (heldWeapon != WeaponType.FISTS) {
      drawHeldWeapon(
        wrist = wristMat,
        weapon = heldWeapon,
        muzzleFlash = muzzleFlash,
        gunSkin = gunSkin,
        aimNorm = aimNorm,
        uModel = uModel,
        uBaseColor = uBaseColor,
        uMaterialType = uMaterialType,
        uEmissive = uEmissive,
        uMetallic = uMetallic,
        uRoughness = uRoughness,
      )
    }
  }

  private fun drawHeldWeapon(
    wrist: FloatArray,
    weapon: WeaponType,
    muzzleFlash: Float,
    gunSkin: GunSkin,
    aimNorm: Float = 0f,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
  ) {
    val aimBlend = aimNorm.coerceIn(0f, 1f)
    val gunMat = FloatArray(16)
    Matrix.setIdentityM(tmpMat, 0)
    Matrix.translateM(tmpMat, 0, 0f, -0.04f, 0.02f)
    // Angle diagonally across chest and slightly downward toward character's left when in carry stance; align +Z when aiming
    Matrix.rotateM(tmpMat, 0, 90f, 1f, 0f, 0f)
    Matrix.rotateM(tmpMat, 0, 22f * (1f - aimBlend), 0f, 1f, 0f)
    Matrix.rotateM(tmpMat, 0, 26f * (1f - aimBlend), 1f, 0f, 0f)
    Matrix.multiplyMM(gunMat, 0, wrist, 0, tmpMat, 0)

    drawWeaponModelAtMatrix(
      gunMat = gunMat,
      weapon = weapon,
      muzzleFlash = muzzleFlash,
      gunSkin = gunSkin,
      uModel = uModel,
      uBaseColor = uBaseColor,
      uMaterialType = uMaterialType,
      uEmissive = uEmissive,
      uMetallic = uMetallic,
      uRoughness = uRoughness,
    )
  }

  fun drawWeaponModelAtMatrix(
    gunMat: FloatArray,
    weapon: WeaponType,
    muzzleFlash: Float,
    gunSkin: GunSkin,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
  ) {
    if (weapon == WeaponType.FISTS) return
    GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
    GLES20.glUniform1f(uEmissive, gunSkin.emissive)
    GLES20.glUniform1f(uMetallic, gunSkin.metallic)
    GLES20.glUniform1f(uRoughness, gunSkin.roughness)

    val barrelTipZ: Float
    when (weapon) {
      WeaponType.PISTOL_9MM -> {
        GLES20.glUniform3fv(uBaseColor, 1, gunSkin.primaryColor, 0)
        drawPart(gunMat, 0f, 0.05f, 0.14f, 0.06f, 0.07f, 0.29f, uModel, meshes.boxMesh)
        GLES20.glUniform3fv(uBaseColor, 1, gunSkin.secondaryColor, 0)
        // Tactical underbarrel fore-support rail so front support hand grips forward barrel cleanly
        drawPart(gunMat, 0f, 0.00f, 0.21f, 0.045f, 0.045f, 0.11f, uModel, meshes.boxMesh)
        GLES20.glUniform3fv(uBaseColor, 1, gunSkin.gripColor, 0)
        drawPart(gunMat, 0f, -0.025f, 0.025f, 0.055f, 0.13f, 0.075f, uModel, meshes.boxMesh)
        barrelTipZ = 0.29f
      }
      WeaponType.SMG_MICRO -> {
        GLES20.glUniform3fv(uBaseColor, 1, gunSkin.primaryColor, 0)
        drawPart(gunMat, 0f, 0.055f, 0.18f, 0.075f, 0.09f, 0.36f, uModel, meshes.boxMesh)
        GLES20.glUniform3fv(uBaseColor, 1, gunSkin.gripColor, 0)
        // Rear pistol grip + front vertical foregrip
        drawPart(gunMat, 0f, -0.025f, 0.015f, 0.054f, 0.12f, 0.072f, uModel, meshes.boxMesh)
        drawPart(gunMat, 0f, -0.015f, 0.24f, 0.048f, 0.11f, 0.065f, uModel, meshes.boxMesh)
        GLES20.glUniform3fv(uBaseColor, 1, gunSkin.secondaryColor, 0)
        drawPart(gunMat, 0f, 0.055f, 0.40f, 0.035f, 0.035f, 0.16f, uModel, meshes.boxMesh)
        drawPart(gunMat, 0f, -0.05f, 0.17f, 0.042f, 0.16f, 0.055f, uModel, meshes.boxMesh)
        barrelTipZ = 0.49f
      }
      WeaponType.SHOTGUN -> {
        GLES20.glUniform3fv(uBaseColor, 1, gunSkin.gripColor, 0)
        drawPart(gunMat, 0f, 0.025f, -0.10f, 0.075f, 0.105f, 0.24f, uModel, meshes.boxMesh)
        // Rear pistol grip for trigger hand
        drawPart(gunMat, 0f, -0.025f, 0.015f, 0.056f, 0.12f, 0.075f, uModel, meshes.boxMesh)
        GLES20.glUniform3fv(uBaseColor, 1, gunSkin.primaryColor, 0)
        drawPart(gunMat, 0f, 0.07f, 0.24f, 0.07f, 0.075f, 0.54f, uModel, meshes.boxMesh)
        GLES20.glUniform3fv(uBaseColor, 1, gunSkin.secondaryColor, 0)
        // Pump foregrip aligned under front support palm
        drawPart(gunMat, 0f, 0.015f, 0.28f, 0.085f, 0.068f, 0.22f, uModel, meshes.boxMesh)
        barrelTipZ = 0.54f
      }
      WeaponType.SNIPER_RIFLE -> {
        GLES20.glUniform3fv(uBaseColor, 1, gunSkin.primaryColor, 0)
        drawPart(gunMat, 0f, 0.035f, -0.14f, 0.068f, 0.105f, 0.26f, uModel, meshes.boxMesh)
        drawPart(gunMat, 0f, 0.065f, 0.19f, 0.072f, 0.095f, 0.48f, uModel, meshes.boxMesh)
        GLES20.glUniform3fv(uBaseColor, 1, gunSkin.gripColor, 0)
        // Rear pistol grip + front handguard grip
        drawPart(gunMat, 0f, -0.025f, 0.015f, 0.056f, 0.125f, 0.075f, uModel, meshes.boxMesh)
        drawPart(gunMat, 0f, 0.015f, 0.27f, 0.065f, 0.06f, 0.18f, uModel, meshes.boxMesh)
        GLES20.glUniform3fv(uBaseColor, 1, gunSkin.secondaryColor, 0)
        drawPart(gunMat, 0f, 0.085f, 0.62f, 0.032f, 0.032f, 0.46f, uModel, meshes.boxMesh)
        drawPart(gunMat, 0f, 0.085f, 0.84f, 0.046f, 0.046f, 0.08f, uModel, meshes.boxMesh)
        drawPart(gunMat, 0f, -0.045f, 0.19f, 0.046f, 0.14f, 0.085f, uModel, meshes.boxMesh)
        drawRotatedPart(gunMat, 0f, 0.150f, 0.20f, 90f, 0f, 0f, 0.052f, 0.28f, 0.052f, uModel, meshes.capsuleMesh)
        GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
        GLES20.glUniform1f(uEmissive, 0.45f)
        GLES20.glUniform3fv(uBaseColor, 1, scopeLensCyan, 0)
        drawPart(gunMat, 0f, 0.150f, 0.34f, 0.042f, 0.042f, 0.018f, uModel, meshes.sphereMesh)
        GLES20.glUniform1f(uEmissive, gunSkin.emissive)
        barrelTipZ = 0.88f
      }
      WeaponType.ASSAULT_RIFLE -> {
        GLES20.glUniform3fv(uBaseColor, 1, gunSkin.gripColor, 0)
        drawPart(gunMat, 0f, 0.035f, -0.12f, 0.07f, 0.105f, 0.24f, uModel, meshes.boxMesh)
        // Rear pistol grip + front angled/vertical foregrip
        drawPart(gunMat, 0f, -0.025f, 0.015f, 0.056f, 0.125f, 0.075f, uModel, meshes.boxMesh)
        drawPart(gunMat, 0f, -0.005f, 0.26f, 0.056f, 0.085f, 0.14f, uModel, meshes.boxMesh)
        GLES20.glUniform3fv(uBaseColor, 1, gunSkin.primaryColor, 0)
        drawPart(gunMat, 0f, 0.075f, 0.20f, 0.075f, 0.095f, 0.46f, uModel, meshes.boxMesh)
        GLES20.glUniform3fv(uBaseColor, 1, gunSkin.secondaryColor, 0)
        drawPart(gunMat, 0f, 0.085f, 0.52f, 0.035f, 0.035f, 0.26f, uModel, meshes.boxMesh)
        drawPart(gunMat, 0f, -0.06f, 0.18f, 0.044f, 0.18f, 0.075f, uModel, meshes.boxMesh)
        barrelTipZ = 0.66f
      }
      WeaponType.FISTS -> barrelTipZ = 0f
    }
    GLES20.glUniform1f(uEmissive, 0f)

    if (muzzleFlash > 0.05f && barrelTipZ > 0f) {
      GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
      GLES20.glUniform1f(uEmissive, 1.8f * muzzleFlash)
      GLES20.glUniform3fv(uBaseColor, 1, muzzleGlow, 0)
      val flashS = (0.14f + muzzleFlash * 0.16f)
      drawPart(gunMat, 0f, 0.08f, barrelTipZ + 0.08f, flashS, flashS, flashS * 1.7f, uModel, meshes.sphereMesh)
      GLES20.glUniform1f(uEmissive, 0f)
    }
  }

  private fun drawTorsoAndVest(
    parent: FloatArray,
    appearance: CharacterAppearance,
    isChubby: Boolean,
    isTall: Boolean,
    hipY: Float,
    shoulderY: Float,
    vestLevel: Int,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
  ) {
    GLES20.glUniform1i(uMaterialType, MaterialSurface.CLOTH.id)
    GLES20.glUniform1f(uMetallic, 0.02f)
    GLES20.glUniform1f(uRoughness, 0.76f)
    GLES20.glUniform3fv(uBaseColor, 1, appearance.tunicColor, 0)

    if (isChubby) {
      drawPart(parent, 0f, 0.96f, 0.02f, 0.80f, 0.82f, 0.76f, uModel, meshes.kurtaTorsoMesh)
    } else if (isTall) {
      drawPart(parent, 0f, 1.15f, 0f, 0.38f, 0.62f, 0.25f, uModel, meshes.capsuleMesh)
      drawPart(parent, 0f, 1.31f, 0.01f, 0.42f, 0.30f, 0.27f, uModel, meshes.sphereMesh)
    } else {
      drawPart(parent, 0f, 1.13f, 0f, 0.40f, 0.58f, 0.26f, uModel, meshes.capsuleMesh)
      drawPart(parent, 0f, 1.28f, 0.01f, 0.44f, 0.30f, 0.28f, uModel, meshes.sphereMesh)
    }

    if (vestLevel >= 3) {
      val isLv4 = vestLevel >= 4
      val plateColor = if (isLv4) floatArrayOf(0.11f, 0.12f, 0.16f) else floatArrayOf(0.16f, 0.21f, 0.29f)
      val trimColor = if (isLv4) floatArrayOf(1.0f, 0.78f, 0.22f) else floatArrayOf(0.18f, 0.90f, 0.98f)
      val vestY = if (isChubby) 1.10f else shoulderY - 0.18f
      val vx = if (isChubby) 0.86f else if (isTall) 0.50f else 0.58f
      val vz = if (isChubby) 0.82f else if (isTall) 0.38f else 0.44f

      GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
      GLES20.glUniform1f(uMetallic, if (isLv4) 0.75f else 0.55f)
      GLES20.glUniform1f(uRoughness, 0.26f)
      GLES20.glUniform3fv(uBaseColor, 1, plateColor, 0)
      drawPart(parent, 0f, vestY, 0.01f, vx, if (isChubby) 0.58f else 0.48f, vz, uModel, meshes.vestMesh)

      // Chest & back ballistic plate + Level 3/4 glowing emblem
      GLES20.glUniform3fv(uBaseColor, 1, plateColor, 0)
      drawPart(parent, 0f, vestY + 0.02f, vz * 0.46f, vx * 0.62f, 0.34f, 0.08f, uModel, meshes.boxMesh)
      drawPart(parent, 0f, vestY + 0.02f, -vz * 0.46f, vx * 0.62f, 0.34f, 0.08f, uModel, meshes.boxMesh)
      if (isLv4) {
        // Extra heavy Titan shoulder pads for Level 4 armor
        drawPart(parent, -vx * 0.54f, shoulderY - 0.01f, 0.01f, 0.16f, 0.14f, 0.22f, uModel, meshes.sphereMesh)
        drawPart(parent, vx * 0.54f, shoulderY - 0.01f, 0.01f, 0.16f, 0.14f, 0.22f, uModel, meshes.sphereMesh)
      }
      GLES20.glUniform1i(uMaterialType, MaterialSurface.EMISSIVE.id)
      GLES20.glUniform1f(uEmissive, 0.75f)
      GLES20.glUniform3fv(uBaseColor, 1, trimColor, 0)
      drawPart(parent, 0f, vestY + 0.05f, vz * 0.51f, vx * 0.40f, 0.08f, 0.03f, uModel, meshes.boxMesh)
      GLES20.glUniform1f(uEmissive, 0f)
      return
    }

    val vest = appearance.vestColor ?: return
    GLES20.glUniform3fv(uBaseColor, 1, vest, 0)
    GLES20.glUniform1f(uRoughness, 0.68f)

    if (isChubby) {
      drawPart(parent, 0f, 1.11f, 0.02f, 0.82f, 0.58f, 0.79f, uModel, meshes.vestMesh)
      if (appearance.brassButtons) {
        GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
        GLES20.glUniform1f(uMetallic, 0.45f)
        GLES20.glUniform1f(uRoughness, 0.28f)
        GLES20.glUniform3fv(uBaseColor, 1, warmButtonColor, 0)
        drawPart(parent, -0.17f, 1.11f, 0.31f, 0.052f, 0.052f, 0.026f, uModel, meshes.sphereMesh)
      }
    } else {
      val vestY = shoulderY - 0.16f
      val vx = if (isTall) 0.43f else 0.45f
      val vz = if (isTall) 0.29f else 0.31f
      drawPart(parent, 0f, vestY, 0.01f, vx, 0.48f, vz, uModel, meshes.vestMesh)
      if (appearance.brassButtons) {
        GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
        GLES20.glUniform1f(uMetallic, 0.65f)
        GLES20.glUniform1f(uRoughness, 0.24f)
        GLES20.glUniform3fv(uBaseColor, 1, warmButtonColor, 0)
        drawPart(parent, -vx * 0.22f, vestY - 0.04f, vz * 0.42f, 0.038f, 0.038f, 0.022f, uModel, meshes.sphereMesh)
      }
    }
  }

  private fun drawPart(
    parent: FloatArray,
    lx: Float,
    ly: Float,
    lz: Float,
    sx: Float,
    sy: Float,
    sz: Float,
    uModel: Int,
    mesh: Mesh,
  ) {
    Matrix.setIdentityM(tmpMat, 0)
    Matrix.translateM(tmpMat, 0, lx, ly, lz)
    Matrix.scaleM(tmpMat, 0, sx, sy, sz)
    Matrix.multiplyMM(modelMat, 0, parent, 0, tmpMat, 0)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    mesh.draw()
  }

  private fun drawRotatedPart(
    parent: FloatArray,
    lx: Float,
    ly: Float,
    lz: Float,
    rotXDeg: Float,
    rotYDeg: Float,
    rotZDeg: Float,
    sx: Float,
    sy: Float,
    sz: Float,
    uModel: Int,
    mesh: Mesh,
  ) {
    Matrix.setIdentityM(tmpMat, 0)
    Matrix.translateM(tmpMat, 0, lx, ly, lz)
    if (abs(rotYDeg) > 0.01f) Matrix.rotateM(tmpMat, 0, rotYDeg, 0f, 1f, 0f)
    if (abs(rotXDeg) > 0.01f) Matrix.rotateM(tmpMat, 0, rotXDeg, 1f, 0f, 0f)
    if (abs(rotZDeg) > 0.01f) Matrix.rotateM(tmpMat, 0, rotZDeg, 0f, 0f, 1f)
    Matrix.scaleM(tmpMat, 0, sx, sy, sz)
    Matrix.multiplyMM(modelMat, 0, parent, 0, tmpMat, 0)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
    mesh.draw()
  }
}

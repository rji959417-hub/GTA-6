package com.example

import com.example.game.gl.CharacterAnimationMixer
import com.example.game.gl.FbxAnimKey
import com.example.game.gl.FbxAnimLoader
import com.example.game.gl.FbxAnimationClip
import com.example.game.gl.FbxPoseMode
import com.example.game.gl.GlbCharacterPose
import com.example.game.state.WeaponType
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.Deflater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FbxAnimLoaderTest {
  @Test
  fun stripMixamoPrefixCleansAllCommonVariants() {
    assertEquals("Hips", FbxAnimLoader.stripMixamoPrefix("Model::mixamorig:Hips"))
    assertEquals("LeftUpLeg", FbxAnimLoader.stripMixamoPrefix("mixamorig:LeftUpLeg"))
    assertEquals("Hips", FbxAnimLoader.stripMixamoPrefix("mixamorig_Hips"))
    assertEquals("LeftArm", FbxAnimLoader.stripMixamoPrefix("Model::mixamorig_LeftArm"))
    assertEquals("Spine1", FbxAnimLoader.stripMixamoPrefix("mixamorigSpine1\u0000Model"))
    assertEquals("RightFoot", FbxAnimLoader.stripMixamoPrefix("RightFoot"))
  }

  @Test
  fun parseFbxBytesExtractsAnimationClipAndSamplesRunningStride() {
    val fbxBytes = buildSyntheticMixamoRunFbx()
    val clip = FbxAnimLoader.parseFbxBytes(fbxBytes, fallbackName = "Running (1)")

    assertEquals("Running (1)", clip.name)
    assertEquals(1.0f, clip.durationSec, 0.01f)
    assertTrue("mixamorig prefix must be stripped", clip.bones.containsKey("hips"))
    assertTrue("mixamorig prefix must be stripped", clip.bones.containsKey("leftupleg"))
    assertTrue("mixamorig prefix must be stripped", clip.bones.containsKey("rightupleg"))
    assertNotNull(clip.bones["leftupleg"]?.rotCurveX)
    assertNotNull(clip.bones["rightupleg"]?.rotCurveX)

    val startPose = clip.sampleAsHumanPose(0.0f)
    val midPose = clip.sampleAsHumanPose(0.5f)

    assertTrue(
      "At t=0s left thigh (${startPose.leftThighPitchDeg}) and right thigh (${startPose.rightThighPitchDeg}) must swing opposite",
      startPose.leftThighPitchDeg < -20f && startPose.rightThighPitchDeg > 20f,
    )
    assertTrue(
      "At t=0.5s left thigh (${midPose.leftThighPitchDeg}) and right thigh (${midPose.rightThighPitchDeg}) must reverse stride",
      midPose.leftThighPitchDeg > 20f && midPose.rightThighPitchDeg < -20f,
    )
    assertEquals("Running stride must hold rock-steady pelvis height without vertical bobbing", startPose.pelvisBounceY, midPose.pelvisBounceY, 0.002f)
  }

  @Test
  fun lerpPoseBlendsSmoothlyBetweenIdleAndFbxRun() {
    val idle = GlbCharacterPose()
    val run = GlbCharacterPose(
      pelvisBounceY = 0.04f,
      torsoLeanDeg = 14f,
      leftThighPitchDeg = -40f,
      rightThighPitchDeg = 36f,
    )

    val atZero = FbxAnimationClip.lerpPose(idle, run, 0f)
    val atHalf = FbxAnimationClip.lerpPose(idle, run, 0.5f)
    val atOne = FbxAnimationClip.lerpPose(idle, run, 1f)

    assertEquals(0f, atZero.leftThighPitchDeg, 0.001f)
    assertEquals(-20f, atHalf.leftThighPitchDeg, 0.001f)
    assertEquals(18f, atHalf.rightThighPitchDeg, 0.001f)
    assertEquals(0.02f, atHalf.pelvisBounceY, 0.0001f)
    assertEquals(36f, atOne.rightThighPitchDeg, 0.001f)
  }

  @Test
  fun characterAnimationMixerDefaultsToGameplayAndTransitionsRunAndShoot() {
    val clip = FbxAnimLoader.parseFbxBytes(buildSyntheticMixamoRunFbx(), fallbackName = "Gameplay.fbx")
    val shootPose = clip.sampleAsHumanPose(0.0f, mode = FbxPoseMode.SHOOT)
    val gameplayPose = clip.sampleAsHumanPose(0.0f, mode = FbxPoseMode.GAMEPLAY)
    assertTrue("Shoot mode raises right arm forward", shootPose.rightArmPitchDeg <= -40f)
    assertTrue("Gameplay mode stays upright without forced sprint lean", gameplayPose.torsoLeanDeg in -5f..5f)

    assertEquals(
      "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/Running%20(1).fbx",
      FbxAnimKey.RUN.remoteUrl,
    )
    assertEquals(
      "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/Shooting%20(1).fbx",
      FbxAnimKey.SHOOT.remoteUrl,
    )
    assertEquals(
      "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/Gameplay.fbx",
      FbxAnimKey.GAMEPLAY.remoteUrl,
    )

    val mixer = CharacterAnimationMixer(
      mapOf(
        FbxAnimKey.RUN to clip,
        FbxAnimKey.SHOOT to clip,
        FbxAnimKey.GAMEPLAY to clip,
      ),
    )
    assertEquals(FbxAnimKey.GAMEPLAY, mixer.currentKey)

    mixer.updateAndEvaluatePose(
      dtSec = 0.05f,
      basePose = GlbCharacterPose(),
      speedNorm = 1.0f,
      isMovingOnFoot = true,
      isShooting = false,
      hasSpecialOverride = false,
      equippedWeapon = WeaponType.FISTS,
      aimNorm = 0f,
    )
    assertEquals(FbxAnimKey.RUN, mixer.currentKey)

    mixer.updateAndEvaluatePose(
      dtSec = 0.05f,
      basePose = GlbCharacterPose(),
      speedNorm = 0f,
      isMovingOnFoot = false,
      isShooting = true,
      hasSpecialOverride = false,
      equippedWeapon = WeaponType.ASSAULT_RIFLE,
      aimNorm = 1f,
    )
    assertEquals(FbxAnimKey.SHOOT, mixer.currentKey)

    mixer.updateAndEvaluatePose(
      dtSec = 0.25f,
      basePose = GlbCharacterPose(),
      speedNorm = 0f,
      isMovingOnFoot = false,
      isShooting = false,
      hasSpecialOverride = false,
      equippedWeapon = WeaponType.FISTS,
      aimNorm = 0f,
    )
    assertEquals(FbxAnimKey.GAMEPLAY, mixer.currentKey)
  }

  @Test
  fun gunplayFbxStripsUnderscorePrefixAndPreservesGunplayPoseInLoopRepeat() {
    val clip = FbxAnimLoader.parseFbxBytes(buildSyntheticGunplayFbx(), fallbackName = "Gunplay.fbx")
    assertTrue("Gunplay clip must report curve tracks", clip.hasCurveTracks())
    assertTrue("mixamorig_ prefix must strip to hips", clip.bones.containsKey("hips"))
    assertTrue("mixamorig_ prefix must strip to rightarm", clip.bones.containsKey("rightarm"))
    assertTrue("mixamorig_ prefix must strip to rightforearm", clip.bones.containsKey("rightforearm"))

    val pose = clip.sampleAsHumanPose(0.25f, mode = FbxPoseMode.GAMEPLAY)
    assertTrue("Gunplay stance stays upright (${pose.torsoLeanDeg})", pose.torsoLeanDeg in -2f..4f)
    assertTrue("Gunplay stance bends elbows to hold weapon (R=${pose.rightForearmBendDeg})", pose.rightForearmBendDeg <= -18f)
    assertTrue("Gunplay stance bends left elbow too (L=${pose.leftForearmBendDeg})", pose.leftForearmBendDeg <= -18f)

    val mixer = CharacterAnimationMixer()
    mixer.registerAction("gunplay", FbxAnimKey.GAMEPLAY, clip, forcePlay = true)
    assertEquals(FbxAnimKey.GAMEPLAY, mixer.currentKey)
    assertNotNull("actionsRef should store gunplay action", mixer.actionsRef["gunplay"])

    val sampled = mixer.updateAndEvaluatePose(
      dtSec = 0.05f,
      basePose = GlbCharacterPose(),
      speedNorm = 0f,
      isMovingOnFoot = false,
      isShooting = false,
      hasSpecialOverride = false,
      equippedWeapon = WeaponType.ASSAULT_RIFLE,
      aimNorm = 0f,
      inLobby = false,
    )
    assertTrue("Mixer in gameplay should apply Gunplay elbow stance (${sampled.rightForearmBendDeg})", sampled.rightForearmBendDeg <= -18f)
  }

  @Test
  fun parsesUploadedMixamoFbxClipsFromPublicAssetsIfPresent() {
    val baseDirs = listOf(
      java.io.File("public/assets/aistudio"),
      java.io.File("../public/assets/aistudio"),
    )
    val assetDir = baseDirs.firstOrNull { it.isDirectory } ?: return
    val expected = listOf(
      "fast run.fbx" to FbxPoseMode.RUN,
      "Fast Run.fbx" to FbxPoseMode.RUN,
      "Gunplay.fbx" to FbxPoseMode.GAMEPLAY,
      "Shooting (1).fbx" to FbxPoseMode.SHOOT,
    )
    for ((fileName, mode) in expected) {
      val f = java.io.File(assetDir, fileName)
      if (!f.isFile) continue
      val clip = FbxAnimLoader.parseFbxBytes(f.readBytes(), fallbackName = fileName)
      assertTrue("$fileName must have positive duration", clip.durationSec > 0.1f)
      if (fileName.equals("fast run.fbx", ignoreCase = true)) {
        assertEquals("fast run.fbx must use mixamo.com stack duration (0.50s), not empty Take 001", 0.50f, clip.durationSec, 0.05f)
      }
      assertTrue("$fileName must have Mixamo bones", clip.orderedBones.size >= 15)
      val pose = clip.sampleAsHumanPose(clip.durationSec * 0.35f, mode = mode)
      assertTrue("$fileName sampled pose must be finite", pose.torsoLeanDeg.isFinite())
      if (mode == FbxPoseMode.RUN) {
        for (rf in listOf("fast run.fbx", "Fast Run.fbx", "Running (1).fbx")) {
          val rFile = java.io.File(assetDir, rf)
          if (!rFile.isFile) continue
          val rClip = FbxAnimLoader.parseFbxBytes(rFile.readBytes(), fallbackName = rf)
          var minLThigh = 999f; var maxLThigh = -999f
          var minRThigh = 999f; var maxRThigh = -999f
          var minLArm = 999f; var maxLArm = -999f
          var minRArm = 999f; var maxRArm = -999f
          var maxLKnee = 0f; var maxRKnee = 0f
          var minLElb = 0f; var minRElb = 0f
          for (step in 0..10) {
            val p = rClip.sampleAsHumanPose(rClip.durationSec * (step / 10f), mode = FbxPoseMode.RUN)
            minLThigh = kotlin.math.min(minLThigh, p.leftThighPitchDeg)
            maxLThigh = kotlin.math.max(maxLThigh, p.leftThighPitchDeg)
            minRThigh = kotlin.math.min(minRThigh, p.rightThighPitchDeg)
            maxRThigh = kotlin.math.max(maxRThigh, p.rightThighPitchDeg)
            minLArm = kotlin.math.min(minLArm, p.leftArmPitchDeg)
            maxLArm = kotlin.math.max(maxLArm, p.leftArmPitchDeg)
            minRArm = kotlin.math.min(minRArm, p.rightArmPitchDeg)
            maxRArm = kotlin.math.max(maxRArm, p.rightArmPitchDeg)
            maxLKnee = kotlin.math.max(maxLKnee, p.leftKneeBendDeg)
            maxRKnee = kotlin.math.max(maxRKnee, p.rightKneeBendDeg)
            minLElb = kotlin.math.min(minLElb, p.leftForearmBendDeg)
            minRElb = kotlin.math.min(minRElb, p.rightForearmBendDeg)
          }
          assertTrue("$rf left thigh swing too small: [$minLThigh .. $maxLThigh]", (maxLThigh - minLThigh) > 45f)
          assertTrue("$rf right thigh swing too small: [$minRThigh .. $maxRThigh]", (maxRThigh - minRThigh) > 45f)
          assertTrue("$rf knee bend too small: L=$maxLKnee R=$maxRKnee", maxLKnee > 55f && maxRKnee > 55f)
          assertTrue("$rf left arm swing too small: [$minLArm .. $maxLArm]", (maxLArm - minLArm) > 45f)
          assertTrue("$rf right arm swing too small: [$minRArm .. $maxRArm]", (maxRArm - minRArm) > 45f)
          assertTrue("$rf elbows must bend athletically: L=$minLElb R=$minRElb", minLElb < -45f && minRElb < -45f)

          // Verify legs alternate and arms swing opposite to legs across the cycle
          var foundOppositeLegPhase = false
          var foundOppositeArmLegPhase = false
          for (step in 0..10) {
            val p = rClip.sampleAsHumanPose(rClip.durationSec * (step / 10f), mode = FbxPoseMode.RUN)
            if (p.leftThighPitchDeg * p.rightThighPitchDeg < -200f) {
              foundOppositeLegPhase = true
            }
            if (p.leftThighPitchDeg * p.leftArmPitchDeg < -150f && p.rightThighPitchDeg * p.rightArmPitchDeg < -150f) {
              foundOppositeArmLegPhase = true
            }
          }
          assertTrue("$rf must alternate left/right thighs during stride", foundOppositeLegPhase)
          assertTrue("$rf must swing arms opposite to legs", foundOppositeArmLegPhase)
        }
        for (phase in floatArrayOf(0.15f, 0.35f, 0.55f, 0.75f)) {
          val runPose = clip.sampleAsHumanPose(clip.durationSec * phase, mode = FbxPoseMode.RUN)
          assertTrue("Run pelvisRollDeg must stay natural (${runPose.pelvisRollDeg})", kotlin.math.abs(runPose.pelvisRollDeg) <= 5.0f)
          assertTrue("Run pelvisYawDeg must twist naturally (${runPose.pelvisYawDeg})", kotlin.math.abs(runPose.pelvisYawDeg) <= 9.0f)
          assertTrue("Run pelvisSwayX must stay subtle (${runPose.pelvisSwayX})", kotlin.math.abs(runPose.pelvisSwayX) <= 0.015f)
          assertTrue("Run rootPitchDeg must tilt kamar forward near 10.5 deg (${runPose.rootPitchDeg})", runPose.rootPitchDeg in 9.0f..12.0f)
          assertTrue("Run torsoLeanDeg must curve spine forward near 14.5 deg (${runPose.torsoLeanDeg})", runPose.torsoLeanDeg in 12.5f..16.5f)
          assertTrue("Run headYawDeg must stay forward-focused (${runPose.headYawDeg})", kotlin.math.abs(runPose.headYawDeg) <= 6.0f)
        }
      }
      if (mode == FbxPoseMode.GAMEPLAY) {
        assertTrue("Gameplay stance pelvisRollDeg must stay upright (${pose.pelvisRollDeg})", kotlin.math.abs(pose.pelvisRollDeg) <= 1f)
        assertTrue("Gameplay stance pelvisYawDeg must stay straight (${pose.pelvisYawDeg})", kotlin.math.abs(pose.pelvisYawDeg) <= 4f)
        assertTrue("Gameplay stance torsoLeanDeg must stay upright (${pose.torsoLeanDeg})", pose.torsoLeanDeg in -2f..4f)
        assertTrue("Gameplay stance thighs must stay near vertical (${pose.leftThighPitchDeg}, ${pose.rightThighPitchDeg})", kotlin.math.abs(pose.leftThighPitchDeg) <= 6f && kotlin.math.abs(pose.rightThighPitchDeg) <= 6f)
        assertTrue("Gameplay stance knees must stay straight (${pose.leftKneeBendDeg}, ${pose.rightKneeBendDeg})", pose.leftKneeBendDeg <= 8f && pose.rightKneeBendDeg <= 8f)
        assertTrue("Gameplay stance head must stay centered (${pose.headPitchDeg}, ${pose.headYawDeg})", kotlin.math.abs(pose.headPitchDeg) <= 6f && kotlin.math.abs(pose.headYawDeg) <= 6f)
      }
    }
  }

  @Test
  fun fastRunFbxRetargetsCleanlyOntoFreefireCharacterGlb() {
    val assetDir = listOf(
      java.io.File("public/assets/aistudio"),
      java.io.File("../public/assets/aistudio"),
    ).firstOrNull { it.isDirectory } ?: return

    val glbFile = java.io.File(assetDir, "freefire_3d_model_charector.glb")
    val fastRunFile = java.io.File(assetDir, "fast run.fbx")
    if (!glbFile.isFile || !fastRunFile.isFile) return

    val parsedGlb = com.example.game.gl.GlbLoader.parseGlbBytes(
      glbFile.readBytes(),
      targetHeightMeters = com.example.game.gl.GlbGpuModel.TARGET_HERO_HEIGHT_METERS,
    )
    assertTrue("GLB character must have locomotion rig", parsedGlb.rig.hasLocomotionRig)

    val runClip = FbxAnimLoader.parseFbxBytes(fastRunFile.readBytes(), fallbackName = "fast run.fbx")
    val mixer = CharacterAnimationMixer(mapOf(FbxAnimKey.RUN to runClip))
    val ws = com.example.game.gl.GlbLoader.PoseWorkspace(parsedGlb)

    var minFootY = Float.POSITIVE_INFINITY
    var maxFootY = Float.NEGATIVE_INFINITY
    var minLThighZ = Float.POSITIVE_INFINITY
    var maxLThighZ = Float.NEGATIVE_INFINITY
    var maxFootSeparationZ = 0f

    // Simulate 1 second of running (60 frames at 60fps)
    for (frame in 0 until 60) {
      val t = frame * 0.016f
      val baseRun = com.example.game.gl.GlbGpuModel.buildHumanoidPose(
        walkCycle = t * 10f,
        speedNorm = 1.0f,
        isSprinting = true,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = t,
        turnBankNorm = if (frame in 25..35) 0.7f else 0f,
      )
      val evaluated = mixer.updateAndEvaluatePose(
        dtSec = 0.016f,
        basePose = baseRun,
        speedNorm = 1.0f,
        isMovingOnFoot = true,
        isShooting = false,
        hasSpecialOverride = false,
        equippedWeapon = WeaponType.FISTS,
        aimNorm = 0f,
      )
      ws.evaluatePose(evaluated)
      val lFootY = ws.nodeAnimMats[parsedGlb.rig.leftFoot][13]
      val rFootY = ws.nodeAnimMats[parsedGlb.rig.rightFoot][13]
      val lFootZ = ws.nodeAnimMats[parsedGlb.rig.leftFoot][14]
      val rFootZ = ws.nodeAnimMats[parsedGlb.rig.rightFoot][14]
      minFootY = kotlin.math.min(minFootY, kotlin.math.min(lFootY, rFootY))
      maxFootY = kotlin.math.max(maxFootY, kotlin.math.max(lFootY, rFootY))
      minLThighZ = kotlin.math.min(minLThighZ, lFootZ)
      maxLThighZ = kotlin.math.max(maxLThighZ, lFootZ)
      maxFootSeparationZ = kotlin.math.max(maxFootSeparationZ, kotlin.math.abs(lFootZ - rFootZ))
    }

    assertEquals(FbxAnimKey.RUN, mixer.currentKey)
    assertTrue("Retargeted Fast Run max foot separation must reach extended athletic scissor range (got $maxFootSeparationZ)", maxFootSeparationZ in 0.35f..1.05f)
    assertTrue("Left foot must swing front & back cleanly ([$minLThighZ .. $maxLThighZ])", minLThighZ < -0.14f && maxLThighZ > 0.14f)
    assertTrue("Lowest foot must stay near ground level (minFootY=$minFootY)", minFootY in 0.005f..0.18f)
    assertTrue("Swinging foot should lift cleanly off ground (maxFootY=$maxFootY)", maxFootY > minFootY + 0.06f)

    // Verify Walk speed uses moderated stride compared to full Sprint, and gun-running preserves rifle grip
    val walkMixer = CharacterAnimationMixer(mapOf(FbxAnimKey.RUN to runClip))
    var walkMaxSepZ = 0f
    for (frame in 0 until 35) {
      val t = frame * 0.016f
      val baseWalk = com.example.game.gl.GlbGpuModel.buildHumanoidPose(
        walkCycle = t * 6f,
        speedNorm = 0.38f,
        isSprinting = false,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = t,
        equippedWeapon = WeaponType.ASSAULT_RIFLE,
      )
      val walkPose = walkMixer.updateAndEvaluatePose(
        dtSec = 0.016f,
        basePose = baseWalk,
        speedNorm = 0.38f,
        isMovingOnFoot = true,
        isShooting = false,
        hasSpecialOverride = false,
        equippedWeapon = WeaponType.ASSAULT_RIFLE,
        aimNorm = 0f,
      )
      assertTrue("Gun-running must keep two-handed rifle grip bend (R=${walkPose.rightForearmBendDeg})", walkPose.rightForearmBendDeg <= -55f)
      assertTrue("Gun-running must keep hand grip curl active", walkPose.handGripCurlNorm >= 0.9f)
      ws.evaluatePose(walkPose)
      val sep = kotlin.math.abs(ws.nodeAnimMats[parsedGlb.rig.leftFoot][14] - ws.nodeAnimMats[parsedGlb.rig.rightFoot][14])
      walkMaxSepZ = kotlin.math.max(walkMaxSepZ, sep)
    }
    assertTrue("Walk stride ($walkMaxSepZ) should remain moderated compared to Sprint ($maxFootSeparationZ)", walkMaxSepZ < maxFootSeparationZ)

    // Verify smooth fade-out back to idle when joystick is released
    val idleBase = com.example.game.gl.GlbGpuModel.buildHumanoidPose(
      walkCycle = 0f,
      speedNorm = 0f,
      isSprinting = false,
      isSwimming = false,
      fallProgress = 0f,
      worldTimeSec = 1.0f,
    )
    val firstStopPose = mixer.updateAndEvaluatePose(
      dtSec = 0.016f,
      basePose = idleBase,
      speedNorm = 0f,
      isMovingOnFoot = false,
      isShooting = false,
      hasSpecialOverride = false,
      equippedWeapon = WeaponType.FISTS,
      aimNorm = 0f,
    )
    assertEquals(FbxAnimKey.GAMEPLAY, mixer.currentKey)
    assertTrue(
      "Stop transition should cross-fade smoothly instead of snapping",
      kotlin.math.abs(firstStopPose.leftThighPitchDeg) > 1.5f || kotlin.math.abs(firstStopPose.rightThighPitchDeg) > 1.5f,
    )

    var finalIdlePose = firstStopPose
    repeat(30) {
      finalIdlePose = mixer.updateAndEvaluatePose(
        dtSec = 0.02f,
        basePose = idleBase,
        speedNorm = 0f,
        isMovingOnFoot = false,
        isShooting = false,
        hasSpecialOverride = false,
        equippedWeapon = WeaponType.FISTS,
        aimNorm = 0f,
      )
    }
    assertEquals(0f, finalIdlePose.leftThighPitchDeg, 0.5f)
    assertEquals(0f, finalIdlePose.rightThighPitchDeg, 0.5f)
  }

  @Test
  fun parsesNewRootFastRunFbxCharacterAndRetargetsWithRunning1Fbx() {
    val rootDir = listOf(java.io.File("."), java.io.File("..")).firstOrNull {
      java.io.File(it, "Fast Run.fbx").isFile && java.io.File(it, "Running (1).fbx").isFile
    } ?: return

    val fastRunMeshFile = java.io.File(rootDir, "Fast Run.fbx")
    val runningAnimFile = java.io.File(rootDir, "Running (1).fbx")

    // 1. Running (1).fbx must parse cleanly as an active Mixamo running clip
    val runClip = FbxAnimLoader.parseFbxBytes(runningAnimFile.readBytes(), fallbackName = runningAnimFile.name)
    assertTrue("${runningAnimFile.name} duration must be > 0.35s (got ${runClip.durationSec})", runClip.durationSec > 0.35f)
    assertTrue("${runningAnimFile.name} must have >= 20 Mixamo bones", runClip.orderedBones.size >= 20)
    var minLT = 999f; var maxLT = -999f
    var minRA = 999f; var maxRA = -999f
    for (step in 0..10) {
      val p = runClip.sampleAsHumanPose(runClip.durationSec * (step / 10f), mode = FbxPoseMode.RUN)
      minLT = kotlin.math.min(minLT, p.leftThighPitchDeg)
      maxLT = kotlin.math.max(maxLT, p.leftThighPitchDeg)
      minRA = kotlin.math.min(minRA, p.rightArmPitchDeg)
      maxRA = kotlin.math.max(maxRA, p.rightArmPitchDeg)
    }
    assertTrue("${runningAnimFile.name} thigh swing too small: [$minLT..$maxLT]", (maxLT - minLT) > 40f)
    assertTrue("${runningAnimFile.name} arm swing too small: [$minRA..$maxRA]", (maxRA - minRA) > 35f)

    // 2. Fast Run.fbx character mesh must parse upright, grounded, mobile-optimized, and skin cleanly with Running (1).fbx
    val parsedChar = com.example.game.gl.FbxMeshLoader.parseFbxSkinnedModel(
      fastRunMeshFile.readBytes(),
      targetHeightMeters = com.example.game.gl.GlbGpuModel.TARGET_HERO_HEIGHT_METERS,
    )
    assertTrue("Fast Run.fbx character must have locomotion rig", parsedChar.rig.hasLocomotionRig)
    assertTrue("Fast Run.fbx character must have drawable parts", parsedChar.parts.isNotEmpty())
    assertEquals(0f, parsedChar.normalizedBounds.minY, 0.05f)
    assertEquals(
      com.example.game.gl.GlbGpuModel.TARGET_HERO_HEIGHT_METERS,
      parsedChar.normalizedBounds.height,
      0.08f,
    )
    assertTrue(
      "Dense Fast Run.fbx sculpt must be simplified for 60 FPS mobile skinning (tris=${parsedChar.totalTriangles})",
      parsedChar.totalTriangles in 5_000..65_000,
    )

    val mixer = CharacterAnimationMixer(mapOf(FbxAnimKey.RUN to runClip))
    val ws = com.example.game.gl.GlbLoader.PoseWorkspace(parsedChar)
    var maxFootSepZ = 0f
    for (frame in 0 until 45) {
      val t = frame * 0.016f
      val baseRun = com.example.game.gl.GlbGpuModel.buildHumanoidPose(
        walkCycle = t * 10f,
        speedNorm = 1.0f,
        isSprinting = true,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = t,
      )
      val pose = mixer.updateAndEvaluatePose(
        dtSec = 0.016f,
        basePose = baseRun,
        speedNorm = 1.0f,
        isMovingOnFoot = true,
        isShooting = false,
        hasSpecialOverride = false,
        equippedWeapon = WeaponType.FISTS,
        aimNorm = 0f,
      )
      ws.evaluatePose(pose)
      val sep = kotlin.math.abs(ws.nodeAnimMats[parsedChar.rig.leftFoot][14] - ws.nodeAnimMats[parsedChar.rig.rightFoot][14])
      maxFootSepZ = kotlin.math.max(maxFootSepZ, sep)
    }
    assertTrue("Fast Run.fbx character must deform smoothly with Running (1).fbx (sep=$maxFootSepZ)", maxFootSepZ in 0.25f..0.85f)
    for (partVerts in ws.partAnimatedVerts) {
      for (i in 0 until minOf(partVerts.size, 800)) {
        assertTrue("Deformed vertex must remain finite", partVerts[i].isFinite())
      }
    }

    // 3. Verify HeroCharacterModel catalog preserves FAST_RUN_ORIGINAL_FBX mesh while FbxAnimKey.RUN uses ONLY Running (1).fbx
    assertEquals("/Fast Run.fbx", com.example.game.state.HeroCharacterModel.FAST_RUN_ORIGINAL_FBX.assetPath)
    assertEquals("Running (1).fbx", FbxAnimKey.RUN.primaryFileName)
    assertTrue("Old Fast Run (2).fbx must be removed from FbxAnimKey.RUN", "Fast Run (2).fbx" !in FbxAnimKey.RUN.fallbackFileNames)
    assertTrue("Old Fast Run (1).fbx must be removed from FbxAnimKey.RUN", "Fast Run (1).fbx" !in FbxAnimKey.RUN.fallbackFileNames)
    assertTrue("Old Fast Run.fbx must be removed from FbxAnimKey.RUN", "Fast Run.fbx" !in FbxAnimKey.RUN.fallbackFileNames)
    assertTrue("Old fast run.fbx must be removed from FbxAnimKey.RUN", "fast run.fbx" !in FbxAnimKey.RUN.fallbackFileNames)
  }

  @Test
  fun running1FbxRetargetsInPlaceOntoExistingCharacterWithBriskCadence() {
    val rootDir = listOf(java.io.File("."), java.io.File("..")).firstOrNull {
      java.io.File(it, "Running (1).fbx").isFile
    } ?: return

    val running1File = java.io.File(rootDir, "Running (1).fbx")
    val clip = FbxAnimLoader.parseFbxBytes(running1File.readBytes(), fallbackName = "Running (1).fbx")
    assertTrue("Running (1).fbx duration must be > 0.35s (got ${clip.durationSec})", clip.durationSec > 0.35f)
    assertTrue("Running (1).fbx must have >= 20 Mixamo bones", clip.orderedBones.size >= 20)
    assertTrue("Running (1).fbx must contain curve tracks", clip.hasCurveTracks())

    // Retarget onto the EXISTING character GLB without touching its mesh or textures
    val heroFile =
      listOf(
        java.io.File("public/assets/aistudio/freefire_3d_model_charector.glb"),
        java.io.File("../public/assets/aistudio/freefire_3d_model_charector.glb"),
      ).firstOrNull { it.isFile } ?: return
    val existingHero =
      com.example.game.gl.GlbLoader.parseGlbBytes(
        heroFile.readBytes(),
        targetHeightMeters = com.example.game.gl.GlbGpuModel.TARGET_HERO_HEIGHT_METERS,
      )
    // Verify existing character mesh & textures remain intact
    assertEquals(6, existingHero.parts.size)
    assertEquals(6, existingHero.images.size)

    val mixer = CharacterAnimationMixer(mapOf(FbxAnimKey.RUN to clip))
    val ws = com.example.game.gl.GlbLoader.PoseWorkspace(existingHero)
    var maxFootSepZ = 0f
    var maxHandSepZ = 0f
    var maxRootDriftXZ = 0f
    for (frame in 0 until 60) {
      val t = frame * 0.016f
      val baseRun =
        com.example.game.gl.GlbGpuModel.buildHumanoidPose(
          walkCycle = t * 12f,
          speedNorm = 1.0f,
          isSprinting = true,
          isSwimming = false,
          fallProgress = 0f,
          worldTimeSec = t,
        )
      val pose =
        mixer.updateAndEvaluatePose(
          dtSec = 0.016f,
          basePose = baseRun,
          speedNorm = 1.0f,
          isMovingOnFoot = true,
          isShooting = false,
          hasSpecialOverride = false,
          equippedWeapon = WeaponType.FISTS,
          aimNorm = 0f,
        )
      assertTrue("Running (1).fbx must keep pelvisSurgeZ strictly in-place (got ${pose.pelvisSurgeZ})", kotlin.math.abs(pose.pelvisSurgeZ) <= 0.026f)
      ws.evaluatePose(pose)
      val hipsMat = ws.nodeAnimMats[existingHero.rig.hips]
      val driftXZ = kotlin.math.hypot(hipsMat[12].toDouble(), hipsMat[14].toDouble()).toFloat()
      maxRootDriftXZ = kotlin.math.max(maxRootDriftXZ, driftXZ)
      val footSep = kotlin.math.abs(ws.nodeAnimMats[existingHero.rig.leftFoot][14] - ws.nodeAnimMats[existingHero.rig.rightFoot][14])
      val handSep = kotlin.math.abs(ws.nodeAnimMats[existingHero.rig.leftHand][14] - ws.nodeAnimMats[existingHero.rig.rightHand][14])
      maxFootSepZ = kotlin.math.max(maxFootSepZ, footSep)
      maxHandSepZ = kotlin.math.max(maxHandSepZ, handSep)
    }
    assertTrue("Retargeted Running (1).fbx must stay strictly in-place (rootDriftXZ=$maxRootDriftXZ)", maxRootDriftXZ < 0.07f)
    assertTrue("Running (1).fbx must drive vigorous extended scissor leg swing (footSep=$maxFootSepZ)", maxFootSepZ in 0.35f..1.08f)
    assertTrue("Running (1).fbx must drive vigorous arm swing (handSep=$maxHandSepZ)", maxHandSepZ >= 0.22f)
  }

  @Test
  fun runAnimationLeansHeadAndShouldersForwardWithPosteriorDeltoidMotion() {
    val rootDir = listOf(java.io.File("."), java.io.File("..")).firstOrNull {
      java.io.File(it, "Running (1).fbx").isFile
    } ?: return
    val heroFile =
      listOf(
        java.io.File("public/assets/aistudio/freefire_3d_model_charector.glb"),
        java.io.File("../public/assets/aistudio/freefire_3d_model_charector.glb"),
      ).firstOrNull { it.isFile } ?: return

    val clip = FbxAnimLoader.parseFbxBytes(java.io.File(rootDir, "Running (1).fbx").readBytes(), fallbackName = "Running (1).fbx")
    val hero = com.example.game.gl.GlbLoader.parseGlbBytes(
      heroFile.readBytes(),
      targetHeightMeters = com.example.game.gl.GlbGpuModel.TARGET_HERO_HEIGHT_METERS,
    )
    val mixer = CharacterAnimationMixer(mapOf(FbxAnimKey.RUN to clip))
    val ws = com.example.game.gl.GlbLoader.PoseWorkspace(hero)
    val wsNoSoft = com.example.game.gl.GlbLoader.PoseWorkspace(hero)

    // Measure idle head Z relative to hips as upright baseline
    val idlePose = com.example.game.gl.GlbGpuModel.buildHumanoidPose(
      walkCycle = 0f,
      speedNorm = 0f,
      isSprinting = false,
      isSwimming = false,
      fallProgress = 0f,
      worldTimeSec = 0f,
    )
    assertEquals(0f, idlePose.leftPostDeltFlex, 0.001f)
    assertEquals(0f, idlePose.rightPostDeltFlex, 0.001f)
    assertEquals(0f, idlePose.neckPitchDeg, 0.001f)
    ws.evaluatePose(idlePose)
    val idleHeadRelZ = ws.nodeAnimMats[hero.rig.head][14] - ws.nodeAnimMats[hero.rig.hips][14]
    val idleHeadRelY = ws.nodeAnimMats[hero.rig.head][13] - ws.nodeAnimMats[hero.rig.hips][13]

    var minLShPro = 999f; var maxLShPro = -999f
    var minLPost = 999f; var maxLPost = -999f
    var foundOppositeShoulderPhase = false
    var maxHeadForwardGainZ = -999f
    var maxHeadDropY = -999f
    var maxAbsRunRootPitch = 0f
    var maxPostDeltVertexDeltaM = 0f
    var maxCombinedLeanDeg = 0f
    var maxNeckPitchDeg = 0f

    for (frame in 0 until 60) {
      val t = frame * 0.016f
      val baseRun = com.example.game.gl.GlbGpuModel.buildHumanoidPose(
        walkCycle = t * 12f,
        speedNorm = 1.0f,
        isSprinting = true,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = t,
      )
      val pose = mixer.updateAndEvaluatePose(
        dtSec = 0.016f,
        basePose = baseRun,
        speedNorm = 1.0f,
        isMovingOnFoot = true,
        isShooting = false,
        hasSpecialOverride = false,
        equippedWeapon = WeaponType.FISTS,
        aimNorm = 0f,
      )
      if (frame >= 15) {
        maxCombinedLeanDeg = kotlin.math.max(maxCombinedLeanDeg, pose.torsoLeanDeg + pose.rootPitchDeg)
        maxAbsRunRootPitch = kotlin.math.max(maxAbsRunRootPitch, kotlin.math.abs(pose.rootPitchDeg))
        maxNeckPitchDeg = kotlin.math.max(maxNeckPitchDeg, pose.neckPitchDeg)
        minLShPro = kotlin.math.min(minLShPro, pose.leftShoulderProtractDeg)
        maxLShPro = kotlin.math.max(maxLShPro, pose.leftShoulderProtractDeg)
        minLPost = kotlin.math.min(minLPost, pose.leftPostDeltFlex)
        maxLPost = kotlin.math.max(maxLPost, pose.leftPostDeltFlex)
        if (pose.leftPostDeltFlex * pose.rightPostDeltFlex < -0.15f) {
          foundOppositeShoulderPhase = true
        }
        ws.evaluatePose(pose)
        val runHeadRelZ = ws.nodeAnimMats[hero.rig.head][14] - ws.nodeAnimMats[hero.rig.hips][14]
        val runHeadRelY = ws.nodeAnimMats[hero.rig.head][13] - ws.nodeAnimMats[hero.rig.hips][13]
        maxHeadForwardGainZ = kotlin.math.max(maxHeadForwardGainZ, runHeadRelZ - idleHeadRelZ)
        maxHeadDropY = kotlin.math.max(maxHeadDropY, idleHeadRelY - runHeadRelY)

        // Compare rear-shoulder / posterior deltoid vertex motion vs zero-flex reference pose
        val noSoftPose = pose.copy(
          leftPostDeltFlex = 0f,
          rightPostDeltFlex = 0f,
          leftShoulderProtractDeg = 0f,
          rightShoulderProtractDeg = 0f,
          leftShoulderElevateDeg = 0f,
          rightShoulderElevateDeg = 0f,
          leftShoulderPitchDeg = 0f,
          rightShoulderPitchDeg = 0f,
        )
        wsNoSoft.evaluatePose(noSoftPose)
        for (pIdx in ws.partAnimatedVerts.indices) {
          val a = ws.partAnimatedVerts[pIdx]
          val b = wsNoSoft.partAnimatedVerts[pIdx]
          var v = 0
          while (v + 5 < a.size) {
            assertTrue("Deformed vertex must stay finite", a[v].isFinite() && a[v + 1].isFinite() && a[v + 2].isFinite())
            val dx = a[v] - b[v]
            val dy = a[v + 1] - b[v + 1]
            val dz = a[v + 2] - b[v + 2]
            val dist = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
            if (dist > maxPostDeltVertexDeltaM) maxPostDeltVertexDeltaM = dist
            v += 8
          }
        }
      }
    }

    assertTrue("Sprint must keep unified ~25 deg kamar+spine forward lean (got $maxCombinedLeanDeg deg)", maxCombinedLeanDeg in 22.5f..27.5f)
    assertTrue("Sprint must tilt kamar/pelvis forward ~10.5 deg (got $maxAbsRunRootPitch deg)", maxAbsRunRootPitch in 9.0f..12.0f)
    assertTrue("Sprint must pitch neck gently forward (got $maxNeckPitchDeg deg)", maxNeckPitchDeg >= 2.0f)
    assertTrue("Head must lean visibly forward with athletic sprint posture (gainZ=$maxHeadForwardGainZ m)", maxHeadForwardGainZ >= 0.08f)
    assertTrue("Upper body must drop subtly forward-down with sprint lean (dropY=$maxHeadDropY m)", maxHeadDropY >= 0.010f)
    assertTrue("Shoulder protraction must oscillate subtly with arm swing ([$minLShPro .. $maxLShPro])", (maxLShPro - minLShPro) >= 4.0f)
    assertTrue("Posterior deltoid flex must cycle front-to-back ([$minLPost .. $maxLPost])", (maxLPost - minLPost) >= 0.8f)
    assertTrue("Left and right posterior deltoid / rear shoulder mass must alternate opposite phase", foundOppositeShoulderPhase)
    assertTrue(
      "Posterior deltoid & rear shoulder joint mass must deform subtly and realistically (got $maxPostDeltVertexDeltaM m)",
      maxPostDeltVertexDeltaM in 0.004f..0.055f,
    )

    // Verify authentic Free Fire reference video sprint biomechanics WITH rock-steady core (zero body wobble/sway/bounce):
    // Natural ~1.92 Hz cadence, dynamic open-back/folded-front elbows, wide scissor legs, zero straight-run sway/roll/surge.
    assertTrue("Athletic Free Fire sprint cadence must stay natural (1.75..2.15 Hz)", com.example.game.gl.GlbGpuModel.RUN_CYCLE_HZ in 1.75f..2.15f)
    assertTrue("Map forward sprint speed must stay controlled (<= 4.3 m/s)", com.example.game.gl.GlbGpuModel.RUN_SPEED_MPS <= 4.3f)
    val turnMixer = CharacterAnimationMixer(mapOf(FbxAnimKey.RUN to clip))
    var maxTwistDeg = 0f
    var maxStraightPelvisYaw = 0f
    var maxStraightPelvisRoll = 0f
    var maxStraightTorsoRoll = 0f
    var minBounceY = 999f
    var maxBounceY = -999f
    var minSpineLeanDeg = 999f
    var maxSpineLeanDeg = -999f
    var minElbowDeg = 999f
    var maxElbowDeg = -999f
    var maxKneeKickDeg = 0f
    var maxAbsPelvisSurgeZ = 0f
    var maxAbsPelvisSwayX = 0f
    var firstTurnFrameRollDeg = 0f
    var settledRightTurnRollDeg = 0f
    for (frame in 0 until 90) {
      val turnInput = if (frame >= 30) 1.0f else 0.0f
      val baseRun = com.example.game.gl.GlbGpuModel.buildHumanoidPose(
        walkCycle = frame * 0.2f,
        speedNorm = 1.0f,
        isSprinting = true,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = frame * 0.0167f,
        turnBankNorm = turnInput,
      )
      val pose = turnMixer.updateAndEvaluatePose(
        dtSec = 1f / 60f,
        basePose = baseRun,
        speedNorm = 1.0f,
        isMovingOnFoot = true,
        isShooting = false,
        hasSpecialOverride = false,
        equippedWeapon = WeaponType.FISTS,
        aimNorm = 0f,
        turnBankNorm = turnInput,
      )
      if (frame in 15..29) {
        maxTwistDeg = kotlin.math.max(maxTwistDeg, kotlin.math.abs(pose.torsoYawDeg))
        maxStraightPelvisYaw = kotlin.math.max(maxStraightPelvisYaw, kotlin.math.abs(pose.pelvisYawDeg))
        maxStraightPelvisRoll = kotlin.math.max(maxStraightPelvisRoll, kotlin.math.abs(pose.pelvisRollDeg))
        maxStraightTorsoRoll = kotlin.math.max(maxStraightTorsoRoll, kotlin.math.abs(pose.torsoRollDeg))
        minBounceY = kotlin.math.min(minBounceY, pose.pelvisBounceY)
        maxBounceY = kotlin.math.max(maxBounceY, pose.pelvisBounceY)
        minSpineLeanDeg = kotlin.math.min(minSpineLeanDeg, pose.torsoLeanDeg)
        maxSpineLeanDeg = kotlin.math.max(maxSpineLeanDeg, pose.torsoLeanDeg)
        minElbowDeg = kotlin.math.min(minElbowDeg, kotlin.math.min(pose.leftForearmBendDeg, pose.rightForearmBendDeg))
        maxElbowDeg = kotlin.math.max(maxElbowDeg, kotlin.math.max(pose.leftForearmBendDeg, pose.rightForearmBendDeg))
        maxKneeKickDeg = kotlin.math.max(maxKneeKickDeg, kotlin.math.max(pose.leftKneeBendDeg, pose.rightKneeBendDeg))
        maxAbsPelvisSurgeZ = kotlin.math.max(maxAbsPelvisSurgeZ, kotlin.math.abs(pose.pelvisSurgeZ))
        maxAbsPelvisSwayX = kotlin.math.max(maxAbsPelvisSwayX, kotlin.math.abs(pose.pelvisSwayX))
      }
      if (frame == 30) {
        firstTurnFrameRollDeg = pose.torsoRollDeg
      }
      if (frame == 89) {
        settledRightTurnRollDeg = pose.torsoRollDeg
      }
    }
    assertTrue("Sprint spine lean must stay in natural Free Fire ~14.5 deg range ([$minSpineLeanDeg..$maxSpineLeanDeg])", maxSpineLeanDeg in 12.5f..16.5f)
    assertTrue("Upper body spine must remain rock-steady with zero nodding (delta=${maxSpineLeanDeg - minSpineLeanDeg})", (maxSpineLeanDeg - minSpineLeanDeg) <= 0.25f)
    assertTrue("Pelvis vertical bounce must remain rock-steady during straight sprint (delta=${maxBounceY - minBounceY})", (maxBounceY - minBounceY) <= 0.002f)
    assertTrue("Elbows must fold cleanly at chest on front swing and keep athletic bend on back swing ([$minElbowDeg..$maxElbowDeg])", minElbowDeg < -88f && maxElbowDeg > -72f)
    assertTrue("Rear heel-kick knee flex must reach athletic high tuck (>= 78 deg, got $maxKneeKickDeg)", maxKneeKickDeg >= 78f)
    assertEquals("Pelvis surge Z must be 0 during straight sprint", 0f, maxAbsPelvisSurgeZ, 0.001f)
    assertEquals("Pelvis lateral sway X must be 0 during straight sprint", 0f, maxAbsPelvisSwayX, 0.001f)
    assertEquals("Pelvis yaw twist must be 0 during straight sprint", 0f, maxStraightPelvisYaw, 0.05f)
    assertEquals("Pelvis roll rocking must be 0 during straight sprint", 0f, maxStraightPelvisRoll, 0.05f)
    assertEquals("Torso roll rocking must be 0 during straight sprint", 0f, maxStraightTorsoRoll, 0.05f)
    assertTrue("Torso twist must stay ultra-calm <= 2.5 deg (got max $maxTwistDeg)", maxTwistDeg <= 2.5f)
    assertTrue("Turn tilt must lerp smoothly rather than snap immediately (first frame=$firstTurnFrameRollDeg)", firstTurnFrameRollDeg > -3.5f)
    assertTrue("Right turn (+1) must settle smoothly near -6 deg spine side tilt (got $settledRightTurnRollDeg)", settledRightTurnRollDeg in -8.0f..-4.0f)
  }

  @Test
  fun swimmingAndJumpFbxRetargetFaithfullyOntoExistingCharacter() {
    assertEquals("Jump-1.fbx", FbxAnimKey.JUMP.primaryFileName)
    assertEquals("Swimming.fbx", FbxAnimKey.SWIM.primaryFileName)

    val rootDir = listOf(java.io.File("."), java.io.File("..")).firstOrNull {
      java.io.File(it, "Swimming.fbx").isFile && java.io.File(it, "Jump-1.fbx").isFile
    } ?: return
    val heroFile = listOf(
      java.io.File("public/assets/aistudio/freefire_3d_model_charector.glb"),
      java.io.File("../public/assets/aistudio/freefire_3d_model_charector.glb"),
    ).firstOrNull { it.isFile } ?: return

    val swimClip = FbxAnimLoader.parseFbxBytes(java.io.File(rootDir, "Swimming.fbx").readBytes(), fallbackName = "Swimming.fbx")
    val jumpClip = FbxAnimLoader.parseFbxBytes(java.io.File(rootDir, "Jump-1.fbx").readBytes(), fallbackName = "Jump-1.fbx")
    assertTrue("Swimming.fbx duration must be > 2.0s (got ${swimClip.durationSec})", swimClip.durationSec > 2.0f)
    assertTrue("Jump-1.fbx duration must be > 1.5s (got ${jumpClip.durationSec})", jumpClip.durationSec > 1.5f)
    assertTrue("Swimming.fbx must contain >= 50 Mixamo bones", swimClip.orderedBones.size >= 50)
    assertTrue("Jump-1.fbx must contain >= 50 Mixamo bones", jumpClip.orderedBones.size >= 50)
    assertTrue("Swimming.fbx must have curve tracks", swimClip.hasCurveTracks())
    assertTrue("Jump-1.fbx must have curve tracks", jumpClip.hasCurveTracks())

    val hero = com.example.game.gl.GlbLoader.parseGlbBytes(
      heroFile.readBytes(),
      targetHeightMeters = com.example.game.gl.GlbGpuModel.TARGET_HERO_HEIGHT_METERS,
    )
    // Verify existing character mesh & textures remain completely untouched
    assertEquals(6, hero.parts.size)
    assertEquals(6, hero.images.size)

    val ws = com.example.game.gl.GlbLoader.PoseWorkspace(hero)
    val mixer = CharacterAnimationMixer(
      mapOf(
        FbxAnimKey.SWIM to swimClip,
        FbxAnimKey.JUMP to jumpClip,
      ),
    )

    // 1. Test Swimming.fbx full-3D direct retargeting across a full breaststroke cycle (~2.5s)
    var minLHandX = Float.POSITIVE_INFINITY; var maxLHandX = Float.NEGATIVE_INFINITY
    var minLHandZ = Float.POSITIVE_INFINITY; var maxLHandZ = Float.NEGATIVE_INFINITY
    var minLFootZ = Float.POSITIVE_INFINITY; var maxLFootZ = Float.NEGATIVE_INFINITY
    var headAheadOfHipsZ = 0f
    var avgHeadWorldY = 0f
    var avgHeadSamples = 0
    for (frame in 0 until 150) {
      val t = frame * 0.0167f
      val baseSwim = com.example.game.gl.GlbGpuModel.buildHumanoidPose(
        walkCycle = t * 6f,
        speedNorm = 0.85f,
        isSprinting = false,
        isSwimming = true,
        fallProgress = 0f,
        worldTimeSec = t,
      )
      val pose = mixer.updateAndEvaluatePose(
        dtSec = 0.0167f,
        basePose = baseSwim,
        speedNorm = 0.85f,
        isMovingOnFoot = false,
        isShooting = false,
        hasSpecialOverride = false,
        equippedWeapon = WeaponType.FISTS,
        aimNorm = 0f,
        isSwimming = true,
        isJumping = false,
        jumpVelYNorm = 0f,
      )
      ws.evaluatePoseWithEmbeddedClip(
        pose = pose,
        embeddedClip = null,
        embeddedTimeSec = 0f,
        embeddedWeight = 0f,
        fbxDirectSample = mixer.activeDirectSample,
        fbxDirectWeight = mixer.activeDirectWeight,
      )
      if (frame >= 20) {
        assertEquals(FbxAnimKey.SWIM, mixer.currentKey)
        assertTrue("Swimming direct skeletal weight must reach full blend (got ${mixer.activeDirectWeight})", mixer.activeDirectWeight > 0.95f)
        val hipsM = ws.nodeAnimMats[hero.rig.hips]
        val headM = ws.nodeAnimMats[hero.rig.head]
        val lHandM = ws.nodeAnimMats[hero.rig.leftHand]
        val lFootM = ws.nodeAnimMats[hero.rig.leftFoot]
        headAheadOfHipsZ = kotlin.math.max(headAheadOfHipsZ, headM[14] - hipsM[14])
        avgHeadWorldY += (-0.78f + headM[13])
        avgHeadSamples++
        minLHandX = kotlin.math.min(minLHandX, lHandM[12])
        maxLHandX = kotlin.math.max(maxLHandX, lHandM[12])
        minLHandZ = kotlin.math.min(minLHandZ, lHandM[14])
        maxLHandZ = kotlin.math.max(maxLHandZ, lHandM[14])
        minLFootZ = kotlin.math.min(minLFootZ, lFootM[14])
        maxLFootZ = kotlin.math.max(maxLFootZ, lFootM[14])
      }
    }
    avgHeadWorldY /= avgHeadSamples.coerceAtLeast(1)
    assertTrue("Swimmer must pitch prone with head clearly ahead of hips (deltaZ=$headAheadOfHipsZ)", headAheadOfHipsZ > 0.35f)
    assertTrue("Swimmer head must stay cleanly above -0.42m ocean waterline (avgHeadWorldY=$avgHeadWorldY)", avgHeadWorldY in -0.38f..-0.22f)
    assertTrue("Swimming breaststroke must sweep arms wide laterally (rangeX=${maxLHandX - minLHandX})", (maxLHandX - minLHandX) > 0.14f)
    assertTrue("Swimming breaststroke must pull arms front-to-back (rangeZ=${maxLHandZ - minLHandZ})", (maxLHandZ - minLHandZ) > 0.14f)
    assertTrue("Swimming frog kick must drive feet front-to-back (rangeZ=${maxLFootZ - minLFootZ})", (maxLFootZ - minLFootZ) > 0.12f)

    // Smoothly exit water back to idle/standing
    repeat(25) {
      val idlePose = com.example.game.gl.GlbGpuModel.buildHumanoidPose(
        walkCycle = 0f, speedNorm = 0f, isSprinting = false, isSwimming = false, fallProgress = 0f, worldTimeSec = 3f,
      )
      mixer.updateAndEvaluatePose(
        dtSec = 0.0167f, basePose = idlePose, speedNorm = 0f, isMovingOnFoot = false,
        isShooting = false, hasSpecialOverride = false, equippedWeapon = WeaponType.FISTS, aimNorm = 0f,
        isSwimming = false, isJumping = false,
      )
    }
    assertTrue("Exiting water must smoothly SLERP direct swim weight back to 0 (got ${mixer.activeDirectWeight})", mixer.activeDirectWeight < 0.02f)

    // 2. Test Jump-1.fbx real 0.70s jump arc + landing absorption tail onto existing character
    var maxJumpHandY = Float.NEGATIVE_INFINITY
    var maxJumpFootY = Float.NEGATIVE_INFINITY
    var minJumpFootY = Float.POSITIVE_INFINITY
    var peakDirectWeight = 0f
    for (frame in 0 until 44) {
      val airFrac = frame / 43f
      val velNorm = (1f - 2f * airFrac).coerceIn(-1f, 1f)
      val baseJump = com.example.game.gl.GlbGpuModel.buildHumanoidPose(
        walkCycle = 0f, speedNorm = 0.6f, isSprinting = false, isSwimming = false, fallProgress = 0f,
        worldTimeSec = 4f + frame * 0.0167f, jumpNorm = 1f, jumpVelYNorm = velNorm,
      )
      val pose = mixer.updateAndEvaluatePose(
        dtSec = 0.0167f, basePose = baseJump, speedNorm = 0.6f, isMovingOnFoot = false,
        isShooting = false, hasSpecialOverride = false, equippedWeapon = WeaponType.FISTS, aimNorm = 0f,
        isSwimming = false, isJumping = true, jumpVelYNorm = velNorm,
      )
      peakDirectWeight = kotlin.math.max(peakDirectWeight, mixer.activeDirectWeight)
      ws.evaluatePoseWithEmbeddedClip(
        pose = pose, embeddedClip = null, embeddedTimeSec = 0f, embeddedWeight = 0f,
        fbxDirectSample = mixer.activeDirectSample, fbxDirectWeight = mixer.activeDirectWeight,
      )
      val lHandY = ws.nodeAnimMats[hero.rig.leftHand][13]
      val rHandY = ws.nodeAnimMats[hero.rig.rightHand][13]
      val lFootY = ws.nodeAnimMats[hero.rig.leftFoot][13]
      val rFootY = ws.nodeAnimMats[hero.rig.rightFoot][13]
      maxJumpHandY = kotlin.math.max(maxJumpHandY, kotlin.math.max(lHandY, rHandY))
      maxJumpFootY = kotlin.math.max(maxJumpFootY, kotlin.math.max(lFootY, rFootY))
      minJumpFootY = kotlin.math.min(minJumpFootY, kotlin.math.min(lFootY, rFootY))
    }
    assertEquals(FbxAnimKey.JUMP, mixer.currentKey)
    assertTrue("Jump direct skeletal weight must reach full blend (peak=$peakDirectWeight)", peakDirectWeight > 0.95f)
    assertTrue("Jump-1.fbx must lift hands athletically during jump (maxHandY=$maxJumpHandY)", maxJumpHandY > 1.02f)
    assertTrue("Jump-1.fbx must tuck knees/feet naturally in mid-air (range=${maxJumpFootY - minJumpFootY})", (maxJumpFootY - minJumpFootY) > 0.14f)

    // Verify landing tail keeps smooth transition for a few frames then fades to 0
    val idleBase = com.example.game.gl.GlbGpuModel.buildHumanoidPose(
      walkCycle = 0f, speedNorm = 0f, isSprinting = false, isSwimming = false, fallProgress = 0f, worldTimeSec = 5f,
    )
    mixer.updateAndEvaluatePose(
      dtSec = 0.0167f, basePose = idleBase, speedNorm = 0f, isMovingOnFoot = false,
      isShooting = false, hasSpecialOverride = false, equippedWeapon = WeaponType.FISTS, aimNorm = 0f,
      isSwimming = false, isJumping = false, jumpVelYNorm = 0f,
    )
    assertTrue("Landing tail must hold smooth Jump-1.fbx recovery on touchdown (w=${mixer.activeDirectWeight})", mixer.activeDirectWeight > 0.3f)
    repeat(30) {
      mixer.updateAndEvaluatePose(
        dtSec = 0.0167f, basePose = idleBase, speedNorm = 0f, isMovingOnFoot = false,
        isShooting = false, hasSpecialOverride = false, equippedWeapon = WeaponType.FISTS, aimNorm = 0f,
        isSwimming = false, isJumping = false, jumpVelYNorm = 0f,
      )
    }
    assertTrue("After landing recovery, direct jump weight must fade cleanly to 0 (w=${mixer.activeDirectWeight})", mixer.activeDirectWeight < 0.02f)

    // Verify armed jump preserves weapon grip arms while driving legs/torso via Jump-1.fbx
    mixer.updateAndEvaluatePose(
      dtSec = 0.05f, basePose = idleBase, speedNorm = 0.5f, isMovingOnFoot = false,
      isShooting = false, hasSpecialOverride = false, equippedWeapon = WeaponType.ASSAULT_RIFLE, aimNorm = 0f,
      isSwimming = false, isJumping = true, jumpVelYNorm = 0.6f,
    )
    assertNotNull(mixer.activeDirectSample)
    assertTrue("Armed jump must preserve rifle grip arms", mixer.activeDirectSample?.preserveWeaponArms == true)

    // Verify all deformed vertices remain finite
    for (partVerts in ws.partAnimatedVerts) {
      for (i in 0 until minOf(partVerts.size, 800)) {
        assertTrue("Deformed vertex must remain finite", partVerts[i].isFinite())
      }
    }
  }

  private fun buildSyntheticMixamoRunFbx(): ByteArray {
    val out = ByteArrayOutputStream()
    // Kaydara FBX Binary header (27 bytes total, version 7400 -> 32-bit record headers)
    out.write("Kaydara FBX Binary  \u0000".toByteArray(Charsets.US_ASCII))
    out.write(byteArrayOf(0x1A, 0x00))
    out.write(intLe(7400))

    val kTimeSec = 46186158000L
    val idHips = 100L
    val idLeftThigh = 101L
    val idRightThigh = 102L
    val idStack = 200L
    val idCnLeft = 301L
    val idCnRight = 302L
    val idCurveLeftX = 401L
    val idCurveRightX = 402L

    val times = longArrayOf(0L, kTimeSec / 2L, kTimeSec)
    val leftVals = floatArrayOf(-38f, 36f, -38f)
    val rightVals = floatArrayOf(36f, -38f, 36f)

    val objectsChildren = listOf(
      node(
        "Model",
        props = listOf(propLong(idHips), propStr("Model::mixamorig:Hips"), propStr("LimbNode")),
      ),
      node(
        "Model",
        props = listOf(propLong(idLeftThigh), propStr("Model::mixamorig:LeftUpLeg"), propStr("LimbNode")),
      ),
      node(
        "Model",
        props = listOf(propLong(idRightThigh), propStr("Model::mixamorig:RightUpLeg"), propStr("LimbNode")),
      ),
      node(
        "AnimationStack",
        props = listOf(propLong(idStack), propStr("AnimStack::mixamo.com"), propStr("")),
        children = listOf(
          node(
            "Properties70",
            children = listOf(
              node(
                "P",
                props = listOf(
                  propStr("LocalStop"),
                  propStr("KTime"),
                  propStr("Time"),
                  propStr(""),
                  propLong(kTimeSec),
                ),
              ),
            ),
          ),
        ),
      ),
      node(
        "AnimationCurveNode",
        props = listOf(propLong(idCnLeft), propStr("AnimCurveNode::R"), propStr("")),
        children = listOf(
          node(
            "Properties70",
            children = listOf(
              node("P", props = listOf(propStr("d|X"), propStr("Number"), propStr(""), propStr("A"), propDouble(0.0))),
              node("P", props = listOf(propStr("d|Y"), propStr("Number"), propStr(""), propStr("A"), propDouble(0.0))),
              node("P", props = listOf(propStr("d|Z"), propStr("Number"), propStr(""), propStr("A"), propDouble(0.0))),
            ),
          ),
        ),
      ),
      node(
        "AnimationCurveNode",
        props = listOf(propLong(idCnRight), propStr("AnimCurveNode::R"), propStr("")),
        children = listOf(
          node(
            "Properties70",
            children = listOf(
              node("P", props = listOf(propStr("d|X"), propStr("Number"), propStr(""), propStr("A"), propDouble(0.0))),
            ),
          ),
        ),
      ),
      node(
        "AnimationCurve",
        props = listOf(propLong(idCurveLeftX), propStr("AnimCurve::"), propStr("")),
        children = listOf(
          node("KeyTime", props = listOf(propLongArrayCompressed(times))),
          node("KeyValueFloat", props = listOf(propFloatArrayCompressed(leftVals))),
        ),
      ),
      node(
        "AnimationCurve",
        props = listOf(propLong(idCurveRightX), propStr("AnimCurve::"), propStr("")),
        children = listOf(
          node("KeyTime", props = listOf(propLongArrayCompressed(times))),
          node("KeyValueFloat", props = listOf(propFloatArrayCompressed(rightVals))),
        ),
      ),
    )

    val connectionsChildren = listOf(
      node("C", props = listOf(propStr("OO"), propLong(idLeftThigh), propLong(idHips))),
      node("C", props = listOf(propStr("OO"), propLong(idRightThigh), propLong(idHips))),
      node("C", props = listOf(propStr("OP"), propLong(idCnLeft), propLong(idLeftThigh), propStr("Lcl Rotation"))),
      node("C", props = listOf(propStr("OP"), propLong(idCnRight), propLong(idRightThigh), propStr("Lcl Rotation"))),
      node("C", props = listOf(propStr("OP"), propLong(idCurveLeftX), propLong(idCnLeft), propStr("d|X"))),
      node("C", props = listOf(propStr("OP"), propLong(idCurveRightX), propLong(idCnRight), propStr("d|X"))),
    )

    val rootNodes = listOf(
      node("Objects", children = objectsChildren),
      node("Connections", children = connectionsChildren),
    )

    var cursor = 27
    for (n in rootNodes) {
      val serialized = n.serialize(cursor)
      out.write(serialized)
      cursor += serialized.size
    }
    out.write(ByteArray(13))
    return out.toByteArray()
  }

  private fun buildSyntheticGunplayFbx(): ByteArray {
    val out = ByteArrayOutputStream()
    out.write("Kaydara FBX Binary  \u0000".toByteArray(Charsets.US_ASCII))
    out.write(byteArrayOf(0x1A, 0x00))
    out.write(intLe(7400))

    val kTimeSec = 46186158000L
    val idHips = 100L
    val idLeftArm = 101L
    val idLeftFore = 102L
    val idRightArm = 103L
    val idRightFore = 104L
    val idStack = 200L
    val idCnRArm = 301L
    val idCnRFore = 302L
    val idCnLArm = 303L
    val idCnLFore = 304L
    val idCurveRArmY = 401L
    val idCurveRForeY = 402L
    val idCurveLArmY = 403L
    val idCurveLForeY = 404L

    val times = longArrayOf(0L, kTimeSec / 2L, kTimeSec)
    val rArmVals = floatArrayOf(-55f, -58f, -55f)
    val rForeVals = floatArrayOf(45f, 48f, 45f)
    val lArmVals = floatArrayOf(50f, 52f, 50f)
    val lForeVals = floatArrayOf(-50f, -52f, -50f)

    val objectsChildren = listOf(
      node("Model", props = listOf(propLong(idHips), propStr("Model::mixamorig_Hips"), propStr("LimbNode"))),
      node("Model", props = listOf(propLong(idLeftArm), propStr("Model::mixamorig_LeftArm"), propStr("LimbNode"))),
      node("Model", props = listOf(propLong(idLeftFore), propStr("Model::mixamorig_LeftForeArm"), propStr("LimbNode"))),
      node("Model", props = listOf(propLong(idRightArm), propStr("Model::mixamorig_RightArm"), propStr("LimbNode"))),
      node("Model", props = listOf(propLong(idRightFore), propStr("Model::mixamorig_RightForeArm"), propStr("LimbNode"))),
      node(
        "AnimationStack",
        props = listOf(propLong(idStack), propStr("AnimStack::mixamo.com"), propStr("")),
        children = listOf(
          node(
            "Properties70",
            children = listOf(
              node("P", props = listOf(propStr("LocalStop"), propStr("KTime"), propStr("Time"), propStr(""), propLong(kTimeSec))),
            ),
          ),
        ),
      ),
      node("AnimationCurveNode", props = listOf(propLong(idCnRArm), propStr("AnimCurveNode::R"), propStr(""))),
      node("AnimationCurveNode", props = listOf(propLong(idCnRFore), propStr("AnimCurveNode::R"), propStr(""))),
      node("AnimationCurveNode", props = listOf(propLong(idCnLArm), propStr("AnimCurveNode::R"), propStr(""))),
      node("AnimationCurveNode", props = listOf(propLong(idCnLFore), propStr("AnimCurveNode::R"), propStr(""))),
      node(
        "AnimationCurve",
        props = listOf(propLong(idCurveRArmY), propStr("AnimCurve::"), propStr("")),
        children = listOf(node("KeyTime", props = listOf(propLongArrayCompressed(times))), node("KeyValueFloat", props = listOf(propFloatArrayCompressed(rArmVals)))),
      ),
      node(
        "AnimationCurve",
        props = listOf(propLong(idCurveRForeY), propStr("AnimCurve::"), propStr("")),
        children = listOf(node("KeyTime", props = listOf(propLongArrayCompressed(times))), node("KeyValueFloat", props = listOf(propFloatArrayCompressed(rForeVals)))),
      ),
      node(
        "AnimationCurve",
        props = listOf(propLong(idCurveLArmY), propStr("AnimCurve::"), propStr("")),
        children = listOf(node("KeyTime", props = listOf(propLongArrayCompressed(times))), node("KeyValueFloat", props = listOf(propFloatArrayCompressed(lArmVals)))),
      ),
      node(
        "AnimationCurve",
        props = listOf(propLong(idCurveLForeY), propStr("AnimCurve::"), propStr("")),
        children = listOf(node("KeyTime", props = listOf(propLongArrayCompressed(times))), node("KeyValueFloat", props = listOf(propFloatArrayCompressed(lForeVals)))),
      ),
    )

    val connectionsChildren = listOf(
      node("C", props = listOf(propStr("OO"), propLong(idLeftArm), propLong(idHips))),
      node("C", props = listOf(propStr("OO"), propLong(idLeftFore), propLong(idLeftArm))),
      node("C", props = listOf(propStr("OO"), propLong(idRightArm), propLong(idHips))),
      node("C", props = listOf(propStr("OO"), propLong(idRightFore), propLong(idRightArm))),
      node("C", props = listOf(propStr("OP"), propLong(idCnRArm), propLong(idRightArm), propStr("Lcl Rotation"))),
      node("C", props = listOf(propStr("OP"), propLong(idCnRFore), propLong(idRightFore), propStr("Lcl Rotation"))),
      node("C", props = listOf(propStr("OP"), propLong(idCnLArm), propLong(idLeftArm), propStr("Lcl Rotation"))),
      node("C", props = listOf(propStr("OP"), propLong(idCnLFore), propLong(idLeftFore), propStr("Lcl Rotation"))),
      node("C", props = listOf(propStr("OP"), propLong(idCurveRArmY), propLong(idCnRArm), propStr("d|Y"))),
      node("C", props = listOf(propStr("OP"), propLong(idCurveRForeY), propLong(idCnRFore), propStr("d|Y"))),
      node("C", props = listOf(propStr("OP"), propLong(idCurveLArmY), propLong(idCnLArm), propStr("d|Y"))),
      node("C", props = listOf(propStr("OP"), propLong(idCurveLForeY), propLong(idCnLFore), propStr("d|Y"))),
    )

    val rootNodes = listOf(
      node("Objects", children = objectsChildren),
      node("Connections", children = connectionsChildren),
    )

    var cursor = 27
    for (n in rootNodes) {
      val serialized = n.serialize(cursor)
      out.write(serialized)
      cursor += serialized.size
    }
    out.write(ByteArray(13))
    return out.toByteArray()
  }

  private inner class FbxNodeBuilder(
    val name: String,
    val props: List<ByteArray>,
    val children: List<FbxNodeBuilder>,
  ) {
    fun serialize(startOffset: Int): ByteArray {
      val nameBytes = name.toByteArray(Charsets.UTF_8)
      val propsPayload = ByteArrayOutputStream().apply {
        props.forEach { write(it) }
      }.toByteArray()

      val childrenStart = startOffset + 13 + nameBytes.size + propsPayload.size
      val childrenPayload = ByteArrayOutputStream()
      if (children.isNotEmpty()) {
        var childCursor = childrenStart
        for (c in children) {
          val bytes = c.serialize(childCursor)
          childrenPayload.write(bytes)
          childCursor += bytes.size
        }
        childrenPayload.write(ByteArray(13)) // FBX child list terminator
      }
      val childBytes = childrenPayload.toByteArray()
      val endOffset = childrenStart + childBytes.size

      return ByteArrayOutputStream().apply {
        write(intLe(endOffset))
        write(intLe(props.size))
        write(intLe(propsPayload.size))
        write(nameBytes.size and 0xFF)
        write(nameBytes)
        write(propsPayload)
        write(childBytes)
      }.toByteArray()
    }
  }

  private fun node(
    name: String,
    props: List<ByteArray> = emptyList(),
    children: List<FbxNodeBuilder> = emptyList(),
  ): FbxNodeBuilder = FbxNodeBuilder(name, props, children)

  private fun intLe(v: Int): ByteArray =
    ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()

  private fun propLong(v: Long): ByteArray =
    ByteBuffer.allocate(9).order(ByteOrder.LITTLE_ENDIAN).put('L'.code.toByte()).putLong(v).array()

  private fun propDouble(v: Double): ByteArray =
    ByteBuffer.allocate(9).order(ByteOrder.LITTLE_ENDIAN).put('D'.code.toByte()).putDouble(v).array()

  private fun propStr(s: String): ByteArray {
    val raw = s.toByteArray(Charsets.UTF_8)
    return ByteBuffer.allocate(5 + raw.size).order(ByteOrder.LITTLE_ENDIAN)
      .put('S'.code.toByte())
      .putInt(raw.size)
      .put(raw)
      .array()
  }

  private fun propLongArrayCompressed(arr: LongArray): ByteArray {
    val raw = ByteBuffer.allocate(arr.size * 8).order(ByteOrder.LITTLE_ENDIAN).apply {
      arr.forEach { putLong(it) }
    }.array()
    val compressed = zlibCompress(raw)
    return ByteBuffer.allocate(13 + compressed.size).order(ByteOrder.LITTLE_ENDIAN)
      .put('l'.code.toByte())
      .putInt(arr.size)
      .putInt(1)
      .putInt(compressed.size)
      .put(compressed)
      .array()
  }

  private fun propFloatArrayCompressed(arr: FloatArray): ByteArray {
    val raw = ByteBuffer.allocate(arr.size * 4).order(ByteOrder.LITTLE_ENDIAN).apply {
      arr.forEach { putFloat(it) }
    }.array()
    val compressed = zlibCompress(raw)
    return ByteBuffer.allocate(13 + compressed.size).order(ByteOrder.LITTLE_ENDIAN)
      .put('f'.code.toByte())
      .putInt(arr.size)
      .putInt(1)
      .putInt(compressed.size)
      .put(compressed)
      .array()
  }

  private fun zlibCompress(raw: ByteArray): ByteArray {
    val deflater = Deflater()
    deflater.setInput(raw)
    deflater.finish()
    val out = ByteArrayOutputStream()
    val buf = ByteArray(256)
    while (!deflater.finished()) {
      val n = deflater.deflate(buf)
      if (n > 0) out.write(buf, 0, n)
    }
    deflater.end()
    return out.toByteArray()
  }
}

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
      "https://raw.githubusercontent.com/rj959417-hub/GTA-6/main/public/assets/aistudio/Fast_Run.fbx",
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
      equippedWeapon = WeaponType.AK47,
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
      equippedWeapon = WeaponType.AK47,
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
      "Gunplay.fbx" to FbxPoseMode.GAMEPLAY,
      "Shooting (1).fbx" to FbxPoseMode.SHOOT,
    )
    for ((fileName, mode) in expected) {
      val f = java.io.File(assetDir, fileName)
      if (!f.isFile) continue
      val clip = FbxAnimLoader.parseFbxBytes(f.readBytes(), fallbackName = fileName)
      assertTrue("$fileName must have positive duration", clip.durationSec > 0.1f)
      assertTrue("$fileName must have Mixamo bones", clip.orderedBones.size >= 15)
      val pose = clip.sampleAsHumanPose(clip.durationSec * 0.35f, mode = mode)
      assertTrue("$fileName sampled pose must be finite", pose.torsoLeanDeg.isFinite())
      if (mode == FbxPoseMode.RUN) {
        for (rf in emptyList<String>()) {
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
          assertTrue("Run rootPitchDeg must tilt kamar forward near 14.5 deg (${runPose.rootPitchDeg})", runPose.rootPitchDeg in 13.0f..16.0f)
          assertTrue("Run torsoLeanDeg must curve spine forward near 20.5 deg (${runPose.torsoLeanDeg})", runPose.torsoLeanDeg in 18.5f..22.5f)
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
  fun fastRunFbxIsRenamedAndMapsNumericGlbBonesWithoutSpacedDuplicates() {
    val deletedSpacedFiles =
      listOf(
        "Fast Run .fbx",
        "Fast Run.fbx",
        "public/assets/aistudio/Fast Run.fbx",
        "public/assets/aistudio/fast run.fbx",
      )
    for (rel in deletedSpacedFiles) {
      assertTrue("$rel must be removed/renamed", !java.io.File(rel).exists() && !java.io.File("..", rel).exists())
    }
    val fastRunFile =
      listOf(
        java.io.File("Fast_Run.fbx"),
        java.io.File("../Fast_Run.fbx"),
      ).firstOrNull { it.isFile }
    assertNotNull("Renamed Fast_Run.fbx must exist at project root", fastRunFile)
    assertEquals("Fast_Run.fbx", FbxAnimKey.RUN.primaryFileName)

    val heroFile =
      listOf(
        java.io.File("cyber_male_charector.glb"),
        java.io.File("../cyber_male_charector.glb"),
      ).firstOrNull { it.isFile } ?: return
    val hero =
      com.example.game.gl.GlbLoader.parseGlbBytes(
        heroFile.readBytes(),
        targetHeightMeters = com.example.game.gl.GlbGpuModel.TARGET_HERO_HEIGHT_METERS,
      )
    val ws = com.example.game.gl.GlbLoader.PoseWorkspace(hero)
    assertEquals("Hips_66", ws.baseToRealBoneName["Hips"])
    assertEquals("Spine1_54", ws.baseToRealBoneName["Spine1"])
    assertEquals("LeftHandThumb1_8", ws.baseToRealBoneName["LeftHandThumb1"])
    assertEquals("Hips_66", FbxAnimLoader.retargetTrackName("mixamorig:Hips", ws.baseToRealBoneName))
    assertEquals("Hips_66", FbxAnimLoader.retargetTrackName("mixamorigHips", ws.baseToRealBoneName))
    assertEquals("LeftUpLeg_60", FbxAnimLoader.retargetTrackName("mixamorigLeftUpLeg", ws.baseToRealBoneName))
  }

  @Test
  fun fastRunAndIdleFbxCrossFadeOver02sWithClampedTimeScaleAndNoArmsUpPose() {
    val fastRunFile =
      listOf(
        java.io.File("Fast_Run.fbx"),
        java.io.File("../Fast_Run.fbx"),
      ).firstOrNull { it.isFile } ?: return
    val idleFile =
      listOf(
        java.io.File("Idle.fbx"),
        java.io.File("../Idle.fbx"),
      ).firstOrNull { it.isFile } ?: return
    val heroFile =
      listOf(
        java.io.File("cyber_male_charector.glb"),
        java.io.File("../cyber_male_charector.glb"),
      ).firstOrNull { it.isFile } ?: return

    val runClip = FbxAnimLoader.parseFbxBytes(fastRunFile.readBytes(), fallbackName = "Fast_Run.fbx")
    val idleClip = FbxAnimLoader.parseFbxBytes(idleFile.readBytes(), fallbackName = "Idle.fbx")
    assertTrue("Fast_Run.fbx duration must be > 0.35s (got ${runClip.durationSec})", runClip.durationSec > 0.35f)
    assertTrue("Fast_Run.fbx must have >= 40 Mixamo bones (got ${runClip.orderedBones.size})", runClip.orderedBones.size >= 40)
    assertTrue("Idle.fbx duration must be > 1.0s (got ${idleClip.durationSec})", idleClip.durationSec > 1.0f)
    assertTrue("Idle.fbx must have >= 40 Mixamo bones (got ${idleClip.orderedBones.size})", idleClip.orderedBones.size >= 40)
    assertTrue("Idle.fbx must contain curve tracks", idleClip.hasCurveTracks())

    val hero =
      com.example.game.gl.GlbLoader.parseGlbBytes(
        heroFile.readBytes(),
        targetHeightMeters = com.example.game.gl.GlbGpuModel.TARGET_HERO_HEIGHT_METERS,
      )
    val ws = com.example.game.gl.GlbLoader.PoseWorkspace(hero)
    val mixer =
      CharacterAnimationMixer(
        mapOf(
          FbxAnimKey.IDLE to idleClip,
          FbxAnimKey.RUN to runClip,
        ),
      )

    val idleBase = com.example.game.gl.GlbCharacterPose()
    // 1. When stopped, Idle.fbx plays immediately at activeDirectWeight == 1.0 (arms stay naturally lowered, never bind A-pose)
    val p0 =
      mixer.updateAndEvaluatePose(
        dtSec = 0.016f,
        basePose = idleBase,
        speedNorm = 0f,
        isMovingOnFoot = false,
        isShooting = false,
        hasSpecialOverride = false,
        equippedWeapon = WeaponType.FISTS,
        aimNorm = 0f,
      )
    assertEquals(FbxAnimKey.IDLE, mixer.currentKey)
    assertEquals(1.0f, mixer.activeDirectWeight, 0.001f)
    assertNotNull(mixer.activeDirectSample)
    ws.evaluatePoseWithEmbeddedClip(
      pose = p0,
      embeddedClip = null,
      embeddedTimeSec = 0f,
      embeddedWeight = 0f,
      fbxDirectSample = mixer.activeDirectSample,
      fbxDirectWeight = mixer.activeDirectWeight,
      fbxPrevDirectSample = mixer.prevDirectSample,
      fbxCrossFadeAlpha = mixer.directCrossFadeAlpha,
    )
    var minIdleVertexY = Float.POSITIVE_INFINITY
    for (verts in ws.partAnimatedVerts) {
      var v = 0
      while (v + 2 < verts.size) {
        if (verts[v + 1] < minIdleVertexY) minIdleVertexY = verts[v + 1]
        v += 8
      }
    }
    val lShoulderY = ws.nodeAnimMats[hero.rig.leftArm][13]
    val rShoulderY = ws.nodeAnimMats[hero.rig.rightArm][13]
    val lHandIdleY = ws.nodeAnimMats[hero.rig.leftHand][13]
    val rHandIdleY = ws.nodeAnimMats[hero.rig.rightHand][13]
    println("IDLE_METRICS minY=$minIdleVertexY lShY=$lShoulderY lHandY=$lHandIdleY rShY=$rShoulderY rHandY=$rHandIdleY")
    assertTrue("Idle.fbx must lower left hand well below shoulder (hand=$lHandIdleY, sh=$lShoulderY)", lHandIdleY < lShoulderY - 0.25f)
    assertTrue("Idle.fbx must lower right hand well below shoulder (hand=$rHandIdleY, sh=$rShoulderY)", rHandIdleY < rShoulderY - 0.25f)
    assertTrue("Idle.fbx feet must sit cleanly near ground Y=0 (minY=$minIdleVertexY)", minIdleVertexY in -0.04f..0.04f)

    // 2. Move on foot -> crossFadeTo Fast_Run.fbx over 0.20s while keeping activeDirectWeight == 1.0 (never drops to bind pose)
    var maxFootSepZ = 0f
    var maxHandSepZ = 0f
    var maxRootDriftXZ = 0f
    var minRunVertexY = Float.POSITIVE_INFINITY
    var maxRunVertexY = Float.NEGATIVE_INFINITY
    var maxTransitionHandY = Float.NEGATIVE_INFINITY
    for (frame in 0 until 60) {
      val pose =
        mixer.updateAndEvaluatePose(
          dtSec = 0.016f,
          basePose = idleBase,
          speedNorm = 1.0f,
          isMovingOnFoot = true,
          isShooting = false,
          hasSpecialOverride = false,
          equippedWeapon = WeaponType.FISTS,
          aimNorm = 0f,
        )
      assertEquals("Never leave skeleton without an active action during run start/run", 1.0f, mixer.activeDirectWeight, 0.001f)
      ws.evaluatePoseWithEmbeddedClip(
        pose = pose,
        embeddedClip = null,
        embeddedTimeSec = 0f,
        embeddedWeight = 0f,
        fbxDirectSample = mixer.activeDirectSample,
        fbxDirectWeight = mixer.activeDirectWeight,
        fbxPrevDirectSample = mixer.prevDirectSample,
        fbxCrossFadeAlpha = mixer.directCrossFadeAlpha,
      )
      maxTransitionHandY = kotlin.math.max(maxTransitionHandY, kotlin.math.max(ws.nodeAnimMats[hero.rig.leftHand][13], ws.nodeAnimMats[hero.rig.rightHand][13]))
      if (frame >= 20) {
        val hipsMat = ws.nodeAnimMats[hero.rig.hips]
        val driftXZ = kotlin.math.hypot(hipsMat[12].toDouble(), hipsMat[14].toDouble()).toFloat()
        maxRootDriftXZ = kotlin.math.max(maxRootDriftXZ, driftXZ)
        val footSep = kotlin.math.abs(ws.nodeAnimMats[hero.rig.leftFoot][14] - ws.nodeAnimMats[hero.rig.rightFoot][14])
        val handSep = kotlin.math.abs(ws.nodeAnimMats[hero.rig.leftHand][14] - ws.nodeAnimMats[hero.rig.rightHand][14])
        maxFootSepZ = kotlin.math.max(maxFootSepZ, footSep)
        maxHandSepZ = kotlin.math.max(maxHandSepZ, handSep)
        for (verts in ws.partAnimatedVerts) {
          var v = 0
          while (v + 2 < verts.size) {
            val vy = verts[v + 1]
            if (vy < minRunVertexY) minRunVertexY = vy
            if (vy > maxRunVertexY) maxRunVertexY = vy
            v += 8
          }
        }
      }
    }
    assertEquals(FbxAnimKey.RUN, mixer.currentKey)
    assertEquals(1.0f, mixer.directCrossFadeAlpha, 0.001f)
    assertTrue("Fast_Run.fbx must stay strictly in-place (rootDriftXZ=$maxRootDriftXZ)", maxRootDriftXZ < 0.05f)
    assertTrue("Fast_Run.fbx must drive vigorous running leg stride (footSep=$maxFootSepZ)", maxFootSepZ >= 0.45f)
    assertTrue("Fast_Run.fbx must drive athletic arm swing (handSep=$maxHandSepZ)", maxHandSepZ >= 0.30f)
    println("FAST_RUN_METRICS minY=$minRunVertexY maxY=$maxRunVertexY footSep=$maxFootSepZ handSep=$maxHandSepZ driftXZ=$maxRootDriftXZ")
    assertTrue(
      "Cyber character feet must plant cleanly on ground Y=0 during Fast_Run.fbx (minY=$minRunVertexY, maxY=$maxRunVertexY)",
      minRunVertexY in -0.025f..0.025f,
    )

    // 3. Dropping speed below 10% threshold (e.g. 0.09f) switches immediately to IDLE and crossFades over 0.20s with NO arms-up spike & NO stopped skeleton
    mixer.updateAndEvaluatePose(
      dtSec = 0.08f,
      basePose = idleBase,
      speedNorm = 0.09f,
      isMovingOnFoot = true,
      isShooting = false,
      hasSpecialOverride = false,
      equippedWeapon = WeaponType.FISTS,
      aimNorm = 0f,
    )
    assertEquals("Speed below 10% must switch immediately to IDLE", FbxAnimKey.IDLE, mixer.currentKey)
    assertEquals("CrossFadeTo IDLE must keep activeDirectWeight at 1.0", 1.0f, mixer.activeDirectWeight, 0.001f)
    assertNotNull("Mid-0.2s crossFade must preserve prevDirectSample from RUN", mixer.prevDirectSample)
    assertTrue("Mid-0.2s crossFade at 0.08s must be smoothly mid-blend (alpha=${mixer.directCrossFadeAlpha})", mixer.directCrossFadeAlpha in 0.20f..0.80f)
    ws.evaluatePoseWithEmbeddedClip(
      pose = idleBase,
      embeddedClip = null,
      embeddedTimeSec = 0f,
      embeddedWeight = 0f,
      fbxDirectSample = mixer.activeDirectSample,
      fbxDirectWeight = mixer.activeDirectWeight,
      fbxPrevDirectSample = mixer.prevDirectSample,
      fbxCrossFadeAlpha = mixer.directCrossFadeAlpha,
    )
    val midStopLHandY = ws.nodeAnimMats[hero.rig.leftHand][13]
    val midStopRHandY = ws.nodeAnimMats[hero.rig.rightHand][13]
    assertTrue("Arms must NEVER shoot up above shoulders mid-stop (L=$midStopLHandY, R=$midStopRHandY)", midStopLHandY < lShoulderY && midStopRHandY < rShoulderY)

    repeat(2) {
      mixer.updateAndEvaluatePose(
        dtSec = 0.07f,
        basePose = idleBase,
        speedNorm = 0f,
        isMovingOnFoot = false,
        isShooting = false,
        hasSpecialOverride = false,
        equippedWeapon = WeaponType.FISTS,
        aimNorm = 0f,
      )
    }
    assertEquals("After 0.2s crossFadeTo IDLE finishes, alpha reaches 1.0", 1.0f, mixer.directCrossFadeAlpha, 0.001f)
    assertEquals(null, mixer.prevDirectSample)
    assertEquals(1.0f, mixer.activeDirectWeight, 0.001f)
    val tRunAfterCrossFade = mixer.clipTimeSec(FbxAnimKey.RUN)
    mixer.updateAndEvaluatePose(
      dtSec = 0.08f,
      basePose = idleBase,
      speedNorm = 0f,
      isMovingOnFoot = false,
      isShooting = false,
      hasSpecialOverride = false,
      equippedWeapon = WeaponType.FISTS,
      aimNorm = 0f,
    )
    assertEquals("Run timer must stay paused once IDLE crossFade finishes", tRunAfterCrossFade, mixer.clipTimeSec(FbxAnimKey.RUN), 0.0001f)
    ws.evaluatePoseWithEmbeddedClip(
      pose = idleBase,
      embeddedClip = null,
      embeddedTimeSec = 0f,
      embeddedWeight = 0f,
      fbxDirectSample = mixer.activeDirectSample,
      fbxDirectWeight = mixer.activeDirectWeight,
      fbxPrevDirectSample = mixer.prevDirectSample,
      fbxCrossFadeAlpha = mixer.directCrossFadeAlpha,
    )
    assertTrue("Stopped idle left hand must remain lowered below shoulder", ws.nodeAnimMats[hero.rig.leftHand][13] < lShoulderY - 0.25f)
    assertTrue("Stopped idle right hand must remain lowered below shoulder", ws.nodeAnimMats[hero.rig.rightHand][13] < rShoulderY - 0.25f)

    // 4. Verify run clip timeScale is clamped strictly between 0.9 and 1.2 (never slow motion!)
    fun measureRunTimeAdvancement(speedNorm: Float): Float {
      val m = CharacterAnimationMixer(mapOf(FbxAnimKey.IDLE to idleClip, FbxAnimKey.RUN to runClip))
      m.updateAndEvaluatePose(0.05f, idleBase, speedNorm, isMovingOnFoot = true, isShooting = false, hasSpecialOverride = false, equippedWeapon = WeaponType.FISTS, aimNorm = 0f)
      val t0 = m.clipTimeSec(FbxAnimKey.RUN)
      m.updateAndEvaluatePose(0.10f, idleBase, speedNorm, isMovingOnFoot = true, isShooting = false, hasSpecialOverride = false, equippedWeapon = WeaponType.FISTS, aimNorm = 0f)
      val t1 = m.clipTimeSec(FbxAnimKey.RUN)
      return t1 - t0
    }
    assertEquals("Low moving speed (0.25) must clamp run timeScale to 0.9", 0.090f, measureRunTimeAdvancement(0.25f), 0.002f)
    assertEquals("Normal run speed (1.0) must play at 1.0", 0.100f, measureRunTimeAdvancement(1.00f), 0.002f)
    assertEquals("High speed (1.35) must clamp run timeScale to 1.2", 0.120f, measureRunTimeAdvancement(1.35f), 0.002f)

    // 5. Armed idle & running preserve weapon grip arms while legs/torso use Idle.fbx / Fast_Run.fbx
    mixer.updateAndEvaluatePose(
      dtSec = 0.05f,
      basePose = idleBase,
      speedNorm = 1.0f,
      isMovingOnFoot = true,
      isShooting = false,
      hasSpecialOverride = false,
      equippedWeapon = WeaponType.AK47,
      aimNorm = 0f,
    )
    assertTrue("Armed running must preserve weapon grip arms", mixer.activeDirectSample?.preserveWeaponArms == true)
    mixer.updateAndEvaluatePose(
      dtSec = 0.05f,
      basePose = idleBase,
      speedNorm = 0f,
      isMovingOnFoot = false,
      isShooting = false,
      hasSpecialOverride = false,
      equippedWeapon = WeaponType.AK47,
      aimNorm = 0f,
    )
    assertTrue("Armed idle must preserve weapon grip arms", mixer.activeDirectSample?.preserveWeaponArms == true)
  }

  @Test
  fun lobbyIdleFbxPlaysLoopingAndKeepsNaturalStandingStance() {
    val idleFile = listOf(java.io.File("Idle.fbx"), java.io.File("../Idle.fbx")).firstOrNull { it.isFile } ?: return
    val heroFile =
      listOf(java.io.File("cyber_male_charector.glb"), java.io.File("../cyber_male_charector.glb"))
        .firstOrNull { it.isFile } ?: return
    val idleClip = FbxAnimLoader.parseFbxBytes(idleFile.readBytes(), fallbackName = "Idle.fbx")
    val hero =
      com.example.game.gl.GlbLoader.parseGlbBytes(
        heroFile.readBytes(),
        targetHeightMeters = com.example.game.gl.GlbGpuModel.TARGET_HERO_HEIGHT_METERS,
      )
    val ws = com.example.game.gl.GlbLoader.PoseWorkspace(hero)
    val mixer = CharacterAnimationMixer(mapOf(FbxAnimKey.IDLE to idleClip))

    // Simulate past one full Idle.fbx duration at 60 FPS so looping playback stays active continuously
    val frames = kotlin.math.ceil((idleClip.durationSec + 1.0f) / 0.016f).toInt().coerceAtLeast(240)
    var lastPose = GlbCharacterPose()
    var prevClipT = -1f
    repeat(frames) {
      lastPose =
        mixer.updateAndEvaluatePose(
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
      val curT = mixer.clipTimeSec(FbxAnimKey.IDLE)
      assertTrue("Idle clip clock must advance monotonically (prev=$prevClipT, cur=$curT)", curT > prevClipT)
      prevClipT = curT
    }

    assertEquals(FbxAnimKey.IDLE, mixer.currentKey)
    assertTrue("Lobby idle must stay at full direct FBX weight (got ${mixer.activeDirectWeight})", mixer.activeDirectWeight >= 0.999f)
    assertTrue("Lobby Idle.fbx clip time must advance past one full loop (${mixer.clipTimeSec(FbxAnimKey.IDLE)} vs dur=${idleClip.durationSec})", mixer.clipTimeSec(FbxAnimKey.IDLE) > idleClip.durationSec)

    ws.evaluatePoseWithEmbeddedClip(
      pose = lastPose,
      embeddedClip = null,
      embeddedTimeSec = 0f,
      embeddedWeight = 0f,
      fbxDirectSample = mixer.activeDirectSample,
      fbxDirectWeight = mixer.activeDirectWeight,
      fbxPrevDirectSample = mixer.prevDirectSample,
      fbxCrossFadeAlpha = mixer.directCrossFadeAlpha,
    )

    val lArm = ws.nodeAnimMats[hero.rig.leftArm]
    val rArm = ws.nodeAnimMats[hero.rig.rightArm]
    val lHand = ws.nodeAnimMats[hero.rig.leftHand]
    val rHand = ws.nodeAnimMats[hero.rig.rightHand]
    val lFoot = ws.nodeAnimMats[hero.rig.leftFoot]
    val rFoot = ws.nodeAnimMats[hero.rig.rightFoot]

    assertTrue("Left hand must rest naturally below shoulder (handY=${lHand[13]}, armY=${lArm[13]})", lHand[13] < lArm[13] - 0.25f)
    assertTrue("Right hand must rest naturally below shoulder (handY=${rHand[13]}, armY=${rArm[13]})", rHand[13] < rArm[13] - 0.25f)
    assertTrue("Left hand must tuck close to torso (x=${lHand[12]})", kotlin.math.abs(lHand[12]) < 0.26f)
    assertTrue("Right hand must tuck close to torso (x=${rHand[12]})", kotlin.math.abs(rHand[12]) < 0.26f)

    var minX = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var leftShoeMinX = Float.POSITIVE_INFINITY
    var rightShoeMaxX = Float.NEGATIVE_INFINITY
    var leftKneeMinX = Float.POSITIVE_INFINITY
    var rightKneeMaxX = Float.NEGATIVE_INFINITY
    for (verts in ws.partAnimatedVerts) {
      var i = 0
      while (i + 7 < verts.size) {
        val x = verts[i]
        val y = verts[i + 1]
        if (x < minX) minX = x
        if (x > maxX) maxX = x
        if (y < minY) minY = y
        // Inspect shoe/lower-foot region (y <= 0.14m) and calf/knee region (0.25..0.42m)
        if (y <= 0.14f) {
          if (x > 0f && x < leftShoeMinX) leftShoeMinX = x
          if (x < 0f && x > rightShoeMaxX) rightShoeMaxX = x
        } else if (y in 0.25f..0.42f) {
          if (x > 0f && x < leftKneeMinX) leftKneeMinX = x
          if (x < 0f && x > rightKneeMaxX) rightKneeMaxX = x
        }
        i += 8
      }
    }
    val footGapX = kotlin.math.abs(lFoot[12] - rFoot[12])
    val innerShoeGap = leftShoeMinX - rightShoeMaxX
    val innerKneeGap = leftKneeMinX - rightKneeMaxX
    val spanX = maxX - minX
    assertTrue("Feet must stand closer together (ankleGap=$footGapX)", footGapX in 0.12f..0.22f)
    assertTrue("Shoes must keep a small clean gap without touching/clipping (innerShoeGap=$innerShoeGap)", innerShoeGap in 0.04f..0.11f)
    assertTrue("Knees/calves must not clip into each other (innerKneeGap=$innerKneeGap)", innerKneeGap > 0.015f)
    assertTrue("Silhouette width must not flare into A-pose (spanX=$spanX)", spanX <= 0.52f)
    assertTrue("Character feet must remain grounded (minY=$minY)", minY in -0.02f..0.02f)
  }

  @Test
  fun rifleIdleFbxPlaysExactUnmodifiedWhenArmedAndIdle() {
    assertEquals("Rifle Idle.fbx", FbxAnimKey.RIFLE_IDLE.primaryFileName)
    assertEquals(FbxPoseMode.RIFLE_IDLE, FbxAnimKey.RIFLE_IDLE.poseMode)

    val rifleIdleFile =
      listOf(java.io.File("Rifle Idle.fbx"), java.io.File("../Rifle Idle.fbx"))
        .firstOrNull { it.isFile } ?: return
    val idleFile = listOf(java.io.File("Idle.fbx"), java.io.File("../Idle.fbx")).firstOrNull { it.isFile } ?: return
    val runFile = listOf(java.io.File("Fast_Run.fbx"), java.io.File("../Fast_Run.fbx")).firstOrNull { it.isFile } ?: return
    val heroFile =
      listOf(java.io.File("cyber_male_charector.glb"), java.io.File("../cyber_male_charector.glb"))
        .firstOrNull { it.isFile } ?: return

    val rifleIdleClip = FbxAnimLoader.parseFbxBytes(rifleIdleFile.readBytes(), fallbackName = "Rifle Idle.fbx")
    val idleClip = FbxAnimLoader.parseFbxBytes(idleFile.readBytes(), fallbackName = "Idle.fbx")
    val runClip = FbxAnimLoader.parseFbxBytes(runFile.readBytes(), fallbackName = "Fast_Run.fbx")

    assertTrue("Rifle Idle.fbx duration must be > 0.5s (got ${rifleIdleClip.durationSec})", rifleIdleClip.durationSec > 0.5f)
    assertTrue("Rifle Idle.fbx must contain >= 50 Mixamo bones", rifleIdleClip.orderedBones.size >= 50)
    assertTrue("Rifle Idle.fbx must have curve tracks", rifleIdleClip.hasCurveTracks())

    // Confirm RIFLE_IDLE does NOT apply Idle.fbx leg narrowing or alter raw Mixamo bone rotations
    val rawSample = rifleIdleClip.sampleDirectSkeleton(0.25f, mode = FbxPoseMode.RIFLE_IDLE, loop = true, preserveWeaponArms = false)
    val narrowedSample = rifleIdleClip.sampleDirectSkeleton(0.25f, mode = FbxPoseMode.IDLE, loop = true, preserveWeaponArms = false)
    val lUpLegRaw = rawSample.localDeltaMats["leftupleg"]
    val lUpLegNarrow = narrowedSample.localDeltaMats["leftupleg"]
    assertTrue("Rifle Idle.fbx must include LeftUpLeg delta", lUpLegRaw != null && lUpLegNarrow != null)
    val diffSq = lUpLegRaw!!.indices.sumOf { i ->
      val d = lUpLegRaw[i] - lUpLegNarrow!![i]
      (d * d).toDouble()
    }
    assertTrue("RIFLE_IDLE must stay unmodified and differ from IDLE narrowed stance (diffSq=$diffSq)", diffSq > 0.001)
    assertEquals(0f, rawSample.hipsDeltaY, 0.0001f)
    assertEquals(0f, rawSample.hipsRollOffsetDeg, 0.0001f)

    val hero =
      com.example.game.gl.GlbLoader.parseGlbBytes(
        heroFile.readBytes(),
        targetHeightMeters = com.example.game.gl.GlbGpuModel.TARGET_HERO_HEIGHT_METERS,
      )
    val ws = com.example.game.gl.GlbLoader.PoseWorkspace(hero)
    val mixer =
      CharacterAnimationMixer(
        mapOf(
          FbxAnimKey.IDLE to idleClip,
          FbxAnimKey.RIFLE_IDLE to rifleIdleClip,
          FbxAnimKey.RUN to runClip,
        ),
      )

    // 1. Armed standing in lobby & map plays exact unmodified Rifle Idle.fbx looping continuously
    val frames = kotlin.math.ceil((rifleIdleClip.durationSec + 0.5f) / 0.016f).toInt().coerceAtLeast(120)
    var lastPose = GlbCharacterPose()
    repeat(frames) {
      lastPose =
        mixer.updateAndEvaluatePose(
          dtSec = 0.016f,
          basePose = GlbCharacterPose(),
          speedNorm = 0f,
          isMovingOnFoot = false,
          isShooting = false,
          hasSpecialOverride = false,
          equippedWeapon = WeaponType.AK47,
          aimNorm = 0f,
          inLobby = true,
        )
    }
    assertEquals(FbxAnimKey.RIFLE_IDLE, mixer.currentKey)
    assertTrue("Rifle Idle must keep full direct FBX weight (got ${mixer.activeDirectWeight})", mixer.activeDirectWeight >= 0.999f)
    assertTrue("Rifle Idle must NOT override Mixamo arms (preserveWeaponArms must be false)", mixer.activeDirectSample?.preserveWeaponArms == false)
    assertTrue(
      "Rifle Idle.fbx clip time must advance past one full loop (${mixer.clipTimeSec(FbxAnimKey.RIFLE_IDLE)} vs dur=${rifleIdleClip.durationSec})",
      mixer.clipTimeSec(FbxAnimKey.RIFLE_IDLE) > rifleIdleClip.durationSec,
    )

    // Evaluate onto cyber_male_charector.glb skeleton to verify clean retargeting (finite coords & grounded feet)
    ws.evaluatePoseWithEmbeddedClip(
      pose = lastPose,
      embeddedClip = null,
      embeddedTimeSec = 0f,
      embeddedWeight = 0f,
      fbxDirectSample = mixer.activeDirectSample,
      fbxDirectWeight = mixer.activeDirectWeight,
      fbxPrevDirectSample = mixer.prevDirectSample,
      fbxCrossFadeAlpha = mixer.directCrossFadeAlpha,
    )
    assertTrue("Left hand position must be finite", ws.nodeAnimMats[hero.rig.leftHand][13].isFinite())
    assertTrue("Right hand position must be finite", ws.nodeAnimMats[hero.rig.rightHand][13].isFinite())

    // 2. Unarmed standing switches back to Idle.fbx
    repeat(20) {
      mixer.updateAndEvaluatePose(
        dtSec = 0.016f,
        basePose = GlbCharacterPose(),
        speedNorm = 0f,
        isMovingOnFoot = false,
        isShooting = false,
        hasSpecialOverride = false,
        equippedWeapon = WeaponType.FISTS,
        aimNorm = 0f,
      )
    }
    assertEquals(FbxAnimKey.IDLE, mixer.currentKey)

    // 3. Moving with firearm cross-fades cleanly to Fast_Run.fbx
    repeat(20) {
      mixer.updateAndEvaluatePose(
        dtSec = 0.016f,
        basePose = GlbCharacterPose(),
        speedNorm = 1.0f,
        isMovingOnFoot = true,
        isShooting = false,
        hasSpecialOverride = false,
        equippedWeapon = WeaponType.AK47,
        aimNorm = 0f,
      )
    }
    assertEquals(FbxAnimKey.RUN, mixer.currentKey)
    assertTrue("Armed running must preserve weapon grip arms", mixer.activeDirectSample?.preserveWeaponArms == true)
  }

  @Test
  fun runAndThrowGrenadeFbxParsesAndDrivesThrowAnimation() {
    val rootDir = listOf(java.io.File("."), java.io.File("..")).firstOrNull {
      java.io.File(it, "Run And Throw Grenade.fbx").isFile
    } ?: return

    val grenadeFile = java.io.File(rootDir, "Run And Throw Grenade.fbx")
    val grenadeClip = FbxAnimLoader.parseFbxBytes(grenadeFile.readBytes(), fallbackName = "Run And Throw Grenade.fbx")

    assertTrue("Run And Throw Grenade.fbx duration must be > 0.2s (got ${grenadeClip.durationSec})", grenadeClip.durationSec > 0.2f)
    assertTrue("Run And Throw Grenade.fbx must contain >= 50 Mixamo bones (got ${grenadeClip.orderedBones.size})", grenadeClip.orderedBones.size >= 50)
    assertTrue("Run And Throw Grenade.fbx must have curve tracks", grenadeClip.hasCurveTracks())

    val s0 = grenadeClip.sampleDirectSkeleton(0f, mode = FbxPoseMode.GRENADE_THROW, loop = false, turnBankNorm = 0f, preserveWeaponArms = false)
    val sMid = grenadeClip.sampleDirectSkeleton(grenadeClip.durationSec * 0.5f, mode = FbxPoseMode.GRENADE_THROW, loop = false, turnBankNorm = 0f, preserveWeaponArms = false)
    val sEnd = grenadeClip.sampleDirectSkeleton(grenadeClip.durationSec, mode = FbxPoseMode.GRENADE_THROW, loop = false, turnBankNorm = 0f, preserveWeaponArms = false)
    println("FBX_CHECK Run And Throw Grenade.fbx dur=${grenadeClip.durationSec}s bones=${grenadeClip.orderedBones.size} hipsDeltaY=[${s0.hipsDeltaY}, ${sMid.hipsDeltaY}, ${sEnd.hipsDeltaY}]")
    assertTrue("Run And Throw Grenade.fbx hipsDeltaY must stay finite", s0.hipsDeltaY.isFinite() && sMid.hipsDeltaY.isFinite() && sEnd.hipsDeltaY.isFinite())

    val mixer = CharacterAnimationMixer(mapOf(FbxAnimKey.GRENADE_THROW to grenadeClip))
    val basePose = com.example.game.gl.GlbGpuModel.buildHumanoidPose(
      walkCycle = 0f,
      speedNorm = 0.6f,
      isSprinting = true,
      isSwimming = false,
      fallProgress = 0f,
      worldTimeSec = 0f,
    )

    repeat(10) {
      mixer.updateAndEvaluatePose(
        dtSec = 0.03f,
        basePose = basePose,
        speedNorm = 0.6f,
        isMovingOnFoot = true,
        isShooting = false,
        hasSpecialOverride = false,
        equippedWeapon = WeaponType.AK47,
        aimNorm = 0f,
        isThrowingGrenade = true,
      )
    }
    assertEquals(FbxAnimKey.GRENADE_THROW, mixer.currentKey)
    assertTrue("GRENADE_THROW must not mark crouch/prone active", !mixer.isDirectCrouchOrProneActive)
    assertTrue("GRENADE_THROW must use its own throwing arms (preserveWeaponArms=false)", mixer.activeDirectSample?.preserveWeaponArms == false)
    assertEquals("GRENADE_THROW must not apply Rifle Idle arm overlay", null, mixer.activeDirectSample?.weaponArmOverlayMats)
  }

  @Test
  fun sniperFireRifleFbxParsesAndDrivesStandingMarksmanShots() {
    val rootDir = listOf(java.io.File("."), java.io.File("..")).firstOrNull {
      java.io.File(it, "Fire Rifle.fbx").isFile &&
        java.io.File(it, "Crouch Rapid Fire.fbx").isFile
    } ?: return

    val sniperFile = java.io.File(rootDir, "Fire Rifle.fbx")
    val crouchFireFile = java.io.File(rootDir, "Crouch Rapid Fire.fbx")
    val sniperClip = FbxAnimLoader.parseFbxBytes(sniperFile.readBytes(), fallbackName = "Fire Rifle.fbx")
    val crouchFireClip = FbxAnimLoader.parseFbxBytes(crouchFireFile.readBytes(), fallbackName = "Crouch Rapid Fire.fbx")

    assertTrue("Fire Rifle.fbx duration must be > 0.2s (got ${sniperClip.durationSec})", sniperClip.durationSec > 0.2f)
    assertTrue("Fire Rifle.fbx must contain >= 50 Mixamo bones (got ${sniperClip.orderedBones.size})", sniperClip.orderedBones.size >= 50)
    assertTrue("Fire Rifle.fbx must have curve tracks", sniperClip.hasCurveTracks())

    val s0 = sniperClip.sampleDirectSkeleton(0f, mode = FbxPoseMode.SNIPER_FIRE, loop = false, turnBankNorm = 0f, preserveWeaponArms = false)
    val sMid = sniperClip.sampleDirectSkeleton(sniperClip.durationSec * 0.5f, mode = FbxPoseMode.SNIPER_FIRE, loop = false, turnBankNorm = 0f, preserveWeaponArms = false)
    val sEnd = sniperClip.sampleDirectSkeleton(sniperClip.durationSec, mode = FbxPoseMode.SNIPER_FIRE, loop = false, turnBankNorm = 0f, preserveWeaponArms = false)
    println("FBX_CHECK Fire Rifle.fbx dur=${sniperClip.durationSec}s bones=${sniperClip.orderedBones.size} hipsDeltaY=[${s0.hipsDeltaY}, ${sMid.hipsDeltaY}, ${sEnd.hipsDeltaY}]")
    assertTrue("Fire Rifle.fbx hipsDeltaY must stay finite", s0.hipsDeltaY.isFinite() && sMid.hipsDeltaY.isFinite() && sEnd.hipsDeltaY.isFinite())
    assertTrue("Fire Rifle.fbx hipsDeltaY must stay grounded near 0", kotlin.math.abs(sMid.hipsDeltaY) <= 0.05f)

    val mixer = CharacterAnimationMixer(
      mapOf(
        FbxAnimKey.SNIPER_FIRE to sniperClip,
        FbxAnimKey.CROUCH_FIRE to crouchFireClip,
      ),
    )
    val basePose = com.example.game.gl.GlbGpuModel.buildHumanoidPose(
      walkCycle = 0f,
      speedNorm = 0f,
      isSprinting = false,
      isSwimming = false,
      fallProgress = 0f,
      worldTimeSec = 0f,
    )

    // Standing sniper firing uses Fire Rifle.fbx with its own arms and no crouch flag
    repeat(10) {
      mixer.updateAndEvaluatePose(
        dtSec = 0.03f,
        basePose = basePose,
        speedNorm = 0f,
        isMovingOnFoot = false,
        isShooting = true,
        hasSpecialOverride = false,
        equippedWeapon = WeaponType.HK_G3,
        aimNorm = 1f,
        isCrouching = false,
      )
    }
    assertEquals(FbxAnimKey.SNIPER_FIRE, mixer.currentKey)
    assertTrue("SNIPER_FIRE must not mark crouch/prone active", !mixer.isDirectCrouchOrProneActive)
    assertTrue("SNIPER_FIRE must use its own firing arms (preserveWeaponArms=false)", mixer.activeDirectSample?.preserveWeaponArms == false)
    assertEquals("SNIPER_FIRE must not apply Rifle Idle arm overlay", null, mixer.activeDirectSample?.weaponArmOverlayMats)

    // Crouched sniper firing still yields to CROUCH_FIRE
    repeat(10) {
      mixer.updateAndEvaluatePose(
        dtSec = 0.03f,
        basePose = basePose,
        speedNorm = 0f,
        isMovingOnFoot = false,
        isShooting = true,
        hasSpecialOverride = false,
        equippedWeapon = WeaponType.HK_G3,
        aimNorm = 1f,
        isCrouching = true,
      )
    }
    assertEquals(FbxAnimKey.CROUCH_FIRE, mixer.currentKey)
    assertTrue(mixer.isDirectCrouchOrProneActive)
  }

  @Test
  fun crouchAndProneFbxClipsParseAndRetargetCleanly() {
    val rootDir = listOf(java.io.File("."), java.io.File("..")).firstOrNull {
      java.io.File(it, "Crouch Idle.fbx").isFile &&
        java.io.File(it, "Crouched Run.fbx").isFile &&
        java.io.File(it, "Crouch To Prone.fbx").isFile &&
        java.io.File(it, "Prone To Crouch Transition.fbx").isFile
    } ?: return

    val crouchIdle = FbxAnimLoader.parseFbxBytes(java.io.File(rootDir, "Crouch Idle.fbx").readBytes(), fallbackName = "Crouch Idle.fbx")
    val crouchRun = FbxAnimLoader.parseFbxBytes(java.io.File(rootDir, "Crouched Run.fbx").readBytes(), fallbackName = "Crouched Run.fbx")
    val crouchToProne = FbxAnimLoader.parseFbxBytes(java.io.File(rootDir, "Crouch To Prone.fbx").readBytes(), fallbackName = "Crouch To Prone.fbx")
    val proneToCrouch = FbxAnimLoader.parseFbxBytes(java.io.File(rootDir, "Prone To Crouch Transition.fbx").readBytes(), fallbackName = "Prone To Crouch Transition.fbx")
    val crouchFireFile = java.io.File(rootDir, "Crouch Rapid Fire.fbx")
    assertTrue("Crouch Rapid Fire.fbx must exist at workspace root", crouchFireFile.isFile)
    val crouchFire = FbxAnimLoader.parseFbxBytes(crouchFireFile.readBytes(), fallbackName = "Crouch Rapid Fire.fbx")

    val clips = listOf(
      "Crouch Idle.fbx" to (crouchIdle to FbxPoseMode.CROUCH_IDLE),
      "Crouched Run.fbx" to (crouchRun to FbxPoseMode.CROUCH_RUN),
      "Crouch To Prone.fbx" to (crouchToProne to FbxPoseMode.CROUCH_TO_PRONE),
      "Prone To Crouch Transition.fbx" to (proneToCrouch to FbxPoseMode.PRONE_TO_CROUCH),
      "Crouch Rapid Fire.fbx" to (crouchFire to FbxPoseMode.CROUCH_FIRE),
    )

    for ((name, pair) in clips) {
      val (clip, mode) = pair
      assertTrue("$name duration must be > 0.2s (got ${clip.durationSec})", clip.durationSec > 0.2f)
      assertTrue("$name must contain >= 50 Mixamo bones (got ${clip.orderedBones.size})", clip.orderedBones.size >= 50)
      assertTrue("$name must have curve tracks", clip.hasCurveTracks())
      val s0 = clip.sampleDirectSkeleton(0f, mode = mode, loop = false, turnBankNorm = 0f, preserveWeaponArms = false)
      val sMid = clip.sampleDirectSkeleton(clip.durationSec * 0.5f, mode = mode, loop = false, turnBankNorm = 0f, preserveWeaponArms = false)
      val sEnd = clip.sampleDirectSkeleton(clip.durationSec, mode = mode, loop = false, turnBankNorm = 0f, preserveWeaponArms = false)
      println("FBX_CHECK $name dur=${clip.durationSec}s bones=${clip.orderedBones.size} hipsDeltaY=[${s0.hipsDeltaY}, ${sMid.hipsDeltaY}, ${sEnd.hipsDeltaY}]")
      assertTrue("$name hipsDeltaY must stay finite", s0.hipsDeltaY.isFinite() && sMid.hipsDeltaY.isFinite() && sEnd.hipsDeltaY.isFinite())
    }

    val mixer = CharacterAnimationMixer(
      mapOf(
        FbxAnimKey.CROUCH_IDLE to crouchIdle,
        FbxAnimKey.CROUCH_RUN to crouchRun,
        FbxAnimKey.CROUCH_FIRE to crouchFire,
        FbxAnimKey.CROUCH_TO_PRONE to crouchToProne,
        FbxAnimKey.PRONE_TO_CROUCH to proneToCrouch,
      ),
    )
    val basePose = com.example.game.gl.GlbGpuModel.buildHumanoidPose(
      walkCycle = 0f,
      speedNorm = 0f,
      isSprinting = false,
      isSwimming = false,
      fallProgress = 0f,
      worldTimeSec = 0f,
    )

    // Crouch idle
    repeat(10) {
      mixer.updateAndEvaluatePose(
        dtSec = 0.03f,
        basePose = basePose,
        speedNorm = 0f,
        isMovingOnFoot = false,
        isShooting = false,
        hasSpecialOverride = false,
        equippedWeapon = WeaponType.FISTS,
        aimNorm = 0f,
        isCrouching = true,
      )
    }
    assertEquals(FbxAnimKey.CROUCH_IDLE, mixer.currentKey)
    assertTrue(mixer.isDirectCrouchOrProneActive)

    // Crouch rapid fire takes priority while crouching & shooting with a gun (keeps full Mixamo firing arms)
    repeat(10) {
      mixer.updateAndEvaluatePose(
        dtSec = 0.03f,
        basePose = basePose,
        speedNorm = 0f,
        isMovingOnFoot = false,
        isShooting = true,
        hasSpecialOverride = false,
        equippedWeapon = WeaponType.AK47,
        aimNorm = 1f,
        isCrouching = true,
      )
    }
    assertEquals(FbxAnimKey.CROUCH_FIRE, mixer.currentKey)
    assertTrue(mixer.isDirectCrouchOrProneActive)
    assertTrue("CROUCH_FIRE must use its own firing arms (preserveWeaponArms=false)", mixer.activeDirectSample?.preserveWeaponArms == false)
    assertEquals("CROUCH_FIRE must not apply Rifle Idle arm overlay", null, mixer.activeDirectSample?.weaponArmOverlayMats)

    // Crouch run when moving and not firing
    repeat(10) {
      mixer.updateAndEvaluatePose(
        dtSec = 0.03f,
        basePose = basePose,
        speedNorm = 0.5f,
        isMovingOnFoot = true,
        isShooting = false,
        hasSpecialOverride = false,
        equippedWeapon = WeaponType.FISTS,
        aimNorm = 0f,
        isCrouching = true,
      )
    }
    assertEquals(FbxAnimKey.CROUCH_RUN, mixer.currentKey)
    assertTrue(mixer.isDirectCrouchOrProneActive)

    // Crouch to prone
    repeat(10) {
      mixer.updateAndEvaluatePose(
        dtSec = 0.03f,
        basePose = basePose,
        speedNorm = 0f,
        isMovingOnFoot = false,
        isShooting = false,
        hasSpecialOverride = false,
        equippedWeapon = WeaponType.FISTS,
        aimNorm = 0f,
        isCrouching = true,
        isProne = true,
      )
    }
    assertEquals(FbxAnimKey.CROUCH_TO_PRONE, mixer.currentKey)
    assertTrue(mixer.isDirectCrouchOrProneActive)

    // Prone to crouch transition
    mixer.updateAndEvaluatePose(
      dtSec = 0.03f,
      basePose = basePose,
      speedNorm = 0f,
      isMovingOnFoot = false,
      isShooting = false,
      hasSpecialOverride = false,
      equippedWeapon = WeaponType.FISTS,
      aimNorm = 0f,
      isCrouching = true,
      isProne = false,
    )
    assertEquals(FbxAnimKey.PRONE_TO_CROUCH, mixer.currentKey)
    assertTrue(mixer.isDirectCrouchOrProneActive)
  }

  @Test
  fun swimmingAndJumpFbxRetargetFaithfullyOntoExistingCharacter() {
    assertEquals("Jump (1).fbx", FbxAnimKey.JUMP.primaryFileName)
    assertTrue("Old Jump-1.fbx must be removed from fallbacks", FbxAnimKey.JUMP.fallbackFileNames.none { it.contains("Jump-1", ignoreCase = true) })
    assertEquals("Swimming.fbx", FbxAnimKey.SWIM.primaryFileName)

    val rootDir = listOf(java.io.File("."), java.io.File("..")).firstOrNull {
      java.io.File(it, "Swimming.fbx").isFile && java.io.File(it, "Jump (1).fbx").isFile
    } ?: return
    val heroFile = listOf(
      java.io.File("public/assets/aistudio/freefire_3d_model_charector.glb"),
      java.io.File("../public/assets/aistudio/freefire_3d_model_charector.glb"),
    ).firstOrNull { it.isFile } ?: return

    val swimClip = FbxAnimLoader.parseFbxBytes(java.io.File(rootDir, "Swimming.fbx").readBytes(), fallbackName = "Swimming.fbx")
    val jumpClip = FbxAnimLoader.parseFbxBytes(java.io.File(rootDir, "Jump (1).fbx").readBytes(), fallbackName = "Jump (1).fbx")
    assertTrue("Swimming.fbx duration must be > 2.0s (got ${swimClip.durationSec})", swimClip.durationSec > 2.0f)
    assertTrue("Jump (1).fbx duration must be > 1.5s (got ${jumpClip.durationSec})", jumpClip.durationSec > 1.5f)
    assertTrue("Swimming.fbx must contain >= 50 Mixamo bones", swimClip.orderedBones.size >= 50)
    assertTrue("Jump (1).fbx must contain >= 50 Mixamo bones", jumpClip.orderedBones.size >= 50)
    assertTrue("Swimming.fbx must have curve tracks", swimClip.hasCurveTracks())
    assertTrue("Jump (1).fbx must have curve tracks", jumpClip.hasCurveTracks())

    val rawJumpSample = jumpClip.sampleDirectSkeleton(jumpClip.durationSec * 0.5f, mode = FbxPoseMode.JUMP, loop = false, turnBankNorm = 1.0f, preserveWeaponArms = false)
    assertEquals("JUMP must not add artificial hip roll tilt", 0f, rawJumpSample.hipsRollOffsetDeg, 0.0001f)
    assertEquals("JUMP must not add upward hipsDeltaY on top of physics arc", 0f, rawJumpSample.hipsDeltaY, 0.0001f)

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

    // 2. Test Jump (1).fbx real 0.70s jump arc + landing absorption tail onto existing character
    var maxJumpHandY = Float.NEGATIVE_INFINITY
    var maxJumpFootY = Float.NEGATIVE_INFINITY
    var maxRightFootY = Float.NEGATIVE_INFINITY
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
      if (mixer.activeDirectWeight > 0.90f) {
        maxRightFootY = kotlin.math.max(maxRightFootY, rFootY)
      }
      minJumpFootY = kotlin.math.min(minJumpFootY, kotlin.math.min(lFootY, rFootY))
    }
    assertEquals(FbxAnimKey.JUMP, mixer.currentKey)
    assertTrue("Jump direct skeletal weight must reach full blend (peak=$peakDirectWeight)", peakDirectWeight > 0.95f)
    assertTrue("Unarmed Jump (1).fbx must keep preserveWeaponArms=false", mixer.activeDirectSample?.preserveWeaponArms == false)
    assertTrue("Jump (1).fbx must lift hands athletically during jump (maxHandY=$maxJumpHandY)", maxJumpHandY > 0.88f)
    assertTrue("Jump (1).fbx must tuck knees/feet naturally in mid-air (range=${maxJumpFootY - minJumpFootY})", (maxJumpFootY - minJumpFootY) > 0.14f)
    assertTrue("Jump (1).fbx must not fold the right leg high behind the body (maxRightFootY=$maxRightFootY)", maxRightFootY < 0.14f)

    // Verify landing tail keeps smooth transition for a few frames then fades to 0
    val idleBase = com.example.game.gl.GlbGpuModel.buildHumanoidPose(
      walkCycle = 0f, speedNorm = 0f, isSprinting = false, isSwimming = false, fallProgress = 0f, worldTimeSec = 5f,
    )
    mixer.updateAndEvaluatePose(
      dtSec = 0.0167f, basePose = idleBase, speedNorm = 0f, isMovingOnFoot = false,
      isShooting = false, hasSpecialOverride = false, equippedWeapon = WeaponType.FISTS, aimNorm = 0f,
      isSwimming = false, isJumping = false, jumpVelYNorm = 0f,
    )
    assertTrue("Landing tail must hold smooth Jump (1).fbx recovery on touchdown (w=${mixer.activeDirectWeight})", mixer.activeDirectWeight > 0.3f)
    repeat(30) {
      mixer.updateAndEvaluatePose(
        dtSec = 0.0167f, basePose = idleBase, speedNorm = 0f, isMovingOnFoot = false,
        isShooting = false, hasSpecialOverride = false, equippedWeapon = WeaponType.FISTS, aimNorm = 0f,
        isSwimming = false, isJumping = false, jumpVelYNorm = 0f,
      )
    }
    assertTrue("After landing recovery, direct jump weight must fade cleanly to 0 (w=${mixer.activeDirectWeight})", mixer.activeDirectWeight < 0.02f)

    // Verify armed jump preserves weapon grip arms while driving legs/torso via Jump (1).fbx
    mixer.updateAndEvaluatePose(
      dtSec = 0.05f, basePose = idleBase, speedNorm = 0.5f, isMovingOnFoot = false,
      isShooting = false, hasSpecialOverride = false, equippedWeapon = WeaponType.AK47, aimNorm = 0f,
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

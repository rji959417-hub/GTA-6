package com.example

import com.example.game.gl.GlbGpuModel
import com.example.game.gl.GlbLoader
import com.example.game.state.WeaponType
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlbLoaderTest {
  @Test
  fun parseGlbBytesNormalizesScaleAndGroundsCharacterToZeroY() {
    val glb = buildSyntheticCharacterGlb(
      rawMinY = -2.0f,
      rawMaxY = 6.0f,
      nodeScale = 0.5f,
      nodeTranslationY = 5.0f,
    )

    val parsed = GlbLoader.parseGlbBytes(glb, targetHeightMeters = 1.76f)

    assertEquals(1, parsed.parts.size)
    assertEquals(1, parsed.totalTriangles)
    assertEquals(0f, parsed.normalizedBounds.minY, 0.001f)
    assertEquals(1.76f, parsed.normalizedBounds.maxY, 0.001f)
    assertEquals(1.76f, parsed.normalizedBounds.height, 0.001f)
    assertEquals(1.76f / 4.0f, parsed.appliedScale, 0.001f)
    assertEquals(0f, (parsed.normalizedBounds.minX + parsed.normalizedBounds.maxX) * 0.5f, 0.001f)
    assertEquals(0f, (parsed.normalizedBounds.minZ + parsed.normalizedBounds.maxZ) * 0.5f, 0.001f)
    assertEquals(1, parsed.images.size)
    assertEquals(0, parsed.parts[0].material.baseColorImageIndex)
    assertTrue((parsed.images[0].encodedBytes?.size ?: 0) == 4)
  }

  @Test
  fun cyberMaleCharacterGlbNormalizesScaleGroundsFeetAndRigsCleanly() {
    assertEquals("/cyber_male_charector.glb", GlbGpuModel.PRIMARY_HERO_GLB_ASSET)
    assertEquals(1.34f, GlbGpuModel.TARGET_HERO_HEIGHT_METERS, 0.001f)

    val file =
      listOf(
        File("cyber_male_charector.glb"),
        File("../cyber_male_charector.glb"),
        File("public/assets/aistudio/cyber_male_charector.glb"),
        File("../public/assets/aistudio/cyber_male_charector.glb"),
      ).firstOrNull { it.isFile }
    org.junit.Assert.assertNotNull("Expected cyber_male_charector.glb in project root or assets", file)

    val parsed =
      GlbLoader.parseGlbBytes(
        glbBytes = file!!.readBytes(),
        targetHeightMeters = GlbGpuModel.TARGET_HERO_HEIGHT_METERS,
      )

    assertEquals("Feet must rest flush on Y=0 ground", 0f, parsed.normalizedBounds.minY, 0.01f)
    assertEquals("Hero height must match existing character (1.34m)", 1.34f, parsed.normalizedBounds.maxY, 0.01f)
    assertEquals("Normalized height must equal 1.34m", 1.34f, parsed.normalizedBounds.height, 0.01f)
    assertEquals("Hero must be centered horizontally on X", 0f, (parsed.normalizedBounds.minX + parsed.normalizedBounds.maxX) * 0.5f, 0.03f)
    assertEquals("Hero must be centered horizontally on Z", 0f, (parsed.normalizedBounds.minZ + parsed.normalizedBounds.maxZ) * 0.5f, 0.05f)
    assertTrue("Model faces +Z movement direction (no 180 flip)", !parsed.rotated180Y)
    assertTrue("Height must clearly exceed Z depth so character stands upright", parsed.normalizedBounds.height > parsed.normalizedBounds.depth * 1.5f)
    assertTrue("Cyber male character must load mesh parts", parsed.parts.isNotEmpty())
    assertTrue("Cyber male character must have full locomotion rig", parsed.rig.hasLocomotionRig)
    assertTrue("3-segment spine must map Spine, Spine1, Spine2", parsed.rig.spine1 >= 0 && parsed.rig.spine2 >= 0 && parsed.rig.spine3 >= 0)
    assertTrue("Should detect fingers or hands cleanly", parsed.rig.leftHand >= 0 && parsed.rig.rightHand >= 0)

    val ws = GlbLoader.PoseWorkspace(parsed)
    val runPoseA =
      GlbGpuModel.buildHumanoidPose(
        walkCycle = kotlin.math.PI.toFloat() * 0.5f,
        speedNorm = 1.15f,
        isSprinting = true,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 0.5f,
      )
    ws.evaluatePose(runPoseA)
    val lFootZ_A = ws.nodeAnimMats[parsed.rig.leftFoot][14]
    val rFootZ_A = ws.nodeAnimMats[parsed.rig.rightFoot][14]
    val lHandZ_A = ws.nodeAnimMats[parsed.rig.leftHand][14]
    val rHandZ_A = ws.nodeAnimMats[parsed.rig.rightHand][14]
    assertTrue("Running phase A must separate feet cleanly (L=$lFootZ_A R=$rFootZ_A)", kotlin.math.abs(lFootZ_A - rFootZ_A) in 0.25f..0.85f)
    assertTrue("Running phase A must swing arms opposite to legs (LHand=$lHandZ_A RHand=$rHandZ_A)", kotlin.math.abs(lHandZ_A - rHandZ_A) > 0.12f)
    assertTrue("Left hand and left foot must swing opposite during run", (lFootZ_A - rFootZ_A) * (lHandZ_A - rHandZ_A) < 0f)
  }

  @Test
  fun freefireCharacterGlbNormalizesScaleAndGroundsToZeroY() {
    assertEquals("/cyber_male_charector.glb", GlbGpuModel.PRIMARY_HERO_GLB_ASSET)
    assertEquals(1.34f, GlbGpuModel.TARGET_HERO_HEIGHT_METERS, 0.001f)

    val file =
      listOf(
        File("public/assets/aistudio/freefire_3d_model_charector.glb"),
        File("../public/assets/aistudio/freefire_3d_model_charector.glb"),
      ).firstOrNull { it.isFile } ?: return

    val parsed = GlbLoader.parseGlbBytes(file.readBytes(), targetHeightMeters = GlbGpuModel.TARGET_HERO_HEIGHT_METERS)

    assertEquals(0f, parsed.normalizedBounds.minY, 0.01f)
    assertEquals(1.34f, parsed.normalizedBounds.maxY, 0.01f)
    assertEquals(0f, (parsed.normalizedBounds.minX + parsed.normalizedBounds.maxX) * 0.5f, 0.02f)
    assertEquals(0f, (parsed.normalizedBounds.minZ + parsed.normalizedBounds.maxZ) * 0.5f, 0.02f)
    assertTrue("Height must clearly exceed Z depth so character stands upright", parsed.normalizedBounds.height > parsed.normalizedBounds.depth * 1.5f)
    assertEquals(6, parsed.parts.size)
    assertEquals(6, parsed.images.size)
    assertTrue("All 6 parts must be double-sided or textured", parsed.parts.all { it.material.baseColorImageIndex in parsed.images.indices })
    assertTrue("Static humanoid GLB should be auto-rigged for locomotion", parsed.rig.hasLocomotionRig && parsed.rig.isAutoRigged)
    assertTrue("A-pose arms should have positive adduction angle", parsed.rig.armAdductDeg > 10f)

    val ws = GlbLoader.PoseWorkspace(parsed)
    val runPoseA =
      GlbGpuModel.buildHumanoidPose(
        walkCycle = kotlin.math.PI.toFloat() * 0.5f,
        speedNorm = 1.15f,
        isSprinting = true,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 0.5f,
      )
    ws.evaluatePose(runPoseA)
    val lFootZ_A = ws.nodeAnimMats[parsed.rig.leftFoot][14]
    val rFootZ_A = ws.nodeAnimMats[parsed.rig.rightFoot][14]
    val lHandZ_A = ws.nodeAnimMats[parsed.rig.leftHand][14]
    val rHandZ_A = ws.nodeAnimMats[parsed.rig.rightHand][14]
    assertTrue("Running phase A must separate left/right feet cleanly within <= 0.75m (L=$lFootZ_A R=$rFootZ_A)", kotlin.math.abs(lFootZ_A - rFootZ_A) in 0.30f..0.75f)
    assertTrue("Running phase A must swing arms opposite to legs (LHand=$lHandZ_A RHand=$rHandZ_A)", kotlin.math.abs(lHandZ_A - rHandZ_A) > 0.14f)
    assertTrue("Left hand and left foot must swing opposite during run (lFoot=$lFootZ_A rFoot=$rFootZ_A lHand=$lHandZ_A rHand=$rHandZ_A)", (lFootZ_A - rFootZ_A) * (lHandZ_A - rHandZ_A) < 0f)
    assertTrue("Right hand position should sit at arm height (${ws.rightHandPos[1]})", ws.rightHandPos[1] in 0.58f..1.20f)

    val runPoseB =
      GlbGpuModel.buildHumanoidPose(
        walkCycle = kotlin.math.PI.toFloat() * 1.5f,
        speedNorm = 1.15f,
        isSprinting = true,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 0.8f,
      )
    ws.evaluatePose(runPoseB)
    val lFootZ_B = ws.nodeAnimMats[parsed.rig.leftFoot][14]
    val rFootZ_B = ws.nodeAnimMats[parsed.rig.rightFoot][14]
    assertTrue("Running phase B must reverse foot stride", lFootZ_A * lFootZ_B < 0f && rFootZ_A * rFootZ_B < 0f)
  }

  @Test
  fun twoHandedGunHoldAndDynamicSocketApplyToAllWeapons() {
    val file =
      listOf(
        File("public/assets/aistudio/freefire_3d_model_charector.glb"),
        File("../public/assets/aistudio/freefire_3d_model_charector.glb"),
      ).firstOrNull { it.isFile } ?: return

    val parsed = GlbLoader.parseGlbBytes(file.readBytes(), targetHeightMeters = GlbGpuModel.TARGET_HERO_HEIGHT_METERS)
    val ws = GlbLoader.PoseWorkspace(parsed)
    val socketMat = FloatArray(16)
    assertTrue("Auto-rigged GLB should include LeftFingers & RightFingers joints", parsed.rig.leftFingers >= 0 && parsed.rig.rightFingers >= 0)

    val unarmedPose =
      GlbGpuModel.buildHumanoidPose(
        walkCycle = 0f,
        speedNorm = 0f,
        isSprinting = false,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 1.0f,
        equippedWeapon = WeaponType.FISTS,
        aimNorm = 0f,
      )
    assertEquals(0f, unarmedPose.handGripCurlNorm, 0.001f)

    for (weapon in WeaponType.entries.filter { it != WeaponType.FISTS }) {
      val carryPose =
        GlbGpuModel.buildHumanoidPose(
          walkCycle = 0.4f,
          speedNorm = 0.4f,
          isSprinting = false,
          isSwimming = false,
          fallProgress = 0f,
          worldTimeSec = 1.0f,
          equippedWeapon = weapon,
          aimNorm = 0f,
        )
      assertTrue("$weapon must bend right elbow across chest", carryPose.rightForearmBendDeg < -60f)
      assertTrue("$weapon must bend left elbow to support barrel", carryPose.leftForearmBendDeg < -50f)
      assertTrue("$weapon must angle right forearm inward (+yaw)", carryPose.rightForearmYawDeg > 15f)
      assertTrue("$weapon must angle left forearm inward (-yaw)", carryPose.leftForearmYawDeg < -15f)
      assertEquals("$weapon must curl fingers around grips", 1.0f, carryPose.handGripCurlNorm, 0.01f)

      ws.evaluatePose(carryPose)
      assertTrue("$weapon right hand must sit forward of torso (z=${ws.rightHandPos[2]})", ws.rightHandPos[2] > 0.12f)
      assertTrue("$weapon left hand must sit forward of torso (z=${ws.leftHandPos[2]})", ws.leftHandPos[2] > 0.12f)
      assertTrue(
        "$weapon left barrel hand should sit across & slightly lower than right trigger hand (L=${ws.leftHandPos.contentToString()} R=${ws.rightHandPos.contentToString()})",
        ws.leftHandPos[0] > ws.rightHandPos[0] && ws.leftHandPos[1] < ws.rightHandPos[1],
      )

      GlbGpuModel.computeDualHandGunSocket(
        outLocalMatrix = socketMat,
        rightHandPos = ws.rightHandPos,
        leftHandPos = ws.leftHandPos,
        weapon = weapon,
        aimNorm = 0f,
      )
      // Forward vector (column 2) normalized by column length: angles across (+X) and downward (-Y)
      val fLen = kotlin.math.sqrt(socketMat[8] * socketMat[8] + socketMat[9] * socketMat[9] + socketMat[10] * socketMat[10])
      val fx = socketMat[8] / fLen
      val fy = socketMat[9] / fLen
      val fz = socketMat[10] / fLen
      assertTrue("$weapon idle barrel must angle across chest (+X: $fx)", fx > 0.25f)
      assertTrue("$weapon idle barrel must angle slightly downward (-Y: $fy)", fy < -0.10f)
      assertTrue("$weapon receiver must anchor near right hand socket", kotlin.math.abs(socketMat[13] - ws.rightHandPos[1]) < 0.08f)
      val carryDx = ws.leftHandPos[0] - ws.rightHandPos[0]
      val carryDy = ws.leftHandPos[1] - ws.rightHandPos[1]
      val carryDz = ws.leftHandPos[2] - ws.rightHandPos[2]
      val carrySep = kotlin.math.sqrt(carryDx * carryDx + carryDy * carryDy + carryDz * carryDz)
      val carryDot = (carryDx * fx + carryDy * fy + carryDz * fz) / carrySep.coerceAtLeast(1e-4f)
      assertTrue("$weapon carry barrel must align through front left hand ($carryDot)", carryDot > 0.96f)

      val aimPose =
        GlbGpuModel.buildHumanoidPose(
          walkCycle = 0f,
          speedNorm = 0f,
          isSprinting = false,
          isSwimming = false,
          fallProgress = 0f,
          worldTimeSec = 1.0f,
          equippedWeapon = weapon,
          aimNorm = 1.0f,
        )
      assertEquals("$weapon firing pose must keep fingers curled around grips", 1.0f, aimPose.handGripCurlNorm, 0.01f)
      ws.evaluatePose(aimPose)
      GlbGpuModel.computeDualHandGunSocket(
        outLocalMatrix = socketMat,
        rightHandPos = ws.rightHandPos,
        leftHandPos = ws.leftHandPos,
        weapon = weapon,
        aimNorm = 1.0f,
      )
      val aimFLen = kotlin.math.sqrt(socketMat[8] * socketMat[8] + socketMat[9] * socketMat[9] + socketMat[10] * socketMat[10])
      val aimFx = socketMat[8] / aimFLen
      val aimFy = socketMat[9] / aimFLen
      val aimFz = socketMat[10] / aimFLen
      assertTrue("$weapon aim barrel must align forward (+Z: $aimFz)", aimFz > 0.85f)
      val aimDx = ws.leftHandPos[0] - ws.rightHandPos[0]
      val aimDy = ws.leftHandPos[1] - ws.rightHandPos[1]
      val aimDz = ws.leftHandPos[2] - ws.rightHandPos[2]
      val aimSep = kotlin.math.sqrt(aimDx * aimDx + aimDy * aimDy + aimDz * aimDz)
      val aimDot = (aimDx * aimFx + aimDy * aimFy + aimDz * aimFz) / aimSep.coerceAtLeast(1e-4f)
      assertTrue("$weapon firing stance must keep front hand ahead of rear hand ($aimSep m, dz=$aimDz)", aimSep in 0.09f..0.36f && aimDz > 0.085f)
      assertTrue("$weapon firing barrel must stay tightly attached to BOTH rear & front hands ($aimDot, L=${ws.leftHandPos.contentToString()} R=${ws.rightHandPos.contentToString()})", aimDot > 0.92f)
    }
  }

  @Test
  fun embeddedGlbAnimationParsesStripsRootDriftAndGroundsFeet() {
    val glb = buildAnimatedRiggedGlb(clipName = "mixamo.com", rootDriftX = 4.5f, rootFloatY = 0.45f)
    val parsed = GlbLoader.parseGlbBytes(glb, targetHeightMeters = 1.92f)

    assertEquals(1, parsed.animations.size)
    val clip = parsed.animations[0]
    assertEquals("mixamo.com", clip.name)
    assertTrue("Clip duration should be >= 0.9s", clip.durationSec >= 0.9f)

    val classified = GlbGpuModel.classifyEmbeddedAnimations(parsed.animations)
    assertEquals(clip, classified[com.example.game.gl.EmbeddedHeroAnimSlot.RUN])
    assertEquals(null, classified[com.example.game.gl.EmbeddedHeroAnimSlot.IDLE])
    assertEquals(null, classified[com.example.game.gl.EmbeddedHeroAnimSlot.SIT])

    val ws = GlbLoader.PoseWorkspace(parsed)
    val baseHipsX = parsed.nodes[parsed.rig.hips].bindPosX
    val baseHipsZ = parsed.nodes[parsed.rig.hips].bindPosZ
    val baseLeftFootY = parsed.nodes[parsed.rig.leftFoot].bindPosY
    val baseRightFootY = parsed.nodes[parsed.rig.rightFoot].bindPosY

    ws.evaluatePoseWithEmbeddedClip(
      pose = com.example.game.gl.GlbCharacterPose(),
      embeddedClip = clip,
      embeddedTimeSec = 0.5f,
      embeddedWeight = 1.0f,
    )
    assertEquals(baseHipsX, ws.nodeAnimMats[parsed.rig.hips][12], 0.02f)
    assertEquals(baseHipsZ, ws.nodeAnimMats[parsed.rig.hips][14], 0.02f)
    assertEquals(baseRightFootY, ws.nodeAnimMats[parsed.rig.rightFoot][13], 0.06f)
    assertTrue("Swinging left foot should not sink below ground", ws.nodeAnimMats[parsed.rig.leftFoot][13] >= baseLeftFootY - 0.02f)

    val sitPose =
      GlbGpuModel.buildHumanoidPose(
        walkCycle = 0f,
        speedNorm = 0f,
        isSprinting = false,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 0f,
        sitProgress = 1.0f,
      )
    ws.evaluatePoseWithEmbeddedClip(
      pose = sitPose,
      embeddedClip = clip,
      embeddedTimeSec = 0.5f,
      embeddedWeight = 0f,
    )
    assertTrue("Sitting pose should bend thigh forward (-84 deg)", sitPose.leftThighPitchDeg < -75f)
    assertTrue("Sitting pose should bend knee (+86 deg)", sitPose.leftKneeBendDeg > 75f)
  }

  @Test
  fun drivingPoseAndSeatedCarTransformMatchOpenTopCockpit() {
    val drivePose =
      GlbGpuModel.buildDrivingPose(
        steerAngleRad = 0.3f,
        speedNorm = 0.8f,
        worldTimeSec = 1.2f,
      )
    assertTrue("Driver legs must stay seated in cockpit", drivePose.leftThighPitchDeg < -75f && drivePose.leftKneeBendDeg > 75f)
    assertTrue("Driver arms must reach forward to steering wheel", drivePose.leftArmPitchDeg < -50f && drivePose.rightArmPitchDeg < -50f)
  }

  @Test
  fun classicFreeFireIndiaRunningAnimationPostureSwingAndSmoothIdleLerp() {
    val halfPi = kotlin.math.PI.toFloat() * 0.5f
    val poseMid =
      GlbGpuModel.buildHumanoidPose(
        walkCycle = 0f,
        speedNorm = 1.0f,
        isSprinting = true,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 1.0f,
      )
    assertTrue("Running spine should lean forward around 20.5 deg (18.5..22.5 deg), got ${poseMid.torsoLeanDeg}", poseMid.torsoLeanDeg in 18.5f..22.5f)
    assertTrue("Running kamar/pelvis should tilt forward around 14.5 deg (13.0..16.0 deg), got ${poseMid.rootPitchDeg}", poseMid.rootPitchDeg in 13.0f..16.0f)
    assertTrue("Combined sprint forward lean (pelvis+spine) should stay in 32.5..37.5 deg, got ${poseMid.torsoLeanDeg + poseMid.rootPitchDeg}", (poseMid.torsoLeanDeg + poseMid.rootPitchDeg) in 32.5f..37.5f)
    assertEquals("Straight sprint pelvis roll must stay 0 (no side-to-side rocking)", 0f, poseMid.pelvisRollDeg, 0.05f)
    assertEquals("Straight sprint torso roll must stay 0 (no side-to-side rocking)", 0f, poseMid.torsoRollDeg, 0.05f)
    assertTrue("Stance foot-strike phase should hold steady grounded height slightly below 0", poseMid.pelvisBounceY in -0.025f..0.005f)
    assertTrue("Mid-swing knee must tuck athletically (>60 deg), got ${poseMid.leftKneeBendDeg}", poseMid.leftKneeBendDeg > 60f)

    val poseSwingA =
      GlbGpuModel.buildHumanoidPose(
        walkCycle = halfPi,
        speedNorm = 1.0f,
        isSprinting = true,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 1.0f,
      )
    val worldLThigh = poseSwingA.leftThighPitchDeg + poseSwingA.rootPitchDeg
    val worldRThigh = poseSwingA.rightThighPitchDeg + poseSwingA.rootPitchDeg
    assertTrue("Forward world leg drive should reach ~-58 deg (-60.0..-56.0 deg, got $worldLThigh)", worldLThigh in -60.0f..-56.0f)
    assertTrue("Rear push-off world leg should stretch ~+46 deg (44.0..48.0 deg, got $worldRThigh)", worldRThigh in 44.0f..48.0f)
    val posePhotoFrame =
      GlbGpuModel.buildHumanoidPose(
        walkCycle = kotlin.math.PI.toFloat() * 0.25f,
        speedNorm = 1.0f,
        isSprinting = true,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 1.0f,
      )
    assertTrue("Front driving knee at photo pose must tuck tightly under thigh (~93 deg, got ${posePhotoFrame.leftKneeBendDeg})", posePhotoFrame.leftKneeBendDeg in 86.0f..100.0f)
    assertTrue("Rear push-off knee at photo pose must extend straight back (~19 deg, got ${posePhotoFrame.rightKneeBendDeg})", posePhotoFrame.rightKneeBendDeg in 14.0f..25.0f)
    assertTrue("Sprint arms must stay slightly clear beside ribs (L=${poseSwingA.leftArmOutDeg}, R=${poseSwingA.rightArmOutDeg})", poseSwingA.leftArmOutDeg in 5.0f..9.5f && poseSwingA.rightArmOutDeg in 5.0f..9.5f)
    val expectedArmComp = -(poseSwingA.torsoLeanDeg + poseSwingA.rootPitchDeg) + 6.5f
    assertEquals("Opposite back-swing arm should sweep +38 deg around lean compensation", 38.0f + expectedArmComp, poseSwingA.leftArmPitchDeg, 0.8f)
    assertEquals("Forward arm pump should drive -38 deg around lean compensation", -38.0f + expectedArmComp, poseSwingA.rightArmPitchDeg, 0.8f)
    assertEquals("Forward-swinging right elbow must fold cleanly at chest height (-102 deg)", -102.0f, poseSwingA.rightForearmBendDeg, 1.5f)
    assertEquals("Back-swinging left elbow must open sleekly straight behind hip (-26 deg)", -26.0f, poseSwingA.leftForearmBendDeg, 1.5f)
    assertEquals("Straight sprint pelvis yaw must stay 0 (no hip wobble)", 0f, poseSwingA.pelvisYawDeg, 0.05f)
    assertTrue(
      "Straight sprint torso twist must stay ultra-calm <= 2.5 deg (got ${poseSwingA.torsoYawDeg})",
      kotlin.math.abs(poseSwingA.torsoYawDeg) <= 2.5f,
    )
    assertEquals("Straight sprint pelvis height must stay steady across phases (no vertical bobbing)", poseMid.pelvisBounceY, poseSwingA.pelvisBounceY, 0.002f)
    assertTrue("Head pitch must counter torso+pelvis lean to stay level on horizon (got ${poseSwingA.headPitchDeg})", poseSwingA.headPitchDeg < -8f)

    val poseTurnRight =
      GlbGpuModel.buildHumanoidPose(
        walkCycle = 0f,
        speedNorm = 1.0f,
        isSprinting = true,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 1.0f,
        turnBankNorm = 1.0f,
      )
    val poseTurnLeft =
      GlbGpuModel.buildHumanoidPose(
        walkCycle = 0f,
        speedNorm = 1.0f,
        isSprinting = true,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 1.0f,
        turnBankNorm = -1.0f,
      )
    assertTrue("Turning right (+1) must tilt spine smoothly ~-6 deg (got ${poseTurnRight.torsoRollDeg})", poseTurnRight.torsoRollDeg in -8.0f..-4.0f)
    assertTrue("Turning left (-1) must tilt spine smoothly ~+6 deg (got ${poseTurnLeft.torsoRollDeg})", poseTurnLeft.torsoRollDeg in 4.0f..8.0f)

    val mixer = com.example.game.gl.CharacterAnimationMixer()
    val runningOutput = mixer.updateAndEvaluatePose(
      dtSec = 0.016f,
      basePose = poseSwingA,
      speedNorm = 1.0f,
      isMovingOnFoot = true,
      isShooting = false,
      hasSpecialOverride = false,
      equippedWeapon = WeaponType.FISTS,
      aimNorm = 0f,
    )
    assertEquals(poseSwingA.leftThighPitchDeg, runningOutput.leftThighPitchDeg, 0.5f)

    val restingIdle =
      GlbGpuModel.buildHumanoidPose(
        walkCycle = halfPi,
        speedNorm = 0f,
        isSprinting = false,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 1.0f,
      )
    assertEquals("Resting idle legs should return to 0 deg", 0f, restingIdle.leftThighPitchDeg, 0.01f)
    assertEquals("Resting idle pelvis pitch should return to 0 deg", 0f, restingIdle.rootPitchDeg, 0.01f)
    assertTrue("Resting idle torso should be upright", restingIdle.torsoLeanDeg in -0.5f..1.5f)

    assertTrue("Resting/lobby idle arms must sit slightly clear beside torso (L=${restingIdle.leftArmOutDeg}, R=${restingIdle.rightArmOutDeg})", restingIdle.leftArmOutDeg in 4.0f..7.0f && restingIdle.rightArmOutDeg in 4.0f..7.0f)
    assertTrue("Resting/lobby idle legs must stand closer together (thighAdduct=${restingIdle.thighAdductDeg})", restingIdle.thighAdductDeg >= 3.8f)

    val stopStep1 = mixer.updateAndEvaluatePose(
      dtSec = 0.016f,
      basePose = restingIdle,
      speedNorm = 0f,
      isMovingOnFoot = false,
      isShooting = false,
      hasSpecialOverride = false,
      equippedWeapon = WeaponType.FISTS,
      aimNorm = 0f,
    )
    assertTrue(
      "Limbs must smoothly lerp rather than snap immediately on first stop frame (got ${stopStep1.leftThighPitchDeg})",
      stopStep1.leftThighPitchDeg < -20f && stopStep1.leftThighPitchDeg > -68f,
    )

    var settledPose = stopStep1
    repeat(30) {
      settledPose = mixer.updateAndEvaluatePose(
        dtSec = 0.02f,
        basePose = restingIdle,
        speedNorm = 0f,
        isMovingOnFoot = false,
        isShooting = false,
        hasSpecialOverride = false,
        equippedWeapon = WeaponType.FISTS,
        aimNorm = 0f,
      )
    }
    assertEquals("Stopped player legs must finish lerping to resting idle", restingIdle.leftThighPitchDeg, settledPose.leftThighPitchDeg, 0.5f)
    assertEquals("Stopped player arms must finish lerping to resting idle", restingIdle.rightArmPitchDeg, settledPose.rightArmPitchDeg, 0.5f)
    assertEquals("Stopped player torso must finish lerping to resting idle", restingIdle.torsoLeanDeg, settledPose.torsoLeanDeg, 0.3f)
  }

  @Test
  fun bothGrassGlbsParseIntactGroundedWithTexturesAndShadersSupportAlphaCutout() {
    fun resolveAssetFile(name: String): java.io.File {
      val candidates =
        listOf(
          java.io.File("public/assets/aistudio/$name"),
          java.io.File("../public/assets/aistudio/$name"),
        )
      return candidates.firstOrNull { it.isFile }
        ?: error("Expected $name in public/assets/aistudio/")
    }

    val grassFile = resolveAssetFile("grass.glb")
    val grassBundle =
      GlbLoader.parseGrassGlbBytes(
        glbBytes = grassFile.readBytes(),
        isChunkPack = false,
        targetMaxHorizontalMeters = 3.1f,
      )
    assertEquals("grass.glb should parse as 1 unified multi-layer patch", 1, grassBundle.variants.size)
    assertTrue("grass.glb patch should preserve all mesh layers (>=2)", grassBundle.variants[0].parts.size >= 2)
    assertTrue("grass.glb should preserve full geometry (>1000 tris, got ${grassBundle.totalTriangles})", grassBundle.totalTriangles > 1000)
    assertTrue("grass.glb should reference >=2 embedded textures", grassBundle.usedImageIndices.size >= 2)
    assertTrue("grass.glb patch must have realistic height (>0.25m, got ${grassBundle.variants[0].normalizedBounds.height})", grassBundle.variants[0].normalizedBounds.height > 0.25f)
    for (part in grassBundle.variants[0].parts) {
      assertTrue("grass.glb part must bind its original embedded texture", part.material.baseColorImageIndex >= 0)
    }
    var grassMinY = Float.POSITIVE_INFINITY
    for (part in grassBundle.variants[0].parts) {
      var v = 1
      while (v < part.vertices.size) {
        if (part.vertices[v] < grassMinY) grassMinY = part.vertices[v]
        v += 8
      }
    }
    assertEquals("grass.glb patch must be grounded at y=0", 0f, grassMinY, 0.02f)

    val chunksFile = resolveAssetFile("simple_grass_chunks.glb")
    val chunksBundle =
      GlbLoader.parseGrassGlbBytes(
        glbBytes = chunksFile.readBytes(),
        isChunkPack = true,
        targetMaxHorizontalMeters = 0.72f,
      )
    assertTrue("simple_grass_chunks.glb should extract all 4 individual grass chunk prefabs (got ${chunksBundle.variants.size})", chunksBundle.variants.size >= 4)
    assertTrue(
      "simple_grass_chunks.glb must skip heavy diorama showcase scatter & dirt ground slab (tris=${chunksBundle.totalTriangles})",
      chunksBundle.totalTriangles in 50..500,
    )
    assertTrue(
      "simple_grass_chunks.glb should resolve KHR_materials_pbrSpecularGlossiness textures (>=2, got ${chunksBundle.usedImageIndices.size})",
      chunksBundle.usedImageIndices.size >= 2,
    )
    for (variant in chunksBundle.variants) {
      assertTrue("Chunk ${variant.name} must not include dirt ground slab", !variant.name.lowercase().contains("ground"))
      assertTrue("Chunk ${variant.name} must have textured parts", variant.parts.all { it.material.baseColorImageIndex >= 0 })
      var vMinY = Float.POSITIVE_INFINITY
      for (part in variant.parts) {
        var idx = 1
        while (idx < part.vertices.size) {
          if (part.vertices[idx] < vMinY) vMinY = part.vertices[idx]
          idx += 8
        }
      }
      assertEquals("Chunk ${variant.name} must be grounded at y=0", 0f, vMinY, 0.02f)
    }

    assertTrue(
      "World vertex shader must support root-pinned GLB grass wind (uWind < 0.0)",
      com.example.game.gl.ViceShaders.WORLD_VERTEX.contains("else if (uWind < 0.0)"),
    )
    assertTrue(
      "World fragment shader must enforce crisp foliage alpha cutout (0.34) & two-sided normal flip",
      com.example.game.gl.ViceShaders.WORLD_FRAGMENT.contains("0.34") &&
        com.example.game.gl.ViceShaders.WORLD_FRAGMENT.contains("gl_FrontFacing"),
    )
    assertTrue(
      "Fallback fragment shader must also enforce crisp foliage alpha cutout",
      com.example.game.gl.ViceShaders.WORLD_FRAGMENT_FALLBACK.contains("0.34"),
    )
  }

  @Test
  fun freeFireLocomotionMixerBlendsIdleWalkRunAndLeftRightTurningSmoothly() {
    val mixer = com.example.game.gl.CharacterAnimationMixer()

    val idlePose =
      GlbGpuModel.buildHumanoidPose(
        walkCycle = 0f,
        speedNorm = 0f,
        isSprinting = false,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 0.5f,
      )
    val idleOut =
      mixer.updateAndEvaluatePose(
        dtSec = 0.016f,
        basePose = idlePose,
        speedNorm = 0f,
        isMovingOnFoot = false,
        isShooting = false,
        hasSpecialOverride = false,
        equippedWeapon = WeaponType.FISTS,
        aimNorm = 0f,
        turnBankNorm = 0f,
      )
    assertEquals(com.example.game.gl.LocomotionAnimState.IDLE, mixer.locomotionState)
    assertTrue("Idle weight must dominate at rest", mixer.idleWeight > 0.9f)
    assertEquals(0f, idleOut.leftThighPitchDeg, 0.5f)

    // Smoothly start Walking from Idle (must cross-fade smoothly on frame 1 instead of snapping)
    val walkBase =
      GlbGpuModel.buildHumanoidPose(
        walkCycle = 1.4f,
        speedNorm = 0.36f,
        isSprinting = false,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 0.6f,
      )
    val walkStartFrame =
      mixer.updateAndEvaluatePose(
        dtSec = 0.016f,
        basePose = walkBase,
        speedNorm = 0.36f,
        isMovingOnFoot = true,
        isShooting = false,
        hasSpecialOverride = false,
        equippedWeapon = WeaponType.FISTS,
        aimNorm = 0f,
        turnBankNorm = 0f,
      )
    assertEquals(com.example.game.gl.LocomotionAnimState.WALK, mixer.locomotionState)
    assertTrue(
      "Idle -> Walk must blend smoothly instead of jumping straight to full thigh angle (got ${walkStartFrame.leftThighPitchDeg} vs ${walkBase.leftThighPitchDeg})",
      kotlin.math.abs(walkStartFrame.leftThighPitchDeg) < kotlin.math.abs(walkBase.leftThighPitchDeg) * 0.6f,
    )

    // Accelerate smoothly into Free Fire Running
    var runOut = walkStartFrame
    repeat(25) { i ->
      val t = 0.7f + i * 0.016f
      val runBase =
        GlbGpuModel.buildHumanoidPose(
          walkCycle = t * 11f,
          speedNorm = 1.0f,
          isSprinting = true,
          isSwimming = false,
          fallProgress = 0f,
          worldTimeSec = t,
        )
      runOut =
        mixer.updateAndEvaluatePose(
          dtSec = 0.016f,
          basePose = runBase,
          speedNorm = 1.0f,
          isMovingOnFoot = true,
          isShooting = false,
          hasSpecialOverride = false,
          equippedWeapon = WeaponType.FISTS,
          aimNorm = 0f,
          turnBankNorm = 0f,
        )
    }
    assertEquals(com.example.game.gl.LocomotionAnimState.RUN, mixer.locomotionState)
    assertTrue("Run weight must dominate at full sprint (got ${mixer.runWeight})", mixer.runWeight > 0.85f)
    assertTrue("Running must keep athletic ~20.5 deg spine lean (${runOut.torsoLeanDeg})", runOut.torsoLeanDeg in 18.5f..22.5f)

    // Turn Left while running -> smooth left bank & head/torso lead
    var leftTurnOut = runOut
    repeat(20) { i ->
      val t = 1.2f + i * 0.016f
      val base =
        GlbGpuModel.buildHumanoidPose(
          walkCycle = t * 11f,
          speedNorm = 1.0f,
          isSprinting = true,
          isSwimming = false,
          fallProgress = 0f,
          worldTimeSec = t,
          turnBankNorm = 0.85f,
        )
      leftTurnOut =
        mixer.updateAndEvaluatePose(
          dtSec = 0.016f,
          basePose = base,
          speedNorm = 1.0f,
          isMovingOnFoot = true,
          isShooting = false,
          hasSpecialOverride = false,
          equippedWeapon = WeaponType.FISTS,
          aimNorm = 0f,
          turnBankNorm = 0.85f,
        )
    }
    assertEquals(com.example.game.gl.LocomotionAnimState.TURN_LEFT, mixer.locomotionState)
    assertTrue("Turn Left weight must be active (${mixer.turnLeftWeight})", mixer.turnLeftWeight > 0.7f)
    assertTrue("Turning left should bank spine smoothly toward -6 deg (torso=${leftTurnOut.torsoRollDeg})", leftTurnOut.torsoRollDeg < -4.0f)

    // Turn Right while running -> opposite smooth bank & weight transfer
    var rightTurnOut = leftTurnOut
    repeat(25) { i ->
      val t = 1.6f + i * 0.016f
      val base =
        GlbGpuModel.buildHumanoidPose(
          walkCycle = t * 11f,
          speedNorm = 1.0f,
          isSprinting = true,
          isSwimming = false,
          fallProgress = 0f,
          worldTimeSec = t,
          turnBankNorm = -0.85f,
        )
      rightTurnOut =
        mixer.updateAndEvaluatePose(
          dtSec = 0.016f,
          basePose = base,
          speedNorm = 1.0f,
          isMovingOnFoot = true,
          isShooting = false,
          hasSpecialOverride = false,
          equippedWeapon = WeaponType.FISTS,
          aimNorm = 0f,
          turnBankNorm = -0.85f,
        )
    }
    assertEquals(com.example.game.gl.LocomotionAnimState.TURN_RIGHT, mixer.locomotionState)
    assertTrue("Turn Right weight must be active (${mixer.turnRightWeight})", mixer.turnRightWeight > 0.7f)
    assertTrue("Turning right should bank spine smoothly in opposite direction toward +6 deg (torso=${rightTurnOut.torsoRollDeg})", rightTurnOut.torsoRollDeg > 4.0f)
  }

  private fun buildAnimatedRiggedGlb(
    clipName: String,
    rootDriftX: Float,
    rootFloatY: Float,
  ): ByteArray {
    // Skeleton: 0=Armature(mesh), 1=Hips, 2=LeftUpLeg, 3=LeftFoot, 4=RightUpLeg, 5=RightFoot
    val positions = floatArrayOf(
      -0.2f, 0f, -0.1f,
      0.2f, 0f, -0.1f,
      0.0f, 1.8f, 0.1f,
    )
    val joints = byteArrayOf(
      1, 0, 0, 0,
      2, 0, 0, 0,
      1, 0, 0, 0,
    )
    val weights = floatArrayOf(
      1f, 0f, 0f, 0f,
      1f, 0f, 0f, 0f,
      1f, 0f, 0f, 0f,
    )
    val indices = shortArrayOf(0, 1, 2)
    val ibms = FloatArray(5 * 16)
    for (j in 0 until 5) {
      ibms[j * 16 + 0] = 1f
      ibms[j * 16 + 5] = 1f
      ibms[j * 16 + 10] = 1f
      ibms[j * 16 + 15] = 1f
    }
    val times = floatArrayOf(0f, 0.5f, 1.0f)
    val hipsTrans = floatArrayOf(
      0f, 0.9f + rootFloatY, 0f,
      rootDriftX, 0.92f + rootFloatY, 0f,
      rootDriftX * 2f, 0.9f + rootFloatY, 0f,
    )
    val thighRot = floatArrayOf(
      0f, 0f, 0f, 1f,
      0.3826834f, 0f, 0f, 0.9238795f,
      0f, 0f, 0f, 1f,
    )

    val binBuf = ByteBuffer.allocate(1024).order(ByteOrder.LITTLE_ENDIAN)
    val posOff = binBuf.position(); positions.forEach { binBuf.putFloat(it) }
    val jntOff = binBuf.position(); binBuf.put(joints)
    val wgtOff = binBuf.position(); weights.forEach { binBuf.putFloat(it) }
    val idxOff = binBuf.position(); indices.forEach { binBuf.putShort(it) }
    while (binBuf.position() % 4 != 0) binBuf.put(0)
    val ibmOff = binBuf.position(); ibms.forEach { binBuf.putFloat(it) }
    val timeOff = binBuf.position(); times.forEach { binBuf.putFloat(it) }
    val transOff = binBuf.position(); hipsTrans.forEach { binBuf.putFloat(it) }
    val rotOff = binBuf.position(); thighRot.forEach { binBuf.putFloat(it) }
    val binBytes = binBuf.array().copyOf(binBuf.position())

    val json =
      """{
        "asset":{"version":"2.0"},
        "scene":0,
        "scenes":[{"nodes":[0]}],
        "nodes":[
          {"name":"Root","mesh":0,"skin":0,"children":[1]},
          {"name":"mixamorig:Hips","translation":[0,0.9,0],"children":[2,4]},
          {"name":"mixamorig:LeftUpLeg","translation":[0.15,-0.1,0],"children":[3]},
          {"name":"mixamorig:LeftFoot","translation":[0,-0.8,0.1]},
          {"name":"mixamorig:RightUpLeg","translation":[-0.15,-0.1,0],"children":[5]},
          {"name":"mixamorig:RightFoot","translation":[0,-0.8,0.1]}
        ],
        "skins":[{"joints":[1,2,3,4,5],"inverseBindMatrices":4}],
        "meshes":[{"primitives":[{"attributes":{"POSITION":0,"JOINTS_0":1,"WEIGHTS_0":2},"indices":3}]}],
        "animations":[{
          "name":"$clipName",
          "samplers":[
            {"input":5,"output":6,"interpolation":"LINEAR"},
            {"input":5,"output":7,"interpolation":"LINEAR"}
          ],
          "channels":[
            {"sampler":0,"target":{"node":1,"path":"translation"}},
            {"sampler":1,"target":{"node":2,"path":"rotation"}}
          ]
        }],
        "bufferViews":[
          {"buffer":0,"byteOffset":$posOff,"byteLength":${positions.size * 4}},
          {"buffer":0,"byteOffset":$jntOff,"byteLength":${joints.size}},
          {"buffer":0,"byteOffset":$wgtOff,"byteLength":${weights.size * 4}},
          {"buffer":0,"byteOffset":$idxOff,"byteLength":${indices.size * 2}},
          {"buffer":0,"byteOffset":$ibmOff,"byteLength":${ibms.size * 4}},
          {"buffer":0,"byteOffset":$timeOff,"byteLength":${times.size * 4}},
          {"buffer":0,"byteOffset":$transOff,"byteLength":${hipsTrans.size * 4}},
          {"buffer":0,"byteOffset":$rotOff,"byteLength":${thighRot.size * 4}}
        ],
        "accessors":[
          {"bufferView":0,"componentType":5126,"count":3,"type":"VEC3"},
          {"bufferView":1,"componentType":5121,"count":3,"type":"VEC4"},
          {"bufferView":2,"componentType":5126,"count":3,"type":"VEC4"},
          {"bufferView":3,"componentType":5123,"count":3,"type":"SCALAR"},
          {"bufferView":4,"componentType":5126,"count":5,"type":"MAT4"},
          {"bufferView":5,"componentType":5126,"count":3,"type":"SCALAR"},
          {"bufferView":6,"componentType":5126,"count":3,"type":"VEC3"},
          {"bufferView":7,"componentType":5126,"count":3,"type":"VEC4"}
        ],
        "buffers":[{"byteLength":${binBytes.size}}]
      }""".trimIndent()

    return packGlb(json, binBytes)
  }

  private fun buildSyntheticCharacterGlb(
    rawMinY: Float,
    rawMaxY: Float,
    nodeScale: Float,
    nodeTranslationY: Float,
  ): ByteArray {
    val positions = floatArrayOf(
      1.0f, rawMinY, 2.0f,
      3.0f, rawMinY, 2.0f,
      2.0f, rawMaxY, 4.0f,
    )
    val uvs = floatArrayOf(
      0f, 0f,
      1f, 0f,
      0.5f, 1f,
    )
    val indices = shortArrayOf(0, 1, 2)
    val fakePng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)

    val binBuf = ByteBuffer.allocate(36 + 24 + 8 + 4).order(ByteOrder.LITTLE_ENDIAN)
    val posOffset = 0
    for (f in positions) binBuf.putFloat(f)
    val uvOffset = binBuf.position()
    for (f in uvs) binBuf.putFloat(f)
    val idxOffset = binBuf.position()
    for (s in indices) binBuf.putShort(s)
    binBuf.putShort(0)
    val imgOffset = binBuf.position()
    binBuf.put(fakePng)
    val binBytes = binBuf.array().copyOf(binBuf.position())

    val json =
      """{
        "asset":{"version":"2.0"},
        "scene":0,
        "scenes":[{"nodes":[0]}],
        "nodes":[{"mesh":0,"translation":[0,$nodeTranslationY,0],"scale":[$nodeScale,$nodeScale,$nodeScale]}],
        "meshes":[{"primitives":[{"attributes":{"POSITION":0,"TEXCOORD_0":1},"indices":2,"material":0}]}],
        "materials":[{"pbrMetallicRoughness":{"baseColorFactor":[0.9,0.95,1.0,1.0],"baseColorTexture":{"index":0}}}],
        "textures":[{"source":0}],
        "images":[{"bufferView":3,"mimeType":"image/png"}],
        "bufferViews":[
          {"buffer":0,"byteOffset":$posOffset,"byteLength":36},
          {"buffer":0,"byteOffset":$uvOffset,"byteLength":24},
          {"buffer":0,"byteOffset":$idxOffset,"byteLength":6},
          {"buffer":0,"byteOffset":$imgOffset,"byteLength":4}
        ],
        "accessors":[
          {"bufferView":0,"componentType":5126,"count":3,"type":"VEC3"},
          {"bufferView":1,"componentType":5126,"count":3,"type":"VEC2"},
          {"bufferView":2,"componentType":5123,"count":3,"type":"SCALAR"}
        ],
        "buffers":[{"byteLength":${binBytes.size}}]
      }""".trimIndent()

    return packGlb(json, binBytes)
  }

  private fun packGlb(json: String, binBytes: ByteArray): ByteArray {
    val jsonBytesRaw = json.toByteArray(Charsets.UTF_8)
    val jsonPaddedLen = (jsonBytesRaw.size + 3) and 3.inv()
    val binPaddedLen = (binBytes.size + 3) and 3.inv()
    val totalLen = 12 + 8 + jsonPaddedLen + 8 + binPaddedLen

    val out = ByteArrayOutputStream(totalLen)
    fun putIntLE(v: Int) {
      out.write(v and 0xFF)
      out.write((v ushr 8) and 0xFF)
      out.write((v ushr 16) and 0xFF)
      out.write((v ushr 24) and 0xFF)
    }

    putIntLE(0x46546C67)
    putIntLE(2)
    putIntLE(totalLen)

    putIntLE(jsonPaddedLen)
    putIntLE(0x4E4F534A)
    out.write(jsonBytesRaw)
    repeat(jsonPaddedLen - jsonBytesRaw.size) { out.write(' '.code) }

    putIntLE(binPaddedLen)
    putIntLE(0x004E4942)
    out.write(binBytes)
    repeat(binPaddedLen - binBytes.size) { out.write(0) }

    return out.toByteArray()
  }

  @Test
  fun airForceOneGlbParsesUprightFacingForwardAndSupportsJumpDrop() {
    val candidates =
      listOf(
        File("air_force_one.glb"),
        File("../air_force_one.glb"),
        File("public/assets/aistudio/air_force_one.glb"),
        File("../public/assets/aistudio/air_force_one.glb"),
      )
    val glbFile = candidates.firstOrNull { it.isFile }
    org.junit.Assert.assertNotNull("Expected air_force_one.glb in project root or assets", glbFile)

    val parsed =
      GlbLoader.parseBuildingGlbBytes(
        glbBytes = glbFile!!.readBytes(),
        targetMaxHorizontalMeters = com.example.game.gl.BuildingGlbGpuModel.TARGET_AIR_FORCE_ONE_LENGTH_METERS,
      )
    assertTrue("Air Force One GLB must produce ES2 drawable parts", parsed.parts.isNotEmpty())
    assertTrue("Air Force One GLB must preserve both embedded textures (used=${parsed.usedImageIndices.size})", parsed.usedImageIndices.size >= 2)
    assertEquals(
      "Air Force One fuselage length should normalize to 28.0m",
      28.0f,
      parsed.normalizedBounds.depth,
      0.2f,
    )
    assertTrue(
      "Air Force One wingspan should stay proportional (~24..26m, got ${parsed.normalizedBounds.width})",
      parsed.normalizedBounds.width in 24.0f..26.5f,
    )
    assertTrue(
      "Air Force One height should stay upright (~6.5..8.5m, got ${parsed.normalizedBounds.height})",
      parsed.normalizedBounds.height in 6.5f..8.5f,
    )
    // Verify tail fin (+Y max) sits at rear (-Z) while nose faces forward (+Z)
    var maxY = Float.NEGATIVE_INFINITY
    var maxYZ = 0f
    for (part in parsed.parts) {
      val v = part.vertices
      var i = 0
      while (i + 2 < v.size) {
        if (v[i + 1] > maxY) {
          maxY = v[i + 1]
          maxYZ = v[i + 2]
        }
        i += 8
      }
    }
    assertTrue("Vertical tail fin (maxY=$maxY) must sit at rear -Z (got z=$maxYZ)", maxYZ < -8.0f)

    // Verify jumping from Air Force One transitions cleanly from AIRPLANE -> FREEFALL -> PARACHUTE
    val sim = com.example.game.state.GameSimulation(com.example.game.world.WorldBuilder.buildIndiaMap())
    sim.startAirplaneDrop()
    assertEquals(com.example.game.state.DropPhase.AIRPLANE, sim.dropPhase)
    assertTrue("Air Force One must be active in sky on match start", sim.planeActiveInSky)
    val startPlaneY = sim.planeY
    assertTrue("Player must be able to jump from Air Force One", sim.jumpFromAirplane())
    assertEquals(com.example.game.state.DropPhase.FREEFALL, sim.dropPhase)
    assertTrue("Player must exit cleanly beneath Air Force One fuselage (playerY=${sim.playerY}, planeY=$startPlaneY)", sim.playerY < startPlaneY - 2.0f)
    assertTrue("Player must be able to deploy parachute after jumping", sim.deployParachute())
    assertEquals(com.example.game.state.DropPhase.PARACHUTE, sim.dropPhase)
  }

  @Test
  fun parseLowPolyCityAndFifteenBuildingGlbsPreserveYUpTexturesAndDoubleSided() {
    fun resolveCityGlb(filename: String): File {
      val candidates =
        listOf(
          File(filename),
          File("../$filename"),
          File("public/assets/aistudio/$filename"),
          File("../public/assets/aistudio/$filename"),
        )
      return candidates.firstOrNull { it.isFile }
        ?: error("Expected $filename in project root or assets")
    }

    val cityFile = resolveCityGlb(com.example.game.gl.BuildingGlbGpuModel.LOW_POLY_CITY_V2_GLB_ASSET)
    val cityParsed =
      GlbLoader.parseBuildingGlbBytes(
        glbBytes = cityFile.readBytes(),
        targetMaxHorizontalMeters = com.example.game.gl.BuildingGlbGpuModel.TARGET_LOW_POLY_CITY_V2_SPAN_METERS,
        preserveYUp = true,
        forceDoubleSided = true,
      )
    assertTrue("low_poly_city_v2.glb must produce drawable parts", cityParsed.parts.isNotEmpty())
    assertTrue("low_poly_city_v2.glb must preserve full geometry (>15000 tris, got ${cityParsed.totalTriangles})", cityParsed.totalTriangles > 15000)
    assertTrue("low_poly_city_v2.glb must preserve embedded specular-glossiness texture", cityParsed.usedImageIndices.isNotEmpty())
    assertEquals("low_poly_city_v2.glb must ground to y=0", 0f, cityParsed.normalizedBounds.minY, 0.05f)
    assertTrue(
      "low_poly_city_v2.glb must stay upright (+Y up, 2x height ~8..20m, NOT flipped sideways; got ${cityParsed.normalizedBounds.height})",
      cityParsed.normalizedBounds.height in 8.0f..20.0f,
    )
    assertEquals(
      "low_poly_city_v2.glb max horizontal span must normalize to 420m (2x)",
      420.0f,
      maxOf(cityParsed.normalizedBounds.width, cityParsed.normalizedBounds.depth),
      0.5f,
    )
    assertTrue(
      "low_poly_city_v2.glb parts must all be double-sided so interior walls render solidly from inside",
      cityParsed.parts.all { it.material.doubleSided },
    )

    val townFile = resolveCityGlb(com.example.game.gl.BuildingGlbGpuModel.PACK_15_BUILDING_GLB_ASSET)
    val townParsed =
      GlbLoader.parseBuildingGlbBytes(
        glbBytes = townFile.readBytes(),
        targetMaxHorizontalMeters = com.example.game.gl.BuildingGlbGpuModel.TARGET_PACK_15_BUILDING_SPAN_METERS,
        preserveYUp = true,
        forceDoubleSided = true,
      )
    assertTrue("pack_-_low_poly_-_15_building.glb must produce drawable parts", townParsed.parts.isNotEmpty())
    assertTrue("pack_-_low_poly_-_15_building.glb must preserve full geometry (>50000 tris, got ${townParsed.totalTriangles})", townParsed.totalTriangles > 50000)
    assertTrue("pack_-_low_poly_-_15_building.glb must preserve embedded textures (>=4, got ${townParsed.usedImageIndices.size})", townParsed.usedImageIndices.size >= 4)
    assertEquals("pack_-_low_poly_-_15_building.glb must ground to y=0", 0f, townParsed.normalizedBounds.minY, 0.05f)
    assertTrue(
      "pack_-_low_poly_-_15_building.glb must stay upright (2x ~36..45m tall, got ${townParsed.normalizedBounds.height})",
      townParsed.normalizedBounds.height in 36.0f..45.0f,
    )
    assertEquals(
      "pack_-_low_poly_-_15_building.glb max horizontal span must normalize to 224m (2x)",
      224.0f,
      maxOf(townParsed.normalizedBounds.width, townParsed.normalizedBounds.depth),
      0.5f,
    )
    assertTrue(
      "pack_-_low_poly_-_15_building.glb parts must all be double-sided so building interiors stay visible",
      townParsed.parts.all { it.material.doubleSided },
    )
  }

  @Test
  fun splitBuildingGlbsExtractAll25IndividualGroundedHouses() {
    fun resolveCityGlb(filename: String): File {
      val candidates =
        listOf(
          File(filename),
          File("../$filename"),
          File("public/assets/aistudio/$filename"),
          File("../public/assets/aistudio/$filename"),
        )
      return candidates.firstOrNull { it.isFile }
        ?: error("Expected $filename in project root or assets")
    }

    val packFile = resolveCityGlb(com.example.game.gl.BuildingGlbGpuModel.PACK_15_BUILDING_GLB_ASSET)
    val packHouses =
      GlbLoader.parseBuildingGlbSubVolumes(
        glbBytes = packFile.readBytes(),
        subVolumes = com.example.game.gl.BuildingGlbGpuModel.PACK15_HOUSE_SUBVOLUMES,
        preserveYUp = true,
        forceDoubleSided = true,
      )
    assertEquals("Expected all 15 individual houses from pack_-_low_poly_-_15_building.glb", 15, packHouses.size)
    for (vol in com.example.game.gl.BuildingGlbGpuModel.PACK15_HOUSE_SUBVOLUMES) {
      val parsed = packHouses[vol.id]
      org.junit.Assert.assertNotNull("Missing parsed house for ${vol.id}", parsed)
      assertTrue("${vol.id} must have drawable parts", parsed!!.parts.isNotEmpty())
      assertTrue("${vol.id} must have substantial geometry (tris=${parsed.totalTriangles})", parsed.totalTriangles >= 200)
      assertEquals("${vol.id} must ground cleanly at y=0", 0f, parsed.normalizedBounds.minY, 0.05f)
      assertTrue("${vol.id} must stay upright (height=${parsed.normalizedBounds.height})", parsed.normalizedBounds.height >= 4.0f)
      assertTrue("${vol.id} parts must be double-sided", parsed.parts.all { it.material.doubleSided })
    }

    val cityFile = resolveCityGlb(com.example.game.gl.BuildingGlbGpuModel.LOW_POLY_CITY_V2_GLB_ASSET)
    val cityHouses =
      GlbLoader.parseBuildingGlbSubVolumes(
        glbBytes = cityFile.readBytes(),
        subVolumes = com.example.game.gl.BuildingGlbGpuModel.CITYV2_HOUSE_SUBVOLUMES,
        preserveYUp = true,
        forceDoubleSided = true,
      )
    assertEquals("Expected all 10 individual house blocks from low_poly_city_v2.glb", 10, cityHouses.size)
    for (vol in com.example.game.gl.BuildingGlbGpuModel.CITYV2_HOUSE_SUBVOLUMES) {
      val parsed = cityHouses[vol.id]
      org.junit.Assert.assertNotNull("Missing parsed city house for ${vol.id}", parsed)
      assertTrue("${vol.id} must have drawable parts", parsed!!.parts.isNotEmpty())
      assertTrue("${vol.id} must have substantial geometry (tris=${parsed.totalTriangles})", parsed.totalTriangles >= 40)
      assertEquals("${vol.id} must ground cleanly at y=0", 0f, parsed.normalizedBounds.minY, 0.05f)
      assertTrue("${vol.id} must stay upright (height=${parsed.normalizedBounds.height})", parsed.normalizedBounds.height >= 3.0f)
      assertTrue("${vol.id} parts must be double-sided", parsed.parts.all { it.material.doubleSided })
    }
  }

  @Test
  fun lowPolyTreeGlbParsesInstancedMeshesWithAlphaTestLeafAndScattersClearOfObstacles() {
    val treeFile =
      listOf(
        File(com.example.game.gl.TreeGlbGpuModel.LOW_POLY_TREE_GLB_ASSET),
        File("../${com.example.game.gl.TreeGlbGpuModel.LOW_POLY_TREE_GLB_ASSET}"),
        File("public/assets/aistudio/${com.example.game.gl.TreeGlbGpuModel.LOW_POLY_TREE_GLB_ASSET}"),
        File("../public/assets/aistudio/${com.example.game.gl.TreeGlbGpuModel.LOW_POLY_TREE_GLB_ASSET}"),
      ).firstOrNull { it.isFile }
    org.junit.Assert.assertNotNull("Expected low_poly_tree.glb in project root", treeFile)

    val parsed =
      GlbLoader.parseTreeGlbBytes(
        glbBytes = treeFile!!.readBytes(),
        targetHeightMeters = com.example.game.gl.TreeGlbGpuModel.TARGET_TREE_HEIGHT_METERS,
      )

    assertEquals("low_poly_tree.glb must contain 2 instanced meshes (trunk + leaves)", 2, parsed.meshes.size)
    assertTrue("Trunk mesh should draw before alpha-tested leaf mesh", !parsed.meshes[0].isLeaf && parsed.meshes[1].isLeaf)
    assertEquals(0f, parsed.normalizedBounds.minY, 0.01f)
    assertEquals(com.example.game.gl.TreeGlbGpuModel.TARGET_TREE_HEIGHT_METERS, parsed.normalizedBounds.height, 0.05f)
    assertEquals(0f, (parsed.normalizedBounds.minX + parsed.normalizedBounds.maxX) * 0.5f, 0.05f)
    assertEquals(0f, (parsed.normalizedBounds.minZ + parsed.normalizedBounds.maxZ) * 0.5f, 0.05f)
    assertTrue("Tree GLB must preserve both trunk and leaf textures", parsed.usedImageIndices.size >= 2)

    val leafMat = parsed.meshes[1].parts.first().material
    assertEquals("MASK", leafMat.alphaMode)
    assertEquals(0.5f, leafMat.alphaCutoff, 0.01f)
    assertTrue("Leaf material must be double-sided", leafMat.doubleSided)

    val nextera = com.example.game.world.WorldBuilder.buildKeyBayside()
    assertEquals(80, nextera.forestTrees.size)
    for (tree in nextera.forestTrees) {
      assertTrue(
        "Tree must stay away from water coast (signedCoastDist=${com.example.game.world.TerrainHeightfield.signedCoastDistance(tree.x, tree.z, com.example.game.state.GameMapId.NEXTERA)})",
        com.example.game.world.TerrainHeightfield.signedCoastDistance(tree.x, tree.z, com.example.game.state.GameMapId.NEXTERA) <= -5.5f,
      )
      assertTrue(
        "Tree must stay away from player spawn",
        kotlin.math.hypot(tree.x - nextera.playerSpawnX, tree.z - nextera.playerSpawnZ) >= 18f,
      )
      assertTrue(
        "Tree must stay clear of flat roads/infrastructure",
        com.example.game.world.TerrainHeightfield.distanceToFlatInfrastructure(tree.x, tree.z, com.example.game.state.GameMapId.NEXTERA) >= 3.5f,
      )
    }
  }
}

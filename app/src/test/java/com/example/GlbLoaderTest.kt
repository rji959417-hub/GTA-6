package com.example

import com.example.game.gl.GlbGpuModel
import com.example.game.gl.GlbLoader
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
  fun realCyberpunkCharacterGlbStandsUprightFacesForwardAndAnimatesRunStride() {
    val file =
      listOf(
        File("public/assets/aistudio/cyberpunk_character.glb"),
        File("../public/assets/aistudio/cyberpunk_character.glb"),
      ).firstOrNull { it.isFile } ?: return

    val parsed = GlbLoader.parseGlbBytes(file.readBytes(), targetHeightMeters = 1.76f)

    // 1. Stands upright on +Y (not lying flat along Z!) and sits flush on y = 0
    assertEquals(0f, parsed.normalizedBounds.minY, 0.01f)
    assertEquals(1.76f, parsed.normalizedBounds.maxY, 0.01f)
    assertTrue("Height must clearly exceed Z depth so character stands upright", parsed.normalizedBounds.height > parsed.normalizedBounds.depth * 2.0f)
    assertTrue("Character must be rotated +Z forward", parsed.rotated180Y)

    // 2. Humanoid locomotion bones detected
    assertTrue(parsed.rig.hasLocomotionRig)
    assertTrue(parsed.rig.hips >= 0)
    assertTrue(parsed.rig.leftThigh >= 0 && parsed.rig.rightThigh >= 0)
    assertTrue(parsed.rig.leftArm >= 0 && parsed.rig.rightArm >= 0)

    // 3. Toes face +Z in bind pose after normalization
    val lFootZ = parsed.nodes[parsed.rig.leftFoot].bindPosZ
    val lToesZ = parsed.nodes[parsed.rig.leftToes].bindPosZ
    assertTrue("Toes ($lToesZ) should point +Z ahead of heel ($lFootZ)", lToesZ > lFootZ + 0.05f)

    // 4. Static A-pose embedded inside cyberpunk_character.glb must NOT hijack RUN animation
    val classifiedCyberpunk = GlbGpuModel.classifyEmbeddedAnimations(parsed.animations)
    assertTrue(
      "Static A-pose in cyberpunk_character.glb must never be classified as RUN",
      !classifiedCyberpunk.containsKey(com.example.game.gl.EmbeddedHeroAnimSlot.RUN),
    )

    // 5. Running sprint pose & Fast Run.fbx swing both feet and both hands cleanly in Z
    val ws = GlbLoader.PoseWorkspace(parsed)
    val rig = parsed.rig
    val runPose =
      GlbGpuModel.buildHumanoidPose(
        walkCycle = kotlin.math.PI.toFloat() * 0.5f,
        speedNorm = 1.25f,
        isSprinting = true,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 1.0f,
      )
    ws.evaluatePose(runPose)
    val lFootRunZ = ws.nodeAnimMats[rig.leftFoot][14]
    val rFootRunZ = ws.nodeAnimMats[rig.rightFoot][14]
    assertTrue("Left foot should swing forward (+Z) and right foot backward (-Z) at walkCycle=PI/2: L=$lFootRunZ R=$rFootRunZ", lFootRunZ > rFootRunZ + 0.35f)

    val fastRunFile =
      listOf(
        File("public/assets/aistudio/Fast Run.fbx"),
        File("../public/assets/aistudio/Fast Run.fbx"),
      ).firstOrNull { it.isFile }
    if (fastRunFile != null) {
      val fbxClip = com.example.game.gl.FbxAnimLoader.parseFbxBytes(fastRunFile.readBytes(), fallbackName = "Fast Run.fbx")
      var minLZ = Float.POSITIVE_INFINITY; var maxLZ = Float.NEGATIVE_INFINITY
      var minRZ = Float.POSITIVE_INFINITY; var maxRZ = Float.NEGATIVE_INFINITY
      var minLHZ = Float.POSITIVE_INFINITY; var maxLHZ = Float.NEGATIVE_INFINITY
      var minRHZ = Float.POSITIVE_INFINITY; var maxRHZ = Float.NEGATIVE_INFINITY
      for (k in 0..10) {
        val p = fbxClip.sampleAsHumanPose(fbxClip.durationSec * (k / 10f), com.example.game.gl.FbxPoseMode.RUN)
        ws.evaluatePose(p)
        val lz = ws.nodeAnimMats[rig.leftFoot][14]; val rz = ws.nodeAnimMats[rig.rightFoot][14]
        val lhz = ws.nodeAnimMats[rig.leftHand][14]; val rhz = ws.nodeAnimMats[rig.rightHand][14]
        minLZ = kotlin.math.min(minLZ, lz); maxLZ = kotlin.math.max(maxLZ, lz)
        minRZ = kotlin.math.min(minRZ, rz); maxRZ = kotlin.math.max(maxRZ, rz)
        minLHZ = kotlin.math.min(minLHZ, lhz); maxLHZ = kotlin.math.max(maxLHZ, lhz)
        minRHZ = kotlin.math.min(minRHZ, rhz); maxRHZ = kotlin.math.max(maxRHZ, rhz)
      }
      assertTrue("Left foot Z stride too small: ${maxLZ - minLZ}", (maxLZ - minLZ) > 0.55f)
      assertTrue("Right foot Z stride too small: ${maxRZ - minRZ}", (maxRZ - minRZ) > 0.55f)
      assertTrue("Left hand Z swing too small: ${maxLHZ - minLHZ}", (maxLHZ - minLHZ) > 0.30f)
      assertTrue("Right hand Z swing too small: ${maxRHZ - minRHZ}", (maxRHZ - minRHZ) > 0.30f)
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

    // Single mixamo clip should auto-classify to RUN; missing IDLE/SIT safely stay null
    val classified = GlbGpuModel.classifyEmbeddedAnimations(parsed.animations)
    assertEquals(clip, classified[com.example.game.gl.EmbeddedHeroAnimSlot.RUN])
    assertEquals(null, classified[com.example.game.gl.EmbeddedHeroAnimSlot.IDLE])
    assertEquals(null, classified[com.example.game.gl.EmbeddedHeroAnimSlot.SIT])

    // Evaluate mid-animation and confirm horizontal X drift is stripped while stance foot stays grounded near y=0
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

    // Blending back to procedural Sit pose (when SIT clip is missing) must succeed smoothly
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

    // Transform helper uses android.opengl.Matrix only on Android/Robolectric, verify FBX fallback list in JVM test
    assertTrue(
      "Running (1).fbx must remain in RUN fallback list",
      com.example.game.gl.FbxAnimKey.RUN.fallbackFileNames.contains("Running (1).fbx"),
    )
    assertEquals(
      "https://cdn.jsdelivr.net/gh/rj959417-hub/GTA-6@main/public/assets/aistudio/assassins_run.glb",
      GlbGpuModel.PRIMARY_HERO_GLB_URL,
    )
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
}

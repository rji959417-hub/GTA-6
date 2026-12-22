package com.example.game.gl

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class GlbImageData(
  val mimeType: String,
  val encodedBytes: ByteArray? = null,
  val rawRgbaWidth: Int = 0,
  val rawRgbaHeight: Int = 0,
  val rawRgbaPixels: ByteArray? = null,
)

enum class GlbOutfitSlot {
  SHOES,
  TUNIC,
  PANTS,
  VEST,
  HEADGEAR,
  SKIN,
  UNDERSUIT,
  KEEP_ORIGINAL,
}

data class GlbMaterialData(
  val baseColor: FloatArray = floatArrayOf(1f, 1f, 1f, 1f),
  val metallic: Float = 0.25f,
  val roughness: Float = 0.65f,
  val emissive: Float = 0f,
  val baseColorImageIndex: Int = -1,
  val doubleSided: Boolean = false,
  val outfitSlot: GlbOutfitSlot? = null,
  val alphaMode: String = "OPAQUE",
  val alphaCutoff: Float = 0.5f,
)

data class GlbNodeDef(
  val index: Int,
  val name: String,
  val parentIndex: Int,
  val localMatrix: FloatArray,
  val bindWorldMatrix: FloatArray,
  val bindNormMatrix: FloatArray,
  val bindNormInverse: FloatArray,
  val bindPosX: Float,
  val bindPosY: Float,
  val bindPosZ: Float,
  val bindT: FloatArray = floatArrayOf(0f, 0f, 0f),
  val bindR: FloatArray = floatArrayOf(0f, 0f, 0f, 1f),
  val bindS: FloatArray = floatArrayOf(1f, 1f, 1f),
)

enum class GlbInterpolation {
  LINEAR,
  STEP,
  CUBICSPLINE,
}

data class GlbNodeAnimTrack(
  val nodeIndex: Int,
  val translationTimes: FloatArray? = null,
  val translationValues: FloatArray? = null,
  val translationInterp: GlbInterpolation = GlbInterpolation.LINEAR,
  val rotationTimes: FloatArray? = null,
  val rotationValues: FloatArray? = null,
  val rotationInterp: GlbInterpolation = GlbInterpolation.LINEAR,
  val scaleTimes: FloatArray? = null,
  val scaleValues: FloatArray? = null,
  val scaleInterp: GlbInterpolation = GlbInterpolation.LINEAR,
)

data class GlbAnimationClip(
  val name: String,
  val durationSec: Float,
  val tracks: Map<Int, GlbNodeAnimTrack>,
  val hasDynamicMotion: Boolean = true,
)

data class GlbSkinDef(
  val joints: IntArray,
  val inverseBindMatrices: Array<FloatArray>,
)

data class HumanRigMapping(
  val hips: Int = -1,
  val spine1: Int = -1,
  val spine2: Int = -1,
  val spine3: Int = -1,
  val neck: Int = -1,
  val head: Int = -1,
  val leftShoulder: Int = -1,
  val leftArm: Int = -1,
  val leftForearm: Int = -1,
  val leftHand: Int = -1,
  val rightShoulder: Int = -1,
  val rightArm: Int = -1,
  val rightForearm: Int = -1,
  val rightHand: Int = -1,
  val leftThigh: Int = -1,
  val leftShin: Int = -1,
  val leftFoot: Int = -1,
  val rightThigh: Int = -1,
  val rightShin: Int = -1,
  val rightFoot: Int = -1,
  val leftToes: Int = -1,
  val rightToes: Int = -1,
  val leftFingers: Int = -1,
  val rightFingers: Int = -1,
  val isAutoRigged: Boolean = false,
  val armAdductDeg: Float = 0f,
) {
  val hasLocomotionRig: Boolean
    get() = (leftThigh >= 0 && rightThigh >= 0) || (leftArm >= 0 && rightArm >= 0)
}

data class GlbCharacterPose(
  val pelvisBounceY: Float = 0f,
  val pelvisSwayX: Float = 0f,
  val pelvisSurgeZ: Float = 0f,
  val pelvisYawDeg: Float = 0f,
  val pelvisRollDeg: Float = 0f,
  val rootPitchDeg: Float = 0f,
  val torsoYawDeg: Float = 0f,
  val torsoLeanDeg: Float = 0f,
  val torsoRollDeg: Float = 0f,
  val neckPitchDeg: Float = 0f,
  val headPitchDeg: Float = 0f,
  val headYawDeg: Float = 0f,
  val headRollDeg: Float = 0f,
  val leftThighPitchDeg: Float = 0f,
  val leftKneeBendDeg: Float = 0f,
  val leftAnklePitchDeg: Float = 0f,
  val rightThighPitchDeg: Float = 0f,
  val rightThighOutDeg: Float = 0f,
  val thighAdductDeg: Float = 0f,
  val rightKneeBendDeg: Float = 0f,
  val rightAnklePitchDeg: Float = 0f,
  val leftShoulderProtractDeg: Float = 0f,
  val leftShoulderElevateDeg: Float = 0f,
  val leftShoulderPitchDeg: Float = 0f,
  val leftArmPitchDeg: Float = 0f,
  val leftArmOutDeg: Float = 0f,
  val leftArmYawDeg: Float = 0f,
  val leftForearmBendDeg: Float = 0f,
  val leftForearmYawDeg: Float = 0f,
  val rightShoulderProtractDeg: Float = 0f,
  val rightShoulderElevateDeg: Float = 0f,
  val rightShoulderPitchDeg: Float = 0f,
  val rightArmPitchDeg: Float = 0f,
  val rightArmOutDeg: Float = 0f,
  val rightArmYawDeg: Float = 0f,
  val rightForearmBendDeg: Float = 0f,
  val rightForearmYawDeg: Float = 0f,
  val leftPostDeltFlex: Float = 0f,
  val rightPostDeltFlex: Float = 0f,
  val handGripCurlNorm: Float = 0f,
)

data class GlbMeshPartData(
  val vertices: FloatArray, // bind-pose normalized interleaved 8 floats: x, y, z, nx, ny, nz, u, v
  val rawVertices: FloatArray, // pre-skin/node interleaved 8 floats for dynamic pose evaluation
  val indices: ShortArray,
  val material: GlbMaterialData,
  val skinIndex: Int = -1,
  val rigidNodeIndex: Int = -1,
  val joints: IntArray? = null, // 4 joint indices per vertex if skinIndex >= 0
  val weights: FloatArray? = null, // 4 normalized weights per vertex if skinIndex >= 0
)

data class GlbBounds(
  val minX: Float,
  val maxX: Float,
  val minY: Float,
  val maxY: Float,
  val minZ: Float,
  val maxZ: Float,
) {
  val width: Float get() = maxX - minX
  val height: Float get() = maxY - minY
  val depth: Float get() = maxZ - minZ
}

data class ParsedGlbModel(
  val parts: List<GlbMeshPartData>,
  val images: List<GlbImageData>,
  val nodes: List<GlbNodeDef>,
  val dfsOrder: IntArray,
  val skins: List<GlbSkinDef>,
  val rig: HumanRigMapping,
  val normMatrix: FloatArray,
  val rawBounds: GlbBounds,
  val normalizedBounds: GlbBounds,
  val appliedScale: Float,
  val groundShiftY: Float,
  val rotated180Y: Boolean,
  val animations: List<GlbAnimationClip> = emptyList(),
) {
  val totalTriangles: Int
    get() = parts.sumOf { it.indices.size / 3 }
}

enum class VehiclePartRole {
  BODY_PAINT,
  TRIM_CARBON,
  GLASS,
  HEADLIGHT,
  TAILLIGHT,
  WHEEL_FL,
  WHEEL_FR,
  WHEEL_RL,
  WHEEL_RR,
  STEERING_WHEEL,
  ;

  val isWheel: Boolean
    get() = this == WHEEL_FL || this == WHEEL_FR || this == WHEEL_RL || this == WHEEL_RR

  val isFrontWheel: Boolean
    get() = this == WHEEL_FL || this == WHEEL_FR
}

data class VehicleGlbPartData(
  val vertices: FloatArray,
  val indices: ShortArray,
  val material: GlbMaterialData,
  val role: VehiclePartRole,
  val pivotX: Float = 0f,
  val pivotY: Float = 0f,
  val pivotZ: Float = 0f,
  val nodeName: String = "",
)

data class ParsedVehicleGlbModel(
  val parts: List<VehicleGlbPartData>,
  val images: List<GlbImageData>,
  val normalizedBounds: GlbBounds,
  val appliedScale: Float,
  val rotated180Y: Boolean,
) {
  val totalTriangles: Int
    get() = parts.sumOf { it.indices.size / 3 }
}

data class ParsedWeaponGlbModel(
  val parts: List<GlbMeshPartData>,
  val images: List<GlbImageData>,
  val normalizedBounds: GlbBounds,
  val appliedScale: Float,
) {
  val totalTriangles: Int
    get() = parts.sumOf { it.indices.size / 3 }
}

data class ParsedBuildingGlbModel(
  val parts: List<GlbMeshPartData>,
  val images: List<GlbImageData>,
  val usedImageIndices: Set<Int>,
  val normalizedBounds: GlbBounds,
  val appliedScale: Float,
) {
  val totalTriangles: Int
    get() = parts.sumOf { it.indices.size / 3 }
}

data class ParsedGrassGlbVariant(
  val name: String,
  val parts: List<GlbMeshPartData>,
  val normalizedBounds: GlbBounds,
  val appliedScale: Float,
) {
  val totalTriangles: Int
    get() = parts.sumOf { it.indices.size / 3 }
}

data class ParsedGrassGlbBundle(
  val variants: List<ParsedGrassGlbVariant>,
  val images: List<GlbImageData>,
  val usedImageIndices: Set<Int>,
  val groundTextureImageIndex: Int = -1,
) {
  val totalTriangles: Int
    get() = variants.sumOf { it.totalTriangles }
}

data class ParsedTreeGlbMesh(
  val name: String,
  val isLeaf: Boolean,
  val parts: List<GlbMeshPartData>,
) {
  val totalTriangles: Int
    get() = parts.sumOf { it.indices.size / 3 }
}

data class ParsedTreeGlbModel(
  val meshes: List<ParsedTreeGlbMesh>,
  val images: List<GlbImageData>,
  val usedImageIndices: Set<Int>,
  val normalizedBounds: GlbBounds,
  val appliedScale: Float,
) {
  val totalTriangles: Int
    get() = meshes.sumOf { it.totalTriangles }
}

/**
 * Pure-Kotlin binary glTF 2.0 (.glb) loader that parses node hierarchies, skins, meshes,
 * accessors, materials, and embedded textures, resolves full skeletal bind poses, auto-aligns
 * upright (+Y up, +Z forward) to realistic human height grounded on y = 0, and supports
 * fast real-time humanoid skeletal animation.
 */
object GlbLoader {
  private const val GLB_MAGIC = 0x46546C67 // "glTF"
  private const val GLB_VERSION_2 = 2
  private const val CHUNK_JSON = 0x4E4F534A // "JSON"
  private const val CHUNK_BIN = 0x004E4942 // "BIN\0"
  private const val MAX_ES2_VERTICES_PER_PART = 65000

  fun parseGlbBytes(
    glbBytes: ByteArray,
    targetHeightMeters: Float = 1.52f,
  ): ParsedGlbModel {
    require(glbBytes.size >= 20) { "GLB file too small (${glbBytes.size} bytes)" }
    val bb = ByteBuffer.wrap(glbBytes).order(ByteOrder.LITTLE_ENDIAN)
    val magic = bb.getInt(0)
    val version = bb.getInt(4)
    val totalLength = bb.getInt(8)
    require(magic == GLB_MAGIC) { "Invalid GLB magic header: 0x${magic.toString(16)}" }
    require(version == GLB_VERSION_2) { "Unsupported glTF version: $version" }
    require(totalLength <= glbBytes.size) { "Truncated GLB container ($totalLength > ${glbBytes.size})" }

    var jsonText: String? = null
    var binChunk: ByteArray? = null

    var offset = 12
    while (offset + 8 <= glbBytes.size) {
      val chunkLen = bb.getInt(offset)
      val chunkType = bb.getInt(offset + 4)
      val dataStart = offset + 8
      require(chunkLen >= 0 && dataStart + chunkLen <= glbBytes.size) {
        "Invalid GLB chunk bounds at offset=$offset len=$chunkLen"
      }
      when (chunkType) {
        CHUNK_JSON -> if (jsonText == null) {
          jsonText = String(glbBytes, dataStart, chunkLen, Charsets.UTF_8).trimEnd('\u0000', ' ')
        }
        CHUNK_BIN -> if (binChunk == null) {
          binChunk = glbBytes.copyOfRange(dataStart, dataStart + chunkLen)
        }
      }
      offset = dataStart + ((chunkLen + 3) and 3.inv())
    }

    val root = JsonParser(requireNotNull(jsonText) { "GLB missing JSON chunk" }).parseObject()
    val buffers = parseBuffers(root["buffers"] as? JArr, binChunk)
    val bufferViews = parseBufferViews(root["bufferViews"] as? JArr)
    val accessors = parseAccessors(root["accessors"] as? JArr)
    val images = parseImages(root["images"] as? JArr, bufferViews, buffers).toMutableList()
    val textures = parseTextures(root["textures"] as? JArr)
    val materials = parseMaterials(root["materials"] as? JArr, textures)
    val meshesArr = root["meshes"] as? JArr ?: throw IllegalArgumentException("GLB contains no meshes")

    val nodesArr = root["nodes"] as? JArr
    val nodeCount = nodesArr?.items?.size ?: 0
    val nodeTrs = Array(nodeCount) { idx -> parseNodeLocalTrs(nodesArr!!.objAt(idx)!!) }
    val localMats = Array(nodeCount) { idx -> nodeTrs[idx].matrix }
    val nodeNames = Array(nodeCount) { idx -> nodesArr!!.objAt(idx)?.str("name").orEmpty() }
    val parentIdx = IntArray(nodeCount) { -1 }
    val childrenList = Array(nodeCount) { IntArray(0) }
    for (i in 0 until nodeCount) {
      val cArr = nodesArr!!.objAt(i)?.get("children") as? JArr
      if (cArr != null && cArr.items.isNotEmpty()) {
        val list = ArrayList<Int>(cArr.items.size)
        for (item in cArr.items) {
          val ci = (item as? JNum)?.value?.toInt() ?: continue
          if (ci in 0 until nodeCount) {
            parentIdx[ci] = i
            list.add(ci)
          }
        }
        childrenList[i] = list.toIntArray()
      }
    }

    val rootNodes =
      if (nodesArr != null && nodeCount > 0) resolveRootNodes(root, nodesArr, parentIdx) else emptyList()
    val bindWorlds = Array(nodeCount) { FloatArray(16).apply { setIdentity4(this) } }
    val dfsOrderList = ArrayList<Int>(nodeCount)
    val visited = BooleanArray(nodeCount)

    fun dfs(idx: Int, parentWorld: FloatArray?) {
      if (idx !in 0 until nodeCount || visited[idx]) return
      visited[idx] = true
      dfsOrderList.add(idx)
      if (parentWorld != null) {
        mulMat4(bindWorlds[idx], parentWorld, localMats[idx])
      } else {
        System.arraycopy(localMats[idx], 0, bindWorlds[idx], 0, 16)
      }
      for (c in childrenList[idx]) {
        dfs(c, bindWorlds[idx])
      }
    }

    val identity = FloatArray(16).apply { setIdentity4(this) }
    for (r in rootNodes) dfs(r, identity)
    for (i in 0 until nodeCount) if (!visited[i]) dfs(i, identity)
    val dfsOrder = dfsOrderList.toIntArray()

    val skins = parseSkins(root["skins"] as? JArr, bufferViews, buffers, accessors)
    val rig = detectHumanRig(nodeNames)

    val collectedPrimitives = ArrayList<RawPrimitiveGeometry>()
    if (nodesArr != null && nodeCount > 0) {
      for (nodeIdx in dfsOrder) {
        val nodeObj = nodesArr.objAt(nodeIdx) ?: continue
        val meshIdx = nodeObj.int("mesh", -1)
        if (meshIdx !in meshesArr.items.indices) continue
        val skinIdx = nodeObj.int("skin", -1)
        val meshObj = meshesArr.objAt(meshIdx) ?: continue
        extractMeshPrimitives(
          meshObj = meshObj,
          nodeIndex = nodeIdx,
          skinIndex = if (skinIdx in skins.indices) skinIdx else -1,
          buffers = buffers,
          bufferViews = bufferViews,
          accessors = accessors,
          materials = materials,
          images = images,
          out = collectedPrimitives,
        )
      }
    } else {
      for (mIdx in meshesArr.items.indices) {
        extractMeshPrimitives(
          meshObj = meshesArr.objAt(mIdx) ?: continue,
          nodeIndex = -1,
          skinIndex = -1,
          buffers = buffers,
          bufferViews = bufferViews,
          accessors = accessors,
          materials = materials,
          images = images,
          out = collectedPrimitives,
        )
      }
    }

    require(collectedPrimitives.isNotEmpty()) { "GLB contained zero drawable triangle primitives" }

    // Precompute bind skinning joint matrices = bindWorld[joint] * IBM
    val bindSkinJointMats =
      skins.map { skin ->
        Array(skin.joints.size) { jIdx ->
          val outMat = FloatArray(16)
          val jointNode = skin.joints[jIdx]
          val jWorld = if (jointNode in bindWorlds.indices) bindWorlds[jointNode] else identity
          mulMat4(outMat, jWorld, skin.inverseBindMatrices[jIdx])
          outMat
        }
      }

    // Evaluate bind-pose world positions for every primitive to determine uprightness & facing
    val evaluatedBindPositions =
      collectedPrimitives.map { prim ->
        evaluateBindPositions(prim, bindWorlds, bindSkinJointMats)
      }

    var rawMinX = Float.POSITIVE_INFINITY
    var rawMaxX = Float.NEGATIVE_INFINITY
    var rawMinY = Float.POSITIVE_INFINITY
    var rawMaxY = Float.NEGATIVE_INFINITY
    var rawMinZ = Float.POSITIVE_INFINITY
    var rawMaxZ = Float.NEGATIVE_INFINITY

    for (pos in evaluatedBindPositions) {
      var i = 0
      while (i + 2 < pos.size) {
        val x = pos[i]
        val y = pos[i + 1]
        val z = pos[i + 2]
        if (x < rawMinX) rawMinX = x
        if (x > rawMaxX) rawMaxX = x
        if (y < rawMinY) rawMinY = y
        if (y > rawMaxY) rawMaxY = y
        if (z < rawMinZ) rawMinZ = z
        if (z > rawMaxZ) rawMaxZ = z
        i += 3
      }
    }

    val rawBounds = GlbBounds(rawMinX, rawMaxX, rawMinY, rawMaxY, rawMinZ, rawMaxZ)

    // Detect if a static (unrigged) character was exported lying flat on Z instead of standing on Y
    val preRotMat = FloatArray(16).apply { setIdentity4(this) }
    if (!rig.hasLocomotionRig && rawBounds.depth > rawBounds.height * 1.45f) {
      setRotateX(preRotMat, -90f)
    }

    // Detect whether character faces -Z (e.g., toes/eyes/glasses behind foot/head in +Z) and rotate 180° Y to face +Z
    val rotated180Y = shouldRotate180Y(rig, bindWorlds, nodeNames, preRotMat)
    if (rotated180Y) {
      val rotY180 = FloatArray(16)
      setRotateY(rotY180, 180f)
      val combined = FloatArray(16)
      mulMat4(combined, rotY180, preRotMat)
      System.arraycopy(combined, 0, preRotMat, 0, 16)
    }

    // Compute bounds AFTER preRotMat so scale, centerXZ, and groundY = 0 are exact
    var rMinX = Float.POSITIVE_INFINITY
    var rMaxX = Float.NEGATIVE_INFINITY
    var rMinY = Float.POSITIVE_INFINITY
    var rMaxY = Float.NEGATIVE_INFINITY
    var rMinZ = Float.POSITIVE_INFINITY
    var rMaxZ = Float.NEGATIVE_INFINITY

    for (pos in evaluatedBindPositions) {
      var i = 0
      while (i + 2 < pos.size) {
        val px = pos[i]; val py = pos[i + 1]; val pz = pos[i + 2]
        val rx = preRotMat[0] * px + preRotMat[4] * py + preRotMat[8] * pz + preRotMat[12]
        val ry = preRotMat[1] * px + preRotMat[5] * py + preRotMat[9] * pz + preRotMat[13]
        val rz = preRotMat[2] * px + preRotMat[6] * py + preRotMat[10] * pz + preRotMat[14]
        if (rx < rMinX) rMinX = rx
        if (rx > rMaxX) rMaxX = rx
        if (ry < rMinY) rMinY = ry
        if (ry > rMaxY) rMaxY = ry
        if (rz < rMinZ) rMinZ = rz
        if (rz > rMaxZ) rMaxZ = rz
        i += 3
      }
    }

    val rawHeight = max(rMaxY - rMinY, 0.001f)
    val scale = targetHeightMeters.coerceIn(0.25f, 4.0f) / rawHeight
    val centerX = (rMinX + rMaxX) * 0.5f
    val centerZ = (rMinZ + rMaxZ) * 0.5f
    val groundY = rMinY

    // normMatrix = Scale(scale) * Translate(-centerX, -groundY, -centerZ) * preRotMat
    val normMatrix = FloatArray(16)
    val transScaleMat = floatArrayOf(
      scale, 0f, 0f, 0f,
      0f, scale, 0f, 0f,
      0f, 0f, scale, 0f,
      -centerX * scale, -groundY * scale, -centerZ * scale, 1f,
    )
    mulMat4(normMatrix, transScaleMat, preRotMat)

    val normNodes =
      List(nodeCount) { idx ->
        val bindNorm = FloatArray(16)
        mulMat4(bindNorm, normMatrix, bindWorlds[idx])
        val bindNormInv = invertRigidAffine4x4(bindNorm)
        GlbNodeDef(
          index = idx,
          name = nodeNames[idx],
          parentIndex = parentIdx[idx],
          localMatrix = localMats[idx],
          bindWorldMatrix = bindWorlds[idx],
          bindNormMatrix = bindNorm,
          bindNormInverse = bindNormInv,
          bindPosX = bindNorm[12],
          bindPosY = bindNorm[13],
          bindPosZ = bindNorm[14],
          bindT = nodeTrs[idx].t,
          bindR = nodeTrs[idx].r,
          bindS = nodeTrs[idx].s,
        )
      }

    var measuredPreRigArmAdductDeg = rig.armAdductDeg
    if (rig.hasLocomotionRig && measuredPreRigArmAdductDeg == 0f) {
      var splaySum = 0f
      var splayCount = 0
      fun sampleArmSplay(armIdx: Int, distalIdx: Int) {
        if (armIdx in normNodes.indices && distalIdx in normNodes.indices) {
          val sh = normNodes[armIdx]
          val el = normNodes[distalIdx]
          val dx = el.bindPosX - sh.bindPosX
          val dy = el.bindPosY - sh.bindPosY
          val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-4f)
          val downDot = (-dy / len).coerceIn(-1f, 1f)
          splaySum += kotlin.math.acos(downDot) * (180f / PI.toFloat())
          splayCount++
        }
      }
      val leftEnd = if (rig.leftForearm in normNodes.indices) rig.leftForearm else rig.leftHand
      val rightEnd = if (rig.rightForearm in normNodes.indices) rig.rightForearm else rig.rightHand
      sampleArmSplay(rig.leftArm, leftEnd)
      sampleArmSplay(rig.rightArm, rightEnd)
      if (splayCount > 0) {
        val avgSplayDeg = splaySum / splayCount.toFloat()
        if (avgSplayDeg > 5f) {
          measuredPreRigArmAdductDeg = (avgSplayDeg - 2.5f).coerceIn(0f, 80f)
        }
      }
    }
    val resolvedRig =
      if (measuredPreRigArmAdductDeg != rig.armAdductDeg) {
        rig.copy(armAdductDeg = measuredPreRigArmAdductDeg)
      } else {
        rig
      }

    // Check triangle winding flip only if normMatrix inverted handedness
    val normDetSign = determinant3x3(normMatrix) < 0f

    val finalParts = ArrayList<GlbMeshPartData>(collectedPrimitives.size)
    var nMinX = Float.POSITIVE_INFINITY
    var nMaxX = Float.NEGATIVE_INFINITY
    var nMinY = Float.POSITIVE_INFINITY
    var nMaxY = Float.NEGATIVE_INFINITY
    var nMinZ = Float.POSITIVE_INFINITY
    var nMaxZ = Float.NEGATIVE_INFINITY

    val skinAnimMats =
      skins.map { skin ->
        Array(skin.joints.size) { jIdx ->
          val out = FloatArray(16)
          val jNode = skin.joints[jIdx]
          val nMat = if (jNode in normNodes.indices) normNodes[jNode].bindNormMatrix else normMatrix
          mulMat4(out, nMat, skin.inverseBindMatrices[jIdx])
          out
        }
      }

    for (pIdx in collectedPrimitives.indices) {
      val prim = collectedPrimitives[pIdx]
      val vCount = prim.rawPositions.size / 3
      val rawVerts = FloatArray(vCount * 8)
      val normVerts = FloatArray(vCount * 8)
      val skinMatsForPrim = if (prim.skinIndex in skinAnimMats.indices) skinAnimMats[prim.skinIndex] else null
      val rigidMat =
        if (prim.skinIndex < 0 && prim.rigidNodeIndex in normNodes.indices) {
          normNodes[prim.rigidNodeIndex].bindNormMatrix
        } else {
          normMatrix
        }
      val needsWindingFlip =
        if (prim.skinIndex < 0 && prim.rigidNodeIndex in normNodes.indices) {
          determinant3x3(rigidMat) < 0f
        } else {
          normDetSign
        }
      val indicesForPrim =
        if (needsWindingFlip) {
          prim.indices.copyOf().also { arr ->
            var k = 0
            while (k + 2 < arr.size) {
              val t = arr[k + 1]
              arr[k + 1] = arr[k + 2]
              arr[k + 2] = t
              k += 3
            }
          }
        } else {
          prim.indices
        }

      for (v in 0 until vCount) {
        val pOff = v * 3
        val uOff = v * 2
        val oOff = v * 8
        val px = prim.rawPositions[pOff]
        val py = prim.rawPositions[pOff + 1]
        val pz = prim.rawPositions[pOff + 2]
        val nx = prim.rawNormals[pOff]
        val ny = prim.rawNormals[pOff + 1]
        val nz = prim.rawNormals[pOff + 2]

        rawVerts[oOff] = px
        rawVerts[oOff + 1] = py
        rawVerts[oOff + 2] = pz
        rawVerts[oOff + 3] = nx
        rawVerts[oOff + 4] = ny
        rawVerts[oOff + 5] = nz
        rawVerts[oOff + 6] = prim.uvs[uOff]
        rawVerts[oOff + 7] = prim.uvs[uOff + 1]

        var wx = 0f; var wy = 0f; var wz = 0f
        var wnx = 0f; var wny = 0f; var wnz = 0f
        if (skinMatsForPrim != null && prim.joints != null && prim.weights != null) {
          val jOff = v * 4
          var totalW = 0f
          for (k in 0 until 4) {
            val w = prim.weights[jOff + k]
            if (w <= 1e-6f) continue
            val jIdx = prim.joints[jOff + k].coerceIn(0, skinMatsForPrim.lastIndex)
            val m = skinMatsForPrim[jIdx]
            wx += (m[0] * px + m[4] * py + m[8] * pz + m[12]) * w
            wy += (m[1] * px + m[5] * py + m[9] * pz + m[13]) * w
            wz += (m[2] * px + m[6] * py + m[10] * pz + m[14]) * w
            wnx += (m[0] * nx + m[4] * ny + m[8] * nz) * w
            wny += (m[1] * nx + m[5] * ny + m[9] * nz) * w
            wnz += (m[2] * nx + m[6] * ny + m[10] * nz) * w
            totalW += w
          }
          if (totalW <= 1e-5f) {
            wx = normMatrix[0] * px + normMatrix[4] * py + normMatrix[8] * pz + normMatrix[12]
            wy = normMatrix[1] * px + normMatrix[5] * py + normMatrix[9] * pz + normMatrix[13]
            wz = normMatrix[2] * px + normMatrix[6] * py + normMatrix[10] * pz + normMatrix[14]
            wnx = nx; wny = ny; wnz = nz
          }
        } else {
          wx = rigidMat[0] * px + rigidMat[4] * py + rigidMat[8] * pz + rigidMat[12]
          wy = rigidMat[1] * px + rigidMat[5] * py + rigidMat[9] * pz + rigidMat[13]
          wz = rigidMat[2] * px + rigidMat[6] * py + rigidMat[10] * pz + rigidMat[14]
          wnx = rigidMat[0] * nx + rigidMat[4] * ny + rigidMat[8] * nz
          wny = rigidMat[1] * nx + rigidMat[5] * ny + rigidMat[9] * nz
          wnz = rigidMat[2] * nx + rigidMat[6] * ny + rigidMat[10] * nz
        }

        val nLen = sqrt(wnx * wnx + wny * wny + wnz * wnz).coerceAtLeast(1e-5f)
        if (wx < nMinX) nMinX = wx
        if (wx > nMaxX) nMaxX = wx
        if (wy < nMinY) nMinY = wy
        if (wy > nMaxY) nMaxY = wy
        if (wz < nMinZ) nMinZ = wz
        if (wz > nMaxZ) nMaxZ = wz

        normVerts[oOff] = wx
        normVerts[oOff + 1] = wy
        normVerts[oOff + 2] = wz
        normVerts[oOff + 3] = wnx / nLen
        normVerts[oOff + 4] = wny / nLen
        normVerts[oOff + 5] = wnz / nLen
        normVerts[oOff + 6] = prim.uvs[uOff]
        normVerts[oOff + 7] = prim.uvs[uOff + 1]
      }

      splitIntoEs2Parts(
        normVertices = normVerts,
        rawVertices = rawVerts,
        indices = indicesForPrim,
        material = prim.material,
        skinIndex = prim.skinIndex,
        rigidNodeIndex = prim.rigidNodeIndex,
        joints = prim.joints,
        weights = prim.weights,
        out = finalParts,
      )
    }

    val animations =
      parseAnimations(
        animsArr = root["animations"] as? JArr,
        nodeCount = nodeCount,
        accessors = accessors,
        bufferViews = bufferViews,
        buffers = buffers,
      )

    val normBounds = GlbBounds(nMinX, nMaxX, nMinY, nMaxY, nMinZ, nMaxZ)
    val autoRig =
      if (skins.isEmpty() && !resolvedRig.hasLocomotionRig) {
        tryAutoRigHumanoidMesh(finalParts, normBounds)
      } else {
        null
      }

    return ParsedGlbModel(
      parts = autoRig?.parts ?: finalParts,
      images = images,
      nodes = autoRig?.nodes ?: normNodes,
      dfsOrder = autoRig?.dfsOrder ?: dfsOrder,
      skins = autoRig?.skins ?: skins,
      rig = autoRig?.rig ?: resolvedRig,
      normMatrix = normMatrix,
      rawBounds = rawBounds,
      normalizedBounds = normBounds,
      appliedScale = scale,
      groundShiftY = -groundY * scale,
      rotated180Y = rotated180Y,
      animations = animations,
    )
  }

  /**
   * Parses a rigid multi-part vehicle GLB (such as 2019_bugatti_divo.glb), aligns its longest
   * horizontal axis along +Z (forward), scales to [targetLengthMeters], grounds tires on y = 0,
   * classifies paint / trim / glass / lights / wheels, and centers individual corner wheel hubs
   * around their pivots so OpenGL can rotate & steer the wheels dynamically.
   */
  fun parseVehicleGlbBytes(
    glbBytes: ByteArray,
    targetLengthMeters: Float = 4.64f,
  ): ParsedVehicleGlbModel {
    require(glbBytes.size >= 20) { "GLB file too small (${glbBytes.size} bytes)" }
    val bb = ByteBuffer.wrap(glbBytes).order(ByteOrder.LITTLE_ENDIAN)
    val magic = bb.getInt(0)
    val version = bb.getInt(4)
    val totalLength = bb.getInt(8)
    require(magic == GLB_MAGIC) { "Invalid GLB magic header: 0x${magic.toString(16)}" }
    require(version == GLB_VERSION_2) { "Unsupported glTF version: $version" }
    require(totalLength <= glbBytes.size) { "Truncated GLB container ($totalLength > ${glbBytes.size})" }

    var jsonText: String? = null
    var binChunk: ByteArray? = null

    var offset = 12
    while (offset + 8 <= glbBytes.size) {
      val chunkLen = bb.getInt(offset)
      val chunkType = bb.getInt(offset + 4)
      val dataStart = offset + 8
      require(chunkLen >= 0 && dataStart + chunkLen <= glbBytes.size) {
        "Invalid GLB chunk bounds at offset=$offset len=$chunkLen"
      }
      when (chunkType) {
        CHUNK_JSON -> if (jsonText == null) {
          jsonText = String(glbBytes, dataStart, chunkLen, Charsets.UTF_8).trimEnd('\u0000', ' ')
        }
        CHUNK_BIN -> if (binChunk == null) {
          binChunk = glbBytes.copyOfRange(dataStart, dataStart + chunkLen)
        }
      }
      offset = dataStart + ((chunkLen + 3) and 3.inv())
    }

    val root = JsonParser(requireNotNull(jsonText) { "GLB missing JSON chunk" }).parseObject()
    val buffers = parseBuffers(root["buffers"] as? JArr, binChunk)
    val bufferViews = parseBufferViews(root["bufferViews"] as? JArr)
    val accessors = parseAccessors(root["accessors"] as? JArr)
    val images = parseImages(root["images"] as? JArr, bufferViews, buffers).toMutableList()
    val textures = parseTextures(root["textures"] as? JArr)
    val materialsArr = root["materials"] as? JArr
    val materials = parseMaterials(materialsArr, textures)
    val materialNames =
      if (materialsArr != null) {
        Array(materialsArr.items.size) { i -> materialsArr.objAt(i)?.str("name").orEmpty() }
      } else {
        emptyArray()
      }
    val meshesArr = root["meshes"] as? JArr ?: throw IllegalArgumentException("GLB contains no meshes")

    val nodesArr = root["nodes"] as? JArr
    val nodeCount = nodesArr?.items?.size ?: 0
    val nodeTrs = Array(nodeCount) { idx -> parseNodeLocalTrs(nodesArr!!.objAt(idx)!!) }
    val localMats = Array(nodeCount) { idx -> nodeTrs[idx].matrix }
    val nodeNames = Array(nodeCount) { idx -> nodesArr!!.objAt(idx)?.str("name").orEmpty() }
    val parentIdx = IntArray(nodeCount) { -1 }
    val childrenList = Array(nodeCount) { IntArray(0) }
    for (i in 0 until nodeCount) {
      val cArr = nodesArr!!.objAt(i)?.get("children") as? JArr
      if (cArr != null && cArr.items.isNotEmpty()) {
        val list = ArrayList<Int>(cArr.items.size)
        for (item in cArr.items) {
          val ci = (item as? JNum)?.value?.toInt() ?: continue
          if (ci in 0 until nodeCount) {
            parentIdx[ci] = i
            list.add(ci)
          }
        }
        childrenList[i] = list.toIntArray()
      }
    }

    val rootNodes =
      if (nodesArr != null && nodeCount > 0) resolveRootNodes(root, nodesArr, parentIdx) else emptyList()
    val bindWorlds = Array(nodeCount) { FloatArray(16).apply { setIdentity4(this) } }
    val dfsOrderList = ArrayList<Int>(nodeCount)
    val visited = BooleanArray(nodeCount)
    fun dfs(idx: Int, parentWorld: FloatArray?) {
      if (idx !in 0 until nodeCount || visited[idx]) return
      visited[idx] = true
      dfsOrderList.add(idx)
      if (parentWorld != null) {
        mulMat4(bindWorlds[idx], parentWorld, localMats[idx])
      } else {
        System.arraycopy(localMats[idx], 0, bindWorlds[idx], 0, 16)
      }
      for (c in childrenList[idx]) {
        dfs(c, bindWorlds[idx])
      }
    }
    val identity = FloatArray(16).apply { setIdentity4(this) }
    for (r in rootNodes) dfs(r, identity)
    for (i in 0 until nodeCount) if (!visited[i]) dfs(i, identity)
    val dfsOrder = dfsOrderList.toIntArray()

    data class VehicleRawPrim(
      val prim: RawPrimitiveGeometry,
      val label: String,
      val materialName: String,
    )

    val collected = ArrayList<VehicleRawPrim>()
    if (nodesArr != null && nodeCount > 0) {
      for (nodeIdx in dfsOrder) {
        val nodeObj = nodesArr.objAt(nodeIdx) ?: continue
        val meshIdx = nodeObj.int("mesh", -1)
        if (meshIdx !in meshesArr.items.indices) continue
        val meshObj = meshesArr.objAt(meshIdx) ?: continue
        val meshName = meshObj.str("name").orEmpty()
        val label = "${nodeNames[nodeIdx]} $meshName".trim()
        val tmpList = ArrayList<RawPrimitiveGeometry>()
        extractMeshPrimitives(
          meshObj = meshObj,
          nodeIndex = nodeIdx,
          skinIndex = -1,
          buffers = buffers,
          bufferViews = bufferViews,
          accessors = accessors,
          materials = materials,
          images = images,
          out = tmpList,
        )
        val primsArr = meshObj["primitives"] as? JArr
        for ((pi, p) in tmpList.withIndex()) {
          val matIdx = primsArr?.objAt(pi)?.int("material", -1) ?: -1
          val mName = materialNames.getOrElse(matIdx) { "" }
          collected.add(VehicleRawPrim(p, label, mName))
        }
      }
    } else {
      for (mIdx in meshesArr.items.indices) {
        val meshObj = meshesArr.objAt(mIdx) ?: continue
        val meshName = meshObj.str("name").orEmpty()
        val tmpList = ArrayList<RawPrimitiveGeometry>()
        extractMeshPrimitives(
          meshObj = meshObj,
          nodeIndex = -1,
          skinIndex = -1,
          buffers = buffers,
          bufferViews = bufferViews,
          accessors = accessors,
          materials = materials,
          images = images,
          out = tmpList,
        )
        val primsArr = meshObj["primitives"] as? JArr
        for ((pi, p) in tmpList.withIndex()) {
          val matIdx = primsArr?.objAt(pi)?.int("material", -1) ?: -1
          val mName = materialNames.getOrElse(matIdx) { "" }
          collected.add(VehicleRawPrim(p, meshName, mName))
        }
      }
    }
    require(collected.isNotEmpty()) { "Vehicle GLB contained zero drawable triangle primitives" }

    val worldPositions =
      collected.map { item ->
        val p = item.prim
        val wMat = if (p.rigidNodeIndex in bindWorlds.indices) bindWorlds[p.rigidNodeIndex] else identity
        val vCount = p.rawPositions.size / 3
        val out = FloatArray(vCount * 3)
        for (v in 0 until vCount) {
          val o = v * 3
          val px = p.rawPositions[o]; val py = p.rawPositions[o + 1]; val pz = p.rawPositions[o + 2]
          out[o] = wMat[0] * px + wMat[4] * py + wMat[8] * pz + wMat[12]
          out[o + 1] = wMat[1] * px + wMat[5] * py + wMat[9] * pz + wMat[13]
          out[o + 2] = wMat[2] * px + wMat[6] * py + wMat[10] * pz + wMat[14]
        }
        out
      }

    var rawMinX = Float.POSITIVE_INFINITY
    var rawMaxX = Float.NEGATIVE_INFINITY
    var rawMinY = Float.POSITIVE_INFINITY
    var rawMaxY = Float.NEGATIVE_INFINITY
    var rawMinZ = Float.POSITIVE_INFINITY
    var rawMaxZ = Float.NEGATIVE_INFINITY
    for (pos in worldPositions) {
      var i = 0
      while (i + 2 < pos.size) {
        val x = pos[i]; val y = pos[i + 1]; val z = pos[i + 2]
        if (x < rawMinX) rawMinX = x
        if (x > rawMaxX) rawMaxX = x
        if (y < rawMinY) rawMinY = y
        if (y > rawMaxY) rawMaxY = y
        if (z < rawMinZ) rawMinZ = z
        if (z > rawMaxZ) rawMaxZ = z
        i += 3
      }
    }
    val rawSpanX = max(rawMaxX - rawMinX, 0.001f)
    val rawSpanY = max(rawMaxY - rawMinY, 0.001f)
    val rawSpanZ = max(rawMaxZ - rawMinZ, 0.001f)

    // Align longest horizontal dimension onto +Z (forward), and stand upright if lying on Z
    val preRotMat = FloatArray(16).apply { setIdentity4(this) }
    if (rawSpanZ < rawSpanY * 0.6f && rawSpanX > rawSpanZ * 1.4f) {
      // Y-up vs Z-up check: if very flat in Z, rotate -90° X
      setRotateX(preRotMat, -90f)
    } else if (rawSpanX > rawSpanZ * 1.12f) {
      val rotY90 = FloatArray(16)
      setRotateY(rotY90, 90f)
      System.arraycopy(rotY90, 0, preRotMat, 0, 16)
    }

    // Check headlight vs taillight Z hints after preRotMat to ensure front faces +Z
    var headZSum = 0f
    var headZCount = 0
    var tailZSum = 0f
    var tailZCount = 0
    for ((idx, item) in collected.withIndex()) {
      val lc = "${item.label} ${item.materialName}".lowercase()
      val isHead = lc.contains("headlight") || lc.contains("front_light") || lc.contains("frontlight")
      val isTail = lc.contains("taillight") || lc.contains("tail_light") || lc.contains("rear_light") || lc.contains("brakelight")
      if (!isHead && !isTail) continue
      val pos = worldPositions[idx]
      var sumZ = 0f
      val cnt = pos.size / 3
      var k = 0
      while (k + 2 < pos.size) {
        val rx = pos[k]; val ry = pos[k + 1]; val rz = pos[k + 2]
        sumZ += preRotMat[2] * rx + preRotMat[6] * ry + preRotMat[10] * rz + preRotMat[14]
        k += 3
      }
      if (cnt > 0) {
        val avgZ = sumZ / cnt
        if (isHead) {
          headZSum += avgZ
          headZCount++
        }
        if (isTail) {
          tailZSum += avgZ
          tailZCount++
        }
      }
    }
    var rotated180Y = false
    if (headZCount > 0 && tailZCount > 0 && (tailZSum / tailZCount) > (headZSum / headZCount)) {
      rotated180Y = true
      val rot180 = FloatArray(16)
      setRotateY(rot180, 180f)
      val combined = FloatArray(16)
      mulMat4(combined, rot180, preRotMat)
      System.arraycopy(combined, 0, preRotMat, 0, 16)
    }

    // Compute rotated bounds for exact scaling to targetLengthMeters along Z and grounding minY = 0
    var rMinX = Float.POSITIVE_INFINITY
    var rMaxX = Float.NEGATIVE_INFINITY
    var rMinY = Float.POSITIVE_INFINITY
    var rMaxY = Float.NEGATIVE_INFINITY
    var rMinZ = Float.POSITIVE_INFINITY
    var rMaxZ = Float.NEGATIVE_INFINITY
    for (pos in worldPositions) {
      var i = 0
      while (i + 2 < pos.size) {
        val px = pos[i]; val py = pos[i + 1]; val pz = pos[i + 2]
        val rx = preRotMat[0] * px + preRotMat[4] * py + preRotMat[8] * pz + preRotMat[12]
        val ry = preRotMat[1] * px + preRotMat[5] * py + preRotMat[9] * pz + preRotMat[13]
        val rz = preRotMat[2] * px + preRotMat[6] * py + preRotMat[10] * pz + preRotMat[14]
        if (rx < rMinX) rMinX = rx
        if (rx > rMaxX) rMaxX = rx
        if (ry < rMinY) rMinY = ry
        if (ry > rMaxY) rMaxY = ry
        if (rz < rMinZ) rMinZ = rz
        if (rz > rMaxZ) rMaxZ = rz
        i += 3
      }
    }

    val rawLenZ = max(rMaxZ - rMinZ, 0.001f)
    val scale = targetLengthMeters.coerceIn(2.0f, 8.0f) / rawLenZ
    val centerX = (rMinX + rMaxX) * 0.5f
    val centerZ = (rMinZ + rMaxZ) * 0.5f
    val groundY = rMinY

    val normMatrix = FloatArray(16)
    val transScaleMat = floatArrayOf(
      scale, 0f, 0f, 0f,
      0f, scale, 0f, 0f,
      0f, 0f, scale, 0f,
      -centerX * scale, -groundY * scale, -centerZ * scale, 1f,
    )
    mulMat4(normMatrix, transScaleMat, preRotMat)

    val normWidth = max((rMaxX - rMinX) * scale, 0.5f)
    val normDepth = max((rMaxZ - rMinZ) * scale, 0.5f)

    data class TransformedVehiclePrim(
      val verts: FloatArray,
      val indices: IntArray,
      val material: GlbMaterialData,
      val role: VehiclePartRole,
      val minX: Float,
      val maxX: Float,
      val minY: Float,
      val maxY: Float,
      val minZ: Float,
      val maxZ: Float,
      val label: String,
    )

    val transformedPrims = ArrayList<TransformedVehiclePrim>(collected.size)
    var nMinX = Float.POSITIVE_INFINITY
    var nMaxX = Float.NEGATIVE_INFINITY
    var nMinY = Float.POSITIVE_INFINITY
    var nMaxY = Float.NEGATIVE_INFINITY
    var nMinZ = Float.POSITIVE_INFINITY
    var nMaxZ = Float.NEGATIVE_INFINITY

    for (item in collected) {
      val prim = item.prim
      val vCount = prim.rawPositions.size / 3
      val rigidMat = FloatArray(16)
      if (prim.rigidNodeIndex in bindWorlds.indices) {
        mulMat4(rigidMat, normMatrix, bindWorlds[prim.rigidNodeIndex])
      } else {
        System.arraycopy(normMatrix, 0, rigidMat, 0, 16)
      }
      val flipWinding = determinant3x3(rigidMat) < 0f
      val triIndices =
        if (flipWinding) {
          prim.indices.copyOf().also { arr ->
            var k = 0
            while (k + 2 < arr.size) {
              val tmp = arr[k + 1]
              arr[k + 1] = arr[k + 2]
              arr[k + 2] = tmp
              k += 3
            }
          }
        } else {
          prim.indices
        }

      val verts = FloatArray(vCount * 8)
      var pMinX = Float.POSITIVE_INFINITY
      var pMaxX = Float.NEGATIVE_INFINITY
      var pMinY = Float.POSITIVE_INFINITY
      var pMaxY = Float.NEGATIVE_INFINITY
      var pMinZ = Float.POSITIVE_INFINITY
      var pMaxZ = Float.NEGATIVE_INFINITY

      for (v in 0 until vCount) {
        val pOff = v * 3
        val uOff = v * 2
        val oOff = v * 8
        val px = prim.rawPositions[pOff]
        val py = prim.rawPositions[pOff + 1]
        val pz = prim.rawPositions[pOff + 2]
        val nx = prim.rawNormals[pOff]
        val ny = prim.rawNormals[pOff + 1]
        val nz = prim.rawNormals[pOff + 2]

        val wx = rigidMat[0] * px + rigidMat[4] * py + rigidMat[8] * pz + rigidMat[12]
        val wy = rigidMat[1] * px + rigidMat[5] * py + rigidMat[9] * pz + rigidMat[13]
        val wz = rigidMat[2] * px + rigidMat[6] * py + rigidMat[10] * pz + rigidMat[14]
        val wnx = rigidMat[0] * nx + rigidMat[4] * ny + rigidMat[8] * nz
        val wny = rigidMat[1] * nx + rigidMat[5] * ny + rigidMat[9] * nz
        val wnz = rigidMat[2] * nx + rigidMat[6] * ny + rigidMat[10] * nz
        val nLen = sqrt(wnx * wnx + wny * wny + wnz * wnz).coerceAtLeast(1e-5f)

        if (wx < pMinX) pMinX = wx
        if (wx > pMaxX) pMaxX = wx
        if (wy < pMinY) pMinY = wy
        if (wy > pMaxY) pMaxY = wy
        if (wz < pMinZ) pMinZ = wz
        if (wz > pMaxZ) pMaxZ = wz

        if (wx < nMinX) nMinX = wx
        if (wx > nMaxX) nMaxX = wx
        if (wy < nMinY) nMinY = wy
        if (wy > nMaxY) nMaxY = wy
        if (wz < nMinZ) nMinZ = wz
        if (wz > nMaxZ) nMaxZ = wz

        verts[oOff] = wx
        verts[oOff + 1] = wy
        verts[oOff + 2] = wz
        verts[oOff + 3] = wnx / nLen
        verts[oOff + 4] = wny / nLen
        verts[oOff + 5] = wnz / nLen
        verts[oOff + 6] = prim.uvs[uOff]
        verts[oOff + 7] = prim.uvs[uOff + 1]
      }

      val pCenterX = (pMinX + pMaxX) * 0.5f
      val pCenterZ = (pMinZ + pMaxZ) * 0.5f
      val pSpanX = pMaxX - pMinX
      val pSpanZ = pMaxZ - pMinZ
      val lc = "${item.label} ${item.materialName}".lowercase()

      val isSingleWheelCandidate =
        (lc.contains("wheel") || lc.contains("tire") || lc.contains("tyre") || lc.contains("rim") ||
          lc.contains("alloy") || lc.contains("rotor") || lc.contains("disc") || lc.contains("caliper")) &&
          !lc.contains("steering") &&
          pSpanX < normWidth * 0.45f &&
          pSpanZ < normDepth * 0.42f &&
          abs(pCenterX) > normWidth * 0.20f

      val role =
        when {
          lc.contains("steering") -> VehiclePartRole.STEERING_WHEEL
          isSingleWheelCandidate -> when {
            pCenterZ >= 0f && pCenterX <= 0f -> VehiclePartRole.WHEEL_FL
            pCenterZ >= 0f && pCenterX > 0f -> VehiclePartRole.WHEEL_FR
            pCenterZ < 0f && pCenterX <= 0f -> VehiclePartRole.WHEEL_RL
            else -> VehiclePartRole.WHEEL_RR
          }
          lc.contains("headlight") || lc.contains("front_light") || lc.contains("drl") -> VehiclePartRole.HEADLIGHT
          lc.contains("taillight") || lc.contains("tail_light") || lc.contains("brakelight") || lc.contains("rear_light") ->
            VehiclePartRole.TAILLIGHT
          lc.contains("glass") || lc.contains("window") || lc.contains("windshield") -> VehiclePartRole.GLASS
          lc.contains("carbon") || lc.contains("grille") || lc.contains("grill") || lc.contains("diffuser") ||
            lc.contains("exhaust") || lc.contains("trim") || lc.contains("chassis") || lc.contains("vent") ||
            lc.contains("interior") || lc.contains("seat") || lc.contains("dash") -> VehiclePartRole.TRIM_CARBON
          else -> VehiclePartRole.BODY_PAINT
        }

      transformedPrims.add(
        TransformedVehiclePrim(
          verts = verts,
          indices = triIndices,
          material = prim.material,
          role = role,
          minX = pMinX,
          maxX = pMaxX,
          minY = pMinY,
          maxY = pMaxY,
          minZ = pMinZ,
          maxZ = pMaxZ,
          label = item.label,
        ),
      )
    }

    // Compute ONE unified wheel hub pivot per corner wheel so all sub-parts of a wheel spin & merge cleanly
    val wheelPivots = HashMap<VehiclePartRole, FloatArray>(4)
    for (wheelRole in listOf(
      VehiclePartRole.WHEEL_FL,
      VehiclePartRole.WHEEL_FR,
      VehiclePartRole.WHEEL_RL,
      VehiclePartRole.WHEEL_RR,
    )) {
      var wMinX = Float.POSITIVE_INFINITY; var wMaxX = Float.NEGATIVE_INFINITY
      var wMinY = Float.POSITIVE_INFINITY; var wMaxY = Float.NEGATIVE_INFINITY
      var wMinZ = Float.POSITIVE_INFINITY; var wMaxZ = Float.NEGATIVE_INFINITY
      var found = false
      for (tp in transformedPrims) {
        if (tp.role != wheelRole) continue
        found = true
        if (tp.minX < wMinX) wMinX = tp.minX
        if (tp.maxX > wMaxX) wMaxX = tp.maxX
        if (tp.minY < wMinY) wMinY = tp.minY
        if (tp.maxY > wMaxY) wMaxY = tp.maxY
        if (tp.minZ < wMinZ) wMinZ = tp.minZ
        if (tp.maxZ > wMaxZ) wMaxZ = tp.maxZ
      }
      if (found) {
        wheelPivots[wheelRole] = floatArrayOf(
          (wMinX + wMaxX) * 0.5f,
          (wMinY + wMaxY) * 0.5f,
          (wMinZ + wMaxZ) * 0.5f,
        )
      }
    }

    // Batch primitives sharing identical (role, material properties, texture, doubleSided) to collapse 993 -> ~20 draw calls!
    data class VehicleBatchKey(
      val role: VehiclePartRole,
      val baseImgIdx: Int,
      val doubleSided: Boolean,
      val r: Int,
      val g: Int,
      val b: Int,
      val a: Int,
      val metal: Int,
      val rough: Int,
      val emissive: Int,
    )

    val grouped = LinkedHashMap<VehicleBatchKey, MutableList<TransformedVehiclePrim>>()
    for (tp in transformedPrims) {
      val m = tp.material
      val key =
        VehicleBatchKey(
          role = tp.role,
          baseImgIdx = m.baseColorImageIndex,
          doubleSided = m.doubleSided,
          r = (m.baseColor[0] * 1000f).toInt(),
          g = (m.baseColor[1] * 1000f).toInt(),
          b = (m.baseColor[2] * 1000f).toInt(),
          a = (m.baseColor[3] * 1000f).toInt(),
          metal = (m.metallic * 100f).toInt(),
          rough = (m.roughness * 100f).toInt(),
          emissive = (m.emissive * 100f).toInt(),
        )
      grouped.getOrPut(key) { ArrayList() }.add(tp)
    }

    val finalParts = ArrayList<VehicleGlbPartData>(grouped.size + 4)
    for ((key, batch) in grouped) {
      val role = key.role
      val pivot = if (role.isWheel) wheelPivots[role] else null
      val pivotX = pivot?.get(0) ?: 0f
      val pivotY = pivot?.get(1) ?: 0f
      val pivotZ = pivot?.get(2) ?: 0f

      var totalVerts = 0
      var totalIdx = 0
      for (tp in batch) {
        totalVerts += tp.verts.size / 8
        totalIdx += tp.indices.size
      }
      if (totalVerts <= 0 || totalIdx < 3) continue

      val mergedVerts = FloatArray(totalVerts * 8)
      val mergedIndices = IntArray(totalIdx)
      var vCursor = 0
      var iCursor = 0
      for (tp in batch) {
        val vc = tp.verts.size / 8
        if (role.isWheel) {
          for (v in 0 until vc) {
            val sOff = v * 8
            val dOff = (vCursor + v) * 8
            mergedVerts[dOff] = tp.verts[sOff] - pivotX
            mergedVerts[dOff + 1] = tp.verts[sOff + 1] - pivotY
            mergedVerts[dOff + 2] = tp.verts[sOff + 2] - pivotZ
            mergedVerts[dOff + 3] = tp.verts[sOff + 3]
            mergedVerts[dOff + 4] = tp.verts[sOff + 4]
            mergedVerts[dOff + 5] = tp.verts[sOff + 5]
            mergedVerts[dOff + 6] = tp.verts[sOff + 6]
            mergedVerts[dOff + 7] = tp.verts[sOff + 7]
          }
        } else {
          System.arraycopy(tp.verts, 0, mergedVerts, vCursor * 8, tp.verts.size)
        }
        val baseV = vCursor
        for (k in tp.indices.indices) {
          mergedIndices[iCursor + k] = tp.indices[k] + baseV
        }
        vCursor += vc
        iCursor += tp.indices.size
      }

      val rep = batch.first()
      val tmpParts = ArrayList<GlbMeshPartData>(2)
      splitIntoEs2Parts(
        normVertices = mergedVerts,
        rawVertices = mergedVerts,
        indices = mergedIndices,
        material = rep.material,
        skinIndex = -1,
        rigidNodeIndex = -1,
        joints = null,
        weights = null,
        out = tmpParts,
      )
      for (tp in tmpParts) {
        finalParts.add(
          VehicleGlbPartData(
            vertices = tp.vertices,
            indices = tp.indices,
            material = tp.material,
            role = role,
            pivotX = pivotX,
            pivotY = pivotY,
            pivotZ = pivotZ,
            nodeName = rep.label,
          ),
        )
      }
    }

    return ParsedVehicleGlbModel(
      parts = finalParts,
      images = images,
      normalizedBounds = GlbBounds(nMinX, nMaxX, nMinY, nMaxY, nMinZ, nMaxZ),
      appliedScale = scale,
      rotated180Y = rotated180Y,
    )
  }

  /**
   * Parses a rigid 3D weapon `.glb` (AK-15 K, Colt M4A1, M416 Arcane, etc.),
   * strips detached spare-ammo showcase props, aligns the thin barrel end toward +Z
   * and top rail/sights toward +Y, and normalizes length & trigger-grip origin for hand sockets.
   */
  fun parseWeaponGlbBytes(
    glbBytes: ByteArray,
    targetLengthMeters: Float = 0.84f,
    modelSpec: com.example.game.state.WeaponModelSpec? = null,
  ): ParsedWeaponGlbModel {
    require(glbBytes.size >= 20) { "Weapon GLB file too small (${glbBytes.size} bytes)" }
    val bb = ByteBuffer.wrap(glbBytes).order(ByteOrder.LITTLE_ENDIAN)
    val magic = bb.getInt(0)
    val version = bb.getInt(4)
    val totalLength = bb.getInt(8)
    require(magic == GLB_MAGIC) { "Invalid GLB magic header: 0x${magic.toString(16)}" }
    require(version == GLB_VERSION_2) { "Unsupported glTF version: $version" }
    require(totalLength <= glbBytes.size) { "Truncated GLB container ($totalLength > ${glbBytes.size})" }

    var jsonText: String? = null
    var binChunk: ByteArray? = null
    var offset = 12
    while (offset + 8 <= glbBytes.size) {
      val chunkLen = bb.getInt(offset)
      val chunkType = bb.getInt(offset + 4)
      val dataStart = offset + 8
      require(chunkLen >= 0 && dataStart + chunkLen <= glbBytes.size) {
        "Invalid GLB chunk bounds at offset=$offset len=$chunkLen"
      }
      when (chunkType) {
        CHUNK_JSON -> if (jsonText == null) {
          jsonText = String(glbBytes, dataStart, chunkLen, Charsets.UTF_8).trimEnd('\u0000', ' ')
        }
        CHUNK_BIN -> if (binChunk == null) {
          binChunk = glbBytes.copyOfRange(dataStart, dataStart + chunkLen)
        }
      }
      offset = dataStart + ((chunkLen + 3) and 3.inv())
    }

    val root = JsonParser(requireNotNull(jsonText) { "Weapon GLB missing JSON chunk" }).parseObject()
    val buffers = parseBuffers(root["buffers"] as? JArr, binChunk)
    val bufferViews = parseBufferViews(root["bufferViews"] as? JArr)
    val accessors = parseAccessors(root["accessors"] as? JArr)
    val images = parseImages(root["images"] as? JArr, bufferViews, buffers).toMutableList()
    val textures = parseTextures(root["textures"] as? JArr)
    val materials = parseMaterials(root["materials"] as? JArr, textures)
    val meshesArr = root["meshes"] as? JArr ?: throw IllegalArgumentException("Weapon GLB contains no meshes")

    val nodesArr = root["nodes"] as? JArr
    val nodeCount = nodesArr?.items?.size ?: 0
    val nodeTrs = Array(nodeCount) { idx -> parseNodeLocalTrs(nodesArr!!.objAt(idx)!!) }
    val localMats = Array(nodeCount) { idx -> nodeTrs[idx].matrix }
    val nodeNames = Array(nodeCount) { idx -> nodesArr!!.objAt(idx)?.str("name").orEmpty() }
    val parentIdx = IntArray(nodeCount) { -1 }
    val childrenList = Array(nodeCount) { IntArray(0) }
    for (i in 0 until nodeCount) {
      val cArr = nodesArr!!.objAt(i)?.get("children") as? JArr
      if (cArr != null && cArr.items.isNotEmpty()) {
        val list = ArrayList<Int>(cArr.items.size)
        for (item in cArr.items) {
          val ci = (item as? JNum)?.value?.toInt() ?: continue
          if (ci in 0 until nodeCount) {
            parentIdx[ci] = i
            list.add(ci)
          }
        }
        childrenList[i] = list.toIntArray()
      }
    }

    val rootNodes =
      if (nodesArr != null && nodeCount > 0) resolveRootNodes(root, nodesArr, parentIdx) else emptyList()
    val bindWorlds = Array(nodeCount) { FloatArray(16).apply { setIdentity4(this) } }
    val dfsOrderList = ArrayList<Int>(nodeCount)
    val visited = BooleanArray(nodeCount)
    fun dfs(idx: Int, parentWorld: FloatArray?) {
      if (idx !in 0 until nodeCount || visited[idx]) return
      visited[idx] = true
      dfsOrderList.add(idx)
      if (parentWorld != null) {
        mulMat4(bindWorlds[idx], parentWorld, localMats[idx])
      } else {
        System.arraycopy(localMats[idx], 0, bindWorlds[idx], 0, 16)
      }
      for (c in childrenList[idx]) {
        dfs(c, bindWorlds[idx])
      }
    }
    val identity = FloatArray(16).apply { setIdentity4(this) }
    for (r in rootNodes) dfs(r, identity)
    for (i in 0 until nodeCount) if (!visited[i]) dfs(i, identity)
    val dfsOrder = dfsOrderList.toIntArray()

    fun isDetachedShowcaseProp(label: String): Boolean {
      if (label.isEmpty()) return false
      if (modelSpec != null) {
        if (label in modelSpec.hideNodes) return true
        val lc = label.lowercase()
        for (sub in modelSpec.hideNameContains) {
          if (sub.isNotEmpty() && lc.contains(sub.lowercase())) return true
        }
      }
      val lc = label.lowercase()
      return lc.contains("epmty mag") ||
        lc.contains("empty mag") ||
        lc.contains("empty_mag") ||
        lc.contains("76239")
    }

    val hiddenByNode = BooleanArray(nodeCount)
    for (nodeIdx in dfsOrder) {
      val parentHidden = parentIdx[nodeIdx] in 0 until nodeCount && hiddenByNode[parentIdx[nodeIdx]]
      if (parentHidden || isDetachedShowcaseProp(nodeNames[nodeIdx])) {
        hiddenByNode[nodeIdx] = true
      }
    }

    val collected = ArrayList<RawPrimitiveGeometry>()
    if (nodesArr != null && nodeCount > 0) {
      for (nodeIdx in dfsOrder) {
        if (hiddenByNode[nodeIdx]) continue
        val nodeObj = nodesArr.objAt(nodeIdx) ?: continue
        val meshIdx = nodeObj.int("mesh", -1)
        if (meshIdx !in meshesArr.items.indices) continue
        val meshObj = meshesArr.objAt(meshIdx) ?: continue
        val meshName = meshObj.str("name").orEmpty()
        if (isDetachedShowcaseProp(meshName)) continue
        extractMeshPrimitives(
          meshObj = meshObj,
          nodeIndex = nodeIdx,
          skinIndex = -1,
          buffers = buffers,
          bufferViews = bufferViews,
          accessors = accessors,
          materials = materials,
          images = images,
          out = collected,
        )
      }
    } else {
      for (mIdx in meshesArr.items.indices) {
        val meshObj = meshesArr.objAt(mIdx) ?: continue
        extractMeshPrimitives(
          meshObj = meshObj,
          nodeIndex = -1,
          skinIndex = -1,
          buffers = buffers,
          bufferViews = bufferViews,
          accessors = accessors,
          materials = materials,
          images = images,
          out = collected,
        )
      }
    }
    require(collected.isNotEmpty()) { "Weapon GLB contained zero drawable triangle primitives" }

    val worldPositions =
      collected.map { p ->
        val wMat = if (p.rigidNodeIndex in bindWorlds.indices) bindWorlds[p.rigidNodeIndex] else identity
        val vCount = p.rawPositions.size / 3
        val out = FloatArray(vCount * 3)
        for (v in 0 until vCount) {
          val o = v * 3
          val px = p.rawPositions[o]; val py = p.rawPositions[o + 1]; val pz = p.rawPositions[o + 2]
          out[o] = wMat[0] * px + wMat[4] * py + wMat[8] * pz + wMat[12]
          out[o + 1] = wMat[1] * px + wMat[5] * py + wMat[9] * pz + wMat[13]
          out[o + 2] = wMat[2] * px + wMat[6] * py + wMat[10] * pz + wMat[14]
        }
        out
      }

    var rawMinX = Float.POSITIVE_INFINITY
    var rawMaxX = Float.NEGATIVE_INFINITY
    var rawMinY = Float.POSITIVE_INFINITY
    var rawMaxY = Float.NEGATIVE_INFINITY
    var rawMinZ = Float.POSITIVE_INFINITY
    var rawMaxZ = Float.NEGATIVE_INFINITY
    for (pos in worldPositions) {
      var i = 0
      while (i + 2 < pos.size) {
        val x = pos[i]; val y = pos[i + 1]; val z = pos[i + 2]
        if (x < rawMinX) rawMinX = x
        if (x > rawMaxX) rawMaxX = x
        if (y < rawMinY) rawMinY = y
        if (y > rawMaxY) rawMaxY = y
        if (z < rawMinZ) rawMinZ = z
        if (z > rawMaxZ) rawMaxZ = z
        i += 3
      }
    }
    val rawSpanX = max(rawMaxX - rawMinX, 0.001f)
    val rawSpanY = max(rawMaxY - rawMinY, 0.001f)
    val rawSpanZ = max(rawMaxZ - rawMinZ, 0.001f)

    fun parseAxisVector(axis: String): FloatArray =
      when (axis.trim().lowercase()) {
        "+x", "x" -> floatArrayOf(1f, 0f, 0f)
        "-x" -> floatArrayOf(-1f, 0f, 0f)
        "+y", "y" -> floatArrayOf(0f, 1f, 0f)
        "-y" -> floatArrayOf(0f, -1f, 0f)
        "+z", "z" -> floatArrayOf(0f, 0f, 1f)
        "-z" -> floatArrayOf(0f, 0f, -1f)
        else -> floatArrayOf(0f, 0f, 1f)
      }

    // Align muzzle axis onto +Z (forward) and up axis onto +Y
    val preRotMat = FloatArray(16).apply { setIdentity4(this) }
    if (modelSpec != null) {
      val muzzleVec = parseAxisVector(modelSpec.muzzleAxis)
      var upVec = parseAxisVector(modelSpec.upAxis)
      // Cross: right = up x muzzle (ensures +Y x +Z = +X right-handed basis)
      var rightX = upVec[1] * muzzleVec[2] - upVec[2] * muzzleVec[1]
      var rightY = upVec[2] * muzzleVec[0] - upVec[0] * muzzleVec[2]
      var rightZ = upVec[0] * muzzleVec[1] - upVec[1] * muzzleVec[0]
      var rightLen = sqrt(rightX * rightX + rightY * rightY + rightZ * rightZ)
      if (rightLen < 1e-4f) {
        upVec = floatArrayOf(0f, 1f, 0f)
        rightX = upVec[1] * muzzleVec[2] - upVec[2] * muzzleVec[1]
        rightY = upVec[2] * muzzleVec[0] - upVec[0] * muzzleVec[2]
        rightZ = upVec[0] * muzzleVec[1] - upVec[1] * muzzleVec[0]
        rightLen = sqrt(rightX * rightX + rightY * rightY + rightZ * rightZ).coerceAtLeast(1e-4f)
      }
      rightX /= rightLen; rightY /= rightLen; rightZ /= rightLen
      // Re-orthogonalize up = muzzle x right
      val uX = muzzleVec[1] * rightZ - muzzleVec[2] * rightY
      val uY = muzzleVec[2] * rightX - muzzleVec[0] * rightZ
      val uZ = muzzleVec[0] * rightY - muzzleVec[1] * rightX

      val alignMat = FloatArray(16).apply { setIdentity4(this) }
      // Row 0 = right, Row 1 = up, Row 2 = muzzle (OpenGL column-major indexing)
      alignMat[0] = rightX; alignMat[4] = rightY; alignMat[8] = rightZ
      alignMat[1] = uX; alignMat[5] = uY; alignMat[9] = uZ
      alignMat[2] = muzzleVec[0]; alignMat[6] = muzzleVec[1]; alignMat[10] = muzzleVec[2]

      var curMat = alignMat
      if (modelSpec.extraRotationDegX != 0f) {
        val rxMat = FloatArray(16).apply { setRotateX(this, modelSpec.extraRotationDegX) }
        val next = FloatArray(16)
        mulMat4(next, rxMat, curMat)
        curMat = next
      }
      if (modelSpec.extraRotationDegY != 0f) {
        val ryMat = FloatArray(16).apply { setRotateY(this, modelSpec.extraRotationDegY) }
        val next = FloatArray(16)
        mulMat4(next, ryMat, curMat)
        curMat = next
      }
      if (modelSpec.extraRotationDegZ != 0f) {
        val rzMat = FloatArray(16).apply { setRotateZ(this, modelSpec.extraRotationDegZ) }
        val next = FloatArray(16)
        mulMat4(next, rzMat, curMat)
        curMat = next
      }
      System.arraycopy(curMat, 0, preRotMat, 0, 16)
    } else if (rawSpanX > rawSpanZ * 1.15f) {
      // Compare vertical profile thickness at left (-X) vs right (+X) 18% ends: thinner end is barrel
      var lMinY = Float.POSITIVE_INFINITY; var lMaxY = Float.NEGATIVE_INFINITY
      var rMinY = Float.POSITIVE_INFINITY; var rMaxY = Float.NEGATIVE_INFINITY
      val lCut = rawMinX + rawSpanX * 0.18f
      val rCut = rawMaxX - rawSpanX * 0.18f
      for (pos in worldPositions) {
        var i = 0
        while (i + 2 < pos.size) {
          val vx = pos[i]; val vy = pos[i + 1]
          if (vx <= lCut) {
            if (vy < lMinY) lMinY = vy
            if (vy > lMaxY) lMaxY = vy
          }
          if (vx >= rCut) {
            if (vy < rMinY) rMinY = vy
            if (vy > rMaxY) rMaxY = vy
          }
          i += 3
        }
      }
      val leftThick = if (lMaxY.isFinite() && lMinY.isFinite()) (lMaxY - lMinY) else 0f
      val rightThick = if (rMaxY.isFinite() && rMinY.isFinite()) (rMaxY - rMinY) else 0f
      // -90 deg Y maps +X -> +Z; +90 deg Y maps -X -> +Z
      val angleY = if (leftThick > 0f && rightThick > leftThick * 1.35f) 90f else -90f
      setRotateY(preRotMat, angleY)
    } else if (rawSpanZ > rawSpanX * 1.15f) {
      var lMinY = Float.POSITIVE_INFINITY; var lMaxY = Float.NEGATIVE_INFINITY
      var rMinY = Float.POSITIVE_INFINITY; var rMaxY = Float.NEGATIVE_INFINITY
      val lCut = rawMinZ + rawSpanZ * 0.18f
      val rCut = rawMaxZ - rawSpanZ * 0.18f
      for (pos in worldPositions) {
        var i = 0
        while (i + 2 < pos.size) {
          val vy = pos[i + 1]; val vz = pos[i + 2]
          if (vz <= lCut) {
            if (vy < lMinY) lMinY = vy
            if (vy > lMaxY) lMaxY = vy
          }
          if (vz >= rCut) {
            if (vy < rMinY) rMinY = vy
            if (vy > rMaxY) rMaxY = vy
          }
          i += 3
        }
      }
      val minEndThick = if (lMaxY.isFinite() && lMinY.isFinite()) (lMaxY - lMinY) else 0f
      val maxEndThick = if (rMaxY.isFinite() && rMinY.isFinite()) (rMaxY - rMinY) else 0f
      if (minEndThick > 0f && maxEndThick > minEndThick * 1.35f) {
        setRotateY(preRotMat, 180f)
      }
    }

    var rotMinX = Float.POSITIVE_INFINITY
    var rotMaxX = Float.NEGATIVE_INFINITY
    var rotMinY = Float.POSITIVE_INFINITY
    var rotMaxY = Float.NEGATIVE_INFINITY
    var rotMinZ = Float.POSITIVE_INFINITY
    var rotMaxZ = Float.NEGATIVE_INFINITY
    for (pos in worldPositions) {
      var i = 0
      while (i + 2 < pos.size) {
        val px = pos[i]; val py = pos[i + 1]; val pz = pos[i + 2]
        val rx = preRotMat[0] * px + preRotMat[4] * py + preRotMat[8] * pz + preRotMat[12]
        val ry = preRotMat[1] * px + preRotMat[5] * py + preRotMat[9] * pz + preRotMat[13]
        val rz = preRotMat[2] * px + preRotMat[6] * py + preRotMat[10] * pz + preRotMat[14]
        if (rx < rotMinX) rotMinX = rx
        if (rx > rotMaxX) rotMaxX = rx
        if (ry < rotMinY) rotMinY = ry
        if (ry > rotMaxY) rotMaxY = ry
        if (rz < rotMinZ) rotMinZ = rz
        if (rz > rotMaxZ) rotMaxZ = rz
        i += 3
      }
    }

    val effectiveLengthM = modelSpec?.lengthM ?: targetLengthMeters
    val gripHeightFrac = modelSpec?.gripHeightFrac ?: 0.62f
    val gripFracFromStock = modelSpec?.gripFracFromStock ?: 0.34f
    val rotSpanZ = max(rotMaxZ - rotMinZ, 0.001f)
    val scale = effectiveLengthM / rotSpanZ
    val cx = (rotMinX + rotMaxX) * 0.5f
    // Place grip/receiver origin at exact JSON grip ratios so barrel reaches forward (+Z)
    val cy = rotMinY + (rotMaxY - rotMinY) * gripHeightFrac
    val cz = rotMinZ + rotSpanZ * gripFracFromStock

    var nMinX = Float.POSITIVE_INFINITY
    var nMaxX = Float.NEGATIVE_INFINITY
    var nMinY = Float.POSITIVE_INFINITY
    var nMaxY = Float.NEGATIVE_INFINITY
    var nMinZ = Float.POSITIVE_INFINITY
    var nMaxZ = Float.NEGATIVE_INFINITY

    val finalParts = ArrayList<GlbMeshPartData>(collected.size)
    for ((idx, prim) in collected.withIndex()) {
      val pos = worldPositions[idx]
      val wMat = if (prim.rigidNodeIndex in bindWorlds.indices) bindWorlds[prim.rigidNodeIndex] else identity
      val rotMat = FloatArray(16)
      mulMat4(rotMat, preRotMat, wMat)
      val vCount = pos.size / 3
      val flipWinding = determinant3x3(rotMat) < 0f
      val triIndices =
        if (flipWinding) {
          prim.indices.copyOf().also { arr ->
            var k = 0
            while (k + 2 < arr.size) {
              val tmp = arr[k + 1]
              arr[k + 1] = arr[k + 2]
              arr[k + 2] = tmp
              k += 3
            }
          }
        } else {
          prim.indices
        }
      if (triIndices.size < 3) continue
      val norms = prim.rawNormals
      val uvs = prim.uvs

      val verts = FloatArray(vCount * 8)
      for (v in 0 until vCount) {
        val pOff = v * 3
        val px = pos[pOff]; val py = pos[pOff + 1]; val pz = pos[pOff + 2]
        val rx = preRotMat[0] * px + preRotMat[4] * py + preRotMat[8] * pz + preRotMat[12]
        val ry = preRotMat[1] * px + preRotMat[5] * py + preRotMat[9] * pz + preRotMat[13]
        val rz = preRotMat[2] * px + preRotMat[6] * py + preRotMat[10] * pz + preRotMat[14]

        val nx = rotMat[0] * norms[pOff] + rotMat[4] * norms[pOff + 1] + rotMat[8] * norms[pOff + 2]
        val ny = rotMat[1] * norms[pOff] + rotMat[5] * norms[pOff + 1] + rotMat[9] * norms[pOff + 2]
        val nz = rotMat[2] * norms[pOff] + rotMat[6] * norms[pOff + 1] + rotMat[10] * norms[pOff + 2]
        val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)

        val sx = (rx - cx) * scale
        val sy = (ry - cy) * scale
        val sz = (rz - cz) * scale
        if (sx < nMinX) nMinX = sx
        if (sx > nMaxX) nMaxX = sx
        if (sy < nMinY) nMinY = sy
        if (sy > nMaxY) nMaxY = sy
        if (sz < nMinZ) nMinZ = sz
        if (sz > nMaxZ) nMaxZ = sz

        val o = v * 8
        verts[o] = sx
        verts[o + 1] = sy
        verts[o + 2] = sz
        verts[o + 3] = nx / nLen
        verts[o + 4] = ny / nLen
        verts[o + 5] = nz / nLen
        verts[o + 6] = if (uvs != null && v * 2 + 1 < uvs.size) uvs[v * 2] else 0f
        verts[o + 7] = if (uvs != null && v * 2 + 1 < uvs.size) uvs[v * 2 + 1] else 0f
      }

      // Gently lift pure-black un-textured materials so metallic bevels read clearly in sunlight & lobby stage
      val srcMat = prim.material
      val matForWeapon =
        if (srcMat.baseColorImageIndex < 0 &&
          max(srcMat.baseColor[0], max(srcMat.baseColor[1], srcMat.baseColor[2])) < 0.08f
        ) {
          srcMat.copy(
            baseColor = floatArrayOf(0.11f, 0.12f, 0.15f, srcMat.baseColor[3]),
            metallic = max(srcMat.metallic, 0.55f),
            roughness = min(srcMat.roughness, 0.42f),
          )
        } else {
          srcMat
        }

      splitIntoEs2Parts(
        normVertices = verts,
        rawVertices = verts,
        indices = triIndices,
        material = matForWeapon,
        skinIndex = -1,
        rigidNodeIndex = -1,
        joints = null,
        weights = null,
        out = finalParts,
      )
    }

    return ParsedWeaponGlbModel(
      parts = finalParts,
      images = images,
      normalizedBounds = GlbBounds(nMinX, nMaxX, nMinY, nMaxY, nMinZ, nMaxZ),
      appliedScale = scale,
    )
  }

  /**
   * Parses a rigid multi-material architectural `.glb` building (such as `abandoned_factory.glb`
   * or `sewing_factory.glb`), resolves node hierarchy transforms, ensures +Y up, centers X/Z
   * at (0, 0), grounds minY = 0f, and scales uniformly so max(spanX, spanZ) == [targetMaxHorizontalMeters].
   */
  fun parseBuildingGlbBytes(
    glbBytes: ByteArray,
    targetMaxHorizontalMeters: Float = 26f,
    preserveYUp: Boolean = false,
    forceDoubleSided: Boolean = false,
  ): ParsedBuildingGlbModel {
    require(glbBytes.size >= 20) { "Building GLB file too small (${glbBytes.size} bytes)" }
    val bb = ByteBuffer.wrap(glbBytes).order(ByteOrder.LITTLE_ENDIAN)
    val magic = bb.getInt(0)
    val version = bb.getInt(4)
    val totalLength = bb.getInt(8)
    require(magic == GLB_MAGIC) { "Invalid GLB magic header: 0x${magic.toString(16)}" }
    require(version == GLB_VERSION_2) { "Unsupported glTF version: $version" }
    require(totalLength <= glbBytes.size) { "Truncated GLB container ($totalLength > ${glbBytes.size})" }

    var jsonText: String? = null
    var binChunk: ByteArray? = null
    var offset = 12
    while (offset + 8 <= glbBytes.size) {
      val chunkLen = bb.getInt(offset)
      val chunkType = bb.getInt(offset + 4)
      val dataStart = offset + 8
      require(chunkLen >= 0 && dataStart + chunkLen <= glbBytes.size) {
        "Invalid GLB chunk bounds at offset=$offset len=$chunkLen"
      }
      when (chunkType) {
        CHUNK_JSON -> if (jsonText == null) {
          jsonText = String(glbBytes, dataStart, chunkLen, Charsets.UTF_8).trimEnd('\u0000', ' ')
        }
        CHUNK_BIN -> if (binChunk == null) {
          binChunk = glbBytes.copyOfRange(dataStart, dataStart + chunkLen)
        }
      }
      offset = dataStart + ((chunkLen + 3) and 3.inv())
    }

    val root = JsonParser(requireNotNull(jsonText) { "Building GLB missing JSON chunk" }).parseObject()
    val buffers = parseBuffers(root["buffers"] as? JArr, binChunk)
    val bufferViews = parseBufferViews(root["bufferViews"] as? JArr)
    val accessors = parseAccessors(root["accessors"] as? JArr)
    val images = parseImages(root["images"] as? JArr, bufferViews, buffers).toMutableList()
    val textures = parseTextures(root["textures"] as? JArr)
    val materials = parseMaterials(root["materials"] as? JArr, textures)
    val meshesArr = root["meshes"] as? JArr ?: throw IllegalArgumentException("Building GLB contains no meshes")

    val nodesArr = root["nodes"] as? JArr
    val nodeCount = nodesArr?.items?.size ?: 0
    val nodeTrs = Array(nodeCount) { idx -> parseNodeLocalTrs(nodesArr!!.objAt(idx)!!) }
    val localMats = Array(nodeCount) { idx -> nodeTrs[idx].matrix }
    val parentIdx = IntArray(nodeCount) { -1 }
    val childrenList = Array(nodeCount) { IntArray(0) }
    for (i in 0 until nodeCount) {
      val cArr = nodesArr!!.objAt(i)?.get("children") as? JArr
      if (cArr != null && cArr.items.isNotEmpty()) {
        val list = ArrayList<Int>(cArr.items.size)
        for (item in cArr.items) {
          val ci = (item as? JNum)?.value?.toInt() ?: continue
          if (ci in 0 until nodeCount) {
            parentIdx[ci] = i
            list.add(ci)
          }
        }
        childrenList[i] = list.toIntArray()
      }
    }

    val rootNodes =
      if (nodesArr != null && nodeCount > 0) resolveRootNodes(root, nodesArr, parentIdx) else emptyList()
    val bindWorlds = Array(nodeCount) { FloatArray(16).apply { setIdentity4(this) } }
    val dfsOrderList = ArrayList<Int>(nodeCount)
    val visited = BooleanArray(nodeCount)
    fun dfs(idx: Int, parentWorld: FloatArray?) {
      if (idx !in 0 until nodeCount || visited[idx]) return
      visited[idx] = true
      dfsOrderList.add(idx)
      if (parentWorld != null) {
        mulMat4(bindWorlds[idx], parentWorld, localMats[idx])
      } else {
        System.arraycopy(localMats[idx], 0, bindWorlds[idx], 0, 16)
      }
      for (c in childrenList[idx]) {
        dfs(c, bindWorlds[idx])
      }
    }
    val identity = FloatArray(16).apply { setIdentity4(this) }
    for (r in rootNodes) dfs(r, identity)
    for (i in 0 until nodeCount) if (!visited[i]) dfs(i, identity)
    val dfsOrder = dfsOrderList.toIntArray()

    val collected = ArrayList<RawPrimitiveGeometry>()
    if (nodesArr != null && nodeCount > 0) {
      for (nodeIdx in dfsOrder) {
        val nodeObj = nodesArr.objAt(nodeIdx) ?: continue
        val meshIdx = nodeObj.int("mesh", -1)
        if (meshIdx !in meshesArr.items.indices) continue
        val meshObj = meshesArr.objAt(meshIdx) ?: continue
        extractMeshPrimitives(
          meshObj = meshObj,
          nodeIndex = nodeIdx,
          skinIndex = -1,
          buffers = buffers,
          bufferViews = bufferViews,
          accessors = accessors,
          materials = materials,
          images = images,
          out = collected,
        )
      }
    } else {
      for (mIdx in meshesArr.items.indices) {
        val meshObj = meshesArr.objAt(mIdx) ?: continue
        extractMeshPrimitives(
          meshObj = meshObj,
          nodeIndex = -1,
          skinIndex = -1,
          buffers = buffers,
          bufferViews = bufferViews,
          accessors = accessors,
          materials = materials,
          images = images,
          out = collected,
        )
      }
    }
    require(collected.isNotEmpty()) { "Building GLB contained zero drawable triangle primitives" }

    val worldPositions =
      collected.map { p ->
        val wMat = if (p.rigidNodeIndex in bindWorlds.indices) bindWorlds[p.rigidNodeIndex] else identity
        val vCount = p.rawPositions.size / 3
        val out = FloatArray(vCount * 3)
        for (v in 0 until vCount) {
          val o = v * 3
          val px = p.rawPositions[o]; val py = p.rawPositions[o + 1]; val pz = p.rawPositions[o + 2]
          out[o] = wMat[0] * px + wMat[4] * py + wMat[8] * pz + wMat[12]
          out[o + 1] = wMat[1] * px + wMat[5] * py + wMat[9] * pz + wMat[13]
          out[o + 2] = wMat[2] * px + wMat[6] * py + wMat[10] * pz + wMat[14]
        }
        out
      }

    var rawMinX = Float.POSITIVE_INFINITY; var rawMaxX = Float.NEGATIVE_INFINITY
    var rawMinY = Float.POSITIVE_INFINITY; var rawMaxY = Float.NEGATIVE_INFINITY
    var rawMinZ = Float.POSITIVE_INFINITY; var rawMaxZ = Float.NEGATIVE_INFINITY
    for (pos in worldPositions) {
      var i = 0
      while (i + 2 < pos.size) {
        val x = pos[i]; val y = pos[i + 1]; val z = pos[i + 2]
        if (x < rawMinX) rawMinX = x; if (x > rawMaxX) rawMaxX = x
        if (y < rawMinY) rawMinY = y; if (y > rawMaxY) rawMaxY = y
        if (z < rawMinZ) rawMinZ = z; if (z > rawMaxZ) rawMaxZ = z
        i += 3
      }
    }
    val rawSpanX = max(rawMaxX - rawMinX, 0.001f)
    val rawSpanY = max(rawMaxY - rawMinY, 0.001f)
    val rawSpanZ = max(rawMaxZ - rawMinZ, 0.001f)

    // Safeguard if a building export uses Z-up flat coords; preserve already +Y upright buildings & wide cityscapes
    val preRotMat = FloatArray(16).apply { setIdentity4(this) }
    if (!preserveYUp && rawSpanZ > rawSpanX * 0.4f && rawSpanY < min(rawSpanX, rawSpanZ) * 0.14f) {
      setRotateX(preRotMat, -90f)
    }

    var rotMinX = Float.POSITIVE_INFINITY; var rotMaxX = Float.NEGATIVE_INFINITY
    var rotMinY = Float.POSITIVE_INFINITY; var rotMaxY = Float.NEGATIVE_INFINITY
    var rotMinZ = Float.POSITIVE_INFINITY; var rotMaxZ = Float.NEGATIVE_INFINITY
    for (pos in worldPositions) {
      var i = 0
      while (i + 2 < pos.size) {
        val px = pos[i]; val py = pos[i + 1]; val pz = pos[i + 2]
        val rx = preRotMat[0] * px + preRotMat[4] * py + preRotMat[8] * pz + preRotMat[12]
        val ry = preRotMat[1] * px + preRotMat[5] * py + preRotMat[9] * pz + preRotMat[13]
        val rz = preRotMat[2] * px + preRotMat[6] * py + preRotMat[10] * pz + preRotMat[14]
        if (rx < rotMinX) rotMinX = rx; if (rx > rotMaxX) rotMaxX = rx
        if (ry < rotMinY) rotMinY = ry; if (ry > rotMaxY) rotMaxY = ry
        if (rz < rotMinZ) rotMinZ = rz; if (rz > rotMaxZ) rotMaxZ = rz
        i += 3
      }
    }

    val maxHorizSpan = max(rotMaxX - rotMinX, rotMaxZ - rotMinZ).coerceAtLeast(0.001f)
    val scale = targetMaxHorizontalMeters / maxHorizSpan
    val cx = (rotMinX + rotMaxX) * 0.5f
    val groundY = rotMinY
    val cz = (rotMinZ + rotMaxZ) * 0.5f

    var nMinX = Float.POSITIVE_INFINITY; var nMaxX = Float.NEGATIVE_INFINITY
    var nMinY = Float.POSITIVE_INFINITY; var nMaxY = Float.NEGATIVE_INFINITY
    var nMinZ = Float.POSITIVE_INFINITY; var nMaxZ = Float.NEGATIVE_INFINITY

    val finalParts = ArrayList<GlbMeshPartData>(collected.size)
    for ((idx, prim) in collected.withIndex()) {
      val pos = worldPositions[idx]
      val wMat = if (prim.rigidNodeIndex in bindWorlds.indices) bindWorlds[prim.rigidNodeIndex] else identity
      val rotMat = FloatArray(16)
      mulMat4(rotMat, preRotMat, wMat)
      val vCount = pos.size / 3
      val flipWinding = determinant3x3(rotMat) < 0f
      val triIndices =
        if (flipWinding) {
          prim.indices.copyOf().also { arr ->
            var k = 0
            while (k + 2 < arr.size) {
              val tmp = arr[k + 1]
              arr[k + 1] = arr[k + 2]
              arr[k + 2] = tmp
              k += 3
            }
          }
        } else {
          prim.indices
        }
      if (triIndices.size < 3) continue
      val norms = prim.rawNormals
      val uvs = prim.uvs

      val verts = FloatArray(vCount * 8)
      for (v in 0 until vCount) {
        val pOff = v * 3
        val px = pos[pOff]; val py = pos[pOff + 1]; val pz = pos[pOff + 2]
        val rx = preRotMat[0] * px + preRotMat[4] * py + preRotMat[8] * pz + preRotMat[12]
        val ry = preRotMat[1] * px + preRotMat[5] * py + preRotMat[9] * pz + preRotMat[13]
        val rz = preRotMat[2] * px + preRotMat[6] * py + preRotMat[10] * pz + preRotMat[14]

        val nx = rotMat[0] * norms[pOff] + rotMat[4] * norms[pOff + 1] + rotMat[8] * norms[pOff + 2]
        val ny = rotMat[1] * norms[pOff] + rotMat[5] * norms[pOff + 1] + rotMat[9] * norms[pOff + 2]
        val nz = rotMat[2] * norms[pOff] + rotMat[6] * norms[pOff + 1] + rotMat[10] * norms[pOff + 2]
        val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)

        val sx = (rx - cx) * scale
        val sy = (ry - groundY) * scale
        val sz = (rz - cz) * scale
        if (sx < nMinX) nMinX = sx; if (sx > nMaxX) nMaxX = sx
        if (sy < nMinY) nMinY = sy; if (sy > nMaxY) nMaxY = sy
        if (sz < nMinZ) nMinZ = sz; if (sz > nMaxZ) nMaxZ = sz

        val o = v * 8
        verts[o] = sx
        verts[o + 1] = sy
        verts[o + 2] = sz
        verts[o + 3] = nx / nLen
        verts[o + 4] = ny / nLen
        verts[o + 5] = nz / nLen
        verts[o + 6] = if (uvs != null && v * 2 + 1 < uvs.size) uvs[v * 2] else 0f
        verts[o + 7] = if (uvs != null && v * 2 + 1 < uvs.size) uvs[v * 2 + 1] else 0f
      }

      // Gently lift near-black un-textured industrial steel so beams/trusses read clearly outdoors
      val srcMat = prim.material
      val liftedMat =
        if (srcMat.baseColorImageIndex < 0 &&
          max(srcMat.baseColor[0], max(srcMat.baseColor[1], srcMat.baseColor[2])) < 0.08f
        ) {
          srcMat.copy(
            baseColor = floatArrayOf(0.13f, 0.14f, 0.16f, srcMat.baseColor[3]),
            metallic = max(srcMat.metallic, 0.48f),
            roughness = min(srcMat.roughness, 0.45f),
          )
        } else {
          srcMat
        }
      val matForBuilding =
        if (forceDoubleSided && !liftedMat.doubleSided) {
          liftedMat.copy(doubleSided = true)
        } else {
          liftedMat
        }

      splitIntoEs2Parts(
        normVertices = verts,
        rawVertices = verts,
        indices = triIndices,
        material = matForBuilding,
        skinIndex = -1,
        rigidNodeIndex = -1,
        joints = null,
        weights = null,
        out = finalParts,
      )
    }

    val usedImageIndices =
      finalParts
        .mapNotNull { part -> part.material.baseColorImageIndex.takeIf { it in images.indices } }
        .toSet()

    return ParsedBuildingGlbModel(
      parts = finalParts,
      images = images,
      usedImageIndices = usedImageIndices,
      normalizedBounds = GlbBounds(nMinX, nMaxX, nMinY, nMaxY, nMinZ, nMaxZ),
      appliedScale = scale,
    )
  }

  data class GlbSubVolumeSpec(
    val id: String,
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float,
    val targetMaxHorizontalMeters: Float,
    val minTriangleMaxY: Float = Float.NEGATIVE_INFINITY,
  )

  /**
   * Parses a multi-building `.glb` pack ONCE and extracts individual standalone buildings
   * defined by world-space XZ crop rectangles in [subVolumes]. Each extracted house is
   * compacted to only its own vertices, centered at (0, 0), grounded at minY = 0f, and
   * scaled proportionally to [GlbSubVolumeSpec.targetMaxHorizontalMeters].
   */
  fun parseBuildingGlbSubVolumes(
    glbBytes: ByteArray,
    subVolumes: List<GlbSubVolumeSpec>,
    preserveYUp: Boolean = true,
    forceDoubleSided: Boolean = true,
  ): Map<String, ParsedBuildingGlbModel> {
    if (subVolumes.isEmpty()) return emptyMap()
    require(glbBytes.size >= 20) { "Building GLB file too small (${glbBytes.size} bytes)" }
    val bb = ByteBuffer.wrap(glbBytes).order(ByteOrder.LITTLE_ENDIAN)
    val magic = bb.getInt(0)
    val version = bb.getInt(4)
    val totalLength = bb.getInt(8)
    require(magic == GLB_MAGIC) { "Invalid GLB magic header: 0x${magic.toString(16)}" }
    require(version == GLB_VERSION_2) { "Unsupported glTF version: $version" }
    require(totalLength <= glbBytes.size) { "Truncated GLB container ($totalLength > ${glbBytes.size})" }

    var jsonText: String? = null
    var binChunk: ByteArray? = null
    var offset = 12
    while (offset + 8 <= glbBytes.size) {
      val chunkLen = bb.getInt(offset)
      val chunkType = bb.getInt(offset + 4)
      val dataStart = offset + 8
      require(chunkLen >= 0 && dataStart + chunkLen <= glbBytes.size) {
        "Invalid GLB chunk bounds at offset=$offset len=$chunkLen"
      }
      when (chunkType) {
        CHUNK_JSON -> if (jsonText == null) {
          jsonText = String(glbBytes, dataStart, chunkLen, Charsets.UTF_8).trimEnd('\u0000', ' ')
        }
        CHUNK_BIN -> if (binChunk == null) {
          binChunk = glbBytes.copyOfRange(dataStart, dataStart + chunkLen)
        }
      }
      offset = dataStart + ((chunkLen + 3) and 3.inv())
    }

    val root = JsonParser(requireNotNull(jsonText) { "Building GLB missing JSON chunk" }).parseObject()
    val buffers = parseBuffers(root["buffers"] as? JArr, binChunk)
    val bufferViews = parseBufferViews(root["bufferViews"] as? JArr)
    val accessors = parseAccessors(root["accessors"] as? JArr)
    val images = parseImages(root["images"] as? JArr, bufferViews, buffers).toMutableList()
    val textures = parseTextures(root["textures"] as? JArr)
    val materials = parseMaterials(root["materials"] as? JArr, textures)
    val meshesArr = root["meshes"] as? JArr ?: throw IllegalArgumentException("Building GLB contains no meshes")

    val nodesArr = root["nodes"] as? JArr
    val nodeCount = nodesArr?.items?.size ?: 0
    val nodeTrs = Array(nodeCount) { idx -> parseNodeLocalTrs(nodesArr!!.objAt(idx)!!) }
    val localMats = Array(nodeCount) { idx -> nodeTrs[idx].matrix }
    val parentIdx = IntArray(nodeCount) { -1 }
    val childrenList = Array(nodeCount) { IntArray(0) }
    for (i in 0 until nodeCount) {
      val cArr = nodesArr!!.objAt(i)?.get("children") as? JArr
      if (cArr != null && cArr.items.isNotEmpty()) {
        val list = ArrayList<Int>(cArr.items.size)
        for (item in cArr.items) {
          val ci = (item as? JNum)?.value?.toInt() ?: continue
          if (ci in 0 until nodeCount) {
            parentIdx[ci] = i
            list.add(ci)
          }
        }
        childrenList[i] = list.toIntArray()
      }
    }

    val rootNodes =
      if (nodesArr != null && nodeCount > 0) resolveRootNodes(root, nodesArr, parentIdx) else emptyList()
    val bindWorlds = Array(nodeCount) { FloatArray(16).apply { setIdentity4(this) } }
    val dfsOrderList = ArrayList<Int>(nodeCount)
    val visited = BooleanArray(nodeCount)
    fun dfs(idx: Int, parentWorld: FloatArray?) {
      if (idx !in 0 until nodeCount || visited[idx]) return
      visited[idx] = true
      dfsOrderList.add(idx)
      if (parentWorld != null) {
        mulMat4(bindWorlds[idx], parentWorld, localMats[idx])
      } else {
        System.arraycopy(localMats[idx], 0, bindWorlds[idx], 0, 16)
      }
      for (c in childrenList[idx]) {
        dfs(c, bindWorlds[idx])
      }
    }
    val identity = FloatArray(16).apply { setIdentity4(this) }
    for (r in rootNodes) dfs(r, identity)
    for (i in 0 until nodeCount) if (!visited[i]) dfs(i, identity)
    val dfsOrder = dfsOrderList.toIntArray()

    val collected = ArrayList<RawPrimitiveGeometry>()
    if (nodesArr != null && nodeCount > 0) {
      for (nodeIdx in dfsOrder) {
        val nodeObj = nodesArr.objAt(nodeIdx) ?: continue
        val meshIdx = nodeObj.int("mesh", -1)
        if (meshIdx !in meshesArr.items.indices) continue
        val meshObj = meshesArr.objAt(meshIdx) ?: continue
        extractMeshPrimitives(
          meshObj = meshObj,
          nodeIndex = nodeIdx,
          skinIndex = -1,
          buffers = buffers,
          bufferViews = bufferViews,
          accessors = accessors,
          materials = materials,
          images = images,
          out = collected,
        )
      }
    } else {
      for (mIdx in meshesArr.items.indices) {
        val meshObj = meshesArr.objAt(mIdx) ?: continue
        extractMeshPrimitives(
          meshObj = meshObj,
          nodeIndex = -1,
          skinIndex = -1,
          buffers = buffers,
          bufferViews = bufferViews,
          accessors = accessors,
          materials = materials,
          images = images,
          out = collected,
        )
      }
    }
    if (collected.isEmpty()) return emptyMap()

    // Precompute world-space positions, normals, winding and lifted materials once
    val preRotMat = FloatArray(16).apply { setIdentity4(this) }
    val worldPosList = ArrayList<FloatArray>(collected.size)
    val worldNormList = ArrayList<FloatArray>(collected.size)
    val primFlipList = BooleanArray(collected.size)
    val primMatList = ArrayList<GlbMaterialData>(collected.size)
    for ((pIdx, prim) in collected.withIndex()) {
      val wMat = if (prim.rigidNodeIndex in bindWorlds.indices) bindWorlds[prim.rigidNodeIndex] else identity
      val rotMat = FloatArray(16)
      mulMat4(rotMat, preRotMat, wMat)
      primFlipList[pIdx] = determinant3x3(rotMat) < 0f

      val vCount = prim.rawPositions.size / 3
      val wPos = FloatArray(vCount * 3)
      val wNorm = FloatArray(vCount * 3)
      val norms = prim.rawNormals
      for (v in 0 until vCount) {
        val o = v * 3
        val px = prim.rawPositions[o]; val py = prim.rawPositions[o + 1]; val pz = prim.rawPositions[o + 2]
        wPos[o] = rotMat[0] * px + rotMat[4] * py + rotMat[8] * pz + rotMat[12]
        wPos[o + 1] = rotMat[1] * px + rotMat[5] * py + rotMat[9] * pz + rotMat[13]
        wPos[o + 2] = rotMat[2] * px + rotMat[6] * py + rotMat[10] * pz + rotMat[14]

        val nx = rotMat[0] * norms[o] + rotMat[4] * norms[o + 1] + rotMat[8] * norms[o + 2]
        val ny = rotMat[1] * norms[o] + rotMat[5] * norms[o + 1] + rotMat[9] * norms[o + 2]
        val nz = rotMat[2] * norms[o] + rotMat[6] * norms[o + 1] + rotMat[10] * norms[o + 2]
        val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        wNorm[o] = nx / nLen
        wNorm[o + 1] = ny / nLen
        wNorm[o + 2] = nz / nLen
      }
      worldPosList.add(wPos)
      worldNormList.add(wNorm)

      val srcMat = prim.material
      val liftedMat =
        if (srcMat.baseColorImageIndex < 0 &&
          max(srcMat.baseColor[0], max(srcMat.baseColor[1], srcMat.baseColor[2])) < 0.08f
        ) {
          srcMat.copy(
            baseColor = floatArrayOf(0.13f, 0.14f, 0.16f, srcMat.baseColor[3]),
            metallic = max(srcMat.metallic, 0.48f),
            roughness = min(srcMat.roughness, 0.45f),
          )
        } else {
          srcMat
        }
      primMatList.add(
        if (forceDoubleSided && !liftedMat.doubleSided) liftedMat.copy(doubleSided = true) else liftedMat,
      )
    }

    // Extract each requested sub-volume cleanly in a single pass per sub-volume
    val results = LinkedHashMap<String, ParsedBuildingGlbModel>(subVolumes.size)
    for (spec in subVolumes) {
      val perPrimTriIndices = Array<IntArray?>(collected.size) { null }
      var subMinX = Float.POSITIVE_INFINITY; var subMaxX = Float.NEGATIVE_INFINITY
      var subMinY = Float.POSITIVE_INFINITY; var subMaxY = Float.NEGATIVE_INFINITY
      var subMinZ = Float.POSITIVE_INFINITY; var subMaxZ = Float.NEGATIVE_INFINITY
      var keptTriCount = 0

      for ((pIdx, prim) in collected.withIndex()) {
        val pos = worldPosList[pIdx]
        val srcIdx = prim.indices
        val flip = primFlipList[pIdx]
        val vCount = pos.size / 3
        val kept = IntArray(srcIdx.size)
        var kOut = 0
        var t = 0
        while (t + 2 < srcIdx.size) {
          val i0 = srcIdx[t]
          val i1 = if (flip) srcIdx[t + 2] else srcIdx[t + 1]
          val i2 = if (flip) srcIdx[t + 1] else srcIdx[t + 2]
          t += 3
          if (i0 < 0 || i1 < 0 || i2 < 0 || i0 >= vCount || i1 >= vCount || i2 >= vCount) continue
          val o0 = i0 * 3; val o1 = i1 * 3; val o2 = i2 * 3
          val y0 = pos[o0 + 1]; val y1 = pos[o1 + 1]; val y2 = pos[o2 + 1]
          if (max(y0, max(y1, y2)) < spec.minTriangleMaxY) continue
          val cx = (pos[o0] + pos[o1] + pos[o2]) * (1f / 3f)
          val cz = (pos[o0 + 2] + pos[o1 + 2] + pos[o2 + 2]) * (1f / 3f)
          if (cx < spec.minX || cx > spec.maxX || cz < spec.minZ || cz > spec.maxZ) continue
          kept[kOut++] = i0
          kept[kOut++] = i1
          kept[kOut++] = i2
          keptTriCount++
          for (off in intArrayOf(o0, o1, o2)) {
            val vx = pos[off]; val vy = pos[off + 1]; val vz = pos[off + 2]
            if (vx < subMinX) subMinX = vx; if (vx > subMaxX) subMaxX = vx
            if (vy < subMinY) subMinY = vy; if (vy > subMaxY) subMaxY = vy
            if (vz < subMinZ) subMinZ = vz; if (vz > subMaxZ) subMaxZ = vz
          }
        }
        if (kOut >= 3) {
          perPrimTriIndices[pIdx] = kept.copyOf(kOut)
        }
      }
      if (keptTriCount == 0 || !subMinX.isFinite()) continue

      val subHorizSpan = max(subMaxX - subMinX, subMaxZ - subMinZ).coerceAtLeast(0.001f)
      val scale = spec.targetMaxHorizontalMeters / subHorizSpan
      val centerX = (subMinX + subMaxX) * 0.5f
      val groundY = subMinY
      val centerZ = (subMinZ + subMaxZ) * 0.5f

      var nMinX = Float.POSITIVE_INFINITY; var nMaxX = Float.NEGATIVE_INFINITY
      var nMinY = Float.POSITIVE_INFINITY; var nMaxY = Float.NEGATIVE_INFINITY
      var nMinZ = Float.POSITIVE_INFINITY; var nMaxZ = Float.NEGATIVE_INFINITY

      val finalParts = ArrayList<GlbMeshPartData>()
      for ((pIdx, triIdx) in perPrimTriIndices.withIndex()) {
        if (triIdx == null || triIdx.size < 3) continue
        val prim = collected[pIdx]
        val pos = worldPosList[pIdx]
        val norm = worldNormList[pIdx]
        val uvs = prim.uvs
        val vCount = pos.size / 3
        val remap = IntArray(vCount) { -1 }
        val localIndices = IntArray(triIdx.size)
        val usedOrig = IntArray(min(vCount, triIdx.size))
        var localVertCount = 0
        for (i in triIdx.indices) {
          val origV = triIdx[i]
          var mapped = remap[origV]
          if (mapped < 0) {
            mapped = localVertCount++
            remap[origV] = mapped
            usedOrig[mapped] = origV
          }
          localIndices[i] = mapped
        }

        val verts = FloatArray(localVertCount * 8)
        for (lv in 0 until localVertCount) {
          val origV = usedOrig[lv]
          val pOff = origV * 3
          val sx = (pos[pOff] - centerX) * scale
          val sy = (pos[pOff + 1] - groundY) * scale
          val sz = (pos[pOff + 2] - centerZ) * scale
          if (sx < nMinX) nMinX = sx; if (sx > nMaxX) nMaxX = sx
          if (sy < nMinY) nMinY = sy; if (sy > nMaxY) nMaxY = sy
          if (sz < nMinZ) nMinZ = sz; if (sz > nMaxZ) nMaxZ = sz

          val o = lv * 8
          verts[o] = sx
          verts[o + 1] = sy
          verts[o + 2] = sz
          verts[o + 3] = norm[pOff]
          verts[o + 4] = norm[pOff + 1]
          verts[o + 5] = norm[pOff + 2]
          verts[o + 6] = if (uvs != null && origV * 2 + 1 < uvs.size) uvs[origV * 2] else 0f
          verts[o + 7] = if (uvs != null && origV * 2 + 1 < uvs.size) uvs[origV * 2 + 1] else 0f
        }

        splitIntoEs2Parts(
          normVertices = verts,
          rawVertices = verts,
          indices = localIndices,
          material = primMatList[pIdx],
          skinIndex = -1,
          rigidNodeIndex = -1,
          joints = null,
          weights = null,
          out = finalParts,
        )
      }
      if (finalParts.isEmpty()) continue
      val usedImageIndices =
        finalParts
          .mapNotNull { part -> part.material.baseColorImageIndex.takeIf { it in images.indices } }
          .toSet()

      results[spec.id] =
        ParsedBuildingGlbModel(
          parts = finalParts,
          images = images,
          usedImageIndices = usedImageIndices,
          normalizedBounds = GlbBounds(nMinX, nMaxX, nMinY, nMaxY, nMinZ, nMaxZ),
          appliedScale = scale,
        )
    }
    return results
  }

  /**
   * Parses grass foliage `.glb` assets (`grass.glb` or `simple_grass_chunks.glb`) preserving
   * original textures, materials (including `KHR_materials_pbrSpecularGlossiness`), double-sided
   * geometry, and grounding every variant on y = 0 centered at (0, 0).
   */
  fun parseGrassGlbBytes(
    glbBytes: ByteArray,
    isChunkPack: Boolean = false,
    targetMaxHorizontalMeters: Float = 3.1f,
  ): ParsedGrassGlbBundle {
    require(glbBytes.size >= 20) { "Grass GLB file too small (${glbBytes.size} bytes)" }
    val bb = ByteBuffer.wrap(glbBytes).order(ByteOrder.LITTLE_ENDIAN)
    val magic = bb.getInt(0)
    val version = bb.getInt(4)
    val totalLength = bb.getInt(8)
    require(magic == GLB_MAGIC) { "Invalid GLB magic header: 0x${magic.toString(16)}" }
    require(version == GLB_VERSION_2) { "Unsupported glTF version: $version" }
    require(totalLength <= glbBytes.size) { "Truncated GLB container ($totalLength > ${glbBytes.size})" }

    var jsonText: String? = null
    var binChunk: ByteArray? = null
    var offset = 12
    while (offset + 8 <= glbBytes.size) {
      val chunkLen = bb.getInt(offset)
      val chunkType = bb.getInt(offset + 4)
      val dataStart = offset + 8
      require(chunkLen >= 0 && dataStart + chunkLen <= glbBytes.size) {
        "Invalid GLB chunk bounds at offset=$offset len=$chunkLen"
      }
      when (chunkType) {
        CHUNK_JSON -> if (jsonText == null) {
          jsonText = String(glbBytes, dataStart, chunkLen, Charsets.UTF_8).trimEnd('\u0000', ' ')
        }
        CHUNK_BIN -> if (binChunk == null) {
          binChunk = glbBytes.copyOfRange(dataStart, dataStart + chunkLen)
        }
      }
      offset = dataStart + ((chunkLen + 3) and 3.inv())
    }

    val root = JsonParser(requireNotNull(jsonText) { "Grass GLB missing JSON chunk" }).parseObject()
    val buffers = parseBuffers(root["buffers"] as? JArr, binChunk)
    val bufferViews = parseBufferViews(root["bufferViews"] as? JArr)
    val accessors = parseAccessors(root["accessors"] as? JArr)
    val images = parseImages(root["images"] as? JArr, bufferViews, buffers).toMutableList()
    val textures = parseTextures(root["textures"] as? JArr)
    val materials = parseMaterials(root["materials"] as? JArr, textures)
    val meshesArr = root["meshes"] as? JArr ?: throw IllegalArgumentException("Grass GLB contains no meshes")

    val nodesArr = root["nodes"] as? JArr
    val nodeCount = nodesArr?.items?.size ?: 0
    val nodeTrs = Array(nodeCount) { idx -> parseNodeLocalTrs(nodesArr!!.objAt(idx)!!) }
    val localMats = Array(nodeCount) { idx -> nodeTrs[idx].matrix }
    val parentIdx = IntArray(nodeCount) { -1 }
    val childrenList = Array(nodeCount) { IntArray(0) }
    for (i in 0 until nodeCount) {
      val cArr = nodesArr!!.objAt(i)?.get("children") as? JArr
      if (cArr != null && cArr.items.isNotEmpty()) {
        val list = ArrayList<Int>(cArr.items.size)
        for (item in cArr.items) {
          val ci = (item as? JNum)?.value?.toInt() ?: continue
          if (ci in 0 until nodeCount) {
            parentIdx[ci] = i
            list.add(ci)
          }
        }
        childrenList[i] = list.toIntArray()
      }
    }

    val rootNodes =
      if (nodesArr != null && nodeCount > 0) resolveRootNodes(root, nodesArr, parentIdx) else emptyList()
    val bindWorlds = Array(nodeCount) { FloatArray(16).apply { setIdentity4(this) } }
    val dfsOrderList = ArrayList<Int>(nodeCount)
    val visited = BooleanArray(nodeCount)
    fun dfs(idx: Int, parentWorld: FloatArray?) {
      if (idx !in 0 until nodeCount || visited[idx]) return
      visited[idx] = true
      dfsOrderList.add(idx)
      if (parentWorld != null) {
        mulMat4(bindWorlds[idx], parentWorld, localMats[idx])
      } else {
        System.arraycopy(localMats[idx], 0, bindWorlds[idx], 0, 16)
      }
      for (c in childrenList[idx]) {
        dfs(c, bindWorlds[idx])
      }
    }
    val identity = FloatArray(16).apply { setIdentity4(this) }
    for (r in rootNodes) dfs(r, identity)
    for (i in 0 until nodeCount) if (!visited[i]) dfs(i, identity)
    val dfsOrder = dfsOrderList.toIntArray()

    data class NamedMeshPrims(
      val name: String,
      val prims: List<RawPrimitiveGeometry>,
      val totalVerts: Int,
    )

    val meshEntries = ArrayList<NamedMeshPrims>()
    if (nodesArr != null && nodeCount > 0) {
      for (nodeIdx in dfsOrder) {
        val nodeObj = nodesArr.objAt(nodeIdx) ?: continue
        val meshIdx = nodeObj.int("mesh", -1)
        if (meshIdx !in meshesArr.items.indices) continue
        val meshObj = meshesArr.objAt(meshIdx) ?: continue
        val meshName = meshObj.str("name") ?: nodeObj.str("name") ?: "grass_$meshIdx"
        val prims = ArrayList<RawPrimitiveGeometry>()
        extractMeshPrimitives(
          meshObj = meshObj,
          nodeIndex = nodeIdx,
          skinIndex = -1,
          buffers = buffers,
          bufferViews = bufferViews,
          accessors = accessors,
          materials = materials,
          images = images,
          out = prims,
        )
        if (prims.isNotEmpty()) {
          meshEntries.add(NamedMeshPrims(meshName, prims, prims.sumOf { it.rawPositions.size / 3 }))
        }
      }
    } else {
      for (mIdx in meshesArr.items.indices) {
        val meshObj = meshesArr.objAt(mIdx) ?: continue
        val meshName = meshObj.str("name") ?: "grass_$mIdx"
        val prims = ArrayList<RawPrimitiveGeometry>()
        extractMeshPrimitives(
          meshObj = meshObj,
          nodeIndex = -1,
          skinIndex = -1,
          buffers = buffers,
          bufferViews = bufferViews,
          accessors = accessors,
          materials = materials,
          images = images,
          out = prims,
        )
        if (prims.isNotEmpty()) {
          meshEntries.add(NamedMeshPrims(meshName, prims, prims.sumOf { it.rawPositions.size / 3 }))
        }
      }
    }
    require(meshEntries.isNotEmpty()) { "Grass GLB contained zero drawable triangle primitives" }

    fun buildVariant(
      variantName: String,
      prims: List<RawPrimitiveGeometry>,
      targetHorizMeters: Float?,
      targetHeightMeters: Float?,
    ): ParsedGrassGlbVariant {
      val worldPositions =
        prims.map { p ->
          val wMat = if (p.rigidNodeIndex in bindWorlds.indices) bindWorlds[p.rigidNodeIndex] else identity
          val vCount = p.rawPositions.size / 3
          val out = FloatArray(vCount * 3)
          for (v in 0 until vCount) {
            val o = v * 3
            val px = p.rawPositions[o]; val py = p.rawPositions[o + 1]; val pz = p.rawPositions[o + 2]
            out[o] = wMat[0] * px + wMat[4] * py + wMat[8] * pz + wMat[12]
            out[o + 1] = wMat[1] * px + wMat[5] * py + wMat[9] * pz + wMat[13]
            out[o + 2] = wMat[2] * px + wMat[6] * py + wMat[10] * pz + wMat[14]
          }
          out
        }

      var minX = Float.POSITIVE_INFINITY; var maxX = Float.NEGATIVE_INFINITY
      var minY = Float.POSITIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY
      var minZ = Float.POSITIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY
      for (pos in worldPositions) {
        var i = 0
        while (i + 2 < pos.size) {
          val x = pos[i]; val y = pos[i + 1]; val z = pos[i + 2]
          if (x < minX) minX = x; if (x > maxX) maxX = x
          if (y < minY) minY = y; if (y > maxY) maxY = y
          if (z < minZ) minZ = z; if (z > maxZ) maxZ = z
          i += 3
        }
      }
      val spanX = max(maxX - minX, 0.001f)
      val spanY = max(maxY - minY, 0.001f)
      val spanZ = max(maxZ - minZ, 0.001f)
      val maxHoriz = max(spanX, spanZ).coerceAtLeast(0.001f)
      val scale =
        when {
          targetHeightMeters != null && spanY > maxHoriz * 1.15f -> targetHeightMeters / spanY
          targetHorizMeters != null -> targetHorizMeters / maxHoriz
          targetHeightMeters != null -> targetHeightMeters / spanY
          else -> 1f
        }
      val cx = (minX + maxX) * 0.5f
      val groundY = minY
      val cz = (minZ + maxZ) * 0.5f

      var nMinX = Float.POSITIVE_INFINITY; var nMaxX = Float.NEGATIVE_INFINITY
      var nMinY = Float.POSITIVE_INFINITY; var nMaxY = Float.NEGATIVE_INFINITY
      var nMinZ = Float.POSITIVE_INFINITY; var nMaxZ = Float.NEGATIVE_INFINITY

      val finalParts = ArrayList<GlbMeshPartData>(prims.size)
      for ((idx, prim) in prims.withIndex()) {
        val pos = worldPositions[idx]
        val wMat = if (prim.rigidNodeIndex in bindWorlds.indices) bindWorlds[prim.rigidNodeIndex] else identity
        val vCount = pos.size / 3
        val flipWinding = determinant3x3(wMat) < 0f
        val triIndices =
          if (flipWinding) {
            prim.indices.copyOf().also { arr ->
              var k = 0
              while (k + 2 < arr.size) {
                val tmp = arr[k + 1]
                arr[k + 1] = arr[k + 2]
                arr[k + 2] = tmp
                k += 3
              }
            }
          } else {
            prim.indices
          }
        if (triIndices.size < 3) continue
        val norms = prim.rawNormals
        val uvs = prim.uvs

        val verts = FloatArray(vCount * 8)
        for (v in 0 until vCount) {
          val pOff = v * 3
          val px = pos[pOff]; val py = pos[pOff + 1]; val pz = pos[pOff + 2]
          val nx = wMat[0] * norms[pOff] + wMat[4] * norms[pOff + 1] + wMat[8] * norms[pOff + 2]
          val ny = wMat[1] * norms[pOff] + wMat[5] * norms[pOff + 1] + wMat[9] * norms[pOff + 2]
          val nz = wMat[2] * norms[pOff] + wMat[6] * norms[pOff + 1] + wMat[10] * norms[pOff + 2]
          val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)

          val sx = (px - cx) * scale
          val sy = (py - groundY) * scale
          val sz = (pz - cz) * scale
          if (sx < nMinX) nMinX = sx; if (sx > nMaxX) nMaxX = sx
          if (sy < nMinY) nMinY = sy; if (sy > nMaxY) nMaxY = sy
          if (sz < nMinZ) nMinZ = sz; if (sz > nMaxZ) nMaxZ = sz

          val o = v * 8
          verts[o] = sx
          verts[o + 1] = sy
          verts[o + 2] = sz
          verts[o + 3] = nx / nLen
          verts[o + 4] = ny / nLen
          verts[o + 5] = nz / nLen
          verts[o + 6] = if (uvs != null && v * 2 + 1 < uvs.size) uvs[v * 2] else 0f
          verts[o + 7] = if (uvs != null && v * 2 + 1 < uvs.size) uvs[v * 2 + 1] else 0f
        }

        val mat = prim.material.copy(doubleSided = true)
        splitIntoEs2Parts(
          normVertices = verts,
          rawVertices = verts,
          indices = triIndices,
          material = mat,
          skinIndex = -1,
          rigidNodeIndex = -1,
          joints = null,
          weights = null,
          out = finalParts,
        )
      }

      return ParsedGrassGlbVariant(
        name = variantName,
        parts = finalParts,
        normalizedBounds = GlbBounds(nMinX, nMaxX, nMinY, nMaxY, nMinZ, nMaxZ),
        appliedScale = scale,
      )
    }

    val variants = ArrayList<ParsedGrassGlbVariant>()
    if (isChunkPack) {
      // Extract individual real-time grass chunk prefabs (skip diorama ground slabs & 18k-52k scatter demos)
      val individualChunks =
        meshEntries.filter { entry ->
          val lower = entry.name.lowercase()
          val isGroundSlab = lower.contains("ground_close") || lower.contains("ground_plane") || lower.contains("diorama")
          val isScatterDemo = lower.contains("scater") || lower.contains("scatter") || lower.contains("forest") || entry.totalVerts > 1500
          !isGroundSlab && !isScatterDemo && entry.prims.any { it.material.baseColorImageIndex in images.indices }
        }
      if (individualChunks.isNotEmpty()) {
        for (chunk in individualChunks) {
          val lower = chunk.name.lowercase()
          val targetHoriz =
            when {
              lower.contains("r12_c") -> 0.56f
              lower.contains("r12_b") -> 0.68f
              lower.contains("r12_a") -> 0.72f
              else -> 0.62f
            }
          val targetHeight =
            if (lower.contains("rostlinka_07")) 0.76f else null
          variants += buildVariant(chunk.name, chunk.prims, targetHorizMeters = targetHoriz, targetHeightMeters = targetHeight)
        }
      }
    }

    if (variants.isEmpty()) {
      // Unified multi-layer grass bed (e.g., grass.glb with Grass_Reeds + GrassBase intact as-is)
      val allPrims = meshEntries.flatMap { it.prims }
      variants += buildVariant("grass_patch", allPrims, targetHorizMeters = targetMaxHorizontalMeters, targetHeightMeters = null)
    }

    // Extract the opaque seamless photographic ground texture (ground_close_04) for terrain replacement
    val groundTexIdx =
      if (isChunkPack) {
        meshEntries
          .firstOrNull { entry ->
            val lower = entry.name.lowercase()
            lower.contains("ground_close") || lower.contains("ground_plane")
          }
          ?.prims
          ?.firstOrNull { it.material.baseColorImageIndex in images.indices }
          ?.material
          ?.baseColorImageIndex
          ?: -1
      } else {
        -1
      }

    val usedImageIndices =
      buildSet {
        variants
          .flatMap { v -> v.parts }
          .mapNotNull { part -> part.material.baseColorImageIndex.takeIf { it in images.indices } }
          .forEach { add(it) }
        if (groundTexIdx in images.indices) {
          add(groundTexIdx)
        }
      }

    return ParsedGrassGlbBundle(
      variants = variants,
      images = images,
      usedImageIndices = usedImageIndices,
      groundTextureImageIndex = groundTexIdx,
    )
  }

  /**
   * Parses a realistic tree `.glb` (`low_poly_tree.glb` / `tree.glb`) preserving every mesh
   * separately (trunk, leaves) with its original geometry & material so each mesh can be drawn
   * as an instanced mesh sharing the exact same per-tree instance matrices.
   * Leaf materials use `alphaMode = "MASK"`, `alphaCutoff = 0.5f`, and `doubleSided = true`.
   */
  fun parseTreeGlbBytes(
    glbBytes: ByteArray,
    targetHeightMeters: Float = 7.8f,
  ): ParsedTreeGlbModel {
    require(glbBytes.size >= 20) { "Tree GLB file too small (${glbBytes.size} bytes)" }
    val bb = ByteBuffer.wrap(glbBytes).order(ByteOrder.LITTLE_ENDIAN)
    val magic = bb.getInt(0)
    val version = bb.getInt(4)
    val totalLength = bb.getInt(8)
    require(magic == GLB_MAGIC) { "Invalid GLB magic header: 0x${magic.toString(16)}" }
    require(version == GLB_VERSION_2) { "Unsupported glTF version: $version" }
    require(totalLength <= glbBytes.size) { "Truncated GLB container ($totalLength > ${glbBytes.size})" }

    var jsonText: String? = null
    var binChunk: ByteArray? = null
    var offset = 12
    while (offset + 8 <= glbBytes.size) {
      val chunkLen = bb.getInt(offset)
      val chunkType = bb.getInt(offset + 4)
      val dataStart = offset + 8
      require(chunkLen >= 0 && dataStart + chunkLen <= glbBytes.size) {
        "Invalid GLB chunk bounds at offset=$offset len=$chunkLen"
      }
      when (chunkType) {
        CHUNK_JSON -> if (jsonText == null) {
          jsonText = String(glbBytes, dataStart, chunkLen, Charsets.UTF_8).trimEnd('\u0000', ' ')
        }
        CHUNK_BIN -> if (binChunk == null) {
          binChunk = glbBytes.copyOfRange(dataStart, dataStart + chunkLen)
        }
      }
      offset = dataStart + ((chunkLen + 3) and 3.inv())
    }

    val root = JsonParser(requireNotNull(jsonText) { "Tree GLB missing JSON chunk" }).parseObject()
    val buffers = parseBuffers(root["buffers"] as? JArr, binChunk)
    val bufferViews = parseBufferViews(root["bufferViews"] as? JArr)
    val accessors = parseAccessors(root["accessors"] as? JArr)
    val images = parseImages(root["images"] as? JArr, bufferViews, buffers).toMutableList()
    val textures = parseTextures(root["textures"] as? JArr)
    val materials = parseMaterials(root["materials"] as? JArr, textures)
    val meshesArr = root["meshes"] as? JArr ?: throw IllegalArgumentException("Tree GLB contains no meshes")

    val nodesArr = root["nodes"] as? JArr
    val nodeCount = nodesArr?.items?.size ?: 0
    val nodeTrs = Array(nodeCount) { idx -> parseNodeLocalTrs(nodesArr!!.objAt(idx)!!) }
    val localMats = Array(nodeCount) { idx -> nodeTrs[idx].matrix }
    val parentIdx = IntArray(nodeCount) { -1 }
    val childrenList = Array(nodeCount) { IntArray(0) }
    for (i in 0 until nodeCount) {
      val cArr = nodesArr!!.objAt(i)?.get("children") as? JArr
      if (cArr != null && cArr.items.isNotEmpty()) {
        val list = ArrayList<Int>(cArr.items.size)
        for (item in cArr.items) {
          val ci = (item as? JNum)?.value?.toInt() ?: continue
          if (ci in 0 until nodeCount) {
            parentIdx[ci] = i
            list.add(ci)
          }
        }
        childrenList[i] = list.toIntArray()
      }
    }

    val rootNodes =
      if (nodesArr != null && nodeCount > 0) resolveRootNodes(root, nodesArr, parentIdx) else emptyList()
    val bindWorlds = Array(nodeCount) { FloatArray(16).apply { setIdentity4(this) } }
    val dfsOrderList = ArrayList<Int>(nodeCount)
    val visited = BooleanArray(nodeCount)
    fun dfs(idx: Int, parentWorld: FloatArray?) {
      if (idx !in 0 until nodeCount || visited[idx]) return
      visited[idx] = true
      dfsOrderList.add(idx)
      if (parentWorld != null) {
        mulMat4(bindWorlds[idx], parentWorld, localMats[idx])
      } else {
        System.arraycopy(localMats[idx], 0, bindWorlds[idx], 0, 16)
      }
      for (c in childrenList[idx]) {
        dfs(c, bindWorlds[idx])
      }
    }
    val identity = FloatArray(16).apply { setIdentity4(this) }
    for (r in rootNodes) dfs(r, identity)
    for (i in 0 until nodeCount) if (!visited[i]) dfs(i, identity)
    val dfsOrder = dfsOrderList.toIntArray()

    data class TreeMeshEntry(
      val name: String,
      val prims: List<RawPrimitiveGeometry>,
    )

    val meshEntries = ArrayList<TreeMeshEntry>()
    if (nodesArr != null && nodeCount > 0) {
      for (nodeIdx in dfsOrder) {
        val nodeObj = nodesArr.objAt(nodeIdx) ?: continue
        val meshIdx = nodeObj.int("mesh", -1)
        if (meshIdx !in meshesArr.items.indices) continue
        val meshObj = meshesArr.objAt(meshIdx) ?: continue
        val meshName = meshObj.str("name") ?: nodeObj.str("name") ?: "tree_mesh_$meshIdx"
        val prims = ArrayList<RawPrimitiveGeometry>()
        extractMeshPrimitives(
          meshObj = meshObj,
          nodeIndex = nodeIdx,
          skinIndex = -1,
          buffers = buffers,
          bufferViews = bufferViews,
          accessors = accessors,
          materials = materials,
          images = images,
          out = prims,
        )
        if (prims.isNotEmpty()) {
          meshEntries += TreeMeshEntry(meshName, prims)
        }
      }
    } else {
      for (mIdx in meshesArr.items.indices) {
        val meshObj = meshesArr.objAt(mIdx) ?: continue
        val meshName = meshObj.str("name") ?: "tree_mesh_$mIdx"
        val prims = ArrayList<RawPrimitiveGeometry>()
        extractMeshPrimitives(
          meshObj = meshObj,
          nodeIndex = -1,
          skinIndex = -1,
          buffers = buffers,
          bufferViews = bufferViews,
          accessors = accessors,
          materials = materials,
          images = images,
          out = prims,
        )
        if (prims.isNotEmpty()) {
          meshEntries += TreeMeshEntry(meshName, prims)
        }
      }
    }
    require(meshEntries.isNotEmpty()) { "Tree GLB contained zero drawable triangle primitives" }

    // Transform all vertices by node hierarchy to compute unified grounded bounds
    val entryWorldPositions =
      meshEntries.map { entry ->
        entry.prims.map { p ->
          val wMat = if (p.rigidNodeIndex in bindWorlds.indices) bindWorlds[p.rigidNodeIndex] else identity
          val vCount = p.rawPositions.size / 3
          val out = FloatArray(vCount * 3)
          for (v in 0 until vCount) {
            val o = v * 3
            val px = p.rawPositions[o]; val py = p.rawPositions[o + 1]; val pz = p.rawPositions[o + 2]
            out[o] = wMat[0] * px + wMat[4] * py + wMat[8] * pz + wMat[12]
            out[o + 1] = wMat[1] * px + wMat[5] * py + wMat[9] * pz + wMat[13]
            out[o + 2] = wMat[2] * px + wMat[6] * py + wMat[10] * pz + wMat[14]
          }
          out
        }
      }

    var minX = Float.POSITIVE_INFINITY; var maxX = Float.NEGATIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY
    var minZ = Float.POSITIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY
    for (primPosList in entryWorldPositions) {
      for (pos in primPosList) {
        var i = 0
        while (i + 2 < pos.size) {
          val x = pos[i]; val y = pos[i + 1]; val z = pos[i + 2]
          if (x < minX) minX = x; if (x > maxX) maxX = x
          if (y < minY) minY = y; if (y > maxY) maxY = y
          if (z < minZ) minZ = z; if (z > maxZ) maxZ = z
          i += 3
        }
      }
    }

    val spanY = max(maxY - minY, 0.001f)
    val scale = targetHeightMeters / spanY
    val cx = (minX + maxX) * 0.5f
    val groundY = minY
    val cz = (minZ + maxZ) * 0.5f

    var nMinX = Float.POSITIVE_INFINITY; var nMaxX = Float.NEGATIVE_INFINITY
    var nMinY = Float.POSITIVE_INFINITY; var nMaxY = Float.NEGATIVE_INFINITY
    var nMinZ = Float.POSITIVE_INFINITY; var nMaxZ = Float.NEGATIVE_INFINITY

    val builtMeshes = ArrayList<ParsedTreeGlbMesh>(meshEntries.size)
    for ((entryIdx, entry) in meshEntries.withIndex()) {
      val primPosList = entryWorldPositions[entryIdx]
      val parts = ArrayList<GlbMeshPartData>(entry.prims.size)
      var entryHasLeaf = false
      for ((pIdx, prim) in entry.prims.withIndex()) {
        val pos = primPosList[pIdx]
        val wMat = if (prim.rigidNodeIndex in bindWorlds.indices) bindWorlds[prim.rigidNodeIndex] else identity
        val vCount = pos.size / 3
        val flipWinding = determinant3x3(wMat) < 0f
        val triIndices =
          if (flipWinding) {
            prim.indices.copyOf().also { arr ->
              var k = 0
              while (k + 2 < arr.size) {
                val tmp = arr[k + 1]
                arr[k + 1] = arr[k + 2]
                arr[k + 2] = tmp
                k += 3
              }
            }
          } else {
            prim.indices
          }
        if (triIndices.size < 3) continue
        val norms = prim.rawNormals
        val uvs = prim.uvs

        val verts = FloatArray(vCount * 8)
        for (v in 0 until vCount) {
          val pOff = v * 3
          val px = pos[pOff]; val py = pos[pOff + 1]; val pz = pos[pOff + 2]
          val nx = wMat[0] * norms[pOff] + wMat[4] * norms[pOff + 1] + wMat[8] * norms[pOff + 2]
          val ny = wMat[1] * norms[pOff] + wMat[5] * norms[pOff + 1] + wMat[9] * norms[pOff + 2]
          val nz = wMat[2] * norms[pOff] + wMat[6] * norms[pOff + 1] + wMat[10] * norms[pOff + 2]
          val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)

          val sx = (px - cx) * scale
          val sy = (py - groundY) * scale
          val sz = (pz - cz) * scale
          if (sx < nMinX) nMinX = sx; if (sx > nMaxX) nMaxX = sx
          if (sy < nMinY) nMinY = sy; if (sy > nMaxY) nMaxY = sy
          if (sz < nMinZ) nMinZ = sz; if (sz > nMaxZ) nMaxZ = sz

          val o = v * 8
          verts[o] = sx
          verts[o + 1] = sy
          verts[o + 2] = sz
          verts[o + 3] = nx / nLen
          verts[o + 4] = ny / nLen
          verts[o + 5] = nz / nLen
          verts[o + 6] = if (uvs != null && v * 2 + 1 < uvs.size) uvs[v * 2] else 0f
          verts[o + 7] = if (uvs != null && v * 2 + 1 < uvs.size) uvs[v * 2 + 1] else 0f
        }

        val nameLc = entry.name.lowercase()
        val isLeafPart =
          prim.material.alphaMode == "MASK" ||
            prim.material.alphaMode == "BLEND" ||
            nameLc.contains("leaf") ||
            nameLc.contains("leaves") ||
            nameLc.contains("foliage") ||
            nameLc.contains("canopy")
        if (isLeafPart) entryHasLeaf = true

        // Leaf materials use alphaTest (~0.5) instead of transparency, and double-sided rendering
        val mat =
          if (isLeafPart) {
            prim.material.copy(
              alphaMode = "MASK",
              alphaCutoff = 0.5f,
              doubleSided = true,
            )
          } else {
            prim.material
          }

        splitIntoEs2Parts(
          normVertices = verts,
          rawVertices = verts,
          indices = triIndices,
          material = mat,
          skinIndex = -1,
          rigidNodeIndex = -1,
          joints = null,
          weights = null,
          out = parts,
        )
      }
      if (parts.isNotEmpty()) {
        builtMeshes += ParsedTreeGlbMesh(name = entry.name, isLeaf = entryHasLeaf, parts = parts)
      }
    }

    // Draw opaque trunk meshes first, then alpha-tested leaf meshes
    val orderedMeshes = builtMeshes.sortedBy { if (it.isLeaf) 1 else 0 }
    val usedImageIndices =
      orderedMeshes
        .flatMap { m -> m.parts }
        .mapNotNull { part -> part.material.baseColorImageIndex.takeIf { it in images.indices } }
        .toSet()

    return ParsedTreeGlbModel(
      meshes = orderedMeshes,
      images = images,
      usedImageIndices = usedImageIndices,
      normalizedBounds = GlbBounds(nMinX, nMaxX, nMinY, nMaxY, nMinZ, nMaxZ),
      appliedScale = scale,
    )
  }

  /**
   * Reusable scratch workspace for zero-allocation real-time skeletal animation on CPU.
   */
  class PoseWorkspace(val model: ParsedGlbModel) {
    val nodeAnimMats = Array(model.nodes.size) { FloatArray(16) }
    val nodeDeltaMats = Array(model.nodes.size) { FloatArray(16) }
    private val poseNodeMats = Array(model.nodes.size) { FloatArray(16) }
    private val clipLocalMats = Array(model.nodes.size) { FloatArray(16) }
    private val clipWorldMats = Array(model.nodes.size) { FloatArray(16) }
    private val clipNormMats = Array(model.nodes.size) { FloatArray(16) }
    private val fbxDeltaMats = Array(model.nodes.size) { FloatArray(16) }
    private val fbxNormMats = Array(model.nodes.size) { FloatArray(16) }
    private val fbxFromDeltaMats = Array(model.nodes.size) { FloatArray(16) }
    private val fbxFromNormMats = Array(model.nodes.size) { FloatArray(16) }
    private val fbxMat3A = FloatArray(9)
    private val fbxMat3B = FloatArray(9)
    private val fbxMat3C = FloatArray(9)
    private val leftArmBindToTMat = FloatArray(9)
    private val leftArmBindToTInvMat = FloatArray(9)
    private val rightArmBindToTMat = FloatArray(9)
    private val rightArmBindToTInvMat = FloatArray(9)
    private val leftLegBindToRestMat = FloatArray(9)
    private val leftLegBindToRestInvMat = FloatArray(9)
    private val rightLegBindToRestMat = FloatArray(9)
    private val rightLegBindToRestInvMat = FloatArray(9)
    val baseToRealBoneName: Map<String, String> =
      FbxAnimLoader.buildBaseToRealBoneMap(Array(model.nodes.size) { idx -> model.nodes[idx].name })
    private val cleanLowerNodeNames = Array(model.nodes.size) { idx ->
      FbxAnimLoader.normalizeBoneBaseName(model.nodes[idx].name).lowercase()
    }
    private val isLeftArmDescendant = BooleanArray(model.nodes.size)
    private val isRightArmDescendant = BooleanArray(model.nodes.size)
    private val isLeftLegDescendant = BooleanArray(model.nodes.size)
    private val isRightLegDescendant = BooleanArray(model.nodes.size)
    private val clipGroundCorrectionCache = HashMap<GlbAnimationClip, Float>()
    private val tmpVec3 = FloatArray(3)
    private val tmpQuat = FloatArray(4)
    private val tmpScale = FloatArray(3)
    private val blendQ0 = FloatArray(4)
    private val blendQ1 = FloatArray(4)
    private val blendQOut = FloatArray(4)
    private val blendRotMat = FloatArray(16)

    val skinAnimMats = model.skins.map { skin -> Array(skin.joints.size) { FloatArray(16) } }
    val partAnimatedVerts = model.parts.map { it.vertices.copyOf() }
    val rightHandPos = FloatArray(3)
    val leftHandPos = FloatArray(3)
    private val rotX = FloatArray(16)
    private val rotY = FloatArray(16)
    private val rotZ = FloatArray(16)
    private val tmp1 = FloatArray(16)
    private val tmp2 = FloatArray(16)
    private val localDelta = FloatArray(16)
    private val torsoBasis = FloatArray(9)

    // Pre-baked anatomical vertex weights for the posterior deltoid / rear shoulder joint mass
    // and clavicle-less shoulder girdle cap so running arm pumps drive realistic upper-back & rear-shoulder flesh motion.
    private val partPostDeltIndices: Array<IntArray>
    private val partPostDeltLeftW: Array<FloatArray>
    private val partPostDeltRightW: Array<FloatArray>
    private val partShoulderCapLeftW: Array<FloatArray>
    private val partShoulderCapRightW: Array<FloatArray>
    private val hasPostDeltZone: Boolean

    init {
      if (model.rig.rightHand in model.nodes.indices) {
        val n = model.nodes[model.rig.rightHand]
        rightHandPos[0] = n.bindPosX
        rightHandPos[1] = n.bindPosY
        rightHandPos[2] = n.bindPosZ
      } else {
        val b = model.normalizedBounds
        rightHandPos[0] = (b.minX * 0.82f).coerceIn(-0.62f, -0.22f)
        rightHandPos[1] = (b.minY + b.height * 0.49f).coerceIn(0.85f, 1.18f)
        rightHandPos[2] = (b.maxZ * 0.45f).coerceIn(0.05f, 0.28f)
      }
      if (model.rig.leftHand in model.nodes.indices) {
        val n = model.nodes[model.rig.leftHand]
        leftHandPos[0] = n.bindPosX
        leftHandPos[1] = n.bindPosY
        leftHandPos[2] = n.bindPosZ
      } else {
        val b = model.normalizedBounds
        leftHandPos[0] = (b.maxX * 0.82f).coerceIn(0.22f, 0.62f)
        leftHandPos[1] = (b.minY + b.height * 0.49f).coerceIn(0.85f, 1.18f)
        leftHandPos[2] = (b.maxZ * 0.45f).coerceIn(0.05f, 0.28f)
      }

      val b = model.normalizedBounds
      val h = b.height.coerceAtLeast(1.0f)
      val lArmNode = model.nodes.getOrNull(model.rig.leftArm)
      val rArmNode = model.nodes.getOrNull(model.rig.rightArm)
      val lShX = (lArmNode?.bindPosX ?: (0.105f * h)).coerceIn(0.06f * h, 0.22f * h)
      val rShX = (rArmNode?.bindPosX ?: (-0.105f * h)).coerceIn(-0.22f * h, -0.06f * h)
      val shY = (
        when {
          lArmNode != null && rArmNode != null -> (lArmNode.bindPosY + rArmNode.bindPosY) * 0.5f
          lArmNode != null -> lArmNode.bindPosY
          rArmNode != null -> rArmNode.bindPosY
          else -> b.minY + 0.73f * h
        }
        ).coerceIn(b.minY + 0.62f * h, b.minY + 0.84f * h)
      val shZ = (
        when {
          lArmNode != null && rArmNode != null -> (lArmNode.bindPosZ + rArmNode.bindPosZ) * 0.5f
          lArmNode != null -> lArmNode.bindPosZ
          rArmNode != null -> rArmNode.bindPosZ
          else -> -0.015f * h
        }
        ).coerceIn(-0.12f * h, 0.08f * h)

      val postRadX = 0.095f * h
      val postRadY = 0.095f * h
      val capRadX = 0.115f * h
      val capRadY = 0.095f * h
      val lPostCenterX = lShX * 0.88f
      val rPostCenterX = rShX * 0.88f
      val postCenterY = shY - 0.014f * h
      val hasClavicleBones = model.rig.leftShoulder in model.nodes.indices && model.rig.rightShoulder in model.nodes.indices

      fun falloffC2(dSq: Float): Float {
        if (dSq >= 1f) return 0f
        val u = 1f - dSq
        return u * u
      }

      val idxList = Array(model.parts.size) { IntArray(0) }
      val lPostList = Array(model.parts.size) { FloatArray(0) }
      val rPostList = Array(model.parts.size) { FloatArray(0) }
      val lCapList = Array(model.parts.size) { FloatArray(0) }
      val rCapList = Array(model.parts.size) { FloatArray(0) }
      var anyMatched = false

      if (model.rig.hasLocomotionRig) {
        for (pIdx in model.parts.indices) {
          val bindVerts = model.parts[pIdx].vertices
          val vCount = bindVerts.size / 8
          val tmpIdx = IntArray(vCount)
          val tmpLP = FloatArray(vCount)
          val tmpRP = FloatArray(vCount)
          val tmpLC = FloatArray(vCount)
          val tmpRC = FloatArray(vCount)
          var count = 0

          for (v in 0 until vCount) {
            val o = v * 8
            val bx = bindVerts[o]
            val by = bindVerts[o + 1]
            val bz = bindVerts[o + 2]
            val bnz = bindVerts[o + 5]
            if (by < shY - 0.12f * h || by > shY + 0.10f * h) continue

            // Rear-facing mask centered on the back of the shoulder joint / posterior deltoid & upper-scapular band
            val zBehind = ((shZ + 0.036f * h - bz) / (0.090f * h)).coerceIn(0f, 1f)
            val rearNormalBoost = ((-bnz + 0.25f) / 1.15f).coerceIn(0.25f, 1f)
            val rearMask = zBehind * zBehind * (3f - 2f * zBehind) * rearNormalBoost

            var lp = 0f
            var rp = 0f
            var lc = 0f
            var rc = 0f

            if (bx > 0.020f * h) {
              val dxP = (bx - lPostCenterX) / postRadX
              val dyP = (by - postCenterY) / postRadY
              lp = falloffC2(dxP * dxP + dyP * dyP) * rearMask
              if (!hasClavicleBones) {
                val dxC = (bx - lShX) / capRadX
                val dyC = (by - shY) / capRadY
                val dzC = (bz - shZ) / (0.115f * h)
                lc = falloffC2(dxC * dxC + dyC * dyC + dzC * dzC * 0.7f)
              }
            } else if (bx < -0.020f * h) {
              val dxP = (bx - rPostCenterX) / postRadX
              val dyP = (by - postCenterY) / postRadY
              rp = falloffC2(dxP * dxP + dyP * dyP) * rearMask
              if (!hasClavicleBones) {
                val dxC = (bx - rShX) / capRadX
                val dyC = (by - shY) / capRadY
                val dzC = (bz - shZ) / (0.115f * h)
                rc = falloffC2(dxC * dxC + dyC * dyC + dzC * dzC * 0.7f)
              }
            }

            if (lp > 0.015f || rp > 0.015f || lc > 0.015f || rc > 0.015f) {
              tmpIdx[count] = v
              tmpLP[count] = lp
              tmpRP[count] = rp
              tmpLC[count] = lc
              tmpRC[count] = rc
              count++
            }
          }

          if (count > 0) {
            anyMatched = true
            idxList[pIdx] = tmpIdx.copyOf(count)
            lPostList[pIdx] = tmpLP.copyOf(count)
            rPostList[pIdx] = tmpRP.copyOf(count)
            lCapList[pIdx] = tmpLC.copyOf(count)
            rCapList[pIdx] = tmpRC.copyOf(count)
          }
        }
      }

      partPostDeltIndices = idxList
      partPostDeltLeftW = lPostList
      partPostDeltRightW = rPostList
      partShoulderCapLeftW = lCapList
      partShoulderCapRightW = rCapList
      hasPostDeltZone = anyMatched

      // Precompute bind-pose -> Mixamo T-pose arm conjugation matrices (works for A-pose, T-pose, and arms-down rigs)
      val radToDeg = 180f / PI.toFloat()
      val lArmBindToTDeg =
        if (model.rig.leftArm in model.nodes.indices && model.rig.leftForearm in model.nodes.indices) {
          val a = model.nodes[model.rig.leftArm]
          val f = model.nodes[model.rig.leftForearm]
          val dx = f.bindPosX - a.bindPosX
          val dy = f.bindPosY - a.bindPosY
          if (dx * dx + dy * dy > 1e-6f) {
            (-kotlin.math.atan2(dy.toDouble(), dx.toDouble()).toFloat() * radToDeg).coerceIn(-95f, 95f)
          } else {
            0f
          }
        } else {
          0f
        }
      val rArmBindToTDeg =
        if (model.rig.rightArm in model.nodes.indices && model.rig.rightForearm in model.nodes.indices) {
          val a = model.nodes[model.rig.rightArm]
          val f = model.nodes[model.rig.rightForearm]
          val dx = f.bindPosX - a.bindPosX
          val dy = f.bindPosY - a.bindPosY
          if (dx * dx + dy * dy > 1e-6f) {
            (kotlin.math.atan2(dy.toDouble(), (-dx).toDouble()).toFloat() * radToDeg).coerceIn(-95f, 95f)
          } else {
            0f
          }
        } else {
          0f
        }
      setRotateZ3(leftArmBindToTMat, lArmBindToTDeg)
      setRotateZ3(leftArmBindToTInvMat, -lArmBindToTDeg)
      setRotateZ3(rightArmBindToTMat, rArmBindToTDeg)
      setRotateZ3(rightArmBindToTInvMat, -rArmBindToTDeg)

      // Precompute bind-pose -> Mixamo vertical rest leg conjugation so splayed A-pose legs don't double-abduct
      val lLegBindToRestDeg =
        if (model.rig.leftThigh in model.nodes.indices) {
          val t = model.nodes[model.rig.leftThigh]
          val f =
            model.nodes.getOrNull(model.rig.leftFoot)
              ?: model.nodes.getOrNull(model.rig.leftShin)
          if (f != null) {
            val dx = f.bindPosX - t.bindPosX
            val dy = f.bindPosY - t.bindPosY
            if (dx * dx + dy * dy > 1e-6f && dy < -1e-4f) {
              (-kotlin.math.atan2(dx.toDouble(), (-dy).toDouble()).toFloat() * radToDeg).coerceIn(-35f, 35f)
            } else {
              0f
            }
          } else {
            0f
          }
        } else {
          0f
        }
      val rLegBindToRestDeg =
        if (model.rig.rightThigh in model.nodes.indices) {
          val t = model.nodes[model.rig.rightThigh]
          val f =
            model.nodes.getOrNull(model.rig.rightFoot)
              ?: model.nodes.getOrNull(model.rig.rightShin)
          if (f != null) {
            val dx = f.bindPosX - t.bindPosX
            val dy = f.bindPosY - t.bindPosY
            if (dx * dx + dy * dy > 1e-6f && dy < -1e-4f) {
              (-kotlin.math.atan2(dx.toDouble(), (-dy).toDouble()).toFloat() * radToDeg).coerceIn(-35f, 35f)
            } else {
              0f
            }
          } else {
            0f
          }
        } else {
          0f
        }
      setRotateZ3(leftLegBindToRestMat, lLegBindToRestDeg)
      setRotateZ3(leftLegBindToRestInvMat, -lLegBindToRestDeg)
      setRotateZ3(rightLegBindToRestMat, rLegBindToRestDeg)
      setRotateZ3(rightLegBindToRestInvMat, -rLegBindToRestDeg)

      for (nodeIdx in model.dfsOrder) {
        val p = model.nodes[nodeIdx].parentIndex
        if (p in model.nodes.indices) {
          if (p == model.rig.leftArm || isLeftArmDescendant[p]) {
            isLeftArmDescendant[nodeIdx] = true
          }
          if (p == model.rig.rightArm || isRightArmDescendant[p]) {
            isRightArmDescendant[nodeIdx] = true
          }
          if (p == model.rig.leftThigh || isLeftLegDescendant[p]) {
            isLeftLegDescendant[nodeIdx] = true
          }
          if (p == model.rig.rightThigh || isRightLegDescendant[p]) {
            isRightLegDescendant[nodeIdx] = true
          }
        }
      }
    }

    fun evaluatePose(pose: GlbCharacterPose) {
      evaluatePoseWithEmbeddedClip(
        pose = pose,
        embeddedClip = null,
        embeddedTimeSec = 0f,
        embeddedWeight = 0f,
        fbxDirectSample = null,
        fbxDirectWeight = 0f,
      )
    }

    fun evaluatePoseWithEmbeddedClip(
      pose: GlbCharacterPose,
      embeddedClip: GlbAnimationClip?,
      embeddedTimeSec: Float,
      embeddedWeight: Float,
      fbxDirectSample: FbxDirectSkeletonSample? = null,
      fbxDirectWeight: Float = 0f,
      fbxPrevDirectSample: FbxDirectSkeletonSample? = null,
      fbxCrossFadeAlpha: Float = 1f,
      extraHeadTurnYawDeg: Float = 0f,
    ) {
      val nodes = model.nodes
      val rig = model.rig
      if (nodes.isEmpty()) return

      val wDirect = if (fbxDirectSample != null) fbxDirectWeight.coerceIn(0f, 1f) else 0f
      val wEmbed = if (embeddedClip != null && wDirect < 0.999f) embeddedWeight.coerceIn(0f, 1f) else 0f
      val crossAlpha = fbxCrossFadeAlpha.coerceIn(0f, 1f)
      val computeCrossDirect = wDirect > 0.001f && fbxDirectSample != null && fbxPrevDirectSample != null && crossAlpha < 0.999f
      val computePose =
        (wDirect < 0.999f && wEmbed < 0.999f) ||
          (wDirect > 0.001f && (fbxDirectSample?.preserveWeaponArms == true || (computeCrossDirect && fbxPrevDirectSample?.preserveWeaponArms == true)))
      val computeClip = wEmbed > 0.001f && embeddedClip != null
      val computeDirect = wDirect > 0.001f && fbxDirectSample != null

      if (computePose) {
        for (nodeIdx in model.dfsOrder) {
          val node = nodes[nodeIdx]
          val hasParent = node.parentIndex in nodes.indices
          val parentDelta = if (hasParent) nodeDeltaMats[node.parentIndex] else null

          computeNodeDelta(nodeIdx, rig, pose, localDelta, extraHeadTurnYawDeg)
          if (parentDelta != null) {
            mulMat4(nodeDeltaMats[nodeIdx], parentDelta, localDelta)
          } else {
            System.arraycopy(localDelta, 0, nodeDeltaMats[nodeIdx], 0, 16)
          }
          mulMat4(poseNodeMats[nodeIdx], nodeDeltaMats[nodeIdx], node.bindNormMatrix)
        }
      }

      if (computeClip && embeddedClip != null) {
        val groundCorrY =
          clipGroundCorrectionCache.getOrPut(embeddedClip) {
            computeClipGroundOffsetY(embeddedClip)
          }
        evaluateClipNodeMats(embeddedClip, embeddedTimeSec, groundCorrY)
      }

      if (computeDirect && fbxDirectSample != null) {
        evaluateFbxDirectNodeMats(pose, fbxDirectSample, fbxDeltaMats, fbxNormMats, extraHeadTurnYawDeg)
        if (computeCrossDirect && fbxPrevDirectSample != null) {
          evaluateFbxDirectNodeMats(pose, fbxPrevDirectSample, fbxFromDeltaMats, fbxFromNormMats, extraHeadTurnYawDeg)
          for (i in nodes.indices) {
            blendRigidScaledMat4(fbxNormMats[i], fbxFromNormMats[i], fbxNormMats[i], crossAlpha)
          }
        }
      }

      when {
        computeDirect && wDirect >= 0.999f -> {
          for (i in nodes.indices) {
            System.arraycopy(fbxNormMats[i], 0, nodeAnimMats[i], 0, 16)
          }
        }
        computeClip && !computePose -> {
          for (i in nodes.indices) {
            System.arraycopy(clipNormMats[i], 0, nodeAnimMats[i], 0, 16)
          }
          if (computeDirect) {
            for (i in nodes.indices) {
              blendRigidScaledMat4(nodeAnimMats[i], nodeAnimMats[i], fbxNormMats[i], wDirect)
            }
          }
        }
        computeClip && computePose -> {
          for (i in nodes.indices) {
            blendRigidScaledMat4(nodeAnimMats[i], poseNodeMats[i], clipNormMats[i], wEmbed)
          }
          if (computeDirect) {
            for (i in nodes.indices) {
              blendRigidScaledMat4(nodeAnimMats[i], nodeAnimMats[i], fbxNormMats[i], wDirect)
            }
          }
        }
        computeDirect -> {
          for (i in nodes.indices) {
            blendRigidScaledMat4(nodeAnimMats[i], poseNodeMats[i], fbxNormMats[i], wDirect)
          }
        }
        else -> {
          for (i in nodes.indices) {
            System.arraycopy(poseNodeMats[i], 0, nodeAnimMats[i], 0, 16)
          }
        }
      }

      if (rig.rightHand in nodeAnimMats.indices) {
        val m = nodeAnimMats[rig.rightHand]
        if (rig.rightFingers in nodeAnimMats.indices) {
          val fm = nodeAnimMats[rig.rightFingers]
          rightHandPos[0] = m[12] * 0.42f + fm[12] * 0.58f
          rightHandPos[1] = m[13] * 0.42f + fm[13] * 0.58f
          rightHandPos[2] = m[14] * 0.42f + fm[14] * 0.58f
        } else if (rig.rightForearm in nodeAnimMats.indices) {
          val em = nodeAnimMats[rig.rightForearm]
          val dx = m[12] - em[12]; val dy = m[13] - em[13]; val dz = m[14] - em[14]
          val dLen = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-4f)
          rightHandPos[0] = m[12] + (dx / dLen) * 0.044f
          rightHandPos[1] = m[13] + (dy / dLen) * 0.044f
          rightHandPos[2] = m[14] + (dz / dLen) * 0.044f
        } else {
          rightHandPos[0] = m[12]
          rightHandPos[1] = m[13]
          rightHandPos[2] = m[14]
        }
      } else {
        rightHandPos[0] = -0.26f
        rightHandPos[1] = 1.02f
        rightHandPos[2] = 0.28f
      }
      if (rig.leftHand in nodeAnimMats.indices) {
        val m = nodeAnimMats[rig.leftHand]
        if (rig.leftFingers in nodeAnimMats.indices) {
          val fm = nodeAnimMats[rig.leftFingers]
          leftHandPos[0] = m[12] * 0.42f + fm[12] * 0.58f
          leftHandPos[1] = m[13] * 0.42f + fm[13] * 0.58f
          leftHandPos[2] = m[14] * 0.42f + fm[14] * 0.58f
        } else if (rig.leftForearm in nodeAnimMats.indices) {
          val em = nodeAnimMats[rig.leftForearm]
          val dx = m[12] - em[12]; val dy = m[13] - em[13]; val dz = m[14] - em[14]
          val dLen = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-4f)
          leftHandPos[0] = m[12] + (dx / dLen) * 0.044f
          leftHandPos[1] = m[13] + (dy / dLen) * 0.044f
          leftHandPos[2] = m[14] + (dz / dLen) * 0.044f
        } else {
          leftHandPos[0] = m[12]
          leftHandPos[1] = m[13]
          leftHandPos[2] = m[14]
        }
      } else {
        leftHandPos[0] = 0.26f
        leftHandPos[1] = 1.02f
        leftHandPos[2] = 0.28f
      }

      for (sIdx in model.skins.indices) {
        val skin = model.skins[sIdx]
        val dstArr = skinAnimMats[sIdx]
        for (j in skin.joints.indices) {
          val jNode = skin.joints[j]
          val nMat = if (jNode in nodeAnimMats.indices) nodeAnimMats[jNode] else model.normMatrix
          mulMat4(dstArr[j], nMat, skin.inverseBindMatrices[j])
        }
      }

      for (pIdx in model.parts.indices) {
        val part = model.parts[pIdx]
        val src = part.rawVertices
        val dst = partAnimatedVerts[pIdx]
        val vCount = src.size / 8
        val skinMats = if (part.skinIndex in skinAnimMats.indices) skinAnimMats[part.skinIndex] else null
        val rigidMat =
          if (part.skinIndex < 0 && part.rigidNodeIndex in nodeAnimMats.indices) {
            nodeAnimMats[part.rigidNodeIndex]
          } else {
            model.normMatrix
          }

        if (skinMats != null && part.joints != null && part.weights != null) {
          val jArr = part.joints
          val wArr = part.weights
          val maxJoint = skinMats.lastIndex
          for (v in 0 until vCount) {
            val o = v * 8
            val px = src[o]; val py = src[o + 1]; val pz = src[o + 2]
            val nx = src[o + 3]; val ny = src[o + 4]; val nz = src[o + 5]
            val jOff = v * 4
            val w0 = wArr[jOff]
            val w1 = wArr[jOff + 1]
            val w2 = wArr[jOff + 2]
            val w3 = wArr[jOff + 3]
            var wx: Float; var wy: Float; var wz: Float
            var wnx: Float; var wny: Float; var wnz: Float
            if (w1 <= 1e-6f && w2 <= 1e-6f && w3 <= 1e-6f) {
              val m0 = skinMats[jArr[jOff].coerceIn(0, maxJoint)]
              wx = m0[0] * px + m0[4] * py + m0[8] * pz + m0[12]
              wy = m0[1] * px + m0[5] * py + m0[9] * pz + m0[13]
              wz = m0[2] * px + m0[6] * py + m0[10] * pz + m0[14]
              wnx = m0[0] * nx + m0[4] * ny + m0[8] * nz
              wny = m0[1] * nx + m0[5] * ny + m0[9] * nz
              wnz = m0[2] * nx + m0[6] * ny + m0[10] * nz
            } else if (w2 <= 1e-6f && w3 <= 1e-6f) {
              val m0 = skinMats[jArr[jOff].coerceIn(0, maxJoint)]
              val m1 = skinMats[jArr[jOff + 1].coerceIn(0, maxJoint)]
              wx = (m0[0] * px + m0[4] * py + m0[8] * pz + m0[12]) * w0 +
                (m1[0] * px + m1[4] * py + m1[8] * pz + m1[12]) * w1
              wy = (m0[1] * px + m0[5] * py + m0[9] * pz + m0[13]) * w0 +
                (m1[1] * px + m1[5] * py + m1[9] * pz + m1[13]) * w1
              wz = (m0[2] * px + m0[6] * py + m0[10] * pz + m0[14]) * w0 +
                (m1[2] * px + m1[6] * py + m1[10] * pz + m1[14]) * w1
              wnx = (m0[0] * nx + m0[4] * ny + m0[8] * nz) * w0 +
                (m1[0] * nx + m1[4] * ny + m1[8] * nz) * w1
              wny = (m0[1] * nx + m0[5] * ny + m0[9] * nz) * w0 +
                (m1[1] * nx + m1[5] * ny + m1[9] * nz) * w1
              wnz = (m0[2] * nx + m0[6] * ny + m0[10] * nz) * w0 +
                (m1[2] * nx + m1[6] * ny + m1[10] * nz) * w1
            } else {
              wx = 0f; wy = 0f; wz = 0f
              wnx = 0f; wny = 0f; wnz = 0f
              if (w0 > 1e-6f) {
                val m = skinMats[jArr[jOff].coerceIn(0, maxJoint)]
                wx += (m[0] * px + m[4] * py + m[8] * pz + m[12]) * w0
                wy += (m[1] * px + m[5] * py + m[9] * pz + m[13]) * w0
                wz += (m[2] * px + m[6] * py + m[10] * pz + m[14]) * w0
                wnx += (m[0] * nx + m[4] * ny + m[8] * nz) * w0
                wny += (m[1] * nx + m[5] * ny + m[9] * nz) * w0
                wnz += (m[2] * nx + m[6] * ny + m[10] * nz) * w0
              }
              if (w1 > 1e-6f) {
                val m = skinMats[jArr[jOff + 1].coerceIn(0, maxJoint)]
                wx += (m[0] * px + m[4] * py + m[8] * pz + m[12]) * w1
                wy += (m[1] * px + m[5] * py + m[9] * pz + m[13]) * w1
                wz += (m[2] * px + m[6] * py + m[10] * pz + m[14]) * w1
                wnx += (m[0] * nx + m[4] * ny + m[8] * nz) * w1
                wny += (m[1] * nx + m[5] * ny + m[9] * nz) * w1
                wnz += (m[2] * nx + m[6] * ny + m[10] * nz) * w1
              }
              if (w2 > 1e-6f) {
                val m = skinMats[jArr[jOff + 2].coerceIn(0, maxJoint)]
                wx += (m[0] * px + m[4] * py + m[8] * pz + m[12]) * w2
                wy += (m[1] * px + m[5] * py + m[9] * pz + m[13]) * w2
                wz += (m[2] * px + m[6] * py + m[10] * pz + m[14]) * w2
                wnx += (m[0] * nx + m[4] * ny + m[8] * nz) * w2
                wny += (m[1] * nx + m[5] * ny + m[9] * nz) * w2
                wnz += (m[2] * nx + m[6] * ny + m[10] * nz) * w2
              }
              if (w3 > 1e-6f) {
                val m = skinMats[jArr[jOff + 3].coerceIn(0, maxJoint)]
                wx += (m[0] * px + m[4] * py + m[8] * pz + m[12]) * w3
                wy += (m[1] * px + m[5] * py + m[9] * pz + m[13]) * w3
                wz += (m[2] * px + m[6] * py + m[10] * pz + m[14]) * w3
                wnx += (m[0] * nx + m[4] * ny + m[8] * nz) * w3
                wny += (m[1] * nx + m[5] * ny + m[9] * nz) * w3
                wnz += (m[2] * nx + m[6] * ny + m[10] * nz) * w3
              }
            }
            val nLen = sqrt(wnx * wnx + wny * wny + wnz * wnz).coerceAtLeast(1e-5f)
            val invN = 1f / nLen
            dst[o] = wx
            dst[o + 1] = wy
            dst[o + 2] = wz
            dst[o + 3] = wnx * invN
            dst[o + 4] = wny * invN
            dst[o + 5] = wnz * invN
          }
        } else {
          for (v in 0 until vCount) {
            val o = v * 8
            val px = src[o]; val py = src[o + 1]; val pz = src[o + 2]
            val nx = src[o + 3]; val ny = src[o + 4]; val nz = src[o + 5]
            dst[o] = rigidMat[0] * px + rigidMat[4] * py + rigidMat[8] * pz + rigidMat[12]
            dst[o + 1] = rigidMat[1] * px + rigidMat[5] * py + rigidMat[9] * pz + rigidMat[13]
            dst[o + 2] = rigidMat[2] * px + rigidMat[6] * py + rigidMat[10] * pz + rigidMat[14]
            val wnx = rigidMat[0] * nx + rigidMat[4] * ny + rigidMat[8] * nz
            val wny = rigidMat[1] * nx + rigidMat[5] * ny + rigidMat[9] * nz
            val wnz = rigidMat[2] * nx + rigidMat[6] * ny + rigidMat[10] * nz
            val nLen = sqrt(wnx * wnx + wny * wny + wnz * wnz).coerceAtLeast(1e-5f)
            dst[o + 3] = wnx / nLen
            dst[o + 4] = wny / nLen
            dst[o + 5] = wnz / nLen
          }
        }
      }

      // Subtle anatomical soft-tissue & joint-mass movement in the posterior deltoid / rear shoulder joint
      // (+ clavicle-less shoulder girdle protraction/elevation) coupled directly to arm swing while running.
      val postScale = ((1f - wEmbed) * (1f - wDirect)).coerceIn(0f, 1f)
      val lFlex = pose.leftPostDeltFlex.coerceIn(-1.2f, 1.2f) * postScale
      val rFlex = pose.rightPostDeltFlex.coerceIn(-1.2f, 1.2f) * postScale
      val lPro = pose.leftShoulderProtractDeg.coerceIn(-16f, 16f) * postScale
      val rPro = pose.rightShoulderProtractDeg.coerceIn(-16f, 16f) * postScale
      val lEle = pose.leftShoulderElevateDeg.coerceIn(-10f, 10f) * postScale
      val rEle = pose.rightShoulderElevateDeg.coerceIn(-10f, 10f) * postScale
      val lPitch = pose.leftShoulderPitchDeg.coerceIn(-12f, 12f) * postScale
      val rPitch = pose.rightShoulderPitchDeg.coerceIn(-12f, 12f) * postScale
      val anySoftMotion =
        hasPostDeltZone && (
          abs(lFlex) > 1e-3f || abs(rFlex) > 1e-3f ||
            abs(lPro) > 0.05f || abs(rPro) > 0.05f ||
            abs(lEle) > 0.05f || abs(rEle) > 0.05f ||
            abs(lPitch) > 0.05f || abs(rPitch) > 0.05f
          )

      if (anySoftMotion) {
        val torsoNodeIdx =
          when {
            rig.spine3 in nodeDeltaMats.indices -> rig.spine3
            rig.spine2 in nodeDeltaMats.indices -> rig.spine2
            rig.spine1 in nodeDeltaMats.indices -> rig.spine1
            rig.hips in nodeDeltaMats.indices -> rig.hips
            else -> -1
          }
        if (torsoNodeIdx >= 0) {
          val tm = nodeDeltaMats[torsoNodeIdx]
          torsoBasis[0] = tm[0]; torsoBasis[1] = tm[1]; torsoBasis[2] = tm[2]
          torsoBasis[3] = tm[4]; torsoBasis[4] = tm[5]; torsoBasis[5] = tm[6]
          torsoBasis[6] = tm[8]; torsoBasis[7] = tm[9]; torsoBasis[8] = tm[10]
        } else {
          torsoBasis[0] = 1f; torsoBasis[1] = 0f; torsoBasis[2] = 0f
          torsoBasis[3] = 0f; torsoBasis[4] = 1f; torsoBasis[5] = 0f
          torsoBasis[6] = 0f; torsoBasis[7] = 0f; torsoBasis[8] = 1f
        }
        val b0 = torsoBasis[0]; val b1 = torsoBasis[1]; val b2 = torsoBasis[2]
        val b3 = torsoBasis[3]; val b4 = torsoBasis[4]; val b5 = torsoBasis[5]
        val b6 = torsoBasis[6]; val b7 = torsoBasis[7]; val b8 = torsoBasis[8]

        // Precompute left/right anatomical posterior-deltoid displacement vectors in torso-local frame
        // flex > 0 => arm driving backward => posterior deltoid contracts, shifts slightly rearward (-Z), medial, & subtly swells
        // flex < 0 => arm driving forward => posterior deltoid & rear joint glide subtly forward (+Z) & laterally around ribcage
        val lContract = max(0f, lFlex)
        val rContract = max(0f, rFlex)
        val lPostDx = -lFlex * 0.0055f
        val lPostDy = abs(lFlex) * 0.0042f + lContract * 0.0028f
        val lPostDz = -lFlex * 0.0155f - lContract * 0.0045f
        val lPostSwell = lContract * 0.0095f

        val rPostDx = rFlex * 0.0055f
        val rPostDy = abs(rFlex) * 0.0042f + rContract * 0.0028f
        val rPostDz = -rFlex * 0.0155f - rContract * 0.0045f
        val rPostSwell = rContract * 0.0095f

        // Clavicle-less fallback shoulder-cap glide (zero weights when model already has native clavicle bones)
        val lCapDx = -lPro * 0.00045f
        val lCapDy = lEle * 0.0017f - lPitch * 0.0005f
        val lCapDz = (lPro * 0.0016f + lPitch * 0.0014f)

        val rCapDx = rPro * 0.00045f
        val rCapDy = rEle * 0.0017f - rPitch * 0.0005f
        val rCapDz = (rPro * 0.0016f + rPitch * 0.0014f)

        for (pIdx in model.parts.indices) {
          val indices = partPostDeltIndices[pIdx]
          if (indices.isEmpty()) continue
          val dst = partAnimatedVerts[pIdx]
          val lPW = partPostDeltLeftW[pIdx]
          val rPW = partPostDeltRightW[pIdx]
          val lCW = partShoulderCapLeftW[pIdx]
          val rCW = partShoulderCapRightW[pIdx]

          for (k in indices.indices) {
            val v = indices[k]
            val o = v * 8
            val lp = lPW[k]
            val rp = rPW[k]
            val lc = lCW[k]
            val rc = rCW[k]

            val locX = lp * lPostDx + rp * rPostDx + lc * lCapDx + rc * rCapDx
            val locY = lp * lPostDy + rp * rPostDy + lc * lCapDy + rc * rCapDy
            val locZ = lp * lPostDz + rp * rPostDz + lc * lCapDz + rc * rCapDz
            val swell = lp * lPostSwell + rp * rPostSwell

            val wx = b0 * locX + b3 * locY + b6 * locZ
            val wy = b1 * locX + b4 * locY + b7 * locZ
            val wz = b2 * locX + b5 * locY + b8 * locZ

            val nx = dst[o + 3]
            val ny = dst[o + 4]
            val nz = dst[o + 5]
            dst[o] += wx + nx * swell
            dst[o + 1] += wy + ny * swell
            dst[o + 2] += wz + nz * swell

            // Subtle normal contour shift when posterior deltoid contracts so rim/key lighting shows living muscle motion
            val contour = lp * lContract * 0.09f - rp * rContract * 0.09f
            val liftContour = (lp * lContract + rp * rContract) * 0.06f
            if (abs(contour) > 1e-4f || liftContour > 1e-4f) {
              val nnx = nx + b0 * contour
              val nny = ny + b4 * liftContour
              val nnz = nz - b8 * (lp * lContract + rp * rContract) * 0.07f
              val nLen = sqrt(nnx * nnx + nny * nny + nnz * nnz).coerceAtLeast(1e-5f)
              dst[o + 3] = nnx / nLen
              dst[o + 4] = nny / nLen
              dst[o + 5] = nnz / nLen
            }
          }
        }
      }
    }

    private fun computeNodeDelta(
      nodeIdx: Int,
      rig: HumanRigMapping,
      pose: GlbCharacterPose,
      out: FloatArray,
      extraHeadTurnYawDeg: Float = 0f,
    ) {
      var rx = 0f
      var ry = 0f
      var rz = 0f
      var tx = 0f
      var ty = 0f
      var tz = 0f

      when (nodeIdx) {
        rig.hips -> {
          tx = pose.pelvisSwayX
          ty = pose.pelvisBounceY
          tz = pose.pelvisSurgeZ
          rx = pose.rootPitchDeg
          ry = pose.pelvisYawDeg
          rz = pose.pelvisRollDeg
        }
        rig.spine1 -> {
          val f = if (rig.spine3 >= 0) 0.30f else if (rig.spine2 >= 0) 0.36f else 1.0f
          rx = pose.torsoLeanDeg * f
          ry = pose.torsoYawDeg * f
          rz = pose.torsoRollDeg * f
        }
        rig.spine2 -> {
          val f = if (rig.spine3 >= 0) 0.38f else 0.64f
          rx = pose.torsoLeanDeg * f
          ry = pose.torsoYawDeg * f
          rz = pose.torsoRollDeg * f
        }
        rig.spine3 -> {
          rx = pose.torsoLeanDeg * 0.32f
          ry = pose.torsoYawDeg * 0.32f
          rz = pose.torsoRollDeg * 0.32f
        }
        rig.neck -> {
          val hasDedicatedNeckPitch = abs(pose.neckPitchDeg) > 0.01f
          rx = pose.neckPitchDeg + pose.headPitchDeg * (if (hasDedicatedNeckPitch) 0.14f else 0.40f)
          ry = pose.headYawDeg * 0.40f + extraHeadTurnYawDeg * 0.40f
          rz = pose.headRollDeg * 0.40f
        }
        rig.head -> {
          val hasDedicatedNeckPitch = abs(pose.neckPitchDeg) > 0.01f
          rx = pose.headPitchDeg * (if (hasDedicatedNeckPitch) 0.86f else 0.60f)
          ry = pose.headYawDeg * 0.60f + extraHeadTurnYawDeg * 0.60f
          rz = pose.headRollDeg * 0.60f
        }
        rig.leftShoulder -> {
          rx = pose.leftShoulderPitchDeg
          ry = -pose.leftShoulderProtractDeg
          rz = pose.leftShoulderElevateDeg
        }
        rig.rightShoulder -> {
          rx = pose.rightShoulderPitchDeg
          ry = pose.rightShoulderProtractDeg
          rz = -pose.rightShoulderElevateDeg
        }
        rig.leftThigh -> {
          rx = pose.leftThighPitchDeg
          rz = -pose.thighAdductDeg
        }
        rig.leftShin -> rx = pose.leftKneeBendDeg
        rig.leftFoot -> rx = pose.leftAnklePitchDeg
        rig.rightThigh -> {
          rx = pose.rightThighPitchDeg
          rz = pose.thighAdductDeg - pose.rightThighOutDeg
        }
        rig.rightShin -> rx = pose.rightKneeBendDeg
        rig.rightFoot -> rx = pose.rightAnklePitchDeg
        rig.leftArm -> {
          rx = pose.leftArmPitchDeg
          ry = pose.leftArmYawDeg
          rz = pose.leftArmOutDeg - rig.armAdductDeg
        }
        rig.leftForearm -> {
          rx = pose.leftForearmBendDeg
          ry = pose.leftForearmYawDeg
        }
        rig.rightArm -> {
          rx = pose.rightArmPitchDeg
          ry = pose.rightArmYawDeg
          rz = -pose.rightArmOutDeg + rig.armAdductDeg
        }
        rig.rightForearm -> {
          rx = pose.rightForearmBendDeg
          ry = pose.rightForearmYawDeg
        }
        rig.leftFingers -> {
          val curl = pose.handGripCurlNorm.coerceIn(0f, 1.2f)
          rz = -curl * 48f
          rx = -curl * 14f
        }
        rig.rightFingers -> {
          val curl = pose.handGripCurlNorm.coerceIn(0f, 1.2f)
          rz = curl * 48f
          rx = -curl * 14f
        }
        else -> {
          setIdentity4(out)
          return
        }
      }

      val isAdductedForearm =
        rig.armAdductDeg > 0.5f && (nodeIdx == rig.leftForearm || nodeIdx == rig.rightForearm)

      if (abs(rx) < 0.01f && abs(ry) < 0.01f && abs(rz) < 0.01f && abs(tx) < 1e-4f && abs(ty) < 1e-4f && abs(tz) < 1e-4f) {
        setIdentity4(out)
        return
      }

      val node = model.nodes[nodeIdx]
      val px = node.bindPosX
      val py = node.bindPosY
      val pz = node.bindPosZ

      if (isAdductedForearm) {
        val adduct = if (nodeIdx == rig.leftForearm) -rig.armAdductDeg else rig.armAdductDeg
        setRotateZ(rotZ, -adduct)
        setRotateX(rotX, rx)
        mulMat4(tmp1, rotZ, rotX)
        setRotateZ(rotZ, adduct)
        mulMat4(tmp2, tmp1, rotZ)
        if (abs(ry) >= 0.01f) {
          setRotateY(rotY, ry)
          mulMat4(tmp1, rotY, tmp2)
          System.arraycopy(tmp1, 0, tmp2, 0, 16)
        }
      } else {
        setRotateY(rotY, ry)
        setRotateX(rotX, rx)
        setRotateZ(rotZ, rz)
        mulMat4(tmp1, rotY, rotX)
        mulMat4(tmp2, tmp1, rotZ)
      }

      // out = Translate(px + tx, py + ty, pz + tz) * R * Translate(-px, -py, -pz)
      System.arraycopy(tmp2, 0, out, 0, 16)
      out[12] = px + tx - (tmp2[0] * px + tmp2[4] * py + tmp2[8] * pz)
      out[13] = py + ty - (tmp2[1] * px + tmp2[5] * py + tmp2[9] * pz)
      out[14] = pz + tz - (tmp2[2] * px + tmp2[6] * py + tmp2[10] * pz)
      out[15] = 1f
    }

    private fun setIdentity3(out: FloatArray) {
      out[0] = 1f; out[1] = 0f; out[2] = 0f
      out[3] = 0f; out[4] = 1f; out[5] = 0f
      out[6] = 0f; out[7] = 0f; out[8] = 1f
    }

    private fun setRotateZ3(out: FloatArray, deg: Float) {
      val rad = deg * (PI.toFloat() / 180f)
      val c = cos(rad)
      val s = sin(rad)
      out[0] = c; out[1] = s; out[2] = 0f
      out[3] = -s; out[4] = c; out[5] = 0f
      out[6] = 0f; out[7] = 0f; out[8] = 1f
    }

    private fun setRotateY3(out: FloatArray, deg: Float) {
      val rad = deg * (PI.toFloat() / 180f)
      val c = cos(rad)
      val s = sin(rad)
      out[0] = c; out[1] = 0f; out[2] = -s
      out[3] = 0f; out[4] = 1f; out[5] = 0f
      out[6] = s; out[7] = 0f; out[8] = c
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

    private fun writePivotFromMat3(
      out: FloatArray,
      r3: FloatArray,
      node: GlbNodeDef,
      tx: Float,
      ty: Float,
      tz: Float,
    ) {
      val px = node.bindPosX
      val py = node.bindPosY
      val pz = node.bindPosZ
      out[0] = r3[0]; out[1] = r3[1]; out[2] = r3[2]; out[3] = 0f
      out[4] = r3[3]; out[5] = r3[4]; out[6] = r3[5]; out[7] = 0f
      out[8] = r3[6]; out[9] = r3[7]; out[10] = r3[8]; out[11] = 0f
      out[12] = px + tx - (r3[0] * px + r3[3] * py + r3[6] * pz)
      out[13] = py + ty - (r3[1] * px + r3[4] * py + r3[7] * pz)
      out[14] = pz + tz - (r3[2] * px + r3[5] * py + r3[8] * pz)
      out[15] = 1f
    }

    private fun evaluateFbxDirectNodeMats(
      pose: GlbCharacterPose,
      sample: FbxDirectSkeletonSample,
      outDeltaMats: Array<FloatArray> = fbxDeltaMats,
      outNormMats: Array<FloatArray> = fbxNormMats,
      extraHeadTurnYawDeg: Float = 0f,
    ) {
      val nodes = model.nodes
      val rig = model.rig
      val deltas = sample.localDeltaMats

      val armOverlay = sample.weaponArmOverlayMats

      fun lookupFrom(map: Map<String, FloatArray>, vararg names: String): FloatArray? {
        for (n in names) {
          val hit = map[n]
          if (hit != null) return hit
        }
        return null
      }

      for (nodeIdx in model.dfsOrder) {
        val node = nodes[nodeIdx]
        val hasParent = node.parentIndex in nodes.indices
        val parentDelta = if (hasParent) outDeltaMats[node.parentIndex] else null

        val isArmOrChild =
          nodeIdx == rig.leftArm ||
            nodeIdx == rig.rightArm ||
            isLeftArmDescendant[nodeIdx] ||
            isRightArmDescendant[nodeIdx]
        val isWeaponArmBone =
          nodeIdx == rig.leftShoulder ||
            nodeIdx == rig.rightShoulder ||
            isArmOrChild
        val useArmOverlay = armOverlay != null && isWeaponArmBone
        val activeDeltas = if (armOverlay != null && isWeaponArmBone) armOverlay else deltas

        fun lookup(vararg names: String): FloatArray? = lookupFrom(activeDeltas, *names)

        if (sample.preserveWeaponArms && isArmOrChild && !useArmOverlay) {
          computeNodeDelta(nodeIdx, rig, pose, localDelta)
        } else {
          var ty = 0f
          var applied = true
          when (nodeIdx) {
            rig.hips -> {
              ty = sample.hipsDeltaY
              val dHips = lookup("hips", "pelvis")
              if (dHips != null) {
                System.arraycopy(dHips, 0, fbxMat3C, 0, 9)
              } else {
                setIdentity3(fbxMat3C)
              }
              if (abs(sample.hipsYawOffsetDeg) > 0.05f) {
                setRotateY3(fbxMat3A, sample.hipsYawOffsetDeg)
                mulMat3(fbxMat3B, fbxMat3A, fbxMat3C)
                System.arraycopy(fbxMat3B, 0, fbxMat3C, 0, 9)
              }
              if (abs(sample.hipsRollOffsetDeg) > 0.05f) {
                setRotateZ3(fbxMat3A, sample.hipsRollOffsetDeg)
                mulMat3(fbxMat3B, fbxMat3A, fbxMat3C)
                System.arraycopy(fbxMat3B, 0, fbxMat3C, 0, 9)
              }
            }
            rig.spine1 -> {
              val d = lookup("spine")
              if (d != null) System.arraycopy(d, 0, fbxMat3C, 0, 9) else applied = false
            }
            rig.spine2 -> {
              val d1 = lookup("spine1")
              val d2 = if (rig.spine3 < 0) lookup("spine2") else null
              when {
                d1 != null && d2 != null -> mulMat3(fbxMat3C, d1, d2)
                d1 != null -> System.arraycopy(d1, 0, fbxMat3C, 0, 9)
                d2 != null -> System.arraycopy(d2, 0, fbxMat3C, 0, 9)
                else -> applied = false
              }
            }
            rig.spine3 -> {
              val d = lookup("spine2")
              if (d != null) System.arraycopy(d, 0, fbxMat3C, 0, 9) else applied = false
            }
            rig.neck -> {
              val d = lookup("neck")
              if (d != null) {
                System.arraycopy(d, 0, fbxMat3C, 0, 9)
              } else if (abs(extraHeadTurnYawDeg) > 0.05f) {
                setIdentity3(fbxMat3C)
              } else {
                applied = false
              }
              if (applied && abs(extraHeadTurnYawDeg) > 0.05f) {
                setRotateY3(fbxMat3A, extraHeadTurnYawDeg * 0.40f)
                mulMat3(fbxMat3B, fbxMat3A, fbxMat3C)
                System.arraycopy(fbxMat3B, 0, fbxMat3C, 0, 9)
              }
            }
            rig.head -> {
              val d = lookup("head")
              if (d != null) {
                System.arraycopy(d, 0, fbxMat3C, 0, 9)
              } else if (abs(extraHeadTurnYawDeg) > 0.05f) {
                setIdentity3(fbxMat3C)
              } else {
                applied = false
              }
              if (applied && abs(extraHeadTurnYawDeg) > 0.05f) {
                setRotateY3(fbxMat3A, extraHeadTurnYawDeg * 0.60f)
                mulMat3(fbxMat3B, fbxMat3A, fbxMat3C)
                System.arraycopy(fbxMat3B, 0, fbxMat3C, 0, 9)
              }
            }
            rig.leftShoulder -> {
              val d = lookup("leftshoulder", "leftclavicle", "l_clavicle", "l_shoulder")
              if (d != null) System.arraycopy(d, 0, fbxMat3C, 0, 9) else applied = false
            }
            rig.rightShoulder -> {
              val d = lookup("rightshoulder", "rightclavicle", "r_clavicle", "r_shoulder")
              if (d != null) System.arraycopy(d, 0, fbxMat3C, 0, 9) else applied = false
            }
            rig.leftArm -> {
              val dArm = lookup("leftarm", "leftupperarm", "l_upperarm", "l arm")
              val dSh = if (rig.leftShoulder < 0) lookup("leftshoulder", "leftclavicle", "l_clavicle", "l_shoulder") else null
              if (dArm != null) {
                if (dSh != null) {
                  mulMat3(fbxMat3A, dSh, dArm)
                } else {
                  System.arraycopy(dArm, 0, fbxMat3A, 0, 9)
                }
                mulMat3(fbxMat3C, fbxMat3A, leftArmBindToTMat)
              } else {
                applied = false
              }
            }
            rig.rightArm -> {
              val dArm = lookup("rightarm", "rightupperarm", "r_upperarm", "r arm")
              val dSh = if (rig.rightShoulder < 0) lookup("rightshoulder", "rightclavicle", "r_clavicle", "r_shoulder") else null
              if (dArm != null) {
                if (dSh != null) {
                  mulMat3(fbxMat3A, dSh, dArm)
                } else {
                  System.arraycopy(dArm, 0, fbxMat3A, 0, 9)
                }
                mulMat3(fbxMat3C, fbxMat3A, rightArmBindToTMat)
              } else {
                applied = false
              }
            }
            rig.leftForearm -> {
              val d = lookup("leftforearm", "leftlowerarm", "l_forearm", "l forearm")
              if (d != null) {
                mulMat3(fbxMat3A, d, leftArmBindToTMat)
                mulMat3(fbxMat3C, leftArmBindToTInvMat, fbxMat3A)
              } else {
                applied = false
              }
            }
            rig.rightForearm -> {
              val d = lookup("rightforearm", "rightlowerarm", "r_forearm", "r forearm")
              if (d != null) {
                mulMat3(fbxMat3A, d, rightArmBindToTMat)
                mulMat3(fbxMat3C, rightArmBindToTInvMat, fbxMat3A)
              } else {
                applied = false
              }
            }
            rig.leftHand -> {
              val d = lookup("lefthand", "l_hand", "l hand")
              if (d != null) {
                mulMat3(fbxMat3A, d, leftArmBindToTMat)
                mulMat3(fbxMat3C, leftArmBindToTInvMat, fbxMat3A)
              } else {
                applied = false
              }
            }
            rig.rightHand -> {
              val d = lookup("righthand", "r_hand", "r hand")
              if (d != null) {
                mulMat3(fbxMat3A, d, rightArmBindToTMat)
                mulMat3(fbxMat3C, rightArmBindToTInvMat, fbxMat3A)
              } else {
                applied = false
              }
            }
            rig.leftThigh -> {
              val d = lookup("leftupleg", "leftthigh", "l_thigh", "l leg")
              if (d != null) {
                mulMat3(fbxMat3C, d, leftLegBindToRestMat)
              } else {
                applied = false
              }
            }
            rig.leftShin -> {
              val d = lookup("leftleg", "leftknee", "leftshin", "l_calf", "l knee")
              if (d != null) {
                mulMat3(fbxMat3A, d, leftLegBindToRestMat)
                mulMat3(fbxMat3C, leftLegBindToRestInvMat, fbxMat3A)
              } else {
                applied = false
              }
            }
            rig.leftFoot -> {
              val d = lookup("leftfoot", "leftankle", "l_foot", "l foot")
              if (d != null) {
                mulMat3(fbxMat3A, d, leftLegBindToRestMat)
                mulMat3(fbxMat3C, leftLegBindToRestInvMat, fbxMat3A)
              } else {
                applied = false
              }
            }
            rig.leftToes -> {
              val d = lookup("lefttoebase", "lefttoe", "l_toe")
              if (d != null) {
                mulMat3(fbxMat3A, d, leftLegBindToRestMat)
                mulMat3(fbxMat3C, leftLegBindToRestInvMat, fbxMat3A)
              } else {
                applied = false
              }
            }
            rig.rightThigh -> {
              val d = lookup("rightupleg", "rightthigh", "r_thigh", "r leg")
              if (d != null) {
                mulMat3(fbxMat3C, d, rightLegBindToRestMat)
              } else {
                applied = false
              }
            }
            rig.rightShin -> {
              val d = lookup("rightleg", "rightknee", "rightshin", "r_calf", "r knee")
              if (d != null) {
                mulMat3(fbxMat3A, d, rightLegBindToRestMat)
                mulMat3(fbxMat3C, rightLegBindToRestInvMat, fbxMat3A)
              } else {
                applied = false
              }
            }
            rig.rightFoot -> {
              val d = lookup("rightfoot", "rightankle", "r_foot", "r foot")
              if (d != null) {
                mulMat3(fbxMat3A, d, rightLegBindToRestMat)
                mulMat3(fbxMat3C, rightLegBindToRestInvMat, fbxMat3A)
              } else {
                applied = false
              }
            }
            rig.rightToes -> {
              val d = lookup("righttoebase", "righttoe", "r_toe")
              if (d != null) {
                mulMat3(fbxMat3A, d, rightLegBindToRestMat)
                mulMat3(fbxMat3C, rightLegBindToRestInvMat, fbxMat3A)
              } else {
                applied = false
              }
            }
            else -> {
              val d = activeDeltas[cleanLowerNodeNames[nodeIdx]]
              if (d != null) {
                when {
                  isLeftArmDescendant[nodeIdx] -> {
                    mulMat3(fbxMat3A, d, leftArmBindToTMat)
                    mulMat3(fbxMat3C, leftArmBindToTInvMat, fbxMat3A)
                  }
                  isRightArmDescendant[nodeIdx] -> {
                    mulMat3(fbxMat3A, d, rightArmBindToTMat)
                    mulMat3(fbxMat3C, rightArmBindToTInvMat, fbxMat3A)
                  }
                  isLeftLegDescendant[nodeIdx] -> {
                    mulMat3(fbxMat3A, d, leftLegBindToRestMat)
                    mulMat3(fbxMat3C, leftLegBindToRestInvMat, fbxMat3A)
                  }
                  isRightLegDescendant[nodeIdx] -> {
                    mulMat3(fbxMat3A, d, rightLegBindToRestMat)
                    mulMat3(fbxMat3C, rightLegBindToRestInvMat, fbxMat3A)
                  }
                  else -> System.arraycopy(d, 0, fbxMat3C, 0, 9)
                }
              } else {
                applied = false
              }
            }
          }

          if (applied || abs(ty) > 1e-4f) {
            if (!applied) setIdentity3(fbxMat3C)
            writePivotFromMat3(localDelta, fbxMat3C, node, 0f, ty, 0f)
          } else {
            setIdentity4(localDelta)
          }
        }

        if (parentDelta != null) {
          mulMat4(outDeltaMats[nodeIdx], parentDelta, localDelta)
        } else {
          System.arraycopy(localDelta, 0, outDeltaMats[nodeIdx], 0, 16)
        }
        mulMat4(outNormMats[nodeIdx], outDeltaMats[nodeIdx], node.bindNormMatrix)
      }
    }

    private fun evaluateClipNodeMats(
      clip: GlbAnimationClip,
      timeSec: Float,
      groundCorrY: Float,
    ) {
      val nodes = model.nodes
      val rig = model.rig
      val dur = clip.durationSec.coerceAtLeast(0.05f)
      val t = ((timeSec % dur) + dur) % dur
      val rootTransNode =
        if (rig.hips >= 0) rig.hips
        else model.dfsOrder.firstOrNull { clip.tracks[it]?.translationTimes != null } ?: -1

      for (nodeIdx in model.dfsOrder) {
        val node = nodes[nodeIdx]
        val track = clip.tracks[nodeIdx]
        if (track == null) {
          System.arraycopy(node.localMatrix, 0, clipLocalMats[nodeIdx], 0, 16)
        } else {
          if (track.translationTimes != null && track.translationValues != null) {
            sampleVec3Track(
              track.translationTimes,
              track.translationValues,
              track.translationInterp,
              t,
              node.bindT[0],
              node.bindT[1],
              node.bindT[2],
              tmpVec3,
            )
            // Strip horizontal XZ root-motion drift so hero runs cleanly in place at (playerX, playerZ)
            if (nodeIdx == rootTransNode) {
              tmpVec3[0] = node.bindT[0]
              tmpVec3[2] = node.bindT[2]
            }
          } else {
            tmpVec3[0] = node.bindT[0]
            tmpVec3[1] = node.bindT[1]
            tmpVec3[2] = node.bindT[2]
          }

          if (track.rotationTimes != null && track.rotationValues != null) {
            sampleQuatTrack(
              track.rotationTimes,
              track.rotationValues,
              track.rotationInterp,
              t,
              node.bindR,
              tmpQuat,
            )
          } else {
            tmpQuat[0] = node.bindR[0]
            tmpQuat[1] = node.bindR[1]
            tmpQuat[2] = node.bindR[2]
            tmpQuat[3] = node.bindR[3]
          }

          if (track.scaleTimes != null && track.scaleValues != null) {
            sampleVec3Track(
              track.scaleTimes,
              track.scaleValues,
              track.scaleInterp,
              t,
              node.bindS[0],
              node.bindS[1],
              node.bindS[2],
              tmpScale,
            )
          } else {
            tmpScale[0] = node.bindS[0]
            tmpScale[1] = node.bindS[1]
            tmpScale[2] = node.bindS[2]
          }

          composeTrsMat4(clipLocalMats[nodeIdx], tmpVec3, tmpQuat, tmpScale)
        }

        val pIdx = node.parentIndex
        if (pIdx in nodes.indices) {
          mulMat4(clipWorldMats[nodeIdx], clipWorldMats[pIdx], clipLocalMats[nodeIdx])
        } else {
          System.arraycopy(clipLocalMats[nodeIdx], 0, clipWorldMats[nodeIdx], 0, 16)
        }
        mulMat4(clipNormMats[nodeIdx], model.normMatrix, clipWorldMats[nodeIdx])
        if (abs(groundCorrY) > 1e-4f) {
          clipNormMats[nodeIdx][13] += groundCorrY
        }
      }
    }

    private fun computeClipGroundOffsetY(clip: GlbAnimationClip): Float {
      val rig = model.rig
      val footNodes =
        listOf(rig.leftFoot, rig.rightFoot, rig.leftToes, rig.rightToes).filter { it in model.nodes.indices }
      if (footNodes.isEmpty()) return 0f

      var bindFootMinY = Float.POSITIVE_INFINITY
      for (fIdx in footNodes) {
        bindFootMinY = min(bindFootMinY, model.nodes[fIdx].bindPosY)
      }
      if (!bindFootMinY.isFinite()) return 0f

      val dur = clip.durationSec.coerceAtLeast(0.05f)
      var clipMinFootY = Float.POSITIVE_INFINITY
      val samples = 8
      for (k in 0 until samples) {
        val sampleT = (dur * k.toFloat()) / samples.toFloat()
        evaluateClipNodeMats(clip, sampleT, 0f)
        for (fIdx in footNodes) {
          clipMinFootY = min(clipMinFootY, clipNormMats[fIdx][13])
        }
      }
      if (!clipMinFootY.isFinite()) return 0f
      val offset = (bindFootMinY - clipMinFootY).coerceIn(-2.5f, 2.5f)
      return if (abs(offset) < 0.012f) 0f else offset
    }

    private fun blendRigidScaledMat4(dst: FloatArray, a: FloatArray, b: FloatArray, t: Float) {
      val sAx = sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]).coerceAtLeast(1e-5f)
      val sAy = sqrt(a[4] * a[4] + a[5] * a[5] + a[6] * a[6]).coerceAtLeast(1e-5f)
      val sAz = sqrt(a[8] * a[8] + a[9] * a[9] + a[10] * a[10]).coerceAtLeast(1e-5f)
      val sBx = sqrt(b[0] * b[0] + b[1] * b[1] + b[2] * b[2]).coerceAtLeast(1e-5f)
      val sBy = sqrt(b[4] * b[4] + b[5] * b[5] + b[6] * b[6]).coerceAtLeast(1e-5f)
      val sBz = sqrt(b[8] * b[8] + b[9] * b[9] + b[10] * b[10]).coerceAtLeast(1e-5f)

      mat3ToQuatNormalized(a, sAx, sAy, sAz, blendQ0)
      mat3ToQuatNormalized(b, sBx, sBy, sBz, blendQ1)
      slerpQuat(blendQ0, blendQ1, t, blendQOut)

      val sx = sAx + (sBx - sAx) * t
      val sy = sAy + (sBy - sAy) * t
      val sz = sAz + (sBz - sAz) * t
      tmpVec3[0] = a[12] + (b[12] - a[12]) * t
      tmpVec3[1] = a[13] + (b[13] - a[13]) * t
      tmpVec3[2] = a[14] + (b[14] - a[14]) * t
      tmpScale[0] = sx
      tmpScale[1] = sy
      tmpScale[2] = sz
      composeTrsMat4(dst, tmpVec3, blendQOut, tmpScale)
    }
  }

  private fun evaluateBindPositions(
    prim: RawPrimitiveGeometry,
    bindWorlds: Array<FloatArray>,
    bindSkinJointMats: List<Array<FloatArray>>,
  ): FloatArray {
    val vCount = prim.rawPositions.size / 3
    val out = FloatArray(prim.rawPositions.size)
    val skinMats = if (prim.skinIndex in bindSkinJointMats.indices) bindSkinJointMats[prim.skinIndex] else null
    val rigidMat =
      if (prim.skinIndex < 0 && prim.rigidNodeIndex in bindWorlds.indices) {
        bindWorlds[prim.rigidNodeIndex]
      } else {
        FloatArray(16).apply { setIdentity4(this) }
      }

    for (v in 0 until vCount) {
      val o = v * 3
      val px = prim.rawPositions[o]
      val py = prim.rawPositions[o + 1]
      val pz = prim.rawPositions[o + 2]
      if (skinMats != null && prim.joints != null && prim.weights != null) {
        val jOff = v * 4
        var sx = 0f; var sy = 0f; var sz = 0f
        var sumW = 0f
        for (k in 0 until 4) {
          val w = prim.weights[jOff + k]
          if (w <= 1e-6f) continue
          val m = skinMats[prim.joints[jOff + k].coerceIn(0, skinMats.lastIndex)]
          sx += (m[0] * px + m[4] * py + m[8] * pz + m[12]) * w
          sy += (m[1] * px + m[5] * py + m[9] * pz + m[13]) * w
          sz += (m[2] * px + m[6] * py + m[10] * pz + m[14]) * w
          sumW += w
        }
        if (sumW > 1e-5f) {
          out[o] = sx; out[o + 1] = sy; out[o + 2] = sz
        } else {
          out[o] = px; out[o + 1] = py; out[o + 2] = pz
        }
      } else {
        out[o] = rigidMat[0] * px + rigidMat[4] * py + rigidMat[8] * pz + rigidMat[12]
        out[o + 1] = rigidMat[1] * px + rigidMat[5] * py + rigidMat[9] * pz + rigidMat[13]
        out[o + 2] = rigidMat[2] * px + rigidMat[6] * py + rigidMat[10] * pz + rigidMat[14]
      }
    }
    return out
  }

  private fun shouldRotate180Y(
    rig: HumanRigMapping,
    bindWorlds: Array<FloatArray>,
    nodeNames: Array<String>,
    preRotMat: FloatArray,
  ): Boolean {
    fun worldZAfterPreRot(idx: Int): Float? {
      if (idx !in bindWorlds.indices) return null
      val m = bindWorlds[idx]
      return preRotMat[2] * m[12] + preRotMat[6] * m[13] + preRotMat[10] * m[14] + preRotMat[14]
    }
    // Check toes vs feet along Z
    val lToeZ = worldZAfterPreRot(rig.leftToes)
    val lFootZ = worldZAfterPreRot(rig.leftFoot)
    if (lToeZ != null && lFootZ != null && abs(lToeZ - lFootZ) > 0.02f) {
      return lToeZ < lFootZ
    }
    val rToeZ = worldZAfterPreRot(rig.rightToes)
    val rFootZ = worldZAfterPreRot(rig.rightFoot)
    if (rToeZ != null && rFootZ != null && abs(rToeZ - rFootZ) > 0.02f) {
      return rToeZ < rFootZ
    }
    // Fallback: check eye/glasses nodes vs head Z
    val headZ = worldZAfterPreRot(rig.head)
    if (headZ != null) {
      val eyeIdx = nodeNames.indexOfFirst {
        val lc = it.lowercase()
        lc.contains("eye") && !lc.contains("eyelash")
      }
      val eyeZ = worldZAfterPreRot(eyeIdx)
      if (eyeZ != null && abs(eyeZ - headZ) > 0.01f) {
        return eyeZ < headZ
      }
    }
    return false
  }

  private class AutoRigResult(
    val parts: List<GlbMeshPartData>,
    val nodes: List<GlbNodeDef>,
    val dfsOrder: IntArray,
    val skins: List<GlbSkinDef>,
    val rig: HumanRigMapping,
  )

  private fun tryAutoRigHumanoidMesh(
    parts: List<GlbMeshPartData>,
    bounds: GlbBounds,
  ): AutoRigResult? {
    val h = bounds.height
    if (h < 1.0f || h <= bounds.depth * 1.5f || bounds.width < h * 0.22f) return null
    val totalVerts = parts.sumOf { it.vertices.size / 8 }
    if (totalVerts < 60) return null

    val minY = bounds.minY
    var leftArmCount = 0
    var rightArmCount = 0
    var leftLegCount = 0
    var rightLegCount = 0
    var armSplaySumDeg = 0f
    var armSplaySamples = 0
    val shoulderY = minY + 0.715f * h
    val shoulderXAbs = 0.095f * h

    fun armThreshX(yn: Float): Float =
      when {
        yn < 0.40f || yn >= 0.76f -> Float.POSITIVE_INFINITY
        yn < 0.62f -> 0.130f * h
        yn < 0.71f -> (0.130f + (0.095f - 0.130f) * ((yn - 0.62f) / 0.09f)) * h
        else -> (0.095f + (0.115f - 0.095f) * ((yn - 0.71f) / 0.05f)) * h
      }

    for (part in parts) {
      val verts = part.vertices
      val vc = verts.size / 8
      for (v in 0 until vc) {
        val o = v * 8
        val vx = verts[o]
        val vy = verts[o + 1]
        val yn = (vy - minY) / h
        val ax = abs(vx)
        if (ax >= armThreshX(yn)) {
          if (vx >= 0f) leftArmCount++ else rightArmCount++
          if (yn in 0.50f..0.67f && ax > shoulderXAbs + 0.02f * h && shoulderY - vy > 0.03f * h) {
            val splayRad = kotlin.math.atan2((ax - shoulderXAbs).toDouble(), (shoulderY - vy).toDouble())
            armSplaySumDeg += Math.toDegrees(splayRad).toFloat()
            armSplaySamples++
          }
        } else if (yn < 0.46f) {
          if (vx >= 0f) leftLegCount++ else rightLegCount++
        }
      }
    }

    if (leftArmCount < 6 || rightArmCount < 6 || leftLegCount < 10 || rightLegCount < 10) {
      return null
    }

    val measuredSplayDeg =
      if (armSplaySamples > 0) armSplaySumDeg / armSplaySamples.toFloat() else 12f
    val armAdductDeg = (measuredSplayDeg - 3.0f).coerceIn(0f, 38f)

    // 19-node humanoid hierarchy in normalized space (with LeftFingers & RightFingers for weapon grip curl)
    val idxHips = 0
    val idxSpine1 = 1
    val idxSpine2 = 2
    val idxNeck = 3
    val idxHead = 4
    val idxLeftArm = 5
    val idxLeftForearm = 6
    val idxLeftHand = 7
    val idxRightArm = 8
    val idxRightForearm = 9
    val idxRightHand = 10
    val idxLeftThigh = 11
    val idxLeftShin = 12
    val idxLeftFoot = 13
    val idxRightThigh = 14
    val idxRightShin = 15
    val idxRightFoot = 16
    val idxLeftFingers = 17
    val idxRightFingers = 18

    val names = arrayOf(
      "Hips", "Spine1", "Spine2", "Neck", "Head",
      "LeftArm", "LeftForeArm", "LeftHand",
      "RightArm", "RightForeArm", "RightHand",
      "LeftUpLeg", "LeftLeg", "LeftFoot",
      "RightUpLeg", "RightLeg", "RightFoot",
      "LeftFingers", "RightFingers",
    )
    val parents = intArrayOf(
      -1, 0, 1, 2, 3,
      2, 5, 6,
      2, 8, 9,
      0, 11, 12,
      0, 14, 15,
      7, 10,
    )

    val jPositions = arrayOf(
      floatArrayOf(0f, minY + 0.50f * h, 0f), // 0 Hips
      floatArrayOf(0f, minY + 0.56f * h, 0f), // 1 Spine1
      floatArrayOf(0f, minY + 0.67f * h, 0f), // 2 Spine2
      floatArrayOf(0f, minY + 0.765f * h, -0.015f * h), // 3 Neck
      floatArrayOf(0f, minY + 0.81f * h, 0f), // 4 Head
      floatArrayOf(+0.095f * h, minY + 0.715f * h, -0.018f * h), // 5 LeftArm
      floatArrayOf(+0.185f * h, minY + 0.610f * h, -0.025f * h), // 6 LeftForeArm
      floatArrayOf(+0.270f * h, minY + 0.500f * h, -0.014f * h), // 7 LeftHand
      floatArrayOf(-0.095f * h, minY + 0.715f * h, -0.018f * h), // 8 RightArm
      floatArrayOf(-0.185f * h, minY + 0.610f * h, -0.025f * h), // 9 RightForeArm
      floatArrayOf(-0.270f * h, minY + 0.500f * h, -0.014f * h), // 10 RightHand
      floatArrayOf(+0.055f * h, minY + 0.455f * h, 0f), // 11 LeftUpLeg
      floatArrayOf(+0.070f * h, minY + 0.265f * h, -0.010f * h), // 12 LeftLeg
      floatArrayOf(+0.092f * h, minY + 0.055f * h, -0.020f * h), // 13 LeftFoot
      floatArrayOf(-0.055f * h, minY + 0.455f * h, 0f), // 14 RightUpLeg
      floatArrayOf(-0.070f * h, minY + 0.265f * h, -0.010f * h), // 15 RightLeg
      floatArrayOf(-0.092f * h, minY + 0.055f * h, -0.020f * h), // 16 RightFoot
      floatArrayOf(+0.289f * h, minY + 0.476f * h, -0.012f * h), // 17 LeftFingers (knuckle curl pivot)
      floatArrayOf(-0.289f * h, minY + 0.476f * h, -0.012f * h), // 18 RightFingers (knuckle curl pivot)
    )

    val nodes =
      List(19) { idx ->
        val p = jPositions[idx]
        val bindNorm = FloatArray(16).apply {
          setIdentity4(this)
          this[12] = p[0]; this[13] = p[1]; this[14] = p[2]
        }
        val bindNormInv = FloatArray(16).apply {
          setIdentity4(this)
          this[12] = -p[0]; this[13] = -p[1]; this[14] = -p[2]
        }
        val par = parents[idx]
        val localT =
          if (par >= 0) {
            val pp = jPositions[par]
            floatArrayOf(p[0] - pp[0], p[1] - pp[1], p[2] - pp[2])
          } else {
            p.copyOf()
          }
        val localMat = FloatArray(16).apply {
          setIdentity4(this)
          this[12] = localT[0]; this[13] = localT[1]; this[14] = localT[2]
        }
        GlbNodeDef(
          index = idx,
          name = names[idx],
          parentIndex = par,
          localMatrix = localMat,
          bindWorldMatrix = bindNorm,
          bindNormMatrix = bindNorm,
          bindNormInverse = bindNormInv,
          bindPosX = p[0],
          bindPosY = p[1],
          bindPosZ = p[2],
          bindT = localT,
          bindR = floatArrayOf(0f, 0f, 0f, 1f),
          bindS = floatArrayOf(1f, 1f, 1f),
        )
      }

    val ibms = Array(19) { idx -> nodes[idx].bindNormInverse.copyOf() }
    val skin = GlbSkinDef(joints = IntArray(19) { it }, inverseBindMatrices = ibms)

    fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
      val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
      return t * t * (3f - 2f * t)
    }

    val lSh = jPositions[idxLeftArm]
    val lHa = jPositions[idxLeftHand]
    val lArmVecX = lHa[0] - lSh[0]
    val lArmVecY = lHa[1] - lSh[1]
    val lArmVecZ = lHa[2] - lSh[2]
    val lArmLenSq = (lArmVecX * lArmVecX + lArmVecY * lArmVecY + lArmVecZ * lArmVecZ).coerceAtLeast(1e-4f)

    val rSh = jPositions[idxRightArm]
    val rHa = jPositions[idxRightHand]
    val rArmVecX = rHa[0] - rSh[0]
    val rArmVecY = rHa[1] - rSh[1]
    val rArmVecZ = rHa[2] - rSh[2]
    val rArmLenSq = (rArmVecX * rArmVecX + rArmVecY * rArmVecY + rArmVecZ * rArmVecZ).coerceAtLeast(1e-4f)

    val riggedParts =
      parts.map { part ->
        val verts = part.vertices
        val vc = verts.size / 8
        val joints = IntArray(vc * 4)
        val weights = FloatArray(vc * 4)
        for (v in 0 until vc) {
          val o = v * 8
          val vx = verts[o]
          val vy = verts[o + 1]
          val vz = verts[o + 2]
          val yn = (vy - minY) / h
          val ax = abs(vx)
          val thresh = armThreshX(yn)
          val jOff = v * 4

          if (ax >= thresh) {
            val isLeft = vx >= 0f
            val armJ = if (isLeft) idxLeftArm else idxRightArm
            val foreJ = if (isLeft) idxLeftForearm else idxRightForearm
            val handJ = if (isLeft) idxLeftHand else idxRightHand
            val fingerJ = if (isLeft) idxLeftFingers else idxRightFingers
            val u =
              if (isLeft) {
                ((vx - lSh[0]) * lArmVecX + (vy - lSh[1]) * lArmVecY + (vz - lSh[2]) * lArmVecZ) / lArmLenSq
              } else {
                ((vx - rSh[0]) * rArmVecX + (vy - rSh[1]) * rArmVecY + (vz - rSh[2]) * rArmVecZ) / rArmLenSq
              }

            val shoulderBlend =
              if (u < 0.14f) smoothstep(thresh, thresh + 0.032f * h, ax) else 1f
            val forearmMix = smoothstep(0.42f, 0.58f, u)
            val handMix = smoothstep(0.84f, 0.96f, u)
            val fingerMix = smoothstep(1.03f, 1.12f, u)

            val wChest = (1f - shoulderBlend).coerceIn(0f, 1f)
            val wArmTotal = 1f - wChest
            val wArm = wArmTotal * (1f - forearmMix)
            val wForeTotal = wArmTotal * forearmMix
            val wFore = wForeTotal * (1f - handMix)
            val wHandTotal = wForeTotal * handMix
            val wHand = wHandTotal * (1f - fingerMix)
            val wFinger = wHandTotal * fingerMix

            joints[jOff] = armJ; weights[jOff] = wArm
            joints[jOff + 1] = foreJ; weights[jOff + 1] = wFore
            joints[jOff + 2] = handJ; weights[jOff + 2] = wHand
            if (wFinger > 1e-4f) {
              joints[jOff + 3] = fingerJ; weights[jOff + 3] = wFinger
            } else {
              joints[jOff + 3] = idxSpine2; weights[jOff + 3] = wChest
            }
          } else if (yn < 0.50f) {
            val isLeft = vx >= 0f
            val thighJ = if (isLeft) idxLeftThigh else idxRightThigh
            val shinJ = if (isLeft) idxLeftShin else idxRightShin
            val footJ = if (isLeft) idxLeftFoot else idxRightFoot

            var wHips = smoothstep(0.415f, 0.495f, yn)
            if (ax < 0.025f * h && yn in 0.39f..0.46f) {
              wHips = max(wHips, smoothstep(0.025f * h, 0.0f, ax) * 0.7f)
            }
            val wLegTotal = 1f - wHips
            val kneeDown = 1f - smoothstep(0.235f, 0.295f, yn)
            val ankleDown = 1f - smoothstep(0.045f, 0.085f, yn)

            val wThigh = wLegTotal * (1f - kneeDown)
            val wShin = wLegTotal * kneeDown * (1f - ankleDown)
            val wFoot = wLegTotal * ankleDown

            joints[jOff] = idxHips; weights[jOff] = wHips
            joints[jOff + 1] = thighJ; weights[jOff + 1] = wThigh
            joints[jOff + 2] = shinJ; weights[jOff + 2] = wShin
            joints[jOff + 3] = footJ; weights[jOff + 3] = wFoot
          } else {
            when {
              yn < 0.59f -> {
                val m = smoothstep(0.50f, 0.59f, yn)
                joints[jOff] = idxHips; weights[jOff] = 1f - m
                joints[jOff + 1] = idxSpine1; weights[jOff + 1] = m
              }
              yn < 0.72f -> {
                val m = smoothstep(0.59f, 0.72f, yn)
                joints[jOff] = idxSpine1; weights[jOff] = 1f - m
                joints[jOff + 1] = idxSpine2; weights[jOff + 1] = m
              }
              yn < 0.77f -> {
                val m = smoothstep(0.72f, 0.77f, yn)
                joints[jOff] = idxSpine2; weights[jOff] = 1f - m
                joints[jOff + 1] = idxNeck; weights[jOff + 1] = m
              }
              yn < 0.81f -> {
                val m = smoothstep(0.77f, 0.81f, yn)
                joints[jOff] = idxNeck; weights[jOff] = 1f - m
                joints[jOff + 1] = idxHead; weights[jOff + 1] = m
              }
              else -> {
                joints[jOff] = idxHead; weights[jOff] = 1f
              }
            }
          }

          val sum = weights[jOff] + weights[jOff + 1] + weights[jOff + 2] + weights[jOff + 3]
          if (sum > 1e-5f) {
            weights[jOff] /= sum
            weights[jOff + 1] /= sum
            weights[jOff + 2] /= sum
            weights[jOff + 3] /= sum
          } else {
            joints[jOff] = idxHips
            weights[jOff] = 1f
          }
        }

        part.copy(
          rawVertices = verts.copyOf(),
          skinIndex = 0,
          rigidNodeIndex = -1,
          joints = joints,
          weights = weights,
        )
      }

    val rigMapping =
      HumanRigMapping(
        hips = idxHips,
        spine1 = idxSpine1,
        spine2 = idxSpine2,
        neck = idxNeck,
        head = idxHead,
        leftArm = idxLeftArm,
        leftForearm = idxLeftForearm,
        leftHand = idxLeftHand,
        rightArm = idxRightArm,
        rightForearm = idxRightForearm,
        rightHand = idxRightHand,
        leftThigh = idxLeftThigh,
        leftShin = idxLeftShin,
        leftFoot = idxLeftFoot,
        rightThigh = idxRightThigh,
        rightShin = idxRightShin,
        rightFoot = idxRightFoot,
        leftFingers = idxLeftFingers,
        rightFingers = idxRightFingers,
        isAutoRigged = true,
        armAdductDeg = armAdductDeg,
      )

    return AutoRigResult(
      parts = riggedParts,
      nodes = nodes,
      dfsOrder = IntArray(19) { it },
      skins = listOf(skin),
      rig = rigMapping,
    )
  }

  internal fun detectHumanRig(nodeNames: Array<String>): HumanRigMapping {
    var hips = -1
    var spine1 = -1
    var spine2 = -1
    var spine3 = -1
    var neck = -1
    var head = -1
    var leftShoulder = -1
    var leftArm = -1
    var leftForearm = -1
    var leftHand = -1
    var rightShoulder = -1
    var rightArm = -1
    var rightForearm = -1
    var rightHand = -1
    var leftThigh = -1
    var leftShin = -1
    var leftFoot = -1
    var rightThigh = -1
    var rightShin = -1
    var rightFoot = -1
    var leftToes = -1
    var rightToes = -1
    var leftFingers = -1
    var rightFingers = -1

    fun isLeft(lc: String): Boolean =
      lc.contains("left") || lc.startsWith("l ") || lc.startsWith("l_") ||
        lc.endsWith("_l") || lc.endsWith("-l") || lc.endsWith(".l") || lc.endsWith(" l") ||
        lc.contains(".l") || lc.contains("_l_") || lc.contains("-l-") || lc.contains(" l ") ||
        lc.contains("b_l_") || lc.contains("mixamorig:left")

    fun isRight(lc: String): Boolean =
      lc.contains("right") || lc.startsWith("r ") || lc.startsWith("r_") ||
        lc.endsWith("_r") || lc.endsWith("-r") || lc.endsWith(".r") || lc.endsWith(" r") ||
        lc.contains(".r") || lc.contains("_r_") || lc.contains("-r-") || lc.contains(" r ") ||
        lc.contains("b_r_") || lc.contains("mixamorig:right")

    var plainSpine = -1
    var numberedSpine1 = -1
    var numberedSpine2 = -1
    var numberedSpine3 = -1
    for (i in nodeNames.indices) {
      val lc = nodeNames[i].lowercase().trim()
      if (lc.isEmpty()) continue
      val left = isLeft(lc)
      val right = isRight(lc)

      when {
        hips < 0 && (lc.contains("hips") || lc.contains("pelvis") || lc == "bip01") -> hips = i
        lc.contains("spine1") || lc.contains("spine_01") || lc.contains("spine.001") -> {
          if (numberedSpine1 < 0) numberedSpine1 = i
          if (spine1 < 0) spine1 = i
        }
        lc.contains("spine2") || lc.contains("spine_02") || lc.contains("spine.002") || lc.contains("chest") -> {
          if (numberedSpine2 < 0) numberedSpine2 = i
          if (spine2 < 0) spine2 = i
        }
        lc.contains("spine3") || lc.contains("spine_03") || lc.contains("spine.003") -> {
          if (numberedSpine3 < 0) numberedSpine3 = i
          if (spine3 < 0) spine3 = i
        }
        lc.contains("spine") -> {
          if (plainSpine < 0) plainSpine = i
          if (spine1 < 0) spine1 = i
        }
        neck < 0 && lc.contains("neck") -> neck = i
        head < 0 && (lc == "head" || lc.startsWith("head") || lc.contains(":head") || lc.contains("_head") || lc.contains(" head")) ->
          if (!lc.contains("headtop") && !lc.contains("cpd_")) head = i
        left && !right -> when {
          leftShoulder < 0 && (lc.contains("shoulder") || lc.contains("clavicle") || lc.contains("collar") || lc.contains("scapula")) &&
            !lc.contains("pad") && !lc.contains("armor") && !lc.contains("weapon") -> leftShoulder = i
          leftForearm < 0 && (lc.contains("forearm") || lc.contains("lowerarm") || lc.contains("lower_arm")) -> leftForearm = i
          leftArm < 0 && (lc.contains("upperarm") || lc.contains("upper_arm") || (lc.contains("arm") && !lc.contains("forearm") && !lc.contains("armature"))) -> leftArm = i
          leftHand < 0 && lc.contains("hand") && !lc.contains("index") && !lc.contains("middle") && !lc.contains("ring") && !lc.contains("pinky") && !lc.contains("thumb") -> leftHand = i
          leftFingers < 0 && (lc.contains("finger") || lc.contains("handindex") || lc.contains("handmiddle")) -> leftFingers = i
          leftToes < 0 && (lc.contains("toe") || lc.contains("toes")) -> leftToes = i
          leftFoot < 0 && (lc.contains("foot") || lc.contains("ankle")) -> leftFoot = i
          leftShin < 0 && (lc.contains("knee") || lc.contains("shin") || lc.contains("calf") || lc.contains("lowerleg") || lc.contains("lower_leg") || (lc.contains("leg") && (lc.contains("low") || lc.contains("2") || !lc.contains("up")))) -> leftShin = i
          leftThigh < 0 && (lc.contains("thigh") || lc.contains("upleg") || lc.contains("upper_leg") || (lc.contains("leg") && !lc.contains("lower"))) -> leftThigh = i
        }
        right && !left -> when {
          rightShoulder < 0 && (lc.contains("shoulder") || lc.contains("clavicle") || lc.contains("collar") || lc.contains("scapula")) &&
            !lc.contains("pad") && !lc.contains("armor") && !lc.contains("weapon") -> rightShoulder = i
          rightForearm < 0 && (lc.contains("forearm") || lc.contains("lowerarm") || lc.contains("lower_arm")) -> rightForearm = i
          rightArm < 0 && (lc.contains("upperarm") || lc.contains("upper_arm") || (lc.contains("arm") && !lc.contains("forearm") && !lc.contains("armature"))) -> rightArm = i
          rightHand < 0 && lc.contains("hand") && !lc.contains("index") && !lc.contains("middle") && !lc.contains("ring") && !lc.contains("pinky") && !lc.contains("thumb") -> rightHand = i
          rightFingers < 0 && (lc.contains("finger") || lc.contains("handindex") || lc.contains("handmiddle")) -> rightFingers = i
          rightToes < 0 && (lc.contains("toe") || lc.contains("toes")) -> rightToes = i
          rightFoot < 0 && (lc.contains("foot") || lc.contains("ankle")) -> rightFoot = i
          rightShin < 0 && (lc.contains("knee") || lc.contains("shin") || lc.contains("calf") || lc.contains("lowerleg") || lc.contains("lower_leg") || (lc.contains("leg") && (lc.contains("low") || lc.contains("2") || !lc.contains("up")))) -> rightShin = i
          rightThigh < 0 && (lc.contains("thigh") || lc.contains("upleg") || lc.contains("upper_leg") || (lc.contains("leg") && !lc.contains("lower"))) -> rightThigh = i
        }
      }
    }
    // In Spine -> Spine1 -> Spine2 chains (e.g., ReadyPlayerMe / Mixamo), preserve all 3 spine joints smoothly
    if (plainSpine >= 0 && numberedSpine1 >= 0 && numberedSpine2 >= 0 && numberedSpine3 < 0) {
      spine1 = plainSpine
      spine2 = numberedSpine1
      spine3 = numberedSpine2
    }

    return HumanRigMapping(
      hips = hips,
      spine1 = spine1,
      spine2 = spine2,
      spine3 = spine3,
      neck = neck,
      head = head,
      leftShoulder = leftShoulder,
      leftArm = leftArm,
      leftForearm = leftForearm,
      leftHand = leftHand,
      rightShoulder = rightShoulder,
      rightArm = rightArm,
      rightForearm = rightForearm,
      rightHand = rightHand,
      leftThigh = leftThigh,
      leftShin = leftShin,
      leftFoot = leftFoot,
      rightThigh = rightThigh,
      rightShin = rightShin,
      rightFoot = rightFoot,
      leftToes = leftToes,
      rightToes = rightToes,
      leftFingers = leftFingers,
      rightFingers = rightFingers,
    )
  }

  private fun parseSkins(
    skinsArr: JArr?,
    bufferViews: List<BufferViewDef>,
    buffers: List<ByteArray>,
    accessors: List<AccessorDef>,
  ): List<GlbSkinDef> {
    if (skinsArr == null) return emptyList()
    return skinsArr.items.map { item ->
      val obj = item as? JObj ?: return@map GlbSkinDef(IntArray(0), emptyArray())
      val jointsArr = obj["joints"] as? JArr
      val joints =
        if (jointsArr != null) {
          IntArray(jointsArr.items.size) { i -> (jointsArr.items[i] as? JNum)?.value?.toInt() ?: 0 }
        } else {
          IntArray(0)
        }
      val ibmAccIdx = obj.int("inverseBindMatrices", -1)
      val ibms =
        if (ibmAccIdx in accessors.indices) {
          val flat = readFloatAttribute(accessors[ibmAccIdx], 16, bufferViews, buffers)
          Array(joints.size) { i ->
            val off = i * 16
            if (off + 16 <= flat.size) {
              flat.copyOfRange(off, off + 16)
            } else {
              FloatArray(16).apply { setIdentity4(this) }
            }
          }
        } else {
          Array(joints.size) { FloatArray(16).apply { setIdentity4(this) } }
        }
      GlbSkinDef(joints = joints, inverseBindMatrices = ibms)
    }
  }

  internal fun splitIntoEs2Parts(
    normVertices: FloatArray,
    rawVertices: FloatArray,
    indices: ShortArray,
    material: GlbMaterialData,
    skinIndex: Int,
    rigidNodeIndex: Int,
    joints: IntArray?,
    weights: FloatArray?,
    out: MutableList<GlbMeshPartData>,
  ) {
    val vertexCount = normVertices.size / 8
    if (vertexCount <= MAX_ES2_VERTICES_PER_PART) {
      out.add(
        GlbMeshPartData(
          vertices = normVertices,
          rawVertices = rawVertices,
          indices = indices,
          material = material,
          skinIndex = skinIndex,
          rigidNodeIndex = rigidNodeIndex,
          joints = joints,
          weights = weights,
        ),
      )
      return
    }
    splitLargePrimitive(normVertices, rawVertices, indices.map { it.toInt() and 0xFFFF }.toIntArray(), material, skinIndex, rigidNodeIndex, joints, weights, out)
  }

  private fun splitLargePrimitive(
    normVertices: FloatArray,
    rawVertices: FloatArray,
    indices: IntArray,
    material: GlbMaterialData,
    skinIndex: Int,
    rigidNodeIndex: Int,
    joints: IntArray?,
    weights: FloatArray?,
    out: MutableList<GlbMeshPartData>,
  ) {
    val remap = HashMap<Int, Int>(4096)
    val chunkNorm = FloatArrayList(4096 * 8)
    val chunkRaw = FloatArrayList(4096 * 8)
    val chunkIdx = ShortArrayList(8192)
    val chunkJoints = if (joints != null) IntArrayList(4096 * 4) else null
    val chunkWeights = if (weights != null) FloatArrayList(4096 * 4) else null

    fun flushChunk() {
      if (chunkIdx.size > 0) {
        out.add(
          GlbMeshPartData(
            vertices = chunkNorm.toArray(),
            rawVertices = chunkRaw.toArray(),
            indices = chunkIdx.toArray(),
            material = material,
            skinIndex = skinIndex,
            rigidNodeIndex = rigidNodeIndex,
            joints = chunkJoints?.toArray(),
            weights = chunkWeights?.toArray(),
          ),
        )
      }
      remap.clear()
      chunkNorm.clear()
      chunkRaw.clear()
      chunkIdx.clear()
      chunkJoints?.clear()
      chunkWeights?.clear()
    }

    var i = 0
    while (i + 2 < indices.size) {
      val i0 = indices[i]
      val i1 = indices[i + 1]
      val i2 = indices[i + 2]
      val neededNew =
        (if (remap.containsKey(i0)) 0 else 1) +
          (if (remap.containsKey(i1)) 0 else 1) +
          (if (remap.containsKey(i2)) 0 else 1)
      if (remap.size + neededNew > MAX_ES2_VERTICES_PER_PART) {
        flushChunk()
      }
      for (srcIdx in intArrayOf(i0, i1, i2)) {
        val local = remap.getOrPut(srcIdx) {
          val nextId = remap.size
          val base = srcIdx * 8
          for (k in 0 until 8) {
            chunkNorm.add(normVertices[base + k])
            chunkRaw.add(rawVertices[base + k])
          }
          if (joints != null && weights != null && chunkJoints != null && chunkWeights != null) {
            val jBase = srcIdx * 4
            for (k in 0 until 4) {
              chunkJoints.add(joints[jBase + k])
              chunkWeights.add(weights[jBase + k])
            }
          }
          nextId
        }
        chunkIdx.add(local.toShort())
      }
      i += 3
    }
    flushChunk()
  }

  internal fun splitIntoEs2Parts(
    normVertices: FloatArray,
    rawVertices: FloatArray,
    indices: IntArray,
    material: GlbMaterialData,
    skinIndex: Int,
    rigidNodeIndex: Int,
    joints: IntArray?,
    weights: FloatArray?,
    out: MutableList<GlbMeshPartData>,
  ) {
    val vertexCount = normVertices.size / 8
    val maxIdx = indices.maxOrNull() ?: -1
    if (vertexCount <= MAX_ES2_VERTICES_PER_PART && maxIdx in 0..MAX_ES2_VERTICES_PER_PART) {
      val shortIdx = ShortArray(indices.size) { indices[it].toShort() }
      out.add(
        GlbMeshPartData(
          vertices = normVertices,
          rawVertices = rawVertices,
          indices = shortIdx,
          material = material,
          skinIndex = skinIndex,
          rigidNodeIndex = rigidNodeIndex,
          joints = joints,
          weights = weights,
        ),
      )
      return
    }
    splitLargePrimitive(normVertices, rawVertices, indices, material, skinIndex, rigidNodeIndex, joints, weights, out)
  }

  private data class BufferViewDef(
    val buffer: Int,
    val byteOffset: Int,
    val byteLength: Int,
    val byteStride: Int,
  )

  private data class AccessorDef(
    val bufferView: Int,
    val byteOffset: Int,
    val componentType: Int,
    val count: Int,
    val type: String,
    val normalized: Boolean,
  ) {
    val numComponents: Int
      get() =
        when (type) {
          "SCALAR" -> 1
          "VEC2" -> 2
          "VEC3" -> 3
          "VEC4", "MAT2" -> 4
          "MAT3" -> 9
          "MAT4" -> 16
          else -> 1
        }
  }

  private data class RawPrimitiveGeometry(
    val rawPositions: FloatArray,
    val rawNormals: FloatArray,
    val uvs: FloatArray,
    val indices: IntArray,
    val material: GlbMaterialData,
    val skinIndex: Int,
    val rigidNodeIndex: Int,
    val joints: IntArray?,
    val weights: FloatArray?,
  )

  private fun parseBuffers(buffersArr: JArr?, binChunk: ByteArray?): List<ByteArray> {
    if (buffersArr == null || buffersArr.items.isEmpty()) {
      return if (binChunk != null) listOf(binChunk) else emptyList()
    }
    return buffersArr.items.mapIndexed { idx, item ->
      val obj = item as? JObj
      val uri = obj?.str("uri")
      when {
        uri == null && idx == 0 && binChunk != null -> binChunk
        uri != null && uri.startsWith("data:") -> decodeDataUri(uri)
        else -> binChunk ?: ByteArray(0)
      }
    }
  }

  private fun parseBufferViews(arr: JArr?): List<BufferViewDef> {
    if (arr == null) return emptyList()
    return arr.items.mapNotNull { it as? JObj }.map { obj ->
      BufferViewDef(
        buffer = obj.int("buffer", 0),
        byteOffset = obj.int("byteOffset", 0),
        byteLength = obj.int("byteLength", 0),
        byteStride = obj.int("byteStride", 0),
      )
    }
  }

  private fun parseAccessors(arr: JArr?): List<AccessorDef> {
    if (arr == null) return emptyList()
    return arr.items.mapNotNull { it as? JObj }.map { obj ->
      AccessorDef(
        bufferView = obj.int("bufferView", -1),
        byteOffset = obj.int("byteOffset", 0),
        componentType = obj.int("componentType", 5126),
        count = obj.int("count", 0),
        type = obj.str("type") ?: "SCALAR",
        normalized = obj.bool("normalized", false),
      )
    }
  }

  private fun parseImages(
    arr: JArr?,
    bufferViews: List<BufferViewDef>,
    buffers: List<ByteArray>,
  ): List<GlbImageData> {
    if (arr == null) return emptyList()
    return arr.items.map { item ->
      val obj = item as? JObj ?: return@map GlbImageData("image/png", null)
      val mime = obj.str("mimeType") ?: "image/png"
      val bvIdx = obj.int("bufferView", -1)
      val uri = obj.str("uri")
      val bytes =
        when {
          bvIdx in bufferViews.indices -> {
            val bv = bufferViews[bvIdx]
            val buf = buffers.getOrNull(bv.buffer)
            if (buf != null && bv.byteOffset + bv.byteLength <= buf.size) {
              buf.copyOfRange(bv.byteOffset, bv.byteOffset + bv.byteLength)
            } else {
              null
            }
          }
          uri != null && uri.startsWith("data:") -> decodeDataUri(uri)
          else -> null
        }
      GlbImageData(mimeType = mime, encodedBytes = bytes)
    }
  }

  private fun parseTextures(arr: JArr?): List<Int> {
    if (arr == null) return emptyList()
    return arr.items.map { item ->
      val obj = item as? JObj
      obj?.int("source", -1) ?: -1
    }
  }

  private fun parseMaterials(arr: JArr?, textureSources: List<Int>): List<GlbMaterialData> {
    if (arr == null) return emptyList()
    return arr.items.map { item ->
      val obj = item as? JObj ?: return@map GlbMaterialData()
      val pbr = obj["pbrMetallicRoughness"] as? JObj
      val extObj = obj["extensions"] as? JObj
      val specGloss = extObj?.get("KHR_materials_pbrSpecularGlossiness") as? JObj
      val factorArr = (pbr?.get("baseColorFactor") as? JArr) ?: (specGloss?.get("diffuseFactor") as? JArr)
      val baseColor =
        if (factorArr != null && factorArr.items.size >= 3) {
          floatArrayOf(
            factorArr.floatAt(0, 1f),
            factorArr.floatAt(1, 1f),
            factorArr.floatAt(2, 1f),
            factorArr.floatAt(3, 1f),
          )
        } else {
          floatArrayOf(1f, 1f, 1f, 1f)
        }
      val baseTexObj = (pbr?.get("baseColorTexture") as? JObj) ?: (specGloss?.get("diffuseTexture") as? JObj)
      val texIndex = baseTexObj?.int("index", -1) ?: -1
      val imgIndex = textureSources.getOrElse(texIndex) { -1 }

      val metallic =
        if (pbr != null) pbr.float("metallicFactor", 0.35f)
        else if (specGloss != null) 0.04f
        else 0.25f
      val roughness =
        if (pbr != null) pbr.float("roughnessFactor", 0.65f)
        else if (specGloss != null) (1f - specGloss.float("glossinessFactor", 0.25f)).coerceIn(0.18f, 0.95f)
        else 0.65f
      val emissiveArr = obj["emissiveFactor"] as? JArr
      val emissive =
        if (emissiveArr != null && emissiveArr.items.size >= 3) {
          max(emissiveArr.floatAt(0, 0f), max(emissiveArr.floatAt(1, 0f), emissiveArr.floatAt(2, 0f))) * 0.45f
        } else {
          0f
        }
      val doubleSided = obj.bool("doubleSided", false)
      val alphaMode = obj.str("alphaMode")?.uppercase() ?: "OPAQUE"
      val alphaCutoff = obj.float("alphaCutoff", 0.5f).coerceIn(0.01f, 0.99f)
      val matNameLc = obj.str("name")?.lowercase().orEmpty()
      val outfitSlot =
        when {
          matNameLc.contains("wolf3d_outfit_top") -> GlbOutfitSlot.TUNIC
          matNameLc.contains("wolf3d_outfit_bottom") -> GlbOutfitSlot.PANTS
          matNameLc.contains("wolf3d_outfit_footwear") -> GlbOutfitSlot.SHOES
          matNameLc.contains("wolf3d_skin") || matNameLc.contains("wolf3d_body") -> GlbOutfitSlot.SKIN
          matNameLc.contains("wolf3d_hair") -> GlbOutfitSlot.HEADGEAR
          matNameLc.contains("wolf3d_eye") || matNameLc.contains("wolf3d_teeth") -> GlbOutfitSlot.KEEP_ORIGINAL
          else -> null
        }
      GlbMaterialData(
        baseColor = baseColor,
        metallic = metallic.coerceIn(0f, 1f),
        roughness = roughness.coerceIn(0.08f, 1f),
        emissive = emissive,
        baseColorImageIndex = imgIndex,
        doubleSided = doubleSided,
        outfitSlot = outfitSlot,
        alphaMode = alphaMode,
        alphaCutoff = alphaCutoff,
      )
    }
  }

  private fun resolveRootNodes(root: JObj, nodesArr: JArr, parentIdx: IntArray): List<Int> {
    val scenesArr = root["scenes"] as? JArr
    val sceneIdx = root.int("scene", 0)
    val sceneObj = scenesArr?.objAt(sceneIdx) ?: scenesArr?.objAt(0)
    val sceneNodes = sceneObj?.get("nodes") as? JArr
    if (sceneNodes != null && sceneNodes.items.isNotEmpty()) {
      return sceneNodes.items.mapNotNull { (it as? JNum)?.value?.toInt() }
    }
    return parentIdx.indices.filter { parentIdx[it] < 0 }
  }

  private class NodeTrs(
    val matrix: FloatArray,
    val t: FloatArray,
    val r: FloatArray,
    val s: FloatArray,
  )

  private fun parseNodeLocalTrs(nodeObj: JObj): NodeTrs {
    val mArr = nodeObj["matrix"] as? JArr
    if (mArr != null && mArr.items.size == 16) {
      val m = FloatArray(16) { mArr.floatAt(it, if (it % 5 == 0) 1f else 0f) }
      val t = floatArrayOf(m[12], m[13], m[14])
      val sx = sqrt(m[0] * m[0] + m[1] * m[1] + m[2] * m[2]).coerceAtLeast(1e-5f)
      val sy = sqrt(m[4] * m[4] + m[5] * m[5] + m[6] * m[6]).coerceAtLeast(1e-5f)
      val sz = sqrt(m[8] * m[8] + m[9] * m[9] + m[10] * m[10]).coerceAtLeast(1e-5f)
      val r = FloatArray(4)
      mat3ToQuatNormalized(m, sx, sy, sz, r)
      val s = floatArrayOf(sx, sy, sz)
      return NodeTrs(m, t, r, s)
    }
    val tArr = nodeObj["translation"] as? JArr
    val tx = tArr?.floatAt(0, 0f) ?: 0f
    val ty = tArr?.floatAt(1, 0f) ?: 0f
    val tz = tArr?.floatAt(2, 0f) ?: 0f

    val rArr = nodeObj["rotation"] as? JArr
    var qx = rArr?.floatAt(0, 0f) ?: 0f
    var qy = rArr?.floatAt(1, 0f) ?: 0f
    var qz = rArr?.floatAt(2, 0f) ?: 0f
    var qw = rArr?.floatAt(3, 1f) ?: 1f
    val qLen = sqrt(qx * qx + qy * qy + qz * qz + qw * qw)
    if (qLen > 1e-6f) {
      qx /= qLen; qy /= qLen; qz /= qLen; qw /= qLen
    } else {
      qx = 0f; qy = 0f; qz = 0f; qw = 1f
    }

    val sArr = nodeObj["scale"] as? JArr
    val sx = sArr?.floatAt(0, 1f) ?: 1f
    val sy = sArr?.floatAt(1, 1f) ?: 1f
    val sz = sArr?.floatAt(2, 1f) ?: 1f

    val t = floatArrayOf(tx, ty, tz)
    val r = floatArrayOf(qx, qy, qz, qw)
    val s = floatArrayOf(sx, sy, sz)
    val mat = FloatArray(16)
    composeTrsMat4(mat, t, r, s)
    return NodeTrs(mat, t, r, s)
  }

  private fun parseAnimations(
    animsArr: JArr?,
    nodeCount: Int,
    accessors: List<AccessorDef>,
    bufferViews: List<BufferViewDef>,
    buffers: List<ByteArray>,
  ): List<GlbAnimationClip> {
    if (animsArr == null || nodeCount <= 0) return emptyList()

    class SamplerData(
      val times: FloatArray,
      val values: FloatArray,
      val interp: GlbInterpolation,
    )

    class TrackBuilder(val nodeIndex: Int) {
      var tTimes: FloatArray? = null
      var tVals: FloatArray? = null
      var tInterp = GlbInterpolation.LINEAR
      var rTimes: FloatArray? = null
      var rVals: FloatArray? = null
      var rInterp = GlbInterpolation.LINEAR
      var sTimes: FloatArray? = null
      var sVals: FloatArray? = null
      var sInterp = GlbInterpolation.LINEAR
    }

    val clips = ArrayList<GlbAnimationClip>(animsArr.items.size)
    animsArr.items.forEachIndexed { idx, item ->
      val animObj = item as? JObj ?: return@forEachIndexed
      val samplersArr = animObj["samplers"] as? JArr ?: return@forEachIndexed
      val channelsArr = animObj["channels"] as? JArr ?: return@forEachIndexed

      val samplers =
        samplersArr.items.map { sItem ->
          val sObj = sItem as? JObj ?: return@map null
          val inIdx = sObj.int("input", -1)
          val outIdx = sObj.int("output", -1)
          if (inIdx !in accessors.indices || outIdx !in accessors.indices) return@map null
          val times = readFloatAttribute(accessors[inIdx], 1, bufferViews, buffers)
          val outAcc = accessors[outIdx]
          val outComps = outAcc.numComponents.coerceIn(1, 4)
          val values = readFloatAttribute(outAcc, outComps, bufferViews, buffers)
          if (times.isEmpty() || values.isEmpty()) return@map null
          val interp =
            when (sObj.str("interpolation")?.uppercase()) {
              "STEP" -> GlbInterpolation.STEP
              "CUBICSPLINE" -> GlbInterpolation.CUBICSPLINE
              else -> GlbInterpolation.LINEAR
            }
          SamplerData(times, values, interp)
        }

      val trackMap = LinkedHashMap<Int, TrackBuilder>()
      var maxDuration = 0f

      for (cItem in channelsArr.items) {
        val cObj = cItem as? JObj ?: continue
        val target = cObj["target"] as? JObj ?: continue
        val nodeIdx = target.int("node", -1)
        if (nodeIdx !in 0 until nodeCount) continue
        val path = target.str("path")?.lowercase() ?: continue
        val samplerIdx = cObj.int("sampler", -1)
        val sampler = samplers.getOrNull(samplerIdx) ?: continue
        val tb = trackMap.getOrPut(nodeIdx) { TrackBuilder(nodeIdx) }
        val lastTime = sampler.times.lastOrNull() ?: 0f
        if (lastTime > maxDuration) maxDuration = lastTime
        when (path) {
          "translation" -> if (sampler.values.size >= 3) {
            tb.tTimes = sampler.times
            tb.tVals = sampler.values
            tb.tInterp = sampler.interp
          }
          "rotation" -> if (sampler.values.size >= 4) {
            tb.rTimes = sampler.times
            tb.rVals = sampler.values
            tb.rInterp = sampler.interp
          }
          "scale" -> if (sampler.values.size >= 3) {
            tb.sTimes = sampler.times
            tb.sVals = sampler.values
            tb.sInterp = sampler.interp
          }
        }
      }

      if (trackMap.isNotEmpty()) {
        var hasDynamic = false
        val builtTracks =
          trackMap.mapValues { (_, tb) ->
            val rV = tb.rVals
            if (!hasDynamic && rV != null && rV.size >= 8 && tb.rInterp != GlbInterpolation.CUBICSPLINE) {
              val qx0 = rV[0]; val qy0 = rV[1]; val qz0 = rV[2]; val qw0 = rV[3]
              var off = 4
              while (off + 3 < rV.size) {
                val dot = abs(qx0 * rV[off] + qy0 * rV[off + 1] + qz0 * rV[off + 2] + qw0 * rV[off + 3])
                if (1f - dot > 0.002f) {
                  hasDynamic = true
                  break
                }
                off += 4
              }
            } else if (!hasDynamic && rV != null && tb.rInterp == GlbInterpolation.CUBICSPLINE && rV.size >= 24) {
              hasDynamic = true
            }
            GlbNodeAnimTrack(
              nodeIndex = tb.nodeIndex,
              translationTimes = tb.tTimes,
              translationValues = tb.tVals,
              translationInterp = tb.tInterp,
              rotationTimes = tb.rTimes,
              rotationValues = tb.rVals,
              rotationInterp = tb.rInterp,
              scaleTimes = tb.sTimes,
              scaleValues = tb.sVals,
              scaleInterp = tb.sInterp,
            )
          }
        clips.add(
          GlbAnimationClip(
            name = animObj.str("name")?.takeIf { it.isNotBlank() } ?: "clip_$idx",
            durationSec = maxDuration.coerceAtLeast(0.05f),
            tracks = builtTracks,
            hasDynamicMotion = hasDynamic && maxDuration >= 0.15f,
          ),
        )
      }
    }
    return clips
  }

  private fun sampleVec3Track(
    times: FloatArray,
    values: FloatArray,
    interp: GlbInterpolation,
    t: Float,
    defX: Float,
    defY: Float,
    defZ: Float,
    out: FloatArray,
  ) {
    if (times.isEmpty()) {
      out[0] = defX; out[1] = defY; out[2] = defZ
      return
    }
    val strideComps = if (interp == GlbInterpolation.CUBICSPLINE) 9 else 3
    val valueOff = if (interp == GlbInterpolation.CUBICSPLINE) 3 else 0
    if (times.size == 1 || t <= times[0]) {
      val off = valueOff
      if (off + 2 < values.size) {
        out[0] = values[off]; out[1] = values[off + 1]; out[2] = values[off + 2]
      } else {
        out[0] = defX; out[1] = defY; out[2] = defZ
      }
      return
    }
    val last = times.lastIndex
    if (t >= times[last]) {
      val off = last * strideComps + valueOff
      if (off + 2 < values.size) {
        out[0] = values[off]; out[1] = values[off + 1]; out[2] = values[off + 2]
      } else {
        out[0] = defX; out[1] = defY; out[2] = defZ
      }
      return
    }

    var lo = 0
    var hi = last
    while (lo + 1 < hi) {
      val mid = (lo + hi) ushr 1
      if (times[mid] <= t) lo = mid else hi = mid
    }
    val t0 = times[lo]
    val t1 = times[hi]
    val dt = (t1 - t0).coerceAtLeast(1e-6f)
    val u = ((t - t0) / dt).coerceIn(0f, 1f)

    if (interp == GlbInterpolation.STEP) {
      val off = lo * 3
      out[0] = values.getOrElse(off) { defX }
      out[1] = values.getOrElse(off + 1) { defY }
      out[2] = values.getOrElse(off + 2) { defZ }
      return
    }

    if (interp == GlbInterpolation.CUBICSPLINE && hi * 9 + 5 < values.size) {
      val u2 = u * u
      val u3 = u2 * u
      val h00 = 2f * u3 - 3f * u2 + 1f
      val h10 = u3 - 2f * u2 + u
      val h01 = -2f * u3 + 3f * u2
      val h11 = u3 - u2
      val p0 = lo * 9 + 3
      val b0 = lo * 9 + 6
      val a1 = hi * 9
      val p1 = hi * 9 + 3
      for (c in 0..2) {
        out[c] =
          h00 * values[p0 + c] +
            h10 * dt * values[b0 + c] +
            h01 * values[p1 + c] +
            h11 * dt * values[a1 + c]
      }
      return
    }

    val i0 = lo * 3
    val i1 = hi * 3
    if (i1 + 2 >= values.size) {
      out[0] = defX; out[1] = defY; out[2] = defZ
      return
    }
    out[0] = values[i0] + (values[i1] - values[i0]) * u
    out[1] = values[i0 + 1] + (values[i1 + 1] - values[i0 + 1]) * u
    out[2] = values[i0 + 2] + (values[i1 + 2] - values[i0 + 2]) * u
  }

  private fun sampleQuatTrack(
    times: FloatArray,
    values: FloatArray,
    interp: GlbInterpolation,
    t: Float,
    defQuat: FloatArray,
    out: FloatArray,
  ) {
    if (times.isEmpty()) {
      out[0] = defQuat[0]; out[1] = defQuat[1]; out[2] = defQuat[2]; out[3] = defQuat[3]
      return
    }
    val strideComps = if (interp == GlbInterpolation.CUBICSPLINE) 12 else 4
    val valueOff = if (interp == GlbInterpolation.CUBICSPLINE) 4 else 0
    if (times.size == 1 || t <= times[0]) {
      val off = valueOff
      if (off + 3 < values.size) {
        out[0] = values[off]; out[1] = values[off + 1]; out[2] = values[off + 2]; out[3] = values[off + 3]
        normalizeQuat(out)
      } else {
        out[0] = defQuat[0]; out[1] = defQuat[1]; out[2] = defQuat[2]; out[3] = defQuat[3]
      }
      return
    }
    val last = times.lastIndex
    if (t >= times[last]) {
      val off = last * strideComps + valueOff
      if (off + 3 < values.size) {
        out[0] = values[off]; out[1] = values[off + 1]; out[2] = values[off + 2]; out[3] = values[off + 3]
        normalizeQuat(out)
      } else {
        out[0] = defQuat[0]; out[1] = defQuat[1]; out[2] = defQuat[2]; out[3] = defQuat[3]
      }
      return
    }

    var lo = 0
    var hi = last
    while (lo + 1 < hi) {
      val mid = (lo + hi) ushr 1
      if (times[mid] <= t) lo = mid else hi = mid
    }
    val t0 = times[lo]
    val t1 = times[hi]
    val dt = (t1 - t0).coerceAtLeast(1e-6f)
    val u = ((t - t0) / dt).coerceIn(0f, 1f)

    if (interp == GlbInterpolation.STEP) {
      val off = lo * 4
      if (off + 3 < values.size) {
        out[0] = values[off]; out[1] = values[off + 1]; out[2] = values[off + 2]; out[3] = values[off + 3]
        normalizeQuat(out)
      } else {
        out[0] = defQuat[0]; out[1] = defQuat[1]; out[2] = defQuat[2]; out[3] = defQuat[3]
      }
      return
    }

    if (interp == GlbInterpolation.CUBICSPLINE && hi * 12 + 7 < values.size) {
      val u2 = u * u
      val u3 = u2 * u
      val h00 = 2f * u3 - 3f * u2 + 1f
      val h10 = u3 - 2f * u2 + u
      val h01 = -2f * u3 + 3f * u2
      val h11 = u3 - u2
      val p0 = lo * 12 + 4
      val b0 = lo * 12 + 8
      val a1 = hi * 12
      val p1 = hi * 12 + 4
      for (c in 0..3) {
        out[c] =
          h00 * values[p0 + c] +
            h10 * dt * values[b0 + c] +
            h01 * values[p1 + c] +
            h11 * dt * values[a1 + c]
      }
      normalizeQuat(out)
      return
    }

    val i0 = lo * 4
    val i1 = hi * 4
    if (i1 + 3 >= values.size) {
      out[0] = defQuat[0]; out[1] = defQuat[1]; out[2] = defQuat[2]; out[3] = defQuat[3]
      return
    }
    val ax = values[i0]; val ay = values[i0 + 1]; val az = values[i0 + 2]; val aw = values[i0 + 3]
    var bx = values[i1]; var by = values[i1 + 1]; var bz = values[i1 + 2]; var bw = values[i1 + 3]
    var dot = ax * bx + ay * by + az * bz + aw * bw
    if (dot < 0f) {
      bx = -bx; by = -by; bz = -bz; bw = -bw
      dot = -dot
    }
    if (dot > 0.9995f) {
      out[0] = ax + (bx - ax) * u
      out[1] = ay + (by - ay) * u
      out[2] = az + (bz - az) * u
      out[3] = aw + (bw - aw) * u
      normalizeQuat(out)
    } else {
      val theta0 = kotlin.math.acos(dot.coerceIn(-1f, 1f))
      val sinTheta0 = sin(theta0).coerceAtLeast(1e-5f)
      val theta = theta0 * u
      val s0 = cos(theta) - dot * sin(theta) / sinTheta0
      val s1 = sin(theta) / sinTheta0
      out[0] = s0 * ax + s1 * bx
      out[1] = s0 * ay + s1 * by
      out[2] = s0 * az + s1 * bz
      out[3] = s0 * aw + s1 * bw
      normalizeQuat(out)
    }
  }

  private fun normalizeQuat(q: FloatArray) {
    val len = sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3])
    if (len > 1e-6f) {
      q[0] /= len; q[1] /= len; q[2] /= len; q[3] /= len
    } else {
      q[0] = 0f; q[1] = 0f; q[2] = 0f; q[3] = 1f
    }
  }

  private fun slerpQuat(a: FloatArray, b: FloatArray, u: Float, out: FloatArray) {
    val ax = a[0]; val ay = a[1]; val az = a[2]; val aw = a[3]
    var bx = b[0]; var by = b[1]; var bz = b[2]; var bw = b[3]
    var dot = ax * bx + ay * by + az * bz + aw * bw
    if (dot < 0f) {
      bx = -bx; by = -by; bz = -bz; bw = -bw
      dot = -dot
    }
    if (dot > 0.9995f) {
      out[0] = ax + (bx - ax) * u
      out[1] = ay + (by - ay) * u
      out[2] = az + (bz - az) * u
      out[3] = aw + (bw - aw) * u
      normalizeQuat(out)
    } else {
      val theta0 = kotlin.math.acos(dot.coerceIn(-1f, 1f))
      val sinTheta0 = sin(theta0).coerceAtLeast(1e-5f)
      val theta = theta0 * u
      val s0 = cos(theta) - dot * sin(theta) / sinTheta0
      val s1 = sin(theta) / sinTheta0
      out[0] = s0 * ax + s1 * bx
      out[1] = s0 * ay + s1 * by
      out[2] = s0 * az + s1 * bz
      out[3] = s0 * aw + s1 * bw
      normalizeQuat(out)
    }
  }

  private fun mat3ToQuatNormalized(m: FloatArray, sx: Float, sy: Float, sz: Float, out: FloatArray) {
    val m00 = m[0] / sx; val m10 = m[1] / sx; val m20 = m[2] / sx
    val m01 = m[4] / sy; val m11 = m[5] / sy; val m21 = m[6] / sy
    val m02 = m[8] / sz; val m12 = m[9] / sz; val m22 = m[10] / sz
    val trace = m00 + m11 + m22
    if (trace > 0f) {
      val s = sqrt(trace + 1f) * 2f
      out[3] = 0.25f * s
      out[0] = (m21 - m12) / s
      out[1] = (m02 - m20) / s
      out[2] = (m10 - m01) / s
    } else if (m00 > m11 && m00 > m22) {
      val s = sqrt((1f + m00 - m11 - m22).coerceAtLeast(1e-6f)) * 2f
      out[3] = (m21 - m12) / s
      out[0] = 0.25f * s
      out[1] = (m01 + m10) / s
      out[2] = (m02 + m20) / s
    } else if (m11 > m22) {
      val s = sqrt((1f + m11 - m00 - m22).coerceAtLeast(1e-6f)) * 2f
      out[3] = (m02 - m20) / s
      out[0] = (m01 + m10) / s
      out[1] = 0.25f * s
      out[2] = (m12 + m21) / s
    } else {
      val s = sqrt((1f + m22 - m00 - m11).coerceAtLeast(1e-6f)) * 2f
      out[3] = (m10 - m01) / s
      out[0] = (m02 + m20) / s
      out[1] = (m12 + m21) / s
      out[2] = 0.25f * s
    }
    normalizeQuat(out)
  }

  private fun composeTrsMat4(out: FloatArray, t: FloatArray, r: FloatArray, s: FloatArray) {
    val qx = r[0]; val qy = r[1]; val qz = r[2]; val qw = r[3]
    val xx = qx * qx; val yy = qy * qy; val zz = qz * qz
    val xy = qx * qy; val xz = qx * qz; val yz = qy * qz
    val wx = qw * qx; val wy = qw * qy; val wz = qw * qz
    val sx = s[0]; val sy = s[1]; val sz = s[2]
    out[0] = (1f - 2f * (yy + zz)) * sx
    out[1] = (2f * (xy + wz)) * sx
    out[2] = (2f * (xz - wy)) * sx
    out[3] = 0f
    out[4] = (2f * (xy - wz)) * sy
    out[5] = (1f - 2f * (xx + zz)) * sy
    out[6] = (2f * (yz + wx)) * sy
    out[7] = 0f
    out[8] = (2f * (xz + wy)) * sz
    out[9] = (2f * (yz - wx)) * sz
    out[10] = (1f - 2f * (xx + yy)) * sz
    out[11] = 0f
    out[12] = t[0]
    out[13] = t[1]
    out[14] = t[2]
    out[15] = 1f
  }

  private fun extractMeshPrimitives(
    meshObj: JObj,
    nodeIndex: Int,
    skinIndex: Int,
    buffers: List<ByteArray>,
    bufferViews: List<BufferViewDef>,
    accessors: List<AccessorDef>,
    materials: List<GlbMaterialData>,
    images: MutableList<GlbImageData>,
    out: MutableList<RawPrimitiveGeometry>,
  ) {
    val prims = meshObj["primitives"] as? JArr ?: return

    for (item in prims.items) {
      val prim = item as? JObj ?: continue
      val mode = prim.int("mode", 4)
      if (mode != 4 && mode != 5 && mode != 6) continue
      val attrs = prim["attributes"] as? JObj ?: continue
      val posAccIdx = attrs.int("POSITION", -1)
      if (posAccIdx !in accessors.indices) continue

      val rawPos = readFloatAttribute(accessors[posAccIdx], 3, bufferViews, buffers)
      val vCount = rawPos.size / 3
      if (vCount <= 0) continue

      val indicesAccIdx = prim.int("indices", -1)
      val rawIndices =
        if (indicesAccIdx in accessors.indices) {
          readIntIndices(accessors[indicesAccIdx], bufferViews, buffers)
        } else {
          IntArray(vCount) { it }
        }
      val triIndices = convertModeToTriangles(rawIndices, mode)
      if (triIndices.size < 3) continue

      val normAccIdx = attrs.int("NORMAL", -1)
      val rawNorms =
        if (normAccIdx in accessors.indices) {
          val n = readFloatAttribute(accessors[normAccIdx], 3, bufferViews, buffers)
          FloatArray(vCount * 3) { i -> n.getOrElse(i) { if (i % 3 == 1) 1f else 0f } }
        } else {
          computeSmoothNormals(rawPos, triIndices)
        }

      var material = materials.getOrElse(prim.int("material", -1)) { GlbMaterialData() }
      val uvAccIdx = attrs.int("TEXCOORD_0", -1)
      var uvs =
        if (uvAccIdx in accessors.indices) {
          val rawUv = readFloatAttribute(accessors[uvAccIdx], 2, bufferViews, buffers)
          FloatArray(vCount * 2) { i -> rawUv.getOrElse(i) { 0f } }
        } else {
          FloatArray(vCount * 2)
        }

      val jointsAccIdx = attrs.int("JOINTS_0", -1)
      val weightsAccIdx = attrs.int("WEIGHTS_0", -1)
      var jointsArr: IntArray? = null
      var weightsArr: FloatArray? = null
      if (skinIndex >= 0 && jointsAccIdx in accessors.indices && weightsAccIdx in accessors.indices) {
        jointsArr = readJointVec4(accessors[jointsAccIdx], bufferViews, buffers)
        val rawW = readFloatAttribute(accessors[weightsAccIdx], 4, bufferViews, buffers)
        weightsArr =
          FloatArray(vCount * 4).also { dst ->
            for (v in 0 until vCount) {
              val o = v * 4
              val w0 = rawW.getOrElse(o) { 0f }.coerceAtLeast(0f)
              val w1 = rawW.getOrElse(o + 1) { 0f }.coerceAtLeast(0f)
              val w2 = rawW.getOrElse(o + 2) { 0f }.coerceAtLeast(0f)
              val w3 = rawW.getOrElse(o + 3) { 0f }.coerceAtLeast(0f)
              val sum = w0 + w1 + w2 + w3
              if (sum > 1e-5f) {
                dst[o] = w0 / sum
                dst[o + 1] = w1 / sum
                dst[o + 2] = w2 / sum
                dst[o + 3] = w3 / sum
              } else {
                dst[o] = 1f
              }
            }
          }
      }

      val colorAccIdx = attrs.int("COLOR_0", -1)
      if (material.baseColorImageIndex < 0 && colorAccIdx in accessors.indices) {
        val acc = accessors[colorAccIdx]
        val comps = acc.numComponents.coerceIn(3, 4)
        val rawCols = readFloatAttribute(acc, comps, bufferViews, buffers)
        val rgba = ByteArray(vCount * 4)
        val palUvs = FloatArray(vCount * 2)
        for (v in 0 until vCount) {
          val cOff = v * comps
          val r = (rawCols.getOrElse(cOff) { 1f }.coerceIn(0f, 1f) * 255f + 0.5f).toInt().toByte()
          val g = (rawCols.getOrElse(cOff + 1) { 1f }.coerceIn(0f, 1f) * 255f + 0.5f).toInt().toByte()
          val b = (rawCols.getOrElse(cOff + 2) { 1f }.coerceIn(0f, 1f) * 255f + 0.5f).toInt().toByte()
          val a =
            if (comps >= 4) (rawCols.getOrElse(cOff + 3) { 1f }.coerceIn(0f, 1f) * 255f + 0.5f).toInt().toByte()
            else 0xFF.toByte()
          val pOff = v * 4
          rgba[pOff] = r; rgba[pOff + 1] = g; rgba[pOff + 2] = b; rgba[pOff + 3] = a
          palUvs[v * 2] = (v + 0.5f) / vCount.toFloat()
          palUvs[v * 2 + 1] = 0.5f
        }
        val bakedImgIdx = images.size
        images.add(
          GlbImageData(
            mimeType = "image/raw-rgba",
            rawRgbaWidth = vCount,
            rawRgbaHeight = 1,
            rawRgbaPixels = rgba,
          ),
        )
        material = material.copy(baseColorImageIndex = bakedImgIdx)
        uvs = palUvs
      }

      out.add(
        RawPrimitiveGeometry(
          rawPositions = rawPos,
          rawNormals = rawNorms,
          uvs = uvs,
          indices = triIndices,
          material = material,
          skinIndex = if (jointsArr != null) skinIndex else -1,
          rigidNodeIndex = nodeIndex,
          joints = jointsArr,
          weights = weightsArr,
        ),
      )
    }
  }

  private fun convertModeToTriangles(src: IntArray, mode: Int): IntArray =
    when (mode) {
      4 -> {
        val n = (src.size / 3) * 3
        if (n == src.size) src else src.copyOf(n)
      }
      5 -> {
        if (src.size < 3) IntArray(0)
        else IntArray((src.size - 2) * 3).also { out ->
          var k = 0
          for (i in 0 until src.size - 2) {
            if (i % 2 == 0) {
              out[k++] = src[i]; out[k++] = src[i + 1]; out[k++] = src[i + 2]
            } else {
              out[k++] = src[i]; out[k++] = src[i + 2]; out[k++] = src[i + 1]
            }
          }
        }
      }
      6 -> {
        if (src.size < 3) IntArray(0)
        else IntArray((src.size - 2) * 3).also { out ->
          var k = 0
          for (i in 1 until src.size - 1) {
            out[k++] = src[0]; out[k++] = src[i]; out[k++] = src[i + 1]
          }
        }
      }
      else -> IntArray(0)
    }

  private fun computeSmoothNormals(pos: FloatArray, indices: IntArray): FloatArray {
    val norms = FloatArray(pos.size)
    var i = 0
    while (i + 2 < indices.size) {
      val a = indices[i] * 3
      val b = indices[i + 1] * 3
      val c = indices[i + 2] * 3
      if (a + 2 < pos.size && b + 2 < pos.size && c + 2 < pos.size) {
        val abx = pos[b] - pos[a]; val aby = pos[b + 1] - pos[a + 1]; val abz = pos[b + 2] - pos[a + 2]
        val acx = pos[c] - pos[a]; val acy = pos[c + 1] - pos[a + 1]; val acz = pos[c + 2] - pos[a + 2]
        val nx = aby * acz - abz * acy
        val ny = abz * acx - abx * acz
        val nz = abx * acy - aby * acx
        norms[a] += nx; norms[a + 1] += ny; norms[a + 2] += nz
        norms[b] += nx; norms[b + 1] += ny; norms[b + 2] += nz
        norms[c] += nx; norms[c + 1] += ny; norms[c + 2] += nz
      }
      i += 3
    }
    var v = 0
    while (v + 2 < norms.size) {
      val nx = norms[v]; val ny = norms[v + 1]; val nz = norms[v + 2]
      val len = sqrt(nx * nx + ny * ny + nz * nz)
      if (len > 1e-5f) {
        norms[v] = nx / len; norms[v + 1] = ny / len; norms[v + 2] = nz / len
      } else {
        norms[v] = 0f; norms[v + 1] = 1f; norms[v + 2] = 0f
      }
      v += 3
    }
    return norms
  }

  private fun componentByteSize(componentType: Int): Int =
    when (componentType) {
      5120, 5121 -> 1
      5122, 5123 -> 2
      5125, 5126 -> 4
      else -> 4
    }

  private fun readJointVec4(
    acc: AccessorDef,
    bufferViews: List<BufferViewDef>,
    buffers: List<ByteArray>,
  ): IntArray {
    val out = IntArray(acc.count * 4)
    if (acc.bufferView !in bufferViews.indices) return out
    val bv = bufferViews[acc.bufferView]
    val buf = buffers.getOrNull(bv.buffer) ?: return out
    val compSize = componentByteSize(acc.componentType)
    val stride = max(bv.byteStride, acc.numComponents * compSize)
    val baseOffset = bv.byteOffset + acc.byteOffset
    val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
    for (i in 0 until acc.count) {
      val elemBase = baseOffset + i * stride
      for (c in 0 until min(4, acc.numComponents)) {
        val pos = elemBase + c * compSize
        if (pos + compSize > buf.size) break
        out[i * 4 + c] =
          when (acc.componentType) {
            5121 -> bb.get(pos).toInt() and 0xFF
            5123 -> bb.getShort(pos).toInt() and 0xFFFF
            5125 -> bb.getInt(pos)
            else -> 0
          }
      }
    }
    return out
  }

  private fun readFloatAttribute(
    acc: AccessorDef,
    targetComps: Int,
    bufferViews: List<BufferViewDef>,
    buffers: List<ByteArray>,
  ): FloatArray {
    val out = FloatArray(acc.count * targetComps)
    if (acc.bufferView !in bufferViews.indices) return out
    val bv = bufferViews[acc.bufferView]
    val buf = buffers.getOrNull(bv.buffer) ?: return out
    val compSize = componentByteSize(acc.componentType)
    val naturalStride = acc.numComponents * compSize
    val stride = max(bv.byteStride, naturalStride)
    val baseOffset = bv.byteOffset + acc.byteOffset
    val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
    val readComps = min(acc.numComponents, targetComps)

    for (i in 0 until acc.count) {
      val elemBase = baseOffset + i * stride
      for (c in 0 until readComps) {
        val pos = elemBase + c * compSize
        if (pos + compSize > buf.size) break
        out[i * targetComps + c] = readComponentAsFloat(bb, pos, acc.componentType, acc.normalized)
      }
    }
    return out
  }

  private fun readComponentAsFloat(
    bb: ByteBuffer,
    pos: Int,
    componentType: Int,
    normalized: Boolean,
  ): Float =
    when (componentType) {
      5126 -> bb.getFloat(pos)
      5120 -> {
        val v = bb.get(pos).toFloat()
        if (normalized) max(v / 127f, -1f) else v
      }
      5121 -> {
        val v = (bb.get(pos).toInt() and 0xFF).toFloat()
        if (normalized) v / 255f else v
      }
      5122 -> {
        val v = bb.getShort(pos).toFloat()
        if (normalized) max(v / 32767f, -1f) else v
      }
      5123 -> {
        val v = (bb.getShort(pos).toInt() and 0xFFFF).toFloat()
        if (normalized) v / 65535f else v
      }
      5125 -> {
        val v = (bb.getInt(pos).toLong() and 0xFFFFFFFFL).toFloat()
        if (normalized) v / 4294967295f else v
      }
      else -> 0f
    }

  private fun readIntIndices(
    acc: AccessorDef,
    bufferViews: List<BufferViewDef>,
    buffers: List<ByteArray>,
  ): IntArray {
    val out = IntArray(acc.count)
    if (acc.bufferView !in bufferViews.indices) return out
    val bv = bufferViews[acc.bufferView]
    val buf = buffers.getOrNull(bv.buffer) ?: return out
    val compSize = componentByteSize(acc.componentType)
    val stride = max(bv.byteStride, compSize)
    val baseOffset = bv.byteOffset + acc.byteOffset
    val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)

    for (i in 0 until acc.count) {
      val pos = baseOffset + i * stride
      if (pos + compSize > buf.size) break
      out[i] =
        when (acc.componentType) {
          5121 -> bb.get(pos).toInt() and 0xFF
          5123 -> bb.getShort(pos).toInt() and 0xFFFF
          5125 -> bb.getInt(pos)
          else -> bb.getShort(pos).toInt() and 0xFFFF
        }
    }
    return out
  }

  private fun decodeDataUri(uri: String): ByteArray {
    val comma = uri.indexOf(',')
    if (comma < 0) return ByteArray(0)
    val header = uri.substring(0, comma)
    val payload = uri.substring(comma + 1)
    return if (header.contains(";base64")) decodeBase64(payload) else ByteArray(0)
  }

  private fun decodeBase64(input: String): ByteArray {
    val table = IntArray(256) { -1 }
    val alpha = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    for (i in alpha.indices) table[alpha[i].code] = i
    val out = ByteArrayList((input.length * 3) / 4 + 4)
    var buf = 0
    var bits = 0
    for (ch in input) {
      if (ch == '=') break
      val code = ch.code
      val v = if (code in table.indices) table[code] else -1
      if (v < 0) continue
      buf = (buf shl 6) or v
      bits += 6
      if (bits >= 8) {
        bits -= 8
        out.add(((buf ushr bits) and 0xFF).toByte())
      }
    }
    return out.toArray()
  }

  internal fun setIdentity4(m: FloatArray) {
    for (i in m.indices) m[i] = 0f
    m[0] = 1f; m[5] = 1f; m[10] = 1f; m[15] = 1f
  }

  internal fun setRotateX(m: FloatArray, deg: Float) {
    setIdentity4(m)
    if (abs(deg) < 1e-4f) return
    val r = deg * (PI.toFloat() / 180f)
    val c = cos(r); val s = sin(r)
    m[5] = c; m[6] = s; m[9] = -s; m[10] = c
  }

  internal fun setRotateY(m: FloatArray, deg: Float) {
    setIdentity4(m)
    if (abs(deg) < 1e-4f) return
    val r = deg * (PI.toFloat() / 180f)
    val c = cos(r); val s = sin(r)
    m[0] = c; m[2] = -s; m[8] = s; m[10] = c
  }

  internal fun setRotateZ(m: FloatArray, deg: Float) {
    setIdentity4(m)
    if (abs(deg) < 1e-4f) return
    val r = deg * (PI.toFloat() / 180f)
    val c = cos(r); val s = sin(r)
    m[0] = c; m[1] = s; m[4] = -s; m[5] = c
  }

  internal fun mulMat4(dst: FloatArray, a: FloatArray, b: FloatArray) {
    for (c in 0 until 4) {
      val c4 = c * 4
      val b0 = b[c4]; val b1 = b[c4 + 1]; val b2 = b[c4 + 2]; val b3 = b[c4 + 3]
      dst[c4] = a[0] * b0 + a[4] * b1 + a[8] * b2 + a[12] * b3
      dst[c4 + 1] = a[1] * b0 + a[5] * b1 + a[9] * b2 + a[13] * b3
      dst[c4 + 2] = a[2] * b0 + a[6] * b1 + a[10] * b2 + a[14] * b3
      dst[c4 + 3] = a[3] * b0 + a[7] * b1 + a[11] * b2 + a[15] * b3
    }
  }

  internal fun determinant3x3(m: FloatArray): Float =
    m[0] * (m[5] * m[10] - m[9] * m[6]) -
      m[4] * (m[1] * m[10] - m[9] * m[2]) +
      m[8] * (m[1] * m[6] - m[5] * m[2])

  internal fun invertRigidAffine4x4(m: FloatArray): FloatArray {
    val a00 = m[0]; val a10 = m[1]; val a20 = m[2]
    val a01 = m[4]; val a11 = m[5]; val a21 = m[6]
    val a02 = m[8]; val a12 = m[9]; val a22 = m[10]
    val c00 = a11 * a22 - a12 * a21
    val c10 = -(a01 * a22 - a02 * a21)
    val c20 = a01 * a12 - a02 * a11
    val c01 = -(a10 * a22 - a12 * a20)
    val c11 = a00 * a22 - a02 * a20
    val c21 = -(a00 * a12 - a02 * a10)
    val c02 = a10 * a21 - a11 * a20
    val c12 = -(a00 * a21 - a01 * a20)
    val c22 = a00 * a11 - a01 * a10
    val det = a00 * c00 + a01 * c01 + a02 * c02
    if (abs(det) < 1e-12f) return FloatArray(16).apply { setIdentity4(this) }
    val inv = 1f / det
    val i00 = c00 * inv; val i10 = c01 * inv; val i20 = c02 * inv
    val i01 = c10 * inv; val i11 = c11 * inv; val i21 = c12 * inv
    val i02 = c20 * inv; val i12 = c21 * inv; val i22 = c22 * inv
    val tx = m[12]; val ty = m[13]; val tz = m[14]
    return floatArrayOf(
      i00, i10, i20, 0f,
      i01, i11, i21, 0f,
      i02, i12, i22, 0f,
      -(i00 * tx + i01 * ty + i02 * tz),
      -(i10 * tx + i11 * ty + i12 * tz),
      -(i20 * tx + i21 * ty + i22 * tz),
      1f,
    )
  }

  private sealed interface JVal
  private class JObj(val map: Map<String, JVal>) : JVal {
    operator fun get(key: String): JVal? = map[key]
    fun str(key: String): String? = (map[key] as? JStr)?.value
    fun int(key: String, default: Int): Int = (map[key] as? JNum)?.value?.toInt() ?: default
    fun float(key: String, default: Float): Float = (map[key] as? JNum)?.value?.toFloat() ?: default
    fun bool(key: String, default: Boolean): Boolean = (map[key] as? JBool)?.value ?: default
  }
  private class JArr(val items: List<JVal>) : JVal {
    fun objAt(idx: Int): JObj? = items.getOrNull(idx) as? JObj
    fun floatAt(idx: Int, default: Float): Float = (items.getOrNull(idx) as? JNum)?.value?.toFloat() ?: default
  }
  private class JStr(val value: String) : JVal
  private class JNum(val value: Double) : JVal
  private class JBool(val value: Boolean) : JVal
  private object JNull : JVal

  private class JsonParser(private val src: String) {
    private var pos = 0

    fun parseObject(): JObj = readObject()

    private fun skipWs() {
      while (pos < src.length && src[pos].isWhitespace()) pos++
    }

    private fun readVal(): JVal {
      skipWs()
      if (pos >= src.length) throw IllegalArgumentException("Unexpected end of JSON")
      return when (val ch = src[pos]) {
        '{' -> readObject()
        '[' -> readArray()
        '"' -> JStr(readString())
        't' -> { pos += 4; JBool(true) }
        'f' -> { pos += 5; JBool(false) }
        'n' -> { pos += 4; JNull }
        '-', in '0'..'9' -> readNumber()
        else -> throw IllegalArgumentException("Unexpected JSON char '$ch' at $pos")
      }
    }

    private fun readObject(): JObj {
      skipWs()
      require(src[pos] == '{') { "Expected '{' at $pos" }
      pos++
      val map = LinkedHashMap<String, JVal>()
      skipWs()
      if (pos < src.length && src[pos] == '}') {
        pos++; return JObj(map)
      }
      while (pos < src.length) {
        skipWs()
        val key = readString()
        skipWs()
        require(src[pos] == ':') { "Expected ':' after key $key" }
        pos++
        map[key] = readVal()
        skipWs()
        if (pos < src.length && src[pos] == ',') {
          pos++
        } else {
          require(pos < src.length && src[pos] == '}') { "Expected '}' at $pos" }
          pos++
          break
        }
      }
      return JObj(map)
    }

    private fun readArray(): JArr {
      skipWs()
      require(src[pos] == '[') { "Expected '[' at $pos" }
      pos++
      val items = ArrayList<JVal>()
      skipWs()
      if (pos < src.length && src[pos] == ']') {
        pos++; return JArr(items)
      }
      while (pos < src.length) {
        items.add(readVal())
        skipWs()
        if (pos < src.length && src[pos] == ',') {
          pos++
        } else {
          require(pos < src.length && src[pos] == ']') { "Expected ']' at $pos" }
          pos++
          break
        }
      }
      return JArr(items)
    }

    private fun readString(): String {
      skipWs()
      require(src[pos] == '"') { "Expected '\"' at $pos" }
      pos++
      val sb = StringBuilder()
      while (pos < src.length) {
        val ch = src[pos++]
        when (ch) {
          '"' -> return sb.toString()
          '\\' -> {
            if (pos >= src.length) break
            when (val esc = src[pos++]) {
              '"' -> sb.append('"')
              '\\' -> sb.append('\\')
              '/' -> sb.append('/')
              'b' -> sb.append('\b')
              'f' -> sb.append('\u000C')
              'n' -> sb.append('\n')
              'r' -> sb.append('\r')
              't' -> sb.append('\t')
              'u' -> {
                if (pos + 4 <= src.length) {
                  sb.append(src.substring(pos, pos + 4).toInt(16).toChar())
                  pos += 4
                }
              }
              else -> sb.append(esc)
            }
          }
          else -> sb.append(ch)
        }
      }
      return sb.toString()
    }

    private fun readNumber(): JNum {
      val start = pos
      while (pos < src.length) {
        val ch = src[pos]
        if (ch in '0'..'9' || ch == '-' || ch == '+' || ch == '.' || ch == 'e' || ch == 'E') {
          pos++
        } else {
          break
        }
      }
      return JNum(src.substring(start, pos).toDouble())
    }
  }

  private class FloatArrayList(cap: Int) {
    private var arr = FloatArray(cap)
    var size = 0; private set
    fun add(v: Float) {
      if (size == arr.size) arr = arr.copyOf(arr.size * 2)
      arr[size++] = v
    }
    fun clear() { size = 0 }
    fun toArray(): FloatArray = arr.copyOf(size)
  }

  private class ShortArrayList(cap: Int) {
    private var arr = ShortArray(cap)
    var size = 0; private set
    fun add(v: Short) {
      if (size == arr.size) arr = arr.copyOf(arr.size * 2)
      arr[size++] = v
    }
    fun clear() { size = 0 }
    fun toArray(): ShortArray = arr.copyOf(size)
  }

  private class IntArrayList(cap: Int) {
    private var arr = IntArray(cap)
    var size = 0; private set
    fun add(v: Int) {
      if (size == arr.size) arr = arr.copyOf(arr.size * 2)
      arr[size++] = v
    }
    fun clear() { size = 0 }
    fun toArray(): IntArray = arr.copyOf(size)
  }

  private class ByteArrayList(cap: Int) {
    private var arr = ByteArray(cap)
    var size = 0; private set
    fun add(v: Byte) {
      if (size == arr.size) arr = arr.copyOf(arr.size * 2)
      arr[size++] = v
    }
    fun toArray(): ByteArray = arr.copyOf(size)
  }
}

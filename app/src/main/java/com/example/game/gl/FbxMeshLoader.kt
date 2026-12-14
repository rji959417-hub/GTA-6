package com.example.game.gl

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.Inflater
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin Binary FBX skinned character mesh loader.
 * Parses FBX binary v7.1–v7.7 (32-bit and 64-bit node headers) containing geometry, materials,
 * Mixamo/humanoid LimbNode hierarchies, Skin/Cluster weights + Transform/TransformLink matrices,
 * partitions the surface armor into [GlbOutfitSlot] parts so all game clothes/hair/pants outfits
 * can be worn identically by the FBX character, and returns a [ParsedGlbModel] compatible with
 * [GlbGpuModel] and [GlbLoader.PoseWorkspace].
 */
object FbxMeshLoader {
  private const val FBX_HEADER_PREFIX = "Kaydara FBX Binary"

  fun isFbxBytes(bytes: ByteArray): Boolean {
    if (bytes.size < 27) return false
    val head = String(bytes, 0, min(bytes.size, 18), Charsets.US_ASCII)
    return head == FBX_HEADER_PREFIX
  }

  fun parseFbxSkinnedModel(
    fbxBytes: ByteArray,
    targetHeightMeters: Float = 1.52f,
  ): ParsedGlbModel {
    require(fbxBytes.size >= 32) { "FBX file too small (${fbxBytes.size} bytes)" }
    val headerStr = String(fbxBytes, 0, min(fbxBytes.size, 20), Charsets.US_ASCII)
    require(headerStr.startsWith(FBX_HEADER_PREFIX)) { "Invalid FBX binary header" }

    val bb = ByteBuffer.wrap(fbxBytes).order(ByteOrder.LITTLE_ENDIAN)
    val version = bb.getInt(23)
    val is64Bit = version >= 7500
    val sentinelLen = if (is64Bit) 25 else 13

    var pos = 27
    val topNodes = ArrayList<FbxNode>()
    while (pos + sentinelLen <= fbxBytes.size) {
      val node = readNode(fbxBytes, bb, pos, is64Bit) ?: break
      topNodes.add(node.node)
      pos = node.nextPos
      if (pos >= fbxBytes.size) break
    }

    val objectsNode = topNodes.firstOrNull { it.name == "Objects" }
      ?: throw IllegalArgumentException("FBX missing Objects node")
    val connectionsNode = topNodes.firstOrNull { it.name == "Connections" }

    // 1. Collect LimbNodes & Mesh Models
    val modelsById = LinkedHashMap<Long, FbxModelNode>()
    val limbNodeIds = ArrayList<Long>()
    val geomsById = LinkedHashMap<Long, FbxGeomData>()
    val matsById = LinkedHashMap<Long, GlbMaterialData>()
    val skinsById = LinkedHashMap<Long, FbxSkinData>()
    val clustersById = LinkedHashMap<Long, FbxClusterData>()

    for (child in objectsNode.children) {
      val objId = (child.props.getOrNull(0) as? Number)?.toLong() ?: continue
      val rawName = (child.props.getOrNull(1) as? String).orEmpty()
      val cleanName = rawName.substringBefore('\u0000')
      val subType = (child.props.getOrNull(2) as? String).orEmpty()

      when (child.name) {
        "Model" -> {
          val modelNode = FbxModelNode(id = objId, name = cleanName, subType = subType)
          val props70 = child.children.firstOrNull { it.name == "Properties70" }
          if (props70 != null) {
            for (p in props70.children) {
              if (p.name != "P" || p.props.size < 7) continue
              val pName = p.props.getOrNull(0) as? String ?: continue
              val x = (p.props.getOrNull(4) as? Number)?.toFloat() ?: 0f
              val y = (p.props.getOrNull(5) as? Number)?.toFloat() ?: 0f
              val z = (p.props.getOrNull(6) as? Number)?.toFloat() ?: 0f
              when (pName) {
                "Lcl Translation" -> {
                  modelNode.lclT[0] = x; modelNode.lclT[1] = y; modelNode.lclT[2] = z
                }
                "PreRotation" -> {
                  modelNode.preRotDeg[0] = x; modelNode.preRotDeg[1] = y; modelNode.preRotDeg[2] = z
                }
                "Lcl Rotation" -> {
                  modelNode.lclRotDeg[0] = x; modelNode.lclRotDeg[1] = y; modelNode.lclRotDeg[2] = z
                }
                "Lcl Scaling" -> {
                  modelNode.lclS[0] = x; modelNode.lclS[1] = y; modelNode.lclS[2] = z
                }
              }
            }
          }
          modelsById[objId] = modelNode
          if (subType == "LimbNode") {
            limbNodeIds.add(objId)
          }
        }
        "Geometry" -> {
          parseGeometryNode(objId, cleanName, child)?.let { geomsById[objId] = it }
        }
        "Material" -> {
          matsById[objId] = parseMaterialNode(child)
        }
        "Deformer" -> {
          if (subType == "Skin") {
            skinsById[objId] = FbxSkinData(id = objId)
          } else if (subType == "Cluster") {
            parseClusterNode(objId, child)?.let { clustersById[objId] = it }
          }
        }
      }
    }

    require(geomsById.isNotEmpty()) { "FBX contained zero geometry meshes" }

    // 2. Parse Connections (OO child -> parent)
    val childToParent = HashMap<Long, Long>()
    val modelChildren = HashMap<Long, MutableList<Long>>()
    val geomToModel = HashMap<Long, Long>()
    val matToModel = HashMap<Long, MutableList<Long>>()
    val skinToGeom = HashMap<Long, Long>()
    val clustersForSkin = HashMap<Long, MutableList<Long>>()
    val boneForCluster = HashMap<Long, Long>()

    if (connectionsNode != null) {
      for (c in connectionsNode.children) {
        if (c.name != "C" || c.props.size < 3) continue
        val kind = c.props.getOrNull(0) as? String ?: continue
        if (kind != "OO") continue
        val childId = (c.props.getOrNull(1) as? Number)?.toLong() ?: continue
        val parentId = (c.props.getOrNull(2) as? Number)?.toLong() ?: continue
        when {
          childId in modelsById && parentId in modelsById -> {
            childToParent[childId] = parentId
            modelChildren.getOrPut(parentId) { ArrayList() }.add(childId)
          }
          childId in geomsById && parentId in modelsById -> {
            geomToModel[childId] = parentId
          }
          childId in matsById && parentId in modelsById -> {
            matToModel.getOrPut(parentId) { ArrayList() }.add(childId)
          }
          childId in skinsById && parentId in geomsById -> {
            skinToGeom[childId] = parentId
          }
          childId in clustersById && parentId in skinsById -> {
            clustersForSkin.getOrPut(parentId) { ArrayList() }.add(childId)
          }
          childId in modelsById && parentId in clustersById -> {
            boneForCluster[parentId] = childId
          }
        }
      }
    }

    // 3. Build Bone Node Graph (only LimbNode skeleton nodes in DFS order)
    val boneIdToNodeIdx = LinkedHashMap<Long, Int>(limbNodeIds.size)
    val orderedBoneIds = ArrayList<Long>(limbNodeIds.size)
    val limbSet = limbNodeIds.toHashSet()
    val boneRoots = limbNodeIds.filter { id -> childToParent[id] !in limbSet }
    val visitedBones = HashSet<Long>(limbNodeIds.size)

    fun visitBoneDfs(id: Long) {
      if (!visitedBones.add(id) || id !in limbSet) return
      boneIdToNodeIdx[id] = orderedBoneIds.size
      orderedBoneIds.add(id)
      val children = modelChildren[id] ?: return
      for (ch in children) {
        if (ch in limbSet) visitBoneDfs(ch)
      }
    }
    for (r in boneRoots) visitBoneDfs(r)
    for (id in limbNodeIds) visitBoneDfs(id)

    val nodeCount = orderedBoneIds.size
    val nodeNames = Array(nodeCount) { idx -> modelsById[orderedBoneIds[idx]]!!.name }
    val parentIdx = IntArray(nodeCount) { idx ->
      val pid = childToParent[orderedBoneIds[idx]]
      if (pid != null) boneIdToNodeIdx[pid] ?: -1 else -1
    }

    // Collect authoritative bindWorld (TransformLink) per bone from Clusters
    val bindWorldByBoneId = HashMap<Long, FloatArray>(nodeCount * 2)
    for ((clusterId, cluster) in clustersById) {
      val boneId = boneForCluster[clusterId] ?: continue
      if (cluster.transformLink != null && boneId !in bindWorldByBoneId) {
        bindWorldByBoneId[boneId] = cluster.transformLink
      }
    }

    val localMats = Array(nodeCount) { FloatArray(16).apply { GlbLoader.setIdentity4(this) } }
    val bindWorlds = Array(nodeCount) { FloatArray(16).apply { GlbLoader.setIdentity4(this) } }
    val nodeBindT = Array(nodeCount) { FloatArray(3) }
    val nodeBindR = Array(nodeCount) { floatArrayOf(0f, 0f, 0f, 1f) }
    val nodeBindS = Array(nodeCount) { floatArrayOf(1f, 1f, 1f) }

    for (idx in 0 until nodeCount) {
      val bId = orderedBoneIds[idx]
      val mNode = modelsById[bId]!!
      val pI = parentIdx[idx]
      val worldFromCluster = bindWorldByBoneId[bId]
      val localFallback = composeFbxModelLocalMat(mNode)
      if (worldFromCluster != null) {
        System.arraycopy(worldFromCluster, 0, bindWorlds[idx], 0, 16)
        if (pI in 0 until nodeCount) {
          val pInv = GlbLoader.invertRigidAffine4x4(bindWorlds[pI])
          GlbLoader.mulMat4(localMats[idx], pInv, bindWorlds[idx])
        } else {
          System.arraycopy(bindWorlds[idx], 0, localMats[idx], 0, 16)
        }
      } else {
        System.arraycopy(localFallback, 0, localMats[idx], 0, 16)
        if (pI in 0 until nodeCount) {
          GlbLoader.mulMat4(bindWorlds[idx], bindWorlds[pI], localMats[idx])
        } else {
          System.arraycopy(localMats[idx], 0, bindWorlds[idx], 0, 16)
        }
      }
      nodeBindT[idx][0] = localMats[idx][12]
      nodeBindT[idx][1] = localMats[idx][13]
      nodeBindT[idx][2] = localMats[idx][14]
      val rotQuat = mat3ToQuat(localMats[idx])
      nodeBindR[idx][0] = rotQuat[0]
      nodeBindR[idx][1] = rotQuat[1]
      nodeBindR[idx][2] = rotQuat[2]
      nodeBindR[idx][3] = rotQuat[3]
    }

    // 4. Measure raw vertex bounds across all geometries for normalization (+Y up, grounded at y=0, height=1.76m)
    var rMinX = Float.POSITIVE_INFINITY
    var rMaxX = Float.NEGATIVE_INFINITY
    var rMinY = Float.POSITIVE_INFINITY
    var rMaxY = Float.NEGATIVE_INFINITY
    var rMinZ = Float.POSITIVE_INFINITY
    var rMaxZ = Float.NEGATIVE_INFINITY

    for (geom in geomsById.values) {
      val verts = geom.vertices
      var i = 0
      while (i + 2 < verts.size) {
        val x = verts[i].toFloat()
        val y = verts[i + 1].toFloat()
        val z = verts[i + 2].toFloat()
        if (x < rMinX) rMinX = x
        if (x > rMaxX) rMaxX = x
        if (y < rMinY) rMinY = y
        if (y > rMaxY) rMaxY = y
        if (z < rMinZ) rMinZ = z
        if (z > rMaxZ) rMaxZ = z
        i += 3
      }
    }
    val rawBounds = GlbBounds(rMinX, rMaxX, rMinY, rMaxY, rMinZ, rMaxZ)

    val rawHeight = max(rMaxY - rMinY, 0.001f)
    val scale = targetHeightMeters.coerceIn(0.25f, 4.0f) / rawHeight
    val centerX = (rMinX + rMaxX) * 0.5f
    val centerZ = (rMinZ + rMaxZ) * 0.5f
    val groundY = rMinY

    // Detect if face looks toward -Z instead of +Z using HeadTop_End/Foot/Shoulder positions
    val baseRig = GlbLoader.detectHumanRig(nodeNames)
    val preRotMat = FloatArray(16).apply { GlbLoader.setIdentity4(this) }
    var rotated180Y = false
    if (baseRig.leftArm in 0 until nodeCount && baseRig.rightArm in 0 until nodeCount) {
      // Standard Mixamo T-pose has LeftArm at +X (world left when facing +Z) and RightArm at -X.
      val lx = bindWorlds[baseRig.leftArm][12]
      val rx = bindWorlds[baseRig.rightArm][12]
      if (lx < rx - 1f) {
        rotated180Y = true
        GlbLoader.setRotateY(preRotMat, 180f)
      }
    }

    val normMatrix = FloatArray(16)
    val transScaleMat = floatArrayOf(
      scale, 0f, 0f, 0f,
      0f, scale, 0f, 0f,
      0f, 0f, scale, 0f,
      -centerX * scale, -groundY * scale, -centerZ * scale, 1f,
    )
    GlbLoader.mulMat4(normMatrix, transScaleMat, preRotMat)

    val normNodes =
      List(nodeCount) { idx ->
        val bindNorm = FloatArray(16)
        GlbLoader.mulMat4(bindNorm, normMatrix, bindWorlds[idx])
        val bindNormInv = GlbLoader.invertRigidAffine4x4(bindNorm)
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
          bindT = nodeBindT[idx],
          bindR = nodeBindR[idx],
          bindS = nodeBindS[idx],
        )
      }

    // Measure T-pose / A-pose arm splay angle relative to vertical downward (0, -1, 0)
    // so Mixamo T-pose characters lower arms naturally to battle-royale stance in PoseWorkspace.
    var measuredArmAdductDeg = 0f
    if (baseRig.leftArm in 0 until nodeCount && baseRig.leftForearm in 0 until nodeCount) {
      val sh = normNodes[baseRig.leftArm]
      val el = normNodes[baseRig.leftForearm]
      val dx = el.bindPosX - sh.bindPosX
      val dy = el.bindPosY - sh.bindPosY
      val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-4f)
      val downDot = (-dy / len).coerceIn(-1f, 1f)
      val splayDeg = acos(downDot) * (180f / PI.toFloat())
      measuredArmAdductDeg = (splayDeg - 13f).coerceIn(0f, 75f)
    }
    val rig = baseRig.copy(armAdductDeg = measuredArmAdductDeg)

    // 5. Build GlbSkinDefs + per-vertex skin weights & split surfaces into outfit slots
    val skins = ArrayList<GlbSkinDef>()
    val finalParts = ArrayList<GlbMeshPartData>()
    val normDetSign = GlbLoader.determinant3x3(normMatrix) < 0f
    val identity16 = FloatArray(16).apply { GlbLoader.setIdentity4(this) }

    var nMinX = Float.POSITIVE_INFINITY
    var nMaxX = Float.NEGATIVE_INFINITY
    var nMinY = Float.POSITIVE_INFINITY
    var nMaxY = Float.NEGATIVE_INFINITY
    var nMinZ = Float.POSITIVE_INFINITY
    var nMaxZ = Float.NEGATIVE_INFINITY

    for ((geomId, geom) in geomsById) {
      val modelId = geomToModel[geomId]
      val modelMatIds = if (modelId != null) matToModel[modelId].orEmpty() else emptyList()
      val baseMaterial =
        modelMatIds.firstOrNull()?.let { matsById[it] }
          ?: GlbMaterialData(
            baseColor = floatArrayOf(0.84f, 0.85f, 0.88f, 1f),
            metallic = 0.14f,
            roughness = 0.62f,
          )

      // Find skin connected to this geometry
      val skinId = skinToGeom.entries.firstOrNull { it.value == geomId }?.key
      val clusterIds = if (skinId != null) clustersForSkin[skinId].orEmpty() else emptyList()

      val skinJointsList = ArrayList<Int>(clusterIds.size)
      val skinIbmList = ArrayList<FloatArray>(clusterIds.size)
      val jointByNodeIdx = HashMap<Int, Int>(clusterIds.size)

      val rawCpCount = geom.vertices.size / 3
      val rawCpJoints = IntArray(rawCpCount * 4)
      val rawCpWeights = FloatArray(rawCpCount * 4)

      for (cid in clusterIds) {
        val cluster = clustersById[cid] ?: continue
        val boneId = boneForCluster[cid] ?: continue
        val nIdx = boneIdToNodeIdx[boneId] ?: continue
        val jIdx = jointByNodeIdx.getOrPut(nIdx) {
          val next = skinJointsList.size
          skinJointsList.add(nIdx)
          val ibm = cluster.transform ?: GlbLoader.invertRigidAffine4x4(bindWorlds[nIdx])
          skinIbmList.add(ibm)
          next
        }
        val idxs = cluster.indexes ?: continue
        val wts = cluster.weights ?: continue
        val lim = min(idxs.size, wts.size)
        for (k in 0 until lim) {
          val cp = idxs[k]
          val w = wts[k].toFloat()
          if (cp !in 0 until rawCpCount || w <= 1e-5f) continue
          insertTop4Weight(rawCpJoints, rawCpWeights, cp, jIdx, w)
        }
      }

      // Normalize weights per control point
      for (cp in 0 until rawCpCount) {
        val off = cp * 4
        val sum = rawCpWeights[off] + rawCpWeights[off + 1] + rawCpWeights[off + 2] + rawCpWeights[off + 3]
        if (sum > 1e-5f) {
          rawCpWeights[off] /= sum
          rawCpWeights[off + 1] /= sum
          rawCpWeights[off + 2] /= sum
          rawCpWeights[off + 3] /= sum
        } else {
          rawCpJoints[off] = 0
          rawCpWeights[off] = 1f
        }
      }

      val skinIndex =
        if (skinJointsList.isNotEmpty()) {
          val idx = skins.size
          skins.add(GlbSkinDef(skinJointsList.toIntArray(), skinIbmList.toTypedArray()))
          idx
        } else {
          -1
        }

      val skinMatsForBind =
        if (skinIndex >= 0) {
          val sk = skins[skinIndex]
          Array(sk.joints.size) { jIdx ->
            val out = FloatArray(16)
            val nNode = sk.joints[jIdx]
            val nMat = if (nNode in normNodes.indices) normNodes[nNode].bindNormMatrix else normMatrix
            GlbLoader.mulMat4(out, nMat, sk.inverseBindMatrices[jIdx])
            out
          }
        } else {
          null
        }

      // Watertight spatial vertex clustering for ultra-dense (>28k verts) FBX sculpts so
      // exact character silhouette & smooth normals are preserved while running at 60 FPS on mobile.
      val simplified =
        if (rawCpCount > 28_000) {
          simplifyDenseFbxGeometry(
            geom = geom,
            rawCpJoints = rawCpJoints,
            rawCpWeights = rawCpWeights,
            cellSize = max(rawHeight / 170f, 1e-4f),
          )
        } else {
          null
        }
      val activeGeom = simplified?.geom ?: geom
      val cpCount = activeGeom.vertices.size / 3
      val cpJoints = simplified?.cpJoints ?: rawCpJoints
      val cpWeights = simplified?.cpWeights ?: rawCpWeights

      // Expand polygons into triangles and group by GlbOutfitSlot
      val isJointsSubMesh = activeGeom.name.contains("joint", ignoreCase = true)
      val buckets = LinkedHashMap<GlbOutfitSlot, SlotMeshBuilder>()

      fun bucketFor(slot: GlbOutfitSlot): SlotMeshBuilder =
        buckets.getOrPut(slot) { SlotMeshBuilder() }

      val pvi = activeGeom.polygonVertexIndex
      val polyCorners = IntArrayList(8)
      val polyVertIds = IntArrayList(8)
      var cornerIndex = 0

      for (rawIdx in pvi) {
        val isEnd = rawIdx < 0
        val cpIdx = if (isEnd) rawIdx.inv() else rawIdx
        polyCorners.add(cornerIndex)
        polyVertIds.add(cpIdx)
        cornerIndex++

        if (isEnd) {
          val polySize = polyCorners.size
          if (polySize >= 3) {
            for (tri in 1 until polySize - 1) {
              val c0 = polyCorners[0]; val v0 = polyVertIds[0]
              val c1 = polyCorners[tri]; val v1 = polyVertIds[tri]
              val c2 = polyCorners[tri + 1]; val v2 = polyVertIds[tri + 1]
              if (v0 !in 0 until cpCount || v1 !in 0 until cpCount || v2 !in 0 until cpCount) continue
              if (v0 == v1 || v1 == v2 || v2 == v0) continue

              val slot =
                if (isJointsSubMesh) {
                  GlbOutfitSlot.UNDERSUIT
                } else {
                  classifySurfaceTriangleSlot(
                    activeGeom.vertices,
                    normMatrix,
                    v0,
                    v1,
                    v2,
                    refHeightScale = 1.76f / targetHeightMeters.coerceAtLeast(0.5f),
                  )
                }
              val builder = bucketFor(slot)
              val idx0 = builder.getOrAddVertex(v0, c0, activeGeom, normMatrix, normDetSign, cpJoints, cpWeights, skinMatsForBind, identity16)
              val idx1 = builder.getOrAddVertex(v1, c1, activeGeom, normMatrix, normDetSign, cpJoints, cpWeights, skinMatsForBind, identity16)
              val idx2 = builder.getOrAddVertex(v2, c2, activeGeom, normMatrix, normDetSign, cpJoints, cpWeights, skinMatsForBind, identity16)

              if (normDetSign) {
                builder.indices.add(idx0); builder.indices.add(idx2); builder.indices.add(idx1)
              } else {
                builder.indices.add(idx0); builder.indices.add(idx1); builder.indices.add(idx2)
              }
            }
          }
          polyCorners.clear()
          polyVertIds.clear()
        }
      }

      val orderedSlots =
        listOf(
          GlbOutfitSlot.SHOES,
          GlbOutfitSlot.TUNIC,
          GlbOutfitSlot.PANTS,
          GlbOutfitSlot.VEST,
          GlbOutfitSlot.HEADGEAR,
          GlbOutfitSlot.SKIN,
          GlbOutfitSlot.UNDERSUIT,
        )

      for (slot in orderedSlots) {
        val builder = buckets[slot] ?: continue
        if (builder.indices.size < 3) continue
        val normVerts = builder.normVerts.toArray()
        val rawVerts = builder.rawVerts.toArray()
        val indices = builder.indices.toArray()
        val joints = if (skinIndex >= 0) builder.joints.toArray() else null
        val weights = if (skinIndex >= 0) builder.weights.toArray() else null

        var off = 0
        while (off + 7 < normVerts.size) {
          val wx = normVerts[off]; val wy = normVerts[off + 1]; val wz = normVerts[off + 2]
          if (wx < nMinX) nMinX = wx
          if (wx > nMaxX) nMaxX = wx
          if (wy < nMinY) nMinY = wy
          if (wy > nMaxY) nMaxY = wy
          if (wz < nMinZ) nMinZ = wz
          if (wz > nMaxZ) nMaxZ = wz
          off += 8
        }

        val mat =
          when (slot) {
            GlbOutfitSlot.UNDERSUIT ->
              baseMaterial.copy(
                baseColor = floatArrayOf(0.16f, 0.17f, 0.21f, 1f),
                metallic = 0.28f,
                roughness = 0.62f,
                outfitSlot = slot,
              )
            GlbOutfitSlot.VEST ->
              baseMaterial.copy(
                metallic = 0.25f,
                roughness = 0.55f,
                outfitSlot = slot,
              )
            GlbOutfitSlot.SKIN ->
              baseMaterial.copy(
                metallic = 0.04f,
                roughness = 0.72f,
                outfitSlot = slot,
              )
            else ->
              baseMaterial.copy(
                metallic = 0.18f,
                roughness = 0.64f,
                outfitSlot = slot,
              )
          }

        GlbLoader.splitIntoEs2Parts(
          normVertices = normVerts,
          rawVertices = rawVerts,
          indices = indices,
          material = mat,
          skinIndex = skinIndex,
          rigidNodeIndex = -1,
          joints = joints,
          weights = weights,
          out = finalParts,
        )
      }
    }

    require(finalParts.isNotEmpty()) { "FBX produced zero drawable parts" }

    val normalizedBounds =
      if (nMinY.isFinite()) {
        GlbBounds(nMinX, nMaxX, nMinY, nMaxY, nMinZ, nMaxZ)
      } else {
        GlbBounds(-0.4f, 0.4f, 0f, targetHeightMeters, -0.3f, 0.3f)
      }

    return ParsedGlbModel(
      parts = finalParts,
      images = emptyList(),
      nodes = normNodes,
      dfsOrder = IntArray(nodeCount) { it },
      skins = skins,
      rig = rig,
      normMatrix = normMatrix,
      rawBounds = rawBounds,
      normalizedBounds = normalizedBounds,
      appliedScale = scale,
      groundShiftY = -groundY * scale,
      rotated180Y = rotated180Y,
      animations = emptyList(),
    )
  }

  private class SimplifiedFbxGeom(
    val geom: FbxGeomData,
    val cpJoints: IntArray,
    val cpWeights: FloatArray,
  )

  private fun simplifyDenseFbxGeometry(
    geom: FbxGeomData,
    rawCpJoints: IntArray,
    rawCpWeights: FloatArray,
    cellSize: Float,
  ): SimplifiedFbxGeom? {
    val rawVerts = geom.vertices
    val rawCpCount = rawVerts.size / 3
    if (rawCpCount <= 0 || cellSize <= 1e-6f) return null

    val invCell = 1.0 / cellSize.toDouble()
    val cellToCluster = HashMap<Long, Int>(rawCpCount / 2)
    val cpToCluster = IntArray(rawCpCount)

    val sumX = ArrayList<Double>(rawCpCount / 2)
    val sumY = ArrayList<Double>(rawCpCount / 2)
    val sumZ = ArrayList<Double>(rawCpCount / 2)
    val counts = IntArrayList(rawCpCount / 2)

    for (cp in 0 until rawCpCount) {
      val off = cp * 3
      val x = rawVerts[off]
      val y = rawVerts[off + 1]
      val z = rawVerts[off + 2]
      val gx = (kotlin.math.floor(x * invCell).toLong() + 1048576L) and 0x1FFFFFL
      val gy = (kotlin.math.floor(y * invCell).toLong() + 1048576L) and 0x1FFFFFL
      val gz = (kotlin.math.floor(z * invCell).toLong() + 1048576L) and 0x1FFFFFL
      val key = (gx shl 42) or (gy shl 21) or gz
      val existing = cellToCluster[key]
      if (existing != null) {
        cpToCluster[cp] = existing
        sumX[existing] = sumX[existing] + x
        sumY[existing] = sumY[existing] + y
        sumZ[existing] = sumZ[existing] + z
        counts.increment(existing)
      } else {
        val cIdx = sumX.size
        cellToCluster[key] = cIdx
        cpToCluster[cp] = cIdx
        sumX.add(x)
        sumY.add(y)
        sumZ.add(z)
        counts.add(1)
      }
    }

    val clusterCount = sumX.size
    if (clusterCount >= rawCpCount || clusterCount < 64) return null

    val newVerts = DoubleArray(clusterCount * 3)
    for (c in 0 until clusterCount) {
      val invN = 1.0 / counts[c].coerceAtLeast(1).toDouble()
      newVerts[c * 3] = sumX[c] * invN
      newVerts[c * 3 + 1] = sumY[c] * invN
      newVerts[c * 3 + 2] = sumZ[c] * invN
    }

    val newJoints = IntArray(clusterCount * 4)
    val newWeights = FloatArray(clusterCount * 4)
    for (cp in 0 until rawCpCount) {
      val c = cpToCluster[cp]
      val sOff = cp * 4
      for (k in 0 until 4) {
        val w = rawCpWeights[sOff + k]
        if (w > 1e-5f) {
          insertTop4Weight(newJoints, newWeights, c, rawCpJoints[sOff + k], w)
        }
      }
    }
    for (c in 0 until clusterCount) {
      val off = c * 4
      val sum = newWeights[off] + newWeights[off + 1] + newWeights[off + 2] + newWeights[off + 3]
      if (sum > 1e-5f) {
        newWeights[off] /= sum
        newWeights[off + 1] /= sum
        newWeights[off + 2] /= sum
        newWeights[off + 3] /= sum
      } else {
        newJoints[off] = 0
        newWeights[off] = 1f
      }
    }

    val newPvi = IntArrayList(geom.polygonVertexIndex.size / 2)
    val normAcc = DoubleArray(clusterCount * 3)
    val rawUvs = geom.uvs
    val uvAcc = if (rawUvs != null) DoubleArray(clusterCount * 2) else null
    val uvCounts = if (rawUvs != null) IntArray(clusterCount) else null

    val polyCorners = IntArrayList(8)
    val polyVertIds = IntArrayList(8)
    var cornerIndex = 0
    for (rawIdx in geom.polygonVertexIndex) {
      val isEnd = rawIdx < 0
      val cpIdx = if (isEnd) rawIdx.inv() else rawIdx
      polyCorners.add(cornerIndex)
      polyVertIds.add(cpIdx)
      if (rawUvs != null && uvAcc != null && uvCounts != null && cpIdx in 0 until rawCpCount) {
        val c = cpToCluster[cpIdx]
        val uvSrcIdx =
          when (geom.uvMapping) {
            MappingMode.BY_POLYGON_VERTEX -> geom.uvIndex?.getOrNull(cornerIndex) ?: cornerIndex
            MappingMode.BY_VERTICE -> geom.uvIndex?.getOrNull(cpIdx) ?: cpIdx
          }
        val uOff = uvSrcIdx * 2
        if (uOff + 1 < rawUvs.size) {
          uvAcc[c * 2] += rawUvs[uOff]
          uvAcc[c * 2 + 1] += rawUvs[uOff + 1]
          uvCounts[c]++
        }
      }
      cornerIndex++

      if (isEnd) {
        val polySize = polyVertIds.size
        if (polySize >= 3) {
          val v0 = polyVertIds[0]
          for (tri in 1 until polySize - 1) {
            val v1 = polyVertIds[tri]
            val v2 = polyVertIds[tri + 1]
            if (v0 !in 0 until rawCpCount || v1 !in 0 until rawCpCount || v2 !in 0 until rawCpCount) continue
            val c0 = cpToCluster[v0]
            val c1 = cpToCluster[v1]
            val c2 = cpToCluster[v2]
            if (c0 == c1 || c1 == c2 || c2 == c0) continue
            newPvi.add(c0)
            newPvi.add(c1)
            newPvi.add(c2.inv())

            val ax = newVerts[c0 * 3]; val ay = newVerts[c0 * 3 + 1]; val az = newVerts[c0 * 3 + 2]
            val bx = newVerts[c1 * 3] - ax; val by = newVerts[c1 * 3 + 1] - ay; val bz = newVerts[c1 * 3 + 2] - az
            val cx = newVerts[c2 * 3] - ax; val cy = newVerts[c2 * 3 + 1] - ay; val cz = newVerts[c2 * 3 + 2] - az
            val nx = by * cz - bz * cy
            val ny = bz * cx - bx * cz
            val nz = bx * cy - by * cx
            normAcc[c0 * 3] += nx; normAcc[c0 * 3 + 1] += ny; normAcc[c0 * 3 + 2] += nz
            normAcc[c1 * 3] += nx; normAcc[c1 * 3 + 1] += ny; normAcc[c1 * 3 + 2] += nz
            normAcc[c2 * 3] += nx; normAcc[c2 * 3 + 1] += ny; normAcc[c2 * 3 + 2] += nz
          }
        }
        polyCorners.clear()
        polyVertIds.clear()
      }
    }

    if (newPvi.size < 9) return null

    for (c in 0 until clusterCount) {
      val off = c * 3
      val nx = normAcc[off]; val ny = normAcc[off + 1]; val nz = normAcc[off + 2]
      val len = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz)
      if (len > 1e-9) {
        normAcc[off] = nx / len
        normAcc[off + 1] = ny / len
        normAcc[off + 2] = nz / len
      } else {
        normAcc[off] = 0.0; normAcc[off + 1] = 1.0; normAcc[off + 2] = 0.0
      }
      if (uvAcc != null && uvCounts != null && uvCounts[c] > 0) {
        val invU = 1.0 / uvCounts[c].toDouble()
        uvAcc[c * 2] *= invU
        uvAcc[c * 2 + 1] *= invU
      }
    }

    return SimplifiedFbxGeom(
      geom = FbxGeomData(
        id = geom.id,
        name = geom.name,
        vertices = newVerts,
        polygonVertexIndex = newPvi.toArray(),
        normals = normAcc,
        normalIndex = null,
        normalMapping = MappingMode.BY_VERTICE,
        uvs = uvAcc,
        uvIndex = null,
        uvMapping = MappingMode.BY_VERTICE,
      ),
      cpJoints = newJoints,
      cpWeights = newWeights,
    )
  }

  private fun classifySurfaceTriangleSlot(
    verts: DoubleArray,
    normMatrix: FloatArray,
    v0: Int,
    v1: Int,
    v2: Int,
    refHeightScale: Float = 1f,
  ): GlbOutfitSlot {
    var sx = 0f
    var sy = 0f
    var sz = 0f
    val arr = intArrayOf(v0, v1, v2)
    for (v in arr) {
      val off = v * 3
      val px = verts[off].toFloat()
      val py = verts[off + 1].toFloat()
      val pz = verts[off + 2].toFloat()
      sx += normMatrix[0] * px + normMatrix[4] * py + normMatrix[8] * pz + normMatrix[12]
      sy += normMatrix[1] * px + normMatrix[5] * py + normMatrix[9] * pz + normMatrix[13]
      sz += normMatrix[2] * px + normMatrix[6] * py + normMatrix[10] * pz + normMatrix[14]
    }
    val cx = (sx / 3f) * refHeightScale
    val cy = (sy / 3f) * refHeightScale
    val cz = (sz / 3f) * refHeightScale

    return when {
      cy < 0.135f -> GlbOutfitSlot.SHOES
      cy < 0.995f -> GlbOutfitSlot.PANTS
      abs(cx) >= 0.67f && cy > 1.15f -> GlbOutfitSlot.SKIN
      cy >= 1.505f -> {
        if (cy >= 1.655f || (cy >= 1.545f && cz < 0.015f)) GlbOutfitSlot.HEADGEAR
        else GlbOutfitSlot.SKIN
      }
      cy in 1.12f..1.44f && abs(cx) <= 0.195f -> GlbOutfitSlot.VEST
      else -> GlbOutfitSlot.TUNIC
    }
  }

  private class SlotMeshBuilder {
    val normVerts = FloatArrayList(4096 * 8)
    val rawVerts = FloatArrayList(4096 * 8)
    val indices = IntArrayList(8192)
    val joints = IntArrayList(4096 * 4)
    val weights = FloatArrayList(4096 * 4)
    private val dedup = HashMap<Long, Int>(4096)

    fun getOrAddVertex(
      cpIdx: Int,
      cornerIdx: Int,
      geom: FbxGeomData,
      normMatrix: FloatArray,
      @Suppress("UNUSED_PARAMETER") flipWinding: Boolean,
      cpJoints: IntArray,
      cpWeights: FloatArray,
      skinMatsForBind: Array<FloatArray>?,
      identity: FloatArray,
    ): Int {
      val pOff = cpIdx * 3
      val px = geom.vertices[pOff].toFloat()
      val py = geom.vertices[pOff + 1].toFloat()
      val pz = geom.vertices[pOff + 2].toFloat()

      var nx = 0f; var ny = 1f; var nz = 0f
      val norms = geom.normals
      if (norms != null) {
        val nSrcIdx =
          when (geom.normalMapping) {
            MappingMode.BY_POLYGON_VERTEX ->
              geom.normalIndex?.getOrNull(cornerIdx) ?: cornerIdx
            MappingMode.BY_VERTICE ->
              geom.normalIndex?.getOrNull(cpIdx) ?: cpIdx
          }
        val nOff = nSrcIdx * 3
        if (nOff + 2 < norms.size) {
          nx = norms[nOff].toFloat()
          ny = norms[nOff + 1].toFloat()
          nz = norms[nOff + 2].toFloat()
        }
      }

      var u = 0f; var v = 0f
      val uvs = geom.uvs
      if (uvs != null) {
        val uvSrcIdx =
          when (geom.uvMapping) {
            MappingMode.BY_POLYGON_VERTEX ->
              geom.uvIndex?.getOrNull(cornerIdx) ?: cornerIdx
            MappingMode.BY_VERTICE ->
              geom.uvIndex?.getOrNull(cpIdx) ?: cpIdx
          }
        val uOff = uvSrcIdx * 2
        if (uOff + 1 < uvs.size) {
          u = uvs[uOff].toFloat()
          v = 1f - uvs[uOff + 1].toFloat()
        }
      }

      val qnx = ((nx * 100f).toInt() and 0x3FF).toLong()
      val qny = ((ny * 100f).toInt() and 0x3FF).toLong()
      val qu = ((u * 2048f).toInt() and 0xFFF).toLong()
      val qv = ((v * 2048f).toInt() and 0xFFF).toLong()
      val key = (cpIdx.toLong() shl 44) or (qnx shl 34) or (qny shl 24) or (qu shl 12) or qv
      val existing = dedup[key]
      if (existing != null) return existing

      val nextIdx = normVerts.size / 8
      dedup[key] = nextIdx

      rawVerts.add(px); rawVerts.add(py); rawVerts.add(pz)
      rawVerts.add(nx); rawVerts.add(ny); rawVerts.add(nz)
      rawVerts.add(u); rawVerts.add(v)

      val jOff = cpIdx * 4
      val j0 = cpJoints[jOff]; val j1 = cpJoints[jOff + 1]; val j2 = cpJoints[jOff + 2]; val j3 = cpJoints[jOff + 3]
      val w0 = cpWeights[jOff]; val w1 = cpWeights[jOff + 1]; val w2 = cpWeights[jOff + 2]; val w3 = cpWeights[jOff + 3]
      joints.add(j0); joints.add(j1); joints.add(j2); joints.add(j3)
      weights.add(w0); weights.add(w1); weights.add(w2); weights.add(w3)

      var wx = 0f; var wy = 0f; var wz = 0f
      var wnx = 0f; var wny = 0f; var wnz = 0f
      if (skinMatsForBind != null && skinMatsForBind.isNotEmpty()) {
        val maxJ = skinMatsForBind.lastIndex
        val jArr = intArrayOf(j0, j1, j2, j3)
        val wArr = floatArrayOf(w0, w1, w2, w3)
        var totalW = 0f
        for (k in 0 until 4) {
          val w = wArr[k]
          if (w <= 1e-6f) continue
          val m = skinMatsForBind[jArr[k].coerceIn(0, maxJ)]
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
          wnx = normMatrix[0] * nx + normMatrix[4] * ny + normMatrix[8] * nz
          wny = normMatrix[1] * nx + normMatrix[5] * ny + normMatrix[9] * nz
          wnz = normMatrix[2] * nx + normMatrix[6] * ny + normMatrix[10] * nz
        }
      } else {
        wx = normMatrix[0] * px + normMatrix[4] * py + normMatrix[8] * pz + normMatrix[12]
        wy = normMatrix[1] * px + normMatrix[5] * py + normMatrix[9] * pz + normMatrix[13]
        wz = normMatrix[2] * px + normMatrix[6] * py + normMatrix[10] * pz + normMatrix[14]
        wnx = normMatrix[0] * nx + normMatrix[4] * ny + normMatrix[8] * nz
        wny = normMatrix[1] * nx + normMatrix[5] * ny + normMatrix[9] * nz
        wnz = normMatrix[2] * nx + normMatrix[6] * ny + normMatrix[10] * nz
      }

      val nLen = sqrt(wnx * wnx + wny * wny + wnz * wnz).coerceAtLeast(1e-5f)
      normVerts.add(wx); normVerts.add(wy); normVerts.add(wz)
      normVerts.add(wnx / nLen); normVerts.add(wny / nLen); normVerts.add(wnz / nLen)
      normVerts.add(u); normVerts.add(v)
      return nextIdx
    }
  }

  private fun insertTop4Weight(joints: IntArray, weights: FloatArray, cp: Int, jointIdx: Int, weight: Float) {
    val off = cp * 4
    // Avoid duplicates for same joint
    for (k in 0 until 4) {
      if (weights[off + k] > 0f && joints[off + k] == jointIdx) {
        weights[off + k] += weight
        return
      }
    }
    var minSlot = 0
    var minW = weights[off]
    for (k in 1 until 4) {
      if (weights[off + k] < minW) {
        minW = weights[off + k]
        minSlot = k
      }
    }
    if (weight > minW) {
      joints[off + minSlot] = jointIdx
      weights[off + minSlot] = weight
    }
  }

  private fun composeFbxModelLocalMat(m: FbxModelNode): FloatArray {
    val pre = FloatArray(16)
    val lcl = FloatArray(16)
    eulerXyzToMat4(m.preRotDeg[0], m.preRotDeg[1], m.preRotDeg[2], pre)
    eulerXyzToMat4(m.lclRotDeg[0], m.lclRotDeg[1], m.lclRotDeg[2], lcl)
    val rot = FloatArray(16)
    GlbLoader.mulMat4(rot, pre, lcl)
    val sx = if (abs(m.lclS[0]) > 1e-5f) m.lclS[0] else 1f
    val sy = if (abs(m.lclS[1]) > 1e-5f) m.lclS[1] else 1f
    val sz = if (abs(m.lclS[2]) > 1e-5f) m.lclS[2] else 1f
    rot[0] *= sx; rot[1] *= sx; rot[2] *= sx
    rot[4] *= sy; rot[5] *= sy; rot[6] *= sy
    rot[8] *= sz; rot[9] *= sz; rot[10] *= sz
    rot[12] = m.lclT[0]; rot[13] = m.lclT[1]; rot[14] = m.lclT[2]
    return rot
  }

  private fun eulerXyzToMat4(rxDeg: Float, ryDeg: Float, rzDeg: Float, out: FloatArray) {
    val rad = PI.toFloat() / 180f
    val cx = cos(rxDeg * rad); val sx = sin(rxDeg * rad)
    val cy = cos(ryDeg * rad); val sy = sin(ryDeg * rad)
    val cz = cos(rzDeg * rad); val sz = sin(rzDeg * rad)
    out[0] = cy * cz
    out[1] = sx * sy * cz + cx * sz
    out[2] = -cx * sy * cz + sx * sz
    out[3] = 0f
    out[4] = -cy * sz
    out[5] = -sx * sy * sz + cx * cz
    out[6] = cx * sy * sz + sx * cz
    out[7] = 0f
    out[8] = sy
    out[9] = -sx * cy
    out[10] = cx * cy
    out[11] = 0f
    out[12] = 0f; out[13] = 0f; out[14] = 0f; out[15] = 1f
  }

  private fun mat3ToQuat(m: FloatArray): FloatArray {
    val sx = sqrt(m[0] * m[0] + m[1] * m[1] + m[2] * m[2]).coerceAtLeast(1e-5f)
    val sy = sqrt(m[4] * m[4] + m[5] * m[5] + m[6] * m[6]).coerceAtLeast(1e-5f)
    val sz = sqrt(m[8] * m[8] + m[9] * m[9] + m[10] * m[10]).coerceAtLeast(1e-5f)
    val m00 = m[0] / sx; val m01 = m[4] / sy; val m02 = m[8] / sz
    val m10 = m[1] / sx; val m11 = m[5] / sy; val m12 = m[9] / sz
    val m20 = m[2] / sx; val m21 = m[6] / sy; val m22 = m[10] / sz
    val trace = m00 + m11 + m22
    val qx: Float; val qy: Float; val qz: Float; val qw: Float
    when {
      trace > 0f -> {
        val s = sqrt(trace + 1f) * 2f
        qw = 0.25f * s; qx = (m21 - m12) / s; qy = (m02 - m20) / s; qz = (m10 - m01) / s
      }
      m00 > m11 && m00 > m22 -> {
        val s = sqrt(1f + m00 - m11 - m22) * 2f
        qw = (m21 - m12) / s; qx = 0.25f * s; qy = (m01 + m10) / s; qz = (m02 + m20) / s
      }
      m11 > m22 -> {
        val s = sqrt(1f + m11 - m00 - m22) * 2f
        qw = (m02 - m20) / s; qx = (m01 + m10) / s; qy = 0.25f * s; qz = (m12 + m21) / s
      }
      else -> {
        val s = sqrt(1f + m22 - m00 - m11) * 2f
        qw = (m10 - m01) / s; qx = (m02 + m20) / s; qy = (m12 + m21) / s; qz = 0.25f * s
      }
    }
    return floatArrayOf(qx, qy, qz, qw)
  }

  private fun parseGeometryNode(id: Long, name: String, node: FbxNode): FbxGeomData? {
    val vertices = node.children.firstOrNull { it.name == "Vertices" }?.props?.firstOrNull() as? DoubleArray ?: return null
    val pvi = node.children.firstOrNull { it.name == "PolygonVertexIndex" }?.props?.firstOrNull() as? IntArray ?: return null
    if (vertices.isEmpty() || pvi.isEmpty()) return null

    var normals: DoubleArray? = null
    var normalIdx: IntArray? = null
    var normalMapping = MappingMode.BY_POLYGON_VERTEX
    val normLayer = node.children.firstOrNull { it.name == "LayerElementNormal" }
    if (normLayer != null) {
      val mapStr = normLayer.children.firstOrNull { it.name == "MappingInformationType" }?.props?.firstOrNull() as? String ?: ""
      normalMapping = if (mapStr.contains("Vert", ignoreCase = true)) MappingMode.BY_VERTICE else MappingMode.BY_POLYGON_VERTEX
      normals = normLayer.children.firstOrNull { it.name == "Normals" }?.props?.firstOrNull() as? DoubleArray
      normalIdx = normLayer.children.firstOrNull { it.name == "NormalsIndex" }?.props?.firstOrNull() as? IntArray
    }

    var uvs: DoubleArray? = null
    var uvIdx: IntArray? = null
    var uvMapping = MappingMode.BY_POLYGON_VERTEX
    val uvLayer = node.children.firstOrNull { it.name == "LayerElementUV" }
    if (uvLayer != null) {
      val mapStr = uvLayer.children.firstOrNull { it.name == "MappingInformationType" }?.props?.firstOrNull() as? String ?: ""
      uvMapping = if (mapStr.contains("Vert", ignoreCase = true)) MappingMode.BY_VERTICE else MappingMode.BY_POLYGON_VERTEX
      uvs = uvLayer.children.firstOrNull { it.name == "UV" }?.props?.firstOrNull() as? DoubleArray
      uvIdx = uvLayer.children.firstOrNull { it.name == "UVIndex" }?.props?.firstOrNull() as? IntArray
    }

    return FbxGeomData(
      id = id,
      name = name,
      vertices = vertices,
      polygonVertexIndex = pvi,
      normals = normals,
      normalIndex = normalIdx,
      normalMapping = normalMapping,
      uvs = uvs,
      uvIndex = uvIdx,
      uvMapping = uvMapping,
    )
  }

  private fun parseMaterialNode(node: FbxNode): GlbMaterialData {
    var r = 0.85f; var g = 0.85f; var b = 0.88f
    val props70 = node.children.firstOrNull { it.name == "Properties70" }
    if (props70 != null) {
      for (p in props70.children) {
        val pName = p.props.getOrNull(0) as? String ?: continue
        if (pName == "DiffuseColor" || pName == "Diffuse") {
          r = (p.props.getOrNull(4) as? Number)?.toFloat()?.coerceIn(0f, 1f) ?: r
          g = (p.props.getOrNull(5) as? Number)?.toFloat()?.coerceIn(0f, 1f) ?: g
          b = (p.props.getOrNull(6) as? Number)?.toFloat()?.coerceIn(0f, 1f) ?: b
          break
        }
      }
    }
    return GlbMaterialData(baseColor = floatArrayOf(r, g, b, 1f), metallic = 0.22f, roughness = 0.62f)
  }

  private fun parseClusterNode(id: Long, node: FbxNode): FbxClusterData? {
    val indexes = node.children.firstOrNull { it.name == "Indexes" }?.props?.firstOrNull() as? IntArray
    val weights = node.children.firstOrNull { it.name == "Weights" }?.props?.firstOrNull() as? DoubleArray
    val transD = node.children.firstOrNull { it.name == "Transform" }?.props?.firstOrNull() as? DoubleArray
    val transLinkD = node.children.firstOrNull { it.name == "TransformLink" }?.props?.firstOrNull() as? DoubleArray
    val transform = if (transD != null && transD.size >= 16) FloatArray(16) { transD[it].toFloat() } else null
    val transformLink = if (transLinkD != null && transLinkD.size >= 16) FloatArray(16) { transLinkD[it].toFloat() } else null
    return FbxClusterData(id = id, indexes = indexes, weights = weights, transform = transform, transformLink = transformLink)
  }

  private enum class MappingMode { BY_POLYGON_VERTEX, BY_VERTICE }

  private data class FbxNode(
    val name: String,
    val props: List<Any>,
    val children: List<FbxNode>,
  )

  private data class NodeReadResult(val node: FbxNode, val nextPos: Int)

  private class FbxModelNode(
    val id: Long,
    val name: String,
    val subType: String,
    val lclT: FloatArray = floatArrayOf(0f, 0f, 0f),
    val preRotDeg: FloatArray = floatArrayOf(0f, 0f, 0f),
    val lclRotDeg: FloatArray = floatArrayOf(0f, 0f, 0f),
    val lclS: FloatArray = floatArrayOf(1f, 1f, 1f),
  )

  private class FbxGeomData(
    val id: Long,
    val name: String,
    val vertices: DoubleArray,
    val polygonVertexIndex: IntArray,
    val normals: DoubleArray?,
    val normalIndex: IntArray?,
    val normalMapping: MappingMode,
    val uvs: DoubleArray?,
    val uvIndex: IntArray?,
    val uvMapping: MappingMode,
  )

  private class FbxSkinData(val id: Long)

  private class FbxClusterData(
    val id: Long,
    val indexes: IntArray?,
    val weights: DoubleArray?,
    val transform: FloatArray?,
    val transformLink: FloatArray?,
  )

  private fun readNode(
    bytes: ByteArray,
    bb: ByteBuffer,
    startPos: Int,
    is64Bit: Boolean,
  ): NodeReadResult? {
    var p = startPos
    val endOffset: Int
    val numProps: Int
    val propListLen: Int
    val nameLen: Int
    if (is64Bit) {
      if (p + 25 > bytes.size) return null
      endOffset = bb.getLong(p).toInt()
      numProps = bb.getLong(p + 8).toInt()
      propListLen = bb.getLong(p + 16).toInt()
      nameLen = bytes[p + 24].toInt() and 0xFF
      p += 25
    } else {
      if (p + 13 > bytes.size) return null
      endOffset = bb.getInt(p)
      numProps = bb.getInt(p + 4)
      propListLen = bb.getInt(p + 8)
      nameLen = bytes[p + 12].toInt() and 0xFF
      p += 13
    }
    if (endOffset <= 0 || endOffset > bytes.size) return null
    val name = if (nameLen > 0 && p + nameLen <= bytes.size) {
      String(bytes, p, nameLen, Charsets.UTF_8)
    } else ""
    p += nameLen

    val props = ArrayList<Any>(numProps.coerceIn(0, 64))
    val propEnd = min(endOffset, p + max(0, propListLen))
    for (i in 0 until numProps) {
      if (p >= propEnd) break
      val typeCode = bytes[p++].toInt().toChar()
      val v: Any =
        when (typeCode) {
          'Y' -> { val x = bb.getShort(p); p += 2; x }
          'C' -> { val x = bytes[p] != 0.toByte(); p += 1; x }
          'I' -> { val x = bb.getInt(p); p += 4; x }
          'F' -> { val x = bb.getFloat(p); p += 4; x }
          'D' -> { val x = bb.getDouble(p); p += 8; x }
          'L' -> { val x = bb.getLong(p); p += 8; x }
          'S', 'R' -> {
            val len = bb.getInt(p).coerceAtLeast(0); p += 4
            val safeLen = min(len, bytes.size - p)
            val str = if (typeCode == 'S') String(bytes, p, safeLen, Charsets.UTF_8) else bytes.copyOfRange(p, p + safeLen)
            p += safeLen
            str
          }
          'd', 'f', 'i', 'l', 'b', 'c' -> readPrimitiveArray(bytes, bb, p, typeCode).also { p = it.second }.first
          else -> Unit
        }
      props.add(v)
    }
    p = propEnd

    val children = ArrayList<FbxNode>()
    val sentinel = if (is64Bit) 25 else 13
    while (p + sentinel <= endOffset) {
      val child = readNode(bytes, bb, p, is64Bit) ?: break
      children.add(child.node)
      p = child.nextPos
    }
    return NodeReadResult(FbxNode(name, props, children), endOffset)
  }

  private fun readPrimitiveArray(
    bytes: ByteArray,
    bb: ByteBuffer,
    startPos: Int,
    typeCode: Char,
  ): Pair<Any, Int> {
    val arrayLen = bb.getInt(startPos).coerceAtLeast(0)
    val encoding = bb.getInt(startPos + 4)
    val compressedLen = bb.getInt(startPos + 8).coerceAtLeast(0)
    val payloadStart = startPos + 12
    val safeCompLen = min(compressedLen, max(0, bytes.size - payloadStart))
    val nextPos = payloadStart + safeCompLen

    val elemBytes =
      when (typeCode) {
        'd', 'l' -> 8
        'f', 'i' -> 4
        else -> 1
      }
    val expectedSize = arrayLen * elemBytes
    val raw: ByteArray =
      if (encoding == 1) {
        val out = ByteArray(expectedSize)
        val inf = Inflater()
        try {
          inf.setInput(bytes, payloadStart, safeCompLen)
          var total = 0
          while (!inf.finished() && total < expectedSize) {
            val count = inf.inflate(out, total, expectedSize - total)
            if (count <= 0) break
            total += count
          }
        } finally {
          inf.end()
        }
        out
      } else {
        bytes.copyOfRange(payloadStart, min(payloadStart + expectedSize, nextPos))
      }

    val rbb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
    val value: Any =
      when (typeCode) {
        'd' -> DoubleArray(min(arrayLen, raw.size / 8)) { rbb.getDouble(it * 8) }
        'f' -> FloatArray(min(arrayLen, raw.size / 4)) { rbb.getFloat(it * 4) }
        'i' -> IntArray(min(arrayLen, raw.size / 4)) { rbb.getInt(it * 4) }
        'l' -> LongArray(min(arrayLen, raw.size / 8)) { rbb.getLong(it * 8) }
        else -> raw
      }
    return value to nextPos
  }

  private class FloatArrayList(cap: Int) {
    private var arr = FloatArray(cap)
    var size = 0; private set
    fun add(v: Float) {
      if (size == arr.size) arr = arr.copyOf(arr.size * 2)
      arr[size++] = v
    }
    fun toArray(): FloatArray = arr.copyOf(size)
  }

  private class IntArrayList(cap: Int) {
    private var arr = IntArray(cap)
    var size = 0; private set
    operator fun get(idx: Int): Int = arr[idx]
    fun increment(idx: Int) {
      arr[idx] = arr[idx] + 1
    }
    fun add(v: Int) {
      if (size == arr.size) arr = arr.copyOf(arr.size * 2)
      arr[size++] = v
    }
    fun clear() { size = 0 }
    fun toArray(): IntArray = arr.copyOf(size)
  }
}

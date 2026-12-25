package com.example.game.gl

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLES30
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Log
import com.example.game.world.ForestTreeInstance
import com.example.game.world.MaterialSurface
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.max

/**
 * Mobile-optimized GPU instanced renderer for `low_poly_tree.glb` / `tree.glb`.
 *
 * Creates one [InstancedTreeMesh] per mesh in the GLB (trunk, leaves) preserving its original
 * geometry and material, sharing a single packed instance-matrix array and GPU instance VBO.
 * Leaf materials use alphaTest (0.5) instead of blending transparency and render double-sided.
 * Trees are distance-culled at 120 units from the camera and never cast or sample shadows.
 */
class TreeGlbGpuModel private constructor(
  private val instancedMeshes: List<InstancedTreeMesh>,
  private val textureIds: IntArray,
  val normalizedBounds: GlbBounds,
  private val maxInstances: Int,
) {
  class GpuTreePart(
    val mesh: Mesh,
    val material: GlbMaterialData,
    val textureId: Int,
  )

  class InstancedTreeMesh(
    val name: String,
    val isLeaf: Boolean,
    val parts: List<GpuTreePart>,
  )

  private val sharedInstanceMatrices = FloatArray(maxInstances * 16)
  private val sharedInstanceBuf: FloatBuffer =
    ByteBuffer.allocateDirect(maxInstances * 16 * 4)
      .order(ByteOrder.nativeOrder())
      .asFloatBuffer()
  private val instanceVboId: Int
  private val scratchMat = FloatArray(16)
  private val colorBuf = FloatArray(3)
  private var visibleCount = 0

  val meshCount: Int
    get() = instancedMeshes.size

  val boundRadius: Float =
    max(
      normalizedBounds.height,
      max(normalizedBounds.maxX - normalizedBounds.minX, normalizedBounds.maxZ - normalizedBounds.minZ),
    ) * 0.72f

  init {
    val ids = IntArray(1)
    GLES20.glGenBuffers(1, ids, 0)
    instanceVboId = ids[0]
    if (instanceVboId != 0) {
      GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, instanceVboId)
      GLES20.glBufferData(
        GLES20.GL_ARRAY_BUFFER,
        maxInstances * 16 * 4,
        null,
        GLES20.GL_DYNAMIC_DRAW,
      )
      GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }
  }

  /**
   * Builds the shared visible instance matrix list using 120-unit camera distance culling
   * (plus 6-plane frustum culling) so trunk and leaf InstancedMeshes share identical transforms.
   */
  fun prepareVisibleInstances(
    trees: List<ForestTreeInstance>,
    camX: Float,
    camY: Float,
    camZ: Float,
    frustumPlanes: FloatArray? = null,
    maxDistance: Float = DEFAULT_CULL_DISTANCE_UNITS,
  ): Int {
    if (trees.isEmpty() || instancedMeshes.isEmpty()) {
      visibleCount = 0
      return 0
    }
    val maxDistSq = maxDistance * maxDistance
    val halfH = normalizedBounds.height * 0.5f
    var count = 0
    for (i in trees.indices) {
      if (count >= maxInstances) break
      val tree = trees[i]
      val cy = tree.y + halfH * tree.scale
      val dx = tree.x - camX
      val dy = cy - camY
      val dz = tree.z - camZ
      if (dx * dx + dy * dy + dz * dz > maxDistSq) continue
      if (frustumPlanes != null && frustumPlanes.size >= 24) {
        val r = boundRadius * tree.scale
        var visible = true
        var p = 0
        while (p < 24) {
          val dist =
            frustumPlanes[p] * tree.x +
              frustumPlanes[p + 1] * cy +
              frustumPlanes[p + 2] * tree.z +
              frustumPlanes[p + 3]
          if (dist < -r) {
            visible = false
            break
          }
          p += 4
        }
        if (!visible) continue
      }

      Matrix.setIdentityM(scratchMat, 0)
      Matrix.translateM(scratchMat, 0, tree.x, tree.y, tree.z)
      Matrix.rotateM(scratchMat, 0, tree.yawDeg, 0f, 1f, 0f)
      Matrix.scaleM(scratchMat, 0, tree.scale, tree.scale, tree.scale)
      System.arraycopy(scratchMat, 0, sharedInstanceMatrices, count * 16, 16)
      count++
    }
    visibleCount = count
    return count
  }

  /**
   * Hardware-instanced ES 3.0 draw: 1 draw call per GLB mesh part (trunk, leaves),
   * sharing [instanceVboId] across all meshes.
   */
  fun drawHardwareInstanced(
    shader: ShaderProgram,
    viewProjMat: FloatArray,
    camX: Float,
    camY: Float,
    camZ: Float,
    sunDir: FloatArray,
    sunColor: FloatArray,
    skyZenith: FloatArray,
    skyHorizon: FloatArray,
    nightFactor: Float,
    exposure: Float,
    logDepthBufFc: Float,
    playerX: Float = camX,
    playerY: Float = camY,
    playerZ: Float = camZ,
    closeFogActive: Float = 0f,
  ) {
    val count = visibleCount
    if (count <= 0 || instanceVboId == 0 || shader.programId == 0) return

    sharedInstanceBuf.clear()
    sharedInstanceBuf.put(sharedInstanceMatrices, 0, count * 16)
    sharedInstanceBuf.position(0)

    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, instanceVboId)
    val byteCount = maxInstances * 16 * 4
    GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, byteCount, null, GLES20.GL_DYNAMIC_DRAW)
    GLES20.glBufferSubData(GLES20.GL_ARRAY_BUFFER, 0, count * 16 * 4, sharedInstanceBuf)

    val matStride = 16 * 4
    for (col in 0 until 4) {
      val loc = 3 + col
      GLES20.glEnableVertexAttribArray(loc)
      GLES20.glVertexAttribPointer(loc, 4, GLES20.GL_FLOAT, false, matStride, col * 16)
      GLES30.glVertexAttribDivisor(loc, 1)
    }

    shader.use()
    GLES20.glUniformMatrix4fv(shader.loc("uViewProj"), 1, false, viewProjMat, 0)
    GLES20.glUniform3f(shader.loc("uCamPos"), camX, camY, camZ)
    GLES20.glUniform3fv(shader.loc("uSunDir"), 1, sunDir, 0)
    GLES20.glUniform3fv(shader.loc("uSunColor"), 1, sunColor, 0)
    GLES20.glUniform3fv(shader.loc("uSkyZenith"), 1, skyZenith, 0)
    GLES20.glUniform3fv(shader.loc("uSkyHorizon"), 1, skyHorizon, 0)
    GLES20.glUniform1f(shader.loc("uNightFactor"), nightFactor)
    GLES20.glUniform1f(shader.loc("uToneMappingExposure"), exposure)
    val uPlayerPos = shader.loc("uPlayerPos")
    if (uPlayerPos >= 0) {
      GLES20.glUniform3f(uPlayerPos, playerX, playerY, playerZ)
    }
    val uCloseFog = shader.loc("uCloseFogActive")
    if (uCloseFog >= 0) {
      GLES20.glUniform1f(uCloseFog, closeFogActive)
    }
    val logLoc = shader.loc("uLogDepthBufFC")
    if (logLoc >= 0) {
      GLES20.glUniform1f(logLoc, logDepthBufFc)
    }

    val uBaseColor = shader.loc("uBaseColor")
    val uRoughness = shader.loc("uRoughness")
    val uMetallic = shader.loc("uMetallic")
    val uAlphaTest = shader.loc("uAlphaTest")
    val uIsLeaf = shader.loc("uIsLeaf")
    val uBaseTex = shader.loc("uBaseTex")
    val uUseBaseTex = shader.loc("uUseBaseTex")
    var lastTexId = -1

    GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
    GLES20.glUniform1i(uBaseTex, 1)

    for (meshGroup in instancedMeshes) {
      for (part in meshGroup.parts) {
        val mat = part.material
        colorBuf[0] = mat.baseColor[0]
        colorBuf[1] = mat.baseColor[1]
        colorBuf[2] = mat.baseColor[2]
        GLES20.glUniform3fv(uBaseColor, 1, colorBuf, 0)
        GLES20.glUniform1f(uRoughness, mat.roughness.coerceIn(0.45f, 0.96f))
        GLES20.glUniform1f(uMetallic, mat.metallic.coerceIn(0f, 0.5f))
        GLES20.glUniform1f(uAlphaTest, if (meshGroup.isLeaf) LEAF_ALPHA_TEST else 0f)
        GLES20.glUniform1f(uIsLeaf, if (meshGroup.isLeaf) 1f else 0f)

        val texId = part.textureId
        if (texId != 0) {
          if (lastTexId != texId) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            lastTexId = texId
          }
          GLES20.glUniform1f(uUseBaseTex, 1f)
        } else {
          GLES20.glUniform1f(uUseBaseTex, 0f)
        }

        if (mat.doubleSided || meshGroup.isLeaf) {
          GLES20.glDisable(GLES20.GL_CULL_FACE)
        } else {
          GLES20.glEnable(GLES20.GL_CULL_FACE)
        }
        part.mesh.drawInstanced(count)
      }
    }

    for (col in 0 until 4) {
      val loc = 3 + col
      GLES30.glVertexAttribDivisor(loc, 0)
      GLES20.glDisableVertexAttribArray(loc)
    }
    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    GLES20.glEnable(GLES20.GL_CULL_FACE)
  }

  /**
   * OpenGL ES 2.0 batched fallback sharing the exact same [sharedInstanceMatrices] buffer
   * when hardware instancing (`#version 300 es`) is unavailable on a driver.
   */
  fun drawBatchedFallback(
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
    uAlpha: Int,
    uWind: Int,
    uUseBaseTex: Int,
    uBaseTex: Int,
  ) {
    val count = visibleCount
    if (count <= 0) return

    GLES20.glUniform1f(uWind, 0f)
    GLES20.glUniform1f(uEmissive, 0f)
    if (uAlpha >= 0) GLES20.glUniform1f(uAlpha, 1.0f)
    if (uBaseTex >= 0) {
      GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
      GLES20.glUniform1i(uBaseTex, 1)
    }

    var lastTexId = -1
    for (meshGroup in instancedMeshes) {
      GLES20.glUniform1i(uMaterialType, if (meshGroup.isLeaf) 15 else MaterialSurface.WOOD.id)
      for (part in meshGroup.parts) {
        val mat = part.material
        colorBuf[0] = mat.baseColor[0]
        colorBuf[1] = mat.baseColor[1]
        colorBuf[2] = mat.baseColor[2]
        GLES20.glUniform3fv(uBaseColor, 1, colorBuf, 0)
        GLES20.glUniform1f(uMetallic, mat.metallic.coerceIn(0f, 0.5f))
        GLES20.glUniform1f(uRoughness, mat.roughness.coerceIn(0.45f, 0.96f))

        val texId = part.textureId
        if (uUseBaseTex >= 0) {
          if (texId != 0) {
            if (lastTexId != texId) {
              GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
              GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
              lastTexId = texId
            }
            GLES20.glUniform1f(uUseBaseTex, 1f)
          } else {
            GLES20.glUniform1f(uUseBaseTex, 0f)
          }
        }

        if (mat.doubleSided || meshGroup.isLeaf) {
          GLES20.glDisable(GLES20.GL_CULL_FACE)
        } else {
          GLES20.glEnable(GLES20.GL_CULL_FACE)
        }
        for (i in 0 until count) {
          GLES20.glUniformMatrix4fv(uModel, 1, false, sharedInstanceMatrices, i * 16)
          part.mesh.draw()
        }
      }
    }

    if (uUseBaseTex >= 0) {
      GLES20.glUniform1f(uUseBaseTex, 0f)
      GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    }
    GLES20.glEnable(GLES20.GL_CULL_FACE)
  }

  fun release() {
    instancedMeshes.forEach { m -> m.parts.forEach { it.mesh.release() } }
    if (instanceVboId != 0) {
      GLES20.glDeleteBuffers(1, intArrayOf(instanceVboId), 0)
    }
    val valid = textureIds.filter { it != 0 }.toIntArray()
    if (valid.isNotEmpty()) {
      GLES20.glDeleteTextures(valid.size, valid, 0)
    }
  }

  class PreloadedTreeGlbData(
    val sourceLabel: String,
    val parsed: ParsedTreeGlbModel,
    val decodedBitmaps: List<Bitmap?>,
  ) {
    fun recycleBitmaps() {
      decodedBitmaps.forEach { bmp ->
        if (bmp != null && !bmp.isRecycled) bmp.recycle()
      }
    }
  }

  companion object {
    private const val TAG = "TreeGlbGpu"
    const val LOW_POLY_TREE_GLB_ASSET = "low_poly_tree.glb"
    const val TREE_GLB_ALIAS_ASSET = "tree.glb"
    const val TARGET_TREE_HEIGHT_METERS = 7.8f
    const val DEFAULT_CULL_DISTANCE_UNITS = 120f
    const val LEAF_ALPHA_TEST = 0.50f
    const val MAX_FOREST_INSTANCES = 128

    fun preloadFromAssets(
      context: Context?,
      targetHeightMeters: Float = TARGET_TREE_HEIGHT_METERS,
    ): PreloadedTreeGlbData? {
      if (context == null) return null
      val names = listOf(LOW_POLY_TREE_GLB_ASSET, TREE_GLB_ALIAS_ASSET)
      val candidates =
        names.flatMap { cleanName ->
          listOf(
            cleanName,
            "assets/aistudio/$cleanName",
            "public/$cleanName",
            "public/assets/aistudio/$cleanName",
            "assets/$cleanName",
          )
        }.distinct()

      var bytes: ByteArray? = null
      var sourceLabel = LOW_POLY_TREE_GLB_ASSET
      for (name in candidates) {
        bytes = runCatching { context.assets.open(name).use { it.readBytes() } }.getOrNull()
        if (bytes != null) {
          sourceLabel = "asset://$name"
          break
        }
      }
      if (bytes == null) {
        val fileCandidates =
          names.flatMap { cleanName ->
            listOf(
              File(context.filesDir, cleanName),
              File(context.filesDir, "public/$cleanName"),
              File(context.filesDir, "public/assets/aistudio/$cleanName"),
            )
          }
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
        Log.i(TAG, "Tree GLB ($LOW_POLY_TREE_GLB_ASSET / $TREE_GLB_ALIAS_ASSET) not present in assets.")
        return null
      }

      return try {
        val parsed = GlbLoader.parseTreeGlbBytes(glbBytes = bytes, targetHeightMeters = targetHeightMeters)
        val texMaxDim = if (isEmulatorEnvironment()) 256 else 512
        val decodedBitmaps =
          parsed.images.mapIndexed { idx, img ->
            if (idx !in parsed.usedImageIndices || img.rawRgbaPixels != null) {
              null
            } else {
              val encoded = img.encodedBytes ?: return@mapIndexed null
              decodeSampledPowerOfTwoBitmap(encoded, maxDim = texMaxDim, preferArgb8888 = true, tag = TAG)
            }
          }
        PreloadedTreeGlbData(
          sourceLabel = sourceLabel,
          parsed = parsed,
          decodedBitmaps = decodedBitmaps,
        )
      } catch (t: Throwable) {
        Log.e(TAG, "Failed to preload tree GLB $sourceLabel", t)
        null
      }
    }

    fun uploadPreloaded(preloaded: PreloadedTreeGlbData): TreeGlbGpuModel? {
      return try {
        val parsed = preloaded.parsed
        val texIds =
          IntArray(parsed.images.size) { idx ->
            if (idx !in parsed.usedImageIndices) 0
            else uploadImageTexture(parsed.images[idx], preloaded.decodedBitmaps.getOrNull(idx))
          }
        val gpuMeshes =
          parsed.meshes.map { meshEntry ->
            val gpuParts =
              meshEntry.parts.map { part ->
                GpuTreePart(
                  mesh = Mesh(part.vertices, part.indices, isDynamic = false),
                  material = part.material,
                  textureId = texIds.getOrElse(part.material.baseColorImageIndex) { 0 },
                )
              }
            InstancedTreeMesh(
              name = meshEntry.name,
              isLeaf = meshEntry.isLeaf,
              parts = gpuParts,
            )
          }
        Log.i(
          TAG,
          "Uploaded tree GLB ${preloaded.sourceLabel}: meshes=${gpuMeshes.size}, ${parsed.totalTriangles} tris, textures=${parsed.usedImageIndices.size}",
        )
        TreeGlbGpuModel(
          instancedMeshes = gpuMeshes,
          textureIds = texIds,
          normalizedBounds = parsed.normalizedBounds,
          maxInstances = MAX_FOREST_INSTANCES,
        )
      } catch (t: Throwable) {
        preloaded.recycleBitmaps()
        Log.e(TAG, "Failed to upload preloaded tree GLB ${preloaded.sourceLabel}", t)
        null
      }
    }

    private fun uploadImageTexture(img: GlbImageData, preDecodedPot: Bitmap?): Int {
      val tex = IntArray(1)
      GLES20.glGenTextures(1, tex, 0)
      val texId = tex[0]
      if (texId == 0) return 0

      if (img.rawRgbaPixels != null && img.rawRgbaWidth > 0 && img.rawRgbaHeight > 0) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        val buf = ByteBuffer.allocateDirect(img.rawRgbaPixels.size).put(img.rawRgbaPixels)
        buf.position(0)
        GLES20.glTexImage2D(
          GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA,
          img.rawRgbaWidth, img.rawRgbaHeight, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buf,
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
          val texMaxDim = if (isEmulatorEnvironment()) 256 else 512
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

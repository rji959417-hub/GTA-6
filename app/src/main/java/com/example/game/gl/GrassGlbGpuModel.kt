package com.example.game.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import android.util.Log
import com.example.game.world.MaterialSurface
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.min

/**
 * GPU-backed OpenGL ES 2.0 renderer for multi-variant grass foliage `.glb` assets
 * (`grass.glb` and `simple_grass_chunks.glb`). Preserves each asset's original alpha-masked
 * textures and geometry intact as-is, with fast texture-state reuse for dense map-wide scattering.
 */
class GrassGlbGpuModel private constructor(
  private val variants: List<GpuGrassVariant>,
  private val textureIds: IntArray,
  val bundle: ParsedGrassGlbBundle,
) {
  private class GpuGrassPart(
    val mesh: Mesh,
    val material: GlbMaterialData,
    val textureId: Int,
  )

  private class GpuGrassVariant(
    val name: String,
    val parts: List<GpuGrassPart>,
  )

  private val colorBuf = FloatArray(3)
  private var lastBoundTexId: Int = -1

  val variantCount: Int
    get() = variants.size

  fun beginBatch(
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uAlpha: Int,
    uBaseTex: Int,
  ) {
    lastBoundTexId = -1
    GLES20.glDisable(GLES20.GL_CULL_FACE)
    GLES20.glUniform1i(uMaterialType, MaterialSurface.FOLIAGE.id)
    GLES20.glUniform1f(uEmissive, 0f)
    GLES20.glUniform1f(uMetallic, 0f)
    if (uAlpha >= 0) {
      GLES20.glUniform1f(uAlpha, 1.0f)
    }
    if (uBaseTex >= 0) {
      GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
      GLES20.glUniform1i(uBaseTex, 1)
    }
  }

  fun drawVariantInBatch(
    variantIndex: Int,
    modelMatrix: FloatArray,
    uModel: Int,
    uBaseColor: Int,
    uRoughness: Int,
    uUseBaseTex: Int,
  ) {
    if (variants.isEmpty()) return
    val variant = variants[variantIndex.mod(variants.size)]
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
    for (part in variant.parts) {
      val mat = part.material
      colorBuf[0] = mat.baseColor[0]
      colorBuf[1] = mat.baseColor[1]
      colorBuf[2] = mat.baseColor[2]
      GLES20.glUniform3fv(uBaseColor, 1, colorBuf, 0)
      GLES20.glUniform1f(uRoughness, mat.roughness.coerceIn(0.45f, 0.92f))

      val texId = part.textureId
      if (uUseBaseTex >= 0) {
        if (texId != 0) {
          if (lastBoundTexId != texId) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            lastBoundTexId = texId
          }
          GLES20.glUniform1f(uUseBaseTex, 1f)
        } else {
          GLES20.glUniform1f(uUseBaseTex, 0f)
        }
      }
      part.mesh.draw()
    }
  }

  fun endBatch(uUseBaseTex: Int) {
    if (uUseBaseTex >= 0) {
      GLES20.glUniform1f(uUseBaseTex, 0f)
      GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    }
    lastBoundTexId = -1
    GLES20.glEnable(GLES20.GL_CULL_FACE)
  }

  fun release() {
    variants.forEach { v -> v.parts.forEach { it.mesh.release() } }
    val valid = textureIds.filter { it != 0 }.toIntArray()
    if (valid.isNotEmpty()) {
      GLES20.glDeleteTextures(valid.size, valid, 0)
    }
  }

  class PreloadedGrassGlbData(
    val sourceLabel: String,
    val bundle: ParsedGrassGlbBundle,
    val decodedBitmaps: List<Bitmap?>,
  )

  companion object {
    private const val TAG = "GrassGlbGpu"
    const val GRASS_PATCH_GLB_ASSET = "grass.glb"
    const val SIMPLE_GRASS_CHUNKS_GLB_ASSET = "simple_grass_chunks.glb"

    fun normalizeKey(assetPath: String?): String =
      assetPath?.trimStart('/')?.lowercase()?.trim().orEmpty()

    fun preloadFromAssets(
      context: Context?,
      assetPath: String,
      isChunkPack: Boolean,
      targetMaxHorizontalMeters: Float = 3.1f,
    ): PreloadedGrassGlbData? {
      if (context == null) return null
      val cleanName = normalizeKey(assetPath)
      val candidates =
        listOf(
          cleanName,
          "assets/aistudio/$cleanName",
          "public/$cleanName",
          "public/assets/aistudio/$cleanName",
          "assets/$cleanName",
        ).distinct()

      var bytes: ByteArray? = null
      var sourceLabel = cleanName
      for (name in candidates) {
        bytes = runCatching { context.assets.open(name).use { it.readBytes() } }.getOrNull()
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
        Log.i(TAG, "Grass GLB $cleanName not present in assets.")
        return null
      }

      return try {
        val bundle =
          GlbLoader.parseGrassGlbBytes(
            glbBytes = bytes,
            isChunkPack = isChunkPack,
            targetMaxHorizontalMeters = targetMaxHorizontalMeters,
          )
        val texMaxDim = if (isEmulatorEnvironment()) 512 else 1024
        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val decodedBitmaps =
          bundle.images.mapIndexed { idx, img ->
            if (idx !in bundle.usedImageIndices || img.rawRgbaPixels != null) {
              null
            } else {
              val encoded = img.encodedBytes ?: return@mapIndexed null
              val decoded = BitmapFactory.decodeByteArray(encoded, 0, encoded.size, opts) ?: return@mapIndexed null
              val pot = ensurePowerOfTwo(decoded, maxDim = texMaxDim)
              if (pot !== decoded) decoded.recycle()
              pot
            }
          }
        PreloadedGrassGlbData(
          sourceLabel = sourceLabel,
          bundle = bundle,
          decodedBitmaps = decodedBitmaps,
        )
      } catch (t: Throwable) {
        Log.e(TAG, "Failed to preload grass GLB $sourceLabel", t)
        null
      }
    }

    fun uploadPreloaded(preloaded: PreloadedGrassGlbData): GrassGlbGpuModel? {
      return try {
        val bundle = preloaded.bundle
        val texIds =
          IntArray(bundle.images.size) { idx ->
            if (idx !in bundle.usedImageIndices) 0
            else uploadImageTexture(bundle.images[idx], preloaded.decodedBitmaps.getOrNull(idx))
          }
        val gpuVariants =
          bundle.variants.map { variant ->
            val gpuParts =
              variant.parts.map { part ->
                GpuGrassPart(
                  mesh = Mesh(part.vertices, part.indices, isDynamic = false),
                  material = part.material,
                  textureId = texIds.getOrElse(part.material.baseColorImageIndex) { 0 },
                )
              }
            GpuGrassVariant(variant.name, gpuParts)
          }
        Log.i(
          TAG,
          "Uploaded grass GLB ${preloaded.sourceLabel}: variants=${gpuVariants.size}, ${bundle.totalTriangles} tris, textures=${bundle.usedImageIndices.size}",
        )
        GrassGlbGpuModel(gpuVariants, texIds, bundle)
      } catch (t: Throwable) {
        Log.e(TAG, "Failed to upload preloaded grass GLB ${preloaded.sourceLabel}", t)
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
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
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
          val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
          val decoded = BitmapFactory.decodeByteArray(encoded, 0, encoded.size, opts) ?: run {
            GLES20.glDeleteTextures(1, tex, 0)
            return 0
          }
          val texMaxDim = if (isEmulatorEnvironment()) 512 else 1024
          val scaled = ensurePowerOfTwo(decoded, maxDim = texMaxDim)
          if (scaled !== decoded) decoded.recycle()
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

    private fun ensurePowerOfTwo(src: Bitmap, maxDim: Int): Bitmap {
      val potW = nearestPow2(min(src.width, maxDim))
      val potH = nearestPow2(min(src.height, maxDim))
      return if (src.width == potW && src.height == potH) src
      else Bitmap.createScaledBitmap(src, potW, potH, true)
    }

    private fun nearestPow2(n: Int): Int {
      var p = 1
      while (p < n && p < 1024) p = p shl 1
      return p.coerceIn(1, 1024)
    }
  }
}

package com.example.game.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Log
import com.example.game.world.MaterialSurface
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.min

/**
 * GPU-backed OpenGL ES 2.0 renderer for multi-material architectural `.glb` landmarks
 * (`abandoned_factory.glb`, `sewing_factory.glb`) with lazy bitmap decoding limited to
 * actively referenced textures, opaque lit rendering, translucent glass pass, and shadow casting.
 */
class BuildingGlbGpuModel private constructor(
  private val opaqueParts: List<GpuBuildingPart>,
  private val translucentParts: List<GpuBuildingPart>,
  private val textureIds: IntArray,
  val stats: ParsedBuildingGlbModel,
) {
  private class GpuBuildingPart(
    val mesh: Mesh,
    val material: GlbMaterialData,
    val textureId: Int,
  )

  private val mvpBuf = FloatArray(16)
  private val colorBuf = FloatArray(3)

  val hasTranslucentParts: Boolean
    get() = translucentParts.isNotEmpty()

  fun drawLit(
    modelMatrix: FloatArray,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
    uAlpha: Int,
    uUseBaseTex: Int,
    uBaseTex: Int,
    isAircraft: Boolean = false,
  ) {
    if (opaqueParts.isEmpty()) return
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
    for (part in opaqueParts) {
      val mat = part.material
      colorBuf[0] = mat.baseColor[0]
      colorBuf[1] = mat.baseColor[1]
      colorBuf[2] = mat.baseColor[2]

      val hasTex = part.textureId != 0
      if (uUseBaseTex >= 0 && uBaseTex >= 0) {
        if (hasTex) {
          GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
          GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, part.textureId)
          GLES20.glUniform1i(uBaseTex, 1)
          GLES20.glUniform1f(uUseBaseTex, 1f)
        } else {
          GLES20.glUniform1f(uUseBaseTex, 0f)
        }
      }

      val isMetal = mat.metallic >= 0.45f
      GLES20.glUniform3fv(uBaseColor, 1, colorBuf, 0)
      GLES20.glUniform1i(
        uMaterialType,
        when {
          isAircraft -> MaterialSurface.CAR_PAINT.id
          isMetal -> MaterialSurface.SLATE.id
          else -> MaterialSurface.STUCCO.id
        },
      )
      GLES20.glUniform1f(uEmissive, mat.emissive)
      GLES20.glUniform1f(
        uMetallic,
        if (isAircraft) mat.metallic.coerceIn(0.22f, 0.72f) else mat.metallic.coerceIn(0.02f, 0.78f),
      )
      GLES20.glUniform1f(
        uRoughness,
        when {
          isAircraft -> mat.roughness.coerceIn(0.16f, 0.54f)
          isMetal -> mat.roughness.coerceIn(0.24f, 0.84f)
          else -> mat.roughness.coerceIn(0.56f, 0.94f)
        },
      )
      if (uAlpha >= 0) {
        GLES20.glUniform1f(uAlpha, 1.0f)
      }

      if (mat.doubleSided) GLES20.glDisable(GLES20.GL_CULL_FACE)
      part.mesh.draw()
      if (mat.doubleSided) GLES20.glEnable(GLES20.GL_CULL_FACE)
    }

    if (uUseBaseTex >= 0) {
      GLES20.glUniform1f(uUseBaseTex, 0f)
      GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    }
  }

  fun drawTranslucent(
    modelMatrix: FloatArray,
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
    if (translucentParts.isEmpty()) return
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
    for (part in translucentParts) {
      val mat = part.material
      colorBuf[0] = mat.baseColor[0]
      colorBuf[1] = mat.baseColor[1]
      colorBuf[2] = mat.baseColor[2]

      val hasTex = part.textureId != 0
      if (uUseBaseTex >= 0 && uBaseTex >= 0) {
        if (hasTex) {
          GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
          GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, part.textureId)
          GLES20.glUniform1i(uBaseTex, 1)
          GLES20.glUniform1f(uUseBaseTex, 1f)
        } else {
          GLES20.glUniform1f(uUseBaseTex, 0f)
        }
      }

      GLES20.glUniform3fv(uBaseColor, 1, colorBuf, 0)
      GLES20.glUniform1i(uMaterialType, MaterialSurface.GLASS.id)
      GLES20.glUniform1f(uEmissive, mat.emissive)
      GLES20.glUniform1f(uMetallic, 0.72f)
      GLES20.glUniform1f(uRoughness, 0.14f)
      if (uAlpha >= 0) {
        GLES20.glUniform1f(uAlpha, mat.baseColor.getOrElse(3) { 0.36f }.coerceIn(0.22f, 0.78f))
      }

      if (mat.doubleSided) GLES20.glDisable(GLES20.GL_CULL_FACE)
      part.mesh.draw()
      if (mat.doubleSided) GLES20.glEnable(GLES20.GL_CULL_FACE)
    }

    if (uUseBaseTex >= 0) {
      GLES20.glUniform1f(uUseBaseTex, 0f)
      GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    }
  }

  fun drawShadow(
    modelMatrix: FloatArray,
    lightViewProjMat: FloatArray,
    uLightMvp: Int,
  ) {
    if (opaqueParts.isEmpty()) return
    Matrix.multiplyMM(mvpBuf, 0, lightViewProjMat, 0, modelMatrix, 0)
    GLES20.glUniformMatrix4fv(uLightMvp, 1, false, mvpBuf, 0)
    for (part in opaqueParts) {
      if (part.material.doubleSided) GLES20.glDisable(GLES20.GL_CULL_FACE)
      part.mesh.draw()
      if (part.material.doubleSided) GLES20.glEnable(GLES20.GL_CULL_FACE)
    }
  }

  fun release() {
    opaqueParts.forEach { it.mesh.release() }
    translucentParts.forEach { it.mesh.release() }
    val valid = textureIds.filter { it != 0 }.toIntArray()
    if (valid.isNotEmpty()) {
      GLES20.glDeleteTextures(valid.size, valid, 0)
    }
  }

  class PreloadedBuildingGlbData(
    val sourceLabel: String,
    val parsed: ParsedBuildingGlbModel,
    val decodedBitmaps: List<Bitmap?>,
  ) {
    fun recycleBitmaps() {
      decodedBitmaps.forEach { bmp ->
        if (bmp != null && !bmp.isRecycled) bmp.recycle()
      }
    }
  }

  companion object {
    private const val TAG = "BuildingGlbGpu"
    const val ABANDONED_FACTORY_GLB_ASSET = "abandoned_factory.glb"
    const val SEWING_FACTORY_GLB_ASSET = "sewing_factory.glb"
    const val AIR_FORCE_ONE_GLB_ASSET = "air_force_one.glb"
    const val LOW_POLY_CITY_V2_GLB_ASSET = "low_poly_city_v2.glb"
    const val PACK_15_BUILDING_GLB_ASSET = "pack_-_low_poly_-_15_building.glb"
    const val TARGET_AIR_FORCE_ONE_LENGTH_METERS = 28.0f
    const val TARGET_SEWING_FACTORY_SPAN_METERS = 44.0f
    const val TARGET_ABANDONED_FACTORY_SPAN_METERS = 60.0f
    const val TARGET_LOW_POLY_CITY_V2_SPAN_METERS = 420.0f
    const val TARGET_PACK_15_BUILDING_SPAN_METERS = 224.0f
    const val PACK15_HOUSE_PREFIX = "pack15_house_"
    const val CITYV2_HOUSE_PREFIX = "cityv2_house_"

    /**
     * Exact 15 disjoint buildings extracted directly from `pack_-_low_poly_-_15_building.glb`
     * (post-node world XZ bounds). Each building is standalone, centered, grounded at y=0,
     * and scaled to realistic playable Battle Royale proportions.
     */
    val PACK15_HOUSE_SUBVOLUMES: List<GlbLoader.GlbSubVolumeSpec> =
      listOf(
        GlbLoader.GlbSubVolumeSpec("pack15_house_0", 34.5f, 59.5f, 4.0f, 46.5f, 34f),
        GlbLoader.GlbSubVolumeSpec("pack15_house_1", 34.5f, 59.5f, -19.5f, 2.5f, 26f),
        GlbLoader.GlbSubVolumeSpec("pack15_house_2", -39.5f, -2.5f, -66.5f, -41.5f, 32f),
        GlbLoader.GlbSubVolumeSpec("pack15_house_3", -1.5f, 38.5f, -66.5f, -41.5f, 32f),
        GlbLoader.GlbSubVolumeSpec("pack15_house_4", -30.5f, -8.5f, 5.5f, 24.5f, 24f),
        GlbLoader.GlbSubVolumeSpec("pack15_house_5", 34.5f, 59.5f, -40.5f, -22.5f, 26f),
        GlbLoader.GlbSubVolumeSpec("pack15_house_6", -40.5f, 0.5f, -40.5f, -17.5f, 32f),
        GlbLoader.GlbSubVolumeSpec("pack15_house_7", -5.5f, 13.5f, 19.5f, 34.5f, 22f),
        GlbLoader.GlbSubVolumeSpec("pack15_house_8", -27.5f, -6.5f, 25.5f, 42.5f, 23f),
        GlbLoader.GlbSubVolumeSpec("pack15_house_9", 5.5f, 33.5f, -40.5f, -17.5f, 28f),
        GlbLoader.GlbSubVolumeSpec("pack15_house_10", -36.5f, -10.5f, -16.5f, 4.5f, 26f),
        GlbLoader.GlbSubVolumeSpec("pack15_house_11", -9.5f, 15.5f, -16.5f, 2.5f, 24f),
        GlbLoader.GlbSubVolumeSpec("pack15_house_12", 14.5f, 33.5f, 13.5f, 40.5f, 26f),
        GlbLoader.GlbSubVolumeSpec("pack15_house_13", 16.5f, 33.5f, -16.5f, 8.5f, 24f),
        GlbLoader.GlbSubVolumeSpec("pack15_house_14", -7.5f, 13.5f, 3.5f, 18.5f, 22f),
      )

    /**
     * Top 10 standalone architectural house/block clusters extracted directly from `low_poly_city_v2.glb`
     * with `minTriangleMaxY = 0.028f` to cleanly strip the global road sheet so each cluster sits flush on Nextera terrain.
     */
    val CITYV2_HOUSE_SUBVOLUMES: List<GlbLoader.GlbSubVolumeSpec> =
      listOf(
        GlbLoader.GlbSubVolumeSpec("cityv2_house_0", -6.72f, -3.45f, 3.43f, 6.57f, 38f, minTriangleMaxY = 0.028f),
        GlbLoader.GlbSubVolumeSpec("cityv2_house_1", 3.45f, 6.55f, 3.25f, 6.57f, 36f, minTriangleMaxY = 0.028f),
        GlbLoader.GlbSubVolumeSpec("cityv2_house_2", 3.45f, 7.05f, -6.55f, -3.26f, 38f, minTriangleMaxY = 0.028f),
        GlbLoader.GlbSubVolumeSpec("cityv2_house_3", -7.05f, -3.25f, -6.55f, -3.25f, 38f, minTriangleMaxY = 0.028f),
        GlbLoader.GlbSubVolumeSpec("cityv2_house_4", -3.05f, -0.43f, 3.45f, 7.05f, 36f, minTriangleMaxY = 0.028f),
        GlbLoader.GlbSubVolumeSpec("cityv2_house_5", 0.43f, 2.55f, -6.55f, -3.58f, 34f, minTriangleMaxY = 0.028f),
        GlbLoader.GlbSubVolumeSpec("cityv2_house_6", 0.43f, 2.55f, 3.43f, 6.55f, 34f, minTriangleMaxY = 0.028f),
        GlbLoader.GlbSubVolumeSpec("cityv2_house_7", -2.57f, -0.45f, -6.55f, -3.65f, 34f, minTriangleMaxY = 0.028f),
        GlbLoader.GlbSubVolumeSpec("cityv2_house_8", -2.75f, -0.43f, 0.45f, 2.55f, 32f, minTriangleMaxY = 0.028f),
        GlbLoader.GlbSubVolumeSpec("cityv2_house_9", 0.43f, 2.57f, -2.55f, -0.58f, 32f, minTriangleMaxY = 0.028f),
      )

    fun normalizeKey(assetPath: String?): String {
      val clean = assetPath?.trimStart('/')?.lowercase()?.trim().orEmpty()
      return if (clean == "abandoned_factory-1.glb") ABANDONED_FACTORY_GLB_ASSET else clean
    }

    fun preloadSplitBuildingsFromAssets(
      context: Context?,
      sourceAssetPath: String,
      subVolumes: List<GlbLoader.GlbSubVolumeSpec>,
    ): Map<String, PreloadedBuildingGlbData> {
      if (context == null || subVolumes.isEmpty()) return emptyMap()
      val cleanName = normalizeKey(sourceAssetPath)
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
        Log.i(TAG, "Split Building GLB source $cleanName not present in assets.")
        return emptyMap()
      }

      return try {
        val parsedMap =
          GlbLoader.parseBuildingGlbSubVolumes(
            glbBytes = bytes,
            subVolumes = subVolumes,
            preserveYUp = true,
            forceDoubleSided = true,
          )
        val out = LinkedHashMap<String, PreloadedBuildingGlbData>(parsedMap.size)
        for ((id, parsed) in parsedMap) {
          out[normalizeKey(id)] =
            PreloadedBuildingGlbData(
              sourceLabel = "$sourceLabel#$id",
              parsed = parsed,
              // Keep decodedBitmaps empty so each split building safely decodes on GPU upload without shared recycle races
              decodedBitmaps = emptyList(),
            )
        }
        Log.i(TAG, "Preloaded ${out.size} split GLB buildings from $sourceLabel")
        out
      } catch (t: Throwable) {
        Log.e(TAG, "Failed to preload split buildings from $sourceLabel", t)
        emptyMap()
      }
    }

    fun preloadFromAssets(
      context: Context?,
      assetPath: String,
      targetMaxHorizontalMeters: Float = 26f,
      preserveYUp: Boolean = false,
      forceDoubleSided: Boolean = false,
    ): PreloadedBuildingGlbData? {
      if (context == null) return null
      val cleanName = normalizeKey(assetPath)
      val nameVariants =
        if (cleanName == ABANDONED_FACTORY_GLB_ASSET) {
          listOf(ABANDONED_FACTORY_GLB_ASSET, "abandoned_factory-1.glb")
        } else {
          listOf(cleanName)
        }

      var bytes: ByteArray? = null
      var sourceLabel = cleanName
      outer@ for (variant in nameVariants) {
        val candidates =
          listOf(
            variant,
            "assets/aistudio/$variant",
            "public/$variant",
            "public/assets/aistudio/$variant",
            "assets/$variant",
          ).distinct()
        for (name in candidates) {
          bytes = runCatching { context.assets.open(name).use { it.readBytes() } }.getOrNull()
          if (bytes != null) {
            sourceLabel = "asset://$name"
            break@outer
          }
        }
        val fileCandidates =
          listOf(
            File(context.filesDir, variant),
            File(context.filesDir, "public/$variant"),
            File(context.filesDir, "public/assets/aistudio/$variant"),
          )
        for (f in fileCandidates) {
          if (f.isFile && f.canRead()) {
            bytes = runCatching { f.readBytes() }.getOrNull()
            if (bytes != null) {
              sourceLabel = f.absolutePath
              break@outer
            }
          }
        }
      }

      if (bytes == null) {
        Log.i(TAG, "Building GLB $cleanName not present in assets.")
        return null
      }

      return try {
        val isCityPack =
          cleanName == LOW_POLY_CITY_V2_GLB_ASSET || cleanName == PACK_15_BUILDING_GLB_ASSET
        val parsed =
          GlbLoader.parseBuildingGlbBytes(
            glbBytes = bytes,
            targetMaxHorizontalMeters = targetMaxHorizontalMeters,
            preserveYUp = preserveYUp || isCityPack,
            forceDoubleSided = forceDoubleSided || isCityPack,
          )
        val texMaxDim =
          when {
            cleanName == AIR_FORCE_ONE_GLB_ASSET -> 1024
            isEmulatorEnvironment() -> 512
            isCityPack -> 1024
            else -> 1024
          }
        val decodedBitmaps =
          parsed.images.mapIndexed { idx, img ->
            if (idx !in parsed.usedImageIndices || img.rawRgbaPixels != null) {
              null
            } else {
              val encoded = img.encodedBytes ?: return@mapIndexed null
              val bmp = decodeSampledPowerOfTwoBitmap(encoded, maxDim = texMaxDim, preferArgb8888 = true, tag = TAG)
              if (bmp != null && cleanName == AIR_FORCE_ONE_GLB_ASSET) {
                LiveryTexturePainter.customizeAirForceOneBitmap(bmp, idx)
              } else {
                bmp
              }
            }
          }
        PreloadedBuildingGlbData(
          sourceLabel = sourceLabel,
          parsed = parsed,
          decodedBitmaps = decodedBitmaps,
        )
      } catch (t: Throwable) {
        Log.e(TAG, "Failed to preload building GLB $sourceLabel", t)
        null
      }
    }

    fun uploadPreloaded(preloaded: PreloadedBuildingGlbData): BuildingGlbGpuModel? {
      return try {
        val parsed = preloaded.parsed
        val isSplitHouse =
          preloaded.sourceLabel.contains("#pack15_house_") ||
            preloaded.sourceLabel.contains("#cityv2_house_")
        val fallbackMaxDim =
          when {
            isSplitHouse -> if (isEmulatorEnvironment()) 256 else 512
            isEmulatorEnvironment() -> 512
            else -> 1024
          }
        val texIds =
          IntArray(parsed.images.size) { idx ->
            if (idx !in parsed.usedImageIndices) 0
            else uploadImageTexture(parsed.images[idx], preloaded.decodedBitmaps.getOrNull(idx), fallbackMaxDim)
          }
        val opaque = ArrayList<GpuBuildingPart>(parsed.parts.size)
        val translucent = ArrayList<GpuBuildingPart>()
        for (part in parsed.parts) {
          val gpuPart =
            GpuBuildingPart(
              mesh = Mesh(part.vertices, part.indices, isDynamic = false),
              material = part.material,
              textureId = texIds.getOrElse(part.material.baseColorImageIndex) { 0 },
            )
          val alpha = part.material.baseColor.getOrElse(3) { 1f }
          if (alpha < 0.85f) {
            translucent.add(gpuPart)
          } else {
            opaque.add(gpuPart)
          }
        }
        Log.i(
          TAG,
          "Uploaded building GLB ${preloaded.sourceLabel}: opaque=${opaque.size}, glass=${translucent.size}, ${parsed.totalTriangles} tris",
        )
        // Release CPU vertex/index buffers and raw image byte arrays immediately after GPU upload
        val compactStats =
          ParsedBuildingGlbModel(
            parts = emptyList(),
            images = emptyList(),
            usedImageIndices = emptySet(),
            normalizedBounds = parsed.normalizedBounds,
            appliedScale = parsed.appliedScale,
          )
        BuildingGlbGpuModel(opaque, translucent, texIds, compactStats)
      } catch (t: Throwable) {
        preloaded.recycleBitmaps()
        Log.e(TAG, "Failed to upload preloaded building GLB ${preloaded.sourceLabel}", t)
        null
      }
    }

    private fun uploadImageTexture(img: GlbImageData, preDecodedPot: Bitmap?, fallbackMaxDim: Int): Int {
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
          val scaled =
            decodeSampledPowerOfTwoBitmap(encoded, maxDim = fallbackMaxDim, preferArgb8888 = true, tag = TAG) ?: run {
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

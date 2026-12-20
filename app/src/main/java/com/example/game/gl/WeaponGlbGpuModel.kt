package com.example.game.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Log
import com.example.game.state.WeaponSpecConfig
import com.example.game.world.MaterialSurface
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.min

/**
 * GPU-backed OpenGL ES 2.0 renderer for rigid 3D firearm `.glb` models
 * (AK-15 K, Colt M4A1, M416 Arcane) used in hero hand sockets, lobby preview, and world loot drops.
 */
class WeaponGlbGpuModel private constructor(
  private val gpuParts: List<GpuWeaponPart>,
  private val textureIds: IntArray,
  val stats: ParsedWeaponGlbModel,
) {
  private class GpuWeaponPart(
    val mesh: Mesh,
    val material: GlbMaterialData,
    val textureId: Int,
  )

  private val mvpBuf = FloatArray(16)
  private val colorBuf = FloatArray(3)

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
    extraEmissive: Float = 0f,
  ) {
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
    for (part in gpuParts) {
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
      GLES20.glUniform1i(uMaterialType, MaterialSurface.SLATE.id)
      GLES20.glUniform1f(uEmissive, mat.emissive + extraEmissive)
      GLES20.glUniform1f(uMetallic, mat.metallic.coerceIn(0.25f, 0.92f))
      GLES20.glUniform1f(uRoughness, mat.roughness.coerceIn(0.14f, 0.72f))
      if (uAlpha >= 0) {
        GLES20.glUniform1f(uAlpha, mat.baseColor.getOrElse(3) { 1f }.coerceIn(0.4f, 1f))
      }

      if (mat.doubleSided) GLES20.glDisable(GLES20.GL_CULL_FACE)
      part.mesh.draw()
      if (mat.doubleSided) GLES20.glEnable(GLES20.GL_CULL_FACE)
    }

    if (uUseBaseTex >= 0) {
      GLES20.glUniform1f(uUseBaseTex, 0f)
      GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    }
    if (uAlpha >= 0) {
      GLES20.glUniform1f(uAlpha, 1.0f)
    }
  }

  fun drawShadow(
    modelMatrix: FloatArray,
    lightViewProjMat: FloatArray,
    uLightMvp: Int,
  ) {
    Matrix.multiplyMM(mvpBuf, 0, lightViewProjMat, 0, modelMatrix, 0)
    GLES20.glUniformMatrix4fv(uLightMvp, 1, false, mvpBuf, 0)
    for (part in gpuParts) {
      part.mesh.draw()
    }
  }

  fun release() {
    gpuParts.forEach { it.mesh.release() }
    val valid = textureIds.filter { it != 0 }.toIntArray()
    if (valid.isNotEmpty()) {
      GLES20.glDeleteTextures(valid.size, valid, 0)
    }
  }

  class PreloadedWeaponGlbData(
    val sourceLabel: String,
    val parsed: ParsedWeaponGlbModel,
    val decodedBitmaps: List<Bitmap?>,
  ) {
    fun recycleBitmaps() {
      decodedBitmaps.forEach { bmp ->
        if (bmp != null && !bmp.isRecycled) bmp.recycle()
      }
    }
  }

  companion object {
    private const val TAG = "WeaponGlbGpu"
    const val AK47_GLB_ASSET = "ak_47_assault_rifle.glb"
    const val HK_G3_GLB_ASSET = "low-poly_hk_g3.glb"
    const val RPK_16_GLB_ASSET = "low-poly_rpk-16.glb"
    const val M60_GLB_ASSET = "m60_machine_gun.glb"
    const val MP5_GLB_ASSET = "mp5_submachine_gun.glb"
    const val MP40_GLB_ASSET = "mp_40_submachine_gun.glb"
    const val PP19_BIZON_GLB_ASSET = "pp-19_bizon.glb"
    const val SUBMACHINE_GUN_GLB_ASSET = "submachine_gun.glb"
    const val TOMMY_GUN_GLB_ASSET = "tommy_gun.glb"
    const val TACTICAL_TOMMY_GLB_ASSET = "tactical_tommy_gun.glb"
    const val CLASSIC_GUN_GLB_ASSET = "gun.glb"
    const val TARGET_RIFLE_LENGTH_METERS = 0.86f

    data class GunGlbSpec(
      val assetPath: String,
      val targetLengthMeters: Float,
    )

    val ALL_GUN_SPECS: List<GunGlbSpec> =
      listOf(
        GunGlbSpec(AK47_GLB_ASSET, WeaponSpecConfig.byAssetPath(AK47_GLB_ASSET)?.lengthM ?: 0.95f),
        GunGlbSpec(HK_G3_GLB_ASSET, WeaponSpecConfig.byAssetPath(HK_G3_GLB_ASSET)?.lengthM ?: 1.02f),
        GunGlbSpec(RPK_16_GLB_ASSET, WeaponSpecConfig.byAssetPath(RPK_16_GLB_ASSET)?.lengthM ?: 0.95f),
        GunGlbSpec(M60_GLB_ASSET, WeaponSpecConfig.byAssetPath(M60_GLB_ASSET)?.lengthM ?: 1.10f),
        GunGlbSpec(MP5_GLB_ASSET, WeaponSpecConfig.byAssetPath(MP5_GLB_ASSET)?.lengthM ?: 0.68f),
        GunGlbSpec(MP40_GLB_ASSET, WeaponSpecConfig.byAssetPath(MP40_GLB_ASSET)?.lengthM ?: 0.63f),
        GunGlbSpec(PP19_BIZON_GLB_ASSET, WeaponSpecConfig.byAssetPath(PP19_BIZON_GLB_ASSET)?.lengthM ?: 0.70f),
        GunGlbSpec(SUBMACHINE_GUN_GLB_ASSET, WeaponSpecConfig.byAssetPath(SUBMACHINE_GUN_GLB_ASSET)?.lengthM ?: 0.32f),
        GunGlbSpec(TOMMY_GUN_GLB_ASSET, WeaponSpecConfig.byAssetPath(TOMMY_GUN_GLB_ASSET)?.lengthM ?: 0.85f),
        GunGlbSpec(TACTICAL_TOMMY_GLB_ASSET, WeaponSpecConfig.byAssetPath(TACTICAL_TOMMY_GLB_ASSET)?.lengthM ?: 0.85f),
        GunGlbSpec(CLASSIC_GUN_GLB_ASSET, WeaponSpecConfig.byAssetPath(CLASSIC_GUN_GLB_ASSET)?.lengthM ?: 0.85f),
      )

    fun targetLengthFor(assetPath: String?): Float {
      val key = normalizeKey(assetPath)
      return ALL_GUN_SPECS.firstOrNull { normalizeKey(it.assetPath) == key }?.targetLengthMeters
        ?: TARGET_RIFLE_LENGTH_METERS
    }

    fun normalizeKey(assetPath: String?): String =
      assetPath?.trimStart('/')?.lowercase()?.trim().orEmpty()

    fun preloadFromAssets(
      context: Context?,
      assetPath: String,
      targetLengthMeters: Float = 0.84f,
    ): PreloadedWeaponGlbData? {
      if (context == null) return null
      val cleanName = assetPath.trimStart('/')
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
        Log.i(TAG, "Weapon GLB $cleanName not present in assets.")
        return null
      }

      return try {
        val modelSpec = WeaponSpecConfig.byAssetPath(assetPath)
        val parsed =
          GlbLoader.parseWeaponGlbBytes(
            bytes,
            targetLengthMeters = modelSpec?.lengthM ?: targetLengthMeters,
            modelSpec = modelSpec,
          )
        val texMaxDim = if (isEmulatorEnvironment()) 256 else 512
        val decodedBitmaps =
          parsed.images.map { img ->
            if (img.rawRgbaPixels != null) null
            else {
              val encoded = img.encodedBytes ?: return@map null
              decodeSampledPowerOfTwoBitmap(encoded, maxDim = texMaxDim, preferArgb8888 = true, tag = TAG)
            }
          }
        PreloadedWeaponGlbData(
          sourceLabel = sourceLabel,
          parsed = parsed,
          decodedBitmaps = decodedBitmaps,
        )
      } catch (t: Throwable) {
        Log.e(TAG, "Failed to preload weapon GLB $sourceLabel", t)
        null
      }
    }

    fun uploadPreloaded(preloaded: PreloadedWeaponGlbData): WeaponGlbGpuModel? {
      return try {
        val parsed = preloaded.parsed
        val texIds =
          IntArray(parsed.images.size) { idx ->
            uploadImageTexture(parsed.images[idx], preloaded.decodedBitmaps.getOrNull(idx))
          }
        val gpuParts =
          parsed.parts.map { part ->
            GpuWeaponPart(
              mesh = Mesh(part.vertices, part.indices, isDynamic = false),
              material = part.material,
              textureId = texIds.getOrElse(part.material.baseColorImageIndex) { 0 },
            )
          }
        Log.i(
          TAG,
          "Uploaded weapon GLB ${preloaded.sourceLabel}: ${parsed.parts.size} parts, ${parsed.totalTriangles} tris",
        )
        // Release CPU mesh/image buffers immediately after GPU upload
        val compactStats = parsed.copy(parts = emptyList(), images = emptyList())
        WeaponGlbGpuModel(gpuParts, texIds, compactStats)
      } catch (t: Throwable) {
        preloaded.recycleBitmaps()
        Log.e(TAG, "Failed to upload preloaded weapon GLB ${preloaded.sourceLabel}", t)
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

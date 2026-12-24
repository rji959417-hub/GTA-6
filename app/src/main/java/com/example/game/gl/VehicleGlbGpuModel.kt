package com.example.game.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Log
import com.example.game.state.CarSkin
import com.example.game.world.MaterialSurface
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.min

/**
 * GPU-backed OpenGL ES 2.0 renderer for multi-part rigid vehicle GLBs (such as `2019_bugatti_divo.glb`),
 * with live wheel steering/spinning around per-wheel pivots, PBR textures, brake/headlight glow,
 * and CarSkin tint customization.
 */
class VehicleGlbGpuModel private constructor(
  private val gpuParts: List<GpuVehiclePart>,
  private val textureIds: IntArray,
  val stats: ParsedVehicleGlbModel,
) {
  private class GpuVehiclePart(
    val mesh: Mesh,
    val material: GlbMaterialData,
    val textureId: Int,
    val role: VehiclePartRole,
    val pivotX: Float,
    val pivotY: Float,
    val pivotZ: Float,
  )

  private val partMat = FloatArray(16)
  private val localWheelMat = FloatArray(16)
  private val colorBuf = FloatArray(3)
  private val mvpBuf = FloatArray(16)

  fun drawLit(
    baseMatrix: FloatArray,
    steerDeg: Float,
    spinDeg: Float,
    isBraking: Boolean,
    headGlow: Float,
    carSkin: CarSkin,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
    uAlpha: Int,
    uUseBaseTex: Int,
    uBaseTex: Int,
    hideShellForInterior: Boolean = false,
    blendGlass: Boolean = true,
  ) {
    val hasCustomSkin = carSkin != CarSkin.FACTORY_DEFAULT
    val customBody = carSkin.bodyColor
    val customTrim = carSkin.trimColor

    var hasDeferredGlass = false

    fun renderPart(part: GpuVehiclePart, isGlassPass: Boolean) {
      val role = part.role
      if (role.isWheel) {
        Matrix.setIdentityM(localWheelMat, 0)
        Matrix.translateM(localWheelMat, 0, part.pivotX, part.pivotY, part.pivotZ)
        if (role.isFrontWheel) {
          Matrix.rotateM(localWheelMat, 0, steerDeg, 0f, 1f, 0f)
        }
        Matrix.rotateM(localWheelMat, 0, spinDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(partMat, 0, baseMatrix, 0, localWheelMat, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, partMat, 0)
      } else {
        GLES20.glUniformMatrix4fv(uModel, 1, false, baseMatrix, 0)
      }

      val mat = part.material
      val overridePaint = hasCustomSkin && role == VehiclePartRole.BODY_PAINT && customBody != null
      val overrideTrim = hasCustomSkin && role == VehiclePartRole.TRIM_CARBON && customTrim != null

      if (overridePaint && customBody != null) {
        colorBuf[0] = customBody[0]
        colorBuf[1] = customBody[1]
        colorBuf[2] = customBody[2]
      } else if (overrideTrim && customTrim != null) {
        colorBuf[0] = customTrim[0]
        colorBuf[1] = customTrim[1]
        colorBuf[2] = customTrim[2]
      } else {
        colorBuf[0] = mat.baseColor[0]
        colorBuf[1] = mat.baseColor[1]
        colorBuf[2] = mat.baseColor[2]
      }

      var emissiveVal = mat.emissive
      var matType = MaterialSurface.CAR_PAINT.id
      var metallicVal = mat.metallic
      var roughnessVal = mat.roughness
      var alphaVal = mat.baseColor[3].coerceIn(0.35f, 1.0f)

      when (role) {
        VehiclePartRole.HEADLIGHT -> {
          matType = MaterialSurface.EMISSIVE.id
          emissiveVal = maxOf(emissiveVal, headGlow)
        }
        VehiclePartRole.TAILLIGHT -> {
          matType = MaterialSurface.EMISSIVE.id
          emissiveVal = maxOf(emissiveVal, if (isBraking) 1.55f else 0.65f)
        }
        VehiclePartRole.GLASS -> {
          matType = MaterialSurface.WATER.id
          metallicVal = 0.72f
          roughnessVal = 0.08f
          alphaVal = 0.36f
        }
        VehiclePartRole.TRIM_CARBON -> {
          matType = MaterialSurface.SLATE.id
          metallicVal = if (hasCustomSkin) carSkin.metallic else mat.metallic.coerceIn(0.12f, 0.65f)
          roughnessVal = if (hasCustomSkin) carSkin.roughness else mat.roughness.coerceIn(0.18f, 0.58f)
        }
        VehiclePartRole.BODY_PAINT -> {
          matType = MaterialSurface.CAR_PAINT.id
          metallicVal =
            if (hasCustomSkin) carSkin.metallic
            else if (part.textureId != 0) mat.metallic.coerceIn(0.08f, 0.55f)
            else mat.metallic.coerceIn(0.18f, 0.72f)
          roughnessVal =
            if (hasCustomSkin) carSkin.roughness
            else mat.roughness.coerceIn(0.14f, 0.45f)
        }
        VehiclePartRole.WHEEL_FL,
        VehiclePartRole.WHEEL_FR,
        VehiclePartRole.WHEEL_RL,
        VehiclePartRole.WHEEL_RR,
        VehiclePartRole.STEERING_WHEEL -> {
          matType = MaterialSurface.SLATE.id
          metallicVal = mat.metallic.coerceIn(0.10f, 0.80f)
          roughnessVal = mat.roughness.coerceIn(0.18f, 0.75f)
        }
      }

      val hasTex = part.textureId != 0 && !overridePaint && !overrideTrim && !isGlassPass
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

      if (isGlassPass) {
        // Subtle cool-tinted smoked glass so the seated driver & dashboard read clearly from outside
        colorBuf[0] = 0.08f
        colorBuf[1] = 0.13f
        colorBuf[2] = 0.19f
      }

      GLES20.glUniform3fv(uBaseColor, 1, colorBuf, 0)
      GLES20.glUniform1i(uMaterialType, matType)
      GLES20.glUniform1f(uEmissive, emissiveVal)
      GLES20.glUniform1f(uMetallic, metallicVal)
      GLES20.glUniform1f(uRoughness, roughnessVal)
      if (uAlpha >= 0) {
        GLES20.glUniform1f(uAlpha, alphaVal)
      }

      if (mat.doubleSided || isGlassPass) {
        GLES20.glDisable(GLES20.GL_CULL_FACE)
      }
      part.mesh.draw()
      if (mat.doubleSided || isGlassPass) {
        GLES20.glEnable(GLES20.GL_CULL_FACE)
      }
    }

    for (part in gpuParts) {
      val role = part.role
      if (hideShellForInterior && !role.isWheel) continue
      if (role == VehiclePartRole.GLASS && blendGlass) {
        hasDeferredGlass = true
        continue
      }
      renderPart(part, isGlassPass = false)
    }

    if (hasDeferredGlass && !hideShellForInterior && blendGlass) {
      GLES20.glEnable(GLES20.GL_BLEND)
      GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
      GLES20.glDepthMask(false)
      for (part in gpuParts) {
        if (part.role == VehiclePartRole.GLASS) {
          renderPart(part, isGlassPass = true)
        }
      }
      GLES20.glDepthMask(true)
      GLES20.glDisable(GLES20.GL_BLEND)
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
    baseMatrix: FloatArray,
    lightViewProjMat: FloatArray,
    steerDeg: Float,
    spinDeg: Float,
    uLightMvp: Int,
  ) {
    for (part in gpuParts) {
      if (part.role == VehiclePartRole.GLASS) continue
      if (part.role.isWheel) {
        Matrix.setIdentityM(localWheelMat, 0)
        Matrix.translateM(localWheelMat, 0, part.pivotX, part.pivotY, part.pivotZ)
        if (part.role.isFrontWheel) {
          Matrix.rotateM(localWheelMat, 0, steerDeg, 0f, 1f, 0f)
        }
        Matrix.rotateM(localWheelMat, 0, spinDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(partMat, 0, baseMatrix, 0, localWheelMat, 0)
        Matrix.multiplyMM(mvpBuf, 0, lightViewProjMat, 0, partMat, 0)
      } else {
        Matrix.multiplyMM(mvpBuf, 0, lightViewProjMat, 0, baseMatrix, 0)
      }
      GLES20.glUniformMatrix4fv(uLightMvp, 1, false, mvpBuf, 0)
      part.mesh.draw()
    }
  }

  fun release() {
    gpuParts.forEach { it.mesh.release() }
    val validTex = textureIds.filter { it != 0 }.toIntArray()
    if (validTex.isNotEmpty()) {
      GLES20.glDeleteTextures(validTex.size, validTex, 0)
    }
  }

  class PreloadedVehicleGlbData(
    val sourceLabel: String,
    val parsed: ParsedVehicleGlbModel,
    val decodedBitmaps: List<Bitmap?>,
  ) {
    fun recycleBitmaps() {
      decodedBitmaps.forEach { bmp ->
        if (bmp != null && !bmp.isRecycled) bmp.recycle()
      }
    }
  }

  companion object {
    private const val TAG = "VehicleGlbGpu"
    const val BUGATTI_DIVO_GLB_ASSET = "2019_bugatti_divo.glb"
    const val NISSAN_GTR_GLB_ASSET = "2011_nissan_gt-r_gt1_sumo_power_gt_21.glb"
    const val TARGET_BUGATTI_LENGTH_METERS = 4.64f
    const val TARGET_NISSAN_GTR_LENGTH_METERS = 4.72f

    fun normalizeKey(assetPath: String?): String =
      assetPath?.trimStart('/')?.lowercase()?.trim().orEmpty()

    fun preloadFromAssets(
      context: Context?,
      assetPath: String = BUGATTI_DIVO_GLB_ASSET,
      targetLengthMeters: Float = TARGET_BUGATTI_LENGTH_METERS,
    ): PreloadedVehicleGlbData? {
      if (context == null) return null
      val cleanName = assetPath.trimStart('/')
      val candidateAssetNames =
        listOf(
          cleanName,
          "assets/aistudio/$cleanName",
          "public/$cleanName",
          "public/assets/aistudio/$cleanName",
          "assets/$cleanName",
        ).distinct()

      var bytes: ByteArray? = null
      var sourceLabel = cleanName
      for (name in candidateAssetNames) {
        bytes =
          runCatching {
            context.assets.open(name).use { it.readBytes() }
          }.getOrNull()
        if (bytes != null) {
          sourceLabel = "asset://$name"
          break
        }
      }

      if (bytes == null) {
        val cleanLower = cleanName.lowercase()
        val assetFolders = listOf("", "assets/aistudio", "public", "public/assets/aistudio")
        for (folder in assetFolders) {
          val entries = runCatching { context.assets.list(folder).orEmpty() }.getOrElse { emptyArray() }
          val matched =
            entries.firstOrNull { entry ->
              val lower = entry.lowercase()
              lower == cleanLower ||
                (cleanLower.contains("bugatti") && lower.endsWith(".glb") && lower.contains("bugatti") && lower.contains("divo")) ||
                (cleanLower.contains("nissan") && lower.endsWith(".glb") && lower.contains("nissan") && (lower.contains("gt-r") || lower.contains("gtr")))
            } ?: continue
          val resolvedPath = if (folder.isEmpty()) matched else "$folder/$matched"
          bytes = runCatching { context.assets.open(resolvedPath).use { it.readBytes() } }.getOrNull()
          if (bytes != null) {
            sourceLabel = "asset://$resolvedPath"
            break
          }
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
        Log.i(TAG, "Vehicle GLB $cleanName not present in APK assets yet; using sculpted Bugatti Divo renderer.")
        return null
      }

      return try {
        val parsed = GlbLoader.parseVehicleGlbBytes(bytes, targetLengthMeters = targetLengthMeters)
        val isEmu = isEmulatorEnvironment()
        val decodedBitmaps =
          parsed.images.mapIndexed { idx, img ->
            if (img.rawRgbaPixels != null) {
              null
            } else {
              val encoded = img.encodedBytes ?: return@mapIndexed null
              val maxDim =
                if (idx == 14 && cleanName.contains("nissan", ignoreCase = true)) 1024
                else if (isEmu) 512
                else 1024
              val bmp = decodeSampledPowerOfTwoBitmap(encoded, maxDim = maxDim, preferArgb8888 = true, tag = TAG)
              if (bmp != null) {
                LiveryTexturePainter.customizeVehicleBitmap(cleanName, idx, bmp)
              } else {
                null
              }
            }
          }
        PreloadedVehicleGlbData(
          sourceLabel = sourceLabel,
          parsed = parsed,
          decodedBitmaps = decodedBitmaps,
        )
      } catch (t: Throwable) {
        Log.e(TAG, "Failed to preload vehicle GLB from $sourceLabel", t)
        null
      }
    }

    fun uploadPreloaded(preloaded: PreloadedVehicleGlbData): VehicleGlbGpuModel? {
      return try {
        val parsed = preloaded.parsed
        val texIds =
          IntArray(parsed.images.size) { idx ->
            uploadImageTexture(parsed.images[idx], preloaded.decodedBitmaps.getOrNull(idx))
          }
        val gpuParts =
          parsed.parts.map { part ->
            val texId = texIds.getOrElse(part.material.baseColorImageIndex) { 0 }
            GpuVehiclePart(
              mesh = Mesh(part.vertices, part.indices, isDynamic = false),
              material = part.material,
              textureId = texId,
              role = part.role,
              pivotX = part.pivotX,
              pivotY = part.pivotY,
              pivotZ = part.pivotZ,
            )
          }
        Log.i(
          TAG,
          "Uploaded vehicle GLB ${preloaded.sourceLabel}: ${parsed.parts.size} parts, ${parsed.totalTriangles} tris, " +
            "len=${"%.2f".format(parsed.normalizedBounds.depth)}m",
        )
        // Release CPU mesh/image buffers immediately after GPU upload
        val compactStats = parsed.copy(parts = emptyList(), images = emptyList())
        VehicleGlbGpuModel(
          gpuParts = gpuParts,
          textureIds = texIds,
          stats = compactStats,
        )
      } catch (t: Throwable) {
        preloaded.recycleBitmaps()
        Log.e(TAG, "Failed to upload preloaded vehicle GLB from ${preloaded.sourceLabel}", t)
        null
      }
    }

    private fun uploadImageTexture(img: GlbImageData, preDecodedPot: Bitmap? = null): Int {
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
          GLES20.GL_TEXTURE_2D,
          0,
          GLES20.GL_RGBA,
          img.rawRgbaWidth,
          img.rawRgbaHeight,
          0,
          GLES20.GL_RGBA,
          GLES20.GL_UNSIGNED_BYTE,
          buf,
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
          val texMaxDim = if (isEmulatorEnvironment()) 512 else 1024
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

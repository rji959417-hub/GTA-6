package com.example.game.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.example.game.state.WeaponSpecConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Software Z-buffered 3D rasterizer that renders the EXACT `.glb` weapon meshes,
 * materials, and embedded textures (same geometry, colors, and design as on the map)
 * into crisp anti-aliased [Bitmap] previews for the Armory, Gallery, Guns modal, and HUD.
 */
object WeaponGlbThumbnailRenderer {
  private const val TAG = "WeaponGlbThumb"

  private class DecodedTexture(
    val width: Int,
    val height: Int,
    val pixels: IntArray, // ARGB_8888
  ) {
    fun sample(u: Float, v: Float): Int {
      var fu = u - floor(u)
      var fv = v - floor(v)
      if (fu < 0f) fu += 1f
      if (fv < 0f) fv += 1f
      val px = (fu * (width - 1)).toInt().coerceIn(0, width - 1)
      val py = (fv * (height - 1)).toInt().coerceIn(0, height - 1)
      return pixels[py * width + px]
    }
  }

  private class CachedWeaponMesh(
    val model: ParsedWeaponGlbModel,
    val textures: List<DecodedTexture?>,
  )

  private data class RenderKey(
    val normalizedAsset: String,
    val width: Int,
    val height: Int,
    val yawBucket: Int,
    val pitchBucket: Int,
  )

  private val modelCache = ConcurrentHashMap<String, CachedWeaponMesh>()
  private val loadLocks = ConcurrentHashMap<String, Any>()
  private val missingAssets = ConcurrentHashMap.newKeySet<String>()
  private val bitmapCache = ConcurrentHashMap<RenderKey, Bitmap>()

  fun getCachedBitmap(
    assetPath: String?,
    widthPx: Int,
    heightPx: Int,
    yawDeg: Float = 0f,
    pitchDeg: Float = 4f,
  ): Bitmap? {
    val norm = WeaponGlbGpuModel.normalizeKey(assetPath)
    if (norm.isEmpty()) return null
    val key =
      RenderKey(
        normalizedAsset = norm,
        width = widthPx,
        height = heightPx,
        yawBucket = (yawDeg / 2f).toInt(),
        pitchBucket = (pitchDeg / 2f).toInt(),
      )
    return bitmapCache[key]?.takeIf { !it.isRecycled }
  }

  suspend fun renderWeaponBitmap(
    context: Context,
    assetPath: String?,
    widthPx: Int,
    heightPx: Int,
    yawDeg: Float = 0f,
    pitchDeg: Float = 4f,
    supersample: Int = 1,
  ): Bitmap? {
    val norm = WeaponGlbGpuModel.normalizeKey(assetPath)
    if (norm.isEmpty() || norm in missingAssets) return null
    val yawBucket = (yawDeg / 2f).toInt()
    val pitchBucket = (pitchDeg / 2f).toInt()
    val key = RenderKey(norm, widthPx, heightPx, yawBucket, pitchBucket)
    bitmapCache[key]?.takeIf { !it.isRecycled }?.let { return it }

    return withContext(Dispatchers.Default) {
      bitmapCache[key]?.takeIf { !it.isRecycled }?.let { return@withContext it }
      val cached = loadOrParseModel(context.applicationContext, assetPath!!, norm) ?: return@withContext null
      val actualYaw = yawBucket * 2f
      val actualPitch = pitchBucket * 2f
      val effectiveSupersample = if (cached.model.totalTriangles > 45_000) 1 else supersample.coerceIn(1, 2)
      val bmp =
        rasterizeModel(
          cached = cached,
          outW = widthPx.coerceIn(64, 960),
          outH = heightPx.coerceIn(32, 480),
          yawDeg = actualYaw,
          pitchDeg = actualPitch,
          supersample = effectiveSupersample,
        )
      // Cap interactive drag cache so memory stays bounded while static thumbnails stay cached
      if (bitmapCache.size > 72 && (yawBucket != 0 || pitchBucket != 2)) {
        bitmapCache.keys.firstOrNull { it.yawBucket != 0 || it.pitchBucket != 2 }?.let { oldKey ->
          bitmapCache.remove(oldKey)
        }
      }
      bitmapCache[key] = bmp
      bmp
    }
  }

  fun clearCache() {
    bitmapCache.clear()
    modelCache.clear()
    loadLocks.clear()
    missingAssets.clear()
  }

  private fun loadOrParseModel(
    context: Context,
    assetPath: String,
    normalizedKey: String,
  ): CachedWeaponMesh? {
    modelCache[normalizedKey]?.let { return it }
    if (normalizedKey in missingAssets) return null

    val lock = loadLocks.getOrPut(normalizedKey) { Any() }
    synchronized(lock) {
      modelCache[normalizedKey]?.let { return it }
      if (normalizedKey in missingAssets) return null

      val cleanName = assetPath.trimStart('/')
      val assetCandidates =
        listOf(
          cleanName,
          "assets/aistudio/$cleanName",
          "public/$cleanName",
          "public/assets/aistudio/$cleanName",
          "assets/$cleanName",
        ).distinct()

      var bytes: ByteArray? = null
      for (name in assetCandidates) {
        bytes = runCatching { context.assets.open(name).use { it.readBytes() } }.getOrNull()
        if (bytes != null) break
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
            if (bytes != null) break
          }
        }
      }

      if (bytes == null) {
        missingAssets.add(normalizedKey)
        Log.w(TAG, "Weapon GLB not found for thumbnail: $cleanName")
        return null
      }

      return try {
        val modelSpec = WeaponSpecConfig.byAssetPath(assetPath)
        val targetLen = modelSpec?.lengthM ?: WeaponGlbGpuModel.targetLengthFor(assetPath)
        val parsed = GlbLoader.parseWeaponGlbBytes(bytes, targetLengthMeters = targetLen, modelSpec = modelSpec)
        val usedBaseColorIndices =
          parsed.parts.mapNotNull { it.material.baseColorImageIndex.takeIf { idx -> idx in parsed.images.indices } }.toSet()
        val textures =
          parsed.images.mapIndexed { idx, img ->
            if (idx in usedBaseColorIndices) decodeGlbTexture(img) else null
          }
        CachedWeaponMesh(parsed, textures).also { modelCache[normalizedKey] = it }
      } catch (t: Throwable) {
        missingAssets.add(normalizedKey)
        Log.e(TAG, "Failed parsing weapon GLB thumbnail $cleanName", t)
        null
      }
    }
  }

  private fun decodeGlbTexture(img: GlbImageData): DecodedTexture? {
    val raw = img.rawRgbaPixels
    if (raw != null && img.rawRgbaWidth > 0 && img.rawRgbaHeight > 0) {
      val w = img.rawRgbaWidth
      val h = img.rawRgbaHeight
      val pxCount = min(w * h, raw.size / 4)
      val argb = IntArray(w * h)
      for (i in 0 until pxCount) {
        val o = i * 4
        val r = raw[o].toInt() and 0xFF
        val g = raw[o + 1].toInt() and 0xFF
        val b = raw[o + 2].toInt() and 0xFF
        val a = raw[o + 3].toInt() and 0xFF
        argb[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
      }
      return DecodedTexture(w, h, argb)
    }

    val encoded = img.encodedBytes ?: return null
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(encoded, 0, encoded.size, boundsOpts)
    val srcW = boundsOpts.outWidth
    val srcH = boundsOpts.outHeight
    if (srcW <= 0 || srcH <= 0) return null

    var sampleSize = 1
    val maxDim = 512
    while (srcW / sampleSize > maxDim || srcH / sampleSize > maxDim) {
      sampleSize *= 2
    }
    val decodeOpts =
      BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
    val bmp = BitmapFactory.decodeByteArray(encoded, 0, encoded.size, decodeOpts) ?: return null
    val w = bmp.width
    val h = bmp.height
    val pixels = IntArray(w * h)
    bmp.getPixels(pixels, 0, w, 0, 0, w, h)
    bmp.recycle()
    return DecodedTexture(w, h, pixels)
  }

  /**
   * Software Z-buffered orthographic rasterizer with exact GLB textures, colors,
   * studio lighting (matching map clarity), and 2x supersampled anti-aliasing.
   *
   * Normalized weapon coordinates from [GlbLoader.parseWeaponGlbBytes]:
   * - +Z = muzzle forward (maps to screen RIGHT)
   * - +Y = top sights/rails (maps to screen UP)
   * - +X = right side of firearm (viewer looks from -X toward +X so barrel points right)
   */
  private fun rasterizeModel(
    cached: CachedWeaponMesh,
    outW: Int,
    outH: Int,
    yawDeg: Float,
    pitchDeg: Float,
    supersample: Int,
  ): Bitmap {
    val w = outW * supersample
    val h = outH * supersample
    val colorBuf = IntArray(w * h) // transparent ARGB
    val zBuf = FloatArray(w * h) { Float.POSITIVE_INFINITY }

    val yawRad = Math.toRadians(yawDeg.toDouble())
    val pitchRad = Math.toRadians(pitchDeg.toDouble())
    val cosY = cos(yawRad).toFloat()
    val sinY = sin(yawRad).toFloat()
    val cosP = cos(pitchRad).toFloat()
    val sinP = sin(pitchRad).toFloat()

    // Transform order:
    // 1. Yaw around Y axis (rotate gun horizontally so user can inspect all 360°)
    // 2. Pitch around screen-horizontal Z axis (tilts gun top/bottom toward viewer at -X)
    // Screen mapping from transformed coords (tx=depth into screen, ty=up, tz=right):
    //   sx = cx + tz * scale
    //   sy = cy - ty * scale
    //   depth = tx (smaller = closer to viewer at -X)

    var minZ = Float.POSITIVE_INFINITY
    var maxZ = Float.NEGATIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY

    val model = cached.model
    val parts = model.parts
    val transformedPos = Array(parts.size) { pIdx ->
      val verts = parts[pIdx].vertices
      val vCount = verts.size / 8
      FloatArray(vCount * 3)
    }

    for (pIdx in parts.indices) {
      val verts = parts[pIdx].vertices
      val out = transformedPos[pIdx]
      val vCount = verts.size / 8
      for (v in 0 until vCount) {
        val o = v * 8
        val x = verts[o]
        val y = verts[o + 1]
        val z = verts[o + 2]

        // Yaw around Y
        val yx = x * cosY + z * sinY
        val yy = y
        val yz = -x * sinY + z * cosY

        // Pitch around Z (tilts +Y toward -X viewer when pitchDeg > 0)
        val tx = yx * cosP - yy * sinP
        val ty = yx * sinP + yy * cosP
        val tz = yz

        val po = v * 3
        out[po] = tx
        out[po + 1] = ty
        out[po + 2] = tz

        if (tz < minZ) minZ = tz
        if (tz > maxZ) maxZ = tz
        if (ty < minY) minY = ty
        if (ty > maxY) maxY = ty
      }
    }

    if (!minZ.isFinite() || !minY.isFinite()) {
      return Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    }

    val spanZ = max(maxZ - minZ, 0.01f)
    val spanY = max(maxY - minY, 0.01f)
    val padFactor = 0.88f
    val scale = min((w * padFactor) / spanZ, (h * padFactor) / spanY)
    val midZ = (minZ + maxZ) * 0.5f
    val midY = (minY + maxY) * 0.5f
    val cx = w * 0.5f
    val cy = h * 0.5f

    // Studio light directions in transformed space (viewer sits at -X looking toward +X)
    val kLen = sqrt(0.72f * 0.72f + 0.62f * 0.62f + 0.32f * 0.32f)
    val keyX = -0.72f / kLen
    val keyY = 0.62f / kLen
    val keyZ = 0.32f / kLen

    val fLen = sqrt(0.35f * 0.35f + 0.45f * 0.45f + 0.82f * 0.82f)
    val fillX = -0.35f / fLen
    val fillY = -0.45f / fLen
    val fillZ = -0.82f / fLen

    val halfLen = sqrt(keyX * keyX - 2f * keyX + 1f + keyY * keyY + keyZ * keyZ)
    val hX = (keyX - 1f) / halfLen
    val hY = keyY / halfLen
    val hZ = keyZ / halfLen

    for (pIdx in parts.indices) {
      val part = parts[pIdx]
      val mat = part.material
      val verts = part.vertices
      val indices = part.indices
      val tPos = transformedPos[pIdx]
      val tex = if (mat.baseColorImageIndex in cached.textures.indices) cached.textures[mat.baseColorImageIndex] else null
      val isMask = mat.alphaMode == "MASK"
      val alphaCut = mat.alphaCutoff

      val baseR = mat.baseColor.getOrElse(0) { 1f }.coerceIn(0f, 1.5f)
      val baseG = mat.baseColor.getOrElse(1) { 1f }.coerceIn(0f, 1.5f)
      val baseB = mat.baseColor.getOrElse(2) { 1f }.coerceIn(0f, 1.5f)
      val baseA = mat.baseColor.getOrElse(3) { 1f }.coerceIn(0f, 1f)
      val metallic = mat.metallic.coerceIn(0f, 1f)
      val roughness = mat.roughness.coerceIn(0.15f, 1f)
      val emissive = mat.emissive.coerceIn(0f, 1f)
      val specStrength = (0.14f + metallic * 0.42f) * (1.15f - roughness * 0.7f)
      val specPow = 8f + (1f - roughness) * 28f

      var t = 0
      while (t + 2 < indices.size) {
        val i0 = indices[t].toInt() and 0xFFFF
        val i1 = indices[t + 1].toInt() and 0xFFFF
        val i2 = indices[t + 2].toInt() and 0xFFFF
        t += 3

        val p0 = i0 * 3
        val p1 = i1 * 3
        val p2 = i2 * 3
        if (p0 + 2 >= tPos.size || p1 + 2 >= tPos.size || p2 + 2 >= tPos.size) continue

        val x0 = cx + (tPos[p0 + 2] - midZ) * scale
        val y0 = cy - (tPos[p0 + 1] - midY) * scale
        val z0 = tPos[p0]

        val x1 = cx + (tPos[p1 + 2] - midZ) * scale
        val y1 = cy - (tPos[p1 + 1] - midY) * scale
        val z1 = tPos[p1]

        val x2 = cx + (tPos[p2 + 2] - midZ) * scale
        val y2 = cy - (tPos[p2 + 1] - midY) * scale
        val z2 = tPos[p2]

        val area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0)
        if (abs(area) < 0.0001f) continue
        val invArea = 1f / area

        val minPx = max(0, floor(min(x0, min(x1, x2))).toInt())
        val maxPx = min(w - 1, floor(max(x0, max(x1, x2))).toInt() + 1)
        val minPy = max(0, floor(min(y0, min(y1, y2))).toInt())
        val maxPy = min(h - 1, floor(max(y0, max(y1, y2))).toInt() + 1)
        if (minPx > maxPx || minPy > maxPy) continue

        val v0 = i0 * 8
        val v1 = i1 * 8
        val v2 = i2 * 8

        // Transform vertex normals into same view space
        val n0x = verts[v0 + 3]; val n0y = verts[v0 + 4]; val n0z = verts[v0 + 5]
        val y0nx = n0x * cosY + n0z * sinY; val y0nz = -n0x * sinY + n0z * cosY
        val tn0x = y0nx * cosP - n0y * sinP; val tn0y = y0nx * sinP + n0y * cosP; val tn0z = y0nz

        val n1x = verts[v1 + 3]; val n1y = verts[v1 + 4]; val n1z = verts[v1 + 5]
        val y1nx = n1x * cosY + n1z * sinY; val y1nz = -n1x * sinY + n1z * cosY
        val tn1x = y1nx * cosP - n1y * sinP; val tn1y = y1nx * sinP + n1y * cosP; val tn1z = y1nz

        val n2x = verts[v2 + 3]; val n2y = verts[v2 + 4]; val n2z = verts[v2 + 5]
        val y2nx = n2x * cosY + n2z * sinY; val y2nz = -n2x * sinY + n2z * cosY
        val tn2x = y2nx * cosP - n2y * sinP; val tn2y = y2nx * sinP + n2y * cosP; val tn2z = y2nz

        val u0 = verts[v0 + 6]; val tv0 = verts[v0 + 7]
        val u1 = verts[v1 + 6]; val tv1 = verts[v1 + 7]
        val u2 = verts[v2 + 6]; val tv2 = verts[v2 + 7]

        for (py in minPy..maxPy) {
          val pCenterY = py + 0.5f
          val rowOff = py * w
          for (px in minPx..maxPx) {
            val pCenterX = px + 0.5f
            val w0 = ((x1 - pCenterX) * (y2 - pCenterY) - (x2 - pCenterX) * (y1 - pCenterY)) * invArea
            val w1 = ((x2 - pCenterX) * (y0 - pCenterY) - (x0 - pCenterX) * (y2 - pCenterY)) * invArea
            val w2 = 1f - w0 - w1
            if (w0 < -0.001f || w1 < -0.001f || w2 < -0.001f) continue

            val depth = w0 * z0 + w1 * z1 + w2 * z2
            val idx = rowOff + px
            if (depth >= zBuf[idx]) continue

            var cr = baseR
            var cg = baseG
            var cb = baseB
            var ca = baseA

            if (tex != null) {
              val iu = w0 * u0 + w1 * u1 + w2 * u2
              val iv = w0 * tv0 + w1 * tv1 + w2 * tv2
              val argb = tex.sample(iu, iv)
              val ta = ((argb ushr 24) and 0xFF) / 255f
              ca *= ta
              if ((isMask && ca < alphaCut) || ca < 0.15f) continue
              cr *= ((argb ushr 16) and 0xFF) / 255f
              cg *= ((argb ushr 8) and 0xFF) / 255f
              cb *= (argb and 0xFF) / 255f
            } else if ((isMask && ca < alphaCut) || ca < 0.15f) {
              continue
            }

            var nx = w0 * tn0x + w1 * tn1x + w2 * tn2x
            var ny = w0 * tn0y + w1 * tn1y + w2 * tn2y
            var nz = w0 * tn0z + w1 * tn1z + w2 * tn2z
            val nLen = sqrt(nx * nx + ny * ny + nz * nz)
            if (nLen > 1e-5f) {
              nx /= nLen; ny /= nLen; nz /= nLen
            } else {
              nx = -1f; ny = 0f; nz = 0f
            }
            // Flip normal toward viewer (-X) for double-sided / thin low-poly faces
            if (nx > 0f) {
              nx = -nx; ny = -ny; nz = -nz
            }

            val ndlKey = max(0f, nx * keyX + ny * keyY + nz * keyZ)
            val ndlFill = max(0f, nx * fillX + ny * fillY + nz * fillZ)
            val ndh = max(0f, nx * hX + ny * hY + nz * hZ)
            // Fast approximate pow for crisp specular sheen on rails/barrels
            val spec =
              if (ndh > 0.25f) {
                var sp = ndh * ndh // ^2
                sp *= sp // ^4
                sp *= sp // ^8
                if (specPow > 18f) sp *= ndh * ndh
                if (specPow > 28f) sp *= ndh * ndh
                sp * specStrength
              } else {
                0f
              }
            val rim = (1f - abs(nx)).let { it * it * it } * 0.18f

            val light = 0.56f + ndlKey * 0.50f + ndlFill * 0.18f + emissive * 0.85f
            val r = ((cr * light + spec + rim * 0.7f) * 255f).toInt().coerceIn(0, 255)
            val g = ((cg * light + spec + rim * 0.8f) * 255f).toInt().coerceIn(0, 255)
            val b = ((cb * light + spec + rim * 0.95f) * 255f).toInt().coerceIn(0, 255)

            zBuf[idx] = depth
            colorBuf[idx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
          }
        }
      }
    }

    val rawBmp = Bitmap.createBitmap(colorBuf, w, h, Bitmap.Config.ARGB_8888)
    return if (supersample > 1) {
      val scaled = Bitmap.createScaledBitmap(rawBmp, outW, outH, true)
      if (scaled !== rawBmp) rawBmp.recycle()
      scaled
    } else {
      rawBmp
    }
  }
}

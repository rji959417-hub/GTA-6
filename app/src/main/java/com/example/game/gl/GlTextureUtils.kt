package com.example.game.gl

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import kotlin.math.min

/**
 * Memory-safe two-pass BitmapFactory decoder that reads dimensions with `inJustDecodeBounds = true`
 * first and computes a power-of-two `inSampleSize` before decoding pixels. Prevents 2K/4K GLB
 * textures from allocating 16–64 MB temporary bitmaps on the Java heap before scaling down.
 */
internal fun decodeSampledPowerOfTwoBitmap(
  encoded: ByteArray,
  maxDim: Int,
  preferArgb8888: Boolean = true,
  tag: String = "GlTextureUtils",
): Bitmap? {
  if (encoded.isEmpty()) return null
  val safeMax = nearestPowerOfTwo(maxDim.coerceIn(64, 1024), cap = 1024)
  return try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(encoded, 0, encoded.size, bounds)
    val srcW = bounds.outWidth
    val srcH = bounds.outHeight
    if (srcW <= 0 || srcH <= 0) return null

    var sampleSize = 1
    while ((srcW / (sampleSize * 2)) >= safeMax || (srcH / (sampleSize * 2)) >= safeMax) {
      sampleSize *= 2
    }

    val decodeOpts =
      BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = if (preferArgb8888) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
        inScaled = false
      }
    val decoded = BitmapFactory.decodeByteArray(encoded, 0, encoded.size, decodeOpts) ?: return null
    val potW = nearestPowerOfTwo(min(decoded.width, safeMax), cap = safeMax)
    val potH = nearestPowerOfTwo(min(decoded.height, safeMax), cap = safeMax)
    if (decoded.width == potW && decoded.height == potH) {
      decoded
    } else {
      val scaled = Bitmap.createScaledBitmap(decoded, potW, potH, true)
      if (scaled !== decoded) decoded.recycle()
      scaled
    }
  } catch (oom: OutOfMemoryError) {
    Log.e(tag, "OOM decoding texture (${encoded.size} bytes, maxDim=$safeMax); retrying at 128px", oom)
    runCatching {
      val fallbackOpts =
        BitmapFactory.Options().apply {
          inSampleSize = 8
          inPreferredConfig = Bitmap.Config.RGB_565
        }
      val fb = BitmapFactory.decodeByteArray(encoded, 0, encoded.size, fallbackOpts) ?: return@runCatching null
      val scaled = Bitmap.createScaledBitmap(fb, 128, 128, true)
      if (scaled !== fb) fb.recycle()
      scaled
    }.getOrNull()
  } catch (t: Throwable) {
    Log.w(tag, "Failed decoding texture (${encoded.size} bytes): ${t.message}")
    null
  }
}

internal fun nearestPowerOfTwo(n: Int, cap: Int = 1024): Int {
  var p = 1
  while (p < n && p < cap) p = p shl 1
  return p.coerceIn(1, cap)
}

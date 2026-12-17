package com.example.game.gl

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws crisp high-resolution NS Arena lettering and official Indian National Flag (Tiranga)
 * graphics onto airplane (`air_force_one.glb`), car (`2019_bugatti_divo.glb`,
 * `2011_nissan_gt-r_gt1_sumo_power_gt_21.glb`), and procedural vehicle decal textures.
 */
object LiveryTexturePainter {
  private const val SAFFRON = 0xFFFF9933.toInt()
  private const val PURE_WHITE = 0xFFFFFFFF.toInt()
  private const val INDIA_GREEN = 0xFF138808.toInt()
  private const val NAVY_BLUE = 0xFF000080.toInt()
  private const val NS_NAVY = 0xFF0E234E.toInt()
  private const val NS_GOLD = 0xFFF2B705.toInt()

  /**
   * Draws an accurate Indian National Flag (Saffron, White + 24-spoke Navy Ashoka Chakra, Green)
   * into [bounds]. When [flipVerticalForGlbUv] is true, flips vertically around [bounds]'s center
   * so glTF textures whose V-axis runs bottom-to-top render upright on 3D meshes.
   */
  fun drawIndianFlag(
    canvas: Canvas,
    bounds: RectF,
    flipVerticalForGlbUv: Boolean = false,
    drawBorder: Boolean = true,
  ) {
    canvas.save()
    if (flipVerticalForGlbUv) {
      canvas.scale(1f, -1f, bounds.centerX(), bounds.centerY())
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val bandH = bounds.height() / 3f

    // 1. Top band: Saffron
    paint.style = Paint.Style.FILL
    paint.color = SAFFRON
    canvas.drawRect(bounds.left, bounds.top, bounds.right, bounds.top + bandH + 0.5f, paint)

    // 2. Middle band: White
    paint.color = PURE_WHITE
    canvas.drawRect(bounds.left, bounds.top + bandH, bounds.right, bounds.top + bandH * 2f + 0.5f, paint)

    // 3. Bottom band: India Green
    paint.color = INDIA_GREEN
    canvas.drawRect(bounds.left, bounds.top + bandH * 2f, bounds.right, bounds.bottom, paint)

    // 4. Ashoka Chakra (Navy blue wheel with 24 spokes) centered on white band
    val cx = bounds.centerX()
    val cy = bounds.centerY()
    val rOuter = bandH * 0.44f
    val rInner = rOuter * 0.22f

    paint.color = NAVY_BLUE
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = (rOuter * 0.14f).coerceAtLeast(1.4f)
    canvas.drawCircle(cx, cy, rOuter, paint)

    paint.style = Paint.Style.FILL
    canvas.drawCircle(cx, cy, rInner, paint)

    paint.style = Paint.Style.STROKE
    paint.strokeWidth = (rOuter * 0.085f).coerceAtLeast(0.9f)
    for (i in 0 until 24) {
      val a = (i * 2.0 * PI / 24.0).toFloat()
      val sx = cx + cos(a) * rInner
      val sy = cy + sin(a) * rInner
      val ex = cx + cos(a) * rOuter
      val ey = cy + sin(a) * rOuter
      canvas.drawLine(sx, sy, ex, ey, paint)
    }

    if (drawBorder) {
      paint.style = Paint.Style.STROKE
      paint.color = 0x55182238
      paint.strokeWidth = (bounds.height() * 0.025f).coerceAtLeast(1f)
      canvas.drawRect(bounds, paint)
    }
    canvas.restore()
  }

  /**
   * Paints a circular Indian Air Force / NS Arena tricolor roundel into [bounds].
   */
  fun drawIndiaRoundel(canvas: Canvas, bounds: RectF) {
    val cx = bounds.centerX()
    val cy = bounds.centerY()
    val r = minOf(bounds.width(), bounds.height()) * 0.48f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    paint.color = INDIA_GREEN
    canvas.drawCircle(cx, cy, r, paint)

    paint.color = PURE_WHITE
    canvas.drawCircle(cx, cy, r * 0.67f, paint)

    paint.color = SAFFRON
    canvas.drawCircle(cx, cy, r * 0.36f, paint)

    paint.style = Paint.Style.STROKE
    paint.color = NAVY_BLUE
    paint.strokeWidth = (r * 0.07f).coerceAtLeast(1.5f)
    canvas.drawCircle(cx, cy, r * 0.67f, paint)
  }

  /**
   * Customizes `air_force_one.glb` embedded textures (`imageIndex == 0` fuselage/tail livery):
   * - Replaces "UNITED STATES OF AMERICA" with giant crisp "NS ARENA"
   * - Replaces both US Flags + USAF markings + Presidential Seal with Indian National Flag & emblems
   */
  fun customizeAirForceOneBitmap(src: Bitmap, imageIndex: Int): Bitmap {
    if (imageIndex != 0 || src.isRecycled) return src
    val targetDim = maxOf(src.width, src.height).coerceIn(512, 1024)
    val working =
      if (!src.isMutable || src.width < targetDim || src.height < targetDim || src.config != Bitmap.Config.ARGB_8888) {
        val scaled = Bitmap.createScaledBitmap(src, targetDim, targetDim, true)
        val mutable = scaled.copy(Bitmap.Config.ARGB_8888, true)
        if (scaled !== src && scaled !== mutable) scaled.recycle()
        if (mutable !== src && !src.isRecycled) src.recycle()
        mutable
      } else {
        src
      }

    val w = working.width.toFloat()
    val h = working.height.toFloat()
    val canvas = Canvas(working)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    val fuselageBg = sampleSafeColor(working, (w * 0.20f).toInt(), (h * 0.43f).toInt(), 0xFFE6E6E6.toInt())
    val sealSkyBg = sampleSafeColor(working, (w * 0.74f).toInt(), (h * 0.84f).toInt(), 0xFFAED0DE.toInt())

    // 1. Replace top-left "USAF  28000" with "NS ARENA  IN-01"
    paint.style = Paint.Style.FILL
    paint.color = fuselageBg
    canvas.drawRect(0.01f * w, 0.02f * h, 0.44f * w, 0.14f * h, paint)
    drawGlbText(
      canvas = canvas,
      text = "NS ARENA  IN-01",
      rect = RectF(0.02f * w, 0.04f * h, 0.42f * w, 0.12f * h),
      textColor = NS_NAVY,
      strokeColor = SAFFRON,
      strokeRatio = 0.05f,
      flipVerticalForGlbUv = true,
    )

    // 2. Replace top-middle tail USA flag with Indian National Flag (Tiranga)
    paint.style = Paint.Style.FILL
    paint.color = fuselageBg
    canvas.drawRect(0.245f * w, 0.215f * h, 0.445f * w, 0.405f * h, paint)
    drawIndianFlag(
      canvas = canvas,
      bounds = RectF(0.258f * w, 0.228f * h, 0.432f * w, 0.392f * h),
      flipVerticalForGlbUv = true,
      drawBorder = true,
    )

    // 3. Replace "UNITED STATES OF AMERICA" with huge bold "NS ARENA"
    paint.style = Paint.Style.FILL
    paint.color = fuselageBg
    canvas.drawRect(0.02f * w, 0.42f * h, 0.68f * w, 0.59f * h, paint)
    drawGlbText(
      canvas = canvas,
      text = "NS ARENA",
      rect = RectF(0.045f * w, 0.432f * h, 0.645f * w, 0.574f * h),
      textColor = NS_NAVY,
      strokeColor = SAFFRON,
      strokeRatio = 0.06f,
      flipVerticalForGlbUv = true,
    )

    // 4. Replace bottom-left USA flag with Indian National Flag (Tiranga)
    paint.style = Paint.Style.FILL
    paint.color = fuselageBg
    canvas.drawRect(0.01f * w, 0.80f * h, 0.195f * w, 0.98f * h, paint)
    drawIndianFlag(
      canvas = canvas,
      bounds = RectF(0.018f * w, 0.812f * h, 0.182f * w, 0.966f * h),
      flipVerticalForGlbUv = true,
      drawBorder = true,
    )

    // 5. Replace bottom-middle USAF star roundel with India Tricolor Roundel
    paint.style = Paint.Style.FILL
    paint.color = fuselageBg
    canvas.drawRect(0.37f * w, 0.80f * h, 0.53f * w, 0.96f * h, paint)
    drawIndiaRoundel(canvas, RectF(0.382f * w, 0.812f * h, 0.518f * w, 0.948f * h))

    // 6. Replace bottom-right Presidential Seal with NS Arena India Emblem
    paint.style = Paint.Style.FILL
    paint.color = sealSkyBg
    canvas.drawRect(0.80f * w, 0.74f * h, 0.92f * w, 0.94f * h, paint)
    val sealRect = RectF(0.816f * w, 0.768f * h, 0.904f * w, 0.916f * h)
    drawIndiaRoundel(canvas, sealRect)
    paint.style = Paint.Style.STROKE
    paint.color = NS_GOLD
    paint.strokeWidth = (w * 0.004f).coerceAtLeast(2f)
    canvas.drawCircle(sealRect.centerX(), sealRect.centerY(), minOf(sealRect.width(), sealRect.height()) * 0.48f, paint)

    return working
  }

  /**
   * Customizes car GLB textures (`2011_nissan_gt-r_gt1_sumo_power_gt_21.glb` & `2019_bugatti_divo.glb`)
   * to display Indian National Flags + "NS ARENA" liveries.
   */
  fun customizeVehicleBitmap(assetName: String, imageIndex: Int, src: Bitmap): Bitmap {
    if (src.isRecycled) return src
    val lc = assetName.lowercase()
    return when {
      lc.contains("nissan") || lc.contains("gt-r") || lc.contains("gtr") -> {
        if (imageIndex == 14) customizeNissanGtrExterior(src) else src
      }
      lc.contains("bugatti") || lc.contains("divo") -> {
        when (imageIndex) {
          6 -> customizeBugattiBadge(src)
          19 -> customizeBugattiPlate(src)
          else -> src
        }
      }
      else -> src
    }
  }

  private fun customizeNissanGtrExterior(src: Bitmap): Bitmap {
    val working = ensureMutableArgb8888(src)
    val w = working.width.toFloat()
    val h = working.height.toFloat()
    val canvas = Canvas(working)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    // 1. Replace huge roof Union Jack / Australian flag with full Indian National Flag (Tiranga)
    drawIndianFlag(
      canvas = canvas,
      bounds = RectF(0.295f * w, 0.435f * h, 0.526f * w, 0.662f * h),
      flipVerticalForGlbUv = true,
      drawBorder = false,
    )

    // 2. Replace side door small "GBR" UK flags with crisp Indian flags
    drawIndianFlag(
      canvas = canvas,
      bounds = RectF(0.362f * w, 0.344f * h, 0.418f * w, 0.376f * h),
      flipVerticalForGlbUv = true,
      drawBorder = true,
    )
    drawIndianFlag(
      canvas = canvas,
      bounds = RectF(0.362f * w, 0.664f * h, 0.418f * w, 0.696f * h),
      flipVerticalForGlbUv = true,
      drawBorder = true,
    )

    // 3. Replace nose "GBR" flag near number 21
    drawIndianFlag(
      canvas = canvas,
      bounds = RectF(0.214f * w, 0.506f * h, 0.244f * w, 0.578f * h),
      flipVerticalForGlbUv = true,
      drawBorder = true,
    )

    // 4. Add clean "NS ARENA" white/navy stripe panel on both doors
    paint.style = Paint.Style.FILL
    paint.color = 0xFFF4F6FA.toInt()
    val doorTop = RectF(0.455f * w, 0.278f * h, 0.785f * w, 0.345f * h)
    canvas.drawRoundRect(doorTop, w * 0.01f, w * 0.01f, paint)
    drawGlbText(
      canvas = canvas,
      text = "NS ARENA",
      rect = RectF(0.468f * w, 0.285f * h, 0.772f * w, 0.338f * h),
      textColor = NS_NAVY,
      strokeColor = SAFFRON,
      strokeRatio = 0.05f,
      flipVerticalForGlbUv = true,
    )

    paint.color = 0xFFF4F6FA.toInt()
    val doorBottom = RectF(0.455f * w, 0.695f * h, 0.785f * w, 0.762f * h)
    canvas.drawRoundRect(doorBottom, w * 0.01f, w * 0.01f, paint)
    drawGlbText(
      canvas = canvas,
      text = "NS ARENA",
      rect = RectF(0.468f * w, 0.702f * h, 0.772f * w, 0.755f * h),
      textColor = NS_NAVY,
      strokeColor = SAFFRON,
      strokeRatio = 0.05f,
      flipVerticalForGlbUv = true,
    )

    return working
  }

  private fun customizeBugattiBadge(src: Bitmap): Bitmap {
    val working = ensureMutableArgb8888(src)
    val w = working.width.toFloat()
    val h = working.height.toFloat()
    val canvas = Canvas(working)
    // Replace French Tricolour in BadgeA (left-middle region) with Indian National Flag
    drawIndianFlag(
      canvas = canvas,
      bounds = RectF(0.0f, 0.448f * h, 0.192f * w, 0.518f * h),
      flipVerticalForGlbUv = true,
      drawBorder = false,
    )
    return working
  }

  private fun customizeBugattiPlate(src: Bitmap): Bitmap {
    val working = ensureMutableArgb8888(src)
    val w = working.width.toFloat()
    val h = working.height.toFloat()
    val canvas = Canvas(working)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    // Metallic Indian number plate background
    paint.style = Paint.Style.FILL
    paint.color = 0xFFF7F8FA.toInt()
    canvas.drawRect(0f, 0f, w, h, paint)

    // Sleek border
    paint.style = Paint.Style.STROKE
    paint.color = NS_NAVY
    paint.strokeWidth = h * 0.06f
    canvas.drawRect(w * 0.02f, h * 0.04f, w * 0.98f, h * 0.96f, paint)

    // Left Indian National Flag badge on license plate
    drawIndianFlag(
      canvas = canvas,
      bounds = RectF(0.05f * w, 0.18f * h, 0.25f * w, 0.82f * h),
      flipVerticalForGlbUv = true,
      drawBorder = true,
    )

    // Bold "NS ARENA" plate text
    drawGlbText(
      canvas = canvas,
      text = "NS ARENA",
      rect = RectF(0.28f * w, 0.20f * h, 0.94f * w, 0.80f * h),
      textColor = NS_NAVY,
      strokeColor = SAFFRON,
      strokeRatio = 0.04f,
      flipVerticalForGlbUv = true,
    )
    return working
  }

  /**
   * Builds a 512x256 ARGB_8888 Indian National Flag texture with a subtle bottom-right "NS ARENA" tag
   * for vehicle hood decals & car flag pennants.
   * When [flipVerticalForBoxSide] is true, flips vertically so `boxMesh` Front/Back (`v=1` at top)
   * renders Saffron on top.
   */
  fun createCarIndianFlagBitmap(
    width: Int = 512,
    height: Int = 256,
    flipVerticalForBoxSide: Boolean = false,
  ): Bitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    drawIndianFlag(
      canvas = canvas,
      bounds = RectF(0f, 0f, width.toFloat(), height.toFloat()),
      flipVerticalForGlbUv = flipVerticalForBoxSide,
      drawBorder = true,
    )
    return bmp
  }

  private fun drawGlbText(
    canvas: Canvas,
    text: String,
    rect: RectF,
    textColor: Int,
    strokeColor: Int,
    strokeRatio: Float,
    flipVerticalForGlbUv: Boolean,
  ) {
    canvas.save()
    if (flipVerticalForGlbUv) {
      canvas.scale(1f, -1f, rect.centerX(), rect.centerY())
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
      letterSpacing = 0.08f
    }

    // Fit text inside rect width & height
    var textSize = rect.height() * 0.86f
    paint.textSize = textSize
    val measuredW = paint.measureText(text).coerceAtLeast(1f)
    if (measuredW > rect.width() * 0.96f) {
      textSize *= (rect.width() * 0.96f) / measuredW
      paint.textSize = textSize
    }

    val fm = paint.fontMetrics
    val baselineY = rect.centerY() - (fm.ascent + fm.descent) * 0.5f

    if (strokeRatio > 0f) {
      paint.style = Paint.Style.STROKE
      paint.strokeJoin = Paint.Join.ROUND
      paint.strokeWidth = (textSize * strokeRatio).coerceAtLeast(1.5f)
      paint.color = strokeColor
      canvas.drawText(text, rect.centerX(), baselineY, paint)
    }

    paint.style = Paint.Style.FILL
    paint.color = textColor
    canvas.drawText(text, rect.centerX(), baselineY, paint)
    canvas.restore()
  }

  private fun ensureMutableArgb8888(src: Bitmap): Bitmap {
    if (src.isMutable && src.config == Bitmap.Config.ARGB_8888) return src
    val copy = src.copy(Bitmap.Config.ARGB_8888, true)
    if (copy !== src && !src.isRecycled) src.recycle()
    return copy
  }

  private fun sampleSafeColor(bmp: Bitmap, x: Int, y: Int, fallback: Int): Int {
    if (bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return fallback
    val sx = x.coerceIn(0, bmp.width - 1)
    val sy = y.coerceIn(0, bmp.height - 1)
    val px = bmp.getPixel(sx, sy)
    return if (Color.alpha(px) < 128) fallback else (px or 0xFF000000.toInt())
  }
}

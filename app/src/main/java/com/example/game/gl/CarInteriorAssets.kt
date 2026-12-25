package com.example.game.gl

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Generates high-resolution procedural luxury automotive textures and smooth curved 3D meshes
 * once on the GL thread (cognac leather, ribbed seat pleats, 2x2 twill carbon fiber, brushed
 * aluminum, diamond-quilted floor mat, dark woven carpet, and crisp 3-pod instrument cluster).
 */
class CarInteriorAssets {
  val tanLeatherTex: Int
  val ribbedSeatTex: Int
  val carbonWeaveTex: Int
  val brushedAlumTex: Int
  val quiltedMatTex: Int
  val darkCarpetTex: Int
  val gaugeClusterTex: Int
  val doorCardTex: Int

  val steeringRimMesh: Mesh
  val curvedDashMesh: Mesh
  val binnacleHoodMesh: Mesh
  val cLineArchMesh: Mesh
  val seatCushionMesh: Mesh
  val seatBackMesh: Mesh
  val doorCardMesh: Mesh
  val hoodPanelMesh: Mesh

  init {
    tanLeatherTex = uploadBitmapTexture(createTanLeatherBitmap(512), repeat = true)
    ribbedSeatTex = uploadBitmapTexture(createRibbedSeatLeatherBitmap(512), repeat = true)
    carbonWeaveTex = uploadBitmapTexture(createCarbonWeaveBitmap(256), repeat = true)
    brushedAlumTex = uploadBitmapTexture(createBrushedAluminumBitmap(256), repeat = true)
    quiltedMatTex = uploadBitmapTexture(createQuiltedFloorMatBitmap(512), repeat = false)
    darkCarpetTex = uploadBitmapTexture(createDarkCarpetBitmap(256), repeat = true)
    gaugeClusterTex = uploadBitmapTexture(createGaugeClusterBitmap(1024, 384), repeat = false, flipVertical = true)
    doorCardTex = uploadBitmapTexture(createDoorCardBitmap(512), repeat = false)

    steeringRimMesh = buildFlatBottomSteeringRim(majorRadius = 0.165f, minorRadius = 0.0195f, majorSegs = 40, minorSegs = 14)
    curvedDashMesh = buildCurvedDashboardMesh()
    binnacleHoodMesh = buildBinnacleHoodMesh()
    cLineArchMesh = buildCLineConsoleMesh()
    seatCushionMesh = buildSculptedCushionMesh()
    seatBackMesh = buildSculptedBackrestMesh()
    doorCardMesh = buildSculptedDoorCardMesh()
    hoodPanelMesh = buildCrownedHoodMesh()
  }

  fun release() {
    val texIds =
      intArrayOf(
        tanLeatherTex,
        ribbedSeatTex,
        carbonWeaveTex,
        brushedAlumTex,
        quiltedMatTex,
        darkCarpetTex,
        gaugeClusterTex,
        doorCardTex,
      ).filter { it != 0 }.toIntArray()
    if (texIds.isNotEmpty()) {
      GLES20.glDeleteTextures(texIds.size, texIds, 0)
    }
    steeringRimMesh.release()
    curvedDashMesh.release()
    binnacleHoodMesh.release()
    cLineArchMesh.release()
    seatCushionMesh.release()
    seatBackMesh.release()
    doorCardMesh.release()
    hoodPanelMesh.release()
  }

  private fun uploadBitmapTexture(bitmap: Bitmap, repeat: Boolean, flipVertical: Boolean = false): Int {
    val uploadBmp =
      if (flipVertical) {
        val m = android.graphics.Matrix().apply { preScale(1f, -1f) }
        val flipped = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, false)
        bitmap.recycle()
        flipped
      } else {
        bitmap
      }
    val ids = IntArray(1)
    GLES20.glGenTextures(1, ids, 0)
    val id = ids[0]
    if (id == 0) {
      uploadBmp.recycle()
      return 0
    }
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
    val wrap = if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
    GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, uploadBmp, 0)
    GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    uploadBmp.recycle()
    return id
  }

  private fun hash2(x: Int, y: Int, seed: Int): Float {
    var h = x * 374761393 + y * 668265263 + seed * 1442695041
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return (h and 0x7FFFFFFF).toFloat() / 2147483647f
  }

  private fun createTanLeatherBitmap(size: Int): Bitmap {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(size * size)
    for (y in 0 until size) {
      val wy = sin(y * 0.0368f) * 4f
      for (x in 0 until size) {
        val wx = cos(x * 0.0245f) * 4f
        // Pebbled fine leather grain
        val cellX = x / 4
        val cellY = y / 4
        val grain = hash2(cellX, cellY, 17)
        val fine = hash2(x, y, 53)
        val macro = sin((x + wy) * 0.024f) * cos((y + wx) * 0.024f)
        val d = (grain * 0.55f + fine * 0.25f + (macro * 0.5f + 0.5f) * 0.20f) - 0.5f
        val r = (206 + d * 28f).toInt().coerceIn(145, 236)
        val g = (118 + d * 20f).toInt().coerceIn(78, 152)
        val b = (58 + d * 14f).toInt().coerceIn(32, 86)
        pixels[y * size + x] = Color.rgb(r, g, b)
      }
    }
    bmp.setPixels(pixels, 0, size, 0, 0, size, size)
    return bmp
  }

  private fun createRibbedSeatLeatherBitmap(size: Int): Bitmap {
    val bmp = createTanLeatherBitmap(size)
    val canvas = Canvas(bmp)
    val pleats = 8
    val pleatW = size.toFloat() / pleats
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    for (i in 0 until pleats) {
      val x0 = i * pleatW
      val grad =
        LinearGradient(
          x0,
          0f,
          x0 + pleatW,
          0f,
          intArrayOf(
            Color.argb(120, 74, 34, 12),
            Color.argb(26, 255, 206, 160),
            Color.argb(56, 255, 224, 185),
            Color.argb(22, 255, 200, 150),
            Color.argb(135, 68, 30, 10),
          ),
          floatArrayOf(0f, 0.22f, 0.50f, 0.78f, 1f),
          Shader.TileMode.CLAMP,
        )
      paint.style = Paint.Style.FILL
      paint.shader = grad
      canvas.drawRect(x0, 0f, x0 + pleatW, size.toFloat(), paint)

      // Subtle saddle stitch dots along seam groove
      paint.shader = null
      paint.color = Color.argb(175, 240, 198, 155)
      paint.strokeWidth = 2.0f
      var sy = 6f
      while (sy < size) {
        canvas.drawLine(x0 + 1.5f, sy, x0 + 1.5f, sy + 7f, paint)
        sy += 14f
      }
    }
    // Micro leather perforation pores inside each pleat center
    paint.color = Color.argb(65, 58, 28, 12)
    for (i in 0 until pleats) {
      val cx = i * pleatW + pleatW * 0.5f
      var py = 10f
      while (py < size) {
        for (ox in -2..2) {
          canvas.drawCircle(cx + ox * 9f, py, 1.15f, paint)
        }
        py += 11f
      }
    }
    return bmp
  }

  private fun createCarbonWeaveBitmap(size: Int): Bitmap {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(size * size)
    val cell = 8
    for (y in 0 until size) {
      for (x in 0 until size) {
        val tx = (x / cell) and 3
        val ty = (y / cell) and 3
        val lx = (x % cell).toFloat() / cell
        val ly = (y % cell).toFloat() / cell
        val warp = ((tx + ty) and 3) < 2
        val curve =
          if (warp) sin(lx * PI.toFloat()) * (0.72f + 0.28f * sin(ly * PI.toFloat()))
          else sin(ly * PI.toFloat()) * (0.72f + 0.28f * sin(lx * PI.toFloat()))
        val v = if (warp) (22 + curve * 46f) else (12 + curve * 28f)
        val c = v.toInt().coerceIn(8, 86)
        pixels[y * size + x] = Color.rgb(c, c + 1, c + 4)
      }
    }
    bmp.setPixels(pixels, 0, size, 0, 0, size, size)
    return bmp
  }

  private fun createBrushedAluminumBitmap(size: Int): Bitmap {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(size * size)
    for (y in 0 until size) {
      val streak = (hash2(0, y, 91) - 0.5f) * 28f
      val band = sin(y * 0.055f) * 14f
      for (x in 0 until size) {
        val fine = (hash2(x / 8, y, 31) - 0.5f) * 14f
        val gloss = sin(x * 0.025f) * 10f
        val v = (182 + streak + band + fine + gloss).toInt().coerceIn(130, 232)
        pixels[y * size + x] = Color.rgb(v - 2, v, v + 4)
      }
    }
    bmp.setPixels(pixels, 0, size, 0, 0, size, size)
    return bmp
  }

  private fun createQuiltedFloorMatBitmap(size: Int): Bitmap {
    val bmp = createTanLeatherBitmap(size)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val step = 48f

    // Diamond quilt creases + cream stitching
    paint.style = Paint.Style.STROKE
    var offset = -size.toFloat()
    while (offset < size * 2f) {
      // Dark recess shadow line
      paint.color = Color.argb(145, 76, 36, 14)
      paint.strokeWidth = 5.0f
      canvas.drawLine(offset, 0f, offset + size, size.toFloat(), paint)
      canvas.drawLine(offset, size.toFloat(), offset + size, 0f, paint)
      // Highlight bevel
      paint.color = Color.argb(55, 255, 214, 168)
      paint.strokeWidth = 2.0f
      canvas.drawLine(offset + 3f, 0f, offset + size + 3f, size.toFloat(), paint)
      // Fine stitch line
      paint.color = Color.argb(190, 235, 190, 140)
      paint.strokeWidth = 1.6f
      canvas.drawLine(offset, 0f, offset + size, size.toFloat(), paint)
      canvas.drawLine(offset, size.toFloat(), offset + size, 0f, paint)
      offset += step
    }

    // Thick stitched border piping
    paint.color = Color.rgb(122, 62, 26)
    paint.strokeWidth = 26f
    canvas.drawRoundRect(RectF(14f, 14f, size - 14f, size - 14f), 28f, 28f, paint)
    paint.color = Color.rgb(225, 166, 108)
    paint.strokeWidth = 3f
    canvas.drawRoundRect(RectF(26f, 26f, size - 26f, size - 26f), 22f, 22f, paint)

    // Subtle dark embroidered crest monogram in center
    val cx = size * 0.5f
    val cy = size * 0.48f
    paint.style = Paint.Style.STROKE
    paint.color = Color.argb(200, 38, 22, 12)
    paint.strokeWidth = 8f
    canvas.drawRoundRect(RectF(cx - 52f, cy - 30f, cx + 52f, cy + 30f), 16f, 16f, paint)
    paint.style = Paint.Style.FILL
    paint.textSize = 46f
    paint.textAlign = Paint.Align.CENTER
    paint.isFakeBoldText = true
    canvas.drawText("GT", cx, cy + 16f, paint)
    return bmp
  }

  private fun createDarkCarpetBitmap(size: Int): Bitmap {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(size * size)
    for (y in 0 until size) {
      for (x in 0 until size) {
        val n1 = hash2(x, y, 7)
        val n2 = hash2(x / 2, y / 2, 23)
        val v = (24 + n1 * 14f + n2 * 10f).toInt().coerceIn(14, 48)
        pixels[y * size + x] = Color.rgb(v + 2, v + 1, v)
      }
    }
    bmp.setPixels(pixels, 0, size, 0, 0, size, size)
    return bmp
  }

  private fun createGaugeClusterBitmap(w: Int, h: Int): Bitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    // Piano black recessed housing
    val bgGrad = LinearGradient(0f, 0f, 0f, h.toFloat(), Color.rgb(18, 20, 26), Color.rgb(6, 7, 10), Shader.TileMode.CLAMP)
    paint.shader = bgGrad
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    paint.shader = null

    // Left TFT screen (Engine RPM / Boost / Oil)
    drawTftScreen(canvas, RectF(34f, 44f, 306f, h - 44f), isLeft = true)
    // Right TFT screen (Telemetry / Gear / Drive Mode)
    drawTftScreen(canvas, RectF(w - 306f, 44f, w - 34f, h - 44f), isLeft = false)

    // Center analog chronograph speedometer (Bugatti Chiron 500 km/h style)
    val cx = w * 0.5f
    val cy = h * 0.52f
    val r = h * 0.43f
    paint.shader = RadialGradient(cx, cy, r * 1.15f, Color.rgb(34, 38, 46), Color.rgb(10, 11, 14), Shader.TileMode.CLAMP)
    canvas.drawCircle(cx, cy, r + 14f, paint)
    paint.shader = null

    // Polished silver bezel rings
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 9f
    paint.color = Color.rgb(198, 204, 214)
    canvas.drawCircle(cx, cy, r + 9f, paint)
    paint.strokeWidth = 2.5f
    paint.color = Color.rgb(90, 96, 108)
    canvas.drawCircle(cx, cy, r - 4f, paint)

    // Inner dial ticks + crisp numbers
    val totalTicks = 40
    for (i in 0..totalTicks) {
      val frac = i.toFloat() / totalTicks
      val deg = 315f - frac * 270f
      val rad = Math.toRadians(deg.toDouble())
      val isMajor = i % 4 == 0
      val inner = r * (if (isMajor) 0.72f else 0.80f)
      val outer = r * 0.89f
      paint.color = if (frac >= 0.82f) Color.rgb(238, 66, 54) else Color.rgb(238, 242, 248)
      paint.strokeWidth = if (isMajor) 4.2f else 2.0f
      canvas.drawLine(
        cx + sin(rad).toFloat() * inner,
        cy + cos(rad).toFloat() * inner,
        cx + sin(rad).toFloat() * outer,
        cy + cos(rad).toFloat() * outer,
        paint,
      )
    }

    paint.style = Paint.Style.FILL
    paint.color = Color.rgb(236, 240, 246)
    paint.textAlign = Paint.Align.CENTER
    paint.textSize = 23f
    val labels = listOf("0", "50", "100", "150", "200", "250", "300", "350", "400", "450", "500")
    for (idx in labels.indices) {
      val frac = idx.toFloat() / (labels.size - 1)
      val deg = 315f - frac * 270f
      val rad = Math.toRadians(deg.toDouble())
      val lx = cx + sin(rad).toFloat() * (r * 0.56f)
      val ly = cy + cos(rad).toFloat() * (r * 0.56f) + 8f
      canvas.drawText(labels[idx], lx, ly, paint)
    }

    paint.color = Color.rgb(165, 178, 198)
    paint.textSize = 18f
    canvas.drawText("KM/H", cx, cy + r * 0.42f, paint)
    paint.color = Color.rgb(86, 174, 255)
    paint.textSize = 16f
    canvas.drawText("SPORT", cx, cy - r * 0.25f, paint)

    // Subtle glass sheen across cluster
    paint.shader =
      LinearGradient(
        0f,
        0f,
        w * 0.4f,
        h * 0.7f,
        Color.argb(26, 255, 255, 255),
        Color.argb(0, 255, 255, 255),
        Shader.TileMode.CLAMP,
      )
    canvas.drawRect(0f, 0f, w.toFloat(), h * 0.55f, paint)
    paint.shader = null
    return bmp
  }

  private fun drawTftScreen(canvas: Canvas, rect: RectF, isLeft: Boolean) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.shader =
      LinearGradient(
        rect.left,
        rect.top,
        rect.left,
        rect.bottom,
        Color.rgb(10, 22, 38),
        Color.rgb(4, 10, 18),
        Shader.TileMode.CLAMP,
      )
    canvas.drawRoundRect(rect, 22f, 22f, paint)
    paint.shader = null
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 3f
    paint.color = Color.rgb(72, 112, 165)
    canvas.drawRoundRect(rect, 22f, 22f, paint)

    val cx = rect.centerX()
    val cy = rect.centerY()
    paint.style = Paint.Style.STROKE
    if (isLeft) {
      // Tach arc ring
      val ar = rect.height() * 0.34f
      val arcRect = RectF(cx - ar, cy - ar, cx + ar, cy + ar)
      paint.strokeWidth = 10f
      paint.color = Color.rgb(34, 58, 86)
      canvas.drawArc(arcRect, 140f, 260f, false, paint)
      paint.color = Color.rgb(66, 178, 255)
      canvas.drawArc(arcRect, 140f, 160f, false, paint)
      paint.color = Color.rgb(238, 66, 54)
      canvas.drawArc(arcRect, 350f, 50f, false, paint)

      paint.style = Paint.Style.FILL
      paint.textAlign = Paint.Align.CENTER
      paint.color = Color.rgb(220, 232, 248)
      paint.textSize = 26f
      canvas.drawText("RPM", cx, cy - 6f, paint)
      paint.color = Color.rgb(122, 186, 255)
      paint.textSize = 19f
      canvas.drawText("W16 • 1500", cx, cy + 28f, paint)
      paint.color = Color.rgb(148, 164, 184)
      paint.textSize = 16f
      canvas.drawText("OIL 96°C   BOOST 1.8", cx, rect.bottom - 26f, paint)
    } else {
      paint.style = Paint.Style.FILL
      paint.textAlign = Paint.Align.CENTER
      paint.color = Color.rgb(124, 198, 255)
      paint.textSize = 20f
      canvas.drawText("TELEMETRY", cx, rect.top + 48f, paint)
      paint.color = Color.rgb(238, 242, 248)
      paint.textSize = 46f
      paint.isFakeBoldText = true
      canvas.drawText("D", cx, cy - 2f, paint)
      paint.isFakeBoldText = false
      paint.color = Color.rgb(156, 172, 192)
      paint.textSize = 17f
      canvas.drawText("TRACTION ON", cx, cy + 38f, paint)
      paint.color = Color.rgb(98, 212, 152)
      canvas.drawText("AERO READY", cx, rect.bottom - 28f, paint)
    }
  }

  private fun createDoorCardBitmap(size: Int): Bitmap {
    val bmp = createTanLeatherBitmap(size)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    // Upper dark carbon trim band
    paint.color = Color.rgb(26, 28, 34)
    canvas.drawRect(0f, 0f, size.toFloat(), size * 0.16f, paint)
    // Subtle dark recessed armrest pocket curve
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 10f
    paint.color = Color.argb(120, 72, 34, 14)
    val path = Path()
    path.moveTo(size * 0.10f, size * 0.36f)
    path.quadTo(size * 0.50f, size * 0.68f, size * 0.90f, size * 0.34f)
    canvas.drawPath(path, paint)
    // Cream stitch seam following pocket
    paint.strokeWidth = 2.5f
    paint.color = Color.argb(175, 240, 196, 148)
    canvas.drawPath(path, paint)
    // Lower black carpet pocket
    paint.style = Paint.Style.FILL
    paint.color = Color.rgb(24, 24, 26)
    canvas.drawRect(0f, size * 0.78f, size.toFloat(), size.toFloat(), paint)
    // Speaker grille circles bottom-front
    paint.color = Color.rgb(10, 10, 12)
    val spCx = size * 0.76f
    val spCy = size * 0.89f
    for (dy in -3..3) {
      for (dx in -4..4) {
        if (dx * dx + dy * dy <= 16) {
          canvas.drawCircle(spCx + dx * 8f, spCy + dy * 8f, 2.2f, paint)
        }
      }
    }
    return bmp
  }

  private fun buildFlatBottomSteeringRim(
    majorRadius: Float,
    minorRadius: Float,
    majorSegs: Int,
    minorSegs: Int,
  ): Mesh {
    val verts = FloatArray((majorSegs + 1) * (minorSegs + 1) * 8)
    val indices = ShortArray(majorSegs * minorSegs * 6)
    var vi = 0
    for (i in 0..majorSegs) {
      val u = i.toFloat() / majorSegs
      val a = (u * 2.0 * PI).toFloat()
      val cx = sin(a) * majorRadius
      val rawY = cos(a) * majorRadius
      val cy = if (rawY < -majorRadius * 0.82f) -majorRadius * 0.82f else rawY
      // Approximate radial outward direction in XY plane
      val len = sqrt(cx * cx + cy * cy).coerceAtLeast(1e-4f)
      val rx = cx / len
      val ry = cy / len
      // Subtle ergonomic grip thickening at 9 and 3 o'clock
      val gripFactor = abs(sin(a))
      val tubeR = minorRadius * (0.94f + 0.14f * gripFactor * gripFactor)

      for (j in 0..minorSegs) {
        val v = j.toFloat() / minorSegs
        val b = (v * 2.0 * PI).toFloat()
        val cb = cos(b)
        val sb = sin(b)
        val nx = rx * cb
        val ny = ry * cb
        val nz = sb
        verts[vi++] = cx + nx * tubeR
        verts[vi++] = cy + ny * tubeR
        verts[vi++] = nz * tubeR
        verts[vi++] = nx
        verts[vi++] = ny
        verts[vi++] = nz
        verts[vi++] = u * 4f
        verts[vi++] = v
      }
    }
    var ii = 0
    val row = minorSegs + 1
    for (i in 0 until majorSegs) {
      for (j in 0 until minorSegs) {
        val a = (i * row + j).toShort()
        val b = ((i + 1) * row + j).toShort()
        val c = ((i + 1) * row + j + 1).toShort()
        val d = (i * row + j + 1).toShort()
        indices[ii++] = a
        indices[ii++] = b
        indices[ii++] = c
        indices[ii++] = a
        indices[ii++] = c
        indices[ii++] = d
      }
    }
    return Mesh(verts, indices)
  }

  private fun buildLoftedTube(
    sections: List<Triple<Float, Float, Float>>,
    xRadii: List<Float>,
    yRadii: List<Float>,
    segs: Int,
    uTile: Float = 2f,
    vTile: Float = 2f,
    closeEnds: Boolean = true,
  ): Mesh {
    val rings = sections.size
    val row = segs + 1
    val vertCount = rings * row
    val verts = FloatArray(vertCount * 8)
    var vi = 0
    for (r in 0 until rings) {
      val (cx, cy, cz) = sections[r]
      val rx = xRadii[r]
      val ry = yRadii[r]
      val v = r.toFloat() / (rings - 1).coerceAtLeast(1) * vTile
      for (s in 0..segs) {
        val u = s.toFloat() / segs
        val a = (u * 2.0 * PI).toFloat()
        val nx = cos(a)
        val ny = sin(a)
        verts[vi++] = cx + nx * rx
        verts[vi++] = cy + ny * ry
        verts[vi++] = cz
        verts[vi++] = nx
        verts[vi++] = ny
        verts[vi++] = 0.08f
        verts[vi++] = u * uTile
        verts[vi++] = v
      }
    }
    val triCount = (rings - 1) * segs * 6
    val indices = ShortArray(triCount)
    var ii = 0
    for (r in 0 until rings - 1) {
      for (s in 0 until segs) {
        val a = (r * row + s).toShort()
        val b = ((r + 1) * row + s).toShort()
        val c = ((r + 1) * row + s + 1).toShort()
        val d = (r * row + s + 1).toShort()
        indices[ii++] = a
        indices[ii++] = c
        indices[ii++] = b
        indices[ii++] = a
        indices[ii++] = d
        indices[ii++] = c
      }
    }
    return Mesh(verts, indices)
  }

  private fun buildCurvedDashboardMesh(): Mesh {
    // Sweeping horizontal lofted upper cognac leather dash spanning X = -0.78 to +0.78
    val xSteps = 28
    val pSteps = 14
    val verts = FloatArray((xSteps + 1) * (pSteps + 1) * 8)
    val indices = ShortArray(xSteps * pSteps * 6)
    var vi = 0
    for (ix in 0..xSteps) {
      val u = ix.toFloat() / xSteps
      val x = -0.78f + u * 1.56f
      // Gentle wrap curvature toward the driver & passenger doors
      val curveZ = 0.085f * (x / 0.78f) * (x / 0.78f)
      // Slight sculpted dip toward the center console
      val centerDip = 0.030f * (1f - (x / 0.78f) * (x / 0.78f))
      val baseY = 0.742f - centerDip
      val baseZ = 0.56f + curveZ
      for (ip in 0..pSteps) {
        val v = ip.toFloat() / pSteps
        val a = (v * 2.0 * PI).toFloat()
        val py = sin(a) * 0.115f
        val pz = cos(a) * 0.225f
        verts[vi++] = x
        verts[vi++] = baseY + py
        verts[vi++] = baseZ + pz
        verts[vi++] = (x / 0.78f) * 0.12f
        verts[vi++] = sin(a)
        verts[vi++] = cos(a)
        verts[vi++] = u * 2.5f
        verts[vi++] = v * 1.5f
      }
    }
    var ii = 0
    val row = pSteps + 1
    for (ix in 0 until xSteps) {
      for (ip in 0 until pSteps) {
        val a = (ix * row + ip).toShort()
        val b = ((ix + 1) * row + ip).toShort()
        val c = ((ix + 1) * row + ip + 1).toShort()
        val d = (ix * row + ip + 1).toShort()
        indices[ii++] = a
        indices[ii++] = b
        indices[ii++] = c
        indices[ii++] = a
        indices[ii++] = c
        indices[ii++] = d
      }
    }
    return Mesh(verts, indices)
  }

  private fun buildBinnacleHoodMesh(): Mesh {
    // Arched rounded leather instrument hood directly over the driver's 3-pod cluster at x = -0.35
    val aSteps = 18
    val zSteps = 8
    val verts = FloatArray((aSteps + 1) * (zSteps + 1) * 8)
    val indices = ShortArray(aSteps * zSteps * 6)
    var vi = 0
    for (iz in 0..zSteps) {
      val v = iz.toFloat() / zSteps
      val z = 0.44f + v * 0.20f
      val taper = 1f - 0.10f * v
      for (ia in 0..aSteps) {
        val u = ia.toFloat() / aSteps
        val a = (-0.12f + u * 1.24f) * PI.toFloat()
        val x = cos(a) * 0.235f * taper
        val y = sin(a) * 0.125f * taper
        verts[vi++] = x
        verts[vi++] = y
        verts[vi++] = z
        verts[vi++] = cos(a)
        verts[vi++] = sin(a)
        verts[vi++] = 0.18f
        verts[vi++] = u * 1.6f
        verts[vi++] = v
      }
    }
    var ii = 0
    val row = aSteps + 1
    for (iz in 0 until zSteps) {
      for (ia in 0 until aSteps) {
        val a = (iz * row + ia).toShort()
        val b = ((iz + 1) * row + ia).toShort()
        val c = ((iz + 1) * row + ia + 1).toShort()
        val d = (iz * row + ia + 1).toShort()
        indices[ii++] = a
        indices[ii++] = c
        indices[ii++] = b
        indices[ii++] = a
        indices[ii++] = d
        indices[ii++] = c
      }
    }
    return Mesh(verts, indices)
  }

  private fun buildCLineConsoleMesh(): Mesh {
    // Iconic sweeping Bugatti Chiron C-line center arch from dash waterfall back along center tunnel
    val steps = 20
    val segs = 12
    val verts = FloatArray((steps + 1) * (segs + 1) * 8)
    val indices = ShortArray(steps * segs * 6)
    var vi = 0
    for (i in 0..steps) {
      val t = i.toFloat() / steps
      // Smooth S-curve sweeping from (0, 0.72, 0.56) down to (0, 0.44, 0.12) and back to (0, 0.44, -0.58)
      val z = 0.58f - t * 1.18f
      val y = if (t < 0.45f) {
        val s = t / 0.45f
        0.74f - s * s * (3f - 2f * s) * 0.30f
      } else {
        0.44f - (t - 0.45f) * 0.03f
      }
      val rx = 0.115f + 0.035f * sin(t * PI.toFloat())
      val ry = if (t < 0.45f) 0.095f else 0.125f
      for (j in 0..segs) {
        val u = j.toFloat() / segs
        val a = (u * 2.0 * PI).toFloat()
        val nx = cos(a)
        val ny = sin(a)
        verts[vi++] = nx * rx
        verts[vi++] = y + ny * ry
        verts[vi++] = z
        verts[vi++] = nx
        verts[vi++] = ny
        verts[vi++] = 0.25f
        verts[vi++] = u * 1.4f
        verts[vi++] = t * 2.2f
      }
    }
    var ii = 0
    val row = segs + 1
    for (i in 0 until steps) {
      for (j in 0 until segs) {
        val a = (i * row + j).toShort()
        val b = ((i + 1) * row + j).toShort()
        val c = ((i + 1) * row + j + 1).toShort()
        val d = (i * row + j + 1).toShort()
        indices[ii++] = a
        indices[ii++] = b
        indices[ii++] = c
        indices[ii++] = a
        indices[ii++] = c
        indices[ii++] = d
      }
    }
    return Mesh(verts, indices)
  }

  private fun buildSculptedCushionMesh(): Mesh {
    // Contoured ribbed seat cushion with puffed side thigh bolsters
    val nx = 18
    val nz = 12
    val verts = FloatArray((nx + 1) * (nz + 1) * 8)
    val indices = ShortArray(nx * nz * 6)
    var vi = 0
    for (iz in 0..nz) {
      val v = iz.toFloat() / nz
      val z = -0.24f + v * 0.48f
      val frontRound = sin(v * PI.toFloat()).coerceAtLeast(0.18f)
      for (ix in 0..nx) {
        val u = ix.toFloat() / nx
        val x = -0.24f + u * 0.48f
        val xNorm = abs(x) / 0.24f
        // Deep sport bucket cradle: raised thigh bolsters near |x| ~ 0.19
        val bolster = if (xNorm > 0.62f) sin(((xNorm - 0.62f) / 0.38f) * PI.toFloat()) * 0.068f else 0f
        val dome = (1f - xNorm * xNorm * 0.35f) * 0.018f
        val y = (bolster + dome) * (0.65f + 0.35f * frontRound)
        val nxv = if (xNorm > 0.62f) (if (x > 0f) -0.45f else 0.45f) else 0f
        val nyv = sqrt((1f - nxv * nxv).coerceAtLeast(0.1f))
        verts[vi++] = x
        verts[vi++] = y
        verts[vi++] = z
        verts[vi++] = nxv
        verts[vi++] = nyv
        verts[vi++] = (v - 0.5f) * 0.22f
        verts[vi++] = u
        verts[vi++] = v
      }
    }
    var ii = 0
    val row = nx + 1
    for (iz in 0 until nz) {
      for (ix in 0 until nx) {
        val a = (iz * row + ix).toShort()
        val b = ((iz + 1) * row + ix).toShort()
        val c = ((iz + 1) * row + ix + 1).toShort()
        val d = (iz * row + ix + 1).toShort()
        indices[ii++] = a
        indices[ii++] = b
        indices[ii++] = c
        indices[ii++] = a
        indices[ii++] = c
        indices[ii++] = d
      }
    }
    return Mesh(verts, indices)
  }

  private fun buildSculptedBackrestMesh(): Mesh {
    // Tall contoured sport bucket backrest tapering gently toward integrated headrest
    val nx = 18
    val ny = 18
    val verts = FloatArray((nx + 1) * (ny + 1) * 8)
    val indices = ShortArray(nx * ny * 6)
    var vi = 0
    for (iy in 0..ny) {
      val v = iy.toFloat() / ny
      val y = v * 0.68f
      // Wide shoulders around v = 0.62, tapered headrest at top
      val widthScale =
        when {
          v < 0.72f -> 0.92f + 0.16f * sin(v * PI.toFloat())
          else -> {
            val t = (v - 0.72f) / 0.28f
            1.02f - 0.52f * t * t
          }
        }
      val spineCurveZ = -sin(v * PI.toFloat()) * 0.045f
      for (ix in 0..nx) {
        val u = ix.toFloat() / nx
        val x = (-0.23f + u * 0.46f) * widthScale
        val xNorm = abs(-1f + u * 2f)
        val wing = if (xNorm > 0.60f && v < 0.78f) sin(((xNorm - 0.60f) / 0.40f) * PI.toFloat()) * 0.088f else 0f
        val z = spineCurveZ + wing
        val nxv = if (xNorm > 0.60f) (if (u > 0.5f) -0.42f else 0.42f) else 0f
        verts[vi++] = x
        verts[vi++] = y
        verts[vi++] = z
        verts[vi++] = nxv
        verts[vi++] = 0.12f
        verts[vi++] = sqrt((1f - nxv * nxv - 0.014f).coerceAtLeast(0.1f))
        verts[vi++] = u
        verts[vi++] = v
      }
    }
    var ii = 0
    val row = nx + 1
    for (iy in 0 until ny) {
      for (ix in 0 until nx) {
        val a = (iy * row + ix).toShort()
        val b = ((iy + 1) * row + ix).toShort()
        val c = ((iy + 1) * row + ix + 1).toShort()
        val d = (iy * row + ix + 1).toShort()
        indices[ii++] = a
        indices[ii++] = c
        indices[ii++] = b
        indices[ii++] = a
        indices[ii++] = d
        indices[ii++] = c
      }
    }
    return Mesh(verts, indices)
  }

  private fun buildSculptedDoorCardMesh(): Mesh {
    // Smooth gently bowed inner door panel centered at origin, facing +X (flipped via scale -1 for +X side)
    val nz = 14
    val ny = 10
    val verts = FloatArray((nz + 1) * (ny + 1) * 8)
    val indices = ShortArray(nz * ny * 6)
    var vi = 0
    for (iy in 0..ny) {
      val v = iy.toFloat() / ny
      val y = -0.24f + v * 0.48f
      val bulge = sin(v * PI.toFloat()) * 0.048f
      for (iz in 0..nz) {
        val u = iz.toFloat() / nz
        val z = -0.78f + u * 1.56f
        val x = bulge * (0.75f + 0.25f * sin(u * PI.toFloat()))
        verts[vi++] = x
        verts[vi++] = y
        verts[vi++] = z
        verts[vi++] = 0.96f
        verts[vi++] = cos(v * PI.toFloat()) * 0.25f
        verts[vi++] = 0f
        verts[vi++] = u
        verts[vi++] = 1f - v
      }
    }
    var ii = 0
    val row = nz + 1
    for (iy in 0 until ny) {
      for (iz in 0 until nz) {
        val a = (iy * row + iz).toShort()
        val b = ((iy + 1) * row + iz).toShort()
        val c = ((iy + 1) * row + iz + 1).toShort()
        val d = (iy * row + iz + 1).toShort()
        indices[ii++] = a
        indices[ii++] = b
        indices[ii++] = c
        indices[ii++] = a
        indices[ii++] = c
        indices[ii++] = d
      }
    }
    return Mesh(verts, indices)
  }

  private fun buildCrownedHoodMesh(): Mesh {
    // Sleek sculpted curved hood stretching forward beyond the cowl (x: -0.78..+0.78, z: 0.78..2.18)
    val nx = 16
    val nz = 10
    val verts = FloatArray((nx + 1) * (nz + 1) * 8)
    val indices = ShortArray(nx * nz * 6)
    var vi = 0
    for (iz in 0..nz) {
      val v = iz.toFloat() / nz
      val z = 0.78f + v * 1.40f
      val slopeY = 0.78f - v * 0.14f
      val taper = 1f - v * 0.08f
      for (ix in 0..nx) {
        val u = ix.toFloat() / nx
        val xn = -1f + u * 2f
        val x = xn * 0.78f * taper
        val crown = (1f - xn * xn) * 0.042f + if (abs(xn) > 0.72f) (abs(xn) - 0.72f) * 0.12f else 0f
        verts[vi++] = x
        verts[vi++] = slopeY + crown
        verts[vi++] = z
        verts[vi++] = -xn * 0.14f
        verts[vi++] = 0.98f
        verts[vi++] = 0.12f
        verts[vi++] = u
        verts[vi++] = v
      }
    }
    var ii = 0
    val row = nx + 1
    for (iz in 0 until nz) {
      for (ix in 0 until nx) {
        val a = (iz * row + ix).toShort()
        val b = ((iz + 1) * row + ix).toShort()
        val c = ((iz + 1) * row + ix + 1).toShort()
        val d = (iz * row + ix + 1).toShort()
        indices[ii++] = a
        indices[ii++] = c
        indices[ii++] = b
        indices[ii++] = a
        indices[ii++] = d
        indices[ii++] = c
      }
    }
    return Mesh(verts, indices)
  }
}

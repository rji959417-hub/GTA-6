package com.example.ui.hud

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.game.state.ArmorySkinDef
import com.example.game.state.GunSilhouetteShape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ArmoryGunIllustration(
  shape: GunSilhouetteShape,
  skin: ArmorySkinDef,
  modifier: Modifier = Modifier,
  showAura: Boolean = false,
  tiltDeg: Float = 0f,
  zoomFactor: Float = 1f,
  pivotDragX: Float = 0f,
) {
  val primary = Color(skin.primaryHex)
  val secondary = Color(skin.secondaryHex)
  val accent = Color(skin.accentHex)
  val aura = Color(skin.auraHex)

  val transition = rememberInfiniteTransition(label = "armory_aura")
  val pulse by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = (2.0 * PI).toFloat(),
      animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
      label = "aura_phase",
    )

  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f) return@Canvas

    if (showAura) {
      drawWeaponAura(w, h, aura, accent, pulse)
    }

    val totalScale = zoomFactor.coerceIn(0.85f, 1.55f)
    val rot = tiltDeg.coerceIn(-18f, 18f) + pivotDragX * 0.04f
    withTransform({
      scale(totalScale, totalScale, pivot = Offset(w * 0.5f, h * 0.52f))
      rotate(degrees = rot, pivot = Offset(w * 0.5f, h * 0.52f))
      translate(left = pivotDragX * 0.12f)
    }) {
      drawGunSilhouette(
        w = w,
        h = h,
        shape = shape,
        primary = primary,
        secondary = secondary,
        accent = accent,
        hasHeartDecal = skin.hasHeartDecal,
        showDetail = showAura,
      )
    }
  }
}

private fun DrawScope.drawWeaponAura(
  w: Float,
  h: Float,
  aura: Color,
  accent: Color,
  phase: Float,
) {
  val cx = w * 0.48f
  val cy = h * 0.48f
  drawOval(
    brush =
      Brush.radialGradient(
        colors = listOf(aura.copy(alpha = 0.48f), accent.copy(alpha = 0.22f), Color.Transparent),
        center = Offset(cx, cy),
        radius = w * 0.46f,
      ),
    topLeft = Offset(w * 0.06f, h * 0.06f),
    size = Size(w * 0.88f, h * 0.84f),
  )

  for (i in 0 until 7) {
    val t = i / 6f
    val fx = w * (0.20f + t * 0.56f)
    val sway = sin(phase + i * 1.15f) * h * 0.06f
    val flameH = h * (0.22f + 0.07f * cos(phase * 1.2f + i))
    val path =
      Path().apply {
        moveTo(fx - w * 0.055f, cy + h * 0.05f)
        cubicTo(
          fx - w * 0.04f,
          cy - flameH * 0.55f + sway,
          fx + w * 0.02f,
          cy - flameH + sway,
          fx + w * 0.01f,
          cy - flameH * 1.12f + sway,
        )
        cubicTo(
          fx + w * 0.055f,
          cy - flameH * 0.50f,
          fx + w * 0.065f,
          cy + h * 0.02f,
          fx + w * 0.045f,
          cy + h * 0.07f,
        )
        close()
      }
    drawPath(
      path = path,
      brush =
        Brush.verticalGradient(
          colors = listOf(accent.copy(alpha = 0.36f), aura.copy(alpha = 0.20f), Color.Transparent),
          startY = cy - flameH * 1.1f,
          endY = cy + h * 0.10f,
        ),
    )
  }

  for (p in 0 until 10) {
    val px = w * (0.16f + ((p * 0.073f + sin(phase * 0.5f + p) * 0.02f)).coerceIn(0f, 0.72f))
    val py = h * (0.24f + 0.40f * ((p * 0.37f + phase * 0.08f) % 1f))
    drawCircle(
      color = accent.copy(alpha = 0.55f),
      radius = (1.8f + (p % 3)).coerceAtMost(4f),
      center = Offset(px, py),
    )
  }
}

private fun DrawScope.drawGunSilhouette(
  w: Float,
  h: Float,
  shape: GunSilhouetteShape,
  primary: Color,
  secondary: Color,
  accent: Color,
  hasHeartDecal: Boolean,
  showDetail: Boolean,
) {
  val metalDark = Color(0xFF1A1E28)
  val metalHighlight = Color(0xFFDCE4F2).copy(alpha = 0.45f)
  val bodyBrush =
    Brush.linearGradient(
      colors = listOf(primary, secondary, primary.copy(alpha = 0.92f)),
      start = Offset(w * 0.12f, h * 0.28f),
      end = Offset(w * 0.88f, h * 0.72f),
    )

  if (shape == GunSilhouetteShape.PISTOL_FRAME) {
    // Crisp Desert Eagle / tactical pistol silhouette
    val grip =
      Path().apply {
        moveTo(w * 0.28f, h * 0.46f)
        lineTo(w * 0.42f, h * 0.46f)
        lineTo(w * 0.36f, h * 0.80f)
        lineTo(w * 0.21f, h * 0.78f)
        close()
      }
    drawPath(grip, brush = Brush.verticalGradient(listOf(secondary, metalDark)))
    drawRoundRect(
      brush = bodyBrush,
      topLeft = Offset(w * 0.24f, h * 0.26f),
      size = Size(w * 0.52f, h * 0.20f),
      cornerRadius = CornerRadius(6f, 6f),
    )
    drawRect(
      color = metalDark,
      topLeft = Offset(w * 0.28f, h * 0.44f),
      size = Size(w * 0.44f, h * 0.07f),
    )
    drawLine(
      color = accent,
      start = Offset(w * 0.28f, h * 0.33f),
      end = Offset(w * 0.72f, h * 0.33f),
      strokeWidth = h * 0.022f,
      cap = StrokeCap.Round,
    )
    if (hasHeartDecal) {
      drawHeart(Offset(w * 0.48f, h * 0.35f), h * 0.065f, secondary.copy(alpha = 0.9f))
    }
    return
  }

  val cy = h * 0.43f

  // 1. Stock (varies by gun archetype)
  when (shape) {
    GunSilhouetteShape.SCAR_MODULAR, GunSilhouetteShape.LMG_HEAVY -> {
      val stock =
        Path().apply {
          moveTo(w * 0.10f, cy - h * 0.05f)
          lineTo(w * 0.27f, cy - h * 0.08f)
          lineTo(w * 0.27f, cy + h * 0.11f)
          lineTo(w * 0.14f, cy + h * 0.19f)
          lineTo(w * 0.09f, cy + h * 0.18f)
          close()
        }
      drawPath(stock, brush = bodyBrush)
      drawLine(
        color = metalDark.copy(alpha = 0.7f),
        start = Offset(w * 0.10f, cy - h * 0.04f),
        end = Offset(w * 0.10f, cy + h * 0.18f),
        strokeWidth = w * 0.015f,
      )
    }
    GunSilhouetteShape.AK_CLASSIC -> {
      val stock =
        Path().apply {
          moveTo(w * 0.08f, cy + h * 0.01f)
          lineTo(w * 0.28f, cy - h * 0.06f)
          lineTo(w * 0.28f, cy + h * 0.08f)
          lineTo(w * 0.09f, cy + h * 0.18f)
          close()
        }
      drawPath(stock, color = secondary)
    }
    GunSilhouetteShape.M4_CARBINE, GunSilhouetteShape.SNIPER_BOLT -> {
      val stock =
        Path().apply {
          moveTo(w * 0.09f, cy - h * 0.06f)
          lineTo(w * 0.27f, cy - h * 0.05f)
          lineTo(w * 0.27f, cy + h * 0.07f)
          lineTo(w * 0.11f, cy + h * 0.16f)
          close()
        }
      drawPath(stock, brush = bodyBrush)
      drawRect(color = metalDark, topLeft = Offset(w * 0.21f, cy - h * 0.03f), size = Size(w * 0.08f, h * 0.05f))
    }
    GunSilhouetteShape.SMG_COMPACT -> {
      drawLine(
        color = metalDark,
        start = Offset(w * 0.13f, cy + h * 0.02f),
        end = Offset(w * 0.29f, cy - h * 0.02f),
        strokeWidth = h * 0.035f,
        cap = StrokeCap.Round,
      )
    }
    GunSilhouetteShape.SHOTGUN_PUMP -> {
      val stock =
        Path().apply {
          moveTo(w * 0.09f, cy + h * 0.03f)
          lineTo(w * 0.30f, cy - h * 0.03f)
          lineTo(w * 0.30f, cy + h * 0.09f)
          lineTo(w * 0.11f, cy + h * 0.18f)
          close()
        }
      drawPath(stock, brush = bodyBrush)
    }
    GunSilhouetteShape.BULLPUP -> {
      drawRoundRect(
        brush = bodyBrush,
        topLeft = Offset(w * 0.14f, cy - h * 0.07f),
        size = Size(w * 0.20f, h * 0.19f),
        cornerRadius = CornerRadius(6f, 6f),
      )
    }
    GunSilhouetteShape.PISTOL_FRAME -> Unit
  }

  // 2. Main Receiver & Handguard
  val recStartX = if (shape == GunSilhouetteShape.BULLPUP) w * 0.16f else w * 0.26f
  val recW =
    when (shape) {
      GunSilhouetteShape.SMG_COMPACT -> w * 0.38f
      GunSilhouetteShape.SNIPER_BOLT -> w * 0.44f
      GunSilhouetteShape.SHOTGUN_PUMP -> w * 0.46f
      else -> w * 0.43f
    }
  val recH =
    when (shape) {
      GunSilhouetteShape.LMG_HEAVY -> h * 0.18f
      GunSilhouetteShape.SNIPER_BOLT -> h * 0.13f
      else -> h * 0.16f
    }

  drawRoundRect(
    brush = bodyBrush,
    topLeft = Offset(recStartX, cy - recH * 0.55f),
    size = Size(recW, recH),
    cornerRadius = CornerRadius(6f, 6f),
  )

  // Lower metallic receiver strip
  drawRoundRect(
    color = secondary.copy(alpha = 0.85f),
    topLeft = Offset(recStartX + w * 0.02f, cy + recH * 0.05f),
    size = Size(recW * 0.55f, recH * 0.45f),
    cornerRadius = CornerRadius(4f, 4f),
  )

  // Top Picatinny / Optic Rail
  drawRect(
    color = metalDark,
    topLeft = Offset(recStartX + w * 0.02f, cy - recH * 0.65f),
    size = Size(recW * 0.86f, h * 0.026f),
  )

  // 3. Barrel & Muzzle
  val barrelStartX = recStartX + recW - w * 0.01f
  val barrelLen =
    when (shape) {
      GunSilhouetteShape.SNIPER_BOLT -> w * 0.27f
      GunSilhouetteShape.SMG_COMPACT -> w * 0.15f
      GunSilhouetteShape.BULLPUP -> w * 0.18f
      else -> w * 0.22f
    }
  drawRect(
    brush = Brush.horizontalGradient(listOf(primary, metalDark, secondary)),
    topLeft = Offset(barrelStartX, cy - h * 0.026f),
    size = Size(barrelLen, h * 0.044f),
  )
  if (shape == GunSilhouetteShape.SHOTGUN_PUMP) {
    // Under-barrel shotgun tube
    drawRect(
      color = primary.copy(alpha = 0.9f),
      topLeft = Offset(barrelStartX - w * 0.10f, cy + h * 0.032f),
      size = Size(barrelLen + w * 0.05f, h * 0.038f),
    )
  }
  // Muzzle brake / flash hider
  val muzX = barrelStartX + barrelLen - w * 0.015f
  drawRoundRect(
    color = primary,
    topLeft = Offset(muzX, cy - h * 0.036f),
    size = Size(w * 0.048f, h * 0.064f),
    cornerRadius = CornerRadius(3f, 3f),
  )

  // 4. Sights / Scope
  when (shape) {
    GunSilhouetteShape.SNIPER_BOLT -> {
      // Sniper Scope
      drawRoundRect(
        color = metalDark,
        topLeft = Offset(recStartX + w * 0.08f, cy - recH * 1.12f),
        size = Size(w * 0.24f, h * 0.07f),
        cornerRadius = CornerRadius(5f, 5f),
      )
      drawCircle(color = accent, radius = h * 0.024f, center = Offset(recStartX + w * 0.31f, cy - recH * 0.84f))
    }
    GunSilhouetteShape.BULLPUP -> {
      // FAMAS/Groza carry handle rail
      drawRoundRect(
        color = metalDark,
        topLeft = Offset(recStartX + w * 0.12f, cy - recH * 1.02f),
        size = Size(w * 0.22f, h * 0.055f),
        cornerRadius = CornerRadius(4f, 4f),
      )
    }
    else -> {
      // Front & rear iron sights
      drawRect(color = primary, topLeft = Offset(recStartX + w * 0.02f, cy - recH * 0.95f), size = Size(w * 0.022f, h * 0.055f))
      drawRect(color = primary, topLeft = Offset(recStartX + recW - w * 0.04f, cy - recH * 0.98f), size = Size(w * 0.024f, h * 0.062f))
    }
  }

  // 5. Pistol Grip + Magazine
  val gripX = if (shape == GunSilhouetteShape.BULLPUP) recStartX + w * 0.26f else recStartX + w * 0.07f
  val grip =
    Path().apply {
      moveTo(gripX, cy + recH * 0.45f)
      lineTo(gripX + w * 0.055f, cy + recH * 0.45f)
      lineTo(gripX + w * 0.020f, cy + h * 0.28f)
      lineTo(gripX - w * 0.032f, cy + h * 0.27f)
      close()
    }
  drawPath(grip, brush = Brush.verticalGradient(listOf(secondary, primary)))

  val magX = if (shape == GunSilhouetteShape.BULLPUP) recStartX + w * 0.08f else recStartX + w * 0.18f
  when (shape) {
    GunSilhouetteShape.LMG_HEAVY -> {
      drawRoundRect(
        color = secondary,
        topLeft = Offset(magX - w * 0.02f, cy + recH * 0.45f),
        size = Size(w * 0.13f, h * 0.21f),
        cornerRadius = CornerRadius(6f, 6f),
      )
    }
    GunSilhouetteShape.SHOTGUN_PUMP -> Unit
    else -> {
      val magH = if (shape == GunSilhouetteShape.SMG_COMPACT) h * 0.27f else h * 0.25f
      val curveOffset = if (shape == GunSilhouetteShape.AK_CLASSIC) w * 0.05f else w * 0.025f
      val mag =
        Path().apply {
          moveTo(magX, cy + recH * 0.42f)
          lineTo(magX + w * 0.068f, cy + recH * 0.42f)
          lineTo(magX + w * 0.068f + curveOffset, cy + recH * 0.42f + magH)
          lineTo(magX + curveOffset * 0.85f, cy + recH * 0.42f + magH)
          close()
        }
      drawPath(mag, brush = Brush.verticalGradient(listOf(secondary, metalDark.copy(alpha = 0.78f))))
      drawLine(
        color = accent.copy(alpha = 0.7f),
        start = Offset(magX + w * 0.025f, cy + recH * 0.55f),
        end = Offset(magX + w * 0.025f + curveOffset * 0.75f, cy + recH * 0.35f + magH),
        strokeWidth = w * 0.008f,
      )
    }
  }

  // 6. Specular tactical highlight & heart decals for Cupid-style skins
  drawLine(
    color = metalHighlight,
    start = Offset(recStartX + w * 0.03f, cy - recH * 0.30f),
    end = Offset(recStartX + recW - w * 0.03f, cy - recH * 0.30f),
    strokeWidth = h * 0.016f,
    cap = StrokeCap.Round,
  )
  drawLine(
    color = accent.copy(alpha = 0.85f),
    start = Offset(recStartX + w * 0.12f, cy + recH * 0.02f),
    end = Offset(recStartX + recW * 0.88f, cy + recH * 0.02f),
    strokeWidth = h * 0.014f,
    cap = StrokeCap.Round,
  )

  if (hasHeartDecal) {
    val heartColor = secondary.copy(alpha = 0.94f)
    val heartOutline = Color(0xFFFFFFFF).copy(alpha = 0.55f)
    val positions =
      if (showDetail) {
        listOf(
          Offset(w * 0.17f, cy + h * 0.04f) to h * 0.042f,
          Offset(recStartX + w * 0.09f, cy - h * 0.015f) to h * 0.056f,
          Offset(recStartX + w * 0.23f, cy - h * 0.02f) to h * 0.045f,
          Offset(recStartX + w * 0.34f, cy - h * 0.01f) to h * 0.038f,
        )
      } else {
        listOf(
          Offset(recStartX + w * 0.10f, cy - h * 0.01f) to h * 0.052f,
          Offset(recStartX + w * 0.25f, cy - h * 0.015f) to h * 0.042f,
        )
      }
    for ((pos, r) in positions) {
      drawHeart(pos, r * 1.12f, heartOutline)
      drawHeart(pos, r, heartColor)
    }
  }
}

private fun DrawScope.drawHeart(center: Offset, radius: Float, color: Color) {
  val x = center.x
  val y = center.y
  val p =
    Path().apply {
      moveTo(x, y + radius * 0.72f)
      cubicTo(
        x - radius * 1.15f,
        y + radius * 0.05f,
        x - radius * 0.95f,
        y - radius * 0.88f,
        x,
        y - radius * 0.32f,
      )
      cubicTo(
        x + radius * 0.95f,
        y - radius * 0.88f,
        x + radius * 1.15f,
        y + radius * 0.05f,
        x,
        y + radius * 0.72f,
      )
      close()
    }
  drawPath(p, color = color)
}

package com.example.ui.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class FreeFireHudGlyph {
  FIRE_BLAST,
  SCOPE_RETICLE,
  GRENADE_PINEAPPLE,
  MEDKIT_PLUS,
  BACKPACK_PACK,
  RELOAD_MAG,
  HELP_UP_HEART,
  SWAP_ARROWS,
  PING_FLAG,
  PING_FINGER,
  EMOTE_SMILE,
  QUICK_CHAT_BUBBLE,
  PET_PAW,
  CAMERA_SNAP,
  FREE_LOOK_EYE,
  SPEAKER_ON,
  MIC_ON,
  SQUAD_INVITE,
  EXIT_DOOR,
}

@Composable
fun FreeFireHudCircleGlyph(
  glyph: FreeFireHudGlyph,
  diameter: Dp,
  modifier: Modifier = Modifier,
  tint: Color = Color.White,
  borderColor: Color = Color.White.copy(alpha = 0.42f),
  borderWidth: Dp = 1.2.dp,
  fillColor: Color = Color(0xFF1A1E24).copy(alpha = 0.64f),
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .size(diameter)
        .clip(CircleShape)
        .background(fillColor)
        .border(borderWidth, borderColor, CircleShape),
  ) {
    FreeFireHudGlyphIcon(
      glyph = glyph,
      tint = tint,
      modifier = Modifier.size(diameter * 0.64f),
    )
  }
}

@Composable
fun FreeFireHudGlyphIcon(
  glyph: FreeFireHudGlyph,
  modifier: Modifier = Modifier,
  tint: Color = Color.White,
) {
  Canvas(modifier = modifier) {
    when (glyph) {
      FreeFireHudGlyph.FIRE_BLAST -> drawFireBlastGlyph(tint)
      FreeFireHudGlyph.SCOPE_RETICLE -> drawScopeReticleGlyph(tint)
      FreeFireHudGlyph.GRENADE_PINEAPPLE -> drawGrenadeGlyph(tint)
      FreeFireHudGlyph.MEDKIT_PLUS -> drawMedkitGlyph(tint)
      FreeFireHudGlyph.BACKPACK_PACK -> drawBackpackGlyph(tint)
      FreeFireHudGlyph.RELOAD_MAG -> drawReloadMagGlyph(tint)
      FreeFireHudGlyph.HELP_UP_HEART -> drawHelpUpHeartGlyph(tint)
      FreeFireHudGlyph.SWAP_ARROWS -> drawSwapArrowsGlyph(tint)
      FreeFireHudGlyph.PING_FLAG -> drawPingFlagGlyph(tint)
      FreeFireHudGlyph.PING_FINGER -> drawPingFingerGlyph(tint)
      FreeFireHudGlyph.EMOTE_SMILE -> drawEmoteSmileGlyph(tint)
      FreeFireHudGlyph.QUICK_CHAT_BUBBLE -> drawQuickChatBubbleGlyph(tint)
      FreeFireHudGlyph.PET_PAW -> drawPetPawGlyph(tint)
      FreeFireHudGlyph.CAMERA_SNAP -> drawCameraSnapGlyph(tint)
      FreeFireHudGlyph.FREE_LOOK_EYE -> drawEyeGlyph(tint)
      FreeFireHudGlyph.SPEAKER_ON -> drawSpeakerGlyph(tint)
      FreeFireHudGlyph.MIC_ON -> drawMicGlyph(tint)
      FreeFireHudGlyph.SQUAD_INVITE -> drawSquadInviteGlyph(tint)
      FreeFireHudGlyph.EXIT_DOOR -> drawExitDoorGlyph(tint)
    }
  }
}

private fun DrawScope.drawFireBlastGlyph(tint: Color) {
  val w = size.width
  val h = size.height
  val stroke = Stroke(width = w * 0.065f, cap = StrokeCap.Round, join = StrokeJoin.Round)
  // Muzzle blast cone at bottom-left + diagonal rising rifle cartridge at top-right (Free Fire fire button!)
  drawLine(tint, Offset(w * 0.16f, h * 0.80f), Offset(w * 0.34f, h * 0.62f), strokeWidth = stroke.width, cap = StrokeCap.Round)
  drawLine(tint, Offset(w * 0.13f, h * 0.56f), Offset(w * 0.30f, h * 0.58f), strokeWidth = stroke.width, cap = StrokeCap.Round)
  drawLine(tint, Offset(w * 0.42f, h * 0.86f), Offset(w * 0.40f, h * 0.68f), strokeWidth = stroke.width, cap = StrokeCap.Round)

  rotate(degrees = 42f, pivot = Offset(w * 0.58f, h * 0.42f)) {
    val bw = w * 0.22f
    val bh = h * 0.44f
    val left = w * 0.58f - bw * 0.5f
    val top = h * 0.42f - bh * 0.4f
    drawRoundRect(
      color = tint,
      topLeft = Offset(left, top + bh * 0.28f),
      size = Size(bw, bh * 0.72f),
      cornerRadius = CornerRadius(bw * 0.18f, bw * 0.18f),
    )
    val tip = Path().apply {
      moveTo(left, top + bh * 0.32f)
      lineTo(left + bw * 0.5f, top - bh * 0.08f)
      lineTo(left + bw, top + bh * 0.32f)
      close()
    }
    drawPath(tip, color = tint)
  }
}

private fun DrawScope.drawScopeReticleGlyph(tint: Color) {
  val cx = size.width * 0.5f
  val cy = size.height * 0.5f
  val r = size.minDimension * 0.34f
  val sw = size.minDimension * 0.085f
  drawCircle(color = tint, radius = r, center = Offset(cx, cy), style = Stroke(width = sw))
  drawCircle(color = tint, radius = size.minDimension * 0.075f, center = Offset(cx, cy))
  val inner = r * 0.45f
  val outer = size.minDimension * 0.48f
  drawLine(tint, Offset(cx - outer, cy), Offset(cx - inner, cy), strokeWidth = sw, cap = StrokeCap.Round)
  drawLine(tint, Offset(cx + inner, cy), Offset(cx + outer, cy), strokeWidth = sw, cap = StrokeCap.Round)
  drawLine(tint, Offset(cx, cy - outer), Offset(cx, cy - inner), strokeWidth = sw, cap = StrokeCap.Round)
  drawLine(tint, Offset(cx, cy + inner), Offset(cx, cy + outer), strokeWidth = sw, cap = StrokeCap.Round)
}

private fun DrawScope.drawGrenadeGlyph(tint: Color) {
  val w = size.width
  val h = size.height
  rotate(degrees = -22f, pivot = Offset(w * 0.5f, h * 0.54f)) {
    drawRoundRect(
      color = tint,
      topLeft = Offset(w * 0.31f, h * 0.34f),
      size = Size(w * 0.38f, h * 0.50f),
      cornerRadius = CornerRadius(w * 0.18f, w * 0.18f),
    )
    drawRect(
      color = tint,
      topLeft = Offset(w * 0.42f, h * 0.20f),
      size = Size(w * 0.16f, h * 0.14f),
    )
    drawCircle(
      color = tint,
      radius = w * 0.09f,
      center = Offset(w * 0.66f, h * 0.26f),
      style = Stroke(width = w * 0.055f),
    )
  }
}

private fun DrawScope.drawMedkitGlyph(tint: Color) {
  val w = size.width
  val h = size.height
  val sw = w * 0.07f
  drawRoundRect(
    color = tint,
    topLeft = Offset(w * 0.35f, h * 0.16f),
    size = Size(w * 0.30f, h * 0.14f),
    cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
    style = Stroke(width = sw),
  )
  drawRoundRect(
    color = tint,
    topLeft = Offset(w * 0.14f, h * 0.28f),
    size = Size(w * 0.72f, h * 0.56f),
    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
    style = Stroke(width = sw),
  )
  val cx = w * 0.5f
  val cy = h * 0.56f
  val arm = w * 0.16f
  drawLine(tint, Offset(cx - arm, cy), Offset(cx + arm, cy), strokeWidth = w * 0.11f, cap = StrokeCap.Round)
  drawLine(tint, Offset(cx, cy - arm), Offset(cx, cy + arm), strokeWidth = w * 0.11f, cap = StrokeCap.Round)
}

private fun DrawScope.drawBackpackGlyph(tint: Color) {
  val w = size.width
  val h = size.height
  drawRoundRect(
    color = tint,
    topLeft = Offset(w * 0.36f, h * 0.14f),
    size = Size(w * 0.28f, h * 0.13f),
    cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
    style = Stroke(width = w * 0.07f),
  )
  drawRoundRect(
    color = tint,
    topLeft = Offset(w * 0.20f, h * 0.24f),
    size = Size(w * 0.60f, h * 0.64f),
    cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
  )
  drawLine(
    color = Color(0xFF1D2228),
    start = Offset(w * 0.26f, h * 0.54f),
    end = Offset(w * 0.74f, h * 0.54f),
    strokeWidth = w * 0.06f,
    cap = StrokeCap.Round,
  )
}

private fun DrawScope.drawReloadMagGlyph(tint: Color) {
  val w = size.width
  val h = size.height
  rotate(degrees = 22f, pivot = Offset(w * 0.5f, h * 0.5f)) {
    drawRoundRect(
      color = tint,
      topLeft = Offset(w * 0.36f, h * 0.20f),
      size = Size(w * 0.28f, h * 0.60f),
      cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
    )
    drawLine(
      color = Color(0xFF1E232A),
      start = Offset(w * 0.41f, h * 0.38f),
      end = Offset(w * 0.59f, h * 0.38f),
      strokeWidth = w * 0.055f,
    )
    drawLine(
      color = Color(0xFF1E232A),
      start = Offset(w * 0.41f, h * 0.54f),
      end = Offset(w * 0.59f, h * 0.54f),
      strokeWidth = w * 0.055f,
    )
  }
  drawArc(
    color = tint,
    startAngle = -30f,
    sweepAngle = 220f,
    useCenter = false,
    topLeft = Offset(w * 0.12f, h * 0.12f),
    size = Size(w * 0.76f, h * 0.76f),
    style = Stroke(width = w * 0.075f, cap = StrokeCap.Round),
  )
}

private fun DrawScope.drawHelpUpHeartGlyph(tint: Color) {
  val w = size.width
  val h = size.height
  val heart = Path().apply {
    moveTo(w * 0.50f, h * 0.84f)
    cubicTo(w * 0.14f, h * 0.60f, w * 0.10f, h * 0.28f, w * 0.32f, h * 0.22f)
    cubicTo(w * 0.44f, h * 0.18f, w * 0.50f, h * 0.30f, w * 0.50f, h * 0.34f)
    cubicTo(w * 0.50f, h * 0.30f, w * 0.56f, h * 0.18f, w * 0.68f, h * 0.22f)
    cubicTo(w * 0.90f, h * 0.28f, w * 0.86f, h * 0.60f, w * 0.50f, h * 0.84f)
    close()
  }
  drawPath(heart, color = tint)
  val plusArm = w * 0.14f
  val cy = h * 0.50f
  drawLine(Color(0xFF1E232A), Offset(w * 0.50f - plusArm, cy), Offset(w * 0.50f + plusArm, cy), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
  drawLine(Color(0xFF1E232A), Offset(w * 0.50f, cy - plusArm), Offset(w * 0.50f, cy + plusArm), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
}

private fun DrawScope.drawSwapArrowsGlyph(tint: Color) {
  val w = size.width
  val h = size.height
  val sw = w * 0.09f
  // Top arrow pointing right
  drawLine(tint, Offset(w * 0.16f, h * 0.34f), Offset(w * 0.80f, h * 0.34f), strokeWidth = sw, cap = StrokeCap.Round)
  drawLine(tint, Offset(w * 0.64f, h * 0.20f), Offset(w * 0.82f, h * 0.34f), strokeWidth = sw, cap = StrokeCap.Round)
  drawLine(tint, Offset(w * 0.64f, h * 0.48f), Offset(w * 0.82f, h * 0.34f), strokeWidth = sw, cap = StrokeCap.Round)
  // Bottom arrow pointing left
  drawLine(tint, Offset(w * 0.84f, h * 0.66f), Offset(w * 0.20f, h * 0.66f), strokeWidth = sw, cap = StrokeCap.Round)
  drawLine(tint, Offset(w * 0.36f, h * 0.52f), Offset(w * 0.18f, h * 0.66f), strokeWidth = sw, cap = StrokeCap.Round)
  drawLine(tint, Offset(w * 0.36f, h * 0.80f), Offset(w * 0.18f, h * 0.66f), strokeWidth = sw, cap = StrokeCap.Round)
}

private fun DrawScope.drawPingFlagGlyph(tint: Color) {
  val w = size.width
  val h = size.height
  drawLine(tint, Offset(w * 0.28f, h * 0.18f), Offset(w * 0.28f, h * 0.84f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
  val flag = Path().apply {
    moveTo(w * 0.30f, h * 0.20f)
    lineTo(w * 0.80f, h * 0.32f)
    lineTo(w * 0.64f, h * 0.44f)
    lineTo(w * 0.78f, h * 0.54f)
    lineTo(w * 0.30f, h * 0.56f)
    close()
  }
  drawPath(flag, color = tint)
}

private fun DrawScope.drawPingFingerGlyph(tint: Color) {
  val w = size.width
  val h = size.height
  drawArc(
    color = tint,
    startAngle = -140f,
    sweepAngle = 200f,
    useCenter = false,
    topLeft = Offset(w * 0.14f, h * 0.14f),
    size = Size(w * 0.52f, h * 0.52f),
    style = Stroke(width = w * 0.07f, cap = StrokeCap.Round),
  )
  drawLine(tint, Offset(w * 0.36f, h * 0.38f), Offset(w * 0.78f, h * 0.76f), strokeWidth = w * 0.14f, cap = StrokeCap.Round)
}

private fun DrawScope.drawEmoteSmileGlyph(tint: Color) {
  val cx = size.width * 0.5f
  val cy = size.height * 0.5f
  val r = size.minDimension * 0.40f
  drawCircle(color = tint, radius = r, center = Offset(cx, cy), style = Stroke(width = size.minDimension * 0.08f))
  drawCircle(color = tint, radius = size.minDimension * 0.065f, center = Offset(cx - r * 0.36f, cy - r * 0.22f))
  drawCircle(color = tint, radius = size.minDimension * 0.065f, center = Offset(cx + r * 0.36f, cy - r * 0.22f))
  drawArc(
    color = tint,
    startAngle = 18f,
    sweepAngle = 144f,
    useCenter = false,
    topLeft = Offset(cx - r * 0.52f, cy - r * 0.34f),
    size = Size(r * 1.04f, r * 0.88f),
    style = Stroke(width = size.minDimension * 0.075f, cap = StrokeCap.Round),
  )
}

private fun DrawScope.drawQuickChatBubbleGlyph(tint: Color) {
  val w = size.width
  val h = size.height
  drawRoundRect(
    color = tint,
    topLeft = Offset(w * 0.14f, h * 0.20f),
    size = Size(w * 0.72f, h * 0.50f),
    cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
  )
  val tail = Path().apply {
    moveTo(w * 0.28f, h * 0.68f)
    lineTo(w * 0.22f, h * 0.84f)
    lineTo(w * 0.46f, h * 0.68f)
    close()
  }
  drawPath(tail, color = tint)
  drawCircle(Color(0xFF1F242C), radius = w * 0.055f, center = Offset(w * 0.34f, h * 0.45f))
  drawCircle(Color(0xFF1F242C), radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.45f))
  drawCircle(Color(0xFF1F242C), radius = w * 0.055f, center = Offset(w * 0.66f, h * 0.45f))
}

private fun DrawScope.drawPetPawGlyph(tint: Color) {
  val w = size.width
  val h = size.height
  drawOval(color = tint, topLeft = Offset(w * 0.26f, h * 0.46f), size = Size(w * 0.48f, h * 0.38f))
  drawCircle(color = tint, radius = w * 0.08f, center = Offset(w * 0.24f, h * 0.36f))
  drawCircle(color = tint, radius = w * 0.085f, center = Offset(w * 0.41f, h * 0.24f))
  drawCircle(color = tint, radius = w * 0.085f, center = Offset(w * 0.59f, h * 0.24f))
  drawCircle(color = tint, radius = w * 0.08f, center = Offset(w * 0.76f, h * 0.36f))
}

private fun DrawScope.drawCameraSnapGlyph(tint: Color) {
  val w = size.width
  val h = size.height
  drawRoundRect(
    color = tint,
    topLeft = Offset(w * 0.14f, h * 0.28f),
    size = Size(w * 0.72f, h * 0.52f),
    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
    style = Stroke(width = w * 0.075f),
  )
  drawCircle(color = tint, radius = w * 0.15f, center = Offset(w * 0.5f, h * 0.54f), style = Stroke(width = w * 0.075f))
  drawRect(color = tint, topLeft = Offset(w * 0.36f, h * 0.18f), size = Size(w * 0.28f, h * 0.10f))
}

private fun DrawScope.drawEyeGlyph(tint: Color) {
  val w = size.width
  val h = size.height
  val eye = Path().apply {
    moveTo(w * 0.10f, h * 0.50f)
    quadraticTo(w * 0.50f, h * 0.18f, w * 0.90f, h * 0.50f)
    quadraticTo(w * 0.50f, h * 0.82f, w * 0.10f, h * 0.50f)
    close()
  }
  drawPath(eye, color = tint, style = Stroke(width = w * 0.085f, join = StrokeJoin.Round))
  drawCircle(color = tint, radius = w * 0.14f, center = Offset(w * 0.50f, h * 0.50f))
}

private fun DrawScope.drawSpeakerGlyph(tint: Color) {
  val w = size.width
  val h = size.height
  val body = Path().apply {
    moveTo(w * 0.16f, h * 0.38f)
    lineTo(w * 0.36f, h * 0.38f)
    lineTo(w * 0.58f, h * 0.20f)
    lineTo(w * 0.58f, h * 0.80f)
    lineTo(w * 0.36f, h * 0.62f)
    lineTo(w * 0.16f, h * 0.62f)
    close()
  }
  drawPath(body, color = tint)
  drawArc(tint, -42f, 84f, false, Offset(w * 0.56f, h * 0.28f), Size(w * 0.24f, h * 0.44f), style = Stroke(width = w * 0.07f, cap = StrokeCap.Round))
}

private fun DrawScope.drawMicGlyph(tint: Color) {
  val w = size.width
  val h = size.height
  drawRoundRect(
    color = tint,
    topLeft = Offset(w * 0.36f, h * 0.16f),
    size = Size(w * 0.28f, h * 0.42f),
    cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
  )
  drawArc(tint, 10f, 160f, false, Offset(w * 0.26f, h * 0.26f), Size(w * 0.48f, h * 0.42f), style = Stroke(width = w * 0.075f, cap = StrokeCap.Round))
  drawLine(tint, Offset(w * 0.50f, h * 0.68f), Offset(w * 0.50f, h * 0.84f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
  drawLine(tint, Offset(w * 0.34f, h * 0.84f), Offset(w * 0.66f, h * 0.84f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
}

private fun DrawScope.drawSquadInviteGlyph(tint: Color) {
  val w = size.width
  val h = size.height
  drawCircle(tint, radius = w * 0.14f, center = Offset(w * 0.40f, h * 0.34f))
  drawArc(tint, 180f, 180f, true, Offset(w * 0.16f, h * 0.52f), Size(w * 0.48f, h * 0.36f))
  drawCircle(tint, radius = w * 0.11f, center = Offset(w * 0.68f, h * 0.38f))
  drawArc(tint, 200f, 150f, true, Offset(w * 0.52f, h * 0.54f), Size(w * 0.36f, h * 0.32f))
}

private fun DrawScope.drawExitDoorGlyph(tint: Color) {
  val w = size.width
  val h = size.height
  drawRoundRect(
    color = tint,
    topLeft = Offset(w * 0.24f, h * 0.16f),
    size = Size(w * 0.56f, h * 0.68f),
    cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
    style = Stroke(width = w * 0.08f),
  )
  drawLine(tint, Offset(w * 0.12f, h * 0.50f), Offset(w * 0.58f, h * 0.50f), strokeWidth = w * 0.085f, cap = StrokeCap.Round)
  drawLine(tint, Offset(w * 0.42f, h * 0.36f), Offset(w * 0.58f, h * 0.50f), strokeWidth = w * 0.085f, cap = StrokeCap.Round)
  drawLine(tint, Offset(w * 0.42f, h * 0.64f), Offset(w * 0.58f, h * 0.50f), strokeWidth = w * 0.085f, cap = StrokeCap.Round)
}

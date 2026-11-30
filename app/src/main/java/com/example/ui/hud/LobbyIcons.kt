package com.example.ui.hud

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.TacticalCondensedFontFamily

internal val FFDarkPanel = Color(0xCC111623)
internal val FFDarkPanelSolid = Color(0xF0121724)
internal val FFDarkCard = Color(0xB8182032)
internal val FFGoldBright = Color(0xFFFFC800)
internal val FFGoldMid = Color(0xFFF5A623)
internal val FFGoldDeep = Color(0xFFCC7700)
internal val FFAmberOrange = Color(0xFFFF9E1B)
internal val FFCyanDiamond = Color(0xFF3CD4FF)
internal val FFCyanText = Color(0xFFB5ECFF)
internal val FFIndiaSaffron = Color(0xFFFF9933)
internal val FFIndiaGreen = Color(0xFF138808)
internal val FFHeroicRed = Color(0xFFD92B3A)
internal val FFBorderLight = Color(0x40FFFFFF)
internal val FFBorderGold = Color(0xAAFFBE3B)
internal val FFBgBrush =
  Brush.horizontalGradient(
    listOf(Color(0xD90E1320), Color(0xB3192136), Color(0x73101522))
  )

/**
 * Custom bold slanted geometric "NS" emblem replacing the bottom-left "F" logo in the reference lobby.
 */
@Composable
fun NsEmblemIcon(
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height

    val plateBrush =
      Brush.verticalGradient(
        listOf(Color(0xFFF9FBFF), Color(0xFFD7DEE8), Color(0xFF99A5B8))
      )
    val shadowColor = Color(0xAA000000)

    // Slanted bold "N"
    val nPath =
      Path().apply {
        moveTo(w * 0.14f, h * 0.88f)
        lineTo(w * 0.25f, h * 0.14f)
        lineTo(w * 0.37f, h * 0.14f)
        lineTo(w * 0.45f, h * 0.56f)
        lineTo(w * 0.51f, h * 0.14f)
        lineTo(w * 0.62f, h * 0.14f)
        lineTo(w * 0.51f, h * 0.88f)
        lineTo(w * 0.39f, h * 0.88f)
        lineTo(w * 0.31f, h * 0.44f)
        lineTo(w * 0.25f, h * 0.88f)
        close()
      }
    drawPath(nPath, color = shadowColor)
    drawPath(nPath, brush = plateBrush)

    // Slanted sharp "S" with golden/orange accent cut (Free Fire blade vibe)
    val sPath =
      Path().apply {
        moveTo(w * 0.67f, h * 0.14f)
        lineTo(w * 0.94f, h * 0.14f)
        lineTo(w * 0.91f, h * 0.31f)
        lineTo(w * 0.74f, h * 0.31f)
        lineTo(w * 0.72f, h * 0.43f)
        lineTo(w * 0.90f, h * 0.43f)
        lineTo(w * 0.84f, h * 0.88f)
        lineTo(w * 0.56f, h * 0.88f)
        lineTo(w * 0.59f, h * 0.71f)
        lineTo(w * 0.76f, h * 0.71f)
        lineTo(w * 0.78f, h * 0.58f)
        lineTo(w * 0.61f, h * 0.58f)
        close()
      }
    drawPath(sPath, brush = plateBrush)

    // Diagonal combat slash across NS
    drawLine(
      color = FFGoldBright,
      start = Offset(w * 0.08f, h * 0.76f),
      end = Offset(w * 0.95f, h * 0.26f),
      strokeWidth = h * 0.08f,
      cap = StrokeCap.Butt,
    )
  }
}

/**
 * Top-right "FREE FIRE / INDIA" stacked slanted logo with India tricolor ribbon underneath.
 */
@Composable
fun FreeFireIndiaLogo(
  compact: Boolean = false,
  modifier: Modifier = Modifier,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(1.dp),
    ) {
      Text(
        text = "FREE",
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = FontWeight.Black,
        fontStyle = FontStyle.Italic,
        fontSize = if (compact) 11.sp else 13.sp,
        lineHeight = if (compact) 11.sp else 13.sp,
        color = Color(0xFFF6F8FC),
        letterSpacing = 0.5.sp,
      )
      SpacerLine(width = 2.dp)
      Text(
        text = "F",
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = FontWeight.Black,
        fontStyle = FontStyle.Italic,
        fontSize = if (compact) 11.sp else 13.sp,
        lineHeight = if (compact) 11.sp else 13.sp,
        color = FFGoldBright,
      )
      Text(
        text = "IRE",
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = FontWeight.Black,
        fontStyle = FontStyle.Italic,
        fontSize = if (compact) 11.sp else 13.sp,
        lineHeight = if (compact) 11.sp else 13.sp,
        color = Color(0xFFF6F8FC),
        letterSpacing = 0.4.sp,
      )
    }
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.width(if (compact) 58.dp else 72.dp)
          .height(if (compact) 7.dp else 8.5.dp)
          .background(
            Brush.horizontalGradient(
              0.0f to FFIndiaSaffron.copy(alpha = 0.85f),
              0.35f to Color(0xAAFFFFFF),
              0.65f to Color(0xAAFFFFFF),
              1.0f to FFIndiaGreen.copy(alpha = 0.85f),
            ),
            RoundedCornerShape(1.5.dp),
          ),
    ) {
      Text(
        text = "INDIA",
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = if (compact) 6.5.sp else 7.5.sp,
        lineHeight = if (compact) 7.sp else 8.sp,
        letterSpacing = 1.6.sp,
        color = Color(0xFF101726),
      )
    }
  }
}

@Composable
private fun SpacerLine(width: Dp) {
  Box(modifier = Modifier.width(width))
}

/**
 * Pink pastel heart-face avatar with Level "63" corner badge matching the top-left profile icon.
 */
@Composable
fun ProfileHeartAvatar(
  levelText: String = "63",
  size: Dp = 28.dp,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .size(size)
        .clip(RoundedCornerShape(4.dp))
        .background(
          Brush.linearGradient(listOf(Color(0xFFFFE4F0), Color(0xFFFFB2D2)))
        )
        .border(1.2.dp, Color(0xFFFFD166), RoundedCornerShape(4.dp)),
  ) {
    Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
      val w = this.size.width
      val h = this.size.height
      val heart =
        Path().apply {
          moveTo(w * 0.50f, h * 0.82f)
          cubicTo(w * 0.14f, h * 0.62f, w * 0.08f, h * 0.28f, w * 0.30f, h * 0.18f)
          cubicTo(w * 0.42f, h * 0.13f, w * 0.50f, h * 0.25f, w * 0.50f, h * 0.31f)
          cubicTo(w * 0.50f, h * 0.25f, w * 0.58f, h * 0.13f, w * 0.70f, h * 0.18f)
          cubicTo(w * 0.92f, h * 0.28f, w * 0.86f, h * 0.62f, w * 0.50f, h * 0.82f)
          close()
        }
      drawPath(heart, color = Color(0xFFF279A6))
      drawPath(heart, color = Color.White, style = Stroke(width = 1.8f))
      // Cute wink eyes on the heart avatar
      drawCircle(Color.White, radius = w * 0.045f, center = Offset(w * 0.37f, h * 0.42f))
      drawCircle(Color.White, radius = w * 0.045f, center = Offset(w * 0.63f, h * 0.42f))
    }

    // Bottom-left level badge ("63")
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.align(Alignment.BottomStart)
          .background(Color(0xE6141824), RoundedCornerShape(topEnd = 3.dp))
          .padding(horizontal = 2.5.dp, vertical = 0.5.dp),
    ) {
      Text(
        text = levelText,
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = (size.value * 0.28f).coerceIn(6.5f, 10f).sp,
        lineHeight = (size.value * 0.28f).coerceIn(6.5f, 10f).sp,
        color = FFGoldBright,
      )
    }
  }
}

/**
 * Red/silver winged Heroic rank crest seen on the right of the player name bar.
 */
@Composable
fun HeroicWingEmblem(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val wings =
      Path().apply {
        moveTo(w * 0.06f, h * 0.22f)
        lineTo(w * 0.35f, h * 0.36f)
        lineTo(w * 0.50f, h * 0.14f)
        lineTo(w * 0.65f, h * 0.36f)
        lineTo(w * 0.94f, h * 0.22f)
        lineTo(w * 0.78f, h * 0.64f)
        lineTo(w * 0.50f, h * 0.90f)
        lineTo(w * 0.22f, h * 0.64f)
        close()
      }
    drawPath(
      wings,
      brush = Brush.verticalGradient(listOf(Color(0xFFE53935), Color(0xFF7B1018))),
    )
    drawPath(wings, color = Color(0xFFE6ECF5), style = Stroke(width = 1.6f))
    drawCircle(Color(0xFFFFD54F), radius = w * 0.14f, center = Offset(w * 0.50f, h * 0.52f))
  }
}

@Composable
fun GoldFCoinIcon(modifier: Modifier = Modifier) {
  Box(contentAlignment = Alignment.Center, modifier = modifier) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawCircle(
        brush = Brush.linearGradient(listOf(Color(0xFFFFE566), FFGoldMid, FFGoldDeep)),
        radius = size.minDimension * 0.46f,
      )
      drawCircle(
        color = Color(0xFFFFF4B8),
        radius = size.minDimension * 0.44f,
        style = Stroke(width = 1.4f),
      )
    }
    Text(
      text = "F",
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.Black,
      fontStyle = FontStyle.Italic,
      fontSize = 9.sp,
      color = Color(0xFF4A2800),
    )
  }
}

@Composable
fun BlueDiamondIcon(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val outer =
      Path().apply {
        moveTo(w * 0.26f, h * 0.14f)
        lineTo(w * 0.74f, h * 0.14f)
        lineTo(w * 0.94f, h * 0.40f)
        lineTo(w * 0.50f, h * 0.90f)
        lineTo(w * 0.06f, h * 0.40f)
        close()
      }
    drawPath(
      outer,
      brush = Brush.verticalGradient(listOf(Color(0xFF9AF0FF), FFCyanDiamond, Color(0xFF0077B6))),
    )
    drawLine(Color(0xCCFFFFFF), Offset(w * 0.08f, h * 0.40f), Offset(w * 0.92f, h * 0.40f), strokeWidth = 1.2f)
    drawLine(Color(0xCCFFFFFF), Offset(w * 0.50f, h * 0.14f), Offset(w * 0.50f, h * 0.88f), strokeWidth = 1f)
  }
}

@Composable
fun CrownTierOneIcon(modifier: Modifier = Modifier) {
  Box(contentAlignment = Alignment.Center, modifier = modifier) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val shield =
        Path().apply {
          moveTo(w * 0.10f, h * 0.26f)
          lineTo(w * 0.34f, h * 0.40f)
          lineTo(w * 0.50f, h * 0.14f)
          lineTo(w * 0.66f, h * 0.40f)
          lineTo(w * 0.90f, h * 0.26f)
          lineTo(w * 0.76f, h * 0.72f)
          lineTo(w * 0.50f, h * 0.90f)
          lineTo(w * 0.24f, h * 0.72f)
          close()
        }
      drawPath(
        shield,
        brush = Brush.verticalGradient(listOf(Color(0xFFFFE57F), Color(0xFFD48806), Color(0xFF6B3E00))),
      )
      drawPath(shield, color = Color(0xFFFFF5C0), style = Stroke(width = 1.2f))
    }
    Text(
      text = "1",
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.Black,
      fontSize = 8.sp,
      color = Color.White,
    )
  }
}

@Composable
fun MembershipCardIcon(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    drawRoundRect(
      brush = Brush.linearGradient(listOf(Color(0xFF3E4C7A), Color(0xFF1F2747))),
      topLeft = Offset(w * 0.08f, h * 0.18f),
      size = Size(w * 0.84f, h * 0.64f),
      cornerRadius = CornerRadius(3f, 3f),
    )
    drawRoundRect(
      color = Color(0xFF94A8D8),
      topLeft = Offset(w * 0.08f, h * 0.18f),
      size = Size(w * 0.84f, h * 0.64f),
      cornerRadius = CornerRadius(3f, 3f),
      style = Stroke(width = 1.2f),
    )
    val miniDiamond =
      Path().apply {
        moveTo(w * 0.50f, h * 0.28f)
        lineTo(w * 0.68f, h * 0.50f)
        lineTo(w * 0.50f, h * 0.72f)
        lineTo(w * 0.32f, h * 0.50f)
        close()
      }
    drawPath(miniDiamond, color = FFCyanDiamond)
  }
}

/**
 * Custom golden 3D isometric cube displaying "3" next to the START button (matching Photo 3 & 4).
 */
@Composable
fun Cube3BadgeIcon(modifier: Modifier = Modifier) {
  Box(contentAlignment = Alignment.Center, modifier = modifier) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      // Isometric top face
      val topFace =
        Path().apply {
          moveTo(w * 0.50f, h * 0.14f)
          lineTo(w * 0.84f, h * 0.33f)
          lineTo(w * 0.50f, h * 0.52f)
          lineTo(w * 0.16f, h * 0.33f)
          close()
        }
      val leftFace =
        Path().apply {
          moveTo(w * 0.16f, h * 0.33f)
          lineTo(w * 0.50f, h * 0.52f)
          lineTo(w * 0.50f, h * 0.86f)
          lineTo(w * 0.16f, h * 0.67f)
          close()
        }
      val rightFace =
        Path().apply {
          moveTo(w * 0.84f, h * 0.33f)
          lineTo(w * 0.50f, h * 0.52f)
          lineTo(w * 0.50f, h * 0.86f)
          lineTo(w * 0.84f, h * 0.67f)
          close()
        }
      drawPath(topFace, color = Color(0xFFFFDF6B))
      drawPath(leftFace, color = Color(0xFFE09F1F))
      drawPath(rightFace, color = Color(0xFFB36B00))
      val outline = Stroke(width = 1.4f, join = StrokeJoin.Round)
      drawPath(topFace, color = Color(0xFFFFF5BD), style = outline)
      drawPath(leftFace, color = Color(0xFFFFE082), style = outline)
      drawPath(rightFace, color = Color(0xFFFFCA28), style = outline)
    }
    Text(
      text = "3",
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.Black,
      fontSize = 11.sp,
      color = Color(0xFF221600),
      modifier = Modifier.padding(top = 5.dp),
    )
  }
}

/**
 * BR-RANKED golden winged badge with "554" label underneath.
 */
@Composable
fun BrRankedWingBadge(
  scoreText: String = "554",
  modifier: Modifier = Modifier,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
    modifier = modifier,
  ) {
    Canvas(modifier = Modifier.size(20.dp)) {
      val w = size.width
      val h = size.height
      val crest =
        Path().apply {
          moveTo(w * 0.08f, h * 0.25f)
          lineTo(w * 0.34f, h * 0.38f)
          lineTo(w * 0.50f, h * 0.10f)
          lineTo(w * 0.66f, h * 0.38f)
          lineTo(w * 0.92f, h * 0.25f)
          lineTo(w * 0.78f, h * 0.74f)
          lineTo(w * 0.50f, h * 0.94f)
          lineTo(w * 0.22f, h * 0.74f)
          close()
        }
      drawPath(
        crest,
        brush = Brush.verticalGradient(listOf(Color(0xFFFFE57F), Color(0xFFE0931A), Color(0xFF7C3F00))),
      )
      drawPath(crest, color = Color(0xFFFFF5BD), style = Stroke(width = 1.4f))
      drawCircle(Color(0xFFFF7043), radius = w * 0.13f, center = Offset(w * 0.50f, h * 0.54f))
    }
    Text(
      text = scoreText,
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.ExtraBold,
      fontSize = 7.5.sp,
      lineHeight = 7.5.sp,
      color = FFGoldBright,
    )
  }
}

/**
 * Reads live device battery percentage using BatteryManager sticky broadcast (requires zero permissions).
 */
@Composable
fun rememberDeviceBatteryPercent(): Int {
  val context = LocalContext.current
  return remember(context) {
    runCatching {
      val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
      val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
      val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
      if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(5, 100) else 86
    }.getOrDefault(86)
  }
}

@Composable
fun LobbyWifiSignalIcon(
  tint: Color = Color(0xFFEBF1FA),
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.80f
    drawCircle(tint, radius = w * 0.085f, center = Offset(cx, cy))
    for ((idx, radiusScale) in listOf(0.28f, 0.48f, 0.68f).withIndex()) {
      val r = w * radiusScale
      drawArc(
        color = tint.copy(alpha = if (idx == 2) 0.92f else 1f),
        startAngle = -135f,
        sweepAngle = 90f,
        useCenter = false,
        topLeft = Offset(cx - r, cy - r),
        size = Size(r * 2f, r * 2f),
        style = Stroke(width = (w * 0.10f).coerceAtLeast(1.5f), cap = StrokeCap.Round),
      )
    }
  }
}

@Composable
fun LobbyBatteryLevelIcon(
  percent: Int,
  tint: Color = Color(0xFFEBF1FA),
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val bodyW = w * 0.82f
    val bodyH = h * 0.54f
    val top = (h - bodyH) * 0.5f
    drawRoundRect(
      color = tint,
      topLeft = Offset(0f, top),
      size = Size(bodyW, bodyH),
      cornerRadius = CornerRadius(2.5f, 2.5f),
      style = Stroke(width = 1.6f),
    )
    // Battery terminal nub
    drawRect(
      color = tint,
      topLeft = Offset(bodyW + 1f, top + bodyH * 0.26f),
      size = Size(w * 0.10f, bodyH * 0.48f),
    )
    // Inner charge fill
    val fillFrac = (percent.coerceIn(10, 100)) / 100f
    val fillColor = if (percent <= 20) Color(0xFFFF5252) else tint
    drawRect(
      color = fillColor,
      topLeft = Offset(2.5f, top + 2.5f),
      size = Size(((bodyW - 5f) * fillFrac).coerceAtLeast(2f), (bodyH - 5f).coerceAtLeast(2f)),
    )
  }
}

@Composable
fun BooyahBEmblemIcon(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val shield =
      Path().apply {
        moveTo(w * 0.14f, h * 0.14f)
        lineTo(w * 0.86f, h * 0.14f)
        lineTo(w * 0.90f, h * 0.62f)
        lineTo(w * 0.50f, h * 0.90f)
        lineTo(w * 0.10f, h * 0.62f)
        close()
      }
    drawPath(shield, color = Color(0xFFEBF0F7))
    drawPath(
      Path().apply {
        moveTo(w * 0.34f, h * 0.28f)
        lineTo(w * 0.64f, h * 0.28f)
        lineTo(w * 0.58f, h * 0.46f)
        lineTo(w * 0.68f, h * 0.66f)
        lineTo(w * 0.30f, h * 0.66f)
        close()
      },
      color = Color(0xFF151C2C),
    )
  }
}

@Composable
fun LuckRoyaleCardIcon(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    drawRoundRect(
      brush = Brush.verticalGradient(listOf(Color(0xFFFFDF6B), Color(0xFFF39C12))),
      topLeft = Offset(w * 0.12f, h * 0.14f),
      size = Size(w * 0.72f, h * 0.72f),
      cornerRadius = CornerRadius(3f, 3f),
    )
    drawLine(Color(0xFF422100), Offset(w * 0.30f, h * 0.38f), Offset(w * 0.66f, h * 0.38f), strokeWidth = 2f)
    drawLine(Color(0xFF422100), Offset(w * 0.30f, h * 0.56f), Offset(w * 0.58f, h * 0.56f), strokeWidth = 2f)
    drawCircle(Color(0xFFFFF8D6), radius = w * 0.10f, center = Offset(w * 0.76f, h * 0.24f))
  }
}

@Composable
fun LabTriangleIcon(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val tri =
      Path().apply {
        moveTo(w * 0.50f, h * 0.12f)
        lineTo(w * 0.90f, h * 0.86f)
        lineTo(w * 0.68f, h * 0.86f)
        lineTo(w * 0.50f, h * 0.48f)
        lineTo(w * 0.32f, h * 0.86f)
        lineTo(w * 0.10f, h * 0.86f)
        close()
      }
    drawPath(
      tri,
      brush = Brush.verticalGradient(listOf(Color(0xFFF6F9FF), Color(0xFF98A6BD))),
    )
    drawRect(
      color = Color(0xFFD6E2F5),
      topLeft = Offset(w * 0.34f, h * 0.68f),
      size = Size(w * 0.32f, h * 0.12f),
    )
  }
}

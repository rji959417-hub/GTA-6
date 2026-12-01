package com.example.ui.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.ui.theme.TacticalCondensedFontFamily

@Composable
internal fun ProfileHeroicS54Shield(modifier: Modifier = Modifier) {
  Box(contentAlignment = Alignment.Center, modifier = modifier) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val shield =
        Path().apply {
          moveTo(w * 0.16f, h * 0.14f)
          lineTo(w * 0.50f, h * 0.06f)
          lineTo(w * 0.84f, h * 0.14f)
          lineTo(w * 0.80f, h * 0.66f)
          lineTo(w * 0.50f, h * 0.94f)
          lineTo(w * 0.20f, h * 0.66f)
          close()
        }
      drawPath(
        shield,
        brush = Brush.verticalGradient(listOf(Color(0xFFE066E8), Color(0xFF9327B8), Color(0xFF531270))),
      )
      drawPath(shield, color = Color(0xFFFFA8FA), style = Stroke(width = 1.6f))
      // Inner wings & star crest
      val wingL =
        Path().apply {
          moveTo(w * 0.18f, h * 0.24f)
          lineTo(w * 0.42f, h * 0.42f)
          lineTo(w * 0.26f, h * 0.52f)
          close()
        }
      val wingR =
        Path().apply {
          moveTo(w * 0.82f, h * 0.24f)
          lineTo(w * 0.58f, h * 0.42f)
          lineTo(w * 0.74f, h * 0.52f)
          close()
        }
      drawPath(wingL, color = Color(0xFFFFD8FC).copy(alpha = 0.75f))
      drawPath(wingR, color = Color(0xFFFFD8FC).copy(alpha = 0.75f))
      drawCircle(Color(0xFFFFE57F), radius = w * 0.10f, center = Offset(w * 0.50f, h * 0.28f))
    }
  }
}

@Composable
internal fun ProfileGoldenEmblem8(modifier: Modifier = Modifier) {
  Box(contentAlignment = Alignment.Center, modifier = modifier) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      // Crimson-gold flared wings
      val wings =
        Path().apply {
          moveTo(w * 0.06f, h * 0.34f)
          lineTo(w * 0.36f, h * 0.24f)
          lineTo(w * 0.50f, h * 0.08f)
          lineTo(w * 0.64f, h * 0.24f)
          lineTo(w * 0.94f, h * 0.34f)
          lineTo(w * 0.76f, h * 0.68f)
          lineTo(w * 0.50f, h * 0.92f)
          lineTo(w * 0.24f, h * 0.68f)
          close()
        }
      drawPath(
        wings,
        brush = Brush.verticalGradient(listOf(Color(0xFFFFDC5E), Color(0xFFD96414), Color(0xFF9E1F18))),
      )
      drawPath(wings, color = Color(0xFFFFF0A0), style = Stroke(width = 1.5f))
      drawCircle(Color(0xFF7D1614), radius = w * 0.22f, center = Offset(w * 0.50f, h * 0.50f))
      drawCircle(Color(0xFFFFD95E), radius = w * 0.22f, center = Offset(w * 0.50f, h * 0.50f), style = Stroke(1.4f))
    }
    Text(
      text = "8",
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.Black,
      fontSize = 10.sp,
      color = Color(0xFFFFE98A),
    )
  }
}

@Composable
internal fun ProfileRusherBadge2(modifier: Modifier = Modifier) {
  Box(contentAlignment = Alignment.Center, modifier = modifier) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val banner =
        Path().apply {
          moveTo(w * 0.14f, h * 0.18f)
          lineTo(w * 0.50f, h * 0.06f)
          lineTo(w * 0.86f, h * 0.18f)
          lineTo(w * 0.80f, h * 0.72f)
          lineTo(w * 0.50f, h * 0.94f)
          lineTo(w * 0.20f, h * 0.72f)
          close()
        }
      drawPath(
        banner,
        brush = Brush.verticalGradient(listOf(Color(0xFFF24444), Color(0xFFAA1422), Color(0xFF5D0812))),
      )
      drawPath(banner, color = Color(0xFFFFB2B2), style = Stroke(width = 1.4f))
      // Crossed rifle silhouettes
      drawLine(
        Color(0xFFFFE5E5),
        Offset(w * 0.24f, h * 0.72f),
        Offset(w * 0.76f, h * 0.26f),
        strokeWidth = 2.2f,
        cap = StrokeCap.Round,
      )
      drawLine(
        Color(0xFFFFE5E5),
        Offset(w * 0.76f, h * 0.72f),
        Offset(w * 0.24f, h * 0.26f),
        strokeWidth = 2.2f,
        cap = StrokeCap.Round,
      )
    }
    Text(
      text = "2",
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.Black,
      fontSize = 9.sp,
      color = Color.White,
    )
  }
}

@Composable
internal fun ProfilePinkScarRifleArtwork(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val cy = h * 0.46f
    // Stock
    val stock =
      Path().apply {
        moveTo(w * 0.05f, cy - h * 0.10f)
        lineTo(w * 0.24f, cy - h * 0.08f)
        lineTo(w * 0.24f, cy + h * 0.14f)
        lineTo(w * 0.04f, cy + h * 0.24f)
        close()
      }
    drawPath(stock, color = Color(0xFFE77CA8))
    // Main receiver & handguard (pink + white cupid accents)
    drawRoundRect(
      brush = Brush.horizontalGradient(listOf(Color(0xFFFF88B8), Color(0xFFFFC8DF), Color(0xFFE9689E))),
      topLeft = Offset(w * 0.23f, cy - h * 0.12f),
      size = Size(w * 0.46f, h * 0.24f),
      cornerRadius = CornerRadius(4f, 4f),
    )
    // White highlight stripe on receiver
    drawRect(
      color = Color(0xFFFFF4F9),
      topLeft = Offset(w * 0.30f, cy - h * 0.06f),
      size = Size(w * 0.26f, h * 0.08f),
    )
    // Top scope / rail
    drawRect(
      color = Color(0xFF4C3C4A),
      topLeft = Offset(w * 0.34f, cy - h * 0.21f),
      size = Size(w * 0.18f, h * 0.08f),
    )
    // Grip & curved magazine
    drawLine(
      color = Color(0xFFE36C9E),
      start = Offset(w * 0.29f, cy + h * 0.10f),
      end = Offset(w * 0.25f, cy + h * 0.36f),
      strokeWidth = h * 0.13f,
      cap = StrokeCap.Round,
    )
    val mag =
      Path().apply {
        moveTo(w * 0.45f, cy + h * 0.11f)
        lineTo(w * 0.54f, cy + h * 0.11f)
        lineTo(w * 0.58f, cy + h * 0.40f)
        lineTo(w * 0.48f, cy + h * 0.40f)
        close()
      }
    drawPath(mag, color = Color(0xFF3E3542))
    // Barrel & muzzle
    drawRect(
      color = Color(0xFF423A46),
      topLeft = Offset(w * 0.69f, cy - h * 0.05f),
      size = Size(w * 0.23f, h * 0.08f),
    )
    drawRect(
      color = Color(0xFFFF9EC5),
      topLeft = Offset(w * 0.89f, cy - h * 0.07f),
      size = Size(w * 0.06f, h * 0.12f),
    )
  }
}

@Composable
internal fun ProfileEmoteSilhouetteArtwork(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val white = Color(0xFFF6F8FC)
    // Head
    drawCircle(white, radius = h * 0.095f, center = Offset(w * 0.48f, h * 0.19f))
    // Torso
    val torso =
      Path().apply {
        moveTo(w * 0.36f, h * 0.30f)
        lineTo(w * 0.62f, h * 0.30f)
        lineTo(w * 0.58f, h * 0.57f)
        lineTo(w * 0.39f, h * 0.57f)
        close()
      }
    drawPath(torso, color = white)
    // Left arm raised waving
    drawLine(white, Offset(w * 0.60f, h * 0.33f), Offset(w * 0.72f, h * 0.16f), strokeWidth = w * 0.095f, cap = StrokeCap.Round)
    // Right arm bent on hip
    drawLine(white, Offset(w * 0.37f, h * 0.33f), Offset(w * 0.28f, h * 0.46f), strokeWidth = w * 0.095f, cap = StrokeCap.Round)
    drawLine(white, Offset(w * 0.28f, h * 0.46f), Offset(w * 0.39f, h * 0.52f), strokeWidth = w * 0.085f, cap = StrokeCap.Round)
    // Legs in athletic stance
    drawLine(white, Offset(w * 0.43f, h * 0.56f), Offset(w * 0.34f, h * 0.88f), strokeWidth = w * 0.11f, cap = StrokeCap.Round)
    drawLine(white, Offset(w * 0.55f, h * 0.56f), Offset(w * 0.62f, h * 0.88f), strokeWidth = w * 0.11f, cap = StrokeCap.Round)
  }
}

@Composable
internal fun ProfileEvoScytheArtwork(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    // Purple energy glow aura
    drawOval(
      brush = Brush.radialGradient(listOf(Color(0xAA9E48FF), Color(0x004A1A8C))),
      topLeft = Offset(w * 0.16f, h * 0.08f),
      size = Size(w * 0.68f, h * 0.72f),
    )
    // Sleek angled Evo Scythe / Skywing frame
    val blade =
      Path().apply {
        moveTo(w * 0.12f, h * 0.72f)
        lineTo(w * 0.52f, h * 0.34f)
        lineTo(w * 0.86f, h * 0.20f)
        lineTo(w * 0.66f, h * 0.46f)
        lineTo(w * 0.76f, h * 0.60f)
        lineTo(w * 0.50f, h * 0.52f)
        lineTo(w * 0.22f, h * 0.80f)
        close()
      }
    drawPath(
      blade,
      brush = Brush.linearGradient(listOf(Color(0xFF282633), Color(0xFF6B657D), Color(0xFFE7DCEB))),
    )
    // Neon magenta-violet energy edge
    drawLine(
      color = Color(0xFFDA5CFF),
      start = Offset(w * 0.18f, h * 0.70f),
      end = Offset(w * 0.84f, h * 0.22f),
      strokeWidth = 2.4f,
      cap = StrokeCap.Round,
    )
    drawLine(
      color = Color(0xFFFFFFFF),
      start = Offset(w * 0.48f, h * 0.38f),
      end = Offset(w * 0.85f, h * 0.21f),
      strokeWidth = 1.4f,
    )
  }
}

@Composable
internal fun ProfileMaleBadgeIcon(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val cyan = Color(0xFF6AC6FF)
    drawCircle(cyan, radius = w * 0.24f, center = Offset(w * 0.40f, h * 0.60f), style = Stroke(width = 1.8f))
    drawLine(cyan, Offset(w * 0.55f, h * 0.45f), Offset(w * 0.84f, h * 0.16f), strokeWidth = 1.8f)
    drawLine(cyan, Offset(w * 0.60f, h * 0.16f), Offset(w * 0.84f, h * 0.16f), strokeWidth = 1.8f)
    drawLine(cyan, Offset(w * 0.84f, h * 0.16f), Offset(w * 0.84f, h * 0.40f), strokeWidth = 1.8f)
  }
}

package com.example.ui.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.game.gl.WeaponGlbThumbnailRenderer

/**
 * Displays the REAL 3D `.glb` weapon model rendered directly from the asset file
 * with its exact original textures, colors, and geometry (identical to the map).
 */
@Composable
fun RealWeaponGlbImage(
  assetPath: String?,
  contentDescription: String,
  modifier: Modifier = Modifier,
  yawDeg: Float = 0f,
  pitchDeg: Float = 4f,
  tiltDeg: Float = 0f,
  zoomFactor: Float = 1f,
  alpha: Float = 1f,
  heroQuality: Boolean = false,
  showStudioGlow: Boolean = false,
  glowColor: Color = Color(0xFF22E6FF),
) {
  val context = LocalContext.current
  val renderW = if (heroQuality) 560 else 280
  val renderH = if (heroQuality) 240 else 120
  val supersample = if (heroQuality) 2 else 1

  var bitmap by remember(assetPath, renderW, renderH) {
    mutableStateOf(
      WeaponGlbThumbnailRenderer.getCachedBitmap(
        assetPath = assetPath,
        widthPx = renderW,
        heightPx = renderH,
        yawDeg = yawDeg,
        pitchDeg = pitchDeg,
      )
    )
  }

  LaunchedEffect(assetPath, renderW, renderH, yawDeg, pitchDeg) {
    if (assetPath.isNullOrBlank()) {
      bitmap = null
      return@LaunchedEffect
    }
    val cached =
      WeaponGlbThumbnailRenderer.getCachedBitmap(
        assetPath = assetPath,
        widthPx = renderW,
        heightPx = renderH,
        yawDeg = yawDeg,
        pitchDeg = pitchDeg,
      )
    if (cached != null) {
      bitmap = cached
      return@LaunchedEffect
    }
    val rendered =
      WeaponGlbThumbnailRenderer.renderWeaponBitmap(
        context = context,
        assetPath = assetPath,
        widthPx = renderW,
        heightPx = renderH,
        yawDeg = yawDeg,
        pitchDeg = pitchDeg,
        supersample = supersample,
      )
    if (rendered != null) {
      bitmap = rendered
    }
  }

  Box(modifier = modifier, contentAlignment = Alignment.Center) {
    if (showStudioGlow) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.52f
        drawOval(
          brush =
            Brush.radialGradient(
              colors = listOf(glowColor.copy(alpha = 0.28f), glowColor.copy(alpha = 0.08f), Color.Transparent),
              center = Offset(cx, cy),
              radius = size.width * 0.44f,
            ),
          topLeft = Offset(size.width * 0.06f, size.height * 0.12f),
          size = Size(size.width * 0.88f, size.height * 0.78f),
        )
      }
    }

    val bmp = bitmap
    if (bmp != null && !bmp.isRecycled) {
      Image(
        bitmap = bmp.asImageBitmap(),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier =
          Modifier.fillMaxSize().graphicsLayer {
            this.alpha = alpha
            scaleX = zoomFactor.coerceIn(0.8f, 1.8f)
            scaleY = zoomFactor.coerceIn(0.8f, 1.8f)
            rotationZ = tiltDeg
          },
      )
    } else if (!assetPath.isNullOrBlank()) {
      CircularProgressIndicator(
        color = glowColor.copy(alpha = 0.75f),
        strokeWidth = if (heroQuality) 2.5.dp else 1.5.dp,
        modifier = Modifier.size(if (heroQuality) 28.dp else 16.dp),
      )
    }
  }
}

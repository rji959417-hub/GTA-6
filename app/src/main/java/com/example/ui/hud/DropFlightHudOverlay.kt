package com.example.ui.hud

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Paragliding
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.game.state.DropIntroPhase
import com.example.game.state.HudSnapshot
import com.example.game.state.MatchLaunchEvent
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Full-screen HUD overlay shown exclusively while riding Air Force One at match start:
 * 1. 3D-projected floating POI nameplates pinned to map landmarks below.
 * 2. Top tactical compass ribbon synced to the live 360° camera heading.
 * 3. Mid-right "Still in Cabin: N" counter + circular skydiver EJECT button.
 * 4. Compact random match launch event banner card (Weapon Surge / Supply Rush / Back to the Fray).
 */
@Composable
fun DropFlightHudOverlay(
  hud: HudSnapshot,
  compactLandscape: Boolean,
  onEjectTap: () -> Unit,
  onSkipIntro: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val textMeasurer = rememberTextMeasurer()
  val pois = remember(hud.activeMapId) { getFfMapPois(hud.activeMapId) }
  val isIntroActive = hud.dropIntroPhase != DropIntroPhase.NONE

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    if (isIntroActive) {
      // Smooth cinema cut fades between Front Approach -> Cabin Squad -> Rear Ramp Exit
      val blackFadeAlpha =
        when (hud.dropIntroPhase) {
          DropIntroPhase.FRONT_APPROACH -> ((hud.dropIntroProgress - 0.80f) / 0.20f).coerceIn(0f, 1f)
          DropIntroPhase.CABIN_SQUAD -> (1f - (hud.dropIntroProgress / 0.14f)).coerceIn(0f, 1f) * 0.90f
          else -> 0f
        }
      val brightFlashAlpha =
        when (hud.dropIntroPhase) {
          DropIntroPhase.CABIN_SQUAD -> ((hud.dropIntroProgress - 0.84f) / 0.16f).coerceIn(0f, 1f) * 0.85f
          DropIntroPhase.REAR_RAMP_EXIT -> (1f - (hud.dropIntroProgress / 0.28f)).coerceIn(0f, 1f) * 0.92f
          else -> 0f
        }
      if (blackFadeAlpha > 0.01f) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = blackFadeAlpha)))
      }
      if (brightFlashAlpha > 0.01f) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(Color(0xFFFFF4DC).copy(alpha = brightFlashAlpha)),
        )
      }

      // Subtle bottom caption during cabin squad reveal
      if (hud.dropIntroPhase == DropIntroPhase.CABIN_SQUAD) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier =
            Modifier.align(Alignment.BottomCenter)
              .padding(bottom = if (compactLandscape) 20.dp else 30.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(Color(0xB809121B))
              .border(1.dp, Color(0xFF39E888).copy(alpha = 0.65f), RoundedCornerShape(6.dp))
              .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
          Box(
            modifier =
              Modifier.size(8.dp)
                .clip(CircleShape)
                .background(Color(0xFF39E888)),
          )
          Text(
            text = "SQUAD READY · RAMP OPENING",
            color = Color.White,
            fontSize = if (compactLandscape) 10.5.sp else 11.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.0.sp,
          )
        }
      }

      // Accessible skip pill so player can jump straight to the full-map flight anytime
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.align(Alignment.TopEnd)
            .padding(top = if (compactLandscape) 10.dp else 16.dp, end = if (compactLandscape) 16.dp else 24.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xB30B141E))
            .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .clickable(onClick = onSkipIntro)
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag("skip_drop_intro_button"),
      ) {
        Text(
          text = "SKIP",
          color = Color.White,
          fontSize = 11.sp,
          fontWeight = FontWeight.ExtraBold,
          letterSpacing = 1.2.sp,
        )
      }
      return@BoxWithConstraints
    }

    // 1. 3D World-Projected Floating POI Location Banners over the island
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      if (w < 64f || h < 64f) return@Canvas

      // Build camera orthonormal basis matching GLU lookAt (worldUp = (0, 1, 0))
      var fx = hud.camLookAtX - hud.camPosX
      var fy = hud.camLookAtY - hud.camPosY
      var fz = hud.camLookAtZ - hud.camPosZ
      val fLen = sqrt(fx * fx + fy * fy + fz * fz)
      if (fLen < 1e-4f) return@Canvas
      fx /= fLen
      fy /= fLen
      fz /= fLen

      // right = normalize(cross(fwd, worldUp))
      var rx = -fz
      var ry = 0f
      var rz = fx
      val rLen = sqrt(rx * rx + rz * rz)
      if (rLen < 1e-4f) {
        rx = 1f
        rz = 0f
      } else {
        rx /= rLen
        rz /= rLen
      }

      // up = cross(right, fwd)
      val ux = ry * fz - rz * fy
      val uy = rz * fx - rx * fz
      val uz = rx * fy - ry * fx

      val fovRad = (hud.camFovDeg.coerceIn(45f, 105f) * PI / 180.0).toFloat()
      val focal = (h * 0.5f) / tan(fovRad * 0.5f)
      val cxScreen = w * 0.5f
      val cyScreen = h * 0.5f

      val placedRects = ArrayList<Rect>(16)
      val maxDistSq = 1500f * 1500f

      for (poi in pois) {
        val wx = poi.x
        val wy = 14f // float cleanly just above landmarks/rooftops
        val wz = poi.z

        val vx = wx - hud.camPosX
        val vy = wy - hud.camPosY
        val vz = wz - hud.camPosZ
        val distSq = vx * vx + vy * vy + vz * vz
        if (distSq > maxDistSq) continue

        // Project onto camera space
        val depth = vx * fx + vy * fy + vz * fz
        if (depth < 24f) continue // behind camera or right underneath lens

        val camX = vx * rx + vy * ry + vz * rz
        val camY = vx * ux + vy * uy + vz * uz
        val sx = cxScreen + (camX / depth) * focal
        val sy = cyScreen - (camY / depth) * focal

        // Keep labels clear of screen edges, top compass, minimap (top-left), and eject button (mid-right)
        if (sx < 88f || sx > w - 106f || sy < 68f || sy > h - 72f) continue

        val dist = sqrt(distSq)
        val distNorm = ((dist - 260f) / 760f).coerceIn(0f, 1f)
        val fontSizeSp = (if (poi.priority == 1) 12.2f else if (poi.priority == 2) 10.6f else 9.4f) - distNorm * 1.4f
        val alpha = (0.94f - distNorm * 0.28f).coerceIn(0.60f, 0.96f)

        val style =
          TextStyle(
            color = Color.White.copy(alpha = alpha),
            fontSize = fontSizeSp.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.25.sp,
          )
        val measured = textMeasurer.measure(poi.label, style = style)
        val padH = 9f
        val padV = 3.5f
        val barW = 4.5f
        val pillW = measured.size.width + padH * 2f + barW
        val pillH = measured.size.height + padV * 2f
        val rect = Rect(sx - pillW * 0.5f, sy - pillH * 0.5f, sx + pillW * 0.5f, sy + pillH * 0.5f)
        if (placedRects.any { it.overlaps(rect) }) continue
        placedRects += rect.inflate(8f)

        // Skewed Free Fire-style dark translucent banner pill
        val skew = pillH * 0.26f
        val pillPath =
          Path().apply {
            moveTo(rect.left + skew, rect.top)
            lineTo(rect.right + skew * 0.5f, rect.top)
            lineTo(rect.right - skew * 0.5f, rect.bottom)
            lineTo(rect.left - skew * 0.5f, rect.bottom)
            close()
          }
        drawPath(pillPath, color = Color(0xFF0A141E).copy(alpha = 0.72f * alpha))
        drawPath(
          pillPath,
          color = Color.White.copy(alpha = 0.16f * alpha),
          style = Stroke(width = 1f),
        )

        // Colored left accent stripe
        val stripePath =
          Path().apply {
            moveTo(rect.left + skew, rect.top)
            lineTo(rect.left + skew + barW, rect.top)
            lineTo(rect.left - skew * 0.5f + barW, rect.bottom)
            lineTo(rect.left - skew * 0.5f, rect.bottom)
            close()
          }
        drawPath(stripePath, color = poi.accentColor.copy(alpha = 0.92f * alpha))

        drawText(
          textLayoutResult = measured,
          topLeft = Offset(rect.left + barW + padH * 0.85f + skew * 0.15f, rect.top + padV),
        )
      }
    }

    // 2. Top Tactical Compass Ribbon (synced to camera look heading)
    DropCompassRibbon(
      cameraYawRad = hud.cameraYawRad,
      compactLandscape = compactLandscape,
      modifier =
        Modifier.align(Alignment.TopCenter)
          .padding(top = if (compactLandscape) 4.dp else 8.dp),
    )

    // 3. Mid-Right "Still in Cabin: N" Pill + Circular EJECT Button
    val ejectDiameter = if (compactLandscape) 60.dp else 68.dp
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(7.dp),
      modifier =
        Modifier.align(Alignment.CenterEnd)
          .padding(end = if (compactLandscape) 20.dp else 28.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier =
          Modifier.clip(RoundedCornerShape(5.dp))
            .background(Color(0xB80E1A26))
            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(5.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp),
      ) {
        Text(
          text = "Still in Cabin:",
          color = Color.White.copy(alpha = 0.92f),
          fontSize = if (compactLandscape) 10.sp else 11.sp,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "${hud.stillInCabinCount.coerceAtLeast(1)}",
          color = Color(0xFFFFD15C),
          fontSize = if (compactLandscape) 11.sp else 12.sp,
          fontWeight = FontWeight.Black,
        )
      }

      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(ejectDiameter)
            .clip(CircleShape)
            .background(
              Brush.radialGradient(
                colors = listOf(Color(0xD81B2C3B), Color(0xE80A141D)),
              ),
            )
            .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
            .clickable(onClick = onEjectTap)
            .testTag("plane_jump_button"),
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.Paragliding,
            contentDescription = "Eject from plane",
            tint = Color.White,
            modifier = Modifier.size(if (compactLandscape) 24.dp else 28.dp),
          )
          Text(
            text = "EJECT",
            color = Color.White,
            fontSize = if (compactLandscape) 8.5.sp else 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.8.sp,
          )
        }
      }

      Box(
        modifier =
          Modifier.clip(RoundedCornerShape(10.dp))
            .background(Color(0x990D1620))
            .padding(horizontal = 8.dp, vertical = 2.5.dp),
      ) {
        Text(
          text = "AUTO ${hud.planeCountdownSec}s",
          color = Color(0xFF93E2FF),
          fontSize = 9.sp,
          fontWeight = FontWeight.Bold,
        )
      }
    }

    // 4. Match Launch Event Banner Card (appears cleanly near bottom-center once flight view opens)
    val event = hud.activeLaunchEvent
    val showEvent = event != null && hud.launchEventTimerSec > 0.25f
    AnimatedVisibility(
      visible = showEvent,
      enter = fadeIn() + slideInVertically { it / 2 },
      exit = fadeOut() + slideOutVertically { it / 2 },
      modifier =
        Modifier.align(Alignment.BottomCenter)
          .padding(bottom = if (compactLandscape) 40.dp else 54.dp),
    ) {
      if (event != null) {
        LaunchEventCard(event = event, compact = compactLandscape)
      }
    }
  }
}

@Composable
private fun DropCompassRibbon(
  cameraYawRad: Float,
  compactLandscape: Boolean,
  modifier: Modifier = Modifier,
) {
  val textMeasurer = rememberTextMeasurer()
  // Convert camera yaw (0 = facing -Z North) into compass bearing 0..360 deg
  val rawDeg = ((-cameraYawRad * 180.0 / PI) % 360.0 + 360.0) % 360.0
  val headingDeg = rawDeg.roundToInt() % 360
  val barW = if (compactLandscape) 248.dp else 296.dp
  val barH = if (compactLandscape) 26.dp else 30.dp

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier,
  ) {
    Canvas(modifier = Modifier.width(barW).height(barH)) {
      val w = size.width
      val h = size.height
      val center = w * 0.5f
      val pxPerDeg = w / 150f // show +/- 75 deg window

      // Soft translucent top backdrop for legibility against bright sky
      drawRect(
        brush =
          Brush.horizontalGradient(
            colors =
              listOf(
                Color.Transparent,
                Color(0x660A141E),
                Color(0x660A141E),
                Color.Transparent,
              ),
          ),
      )

      for (deg in 0 until 360 step 15) {
        var delta = deg - headingDeg.toFloat()
        while (delta > 180f) delta -= 360f
        while (delta < -180f) delta += 360f
        if (abs(delta) > 75f) continue

        val x = center + delta * pxPerDeg
        val edgeFade = (1f - (abs(delta) / 75f)).coerceIn(0f, 1f)
        val label =
          when (deg) {
            0 -> "N"
            45 -> "NE"
            90 -> "E"
            135 -> "SE"
            180 -> "S"
            225 -> "SW"
            270 -> "W"
            315 -> "NW"
            else -> null
          }
        if (label != null) {
          val isCardinal = deg % 90 == 0
          val style =
            TextStyle(
              color = (if (deg == 0) Color(0xFFFFD15C) else Color.White).copy(alpha = 0.92f * edgeFade),
              fontSize = (if (isCardinal) 10.5f else 8.8f).sp,
              fontWeight = if (isCardinal) FontWeight.Black else FontWeight.Bold,
            )
          val measured = textMeasurer.measure(label, style)
          drawText(
            textLayoutResult = measured,
            topLeft = Offset(x - measured.size.width * 0.5f, h * 0.10f),
          )
          drawLine(
            color = Color.White.copy(alpha = 0.58f * edgeFade),
            start = Offset(x, h - 6f),
            end = Offset(x, h),
            strokeWidth = 1.6f,
          )
        } else {
          drawLine(
            color = Color.White.copy(alpha = 0.35f * edgeFade),
            start = Offset(x, h - 4f),
            end = Offset(x, h),
            strokeWidth = 1.0f,
          )
        }
      }

      // Center heading caret
      val caret =
        Path().apply {
          moveTo(center, h - 1f)
          lineTo(center - 4.5f, h - 7f)
          lineTo(center + 4.5f, h - 7f)
          close()
        }
      drawPath(caret, color = Color(0xFFFFD15C))
    }

    Text(
      text = "${headingDeg}°",
      color = Color(0xFFFFD15C),
      fontSize = 8.5.sp,
      fontWeight = FontWeight.ExtraBold,
      modifier =
        Modifier.clip(RoundedCornerShape(4.dp))
          .background(Color(0x990A141E))
          .padding(horizontal = 5.dp, vertical = 1.dp),
    )
  }
}

@Composable
private fun LaunchEventCard(
  event: MatchLaunchEvent,
  compact: Boolean,
) {
  val accent = Color(event.accentColorHex)
  val icon =
    when (event) {
      MatchLaunchEvent.WEAPON_SURGE -> Icons.Filled.Bolt
      MatchLaunchEvent.SUPPLY_RUSH -> Icons.Filled.Inventory2
      MatchLaunchEvent.BACK_TO_THE_FRAY -> Icons.Filled.Speed
    }
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    modifier =
      Modifier.clip(RoundedCornerShape(8.dp))
        .background(
          Brush.horizontalGradient(
            colors = listOf(Color(0xD80F1E2C), Color(0xB80B1722)),
          ),
        )
        .border(1.2.dp, accent.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
        .padding(horizontal = if (compact) 11.dp else 14.dp, vertical = if (compact) 6.dp else 8.dp)
        .testTag("launch_event_card"),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(if (compact) 30.dp else 34.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(accent.copy(alpha = 0.22f))
          .border(1.dp, accent.copy(alpha = 0.75f), RoundedCornerShape(6.dp)),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = event.title,
        tint = accent,
        modifier = Modifier.size(if (compact) 18.dp else 20.dp),
      )
    }
    Column {
      Text(
        text = event.title,
        color = Color.White,
        fontSize = if (compact) 11.5.sp else 12.5.sp,
        fontWeight = FontWeight.ExtraBold,
      )
      Spacer(modifier = Modifier.height(1.dp))
      Text(
        text = event.subtitle,
        color = Color.White.copy(alpha = 0.80f),
        fontSize = if (compact) 9.sp else 10.sp,
        fontWeight = FontWeight.Medium,
      )
    }
  }
}

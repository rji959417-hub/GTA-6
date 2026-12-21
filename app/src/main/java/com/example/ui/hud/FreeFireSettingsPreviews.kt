package com.example.ui.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.state.ClothStyle
import com.example.game.state.HairCustomization
import com.example.game.state.HudSnapshot
import com.example.game.state.PantsStyle
import com.example.ui.theme.TacticalCondensedFontFamily

internal val SettingsHudYellow = Color(0xFFF6E200)
internal val SettingsGoldAmber = Color(0xFFFFB800)

@Composable
internal fun FreeFireHudPresetCard(
  slot: Int,
  selected: Boolean,
  hud: HudSnapshot,
  onSelect: () -> Unit,
  onOpenCustom: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accentColor = if (selected) CyberMagenta else CyberCyan
  Box(
    modifier =
      modifier
        .cyberGlassPanel(
          cutPx = 14f,
          highlighted = selected,
          fillColor = Color(0xCC070F20),
        )
        .clickable(onClick = onSelect)
        .testTag("settings_hud_card_$slot"),
  ) {
    // Clean neutral dark gradient + geometric layout diagram (NO character, palm trees, or containers)
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawRect(
        brush =
          Brush.linearGradient(
            0.0f to Color(0xFF0E172A),
            0.5f to Color(0xFF09101E),
            1.0f to Color(0xFF050912),
          )
      )
      // Subtle geometric blueprint grid
      val gridStep = 18.dp.toPx()
      val gridColor = if (selected) CyberMagenta.copy(alpha = 0.08f) else CyberCyan.copy(alpha = 0.06f)
      var gx = gridStep
      while (gx < size.width) {
        drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 0.8f)
        gx += gridStep
      }
      var gy = gridStep
      while (gy < size.height) {
        drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 0.8f)
        gy += gridStep
      }
      drawGeometricLayoutDiagram(slot = slot, selected = selected)
    }

    // Header bar: Layout 1/2/3/4
    Box(
      contentAlignment = Alignment.CenterStart,
      modifier =
        Modifier.align(Alignment.TopStart)
          .fillMaxWidth()
          .height(21.dp)
          .background(
            if (selected) Brush.horizontalGradient(listOf(CyberMagenta.copy(alpha = 0.42f), CyberMagenta.copy(alpha = 0.14f)))
            else Brush.horizontalGradient(listOf(CyberCyan.copy(alpha = 0.16f), Color.Transparent))
          )
          .padding(horizontal = 10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(
          modifier =
            Modifier.size(6.dp)
              .clip(CircleShape)
              .background(accentColor)
        )
        Text(
          text = "Layout $slot",
          fontFamily = CyberTitleFont,
          fontWeight = FontWeight.Bold,
          fontSize = 10.sp,
          letterSpacing = 0.8.sp,
          color = CyberText,
        )
      }
    }

    // Selected state: "Edit Layout" button + magenta corner check badge
    if (selected) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier =
          Modifier.align(Alignment.Center)
            .padding(top = 6.dp)
            .cyberGlassPanel(cutPx = 9f, highlighted = true, fillColor = Color(0xE81C0822))
            .clickable(onClick = onOpenCustom)
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag("settings_hud_custom_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.OpenInFull,
          contentDescription = "Edit Layout",
          tint = CyberMagenta,
          modifier = Modifier.size(12.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "Edit Layout",
          fontFamily = CyberTitleFont,
          fontWeight = FontWeight.Bold,
          fontSize = 10.sp,
          letterSpacing = 0.7.sp,
          color = CyberText,
        )
      }

      Canvas(modifier = Modifier.align(Alignment.BottomEnd).size(20.dp)) {
        val tri =
          Path().apply {
            moveTo(size.width, 0f)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
          }
        drawPath(tri, color = CyberMagenta)
      }
      Icon(
        imageVector = Icons.Filled.Check,
        contentDescription = "Selected Layout",
        tint = Color(0xFFFFFFFF),
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .padding(end = 2.dp, bottom = 1.5.dp)
            .size(10.dp),
      )
    }
  }
}

/** Pure geometric vector schematic (rounded rectangles for buttons/bars, circle for joystick). */
private fun DrawScope.drawGeometricLayoutDiagram(slot: Int, selected: Boolean) {
  val w = size.width
  val h = size.height
  val strokeCol = if (selected) CyberMagenta.copy(alpha = 0.85f) else CyberCyan.copy(alpha = 0.65f)
  val fillCol = if (selected) CyberMagenta.copy(alpha = 0.14f) else CyberCyan.copy(alpha = 0.10f)
  val subtleStroke = Color(0xFF4F7394).copy(alpha = 0.65f)
  val subtleFill = Color(0xFF162742).copy(alpha = 0.55f)
  val rr = CornerRadius(4.dp.toPx(), 4.dp.toPx())

  fun drawButtonRect(cxFrac: Float, cyFrac: Float, wFrac: Float, hFrac: Float, accent: Boolean = false) {
    val bw = w * wFrac
    val bh = h * hFrac
    val tl = Offset(w * cxFrac - bw * 0.5f, h * cyFrac - bh * 0.5f)
    drawRoundRect(if (accent) fillCol else subtleFill, tl, Size(bw, bh), rr)
    drawRoundRect(if (accent) strokeCol else subtleStroke, tl, Size(bw, bh), rr, style = Stroke(width = 1.2.dp.toPx()))
  }

  fun drawJoystick(cxFrac: Float, cyFrac: Float, rFrac: Float) {
    val c = Offset(w * cxFrac, h * cyFrac)
    val r = h * rFrac
    drawCircle(fillCol, radius = r, center = c)
    drawCircle(strokeCol, radius = r, center = c, style = Stroke(width = 1.4.dp.toPx()))
    drawCircle(strokeCol.copy(alpha = 0.35f), radius = r * 0.65f, center = c, style = Stroke(width = 0.8.dp.toPx()))
    drawCircle(strokeCol, radius = r * 0.30f, center = c)
  }

  // Minimap / radar block
  when (slot) {
    3 -> drawButtonRect(0.11f, 0.36f, 0.14f, 0.24f)
    4 -> drawButtonRect(0.89f, 0.36f, 0.14f, 0.24f)
    else -> drawButtonRect(0.11f, 0.34f, 0.13f, 0.22f)
  }

  // Top-right/left squad / status bars
  if (slot == 1 || slot == 2) {
    drawButtonRect(0.84f, 0.30f, 0.20f, 0.10f)
  } else if (slot == 3) {
    drawButtonRect(0.84f, 0.30f, 0.20f, 0.10f)
  } else {
    drawButtonRect(0.15f, 0.34f, 0.19f, 0.14f)
  }

  // Weapon slots strip (rounded rectangles)
  if (slot == 2 || slot == 4) {
    drawButtonRect(0.75f, 0.28f, 0.11f, 0.11f)
    drawButtonRect(0.62f, 0.28f, 0.11f, 0.11f)
  } else {
    drawButtonRect(0.50f, 0.78f, 0.11f, 0.11f)
    drawButtonRect(0.63f, 0.78f, 0.11f, 0.11f)
  }

  // Center-bottom HP / EP bars
  drawRoundRect(
    color = strokeCol.copy(alpha = 0.55f),
    topLeft = Offset(w * 0.36f, h * 0.90f),
    size = Size(w * 0.28f, 3.dp.toPx()),
    cornerRadius = CornerRadius(2f, 2f),
  )
  drawRoundRect(
    color = CyberCyan.copy(alpha = 0.45f),
    topLeft = Offset(w * 0.36f, h * 0.85f),
    size = Size(w * 0.20f, 2.dp.toPx()),
    cornerRadius = CornerRadius(2f, 2f),
  )

  // Joystick circle (left side) + action buttons (rounded rectangles)
  when (slot) {
    1 -> {
      drawJoystick(0.16f, 0.72f, 0.14f)
      drawButtonRect(0.06f, 0.52f, 0.065f, 0.11f) // medkit
      drawButtonRect(0.84f, 0.64f, 0.13f, 0.24f, accent = true) // fire
      drawButtonRect(0.68f, 0.62f, 0.085f, 0.13f) // scope
      drawButtonRect(0.75f, 0.85f, 0.075f, 0.11f) // crouch
      drawButtonRect(0.90f, 0.85f, 0.075f, 0.11f) // jump
    }
    2 -> {
      drawJoystick(0.19f, 0.73f, 0.14f)
      drawButtonRect(0.26f, 0.40f, 0.085f, 0.15f, accent = true) // left fire
      drawButtonRect(0.88f, 0.60f, 0.12f, 0.22f, accent = true) // right fire
      drawButtonRect(0.91f, 0.36f, 0.08f, 0.12f) // scope
      drawButtonRect(0.74f, 0.72f, 0.075f, 0.11f) // reload
      drawButtonRect(0.76f, 0.87f, 0.075f, 0.10f) // crouch
      drawButtonRect(0.90f, 0.87f, 0.075f, 0.10f) // prone
    }
    3 -> {
      drawJoystick(0.15f, 0.74f, 0.135f)
      drawButtonRect(0.07f, 0.56f, 0.075f, 0.14f, accent = true) // left fire
      drawButtonRect(0.30f, 0.82f, 0.075f, 0.12f) // medkit
      drawButtonRect(0.84f, 0.67f, 0.125f, 0.22f, accent = true) // main fire
      drawButtonRect(0.91f, 0.44f, 0.075f, 0.12f) // scope
      drawButtonRect(0.68f, 0.58f, 0.075f, 0.11f) // bag
      drawButtonRect(0.91f, 0.86f, 0.075f, 0.10f) // crouch
    }
    else -> {
      drawJoystick(0.16f, 0.72f, 0.14f)
      drawButtonRect(0.06f, 0.69f, 0.065f, 0.12f) // medkit
      drawButtonRect(0.24f, 0.42f, 0.08f, 0.15f, accent = true) // left fire
      drawButtonRect(0.91f, 0.54f, 0.08f, 0.13f) // scope
      drawButtonRect(0.83f, 0.74f, 0.125f, 0.22f, accent = true) // main fire
      drawButtonRect(0.67f, 0.84f, 0.075f, 0.11f) // crouch
      drawButtonRect(0.77f, 0.62f, 0.07f, 0.10f) // reload
    }
  }
}

internal fun DrawScope.drawTrainingTarmacBackdrop() {
  val w = size.width
  val h = size.height
  val horizonY = h * 0.50f

  // Sky gradient
  drawRect(
    brush =
      Brush.verticalGradient(
        0.0f to Color(0xFF4F87C4),
        0.55f to Color(0xFF9AC2E4),
        1.0f to Color(0xFFD7E5EE),
      ),
    size = Size(w, horizonY),
  )

  // Soft coastal clouds
  drawOval(Color.White.copy(alpha = 0.34f), topLeft = Offset(w * 0.14f, h * 0.08f), size = Size(w * 0.24f, h * 0.09f))
  drawOval(Color.White.copy(alpha = 0.28f), topLeft = Offset(w * 0.56f, h * 0.12f), size = Size(w * 0.26f, h * 0.08f))

  // Distant ocean & island band
  drawRect(
    color = Color(0xFF7B9EB2),
    topLeft = Offset(0f, horizonY - h * 0.03f),
    size = Size(w, h * 0.05f),
  )

  // Shipping containers along tarmac edge (like Free Fire Bermuda / Training grounds)
  drawRect(Color(0xFF56687A), topLeft = Offset(w * 0.03f, horizonY - h * 0.10f), size = Size(w * 0.14f, h * 0.10f))
  drawRect(Color(0xFF8C4C42), topLeft = Offset(w * 0.18f, horizonY - h * 0.08f), size = Size(w * 0.10f, h * 0.08f))
  drawRect(Color(0xFF5F6A74), topLeft = Offset(w * 0.72f, horizonY - h * 0.09f), size = Size(w * 0.13f, h * 0.09f))

  // Tropical palm trees silhouette cluster on left and right
  val palmSpots = listOf(0.16f, 0.22f, 0.29f, 0.36f, 0.62f, 0.68f, 0.75f, 0.83f)
  palmSpots.forEachIndexed { idx, xFrac ->
    val px = w * xFrac
    val trunkH = h * (0.20f + (idx % 3) * 0.045f)
    val topY = horizonY - trunkH
    drawLine(
      color = Color(0xFF3E3B33),
      start = Offset(px, horizonY),
      end = Offset(px + (if (idx % 2 == 0) 2.5f else -2.5f), topY),
      strokeWidth = 2.2f,
    )
    // Palm fronds
    for (angleIdx in 0..4) {
      val dx = (angleIdx - 2) * (w * 0.025f)
      val dy = if (angleIdx == 2) -h * 0.035f else h * 0.015f
      drawLine(
        color = Color(0xFF324F2E),
        start = Offset(px, topY),
        end = Offset(px + dx, topY + dy),
        strokeWidth = 2.1f,
        cap = StrokeCap.Round,
      )
    }
  }

  // Gray asphalt / tarmac ground
  drawRect(
    brush =
      Brush.verticalGradient(
        listOf(Color(0xFF6B6F75), Color(0xFF5E6168), Color(0xFF51545B)),
      ),
    topLeft = Offset(0f, horizonY),
    size = Size(w, h - horizonY),
  )
  // Subtle tarmac joint line
  drawLine(
    color = Color(0x33222429),
    start = Offset(0f, horizonY + (h - horizonY) * 0.25f),
    end = Offset(w, horizonY + (h - horizonY) * 0.25f),
    strokeWidth = 1f,
  )
}

/**
 * Draws the player's own Free Fire character from the BACK SIDE standing on the tarmac
 * (white-hooded crimson-and-gold tactical outfit seen from behind, dynamically tinted if
 * the player equipped a custom cloth/pants/hair style in the Vault).
 */
internal fun DrawScope.drawUserCharacterBackView(
  hud: HudSnapshot,
  cxFrac: Float = 0.485f,
  footYFrac: Float = 0.96f,
  charHFrac: Float = 0.64f,
) {
  val w = size.width
  val h = size.height
  val cx = w * cxFrac
  val footY = h * footYFrac
  val charH = h * charHFrac

  val useDefaultWhiteHood =
    hud.heroPresetIndex == 0 && hud.equippedCloth == ClothStyle.PRESET_DEFAULT
  val jacketColor =
    if (useDefaultWhiteHood) Color(0xFFF1F3F7)
    else hud.equippedCloth.tunicColor?.let { Color(it[0], it[1], it[2]) } ?: Color(0xFFF1F3F7)
  val jacketShade =
    if (useDefaultWhiteHood) Color(0xFFD2D8E3)
    else Color(
      (jacketColor.red * 0.78f).coerceIn(0f, 1f),
      (jacketColor.green * 0.78f).coerceIn(0f, 1f),
      (jacketColor.blue * 0.78f).coerceIn(0f, 1f),
    )
  val pantsColor =
    if (hud.equippedPants == PantsStyle.PRESET_DEFAULT) Color(0xFFEDEFF4)
    else hud.equippedPants.pantsColor?.let { Color(it[0], it[1], it[2]) } ?: Color(0xFFEDEFF4)
  val skinColor = Color(0xFFB87F58)
  val accentCrimson = Color(0xFFE03454)
  val accentGold = Color(0xFFE8BE38)
  val hairColor =
    hud.equippedHair.hairColor?.let { Color(it[0], it[1], it[2]) } ?: Color(0xFF1A1C24)

  // Ground shadow under boots
  drawOval(
    color = Color(0x55000000),
    topLeft = Offset(cx - charH * 0.18f, footY - charH * 0.04f),
    size = Size(charH * 0.36f, charH * 0.07f),
  )

  // Legs (left & right fitted trousers + crimson side flare + black/gold boots)
  val hipY = footY - charH * 0.44f
  val ankleY = footY - charH * 0.11f
  val legW = charH * 0.088f

  // Left leg
  val leftLeg =
    Path().apply {
      moveTo(cx - charH * 0.105f, hipY)
      lineTo(cx - charH * 0.01f, hipY + charH * 0.02f)
      lineTo(cx - charH * 0.025f, ankleY)
      lineTo(cx - charH * 0.105f, ankleY)
      close()
    }
  drawPath(leftLeg, color = pantsColor)
  // Crimson flame pattern on outer left thigh
  drawPath(
    Path().apply {
      moveTo(cx - charH * 0.104f, hipY + charH * 0.07f)
      lineTo(cx - charH * 0.062f, hipY + charH * 0.13f)
      lineTo(cx - charH * 0.095f, hipY + charH * 0.19f)
      close()
    },
    color = accentCrimson,
  )

  // Right leg
  val rightLeg =
    Path().apply {
      moveTo(cx + charH * 0.01f, hipY + charH * 0.02f)
      lineTo(cx + charH * 0.105f, hipY)
      lineTo(cx + charH * 0.105f, ankleY)
      lineTo(cx + charH * 0.025f, ankleY)
      close()
    }
  drawPath(rightLeg, color = pantsColor)
  // Subtle inner shadow between legs
  drawLine(
    color = Color(0x44202430),
    start = Offset(cx - charH * 0.018f, hipY + charH * 0.04f),
    end = Offset(cx - charH * 0.024f, ankleY),
    strokeWidth = 1.1f,
  )

  // Black tactical boots + gold cuffs & gold soles
  drawRoundRect(
    color = Color(0xFF14161B),
    topLeft = Offset(cx - charH * 0.112f, ankleY - charH * 0.01f),
    size = Size(legW * 1.02f, charH * 0.115f),
    cornerRadius = CornerRadius(3f, 3f),
  )
  drawRoundRect(
    color = Color(0xFF14161B),
    topLeft = Offset(cx + charH * 0.022f, ankleY - charH * 0.01f),
    size = Size(legW * 1.02f, charH * 0.115f),
    cornerRadius = CornerRadius(3f, 3f),
  )
  // Gold boot cuff & sole accents
  drawRect(accentGold, topLeft = Offset(cx - charH * 0.112f, ankleY), size = Size(legW, charH * 0.018f))
  drawRect(accentGold, topLeft = Offset(cx + charH * 0.022f, ankleY), size = Size(legW, charH * 0.018f))
  drawRect(accentGold, topLeft = Offset(cx - charH * 0.112f, footY - charH * 0.015f), size = Size(legW, charH * 0.016f))
  drawRect(accentGold, topLeft = Offset(cx + charH * 0.022f, footY - charH * 0.015f), size = Size(legW, charH * 0.016f))

  // Muscular tan arms hanging slightly outward at sides + white hand wraps
  val shoulderY = footY - charH * 0.77f
  val wristY = footY - charH * 0.48f
  // Left arm
  drawLine(
    color = skinColor,
    start = Offset(cx - charH * 0.125f, shoulderY + charH * 0.03f),
    end = Offset(cx - charH * 0.16f, wristY),
    strokeWidth = charH * 0.056f,
    cap = StrokeCap.Round,
  )
  drawLine(
    color = Color(0xFFEBEFF5),
    start = Offset(cx - charH * 0.152f, wristY - charH * 0.05f),
    end = Offset(cx - charH * 0.162f, wristY + charH * 0.035f),
    strokeWidth = charH * 0.052f,
    cap = StrokeCap.Round,
  )
  // Right arm
  drawLine(
    color = skinColor,
    start = Offset(cx + charH * 0.125f, shoulderY + charH * 0.03f),
    end = Offset(cx + charH * 0.16f, wristY),
    strokeWidth = charH * 0.056f,
    cap = StrokeCap.Round,
  )
  drawLine(
    color = Color(0xFFEBEFF5),
    start = Offset(cx + charH * 0.152f, wristY - charH * 0.05f),
    end = Offset(cx + charH * 0.162f, wristY + charH * 0.035f),
    strokeWidth = charH * 0.052f,
    cap = StrokeCap.Round,
  )

  // Torso (sleeveless V-taper white jacket from the back)
  val torsoPath =
    Path().apply {
      moveTo(cx - charH * 0.135f, shoulderY)
      lineTo(cx + charH * 0.135f, shoulderY)
      lineTo(cx + charH * 0.105f, hipY + charH * 0.01f)
      lineTo(cx - charH * 0.105f, hipY + charH * 0.01f)
      close()
    }
  drawPath(torsoPath, color = jacketColor)
  // Subtle right-side depth shading on torso
  drawPath(
    Path().apply {
      moveTo(cx + charH * 0.03f, shoulderY)
      lineTo(cx + charH * 0.135f, shoulderY)
      lineTo(cx + charH * 0.105f, hipY + charH * 0.01f)
      lineTo(cx + charH * 0.02f, hipY + charH * 0.01f)
      close()
    },
    color = jacketShade.copy(alpha = 0.45f),
  )

  // Gold shoulder trim tabs
  drawRect(accentGold, topLeft = Offset(cx - charH * 0.135f, shoulderY), size = Size(charH * 0.042f, charH * 0.026f))
  drawRect(accentGold, topLeft = Offset(cx + charH * 0.093f, shoulderY), size = Size(charH * 0.042f, charH * 0.026f))

  // Dark vertical spine/dagger crest down the center of the back
  drawLine(
    color = Color(0xFF1A1E26),
    start = Offset(cx, shoulderY + charH * 0.05f),
    end = Offset(cx, shoulderY + charH * 0.21f),
    strokeWidth = charH * 0.020f,
    cap = StrokeCap.Round,
  )
  drawLine(
    color = Color(0xFF1A1E26),
    start = Offset(cx - charH * 0.035f, shoulderY + charH * 0.10f),
    end = Offset(cx + charH * 0.035f, shoulderY + charH * 0.10f),
    strokeWidth = charH * 0.016f,
    cap = StrokeCap.Round,
  )

  // Twin waist strap & crimson-gold hip trim
  drawRect(
    color = Color(0xFF282B33),
    topLeft = Offset(cx - charH * 0.106f, hipY - charH * 0.055f),
    size = Size(charH * 0.212f, charH * 0.028f),
  )
  drawRect(
    color = accentCrimson,
    topLeft = Offset(cx - charH * 0.108f, hipY - charH * 0.02f),
    size = Size(charH * 0.216f, charH * 0.026f),
  )
  drawRect(
    color = accentGold,
    topLeft = Offset(cx - charH * 0.02f, hipY - charH * 0.052f),
    size = Size(charH * 0.04f, charH * 0.024f),
  )

  // Head / White Assassin Hood from the back (or custom hair if user selected non-default hair)
  val headCenterY = footY - charH * 0.875f
  if (hud.equippedHair == HairCustomization.PRESET_DEFAULT && useDefaultWhiteHood) {
    // Pointed white hood covering back of head with crimson neck trim
    val hoodPath =
      Path().apply {
        moveTo(cx, headCenterY - charH * 0.105f)
        quadraticTo(cx + charH * 0.095f, headCenterY - charH * 0.055f, cx + charH * 0.072f, shoulderY + charH * 0.015f)
        lineTo(cx - charH * 0.072f, shoulderY + charH * 0.015f)
        quadraticTo(cx - charH * 0.095f, headCenterY - charH * 0.055f, cx, headCenterY - charH * 0.105f)
        close()
      }
    drawPath(hoodPath, color = jacketColor)
    // Back hood seam curve & crimson collar accent
    drawLine(
      color = jacketShade,
      start = Offset(cx, headCenterY - charH * 0.095f),
      end = Offset(cx, shoulderY + charH * 0.005f),
      strokeWidth = 1.2f,
    )
    drawRect(
      color = accentCrimson,
      topLeft = Offset(cx - charH * 0.068f, shoulderY - charH * 0.005f),
      size = Size(charH * 0.136f, charH * 0.018f),
    )
  } else {
    drawCircle(
      color = skinColor,
      radius = charH * 0.072f,
      center = Offset(cx, headCenterY + charH * 0.01f),
    )
    drawArc(
      color = hairColor,
      startAngle = 160f,
      sweepAngle = 220f,
      useCenter = true,
      topLeft = Offset(cx - charH * 0.076f, headCenterY - charH * 0.078f),
      size = Size(charH * 0.152f, charH * 0.145f),
    )
  }
}

private fun DrawScope.drawMiniHudOverlayForSlot(slot: Int) {
  val w = size.width
  val h = size.height
  val uiStroke = Color.White.copy(alpha = 0.55f)
  val uiFill = Color.Black.copy(alpha = 0.30f)

  // Helper circles for buttons
  fun drawBtnCircle(fx: Float, fy: Float, rFrac: Float = 0.062f, highlight: Boolean = false) {
    val c = Offset(w * fx, h * fy)
    val r = h * rFrac
    drawCircle(if (highlight) Color.White.copy(alpha = 0.85f) else uiFill, radius = r, center = c)
    drawCircle(uiStroke, radius = r, center = c, style = Stroke(width = 1.2f))
  }

  // Minimap (HUD 3 top-left, HUD 4 top-right)
  if (slot == 3 || slot == 4) {
    val mapX = if (slot == 3) w * 0.02f else w * 0.84f
    val mapY = if (slot == 3) h * 0.19f else h * 0.17f
    val mapS = h * 0.22f
    drawRect(Color(0xFF4F7B6C), topLeft = Offset(mapX, mapY), size = Size(mapS, mapS))
    drawRect(Color.White.copy(alpha = 0.6f), topLeft = Offset(mapX, mapY), size = Size(mapS, mapS), style = Stroke(1f))
  }

  // Joystick (all 4 HUDs bottom-left)
  val joyX = if (slot == 2) w * 0.19f else w * 0.15f
  val joyY = h * 0.72f
  drawCircle(Color.White.copy(alpha = 0.16f), radius = h * 0.14f, center = Offset(joyX, joyY))
  drawCircle(Color.White.copy(alpha = 0.42f), radius = h * 0.14f, center = Offset(joyX, joyY), style = Stroke(1.3f))
  drawCircle(Color.White.copy(alpha = 0.55f), radius = h * 0.055f, center = Offset(joyX, joyY))

  // Bottom HP / EP bars
  val barW = w * 0.24f
  val barX = w * 0.37f
  drawRect(Color(0xFFE7B62C), topLeft = Offset(barX, h * 0.91f), size = Size(barW * 0.72f, 2.2f))
  drawRect(Color(0xFFEDF1F5), topLeft = Offset(barX, h * 0.945f), size = Size(barW, 2.5f))

  // Fire button (right side) + secondary action clusters matching each card
  when (slot) {
    1 -> {
      drawBtnCircle(0.05f, 0.50f, 0.055f) // medkit
      drawBtnCircle(0.18f, 0.42f, 0.095f, highlight = true) // backpack highlight
      drawBtnCircle(0.68f, 0.72f, 0.055f) // reload/gun
      drawBtnCircle(0.84f, 0.68f, 0.115f) // main fire
      drawBtnCircle(0.75f, 0.87f, 0.055f) // crouch
      drawBtnCircle(0.91f, 0.85f, 0.055f) // prone
    }
    2 -> {
      drawBtnCircle(0.24f, 0.28f, 0.068f) // left fire
      drawBtnCircle(0.92f, 0.25f, 0.058f) // scope
      drawBtnCircle(0.71f, 0.46f, 0.055f) // bag
      drawBtnCircle(0.88f, 0.62f, 0.088f) // main fire
      drawBtnCircle(0.76f, 0.85f, 0.055f) // crouch
      drawBtnCircle(0.88f, 0.85f, 0.055f) // prone
    }
    3 -> {
      drawBtnCircle(0.07f, 0.56f, 0.068f) // left fire
      drawBtnCircle(0.27f, 0.88f, 0.058f) // medkit
      drawBtnCircle(0.91f, 0.50f, 0.065f) // scope
      drawBtnCircle(0.82f, 0.72f, 0.105f) // main fire
      drawBtnCircle(0.63f, 0.68f, 0.052f) // bag
      drawBtnCircle(0.69f, 0.86f, 0.052f) // crouch
      drawBtnCircle(0.92f, 0.86f, 0.052f) // prone
    }
    else -> {
      drawBtnCircle(0.06f, 0.69f, 0.055f) // medkit
      drawBtnCircle(0.22f, 0.34f, 0.075f) // left fire
      drawBtnCircle(0.92f, 0.54f, 0.068f) // scope
      drawBtnCircle(0.84f, 0.76f, 0.105f) // main fire
      drawBtnCircle(0.66f, 0.85f, 0.052f) // crouch
      drawBtnCircle(0.77f, 0.88f, 0.048f) // prone
    }
  }
}

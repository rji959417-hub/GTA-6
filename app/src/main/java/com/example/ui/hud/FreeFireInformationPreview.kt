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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.state.HudSnapshot

internal enum class InformationSettingKey {
  CROSSHAIR_TYPE,
  DAMAGE_INDICATOR,
  HITMARKER,
  SMART_MESSAGE_SUGGESTIONS,
  TEAMMATE_NICKNAME,
  ENEMY_OUTLINE,
  DISPLAY_SP_NUMBER_FIRST,
  ACCESS_TYPE,
  IN_MATCH_TIPS,
  ELIMINATION_NOTIFICATIONS,
  GUNSHOT_ALERTS,
  ITEM_FINDER,
  AUTO_QUICK_MESSAGES,
}

@Composable
internal fun InformationPreviewPane(
  selectedKey: InformationSettingKey,
  data: FreeFireSettingsData,
  hud: HudSnapshot,
  onResetInformation: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    verticalArrangement = Arrangement.SpaceBetween,
    modifier = modifier.fillMaxHeight(),
  ) {
    // Top Preview Card + Caption
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .weight(1f)
          .background(Color(0xCC0E1118), RoundedCornerShape(1.5.dp))
          .border(0.7.dp, Color(0x33FFFFFF), RoundedCornerShape(1.5.dp)),
    ) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .weight(1f)
            .clip(RoundedCornerShape(topStart = 1.5.dp, topEnd = 1.5.dp)),
      ) {
        if (selectedKey == InformationSettingKey.CROSSHAIR_TYPE ||
          selectedKey == InformationSettingKey.HITMARKER ||
          selectedKey == InformationSettingKey.DAMAGE_INDICATOR
        ) {
          CrosshairCollageCanvas(
            selectedKey = selectedKey,
            data = data,
            hud = hud,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          SingleSettingPreviewCanvas(
            selectedKey = selectedKey,
            data = data,
            hud = hud,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }

      // Caption strip underneath preview matching screenshot wording
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .background(Color(0xEB0E1117))
            .padding(horizontal = 8.dp, vertical = 7.dp),
      ) {
        Text(
          text = informationPreviewCaption(selectedKey, data),
          fontSize = 10.sp,
          lineHeight = 12.5.sp,
          color = Color(0xFFE7ECF4),
        )
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    // Bottom-Left Reset (↺) Button
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(30.dp)
            .background(Color(0xDD1A1E28), RoundedCornerShape(2.dp))
            .border(0.8.dp, Color(0x55FFFFFF), RoundedCornerShape(2.dp))
            .clickable(onClick = onResetInformation)
            .testTag("info_reset_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Refresh,
          contentDescription = "Reset Information Settings",
          tint = Color(0xFFF3F6FA),
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

/**
 * 5-panel collage matching Screenshot 1 & 2:
 * 4 quadrants showing different weapon reticles around the player & yellow training dummy,
 * plus 1 crisp white-framed center overlay panel showing hitmarkers & damage feedback.
 */
@Composable
private fun CrosshairCollageCanvas(
  selectedKey: InformationSettingKey,
  data: FreeFireSettingsData,
  hud: HudSnapshot,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val midX = w * 0.5f
    val midY = h * 0.5f

    // Tile 1 (Top-Left): Pistol/Default reticle
    drawCollageTile(left = 0f, top = 0f, tileW = midX, tileH = midY, hud = hud, styleIdx = 0, data = data)
    // Tile 2 (Top-Right): SMG/AR orange bracket reticle
    drawCollageTile(left = midX, top = 0f, tileW = midX, tileH = midY, hud = hud, styleIdx = 1, data = data)
    // Tile 3 (Bottom-Left): Shotgun circular reticle
    drawCollageTile(left = 0f, top = midY, tileW = midX, tileH = midY, hud = hud, styleIdx = 2, data = data)
    // Tile 4 (Bottom-Right): Sniper / Launcher wide reticle
    drawCollageTile(left = midX, top = midY, tileW = midX, tileH = midY, hud = hud, styleIdx = 3, data = data)

    // Thin dark dividers between the 4 quadrants
    drawLine(Color(0xFF0A0D12), Offset(midX, 0f), Offset(midX, h), strokeWidth = 1.6f)
    drawLine(Color(0xFF0A0D12), Offset(0f, midY), Offset(w, midY), strokeWidth = 1.6f)

    // Centered inset tile (white border + curved orange hitmarker/damage overlay)
    val cW = w * 0.54f
    val cH = h * 0.42f
    val cL = (w - cW) * 0.5f
    val cT = (h - cH) * 0.5f
    drawCollageTile(
      left = cL,
      top = cT,
      tileW = cW,
      tileH = cH,
      hud = hud,
      styleIdx = 4,
      data = data,
      highlightMode = selectedKey,
    )
    drawRect(
      color = Color(0xFFF3F6FA),
      topLeft = Offset(cL, cT),
      size = Size(cW, cH),
      style = Stroke(width = 1.8f),
    )
  }
}

private fun DrawScope.drawCollageTile(
  left: Float,
  top: Float,
  tileW: Float,
  tileH: Float,
  hud: HudSnapshot,
  styleIdx: Int,
  data: FreeFireSettingsData,
  highlightMode: InformationSettingKey? = null,
) {
  clipRect(left = left, top = top, right = left + tileW, bottom = top + tileH) {
    val horizonY = top + tileH * 0.42f
    // Sky & tropical island horizon
    drawRect(
      brush =
        Brush.verticalGradient(
          0f to Color(0xFF5389BE),
          1f to Color(0xFFCDE1EB),
          startY = top,
          endY = horizonY,
        ),
      topLeft = Offset(left, top),
      size = Size(tileW, tileH * 0.42f),
    )
    // Warm sunlit training ground concrete/grass
    drawRect(
      brush =
        Brush.verticalGradient(
          0f to Color(0xFF839675),
          0.45f to Color(0xFF7B8582),
          1f to Color(0xFF6B7074),
          startY = horizonY,
          endY = top + tileH,
        ),
      topLeft = Offset(left, horizonY),
      size = Size(tileW, tileH * 0.58f),
    )
    // Palm silhouettes along horizon
    for (p in 0..3) {
      val px = left + tileW * (0.12f + p * 0.25f)
      val py = horizonY - tileH * 0.14f
      drawLine(Color(0xFF3E4B35), Offset(px, horizonY), Offset(px, py), strokeWidth = 1.8f)
      drawCircle(Color(0xFF34572F), radius = tileW * 0.055f, center = Offset(px, py))
    }

    // Yellow Target Dummy standing downrange
    val dummyX = left + tileW * 0.56f
    val dummyFootY = top + tileH * 0.69f
    val dummyH = tileH * 0.34f
    // Dummy legs, torso, arms, head
    drawRoundRect(
      color = Color(0xFFE7B624),
      topLeft = Offset(dummyX - dummyH * 0.16f, dummyFootY - dummyH * 0.78f),
      size = Size(dummyH * 0.32f, dummyH * 0.46f),
      cornerRadius = CornerRadius(4f, 4f),
    )
    drawLine(
      color = Color(0xFFD5A21B),
      start = Offset(dummyX - dummyH * 0.08f, dummyFootY - dummyH * 0.34f),
      end = Offset(dummyX - dummyH * 0.09f, dummyFootY),
      strokeWidth = dummyH * 0.10f,
      cap = StrokeCap.Round,
    )
    drawLine(
      color = Color(0xFFD5A21B),
      start = Offset(dummyX + dummyH * 0.08f, dummyFootY - dummyH * 0.34f),
      end = Offset(dummyX + dummyH * 0.09f, dummyFootY),
      strokeWidth = dummyH * 0.10f,
      cap = StrokeCap.Round,
    )
    drawCircle(
      color = Color(0xFF202228),
      radius = dummyH * 0.105f,
      center = Offset(dummyX, dummyFootY - dummyH * 0.89f),
    )

    // Player character back silhouette on left of tile
    val charCx = left + tileW * 0.21f
    val charFootY = top + tileH * 0.98f
    val charH = tileH * 0.78f
    val jacketCol =
      hud.equippedCloth.tunicColor?.let { Color(it[0], it[1], it[2]) }
        ?: Color(0xFF25354C)
    // Legs
    drawLine(
      Color(0xFF2B2E38),
      Offset(charCx - charH * 0.07f, charFootY - charH * 0.36f),
      Offset(charCx - charH * 0.08f, charFootY),
      strokeWidth = charH * 0.09f,
    )
    drawLine(
      Color(0xFF2B2E38),
      Offset(charCx + charH * 0.07f, charFootY - charH * 0.36f),
      Offset(charCx + charH * 0.08f, charFootY),
      strokeWidth = charH * 0.09f,
    )
    // Torso & shoulders
    drawRoundRect(
      color = jacketCol,
      topLeft = Offset(charCx - charH * 0.16f, charFootY - charH * 0.72f),
      size = Size(charH * 0.32f, charH * 0.38f),
      cornerRadius = CornerRadius(6f, 6f),
    )
    // Red shoulder collar accent + cap/hood
    drawRoundRect(
      color = Color(0xFFC9303E),
      topLeft = Offset(charCx - charH * 0.13f, charFootY - charH * 0.73f),
      size = Size(charH * 0.26f, charH * 0.09f),
      cornerRadius = CornerRadius(4f, 4f),
    )
    drawCircle(
      color = Color(0xFFECEFF4),
      radius = charH * 0.10f,
      center = Offset(charCx, charFootY - charH * 0.83f),
    )
    // Slung weapon on back
    drawLine(
      color = Color(0xFF4B372B),
      start = Offset(charCx - charH * 0.10f, charFootY - charH * 0.82f),
      end = Offset(charCx + charH * 0.14f, charFootY - charH * 0.44f),
      strokeWidth = charH * 0.055f,
      cap = StrokeCap.Round,
    )

    // Reticle / Hitmarker centered on dummy torso
    val rx = dummyX
    val ry = dummyFootY - dummyH * 0.58f
    val isNewCrosshair = data.crosshairType == "New"
    when (styleIdx) {
      0 -> {
        // Pistol / Standard crosshair
        val r = tileW * 0.055f
        drawCircle(Color.White.copy(alpha = 0.9f), radius = 1.8f, center = Offset(rx, ry))
        drawLine(Color.White, Offset(rx - r * 1.4f, ry), Offset(rx - r * 0.5f, ry), strokeWidth = 1.4f)
        drawLine(Color.White, Offset(rx + r * 0.5f, ry), Offset(rx + r * 1.4f, ry), strokeWidth = 1.4f)
        drawLine(Color.White, Offset(rx, ry - r * 1.4f), Offset(rx, ry - r * 0.5f), strokeWidth = 1.4f)
        drawLine(Color.White, Offset(rx, ry + r * 0.5f), Offset(rx, ry + r * 1.4f), strokeWidth = 1.4f)
      }
      1 -> {
        // SMG/AR curved orange-gold brackets when New, or straight bars when Classic
        val r = tileW * 0.085f
        val col = if (isNewCrosshair) Color(0xFFFF7A26) else Color.White
        if (isNewCrosshair) {
          drawArc(col, -45f, 90f, false, Offset(rx - r, ry - r), Size(r * 2f, r * 2f), style = Stroke(2.2f))
          drawArc(col, 135f, 90f, false, Offset(rx - r, ry - r), Size(r * 2f, r * 2f), style = Stroke(2.2f))
        } else {
          drawCircle(col, radius = r * 0.8f, center = Offset(rx, ry), style = Stroke(1.6f))
        }
        drawCircle(Color(0xFFFFD140), radius = 1.8f, center = Offset(rx, ry))
      }
      2 -> {
        // Shotgun circular bloom ring
        val r = tileW * 0.11f
        drawCircle(
          color = if (isNewCrosshair) Color(0xFFE94D35) else Color.White,
          radius = r,
          center = Offset(rx, ry),
          style = Stroke(width = 1.9f),
        )
        drawCircle(Color.White, radius = 1.6f, center = Offset(rx, ry))
      }
      3 -> {
        // Sniper / Heavy cyan+yellow horizontal brackets
        val r = tileW * 0.12f
        val col = if (isNewCrosshair) Color(0xFF4BE0FF) else Color.White
        drawArc(col, -35f, 70f, false, Offset(rx - r, ry - r), Size(r * 2f, r * 2f), style = Stroke(2.2f))
        drawArc(col, 145f, 70f, false, Offset(rx - r, ry - r), Size(r * 2f, r * 2f), style = Stroke(2.2f))
        drawLine(Color(0xFFFFD840), Offset(rx - r * 1.25f, ry), Offset(rx - r * 0.45f, ry), strokeWidth = 2f)
        drawLine(Color(0xFFFFD840), Offset(rx + r * 0.45f, ry), Offset(rx + r * 1.25f, ry), strokeWidth = 2f)
      }
      4 -> {
        // Center inset panel: Hitmarker / Damage Indicator showcase
        val newHit = data.hitmarkerStyle == "New"
        val r = tileW * 0.14f
        if (newHit) {
          drawArc(Color(0xFFFF4D2E), -36f, 72f, false, Offset(rx - r, ry - r), Size(r * 2f, r * 2f), style = Stroke(3.6f, cap = StrokeCap.Round))
          drawArc(Color(0xFFFF4D2E), 144f, 72f, false, Offset(rx - r, ry - r), Size(r * 2f, r * 2f), style = Stroke(3.6f, cap = StrokeCap.Round))
        } else {
          val d = r * 0.72f
          drawLine(Color.White, Offset(rx - d, ry - d), Offset(rx - d * 0.35f, ry - d * 0.35f), strokeWidth = 2.6f)
          drawLine(Color.White, Offset(rx + d, ry - d), Offset(rx + d * 0.35f, ry - d * 0.35f), strokeWidth = 2.6f)
          drawLine(Color.White, Offset(rx - d, ry + d), Offset(rx - d * 0.35f, ry + d * 0.35f), strokeWidth = 2.6f)
          drawLine(Color.White, Offset(rx + d, ry + d), Offset(rx + d * 0.35f, ry + d * 0.35f), strokeWidth = 2.6f)
        }
        if (highlightMode == InformationSettingKey.DAMAGE_INDICATOR) {
          // Draw glowing hit pill vs classic crisp burst above dummy head
          val pillColor = if (data.damageIndicator == "New") Color(0xFFE63946) else Color(0xFFFFD13B)
          drawRoundRect(
            color = pillColor,
            topLeft = Offset(rx - tileW * 0.10f, dummyFootY - dummyH * 1.15f),
            size = Size(tileW * 0.20f, tileH * 0.14f),
            cornerRadius = CornerRadius(6f, 6f),
          )
        }
      }
    }
  }
}

@Composable
private fun SingleSettingPreviewCanvas(
  selectedKey: InformationSettingKey,
  data: FreeFireSettingsData,
  hud: HudSnapshot,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawTrainingTarmacBackdrop()
      val w = size.width
      val h = size.height

      when (selectedKey) {
        InformationSettingKey.ENEMY_OUTLINE -> {
          drawUserCharacterBackView(hud = hud, cxFrac = 0.30f, footYFrac = 0.96f, charHFrac = 0.62f)
          // Enemy target silhouette on right with optional red-orange glow outline
          val ex = w * 0.70f
          val eFoot = h * 0.74f
          val eh = h * 0.36f
          if (data.enemyOutline) {
            drawOval(
              color = Color(0xAAFF3B1F),
              topLeft = Offset(ex - eh * 0.24f, eFoot - eh * 0.08f),
              size = Size(eh * 0.48f, eh * 0.14f),
              style = Stroke(width = 3f),
            )
            drawRoundRect(
              color = Color(0xFFFF4A24),
              topLeft = Offset(ex - eh * 0.19f, eFoot - eh * 0.96f),
              size = Size(eh * 0.38f, eh * 0.94f),
              cornerRadius = CornerRadius(12f, 12f),
              style = Stroke(width = 3.2f),
            )
          }
          drawRoundRect(
            color = Color(0xFFE7B624),
            topLeft = Offset(ex - eh * 0.14f, eFoot - eh * 0.76f),
            size = Size(eh * 0.28f, eh * 0.48f),
            cornerRadius = CornerRadius(5f, 5f),
          )
          drawCircle(Color(0xFF202228), radius = eh * 0.10f, center = Offset(ex, eFoot - eh * 0.86f))
        }
        InformationSettingKey.GUNSHOT_ALERTS, InformationSettingKey.ITEM_FINDER -> {
          // Tactical radar preview on dark grid card
          val rSize = minOf(w, h) * 0.62f
          val rLeft = (w - rSize) * 0.5f
          val rTop = (h - rSize) * 0.5f
          drawRoundRect(Color(0xD9101E2E), Offset(rLeft, rTop), Size(rSize, rSize), CornerRadius(12f, 12f))
          drawRoundRect(Color(0xAA38BDF8), Offset(rLeft, rTop), Size(rSize, rSize), CornerRadius(12f, 12f), style = Stroke(2f))
          val rCx = rLeft + rSize * 0.5f
          val rCy = rTop + rSize * 0.5f
          drawCircle(Color.White, radius = 5f, center = Offset(rCx, rCy))
          if (selectedKey == InformationSettingKey.GUNSHOT_ALERTS && data.gunshotAlerts) {
            val gPt = Offset(rCx + rSize * 0.24f, rCy - rSize * 0.20f)
            drawCircle(Color(0xFFFF422E), radius = 14f, center = gPt, style = Stroke(2.2f))
            drawCircle(Color(0xAAFF7A26), radius = 24f, center = gPt, style = Stroke(1.6f))
            drawCircle(Color(0xFFFF3824), radius = 4.5f, center = gPt)
          } else if (selectedKey == InformationSettingKey.ITEM_FINDER && data.itemFinder != "Always Off") {
            drawCircle(Color(0xFFFFC107), radius = 4.5f, center = Offset(rCx - rSize * 0.22f, rCy - rSize * 0.18f))
            drawCircle(Color(0xFF39E5B6), radius = 4.5f, center = Offset(rCx + rSize * 0.18f, rCy + rSize * 0.22f))
            drawCircle(Color(0xFF38BDF8), radius = 4.5f, center = Offset(rCx + rSize * 0.24f, rCy - rSize * 0.14f))
          }
        }
        else -> {
          drawUserCharacterBackView(hud = hud, cxFrac = 0.44f, footYFrac = 0.96f, charHFrac = 0.60f)
        }
      }
    }

    // Crisp Compose Badge Overlay matching each Information Setting
    when (selectedKey) {
      InformationSettingKey.TEAMMATE_NICKNAME -> {
        if (data.teammateNickname == "Display") {
          Text(
            text = "SQUAD · ARJUN",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF39E5B6),
            modifier =
              Modifier.align(Alignment.TopCenter)
                .padding(top = 18.dp)
                .background(Color(0xAA10151F), RoundedCornerShape(4.dp))
                .padding(horizontal = 7.dp, vertical = 2.dp),
          )
        }
      }
      InformationSettingKey.DISPLAY_SP_NUMBER_FIRST -> {
        Column(
          verticalArrangement = Arrangement.spacedBy(3.dp),
          modifier =
            Modifier.align(Alignment.BottomCenter)
              .padding(bottom = 14.dp)
              .background(Color(0xCC11151E), RoundedCornerShape(4.dp))
              .border(0.8.dp, SettingsGoldAmber, RoundedCornerShape(4.dp))
              .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
          val firstLabel = if (data.displaySpNumberFirst) "SP 120/120" else "HP 200/200"
          val secondLabel = if (data.displaySpNumberFirst) "HP 200/200" else "SP 120/120"
          Text(firstLabel, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = if (data.displaySpNumberFirst) Color(0xFF38BDF8) else Color(0xFF39E5B6))
          Text(secondLabel, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = if (data.displaySpNumberFirst) Color(0xFF39E5B6) else Color(0xFF38BDF8))
        }
      }
      InformationSettingKey.ACCESS_TYPE -> {
        if (data.scoreboardAccessType != "Off") {
          Column(
            modifier =
              Modifier.align(Alignment.Center)
                .background(Color(0xDC111621), RoundedCornerShape(4.dp))
                .border(1.dp, SettingsGoldAmber, RoundedCornerShape(4.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp),
          ) {
            Text(
              text = "SCOREBOARD (${data.scoreboardAccessType.uppercase()})",
              fontSize = 9.5.sp,
              fontWeight = FontWeight.ExtraBold,
              color = SettingsGoldAmber,
            )
            Text("YOU · 4 KILLS · 740 DMG", fontSize = 9.sp, color = Color.White)
            Text("RIVAL · 1 KILL · 180 DMG", fontSize = 9.sp, color = Color(0xFFBFC7D6))
          }
        }
      }
      InformationSettingKey.SMART_MESSAGE_SUGGESTIONS, InformationSettingKey.AUTO_QUICK_MESSAGES -> {
        val enabled =
          if (selectedKey == InformationSettingKey.SMART_MESSAGE_SUGGESTIONS) data.smartMessageSuggestions
          else data.autoQuickMessages
        if (enabled) {
          Box(
            modifier =
              Modifier.align(Alignment.TopEnd)
                .padding(10.dp)
                .background(Color(0xDD151A26), RoundedCornerShape(6.dp))
                .border(1.dp, SettingsGoldAmber, RoundedCornerShape(6.dp))
                .padding(horizontal = 9.dp, vertical = 4.dp),
          ) {
            Text(
              text =
                if (selectedKey == InformationSettingKey.SMART_MESSAGE_SUGGESTIONS) "Enemy ahead!"
                else "AUTO: Low HP · Need Medkit!",
              fontSize = 9.5.sp,
              fontWeight = FontWeight.Bold,
              color = Color.White,
            )
          }
        }
      }
      InformationSettingKey.IN_MATCH_TIPS -> {
        val isClassic = data.inMatchTips == "Classic"
        Box(
          modifier =
            Modifier.align(Alignment.TopCenter)
              .padding(top = 12.dp)
              .background(if (isClassic) Color(0xDD161B26) else Color(0x88101218), RoundedCornerShape(if (isClassic) 6.dp else 2.dp))
              .border(if (isClassic) 1.dp else 0.dp, if (isClassic) SettingsGoldAmber else Color.Transparent, RoundedCornerShape(6.dp))
              .padding(horizontal = if (isClassic) 12.dp else 8.dp, vertical = if (isClassic) 5.dp else 2.dp),
        ) {
          Text(
            text = if (isClassic) "Safe Zone is now shrinking" else "Zone Shrinking",
            fontSize = if (isClassic) 10.sp else 8.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (isClassic) SettingsGoldAmber else Color.White.copy(alpha = 0.88f),
          )
        }
      }
      InformationSettingKey.ELIMINATION_NOTIFICATIONS -> {
        val isClassic = data.eliminationNotifications == "Classic"
        Box(
          modifier =
            Modifier.align(Alignment.TopCenter)
              .padding(top = 12.dp)
              .background(if (isClassic) Color(0xE07A1822) else Color(0x99141821), RoundedCornerShape(3.dp))
              .border(if (isClassic) 1.dp else 0.5.dp, if (isClassic) SettingsGoldAmber else Color(0x44FFFFFF), RoundedCornerShape(3.dp))
              .padding(horizontal = if (isClassic) 12.dp else 7.dp, vertical = if (isClassic) 5.dp else 2.dp),
        ) {
          Text(
            text = if (isClassic) "HEADSHOT YOU [M4A1] ✕ RIVAL" else "YOU ✕ RIVAL",
            fontSize = if (isClassic) 9.5.sp else 8.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
          )
        }
      }
      else -> Unit
    }
  }
}

private fun informationPreviewCaption(
  key: InformationSettingKey,
  data: FreeFireSettingsData,
): String =
  when (key) {
    InformationSettingKey.CROSSHAIR_TYPE ->
      if (data.crosshairType == "New") "Use different crosshair types for different weapons"
      else "Classic unified crosshair across all weapons"
    InformationSettingKey.DAMAGE_INDICATOR ->
      if (data.damageIndicator == "New") "Modern glowing damage pill with headshot & armor tags"
      else "Classic yellow and crimson hit damage numbers"
    InformationSettingKey.HITMARKER ->
      if (data.hitmarkerStyle == "New") "Curved tactical hitmarker arcs around target crosshair"
      else "Classic X-shaped hitmarker flash on target impact"
    InformationSettingKey.SMART_MESSAGE_SUGGESTIONS ->
      "Suggests one-tap tactical quick callouts based on combat context"
    InformationSettingKey.TEAMMATE_NICKNAME ->
      if (data.teammateNickname == "Display") "Display squadmate nicknames on HUD and radar"
      else "Hide teammate nicknames for a cleaner view"
    InformationSettingKey.ENEMY_OUTLINE ->
      if (data.enemyOutline) "Highlights rival fighters with a glowing crimson outline"
      else "Standard enemy visibility without outline highlight"
    InformationSettingKey.DISPLAY_SP_NUMBER_FIRST ->
      if (data.displaySpNumberFirst) "Shows Shield/Armor SP bar and value above HP"
      else "Shows HP bar and number first"
    InformationSettingKey.ACCESS_TYPE ->
      when (data.scoreboardAccessType) {
        "Tap" -> "Tap the HUD scoreboard icon to open/close match stats"
        "Hold" -> "Hold the HUD scoreboard icon to view match stats"
        else -> "In-match scoreboard button is hidden"
      }
    InformationSettingKey.IN_MATCH_TIPS ->
      if (data.inMatchTips == "Classic") "Full styled tactical banners for tips and zone alerts"
      else "Minimal compact text notifications on screen"
    InformationSettingKey.ELIMINATION_NOTIFICATIONS ->
      if (data.eliminationNotifications == "Classic") "Detailed kill feed banner with weapon and headshot icon"
      else "Compact kill notification strip"
    InformationSettingKey.GUNSHOT_ALERTS ->
      if (data.gunshotAlerts) "Shows pulsing directional gunfire rings on the minimap"
      else "Gunshot radar alerts disabled"
    InformationSettingKey.ITEM_FINDER ->
      when (data.itemFinder) {
        "Always On" -> "Always highlight nearby loot & gear markers on radar"
        "Recommended Time" -> "Show loot markers when missing armor, gun, or medkits"
        else -> "Loot markers hidden on minimap"
      }
    InformationSettingKey.AUTO_QUICK_MESSAGES ->
      if (data.autoQuickMessages) "Automatically sends tactical callouts on low HP, zone, or KO"
      else "Automatic tactical quick messages disabled"
  }

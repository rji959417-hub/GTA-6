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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.state.HudSnapshot
import com.example.ui.theme.TacticalCondensedFontFamily

internal enum class ControlsSettingKey {
  AIM_PRECISION,
  LEFT_FIRE_BUTTON,
  HOLD_FIRE_TO_SCOPE,
  DRAG_HEADSHOT,
  QUICK_WEAPON_SWITCH,
  QUICK_RELOAD,
  RELOAD_PROGRESS_CROSSHAIR,
  FREE_CAMERA,
  AUTO_SWITCH_GUN,
  HUD_TIPS,
  SKILL_COOLDOWN,
  THROWABLE_SLOT,
  LEFT_WHEEL,
  RUN_MODE,
  GYROSCOPE,
  VEHICLE_CONTROLS,
}

@Composable
internal fun ControlsPreviewPane(
  selectedKey: ControlsSettingKey,
  data: FreeFireSettingsData,
  hud: HudSnapshot,
  onResetControls: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    verticalArrangement = Arrangement.SpaceBetween,
    modifier = modifier.fillMaxHeight(),
  ) {
    // Top Visual Preview + Caption Card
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
        Canvas(modifier = Modifier.fillMaxSize()) {
          when (selectedKey) {
            ControlsSettingKey.RUN_MODE, ControlsSettingKey.LEFT_WHEEL -> {
              drawGrassRunFieldBackdrop()
              drawUserCharacterBackView(hud = hud, cxFrac = 0.45f, footYFrac = 0.94f, charHFrac = 0.56f)
              drawPreviewHpBar(hpText = "HP 200/200")
            }
            else -> {
              drawTrainingTarmacBackdrop()
              // Sniper training rain streaks matching Free Fire preview screenshots
              drawPreviewRainStreaks()
              // Yellow target dummy downrange
              drawTargetDummyDownrange()
              // Player's own character from back view + slung rifle silhouette
              val charCx = if (selectedKey == ControlsSettingKey.HOLD_FIRE_TO_SCOPE) 0.27f else 0.34f
              drawUserCharacterBackView(hud = hud, cxFrac = charCx, footYFrac = 0.97f, charHFrac = 0.62f)
              drawSlungSniperSilhouette(cxFrac = charCx)
              drawPreviewHpBar(hpText = if (selectedKey == ControlsSettingKey.HOLD_FIRE_TO_SCOPE) "HP 128/200" else "HP 200/200")
            }
          }
          drawContextualControlOverlay(selectedKey = selectedKey, data = data)
        }

        // Top-right sniper ammo & weapon box overlay matching Screenshots 1 & 2
        if (selectedKey != ControlsSettingKey.RUN_MODE && selectedKey != ControlsSettingKey.LEFT_WHEEL && selectedKey != ControlsSettingKey.VEHICLE_CONTROLS) {
          PreviewTopRightWeaponBox(
            ammoText =
              if (selectedKey == ControlsSettingKey.RELOAD_PROGRESS_CROSSHAIR || selectedKey == ControlsSettingKey.QUICK_RELOAD) "0/12"
              else "12/12",
            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
          )
        }

        // Yellow/Gold contextual label overlay matching exact screenshot copy
        when (selectedKey) {
          ControlsSettingKey.HOLD_FIRE_TO_SCOPE -> {
            if (data.holdFireToScopeSniper) {
              Text(
                text = "HOLD the Fire button to scope in",
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = SettingsGoldAmber,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 18.dp, top = 14.dp),
              )
            }
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.align(Alignment.CenterEnd)
                  .padding(end = 6.dp, bottom = 14.dp)
                  .size(28.dp)
                  .clip(CircleShape)
                  .background(Color(0x6612151C))
                  .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape),
            ) {
              Icon(
                imageVector = Icons.Filled.CenterFocusStrong,
                contentDescription = "Scope preview",
                tint = Color.White,
                modifier = Modifier.size(16.dp),
              )
            }
          }
          ControlsSettingKey.RUN_MODE -> {
            Text(
              text =
                when (data.runMode) {
                  "Tap" -> "Tap to sprint"
                  "Drag" -> "Drag to sprint"
                  else -> "Tap or drag"
                },
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = 10.5.sp,
              color = SettingsGoldAmber,
              modifier = Modifier.align(Alignment.Center).padding(start = 10.dp, bottom = 2.dp),
            )
          }
          ControlsSettingKey.FREE_CAMERA -> {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.align(Alignment.CenterEnd)
                  .padding(end = 16.dp, bottom = 22.dp)
                  .size(26.dp)
                  .clip(CircleShape)
                  .background(Color(0xAA151922))
                  .border(1.4.dp, if (data.freeCameraButton) SettingsHudYellow else Color(0x55FFFFFF), CircleShape),
            ) {
              Icon(
                imageVector = Icons.Filled.Visibility,
                contentDescription = "Free Camera",
                tint = if (data.freeCameraButton) SettingsHudYellow else Color.White.copy(alpha = 0.6f),
                modifier = Modifier.size(15.dp),
              )
            }
          }
          else -> Unit
        }
      }

      // Bottom Caption Box
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .background(Color(0xFF10131B))
            .padding(horizontal = 8.dp, vertical = 7.dp),
      ) {
        Text(
          text = previewCaptionFor(selectedKey, data),
          fontSize = 10.sp,
          lineHeight = 13.sp,
          color = Color(0xFFEDF1F7),
        )
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    // Bottom-Left Reset Button ('↻' circular arrow inside dark square matching all 4 screenshots)
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(30.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(Color(0xCC181B24))
          .border(0.8.dp, Color(0x55FFFFFF), RoundedCornerShape(2.dp))
          .clickable(onClick = onResetControls)
          .testTag("controls_reset_button"),
    ) {
      Icon(
        imageVector = Icons.Filled.Refresh,
        contentDescription = "Reset Controls to Default",
        tint = Color(0xFFF3F6FA),
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun PreviewTopRightWeaponBox(ammoText: String, modifier: Modifier = Modifier) {
  Column(
    horizontalAlignment = Alignment.End,
    verticalArrangement = Arrangement.spacedBy(2.dp),
    modifier = modifier.width(96.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier =
        Modifier.fillMaxWidth()
          .background(Color(0x88161A22), RoundedCornerShape(2.dp))
          .border(0.6.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(2.dp))
          .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
      Text(
        text = ammoText,
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        color = Color(0xFFF3F6FA),
      )
      // Tiny sniper silhouette bar
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.width(24.dp).height(3.dp).background(Color(0xFFE7ECF4)))
        Box(modifier = Modifier.width(12.dp).height(1.5.dp).background(Color(0xFFE7ECF4)))
      }
    }
    Row(
      horizontalArrangement = Arrangement.spacedBy(2.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      listOf("70", "70", "∞").forEach { txt ->
        Box(
          contentAlignment = Alignment.BottomStart,
          modifier =
            Modifier.weight(1f)
              .height(20.dp)
              .background(Color(0x66171B23))
              .border(0.5.dp, Color.White.copy(alpha = 0.32f))
              .padding(horizontal = 3.dp, vertical = 1.dp),
        ) {
          Text(
            text = txt,
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFE7ECF4),
          )
        }
      }
    }
  }
}

private fun DrawScope.drawPreviewRainStreaks() {
  val w = size.width
  val h = size.height
  val streakColor = Color.White.copy(alpha = 0.22f)
  for (i in 0..18) {
    val x = w * ((i * 0.137f) % 0.98f)
    val y = h * ((i * 0.193f) % 0.65f)
    drawLine(
      color = streakColor,
      start = Offset(x, y),
      end = Offset(x - 6f, y + h * 0.08f),
      strokeWidth = 1.1f,
      cap = StrokeCap.Round,
    )
  }
}

private fun DrawScope.drawTargetDummyDownrange() {
  val w = size.width
  val h = size.height
  val tx = w * 0.54f
  val footY = h * 0.56f
  val dh = h * 0.12f
  drawCircle(color = Color(0xFFF3C623), radius = dh * 0.16f, center = Offset(tx, footY - dh * 0.84f))
  drawRect(
    color = Color(0xFFE6B41C),
    topLeft = Offset(tx - dh * 0.14f, footY - dh * 0.66f),
    size = Size(dh * 0.28f, dh * 0.42f),
  )
  drawRect(
    color = Color(0xFFD5A016),
    topLeft = Offset(tx - dh * 0.12f, footY - dh * 0.24f),
    size = Size(dh * 0.10f, dh * 0.24f),
  )
  drawRect(
    color = Color(0xFFD5A016),
    topLeft = Offset(tx + dh * 0.02f, footY - dh * 0.24f),
    size = Size(dh * 0.10f, dh * 0.24f),
  )
}

private fun DrawScope.drawSlungSniperSilhouette(cxFrac: Float) {
  val w = size.width
  val h = size.height
  val cx = w * cxFrac
  drawLine(
    color = Color(0xFF1F232C),
    start = Offset(cx - w * 0.03f, h * 0.44f),
    end = Offset(cx + w * 0.055f, h * 0.69f),
    strokeWidth = 4.2f,
    cap = StrokeCap.Round,
  )
}

private fun DrawScope.drawPreviewHpBar(hpText: String) {
  val w = size.width
  val h = size.height
  val barW = w * 0.26f
  val barX = w * 0.16f
  drawRect(Color(0xFF2B2E36), topLeft = Offset(barX, h * 0.945f), size = Size(barW, 3.dp.toPx()))
  val fill = if (hpText.contains("128")) 0.64f else 1.0f
  drawRect(Color(0xFFF1F4F8), topLeft = Offset(barX, h * 0.945f), size = Size(barW * fill, 3.dp.toPx()))
}

private fun DrawScope.drawGrassRunFieldBackdrop() {
  val w = size.width
  val h = size.height
  val horizonY = h * 0.24f

  // Soft overcast sky
  drawRect(
    brush = Brush.verticalGradient(listOf(Color(0xFF839BB0), Color(0xFFBAC8D4))),
    size = Size(w, horizonY),
  )
  // Distant hills & buildings
  drawRect(Color(0xFF515E6B), topLeft = Offset(w * 0.34f, horizonY - h * 0.09f), size = Size(w * 0.11f, h * 0.09f))
  drawRect(Color(0xFF626A72), topLeft = Offset(w * 0.65f, horizonY - h * 0.05f), size = Size(w * 0.09f, h * 0.05f))

  // Lush battle-royale grass field
  drawRect(
    brush = Brush.verticalGradient(listOf(Color(0xFF4F6434), Color(0xFF45592D), Color(0xFF3A4B25))),
    topLeft = Offset(0f, horizonY),
    size = Size(w, h - horizonY),
  )

  // Left wire fence
  val fenceY = h * 0.30f
  drawLine(Color(0xFF2F343A), Offset(0f, fenceY), Offset(w * 0.26f, fenceY - h * 0.06f), strokeWidth = 1.5f)
  drawLine(Color(0xFF2F343A), Offset(0f, fenceY + 12f), Offset(w * 0.26f, fenceY + 6f), strokeWidth = 1.2f)

  // Green broadleaf trees on horizon
  listOf(0.18f, 0.29f, 0.56f, 0.72f).forEachIndexed { idx, xf ->
    val tx = w * xf
    val ty = horizonY - h * (0.04f + (idx % 2) * 0.03f)
    drawCircle(Color(0xFF3E5E24), radius = w * 0.085f, center = Offset(tx, ty))
    drawCircle(Color(0xFF4F7330), radius = w * 0.06f, center = Offset(tx - 5f, ty - 4f))
  }
}

private fun DrawScope.drawContextualControlOverlay(
  selectedKey: ControlsSettingKey,
  data: FreeFireSettingsData,
) {
  val w = size.width
  val h = size.height

  when (selectedKey) {
    ControlsSettingKey.HOLD_FIRE_TO_SCOPE -> {
      val c = Offset(w * 0.875f, h * 0.695f)
      val r = h * 0.095f
      drawCircle(Color(0x77161B23), radius = r, center = c)
      drawCircle(Color.White.copy(alpha = 0.75f), radius = r, center = c, style = Stroke(1.3f))
      if (data.holdFireToScopeSniper) {
        drawCircle(SettingsHudYellow, radius = r * 1.18f, center = c, style = Stroke(2.2f))
      }
      // Bullet icon inside circle
      drawLine(Color.White, Offset(c.x - 5f, c.y + 4f), Offset(c.x + 5f, c.y - 4f), strokeWidth = 3.2f, cap = StrokeCap.Round)
    }
    ControlsSettingKey.DRAG_HEADSHOT -> {
      val fireC = Offset(w * 0.855f, h * 0.715f)
      val fireR = h * 0.095f
      drawCircle(Color(0x88161B23), radius = fireR, center = fireC)
      drawCircle(
        if (data.dragHeadshotEnabled) Color(0xFFFF3B30) else Color.White.copy(alpha = 0.65f),
        radius = fireR * 1.18f,
        center = fireC,
        style = Stroke(2.2f),
      )
      // Upward drag arrow above fire button + target head indicator
      if (data.dragHeadshotEnabled) {
        val arrowStart = Offset(fireC.x, fireC.y - fireR * 1.35f)
        val arrowEnd = Offset(fireC.x, fireC.y - fireR * 3.10f)
        drawLine(SettingsHudYellow, arrowStart, arrowEnd, strokeWidth = 2.6f, cap = StrokeCap.Round)
        drawLine(SettingsHudYellow, arrowEnd, Offset(arrowEnd.x - 7f, arrowEnd.y + 8f), strokeWidth = 2.4f, cap = StrokeCap.Round)
        drawLine(SettingsHudYellow, arrowEnd, Offset(arrowEnd.x + 7f, arrowEnd.y + 8f), strokeWidth = 2.4f, cap = StrokeCap.Round)
        drawCircle(Color(0xFFFF3B30), radius = h * 0.042f, center = Offset(w * 0.62f, h * 0.36f), style = Stroke(2.2f))
      }
    }
    ControlsSettingKey.RELOAD_PROGRESS_CROSSHAIR -> {
      val tc = Offset(w * 0.54f, h * 0.48f)
      val r = h * 0.065f
      drawCircle(Color.White.copy(alpha = 0.65f), radius = r * 0.55f, center = tc, style = Stroke(1.2f))
      if (data.reloadProgressCrosshair) {
        drawArc(
          color = SettingsHudYellow,
          startAngle = -90f,
          sweepAngle = 245f,
          useCenter = false,
          topLeft = Offset(tc.x - r, tc.y - r),
          size = Size(r * 2f, r * 2f),
          style = Stroke(width = 3.0f, cap = StrokeCap.Round),
        )
      }
      val fireC = Offset(w * 0.875f, h * 0.695f)
      val fireR = h * 0.095f
      drawCircle(Color(0x77161B23), radius = fireR, center = fireC)
      drawCircle(Color.White.copy(alpha = 0.75f), radius = fireR, center = fireC, style = Stroke(1.3f))
    }
    ControlsSettingKey.RUN_MODE, ControlsSettingKey.LEFT_WHEEL -> {
      val joyC = Offset(w * 0.21f, h * 0.71f)
      val joyR = h * 0.14f
      val accent = SettingsHudYellow
      drawCircle(Color(0x441B2028), radius = joyR, center = joyC)
      drawCircle(accent.copy(alpha = 0.78f), radius = joyR, center = joyC, style = Stroke(1.8f))
      drawCircle(Color.White.copy(alpha = 0.78f), radius = joyR * 0.34f, center = Offset(joyC.x, joyC.y - joyR * 0.72f))

      val runC = Offset(w * 0.30f, h * 0.36f)
      val runR = h * 0.062f
      drawCircle(Color(0x66181C24), radius = runR, center = runC)
      drawCircle(accent, radius = runR * 1.18f, center = runC, style = Stroke(2.0f))

      if (data.runMode != "Tap") {
        // Upward drag arc from joystick toward sprint icon matching Screenshot 4
        val arcPath =
          Path().apply {
            moveTo(joyC.x, joyC.y - joyR * 0.78f)
            quadraticTo(joyC.x + w * 0.03f, h * 0.45f, runC.x - runR * 0.3f, runC.y + runR * 0.5f)
          }
        drawPath(arcPath, color = accent, style = Stroke(width = 2.0f, cap = StrokeCap.Round))
      }
    }
    ControlsSettingKey.LEFT_FIRE_BUTTON -> {
      val lc = Offset(w * 0.16f, h * 0.44f)
      val r = h * 0.08f
      drawCircle(Color(0x88161B23), radius = r, center = lc)
      drawCircle(SettingsHudYellow, radius = r * 1.15f, center = lc, style = Stroke(2.0f))
    }
    ControlsSettingKey.THROWABLE_SLOT -> {
      val c1 = Offset(w * 0.78f, h * 0.74f)
      drawRoundRect(
        color = Color(0x88161B23),
        topLeft = Offset(c1.x - 16f, c1.y - 16f),
        size = Size(32f, 32f),
        cornerRadius = CornerRadius(6f, 6f),
      )
      drawRoundRect(
        color = SettingsHudYellow,
        topLeft = Offset(c1.x - 16f, c1.y - 16f),
        size = Size(32f, 32f),
        cornerRadius = CornerRadius(6f, 6f),
        style = Stroke(1.6f),
      )
      if (data.throwableSlotMode == "Double Slot") {
        val c2 = Offset(w * 0.62f, h * 0.74f)
        drawRoundRect(
          color = Color(0x88161B23),
          topLeft = Offset(c2.x - 16f, c2.y - 16f),
          size = Size(32f, 32f),
          cornerRadius = CornerRadius(6f, 6f),
        )
        drawRoundRect(
          color = SettingsHudYellow,
          topLeft = Offset(c2.x - 16f, c2.y - 16f),
          size = Size(32f, 32f),
          cornerRadius = CornerRadius(6f, 6f),
          style = Stroke(1.6f),
        )
      }
    }
    ControlsSettingKey.QUICK_WEAPON_SWITCH, ControlsSettingKey.QUICK_RELOAD -> {
      val bc = Offset(w * 0.72f, h * 0.72f)
      val r = h * 0.08f
      drawCircle(Color(0x88161B23), radius = r, center = bc)
      drawCircle(SettingsHudYellow, radius = r * 1.15f, center = bc, style = Stroke(1.9f))
    }
    else -> {
      val fireC = Offset(w * 0.875f, h * 0.695f)
      val fireR = h * 0.095f
      drawCircle(Color(0x77161B23), radius = fireR, center = fireC)
      drawCircle(Color.White.copy(alpha = 0.75f), radius = fireR, center = fireC, style = Stroke(1.3f))
    }
  }
}

private fun previewCaptionFor(key: ControlsSettingKey, data: FreeFireSettingsData): AnnotatedString =
  buildAnnotatedString {
    val gold = SpanStyle(color = SettingsGoldAmber, fontWeight = FontWeight.Bold)
    when (key) {
      ControlsSettingKey.HOLD_FIRE_TO_SCOPE -> {
        if (data.holdFireToScopeSniper) {
          append("Snipe Mode changed to: ")
          withStyle(gold) { append("HOLD") }
          append(" to scope in and ")
          withStyle(gold) { append("RELEASE") }
          append(" to shoot")
        } else {
          append("Snipe Mode changed to: ")
          withStyle(gold) { append("TAP") }
          append(" the Fire button to shoot")
        }
      }
      ControlsSettingKey.DRAG_HEADSHOT -> {
        if (data.dragHeadshotEnabled) {
          append("Drag Headshot ")
          withStyle(gold) { append("ON") }
          append(": Hold & drag Fire button upward to snap chest aim onto enemy HEAD")
        } else {
          append("Drag Headshot ")
          withStyle(gold) { append("OFF") }
          append(": Fire button drag moves aim manually without head-snap lift")
        }
      }
      ControlsSettingKey.RELOAD_PROGRESS_CROSSHAIR -> {
        append(
          if (data.reloadProgressCrosshair) "Show current reload progress on crosshairs"
          else "Hide circular reload progress ring on crosshairs"
        )
      }
      ControlsSettingKey.RUN_MODE -> {
        when (data.runMode) {
          "Tap" -> {
            withStyle(gold) { append("TAP the sprint button") }
            append(" to start sprinting")
          }
          "Drag" -> {
            withStyle(gold) { append("DRAG the left joystick") }
            append(" up to the target range to sprint")
          }
          else -> {
            withStyle(gold) { append("TAP the button/DRAG to the target range") }
            append(" to sprint")
          }
        }
      }
      ControlsSettingKey.AIM_PRECISION -> {
        append("Aim Precision set to ")
        withStyle(gold) { append(data.aimPrecision) }
        append(
          when (data.aimPrecision) {
            "Precise on Scope" -> ": Aim assist active at hipfire, manual aim while scoped"
            "Full Control" -> ": Full manual aiming without automatic target snap"
            else -> ": Balanced aim assist on hipfire and scoped targets"
          }
        )
      }
      ControlsSettingKey.LEFT_FIRE_BUTTON -> {
        append("Left Fire Button: ")
        withStyle(gold) { append(data.leftFireButton) }
      }
      ControlsSettingKey.QUICK_WEAPON_SWITCH -> {
        append(
          if (data.quickWeaponSwitchButton) "Show Quick Weapon Switch HUD button to swap guns faster"
          else "Hide Quick Weapon Switch HUD button"
        )
      }
      ControlsSettingKey.QUICK_RELOAD -> {
        append(
          if (data.quickReloadButton) "Show Quick Reload button on HUD for instant clip reload"
          else "Hide Quick Reload button from HUD"
        )
      }
      ControlsSettingKey.FREE_CAMERA -> {
        append(
          if (data.freeCameraButton) "Drag the Eye button to look around without turning character"
          else "Hide Free Camera Eye button on HUD"
        )
      }
      ControlsSettingKey.AUTO_SWITCH_GUN -> {
        append(
          if (data.autoSwitchGun) "Automatically switch to another loaded gun when magazine empties"
          else "Keep current weapon equipped when magazine empties"
        )
      }
      ControlsSettingKey.HUD_TIPS -> {
        append(
          if (data.hudTips) "Show contextual combat & pickup tips on HUD"
          else "Hide non-essential HUD tip banners during combat"
        )
      }
      ControlsSettingKey.SKILL_COOLDOWN -> {
        append(
          if (data.skillCooldownHud) "Display character active & passive skill cooldown badges"
          else "Hide skill cooldown badges on HUD"
        )
      }
      ControlsSettingKey.THROWABLE_SLOT -> {
        append("Throwable Slot set to ")
        withStyle(gold) { append(data.throwableSlotMode) }
        append(
          if (data.throwableSlotMode == "Double Slot") " (Separate Gloo Wall & Frag Grenade buttons)"
          else " (Combined Gloo Wall & Grenade slot)"
        )
      }
      ControlsSettingKey.LEFT_WHEEL -> {
        append("Left Movement Wheel: ")
        withStyle(gold) { append(data.leftWheelSetting) }
        append(
          if (data.leftWheelSetting == "Dynamic") " (Joystick re-centers where thumb touches)"
          else " (Joystick stays locked at fixed pad center)"
        )
      }
      ControlsSettingKey.GYROSCOPE -> {
        append("Gyroscope set to ")
        withStyle(gold) { append(data.gyroscopeMode) }
        append(
          when (data.gyroscopeMode) {
            "Always On" -> ": Tilt phone left/right/up/down anytime to turn & aim like PUBG"
            "Scope On" -> ": Tilt phone to aim only while ADS Scope is open"
            else -> ": In-match gyroscope camera rotation disabled"
          }
        )
      }
      ControlsSettingKey.VEHICLE_CONTROLS -> {
        append("Vehicle Controls set to ")
        withStyle(gold) { append(data.vehicleControlMode) }
        append(
          if (data.vehicleControlMode == "One-handed") " (Single All-Directions steering stick)"
          else " (Left/Right steering + Forward/Reverse pedals)"
        )
      }
    }
  }

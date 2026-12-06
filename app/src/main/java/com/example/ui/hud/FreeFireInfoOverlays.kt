package com.example.ui.hud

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.state.FloatingDamagePopup
import com.example.game.state.ScoreboardRow
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GoldenHour
import com.example.ui.theme.PalmMint
import com.example.ui.theme.SunsetCoral
import com.example.ui.theme.TacticalCondensedFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.ViceSurface
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
internal fun KillFeedNotificationBanner(
  text: String,
  isHeadshot: Boolean,
  style: String,
) {
  val isClassic = style == "Classic"
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
    modifier =
      Modifier.clip(RoundedCornerShape(if (isClassic) 4.dp else 2.dp))
        .background(
          if (isClassic) {
            if (isHeadshot) Color(0xDF7A1822) else Color(0xDF19202D)
          } else {
            Color(0x9912161E)
          }
        )
        .border(
          width = if (isClassic) 1.dp else 0.5.dp,
          color =
            if (isClassic) {
              if (isHeadshot) SettingsGoldAmber else ElectricCyan.copy(alpha = 0.7f)
            } else {
              Color.White.copy(alpha = 0.25f)
            },
          shape = RoundedCornerShape(if (isClassic) 4.dp else 2.dp),
        )
        .padding(
          horizontal = if (isClassic) 12.dp else 8.dp,
          vertical = if (isClassic) 4.dp else 2.dp,
        )
        .testTag("kill_feed_notification"),
  ) {
    if (isClassic) {
      Icon(
        imageVector = Icons.Filled.MilitaryTech,
        contentDescription = "Elimination",
        tint = if (isHeadshot) SettingsGoldAmber else SunsetCoral,
        modifier = Modifier.size(13.dp),
      )
    }
    Text(
      text = text,
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = if (isClassic) FontWeight.ExtraBold else FontWeight.SemiBold,
      fontSize = if (isClassic) 10.5.sp else 9.sp,
      color = TextPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
internal fun SmartQuickMessageSuggestionChip(
  hintText: String,
  compact: Boolean,
  onSend: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    modifier =
      modifier
        .clip(RoundedCornerShape(14.dp))
        .background(ViceSurface.copy(alpha = 0.84f))
        .border(0.9.dp, SettingsGoldAmber.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
        .clickable(onClick = onSend)
        .padding(horizontal = if (compact) 7.dp else 10.dp, vertical = if (compact) 3.dp else 4.dp)
        .testTag("smart_message_suggestion_chip"),
  ) {
    Icon(
      imageVector = Icons.AutoMirrored.Filled.Chat,
      contentDescription = "Smart Quick Message",
      tint = SettingsGoldAmber,
      modifier = Modifier.size(if (compact) 11.dp else 13.dp),
    )
    Text(
      text = hintText,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compact) 8.5.sp else 10.sp, fontWeight = FontWeight.Bold),
      color = TextPrimary,
      maxLines = 1,
    )
  }
}

@Composable
internal fun MatchScoreboardOverlay(
  rows: List<ScoreboardRow>,
  accessType: String,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .width(290.dp)
        .clip(RoundedCornerShape(6.dp))
        .background(Color(0xE810141E))
        .border(1.2.dp, SettingsGoldAmber.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
        .padding(10.dp)
        .testTag("match_scoreboard_overlay"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(
          imageVector = Icons.Filled.Leaderboard,
          contentDescription = "Scoreboard",
          tint = SettingsGoldAmber,
          modifier = Modifier.size(14.dp),
        )
        Text(
          text = "MATCH SCOREBOARD",
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = FontWeight.ExtraBold,
          fontSize = 12.sp,
          letterSpacing = 0.6.sp,
          color = SettingsGoldAmber,
        )
      }
      if (accessType == "Tap") {
        Icon(
          imageVector = Icons.Filled.Close,
          contentDescription = "Close Scoreboard",
          tint = TextPrimary,
          modifier =
            Modifier.size(16.dp)
              .clickable(onClick = onClose)
              .testTag("scoreboard_close_button"),
        )
      }
    }

    Spacer(modifier = Modifier.height(6.dp))
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .background(Color(0x55242B3B))
          .padding(horizontal = 6.dp, vertical = 3.dp),
    ) {
      Text("PLAYER", fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB4BDCE), modifier = Modifier.weight(1.6f))
      Text("KO", fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB4BDCE), modifier = Modifier.weight(0.5f))
      Text("DMG", fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB4BDCE), modifier = Modifier.weight(0.7f))
      Text("STATE", fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB4BDCE), modifier = Modifier.weight(0.8f))
    }

    rows.forEach { row ->
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth()
            .background(
              when {
                row.isLocalPlayer -> Color(0x44FFB800)
                row.isSquad -> Color(0x2839E5B6)
                else -> Color.Transparent
              }
            )
            .padding(horizontal = 6.dp, vertical = 4.dp),
      ) {
        Text(
          text = row.name,
          fontSize = 9.5.sp,
          fontWeight = if (row.isLocalPlayer) FontWeight.ExtraBold else FontWeight.SemiBold,
          color = if (row.isLocalPlayer) GoldenHour else if (row.isSquad) PalmMint else TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1.6f),
        )
        Text("${row.kills}", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = TextPrimary, modifier = Modifier.weight(0.5f))
        Text("${row.damage}", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = ElectricCyan, modifier = Modifier.weight(0.7f))
        Text(
          text = if (row.isAlive) "ALIVE" else "KO'D",
          fontSize = 8.5.sp,
          fontWeight = FontWeight.Bold,
          color = if (row.isAlive) PalmMint else SunsetCoral,
          modifier = Modifier.weight(0.8f),
        )
      }
    }
  }
}

@Composable
internal fun KillCrestEliminationBanner(
  killCount: Int,
  isHeadshot: Boolean,
  targetName: String?,
  remainingSec: Float,
  durationSec: Float,
  modifier: Modifier = Modifier,
) {
  val safeDur = durationSec.coerceAtLeast(0.2f)
  val elapsed = (safeDur - remainingSec).coerceIn(0f, safeDur)
  val scale =
    when {
      elapsed < 0.14f -> 0.56f + (elapsed / 0.14f) * 0.66f
      elapsed < 0.28f -> 1.22f - ((elapsed - 0.14f) / 0.14f) * 0.22f
      else -> 1.0f
    }
  val fadeOutAlpha = (remainingSec / 0.30f).coerceIn(0f, 1f)
  val flashNorm = (1f - elapsed / 0.42f).coerceIn(0f, 1f)

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier =
      modifier
        .scale(scale)
        .alpha(fadeOutAlpha)
        .testTag("kill_crest_animation"),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.size(width = 148.dp, height = 74.dp),
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.46f

        // Radiating golden-crimson burst behind crest on impact
        if (flashNorm > 0.02f) {
          drawCircle(
            brush =
              Brush.radialGradient(
                0f to (if (isHeadshot) Color(0xCCFF2D2D) else Color(0xCCFFB833)).copy(alpha = flashNorm * 0.72f),
                0.55f to Color(0x55FF8822).copy(alpha = flashNorm * 0.45f),
                1f to Color.Transparent,
              ),
            radius = size.width * (0.36f + (1f - flashNorm) * 0.18f),
            center = Offset(cx, cy),
          )
          val rayCount = 8
          for (i in 0 until rayCount) {
            val ang = (i.toFloat() / rayCount) * Math.PI.toFloat() * 2f + elapsed * 1.4f
            val rIn = size.height * 0.18f
            val rOut = size.height * (0.48f + (1f - flashNorm) * 0.22f)
            drawLine(
              color = Color(0xFFFFE07A).copy(alpha = flashNorm * 0.75f),
              start = Offset(cx + cos(ang) * rIn, cy + sin(ang) * rIn),
              end = Offset(cx + cos(ang) * rOut, cy + sin(ang) * rOut),
              strokeWidth = 2.2.dp.toPx(),
              cap = StrokeCap.Round,
            )
          }
        }

        // Outer metallic gold winged V-chevron shield
        val wingPath =
          Path().apply {
            moveTo(cx - size.width * 0.44f, cy - size.height * 0.26f)
            lineTo(cx - size.width * 0.16f, cy - size.height * 0.12f)
            lineTo(cx, cy + size.height * 0.42f)
            lineTo(cx + size.width * 0.16f, cy - size.height * 0.12f)
            lineTo(cx + size.width * 0.44f, cy - size.height * 0.26f)
            lineTo(cx + size.width * 0.28f, cy + size.height * 0.06f)
            lineTo(cx + size.width * 0.11f, cy + size.height * 0.18f)
            lineTo(cx, cy + size.height * 0.50f)
            lineTo(cx - size.width * 0.11f, cy + size.height * 0.18f)
            lineTo(cx - size.width * 0.28f, cy + size.height * 0.06f)
            close()
          }
        drawPath(
          path = wingPath,
          brush =
            Brush.verticalGradient(
              0f to Color(0xFFFFE57F),
              0.48f to Color(0xFFE0961A),
              1f to Color(0xFF7D4508),
            ),
        )
        drawPath(
          path = wingPath,
          color = Color(0xFFFFF2B2),
          style = Stroke(width = 1.4.dp.toPx()),
        )

        // Crimson inner chevron blades
        val innerAccent =
          Path().apply {
            moveTo(cx - size.width * 0.34f, cy - size.height * 0.16f)
            lineTo(cx - size.width * 0.14f, cy - size.height * 0.05f)
            lineTo(cx, cy + size.height * 0.28f)
            lineTo(cx + size.width * 0.14f, cy - size.height * 0.05f)
            lineTo(cx + size.width * 0.34f, cy - size.height * 0.16f)
            lineTo(cx + size.width * 0.20f, cy + size.height * 0.03f)
            lineTo(cx, cy + size.height * 0.37f)
            lineTo(cx - size.width * 0.20f, cy + size.height * 0.03f)
            close()
          }
        drawPath(
          path = innerAccent,
          color = if (isHeadshot) Color(0xFFD91C24) else Color(0xFFB3321E),
        )

        // Central obsidian & gold skull medallion
        val medR = size.height * 0.30f
        drawCircle(color = Color(0xFF1A1416), radius = medR, center = Offset(cx, cy - 2.dp.toPx()))
        drawCircle(
          color = if (isHeadshot) Color(0xFFFF4238) else Color(0xFFFFCA45),
          radius = medR,
          center = Offset(cx, cy - 2.dp.toPx()),
          style = Stroke(width = 2.2.dp.toPx()),
        )

        // Glowing skull silhouette inside medallion
        val skullCenterY = cy - 4.dp.toPx()
        val skullW = medR * 0.62f
        val skullH = medR * 0.54f
        drawOval(
          color = if (isHeadshot) Color(0xFFFF4B42) else Color(0xFFF6E7C8),
          topLeft = Offset(cx - skullW, skullCenterY - skullH),
          size = Size(skullW * 2f, skullH * 1.8f),
        )
        // Jaw
        drawRect(
          color = if (isHeadshot) Color(0xFFFF4B42) else Color(0xFFF6E7C8),
          topLeft = Offset(cx - skullW * 0.56f, skullCenterY + skullH * 0.45f),
          size = Size(skullW * 1.12f, skullH * 0.55f),
        )
        // Dark eye sockets & nasal notch
        val eyeR = medR * 0.16f
        drawCircle(color = Color(0xFF1A1416), radius = eyeR, center = Offset(cx - skullW * 0.36f, skullCenterY))
        drawCircle(color = Color(0xFF1A1416), radius = eyeR, center = Offset(cx + skullW * 0.36f, skullCenterY))
        drawRect(
          color = Color(0xFF1A1416),
          topLeft = Offset(cx - eyeR * 0.45f, skullCenterY + eyeR * 0.85f),
          size = Size(eyeR * 0.90f, eyeR * 1.1f),
        )
      }
    }

    val badgeLabel =
      buildString {
        append(if (isHeadshot) "HEADSHOT • KILL $killCount" else "ELIMINATED • KILL $killCount")
        if (!targetName.isNullOrBlank()) {
          append(" · ")
          append(targetName.take(12))
        }
      }
    Box(
      modifier =
        Modifier.offset(y = (-6).dp)
          .clip(RoundedCornerShape(4.dp))
          .background(if (isHeadshot) Color(0xEB6B1118) else Color(0xEB1B1914))
          .border(1.dp, if (isHeadshot) Color(0xFFFF4D43) else SettingsGoldAmber, RoundedCornerShape(4.dp))
          .padding(horizontal = 10.dp, vertical = 2.dp),
    ) {
      Text(
        text = badgeLabel,
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 10.5.sp,
        color = if (isHeadshot) Color(0xFFFFE6E2) else SettingsGoldAmber,
        maxLines = 1,
      )
    }
  }
}

@Composable
internal fun FloatingDamagePopupsOverlay(
  popups: List<FloatingDamagePopup>,
  damageIndicator: String,
) {
  if (popups.isEmpty()) return
  val density = LocalDensity.current
  val estHalfW = with(density) { 26.dp.toPx() }
  val estHalfH = with(density) { 14.dp.toPx() }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val containerWidthPx = with(density) { maxWidth.toPx() }
    val containerHeightPx = with(density) { maxHeight.toPx() }
    if (containerWidthPx <= 1f || containerHeightPx <= 1f) return@BoxWithConstraints
    popups.forEach { popup ->
      val p = popup.progress.coerceIn(0f, 1f)
      val alpha =
        when {
          p < 0.08f -> (p / 0.08f).coerceIn(0.35f, 1f)
          p > 0.68f -> ((1f - p) / 0.32f).coerceIn(0f, 1f)
          else -> 1f
        }
      val baseBoost = if (popup.isHeadshot) 1.34f else if (damageIndicator == "New") 1.18f else 1.10f
      val popScale =
        when {
          p < 0.16f -> 0.78f + (p / 0.16f) * (baseBoost - 0.78f)
          p < 0.34f -> baseBoost - ((p - 0.16f) / 0.18f) * (baseBoost - 1.0f)
          else -> 1.0f
        }
      val pxX = (popup.screenXNorm * containerWidthPx - estHalfW).roundToInt()
      val pxY = (popup.screenYNorm * containerHeightPx - estHalfH).roundToInt()
      val textColor =
        when {
          popup.isHeadshot -> Color(0xFFFF2424)
          popup.armorAbsorbed -> Color(0xFF47E8FF)
          else -> Color.White
        }
      val textSize =
        when {
          popup.isHeadshot && popup.isKillBlow -> 22.sp
          popup.isHeadshot -> 20.sp
          else -> 17.sp
        }
      val label = "${popup.amount}"

      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.offset { IntOffset(pxX, pxY) }
            .scale(popScale)
            .alpha(alpha)
            .testTag("damage_indicator_popup"),
      ) {
        // High-contrast crisp dark outline shadow behind floating damage number
        Text(
          text = label,
          style =
            TextStyle(
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Black,
              fontSize = textSize,
              color = Color(0xFF0A0C12),
              shadow = Shadow(color = Color.Black, offset = Offset(1.5f, 1.5f), blurRadius = 3f),
            ),
          modifier = Modifier.offset(x = 1.dp, y = 1.dp),
        )
        Text(
          text = label,
          style =
            TextStyle(
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Black,
              fontSize = textSize,
              color = textColor,
              shadow =
                Shadow(
                  color = if (popup.isHeadshot) Color(0xAA4A0000) else Color(0xAA000000),
                  offset = Offset(0f, 1.5f),
                  blurRadius = 3.5f,
                ),
            ),
        )
      }
    }
  }
}

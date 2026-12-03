package com.example.ui.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.state.ScoreboardRow
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GoldenHour
import com.example.ui.theme.PalmMint
import com.example.ui.theme.SunsetCoral
import com.example.ui.theme.TacticalCondensedFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.ViceSurface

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

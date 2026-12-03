package com.example.ui.hud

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.state.HudSnapshot
import com.example.ui.theme.TacticalCondensedFontFamily

@Composable
internal fun FreeFireInformationTab(
  data: FreeFireSettingsData,
  hud: HudSnapshot,
  onUpdate: (FreeFireSettingsData) -> Unit,
  onResetInformation: () -> Unit,
) {
  var selectedKey by remember { mutableStateOf(InformationSettingKey.CROSSHAIR_TYPE) }
  val scrollState = rememberScrollState()

  Row(
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxSize().padding(top = 6.dp, bottom = 4.dp),
  ) {
    // LEFT PREVIEW PANE + RESET BUTTON
    InformationPreviewPane(
      selectedKey = selectedKey,
      data = data,
      hud = hud,
      onResetInformation = onResetInformation,
      modifier = Modifier.weight(0.38f),
    )

    // RIGHT SCROLLABLE INFORMATION SETTINGS + BOTTOM SCROLL CHEVRON
    Box(modifier = Modifier.weight(0.62f).fillMaxHeight()) {
      Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(scrollState).padding(bottom = 18.dp),
      ) {
        InfoSectionHeader("VISUAL")
        InfoSegmentedRow(
          title = "Crosshair Type",
          options = listOf("Classic", "New"),
          selected = data.crosshairType,
          highlighted = selectedKey == InformationSettingKey.CROSSHAIR_TYPE,
          onSelect = {
            selectedKey = InformationSettingKey.CROSSHAIR_TYPE
            onUpdate(data.copy(crosshairType = it))
          },
          testTagName = "info_crosshair_type",
        )
        InfoSegmentedRow(
          title = "Damage Indicator",
          options = listOf("Classic", "New"),
          selected = data.damageIndicator,
          highlighted = selectedKey == InformationSettingKey.DAMAGE_INDICATOR,
          onSelect = {
            selectedKey = InformationSettingKey.DAMAGE_INDICATOR
            onUpdate(data.copy(damageIndicator = it))
          },
          testTagName = "info_damage_indicator",
        )
        InfoSegmentedRow(
          title = "Hitmarker",
          options = listOf("Classic", "New"),
          selected = data.hitmarkerStyle,
          highlighted = selectedKey == InformationSettingKey.HITMARKER,
          onSelect = {
            selectedKey = InformationSettingKey.HITMARKER
            onUpdate(data.copy(hitmarkerStyle = it))
          },
          testTagName = "info_hitmarker",
        )
        InfoToggleRow(
          title = "Smart Message Suggestions",
          enabled = data.smartMessageSuggestions,
          highlighted = selectedKey == InformationSettingKey.SMART_MESSAGE_SUGGESTIONS,
          onToggle = {
            selectedKey = InformationSettingKey.SMART_MESSAGE_SUGGESTIONS
            onUpdate(data.copy(smartMessageSuggestions = it))
          },
          testTagName = "info_smart_message_suggestions",
        )
        InfoSegmentedRow(
          title = "Teammate Nickname",
          options = listOf("Hide", "Display"),
          selected = data.teammateNickname,
          highlighted = selectedKey == InformationSettingKey.TEAMMATE_NICKNAME,
          onSelect = {
            selectedKey = InformationSettingKey.TEAMMATE_NICKNAME
            onUpdate(data.copy(teammateNickname = it))
          },
          testTagName = "info_teammate_nickname",
        )
        InfoToggleRow(
          title = "Enemy Outline",
          enabled = data.enemyOutline,
          highlighted = selectedKey == InformationSettingKey.ENEMY_OUTLINE,
          onToggle = {
            selectedKey = InformationSettingKey.ENEMY_OUTLINE
            onUpdate(data.copy(enemyOutline = it))
          },
          testTagName = "info_enemy_outline",
        )
        InfoToggleRow(
          title = "Display SP number first",
          enabled = data.displaySpNumberFirst,
          highlighted = selectedKey == InformationSettingKey.DISPLAY_SP_NUMBER_FIRST,
          onToggle = {
            selectedKey = InformationSettingKey.DISPLAY_SP_NUMBER_FIRST
            onUpdate(data.copy(displaySpNumberFirst = it))
          },
          testTagName = "info_display_sp_first",
        )

        Spacer(modifier = Modifier.height(2.dp))
        InfoSectionHeader("SCOREBOARD")
        InfoSegmentedRow(
          title = "Access Type",
          options = listOf("Off", "Tap", "Hold"),
          selected = data.scoreboardAccessType,
          highlighted = selectedKey == InformationSettingKey.ACCESS_TYPE,
          onSelect = {
            selectedKey = InformationSettingKey.ACCESS_TYPE
            onUpdate(data.copy(scoreboardAccessType = it))
          },
          testTagName = "info_scoreboard_access_type",
        )

        Spacer(modifier = Modifier.height(2.dp))
        InfoSectionHeader("NOTIFICATIONS")
        InfoSegmentedRow(
          title = "In-Match Tips",
          options = listOf("Classic", "Simplified"),
          selected = data.inMatchTips,
          highlighted = selectedKey == InformationSettingKey.IN_MATCH_TIPS,
          onSelect = {
            selectedKey = InformationSettingKey.IN_MATCH_TIPS
            onUpdate(data.copy(inMatchTips = it))
          },
          testTagName = "info_in_match_tips",
        )
        InfoSegmentedRow(
          title = "Elimination Notifications",
          options = listOf("Classic", "Simplified"),
          selected = data.eliminationNotifications,
          highlighted = selectedKey == InformationSettingKey.ELIMINATION_NOTIFICATIONS,
          onSelect = {
            selectedKey = InformationSettingKey.ELIMINATION_NOTIFICATIONS
            onUpdate(data.copy(eliminationNotifications = it))
          },
          testTagName = "info_elimination_notifications",
        )
        InfoToggleRow(
          title = "Gunshot Alerts",
          enabled = data.gunshotAlerts,
          highlighted = selectedKey == InformationSettingKey.GUNSHOT_ALERTS,
          onToggle = {
            selectedKey = InformationSettingKey.GUNSHOT_ALERTS
            onUpdate(data.copy(gunshotAlerts = it))
          },
          testTagName = "info_gunshot_alerts",
        )
        InfoSegmentedRow(
          title = "Item Finder",
          options = listOf("Always On", "Recommended Time", "Always Off"),
          selected = data.itemFinder,
          highlighted = selectedKey == InformationSettingKey.ITEM_FINDER,
          onSelect = {
            selectedKey = InformationSettingKey.ITEM_FINDER
            onUpdate(data.copy(itemFinder = it))
          },
          testTagName = "info_item_finder",
        )
        InfoToggleRow(
          title = "Auto Quick Messages",
          enabled = data.autoQuickMessages,
          highlighted = selectedKey == InformationSettingKey.AUTO_QUICK_MESSAGES,
          onToggle = {
            selectedKey = InformationSettingKey.AUTO_QUICK_MESSAGES
            onUpdate(data.copy(autoQuickMessages = it))
          },
          testTagName = "info_auto_quick_messages",
        )
      }

      if (scrollState.canScrollForward) {
        Box(
          modifier =
            Modifier.align(Alignment.BottomCenter)
              .fillMaxWidth()
              .background(
                Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC11131B)))
              )
              .padding(top = 8.dp, bottom = 1.dp),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.KeyboardArrowDown,
            contentDescription = "Scroll down",
            tint = SettingsGoldAmber,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun InfoSectionHeader(title: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
  ) {
    Box(modifier = Modifier.width(2.5.dp).height(13.dp).background(SettingsGoldAmber))
    Spacer(modifier = Modifier.width(6.dp))
    Text(
      text = title,
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.Bold,
      fontSize = 12.sp,
      letterSpacing = 0.6.sp,
      color = Color(0xFFD6DCE7),
    )
  }
}

@Composable
private fun InfoToggleRow(
  title: String,
  enabled: Boolean,
  highlighted: Boolean,
  onToggle: (Boolean) -> Unit,
  testTagName: String,
) {
  InfoSegmentedRow(
    title = title,
    options = listOf("Off", "On"),
    selected = if (enabled) "On" else "Off",
    highlighted = highlighted,
    onSelect = { onToggle(it == "On") },
    testTagName = testTagName,
  )
}

@Composable
private fun InfoSegmentedRow(
  title: String,
  options: List<String>,
  selected: String,
  highlighted: Boolean,
  onSelect: (String) -> Unit,
  testTagName: String,
) {
  val borderColor = if (highlighted) SettingsGoldAmber else Color(0x22FFFFFF)
  val borderWidth = if (highlighted) 1.4.dp else 0.6.dp
  val segmentedWidth = if (options.size >= 3) 0.56f else 0.42f

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier =
      Modifier.fillMaxWidth()
        .background(Color(0x991C202C), RoundedCornerShape(1.5.dp))
        .border(borderWidth, borderColor, RoundedCornerShape(1.5.dp))
        .padding(horizontal = 10.dp, vertical = 6.dp)
        .testTag(testTagName),
  ) {
    Text(
      text = title,
      fontSize = 11.sp,
      fontWeight = FontWeight.Medium,
      color = Color(0xFFEDF1F7),
      modifier = Modifier.weight(1f - segmentedWidth).padding(end = 8.dp),
    )
    Row(
      modifier =
        Modifier.weight(segmentedWidth)
          .height(26.dp)
          .background(Color(0xFF141720), RoundedCornerShape(1.5.dp))
          .border(0.7.dp, Color(0x55A4ACBC), RoundedCornerShape(1.5.dp)),
    ) {
      options.forEach { option ->
        val isSel = option == selected
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.weight(1f)
              .fillMaxHeight()
              .background(if (isSel) Color(0xFFE7EAEF) else Color.Transparent)
              .clickable { onSelect(option) }
              .padding(horizontal = 2.dp),
        ) {
          Text(
            text = option,
            fontSize =
              when {
                options.any { it.length >= 14 } -> 8.2.sp
                options.size >= 3 -> 9.5.sp
                else -> 10.5.sp
              },
            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
            color = if (isSel) Color(0xFF14161D) else Color(0xFFE3E7F0),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
          )
        }
      }
    }
  }
}

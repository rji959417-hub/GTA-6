package com.example.ui.hud

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.state.HudSnapshot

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
    InformationPreviewPane(
      selectedKey = selectedKey,
      data = data,
      hud = hud,
      onResetInformation = onResetInformation,
      modifier = Modifier.weight(0.38f),
    )

    Box(modifier = Modifier.weight(0.62f).fillMaxHeight()) {
      Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(scrollState).padding(bottom = 18.dp),
      ) {
        CyberSectionHeader("Visual")
        InfoChipsRow(
          title = "Crosshair Type",
          options = listOf("Classic" to "Classic", "New" to "New"),
          selected = data.crosshairType,
          highlighted = selectedKey == InformationSettingKey.CROSSHAIR_TYPE,
          onSelect = {
            selectedKey = InformationSettingKey.CROSSHAIR_TYPE
            onUpdate(data.copy(crosshairType = it))
          },
          testTagName = "info_crosshair_type",
        )
        InfoChipsRow(
          title = "Damage Indicator",
          options = listOf("Classic" to "Classic", "New" to "New"),
          selected = data.damageIndicator,
          highlighted = selectedKey == InformationSettingKey.DAMAGE_INDICATOR,
          onSelect = {
            selectedKey = InformationSettingKey.DAMAGE_INDICATOR
            onUpdate(data.copy(damageIndicator = it))
          },
          testTagName = "info_damage_indicator",
        )
        InfoChipsRow(
          title = "Hitmarker",
          options = listOf("Classic" to "Classic", "New" to "New"),
          selected = data.hitmarkerStyle,
          highlighted = selectedKey == InformationSettingKey.HITMARKER,
          onSelect = {
            selectedKey = InformationSettingKey.HITMARKER
            onUpdate(data.copy(hitmarkerStyle = it))
          },
          testTagName = "info_hitmarker",
        )
        InfoToggleRow(
          title = "Smart quick comms",
          enabled = data.smartMessageSuggestions,
          highlighted = selectedKey == InformationSettingKey.SMART_MESSAGE_SUGGESTIONS,
          onToggle = {
            selectedKey = InformationSettingKey.SMART_MESSAGE_SUGGESTIONS
            onUpdate(data.copy(smartMessageSuggestions = it))
          },
          testTagName = "info_smart_message_suggestions",
        )
        InfoChipsRow(
          title = "Squad name tags",
          options = listOf("Hide" to "Hide", "Display" to "Display"),
          selected = data.teammateNickname,
          highlighted = selectedKey == InformationSettingKey.TEAMMATE_NICKNAME,
          onSelect = {
            selectedKey = InformationSettingKey.TEAMMATE_NICKNAME
            onUpdate(data.copy(teammateNickname = it))
          },
          testTagName = "info_teammate_nickname",
        )
        InfoToggleRow(
          title = "Enemy highlight",
          enabled = data.enemyOutline,
          highlighted = selectedKey == InformationSettingKey.ENEMY_OUTLINE,
          onToggle = {
            selectedKey = InformationSettingKey.ENEMY_OUTLINE
            onUpdate(data.copy(enemyOutline = it))
          },
          testTagName = "info_enemy_outline",
        )
        // Marked CHECK in settings_labels.json — keep original label pending user confirmation.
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
        CyberSectionHeader("Scoreboard")
        InfoChipsRow(
          title = "Open with",
          options = listOf("Off" to "Off", "Tap" to "Tap", "Hold" to "Hold"),
          selected = data.scoreboardAccessType,
          highlighted = selectedKey == InformationSettingKey.ACCESS_TYPE,
          onSelect = {
            selectedKey = InformationSettingKey.ACCESS_TYPE
            onUpdate(data.copy(scoreboardAccessType = it))
          },
          testTagName = "info_scoreboard_access_type",
        )

        Spacer(modifier = Modifier.height(2.dp))
        CyberSectionHeader("Alerts")
        InfoChipsRow(
          title = "In-Match Tips",
          options = listOf("Classic" to "Classic", "Simplified" to "Simplified"),
          selected = data.inMatchTips,
          highlighted = selectedKey == InformationSettingKey.IN_MATCH_TIPS,
          onSelect = {
            selectedKey = InformationSettingKey.IN_MATCH_TIPS
            onUpdate(data.copy(inMatchTips = it))
          },
          testTagName = "info_in_match_tips",
        )
        InfoChipsRow(
          title = "Elimination Notifications",
          options = listOf("Classic" to "Classic", "Simplified" to "Simplified"),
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
        InfoChipsRow(
          title = "Item Finder",
          options = listOf("Always On" to "Always On", "Recommended Time" to "Recommended Time", "Always Off" to "Always Off"),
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
              .background(Brush.verticalGradient(listOf(Color.Transparent, CyberBackdropMid)))
              .padding(top = 8.dp, bottom = 1.dp),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.KeyboardArrowDown,
            contentDescription = "Scroll down",
            tint = CyberCyan,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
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
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier =
      Modifier.fillMaxWidth()
        .cyberGlassPanel(cutPx = 10f, highlighted = highlighted)
        .clickable { onToggle(!enabled) }
        .padding(horizontal = 10.dp, vertical = 6.dp)
        .testTag(testTagName),
  ) {
    Text(
      text = title,
      fontFamily = CyberBodyFont,
      fontSize = 12.sp,
      fontWeight = FontWeight.SemiBold,
      color = CyberText,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f).padding(end = 8.dp),
    )
    CyberToggleSwitch(
      checked = enabled,
      onCheckedChange = onToggle,
    )
  }
}

@Composable
private fun InfoChipsRow(
  title: String,
  options: List<Pair<String, String>>,
  selected: String,
  highlighted: Boolean,
  onSelect: (String) -> Unit,
  testTagName: String,
) {
  val wrapChips = options.any { it.first.length >= 12 } || options.size >= 3 && title.length >= 18
  Column(
    verticalArrangement = Arrangement.spacedBy(5.dp),
    modifier =
      Modifier.fillMaxWidth()
        .cyberGlassPanel(cutPx = 10f, highlighted = highlighted)
        .padding(horizontal = 10.dp, vertical = 6.dp)
        .testTag(testTagName),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text = title,
        fontFamily = CyberBodyFont,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = CyberText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f).padding(end = 6.dp),
      )
      if (!wrapChips) {
        CyberPillChipsRow(
          options = options,
          selectedValue = selected,
          onSelect = onSelect,
        )
      }
    }
    if (wrapChips) {
      CyberPillChipsRow(
        options = options,
        selectedValue = selected,
        onSelect = onSelect,
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}

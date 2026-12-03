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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.TacticalCondensedFontFamily

@Composable
internal fun FreeFireAutoPickupTab(
  data: FreeFireSettingsData,
  onUpdate: (FreeFireSettingsData) -> Unit,
  onResetAutoPickup: () -> Unit,
) {
  var showHelpCard by remember { mutableStateOf(false) }
  var expandedDropdownKey by remember { mutableStateOf<String?>(null) }
  val scrollState = rememberScrollState()
  val isTeamClash = data.autoPickupModeTab == "Team Clash Modes"
  val itemKeys = if (isTeamClash) data.tcPickupOrder else data.classicPickupOrder

  Column(
    modifier =
      Modifier.fillMaxSize()
        .padding(top = 6.dp, bottom = 2.dp)
        .testTag("auto_pickup_tab_root"),
  ) {
    // -----------------------------------------------------------------
    // TOP MODE SWITCHER BAR: [?]  [ Classic Modes | Team Clash Modes ]
    // -----------------------------------------------------------------
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.End,
      modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(22.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(if (showHelpCard) SettingsGoldAmber else Color(0xFF6B7280))
            .clickable { showHelpCard = !showHelpCard }
            .testTag("auto_pickup_help_button"),
      ) {
        Text(
          text = "?",
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = FontWeight.ExtraBold,
          fontSize = 13.sp,
          color = Color(0xFF12151C),
        )
      }

      Spacer(modifier = Modifier.width(6.dp))

      AutoPickupSegmentedGroup(
        options = listOf("Classic Modes", "Team Clash Modes"),
        selected = data.autoPickupModeTab,
        optionWidthDp = 114,
        heightDp = 28,
        onSelect = { mode ->
          expandedDropdownKey = null
          onUpdate(data.copy(autoPickupModeTab = mode))
        },
        testTagPrefix = "auto_pickup_mode",
      )
    }

    if (showHelpCard) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .padding(bottom = 6.dp)
            .background(Color(0xE8161A24), RoundedCornerShape(2.dp))
            .border(0.8.dp, SettingsGoldAmber.copy(alpha = 0.7f), RoundedCornerShape(2.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("auto_pickup_help_card"),
      ) {
        Text(
          text =
            "Tap ≡ to prioritize which loot picks up first, tap ▾ on Ammo or Med Kits for carry caps, and choose Fast or Default pickup speed.",
          fontSize = 10.5.sp,
          lineHeight = 14.sp,
          color = Color(0xFFE7ECF4),
        )
      }
    }

    // -----------------------------------------------------------------
    // SCROLLABLE PICKUP CATEGORY LIST + GOLD DOWNWARD CHEVRON
    // -----------------------------------------------------------------
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier =
          Modifier.fillMaxSize()
            .verticalScroll(scrollState)
            .padding(bottom = if (scrollState.canScrollForward) 16.dp else 4.dp),
      ) {
        itemKeys.forEachIndexed { idx, key ->
          val title = autoPickupRowTitle(key)
          val enabled = getAutoPickupToggle(data, isTeamClash, key)
          val hasDropdown = !isTeamClash && (key == FreeFireSettingsData.KEY_AMMO || key == FreeFireSettingsData.KEY_MEDKITS)
          val isExpanded = hasDropdown && expandedDropdownKey == key

          AutoPickupCategoryRow(
            title = title,
            enabled = enabled,
            hasDropdown = hasDropdown,
            isExpanded = isExpanded,
            onMovePriorityUp = {
              val reordered = promotePickupOrder(itemKeys, idx)
              onUpdate(
                if (isTeamClash) data.copy(tcPickupOrder = reordered)
                else data.copy(classicPickupOrder = reordered)
              )
            },
            onToggleDropdown = {
              if (hasDropdown) {
                expandedDropdownKey = if (isExpanded) null else key
              }
            },
            onToggle = { nextVal ->
              onUpdate(setAutoPickupToggle(data, isTeamClash, key, nextVal))
            },
            testTagName = "auto_pickup_row_${key.lowercase()}",
          )

          if (isExpanded && key == FreeFireSettingsData.KEY_AMMO) {
            AutoPickupSubDrawer {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "Ammo Carry Limit",
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Medium,
                  color = Color(0xFFD2D8E4),
                )
                AutoPickupSegmentedGroup(
                  options = listOf("60", "120", "180", "240"),
                  selected = data.autoPickupAmmoLimit.toString(),
                  optionWidthDp = 42,
                  heightDp = 24,
                  onSelect = { opt ->
                    opt.toIntOrNull()?.let { onUpdate(data.copy(autoPickupAmmoLimit = it)) }
                  },
                  testTagPrefix = "auto_pickup_ammo_limit",
                )
              }
              Spacer(modifier = Modifier.height(6.dp))
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "Top-Up Weapon Clip on Loot",
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Medium,
                  color = Color(0xFFD2D8E4),
                )
                AutoPickupSegmentedGroup(
                  options = listOf("Off", "On"),
                  selected = if (data.autoPickupAutoReloadOnAmmo) "On" else "Off",
                  optionWidthDp = 64,
                  heightDp = 24,
                  onSelect = { opt ->
                    onUpdate(data.copy(autoPickupAutoReloadOnAmmo = opt == "On"))
                  },
                  testTagPrefix = "auto_pickup_ammo_reload",
                )
              }
            }
          } else if (isExpanded && key == FreeFireSettingsData.KEY_MEDKITS) {
            AutoPickupSubDrawer {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "Med Kits Carry Limit",
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Medium,
                  color = Color(0xFFD2D8E4),
                )
                AutoPickupSegmentedGroup(
                  options = listOf("2", "4", "6", "8"),
                  selected = data.autoPickupMaxMedkits.toString(),
                  optionWidthDp = 42,
                  heightDp = 24,
                  onSelect = { opt ->
                    opt.toIntOrNull()?.let { onUpdate(data.copy(autoPickupMaxMedkits = it)) }
                  },
                  testTagPrefix = "auto_pickup_medkit_limit",
                )
              }
            }
          }
        }
      }

      if (scrollState.canScrollForward) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.align(Alignment.BottomCenter)
              .fillMaxWidth()
              .background(
                Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC11131B)))
              )
              .padding(top = 6.dp, bottom = 1.dp),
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

    // -----------------------------------------------------------------
    // PINNED BOTTOM ROW: Auto Pickup Speed (Default | Fast)
    // -----------------------------------------------------------------
    Spacer(modifier = Modifier.height(4.dp))
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier =
        Modifier.fillMaxWidth()
          .height(38.dp)
          .background(Color(0xBF12151E), RoundedCornerShape(1.5.dp))
          .border(0.6.dp, Color(0x28FFFFFF), RoundedCornerShape(1.5.dp))
          .padding(horizontal = 12.dp)
          .testTag("auto_pickup_speed_row"),
    ) {
      Text(
        text = "Auto Pickup Speed",
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color(0xFFEDF1F7),
      )
      AutoPickupSegmentedGroup(
        options = listOf("Default", "Fast"),
        selected = data.autoPickupSpeed,
        optionWidthDp = 76,
        heightDp = 26,
        onSelect = { speed -> onUpdate(data.copy(autoPickupSpeed = speed)) },
        testTagPrefix = "auto_pickup_speed",
      )
    }

    // -----------------------------------------------------------------
    // BOTTOM-LEFT RESET ICON BUTTON
    // -----------------------------------------------------------------
    Spacer(modifier = Modifier.height(6.dp))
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
            .clickable(onClick = onResetAutoPickup)
            .testTag("auto_pickup_reset_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Refresh,
          contentDescription = "Reset Auto Pickup Settings",
          tint = Color(0xFFF3F6FA),
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
private fun AutoPickupCategoryRow(
  title: String,
  enabled: Boolean,
  hasDropdown: Boolean,
  isExpanded: Boolean,
  onMovePriorityUp: () -> Unit,
  onToggleDropdown: () -> Unit,
  onToggle: (Boolean) -> Unit,
  testTagName: String,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier =
      Modifier.fillMaxWidth()
        .height(36.dp)
        .background(Color(0xBF12151E), RoundedCornerShape(1.5.dp))
        .border(0.6.dp, Color(0x22FFFFFF), RoundedCornerShape(1.5.dp))
        .padding(start = 8.dp, end = 12.dp)
        .testTag(testTagName),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.weight(1f),
    ) {
      // Three-bar '≡' priority drag handle
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(28.dp)
            .clickable(onClick = onMovePriorityUp)
            .testTag("${testTagName}_priority"),
      ) {
        Canvas(modifier = Modifier.size(12.dp, 9.dp)) {
          val stroke = 1.4f
          val w = size.width
          val h = size.height
          val c = Color(0xFF8A92A3)
          drawLine(c, Offset(0f, 1f), Offset(w, 1f), strokeWidth = stroke)
          drawLine(c, Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = stroke)
          drawLine(c, Offset(0f, h - 1f), Offset(w, h - 1f), strokeWidth = stroke)
        }
      }

      Spacer(modifier = Modifier.width(6.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          if (hasDropdown) {
            Modifier.clickable(onClick = onToggleDropdown).padding(vertical = 4.dp)
          } else {
            Modifier
          },
      ) {
        Text(
          text = title,
          fontSize = 12.sp,
          fontWeight = FontWeight.Medium,
          color = Color(0xFFEDF1F7),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (hasDropdown) {
          Spacer(modifier = Modifier.width(4.dp))
          Icon(
            imageVector = if (isExpanded) Icons.Filled.ArrowDropUp else Icons.Filled.ArrowDropDown,
            contentDescription = "Expand $title Options",
            tint = Color(0xFFE7ECF4),
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }

    AutoPickupSegmentedGroup(
      options = listOf("Off", "On"),
      selected = if (enabled) "On" else "Off",
      optionWidthDp = 76,
      heightDp = 26,
      onSelect = { onToggle(it == "On") },
      testTagPrefix = testTagName,
    )
  }
}

@Composable
private fun AutoPickupSubDrawer(
  content: @Composable () -> Unit,
) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .padding(start = 24.dp, end = 6.dp)
        .background(Color(0xD8181D29), RoundedCornerShape(2.dp))
        .border(0.6.dp, Color(0x33FFFFFF), RoundedCornerShape(2.dp))
        .padding(horizontal = 12.dp, vertical = 8.dp),
  ) {
    content()
  }
}

@Composable
private fun AutoPickupSegmentedGroup(
  options: List<String>,
  selected: String,
  optionWidthDp: Int,
  heightDp: Int,
  onSelect: (String) -> Unit,
  testTagPrefix: String,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.height(heightDp.dp)
        .border(0.7.dp, Color(0x55FFFFFF), RoundedCornerShape(1.5.dp))
        .clip(RoundedCornerShape(1.5.dp)),
  ) {
    options.forEachIndexed { idx, opt ->
      val isSel = opt == selected
      if (idx > 0) {
        Box(
          modifier =
            Modifier.width(0.6.dp)
              .height(heightDp.dp)
              .background(Color(0x44FFFFFF)),
        )
      }
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.width(optionWidthDp.dp)
            .height(heightDp.dp)
            .background(if (isSel) Color(0xFFE7EAEF) else Color(0xFF141720))
            .clickable { onSelect(opt) }
            .testTag("${testTagPrefix}_${opt.lowercase().replace(' ', '_')}"),
      ) {
        Text(
          text = opt,
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
          fontSize = 11.sp,
          color = if (isSel) Color(0xFF141720) else Color(0xFFDFE4EE),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

private fun autoPickupRowTitle(key: String): String =
  when (key) {
    FreeFireSettingsData.KEY_WEAPONS -> "Weapons"
    FreeFireSettingsData.KEY_AMMO -> "Ammo"
    FreeFireSettingsData.KEY_ARMOR -> "Armor and Backpacks"
    FreeFireSettingsData.KEY_ATTACHMENTS -> "Attachments"
    FreeFireSettingsData.KEY_MEDKITS -> "Med Kits"
    FreeFireSettingsData.KEY_GRENADES -> "Grenades"
    FreeFireSettingsData.KEY_SPECIAL -> "Special Equipments"
    FreeFireSettingsData.KEY_EVENT -> "Event Items"
    else -> key
  }

private fun getAutoPickupToggle(
  data: FreeFireSettingsData,
  isTeamClash: Boolean,
  key: String,
): Boolean =
  if (isTeamClash) {
    when (key) {
      FreeFireSettingsData.KEY_ARMOR -> data.tcAutoPickupArmor
      FreeFireSettingsData.KEY_ATTACHMENTS -> data.tcAutoPickupAttachments
      FreeFireSettingsData.KEY_MEDKITS -> data.tcAutoPickupMedkits
      FreeFireSettingsData.KEY_GRENADES -> data.tcAutoPickupGrenades
      FreeFireSettingsData.KEY_SPECIAL -> data.tcAutoPickupSpecialEquipments
      FreeFireSettingsData.KEY_EVENT -> data.tcAutoPickupEventItems
      else -> true
    }
  } else {
    when (key) {
      FreeFireSettingsData.KEY_WEAPONS -> data.autoPickupWeapons
      FreeFireSettingsData.KEY_AMMO -> data.autoPickupAmmo
      FreeFireSettingsData.KEY_ARMOR -> data.autoPickupArmor
      FreeFireSettingsData.KEY_ATTACHMENTS -> data.autoPickupAttachments
      FreeFireSettingsData.KEY_MEDKITS -> data.autoPickupMedkits
      FreeFireSettingsData.KEY_GRENADES -> data.autoPickupGrenades
      FreeFireSettingsData.KEY_SPECIAL -> data.autoPickupSpecialEquipments
      FreeFireSettingsData.KEY_EVENT -> data.autoPickupEventItems
      else -> true
    }
  }

private fun setAutoPickupToggle(
  data: FreeFireSettingsData,
  isTeamClash: Boolean,
  key: String,
  value: Boolean,
): FreeFireSettingsData =
  if (isTeamClash) {
    when (key) {
      FreeFireSettingsData.KEY_ARMOR -> data.copy(tcAutoPickupArmor = value)
      FreeFireSettingsData.KEY_ATTACHMENTS -> data.copy(tcAutoPickupAttachments = value)
      FreeFireSettingsData.KEY_MEDKITS -> data.copy(tcAutoPickupMedkits = value)
      FreeFireSettingsData.KEY_GRENADES -> data.copy(tcAutoPickupGrenades = value)
      FreeFireSettingsData.KEY_SPECIAL -> data.copy(tcAutoPickupSpecialEquipments = value)
      FreeFireSettingsData.KEY_EVENT -> data.copy(tcAutoPickupEventItems = value)
      else -> data
    }
  } else {
    when (key) {
      FreeFireSettingsData.KEY_WEAPONS -> data.copy(autoPickupWeapons = value)
      FreeFireSettingsData.KEY_AMMO -> data.copy(autoPickupAmmo = value)
      FreeFireSettingsData.KEY_ARMOR -> data.copy(autoPickupArmor = value)
      FreeFireSettingsData.KEY_ATTACHMENTS -> data.copy(autoPickupAttachments = value)
      FreeFireSettingsData.KEY_MEDKITS -> data.copy(autoPickupMedkits = value)
      FreeFireSettingsData.KEY_GRENADES -> data.copy(autoPickupGrenades = value)
      FreeFireSettingsData.KEY_SPECIAL -> data.copy(autoPickupSpecialEquipments = value)
      FreeFireSettingsData.KEY_EVENT -> data.copy(autoPickupEventItems = value)
      else -> data
    }
  }

private fun promotePickupOrder(order: List<String>, index: Int): List<String> {
  if (order.size <= 1) return order
  val mutable = order.toMutableList()
  if (index <= 0) {
    val first = mutable.removeAt(0)
    mutable.add(first)
  } else {
    val item = mutable.removeAt(index)
    mutable.add(index - 1, item)
  }
  return mutable
}

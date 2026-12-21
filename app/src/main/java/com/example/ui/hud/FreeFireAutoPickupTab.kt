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
import androidx.compose.material3.minimumInteractiveComponentSize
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
    // Top Mode Switcher: [?] [ Battle Royale | Team Duel ]
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.End,
      modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(22.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (showHelpCard) CyberCyan.copy(alpha = 0.35f) else CyberCyan.copy(alpha = 0.16f))
            .border(0.8.dp, CyberCyanBorder, RoundedCornerShape(4.dp))
            .clickable { showHelpCard = !showHelpCard }
            .testTag("auto_pickup_help_button"),
      ) {
        Text(
          text = "?",
          fontFamily = CyberTitleFont,
          fontWeight = FontWeight.Bold,
          fontSize = 11.sp,
          color = CyberCyan,
        )
      }

      Spacer(modifier = Modifier.width(8.dp))

      CyberPillChipsRow(
        options = listOf("Battle Royale" to "Classic Modes", "Team Duel" to "Team Clash Modes"),
        selectedValue = data.autoPickupModeTab,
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
            .cyberGlassPanel(cutPx = 8f, fillColor = Color(0xDC061329))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("auto_pickup_help_card"),
      ) {
        Text(
          text =
            "Tap ≡ to prioritize which loot picks up first, tap ▾ on Ammo or Med Kits for carry caps, and choose Normal or Fast loot speed.",
          fontFamily = CyberBodyFont,
          fontSize = 11.sp,
          lineHeight = 14.sp,
          color = CyberTextMuted,
        )
      }
    }

    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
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
              if (hasDropdown) expandedDropdownKey = if (isExpanded) null else key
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
                  fontFamily = CyberBodyFont,
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Medium,
                  color = CyberTextMuted,
                )
                CyberPillChipsRow(
                  options = listOf("60" to "60", "120" to "120", "180" to "180", "240" to "240"),
                  selectedValue = data.autoPickupAmmoLimit.toString(),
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
                  fontFamily = CyberBodyFont,
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Medium,
                  color = CyberTextMuted,
                )
                CyberToggleSwitch(
                  checked = data.autoPickupAutoReloadOnAmmo,
                  onCheckedChange = { onUpdate(data.copy(autoPickupAutoReloadOnAmmo = it)) },
                  testTagName = "auto_pickup_ammo_reload",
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
                  fontFamily = CyberBodyFont,
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Medium,
                  color = CyberTextMuted,
                )
                CyberPillChipsRow(
                  options = listOf("2" to "2", "4" to "4", "6" to "6", "8" to "8"),
                  selectedValue = data.autoPickupMaxMedkits.toString(),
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
              .background(Brush.verticalGradient(listOf(Color.Transparent, CyberBackdropMid)))
              .padding(top = 6.dp, bottom = 1.dp),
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

    // Pinned Loot Speed row
    Spacer(modifier = Modifier.height(4.dp))
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier =
        Modifier.fillMaxWidth()
          .height(40.dp)
          .cyberGlassPanel(cutPx = 10f)
          .padding(horizontal = 12.dp)
          .testTag("auto_pickup_speed_row"),
    ) {
      Text(
        text = "Loot Speed",
        fontFamily = CyberBodyFont,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = CyberText,
      )
      CyberPillChipsRow(
        options = listOf("Normal" to "Default", "Fast" to "Fast"),
        selectedValue = data.autoPickupSpeed,
        onSelect = { speed -> onUpdate(data.copy(autoPickupSpeed = speed)) },
        testTagPrefix = "auto_pickup_speed",
      )
    }

    // Reset button
    Spacer(modifier = Modifier.height(6.dp))
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .size(32.dp)
            .cyberGlassPanel(cutPx = 8f)
            .clickable(onClick = onResetAutoPickup)
            .testTag("auto_pickup_reset_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Refresh,
          contentDescription = "Reset Auto Loot Settings",
          tint = CyberCyan,
          modifier = Modifier.size(16.dp),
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
        .height(38.dp)
        .cyberGlassPanel(cutPx = 9f)
        .padding(start = 8.dp, end = 12.dp)
        .testTag(testTagName),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.weight(1f),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(28.dp)
            .clickable(onClick = onMovePriorityUp)
            .testTag("${testTagName}_priority"),
      ) {
        Canvas(modifier = Modifier.size(12.dp, 9.dp)) {
          val stroke = 1.5f
          val w = size.width
          val h = size.height
          val c = CyberCyan.copy(alpha = 0.72f)
          drawLine(c, Offset(0f, 1f), Offset(w, 1f), strokeWidth = stroke)
          drawLine(c, Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = stroke)
          drawLine(c, Offset(0f, h - 1f), Offset(w, h - 1f), strokeWidth = stroke)
        }
      }

      Spacer(modifier = Modifier.width(6.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = if (hasDropdown) Modifier.clickable(onClick = onToggleDropdown).padding(vertical = 4.dp) else Modifier,
      ) {
        Text(
          text = title,
          fontFamily = CyberBodyFont,
          fontSize = 12.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = CyberText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (hasDropdown) {
          Spacer(modifier = Modifier.width(4.dp))
          Icon(
            imageVector = if (isExpanded) Icons.Filled.ArrowDropUp else Icons.Filled.ArrowDropDown,
            contentDescription = "Expand $title Options",
            tint = CyberCyan,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }

    CyberToggleSwitch(
      checked = enabled,
      onCheckedChange = onToggle,
      testTagName = testTagName,
    )
  }
}

@Composable
private fun AutoPickupSubDrawer(content: @Composable () -> Unit) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .padding(start = 24.dp, end = 6.dp)
        .cyberGlassPanel(cutPx = 8f, fillColor = Color(0xCC061022))
        .padding(horizontal = 12.dp, vertical = 8.dp),
  ) {
    content()
  }
}

private fun autoPickupRowTitle(key: String): String =
  when (key) {
    FreeFireSettingsData.KEY_WEAPONS -> "Guns"
    FreeFireSettingsData.KEY_AMMO -> "Ammo"
    FreeFireSettingsData.KEY_ARMOR -> "Armor & Packs"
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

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.state.HudSnapshot
import com.example.ui.theme.TacticalCondensedFontFamily

@Composable
internal fun FreeFireControlsTab(
  data: FreeFireSettingsData,
  hud: HudSnapshot,
  onUpdate: (FreeFireSettingsData) -> Unit,
  onOpenCustomHud: () -> Unit,
  onResetControls: () -> Unit,
) {
  var selectedKey by remember { mutableStateOf(ControlsSettingKey.HOLD_FIRE_TO_SCOPE) }
  val scrollState = rememberScrollState()

  Row(
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxSize().padding(top = 6.dp, bottom = 4.dp),
  ) {
    // LEFT PREVIEW PANE + RESET BUTTON
    ControlsPreviewPane(
      selectedKey = selectedKey,
      data = data,
      hud = hud,
      onResetControls = onResetControls,
      modifier = Modifier.weight(0.38f),
    )

    // RIGHT SCROLLABLE CONTROLS LIST + BOTTOM SCROLL CHEVRON
    Box(modifier = Modifier.weight(0.62f).fillMaxHeight()) {
      Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(scrollState).padding(bottom = 18.dp),
      ) {
        ControlsSectionHeader("SHOOTING")
        ControlsSegmentedRow(
          title = "Aim Precision",
          options = listOf("Default", "Precise on Scope", "Full Control"),
          selected = data.aimPrecision,
          highlighted = selectedKey == ControlsSettingKey.AIM_PRECISION,
          onSelect = {
            selectedKey = ControlsSettingKey.AIM_PRECISION
            onUpdate(data.copy(aimPrecision = it))
          },
          testTagName = "ctrl_aim_precision",
        )
        ControlsSegmentedRow(
          title = "Left Fire Button",
          options = listOf("Always", "Show when scoped"),
          selected = data.leftFireButton,
          highlighted = selectedKey == ControlsSettingKey.LEFT_FIRE_BUTTON,
          onSelect = {
            selectedKey = ControlsSettingKey.LEFT_FIRE_BUTTON
            onUpdate(data.copy(leftFireButton = it))
          },
          testTagName = "ctrl_left_fire",
        )
        ControlsToggleRow(
          title = "Hold Fire to Scope (Sniper Rifles)",
          enabled = data.holdFireToScopeSniper,
          highlighted = selectedKey == ControlsSettingKey.HOLD_FIRE_TO_SCOPE,
          onToggle = {
            selectedKey = ControlsSettingKey.HOLD_FIRE_TO_SCOPE
            onUpdate(data.copy(holdFireToScopeSniper = it))
          },
          testTagName = "ctrl_hold_fire_scope",
        )
        ControlsToggleRow(
          title = "Drag Headshot (Fire Drag Up)",
          enabled = data.dragHeadshotEnabled,
          highlighted = selectedKey == ControlsSettingKey.DRAG_HEADSHOT,
          onToggle = {
            selectedKey = ControlsSettingKey.DRAG_HEADSHOT
            onUpdate(data.copy(dragHeadshotEnabled = it))
          },
          testTagName = "ctrl_drag_headshot",
        )

        Spacer(modifier = Modifier.height(2.dp))
        ControlsSectionHeader("ASSISTANCE")
        ControlsToggleRow(
          title = "Quick Weapon Switch Button",
          enabled = data.quickWeaponSwitchButton,
          highlighted = selectedKey == ControlsSettingKey.QUICK_WEAPON_SWITCH,
          onToggle = {
            selectedKey = ControlsSettingKey.QUICK_WEAPON_SWITCH
            onUpdate(data.copy(quickWeaponSwitchButton = it))
          },
          testTagName = "ctrl_quick_weapon_switch",
        )
        ControlsToggleRow(
          title = "Quick Reload Button",
          enabled = data.quickReloadButton,
          highlighted = selectedKey == ControlsSettingKey.QUICK_RELOAD,
          onToggle = {
            selectedKey = ControlsSettingKey.QUICK_RELOAD
            onUpdate(data.copy(quickReloadButton = it))
          },
          testTagName = "ctrl_quick_reload",
        )
        ControlsToggleRow(
          title = "Reload Progress on Crosshair",
          enabled = data.reloadProgressCrosshair,
          highlighted = selectedKey == ControlsSettingKey.RELOAD_PROGRESS_CROSSHAIR,
          onToggle = {
            selectedKey = ControlsSettingKey.RELOAD_PROGRESS_CROSSHAIR
            onUpdate(data.copy(reloadProgressCrosshair = it))
          },
          testTagName = "ctrl_reload_crosshair",
        )
        ControlsToggleRow(
          title = "Free Camera Button",
          enabled = data.freeCameraButton,
          highlighted = selectedKey == ControlsSettingKey.FREE_CAMERA,
          onToggle = {
            selectedKey = ControlsSettingKey.FREE_CAMERA
            onUpdate(data.copy(freeCameraButton = it))
          },
          testTagName = "ctrl_free_camera",
        )
        ControlsToggleRow(
          title = "Auto Switch Gun",
          enabled = data.autoSwitchGun,
          highlighted = selectedKey == ControlsSettingKey.AUTO_SWITCH_GUN,
          onToggle = {
            selectedKey = ControlsSettingKey.AUTO_SWITCH_GUN
            onUpdate(data.copy(autoSwitchGun = it))
          },
          testTagName = "ctrl_auto_switch_gun",
        )
        ControlsToggleRow(
          title = "HUD Tips",
          enabled = data.hudTips,
          highlighted = selectedKey == ControlsSettingKey.HUD_TIPS,
          onToggle = {
            selectedKey = ControlsSettingKey.HUD_TIPS
            onUpdate(data.copy(hudTips = it))
          },
          testTagName = "ctrl_hud_tips",
        )
        ControlsToggleRow(
          title = "Skill Cooldown",
          enabled = data.skillCooldownHud,
          highlighted = selectedKey == ControlsSettingKey.SKILL_COOLDOWN,
          onToggle = {
            selectedKey = ControlsSettingKey.SKILL_COOLDOWN
            onUpdate(data.copy(skillCooldownHud = it))
          },
          testTagName = "ctrl_skill_cooldown",
        )

        Spacer(modifier = Modifier.height(2.dp))
        ControlsSectionHeader("THROWABLES")
        ControlsSegmentedRow(
          title = "Throwable Slot",
          options = listOf("Single Slot", "Double Slot"),
          selected = data.throwableSlotMode,
          highlighted = selectedKey == ControlsSettingKey.THROWABLE_SLOT,
          onSelect = {
            selectedKey = ControlsSettingKey.THROWABLE_SLOT
            onUpdate(data.copy(throwableSlotMode = it))
          },
          testTagName = "ctrl_throwable_slot",
        )

        Spacer(modifier = Modifier.height(2.dp))
        ControlsSectionHeader("MOVEMENT")
        ControlsSegmentedRow(
          title = "Left Wheel Setting",
          options = listOf("Dynamic", "Fixed"),
          selected = data.leftWheelSetting,
          highlighted = selectedKey == ControlsSettingKey.LEFT_WHEEL,
          onSelect = {
            selectedKey = ControlsSettingKey.LEFT_WHEEL
            onUpdate(data.copy(leftWheelSetting = it))
          },
          testTagName = "ctrl_left_wheel",
        )
        ControlsSegmentedRow(
          title = "Run Mode",
          options = listOf("Tap", "Drag", "Mixed"),
          selected = data.runMode,
          highlighted = selectedKey == ControlsSettingKey.RUN_MODE,
          onSelect = {
            selectedKey = ControlsSettingKey.RUN_MODE
            onUpdate(data.copy(runMode = it))
          },
          testTagName = "ctrl_run_mode",
        )
        ControlsSegmentedRow(
          title = "Gyroscope",
          options = listOf("Always On", "Scope On", "Off"),
          selected = data.gyroscopeMode,
          highlighted = selectedKey == ControlsSettingKey.GYROSCOPE,
          onSelect = {
            selectedKey = ControlsSettingKey.GYROSCOPE
            onUpdate(data.copy(gyroscopeMode = it))
          },
          testTagName = "ctrl_gyroscope",
        )

        VehicleControlsCardGroup(
          selectedMode = data.vehicleControlMode,
          onSelectMode = { mode ->
            selectedKey = ControlsSettingKey.VEHICLE_CONTROLS
            onUpdate(data.copy(vehicleControlMode = mode))
          },
          onCustomize = onOpenCustomHud,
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
private fun ControlsSectionHeader(title: String) {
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
private fun ControlsToggleRow(
  title: String,
  enabled: Boolean,
  highlighted: Boolean,
  onToggle: (Boolean) -> Unit,
  testTagName: String,
) {
  ControlsSegmentedRow(
    title = title,
    options = listOf("Off", "On"),
    selected = if (enabled) "On" else "Off",
    highlighted = highlighted,
    onSelect = { onToggle(it == "On") },
    testTagName = testTagName,
  )
}

@Composable
private fun ControlsSegmentedRow(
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
              .padding(horizontal = 3.dp),
        ) {
          Text(
            text = option,
            fontSize = if (options.size >= 3) 9.5.sp else 10.5.sp,
            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
            color = if (isSel) Color(0xFF14161D) else Color(0xFFE3E7F0),
            maxLines = 1,
            textAlign = TextAlign.Center,
          )
        }
      }
    }
  }
}

@Composable
private fun VehicleControlsCardGroup(
  selectedMode: String,
  onSelectMode: (String) -> Unit,
  onCustomize: () -> Unit,
) {
  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier =
      Modifier.fillMaxWidth()
        .background(Color(0x991C202C), RoundedCornerShape(1.5.dp))
        .border(0.6.dp, Color(0x22FFFFFF), RoundedCornerShape(1.5.dp))
        .padding(10.dp),
  ) {
    Text(
      text = "Vehicle Controls",
      fontSize = 11.sp,
      fontWeight = FontWeight.Medium,
      color = Color(0xFFEDF1F7),
    )

    Row(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
    ) {
      // TWO-HANDED CARD
      val twoHandedSel = selectedMode == "Two-handed"
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
          Modifier.weight(1.45f)
            .background(Color(0xBB161922), RoundedCornerShape(1.5.dp))
            .border(
              if (twoHandedSel) 1.5.dp else 0.7.dp,
              if (twoHandedSel) SettingsGoldAmber else Color(0x33FFFFFF),
              RoundedCornerShape(1.5.dp),
            )
            .clickable { onSelectMode("Two-handed") }
            .padding(8.dp)
            .testTag("ctrl_vehicle_two_handed"),
      ) {
        Text(
          text = "Two-handed",
          fontSize = 10.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = Color(0xFFE9EDF5),
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          VehicleMiniPadBox(
            leftIcon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            rightIcon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            label = "Left/Right",
            modifier = Modifier.weight(1f),
          )
          VehicleMiniPadBox(
            leftIcon = Icons.Filled.KeyboardArrowDown,
            rightIcon = Icons.Filled.KeyboardArrowUp,
            label = "Forward/Reverse",
            modifier = Modifier.weight(1f),
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
          modifier =
            Modifier.fillMaxWidth()
              .height(26.dp)
              .background(
                Brush.verticalGradient(listOf(Color(0xFFFFCF26), Color(0xFFFFAE00))),
                RoundedCornerShape(2.dp),
              )
              .border(0.8.dp, Color(0x99FFF0A0), RoundedCornerShape(2.dp))
              .clickable(onClick = onCustomize)
              .testTag("ctrl_vehicle_customize_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = "Customize Vehicle HUD",
            tint = Color(0xFF15171E),
            modifier = Modifier.size(12.dp),
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = "CUSTOMIZE",
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 11.sp,
            color = Color(0xFF15171E),
          )
        }
      }

      // ONE-HANDED CARD
      val oneHandedSel = selectedMode == "One-handed"
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
          Modifier.weight(1f)
            .background(Color(0xBB161922), RoundedCornerShape(1.5.dp))
            .border(
              if (oneHandedSel) 1.5.dp else 0.7.dp,
              if (oneHandedSel) SettingsGoldAmber else Color(0x33FFFFFF),
              RoundedCornerShape(1.5.dp),
            )
            .clickable { onSelectMode("One-handed") }
            .padding(8.dp)
            .testTag("ctrl_vehicle_one_handed"),
      ) {
        Text(
          text = "One-handed",
          fontSize = 10.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = Color(0xFFE9EDF5),
        )
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.SpaceBetween,
          modifier =
            Modifier.fillMaxWidth()
              .background(Color(0xFF1E222D), RoundedCornerShape(1.5.dp))
              .padding(vertical = 8.dp, horizontal = 6.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(44.dp)
                .clip(CircleShape)
                .background(Color(0xFF282D3B))
                .border(1.dp, Color(0x55FFFFFF), CircleShape),
          ) {
            Box(
              modifier =
                Modifier.size(12.dp)
                  .clip(CircleShape)
                  .background(Color(0xFFE9EDF5)),
            )
          }
          Box(modifier = Modifier.width(1.dp).height(16.dp).background(Color(0x99FFFFFF)))
          Text(
            text = "All Directions",
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFFDDE2EE),
          )
        }
      }
    }
  }
}

@Composable
private fun VehicleMiniPadBox(
  leftIcon: ImageVector,
  rightIcon: ImageVector,
  label: String,
  modifier: Modifier = Modifier,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier =
      modifier
        .background(Color(0xFF1E222D), RoundedCornerShape(1.5.dp))
        .padding(vertical = 8.dp, horizontal = 4.dp),
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      listOf(leftIcon, rightIcon).forEach { ic ->
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(22.dp)
              .clip(CircleShape)
              .background(Color(0xFF535967))
              .border(0.9.dp, Color(0xBBFFFFFF), CircleShape),
        ) {
          Icon(
            imageVector = ic,
            contentDescription = null,
            tint = Color(0xFFF3F6FA),
            modifier = Modifier.size(14.dp),
          )
        }
      }
    }
    Box(modifier = Modifier.width(1.dp).height(14.dp).background(Color(0x99FFFFFF)))
    Text(
      text = label,
      fontSize = 9.sp,
      fontWeight = FontWeight.Medium,
      color = Color(0xFFDDE2EE),
      maxLines = 1,
    )
  }
}

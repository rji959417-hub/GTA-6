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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.state.HudSnapshot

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
    ControlsPreviewPane(
      selectedKey = selectedKey,
      data = data,
      hud = hud,
      onResetControls = onResetControls,
      modifier = Modifier.weight(0.38f),
    )

    Box(modifier = Modifier.weight(0.62f).fillMaxHeight()) {
      Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(scrollState).padding(bottom = 18.dp),
      ) {
        CyberSectionHeader("Shooting")
        ControlsChipsRow(
          title = "Aim Precision",
          options = listOf("Default" to "Default", "Precise on Scope" to "Precise on Scope", "Full Control" to "Full Control"),
          selected = data.aimPrecision,
          highlighted = selectedKey == ControlsSettingKey.AIM_PRECISION,
          onSelect = {
            selectedKey = ControlsSettingKey.AIM_PRECISION
            onUpdate(data.copy(aimPrecision = it))
          },
          testTagName = "ctrl_aim_precision",
        )
        ControlsChipsRow(
          title = "Left Fire Button",
          options = listOf("Always" to "Always", "Show when scoped" to "Show when scoped"),
          selected = data.leftFireButton,
          highlighted = selectedKey == ControlsSettingKey.LEFT_FIRE_BUTTON,
          onSelect = {
            selectedKey = ControlsSettingKey.LEFT_FIRE_BUTTON
            onUpdate(data.copy(leftFireButton = it))
          },
          testTagName = "ctrl_left_fire",
        )
        ControlsToggleRow(
          title = "Scope while holding fire (snipers)",
          enabled = data.holdFireToScopeSniper,
          highlighted = selectedKey == ControlsSettingKey.HOLD_FIRE_TO_SCOPE,
          onToggle = {
            selectedKey = ControlsSettingKey.HOLD_FIRE_TO_SCOPE
            onUpdate(data.copy(holdFireToScopeSniper = it))
          },
          testTagName = "ctrl_hold_fire_scope",
        )
        ControlsToggleRow(
          title = "Fire-drag aim up",
          enabled = data.dragHeadshotEnabled,
          highlighted = selectedKey == ControlsSettingKey.DRAG_HEADSHOT,
          onToggle = {
            selectedKey = ControlsSettingKey.DRAG_HEADSHOT
            onUpdate(data.copy(dragHeadshotEnabled = it))
          },
          testTagName = "ctrl_drag_headshot",
        )

        Spacer(modifier = Modifier.height(2.dp))
        CyberSectionHeader("Quick Actions")
        ControlsToggleRow(
          title = "Quick Swap button",
          enabled = data.quickWeaponSwitchButton,
          highlighted = selectedKey == ControlsSettingKey.QUICK_WEAPON_SWITCH,
          onToggle = {
            selectedKey = ControlsSettingKey.QUICK_WEAPON_SWITCH
            onUpdate(data.copy(quickWeaponSwitchButton = it))
          },
          testTagName = "ctrl_quick_weapon_switch",
        )
        ControlsToggleRow(
          title = "Quick Reload button",
          enabled = data.quickReloadButton,
          highlighted = selectedKey == ControlsSettingKey.QUICK_RELOAD,
          onToggle = {
            selectedKey = ControlsSettingKey.QUICK_RELOAD
            onUpdate(data.copy(quickReloadButton = it))
          },
          testTagName = "ctrl_quick_reload",
        )
        ControlsToggleRow(
          title = "Reload ring on crosshair",
          enabled = data.reloadProgressCrosshair,
          highlighted = selectedKey == ControlsSettingKey.RELOAD_PROGRESS_CROSSHAIR,
          onToggle = {
            selectedKey = ControlsSettingKey.RELOAD_PROGRESS_CROSSHAIR
            onUpdate(data.copy(reloadProgressCrosshair = it))
          },
          testTagName = "ctrl_reload_crosshair",
        )
        ControlsToggleRow(
          title = "Free Look button",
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
        CyberSectionHeader("Throwables")
        ControlsChipsRow(
          title = "Throwable Slot",
          options = listOf("Single Slot" to "Single Slot", "Double Slot" to "Double Slot"),
          selected = data.throwableSlotMode,
          highlighted = selectedKey == ControlsSettingKey.THROWABLE_SLOT,
          onSelect = {
            selectedKey = ControlsSettingKey.THROWABLE_SLOT
            onUpdate(data.copy(throwableSlotMode = it))
          },
          testTagName = "ctrl_throwable_slot",
        )

        Spacer(modifier = Modifier.height(2.dp))
        CyberSectionHeader("Movement")
        ControlsChipsRow(
          title = "Joystick Type",
          options = listOf("Floating" to "Dynamic", "Fixed" to "Fixed"),
          selected = data.leftWheelSetting,
          highlighted = selectedKey == ControlsSettingKey.LEFT_WHEEL,
          onSelect = {
            selectedKey = ControlsSettingKey.LEFT_WHEEL
            onUpdate(data.copy(leftWheelSetting = it))
          },
          testTagName = "ctrl_left_wheel",
        )
        ControlsChipsRow(
          title = "Sprint Mode",
          options = listOf("Tap" to "Tap", "Drag" to "Drag", "Hybrid" to "Mixed"),
          selected = data.runMode,
          highlighted = selectedKey == ControlsSettingKey.RUN_MODE,
          onSelect = {
            selectedKey = ControlsSettingKey.RUN_MODE
            onUpdate(data.copy(runMode = it))
          },
          testTagName = "ctrl_run_mode",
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
private fun ControlsToggleRow(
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
private fun ControlsChipsRow(
  title: String,
  options: List<Pair<String, String>>,
  selected: String,
  highlighted: Boolean,
  onSelect: (String) -> Unit,
  testTagName: String,
) {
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
      if (options.all { it.first.length <= 10 }) {
        CyberPillChipsRow(
          options = options,
          selectedValue = selected,
          onSelect = onSelect,
        )
      }
    }
    if (options.any { it.first.length > 10 }) {
      CyberPillChipsRow(
        options = options,
        selectedValue = selected,
        onSelect = onSelect,
        modifier = Modifier.fillMaxWidth(),
      )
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
        .cyberGlassPanel(cutPx = 10f)
        .padding(10.dp),
  ) {
    Text(
      text = "Vehicle Steering",
      fontFamily = CyberBodyFont,
      fontSize = 12.sp,
      fontWeight = FontWeight.SemiBold,
      color = CyberText,
    )

    Row(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      val twoHandedSel = selectedMode == "Two-handed"
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
          Modifier.weight(1.45f)
            .cyberGlassPanel(cutPx = 9f, highlighted = twoHandedSel, fillColor = CyberGlassDeep)
            .clickable { onSelectMode("Two-handed") }
            .padding(8.dp)
            .testTag("ctrl_vehicle_two_handed"),
      ) {
        Text(
          text = "Dual-thumb",
          fontFamily = CyberBodyFont,
          fontSize = 11.5.sp,
          fontWeight = FontWeight.Bold,
          color = if (twoHandedSel) CyberText else CyberTextMuted,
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
            label = "Fwd/Rev",
            modifier = Modifier.weight(1f),
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
          modifier =
            Modifier.fillMaxWidth()
              .height(26.dp)
              .cyberGlassPanel(cutPx = 7f, fillColor = CyberCyan.copy(alpha = 0.24f))
              .clickable(onClick = onCustomize)
              .testTag("ctrl_vehicle_customize_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = "Edit Vehicle Controls",
            tint = CyberCyan,
            modifier = Modifier.size(12.dp),
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = "Edit",
            fontFamily = CyberTitleFont,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = CyberText,
          )
        }
      }

      val oneHandedSel = selectedMode == "One-handed"
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
          Modifier.weight(1f)
            .cyberGlassPanel(cutPx = 9f, highlighted = oneHandedSel, fillColor = CyberGlassDeep)
            .clickable { onSelectMode("One-handed") }
            .padding(8.dp)
            .testTag("ctrl_vehicle_one_handed"),
      ) {
        Text(
          text = "Single-thumb",
          fontFamily = CyberBodyFont,
          fontSize = 11.5.sp,
          fontWeight = FontWeight.Bold,
          color = if (oneHandedSel) CyberText else CyberTextMuted,
        )
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.SpaceBetween,
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(4.dp))
              .background(Color(0xFF0A172D))
              .padding(vertical = 8.dp, horizontal = 6.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(42.dp)
                .clip(CircleShape)
                .background(CyberCyan.copy(alpha = 0.14f))
                .border(1.dp, CyberCyanBorder, CircleShape),
          ) {
            Box(
              modifier = Modifier.size(11.dp).clip(CircleShape).background(CyberCyan)
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "All Directions",
            fontFamily = CyberBodyFont,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Medium,
            color = CyberTextMuted,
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
        .clip(RoundedCornerShape(4.dp))
        .background(Color(0xFF0A172D))
        .padding(vertical = 7.dp, horizontal = 4.dp),
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      listOf(leftIcon, rightIcon).forEach { ic ->
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(21.dp)
              .clip(CircleShape)
              .background(CyberCyan.copy(alpha = 0.16f))
              .border(0.9.dp, CyberCyanBorder, CircleShape),
        ) {
          Icon(
            imageVector = ic,
            contentDescription = null,
            tint = CyberText,
            modifier = Modifier.size(13.dp),
          )
        }
      }
    }
    Spacer(modifier = Modifier.height(5.dp))
    Text(
      text = label,
      fontFamily = CyberBodyFont,
      fontSize = 9.sp,
      fontWeight = FontWeight.Medium,
      color = CyberTextMuted,
      maxLines = 1,
    )
  }
}

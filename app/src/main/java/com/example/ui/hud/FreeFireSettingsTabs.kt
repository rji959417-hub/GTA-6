package com.example.ui.hud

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.state.CameraDistanceMode
import com.example.game.state.HudSnapshot
import com.example.game.state.TimeOfDayPreset
import com.example.game.state.WeatherMode
import com.example.game.voice.VoiceChatUiState
import com.example.ui.theme.TacticalCondensedFontFamily

@Composable
internal fun InMatchDetailTabContent(
  subTab: InMatchSubTab,
  data: FreeFireSettingsData,
  hud: HudSnapshot,
  onUpdate: (FreeFireSettingsData) -> Unit,
  onSelectCameraMode: (CameraDistanceMode) -> Unit,
  onResetSensitivity: () -> Unit,
) {
  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 6.dp, bottom = 8.dp),
  ) {
    when (subTab) {
      InMatchSubTab.HUD -> Unit
      InMatchSubTab.CONTROLS -> {
        SettingsSegmentedRow(
          title = "Aim Precision",
          options = listOf("Default", "Precise on Scope", "Full Control"),
          selected = data.aimPrecision,
          onSelect = { onUpdate(data.copy(aimPrecision = it)) },
        )
        SettingsSegmentedRow(
          title = "Left Fire Button",
          options = listOf("Always", "Scope Only"),
          selected = data.leftFireButton,
          onSelect = { onUpdate(data.copy(leftFireButton = it)) },
        )
        SettingsToggleRow(
          title = "Quick Weapon Switch",
          enabled = data.quickWeaponSwitch,
          onToggle = { onUpdate(data.copy(quickWeaponSwitch = it)) },
        )
        SettingsToggleRow(
          title = "Auto Sprint",
          enabled = data.autoSprint,
          onToggle = { onUpdate(data.copy(autoSprint = it)) },
        )
        SettingsSegmentedRow(
          title = "Camera Distance",
          options = listOf("STANDARD", "CLOSE", "WIDE"),
          selected = hud.cameraMode.name,
          onSelect = { name ->
            CameraDistanceMode.entries.firstOrNull { it.name == name }?.let(onSelectCameraMode)
          },
        )
      }
      InMatchSubTab.INFORMATION -> {
        SettingsSegmentedRow(
          title = "Crosshair Type",
          options = listOf("Classic", "New"),
          selected = data.crosshairType,
          onSelect = { onUpdate(data.copy(crosshairType = it)) },
        )
        SettingsSegmentedRow(
          title = "Hitmarker",
          options = listOf("Classic", "New"),
          selected = data.hitmarkerStyle,
          onSelect = { onUpdate(data.copy(hitmarkerStyle = it)) },
        )
        SettingsSegmentedRow(
          title = "Damage Indicator",
          options = listOf("Classic", "New"),
          selected = data.damageIndicator,
          onSelect = { onUpdate(data.copy(damageIndicator = it)) },
        )
        SettingsToggleRow(
          title = "Free Look",
          enabled = data.freeLook,
          onToggle = { onUpdate(data.copy(freeLook = it)) },
        )
        SettingsSegmentedRow(
          title = "Minimap",
          options = listOf("Rotating", "North Up"),
          selected = data.minimapRotation,
          onSelect = { onUpdate(data.copy(minimapRotation = it)) },
        )
      }
      InMatchSubTab.SENSITIVITY -> {
        SettingsSliderRow("General", data.generalSens) { onUpdate(data.copy(generalSens = it)) }
        SettingsSliderRow("Red Dot", data.redDotSens) { onUpdate(data.copy(redDotSens = it)) }
        SettingsSliderRow("2x Scope", data.scope2xSens) { onUpdate(data.copy(scope2xSens = it)) }
        SettingsSliderRow("4x Scope", data.scope4xSens) { onUpdate(data.copy(scope4xSens = it)) }
        SettingsSliderRow("Sniper Scope", data.sniperSens) { onUpdate(data.copy(sniperSens = it)) }
        SettingsSliderRow("Free Look", data.freeLookSens) { onUpdate(data.copy(freeLookSens = it)) }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          Box(
            modifier =
              Modifier.clip(RoundedCornerShape(2.dp))
                .background(SettingsGoldAmber)
                .clickable(onClick = onResetSensitivity)
                .padding(horizontal = 18.dp, vertical = 7.dp),
          ) {
            Text(
              text = "RESET",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.ExtraBold,
              fontSize = 11.sp,
              color = Color(0xFF141414),
            )
          }
        }
      }
      InMatchSubTab.AUTO_PICKUP -> {
        SettingsToggleRow("Weapons", data.autoPickupWeapons) { onUpdate(data.copy(autoPickupWeapons = it)) }
        SettingsToggleRow("Armor & Backpacks", data.autoPickupArmor) { onUpdate(data.copy(autoPickupArmor = it)) }
        SettingsToggleRow("Medkits", data.autoPickupMedkits) { onUpdate(data.copy(autoPickupMedkits = it)) }
        SettingsToggleRow("Ammo", data.autoPickupAmmo) { onUpdate(data.copy(autoPickupAmmo = it)) }
        SettingsToggleRow("Gloo Wall", data.autoPickupGloo) { onUpdate(data.copy(autoPickupGloo = it)) }
        SettingsSegmentedRow(
          title = "Auto-Pickup Speed",
          options = listOf("Default", "Fast"),
          selected = data.autoPickupSpeed,
          onSelect = { onUpdate(data.copy(autoPickupSpeed = it)) },
        )
      }
      InMatchSubTab.VIBRATION -> {
        SettingsToggleRow("Vibration", data.vibrationMaster) { onUpdate(data.copy(vibrationMaster = it)) }
        SettingsToggleRow("Gunshot Haptics", data.vibrationGunshot) { onUpdate(data.copy(vibrationGunshot = it)) }
        SettingsToggleRow("Damage Impact", data.vibrationDamage) { onUpdate(data.copy(vibrationDamage = it)) }
        SettingsToggleRow("Vehicle & Drift", data.vibrationVehicle) { onUpdate(data.copy(vibrationVehicle = it)) }
      }
    }
  }
}

@Composable
internal fun LeftSectionPageContent(
  section: FreeFireSettingsSection,
  data: FreeFireSettingsData,
  hud: HudSnapshot,
  voiceState: VoiceChatUiState,
  displayName: String,
  playerUidLabel: String,
  onUpdate: (FreeFireSettingsData) -> Unit,
  onSelectTimePreset: (TimeOfDayPreset) -> Unit,
  onSelectWeatherMode: (WeatherMode) -> Unit,
  onToggleAudioMute: () -> Unit,
  onToggleMicMute: () -> Unit,
  onToggleSpeakerMute: () -> Unit,
  onResetAllSettings: () -> Unit,
) {
  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 6.dp, bottom = 8.dp),
  ) {
    SettingsSectionHeaderBanner(section.label)
    when (section) {
      FreeFireSettingsSection.IN_MATCH -> Unit
      FreeFireSettingsSection.DISPLAY -> {
        SettingsSegmentedRow(
          title = "Graphics",
          options = listOf("Smooth", "Standard", "Ultra", "Max"),
          selected = data.graphicsQuality,
          onSelect = { onUpdate(data.copy(graphicsQuality = it)) },
        )
        SettingsSegmentedRow(
          title = "High FPS",
          options = listOf("Normal", "High"),
          selected = data.highFpsMode,
          onSelect = { onUpdate(data.copy(highFpsMode = it)) },
        )
        SettingsSegmentedRow(
          title = "Lobby & World Lighting",
          options = listOf("SUNSET", "DAYLIGHT", "NEON_NIGHT"),
          selected = hud.timePreset.name,
          onSelect = { name ->
            TimeOfDayPreset.entries.firstOrNull { it.name == name }?.let(onSelectTimePreset)
          },
        )
        SettingsSegmentedRow(
          title = "Weather Mode",
          options = WeatherMode.entries.map { it.name },
          selected = hud.weatherMode.name,
          onSelect = { name ->
            WeatherMode.entries.firstOrNull { it.name == name }?.let(onSelectWeatherMode)
          },
        )
      }
      FreeFireSettingsSection.SOUND -> {
        SettingsToggleRow(
          title = "Master Sound Effects",
          enabled = !hud.isMuted,
          onToggle = { desiredOn ->
            if (desiredOn == hud.isMuted) onToggleAudioMute()
          },
        )
        SettingsToggleRow(
          title = "Voice Chat Microphone",
          enabled = !voiceState.isMicMuted,
          onToggle = { desiredOn ->
            if (desiredOn == voiceState.isMicMuted) onToggleMicMute()
          },
        )
        SettingsToggleRow(
          title = "Voice Chat Speaker",
          enabled = !voiceState.isSpeakerMuted,
          onToggle = { desiredOn ->
            if (desiredOn == voiceState.isSpeakerMuted) onToggleSpeakerMute()
          },
        )
      }
      FreeFireSettingsSection.RECORDING -> {
        SettingsToggleRow("Replay", data.replayEnabled) { onUpdate(data.copy(replayEnabled = it)) }
        SettingsToggleRow("Highlight Moments", data.highlightsEnabled) { onUpdate(data.copy(highlightsEnabled = it)) }
        SettingsToggleRow("Record Voice Audio", data.recordVoiceEnabled) { onUpdate(data.copy(recordVoiceEnabled = it)) }
      }
      FreeFireSettingsSection.NOTIFICATION -> {
        SettingsToggleRow("Team Invites", data.notifyTeamInvites) { onUpdate(data.copy(notifyTeamInvites = it)) }
        SettingsToggleRow("Friend Online Alerts", data.notifyFriendsOnline) { onUpdate(data.copy(notifyFriendsOnline = it)) }
        SettingsToggleRow("Booyah Pass & Events", data.notifyEvents) { onUpdate(data.copy(notifyEvents = it)) }
      }
      FreeFireSettingsSection.ACCOUNT_BASIC -> {
        SettingsInfoRow("Nickname", displayName)
        SettingsInfoRow("UID", playerUidLabel)
        SettingsInfoRow("Region", "INDIA")
        SettingsInfoRow("Settings Sync", "LOCAL SAVED · AUTO")
        Spacer(modifier = Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          Box(
            modifier =
              Modifier.clip(RoundedCornerShape(2.dp))
                .background(SettingsGoldAmber)
                .clickable(onClick = onResetAllSettings)
                .padding(horizontal = 18.dp, vertical = 7.dp),
          ) {
            Text(
              text = "RESET ALL SETTINGS",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.ExtraBold,
              fontSize = 11.sp,
              color = Color(0xFF141414),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsSectionHeaderBanner(title: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .background(Color(0x66151924))
        .border(0.7.dp, Color(0x33FFFFFF))
        .padding(horizontal = 12.dp, vertical = 7.dp),
  ) {
    Box(modifier = Modifier.width(3.dp).height(14.dp).background(SettingsGoldAmber))
    Spacer(modifier = Modifier.width(8.dp))
    Text(
      text = title,
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.ExtraBold,
      fontSize = 13.sp,
      letterSpacing = 0.7.sp,
      color = Color(0xFFF3F6FA),
    )
  }
}

@Composable
private fun SettingsSegmentedRow(
  title: String,
  options: List<String>,
  selected: String,
  onSelect: (String) -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(2.dp))
        .background(Color(0x99181D29))
        .border(0.6.dp, Color(0x28FFFFFF), RoundedCornerShape(2.dp))
        .padding(horizontal = 12.dp, vertical = 8.dp),
  ) {
    Text(
      text = title,
      fontSize = 11.5.sp,
      fontWeight = FontWeight.SemiBold,
      color = Color(0xFFEDF1F7),
      modifier = Modifier.weight(0.38f),
    )
    Row(
      horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
      modifier = Modifier.weight(0.62f),
    ) {
      options.forEach { opt ->
        val isSel = opt == selected
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.clip(RoundedCornerShape(2.dp))
              .background(if (isSel) SettingsGoldAmber else Color(0xAA252B3B))
              .border(
                0.7.dp,
                if (isSel) SettingsHudYellow else Color(0x44FFFFFF),
                RoundedCornerShape(2.dp),
              )
              .clickable { onSelect(opt) }
              .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
          Text(
            text = opt.replace('_', ' '),
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = if (isSel) Color(0xFF121212) else Color(0xFFDCE2EE),
          )
        }
      }
    }
  }
}

@Composable
private fun SettingsToggleRow(
  title: String,
  enabled: Boolean,
  onToggle: (Boolean) -> Unit,
) {
  SettingsSegmentedRow(
    title = title,
    options = listOf("Off", "On"),
    selected = if (enabled) "On" else "Off",
    onSelect = { onToggle(it == "On") },
  )
}

@Composable
private fun SettingsSliderRow(
  title: String,
  value: Int,
  onChange: (Int) -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(2.dp))
        .background(Color(0x99181D29))
        .border(0.6.dp, Color(0x28FFFFFF), RoundedCornerShape(2.dp))
        .padding(horizontal = 12.dp, vertical = 4.dp),
  ) {
    Text(
      text = title,
      fontSize = 11.5.sp,
      fontWeight = FontWeight.SemiBold,
      color = Color(0xFFEDF1F7),
      modifier = Modifier.width(105.dp),
    )
    Slider(
      value = value.toFloat(),
      onValueChange = { onChange(it.toInt().coerceIn(0, 200)) },
      valueRange = 0f..200f,
      colors =
        SliderDefaults.colors(
          thumbColor = SettingsHudYellow,
          activeTrackColor = SettingsGoldAmber,
          inactiveTrackColor = Color(0xFF394050),
        ),
      modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
    )
    Text(
      text = "$value",
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.ExtraBold,
      fontSize = 12.sp,
      color = SettingsGoldAmber,
      modifier = Modifier.width(34.dp),
    )
  }
}

@Composable
private fun SettingsInfoRow(label: String, value: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(2.dp))
        .background(Color(0x99181D29))
        .border(0.6.dp, Color(0x28FFFFFF), RoundedCornerShape(2.dp))
        .padding(horizontal = 12.dp, vertical = 9.dp),
  ) {
    Text(
      text = label,
      fontSize = 11.5.sp,
      fontWeight = FontWeight.SemiBold,
      color = Color(0xFFBFC7D6),
    )
    Text(
      text = value,
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.Bold,
      fontSize = 11.5.sp,
      color = Color(0xFFF3F6FA),
    )
  }
}

package com.example.ui.hud

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.state.CameraDistanceMode
import com.example.game.state.HudSnapshot
import com.example.game.voice.VoiceChatUiState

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
    verticalArrangement = Arrangement.spacedBy(7.dp),
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 6.dp, bottom = 10.dp),
  ) {
    when (subTab) {
      InMatchSubTab.HUD, InMatchSubTab.CONTROLS, InMatchSubTab.INFORMATION, InMatchSubTab.AUTO_PICKUP -> Unit
      InMatchSubTab.SENSITIVITY -> {
        CyberSectionHeader("Aim Speed")
        CyberHexSliderRow("Base Aim", data.generalSens, maxValue = 200, testTagPrefix = "sens_general", onValueChange = {
          onUpdate(data.copy(generalSens = it))
        })
        CyberHexSliderRow("Reflex Sight", data.redDotSens, maxValue = 200, testTagPrefix = "sens_red_dot", onValueChange = {
          onUpdate(data.copy(redDotSens = it))
        })
        CyberHexSliderRow("2x Scope", data.scope2xSens, maxValue = 200, testTagPrefix = "sens_2x", onValueChange = {
          onUpdate(data.copy(scope2xSens = it))
        })
        CyberHexSliderRow("4x Scope", data.scope4xSens, maxValue = 200, testTagPrefix = "sens_4x", onValueChange = {
          onUpdate(data.copy(scope4xSens = it))
        })
        CyberHexSliderRow("Sniper Scope", data.sniperSens, maxValue = 200, testTagPrefix = "sens_sniper", onValueChange = {
          onUpdate(data.copy(sniperSens = it))
        })
        CyberHexSliderRow("Free Look", data.freeLookSens, maxValue = 200, testTagPrefix = "sens_free_look", onValueChange = {
          onUpdate(data.copy(freeLookSens = it))
        })
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
          horizontalArrangement = Arrangement.End,
        ) {
          CyberActionButton(
            label = "Reset",
            onClick = onResetSensitivity,
            accentColor = CyberCyan,
            filled = false,
            testTagName = "sens_reset_button",
          )
        }
      }
      InMatchSubTab.VIBRATION -> {
        CyberSectionHeader("Haptics")
        CyberSwitchRow("Haptics", data.vibrationMaster, testTagName = "vib_master") {
          onUpdate(data.copy(vibrationMaster = it))
        }
        CyberSwitchRow("Gunfire", data.vibrationGunshot, testTagName = "vib_gunshot") {
          onUpdate(data.copy(vibrationGunshot = it))
        }
        CyberSwitchRow("Hit Feedback", data.vibrationDamage, testTagName = "vib_damage") {
          onUpdate(data.copy(vibrationDamage = it))
        }
        CyberSwitchRow("Vehicles", data.vibrationVehicle, testTagName = "vib_vehicle") {
          onUpdate(data.copy(vibrationVehicle = it))
        }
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
  onToggleAudioMute: () -> Unit,
  onToggleMicMute: () -> Unit,
  onToggleSpeakerMute: () -> Unit,
  onResetAllSettings: () -> Unit,
) {
  Column(
    verticalArrangement = Arrangement.spacedBy(7.dp),
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 6.dp, bottom = 10.dp),
  ) {
    CyberSectionHeader(section.label)
    when (section) {
      FreeFireSettingsSection.IN_MATCH,
      FreeFireSettingsSection.DISPLAY,
      FreeFireSettingsSection.SOUND,
      FreeFireSettingsSection.NOTIFICATION,
      FreeFireSettingsSection.ACCOUNT_BASIC -> Unit
      FreeFireSettingsSection.RECORDING -> {
        CyberSwitchRow("Match Replay", data.replayEnabled, testTagName = "rec_replay") {
          onUpdate(data.copy(replayEnabled = it))
        }
        CyberSwitchRow("Auto Clips", data.highlightsEnabled, testTagName = "rec_highlights") {
          onUpdate(data.copy(highlightsEnabled = it))
        }
        CyberSwitchRow("Record Voice", data.recordVoiceEnabled, testTagName = "rec_voice") {
          onUpdate(data.copy(recordVoiceEnabled = it))
        }
      }
    }
  }
}

@Composable
internal fun CyberSwitchRow(
  title: String,
  enabled: Boolean,
  testTagName: String = "",
  onToggle: (Boolean) -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier =
      Modifier.fillMaxWidth()
        .cyberGlassPanel(cutPx = 10f)
        .padding(horizontal = 12.dp, vertical = 7.dp),
  ) {
    Text(
      text = title,
      fontFamily = CyberBodyFont,
      fontWeight = FontWeight.SemiBold,
      fontSize = 12.5.sp,
      color = CyberText,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f).padding(end = 10.dp),
    )
    CyberToggleSwitch(
      checked = enabled,
      onCheckedChange = onToggle,
      testTagName = testTagName,
    )
  }
}

package com.example.ui.hud

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.game.audio.CombatSfxEvent

@Composable
internal fun FreeFireSoundTab(
  data: FreeFireSettingsData,
  onUpdate: (FreeFireSettingsData) -> Unit,
  onResetSound: () -> Unit,
  onPlaySoundPreview: (CombatSfxEvent) -> Unit = {},
  onSendQuickMessage: (String) -> Unit = {},
) {
  val scrollState = rememberScrollState()
  var activeHelpId by remember { mutableStateOf<String?>(null) }
  var isQuickMessagesOpen by remember { mutableStateOf(false) }

  Column(modifier = Modifier.fillMaxSize().testTag("sound_tab_root")) {
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
          Modifier.fillMaxSize()
            .verticalScroll(scrollState)
            .padding(top = 4.dp, bottom = 14.dp),
      ) {
        // 1. Game Audio
        CyberSectionHeader("Audio")

        CyberHexSliderRow(
          title = "Master",
          value = data.masterVolume,
          maxValue = 100,
          testTagPrefix = "snd_master",
          onValueChange = { next -> onUpdate(data.copy(masterVolume = next.coerceIn(0, 100))) },
        )

        CyberHexSliderRow(
          title = "Effects",
          value = data.effectsVolume,
          maxValue = 100,
          testTagPrefix = "snd_effects",
          onValueChange = { next -> onUpdate(data.copy(effectsVolume = next.coerceIn(0, 100))) },
        )

        CyberHexSliderRow(
          title = "Ambient",
          value = data.ambientVolume,
          maxValue = 100,
          testTagPrefix = "snd_ambient",
          onValueChange = { next -> onUpdate(data.copy(ambientVolume = next.coerceIn(0, 100))) },
        )

        CyberHexSliderRow(
          title = "Music",
          value = data.musicVolume,
          maxValue = 100,
          testTagPrefix = "snd_music",
          onValueChange = { next -> onUpdate(data.copy(musicVolume = next.coerceIn(0, 100))) },
        )

        CyberHexSliderRow(
          title = "Sound Effects",
          value = data.sfxVolume,
          maxValue = 100,
          testTagPrefix = "snd_sfx",
          onValueChange = { next ->
            onUpdate(data.copy(sfxVolume = next.coerceIn(0, 100)))
            onPlaySoundPreview(CombatSfxEvent.GUN_LIGHT)
          },
        )

        CyberHexSliderRow(
          title = "Elimination Streak Notification",
          value = data.eliminationStreakVolume,
          maxValue = 100,
          testTagPrefix = "snd_streak",
          onValueChange = { next ->
            onUpdate(data.copy(eliminationStreakVolume = next.coerceIn(0, 100)))
            onPlaySoundPreview(CombatSfxEvent.ELIMINATION_STREAK)
          },
        )

        SoundToggleRow(
          title = "Character Voices",
          enabled = data.characterVoicesEnabled,
          showHelpIcon = false,
          showHelpBanner = false,
          helpText = "",
          onToggleHelp = {},
          testTagPrefix = "snd_char_voices",
          onToggle = { enabled ->
            onUpdate(data.copy(characterVoicesEnabled = enabled))
            if (enabled) onPlaySoundPreview(CombatSfxEvent.CHARACTER_VOICE)
          },
        )

        SoundToggleRow(
          title = "Only my emote sounds",
          enabled = data.playMyEmoteSoundsOnly,
          showHelpIcon = false,
          showHelpBanner = false,
          helpText = "",
          onToggleHelp = {},
          testTagPrefix = "snd_my_emote_only",
          onToggle = { enabled ->
            onUpdate(data.copy(playMyEmoteSoundsOnly = enabled))
            onPlaySoundPreview(CombatSfxEvent.EMOTE_LOCAL)
          },
        )

        Spacer(modifier = Modifier.height(2.dp))

        // 2. Voice Comms
        CyberSectionHeader("Voice Comms")

        SoundToggleRow(
          title = "Push to Talk",
          enabled = data.pushToTalkEnabled,
          showHelpIcon = true,
          showHelpBanner = activeHelpId == "ptt",
          helpText =
            "When On, your in-match Mic stays muted until you press and hold the Mic button on screen (release to mute automatically).",
          onToggleHelp = { activeHelpId = if (activeHelpId == "ptt") null else "ptt" },
          testTagPrefix = "snd_ptt",
          onToggle = { enabled -> onUpdate(data.copy(pushToTalkEnabled = enabled)) },
        )

        CyberHexSliderRow(
          title = "Mic Volume",
          value = data.voiceVolume,
          maxValue = 100,
          testTagPrefix = "snd_voice",
          onValueChange = { next -> onUpdate(data.copy(voiceVolume = next.coerceIn(0, 100))) },
        )

        SoundToggleRow(
          title = "Keep voice on in background",
          enabled = data.activeInDeviceBackground,
          showHelpIcon = true,
          showHelpBanner = activeHelpId == "bg_voice",
          helpText =
            "When On, squad voice comms stay active if you switch away or lock your screen briefly. Turn Off to pause audio in background.",
          onToggleHelp = { activeHelpId = if (activeHelpId == "bg_voice") null else "bg_voice" },
          testTagPrefix = "snd_bg_active",
          onToggle = { enabled -> onUpdate(data.copy(activeInDeviceBackground = enabled)) },
        )

        SoundToggleRow(
          title = "Auto-mute low-rated players",
          enabled = data.blockLowBehaviorPlayers,
          showHelpIcon = false,
          showHelpBanner = false,
          helpText = "",
          onToggleHelp = {},
          testTagPrefix = "snd_block_low_beh",
          onToggle = { enabled -> onUpdate(data.copy(blockLowBehaviorPlayers = enabled)) },
        )
      }

      if (scrollState.canScrollForward) {
        Icon(
          imageVector = Icons.Filled.KeyboardArrowDown,
          contentDescription = "Scroll down",
          tint = CyberCyan,
          modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 1.dp).size(22.dp),
        )
      }
    }

    // Bottom pinned bar: Reset + Quick Comms
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .size(32.dp)
            .cyberGlassPanel(cutPx = 8f)
            .clickable(onClick = onResetSound)
            .testTag("sound_reset_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Refresh,
          contentDescription = "Reset Audio Settings",
          tint = CyberCyan,
          modifier = Modifier.size(16.dp),
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier =
          Modifier.height(34.dp)
            .cyberGlassPanel(cutPx = 10f, fillColor = CyberCyan.copy(alpha = 0.22f))
            .clickable { isQuickMessagesOpen = true }
            .padding(horizontal = 16.dp)
            .testTag("sound_quick_messages_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.Chat,
          contentDescription = null,
          tint = CyberCyan,
          modifier = Modifier.size(14.dp),
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
          text = "Quick Comms",
          fontFamily = CyberTitleFont,
          fontWeight = FontWeight.Bold,
          fontSize = 10.5.sp,
          letterSpacing = 0.7.sp,
          color = CyberText,
        )
      }
    }
  }

  if (isQuickMessagesOpen) {
    QuickMessagesEditorDialog(
      messages = data.quickMessages,
      onSave = { updatedMsgs ->
        onUpdate(data.copy(quickMessages = updatedMsgs))
        isQuickMessagesOpen = false
      },
      onTestSend = { msg ->
        onPlaySoundPreview(CombatSfxEvent.CHARACTER_VOICE)
        onSendQuickMessage(msg)
      },
      onResetDefaults = {
        onUpdate(data.copy(quickMessages = FreeFireSettingsData.DEFAULT_QUICK_MESSAGES))
      },
      onClose = { isQuickMessagesOpen = false },
    )
  }
}

@Composable
private fun SoundToggleRow(
  title: String,
  enabled: Boolean,
  showHelpIcon: Boolean,
  showHelpBanner: Boolean,
  helpText: String,
  onToggleHelp: () -> Unit,
  testTagPrefix: String,
  onToggle: (Boolean) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxWidth()
          .cyberGlassPanel(cutPx = 10f)
          .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
      Text(
        text = title,
        fontFamily = CyberBodyFont,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = CyberText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      if (showHelpIcon) {
        SoundHelpBadge(onClick = onToggleHelp)
        Spacer(modifier = Modifier.width(8.dp))
      }
      CyberToggleSwitch(
        checked = enabled,
        onCheckedChange = onToggle,
        testTagName = testTagPrefix,
      )
    }

    AnimatedVisibility(visible = showHelpBanner) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .cyberGlassPanel(cutPx = 8f, fillColor = Color(0xDC061329))
            .padding(horizontal = 10.dp, vertical = 6.dp),
      ) {
        Text(
          text = helpText,
          fontFamily = CyberBodyFont,
          fontSize = 11.sp,
          color = CyberTextMuted,
          lineHeight = 14.sp,
        )
      }
    }
  }
}

@Composable
private fun SoundHelpBadge(onClick: () -> Unit) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(18.dp)
        .clip(RoundedCornerShape(4.dp))
        .background(CyberCyan.copy(alpha = 0.20f))
        .border(0.8.dp, CyberCyan.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
        .clickable(onClick = onClick),
  ) {
    Text(
      text = "?",
      fontFamily = CyberTitleFont,
      fontWeight = FontWeight.Bold,
      fontSize = 9.5.sp,
      color = CyberCyan,
    )
  }
}

@Composable
private fun QuickMessagesEditorDialog(
  messages: List<String>,
  onSave: (List<String>) -> Unit,
  onTestSend: (String) -> Unit,
  onResetDefaults: () -> Unit,
  onClose: () -> Unit,
) {
  var workingList by remember(messages) { mutableStateOf(messages.ifEmpty { FreeFireSettingsData.DEFAULT_QUICK_MESSAGES }) }
  var customDraft by remember { mutableStateOf("") }

  Dialog(
    onDismissRequest = onClose,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier =
        Modifier.widthIn(max = 520.dp)
          .fillMaxWidth(0.86f)
          .cyberGlassPanel(cutPx = 14f, fillColor = Color(0xEE071326))
          .padding(14.dp)
          .testTag("quick_messages_dialog"),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Box(modifier = Modifier.width(3.dp).height(16.dp).background(CyberCyan))
          Text(
            text = "Quick Comms",
            fontFamily = CyberTitleFont,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            letterSpacing = 1.sp,
            color = CyberCyan,
          )
        }
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(28.dp)
              .cyberGlassPanel(cutPx = 6f)
              .clickable(onClick = onClose),
        ) {
          Icon(Icons.Filled.Close, contentDescription = "Close Quick Comms", tint = CyberText, modifier = Modifier.size(16.dp))
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedTextField(
          value = customDraft,
          onValueChange = { customDraft = it.take(36) },
          singleLine = true,
          placeholder = {
            Text(
              "Add custom squad message...",
              fontFamily = CyberBodyFont,
              fontSize = 12.sp,
              color = CyberTextMuted,
            )
          },
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedTextColor = CyberText,
              unfocusedTextColor = CyberText,
              focusedBorderColor = CyberCyan,
              unfocusedBorderColor = CyberCyanBorder,
            ),
          modifier = Modifier.weight(1f),
        )
        CyberActionButton(
          label = "Add",
          onClick = {
            val cleaned = customDraft.trim()
            if (cleaned.isNotEmpty() && cleaned !in workingList && workingList.size < 10) {
              workingList = workingList + cleaned
              customDraft = ""
            }
          },
          accentColor = CyberCyan,
          filled = true,
          modifier = Modifier.height(40.dp),
        )
      }

      Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth().heightIn(max = 175.dp).verticalScroll(rememberScrollState()),
      ) {
        workingList.forEachIndexed { idx, msg ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier =
              Modifier.fillMaxWidth()
                .cyberGlassPanel(cutPx = 7f, fillColor = Color(0xBB0A1830))
                .padding(horizontal = 8.dp, vertical = 5.dp),
          ) {
            Text(
              text = "${idx + 1}.",
              fontFamily = CyberTitleFont,
              fontWeight = FontWeight.Bold,
              fontSize = 10.sp,
              color = CyberCyan,
              modifier = Modifier.width(20.dp),
            )
            Text(
              text = msg,
              fontFamily = CyberBodyFont,
              fontSize = 12.sp,
              fontWeight = FontWeight.Medium,
              color = CyberText,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Icon(
              imageVector = Icons.Filled.PlayArrow,
              contentDescription = "Test $msg",
              tint = CyberCyan,
              modifier = Modifier.size(18.dp).clickable { onTestSend(msg) },
            )
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Send,
              contentDescription = "Send $msg",
              tint = Color(0xFF42F5B3),
              modifier = Modifier.size(16.dp).clickable { onTestSend(msg) },
            )
            if (idx > 0) {
              Icon(
                imageVector = Icons.Filled.ArrowUpward,
                contentDescription = "Move Up",
                tint = CyberTextMuted,
                modifier =
                  Modifier.size(16.dp).clickable {
                    val m = workingList.toMutableList()
                    val item = m.removeAt(idx)
                    m.add(idx - 1, item)
                    workingList = m
                  },
              )
            }
            if (idx < workingList.lastIndex) {
              Icon(
                imageVector = Icons.Filled.ArrowDownward,
                contentDescription = "Move Down",
                tint = CyberTextMuted,
                modifier =
                  Modifier.size(16.dp).clickable {
                    val m = workingList.toMutableList()
                    val item = m.removeAt(idx)
                    m.add(idx + 1, item)
                    workingList = m
                  },
              )
            }
            if (workingList.size > 1) {
              Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = "Remove $msg",
                tint = CyberMagenta,
                modifier =
                  Modifier.size(16.dp).clickable {
                    workingList = workingList.filterIndexed { i, _ -> i != idx }
                  },
              )
            }
          }
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
      ) {
        FreeFireSettingsData.PRESET_QUICK_MESSAGES.filter { it !in workingList }.take(4).forEach { preset ->
          Box(
            modifier =
              Modifier.clip(RoundedCornerShape(50))
                .background(CyberCyan.copy(alpha = 0.14f))
                .border(0.7.dp, CyberCyanBorder, RoundedCornerShape(50))
                .clickable {
                  if (workingList.size < 10) workingList = workingList + preset
                }
                .padding(horizontal = 9.dp, vertical = 4.dp),
          ) {
            Text(text = "+ $preset", fontFamily = CyberBodyFont, fontSize = 10.sp, color = CyberText, maxLines = 1)
          }
        }
      }

      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
      ) {
        CyberActionButton(
          label = "Reset",
          onClick = {
            workingList = FreeFireSettingsData.DEFAULT_QUICK_MESSAGES
            onResetDefaults()
          },
          accentColor = CyberCyan,
          filled = false,
        )
        CyberActionButton(
          label = "Save",
          onClick = { onSave(workingList) },
          accentColor = CyberCyan,
          filled = true,
          testTagName = "quick_messages_save_button",
        )
      }
    }
  }
}

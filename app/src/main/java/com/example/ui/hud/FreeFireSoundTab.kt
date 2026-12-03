package com.example.ui.hud

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.game.audio.CombatSfxEvent
import com.example.ui.theme.TacticalCondensedFontFamily
import kotlin.math.roundToInt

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
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier =
          Modifier.fillMaxSize()
            .verticalScroll(scrollState)
            .padding(top = 4.dp, bottom = 14.dp),
      ) {
        // 1. GAME AUDIO
        SoundSectionHeader("GAME AUDIO")

        SoundSliderRow(
          title = "Music",
          value = data.musicVolume,
          testTagPrefix = "snd_music",
          onValueChange = { next ->
            onUpdate(data.copy(musicVolume = next.coerceIn(0, 100)))
          },
        )

        SoundSliderRow(
          title = "Sound Effects",
          value = data.sfxVolume,
          testTagPrefix = "snd_sfx",
          onValueChange = { next ->
            onUpdate(data.copy(sfxVolume = next.coerceIn(0, 100)))
            onPlaySoundPreview(CombatSfxEvent.GUN_LIGHT)
          },
        )

        SoundSliderRow(
          title = "Elimination Streak Notification",
          value = data.eliminationStreakVolume,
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
          onOptionDropdown = false,
          testTagPrefix = "snd_char_voices",
          onToggle = { enabled ->
            onUpdate(data.copy(characterVoicesEnabled = enabled))
            if (enabled) onPlaySoundPreview(CombatSfxEvent.CHARACTER_VOICE)
          },
        )

        SoundToggleRow(
          title = "Play my emote's sounds only",
          enabled = data.playMyEmoteSoundsOnly,
          showHelpIcon = false,
          showHelpBanner = false,
          helpText = "",
          onToggleHelp = {},
          onOptionDropdown = false,
          testTagPrefix = "snd_my_emote_only",
          onToggle = { enabled ->
            onUpdate(data.copy(playMyEmoteSoundsOnly = enabled))
            onPlaySoundPreview(CombatSfxEvent.EMOTE_LOCAL)
          },
        )

        Spacer(modifier = Modifier.height(3.dp))

        // 2. VOICE CHAT
        SoundSectionHeader("VOICE CHAT")

        SoundToggleRow(
          title = "Push to Talk",
          enabled = data.pushToTalkEnabled,
          showHelpIcon = true,
          showHelpBanner = activeHelpId == "ptt",
          helpText =
            "When On, your in-match Mic stays muted until you press and hold the Mic button on screen (release to mute automatically).",
          onToggleHelp = {
            activeHelpId = if (activeHelpId == "ptt") null else "ptt"
          },
          onOptionDropdown = true,
          testTagPrefix = "snd_ptt",
          onToggle = { enabled ->
            onUpdate(data.copy(pushToTalkEnabled = enabled))
          },
        )

        SoundSliderRow(
          title = "Voice",
          value = data.voiceVolume,
          testTagPrefix = "snd_voice",
          onValueChange = { next ->
            onUpdate(data.copy(voiceVolume = next.coerceIn(0, 100)))
          },
        )

        SoundToggleRow(
          title = "Active in Device Background",
          enabled = data.activeInDeviceBackground,
          showHelpIcon = true,
          showHelpBanner = activeHelpId == "bg_voice",
          helpText =
            "When On, squad voice chat and audio stay active if you switch away or lock your screen briefly. Turn Off to pause audio in background.",
          onToggleHelp = {
            activeHelpId = if (activeHelpId == "bg_voice") null else "bg_voice"
          },
          onOptionDropdown = false,
          testTagPrefix = "snd_bg_active",
          onToggle = { enabled ->
            onUpdate(data.copy(activeInDeviceBackground = enabled))
          },
        )

        SoundToggleRow(
          title = "Block players with low Behavior Rating by default",
          enabled = data.blockLowBehaviorPlayers,
          showHelpIcon = false,
          showHelpBanner = false,
          helpText = "",
          onToggleHelp = {},
          onOptionDropdown = false,
          testTagPrefix = "snd_block_low_beh",
          onToggle = { enabled ->
            onUpdate(data.copy(blockLowBehaviorPlayers = enabled))
          },
        )
      }

      if (scrollState.canScrollForward) {
        Icon(
          imageVector = Icons.Filled.KeyboardArrowDown,
          contentDescription = "Scroll down",
          tint = SettingsGoldAmber,
          modifier =
            Modifier.align(Alignment.BottomCenter)
              .padding(bottom = 1.dp)
              .size(22.dp),
        )
      }
    }

    // Bottom pinned bar matching screenshot: Left Reset (↻) + Right Gold "QUICK MESSAGES" button
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier =
        Modifier.fillMaxWidth()
          .padding(top = 6.dp, bottom = 2.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(30.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color(0x99181D28))
            .border(0.8.dp, Color(0x55FFFFFF), RoundedCornerShape(2.dp))
            .clickable(onClick = onResetSound)
            .testTag("sound_reset_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Refresh,
          contentDescription = "Reset Sound Settings",
          tint = Color(0xFFE4E9F2),
          modifier = Modifier.size(17.dp),
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier =
          Modifier.height(34.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(SettingsGoldAmber)
            .border(1.dp, Color(0xFFFFE270), RoundedCornerShape(2.dp))
            .clickable { isQuickMessagesOpen = true }
            .padding(horizontal = 18.dp)
            .testTag("sound_quick_messages_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.Chat,
          contentDescription = null,
          tint = Color(0xFF141414),
          modifier = Modifier.size(15.dp),
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
          text = "QUICK MESSAGES",
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = FontWeight.ExtraBold,
          fontSize = 12.sp,
          letterSpacing = 0.5.sp,
          color = Color(0xFF141414),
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
private fun SoundSectionHeader(title: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 2.dp),
  ) {
    Box(
      modifier = Modifier.width(3.dp).height(14.dp).background(SettingsGoldAmber),
    )
    Spacer(modifier = Modifier.width(7.dp))
    Text(
      text = title,
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.Bold,
      fontSize = 13.sp,
      letterSpacing = 0.6.sp,
      color = Color(0xFFF3F6FA),
    )
  }
}

@Composable
private fun SoundSliderRow(
  title: String,
  value: Int,
  testTagPrefix: String,
  onValueChange: (Int) -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .background(Color(0xB8181416), RoundedCornerShape(2.dp))
        .border(0.5.dp, Color(0x22FFFFFF), RoundedCornerShape(2.dp))
        .padding(horizontal = 10.dp, vertical = 6.dp),
  ) {
    Text(
      text = title,
      fontSize = 11.5.sp,
      fontWeight = FontWeight.Medium,
      color = Color(0xFFEDF1F7),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f).padding(end = 8.dp),
    )
    Text(
      text = "$value",
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.SemiBold,
      fontSize = 12.sp,
      color = Color(0xFFE7ECF4),
      modifier = Modifier.width(26.dp).testTag("${testTagPrefix}_value"),
    )
    Spacer(modifier = Modifier.width(4.dp))
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.width(248.dp),
    ) {
      // [-] Square Button
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(18.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color(0xFFE4E7EE))
            .clickable { onValueChange((value - 5).coerceIn(0, 100)) }
            .testTag("${testTagPrefix}_minus"),
      ) {
        Icon(
          imageVector = Icons.Filled.Remove,
          contentDescription = "Decrease $title",
          tint = Color(0xFF171A21),
          modifier = Modifier.size(13.dp),
        )
      }

      // Gold Slider Bar + Thumb matching Free Fire India UI
      var trackWidthPx by remember { mutableIntStateOf(1) }
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.weight(1f)
            .height(22.dp)
            .onSizeChanged { trackWidthPx = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) {
              detectTapGestures { offset ->
                val ratio = (offset.x / trackWidthPx.toFloat()).coerceIn(0f, 1f)
                onValueChange((ratio * 100f).roundToInt().coerceIn(0, 100))
              }
            }
            .pointerInput(Unit) {
              detectHorizontalDragGestures { change, _ ->
                change.consume()
                val ratio = (change.position.x / trackWidthPx.toFloat()).coerceIn(0f, 1f)
                onValueChange((ratio * 100f).roundToInt().coerceIn(0, 100))
              }
            }
            .testTag("${testTagPrefix}_slider"),
      ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(16.dp)) {
          val w = size.width
          val cy = size.height * 0.5f
          val trackH = 4.dp.toPx()
          val ratio = (value.coerceIn(0, 100) / 100f)
          val fillW = w * ratio

          // Inactive dark track
          drawRect(
            color = Color(0xFF525661),
            topLeft = Offset(0f, cy - trackH * 0.5f),
            size = Size(w, trackH),
          )
          // Active gold track
          if (fillW > 0f) {
            drawRect(
              color = SettingsGoldAmber,
              topLeft = Offset(0f, cy - trackH * 0.5f),
              size = Size(fillW, trackH),
            )
          }
          // Vertical grip handle thumb matching screenshot
          val thumbW = 8.dp.toPx()
          val thumbH = 12.dp.toPx()
          val tx = fillW.coerceIn(thumbW * 0.5f, (w - thumbW * 0.5f).coerceAtLeast(thumbW * 0.5f))
          drawRect(
            color = Color(0xFFF3F5FA),
            topLeft = Offset(tx - thumbW * 0.5f, cy - thumbH * 0.5f),
            size = Size(thumbW, thumbH),
          )
          drawRect(
            color = Color(0xFF282D38),
            topLeft = Offset(tx - 1.dp.toPx(), cy - thumbH * 0.25f),
            size = Size(2.dp.toPx(), thumbH * 0.5f),
          )
        }
      }

      // [+] Square Button
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(18.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(if (value < 100) Color(0xFFE4E7EE) else Color(0xFF5B606C))
            .clickable { onValueChange((value + 5).coerceIn(0, 100)) }
            .testTag("${testTagPrefix}_plus"),
      ) {
        Icon(
          imageVector = Icons.Filled.Add,
          contentDescription = "Increase $title",
          tint = Color(0xFF171A21),
          modifier = Modifier.size(13.dp),
        )
      }
    }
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
  onOptionDropdown: Boolean,
  testTagPrefix: String,
  onToggle: (Boolean) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxWidth()
          .background(Color(0xB8181416), RoundedCornerShape(2.dp))
          .border(0.5.dp, Color(0x22FFFFFF), RoundedCornerShape(2.dp))
          .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
      Text(
        text = title,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Medium,
        color = Color(0xFFEDF1F7),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      if (showHelpIcon) {
        SoundHelpBadge(onClick = onToggleHelp)
        Spacer(modifier = Modifier.width(8.dp))
      }
      Box(
        modifier =
          Modifier.width(128.dp)
            .border(0.8.dp, Color(0x66FFFFFF), RoundedCornerShape(1.5.dp))
            .background(Color(0xCC12141B), RoundedCornerShape(1.5.dp)),
      ) {
        Row(modifier = Modifier.fillMaxWidth().height(26.dp)) {
          // Off
          val offSel = !enabled
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.weight(1f)
                .fillMaxHeight()
                .background(if (offSel) Color(0xFFE7EAEF) else Color(0xFF141720))
                .clickable { onToggle(false) }
                .testTag("${testTagPrefix}_off"),
          ) {
            Text(
              text = "Off",
              fontSize = 10.5.sp,
              fontWeight = if (offSel) FontWeight.Bold else FontWeight.Medium,
              color = if (offSel) Color(0xFF1A1C22) else Color(0xFFDCE2EE),
            )
          }
          Box(modifier = Modifier.width(0.8.dp).fillMaxHeight().background(Color(0x55FFFFFF)))
          // On (with optional downward chevron for Push to Talk)
          val onSel = enabled
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier =
              Modifier.weight(1f)
                .fillMaxHeight()
                .background(if (onSel) Color(0xFFE7EAEF) else Color(0xFF141720))
                .clickable { onToggle(true) }
                .testTag("${testTagPrefix}_on"),
          ) {
            Text(
              text = "On",
              fontSize = 10.5.sp,
              fontWeight = if (onSel) FontWeight.Bold else FontWeight.Medium,
              color = if (onSel) Color(0xFF1A1C22) else Color(0xFFDCE2EE),
            )
            if (onOptionDropdown) {
              Spacer(modifier = Modifier.width(3.dp))
              Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = if (onSel) Color(0xFF1A1C22) else Color(0xFFB4BAC8),
                modifier = Modifier.size(12.dp),
              )
            }
          }
        }
      }
    }

    AnimatedVisibility(visible = showHelpBanner) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth()
            .background(Color(0xCC1E1A18), RoundedCornerShape(2.dp))
            .border(0.7.dp, SettingsGoldAmber.copy(alpha = 0.55f), RoundedCornerShape(2.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
      ) {
        Text(
          text = helpText,
          fontSize = 10.sp,
          color = Color(0xFFE3D5B8),
          lineHeight = 13.sp,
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
      Modifier.size(17.dp)
        .clip(RoundedCornerShape(2.dp))
        .background(Color(0xFF6B6E75))
        .clickable(onClick = onClick),
  ) {
    Text(
      text = "?",
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.ExtraBold,
      fontSize = 11.sp,
      color = Color(0xFF15171D),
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
          .clip(RoundedCornerShape(4.dp))
          .background(Color(0xF512151E))
          .border(1.2.dp, SettingsGoldAmber.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
          .padding(14.dp)
          .testTag("quick_messages_dialog"),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Box(modifier = Modifier.width(3.dp).height(16.dp).background(SettingsGoldAmber))
          Text(
            text = "QUICK MESSAGES",
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 15.sp,
            letterSpacing = 0.8.sp,
            color = SettingsGoldAmber,
          )
        }
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(28.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(Color(0xFF202533))
              .clickable(onClick = onClose),
        ) {
          Icon(Icons.Filled.Close, contentDescription = "Close Quick Messages", tint = Color(0xFFE7ECF4), modifier = Modifier.size(16.dp))
        }
      }

      // Add custom callout input
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedTextField(
          value = customDraft,
          onValueChange = { customDraft = it.take(36) },
          singleLine = true,
          placeholder = { Text("Add custom squad message...", fontSize = 11.sp, color = Color(0xFF8C94A4)) },
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedTextColor = Color(0xFFF3F6FA),
              unfocusedTextColor = Color(0xFFF3F6FA),
              focusedBorderColor = SettingsGoldAmber,
              unfocusedBorderColor = Color(0x44FFFFFF),
            ),
          modifier = Modifier.weight(1f),
        )
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.height(42.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(SettingsGoldAmber)
              .clickable {
                val cleaned = customDraft.trim()
                if (cleaned.isNotEmpty() && cleaned !in workingList && workingList.size < 10) {
                  workingList = workingList + cleaned
                  customDraft = ""
                }
              }
              .padding(horizontal = 14.dp),
        ) {
          Text("ADD", fontFamily = TacticalCondensedFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = Color(0xFF141414))
        }
      }

      // Active Quick Messages List (reorder, test play/send, remove)
      Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(max = 175.dp)
            .verticalScroll(rememberScrollState()),
      ) {
        workingList.forEachIndexed { idx, msg ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier =
              Modifier.fillMaxWidth()
                .background(Color(0xB81B202C), RoundedCornerShape(2.dp))
                .border(0.6.dp, Color(0x28FFFFFF), RoundedCornerShape(2.dp))
                .padding(horizontal = 8.dp, vertical = 5.dp),
          ) {
            Text(
              text = "${idx + 1}.",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = 11.sp,
              color = SettingsGoldAmber,
              modifier = Modifier.width(20.dp),
            )
            Text(
              text = msg,
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Medium,
              color = Color(0xFFEDF1F7),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Icon(
              imageVector = Icons.Filled.PlayArrow,
              contentDescription = "Test $msg",
              tint = SettingsGoldAmber,
              modifier =
                Modifier.size(18.dp)
                  .clickable { onTestSend(msg) },
            )
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Send,
              contentDescription = "Send $msg",
              tint = Color(0xFF7BE8B4),
              modifier =
                Modifier.size(16.dp)
                  .clickable { onTestSend(msg) },
            )
            if (idx > 0) {
              Icon(
                imageVector = Icons.Filled.ArrowUpward,
                contentDescription = "Move Up",
                tint = Color(0xFFC9D0DD),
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
                tint = Color(0xFFC9D0DD),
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
                tint = Color(0xFFFF7A7A),
                modifier =
                  Modifier.size(16.dp).clickable {
                    workingList = workingList.filterIndexed { i, _ -> i != idx }
                  },
              )
            }
          }
        }
      }

      // Preset Callouts quick add row
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
      ) {
        FreeFireSettingsData.PRESET_QUICK_MESSAGES.filter { it !in workingList }.take(4).forEach { preset ->
          Box(
            modifier =
              Modifier.clip(RoundedCornerShape(2.dp))
                .background(Color(0xFF202636))
                .border(0.6.dp, Color(0x44FFAA00), RoundedCornerShape(2.dp))
                .clickable {
                  if (workingList.size < 10) {
                    workingList = workingList + preset
                  }
                }
                .padding(horizontal = 8.dp, vertical = 4.dp),
          ) {
            Text(text = "+ $preset", fontSize = 9.5.sp, color = Color(0xFFE7D6AE), maxLines = 1)
          }
        }
      }

      // Footer actions: Reset + Save
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
      ) {
        Box(
          modifier =
            Modifier.clip(RoundedCornerShape(2.dp))
              .background(Color(0xFF252B3B))
              .border(0.8.dp, Color(0x44FFFFFF), RoundedCornerShape(2.dp))
              .clickable {
                workingList = FreeFireSettingsData.DEFAULT_QUICK_MESSAGES
                onResetDefaults()
              }
              .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
          Text("RESET", fontFamily = TacticalCondensedFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFFE7ECF4))
        }
        Box(
          modifier =
            Modifier.clip(RoundedCornerShape(2.dp))
              .background(SettingsGoldAmber)
              .clickable { onSave(workingList) }
              .padding(horizontal = 20.dp, vertical = 7.dp)
              .testTag("quick_messages_save_button"),
        ) {
          Text("SAVE", fontFamily = TacticalCondensedFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 11.5.sp, color = Color(0xFF141414))
        }
      }
    }
  }
}

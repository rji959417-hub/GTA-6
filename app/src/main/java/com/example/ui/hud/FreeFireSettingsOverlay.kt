package com.example.ui.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.audio.CombatSfxEvent
import com.example.game.state.CameraDistanceMode
import com.example.game.state.HudSnapshot
import com.example.game.state.TimeOfDayPreset
import com.example.game.state.WeatherMode
import com.example.game.voice.VoiceChatUiState
import com.example.ui.theme.TacticalCondensedFontFamily
import kotlinx.coroutines.delay

@Composable
fun FreeFireSettingsOverlay(
  settingsData: FreeFireSettingsData,
  hud: HudSnapshot,
  voiceState: VoiceChatUiState,
  accountDisplayName: String,
  permanentPlayerCode: String,
  onUpdateSettings: (FreeFireSettingsData) -> Unit,
  onSelectHudSlot: (Int) -> Unit,
  onOpenCustomHud: () -> Unit,
  onSelectCameraMode: (CameraDistanceMode) -> Unit,
  onSelectTimePreset: (TimeOfDayPreset) -> Unit,
  onSelectWeatherMode: (WeatherMode) -> Unit,
  onToggleAudioMute: () -> Unit,
  onToggleMicMute: () -> Unit,
  onToggleSpeakerMute: () -> Unit,
  onResetAllSettings: () -> Unit,
  onPlaySoundPreview: (CombatSfxEvent) -> Unit = {},
  onSendQuickMessage: (String) -> Unit = {},
  loginHistoryEntries: List<String> = emptyList(),
  onUploadSettingsSync: () -> String = { "Settings uploaded to backup" },
  onDownloadSettingsSync: () -> Pair<FreeFireSettingsData?, String> = { null to "No backup available" },
  onClearBrowserCache: () -> String = { "Browser cache cleared" },
  onReportNetworkIssues: () -> String = { "Network diagnostic logged" },
  onDeleteLocalAccount: () -> Unit = {},
  onClose: () -> Unit,
) {
  var activeSection by remember { mutableStateOf(FreeFireSettingsSection.IN_MATCH) }
  var activeInMatchTab by remember {
    mutableStateOf(if (hud.isPlaying) InMatchSubTab.CONTROLS else InMatchSubTab.HUD)
  }
  var switchToastText by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(switchToastText) {
    if (switchToastText != null) {
      delay(2200L)
      switchToastText = null
    }
  }

  val displayName = accountDisplayName.ifBlank { "NS☞RAFTAR√②" }
  val uidLabel = permanentPlayerCode.ifBlank { "1973973896" }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.horizontalGradient(
            0.0f to Color(0xF01C1314),
            0.35f to Color(0xEC131620),
            0.75f to Color(0xEA171820),
            1.0f to Color(0xF0201614),
          )
        )
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = {},
        )
        .let { m ->
          if (settingsData.notchScreenEnabled) m.windowInsetsPadding(WindowInsets.safeDrawing) else m
        }
        .testTag("freefire_settings_overlay"),
  ) {
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
      val compact = maxHeight <= 500.dp || maxWidth <= 950.dp
      val sidebarWidth = if (compact) 136.dp else 168.dp

      Column(modifier = Modifier.fillMaxSize()) {
        // -----------------------------------------------------------
        // TOP HEADER: SETTINGS + Diagonal Gold-Bordered Close 'X'
        // -----------------------------------------------------------
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.End,
          modifier = Modifier.fillMaxWidth().height(if (compact) 28.dp else 34.dp),
        ) {
          Text(
            text = "SETTINGS",
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 12.5.sp else 14.sp,
            letterSpacing = 0.8.sp,
            color = Color(0xFFF3F6FA),
          )
          Spacer(modifier = Modifier.width(12.dp))
          SettingsDiagonalCloseButton(
            onClick = onClose,
            modifier = Modifier.size(if (compact) 28.dp else 32.dp),
          )
        }

        // -----------------------------------------------------------
        // BODY: LEFT NAVIGATION RAIL + RIGHT CONTENT PANE
        // -----------------------------------------------------------
        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
        ) {
          // LEFT SIDEBAR
          Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier =
              Modifier.width(sidebarWidth)
                .fillMaxHeight()
                .padding(top = 2.dp, bottom = 4.dp),
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp)) {
              FreeFireSettingsSection.entries.forEach { section ->
                val isSelected = section == activeSection
                SettingsLeftNavItem(
                  label = section.label,
                  selected = isSelected,
                  compact = compact,
                  onClick = { activeSection = section },
                  testTagName = "settings_nav_${section.name.lowercase()}",
                )
              }
            }

            // Bottom-Left: Globe + INDIA, Player Name + Exit icon
            Column(
              verticalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier.fillMaxWidth().padding(start = 6.dp, bottom = 2.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Language,
                  contentDescription = "Region India",
                  tint = Color(0xFF7D8596),
                  modifier = Modifier.size(13.dp),
                )
                Text(
                  text = "INDIA",
                  fontFamily = TacticalCondensedFontFamily,
                  fontWeight = FontWeight.Bold,
                  fontSize = 10.5.sp,
                  color = Color(0xFF8B93A4),
                )
              }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier =
                  Modifier.clickable { activeSection = FreeFireSettingsSection.ACCOUNT_BASIC }
                    .padding(vertical = 2.dp),
              ) {
                Text(
                  text = displayName,
                  fontFamily = TacticalCondensedFontFamily,
                  fontWeight = FontWeight.Bold,
                  fontSize = 11.5.sp,
                  color = Color(0xFFCFD6E3),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                  contentDescription = "Account / Close Settings",
                  tint = Color(0xFFD5DCE8),
                  modifier =
                    Modifier.size(15.dp)
                      .clickable(onClick = onClose),
                )
              }
            }
          }

          // Vertical faint divider
          Box(
            modifier =
              Modifier.width(1.dp)
                .fillMaxHeight()
                .background(Color(0x22FFFFFF)),
          )

          // RIGHT CONTENT AREA
          Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            if (activeSection == FreeFireSettingsSection.IN_MATCH) {
              // Top Horizontal Sub-Tab Strip: HUD | CONTROLS | INFORMATION | SENSITIVITY | AUTO PICKUP | VIBRATION
              Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
                modifier = Modifier.fillMaxWidth().height(if (compact) 26.dp else 30.dp),
              ) {
                InMatchSubTab.entries.forEach { tab ->
                  val isActive = tab == activeInMatchTab
                  SettingsTopSubTab(
                    label = tab.label,
                    selected = isActive,
                    compact = compact,
                    onClick = { activeInMatchTab = tab },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    testTagName = "settings_subtab_${tab.name.lowercase()}",
                  )
                }
              }

              // Gold-accent thin baseline divider below sub-tabs
              Box(
                modifier =
                  Modifier.fillMaxWidth()
                    .height(1.2.dp)
                    .background(
                      Brush.horizontalGradient(
                        listOf(SettingsGoldAmber, Color(0x55FFFFFF), Color(0x22FFFFFF))
                      )
                    ),
              )

              if (activeInMatchTab == InMatchSubTab.HUD) {
                // HUD 1..4 2x2 Grid + Floating Switch Pill + Bottom-Right MORE HUD button
                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 5.dp)) {
                  Column(
                    verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp),
                    modifier = Modifier.fillMaxSize(),
                  ) {
                    Row(
                      horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
                      modifier = Modifier.weight(1f).fillMaxWidth(),
                    ) {
                      FreeFireHudPresetCard(
                        slot = 1,
                        selected = settingsData.selectedHudSlot == 1,
                        hud = hud,
                        onSelect = {
                          onSelectHudSlot(1)
                          switchToastText = "Switched to HUD 1"
                        },
                        onOpenCustom = onOpenCustomHud,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                      )
                      FreeFireHudPresetCard(
                        slot = 2,
                        selected = settingsData.selectedHudSlot == 2,
                        hud = hud,
                        onSelect = {
                          onSelectHudSlot(2)
                          switchToastText = "Switched to HUD 2"
                        },
                        onOpenCustom = onOpenCustomHud,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                      )
                    }

                    Row(
                      horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
                      modifier = Modifier.weight(1f).fillMaxWidth(),
                    ) {
                      FreeFireHudPresetCard(
                        slot = 3,
                        selected = settingsData.selectedHudSlot == 3,
                        hud = hud,
                        onSelect = {
                          onSelectHudSlot(3)
                          switchToastText = "Switched to HUD 3"
                        },
                        onOpenCustom = onOpenCustomHud,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                      )
                      FreeFireHudPresetCard(
                        slot = 4,
                        selected = settingsData.selectedHudSlot == 4,
                        hud = hud,
                        onSelect = {
                          onSelectHudSlot(4)
                          switchToastText = "Switched to HUD 4"
                        },
                        onOpenCustom = onOpenCustomHud,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                      )
                    }

                    // Bottom-Right MORE HUD button
                    Row(
                      horizontalArrangement = Arrangement.End,
                      verticalAlignment = Alignment.CenterVertically,
                      modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    ) {
                      Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                          Modifier.height(if (compact) 28.dp else 32.dp)
                            .width(if (compact) 114.dp else 132.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                              Brush.verticalGradient(listOf(Color(0xFFFFCA1A), Color(0xFFFFA800)))
                            )
                            .border(0.9.dp, Color(0xAAFFE98A), RoundedCornerShape(2.dp))
                            .clickable(onClick = onOpenCustomHud)
                            .testTag("settings_more_hud_button"),
                      ) {
                        Text(
                          text = "MORE HUD",
                          fontFamily = TacticalCondensedFontFamily,
                          fontWeight = FontWeight.ExtraBold,
                          fontSize = if (compact) 11.sp else 12.sp,
                          letterSpacing = 0.6.sp,
                          color = Color(0xFF141414),
                        )
                      }
                    }
                  }

                  // Floating "Switched to HUD X" banner centered at top when user taps a HUD card
                  val toast = switchToastText
                  if (toast != null) {
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier =
                        Modifier.align(Alignment.TopCenter)
                          .padding(top = 2.dp)
                          .background(Color(0xE812141B), RoundedCornerShape(2.dp))
                          .border(1.dp, Color(0xFFB59438), RoundedCornerShape(2.dp))
                          .padding(horizontal = 14.dp, vertical = 3.dp)
                          .testTag("settings_switched_hud_toast"),
                    ) {
                      Text(
                        text = toast,
                        fontFamily = TacticalCondensedFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color(0xFFF6F7FA),
                      )
                    }
                  }
                }
              } else if (activeInMatchTab == InMatchSubTab.CONTROLS) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                  FreeFireControlsTab(
                    data = settingsData,
                    hud = hud,
                    onUpdate = onUpdateSettings,
                    onOpenCustomHud = onOpenCustomHud,
                    onResetControls = {
                      onUpdateSettings(settingsData.resetControlsToDefaults())
                    },
                  )
                }
              } else if (activeInMatchTab == InMatchSubTab.INFORMATION) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                  FreeFireInformationTab(
                    data = settingsData,
                    hud = hud,
                    onUpdate = onUpdateSettings,
                    onResetInformation = {
                      onUpdateSettings(settingsData.resetInformationToDefaults())
                    },
                  )
                }
              } else if (activeInMatchTab == InMatchSubTab.AUTO_PICKUP) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                  FreeFireAutoPickupTab(
                    data = settingsData,
                    onUpdate = onUpdateSettings,
                    onResetAutoPickup = {
                      onUpdateSettings(settingsData.resetAutoPickupToDefaults())
                    },
                  )
                }
              } else {
                InMatchDetailTabContent(
                  subTab = activeInMatchTab,
                  data = settingsData,
                  hud = hud,
                  onUpdate = onUpdateSettings,
                  onSelectCameraMode = onSelectCameraMode,
                  onResetSensitivity = {
                    onUpdateSettings(
                      settingsData.copy(
                        generalSens = 95,
                        redDotSens = 88,
                        scope2xSens = 80,
                        scope4xSens = 72,
                        sniperSens = 60,
                        freeLookSens = 75,
                        gyroscopeSens = 100,
                      )
                    )
                  },
                )
              }
            } else if (activeSection == FreeFireSettingsSection.DISPLAY) {
              FreeFireDisplayTab(
                data = settingsData,
                onUpdate = onUpdateSettings,
                onResetDisplay = {
                  onUpdateSettings(settingsData.resetDisplayToDefaults())
                },
              )
            } else if (activeSection == FreeFireSettingsSection.SOUND) {
              FreeFireSoundTab(
                data = settingsData,
                onUpdate = onUpdateSettings,
                onResetSound = {
                  onUpdateSettings(settingsData.resetSoundToDefaults())
                },
                onPlaySoundPreview = onPlaySoundPreview,
                onSendQuickMessage = onSendQuickMessage,
              )
            } else if (activeSection == FreeFireSettingsSection.NOTIFICATION) {
              FreeFireNotificationTab(
                data = settingsData,
                onUpdate = onUpdateSettings,
                onResetNotification = {
                  onUpdateSettings(settingsData.resetNotificationToDefaults())
                },
              )
            } else if (activeSection == FreeFireSettingsSection.ACCOUNT_BASIC) {
              val resolvedHistory =
                remember(loginHistoryEntries, displayName) {
                  loginHistoryEntries.ifEmpty {
                    FreeFireSettingsStore.loadLoginHistory(null, displayName)
                  }
                }
              FreeFireAccountBasicTab(
                data = settingsData,
                displayName = displayName,
                loginHistoryEntries = resolvedHistory,
                onUpdate = onUpdateSettings,
                onUploadSettingsSync = onUploadSettingsSync,
                onDownloadSettingsSync = onDownloadSettingsSync,
                onClearBrowserCache = onClearBrowserCache,
                onReportNetworkIssues = onReportNetworkIssues,
                onDeleteAccount = onDeleteLocalAccount,
              )
            } else {
              LeftSectionPageContent(
                section = activeSection,
                data = settingsData,
                hud = hud,
                voiceState = voiceState,
                displayName = displayName,
                playerUidLabel = uidLabel,
                onUpdate = onUpdateSettings,
                onToggleAudioMute = onToggleAudioMute,
                onToggleMicMute = onToggleMicMute,
                onToggleSpeakerMute = onToggleSpeakerMute,
                onResetAllSettings = {
                  onResetAllSettings()
                  switchToastText = "Switched to HUD 4"
                },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsLeftNavItem(
  label: String,
  selected: Boolean,
  compact: Boolean,
  onClick: () -> Unit,
  testTagName: String,
) {
  Box(
    contentAlignment = Alignment.CenterStart,
    modifier =
      Modifier.fillMaxWidth()
        .height(if (compact) 30.dp else 35.dp)
        .clickable(onClick = onClick)
        .testTag(testTagName),
  ) {
    if (selected) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val slant = 8f
        val banner =
          Path().apply {
            moveTo(0f, 0f)
            lineTo(w - slant, 0f)
            lineTo(w, h * 0.28f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
          }
        drawPath(banner, color = SettingsGoldAmber)
        // Subtle left highlight edge
        drawRect(Color(0xFFFFE270), topLeft = Offset.Zero, size = androidx.compose.ui.geometry.Size(3f, h))
      }
    }
    Text(
      text = label,
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
      fontSize = if (compact) 11.5.sp else 12.5.sp,
      letterSpacing = 0.4.sp,
      color = if (selected) Color(0xFF141414) else Color(0xFFE9EEF7),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(horizontal = 12.dp),
    )
  }
}

@Composable
private fun SettingsTopSubTab(
  label: String,
  selected: Boolean,
  compact: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  testTagName: String,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .clickable(onClick = onClick)
        .testTag(testTagName),
  ) {
    if (selected) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cut = 8f
        val tabBg =
          Path().apply {
            moveTo(0f, 0f)
            lineTo(w - cut, 0f)
            lineTo(w, cut)
            lineTo(w, h)
            lineTo(0f, h)
            close()
          }
        drawPath(tabBg, color = Color(0xFFF2F4F8))
        // Bottom black-and-gold diagonal hazard stripes (matching Free Fire active sub-tab)
        val stripeH = 4.5f
        val y0 = h - stripeH
        drawRect(Color(0xFF171920), topLeft = Offset(0f, y0), size = androidx.compose.ui.geometry.Size(w, stripeH))
        var x = -stripeH
        while (x < w + stripeH) {
          val stripe =
            Path().apply {
              moveTo(x, h)
              lineTo(x + 4.5f, h)
              lineTo(x + 4.5f + stripeH, y0)
              lineTo(x + stripeH, y0)
              close()
            }
          drawPath(stripe, color = SettingsGoldAmber)
          x += 9f
        }
      }
    }
    Text(
      text = label,
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
      fontSize = if (compact) 10.5.sp else 11.5.sp,
      letterSpacing = 0.4.sp,
      color = if (selected) Color(0xFF15171F) else Color(0xFFDCE2EE),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(bottom = if (selected) 3.dp else 0.dp),
    )
  }
}

@Composable
private fun SettingsDiagonalCloseButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .clickable(onClick = onClick)
        .testTag("settings_close_button"),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      drawLine(Color(0xFF5A5E6A), Offset(2f, 2f), Offset(w - 2f, h - 2f), strokeWidth = 1.4f)
      drawLine(Color(0xFF5A5E6A), Offset(w - 2f, 2f), Offset(2f, h - 2f), strokeWidth = 1.4f)
      // Top-right & bottom-left subtle gold corner strokes matching screenshot
      drawLine(SettingsGoldAmber, Offset(w * 0.52f, 0f), Offset(w, h * 0.48f), strokeWidth = 1.6f)
      drawLine(SettingsGoldAmber, Offset(0f, h * 0.52f), Offset(w * 0.48f, h), strokeWidth = 1.6f)
    }
    Icon(
      imageVector = Icons.Filled.Close,
      contentDescription = "Close Settings",
      tint = Color(0xFFF3F6FA),
      modifier = Modifier.size(18.dp),
    )
  }
}

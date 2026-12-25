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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.audio.CombatSfxEvent
import com.example.game.state.CameraDistanceMode
import com.example.game.state.HudSnapshot
import com.example.game.state.TimeOfDayPreset
import com.example.game.state.WeatherMode
import com.example.game.voice.VoiceChatUiState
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
          Brush.linearGradient(
            0.0f to CyberBackdropTop,
            0.48f to CyberBackdropMid,
            1.0f to CyberBackdropBot,
          )
        )
        .drawBehind {
          // Subtle cyber radial glows + faint grid overlay
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(CyberCyan.copy(alpha = 0.08f), Color.Transparent),
                center = Offset(size.width * 0.14f, size.height * 0.18f),
                radius = size.maxDimension * 0.42f,
              ),
            radius = size.maxDimension * 0.42f,
            center = Offset(size.width * 0.14f, size.height * 0.18f),
          )
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(CyberMagenta.copy(alpha = 0.07f), Color.Transparent),
                center = Offset(size.width * 0.88f, size.height * 0.85f),
                radius = size.maxDimension * 0.36f,
              ),
            radius = size.maxDimension * 0.36f,
            center = Offset(size.width * 0.88f, size.height * 0.85f),
          )
          val step = 42.dp.toPx()
          val gridCol = CyberCyan.copy(alpha = 0.032f)
          var x = 0f
          while (x < size.width) {
            drawLine(gridCol, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            x += step
          }
          var y = 0f
          while (y < size.height) {
            drawLine(gridCol, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            y += step
          }
        }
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
      modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
      val compact = maxHeight <= 500.dp || maxWidth <= 950.dp
      val railWidth = if (compact) 78.dp else 90.dp

      Column(modifier = Modifier.fillMaxSize()) {
        // -----------------------------------------------------------
        // TOP HEADER: Cyber accent title + Close button
        // -----------------------------------------------------------
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth().height(if (compact) 30.dp else 36.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 6.dp),
          ) {
            Box(
              modifier =
                Modifier.width(3.dp)
                  .height(if (compact) 14.dp else 16.dp)
                  .background(CyberCyan)
            )
            Text(
              text = "Settings",
              fontFamily = CyberTitleFont,
              fontWeight = FontWeight.Bold,
              fontSize = if (compact) 13.sp else 15.sp,
              letterSpacing = 1.6.sp,
              color = CyberText,
            )
            Box(
              modifier =
                Modifier.width(42.dp)
                  .height(1.dp)
                  .background(Brush.horizontalGradient(listOf(CyberCyan.copy(alpha = 0.8f), Color.Transparent)))
            )
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = activeSection.label.uppercase(),
              fontFamily = CyberTitleFont,
              fontWeight = FontWeight.SemiBold,
              fontSize = if (compact) 9.5.sp else 10.5.sp,
              letterSpacing = 1.2.sp,
              color = CyberMagenta,
            )
            SettingsCyberCloseButton(
              onClick = onClose,
              modifier = Modifier.minimumInteractiveComponentSize().size(if (compact) 28.dp else 32.dp),
            )
          }
        }

        // Thin cyan header divider
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .padding(vertical = 3.dp)
              .height(1.dp)
              .background(
                Brush.horizontalGradient(
                  listOf(CyberCyan.copy(alpha = 0.65f), CyberCyan.copy(alpha = 0.18f), CyberMagenta.copy(alpha = 0.45f))
                )
              )
        )

        // -----------------------------------------------------------
        // BODY: LEFT HEXAGON ICON RAIL + RIGHT GLASS CONTENT PANE
        // -----------------------------------------------------------
        Row(
          modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
        ) {
          // LEFT VERTICAL ICON RAIL
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier =
              Modifier.width(railWidth)
                .fillMaxHeight()
                .cyberGlassPanel(cutPx = 14f, fillColor = Color(0xA8050D1E))
                .padding(vertical = 6.dp, horizontal = 3.dp),
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp),
              modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            ) {
              FreeFireSettingsSection.entries.forEach { section ->
                val isSelected = section == activeSection
                SettingsHexRailItem(
                  section = section,
                  selected = isSelected,
                  compact = compact,
                  onClick = { activeSection = section },
                  testTagName = "settings_nav_${section.name.lowercase()}",
                )
              }
            }

            // Bottom Region + Operator shortcut
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(2.dp),
              modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Language,
                  contentDescription = "Region India",
                  tint = CyberCyan.copy(alpha = 0.72f),
                  modifier = Modifier.size(10.dp),
                )
                Text(
                  text = "INDIA",
                  fontFamily = CyberBodyFont,
                  fontWeight = FontWeight.Bold,
                  fontSize = 8.5.sp,
                  color = CyberTextMuted,
                )
              }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier =
                  Modifier.fillMaxWidth()
                    .clickable { activeSection = FreeFireSettingsSection.ACCOUNT_BASIC }
                    .padding(horizontal = 3.dp, vertical = 1.dp),
              ) {
                Text(
                  text = displayName,
                  fontFamily = CyberBodyFont,
                  fontWeight = FontWeight.Bold,
                  fontSize = 8.5.sp,
                  color = CyberText.copy(alpha = 0.85f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                  contentDescription = "Close Settings",
                  tint = CyberCyan,
                  modifier = Modifier.size(12.dp).clickable(onClick = onClose),
                )
              }
            }
          }

          // RIGHT CONTENT AREA
          Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            if (activeSection == FreeFireSettingsSection.IN_MATCH) {
              // Pill-shaped Gameplay sub-tabs: Layout | Controls | Combat Info | Aim Speed | Auto Loot | Haptics
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp),
                modifier = Modifier.fillMaxWidth().height(if (compact) 28.dp else 32.dp),
              ) {
                InMatchSubTab.entries.forEach { tab ->
                  val isActive = tab == activeInMatchTab
                  SettingsPillSubTab(
                    label = tab.label,
                    selected = isActive,
                    compact = compact,
                    onClick = { activeInMatchTab = tab },
                    modifier = Modifier.weight(1f),
                    testTagName = "settings_subtab_${tab.name.lowercase()}",
                  )
                }
              }

              // Thin glowing cyan baseline divider below pill tabs
              Box(
                modifier =
                  Modifier.fillMaxWidth()
                    .padding(top = 4.dp, bottom = 3.dp)
                    .height(1.dp)
                    .background(
                      Brush.horizontalGradient(
                        listOf(CyberCyan.copy(alpha = 0.85f), CyberCyan.copy(alpha = 0.25f), Color.Transparent)
                      )
                    ),
              )

              if (activeInMatchTab == InMatchSubTab.HUD) {
                // Layout 1..4 2x2 Grid + Floating Switch Pill + Bottom-Right More Layouts button
                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 3.dp)) {
                  Column(
                    verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
                    modifier = Modifier.fillMaxSize(),
                  ) {
                    Row(
                      horizontalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 10.dp),
                      modifier = Modifier.weight(1f).fillMaxWidth(),
                    ) {
                      FreeFireHudPresetCard(
                        slot = 1,
                        selected = settingsData.selectedHudSlot == 1,
                        hud = hud,
                        onSelect = {
                          onSelectHudSlot(1)
                          switchToastText = "Switched to Layout 1"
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
                          switchToastText = "Switched to Layout 2"
                        },
                        onOpenCustom = onOpenCustomHud,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                      )
                    }

                    Row(
                      horizontalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 10.dp),
                      modifier = Modifier.weight(1f).fillMaxWidth(),
                    ) {
                      FreeFireHudPresetCard(
                        slot = 3,
                        selected = settingsData.selectedHudSlot == 3,
                        hud = hud,
                        onSelect = {
                          onSelectHudSlot(3)
                          switchToastText = "Switched to Layout 3"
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
                          switchToastText = "Switched to Layout 4"
                        },
                        onOpenCustom = onOpenCustomHud,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                      )
                    }

                    // Bottom-Right More Layouts button
                    Row(
                      horizontalArrangement = Arrangement.End,
                      verticalAlignment = Alignment.CenterVertically,
                      modifier = Modifier.fillMaxWidth().padding(top = 1.dp),
                    ) {
                      CyberActionButton(
                        label = "More Layouts",
                        onClick = onOpenCustomHud,
                        accentColor = CyberCyan,
                        filled = true,
                        testTagName = "settings_more_hud_button",
                        modifier = Modifier.height(if (compact) 28.dp else 32.dp),
                      )
                    }
                  }

                  val toast = switchToastText
                  if (toast != null) {
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier =
                        Modifier.align(Alignment.TopCenter)
                          .padding(top = 4.dp)
                          .cyberGlassPanel(cutPx = 8f, highlighted = true, fillColor = Color(0xE6081428))
                          .padding(horizontal = 16.dp, vertical = 4.dp)
                          .testTag("settings_switched_hud_toast"),
                    ) {
                      Text(
                        text = toast,
                        fontFamily = CyberBodyFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = CyberText,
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
                        generalSens = 130,
                        redDotSens = 88,
                        scope2xSens = 80,
                        scope4xSens = 72,
                        sniperSens = 60,
                        freeLookSens = 105,
                        gyroscopeSens = 0,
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
                  switchToastText = "Switched to Layout 4"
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
private fun SettingsHexRailItem(
  section: FreeFireSettingsSection,
  selected: Boolean,
  compact: Boolean,
  onClick: () -> Unit,
  testTagName: String,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp),
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .background(if (selected) CyberMagenta.copy(alpha = 0.14f) else Color.Transparent)
        .clickable(onClick = onClick)
        .padding(vertical = if (compact) 4.dp else 6.dp, horizontal = 2.dp)
        .testTag(testTagName),
  ) {
    CyberHexNavIcon(
      section = section,
      selected = selected,
      size = if (compact) 28.dp else 34.dp,
    )
    Text(
      text = section.label,
      fontFamily = CyberBodyFont,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      fontSize = if (compact) 8.5.sp else 9.5.sp,
      lineHeight = if (compact) 9.5.sp else 11.sp,
      color = if (selected) CyberText else CyberTextMuted,
      textAlign = TextAlign.Center,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun SettingsPillSubTab(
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
        .height(if (compact) 26.dp else 30.dp)
        .drawBehind {
          if (selected) {
            drawRoundRect(
              color = CyberMagenta.copy(alpha = 0.25f),
              topLeft = Offset(-2f, -2f),
              size = androidx.compose.ui.geometry.Size(size.width + 4f, size.height + 4f),
              cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height * 0.6f),
            )
          }
        }
        .clip(RoundedCornerShape(50))
        .background(
          if (selected) {
            Brush.horizontalGradient(listOf(CyberMagenta.copy(alpha = 0.36f), CyberMagenta.copy(alpha = 0.20f)))
          } else {
            Brush.horizontalGradient(listOf(CyberGlassBg, CyberGlassBg))
          }
        )
        .border(
          width = if (selected) 1.2.dp else 0.8.dp,
          color = if (selected) CyberMagenta else CyberCyanBorder,
          shape = RoundedCornerShape(50),
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 4.dp)
        .testTag(testTagName),
  ) {
    Text(
      text = label,
      fontFamily = CyberBodyFont,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
      fontSize = if (compact) 10.sp else 11.5.sp,
      color = if (selected) CyberText else CyberTextMuted,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun SettingsCyberCloseButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .drawBehind {
          val c = 8f
          val p =
            Path().apply {
              moveTo(c, 0f)
              lineTo(size.width, 0f)
              lineTo(size.width, size.height - c)
              lineTo(size.width - c, size.height)
              lineTo(0f, size.height)
              lineTo(0f, c)
              close()
            }
          drawPath(p, color = CyberGlassBg)
          drawPath(p, color = CyberCyan.copy(alpha = 0.22f), style = Stroke(width = 3.5f))
          drawPath(p, color = CyberCyan, style = Stroke(width = 1.2f))
        }
        .clip(cyberCutShape(8f))
        .clickable(onClick = onClick)
        .testTag("settings_close_button"),
  ) {
    Icon(
      imageVector = Icons.Filled.Close,
      contentDescription = "Close Settings",
      tint = CyberText,
      modifier = Modifier.size(16.dp),
    )
  }
}

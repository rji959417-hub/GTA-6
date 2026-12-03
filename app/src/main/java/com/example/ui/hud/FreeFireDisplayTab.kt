package com.example.ui.hud

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ThumbUp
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.TacticalCondensedFontFamily

@Composable
internal fun FreeFireDisplayTab(
  data: FreeFireSettingsData,
  onUpdate: (FreeFireSettingsData) -> Unit,
  onResetDisplay: () -> Unit,
) {
  val scrollState = rememberScrollState()
  var activeHelpId by remember { mutableStateOf<String?>(null) }

  Box(modifier = Modifier.fillMaxSize().testTag("display_tab_root")) {
    Column(
      verticalArrangement = Arrangement.spacedBy(5.dp),
      modifier =
        Modifier.fillMaxSize()
          .verticalScroll(scrollState)
          .padding(top = 4.dp, bottom = 14.dp),
    ) {
      // 1. DISPLAY
      DisplaySectionHeader("DISPLAY")

      // Graphics: [?]  [ Smooth | Standard | Ultra 👍 | Max v ]
      DisplayGraphicsRow(
        selected = data.graphicsQuality,
        showHelp = activeHelpId == "graphics",
        onToggleHelp = {
          activeHelpId = if (activeHelpId == "graphics") null else "graphics"
        },
        onSelect = { onUpdate(data.copy(graphicsQuality = it)) },
      )

      // Sub-row: Collection Special Effects  [ Off | On ]
      DisplayIndentedToggleRow(
        title = "Collection Special Effects",
        enabled = data.collectionSpecialEffects,
        testTagPrefix = "disp_col_vfx",
        onToggle = { onUpdate(data.copy(collectionSpecialEffects = it)) },
      )

      // High FPS: [ Normal | Enhanced | High ]
      DisplaySegmentedRow(
        title = "High FPS",
        options = listOf("Normal", "Enhanced", "High"),
        selected = data.highFpsMode,
        testTagPrefix = "disp_high_fps",
        onSelect = { onUpdate(data.copy(highFpsMode = it)) },
      )

      Spacer(modifier = Modifier.height(3.dp))

      // 2. MINIMAP
      DisplaySectionHeader("MINIMAP")

      DisplayMinimapSelectorRow(
        selected = data.minimapMode,
        onSelect = { onUpdate(data.copy(minimapMode = it)) },
      )

      Spacer(modifier = Modifier.height(3.dp))

      // 3. IN-MATCH
      DisplaySectionHeader("IN-MATCH")

      DisplayToggleRow(
        title = "HD Texture",
        enabled = data.hdTextureEnabled,
        showHelpIcon = false,
        showHelpBanner = false,
        helpText = "",
        onToggleHelp = {},
        testTagPrefix = "disp_hd_tex",
        onToggle = { onUpdate(data.copy(hdTextureEnabled = it)) },
      )

      DisplayToggleRow(
        title = "Visual Effects",
        enabled = data.visualEffectsEnabled,
        showHelpIcon = true,
        showHelpBanner = activeHelpId == "vfx",
        helpText = "Visual Effects controls muzzle sparks, bullet contrails, impact flashes, and particle detail during combat.",
        onToggleHelp = {
          activeHelpId = if (activeHelpId == "vfx") null else "vfx"
        },
        testTagPrefix = "disp_vfx",
        onToggle = { onUpdate(data.copy(visualEffectsEnabled = it)) },
      )

      Spacer(modifier = Modifier.height(3.dp))

      // 4. SPECIAL DISPLAY SETTINGS
      DisplaySectionHeader("SPECIAL DISPLAY SETTINGS")

      DisplayToggleRow(
        title = "Notch Screen",
        enabled = data.notchScreenEnabled,
        showHelpIcon = false,
        showHelpBanner = false,
        helpText = "",
        onToggleHelp = {},
        testTagPrefix = "disp_notch",
        onToggle = { onUpdate(data.copy(notchScreenEnabled = it)) },
      )

      DisplaySegmentedRow(
        title = "Lobby Style",
        options = listOf("Classic", "Dynamic"),
        selected = data.lobbyStyle,
        testTagPrefix = "disp_lobby_style",
        onSelect = { onUpdate(data.copy(lobbyStyle = it)) },
      )

      DisplayToggleRow(
        title = "Display your own lobby",
        enabled = data.displayOwnLobby,
        showHelpIcon = false,
        showHelpBanner = false,
        helpText = "",
        onToggleHelp = {},
        testTagPrefix = "disp_own_lobby",
        onToggle = { onUpdate(data.copy(displayOwnLobby = it)) },
      )

      DisplayToggleRow(
        title = "Display team leader's lobby",
        enabled = data.displayTeamLeaderLobby,
        showHelpIcon = false,
        showHelpBanner = false,
        helpText = "",
        onToggleHelp = {},
        testTagPrefix = "disp_leader_lobby",
        onToggle = { onUpdate(data.copy(displayTeamLeaderLobby = it)) },
      )

      DisplayToggleRow(
        title = "Gyroscope Effect in Lobby",
        enabled = data.gyroscopeEffectInLobby,
        showHelpIcon = false,
        showHelpBanner = false,
        helpText = "",
        onToggleHelp = {},
        testTagPrefix = "disp_gyro_lobby",
        onToggle = { onUpdate(data.copy(gyroscopeEffectInLobby = it)) },
      )

      Spacer(modifier = Modifier.height(4.dp))

      // Bottom Reset Icon Button matching other tabs
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(30.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(Color(0x99181D28))
              .border(0.8.dp, Color(0x55FFFFFF), RoundedCornerShape(2.dp))
              .clickable(onClick = onResetDisplay)
              .testTag("display_reset_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Refresh,
            contentDescription = "Reset Display Settings",
            tint = Color(0xFFE4E9F2),
            modifier = Modifier.size(17.dp),
          )
        }
      }
    }

    if (scrollState.canScrollForward) {
      Icon(
        imageVector = Icons.Filled.KeyboardArrowDown,
        contentDescription = "Scroll down",
        tint = SettingsGoldAmber,
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .padding(bottom = 2.dp)
            .size(22.dp),
      )
    }
  }
}

@Composable
private fun DisplaySectionHeader(title: String) {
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
private fun DisplayGraphicsRow(
  selected: String,
  showHelp: Boolean,
  onToggleHelp: () -> Unit,
  onSelect: (String) -> Unit,
) {
  val options = listOf("Smooth", "Standard", "Ultra", "Max")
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
        text = "Graphics",
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Medium,
        color = Color(0xFFEDF1F7),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      DisplayHelpBadge(onClick = onToggleHelp)
      Spacer(modifier = Modifier.width(8.dp))
      Box(
        modifier =
          Modifier.width(248.dp)
            .border(0.8.dp, Color(0x66FFFFFF), RoundedCornerShape(1.5.dp))
            .background(Color(0xCC12141B), RoundedCornerShape(1.5.dp)),
      ) {
        Row(modifier = Modifier.fillMaxWidth().height(26.dp)) {
          options.forEachIndexed { idx, opt ->
            val isSel = opt == selected
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.weight(1f)
                  .fillMaxHeight()
                  .background(if (isSel) Color(0xFFE7EAEF) else Color(0xFF141720))
                  .clickable { onSelect(opt) }
                  .testTag("disp_gfx_${opt.lowercase()}"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
              ) {
                Text(
                  text = opt,
                  fontSize = 10.5.sp,
                  fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                  color = if (isSel) Color(0xFF1A1C22) else Color(0xFFDCE2EE),
                  maxLines = 1,
                )
                if (opt == "Max") {
                  Spacer(modifier = Modifier.width(2.dp))
                  Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = if (isSel) Color(0xFF1A1C22) else Color(0xFFBFC7D6),
                    modifier = Modifier.size(12.dp),
                  )
                }
              }
              if (opt == "Ultra") {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.align(Alignment.TopEnd)
                      .offset(x = (-2).dp, y = (-4).dp)
                      .size(11.dp)
                      .clip(CircleShape)
                      .background(Color(0xFFFF9800)),
                ) {
                  Icon(
                    imageVector = Icons.Filled.ThumbUp,
                    contentDescription = "Recommended",
                    tint = Color(0xFF1B140C),
                    modifier = Modifier.size(7.dp),
                  )
                }
              }
            }
            if (idx < options.lastIndex) {
              Box(modifier = Modifier.width(0.8.dp).fillMaxHeight().background(Color(0x55FFFFFF)))
            }
          }
        }
      }
    }

    AnimatedVisibility(visible = showHelp) {
      DisplayHelpBox(
        "Smooth maximizes battery & frame rate (flat bright lighting). Standard adds balanced shadows. Ultra & Max enable full 2048px soft shadows and enhanced PBR surface sheen."
      )
    }
  }
}

@Composable
private fun DisplayIndentedToggleRow(
  title: String,
  enabled: Boolean,
  testTagPrefix: String,
  onToggle: (Boolean) -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(start = 6.dp),
  ) {
    // Subtle left L-bracket connector like screenshot
    Column(
      modifier = Modifier.width(8.dp).fillMaxHeight(),
      verticalArrangement = Arrangement.Center,
    ) {
      Box(
        modifier =
          Modifier.width(2.dp)
            .fillMaxHeight()
            .background(Color(0x55FFFFFF)),
      )
    }
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.weight(1f)
          .background(Color(0x9E181416), RoundedCornerShape(2.dp))
          .border(0.5.dp, Color(0x20FFFFFF), RoundedCornerShape(2.dp))
          .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
      Text(
        text = title,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Medium,
        color = Color(0xFF9EA6B6),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      DisplayTwoOptionPill(
        options = listOf("Off", "On"),
        selected = if (enabled) "On" else "Off",
        widthDp = 128,
        testTagPrefix = testTagPrefix,
        onSelect = { onToggle(it == "On") },
      )
    }
  }
}

@Composable
private fun DisplaySegmentedRow(
  title: String,
  options: List<String>,
  selected: String,
  testTagPrefix: String,
  onSelect: (String) -> Unit,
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
      modifier = Modifier.weight(1f),
    )
    val pillWidth = if (options.size >= 3) 186 else 128
    DisplayTwoOptionPill(
      options = options,
      selected = selected,
      widthDp = pillWidth,
      testTagPrefix = testTagPrefix,
      onSelect = onSelect,
    )
  }
}

@Composable
private fun DisplayToggleRow(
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
        DisplayHelpBadge(onClick = onToggleHelp)
        Spacer(modifier = Modifier.width(8.dp))
      }
      DisplayTwoOptionPill(
        options = listOf("Off", "On"),
        selected = if (enabled) "On" else "Off",
        widthDp = 128,
        testTagPrefix = testTagPrefix,
        onSelect = { onToggle(it == "On") },
      )
    }

    AnimatedVisibility(visible = showHelpBanner && helpText.isNotBlank()) {
      DisplayHelpBox(helpText)
    }
  }
}

@Composable
private fun DisplayMinimapSelectorRow(
  selected: String,
  onSelect: (String) -> Unit,
) {
  Row(
    verticalAlignment = Alignment.Top,
    modifier =
      Modifier.fillMaxWidth()
        .background(Color(0xB8181416), RoundedCornerShape(2.dp))
        .border(0.5.dp, Color(0x22FFFFFF), RoundedCornerShape(2.dp))
        .padding(horizontal = 10.dp, vertical = 8.dp),
  ) {
    Text(
      text = "Minimap",
      fontSize = 11.5.sp,
      fontWeight = FontWeight.Medium,
      color = Color(0xFFEDF1F7),
      modifier = Modifier.weight(0.36f).padding(top = 4.dp),
    )
    Row(
      horizontalArrangement = Arrangement.spacedBy(42.dp, Alignment.CenterHorizontally),
      modifier = Modifier.weight(0.64f),
    ) {
      MinimapPreviewCard(
        label = "North Up",
        isRotatingPreview = false,
        selected = selected == "North Up",
        testTagName = "disp_minimap_north_up",
        onClick = { onSelect("North Up") },
      )
      MinimapPreviewCard(
        label = "Rotating",
        isRotatingPreview = true,
        selected = selected == "Rotating",
        testTagName = "disp_minimap_rotating",
        onClick = { onSelect("Rotating") },
      )
    }
  }
}

@Composable
private fun MinimapPreviewCard(
  label: String,
  isRotatingPreview: Boolean,
  selected: Boolean,
  testTagName: String,
  onClick: () -> Unit,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
    modifier =
      Modifier.clickable(onClick = onClick)
        .testTag(testTagName),
  ) {
    Box(
      modifier =
        Modifier.size(48.dp)
          .clip(RoundedCornerShape(2.dp))
          .border(
            width = if (selected) 1.5.dp else 0.8.dp,
            color = if (selected) SettingsGoldAmber else Color(0x44FFFFFF),
            shape = RoundedCornerShape(2.dp),
          ),
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f

        drawRect(color = Color(0xFF566B46))

        rotate(degrees = if (isRotatingPreview) -24f else 0f, pivot = Offset(cx, cy)) {
          // Stylized overhead village terrain, road & gable roofs matching screenshot
          drawRect(
            color = Color(0xFF8C8972),
            topLeft = Offset(-w * 0.1f, cy - h * 0.14f),
            size = Size(w * 1.2f, h * 0.18f),
          )
          drawRect(
            color = Color(0xFF7D7B67),
            topLeft = Offset(cx - w * 0.08f, -h * 0.1f),
            size = Size(w * 0.16f, h * 1.2f),
          )
          // Compound roof blocks
          drawRect(
            color = Color(0xFF3E4A59),
            topLeft = Offset(w * 0.18f, h * 0.54f),
            size = Size(w * 0.28f, h * 0.30f),
          )
          drawRect(
            color = Color(0xFF5B6674),
            topLeft = Offset(w * 0.58f, h * 0.50f),
            size = Size(w * 0.24f, h * 0.32f),
          )
          drawRect(
            color = Color(0xFF495462),
            topLeft = Offset(w * 0.56f, h * 0.12f),
            size = Size(w * 0.26f, h * 0.22f),
          )
          // Greenery clusters
          drawCircle(color = Color(0xFF314828), radius = w * 0.10f, center = Offset(w * 0.22f, h * 0.22f))
          drawCircle(color = Color(0xFF3A522E), radius = w * 0.08f, center = Offset(w * 0.85f, h * 0.28f))
        }

        // Player white directional chevron
        rotate(degrees = if (isRotatingPreview) 0f else 18f, pivot = Offset(cx, cy)) {
          val arrow =
            Path().apply {
              moveTo(cx, cy - h * 0.16f)
              lineTo(cx + w * 0.12f, cy + h * 0.14f)
              lineTo(cx, cy + h * 0.06f)
              lineTo(cx - w * 0.12f, cy + h * 0.14f)
              close()
            }
          drawPath(arrow, color = Color(0xFFF6F8FA))
        }
      }
    }
    Text(
      text = label,
      fontSize = 10.5.sp,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      color = if (selected) Color(0xFFF4F7FB) else Color(0xFFD0D6E2),
    )
  }
}

@Composable
private fun DisplayTwoOptionPill(
  options: List<String>,
  selected: String,
  widthDp: Int,
  testTagPrefix: String,
  onSelect: (String) -> Unit,
) {
  Row(
    modifier =
      Modifier.width(widthDp.dp)
        .height(26.dp)
        .border(0.8.dp, Color(0x66FFFFFF), RoundedCornerShape(1.5.dp))
        .background(Color(0xCC12141B), RoundedCornerShape(1.5.dp)),
  ) {
    options.forEachIndexed { idx, opt ->
      val isSel = opt == selected
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.weight(1f)
            .fillMaxHeight()
            .background(if (isSel) Color(0xFFE7EAEF) else Color(0xFF141720))
            .clickable { onSelect(opt) }
            .testTag("${testTagPrefix}_${opt.lowercase().replace(' ', '_')}"),
      ) {
        Text(
          text = opt,
          fontSize = 10.5.sp,
          fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
          color = if (isSel) Color(0xFF1A1C22) else Color(0xFFDCE2EE),
          maxLines = 1,
        )
      }
      if (idx < options.lastIndex) {
        Box(modifier = Modifier.width(0.8.dp).fillMaxHeight().background(Color(0x55FFFFFF)))
      }
    }
  }
}

@Composable
private fun DisplayHelpBadge(onClick: () -> Unit) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(16.dp)
        .clip(RoundedCornerShape(2.dp))
        .background(Color(0xFF6B7280))
        .clickable(onClick = onClick),
  ) {
    Text(
      text = "?",
      fontSize = 10.sp,
      fontWeight = FontWeight.ExtraBold,
      color = Color(0xFF161922),
    )
  }
}

@Composable
private fun DisplayHelpBox(text: String) {
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(2.dp))
        .background(Color(0xE6141925))
        .border(0.8.dp, SettingsGoldAmber.copy(alpha = 0.7f), RoundedCornerShape(2.dp))
        .padding(horizontal = 10.dp, vertical = 6.dp),
  ) {
    Text(
      text = text,
      fontSize = 10.5.sp,
      color = Color(0xFFE4E9F2),
      lineHeight = 14.sp,
    )
  }
}

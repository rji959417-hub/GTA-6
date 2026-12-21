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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
      verticalArrangement = Arrangement.spacedBy(6.dp),
      modifier =
        Modifier.fillMaxSize()
          .verticalScroll(scrollState)
          .padding(top = 4.dp, bottom = 14.dp),
    ) {
      // 1. Visuals
      CyberSectionHeader("Visuals")

      DisplayQualityRow(
        selected = data.graphicsQuality,
        showHelp = activeHelpId == "graphics",
        onToggleHelp = { activeHelpId = if (activeHelpId == "graphics") null else "graphics" },
        onSelect = { onUpdate(data.copy(graphicsQuality = it)) },
      )

      // Sub-row: Cosmetic Effects
      DisplayIndentedToggleRow(
        title = "Cosmetic Effects",
        enabled = data.collectionSpecialEffects,
        testTagPrefix = "disp_col_vfx",
        onToggle = { onUpdate(data.copy(collectionSpecialEffects = it)) },
      )

      // Frame Rate: 30 / 45 / 60 (internal values preserved: Normal / Enhanced / High)
      DisplayChipRow(
        title = "Frame Rate",
        options = listOf("30" to "Normal", "45" to "Enhanced", "60" to "High"),
        selected = data.highFpsMode,
        testTagPrefix = "disp_high_fps",
        onSelect = { onUpdate(data.copy(highFpsMode = it)) },
      )

      Spacer(modifier = Modifier.height(2.dp))

      // 2. Mini Radar
      CyberSectionHeader("Mini Radar")

      DisplayMinimapSelectorRow(
        selected = data.minimapMode,
        onSelect = { onUpdate(data.copy(minimapMode = it)) },
      )

      Spacer(modifier = Modifier.height(2.dp))

      // 3. Gameplay
      CyberSectionHeader("Gameplay")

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
        title = "Particle Effects",
        enabled = data.visualEffectsEnabled,
        showHelpIcon = true,
        showHelpBanner = activeHelpId == "vfx",
        helpText = "Particle Effects controls muzzle sparks, bullet contrails, impact flashes, and particle detail during combat.",
        onToggleHelp = { activeHelpId = if (activeHelpId == "vfx") null else "vfx" },
        testTagPrefix = "disp_vfx",
        onToggle = { onUpdate(data.copy(visualEffectsEnabled = it)) },
      )

      Spacer(modifier = Modifier.height(2.dp))

      // 4. Screen Options
      CyberSectionHeader("Screen Options")

      DisplayToggleRow(
        title = "Safe Area (notch)",
        enabled = data.notchScreenEnabled,
        showHelpIcon = false,
        showHelpBanner = false,
        helpText = "",
        onToggleHelp = {},
        testTagPrefix = "disp_notch",
        onToggle = { onUpdate(data.copy(notchScreenEnabled = it)) },
      )

      DisplayChipRow(
        title = "Lobby Mode",
        options = listOf("Static" to "Classic", "Animated" to "Dynamic"),
        selected = data.lobbyStyle,
        testTagPrefix = "disp_lobby_style",
        onSelect = { onUpdate(data.copy(lobbyStyle = it)) },
      )

      DisplayToggleRow(
        title = "Show my operator in lobby",
        enabled = data.displayOwnLobby,
        showHelpIcon = false,
        showHelpBanner = false,
        helpText = "",
        onToggleHelp = {},
        testTagPrefix = "disp_own_lobby",
        onToggle = { onUpdate(data.copy(displayOwnLobby = it)) },
      )

      DisplayToggleRow(
        title = "Show squad leader's lobby",
        enabled = data.displayTeamLeaderLobby,
        showHelpIcon = false,
        showHelpBanner = false,
        helpText = "",
        onToggleHelp = {},
        testTagPrefix = "disp_leader_lobby",
        onToggle = { onUpdate(data.copy(displayTeamLeaderLobby = it)) },
      )

      Spacer(modifier = Modifier.height(4.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .size(32.dp)
              .cyberGlassPanel(cutPx = 8f)
              .clickable(onClick = onResetDisplay)
              .testTag("display_reset_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Refresh,
            contentDescription = "Reset Visuals Settings",
            tint = CyberCyan,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }

    if (scrollState.canScrollForward) {
      Icon(
        imageVector = Icons.Filled.KeyboardArrowDown,
        contentDescription = "Scroll down",
        tint = CyberCyan,
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp).size(22.dp),
      )
    }
  }
}

@Composable
private fun DisplayQualityRow(
  selected: String,
  showHelp: Boolean,
  onToggleHelp: () -> Unit,
  onSelect: (String) -> Unit,
) {
  val options = listOf("Lite" to "Smooth", "Balanced" to "Standard", "High" to "Ultra", "Ultra" to "Max")
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxWidth()
          .cyberGlassPanel(cutPx = 10f)
          .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
      Text(
        text = "Quality",
        fontFamily = CyberBodyFont,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = CyberText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      DisplayHelpBadge(onClick = onToggleHelp)
      Spacer(modifier = Modifier.width(8.dp))
      CyberPillChipsRow(
        options = options,
        selectedValue = selected,
        onSelect = onSelect,
        testTagPrefix = "disp_gfx",
      )
    }

    AnimatedVisibility(visible = showHelp) {
      DisplayHelpBox(
        "Lite maximizes battery & frame rate. Balanced adds soft shadows. High & Ultra enable full 2048px shadows and enhanced surface sheen."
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
    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(start = 10.dp),
  ) {
    Box(
      modifier = Modifier.width(2.dp).fillMaxHeight().background(CyberCyan.copy(alpha = 0.45f)),
    )
    Spacer(modifier = Modifier.width(8.dp))
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.weight(1f)
          .cyberGlassPanel(cutPx = 10f, fillColor = Color(0x9E061022))
          .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
      Text(
        text = title,
        fontFamily = CyberBodyFont,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = CyberTextMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      CyberToggleSwitch(
        checked = enabled,
        onCheckedChange = onToggle,
        testTagName = testTagPrefix,
      )
    }
  }
}

@Composable
private fun DisplayChipRow(
  title: String,
  options: List<Pair<String, String>>,
  selected: String,
  testTagPrefix: String,
  onSelect: (String) -> Unit,
) {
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
      modifier = Modifier.weight(1f).padding(end = 8.dp),
    )
    CyberPillChipsRow(
      options = options,
      selectedValue = selected,
      onSelect = onSelect,
      testTagPrefix = testTagPrefix,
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
        DisplayHelpBadge(onClick = onToggleHelp)
        Spacer(modifier = Modifier.width(8.dp))
      }
      CyberToggleSwitch(
        checked = enabled,
        onCheckedChange = onToggle,
        testTagName = testTagPrefix,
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
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .cyberGlassPanel(cutPx = 10f)
        .padding(horizontal = 12.dp, vertical = 8.dp),
  ) {
    Text(
      text = "Mini Radar",
      fontFamily = CyberBodyFont,
      fontSize = 12.5.sp,
      fontWeight = FontWeight.SemiBold,
      color = CyberText,
      modifier = Modifier.weight(0.36f),
    )
    Row(
      horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
      modifier = Modifier.weight(0.64f),
    ) {
      MinimapPreviewCard(
        label = "Fixed North",
        isRotatingPreview = false,
        selected = selected == "North Up",
        testTagName = "disp_minimap_north_up",
        onClick = { onSelect("North Up") },
      )
      MinimapPreviewCard(
        label = "Follow Player",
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
    modifier = Modifier.clickable(onClick = onClick).testTag(testTagName),
  ) {
    Box(
      modifier =
        Modifier.size(48.dp)
          .clip(RoundedCornerShape(6.dp))
          .border(
            width = if (selected) 1.5.dp else 0.8.dp,
            color = if (selected) CyberMagenta else CyberCyanBorder,
            shape = RoundedCornerShape(6.dp),
          ),
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val accent = if (selected) CyberMagenta else CyberCyan

        drawRect(
          brush = Brush.verticalGradient(listOf(Color(0xFF0D182C), Color(0xFF070D1A)))
        )

        rotate(degrees = if (isRotatingPreview) -24f else 0f, pivot = Offset(cx, cy)) {
          drawLine(accent.copy(alpha = 0.25f), Offset(0f, cy), Offset(w, cy), 1f)
          drawLine(accent.copy(alpha = 0.25f), Offset(cx, 0f), Offset(cx, h), 1f)
          drawRoundRect(
            color = CyberCyan.copy(alpha = 0.20f),
            topLeft = Offset(w * 0.16f, h * 0.56f),
            size = Size(w * 0.24f, h * 0.24f),
            cornerRadius = CornerRadius(2f, 2f),
          )
          drawRoundRect(
            color = CyberCyan.copy(alpha = 0.26f),
            topLeft = Offset(w * 0.58f, h * 0.18f),
            size = Size(w * 0.24f, h * 0.20f),
            cornerRadius = CornerRadius(2f, 2f),
          )
          drawCircle(
            color = accent.copy(alpha = 0.35f),
            radius = w * 0.36f,
            center = Offset(cx, cy),
            style = Stroke(1f),
          )
        }

        rotate(degrees = if (isRotatingPreview) 0f else 18f, pivot = Offset(cx, cy)) {
          val arrow =
            Path().apply {
              moveTo(cx, cy - h * 0.17f)
              lineTo(cx + w * 0.12f, cy + h * 0.14f)
              lineTo(cx, cy + h * 0.06f)
              lineTo(cx - w * 0.12f, cy + h * 0.14f)
              close()
            }
          drawPath(arrow, color = accent)
        }
      }
    }
    Text(
      text = label,
      fontFamily = CyberBodyFont,
      fontSize = 10.5.sp,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      color = if (selected) CyberText else CyberTextMuted,
    )
  }
}

@Composable
private fun DisplayHelpBadge(onClick: () -> Unit) {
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
      fontSize = 9.5.sp,
      fontWeight = FontWeight.Bold,
      color = CyberCyan,
    )
  }
}

@Composable
private fun DisplayHelpBox(text: String) {
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .cyberGlassPanel(cutPx = 8f, fillColor = Color(0xDC061329))
        .padding(horizontal = 10.dp, vertical = 6.dp),
  ) {
    Text(
      text = text,
      fontFamily = CyberBodyFont,
      fontSize = 11.sp,
      color = CyberTextMuted,
      lineHeight = 14.sp,
    )
  }
}

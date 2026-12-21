package com.example.ui.hud

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ───────────────────────────────────────────────────────────────────────────
// Cyber-Neon Settings Design Tokens (Original NS Arena palette & typography)
// ───────────────────────────────────────────────────────────────────────────
internal val CyberCyan = Color(0xFF22E6FF)
internal val CyberCyanSoft = Color(0x5522E6FF)
internal val CyberCyanBorder = Color(0x6622E6FF)
internal val CyberCyanBorderStrong = Color(0xBB22E6FF)
internal val CyberMagenta = Color(0xFFFF2E9A)
internal val CyberMagentaSoft = Color(0x3D2E0820)
internal val CyberMagentaBorder = Color(0xDDFF2E9A)
internal val CyberText = Color(0xFFEAF7FF)
internal val CyberTextMuted = Color(0xFF9AC0D9)
internal val CyberGlassBg = Color(0xB8081428) // ~72% dark navy glass
internal val CyberGlassDeep = Color(0xCC050D1C)
internal val CyberTrackOff = Color(0xFF15253E)
internal val CyberBackdropTop = Color(0xE8040B1A)
internal val CyberBackdropMid = Color(0xEC07152B)
internal val CyberBackdropBot = Color(0xF0050E20)

internal val CyberTitleFont: FontFamily = FontFamily(Font(R.font.orbitron, FontWeight.Normal))
internal val CyberBodyFont: FontFamily = FontFamily(Font(R.font.rajdhani, FontWeight.Normal))

/** Angular cut-corner polygon shape matching CSS clip-path aesthetics. */
internal fun cyberCutShape(cutPx: Float = 16f): GenericShape =
  GenericShape { size, _ ->
    val c = cutPx.coerceAtMost(minOf(size.width, size.height) * 0.38f)
    moveTo(c, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width, size.height - c)
    lineTo(size.width - c, size.height)
    lineTo(0f, size.height)
    lineTo(0f, c)
    close()
  }

/** Draws a subtle glowing 1px border around an angular cut-corner panel. */
internal fun Modifier.cyberGlassPanel(
  cutPx: Float = 14f,
  highlighted: Boolean = false,
  fillColor: Color = CyberGlassBg,
): Modifier {
  val borderColor = if (highlighted) CyberMagentaBorder else CyberCyanBorder
  val glowColor = if (highlighted) CyberMagenta.copy(alpha = 0.24f) else CyberCyan.copy(alpha = 0.14f)
  return this
    .drawBehind {
      val c = cutPx.coerceAtMost(minOf(size.width, size.height) * 0.38f)
      val path = Path().apply {
        moveTo(c, 0f)
        lineTo(size.width, 0f)
        lineTo(size.width, size.height - c)
        lineTo(size.width - c, size.height)
        lineTo(0f, size.height)
        lineTo(0f, c)
        close()
      }
      drawPath(path = path, color = fillColor)
      // Subtle top glass sheen
      drawLine(
        color = if (highlighted) CyberMagenta.copy(alpha = 0.28f) else CyberCyan.copy(alpha = 0.18f),
        start = Offset(c, 1f),
        end = Offset(size.width, 1f),
        strokeWidth = 1.5f,
      )
      // Soft outer glow stroke + crisp 1px edge
      drawPath(path = path, color = glowColor, style = Stroke(width = 4.5f))
      drawPath(path = path, color = borderColor, style = Stroke(width = 1.2f))
    }
    .clip(cyberCutShape(cutPx))
}

/** Thin glowing cyan line section header with Orbitron title. */
@Composable
internal fun CyberSectionHeader(
  title: String,
  modifier: Modifier = Modifier,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
  ) {
    Box(
      modifier =
        Modifier.width(12.dp)
          .height(2.dp)
          .background(CyberCyan),
    )
    Spacer(modifier = Modifier.width(6.dp))
    Text(
      text = title.uppercase(),
      fontFamily = CyberTitleFont,
      fontWeight = FontWeight.Bold,
      fontSize = 11.sp,
      letterSpacing = 1.1.sp,
      color = CyberCyan,
      maxLines = 1,
    )
    Spacer(modifier = Modifier.width(8.dp))
    Box(
      modifier =
        Modifier.weight(1f)
          .height(1.dp)
          .background(
            Brush.horizontalGradient(
              listOf(CyberCyan.copy(alpha = 0.72f), CyberCyan.copy(alpha = 0.12f), Color.Transparent)
            )
          ),
    )
  }
}

/** Sliding toggle switch that glows cyan when ON. */
@Composable
internal fun CyberToggleSwitch(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  testTagName: String = "",
) {
  val trackBg by animateColorAsState(
    targetValue = if (checked) CyberCyan.copy(alpha = 0.28f) else CyberTrackOff,
    animationSpec = tween(160),
    label = "cyber_toggle_bg",
  )
  val borderCol by animateColorAsState(
    targetValue = if (checked) CyberCyan else Color(0x555E83A8),
    animationSpec = tween(160),
    label = "cyber_toggle_border",
  )
  val thumbX by animateDpAsState(
    targetValue = if (checked) 22.dp else 3.dp,
    animationSpec = tween(160),
    label = "cyber_toggle_thumb",
  )
  val thumbCol by animateColorAsState(
    targetValue = if (checked) CyberCyan else Color(0xFF7B9AB8),
    animationSpec = tween(160),
    label = "cyber_toggle_knob",
  )

  Box(
    contentAlignment = Alignment.CenterStart,
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .size(width = 44.dp, height = 24.dp)
        .drawBehind {
          if (checked) {
            drawRoundRect(
              color = CyberCyan.copy(alpha = 0.26f),
              topLeft = Offset(-3f, -3f),
              size = Size(size.width + 6f, size.height + 6f),
              cornerRadius = CornerRadius(size.height * 0.65f),
            )
          }
        }
        .clip(RoundedCornerShape(50))
        .background(trackBg)
        .border(1.1.dp, borderCol, RoundedCornerShape(50))
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
        ) { onCheckedChange(!checked) }
        .then(if (testTagName.isNotEmpty()) Modifier.testTag(testTagName) else Modifier),
  ) {
    Box(
      modifier =
        Modifier.offset(x = thumbX)
          .size(18.dp)
          .drawBehind {
            if (checked) {
              drawCircle(color = CyberCyan.copy(alpha = 0.45f), radius = size.minDimension * 0.72f)
            }
          }
          .clip(CircleShape)
          .background(thumbCol),
    )
  }
}

/** Pill-shaped multi-option selector chips. Display labels can differ from internal saved values. */
@Composable
internal fun CyberPillChipsRow(
  options: List<Pair<String, String>>, // (displayLabel, internalValue)
  selectedValue: String,
  onSelect: (String) -> Unit,
  modifier: Modifier = Modifier,
  testTagPrefix: String = "",
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.End),
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier,
  ) {
    options.forEach { (label, internalValue) ->
      val isSel = internalValue == selectedValue
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.clip(RoundedCornerShape(50))
            .background(
              if (isSel) Brush.horizontalGradient(listOf(CyberMagenta.copy(alpha = 0.34f), CyberMagenta.copy(alpha = 0.18f)))
              else Brush.horizontalGradient(listOf(CyberGlassDeep, CyberGlassDeep))
            )
            .border(
              width = if (isSel) 1.2.dp else 0.8.dp,
              color = if (isSel) CyberMagenta else Color(0x4422E6FF),
              shape = RoundedCornerShape(50),
            )
            .clickable { onSelect(internalValue) }
            .padding(horizontal = if (options.size >= 4) 8.dp else 11.dp, vertical = 5.dp)
            .then(
              if (testTagPrefix.isNotEmpty()) {
                Modifier.testTag("${testTagPrefix}_${internalValue.lowercase().replace(' ', '_')}")
              } else {
                Modifier
              }
            ),
      ) {
        Text(
          text = label,
          fontFamily = CyberBodyFont,
          fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
          fontSize = if (options.size >= 4) 10.sp else 11.sp,
          color = if (isSel) CyberText else CyberTextMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

/** Cyber slider: thin glowing cyan track + hexagon thumb handle + cyan number chip. */
@Composable
internal fun CyberHexSliderRow(
  title: String,
  value: Int,
  maxValue: Int = 100,
  onValueChange: (Int) -> Unit,
  modifier: Modifier = Modifier,
  testTagPrefix: String = "",
) {
  val safeMax = maxValue.coerceAtLeast(1)
  val clamped = value.coerceIn(0, safeMax)
  var trackWidthPx by remember { mutableIntStateOf(1) }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    modifier =
      modifier
        .fillMaxWidth()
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
      modifier = Modifier.width(106.dp),
    )

    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.weight(1f)
          .height(26.dp)
          .onSizeChanged { trackWidthPx = it.width.coerceAtLeast(1) }
          .pointerInput(safeMax) {
            detectTapGestures { offset ->
              val ratio = (offset.x / trackWidthPx.toFloat()).coerceIn(0f, 1f)
              onValueChange((ratio * safeMax).roundToInt().coerceIn(0, safeMax))
            }
          }
          .pointerInput(safeMax) {
            detectHorizontalDragGestures { change, _ ->
              change.consume()
              val ratio = (change.position.x / trackWidthPx.toFloat()).coerceIn(0f, 1f)
              onValueChange((ratio * safeMax).roundToInt().coerceIn(0, safeMax))
            }
          }
          .then(if (testTagPrefix.isNotEmpty()) Modifier.testTag("${testTagPrefix}_slider") else Modifier),
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val cy = size.height * 0.5f
        val trackH = 2.6.dp.toPx()
        val ratio = clamped.toFloat() / safeMax.toFloat()
        val hexR = 7.5.dp.toPx()
        val fillX = (hexR + ratio * (w - hexR * 2f)).coerceIn(hexR, (w - hexR).coerceAtLeast(hexR))

        // Dim base track
        drawRoundRect(
          color = Color(0xFF1A314F),
          topLeft = Offset(0f, cy - trackH * 0.5f),
          size = Size(w, trackH),
          cornerRadius = CornerRadius(trackH * 0.5f),
        )
        // Soft glowing active cyan track
        drawRoundRect(
          color = CyberCyan.copy(alpha = 0.28f),
          topLeft = Offset(0f, cy - trackH * 1.4f),
          size = Size(fillX, trackH * 2.8f),
          cornerRadius = CornerRadius(trackH),
        )
        drawRoundRect(
          color = CyberCyan,
          topLeft = Offset(0f, cy - trackH * 0.5f),
          size = Size(fillX, trackH),
          cornerRadius = CornerRadius(trackH * 0.5f),
        )
        // Hexagon handle
        val hexPath = buildHexagonPath(center = Offset(fillX, cy), radius = hexR)
        drawPath(buildHexagonPath(Offset(fillX, cy), hexR + 3.dp.toPx()), color = CyberCyan.copy(alpha = 0.28f))
        drawPath(hexPath, color = CyberGlassDeep)
        drawPath(hexPath, color = CyberCyan, style = Stroke(width = 1.6.dp.toPx()))
        drawCircle(color = CyberCyan, radius = 2.2.dp.toPx(), center = Offset(fillX, cy))
      }
    }

    // Angular cyan number chip
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.width(42.dp)
          .height(24.dp)
          .cyberGlassPanel(cutPx = 7f, fillColor = CyberCyan.copy(alpha = 0.14f))
          .then(if (testTagPrefix.isNotEmpty()) Modifier.testTag("${testTagPrefix}_value") else Modifier),
    ) {
      Text(
        text = "$clamped",
        fontFamily = CyberTitleFont,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        color = CyberCyan,
      )
    }
  }
}

/** Angular cyan or magenta action button. */
@Composable
internal fun CyberActionButton(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  accentColor: Color = CyberCyan,
  filled: Boolean = false,
  testTagName: String = "",
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .height(30.dp)
        .drawBehind {
          val c = 10f.coerceAtMost(minOf(size.width, size.height) * 0.35f)
          val path = Path().apply {
            moveTo(c, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width, size.height - c)
            lineTo(size.width - c, size.height)
            lineTo(0f, size.height)
            lineTo(0f, c)
            close()
          }
          drawPath(path, color = accentColor.copy(alpha = if (filled) 0.30f else 0.14f), style = Stroke(width = 4f))
          drawPath(path, color = if (filled) accentColor else accentColor.copy(alpha = 0.20f))
          drawPath(path, color = accentColor, style = Stroke(width = 1.2f))
        }
        .clip(cyberCutShape(10f))
        .clickable(onClick = onClick)
        .padding(horizontal = 14.dp)
        .then(if (testTagName.isNotEmpty()) Modifier.testTag(testTagName) else Modifier),
  ) {
    Text(
      text = label,
      fontFamily = CyberTitleFont,
      fontWeight = FontWeight.Bold,
      fontSize = 9.5.sp,
      letterSpacing = 0.7.sp,
      color = if (filled) Color(0xFF04101D) else CyberText,
      maxLines = 1,
    )
  }
}

/** Custom SVG-style hexagon icon badge for the left vertical settings rail. */
@Composable
internal fun CyberHexNavIcon(
  section: FreeFireSettingsSection,
  selected: Boolean,
  size: Dp = 36.dp,
) {
  val strokeCol = if (selected) CyberMagenta else CyberCyan.copy(alpha = 0.58f)
  val fillCol = if (selected) CyberMagenta.copy(alpha = 0.24f) else CyberGlassDeep
  val iconCol = if (selected) Color(0xFFFFFFFF) else CyberCyan.copy(alpha = 0.88f)

  Canvas(modifier = Modifier.size(size)) {
    val center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
    val r = this.size.minDimension * 0.44f
    if (selected) {
      drawPath(
        buildHexagonPath(center, r + 3.dp.toPx()),
        color = CyberMagenta.copy(alpha = 0.28f),
      )
      drawPath(
        buildHexagonPath(center, r + 5.5.dp.toPx()),
        color = CyberMagenta.copy(alpha = 0.10f),
      )
    }
    val hex = buildHexagonPath(center, r)
    drawPath(hex, color = fillCol)
    drawPath(hex, color = strokeCol, style = Stroke(width = if (selected) 1.7.dp.toPx() else 1.1.dp.toPx()))
    drawSectionVectorGlyph(section, center, r * 0.52f, iconCol)
  }
}

private fun buildHexagonPath(center: Offset, radius: Float): Path {
  return Path().apply {
    for (i in 0 until 6) {
      val angle = (PI / 3.0 * i - PI / 2.0).toFloat()
      val x = center.x + radius * cos(angle)
      val y = center.y + radius * sin(angle)
      if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
  }
}

private fun DrawScope.drawSectionVectorGlyph(
  section: FreeFireSettingsSection,
  c: Offset,
  r: Float,
  color: Color,
) {
  val sw = 1.45.dp.toPx()
  when (section) {
    FreeFireSettingsSection.IN_MATCH -> {
      // Tactical crosshair reticle
      drawCircle(color = color, radius = r * 0.62f, center = c, style = Stroke(sw))
      drawCircle(color = color, radius = r * 0.16f, center = c)
      drawLine(color, Offset(c.x - r, c.y), Offset(c.x - r * 0.38f, c.y), sw, StrokeCap.Round)
      drawLine(color, Offset(c.x + r * 0.38f, c.y), Offset(c.x + r, c.y), sw, StrokeCap.Round)
      drawLine(color, Offset(c.x, c.y - r), Offset(c.x, c.y - r * 0.38f), sw, StrokeCap.Round)
      drawLine(color, Offset(c.x, c.y + r * 0.38f), Offset(c.x, c.y + r), sw, StrokeCap.Round)
    }
    FreeFireSettingsSection.DISPLAY -> {
      // Wide monitor frame + stand
      drawRoundRect(
        color = color,
        topLeft = Offset(c.x - r * 0.9f, c.y - r * 0.62f),
        size = Size(r * 1.8f, r * 1.05f),
        cornerRadius = CornerRadius(2f, 2f),
        style = Stroke(sw),
      )
      drawLine(color, Offset(c.x - r * 0.42f, c.y + r * 0.68f), Offset(c.x + r * 0.42f, c.y + r * 0.68f), sw, StrokeCap.Round)
      drawLine(color, Offset(c.x, c.y + r * 0.43f), Offset(c.x, c.y + r * 0.68f), sw, StrokeCap.Round)
    }
    FreeFireSettingsSection.SOUND -> {
      // Audio waveform bars
      val barH = listOf(0.45f, 0.95f, 0.65f, 0.85f, 0.40f)
      barH.forEachIndexed { idx, frac ->
        val x = c.x - r * 0.82f + idx * (r * 0.41f)
        val hh = r * frac * 0.85f
        drawLine(color, Offset(x, c.y - hh), Offset(x, c.y + hh), sw * 1.15f, StrokeCap.Round)
      }
    }
    FreeFireSettingsSection.RECORDING -> {
      // Camera lens / record circle
      drawCircle(color = color, radius = r * 0.82f, center = c, style = Stroke(sw))
      drawCircle(color = color, radius = r * 0.34f, center = c)
    }
    FreeFireSettingsSection.NOTIFICATION -> {
      // Bell / alert icon
      val bell = Path().apply {
        moveTo(c.x, c.y - r * 0.86f)
        cubicTo(c.x + r * 0.62f, c.y - r * 0.72f, c.x + r * 0.56f, c.y + r * 0.12f, c.x + r * 0.80f, c.y + r * 0.42f)
        lineTo(c.x - r * 0.80f, c.y + r * 0.42f)
        cubicTo(c.x - r * 0.56f, c.y + r * 0.12f, c.x - r * 0.62f, c.y - r * 0.72f, c.x, c.y - r * 0.86f)
        close()
      }
      drawPath(bell, color = color, style = Stroke(sw))
      drawCircle(color = color, radius = r * 0.18f, center = Offset(c.x, c.y + r * 0.66f))
    }
    FreeFireSettingsSection.ACCOUNT_BASIC -> {
      // Shield + operator dot
      val shield = Path().apply {
        moveTo(c.x, c.y - r * 0.88f)
        lineTo(c.x + r * 0.76f, c.y - r * 0.52f)
        lineTo(c.x + r * 0.64f, c.y + r * 0.25f)
        lineTo(c.x, c.y + r * 0.90f)
        lineTo(c.x - r * 0.64f, c.y + r * 0.25f)
        lineTo(c.x - r * 0.76f, c.y - r * 0.52f)
        close()
      }
      drawPath(shield, color = color, style = Stroke(sw))
      drawCircle(color = color, radius = r * 0.22f, center = Offset(c.x, c.y - r * 0.10f))
    }
  }
}

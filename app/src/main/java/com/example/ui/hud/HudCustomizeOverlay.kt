package com.example.ui.hud

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.state.HudElementId
import com.example.game.state.HudLayoutConfig
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GoldenHour
import com.example.ui.theme.NeonPink
import com.example.ui.theme.SunsetCoral
import kotlin.math.round
import kotlin.math.roundToInt

private val FfPanelDark = Color(0xDF1B2029)
private val FfPanelHeaderBtn = Color(0xFFE7EAEF)
private val FfPanelSlotBg = Color(0xFF10131A)
private val FfSaveGold = Color(0xFFFFB400)
private val FfSliderOrange = Color(0xFFFFA726)
private val FfSelectRing = Color(0xFFF5C43D)

@Composable
private fun rememberDraggableHudModifier(
  id: HudElementId,
  draft: HudLayoutConfig,
  containerWidthPx: Float,
  containerHeightPx: Float,
  smartAdjust: Boolean,
  onSelect: () -> Unit,
  onDragNormTarget: (Float, Float, Boolean) -> Unit,
): Modifier {
  var nodeCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
  val latestDraft by rememberUpdatedState(draft)
  val latestOnSelect by rememberUpdatedState(onSelect)
  val latestOnDragTarget by rememberUpdatedState(onDragNormTarget)
  val latestSmart by rememberUpdatedState(smartAdjust)

  return Modifier
    .hudElementOffset(id, draft, containerWidthPx, containerHeightPx)
    .onGloballyPositioned { nodeCoords = it }
    .pointerInput(id, containerWidthPx, containerHeightPx) {
      awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        down.consume()
        latestOnSelect()
        val startOffset = latestDraft.offsetOf(id)
        val startWin = nodeCoords?.localToWindow(down.position) ?: down.position
        while (true) {
          val event = awaitPointerEvent()
          val change = event.changes.firstOrNull { it.id == down.id }
          if (change == null || !change.pressed) break
          change.consume()
          val curWin = nodeCoords?.localToWindow(change.position) ?: change.position
          val totalDx = curWin.x - startWin.x
          val totalDy = curWin.y - startWin.y
          if (containerWidthPx > 1f && containerHeightPx > 1f && (totalDx != 0f || totalDy != 0f)) {
            latestOnDragTarget(
              startOffset.normX + totalDx / containerWidthPx,
              startOffset.normY + totalDy / containerHeightPx,
              latestSmart,
            )
          }
        }
      }
    }
}

@Composable
fun HudCustomizeOverlay(
  initialConfig: HudLayoutConfig,
  selectedSlot: Int = 1,
  throwableSlotMode: String = "Single Slot",
  onSelectSlot: (Int) -> HudLayoutConfig = { initialConfig },
  onCloudUpload: (Int, HudLayoutConfig) -> Unit = { _, _ -> },
  onSave: (Int, HudLayoutConfig) -> Unit,
  onCancel: () -> Unit,
) {
  val context = LocalContext.current
  var activeSlot by remember(selectedSlot) { mutableIntStateOf(selectedSlot.coerceIn(1, 4)) }
  var draft by remember(initialConfig, selectedSlot) { mutableStateOf(initialConfig) }
  var selectedId by remember { mutableStateOf(HudElementId.HELP_UP) }
  var smartAdjust by remember { mutableStateOf(false) }
  var showSmartHelp by remember { mutableStateOf(false) }
  var previewDriving by remember { mutableStateOf(false) }
  var statusToast by remember { mutableStateOf<String?>(null) }
  var panelDragPx by remember { mutableStateOf(Offset.Zero) }
  var panelCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

  BackHandler(onBack = onCancel)

  fun applyDragTarget(id: HudElementId, targetNormX: Float, targetNormY: Float, snap: Boolean) {
    val nx = if (snap) round(targetNormX * 50f) / 50f else targetNormX
    val ny = if (snap) round(targetNormY * 50f) / 50f else targetNormY
    draft = draft.withElementOffset(id, nx, ny)
  }

  val selectedOpacityPct = draft.opacityPercentOf(selectedId)
  val selectedSizePct = draft.sizePercentOf(selectedId)

  BoxWithConstraints(
    modifier =
      Modifier.fillMaxSize()
        .background(Color(0x8A0B0E14))
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 6.dp, vertical = 4.dp)
        .testTag("hud_customize_overlay")
  ) {
    val compact = maxHeight <= 520.dp || maxWidth <= 960.dp
    val density = LocalDensity.current
    val containerW = with(density) { maxWidth.toPx() }
    val containerH = with(density) { maxHeight.toPx() }
    val scaleUnit = if (compact) 0.78f else 1f

    if (smartAdjust) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val cols = 12
        val rows = 6
        for (c in 1 until cols) {
          val x = size.width * (c / cols.toFloat())
          drawLine(Color.White.copy(alpha = 0.08f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        }
        for (r in 1 until rows) {
          val y = size.height * (r / rows.toFloat())
          drawLine(Color.White.copy(alpha = 0.08f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        }
      }
    }

    fun isSel(id: HudElementId): Boolean = selectedId == id
    fun select(id: HudElementId) {
      selectedId = id
      statusToast = null
    }

    @Composable
    fun dragMod(id: HudElementId): Modifier =
      rememberDraggableHudModifier(
        id = id,
        draft = draft,
        containerWidthPx = containerW,
        containerHeightPx = containerH,
        smartAdjust = smartAdjust,
        onSelect = { select(id) },
        onDragNormTarget = { nx, ny, snap -> applyDragTarget(id, nx, ny, snap) },
      )

    // =========================================================================
    // TOP-LEFT: Independent Minimap, Voice/Mic/Wifi/Eye, Emote, Quick Chat, Pet, Cam
    // =========================================================================
    val baseRadarDp = (if (compact) 70f else 94f).dp
    val radarDp = ((if (compact) 70f else 94f) * draft.effectiveScale(HudElementId.MINIMAP)).dp
    HudPreviewSelectable(
      selected = isSel(HudElementId.MINIMAP),
      tag = "hud_preview_minimap",
      modifier = Modifier.align(Alignment.TopStart).then(dragMod(HudElementId.MINIMAP)),
    ) {
      Box(
        modifier =
          Modifier.size(radarDp)
            .clip(RoundedCornerShape(3.dp))
            .background(Color(0xCC2C3A33))
            .border(1.2.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(3.dp)),
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          drawRect(Color(0xFF4F7A8A), size = androidx.compose.ui.geometry.Size(size.width * 0.42f, size.height))
          drawLine(Color(0xFF9FB5A2), Offset(0f, size.height * 0.45f), Offset(size.width, size.height * 0.60f), 2f)
          drawLine(Color(0xFF9FB5A2), Offset(size.width * 0.62f, 0f), Offset(size.width * 0.48f, size.height), 2f)
          drawCircle(Color.White.copy(alpha = 0.35f), size.minDimension * 0.38f, style = androidx.compose.ui.graphics.drawscope.Stroke(1.3f))
        }
      }
    }

    val voiceS = scaleUnit * draft.effectiveScale(HudElementId.VOICE_HUD)
    HudPreviewSelectable(
      selected = isSel(HudElementId.VOICE_HUD),
      tag = "hud_preview_voice",
      modifier =
        Modifier.align(Alignment.TopStart)
          .offset(x = baseRadarDp + 10.dp)
          .then(dragMod(HudElementId.VOICE_HUD)),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((5f * voiceS).dp),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy((4f * voiceS).dp)) {
          FreeFireHudCircleGlyph(
            glyph = FreeFireHudGlyph.SPEAKER_ON,
            diameter = (28f * voiceS).dp,
          )
          FreeFireHudCircleGlyph(
            glyph = FreeFireHudGlyph.MIC_ON,
            diameter = (28f * voiceS).dp,
          )
        }
        Icon(Icons.Filled.Wifi, contentDescription = null, tint = Color.White, modifier = Modifier.size((15f * voiceS).dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          FreeFireHudGlyphIcon(FreeFireHudGlyph.FREE_LOOK_EYE, modifier = Modifier.size((15f * voiceS).dp))
          Text("1", fontSize = (10f * voiceS).sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
      }
    }

    val previewSocialY = (if (compact) 68f else 82f).dp
    val previewSocialStart = baseRadarDp + 10.dp
    val previewSocialStep = (if (compact) 32f else 42f).dp

    val emoteS = scaleUnit * draft.effectiveScale(HudElementId.EMOTE)
    val emoteD = (40f * emoteS).dp
    HudPreviewSelectable(
      selected = isSel(HudElementId.EMOTE),
      tag = "hud_preview_emote",
      modifier =
        Modifier.align(Alignment.TopStart)
          .offset(x = previewSocialStart + 16.dp - (emoteD + 6.dp) * 0.5f, y = previewSocialY - (emoteD + 6.dp) * 0.5f)
          .then(dragMod(HudElementId.EMOTE)),
    ) {
      FreeFireHudCircleGlyph(FreeFireHudGlyph.EMOTE_SMILE, diameter = emoteD)
    }

    val chatS = scaleUnit * draft.effectiveScale(HudElementId.QUICK_CHAT)
    val chatD = (34f * chatS).dp
    HudPreviewSelectable(
      selected = isSel(HudElementId.QUICK_CHAT),
      tag = "hud_preview_quick_chat",
      modifier =
        Modifier.align(Alignment.TopStart)
          .offset(x = previewSocialStart + 16.dp + previewSocialStep - (chatD + 6.dp) * 0.5f, y = previewSocialY - (chatD + 6.dp) * 0.5f)
          .then(dragMod(HudElementId.QUICK_CHAT)),
    ) {
      FreeFireHudCircleGlyph(FreeFireHudGlyph.QUICK_CHAT_BUBBLE, diameter = chatD)
    }

    val petS = scaleUnit * draft.effectiveScale(HudElementId.PET_ACTION)
    val petD = (32f * petS).dp
    HudPreviewSelectable(
      selected = isSel(HudElementId.PET_ACTION),
      tag = "hud_preview_pet",
      modifier =
        Modifier.align(Alignment.TopStart)
          .offset(x = previewSocialStart + 16.dp + previewSocialStep * 2f - (petD + 6.dp) * 0.5f, y = previewSocialY - (petD + 6.dp) * 0.5f)
          .then(dragMod(HudElementId.PET_ACTION)),
    ) {
      FreeFireHudCircleGlyph(FreeFireHudGlyph.PET_PAW, diameter = petD)
    }

    val camS = scaleUnit * draft.effectiveScale(HudElementId.CAMERA_MODE)
    val camD = (32f * camS).dp
    HudPreviewSelectable(
      selected = isSel(HudElementId.CAMERA_MODE),
      tag = "hud_preview_camera",
      modifier =
        Modifier.align(Alignment.TopStart)
          .offset(x = previewSocialStart + 16.dp + previewSocialStep * 3f - (camD + 6.dp) * 0.5f, y = previewSocialY - (camD + 6.dp) * 0.5f)
          .then(dragMod(HudElementId.CAMERA_MODE)),
    ) {
      FreeFireHudCircleGlyph(FreeFireHudGlyph.CAMERA_SNAP, diameter = camD)
    }

    // =========================================================================
    // LEFT & BOTTOM-LEFT: Independent Sprint, Left Fire, Throwable, Medkit, Bag, Joystick
    // =========================================================================
    if (!previewDriving) {
      val baseJoyDp = (if (compact) 84f else 108f).dp
      val joyDp = ((if (compact) 84f else 108f) * draft.effectiveScale(HudElementId.JOYSTICK)).dp

      // Sprint Circle (center-anchored independently)
      val sprintS = scaleUnit * draft.effectiveScale(HudElementId.SPRINT)
      val sprintD = (66f * sprintS).dp
      HudPreviewSelectable(
        selected = isSel(HudElementId.SPRINT),
        tag = "hud_preview_sprint",
        modifier =
          Modifier.align(Alignment.BottomStart)
            .offset(
              x = baseJoyDp * 0.50f - (sprintD + 6.dp) * 0.5f,
              y = -(baseJoyDp + (if (compact) 46f else 56f).dp - (sprintD + 6.dp) * 0.5f),
            )
            .then(dragMod(HudElementId.SPRINT)),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(sprintD)
              .clip(CircleShape)
              .background(Color(0x9E262B34))
              .border(1.4.dp, Color.White.copy(alpha = 0.45f), CircleShape),
        ) {
          FreeFirePostureVectorIcon(FreeFirePostureKind.RUN, tint = Color.White, modifier = Modifier.size((46f * sprintS).dp))
        }
      }

      // Left Fire (independent center anchor)
      val leftFireS = scaleUnit * draft.effectiveScale(HudElementId.LEFT_FIRE)
      val leftFireD = (48f * leftFireS).dp
      HudPreviewSelectable(
        selected = isSel(HudElementId.LEFT_FIRE),
        tag = "hud_preview_left_fire",
        modifier =
          Modifier.align(Alignment.BottomStart)
            .offset(
              x = baseJoyDp + (if (compact) 62f else 78f).dp - (leftFireD + 6.dp) * 0.5f,
              y = -(baseJoyDp * 0.72f + 16.dp - (leftFireD + 6.dp) * 0.5f),
            )
            .then(dragMod(HudElementId.LEFT_FIRE)),
      ) {
        FreeFireHudCircleGlyph(FreeFireHudGlyph.FIRE_BLAST, diameter = leftFireD)
      }

      // Medkit (independent center anchor)
      val medS = scaleUnit * draft.effectiveScale(HudElementId.MEDKIT)
      val medD = (46f * medS).dp
      HudPreviewSelectable(
        selected = isSel(HudElementId.MEDKIT),
        tag = "hud_preview_medkit",
        modifier =
          Modifier.align(Alignment.BottomStart)
            .offset(
              x = baseJoyDp + 24.dp - (medD + 6.dp) * 0.5f,
              y = -(baseJoyDp * 0.68f + 16.dp - (medD + 6.dp) * 0.5f),
            )
            .then(dragMod(HudElementId.MEDKIT)),
      ) {
        Box {
          FreeFireHudCircleGlyph(FreeFireHudGlyph.MEDKIT_PLUS, diameter = medD)
          Text(
            text = "2",
            fontSize = (9f * medS).sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 5.dp, bottom = 2.dp),
          )
        }
      }

      // Backpack (independent center anchor)
      val bagS = scaleUnit * draft.effectiveScale(HudElementId.BACKPACK)
      val bagD = (56f * bagS).dp
      HudPreviewSelectable(
        selected = isSel(HudElementId.BACKPACK),
        tag = "hud_preview_backpack",
        modifier =
          Modifier.align(Alignment.BottomStart)
            .offset(
              x = baseJoyDp + 24.dp - (bagD + 6.dp) * 0.5f,
              y = -(30.dp - (bagD + 6.dp) * 0.5f),
            )
            .then(dragMod(HudElementId.BACKPACK)),
      ) {
        FreeFireHudCircleGlyph(FreeFireHudGlyph.BACKPACK_PACK, diameter = bagD)
      }

      // Joystick (independent center anchor)
      HudPreviewSelectable(
        selected = isSel(HudElementId.JOYSTICK),
        tag = "hud_preview_joystick",
        modifier =
          Modifier.align(Alignment.BottomStart)
            .offset(
              x = baseJoyDp * 0.5f - (joyDp + 6.dp) * 0.5f,
              y = -(baseJoyDp * 0.5f + 4.dp - (joyDp + 6.dp) * 0.5f),
            )
            .then(dragMod(HudElementId.JOYSTICK)),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(joyDp)
              .clip(CircleShape)
              .background(Color(0x5512161E))
              .border(1.4.dp, Color.White.copy(alpha = 0.45f), CircleShape),
        ) {
          Box(
            modifier =
              Modifier.size(joyDp * 0.36f)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.70f))
                .border(1.dp, Color.White, CircleShape)
          )
        }
      }
    } else {
      val steerS = scaleUnit * draft.effectiveScale(HudElementId.DRIVING_PAD)
      HudPreviewSelectable(
        selected = isSel(HudElementId.DRIVING_PAD),
        tag = "hud_preview_driving_left",
        modifier = Modifier.align(Alignment.BottomStart).padding(10.dp).then(dragMod(HudElementId.DRIVING_PAD)),
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          SmallDriveBox("LEFT", Icons.AutoMirrored.Filled.KeyboardArrowLeft, steerS)
          SmallDriveBox("RIGHT", Icons.AutoMirrored.Filled.KeyboardArrowRight, steerS)
        }
      }
      val pedS = scaleUnit * draft.effectiveScale(HudElementId.DRIVING_PEDALS)
      HudPreviewSelectable(
        selected = isSel(HudElementId.DRIVING_PEDALS),
        tag = "hud_preview_driving_right",
        modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp).then(dragMod(HudElementId.DRIVING_PEDALS)),
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
          SmallDriveBox("DRIFT", Icons.Filled.Speed, pedS)
          SmallDriveBox("REV", Icons.Filled.ArrowUpward, pedS)
          SmallDriveBox("GAS", Icons.Filled.ArrowUpward, pedS)
        }
      }
    }

    // =========================================================================
    // CENTER-BOTTOM & CENTER-TOP: Independent Help-Up, Kill Feed, Skill Bar, EP/HP
    // =========================================================================
    val statusS = scaleUnit * draft.effectiveScale(HudElementId.STATUS_BAR)
    HudPreviewSelectable(
      selected = isSel(HudElementId.STATUS_BAR),
      tag = "hud_preview_status",
      modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp).then(dragMod(HudElementId.STATUS_BAR)),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text("EP 250/250", fontSize = (8f * statusS).sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFCA28))
          Text("HP 200/200", fontSize = (8f * statusS).sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Box(modifier = Modifier.width((126f * statusS).dp).height((4f * statusS).dp).background(Color(0xFFFFB300)))
          Box(modifier = Modifier.width((126f * statusS).dp).height((5f * statusS).dp).background(Color.White))
        }
      }
    }

    val helpS = scaleUnit * draft.effectiveScale(HudElementId.HELP_UP)
    val helpD = (44f * helpS).dp
    HudPreviewSelectable(
      selected = isSel(HudElementId.HELP_UP),
      tag = "hud_preview_help_up",
      modifier =
        Modifier.align(Alignment.BottomCenter)
          .offset(y = -(64.dp - (helpD + 6.dp) * 0.5f))
          .then(dragMod(HudElementId.HELP_UP)),
    ) {
      FreeFireHudCircleGlyph(
        glyph = FreeFireHudGlyph.HELP_UP_HEART,
        diameter = helpD,
        borderColor = if (isSel(HudElementId.HELP_UP)) FfSelectRing else Color.White.copy(alpha = 0.55f),
        borderWidth = if (isSel(HudElementId.HELP_UP)) 2.dp else 1.2.dp,
      )
    }

    val feedS = scaleUnit * draft.effectiveScale(HudElementId.KILL_FEED)
    HudPreviewSelectable(
      selected = isSel(HudElementId.KILL_FEED),
      tag = "hud_preview_kill_feed",
      modifier =
        Modifier.align(Alignment.BottomCenter)
          .offset(y = -(42.dp))
          .then(dragMod(HudElementId.KILL_FEED)),
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = "RIVAL ST [M60] × RIVAL ER",
          fontSize = (7.2f * feedS).coerceIn(5.5f, 15f).sp,
          color = Color.White,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "SAFE ZONE SHRUNK · RADIUS 740m",
          fontSize = (7.2f * feedS).coerceIn(5.5f, 15f).sp,
          color = Color.White.copy(alpha = 0.92f),
          fontWeight = FontWeight.Medium,
        )
      }
    }

    val skillS = scaleUnit * draft.effectiveScale(HudElementId.SKILL_BAR)
    HudPreviewSelectable(
      selected = isSel(HudElementId.SKILL_BAR),
      tag = "hud_preview_skills",
      modifier =
        Modifier.align(Alignment.TopStart)
          .padding(top = baseRadarDp + (if (compact) 46.dp else 54.dp))
          .then(dragMod(HudElementId.SKILL_BAR)),
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Filled.Star, contentDescription = null, tint = Color.White, modifier = Modifier.size((16f * skillS).dp))
        listOf(Color(0xFFFF8A3D), Color(0xFF29B6F6), Color(0xFF90CAF9)).forEach { col ->
          Box(
            modifier =
              Modifier.size((16f * skillS).dp)
                .clip(RoundedCornerShape(3.dp))
                .background(col.copy(alpha = 0.85f))
          )
        }
      }
    }

    // =========================================================================
    // TOP-RIGHT: Independent Alive/Kills/Settings, Smart Message, Weapon Slots
    // =========================================================================
    val topS = scaleUnit * draft.effectiveScale(HudElementId.TOP_UTILITIES)
    HudPreviewSelectable(
      selected = isSel(HudElementId.TOP_UTILITIES),
      tag = "hud_preview_top_utilities",
      modifier = Modifier.align(Alignment.TopEnd).then(dragMod(HudElementId.TOP_UTILITIES)),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((8f * topS).dp),
        modifier =
          Modifier.clip(RoundedCornerShape(4.dp))
            .background(Color(0x9912161E))
            .padding(horizontal = 6.dp, vertical = 2.dp),
      ) {
        Box(
          modifier =
            Modifier.clip(RoundedCornerShape(3.dp))
              .background(Color(0xAA263238))
              .padding(horizontal = 5.dp, vertical = 1.dp),
        ) {
          Text("AUTO", fontSize = (8.5f * topS).sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
        Text("ALIVE 0", fontSize = (9.5f * topS).sp, fontWeight = FontWeight.Bold, color = ElectricCyan)
        Text("KILL 0", fontSize = (9.5f * topS).sp, fontWeight = FontWeight.Bold, color = SunsetCoral)
        Icon(Icons.Filled.Settings, contentDescription = null, tint = Color.White, modifier = Modifier.size((15f * topS).dp))
      }
    }

    val smartS = scaleUnit * draft.effectiveScale(HudElementId.SMART_MSG)
    HudPreviewSelectable(
      selected = isSel(HudElementId.SMART_MSG),
      tag = "hud_preview_smart_msg",
      modifier =
        Modifier.align(Alignment.TopEnd)
          .padding(top = (if (compact) 32f else 38f).dp)
          .then(dragMod(HudElementId.SMART_MSG)),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier =
          Modifier.clip(RoundedCornerShape(14.dp))
            .background(Color(0xB8181D26))
            .border(0.9.dp, FfSaveGold.copy(alpha = 0.75f), RoundedCornerShape(14.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
      ) {
        Icon(Icons.Filled.ThumbUp, contentDescription = null, tint = FfSaveGold, modifier = Modifier.size((11f * smartS).dp))
        Text("Smart Message", fontSize = (8.5f * smartS).sp, fontWeight = FontWeight.Bold, color = Color.White)
        FreeFireHudGlyphIcon(FreeFireHudGlyph.EXIT_DOOR, tint = Color.White, modifier = Modifier.size((12f * smartS).dp))
      }
    }

    // Bottom-right 3-slot Weapon Switch HUD preview (independent anchor)
    val wpnS = (if (compact) 0.80f else 0.94f) * draft.effectiveScale(HudElementId.ACTION_PILLS)
    HudPreviewSelectable(
      selected = isSel(HudElementId.ACTION_PILLS),
      tag = "hud_preview_action_pills",
      modifier =
        Modifier.align(Alignment.BottomEnd)
          .padding(end = (8f * scaleUnit).dp, bottom = ((if (compact) 134f else 142f) * scaleUnit).dp)
          .then(dragMod(HudElementId.ACTION_PILLS)),
    ) {
      NeonWeaponSwitchHud(
        primaryWeapon = com.example.game.state.WeaponType.AK47,
        primaryAmmo = 30,
        primaryMaxAmmo = 30,
        secondaryWeapon = com.example.game.state.WeaponType.MP5,
        secondaryAmmo = 30,
        secondaryMaxAmmo = 30,
        reserveAmmo = 120,
        activeSlotIndex = 0,
        isReloading = false,
        reloadProgress = 0f,
        onSelectPrimary = {},
        onSelectSecondary = {},
        onSelectFist = {},
        onQuickSwap = {},
        uiScale = wpnS,
      )
    }

    // =========================================================================
    // BOTTOM-RIGHT ON-FOOT COMBAT CLUSTER (Every icon independently center-anchored!)
    // =========================================================================
    if (!previewDriving) {
      val ctxS = scaleUnit * draft.effectiveScale(HudElementId.CONTEXT_ACTION)
      HudPreviewSelectable(
        selected = isSel(HudElementId.CONTEXT_ACTION),
        tag = "hud_preview_context",
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .offset(x = -(8f * scaleUnit).dp, y = -(136f * scaleUnit).dp)
            .then(dragMod(HudElementId.CONTEXT_ACTION)),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size((34f * ctxS).dp)
              .clip(RoundedCornerShape(4.dp))
              .background(Color(0xCC2C2612))
              .border(1.2.dp, FfSaveGold, RoundedCornerShape(4.dp)),
        ) {
          Icon(Icons.Filled.ArrowUpward, contentDescription = null, tint = FfSaveGold, modifier = Modifier.size((20f * ctxS).dp))
        }
      }

      val eyeS = scaleUnit * draft.effectiveScale(HudElementId.FREE_LOOK)
      val eyeD = (40f * eyeS).dp
      HudPreviewSelectable(
        selected = isSel(HudElementId.FREE_LOOK),
        tag = "hud_preview_free_look",
        modifier =
          Modifier.align(Alignment.CenterEnd)
            .padding(end = 10.dp, bottom = 54.dp)
            .then(dragMod(HudElementId.FREE_LOOK)),
      ) {
        FreeFireHudCircleGlyph(FreeFireHudGlyph.FREE_LOOK_EYE, diameter = eyeD)
      }

      val glooS = scaleUnit * draft.effectiveScale(HudElementId.GLOO_WALL)
      val glooD = (48f * glooS).dp
      HudPreviewSelectable(
        selected = isSel(HudElementId.GLOO_WALL),
        tag = "hud_preview_gloo",
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .offset(
              x = -((98f * scaleUnit).dp - (glooD + 6.dp) * 0.5f),
              y = -((104f * scaleUnit).dp - (glooD + 6.dp) * 0.5f),
            )
            .then(dragMod(HudElementId.GLOO_WALL)),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(glooD)
              .clip(CircleShape)
              .background(Color(0xB8141820))
              .border(1.3.dp, ElectricCyan.copy(alpha = 0.85f), CircleShape),
        ) {
          Icon(
            imageVector = Icons.Filled.Shield,
            contentDescription = "Gloo Wall",
            tint = Color.White,
            modifier = Modifier.size(glooD * 0.52f),
          )
          Text(
            text = "2",
            fontSize = (9f * glooS).sp,
            fontWeight = FontWeight.ExtraBold,
            color = ElectricCyan,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 4.dp, bottom = 2.dp),
          )
          if (throwableSlotMode != "Double Slot") {
            Icon(
              imageVector = Icons.Filled.SwapHoriz,
              contentDescription = null,
              tint = Color.White.copy(alpha = 0.80f),
              modifier = Modifier.align(Alignment.TopEnd).padding(top = 3.dp, end = 3.dp).size((10f * glooS).dp),
            )
          }
        }
      }

      if (throwableSlotMode == "Double Slot") {
        val fragS = scaleUnit * draft.effectiveScale(HudElementId.FRAG_GRENADE)
        val fragD = (44f * fragS).dp
        HudPreviewSelectable(
          selected = isSel(HudElementId.FRAG_GRENADE),
          tag = "hud_preview_frag",
          modifier =
            Modifier.align(Alignment.BottomEnd)
              .offset(
                x = -((282f * scaleUnit).dp - (fragD + 6.dp) * 0.5f),
                y = -((92f * scaleUnit).dp - (fragD + 6.dp) * 0.5f),
              )
              .then(dragMod(HudElementId.FRAG_GRENADE)),
        ) {
          FreeFireHudCircleGlyph(FreeFireHudGlyph.GRENADE_PINEAPPLE, diameter = fragD)
        }
      }

      val reloadS = scaleUnit * draft.effectiveScale(HudElementId.RELOAD)
      val reloadD = (48f * reloadS).dp
      HudPreviewSelectable(
        selected = isSel(HudElementId.RELOAD),
        tag = "hud_preview_reload",
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .offset(
              x = -((168f * scaleUnit).dp - (reloadD + 6.dp) * 0.5f),
              y = -((92f * scaleUnit).dp - (reloadD + 6.dp) * 0.5f),
            )
            .then(dragMod(HudElementId.RELOAD)),
      ) {
        FreeFireHudCircleGlyph(FreeFireHudGlyph.RELOAD_MAG, diameter = reloadD)
      }

      val jumpS = scaleUnit * draft.effectiveScale(HudElementId.JUMP)
      val jumpD = (54f * jumpS).dp
      HudPreviewSelectable(
        selected = isSel(HudElementId.JUMP),
        tag = "hud_preview_jump",
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .offset(
              x = -((28f * scaleUnit).dp - (jumpD + 6.dp) * 0.5f),
              y = -((92f * scaleUnit).dp - (jumpD + 6.dp) * 0.5f),
            )
            .then(dragMod(HudElementId.JUMP)),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(jumpD)
              .clip(CircleShape)
              .background(Color(0x9E141820))
              .border(1.2.dp, Color.White.copy(alpha = 0.45f), CircleShape),
        ) {
          FreeFirePostureVectorIcon(FreeFirePostureKind.JUMP, tint = Color.White, modifier = Modifier.size((36f * jumpS).dp))
        }
      }

      val scopeS = scaleUnit * draft.effectiveScale(HudElementId.SCOPE)
      val scopeD = (52f * scopeS).dp
      HudPreviewSelectable(
        selected = isSel(HudElementId.SCOPE),
        tag = "hud_preview_scope",
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .offset(
              x = -((226f * scaleUnit).dp - (scopeD + 6.dp) * 0.5f),
              y = -((30f * scaleUnit).dp - (scopeD + 6.dp) * 0.5f),
            )
            .then(dragMod(HudElementId.SCOPE)),
      ) {
        FreeFireHudCircleGlyph(FreeFireHudGlyph.SCOPE_RETICLE, diameter = scopeD)
      }

      val sleepS = scaleUnit * draft.effectiveScale(HudElementId.SLEEP)
      val sleepD = (52f * sleepS).dp
      HudPreviewSelectable(
        selected = isSel(HudElementId.SLEEP),
        tag = "hud_preview_sleep",
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .offset(
              x = -((168f * scaleUnit).dp - (sleepD + 6.dp) * 0.5f),
              y = -((30f * scaleUnit).dp - (sleepD + 6.dp) * 0.5f),
            )
            .then(dragMod(HudElementId.SLEEP)),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(sleepD)
              .clip(CircleShape)
              .background(Color(0x9E141820))
              .border(1.2.dp, Color.White.copy(alpha = 0.45f), CircleShape),
        ) {
          FreeFirePostureVectorIcon(FreeFirePostureKind.SLEEP, tint = Color.White, modifier = Modifier.size((32f * sleepS).dp))
        }
      }

      val shootS = scaleUnit * draft.effectiveScale(HudElementId.SHOOT)
      val shootD = (74f * shootS).dp
      HudPreviewSelectable(
        selected = isSel(HudElementId.SHOOT),
        tag = "hud_preview_shoot",
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .offset(
              x = -((98f * scaleUnit).dp - (shootD + 6.dp) * 0.5f),
              y = -((38f * scaleUnit).dp - (shootD + 6.dp) * 0.5f),
            )
            .then(dragMod(HudElementId.SHOOT)),
      ) {
        FreeFireHudCircleGlyph(FreeFireHudGlyph.FIRE_BLAST, diameter = shootD)
      }

      val sitS = scaleUnit * draft.effectiveScale(HudElementId.SIT)
      val sitD = (54f * sitS).dp
      HudPreviewSelectable(
        selected = isSel(HudElementId.SIT),
        tag = "hud_preview_sit",
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .offset(
              x = -((28f * scaleUnit).dp - (sitD + 6.dp) * 0.5f),
              y = -((30f * scaleUnit).dp - (sitD + 6.dp) * 0.5f),
            )
            .then(dragMod(HudElementId.SIT)),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(sitD)
              .clip(CircleShape)
              .background(Color(0x9E141820))
              .border(1.2.dp, Color.White.copy(alpha = 0.45f), CircleShape),
        ) {
          FreeFirePostureVectorIcon(FreeFirePostureKind.SIT, tint = Color.White, modifier = Modifier.size((34f * sitS).dp))
        }
      }
    }

    // =========================================================================
    // TOP-CENTER FREE FIRE CUSTOM HUD EDITOR PANEL (Exact match to oo_2823b1d7.jpeg)
    // =========================================================================
    Column(
      verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
      modifier =
        Modifier.align(Alignment.TopCenter)
          .offset { IntOffset(panelDragPx.x.roundToInt(), panelDragPx.y.roundToInt()) }
          .widthIn(min = 260.dp, max = if (compact) 300.dp else 330.dp)
          .clip(RoundedCornerShape(3.dp))
          .background(FfPanelDark)
          .border(0.8.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(3.dp))
          .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
      // Row 1: [Exit]  <  [HUD 1]  >  [Cloud Upload]  (also draggable!)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier =
          Modifier.fillMaxWidth()
            .onGloballyPositioned { panelCoords = it }
            .pointerInput(containerW, containerH) {
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                var lastWin = panelCoords?.localToWindow(down.position) ?: down.position
                while (true) {
                  val event = awaitPointerEvent()
                  val change = event.changes.firstOrNull { it.id == down.id }
                  if (change == null || !change.pressed) break
                  change.consume()
                  val curWin = panelCoords?.localToWindow(change.position) ?: change.position
                  val dx = curWin.x - lastWin.x
                  val dy = curWin.y - lastWin.y
                  lastWin = curWin
                  panelDragPx =
                    Offset(
                      x = (panelDragPx.x + dx).coerceIn(-containerW * 0.34f, containerW * 0.34f),
                      y = (panelDragPx.y + dy).coerceIn(-containerH * 0.10f, containerH * 0.55f),
                    )
                }
              }
            },
      ) {
        // Exit Door Button (Close / Cancel)
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.weight(1f)
              .height(26.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(FfPanelHeaderBtn)
              .clickable(onClick = onCancel)
              .testTag("hud_close_cancel_button"),
        ) {
          FreeFireHudGlyphIcon(FreeFireHudGlyph.EXIT_DOOR, tint = Color(0xFF151920), modifier = Modifier.size(16.dp))
        }

        // Previous Slot <
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.width(34.dp)
              .height(26.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(FfPanelSlotBg)
              .clickable {
                val prev = if (activeSlot <= 1) 4 else activeSlot - 1
                activeSlot = prev
                draft = onSelectSlot(prev)
                statusToast = "Loaded HUD $prev"
              }
              .testTag("hud_slot_prev_button"),
        ) {
          Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous HUD Slot", tint = Color.White, modifier = Modifier.size(18.dp))
        }

        // HUD 1..4 Label
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.weight(1.3f)
              .height(26.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(FfPanelSlotBg)
              .testTag("hud_slot_label"),
        ) {
          Text(
            text = "HUD $activeSlot",
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
          )
        }

        // Next Slot >
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.width(34.dp)
              .height(26.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(FfPanelSlotBg)
              .clickable {
                val next = if (activeSlot >= 4) 1 else activeSlot + 1
                activeSlot = next
                draft = onSelectSlot(next)
                statusToast = "Loaded HUD $next"
              }
              .testTag("hud_slot_next_button"),
        ) {
          Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next HUD Slot", tint = Color.White, modifier = Modifier.size(18.dp))
        }

        // Cloud Upload Button
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.weight(1f)
              .height(26.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(FfPanelHeaderBtn)
              .clickable {
                onCloudUpload(activeSlot, draft)
                statusToast = "HUD $activeSlot uploaded!"
              }
              .testTag("hud_cloud_upload_button"),
        ) {
          Icon(Icons.Filled.CloudUpload, contentDescription = "Upload HUD", tint = Color(0xFF151920), modifier = Modifier.size(16.dp))
        }
      }

      // Row 2: [Share]  [Reset]  [Gold Save Floppy]
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.weight(1f)
              .height(27.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(FfPanelHeaderBtn)
              .clickable {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("HUD_$activeSlot", draft.serialize()))
                statusToast = "HUD $activeSlot code copied!"
              }
              .testTag("hud_share_button"),
        ) {
          Icon(Icons.Filled.Share, contentDescription = "Share HUD Layout", tint = Color(0xFF151920), modifier = Modifier.size(15.dp))
        }

        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.weight(1f)
              .height(27.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(FfPanelHeaderBtn)
              .clickable {
                draft = draft.resetElement(selectedId)
                statusToast = "Reset ${selectedId.buttonPromptName}"
              }
              .testTag("hud_reset_button"),
        ) {
          Icon(Icons.Filled.Refresh, contentDescription = "Reset Selected Button", tint = Color(0xFF151920), modifier = Modifier.size(16.dp))
        }

        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.weight(1f)
              .height(27.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(FfSaveGold)
              .clickable { onSave(activeSlot, draft) }
              .testTag("hud_save_button"),
        ) {
          Icon(Icons.Filled.Save, contentDescription = "Save HUD", tint = Color(0xFF151920), modifier = Modifier.size(16.dp))
        }
      }

      // Row 3: [☐ Smart Adjust ?]  +  Reset All / Car HUD compact actions
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
          modifier =
            Modifier.clickable { smartAdjust = !smartAdjust }
              .testTag("hud_smart_adjust_checkbox"),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(14.dp)
                .border(1.2.dp, if (smartAdjust) FfSaveGold else Color.White.copy(alpha = 0.72f), RoundedCornerShape(1.dp))
                .background(if (smartAdjust) FfSaveGold else Color.Transparent),
          ) {
            if (smartAdjust) {
              Icon(Icons.Filled.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(11.dp))
            }
          }
          Text(
            text = "Smart Adjust",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
          )
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(14.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.24f))
                .clickable { showSmartHelp = !showSmartHelp },
          ) {
            Text("?", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = if (previewDriving) "CAR" else "FOOT",
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (previewDriving) FfSaveGold else ElectricCyan,
            modifier =
              Modifier.clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.10f))
                .clickable {
                  previewDriving = !previewDriving
                  selectedId = if (previewDriving) HudElementId.DRIVING_PAD else HudElementId.HELP_UP
                }
                .padding(horizontal = 5.dp, vertical = 2.dp)
                .testTag("hud_toggle_car_preview"),
          )
          Text(
            text = "RESET ALL",
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFFF8A80),
            modifier =
              Modifier.clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.10f))
                .clickable {
                  draft = draft.resetAll()
                  statusToast = "All buttons reset"
                }
                .padding(horizontal = 5.dp, vertical = 2.dp)
                .testTag("hud_reset_all_button"),
          )
        }
      }

      if (showSmartHelp) {
        Text(
          text = "Snaps dragged icons to clean alignment grid lines.",
          fontSize = 8.5.sp,
          color = FfSaveGold,
        )
      }

      // Row 4: "Adjust the help-up button"
      Text(
        text = statusToast ?: "Adjust the ${selectedId.buttonPromptName} button",
        fontSize = 10.sp,
        color = Color(0xFFD5DAE2),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.testTag("hud_adjust_prompt_text"),
      )

      // Row 5: Opacity + Size sliders on left, 4-Way Nudge Arrows on right
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(3.dp),
          modifier = Modifier.weight(1f),
        ) {
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Opacity", fontSize = 9.5.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(
              text = "${selectedOpacityPct}%",
              fontSize = 9.5.sp,
              color = Color.White,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.testTag("hud_selected_opacity_text"),
            )
          }
          Slider(
            value = draft.opacityOf(selectedId),
            onValueChange = { draft = draft.withElementOpacity(selectedId, it) },
            valueRange = HudLayoutConfig.MIN_OPACITY..HudLayoutConfig.MAX_OPACITY,
            colors =
              SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = FfSliderOrange,
                inactiveTrackColor = Color.Black.copy(alpha = 0.72f),
              ),
            modifier = Modifier.fillMaxWidth().height(16.dp).testTag("hud_opacity_slider"),
          )

          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Size", fontSize = 9.5.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(
              text = "${selectedSizePct}%",
              fontSize = 9.5.sp,
              color = Color.White,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.testTag("hud_selected_scale_text"),
            )
          }
          Slider(
            value = selectedSizePct.toFloat(),
            onValueChange = { draft = draft.withElementSizePercent(selectedId, it.roundToInt()) },
            valueRange = 10f..100f,
            colors =
              SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = FfSliderOrange,
                inactiveTrackColor = Color.Black.copy(alpha = 0.72f),
              ),
            modifier = Modifier.fillMaxWidth().height(16.dp).testTag("hud_size_slider"),
          )
        }

        // 4-Way Black/White Nudge D-Pad
        Row(
          horizontalArrangement = Arrangement.spacedBy(3.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.height(62.dp),
        ) {
          NudgeArrowKey(
            modifier = Modifier.width(28.dp).fillMaxHeight().testTag("hud_nudge_left"),
            onClick = { draft = draft.nudgeElementOffset(selectedId, -0.022f, 0f) },
          ) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Move Left", tint = Color.White, modifier = Modifier.size(19.dp))
          }
          Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.width(32.dp).fillMaxHeight(),
          ) {
            NudgeArrowKey(
              modifier = Modifier.fillMaxWidth().weight(1f).testTag("hud_nudge_up"),
              onClick = { draft = draft.nudgeElementOffset(selectedId, 0f, -0.022f) },
            ) {
              Icon(Icons.Filled.ArrowDropUp, contentDescription = "Move Up", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            NudgeArrowKey(
              modifier = Modifier.fillMaxWidth().weight(1f).testTag("hud_nudge_down"),
              onClick = { draft = draft.nudgeElementOffset(selectedId, 0f, 0.022f) },
            ) {
              Icon(Icons.Filled.ArrowDropDown, contentDescription = "Move Down", tint = Color.White, modifier = Modifier.size(18.dp))
            }
          }
          NudgeArrowKey(
            modifier = Modifier.width(28.dp).fillMaxHeight().testTag("hud_nudge_right"),
            onClick = { draft = draft.nudgeElementOffset(selectedId, 0.022f, 0f) },
          ) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Move Right", tint = Color.White, modifier = Modifier.size(19.dp))
          }
        }
      }
    }
  }
}

@Composable
private fun HudPreviewSelectable(
  selected: Boolean,
  tag: String,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  Box(
    modifier =
      modifier
        .border(1.8.dp, if (selected) FfSelectRing else Color.Transparent, CircleShape)
        .padding(3.dp)
        .then(if (tag.isNotEmpty()) Modifier.testTag(tag) else Modifier),
  ) {
    content()
  }
}

@Composable
private fun NudgeArrowKey(
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
  content: @Composable () -> Unit,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .clip(RoundedCornerShape(1.5.dp))
        .background(Color(0xE80A0D12))
        .border(0.8.dp, Color.White.copy(alpha = 0.72f), RoundedCornerShape(1.5.dp))
        .clickable(onClick = onClick),
  ) {
    content()
  }
}

@Composable
private fun SmallDriveBox(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  scale: Float,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size((52f * scale).dp)
        .clip(RoundedCornerShape(8.dp))
        .background(Color(0x9E141820))
        .border(1.1.dp, Color.White.copy(alpha = 0.50f), RoundedCornerShape(8.dp)),
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size((18f * scale).dp))
      Text(label, fontSize = (7.5f * scale).sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center)
    }
  }
}

package com.example.ui.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.state.DropPhase
import com.example.game.state.GameMapId
import com.example.game.state.HudSnapshot
import com.example.game.world.GlbBuildingSpec
import com.example.game.world.HouseSpec
import com.example.game.world.TerrainHeightfield
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val FfOceanDeep = Color(0xFF1F3B4D)
private val FfOceanMid = Color(0xFF2B5269)
private val FfReef = Color(0xFF3E788C)
private val FfCoastSand = Color(0xFFC2B38B)
private val FfLandBase = Color(0xFF6B8561)
private val FfLandHigh = Color(0xFF83966F)
private val FfLandDry = Color(0xFF9C9168)
private val FfLandForest = Color(0xFF4D6B4A)
private val FfRoadOutline = Color(0xFF3B3F3B)
private val FfRoadFill = Color(0xFFB7B1A0)
private val FfBuildingFill = Color(0xFFDAD1B8)
private val FfBuildingStroke = Color(0xFF393E36)
private val FfOrangeAccent = Color(0xFFFF6D1F)
private val FfGoldTrail = Color(0xFFF6C23A)
private val FfZoneCyan = Color(0xFF37C7FF)
private val FfZoneCoral = Color(0xFFFF5A4E)
private val FfPanelDark = Color(0xD8121B22)
private val FfPanelBorder = Color(0x66FFFFFF)

private const val FF_MAP_MIN_ZOOM = 1.0f
private const val FF_MAP_MAX_ZOOM = 4.0f

internal data class FfMapPoi(
  val label: String,
  val x: Float,
  val z: Float,
  val priority: Int,
  val accentColor: Color = Color(0xFF94A3B8),
  val hasShop: Boolean = false,
)

internal fun getFfMapPois(mapId: GameMapId): List<FfMapPoi> =
  when (mapId) {
    GameMapId.INDIA ->
      listOf(
        FfMapPoi("Taj Mahal", -48f, -118f, 1, FfGoldTrail, hasShop = true),
        FfMapPoi("Delhi", 18f, -88f, 1, FfZoneCyan),
        FfMapPoi("Mumbai", -114f, 10f, 1, FfZoneCyan, hasShop = true),
        FfMapPoi("Factory", 88f, 108f, 1, FfGoldTrail),
        FfMapPoi("Kashmir", -52f, -196f, 2, Color(0xFF60A5FA)),
        FfMapPoi("Low Poly City", -490f, -218f, 2, Color(0xFFA78BFA)),
        FfMapPoi("15 Bldg Town", 390f, -124f, 2, Color(0xFFF59E0B)),
        FfMapPoi("Meenakshi", -44f, 128f, 2, Color(0xFFF472B6)),
        FfMapPoi("City Area", 82f, 44f, 2, FfZoneCyan, hasShop = true),
        FfMapPoi("Jaisalmer", -118f, -112f, 3),
        FfMapPoi("Unity", -146f, -42f, 3),
        FfMapPoi("Konark", 58f, -34f, 3),
        FfMapPoi("Assam", 184f, -84f, 3),
        FfMapPoi("Andaman", 174f, 148f, 3),
        FfMapPoi("Cape", -54f, 200f, 3),
      )
    GameMapId.NEXTERA ->
      listOf(
        FfMapPoi("Intellect", -18f, -180f, 1, FfZoneCyan, hasShop = true),
        FfMapPoi("Farmtopia", -72f, 6f, 1, FfGoldTrail, hasShop = true),
        FfMapPoi("Factory", 132f, -26f, 1, FfGoldTrail),
        FfMapPoi("Turbine", -214f, 6f, 1, FfZoneCyan),
        FfMapPoi("Rust Town", 188f, 22f, 2, FfGoldTrail, hasShop = true),
        FfMapPoi("Museum", -178f, -80f, 2, Color(0xFFA78BFA)),
        FfMapPoi("City Area", 68f, 90f, 2, FfZoneCyan),
        FfMapPoi("Mortar", 148f, -112f, 2, Color(0xFFF87171)),
        FfMapPoi("Plazaria", -66f, 152f, 3),
        FfMapPoi("Grav Labs", -158f, 168f, 3),
        FfMapPoi("Deca", 24f, 172f, 3),
        FfMapPoi("North Ridge", 0f, -335f, 3),
        FfMapPoi("South Coast", 0f, 332f, 3),
        FfMapPoi("West Hills", -312f, -148f, 3),
        FfMapPoi("East Plains", 308f, -72f, 3),
      )
  }.sortedBy { it.priority }

private class FfMapViewport(
  val widthPx: Float,
  val heightPx: Float,
  val zoom: Float,
  val panX: Float,
  val panZ: Float,
  val worldSpan: Float,
  val isNextera: Boolean,
) {
  val ppm: Float = (min(widthPx, heightPx) / worldSpan) * zoom.coerceIn(FF_MAP_MIN_ZOOM, FF_MAP_MAX_ZOOM)

  fun toPx(wx: Float, wz: Float): Offset =
    Offset(
      widthPx * 0.5f + (wx - panX) * ppm,
      heightPx * 0.5f + (wz - panZ) * ppm,
    )

  fun toWorld(px: Float, py: Float): Pair<Float, Float> {
    val safePpm = ppm.coerceAtLeast(0.05f)
    val wx =
      if (isNextera) (panX + (px - widthPx * 0.5f) / safePpm).coerceIn(-540f, 540f)
      else (panX + (px - widthPx * 0.5f) / safePpm).coerceIn(-710f, 510f)
    val wz =
      if (isNextera) (panZ + (py - heightPx * 0.5f) / safePpm).coerceIn(-540f, 540f)
      else (panZ + (py - heightPx * 0.5f) / safePpm).coerceIn(-280f, 280f)
    return wx to wz
  }
}

/**
 * Full-screen Free Fire-style tactical map opened by tapping the in-game minimap.
 * Intentionally omits the Missions sidebar so the full screen is dedicated cleanly to the map.
 */
@Composable
fun FreeFireTacticalMapOverlay(
  hud: HudSnapshot,
  houses: List<HouseSpec>,
  glbBuildings: List<GlbBuildingSpec>,
  onClose: () -> Unit,
  onTapWorld: (Float, Float) -> Unit,
  onClearPin: () -> Unit,
  onRouteAction: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val mapId = hud.activeMapId
  val isNextera = mapId == GameMapId.NEXTERA
  val defaultPanX = if (isNextera) 0f else -80f
  val panBoundX = if (isNextera) 460f else 540f
  val panBoundZ = if (isNextera) 460f else 240f
  val worldSpan = if (isNextera) 1040f else 1120f

  var mapZoom by remember(mapId) { mutableFloatStateOf(1.12f) }
  var panX by remember(mapId) { mutableFloatStateOf(defaultPanX) }
  var panZ by remember(mapId) { mutableFloatStateOf(0f) }
  var canvasW by remember { mutableFloatStateOf(1f) }
  var canvasH by remember { mutableFloatStateOf(1f) }
  val textMeasurer = rememberTextMeasurer()

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color(0xE60B1822))
        .testTag("ff_tactical_map_overlay"),
  ) {
    // 1. Full-screen interactive tactical island canvas (tap = drop pin, drag = pan, pinch = zoom)
    Canvas(
      modifier =
        Modifier.fillMaxSize()
          .onSizeChanged {
            canvasW = it.width.toFloat().coerceAtLeast(1f)
            canvasH = it.height.toFloat().coerceAtLeast(1f)
          }
          .pointerInput(mapId, worldSpan) {
            awaitEachGesture {
              val firstDown = awaitFirstDown(requireUnconsumed = false)
              val startPos = firstDown.position
              var movedDist = 0f
              var multiTouchUsed = false
              while (true) {
                val event = awaitPointerEvent()
                val pressedCount = event.changes.count { it.pressed }
                if (pressedCount >= 2) {
                  multiTouchUsed = true
                  val zoomFactor = event.calculateZoom()
                  val panDelta = event.calculatePan()
                  if (zoomFactor != 1f) {
                    mapZoom = (mapZoom * zoomFactor).coerceIn(FF_MAP_MIN_ZOOM, FF_MAP_MAX_ZOOM)
                  }
                  val ppmNow = (min(canvasW, canvasH) / worldSpan) * mapZoom.coerceIn(FF_MAP_MIN_ZOOM, FF_MAP_MAX_ZOOM)
                  if (ppmNow > 0.05f && panDelta != Offset.Zero) {
                    panX = (panX - panDelta.x / ppmNow).coerceIn(-panBoundX, panBoundX)
                    panZ = (panZ - panDelta.y / ppmNow).coerceIn(-panBoundZ, panBoundZ)
                  }
                  event.changes.forEach { if (it.positionChanged()) it.consume() }
                } else if (pressedCount == 1) {
                  val ch = event.changes.firstOrNull { it.pressed } ?: break
                  val d = ch.position - ch.previousPosition
                  movedDist += hypot(d.x, d.y)
                  if (!multiTouchUsed && movedDist > viewConfiguration.touchSlop) {
                    val ppmNow = (min(canvasW, canvasH) / worldSpan) * mapZoom.coerceIn(FF_MAP_MIN_ZOOM, FF_MAP_MAX_ZOOM)
                    if (ppmNow > 0.05f) {
                      panX = (panX - d.x / ppmNow).coerceIn(-panBoundX, panBoundX)
                      panZ = (panZ - d.y / ppmNow).coerceIn(-panBoundZ, panBoundZ)
                    }
                    ch.consume()
                  }
                } else {
                  if (!multiTouchUsed && movedDist <= viewConfiguration.touchSlop) {
                    val vp = FfMapViewport(canvasW, canvasH, mapZoom, panX, panZ, worldSpan, isNextera)
                    val (wx, wz) = vp.toWorld(startPos.x, startPos.y)
                    onTapWorld(wx, wz)
                  }
                  break
                }
              }
            }
          }
          .testTag("ff_tactical_map_canvas"),
    ) {
      val vp = FfMapViewport(size.width, size.height, mapZoom, panX, panZ, worldSpan, isNextera)
      drawFreeFireMapCanvas(
        vp = vp,
        mapId = mapId,
        houses = houses,
        glbBuildings = glbBuildings,
        hud = hud,
        textMeasurer = textMeasurer,
      )
    }

    // 2. Top slim Free Fire bar (Map Name + Timer + Safe-Zone Stage Track + Orange X Close)
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .align(Alignment.TopCenter)
          .background(
            Brush.verticalGradient(
              colors = listOf(Color(0xD80A1219), Color(0x880A1219), Color.Transparent),
            ),
          )
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      // Left: Map Name + Match Clock
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = if (isNextera) "Nextera" else "India 3D",
          color = Color.White,
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text =
            if (hud.dropPhase == DropPhase.AIRPLANE) {
              "DROP ${hud.planeCountdownSec}s"
            } else {
              formatMmSs(hud.matchElapsedSec)
            },
          color = if (hud.dropPhase == DropPhase.AIRPLANE) FfGoldTrail else Color.White.copy(alpha = 0.88f),
          fontSize = 14.sp,
          fontWeight = FontWeight.SemiBold,
        )
      }

      // Center: Minimal Safe Zone Stage Timeline
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(0.dp),
        modifier = Modifier.padding(horizontal = 12.dp),
      ) {
        val totalStages = 5
        val activeStage = hud.safeZoneStage.coerceIn(0, totalStages)
        for (i in 0 until totalStages) {
          val reached = i < activeStage || (i == 0 && hud.dropPhase != DropPhase.AIRPLANE)
          Box(
            modifier =
              Modifier.size(if (i == activeStage) 11.dp else 8.dp)
                .clip(CircleShape)
                .background(if (reached) FfGoldTrail else Color.White.copy(alpha = 0.35f))
                .border(1.2.dp, Color(0xCC0D1821), CircleShape),
          )
          if (i < totalStages - 1) {
            Box(
              modifier =
                Modifier.width(26.dp)
                  .height(2.5.dp)
                  .background(if (i < activeStage) FfGoldTrail else Color.White.copy(alpha = 0.28f)),
            )
          }
        }
      }

      // Right: Bold Orange X Close Button (48.dp touch target)
      IconButton(
        onClick = onClose,
        modifier = Modifier.testTag("ff_map_close_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Close,
          contentDescription = "Close Map",
          tint = FfOrangeAccent,
          modifier = Modifier.size(30.dp),
        )
      }
    }

    // 3. Right-Edge Vertical Zoom Slider (+ / Track / -)
    FfVerticalZoomControl(
      zoom = mapZoom,
      onZoomChange = { next ->
        mapZoom = next.coerceIn(FF_MAP_MIN_ZOOM, FF_MAP_MAX_ZOOM)
      },
      modifier =
        Modifier.align(Alignment.CenterEnd)
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .padding(end = 10.dp),
    )

    // 4. Bottom-Right Minimal Action Strip (Clear Pin, Recenter, ROUTE)
    Row(
      modifier =
        Modifier.align(Alignment.BottomEnd)
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .padding(end = 14.dp, bottom = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Clear waypoint pin button
      IconButton(
        onClick = onClearPin,
        enabled = hud.mapAutoSprintTarget != null,
        modifier =
          Modifier.clip(RoundedCornerShape(8.dp))
            .background(FfPanelDark)
            .border(1.dp, if (hud.mapAutoSprintTarget != null) FfOrangeAccent.copy(alpha = 0.7f) else FfPanelBorder.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
            .testTag("ff_map_clear_pin_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.LocationOff,
          contentDescription = "Clear Pin",
          tint = if (hud.mapAutoSprintTarget != null) Color.White else Color.White.copy(alpha = 0.35f),
          modifier = Modifier.size(21.dp),
        )
      }

      // Recenter map on player / airplane
      IconButton(
        onClick = {
          panX = (if (hud.dropPhase == DropPhase.AIRPLANE) hud.planeX else hud.playerX).coerceIn(-panBoundX, panBoundX)
          panZ = (if (hud.dropPhase == DropPhase.AIRPLANE) hud.planeZ else hud.playerZ).coerceIn(-panBoundZ, panBoundZ)
        },
        modifier =
          Modifier.clip(RoundedCornerShape(8.dp))
            .background(FfPanelDark)
            .border(1.dp, FfPanelBorder, RoundedCornerShape(8.dp))
            .testTag("ff_map_recenter_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.MyLocation,
          contentDescription = "Center on Player",
          tint = Color.White,
          modifier = Modifier.size(21.dp),
        )
      }

      // Free Fire-style ROUTE button (starts auto-sprint to pin or sets pin to safe zone center)
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (hud.mapAutoSprintTarget != null) FfOrangeAccent.copy(alpha = 0.90f) else FfPanelDark)
            .border(
              1.2.dp,
              if (hud.mapAutoSprintTarget != null) Color.White.copy(alpha = 0.85f) else FfPanelBorder,
              RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onRouteAction)
            .padding(horizontal = 16.dp)
            .testTag("ff_map_route_button"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Route,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(19.dp),
          )
          Text(
            text = "ROUTE",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.8.sp,
          )
        }
      }
    }
  }
}

@Composable
private fun FfVerticalZoomControl(
  zoom: Float,
  onZoomChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val trackHeightDp = 152.dp
  val trackHeightPx = with(density) { trackHeightDp.toPx() }
  val frac = ((zoom - FF_MAP_MIN_ZOOM) / (FF_MAP_MAX_ZOOM - FF_MAP_MIN_ZOOM)).coerceIn(0f, 1f)

  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    IconButton(
      onClick = { onZoomChange(zoom + 0.45f) },
      modifier =
        Modifier.clip(RoundedCornerShape(8.dp))
          .background(FfPanelDark)
          .border(1.dp, FfPanelBorder, RoundedCornerShape(8.dp))
          .testTag("ff_map_zoom_in"),
    ) {
      Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom In", tint = Color.White, modifier = Modifier.size(22.dp))
    }

    Box(
      modifier =
        Modifier.width(48.dp)
          .height(trackHeightDp)
          .pointerInput(Unit) {
            detectVerticalDragGestures { change, _ ->
              change.consume()
              val nextFrac = (1f - (change.position.y / trackHeightPx)).coerceIn(0f, 1f)
              onZoomChange(FF_MAP_MIN_ZOOM + nextFrac * (FF_MAP_MAX_ZOOM - FF_MAP_MIN_ZOOM))
            }
          },
      contentAlignment = Alignment.Center,
    ) {
      // Slim vertical track
      Box(
        modifier =
          Modifier.width(3.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(2.dp))
            .background(Color.White.copy(alpha = 0.45f)),
      )
      // Tick marks
      Column(
        modifier = Modifier.fillMaxHeight().padding(vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        repeat(5) {
          Box(
            modifier =
              Modifier.width(9.dp)
                .height(1.5.dp)
                .background(Color.White.copy(alpha = 0.5f)),
          )
        }
      }
      // Draggable zoom handle
      val thumbOffsetY = ((1f - frac) * (trackHeightPx - with(density) { 18.dp.toPx() }) - (trackHeightPx * 0.5f - with(density) { 9.dp.toPx() })).roundToInt()
      Box(
        modifier =
          Modifier.offset { IntOffset(0, thumbOffsetY) }
            .width(24.dp)
            .height(14.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color.White)
            .border(1.2.dp, Color(0xCC111827), RoundedCornerShape(4.dp)),
      )
    }

    IconButton(
      onClick = { onZoomChange(zoom - 0.45f) },
      modifier =
        Modifier.clip(RoundedCornerShape(8.dp))
          .background(FfPanelDark)
          .border(1.dp, FfPanelBorder, RoundedCornerShape(8.dp))
          .testTag("ff_map_zoom_out"),
    ) {
      Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom Out", tint = Color.White, modifier = Modifier.size(22.dp))
    }
  }
}

private fun formatMmSs(totalSec: Int): String {
  val safe = totalSec.coerceAtLeast(0)
  return String.format(Locale.US, "%02d:%02d", safe / 60, safe % 60)
}

private fun DrawScope.drawFreeFireMapCanvas(
  vp: FfMapViewport,
  mapId: GameMapId,
  houses: List<HouseSpec>,
  glbBuildings: List<GlbBuildingSpec>,
  hud: HudSnapshot,
  textMeasurer: TextMeasurer,
) {
  val w = size.width
  val h = size.height

  // 1. Coastal Ocean Gradient
  drawRect(
    brush =
      Brush.radialGradient(
        colors = listOf(FfOceanMid, FfOceanDeep, Color(0xFF132634)),
        center = Offset(w * 0.5f, h * 0.5f),
        radius = maxOf(w, h) * 0.8f,
      ),
  )

  // Subtle nautical grid lines (faint so terrain pops)
  for (gx in -720..540 step 120) {
    drawLine(Color.White.copy(alpha = 0.06f), vp.toPx(gx.toFloat(), -560f), vp.toPx(gx.toFloat(), 560f), strokeWidth = 1f)
  }
  for (gz in -560..560 step 120) {
    drawLine(Color.White.copy(alpha = 0.06f), vp.toPx(-740f, gz.toFloat()), vp.toPx(560f, gz.toFloat()), strokeWidth = 1f)
  }

  // 2. Authentic Earthy Island Terrain & Coastlines
  when (mapId) {
    GameMapId.INDIA -> drawFfIndiaTerrain(vp)
    GameMapId.NEXTERA -> drawFfNexteraTerrain(vp)
  }

  // 3. Road & Highway Network (dark casing + warm asphalt/tan center)
  val roadSegs =
    when (mapId) {
      GameMapId.INDIA -> TerrainHeightfield.indiaRoadSegments
      GameMapId.NEXTERA -> TerrainHeightfield.nexteraRoadSegments
    }
  for (seg in roadSegs) {
    val p1 = vp.toPx(seg.x1, seg.z1)
    val p2 = vp.toPx(seg.x2, seg.z2)
    val roadW = (seg.halfWidth * vp.ppm * 0.88f).coerceIn(2.0f, 9.0f)
    drawLine(FfRoadOutline, p1, p2, strokeWidth = roadW + 2.0f, cap = StrokeCap.Round)
    drawLine(FfRoadFill, p1, p2, strokeWidth = roadW, cap = StrokeCap.Round)
  }
  if (mapId == GameMapId.INDIA) {
    drawLine(Color(0xFFE5E7EB), vp.toPx(76f, -62f), vp.toPx(122f, -62f), strokeWidth = (3.8f * vp.zoom).coerceAtLeast(2.8f), cap = StrokeCap.Round)
    drawLine(FfGoldTrail, vp.toPx(28f, 118f), vp.toPx(158f, 134f), strokeWidth = (2.8f * vp.zoom).coerceAtLeast(2.2f))
  } else {
    drawLine(Color(0xFFC24136), vp.toPx(-196f, 6f), vp.toPx(-154f, 6f), strokeWidth = (4.0f * vp.zoom).coerceAtLeast(2.8f))
    drawLine(FfRoadFill, vp.toPx(-16f, -84f), vp.toPx(-16f, -142f), strokeWidth = 3.2f)
    drawLine(FfRoadFill, vp.toPx(-96f, -92f), vp.toPx(-58f, -142f), strokeWidth = 3.0f)
    drawLine(FfRoadFill, vp.toPx(66f, -148f), vp.toPx(24f, -162f), strokeWidth = 3.0f)
  }

  // 4. Clean Building Footprints (cream rooftops with dark strokes)
  for (house in houses) {
    val tl = vp.toPx(house.centerX - house.width * 0.5f, house.centerZ - house.depth * 0.5f)
    val sz = Size((house.width * vp.ppm).coerceAtLeast(3.0f), (house.depth * vp.ppm).coerceAtLeast(3.0f))
    drawRect(FfBuildingFill, topLeft = tl, size = sz)
    drawRect(FfBuildingStroke, topLeft = tl, size = sz, style = Stroke(width = 0.9f))
  }
  for (b in glbBuildings) {
    if (!b.id.startsWith("glb_house_")) continue
    val half = b.targetMaxHorizontalMeters * 0.42f
    val tl = vp.toPx(b.x - half, b.z - half)
    val side = (half * 2f * vp.ppm).coerceAtLeast(4.5f)
    drawRect(FfBuildingFill, topLeft = tl, size = Size(side, side))
    drawRect(FfBuildingStroke, topLeft = tl, size = Size(side, side), style = Stroke(width = 1.0f))
  }

  // 5. Safe Zone Ring + Subtle Outer Tint
  val szPx = vp.toPx(hud.safeZoneCenterX, hud.safeZoneCenterZ)
  val szRadPx = hud.safeZoneRadius * vp.ppm
  if (szRadPx > 12f) {
    val outsidePath =
      Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(Rect(0f, 0f, w, h))
        addOval(Rect(szPx.x - szRadPx, szPx.y - szRadPx, szPx.x + szRadPx, szPx.y + szRadPx))
      }
    drawPath(outsidePath, color = Color(0x360C1D2E))
    drawCircle(
      color = if (hud.playerInsideSafeZone) Color.White.copy(alpha = 0.88f) else FfZoneCoral,
      radius = szRadPx,
      center = szPx,
      style = Stroke(width = 2.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 7f))),
    )
  }

  // 6. Tactical Markers (Gun Shop, Teammates, Gunshot Alerts)
  val shopPx = vp.toPx(hud.gunShopMapPos.first, hud.gunShopMapPos.second)
  drawCircle(Color(0xE6101B24), radius = 8.5f, center = shopPx)
  drawCircle(FfZoneCyan, radius = 8.5f, center = shopPx, style = Stroke(width = 1.6f))
  drawCircle(FfGoldTrail, radius = 3.2f, center = shopPx)

  for ((fx, fz) in hud.friendsMapPos) {
    val fp = vp.toPx(fx, fz)
    drawCircle(Color.White, radius = 6.5f, center = fp)
    drawCircle(Color(0xFF22C55E), radius = 4.6f, center = fp)
  }

  for ((gx, gz) in hud.gunshotAlertsMapPos) {
    val gp = vp.toPx(gx, gz)
    drawCircle(FfZoneCoral.copy(alpha = 0.35f), radius = 12f, center = gp)
    drawCircle(FfZoneCoral, radius = 4.5f, center = gp)
  }

  // 7. Non-overlapping Free Fire Landmark Labels (with subtle dark backing pill)
  drawFfLandmarkLabels(vp, mapId, textMeasurer, w, h)

  // 8. Airplane Flight Path + Glowing Amber Circle + Live Plane Icon
  if (hud.planeActiveInSky) {
    val fx = sin(hud.planeYawRad)
    val fz = cos(hud.planeYawRad)
    val planePx = vp.toPx(hud.planeX, hud.planeZ)
    val tailStartPx = vp.toPx(hud.planeX - fx * 720f, hud.planeZ - fz * 720f)
    val noseEndPx = vp.toPx(hud.planeX + fx * 720f, hud.planeZ + fz * 720f)

    // Full upcoming dashed white route
    drawLine(
      color = Color.White.copy(alpha = 0.85f),
      start = planePx,
      end = noseEndPx,
      strokeWidth = 3.6f,
      cap = StrokeCap.Round,
      pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f)),
    )
    // Flown trail in golden yellow
    drawLine(
      color = FfGoldTrail,
      start = tailStartPx,
      end = planePx,
      strokeWidth = 4.2f,
      cap = StrokeCap.Round,
      pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 8f)),
    )
    // Amber radial glow around live plane (just like Free Fire)
    drawCircle(FfOrangeAccent.copy(alpha = 0.24f), radius = (38f * vp.zoom).coerceIn(28f, 54f), center = planePx)
    drawCircle(FfOrangeAccent.copy(alpha = 0.55f), radius = (38f * vp.zoom).coerceIn(28f, 54f), center = planePx, style = Stroke(width = 1.6f))
    // Crisp white + cyan airplane silhouette rotated along flight heading
    val deg = (atan2(fx.toDouble(), -fz.toDouble()) * 180.0 / PI).toFloat()
    drawPlaneIcon(planePx, deg)
  }

  // 9. Auto-Sprint / Route Waypoint Pin + Dashed Line
  val playerPx = vp.toPx(hud.playerX, hud.playerZ)
  hud.mapAutoSprintTarget?.let { (tx, tz) ->
    val targetPx = vp.toPx(tx, tz)
    val lineOrigin = if (hud.dropPhase == DropPhase.AIRPLANE) vp.toPx(hud.planeX, hud.planeZ) else playerPx
    drawLine(
      color = FfGoldTrail,
      start = lineOrigin,
      end = targetPx,
      strokeWidth = 3.0f,
      pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f)),
    )
    drawWaypointPin(targetPx, FfOrangeAccent)
  }

  // 10. Player Directional Arrow + View Cone
  if (hud.dropPhase != DropPhase.AIRPLANE) {
    val coneLenPx = (44f * vp.ppm).coerceIn(24f, 88f)
    val halfFovRad = Math.toRadians((hud.cameraMode.baseFovDeg * 0.5).coerceIn(20.0, 46.0)).toFloat()
    val viewDirYaw = hud.cameraYawRad + PI.toFloat()
    val leftAng = viewDirYaw - halfFovRad
    val rightAng = viewDirYaw + halfFovRad
    val cone =
      Path().apply {
        moveTo(playerPx.x, playerPx.y)
        lineTo(playerPx.x + sin(leftAng) * coneLenPx, playerPx.y + cos(leftAng) * coneLenPx)
        lineTo(playerPx.x + sin(rightAng) * coneLenPx, playerPx.y + cos(rightAng) * coneLenPx)
        close()
      }
    drawPath(cone, color = Color.White.copy(alpha = 0.20f))

    val arrowDeg = (atan2(sin(hud.playerYawRad).toDouble(), -cos(hud.playerYawRad).toDouble()) * 180.0 / PI).toFloat()
    rotate(degrees = arrowDeg, pivot = playerPx) {
      val arrow =
        Path().apply {
          moveTo(playerPx.x, playerPx.y - 11f)
          lineTo(playerPx.x + 8.5f, playerPx.y + 8f)
          lineTo(playerPx.x, playerPx.y + 3.5f)
          lineTo(playerPx.x - 8.5f, playerPx.y + 8f)
          close()
        }
      drawPath(arrow, color = Color(0xFF22C55E))
      drawPath(arrow, color = Color.White, style = Stroke(width = 2.0f, join = StrokeJoin.Round))
    }
  }
}

private fun DrawScope.drawPlaneIcon(center: Offset, degrees: Float) {
  rotate(degrees = degrees, pivot = center) {
    val plane =
      Path().apply {
        // Fuselage nose up
        moveTo(center.x, center.y - 15f)
        lineTo(center.x + 3.0f, center.y - 4f)
        lineTo(center.x + 15f, center.y + 3.5f)
        lineTo(center.x + 15f, center.y + 6.5f)
        lineTo(center.x + 3.2f, center.y + 2.5f)
        lineTo(center.x + 2.4f, center.y + 10.5f)
        lineTo(center.x + 7.5f, center.y + 13.5f)
        lineTo(center.x + 7.5f, center.y + 15.5f)
        lineTo(center.x, center.y + 13.0f)
        lineTo(center.x - 7.5f, center.y + 15.5f)
        lineTo(center.x - 7.5f, center.y + 13.5f)
        lineTo(center.x - 2.4f, center.y + 10.5f)
        lineTo(center.x - 3.2f, center.y + 2.5f)
        lineTo(center.x - 15f, center.y + 6.5f)
        lineTo(center.x - 15f, center.y + 3.5f)
        lineTo(center.x - 3.0f, center.y - 4f)
        close()
      }
    drawPath(plane, color = Color(0xFF0A1D29), style = Stroke(width = 3.2f, join = StrokeJoin.Round))
    drawPath(plane, color = Color(0xFFECFEFF))
    drawLine(Color(0xFF38BDF8), Offset(center.x, center.y - 11f), Offset(center.x, center.y + 10f), strokeWidth = 2.0f)
  }
}

private fun DrawScope.drawWaypointPin(tip: Offset, color: Color) {
  val headCenter = Offset(tip.x, tip.y - 15f)
  val pin =
    Path().apply {
      moveTo(tip.x, tip.y)
      cubicTo(tip.x - 9f, tip.y - 8f, tip.x - 10f, tip.y - 22f, tip.x, tip.y - 24f)
      cubicTo(tip.x + 10f, tip.y - 22f, tip.x + 9f, tip.y - 8f, tip.x, tip.y)
      close()
    }
  drawCircle(Color.Black.copy(alpha = 0.35f), radius = 4.2f, center = Offset(tip.x, tip.y + 1.5f))
  drawPath(pin, color = color)
  drawPath(pin, color = Color.White, style = Stroke(width = 1.8f, join = StrokeJoin.Round))
  drawCircle(Color.White, radius = 3.6f, center = headCenter)
}

private fun DrawScope.drawFfLandmarkLabels(
  vp: FfMapViewport,
  mapId: GameMapId,
  textMeasurer: TextMeasurer,
  widthPx: Float,
  heightPx: Float,
) {
  val pois = getFfMapPois(mapId)

  val placedRects = mutableListOf<Rect>()
  val labelStyle =
    TextStyle(
      color = Color.White,
      fontSize = if (vp.zoom >= 1.65f) 11.5.sp else 10.sp,
      fontWeight = FontWeight.Bold,
    )

  for (poi in pois) {
    val pos = vp.toPx(poi.x, poi.z)
    if (pos.x < 18f || pos.x > widthPx - 64f || pos.y < 54f || pos.y > heightPx - 28f) continue
    val measured = textMeasurer.measure(poi.label, style = labelStyle)
    val padX = 6f
    val padY = 2.5f
    val boxW = measured.size.width + padX * 2f + 6f
    val boxH = measured.size.height + padY * 2f
    val rect = Rect(pos.x - boxW * 0.5f, pos.y - boxH * 0.5f, pos.x + boxW * 0.5f, pos.y + boxH * 0.5f)
    if (placedRects.any { it.overlaps(rect) }) continue
    placedRects += rect.inflate(4f)

    // Subtle dark pill backing with left colored accent bar (Free Fire style!)
    drawRoundRect(
      color = Color(0xBD0D1821),
      topLeft = rect.topLeft,
      size = Size(boxW, boxH),
      cornerRadius = CornerRadius(4f, 4f),
    )
    drawRect(
      color = if (poi.hasShop) FfGoldTrail else poi.accentColor,
      topLeft = Offset(rect.left + 1.5f, rect.top + 2.5f),
      size = Size(3f, boxH - 5f),
    )
    drawText(
      textLayoutResult = measured,
      topLeft = Offset(rect.left + padX + 3f, rect.top + padY),
    )
  }
}

private fun DrawScope.drawFfNexteraTerrain(vp: FfMapViewport) {
  // Shallow turquoise coastal halo + sandy shoreline around the continuous 1080x1080 island
  drawRoundRect(
    color = FfReef.copy(alpha = 0.78f),
    topLeft = vp.toPx(-580f, -580f),
    size = Size(1160f * vp.ppm, 1160f * vp.ppm),
    cornerRadius = CornerRadius(48f * vp.ppm, 48f * vp.ppm),
  )
  drawRoundRect(
    color = FfCoastSand,
    topLeft = vp.toPx(-552f, -552f),
    size = Size(1104f * vp.ppm, 1104f * vp.ppm),
    cornerRadius = CornerRadius(38f * vp.ppm, 38f * vp.ppm),
  )
  drawRoundRect(
    color = FfLandBase,
    topLeft = vp.toPx(-540f, -540f),
    size = Size(1080f * vp.ppm, 1080f * vp.ppm),
    cornerRadius = CornerRadius(34f * vp.ppm, 34f * vp.ppm),
  )
  // Soft elevation & biome contour patches (muted earthy Free Fire look)
  drawCircle(FfLandHigh.copy(alpha = 0.65f), radius = 190f * vp.ppm, center = vp.toPx(-110f, -120f))
  drawCircle(FfLandForest.copy(alpha = 0.60f), radius = 160f * vp.ppm, center = vp.toPx(-260f, 180f))
  drawCircle(FfLandDry.copy(alpha = 0.58f), radius = 150f * vp.ppm, center = vp.toPx(200f, -20f))
  drawCircle(FfLandForest.copy(alpha = 0.55f), radius = 140f * vp.ppm, center = vp.toPx(240f, 240f))
  drawCircle(FfLandHigh.copy(alpha = 0.55f), radius = 115f * vp.ppm, center = vp.toPx(40f, 160f))
  // Turbine cove & marina water slip
  drawCircle(FfReef, radius = 34f * vp.ppm, center = vp.toPx(-162f, 6f))
  drawCircle(FfOceanMid, radius = 26f * vp.ppm, center = vp.toPx(-162f, 6f))
  drawCircle(FfReef, radius = 20f * vp.ppm, center = vp.toPx(-198f, 100f))
  // Intellect moat turquoise river channel
  drawArc(
    color = FfReef,
    startAngle = 15f,
    sweepAngle = 150f,
    useCenter = false,
    topLeft = vp.toPx(-104f, -266f),
    size = Size(172f * vp.ppm, 172f * vp.ppm),
    style = Stroke(width = (14f * vp.ppm).coerceAtLeast(4f), cap = StrokeCap.Round),
  )
  // Factory concrete industrial pad
  drawRect(Color(0xFF9EA59B).copy(alpha = 0.72f), topLeft = vp.toPx(86f, -44f), size = Size(100f * vp.ppm, 42f * vp.ppm))
  drawRect(Color(0xFFD6A856), topLeft = vp.toPx(92.9f, -40.46f), size = Size(16.76f * vp.ppm, 24.0f * vp.ppm))
  drawRect(Color(0xFFC59348), topLeft = vp.toPx(120.4f, -37.0f), size = Size(59.2f * vp.ppm, 22.0f * vp.ppm))
}

private fun DrawScope.drawFfIndiaTerrain(vp: FfMapViewport) {
  val reefs =
    listOf(
      Triple(-52f, -192f, 58f), Triple(-122f, -124f, 62f), Triple(-144f, -34f, 58f),
      Triple(-20f, -68f, 122f), Triple(66f, -46f, 68f), Triple(170f, -84f, 68f),
      Triple(-54f, 68f, 98f), Triple(-54f, 168f, 70f), Triple(-172f, 124f, 30f),
      Triple(166f, 148f, 40f),
    )
  for ((lx, lz, lr) in reefs) {
    drawCircle(FfReef.copy(alpha = 0.75f), radius = lr * vp.ppm, center = vp.toPx(lx, lz))
  }
  val indiaPoly =
    Path().apply {
      val p0 = vp.toPx(-52f, -218f)
      moveTo(p0.x, p0.y)
      listOf(
        Pair(-22f, -186f), Pair(-10f, -142f), Pair(60f, -100f), Pair(84f, -72f),
        Pair(122f, -76f), Pair(178f, -118f), Pair(216f, -96f), Pair(192f, -36f),
        Pair(148f, -48f), Pair(96f, -46f), Pair(76f, -6f), Pair(36f, 44f),
        Pair(-12f, 122f), Pair(-54f, 218f), Pair(-94f, 148f), Pair(-124f, 38f),
        Pair(-178f, -16f), Pair(-182f, -54f), Pair(-148f, -64f), Pair(-142f, -124f),
        Pair(-96f, -172f),
      ).forEach { (lx, lz) ->
        val pt = vp.toPx(lx, lz)
        lineTo(pt.x, pt.y)
      }
      close()
    }
  drawPath(indiaPoly, color = FfLandBase)
  drawPath(indiaPoly, color = FfCoastSand.copy(alpha = 0.85f), style = Stroke(width = 3.2f, join = StrokeJoin.Round))
  drawCircle(FfLandHigh, radius = 58f * vp.ppm, center = vp.toPx(-36f, -46f))
  drawCircle(FfLandDry.copy(alpha = 0.82f), radius = 34f * vp.ppm, center = vp.toPx(-124f, -112f))
  drawCircle(Color(0xFF94A3B8), radius = 26f * vp.ppm, center = vp.toPx(-52f, -196f))
  drawCircle(Color(0xFFEAF2FA), radius = 15f * vp.ppm, center = vp.toPx(-52f, -202f))
  drawCircle(FfLandForest, radius = 28f * vp.ppm, center = vp.toPx(174f, -74f))
  drawCircle(FfLandForest, radius = 15f * vp.ppm, center = vp.toPx(-172f, 124f))
  drawCircle(FfLandForest, radius = 12f * vp.ppm, center = vp.toPx(166f, 134f))
  drawCircle(FfLandForest, radius = 11f * vp.ppm, center = vp.toPx(168f, 162f))
  // Dual flank GLB city peninsulas
  drawRect(FfReef.copy(alpha = 0.72f), topLeft = vp.toPx(-728f, -234f), size = Size(476f * vp.ppm, 468f * vp.ppm))
  drawRect(FfLandBase, topLeft = vp.toPx(-714f, -222f), size = Size(448f * vp.ppm, 444f * vp.ppm))
  drawRect(Color(0xFF6B7280).copy(alpha = 0.65f), topLeft = vp.toPx(-700f, -208.15f), size = Size(420f * vp.ppm, 416.3f * vp.ppm))
  drawRect(FfReef.copy(alpha = 0.72f), topLeft = vp.toPx(266f, -138f), size = Size(248f * vp.ppm, 276f * vp.ppm))
  drawRect(FfLandBase, topLeft = vp.toPx(278f, -126f), size = Size(224f * vp.ppm, 252f * vp.ppm))
  drawRect(Color(0xFF8C8474).copy(alpha = 0.72f), topLeft = vp.toPx(291f, -112f), size = Size(198f * vp.ppm, 224f * vp.ppm))
}

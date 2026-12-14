package com.example.ui.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.state.GameMapId
import com.example.game.state.HudSnapshot
import com.example.game.world.GlbBuildingSpec
import com.example.game.world.HouseSpec
import com.example.game.world.TerrainHeightfield
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GoldenHour
import com.example.ui.theme.PalmMint
import com.example.ui.theme.SunsetCoral
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViceVoid
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

internal data class PanoramaMapViewport(
  val widthPx: Float,
  val heightPx: Float,
  val zoom: Float,
  val panX: Float,
  val panZ: Float,
  val worldSpan: Float = 960f,
  val isNextera: Boolean = true,
) {
  val ppm: Float = (min(widthPx, heightPx) / worldSpan) * zoom.coerceIn(1f, 3.6f)

  fun toPx(wx: Float, wz: Float): Offset =
    Offset(
      widthPx * 0.5f + (wx - panX) * ppm,
      heightPx * 0.5f + (wz - panZ) * ppm,
    )

  fun toWorld(px: Float, py: Float): Pair<Float, Float> {
    val safePpm = ppm.coerceAtLeast(0.05f)
    val wx =
      if (isNextera) (panX + (px - widthPx * 0.5f) / safePpm).coerceIn(-435f, 435f)
      else (panX + (px - widthPx * 0.5f) / safePpm).coerceIn(-710f, 510f)
    val wz =
      if (isNextera) (panZ + (py - heightPx * 0.5f) / safePpm).coerceIn(-435f, 435f)
      else (panZ + (py - heightPx * 0.5f) / safePpm).coerceIn(-280f, 280f)
    return wx to wz
  }
}

@Composable
internal fun PanoramaTacticalMapBox(
  hud: HudSnapshot,
  houses: List<HouseSpec>,
  glbBuildings: List<GlbBuildingSpec> = emptyList(),
  zoom: Float,
  panX: Float,
  panZ: Float,
  expanded: Boolean,
  onPanDelta: (dxMeters: Float, dzMeters: Float) -> Unit,
  onZoomIn: () -> Unit,
  onZoomOut: () -> Unit,
  onResetView: () -> Unit,
  onToggleExpand: () -> Unit,
  onTapWorld: (wx: Float, wz: Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val textMeasurer = rememberTextMeasurer()
  val mapId = hud.activeMapId
  val isNextera = mapId == GameMapId.NEXTERA
  val worldSpan = if (isNextera) 940f else 1260f

  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(12.dp))
        .background(Color(0xFF061A2E))
        .border(1.3.dp, ElectricCyan.copy(alpha = 0.68f), RoundedCornerShape(12.dp))
        .pointerInput(zoom, panX, panZ, worldSpan, isNextera) {
          detectTapGestures { offset ->
            val vp = PanoramaMapViewport(size.width.toFloat(), size.height.toFloat(), zoom, panX, panZ, worldSpan, isNextera)
            val (wx, wz) = vp.toWorld(offset.x, offset.y)
            onTapWorld(wx, wz)
          }
        }
        .pointerInput(zoom, worldSpan) {
          detectDragGestures { change, dragAmount ->
            change.consume()
            val ppm = (min(size.width.toFloat(), size.height.toFloat()) / worldSpan) * zoom.coerceIn(1f, 3.6f)
            if (ppm > 0.05f) {
              onPanDelta(-dragAmount.x / ppm, -dragAmount.y / ppm)
            }
          }
        }
        .testTag("tactical_8x8_map_canvas")
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val vp = PanoramaMapViewport(size.width, size.height, zoom, panX, panZ, worldSpan, isNextera)
      drawPanoramaMapScene(
        vp = vp,
        mapId = mapId,
        houses = houses,
        glbBuildings = glbBuildings,
        hud = hud,
        textMeasurer = textMeasurer,
        showInteractiveMarkers = true,
      )
    }

    // Top-left Wide Landscape Badge
    Row(
      horizontalArrangement = Arrangement.spacedBy(5.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.align(Alignment.TopStart)
          .padding(7.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(ViceVoid.copy(alpha = 0.78f))
          .border(1.dp, ElectricCyan.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
          .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
      Text(
        text =
          when (mapId) {
            GameMapId.INDIA -> "INDIA HD PANORAMA"
            GameMapId.NEXTERA -> "NEXTERA HD PANORAMA"
          },
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold),
        color = ElectricCyan,
      )
      Text(
        text = "${String.format(java.util.Locale.US, "%.1f", zoom)}x",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
        color = GoldenHour,
      )
    }

    // Top-right Zoom / Reset / Expand Panorama Controls
    Row(
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.align(Alignment.TopEnd).padding(7.dp),
    ) {
      MapControlPill(label = "-", onClick = onZoomOut, testTag = "panorama_zoom_out")
      MapControlPill(label = "+", onClick = onZoomIn, testTag = "panorama_zoom_in")
      MapControlPill(label = "RESET", onClick = onResetView, testTag = "panorama_zoom_reset")
      MapControlPill(
        label = if (expanded) "COMPACT" else "FULL WIDE",
        accent = GoldenHour,
        onClick = onToggleExpand,
        testTag = "panorama_expand_toggle",
      )
    }

    // Bottom helper legend strip
    Text(
      text = "Tap anywhere to Auto-Sprint · Drag to pan wide landscape",
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Medium),
      color = TextSecondary,
      modifier =
        Modifier.align(Alignment.BottomStart)
          .padding(7.dp)
          .clip(RoundedCornerShape(5.dp))
          .background(ViceVoid.copy(alpha = 0.74f))
          .padding(horizontal = 6.dp, vertical = 2.dp),
    )
  }
}

@Composable
private fun MapControlPill(
  label: String,
  onClick: () -> Unit,
  testTag: String,
  accent: Color = ElectricCyan,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.clip(RoundedCornerShape(6.dp))
        .background(ViceVoid.copy(alpha = 0.86f))
        .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 7.dp, vertical = 4.dp)
        .testTag(testTag),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold),
      color = TextPrimary,
    )
  }
}

internal fun DrawScope.drawPanoramaPreviewArtwork(
  mapId: GameMapId,
) {
  val isNextera = mapId == GameMapId.NEXTERA
  val vp =
    PanoramaMapViewport(
      widthPx = size.width,
      heightPx = size.height,
      zoom = 1.0f,
      panX = if (isNextera) 0f else -100f,
      panZ = 0f,
      worldSpan = if (isNextera) 940f else 1260f,
      isNextera = isNextera,
    )
  drawPanoramaMapScene(
    vp = vp,
    mapId = mapId,
    houses = emptyList(),
    glbBuildings = emptyList(),
    hud = null,
    textMeasurer = null,
    showInteractiveMarkers = false,
  )
}

private fun DrawScope.drawPanoramaMapScene(
  vp: PanoramaMapViewport,
  mapId: GameMapId,
  houses: List<HouseSpec>,
  glbBuildings: List<GlbBuildingSpec>,
  hud: HudSnapshot?,
  textMeasurer: TextMeasurer?,
  showInteractiveMarkers: Boolean,
) {
  val w = size.width
  val h = size.height

  // 1. Deep panoramic ocean gradient
  drawRect(
    brush =
      Brush.radialGradient(
        colors = listOf(Color(0xFF0D3557), Color(0xFF07213A), Color(0xFF041324)),
        center = Offset(w * 0.5f, h * 0.5f),
        radius = maxOf(w, h) * 0.75f,
      ),
  )

  // Outer horizon mountain & archipelago silhouettes (beyond +-265m)
  drawOuterHorizonPanorama(vp, isIndia = mapId == GameMapId.INDIA)

  // 2. High-res 8x8 + dual-city flank tactical grid
  for (gx in -720..540 step 60) {
    val isPlayableBound = gx == -240 || gx == 240
    val lineColor =
      if (isPlayableBound) ElectricCyan.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.085f)
    drawLine(lineColor, vp.toPx(gx.toFloat(), -360f), vp.toPx(gx.toFloat(), 360f), strokeWidth = if (isPlayableBound) 1.4f else 0.9f)
  }
  for (gz in -360..360 step 60) {
    val isPlayableBound = gz == -240 || gz == 240
    val lineColor =
      if (isPlayableBound) ElectricCyan.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.085f)
    drawLine(lineColor, vp.toPx(-740f, gz.toFloat()), vp.toPx(560f, gz.toFloat()), strokeWidth = if (isPlayableBound) 1.4f else 0.9f)
  }

  if (textMeasurer != null) {
    val gridStyle = TextStyle(color = Color.White.copy(alpha = 0.42f), fontSize = 8.sp, fontWeight = FontWeight.Bold)
    for (c in 0..7) {
      val pt = vp.toPx(-240f + c * 60f + 4f, -236f)
      if (pt.x in 4f..(w - 16f) && pt.y in 2f..(h - 14f)) {
        drawText(textMeasurer, ('A'.code + c).toChar().toString(), topLeft = pt, style = gridStyle)
      }
    }
    for (r in 0..7) {
      val pt = vp.toPx(-236f, -240f + r * 60f + 6f)
      if (pt.x in 4f..(w - 16f) && pt.y in 2f..(h - 14f)) {
        drawText(textMeasurer, "${r + 1}", topLeft = pt, style = gridStyle)
      }
    }
  }

  // 3. Detailed landmass, turquoise coastal reefs, contour bands & roads
  when (mapId) {
    GameMapId.INDIA -> {
      drawIndiaHighResLandmass(vp)
      drawDualGlbCityFlanks(vp)
    }
    GameMapId.NEXTERA -> drawNexteraHighResLandmass(vp)
  }

  // Shared TerrainHeightfield highway & road network for razor-sharp cartography
  val roadSegs =
    when (mapId) {
      GameMapId.INDIA -> TerrainHeightfield.indiaRoadSegments
      GameMapId.NEXTERA -> TerrainHeightfield.nexteraRoadSegments
    }
  for (seg in roadSegs) {
    val p1 = vp.toPx(seg.x1, seg.z1)
    val p2 = vp.toPx(seg.x2, seg.z2)
    val roadW = (seg.halfWidth * vp.ppm * 0.72f).coerceIn(1.5f, 6.2f)
    drawLine(Color(0xFF1E2430), p1, p2, strokeWidth = roadW + 1.2f, cap = StrokeCap.Round)
    drawLine(Color(0xFF6B7280), p1, p2, strokeWidth = roadW * 0.78f, cap = StrokeCap.Round)
  }
  when (mapId) {
    GameMapId.INDIA -> {
      // Siliguri Bridge & Andaman Sea Link
      drawLine(Color(0xFFE5E7EB), vp.toPx(76f, -62f), vp.toPx(122f, -62f), strokeWidth = (3.4f * vp.zoom).coerceAtLeast(2.4f), cap = StrokeCap.Round)
      drawLine(GoldenHour.copy(alpha = 0.88f), vp.toPx(28f, 118f), vp.toPx(158f, 134f), strokeWidth = (2.6f * vp.zoom).coerceAtLeast(2.0f))
    }
    GameMapId.NEXTERA -> {
      // Turbine Red Suspension Bridge & Intellect Moat Bridges
      drawLine(Color(0xFFEF4444), vp.toPx(-196f, 6f), vp.toPx(-154f, 6f), strokeWidth = (3.2f * vp.zoom).coerceAtLeast(2.2f))
      drawLine(GoldenHour.copy(alpha = 0.9f), vp.toPx(-16f, -84f), vp.toPx(-16f, -142f), strokeWidth = 2.4f)
      drawLine(GoldenHour.copy(alpha = 0.9f), vp.toPx(-96f, -92f), vp.toPx(-58f, -142f), strokeWidth = 2.2f)
      drawLine(GoldenHour.copy(alpha = 0.9f), vp.toPx(66f, -148f), vp.toPx(24f, -162f), strokeWidth = 2.2f)
    }
  }

  // 4. Houses (procedural houses on India + 25 scattered real GLB file houses on Nextera)
  for (house in houses) {
    val tl = vp.toPx(house.centerX - house.width * 0.5f, house.centerZ - house.depth * 0.5f)
    val sz = Size((house.width * vp.ppm).coerceAtLeast(2.4f), (house.depth * vp.ppm).coerceAtLeast(2.4f))
    drawRect(GoldenHour.copy(alpha = 0.84f), topLeft = tl, size = sz)
  }
  for (b in glbBuildings) {
    if (!b.id.startsWith("glb_house_")) continue
    val half = b.targetMaxHorizontalMeters * 0.42f
    val tl = vp.toPx(b.x - half, b.z - half)
    val side = (half * 2f * vp.ppm).coerceAtLeast(4.2f)
    val fill = if (b.assetPath.startsWith("pack15_")) GoldenHour else ElectricCyan
    drawRect(fill.copy(alpha = 0.88f), topLeft = tl, size = Size(side, side))
    drawRect(ViceVoid.copy(alpha = 0.72f), topLeft = tl, size = Size(side, side), style = Stroke(width = 1.0f))
  }

  // 5. Named POIs
  val poiList =
    when (mapId) {
      GameMapId.INDIA ->
        listOf(
          Triple("LOW POLY CITY", -490f, -218f),
          Triple("15 BUILDING TOWN", 390f, -124f),
          Triple("KASHMIR", -52f, -196f),
          Triple("JAISALMER", -118f, -112f),
          Triple("TAJ MAHAL", -48f, -118f),
          Triple("DELHI", 18f, -88f),
          Triple("UNITY", -146f, -42f),
          Triple("MUMBAI", -114f, 10f),
          Triple("KONARK", 58f, -34f),
          Triple("ASSAM", 184f, -84f),
          Triple("MEENAKSHI", -44f, 128f),
          Triple("CITY AREA", 82f, 44f),
          Triple("FACTORY", 88f, 108f),
          Triple("ANDAMAN", 174f, 148f),
          Triple("CAPE", -54f, 200f),
        )
      GameMapId.NEXTERA ->
        listOf(
          Triple("NORTH RIDGE", 0f, -335f),
          Triple("SOUTH COAST", 0f, 332f),
          Triple("WEST HIGHLANDS", -312f, -148f),
          Triple("EAST PLAINS", 308f, -72f),
          Triple("INTELLECT", -18f, -180f),
          Triple("TURBINE", -214f, 6f),
          Triple("MUSEUM", -178f, -80f),
          Triple("FARMTOPIA", -72f, 6f),
          Triple("PLAZARIA", -66f, 152f),
          Triple("GRAV LABS", -158f, 168f),
          Triple("CITY AREA", 68f, 90f),
          Triple("FACTORY", 132f, -26f),
          Triple("DECA", 24f, 172f),
          Triple("RUST TOWN", 188f, 22f),
          Triple("MORTAR", 148f, -112f),
        )
    }
  val poiStyle = TextStyle(color = Color.White, fontSize = if (vp.zoom > 1.3f) 8.5.sp else 7.5.sp, fontWeight = FontWeight.Bold)
  for ((label, px, pz) in poiList) {
    val pos = vp.toPx(px, pz)
    if (pos.x in -10f..(w + 10f) && pos.y in -10f..(h + 10f)) {
      drawCircle(ViceVoid, radius = 3.6f, center = pos)
      drawCircle(GoldenHour, radius = 2.4f, center = pos)
      if (textMeasurer != null) {
        drawText(
          textMeasurer = textMeasurer,
          text = label,
          topLeft = Offset((pos.x + 4f).coerceIn(2f, (w - 58f).coerceAtLeast(2f)), (pos.y - 6f).coerceIn(2f, (h - 12f).coerceAtLeast(2f))),
          style = poiStyle,
        )
      }
    }
  }

  // 6. Live Safe Zone, Breadcrumb Trail, Wide Camera FOV Cone & Player Markers
  if (showInteractiveMarkers && hud != null) {
    if (hud.playerTrailMapPos.size >= 2) {
      val path =
        Path().apply {
          val p0 = vp.toPx(hud.playerTrailMapPos.first().first, hud.playerTrailMapPos.first().second)
          moveTo(p0.x, p0.y)
          for (i in 1 until hud.playerTrailMapPos.size) {
            val pt = vp.toPx(hud.playerTrailMapPos[i].first, hud.playerTrailMapPos[i].second)
            lineTo(pt.x, pt.y)
          }
        }
      drawPath(path, color = GoldenHour.copy(alpha = 0.85f), style = Stroke(width = 2.1f))
    }

    val szPx = vp.toPx(hud.safeZoneCenterX, hud.safeZoneCenterZ)
    val szRadPx = hud.safeZoneRadius * vp.ppm
    drawCircle(
      color = if (hud.playerInsideSafeZone) ElectricCyan else SunsetCoral,
      radius = szRadPx,
      center = szPx,
      style = Stroke(width = 2.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 4f))),
    )

    val playerPx = vp.toPx(hud.playerX, hud.playerZ)

    // Wide-View Camera FOV Cone
    val coneLenPx = (48f * vp.ppm).coerceIn(20f, 92f)
    val halfFovRad = Math.toRadians((hud.cameraMode.baseFovDeg * 0.5).coerceIn(20.0, 48.0)).toFloat()
    val viewDirYaw = hud.cameraYawRad + kotlin.math.PI.toFloat()
    val leftAng = viewDirYaw - halfFovRad
    val rightAng = viewDirYaw + halfFovRad
    val conePath =
      Path().apply {
        moveTo(playerPx.x, playerPx.y)
        lineTo(playerPx.x + sin(leftAng) * coneLenPx, playerPx.y + cos(leftAng) * coneLenPx)
        lineTo(playerPx.x + sin(rightAng) * coneLenPx, playerPx.y + cos(rightAng) * coneLenPx)
        close()
      }
    drawPath(conePath, color = ElectricCyan.copy(alpha = 0.22f))

    hud.mapAutoSprintTarget?.let { (tx, tz) ->
      val targetPx = vp.toPx(tx, tz)
      drawLine(GoldenHour, playerPx, targetPx, strokeWidth = 2.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))
      drawCircle(ViceVoid, radius = 7.0f, center = targetPx)
      drawCircle(GoldenHour, radius = 4.6f, center = targetPx)
    }
    drawCircle(ViceVoid, radius = 7.0f, center = playerPx)
    drawCircle(PalmMint, radius = 4.8f, center = playerPx)
  }
}

private fun DrawScope.drawOuterHorizonPanorama(vp: PanoramaMapViewport, isIndia: Boolean) {
  if (isIndia) {
    // Distant Himalayan Range crowning north skyline + distant Eastern & Southern ocean atolls
    val himalayanPath =
      Path().apply {
        val p0 = vp.toPx(-420f, -268f)
        moveTo(p0.x, p0.y)
        listOf(
          Pair(-340f, -315f), Pair(-230f, -295f), Pair(-120f, -342f),
          Pair(-40f, -356f), Pair(60f, -330f), Pair(170f, -348f),
          Pair(290f, -310f), Pair(410f, -278f), Pair(410f, -252f),
          Pair(-420f, -252f),
        ).forEach { (hx, hz) ->
          val pt = vp.toPx(hx, hz)
          lineTo(pt.x, pt.y)
        }
        close()
      }
    drawPath(himalayanPath, color = Color(0xFF1F384D))
    val snowCaps =
      listOf(
        Triple(-120f, -322f, 24f),
        Triple(-40f, -336f, 30f),
        Triple(60f, -312f, 22f),
        Triple(170f, -326f, 26f),
      )
    for ((sx, sz, sr) in snowCaps) {
      drawCircle(Color(0xFFD6E8F8).copy(alpha = 0.55f), radius = sr * vp.ppm, center = vp.toPx(sx, sz))
    }
    val outerAtolls = listOf(Pair(-320f, -80f), Pair(-305f, 120f), Pair(310f, -45f), Pair(295f, 165f), Pair(-25f, 305f))
    for ((ax, az) in outerAtolls) {
      drawCircle(Color(0xFF164E63).copy(alpha = 0.6f), radius = 34f * vp.ppm, center = vp.toPx(ax, az))
      drawCircle(Color(0xFF284D35).copy(alpha = 0.72f), radius = 19f * vp.ppm, center = vp.toPx(ax, az))
    }
  } else {
    // Outer Nextera Archipelago Horizon Islands framing the wide sea
    val outerIslands =
      listOf(
        Triple(-330f, -150f, 32f),
        Triple(-345f, 95f, 36f),
        Triple(335f, -130f, 38f),
        Triple(340f, 110f, 34f),
        Triple(-165f, -315f, 30f),
        Triple(150f, -310f, 34f),
        Triple(-140f, 305f, 28f),
        Triple(160f, 300f, 30f),
      )
    for ((ix, iz, ir) in outerIslands) {
      drawCircle(Color(0xFF14536E).copy(alpha = 0.55f), radius = (ir + 15f) * vp.ppm, center = vp.toPx(ix, iz))
      drawCircle(Color(0xFF234B36).copy(alpha = 0.78f), radius = ir * vp.ppm, center = vp.toPx(ix, iz))
      drawCircle(Color(0xFF566353).copy(alpha = 0.5f), radius = (ir * 0.45f) * vp.ppm, center = vp.toPx(ix, iz))
    }
  }
}

private fun DrawScope.drawIndiaHighResLandmass(vp: PanoramaMapViewport) {
  // Turquoise Coastal Reefs
  val reefs =
    listOf(
      Triple(-52f, -192f, 54f), Triple(-122f, -124f, 58f), Triple(-144f, -34f, 54f),
      Triple(-20f, -68f, 118f), Triple(66f, -46f, 64f), Triple(170f, -84f, 64f),
      Triple(-54f, 68f, 94f), Triple(-54f, 168f, 66f), Triple(-172f, 124f, 26f),
      Triple(166f, 148f, 36f),
    )
  for ((lx, lz, lr) in reefs) {
    drawCircle(Color(0xFF155E75).copy(alpha = 0.85f), radius = lr * vp.ppm, center = vp.toPx(lx, lz))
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
  drawPath(indiaPoly, color = Color(0xFF284D35))
  drawPath(indiaPoly, color = Color(0xFFD4BA84).copy(alpha = 0.55f), style = Stroke(width = 2.0f))

  // Regional elevation & biome contours
  drawCircle(Color(0xFF476A48), radius = 58f * vp.ppm, center = vp.toPx(-36f, -46f))
  drawCircle(Color(0xFF8E7A56).copy(alpha = 0.72f), radius = 34f * vp.ppm, center = vp.toPx(-124f, -112f)) // Thar Desert
  drawCircle(Color(0xFF4F5D66), radius = 26f * vp.ppm, center = vp.toPx(-52f, -196f)) // Kashmir foothills
  drawCircle(Color(0xFFEAF2FA), radius = 15f * vp.ppm, center = vp.toPx(-52f, -202f)) // Himalayan Snow
  drawCircle(Color(0xFF447849), radius = 28f * vp.ppm, center = vp.toPx(174f, -74f)) // Assam forest
  drawCircle(Color(0xFF447849), radius = 15f * vp.ppm, center = vp.toPx(-172f, 124f)) // Lakshadweep
  drawCircle(Color(0xFF447849), radius = 12f * vp.ppm, center = vp.toPx(166f, 134f))  // Andaman N
  drawCircle(Color(0xFF447849), radius = 11f * vp.ppm, center = vp.toPx(168f, 162f))  // Andaman S
  // East Bay Metro City Peninsula (cx = 82, cz = 44)
  drawCircle(Color(0xFF155E75).copy(alpha = 0.85f), radius = 48f * vp.ppm, center = vp.toPx(82f, 44f))
  drawRect(Color(0xFF284D35), topLeft = vp.toPx(40f, 4f), size = Size(84f * vp.ppm, 80f * vp.ppm))
  drawRect(Color(0xFF94A3B8).copy(alpha = 0.55f), topLeft = vp.toPx(50f, 12f), size = Size(64f * vp.ppm, 64f * vp.ppm))
  // Industrial Factory District Peninsula (2x scale: Sewing x=58, Abandoned x=106, z=108)
  drawCircle(Color(0xFF155E75).copy(alpha = 0.85f), radius = 64f * vp.ppm, center = vp.toPx(92f, 112f))
  drawRect(Color(0xFF284D35), topLeft = vp.toPx(34f, 82f), size = Size(118f * vp.ppm, 60f * vp.ppm))
  drawRect(Color(0xFF94A3B8).copy(alpha = 0.68f), topLeft = vp.toPx(40f, 90f), size = Size(102f * vp.ppm, 42f * vp.ppm))
  drawRect(Color(0xFFF59E0B).copy(alpha = 0.88f), topLeft = vp.toPx(46.9f, 93.54f), size = Size(16.76f * vp.ppm, 24.0f * vp.ppm))
  drawRect(Color(0xFFD97706).copy(alpha = 0.88f), topLeft = vp.toPx(76.4f, 97.0f), size = Size(59.2f * vp.ppm, 22.0f * vp.ppm))
}

private fun DrawScope.drawNexteraHighResLandmass(vp: PanoramaMapViewport) {
  // Expanded 4-sided coastal reef halo (North, South, East, West + 4 corners)
  drawRect(
    color = Color(0xFF155E75).copy(alpha = 0.85f),
    topLeft = vp.toPx(-422f, -422f),
    size = Size(844f * vp.ppm, 844f * vp.ppm),
  )
  val reefs =
    listOf(
      Triple(-18f, -184f, 84f), Triple(-218f, 6f, 46f), Triple(-172f, -86f, 70f),
      Triple(-24f, 22f, 128f), Triple(-158f, 166f, 74f), Triple(-6f, 168f, 92f),
      Triple(146f, 134f, 76f), Triple(164f, -14f, 86f), Triple(126f, -146f, 66f),
    )
  for ((lx, lz, lr) in reefs) {
    drawCircle(Color(0xFF155E75).copy(alpha = 0.85f), radius = lr * vp.ppm, center = vp.toPx(lx, lz))
  }

  // Expanded 4-Sided Nextera Outer Landmass (North, South, East, West + 4 Corners)
  drawRect(Color(0xFF284D35), topLeft = vp.toPx(-296f, -408f), size = Size(592f * vp.ppm, 176f * vp.ppm))
  drawRect(Color(0xFF284D35), topLeft = vp.toPx(-304f, 224f), size = Size(608f * vp.ppm, 184f * vp.ppm))
  drawRect(Color(0xFF284D35), topLeft = vp.toPx(-408f, -356f), size = Size(180f * vp.ppm, 348f * vp.ppm))
  drawRect(Color(0xFF284D35), topLeft = vp.toPx(-408f, 98f), size = Size(188f * vp.ppm, 280f * vp.ppm))
  drawRect(Color(0xFF284D35), topLeft = vp.toPx(220f, -356f), size = Size(188f * vp.ppm, 712f * vp.ppm))
  for ((cx, cz) in listOf(Pair(-314f, -312f), Pair(314f, -312f), Pair(-314f, 314f), Pair(314f, 314f))) {
    drawCircle(Color(0xFF284D35), radius = 94f * vp.ppm, center = vp.toPx(cx, cz))
  }

  val lobes =
    listOf(
      Triple(-18f, -184f, 70f), Triple(-218f, 6f, 36f), Triple(-172f, -86f, 56f),
      Triple(-24f, 22f, 112f), Triple(-158f, 166f, 60f), Triple(-6f, 168f, 80f),
      Triple(146f, 134f, 64f), Triple(164f, -14f, 74f), Triple(126f, -146f, 54f),
    )
  for ((lx, lz, lr) in lobes) {
    drawCircle(Color(0xFF284D35), radius = lr * vp.ppm, center = vp.toPx(lx, lz))
  }
  // Curved Intellect Moat Turquoise Channel
  drawArc(
    color = Color(0xFF1985A1),
    startAngle = 15f,
    sweepAngle = 150f,
    useCenter = false,
    topLeft = vp.toPx(-104f, -266f),
    size = Size(172f * vp.ppm, 172f * vp.ppm),
    style = Stroke(width = (14f * vp.ppm).coerceAtLeast(3.5f)),
  )
  // Biome elevation bands (Farmtopia Sage/Terracotta, Mortar Ridge, Twin Mountain)
  drawCircle(Color(0xFF447849).copy(alpha = 0.72f), radius = 32f * vp.ppm, center = vp.toPx(-72f, 6f))
  drawCircle(Color(0xFF8C5332).copy(alpha = 0.65f), radius = 22f * vp.ppm, center = vp.toPx(-56f, 22f))
  drawCircle(Color(0xFF6B5D44).copy(alpha = 0.75f), radius = 26f * vp.ppm, center = vp.toPx(156f, -158f))
  drawCircle(Color(0xFF8E7A56).copy(alpha = 0.55f), radius = 20f * vp.ppm, center = vp.toPx(176f, -68f))
  // Industrial Factory District (2x scale: Sewing x=104, Abandoned x=150, z=-26)
  drawRect(Color(0xFF94A3B8).copy(alpha = 0.68f), topLeft = vp.toPx(86f, -44f), size = Size(100f * vp.ppm, 42f * vp.ppm))
  drawRect(Color(0xFFF59E0B).copy(alpha = 0.88f), topLeft = vp.toPx(92.9f, -40.46f), size = Size(16.76f * vp.ppm, 24.0f * vp.ppm))
  drawRect(Color(0xFFD97706).copy(alpha = 0.88f), topLeft = vp.toPx(120.4f, -37.0f), size = Size(59.2f * vp.ppm, 22.0f * vp.ppm))
}

private fun DrawScope.drawDualGlbCityFlanks(vp: PanoramaMapViewport) {
  // West Flank Peninsula: Low Poly City (low_poly_city_v2.glb, 420m) at X=[-700..-280], Z=[-208.15..+208.15]
  drawRect(
    color = Color(0xFF155E75).copy(alpha = 0.85f),
    topLeft = vp.toPx(-728f, -234f),
    size = Size(476f * vp.ppm, 468f * vp.ppm),
  )
  drawRect(
    color = Color(0xFF284D35),
    topLeft = vp.toPx(-714f, -222f),
    size = Size(448f * vp.ppm, 444f * vp.ppm),
  )
  drawRect(
    color = Color(0xFF334155),
    topLeft = vp.toPx(-700f, -208.15f),
    size = Size(420f * vp.ppm, 416.3f * vp.ppm),
  )
  val lpcBlockXs = listOf(-680f, -584f, -488f, -392f)
  val lpcBlockZs = listOf(-188f, -92f, 4f, 100f)
  for (bx in lpcBlockXs) {
    for (bz in lpcBlockZs) {
      drawRect(
        color = Color(0xFF60A5FA).copy(alpha = 0.82f),
        topLeft = vp.toPx(bx, bz),
        size = Size(76f * vp.ppm, 76f * vp.ppm),
      )
    }
  }
  drawRect(
    color = ElectricCyan.copy(alpha = 0.92f),
    topLeft = vp.toPx(-700f, -208.15f),
    size = Size(420f * vp.ppm, 416.3f * vp.ppm),
    style = Stroke(width = 1.6f),
  )

  // East Flank Peninsula: 15 Building Town (pack_-_low_poly_-_15_building.glb, 224m) at X=[+291..+489], Z=[-112..+112]
  drawRect(
    color = Color(0xFF155E75).copy(alpha = 0.85f),
    topLeft = vp.toPx(266f, -138f),
    size = Size(248f * vp.ppm, 276f * vp.ppm),
  )
  drawRect(
    color = Color(0xFF284D35),
    topLeft = vp.toPx(278f, -126f),
    size = Size(224f * vp.ppm, 252f * vp.ppm),
  )
  drawRect(
    color = Color(0xFF3F3B36),
    topLeft = vp.toPx(291f, -112f),
    size = Size(198f * vp.ppm, 224f * vp.ppm),
  )
  val fifteenFootprints =
    listOf(
      floatArrayOf(300f, -104f, 48f, 36f),
      floatArrayOf(364f, -104f, 48f, 36f),
      floatArrayOf(428f, -104f, 52f, 36f),
      floatArrayOf(300f, -52f, 44f, 36f),
      floatArrayOf(360f, -52f, 48f, 36f),
      floatArrayOf(424f, -52f, 56f, 36f),
      floatArrayOf(300f, -4f, 44f, 36f),
      floatArrayOf(360f, -4f, 48f, 36f),
      floatArrayOf(424f, -4f, 56f, 36f),
      floatArrayOf(300f, 44f, 48f, 32f),
      floatArrayOf(364f, 44f, 44f, 32f),
      floatArrayOf(424f, 44f, 52f, 32f),
      floatArrayOf(308f, 80f, 44f, 24f),
      floatArrayOf(368f, 80f, 44f, 24f),
      floatArrayOf(428f, 80f, 48f, 24f),
    )
  for (fp in fifteenFootprints) {
    drawRect(
      color = GoldenHour.copy(alpha = 0.88f),
      topLeft = vp.toPx(fp[0], fp[1]),
      size = Size(fp[2] * vp.ppm, fp[3] * vp.ppm),
    )
  }
  drawRect(
    color = GoldenHour,
    topLeft = vp.toPx(291f, -112f),
    size = Size(198f * vp.ppm, 224f * vp.ppm),
    style = Stroke(width = 1.6f),
  )
}

package com.example.ui.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import android.graphics.Paint
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.state.DropPhase
import com.example.game.state.GameMapId
import com.example.game.state.HudSnapshot
import com.example.game.state.LootCategory
import com.example.game.world.GlbBuildingSpec
import com.example.game.world.HouseSpec
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GoldenHour
import com.example.ui.theme.NeonPink
import com.example.ui.theme.PalmMint
import com.example.ui.theme.SunsetCoral
import com.example.ui.theme.ViceSurface
import com.example.ui.theme.ViceVoid
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MinimapRadar(
  hud: HudSnapshot,
  houses: List<HouseSpec>,
  onTapMap: () -> Unit,
  modifier: Modifier = Modifier,
  glbBuildings: List<GlbBuildingSpec> = emptyList(),
  radarSize: Dp = 116.dp,
  showGunshotAlerts: Boolean = true,
  showLootFinder: Boolean = true,
  showTeammateNicknames: Boolean = true,
  isRotatingMinimap: Boolean = true,
) {
  Column(horizontalAlignment = Alignment.Start, modifier = modifier) {
    Box(
      modifier =
        Modifier.size(radarSize)
          .clip(RoundedCornerShape(3.dp))
          .background(ViceSurface)
          .border(1.2.dp, Color.White.copy(alpha = 0.62f), RoundedCornerShape(3.dp))
          .clickable(onClick = onTapMap)
          .testTag("minimap_radar")
    ) {
      Canvas(modifier = Modifier.matchParentSize()) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        // Wider landscape radar coverage on ground & ultra-wide view while airborne
        val scale = if (hud.dropPhase != DropPhase.GROUND) 0.21f else 0.64f

        drawRect(color = Color(0xFF0A243D))

        val camYawDeg = Math.toDegrees(hud.cameraYawRad.toDouble()).toFloat()
        val mapRotationDeg = if (isRotatingMinimap) -camYawDeg else 0f

        fun toRadar(wx: Float, wz: Float): Offset {
          val dx = (wx - hud.playerX) * scale
          val dz = (wz - hud.playerZ) * scale
          return Offset(cx + dx, cy + dz)
        }

        rotate(degrees = mapRotationDeg, pivot = Offset(cx, cy)) {

          val deepWater = Color(0xFF0A243D)
          val shallowReef = Color(0xFF155E75)
          val moatTurquoise = Color(0xFF1985A1)
          val oliveLand = Color(0xFF284D35)
          val farmTerracotta = Color(0xFF8C5332)
          val farmSage = Color(0xFF447849)
          val desertSand = Color(0xFF8E7A56)
          val mudClay = Color(0xFF6B5D44)
          val roadColor = Color(0xFF424554)
          val woodColor = Color(0xFF755236)
          val pinkMosaic = Color(0xFFD678B0)

          val waterExtent = 860f
          drawRect(
            color = deepWater,
            topLeft = toRadar(-waterExtent, -waterExtent),
            size = Size(waterExtent * 2f * scale, waterExtent * 2f * scale),
          )

          // Tactical grid
          val gridBound = 720
          val gridStep = 120
          for (g in -gridBound..gridBound step gridStep) {
            drawLine(
              color = Color.White.copy(alpha = 0.09f),
              start = toRadar(g.toFloat(), -gridBound.toFloat()),
              end = toRadar(g.toFloat(), gridBound.toFloat()),
              strokeWidth = 0.8f,
            )
            drawLine(
              color = Color.White.copy(alpha = 0.09f),
              start = toRadar(-gridBound.toFloat(), g.toFloat()),
              end = toRadar(gridBound.toFloat(), g.toFloat()),
              strokeWidth = 0.8f,
            )
          }

          if (hud.activeMapId == GameMapId.INDIA) {
            // India Coastal Flanks: West Low Poly City & East 15 Building Town
            drawRect(
              color = shallowReef,
              topLeft = toRadar(-728f, -234f),
              size = Size(476f * scale, 468f * scale),
            )
            drawRect(
              color = oliveLand,
              topLeft = toRadar(-714f, -222f),
              size = Size(448f * scale, 444f * scale),
            )
            drawRect(
              color = Color(0xFF334155),
              topLeft = toRadar(-700f, -208.15f),
              size = Size(420f * scale, 416.3f * scale),
            )
            val lpcBlockXs = listOf(-680f, -584f, -488f, -392f)
            val lpcBlockZs = listOf(-188f, -92f, 4f, 100f)
            for (bx in lpcBlockXs) {
              for (bz in lpcBlockZs) {
                drawRect(
                  color = Color(0xFF60A5FA).copy(alpha = 0.80f),
                  topLeft = toRadar(bx, bz),
                  size = Size(76f * scale, 76f * scale),
                )
              }
            }
            drawRect(
              color = ElectricCyan.copy(alpha = 0.90f),
              topLeft = toRadar(-700f, -208.15f),
              size = Size(420f * scale, 416.3f * scale),
              style = Stroke(width = 1.6f),
            )

            drawRect(
              color = shallowReef,
              topLeft = toRadar(266f, -138f),
              size = Size(248f * scale, 276f * scale),
            )
            drawRect(
              color = oliveLand,
              topLeft = toRadar(278f, -126f),
              size = Size(224f * scale, 252f * scale),
            )
            drawRect(
              color = Color(0xFF3F3B36),
              topLeft = toRadar(291f, -112f),
              size = Size(198f * scale, 224f * scale),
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
                color = GoldenHour.copy(alpha = 0.85f),
                topLeft = toRadar(fp[0], fp[1]),
                size = Size(fp[2] * scale, fp[3] * scale),
              )
            }
            drawRect(
              color = GoldenHour,
              topLeft = toRadar(291f, -112f),
              size = Size(198f * scale, 224f * scale),
              style = Stroke(width = 1.6f),
            )
            // Coastal turquoise reefs around India mainland, Lakshadweep & Andaman
            val indiaReefs =
              listOf(
                Triple(-52f, -192f, 54f),   // Kashmir
                Triple(-122f, -124f, 58f),  // Rajasthan Thar
                Triple(-144f, -34f, 54f),   // Gujarat
                Triple(-20f, -68f, 118f),   // North-Central India
                Triple(66f, -46f, 64f),     // Odisha coast
                Triple(170f, -84f, 64f),    // Assam / Kaziranga
                Triple(-54f, 68f, 94f),     // Deccan
                Triple(-54f, 168f, 66f),    // South / Kanyakumari
                Triple(-172f, 124f, 26f),   // Lakshadweep
                Triple(166f, 148f, 36f),    // Andaman & Nicobar
              )
            for ((lx, lz, lr) in indiaReefs) {
              drawCircle(color = shallowReef, radius = lr * scale, center = toRadar(lx, lz))
            }

            // India Peninsula & Assam Silhouette
            val indiaPoly =
              Path().apply {
                val p0 = toRadar(-52f, -218f)
                moveTo(p0.x, p0.y)
                listOf(
                  Pair(-22f, -186f),
                  Pair(-10f, -142f),
                  Pair(60f, -100f),
                  Pair(84f, -72f),
                  Pair(122f, -76f),
                  Pair(178f, -118f),
                  Pair(216f, -96f),
                  Pair(192f, -36f),
                  Pair(148f, -48f),
                  Pair(96f, -46f),
                  Pair(76f, -6f),
                  Pair(36f, 44f),
                  Pair(-12f, 122f),
                  Pair(-54f, 218f),
                  Pair(-94f, 148f),
                  Pair(-124f, 38f),
                  Pair(-178f, -16f),
                  Pair(-182f, -54f),
                  Pair(-148f, -64f),
                  Pair(-142f, -124f),
                  Pair(-96f, -172f),
                ).forEach { (wx, wz) ->
                  val pt = toRadar(wx, wz)
                  lineTo(pt.x, pt.y)
                }
                close()
              }
            drawPath(indiaPoly, color = oliveLand)

            // Kashmir Himalayas Snow Crown & Thar Golden Desert
            drawCircle(color = Color(0xFFEAF2FA), radius = 32f * scale, center = toRadar(-52f, -196f))
            drawCircle(color = desertSand, radius = 38f * scale, center = toRadar(-122f, -126f))
            // Lakshadweep & Andaman Islands
            drawCircle(color = farmSage, radius = 15f * scale, center = toRadar(-172f, 124f))
            drawCircle(color = farmSage, radius = 12f * scale, center = toRadar(166f, 134f))
            drawCircle(color = farmSage, radius = 11f * scale, center = toRadar(168f, 162f))
            // East Bay Metro City Peninsula & Plaza (cx = 82, cz = 44)
            drawCircle(color = shallowReef, radius = 48f * scale, center = toRadar(82f, 44f))
            drawRect(color = oliveLand, topLeft = toRadar(42f, 6f), size = Size(80f * scale, 76f * scale))
            drawRect(color = Color(0xFF9CA3AF).copy(alpha = 0.72f), topLeft = toRadar(50f, 12f), size = Size(64f * scale, 64f * scale))
            drawCircle(color = ElectricCyan, radius = 4.2f * scale, center = toRadar(96.8f, 29.8f))
            drawRect(color = Color(0xFFDC2626), topLeft = toRadar(56f, 54f), size = Size(16f * scale, 12f * scale))
            drawRect(color = Color(0xFF2563EB), topLeft = toRadar(96f, 56f), size = Size(14f * scale, 11f * scale))

            // Industrial Factory District Peninsula (2x scale: Sewing x=58, Abandoned x=106, z=108)
            drawCircle(color = shallowReef, radius = 64f * scale, center = toRadar(92f, 112f))
            drawRect(color = oliveLand, topLeft = toRadar(34f, 82f), size = Size(118f * scale, 60f * scale))
            drawRect(color = Color(0xFF9CA3AF).copy(alpha = 0.72f), topLeft = toRadar(40f, 90f), size = Size(102f * scale, 42f * scale))
            drawRect(color = Color(0xFFF59E0B), topLeft = toRadar(46.9f, 93.54f), size = Size(16.76f * scale, 24.0f * scale))
            drawRect(color = Color(0xFFD97706), topLeft = toRadar(76.4f, 97.0f), size = Size(59.2f * scale, 22.0f * scale))

            // Shared India Highway Network
            for (seg in com.example.game.world.TerrainHeightfield.roadSegments) {
              drawLine(
                color = roadColor,
                start = toRadar(seg.x1, seg.z1),
                end = toRadar(seg.x2, seg.z2),
                strokeWidth = (seg.halfWidth * 1.9f * scale).coerceAtLeast(1.8f),
              )
            }

            // Siliguri Bridge, Andaman Sentosa Bridge & Mumbai Gateway Pier
            drawLine(
              color = Color(0xFFD1D5DB),
              start = toRadar(76f, -62f),
              end = toRadar(122f, -62f),
              strokeWidth = (9f * scale).coerceAtLeast(2.2f),
            )
            drawLine(
              color = GoldenHour.copy(alpha = 0.85f),
              start = toRadar(28f, 118f),
              end = toRadar(158f, 134f),
              strokeWidth = (6f * scale).coerceAtLeast(1.8f),
            )
            drawRect(color = woodColor, topLeft = toRadar(-146f, 4f), size = Size(28f * scale, 12f * scale))

            // Bharat Produce Market & Waterfalls
            drawCircle(color = PalmMint, radius = 4.6f * scale, center = toRadar(hud.marketMapPos.first, hud.marketMapPos.second))
            drawCircle(color = ElectricCyan.copy(alpha = 0.9f), radius = 7f * scale, center = toRadar(-42f, -176f))
            drawCircle(color = ElectricCyan.copy(alpha = 0.9f), radius = 7f * scale, center = toRadar(192f, -56f))

            // Signature Landmark Pins (Taj, India Gate, Jaisalmer, Unity, Gateway, Konark, Kaziranga, Meenakshi, Cape)
            val landmarkPins =
              listOf(
                Pair(-52f, -196f),
                Pair(-122f, -138f),
                Pair(-48f, -134f),
                Pair(18f, -104f),
                Pair(-138f, -48f),
                Pair(-118f, 10f),
                Pair(66f, -58f),
                Pair(178f, -92f),
                Pair(-46f, 108f),
                Pair(-54f, 206f),
              )
            for ((lx, lz) in landmarkPins) {
              val p = toRadar(lx, lz)
              drawCircle(color = Color.White.copy(alpha = 0.9f), radius = 3.2f, center = p)
              drawCircle(color = GoldenHour, radius = 2.0f, center = p)
            }
          } else {
            // Continuous expanded 4-sided coastal reef halo around Nextera (~1120m x 1120m)
            drawRect(
              color = shallowReef,
              topLeft = toRadar(-560f, -560f),
              size = Size(1120f * scale, 1120f * scale),
            )
            // Continuous flat-plain green island covering all 4 sides & corners (no water gap ring)
            drawRect(
              color = oliveLand,
              topLeft = toRadar(-540f, -540f),
              size = Size(1080f * scale, 1080f * scale),
            )
            drawCircle(color = desertSand, radius = 78f * scale, center = toRadar(164f, -14f))

            // Carve only compact Turbine Cove, Marina Pier boat slip & tight Intellect Center Moat
            drawCircle(color = moatTurquoise, radius = 32f * scale, center = toRadar(-162f, 6f))
            drawCircle(color = moatTurquoise, radius = 18f * scale, center = toRadar(-198f, 100f))
            drawCircle(
              color = moatTurquoise,
              radius = 84f * scale,
              center = toRadar(-18f, -182f),
              style = Stroke(width = 21f * scale),
            )
            // Re-fill North Intellect Island core clean over moat ring
            drawCircle(color = oliveLand, radius = 69f * scale, center = toRadar(-18f, -184f))
            drawCircle(color = Color(0xFF4A5848), radius = 34f * scale, center = toRadar(-18f, -180f))
            drawCircle(color = Color(0xFFCBD5E1), radius = 14f * scale, center = toRadar(-18f, -180f))

            // Farmtopia patchwork fields (terracotta & sage)
            drawRect(color = farmTerracotta, topLeft = toRadar(-106f, -38f), size = Size(68f * scale, 84f * scale))
            drawRect(color = farmSage, topLeft = toRadar(-94f, -16f), size = Size(44f * scale, 44f * scale))
            drawRect(color = Color(0xFFE0A83E), topLeft = toRadar(-79f, -1f), size = Size(14f * scale, 14f * scale))

            // Museum white plaza & gold hall
            drawRect(color = Color(0xFFEAE6DC), topLeft = toRadar(-194f, -96f), size = Size(32f * scale, 32f * scale))
            drawRect(color = GoldenHour, topLeft = toRadar(-185f, -87f), size = Size(14f * scale, 14f * scale))

            // Grav Labs golden reactor ring & geodesic dome
            drawCircle(color = GoldenHour, radius = 24f * scale, center = toRadar(-158f, 168f))
            drawCircle(color = Color(0xFF28303E), radius = 14f * scale, center = toRadar(-158f, 168f))
            drawCircle(color = GoldenHour, radius = 12f * scale, center = toRadar(-134f, 168f))

            // Grav Labs SW Marina Pier
            drawRect(color = woodColor, topLeft = toRadar(-201f, 61f), size = Size(6f * scale, 32f * scale))
            drawRect(color = woodColor, topLeft = toRadar(-206f, 87f), size = Size(16f * scale, 5.5f * scale))

            // Plazaria courtyard
            drawRect(color = Color(0xFFE5DFCE), topLeft = toRadar(-84f, 136f), size = Size(36f * scale, 30f * scale))
            drawRect(color = GoldenHour.copy(alpha = 0.85f), topLeft = toRadar(-74f, 144f), size = Size(16f * scale, 14f * scale))

            // Deca Square iconic pink mosaic plaza + central golden octagon
            drawCircle(color = pinkMosaic, radius = 25f * scale, center = toRadar(24f, 172f))
            drawCircle(color = GoldenHour, radius = 10f * scale, center = toRadar(24f, 172f))

            // Mud Site earthen quarry terraces
            drawCircle(color = mudClay, radius = 28f * scale, center = toRadar(154f, 148f))

            // Mortar Ruins crater + Rust Town cranes
            drawCircle(color = Color(0xFF5C4E38), radius = 17f * scale, center = toRadar(176f, -68f))
            drawRect(color = Color(0xFFD49830), topLeft = toRadar(168f, 16f), size = Size(34f * scale, 8f * scale))

            // Metro City Area urban plaza, Hospital & Police Station (cx = 68, cz = 90)
            drawRect(color = Color(0xFF9CA3AF).copy(alpha = 0.72f), topLeft = toRadar(36f, 58f), size = Size(64f * scale, 64f * scale))
            drawCircle(color = ElectricCyan, radius = 4.2f * scale, center = toRadar(82.8f, 75.8f))
            drawRect(color = Color(0xFFDC2626), topLeft = toRadar(42f, 100f), size = Size(16f * scale, 12f * scale))
            drawRect(color = Color(0xFF2563EB), topLeft = toRadar(82f, 102f), size = Size(14f * scale, 11f * scale))

            // Industrial Factory District (2x scale: Sewing x=104, Abandoned x=150, z=-26)
            drawRect(color = Color(0xFF9CA3AF).copy(alpha = 0.72f), topLeft = toRadar(86f, -44f), size = Size(100f * scale, 42f * scale))
            drawRect(color = Color(0xFFF59E0B), topLeft = toRadar(92.9f, -40.46f), size = Size(16.76f * scale, 24.0f * scale))
            drawRect(color = Color(0xFFD97706), topLeft = toRadar(120.4f, -37.0f), size = Size(59.2f * scale, 22.0f * scale))

            // Shared Nextera Highway Network from TerrainHeightfield.roadSegments
            for (seg in com.example.game.world.TerrainHeightfield.roadSegments) {
              drawLine(
                color = roadColor,
                start = toRadar(seg.x1, seg.z1),
                end = toRadar(seg.x2, seg.z2),
                strokeWidth = (seg.halfWidth * 1.9f * scale).coerceAtLeast(1.8f),
              )
            }

            // Iconic Turbine Red Suspension Bridge
            drawLine(
              color = Color(0xFFDC2626),
              start = toRadar(-170f, -38f),
              end = toRadar(-170f, 46f),
              strokeWidth = (10f * scale).coerceAtLeast(2.4f),
            )
            // Intellect Center 3 Moat Bridges
            drawLine(color = Color(0xFFD1D5DB), start = toRadar(-16f, -84f), end = toRadar(-16f, -142f), strokeWidth = (8f * scale).coerceAtLeast(2.0f))
            drawLine(color = Color(0xFFD1D5DB), start = toRadar(-96f, -92f), end = toRadar(-58f, -142f), strokeWidth = (8f * scale).coerceAtLeast(2.0f))
            drawLine(color = Color(0xFFD1D5DB), start = toRadar(66f, -148f), end = toRadar(24f, -162f), strokeWidth = (8f * scale).coerceAtLeast(2.0f))

            // Farmtopia Produce Market & Waterfalls
            drawCircle(color = PalmMint, radius = 4.6f * scale, center = toRadar(hud.marketMapPos.first, hud.marketMapPos.second))
            drawCircle(color = ElectricCyan.copy(alpha = 0.9f), radius = 8f * scale, center = toRadar(-48f, -118f))
            drawCircle(color = ElectricCyan.copy(alpha = 0.9f), radius = 7f * scale, center = toRadar(-196f, -12f))
          }

          // All 10 Houses (2F & Rooftop houses highlighted in PalmMint + ElectricCyan stroke!)
          for (h in houses) {
            val tl = toRadar(h.centerX - h.width * 0.5f, h.centerZ - h.depth * 0.5f)
            val houseSz = Size(h.width * scale, h.depth * scale)
            val multiFloor = h.hasRooftop || h.floors >= 2
            drawRect(
              color = if (multiFloor) PalmMint else GoldenHour,
              topLeft = tl,
              size = houseSz,
            )
            if (multiFloor) {
              drawRect(
                color = ElectricCyan,
                topLeft = tl,
                size = houseSz,
                style = Stroke(width = 1.4f),
              )
            }
          }

          // Legacy scattered GLB houses (skip ones already upgraded to modular house icons below)
          val modIds = hud.modularHousesMapPos.mapTo(HashSet(hud.modularHousesMapPos.size)) { it.id }
          for (b in glbBuildings) {
            if (!b.id.startsWith("glb_house_") || b.id in modIds) continue
            val half = b.targetMaxHorizontalMeters * 0.42f
            val tl = toRadar(b.x - half, b.z - half)
            val side = (half * 2f * scale).coerceAtLeast(3.5f)
            val fill = if (b.assetPath.startsWith("pack15_")) GoldenHour else ElectricCyan
            drawRect(color = fill.copy(alpha = 0.88f), topLeft = tl, size = Size(side, side))
            drawRect(color = ViceVoid, topLeft = tl, size = Size(side, side), style = Stroke(width = 1.0f))
          }

          // Modular Houses (houses.js): crisp pitched-roof house icon
          for (mh in hud.modularHousesMapPos) {
            val pos = toRadar(mh.x, mh.z)
            val iconHalf = 3.8f
            val baseColor = if (mh.floors >= 2) Color(0xFFFFB74D) else Color(0xFF90CAF9)
            // Small house body
            drawRect(
              color = baseColor,
              topLeft = Offset(pos.x - iconHalf, pos.y - iconHalf * 0.35f),
              size = Size(iconHalf * 2f, iconHalf * 1.45f),
            )
            // Pitched roof triangle
            val roof =
              Path().apply {
                moveTo(pos.x - iconHalf - 1.2f, pos.y - iconHalf * 0.35f)
                lineTo(pos.x, pos.y - iconHalf * 1.45f)
                lineTo(pos.x + iconHalf + 1.2f, pos.y - iconHalf * 0.35f)
                close()
              }
            drawPath(path = roof, color = baseColor)
            drawPath(path = roof, color = ViceVoid, style = Stroke(width = 1.0f))
            drawRect(
              color = ViceVoid,
              topLeft = Offset(pos.x - iconHalf, pos.y - iconHalf * 0.35f),
              size = Size(iconHalf * 2f, iconHalf * 1.45f),
              style = Stroke(width = 0.9f),
            )
          }

          // Vice Arms Gun Shop Beacon on Radar (only on maps that include the Gun Shop)
          if (hud.gunShopMapPos.first in -1000f..1000f && hud.gunShopMapPos.second in -1000f..1000f) {
            val gunShopPos = toRadar(hud.gunShopMapPos.first, hud.gunShopMapPos.second)
            drawCircle(color = ViceVoid, radius = 8.5f, center = gunShopPos)
            drawCircle(color = SunsetCoral, radius = 6.5f, center = gunShopPos)
            drawCircle(color = GoldenHour, radius = 3.0f, center = gunShopPos)
          }

          // Pedestrians on Radar (orange highlight when panicking/fleeing)
          for ((px, pz, panicking) in hud.pedestriansMapPos) {
            val pos = toRadar(px, pz)
            drawCircle(
              color = if (panicking) SunsetCoral else Color(0xFFD0F0E8).copy(alpha = 0.72f),
              radius = if (panicking) 3.2f else 2.0f,
              center = pos,
            )
          }

          // House & Dropped Loot Markers on Radar (controlled by Item Finder setting)
          if (showLootFinder) {
            for ((lx, lz, category) in hud.lootMapPos) {
              val lPos = toRadar(lx, lz)
              val lColor =
                when (category) {
                  LootCategory.CURRENCY, LootCategory.WEAPON, LootCategory.EVENT_ITEM, LootCategory.AMMO -> GoldenHour
                  LootCategory.MEDICAL -> PalmMint
                  LootCategory.VEST, LootCategory.HELMET, LootCategory.GLOO_WALL, LootCategory.ATTACHMENT -> ElectricCyan
                  LootCategory.GRENADE -> SunsetCoral
                }
              drawCircle(color = lColor.copy(alpha = 0.85f), radius = 1.9f, center = lPos)
            }
          }

          // Active Gloo Walls on Radar
          for ((gx, gz) in hud.glooWallsMapPos) {
            drawCircle(color = ElectricCyan, radius = 2.6f, center = toRadar(gx, gz))
          }

          // Gunshot Alerts on Radar (pulsing red-orange directional wave rings)
          if (showGunshotAlerts) {
            for ((gx, gz) in hud.gunshotAlertsMapPos) {
              val gPos = toRadar(gx, gz)
              drawCircle(color = Color(0xFFFF3B24).copy(alpha = 0.32f), radius = 8.5f, center = gPos)
              drawCircle(
                color = Color(0xFFFF6E2E).copy(alpha = 0.90f),
                radius = 6.2f,
                center = gPos,
                style = Stroke(width = 1.4f),
              )
              drawCircle(color = Color(0xFFFF2A1E), radius = 2.4f, center = gPos)
            }
          }

          // Armed Rival Fighters on Radar in pulsing SunsetCoral
          for ((rx, rz) in hud.rivalsMapPos) {
            val rPos = toRadar(rx, rz)
            drawCircle(color = ViceVoid, radius = 5.2f, center = rPos)
            drawCircle(color = SunsetCoral, radius = 3.4f, center = rPos)
          }

          // Squad Friends on Radar in bright PalmMint
          for ((fx, fz) in hud.friendsMapPos) {
            val pos = toRadar(fx, fz)
            drawCircle(color = ViceVoid, radius = 5.0f, center = pos)
            drawCircle(color = PalmMint, radius = 3.4f, center = pos)
            if (showTeammateNicknames) {
              drawCircle(
                color = Color.White.copy(alpha = 0.88f),
                radius = 5.8f,
                center = pos,
                style = Stroke(width = 0.9f),
              )
            }
          }

          // Vehicles on map
          for ((id, vx, vz) in hud.vehiclesMapPos) {
            val pos = toRadar(vx, vz)
            val color =
              when {
                id.contains("cheetah") || id.contains("turismo") -> NeonPink
                id.contains("banshee") -> ElectricCyan
                else -> GoldenHour.copy(alpha = 0.85f)
              }
            drawCircle(color = ViceVoid, radius = 5.2f, center = pos)
            drawCircle(color = color, radius = 3.4f, center = pos)
          }

          // Boats on map
          for ((id, bx, bz) in hud.boatsMapPos) {
            val pos = toRadar(bx, bz)
            val color = if (id.startsWith("ai_")) Color(0xFF9DF2FF) else Color(0xFF39E5B6)
            drawCircle(color = ViceVoid, radius = 5.6f, center = pos)
            drawCircle(color = color, radius = 3.8f, center = pos)
          }

          // Express Train (only if active) & Patrolling Helicopters on radar
          hud.trainMapPos?.let { (tx, tz) ->
            val tPos = toRadar(tx, tz)
            drawCircle(color = ViceVoid, radius = 6.0f, center = tPos)
            drawCircle(color = SunsetCoral, radius = 4.0f, center = tPos)
          }
          for ((hx, hz) in hud.helicoptersMapPos) {
            val hPos = toRadar(hx, hz)
            drawCircle(color = ViceVoid, radius = 5.5f, center = hPos)
            drawCircle(color = ElectricCyan, radius = 3.5f, center = hPos)
          }

          // Aerial Drop Flight Path & Airplane Silhouette (edge to far edge of map)
          if (hud.dropPhase == DropPhase.AIRPLANE || hud.planeCountdownSec > 0 || hud.planeActiveInSky) {
            val fx = sin(hud.planeYawRad)
            val fz = cos(hud.planeYawRad)
            val hasRoute =
              kotlin.math.hypot(
                hud.planeRouteEndX - hud.planeRouteStartX,
                hud.planeRouteEndZ - hud.planeRouteStartZ,
              ) > 50f
            val pathStart =
              if (hasRoute) toRadar(hud.planeRouteStartX, hud.planeRouteStartZ)
              else toRadar(hud.planeX - fx * 680f, hud.planeZ - fz * 680f)
            val pathEnd =
              if (hasRoute) toRadar(hud.planeRouteEndX, hud.planeRouteEndZ)
              else toRadar(hud.planeX + fx * 680f, hud.planeZ + fz * 680f)
            drawLine(
              color = ElectricCyan.copy(alpha = 0.78f),
              start = pathStart,
              end = pathEnd,
              strokeWidth = 2.0f,
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f)),
            )

            val planePos = toRadar(hud.planeX, hud.planeZ)
            val rx = fz
            val rz = -fx
            val planePath =
              Path().apply {
                moveTo(planePos.x + fx * 11f, planePos.y + fz * 11f)
                lineTo(planePos.x + rx * 9f - fx * 2f, planePos.y + rz * 9f - fz * 2f)
                lineTo(planePos.x - fx * 6f, planePos.y - fz * 6f)
                lineTo(planePos.x - rx * 9f - fx * 2f, planePos.y - rz * 9f - fz * 2f)
                close()
              }
            drawPath(path = planePath, color = GoldenHour)
          }

          // Golden Breadcrumb Trail of Player Movement
          if (hud.playerTrailMapPos.size >= 2) {
            val trailPath =
              Path().apply {
                val first = toRadar(hud.playerTrailMapPos.first().first, hud.playerTrailMapPos.first().second)
                moveTo(first.x, first.y)
                for (i in 1 until hud.playerTrailMapPos.size) {
                  val pt = toRadar(hud.playerTrailMapPos[i].first, hud.playerTrailMapPos[i].second)
                  lineTo(pt.x, pt.y)
                }
              }
            drawPath(
              path = trailPath,
              color = GoldenHour.copy(alpha = 0.72f),
              style = Stroke(width = 1.8f),
            )
          }

          // Active Tap-to-Auto-Sprint Destination Pin & Guide Line
          hud.mapAutoSprintTarget?.let { (tx, tz) ->
            val pCenter = toRadar(hud.playerX, hud.playerZ)
            val tCenter = toRadar(tx, tz)
            drawLine(
              color = GoldenHour.copy(alpha = 0.88f),
              start = pCenter,
              end = tCenter,
              strokeWidth = 1.8f,
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)),
            )
            drawCircle(color = ViceVoid, radius = 5.4f, center = tCenter)
            drawCircle(color = GoldenHour, radius = 3.6f, center = tCenter)
          }

          // Safe Zone Ring
          val szCenter = toRadar(hud.safeZoneCenterX, hud.safeZoneCenterZ)
          val szColor = if (hud.playerInsideSafeZone) ElectricCyan else SunsetCoral
          drawCircle(
            color = szColor.copy(alpha = if (hud.safeZoneRadius < 239f) 0.9f else 0.45f),
            radius = hud.safeZoneRadius * scale,
            center = szCenter,
            style = Stroke(
              width = if (hud.safeZoneRadius < 239f) 2.2f else 1.2f,
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)),
            ),
          )
        }

        // Upright name labels for modular houses inside the radar viewport
        if (hud.modularHousesMapPos.isNotEmpty()) {
          val radRot = Math.toRadians(mapRotationDeg.toDouble())
          val cosR = cos(radRot).toFloat()
          val sinR = sin(radRot).toFloat()
          val labelPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
              textAlign = Paint.Align.CENTER
              textSize = 12.5f
              isFakeBoldText = true
              color = android.graphics.Color.WHITE
            }
          val strokePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
              textAlign = Paint.Align.CENTER
              textSize = 12.5f
              isFakeBoldText = true
              style = Paint.Style.STROKE
              strokeWidth = 2.6f
              color = android.graphics.Color.argb(225, 10, 14, 24)
            }
          val canvas = drawContext.canvas.nativeCanvas
          val placedLabels = ArrayList<Pair<Float, Float>>(4)
          val nearbySorted =
            hud.modularHousesMapPos
              .map { mh ->
                val dxW = mh.x - hud.playerX
                val dzW = mh.z - hud.playerZ
                Triple(dxW * dxW + dzW * dzW, mh, toRadar(mh.x, mh.z))
              }
              .filter { it.first <= 90f * 90f }
              .sortedBy { it.first }
          for ((_, mh, raw) in nearbySorted) {
            if (placedLabels.size >= 4) break
            val dx = raw.x - cx
            val dy = raw.y - cy
            val sx = cx + dx * cosR - dy * sinR
            val sy = cy + dx * sinR + dy * cosR
            if (sx in 20f..(size.width - 20f) && sy in 14f..(size.height - 32f)) {
              val overlaps =
                placedLabels.any { (lx, ly) ->
                  kotlin.math.abs(sx - lx) < 62f && kotlin.math.abs(sy - ly) < 22f
                }
              if (overlaps) continue
              placedLabels.add(sx to sy)
              val shortName = if (mh.name.length > 11) mh.name.take(10) + "…" else mh.name
              canvas.drawText(shortName, sx, sy + 11.5f, strokePaint)
              canvas.drawText(shortName, sx, sy + 11.5f, labelPaint)
            }
          }
        }

        // Live Camera Wide-View / Panorama FOV Cone
        val coneLenPx = 38f
        val halfFovRad = Math.toRadians((hud.cameraMode.baseFovDeg * 0.5).coerceIn(20.0, 46.0)).toFloat()
        val fovCenterDeg =
          if (isRotatingMinimap) {
            0f
          } else {
            180f - camYawDeg
          }
        rotate(degrees = fovCenterDeg, pivot = Offset(cx, cy)) {
          val spreadX = sin(halfFovRad) * coneLenPx
          val forwardY = cos(halfFovRad) * coneLenPx
          val fovCone =
            Path().apply {
              moveTo(cx, cy)
              lineTo(cx - spreadX, cy - forwardY)
              lineTo(cx + spreadX, cy - forwardY)
              close()
            }
          drawPath(path = fovCone, color = ElectricCyan.copy(alpha = 0.22f))
        }

        // Player directional triangle / icon at center
        val playerRelDeg =
          if (isRotatingMinimap) {
            Math.toDegrees((hud.playerYawRad - hud.cameraYawRad).toDouble()).toFloat() + 180f
          } else {
            180f - Math.toDegrees(hud.playerYawRad.toDouble()).toFloat()
          }
        rotate(degrees = playerRelDeg, pivot = Offset(cx, cy)) {
          val arrow =
            Path().apply {
              moveTo(cx, cy - 9.5f)
              lineTo(cx + 7f, cy + 7f)
              lineTo(cx, cy + 3.2f)
              lineTo(cx - 7f, cy + 7f)
              close()
            }
          drawPath(path = arrow, color = Color.White)
        }
      }

      if (!isRotatingMinimap) {
        Text(
          text = "N",
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold),
          color = GoldenHour,
          modifier =
            Modifier.align(Alignment.TopCenter)
              .padding(top = 3.dp)
              .background(ViceVoid.copy(alpha = 0.72f), RoundedCornerShape(3.dp))
              .padding(horizontal = 4.dp, vertical = 0.5.dp),
        )
      }

      val badgeText =
        when (hud.dropPhase) {
          DropPhase.AIRPLANE -> "DROP ${hud.planeCountdownSec}s"
          DropPhase.FREEFALL, DropPhase.PARACHUTE -> "${hud.altitudeMeters}m"
          DropPhase.GROUND -> "MAP"
        }
      Text(
        text = badgeText,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
        color = if (hud.dropPhase == DropPhase.GROUND) ElectricCyan else GoldenHour,
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .padding(6.dp)
            .background(ViceVoid.copy(alpha = 0.78f), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
      )
    }
  }
}

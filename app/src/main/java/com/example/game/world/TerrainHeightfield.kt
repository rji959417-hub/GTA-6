package com.example.game.world

import com.example.game.state.GameMapId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Continuous procedural 3D undulating heightfield sculpted for both playable maps:
 * 1) NEXTERA: North Intellect island + curved moat, West Turbine headland, main organic island.
 * 2) INDIA: Subcontinent silhouette with Kashmir Himalayas, Thar desert, Taj Mahal, India Gate,
 *    Statue of Unity, Gateway of India, Konark, Siliguri bridge to Kaziranga, Meenakshi,
 *    Kanyakumari cape, plus Lakshadweep & Andaman-Nicobar island chains.
 */
object TerrainHeightfield {
  const val WATER_SURFACE_Y: Float = -2.4f
  const val SEA_BED_Y: Float = -8.5f
  const val FACTORY_PLATEAU_HEIGHT_M: Float = 3.05f // ~10 ft raised plateau around both factories
  const val FACTORY_SLOPE_WIDTH_M: Float = 32.0f    // gentle smooth "dalan" slope down to ground

  data class RoadSeg(val x1: Float, val z1: Float, val x2: Float, val z2: Float, val halfWidth: Float = 4.6f) {
    val minX: Float = min(x1, x2)
    val maxX: Float = max(x1, x2)
    val minZ: Float = min(z1, z2)
    val maxZ: Float = max(z1, z2)
  }

  data class FlatHousePad(
    val cx: Float,
    val cz: Float,
    val halfW: Float,
    val halfD: Float,
    val elevationY: Float,
  )

  @Volatile var activeMap: GameMapId = GameMapId.NEXTERA
  @Volatile private var nexteraModularHousePads: List<FlatHousePad> = emptyList()
  @Volatile private var indiaModularHousePads: List<FlatHousePad> = emptyList()

  fun setModularHousePads(mapId: GameMapId, pads: List<FlatHousePad>) {
    when (mapId) {
      GameMapId.NEXTERA -> nexteraModularHousePads = pads.toList()
      GameMapId.INDIA -> indiaModularHousePads = pads.toList()
    }
  }

  private fun applyModularHousePads(currentY: Float, x: Float, z: Float, pads: List<FlatHousePad>): Float {
    var elev = currentY
    for (pad in pads) {
      val d = sdBox(x, z, pad.cx, pad.cz, pad.halfW, pad.halfD)
      if (d <= 0f) {
        return pad.elevationY
      }
      if (d < 6.5f) {
        val blend = 1f - smoothstep(0f, 6.5f, d)
        elev += (pad.elevationY - elev) * blend
      }
    }
    return elev
  }

  val nexteraRoadSegments: List<RoadSeg> =
    listOf(
      // Outer West Coast: Museum -> Turbine Red Bridge -> Grav Labs -> South Coast
      RoadSeg(-178f, -80f, -170f, -38f, 4.6f),
      RoadSeg(-170f, -38f, -170f, 46f, 4.8f), // Turbine Red Bridge Corridor
      RoadSeg(-170f, 46f, -158f, 118f, 4.6f),
      RoadSeg(-158f, 118f, -156f, 166f, 4.8f),
      RoadSeg(-156f, 166f, -124f, 198f, 4.6f),
      RoadSeg(-124f, 198f, -66f, 198f, 4.6f),
      RoadSeg(-66f, 198f, 24f, 204f, 4.6f),
      RoadSeg(24f, 204f, 112f, 194f, 4.6f),
      RoadSeg(112f, 194f, 164f, 152f, 4.6f),
      // East Coast Loop: Mud Site -> Rust Town -> Mortar Ruins -> Twin Bridge
      RoadSeg(164f, 152f, 194f, 92f, 4.6f),
      RoadSeg(194f, 92f, 178f, 20f, 4.6f),
      RoadSeg(178f, 20f, 152f, -66f, 4.6f),
      RoadSeg(152f, -66f, 118f, -148f, 4.6f),
      // North Corridor: Twin Bridge -> Intellect East Bridge / North Hub -> Museum
      RoadSeg(118f, -148f, 66f, -148f, 4.6f),
      RoadSeg(66f, -148f, 14f, -122f, 4.6f),
      RoadSeg(14f, -122f, -16f, -84f, 4.6f),
      RoadSeg(-16f, -84f, -96f, -92f, 4.6f),
      RoadSeg(-96f, -92f, -178f, -80f, 4.6f),
      // Intellect Center 3 Moat Bridges + Inner Ring
      RoadSeg(-16f, -84f, -16f, -142f, 4.8f), // South Center Intellect Bridge
      RoadSeg(-96f, -92f, -58f, -142f, 4.6f), // SW Intellect Bridge
      RoadSeg(66f, -148f, 24f, -162f, 4.6f), // East Intellect Bridge
      // Interior Cross-Highways: Farmtopia, Zipway, Plazaria, Deca Square, Rust Town
      RoadSeg(-16f, -84f, -44f, -16f, 4.5f),
      RoadSeg(-44f, -16f, -44f, 52f, 4.5f),
      RoadSeg(-44f, 52f, -66f, 142f, 4.5f),
      RoadSeg(-66f, 142f, 24f, 172f, 4.5f),
      RoadSeg(-148f, 142f, -66f, 142f, 4.5f),
      RoadSeg(-142f, -64f, -118f, 16f, 4.4f),
      RoadSeg(-118f, 16f, -118f, 96f, 4.4f),
      RoadSeg(-118f, 96f, -66f, 142f, 4.4f),
      // Central E-W Highway: Farmtopia -> Zipway -> Rust Town -> Mortar Ruins
      RoadSeg(-44f, 16f, 58f, 22f, 4.5f),
      RoadSeg(58f, 22f, 152f, 22f, 4.5f),
      RoadSeg(58f, 22f, 128f, -72f, 4.4f),
      RoadSeg(128f, -72f, 152f, -66f, 4.4f),
      RoadSeg(24f, 172f, 112f, 128f, 4.4f),
      RoadSeg(112f, 128f, 164f, 152f, 4.4f),
      RoadSeg(112f, 128f, 118f, 22f, 4.4f),
      // Police Station Avenue connecting Central Highway (-12, 19) to Precinct Forecourt (-12, 34)
      RoadSeg(-12f, 18.5f, -12f, 34f, 4.8f),
      // 38..45: Metro City Area Connected Grid & Access Highways (cx = 68f, cz = 90f)
      RoadSeg(34f, 90f, 102f, 90f, 4.6f),     // City Area E-W Avenue
      RoadSeg(68f, 56f, 68f, 124f, 4.6f),     // City Area N-S Avenue
      RoadSeg(68f, 56f, 58f, 22f, 4.5f),      // North Connector -> Zipway / Central E-W Highway
      RoadSeg(102f, 90f, 115f, 80f, 4.5f),    // East Connector -> East Coast Highway
      RoadSeg(68f, 124f, 72f, 148f, 4.5f),    // South Connector -> Deca / Mud Highway
      RoadSeg(34f, 90f, -12f, 44f, 4.5f),     // West Connector -> Police HQ / Central Hub
      // 44..46: Industrial Factory District (Sewing Factory + Abandoned Factory, center ~128.5, -18)
      RoadSeg(102f, -2f, 168f, -2f, 4.5f),    // East-West Factory Service Boulevard
      RoadSeg(130f, 22f, 130f, -2f, 4.5f),    // South Connector -> Central E-W Highway
      RoadSeg(88f, -18f, 102f, -2f, 4.5f),    // West Connector -> Zipway / Mortar Highway
      // 47..58: Expanded 4-Sided Nextera Outer Perimeter & Cross Highways (North, South, East, West)
      RoadSeg(-178f, -80f, -268f, -124f, 4.6f), // Museum -> West Highlands
      RoadSeg(-268f, -124f, -282f, -268f, 4.6f), // West Highlands -> NW Corner
      RoadSeg(-282f, -268f, -148f, -318f, 4.6f), // NW Corner -> North-West Ridge
      RoadSeg(-148f, -318f, 18f, -326f, 4.6f),   // North Ridge Highway
      RoadSeg(18f, -326f, 168f, -314f, 4.6f),    // North Ridge -> NE Corridor
      RoadSeg(168f, -314f, 268f, -268f, 4.6f),   // NE Corridor -> NE Corner
      RoadSeg(268f, -268f, 294f, -138f, 4.6f),   // NE Corner -> East Plains North
      RoadSeg(294f, -138f, 296f, 24f, 4.6f),     // East Outer Highway
      RoadSeg(296f, 24f, 294f, 186f, 4.6f),      // East Outer Highway South
      RoadSeg(294f, 186f, 268f, 276f, 4.6f),     // East South -> SE Corner
      RoadSeg(268f, 276f, 148f, 314f, 4.6f),     // SE Corner -> South-East Coast
      RoadSeg(148f, 314f, -22f, 322f, 4.6f),     // South Outer Highway
      RoadSeg(-22f, 322f, -168f, 308f, 4.6f),    // South-West Highway
      RoadSeg(-168f, 308f, -268f, 268f, 4.6f),   // South-West -> SW Corner
      RoadSeg(-268f, 268f, -258f, 168f, 4.6f),   // SW Corner -> West South-Side
      RoadSeg(-258f, 168f, -158f, 166f, 4.6f),   // West South-Side -> Grav Labs
      RoadSeg(178f, 20f, 296f, 24f, 4.6f),       // Rust Town -> East Outer Highway
      RoadSeg(118f, -148f, 168f, -314f, 4.5f),   // Twin Bridge -> NE Ridge Connector
      RoadSeg(24f, 204f, -22f, 322f, 4.5f),      // Deca Square -> South Outer Highway
      RoadSeg(-18f, -236f, 18f, -326f, 4.5f),    // Intellect North -> Far North Highway
      // 67..79: Second Outer Plain Ring (±432m) & Cardinal Connecting Spurs (All 4 Sides)
      RoadSeg(-432f, -432f, 0f, -432f, 4.8f),    // Outer North-West Highway
      RoadSeg(0f, -432f, 432f, -432f, 4.8f),     // Outer North-East Highway
      RoadSeg(432f, -432f, 432f, 0f, 4.8f),      // Outer East-North Highway
      RoadSeg(432f, 0f, 432f, 432f, 4.8f),       // Outer East-South Highway
      RoadSeg(432f, 432f, 0f, 432f, 4.8f),       // Outer South-East Highway
      RoadSeg(0f, 432f, -432f, 432f, 4.8f),      // Outer South-West Highway
      RoadSeg(-432f, 432f, -432f, 0f, 4.8f),     // Outer West-South Highway
      RoadSeg(-432f, 0f, -432f, -432f, 4.8f),    // Outer West-North Highway
      RoadSeg(18f, -326f, 0f, -432f, 4.6f),      // North Radial Connector
      RoadSeg(-22f, 322f, 0f, 432f, 4.6f),       // South Radial Connector
      RoadSeg(296f, 24f, 432f, 0f, 4.6f),        // East Radial Connector
      RoadSeg(-268f, -124f, -432f, -124f, 4.6f), // West North Radial Connector
      RoadSeg(-258f, 168f, -432f, 168f, 4.6f),   // West South Radial Connector
    )

  val indiaRoadSegments: List<RoadSeg> =
    listOf(
      // 0..2: North Crown — Kashmir Valley -> Jaisalmer Fort & Taj Mahal
      RoadSeg(-58f, -162f, -94f, -138f, 4.3f),
      RoadSeg(-94f, -138f, -118f, -112f, 4.4f),
      RoadSeg(-58f, -162f, -48f, -118f, 4.4f),
      // 3..4: Thar -> Taj Mahal
      RoadSeg(-118f, -112f, -84f, -108f, 4.4f),
      RoadSeg(-84f, -108f, -48f, -118f, 4.4f),
      // 5..8: Taj Mahal -> India Gate -> Konark Sun Temple (Grand Trunk East)
      RoadSeg(-48f, -118f, -12f, -96f, 4.5f),
      RoadSeg(-12f, -96f, 18f, -88f, 4.6f),
      RoadSeg(18f, -88f, 44f, -62f, 4.5f),
      RoadSeg(44f, -62f, 58f, -34f, 4.5f),
      // 9..12: Western Corridor — Jaisalmer -> Statue of Unity -> Gateway of India
      RoadSeg(-118f, -112f, -132f, -74f, 4.5f),
      RoadSeg(-132f, -74f, -146f, -42f, 4.5f),
      RoadSeg(-146f, -42f, -126f, -10f, 4.5f),
      RoadSeg(-126f, -10f, -116f, 10f, 4.6f),
      // 13..19: Central Bharat Hub (-18, -16) & Lobby / Gun Shop / Police HQ / Market Spurs
      RoadSeg(-48f, -118f, -36f, -64f, 4.4f),
      RoadSeg(-36f, -64f, -18f, -16f, 4.5f),
      RoadSeg(18f, -88f, 4f, -50f, 4.4f),
      RoadSeg(4f, -50f, -18f, -16f, 4.4f),
      RoadSeg(-146f, -42f, -86f, -26f, 4.4f),
      RoadSeg(-86f, -26f, -18f, -16f, 4.5f),
      RoadSeg(-116f, 10f, -66f, 4f, 4.5f),
      RoadSeg(-66f, 4f, -18f, -16f, 4.5f),
      RoadSeg(-18f, -16f, -18f, 18f, 4.6f),
      RoadSeg(-18f, -16f, -48f, -22f, 4.3f), // Gun Shop Spur
      RoadSeg(-18f, 18f, -48f, 30f, 4.3f),   // Bharat Produce Market Spur
      RoadSeg(-18f, 18f, -12f, 34f, 4.6f),   // Police HQ Avenue
      RoadSeg(58f, -34f, 24f, -14f, 4.5f),
      RoadSeg(24f, -14f, -18f, -16f, 4.5f),
      // 27..33: South Deccan & Coastal Loop -> Meenakshi Temple -> Kanyakumari Cape
      RoadSeg(58f, -34f, 34f, 20f, 4.4f),
      RoadSeg(34f, 20f, -6f, 68f, 4.4f),
      RoadSeg(-6f, 68f, -44f, 128f, 4.5f),
      RoadSeg(-116f, 10f, -96f, 58f, 4.4f),
      RoadSeg(-96f, 58f, -74f, 100f, 4.4f),
      RoadSeg(-74f, 100f, -44f, 128f, 4.5f),
      RoadSeg(-18f, 18f, -20f, 72f, 4.4f),
      RoadSeg(-20f, 72f, -44f, 128f, 4.4f),
      RoadSeg(-44f, 128f, -54f, 196f, 4.4f),
      // 36..40: Siliguri East-West Highway Bridge -> Kaziranga National Park (Assam)
      RoadSeg(18f, -88f, 52f, -72f, 4.4f),
      RoadSeg(52f, -72f, 76f, -62f, 4.5f),
      RoadSeg(76f, -62f, 122f, -62f, 4.8f), // Siliguri Bridge (segIdx == 38)
      RoadSeg(122f, -62f, 160f, -74f, 4.5f),
      RoadSeg(160f, -74f, 194f, -84f, 4.3f),
      RoadSeg(160f, -74f, 168f, -40f, 4.2f),
      // 42..47: Metro City Area Connected Grid & Access Highways (cx = 82f, cz = 44f)
      RoadSeg(48f, 44f, 116f, 44f, 4.6f),     // City Area E-W Boulevard
      RoadSeg(82f, 10f, 82f, 78f, 4.6f),      // City Area N-S Boulevard
      RoadSeg(82f, 10f, 58f, -34f, 4.5f),     // North Connector -> Konark Sun Temple
      RoadSeg(48f, 44f, 34f, 20f, 4.5f),      // West Connector -> Deccan Highway
      RoadSeg(82f, 78f, -6f, 68f, 4.5f),      // South-West Connector -> South Coastal Highway
      // 47..48: Industrial Factory District (Sewing Factory + Abandoned Factory, z ~ 108, road z = 122)
      RoadSeg(82f, 78f, 82f, 122f, 4.5f),     // North-South Connector from Metro City Boulevard
      RoadSeg(52f, 122f, 122f, 122f, 4.5f),   // East-West Factory Service Boulevard
      // 49..50: West Low Poly City (-490, 0) & East 15 Building Town (+390, 0) Causeway Highways
      RoadSeg(-280f, -42f, -146f, -42f, 4.8f), // Gujarat / Unity -> Low Poly City East Edge
      RoadSeg(116f, 44f, 292f, 44f, 4.8f),     // Metro City East -> 15 Building Town West Edge
    )

  val roadSegments: List<RoadSeg>
    get() =
      when (activeMap) {
        GameMapId.INDIA -> indiaRoadSegments
        GameMapId.NEXTERA -> nexteraRoadSegments
      }

  private fun hash2(ix: Int, iz: Int): Float {
    var n = ix * 374761393 + iz * 668265263
    n = (n xor (n ushr 13)) * 1274126177
    val v = (n xor (n ushr 16)) and 0x7fffffff
    return v.toFloat() / 2147483647f
  }

  private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val span = edge1 - edge0
    if (abs(span) < 1e-5f) return if (x >= edge1) 1f else 0f
    val t = ((x - edge0) / span).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
  }

  private fun valueNoise(x: Float, z: Float): Float {
    val ix = floor(x).toInt()
    val iz = floor(z).toInt()
    val fx = x - ix
    val fz = z - iz
    val ux = fx * fx * (3f - 2f * fx)
    val uz = fz * fz * (3f - 2f * fz)
    val a = hash2(ix, iz)
    val b = hash2(ix + 1, iz)
    val c = hash2(ix, iz + 1)
    val d = hash2(ix + 1, iz + 1)
    val ab = a + (b - a) * ux
    val cd = c + (d - c) * ux
    return ab + (cd - ab) * uz
  }

  private fun fbm(x: Float, z: Float): Float {
    var sum = 0f
    var amp = 0.55f
    var freq = 1f
    for (i in 0 until 3) {
      sum += valueNoise(x * freq, z * freq) * amp
      freq *= 2.07f
      amp *= 0.48f
    }
    return sum
  }

  private fun ridged(x: Float, z: Float): Float {
    val n1 = abs(valueNoise(x, z) * 2f - 1f)
    val n2 = abs(valueNoise(x * 2.13f + 17.3f, z * 2.13f - 9.1f) * 2f - 1f)
    val r1 = 1f - n1
    val r2 = 1f - n2
    return r1 * r1 * 0.68f + r2 * r2 * 0.32f
  }

  private fun sdBox(px: Float, pz: Float, cx: Float, cz: Float, hx: Float, hz: Float): Float {
    val dx = abs(px - cx) - hx
    val dz = abs(pz - cz) - hz
    val ox = max(dx, 0f)
    val oz = max(dz, 0f)
    return hypot(ox, oz) + min(max(dx, dz), 0f)
  }

  private fun sdRoundBox(
    px: Float,
    pz: Float,
    cx: Float,
    cz: Float,
    hx: Float,
    hz: Float,
    radius: Float,
  ): Float = sdBox(px, pz, cx, cz, hx - radius, hz - radius) - radius

  private fun sdEllipse(px: Float, pz: Float, cx: Float, cz: Float, rx: Float, rz: Float): Float {
    val nx = (px - cx) / rx
    val nz = (pz - cz) / rz
    val k = hypot(nx, nz)
    return (k - 1f) * min(rx, rz)
  }

  private fun distToSegment(px: Float, pz: Float, x1: Float, z1: Float, x2: Float, z2: Float): Float {
    val dx = x2 - x1
    val dz = z2 - z1
    val lenSq = dx * dx + dz * dz
    if (lenSq < 1e-4f) return hypot(px - x1, pz - z1)
    val t = (((px - x1) * dx + (pz - z1) * dz) / lenSq).coerceIn(0f, 1f)
    return hypot(px - (x1 + t * dx), pz - (z1 + t * dz))
  }

  fun signedCoastDistance(x: Float, z: Float, mapId: GameMapId = activeMap): Float =
    when (mapId) {
      GameMapId.INDIA -> signedCoastDistanceIndia(x, z)
      GameMapId.NEXTERA -> signedCoastDistanceNextera(x, z)
    }

  private fun signedCoastDistanceNextera(x: Float, z: Float): Float {
    val warp = (valueNoise(x * 0.018f + 2.3f, z * 0.018f - 1.7f) - 0.5f) * 28.0f +
      (valueNoise(x * 0.045f - 1.1f, z * 0.045f + 3.4f) - 0.5f) * 11.0f
    val theta = atan2(z, x)
    val lobeWave =
      sin(theta * 3f + 0.6f) * 22f +
        cos(theta * 4f - 0.9f) * 16f +
        sin(theta * 7f + 1.4f) * 9f

    // Sweeping organic rounded island (encloses all roads & 57 GLB houses comfortably with curved bays/headlands)
    var mainland = sdRoundBox(x, z, 0f, 0f, 560f, 560f, 165f) - lobeWave

    // Keep only compact scenic landmark water right under the Turbine Red Bridge & Marina Pier dock
    val dTurbineCove = sdEllipse(x, z, -162f, 6f, 26f, 38f)
    mainland = max(mainland, -dTurbineCove)

    val dMarinaSlip = sdEllipse(x, z, -198f, 100f, 22f, 14f)
    mainland = max(mainland, -dMarinaSlip)

    // Keep tight curved Intellect Center moat right beneath the 3 moat bridges
    val rIntellect = hypot(x + 18f, z + 182f)
    val inSouthMoatArc = z > -186f && x in -112f..74f
    if (inSouthMoatArc) {
      val dMoat = abs(rIntellect - 84f) - 10.5f
      mainland = max(mainland, -dMoat)
    }

    return mainland + warp
  }

  private fun signedCoastDistanceIndia(x: Float, z: Float): Float {
    val warp = (valueNoise(x * 0.042f + 4.1f, z * 0.042f - 3.3f) - 0.5f) * 8.5f

    // 1. North India: Jammu & Kashmir Crown + Himachal/Punjab + Gangetic Plains
    val dKashmir = sdEllipse(x, z, -58f, -192f, 42f, 42f)
    val dNorthPlains = sdEllipse(x, z, -64f, -148f, 54f, 44f)
    val dThar = sdEllipse(x, z, -120f, -110f, 52f, 44f)
    val dGangetic = sdRoundBox(x, z, -20f, -88f, 70f, 42f, 22f)
    // 2. Gujarat Peninsula (Saurashtra & Kutch jutting west) + Central Deccan
    val dGujaratOuter = sdEllipse(x, z, -172f, -34f, 42f, 34f)
    val dGujaratInner = sdEllipse(x, z, -138f, -46f, 42f, 44f)
    val dDeccan = sdRoundBox(x, z, -44f, 0f, 74f, 64f, 26f)
    // 3. East Bengal / Odisha Coast (Konark) & Siliguri Western Head
    val dEastCoast = sdEllipse(x, z, 44f, -44f, 44f, 48f)
    val dSiliguriWest = sdEllipse(x, z, 68f, -64f, 18f, 15f)
    // 3b. East Bay Metro City Peninsula (supports connected 3D City Area at cx=82, cz=44)
    val dMetroCity = sdRoundBox(x, z, 82f, 44f, 43f, 40f, 14f)
    // 3c. East Bay Industrial Factory Peninsula (2x Sewing Factory + 2x Abandoned Factory at cx=92, cz=112)
    val dFactoryDistrict = sdRoundBox(x, z, 92f, 112f, 64f, 48f, 16f)
    // 4. South Indian Taper -> Meenakshi Temple -> Kanyakumari Cape
    val dSouthUpper = sdEllipse(x, z, -54f, 92f, 54f, 66f)
    val dSouthLower = sdEllipse(x, z, -54f, 166f, 32f, 48f)
    val dCape = sdEllipse(x, z, -54f, 204f, 16f, 22f)
    // Mumbai Harbor Approach
    val dMumbaiApproach = sdBox(x, z, -114f, 10f, 10f, 9f)

    val mainland =
      min(
        min(min(dKashmir, dNorthPlains), min(dThar, dGangetic)),
        min(
          min(min(dGujaratOuter, dGujaratInner), min(dDeccan, min(dEastCoast, min(dMetroCity, dFactoryDistrict)))),
          min(min(dSiliguriWest, dSouthUpper), min(min(dSouthLower, dCape), dMumbaiApproach)),
        ),
      )

    // 5. Northeast Assam / Kaziranga National Park (across Siliguri Bridge)
    val dAssamBridgeHead = sdEllipse(x, z, 128f, -64f, 18f, 16f)
    val dAssamMain = sdEllipse(x, z, 174f, -74f, 52f, 42f)
    val dAssamSouth = sdEllipse(x, z, 166f, -34f, 24f, 32f)
    val dAssamEast = sdEllipse(x, z, 208f, -92f, 26f, 24f)
    val northeast = min(min(dAssamBridgeHead, dAssamMain), min(dAssamSouth, dAssamEast))

    // 6. Lakshadweep Islands (SW Arabian Sea)
    val dLak1 = sdEllipse(x, z, -172f, 124f, 15f, 14f)
    val dLak2 = sdEllipse(x, z, -156f, 142f, 13f, 12f)
    val dLak3 = sdEllipse(x, z, -184f, 142f, 11f, 10f)
    val lakshadweep = min(dLak1, min(dLak2, dLak3))

    // 7. Andaman & Nicobar Islands (SE Bay of Bengal)
    val dAnd1 = sdEllipse(x, z, 176f, 112f, 14f, 13f)
    val dAnd2 = sdEllipse(x, z, 164f, 136f, 12f, 11f)
    val dAnd3 = sdEllipse(x, z, 186f, 152f, 13f, 13f)
    val dAnd4 = sdEllipse(x, z, 172f, 176f, 13f, 12f)
    val dAnd5 = sdEllipse(x, z, 192f, 196f, 12f, 11f)
    val andaman = min(min(dAnd1, dAnd2), min(dAnd3, min(dAnd4, dAnd5)))

    // 8. Separate flat peninsulas + highway causeways for 2x Low Poly City (West) & 2x 15 Building Town (East)
    val dLowPolyCityWest = sdRoundBox(x, z, -490f, 0f, 224f, 222f, 22f)
    val dLowPolyCauseway = sdRoundBox(x, z, -238f, -42f, 46f, 11f, 5f)
    val dFifteenTownEast = sdRoundBox(x, z, 390f, 0f, 112f, 126f, 18f)
    val dFifteenCauseway = sdRoundBox(x, z, 206f, 44f, 92f, 11f, 5f)
    val dGlbCities = min(min(dLowPolyCityWest, dLowPolyCauseway), min(dFifteenTownEast, dFifteenCauseway))

    val landDist = min(min(mainland, northeast), min(min(lakshadweep, andaman), dGlbCities))
    return landDist + warp
  }

  // Flat foundation pads for all 57 individual file-based GLB houses spread across expanded Nextera
  // (Center, filled inner gap ring, all 4 expanded plains, inner corners & far outer corners)
  val nexteraGlbHousePads =
    arrayOf(
      // Center (bich me)
      floatArrayOf(-88f, -54f, 15f, 14f),
      floatArrayOf(-82f, 68f, 14f, 14f),
      floatArrayOf(-56f, 88f, 14f, 14f),
      floatArrayOf(18f, -46f, 15f, 14f),
      floatArrayOf(56f, -64f, 19f, 19f),
      // North side & North edge
      floatArrayOf(-108f, -296f, 19f, 16f),
      floatArrayOf(-52f, -312f, 15f, 15f),
      floatArrayOf(44f, -342f, 16f, 15f),
      floatArrayOf(108f, -328f, 20f, 20f),
      // South side & South edge
      floatArrayOf(-102f, 286f, 19f, 16f),
      floatArrayOf(-42f, 304f, 15f, 15f),
      floatArrayOf(56f, 336f, 19f, 16f),
      floatArrayOf(118f, 318f, 20f, 20f),
      // West side & West edge
      floatArrayOf(-292f, -158f, 16f, 16f),
      floatArrayOf(-318f, -94f, 17f, 16f),
      floatArrayOf(-286f, 194f, 16f, 16f),
      floatArrayOf(-334f, 256f, 21f, 21f),
      // East side & East edge
      floatArrayOf(276f, -108f, 20f, 18f),
      floatArrayOf(328f, -44f, 16f, 16f),
      floatArrayOf(282f, 98f, 21f, 21f),
      floatArrayOf(342f, 154f, 19f, 19f),
      // 4 Inner Corners
      floatArrayOf(-312f, -304f, 22f, 22f),
      floatArrayOf(296f, -302f, 22f, 22f),
      floatArrayOf(-294f, 318f, 22f, 22f),
      floatArrayOf(298f, 306f, 20f, 20f),
      // 8 Filled Inner Water-Gap Ring Pads
      floatArrayOf(-148f, -238f, 17f, 17f),
      floatArrayOf(68f, -242f, 17f, 17f),
      floatArrayOf(-112f, 246f, 17f, 17f),
      floatArrayOf(92f, 248f, 19f, 19f),
      floatArrayOf(-246f, -68f, 16f, 16f),
      floatArrayOf(-246f, 118f, 16f, 16f),
      floatArrayOf(242f, -44f, 16f, 16f),
      floatArrayOf(242f, 66f, 16f, 16f),
      // 6 Outer North Plain Pads
      floatArrayOf(-256f, -392f, 21f, 21f),
      floatArrayOf(-152f, -474f, 17f, 17f),
      floatArrayOf(-48f, -392f, 16f, 16f),
      floatArrayOf(56f, -476f, 21f, 21f),
      floatArrayOf(172f, -394f, 18f, 18f),
      floatArrayOf(268f, -472f, 17f, 17f),
      // 6 Outer South Plain Pads
      floatArrayOf(-252f, 472f, 17f, 17f),
      floatArrayOf(-138f, 392f, 21f, 21f),
      floatArrayOf(-38f, 474f, 18f, 18f),
      floatArrayOf(72f, 394f, 16f, 16f),
      floatArrayOf(176f, 474f, 21f, 21f),
      floatArrayOf(272f, 392f, 17f, 17f),
      // 4 Outer West Plain Pads
      floatArrayOf(-388f, -204f, 17f, 17f),
      floatArrayOf(-476f, -68f, 21f, 21f),
      floatArrayOf(-388f, 52f, 18f, 18f),
      floatArrayOf(-476f, 224f, 21f, 21f),
      // 4 Outer East Plain Pads
      floatArrayOf(474f, -212f, 21f, 21f),
      floatArrayOf(388f, -64f, 18f, 18f),
      floatArrayOf(476f, 76f, 21f, 21f),
      floatArrayOf(388f, 218f, 18f, 18f),
      // 4 Far Outer Corner Pads
      floatArrayOf(-472f, -388f, 22f, 22f),
      floatArrayOf(472f, -386f, 19f, 19f),
      floatArrayOf(-470f, 388f, 19f, 19f),
      floatArrayOf(472f, 392f, 22f, 22f),
    )

  private val indiaLandmarkPads =
    arrayOf(
      floatArrayOf(-58f, -170f, 10f, 10f),  // Kashmir Shrine
      floatArrayOf(-118f, -112f, 18f, 14f), // Jaisalmer Fort
      floatArrayOf(-48f, -118f, 16f, 16f),  // Taj Mahal
      floatArrayOf(18f, -88f, 14f, 14f),    // India Gate
      floatArrayOf(-146f, -42f, 12f, 12f),  // Statue of Unity
      floatArrayOf(-108f, 10f, 12f, 11f),   // Gateway of India
      floatArrayOf(58f, -34f, 14f, 14f),    // Konark Sun Temple
      floatArrayOf(188f, -84f, 14f, 12f),   // Kaziranga Elephant Clearing
      floatArrayOf(-44f, 128f, 14f, 14f),   // Meenakshi Temple
      floatArrayOf(-54f, 198f, 11f, 11f),   // Kanyakumari Lighthouse
    )

  private val indiaHouseLots =
    arrayOf(
      floatArrayOf(-76f, -158f, 11f, 10f),  // Kashmir Alpine Chalet
      floatArrayOf(-138f, -92f, 11f, 10f),  // Jaisalmer Haveli
      floatArrayOf(-72f, -96f, 11f, 10f),   // Agra Marble Courtyard
      floatArrayOf(-6f, -64f, 12f, 10f),    // Delhi Central Manor
      floatArrayOf(-168f, -24f, 11f, 10f),  // Gujarat River Villa
      floatArrayOf(-56f, -2f, 12f, 10f),    // Deccan Heritage House
      floatArrayOf(36f, -14f, 11f, 10f),    // Odisha Coastal Villa
      floatArrayOf(166f, -72f, 11f, 10f),   // Kaziranga Ranger Lodge
      floatArrayOf(-68f, 106f, 11f, 10f),   // Madurai Courtyard Home
      floatArrayOf(-68f, 178f, 11f, 10f),   // Kanyakumari Cape House
    )

  fun distanceToFlatInfrastructure(x: Float, z: Float, mapId: GameMapId = activeMap): Float =
    when (mapId) {
      GameMapId.INDIA -> distanceToFlatIndiaInfrastructure(x, z)
      GameMapId.NEXTERA -> distanceToFlatNexteraInfrastructure(x, z)
    }

  private fun distanceToFlatNexteraInfrastructure(x: Float, z: Float): Float {
    var d = sdBox(x, z, -46f, -14f, 8.5f, 8.5f)
    d = min(d, sdBox(x, z, -50f, 24f, 12f, 10f))
    d = min(d, sdBox(x, z, -56f, 8f, 10f, 10f))
    d = min(d, sdBox(x, z, -72f, 6f, 14f, 14f)) // Farmtopia Barn & Silo flat pad
    d = min(d, sdBox(x, z, -12f, 44f, 20f, 16f))
    d = min(d, sdBox(x, z, -198f, 66f, 6f, 12f))
    // Metro City Area flat plateau (cx = 68, cz = 90)
    d = min(d, sdBox(x, z, 68f, 90f, 36f, 36f))
    // Industrial Factory District flat plateau (2x Sewing + 2x Abandoned Factory — preserved intact)
    d = min(d, sdBox(x, z, 136f, -24f, 58f, 26f))

    // Flat pads under every scattered file-based GLB house across Center, Sides & Corners
    for (lot in nexteraGlbHousePads) {
      if (abs(x - lot[0]) - lot[2] >= d || abs(z - lot[1]) - lot[3] >= d) continue
      d = min(d, sdBox(x, z, lot[0], lot[1], lot[2], lot[3]))
    }

    for (seg in nexteraRoadSegments) {
      val bound = d + seg.halfWidth
      if (x < seg.minX - bound || x > seg.maxX + bound || z < seg.minZ - bound || z > seg.maxZ + bound) {
        continue
      }
      d = min(d, distToSegment(x, z, seg.x1, seg.z1, seg.x2, seg.z2) - seg.halfWidth)
    }

    return d
  }

  private fun distanceToFlatIndiaInfrastructure(x: Float, z: Float): Float {
    // Lobby Stage & Central Bharat Plaza (-2, 8), Gun Shop (-48, -22), Market (-48, 30), Police Station (-12, 42)
    var d = sdBox(x, z, -6f, 8f, 16f, 14f)
    d = min(d, sdBox(x, z, -48f, -22f, 9f, 9f))
    d = min(d, sdBox(x, z, -48f, 30f, 12f, 10f))
    d = min(d, sdBox(x, z, -12f, 42f, 20f, 16f))
    // Metro City Area flat plateau (cx = 82, cz = 44)
    d = min(d, sdBox(x, z, 82f, 44f, 36f, 36f))
    // Industrial Factory District flat plateau (cx = 92, cz = 112)
    d = min(d, sdBox(x, z, 92f, 112f, 58f, 28f))
    // 2x Low Poly City (West) & 2x 15 Building Town (East) flat city plateaus
    d = min(d, sdBox(x, z, -490f, 0f, 218f, 216f))
    d = min(d, sdBox(x, z, 390f, 0f, 108f, 120f))
    // Mumbai Gateway Boat Pier approach
    d = min(d, sdBox(x, z, -118f, 9.8f, 9f, 7f))

    // Monument Pads kept level so colossal landmarks sit flush on terrain
    for (pad in indiaLandmarkPads) {
      if (abs(x - pad[0]) - pad[2] >= d || abs(z - pad[1]) - pad[3] >= d) continue
      d = min(d, sdBox(x, z, pad[0], pad[1], pad[2], pad[3]))
    }

    // 10 Enterable Houses across all regions of India
    for (lot in indiaHouseLots) {
      if (abs(x - lot[0]) - lot[2] >= d || abs(z - lot[1]) - lot[3] >= d) continue
      d = min(d, sdBox(x, z, lot[0], lot[1], lot[2], lot[3]))
    }

    for (seg in indiaRoadSegments) {
      val bound = d + seg.halfWidth
      if (x < seg.minX - bound || x > seg.maxX + bound || z < seg.minZ - bound || z > seg.maxZ + bound) {
        continue
      }
      d = min(d, distToSegment(x, z, seg.x1, seg.z1, seg.x2, seg.z2) - seg.halfWidth)
    }

    return d
  }

  private fun gaussianPeak(x: Float, z: Float, cx: Float, cz: Float, radius: Float, height: Float): Float {
    val d2 = (x - cx) * (x - cx) + (z - cz) * (z - cz)
    if (d2 > radius * radius * 5.2f) return 0f
    return height * exp(-d2 / (radius * radius) * 1.45f)
  }

  fun elevationAt(x: Float, z: Float, mapId: GameMapId = activeMap): Float =
    when (mapId) {
      GameMapId.INDIA -> elevationAtIndia(x, z)
      GameMapId.NEXTERA -> elevationAtNextera(x, z)
    }

  private fun elevationAtNextera(x: Float, z: Float): Float {
    val coast = signedCoastDistanceNextera(x, z)
    val outerDist = max(abs(x), abs(z))
    if (coast > 18.0f) {
      if (outerDist <= 660f) {
        return SEA_BED_Y
      }
      val ringMask = smoothstep(665f, 760f, outerDist) * (1f - smoothstep(1060f, 1140f, outerDist) * 0.45f)
      val archNoise = fbm(x * 0.0068f + 1.9f, z * 0.0068f - 4.3f)
      val islandBand = smoothstep(0.46f, 0.78f, archNoise)
      val ridge = ridged(x * 0.015f - 3.1f, z * 0.015f + 2.7f)
      val volcanoMask =
        smoothstep(0.58f, 0.88f, valueNoise(x * 0.0042f + 9.2f, z * 0.0042f + 1.4f))
      return SEA_BED_Y + (4.8f + ridge * 24.5f + volcanoMask * 22.0f) * islandBand * ringMask
    }

    // Bold elevated island bluff rising from -8.5m seabed through -2.4m shoreline up to +0.32m land rim
    val landBlend = 1f - smoothstep(-9.0f, 16.0f, coast)
    val coastalLip = SEA_BED_Y + (0.32f - SEA_BED_Y) * landBlend

    val macroHills = (fbm(x * 0.018f + 3.7f, z * 0.018f - 1.9f) - 0.30f) * 8.4f
    val ridgeDetail = ridged(x * 0.042f - 2.1f, z * 0.042f + 4.4f) * 3.8f
    val microUneven = (valueNoise(x * 0.14f, z * 0.14f) - 0.5f) * 0.62f
    val coreHill = max(0f, macroHills + ridgeDetail + microUneven)
    // Gentle lush undulating hills across the outer island rings so landmass rises proudly above water
    val outerPlainBlend = smoothstep(225f, 310f, outerDist)
    val outerRollHill =
      max(
        0f,
        (fbm(x * 0.010f + 1.1f, z * 0.010f - 2.3f) - 0.28f) * 5.8f +
          ridged(x * 0.022f + 0.7f, z * 0.022f - 1.4f) * 2.4f,
      )
    var hillHeight = (coreHill * (1f - outerPlainBlend) + outerRollHill * outerPlainBlend) * smoothstep(-2.0f, -18.0f, coast)

    hillHeight += gaussianPeak(x, z, -18f, -226f, 36f, 13.5f)
    hillHeight += gaussianPeak(x, z, -56f, -196f, 24f, 6.2f)
    hillHeight += gaussianPeak(x, z, 26f, -194f, 24f, 6.2f)
    hillHeight += gaussianPeak(x, z, 156f, -158f, 32f, 17.5f)
    hillHeight += gaussianPeak(x, z, 198f, -94f, 28f, 14.5f)
    hillHeight += gaussianPeak(x, z, -222f, -4f, 26f, 7.8f)
    hillHeight += gaussianPeak(x, z, -206f, -106f, 24f, 9.2f)
    hillHeight += gaussianPeak(x, z, 48f, -32f, 28f, 6.8f)
    hillHeight += gaussianPeak(x, z, -194f, 184f, 24f, 8.6f)

    val distCrater = hypot(x - 176f, z + 68f)
    val craterMod =
      if (distCrater < 18f) {
        val rim = exp(-((distCrater - 11.5f) * (distCrater - 11.5f)) / 10f) * 2.9f
        val pit = smoothstep(10f, 2.5f, distCrater) * -1.6f
        rim + pit
      } else 0f

    val rawElev = coastalLip + hillHeight + craterMod

    val dInfra = distanceToFlatNexteraInfrastructure(x, z)
    val infraBlend = smoothstep(4.5f, 16.0f, dInfra)
    val flatTarget = if (coast > 1.5f) coastalLip else 0f
    var elev = flatTarget + (rawElev - flatTarget) * infraBlend

    val poiWeight = smoothstep(4.5f, 9.0f, dInfra)
    if (coast < 0f && poiWeight > 0.001f) {
      elev = applyPoiTerrace(elev, x, z, cx = -18f, cz = -180f, radius = 22f, targetY = 3.4f, poiWeight)
      elev = applyPoiTerrace(elev, x, z, cx = -178f, cz = -80f, radius = 16f, targetY = 1.9f, poiWeight)
      elev = applyPoiTerrace(elev, x, z, cx = -218f, cz = 6f, radius = 14f, targetY = 3.8f, poiWeight)
      elev = applyPoiTerrace(elev, x, z, cx = -158f, cz = 168f, radius = 21f, targetY = 1.6f, poiWeight)
      elev = applyPoiTerrace(elev, x, z, cx = -66f, cz = 152f, radius = 13f, targetY = 1.2f, poiWeight)
      elev = applyPoiTerrace(elev, x, z, cx = 24f, cz = 172f, radius = 16f, targetY = 1.4f, poiWeight)
      elev = applyPoiTerrace(elev, x, z, cx = 154f, cz = 148f, radius = 14f, targetY = 0.9f, poiWeight)
      elev = applyPoiTerrace(elev, x, z, cx = 76f, cz = 14f, radius = 13f, targetY = 1.8f, poiWeight)
      elev = applyPoiTerrace(elev, x, z, cx = 188f, cz = 22f, radius = 18f, targetY = 1.5f, poiWeight)
      elev = applyPoiTerrace(elev, x, z, cx = 116f, cz = -148f, radius = 12f, targetY = 2.6f, poiWeight)
      elev = applyPoiTerrace(elev, x, z, cx = -72f, cz = 6f, radius = 13f, targetY = 0.8f, poiWeight)
    }

    elev = applyModularHousePads(elev, x, z, nexteraModularHousePads)
    return applyFactoryPlateau(elev, x, z, cx = 136f, cz = -23f, halfW = 54f, halfD = 24f, coast = coast)
  }

  private fun elevationAtIndia(x: Float, z: Float): Float {
    val coast = signedCoastDistanceIndia(x, z)
    if (coast > 16.0f) {
      val outerDist = max(abs(x), abs(z))
      if (outerDist <= 340f) {
        return SEA_BED_Y
      }
      val ringMask = smoothstep(342f, 396f, outerDist)
      val himalayaNorth = smoothstep(-320f, -430f, z)
      val ridge = ridged(x * 0.014f + 2.2f, z * 0.014f - 5.1f)
      val macro = fbm(x * 0.0065f - 1.3f, z * 0.0065f + 6.4f)
      if (himalayaNorth > 0.01f) {
        val alpine = (16.5f + macro * 38f + ridge * 40f) * himalayaNorth * ringMask
        return SEA_BED_Y + alpine
      }
      val eastArakan = smoothstep(332f, 445f, x) * (1f - smoothstep(140f, 360f, z))
      val westAtoll = smoothstep(-338f, -460f, x) * smoothstep(0.45f, 0.75f, macro)
      val southCeylon = smoothstep(336f, 445f, z) * smoothstep(0.42f, 0.74f, macro)
      val distantLand =
        max(
          eastArakan * (12f + ridge * 28f + macro * 14f),
          max(westAtoll * (8.5f + ridge * 16f), southCeylon * (9.5f + ridge * 19f)),
        ) * ringMask
      return SEA_BED_Y + distantLand
    }

    val landBlend = 1f - smoothstep(-8.0f, 14.0f, coast)
    val coastalLip = SEA_BED_Y + (0.36f - SEA_BED_Y) * landBlend

    val macroHills = (fbm(x * 0.020f + 5.1f, z * 0.020f - 2.7f) - 0.30f) * 6.4f
    val ridgeDetail = ridged(x * 0.048f + 1.7f, z * 0.048f - 4.2f) * 2.8f
    val microUneven = (valueNoise(x * 0.14f, z * 0.14f) - 0.5f) * 0.50f
    var hillHeight = max(0f, macroHills + ridgeDetail + microUneven) * smoothstep(-1.2f, -10.5f, coast)

    // 1. Towering Snow-Capped Himalayan Peaks in Jammu & Kashmir (North Crown)
    hillHeight += gaussianPeak(x, z, -52f, -214f, 26f, 18.5f)
    hillHeight += gaussianPeak(x, z, -76f, -202f, 20f, 13.8f)
    hillHeight += gaussianPeak(x, z, -30f, -196f, 22f, 15.2f)
    hillHeight += gaussianPeak(x, z, -58f, -184f, 20f, 8.6f)

    // 2. Thar Desert Golden Dunes (Rajasthan)
    hillHeight += gaussianPeak(x, z, -142f, -126f, 22f, 4.8f)
    hillHeight += gaussianPeak(x, z, -106f, -92f, 18f, 3.6f)

    // 3. Central Vindhya / Deccan Highlands
    hillHeight += gaussianPeak(x, z, -68f, -34f, 24f, 5.2f)
    hillHeight += gaussianPeak(x, z, -18f, 56f, 24f, 4.4f)

    // 4. Northeast Assam / Himalayan Foothills behind Kaziranga
    hillHeight += gaussianPeak(x, z, 198f, -102f, 26f, 10.2f)
    hillHeight += gaussianPeak(x, z, 154f, -98f, 20f, 7.4f)

    // 5. Western Ghats ridge running along South-West coast
    hillHeight += gaussianPeak(x, z, -88f, 86f, 22f, 5.8f)
    hillHeight += gaussianPeak(x, z, -74f, 148f, 18f, 4.6f)

    val rawElev = coastalLip + hillHeight

    val dInfra = distanceToFlatIndiaInfrastructure(x, z)
    val infraBlend = smoothstep(4.0f, 15.0f, dInfra)
    val flatTarget = if (coast > 1.5f) coastalLip else 0f
    var elev = flatTarget + (rawElev - flatTarget) * infraBlend

    // Keep iconic landmarks slightly elevated on scenic terraced plinths when clear of roads
    val poiWeight = smoothstep(4.0f, 8.5f, dInfra)
    if (coast < 0f && poiWeight > 0.001f) {
      elev = applyPoiTerrace(elev, x, z, cx = -118f, cz = -112f, radius = 16f, targetY = 1.4f, poiWeight) // Jaisalmer Fort
      elev = applyPoiTerrace(elev, x, z, cx = -48f, cz = -118f, radius = 16f, targetY = 0.8f, poiWeight)  // Taj Mahal
      elev = applyPoiTerrace(elev, x, z, cx = 18f, cz = -88f, radius = 14f, targetY = 0.6f, poiWeight)    // India Gate
      elev = applyPoiTerrace(elev, x, z, cx = -146f, cz = -42f, radius = 13f, targetY = 0.8f, poiWeight) // Statue of Unity
      elev = applyPoiTerrace(elev, x, z, cx = -108f, cz = 10f, radius = 12f, targetY = 0.4f, poiWeight)  // Gateway of India
      elev = applyPoiTerrace(elev, x, z, cx = 58f, cz = -34f, radius = 14f, targetY = 0.8f, poiWeight)    // Konark
      elev = applyPoiTerrace(elev, x, z, cx = 188f, cz = -84f, radius = 14f, targetY = 0.9f, poiWeight)   // Kaziranga
      elev = applyPoiTerrace(elev, x, z, cx = -44f, cz = 128f, radius = 14f, targetY = 0.6f, poiWeight)   // Meenakshi
      elev = applyPoiTerrace(elev, x, z, cx = -54f, cz = 198f, radius = 12f, targetY = 0.8f, poiWeight)   // Kanyakumari
    }
    elev = applyModularHousePads(elev, x, z, indiaModularHousePads)
    val dMetroCity = sdBox(x, z, 82f, 44f, 34f, 32f)
    val cityClampMask = smoothstep(0f, 10f, dMetroCity)
    return applyFactoryPlateau(
      elev,
      x,
      z,
      cx = 91f,
      cz = 111f,
      halfW = 55f,
      halfD = 24f,
      coast = coast,
      extraMask = cityClampMask,
    )
  }

  private fun applyFactoryPlateau(
    currentY: Float,
    x: Float,
    z: Float,
    cx: Float,
    cz: Float,
    halfW: Float,
    halfD: Float,
    coast: Float,
    extraMask: Float = 1f,
  ): Float {
    val d = sdRoundBox(x, z, cx, cz, halfW, halfD, 10f)
    if (d >= FACTORY_SLOPE_WIDTH_M) return currentY
    // Smooth Hermite S-curve ramp ("dalan") from 0m up to 3.05m (10 ft) with zero harsh cliffs
    val slopeBlend = if (d <= 0f) 1f else (1f - smoothstep(0f, FACTORY_SLOPE_WIDTH_M, d))
    val landMask = smoothstep(10f, -2f, coast)
    val mask = (landMask * extraMask).coerceIn(0f, 1f)
    // Gently damp underlying hill/road-edge steps across the inner slope so driving up/down stays silky smooth
    val flattenMask = (1f - smoothstep(FACTORY_SLOPE_WIDTH_M * 0.15f, FACTORY_SLOPE_WIDTH_M, d)) * mask
    val smoothedBase = currentY * (1f - flattenMask)
    val blend = (slopeBlend * mask).coerceIn(0f, 1f)
    return smoothedBase + (FACTORY_PLATEAU_HEIGHT_M - smoothedBase) * blend
  }

  private fun applyPoiTerrace(
    currentY: Float,
    x: Float,
    z: Float,
    cx: Float,
    cz: Float,
    radius: Float,
    targetY: Float,
    infraWeight: Float,
  ): Float {
    val d = hypot(x - cx, z - cz)
    if (d > radius + 8f) return currentY
    val blend = (1f - smoothstep(radius, radius + 8f, d)) * infraWeight
    return currentY + (targetY - currentY) * blend
  }

  fun normalAt(x: Float, z: Float, out: FloatArray, mapId: GameMapId = activeMap) {
    val eps = 0.65f
    val hL = elevationAt(x - eps, z, mapId)
    val hR = elevationAt(x + eps, z, mapId)
    val hD = elevationAt(x, z - eps, mapId)
    val hU = elevationAt(x, z + eps, mapId)
    val nx = hL - hR
    val ny = 2f * eps
    val nz = hD - hU
    val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
    out[0] = nx / len
    out[1] = ny / len
    out[2] = nz / len
  }

  fun computeSlopeAngles(x: Float, z: Float, yawRad: Float): Pair<Float, Float> {
    val fwdX = sin(yawRad)
    val fwdZ = cos(yawRad)
    val rightX = cos(yawRad)
    val rightZ = -sin(yawRad)
    val hF = elevationAt(x + fwdX * 1.4f, z + fwdZ * 1.4f)
    val hB = elevationAt(x - fwdX * 1.4f, z - fwdZ * 1.4f)
    val hR = elevationAt(x + rightX * 0.9f, z + rightZ * 0.9f)
    val hL = elevationAt(x - rightX * 0.9f, z - rightZ * 0.9f)
    val pitchRad = -atan2(hF - hB, 2.8f).coerceIn(-0.42f, 0.42f)
    val rollRad = atan2(hR - hL, 1.8f).coerceIn(-0.34f, 0.34f)
    return pitchRad to rollRad
  }
}

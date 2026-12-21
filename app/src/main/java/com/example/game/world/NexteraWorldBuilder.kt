package com.example.game.world

import com.example.game.math.AabbCollider
import com.example.game.math.CircleCollider
import com.example.game.math.OrientedBoxCollider
import com.example.game.state.GameMapId
import com.example.game.state.MarketStallKind
import com.example.game.state.MarketStallSpec
import com.example.game.state.WaterfallSpec
import com.example.game.state.WeaponType
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Builds the complete Nextera Battle Royale map matching the reference overhead map,
 * completely replacing the legacy archipelago. Contains zero AI traffic cars.
 */
object NexteraWorldBuilder {
  fun build(): WorldData {
    val staticBoxes = mutableListOf<PropBoxSpec>()
    val staticCylinders = mutableListOf<PropCylinderSpec>()
    val glassBoxes = mutableListOf<PropBoxSpec>()
    val aabbs = mutableListOf<AabbCollider>()
    val circles = mutableListOf<CircleCollider>()
    val orientedBoxes = mutableListOf<OrientedBoxCollider>()
    val walkableFloors = mutableListOf<WalkableFloorSpec>()
    val trees = mutableListOf<TreeSpec>()
    val streetLights = mutableListOf<StreetLightSpec>()
    val gabledRoofs = mutableListOf<GabledRoofSpec>()
    val boulders = mutableListOf<BoulderSpec>()
    val windTurbines = mutableListOf<WindTurbineSpec>()
    val domes = mutableListOf<DomeSpec>()
    val glbBuildings = mutableListOf<GlbBuildingSpec>()

    // 1. ROAD NETWORK (matching Nextera winding highways & cross-roads)
    val roadColor = floatArrayOf(0.24f, 0.25f, 0.28f)
    val stripeColor = floatArrayOf(0.92f, 0.88f, 0.72f)
    for ((segIdx, seg) in TerrainHeightfield.roadSegments.withIndex()) {
      val dx = seg.x2 - seg.x1
      val dz = seg.z2 - seg.z1
      val len = hypot(dx, dz)
      val yawDeg = (atan2(dx, dz) * 180.0 / PI).toFloat()
      val mx = (seg.x1 + seg.x2) * 0.5f
      val mz = (seg.z1 + seg.z2) * 0.5f
      val layerOffY = (segIdx % 9) * 0.003f
      val isTurbineBridge = segIdx == 1
      val isIntellectBridge = segIdx in 18..20
      if (!isTurbineBridge) {
        staticBoxes +=
          PropBoxSpec(
            cx = mx,
            cy = 0.055f + layerOffY,
            cz = mz,
            sx = seg.halfWidth * 2.0f,
            sy = 0.06f,
            sz = len + 2.4f,
            color = roadColor,
            surface = MaterialSurface.ASPHALT,
            yawDeg = yawDeg,
            roughness = 0.74f,
            castShadow = false,
          )
      }
      // Dashed center lane markers (+0.01f above road segment or bridge deck top)
      val dashStep = 7.5f
      var d = 3.5f
      while (d < len - 3.0f) {
        val t = d / len
        val sx = seg.x1 + dx * t
        val sz = seg.z1 + dz * t
        val dashCy =
          when {
            isTurbineBridge -> 0.298f
            isIntellectBridge && sz >= -134f && sz <= -82f -> 0.318f
            segIdx == 19 || segIdx == 20 -> 0.318f
            else -> 0.103f + layerOffY
          }
        staticBoxes +=
          PropBoxSpec(
            cx = sx,
            cy = dashCy,
            cz = sz,
            sx = 0.24f,
            sy = 0.016f,
            sz = 2.6f,
            color = stripeColor,
            surface = MaterialSurface.STUCCO,
            yawDeg = yawDeg,
            castShadow = false,
          )
        d += dashStep
      }
    }

    // 2. ICONIC BRIDGES (Turbine Red Suspension Bridge + 3 Intellect Center Moat Bridges)
    buildTurbineRedSuspensionBridge(staticBoxes, staticCylinders, aabbs, walkableFloors)
    buildIntellectMoatBridges(staticBoxes, aabbs, walkableFloors)

    // 3. MARINA PIER & BOAT DOCK (SW Bay near Grav Labs / Turbine Cove)
    buildMarinaBoatPier(staticBoxes, aabbs, walkableFloors)

    // 4. GUN SHOP (-46, -14), POLICE STATION (-12, 44) & FARMTOPIA PRODUCE MARKET STALLS (-50, 24)
    WorldBuilder.buildGunShopKiosk(
      cx = -46f,
      cz = -14f,
      staticBoxes = staticBoxes,
      glassBoxes = glassBoxes,
      aabbs = aabbs,
      walkableFloors = walkableFloors,
    )
    WorldBuilder.buildPoliceStation(
      cx = -12f,
      cz = 44f,
      staticBoxes = staticBoxes,
      staticCylinders = staticCylinders,
      glassBoxes = glassBoxes,
      aabbs = aabbs,
      circles = circles,
      walkableFloors = walkableFloors,
    )
    val marketStalls = buildFarmtopiaMarket(staticBoxes, aabbs, walkableFloors)

    // 4b. NEW PLAYABLE 3D METRO CITY AREA (cx = 68f, cz = 90f) connected to Zipway, Police HQ, East & South Highways
    CityAreaBuilder.build(
      cx = 68f,
      cz = 90f,
      staticBoxes = staticBoxes,
      staticCylinders = staticCylinders,
      glassBoxes = glassBoxes,
      aabbs = aabbs,
      circles = circles,
      walkableFloors = walkableFloors,
      trees = trees,
      streetLights = streetLights,
    )

    // 4c. PLAYABLE INDUSTRIAL FACTORY DISTRICT (Enterable Sewing Factory & Abandoned Factory with doors & upper floors)
    val interactiveDoors = mutableListOf<InteractiveDoorSpec>()
    FactoryDistrictBuilder.build(
      sewingX = 104f,
      abandonedX = 150f,
      buildingZ = -26f,
      glbBuildings = glbBuildings,
      staticBoxes = staticBoxes,
      staticCylinders = staticCylinders,
      aabbs = aabbs,
      circles = circles,
      walkableFloors = walkableFloors,
      trees = trees,
      streetLights = streetLights,
      interactiveDoors = interactiveDoors,
    )

    // 4d. 57 INDIVIDUAL FILE-BASED GLB HOUSES SPREAD ACROSS EXPANDED 4-SIDED NEXTERA
    // Uses all 15 houses from `pack_-_low_poly_-_15_building.glb` & all 10 city house blocks from `low_poly_city_v2.glb`
    // Placed across Center, filled inner gap ring, all 4 expanded flat plains, inner corners & far outer corners.
    // Both Factories above (Sewing Factory & Abandoned Factory) remain 100% intact.
    data class ScatteredGlbHousePlacement(
      val id: String,
      val name: String,
      val assetPath: String,
      val x: Float,
      val z: Float,
      val yawDeg: Float,
      val targetMaxHorizontalMeters: Float,
    )
    val scatteredGlbHouses =
      listOf(
        // --- CENTER / BICH ME (5 houses in 1-2 house compounds) ---
        ScatteredGlbHousePlacement("glb_house_center_farm", "Central Farm Villa", "pack15_house_11", -88f, -54f, 12f, 24f),
        ScatteredGlbHousePlacement("glb_house_center_sw_a", "Crossroads House A", "pack15_house_7", -82f, 68f, -15f, 22f),
        ScatteredGlbHousePlacement("glb_house_center_sw_b", "Crossroads House B", "pack15_house_14", -56f, 88f, 75f, 22f),
        ScatteredGlbHousePlacement("glb_house_center_east_a", "Meadow Residence A", "pack15_house_8", 18f, -46f, 180f, 23f),
        ScatteredGlbHousePlacement("glb_house_center_east_b", "Meadow City House B", "cityv2_house_8", 56f, -64f, 90f, 32f),

        // --- NORTH SIDE & NORTH EDGE (4 houses in 2 compounds) ---
        ScatteredGlbHousePlacement("glb_house_north_w_a", "North Ridge House A", "pack15_house_2", -108f, -296f, 5f, 32f),
        ScatteredGlbHousePlacement("glb_house_north_w_b", "North Ridge House B", "pack15_house_4", -52f, -312f, -85f, 24f),
        ScatteredGlbHousePlacement("glb_house_north_edge_a", "Far North House A", "pack15_house_10", 44f, -342f, 175f, 26f),
        ScatteredGlbHousePlacement("glb_house_north_edge_b", "Far North City House B", "cityv2_house_5", 108f, -328f, 0f, 34f),

        // --- SOUTH SIDE & SOUTH EDGE (4 houses in 2 compounds) ---
        ScatteredGlbHousePlacement("glb_house_south_w_a", "South Villas A", "pack15_house_3", -102f, 286f, 0f, 32f),
        ScatteredGlbHousePlacement("glb_house_south_w_b", "South Villas B", "pack15_house_13", -42f, 304f, 90f, 24f),
        ScatteredGlbHousePlacement("glb_house_south_edge_a", "South Coast House A", "pack15_house_6", 56f, 336f, 180f, 32f),
        ScatteredGlbHousePlacement("glb_house_south_edge_b", "South Coast City House B", "cityv2_house_6", 118f, 318f, -90f, 34f),

        // --- WEST SIDE & WEST EDGE (4 houses in 2 compounds) ---
        ScatteredGlbHousePlacement("glb_house_west_n_a", "West Highlands House A", "pack15_house_1", -292f, -158f, 90f, 26f),
        ScatteredGlbHousePlacement("glb_house_west_n_b", "West Highlands House B", "pack15_house_9", -318f, -94f, 0f, 28f),
        ScatteredGlbHousePlacement("glb_house_west_s_a", "West Bay House A", "pack15_house_5", -286f, 194f, -90f, 26f),
        ScatteredGlbHousePlacement("glb_house_west_s_b", "West Bay City House B", "cityv2_house_4", -334f, 256f, 180f, 36f),

        // --- EAST SIDE & EAST EDGE (4 houses in 2 compounds) ---
        ScatteredGlbHousePlacement("glb_house_east_n_a", "East Plains House A", "pack15_house_0", 276f, -108f, 0f, 34f),
        ScatteredGlbHousePlacement("glb_house_east_n_b", "East Plains House B", "pack15_house_12", 328f, -44f, -90f, 26f),
        ScatteredGlbHousePlacement("glb_house_east_s_a", "East Edge City House A", "cityv2_house_1", 282f, 98f, 90f, 36f),
        ScatteredGlbHousePlacement("glb_house_east_s_b", "East Edge City House B", "cityv2_house_9", 342f, 154f, 180f, 32f),

        // --- 4 INNER CORNERS ---
        ScatteredGlbHousePlacement("glb_house_corner_nw", "Northwest Corner House", "cityv2_house_3", -312f, -304f, 35f, 38f),
        ScatteredGlbHousePlacement("glb_house_corner_ne", "Northeast Corner House", "cityv2_house_2", 296f, -302f, -35f, 38f),
        ScatteredGlbHousePlacement("glb_house_corner_sw", "Southwest Corner House", "cityv2_house_0", -294f, 318f, 145f, 38f),
        ScatteredGlbHousePlacement("glb_house_corner_se", "Southeast Corner House", "cityv2_house_7", 298f, 306f, -145f, 34f),

        // --- 8 FILLED INNER WATER-GAP RING HOUSES (replacing the former empty ocean channel) ---
        ScatteredGlbHousePlacement("glb_house_gap_n1", "North Channel Villa A", "pack15_house_0", -148f, -238f, 15f, 28f),
        ScatteredGlbHousePlacement("glb_house_gap_n2", "North Channel Villa B", "pack15_house_6", 68f, -242f, -10f, 28f),
        ScatteredGlbHousePlacement("glb_house_gap_s1", "South Channel Villa A", "pack15_house_1", -112f, 246f, 180f, 28f),
        ScatteredGlbHousePlacement("glb_house_gap_s2", "South Channel City Block", "cityv2_house_3", 92f, 248f, 90f, 32f),
        ScatteredGlbHousePlacement("glb_house_gap_w1", "West Channel House A", "pack15_house_10", -246f, -68f, 90f, 26f),
        ScatteredGlbHousePlacement("glb_house_gap_w2", "West Channel House B", "pack15_house_12", -246f, 118f, -90f, 26f),
        ScatteredGlbHousePlacement("glb_house_gap_e1", "East Channel House A", "pack15_house_5", 242f, -44f, -90f, 26f),
        ScatteredGlbHousePlacement("glb_house_gap_e2", "East Channel House B", "pack15_house_9", 242f, 66f, 90f, 26f),

        // --- 6 OUTER NORTH PLAIN HOUSES ---
        ScatteredGlbHousePlacement("glb_house_outer_n1", "Outer North Block A", "cityv2_house_0", -256f, -392f, 0f, 36f),
        ScatteredGlbHousePlacement("glb_house_outer_n2", "Outer North Villa B", "pack15_house_7", -152f, -474f, 180f, 28f),
        ScatteredGlbHousePlacement("glb_house_outer_n3", "Outer North House C", "pack15_house_14", -48f, -392f, 90f, 26f),
        ScatteredGlbHousePlacement("glb_house_outer_n4", "Outer North Block D", "cityv2_house_4", 56f, -476f, 0f, 36f),
        ScatteredGlbHousePlacement("glb_house_outer_n5", "Outer North Villa E", "pack15_house_3", 172f, -394f, -90f, 30f),
        ScatteredGlbHousePlacement("glb_house_outer_n6", "Outer North House F", "pack15_house_11", 268f, -472f, 180f, 28f),

        // --- 6 OUTER SOUTH PLAIN HOUSES ---
        ScatteredGlbHousePlacement("glb_house_outer_s1", "Outer South Villa A", "pack15_house_8", -252f, 472f, 0f, 28f),
        ScatteredGlbHousePlacement("glb_house_outer_s2", "Outer South Block B", "cityv2_house_1", -138f, 392f, 180f, 36f),
        ScatteredGlbHousePlacement("glb_house_outer_s3", "Outer South Villa C", "pack15_house_2", -38f, 474f, 0f, 30f),
        ScatteredGlbHousePlacement("glb_house_outer_s4", "Outer South House D", "pack15_house_13", 72f, 394f, 90f, 26f),
        ScatteredGlbHousePlacement("glb_house_outer_s5", "Outer South Block E", "cityv2_house_5", 176f, 474f, 180f, 36f),
        ScatteredGlbHousePlacement("glb_house_outer_s6", "Outer South House F", "pack15_house_4", 272f, 392f, -90f, 28f),

        // --- 4 OUTER WEST PLAIN HOUSES ---
        ScatteredGlbHousePlacement("glb_house_outer_w1", "Outer West House A", "pack15_house_14", -388f, -204f, 90f, 28f),
        ScatteredGlbHousePlacement("glb_house_outer_w2", "Outer West Block B", "cityv2_house_6", -476f, -68f, 0f, 36f),
        ScatteredGlbHousePlacement("glb_house_outer_w3", "Outer West Villa C", "pack15_house_0", -388f, 52f, -90f, 30f),
        ScatteredGlbHousePlacement("glb_house_outer_w4", "Outer West Block D", "cityv2_house_8", -476f, 224f, 180f, 36f),

        // --- 4 OUTER EAST PLAIN HOUSES ---
        ScatteredGlbHousePlacement("glb_house_outer_e1", "Outer East Block A", "cityv2_house_2", 474f, -212f, 90f, 36f),
        ScatteredGlbHousePlacement("glb_house_outer_e2", "Outer East Villa B", "pack15_house_3", 388f, -64f, 180f, 30f),
        ScatteredGlbHousePlacement("glb_house_outer_e3", "Outer East Block C", "cityv2_house_7", 476f, 76f, -90f, 36f),
        ScatteredGlbHousePlacement("glb_house_outer_e4", "Outer East Villa D", "pack15_house_6", 388f, 218f, 0f, 30f),

        // --- 4 FAR OUTER CORNER COMPOUNDS ---
        ScatteredGlbHousePlacement("glb_house_far_nw", "Far NW Corner Block", "cityv2_house_9", -472f, -388f, 45f, 38f),
        ScatteredGlbHousePlacement("glb_house_far_ne", "Far NE Corner Villa", "pack15_house_1", 472f, -386f, -45f, 32f),
        ScatteredGlbHousePlacement("glb_house_far_sw", "Far SW Corner Villa", "pack15_house_9", -470f, 388f, 135f, 32f),
        ScatteredGlbHousePlacement("glb_house_far_se", "Far SE Corner Block", "cityv2_house_0", 472f, 392f, -135f, 38f),
      )

    for (hp in scatteredGlbHouses) {
      val groundY = TerrainHeightfield.elevationAt(hp.x, hp.z, GameMapId.NEXTERA).coerceAtLeast(0.10f)
      glbBuildings +=
        GlbBuildingSpec(
          id = hp.id,
          name = hp.name,
          assetPath = hp.assetPath,
          x = hp.x,
          y = groundY - 0.04f,
          z = hp.z,
          yawDeg = hp.yawDeg,
          targetMaxHorizontalMeters = hp.targetMaxHorizontalMeters,
        )
    }

    // 5. WATERFALLS (Turbine Cove Cascade & Intellect Moat Cliff Jharna)
    val waterfalls =
      listOf(
        WaterfallSpec("wf_turbine_cove", x = -196f, topY = 8.4f, baseY = -0.35f, z = -12f, width = 6.5f, poolRadius = 8.5f),
        WaterfallSpec("wf_intellect_moat", x = -48f, topY = 9.2f, baseY = -0.35f, z = -118f, width = 7.0f, poolRadius = 9.0f),
      )

    // 6. OLD PROCEDURAL (NON-FILE) HOUSES REMOVED FROM NEXTERA — ONLY REAL FILE-BASED GLB HOUSES & BOTH FACTORIES REMAIN
    val houses = emptyList<HouseSpec>()

    // 7. SIGNATURE NEXTERA POIs, SNIPER TOWERS, FORESTS & BOULDERS
    NexteraLandmarksBuilder.buildAll(
      houses = houses,
      glbBuildings = glbBuildings,
      trees = trees,
      staticBoxes = staticBoxes,
      staticCylinders = staticCylinders,
      aabbs = aabbs,
      circles = circles,
      orientedBoxes = orientedBoxes,
      walkableFloors = walkableFloors,
      gabledRoofs = gabledRoofs,
      boulders = boulders,
      windTurbines = windTurbines,
      domes = domes,
    )

    // 8. STREETLIGHTS ALONG NEXTERA HIGHWAYS
    val lightSpots =
      listOf(
        Pair(-44f, 16f),
        Pair(-16f, -84f),
        Pair(-170f, -20f),
        Pair(-170f, 20f),
        Pair(-158f, 140f),
        Pair(-66f, 142f),
        Pair(24f, 172f),
        Pair(112f, 128f),
        Pair(164f, 152f),
        Pair(178f, 20f),
        Pair(152f, -66f),
        Pair(118f, -148f),
        Pair(58f, 22f),
        Pair(-178f, -80f),
      )
    for ((idx, pos) in lightSpots.withIndex()) {
      val neon =
        when (idx % 3) {
          0 -> floatArrayOf(0.22f, 0.90f, 0.98f)
          1 -> floatArrayOf(0.98f, 0.78f, 0.24f)
          else -> floatArrayOf(1.0f, 0.32f, 0.68f)
        }
      streetLights += StreetLightSpec(pos.first + 5.8f, pos.second, 0f, neon)
      circles += CircleCollider(pos.first + 5.8f, pos.second, 0.42f, "Streetlight")
    }

    // 9. PARKED PLAYER-DRIVABLE SUPERCARS ONLY (Bugatti Divo & Nissan GT-R GT1 with original GLB file colors)
    val bugattiBody = floatArrayOf(0.86f, 0.86f, 0.88f)
    val bugattiTrim = floatArrayOf(0.06f, 0.78f, 0.96f)
    val nissanBody = floatArrayOf(0.92f, 0.92f, 0.94f)
    val nissanTrim = floatArrayOf(0.92f, 0.18f, 0.22f)
    val bugattiGlb = "/2019_bugatti_divo.glb"
    val nissanGlb = "/2011_nissan_gt-r_gt1_sumo_power_gt_21.glb"

    val vehicleSpawns =
      listOf(
        VehicleSpawnSpec(
          id = "car_cheetah",
          displayName = "Bugatti Divo",
          x = -56f,
          z = -4f,
          yawRad = 0.35f,
          bodyColor = bugattiBody,
          trimColor = bugattiTrim,
          maxSpeed = 18.8f,
          accel = 13.8f,
          isAiTraffic = false,
          modelAssetPath = bugattiGlb,
        ),
        VehicleSpawnSpec(
          id = "car_stinger",
          displayName = "Nissan GT-R GT1",
          x = -168f,
          z = -94f,
          yawRad = 1.2f,
          bodyColor = nissanBody,
          trimColor = nissanTrim,
          maxSpeed = 18.8f,
          accel = 13.8f,
          isAiTraffic = false,
          modelAssetPath = nissanGlb,
        ),
        VehicleSpawnSpec(
          id = "car_infernus",
          displayName = "Bugatti Divo",
          x = -10f,
          z = -152f,
          yawRad = 0f,
          bodyColor = bugattiBody,
          trimColor = bugattiTrim,
          maxSpeed = 18.8f,
          accel = 13.8f,
          isAiTraffic = false,
          modelAssetPath = bugattiGlb,
        ),
        VehicleSpawnSpec(
          id = "car_bugatti_divo",
          displayName = "Bugatti Divo",
          x = -20f,
          z = 8f,
          yawRad = 0.45f,
          bodyColor = bugattiBody,
          trimColor = bugattiTrim,
          maxSpeed = 18.8f,
          accel = 13.8f,
          isAiTraffic = false,
          modelAssetPath = bugattiGlb,
        ),
        VehicleSpawnSpec(
          id = "car_nissan_gtr",
          displayName = "Nissan GT-R GT1",
          x = 18f,
          z = 14f,
          yawRad = -0.55f,
          bodyColor = nissanBody,
          trimColor = nissanTrim,
          maxSpeed = 18.8f,
          accel = 13.8f,
          isAiTraffic = false,
          modelAssetPath = nissanGlb,
        ),
        VehicleSpawnSpec(
          id = "car_banshee",
          displayName = "Bugatti Divo",
          x = 24f,
          z = 128f,
          yawRad = 3.14f,
          bodyColor = bugattiBody,
          trimColor = bugattiTrim,
          maxSpeed = 18.8f,
          accel = 13.8f,
          isAiTraffic = false,
          modelAssetPath = bugattiGlb,
        ),
        VehicleSpawnSpec(
          id = "car_phoenix",
          displayName = "Nissan GT-R GT1",
          x = -144f,
          z = 134f,
          yawRad = 0.8f,
          bodyColor = nissanBody,
          trimColor = nissanTrim,
          maxSpeed = 18.8f,
          accel = 13.8f,
          isAiTraffic = false,
          modelAssetPath = nissanGlb,
        ),
        VehicleSpawnSpec(
          id = "car_rust_buggy",
          displayName = "Bugatti Divo",
          x = 122f,
          z = -8.5f,
          yawRad = 1.57f,
          bodyColor = bugattiBody,
          trimColor = bugattiTrim,
          maxSpeed = 18.8f,
          accel = 13.8f,
          isAiTraffic = false,
          modelAssetPath = bugattiGlb,
        ),
        VehicleSpawnSpec(
          id = "car_mortar_jeep",
          displayName = "Nissan GT-R GT1",
          x = 152f,
          z = -54f,
          yawRad = -0.4f,
          bodyColor = nissanBody,
          trimColor = nissanTrim,
          maxSpeed = 18.8f,
          accel = 13.8f,
          isAiTraffic = false,
          modelAssetPath = nissanGlb,
        ),
        VehicleSpawnSpec(
          id = "car_mud_pickup",
          displayName = "Bugatti Divo",
          x = 136f,
          z = 148f,
          yawRad = 2.2f,
          bodyColor = bugattiBody,
          trimColor = bugattiTrim,
          maxSpeed = 18.8f,
          accel = 13.8f,
          isAiTraffic = false,
          modelAssetPath = bugattiGlb,
        ),
        VehicleSpawnSpec(
          id = "car_twin_coupe",
          displayName = "Nissan GT-R GT1",
          x = 96f,
          z = -138f,
          yawRad = -2.1f,
          bodyColor = nissanBody,
          trimColor = nissanTrim,
          maxSpeed = 18.8f,
          accel = 13.8f,
          isAiTraffic = false,
          modelAssetPath = nissanGlb,
        ),
      )

    // 10. MARINA DOCKED SPEEDBOATS + OFFSHORE PATROL BOAT
    val boatSpawns =
      listOf(
        BoatSpawnSpec(
          id = "boat_nextera_dock_1",
          displayName = "Cove Jet Boat",
          x = -205.5f,
          z = 95.5f,
          yawRad = -0.45f,
          hullColor = floatArrayOf(0.96f, 0.96f, 0.98f),
          accentColor = floatArrayOf(0.16f, 0.88f, 0.96f),
          maxSpeed = 31f,
          isAiCruise = false,
        ),
        BoatSpawnSpec(
          id = "boat_nextera_dock_2",
          displayName = "Coral Cruiser",
          x = -191.5f,
          z = 95.5f,
          yawRad = -0.35f,
          hullColor = floatArrayOf(0.96f, 0.30f, 0.58f),
          accentColor = floatArrayOf(0.98f, 0.82f, 0.24f),
          maxSpeed = 32f,
          isAiCruise = false,
        ),
        BoatSpawnSpec(
          id = "boat_offshore_patrol",
          displayName = "South Horizon Yacht",
          x = 0f,
          z = 572f,
          yawRad = 1.57f,
          hullColor = floatArrayOf(0.96f, 0.96f, 0.98f),
          accentColor = floatArrayOf(0.18f, 0.84f, 0.96f),
          maxSpeed = 24f,
          isAiCruise = true,
          routeRadiusX = 160f,
          routeRadiusZ = 22f,
          routePhase = 0f,
          routeCenterX = 0f,
        ),
      )

    // 11. 19 BATTLE ROYALE BOTS (19 Bots + 1 Player = 20 Total Players)
    val pedestrianSpawns =
      listOf(
        PedestrianSpawnSpec(
          id = "ped_farmtopia_west",
          waypoints = listOf(Pair(-88f, -4f), Pair(-62f, -4f), Pair(-62f, 22f), Pair(-88f, 22f)),
          shirtColor = floatArrayOf(0.95f, 0.42f, 0.24f),
          pantsColor = floatArrayOf(0.18f, 0.22f, 0.32f),
          appearance = CartoonPresets.CRIMSON_ASSASSIN,
          isRivalFighter = true,
          rivalWeapon = WeaponType.MP5,
          vestLevel = 3,
          helmetLevel = 3,
        ),
        PedestrianSpawnSpec(
          id = "ped_museum_guard",
          waypoints = listOf(Pair(-172f, -66f), Pair(-154f, -84f), Pair(-140f, -68f), Pair(-162f, -54f)),
          shirtColor = floatArrayOf(0.24f, 0.78f, 0.96f),
          pantsColor = floatArrayOf(0.18f, 0.20f, 0.26f),
          appearance = CartoonPresets.CYBER_SHADOW,
          isRivalFighter = true,
          rivalWeapon = WeaponType.AK47,
          vestLevel = 3,
          helmetLevel = 3,
        ),
        PedestrianSpawnSpec(
          id = "ped_intellect_sniper",
          waypoints = listOf(Pair(-34f, -158f), Pair(-2f, -158f), Pair(-2f, -198f), Pair(-34f, -198f)),
          shirtColor = floatArrayOf(0.94f, 0.78f, 0.24f),
          pantsColor = floatArrayOf(0.20f, 0.22f, 0.28f),
          appearance = CartoonPresets.ARCTIC_COMMANDO,
          isRivalFighter = true,
          rivalWeapon = WeaponType.HK_G3,
          vestLevel = 4,
          helmetLevel = 4,
        ),
        PedestrianSpawnSpec(
          id = "ped_deca_rusher",
          waypoints = listOf(Pair(10f, 152f), Pair(38f, 152f), Pair(38f, 184f), Pair(10f, 184f)),
          shirtColor = floatArrayOf(0.96f, 0.28f, 0.64f),
          pantsColor = floatArrayOf(0.18f, 0.18f, 0.24f),
          appearance = CartoonPresets.BLAZE_RUNNER,
          isRivalFighter = true,
          rivalWeapon = WeaponType.RPK_16,
          vestLevel = 3,
          helmetLevel = 3,
        ),
        PedestrianSpawnSpec(
          id = "ped_plazaria_patrol",
          waypoints = listOf(Pair(-82f, 138f), Pair(-50f, 138f), Pair(-50f, 166f), Pair(-82f, 166f)),
          shirtColor = floatArrayOf(0.28f, 0.88f, 0.56f),
          pantsColor = floatArrayOf(0.22f, 0.24f, 0.30f),
          appearance = CartoonPresets.CHUBBY_EMERALD,
          isRivalFighter = true,
          rivalWeapon = WeaponType.MP40,
          vestLevel = 3,
        ),
        PedestrianSpawnSpec(
          id = "ped_grav_scientist",
          waypoints = listOf(Pair(-140f, 152f), Pair(-120f, 152f), Pair(-120f, 174f), Pair(-140f, 174f)),
          shirtColor = floatArrayOf(0.96f, 0.64f, 0.20f),
          pantsColor = floatArrayOf(0.24f, 0.26f, 0.32f),
          appearance = CartoonPresets.ROYAL_PHANTOM,
          isRivalFighter = true,
          rivalWeapon = WeaponType.M60,
          vestLevel = 4,
          helmetLevel = 3,
        ),
        PedestrianSpawnSpec(
          id = "ped_rust_scrapper",
          waypoints = listOf(Pair(170f, 8f), Pair(196f, 8f), Pair(196f, 38f), Pair(170f, 38f)),
          shirtColor = floatArrayOf(0.84f, 0.34f, 0.22f),
          pantsColor = floatArrayOf(0.24f, 0.22f, 0.20f),
          appearance = CartoonPresets.GOLD_STRIKER,
          isRivalFighter = true,
          rivalWeapon = WeaponType.TOMMY_GUN,
          vestLevel = 3,
          helmetLevel = 4,
        ),
        PedestrianSpawnSpec(
          id = "ped_mortar_ranger",
          waypoints = listOf(Pair(144f, -54f), Pair(176f, -54f), Pair(176f, -84f), Pair(144f, -84f)),
          shirtColor = floatArrayOf(0.46f, 0.68f, 0.38f),
          pantsColor = floatArrayOf(0.28f, 0.26f, 0.22f),
          appearance = CartoonPresets.DESERT_RANGER,
          isRivalFighter = true,
          rivalWeapon = WeaponType.TACTICAL_TOMMY,
          vestLevel = 3,
          helmetLevel = 3,
        ),
        PedestrianSpawnSpec(
          id = "ped_mud_excavator",
          waypoints = listOf(Pair(140f, 134f), Pair(168f, 134f), Pair(168f, 160f), Pair(140f, 160f)),
          shirtColor = floatArrayOf(0.24f, 0.80f, 0.72f),
          pantsColor = floatArrayOf(0.20f, 0.24f, 0.28f),
          appearance = CartoonPresets.COASTAL_CAPTAIN,
          isRivalFighter = true,
          rivalWeapon = WeaponType.CLASSIC_GUN,
          vestLevel = 3,
        ),
        PedestrianSpawnSpec(
          id = "ped_twin_scout",
          waypoints = listOf(Pair(98f, -138f), Pair(126f, -138f), Pair(126f, -158f), Pair(98f, -158f)),
          shirtColor = floatArrayOf(0.86f, 0.32f, 0.44f),
          pantsColor = floatArrayOf(0.18f, 0.20f, 0.26f),
          appearance = CartoonPresets.CHUBBY_CORAL,
          isRivalFighter = true,
          rivalWeapon = WeaponType.PP19_BIZON,
          vestLevel = 3,
          helmetLevel = 3,
        ),
        PedestrianSpawnSpec(
          id = "ped_plazaria_shopper",
          waypoints = listOf(Pair(-78f, 146f), Pair(-54f, 146f), Pair(-54f, 166f), Pair(-78f, 166f)),
          shirtColor = floatArrayOf(0.96f, 0.62f, 0.20f),
          pantsColor = floatArrayOf(0.20f, 0.22f, 0.28f),
          appearance = CartoonPresets.ARCTIC_COMMANDO,
          isRivalFighter = true,
          rivalWeapon = WeaponType.SUBMACHINE_GUN,
          vestLevel = 3,
        ),
        PedestrianSpawnSpec(
          id = "ped_intellect_cadet",
          waypoints = listOf(Pair(-28f, -166f), Pair(-8f, -166f), Pair(-8f, -190f), Pair(-28f, -190f)),
          shirtColor = floatArrayOf(0.94f, 0.78f, 0.28f),
          pantsColor = floatArrayOf(0.22f, 0.22f, 0.26f),
          appearance = CartoonPresets.CYBER_SHADOW,
          isRivalFighter = true,
          rivalWeapon = WeaponType.MP5,
          vestLevel = 3,
        ),
        PedestrianSpawnSpec(
          id = "ped_rust_scavenger",
          waypoints = listOf(Pair(158f, 14f), Pair(184f, 14f), Pair(184f, 38f), Pair(158f, 38f)),
          shirtColor = floatArrayOf(0.86f, 0.38f, 0.24f),
          pantsColor = floatArrayOf(0.24f, 0.22f, 0.20f),
          appearance = CartoonPresets.GOLD_STRIKER,
          isRivalFighter = true,
          rivalWeapon = WeaponType.AK47,
          vestLevel = 3,
          helmetLevel = 3,
        ),
        PedestrianSpawnSpec(
          id = "ped_deca_dancer",
          waypoints = listOf(Pair(14f, 160f), Pair(36f, 160f), Pair(36f, 184f), Pair(14f, 184f)),
          shirtColor = floatArrayOf(0.98f, 0.34f, 0.70f),
          pantsColor = floatArrayOf(0.22f, 0.20f, 0.28f),
          appearance = CartoonPresets.CHUBBY_PURPLE,
          isRivalFighter = true,
          rivalWeapon = WeaponType.TOMMY_GUN,
          vestLevel = 3,
        ),
        // Scavenging Battle Royale bots (pick up guns & armor across POIs)
        PedestrianSpawnSpec(
          id = "ped_chubby_coral",
          waypoints = listOf(Pair(-42f, 18f), Pair(12f, 18f)),
          shirtColor = floatArrayOf(0.95f, 0.42f, 0.24f),
          pantsColor = floatArrayOf(0.18f, 0.22f, 0.32f),
          appearance = CartoonPresets.LEAN_BUDDY_GOLD,
        ),
        PedestrianSpawnSpec(
          id = "ped_farm_harvester",
          waypoints = listOf(Pair(-68f, 4f), Pair(-52f, 4f), Pair(-52f, 34f), Pair(-68f, 34f)),
          shirtColor = floatArrayOf(0.30f, 0.78f, 0.42f),
          pantsColor = floatArrayOf(0.22f, 0.24f, 0.28f),
          appearance = CartoonPresets.ATHLETIC_MINT,
        ),
        PedestrianSpawnSpec(
          id = "ped_turbine_tech",
          waypoints = listOf(Pair(-220f, -14f), Pair(-206f, -14f), Pair(-206f, 22f), Pair(-220f, 22f)),
          shirtColor = floatArrayOf(0.24f, 0.76f, 0.94f),
          pantsColor = floatArrayOf(0.18f, 0.22f, 0.28f),
          appearance = CartoonPresets.LEAN_BUDDY_BLUE,
        ),
        PedestrianSpawnSpec(
          id = "ped_zipway_runner",
          waypoints = listOf(Pair(56f, 8f), Pair(88f, 8f), Pair(88f, 36f), Pair(56f, 36f)),
          shirtColor = floatArrayOf(0.96f, 0.76f, 0.22f),
          pantsColor = floatArrayOf(0.20f, 0.20f, 0.26f),
          appearance = CartoonPresets.INSPECTOR_KHAKI,
        ),
        PedestrianSpawnSpec(
          id = "ped_museum_visitor",
          waypoints = listOf(Pair(-172f, -92f), Pair(-152f, -92f), Pair(-152f, -72f), Pair(-172f, -72f)),
          shirtColor = floatArrayOf(0.70f, 0.44f, 0.96f),
          pantsColor = floatArrayOf(0.18f, 0.18f, 0.24f),
          appearance = CartoonPresets.CHUBBY_SAFFRON,
        ),
      )

    val roadLoop =
      listOf(
        Pair(-178f, -80f),
        Pair(-170f, 46f),
        Pair(-156f, 166f),
        Pair(-66f, 198f),
        Pair(24f, 204f),
        Pair(164f, 152f),
        Pair(178f, 20f),
        Pair(152f, -66f),
        Pair(118f, -148f),
        Pair(14f, -122f),
        Pair(-96f, -92f),
      )

    val forestTrees =
      ForestScatterBuilder.scatterForestTrees(
        mapId = GameMapId.NEXTERA,
        houses = houses,
        glbBuildings = glbBuildings,
        aabbs = aabbs,
        circles = circles,
        waterfalls = waterfalls,
        vehicleSpawns = vehicleSpawns,
        playerSpawnX = -56f,
        playerSpawnZ = 8f,
        gunShopCenter = Pair(-46f, -14f),
        policeCenter = Pair(-12f, 44f),
        marketCenter = Pair(-50f, 24f),
      )

    return WorldData(
      houses = houses,
      trees = trees,
      streetLights = streetLights,
      staticBoxes = staticBoxes,
      staticCylinders = staticCylinders,
      glassBoxes = glassBoxes,
      aabbColliders = aabbs,
      circleColliders = circles,
      orientedBoxColliders = orientedBoxes,
      walkableFloors = walkableFloors,
      vehicleSpawns = vehicleSpawns,
      boatSpawns = boatSpawns,
      roadLoopWaypointsOuter = roadLoop,
      roadLoopWaypointsInner = roadLoop,
      roadLoopWaypointsUptown = roadLoop,
      roadLoopWaypointsTown = roadLoop,
      pedestrianSpawns = pedestrianSpawns,
      playerSpawnX = -56f,
      playerSpawnZ = 8f,
      playerSpawnYaw = 0.25f,
      gunShopCenter = Pair(-46f, -14f),
      gunShopBuyPos = Pair(-46f, -8.8f),
      waterfalls = waterfalls,
      marketStalls = marketStalls,
      railwayLoopWaypoints = emptyList(),
      marketBotRoutes = emptyList(),
      marketCenter = Pair(-50f, 24f),
      waterfallCenter = Pair(-48f, -104f),
      atollCenter = Pair(-218f, 6f),
      gabledRoofs = gabledRoofs,
      boulders = boulders,
      windTurbines = windTurbines,
      domes = domes,
      policeStationCenter = Pair(-12f, 44f),
      policeStationSpawnPos = Pair(-12f, 29f),
      glbBuildings = glbBuildings,
      interactiveDoors = interactiveDoors,
      forestTrees = forestTrees,
    )
  }

  private fun buildTurbineRedSuspensionBridge(
    staticBoxes: MutableList<PropBoxSpec>,
    staticCylinders: MutableList<PropCylinderSpec>,
    aabbs: MutableList<AabbCollider>,
    walkableFloors: MutableList<WalkableFloorSpec>,
  ) {
    val bx = -170f
    val deckRed = floatArrayOf(0.76f, 0.20f, 0.18f)
    val darkRoad = floatArrayOf(0.24f, 0.25f, 0.28f)
    val glowCyan = floatArrayOf(0.22f, 0.90f, 0.96f)

    // Span deck across Turbine Cove (z = -38..46)
    staticBoxes += PropBoxSpec(bx, 0.10f, 4f, 9.6f, 0.36f, 84f, darkRoad, MaterialSurface.ASPHALT, castShadow = false)
    walkableFloors += WalkableFloorSpec(bx - 4.8f, -38f, bx + 4.8f, 46f, 0.28f, tag = "Turbine Red Bridge")

    // Red Suspension Side Trusses & Bridge Towers (clear of deck & crossbars)
    for (sx in listOf(bx - 4.8f, bx + 4.8f)) {
      staticBoxes += PropBoxSpec(sx, 0.79f, 4f, 0.45f, 1.0f, 84f, deckRed, MaterialSurface.SLATE, metallic = 0.4f)
      aabbs += AabbCollider(sx - 0.3f, -38f, sx + 0.3f, 46f, 0f, 1.4f, "Red Bridge Rail")
      for (tz in listOf(-22f, 28f)) {
        staticBoxes += PropBoxSpec(sx, 5.25f, tz, 0.75f, 7.90f, 0.75f, deckRed, MaterialSurface.SLATE)
        aabbs += AabbCollider(sx - 0.38f, tz - 0.38f, sx + 0.38f, tz + 0.38f, minY = 0f, maxY = 9.6f, tag = "Red Bridge Tower")
        staticBoxes += PropBoxSpec(sx, 9.41f, tz, 0.55f, 0.40f, 0.55f, glowCyan, MaterialSurface.EMISSIVE, emissive = 0.9f, castShadow = false)
      }
    }
    // Overhead Red Crossbars trimmed cleanly between tower inner faces
    for (tz in listOf(-22f, 28f)) {
      staticBoxes += PropBoxSpec(bx, 8.2f, tz, 8.83f, 0.65f, 0.65f, deckRed, MaterialSurface.SLATE)
    }
    // Support Piers standing in water
    for (pz in listOf(-22f, 4f, 28f)) {
      staticCylinders += PropCylinderSpec(bx - 3.8f, -0.89f, pz, 0.8f, 1.6f, floatArrayOf(0.42f, 0.44f, 0.46f), MaterialSurface.SLATE)
      staticCylinders += PropCylinderSpec(bx + 3.8f, -0.89f, pz, 0.8f, 1.6f, floatArrayOf(0.42f, 0.44f, 0.46f), MaterialSurface.SLATE)
    }
  }

  private fun buildIntellectMoatBridges(
    staticBoxes: MutableList<PropBoxSpec>,
    aabbs: MutableList<AabbCollider>,
    walkableFloors: MutableList<WalkableFloorSpec>,
  ) {
    val bridgeDeck = floatArrayOf(0.32f, 0.34f, 0.38f)
    val railLight = floatArrayOf(0.84f, 0.82f, 0.76f)

    // 1. South Center Bridge (-16, -133..-83), raised clear above ground road segment
    staticBoxes += PropBoxSpec(-16f, 0.21f, -108f, 9.8f, 0.18f, 50f, bridgeDeck, MaterialSurface.ASPHALT, castShadow = false)
    walkableFloors += WalkableFloorSpec(-20.9f, -133f, -11.1f, -83f, 0.30f, tag = "Intellect South Bridge")
    for (sx in listOf(-20.9f, -11.1f)) {
      staticBoxes += PropBoxSpec(sx, 0.76f, -108f, 0.42f, 0.90f, 50f, railLight, MaterialSurface.STUCCO)
      aabbs += AabbCollider(sx - 0.25f, -133f, sx + 0.25f, -83f, 0f, 1.3f, "Intellect Bridge Rail")
    }

    // 2. SW & East Moat Bridges (angled spans strictly above ground road segments)
    val angledSpans =
      listOf(
        floatArrayOf(-96f, -92f, -58f, -142f, 0.22f, 0.16f),
        floatArrayOf(66f, -148f, 24f, -162f, 0.23f, 0.14f),
      )
    for (sp in angledSpans) {
      val mx = (sp[0] + sp[2]) * 0.5f
      val mz = (sp[1] + sp[3]) * 0.5f
      val len = hypot(sp[2] - sp[0], sp[3] - sp[1])
      val yawDeg = (atan2(sp[2] - sp[0], sp[3] - sp[1]) * 180.0 / PI).toFloat()
      staticBoxes += PropBoxSpec(mx, sp[4], mz, 9.2f, sp[5], len + 2f, bridgeDeck, MaterialSurface.ASPHALT, yawDeg = yawDeg, castShadow = false)
      walkableFloors += WalkableFloorSpec(minOf(sp[0], sp[2]) - 4.5f, minOf(sp[1], sp[3]) - 4.5f, maxOf(sp[0], sp[2]) + 4.5f, maxOf(sp[1], sp[3]) + 4.5f, sp[4] + sp[5] * 0.5f, tag = "Intellect Side Bridge")
    }
  }

  private fun buildMarinaBoatPier(
    staticBoxes: MutableList<PropBoxSpec>,
    aabbs: MutableList<AabbCollider>,
    walkableFloors: MutableList<WalkableFloorSpec>,
  ) {
    val wood = floatArrayOf(0.56f, 0.38f, 0.24f)
    // Trim main pier at z = 87.58f so T-head dock (87.60..92.80) never overlaps coplanar!
    staticBoxes += PropBoxSpec(-198f, 0.12f, 74.29f, 5.6f, 0.24f, 26.58f, wood, MaterialSurface.WOOD)
    staticBoxes += PropBoxSpec(-198f, 0.12f, 90.2f, 16.5f, 0.24f, 5.2f, wood, MaterialSurface.WOOD)
    walkableFloors += WalkableFloorSpec(-201f, 61f, -195f, 92.8f, 0.24f, tag = "Nextera Marina Pier")
    walkableFloors += WalkableFloorSpec(-206.5f, 87.5f, -189.5f, 92.9f, 0.24f, tag = "Nextera Marina Dock")
    for (px in listOf(-205.5f, -190.5f)) {
      staticBoxes += PropBoxSpec(px, 1.05f, 92.0f, 0.32f, 1.6f, 0.32f, floatArrayOf(0.20f, 0.22f, 0.26f), MaterialSurface.SLATE)
      staticBoxes += PropBoxSpec(px, 1.99f, 92.0f, 0.38f, 0.26f, 0.38f, floatArrayOf(0.18f, 0.94f, 0.96f), MaterialSurface.EMISSIVE, emissive = 0.95f, castShadow = false)
      aabbs += AabbCollider(px - 0.20f, 91.80f, px + 0.20f, 92.20f, minY = 0.24f, maxY = 2.15f, tag = "Marina Pier Lamp")
    }
  }

  private fun buildFarmtopiaMarket(
    staticBoxes: MutableList<PropBoxSpec>,
    aabbs: MutableList<AabbCollider>,
    walkableFloors: MutableList<WalkableFloorSpec>,
  ): List<MarketStallSpec> {
    val cx = -50f
    val cz = 24f
    staticBoxes += PropBoxSpec(cx, 0.08f, cz, 18f, 0.14f, 14f, floatArrayOf(0.76f, 0.70f, 0.60f), MaterialSurface.TILE, castShadow = false)
    walkableFloors += WalkableFloorSpec(cx - 9f, cz - 7f, cx + 9f, cz + 7f, 0.15f, tag = "Farmtopia Produce Market")

    val specs =
      listOf(
        MarketStallSpec("stall_veg", "Farmtopia Fresh Veg", MarketStallKind.VEGETABLES, cx - 5.2f, cz - 3.6f, cx - 5.2f, cz - 1.2f, 0f),
        MarketStallSpec("stall_fruit", "Harvest Fruit Stand", MarketStallKind.FRUITS, cx, cz - 3.6f, cx, cz - 1.2f, 0f),
        MarketStallSpec("stall_spice", "Village Spice Booth", MarketStallKind.SPICES, cx + 5.2f, cz - 3.6f, cx + 5.2f, cz - 1.2f, 0f),
        MarketStallSpec("stall_bakery", "Farmhouse Bakery", MarketStallKind.BAKERY, cx - 5.2f, cz + 3.6f, cx - 5.2f, cz + 1.2f, 180f),
        MarketStallSpec("stall_pottery", "Clay Craft Stall", MarketStallKind.POTTERY, cx, cz + 3.6f, cx, cz + 1.2f, 180f),
        MarketStallSpec("stall_cloth", "Custom Gear Tent", MarketStallKind.TEXTILES, cx + 5.2f, cz + 3.6f, cx + 5.2f, cz + 1.2f, 180f),
      )

    for (st in specs) {
      val wood = floatArrayOf(0.52f, 0.34f, 0.20f)
      staticBoxes += PropBoxSpec(st.x, 0.635f, st.z, 3.4f, 0.95f, 1.6f, wood, MaterialSurface.WOOD)
      staticBoxes += PropBoxSpec(st.x, 2.40f, st.z, 3.8f, 0.18f, 2.3f, st.kind.canopyColor, MaterialSurface.CLOTH)
      staticBoxes += PropBoxSpec(st.x, 1.28f, st.z, 2.2f, 0.32f, 1.0f, st.kind.crateColor, MaterialSurface.WOOD)
      aabbs += AabbCollider(st.x - 1.8f, st.z - 0.9f, st.x + 1.8f, st.z + 0.9f, 0f, 1.3f, st.name)
    }
    return specs
  }
}

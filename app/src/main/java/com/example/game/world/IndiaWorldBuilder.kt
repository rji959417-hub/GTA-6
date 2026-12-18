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
 * Builds the complete playable 3D India Landmark Map matching the reference artwork:
 * Jammu & Kashmir Himalayas, Jaisalmer Fort, Taj Mahal, India Gate, Statue of Unity,
 * Gateway of India + Mumbai Boat Pier, Konark Sun Temple, Siliguri Bridge + Kaziranga
 * Elephant Sanctuary, Meenakshi Temple, Kanyakumari Lighthouse, Lakshadweep & Andaman Islands,
 * winding highways, 10 enterable houses, 16 regional cottages, Police HQ, Gun Shop, and Market.
 */
object IndiaWorldBuilder {
  fun build(): WorldData {
    TerrainHeightfield.activeMap = GameMapId.INDIA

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

    // 1. INDIA HIGHWAY NETWORK (Asphalt ribbons + dashed lane markings)
    val roadColor = floatArrayOf(0.24f, 0.25f, 0.28f)
    val stripeColor = floatArrayOf(0.95f, 0.90f, 0.72f)
    for ((segIdx, seg) in TerrainHeightfield.indiaRoadSegments.withIndex()) {
      val dx = seg.x2 - seg.x1
      val dz = seg.z2 - seg.z1
      val len = hypot(dx, dz)
      val yawDeg = (atan2(dx, dz) * 180.0 / PI).toFloat()
      val mx = (seg.x1 + seg.x2) * 0.5f
      val mz = (seg.z1 + seg.z2) * 0.5f
      val layerOffY = (segIdx % 9) * 0.003f
      val isSiliguriBridge = segIdx == 38
      if (!isSiliguriBridge) {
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
      val dashStep = 7.5f
      var d = 3.5f
      while (d < len - 3.0f) {
        val t = d / len
        val sx = seg.x1 + dx * t
        val sz = seg.z1 + dz * t
        val dashCy = if (isSiliguriBridge) 0.326f else 0.103f + layerOffY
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

    // 2. ALL 10 SIGNATURE 3D INDIAN LANDMARKS + SILIGURI BRIDGE + MUMBAI HARBOR PIER
    IndiaLandmarksBuilder.buildAllLandmarks(
      staticBoxes = staticBoxes,
      staticCylinders = staticCylinders,
      glassBoxes = glassBoxes,
      aabbs = aabbs,
      circles = circles,
      walkableFloors = walkableFloors,
      gabledRoofs = gabledRoofs,
      boulders = boulders,
      domes = domes,
    )

    // 3. VICE ARMS GUN SHOP (-48, -22), VICE PD POLICE STATION HQ (-12, 42) & BHARAT MARKET (-48, 30)
    WorldBuilder.buildGunShopKiosk(
      cx = -48f,
      cz = -22f,
      staticBoxes = staticBoxes,
      glassBoxes = glassBoxes,
      aabbs = aabbs,
      walkableFloors = walkableFloors,
    )
    WorldBuilder.buildPoliceStation(
      cx = -12f,
      cz = 42f,
      staticBoxes = staticBoxes,
      staticCylinders = staticCylinders,
      glassBoxes = glassBoxes,
      aabbs = aabbs,
      circles = circles,
      walkableFloors = walkableFloors,
    )
    val marketStalls = buildBharatProduceMarket(staticBoxes, aabbs, walkableFloors)

    // 3b. NEW PLAYABLE 3D METRO CITY AREA (cx = 82f, cz = 44f) connected to Konark, Deccan & South Highways
    CityAreaBuilder.build(
      cx = 82f,
      cz = 44f,
      staticBoxes = staticBoxes,
      staticCylinders = staticCylinders,
      glassBoxes = glassBoxes,
      aabbs = aabbs,
      circles = circles,
      walkableFloors = walkableFloors,
      trees = trees,
      streetLights = streetLights,
    )

    // 3c. PLAYABLE INDUSTRIAL FACTORY DISTRICT (Enterable Sewing Factory & Abandoned Factory with doors & upper floors)
    val interactiveDoors = mutableListOf<InteractiveDoorSpec>()
    FactoryDistrictBuilder.build(
      sewingX = 58f,
      abandonedX = 106f,
      buildingZ = 108f,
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

    // 3d. TWO SEPARATE 2x ARCHITECTURAL GLB CITY DISTRICTS (Zero self-added clutter; open walkable interiors)
    glbBuildings +=
      GlbBuildingSpec(
        id = "glb_low_poly_city_v2",
        name = "Low Poly City",
        assetPath = com.example.game.gl.BuildingGlbGpuModel.LOW_POLY_CITY_V2_GLB_ASSET,
        x = -490f,
        y = -0.47f,
        z = 0f,
        yawDeg = 0f,
        targetMaxHorizontalMeters = com.example.game.gl.BuildingGlbGpuModel.TARGET_LOW_POLY_CITY_V2_SPAN_METERS,
      )
    glbBuildings +=
      GlbBuildingSpec(
        id = "glb_pack_15_building",
        name = "15 Building Town",
        assetPath = com.example.game.gl.BuildingGlbGpuModel.PACK_15_BUILDING_GLB_ASSET,
        x = 390f,
        y = 0.03f,
        z = 0f,
        yawDeg = 0f,
        targetMaxHorizontalMeters = com.example.game.gl.BuildingGlbGpuModel.TARGET_PACK_15_BUILDING_SPAN_METERS,
      )

    // 4. WATERFALLS (Himalayan Valley Cascade & Kaziranga Gorge Falls)
    val waterfalls =
      listOf(
        WaterfallSpec("wf_kashmir_falls", x = -42f, topY = 9.4f, baseY = -0.35f, z = -176f, width = 6.2f, poolRadius = 8.0f),
        WaterfallSpec("wf_assam_falls", x = 192f, topY = 7.4f, baseY = -0.35f, z = -56f, width = 5.8f, poolRadius = 7.6f),
      )

    // 5. 10 ENTERABLE MULTI-STORY HOUSES ACROSS ALL REGIONS OF INDIA
    val houses =
      listOf(
        HouseSpec(
          id = "india_house_kashmir",
          name = "Kashmir Alpine Chalet",
          subtitle = "North Himalayas · 2F + Rooftop",
          centerX = -76f,
          centerZ = -158f,
          width = 13f,
          depth = 10f,
          wallHeight = 3.4f,
          facingSouth = true,
          primaryColor = floatArrayOf(0.92f, 0.86f, 0.76f),
          accentColor = floatArrayOf(0.58f, 0.34f, 0.20f),
          roofColor = floatArrayOf(0.76f, 0.24f, 0.20f),
          neonColor = floatArrayOf(0.32f, 0.88f, 0.96f),
          floors = 2,
          hasRooftop = true,
        ),
        HouseSpec(
          id = "india_house_jaisalmer",
          name = "Jaisalmer Haveli",
          subtitle = "Thar Desert · 2F + Rooftop",
          centerX = -138f,
          centerZ = -92f,
          width = 13f,
          depth = 10f,
          wallHeight = 3.4f,
          facingSouth = true,
          primaryColor = floatArrayOf(0.90f, 0.76f, 0.46f),
          accentColor = floatArrayOf(0.76f, 0.48f, 0.22f),
          roofColor = floatArrayOf(0.66f, 0.44f, 0.20f),
          neonColor = floatArrayOf(1.0f, 0.78f, 0.24f),
          floors = 2,
          hasRooftop = true,
        ),
        HouseSpec(
          id = "india_house_agra",
          name = "Agra Marble Courtyard",
          subtitle = "Taj Plains · 2F Terrace",
          centerX = -72f,
          centerZ = -96f,
          width = 13f,
          depth = 10f,
          wallHeight = 3.4f,
          facingSouth = true,
          primaryColor = floatArrayOf(0.95f, 0.94f, 0.92f),
          accentColor = floatArrayOf(0.82f, 0.36f, 0.28f),
          roofColor = floatArrayOf(0.72f, 0.30f, 0.22f),
          neonColor = floatArrayOf(0.96f, 0.76f, 0.30f),
          floors = 2,
        ),
        HouseSpec(
          id = "india_house_delhi",
          name = "Delhi Central Manor",
          subtitle = "Capital Avenue · 2F + Rooftop",
          centerX = -6f,
          centerZ = -64f,
          width = 14f,
          depth = 10f,
          wallHeight = 3.4f,
          facingSouth = true,
          primaryColor = floatArrayOf(0.92f, 0.88f, 0.80f),
          accentColor = floatArrayOf(0.24f, 0.56f, 0.84f),
          roofColor = floatArrayOf(0.26f, 0.42f, 0.62f),
          neonColor = floatArrayOf(0.22f, 0.88f, 0.96f),
          floors = 2,
          hasRooftop = true,
        ),
        HouseSpec(
          id = "india_house_gujarat",
          name = "Gujarat River Villa",
          subtitle = "Saurashtra West · Ground Floor",
          centerX = -168f,
          centerZ = -24f,
          width = 12f,
          depth = 10f,
          wallHeight = 3.4f,
          facingSouth = true,
          primaryColor = floatArrayOf(0.94f, 0.90f, 0.80f),
          accentColor = floatArrayOf(0.88f, 0.46f, 0.22f),
          roofColor = floatArrayOf(0.76f, 0.28f, 0.18f),
          neonColor = floatArrayOf(0.98f, 0.72f, 0.24f),
          floors = 1,
        ),
        HouseSpec(
          id = "india_house_deccan",
          name = "Deccan Heritage House",
          subtitle = "Central Hub · 2F + Rooftop",
          centerX = -56f,
          centerZ = -2f,
          width = 14f,
          depth = 10f,
          wallHeight = 3.4f,
          facingSouth = false,
          primaryColor = floatArrayOf(0.94f, 0.88f, 0.76f),
          accentColor = floatArrayOf(0.24f, 0.74f, 0.56f),
          roofColor = floatArrayOf(0.68f, 0.26f, 0.20f),
          neonColor = floatArrayOf(0.28f, 0.94f, 0.72f),
          floors = 2,
          hasRooftop = true,
        ),
        HouseSpec(
          id = "india_house_odisha",
          name = "Odisha Coastal Villa",
          subtitle = "Konark Bay · Ground Floor",
          centerX = 36f,
          centerZ = -14f,
          width = 12f,
          depth = 10f,
          wallHeight = 3.4f,
          facingSouth = true,
          primaryColor = floatArrayOf(0.92f, 0.84f, 0.72f),
          accentColor = floatArrayOf(0.86f, 0.58f, 0.24f),
          roofColor = floatArrayOf(0.64f, 0.34f, 0.20f),
          neonColor = floatArrayOf(0.96f, 0.76f, 0.26f),
          floors = 1,
        ),
        HouseSpec(
          id = "india_house_kaziranga",
          name = "Kaziranga Ranger Lodge",
          subtitle = "Northeast Assam · 2F Lodge",
          centerX = 166f,
          centerZ = -72f,
          width = 13f,
          depth = 10f,
          wallHeight = 3.4f,
          facingSouth = true,
          primaryColor = floatArrayOf(0.88f, 0.84f, 0.72f),
          accentColor = floatArrayOf(0.22f, 0.68f, 0.34f),
          roofColor = floatArrayOf(0.22f, 0.46f, 0.28f),
          neonColor = floatArrayOf(0.32f, 0.92f, 0.56f),
          floors = 2,
        ),
        HouseSpec(
          id = "india_house_madurai",
          name = "Madurai Courtyard Home",
          subtitle = "Tamil Plains · 2F Overlook",
          centerX = -68f,
          centerZ = 106f,
          width = 13f,
          depth = 10f,
          wallHeight = 3.4f,
          facingSouth = true,
          primaryColor = floatArrayOf(0.95f, 0.92f, 0.84f),
          accentColor = floatArrayOf(0.32f, 0.64f, 0.88f),
          roofColor = floatArrayOf(0.26f, 0.46f, 0.66f),
          neonColor = floatArrayOf(0.28f, 0.88f, 0.96f),
          floors = 2,
        ),
        HouseSpec(
          id = "india_house_kanyakumari",
          name = "Kanyakumari Cape House",
          subtitle = "Southern Tip · Ground Floor",
          centerX = -68f,
          centerZ = 178f,
          width = 12f,
          depth = 10f,
          wallHeight = 3.4f,
          facingSouth = true,
          primaryColor = floatArrayOf(0.94f, 0.92f, 0.86f),
          accentColor = floatArrayOf(0.88f, 0.34f, 0.30f),
          roofColor = floatArrayOf(0.74f, 0.24f, 0.20f),
          neonColor = floatArrayOf(1.0f, 0.72f, 0.24f),
          floors = 1,
        ),
      )

    for (h in houses) {
      if (h.floors >= 2) {
        WorldBuilder.buildTwoStoryHouse(
          h = h,
          staticBoxes = staticBoxes,
          glassBoxes = glassBoxes,
          aabbs = aabbs,
          walkableFloors = walkableFloors,
        )
      } else {
        WorldBuilder.buildEnterableHouse(
          h = h,
          staticBoxes = staticBoxes,
          glassBoxes = glassBoxes,
          aabbs = aabbs,
          walkableFloors = walkableFloors,
        )
      }
    }

    // 6. 16 COLORFUL 3D REGIONAL HOUSES & ISLAND COTTAGES MATCHING THE INDIA MAP PHOTO
    buildRegionalVillageHouses(staticBoxes, glassBoxes, aabbs, gabledRoofs)

    // 7. REGIONAL INDIAN TREES (Himalayan Pines, Thar Acacias, Gangetic/Assam Trees, Coastal & Island Palms)
    populateIndiaTrees(trees)

    // 8. STREETLIGHTS ALONG MAJOR INDIA HIGHWAYS
    val warmLamp = floatArrayOf(1.0f, 0.86f, 0.56f)
    val cyanLamp = floatArrayOf(0.32f, 0.90f, 0.96f)
    val lightSpots =
      listOf(
        Triple(-48f, -104f, 0f),
        Triple(-26f, -96f, 90f),
        Triple(10f, -88f, 0f),
        Triple(-12f, -32f, 90f),
        Triple(-12f, 18f, 90f),
        Triple(-48f, -10f, 180f),
        Triple(-98f, 6f, 0f),
        Triple(-138f, -30f, 90f),
        Triple(48f, -46f, 180f),
        Triple(148f, -72f, 0f),
        Triple(-44f, 112f, 90f),
        Triple(-54f, 180f, 90f),
      )
    lightSpots.forEachIndexed { idx, (lx, lz, yaw) ->
      streetLights += StreetLightSpec(lx, lz, yaw, if (idx % 2 == 0) warmLamp else cyanLamp)
    }

    // 9. INDIA HIGHWAY TRAFFIC + PARKED REGIONAL VEHICLES
    val red = floatArrayOf(0.92f, 0.22f, 0.24f)
    val saffron = floatArrayOf(0.96f, 0.54f, 0.16f)
    val cyan = floatArrayOf(0.18f, 0.84f, 0.92f)
    val gold = floatArrayOf(0.96f, 0.78f, 0.22f)
    val white = floatArrayOf(0.94f, 0.95f, 0.97f)
    val emerald = floatArrayOf(0.18f, 0.78f, 0.46f)

    val bugattiBody = floatArrayOf(0.86f, 0.86f, 0.88f)
    val bugattiTrim = floatArrayOf(0.06f, 0.78f, 0.96f)
    val nissanBody = floatArrayOf(0.92f, 0.92f, 0.94f)
    val nissanTrim = floatArrayOf(0.92f, 0.18f, 0.22f)
    val bugattiGlb = "/2019_bugatti_divo.glb"
    val nissanGlb = "/2011_nissan_gt-r_gt1_sumo_power_gt_21.glb"

    val vehicleSpawns =
      listOf(
        VehicleSpawnSpec("india_car_central", "Bugatti Divo", -24f, 2f, 0.12f, bugattiBody, bugattiTrim, maxSpeed = 18.8f, accel = 13.8f, isAiTraffic = false, modelAssetPath = bugattiGlb),
        VehicleSpawnSpec("india_car_taj", "Nissan GT-R GT1", -36f, -106f, 1.4f, nissanBody, nissanTrim, maxSpeed = 18.8f, accel = 13.8f, isAiTraffic = false, modelAssetPath = nissanGlb),
        VehicleSpawnSpec("india_car_gate", "Bugatti Divo", 10f, -78f, -0.4f, bugattiBody, bugattiTrim, maxSpeed = 18.8f, accel = 13.8f, isAiTraffic = false, modelAssetPath = bugattiGlb),
        VehicleSpawnSpec("india_car_mumbai", "Nissan GT-R GT1", -114f, 22f, 0.3f, nissanBody, nissanTrim, maxSpeed = 18.8f, accel = 13.8f, isAiTraffic = false, modelAssetPath = nissanGlb),
        VehicleSpawnSpec("india_car_gujarat", "Bugatti Divo", -152f, -28f, 0.8f, bugattiBody, bugattiTrim, maxSpeed = 18.8f, accel = 13.8f, isAiTraffic = false, modelAssetPath = bugattiGlb),
        VehicleSpawnSpec("india_car_konark", "Nissan GT-R GT1", 48f, -24f, -0.6f, nissanBody, nissanTrim, maxSpeed = 18.8f, accel = 13.8f, isAiTraffic = false, modelAssetPath = nissanGlb),
        VehicleSpawnSpec("india_car_assam", "Bugatti Divo", 150f, -68f, 1.1f, bugattiBody, bugattiTrim, maxSpeed = 18.8f, accel = 13.8f, isAiTraffic = false, modelAssetPath = bugattiGlb),
        VehicleSpawnSpec("india_car_south", "Nissan GT-R GT1", -52f, 114f, 0.2f, nissanBody, nissanTrim, maxSpeed = 18.8f, accel = 13.8f, isAiTraffic = false, modelAssetPath = nissanGlb),
        VehicleSpawnSpec("india_ai_north_1", "Bugatti Divo", -48f, -118f, 1.57f, bugattiBody, bugattiTrim, maxSpeed = 18.8f, accel = 13.8f, isAiTraffic = false, modelAssetPath = bugattiGlb),
        VehicleSpawnSpec("india_ai_west_2", "Nissan GT-R GT1", -126f, -10f, 0f, nissanBody, nissanTrim, maxSpeed = 18.8f, accel = 13.8f, isAiTraffic = false, modelAssetPath = nissanGlb),
        VehicleSpawnSpec(
          id = "india_bugatti_divo",
          displayName = "Bugatti Divo",
          x = -16f,
          z = -2f,
          yawRad = 0.35f,
          bodyColor = bugattiBody,
          trimColor = bugattiTrim,
          maxSpeed = 18.8f,
          accel = 13.8f,
          isAiTraffic = false,
          modelAssetPath = bugattiGlb,
        ),
        VehicleSpawnSpec("india_ai_south_4", "Nissan GT-R GT1", -44f, 128f, 0.5f, nissanBody, nissanTrim, maxSpeed = 18.8f, accel = 13.8f, isAiTraffic = false, modelAssetPath = nissanGlb),
        VehicleSpawnSpec("india_city_cab", "Bugatti Divo", 96f, 41.8f, -1.57f, bugattiBody, bugattiTrim, maxSpeed = 18.8f, accel = 13.8f, isAiTraffic = false, modelAssetPath = bugattiGlb),
        VehicleSpawnSpec("india_city_sport", "Nissan GT-R GT1", 72f, 114.5f, 1.57f, nissanBody, nissanTrim, maxSpeed = 18.8f, accel = 13.8f, isAiTraffic = false, modelAssetPath = nissanGlb),
        VehicleSpawnSpec(
          id = "india_nissan_gtr",
          displayName = "Nissan GT-R GT1",
          x = 88f,
          z = 56f,
          yawRad = -0.35f,
          bodyColor = nissanBody,
          trimColor = nissanTrim,
          maxSpeed = 18.8f,
          accel = 13.8f,
          isAiTraffic = false,
          modelAssetPath = nissanGlb,
        ),
      )

    // 10. ARABIAN SEA & BAY OF BENGAL SPEEDBOATS (Mumbai Pier, Lakshadweep, Andaman & AI Cruisers)
    val boatSpawns =
      listOf(
        BoatSpawnSpec("india_boat_mumbai_1", "Gateway Jet", -149f, 6f, -1.57f, white, saffron, maxSpeed = 30f),
        BoatSpawnSpec("india_boat_mumbai_2", "Arabian Wave", -149f, 15f, -1.57f, cyan, gold, maxSpeed = 28f),
        BoatSpawnSpec("india_boat_lakshadweep", "Lakshadweep Skiff", -141f, 134f, 0.5f, emerald, white, maxSpeed = 28f),
        BoatSpawnSpec("india_boat_andaman", "Andaman Clipper", 156f, 148f, -0.8f, gold, red, maxSpeed = 29f),
        BoatSpawnSpec(
          id = "ai_india_arabian",
          displayName = "Arabian Sea Patrol",
          x = -196f,
          z = 56f,
          yawRad = 0f,
          hullColor = white,
          accentColor = cyan,
          maxSpeed = 14f,
          isAiCruise = true,
          routeRadiusX = 32f,
          routeRadiusZ = 56f,
          routePhase = 0.4f,
          routeCenterX = -212f,
          routeCenterZ = 60f,
        ),
        BoatSpawnSpec(
          id = "ai_india_bengal",
          displayName = "Bay of Bengal Cruiser",
          x = 162f,
          z = 34f,
          yawRad = 3.14f,
          hullColor = gold,
          accentColor = saffron,
          maxSpeed = 14f,
          isAiCruise = true,
          routeRadiusX = 24f,
          routeRadiusZ = 38f,
          routePhase = 2.1f,
          routeCenterX = 162f,
          routeCenterZ = 34f,
        ),
      )

    // 11. 19 BATTLE ROYALE BOTS ACROSS INDIAN CITIES & LANDMARKS (19 Bots + 1 Player = 20 Total Players)
    val pedestrianSpawns =
      listOf(
        PedestrianSpawnSpec("india_ped_kashmir", listOf(Pair(-66f, -166f), Pair(-50f, -166f), Pair(-50f, -176f), Pair(-66f, -176f)), floatArrayOf(0.88f, 0.34f, 0.28f), floatArrayOf(0.22f, 0.24f, 0.30f), appearance = CartoonPresets.ARCTIC_COMMANDO),
        PedestrianSpawnSpec("india_ped_taj", listOf(Pair(-58f, -108f), Pair(-38f, -108f), Pair(-38f, -124f), Pair(-58f, -124f)), floatArrayOf(0.96f, 0.94f, 0.88f), floatArrayOf(0.24f, 0.38f, 0.68f), appearance = CartoonPresets.LEAN_BUDDY_BLUE),
        PedestrianSpawnSpec("india_ped_delhi", listOf(Pair(8f, -82f), Pair(28f, -82f), Pair(28f, -94f), Pair(8f, -94f)), floatArrayOf(0.94f, 0.62f, 0.22f), floatArrayOf(0.22f, 0.24f, 0.28f), appearance = CartoonPresets.CHUBBY_SAFFRON),
        PedestrianSpawnSpec("india_ped_deccan_1", listOf(Pair(-32f, -4f), Pair(-12f, -4f), Pair(-12f, 16f), Pair(-32f, 16f)), floatArrayOf(0.24f, 0.72f, 0.54f), floatArrayOf(0.18f, 0.22f, 0.28f), appearance = CartoonPresets.LEAN_BUDDY_GOLD),
        PedestrianSpawnSpec("india_ped_market", listOf(Pair(-58f, 24f), Pair(-38f, 24f), Pair(-38f, 36f), Pair(-58f, 36f)), floatArrayOf(0.92f, 0.42f, 0.30f), floatArrayOf(0.26f, 0.24f, 0.22f), appearance = CartoonPresets.CHUBBY_EMERALD),
        PedestrianSpawnSpec("india_ped_mumbai", listOf(Pair(-118f, -2f), Pair(-102f, -2f), Pair(-102f, 22f), Pair(-118f, 22f)), floatArrayOf(0.22f, 0.62f, 0.90f), floatArrayOf(0.20f, 0.22f, 0.26f), appearance = CartoonPresets.CYBER_SHADOW, isBraveDefender = true),
        PedestrianSpawnSpec("india_ped_konark", listOf(Pair(46f, -44f), Pair(70f, -44f), Pair(70f, -24f), Pair(46f, -24f)), floatArrayOf(0.94f, 0.74f, 0.26f), floatArrayOf(0.24f, 0.20f, 0.22f), appearance = CartoonPresets.GOLD_STRIKER, isRivalFighter = true, rivalWeapon = WeaponType.SMG_MICRO, vestLevel = 3),
        PedestrianSpawnSpec("india_ped_assam", listOf(Pair(156f, -84f), Pair(182f, -84f), Pair(182f, -64f), Pair(156f, -64f)), floatArrayOf(0.22f, 0.66f, 0.34f), floatArrayOf(0.22f, 0.24f, 0.24f), appearance = CartoonPresets.DESERT_RANGER, isRivalFighter = true, rivalWeapon = WeaponType.ASSAULT_RIFLE, vestLevel = 3, helmetLevel = 3),
        PedestrianSpawnSpec("india_ped_south", listOf(Pair(-56f, 118f), Pair(-32f, 118f), Pair(-32f, 140f), Pair(-56f, 140f)), floatArrayOf(0.88f, 0.28f, 0.46f), floatArrayOf(0.20f, 0.22f, 0.28f), appearance = CartoonPresets.CHUBBY_CORAL, isRivalFighter = true, rivalWeapon = WeaponType.PISTOL_9MM, vestLevel = 3),
        PedestrianSpawnSpec("india_rival_thar", listOf(Pair(-126f, -124f), Pair(-108f, -124f), Pair(-108f, -100f), Pair(-126f, -100f)), floatArrayOf(0.88f, 0.22f, 0.26f), floatArrayOf(0.16f, 0.18f, 0.22f), appearance = CartoonPresets.BLAZE_RUNNER, isRivalFighter = true, rivalWeapon = WeaponType.SMG_MICRO, vestLevel = 3, helmetLevel = 3),
        PedestrianSpawnSpec("india_rival_unity", listOf(Pair(-158f, -52f), Pair(-136f, -52f), Pair(-136f, -32f), Pair(-158f, -32f)), floatArrayOf(0.88f, 0.22f, 0.26f), floatArrayOf(0.16f, 0.18f, 0.22f), appearance = CartoonPresets.CRIMSON_ASSASSIN, isRivalFighter = true, rivalWeapon = WeaponType.ASSAULT_RIFLE, vestLevel = 4, helmetLevel = 3),
        PedestrianSpawnSpec("india_rival_odisha", listOf(Pair(36f, -52f), Pair(56f, -52f), Pair(56f, -32f), Pair(36f, -32f)), floatArrayOf(0.88f, 0.22f, 0.26f), floatArrayOf(0.16f, 0.18f, 0.22f), appearance = CartoonPresets.ROYAL_PHANTOM, isRivalFighter = true, rivalWeapon = WeaponType.SHOTGUN, vestLevel = 3, helmetLevel = 3),
        PedestrianSpawnSpec("india_rival_cape", listOf(Pair(-64f, 186f), Pair(-44f, 186f), Pair(-44f, 206f), Pair(-64f, 206f)), floatArrayOf(0.88f, 0.22f, 0.26f), floatArrayOf(0.16f, 0.18f, 0.22f), appearance = CartoonPresets.COASTAL_CAPTAIN, isRivalFighter = true, rivalWeapon = WeaponType.SNIPER_RIFLE, vestLevel = 4, helmetLevel = 4),
        PedestrianSpawnSpec("india_rival_jaipur", listOf(Pair(-132f, -142f), Pair(-112f, -142f), Pair(-112f, -122f), Pair(-132f, -122f)), floatArrayOf(0.92f, 0.56f, 0.18f), floatArrayOf(0.20f, 0.22f, 0.26f), appearance = CartoonPresets.GOLD_STRIKER, isRivalFighter = true, rivalWeapon = WeaponType.SMG_MICRO, vestLevel = 3, helmetLevel = 3),
        PedestrianSpawnSpec("india_rival_kashmir_peak", listOf(Pair(-62f, -196f), Pair(-42f, -196f), Pair(-42f, -180f), Pair(-62f, -180f)), floatArrayOf(0.84f, 0.90f, 0.96f), floatArrayOf(0.18f, 0.22f, 0.28f), appearance = CartoonPresets.ARCTIC_COMMANDO, isRivalFighter = true, rivalWeapon = WeaponType.SNIPER_RIFLE, vestLevel = 4, helmetLevel = 3),
        PedestrianSpawnSpec("india_rival_bengaluru", listOf(Pair(-56f, 96f), Pair(-34f, 96f), Pair(-34f, 114f), Pair(-56f, 114f)), floatArrayOf(0.24f, 0.78f, 0.92f), floatArrayOf(0.18f, 0.20f, 0.26f), appearance = CartoonPresets.ATHLETIC_MINT, isRivalFighter = true, rivalWeapon = WeaponType.ASSAULT_RIFLE, vestLevel = 3, helmetLevel = 3),
        PedestrianSpawnSpec("india_rival_lucknow", listOf(Pair(10f, -14f), Pair(30f, -14f), Pair(30f, 10f), Pair(10f, 10f)), floatArrayOf(0.72f, 0.34f, 0.90f), floatArrayOf(0.20f, 0.22f, 0.28f), appearance = CartoonPresets.CHUBBY_PURPLE, isRivalFighter = true, rivalWeapon = WeaponType.SHOTGUN, vestLevel = 3),
        PedestrianSpawnSpec("india_rival_lakshadweep", listOf(Pair(-178f, 116f), Pair(-162f, 116f), Pair(-162f, 134f), Pair(-178f, 134f)), floatArrayOf(0.20f, 0.84f, 0.68f), floatArrayOf(0.18f, 0.22f, 0.26f), appearance = CartoonPresets.COASTAL_CAPTAIN, isRivalFighter = true, rivalWeapon = WeaponType.SMG_MICRO, vestLevel = 3),
        PedestrianSpawnSpec("india_rival_andaman", listOf(Pair(156f, 126f), Pair(176f, 126f), Pair(176f, 146f), Pair(156f, 146f)), floatArrayOf(0.92f, 0.36f, 0.26f), floatArrayOf(0.22f, 0.20f, 0.24f), appearance = CartoonPresets.BLAZE_RUNNER, isRivalFighter = true, rivalWeapon = WeaponType.ASSAULT_RIFLE, vestLevel = 3, helmetLevel = 4),
      )

    val roadLoop =
      listOf(
        Pair(-48f, -118f),
        Pair(18f, -88f),
        Pair(58f, -34f),
        Pair(-6f, 68f),
        Pair(-44f, 128f),
        Pair(-96f, 58f),
        Pair(-116f, 10f),
        Pair(-146f, -42f),
        Pair(-118f, -112f),
      )

    val forestTrees =
      ForestScatterBuilder.scatterForestTrees(
        mapId = GameMapId.INDIA,
        houses = houses,
        glbBuildings = glbBuildings,
        aabbs = aabbs,
        circles = circles,
        waterfalls = waterfalls,
        vehicleSpawns = vehicleSpawns,
        playerSpawnX = -18f,
        playerSpawnZ = 8f,
        gunShopCenter = Pair(-48f, -22f),
        policeCenter = Pair(-12f, 42f),
        marketCenter = Pair(-48f, 30f),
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
      playerSpawnX = -18f,
      playerSpawnZ = 8f,
      playerSpawnYaw = 0f,
      gunShopCenter = Pair(-48f, -22f),
      gunShopBuyPos = Pair(-48f, -16.8f),
      waterfalls = waterfalls,
      marketStalls = marketStalls,
      railwayLoopWaypoints = emptyList(),
      marketBotRoutes = emptyList(),
      marketCenter = Pair(-48f, 30f),
      waterfallCenter = Pair(-42f, -164f),
      atollCenter = Pair(-172f, 124f),
      gabledRoofs = gabledRoofs,
      boulders = boulders,
      windTurbines = windTurbines,
      domes = domes,
      policeStationCenter = Pair(-12f, 42f),
      interactiveDoors = interactiveDoors,
      policeStationSpawnPos = Pair(-12f, 27f),
      glbBuildings = glbBuildings,
      forestTrees = forestTrees,
    )
  }

  private fun buildBharatProduceMarket(
    staticBoxes: MutableList<PropBoxSpec>,
    aabbs: MutableList<AabbCollider>,
    walkableFloors: MutableList<WalkableFloorSpec>,
  ): List<MarketStallSpec> {
    val cx = -48f
    val cz = 30f
    staticBoxes += PropBoxSpec(cx, 0.08f, cz, 18f, 0.14f, 14f, floatArrayOf(0.76f, 0.70f, 0.60f), MaterialSurface.TILE, castShadow = false)
    walkableFloors += WalkableFloorSpec(cx - 9f, cz - 7f, cx + 9f, cz + 7f, 0.15f, tag = "Bharat Spice Bazaar")

    val specs =
      listOf(
        MarketStallSpec("in_stall_veg", "Fresh Sabzi Mandi", MarketStallKind.VEGETABLES, cx - 5.2f, cz - 3.6f, cx - 5.2f, cz - 1.2f, 0f),
        MarketStallSpec("in_stall_fruit", "Mango & Fruit Stall", MarketStallKind.FRUITS, cx, cz - 3.6f, cx, cz - 1.2f, 0f),
        MarketStallSpec("in_stall_spice", "Indian Masala Bazaar", MarketStallKind.SPICES, cx + 5.2f, cz - 3.6f, cx + 5.2f, cz - 1.2f, 0f),
        MarketStallSpec("in_stall_bakery", "Tandoor Bakery", MarketStallKind.BAKERY, cx - 5.2f, cz + 3.6f, cx - 5.2f, cz + 1.2f, 180f),
        MarketStallSpec("in_stall_pottery", "Terracotta Craft", MarketStallKind.POTTERY, cx, cz + 3.6f, cx, cz + 1.2f, 180f),
        MarketStallSpec("in_stall_cloth", "Silk & Handloom", MarketStallKind.TEXTILES, cx + 5.2f, cz + 3.6f, cx + 5.2f, cz + 1.2f, 180f),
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

  private fun buildRegionalVillageHouses(
    staticBoxes: MutableList<PropBoxSpec>,
    glassBoxes: MutableList<PropBoxSpec>,
    aabbs: MutableList<AabbCollider>,
    gabledRoofs: MutableList<GabledRoofSpec>,
  ) {
    val cream = floatArrayOf(0.95f, 0.92f, 0.85f)
    val warmSand = floatArrayOf(0.92f, 0.84f, 0.68f)
    val redRoof = floatArrayOf(0.84f, 0.26f, 0.20f)
    val blueRoof = floatArrayOf(0.24f, 0.54f, 0.86f)
    val orangeRoof = floatArrayOf(0.92f, 0.48f, 0.18f)
    val doorWood = floatArrayOf(0.44f, 0.26f, 0.16f)
    val winGlass = floatArrayOf(0.58f, 0.86f, 0.98f)

    data class Cottage(val x: Float, val z: Float, val w: Float, val d: Float, val h: Float, val wall: FloatArray, val roof: FloatArray, val tag: String)

    val cottages =
      listOf(
        Cottage(-96f, -86f, 6.4f, 5.2f, 3.0f, warmSand, orangeRoof, "Rajasthan Village House"),
        Cottage(-24f, -82f, 6.8f, 5.4f, 3.2f, cream, redRoof, "Awadh Courtyard House"),
        Cottage(36f, -72f, 6.2f, 5.0f, 3.0f, cream, blueRoof, "Bihar Town House"),
        Cottage(-82f, -40f, 6.8f, 5.2f, 3.1f, cream, redRoof, "Malwa Bungalow"),
        Cottage(8f, -24f, 7.0f, 5.4f, 3.2f, cream, blueRoof, "Bhopal Villa"),
        Cottage(-36f, 48f, 6.6f, 5.2f, 3.0f, warmSand, redRoof, "Deccan Town House"),
        Cottage(18f, 28f, 6.4f, 5.0f, 3.0f, cream, orangeRoof, "Chhattisgarh Cottage"),
        Cottage(-86f, 46f, 6.6f, 5.2f, 3.1f, cream, blueRoof, "Pune Hillside House"),
        Cottage(-40f, 84f, 6.4f, 5.0f, 3.0f, warmSand, redRoof, "Hyderabad Villa"),
        Cottage(-186f, -38f, 6.0f, 4.8f, 2.9f, cream, redRoof, "Kutch Coastal House"),
        Cottage(152f, -52f, 6.4f, 5.0f, 3.0f, cream, orangeRoof, "Assam Bamboo House"),
        Cottage(196f, -66f, 6.2f, 5.0f, 3.0f, warmSand, redRoof, "Dibrugarh Villa"),
        // Lakshadweep Islands Houses
        Cottage(-172f, 124f, 5.4f, 4.4f, 2.7f, cream, orangeRoof, "Lakshadweep Lagoon House"),
        Cottage(-156f, 142f, 5.0f, 4.2f, 2.6f, warmSand, blueRoof, "Minicoy Coral Cottage"),
        // Andaman & Nicobar Islands Houses
        Cottage(176f, 112f, 5.6f, 4.4f, 2.8f, cream, redRoof, "Port Blair Island House"),
        Cottage(186f, 152f, 5.2f, 4.2f, 2.7f, warmSand, blueRoof, "Havelock Beach Villa"),
      )

    for (c in cottages) {
      val baseY = TerrainHeightfield.elevationAt(c.x, c.z)
      // Raised foundation pad + main house walls
      staticBoxes += PropBoxSpec(c.x, baseY + 0.18f, c.z, c.w + 0.8f, 0.36f, c.d + 0.8f, floatArrayOf(0.68f, 0.64f, 0.58f), MaterialSurface.TILE)
      val bodyBase = baseY + 0.37f
      staticBoxes += PropBoxSpec(c.x, bodyBase + c.h * 0.5f, c.z, c.w, c.h, c.d, c.wall, MaterialSurface.STUCCO)
      aabbs += AabbCollider(c.x - c.w * 0.5f, c.z - c.d * 0.5f, c.x + c.w * 0.5f, c.z + c.d * 0.5f, baseY, bodyBase + c.h + 2.2f, c.tag)
      // Door & front windows (offset +0.06m proud of front face)
      staticBoxes += PropBoxSpec(c.x, bodyBase + 1.05f, c.z + c.d * 0.5f + 0.06f, 1.3f, 2.05f, 0.12f, doorWood, MaterialSurface.WOOD)
      glassBoxes += PropBoxSpec(c.x - c.w * 0.28f, bodyBase + 1.55f, c.z + c.d * 0.5f + 0.06f, 1.1f, 0.95f, 0.10f, winGlass, MaterialSurface.GLASS, castShadow = false)
      glassBoxes += PropBoxSpec(c.x + c.w * 0.28f, bodyBase + 1.55f, c.z + c.d * 0.5f + 0.06f, 1.1f, 0.95f, 0.10f, winGlass, MaterialSurface.GLASS, castShadow = false)
      gabledRoofs += GabledRoofSpec(c.x, bodyBase + c.h + 0.02f, c.z, c.w + 0.9f, 1.9f, c.d + 0.9f, color = c.roof, surface = MaterialSurface.WOOD)
    }
  }

  private fun populateIndiaTrees(trees: MutableList<TreeSpec>) {
    // 1. Kashmir & Himalayan Ridge Pine Conifer Forests
    val kashmirPines =
      listOf(
        Pair(-42f, -190f), Pair(-74f, -184f), Pair(-84f, -172f), Pair(-36f, -172f),
        Pair(-46f, -156f), Pair(-66f, -148f), Pair(-82f, -144f), Pair(-28f, -162f),
        Pair(-52f, -206f), Pair(-68f, -198f), Pair(-24f, -142f), Pair(12f, -118f),
      )
    kashmirPines.forEachIndexed { idx, (tx, tz) ->
      trees += TreeSpec(tx, tz, 6.4f + (idx % 3) * 1.1f, idx * 37f, TreeKind.PINE_CONIFER)
    }

    // 2. Thar, Malwa & Deccan Acacia / Savanna Trees
    val acaciaSpots =
      listOf(
        Pair(-104f, -126f), Pair(-146f, -108f), Pair(-102f, -84f), Pair(-144f, -68f),
        Pair(-84f, -62f), Pair(-64f, -44f), Pair(-28f, -44f), Pair(8f, -38f),
        Pair(-94f, -12f), Pair(-30f, 52f), Pair(-8f, 68f), Pair(-66f, 62f),
        Pair(-72f, 22f), Pair(-30f, -12f),
      )
    acaciaSpots.forEachIndexed { idx, (tx, tz) ->
      trees += TreeSpec(tx, tz, 5.4f + (idx % 2) * 0.9f, idx * 43f, TreeKind.CYPRESS_ACACIA)
    }

    // 3. Gangetic Plains, Assam Jungle, Deccan & South Hillsides (Olive Broadleaf Trees)
    val shadeSpots =
      listOf(
        Pair(-34f, -126f), Pair(-64f, -126f), Pair(-10f, -110f), Pair(36f, -94f),
        Pair(42f, -48f), Pair(66f, -54f), Pair(142f, -86f), Pair(152f, -94f),
        Pair(182f, -98f), Pair(202f, -72f), Pair(196f, -98f), Pair(176f, -48f),
        Pair(152f, -32f), Pair(172f, -26f), Pair(-16f, 92f), Pair(-30f, 144f),
        Pair(-58f, 144f), Pair(-82f, 118f), Pair(-40f, 168f), Pair(-74f, 162f),
        Pair(26f, -56f), Pair(-10f, 22f), Pair(-80f, 74f), Pair(-28f, 96f),
      )
    shadeSpots.forEachIndexed { idx, (tx, tz) ->
      trees += TreeSpec(tx, tz, 5.8f + (idx % 3) * 0.95f, idx * 51f, TreeKind.TROPICAL_SHADE)
    }

    // 4. Coastal Beaches + Konkan/Malabar + Lakshadweep & Andaman-Nicobar Coconut Palms
    val palmSpots =
      listOf(
        Pair(-184f, -44f), Pair(-174f, -16f), Pair(-124f, -4f), Pair(-114f, 26f),
        Pair(-94f, 76f), Pair(-62f, 212f), Pair(-44f, 210f), Pair(52f, -16f),
        Pair(-108f, 44f), Pair(-86f, 102f), Pair(-72f, 144f), Pair(24f, -12f),
        Pair(-164f, -58f), Pair(-134f, -20f),
        // Lakshadweep Palms
        Pair(-178f, 118f), Pair(-164f, 130f), Pair(-150f, 148f), Pair(-184f, 142f),
        // Andaman & Nicobar Palms
        Pair(182f, 108f), Pair(164f, 136f), Pair(192f, 148f), Pair(172f, 176f), Pair(192f, 196f),
      )
    palmSpots.forEachIndexed { idx, (tx, tz) ->
      trees += TreeSpec(tx, tz, 6.6f + (idx % 3) * 0.8f, idx * 63f, TreeKind.PALM)
    }
  }
}

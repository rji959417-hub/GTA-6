package com.example.game.world

import com.example.game.gl.BuildingGlbGpuModel
import com.example.game.gl.VehicleGlbGpuModel
import com.example.game.state.GameMapId
import com.example.game.state.WeaponType

/**
 * Builds the dedicated **City Mini Map** featuring ONLY the user's two architectural `.glb` packs
 * placed at two completely separate, non-overlapping locations with zero self-added procedural
 * houses, walls, doors, props, or clutter:
 * - **West Zone (`LOW POLY CITY`)**: `low_poly_city_v2.glb` centered at `(-190, 0)`, span `420m`
 *   (`X = [-400, +20]`, `Z = [-208.2, +208.2]`), road surface grounded flush at `y = +0.03m`.
 * - **East Zone (`15 BUILDING TOWN`)**: `pack_-_low_poly_-_15_building.glb` centered at `(+200, 0)`,
 *   span `224m` (`X = [+101, +299]`, `Z = [-112, +112]`), ground floor flush at `y = +0.03m`.
 *
 * The two zones are separated by a clean `81m` open boulevard gap (`X = +20` to `X = +101`) and
 * use open, non-blocking traversal with double-sided interior rendering so players can walk freely
 * through all streets, courtyards, and inside/out of buildings.
 */
object CityMiniWorldBuilder {
  const val LOW_POLY_CITY_CENTER_X = -190f
  const val LOW_POLY_CITY_CENTER_Z = 0f
  const val LOW_POLY_CITY_SPAN_METERS = BuildingGlbGpuModel.TARGET_LOW_POLY_CITY_V2_SPAN_METERS

  const val FIFTEEN_BUILDING_CENTER_X = 200f
  const val FIFTEEN_BUILDING_CENTER_Z = 0f
  const val FIFTEEN_BUILDING_SPAN_METERS = BuildingGlbGpuModel.TARGET_PACK_15_BUILDING_SPAN_METERS

  fun build(): WorldData {
    TerrainHeightfield.activeMap = GameMapId.CITY_MINI

    val glbBuildings =
      listOf(
        GlbBuildingSpec(
          id = "city_mini_low_poly_city_v2",
          name = "Low Poly City",
          assetPath = BuildingGlbGpuModel.LOW_POLY_CITY_V2_GLB_ASSET,
          x = LOW_POLY_CITY_CENTER_X,
          // Road top surface sits ~0.50m above normalized minY at 420m span -> sink by -0.47m so road sits flush at +0.03m
          y = -0.47f,
          z = LOW_POLY_CITY_CENTER_Z,
          yawDeg = 0f,
          targetMaxHorizontalMeters = LOW_POLY_CITY_SPAN_METERS,
        ),
        GlbBuildingSpec(
          id = "city_mini_pack_15_building",
          name = "15 Building Town",
          assetPath = BuildingGlbGpuModel.PACK_15_BUILDING_GLB_ASSET,
          x = FIFTEEN_BUILDING_CENTER_X,
          // Ground floor & street slabs sit at normalized Y = 0.0 -> lift +0.03m above flat terrain to prevent z-fighting
          y = 0.03f,
          z = FIFTEEN_BUILDING_CENTER_Z,
          yawDeg = 0f,
          targetMaxHorizontalMeters = FIFTEEN_BUILDING_SPAN_METERS,
        ),
      )

    // Drivable Bugatti Divo & Nissan GT-R GT1 parked along open roads outside both zones for quick travel
    val bugattiGlb = VehicleGlbGpuModel.BUGATTI_DIVO_GLB_ASSET
    val nissanGlb = VehicleGlbGpuModel.NISSAN_GTR_GLB_ASSET
    val bugattiBody = floatArrayOf(0.08f, 0.34f, 0.78f)
    val bugattiTrim = floatArrayOf(0.14f, 0.16f, 0.22f)
    val nissanBody = floatArrayOf(0.92f, 0.94f, 0.96f)
    val nissanTrim = floatArrayOf(0.86f, 0.14f, 0.18f)

    val vehicleSpawns =
      listOf(
        VehicleSpawnSpec(
          id = "city_mini_bugatti_center",
          displayName = "Bugatti Divo",
          x = 40f,
          z = -8f,
          yawRad = -1.57f,
          bodyColor = bugattiBody,
          trimColor = bugattiTrim,
          maxSpeed = 20.5f,
          accel = 14.5f,
          isAiTraffic = false,
          modelAssetPath = bugattiGlb,
        ),
        VehicleSpawnSpec(
          id = "city_mini_nissan_center",
          displayName = "Nissan GT-R GT1",
          x = 80f,
          z = 8f,
          yawRad = 1.57f,
          bodyColor = nissanBody,
          trimColor = nissanTrim,
          maxSpeed = 19.8f,
          accel = 14.2f,
          isAiTraffic = false,
          modelAssetPath = nissanGlb,
        ),
        VehicleSpawnSpec(
          id = "city_mini_bugatti_west",
          displayName = "Bugatti Divo",
          x = -190f,
          z = -12f,
          yawRad = 0f,
          bodyColor = bugattiBody,
          trimColor = bugattiTrim,
          maxSpeed = 20.5f,
          accel = 14.5f,
          isAiTraffic = false,
          modelAssetPath = bugattiGlb,
        ),
        VehicleSpawnSpec(
          id = "city_mini_nissan_east",
          displayName = "Nissan GT-R GT1",
          x = 200f,
          z = 12f,
          yawRad = 3.14f,
          bodyColor = nissanBody,
          trimColor = nissanTrim,
          maxSpeed = 19.8f,
          accel = 14.2f,
          isAiTraffic = false,
          modelAssetPath = nissanGlb,
        ),
      )

    // Patrol & Battle Royale rival bots spread across BOTH separate 2x zones
    val pedestrianSpawns =
      listOf(
        PedestrianSpawnSpec(
          id = "cm_bot_west_1",
          waypoints = listOf(Pair(-280f, -90f), Pair(-110f, -90f), Pair(-110f, -10f), Pair(-280f, -10f)),
          shirtColor = floatArrayOf(0.88f, 0.24f, 0.28f),
          pantsColor = floatArrayOf(0.18f, 0.20f, 0.26f),
          appearance = CartoonPresets.BLAZE_RUNNER,
          isRivalFighter = true,
          rivalWeapon = WeaponType.ASSAULT_RIFLE,
          vestLevel = 3,
          helmetLevel = 3,
        ),
        PedestrianSpawnSpec(
          id = "cm_bot_west_2",
          waypoints = listOf(Pair(-310f, 70f), Pair(-90f, 70f), Pair(-90f, 130f), Pair(-310f, 130f)),
          shirtColor = floatArrayOf(0.22f, 0.68f, 0.88f),
          pantsColor = floatArrayOf(0.18f, 0.20f, 0.26f),
          appearance = CartoonPresets.CYBER_SHADOW,
          isRivalFighter = true,
          rivalWeapon = WeaponType.SMG_MICRO,
          vestLevel = 3,
        ),
        PedestrianSpawnSpec(
          id = "cm_bot_west_3",
          waypoints = listOf(Pair(-220f, -150f), Pair(-60f, -150f), Pair(-60f, -70f), Pair(-220f, -70f)),
          shirtColor = floatArrayOf(0.92f, 0.68f, 0.20f),
          pantsColor = floatArrayOf(0.20f, 0.22f, 0.28f),
          appearance = CartoonPresets.GOLD_STRIKER,
          isRivalFighter = true,
          rivalWeapon = WeaponType.SHOTGUN,
          vestLevel = 3,
          helmetLevel = 3,
        ),
        PedestrianSpawnSpec(
          id = "cm_bot_west_4",
          waypoints = listOf(Pair(-340f, -30f), Pair(-190f, -30f), Pair(-190f, 50f), Pair(-340f, 50f)),
          shirtColor = floatArrayOf(0.24f, 0.78f, 0.56f),
          pantsColor = floatArrayOf(0.18f, 0.20f, 0.26f),
          appearance = CartoonPresets.ATHLETIC_MINT,
          isRivalFighter = true,
          rivalWeapon = WeaponType.PISTOL_9MM,
        ),
        PedestrianSpawnSpec(
          id = "cm_bot_east_1",
          waypoints = listOf(Pair(130f, -68f), Pair(265f, -68f), Pair(265f, -12f), Pair(130f, -12f)),
          shirtColor = floatArrayOf(0.88f, 0.24f, 0.28f),
          pantsColor = floatArrayOf(0.18f, 0.20f, 0.26f),
          appearance = CartoonPresets.CRIMSON_ASSASSIN,
          isRivalFighter = true,
          rivalWeapon = WeaponType.ASSAULT_RIFLE,
          vestLevel = 4,
          helmetLevel = 3,
        ),
        PedestrianSpawnSpec(
          id = "cm_bot_east_2",
          waypoints = listOf(Pair(125f, 28f), Pair(270f, 28f), Pair(270f, 84f), Pair(125f, 84f)),
          shirtColor = floatArrayOf(0.68f, 0.34f, 0.90f),
          pantsColor = floatArrayOf(0.20f, 0.22f, 0.28f),
          appearance = CartoonPresets.ROYAL_PHANTOM,
          isRivalFighter = true,
          rivalWeapon = WeaponType.SNIPER_RIFLE,
          vestLevel = 3,
          helmetLevel = 4,
        ),
        PedestrianSpawnSpec(
          id = "cm_bot_east_3",
          waypoints = listOf(Pair(162f, -88f), Pair(236f, -88f), Pair(236f, 68f), Pair(162f, 68f)),
          shirtColor = floatArrayOf(0.94f, 0.52f, 0.20f),
          pantsColor = floatArrayOf(0.20f, 0.22f, 0.26f),
          appearance = CartoonPresets.DESERT_RANGER,
          isRivalFighter = true,
          rivalWeapon = WeaponType.SMG_MICRO,
          vestLevel = 3,
        ),
        PedestrianSpawnSpec(
          id = "cm_bot_east_4",
          waypoints = listOf(Pair(120f, -36f), Pair(278f, -36f), Pair(278f, 36f), Pair(120f, 36f)),
          shirtColor = floatArrayOf(0.84f, 0.90f, 0.96f),
          pantsColor = floatArrayOf(0.18f, 0.22f, 0.28f),
          appearance = CartoonPresets.ARCTIC_COMMANDO,
          isRivalFighter = true,
          rivalWeapon = WeaponType.SHOTGUN,
          vestLevel = 3,
          helmetLevel = 3,
        ),
        PedestrianSpawnSpec(
          id = "cm_bot_connector",
          waypoints = listOf(Pair(24f, -24f), Pair(96f, -24f), Pair(96f, 24f), Pair(24f, 24f)),
          shirtColor = floatArrayOf(0.28f, 0.72f, 0.88f),
          pantsColor = floatArrayOf(0.18f, 0.22f, 0.28f),
          appearance = CartoonPresets.COASTAL_CAPTAIN,
          isRivalFighter = true,
          rivalWeapon = WeaponType.ASSAULT_RIFLE,
          vestLevel = 3,
        ),
      )

    val connectorLoop =
      listOf(
        Pair(-190f, 0f),
        Pair(20f, 0f),
        Pair(101f, 0f),
        Pair(200f, 0f),
      )

    return WorldData(
      houses = emptyList(),
      trees = emptyList(),
      streetLights = emptyList(),
      staticBoxes = emptyList(),
      staticCylinders = emptyList(),
      glassBoxes = emptyList(),
      aabbColliders = emptyList(),
      circleColliders = emptyList(),
      orientedBoxColliders = emptyList(),
      walkableFloors = emptyList(),
      vehicleSpawns = vehicleSpawns,
      boatSpawns = emptyList(),
      roadLoopWaypointsOuter = connectorLoop,
      roadLoopWaypointsInner = connectorLoop,
      roadLoopWaypointsUptown = connectorLoop,
      roadLoopWaypointsTown = connectorLoop,
      pedestrianSpawns = pedestrianSpawns,
      // Spawn on the clean central boulevard looking toward Low Poly City with 15 Building Town behind/East
      playerSpawnX = 60f,
      playerSpawnZ = 0f,
      playerSpawnYaw = -1.57f,
      gunShopCenter = Pair(9999f, 9999f),
      gunShopBuyPos = Pair(9999f, 9999f),
      waterfalls = emptyList(),
      marketStalls = emptyList(),
      railwayLoopWaypoints = emptyList(),
      marketBotRoutes = emptyList(),
      marketCenter = Pair(LOW_POLY_CITY_CENTER_X, LOW_POLY_CITY_CENTER_Z),
      waterfallCenter = Pair(FIFTEEN_BUILDING_CENTER_X, FIFTEEN_BUILDING_CENTER_Z),
      atollCenter = Pair(60f, 0f),
      gabledRoofs = emptyList(),
      boulders = emptyList(),
      windTurbines = emptyList(),
      domes = emptyList(),
      glbBuildings = glbBuildings,
      interactiveDoors = emptyList(),
      policeStationCenter = Pair(9999f, 9999f),
      policeStationSpawnPos = Pair(60f, 0f),
    )
  }
}

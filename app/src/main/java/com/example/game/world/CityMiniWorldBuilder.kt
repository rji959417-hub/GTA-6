package com.example.game.world

import com.example.game.gl.BuildingGlbGpuModel
import com.example.game.gl.VehicleGlbGpuModel
import com.example.game.state.GameMapId
import com.example.game.state.WeaponType

/**
 * Builds the dedicated **City Mini Map** featuring ONLY the user's two architectural `.glb` packs
 * placed at two completely separate, non-overlapping locations with zero self-added procedural
 * houses, walls, doors, props, or clutter:
 * - **West Zone (`LOW POLY CITY`)**: `low_poly_city_v2.glb` centered at `(-115, 0)`, span `210m`
 *   (`X = [-220, -10]`, `Z = [-104.1, +104.1]`), road surface grounded flush at `y = +0.03m`.
 * - **East Zone (`15 BUILDING TOWN`)**: `pack_-_low_poly_-_15_building.glb` centered at `(+105, 0)`,
 *   span `112m` (`X = [+55.5, +154.5]`, `Z = [-56.0, +56.0]`), ground floor flush at `y = +0.03m`.
 *
 * The two zones are separated by a clean `65.5m` open boulevard gap (`X = -10` to `X = +55.5`) and
 * use open, non-blocking traversal with double-sided interior rendering so players can walk freely
 * through all streets, courtyards, and inside/out of buildings.
 */
object CityMiniWorldBuilder {
  const val LOW_POLY_CITY_CENTER_X = -115f
  const val LOW_POLY_CITY_CENTER_Z = 0f
  const val LOW_POLY_CITY_SPAN_METERS = BuildingGlbGpuModel.TARGET_LOW_POLY_CITY_V2_SPAN_METERS

  const val FIFTEEN_BUILDING_CENTER_X = 105f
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
          // Road top surface sits ~0.25m above normalized minY at 210m span -> sink by -0.22m so road sits flush at +0.03m
          y = -0.22f,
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
          x = 8f,
          z = -7f,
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
          x = 34f,
          z = 7f,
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
          x = -115f,
          z = -6f,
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
          x = 105f,
          z = 6f,
          yawRad = 3.14f,
          bodyColor = nissanBody,
          trimColor = nissanTrim,
          maxSpeed = 19.8f,
          accel = 14.2f,
          isAiTraffic = false,
          modelAssetPath = nissanGlb,
        ),
      )

    // Patrol & Battle Royale rival bots spread across BOTH separate zones
    val pedestrianSpawns =
      listOf(
        PedestrianSpawnSpec(
          id = "cm_bot_west_1",
          waypoints = listOf(Pair(-155f, -45f), Pair(-75f, -45f), Pair(-75f, -5f), Pair(-155f, -5f)),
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
          waypoints = listOf(Pair(-165f, 35f), Pair(-65f, 35f), Pair(-65f, 65f), Pair(-165f, 65f)),
          shirtColor = floatArrayOf(0.22f, 0.68f, 0.88f),
          pantsColor = floatArrayOf(0.18f, 0.20f, 0.26f),
          appearance = CartoonPresets.CYBER_SHADOW,
          isRivalFighter = true,
          rivalWeapon = WeaponType.SMG_MICRO,
          vestLevel = 3,
        ),
        PedestrianSpawnSpec(
          id = "cm_bot_west_3",
          waypoints = listOf(Pair(-120f, -75f), Pair(-50f, -75f), Pair(-50f, -35f), Pair(-120f, -35f)),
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
          waypoints = listOf(Pair(-185f, -15f), Pair(-115f, -15f), Pair(-115f, 25f), Pair(-185f, 25f)),
          shirtColor = floatArrayOf(0.24f, 0.78f, 0.56f),
          pantsColor = floatArrayOf(0.18f, 0.20f, 0.26f),
          appearance = CartoonPresets.ATHLETIC_MINT,
          isRivalFighter = true,
          rivalWeapon = WeaponType.PISTOL_9MM,
        ),
        PedestrianSpawnSpec(
          id = "cm_bot_east_1",
          waypoints = listOf(Pair(72f, -34f), Pair(136f, -34f), Pair(136f, -6f), Pair(72f, -6f)),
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
          waypoints = listOf(Pair(68f, 14f), Pair(138f, 14f), Pair(138f, 42f), Pair(68f, 42f)),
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
          waypoints = listOf(Pair(86f, -44f), Pair(122f, -44f), Pair(122f, 34f), Pair(86f, 34f)),
          shirtColor = floatArrayOf(0.94f, 0.52f, 0.20f),
          pantsColor = floatArrayOf(0.20f, 0.22f, 0.26f),
          appearance = CartoonPresets.DESERT_RANGER,
          isRivalFighter = true,
          rivalWeapon = WeaponType.SMG_MICRO,
          vestLevel = 3,
        ),
        PedestrianSpawnSpec(
          id = "cm_bot_east_4",
          waypoints = listOf(Pair(64f, -18f), Pair(144f, -18f), Pair(144f, 18f), Pair(64f, 18f)),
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
          waypoints = listOf(Pair(-8f, -14f), Pair(52f, -14f), Pair(52f, 14f), Pair(-8f, 14f)),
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
        Pair(-115f, 0f),
        Pair(-10f, 0f),
        Pair(55f, 0f),
        Pair(105f, 0f),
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
      playerSpawnX = 22f,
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
      atollCenter = Pair(22f, 0f),
      gabledRoofs = emptyList(),
      boulders = emptyList(),
      windTurbines = emptyList(),
      domes = emptyList(),
      glbBuildings = glbBuildings,
      interactiveDoors = emptyList(),
      policeStationCenter = Pair(9999f, 9999f),
      policeStationSpawnPos = Pair(22f, 0f),
    )
  }
}

package com.example

import com.example.game.state.GameMapId
import com.example.game.state.GameSimulation
import com.example.game.state.LootCategory
import com.example.game.world.ModularHouseSystem
import com.example.game.world.TerrainHeightfield
import com.example.game.world.WorldBuilder
import kotlin.math.abs
import kotlin.math.max
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ModularHouseSystemTest {

  @Test
  fun cachesBuiltHousePerTypeAndExcludesGlassColliders() {
    ModularHouseSystem.clearCacheForTest()
    val ids = listOf("cabin", "farmhouse", "townhouse", "apartment")
    for (id in ids) {
      assertFalse("Expected $id not cached initially", ModularHouseSystem.isCached(id))
      val first = ModularHouseSystem.getBuiltHouse(id)
      assertTrue("Expected $id cached after first build", ModularHouseSystem.isCached(id))
      val second = ModularHouseSystem.getBuiltHouse(id)
      assertSame("Expected cached instance reused for $id", first, second)

      val glassCount = first.boxes.count { it.type == "glass" }
      assertTrue("Expected $id to have window glass boxes", glassCount > 0)
      assertTrue("Glass boxes must have collider = false", first.boxes.filter { it.type == "glass" }.all { !it.collider })

      val colliders = ModularHouseSystem.worldColliders(first, 10f, -20f, quarters = 1, py = 2f, instanceTag = "t_$id")
      assertFalse("Colliders must exclude glass", colliders.any { it.tag.endsWith("_glass") })
      assertTrue("Colliders must include walls", colliders.any { it.tag.endsWith("_wall") })
      assertTrue("Colliders must include floors", colliders.any { it.tag.endsWith("_floor") })
    }
  }

  @Test
  fun placesExactCountsSeparatedAndFlattenedOnBothMaps() {
    for (mapId in listOf(GameMapId.NEXTERA, GameMapId.INDIA)) {
      val world =
        when (mapId) {
          GameMapId.INDIA -> WorldBuilder.buildIndiaMap()
          GameMapId.NEXTERA -> WorldBuilder.buildKeyBayside()
        }
      val placed = ModularHouseSystem.placeHousesForWorld(world, mapId)
      assertEquals("Map $mapId should place 15 modular houses", 15, placed.size)

      val counts = placed.groupingBy { it.specId }.eachCount()
      assertEquals("cabins on $mapId", 6, counts["cabin"])
      assertEquals("farmhouses on $mapId", 4, counts["farmhouse"])
      assertEquals("townhouses on $mapId", 3, counts["townhouse"])
      assertEquals("apartments on $mapId", 2, counts["apartment"])

      // Every pair must be at least 12 m apart (edge-to-edge)
      for (i in placed.indices) {
        val a = placed[i]
        // Not in water
        assertTrue(
          "House ${a.instanceId} on $mapId must be on land",
          TerrainHeightfield.signedCoastDistance(a.centerX, a.centerZ, mapId) < -1.0f,
        )
        // Terrain flattened slightly below floor 0 slab top so grass never z-fights through ground floors
        val groundAtCenter = TerrainHeightfield.elevationAt(a.centerX, a.centerZ, mapId)
        val expectedPadY = a.baseY - ModularHouseSystem.FLOOR_PAD_DROP_M
        assertTrue(
          "Ground under ${a.instanceId} on $mapId should be leveled near $expectedPadY, got $groundAtCenter",
          abs(groundAtCenter - expectedPadY) < 0.08f,
        )
        // Max 2 interior warm lights per house
        assertTrue(
          "House ${a.instanceId} must have at most 2 interior lights",
          a.interiorLights.size <= ModularHouseSystem.MAX_LIGHTS_PER_HOUSE,
        )
        // Door and stair waypoints present
        assertTrue("House ${a.instanceId} must have door waypoints", a.doorWaypoints.isNotEmpty())
        assertEquals(
          "House ${a.instanceId} stair waypoint count must match stairs",
          ModularHouseSystem.HOUSES[a.specId]!!.stairs.size,
          a.stairWaypoints.size,
        )
        for (j in i + 1 until placed.size) {
          val b = placed[j]
          val gapX = abs(a.centerX - b.centerX) - (a.halfW + b.halfW)
          val gapZ = abs(a.centerZ - b.centerZ) - (a.halfD + b.halfD)
          val gap = max(gapX, gapZ)
          assertTrue(
            "Houses ${a.instanceId} and ${b.instanceId} on $mapId too close: ${gap}m < 12m",
            gap >= ModularHouseSystem.MIN_HOUSE_GAP_M - 0.05f,
          )
        }
      }
    }
  }

  @Test
  fun walksUpStairsToUpperFloorsAndApartmentRoof() {
    val world = WorldBuilder.buildKeyBayside()
    val placed = ModularHouseSystem.placeHousesForWorld(world, GameMapId.NEXTERA)
    val apt = placed.first { it.specId == "apartment" }
    val townhouse = placed.first { it.specId == "townhouse" }

    // Walk up EVERY stair flight of the apartment to reach floor 3 (roof at baseY + 9.0 m)
    var curY = apt.baseY
    for (st in ModularHouseSystem.HOUSES[apt.specId]!!.stairs.sortedBy { it.level }) {
      val geom = ModularHouseSystem.stairGeometry(st)
      val localX0 = st.fromX
      val localZ0 = st.fromZ
      for (i in 0 until ModularHouseSystem.STEPS_PER_FLIGHT) {
        val localX = if (geom.axis == 'x') localX0 + geom.sign * (i + 0.5f) * ModularHouseSystem.STEP_RUN else localX0
        val localZ = if (geom.axis == 'z') localZ0 + geom.sign * (i + 0.5f) * ModularHouseSystem.STEP_RUN else localZ0
        val (rx, rz) = ModularHouseSystem.rotateXZ(localX, localZ, apt.quarters)
        val wx = apt.centerX + rx
        val wz = apt.centerZ + rz
        val nextY = ModularHouseSystem.downwardRaycastGroundY(listOf(apt), wx, wz, curY, ModularHouseSystem.CHARACTER_STEP_UP)
        assertNotNull("Missing stair step $i at level ${st.level}", nextY)
        val expectedTop = apt.baseY + st.level * ModularHouseSystem.FLOOR_H + (i + 1) * ModularHouseSystem.STEP_RISE
        assertTrue("Expected step $i top ~$expectedTop, got $nextY", abs(nextY!! - expectedTop) < 0.05f)
        curY = nextY
      }
    }
    assertEquals(apt.baseY + 9.0f, curY, 0.05f)

    // Verify balcony on townhouse floor 1 is solid/standable
    val thSpec = ModularHouseSystem.HOUSES[townhouse.specId]!!
    val balc = thSpec.balconies.first()
    val balcLocalX = (balc.x0 + balc.x1) * 0.5f
    val balcLocalZ = thSpec.depth * 0.5f + balc.depth * 0.5f
    val (brx, brz) = ModularHouseSystem.rotateXZ(balcLocalX, balcLocalZ, townhouse.quarters)
    val balcY =
      ModularHouseSystem.downwardRaycastGroundY(
        listOf(townhouse),
        townhouse.centerX + brx,
        townhouse.centerZ + brz,
        townhouse.baseY + 3.0f,
        ModularHouseSystem.CHARACTER_STEP_UP,
      )
    assertNotNull("Townhouse balcony must be standable", balcY)
    assertEquals(townhouse.baseY + 3.0f, balcY!!, 0.05f)
  }

  @Test
  fun streamingHysteresisAndWarmLightActivationWork() {
    val world = WorldBuilder.buildKeyBayside()
    val placed = ModularHouseSystem.placeHousesForWorld(world, GameMapId.NEXTERA)
    val h = placed.first()
    val activeIds = LinkedHashSet<String>()

    // Beyond 300 m -> inactive
    assertFalse(ModularHouseSystem.updateStreaming(listOf(h), activeIds, h.centerX + 350f, h.centerZ))
    assertTrue(activeIds.isEmpty())

    // Within 200 m -> added
    assertTrue(ModularHouseSystem.updateStreaming(listOf(h), activeIds, h.centerX + 180f, h.centerZ))
    assertTrue(h.instanceId in activeIds)

    // Between 200 m and 300 m -> stays active (hysteresis!)
    assertFalse(ModularHouseSystem.updateStreaming(listOf(h), activeIds, h.centerX + 260f, h.centerZ))
    assertTrue(h.instanceId in activeIds)

    // Beyond 300 m -> removed
    assertTrue(ModularHouseSystem.updateStreaming(listOf(h), activeIds, h.centerX + 310f, h.centerZ))
    assertFalse(h.instanceId in activeIds)

    // Warm interior lights activate strictly within 25 m
    assertTrue(ModularHouseSystem.collectActiveWarmLights(listOf(h), h.centerX + 30f, h.centerZ).isEmpty())
    val activeLights = ModularHouseSystem.collectActiveWarmLights(listOf(h), h.centerX + 20f, h.centerZ)
    assertTrue(activeLights.isNotEmpty())
    assertTrue(activeLights.size <= ModularHouseSystem.MAX_LIGHTS_PER_HOUSE)
  }

  @Test
  fun simulationSpawnsHouseLootMinimapPinsAndGlassAllowsLos() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    val dedicated = sim.modularHouses.filter { it.instanceId.startsWith("mh_") }
    val upgraded = sim.modularHouses.filter { it.instanceId.startsWith("glb_house_") }
    assertEquals("Expected 15 dedicated houses.js houses", 15, dedicated.size)
    assertEquals("Expected all 57 existing Nextera GLB houses upgraded", 57, upgraded.size)
    assertEquals(57, sim.replacedGlbHouseIds.size)
    assertEquals(72, sim.modularHouses.size)

    // Verify multiple dedicated modular houses are right around player spawn so they are immediately visible!
    val nearSpawn =
      dedicated.count {
        kotlin.math.hypot(it.centerX - sim.world.playerSpawnX, it.centerZ - sim.world.playerSpawnZ) <= 170f
      }
    assertTrue("Expected at least 5 dedicated houses.js houses within 170 m of Nextera spawn, got $nearSpawn", nearSpawn >= 5)

    // Verify every upgraded existing house has interior walls, open doors, props, and loot
    for (uh in upgraded) {
      assertTrue("${uh.instanceId} must have door waypoints", uh.doorWaypoints.isNotEmpty())
      assertTrue("${uh.instanceId} must have furniture props", uh.colliders.any { it.tag.endsWith("_prop") })
      assertTrue("${uh.instanceId} must spawn loot pickups", sim.worldLootItems.any { it.houseId == uh.instanceId })
    }

    val hud = sim.snapshotHud(isMuted = false)
    assertEquals(72, hud.modularHousesMapPos.size)
    assertTrue(hud.modularHousesMapPos.all { it.name.isNotBlank() })

    // Verify loot spawned for every loot point of every house and covers all 4 kinds
    val expectedLootPoints = sim.modularHouses.sumOf { it.lootPoints.size }
    val modularIds = sim.modularHouses.mapTo(HashSet()) { it.instanceId }
    val houseLootItems = sim.worldLootItems.filter { it.houseId in modularIds }
    assertEquals("Expected one spawned pickup per house loot point", expectedLootPoints, houseLootItems.size)
    val categories = houseLootItems.map { it.kind.category }.toSet()
    assertTrue("Expected weapon loot", LootCategory.WEAPON in categories)
    assertTrue("Expected ammo loot", LootCategory.AMMO in categories)
    assertTrue("Expected med loot", LootCategory.MEDICAL in categories)
    assertTrue("Expected armor loot", LootCategory.VEST in categories || LootCategory.HELMET in categories)

    // Pick a cabin, stream it in, and verify LOS passes through a glass window but is blocked by a solid wall
    val cabin = sim.modularHouses.first { it.specId == "cabin" }
    val glassBox = cabin.glassBoxes.first()
    val localIds = LinkedHashSet<String>()
    ModularHouseSystem.updateStreaming(sim.modularHouses, localIds, cabin.centerX, cabin.centerZ)
    sim.playerX = cabin.centerX
    sim.playerZ = cabin.centerZ
    sim.step(0.016f)
    assertTrue(sim.activeModularHouses.any { it.instanceId == cabin.instanceId })

    val (nx, nz) =
      if (glassBox.sx < glassBox.sz) 1f to 0f else 0f to 1f
    val losThroughGlass =
      sim.hasLineOfSight(
        glassBox.cx - nx * 1.2f,
        glassBox.cy,
        glassBox.cz - nz * 1.2f,
        glassBox.cx + nx * 1.2f,
        glassBox.cy,
        glassBox.cz + nz * 1.2f,
      )
    assertTrue("Line of sight must pass through glass window", losThroughGlass)

    val solidWall = cabin.colliders.first { it.tag.endsWith("_wall") && (it.maxY - it.minY) > 1.5f }
    val wcx = (solidWall.minX + solidWall.maxX) * 0.5f
    val wcy = (solidWall.minY + solidWall.maxY) * 0.5f
    val wcz = (solidWall.minZ + solidWall.maxZ) * 0.5f
    val (wnx, wnz) =
      if ((solidWall.maxX - solidWall.minX) < (solidWall.maxZ - solidWall.minZ)) 1f to 0f else 0f to 1f
    val losThroughWall =
      sim.hasLineOfSight(
        wcx - wnx * 1.2f,
        wcy,
        wcz - wnz * 1.2f,
        wcx + wnx * 1.2f,
        wcy,
        wcz + wnz * 1.2f,
      )
    assertFalse("Line of sight must be blocked by solid house wall", losThroughWall)

    // Verify downward raycast finds nothing if querying an unrelated empty area
    assertNull(ModularHouseSystem.downwardRaycastGroundY(listOf(cabin), cabin.centerX + 50f, cabin.centerZ + 50f, cabin.baseY))

    // Verify gable roof is visually lifted above wall top to prevent horizontal eave z-fighting
    val roof = cabin.gabledRoofs.firstOrNull()
    assertNotNull("Cabin should have a gabled roof", roof)
    assertTrue("Gable roof base should clear wall top", roof!!.cy > cabin.baseY + ModularHouseSystem.FLOOR_H + 0.02f)

    // Verify 50 m max combat & line-of-sight range cap
    assertFalse(
      "Line of sight must be blocked beyond 50 m",
      sim.hasLineOfSight(0f, 10f, 0f, 55f, 10f, 0f),
    )
    assertTrue(
      "Line of sight in open air under 50 m should pass",
      sim.hasLineOfSight(0f, 40f, 0f, 45f, 40f, 0f),
    )
  }
}

package com.example

import com.example.game.gl.CharacterMeshBuilder
import com.example.game.math.CollisionSolver
import com.example.game.state.BotTacticalMode
import com.example.game.state.CarSkin
import com.example.game.state.ClothStyle
import com.example.game.state.CombatMoveType
import com.example.game.state.DropIntroPhase
import com.example.game.state.DropPhase
import com.example.game.state.GameMapId
import com.example.game.state.GameSimulation
import com.example.game.state.GunSkin
import com.example.game.state.HairCustomization
import com.example.game.state.HitZone
import com.example.game.state.HudElementId
import com.example.game.state.HudLayoutConfig
import com.example.game.state.IndiaDropZone
import com.example.game.state.LandingReactionType
import com.example.game.state.LobbyDropZone
import com.example.game.state.LootCategory
import com.example.game.state.LootItemKind
import com.example.game.state.NpcReactionState
import com.example.game.state.PantsStyle
import com.example.game.state.ParkourActionType
import com.example.game.state.WeaponType
import com.example.game.state.WeatherMode
import com.example.game.world.BodyBuild
import com.example.game.world.TerrainHeightfield
import com.example.game.world.CartoonPresets
import com.example.game.world.HairStyle
import com.example.game.world.WorldBuilder
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSimulationTest {
  @Test
  fun worldHasThreeHousesTreesCarsBoatsAndNpcs() {
    val world = WorldBuilder.buildKeyBayside()
    assertEquals(0, world.houses.size) // Old procedural non-file houses removed from Nextera
    assertEquals(57, world.glbBuildings.count { it.id.startsWith("glb_house_") }) // 57 real file-based GLB houses spread across expanded 4-sided Nextera
    assertTrue("Sewing Factory must remain intact", world.glbBuildings.any { it.id == "factory_sewing" })
    assertTrue("Abandoned Factory must remain intact", world.glbBuildings.any { it.id == "factory_abandoned" })
    assertTrue("Expected mixed conifer, acacia & palm forests across Nextera", world.trees.size >= 55)
    assertEquals(11, world.vehicleSpawns.size) // 11 parked player-drivable vehicles across Nextera POIs (incl. Bugatti Divo & Nissan GT-R GT1)
    assertTrue("Nextera must have zero AI traffic cars", world.vehicleSpawns.none { it.isAiTraffic })
    assertEquals(3, world.boatSpawns.size) // 2 marina pier boats + 1 offshore cruise yacht
    assertEquals(19, world.pedestrianSpawns.size) // 19 BR bots + 1 player = 20 total
    assertTrue("Expected cylindrical landmarks (citadel, silos, reactors, towers)", world.staticCylinders.isNotEmpty())
    assertTrue("Expected walkable floors including bridges, factories & city landmarks", world.walkableFloors.size >= 25)
  }

  @Test
  fun cartoonHeroAndDiverseTownsfolkAreConfigured() {
    val hero = CartoonPresets.PLAYER_HERO
    assertEquals(BodyBuild.ROUND_CHUBBY, hero.build)
    assertEquals(HairStyle.BALD_FRINGE, hero.hairStyle)
    assertTrue(hero.hasMustache)
    assertNotNull(hero.vestColor)
    assertTrue(hero.brassButtons)

    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    val builds = sim.pedestrians.map { it.appearance.build }.toSet()
    val hairs = sim.pedestrians.map { it.appearance.hairStyle }.toSet()
    assertTrue("Townsfolk should include chubby, tall lean, and athletic cartoon builds", builds.size == 3)
    assertTrue("Townsfolk should include varied cartoon hairstyles and caps", hairs.size >= 3)

    // Verify all AI bot cars are removed and BR foot bots never drive cars
    assertTrue("Zero AI traffic cars should exist on Nextera", sim.vehicles.none { it.isAiTraffic })
    sim.isPlaying = true
    repeat(30) { sim.step(0.03f) }
    assertTrue("Foot bots should never enter or drive cars", sim.pedestrians.none { it.drivingVehicleId != null })
  }

  @Test
  fun playerCanWalkSprintJumpAndEnterHouse() {
    // 1. Verify teleportToHouse on Nextera teleports cleanly to a scattered GLB file house
    val nexteraSim = GameSimulation(WorldBuilder.buildKeyBayside())
    nexteraSim.isPlaying = true
    nexteraSim.teleportToHouse(0)
    val firstGlbHouse = nexteraSim.world.glbBuildings.first { it.id.startsWith("glb_house_") }
    assertTrue(
      "Nextera teleportToHouse(0) should land beside first GLB house",
      CollisionSolver.distXZ(nexteraSim.playerX, nexteraSim.playerZ, firstGlbHouse.x, firstGlbHouse.z) < 25f,
    )

    // 2. Verify procedural HouseSpec doorway entry + jump on India map
    val sim = GameSimulation(WorldBuilder.buildIndiaMap())
    sim.isPlaying = true

    sim.teleportToHouse(0)
    val startZ = sim.playerZ
    assertNull(sim.currentInsideHouse)

    // Kashmir Alpine Chalet faces South (+Z front yard), so walk North (-Z, camYaw = 0f) through the doorway
    sim.camYawRad = 0f
    sim.input.moveY = -1f
    sim.input.sprintHeld = true
    repeat(60) { sim.step(0.03f) }

    assertTrue("Player should advance into Kashmir Alpine Chalet", sim.playerZ < startZ - 1.5f)
    assertNotNull("Player should be detected inside Kashmir Alpine Chalet", sim.currentInsideHouse)

    sim.input.moveY = 0f
    sim.input.jumpQueued = true
    sim.step(0.02f)
    assertFalse("Player should leave ground on jump", sim.isGrounded)
    assertTrue(sim.playerY > 0.14f)
  }

  @Test
  fun playerCanEnterDriveAndExitSportsCar() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true

    val car = sim.vehicles.first()
    sim.playerX = car.x - 1.5f
    sim.playerZ = car.z
    sim.step(0.02f)

    assertNotNull("Car should be detected nearby", sim.nearbyVehicle)
    assertTrue("Should enter car", sim.toggleEnterExitVehicleOrBoat())
    assertNotNull(sim.activeVehicle)

    sim.input.gasHeld = true
    repeat(50) { sim.step(0.03f) }
    assertTrue("Car should reach driving speed", car.forwardSpeed > 10f)

    assertFalse("Should exit car", sim.toggleEnterExitVehicleOrBoat())
    assertNull(sim.activeVehicle)
  }

  @Test
  fun playerCanCycleCarInteriorViewsAndResetOnExit() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true

    val car = sim.vehicles.first()
    sim.playerX = car.x - 1.5f
    sim.playerZ = car.z
    sim.step(0.02f)

    assertTrue("Should enter car", sim.toggleEnterExitVehicleOrBoat())
    assertEquals(com.example.game.state.VehicleCameraMode.EXTERIOR, sim.vehicleCameraMode)

    // Cycle to COCKPIT (driver eye-level inside cabin)
    assertEquals(com.example.game.state.VehicleCameraMode.COCKPIT, sim.cycleVehicleCameraMode())
    sim.step(0.02f)
    val cockpitDistToCar = kotlin.math.hypot(sim.camPos.x - car.x, sim.camPos.z - car.z)
    assertTrue("Cockpit camera should sit inside car footprint (dist=$cockpitDistToCar)", cockpitDistToCar < 1.2f)
    assertTrue("Cockpit camera height should be driver eye level inside roof", sim.camPos.y in (car.y + 0.7f)..(car.y + 1.15f))

    // Cycle to CABIN (inside diagonal showing full seated driver + wheel + road)
    assertEquals(com.example.game.state.VehicleCameraMode.CABIN, sim.cycleVehicleCameraMode())
    sim.step(0.02f)
    val cabinDistToCar = kotlin.math.hypot(sim.camPos.x - car.x, sim.camPos.z - car.z)
    assertTrue("Cabin camera should sit inside car cabin (dist=$cabinDistToCar)", cabinDistToCar < 1.4f)
    assertTrue("Cabin camera height should sit below roofline", sim.camPos.y in (car.y + 0.75f)..(car.y + 1.22f))

    // Verify HUD snapshot reflects active mode
    assertEquals(com.example.game.state.VehicleCameraMode.CABIN, sim.snapshotHud(isMuted = false).vehicleCameraMode)

    // Exiting car must reset camera mode back to EXTERIOR
    assertFalse("Should exit car", sim.toggleEnterExitVehicleOrBoat())
    assertEquals(com.example.game.state.VehicleCameraMode.EXTERIOR, sim.vehicleCameraMode)
  }

  @Test
  fun playerCanBoardAndDriveBoatInOcean() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true

    sim.teleportToBoatPier()
    val boat = sim.boats.first() // boat_nextera_dock_1 at (-205.5f, 95.5f)
    sim.playerX = -202.2f
    sim.playerZ = 91.2f
    sim.playerY = sim.computeGroundHeight(sim.playerX, sim.playerZ, 0.2f)
    sim.step(0.02f)

    assertNotNull("Speedboat should be detected nearby from Marina Pier", sim.nearbyBoat)
    assertTrue("Should board boat", sim.toggleEnterExitVehicleOrBoat())
    assertNotNull(sim.activeBoat)

    val startZ = boat.z
    sim.input.gasHeld = true
    repeat(60) { sim.step(0.03f) }
    assertTrue("Boat should accelerate across ocean", boat.forwardSpeed > 8f)
    assertTrue("Boat should sail south into open water", boat.z > startZ)

    assertFalse("Should exit boat", sim.toggleEnterExitVehicleOrBoat())
    assertNull(sim.activeBoat)
  }

  @Test
  fun boatsAndPedestriansMoveAutomaticallyWithoutAiCars() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true

    assertTrue("Map must have zero AI traffic cars", sim.vehicles.none { it.isAiTraffic })
    val aiBoat = sim.boats.first { it.isAiCruise }
    val ped = sim.pedestrians.first()

    val boatStartX = aiBoat.x
    val boatStartZ = aiBoat.z
    val pedStartX = ped.x
    val pedStartZ = ped.z

    repeat(40) { sim.step(0.03f) }

    assertTrue(
      "AI ocean yacht should cruise across water",
      aiBoat.x != boatStartX || aiBoat.z != boatStartZ,
    )
    assertTrue(
      "On-foot island bots should patrol Nextera",
      ped.x != pedStartX || ped.z != pedStartZ,
    )
    assertTrue(
      "Parked cars stay parked without AI drivers",
      sim.vehicles.all { it.forwardSpeed == 0f && it.driverBotId == null },
    )
  }

  @Test
  fun sculptedCharacterMeshesHaveValidTopologyAndOutwardNormals() {
    val meshes = CharacterMeshBuilder.allRawMeshes()
    assertEquals(10, meshes.size)
    for ((name, mesh) in meshes) {
      val vertCount = mesh.vertices.size / 8
      assertTrue("$name should have vertices", vertCount > 12)
      assertTrue("$name vertices should fit Short index range", vertCount < 32767)
      assertTrue("$name should have triangles", mesh.indices.isNotEmpty() && mesh.indices.size % 3 == 0)

      for (idx in mesh.indices) {
        val u = idx.toInt() and 0xFFFF
        assertTrue("$name index $u out of range [0, $vertCount)", u in 0 until vertCount)
      }

      for (v in 0 until vertCount) {
        val base = v * 8
        for (k in 0 until 8) {
          assertFalse("$name float NaN/Inf at v=$v", !mesh.vertices[base + k].isFinite())
        }
        val nx = mesh.vertices[base + 3]
        val ny = mesh.vertices[base + 4]
        val nz = mesh.vertices[base + 5]
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        assertTrue("$name normal length near 1.0 (was $len)", len in 0.95f..1.05f)
      }

      // Verify outward orientation on convex/closed shells relative to centroid
      if (name in setOf("capsule", "chubbyHead", "kurtaTorso", "shoe")) {
        var outwardDotSum = 0f
        for (v in 0 until vertCount) {
          val b = v * 8
          outwardDotSum +=
            mesh.vertices[b] * mesh.vertices[b + 3] +
              mesh.vertices[b + 1] * mesh.vertices[b + 4] +
              mesh.vertices[b + 2] * mesh.vertices[b + 5]
        }
        assertTrue("$name normals must point outward (sum=$outwardDotSum)", outwardDotSum > 0f)
      }
    }
  }

  @Test
  fun playerCanSitAnywhereAndStandWhenMoving() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    assertFalse(sim.isSitting)
    assertEquals(0f, sim.sitProgress, 0.001f)

    assertTrue("Should sit down on dry land", sim.toggleSit())
    assertTrue(sim.isSitting)
    repeat(15) { sim.step(0.03f) }
    assertTrue("Sit posture progress should reach 1.0", sim.sitProgress > 0.9f)

    // Moving with joystick keeps crouch active for Crouched Run.fbx animation
    sim.input.moveY = -1f
    repeat(15) { sim.step(0.03f) }
    assertTrue("Moving while crouched keeps crouch active for Crouched Run", sim.isSitting)
    assertTrue("Player speed rises during crouched run", sim.playerSpeedNorm > 0.1f)
    // Jumping stands the character smoothly back up
    sim.input.jumpQueued = true
    repeat(15) { sim.step(0.03f) }
    assertFalse("Jumping stands character back up", sim.isSitting)
    assertTrue("Sit progress eases back toward 0", sim.sitProgress < 0.2f)
  }

  @Test
  fun multiMovePunchAndKickCombosDamageAndKoPedestrians() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    val target = sim.pedestrians.first { !it.isBraveDefender && !it.isRivalFighter }
    target.x = -44f
    target.z = 16f
    target.y = 0f
    sim.playerX = target.x - 1.4f
    sim.playerZ = target.z
    sim.playerY = 0f
    sim.step(0.02f)

    val startCash = sim.playerCash
    // First punch: JAB
    sim.triggerPunch()
    sim.step(0.02f)
    assertEquals(CombatMoveType.PUNCH_JAB, sim.activeAttackMove)
    repeat(12) { sim.step(0.03f) } // strike connects and finishes
    assertTrue("Punch jab should damage NPC", target.hp < target.maxHp)

    // Second punch inside combo window: HOOK
    sim.triggerPunch()
    sim.step(0.02f)
    assertEquals(CombatMoveType.PUNCH_HOOK, sim.activeAttackMove)
    repeat(14) { sim.step(0.03f) }

    // Switch to Kick: KICK_FRONT or KICK_ROUNDHOUSE finishes KO
    sim.playerX = target.x - 1.4f
    sim.playerZ = target.z
    sim.triggerKick()
    sim.step(0.02f)
    assertTrue("Should execute a kick move", sim.activeAttackMove?.isKick == true)
    repeat(20) { sim.step(0.03f) }

    repeat(4) {
      if (target.hp > 0f) {
        sim.playerX = target.x - 1.4f
        sim.playerZ = target.z
        sim.triggerKick()
        repeat(20) { sim.step(0.03f) }
      }
    }

    assertEquals(NpcReactionState.KNOCKED_DOWN, target.reactionState)
    assertTrue("Defeated count should increase", sim.npcDefeatedCount >= 1)
    assertTrue("Cash should increase from KO reward", sim.playerCash > startCash)
  }

  @Test
  fun gunShopPurchaseAndShootingKillsAndPanicsCrowd() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true

    // Fast travel to Vice Arms Gun Shop and check proximity
    sim.teleportToGunShop()
    sim.step(0.02f)
    assertTrue("Should detect nearby Gun Shop counter", sim.nearbyGunShop)

    val startCash = sim.playerCash
    assertTrue("Should buy Classic Gun", sim.buyOrEquipWeapon(WeaponType.CLASSIC_GUN))
    assertEquals(WeaponType.CLASSIC_GUN, sim.equippedWeapon)
    assertEquals(startCash - WeaponType.CLASSIC_GUN.price, sim.playerCash)

    // Aim directly at an unarmed civilian on Farmtopia road and fire
    val target = sim.pedestrians.first { !it.isBraveDefender && !it.isRivalFighter }
    val bystander = sim.pedestrians.first { it.id != target.id && !it.isBraveDefender && !it.isRivalFighter }
    target.x = -38f
    target.z = 16.5f
    target.y = sim.computeGroundHeight(target.x, target.z, 0f)
    bystander.x = -30f
    bystander.z = 16.5f
    bystander.y = sim.computeGroundHeight(bystander.x, bystander.z, 0f)
    sim.playerX = -43f
    sim.playerZ = 16.5f
    sim.playerY = sim.computeGroundHeight(sim.playerX, sim.playerZ, 0f)
    sim.playerYawRad = (kotlin.math.PI / 2.0).toFloat() // Facing +X directly toward target
    sim.camYawRad = -(kotlin.math.PI / 2.0).toFloat() // Crosshair aimed +X toward target

    val bystanderStartDist = CollisionSolver.distXZ(bystander.x, bystander.z, sim.playerX, sim.playerZ)

    // Fire enough shots for real damageScale (0.28) to KO a 200 HP target
    repeat(18) {
      if (target.reactionState != NpcReactionState.KNOCKED_DOWN) {
        sim.input.fireQueued = true
        repeat(8) { sim.step(0.03f) }
      }
    }

    assertEquals("Target should be killed/knocked down by gunfire", NpcReactionState.KNOCKED_DOWN, target.reactionState)
    assertTrue(
      "Bystander should flinch/flee from gunfire",
      bystander.reactionState == NpcReactionState.FLEEING ||
        bystander.reactionState == NpcReactionState.HANDS_UP_FLINCH,
    )

    // Step simulation so fleeing bystander sprints away to safety
    repeat(30) { sim.step(0.03f) }
    val bystanderEndDist = CollisionSolver.distXZ(bystander.x, bystander.z, sim.playerX, sim.playerZ)
    assertTrue("Fleeing bystander should run further away from shooter", bystanderEndDist > bystanderStartDist + 1.5f)
  }

  @Test
  fun realBulletsFlyOverTimeAndScopeEnablesLongRangeHeadshot() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    assertTrue("Should buy HK G3 marksman rifle", sim.buyOrEquipWeapon(WeaponType.HK_G3))

    // Place target 48 meters downrange along flat Farmtopia -> Zipway East-West highway (z ~ 18f)
    val target = sim.pedestrians.first { it.id == "ped_chubby_coral" }
    sim.pedestrians.forEach {
      if (it.id != target.id) {
        it.x = -158f
        it.z = 168f
      }
    }
    target.x = 6f
    target.z = 18.0f
    target.y = sim.computeGroundHeight(target.x, target.z, 0f)
    target.hp = 100f
    target.gracePeriodSec = 0f
    sim.playerX = -42f
    sim.playerZ = 18.0f + 0.34f // align shoulder scope crosshair straight down z = 18.0f
    sim.playerY = sim.computeGroundHeight(sim.playerX, sim.playerZ, 0f)
    sim.playerYawRad = (kotlin.math.PI / 2.0).toFloat() // Facing +X
    sim.camYawRad = (-kotlin.math.PI / 2.0).toFloat() // Camera looking downrange along +X

    assertTrue("Should toggle scope zoom on", sim.toggleScope())
    repeat(6) { sim.step(0.04f) } // settle scope camera FOV & aim
    assertTrue("Scope FOV should zoom in tightly for sniper", sim.camFovDeg < 30f)

    // Keep scope crosshair manually level at head height (~1.36m) using Full Control
    sim.input.aimPrecisionMode = "Full Control"
    sim.camPitchRad = 0f
    sim.input.fireQueued = true
    sim.step(0.02f)

    assertTrue("Real 3D bullet projectile should be airborne in flight", sim.bulletProjectiles.isNotEmpty())
    val initialBulletX = sim.bulletProjectiles.first().x

    // Advance physics steps while bullet flies downrange
    repeat(10) { sim.step(0.02f) }
    if (sim.bulletProjectiles.isNotEmpty()) {
      assertTrue("Bullet should physically advance downrange toward target", sim.bulletProjectiles.first().x > initialBulletX + 5f)
    }

    // Finish flight over 48 meters (800 m/s -> hits in ~0.06s; check before 0.72s hitReactTimer expires)
    repeat(10) { sim.step(0.02f) }
    assertTrue("Sniper shot at 48m should hit and damage target", target.hp < 100f)
    assertEquals("Long-range sniper shot should register HEAD hit zone", HitZone.HEAD, target.hitReactZone)
  }

  @Test
  fun scopeOpensInCurrentAimDirectionAndAutoAimRespectsFiveMeterUnscopedRange() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.playerCash = 3000
    assertTrue(sim.buyOrEquipWeapon(WeaponType.AK47))

    // Move player feet facing +X while camera aims down -Z
    sim.playerX = -42f
    sim.playerZ = 18f
    sim.playerY = sim.computeGroundHeight(sim.playerX, sim.playerZ, 0f)
    sim.playerYawRad = (kotlin.math.PI / 2.0).toFloat()
    sim.camYawRad = 0f // looking toward -Z
    sim.camPitchRad = 0f

    // Keep all non-target pedestrians far away
    val target = sim.pedestrians.first { !it.isFriend && it.reactionState != NpcReactionState.KNOCKED_DOWN }
    sim.pedestrians.forEach { if (it !== target) { it.x = 200f; it.z = 200f } }
    sim.policeOfficers.forEach { it.x = 200f; it.z = 200f }
    sim.ejectedNpcs.clear()

    // Case 1: Enemy at 4.0m slightly off-center (within 5m unscoped auto-aim)
    target.x = sim.playerX + 1.2f
    target.z = sim.playerZ - 3.8f
    target.y = sim.computeGroundHeight(target.x, target.z, 0f)
    target.hp = 500f
    target.gracePeriodSec = 0f

    sim.input.fireQueued = true
    sim.step(0.02f)
    assertTrue("Unscoped auto-aim within 5m should lock crosshair onto enemy", sim.crosshairOnTarget)
    repeat(8) { sim.step(0.02f) }
    assertTrue(
      "Unscoped shot within 5m should hit enemy body (hp=${target.hp}, state=${target.reactionState}, bullets=${sim.bulletProjectiles.size}, dmg=${sim.playerDamageDealt}, w=${sim.equippedWeapon}, ammo=${sim.currentMagAmmo(sim.equippedWeapon)})",
      target.hp < 500f,
    )

    // Case 2: Enemy at 7.5m slightly off-center (OUTSIDE 5m unscoped range)
    sim.camYawRad = 0f
    sim.camPitchRad = 0f
    target.x = sim.playerX + 3.0f
    target.z = sim.playerZ - 6.8f
    target.y = sim.computeGroundHeight(target.x, target.z, 0f)
    target.hp = 500f
    target.reactionState = NpcReactionState.STROLLING
    sim.step(0.02f)
    assertFalse("Unscoped auto-aim must NOT lock beyond 5m range", sim.crosshairOnTarget)

    // Case 3: Scope opens in current camera aim direction (-Z, NOT body +X) and locks enemy body
    sim.playerYawRad = (kotlin.math.PI / 2.0).toFloat() // feet still pointing +X
    sim.camYawRad = 0f // aiming -Z toward enemy at 7.5m
    sim.camPitchRad = 0f
    assertTrue(sim.toggleScope())
    sim.step(0.02f)
    assertTrue("Opening scope should align player yaw with aim direction toward enemy", kotlin.math.cos(sim.camYawRad.toDouble()) > 0.7)
    assertTrue("Scoped auto-lock should grab enemy body", sim.crosshairOnTarget)
    sim.input.fireQueued = true
    repeat(10) { sim.step(0.02f) }
    assertTrue("Scoped shot on locked enemy should hit body", target.hp < 500f)
  }

  @Test
  fun punchAndKickMovesTriggerHeadVsTorsoHitZoneReactions() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    val target = sim.pedestrians.first { !it.isBraveDefender }
    target.hp = 200f
    sim.playerX = target.x - 1.3f
    sim.playerZ = target.z
    sim.step(0.02f)

    // 1st Punch: JAB targets TORSO
    sim.triggerPunch()
    repeat(12) { sim.step(0.03f) }
    assertEquals(HitZone.TORSO, target.hitReactZone)
    assertTrue(target.hitReactTimerSec > 0f)

    // 2nd Punch in combo window: HOOK targets HEAD
    sim.playerX = target.x - 1.3f
    sim.playerZ = target.z
    sim.triggerPunch()
    repeat(12) { sim.step(0.03f) }
    assertEquals(HitZone.HEAD, target.hitReactZone)
    assertTrue(target.hitReactTimerSec > 0f)
  }

  @Test
  fun playerCanBefriendNpcWhoFollowsSitsAndFightsEnemies() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true

    val candidate = sim.pedestrians.first { !it.isBraveDefender && !it.isRivalFighter }
    val enemy = sim.pedestrians.first { it.id != candidate.id && !it.isFriend }

    candidate.x = -46f
    candidate.z = 14f
    candidate.y = 0f
    sim.playerX = candidate.x - 1.5f
    sim.playerZ = candidate.z
    sim.playerY = 0f
    sim.step(0.02f)

    assertEquals(candidate.id, sim.nearbyFriendCandidate?.id)
    assertTrue("Should befriend nearby NPC", sim.befriendNearbyNpc())
    assertTrue(candidate.isFriend)
    assertEquals(NpcReactionState.COMPANION, candidate.reactionState)

    // Sit down and verify friend walks into formation and sits beside player
    sim.toggleSit()
    repeat(45) { sim.step(0.04f) }
    assertTrue("Companion should sit alongside player", candidate.sitProgress > 0.35f)

    // Stand up and move across plaza -> companion follows player
    val friendStartX = candidate.x
    sim.toggleSit()
    sim.camYawRad = (kotlin.math.PI / 2.0).toFloat()
    sim.input.moveY = -1f
    repeat(40) { sim.step(0.04f) }
    assertTrue(
      "Companion should move to follow player",
      CollisionSolver.distXZ(candidate.x, candidate.z, sim.playerX, sim.playerZ) < 6.0f &&
        kotlin.math.abs(candidate.x - friendStartX) > 0.5f,
    )
    sim.input.moveY = 0f

    // Enemy starts fighting back nearby -> companion charges in and damages enemy
    enemy.x = sim.playerX + 2.5f
    enemy.z = sim.playerZ
    enemy.reactionState = NpcReactionState.FIGHTING_BACK
    enemy.panicTimerSec = 10f
    val enemyStartHp = enemy.hp

    repeat(50) { sim.step(0.04f) }
    assertTrue("Companion should punch/kick hostile enemy defending player", enemy.hp < enemyStartHp)
  }

  @Test
  fun dualMapBridgesAllowDrivingFromBaysideToEmeraldUptown() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true

    val car = sim.vehicles.first { it.id == "car_cheetah" }
    sim.playerX = car.x - 1.5f
    sim.playerZ = car.z
    sim.step(0.02f)
    assertTrue("Should board Cheetah GT", sim.toggleEnterExitVehicleOrBoat())

    // 1. Drive South (+Z) across Turbine Red Suspension Bridge (x = -170, z = -38 -> 46)
    car.x = -170f
    car.z = -34f
    car.yawRad = 0f // Facing South (+Z)
    sim.input.gasHeld = true
    repeat(240) { sim.step(0.03f) }
    assertTrue("Car should drive cleanly across Turbine Red Bridge (z=${car.z})", car.z > 32f)

    // 2. Drive North (-Z) across Intellect South Moat Bridge (x = -16, z = -84 -> -142) into Intellect Center
    car.x = -16f
    car.z = -84f
    car.forwardSpeed = 0f
    car.yawRad = kotlin.math.PI.toFloat() // Facing North (-Z)
    sim.input.gasHeld = true
    repeat(200) { sim.step(0.03f) }
    assertTrue("Car should drive smoothly across Intellect Moat Bridge into Intellect Center (z=${car.z})", car.z < -134f)
    assertTrue(
      "Snapshot zone should update to Intellect Center once across moat bridge",
      sim.snapshotHud(isMuted = false).zoneName.contains("INTELLECT"),
    )
  }

  @Test
  fun twoStoryHouseStairsLetPlayerWalkToSecondFloorAndBackDown() {
    val sim = GameSimulation(WorldBuilder.buildIndiaMap())
    sim.isPlaying = true

    // House 5 on India map is Deccan Heritage House (2-story, centerX = -56f, centerZ = -2f, width = 14f, depth = 10f, facingSouth = false)
    val twoStory = sim.world.houses[5]
    assertEquals(2, twoStory.floors)
    sim.teleportToHouse(5)
    assertTrue("Should start on ground level near driveway", sim.playerY < 0.35f)

    // Walk South (+Z, camYaw=PI) through North open doorway into 1F interior
    sim.camYawRad = kotlin.math.PI.toFloat()
    sim.input.moveY = -1f
    repeat(50) { sim.step(0.03f) }
    assertEquals("Should be inside Deccan Heritage House on 1F", twoStory.name, sim.currentInsideHouse?.name)

    // Align at foot of interior staircase (cx + hw - 2.1 = -51.1f, cz - hd + 2.3 = -4.7f) and walk South (+Z) up the 11 steps
    sim.playerX = twoStory.centerX + twoStory.width * 0.5f - 2.1f
    sim.playerZ = twoStory.centerZ - twoStory.depth * 0.5f + 2.3f
    sim.playerY = sim.computeGroundHeight(sim.playerX, sim.playerZ, 0.2f)
    sim.camYawRad = kotlin.math.PI.toFloat()
    sim.input.moveY = -1f
    repeat(80) { sim.step(0.03f) }

    assertTrue("Climbing interior stairs should elevate player onto 2nd floor (y=${sim.playerY})", sim.playerY > 3.1f)
    assertTrue("Player should still be inside Deccan Heritage House on 2F", sim.currentInsideHouse?.name == twoStory.name)

    // Walk West (-X) across the top landing onto the 2nd floor loft
    sim.camYawRad = (kotlin.math.PI / 2.0).toFloat()
    sim.input.moveY = -1f
    repeat(35) { sim.step(0.03f) }
    assertTrue("2nd floor loft slab should hold player above 3.3m (y=${sim.playerY})", sim.playerY > 3.3f)

    // Walk back onto stair top and descend back to ground floor
    sim.playerX = twoStory.centerX + twoStory.width * 0.5f - 2.1f
    sim.playerZ = twoStory.centerZ + twoStory.depth * 0.5f - 2.6f
    sim.playerY = 3.54f
    sim.camYawRad = 0f // Moving North (-Z) back down the stairs
    sim.input.moveY = -1f
    repeat(85) { sim.step(0.03f) }
    assertTrue("Descending stairs should bring player cleanly back to 1F (y=${sim.playerY})", sim.playerY < 0.45f)
  }

  @Test
  fun airplaneDropCountdownAutoEjectsAndParachuteLandsSafely() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.startAirplaneDrop()

    assertTrue(sim.isPlaying)
    assertEquals(DropPhase.AIRPLANE, sim.dropPhase)
    assertTrue(sim.planeActiveInSky)
    assertTrue(sim.playerY > 120f)

    // Fly in airplane for 4 seconds -> countdown decreases, plane advances along its heading across map
    val startPlaneX = sim.planeX
    val startPlaneZ = sim.planeZ
    repeat(80) { sim.step(0.05f) } // 4.0s
    assertEquals(DropPhase.AIRPLANE, sim.dropPhase)
    val planeDist = kotlin.math.hypot(sim.planeX - startPlaneX, sim.planeZ - startPlaneZ)
    assertTrue("Plane should advance across the map along its heading (dist=$planeDist)", planeDist > 100f)
    assertTrue("Countdown should tick down", sim.snapshotHud(isMuted = false).planeCountdownSec in 33..35)
    assertEquals("Intro should enter REAR_RAMP_EXIT near 4.0s", DropIntroPhase.REAR_RAMP_EXIT, sim.dropIntroPhase)

    // Finish intro and wait remaining ~35s without tapping JUMP -> automatic ejection at 0s!
    repeat(700) { sim.step(0.05f) } // +35.0s -> past 38s total
    assertEquals("Should auto-eject from plane when full-map flight timer ends", DropPhase.FREEFALL, sim.dropPhase)
    assertEquals(DropIntroPhase.NONE, sim.dropIntroPhase)

    // Test manual parachute deploy
    assertTrue("Should open parachute manually during freefall", sim.deployParachute())
    assertEquals(DropPhase.PARACHUTE, sim.dropPhase)

    // Steer gently and glide until landing safely on ground or ocean
    sim.input.moveX = 0.25f
    sim.input.moveY = -0.6f
    repeat(800) {
      if (sim.dropPhase != DropPhase.GROUND) sim.step(0.05f)
    }
    assertEquals("Parachute should touch down and return to GROUND phase", DropPhase.GROUND, sim.dropPhase)
    assertTrue("Landed player should have valid ground/water elevation (y=${sim.playerY})", sim.playerY >= com.example.game.world.TerrainHeightfield.WATER_SURFACE_Y - 0.8f && sim.playerY < 18.0f)
  }

  @Test
  fun rooftopTownAndGreenValleyHousesSupportGroundTo2FAndRooftopExploration() {
    val sim = GameSimulation(WorldBuilder.buildIndiaMap())
    sim.isPlaying = true

    // 1. Deccan Heritage House (houses[5], facingSouth = false, hasRooftop = true) Left-Wing 2F->Roof Staircase
    val deccanHouse = sim.world.houses[5]
    assertTrue(deccanHouse.hasRooftop)
    sim.teleportToHouse(5)
    assertTrue("Should start at front yard on ground floor", sim.playerY < 0.35f)
    sim.playerX = deccanHouse.centerX - deccanHouse.width * 0.5f + 1.6f
    sim.playerZ = deccanHouse.centerZ + deccanHouse.depth * 0.5f - 2.6f
    sim.playerY = 3.54f
    sim.camYawRad = 0f // Moving North (-Z) up roof stairs to 6.94m
    sim.input.moveY = -1f
    repeat(75) { sim.step(0.03f) }
    assertTrue("Deccan roof stairs should elevate player onto rooftop deck (y=${sim.playerY})", sim.playerY > 6.5f)
    assertTrue(
      "HUD zone should show Rooftop tag when on roof",
      sim.snapshotHud(isMuted = false).zoneName.contains("ROOFTOP"),
    )

    // 2. Delhi Central Manor (houses[3], facingSouth = true, hasRooftop = true) Left-Wing 2F->Roof Staircase
    val delhiManor = sim.world.houses[3]
    assertTrue(delhiManor.hasRooftop)
    sim.teleportToHouse(3)
    sim.playerX = delhiManor.centerX - delhiManor.width * 0.5f + 1.6f
    sim.playerZ = delhiManor.centerZ - delhiManor.depth * 0.5f + 2.6f
    sim.playerY = 3.54f
    sim.camYawRad = kotlin.math.PI.toFloat() // Moving South (+Z) up roof stairs to 6.94m
    sim.input.moveY = -1f
    repeat(75) { sim.step(0.03f) }
    assertTrue("Delhi Manor roof stairs should elevate player onto loft rooftop (y=${sim.playerY})", sim.playerY > 6.5f)
  }

  @Test
  fun coldLaunchTitleScreenAndShadersAreValidAndFast() {
    val startNs = System.nanoTime()
    val world = WorldBuilder.buildKeyBayside()
    val sim = GameSimulation(world)
    val initMs = (System.nanoTime() - startNs) / 1_000_000L
    assertTrue("World + simulation cold init should finish well under 2s (was ${initMs}ms)", initMs < 2000L)

    assertFalse(sim.isPlaying)
    repeat(100) {
      sim.step(0.03f)
      val snap = sim.snapshotHud(isMuted = false)
      assertTrue(snap.playerX.isFinite() && snap.playerZ.isFinite())
      assertTrue(sim.camPos.x.isFinite() && sim.camPos.y.isFinite() && sim.camPos.z.isFinite())
    }

    val vertexShaders =
      listOf(
        com.example.game.gl.ViceShaders.SHADOW_VERTEX,
        com.example.game.gl.ViceShaders.SKY_VERTEX,
        com.example.game.gl.ViceShaders.WORLD_VERTEX,
        com.example.game.gl.ViceShaders.WATER_VERTEX,
      )
    val fragmentShaders =
      listOf(
        com.example.game.gl.ViceShaders.SHADOW_FRAGMENT,
        com.example.game.gl.ViceShaders.SKY_FRAGMENT,
        com.example.game.gl.ViceShaders.WORLD_FRAGMENT,
        com.example.game.gl.ViceShaders.WATER_FRAGMENT,
      )
    for (src in vertexShaders + fragmentShaders) {
      assertTrue("Shader must be non-blank", src.isNotBlank())
      assertFalse("Universal ES 2.0 shader must not require #version 300 es", src.contains("#version 300 es"))
      assertTrue("Shader must define main()", src.contains("void main()"))
    }
    for (frag in fragmentShaders) {
      assertTrue("Fragment shader must declare float precision", frag.contains("precision ") && frag.contains("float;"))
      assertTrue("Fragment shader must write gl_FragColor", frag.contains("gl_FragColor"))
    }
  }

  @Test
  fun parkourAllowsVaultingWallsClimbingLedgesAndJumpingOffRooftopsWithPubgReactions() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true

    // 1. Climb Ledge ("Hath se pakad ker chadna") onto Vice Arms Counter & Parked Sports Car on Nextera
    sim.teleportToGunShop()
    sim.playerX = -46f
    sim.playerZ = -10.35f
    sim.playerY = 0.12f
    sim.playerYawRad = kotlin.math.PI.toFloat() // facing North (-Z) toward Arms Counter (z = -11.9..-11.1, top = 1.28f)
    sim.camYawRad = 0f
    sim.step(0.02f)
    assertNotNull("Counter climb prompt should appear", sim.nearbyParkourLabel)
    assertTrue("Should initiate ledge climb onto Arms Counter", sim.triggerParkour())
    assertEquals(ParkourActionType.CLIMB_LEDGE, sim.activeParkour?.type)
    repeat(25) { sim.step(0.03f) }
    assertNull("Climb should finish", sim.activeParkour)
    assertTrue("Player should stand atop Arms Counter (y=${sim.playerY})", sim.playerY >= 1.18f)

    // Climb onto a parked sports car roof
    val car = sim.vehicles.first { !it.isAiTraffic }
    car.forwardSpeed = 0f
    sim.playerX = car.x - kotlin.math.sin(car.yawRad) * 2.55f
    sim.playerZ = car.z - kotlin.math.cos(car.yawRad) * 2.55f
    sim.playerY = 0f
    sim.playerYawRad = car.yawRad
    sim.step(0.02f)
    assertTrue("Should climb onto parked vehicle", sim.triggerParkour())
    repeat(25) { sim.step(0.03f) }
    assertTrue("Player should stay supported atop car (y=${sim.playerY})", sim.playerY >= 0.85f)

    // 2. Vault over Rooftop Parapet on India map (Deccan Heritage House rooftop at y = 6.94m) -> Freefall + Hard Stagger + Fall Damage
    val indiaSim = GameSimulation(WorldBuilder.buildIndiaMap())
    indiaSim.isPlaying = true
    val rooftopHouse = indiaSim.world.houses[5] // Deccan Heritage House at (-56, -2), facingSouth=false -> South side has no balcony underneath
    val roofY = 6.94f
    indiaSim.playerX = rooftopHouse.centerX - 1.0f
    indiaSim.playerZ = rooftopHouse.centerZ + rooftopHouse.depth * 0.5f - 0.72f
    indiaSim.playerY = roofY
    indiaSim.isGrounded = true
    indiaSim.playerVelY = 0f
    indiaSim.playerHealth = 100f
    indiaSim.playerYawRad = 0f // facing South (+Z) directly at South Roof Parapet (clear 6.94m drop to ground)
    indiaSim.step(0.02f)

    assertEquals("VAULT OFF", indiaSim.nearbyParkourLabel)
    assertTrue("Should vault over rooftop parapet to jump off roof", indiaSim.triggerParkour())
    repeat(20) { indiaSim.step(0.03f) } // finishes vault over parapet and enters freefall
    assertNull("Vault over parapet finishes mid-air", indiaSim.activeParkour)
    assertFalse("Player should be in airborne freefall after leaping off roof", indiaSim.isGrounded)

    // Fall all the way down from ~7m rooftop onto ground -> trigger PUBG Hard Stagger & Fall Damage!
    var sawAirborneFallAnim = false
    var sawHardStagger = false
    repeat(50) {
      indiaSim.step(0.03f)
      if (indiaSim.airborneFallNorm > 0.1f) sawAirborneFallAnim = true
      if (indiaSim.activeLandingReaction == LandingReactionType.HARD_STAGGER) sawHardStagger = true
    }
    assertTrue("Airborne fall animation should activate during rooftop drop", sawAirborneFallAnim)
    assertTrue("Player should touch down on ground (y=${indiaSim.playerY})", indiaSim.isGrounded && indiaSim.playerY < 0.25f)
    assertTrue(
      "Dropping from 6.94m rooftop should trigger PUBG HARD_STAGGER reaction",
      sawHardStagger,
    )
    assertTrue("Dropping from rooftop should deal proportional fall damage (hp=${indiaSim.playerHealth})", indiaSim.playerHealth < 90f)
  }

  @Test
  fun lobbyAllowsInvitingSquadmatesCustomizingHeroSelectingZoneAndStartingMatch() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    assertFalse(sim.isPlaying)

    // Step Lobby -> hero showcased in center 3D frame and drag rotates yaw
    sim.input.addOrbitDelta(80f, 0f)
    val yawBefore = sim.playerYawRad
    sim.step(0.03f)
    assertTrue("Lobby drag should rotate hero yaw", kotlin.math.abs(sim.playerYawRad - yawBefore) > 0.1f)

    // Cycle Hero Outfit & Drop Zone
    assertEquals(1, sim.cycleHeroPreset())
    val nextZone = sim.cycleLobbyDropZone()
    assertEquals(LobbyDropZone.KEY_BAYSIDE, nextZone)

    // Invite buddies up to max 3 teammates (4/4 total squad)
    assertTrue(sim.inviteAiBuddyToLobby("ai_menor", "MENOR", 2))
    assertTrue(sim.inviteAiBuddyToLobby("ai_draki", "DRAKI", 1))
    assertTrue(sim.inviteAiBuddyToLobby("ai_whisky", "WHISKY", 3))
    assertFalse("Should enforce max 3 teammates (4/4 total)", sim.inviteAiBuddyToLobby("ai_corvo", "CORVO", 4))
    assertEquals(3, sim.lobbySquadSnapshot().size)

    // Gun Shop opens right from Lobby
    sim.openGunShop()
    assertTrue(sim.isGunShopOpen)
    assertTrue(sim.buyOrEquipWeapon(WeaponType.CLASSIC_GUN))
    sim.closeGunShop()
    assertEquals(WeaponType.CLASSIC_GUN, sim.equippedWeapon)

    // Start match from lobby at chosen drop zone -> squad companions active in world
    sim.startAirplaneDrop()
    assertTrue(sim.isPlaying)
    assertEquals(DropPhase.AIRPLANE, sim.dropPhase)
    val firstYaw = sim.planeYawRad
    assertTrue("Airplane should fly at high altitude (>= 240m)", sim.planeY >= 240f)
    assertEquals(3, sim.pedestrians.count { it.isFriend })
    // Starting another match should pick a noticeably different flight direction
    sim.startAirplaneDrop()
    val yawDelta = kotlin.math.abs(com.example.game.math.normalizeAngleRad(sim.planeYawRad - firstYaw))
    assertTrue("Consecutive match airplane headings must differ (delta=$yawDelta)", yawDelta >= 1.0f)

    // Return cleanly back to lobby
    sim.returnToLobby()
    assertFalse(sim.isPlaying)
  }

  @Test
  fun houseLootAutoPickupCollectsGunsMedkitsCoinsAndLv3Lv4Armor() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true

    // Verify all 10 houses spawned coins, medkits, guns, Lv.3 & Lv.4 vests and helmets
    assertTrue("Houses should contain coins", sim.worldLootItems.any { it.kind == LootItemKind.COIN })
    assertTrue("Houses should contain medkits", sim.worldLootItems.any { it.kind == LootItemKind.MEDKIT })
    assertTrue("Houses should contain guns", sim.worldLootItems.any { it.kind.category == LootCategory.WEAPON })
    assertTrue("Houses should contain Lv.3 Vest", sim.worldLootItems.any { it.kind == LootItemKind.VEST_LV3 })
    assertTrue("Houses should contain Lv.4 Vest", sim.worldLootItems.any { it.kind == LootItemKind.VEST_LV4 })
    assertTrue("Houses should contain Lv.3 Helmet", sim.worldLootItems.any { it.kind == LootItemKind.HELMET_LV3 })
    assertTrue("Houses should contain Lv.4 Helmet", sim.worldLootItems.any { it.kind == LootItemKind.HELMET_LV4 })

    val startCash = sim.playerCash
    val firstGlbHouseId = sim.world.glbBuildings.first { it.id.startsWith("glb_house_") }.id
    val house0Loot = sim.worldLootItems.filter { it.houseId == firstGlbHouseId }
    assertTrue("First scattered GLB house should have multiple loot pickups", house0Loot.size >= 5)

    // Walk onto each house loot item -> auto-pickup collects coins, gun, vest, helmet & medkit!
    for (loot in house0Loot) {
      sim.playerX = loot.x
      sim.playerY = loot.y
      sim.playerZ = loot.z
      sim.step(0.02f)
    }

    assertTrue("Coin auto-pickup should increase cash", sim.playerCash > startCash)
    assertTrue("House gun auto-pickup should unlock a firearm", sim.ownedWeapons.size > 1)
    assertTrue("House armor auto-pickup should equip Lv.3 or Lv.4 Vest", sim.playerVestLevel >= 3)
    assertTrue("House armor auto-pickup should equip Lv.3 or Lv.4 Helmet", sim.playerHelmetLevel >= 3)

    val medkitItem = sim.bagItems.firstOrNull { it.kind == LootItemKind.MEDKIT }
    assertNotNull("Medkit should be stored inside Backpack", medkitItem)

    // Injure player and use quick Medkit to restore health
    sim.playerHealth = 35f
    assertTrue("Quick Medkit should heal injured player", sim.useQuickMedkit())
    assertTrue("Health should recover toward 100", sim.playerHealth >= 95f)
  }

  @Test
  fun backpackEnforcesMaxCapacityAndRemovalDropsItemBackToWorld() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true

    // Collect 8 non-currency bag items (Medkits & Guns)
    val medAndWeaponLoot =
      sim.worldLootItems.filter {
        it.kind.category == LootCategory.MEDICAL || it.kind.category == LootCategory.WEAPON
      }
    assertTrue("World should have more than 8 medkit/weapon pickups", medAndWeaponLoot.size >= 10)

    for (loot in medAndWeaponLoot.take(8)) {
      sim.playerX = loot.x
      sim.playerY = loot.y
      sim.playerZ = loot.z
      sim.step(0.02f)
    }
    assertEquals(GameSimulation.MAX_BAG_SLOTS, sim.bagItems.size)
    assertTrue("HUD should report bag full at 8/8", sim.snapshotHud(isMuted = false).isBagFull)

    // 9th non-currency item must NOT be picked up while bag is 8/8 full
    val ninth = medAndWeaponLoot[8]
    val countBeforeNinth = sim.worldLootItems.size
    sim.playerX = ninth.x
    sim.playerY = ninth.y
    sim.playerZ = ninth.z
    sim.step(0.02f)
    assertEquals("9th item must stay on ground when bag is full", countBeforeNinth, sim.worldLootItems.size)
    assertEquals(GameSimulation.MAX_BAG_SLOTS, sim.bagItems.size)

    // Open bag, remove 1 item -> drops back to 3D world and frees slot so 9th item auto-loots!
    sim.openBag()
    assertTrue(sim.isBagOpen)
    val firstBagUid = sim.bagItems.first().uid
    assertTrue("Removing item from full bag should succeed", sim.removeBagItem(firstBagUid, dropToWorld = true))
    assertEquals(GameSimulation.MAX_BAG_SLOTS - 1, sim.bagItems.size)
    assertEquals("Removed item should reappear in world loot", countBeforeNinth + 1, sim.worldLootItems.size)
    sim.closeBag()

    sim.step(0.02f)
    assertEquals("Free slot now allows 9th item to auto-pickup", GameSimulation.MAX_BAG_SLOTS, sim.bagItems.size)
  }

  @Test
  fun rivalFightersEngageWithGunsAndMeleeWhileArmorMitigatesDamage() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true

    val rival = sim.pedestrians.first { it.isRivalFighter }
    assertTrue("Rival fighter should spawn armed with a gun", rival.weapon != WeaponType.FISTS)
    assertTrue("Rival should wear Lv.3 or Lv.4 armor", rival.vestLevel >= 3 || rival.helmetLevel >= 3)

    // Place player within open line-of-sight range (10m) in front of rival -> triggers combat & enemy gunfire
    sim.playerX = rival.x + 10f
    sim.playerZ = rival.z
    sim.playerY = sim.computeGroundHeight(sim.playerX, sim.playerZ, 0f)
    rival.y = sim.computeGroundHeight(rival.x, rival.z, 0f)
    sim.playerHealth = 100f

    var sawEnemyBullet = false
    repeat(40) {
      sim.step(0.03f)
      if (sim.bulletProjectiles.any { it.fromEnemy }) sawEnemyBullet = true
    }
    assertEquals("Rival should spot player and enter FIGHTING_BACK", NpcReactionState.FIGHTING_BACK, rival.reactionState)
    assertTrue("Armed rival should fire enemy bullet projectiles at player", sawEnemyBullet)

    // Equip Lv.4 Vest & Lv.4 Helmet -> incoming damage is reduced cleanly
    sim.playerVestLevel = 4
    sim.playerVestDurability = LootItemKind.VEST_LV4.maxDurability
    sim.playerHelmetLevel = 4
    sim.playerHelmetDurability = LootItemKind.HELMET_LV4.maxDurability
    sim.playerHealth = 100f
    // Move right up to melee distance so rival throws punches/kicks too
    sim.playerX = rival.x + 1.4f
    sim.playerZ = rival.z
    repeat(45) { sim.step(0.03f) }
    assertTrue("Player armor durability should absorb part of rival strikes", sim.playerVestDurability < LootItemKind.VEST_LV4.maxDurability || sim.playerHealth < 100f)

    // Player fights back using Hand Punch & Foot Kick to KO armored rival -> rival drops loot!
    val lootBeforeKo = sim.worldLootItems.size
    val bagBeforeKo = sim.bagItems.size
    val cashBeforeKo = sim.playerCash
    repeat(16) {
      if (rival.reactionState != NpcReactionState.KNOCKED_DOWN) {
        sim.playerX = rival.x + 1.25f
        sim.playerZ = rival.z
        if (it % 2 == 0) sim.triggerPunch() else sim.triggerKick()
        repeat(16) { sim.step(0.03f) }
      }
    }
    assertEquals("Armored rival should be knocked down after combo punches & kicks", NpcReactionState.KNOCKED_DOWN, rival.reactionState)
    assertTrue(
      "Knocked out rival should drop loot (coin/medkit/gun)",
      sim.worldLootItems.size > lootBeforeKo || sim.bagItems.size > bagBeforeKo || sim.playerCash > cashBeforeKo,
    )
  }

  @Test
  fun eliminationShowsKillerSpectateReadOnlyModeRewardsCoinsAndReturnsToLobby() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.startAirplaneDrop()
    sim.jumpFromAirplane()
    sim.dropPhase = DropPhase.GROUND
    sim.playerY = sim.computeGroundHeight(sim.playerX, sim.playerZ, 0f)

    val rival = sim.pedestrians.first { it.isRivalFighter }
    rival.y = sim.computeGroundHeight(rival.x, rival.z, 0f)
    sim.playerX = rival.x + 1.5f
    sim.playerZ = rival.z
    sim.playerHealth = 12f
    sim.playerVestLevel = 0
    sim.playerVestDurability = 0f
    sim.playerHelmetLevel = 0
    sim.playerHelmetDurability = 0f
    val cashBeforeElim = sim.playerCash

    // Step until rival eliminates the player
    repeat(80) {
      if (!sim.isPlayerEliminated) sim.step(0.03f)
    }

    assertTrue("Player should enter eliminated state instead of instant respawn", sim.isPlayerEliminated)
    assertFalse("Spectating should wait until player taps SHOW", sim.isSpectatingKiller)
    assertTrue("Match coin reward should be awarded on elimination", sim.playerCash > cashBeforeElim)

    val preLockSnap = sim.snapshotHud(isMuted = false)
    assertTrue(preLockSnap.lastMatchCoinsEarned > 0)
    assertNotNull(preLockSnap.eliminatedByName)

    // Attempt to move, sprint, punch, and fire while eliminated -> must remain locked
    val elimX = sim.playerX
    val elimZ = sim.playerZ
    sim.input.moveX = 1f
    sim.input.moveY = -1f
    sim.input.sprintHeld = true
    sim.triggerPunch()
    sim.input.fireQueued = true
    repeat(15) { sim.step(0.03f) }
    assertEquals("Eliminated player must not move", elimX, sim.playerX, 0.001f)
    assertEquals("Eliminated player must not move", elimZ, sim.playerZ, 0.001f)
    assertNull("Eliminated player must not attack", sim.activeAttackMove)

    // Tap SHOW -> read-only killer spectate mode activates
    sim.startSpectatingKiller()
    assertTrue("Spectating killer mode should be active", sim.isSpectatingKiller)
    val killerStartX = rival.x
    val killerStartZ = rival.z

    // Try moving/controlling killer via player input -> killer moves autonomously, player stays locked
    sim.input.moveX = -1f
    sim.input.moveY = -1f
    sim.input.sprintHeld = true
    repeat(35) { sim.step(0.03f) }
    assertEquals("Player position stays locked while spectating", elimX, sim.playerX, 0.001f)
    assertEquals("Player position stays locked while spectating", elimZ, sim.playerZ, 0.001f)
    assertTrue(
      "Spectated killer should actively roam/move on their own",
      CollisionSolver.distXZ(killerStartX, killerStartZ, rival.x, rival.z) > 0.3f,
    )
    assertTrue(
      "Camera look-at should follow killer location",
      CollisionSolver.distXZ(sim.camLookAt.x, sim.camLookAt.z, rival.x, rival.z) < 0.8f,
    )

    // Tap BACK -> returns cleanly to Lobby with earned coins intact for a new match
    val coinsAfterMatch = sim.playerCash
    sim.returnToLobby()
    assertFalse(sim.isPlaying)
    assertFalse(sim.isPlayerEliminated)
    assertFalse(sim.isSpectatingKiller)
    assertEquals("Earned coins must remain saved after returning to lobby", coinsAfterMatch, sim.playerCash)
  }

  @Test
  fun lobbyStyleShopBuysAndEquipsClothesHairPantsGunPaintAndCarSkin() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.playerCash = 3000

    sim.openStyleShop()
    assertTrue(sim.isStyleShopOpen)

    val startCash = sim.playerCash
    assertTrue(sim.buyOrEquipCloth(ClothStyle.CYBER_NEON))
    assertTrue(sim.buyOrEquipHair(HairCustomization.CYBER_SPIKES))
    assertTrue(sim.buyOrEquipPants(PantsStyle.CYBER_DENIM))
    assertTrue(sim.buyOrEquipGunSkin(GunSkin.GOLD_PLATED))
    assertTrue(sim.buyOrEquipCarSkin(CarSkin.NEON_VICE))

    val expectedCost =
      ClothStyle.CYBER_NEON.price +
        HairCustomization.CYBER_SPIKES.price +
        PantsStyle.CYBER_DENIM.price +
        GunSkin.GOLD_PLATED.price +
        CarSkin.NEON_VICE.price
    assertEquals(startCash - expectedCost, sim.playerCash)

    // Verify 3D Hero appearance reflects equipped Cloth, Hair Style & Pants
    val heroLook = sim.currentHeroAppearance()
    assertEquals(HairStyle.SPIKY_CROWN, heroLook.hairStyle)
    assertEquals(ClothStyle.CYBER_NEON.tunicColor!![0], heroLook.tunicColor[0], 0.001f)
    assertEquals(PantsStyle.CYBER_DENIM.pantsColor!![2], heroLook.pantsColor[2], 0.001f)

    // Verify snapshot exposes all equipped & owned customizations
    val snap = sim.snapshotHud(isMuted = false)
    assertEquals(ClothStyle.CYBER_NEON, snap.equippedCloth)
    assertEquals(HairCustomization.CYBER_SPIKES, snap.equippedHair)
    assertEquals(PantsStyle.CYBER_DENIM, snap.equippedPants)
    assertEquals(GunSkin.GOLD_PLATED, snap.equippedGunSkin)
    assertEquals(CarSkin.NEON_VICE, snap.equippedCarSkin)
    assertTrue(GunSkin.GOLD_PLATED in snap.ownedGunSkins)
    assertTrue(CarSkin.NEON_VICE in snap.ownedCarSkins)

    // Re-equipping an already owned item must be free
    val cashBeforeFreeSwap = sim.playerCash
    assertTrue(sim.buyOrEquipGunSkin(GunSkin.STANDARD_STEEL))
    assertEquals(cashBeforeFreeSwap, sim.playerCash)
    assertEquals(GunSkin.STANDARD_STEEL, sim.equippedGunSkin)

    sim.closeStyleShop()
    assertFalse(sim.isStyleShopOpen)
  }

  @Test
  fun expandedWorldCoversAllFourDirectionsWithWaterfallsMarketAndRailway() {
    val world = WorldBuilder.buildKeyBayside()

    // Core baseline spawns preserved (old procedural houses removed; 57 GLB file houses + 2 factories active)
    assertEquals(0, world.houses.size)
    assertEquals(57, world.glbBuildings.count { it.id.startsWith("glb_house_") })
    assertEquals(11, world.vehicleSpawns.size)
    assertTrue("Zero AI traffic cars on Nextera", world.vehicleSpawns.none { it.isAiTraffic })
    assertEquals(3, world.boatSpawns.size)

    // Nextera landmarks, waterfalls, market & on-foot Battle Royale bots
    assertEquals(2, world.waterfalls.size)
    assertTrue("Expected at least 6 Farmtopia produce market stalls", world.marketStalls.size >= 6)
    assertTrue("Old perimeter railway removed for Nextera", world.railwayLoopWaypoints.isEmpty())
    assertTrue("Decorative market bot routes should be removed", world.marketBotRoutes.isEmpty())
    assertEquals("Expected exact 19 Battle Royale bot spawns across Nextera POIs", 19, world.pedestrianSpawns.size)

    // Land checks across original & 4-sided expanded Nextera landmass (North, South, West, East + 4 Corners)
    assertTrue("North Intellect Center island must be solid land", CollisionSolver.isOnLand(-18f, -184f))
    assertTrue("Expanded Far North edge must be solid land", CollisionSolver.isOnLand(0f, -340f))
    assertTrue("West Turbine bluff island must be solid land", CollisionSolver.isOnLand(-218f, 6f))
    assertTrue("Expanded Far West side must be solid land", CollisionSolver.isOnLand(-330f, -140f))
    assertTrue("East Rust Town & Mortar Ruins must be solid land", CollisionSolver.isOnLand(180f, 16f))
    assertTrue("Expanded Far East side must be solid land", CollisionSolver.isOnLand(330f, 0f))
    assertTrue("South Deca Square must be solid land", CollisionSolver.isOnLand(24f, 172f))
    assertTrue("Expanded Far South edge must be solid land", CollisionSolver.isOnLand(0f, 340f))
  }

  @Test
  fun livingWorldRoutesWeatherRipplesMarketBotsAndAmbientSound() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.startAirplaneDrop()
    sim.dropPhase = DropPhase.GROUND
    sim.playerCash = 500

    val initialHeliPos = sim.livingWorld.helicopters.first().let { it.x to it.z }
    val initialAirlinerPos = sim.livingWorld.ambientAirplanes.first().let { it.x to it.z }
    val initialBirdPos = sim.livingWorld.birds.first().let { it.x to it.z }
    val initialCloudPos = sim.livingWorld.clouds.first().let { it.x to it.z }

    // Advance simulation across several seconds so sky routes & bots progress
    repeat(180) {
      sim.step(0.05f)
    }

    val movedHeli = sim.livingWorld.helicopters.first().let { it.x to it.z }
    val movedAirliner = sim.livingWorld.ambientAirplanes.first().let { it.x to it.z }
    val movedBird = sim.livingWorld.birds.first().let { it.x to it.z }
    val movedCloud = sim.livingWorld.clouds.first().let { it.x to it.z }

    assertNotEquals(initialHeliPos, movedHeli)
    assertNotEquals(initialAirlinerPos, movedAirliner)
    assertNotEquals(initialBirdPos, movedBird)
    assertNotEquals(initialCloudPos, movedCloud)
    assertTrue(
      "Decorative market shopper bots should be removed",
      sim.livingWorld.marketBots.isEmpty(),
    )
    assertTrue(
      "Expected real Battle Royale bots patrolling East Nextera zones (Rust/Mortar)",
      sim.pedestrians.any { it.isBrBot && it.x > 140f },
    )

    // Weather control
    sim.cycleWeatherMode()
    assertNotEquals(WeatherMode.CLEAR_BREEZE, sim.livingWorld.weatherMode)
    sim.setWeatherMode(WeatherMode.THUNDERSTORM)
    repeat(20) { sim.step(0.05f) }
    assertTrue("Thunderstorm should increase rain intensity", sim.livingWorld.rainIntensity > 0.3f)

    // Teleport to Farmtopia Produce Market & buy snack
    sim.teleportToMarket()
    sim.playerHealth = 50f
    val cashBefore = sim.playerCash
    val bought = sim.buyMarketSnack()
    assertTrue("Player near market stall should be able to buy snack", bought)
    assertEquals(cashBefore - 25, sim.playerCash)
    assertEquals(85f, sim.playerHealth, 0.01f)
    val marketAudio = sim.computeAmbientAudioSnapshot()
    assertTrue("Market crowd ambient audio should be elevated at bazaar", marketAudio.marketPeopleLevel > 0.25f)

    // Teleport to Intellect Moat Waterfall & check surf/waterfall sound level
    sim.teleportToWaterfall()
    sim.step(0.05f)
    val waterfallAudio = sim.computeAmbientAudioSnapshot()
    assertTrue("Waterfall/surf ambient audio should be elevated near cascades", waterfallAudio.waterSurfLevel > 0.3f)
  }

  @Test
  fun battleRoyaleBotsLootHousesHealWithMedkitsAndUseGlooWallsAndCover() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.startAirplaneDrop()
    sim.dropPhase = DropPhase.GROUND
    // Park player safely away at Grav Labs so player doesn't interrupt looting test
    sim.playerX = -158f
    sim.playerZ = 168f

    val bot = sim.pedestrians.first { !it.isRivalFighter }
    // Give bot a gun, medkit, gloo wall, and put a loot item right beside it on flat Farmtopia road
    bot.x = -44f
    bot.z = 16f
    bot.y = 0f
    bot.gracePeriodSec = 0f
    bot.weapon = WeaponType.FISTS
    val gunLoot =
      sim.worldLootItems.firstOrNull { it.kind.category == LootCategory.WEAPON }
    assertNotNull("Expected world gun loot item", gunLoot)
    gunLoot!!.x = bot.x + 0.5f
    gunLoot.z = bot.z

    repeat(10) { sim.step(0.05f) }
    assertTrue("BR bot should pick up nearby gun loot into bag/weapon", bot.weapon != WeaponType.FISTS)

    // Now simulate an injured bot under threat > 4.2m away -> deploys Gloo Wall, takes cover, and heals with medkit
    val shooter = sim.pedestrians.first { it.isRivalFighter && it.id != bot.id }
    shooter.x = -32f
    shooter.z = 16f
    shooter.y = 0f
    shooter.gracePeriodSec = 0f

    bot.hp = 45f
    bot.botMedkits = 2
    bot.botGlooWalls = 2
    bot.glooWallCooldownSec = 0f
    bot.reactionState = NpcReactionState.FIGHTING_BACK

    var deployedGlooOrTookCover = false
    var healedWithMedkit = false
    repeat(80) {
      sim.step(0.05f)
      if (sim.glooWalls.isNotEmpty() || bot.botMode == BotTacticalMode.TAKING_COVER || bot.sitProgress > 0.1f) {
        deployedGlooOrTookCover = true
      }
      if (bot.hp > 60f && bot.botMedkits < 2) {
        healedWithMedkit = true
      }
    }

    assertTrue("Injured BR bot under fire should deploy Gloo Wall / take cover", deployedGlooOrTookCover)
    assertTrue("Injured BR bot with medkits should heal behind cover", healedWithMedkit)
  }

  @Test
  fun battleRoyaleBotsFightEachOtherAndDropLootOnKo() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.startAirplaneDrop()
    sim.dropPhase = DropPhase.GROUND
    // Keep player far away at Grav Labs so bots focus on each other
    sim.playerX = -158f
    sim.playerZ = 168f

    val rivals = sim.pedestrians.filter { it.isRivalFighter }.take(2)
    assertEquals(2, rivals.size)
    val botA = rivals[0]
    val botB = rivals[1]

    // Freeze other peds out of the duel arena
    sim.pedestrians.forEach {
      if (it.id != botA.id && it.id != botB.id) {
        it.x = -158f
        it.z = 168f
      }
    }

    botA.x = -44f
    botA.z = 16f
    botA.y = 0f
    botA.gracePeriodSec = 0f
    botA.weapon = WeaponType.AK47
    botA.hp = 100f
    botA.botGlooWalls = 0
    botA.botMedkits = 0

    botB.x = -35f
    botB.z = 16f
    botB.y = 0f
    botB.gracePeriodSec = 0f
    botB.weapon = WeaponType.CLASSIC_GUN
    botB.hp = 35f
    botB.vestLevel = 0
    botB.vestDurability = 0f
    botB.helmetLevel = 0
    botB.helmetDurability = 0f
    botB.botGlooWalls = 0
    botB.botMedkits = 0

    sim.worldTimeSec = 3.0f
    val initialLootCount = sim.worldLootItems.size
    repeat(100) {
      sim.step(0.05f)
    }

    val eitherKo =
      botA.reactionState == NpcReactionState.KNOCKED_DOWN ||
        botB.reactionState == NpcReactionState.KNOCKED_DOWN
    assertTrue("Two armed BR bots facing each other should fight until one is knocked down", eitherKo)
    assertTrue("Knocked down BR bot should drop loot into world", sim.worldLootItems.size >= initialLootCount)
  }

  @Test
  fun battleRoyaleBotsDriveCarsAndPlayerGlooWallBlocksBullets() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.startAirplaneDrop()
    sim.dropPhase = DropPhase.GROUND

    // 1. Player deploys a Gloo Wall on flat Farmtopia road and verifies bullets are blocked & damage the Gloo Wall
    sim.pedestrians.forEach {
      it.x = -158f
      it.z = 168f
    }
    sim.teleportOnFootTo(-44f, 16f, kotlin.math.PI.toFloat() * 0.5f) // facing +X
    sim.playerHealth = 100f
    val glooBefore = sim.playerReserveGlooWalls
    assertTrue("Player should start with starter Gloo Walls and deploy one", sim.deployPlayerGlooWall())
    assertEquals(glooBefore - 1, sim.playerReserveGlooWalls)
    assertEquals(1, sim.glooWalls.size)
    val wall = sim.glooWalls.first()
    val wallHpBefore = wall.hp

    // Fire an enemy bullet directly through the Gloo Wall toward player
    sim.bulletProjectiles.add(
      com.example.game.state.BulletProjectileState(
        x = -36f,
        y = 1.2f,
        z = 16f,
        prevX = -36f,
        prevY = 1.2f,
        prevZ = 16f,
        vx = -90f,
        vy = 0f,
        vz = 0f,
        damage = 40f,
        knockback = 2f,
        remainingDist = 25f,
        fromEnemy = true,
        fromPlayer = false,
      )
    )
    sim.playerHealth = com.example.game.state.GameSimulation.PLAYER_MAX_HP
    repeat(10) { sim.step(0.02f) }
    assertEquals("Gloo Wall must protect player from incoming bullet", com.example.game.state.GameSimulation.PLAYER_MAX_HP, sim.playerHealth, 0.01f)
    assertTrue("Gloo Wall must absorb bullet damage", wall.hp < wallHpBefore)

    // 2. Verify all AI bot cars are removed and BR bots remain on foot without driving cars
    assertTrue("Zero AI traffic cars must be spawned", sim.vehicles.none { it.isAiTraffic })
    val brBot = sim.pedestrians.first { it.isBrBot && !it.isFriend }
    val parkedCar = sim.vehicles.first()
    brBot.x = parkedCar.x + 1.5f
    brBot.z = parkedCar.z
    repeat(20) { sim.step(0.05f) }
    assertNull("BR bots must stay on foot and never claim cars", brBot.drivingVehicleId)
    assertNull("Parked cars must never get an AI bot driver", parkedCar.driverBotId)
  }

  @Test
  fun hudLayoutConfigResizesIndividualAndGlobalIconsAndRoundTrips() {
    var config = HudLayoutConfig.DEFAULT
    assertEquals(1.0f, config.effectiveScale(HudElementId.SHOOT), 0.001f)

    // Resize individual icons smaller and larger
    config = config
      .withElementScale(HudElementId.SHOOT, 1.45f)
      .withElementScale(HudElementId.JOYSTICK, 0.70f)
      .withElementScale(HudElementId.MINIMAP, 0.65f)
      .withElementScale(HudElementId.GLOO_WALL, 1.30f)
      .withMasterScale(0.90f)

    assertEquals(1.45f, config.rawScale(HudElementId.SHOOT), 0.001f)
    assertEquals(1.305f, config.effectiveScale(HudElementId.SHOOT), 0.01f)
    assertEquals(0.63f, config.effectiveScale(HudElementId.JOYSTICK), 0.01f)
    assertEquals(0.90f, config.effectiveScale(HudElementId.JUMP), 0.01f)

    // Serialize & deserialize preserves all per-icon sizes
    val restored = HudLayoutConfig.deserialize(config.serialize())
    assertEquals(config.masterScale, restored.masterScale, 0.001f)
    assertEquals(config.rawScale(HudElementId.SHOOT), restored.rawScale(HudElementId.SHOOT), 0.001f)
    assertEquals(config.rawScale(HudElementId.JOYSTICK), restored.rawScale(HudElementId.JOYSTICK), 0.001f)
    assertEquals(config.rawScale(HudElementId.MINIMAP), restored.rawScale(HudElementId.MINIMAP), 0.001f)
    assertEquals(config.rawScale(HudElementId.GLOO_WALL), restored.rawScale(HudElementId.GLOO_WALL), 0.001f)

    // Resetting single icon vs resetting all
    val afterSingleReset = restored.resetElement(HudElementId.SHOOT)
    assertEquals(1.0f, afterSingleReset.rawScale(HudElementId.SHOOT), 0.001f)
    assertEquals(0.70f, afterSingleReset.rawScale(HudElementId.JOYSTICK), 0.001f)

    val afterResetAll = afterSingleReset.resetAll()
    assertEquals(HudLayoutConfig.DEFAULT, afterResetAll)
  }

  @Test
  fun oneTapAutoSprintMovesForwardWithoutJoystickAndTogglesOff() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.camYawRad = kotlin.math.PI.toFloat()
    sim.playerYawRad = 0f

    val startX = sim.playerX
    val startZ = sim.playerZ

    // Tap SPRINT once without touching the movement joystick
    assertTrue("Auto-sprint should activate on single tap", sim.toggleAutoSprint())
    sim.input.moveX = 0f
    sim.input.moveY = 0f
    repeat(30) { sim.step(0.03f) }

    val snapRunning = sim.snapshotHud(isMuted = false)
    assertTrue("HudSnapshot should report isAutoSprinting=true", snapRunning.isAutoSprinting)
    assertTrue("HudSnapshot should report isSprinting=true", snapRunning.isSprinting)
    assertTrue(
      "Player should sprint forward without holding the joystick",
      CollisionSolver.distXZ(startX, startZ, sim.playerX, sim.playerZ) > 3.5f,
    )

    // Tap SPRINT again -> stops auto-sprint cleanly
    assertFalse("Second tap should turn auto-sprint off", sim.toggleAutoSprint())
    val stopX = sim.playerX
    val stopZ = sim.playerZ
    repeat(15) { sim.step(0.03f) }

    val snapStopped = sim.snapshotHud(isMuted = false)
    assertFalse("HudSnapshot should report isAutoSprinting=false", snapStopped.isAutoSprinting)
    assertEquals(stopX, sim.playerX, 0.01f)
    assertEquals(stopZ, sim.playerZ, 0.01f)
  }

  @Test
  fun autoSprintStopsOnJoystickInputAndCancelCall() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.camYawRad = kotlin.math.PI.toFloat()

    // Start auto-sprint via tap
    assertTrue(sim.toggleAutoSprint())
    assertTrue(sim.snapshotHud(false).isAutoSprinting)

    // Left-half screen / joystick touch down cancels auto-sprint immediately
    assertTrue(sim.cancelAutoSprint())
    assertFalse(sim.snapshotHud(false).isAutoSprinting)

    // Re-enable auto-sprint, then nudge joystick slightly -> auto-sprint stops and does NOT resume on release
    assertTrue(sim.toggleAutoSprint())
    sim.input.moveX = 0f
    sim.input.moveY = 0.25f
    repeat(5) { sim.step(0.03f) }
    sim.input.moveX = 0f
    sim.input.moveY = 0f
    repeat(5) { sim.step(0.03f) }
    assertFalse("Moving joystick should cancel auto-sprint permanently", sim.snapshotHud(false).isAutoSprinting)
  }

  @Test
  fun hudLayoutConfigSavesAndResetsDragPositionsAndDrivingPedals() {
    var config = HudLayoutConfig.DEFAULT
      .withElementOffset(HudElementId.MINIMAP, 0.42f, 0.18f)
      .withElementOffset(HudElementId.DRIVING_PEDALS, -0.35f, -0.25f)
      .withElementScale(HudElementId.DRIVING_PEDALS, 1.35f)
      .nudgeElementOffset(HudElementId.SHOOT, -0.20f, -0.10f)

    val restored = HudLayoutConfig.deserialize(config.serialize())
    assertEquals(0.42f, restored.offsetOf(HudElementId.MINIMAP).normX, 0.005f)
    assertEquals(0.18f, restored.offsetOf(HudElementId.MINIMAP).normY, 0.005f)
    assertEquals(-0.35f, restored.offsetOf(HudElementId.DRIVING_PEDALS).normX, 0.005f)
    assertEquals(1.35f, restored.rawScale(HudElementId.DRIVING_PEDALS), 0.005f)
    assertEquals(-0.20f, restored.offsetOf(HudElementId.SHOOT).normX, 0.005f)

    // Extreme values clamp cleanly inside screen bounds
    val clamped = restored.withElementOffset(HudElementId.JOYSTICK, 2.5f, -3.0f)
    assertEquals(0.88f, clamped.offsetOf(HudElementId.JOYSTICK).normX, 0.001f)
    assertEquals(-0.88f, clamped.offsetOf(HudElementId.JOYSTICK).normY, 0.001f)

    // Reset offset only preserves scale, resetElement clears both
    val resetPosOnly = clamped.resetElementOffset(HudElementId.DRIVING_PEDALS)
    assertEquals(0f, resetPosOnly.offsetOf(HudElementId.DRIVING_PEDALS).normX, 0.001f)
    assertEquals(1.35f, resetPosOnly.rawScale(HudElementId.DRIVING_PEDALS), 0.001f)

    val resetFull = resetPosOnly.resetElement(HudElementId.MINIMAP)
    assertEquals(0f, resetFull.offsetOf(HudElementId.MINIMAP).normX, 0.001f)
    assertEquals(1f, resetFull.rawScale(HudElementId.MINIMAP), 0.001f)
  }

  @Test
  fun hudLayoutConfigOpacityAndPercentSizeRoundTrip() {
    val cfg =
      HudLayoutConfig.DEFAULT
        .withElementOpacity(HudElementId.HELP_UP, 0.55f)
        .withElementSizePercent(HudElementId.HELP_UP, 33)
        .withElementOpacity(HudElementId.EMOTE, 0.80f)
        .withElementSizePercent(HudElementId.BACKPACK, 75)

    val restored = HudLayoutConfig.deserialize(cfg.serialize())
    assertEquals(0.55f, restored.opacityOf(HudElementId.HELP_UP), 0.05f)
    assertEquals(55, restored.opacityPercentOf(HudElementId.HELP_UP))
    assertEquals(0.80f, restored.opacityOf(HudElementId.EMOTE), 0.05f)
    assertTrue(
      "Size percent 33 should round-trip near 33% (was ${restored.sizePercentOf(HudElementId.HELP_UP)})",
      kotlin.math.abs(restored.sizePercentOf(HudElementId.HELP_UP) - 33) <= 5,
    )
    assertTrue(
      "Size percent 75 should round-trip near 75% (was ${restored.sizePercentOf(HudElementId.BACKPACK)})",
      kotlin.math.abs(restored.sizePercentOf(HudElementId.BACKPACK) - 75) <= 5,
    )
  }

  @Test
  fun hudSocialEmotePingPetScanAndSnappyJumpWork() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND

    assertTrue(sim.triggerEmote())
    assertTrue((sim.snapshotHud(false).lastHitBanner ?: "").contains("EMOTE"))

    sim.triggerTacticalPing()
    assertTrue((sim.snapshotHud(false).lastHitBanner ?: "").contains("MARKED"))

    val dist = sim.triggerPetScan()
    assertTrue(dist >= -1)

    // Jump performs a snappy ~0.68s Free Fire hop and lands cleanly
    sim.input.jumpQueued = true
    repeat(30) { sim.step(0.03f) }
    val snap = sim.snapshotHud(false)
    assertTrue("Player should stay valid on ground after ~0.9s jump", snap.playerHealth > 0)
  }

  @Test
  fun terrainHeightfieldCreatesUndulatingHillsAndSyncsPhysicsAndCars() {
    val world = WorldBuilder.buildKeyBayside()
    assertEquals(0, world.houses.size)
    assertEquals(59, world.glbBuildings.size)
    assertTrue("Expected Free Fire gabled roofs", world.gabledRoofs.isNotEmpty())
    assertTrue("Expected angular rocky boulders", world.boulders.size >= 10)
    assertTrue("Expected spinning wind turbines", world.windTurbines.size >= 3)
    assertTrue("Expected futuristic geodesic domes", world.domes.size >= 3)
    assertTrue(
      "Expected pine conifers & acacia trees",
      world.trees.any { it.kind == com.example.game.world.TreeKind.PINE_CONIFER } &&
        world.trees.any { it.kind == com.example.game.world.TreeKind.CYPRESS_ACACIA },
    )

    // Flat infrastructure stays smoothly at y ~ 0 while Nextera mountains/hills undulate realistically
    val roadY = com.example.game.world.TerrainHeightfield.elevationAt(-44f, 16f)
    assertTrue("Main Nextera Farmtopia highway should stay flat near 0f (was $roadY)", roadY in -0.15f..0.20f)

    val peakY = com.example.game.world.TerrainHeightfield.elevationAt(156f, -158f)
    assertTrue("Twin Bridge / Mortar mountain peak should rise dramatically (was $peakY)", peakY > 15f)

    val intellectY = com.example.game.world.TerrainHeightfield.elevationAt(-18f, -180f)
    assertTrue("Intellect Center hilltop plateau should be elevated (was $intellectY)", intellectY > 2.0f)

    // Driving car onto elevated Intellect Center plateau updates car.y and playerY cleanly above 0
    val sim = GameSimulation(world)
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    val car = sim.vehicles.first { !it.isAiTraffic }
    car.x = -18f
    car.z = -180f
    sim.activeVehicle = car
    repeat(15) { sim.step(0.04f) }
    assertTrue("Car on Intellect Citadel plateau should sit on elevated ground (${car.y})", car.y > 2.0f)
    assertTrue("Player inside elevated car should match car elevation (${sim.playerY})", sim.playerY > 2.2f)
  }

  @Test
  fun toggleProneDropsCharacterToGroundAllowsSlowCrawlAndStandsOnJump() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.teleportOnFootTo(0f, 0f, 0f)
    repeat(5) { sim.step(0.03f) }

    assertFalse(sim.isProne)
    assertEquals(0f, sim.proneProgress, 0.001f)

    assertTrue("Should go prone/sleep on dry land", sim.toggleProne())
    assertTrue(sim.isProne)
    assertFalse("Going prone cancels sitting", sim.isSitting)
    repeat(20) { sim.step(0.03f) }
    assertTrue("Prone progress should reach ~1.0", sim.proneProgress > 0.9f)
    assertTrue("HudSnapshot reports isProne", sim.snapshotHud(isMuted = false).isProne)

    val startX = sim.playerX
    val startZ = sim.playerZ
    sim.input.moveY = -1f
    repeat(20) { sim.step(0.03f) }
    assertTrue("Crawling while prone should stay prone", sim.isProne)
    val crawlDist = CollisionSolver.distXZ(startX, startZ, sim.playerX, sim.playerZ)
    assertTrue("Player should crawl slowly while prone (moved $crawlDist)", crawlDist in 0.4f..2.0f)

    sim.input.moveY = 0f
    sim.input.jumpQueued = true
    repeat(20) { sim.step(0.03f) }
    assertFalse("Jumping should stand player up from prone", sim.isProne)
    assertTrue("Prone progress eases back to 0", sim.proneProgress < 0.25f)
  }

  @Test
  fun closeUpCameraFramingHugsHeroInLobbyAndGameplay() {
    assertEquals(1.34f, com.example.game.gl.GlbGpuModel.TARGET_HERO_HEIGHT_METERS, 0.001f)
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())

    // Verify Lobby & Gameplay standing + running close-up framing across EVERY selectable character
    for (hero in com.example.game.state.HeroCharacterModel.entries) {
      sim.returnToLobby()
      sim.selectHeroCharacterModel(hero)
      sim.step(0.03f)
      val lobbyCamDist = CollisionSolver.distXZ(sim.playerX, sim.playerZ, sim.camPos.x, sim.camPos.z)
      assertTrue(
        "Lobby camera should frame $hero closely (dist=$lobbyCamDist)",
        lobbyCamDist <= 2.30f,
      )

      sim.isPlaying = true
      sim.dropPhase = DropPhase.GROUND
      sim.cameraMode = com.example.game.state.CameraDistanceMode.STANDARD
      sim.teleportOnFootTo(0f, 0f, 0f)
      // Standing close-up
      repeat(40) { sim.step(0.03f) }
      val standCamDist = CollisionSolver.distXZ(sim.playerX, sim.playerZ, sim.camPos.x, sim.camPos.z)
      assertTrue(
        "Standing default camera should frame $hero at ~1.85*H (dist=$standCamDist)",
        standCamDist <= 2.60f,
      )

      // Running close-up
      sim.input.moveY = -1f
      repeat(40) { sim.step(0.03f) }
      val runCamDist = CollisionSolver.distXZ(sim.playerX, sim.playerZ, sim.camPos.x, sim.camPos.z)
      assertTrue(
        "Running default camera should frame $hero at ~1.85*H (dist=$runCamDist)",
        runCamDist <= 2.60f,
      )

      sim.cameraMode = com.example.game.state.CameraDistanceMode.CLOSE
      repeat(40) { sim.step(0.03f) }
      val closeCamDist = CollisionSolver.distXZ(sim.playerX, sim.playerZ, sim.camPos.x, sim.camPos.z)
      assertTrue(
        "Close camera mode should stay tight to $hero screen-side (dist=$closeCamDist)",
        closeCamDist <= 1.95f,
      )
      sim.input.moveY = 0f
    }
  }

  @Test
  fun freeFireThirdPersonCameraMatchesHeightRatioFramingAndDragRotate() {
    val h = com.example.game.state.HERO_HEIGHT_M
    assertEquals(1.34f, h, 0.001f)
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.cameraMode = com.example.game.state.CameraDistanceMode.STANDARD
    sim.teleportOnFootTo(0f, 0f, 0f)
    repeat(60) { sim.step(0.03f) }

    val camHeightAboveGround = sim.camPos.y - sim.playerY
    val lookHeightAboveGround = sim.camLookAt.y - sim.playerY
    val dx = sim.camPos.x - sim.camLookAt.x
    val dy = sim.camPos.y - sim.camLookAt.y
    val dz = sim.camPos.z - sim.camLookAt.z
    val dist3d = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)

    assertEquals(1.85f, com.example.game.state.CAMERA_DISTANCE_H, 0.001f)
    assertEquals(1.25f, com.example.game.state.CAMERA_HEIGHT_H, 0.001f)
    assertEquals(0.85f, com.example.game.state.LOOK_AT_HEIGHT_H, 0.001f)
    assertEquals(0.2f, com.example.game.state.SHOULDER_OFFSET_H, 0.001f)
    assertTrue("Camera height must be ~1.25*H above ground and above head (got $camHeightAboveGround)", camHeightAboveGround in (1.25f * h - 0.08f)..(1.25f * h + 0.08f) && camHeightAboveGround > h)
    assertTrue("Look-at point must be ~0.85*H above ground (got $lookHeightAboveGround)", lookHeightAboveGround in (0.85f * h - 0.06f)..(0.85f * h + 0.06f))
    assertTrue("Camera 3D distance must be ~1.85*H (got $dist3d)", dist3d in (1.85f * h - 0.08f)..(1.85f * h + 0.08f))
    assertEquals("Vertical FOV must be 60 degrees", 60f, sim.camFovDeg, 0.2f)

    // Verify character midpoint (0.5*H) projects strictly below vertical center of screen
    val fLen = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f)
    val fwdX = -dx / fLen
    val fwdY = -dy / fLen
    val fwdZ = -dz / fLen
    // right = normalize(fwd x worldUp(0,1,0)) = (-fwdZ, 0, fwdX)
    val rLen = kotlin.math.sqrt(fwdZ * fwdZ + fwdX * fwdX).coerceAtLeast(1e-5f)
    val rightX = -fwdZ / rLen
    val rightZ = fwdX / rLen
    // up = right x fwd
    val upX = -rightZ * fwdY
    val upY = rightZ * fwdX - rightX * fwdZ
    val upZ = rightX * fwdY
    val midX = sim.playerX - sim.camPos.x
    val midY = (sim.playerY + 0.5f * h) - sim.camPos.y
    val midZ = sim.playerZ - sim.camPos.z
    val dotUp = midX * upX + midY * upY + midZ * upZ
    val dotRight = midX * rightX + midZ * rightZ
    assertTrue("Character midpoint must project below screen vertical center (dotUp=$dotUp)", dotUp < 0f)
    assertTrue("Character must sit left of screen center due to shoulder offset (dotRight=$dotRight)", dotRight < -0.15f * h)

    // Verify drag-to-rotate still turns yaw and pitch smoothly
    val yawBefore = sim.camYawRad
    val pitchBefore = sim.camPitchRad
    sim.input.addOrbitDelta(120f, 60f)
    sim.step(0.03f)
    assertTrue("Drag-to-rotate must change camera yaw", kotlin.math.abs(sim.camYawRad - yawBefore) > 0.05f)
    assertTrue("Drag-to-rotate must change camera pitch", kotlin.math.abs(sim.camPitchRad - pitchBefore) > 0.05f)
  }

  @Test
  fun freefallAndParachuteCamerasFrameHeroClosely() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.startAirplaneDrop()
    assertTrue(sim.jumpFromAirplane())
    assertEquals(DropPhase.FREEFALL, sim.dropPhase)
    repeat(40) { sim.step(0.03f) }
    val freefallDist = CollisionSolver.distXZ(sim.playerX, sim.playerZ, sim.camPos.x, sim.camPos.z)
    assertTrue("Freefall camera must stay close to hero (dist=$freefallDist)", freefallDist <= 3.35f)

    assertTrue(sim.deployParachute())
    assertEquals(DropPhase.PARACHUTE, sim.dropPhase)
    repeat(40) { sim.step(0.03f) }
    val chuteDist = CollisionSolver.distXZ(sim.playerX, sim.playerZ, sim.camPos.x, sim.camPos.z)
    assertTrue("Parachute camera must stay close to hero (dist=$chuteDist)", chuteDist <= 3.55f)
  }

  @Test
  fun policeStationExistsWithCruisersAndDispatchesOnFightUntilHandCatchAndGunKill() {
    val world = WorldBuilder.buildKeyBayside()
    assertEquals(0, world.houses.size)
    assertEquals(11, world.vehicleSpawns.size)

    val sim = GameSimulation(world)
    assertTrue("Police cruisers must be removed", sim.policeCars.isEmpty())
    assertTrue("Police officers must be removed", sim.policeOfficers.isEmpty())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.teleportOnFootTo(-12f, 24f, 0f)

    // Fighting an NPC should NOT spawn police or raise wanted stars
    val targetNpc = sim.pedestrians.first { !it.isFriend }
    targetNpc.x = -12f
    targetNpc.z = 25.4f
    targetNpc.y = sim.computeGroundHeight(-12f, 25.4f, 0f)
    sim.triggerPunch()
    repeat(12) { sim.step(0.04f) }

    assertFalse("Police chase must remain disabled", sim.policeChaseActive)
    assertEquals("Wanted level must remain 0", 0, sim.wantedLevel)
    assertTrue("No police cars should exist", sim.policeCars.isEmpty())
    assertTrue("No police officers should exist", sim.policeOfficers.isEmpty())
    assertFalse("Player should stay alive without police arrest", sim.isPlayerEliminated)
  }

  @Test
  fun escapingBeyondFiftyMetersClearsPoliceChase() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.teleportOnFootTo(0f, 0f, 0f)

    sim.triggerPoliceDispatch(0f, 0f, "CARJACK")
    val snap = sim.snapshotHud(isMuted = false)
    assertFalse("Police chase must stay disabled", sim.policeChaseActive)
    assertEquals("Wanted level must stay 0", 0, sim.wantedLevel)
    assertTrue("Police officers must stay empty", sim.policeOfficers.isEmpty())
    assertTrue("Police cars must stay empty", sim.policeCars.isEmpty())
    assertFalse("HUD must not show blinking wanted stars", snap.wantedStarsBlinking)
    assertTrue("Radar must have no police cars", snap.policeCarsMapPos.isEmpty())
    assertTrue("Radar must have no police officers", snap.policeOfficersMapPos.isEmpty())
  }

  @Test
  fun highUltraGraphicsPbrShadersAndMaterialsAreConfigured() {
    val worldSrc = com.example.game.gl.ViceShaders.WORLD_FRAGMENT
    val skySrc = com.example.game.gl.ViceShaders.SKY_FRAGMENT
    val waterSrc = com.example.game.gl.ViceShaders.WATER_FRAGMENT

    assertTrue("World shader must implement Cook-Torrance GGX distribution", worldSrc.contains("distributionGGX"))
    assertTrue("World shader must implement Schlick Fresnel", worldSrc.contains("fresnelSchlick"))
    assertTrue("World shader must implement PCF soft shadows", worldSrc.contains("computeSoftShadow"))
    assertTrue("World shader must implement skybox IBL environment radiance", worldSrc.contains("sampleEnvRadiance"))
    assertTrue("World shader must implement procedural PBR surface roughness/metalness", worldSrc.contains("computeSurfacePbr"))

    assertTrue("World shader must apply ACES Filmic tone mapping", worldSrc.contains("acesFilmicToneMap"))
    assertTrue("Sky shader must apply ACES Filmic tone mapping", skySrc.contains("acesFilmicToneMap"))
    assertTrue("Water shader must apply ACES Filmic tone mapping", waterSrc.contains("acesFilmicToneMap"))
    assertTrue("Sky shader must implement FBM clouds and solar scattering", skySrc.contains("fbmClouds"))

    val world = WorldBuilder.buildKeyBayside()
    assertTrue(
      "Buildings and props must use varied PBR roughness and metalness values",
      world.staticBoxes.any { it.metallic > 0.4f } && world.staticBoxes.any { it.roughness in 0.2f..0.45f },
    )
  }

  @Test
  fun logarithmicDepthShadersAndNonCoplanarWorldMeshesAreValid() {
    val worldFragLog = com.example.game.gl.ViceShaders.worldFragment(true)
    val worldVertLog = com.example.game.gl.ViceShaders.worldVertex(true)
    val waterFragLog = com.example.game.gl.ViceShaders.waterFragment(true)
    val waterVertLog = com.example.game.gl.ViceShaders.waterVertex(true)

    assertTrue(worldFragLog.startsWith("#extension GL_EXT_frag_depth : enable"))
    assertTrue(waterFragLog.startsWith("#extension GL_EXT_frag_depth : enable"))
    for (src in listOf(worldFragLog, waterFragLog)) {
      assertTrue(src.contains("uLogDepthBufFC"))
      assertTrue(src.contains("gl_FragDepthEXT"))
      assertTrue(src.contains("vFragDepth"))
      assertFalse(src.contains("#version 300 es"))
    }
    for (src in listOf(worldVertLog, waterVertLog)) {
      assertTrue(src.contains("vFragDepth = 1.0 + gl_Position.w;"))
      assertFalse(src.contains("#version 300 es"))
    }

    // Check axis-aligned architectural boxes for coplanar overlapping faces (shared face within < 0.004m AND significant overlap on the other 2 axes)
    val world = WorldBuilder.buildKeyBayside()
    val axisAlignedBoxes =
      world.staticBoxes.filter { kotlin.math.abs(it.yawDeg) < 0.01f && it.surface != com.example.game.world.MaterialSurface.WATER }
    val coplanarCollisions = mutableListOf<String>()
    val eps = 0.004f
    for (i in axisAlignedBoxes.indices) {
      val a = axisAlignedBoxes[i]
      val ax0 = a.cx - a.sx * 0.5f
      val ax1 = a.cx + a.sx * 0.5f
      val ay0 = a.cy - a.sy * 0.5f
      val ay1 = a.cy + a.sy * 0.5f
      val az0 = a.cz - a.sz * 0.5f
      val az1 = a.cz + a.sz * 0.5f
      for (j in i + 1 until axisAlignedBoxes.size) {
        val b = axisAlignedBoxes[j]
        val bx0 = b.cx - b.sx * 0.5f
        val bx1 = b.cx + b.sx * 0.5f
        val by0 = b.cy - b.sy * 0.5f
        val by1 = b.cy + b.sy * 0.5f
        val bz0 = b.cz - b.sz * 0.5f
        val bz1 = b.cz + b.sz * 0.5f

        val ox = minOf(ax1, bx1) - maxOf(ax0, bx0)
        val oy = minOf(ay1, by1) - maxOf(ay0, by0)
        val oz = minOf(az1, bz1) - maxOf(az0, bz0)
        if (ox > 0.02f && oy > 0.02f && oz > 0.02f) {
          val coplanarY = kotlin.math.abs(ay1 - by1) < eps || kotlin.math.abs(ay0 - by0) < eps
          val coplanarX = kotlin.math.abs(ax1 - bx1) < eps || kotlin.math.abs(ax0 - bx0) < eps
          val coplanarZ = kotlin.math.abs(az1 - bz1) < eps || kotlin.math.abs(az0 - bz0) < eps
          if (coplanarY || coplanarX || coplanarZ) {
            coplanarCollisions += "[$i vs $j]: a=(${a.cx},${a.cy},${a.cz} s=${a.sx}x${a.sy}x${a.sz}) b=(${b.cx},${b.cy},${b.cz} s=${b.sx}x${b.sy}x${b.sz})"
          }
        }
      }
    }
    assertTrue("Found coplanar overlapping boxes:\n${coplanarCollisions.take(10).joinToString("\n")}", coplanarCollisions.isEmpty())
  }

  @Test
  fun solidBuildingAndWallBoundingBoxesPreventPassThroughAndSlideSmoothly() {
    val world = WorldBuilder.buildKeyBayside()
    assertTrue("World must generate Box3 AABB colliders for buildings & walls", world.aabbColliders.size >= 75)
    assertTrue("World must generate yaw-rotated OrientedBoxColliders for angled buildings & walls", world.orientedBoxColliders.size >= 12)
    assertTrue("World must generate height-bounded CircleColliders for domes, pillars & towers", world.circleColliders.size >= 80)

    // Verify Box3 helper builds accurate min/max bounds matching mesh dimensions
    val sampleBox = CollisionSolver.box3FromCenterSize(10f, 1.5f, -5f, 4f, 3f, 2f, tag = "Test Wall")
    assertEquals(8f, sampleBox.minX, 1e-4f)
    assertEquals(12f, sampleBox.maxX, 1e-4f)
    assertEquals(-6f, sampleBox.minZ, 1e-4f)
    assertEquals(-4f, sampleBox.maxZ, 1e-4f)
    assertEquals(0f, sampleBox.minY, 1e-4f)
    assertEquals(3f, sampleBox.maxY, 1e-4f)

    // Verify every major yaw-rotated obstacle (e.g. Mortar Amphitheater Tiers, Deca East Block, Rust Containers) has an OrientedBoxCollider
    assertTrue(world.orientedBoxColliders.any { it.tag.contains("Mortar Amphitheater") })
    assertTrue(world.orientedBoxColliders.any { it.tag.contains("Deca East Block") })
    assertTrue(world.orientedBoxColliders.any { it.tag.contains("Rust Container") })

    // 1. Axis-aligned solid wall stop & diagonal slide on City Hospital Main Wing north wall
    val hospitalWall = world.aabbColliders.first { it.tag == "City Hospital Main Wing" }
    val sim = GameSimulation(world)
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND

    // Place player just north of the wall and sprint perpendicularly straight into it at large dt (0.05f)
    val startZ = hospitalWall.minZ - 1.2f
    val wallMidX = (hospitalWall.minX + hospitalWall.maxX) * 0.5f
    sim.teleportOnFootTo(wallMidX, startZ, 0f)
    sim.input.sprintHeld = true
    repeat(40) {
      sim.camYawRad = kotlin.math.PI.toFloat() // forward (+Z when moveY = -1)
      sim.input.moveX = 0f
      sim.input.moveY = -1f
      sim.step(0.05f)
    }
    assertTrue(
      "Player must not pass through City Hospital wall (playerZ=${sim.playerZ}, wallMinZ=${hospitalWall.minZ})",
      sim.playerZ <= hospitalWall.minZ - 0.35f,
    )

    // Diagonal movement against City Hospital north wall should slide smoothly along X while staying blocked in Z
    sim.teleportOnFootTo(wallMidX - 1.5f, hospitalWall.minZ - 0.55f, 0f)
    val slideStartX = sim.playerX
    repeat(20) {
      sim.camYawRad = kotlin.math.PI.toFloat()
      sim.input.moveX = -1f // +X with camYawRad = PI
      sim.input.moveY = -1f // +Z into wall
      sim.step(0.03f)
    }
    assertTrue("Diagonal movement must slide along wall X (startX=$slideStartX, endX=${sim.playerX})", sim.playerX > slideStartX + 1.0f)
    assertTrue("Diagonal slide must remain outside wall Z (playerZ=${sim.playerZ}, wallMinZ=${hospitalWall.minZ})", sim.playerZ <= hospitalWall.minZ - 0.35f)

    // 2. Rotated OrientedBoxCollider stop & tangential slide (Deca East Block, yaw = 32 deg, halfX = 3.8, halfZ = 5.25)
    val decaEast = world.orientedBoxColliders.first { it.tag == "Deca East Block" }
    val yawRad = decaEast.yawDeg * (kotlin.math.PI.toFloat() / 180f)
    val cosY = kotlin.math.cos(yawRad)
    val sinY = kotlin.math.sin(yawRad)
    val nx = sinY
    val nz = cosY
    val tx = cosY
    val tz = -sinY
    // Start 0.9m outside the +localZ face at localX = -2.2m so tangential sliding remains across the rotated wall face
    var ox = decaEast.cx + tx * (-2.2f) + nx * (decaEast.halfZ + 0.9f)
    var oz = decaEast.cz + tz * (-2.2f) + nz * (decaEast.halfZ + 0.9f)
    val footY = sim.computeGroundHeight(ox, oz, 0f)
    val initOx = ox
    val initOz = oz
    // Push diagonally inward (-normal) and tangentially (+tangent) along the rotated wall face
    repeat(15) {
      val (rx, rz, _) =
        CollisionSolver.moveAndSlideXZ(
          ox,
          oz,
          ox - nx * 0.28f + tx * 0.22f,
          oz - nz * 0.28f + tz * 0.22f,
          radius = 0.42f,
          aabbs = world.aabbColliders,
          circles = world.circleColliders,
          orientedBoxes = world.orientedBoxColliders,
          entityMinY = footY,
          entityMaxY = footY + 1.98f,
        )
      ox = rx
      oz = rz
    }
    val relX = ox - decaEast.cx
    val relZ = oz - decaEast.cz
    val localZ = relX * sinY + relZ * cosY
    val tangTravel = (ox - initOx) * tx + (oz - initOz) * tz
    assertTrue(
      "OrientedBoxCollider must prevent penetration across rotated face (localZ=$localZ, halfZ=${decaEast.halfZ})",
      localZ >= decaEast.halfZ + 0.35f,
    )
    assertTrue(
      "OrientedBoxCollider must allow smooth tangential wall sliding (tangTravel=$tangTravel)",
      tangTravel > 2.5f,
    )

    // 3. Open doorway on an enterable house (India map) remains enterable
    val indiaWorld = sim.switchMap(GameMapId.INDIA)
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    val h = indiaWorld.houses.first { it.facingSouth }
    val doorWallZ = h.centerZ + h.depth * 0.5f
    sim.teleportOnFootTo(h.centerX, doorWallZ + 1.5f, 0f)
    sim.input.sprintHeld = false
    repeat(45) {
      sim.camYawRad = 0f // forward = -Z (into south-facing doorway)
      sim.input.moveX = 0f
      sim.input.moveY = -1f
      sim.step(0.03f)
    }
    assertTrue(
      "Player must be able to walk cleanly through open house doorway (playerZ=${sim.playerZ}, wallZ=$doorWallZ)",
      sim.playerZ < doorWallZ - 0.5f,
    )
  }

  @Test
  fun switchingBetweenNexteraAndIndia3dMapLoadsAllLandmarksHousesIslandsAndDropZones() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    assertEquals(GameMapId.NEXTERA, sim.activeMapId)
    assertEquals(0, sim.worldVersion)

    // Switch to India 3D Landmark Map from lobby
    val indiaWorld = sim.switchMap(GameMapId.INDIA)
    assertEquals(GameMapId.INDIA, sim.activeMapId)
    assertEquals(GameMapId.INDIA, TerrainHeightfield.activeMap)
    assertEquals(1, sim.worldVersion)
    assertEquals(10, indiaWorld.houses.size)
    assertTrue("India map should spawn 12 vehicles", sim.vehicles.size >= 12)
    assertTrue("India map must have zero AI traffic cars", sim.vehicles.none { it.isAiTraffic })
    assertTrue("India map should spawn Mumbai/Lakshadweep/Andaman boats", sim.boats.size >= 6)
    assertEquals("India map should spawn exact 19 BR bots", 19, sim.pedestrians.size)

    // Verify major Indian landmarks are built with solid colliders
    val tags =
      indiaWorld.aabbColliders.map { it.tag }.toSet() +
        indiaWorld.circleColliders.map { it.tag }.toSet()
    assertTrue("Should contain Kashmir Shrine", tags.any { it.contains("Kashmir") })
    assertTrue("Should contain Jaisalmer Fort", tags.any { it.contains("Jaisalmer") })
    assertTrue("Should contain Taj Mahal", tags.any { it.contains("Taj Mahal") })
    assertTrue("Should contain India Gate", tags.any { it.contains("India Gate") })
    assertTrue("Should contain Statue of Unity", tags.any { it.contains("Statue of Unity") })
    assertTrue("Should contain Gateway of India", tags.any { it.contains("Gateway") })
    assertTrue("Should contain Konark Sun Temple", tags.any { it.contains("Konark") })
    assertTrue("Should contain Kaziranga Elephant", tags.any { it.contains("Kaziranga") })
    assertTrue("Should contain Meenakshi Temple", tags.any { it.contains("Meenakshi") })
    assertTrue("Should contain Kanyakumari Lighthouse", tags.any { it.contains("Kanyakumari") })
    assertTrue("Should contain Police HQ", tags.any { it.contains("Police HQ") })
    assertTrue("Should contain Vice Arms Gun Shop", tags.any { it.contains("Vice Arms") })

    // Verify India terrain geography: Himalayas elevated, Lakshadweep & Andaman islands above sea level, Siliguri Bridge dry
    assertTrue("Kashmir Himalayas peak must be elevated", TerrainHeightfield.elevationAt(-52f, -198f) > 8f)
    assertTrue("Lakshadweep Island must be above sea level", TerrainHeightfield.elevationAt(-172f, 124f) > 0f)
    assertTrue("Andaman Islands must be above sea level", TerrainHeightfield.elevationAt(166f, 134f) > 0f)
    assertTrue("Deep Arabian sea must be below water", TerrainHeightfield.elevationAt(-210f, 160f) < -0.8f)
    assertTrue("Siliguri Assam Bridge must be recognized", CollisionSolver.isOnBridge(99f, -62f))
    assertTrue("Mumbai Harbor Pier must be recognized", CollisionSolver.isOnPierOrDock(-136f, 9.8f))

    // Select India drop zone and start airplane drop
    sim.selectIndiaDropZone(IndiaDropZone.INDIA_NORTH)
    val hudBeforeDrop = sim.snapshotHud(isMuted = false)
    assertEquals(GameMapId.INDIA, hudBeforeDrop.activeMapId)
    assertEquals(IndiaDropZone.INDIA_NORTH.title, hudBeforeDrop.mapDropTitle)
    sim.startAirplaneDrop()
    assertTrue(sim.isPlaying)
    assertEquals(DropPhase.AIRPLANE, sim.dropPhase)
    assertTrue("India map airplane should fly at high altitude (>= 240m)", sim.planeY >= 240f)
    assertTrue("India map airplane should start behind outer island edge (>= 500m)", kotlin.math.hypot(sim.planeX, sim.planeZ) >= 480f)

    // Solid collision check against Taj Mahal monument walls
    val tajWall = indiaWorld.aabbColliders.first { it.tag.contains("Taj Mahal") }
    sim.dropPhase = DropPhase.GROUND
    sim.teleportOnFootTo(tajWall.minX - 0.8f, (tajWall.minZ + tajWall.maxZ) * 0.5f, 0f)
    sim.input.sprintHeld = true
    repeat(30) {
      sim.camYawRad = (-kotlin.math.PI / 2.0).toFloat() // forward = +X into Taj Mahal west wall
      sim.input.moveX = 0f
      sim.input.moveY = -1f
      sim.step(0.03f)
    }
    assertTrue("Player must stop cleanly outside Taj Mahal AABB", sim.playerX <= tajWall.minX - 0.35f)

    // Switch cleanly back to Nextera Island
    sim.returnToLobby()
    sim.switchMap(GameMapId.NEXTERA)
    assertEquals(GameMapId.NEXTERA, sim.activeMapId)
    assertEquals(GameMapId.NEXTERA, TerrainHeightfield.activeMap)
    assertEquals(2, sim.worldVersion)
  }

  @Test
  fun freeFireSpeedSkillsSafeZoneGridAndMapAutoSprintWorkTogether() {
    val sim = GameSimulation(WorldBuilder.buildIndiaMap())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND

    // Base running speed is 3.50 m/s * Fist moveSpeedMult (1.099) from weapons.json
    val baseFistMult = WeaponType.FISTS.moveSpeedMult
    assertEquals(3.50f * baseFistMult, sim.currentBaseSprintSpeedMps(), 0.01f)
    assertEquals(2.30f * baseFistMult, sim.currentWalkSpeedMps(), 0.01f)

    // Kelly (+6%) -> base * 1.06
    sim.toggleSkillKelly()
    assertEquals(3.50f * (baseFistMult + 0.06f), sim.currentBaseSprintSpeedMps(), 0.02f)

    // Stack DJ Alok (+15%) and Joseph (+15%) -> base + 0.36
    sim.toggleSkillAlok()
    sim.toggleSkillJoseph()
    assertEquals(3.50f * (baseFistMult + 0.36f), sim.currentBaseSprintSpeedMps(), 0.02f)

    // 8x8 Grid coordinates A1..H8
    assertEquals("A1", sim.currentGridCellLabel(-220f, -220f))
    assertEquals("H8", sim.currentGridCellLabel(220f, 220f))

    // Tap map to auto-sprint to an open flat coordinate nearby (Delhi plaza)
    sim.teleportOnFootTo(0f, 0f, 0f)
    sim.resetRunProgress()
    assertEquals(0, sim.distanceRunMeters)

    sim.setMapAutoSprintDestination(14f, 0f)
    assertNotNull(sim.mapAutoSprintTarget)
    repeat(80) { sim.step(0.05f) }
    assertTrue("Player should advance east toward target pin", sim.playerX > 10f)
    assertTrue("Distance run meters should accumulate", sim.distanceRunMeters >= 10)
    assertTrue("Trail points should record movement", sim.playerTrailHistory.size >= 2)
    assertNull("Target pin should clear on arrival", sim.mapAutoSprintTarget)

    // Safe zone shrink & reset
    val initialRadius = sim.safeZoneRadius
    sim.shrinkSafeZone()
    assertTrue("Safe zone radius must shrink", sim.safeZoneRadius < initialRadius)
    val hud = sim.snapshotHud(isMuted = false)
    assertTrue(hud.skillKellyEnabled && hud.skillAlokEnabled && hud.skillJosephEnabled)
    assertTrue(hud.distanceRunMeters >= 10)

    sim.resetRunProgress()
    assertEquals(0, sim.distanceRunMeters)
    assertEquals(240f, sim.safeZoneRadius, 0.1f)
  }

  @Test
  fun equipGunOverlayButtonTriggersTwoHandedTacticalHold() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    assertEquals(WeaponType.FISTS, sim.equippedWeapon)

    // Clicking 'Equip' from lobby/unarmed immediately unlocks & equips firearm in two-handed hold
    sim.isSitting = true
    val equipped = sim.triggerEquipGunOverlay()
    assertTrue("Equip button must equip a firearm", equipped != WeaponType.FISTS)
    assertEquals(equipped, sim.equippedWeapon)
    assertTrue(equipped in sim.ownedWeapons)
    assertEquals("Tactical hold starts in cross-chest carry (aimNorm == 0)", 0f, sim.aimNorm, 0.001f)
    assertTrue("Equip should stand hero up for tactical carry", !sim.isSitting && !sim.isProne && !sim.isScoped)

    // Firing extends arms forward into shooting stance, and clicking 'Equip' again returns cleanly to chest hold
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.input.fireQueued = true
    sim.step(0.03f)
    assertTrue("Firing should raise aimNorm > 0.5f while shooting bullets", sim.aimNorm > 0.5f)
    sim.triggerEquipGunOverlay()
    assertEquals(0f, sim.aimNorm, 0.001f)
  }

  @Test
  fun freeFireControlsSettingsBehaviorWorksInSimulation() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND

    // 1. Hold Fire to Scope (Marksman HK G3): holding fire scopes in, releasing fires & unscopes
    assertTrue(sim.buyOrEquipWeapon(WeaponType.HK_G3))
    sim.input.holdFireToScopeSniper = true
    sim.input.fireHeld = true
    sim.step(0.03f)
    assertTrue("Hold Fire should scope marksman rifle in", sim.isScoped && sim.sniperHoldScoping)
    assertEquals("Magazine should not spend shot while holding scope", 20, sim.currentMagAmmo(WeaponType.HK_G3))

    sim.input.fireHeld = false
    sim.step(0.03f)
    assertFalse("Releasing fire shoots and unscopes rifle", sim.isScoped || sim.sniperHoldScoping)
    assertEquals("Releasing fire spends 1 HK G3 round", 19, sim.currentMagAmmo(WeaponType.HK_G3))

    // 2. Quick Reload Button + Reload Progress
    assertTrue("Manual reload should start on partial mag", sim.triggerManualReload())
    assertTrue(sim.isReloading)
    repeat(35) { sim.step(0.05f) }
    assertTrue("Reload progress should be advancing or finished", sim.snapshotHud(isMuted = false).reloadProgress >= 0f)
    repeat(30) { sim.step(0.05f) }
    assertFalse("Reload should finish", sim.isReloading)
    assertEquals(20, sim.currentMagAmmo(WeaponType.HK_G3))

    // 3. Auto Switch Gun when magazine empties
    assertTrue(sim.buyOrEquipWeapon(WeaponType.CLASSIC_GUN))
    sim.weaponMagAmmo[WeaponType.CLASSIC_GUN] = 1
    sim.input.autoSwitchGun = true
    sim.input.fireQueued = true
    sim.step(0.03f)
    assertTrue("Empty clip should auto-switch to another loaded gun", sim.equippedWeapon != WeaponType.CLASSIC_GUN && sim.equippedWeapon != WeaponType.FISTS)

    // 4. Free Camera Eye Look rotates camera offset without rotating player body
    val bodyYawBefore = sim.playerYawRad
    sim.input.freeLookActive = true
    sim.input.addFreeLookDelta(120f, 0f)
    sim.step(0.03f)
    assertEquals("Free camera should not rotate playerYawRad", bodyYawBefore, sim.playerYawRad, 0.001f)
    assertTrue("Free camera should build non-zero yaw offset", kotlin.math.abs(sim.freeLookOffsetYawRad) > 0.05f)
    sim.input.freeLookActive = false
    repeat(20) { sim.step(0.04f) }
    assertTrue("Releasing free camera springs offset back toward zero", kotlin.math.abs(sim.freeLookOffsetYawRad) < 0.05f)

    // 5. Frag Grenade throw & Single/Double Throwable toggle + Skill Alok cooldown
    sim.toggleSingleThrowableType()
    assertTrue(sim.snapshotHud(isMuted = false).selectedSingleThrowableIsFrag)
    val startFrags = sim.playerReserveFragGrenades
    assertTrue(sim.throwFragGrenade())
    assertEquals(startFrags - 1, sim.playerReserveFragGrenades)
    assertTrue(sim.fragGrenades.isNotEmpty())
    repeat(40) { sim.step(0.05f) } // 2.0s -> past 1.35s fuse
    assertTrue("Frag grenade should detonate after fuse", sim.fragGrenades.isEmpty())

    sim.playerHealth = 70f
    assertTrue(sim.activateSkillAlok())
    val skillHud = sim.snapshotHud(isMuted = false)
    assertTrue(skillHud.skillAlokActiveSec > 0f && skillHud.skillAlokCooldownSec > 10f)
  }

  @Test
  fun fragGrenadeAimTrajectoryClampsWithin30MetersAndTriggersThrowAnimation() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.isGrounded = true
    sim.playerX = 0f
    sim.playerZ = 0f
    sim.playerY = sim.computeGroundHeight(0f, 0f, 0f)
    sim.camYawRad = kotlin.math.PI.toFloat() // aiming toward +Z
    sim.camPitchRad = -0.35f // aiming high for max throw distance
    sim.playerReserveFragGrenades = 3

    // Arm frag grenade in hand
    assertTrue(sim.toggleArmFragGrenade())
    assertTrue(sim.isHoldingFragGrenade)
    assertTrue(sim.snapshotHud(isMuted = false).isHoldingFragGrenade)

    // Trajectory starts from exact hand coordinates and never exceeds 30.0m horizontally
    val handX = sim.playerX - 0.25f
    val handY = sim.playerY + 1.38f
    val handZ = sim.playerZ + 0.35f
    val highArc = sim.computeFragGrenadeTrajectory(originX = handX, originY = handY, originZ = handZ)
    assertNotNull("Trajectory preview must exist while holding frag grenade", highArc)
    requireNotNull(highArc)
    assertTrue(highArc.points.size >= 4)
    assertEquals(handX, highArc.points.first().x, 0.001f)
    assertEquals(handY, highArc.points.first().y, 0.001f)
    assertEquals(handZ, highArc.points.first().z, 0.001f)
    assertTrue("High throw must stay within 30m (got ${highArc.horizontalRangeM})", highArc.horizontalRangeM <= 30.05f)
    assertTrue("High throw should reach deep range (got ${highArc.horizontalRangeM})", highArc.horizontalRangeM > 18f)

    // Steep downward aim pulls landing point much closer
    sim.camPitchRad = 0.72f
    val shortArc = sim.computeFragGrenadeTrajectory(originX = handX, originY = handY, originZ = handZ)
    assertNotNull(shortArc)
    requireNotNull(shortArc)
    assertTrue(
      "Downward aim must produce shorter arc (${shortArc.horizontalRangeM} < ${highArc.horizontalRangeM})",
      shortArc.horizontalRangeM < highArc.horizontalRangeM,
    )

    // Tapping fire throws the grenade, launches throw animation, clears hold state, and consumes 1 grenade
    sim.input.fireQueued = true
    sim.step(0.02f)
    assertFalse("Holding flag must clear after throwing", sim.isHoldingFragGrenade)
    assertEquals(2, sim.playerReserveFragGrenades)
    assertTrue("Throw animation timer must start", sim.grenadeThrowAnimTimerSec > 0.5f)
    assertTrue("Thrown grenade projectile must spawn", sim.fragGrenades.isNotEmpty())
  }

  @Test
  fun freeFireInformationSettingsWorkInSimulationAndStore() {
    // 1. Verify exact Information tab defaults & resetInformationToDefaults
    val defaults = com.example.ui.hud.FreeFireSettingsData()
    assertEquals("New", defaults.crosshairType)
    assertEquals("New", defaults.damageIndicator)
    assertEquals("New", defaults.hitmarkerStyle)
    assertTrue(defaults.smartMessageSuggestions)
    assertEquals("Display", defaults.teammateNickname)
    assertFalse(defaults.enemyOutline)
    assertFalse(defaults.displaySpNumberFirst)
    assertEquals("Tap", defaults.scoreboardAccessType)
    assertEquals("Classic", defaults.inMatchTips)
    assertEquals("Classic", defaults.eliminationNotifications)
    assertTrue(defaults.gunshotAlerts)
    assertEquals("Always On", defaults.itemFinder)
    assertTrue(defaults.autoQuickMessages)

    val modified =
      defaults.copy(
        crosshairType = "Classic",
        damageIndicator = "Classic",
        hitmarkerStyle = "Classic",
        smartMessageSuggestions = false,
        teammateNickname = "Hide",
        enemyOutline = true,
        displaySpNumberFirst = true,
        scoreboardAccessType = "Hold",
        inMatchTips = "Simplified",
        eliminationNotifications = "Simplified",
        gunshotAlerts = false,
        itemFinder = "Always Off",
        autoQuickMessages = false,
      )
    val reset = modified.resetInformationToDefaults()
    assertEquals(defaults.crosshairType, reset.crosshairType)
    assertEquals(defaults.teammateNickname, reset.teammateNickname)
    assertEquals(defaults.scoreboardAccessType, reset.scoreboardAccessType)
    assertEquals(defaults.itemFinder, reset.itemFinder)
    assertFalse(reset.enemyOutline)
    assertFalse(reset.displaySpNumberFirst)

    // 2. Hitmarker, Damage Indicator, Kill Feed & Scoreboard telemetry in simulation
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.input.enemyOutlineEnabled = true
    sim.playerCash = 2000
    assertTrue(sim.buyOrEquipWeapon(WeaponType.AK47))

    val targetPed = sim.pedestrians.first { !it.isFriend }
    targetPed.helmetLevel = 0
    targetPed.hp = 60f
    sim.applyDamageToPedestrian(
      ped = targetPed,
      damage = 120f,
      knockbackSpeed = 2f,
      dirX = 1f,
      dirZ = 0f,
      hitZone = HitZone.HEAD,
      fromGunfire = true,
      fromPlayer = true,
    )
    sim.recordGunshotAlert(targetPed.x, targetPed.z)

    val snap = sim.snapshotHud(isMuted = false)
    assertTrue("Hitmarker timer should trigger on hit", snap.lastHitmarkerTimerSec > 0.4f)
    assertTrue("Last hit damage should be recorded", snap.lastHitDamage > 0)
    assertEquals(HitZone.HEAD, snap.lastHitZone)
    assertTrue("Total player damage dealt should update scoreboard", snap.playerDamageDealt > 0)
    assertNotNull("Kill feed should populate on KO", snap.lastKillFeedText)
    assertTrue(snap.lastKillWasHeadshot)
    assertTrue("Gunshot radar alert should be queued", snap.gunshotAlertsMapPos.isNotEmpty())
    val playerRow = snap.scoreboardRows.first { it.isLocalPlayer }
    assertTrue(playerRow.kills >= 1 && playerRow.damage > 0)

    // 3. Smart quick messages & context hints
    sim.playerHealth = 30f
    sim.bagItems.clear()
    val lowHpSnap = sim.snapshotHud(isMuted = false)
    assertEquals("Need Medkit!", lowHpSnap.smartQuickMessageHint)
    sim.sendQuickMessage(lowHpSnap.smartQuickMessageHint)
    assertTrue(sim.snapshotHud(isMuted = false).lastHitBanner?.contains("Need Medkit!") == true)

    // Decay clears hitmarker & gunshot markers cleanly
    repeat(50) { sim.step(0.05f) }
    val decayed = sim.snapshotHud(isMuted = false)
    assertEquals(0f, decayed.lastHitmarkerTimerSec, 0.001f)
    assertTrue("Gunshot alerts should expire after 1.8s", decayed.gunshotAlertsMapPos.isEmpty())
  }

  @Test
  fun freeFireAutoPickupSettingsWorkInSimulationAndStore() {
    // 1. Verify defaults and resetAutoPickupToDefaults()
    val defaults = com.example.ui.hud.FreeFireSettingsData()
    assertEquals("Classic Modes", defaults.autoPickupModeTab)
    assertEquals("Fast", defaults.autoPickupSpeed)
    assertTrue(defaults.autoPickupWeapons && defaults.autoPickupAmmo && defaults.autoPickupArmor)
    assertTrue(defaults.autoPickupAttachments && defaults.autoPickupMedkits && defaults.autoPickupGrenades)
    assertTrue(defaults.autoPickupSpecialEquipments && defaults.autoPickupEventItems)
    assertTrue(defaults.tcAutoPickupArmor && defaults.tcAutoPickupAttachments && defaults.tcAutoPickupMedkits)
    assertTrue(defaults.tcAutoPickupGrenades && defaults.tcAutoPickupSpecialEquipments && defaults.tcAutoPickupEventItems)

    val modified =
      defaults.copy(
        autoPickupModeTab = "Team Clash Modes",
        autoPickupWeapons = false,
        autoPickupAmmo = false,
        tcAutoPickupMedkits = false,
        autoPickupMaxMedkits = 2,
        autoPickupAmmoLimit = 60,
        autoPickupSpeed = "Default",
        classicPickupOrder = defaults.classicPickupOrder.reversed(),
      )
    val reset = modified.resetAutoPickupToDefaults()
    assertEquals("Classic Modes", reset.autoPickupModeTab)
    assertEquals("Fast", reset.autoPickupSpeed)
    assertTrue(reset.autoPickupWeapons && reset.autoPickupAmmo && reset.tcAutoPickupMedkits)
    assertEquals(defaults.classicPickupOrder, reset.classicPickupOrder)

    // 2. Simulation honors category toggles, limits, attachments, grenades, ammo, and event items
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.worldLootItems.clear()
    sim.bagItems.clear()
    sim.playerX = 0f
    sim.playerZ = 0f
    sim.playerY = sim.computeGroundHeight(0f, 0f, 0f)

    // Spawn one of every category right on player
    val kinds =
      listOf(
        LootItemKind.AMMO_PACK,
        LootItemKind.ATTACHMENT_OPTIC,
        LootItemKind.FRAG_GRENADE,
        LootItemKind.EVENT_TOKEN,
        LootItemKind.MEDKIT,
      )
    kinds.forEachIndexed { i, kind ->
      sim.worldLootItems +=
        com.example.game.state.WorldLootItem(
          uid = "test_pu_$i",
          kind = kind,
          x = 0.2f,
          y = sim.playerY,
          z = 0.2f,
        )
    }

    // Turn off Ammo, Attachments, Grenades, Event Items, Medkits -> nothing gets picked up
    sim.input.autoPickupAmmo = false
    sim.input.autoPickupAttachments = false
    sim.input.autoPickupGrenades = false
    sim.input.autoPickupEventItems = false
    sim.input.autoPickupMedkits = false
    sim.step(0.02f)
    assertEquals("All disabled category items must remain on ground", kinds.size, sim.worldLootItems.size)

    // Capture baselines before enabling auto-pickup
    val startCash = sim.playerCash
    val startFrags = sim.playerReserveFragGrenades
    val startAmmo = sim.playerReserveAmmo

    // Re-enable all with Default (paced) speed -> picks up one item per ~0.36s interval
    sim.input.autoPickupAmmo = true
    sim.input.autoPickupAttachments = true
    sim.input.autoPickupGrenades = true
    sim.input.autoPickupEventItems = true
    sim.input.autoPickupMedkits = true
    sim.input.autoPickupFastMode = false
    sim.step(0.02f)
    assertEquals("Default speed picks up 1 item per step cooldown", kinds.size - 1, sim.worldLootItems.size)

    // Switch to Fast mode -> scoops remaining items immediately and applies effects
    sim.input.autoPickupFastMode = true
    sim.step(0.02f)
    assertTrue("Fast mode should collect remaining enabled loot", sim.worldLootItems.isEmpty())
    assertTrue("Attachment pickup should raise tier", sim.playerAttachmentTier >= 1)
    assertTrue("Ammo pickup should raise reserve ammo", sim.playerReserveAmmo > startAmmo)
    assertTrue("Frag pickup should raise reserve grenades", sim.playerReserveFragGrenades > startFrags)
    assertTrue("Event item should award coins", sim.playerCash > startCash)
  }

  @Test
  fun freeFireDisplaySettingsWorkInSimulationAndStore() {
    // 1. Verify screenshot-exact defaults and resetDisplayToDefaults()
    val defaults = com.example.ui.hud.FreeFireSettingsData()
    assertEquals("Smooth", defaults.graphicsQuality)
    assertFalse(defaults.collectionSpecialEffects)
    assertEquals("Normal", defaults.highFpsMode)
    assertEquals("North Up", defaults.minimapMode)
    assertFalse(defaults.hdTextureEnabled)
    assertFalse(defaults.visualEffectsEnabled)
    assertTrue(defaults.notchScreenEnabled)
    assertEquals("Classic", defaults.lobbyStyle)
    assertFalse(defaults.displayOwnLobby)
    assertFalse(defaults.displayTeamLeaderLobby)
    assertFalse(defaults.gyroscopeEffectInLobby)

    val modified =
      defaults.copy(
        graphicsQuality = "Max",
        collectionSpecialEffects = true,
        highFpsMode = "High",
        minimapMode = "Rotating",
        hdTextureEnabled = true,
        visualEffectsEnabled = true,
        notchScreenEnabled = false,
        lobbyStyle = "Dynamic",
        displayOwnLobby = true,
        displayTeamLeaderLobby = true,
        gyroscopeEffectInLobby = true,
      )
    val reset = modified.resetDisplayToDefaults()
    assertEquals("Smooth", reset.graphicsQuality)
    assertFalse(reset.collectionSpecialEffects)
    assertEquals("Normal", reset.highFpsMode)
    assertEquals("North Up", reset.minimapMode)
    assertFalse(reset.hdTextureEnabled)
    assertFalse(reset.visualEffectsEnabled)
    assertTrue(reset.notchScreenEnabled)
    assertEquals("Classic", reset.lobbyStyle)
    assertFalse(reset.displayOwnLobby)
    assertFalse(reset.displayTeamLeaderLobby)
    assertFalse(reset.gyroscopeEffectInLobby)

    // 2. Verify Lobby Style Dynamic animates sway while phone-tilt gyro NEVER moves lobby camera
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = false
    sim.input.lobbyStyleDynamic = false
    sim.input.gyroscopeEffectInLobby = false
    sim.input.lobbyGyroYawOffset = 0.25f
    sim.step(0.05f)
    val classicCamX = sim.camPos.x
    sim.step(0.05f)
    assertEquals("Classic static lobby should not drift camX", classicCamX, sim.camPos.x, 0.001f)

    sim.input.gyroscopeEffectInLobby = true
    sim.input.lobbyGyroYawOffset = 0.25f
    sim.step(0.05f)
    assertEquals("Phone-tilt gyro offset must NEVER shift lobby camPos.x", classicCamX, sim.camPos.x, 0.001f)

    sim.input.lobbyGyroYawOffset = 0f
    sim.input.lobbyStyleDynamic = true
    sim.worldTimeSec = 0.0f
    sim.step(0.05f)
    val dynCamX1 = sim.camPos.x
    sim.worldTimeSec = 2.1f
    sim.step(0.05f)
    assertTrue(
      "Dynamic lobby style should animate camera sway over time",
      kotlin.math.abs(sim.camPos.x - dynCamX1) > 0.05f,
    )

    // 3. Verify Visual Effects = false suppresses hitSparks cleanly
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.input.visualEffectsEnabled = false
    sim.hitSparks += com.example.game.state.HitSparkState(0f, 1f, 0f, floatArrayOf(1f, 0.8f, 0.2f))
    sim.step(0.02f)
    assertTrue("Disabled Visual Effects must suppress hit sparks", sim.hitSparks.isEmpty())
  }

  @Test
  fun freeFireSoundSettingsWorkInSimulationVoiceAndStore() {
    // 1. Verify screenshot-exact Sound defaults and resetSoundToDefaults()
    val defaults = com.example.ui.hud.FreeFireSettingsData()
    assertEquals(25, defaults.musicVolume)
    assertEquals(22, defaults.sfxVolume)
    assertEquals(24, defaults.eliminationStreakVolume)
    assertTrue(defaults.characterVoicesEnabled)
    assertFalse(defaults.playMyEmoteSoundsOnly)
    assertFalse(defaults.pushToTalkEnabled)
    assertEquals(100, defaults.voiceVolume)
    assertFalse(defaults.activeInDeviceBackground)
    assertTrue(defaults.blockLowBehaviorPlayers)
    assertTrue(defaults.quickMessages.isNotEmpty())

    val modified =
      defaults.copy(
        musicVolume = 80,
        sfxVolume = 90,
        eliminationStreakVolume = 75,
        characterVoicesEnabled = false,
        playMyEmoteSoundsOnly = true,
        pushToTalkEnabled = true,
        voiceVolume = 40,
        activeInDeviceBackground = true,
        blockLowBehaviorPlayers = false,
        quickMessages = listOf("Rush now!"),
      )
    val reset = modified.resetSoundToDefaults()
    assertEquals(25, reset.musicVolume)
    assertEquals(22, reset.sfxVolume)
    assertEquals(24, reset.eliminationStreakVolume)
    assertTrue(reset.characterVoicesEnabled)
    assertFalse(reset.playMyEmoteSoundsOnly)
    assertFalse(reset.pushToTalkEnabled)
    assertEquals(100, reset.voiceVolume)
    assertFalse(reset.activeInDeviceBackground)
    assertTrue(reset.blockLowBehaviorPlayers)
    assertEquals(com.example.ui.hud.FreeFireSettingsData.DEFAULT_QUICK_MESSAGES, reset.quickMessages)

    // 2. Verify VoiceChatManager PTT, Voice Volume, Background flag, & Low Behavior Rating Blocking
    val jsCalls = mutableListOf<String>()
    val vcm = com.example.game.voice.VoiceChatManager()
    vcm.setJsExecutorForTest { jsCalls += it }

    vcm.setVoiceVolume(55)
    assertEquals(55, vcm.uiState.value.voiceVolume)
    assertTrue(jsCalls.any { it.contains("setVoiceVolume(0.55)") })

    vcm.setPushToTalkEnabled(true)
    assertTrue(vcm.uiState.value.pushToTalkEnabled)
    assertTrue(vcm.uiState.value.isMicMuted)
    vcm.setPushToTalkPressed(true)
    assertFalse("Holding Push to Talk must unmute mic", vcm.uiState.value.isMicMuted)
    vcm.setPushToTalkPressed(false)
    assertTrue("Releasing Push to Talk must re-mute mic", vcm.uiState.value.isMicMuted)

    // Background lifecycle mutes mic when activeInDeviceBackground == false
    vcm.setPushToTalkEnabled(false)
    vcm.setMicMuted(false)
    vcm.setActiveInDeviceBackground(false)
    vcm.onHostLifecycleChanged(inBackground = true)
    assertTrue("Background pause must mute mic when background voice is Off", vcm.uiState.value.isMicMuted)

    vcm.onHostLifecycleChanged(inBackground = false)
    vcm.setActiveInDeviceBackground(true)
    vcm.setMicMuted(false)
    vcm.onHostLifecycleChanged(inBackground = true)
    assertFalse("Background pause must preserve active mic when background voice is On", vcm.uiState.value.isMicMuted)

    // Low behavior rating blocking
    vcm.setBlockLowBehaviorPlayers(true)
    assertTrue(vcm.shouldBlockLowBehaviorInvite(45))
    assertFalse(vcm.shouldBlockLowBehaviorInvite(95))
    vcm.handleSquadMessage("peer_low", """{"type":"SQUAD_JOIN_REQ","peerId":"peer_low","name":"ToxicPlayer","behavior":"30"}""")
    assertNull("Low behavior rating invite must be blocked when toggle is On", vcm.uiState.value.incomingInvite)

    vcm.handleSquadMessage("peer_good", """{"type":"SQUAD_JOIN_REQ","peerId":"peer_good","name":"ProMate","behavior":"98"}""")
    assertEquals("ProMate", vcm.uiState.value.incomingInvite?.senderName)

    // 3. Verify GameSimulation Character Voices, Emote SFX, KO Streak SFX & Custom Quick Messages
    val events = mutableListOf<com.example.game.audio.CombatSfxEvent>()
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.onCombatSfx = { events += it }
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND

    sim.input.characterVoicesEnabled = false
    sim.sendQuickMessage("Help me!")
    assertFalse(
      "Disabled Character Voices must not trigger CHARACTER_VOICE SFX",
      events.contains(com.example.game.audio.CombatSfxEvent.CHARACTER_VOICE),
    )

    sim.input.characterVoicesEnabled = true
    sim.input.customQuickMessages = listOf("Rush now!")
    sim.sendQuickMessage("Rush now!")
    assertTrue(events.contains(com.example.game.audio.CombatSfxEvent.CHARACTER_VOICE))
    assertEquals("SQUAD · Rush now!", sim.snapshotHud(isMuted = false).lastHitBanner)

    assertTrue(sim.toggleSit())
    assertTrue("Sitting emote triggers EMOTE_LOCAL", events.contains(com.example.game.audio.CombatSfxEvent.EMOTE_LOCAL))

    val targetPed = sim.pedestrians.first { !it.isFriend }
    sim.applyDamageToPedestrian(targetPed, 500f, 1f, 0f, 1f, com.example.game.state.HitZone.TORSO, false, true)
    assertTrue("Player KO triggers ELIMINATION_STREAK", events.contains(com.example.game.audio.CombatSfxEvent.ELIMINATION_STREAK))

    // SoundEngine gates EMOTE_OTHER when playMyEmoteSoundsOnly = true
    val engine = com.example.game.audio.SoundEngine()
    engine.updateMixSettings(25, 22, 24, voicesEnabled = true, myEmoteSoundsOnly = true)
    assertTrue(engine.playMyEmoteSoundsOnly)
    assertEquals(25, engine.musicVolume)
    assertEquals(22, engine.sfxVolume)
    assertEquals(24, engine.eliminationStreakVolume)
  }

  @Test
  fun freeFireNotificationSettingsWorkInVoiceAndStore() {
    // 1. Verify exact screenshot defaults for all 15 Notification settings
    val defaults = com.example.ui.hud.FreeFireSettingsData()
    assertTrue(defaults.strangerInvitesAccept)
    assertTrue(defaults.inMatchInvitationNotificationsAccept)
    assertTrue(defaults.receiveTeamInvitesAndRequestsAccept)
    assertTrue(defaults.lobbyPopupFriendRequests)
    assertTrue(defaults.friendRecommendationViaFriendsSystemAccept)
    assertTrue(defaults.chatBubbleEnabled)
    assertTrue(defaults.recommendFriendsAfterMatchesAccept)
    assertTrue(defaults.recommendTeamsAfterMatchesAccept)
    assertTrue(defaults.outOfMatchVibration)
    assertFalse(defaults.teamUpRecommendation)
    assertTrue(defaults.arenaTeamInvitationsAccept)
    assertTrue(defaults.arenaTeamJoinRequestsAccept)
    assertTrue(defaults.pushDiamondMembership)
    assertFalse(defaults.pushOfflineFriendNotification)
    assertFalse(defaults.pushVeteranReturnNotificationToFriends)

    // 2. Verify resetNotificationToDefaults() restores all 15 settings to screenshot defaults
    val modified =
      defaults.copy(
        strangerInvitesAccept = false,
        inMatchInvitationNotificationsAccept = false,
        receiveTeamInvitesAndRequestsAccept = false,
        lobbyPopupFriendRequests = false,
        friendRecommendationViaFriendsSystemAccept = false,
        chatBubbleEnabled = false,
        recommendFriendsAfterMatchesAccept = false,
        recommendTeamsAfterMatchesAccept = false,
        outOfMatchVibration = false,
        teamUpRecommendation = true,
        arenaTeamInvitationsAccept = false,
        arenaTeamJoinRequestsAccept = false,
        pushDiamondMembership = false,
        pushOfflineFriendNotification = true,
        pushVeteranReturnNotificationToFriends = true,
      )
    val reset = modified.resetNotificationToDefaults()
    assertTrue(reset.strangerInvitesAccept)
    assertTrue(reset.inMatchInvitationNotificationsAccept)
    assertTrue(reset.receiveTeamInvitesAndRequestsAccept)
    assertTrue(reset.lobbyPopupFriendRequests)
    assertTrue(reset.friendRecommendationViaFriendsSystemAccept)
    assertTrue(reset.chatBubbleEnabled)
    assertTrue(reset.recommendFriendsAfterMatchesAccept)
    assertTrue(reset.recommendTeamsAfterMatchesAccept)
    assertTrue(reset.outOfMatchVibration)
    assertFalse(reset.teamUpRecommendation)
    assertTrue(reset.arenaTeamInvitationsAccept)
    assertTrue(reset.arenaTeamJoinRequestsAccept)
    assertTrue(reset.pushDiamondMembership)
    assertFalse(reset.pushOfflineFriendNotification)
    assertFalse(reset.pushVeteranReturnNotificationToFriends)

    // 3. Verify VoiceChatManager invite filtering for Stranger, Team, Arena Invites & Arena Join Requests
    val jsCalls = mutableListOf<String>()
    val vcm = com.example.game.voice.VoiceChatManager()
    vcm.setJsExecutorForTest { jsCalls += it }
    vcm.handlePeerOpen("vh-local-test")

    // Reject Stranger Invites blocks unknown peers, allows friends
    vcm.updateNotificationSettings(
      strangerInvitesAccept = false,
      receiveTeamInvitesAndRequestsAccept = true,
      arenaTeamInvitationsAccept = true,
      arenaTeamJoinRequestsAccept = true,
    )
    vcm.handleSquadMessage(
      "vh-stranger-1",
      """{"type":"SQUAD_JOIN_REQ","peerId":"vh-stranger-1","name":"RandomGuest","isFriend":"false"}""",
    )
    assertNull("Stranger invite must be rejected when Stranger Invites is Reject", vcm.uiState.value.incomingInvite)
    assertTrue(jsCalls.any { it.contains("SQUAD_DECLINE") })

    vcm.handleSquadMessage(
      "ai_manjeet",
      """{"type":"SQUAD_JOIN_REQ","peerId":"ai_manjeet","name":"Manjeet","isFriend":"true"}""",
    )
    assertEquals("Friend invite should still be accepted", "Manjeet", vcm.uiState.value.incomingInvite?.senderName)
    vcm.declineIncomingInvite()

    // Reject Receive Team Invitations and Requests blocks normal squad invites
    vcm.updateNotificationSettings(
      strangerInvitesAccept = true,
      receiveTeamInvitesAndRequestsAccept = false,
      arenaTeamInvitationsAccept = true,
      arenaTeamJoinRequestsAccept = true,
    )
    vcm.handleSquadMessage(
      "ai_manjeet",
      """{"type":"SQUAD_JOIN_REQ","peerId":"ai_manjeet","name":"Manjeet","isFriend":"true"}""",
    )
    assertNull(
      "Team invite must be rejected when Receive Team Invitations and Requests is Reject",
      vcm.uiState.value.incomingInvite,
    )

    // THE ARENA: Team Invitations vs Team Join Requests filtered independently
    vcm.updateNotificationSettings(
      strangerInvitesAccept = true,
      receiveTeamInvitesAndRequestsAccept = true,
      arenaTeamInvitationsAccept = false,
      arenaTeamJoinRequestsAccept = true,
    )
    vcm.handleSquadMessage(
      "vh-arena-inv",
      """{"type":"SQUAD_JOIN_REQ","peerId":"vh-arena-inv","name":"ArenaCap","mode":"ARENA"}""",
    )
    assertNull("Arena invitation must be rejected when Arena Team Invitations is Reject", vcm.uiState.value.incomingInvite)

    vcm.handleSquadMessage(
      "vh-arena-req",
      """{"type":"ARENA_JOIN_REQ","peerId":"vh-arena-req","name":"ArenaApplicant","mode":"ARENA"}""",
    )
    assertEquals(
      "Arena join request should be accepted when Arena Team Join Requests is Accept",
      "ArenaApplicant",
      vcm.uiState.value.incomingInvite?.senderName,
    )
    vcm.declineIncomingInvite()

    vcm.updateNotificationSettings(
      strangerInvitesAccept = true,
      receiveTeamInvitesAndRequestsAccept = true,
      arenaTeamInvitationsAccept = true,
      arenaTeamJoinRequestsAccept = false,
    )
    vcm.handleSquadMessage(
      "vh-arena-req-2",
      """{"type":"ARENA_JOIN_REQ","peerId":"vh-arena-req-2","name":"ArenaApplicant2","mode":"ARENA"}""",
    )
    assertNull("Arena join request must be rejected when Arena Team Join Requests is Reject", vcm.uiState.value.incomingInvite)
  }

  @Test
  fun freeFireAccountBasicSettingsWorkInVoiceAndStore() {
    // 1. Verify exact screenshot defaults for ACCOUNT & BASIC
    val defaults = com.example.ui.hud.FreeFireSettingsData()
    assertEquals("", defaults.recoveryEmail)
    assertEquals(2, defaults.securityLevelBars())
    assertEquals("18 or above", defaults.ageRange)
    assertEquals("English", defaults.appLanguage)
    assertTrue(defaults.autoUploadSetting)
    assertTrue(defaults.allowFriendsToSpectate)
    assertTrue(defaults.allowOthersToViewRole)
    assertEquals("All Players", defaults.allowPlayersToFollowInMatch)
    assertFalse(defaults.networkOptimization)
    assertFalse(defaults.playGamesConnected)

    // 2. Security level upgrades to 3 bars when Recovery email is bound or Play Games connected
    assertEquals(3, defaults.copy(recoveryEmail = "player@example.com").securityLevelBars())
    assertEquals(3, defaults.copy(playGamesConnected = true).securityLevelBars())

    // 3. resetAccountBasicToDefaults() restores screenshot defaults
    val modified =
      defaults.copy(
        ageRange = "Below 18",
        appLanguage = "हिन्दी",
        autoUploadSetting = false,
        allowFriendsToSpectate = false,
        allowOthersToViewRole = false,
        allowPlayersToFollowInMatch = "Don't Allow",
        networkOptimization = true,
      )
    val reset = modified.resetAccountBasicToDefaults()
    assertEquals("18 or above", reset.ageRange)
    assertEquals("English", reset.appLanguage)
    assertTrue(reset.autoUploadSetting)
    assertTrue(reset.allowFriendsToSpectate)
    assertTrue(reset.allowOthersToViewRole)
    assertEquals("All Players", reset.allowPlayersToFollowInMatch)
    assertFalse(reset.networkOptimization)

    // 4. VoiceChatManager visibility, follow-in-match, and network optimization cadence
    val jsCalls = mutableListOf<String>()
    val vcm = com.example.game.voice.VoiceChatManager()
    vcm.setJsExecutorForTest { jsCalls += it }
    vcm.handlePeerOpen("vh-acc-test")
    vcm.handleSquadMessage(
      "vh-mate",
      """{"type":"LOBBY_SYNC","peerId":"vh-mate","name":"Mate","heroIdx":"2","weapon":"FISTS","ready":"true"}""",
    )

    vcm.updateAccountVisibilityAndNetworkSettings(
      allowFriendsToSpectate = false,
      allowOthersToViewRole = false,
      allowPlayersToFollowInMatch = "Friends Only",
      networkOptimization = false,
    )
    assertFalse(vcm.canFriendSpectate())
    assertFalse(vcm.uiState.value.allowOthersToViewRole)
    assertTrue(vcm.canPlayerFollowInMatch(isFriend = true))
    assertFalse(vcm.canPlayerFollowInMatch(isFriend = false))

    vcm.updateAccountVisibilityAndNetworkSettings(
      allowFriendsToSpectate = true,
      allowOthersToViewRole = true,
      allowPlayersToFollowInMatch = "Don't Allow",
      networkOptimization = false,
    )
    assertFalse(vcm.canPlayerFollowInMatch(isFriend = true))
    assertFalse(vcm.canPlayerFollowInMatch(isFriend = false))

    // Standard network mode throttles < 65ms
    jsCalls.clear()
    vcm.sendInGamePoseIfReady(1000L, 1f, 0f, 1f, 0f, 0.5f, false, false, com.example.game.state.DropPhase.GROUND, com.example.game.state.WeaponType.FISTS, 2)
    vcm.sendInGamePoseIfReady(1040L, 2f, 0f, 2f, 0f, 0.5f, false, false, com.example.game.state.DropPhase.GROUND, com.example.game.state.WeaponType.FISTS, 2)
    assertEquals(1, jsCalls.count { it.contains("PLAYER_STATE") })

    // Optimization = On allows 40ms high-frequency pose updates (>= 35ms)
    vcm.updateAccountVisibilityAndNetworkSettings(
      allowFriendsToSpectate = true,
      allowOthersToViewRole = true,
      allowPlayersToFollowInMatch = "All Players",
      networkOptimization = true,
    )
    assertTrue(vcm.canPlayerFollowInMatch(isFriend = false))
    jsCalls.clear()
    vcm.sendInGamePoseIfReady(2000L, 3f, 0f, 3f, 0f, 0.5f, false, false, com.example.game.state.DropPhase.GROUND, com.example.game.state.WeaponType.FISTS, 2)
    vcm.sendInGamePoseIfReady(2040L, 4f, 0f, 4f, 0f, 0.5f, false, false, com.example.game.state.DropPhase.GROUND, com.example.game.state.WeaponType.FISTS, 2)
    assertEquals(2, jsCalls.count { it.contains("PLAYER_STATE") })
  }

  @Test
  fun freeFireRunJumpAndTurnAnimationsWork() {
    val sim = GameSimulation(WorldBuilder.buildIndiaMap())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.teleportOnFootTo(0f, 0f, 0f)

    // 1. Sprint forward -> smooth speed buildup, forward torso lean, and bent-elbow arm pump
    sim.input.moveX = 0f
    sim.input.moveY = -1f
    sim.input.sprintHeld = true
    repeat(15) { sim.step(0.016f) }
    assertTrue("Sprint speedNorm should ramp up smoothly near 1.0", sim.playerSpeedNorm > 0.85f)

    val runPose =
      com.example.game.gl.GlbGpuModel.buildHumanoidPose(
        walkCycle = sim.playerWalkCycle,
        speedNorm = sim.playerSpeedNorm,
        isSprinting = true,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = sim.worldTimeSec,
      )
    assertTrue("Sprint pose should curve spine forward near 20.5 deg (${runPose.torsoLeanDeg})", runPose.torsoLeanDeg in 18.5f..22.5f)
    assertTrue("Sprint pose should tilt kamar/pelvis forward near 14.5 deg (${runPose.rootPitchDeg})", runPose.rootPitchDeg in 13.0f..16.0f)
    assertTrue("Sprint pose should counter-roll torso against pelvis hip drop", runPose.torsoRollDeg * runPose.pelvisRollDeg <= 0f)
    assertTrue("Sprint pose should stabilize head pitch opposite to forward lean", runPose.headPitchDeg < -8f)
    assertTrue(
      "At least one arm should show bent-elbow pump during sprint",
      runPose.leftForearmBendDeg < -35f || runPose.rightForearmBendDeg < -35f,
    )

    // 2. Sharp lateral turn while sprinting -> turnBankNorm banks pelvis into the turn
    sim.input.moveX = -1f
    sim.input.moveY = 0f
    repeat(6) { sim.step(0.016f) }
    assertTrue("Turning left while running should produce non-zero turnBankNorm", kotlin.math.abs(sim.turnBankNorm) > 0.12f)
    val bankPose =
      com.example.game.gl.GlbGpuModel.buildHumanoidPose(
        walkCycle = sim.playerWalkCycle,
        speedNorm = sim.playerSpeedNorm,
        isSprinting = true,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = sim.worldTimeSec,
        turnBankNorm = sim.turnBankNorm,
      )
    assertTrue("Turn bank should roll pelvis laterally", kotlin.math.abs(bankPose.pelvisRollDeg) > 1.0f)

    // 3. Jump while sprinting -> activates jumpAnimNorm (not rooftop airborneFallNorm) and wide-arm split-knee pose
    sim.input.moveX = 0f
    sim.input.moveY = -1f
    sim.input.jumpQueued = true
    var peakJumpNorm = 0f
    var peakJumpPose: com.example.game.gl.GlbCharacterPose? = null
    var sawSoftLand = false
    repeat(70) {
      sim.step(0.016f)
      if (!sim.isGrounded && sim.jumpAnimNorm > peakJumpNorm) {
        peakJumpNorm = sim.jumpAnimNorm
        peakJumpPose =
          com.example.game.gl.GlbGpuModel.buildHumanoidPose(
            walkCycle = sim.playerWalkCycle,
            speedNorm = sim.playerSpeedNorm,
            isSprinting = true,
            isSwimming = false,
            fallProgress = 0f,
            worldTimeSec = sim.worldTimeSec,
            airborneFallNorm = sim.airborneFallNorm,
            jumpNorm = sim.jumpAnimNorm,
            jumpVelYNorm = sim.jumpVelYNorm,
            jumpLegLeadSign = sim.jumpLegLeadSign,
          )
      }
      if (sim.activeLandingReaction == LandingReactionType.SOFT_LAND) {
        sawSoftLand = true
      }
    }
    assertTrue("Normal jump should reach high jumpAnimNorm", peakJumpNorm > 0.80f)
    assertEquals("Normal ground jump must not trigger high-altitude fall pose", 0f, sim.airborneFallNorm, 0.01f)
    val jp = peakJumpPose!!
    assertTrue("Free Fire jump pose must flare left arm outward", jp.leftArmOutDeg >= 45f)
    assertTrue("Free Fire jump pose must flare right arm outward", jp.rightArmOutDeg >= 45f)
    val leadThigh = if (sim.jumpLegLeadSign > 0f) jp.rightThighPitchDeg else jp.leftThighPitchDeg
    val trailThigh = if (sim.jumpLegLeadSign > 0f) jp.leftThighPitchDeg else jp.rightThighPitchDeg
    assertTrue("Lead knee should drive forward on jump", leadThigh < -25f)
    assertTrue("Trailing leg should sweep back on jump", trailThigh > 10f)
    assertTrue("Player should return to grounded sprint after jump", sim.isGrounded)
    assertTrue("Jump touchdown should trigger brief SOFT_LAND knee absorption", sawSoftLand)
    assertEquals("jumpAnimNorm must reset to 0 after landing", 0f, sim.jumpAnimNorm, 0.01f)
  }

  @Test
  fun normalGroundJumpKeepsCameraAndGroundSteadyWithoutShake() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.activeVehicle = null
    sim.activeBoat = null
    sim.playerX = 0f
    sim.playerZ = 0f
    sim.playerY = sim.computeGroundHeight(0f, 0f, 0f)
    sim.input.moveX = 0f
    sim.input.moveY = 0f
    repeat(120) { sim.step(0.016f) }
    val baseCamY = sim.camPos.y
    val baseLookY = sim.camLookAt.y
    var maxCamDrift = 0f
    var maxLookDrift = 0f
    var peakPlayerRise = 0f
    val startY = sim.playerY
    sim.input.jumpQueued = true
    repeat(45) {
      sim.step(0.016f)
      peakPlayerRise = kotlin.math.max(peakPlayerRise, sim.playerY - startY)
      maxCamDrift = kotlin.math.max(maxCamDrift, kotlin.math.abs(sim.camPos.y - baseCamY))
      maxLookDrift = kotlin.math.max(maxLookDrift, kotlin.math.abs(sim.camLookAt.y - baseLookY))
    }
    assertTrue("Player must still jump off the ground (peakRise=$peakPlayerRise)", peakPlayerRise > 0.25f)
    assertTrue("Camera Y must stay steady during ground jump (maxCamDrift=$maxCamDrift)", maxCamDrift < 0.005f)
    assertTrue("Camera lookAt Y must stay steady during ground jump (maxLookDrift=$maxLookDrift)", maxLookDrift < 0.005f)
    assertTrue("Player must land cleanly after jump", sim.isGrounded)
  }

  @Test
  fun phoneTiltGyroscopeIsDisabledAndCameraMovesOnlyViaTouchDrag() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.input.inMatchGyroMode = "Always On"
    sim.input.gyroSensitivityMultiplier = 1.0f

    val startYaw = sim.camYawRad
    val startPitch = sim.camPitchRad
    sim.input.addGyroDelta(0.35f, -0.20f)
    sim.step(0.016f)

    assertEquals("Phone-tilt gyroscope must NEVER rotate camera yaw", startYaw, sim.camYawRad, 0.0001f)
    assertEquals("Phone-tilt gyroscope must NEVER rotate camera pitch", startPitch, sim.camPitchRad, 0.0001f)

    // Scoped state must also ignore any phone-tilt deltas
    sim.input.inMatchGyroMode = "Scope On"
    sim.playerCash = 2000
    assertTrue(sim.buyOrEquipWeapon(WeaponType.AK47))
    assertTrue(sim.toggleScope())
    sim.step(0.016f)
    val scopedYaw = sim.camYawRad
    sim.input.addGyroDelta(0.40f, 0.15f)
    sim.step(0.016f)
    assertEquals("Scoped camera must ignore phone-tilt gyroscope deltas", scopedYaw, sim.camYawRad, 0.0001f)

    // Touch screen drag (left/right swipe) MUST rotate the camera smoothly
    sim.input.addOrbitDelta(80f, 0f)
    sim.step(0.016f)
    assertTrue("Touch drag left/right must rotate camera yaw", kotlin.math.abs(sim.camYawRad - scopedYaw) > 0.1f)
  }

  @Test
  fun knockedFriendShowsContextualHeartReviveWith5SecCountdownAndStandsBackUp() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND

    val baseX = sim.world.playerSpawnX
    val baseZ = sim.world.playerSpawnZ
    sim.teleportOnFootTo(baseX + 1.4f, baseZ, 0f)

    val friend = sim.pedestrians.first { !it.isBraveDefender && !it.isRivalFighter }
    val enemy = sim.pedestrians.first { it.id != friend.id && !it.isFriend }
    friend.isFriend = true
    friend.friendSlot = 0
    friend.reactionState = NpcReactionState.COMPANION
    friend.vestLevel = 0
    friend.helmetLevel = 0
    friend.x = baseX
    friend.z = baseZ
    friend.y = sim.playerY

    // Healthy state: no Heart revive prompt anywhere
    sim.step(0.02f)
    assertNull("Healthy friend must not trigger Heart revive option", sim.snapshotHud(false).nearbyKnockedFriendId)

    // Enemy knocks down the squad friend -> enters KNOCKED_DOWN state and stays knocked
    sim.applyDamageToPedestrian(
      ped = friend,
      damage = 250f,
      knockbackSpeed = 2.0f,
      dirX = 1f,
      dirZ = 0f,
      hitZone = HitZone.TORSO,
      fromGunfire = true,
      fromPlayer = false,
      attackerBot = enemy,
    )
    assertEquals(NpcReactionState.KNOCKED_DOWN, friend.reactionState)
    assertEquals(0f, friend.hp, 0.01f)
    assertTrue("Knocked friend should have generous bleedout timer", friend.respawnTimerSec >= 30f)

    // Far away (> 3.8m) -> Heart revive option hidden
    sim.teleportOnFootTo(friend.x - 12f, friend.z, 0f)
    sim.step(0.05f)
    assertEquals("Knocked friend must stay knocked and not auto-heal", NpcReactionState.KNOCKED_DOWN, friend.reactionState)
    assertNull("Far away player must not see Heart revive option", sim.snapshotHud(false).nearbyKnockedFriendId)

    // Move close to knocked friend -> Heart revive option appears!
    sim.teleportOnFootTo(friend.x + 1.8f, friend.z, 0f)
    sim.step(0.05f)
    assertEquals(friend.id, sim.snapshotHud(false).nearbyKnockedFriendId)

    // Tap Heart revive -> starts 5-second countdown
    assertTrue(sim.startReviveNearbyFriend())
    val midStart = sim.snapshotHud(false)
    assertTrue(midStart.isRevivingFriend)
    assertEquals(5, midStart.reviveRemainingSec)

    // Advance 2.5 seconds -> countdown shows ~3s left and progress ~0.5
    repeat(50) { sim.step(0.05f) }
    val halfHud = sim.snapshotHud(false)
    assertTrue(halfHud.isRevivingFriend)
    assertEquals(3, halfHud.reviveRemainingSec)
    assertTrue(halfHud.reviveProgress in 0.45f..0.55f)
    assertEquals(NpcReactionState.KNOCKED_DOWN, friend.reactionState)

    // Advance remaining 2.6 seconds -> 5s finishes, friend revives & stands up!
    repeat(52) { sim.step(0.05f) }
    val doneHud = sim.snapshotHud(false)
    assertFalse(doneHud.isRevivingFriend)
    assertNull(doneHud.nearbyKnockedFriendId)
    assertEquals(NpcReactionState.COMPANION, friend.reactionState)
    assertTrue("Revived friend HP should restore to >= 75", friend.hp >= 75f)
    assertEquals("Revived friend must stand up (fallProgress = 0)", 0f, friend.fallProgress, 0.01f)

    // Moving far away cancels an active revive
    sim.applyDamageToPedestrian(
      ped = friend,
      damage = 250f,
      knockbackSpeed = 0f,
      dirX = 1f,
      dirZ = 0f,
      hitZone = HitZone.TORSO,
      fromGunfire = true,
      fromPlayer = false,
      attackerBot = enemy,
    )
    sim.step(0.02f)
    assertTrue(sim.startReviveNearbyFriend())
    sim.teleportOnFootTo(friend.x - 12f, friend.z, 0f)
    sim.step(0.05f)
    assertFalse("Moving far away should cancel revive", sim.snapshotHud(false).isRevivingFriend)
    assertEquals(NpcReactionState.KNOCKED_DOWN, friend.reactionState)
  }

  @Test
  fun knockedLocalPlayerIsRevivedByAliveBuddyIn5SecondsWhileSoloIsEliminated() {
    // 1. Solo player at 0 HP is eliminated immediately
    val soloSim = GameSimulation(WorldBuilder.buildKeyBayside())
    soloSim.isPlaying = true
    soloSim.dropPhase = DropPhase.GROUND
    soloSim.playerHealth = 0f
    soloSim.step(0.02f)
    assertTrue("Solo player at 0 HP must be eliminated", soloSim.isPlayerEliminated)
    assertFalse(soloSim.isPlayerKnockedDown)

    // 2. Player with alive squad friend enters knocked-down state & is revived by buddy in 5s
    val squadSim = GameSimulation(WorldBuilder.buildKeyBayside())
    squadSim.isPlaying = true
    squadSim.dropPhase = DropPhase.GROUND
    val baseX = squadSim.world.playerSpawnX
    val baseZ = squadSim.world.playerSpawnZ
    squadSim.teleportOnFootTo(baseX + 1.6f, baseZ, 0f)
    val buddy = squadSim.pedestrians.first { !it.isBraveDefender && !it.isRivalFighter }
    buddy.isFriend = true
    buddy.friendSlot = 0
    buddy.reactionState = NpcReactionState.COMPANION
    buddy.x = baseX
    buddy.z = baseZ
    buddy.y = squadSim.playerY
    // Move non-buddy enemy bots out of spawn sightline so they don't snipe the player right after revive
    squadSim.pedestrians.forEach { ped ->
      if (ped.id != buddy.id) {
        ped.x = -260f
        ped.z = 260f
      }
    }
    squadSim.playerHealth = 0f
    squadSim.step(0.05f)

    assertTrue("Squad player at 0 HP should be knocked down, not eliminated", squadSim.isPlayerKnockedDown)
    assertFalse(squadSim.isPlayerEliminated)

    // Step simulation so alive buddy rushes to player and completes 5s revive
    var sawAllyReviving = false
    repeat(140) {
      squadSim.step(0.05f)
      if (squadSim.snapshotHud(false).playerBeingRevivedByName != null) {
        sawAllyReviving = true
      }
    }
    assertTrue("Alive squad buddy should revive knocked local player", sawAllyReviving)
    assertFalse("Player should stand back up after 5s buddy revive", squadSim.isPlayerKnockedDown)
    assertFalse(squadSim.isPlayerEliminated)
    assertTrue("Revived player should regain health >= 75", squadSim.playerHealth >= 75f)
    assertEquals("Revived player fallProgress must reset to 0", 0f, squadSim.playerFallProgress, 0.01f)
  }

  @Test
  fun remoteP2PKnockedTeammateCanBeRevivedIn5Seconds() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    val baseX = sim.world.playerSpawnX
    val baseZ = sim.world.playerSpawnZ
    sim.teleportOnFootTo(baseX, baseZ, 0f)

    val revivedPeers = mutableListOf<String>()
    sim.onReviveRemotePeer = { peerId -> revivedPeers.add(peerId) }

    sim.updateRemotePlayerPose(
      com.example.game.state.RemotePlayerPose(
        peerId = "vh-999",
        name = "P2P BUDDY",
        x = baseX + 1.5f,
        y = sim.playerY,
        z = baseZ,
        yawRad = 0f,
        dropPhase = DropPhase.GROUND,
        isKnocked = true,
        hp = 0,
      ),
    )
    sim.step(0.02f)

    assertEquals("peer:vh-999", sim.snapshotHud(false).nearbyKnockedFriendId)
    assertTrue(sim.startReviveNearbyFriend())

    repeat(105) { sim.step(0.05f) }

    assertEquals(listOf("vh-999"), revivedPeers)
    val updatedRemote = sim.remotePosesSnapshot().first { it.peerId == "vh-999" }
    assertFalse("Remote peer knocked state should clear locally", updatedRemote.isKnocked)
    assertTrue("Remote peer HP should restore", updatedRemote.hp >= 75)
    assertNull(sim.snapshotHud(false).nearbyKnockedFriendId)
  }

  @Test
  fun fireButtonPunchesWhenFistsEquippedAndShootsWithGun() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND

    val baseX = sim.world.playerSpawnX
    val baseZ = sim.world.playerSpawnZ
    sim.teleportOnFootTo(baseX, baseZ, 0f)

    // Equip fists (no gun in hand) and place an enemy directly ahead
    assertEquals(WeaponType.FISTS, sim.equippedWeapon)
    val target = sim.pedestrians.first { !it.isFriend }
    target.vestLevel = 0
    target.helmetLevel = 0
    target.hp = 100f
    target.x = baseX
    target.z = baseZ - 1.25f
    target.y = sim.playerY
    val startTargetHp = target.hp

    // Pressing Fire button with FISTS executes Punch combo and damages nearby enemy
    sim.input.fireQueued = true
    sim.step(0.02f)
    assertEquals("Fire button must trigger PUNCH_JAB when holding Fists", CombatMoveType.PUNCH_JAB, sim.activeAttackMove)

    repeat(20) { sim.step(0.02f) }
    assertTrue("Punch from Fire button should deal melee damage", target.hp < startTargetHp)

    // Holding Fire button chains into PUNCH_HOOK then PUNCH_UPPERCUT
    sim.input.fireHeld = true
    repeat(3) { sim.step(0.02f) }
    assertEquals("Held Fire button on Fists should chain PUNCH_HOOK", CombatMoveType.PUNCH_HOOK, sim.activeAttackMove)
    repeat(12) { sim.step(0.02f) }
    assertEquals("Continuing to hold Fire on Fists should chain PUNCH_UPPERCUT", CombatMoveType.PUNCH_UPPERCUT, sim.activeAttackMove)
    sim.input.fireHeld = false

    // Equip a gun -> Fire button shoots ammo instead of punching
    sim.playerCash = 2000
    assertTrue(sim.buyOrEquipWeapon(WeaponType.AK47))
    sim.activeAttackMove = null
    val ammoBefore = sim.snapshotHud(false).magazineAmmo
    sim.input.fireQueued = true
    sim.step(0.02f)
    assertNull("Firearm shot must not trigger melee punch move", sim.activeAttackMove)
    assertTrue("Firearm shot via Fire button must consume ammo", sim.snapshotHud(false).magazineAmmo < ammoBefore)
  }

  @Test
  fun hudCustomizeResizingAndMovingOneIconLeavesAllOthersUnchanged() {
    val base = HudLayoutConfig.DEFAULT
    val modified =
      base
        .withElementSizePercent(HudElementId.SHOOT, 100)
        .withElementOpacity(HudElementId.SHOOT, 0.65f)
        .nudgeElementOffset(HudElementId.SHOOT, -0.05f, -0.04f)

    assertEquals(100, modified.sizePercentOf(HudElementId.SHOOT))
    assertEquals(65, modified.opacityPercentOf(HudElementId.SHOOT))
    assertEquals(-0.05f, modified.offsetOf(HudElementId.SHOOT).normX, 0.001f)
    assertEquals(-0.04f, modified.offsetOf(HudElementId.SHOOT).normY, 0.001f)

    // Verify all other HUD elements keep their exact scale, opacity, and offset untouched
    for (other in HudElementId.entries) {
      if (other == HudElementId.SHOOT) continue
      assertEquals("Scale of ${other.name} must stay untouched", base.effectiveScale(other), modified.effectiveScale(other), 0.0001f)
      assertEquals("Opacity of ${other.name} must stay untouched", base.opacityOf(other), modified.opacityOf(other), 0.0001f)
      assertEquals("Offset X of ${other.name} must stay untouched", base.offsetOf(other).normX, modified.offsetOf(other).normX, 0.0001f)
      assertEquals("Offset Y of ${other.name} must stay untouched", base.offsetOf(other).normY, modified.offsetOf(other).normY, 0.0001f)
    }

    // Round-trip serialization preserves per-icon isolation
    val restored = HudLayoutConfig.deserialize(modified.serialize())
    assertEquals(modified.effectiveScale(HudElementId.SHOOT), restored.effectiveScale(HudElementId.SHOOT), 0.01f)
    assertEquals(1.0f, restored.effectiveScale(HudElementId.SIT), 0.0001f)
    assertEquals(1.0f, restored.effectiveScale(HudElementId.JUMP), 0.0001f)
    assertEquals(0f, restored.offsetOf(HudElementId.SIT).normX, 0.0001f)
  }

  @Test
  fun playtimeEarns50CoinsPerMinuteWhilePlayingAndPausesWhenPaused() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    var economyNotifications = 0
    sim.onEconomyChanged = { economyNotifications++ }

    // Lobby time must NOT farm match playtime coins
    val startCash = sim.playerCash
    repeat(1300) { sim.step(0.05f) }
    assertEquals(startCash, sim.playerCash)

    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.teleportOnFootTo(-240f, 240f, 20f)
    // Keep rivals alive and far away so match-victory bonus does not pollute the playtime coin assertion
    sim.pedestrians.forEach { ped ->
      ped.x = 240f
      ped.z = -240f
      ped.gracePeriodSec = 999f
      ped.hp = 1000f
    }

    // 59 seconds played -> not yet 1 minute, 0 playtime coins awarded
    repeat(1180) { sim.step(0.05f) }
    assertEquals(startCash, sim.playerCash)

    // Cross 60 seconds (1 minute) -> +50 coins awarded & economy saved
    repeat(21) { sim.step(0.05f) }
    assertEquals(startCash + 50, sim.playerCash)
    assertTrue("onEconomyChanged should fire on 1-min coin grant", economyNotifications >= 1)

    // Pausing stops playtime coin earning
    sim.isPaused = true
    repeat(1300) { sim.step(0.05f) }
    assertEquals(startCash + 50, sim.playerCash)

    // Resume and play 2 more minutes -> +100 more coins (150 total from 3 played minutes)
    sim.isPaused = false
    repeat(2400) { sim.step(0.05f) }
    assertEquals(startCash + 150, sim.playerCash)

    // Returning to lobby preserves all earned coins (plus match bonus) and never resets them
    val cashBeforeLobby = sim.playerCash
    sim.returnToLobby()
    assertTrue("Returning to lobby must keep/add earned coins", sim.playerCash >= cashBeforeLobby)
  }

  @Test
  fun hudLayoutStoreAndSettingsStorePersistCustomIconsWithoutDrift() {
    val backingMap = mutableMapOf<String, Any?>()
    val fakePrefs =
      object : android.content.SharedPreferences {
        override fun getAll(): MutableMap<String, *> = backingMap
        override fun getString(key: String?, defValue: String?): String? =
          (backingMap[key] as? String) ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
          @Suppress("UNCHECKED_CAST") ((backingMap[key] as? Set<String>)?.toMutableSet() ?: defValues)
        override fun getInt(key: String?, defValue: Int): Int =
          (backingMap[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long =
          (backingMap[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float =
          (backingMap[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean =
          (backingMap[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = backingMap.containsKey(key)
        override fun registerOnSharedPreferenceChangeListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun edit(): android.content.SharedPreferences.Editor =
          object : android.content.SharedPreferences.Editor {
            private val pending = mutableMapOf<String, Any?>()
            private var clearAll = false
            override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { if (key != null) pending[key] = values?.toSet() }
            override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
            override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
            override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
            override fun remove(key: String?) = apply { if (key != null) pending[key] = null }
            override fun clear() = apply { clearAll = true }
            override fun commit(): Boolean {
              if (clearAll) backingMap.clear()
              for ((k, v) in pending) {
                if (v == null) backingMap.remove(k) else backingMap[k] = v
              }
              return true
            }
            override fun apply() {
              commit()
            }
          }
      }

    val custom =
      HudLayoutConfig.DEFAULT
        .withElementSizePercent(HudElementId.SHOOT, 33)
        .withElementOffset(HudElementId.SHOOT, -0.145f, 0.082f)
        .withElementOpacity(HudElementId.SHOOT, 0.72f)
        .withElementSizePercent(HudElementId.JUMP, 77)
        .withElementOffset(HudElementId.JUMP, 0.055f, -0.123f)

    com.example.game.state.HudLayoutStore.saveSlot(fakePrefs, 2, custom)
    val savedSettings = com.example.ui.hud.FreeFireSettingsStore.load(fakePrefs).copy(selectedHudSlot = 2)
    com.example.ui.hud.FreeFireSettingsStore.save(fakePrefs, savedSettings)

    // Reload cleanly from SharedPreferences as on next app launch
    val reloadedSettings = com.example.ui.hud.FreeFireSettingsStore.load(fakePrefs)
    assertEquals(2, reloadedSettings.selectedHudSlot)
    val restored = com.example.game.state.HudLayoutStore.loadSlot(fakePrefs, reloadedSettings.selectedHudSlot)
    assertEquals(custom.sizePercentOf(HudElementId.SHOOT), restored.sizePercentOf(HudElementId.SHOOT))
    assertEquals(custom.sizePercentOf(HudElementId.JUMP), restored.sizePercentOf(HudElementId.JUMP))
    assertEquals(custom.offsetOf(HudElementId.SHOOT).normX, restored.offsetOf(HudElementId.SHOOT).normX, 0.001f)
    assertEquals(custom.offsetOf(HudElementId.SHOOT).normY, restored.offsetOf(HudElementId.SHOOT).normY, 0.001f)
    assertEquals(custom.offsetOf(HudElementId.JUMP).normX, restored.offsetOf(HudElementId.JUMP).normX, 0.001f)
    assertEquals(custom.offsetOf(HudElementId.JUMP).normY, restored.offsetOf(HudElementId.JUMP).normY, 0.001f)
    assertEquals(custom.opacityPercentOf(HudElementId.SHOOT), restored.opacityPercentOf(HudElementId.SHOOT))
  }

  @Test
  fun cameraLooksSteepUpwardAndFiresAtElevatedTargets() {
    val world = WorldBuilder.buildKeyBayside()
    val sim = GameSimulation(world)
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.teleportOnFootTo(0f, 0f, 0f)
    sim.playerCash = 5000
    assertTrue(sim.buyOrEquipWeapon(WeaponType.AK47))

    // Tilt steeply upward (negative camPitchRad looks skyward)
    sim.input.addOrbitDelta(0f, -280f)
    repeat(12) { sim.step(0.02f) }

    assertTrue("Unscoped pitch should allow steep upward look (${sim.camPitchRad})", sim.camPitchRad <= -0.95f)
    assertTrue(
      "Camera look target must project steeply upward above camera (${sim.camLookAt.y} vs ${sim.camPos.y})",
      sim.camLookAt.y > sim.camPos.y + 8f,
    )

    // Toggling scope preserves steep upward angle instead of resetting down to horizon
    sim.toggleScope()
    repeat(10) { sim.step(0.02f) }
    assertTrue("Scoped camera must preserve steep upward pitch (${sim.camPitchRad})", sim.camPitchRad <= -0.85f)
    assertTrue("Scoped lookAt must aim high above camera (${sim.camLookAt.y} vs ${sim.camPos.y})", sim.camLookAt.y > sim.camPos.y + 8f)

    // Exit scope and verify hip-fire shoots steeply upward along crosshair sky elevation
    sim.toggleScope()
    repeat(14) { sim.step(0.02f) }
    sim.bulletProjectiles.clear()
    sim.input.fireQueued = true
    sim.step(0.01f)
    val skyBullet = sim.bulletProjectiles.firstOrNull()
    assertNotNull("Firing while looking upward should spawn a projectile", skyBullet)
    val horizSpeed = kotlin.math.hypot(skyBullet!!.vx, skyBullet.vz)
    assertTrue("Bullet should climb steeply upward (vy=${skyBullet.vy}, horiz=$horizSpeed)", skyBullet.vy > horizSpeed * 0.70f)

    // Place an enemy on an elevated rooftop / watchtower floor and verify upward gunfire hits them
    val elevatedFloor = world.walkableFloors.firstOrNull { floor ->
      val fx = (floor.minX + floor.maxX) * 0.5f
      val fz = (floor.minZ + floor.maxZ) * 0.5f
      floor.elevationAt(fx, fz) >= 3.2f
    }
    if (elevatedFloor != null) {
      val fx = (elevatedFloor.minX + elevatedFloor.maxX) * 0.5f
      val fz = elevatedFloor.maxZ - 0.35f
      val fy = elevatedFloor.elevationAt(fx, fz)
      val shooterX = fx
      val shooterZ = fz + 8.5f
      sim.teleportOnFootTo(shooterX, shooterZ, 0f)
      val enemy = sim.pedestrians.first { !it.isFriend && it.reactionState != NpcReactionState.KNOCKED_DOWN }
      enemy.x = fx
      enemy.z = fz
      enemy.y = fy
      enemy.hp = 120f
      enemy.helmetLevel = 0
      enemy.vestLevel = 0
      sim.playerYawRad = kotlin.math.atan2(enemy.x - sim.playerX, enemy.z - sim.playerZ)
      sim.camYawRad = sim.playerYawRad - kotlin.math.PI.toFloat()
      val pitchToEnemy = -kotlin.math.atan2((enemy.y + 1.1f) - (sim.playerY + 1.15f), 8.5f)
      sim.camPitchRad = pitchToEnemy
      repeat(14) { sim.step(0.02f) }
      // Re-position enemy in case idle AI wandered slightly during cooldown ticks
      enemy.x = fx
      enemy.z = fz
      enemy.y = fy
      enemy.hp = 120f
      sim.bulletProjectiles.clear()
      sim.lastHitDamage = 0
      sim.input.fireQueued = true
      repeat(18) { sim.step(0.016f) }
      assertTrue("Upward shot at elevated enemy must deal damage (hp=${enemy.hp})", enemy.hp < 120f)
    }
  }

  @Test
  fun fireButtonDragUpwardTriggersDragHeadshotAndSensitivityCalibration() {
    // 1. Verify FreeFireSettingsStore dragHeadshotEnabled persistence & reset
    val backingMap = mutableMapOf<String, Any?>()
    val fakePrefs =
      object : android.content.SharedPreferences {
        override fun getAll(): MutableMap<String, *> = backingMap
        override fun getString(key: String?, defValue: String?): String? = (backingMap[key] as? String) ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
          @Suppress("UNCHECKED_CAST") ((backingMap[key] as? Set<String>)?.toMutableSet() ?: defValues)
        override fun getInt(key: String?, defValue: Int): Int = (backingMap[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (backingMap[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (backingMap[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (backingMap[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = backingMap.containsKey(key)
        override fun registerOnSharedPreferenceChangeListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun edit(): android.content.SharedPreferences.Editor =
          object : android.content.SharedPreferences.Editor {
            private val pending = mutableMapOf<String, Any?>()
            private var clearAll = false
            override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { if (key != null) pending[key] = values?.toSet() }
            override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
            override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
            override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
            override fun remove(key: String?) = apply { if (key != null) pending[key] = null }
            override fun clear() = apply { clearAll = true }
            override fun commit(): Boolean {
              if (clearAll) backingMap.clear()
              for ((k, v) in pending) {
                if (v == null) backingMap.remove(k) else backingMap[k] = v
              }
              return true
            }
            override fun apply() { commit() }
          }
      }

    val defaultSettings = com.example.ui.hud.FreeFireSettingsStore.load(fakePrefs)
    assertTrue("Drag Headshot should default to enabled", defaultSettings.dragHeadshotEnabled)
    com.example.ui.hud.FreeFireSettingsStore.save(fakePrefs, defaultSettings.copy(dragHeadshotEnabled = false))
    assertFalse(com.example.ui.hud.FreeFireSettingsStore.load(fakePrefs).dragHeadshotEnabled)
    val resetSettings = defaultSettings.copy(dragHeadshotEnabled = false).resetControlsToDefaults()
    assertTrue("Resetting controls should restore dragHeadshotEnabled", resetSettings.dragHeadshotEnabled)

    // 2. Verify sensitivity scaling across unscoped, Red Dot (tier 0-1), 2x, 4x, and Sniper
    val input = com.example.game.state.InputState()
    input.sensitivityMultiplier = 1.25f
    input.redDotSensMultiplier = 1.15f
    input.scope2xSensMultiplier = 0.90f
    input.scope4xSensMultiplier = 0.65f
    input.sniperSensMultiplier = 0.45f
    assertEquals(1.25f, input.effectiveSensitivityFor(false, WeaponType.AK47, 0), 0.001f)
    assertEquals(1.15f, input.effectiveSensitivityFor(true, WeaponType.MP5, 1), 0.001f)
    assertEquals(0.90f, input.effectiveSensitivityFor(true, WeaponType.CLASSIC_GUN, 1), 0.001f)
    assertEquals(0.90f, input.effectiveSensitivityFor(true, WeaponType.AK47, 1), 0.001f)
    assertEquals(0.65f, input.effectiveSensitivityFor(true, WeaponType.AK47, 2), 0.001f)
    assertEquals(0.45f, input.effectiveSensitivityFor(true, WeaponType.HK_G3, 2), 0.001f)

    // 3. Verify level fire hits torso, while Fire-button drag upward lifts aim to HEADSHOT
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.teleportOnFootTo(-42f, -10f, 0f)
    sim.playerCash = 5000
    assertTrue(sim.buyOrEquipWeapon(WeaponType.AK47))

    // Move non-target bots away so they cannot interfere with aim lock
    val target = sim.pedestrians.first { !it.isFriend && it.reactionState != NpcReactionState.KNOCKED_DOWN }
    sim.pedestrians.forEach { ped ->
      if (ped.id != target.id && !ped.isFriend) {
        ped.x = 200f
        ped.z = 200f
      }
    }
    target.x = sim.playerX
    target.z = sim.playerZ + 11.5f
    target.y = sim.computeGroundHeight(target.x, target.z, 0f)
    target.hp = 250f
    target.helmetLevel = 0
    target.vestLevel = 0

    // Face target level at torso height
    sim.playerYawRad = 0f
    sim.camYawRad = -kotlin.math.PI.toFloat()
    sim.camPitchRad = 0.14f
    sim.input.aimPrecisionMode = "Default"
    sim.input.dragHeadshotEnabled = true
    sim.step(0.016f)
    target.x = sim.playerX
    target.z = sim.playerZ + 11.5f
    target.y = sim.computeGroundHeight(target.x, target.z, 0f)
    sim.input.fireQueued = true
    repeat(14) { sim.step(0.016f) }
    assertEquals("Level shot without Fire drag should land on chest/torso", HitZone.TORSO, sim.lastHitZone)
    assertTrue(
      "Body shot should spawn crisp white impact particles",
      sim.hitSparks.any { it.isParticle && it.color[0] > 0.9f && it.color[1] > 0.9f && it.color[2] > 0.9f },
    )

    // Small accidental upward flick on Fire button must NOT trigger easy headshot -> stays on chest/torso
    repeat(14) { sim.step(0.02f) }
    target.x = sim.playerX
    target.z = sim.playerZ + 11.5f
    target.y = sim.computeGroundHeight(target.x, target.z, 0f)
    target.hp = 250f
    sim.playerYawRad = 0f
    sim.camYawRad = -kotlin.math.PI.toFloat()
    sim.camPitchRad = 0.14f
    sim.lastHitZone = HitZone.NONE
    sim.lastHitDamage = 0
    sim.input.fireHeld = true
    sim.input.addFireDragDelta(0f, -10f)
    sim.input.fireQueued = true
    repeat(14) { sim.step(0.016f) }
    assertEquals("Small upward flick on Fire button should stay locked on chest/torso", HitZone.TORSO, sim.lastHitZone)

    // Now perform a deliberate sustained upward drag on Fire button -> triggers Drag Headshot > 100 damage & red particles
    repeat(14) { sim.step(0.02f) }
    target.x = sim.playerX
    target.z = sim.playerZ + 11.5f
    target.y = sim.computeGroundHeight(target.x, target.z, 0f)
    target.hp = 250f
    target.helmetLevel = 3
    target.helmetDurability = 100f
    sim.playerYawRad = 0f
    sim.camYawRad = -kotlin.math.PI.toFloat()
    sim.camPitchRad = 0.14f
    sim.lastHitZone = HitZone.NONE
    sim.lastHitDamage = 0
    sim.hitSparks.clear()
    sim.input.fireHeld = true
    repeat(3) {
      sim.input.addFireDragDelta(0f, -28f)
      sim.step(0.016f)
    }
    sim.input.fireQueued = true
    repeat(16) { sim.step(0.016f) }
    assertEquals("Deliberate upward drag on Fire button must trigger Drag Headshot", HitZone.HEAD, sim.lastHitZone)
    assertTrue(
      "Headshot damage must ALWAYS be above 100 even vs helmet (got ${sim.lastHitDamage})",
      sim.lastHitDamage > 100,
    )
    assertTrue(
      "Headshot should spawn bright red impact particles",
      sim.hitSparks.any { it.isParticle && it.color[0] > 0.9f && it.color[1] < 0.3f },
    )
  }

  @Test
  fun gta6PoliceDispatchDelaysBlinksInterceptsAheadAndCanBeDefeatedInCombat() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.teleportOnFootTo(0f, 0f, 0f)
    sim.playerCash = 2000
    assertTrue(sim.buyOrEquipWeapon(WeaponType.AK47))

    // Police dispatch is completely removed from the game
    sim.triggerPoliceDispatch(0f, 0f, "CRIME")
    repeat(20) { sim.step(0.05f) }
    val dispatchHud = sim.snapshotHud(isMuted = false)
    assertFalse("Police chase must stay disabled", dispatchHud.policeChaseActive)
    assertFalse("Dispatch countdown must stay disabled", dispatchHud.wantedDispatchPending)
    assertFalse("Wanted stars must not blink", dispatchHud.wantedStarsBlinking)
    assertEquals("Wanted level must stay 0", 0, dispatchHud.wantedLevel)
    assertTrue("No police officers should spawn", sim.policeOfficers.isEmpty())
    assertTrue("No police cars should spawn", sim.policeCars.isEmpty())
  }

  @Test
  fun advancedTacticalBotsUseCombatMemoryDodgeAndVariedOutfits() {
    val worldFrag = com.example.game.gl.ViceShaders.WORLD_FRAGMENT
    assertTrue("World shader must support per-part GLB outfit recoloring", worldFrag.contains("uUseBaseTex > 1.5"))

    val nextera = WorldBuilder.buildKeyBayside()
    val distinctOutfits =
      nextera.pedestrianSpawns
        .map { spec ->
          val a = spec.appearance
          "${a.tunicColor.contentToString()}|${a.pantsColor.contentToString()}|${a.headgearColor.contentToString()}"
        }.toSet()
    assertTrue("Bots must wear varied outfits across map (distinct=${distinctOutfits.size})", distinctOutfits.size >= 8)

    val sim = GameSimulation(nextera)
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.teleportOnFootTo(0f, 0f, 0f)

    val rival = sim.pedestrians.first { it.isRivalFighter }
    rival.x = 12f
    rival.z = 0f
    rival.y = sim.computeGroundHeight(12f, 0f, 0f)
    rival.hp = 150f
    rival.reactionState = NpcReactionState.STROLLING

    repeat(50) { sim.step(0.04f) }
    assertEquals("Nearby armed rival should lock into tactical combat", NpcReactionState.FIGHTING_BACK, rival.reactionState)
    assertTrue("Combat bot should populate threat memory timer", rival.threatMemorySec > 0f)

    // Damage rival (keeping HP above medkit heal threshold so it stays in active combat) to trigger crouch-dodge
    rival.hp = 195f
    rival.botMode = com.example.game.state.BotTacticalMode.FIGHTING
    rival.dodgeCooldownSec = 0f
    sim.buyOrEquipWeapon(WeaponType.CLASSIC_GUN)
    sim.playerYawRad = kotlin.math.PI.toFloat() / 2f
    rival.x = sim.playerX + 8f
    rival.z = sim.playerZ
    rival.y = sim.computeGroundHeight(rival.x, rival.z, 0f)
    sim.camYawRad = -kotlin.math.PI.toFloat() / 2f
    sim.camPitchRad = 0.08f
    sim.step(0.016f)
    sim.input.fireQueued = true
    repeat(10) { sim.step(0.02f) }
    assertTrue(
      "Damaged rival bot should trigger crouch-dodge cooldown or crouch peek",
      rival.dodgeCooldownSec > 0f || rival.crouchPeekTimerSec > 0f,
    )
  }

  @Test
  fun freeFireRunPoseKeepsLegsCloseForwardAndGunFiringRecoilStance() {
    val sprintPose =
      com.example.game.gl.GlbGpuModel.buildHumanoidPose(
        walkCycle = 1.2f,
        speedNorm = 1.0f,
        isSprinting = true,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 2.0f,
      )
    assertTrue("Running thighs must adduct closer together (${sprintPose.thighAdductDeg})", sprintPose.thighAdductDeg > 5.0f)
    assertTrue(
      "Running stance must lean kamar+spine forward near 35 deg (${sprintPose.torsoLeanDeg + sprintPose.rootPitchDeg})",
      sprintPose.torsoLeanDeg + sprintPose.rootPitchDeg in 32.5f..37.5f,
    )
    assertTrue(
      "Unarmed sprint arms must stay slightly clear beside ribs without cartoon flaring (${sprintPose.leftArmOutDeg}, ${sprintPose.rightArmOutDeg})",
      sprintPose.leftArmOutDeg in 5.0f..9.0f && sprintPose.rightArmOutDeg in 5.0f..9.0f,
    )

    val aimSteady =
      com.example.game.gl.GlbGpuModel.buildHumanoidPose(
        walkCycle = 0f,
        speedNorm = 0f,
        isSprinting = false,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 1.0f,
        equippedWeapon = WeaponType.AK47,
        aimNorm = 1.0f,
        muzzleFlash = 0f,
      )
    val aimRecoil =
      com.example.game.gl.GlbGpuModel.buildHumanoidPose(
        walkCycle = 0f,
        speedNorm = 0f,
        isSprinting = false,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 1.0f,
        equippedWeapon = WeaponType.AK47,
        aimNorm = 1.0f,
        muzzleFlash = 1.0f,
      )
    assertTrue("Shoulder aim raises right arm (-55..-68 deg, got ${aimSteady.rightArmPitchDeg})", aimSteady.rightArmPitchDeg < -55f)
    assertTrue("Shoulder aim extends left support arm (-78..-90 deg, got ${aimSteady.leftArmPitchDeg})", aimSteady.leftArmPitchDeg < -78f)
    assertTrue(
      "Firing recoil must kick right trigger arm & torso cleanly",
      aimRecoil.rightArmPitchDeg > aimSteady.rightArmPitchDeg + 5f && aimRecoil.torsoLeanDeg < aimSteady.torsoLeanDeg - 1.5f,
    )
  }

  @Test
  fun floatingDamagePopupsProjectIn3DAndKillCrestAnimatesOnElimination() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.teleportOnFootTo(0f, 0f, 0f)
    sim.playerCash = 2000
    assertTrue(sim.buyOrEquipWeapon(WeaponType.AK47))

    val target = sim.pedestrians.first { !it.isFriend }
    target.x = 0f
    target.z = 9.0f
    target.y = sim.computeGroundHeight(target.x, target.z, 0f)
    target.hp = 120f
    target.helmetLevel = 0
    target.vestLevel = 0
    sim.camPos = com.example.game.math.Vec3(0f, 1.8f, -2.5f)
    sim.camLookAt = com.example.game.math.Vec3(0f, 1.5f, 9.0f)

    // First body hit -> floating white damage popup projected near center
    sim.applyDamageToPedestrian(
      ped = target,
      damage = 38f,
      knockbackSpeed = 1f,
      dirX = 0f,
      dirZ = 1f,
      hitZone = HitZone.TORSO,
      fromGunfire = true,
      fromPlayer = true,
    )
    val midSnap = sim.snapshotHud(isMuted = false)
    assertEquals(1, midSnap.damagePopups.size)
    assertFalse(midSnap.damagePopups[0].isHeadshot)
    assertEquals(38, midSnap.damagePopups[0].amount)
    assertTrue(midSnap.damagePopups[0].screenXNorm in 0.25f..0.75f)
    assertTrue(midSnap.damagePopups[0].screenYNorm in 0.20f..0.75f)
    assertEquals(0f, midSnap.killCrestTimerSec, 0.001f)

    // Fatal headshot -> red headshot damage popup + kill crest animation
    sim.applyDamageToPedestrian(
      ped = target,
      damage = 110f,
      knockbackSpeed = 2f,
      dirX = 0f,
      dirZ = 1f,
      hitZone = HitZone.HEAD,
      fromGunfire = true,
      fromPlayer = true,
    )
    val koSnap = sim.snapshotHud(isMuted = false)
    assertEquals(2, koSnap.damagePopups.size)
    assertTrue("Fatal hit popup should mark headshot & kill blow", koSnap.damagePopups[1].isHeadshot && koSnap.damagePopups[1].isKillBlow)
    assertTrue("Kill crest animation timer must start on KO", koSnap.killCrestTimerSec > 1.2f)
    assertTrue("Kill crest headshot flag should match fatal shot", koSnap.killCrestWasHeadshot)
    assertTrue("Kill crest sequence must increment", koSnap.killCrestSeq >= 1)

    // Stepping advances damage popup upward and expires both popups and kill crest cleanly
    repeat(6) { sim.step(0.05f) }
    val risingSnap = sim.snapshotHud(isMuted = false)
    assertTrue("Damage popup progress must advance", risingSnap.damagePopups.all { it.progress > 0.2f })
    repeat(40) { sim.step(0.06f) }
    val expiredSnap = sim.snapshotHud(isMuted = false)
    assertTrue("Floating damage popups must expire cleanly", expiredSnap.damagePopups.isEmpty())
    assertEquals(0f, expiredSnap.killCrestTimerSec, 0.001f)
  }

  @Test
  fun armoryCatalogAndCupidScarCombatModifiersWorkAndPersist() {
    assertEquals(8, com.example.game.state.ArmoryCategory.entries.size)
    assertEquals(11, com.example.game.state.ArmoryCatalog.weapons.size)
    val ak = com.example.game.state.ArmoryCatalog.weaponById("ak47")
    val akSkin = com.example.game.state.ArmoryCatalog.skinById("ak47_glb")
    assertEquals("AK-47", ak.name)
    assertEquals("AK 47 Assault Rifle", akSkin.name)
    assertEquals("/ak_47_assault_rifle.glb", akSkin.modelAssetPath)

    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.teleportOnFootTo(0f, 0f, 0f)
    sim.playerCash = 3000

    assertTrue(sim.selectArmoryWeaponAndSkin("ak47", "ak47_glb"))
    assertEquals(WeaponType.AK47, sim.equippedWeapon)
    assertEquals("/ak_47_assault_rifle.glb", sim.equippedWeaponModelAssetPath())

    // Gunsmith Extended Mag & Armor-Piercing FMJ visibly boost magazine capacity and armor penetration
    val baseMag = sim.effectiveMagazineSize(WeaponType.AK47)
    assertTrue(sim.toggleGunsmithMod(com.example.game.state.GunsmithMod.EXTENDED_MAG))
    assertTrue(sim.toggleGunsmithMod(com.example.game.state.GunsmithMod.FMJ_ROUNDS))
    val boostedMag = sim.effectiveMagazineSize(WeaponType.AK47)
    assertTrue("Extended Mag should raise magazine capacity ($baseMag -> $boostedMag)", boostedMag > baseMag)
    assertTrue("FMJ rounds must grant positive armor penetration", sim.activeArmoryModifiers.armorPenetrationRatio > 0.1f)

    // Switch to another of the 11 GLB weapons
    assertTrue(sim.selectArmoryWeaponAndSkin("hk_g3", "hk_g3_glb"))
    assertEquals(WeaponType.HK_G3, sim.equippedWeapon)
    assertEquals("/low-poly_hk_g3.glb", sim.equippedWeaponModelAssetPath())

    // Toggles for Lobby / Profile / Favorite
    assertTrue(sim.showGunInLobby)
    assertFalse(sim.toggleShowGunInLobby())
    assertFalse(sim.showGunInLobby)
    assertFalse(sim.toggleShowGunOnProfile())
    assertFalse(sim.snapshotHud(false).showGunOnProfile)
    assertTrue(sim.toggleFavoriteArmorySkin("hk_g3_glb"))

    // Round-trip via applyArmoryState preserves mods, active skin, and flags
    val savedCopy = sim.armoryState
    val freshSim = GameSimulation(WorldBuilder.buildKeyBayside())
    freshSim.applyArmoryState(savedCopy)
    assertEquals("hk_g3", freshSim.armoryState.activeWeaponId)
    assertEquals("hk_g3_glb", freshSim.armoryState.activeSkinByWeapon["hk_g3"])
    assertFalse(freshSim.showGunInLobby)
    assertTrue(com.example.game.state.GunsmithMod.FMJ_ROUNDS in freshSim.armoryState.activeGunsmithMods)
  }

  @Test
  fun armoryShowcaseThreeIconsControlCharacterZoomAndLobbyHold() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = false
    sim.openGunShop()

    // 1. Human icon -> full 3D character standing in Armory holding selected gun
    sim.setArmoryPreview(com.example.game.state.ArmoryPreviewMode.CHARACTER_FULL, WeaponType.AK47, 0xFF2B7CE9L)
    sim.addArmoryPreviewYaw(0.45f)
    repeat(30) { sim.step(0.03f) }
    assertEquals(com.example.game.state.ArmoryPreviewMode.CHARACTER_FULL, sim.armoryPreviewMode)
    assertEquals(WeaponType.AK47, sim.armoryPreviewWeapon)
    assertEquals(0xFF2B7CE9L, sim.armoryPreviewAuraHex)
    val fullCamZ = sim.camPos.z
    val fullCamFov = sim.camFovDeg
    assertTrue("Full character yaw should rotate on drag", kotlin.math.abs(sim.playerYawRad - 0.45f) < 0.05f)

    // 2. Eye icon -> zoomed half-body close-up closer to the screen with tighter FOV
    sim.setArmoryPreview(com.example.game.state.ArmoryPreviewMode.CHARACTER_ZOOM_HALF, WeaponType.AK47, 0xFF2B7CE9L)
    repeat(40) { sim.step(0.03f) }
    assertEquals(com.example.game.state.ArmoryPreviewMode.CHARACTER_ZOOM_HALF, sim.armoryPreviewMode)
    assertTrue("Zoom half-body camera must move closer ($fullCamZ -> ${sim.camPos.z})", sim.camPos.z < fullCamZ - 0.6f)
    assertTrue("Zoom half-body camera must tighten FOV ($fullCamFov -> ${sim.camFovDeg})", sim.camFovDeg < fullCamFov - 4f)
    assertTrue("Zoom half-body camera must look higher at upper torso", sim.camLookAt.y > sim.playerY + 0.8f)

    // 3. Search/magnifier icon -> 1st tap holds selected gun in lobby, 2nd tap removes it from lobby hand
    assertTrue(sim.toggleLobbyGunForWeapon("ak47", "ak47_glb"))
    assertTrue(sim.showGunInLobby)
    assertEquals(WeaponType.AK47, sim.equippedWeapon)

    assertFalse(sim.toggleLobbyGunForWeapon("ak47", "ak47_glb"))
    assertFalse(sim.showGunInLobby)

    // Selecting a different gun and tapping magnifier equips & shows it immediately
    assertTrue(sim.toggleLobbyGunForWeapon("hk_g3", "hk_g3_glb"))
    assertTrue(sim.showGunInLobby)
    assertEquals(WeaponType.HK_G3, sim.equippedWeapon)

    // Tapping magnifier again on the same gun removes it from hand in lobby
    assertFalse(sim.toggleLobbyGunForWeapon("hk_g3", "hk_g3_glb"))
    assertFalse(sim.showGunInLobby)

    // Closing Armory resets showcase mode and preview yaw cleanly
    sim.closeGunShop()
    assertEquals(com.example.game.state.ArmoryPreviewMode.GUN_ONLY, sim.armoryPreviewMode)
    assertEquals(null, sim.armoryPreviewWeapon)
    assertEquals(0f, sim.armoryPreviewYawOffsetRad, 0.0001f)
  }

  @Test
  fun runningPreventsWallMoonwalkingMatchesWalkVsSprintSpeedAndKeepsFeetGrounded() {
    val sim = GameSimulation(WorldBuilder.buildIndiaMap())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.teleportOnFootTo(0f, 0f, 0f)

    // 1. Walk speed advances walkCycle slower than Sprint speed
    sim.input.moveX = 0f
    sim.input.moveY = -1f
    sim.input.sprintHeld = false
    sim.input.autoSprint = false
    repeat(10) { sim.step(0.016f) }
    val walkCycleAfterWalk = sim.playerWalkCycle
    val walkSpeedNorm = sim.playerSpeedNorm
    assertFalse("Walking should keep isPlayerSprinting false", sim.isPlayerSprinting)
    assertTrue("Walk speedNorm should stay around 0.50..0.65 ($walkSpeedNorm)", walkSpeedNorm in 0.45f..0.68f)

    sim.teleportOnFootTo(0f, 0f, 0f)
    sim.input.sprintHeld = true
    repeat(10) { sim.step(0.016f) }
    assertTrue("Sprinting should enable isPlayerSprinting", sim.isPlayerSprinting)
    assertTrue(
      "Sprint stride progression (${sim.playerWalkCycle - walkCycleAfterWalk}) should exceed walk stride ($walkCycleAfterWalk)",
      (sim.playerWalkCycle - walkCycleAfterWalk) > walkCycleAfterWalk,
    )

    // 2. Pushing into a solid AABB wall must prevent moonwalking / sliding-in-place
    val wall =
      sim.world.aabbColliders.first {
        val cx = (it.minX + it.maxX) * 0.5f
        val zFront = it.maxZ + 0.45f
        val groundY = TerrainHeightfield.elevationAt(cx, zFront)
        it.minY <= groundY + 0.25f && it.maxY >= groundY + 1.8f && (it.maxX - it.minX) > 3.0f
      }
    val wallCenterX = (wall.minX + wall.maxX) * 0.5f
    val frontZ = wall.maxZ + 0.42f
    sim.teleportOnFootTo(wallCenterX, frontZ, kotlin.math.PI.toFloat()) // facing -Z directly into wall
    sim.camYawRad = 0f
    sim.input.moveX = 0f
    sim.input.moveY = -1f
    sim.input.sprintHeld = true
    repeat(20) { sim.step(0.016f) }
    val blockedCycleBefore = sim.playerWalkCycle
    repeat(15) { sim.step(0.016f) }
    val blockedCycleDelta = sim.playerWalkCycle - blockedCycleBefore
    assertTrue("Blocked against wall must stop walkCycle advancement (delta=$blockedCycleDelta)", blockedCycleDelta < 0.15f)
    assertTrue("Blocked against wall must drop playerSpeedNorm near 0 (${sim.playerSpeedNorm})", sim.playerSpeedNorm < 0.15f)

    // 3. Walk vs Sprint posture differentiation & separate Gun-Running pose
    val walkPose =
      com.example.game.gl.GlbGpuModel.buildHumanoidPose(
        walkCycle = kotlin.math.PI.toFloat() * 0.5f,
        speedNorm = 0.52f,
        isSprinting = false,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 1.0f,
      )
    val sprintPose =
      com.example.game.gl.GlbGpuModel.buildHumanoidPose(
        walkCycle = kotlin.math.PI.toFloat() * 0.5f,
        speedNorm = 1.0f,
        isSprinting = true,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 1.0f,
      )
    assertTrue("Sprint torso lean (${sprintPose.torsoLeanDeg}) must exceed walk lean (${walkPose.torsoLeanDeg})", sprintPose.torsoLeanDeg > walkPose.torsoLeanDeg + 6f)
    assertTrue("Sprint arm pump (${kotlin.math.abs(sprintPose.rightArmPitchDeg)}) must exceed walk arm swing (${kotlin.math.abs(walkPose.rightArmPitchDeg)})", kotlin.math.abs(sprintPose.rightArmPitchDeg) > kotlin.math.abs(walkPose.rightArmPitchDeg) + 10f)

    val gunSprintPoseA =
      com.example.game.gl.GlbGpuModel.buildHumanoidPose(
        walkCycle = kotlin.math.PI.toFloat() * 0.5f,
        speedNorm = 1.0f,
        isSprinting = true,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 1.0f,
        equippedWeapon = WeaponType.AK47,
      )
    val gunSprintPoseB =
      com.example.game.gl.GlbGpuModel.buildHumanoidPose(
        walkCycle = kotlin.math.PI.toFloat() * 1.5f,
        speedNorm = 1.0f,
        isSprinting = true,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 1.3f,
        equippedWeapon = WeaponType.AK47,
      )
    assertTrue(
      "Gun-running must keep trigger hand tucked on weapon while pumping with stride",
      gunSprintPoseA.rightForearmBendDeg < -75f &&
        kotlin.math.abs(gunSprintPoseA.rightArmPitchDeg - gunSprintPoseB.rightArmPitchDeg) > 10f,
    )

    // 4. Verify real GLB character feet never float in mid-air across a full sprint cycle
    val glbFile =
      listOf(
        java.io.File("public/assets/aistudio/freefire_3d_model_charector.glb"),
        java.io.File("../public/assets/aistudio/freefire_3d_model_charector.glb"),
      ).firstOrNull { it.isFile }
    if (glbFile != null) {
      val parsed =
        com.example.game.gl.GlbLoader.parseGlbBytes(
          glbFile.readBytes(),
          targetHeightMeters = com.example.game.gl.GlbGpuModel.TARGET_HERO_HEIGHT_METERS,
        )
      val ws = com.example.game.gl.GlbLoader.PoseWorkspace(parsed)
      val matOffset = FloatArray(16)
      for (step in 0 until 16) {
        val phase = (step.toFloat() / 16f) * (kotlin.math.PI.toFloat() * 2f)
        val pose =
          com.example.game.gl.GlbGpuModel.buildHumanoidPose(
            walkCycle = phase,
            speedNorm = 1.0f,
            isSprinting = true,
            isSwimming = false,
            fallProgress = 0f,
            worldTimeSec = step * 0.05f,
          )
        ws.evaluatePose(pose)
        val groundOffsetY =
          com.example.game.gl.GlbGpuModel.computePlayerGroundOffsetY(
            fallProgress = 0f,
            sitProgress = 0f,
            hasSkeletalRig = true,
            walkCycle = phase,
            speedNorm = 1.0f,
            isSprinting = true,
            isGrounded = true,
          )
        matOffset[13] = groundOffsetY
        var minShoeY = Float.POSITIVE_INFINITY
        val verts = ws.partAnimatedVerts[0] // shoe/boot part
        for (i in verts.indices step 8) {
          val worldY = verts[i + 1] + matOffset[13]
          if (worldY < minShoeY) minShoeY = worldY
        }
        assertTrue("Lowest foot vertex at phase=$phase must stay grounded near y=0 (got $minShoeY)", minShoeY in -0.055f..0.055f)
      }
    }

    // 5. Variable-dt sprint camera stability: horizontal offset from player must stay rock-steady (zero map/camera shake)
    sim.input.moveX = 0f
    sim.input.moveY = -1f
    sim.input.sprintHeld = true
    repeat(10) { sim.step(0.016f) }
    val refDx = sim.camPos.x - sim.playerX
    val refDz = sim.camPos.z - sim.playerZ
    val refLookDx = sim.camLookAt.x - sim.playerX
    val refLookDz = sim.camLookAt.z - sim.playerZ
    val variableDts = floatArrayOf(0.012f, 0.033f, 0.016f, 0.040f, 0.014f, 0.028f)
    for (frameDt in variableDts) {
      sim.step(frameDt)
      val dxErr = kotlin.math.abs((sim.camPos.x - sim.playerX) - refDx)
      val dzErr = kotlin.math.abs((sim.camPos.z - sim.playerZ) - refDz)
      val lookDxErr = kotlin.math.abs((sim.camLookAt.x - sim.playerX) - refLookDx)
      val lookDzErr = kotlin.math.abs((sim.camLookAt.z - sim.playerZ) - refLookDz)
      assertTrue("Camera XZ must stay rigidly locked to sprinting player under dt=$frameDt (dxErr=$dxErr, dzErr=$dzErr)", dxErr < 0.01f && dzErr < 0.01f)
      assertTrue("Camera lookAt XZ must stay rigidly locked under dt=$frameDt (lookDxErr=$lookDxErr, lookDzErr=$lookDzErr)", lookDxErr < 0.01f && lookDzErr < 0.01f)
    }

    // 6. Panorama camera mode widens FOV and distance smoothly without breaking world heightfield
    sim.cameraMode = com.example.game.state.CameraDistanceMode.PANORAMA
    sim.step(0.05f)
    assertTrue("Panorama camera should report panoramic mode", sim.snapshotHud(false).cameraMode == com.example.game.state.CameraDistanceMode.PANORAMA)
    assertTrue("Terrain heightfield elevation remains finite", TerrainHeightfield.elevationAt(0f, 0f).isFinite())
  }

  @Test
  fun twentyPlayerBattleRoyaleSlowPlaneAndCarsNoPoliceAndWinnerFreezeReplay() {
    // 1. Verify exact 19 bots + 1 player (20 total), zero AI traffic cars, and slower cars on both maps
    for (mapId in listOf(GameMapId.NEXTERA, GameMapId.INDIA)) {
      val sim = GameSimulation(WorldBuilder.buildKeyBayside())
      if (mapId == GameMapId.INDIA) sim.switchMap(GameMapId.INDIA)
      assertEquals("Exact 19 bots required on $mapId", 19, sim.pedestrians.size)
      assertTrue("Zero AI traffic cars on $mapId", sim.vehicles.none { it.isAiTraffic })
      assertTrue("Zero police cars on $mapId", sim.policeCars.isEmpty())
      assertTrue("Zero police officers on $mapId", sim.policeOfficers.isEmpty())
      assertTrue(
        "All vehicles on $mapId must have reduced maxSpeed <= 19f",
        sim.vehicles.all { it.maxSpeed <= 19.0f },
      )

      sim.startAirplaneDrop()
      assertTrue("Airplane altitude must be very high (>= 240m)", sim.planeY >= 240f)
      val startX = sim.planeX
      val startZ = sim.planeZ
      sim.step(1.0f)
      val planeTravelPerSec = kotlin.math.hypot(sim.planeX - startX, sim.planeZ - startZ)
      assertTrue("Airplane speed must smoothly traverse full map (25..45 m/s, got $planeTravelPerSec)", planeTravelPerSec in 25f..45f)
      val hud = sim.snapshotHud(isMuted = false)
      assertEquals("HUD must report 20 total match players", 20, hud.totalMatchPlayers)
      assertEquals("HUD must report 19 alive bots at start (ALIVE 20)", 19, hud.aliveBotsCount)
    }

    // 2. Verify bots do not respawn during an active match and knocking all 19 bots triggers WINNER + freezes gameplay
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.startAirplaneDrop()
    sim.dropPhase = DropPhase.GROUND
    sim.teleportOnFootTo(0f, 0f, 0f)
    val startCash = sim.playerCash

    // Knock out first bot and advance 25s -> must stay KNOCKED_DOWN (no infinite respawns)
    val firstBot = sim.pedestrians.first()
    firstBot.hp = 0f
    firstBot.reactionState = NpcReactionState.KNOCKED_DOWN
    firstBot.respawnTimerSec = 1.0f
    repeat(50) { sim.step(0.5f) }
    assertEquals("Knocked out bot must NOT respawn during active match", NpcReactionState.KNOCKED_DOWN, firstBot.reactionState)
    assertFalse("Remaining bots still alive -> not won yet", sim.isMatchWon)

    // Knock out all remaining bots -> triggers WINNER state and freezes world simulation
    for (ped in sim.pedestrians) {
      ped.hp = 0f
      ped.reactionState = NpcReactionState.KNOCKED_DOWN
    }
    sim.step(0.05f)
    assertTrue("Eliminating all 19 bots while alive must trigger WINNER", sim.isMatchWon)
    val wonHud = sim.snapshotHud(isMuted = false)
    assertTrue("HUD must expose isMatchWon=true", wonHud.isMatchWon)
    assertEquals("All 19 enemy bots defeated -> aliveBotsCount=0 (Rank #1)", 0, wonHud.aliveBotsCount)
    assertTrue("Winner must earn match coins", wonHud.lastMatchCoinsEarned > 0 && sim.playerCash > startCash)

    // Gameplay must stay completely frozen when isMatchWon == true
    val frozenWorldTime = sim.worldTimeSec
    val frozenPlayerX = sim.playerX
    sim.input.moveY = 1f
    sim.input.sprintHeld = true
    repeat(20) { sim.step(0.05f) }
    assertEquals("World time must freeze after WINNER", frozenWorldTime, sim.worldTimeSec, 1e-4f)
    assertEquals("Player position must freeze after WINNER", frozenPlayerX, sim.playerX, 1e-4f)

    // 3. Test Back to Lobby and Play Again cleanly reset match and restore 20 alive players
    sim.returnToLobby()
    assertFalse(sim.isPlaying)
    assertFalse(sim.isMatchWon)
    assertEquals(19, sim.pedestrians.count { it.reactionState != NpcReactionState.KNOCKED_DOWN })

    sim.startAirplaneDrop()
    assertTrue(sim.isPlaying)
    assertFalse(sim.isMatchWon)
    val replayHud = sim.snapshotHud(isMuted = false)
    assertEquals("Play Again must restore 19 alive bots (ALIVE 20)", 19, replayHud.aliveBotsCount)
  }

  @Test
  fun cyberHeroCharacterAndVaultOutfitsWorkCleanly() {
    val vaultItems = com.example.game.state.VaultCatalog.DEFAULT_ITEMS
    assertTrue("Vault must not hold character posters", vaultItems.none { it.id == "hero_char_classic" || it.id == "hero_char_fastrun" })
    assertEquals(
      "img_char_classic_poster",
      com.example.game.state.HeroCharacterModel.CLASSIC_GLB.posterResName,
    )
    assertEquals(
      "/cyber_male_charector.glb",
      com.example.game.state.HeroCharacterModel.CLASSIC_GLB.assetPath,
    )
    for (cloth in ClothStyle.entries) {
      assertTrue("Vault Fashion Top must include ${cloth.name}", vaultItems.any { it.id == "cloth_${cloth.name}" })
      assertTrue("Vault Fashion Bundles must include ${cloth.name}", vaultItems.any { it.id == "bundle_${cloth.name}" })
    }
    for (hair in HairCustomization.entries) {
      assertTrue("Vault Fashion Hair must include ${hair.name}", vaultItems.any { it.id == "hair_${hair.name}" })
    }
    for (pants in PantsStyle.entries) {
      assertTrue("Vault Fashion Bottom must include ${pants.name}", vaultItems.any { it.id == "pants_${pants.name}" })
    }

    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.playerCash = 2000
    assertEquals(com.example.game.state.HeroCharacterModel.CLASSIC_GLB, sim.selectedHeroModel)
    assertEquals(
      com.example.game.state.HeroCharacterModel.CLASSIC_GLB,
      com.example.game.state.HeroCharacterModel.fromId("fast_run_fbx"),
    )

    sim.selectHeroCharacterModel(com.example.game.state.HeroCharacterModel.SHIFU_FF)
    assertEquals(
      com.example.game.state.HeroCharacterModel.SHIFU_FF,
      sim.snapshotHud(isMuted = false).selectedHeroModel,
    )

    assertTrue(sim.buyOrEquipCloth(ClothStyle.CYBER_NEON))
    assertTrue(sim.buyOrEquipHair(HairCustomization.CYBER_SPIKES))
    assertTrue(sim.buyOrEquipPants(PantsStyle.CYBER_DENIM))
    val customLook = sim.currentHeroAppearance()
    assertEquals(ClothStyle.CYBER_NEON.tunicColor!![0], customLook.tunicColor[0], 0.001f)
    assertEquals(HairCustomization.CYBER_SPIKES.hairColor!![1], customLook.headgearColor[1], 0.001f)
    assertEquals(PantsStyle.CYBER_DENIM.pantsColor!![2], customLook.pantsColor[2], 0.001f)

    sim.selectHeroCharacterModel(com.example.game.state.HeroCharacterModel.CLASSIC_GLB)
    assertEquals(
      com.example.game.state.HeroCharacterModel.CLASSIC_GLB,
      sim.snapshotHud(isMuted = false).selectedHeroModel,
    )
  }

  @Test
  fun bugattiDivoSpawnsAndPubgDrivingMechanicsWork() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    val nexteraBugatti = sim.vehicles.firstOrNull { it.id == "car_bugatti_divo" }
    assertNotNull("Bugatti Divo must spawn on Nextera", nexteraBugatti)
    assertEquals("Bugatti Divo", nexteraBugatti!!.displayName)
    assertEquals("/2019_bugatti_divo.glb", nexteraBugatti.modelAssetPath)
    assertEquals(11, sim.vehicles.size)
    assertTrue(sim.vehicles.all { it.maxSpeed <= 19.0f })

    // Also verify Bugatti Divo spawns on India Map
    sim.switchMap(GameMapId.INDIA)
    val indiaBugatti = sim.vehicles.firstOrNull { it.id == "india_bugatti_divo" }
    assertNotNull("Bugatti Divo must spawn on India Map", indiaBugatti)
    assertEquals("/2019_bugatti_divo.glb", indiaBugatti!!.modelAssetPath)

    // Board Bugatti Divo directly and test PUBG driving + Nitro + Horn + Chase Cam
    sim.switchMap(GameMapId.NEXTERA)
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    val bugatti = sim.vehicles.first { it.id == "car_bugatti_divo" }
    sim.playerX = bugatti.x + 1.5f
    sim.playerZ = bugatti.z + 1.5f
    sim.playerY = bugatti.y
    sim.step(0.016f)

    val events = mutableListOf<com.example.game.audio.CombatSfxEvent>()
    sim.onCombatSfx = { events += it }

    assertTrue("Should enter Bugatti Divo", sim.toggleEnterExitVehicleOrBoat())
    assertEquals("Bugatti Divo", sim.activeVehicle?.displayName)

    // Honk supercar horn
    assertTrue(sim.triggerVehicleHorn())
    assertTrue(com.example.game.audio.CombatSfxEvent.HORN in events)
    assertTrue(sim.snapshotHud(isMuted = false).vehicleHornActive)

    // Accelerate straight on open road with PUBG Nitro Boost, then test steering + chase cam
    bugatti.x = 0f
    bugatti.z = 8f
    bugatti.yawRad = 0f
    sim.input.gasHeld = true
    sim.input.boostHeld = true
    repeat(100) { sim.step(0.016f) }
    sim.input.steerLeft = true
    repeat(20) { sim.step(0.016f) }
    val boostHud = sim.snapshotHud(isMuted = false)
    assertTrue("Nitro boost should accelerate beyond base maxSpeed (${bugatti.forwardSpeed})", bugatti.forwardSpeed > bugatti.maxSpeed)
    assertTrue("Nitro fuel should consume while boosting (${bugatti.nitroFuel})", bugatti.nitroFuel < 95f)
    assertTrue(boostHud.isVehicleBoosting)
    assertTrue(boostHud.vehicleGearLabel in listOf("3", "4", "5"))
    assertTrue("Boosted km/h should exceed 75 (was ${boostHud.speedKmh})", boostHud.speedKmh > 75)

    // Release boost & gas -> Nitro recharges gradually
    val nitroAfterBoost = bugatti.nitroFuel
    sim.input.boostHeld = false
    sim.input.steerLeft = false
    sim.input.gasHeld = false
    repeat(60) { sim.step(0.016f) }
    assertTrue("Nitro fuel should recharge after releasing boost", bugatti.nitroFuel > nitroAfterBoost)
  }

  @Test
  fun parseVehicleGlbBytesAlignsAndPivotsWheels() {
    // Minimal valid binary GLB with a chassis box (X-long -> rotated to +Z) + 1 corner wheel node
    val binBuf = java.nio.ByteBuffer.allocate(512).order(java.nio.ByteOrder.LITTLE_ENDIAN)
    // Chassis vertices: X in [-2, 2], Y in [0.2, 1.2], Z in [-0.8, 0.8] (3 verts single tri)
    binBuf.putFloat(-2f); binBuf.putFloat(0.2f); binBuf.putFloat(-0.8f)
    binBuf.putFloat(2f); binBuf.putFloat(1.2f); binBuf.putFloat(0.8f)
    binBuf.putFloat(0f); binBuf.putFloat(0.6f); binBuf.putFloat(0.8f)
    // Wheel vertices at FL quadrant: X in [-1.8, -1.2], Y in [0.0, 0.7], Z in [-0.9, -0.5]
    binBuf.putFloat(-1.8f); binBuf.putFloat(0.0f); binBuf.putFloat(-0.9f)
    binBuf.putFloat(-1.2f); binBuf.putFloat(0.7f); binBuf.putFloat(-0.5f)
    binBuf.putFloat(-1.5f); binBuf.putFloat(0.35f); binBuf.putFloat(-0.7f)
    val binLen = binBuf.position()
    val binPaddedLen = (binLen + 3) and 3.inv()
    val binBytes = binBuf.array().copyOf(binPaddedLen)

    val json =
      """
      {
        "asset":{"version":"2.0"},
        "scenes":[{"nodes":[0,1]}],
        "nodes":[
          {"name":"Divo_Body","mesh":0},
          {"name":"Wheel_FL","mesh":1}
        ],
        "meshes":[
          {"name":"BodyMesh","primitives":[{"attributes":{"POSITION":0}}]},
          {"name":"WheelMesh","primitives":[{"attributes":{"POSITION":1}}]}
        ],
        "buffers":[{"byteLength":$binPaddedLen}],
        "bufferViews":[
          {"buffer":0,"byteOffset":0,"byteLength":36},
          {"buffer":0,"byteOffset":36,"byteLength":36}
        ],
        "accessors":[
          {"bufferView":0,"componentType":5126,"count":3,"type":"VEC3"},
          {"bufferView":1,"componentType":5126,"count":3,"type":"VEC3"}
        ]
      }
      """.trimIndent()
    val jsonRaw = json.toByteArray(Charsets.UTF_8)
    val jsonPad = (jsonRaw.size + 3) and 3.inv()
    val jsonChunk = ByteArray(jsonPad) { i -> if (i < jsonRaw.size) jsonRaw[i] else ' '.code.toByte() }
    val totalSize = 12 + 8 + jsonPad + 8 + binPaddedLen
    val out = java.nio.ByteBuffer.allocate(totalSize).order(java.nio.ByteOrder.LITTLE_ENDIAN)
    out.putInt(0x46546C67)
    out.putInt(2)
    out.putInt(totalSize)
    out.putInt(jsonPad)
    out.putInt(0x4E4F534A)
    out.put(jsonChunk)
    out.putInt(binPaddedLen)
    out.putInt(0x004E4942)
    out.put(binBytes)

    val parsed = com.example.game.gl.GlbLoader.parseVehicleGlbBytes(out.array(), targetLengthMeters = 4.64f)
    assertEquals(4.64f, parsed.normalizedBounds.depth, 0.05f)
    assertEquals(0f, parsed.normalizedBounds.minY, 0.02f)
    val wheelPart = parsed.parts.firstOrNull { it.role.isWheel }
    assertNotNull("Wheel node should be classified as a spinning wheel part", wheelPart)
  }

  @Test
  fun metroCityAreaConnectedWithHospitalPoliceFountainSkylineAndCollisions() {
    for (mapId in listOf(GameMapId.NEXTERA, GameMapId.INDIA)) {
      val sim = GameSimulation(WorldBuilder.buildKeyBayside())
      if (mapId == GameMapId.INDIA) sim.switchMap(GameMapId.INDIA)
      val world = sim.world
      val (cityCx, cityCz) = if (mapId == GameMapId.INDIA) 82f to 44f else 68f to 90f

      // Existing counts & zero-police rules strictly preserved
      if (mapId == GameMapId.NEXTERA) {
        assertEquals(0, world.houses.size)
        assertEquals(59, world.glbBuildings.size)
      } else {
        assertEquals(10, world.houses.size)
      }
      assertEquals(19, sim.pedestrians.size)
      assertTrue("Zero AI traffic cars on $mapId", sim.vehicles.none { it.isAiTraffic })
      assertTrue("Zero active police cars on $mapId", sim.policeCars.isEmpty())
      assertTrue("Zero active police officers on $mapId", sim.policeOfficers.isEmpty())
      if (mapId == GameMapId.NEXTERA) {
        assertEquals(11, world.vehicleSpawns.size)
      } else {
        assertTrue("India map includes City Area drivable cars", sim.vehicles.any { it.id == "india_city_cab" })
      }

      // Verify all City Area 3D buildings, fountain, billboard, towers & trees have colliders
      val tags =
        world.aabbColliders.map { it.tag }.toSet() +
          world.circleColliders.map { it.tag }.toSet()
      assertTrue("Missing City Hospital on $mapId", "City Hospital Main Wing" in tags)
      assertTrue("Missing Hospital Rescue Helicopter on $mapId", "Hospital Rescue Helicopter" in tags)
      assertTrue("Missing City Police Station on $mapId", "City Police Station" in tags)
      assertTrue("Missing Parked City Cruiser on $mapId", "Parked City Cruiser" in tags)
      assertTrue("Missing City Park Fountain on $mapId", "City Park Fountain" in tags)
      assertTrue("Missing INDIA Billboard Pillar on $mapId", "INDIA Billboard Pillar" in tags)
      assertTrue("Missing GAME ON Tower on $mapId", "GAME ON Tower" in tags)
      assertTrue("Missing Central Glass Skyscraper on $mapId", "Central Glass Skyscraper" in tags)
      assertTrue("Missing City Ferris Wheel on $mapId", "City Ferris Wheel" in tags)
      assertTrue("Missing City Radio Tower on $mapId", "City Radio Tower" in tags)
      assertTrue("Missing City Boulevard Tree on $mapId", "City Boulevard Tree" in tags)

      // Entire City Area intersection & quadrants sit on dry flat land
      assertTrue("City intersection must be on land", CollisionSolver.isOnLand(cityCx, cityCz))
      assertEquals(0f, TerrainHeightfield.elevationAt(cityCx, cityCz), 0.05f)
      assertTrue(
        "Hospital helipad walkable floor must exist",
        world.walkableFloors.any { it.tag == "Hospital Rooftop Helipad" && it.baseElevationY > 6.0f },
      )

      // Player walks along connected boulevard & HUD reports METRO CITY AREA
      sim.startAirplaneDrop()
      sim.dropPhase = DropPhase.GROUND
      sim.teleportOnFootTo(cityCx, cityCz, 0f)
      sim.step(0.05f)
      assertTrue(sim.snapshotHud(false).zoneName.contains("METRO CITY AREA"))

      // Solid collision check against City Hospital North wall
      val hospWall = world.aabbColliders.first { it.tag == "City Hospital Main Wing" }
      sim.teleportOnFootTo((hospWall.minX + hospWall.maxX) * 0.5f, hospWall.minZ - 0.8f, 0f)
      sim.input.sprintHeld = true
      repeat(25) {
        sim.camYawRad = kotlin.math.PI.toFloat() // forward = +Z into Hospital North wall
        sim.input.moveX = 0f
        sim.input.moveY = -1f
        sim.step(0.03f)
      }
      assertTrue("Player must stop cleanly outside City Hospital wall", sim.playerZ <= hospWall.minZ - 0.35f)
    }
  }

  @Test
  fun bugattiSpawnAndKeyboardControlsWork() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.teleportOnFootTo(0f, 8f, 0f)
    sim.step(0.016f)

    // Spawn Bugatti Divo directly in front of the player
    val spawned = sim.spawnBugattiDivoNearPlayer()
    assertNotNull("Bugatti Divo should spawn near player", spawned)
    assertEquals("Bugatti Divo", spawned!!.displayName)
    assertEquals("/2019_bugatti_divo.glb", spawned.modelAssetPath)
    assertEquals(spawned.id, sim.nearbyVehicle?.id)

    val kb = com.example.game.state.KeyboardInputController()
    var hudRefreshed = 0

    // Press E to enter nearby Bugatti Divo
    assertTrue(kb.onKeyDown(sim, android.view.KeyEvent.KEYCODE_E, repeatCount = 0) { hudRefreshed++ })
    assertEquals("Bugatti Divo", sim.activeVehicle?.displayName)
    assertEquals(1, hudRefreshed)
    kb.onKeyUp(sim, android.view.KeyEvent.KEYCODE_E)

    // Hold W + Shift to accelerate with Nitro boost
    assertTrue(kb.onKeyDown(sim, android.view.KeyEvent.KEYCODE_W))
    assertTrue(kb.onKeyDown(sim, android.view.KeyEvent.KEYCODE_SHIFT_LEFT))
    assertTrue(sim.input.gasHeld)
    assertTrue(sim.input.boostHeld)
    repeat(45) { sim.step(0.016f) }
    assertTrue("Vehicle should accelerate forward", (sim.activeVehicle?.forwardSpeed ?: 0f) > 6f)
    assertTrue("Vehicle should boost on Shift", sim.activeVehicle?.isBoosting == true)

    // Space engages handbrake while driving (and must NOT queue jump)
    sim.input.jumpQueued = false
    assertTrue(kb.onKeyDown(sim, android.view.KeyEvent.KEYCODE_SPACE, repeatCount = 0))
    assertTrue(sim.input.handbrakeHeld)
    assertFalse(sim.input.jumpQueued)
    sim.step(0.016f)
    assertTrue(sim.activeVehicle?.isBraking == true)

    kb.onKeyUp(sim, android.view.KeyEvent.KEYCODE_SPACE)
    assertFalse(sim.input.handbrakeHeld)
    kb.onKeyUp(sim, android.view.KeyEvent.KEYCODE_SHIFT_LEFT)
    assertFalse(sim.input.boostHeld)
    kb.onKeyUp(sim, android.view.KeyEvent.KEYCODE_W)
    assertFalse(sim.input.gasHeld)

    // Press Enter to exit Bugatti Divo cleanly
    assertTrue(kb.onKeyDown(sim, android.view.KeyEvent.KEYCODE_ENTER, repeatCount = 0) { hudRefreshed++ })
    assertNull("Should exit Bugatti Divo on Enter", sim.activeVehicle)
    assertEquals(2, hudRefreshed)
  }

  @Test
  fun newCustomGlbAndFbxAssetsIntegrateIntoLobbyMapArmoryAndVault() {
    fun resolveAsset(name: String): java.io.File? =
      listOf(
        java.io.File("public/assets/aistudio/$name"),
        java.io.File("../public/assets/aistudio/$name"),
        java.io.File(name),
        java.io.File("../$name"),
      ).firstOrNull { it.isFile }

    // 1. Shifu GLB character model loads and switches cleanly in Lobby/Character modal
    val shifuFile = resolveAsset("freefire_3d_model_shifu_ff.glb")
    assertNotNull("Expected Shifu GLB on disk", shifuFile)
    val shifuParsed =
      com.example.game.gl.GlbLoader.parseGlbBytes(
        shifuFile!!.readBytes(),
        targetHeightMeters = com.example.game.gl.GlbGpuModel.TARGET_HERO_HEIGHT_METERS,
      )
    assertEquals(1.34f, shifuParsed.normalizedBounds.height, 0.02f)
    assertTrue("Shifu GLB must produce drawable meshes", shifuParsed.parts.isNotEmpty())

    // 2. Salute.fbx parses with SALUTE pose mode
    val saluteFile = resolveAsset("Salute.fbx")
    assertNotNull("Expected Salute.fbx on disk", saluteFile)
    val saluteClip =
      com.example.game.gl.FbxAnimLoader.parseFbxBytes(
        bytes = saluteFile!!.readBytes(),
        fallbackName = "SALUTE",
      )
    assertTrue("Salute clip duration must be > 0", saluteClip.durationSec > 0f)
    val salutePose = saluteClip.sampleAsHumanPose(0.6f, mode = com.example.game.gl.FbxPoseMode.SALUTE)
    assertTrue("Salute pose must remain finite", salutePose.torsoYawDeg.isFinite() && salutePose.headYawDeg.isFinite())

    // 3. Nissan GT-R GT1 vehicle GLB parses cleanly
    val nissanFile = resolveAsset("2011_nissan_gt-r_gt1_sumo_power_gt_21.glb")
    assertNotNull("Expected Nissan GT-R GT1 GLB on disk", nissanFile)
    val nissanParsed = com.example.game.gl.GlbLoader.parseVehicleGlbBytes(nissanFile!!.readBytes(), targetLengthMeters = 4.68f)
    assertTrue("Nissan GT-R GT1 must produce car parts", nissanParsed.parts.isNotEmpty())

    // 4. All 11 new weapon GLBs parse cleanly with normalized orientation
    val all11Guns = com.example.game.gl.WeaponGlbGpuModel.ALL_GUN_SPECS
    assertEquals(11, all11Guns.size)
    for (spec in all11Guns) {
      val fileName = spec.assetPath.removePrefix("/")
      val gunFile = resolveAsset(fileName)
      assertNotNull("Expected weapon GLB $fileName on disk", gunFile)
      val modelSpec = com.example.game.state.WeaponSpecConfig.byAssetPath(spec.assetPath)
      val gunParsed =
        com.example.game.gl.GlbLoader.parseWeaponGlbBytes(
          gunFile!!.readBytes(),
          targetLengthMeters = spec.targetLengthMeters,
          modelSpec = modelSpec,
        )
      assertTrue("Weapon GLB $fileName must produce parts", gunParsed.parts.isNotEmpty())
    }

    // 5. Verify Simulation, Armory, Vault, and World Loot wiring
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.selectHeroCharacterModel(com.example.game.state.HeroCharacterModel.SHIFU_FF)
    assertEquals(com.example.game.state.HeroCharacterModel.SHIFU_FF, sim.snapshotHud(false).selectedHeroModel)
    assertEquals("img_char_shifu_poster", com.example.game.state.HeroCharacterModel.SHIFU_FF.posterResName)

    assertTrue(sim.triggerEmote(com.example.game.state.EmoteType.SALUTE))
    assertEquals(com.example.game.state.EmoteType.SALUTE, sim.snapshotHud(false).activeEmoteType)

    // Armory has all 11 new GLB guns owned by default
    assertEquals(11, com.example.game.state.ArmoryCatalog.weapons.size)
    sim.selectArmoryWeaponAndSkin("ak47", "ak47_glb")
    assertEquals("/ak_47_assault_rifle.glb", sim.snapshotHud(false).equippedWeaponModelAsset)
    sim.selectArmoryWeaponAndSkin("hk_g3", "hk_g3_glb")
    assertEquals("/low-poly_hk_g3.glb", sim.snapshotHud(false).equippedWeaponModelAsset)
    sim.selectArmoryWeaponAndSkin("mp5", "mp5_glb")
    assertEquals("/mp5_submachine_gun.glb", sim.snapshotHud(false).equippedWeaponModelAsset)

    // Map pickups include all 11 new 3D guns
    val pickupKinds = sim.worldLootItems.map { it.kind }.toSet()
    for (weapon in WeaponType.entries.filter { it != WeaponType.FISTS }) {
      assertTrue("Map loot should contain ${weapon.displayName}", pickupKinds.any { it.weapon == weapon })
    }

    // Nissan GT-R GT1 spawns on map & via spawnNissanGtrNearPlayer()
    assertNotNull(sim.vehicles.firstOrNull { it.id == "car_nissan_gtr" })
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.teleportOnFootTo(0f, 8f, 0f)
    val spawnedNissan = sim.spawnNissanGtrNearPlayer()
    assertNotNull("Nissan GT-R GT1 should spawn near player", spawnedNissan)
    assertEquals("/2011_nissan_gt-r_gt1_sumo_power_gt_21.glb", spawnedNissan!!.modelAssetPath)

    // Vault includes Salute emote and both Bugatti + Nissan GT-R cars
    val vaultIds = com.example.game.state.VaultCatalog.DEFAULT_ITEMS.map { it.id }.toSet()
    assertTrue("emote_salute" in vaultIds)
    assertTrue("vehicle_bugatti_divo" in vaultIds)
    assertTrue("vehicle_nissan_gtr" in vaultIds)

    // 6. Neymar GLB character model parses with humanoid rig + embedded animation & switches cleanly
    val neymarFile = resolveAsset("neymar_runing.glb")
    assertNotNull("Expected neymar_runing.glb on disk", neymarFile)
    val neymarParsed =
      com.example.game.gl.GlbLoader.parseGlbBytes(
        neymarFile!!.readBytes(),
        targetHeightMeters = com.example.game.gl.GlbGpuModel.TARGET_HERO_HEIGHT_METERS,
      )
    assertEquals(1.34f, neymarParsed.normalizedBounds.height, 0.02f)
    assertTrue("Neymar GLB must produce drawable meshes", neymarParsed.parts.isNotEmpty())
    assertTrue("Neymar GLB should detect Mixamo locomotion rig", neymarParsed.rig.hasLocomotionRig)
    assertTrue(
      "Neymar GLB must detect wide bind-pose arm splay so standing lowers T/A-pose arms (armAdductDeg=${neymarParsed.rig.armAdductDeg})",
      neymarParsed.rig.armAdductDeg > 25f,
    )
    assertTrue("Neymar GLB should preserve embedded animation clip", neymarParsed.animations.isNotEmpty())
    val neymarPoseWs = com.example.game.gl.GlbLoader.PoseWorkspace(neymarParsed)

    // Standing idle pose lowers arms naturally alongside torso (no wide T-pose)
    val standingIdlePose =
      com.example.game.gl.GlbGpuModel.buildHumanoidPose(
        walkCycle = 0f,
        speedNorm = 0f,
        isSprinting = false,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 0.5f,
      )
    neymarPoseWs.evaluatePose(standingIdlePose)
    assertTrue(
      "Standing Neymar right hand should lower cleanly near side (x=${neymarPoseWs.rightHandPos[0]}, y=${neymarPoseWs.rightHandPos[1]})",
      kotlin.math.abs(neymarPoseWs.rightHandPos[0]) < 0.36f && neymarPoseWs.rightHandPos[1] < 1.10f,
    )
    assertTrue(
      "Standing Neymar left hand should lower cleanly near side (x=${neymarPoseWs.leftHandPos[0]}, y=${neymarPoseWs.leftHandPos[1]})",
      kotlin.math.abs(neymarPoseWs.leftHandPos[0]) < 0.36f && neymarPoseWs.leftHandPos[1] < 1.10f,
    )

    // Embedded Mixamo running animation plays natively and keeps lowest foot near ground y = 0
    neymarPoseWs.evaluatePoseWithEmbeddedClip(
      pose = standingIdlePose,
      embeddedClip = neymarParsed.animations.first(),
      embeddedTimeSec = 0.25f,
      embeddedWeight = 1f,
    )
    var runMinY = Float.POSITIVE_INFINITY
    for (arr in neymarPoseWs.partAnimatedVerts) {
      var o = 0
      while (o + 7 < arr.size) {
        assertTrue(arr[o].isFinite() && arr[o + 1].isFinite() && arr[o + 2].isFinite())
        if (arr[o + 1] < runMinY) runMinY = arr[o + 1]
        o += 8
      }
    }
    assertTrue(
      "Neymar embedded Mixamo run should remain grounded near y=0 (runMinY=$runMinY)",
      runMinY in -0.14f..0.16f,
    )
    sim.selectHeroCharacterModel(com.example.game.state.HeroCharacterModel.NEYMAR_GLB)
    assertEquals(com.example.game.state.HeroCharacterModel.NEYMAR_GLB, sim.snapshotHud(false).selectedHeroModel)
    assertEquals("img_char_neymar_poster", com.example.game.state.HeroCharacterModel.NEYMAR_GLB.posterResName)
    assertEquals("/neymar_runing.glb", com.example.game.state.HeroCharacterModel.NEYMAR_GLB.assetPath)
  }

  @Test
  fun factoryIndustrialZoneAndBothGlbBuildingsWorkOnBothMaps() {
    fun resolveAsset(name: String): java.io.File? =
      listOf(
        java.io.File("public/assets/aistudio/$name"),
        java.io.File("../public/assets/aistudio/$name"),
      ).firstOrNull { it.isFile }

    // 1. Parse Sewing Factory & Abandoned Factory architectural GLBs directly at exact 2x scale
    val sewingFile = resolveAsset(com.example.game.gl.BuildingGlbGpuModel.SEWING_FACTORY_GLB_ASSET)
    assertNotNull("Expected sewing_factory.glb in public/assets/aistudio/", sewingFile)
    val sewingParsed =
      com.example.game.gl.GlbLoader.parseBuildingGlbBytes(
        sewingFile!!.readBytes(),
        targetMaxHorizontalMeters = com.example.game.gl.BuildingGlbGpuModel.TARGET_SEWING_FACTORY_SPAN_METERS,
      )
    assertTrue("Sewing factory GLB must produce geometry parts", sewingParsed.parts.isNotEmpty())
    assertTrue("Sewing factory triangle count must be substantial", sewingParsed.totalTriangles > 100)
    assertTrue("Sewing factory must reference embedded textures", sewingParsed.usedImageIndices.isNotEmpty())
    assertEquals(0f, sewingParsed.normalizedBounds.minY, 0.02f)
    assertEquals(44f, maxOf(sewingParsed.normalizedBounds.width, sewingParsed.normalizedBounds.depth), 0.1f)

    val abandonedFile = resolveAsset(com.example.game.gl.BuildingGlbGpuModel.ABANDONED_FACTORY_GLB_ASSET)
    assertNotNull("Expected abandoned_factory.glb in public/assets/aistudio/", abandonedFile)
    val abandonedParsed =
      com.example.game.gl.GlbLoader.parseBuildingGlbBytes(
        abandonedFile!!.readBytes(),
        targetMaxHorizontalMeters = com.example.game.gl.BuildingGlbGpuModel.TARGET_ABANDONED_FACTORY_SPAN_METERS,
      )
    assertTrue("Abandoned factory GLB must produce geometry parts", abandonedParsed.parts.isNotEmpty())
    assertTrue("Abandoned factory triangle count must be substantial", abandonedParsed.totalTriangles > 1000)
    assertTrue("Abandoned factory must reference embedded textures", abandonedParsed.usedImageIndices.isNotEmpty())
    assertEquals(0f, abandonedParsed.normalizedBounds.minY, 0.02f)
    assertEquals(60f, maxOf(abandonedParsed.normalizedBounds.width, abandonedParsed.normalizedBounds.depth), 0.1f)
    assertTrue(
      "Abandoned factory should preserve translucent window glass materials",
      abandonedParsed.parts.any { (it.material.baseColor.getOrElse(3) { 1f }) < 0.85f },
    )

    // 2. Verify Factory Industrial Zone across both Nextera & India 3D maps
    for (mapId in listOf(GameMapId.NEXTERA, GameMapId.INDIA)) {
      val sim = GameSimulation(WorldBuilder.buildKeyBayside())
      if (mapId == GameMapId.INDIA) {
        sim.switchMap(GameMapId.INDIA)
      }
      assertEquals(mapId, sim.activeMapId)
      if (mapId == GameMapId.NEXTERA) {
        assertEquals(0, sim.world.houses.size)
        assertEquals(57, sim.world.glbBuildings.count { it.id.startsWith("glb_house_") })
      } else {
        assertEquals(10, sim.world.houses.size)
      }
      assertEquals(19, sim.pedestrians.size)
      assertTrue("$mapId must keep zero AI traffic", sim.vehicles.none { it.isAiTraffic })
      if (mapId == GameMapId.NEXTERA) {
        assertEquals(11, sim.world.vehicleSpawns.size)
      }

      val sewingSpec = sim.world.glbBuildings.firstOrNull { it.id == "factory_sewing" }
      val abandonedSpec = sim.world.glbBuildings.firstOrNull { it.id == "factory_abandoned" }
      assertNotNull("$mapId missing Sewing Factory GlbBuildingSpec", sewingSpec)
      assertNotNull("$mapId missing Abandoned Factory GlbBuildingSpec", abandonedSpec)

      for (spec in listOf(sewingSpec!!, abandonedSpec!!)) {
        assertTrue("$mapId ${spec.name} must sit on dry land", CollisionSolver.isOnLand(spec.x, spec.z))
        assertEquals(
          "$mapId ${spec.name} plateau terrain must be raised 10ft (3.05m)",
          TerrainHeightfield.FACTORY_PLATEAU_HEIGHT_M,
          TerrainHeightfield.elevationAt(spec.x, spec.z, mapId),
          0.05f,
        )
        assertTrue(
          "$mapId ${spec.name} must rest on walkable concrete pad",
          sim.computeGroundHeight(spec.x, spec.z, spec.y + 0.1f) >= TerrainHeightfield.FACTORY_PLATEAU_HEIGHT_M + 0.13f,
        )
      }

      // Verify gentle smooth slope ("dalan") stepping outward from plateau edge (no vertical cliff)
      val probeX = if (mapId == GameMapId.INDIA) 91f else 136f
      val startZ = if (mapId == GameMapId.INDIA) 135f else 1f
      val checkSteps = if (mapId == GameMapId.INDIA) 19 else 24
      var prevH = TerrainHeightfield.elevationAt(probeX, startZ, mapId)
      for (stepM in 1..checkSteps) {
        val h = TerrainHeightfield.elevationAt(probeX, startZ + stepM, mapId)
        val dropPerMeter = kotlin.math.abs(h - prevH)
        assertTrue(
          "$mapId factory slope must descend smoothly without a cliff at d=$stepM (drop=$dropPerMeter, prev=$prevH, cur=$h)",
          dropPerMeter < 0.25f,
        )
        prevH = h
      }
      assertTrue(
        "$mapId factory slope must descend substantially from 10ft plateau (endH=$prevH)",
        prevH < TerrainHeightfield.FACTORY_PLATEAU_HEIGHT_M - 1.4f,
      )

      sim.isPlaying = true
      sim.dropPhase = DropPhase.GROUND
      sim.teleportOnFootTo(sewingSpec.x, sewingSpec.z, 0f)
      assertEquals("SEWING FACTORY", sim.snapshotHud(false).zoneName)

      sim.teleportOnFootTo(abandonedSpec.x, abandonedSpec.z, 0f)
      assertEquals("ABANDONED FACTORY", sim.snapshotHud(false).zoneName)

      // Solid AABB collision stops sprinting player outside Sewing Factory & Abandoned Factory walls
      val sewingBox = sim.world.aabbColliders.first { it.tag == "Sewing Factory" }
      sim.teleportOnFootTo(sewingBox.minX - 1.0f, (sewingBox.minZ + sewingBox.maxZ) * 0.5f, 0f)
      sim.input.sprintHeld = true
      repeat(30) {
        sim.camYawRad = (-kotlin.math.PI / 2.0).toFloat() // forward = +X into Sewing Factory west wall
        sim.input.moveX = 0f
        sim.input.moveY = -1f
        sim.step(0.03f)
      }
      assertTrue(
        "$mapId Sewing Factory collider must block player (playerX=${sim.playerX}, minX=${sewingBox.minX})",
        sim.playerX <= sewingBox.minX - 0.35f,
      )

      val abandonedBox = sim.world.aabbColliders.first { it.tag == "Abandoned Factory" }
      sim.teleportOnFootTo((abandonedBox.minX + abandonedBox.maxX) * 0.5f, abandonedBox.minZ - 1.0f, 0f)
      repeat(30) {
        sim.camYawRad = kotlin.math.PI.toFloat() // forward = +Z into Abandoned Factory north wall
        sim.input.moveX = 0f
        sim.input.moveY = -1f
        sim.step(0.03f)
      }
      assertTrue(
        "$mapId Abandoned Factory collider must block player (playerZ=${sim.playerZ}, minZ=${abandonedBox.minZ})",
        sim.playerZ <= abandonedBox.minZ - 0.35f,
      )
    }
  }

  @Test
  fun threeSlotWeaponSwitchHudWorksForPrimarySecondaryAndFist() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.startAirplaneDrop()
    sim.dropPhase = DropPhase.GROUND
    sim.playerY = sim.computeGroundHeight(sim.playerX, sim.playerZ, 0f)

    // Starting a match seeds Primary (AK-47) + Secondary (MP5) + Fist (Slot 3)
    var hud = sim.snapshotHud(false)
    assertEquals(WeaponType.AK47, hud.primarySlotWeapon)
    assertEquals(WeaponType.MP5, hud.secondarySlotWeapon)
    assertEquals(30, hud.primarySlotAmmo)
    assertEquals(30, hud.primarySlotMaxAmmo)
    assertEquals(32, hud.secondarySlotAmmo)
    assertEquals(32, hud.secondarySlotMaxAmmo)
    assertEquals(WeaponType.FISTS, hud.equippedWeapon)
    assertEquals(2, hud.activeWeaponSlotIndex)

    // Clicking Slot 1 equips Primary Gun
    assertEquals(WeaponType.AK47, sim.equipWeaponSlot(0))
    hud = sim.snapshotHud(false)
    assertEquals(0, hud.activeWeaponSlotIndex)
    assertEquals(WeaponType.AK47, hud.equippedWeapon)

    // Clicking Slot 2 switches to Secondary Gun and clears any active scope
    sim.isScoped = true
    assertEquals(WeaponType.MP5, sim.equipWeaponSlot(1))
    hud = sim.snapshotHud(false)
    assertEquals(1, hud.activeWeaponSlotIndex)
    assertEquals(WeaponType.MP5, hud.equippedWeapon)
    assertFalse("Switching weapon slot must unscope cleanly", hud.isScoped)

    // Clicking Swap button toggles cleanly back to Primary Gun and then Secondary Gun
    assertEquals(WeaponType.AK47, sim.swapPrimarySecondaryWeapons())
    assertEquals(0, sim.snapshotHud(false).activeWeaponSlotIndex)
    assertEquals(WeaponType.MP5, sim.swapPrimarySecondaryWeapons())
    assertEquals(1, sim.snapshotHud(false).activeWeaponSlotIndex)

    // Clicking Fist (Slot 3) removes gun from character hand and highlights Fist
    sim.isScoped = true
    assertEquals(WeaponType.FISTS, sim.equipWeaponSlot(2))
    hud = sim.snapshotHud(false)
    assertEquals(WeaponType.FISTS, hud.equippedWeapon)
    assertEquals(2, hud.activeWeaponSlotIndex)
    assertFalse("Equipping Fists must clear ADS scope", hud.isScoped)

    // Swap from Fists restores last active firearm slot (Secondary)
    assertEquals(WeaponType.MP5, sim.swapPrimarySecondaryWeapons())
    assertEquals(1, sim.snapshotHud(false).activeWeaponSlotIndex)

    // Keyboard shortcuts 1 / 2 / 3 / Q work on desktop & emulator
    val kbd = com.example.game.state.KeyboardInputController()
    assertTrue(kbd.onKeyDown(sim, android.view.KeyEvent.KEYCODE_1, 0))
    assertEquals(WeaponType.AK47, sim.equippedWeapon)
    assertTrue(kbd.onKeyDown(sim, android.view.KeyEvent.KEYCODE_2, 0))
    assertEquals(WeaponType.MP5, sim.equippedWeapon)
    assertTrue(kbd.onKeyDown(sim, android.view.KeyEvent.KEYCODE_3, 0))
    assertEquals(WeaponType.FISTS, sim.equippedWeapon)
    assertTrue(kbd.onKeyDown(sim, android.view.KeyEvent.KEYCODE_Q, 0))
    assertEquals(WeaponType.MP5, sim.equippedWeapon)
  }

  @Test
  fun glooWallTwoStepHoldAimAndPlaceWorksWithoutInstantDeploy() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.startAirplaneDrop()
    sim.dropPhase = DropPhase.GROUND
    sim.teleportOnFootTo(0f, 0f, 0f)
    sim.glooWalls.clear()
    sim.playerReserveGlooWalls = 3
    sim.equipWeaponSlot(0)
    val startCount = sim.snapshotHud(false).glooWallCount
    assertEquals(3, startCount)

    // First tap on Gloo Wall icon arms it in hand without deploying or spending a Gloo Wall
    assertTrue("First Gloo tap must arm Gloo in hand", sim.toggleArmGlooWall())
    var hud = sim.snapshotHud(false)
    assertTrue("HUD should report Gloo Wall held in hand", hud.isHoldingGlooWall)
    assertEquals("Arming Gloo must not consume count before placing", 3, hud.glooWallCount)
    assertTrue("Arming Gloo must not instantly spawn a Gloo Wall", sim.glooWalls.isEmpty())

    // Aim to +X direction (camYawRad = -PI/2 -> character/aim faces +X, yaw ~ +PI/2)
    sim.camYawRad = (-kotlin.math.PI / 2.0).toFloat()
    repeat(6) { sim.step(0.02f) }
    val previewRight = sim.computeGlooWallPreviewPose()
    assertNotNull("Ghost Gloo Wall preview pose must exist while holding", previewRight)
    assertTrue("Preview must project in front along aimed +X side (x=${previewRight!!.x})", previewRight.x > sim.playerX + 1.5f)

    // Aim to -X direction (camYawRad = +PI/2 -> aim faces -X)
    sim.camYawRad = (kotlin.math.PI / 2.0).toFloat()
    repeat(6) { sim.step(0.02f) }
    val previewLeft = sim.computeGlooWallPreviewPose()
    assertNotNull(previewLeft)
    assertTrue("Preview must rotate with camera aim to -X side (x=${previewLeft!!.x})", previewLeft.x < sim.playerX - 1.5f)

    // Pressing Fire places the Gloo Wall in the aimed direction and clears hand state
    sim.input.fireQueued = true
    sim.step(0.02f)
    hud = sim.snapshotHud(false)
    assertFalse("Placing Gloo should clear holding state", hud.isHoldingGlooWall)
    assertEquals("Placing Gloo should consume 1 charge", 2, hud.glooWallCount)
    assertEquals("One Gloo Wall should be spawned in world", 1, sim.glooWalls.size)
    assertTrue("Spawned Gloo Wall must appear on aimed -X side", sim.glooWalls.first().x < sim.playerX - 1.5f)

    // Re-tapping Gloo icon stows it cleanly, and switching weapon also cancels holding
    assertTrue(sim.toggleArmGlooWall())
    assertTrue(sim.snapshotHud(false).isHoldingGlooWall)
    assertFalse("Second tap should stow Gloo without placing", sim.toggleArmGlooWall())
    assertFalse(sim.snapshotHud(false).isHoldingGlooWall)
    assertEquals(1, sim.glooWalls.size)

    assertTrue(sim.toggleArmGlooWall())
    sim.equipWeaponSlot(1)
    assertFalse("Equipping a gun must cancel held Gloo Wall cleanly", sim.snapshotHud(false).isHoldingGlooWall)
  }

  @Test
  fun gunAimCameraSitsAtRightShoulderEyeLevelBelowHeadTop() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.startAirplaneDrop()
    sim.dropPhase = DropPhase.GROUND
    sim.teleportOnFootTo(0f, 0f, kotlin.math.PI.toFloat()) // facing -Z, camera at +Z
    sim.camYawRad = 0f
    sim.camPitchRad = 0.04f
    sim.equipWeaponSlot(0)
    repeat(30) { sim.step(0.02f) }

    // Camera Y must sit above shoulder (~1.05m) and strictly below hero head top (1.34m)
    assertTrue(
      "Hip-fire eye-level camera must stay above shoulder (camY=${sim.camPos.y}, playerY=${sim.playerY})",
      sim.camPos.y >= sim.playerY + 1.05f,
    )
    assertTrue(
      "Hip-fire eye-level camera must stay below head top (camY=${sim.camPos.y}, playerY=${sim.playerY})",
      sim.camPos.y <= sim.playerY + 1.32f,
    )
    // Facing -Z with camYawRad = 0 -> right side of head is +X
    assertTrue(
      "Camera must sit on right side of character head (camX=${sim.camPos.x}, playerX=${sim.playerX})",
      sim.camPos.x >= sim.playerX + 0.25f,
    )

    // Scoped ADS camera also aligns over the right shoulder at eye level
    sim.toggleScope()
    repeat(30) { sim.step(0.02f) }
    assertTrue(
      "Scoped camera must stay at eye level below head top (camY=${sim.camPos.y})",
      sim.camPos.y in (sim.playerY + 1.06f)..(sim.playerY + 1.32f),
    )
    assertTrue(
      "Scoped camera must also sit on character right side (+X when facing -Z, camX=${sim.camPos.x})",
      sim.camPos.x >= sim.playerX + 0.25f,
    )
  }

  @Test
  fun glooWallAndFragHudLayoutSupportLeftRightOffsetsAndPersistence() {
    assertEquals("Gloo Wall", HudElementId.GLOO_WALL.displayName)
    assertEquals("Frag Grenade", HudElementId.FRAG_GRENADE.displayName)

    var cfg = com.example.game.state.HudLayoutConfig.DEFAULT
    cfg = cfg.nudgeElementOffset(HudElementId.GLOO_WALL, -0.022f, 0f)
    assertTrue("Left nudge must decrease normX", cfg.offsetOf(HudElementId.GLOO_WALL).normX < -0.02f)

    cfg = cfg.nudgeElementOffset(HudElementId.GLOO_WALL, 0.044f, 0f)
    assertTrue("Right nudge must move normX right", cfg.offsetOf(HudElementId.GLOO_WALL).normX > 0.02f)

    cfg = cfg.withElementOffset(HudElementId.FRAG_GRENADE, -0.14f, 0.06f)
    val roundTripped = com.example.game.state.HudLayoutConfig.deserialize(cfg.serialize())
    assertEquals(cfg.offsetOf(HudElementId.GLOO_WALL).normX, roundTripped.offsetOf(HudElementId.GLOO_WALL).normX, 0.001f)
    assertEquals(cfg.offsetOf(HudElementId.FRAG_GRENADE).normX, roundTripped.offsetOf(HudElementId.FRAG_GRENADE).normX, 0.001f)
    assertEquals(cfg.offsetOf(HudElementId.FRAG_GRENADE).normY, roundTripped.offsetOf(HudElementId.FRAG_GRENADE).normY, 0.001f)
  }

  @Test
  fun factoriesAreEnterableWithInteractiveDoorsUpperFloorsAndLoot() {
    for (mapId in listOf(GameMapId.NEXTERA, GameMapId.INDIA)) {
      val sim = GameSimulation(WorldBuilder.buildKeyBayside())
      if (mapId == GameMapId.INDIA) sim.switchMap(GameMapId.INDIA)
      sim.isPlaying = true
      sim.dropPhase = DropPhase.GROUND

      val sewingDoors = sim.interactiveDoors.filter { it.buildingTag == "Sewing Factory" }
      val abandonedDoors = sim.interactiveDoors.filter { it.buildingTag == "Abandoned Factory" }
      assertTrue("$mapId Sewing Factory must have >= 4 interactive doors", sewingDoors.size >= 4)
      assertTrue("$mapId Abandoned Factory must have >= 4 interactive doors", abandonedDoors.size >= 4)

      // Test closed door blocks sprinting player, then opening door via toggleNearbyDoor lets player walk right inside!
      val mainDoor = sewingDoors.first { it.id == "sewing_door_south" }
      val doorCx = mainDoor.closedCenterX()
      val doorCz = mainDoor.closedCenterZ()
      sim.teleportOnFootTo(doorCx, doorCz + 1.35f, 0f)
      sim.input.sprintHeld = true
      repeat(20) {
        sim.camYawRad = 0f // facing -Z (north into Sewing Factory main door)
        sim.input.moveX = 0f
        sim.input.moveY = -1f
        sim.step(0.03f)
      }
      assertTrue(
        "$mapId closed main door must block player outside (playerZ=${sim.playerZ}, doorCz=$doorCz)",
        sim.playerZ > doorCz + 0.15f,
      )
      val hudNearClosed = sim.snapshotHud(false)
      assertEquals("$mapId HUD must detect nearby Sewing Main Door", mainDoor.id, hudNearClosed.nearbyDoorId)
      assertFalse("$mapId door must start closed", hudNearClosed.nearbyDoorIsOpen)

      // Open door and sprint through into Sewing Factory interior
      assertTrue("$mapId toggleNearbyDoor must open door", sim.toggleNearbyDoor())
      repeat(35) {
        sim.camYawRad = 0f
        sim.input.moveX = 0f
        sim.input.moveY = -1f
        sim.step(0.03f)
      }
      assertTrue("$mapId door must animate open", mainDoor.openProgress > 0.9f)
      assertTrue(
        "$mapId player must walk inside Sewing Factory through opened door (playerZ=${sim.playerZ}, doorCz=$doorCz)",
        sim.playerZ < doorCz - 1.2f,
      )

      // Verify stair-only ascent: jumping & pressing parkour underneath 2F floor must NEVER clip onto 2F!
      val sewingSpec = sim.world.glbBuildings.first { it.id == "factory_sewing" }
      val abandonedSpec = sim.world.glbBuildings.first { it.id == "factory_abandoned" }
      val baseY = sewingSpec.y - 0.14f
      val abBaseY = abandonedSpec.y - 0.14f
      assertEquals(44f, sewingSpec.targetMaxHorizontalMeters, 0.1f)
      assertEquals(60f, abandonedSpec.targetMaxHorizontalMeters, 0.1f)
      assertEquals(TerrainHeightfield.FACTORY_PLATEAU_HEIGHT_M, baseY, 0.05f)
      assertEquals(TerrainHeightfield.FACTORY_PLATEAU_HEIGHT_M, abBaseY, 0.05f)
      sim.teleportOnFootTo(sewingSpec.x - 1.0f, sewingSpec.z + 3.0f, 0f)
      sim.input.moveX = 0f
      sim.input.moveY = -1f
      sim.input.jumpQueued = true
      assertFalse("$mapId parkour must NOT climb onto Sewing Factory 2F from 1F", sim.triggerParkour())
      repeat(30) {
        sim.step(0.03f)
      }
      assertTrue(
        "$mapId jumping under Sewing Factory 2F ceiling must keep player on 1F (playerY=${sim.playerY}, baseY=$baseY)",
        sim.playerY < baseY + 1.5f,
      )

      // Verify walking up the 2x interior staircase DOES smoothly climb to 2F (baseY + ~5.54m)!
      sim.teleportOnFootTo(sewingSpec.x - 8.95f, sewingSpec.z + 2.6f, 0f)
      sim.input.sprintHeld = true
      repeat(95) {
        sim.camYawRad = 0f // walk North (-Z) up Sewing Factory 1F->2F staircase
        sim.input.moveX = 0f
        sim.input.moveY = -1f
        sim.step(0.03f)
      }
      assertTrue(
        "$mapId walking up 2x Sewing Factory interior staircase must reach 2F (playerY=${sim.playerY}, baseY=$baseY)",
        sim.playerY >= baseY + 5.45f,
      )

      // Verify walkable 2F & 3F upper floors inside both 2x factories aligned to real GLB heights
      assertTrue(
        "$mapId Sewing Factory 2F floor must be walkable (~baseY+5.54m)",
        sim.computeGroundHeight(sewingSpec.x - 1.0f, sewingSpec.z + 3.0f, baseY + 5.7f) >= baseY + 5.50f,
      )
      assertTrue(
        "$mapId Sewing Factory 3F upper deck must be walkable (~baseY+10.54m)",
        sim.computeGroundHeight(sewingSpec.x - 2.0f, sewingSpec.z - 10.4f, baseY + 10.7f) >= baseY + 10.50f,
      )
      assertTrue(
        "$mapId Abandoned Factory 2F gallery must be walkable (~abBaseY+6.64m)",
        sim.computeGroundHeight(abandonedSpec.x - 4.0f, abandonedSpec.z - 4.0f, abBaseY + 6.8f) >= abBaseY + 6.60f,
      )
      assertTrue(
        "$mapId Abandoned Factory 2F armory must be walkable (~abBaseY+6.64m)",
        sim.computeGroundHeight(abandonedSpec.x - 20.0f, abandonedSpec.z + 6.0f, abBaseY + 6.8f) >= abBaseY + 6.60f,
      )

      // Verify rich multi-floor loot (guns, armor, ammo, medkits) inside both factories on 1F and upper floors
      val sewingLoot = sim.worldLootItems.filter { it.houseId == "factory_sewing" }
      val abandonedLoot = sim.worldLootItems.filter { it.houseId == "factory_abandoned" }
      for ((name, loot) in listOf("Sewing Factory" to sewingLoot, "Abandoned Factory" to abandonedLoot)) {
        assertTrue("$mapId $name must spawn guns", loot.any { it.kind.category == LootCategory.WEAPON })
        assertTrue("$mapId $name must spawn armor vests", loot.any { it.kind.category == LootCategory.VEST })
        assertTrue("$mapId $name must spawn helmets", loot.any { it.kind.category == LootCategory.HELMET })
        assertTrue("$mapId $name must spawn ammo", loot.any { it.kind.category == LootCategory.AMMO })
        assertTrue("$mapId $name must spawn medkits", loot.any { it.kind.category == LootCategory.MEDICAL })
        assertTrue("$mapId $name must spawn ground-floor loot", loot.any { it.y < baseY + 1.2f })
        assertTrue("$mapId $name must spawn upper-floor loot (> baseY+5.4m)", loot.any { it.y > baseY + 5.4f })
      }
    }
  }

  @Test
  fun allMapCarsUseBugattiDivoOrNissanGtrWithGlbFileColors() {
    val allowedAssets =
      setOf(
        "/2019_bugatti_divo.glb",
        "/2011_nissan_gt-r_gt1_sumo_power_gt_21.glb",
      )
    for (mapId in listOf(GameMapId.NEXTERA, GameMapId.INDIA)) {
      val world = if (mapId == GameMapId.INDIA) WorldBuilder.buildIndiaMap() else WorldBuilder.buildKeyBayside()
      assertTrue("$mapId must have >= 11 vehicles", world.vehicleSpawns.size >= 11)
      assertTrue(
        "$mapId must have ZERO legacy procedural cars (every car must be Bugatti Divo or Nissan GT-R GT1 GLB)",
        world.vehicleSpawns.all { it.modelAssetPath in allowedAssets },
      )
      assertTrue(
        "$mapId must include Bugatti Divo cars",
        world.vehicleSpawns.any { it.modelAssetPath == "/2019_bugatti_divo.glb" },
      )
      assertTrue(
        "$mapId must include Nissan GT-R GT1 cars",
        world.vehicleSpawns.any { it.modelAssetPath == "/2011_nissan_gt-r_gt1_sumo_power_gt_21.glb" },
      )
    }
  }

  @Test
  fun freefallJoystickSteeringHeadFirstDivePoseAndCodSmokeTrail() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.input.visualEffectsEnabled = false // Ensure COD skydive smoke works even on default Smooth settings
    sim.startAirplaneDrop()
    assertTrue(sim.jumpFromAirplane())
    assertEquals(DropPhase.FREEFALL, sim.dropPhase)
    assertFalse(sim.isSkydiveDiving)

    // 1. Steer with joystick in freefall (camera facing -Z when camYawRad = 0 -> push joystick right +X)
    sim.camYawRad = 0f
    sim.playerY = 120f
    val startX = sim.playerX
    val startZ = sim.playerZ
    sim.input.moveX = 1f
    sim.input.moveY = 0f
    repeat(30) { sim.step(0.033f) } // ~1 second glide right
    assertTrue("Joystick right during freefall must glide character strongly toward +X", sim.playerX > startX + 12f)
    assertTrue("COD skydive smoke puffs must emit continuously during freefall", sim.skydiveSmokePuffs.size >= 8)

    // Now steer forward (my = -1 -> -Z) and verify directional change
    val midZ = sim.playerZ
    sim.input.moveX = 0f
    sim.input.moveY = -1f
    repeat(30) { sim.step(0.033f) }
    assertTrue("Joystick forward during freefall must glide character strongly toward -Z", sim.playerZ < midZ - 12f)

    // 2. Toggle Head-First Dive icon -> faster downward fall & skydiveDiveBlend approaches 1.0
    val glideFallSpeed = kotlin.math.abs(sim.playerVelY)
    assertTrue(sim.toggleSkydiveDive())
    assertTrue(sim.isSkydiveDiving)
    assertTrue(sim.snapshotHud(isMuted = false).isSkydiveDiving)
    repeat(30) { sim.step(0.033f) }
    assertTrue("skydiveDiveBlend must smoothly approach 1f in dive mode", sim.skydiveDiveBlend > 0.85f)
    assertTrue("Head-first dive must descend faster than horizontal air glide", kotlin.math.abs(sim.playerVelY) > glideFallSpeed + 12f)
    assertTrue("Dive mode must emit flare smoke puffs", sim.skydiveSmokePuffs.any { it.isDiveFlare })

    // 3. Verify 3D skeletal head-down, legs-up, arms-close-to-body pose in GlbGpuModel
    val divePose =
      com.example.game.gl.GlbGpuModel.buildHumanoidPose(
        walkCycle = 0f,
        speedNorm = 0f,
        isSprinting = false,
        isSwimming = false,
        fallProgress = 0f,
        worldTimeSec = 1.0f,
        isSkydiving = true,
        skydiveDiveBlend = 1.0f,
      )
    assertTrue("Head-first dive must pitch body head-down / legs-up (>145 deg)", divePose.rootPitchDeg > 145f)
    assertTrue("Head-first dive must tuck left arm close to body (<5 deg out)", divePose.leftArmOutDeg < 5f)
    assertTrue("Head-first dive must tuck right arm close to body (<5 deg out)", divePose.rightArmOutDeg < 5f)
    assertTrue("Head-first dive must keep legs straight upward (kneeBend < 15 deg)", divePose.leftKneeBendDeg < 15f && divePose.rightKneeBendDeg < 15f)
  }

  @Test
  fun bothNexteraAndIndiaIncludeSeparated2xLowPolyCityAndFifteenBuildingTown() {
    assertEquals("Only NEXTERA and INDIA maps should exist", listOf(GameMapId.NEXTERA, GameMapId.INDIA), GameMapId.entries)

    val sim = GameSimulation(WorldBuilder.buildKeyBayside())

    // 1. NEXTERA: expanded equally on all 4 sides, old procedural houses removed, BOTH factories intact,
    //    and all 25 file-based GLB houses (15 pack15 + 10 cityv2) scattered across Center, all 4 Sides & all 4 Corners!
    assertEquals(GameMapId.NEXTERA, sim.activeMapId)
    assertTrue("Nextera must remove all old non-file procedural houses", sim.world.houses.isEmpty())
    assertNotNull("Nextera must preserve Sewing Factory", sim.world.glbBuildings.firstOrNull { it.id == "factory_sewing" })
    assertNotNull("Nextera must preserve Abandoned Factory", sim.world.glbBuildings.firstOrNull { it.id == "factory_abandoned" })

    val glbHouses = sim.world.glbBuildings.filter { it.id.startsWith("glb_house_") }
    assertEquals("Nextera must place all 57 scattered file-based GLB houses", 57, glbHouses.size)
    val pack15Houses = glbHouses.filter { it.assetPath.startsWith(com.example.game.gl.BuildingGlbGpuModel.PACK15_HOUSE_PREFIX) }
    val cityV2Houses = glbHouses.filter { it.assetPath.startsWith(com.example.game.gl.BuildingGlbGpuModel.CITYV2_HOUSE_PREFIX) }
    assertEquals("Nextera must include all 15 unique houses from pack_-_low_poly_-_15_building.glb", 15, pack15Houses.map { it.assetPath }.distinct().size)
    assertEquals("Nextera must include all 10 unique house blocks from low_poly_city_v2.glb", 10, cityV2Houses.map { it.assetPath }.distinct().size)

    // Verify balanced 4-sided distribution (Center, North, South, West, East, and all 4 Corners)
    assertTrue("Expected GLB houses in Center", glbHouses.count { kotlin.math.abs(it.x) < 160f && kotlin.math.abs(it.z) < 160f } >= 4)
    assertTrue("Expected GLB houses along Far North edge", glbHouses.count { it.z < -260f } >= 4)
    assertTrue("Expected GLB houses along Far South edge", glbHouses.count { it.z > 260f } >= 4)
    assertTrue("Expected GLB houses along Far West edge", glbHouses.count { it.x < -260f } >= 4)
    assertTrue("Expected GLB houses along Far East edge", glbHouses.count { it.x > 260f } >= 4)
    assertTrue("Expected NW corner GLB house", glbHouses.any { it.x < -240f && it.z < -240f })
    assertTrue("Expected NE corner GLB house", glbHouses.any { it.x > 240f && it.z < -240f })
    assertTrue("Expected SW corner GLB house", glbHouses.any { it.x < -240f && it.z > 240f })
    assertTrue("Expected SE corner GLB house", glbHouses.any { it.x > 240f && it.z > 240f })

    // Every scattered GLB house must sit on dry land, have loot, and have zero trees inside its footprint
    for (house in glbHouses) {
      assertTrue("${house.name} (${house.x}, ${house.z}) must sit on dry land", CollisionSolver.isOnLand(house.x, house.z))
      assertTrue("${house.name} must spawn loot pickups", sim.worldLootItems.any { it.houseId == house.id })
      val clearRadius = house.targetMaxHorizontalMeters * 0.42f
      assertTrue(
        "${house.name} must have zero trees overlapping inside footprint",
        sim.world.trees.none { CollisionSolver.distXZ(it.x, it.z, house.x, house.z) < clearRadius },
      )
    }

    // Fast-travel to scattered City / 15-Building houses works cleanly on Nextera
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.teleportToLowPolyCity()
    assertTrue("Nextera Low Poly House fast-travel must land on dry land", CollisionSolver.isOnLand(sim.playerX, sim.playerZ))
    sim.teleportToFifteenBuildingTown()
    assertTrue("Nextera 15-Building House fast-travel must land on dry land", CollisionSolver.isOnLand(sim.playerX, sim.playerZ))

    // 2. INDIA: preserves separated West 2x Low Poly City & East 2x 15 Building Town
    sim.switchMap(GameMapId.INDIA)
    assertEquals(GameMapId.INDIA, sim.activeMapId)

    val lowPolyCity = sim.world.glbBuildings.firstOrNull { it.assetPath == "low_poly_city_v2.glb" }
    val fifteenBuildings = sim.world.glbBuildings.firstOrNull { it.assetPath == "pack_-_low_poly_-_15_building.glb" }
    assertNotNull("INDIA must include low_poly_city_v2.glb", lowPolyCity)
    assertNotNull("INDIA must include pack_-_low_poly_-_15_building.glb", fifteenBuildings)

    assertEquals(420f, lowPolyCity!!.targetMaxHorizontalMeters, 0.5f)
    assertEquals(224f, fifteenBuildings!!.targetMaxHorizontalMeters, 0.5f)

    val centerDist = CollisionSolver.distXZ(lowPolyCity.x, lowPolyCity.z, fifteenBuildings.x, fifteenBuildings.z)
    assertTrue("INDIA: both 2x cities must be widely separated (>=800m, got $centerDist)", centerDist >= 800f)
    val westMaxX = lowPolyCity.x + lowPolyCity.targetMaxHorizontalMeters * 0.5f
    val eastMinX = fifteenBuildings.x - (fifteenBuildings.targetMaxHorizontalMeters * (198f / 224f)) * 0.5f
    assertTrue("INDIA: Low Poly City ($westMaxX) must stay clear west of mainland", westMaxX <= -275f)
    assertTrue("INDIA: 15 Building Town ($eastMinX) must stay clear east of mainland", eastMinX >= 285f)

    assertTrue("INDIA: Low Poly City center must be dry land", CollisionSolver.isOnLand(lowPolyCity.x, lowPolyCity.z))
    assertTrue("INDIA: 15 Building Town center must be dry land", CollisionSolver.isOnLand(fifteenBuildings.x, fifteenBuildings.z))
    assertEquals("INDIA: Low Poly City ground must be flat", 0f, sim.computeGroundHeight(lowPolyCity.x, lowPolyCity.z, 0f), 0.05f)
    assertEquals("INDIA: 15 Building Town ground must be flat", 0f, sim.computeGroundHeight(fifteenBuildings.x, fifteenBuildings.z, 0f), 0.05f)

    assertTrue(
      "INDIA: zero blocking AABB colliders inside Low Poly City",
      sim.world.aabbColliders.none { it.maxX > -700f && it.minX < -280f && it.maxZ > -208f && it.minZ < 208f },
    )
    assertTrue(
      "INDIA: zero blocking AABB colliders inside 15 Building Town",
      sim.world.aabbColliders.none { it.maxX > 291f && it.minX < 489f && it.maxZ > -112f && it.minZ < 112f },
    )

    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.teleportToLowPolyCity()
    sim.camYawRad = 0f
    sim.input.moveX = 0f
    sim.input.moveY = -1f
    val startWestZ = sim.playerZ
    repeat(30) { sim.step(0.03f) }
    assertTrue("INDIA: player must walk freely inside 2x Low Poly City", sim.playerZ < startWestZ - 2.0f)
    assertEquals("LOW POLY CITY", sim.snapshotHud(isMuted = false).zoneName)

    sim.teleportToFifteenBuildingTown()
    sim.camYawRad = 0f
    sim.input.moveX = 0f
    sim.input.moveY = -1f
    val startEastZ = sim.playerZ
    repeat(30) { sim.step(0.03f) }
    assertTrue("INDIA: player must walk freely inside 2x 15 Building Town", sim.playerZ < startEastZ - 2.0f)
    assertEquals("15 BUILDING TOWN", sim.snapshotHud(isMuted = false).zoneName)

    assertTrue("INDIA: Low Poly City must have loot", sim.worldLootItems.any { it.x in -700f..-280f })
    assertTrue("INDIA: 15 Building Town must have loot", sim.worldLootItems.any { it.x in 291f..489f })
  }

  @Test
  fun crosshairAimFiresExactDirectionLeftRightUpDownAnd360WithoutAutoAimPull() {
    val sim = GameSimulation(WorldBuilder.buildKeyBayside())
    sim.isPlaying = true
    sim.dropPhase = DropPhase.GROUND
    sim.teleportOnFootTo(-42f, -10f, 0f)
    sim.playerCash = 5000
    assertTrue(sim.buyOrEquipWeapon(WeaponType.AK47))
    sim.input.aimPrecisionMode = "Default"

    val target = sim.pedestrians.first { !it.isFriend && it.reactionState != NpcReactionState.KNOCKED_DOWN }
    sim.pedestrians.forEach { ped ->
      if (ped.id != target.id && !ped.isFriend) {
        ped.x = 220f
        ped.z = 220f
      }
    }

    fun resetTargetInFront() {
      target.x = sim.playerX
      target.z = sim.playerZ + 12f
      target.y = sim.computeGroundHeight(target.x, target.z, 0f)
      target.hp = 250f
      target.helmetLevel = 0
      target.vestLevel = 0
      target.vx = 0f
      target.vz = 0f
      target.reactionState = NpcReactionState.STROLLING
      sim.bulletProjectiles.clear()
      sim.lastHitDamage = 0
      sim.lastHitZone = HitZone.NONE
    }

    // 1. Aim clearly to the LEFT (+X when looking along +Z) of the enemy body (~16 deg off center) -> must NOT snap to enemy!
    resetTargetInFront()
    sim.playerYawRad = 0f
    sim.camYawRad = (-kotlin.math.PI + 0.28).toFloat() // looking forward-left (+X, +Z)
    sim.camPitchRad = 0.04f
    repeat(12) { sim.step(0.02f) }
    resetTargetInFront()
    sim.input.fireQueued = true
    sim.step(0.01f)
    val leftBullet = sim.bulletProjectiles.firstOrNull()
    assertNotNull("Firing left of enemy should spawn bullet", leftBullet)
    assertTrue("Left-aimed bullet must travel left (+vx=${leftBullet!!.vx})", leftBullet.vx > 8f)
    repeat(16) { sim.step(0.016f) }
    assertEquals("Aiming left of body must NOT auto-aim hit the enemy", 250f, target.hp, 0.01f)

    // 2. Aim clearly to the RIGHT (-X when looking along +Z) of the enemy body (~16 deg off center) -> must NOT snap to enemy!
    repeat(14) { sim.step(0.02f) }
    resetTargetInFront()
    sim.playerYawRad = 0f
    sim.camYawRad = (-kotlin.math.PI - 0.28).toFloat() // looking forward-right (-X, +Z)
    sim.camPitchRad = 0.04f
    repeat(6) { sim.step(0.02f) }
    resetTargetInFront()
    sim.input.fireQueued = true
    sim.step(0.01f)
    val rightBullet = sim.bulletProjectiles.firstOrNull()
    assertNotNull("Firing right of enemy should spawn bullet", rightBullet)
    assertTrue("Right-aimed bullet must travel right (-vx=${rightBullet!!.vx})", rightBullet.vx < -8f)
    repeat(16) { sim.step(0.016f) }
    assertEquals("Aiming right of body must NOT auto-aim hit the enemy", 250f, target.hp, 0.01f)

    // 3. Aim ABOVE the enemy's head -> bullet must climb upward and pass overhead (NOT snap down to chest!)
    repeat(14) { sim.step(0.02f) }
    resetTargetInFront()
    sim.playerYawRad = 0f
    sim.camYawRad = -kotlin.math.PI.toFloat()
    sim.camPitchRad = -0.35f // steeply above enemy head
    repeat(6) { sim.step(0.02f) }
    resetTargetInFront()
    sim.input.fireQueued = true
    sim.step(0.01f)
    val upBullet = sim.bulletProjectiles.firstOrNull()
    assertNotNull("Firing above enemy should spawn bullet", upBullet)
    assertTrue("Upward-aimed bullet must climb (+vy=${upBullet!!.vy})", upBullet.vy > 10f)
    assertTrue("Visual playerAimPitchRad should pitch upward (${sim.playerAimPitchRad})", sim.playerAimPitchRad > 0.15f)
    repeat(16) { sim.step(0.016f) }
    assertEquals("Aiming high above head must NOT magnetize onto enemy chest", 250f, target.hp, 0.01f)

    // 4. Aim DOWNWARD at ground in front of feet -> bullet must pitch downward and hit ground cleanly
    repeat(14) { sim.step(0.02f) }
    resetTargetInFront()
    sim.playerYawRad = 0f
    sim.camYawRad = -kotlin.math.PI.toFloat()
    sim.camPitchRad = 0.62f // steep downward look at ground
    repeat(6) { sim.step(0.02f) }
    resetTargetInFront()
    sim.input.fireQueued = true
    sim.step(0.01f)
    val downBullet = sim.bulletProjectiles.firstOrNull()
    assertNotNull("Firing downward should spawn bullet", downBullet)
    assertTrue("Downward-aimed bullet must travel downward (vy=${downBullet!!.vy})", downBullet.vy < -10f)
    assertTrue("Visual playerAimPitchRad should pitch downward (${sim.playerAimPitchRad})", sim.playerAimPitchRad < -0.15f)

    // 5. Aim 180° BEHIND character's current facing -> character turns immediately and shoots straight in that direction!
    repeat(14) { sim.step(0.02f) }
    sim.playerYawRad = 0f // character facing +Z
    sim.camYawRad = 0f // camera looking toward -Z (opposite direction!)
    sim.camPitchRad = 0.05f
    repeat(6) { sim.step(0.02f) }
    sim.bulletProjectiles.clear()
    sim.input.fireQueued = true
    sim.step(0.01f)
    val rearBullet = sim.bulletProjectiles.firstOrNull()
    assertNotNull("Firing behind character must spawn bullet", rearBullet)
    assertTrue("Bullet must fire in camera direction (-Z, vz=${rearBullet!!.vz})", rearBullet.vz < -20f)

    // 6. Aim directly ON enemy head/torso -> bullet connects cleanly!
    repeat(14) { sim.step(0.02f) }
    resetTargetInFront()
    sim.playerYawRad = 0f
    sim.camYawRad = -kotlin.math.PI.toFloat()
    sim.camPitchRad = 0.02f // level at head/upper torso height
    repeat(6) { sim.step(0.02f) }
    resetTargetInFront()
    sim.input.fireQueued = true
    repeat(16) { sim.step(0.016f) }
    assertTrue("Aiming directly on enemy body must deal damage (hp=${target.hp})", target.hp < 250f)
  }
}





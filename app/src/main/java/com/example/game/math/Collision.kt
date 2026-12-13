package com.example.game.math

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class AabbCollider(
  val minX: Float,
  val minZ: Float,
  val maxX: Float,
  val maxZ: Float,
  val minY: Float = 0f,
  val maxY: Float = 6f,
  val tag: String = "",
)

/** Axis-aligned 3D Box3 alias matching standard 3D bounding box semantics. */
typealias Box3 = AabbCollider

/** Yaw-rotated 3D bounding box for angled buildings, walls, ruins, and containers. */
data class OrientedBoxCollider(
  val cx: Float,
  val cz: Float,
  val halfX: Float,
  val halfZ: Float,
  val yawDeg: Float,
  val minY: Float = 0f,
  val maxY: Float = 6f,
  val tag: String = "",
)

data class CircleCollider(
  val x: Float,
  val z: Float,
  val radius: Float,
  val tag: String = "",
  val minY: Float = -100f,
  val maxY: Float = 100f,
)

object CollisionSolver {
  fun box3FromCenterSize(
    cx: Float,
    cy: Float,
    cz: Float,
    sx: Float,
    sy: Float,
    sz: Float,
    tag: String = "",
  ): AabbCollider =
    AabbCollider(
      minX = cx - sx * 0.5f,
      minZ = cz - sz * 0.5f,
      maxX = cx + sx * 0.5f,
      maxZ = cz + sz * 0.5f,
      minY = cy - sy * 0.5f,
      maxY = cy + sy * 0.5f,
      tag = tag,
    )

  fun resolveCircleVsAabb(
    cx: Float,
    cz: Float,
    radius: Float,
    box: AabbCollider,
  ): Pair<Float, Float>? {
    val closestX = max(box.minX, min(cx, box.maxX))
    val closestZ = max(box.minZ, min(cz, box.maxZ))
    val dx = cx - closestX
    val dz = cz - closestZ
    val distSq = dx * dx + dz * dz
    if (distSq >= radius * radius) return null

    if (distSq > 1e-6f) {
      val dist = sqrt(distSq)
      val push = radius - dist
      return Pair((dx / dist) * push, (dz / dist) * push)
    }

    val leftPen = cx - box.minX
    val rightPen = box.maxX - cx
    val topPen = cz - box.minZ
    val bottomPen = box.maxZ - cz
    val minPen = min(min(leftPen, rightPen), min(topPen, bottomPen))
    return when (minPen) {
      leftPen -> Pair(-(leftPen + radius), 0f)
      rightPen -> Pair(rightPen + radius, 0f)
      topPen -> Pair(0f, -(topPen + radius))
      else -> Pair(0f, bottomPen + radius)
    }
  }

  fun resolveCircleVsOrientedBox(
    cx: Float,
    cz: Float,
    radius: Float,
    box: OrientedBoxCollider,
  ): Pair<Float, Float>? {
    val yawRad = box.yawDeg * (PI.toFloat() / 180f)
    val cosY = cos(yawRad)
    val sinY = sin(yawRad)
    // Transform world offset into local box coordinates (+yaw rotates local X/Z by OpenGL Y-rotation: x' = x*cos + z*sin, z' = -x*sin + z*cos)
    val relX = cx - box.cx
    val relZ = cz - box.cz
    val localX = relX * cosY - relZ * sinY
    val localZ = relX * sinY + relZ * cosY

    val clampedX = max(-box.halfX, min(localX, box.halfX))
    val clampedZ = max(-box.halfZ, min(localZ, box.halfZ))
    val dx = localX - clampedX
    val dz = localZ - clampedZ
    val distSq = dx * dx + dz * dz
    if (distSq >= radius * radius) return null

    val localPushX: Float
    val localPushZ: Float
    if (distSq > 1e-6f) {
      val dist = sqrt(distSq)
      val push = radius - dist
      localPushX = (dx / dist) * push
      localPushZ = (dz / dist) * push
    } else {
      val leftPen = localX + box.halfX
      val rightPen = box.halfX - localX
      val topPen = localZ + box.halfZ
      val bottomPen = box.halfZ - localZ
      val minPen = min(min(leftPen, rightPen), min(topPen, bottomPen))
      when (minPen) {
        leftPen -> {
          localPushX = -(leftPen + radius)
          localPushZ = 0f
        }
        rightPen -> {
          localPushX = rightPen + radius
          localPushZ = 0f
        }
        topPen -> {
          localPushX = 0f
          localPushZ = -(topPen + radius)
        }
        else -> {
          localPushX = 0f
          localPushZ = bottomPen + radius
        }
      }
    }

    // Transform local push vector back to world XZ
    val worldPushX = localPushX * cosY + localPushZ * sinY
    val worldPushZ = -localPushX * sinY + localPushZ * cosY
    return Pair(worldPushX, worldPushZ)
  }

  fun intersectRayOrientedBoxXZ(
    ox: Float,
    oz: Float,
    dx: Float,
    dz: Float,
    box: OrientedBoxCollider,
  ): Float? {
    val yawRad = box.yawDeg * (PI.toFloat() / 180f)
    val cosY = cos(yawRad)
    val sinY = sin(yawRad)
    val relX = ox - box.cx
    val relZ = oz - box.cz
    val lox = relX * cosY - relZ * sinY
    val loz = relX * sinY + relZ * cosY
    val ldx = dx * cosY - dz * sinY
    val ldz = dx * sinY + dz * cosY

    var tMin = 0f
    var tMax = Float.MAX_VALUE
    if (abs(ldx) < 1e-6f) {
      if (lox < -box.halfX || lox > box.halfX) return null
    } else {
      val inv = 1f / ldx
      var t1 = (-box.halfX - lox) * inv
      var t2 = (box.halfX - lox) * inv
      if (t1 > t2) {
        val tmp = t1
        t1 = t2
        t2 = tmp
      }
      tMin = max(tMin, t1)
      tMax = min(tMax, t2)
      if (tMin > tMax) return null
    }
    if (abs(ldz) < 1e-6f) {
      if (loz < -box.halfZ || loz > box.halfZ) return null
    } else {
      val inv = 1f / ldz
      var t1 = (-box.halfZ - loz) * inv
      var t2 = (box.halfZ - loz) * inv
      if (t1 > t2) {
        val tmp = t1
        t1 = t2
        t2 = tmp
      }
      tMin = max(tMin, t1)
      tMax = min(tMax, t2)
      if (tMin > tMax) return null
    }
    return tMin
  }

  fun resolveCircleVsCircle(
    x1: Float,
    z1: Float,
    r1: Float,
    x2: Float,
    z2: Float,
    r2: Float,
  ): Pair<Float, Float>? {
    val dx = x1 - x2
    val dz = z1 - z2
    val minDist = r1 + r2
    val distSq = dx * dx + dz * dz
    if (distSq >= minDist * minDist) return null
    val dist = sqrt(max(1e-6f, distSq))
    val push = minDist - dist
    return if (dist > 1e-4f) {
      Pair((dx / dist) * push, (dz / dist) * push)
    } else {
      Pair(minDist, 0f)
    }
  }

  fun resolveAll(
    x: Float,
    z: Float,
    radius: Float,
    aabbs: List<AabbCollider>,
    circles: List<CircleCollider>,
    entityMinY: Float = 0f,
    entityMaxY: Float = 1.8f,
    orientedBoxes: List<OrientedBoxCollider> = emptyList(),
    iterations: Int = 2,
  ): Triple<Float, Float, Boolean> {
    var rx = x
    var rz = z
    var hit = false
    repeat(iterations) {
      for (box in aabbs) {
        if (box.maxY <= entityMinY + 0.38f || box.minY >= entityMaxY) continue
        val push = resolveCircleVsAabb(rx, rz, radius, box)
        if (push != null) {
          rx += push.first
          rz += push.second
          hit = true
        }
      }
      for (obox in orientedBoxes) {
        if (obox.maxY <= entityMinY + 0.38f || obox.minY >= entityMaxY) continue
        val push = resolveCircleVsOrientedBox(rx, rz, radius, obox)
        if (push != null) {
          rx += push.first
          rz += push.second
          hit = true
        }
      }
      for (c in circles) {
        if (c.maxY <= entityMinY + 0.38f || c.minY >= entityMaxY) continue
        if (entityMinY >= 3.1f && c.minY < -10f) continue // ground trees & streetlights do not block 2nd floor roaming
        val push = resolveCircleVsCircle(rx, rz, radius, c.x, c.z, c.radius)
        if (push != null) {
          rx += push.first
          rz += push.second
          hit = true
        }
      }
    }
    return Triple(rx, rz, hit)
  }

  /**
   * Sub-stepped swept sliding collision solver along XZ so fast sprints or diagonal movement
   * never tunnel through thin walls and slide smoothly along wall tangents.
   */
  fun moveAndSlideXZ(
    startX: Float,
    startZ: Float,
    targetX: Float,
    targetZ: Float,
    radius: Float,
    aabbs: List<AabbCollider>,
    circles: List<CircleCollider>,
    orientedBoxes: List<OrientedBoxCollider> = emptyList(),
    entityMinY: Float = 0f,
    entityMaxY: Float = 1.98f,
    maxStepDist: Float = 0.14f,
  ): Triple<Float, Float, Boolean> {
    val totalDx = targetX - startX
    val totalDz = targetZ - startZ
    val dist = hypot(totalDx, totalDz)
    if (dist < 1e-5f) {
      return resolveAll(
        targetX,
        targetZ,
        radius,
        aabbs,
        circles,
        entityMinY = entityMinY,
        entityMaxY = entityMaxY,
        orientedBoxes = orientedBoxes,
        iterations = 3,
      )
    }

    val steps = ceil(dist / maxStepDist).toInt().coerceIn(1, 12)
    val stepDx = totalDx / steps
    val stepDz = totalDz / steps
    var rx = startX
    var rz = startZ
    var hitAny = false

    for (s in 0 until steps) {
      val (nx, nz, hit) =
        resolveAll(
          rx + stepDx,
          rz + stepDz,
          radius,
          aabbs,
          circles,
          entityMinY = entityMinY,
          entityMaxY = entityMaxY,
          orientedBoxes = orientedBoxes,
          iterations = 3,
        )
      rx = nx
      rz = nz
      if (hit) hitAny = true
    }
    return Triple(rx, rz, hitAny)
  }

  fun distXZ(x1: Float, z1: Float, x2: Float, z2: Float): Float {
    val dx = x1 - x2
    val dz = z1 - z2
    return sqrt(dx * dx + dz * dz)
  }

  private fun distToSegment(px: Float, pz: Float, x1: Float, z1: Float, x2: Float, z2: Float): Float {
    val dx = x2 - x1
    val dz = z2 - z1
    val lenSq = dx * dx + dz * dz
    if (lenSq < 1e-4f) return sqrt((px - x1) * (px - x1) + (pz - z1) * (pz - z1))
    val t = (((px - x1) * dx + (pz - z1) * dz) / lenSq).coerceIn(0f, 1f)
    val cx = x1 + t * dx
    val cz = z1 + t * dz
    return sqrt((px - cx) * (px - cx) + (pz - cz) * (pz - cz))
  }

  fun isOnBridge(x: Float, z: Float): Boolean {
    val map = com.example.game.world.TerrainHeightfield.activeMap
    if (map == com.example.game.state.GameMapId.CITY_MINI) return false
    if (map == com.example.game.state.GameMapId.INDIA) {
      val onSiliguriBridge = abs(z + 62f) <= 5.2f && x in 76f..122f
      return onSiliguriBridge
    }
    val onTurbineRedBridge = abs(x + 170f) <= 5.4f && z in -38f..46f
    val onIntellectSouthBridge = abs(x + 16f) <= 5.4f && z in -132f..-84f
    val onIntellectSwBridge = distToSegment(x, z, -96f, -92f, -58f, -142f) <= 5.2f
    val onIntellectEastBridge = distToSegment(x, z, 66f, -148f, 24f, -162f) <= 5.2f
    return onTurbineRedBridge || onIntellectSouthBridge || onIntellectSwBridge || onIntellectEastBridge
  }

  fun isOnPierOrDock(x: Float, z: Float): Boolean {
    val map = com.example.game.world.TerrainHeightfield.activeMap
    if (map == com.example.game.state.GameMapId.CITY_MINI) return false
    if (map == com.example.game.state.GameMapId.INDIA) {
      val mumbaiPier = abs(z - 9.8f) <= 3.0f && x in -144.5f..-116f
      val mumbaiDock = x in -145.5f..-139f && z in 1.5f..18f
      return mumbaiPier || mumbaiDock
    }
    val marinaPier = abs(x + 198f) <= 3.0f && z in 62f..92.5f
    val marinaDock = x in -206.5f..-189.5f && z in 87.5f..93.0f
    return marinaPier || marinaDock
  }

  fun isOnLand(x: Float, z: Float): Boolean {
    if (isOnBridge(x, z)) return true
    return com.example.game.world.TerrainHeightfield.signedCoastDistance(x, z) < 1.0f
  }

  fun isInDeepWater(x: Float, z: Float): Boolean {
    if (isOnLand(x, z) || isOnPierOrDock(x, z)) return false
    return true
  }

  fun clampCarToIsland(x: Float, z: Float, margin: Float = 2.0f): Pair<Float, Float> {
    val limit =
      if (com.example.game.world.TerrainHeightfield.activeMap == com.example.game.state.GameMapId.CITY_MINI) 460f
      else 296f
    var cx = x.coerceIn(-limit, limit)
    var cz = z.coerceIn(-limit, limit)
    if (isOnBridge(cx, cz)) return Pair(cx, cz)
    val dCoast = com.example.game.world.TerrainHeightfield.signedCoastDistance(cx, cz)
    if (dCoast <= -margin * 0.4f) return Pair(cx, cz)

    val eps = 0.8f
    repeat(4) {
      val d = com.example.game.world.TerrainHeightfield.signedCoastDistance(cx, cz)
      if (d <= -margin * 0.3f || isOnBridge(cx, cz)) return Pair(cx, cz)
      val gx =
        com.example.game.world.TerrainHeightfield.signedCoastDistance(cx + eps, cz) -
          com.example.game.world.TerrainHeightfield.signedCoastDistance(cx - eps, cz)
      val gz =
        com.example.game.world.TerrainHeightfield.signedCoastDistance(cx, cz + eps) -
          com.example.game.world.TerrainHeightfield.signedCoastDistance(cx, cz - eps)
      val gLen = sqrt(gx * gx + gz * gz).coerceAtLeast(1e-4f)
      val step = (d + margin * 0.5f).coerceIn(0.4f, 6.0f)
      cx -= (gx / gLen) * step
      cz -= (gz / gLen) * step
    }
    return Pair(cx, cz)
  }

  fun clampSwimmerToWorld(x: Float, z: Float): Pair<Float, Float> {
    val limit =
      if (com.example.game.world.TerrainHeightfield.activeMap == com.example.game.state.GameMapId.CITY_MINI) 520f
      else 340f
    return Pair(x.coerceIn(-limit, limit), z.coerceIn(-limit, limit))
  }

  fun resolveBoatWaterBounds(x: Float, z: Float): Triple<Float, Float, Boolean> {
    val limit =
      if (com.example.game.world.TerrainHeightfield.activeMap == com.example.game.state.GameMapId.CITY_MINI) 520f
      else 344f
    var bx = x.coerceIn(-limit, limit)
    var bz = z.coerceIn(-limit, limit)
    var hit = (bx != x || bz != z)

    val pierBoxes =
      when (com.example.game.world.TerrainHeightfield.activeMap) {
        com.example.game.state.GameMapId.CITY_MINI -> emptyList()
        com.example.game.state.GameMapId.INDIA ->
          listOf(
            AabbCollider(-144.8f, 6.8f, -116f, 12.8f, tag = "Mumbai Marina Pier"),
            AabbCollider(-145.6f, 1.5f, -139f, 18.0f, tag = "Mumbai Marina Dock"),
          )
        com.example.game.state.GameMapId.NEXTERA ->
          listOf(
            AabbCollider(-201f, 62f, -195f, 92.8f, tag = "Nextera Marina Pier"),
            AabbCollider(-206.8f, 87.2f, -189.2f, 93.2f, tag = "Nextera Marina Dock"),
          )
      }
    for (box in pierBoxes) {
      resolveCircleVsAabb(bx, bz, 1.9f, box)?.let { push ->
        bx += push.first
        bz += push.second
        hit = true
      }
    }

    val eps = 0.9f
    repeat(3) {
      val dCoast = com.example.game.world.TerrainHeightfield.signedCoastDistance(bx, bz)
      if (dCoast < 2.2f) {
        val gx =
          com.example.game.world.TerrainHeightfield.signedCoastDistance(bx + eps, bz) -
            com.example.game.world.TerrainHeightfield.signedCoastDistance(bx - eps, bz)
        val gz =
          com.example.game.world.TerrainHeightfield.signedCoastDistance(bx, bz + eps) -
            com.example.game.world.TerrainHeightfield.signedCoastDistance(bx, bz - eps)
        val gLen = sqrt(gx * gx + gz * gz).coerceAtLeast(1e-4f)
        val push = (2.4f - dCoast).coerceIn(0.4f, 5.5f)
        bx += (gx / gLen) * push
        bz += (gz / gLen) * push
        hit = true
      }
    }

    return Triple(bx, bz, hit)
  }
}

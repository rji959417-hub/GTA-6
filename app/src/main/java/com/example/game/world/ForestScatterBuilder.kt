package com.example.game.world

import com.example.game.math.AabbCollider
import com.example.game.math.CircleCollider
import com.example.game.state.GameMapId
import com.example.game.state.WaterfallSpec
import java.util.Random
import kotlin.math.hypot

/**
 * Generates ~80 randomized forest tree placements using `low_poly_tree.glb`,
 * seated cleanly on terrain height and kept well clear of roads, buildings,
 * water/coastlines, waterfalls, vehicles, and the player spawn.
 */
object ForestScatterBuilder {
  const val TARGET_FOREST_TREE_COUNT = 80
  const val MIN_SCALE = 0.8f
  const val MAX_SCALE = 1.3f

  fun scatterForestTrees(
    mapId: GameMapId,
    houses: List<HouseSpec>,
    glbBuildings: List<GlbBuildingSpec>,
    aabbs: List<AabbCollider>,
    circles: List<CircleCollider>,
    waterfalls: List<WaterfallSpec>,
    vehicleSpawns: List<VehicleSpawnSpec>,
    playerSpawnX: Float,
    playerSpawnZ: Float,
    gunShopCenter: Pair<Float, Float>,
    policeCenter: Pair<Float, Float>,
    marketCenter: Pair<Float, Float>,
    count: Int = TARGET_FOREST_TREE_COUNT,
  ): List<ForestTreeInstance> {
    val roadSegs =
      when (mapId) {
        GameMapId.INDIA -> TerrainHeightfield.indiaRoadSegments
        GameMapId.NEXTERA -> TerrainHeightfield.nexteraRoadSegments
      }
    val minX: Float
    val maxX: Float
    val minZ: Float
    val maxZ: Float
    val seed: Long
    when (mapId) {
      GameMapId.NEXTERA -> {
        minX = -500f
        maxX = 500f
        minZ = -500f
        maxZ = 500f
        seed = 0x4E53_464F_5245_5354L
      }
      GameMapId.INDIA -> {
        minX = -215f
        maxX = 225f
        minZ = -225f
        maxZ = 215f
        seed = 0x494E_4449_4154_5245L
      }
    }

    val rng = Random(seed)
    val result = ArrayList<ForestTreeInstance>(count)
    val normalBuf = FloatArray(3)
    val spanX = maxX - minX
    val spanZ = maxZ - minZ

    fun isClear(x: Float, z: Float, minTreeSpacing: Float): Boolean {
      // 1. Keep away from player spawn & core safe zones
      if (hypot(x - playerSpawnX, z - playerSpawnZ) < 18.0f) return false
      if (hypot(x - gunShopCenter.first, z - gunShopCenter.second) < 14.0f) return false
      if (hypot(x - policeCenter.first, z - policeCenter.second) < 18.0f) return false
      if (hypot(x - marketCenter.first, z - marketCenter.second) < 16.0f) return false

      // 2. Keep away from water & coastline surf
      val coastDist = TerrainHeightfield.signedCoastDistance(x, z, mapId)
      if (coastDist > -5.5f) return false
      val groundY = TerrainHeightfield.elevationAt(x, z, mapId)
      if (groundY < 0.45f) return false
      for (wf in waterfalls) {
        if (hypot(x - wf.x, z - wf.z) < wf.poolRadius + 6.0f) return false
      }

      // 3. Avoid sheer cliffs
      TerrainHeightfield.normalAt(x, z, normalBuf, mapId)
      if (normalBuf[1] < 0.72f) return false

      // 4. Keep away from roads & flat infrastructure pads
      if (TerrainHeightfield.distanceToFlatInfrastructure(x, z, mapId) < 3.5f) return false
      for (seg in roadSegs) {
        val margin = seg.halfWidth + 5.5f
        if (x < seg.minX - margin || x > seg.maxX + margin || z < seg.minZ - margin || z > seg.maxZ + margin) {
          continue
        }
        if (distToSegment(x, z, seg.x1, seg.z1, seg.x2, seg.z2) < margin) return false
      }

      // 5. Keep away from houses, GLB buildings, parked cars & colliders
      for (h in houses) {
        val hx = h.width * 0.5f + 5.5f
        val hz = h.depth * 0.5f + 5.5f
        if (kotlin.math.abs(x - h.centerX) < hx && kotlin.math.abs(z - h.centerZ) < hz) return false
      }
      for (b in glbBuildings) {
        if (b.targetMaxHorizontalMeters > 100f) continue
        val clearR = b.targetMaxHorizontalMeters * 0.62f + 5.0f
        if (hypot(x - b.x, z - b.z) < clearR) return false
      }
      for (aabb in aabbs) {
        val pad = 4.2f
        if (x >= aabb.minX - pad && x <= aabb.maxX + pad && z >= aabb.minZ - pad && z <= aabb.maxZ + pad) {
          return false
        }
      }
      for (c in circles) {
        if (hypot(x - c.x, z - c.z) < c.radius + 4.0f) return false
      }
      for (v in vehicleSpawns) {
        if (hypot(x - v.x, z - v.z) < 7.0f) return false
      }

      // 6. Avoid clustering directly inside another tree trunk
      val minDistSq = minTreeSpacing * minTreeSpacing
      for (existing in result) {
        val dx = x - existing.x
        val dz = z - existing.z
        if (dx * dx + dz * dz < minDistSq) return false
      }
      return true
    }

    val spacingPasses = floatArrayOf(14.0f, 10.5f, 7.5f)
    for (spacing in spacingPasses) {
      var attempts = 0
      while (result.size < count && attempts < 6000) {
        attempts++
        val x = minX + rng.nextFloat() * spanX
        val z = minZ + rng.nextFloat() * spanZ
        if (!isClear(x, z, spacing)) continue
        val y = TerrainHeightfield.elevationAt(x, z, mapId) - 0.08f
        val yawDeg = rng.nextFloat() * 360f
        val scale = MIN_SCALE + rng.nextFloat() * (MAX_SCALE - MIN_SCALE)
        result +=
          ForestTreeInstance(
            x = x,
            y = y,
            z = z,
            yawDeg = yawDeg,
            scale = scale,
          )
      }
      if (result.size >= count) break
    }
    return result
  }

  private fun distToSegment(px: Float, pz: Float, x1: Float, z1: Float, x2: Float, z2: Float): Float {
    val dx = x2 - x1
    val dz = z2 - z1
    val lenSq = dx * dx + dz * dz
    if (lenSq < 1e-4f) return hypot(px - x1, pz - z1)
    val t = (((px - x1) * dx + (pz - z1) * dz) / lenSq).coerceIn(0f, 1f)
    return hypot(px - (x1 + t * dx), pz - (z1 + t * dz))
  }
}

package com.example.game.world

import com.example.game.state.GameMapId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Generates flat single-slab highway segments across level ground (zero extra draw calls),
 * and automatically subdivides + pitches any road segment climbing the raised factory
 * plateau slope ("dalan") so asphalt and lane stripes sit flush on the inclined terrain.
 */
object RoadSlopeBuilder {

  private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val span = edge1 - edge0
    if (abs(span) < 1e-5f) return if (x >= edge1) 1f else 0f
    val t = ((x - edge0) / span).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
  }

  private fun roadTopElevation(x: Float, z: Float, mapId: GameMapId, layerOffY: Float): Float {
    val groundY = TerrainHeightfield.elevationAt(x, z, mapId).coerceAtLeast(0f)
    // Lift slightly above the concrete yard slab (base + 0.14m) when on top of the plateau
    val plateauLift = smoothstep(2.4f, 3.0f, groundY) * 0.072f
    return groundY + 0.095f + layerOffY + plateauLift
  }

  fun appendRoadSegment(
    seg: TerrainHeightfield.RoadSeg,
    segIdx: Int,
    mapId: GameMapId,
    roadColor: FloatArray,
    stripeColor: FloatArray,
    skipRoadBody: Boolean,
    fixedDashCyProvider: ((sz: Float) -> Float?)? = null,
    staticBoxes: MutableList<PropBoxSpec>,
  ) {
    val dx = seg.x2 - seg.x1
    val dz = seg.z2 - seg.z1
    val len = hypot(dx, dz)
    if (len < 0.05f) return
    val yawDeg = (atan2(dx, dz) * 180.0 / PI).toFloat()
    val dirX = dx / len
    val dirZ = dz / len
    val layerOffY = (segIdx % 9) * 0.003f

    // Probe terrain height along the segment to keep flat highways as a single fast box
    val probeSteps = ceil(len / 4.0f).toInt().coerceIn(2, 64)
    var maxGroundY = 0f
    var minGroundY = 0f
    for (i in 0..probeSteps) {
      val t = i.toFloat() / probeSteps
      val h = TerrainHeightfield.elevationAt(seg.x1 + dx * t, seg.z1 + dz * t, mapId).coerceAtLeast(0f)
      if (i == 0) {
        maxGroundY = h
        minGroundY = h
      } else {
        if (h > maxGroundY) maxGroundY = h
        if (h < minGroundY) minGroundY = h
      }
    }
    val needsTerrainDrape = !skipRoadBody && (maxGroundY > 0.14f || (maxGroundY - minGroundY) > 0.08f)

    if (!skipRoadBody) {
      if (!needsTerrainDrape) {
        staticBoxes +=
          PropBoxSpec(
            cx = (seg.x1 + seg.x2) * 0.5f,
            cy = 0.055f + layerOffY,
            cz = (seg.z1 + seg.z2) * 0.5f,
            sx = seg.halfWidth * 2.0f,
            sy = 0.06f,
            sz = len + 2.4f,
            color = roadColor,
            surface = MaterialSurface.ASPHALT,
            yawDeg = yawDeg,
            roughness = 0.74f,
            castShadow = false,
          )
      } else {
        val subCount = ceil(len / 3.0f).toInt().coerceIn(2, 80)
        val slabThick = 0.24f
        for (i in 0 until subCount) {
          val t0 = i.toFloat() / subCount
          val t1 = (i + 1).toFloat() / subCount
          val x0 = seg.x1 + dx * t0
          val z0 = seg.z1 + dz * t0
          val x1 = seg.x1 + dx * t1
          val z1 = seg.z1 + dz * t1
          val top0 = roadTopElevation(x0, z0, mapId, layerOffY)
          val top1 = roadTopElevation(x1, z1, mapId, layerOffY)
          val subLen = len / subCount
          val dy = top1 - top0
          val pitchRad = -atan2(dy, subLen)
          val pitchDeg = (pitchRad * 180.0 / PI).toFloat()
          val slabLen = hypot(subLen, dy) + 0.45f
          val midTopY = (top0 + top1) * 0.5f
          val cy = midTopY - slabThick * 0.5f * cos(pitchRad)
          staticBoxes +=
            PropBoxSpec(
              cx = (x0 + x1) * 0.5f,
              cy = cy,
              cz = (z0 + z1) * 0.5f,
              sx = seg.halfWidth * 2.0f,
              sy = slabThick,
              sz = slabLen,
              color = roadColor,
              surface = MaterialSurface.ASPHALT,
              yawDeg = yawDeg,
              roughness = 0.74f,
              castShadow = false,
              pitchDeg = pitchDeg,
            )
        }
      }
    }

    // Dashed center lane markers aligned to bridge deck, flat road, or sloped terrain
    val dashStep = 7.5f
    var d = 3.5f
    while (d < len - 3.0f) {
      val t = d / len
      val sx = seg.x1 + dx * t
      val sz = seg.z1 + dz * t
      val fixedCy = fixedDashCyProvider?.invoke(sz)
      if (fixedCy != null || !needsTerrainDrape) {
        staticBoxes +=
          PropBoxSpec(
            cx = sx,
            cy = fixedCy ?: (0.103f + layerOffY),
            cz = sz,
            sx = 0.24f,
            sy = 0.016f,
            sz = 2.6f,
            color = stripeColor,
            surface = MaterialSurface.STUCCO,
            yawDeg = yawDeg,
            castShadow = false,
          )
      } else {
        val topB = roadTopElevation(sx - dirX * 1.3f, sz - dirZ * 1.3f, mapId, layerOffY)
        val topF = roadTopElevation(sx + dirX * 1.3f, sz + dirZ * 1.3f, mapId, layerOffY)
        val dy = topF - topB
        val pitchRad = -atan2(dy, 2.6f)
        val pitchDeg = (pitchRad * 180.0 / PI).toFloat()
        staticBoxes +=
          PropBoxSpec(
            cx = sx,
            cy = (topB + topF) * 0.5f + 0.016f,
            cz = sz,
            sx = 0.24f,
            sy = 0.016f,
            sz = hypot(2.6f, dy),
            color = stripeColor,
            surface = MaterialSurface.STUCCO,
            yawDeg = yawDeg,
            castShadow = false,
            pitchDeg = pitchDeg,
          )
      }
      d += dashStep
    }
  }
}

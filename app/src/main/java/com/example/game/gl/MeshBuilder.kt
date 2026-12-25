package com.example.game.gl

import com.example.game.state.GameMapId
import com.example.game.world.TerrainHeightfield
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object MeshBuilder {
  fun createUnitBox(): Mesh {
    val v =
      floatArrayOf(
        // Front (+Z)
        -0.5f, -0.5f, 0.5f, 0f, 0f, 1f, 0f, 0f,
        0.5f, -0.5f, 0.5f, 0f, 0f, 1f, 1f, 0f,
        0.5f, 0.5f, 0.5f, 0f, 0f, 1f, 1f, 1f,
        -0.5f, 0.5f, 0.5f, 0f, 0f, 1f, 0f, 1f,
        // Back (-Z)
        0.5f, -0.5f, -0.5f, 0f, 0f, -1f, 0f, 0f,
        -0.5f, -0.5f, -0.5f, 0f, 0f, -1f, 1f, 0f,
        -0.5f, 0.5f, -0.5f, 0f, 0f, -1f, 1f, 1f,
        0.5f, 0.5f, -0.5f, 0f, 0f, -1f, 0f, 1f,
        // Right (+X)
        0.5f, -0.5f, 0.5f, 1f, 0f, 0f, 0f, 0f,
        0.5f, -0.5f, -0.5f, 1f, 0f, 0f, 1f, 0f,
        0.5f, 0.5f, -0.5f, 1f, 0f, 0f, 1f, 1f,
        0.5f, 0.5f, 0.5f, 1f, 0f, 0f, 0f, 1f,
        // Left (-X)
        -0.5f, -0.5f, -0.5f, -1f, 0f, 0f, 0f, 0f,
        -0.5f, -0.5f, 0.5f, -1f, 0f, 0f, 1f, 0f,
        -0.5f, 0.5f, 0.5f, -1f, 0f, 0f, 1f, 1f,
        -0.5f, 0.5f, -0.5f, -1f, 0f, 0f, 0f, 1f,
        // Top (+Y)
        -0.5f, 0.5f, 0.5f, 0f, 1f, 0f, 0f, 0f,
        0.5f, 0.5f, 0.5f, 0f, 1f, 0f, 1f, 0f,
        0.5f, 0.5f, -0.5f, 0f, 1f, 0f, 1f, 1f,
        -0.5f, 0.5f, -0.5f, 0f, 1f, 0f, 0f, 1f,
        // Bottom (-Y)
        -0.5f, -0.5f, -0.5f, 0f, -1f, 0f, 0f, 0f,
        0.5f, -0.5f, -0.5f, 0f, -1f, 0f, 1f, 0f,
        0.5f, -0.5f, 0.5f, 0f, -1f, 0f, 1f, 1f,
        -0.5f, -0.5f, 0.5f, 0f, -1f, 0f, 0f, 1f,
      )
    val idx =
      shortArrayOf(
        0, 1, 2, 0, 2, 3,
        4, 5, 6, 4, 6, 7,
        8, 9, 10, 8, 10, 11,
        12, 13, 14, 12, 14, 15,
        16, 17, 18, 16, 18, 19,
        20, 21, 22, 20, 22, 23,
      )
    return Mesh(v, idx)
  }

  fun createCylinder(segments: Int = 18, radiusTop: Float = 0.5f, radiusBottom: Float = 0.5f): Mesh {
    val verts = ArrayList<Float>()
    val indices = ArrayList<Short>()

    fun pushVert(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float) {
      verts.add(x)
      verts.add(y)
      verts.add(z)
      verts.add(nx)
      verts.add(ny)
      verts.add(nz)
      verts.add(u)
      verts.add(v)
    }

    val slope = radiusBottom - radiusTop
    // Side ring
    for (i in 0..segments) {
      val a = (i.toFloat() / segments) * (2f * PI.toFloat())
      val ca = cos(a)
      val sa = sin(a)
      val nLen = sqrt(ca * ca + sa * sa + slope * slope).coerceAtLeast(1e-5f)
      val nx = ca / nLen
      val ny = slope / nLen
      val nz = sa / nLen
      pushVert(ca * radiusBottom, -0.5f, sa * radiusBottom, nx, ny, nz, i.toFloat() / segments, 0f)
      pushVert(ca * radiusTop, 0.5f, sa * radiusTop, nx, ny, nz, i.toFloat() / segments, 1f)
    }
    for (i in 0 until segments) {
      val base = (i * 2).toShort()
      indices.add(base)
      indices.add((base + 1).toShort())
      indices.add((base + 2).toShort())
      indices.add((base + 1).toShort())
      indices.add((base + 3).toShort())
      indices.add((base + 2).toShort())
    }

    // Top cap
    val topCenterIdx = (verts.size / 8).toShort()
    pushVert(0f, 0.5f, 0f, 0f, 1f, 0f, 0.5f, 0.5f)
    for (i in 0..segments) {
      val a = (i.toFloat() / segments) * (2f * PI.toFloat())
      val ca = cos(a)
      val sa = sin(a)
      pushVert(ca * radiusTop, 0.5f, sa * radiusTop, 0f, 1f, 0f, 0.5f + ca * 0.5f, 0.5f + sa * 0.5f)
    }
    for (i in 0 until segments) {
      indices.add(topCenterIdx)
      indices.add((topCenterIdx + 1 + i + 1).toShort())
      indices.add((topCenterIdx + 1 + i).toShort())
    }

    // Bottom cap
    val botCenterIdx = (verts.size / 8).toShort()
    pushVert(0f, -0.5f, 0f, 0f, -1f, 0f, 0.5f, 0.5f)
    for (i in 0..segments) {
      val a = (i.toFloat() / segments) * (2f * PI.toFloat())
      val ca = cos(a)
      val sa = sin(a)
      pushVert(
        ca * radiusBottom,
        -0.5f,
        sa * radiusBottom,
        0f,
        -1f,
        0f,
        0.5f + ca * 0.5f,
        0.5f + sa * 0.5f,
      )
    }
    for (i in 0 until segments) {
      indices.add(botCenterIdx)
      indices.add((botCenterIdx + 1 + i).toShort())
      indices.add((botCenterIdx + 1 + i + 1).toShort())
    }

    return Mesh(verts.toFloatArray(), indices.toShortArray())
  }

  fun createSphere(rings: Int = 14, sectors: Int = 22, inverted: Boolean = false): Mesh {
    val verts = ArrayList<Float>()
    val indices = ArrayList<Short>()
    val sign = if (inverted) -1f else 1f

    for (r in 0..rings) {
      val v = r.toFloat() / rings
      val phi = v * PI.toFloat()
      val y = cos(phi)
      val sinPhi = sin(phi)
      for (s in 0..sectors) {
        val u = s.toFloat() / sectors
        val theta = u * 2f * PI.toFloat()
        val x = sinPhi * cos(theta)
        val z = sinPhi * sin(theta)
        verts.add(x * 0.5f)
        verts.add(y * 0.5f)
        verts.add(z * 0.5f)
        verts.add(x * sign)
        verts.add(y * sign)
        verts.add(z * sign)
        verts.add(u)
        verts.add(v)
      }
    }

    val stride = sectors + 1
    for (r in 0 until rings) {
      for (s in 0 until sectors) {
        val i0 = (r * stride + s).toShort()
        val i1 = (i0 + 1).toShort()
        val i2 = ((r + 1) * stride + s).toShort()
        val i3 = (i2 + 1).toShort()
        if (inverted) {
          indices.add(i0); indices.add(i2); indices.add(i1)
          indices.add(i1); indices.add(i2); indices.add(i3)
        } else {
          indices.add(i0); indices.add(i1); indices.add(i2)
          indices.add(i1); indices.add(i3); indices.add(i2)
        }
      }
    }
    return Mesh(verts.toFloatArray(), indices.toShortArray())
  }

  /**
   * Curved, feathered palm frond blade extending along +Z from origin (0,0,0) to ~3.4m
   * with notched leaflet silhouettes and a crisp V-fold midrib matching coastal palm crowns.
   */
  fun createPalmFrond(): Mesh {
    val verts = ArrayList<Float>()
    val indices = ArrayList<Short>()
    val segs = 12

    for (i in 0..segs) {
      val t = i.toFloat() / segs
      val z = t * 3.45f
      val y = sin(t * PI.toFloat() * 0.72f) * 0.42f - t * t * 1.48f
      val envelope = sin(t * PI.toFloat() * 0.90f + 0.14f).coerceAtLeast(0.06f)
      // Serrated leaflet notches on odd/even rings create genuine feathered palm silhouette
      val leafletWave = if (i in 1 until segs && i % 2 == 1) 1.18f else 0.54f
      val halfW = (0.52f * envelope * leafletWave).coerceAtLeast(0.045f)
      val edgeDroop = halfW * 0.44f

      // Left leaflet tip, central spine, right leaflet tip
      verts.addAll(listOf(-halfW, y - edgeDroop, z, -0.42f, 0.88f, 0.08f, 0f, t))
      verts.addAll(listOf(0f, y, z, 0f, 1f, 0.12f, 0.5f, t))
      verts.addAll(listOf(halfW, y - edgeDroop, z, 0.42f, 0.88f, 0.08f, 1f, t))
    }

    for (i in 0 until segs) {
      val r0 = (i * 3).toShort()
      val r1 = ((i + 1) * 3).toShort()
      // Left quad
      indices.add(r0); indices.add((r0 + 1).toShort()); indices.add(r1)
      indices.add((r0 + 1).toShort()); indices.add((r1 + 1).toShort()); indices.add(r1)
      // Right quad
      indices.add((r0 + 1).toShort()); indices.add((r0 + 2).toShort()); indices.add((r1 + 1).toShort())
      indices.add((r0 + 2).toShort()); indices.add((r1 + 2).toShort()); indices.add((r1 + 1).toShort())
    }
    return Mesh(verts.toFloatArray(), indices.toShortArray())
  }

  /**
   * Multi-blade 3D ground grass tuft clump (~1.05m spread, ~0.46m tall) with tapered,
   * outward-curving blades for natural scattered grass patches across open ground and slopes.
   */
  fun createGrassTuftMesh(): Mesh {
    val verts = ArrayList<Float>()
    val indices = ArrayList<Short>()
    // (offsetX, offsetZ, yawDeg, height, leanOut, baseHalfWidth)
    val blades =
      arrayOf(
        floatArrayOf(0.00f, 0.00f, 12f, 0.48f, 0.16f, 0.052f),
        floatArrayOf(-0.14f, 0.10f, 68f, 0.42f, 0.22f, 0.048f),
        floatArrayOf(0.16f, 0.08f, 128f, 0.46f, 0.24f, 0.050f),
        floatArrayOf(0.10f, -0.15f, 194f, 0.38f, 0.20f, 0.046f),
        floatArrayOf(-0.15f, -0.12f, 254f, 0.44f, 0.23f, 0.048f),
        floatArrayOf(0.24f, -0.02f, 312f, 0.34f, 0.25f, 0.044f),
        floatArrayOf(-0.04f, 0.22f, 350f, 0.36f, 0.21f, 0.045f),
      )

    for (b in blades) {
      val ox = b[0]
      val oz = b[1]
      val rad = b[2] * (PI.toFloat() / 180f)
      val h = b[3]
      val lean = b[4]
      val w0 = b[5]

      val rx = cos(rad)
      val rz = -sin(rad)
      val fx = sin(rad)
      val fz = cos(rad)
      val nx = fx
      val nz = fz

      val baseIdx = (verts.size / 8).toShort()
      // Row 0: root on ground
      verts.addAll(listOf(ox - rx * w0, 0f, oz - rz * w0, nx, 0.45f, nz, 0f, 0f))
      verts.addAll(listOf(ox + rx * w0, 0f, oz + rz * w0, nx, 0.45f, nz, 1f, 0f))
      // Row 1: mid-blade bend
      val w1 = w0 * 0.62f
      val mx = ox + fx * lean * 0.38f
      val mz = oz + fz * lean * 0.38f
      verts.addAll(listOf(mx - rx * w1, h * 0.54f, mz - rz * w1, nx, 0.55f, nz, 0f, 0.55f))
      verts.addAll(listOf(mx + rx * w1, h * 0.54f, mz + rz * w1, nx, 0.55f, nz, 1f, 0.55f))
      // Tip point
      val tx = ox + fx * lean
      val tz = oz + fz * lean
      verts.addAll(listOf(tx, h, tz, nx, 0.72f, nz, 0.5f, 1f))

      indices.add(baseIdx); indices.add((baseIdx + 1).toShort()); indices.add((baseIdx + 2).toShort())
      indices.add((baseIdx + 1).toShort()); indices.add((baseIdx + 3).toShort()); indices.add((baseIdx + 2).toShort())
      indices.add((baseIdx + 2).toShort()); indices.add((baseIdx + 3).toShort()); indices.add((baseIdx + 4).toShort())
    }
    return Mesh(verts.toFloatArray(), indices.toShortArray())
  }

  fun createWaterPlane(size: Float = 760f, grid: Int = 48): Mesh {
    val verts = ArrayList<Float>()
    val indices = ArrayList<Short>()
    val half = size * 0.5f
    for (r in 0..grid) {
      val v = r.toFloat() / grid
      val z = -half + v * size
      for (c in 0..grid) {
        val u = c.toFloat() / grid
        val x = -half + u * size
        verts.addAll(listOf(x, 0f, z, 0f, 1f, 0f, u * 40f, v * 40f))
      }
    }
    val stride = grid + 1
    for (r in 0 until grid) {
      for (c in 0 until grid) {
        val i0 = (r * stride + c).toShort()
        val i1 = (i0 + 1).toShort()
        val i2 = ((r + 1) * stride + c).toShort()
        val i3 = (i2 + 1).toShort()
        indices.add(i0); indices.add(i2); indices.add(i1)
        indices.add(i1); indices.add(i2); indices.add(i3)
      }
    }
    return Mesh(verts.toFloatArray(), indices.toShortArray())
  }

  /**
   * Sculpted wedge-shaped sports car lower body shell (length ~4.2m along Z, width ~1.9m along X).
   */
  fun createSportsCarBody(): Mesh {
    // Build a clean faceted aerodynamic body using extruded profile along X
    val profile =
      arrayOf(
        // (z, yBottom, yTop) from rear (-2.15) to front (+2.15)
        floatArrayOf(-2.12f, 0.24f, 0.96f), // Rear bumper / deck
        floatArrayOf(-1.20f, 0.18f, 1.02f), // Rear fenders
        floatArrayOf(-0.10f, 0.16f, 0.94f), // Mid waist
        floatArrayOf(1.15f, 0.16f, 0.86f), // Front hood slope
        floatArrayOf(2.08f, 0.20f, 0.62f), // Low nose cone
      )

    val verts = ArrayList<Float>()
    val indices = ArrayList<Short>()
    val halfW = 0.94f

    fun addQuad(
      x0: Float, y0: Float, z0: Float,
      x1: Float, y1: Float, z1: Float,
      x2: Float, y2: Float, z2: Float,
      x3: Float, y3: Float, z3: Float,
    ) {
      val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
      val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
      var nx = uy * vz - uz * vy
      var ny = uz * vx - ux * vz
      var nz = ux * vy - uy * vx
      val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
      nx /= len; ny /= len; nz /= len
      val base = (verts.size / 8).toShort()
      verts.addAll(listOf(x0, y0, z0, nx, ny, nz, 0f, 0f))
      verts.addAll(listOf(x1, y1, z1, nx, ny, nz, 1f, 0f))
      verts.addAll(listOf(x2, y2, z2, nx, ny, nz, 1f, 1f))
      verts.addAll(listOf(x3, y3, z3, nx, ny, nz, 0f, 1f))
      indices.add(base); indices.add((base + 1).toShort()); indices.add((base + 2).toShort())
      indices.add(base); indices.add((base + 2).toShort()); indices.add((base + 3).toShort())
    }

    for (i in 0 until profile.size - 1) {
      val (z0, b0, t0) = profile[i]
      val (z1, b1, t1) = profile[i + 1]
      // Top deck
      addQuad(-halfW, t0, z0, -halfW, t1, z1, halfW, t1, z1, halfW, t0, z0)
      // Bottom underbody
      addQuad(-halfW, b0, z0, halfW, b0, z0, halfW, b1, z1, -halfW, b1, z1)
      // Right side (+X)
      addQuad(halfW, b0, z0, halfW, t0, z0, halfW, t1, z1, halfW, b1, z1)
      // Left side (-X)
      addQuad(-halfW, b1, z1, -halfW, t1, z1, -halfW, t0, z0, -halfW, b0, z0)
    }

    // Front face & Rear face
    val (zf, bf, tf) = profile.last()
    addQuad(-halfW, bf, zf, halfW, bf, zf, halfW, tf, zf, -halfW, tf, zf)
    val (zr, br, tr) = profile.first()
    addQuad(halfW, br, zr, -halfW, br, zr, -halfW, tr, zr, halfW, tr, zr)

    return Mesh(verts.toFloatArray(), indices.toShortArray())
  }

  /**
   * Sleek pointed V-hull speedboat shell (~5.2m along Z, width ~2.1m along X).
   */
  fun createBoatHull(): Mesh {
    val verts = ArrayList<Float>()
    val indices = ArrayList<Short>()

    fun addQuad(
      x0: Float, y0: Float, z0: Float,
      x1: Float, y1: Float, z1: Float,
      x2: Float, y2: Float, z2: Float,
      x3: Float, y3: Float, z3: Float,
    ) {
      val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
      val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
      var nx = uy * vz - uz * vy
      var ny = uz * vx - ux * vz
      var nz = ux * vy - uy * vx
      val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
      nx /= len; ny /= len; nz /= len
      val base = (verts.size / 8).toShort()
      verts.addAll(listOf(x0, y0, z0, nx, ny, nz, 0f, 0f))
      verts.addAll(listOf(x1, y1, z1, nx, ny, nz, 1f, 0f))
      verts.addAll(listOf(x2, y2, z2, nx, ny, nz, 1f, 1f))
      verts.addAll(listOf(x3, y3, z3, nx, ny, nz, 0f, 1f))
      indices.add(base); indices.add((base + 1).toShort()); indices.add((base + 2).toShort())
      indices.add(base); indices.add((base + 2).toShort()); indices.add((base + 3).toShort())
    }

    // Hull cross-sections: (z, keelY, chineY, deckY, halfWidth)
    val sections =
      arrayOf(
        floatArrayOf(-2.45f, -0.32f, 0.08f, 0.68f, 1.02f), // Stern transom
        floatArrayOf(-0.40f, -0.36f, 0.04f, 0.72f, 1.08f), // Mid cockpit
        floatArrayOf(1.20f, -0.30f, 0.12f, 0.78f, 0.88f),  // Fore deck taper
        floatArrayOf(2.65f, -0.05f, 0.34f, 0.86f, 0.10f),  // Sharp pointed bow
      )

    for (i in 0 until sections.size - 1) {
      val (z0, k0, c0, d0, w0) = sections[i]
      val (z1, k1, c1, d1, w1) = sections[i + 1]
      val cw0 = w0 * 0.76f
      val cw1 = w1 * 0.76f

      // Right keel -> chine -> gunwale
      addQuad(0f, k0, z0, cw0, c0, z0, cw1, c1, z1, 0f, k1, z1)
      addQuad(cw0, c0, z0, w0, d0, z0, w1, d1, z1, cw1, c1, z1)
      // Left keel -> chine -> gunwale
      addQuad(-cw0, c0, z0, 0f, k0, z0, 0f, k1, z1, -cw1, c1, z1)
      addQuad(-w0, d0, z0, -cw0, c0, z0, -cw1, c1, z1, -w1, d1, z1)
      // Top deck (for bow section fully covered; cockpit section left recessed via lower floor box)
      if (i >= 1) {
        addQuad(-w0, d0, z0, -w1, d1, z1, w1, d1, z1, w0, d0, z0)
      }
    }

    // Stern transom cap
    val (zs, ks, cs, ds, ws) = sections.first()
    val cws = ws * 0.76f
    addQuad(-ws, ds, zs, -cws, cs, zs, 0f, ks, zs, 0f, ds, zs)
    addQuad(0f, ds, zs, 0f, ks, zs, cws, cs, zs, ws, ds, zs)

    return Mesh(verts.toFloatArray(), indices.toShortArray())
  }

  /**
   * Sculpted swept airfoil wing/stabilizer half-span extending from root (x=0) to tip (x=+1.0 * tipSign).
   */
  fun createSweptWing(rightSide: Boolean = true): Mesh {
    val s = if (rightSide) 1f else -1f
    val rootLeadZ = 1.45f
    val rootTrailZ = -1.65f
    val tipLeadZ = -0.95f
    val tipTrailZ = -2.35f
    val rootThick = 0.22f
    val tipThick = 0.11f

    val verts = ArrayList<Float>()
    val indices = ArrayList<Short>()

    fun addQuad(
      x0: Float, y0: Float, z0: Float,
      x1: Float, y1: Float, z1: Float,
      x2: Float, y2: Float, z2: Float,
      x3: Float, y3: Float, z3: Float,
    ) {
      val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
      val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
      var nx = uy * vz - uz * vy
      var ny = uz * vx - ux * vz
      var nz = ux * vy - uy * vx
      val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
      nx /= len; ny /= len; nz /= len
      val base = (verts.size / 8).toShort()
      verts.addAll(listOf(x0, y0, z0, nx, ny, nz, 0f, 0f))
      verts.addAll(listOf(x1, y1, z1, nx, ny, nz, 1f, 0f))
      verts.addAll(listOf(x2, y2, z2, nx, ny, nz, 1f, 1f))
      verts.addAll(listOf(x3, y3, z3, nx, ny, nz, 0f, 1f))
      indices.add(base); indices.add((base + 1).toShort()); indices.add((base + 2).toShort())
      indices.add(base); indices.add((base + 2).toShort()); indices.add((base + 3).toShort())
    }

    val rx = 0f
    val tx = 1.0f * s
    val ty = 0.08f // subtle aerodynamic dihedral lift

    if (rightSide) {
      // Top surface
      addQuad(rx, rootThick, rootLeadZ, tx, ty + tipThick, tipLeadZ, tx, ty + tipThick, tipTrailZ, rx, rootThick, rootTrailZ)
      // Bottom surface
      addQuad(rx, -rootThick, rootTrailZ, tx, ty - tipThick, tipTrailZ, tx, ty - tipThick, tipLeadZ, rx, -rootThick, rootLeadZ)
      // Leading edge
      addQuad(rx, -rootThick, rootLeadZ, tx, ty - tipThick, tipLeadZ, tx, ty + tipThick, tipLeadZ, rx, rootThick, rootLeadZ)
      // Trailing edge
      addQuad(tx, ty - tipThick, tipTrailZ, rx, -rootThick, rootTrailZ, rx, rootThick, rootTrailZ, tx, ty + tipThick, tipTrailZ)
      // Wingtip cap
      addQuad(tx, ty - tipThick, tipLeadZ, tx, ty - tipThick, tipTrailZ, tx, ty + tipThick, tipTrailZ, tx, ty + tipThick, tipLeadZ)
    } else {
      // Top surface
      addQuad(tx, ty + tipThick, tipLeadZ, rx, rootThick, rootLeadZ, rx, rootThick, rootTrailZ, tx, ty + tipThick, tipTrailZ)
      // Bottom surface
      addQuad(tx, ty - tipThick, tipTrailZ, rx, -rootThick, rootTrailZ, rx, -rootThick, rootLeadZ, tx, ty - tipThick, tipLeadZ)
      // Leading edge
      addQuad(tx, ty - tipThick, tipLeadZ, rx, -rootThick, rootLeadZ, rx, rootThick, rootLeadZ, tx, ty + tipThick, tipLeadZ)
      // Trailing edge
      addQuad(rx, -rootThick, rootTrailZ, tx, ty - tipThick, tipTrailZ, tx, ty + tipThick, tipTrailZ, rx, rootThick, rootTrailZ)
      // Wingtip cap
      addQuad(tx, ty - tipThick, tipTrailZ, tx, ty - tipThick, tipLeadZ, tx, ty + tipThick, tipLeadZ, tx, ty + tipThick, tipTrailZ)
    }

    return Mesh(verts.toFloatArray(), indices.toShortArray())
  }

  data class TerrainChunkCpuData(
    val verts: FloatArray,
    val indices: ShortArray,
    val centerX: Float = 0f,
    val centerY: Float = 0f,
    val centerZ: Float = 0f,
    val boundRadius: Float = 260f,
  )

  /**
   * Builds a high-resolution displaced 3D heightfield terrain chunk from [TerrainHeightfield]
   * on the CPU so it can be generated off the GL thread.
   * Keep (segsX + 1) * (segsZ + 1) well below 32767 so Short indices never overflow.
   */
  fun createTerrainChunkCpuData(
    minX: Float,
    maxX: Float,
    minZ: Float,
    maxZ: Float,
    segsX: Int = 72,
    segsZ: Int = 56,
    mapId: GameMapId = TerrainHeightfield.activeMap,
  ): TerrainChunkCpuData {
    val vertCount = (segsX + 1) * (segsZ + 1)
    val verts = FloatArray(vertCount * 8)
    val stepX = (maxX - minX) / segsX
    val stepZ = (maxZ - minZ) / segsZ
    val inv2Dx = 1f / (2f * stepX).coerceAtLeast(1e-4f)
    val inv2Dz = 1f / (2f * stepZ).coerceAtLeast(1e-4f)
    val padW = segsX + 3
    val padH = segsZ + 3
    val heights = FloatArray(padW * padH)
    for (rz in -1..(segsZ + 1)) {
      val z = minZ + stepZ * rz
      val rowOffset = (rz + 1) * padW
      for (cx in -1..(segsX + 1)) {
        val x = minX + stepX * cx
        heights[rowOffset + (cx + 1)] = TerrainHeightfield.elevationAt(x, z, mapId)
      }
    }
    var vi = 0
    var minY = Float.POSITIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    for (rz in 0..segsZ) {
      val z = minZ + stepZ * rz
      val row = (rz + 1) * padW
      val rowUp = rz * padW
      val rowDn = (rz + 2) * padW
      for (cx in 0..segsX) {
        val x = minX + stepX * cx
        val idx = cx + 1
        val y = heights[row + idx]
        if (y < minY) minY = y
        if (y > maxY) maxY = y
        val hL = heights[row + idx - 1]
        val hR = heights[row + idx + 1]
        val hU = heights[rowUp + idx]
        val hD = heights[rowDn + idx]
        val nx = (hL - hR) * inv2Dx
        val nz = (hU - hD) * inv2Dz
        val invLen = 1f / kotlin.math.sqrt(nx * nx + 1f + nz * nz)
        verts[vi++] = x
        verts[vi++] = y
        verts[vi++] = z
        verts[vi++] = nx * invLen
        verts[vi++] = invLen
        verts[vi++] = nz * invLen
        verts[vi++] = x * 0.08f
        verts[vi++] = z * 0.08f
      }
    }

    val indices = ShortArray(segsX * segsZ * 6)
    val stride = segsX + 1
    var ii = 0
    for (rz in 0 until segsZ) {
      for (cx in 0 until segsX) {
        val i0 = (rz * stride + cx).toShort()
        val i1 = (i0 + 1).toShort()
        val i2 = ((rz + 1) * stride + cx).toShort()
        val i3 = (i2 + 1).toShort()
        indices[ii++] = i0; indices[ii++] = i2; indices[ii++] = i1
        indices[ii++] = i1; indices[ii++] = i2; indices[ii++] = i3
      }
    }
    val cx = (minX + maxX) * 0.5f
    val cy = ((if (minY.isFinite()) minY else 0f) + (if (maxY.isFinite()) maxY else 0f)) * 0.5f
    val cz = (minZ + maxZ) * 0.5f
    val hx = (maxX - minX) * 0.5f
    val hy = (((if (maxY.isFinite()) maxY else 10f) - (if (minY.isFinite()) minY else -10f)) * 0.5f).coerceAtLeast(8f)
    val hz = (maxZ - minZ) * 0.5f
    val radius = kotlin.math.sqrt(hx * hx + hy * hy + hz * hz) + 6f
    return TerrainChunkCpuData(verts, indices, cx, cy, cz, radius)
  }

  fun createTerrainChunkMesh(
    minX: Float,
    maxX: Float,
    minZ: Float,
    maxZ: Float,
    segsX: Int = 72,
    segsZ: Int = 56,
  ): Mesh {
    val cpu = createTerrainChunkCpuData(minX, maxX, minZ, maxZ, segsX, segsZ)
    return Mesh(cpu.verts, cpu.indices)
  }

  private val outerHorizonSpecs =
    arrayOf(
      floatArrayOf(-1140f, -560f, -1140f, -560f),
      floatArrayOf(-560f, 560f, -1140f, -560f),
      floatArrayOf(560f, 1140f, -1140f, -560f),
      floatArrayOf(-1140f, -560f, -560f, 560f),
      floatArrayOf(560f, 1140f, -560f, 560f),
      floatArrayOf(-1140f, -560f, 560f, 1140f),
      floatArrayOf(-560f, 560f, 560f, 1140f),
      floatArrayOf(560f, 1140f, 560f, 1140f),
    )

  /**
   * Generates a 4x4 high-resolution playable terrain grid ([-560..560] symmetrically on all 4 sides)
   * plus an 8-chunk outer panoramic landscape horizon ring ([-1140..1140]) so both maps render
   * crisp local ground geometry and sweeping distant mountain/archipelago skylines.
   */
  fun buildPanoramaTerrainChunksCpuData(
    mapId: GameMapId = TerrainHeightfield.activeMap,
  ): List<TerrainChunkCpuData> {
    val chunks = ArrayList<TerrainChunkCpuData>(24)
    val innerBounds = floatArrayOf(-560f, -280f, 0f, 280f, 560f)
    for (rz in 0 until 4) {
      for (cx in 0 until 4) {
        chunks +=
          createTerrainChunkCpuData(
            minX = innerBounds[cx],
            maxX = innerBounds[cx + 1],
            minZ = innerBounds[rz],
            maxZ = innerBounds[rz + 1],
            segsX = 64,
            segsZ = 64,
            mapId = mapId,
          )
      }
    }
    for (spec in outerHorizonSpecs) {
      val sx = if (spec[1] - spec[0] > 600f) 40 else 32
      val sz = if (spec[3] - spec[2] > 600f) 40 else 32
      chunks +=
        createTerrainChunkCpuData(
          minX = spec[0],
          maxX = spec[1],
          minZ = spec[2],
          maxZ = spec[3],
          segsX = sx,
          segsZ = sz,
          mapId = mapId,
        )
    }
    return chunks
  }

  /**
   * Ultra-fast coarse terrain (~3,500 vertices total) used immediately if full terrain preload
   * is still running or fails on low-end devices, preventing cold-start boot hangs.
   */
  fun buildQuickFallbackTerrainChunksCpuData(
    mapId: GameMapId = TerrainHeightfield.activeMap,
  ): List<TerrainChunkCpuData> {
    val chunks = ArrayList<TerrainChunkCpuData>(8)
    val innerBounds = floatArrayOf(-560f, 0f, 560f)
    for (rz in 0 until 2) {
      for (cx in 0 until 2) {
        chunks +=
          createTerrainChunkCpuData(
            minX = innerBounds[cx],
            maxX = innerBounds[cx + 1],
            minZ = innerBounds[rz],
            maxZ = innerBounds[rz + 1],
            segsX = 40,
            segsZ = 40,
            mapId = mapId,
          )
      }
    }
    for (spec in outerHorizonSpecs) {
      chunks +=
        createTerrainChunkCpuData(
          minX = spec[0],
          maxX = spec[1],
          minZ = spec[2],
          maxZ = spec[3],
          segsX = 12,
          segsZ = 12,
          mapId = mapId,
        )
    }
    return chunks
  }

  /**
   * Double-pitched triangular gabled roof prism spanning X in [-0.5, 0.5], Y in [0, 1], Z in [-0.5, 0.5].
   */
  fun createGabledRoofMesh(): Mesh {
    val verts = ArrayList<Float>()
    val indices = ArrayList<Short>()

    fun addTri(
      x0: Float, y0: Float, z0: Float,
      x1: Float, y1: Float, z1: Float,
      x2: Float, y2: Float, z2: Float,
    ) {
      val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
      val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
      var nx = uy * vz - uz * vy
      var ny = uz * vx - ux * vz
      var nz = ux * vy - uy * vx
      val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
      nx /= len; ny /= len; nz /= len
      val base = (verts.size / 8).toShort()
      verts.addAll(listOf(x0, y0, z0, nx, ny, nz, 0f, 0f))
      verts.addAll(listOf(x1, y1, z1, nx, ny, nz, 1f, 0f))
      verts.addAll(listOf(x2, y2, z2, nx, ny, nz, 0.5f, 1f))
      indices.add(base); indices.add((base + 1).toShort()); indices.add((base + 2).toShort())
    }

    fun addQuad(
      x0: Float, y0: Float, z0: Float,
      x1: Float, y1: Float, z1: Float,
      x2: Float, y2: Float, z2: Float,
      x3: Float, y3: Float, z3: Float,
    ) {
      addTri(x0, y0, z0, x1, y1, z1, x2, y2, z2)
      addTri(x0, y0, z0, x2, y2, z2, x3, y3, z3)
    }

    // Left roof slope (-X up to ridge)
    addQuad(-0.5f, 0f, -0.5f, -0.5f, 0f, 0.5f, 0f, 1f, 0.5f, 0f, 1f, -0.5f)
    // Right roof slope (+X down from ridge)
    addQuad(0f, 1f, -0.5f, 0f, 1f, 0.5f, 0.5f, 0f, 0.5f, 0.5f, 0f, -0.5f)
    // Front (+Z) & Back (-Z) gable triangles
    addTri(-0.5f, 0f, 0.5f, 0.5f, 0f, 0.5f, 0f, 1f, 0.5f)
    addTri(0.5f, 0f, -0.5f, -0.5f, 0f, -0.5f, 0f, 1f, -0.5f)
    // Bottom soffit
    addQuad(-0.5f, 0f, -0.5f, 0.5f, 0f, -0.5f, 0.5f, 0f, 0.5f, -0.5f, 0f, 0.5f)

    return Mesh(verts.toFloatArray(), indices.toShortArray())
  }

  /**
   * Tapered conifer pine tier cone (Y in [-0.5, 0.5], base radius = 0.5).
   */
  fun createConeMesh(segments: Int = 12): Mesh =
    createCylinder(segments = segments, radiusTop = 0.02f, radiusBottom = 0.5f)

  /**
   * Angular faceted craggy boulder mesh centered at origin (~radius 0.5).
   */
  fun createRuggedBoulderMesh(): Mesh {
    val rings = 5
    val sectors = 9
    val gridPts = Array(rings + 1) { FloatArray((sectors + 1) * 3) }
    for (r in 0..rings) {
      val v = r.toFloat() / rings
      val phi = v * PI.toFloat()
      val yBase = cos(phi)
      val sinPhi = sin(phi)
      for (s in 0..sectors) {
        val u = s.toFloat() / sectors
        val theta = u * 2f * PI.toFloat()
        val jitter =
          if (r == 0 || r == rings) 1.0f
          else 0.78f + 0.34f * absSin(r * 3.17f + (s % sectors) * 2.13f)
        val x = sinPhi * cos(theta) * 0.5f * jitter
        val y = yBase * 0.44f * (0.85f + 0.25f * absSin(s * 1.7f + r))
        val z = sinPhi * sin(theta) * 0.5f * jitter
        val idx = s * 3
        gridPts[r][idx] = x
        gridPts[r][idx + 1] = y
        gridPts[r][idx + 2] = z
      }
    }
    val verts = ArrayList<Float>()
    val indices = ArrayList<Short>()
    fun pushTri(r0: Int, s0: Int, r1: Int, s1: Int, r2: Int, s2: Int) {
      val x0 = gridPts[r0][s0 * 3]; val y0 = gridPts[r0][s0 * 3 + 1]; val z0 = gridPts[r0][s0 * 3 + 2]
      val x1 = gridPts[r1][s1 * 3]; val y1 = gridPts[r1][s1 * 3 + 1]; val z1 = gridPts[r1][s1 * 3 + 2]
      val x2 = gridPts[r2][s2 * 3]; val y2 = gridPts[r2][s2 * 3 + 1]; val z2 = gridPts[r2][s2 * 3 + 2]
      val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
      val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
      var nx = uy * vz - uz * vy
      var ny = uz * vx - ux * vz
      var nz = ux * vy - uy * vx
      val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
      nx /= len; ny /= len; nz /= len
      val b = (verts.size / 8).toShort()
      verts.addAll(listOf(x0, y0, z0, nx, ny, nz, 0f, 0f))
      verts.addAll(listOf(x1, y1, z1, nx, ny, nz, 1f, 0f))
      verts.addAll(listOf(x2, y2, z2, nx, ny, nz, 0.5f, 1f))
      indices.add(b); indices.add((b + 1).toShort()); indices.add((b + 2).toShort())
    }
    for (r in 0 until rings) {
      for (s in 0 until sectors) {
        pushTri(r, s, r, s + 1, r + 1, s)
        pushTri(r, s + 1, r + 1, s + 1, r + 1, s)
      }
    }
    return Mesh(verts.toFloatArray(), indices.toShortArray())
  }

  private fun absSin(v: Float): Float {
    val s = sin(v)
    return if (s < 0f) -s else s
  }

  /**
   * Hemisphere dome mesh spanning Y in [0, 1] and XZ radius 0.5 for sci-fi domes & citadels.
   */
  fun createDomeMesh(rings: Int = 8, sectors: Int = 18): Mesh {
    val verts = ArrayList<Float>()
    val indices = ArrayList<Short>()
    for (r in 0..rings) {
      val v = r.toFloat() / rings
      val phi = v * (PI.toFloat() * 0.5f)
      val y = cos(phi)
      val sinPhi = sin(phi)
      for (s in 0..sectors) {
        val u = s.toFloat() / sectors
        val theta = u * 2f * PI.toFloat()
        val x = sinPhi * cos(theta)
        val z = sinPhi * sin(theta)
        verts.addAll(listOf(x * 0.5f, y, z * 0.5f, x, y, z, u, v))
      }
    }
    val stride = sectors + 1
    for (r in 0 until rings) {
      for (s in 0 until sectors) {
        val i0 = (r * stride + s).toShort()
        val i1 = (i0 + 1).toShort()
        val i2 = ((r + 1) * stride + s).toShort()
        val i3 = (i2 + 1).toShort()
        indices.add(i0); indices.add(i1); indices.add(i2)
        indices.add(i1); indices.add(i3); indices.add(i2)
      }
    }
    return Mesh(verts.toFloatArray(), indices.toShortArray())
  }
}

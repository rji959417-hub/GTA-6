package com.example.game.world

import com.example.game.math.AabbCollider
import com.example.game.math.CircleCollider

/**
 * Playable Industrial Factory District built strictly around the real 3D architectural `.GLB`
 * complexes (`sewing_factory.glb` and `abandoned_factory.glb`):
 * - Zero self-added procedural doors, walls, decks, crates, pillars, lamps, or clutter.
 * - Hollow perimeter `AabbCollider` walls aligned to the exact normalized GLB building footprints,
 *   with openable doorway gates (`InteractiveDoorSpec`) placed at the real building entrances.
 * - Pure `WalkableFloorSpec` upper floors matching each GLB's own built-in floor heights,
 *   accessible strictly via clean interior staircases (`RampAxis`).
 */
object FactoryDistrictBuilder {

  fun build(
    sewingX: Float,
    abandonedX: Float,
    buildingZ: Float,
    glbBuildings: MutableList<GlbBuildingSpec>,
    staticBoxes: MutableList<PropBoxSpec>,
    staticCylinders: MutableList<PropCylinderSpec>,
    aabbs: MutableList<AabbCollider>,
    circles: MutableList<CircleCollider>,
    walkableFloors: MutableList<WalkableFloorSpec>,
    trees: MutableList<TreeSpec>,
    streetLights: MutableList<StreetLightSpec>,
    interactiveDoors: MutableList<InteractiveDoorSpec> = mutableListOf(),
    baseGroundY: Float = TerrainHeightfield.FACTORY_PLATEAU_HEIGHT_M,
  ) {
    val courtyardMinX = sewingX - 18.0f
    val courtyardMaxX = abandonedX + 36.0f
    val courtyardMinZ = buildingZ - 18.0f
    val courtyardMaxZ = buildingZ + 24.0f
    val courtyardCx = (courtyardMinX + courtyardMaxX) * 0.5f
    val courtyardCz = (courtyardMinZ + courtyardMaxZ) * 0.5f
    val courtyardW = courtyardMaxX - courtyardMinX
    val courtyardD = courtyardMaxZ - courtyardMinZ
    val floorY = baseGroundY + 0.14f

    val concretePadColor = floatArrayOf(0.46f, 0.48f, 0.50f)
    val roadAsphaltColor = floatArrayOf(0.24f, 0.26f, 0.30f)
    val hazardYellow = floatArrayOf(0.94f, 0.74f, 0.16f)
    val stairTreadColor = floatArrayOf(0.42f, 0.44f, 0.47f)
    val wallT = 0.65f

    // 1. Flat concrete factory yard pad anchored solidly into the 10ft raised plateau
    staticBoxes +=
      PropBoxSpec(
        cx = courtyardCx,
        cy = baseGroundY - 0.18f,
        cz = courtyardCz,
        sx = courtyardW,
        sy = 0.64f,
        sz = courtyardD,
        color = concretePadColor,
        surface = MaterialSurface.STUCCO,
        roughness = 0.88f,
      )
    walkableFloors +=
      WalkableFloorSpec(
        minX = courtyardMinX,
        minZ = courtyardMinZ,
        maxX = courtyardMaxX,
        maxZ = courtyardMaxZ,
        baseElevationY = floorY,
        tag = "Factory Concrete Yard",
      )

    // 2. Service road apron along the front (south side) of the yard
    val roadZ = buildingZ + 17.5f
    staticBoxes +=
      PropBoxSpec(
        cx = courtyardCx,
        cy = baseGroundY + 0.155f,
        cz = roadZ,
        sx = courtyardW - 1.5f,
        sy = 0.03f,
        sz = 8.4f,
        color = roadAsphaltColor,
        surface = MaterialSurface.ASPHALT,
        roughness = 0.82f,
      )
    for (dashIdx in -6..6) {
      staticBoxes +=
        PropBoxSpec(
          cx = courtyardCx + dashIdx * 7.2f,
          cy = baseGroundY + 0.175f,
          cz = roadZ,
          sx = 3.2f,
          sy = 0.015f,
          sz = 0.22f,
          color = hazardYellow,
          surface = MaterialSurface.STUCCO,
          roughness = 0.65f,
        )
    }

    // 3. Real 3D .GLB Architectural Models (exact 2x scale in length, width & height)
    glbBuildings +=
      GlbBuildingSpec(
        id = "factory_sewing",
        name = "Sewing Factory",
        assetPath = "sewing_factory.glb",
        x = sewingX,
        y = floorY,
        z = buildingZ,
        yawDeg = 0f,
        targetMaxHorizontalMeters = com.example.game.gl.BuildingGlbGpuModel.TARGET_SEWING_FACTORY_SPAN_METERS,
      )
    glbBuildings +=
      GlbBuildingSpec(
        id = "factory_abandoned",
        name = "Abandoned Factory",
        assetPath = "abandoned_factory.glb",
        x = abandonedX,
        y = floorY,
        z = buildingZ,
        yawDeg = 0f,
        targetMaxHorizontalMeters = com.example.game.gl.BuildingGlbGpuModel.TARGET_ABANDONED_FACTORY_SPAN_METERS,
      )

    // =========================================================================
    // 4. SEWING FACTORY — EXACT 2x GLB FOOTPRINT (X = [-11.10, +5.66], Z = [-14.46, +9.54])
    //    No added props/doors/decks; only real wall colliders, doorway gates & interior stairs.
    // =========================================================================
    val sewMinX = sewingX - 11.10f
    val sewMaxX = sewingX + 5.66f
    val sewMinZ = buildingZ - 14.46f
    val sewMaxZ = buildingZ + 9.54f
    val sewH = baseGroundY + 15.6f
    val sew2fY = baseGroundY + 5.54f // Matches 2x GLB 2nd floor slab (floorY + 5.40m)
    val sew3fY = baseGroundY + 10.54f // Matches 2x GLB 3rd floor / upper roof deck (floorY + 10.40m)

    // FIRST Sewing Factory collider MUST be solid West Wall south section
    aabbs += AabbCollider(sewMinX, buildingZ - 3.0f, sewMinX + wallT, sewMaxZ, minY = baseGroundY, maxY = sewH, tag = "Sewing Factory")
    // West Wall north of West Side Doorway (gap: buildingZ - 8.6f .. buildingZ - 3.0f)
    aabbs += AabbCollider(sewMinX, sewMinZ, sewMinX + wallT, buildingZ - 8.6f, minY = baseGroundY, maxY = sewH, tag = "Sewing Factory")

    // South Front Entrance Wall (gap at real GLB front entrance: sewingX - 5.2f .. sewingX + 0.8f)
    aabbs += AabbCollider(sewMinX, sewMaxZ - wallT, sewingX - 5.2f, sewMaxZ, minY = baseGroundY, maxY = sewH, tag = "Sewing Factory")
    aabbs += AabbCollider(sewingX + 0.8f, sewMaxZ - wallT, sewMaxX, sewMaxZ, minY = baseGroundY, maxY = sewH, tag = "Sewing Factory")

    // North Rear Entrance Wall (gap at real GLB rear steps: sewingX - 7.2f .. sewingX - 1.6f)
    aabbs += AabbCollider(sewMinX, sewMinZ, sewingX - 7.2f, sewMinZ + wallT, minY = baseGroundY, maxY = sewH, tag = "Sewing Factory")
    aabbs += AabbCollider(sewingX - 1.6f, sewMinZ, sewMaxX, sewMinZ + wallT, minY = baseGroundY, maxY = sewH, tag = "Sewing Factory")

    // East Side Wall (gap: buildingZ - 3.2f .. buildingZ + 2.4f)
    aabbs += AabbCollider(sewMaxX - wallT, sewMinZ, sewMaxX, buildingZ - 3.2f, minY = baseGroundY, maxY = sewH, tag = "Sewing Factory")
    aabbs += AabbCollider(sewMaxX - wallT, buildingZ + 2.4f, sewMaxX, sewMaxZ, minY = baseGroundY, maxY = sewH, tag = "Sewing Factory")

    // Openable doorway gates aligned strictly to the real 2x Sewing Factory GLB openings
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "sewing_door_south",
        buildingTag = "Sewing Factory",
        label = "SEWING MAIN DOOR",
        hingeX = sewingX - 5.10f,
        hingeY = floorY,
        hingeZ = sewMaxZ - 0.32f,
        width = 5.8f,
        height = 5.1f,
        closedYawDeg = 0f,
        openYawDeg = 96f,
      )
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "sewing_door_north",
        buildingTag = "Sewing Factory",
        label = "SEWING BACK DOOR",
        hingeX = sewingX - 7.10f,
        hingeY = floorY,
        hingeZ = sewMinZ + 0.32f,
        width = 5.4f,
        height = 5.1f,
        closedYawDeg = 0f,
        openYawDeg = -96f,
      )
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "sewing_door_east",
        buildingTag = "Sewing Factory",
        label = "SEWING EAST DOOR",
        hingeX = sewMaxX - 0.32f,
        hingeY = floorY,
        hingeZ = buildingZ - 3.10f,
        width = 5.4f,
        height = 5.1f,
        closedYawDeg = -90f,
        openYawDeg = -186f,
      )
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "sewing_door_west",
        buildingTag = "Sewing Factory",
        label = "SEWING WEST DOOR",
        hingeX = sewMinX + 0.32f,
        hingeY = floorY,
        hingeZ = buildingZ - 8.50f,
        width = 5.4f,
        height = 5.1f,
        closedYawDeg = -90f,
        openYawDeg = 6f,
      )

    // Sewing Factory 1F -> 2F Interior Staircase (along interior West wall, rises South -> North NEG_Z)
    buildCleanInteriorStaircase(
      minX = sewMinX + 0.70f,
      maxX = sewMinX + 3.60f,
      minZ = buildingZ - 7.2f,
      maxZ = buildingZ + 2.4f,
      baseY = floorY,
      topY = sew2fY,
      rampAxis = RampAxis.NEG_Z,
      treadColor = stairTreadColor,
      tag = "Sewing Factory 1F-2F Stairs",
      staticBoxes = staticBoxes,
      walkableFloors = walkableFloors,
      steps = 20,
    )

    // Sewing Factory 2F Walkable Floor (pure collision floor aligned to 2x GLB 2F slab; open stairwell above 1F->2F stairs)
    walkableFloors +=
      WalkableFloorSpec(
        minX = sewMinX + 3.60f,
        minZ = sewMinZ + 0.65f,
        maxX = sewMaxX - 0.65f,
        maxZ = sewMaxZ - 0.65f,
        baseElevationY = sew2fY,
        tag = "Sewing Factory 2F Floor",
      )
    walkableFloors +=
      WalkableFloorSpec(
        minX = sewMinX + 0.65f,
        minZ = sewMinZ + 0.65f,
        maxX = sewMinX + 3.60f,
        maxZ = buildingZ - 7.15f,
        baseElevationY = sew2fY,
        tag = "Sewing Factory 2F Landing",
      )

    // Sewing Factory 2F -> 3F Interior Staircase (along interior East wall, rises South -> North NEG_Z)
    buildCleanInteriorStaircase(
      minX = sewMaxX - 3.60f,
      maxX = sewMaxX - 0.70f,
      minZ = buildingZ - 7.2f,
      maxZ = buildingZ + 2.4f,
      baseY = sew2fY,
      topY = sew3fY,
      rampAxis = RampAxis.NEG_Z,
      treadColor = stairTreadColor,
      tag = "Sewing Factory 2F-3F Stairs",
      staticBoxes = staticBoxes,
      walkableFloors = walkableFloors,
      steps = 20,
    )

    // Sewing Factory 3F Upper Deck (pure collision floor aligned to 2x GLB 3F roof slab; open stairwell above 2F->3F stairs)
    walkableFloors +=
      WalkableFloorSpec(
        minX = sewMinX + 0.65f,
        minZ = sewMinZ + 0.65f,
        maxX = sewMaxX - 0.65f,
        maxZ = buildingZ - 7.15f,
        baseElevationY = sew3fY,
        tag = "Sewing Factory 3F Floor",
      )
    walkableFloors +=
      WalkableFloorSpec(
        minX = sewMinX + 0.65f,
        minZ = buildingZ - 7.15f,
        maxX = sewMaxX - 3.60f,
        maxZ = sewMaxZ - 0.65f,
        baseElevationY = sew3fY,
        tag = "Sewing Factory 3F Floor",
      )

    // =========================================================================
    // 5. ABANDONED FACTORY — EXACT 2x GLB FOOTPRINT (Main Hall + West Annex)
    //    No added props/doors/decks; only real wall colliders, doorway gates & interior stairs.
    // =========================================================================
    val abMinX = abandonedX - 29.6f
    val abMaxX = abandonedX + 29.6f
    val abMinZ = buildingZ - 11.0f
    val abMidZ = buildingZ + 3.6f
    val abAnnexMaxZ = buildingZ + 11.0f
    val abAnnexSplitX = abandonedX - 10.8f
    val abH = baseGroundY + 11.6f
    val ab2fY = baseGroundY + 6.64f // Matches 2x GLB 2nd floor slab (floorY + 6.50m)

    // FIRST Abandoned Factory collider MUST be solid North Wall
    aabbs += AabbCollider(abMinX, abMinZ, abMaxX, abMinZ + wallT, minY = baseGroundY, maxY = abH, tag = "Abandoned Factory")

    // Main Hall South Wall (gap: abandonedX + 4.8f .. abandonedX + 11.2f)
    aabbs += AabbCollider(abAnnexSplitX, abMidZ - wallT, abandonedX + 4.8f, abMidZ, minY = baseGroundY, maxY = abH, tag = "Abandoned Factory")
    aabbs += AabbCollider(abandonedX + 11.2f, abMidZ - wallT, abMaxX, abMidZ, minY = baseGroundY, maxY = abH, tag = "Abandoned Factory")

    // East Loading Bay Wall (gap: buildingZ - 6.0f .. buildingZ - 0.4f)
    aabbs += AabbCollider(abMaxX - wallT, abMinZ, abMaxX, buildingZ - 6.0f, minY = baseGroundY, maxY = abH, tag = "Abandoned Factory")
    aabbs += AabbCollider(abMaxX - wallT, buildingZ - 0.4f, abMaxX, abMidZ, minY = baseGroundY, maxY = abH, tag = "Abandoned Factory")

    // West Outer Wall spanning Main Hall + West Annex (gap: buildingZ - 6.4f .. buildingZ - 0.8f)
    aabbs += AabbCollider(abMinX, abMinZ, abMinX + wallT, buildingZ - 6.4f, minY = baseGroundY, maxY = abH, tag = "Abandoned Factory")
    aabbs += AabbCollider(abMinX, buildingZ - 0.8f, abMinX + wallT, abAnnexMaxZ, minY = baseGroundY, maxY = abH, tag = "Abandoned Factory")

    // West Annex South Front Wall (gap: abandonedX - 22.8f .. abandonedX - 16.8f)
    aabbs += AabbCollider(abMinX, abAnnexMaxZ - wallT, abandonedX - 22.8f, abAnnexMaxZ, minY = baseGroundY, maxY = abH, tag = "Abandoned Factory")
    aabbs += AabbCollider(abandonedX - 16.8f, abAnnexMaxZ - wallT, abAnnexSplitX, abAnnexMaxZ, minY = baseGroundY, maxY = abH, tag = "Abandoned Factory")

    // West Annex East Wall (exterior jog between main hall south wall & annex south wall)
    aabbs += AabbCollider(abAnnexSplitX - wallT, abMidZ, abAnnexSplitX, abAnnexMaxZ, minY = baseGroundY, maxY = abH, tag = "Abandoned Factory")

    // Openable doorway gates aligned strictly to the real 2x Abandoned Factory GLB openings
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "abandoned_door_main",
        buildingTag = "Abandoned Factory",
        label = "FACTORY MAIN DOOR",
        hingeX = abandonedX + 4.90f,
        hingeY = floorY,
        hingeZ = abMidZ - 0.32f,
        width = 6.2f,
        height = 5.3f,
        closedYawDeg = 0f,
        openYawDeg = 96f,
      )
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "abandoned_door_annex",
        buildingTag = "Abandoned Factory",
        label = "ANNEX FRONT DOOR",
        hingeX = abandonedX - 22.70f,
        hingeY = floorY,
        hingeZ = abAnnexMaxZ - 0.32f,
        width = 5.8f,
        height = 5.3f,
        closedYawDeg = 0f,
        openYawDeg = 96f,
      )
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "abandoned_door_east",
        buildingTag = "Abandoned Factory",
        label = "FACTORY EAST DOOR",
        hingeX = abMaxX - 0.32f,
        hingeY = floorY,
        hingeZ = buildingZ - 5.90f,
        width = 5.4f,
        height = 5.3f,
        closedYawDeg = -90f,
        openYawDeg = -186f,
      )
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "abandoned_door_west",
        buildingTag = "Abandoned Factory",
        label = "FACTORY WEST DOOR",
        hingeX = abMinX + 0.32f,
        hingeY = floorY,
        hingeZ = buildingZ - 6.30f,
        width = 5.4f,
        height = 5.3f,
        closedYawDeg = -90f,
        openYawDeg = 6f,
      )

    // Abandoned Factory 1F -> 2F Interior Staircase (East interior, rises East -> West NEG_X)
    buildCleanInteriorStaircase(
      minX = abandonedX + 12.8f,
      maxX = abandonedX + 24.4f,
      minZ = buildingZ - 9.4f,
      maxZ = buildingZ - 5.0f,
      baseY = floorY,
      topY = ab2fY,
      rampAxis = RampAxis.NEG_X,
      treadColor = stairTreadColor,
      tag = "Abandoned Factory 1F-2F Stairs",
      staticBoxes = staticBoxes,
      walkableFloors = walkableFloors,
      steps = 22,
    )

    // Abandoned Factory 2F Walkable Floors (pure collision floors aligned to 2x GLB 2F level; open stairwell East of +12.9f)
    walkableFloors +=
      WalkableFloorSpec(
        minX = abandonedX - 28.4f,
        minZ = buildingZ - 9.8f,
        maxX = abandonedX + 12.9f,
        maxZ = buildingZ + 2.4f,
        baseElevationY = ab2fY,
        tag = "Abandoned Factory 2F Gallery",
      )
    walkableFloors +=
      WalkableFloorSpec(
        minX = abandonedX - 28.4f,
        minZ = buildingZ + 2.4f,
        maxX = abandonedX - 11.8f,
        maxZ = buildingZ + 9.8f,
        baseElevationY = ab2fY,
        tag = "Abandoned Factory 2F Armory",
      )

    // 6. Industrial Yard Floodlights along road edge
    val betweenX = (sewMaxX + abMinX) * 0.5f
    val lampColor = floatArrayOf(1.0f, 0.86f, 0.56f)
    streetLights += StreetLightSpec(sewingX - 12.5f, roadZ + 4.8f, 180f, lampColor)
    streetLights += StreetLightSpec(betweenX, roadZ + 4.8f, 180f, lampColor)
    streetLights += StreetLightSpec(abandonedX + 18.5f, roadZ + 4.8f, 180f, lampColor)
    streetLights += StreetLightSpec(betweenX, courtyardMinZ + 2.0f, 0f, lampColor)

    // 7. Perimeter shade trees framing the industrial complex outside the concrete yard
    trees += TreeSpec(courtyardMinX - 4.2f, buildingZ - 8.5f, 8.8f, 18f, TreeKind.TROPICAL_SHADE)
    trees += TreeSpec(courtyardMinX - 4.0f, buildingZ + 12.5f, 8.2f, 64f, TreeKind.TROPICAL_SHADE)
    trees += TreeSpec(courtyardMaxX + 4.2f, buildingZ - 7.5f, 9.0f, 112f, TreeKind.TROPICAL_SHADE)
    trees += TreeSpec(courtyardMaxX + 4.4f, buildingZ + 13.0f, 8.5f, 154f, TreeKind.TROPICAL_SHADE)
  }

  private fun buildCleanInteriorStaircase(
    minX: Float,
    maxX: Float,
    minZ: Float,
    maxZ: Float,
    baseY: Float,
    topY: Float,
    rampAxis: RampAxis,
    treadColor: FloatArray,
    tag: String,
    staticBoxes: MutableList<PropBoxSpec>,
    walkableFloors: MutableList<WalkableFloorSpec>,
    steps: Int = 12,
  ) {
    walkableFloors +=
      WalkableFloorSpec(
        minX = minX,
        minZ = minZ,
        maxX = maxX,
        maxZ = maxZ,
        baseElevationY = baseY,
        endElevationY = topY,
        rampAxis = rampAxis,
        tag = tag,
      )
    val visualBaseY = baseY + 0.035f
    val rise = (topY - visualBaseY) / steps
    val spanX = (maxX - minX - 0.16f).coerceAtLeast(0.5f)
    val spanZ = (maxZ - minZ - 0.16f).coerceAtLeast(0.5f)
    val startXPos = minX + 0.08f
    val startXNeg = maxX - 0.08f
    val startZPos = minZ + 0.08f
    val startZNeg = maxZ - 0.08f
    for (i in 0 until steps) {
      val frac = (i + 0.5f) / steps
      val stepTopY = visualBaseY + (i + 1) * rise - 0.02f
      val stepH = (rise * 0.88f).coerceAtLeast(0.08f)
      val stepCy = stepTopY - stepH * 0.5f
      when (rampAxis) {
        RampAxis.POS_X -> {
          val run = spanX / steps
          val sx = startXPos + frac * spanX
          staticBoxes += PropBoxSpec(sx, stepCy, (minZ + maxZ) * 0.5f, run * 0.92f, stepH, maxZ - minZ - 0.14f, treadColor, MaterialSurface.STUCCO, roughness = 0.82f)
        }
        RampAxis.NEG_X -> {
          val run = spanX / steps
          val sx = startXNeg - frac * spanX
          staticBoxes += PropBoxSpec(sx, stepCy, (minZ + maxZ) * 0.5f, run * 0.92f, stepH, maxZ - minZ - 0.14f, treadColor, MaterialSurface.STUCCO, roughness = 0.82f)
        }
        RampAxis.POS_Z -> {
          val run = spanZ / steps
          val sz = startZPos + frac * spanZ
          staticBoxes += PropBoxSpec((minX + maxX) * 0.5f, stepCy, sz, maxX - minX - 0.14f, stepH, run * 0.92f, treadColor, MaterialSurface.STUCCO, roughness = 0.82f)
        }
        RampAxis.NEG_Z -> {
          val run = spanZ / steps
          val sz = startZNeg - frac * spanZ
          staticBoxes += PropBoxSpec((minX + maxX) * 0.5f, stepCy, sz, maxX - minX - 0.14f, stepH, run * 0.92f, treadColor, MaterialSurface.STUCCO, roughness = 0.82f)
        }
        RampAxis.NONE -> Unit
      }
    }
  }
}

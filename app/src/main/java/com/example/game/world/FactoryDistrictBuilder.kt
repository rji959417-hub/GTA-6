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
  ) {
    val courtyardMinX = sewingX - 15.5f
    val courtyardMaxX = abandonedX + 18.5f
    val courtyardMinZ = buildingZ - 11.5f
    val courtyardMaxZ = buildingZ + 17.5f
    val courtyardCx = (courtyardMinX + courtyardMaxX) * 0.5f
    val courtyardCz = (courtyardMinZ + courtyardMaxZ) * 0.5f
    val courtyardW = courtyardMaxX - courtyardMinX
    val courtyardD = courtyardMaxZ - courtyardMinZ

    val concretePadColor = floatArrayOf(0.46f, 0.48f, 0.50f)
    val roadAsphaltColor = floatArrayOf(0.24f, 0.26f, 0.30f)
    val hazardYellow = floatArrayOf(0.94f, 0.74f, 0.16f)
    val stairTreadColor = floatArrayOf(0.42f, 0.44f, 0.47f)
    val wallT = 0.45f

    // 1. Flat concrete factory yard pad + walkable ground surface
    staticBoxes +=
      PropBoxSpec(
        cx = courtyardCx,
        cy = 0.07f,
        cz = courtyardCz,
        sx = courtyardW,
        sy = 0.14f,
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
        baseElevationY = 0.14f,
        tag = "Factory Concrete Yard",
      )

    // 2. Service road apron along the front (south side) of the yard
    val roadZ = buildingZ + 12.8f
    staticBoxes +=
      PropBoxSpec(
        cx = courtyardCx,
        cy = 0.155f,
        cz = roadZ,
        sx = courtyardW - 1.5f,
        sy = 0.03f,
        sz = 7.2f,
        color = roadAsphaltColor,
        surface = MaterialSurface.ASPHALT,
        roughness = 0.82f,
      )
    for (dashIdx in -4..4) {
      staticBoxes +=
        PropBoxSpec(
          cx = courtyardCx + dashIdx * 7.2f,
          cy = 0.175f,
          cz = roadZ,
          sx = 3.2f,
          sy = 0.015f,
          sz = 0.22f,
          color = hazardYellow,
          surface = MaterialSurface.STUCCO,
          roughness = 0.65f,
        )
    }

    // 3. Real 3D .GLB Architectural Models (exact GLB geometry, materials & embedded textures)
    glbBuildings +=
      GlbBuildingSpec(
        id = "factory_sewing",
        name = "Sewing Factory",
        assetPath = "sewing_factory.glb",
        x = sewingX,
        y = 0.14f,
        z = buildingZ,
        yawDeg = 0f,
        targetMaxHorizontalMeters = 22f,
      )
    glbBuildings +=
      GlbBuildingSpec(
        id = "factory_abandoned",
        name = "Abandoned Factory",
        assetPath = "abandoned_factory.glb",
        x = abandonedX,
        y = 0.14f,
        z = buildingZ,
        yawDeg = 0f,
        targetMaxHorizontalMeters = 30f,
      )

    // =========================================================================
    // 4. SEWING FACTORY — EXACT GLB FOOTPRINT (X = [-5.55, +2.83], Z = [-7.23, +4.77])
    //    No added props/doors/decks; only real wall colliders, doorway gates & interior stairs.
    // =========================================================================
    val sewMinX = sewingX - 5.55f
    val sewMaxX = sewingX + 2.83f
    val sewMinZ = buildingZ - 7.23f
    val sewMaxZ = buildingZ + 4.77f
    val sewH = 7.8f
    val sew2fY = 2.84f // Matches GLB 2nd floor slab (0.14 + 2.70m)
    val sew3fY = 5.34f // Matches GLB 3rd floor / upper roof deck (0.14 + 5.20m)

    // FIRST Sewing Factory collider MUST be solid West Wall south section
    aabbs += AabbCollider(sewMinX, buildingZ - 1.5f, sewMinX + wallT, sewMaxZ, minY = 0f, maxY = sewH, tag = "Sewing Factory")
    // West Wall north of West Side Doorway (gap: buildingZ - 4.3f .. buildingZ - 1.5f)
    aabbs += AabbCollider(sewMinX, sewMinZ, sewMinX + wallT, buildingZ - 4.3f, minY = 0f, maxY = sewH, tag = "Sewing Factory")

    // South Front Entrance Wall (gap at real GLB front entrance: sewingX - 2.6f .. sewingX + 0.4f)
    aabbs += AabbCollider(sewMinX, sewMaxZ - wallT, sewingX - 2.6f, sewMaxZ, minY = 0f, maxY = sewH, tag = "Sewing Factory")
    aabbs += AabbCollider(sewingX + 0.4f, sewMaxZ - wallT, sewMaxX, sewMaxZ, minY = 0f, maxY = sewH, tag = "Sewing Factory")

    // North Rear Entrance Wall (gap at real GLB rear steps: sewingX - 3.6f .. sewingX - 0.8f)
    aabbs += AabbCollider(sewMinX, sewMinZ, sewingX - 3.6f, sewMinZ + wallT, minY = 0f, maxY = sewH, tag = "Sewing Factory")
    aabbs += AabbCollider(sewingX - 0.8f, sewMinZ, sewMaxX, sewMinZ + wallT, minY = 0f, maxY = sewH, tag = "Sewing Factory")

    // East Side Wall (gap: buildingZ - 1.6f .. buildingZ + 1.2f)
    aabbs += AabbCollider(sewMaxX - wallT, sewMinZ, sewMaxX, buildingZ - 1.6f, minY = 0f, maxY = sewH, tag = "Sewing Factory")
    aabbs += AabbCollider(sewMaxX - wallT, buildingZ + 1.2f, sewMaxX, sewMaxZ, minY = 0f, maxY = sewH, tag = "Sewing Factory")

    // Openable doorway gates aligned strictly to the real Sewing Factory GLB openings
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "sewing_door_south",
        buildingTag = "Sewing Factory",
        label = "SEWING MAIN DOOR",
        hingeX = sewingX - 2.55f,
        hingeY = 0.14f,
        hingeZ = sewMaxZ - 0.22f,
        width = 2.9f,
        height = 2.55f,
        closedYawDeg = 0f,
        openYawDeg = 96f,
      )
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "sewing_door_north",
        buildingTag = "Sewing Factory",
        label = "SEWING BACK DOOR",
        hingeX = sewingX - 3.55f,
        hingeY = 0.14f,
        hingeZ = sewMinZ + 0.22f,
        width = 2.7f,
        height = 2.55f,
        closedYawDeg = 0f,
        openYawDeg = -96f,
      )
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "sewing_door_east",
        buildingTag = "Sewing Factory",
        label = "SEWING EAST DOOR",
        hingeX = sewMaxX - 0.22f,
        hingeY = 0.14f,
        hingeZ = buildingZ - 1.55f,
        width = 2.7f,
        height = 2.55f,
        closedYawDeg = -90f,
        openYawDeg = -186f,
      )
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "sewing_door_west",
        buildingTag = "Sewing Factory",
        label = "SEWING WEST DOOR",
        hingeX = sewMinX + 0.22f,
        hingeY = 0.14f,
        hingeZ = buildingZ - 4.25f,
        width = 2.7f,
        height = 2.55f,
        closedYawDeg = -90f,
        openYawDeg = 6f,
      )

    // Sewing Factory 1F -> 2F Interior Staircase (along interior West wall, rises South -> North NEG_Z)
    buildCleanInteriorStaircase(
      minX = sewMinX + 0.55f,
      maxX = sewMinX + 2.25f,
      minZ = buildingZ - 3.6f,
      maxZ = buildingZ + 1.2f,
      baseY = 0.14f,
      topY = sew2fY,
      rampAxis = RampAxis.NEG_Z,
      treadColor = stairTreadColor,
      tag = "Sewing Factory 1F-2F Stairs",
      staticBoxes = staticBoxes,
      walkableFloors = walkableFloors,
    )

    // Sewing Factory 2F Walkable Floor (pure collision floor aligned to GLB 2F slab; open stairwell above 1F->2F stairs)
    walkableFloors +=
      WalkableFloorSpec(
        minX = sewMinX + 2.25f,
        minZ = sewMinZ + 0.45f,
        maxX = sewMaxX - 0.45f,
        maxZ = sewMaxZ - 0.45f,
        baseElevationY = sew2fY,
        tag = "Sewing Factory 2F Floor",
      )
    walkableFloors +=
      WalkableFloorSpec(
        minX = sewMinX + 0.45f,
        minZ = sewMinZ + 0.45f,
        maxX = sewMinX + 2.25f,
        maxZ = buildingZ - 3.55f,
        baseElevationY = sew2fY,
        tag = "Sewing Factory 2F Landing",
      )

    // Sewing Factory 2F -> 3F Interior Staircase (along interior East wall, rises South -> North NEG_Z)
    buildCleanInteriorStaircase(
      minX = sewMaxX - 2.25f,
      maxX = sewMaxX - 0.55f,
      minZ = buildingZ - 3.6f,
      maxZ = buildingZ + 1.2f,
      baseY = sew2fY,
      topY = sew3fY,
      rampAxis = RampAxis.NEG_Z,
      treadColor = stairTreadColor,
      tag = "Sewing Factory 2F-3F Stairs",
      staticBoxes = staticBoxes,
      walkableFloors = walkableFloors,
    )

    // Sewing Factory 3F Upper Deck (pure collision floor aligned to GLB 3F roof slab; open stairwell above 2F->3F stairs)
    walkableFloors +=
      WalkableFloorSpec(
        minX = sewMinX + 0.45f,
        minZ = sewMinZ + 0.45f,
        maxX = sewMaxX - 0.45f,
        maxZ = buildingZ - 3.55f,
        baseElevationY = sew3fY,
        tag = "Sewing Factory 3F Floor",
      )
    walkableFloors +=
      WalkableFloorSpec(
        minX = sewMinX + 0.45f,
        minZ = buildingZ - 3.55f,
        maxX = sewMaxX - 2.25f,
        maxZ = sewMaxZ - 0.45f,
        baseElevationY = sew3fY,
        tag = "Sewing Factory 3F Floor",
      )

    // =========================================================================
    // 5. ABANDONED FACTORY — EXACT GLB FOOTPRINT (Main Hall + West Annex)
    //    No added props/doors/decks; only real wall colliders, doorway gates & interior stairs.
    // =========================================================================
    val abMinX = abandonedX - 14.8f
    val abMaxX = abandonedX + 14.8f
    val abMinZ = buildingZ - 5.5f
    val abMidZ = buildingZ + 1.8f
    val abAnnexMaxZ = buildingZ + 5.5f
    val abAnnexSplitX = abandonedX - 5.4f
    val abH = 5.8f
    val ab2fY = 3.39f // Matches GLB 2nd floor slab (0.14 + 3.25m)

    // FIRST Abandoned Factory collider MUST be solid North Wall
    aabbs += AabbCollider(abMinX, abMinZ, abMaxX, abMinZ + wallT, minY = 0f, maxY = abH, tag = "Abandoned Factory")

    // Main Hall South Wall (gap: abandonedX + 2.4f .. abandonedX + 5.6f)
    aabbs += AabbCollider(abAnnexSplitX, abMidZ - wallT, abandonedX + 2.4f, abMidZ, minY = 0f, maxY = abH, tag = "Abandoned Factory")
    aabbs += AabbCollider(abandonedX + 5.6f, abMidZ - wallT, abMaxX, abMidZ, minY = 0f, maxY = abH, tag = "Abandoned Factory")

    // East Loading Bay Wall (gap: buildingZ - 3.0f .. buildingZ - 0.2f)
    aabbs += AabbCollider(abMaxX - wallT, abMinZ, abMaxX, buildingZ - 3.0f, minY = 0f, maxY = abH, tag = "Abandoned Factory")
    aabbs += AabbCollider(abMaxX - wallT, buildingZ - 0.2f, abMaxX, abMidZ, minY = 0f, maxY = abH, tag = "Abandoned Factory")

    // West Outer Wall spanning Main Hall + West Annex (gap: buildingZ - 3.2f .. buildingZ - 0.4f)
    aabbs += AabbCollider(abMinX, abMinZ, abMinX + wallT, buildingZ - 3.2f, minY = 0f, maxY = abH, tag = "Abandoned Factory")
    aabbs += AabbCollider(abMinX, buildingZ - 0.4f, abMinX + wallT, abAnnexMaxZ, minY = 0f, maxY = abH, tag = "Abandoned Factory")

    // West Annex South Front Wall (gap: abandonedX - 11.4f .. abandonedX - 8.4f)
    aabbs += AabbCollider(abMinX, abAnnexMaxZ - wallT, abandonedX - 11.4f, abAnnexMaxZ, minY = 0f, maxY = abH, tag = "Abandoned Factory")
    aabbs += AabbCollider(abandonedX - 8.4f, abAnnexMaxZ - wallT, abAnnexSplitX, abAnnexMaxZ, minY = 0f, maxY = abH, tag = "Abandoned Factory")

    // West Annex East Wall (exterior jog between main hall south wall & annex south wall)
    aabbs += AabbCollider(abAnnexSplitX - wallT, abMidZ, abAnnexSplitX, abAnnexMaxZ, minY = 0f, maxY = abH, tag = "Abandoned Factory")

    // Openable doorway gates aligned strictly to the real Abandoned Factory GLB openings
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "abandoned_door_main",
        buildingTag = "Abandoned Factory",
        label = "FACTORY MAIN DOOR",
        hingeX = abandonedX + 2.45f,
        hingeY = 0.14f,
        hingeZ = abMidZ - 0.22f,
        width = 3.1f,
        height = 2.65f,
        closedYawDeg = 0f,
        openYawDeg = 96f,
      )
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "abandoned_door_annex",
        buildingTag = "Abandoned Factory",
        label = "ANNEX FRONT DOOR",
        hingeX = abandonedX - 11.35f,
        hingeY = 0.14f,
        hingeZ = abAnnexMaxZ - 0.22f,
        width = 2.9f,
        height = 2.65f,
        closedYawDeg = 0f,
        openYawDeg = 96f,
      )
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "abandoned_door_east",
        buildingTag = "Abandoned Factory",
        label = "FACTORY EAST DOOR",
        hingeX = abMaxX - 0.22f,
        hingeY = 0.14f,
        hingeZ = buildingZ - 2.95f,
        width = 2.7f,
        height = 2.65f,
        closedYawDeg = -90f,
        openYawDeg = -186f,
      )
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "abandoned_door_west",
        buildingTag = "Abandoned Factory",
        label = "FACTORY WEST DOOR",
        hingeX = abMinX + 0.22f,
        hingeY = 0.14f,
        hingeZ = buildingZ - 3.15f,
        width = 2.7f,
        height = 2.65f,
        closedYawDeg = -90f,
        openYawDeg = 6f,
      )

    // Abandoned Factory 1F -> 2F Interior Staircase (East interior, rises East -> West NEG_X)
    buildCleanInteriorStaircase(
      minX = abandonedX + 6.4f,
      maxX = abandonedX + 12.2f,
      minZ = buildingZ - 4.7f,
      maxZ = buildingZ - 2.5f,
      baseY = 0.14f,
      topY = ab2fY,
      rampAxis = RampAxis.NEG_X,
      treadColor = stairTreadColor,
      tag = "Abandoned Factory 1F-2F Stairs",
      staticBoxes = staticBoxes,
      walkableFloors = walkableFloors,
    )

    // Abandoned Factory 2F Walkable Floors (pure collision floors aligned to GLB 2F level; open stairwell East of +6.45f)
    walkableFloors +=
      WalkableFloorSpec(
        minX = abandonedX - 14.2f,
        minZ = buildingZ - 4.9f,
        maxX = abandonedX + 6.45f,
        maxZ = buildingZ + 1.2f,
        baseElevationY = ab2fY,
        tag = "Abandoned Factory 2F Gallery",
      )
    walkableFloors +=
      WalkableFloorSpec(
        minX = abandonedX - 14.2f,
        minZ = buildingZ + 1.2f,
        maxX = abandonedX - 5.9f,
        maxZ = buildingZ + 4.9f,
        baseElevationY = ab2fY,
        tag = "Abandoned Factory 2F Armory",
      )

    // 6. Industrial Yard Floodlights along road edge
    val betweenX = (sewMaxX + abMinX) * 0.5f
    val lampColor = floatArrayOf(1.0f, 0.86f, 0.56f)
    streetLights += StreetLightSpec(sewingX - 8.5f, roadZ + 4.0f, 180f, lampColor)
    streetLights += StreetLightSpec(betweenX, roadZ + 4.0f, 180f, lampColor)
    streetLights += StreetLightSpec(abandonedX + 9.5f, roadZ + 4.0f, 180f, lampColor)
    streetLights += StreetLightSpec(betweenX, courtyardMinZ + 1.6f, 0f, lampColor)

    // 7. Perimeter shade trees framing the industrial complex outside the concrete yard
    trees += TreeSpec(courtyardMinX - 4.2f, buildingZ - 5.5f, 8.8f, 18f, TreeKind.TROPICAL_SHADE)
    trees += TreeSpec(courtyardMinX - 4.0f, buildingZ + 8.5f, 8.2f, 64f, TreeKind.TROPICAL_SHADE)
    trees += TreeSpec(courtyardMaxX + 4.2f, buildingZ - 4.5f, 9.0f, 112f, TreeKind.TROPICAL_SHADE)
    trees += TreeSpec(courtyardMaxX + 4.4f, buildingZ + 9.0f, 8.5f, 154f, TreeKind.TROPICAL_SHADE)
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
    val steps = 12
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

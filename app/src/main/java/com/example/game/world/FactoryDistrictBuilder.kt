package com.example.game.world

import com.example.game.math.AabbCollider
import com.example.game.math.CircleCollider

/**
 * Playable Industrial Factory District built from two real 3D architectural `.GLB` complexes:
 * - `sewing_factory.glb` (Sewing Factory — enterable 3-level industrial hall with 5 openable doors,
 *   interior staircases to 2F Mezzanine + 2F Supervisor Office + 3F Sniper Catwalk)
 * - `abandoned_factory.glb` (Abandoned Factory — enterable 2-level warehouse & West Annex with
 *   5 openable doors, interior staircase to 2F Catwalk Gallery + 2F Armory Vault)
 *
 * Both factories feature hollow perimeter wall colliders with wide doorway gaps, interactive
 * hinged doors, walkable interior upper floors/ramps, safety guardrails, interior lighting,
 * tactical crate cover, and rich loot on both ground and upper floors.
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
    val crateWood = floatArrayOf(0.56f, 0.42f, 0.26f)
    val crateOlive = floatArrayOf(0.30f, 0.38f, 0.28f)
    val barrelRed = floatArrayOf(0.76f, 0.20f, 0.18f)
    val barrelBlue = floatArrayOf(0.18f, 0.44f, 0.68f)
    val rustSteel = floatArrayOf(0.36f, 0.34f, 0.33f)
    val concreteCurb = floatArrayOf(0.62f, 0.63f, 0.64f)
    val upperDeckSteel = floatArrayOf(0.34f, 0.38f, 0.43f)
    val stairTreadColor = floatArrayOf(0.48f, 0.50f, 0.54f)
    val interiorFloorTile = floatArrayOf(0.38f, 0.41f, 0.44f)
    val officeWallColor = floatArrayOf(0.54f, 0.56f, 0.58f)
    val ceilingLampColor = floatArrayOf(1.0f, 0.94f, 0.78f)
    val wallT = 0.55f

    // 1. Wide flat concrete factory yard pad + walkable floor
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

    // 2. Service road apron running cleanly along the front (south side) of both factories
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

    // 3. Real 3D .GLB Architectural Models (exact GLB materials + embedded textures)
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
    // 4. SEWING FACTORY — ENTERABLE HOLLOW WALLS, 5 OPENABLE DOORS, 2F & 3F
    // =========================================================================
    val sewMinX = sewingX - 10.6f
    val sewMaxX = sewingX + 10.6f
    val sewMinZ = buildingZ - 7.9f
    val sewMaxZ = buildingZ + 7.9f
    val sewH = 8.4f
    val sew2fY = 3.54f
    val sew3fY = 6.74f

    // FIRST Sewing Factory collider MUST be solid West Wall (mid-Z = buildingZ + 3.45f)
    aabbs += AabbCollider(sewMinX, buildingZ - 1.0f, sewMinX + wallT, sewMaxZ, minY = 0f, maxY = sewH, tag = "Sewing Factory")
    // West Wall north of West Side Doorway (gap: buildingZ - 4.0f .. buildingZ - 1.0f)
    aabbs += AabbCollider(sewMinX, sewMinZ, sewMinX + wallT, buildingZ - 4.0f, minY = 0f, maxY = sewH, tag = "Sewing Factory")

    // South Main Entrance Wall (gap: sewingX - 1.6f .. sewingX + 1.6f)
    aabbs += AabbCollider(sewMinX, sewMaxZ - wallT, sewingX - 1.6f, sewMaxZ, minY = 0f, maxY = sewH, tag = "Sewing Factory")
    aabbs += AabbCollider(sewingX + 1.6f, sewMaxZ - wallT, sewMaxX, sewMaxZ, minY = 0f, maxY = sewH, tag = "Sewing Factory")

    // North Back Wall (gap: sewingX - 1.5f .. sewingX + 1.5f)
    aabbs += AabbCollider(sewMinX, sewMinZ, sewingX - 1.5f, sewMinZ + wallT, minY = 0f, maxY = sewH, tag = "Sewing Factory")
    aabbs += AabbCollider(sewingX + 1.5f, sewMinZ, sewMaxX, sewMinZ + wallT, minY = 0f, maxY = sewH, tag = "Sewing Factory")

    // East Loading Bay Wall (gap: buildingZ - 1.5f .. buildingZ + 1.5f)
    aabbs += AabbCollider(sewMaxX - wallT, sewMinZ, sewMaxX, buildingZ - 1.5f, minY = 0f, maxY = sewH, tag = "Sewing Factory")
    aabbs += AabbCollider(sewMaxX - wallT, buildingZ + 1.5f, sewMaxX, sewMaxZ, minY = 0f, maxY = sewH, tag = "Sewing Factory")

    // 5 Interactive Openable Doors in Sewing Factory (4 exterior + 1 on 2F Office)
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "sewing_door_south",
        buildingTag = "Sewing Factory",
        label = "SEWING MAIN DOOR",
        hingeX = sewingX - 1.55f,
        hingeY = 0.14f,
        hingeZ = sewMaxZ - 0.28f,
        width = 3.1f,
        height = 2.7f,
        closedYawDeg = 0f,
        openYawDeg = 96f,
        doorColor = floatArrayOf(0.22f, 0.36f, 0.48f),
        frameColor = hazardYellow,
      )
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "sewing_door_east",
        buildingTag = "Sewing Factory",
        label = "SEWING EAST DOOR",
        hingeX = sewMaxX - 0.28f,
        hingeY = 0.14f,
        hingeZ = buildingZ - 1.45f,
        width = 2.9f,
        height = 2.7f,
        closedYawDeg = -90f,
        openYawDeg = -186f,
        doorColor = floatArrayOf(0.26f, 0.34f, 0.42f),
        frameColor = hazardYellow,
      )
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "sewing_door_west",
        buildingTag = "Sewing Factory",
        label = "SEWING WEST DOOR",
        hingeX = sewMinX + 0.28f,
        hingeY = 0.14f,
        hingeZ = buildingZ - 3.95f,
        width = 2.9f,
        height = 2.7f,
        closedYawDeg = -90f,
        openYawDeg = 6f,
        doorColor = floatArrayOf(0.26f, 0.34f, 0.42f),
        frameColor = hazardYellow,
      )
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "sewing_door_north",
        buildingTag = "Sewing Factory",
        label = "SEWING BACK DOOR",
        hingeX = sewingX - 1.45f,
        hingeY = 0.14f,
        hingeZ = sewMinZ + 0.28f,
        width = 2.9f,
        height = 2.7f,
        closedYawDeg = 0f,
        openYawDeg = -96f,
        doorColor = floatArrayOf(0.26f, 0.34f, 0.42f),
        frameColor = hazardYellow,
      )
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "sewing_door_2f_office",
        buildingTag = "Sewing Factory",
        label = "2F OFFICE DOOR",
        hingeX = sewingX + 3.2f,
        hingeY = sew2fY,
        hingeZ = buildingZ + 1.5f,
        width = 2.3f,
        height = 2.55f,
        closedYawDeg = -90f,
        openYawDeg = -186f,
        doorColor = floatArrayOf(0.46f, 0.32f, 0.22f),
        frameColor = floatArrayOf(0.92f, 0.78f, 0.30f),
      )

    // Sewing Factory 1F Interior concrete polish + central steel pillars + tactical crates
    staticBoxes +=
      PropBoxSpec(
        cx = sewingX,
        cy = 0.155f,
        cz = buildingZ,
        sx = 19.8f,
        sy = 0.028f,
        sz = 14.4f,
        color = interiorFloorTile,
        surface = MaterialSurface.STUCCO,
        roughness = 0.80f,
      )
    for ((px, pz) in listOf(
      Pair(sewingX - 3.8f, buildingZ + 0.2f),
      Pair(sewingX + 3.2f, buildingZ - 3.0f),
      Pair(sewingX + 3.2f, buildingZ + 4.4f),
    )) {
      staticBoxes +=
        PropBoxSpec(
          cx = px,
          cy = 1.73f,
          cz = pz,
          sx = 0.48f,
          sy = 3.12f,
          sz = 0.48f,
          color = rustSteel,
          surface = MaterialSurface.SLATE,
          metallic = 0.55f,
          roughness = 0.45f,
        )
    }
    // 1F interior cover crates inside Sewing Factory (seated cleanly on top of 1F floor tile)
    for ((kx, kz, col) in listOf(
      Triple(sewingX - 5.2f, buildingZ + 3.4f, crateWood),
      Triple(sewingX + 5.8f, buildingZ + 3.8f, crateOlive),
      Triple(sewingX + 5.8f, buildingZ - 4.2f, crateWood),
    )) {
      staticBoxes += PropBoxSpec(kx, 0.775f, kz, 1.5f, 1.2f, 1.5f, col, MaterialSurface.WOOD, roughness = 0.78f)
      aabbs += AabbCollider(kx - 0.75f, kz - 0.75f, kx + 0.75f, kz + 0.75f, minY = 0f, maxY = 1.38f, tag = "Sewing Interior Crate")
    }

    // Sewing Factory 1F -> 2F Interior Staircase (North-West side, rises West -> East POS_X)
    buildInteriorStaircase(
      minX = sewingX - 8.8f,
      maxX = sewingX - 3.4f,
      minZ = buildingZ - 6.8f,
      maxZ = buildingZ - 4.4f,
      baseY = 0.14f,
      topY = sew2fY,
      rampAxis = RampAxis.POS_X,
      treadColor = stairTreadColor,
      railColor = hazardYellow,
      tag = "Sewing Factory 1F-2F Stairs",
      staticBoxes = staticBoxes,
      walkableFloors = walkableFloors,
    )

    // Sewing Factory 2F Mezzanine Deck (East main floor + SW overlook balcony)
    addWalkableDeck(
      minX = sewingX - 3.5f,
      maxX = sewingX + 9.9f,
      minZ = buildingZ - 7.2f,
      maxZ = buildingZ + 7.2f,
      floorY = sew2fY,
      slabColor = upperDeckSteel,
      tag = "Sewing Factory 2F Floor",
      staticBoxes = staticBoxes,
      walkableFloors = walkableFloors,
    )
    addWalkableDeck(
      minX = sewingX - 9.9f,
      maxX = sewingX - 3.5f,
      minZ = buildingZ + 0.4f,
      maxZ = buildingZ + 7.2f,
      floorY = sew2fY,
      slabColor = upperDeckSteel,
      tag = "Sewing Factory 2F Balcony",
      staticBoxes = staticBoxes,
      walkableFloors = walkableFloors,
    )
    // 2F Mezzanine safety railings overlooking the 1F atrium (non-overlapping corner)
    staticBoxes += PropBoxSpec(sewingX - 3.5f, sew2fY + 0.55f, buildingZ - 1.95f, 0.14f, 1.05f, 4.35f, hazardYellow, MaterialSurface.SLATE, metallic = 0.4f, roughness = 0.42f)
    staticBoxes += PropBoxSpec(sewingX - 6.7f, sew2fY + 0.55f, buildingZ + 0.48f, 6.2f, 1.05f, 0.14f, hazardYellow, MaterialSurface.SLATE, metallic = 0.4f, roughness = 0.42f)

    // 2F Supervisor Office Partition Walls (SE corner, non-overlapping join, entrance via sewing_door_2f_office)
    staticBoxes += PropBoxSpec(sewingX + 6.64f, sew2fY + 1.4f, buildingZ + 0.6f, 6.52f, 2.8f, 0.28f, officeWallColor, MaterialSurface.STUCCO, roughness = 0.72f)
    staticBoxes += PropBoxSpec(sewingX + 3.2f, sew2fY + 1.4f, buildingZ + 1.12f, 0.28f, 2.8f, 0.76f, officeWallColor, MaterialSurface.STUCCO, roughness = 0.72f)
    staticBoxes += PropBoxSpec(sewingX + 3.2f, sew2fY + 1.4f, buildingZ + 5.5f, 0.28f, 2.8f, 3.36f, officeWallColor, MaterialSurface.STUCCO, roughness = 0.72f)
    aabbs += AabbCollider(sewingX + 3.2f, buildingZ + 0.46f, sewingX + 9.9f, buildingZ + 0.74f, minY = sew2fY, maxY = sew2fY + 2.8f, tag = "Sewing 2F Office Wall")
    aabbs += AabbCollider(sewingX + 3.06f, buildingZ + 0.6f, sewingX + 3.34f, buildingZ + 1.5f, minY = sew2fY, maxY = sew2fY + 2.8f, tag = "Sewing 2F Office Wall")
    aabbs += AabbCollider(sewingX + 3.06f, buildingZ + 3.85f, sewingX + 3.34f, buildingZ + 7.2f, minY = sew2fY, maxY = sew2fY + 2.8f, tag = "Sewing 2F Office Wall")

    // Sewing Factory 2F -> 3F Upper Catwalk Staircase (East side, rises South -> North NEG_Z)
    buildInteriorStaircase(
      minX = sewingX + 6.9f,
      maxX = sewingX + 9.4f,
      minZ = buildingZ - 4.4f,
      maxZ = buildingZ + 0.1f,
      baseY = sew2fY,
      topY = sew3fY,
      rampAxis = RampAxis.NEG_Z,
      treadColor = stairTreadColor,
      railColor = hazardYellow,
      tag = "Sewing Factory 2F-3F Stairs",
      staticBoxes = staticBoxes,
      walkableFloors = walkableFloors,
    )
    // Sewing Factory 3F Upper Sniper Catwalk Deck
    addWalkableDeck(
      minX = sewingX - 8.8f,
      maxX = sewingX + 9.6f,
      minZ = buildingZ - 7.1f,
      maxZ = buildingZ - 4.3f,
      floorY = sew3fY,
      slabColor = upperDeckSteel,
      tag = "Sewing Factory 3F Catwalk",
      staticBoxes = staticBoxes,
      walkableFloors = walkableFloors,
    )
    staticBoxes += PropBoxSpec(sewingX - 1.0f, sew3fY + 0.55f, buildingZ - 4.35f, 15.6f, 1.05f, 0.14f, hazardYellow, MaterialSurface.SLATE, metallic = 0.4f, roughness = 0.42f)

    // Sewing Factory interior ceiling light fixtures (1F & 2F)
    for (lx in listOf(sewingX - 4.8f, sewingX + 1.2f, sewingX + 6.4f)) {
      staticBoxes += PropBoxSpec(lx, sew2fY - 0.16f, buildingZ + 2.4f, 1.8f, 0.12f, 0.36f, ceilingLampColor, MaterialSurface.EMISSIVE, emissive = 0.72f)
      staticBoxes += PropBoxSpec(lx, sew3fY - 0.16f, buildingZ - 1.2f, 1.8f, 0.12f, 0.36f, ceilingLampColor, MaterialSurface.EMISSIVE, emissive = 0.68f)
    }

    // =========================================================================
    // 5. ABANDONED FACTORY — ENTERABLE HOLLOW WALLS, 5 OPENABLE DOORS & 2F
    // =========================================================================
    val abMinX = abandonedX - 14.8f
    val abMaxX = abandonedX + 14.8f
    val abMinZ = buildingZ - 5.5f
    val abMidZ = buildingZ + 1.8f
    val abAnnexMaxZ = buildingZ + 5.5f
    val abAnnexSplitX = abandonedX - 5.4f
    val abH = 6.2f
    val ab2fY = 3.34f

    // FIRST Abandoned Factory collider MUST be solid North Wall
    aabbs += AabbCollider(abMinX, abMinZ, abMaxX, abMinZ + wallT, minY = 0f, maxY = abH, tag = "Abandoned Factory")

    // Main Hall South Wall (from Annex Split X to East Wall, gap: abandonedX + 2.4f .. abandonedX + 5.6f)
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

    // 5 Interactive Openable Doors in Abandoned Factory (4 exterior + 1 on 2F Armory Vault)
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "abandoned_door_main",
        buildingTag = "Abandoned Factory",
        label = "FACTORY MAIN DOOR",
        hingeX = abandonedX + 2.45f,
        hingeY = 0.14f,
        hingeZ = abMidZ - 0.28f,
        width = 3.1f,
        height = 2.7f,
        closedYawDeg = 0f,
        openYawDeg = 96f,
        doorColor = floatArrayOf(0.34f, 0.30f, 0.26f),
        frameColor = hazardYellow,
      )
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "abandoned_door_annex",
        buildingTag = "Abandoned Factory",
        label = "ANNEX FRONT DOOR",
        hingeX = abandonedX - 11.35f,
        hingeY = 0.14f,
        hingeZ = abAnnexMaxZ - 0.28f,
        width = 2.9f,
        height = 2.7f,
        closedYawDeg = 0f,
        openYawDeg = 96f,
        doorColor = floatArrayOf(0.32f, 0.34f, 0.30f),
        frameColor = hazardYellow,
      )
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "abandoned_door_east",
        buildingTag = "Abandoned Factory",
        label = "FACTORY EAST DOOR",
        hingeX = abMaxX - 0.28f,
        hingeY = 0.14f,
        hingeZ = buildingZ - 2.95f,
        width = 2.7f,
        height = 2.7f,
        closedYawDeg = -90f,
        openYawDeg = -186f,
        doorColor = floatArrayOf(0.34f, 0.30f, 0.26f),
        frameColor = hazardYellow,
      )
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "abandoned_door_west",
        buildingTag = "Abandoned Factory",
        label = "FACTORY WEST DOOR",
        hingeX = abMinX + 0.28f,
        hingeY = 0.14f,
        hingeZ = buildingZ - 3.15f,
        width = 2.7f,
        height = 2.7f,
        closedYawDeg = -90f,
        openYawDeg = 6f,
        doorColor = floatArrayOf(0.34f, 0.30f, 0.26f),
        frameColor = hazardYellow,
      )
    interactiveDoors +=
      InteractiveDoorSpec(
        id = "abandoned_door_2f_vault",
        buildingTag = "Abandoned Factory",
        label = "2F ARMORY DOOR",
        hingeX = abandonedX - 11.0f,
        hingeY = ab2fY,
        hingeZ = buildingZ + 1.0f,
        width = 2.3f,
        height = 2.5f,
        closedYawDeg = 0f,
        openYawDeg = -96f,
        doorColor = floatArrayOf(0.46f, 0.22f, 0.18f),
        frameColor = floatArrayOf(0.95f, 0.72f, 0.20f),
      )

    // Abandoned Factory 1F interior concrete polish + tactical crates
    staticBoxes +=
      PropBoxSpec(
        cx = abandonedX,
        cy = 0.155f,
        cz = buildingZ - 1.85f,
        sx = 28.4f,
        sy = 0.028f,
        sz = 6.4f,
        color = interiorFloorTile,
        surface = MaterialSurface.STUCCO,
        roughness = 0.84f,
      )
    for ((kx, kz, col) in listOf(
      Triple(abandonedX - 2.5f, buildingZ - 2.2f, crateOlive),
      Triple(abandonedX + 9.2f, buildingZ - 0.5f, crateWood),
      Triple(abandonedX - 9.8f, buildingZ + 2.6f, crateWood),
    )) {
      staticBoxes += PropBoxSpec(kx, 0.775f, kz, 1.5f, 1.2f, 1.5f, col, MaterialSurface.WOOD, roughness = 0.78f)
      aabbs += AabbCollider(kx - 0.75f, kz - 0.75f, kx + 0.75f, kz + 0.75f, minY = 0f, maxY = 1.38f, tag = "Abandoned Interior Crate")
    }

    // Abandoned Factory 1F -> 2F Interior Staircase (East interior, rises East -> West NEG_X)
    buildInteriorStaircase(
      minX = abandonedX + 6.2f,
      maxX = abandonedX + 11.8f,
      minZ = buildingZ - 4.7f,
      maxZ = buildingZ - 2.5f,
      baseY = 0.14f,
      topY = ab2fY,
      rampAxis = RampAxis.NEG_X,
      treadColor = stairTreadColor,
      railColor = hazardYellow,
      tag = "Abandoned Factory 1F-2F Stairs",
      staticBoxes = staticBoxes,
      walkableFloors = walkableFloors,
    )

    // Abandoned Factory 2F Mezzanine Gallery + 2F West Annex Armory Vault
    addWalkableDeck(
      minX = abandonedX - 14.0f,
      maxX = abandonedX + 6.3f,
      minZ = buildingZ - 4.8f,
      maxZ = buildingZ + 1.0f,
      floorY = ab2fY,
      slabColor = upperDeckSteel,
      tag = "Abandoned Factory 2F Gallery",
      staticBoxes = staticBoxes,
      walkableFloors = walkableFloors,
    )
    addWalkableDeck(
      minX = abandonedX - 14.0f,
      maxX = abandonedX - 5.9f,
      minZ = buildingZ + 1.0f,
      maxZ = buildingZ + 4.8f,
      floorY = ab2fY,
      slabColor = upperDeckSteel,
      tag = "Abandoned Factory 2F Armory",
      staticBoxes = staticBoxes,
      walkableFloors = walkableFloors,
    )
    // 2F Gallery safety railing overlooking East loading bay
    staticBoxes += PropBoxSpec(abandonedX + 6.25f, ab2fY + 0.55f, buildingZ - 0.7f, 0.14f, 1.05f, 3.4f, hazardYellow, MaterialSurface.SLATE, metallic = 0.4f, roughness = 0.42f)

    // 2F Armory Vault partition wall along z = buildingZ + 1.0f (doorway at abandonedX - 11.0f .. -8.7f)
    staticBoxes += PropBoxSpec(abandonedX - 12.5f, ab2fY + 1.3f, buildingZ + 1.0f, 3.0f, 2.6f, 0.28f, officeWallColor, MaterialSurface.STUCCO, roughness = 0.74f)
    staticBoxes += PropBoxSpec(abandonedX - 7.3f, ab2fY + 1.3f, buildingZ + 1.0f, 2.8f, 2.6f, 0.28f, officeWallColor, MaterialSurface.STUCCO, roughness = 0.74f)
    aabbs += AabbCollider(abandonedX - 14.0f, buildingZ + 0.86f, abandonedX - 11.0f, buildingZ + 1.14f, minY = ab2fY, maxY = ab2fY + 2.6f, tag = "Abandoned 2F Armory Wall")
    aabbs += AabbCollider(abandonedX - 8.65f, buildingZ + 0.86f, abandonedX - 5.9f, buildingZ + 1.14f, minY = ab2fY, maxY = ab2fY + 2.6f, tag = "Abandoned 2F Armory Wall")

    // Abandoned Factory interior ceiling light fixtures
    for (lx in listOf(abandonedX - 9.5f, abandonedX - 1.0f, abandonedX + 7.5f)) {
      staticBoxes += PropBoxSpec(lx, ab2fY - 0.16f, buildingZ - 1.8f, 2.0f, 0.12f, 0.36f, ceilingLampColor, MaterialSurface.EMISSIVE, emissive = 0.68f)
    }

    // 6. Tactically placed courtyard cargo crates & industrial drums between the two factories
    val betweenX = (sewingX + 10.6f + abandonedX - 14.8f) * 0.5f
    val cratePositions =
      listOf(
        Triple(betweenX - 1.2f, buildingZ + 2.2f, crateWood),
        Triple(betweenX + 1.4f, buildingZ + 2.2f, crateOlive),
        Triple(betweenX, buildingZ - 2.6f, crateWood),
        Triple(sewingX - 12.6f, buildingZ + 5.2f, crateOlive),
        Triple(abandonedX + 15.8f, buildingZ + 1.6f, crateWood),
      )
    for ((cx, cz, col) in cratePositions) {
      staticBoxes +=
        PropBoxSpec(
          cx = cx,
          cy = 0.89f,
          cz = cz,
          sx = 1.8f,
          sy = 1.5f,
          sz = 1.8f,
          color = col,
          surface = MaterialSurface.WOOD,
          roughness = 0.78f,
        )
      aabbs += AabbCollider(cx - 0.9f, cz - 0.9f, cx + 0.9f, cz + 0.9f, minY = 0f, maxY = 1.64f, tag = "Factory Crate")
    }

    val barrelPositions =
      listOf(
        Triple(betweenX - 1.8f, buildingZ - 0.4f, barrelRed),
        Triple(betweenX - 0.7f, buildingZ - 0.9f, barrelBlue),
        Triple(abandonedX - 1.8f, buildingZ + 4.8f, barrelRed),
        Triple(abandonedX - 0.7f, buildingZ + 5.2f, barrelRed),
      )
    for ((bx, bz, col) in barrelPositions) {
      staticCylinders +=
        PropCylinderSpec(
          cx = bx,
          cy = 0.68f,
          cz = bz,
          radius = 0.42f,
          height = 1.08f,
          color = col,
          surface = MaterialSurface.SLATE,
          metallic = 0.58f,
          roughness = 0.36f,
        )
      circles += CircleCollider(bx, bz, 0.46f, tag = "Industrial Drum", minY = 0f, maxY = 1.22f)
    }

    // 7. Low industrial perimeter curb posts along the north & side edges (leaves front wide open)
    val postPositions =
      listOf(
        Pair(courtyardMinX + 0.8f, courtyardMinZ + 0.8f),
        Pair(courtyardCx, courtyardMinZ + 0.8f),
        Pair(courtyardMaxX - 0.8f, courtyardMinZ + 0.8f),
        Pair(courtyardMinX + 0.8f, courtyardMaxZ - 0.8f),
        Pair(courtyardMaxX - 0.8f, courtyardMaxZ - 0.8f),
      )
    for ((px, pz) in postPositions) {
      staticBoxes +=
        PropBoxSpec(
          cx = px,
          cy = 0.68f,
          cz = pz,
          sx = 0.75f,
          sy = 1.0f,
          sz = 0.75f,
          color = concreteCurb,
          surface = MaterialSurface.STUCCO,
          roughness = 0.85f,
        )
      staticBoxes +=
        PropBoxSpec(
          cx = px,
          cy = 1.25f,
          cz = pz,
          sx = 0.82f,
          sy = 0.14f,
          sz = 0.82f,
          color = rustSteel,
          surface = MaterialSurface.SLATE,
          metallic = 0.45f,
          roughness = 0.55f,
        )
    }

    // 8. Industrial Yard Floodlights (warm sodium glow at dusk/night)
    val lampColor = floatArrayOf(1.0f, 0.86f, 0.56f)
    streetLights += StreetLightSpec(sewingX - 8.5f, roadZ + 4.0f, 180f, lampColor)
    streetLights += StreetLightSpec(betweenX, roadZ + 4.0f, 180f, lampColor)
    streetLights += StreetLightSpec(abandonedX + 9.5f, roadZ + 4.0f, 180f, lampColor)
    streetLights += StreetLightSpec(betweenX, courtyardMinZ + 1.6f, 0f, lampColor)

    // 9. Perimeter shade trees framing the industrial complex outside the concrete yard
    trees += TreeSpec(courtyardMinX - 4.2f, buildingZ - 5.5f, 8.8f, 18f, TreeKind.TROPICAL_SHADE)
    trees += TreeSpec(courtyardMinX - 4.0f, buildingZ + 8.5f, 8.2f, 64f, TreeKind.TROPICAL_SHADE)
    trees += TreeSpec(courtyardMaxX + 4.2f, buildingZ - 4.5f, 9.0f, 112f, TreeKind.TROPICAL_SHADE)
    trees += TreeSpec(courtyardMaxX + 4.4f, buildingZ + 9.0f, 8.5f, 154f, TreeKind.TROPICAL_SHADE)
  }

  private fun addWalkableDeck(
    minX: Float,
    maxX: Float,
    minZ: Float,
    maxZ: Float,
    floorY: Float,
    slabColor: FloatArray,
    tag: String,
    staticBoxes: MutableList<PropBoxSpec>,
    walkableFloors: MutableList<WalkableFloorSpec>,
  ) {
    val slabT = 0.24f
    staticBoxes +=
      PropBoxSpec(
        cx = (minX + maxX) * 0.5f,
        cy = floorY - slabT * 0.5f,
        cz = (minZ + maxZ) * 0.5f,
        sx = maxX - minX,
        sy = slabT,
        sz = maxZ - minZ,
        color = slabColor,
        surface = MaterialSurface.SLATE,
        metallic = 0.35f,
        roughness = 0.55f,
      )
    walkableFloors +=
      WalkableFloorSpec(
        minX = minX,
        minZ = minZ,
        maxX = maxX,
        maxZ = maxZ,
        baseElevationY = floorY,
        tag = tag,
      )
  }

  private fun buildInteriorStaircase(
    minX: Float,
    maxX: Float,
    minZ: Float,
    maxZ: Float,
    baseY: Float,
    topY: Float,
    rampAxis: RampAxis,
    treadColor: FloatArray,
    railColor: FloatArray,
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
    val steps = 14
    val visualBaseY = baseY + 0.035f
    val rise = (topY - visualBaseY) / steps
    val spanX = (maxX - minX - 0.24f).coerceAtLeast(0.5f)
    val spanZ = (maxZ - minZ - 0.24f).coerceAtLeast(0.5f)
    val startXPos = minX + 0.06f
    val startXNeg = maxX - 0.06f
    val startZPos = minZ + 0.06f
    val startZNeg = maxZ - 0.06f
    for (i in 0 until steps) {
      val frac = (i + 0.5f) / steps
      val stepTopY = visualBaseY + (i + 1) * rise - 0.02f
      val stepH = (rise * 0.90f).coerceAtLeast(0.08f)
      val stepCy = stepTopY - stepH * 0.5f
      when (rampAxis) {
        RampAxis.POS_X -> {
          val run = spanX / steps
          val sx = startXPos + frac * spanX
          staticBoxes += PropBoxSpec(sx, stepCy, (minZ + maxZ) * 0.5f, run * 0.94f, stepH, maxZ - minZ - 0.16f, treadColor, MaterialSurface.SLATE, metallic = 0.42f, roughness = 0.52f)
        }
        RampAxis.NEG_X -> {
          val run = spanX / steps
          val sx = startXNeg - frac * spanX
          staticBoxes += PropBoxSpec(sx, stepCy, (minZ + maxZ) * 0.5f, run * 0.94f, stepH, maxZ - minZ - 0.16f, treadColor, MaterialSurface.SLATE, metallic = 0.42f, roughness = 0.52f)
        }
        RampAxis.POS_Z -> {
          val run = spanZ / steps
          val sz = startZPos + frac * spanZ
          staticBoxes += PropBoxSpec((minX + maxX) * 0.5f, stepCy, sz, maxX - minX - 0.16f, stepH, run * 0.94f, treadColor, MaterialSurface.SLATE, metallic = 0.42f, roughness = 0.52f)
        }
        RampAxis.NEG_Z -> {
          val run = spanZ / steps
          val sz = startZNeg - frac * spanZ
          staticBoxes += PropBoxSpec((minX + maxX) * 0.5f, stepCy, sz, maxX - minX - 0.16f, stepH, run * 0.94f, treadColor, MaterialSurface.SLATE, metallic = 0.42f, roughness = 0.52f)
        }
        RampAxis.NONE -> Unit
      }
      if (i == 2 || i == 7 || i == 11) {
        val postY = stepTopY + 0.49f
        if (rampAxis == RampAxis.POS_X || rampAxis == RampAxis.NEG_X) {
          val sx = if (rampAxis == RampAxis.POS_X) startXPos + frac * spanX else startXNeg - frac * spanX
          staticBoxes += PropBoxSpec(sx, postY, maxZ - 0.06f, 0.10f, 0.94f, 0.10f, railColor, MaterialSurface.SLATE, metallic = 0.4f, roughness = 0.4f)
        } else {
          val sz = if (rampAxis == RampAxis.POS_Z) startZPos + frac * spanZ else startZNeg - frac * spanZ
          staticBoxes += PropBoxSpec(minX + 0.06f, postY, sz, 0.10f, 0.94f, 0.10f, railColor, MaterialSurface.SLATE, metallic = 0.4f, roughness = 0.4f)
        }
      }
    }
  }
}

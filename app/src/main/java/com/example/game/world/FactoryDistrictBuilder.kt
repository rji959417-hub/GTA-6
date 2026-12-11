package com.example.game.world

import com.example.game.gl.BuildingGlbGpuModel
import com.example.game.math.AabbCollider
import com.example.game.math.CircleCollider

/**
 * Builds the connected Industrial Factory District featuring the real 3D `.glb`
 * Sewing Factory and Abandoned Factory complexes resting flush on concrete pads
 * alongside safety bollards, industrial silos, cargo containers, trees, streetlamps,
 * and full AABB/Circle solid colliders.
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
  ) {
    val apronConcrete = floatArrayOf(0.68f, 0.67f, 0.65f)
    val safetyYellow = floatArrayOf(0.95f, 0.76f, 0.16f)
    val siloSteel = floatArrayOf(0.46f, 0.50f, 0.54f)
    val rustOrange = floatArrayOf(0.76f, 0.36f, 0.20f)
    val cargoTeal = floatArrayOf(0.18f, 0.54f, 0.58f)
    val crateWood = floatArrayOf(0.66f, 0.50f, 0.30f)

    // 1. Level Concrete Foundation Pads under both Factory Complexes (top y = 0.14f)
    staticBoxes +=
      PropBoxSpec(
        cx = sewingX,
        cy = 0.07f,
        cz = buildingZ,
        sx = 24.4f,
        sy = 0.14f,
        sz = 19.6f,
        color = apronConcrete,
        surface = MaterialSurface.TILE,
        castShadow = false,
      )
    walkableFloors +=
      WalkableFloorSpec(
        minX = sewingX - 12.2f,
        minZ = buildingZ - 9.8f,
        maxX = sewingX + 12.2f,
        maxZ = buildingZ + 9.8f,
        baseElevationY = 0.14f,
        tag = "Sewing Factory Concrete Pad",
      )

    staticBoxes +=
      PropBoxSpec(
        cx = abandonedX,
        cy = 0.07f,
        cz = buildingZ,
        sx = 32.4f,
        sy = 0.14f,
        sz = 14.6f,
        color = apronConcrete,
        surface = MaterialSurface.TILE,
        castShadow = false,
      )
    walkableFloors +=
      WalkableFloorSpec(
        minX = abandonedX - 16.2f,
        minZ = buildingZ - 7.3f,
        maxX = abandonedX + 16.2f,
        maxZ = buildingZ + 7.3f,
        baseElevationY = 0.14f,
        tag = "Abandoned Factory Concrete Pad",
      )

    // 2. Real 3D .GLB Building Landmarks seated flush at y = 0.14f
    glbBuildings +=
      GlbBuildingSpec(
        id = "factory_sewing",
        name = "Sewing Factory",
        assetPath = "/${BuildingGlbGpuModel.SEWING_FACTORY_GLB_ASSET}",
        x = sewingX,
        y = 0.14f,
        z = buildingZ,
        yawDeg = 90f,
        targetMaxHorizontalMeters = 22f,
      )
    aabbs +=
      AabbCollider(
        minX = sewingX - 10.6f,
        minZ = buildingZ - 7.9f,
        maxX = sewingX + 10.6f,
        maxZ = buildingZ + 7.9f,
        minY = 0f,
        maxY = 8.4f,
        tag = "Sewing Factory",
      )

    glbBuildings +=
      GlbBuildingSpec(
        id = "factory_abandoned",
        name = "Abandoned Factory",
        assetPath = "/${BuildingGlbGpuModel.ABANDONED_FACTORY_GLB_ASSET}",
        x = abandonedX,
        y = 0.14f,
        z = buildingZ,
        yawDeg = 0f,
        targetMaxHorizontalMeters = 30f,
      )
    // Two tight AABBs around Abandoned Factory Main Hall + West Wing leaving the front L-courtyard open
    aabbs +=
      AabbCollider(
        minX = abandonedX - 14.8f,
        minZ = buildingZ - 5.5f,
        maxX = abandonedX + 14.8f,
        maxZ = buildingZ + 1.8f,
        minY = 0f,
        maxY = 6.2f,
        tag = "Abandoned Factory",
      )
    aabbs +=
      AabbCollider(
        minX = abandonedX - 14.0f,
        minZ = buildingZ + 1.8f,
        maxX = abandonedX - 5.4f,
        maxZ = buildingZ + 5.5f,
        minY = 0f,
        maxY = 6.2f,
        tag = "Abandoned Factory Annex",
      )

    // 3. Industrial Yard Props: Twin Storage Silos, Shipping Crates, Yellow Safety Bollards, Lamps & Trees
    val siloX = abandonedX + 13.8f
    val siloZ = buildingZ + 4.8f
    staticCylinders += PropCylinderSpec(siloX, 0.14f + 2.6f, siloZ, 1.35f, 5.2f, siloSteel, MaterialSurface.SLATE, metallic = 0.55f)
    staticCylinders += PropCylinderSpec(siloX - 3.0f, 0.14f + 2.1f, siloZ, 1.05f, 4.2f, siloSteel, MaterialSurface.SLATE, metallic = 0.55f)
    circles += CircleCollider(siloX, siloZ, 1.40f, "Factory Storage Silo", minY = 0f, maxY = 5.4f)
    circles += CircleCollider(siloX - 3.0f, siloZ, 1.10f, "Factory Storage Silo", minY = 0f, maxY = 4.4f)

    // Forecourt Shipping Container & Supply Crates seated atop each pad
    val contX = abandonedX + 3.5f
    val contZ = buildingZ + 4.8f
    staticBoxes += PropBoxSpec(contX, 0.14f + 1.25f, contZ, 5.6f, 2.5f, 2.3f, cargoTeal, MaterialSurface.SLATE, yawDeg = 8f, metallic = 0.35f)
    aabbs += AabbCollider(contX - 2.8f, contZ - 1.25f, contX + 2.8f, contZ + 1.25f, 0f, 2.7f, "Factory Cargo Container")

    val crateX = sewingX - 8.2f
    val crateZ = buildingZ + 8.8f
    staticBoxes += PropBoxSpec(crateX, 0.14f + 0.65f, crateZ, 1.5f, 1.3f, 1.5f, crateWood, MaterialSurface.WOOD, yawDeg = 12f)
    aabbs += AabbCollider(crateX - 0.85f, crateZ - 0.85f, crateX + 0.85f, crateZ + 0.85f, 0f, 1.5f, "Factory Supply Crate")

    // Safety Yellow Bollards along South Loading Apron Edge (flush on 0.14f top -> cy = 0.59f, bottom = 0.14f)
    for (bx in listOf(sewingX - 5.5f, sewingX + 5.5f, abandonedX - 10.5f, abandonedX + 0.5f)) {
      val bz = if (bx < (sewingX + abandonedX) * 0.5f) buildingZ + 9.2f else buildingZ + 6.7f
      staticBoxes += PropBoxSpec(bx, 0.59f, bz, 0.36f, 0.90f, 0.36f, safetyYellow, MaterialSurface.SLATE)
      staticBoxes += PropBoxSpec(bx, 1.09f, bz, 0.40f, 0.10f, 0.40f, rustOrange, MaterialSurface.SLATE)
      aabbs += AabbCollider(bx - 0.25f, bz - 0.25f, bx + 0.25f, bz + 0.25f, 0f, 1.2f, "Factory Safety Bollard")
    }

    // Perimeter Streetlights
    val industrialLamp = floatArrayOf(1.0f, 0.84f, 0.46f)
    val factoryCyan = floatArrayOf(0.24f, 0.90f, 0.98f)
    streetLights += StreetLightSpec(sewingX - 11.4f, buildingZ + 9.4f, 0f, industrialLamp)
    streetLights += StreetLightSpec(abandonedX - 15.2f, buildingZ + 6.8f, 0f, factoryCyan)
    streetLights += StreetLightSpec(abandonedX + 15.2f, buildingZ + 6.8f, 180f, industrialLamp)
    circles += CircleCollider(sewingX - 11.4f, buildingZ + 9.4f, 0.38f, "Factory Streetlight")
    circles += CircleCollider(abandonedX - 15.2f, buildingZ + 6.8f, 0.38f, "Factory Streetlight")
    circles += CircleCollider(abandonedX + 15.2f, buildingZ + 6.8f, 0.38f, "Factory Streetlight")

    // Perimeter Industrial Trees
    val treeSpots =
      listOf(
        Triple(sewingX - 13.6f, buildingZ - 6.5f, TreeKind.CYPRESS_ACACIA),
        Triple(sewingX - 13.6f, buildingZ + 5.5f, TreeKind.TROPICAL_SHADE),
        Triple(abandonedX + 17.6f, buildingZ - 4.5f, TreeKind.CYPRESS_ACACIA),
        Triple(abandonedX + 17.6f, buildingZ + 5.5f, TreeKind.TROPICAL_SHADE),
      )
    treeSpots.forEachIndexed { idx, (tx, tz, kind) ->
      trees += TreeSpec(tx, tz, 6.2f + (idx % 2) * 0.9f, idx * 47f, kind)
      circles += CircleCollider(tx, tz, 0.65f, "Factory Yard Tree")
    }
  }
}

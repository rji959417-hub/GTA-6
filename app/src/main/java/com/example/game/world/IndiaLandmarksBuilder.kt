package com.example.game.world

import com.example.game.math.AabbCollider
import com.example.game.math.CircleCollider
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Builds all 10 signature 3D Indian monuments, sculptures, bridges, and harbor docks matching the
 * India 3D Landmark Map image, complete with solid Box3/Circle colliders and walkable platforms.
 */
object IndiaLandmarksBuilder {
  fun buildAllLandmarks(
    staticBoxes: MutableList<PropBoxSpec>,
    staticCylinders: MutableList<PropCylinderSpec>,
    glassBoxes: MutableList<PropBoxSpec>,
    aabbs: MutableList<AabbCollider>,
    circles: MutableList<CircleCollider>,
    walkableFloors: MutableList<WalkableFloorSpec>,
    gabledRoofs: MutableList<GabledRoofSpec>,
    boulders: MutableList<BoulderSpec>,
    domes: MutableList<DomeSpec>,
  ) {
    buildJammuKashmirHimalayasAndShrine(staticBoxes, staticCylinders, aabbs, boulders, gabledRoofs, walkableFloors)
    buildJaisalmerFort(staticBoxes, staticCylinders, aabbs, circles, walkableFloors, domes)
    buildTajMahal(staticBoxes, staticCylinders, aabbs, circles, walkableFloors, domes)
    buildIndiaGate(staticBoxes, staticCylinders, aabbs, circles, walkableFloors, domes)
    buildStatueOfUnity(staticBoxes, staticCylinders, aabbs, circles, walkableFloors)
    buildGatewayOfIndiaAndMumbaiPier(staticBoxes, staticCylinders, aabbs, circles, walkableFloors, domes)
    buildKonarkSunTemple(staticBoxes, staticCylinders, aabbs, circles, walkableFloors)
    buildSiliguriBridgeAndKaziranga(staticBoxes, staticCylinders, glassBoxes, aabbs, circles, walkableFloors, gabledRoofs)
    buildMeenakshiTemple(staticBoxes, staticCylinders, aabbs, circles, walkableFloors)
    buildKanyakumariLighthouse(staticBoxes, staticCylinders, glassBoxes, aabbs, circles, walkableFloors, gabledRoofs)
  }

  private fun buildJammuKashmirHimalayasAndShrine(
    staticBoxes: MutableList<PropBoxSpec>,
    staticCylinders: MutableList<PropCylinderSpec>,
    aabbs: MutableList<AabbCollider>,
    boulders: MutableList<BoulderSpec>,
    gabledRoofs: MutableList<GabledRoofSpec>,
    walkableFloors: MutableList<WalkableFloorSpec>,
  ) {
    // Snow-capped Himalayan rock crags on the north mountain crown
    val granite = floatArrayOf(0.42f, 0.46f, 0.54f)
    val glacierIce = floatArrayOf(0.92f, 0.96f, 1.0f)
    val crags =
      listOf(
        floatArrayOf(-52f, 18.2f, -214f, 12f, 7.5f, 10f, 18f),
        floatArrayOf(-76f, 13.6f, -202f, 9.5f, 5.8f, 8.5f, -24f),
        floatArrayOf(-30f, 15.0f, -196f, 10f, 6.4f, 9.0f, 32f),
        floatArrayOf(-58f, 10.5f, -192f, 7.5f, 4.4f, 7.0f, 8f),
      )
    for (c in crags) {
      boulders += BoulderSpec(c[0], c[1] - 2.2f, c[2], c[3], c[4], c[5], yawDeg = c[6], color = granite)
      boulders += BoulderSpec(c[0], c[1] + c[4] * 0.42f, c[2], c[3] * 0.68f, c[4] * 0.55f, c[5] * 0.68f, yawDeg = c[6] + 12f, color = glacierIce)
    }

    // Kashmiri Tiered Pagoda Shrine at (-58, -170)
    val sx = -58f
    val sz = -170f
    val baseY = TerrainHeightfield.elevationAt(sx, sz)
    val stone = floatArrayOf(0.76f, 0.72f, 0.66f)
    val cedar = floatArrayOf(0.56f, 0.34f, 0.20f)
    val goldRoof = floatArrayOf(0.92f, 0.70f, 0.24f)

    staticBoxes += PropBoxSpec(sx, baseY + 0.40f, sz, 11.2f, 0.80f, 11.2f, stone, MaterialSurface.TILE)
    walkableFloors += WalkableFloorSpec(sx - 5.6f, sz - 5.6f, sx + 5.6f, sz + 5.6f, baseY + 0.80f, tag = "Kashmir Shrine Plinth")
    staticBoxes += PropBoxSpec(sx, baseY + 2.61f, sz, 6.8f, 3.60f, 6.8f, cedar, MaterialSurface.WOOD)
    aabbs += AabbCollider(sx - 3.4f, sz - 3.4f, sx + 3.4f, sz + 3.4f, baseY, baseY + 8.5f, "Kashmir Shrine")
    gabledRoofs += GabledRoofSpec(sx, baseY + 4.43f, sz, 8.6f, 1.9f, 8.6f, color = goldRoof, surface = MaterialSurface.SLATE)
    staticBoxes += PropBoxSpec(sx, baseY + 6.42f, sz, 4.4f, 2.0f, 4.4f, cedar, MaterialSurface.WOOD)
    gabledRoofs += GabledRoofSpec(sx, baseY + 7.44f, sz, 5.8f, 1.7f, 5.8f, color = goldRoof, surface = MaterialSurface.SLATE)
    staticCylinders += PropCylinderSpec(sx, baseY + 9.45f, sz, 0.22f, 1.2f, goldRoof, MaterialSurface.SLATE, metallic = 0.8f, roughness = 0.2f)
  }

  private fun buildJaisalmerFort(
    staticBoxes: MutableList<PropBoxSpec>,
    staticCylinders: MutableList<PropCylinderSpec>,
    aabbs: MutableList<AabbCollider>,
    circles: MutableList<CircleCollider>,
    walkableFloors: MutableList<WalkableFloorSpec>,
    domes: MutableList<DomeSpec>,
  ) {
    val cx = -118f
    val cz = -112f
    val baseY = TerrainHeightfield.elevationAt(cx, cz)
    val sandstone = floatArrayOf(0.86f, 0.68f, 0.36f)
    val darkSandstone = floatArrayOf(0.72f, 0.54f, 0.26f)
    val goldBanner = floatArrayOf(0.96f, 0.78f, 0.24f)

    // Raised desert citadel mound terrace
    staticBoxes += PropBoxSpec(cx, baseY + 0.55f, cz, 26f, 1.10f, 20f, darkSandstone, MaterialSurface.SAND)
    walkableFloors += WalkableFloorSpec(cx - 13f, cz - 10f, cx + 13f, cz + 10f, baseY + 1.10f, tag = "Jaisalmer Fort Terrace")
    // South entry ramp
    staticBoxes += PropBoxSpec(cx, baseY + 0.50f, cz + 11.4f, 6.0f, 0.90f, 2.8f, sandstone, MaterialSurface.TILE)

    val wallBaseY = baseY + 1.11f
    val wallH = 5.4f
    // North, West, East fortress walls (non-overlapping corners)
    staticBoxes += PropBoxSpec(cx, wallBaseY + wallH * 0.5f, cz - 8.6f, 22.8f, wallH, 1.6f, sandstone, MaterialSurface.STUCCO)
    aabbs += AabbCollider(cx - 11.4f, cz - 9.4f, cx + 11.4f, cz - 7.8f, baseY, wallBaseY + wallH + 1f, "Jaisalmer North Wall")
    staticBoxes += PropBoxSpec(cx - 11.4f, wallBaseY + wallH * 0.5f, cz, 1.6f, wallH, 15.56f, sandstone, MaterialSurface.STUCCO)
    aabbs += AabbCollider(cx - 12.2f, cz - 7.8f, cx - 10.6f, cz + 7.8f, baseY, wallBaseY + wallH + 1f, "Jaisalmer West Wall")
    staticBoxes += PropBoxSpec(cx + 11.4f, wallBaseY + wallH * 0.5f, cz, 1.6f, wallH, 15.56f, sandstone, MaterialSurface.STUCCO)
    aabbs += AabbCollider(cx + 10.6f, cz - 7.8f, cx + 12.2f, cz + 7.8f, baseY, wallBaseY + wallH + 1f, "Jaisalmer East Wall")

    // South Gate split walls with open 4.8m gateway
    staticBoxes += PropBoxSpec(cx - 7.2f, wallBaseY + wallH * 0.5f, cz + 8.6f, 8.4f, wallH, 1.6f, sandstone, MaterialSurface.STUCCO)
    aabbs += AabbCollider(cx - 11.4f, cz + 7.8f, cx - 3.0f, cz + 9.4f, baseY, wallBaseY + wallH + 1f, "Jaisalmer South-West Wall")
    staticBoxes += PropBoxSpec(cx + 7.2f, wallBaseY + wallH * 0.5f, cz + 8.6f, 8.4f, wallH, 1.6f, sandstone, MaterialSurface.STUCCO)
    aabbs += AabbCollider(cx + 3.0f, cz + 7.8f, cx + 11.4f, cz + 9.4f, baseY, wallBaseY + wallH + 1f, "Jaisalmer South-East Wall")
    staticBoxes += PropBoxSpec(cx, wallBaseY + wallH - 0.8f, cz + 8.6f, 5.96f, 1.6f, 1.6f, darkSandstone, MaterialSurface.STUCCO)

    // 6 Rounded Sandstone Bastions around perimeter
    val bastions =
      listOf(
        Pair(cx - 11.8f, cz - 8.8f),
        Pair(cx, cz - 9.0f),
        Pair(cx + 11.8f, cz - 8.8f),
        Pair(cx - 11.8f, cz + 8.8f),
        Pair(cx + 11.8f, cz + 8.8f),
        Pair(cx - 3.6f, cz + 8.8f),
      )
    for ((bx, bz) in bastions) {
      staticCylinders += PropCylinderSpec(bx, wallBaseY + (wallH + 0.9f) * 0.5f, bz, 1.85f, wallH + 0.9f, sandstone, MaterialSurface.STUCCO)
      circles += CircleCollider(bx, bz, 1.92f, "Jaisalmer Bastion", baseY, wallBaseY + wallH + 2f)
    }

    // Royal Maharaja Palace Citadel inside courtyard
    staticBoxes += PropBoxSpec(cx, wallBaseY + 3.6f, cz - 2.0f, 10.6f, 7.2f, 7.4f, sandstone, MaterialSurface.STUCCO)
    aabbs += AabbCollider(cx - 5.3f, cz - 5.7f, cx + 5.3f, cz + 1.7f, wallBaseY, wallBaseY + 10f, "Jaisalmer Palace")
    staticBoxes += PropBoxSpec(cx - 2.8f, wallBaseY + 8.3f, cz - 2.0f, 3.2f, 2.2f, 3.2f, darkSandstone, MaterialSurface.STUCCO)
    staticBoxes += PropBoxSpec(cx + 2.8f, wallBaseY + 8.3f, cz - 2.0f, 3.2f, 2.2f, 3.2f, darkSandstone, MaterialSurface.STUCCO)
    domes += DomeSpec(cx - 2.8f, wallBaseY + 9.42f, cz - 2.0f, 1.45f, 1.6f, 1.45f, goldBanner, MaterialSurface.SLATE, metallic = 0.72f, roughness = 0.25f, alpha = 1f)
    domes += DomeSpec(cx + 2.8f, wallBaseY + 9.42f, cz - 2.0f, 1.45f, 1.6f, 1.45f, goldBanner, MaterialSurface.SLATE, metallic = 0.72f, roughness = 0.25f, alpha = 1f)
  }

  private fun buildTajMahal(
    staticBoxes: MutableList<PropBoxSpec>,
    staticCylinders: MutableList<PropCylinderSpec>,
    aabbs: MutableList<AabbCollider>,
    circles: MutableList<CircleCollider>,
    walkableFloors: MutableList<WalkableFloorSpec>,
    domes: MutableList<DomeSpec>,
  ) {
    val cx = -48f
    val cz = -118f
    val baseY = TerrainHeightfield.elevationAt(cx, cz)
    val marble = floatArrayOf(0.96f, 0.96f, 0.97f)
    val marbleTrim = floatArrayOf(0.86f, 0.87f, 0.90f)
    val redPlinth = floatArrayOf(0.72f, 0.34f, 0.26f)
    val poolAqua = floatArrayOf(0.14f, 0.72f, 0.88f)
    val goldFinial = floatArrayOf(0.96f, 0.78f, 0.24f)

    // 1. Charbagh Red Sandstone Courtyard & Reflecting Pool
    staticBoxes += PropBoxSpec(cx, baseY + 0.16f, cz + 4.5f, 26f, 0.32f, 28f, redPlinth, MaterialSurface.TILE, castShadow = false)
    walkableFloors += WalkableFloorSpec(cx - 13f, cz - 9.5f, cx + 13f, cz + 18.5f, baseY + 0.32f, tag = "Taj Charbagh")
    staticBoxes += PropBoxSpec(cx, baseY + 0.34f, cz + 11.2f, 3.6f, 0.04f, 10.6f, poolAqua, MaterialSurface.WATER, castShadow = false)

    // 2. Elevated White Marble Plinth (19m x 19m x 1.2m)
    val plinthTop = baseY + 1.54f
    staticBoxes += PropBoxSpec(cx, baseY + 0.93f, cz - 1.5f, 19.2f, 1.20f, 19.2f, marble, MaterialSurface.TILE, roughness = 0.32f)
    walkableFloors += WalkableFloorSpec(cx - 9.6f, cz - 11.1f, cx + 9.6f, cz + 8.1f, plinthTop, tag = "Taj Marble Plinth")
    // Marble front entry steps
    staticBoxes += PropBoxSpec(cx, baseY + 0.62f, cz + 9.0f, 5.2f, 0.58f, 1.8f, marbleTrim, MaterialSurface.TILE)
    staticBoxes += PropBoxSpec(cx, baseY + 0.98f, cz + 8.4f, 4.6f, 0.56f, 1.2f, marble, MaterialSurface.TILE)

    // 3. Central Octagonal / Square Marble Mausoleum Mass
    val bodyH = 6.2f
    staticBoxes += PropBoxSpec(cx, plinthTop + bodyH * 0.5f + 0.01f, cz - 1.5f, 10.6f, bodyH, 10.6f, marble, MaterialSurface.STUCCO, roughness = 0.34f)
    aabbs += AabbCollider(cx - 5.3f, cz - 6.8f, cx + 5.3f, cz + 3.8f, plinthTop, plinthTop + bodyH + 7f, "Taj Mahal Sanctuary")

    // Four Pishtaq Portal Facades protruding cleanly by 0.25m
    staticBoxes += PropBoxSpec(cx, plinthTop + 3.55f, cz + 3.95f, 4.6f, 7.1f, 0.32f, marble, MaterialSurface.STUCCO, roughness = 0.30f)
    staticBoxes += PropBoxSpec(cx, plinthTop + 2.65f, cz + 4.14f, 2.8f, 5.1f, 0.14f, marbleTrim, MaterialSurface.SLATE)
    staticBoxes += PropBoxSpec(cx, plinthTop + 3.55f, cz - 6.95f, 4.6f, 7.1f, 0.32f, marble, MaterialSurface.STUCCO, roughness = 0.30f)

    // 4. Iconic Central White Onion Dome + Golden Finial + 4 Corner Chhatris
    val roofY = plinthTop + bodyH + 0.02f
    staticCylinders += PropCylinderSpec(cx, roofY + 0.90f, cz - 1.5f, 3.25f, 1.80f, marble, MaterialSurface.STUCCO, roughness = 0.28f)
    domes += DomeSpec(cx, roofY + 1.80f, cz - 1.5f, 3.45f, 4.20f, 3.45f, marble, MaterialSurface.STUCCO, metallic = 0.08f, roughness = 0.24f, alpha = 1f)
    staticCylinders += PropCylinderSpec(cx, roofY + 6.55f, cz - 1.5f, 0.16f, 1.35f, goldFinial, MaterialSurface.SLATE, metallic = 0.9f, roughness = 0.18f)

    val chhatriOffsets = listOf(Pair(-3.6f, -5.1f), Pair(3.6f, -5.1f), Pair(-3.6f, 2.1f), Pair(3.6f, 2.1f))
    for ((ox, oz) in chhatriOffsets) {
      staticCylinders += PropCylinderSpec(cx + ox, roofY + 0.60f, cz + oz, 1.05f, 1.20f, marbleTrim, MaterialSurface.STUCCO)
      domes += DomeSpec(cx + ox, roofY + 1.20f, cz + oz, 1.15f, 1.45f, 1.15f, marble, MaterialSurface.STUCCO, metallic = 0.06f, roughness = 0.26f, alpha = 1f)
    }

    // 5. Four Tall White Marble Minarets at Plinth Corners
    val minaretOffsets = listOf(Pair(-8.2f, -9.7f), Pair(8.2f, -9.7f), Pair(-8.2f, 6.7f), Pair(8.2f, 6.7f))
    for ((mx, mz) in minaretOffsets) {
      staticCylinders += PropCylinderSpec(cx + mx, plinthTop + 5.2f, cz + mz, 0.78f, 10.4f, marble, MaterialSurface.STUCCO, roughness = 0.30f)
      staticCylinders += PropCylinderSpec(cx + mx, plinthTop + 3.6f, cz + mz, 0.98f, 0.22f, marbleTrim, MaterialSurface.TILE)
      staticCylinders += PropCylinderSpec(cx + mx, plinthTop + 7.2f, cz + mz, 0.92f, 0.22f, marbleTrim, MaterialSurface.TILE)
      domes += DomeSpec(cx + mx, plinthTop + 10.42f, cz + mz, 0.78f, 0.95f, 0.78f, marble, MaterialSurface.STUCCO, metallic = 0.08f, roughness = 0.24f, alpha = 1f)
      circles += CircleCollider(cx + mx, cz + mz, 0.88f, "Taj Mahal Minaret", plinthTop, plinthTop + 12f)
    }
  }

  private fun buildIndiaGate(
    staticBoxes: MutableList<PropBoxSpec>,
    staticCylinders: MutableList<PropCylinderSpec>,
    aabbs: MutableList<AabbCollider>,
    circles: MutableList<CircleCollider>,
    walkableFloors: MutableList<WalkableFloorSpec>,
    domes: MutableList<DomeSpec>,
  ) {
    val cx = 18f
    val cz = -88f
    val baseY = TerrainHeightfield.elevationAt(cx, cz)
    val buffStone = floatArrayOf(0.88f, 0.72f, 0.44f)
    val darkSand = floatArrayOf(0.72f, 0.54f, 0.30f)
    val flameGlow = floatArrayOf(1.0f, 0.62f, 0.16f)

    // Ceremonial sandstone plaza
    staticBoxes += PropBoxSpec(cx, baseY + 0.12f, cz, 20f, 0.24f, 16f, darkSand, MaterialSurface.TILE, castShadow = false)
    walkableFloors += WalkableFloorSpec(cx - 10f, cz - 8f, cx + 10f, cz + 8f, baseY + 0.24f, tag = "India Gate Plaza")

    val plinthTop = baseY + 0.25f
    // Twin massive open-arch piers (clear 5.2m wide walk/drive-through archway!)
    val pierW = 3.4f
    val pierH = 10.2f
    val pierD = 4.2f
    staticBoxes += PropBoxSpec(cx - 4.3f, plinthTop + pierH * 0.5f, cz, pierW, pierH, pierD, buffStone, MaterialSurface.STUCCO)
    aabbs += AabbCollider(cx - 6.0f, cz - 2.1f, cx - 2.6f, cz + 2.1f, plinthTop, plinthTop + pierH + 4f, "India Gate West Pier")
    staticBoxes += PropBoxSpec(cx + 4.3f, plinthTop + pierH * 0.5f, cz, pierW, pierH, pierD, buffStone, MaterialSurface.STUCCO)
    aabbs += AabbCollider(cx + 2.6f, cz - 2.1f, cx + 6.0f, cz + 2.1f, plinthTop, plinthTop + pierH + 4f, "India Gate East Pier")

    // Upper Attic Bridge & Imperial Cornice Crown above the 10.2m tall arch
    staticBoxes += PropBoxSpec(cx, plinthTop + pierH + 1.45f, cz, 12.2f, 2.88f, pierD + 0.25f, buffStone, MaterialSurface.STUCCO)
    staticBoxes += PropBoxSpec(cx, plinthTop + pierH + 3.12f, cz, 12.8f, 0.44f, pierD + 0.65f, darkSand, MaterialSurface.TILE)
    staticCylinders += PropCylinderSpec(cx, plinthTop + pierH + 3.60f, cz, 1.55f, 0.50f, buffStone, MaterialSurface.STUCCO)
    domes += DomeSpec(cx, plinthTop + pierH + 3.86f, cz, 1.45f, 1.25f, 1.45f, darkSand, MaterialSurface.STUCCO, metallic = 0.05f, roughness = 0.45f, alpha = 1f)

    // Amar Jawan Jyoti Eternal Flame plinth just south of center arch
    staticBoxes += PropBoxSpec(cx, plinthTop + 0.45f, cz + 4.2f, 1.8f, 0.90f, 1.8f, floatArrayOf(0.18f, 0.18f, 0.22f), MaterialSurface.SLATE)
    staticBoxes += PropBoxSpec(cx, plinthTop + 1.15f, cz + 4.2f, 0.48f, 0.52f, 0.48f, flameGlow, MaterialSurface.EMISSIVE, emissive = 1.45f, castShadow = false)
    aabbs += AabbCollider(cx - 0.95f, cz + 3.25f, cx + 0.95f, cz + 5.15f, plinthTop, plinthTop + 1.8f, "Amar Jawan Memorial")

    // Flanking stone bollards
    for (bx in listOf(cx - 8.5f, cx + 8.5f)) {
      staticCylinders += PropCylinderSpec(bx, plinthTop + 0.65f, cz + 6.2f, 0.35f, 1.3f, darkSand, MaterialSurface.STUCCO)
      circles += CircleCollider(bx, cz + 6.2f, 0.42f, "India Gate Bollard", plinthTop, plinthTop + 1.5f)
    }
  }

  private fun buildStatueOfUnity(
    staticBoxes: MutableList<PropBoxSpec>,
    staticCylinders: MutableList<PropCylinderSpec>,
    aabbs: MutableList<AabbCollider>,
    circles: MutableList<CircleCollider>,
    walkableFloors: MutableList<WalkableFloorSpec>,
  ) {
    val cx = -146f
    val cz = -42f
    val baseY = TerrainHeightfield.elevationAt(cx, cz)
    val stone = floatArrayOf(0.54f, 0.56f, 0.60f)
    val darkBronze = floatArrayOf(0.24f, 0.26f, 0.30f)
    val warmBronze = floatArrayOf(0.36f, 0.32f, 0.28f)
    val goldPlaque = floatArrayOf(0.92f, 0.74f, 0.26f)

    // 1. Terraced Pedestal Museum Base
    staticBoxes += PropBoxSpec(cx, baseY + 0.85f, cz, 15.0f, 1.70f, 15.0f, stone, MaterialSurface.TILE)
    walkableFloors += WalkableFloorSpec(cx - 7.5f, cz - 7.5f, cx + 7.5f, cz + 7.5f, baseY + 1.70f, tag = "Statue of Unity Terrace")
    staticBoxes += PropBoxSpec(cx, baseY + 3.01f, cz, 9.6f, 2.60f, 9.6f, floatArrayOf(0.42f, 0.44f, 0.48f), MaterialSurface.STUCCO)
    aabbs += AabbCollider(cx - 4.8f, cz - 4.8f, cx + 4.8f, cz + 4.8f, baseY, baseY + 26f, "Statue of Unity Pedestal")
    staticBoxes += PropBoxSpec(cx, baseY + 2.8f, cz + 4.88f, 3.6f, 1.1f, 0.14f, goldPlaque, MaterialSurface.SLATE, metallic = 0.8f, roughness = 0.25f)

    // 2. Colossal Standing Bronze Statue (Sardar Vallabhbhai Patel silhouette)
    val footY = baseY + 4.32f
    // Sandals + Dhoti-draped legs
    staticBoxes += PropBoxSpec(cx - 1.15f, footY + 3.6f, cz, 1.85f, 7.2f, 2.0f, darkBronze, MaterialSurface.SLATE, metallic = 0.65f, roughness = 0.36f)
    staticBoxes += PropBoxSpec(cx + 1.15f, footY + 3.6f, cz, 1.85f, 7.2f, 2.0f, darkBronze, MaterialSurface.SLATE, metallic = 0.65f, roughness = 0.36f)
    // Lower dhoti wrap & standing torso
    staticBoxes += PropBoxSpec(cx, footY + 9.4f, cz, 4.4f, 4.6f, 2.6f, darkBronze, MaterialSurface.SLATE, metallic = 0.68f, roughness = 0.34f)
    staticBoxes += PropBoxSpec(cx, footY + 14.0f, cz, 5.2f, 4.8f, 2.8f, warmBronze, MaterialSurface.SLATE, metallic = 0.62f, roughness = 0.36f)
    // Draped shoulder shawl (sash)
    staticBoxes += PropBoxSpec(cx - 0.9f, footY + 14.4f, cz + 0.35f, 2.1f, 5.2f, 2.5f, darkBronze, MaterialSurface.SLATE, yawDeg = 14f, metallic = 0.70f, roughness = 0.32f)
    // Arms at sides
    staticBoxes += PropBoxSpec(cx - 3.35f, footY + 12.6f, cz, 1.45f, 6.4f, 1.6f, darkBronze, MaterialSurface.SLATE, metallic = 0.66f, roughness = 0.35f)
    staticBoxes += PropBoxSpec(cx + 3.35f, footY + 12.6f, cz, 1.45f, 6.4f, 1.6f, darkBronze, MaterialSurface.SLATE, metallic = 0.66f, roughness = 0.35f)
    // Neck & Sculpted Head
    staticCylinders += PropCylinderSpec(cx, footY + 16.9f, cz, 0.88f, 1.1f, warmBronze, MaterialSurface.SLATE, metallic = 0.6f, roughness = 0.35f)
    staticCylinders += PropCylinderSpec(cx, footY + 18.6f, cz, 1.42f, 2.4f, warmBronze, MaterialSurface.SLATE, metallic = 0.62f, roughness = 0.34f)
    circles += CircleCollider(cx, cz, 4.2f, "Statue of Unity Base", baseY, footY + 21f)
  }

  private fun buildGatewayOfIndiaAndMumbaiPier(
    staticBoxes: MutableList<PropBoxSpec>,
    staticCylinders: MutableList<PropCylinderSpec>,
    aabbs: MutableList<AabbCollider>,
    circles: MutableList<CircleCollider>,
    walkableFloors: MutableList<WalkableFloorSpec>,
    domes: MutableList<DomeSpec>,
  ) {
    val cx = -108f
    val cz = 10f
    val baseY = TerrainHeightfield.elevationAt(cx, cz)
    val basaltGold = floatArrayOf(0.84f, 0.68f, 0.42f)
    val trimStone = floatArrayOf(0.68f, 0.52f, 0.32f)
    val plazaTile = floatArrayOf(0.76f, 0.70f, 0.60f)

    // Gateway Plaza overlooking Arabian Sea
    staticBoxes += PropBoxSpec(cx, baseY + 0.14f, cz, 18f, 0.28f, 16f, plazaTile, MaterialSurface.TILE, castShadow = false)
    walkableFloors += WalkableFloorSpec(cx - 9f, cz - 8f, cx + 9f, cz + 8f, baseY + 0.28f, tag = "Gateway Plaza")

    val plinthTop = baseY + 0.29f
    // Twin North & South monumental basalt piers forming East-West open arch toward the sea!
    val archH = 8.4f
    staticBoxes += PropBoxSpec(cx, plinthTop + archH * 0.5f, cz - 4.2f, 4.4f, archH, 3.6f, basaltGold, MaterialSurface.STUCCO)
    aabbs += AabbCollider(cx - 2.2f, cz - 6.0f, cx + 2.2f, cz - 2.4f, plinthTop, plinthTop + archH + 4f, "Gateway North Pier")
    staticBoxes += PropBoxSpec(cx, plinthTop + archH * 0.5f, cz + 4.2f, 4.4f, archH, 3.6f, basaltGold, MaterialSurface.STUCCO)
    aabbs += AabbCollider(cx - 2.2f, cz + 2.4f, cx + 2.2f, cz + 6.0f, plinthTop, plinthTop + archH + 4f, "Gateway South Pier")

    // Upper Arch Crown & Central Indo-Saracenic Dome
    staticBoxes += PropBoxSpec(cx, plinthTop + archH + 1.25f, cz, 4.8f, 2.48f, 12.2f, basaltGold, MaterialSurface.STUCCO)
    staticBoxes += PropBoxSpec(cx, plinthTop + archH + 2.70f, cz, 5.2f, 0.40f, 12.8f, trimStone, MaterialSurface.TILE)
    domes += DomeSpec(cx, plinthTop + archH + 2.92f, cz, 2.2f, 2.4f, 2.2f, trimStone, MaterialSurface.STUCCO, metallic = 0.08f, roughness = 0.35f, alpha = 1f)

    // 4 Corner Turrets with Cupolas
    val turrets = listOf(Pair(-2.0f, -5.8f), Pair(2.0f, -5.8f), Pair(-2.0f, 5.8f), Pair(2.0f, 5.8f))
    for ((ox, oz) in turrets) {
      staticCylinders += PropCylinderSpec(cx + ox, plinthTop + archH + 1.9f, cz + oz, 0.65f, 3.4f, trimStone, MaterialSurface.STUCCO)
      domes += DomeSpec(cx + ox, plinthTop + archH + 3.62f, cz + oz, 0.72f, 0.90f, 0.72f, basaltGold, MaterialSurface.STUCCO, metallic = 0.1f, roughness = 0.32f, alpha = 1f)
    }

    // Mumbai Harbor Boat Pier & Dock extending West (-X) into Arabian Sea for India speedboats!
    val wood = floatArrayOf(0.56f, 0.38f, 0.24f)
    staticBoxes += PropBoxSpec(-127.8f, 0.12f, 9.8f, 23.6f, 0.24f, 5.6f, wood, MaterialSurface.WOOD)
    staticBoxes += PropBoxSpec(-142.2f, 0.12f, 9.8f, 5.2f, 0.24f, 16.4f, wood, MaterialSurface.WOOD)
    walkableFloors += WalkableFloorSpec(-144.8f, 6.8f, -116f, 12.8f, 0.24f, tag = "Mumbai Marina Pier")
    walkableFloors += WalkableFloorSpec(-145.6f, 1.5f, -139f, 18.0f, 0.24f, tag = "Mumbai Marina Dock")
    for (pz in listOf(2.6f, 17.0f)) {
      staticBoxes += PropBoxSpec(-143.8f, 1.05f, pz, 0.32f, 1.6f, 0.32f, floatArrayOf(0.20f, 0.22f, 0.26f), MaterialSurface.SLATE)
      staticBoxes += PropBoxSpec(-143.8f, 1.99f, pz, 0.38f, 0.26f, 0.38f, floatArrayOf(0.18f, 0.94f, 0.96f), MaterialSurface.EMISSIVE, emissive = 0.95f, castShadow = false)
      circles += CircleCollider(-143.8f, pz, 0.25f, "Mumbai Dock Lamp", 0.2f, 2.2f)
    }
  }

  private fun buildKonarkSunTemple(
    staticBoxes: MutableList<PropBoxSpec>,
    staticCylinders: MutableList<PropCylinderSpec>,
    aabbs: MutableList<AabbCollider>,
    circles: MutableList<CircleCollider>,
    walkableFloors: MutableList<WalkableFloorSpec>,
  ) {
    val cx = 58f
    val cz = -34f
    val baseY = TerrainHeightfield.elevationAt(cx, cz)
    val sandstone = floatArrayOf(0.74f, 0.56f, 0.38f)
    val darkCarve = floatArrayOf(0.56f, 0.40f, 0.26f)
    val wheelBronze = floatArrayOf(0.46f, 0.34f, 0.22f)
    val goldFinial = floatArrayOf(0.95f, 0.76f, 0.24f)

    // Chariot Podium Base
    val plinthTop = baseY + 1.42f
    staticBoxes += PropBoxSpec(cx, baseY + 0.71f, cz, 14.4f, 1.42f, 14.4f, sandstone, MaterialSurface.STUCCO)
    walkableFloors += WalkableFloorSpec(cx - 7.2f, cz - 7.2f, cx + 7.2f, cz + 7.2f, plinthTop, tag = "Konark Chariot Plinth")
    aabbs += AabbCollider(cx - 7.2f, cz - 7.2f, cx + 7.2f, cz + 7.2f, baseY, plinthTop + 13f, "Konark Sun Temple")

    // 6 Carved Stone Chariot Wheels along West & East sides of the plinth
    for (wz in listOf(cz - 4.4f, cz, cz + 4.4f)) {
      staticCylinders += PropCylinderSpec(cx - 7.35f, baseY + 0.78f, wz, 0.95f, 0.42f, wheelBronze, MaterialSurface.SLATE, metallic = 0.25f, roughness = 0.65f)
      staticCylinders += PropCylinderSpec(cx + 7.35f, baseY + 0.78f, wz, 0.95f, 0.42f, wheelBronze, MaterialSurface.SLATE, metallic = 0.25f, roughness = 0.65f)
    }

    // 6 Tapering Stepped Rekha Deul Tiers (separated by 0.01m vertically so zero Z-fighting)
    var curY = plinthTop + 0.01f
    val tierWidths = floatArrayOf(10.6f, 8.8f, 7.2f, 5.6f, 4.1f, 2.7f)
    val tierHeights = floatArrayOf(2.4f, 2.0f, 1.7f, 1.4f, 1.2f, 1.0f)
    for (i in tierWidths.indices) {
      val w = tierWidths[i]
      val h = tierHeights[i]
      val col = if (i % 2 == 0) sandstone else darkCarve
      staticBoxes += PropBoxSpec(cx, curY + h * 0.5f, cz, w, h, w, col, MaterialSurface.STUCCO, roughness = 0.78f)
      curY += h + 0.01f
    }
    // Amalaka crown & Golden Kalasa Finial
    staticCylinders += PropCylinderSpec(cx, curY + 0.45f, cz, 1.45f, 0.88f, darkCarve, MaterialSurface.STUCCO)
    staticCylinders += PropCylinderSpec(cx, curY + 1.35f, cz, 0.24f, 1.05f, goldFinial, MaterialSurface.SLATE, metallic = 0.85f, roughness = 0.22f)
    circles += CircleCollider(cx, cz, 7.6f, "Konark Wheel Perimeter", baseY, plinthTop + 2f)
  }

  private fun buildSiliguriBridgeAndKaziranga(
    staticBoxes: MutableList<PropBoxSpec>,
    staticCylinders: MutableList<PropCylinderSpec>,
    glassBoxes: MutableList<PropBoxSpec>,
    aabbs: MutableList<AabbCollider>,
    circles: MutableList<CircleCollider>,
    walkableFloors: MutableList<WalkableFloorSpec>,
    gabledRoofs: MutableList<GabledRoofSpec>,
  ) {
    // 1. Siliguri East-West Highway Bridge connecting West Bengal (76,-62) to Assam (122,-62)
    val darkRoad = floatArrayOf(0.24f, 0.25f, 0.28f)
    val railTeal = floatArrayOf(0.18f, 0.62f, 0.66f)
    val bridgeLen = 46f
    val bridgeCx = 99f
    val bridgeCz = -62f
    staticBoxes += PropBoxSpec(bridgeCx, 0.14f, bridgeCz, bridgeLen, 0.34f, 9.6f, darkRoad, MaterialSurface.ASPHALT, castShadow = false)
    walkableFloors += WalkableFloorSpec(76f, bridgeCz - 4.8f, 122f, bridgeCz + 4.8f, 0.31f, tag = "Siliguri Assam Bridge")
    for (rz in listOf(bridgeCz - 4.8f, bridgeCz + 4.8f)) {
      staticBoxes += PropBoxSpec(bridgeCx, 0.78f, rz, bridgeLen, 0.94f, 0.42f, railTeal, MaterialSurface.SLATE, metallic = 0.35f)
      aabbs += AabbCollider(76f, rz - 0.28f, 122f, rz + 0.28f, 0f, 1.4f, "Siliguri Bridge Rail")
    }
    for (px in listOf(84f, 99f, 114f)) {
      staticCylinders += PropCylinderSpec(px, -0.82f, bridgeCz - 3.4f, 0.75f, 1.6f, floatArrayOf(0.45f, 0.47f, 0.50f), MaterialSurface.SLATE)
      staticCylinders += PropCylinderSpec(px, -0.82f, bridgeCz + 3.4f, 0.75f, 1.6f, floatArrayOf(0.45f, 0.47f, 0.50f), MaterialSurface.SLATE)
    }

    // 2. Sculpted 3D Indian Elephant at Kaziranga National Park (188, -84)
    val ex = 188f
    val ez = -84f
    val ey = TerrainHeightfield.elevationAt(ex, ez)
    val eleGrey = floatArrayOf(0.46f, 0.48f, 0.52f)
    val eleDark = floatArrayOf(0.36f, 0.38f, 0.42f)
    val ivory = floatArrayOf(0.96f, 0.94f, 0.86f)
    val plinthGrass = floatArrayOf(0.24f, 0.56f, 0.24f)

    staticBoxes += PropBoxSpec(ex, ey + 0.14f, ez, 9.2f, 0.28f, 6.8f, plinthGrass, MaterialSurface.GRASS, castShadow = false)
    aabbs += AabbCollider(ex - 2.6f, ez - 2.0f, ex + 2.6f, ez + 2.0f, ey, ey + 6.5f, "Kaziranga Indian Elephant")
    // 4 stout cylindrical elephant legs
    for (lx in listOf(ex - 1.4f, ex + 1.4f)) {
      for (lz in listOf(ez - 0.9f, ez + 0.9f)) {
        staticCylinders += PropCylinderSpec(lx, ey + 1.38f, lz, 0.46f, 2.2f, eleDark, MaterialSurface.STUCCO)
      }
    }
    // Massive body torso & domed head facing West (-X)
    staticBoxes += PropBoxSpec(ex + 0.3f, ey + 3.18f, ez, 4.2f, 2.3f, 2.6f, eleGrey, MaterialSurface.STUCCO)
    staticBoxes += PropBoxSpec(ex - 2.2f, ey + 3.65f, ez, 1.9f, 2.0f, 2.1f, eleGrey, MaterialSurface.STUCCO)
    // Large flapping ears + curved ivory tusks + trunk
    staticBoxes += PropBoxSpec(ex - 1.8f, ey + 3.70f, ez - 1.45f, 0.35f, 1.85f, 1.1f, eleDark, MaterialSurface.STUCCO, yawDeg = -18f)
    staticBoxes += PropBoxSpec(ex - 1.8f, ey + 3.70f, ez + 1.45f, 0.35f, 1.85f, 1.1f, eleDark, MaterialSurface.STUCCO, yawDeg = 18f)
    staticBoxes += PropBoxSpec(ex - 3.35f, ey + 2.45f, ez, 0.65f, 2.1f, 0.65f, eleGrey, MaterialSurface.STUCCO, yawDeg = 0f)
    staticBoxes += PropBoxSpec(ex - 3.85f, ey + 1.55f, ez, 0.85f, 0.55f, 0.55f, eleDark, MaterialSurface.STUCCO)
    staticBoxes += PropBoxSpec(ex - 3.35f, ey + 2.90f, ez - 0.58f, 1.25f, 0.24f, 0.24f, ivory, MaterialSurface.STUCCO)
    staticBoxes += PropBoxSpec(ex - 3.35f, ey + 2.90f, ez + 0.58f, 1.25f, 0.24f, 0.24f, ivory, MaterialSurface.STUCCO)

    // 3. Wooden Kaziranga Safari Watchtower at (172, -96)
    val wx = 172f
    val wz = -96f
    val wy = TerrainHeightfield.elevationAt(wx, wz)
    val wood = floatArrayOf(0.52f, 0.34f, 0.20f)
    for (px in listOf(wx - 1.6f, wx + 1.6f)) {
      for (pz in listOf(wz - 1.6f, wz + 1.6f)) {
        staticCylinders += PropCylinderSpec(px, wy + 2.8f, pz, 0.22f, 5.6f, wood, MaterialSurface.WOOD)
        circles += CircleCollider(px, pz, 0.28f, "Kaziranga Tower Post", wy, wy + 6f)
      }
    }
    staticBoxes += PropBoxSpec(wx, wy + 5.72f, wz, 4.2f, 0.28f, 4.2f, wood, MaterialSurface.WOOD)
    walkableFloors += WalkableFloorSpec(wx - 2.1f, wz - 2.1f, wx + 2.1f, wz + 2.1f, wy + 5.86f, tag = "Kaziranga Watchtower")
    glassBoxes += PropBoxSpec(wx, wy + 6.45f, wz - 1.9f, 3.6f, 1.1f, 0.14f, floatArrayOf(0.75f, 0.90f, 0.98f), MaterialSurface.GLASS, castShadow = false)
    gabledRoofs += GabledRoofSpec(wx, wy + 8.0f, wz, 4.8f, 1.5f, 4.8f, color = floatArrayOf(0.24f, 0.56f, 0.26f), surface = MaterialSurface.WOOD)
  }

  private fun buildMeenakshiTemple(
    staticBoxes: MutableList<PropBoxSpec>,
    staticCylinders: MutableList<PropCylinderSpec>,
    aabbs: MutableList<AabbCollider>,
    circles: MutableList<CircleCollider>,
    walkableFloors: MutableList<WalkableFloorSpec>,
  ) {
    val cx = -44f
    val cz = 128f
    val baseY = TerrainHeightfield.elevationAt(cx, cz)
    val sandstone = floatArrayOf(0.82f, 0.72f, 0.56f)
    val tierColors =
      arrayOf(
        floatArrayOf(0.88f, 0.34f, 0.30f),
        floatArrayOf(0.94f, 0.72f, 0.22f),
        floatArrayOf(0.18f, 0.68f, 0.72f),
        floatArrayOf(0.28f, 0.44f, 0.84f),
        floatArrayOf(0.86f, 0.36f, 0.62f),
        floatArrayOf(0.24f, 0.68f, 0.36f),
        floatArrayOf(0.96f, 0.78f, 0.26f),
      )

    // Courtyard Plinth & Low Perimeter Mandapam Walls with Open Gates
    staticBoxes += PropBoxSpec(cx, baseY + 0.25f, cz, 20f, 0.50f, 18f, sandstone, MaterialSurface.TILE)
    walkableFloors += WalkableFloorSpec(cx - 10f, cz - 9f, cx + 10f, cz + 9f, baseY + 0.50f, tag = "Meenakshi Courtyard")
    val wallBase = baseY + 0.51f
    staticBoxes += PropBoxSpec(cx - 8.8f, wallBase + 1.4f, cz, 1.2f, 2.8f, 15.6f, sandstone, MaterialSurface.STUCCO)
    aabbs += AabbCollider(cx - 9.4f, cz - 7.8f, cx - 8.2f, cz + 7.8f, baseY, wallBase + 3.2f, "Meenakshi West Wall")
    staticBoxes += PropBoxSpec(cx + 8.8f, wallBase + 1.4f, cz, 1.2f, 2.8f, 15.6f, sandstone, MaterialSurface.STUCCO)
    aabbs += AabbCollider(cx + 8.2f, cz - 7.8f, cx + 9.4f, cz + 7.8f, baseY, wallBase + 3.2f, "Meenakshi East Wall")

    // Rainbow-Tiered Gopuram Pyramid Tower rising high in the South!
    val gopCx = cx
    val gopCz = cz + 1.0f
    aabbs += AabbCollider(gopCx - 5.2f, gopCz - 3.6f, gopCx + 5.2f, gopCz + 3.6f, wallBase, wallBase + 15f, "Meenakshi Gopuram")
    var curY = wallBase
    for (i in 0 until 7) {
      val t = i / 6f
      val w = 10.2f - t * 5.8f
      val d = 6.8f - t * 3.8f
      val h = 1.65f - t * 0.25f
      staticBoxes += PropBoxSpec(gopCx, curY + h * 0.5f, gopCz, w, h, d, tierColors[i], MaterialSurface.STUCCO, roughness = 0.62f)
      curY += h + 0.01f
    }
    // Barrel crest & 5 Golden Kalasam Spires on Gopuram Crown
    staticCylinders += PropCylinderSpec(gopCx, curY + 0.48f, gopCz, 1.6f, 0.95f, tierColors[0], MaterialSurface.STUCCO)
    for (kx in listOf(-1.4f, -0.7f, 0f, 0.7f, 1.4f)) {
      staticCylinders += PropCylinderSpec(gopCx + kx, curY + 1.22f, gopCz, 0.14f, 0.72f, tierColors[6], MaterialSurface.SLATE, metallic = 0.85f, roughness = 0.2f)
    }
    circles += CircleCollider(cx, cz - 4.5f, 0.55f, "Meenakshi Lamp Pillar", wallBase, wallBase + 3f)
  }

  private fun buildKanyakumariLighthouse(
    staticBoxes: MutableList<PropBoxSpec>,
    staticCylinders: MutableList<PropCylinderSpec>,
    glassBoxes: MutableList<PropBoxSpec>,
    aabbs: MutableList<AabbCollider>,
    circles: MutableList<CircleCollider>,
    walkableFloors: MutableList<WalkableFloorSpec>,
    gabledRoofs: MutableList<GabledRoofSpec>,
  ) {
    val cx = -54f
    val cz = 198f
    val baseY = TerrainHeightfield.elevationAt(cx, cz)
    val white = floatArrayOf(0.95f, 0.96f, 0.98f)
    val crimson = floatArrayOf(0.88f, 0.18f, 0.20f)
    val darkSlate = floatArrayOf(0.18f, 0.20f, 0.26f)
    val beaconYellow = floatArrayOf(1.0f, 0.86f, 0.30f)

    // Coastal Cape Terrace
    val plinthTop = baseY + 0.80f
    staticBoxes += PropBoxSpec(cx, baseY + 0.40f, cz, 12.0f, 0.80f, 12.0f, floatArrayOf(0.76f, 0.72f, 0.64f), MaterialSurface.TILE)
    walkableFloors += WalkableFloorSpec(cx - 6f, cz - 6f, cx + 6f, cz + 6f, plinthTop, tag = "Kanyakumari Cape Terrace")

    // Red-and-White Horizontal Banded Cylindrical Lighthouse Tower
    val bandColors = listOf(white, crimson, white, crimson, white, crimson)
    var curY = plinthTop + 0.01f
    for (i in bandColors.indices) {
      val rad = 2.05f - i * 0.14f
      val h = 2.15f
      staticCylinders += PropCylinderSpec(cx, curY + h * 0.5f, cz, rad, h, bandColors[i], MaterialSurface.STUCCO, roughness = 0.52f)
      curY += h + 0.01f
    }
    circles += CircleCollider(cx, cz, 2.15f, "Kanyakumari Lighthouse", baseY, curY + 4f)

    // Observation Gallery + Glowing Beacon Lantern Room + Conical Roof
    staticCylinders += PropCylinderSpec(cx, curY + 0.22f, cz, 1.85f, 0.42f, darkSlate, MaterialSurface.SLATE, metallic = 0.55f)
    glassBoxes += PropBoxSpec(cx, curY + 1.15f, cz, 1.8f, 1.4f, 1.8f, beaconYellow, MaterialSurface.GLASS, castShadow = false)
    staticBoxes += PropBoxSpec(cx, curY + 1.15f, cz, 1.0f, 0.95f, 1.0f, beaconYellow, MaterialSurface.EMISSIVE, emissive = 1.65f, castShadow = false)
    gabledRoofs += GabledRoofSpec(cx, curY + 1.92f, cz, 2.3f, 1.25f, 2.3f, color = crimson, surface = MaterialSurface.SLATE)

    // Adjacent Vivekananda Coastal Memorial Pavilion at (cx + 7.2, cz - 3.0)
    val mx = cx + 7.2f
    val mz = cz - 3.0f
    val my = TerrainHeightfield.elevationAt(mx, mz)
    staticBoxes += PropBoxSpec(mx, my + 1.55f, mz, 4.6f, 3.1f, 4.6f, floatArrayOf(0.86f, 0.58f, 0.42f), MaterialSurface.STUCCO)
    aabbs += AabbCollider(mx - 2.3f, mz - 2.3f, mx + 2.3f, mz + 2.3f, my, my + 5f, "Kanyakumari Shrine")
    gabledRoofs += GabledRoofSpec(mx, my + 3.12f, mz, 5.4f, 1.6f, 5.4f, color = floatArrayOf(0.76f, 0.28f, 0.20f), surface = MaterialSurface.SLATE)
  }

  fun angleBetween(x1: Float, z1: Float, x2: Float, z2: Float): Float =
    atan2(x2 - x1, z2 - z1)

  fun segLen(x1: Float, z1: Float, x2: Float, z2: Float): Float =
    hypot(x2 - x1, z2 - z1)
}

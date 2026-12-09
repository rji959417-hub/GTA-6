package com.example.game.world

import com.example.game.math.AabbCollider
import com.example.game.math.CircleCollider
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Builds the 3D Metro City Area district featuring a 4-way boulevard with zebra crosswalks,
 * + HOSPITAL with walkable rooftop H helipad & rescue helicopter, POLICE station with parked
 * patrol cruisers, Central Park Fountain Plaza, giant INDIA tricolor billboard, GAME ON skyscraper,
 * central glass spire tower, Ferris wheel, telecom radio tower, avenue trees, and full colliders.
 */
object CityAreaBuilder {
  fun build(
    cx: Float,
    cz: Float,
    staticBoxes: MutableList<PropBoxSpec>,
    staticCylinders: MutableList<PropCylinderSpec>,
    glassBoxes: MutableList<PropBoxSpec>,
    aabbs: MutableList<AabbCollider>,
    circles: MutableList<CircleCollider>,
    walkableFloors: MutableList<WalkableFloorSpec>,
    trees: MutableList<TreeSpec>,
    streetLights: MutableList<StreetLightSpec>,
  ) {
    buildIntersectionCrosswalksAndSidewalks(cx, cz, staticBoxes, walkableFloors, streetLights, circles)
    buildCityHospitalAndHelipad(cx, cz, staticBoxes, staticCylinders, glassBoxes, aabbs, walkableFloors)
    buildCityPolicePrecinct(cx, cz, staticBoxes, glassBoxes, aabbs, walkableFloors)
    buildFountainParkIndiaBillboardAndAmusement(cx, cz, staticBoxes, staticCylinders, aabbs, circles, walkableFloors)
    buildCitySkylineTowers(cx, cz, staticBoxes, staticCylinders, glassBoxes, aabbs)
    populateCityBoulevardTrees(cx, cz, trees, circles)
  }

  private fun buildIntersectionCrosswalksAndSidewalks(
    cx: Float,
    cz: Float,
    staticBoxes: MutableList<PropBoxSpec>,
    walkableFloors: MutableList<WalkableFloorSpec>,
    streetLights: MutableList<StreetLightSpec>,
    circles: MutableList<CircleCollider>,
  ) {
    val roadDark = floatArrayOf(0.22f, 0.23f, 0.27f)
    val sidewalkLight = floatArrayOf(0.80f, 0.78f, 0.74f)
    val curbStone = floatArrayOf(0.66f, 0.65f, 0.62f)
    val crosswalkWhite = floatArrayOf(0.96f, 0.96f, 0.98f)
    val yellowLine = floatArrayOf(0.95f, 0.78f, 0.22f)

    // Central asphalt intersection apron flush with road segments
    staticBoxes += PropBoxSpec(cx, 0.068f, cz, 9.6f, 0.056f, 9.6f, roadDark, MaterialSurface.ASPHALT, castShadow = false)

    // 4 Zebra Crosswalk arms (W, E, N, S)
    for (i in -2..2) {
      val stripeOff = i * 1.45f
      // West & East crosswalks (bars oriented E-W)
      staticBoxes += PropBoxSpec(cx - 6.3f, 0.104f, cz + stripeOff, 2.4f, 0.018f, 0.56f, crosswalkWhite, MaterialSurface.STUCCO, castShadow = false)
      staticBoxes += PropBoxSpec(cx + 6.3f, 0.104f, cz + stripeOff, 2.4f, 0.018f, 0.56f, crosswalkWhite, MaterialSurface.STUCCO, castShadow = false)
      // North & South crosswalks (bars oriented N-S)
      staticBoxes += PropBoxSpec(cx + stripeOff, 0.104f, cz - 6.3f, 0.56f, 0.018f, 2.4f, crosswalkWhite, MaterialSurface.STUCCO, castShadow = false)
      staticBoxes += PropBoxSpec(cx + stripeOff, 0.104f, cz + 6.3f, 0.56f, 0.018f, 2.4f, crosswalkWhite, MaterialSurface.STUCCO, castShadow = false)
    }

    // Yellow boulevard center lines outside intersection
    for (dir in listOf(-1f, 1f)) {
      staticBoxes += PropBoxSpec(cx + dir * 20.5f, 0.102f, cz, 22f, 0.014f, 0.20f, yellowLine, MaterialSurface.STUCCO, castShadow = false)
      staticBoxes += PropBoxSpec(cx, 0.102f, cz + dir * 20.5f, 0.20f, 0.014f, 22f, yellowLine, MaterialSurface.STUCCO, castShadow = false)
    }

    // 4 Concrete Sidewalk Quadrant Pads (outside +/-5.8f of center roads)
    val quadOffsets =
      listOf(
        Triple(-18.6f, 18.6f, "City Hospital Sidewalk"),
        Triple(18.6f, 18.6f, "City Police Sidewalk"),
        Triple(18.6f, -18.6f, "City Park Sidewalk"),
        Triple(-18.6f, -18.6f, "City Skyline Sidewalk"),
      )
    for ((ox, oz, tag) in quadOffsets) {
      val qx = cx + ox
      val qz = cz + oz
      staticBoxes += PropBoxSpec(qx, 0.065f, qz, 25.2f, 0.13f, 25.2f, curbStone, MaterialSurface.TILE, castShadow = false)
      staticBoxes += PropBoxSpec(qx, 0.138f, qz, 24.4f, 0.016f, 24.4f, sidewalkLight, MaterialSurface.TILE, castShadow = false)
      walkableFloors += WalkableFloorSpec(qx - 12.6f, qz - 12.6f, qx + 12.6f, qz + 12.6f, 0.146f, tag = tag)
    }

    // Boulevard Corner Streetlamps
    val warmLamp = floatArrayOf(1.0f, 0.88f, 0.58f)
    val cyanLamp = floatArrayOf(0.32f, 0.90f, 0.98f)
    val lampSpots =
      listOf(
        Triple(-6.8f, 6.8f, 45f),
        Triple(6.8f, 6.8f, -45f),
        Triple(6.8f, -6.8f, -135f),
        Triple(-6.8f, -6.8f, 135f),
        Triple(-26f, 6.6f, 0f),
        Triple(26f, -6.6f, 180f),
        Triple(-6.6f, -26f, 90f),
        Triple(6.6f, 26f, -90f),
      )
    lampSpots.forEachIndexed { idx, (lx, lz, yaw) ->
      streetLights += StreetLightSpec(cx + lx, cz + lz, yaw, if (idx % 2 == 0) warmLamp else cyanLamp)
      circles += CircleCollider(cx + lx, cz + lz, 0.36f, "City Streetlight")
    }
  }

  private fun buildCityHospitalAndHelipad(
    cx: Float,
    cz: Float,
    staticBoxes: MutableList<PropBoxSpec>,
    staticCylinders: MutableList<PropCylinderSpec>,
    glassBoxes: MutableList<PropBoxSpec>,
    aabbs: MutableList<AabbCollider>,
    walkableFloors: MutableList<WalkableFloorSpec>,
  ) {
    val hx = cx - 18.2f
    val hz = cz + 18.2f
    val cream = floatArrayOf(0.95f, 0.93f, 0.88f)
    val hospRed = floatArrayOf(0.88f, 0.20f, 0.22f)
    val trimWhite = floatArrayOf(0.98f, 0.98f, 0.99f)
    val glassBlue = floatArrayOf(0.48f, 0.82f, 0.96f)
    val roofDark = floatArrayOf(0.34f, 0.36f, 0.40f)
    val helipadYellow = floatArrayOf(0.98f, 0.82f, 0.22f)
    val steelGray = floatArrayOf(0.46f, 0.50f, 0.56f)

    // Main 2-Story Hospital Mass (17m x 6.2m x 12.6m)
    val wallH = 6.2f
    staticBoxes += PropBoxSpec(hx, 0.15f + wallH * 0.5f, hz, 17.0f, wallH, 12.6f, cream, MaterialSurface.STUCCO)
    aabbs += AabbCollider(hx - 8.5f, hz - 6.3f, hx + 8.5f, hz + 6.3f, 0f, wallH + 0.6f, "City Hospital Main Wing")

    // Bright Red Emergency Corner Wing facing Intersection (+X / -Z face)
    staticBoxes += PropBoxSpec(hx + 5.8f, 0.15f + wallH * 0.5f, hz - 4.6f, 5.6f, wallH - 0.02f, 3.6f, hospRed, MaterialSurface.STUCCO)
    aabbs += AabbCollider(hx + 3.0f, hz - 6.42f, hx + 8.6f, hz - 2.75f, 0f, wallH + 0.6f, "City Hospital Red Wing")

    // Iconic Front + HOSPITAL Sign Board facing North (-Z toward street)
    staticBoxes += PropBoxSpec(hx + 3.8f, 4.35f, hz - 6.46f, 7.6f, 1.45f, 0.20f, hospRed, MaterialSurface.STUCCO)
    // White Cross + Emblem Square (staggered >= 0.02m in Z so bars never share coplanar faces)
    staticBoxes += PropBoxSpec(hx + 1.0f, 4.35f, hz - 6.59f, 1.15f, 1.15f, 0.06f, trimWhite, MaterialSurface.EMISSIVE, emissive = 0.7f, castShadow = false)
    staticBoxes += PropBoxSpec(hx + 1.0f, 4.35f, hz - 6.65f, 0.26f, 0.80f, 0.04f, hospRed, MaterialSurface.EMISSIVE, emissive = 0.75f, castShadow = false)
    staticBoxes += PropBoxSpec(hx + 1.0f, 4.35f, hz - 6.70f, 0.80f, 0.26f, 0.04f, hospRed, MaterialSurface.EMISSIVE, emissive = 0.75f, castShadow = false)
    // Emissive Sign Accent Bar
    staticBoxes += PropBoxSpec(hx + 4.7f, 4.35f, hz - 6.60f, 4.6f, 0.62f, 0.08f, trimWhite, MaterialSurface.EMISSIVE, emissive = 0.75f, castShadow = false)

    // Hospital Entrance Canopy + Glass Windows
    staticBoxes += PropBoxSpec(hx - 2.6f, 3.15f, hz - 6.95f, 5.2f, 0.34f, 1.45f, trimWhite, MaterialSurface.SLATE)
    glassBoxes += PropBoxSpec(hx - 2.6f, 1.55f, hz - 6.38f, 3.6f, 2.5f, 0.14f, glassBlue, MaterialSurface.GLASS, castShadow = false)
    for (wx in listOf(-6.2f, 0.6f, 5.6f)) {
      glassBoxes += PropBoxSpec(hx + wx, 1.95f, hz - 6.38f, 2.0f, 1.4f, 0.14f, glassBlue, MaterialSurface.GLASS, castShadow = false)
      glassBoxes += PropBoxSpec(hx + wx, 5.15f, hz - 6.38f, 2.0f, 1.35f, 0.14f, glassBlue, MaterialSurface.GLASS, castShadow = false)
    }

    // Walkable Hospital Roof & Marked H Helipad
    val roofY = 0.15f + wallH + 0.18f
    staticBoxes += PropBoxSpec(hx, roofY, hz, 17.6f, 0.34f, 13.2f, roofDark, MaterialSurface.SLATE)
    val roofTop = roofY + 0.17f
    walkableFloors += WalkableFloorSpec(hx - 8.8f, hz - 6.6f, hx + 8.8f, hz + 6.6f, roofTop, tag = "Hospital Rooftop Helipad")

    // Exterior Steel Stair Ramp on West wall to reach Helipad
    val stairX = hx - 9.8f
    staticBoxes += PropBoxSpec(stairX, (0.15f + roofTop) * 0.5f, hz, 2.0f, 0.24f, 11.2f, steelGray, MaterialSurface.SLATE)
    walkableFloors +=
      WalkableFloorSpec(
        minX = stairX - 1.0f,
        minZ = hz - 5.6f,
        maxX = stairX + 1.0f,
        maxZ = hz + 5.6f,
        baseElevationY = 0.15f,
        endElevationY = roofTop,
        rampAxis = RampAxis.POS_Z,
        tag = "Hospital Helipad Stairs",
      )

    // Circular H Helipad Marking (staggered +0.02m cleanly)
    val padX = hx - 1.6f
    val padZ = hz - 0.2f
    staticCylinders += PropCylinderSpec(padX, roofTop + 0.03f, padZ, 4.3f, 0.04f, floatArrayOf(0.24f, 0.26f, 0.30f), MaterialSurface.ASPHALT)
    staticBoxes += PropBoxSpec(padX - 1.15f, roofTop + 0.065f, padZ, 0.44f, 0.025f, 3.4f, helipadYellow, MaterialSurface.EMISSIVE, emissive = 0.55f, castShadow = false)
    staticBoxes += PropBoxSpec(padX + 1.15f, roofTop + 0.065f, padZ, 0.44f, 0.025f, 3.4f, helipadYellow, MaterialSurface.EMISSIVE, emissive = 0.55f, castShadow = false)
    staticBoxes += PropBoxSpec(padX, roofTop + 0.065f, padZ, 1.82f, 0.025f, 0.44f, helipadYellow, MaterialSurface.EMISSIVE, emissive = 0.55f, castShadow = false)

    // Rooftop HVAC unit on East side
    staticBoxes += PropBoxSpec(hx + 6.2f, roofTop + 0.55f, hz + 3.2f, 2.4f, 1.08f, 2.2f, floatArrayOf(0.62f, 0.66f, 0.72f), MaterialSurface.SLATE)
    aabbs += AabbCollider(hx + 5.0f, hz + 2.1f, hx + 7.4f, hz + 4.3f, roofTop, roofTop + 1.2f, "Hospital Roof HVAC")

    // 3D Red & White Rescue Helicopter Parked on Helipad
    val heliX = padX
    val heliZ = padZ
    val heliBaseY = roofTop + 0.08f
    staticBoxes += PropBoxSpec(heliX - 0.75f, heliBaseY + 0.14f, heliZ, 0.12f, 0.10f, 3.2f, steelGray, MaterialSurface.SLATE)
    staticBoxes += PropBoxSpec(heliX + 0.75f, heliBaseY + 0.14f, heliZ, 0.12f, 0.10f, 3.2f, steelGray, MaterialSurface.SLATE)
    staticBoxes += PropBoxSpec(heliX, heliBaseY + 0.92f, heliZ + 0.25f, 1.65f, 1.18f, 3.1f, hospRed, MaterialSurface.CAR_PAINT, yawDeg = 22f)
    staticBoxes += PropBoxSpec(heliX, heliBaseY + 1.38f, heliZ + 0.25f, 1.42f, 0.34f, 2.7f, trimWhite, MaterialSurface.CAR_PAINT, yawDeg = 22f)
    glassBoxes += PropBoxSpec(heliX, heliBaseY + 0.98f, heliZ - 1.15f, 1.38f, 0.78f, 1.1f, glassBlue, MaterialSurface.GLASS, yawDeg = 22f, castShadow = false)
    // Tail Boom & Fin
    staticBoxes += PropBoxSpec(heliX + 0.95f, heliBaseY + 1.05f, heliZ + 2.55f, 0.34f, 0.34f, 3.0f, trimWhite, MaterialSurface.CAR_PAINT, yawDeg = 22f)
    staticBoxes += PropBoxSpec(heliX + 1.48f, heliBaseY + 1.55f, heliZ + 3.85f, 0.14f, 1.05f, 0.65f, hospRed, MaterialSurface.CAR_PAINT, yawDeg = 22f)
    // Main Rotor Mast & Crossed Blades
    staticCylinders += PropCylinderSpec(heliX, heliBaseY + 1.78f, heliZ + 0.25f, 0.16f, 0.44f, steelGray, MaterialSurface.SLATE)
    staticBoxes += PropBoxSpec(heliX, heliBaseY + 2.04f, heliZ + 0.25f, 5.8f, 0.05f, 0.22f, steelGray, MaterialSurface.SLATE, yawDeg = 15f)
    staticBoxes += PropBoxSpec(heliX, heliBaseY + 2.10f, heliZ + 0.25f, 0.22f, 0.05f, 5.8f, steelGray, MaterialSurface.SLATE, yawDeg = 15f)
    aabbs += AabbCollider(heliX - 1.5f, heliZ - 1.8f, heliX + 1.5f, heliZ + 2.2f, roofTop, heliBaseY + 2.2f, "Hospital Rescue Helicopter")
  }

  private fun buildCityPolicePrecinct(
    cx: Float,
    cz: Float,
    staticBoxes: MutableList<PropBoxSpec>,
    glassBoxes: MutableList<PropBoxSpec>,
    aabbs: MutableList<AabbCollider>,
    walkableFloors: MutableList<WalkableFloorSpec>,
  ) {
    val px = cx + 21.4f
    val pz = cz + 21.4f
    val precinctWhite = floatArrayOf(0.90f, 0.92f, 0.95f)
    val policeBlue = floatArrayOf(0.14f, 0.34f, 0.78f)
    val neonBlue = floatArrayOf(0.24f, 0.68f, 1.0f)
    val sirenRed = floatArrayOf(1.0f, 0.18f, 0.24f)
    val goldBadge = floatArrayOf(0.96f, 0.78f, 0.22f)
    val parkingAsphalt = floatArrayOf(0.32f, 0.34f, 0.38f)
    val glassBlue = floatArrayOf(0.46f, 0.80f, 0.98f)

    // Paved Police Parking Forecourt at (cx + 14.5, cz + 12.0)
    staticBoxes += PropBoxSpec(cx + 15.8f, 0.152f, cz + 13.0f, 16.5f, 0.02f, 10.6f, parkingAsphalt, MaterialSurface.ASPHALT, castShadow = false)
    for (bx in listOf(cx + 10.2f, cx + 14.8f, cx + 19.4f)) {
      staticBoxes += PropBoxSpec(bx, 0.168f, cz + 11.4f, 0.16f, 0.012f, 4.8f, floatArrayOf(0.95f, 0.95f, 0.96f), MaterialSurface.STUCCO, castShadow = false)
    }

    // 2-Story City Police Station Building
    val wallH = 6.0f
    staticBoxes += PropBoxSpec(px, 0.15f + wallH * 0.5f, pz, 13.4f, wallH, 10.6f, precinctWhite, MaterialSurface.STUCCO)
    aabbs += AabbCollider(px - 6.7f, pz - 5.3f, px + 6.7f, pz + 5.3f, 0f, wallH + 0.6f, "City Police Station")

    // Blue Roof Band + Facade POLICE Banner facing North (-Z toward parking lot)
    staticBoxes += PropBoxSpec(px, 4.35f, pz - 5.42f, 6.8f, 1.65f, 0.22f, policeBlue, MaterialSurface.SLATE)
    staticBoxes += PropBoxSpec(px - 1.9f, 4.35f, pz - 5.56f, 0.75f, 0.85f, 0.08f, goldBadge, MaterialSurface.EMISSIVE, emissive = 0.65f, castShadow = false)
    staticBoxes += PropBoxSpec(px + 0.6f, 4.35f, pz - 5.56f, 3.6f, 0.65f, 0.08f, floatArrayOf(0.95f, 0.97f, 1.0f), MaterialSurface.EMISSIVE, emissive = 0.8f, castShadow = false)

    // Storefront Glass Lobby & Side Windows
    glassBoxes += PropBoxSpec(px, 1.55f, pz - 5.36f, 4.4f, 2.4f, 0.14f, glassBlue, MaterialSurface.GLASS, castShadow = false)
    glassBoxes += PropBoxSpec(px - 4.8f, 1.85f, pz - 5.36f, 2.0f, 1.4f, 0.14f, glassBlue, MaterialSurface.GLASS, castShadow = false)
    glassBoxes += PropBoxSpec(px + 4.8f, 1.85f, pz - 5.36f, 2.0f, 1.4f, 0.14f, glassBlue, MaterialSurface.GLASS, castShadow = false)
    glassBoxes += PropBoxSpec(px - 6.76f, 2.4f, pz, 0.14f, 1.8f, 4.8f, glassBlue, MaterialSurface.GLASS, castShadow = false)

    // Roof Parapet + Siren Beacons
    val roofY = 0.15f + wallH + 0.18f
    staticBoxes += PropBoxSpec(px, roofY, pz, 14.0f, 0.34f, 11.2f, floatArrayOf(0.28f, 0.31f, 0.36f), MaterialSurface.SLATE)
    walkableFloors += WalkableFloorSpec(px - 7.0f, pz - 5.6f, px + 7.0f, pz + 5.6f, roofY + 0.17f, tag = "City Police Roof")
    staticBoxes += PropBoxSpec(px - 4.2f, roofY + 0.42f, pz - 4.6f, 0.85f, 0.45f, 0.45f, sirenRed, MaterialSurface.EMISSIVE, emissive = 1.2f, castShadow = false)
    staticBoxes += PropBoxSpec(px + 4.2f, roofY + 0.42f, pz - 4.6f, 0.85f, 0.45f, 0.45f, neonBlue, MaterialSurface.EMISSIVE, emissive = 1.2f, castShadow = false)

    // 2 Static Parked Police Patrol Cruisers on Forecourt (visual landmarks; sim.policeCars stays empty!)
    val cruiserSpots = listOf(Triple(cx + 12.2f, cz + 12.2f, -18f), Triple(cx + 17.0f, cz + 11.6f, -14f))
    for ((vx, vz, yaw) in cruiserSpots) {
      staticBoxes += PropBoxSpec(vx, 0.56f, vz, 1.85f, 0.62f, 4.1f, policeBlue, MaterialSurface.CAR_PAINT, yawDeg = yaw)
      staticBoxes += PropBoxSpec(vx, 0.62f, vz, 1.88f, 0.52f, 1.65f, precinctWhite, MaterialSurface.CAR_PAINT, yawDeg = yaw)
      staticBoxes += PropBoxSpec(vx, 1.06f, vz - 0.12f, 1.54f, 0.46f, 1.95f, precinctWhite, MaterialSurface.CAR_PAINT, yawDeg = yaw)
      staticBoxes += PropBoxSpec(vx - 0.38f, 1.36f, vz - 0.12f, 0.55f, 0.16f, 0.24f, sirenRed, MaterialSurface.EMISSIVE, yawDeg = yaw, emissive = 1.1f, castShadow = false)
      staticBoxes += PropBoxSpec(vx + 0.38f, 1.36f, vz - 0.12f, 0.55f, 0.16f, 0.24f, neonBlue, MaterialSurface.EMISSIVE, yawDeg = yaw, emissive = 1.1f, castShadow = false)
      aabbs += AabbCollider(vx - 1.2f, vz - 2.1f, vx + 1.2f, vz + 2.1f, 0f, 1.5f, "Parked City Cruiser")
    }
  }

  private fun buildFountainParkIndiaBillboardAndAmusement(
    cx: Float,
    cz: Float,
    staticBoxes: MutableList<PropBoxSpec>,
    staticCylinders: MutableList<PropCylinderSpec>,
    aabbs: MutableList<AabbCollider>,
    circles: MutableList<CircleCollider>,
    walkableFloors: MutableList<WalkableFloorSpec>,
  ) {
    val fx = cx + 14.8f
    val fz = cz - 14.2f
    val parkGrass = floatArrayOf(0.28f, 0.64f, 0.26f)
    val stoneWalk = floatArrayOf(0.84f, 0.78f, 0.68f)
    val fountainRim = floatArrayOf(0.86f, 0.88f, 0.90f)
    val waterBlue = floatArrayOf(0.18f, 0.74f, 0.96f)
    val jetGlow = floatArrayOf(0.82f, 0.96f, 1.0f)

    // Lush Green Park Turf + Sandstone Cross Walkways around Central Fountain (split N/S arms clear of E/W walkway)
    staticBoxes += PropBoxSpec(cx + 15.6f, 0.158f, cz - 15.6f, 17.6f, 0.022f, 17.6f, parkGrass, MaterialSurface.GRASS, castShadow = false)
    staticBoxes += PropBoxSpec(fx, 0.180f, fz, 13.8f, 0.020f, 3.2f, stoneWalk, MaterialSurface.TILE, castShadow = false)
    staticBoxes += PropBoxSpec(fx, 0.180f, fz - 4.26f, 3.2f, 0.020f, 5.26f, stoneWalk, MaterialSurface.TILE, castShadow = false)
    staticBoxes += PropBoxSpec(fx, 0.180f, fz + 4.26f, 3.2f, 0.020f, 5.26f, stoneWalk, MaterialSurface.TILE, castShadow = false)
    walkableFloors += WalkableFloorSpec(fx - 9f, fz - 9f, fx + 9f, fz + 9f, 0.190f, tag = "City Fountain Plaza")

    // Circular Fountain Basin + Aqua Water + Central Jet Spire
    staticCylinders += PropCylinderSpec(fx, 0.42f, fz, 4.3f, 0.48f, fountainRim, MaterialSurface.TILE)
    staticCylinders += PropCylinderSpec(fx, 0.56f, fz, 3.8f, 0.28f, waterBlue, MaterialSurface.WATER)
    staticCylinders += PropCylinderSpec(fx, 1.05f, fz, 1.15f, 1.2f, fountainRim, MaterialSurface.STUCCO)
    staticCylinders += PropCylinderSpec(fx, 2.35f, fz, 0.42f, 2.2f, jetGlow, MaterialSurface.EMISSIVE, emissive = 0.85f)
    staticCylinders += PropCylinderSpec(fx, 3.55f, fz, 1.05f, 0.45f, jetGlow, MaterialSurface.EMISSIVE, emissive = 0.75f)
    circles += CircleCollider(fx, fz, 4.35f, "City Park Fountain", 0f, 3.8f)

    // Giant 3-Pillared "INDIA" Tricolor Billboard (Saffron / White / Green)
    val bx = cx + 22.8f
    val bz = cz - 18.8f
    val bYaw = -36f
    val darkFrame = floatArrayOf(0.14f, 0.16f, 0.20f)
    val saffron = floatArrayOf(0.98f, 0.56f, 0.16f)
    val flagWhite = floatArrayOf(0.97f, 0.97f, 0.99f)
    val flagGreen = floatArrayOf(0.14f, 0.64f, 0.28f)
    val navyWheel = floatArrayOf(0.10f, 0.22f, 0.62f)
    for (pOff in listOf(-2.4f, 0f, 2.4f)) {
      val rad = bYaw * PI.toFloat() / 180f
      val px = bx + pOff * cos(rad)
      val pz = bz - pOff * sin(rad)
      staticCylinders += PropCylinderSpec(px, 2.2f, pz, 0.34f, 4.2f, darkFrame, MaterialSurface.SLATE)
      circles += CircleCollider(px, pz, 0.42f, "INDIA Billboard Pillar", 0f, 4.5f)
    }
    staticBoxes += PropBoxSpec(bx, 6.2f, bz, 8.2f, 4.4f, 0.44f, darkFrame, MaterialSurface.SLATE, yawDeg = bYaw)
    staticBoxes += PropBoxSpec(bx, 7.52f, bz, 7.6f, 1.25f, 0.52f, saffron, MaterialSurface.EMISSIVE, yawDeg = bYaw, emissive = 0.35f, castShadow = false)
    staticBoxes += PropBoxSpec(bx, 6.20f, bz, 7.6f, 1.25f, 0.52f, flagWhite, MaterialSurface.EMISSIVE, yawDeg = bYaw, emissive = 0.45f, castShadow = false)
    staticBoxes += PropBoxSpec(bx, 4.88f, bz, 7.6f, 1.25f, 0.52f, flagGreen, MaterialSurface.EMISSIVE, yawDeg = bYaw, emissive = 0.35f, castShadow = false)
    staticBoxes += PropBoxSpec(bx, 6.20f, bz, 0.95f, 0.95f, 0.58f, navyWheel, MaterialSurface.EMISSIVE, yawDeg = bYaw, emissive = 0.55f, castShadow = false)

    // Brick Orange Mid-Rise Building beside Park
    val brickOrange = floatArrayOf(0.84f, 0.42f, 0.22f)
    staticBoxes += PropBoxSpec(cx + 26.8f, 4.5f, cz - 10.6f, 6.8f, 8.7f, 6.6f, brickOrange, MaterialSurface.STUCCO)
    aabbs += AabbCollider(cx + 23.4f, cz - 13.9f, cx + 30.2f, cz - 7.3f, 0f, 9.0f, "City Brick Apartment")

    // Iconic City Ferris Wheel at (cx + 27.2, cz - 26.8)
    val fwx = cx + 27.2f
    val fwz = cz - 26.8f
    val hubY = 7.4f
    val wheelR = 5.4f
    val wheelSteel = floatArrayOf(0.92f, 0.94f, 0.96f)
    val podRed = floatArrayOf(0.92f, 0.22f, 0.26f)
    val podBlue = floatArrayOf(0.22f, 0.56f, 0.94f)
    staticBoxes += PropBoxSpec(fwx - 1.8f, 3.96f, fwz, 0.42f, 7.6f, 0.42f, wheelSteel, MaterialSurface.SLATE)
    staticBoxes += PropBoxSpec(fwx + 1.8f, 3.96f, fwz, 0.42f, 7.6f, 0.42f, wheelSteel, MaterialSurface.SLATE)
    staticCylinders += PropCylinderSpec(fwx, hubY, fwz, 0.55f, 1.8f, podRed, MaterialSurface.SLATE)
    for (i in 0 until 10) {
      val ang = i * (2f * PI.toFloat() / 10f)
      val gx = fwx + cos(ang) * wheelR
      val gy = hubY + sin(ang) * wheelR
      // Spoke bar & outer cabin pod
      staticBoxes += PropBoxSpec(fwx + cos(ang) * wheelR * 0.5f, hubY + sin(ang) * wheelR * 0.5f, fwz, 0.16f, 0.16f, 0.16f, wheelSteel, MaterialSurface.SLATE)
      staticBoxes += PropBoxSpec(gx, gy, fwz, 0.95f, 1.05f, 1.15f, if (i % 2 == 0) podRed else podBlue, MaterialSurface.CAR_PAINT)
    }
    aabbs += AabbCollider(fwx - 3.6f, fwz - 1.4f, fwx + 3.6f, fwz + 1.4f, 0f, 13.5f, "City Ferris Wheel")

    // Red & White Lattice Radio / Telecom Tower at (cx + 12.2, cz - 27.2)
    val rtx = cx + 12.2f
    val rtz = cz - 27.2f
    for (tier in 0 until 6) {
      val tY = 1.6f + tier * 2.8f
      val w = (2.8f - tier * 0.34f).coerceAtLeast(0.8f)
      val col = if (tier % 2 == 0) podRed else wheelSteel
      staticBoxes += PropBoxSpec(rtx, tY, rtz, w, 2.65f, w, col, MaterialSurface.SLATE)
    }
    staticCylinders += PropCylinderSpec(rtx, 19.6f, rtz, 0.18f, 3.6f, wheelSteel, MaterialSurface.SLATE)
    staticBoxes += PropBoxSpec(rtx, 21.55f, rtz, 0.46f, 0.46f, 0.46f, podRed, MaterialSurface.EMISSIVE, emissive = 1.45f, castShadow = false)
    circles += CircleCollider(rtx, rtz, 1.8f, "City Radio Tower", 0f, 22f)
  }

  private fun buildCitySkylineTowers(
    cx: Float,
    cz: Float,
    staticBoxes: MutableList<PropBoxSpec>,
    staticCylinders: MutableList<PropCylinderSpec>,
    glassBoxes: MutableList<PropBoxSpec>,
    aabbs: MutableList<AabbCollider>,
  ) {
    val stoneCream = floatArrayOf(0.86f, 0.85f, 0.80f)
    val towerSlate = floatArrayOf(0.28f, 0.34f, 0.42f)
    val glassSky = floatArrayOf(0.42f, 0.78f, 0.98f)
    val gameOnBlue = floatArrayOf(0.18f, 0.28f, 0.76f)
    val gameOnGold = floatArrayOf(0.98f, 0.76f, 0.18f)
    val gameOnViolet = floatArrayOf(0.56f, 0.24f, 0.88f)

    // 1. Municipal Civic Hall near NW Intersection Corner
    val mx = cx - 11.4f
    val mz = cz - 11.2f
    staticBoxes += PropBoxSpec(mx, 2.75f, mz, 8.2f, 5.2f, 7.2f, stoneCream, MaterialSurface.STUCCO)
    glassBoxes += PropBoxSpec(mx, 2.4f, mz + 3.68f, 5.8f, 3.0f, 0.14f, glassSky, MaterialSurface.GLASS, castShadow = false)
    aabbs += AabbCollider(mx - 4.1f, mz - 3.6f, mx + 4.1f, mz + 3.6f, 0f, 5.5f, "City Civic Hall")

    // 2. "GAME ON" Commercial High-Rise Tower
    val gx = cx - 22.0f
    val gz = cz - 13.4f
    staticBoxes += PropBoxSpec(gx, 7.5f, gz, 8.4f, 14.7f, 8.2f, towerSlate, MaterialSurface.SLATE)
    glassBoxes += PropBoxSpec(gx, 7.6f, gz + 4.18f, 6.8f, 12.2f, 0.14f, glassSky, MaterialSurface.GLASS, castShadow = false)
    // Framed "GAME ON" Billboard Panel on East/South Face
    staticBoxes += PropBoxSpec(gx + 4.26f, 8.6f, gz, 0.28f, 8.2f, 5.2f, gameOnBlue, MaterialSurface.EMISSIVE, emissive = 0.65f, castShadow = false)
    staticBoxes += PropBoxSpec(gx + 4.44f, 10.6f, gz, 0.12f, 1.35f, 4.0f, gameOnViolet, MaterialSurface.EMISSIVE, emissive = 0.85f, castShadow = false)
    staticBoxes += PropBoxSpec(gx + 4.44f, 6.2f, gz, 0.12f, 1.25f, 3.6f, gameOnGold, MaterialSurface.EMISSIVE, emissive = 0.95f, castShadow = false)
    aabbs += AabbCollider(gx - 4.2f, gz - 4.1f, gx + 4.2f, gz + 4.1f, 0f, 15.2f, "GAME ON Tower")

    // 3. Tall Central Glass Skyscraper Spire (23.5m high!)
    val sx = cx - 14.8f
    val sz = cz - 25.4f
    staticBoxes += PropBoxSpec(sx, 8.2f, sz, 9.0f, 16.1f, 8.8f, towerSlate, MaterialSurface.SLATE)
    glassBoxes += PropBoxSpec(sx, 8.2f, sz + 4.48f, 7.6f, 14.4f, 0.14f, glassSky, MaterialSurface.GLASS, castShadow = false)
    glassBoxes += PropBoxSpec(sx + 4.58f, 8.2f, sz, 0.14f, 14.4f, 7.4f, glassSky, MaterialSurface.GLASS, castShadow = false)
    staticBoxes += PropBoxSpec(sx, 18.8f, sz, 6.2f, 5.0f, 6.0f, stoneCream, MaterialSurface.STUCCO)
    staticCylinders += PropCylinderSpec(sx, 23.6f, sz, 0.24f, 4.6f, floatArrayOf(0.88f, 0.90f, 0.94f), MaterialSurface.SLATE)
    aabbs += AabbCollider(sx - 4.5f, sz - 4.4f, sx + 4.5f, sz + 4.4f, 0f, 22f, "Central Glass Skyscraper")

    // 4. West Mid-Rise Office Block
    val ox = cx - 26.8f
    val oz = cz - 25.4f
    staticBoxes += PropBoxSpec(ox, 5.4f, oz, 6.8f, 10.5f, 7.4f, stoneCream, MaterialSurface.STUCCO)
    glassBoxes += PropBoxSpec(ox, 5.6f, oz + 3.78f, 5.2f, 8.0f, 0.14f, glassSky, MaterialSurface.GLASS, castShadow = false)
    aabbs += AabbCollider(ox - 3.4f, oz - 3.7f, ox + 3.4f, oz + 3.7f, 0f, 11f, "City West Office Tower")
  }

  private fun populateCityBoulevardTrees(
    cx: Float,
    cz: Float,
    trees: MutableList<TreeSpec>,
    circles: MutableList<CircleCollider>,
  ) {
    val treeSpots =
      listOf(
        Pair(-8.2f, 8.2f),
        Pair(8.2f, 8.2f),
        Pair(8.2f, -8.2f),
        Pair(-8.2f, -8.2f),
        Pair(-28.6f, 7.4f),
        Pair(-28.6f, -7.4f),
        Pair(28.6f, 7.4f),
        Pair(8.0f, -21.2f),
        Pair(21.5f, -7.4f),
        Pair(7.6f, 22.8f),
        Pair(-7.6f, 26.2f),
        Pair(27.8f, 10.8f),
      )
    treeSpots.forEachIndexed { idx, (ox, oz) ->
      val tx = cx + ox
      val tz = cz + oz
      trees += TreeSpec(tx, tz, 5.4f + (idx % 3) * 0.7f, idx * 47f, TreeKind.TROPICAL_SHADE)
      circles += CircleCollider(tx, tz, 0.68f, "City Boulevard Tree")
    }
  }
}

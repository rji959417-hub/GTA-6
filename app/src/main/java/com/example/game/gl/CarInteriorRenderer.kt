package com.example.game.gl

import android.opengl.GLES20
import android.opengl.Matrix
import com.example.game.state.VehicleCameraMode
import com.example.game.state.VehicleRuntimeState
import com.example.game.world.CharacterAppearance
import com.example.game.world.MaterialSurface
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Renders a realistic, responsive 3D supercar interior cockpit aligned to the vehicle's base matrix.
 * Supports:
 * - EXTERIOR: lightweight dash, seats, and turning steering wheel visible through tinted windows.
 * - CABIN: full detailed cockpit around the seated hero character.
 * - COCKPIT: full cockpit + matching painted hood + live animated gauges + driver's sleeves/hands gripping
 *   and rotating with the steering wheel rim at 9-and-3.
 */
class CarInteriorRenderer(
  private val boxMesh: Mesh,
  private val cylinderMesh: Mesh,
) {
  private val localMat = FloatArray(16)
  private val worldMat = FloatArray(16)
  private val wheelMat = FloatArray(16)
  private val wheelCarLocal = FloatArray(16)
  private val clusterMat = FloatArray(16)
  private val dialMat = FloatArray(16)
  private val handLocal = FloatArray(4)
  private val leftHandCar = FloatArray(4)
  private val rightHandCar = FloatArray(4)
  private val tmpSegMat = FloatArray(16)

  // Color palette (no per-frame allocations)
  private val dashDark = floatArrayOf(0.085f, 0.090f, 0.105f)
  private val leatherSlate = floatArrayOf(0.115f, 0.120f, 0.135f)
  private val carpetBlack = floatArrayOf(0.055f, 0.058f, 0.068f)
  private val carbonGrey = floatArrayOf(0.15f, 0.16f, 0.18f)
  private val brushedMetal = floatArrayOf(0.62f, 0.65f, 0.70f)
  private val seatAccentRed = floatArrayOf(0.84f, 0.16f, 0.18f)
  private val dialFaceDark = floatArrayOf(0.03f, 0.04f, 0.06f)
  private val cyanGlow = floatArrayOf(0.08f, 0.88f, 0.98f)
  private val goldGlow = floatArrayOf(0.98f, 0.76f, 0.18f)
  private val redGlow = floatArrayOf(0.98f, 0.22f, 0.20f)
  private val greenGlow = floatArrayOf(0.18f, 0.92f, 0.45f)
  private val whiteTick = floatArrayOf(0.92f, 0.95f, 0.99f)
  private val screenGlass = floatArrayOf(0.04f, 0.09f, 0.14f)
  private val gloveDark = floatArrayOf(0.12f, 0.125f, 0.14f)
  private val defaultSkin = floatArrayOf(0.78f, 0.56f, 0.42f)
  private val defaultSleeve = floatArrayOf(0.18f, 0.20f, 0.26f)
  private val mirrorGlass = floatArrayOf(0.32f, 0.42f, 0.52f)
  private val wiperBlack = floatArrayOf(0.06f, 0.06f, 0.07f)

  fun draw(
    car: VehicleRuntimeState,
    baseMatrix: FloatArray,
    bodyColor: FloatArray,
    trimColor: FloatArray,
    cameraMode: VehicleCameraMode,
    playerAppearance: CharacterAppearance?,
    isAccelerating: Boolean,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
    uUseBaseTex: Int,
  ) {
    if (uUseBaseTex >= 0) {
      GLES20.glUniform1f(uUseBaseTex, 0f)
    }

    val isExterior = cameraMode == VehicleCameraMode.EXTERIOR
    val isCockpit = cameraMode == VehicleCameraMode.COCKPIT
    val fullInterior = !isExterior

    val speedMs = kotlin.math.hypot(car.forwardSpeed, car.lateralSpeed)
    val speedKmh = speedMs * 3.6f
    val maxSpeedKmh = (car.maxSpeed * 1.35f * 3.6f).coerceAtLeast(160f)
    val speedNorm = (speedKmh / maxSpeedKmh).coerceIn(0f, 1.1f)
    val steerDeg = Math.toDegrees(car.steerAngle.toDouble()).toFloat().coerceIn(-35f, 35f)
    // Negative Z rotation turns 12-o'clock marker toward +X (driver's LEFT) when steering left (steerAngle > 0).
    val wheelTurnDeg = (-steerDeg * 3.8f).coerceIn(-135f, 135f)

    // Simulated gear & RPM for authentic tach needle + shift LEDs
    val gearNorm =
      when {
        car.forwardSpeed < -0.6f -> (speedNorm * 2.2f).coerceIn(0.18f, 0.92f)
        speedMs < 0.6f -> 0.14f + if (isAccelerating) 0.22f else 0f
        else -> {
          val ratio = (speedMs / car.maxSpeed.coerceAtLeast(1f)).coerceIn(0f, 1.35f)
          val g = (ratio * 4.5f) % 1f
          (0.32f + g * 0.58f + if (car.isBoosting) 0.12f else 0f).coerceIn(0.18f, 1.0f)
        }
      }
    val accentColor = if (car.isBoosting) goldGlow else cyanGlow

    // 1. Floorpan, sills & firewall (keep cabin enclosed with zero road gaps)
    if (fullInterior) {
      setMat(MaterialSurface.SLATE.id, 0f, 0.08f, 0.88f, carpetBlack, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
      drawBox(baseMatrix, 0f, 0.21f, 0.04f, 1.48f, 0.06f, 1.62f, uModel) // Floor
      drawBox(baseMatrix, 0f, 0.52f, 0.86f, 1.48f, 0.62f, 0.10f, uModel) // Front firewall

      // Left & right side sills + inner door cards
      drawBox(baseMatrix, -0.76f, 0.36f, 0.04f, 0.10f, 0.30f, 1.62f, uModel)
      drawBox(baseMatrix, 0.76f, 0.36f, 0.04f, 0.10f, 0.30f, 1.62f, uModel)
      setMat(MaterialSurface.SLATE.id, 0f, 0.14f, 0.70f, leatherSlate, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
      drawBox(baseMatrix, -0.76f, 0.62f, 0.04f, 0.09f, 0.34f, 1.56f, uModel) // Driver door panel
      drawBox(baseMatrix, 0.76f, 0.62f, 0.04f, 0.09f, 0.34f, 1.56f, uModel) // Passenger door panel
      // Armrests
      drawBox(baseMatrix, -0.69f, 0.59f, -0.02f, 0.09f, 0.06f, 0.74f, uModel)
      drawBox(baseMatrix, 0.69f, 0.59f, -0.02f, 0.09f, 0.06f, 0.74f, uModel)
      // Ambient door LED strips
      setMat(MaterialSurface.EMISSIVE.id, 0.82f, 0.2f, 0.2f, accentColor, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
      drawBox(baseMatrix, -0.708f, 0.675f, 0.08f, 0.012f, 0.014f, 1.04f, uModel)
      drawBox(baseMatrix, 0.708f, 0.675f, 0.08f, 0.012f, 0.014f, 1.04f, uModel)
      // Brushed metal door pull handles
      setMat(MaterialSurface.SLATE.id, 0f, 0.78f, 0.26f, brushedMetal, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
      drawBox(baseMatrix, -0.70f, 0.665f, 0.16f, 0.026f, 0.024f, 0.13f, uModel)
      drawBox(baseMatrix, 0.70f, 0.665f, 0.16f, 0.026f, 0.024f, 0.13f, uModel)
      // Rear bulkhead behind seats
      setMat(MaterialSurface.SLATE.id, 0f, 0.10f, 0.82f, carpetBlack, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
      drawBox(baseMatrix, 0f, 0.56f, -0.76f, 1.48f, 0.74f, 0.08f, uModel)

      // Matching painted front hood & fenders visible through the windshield
      drawPaintedHoodAndPillars(baseMatrix, bodyColor, trimColor, uModel, uBaseColor, uMaterialType, uEmissive, uMetallic, uRoughness)
    }

    // 2. Sculpted Dashboard & Center Console
    drawDashboardAndConsole(
      car = car,
      baseMatrix = baseMatrix,
      accentColor = accentColor,
      isAccelerating = isAccelerating,
      fullInterior = fullInterior,
      uModel = uModel,
      uBaseColor = uBaseColor,
      uMaterialType = uMaterialType,
      uEmissive = uEmissive,
      uMetallic = uMetallic,
      uRoughness = uRoughness,
    )

    // 3. Sport Bucket Seats
    drawBucketSeat(baseMatrix, -0.35f, skipTopForCockpit = isCockpit, uModel, uBaseColor, uMaterialType, uEmissive, uMetallic, uRoughness)
    drawBucketSeat(baseMatrix, 0.35f, skipTopForCockpit = false, uModel, uBaseColor, uMaterialType, uEmissive, uMetallic, uRoughness)

    // 4. Live Instrument Cluster (RPM tach + Speedo + Gear strip + Shift LEDs)
    drawInstrumentCluster(
      car = car,
      baseMatrix = baseMatrix,
      speedNorm = speedNorm,
      gearNorm = gearNorm,
      accentColor = accentColor,
      uModel = uModel,
      uBaseColor = uBaseColor,
      uMaterialType = uMaterialType,
      uEmissive = uEmissive,
      uMetallic = uMetallic,
      uRoughness = uRoughness,
    )

    // 5. Steering Column + Flat-Bottom Racing Steering Wheel (rotates realistically with steerAngle)
    drawSteeringWheelAndHands(
      baseMatrix = baseMatrix,
      wheelTurnDeg = wheelTurnDeg,
      drawCockpitHands = isCockpit,
      appearance = playerAppearance,
      accentColor = accentColor,
      uModel = uModel,
      uBaseColor = uBaseColor,
      uMaterialType = uMaterialType,
      uEmissive = uEmissive,
      uMetallic = uMetallic,
      uRoughness = uRoughness,
    )

    GLES20.glUniform1f(uEmissive, 0f)
  }

  private fun drawPaintedHoodAndPillars(
    baseMatrix: FloatArray,
    bodyColor: FloatArray,
    trimColor: FloatArray,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
  ) {
    // Painted sculpted hood stretching ahead of the windshield
    setMat(MaterialSurface.CAR_PAINT.id, 0f, 0.58f, 0.22f, bodyColor, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotBox(baseMatrix, 0f, 0.72f, 1.44f, 4.2f, 0f, 0f, 1.48f, 0.08f, 1.38f, uModel)
    // Raised front fenders on left & right shoulders
    drawRotBox(baseMatrix, -0.70f, 0.76f, 1.38f, 5.2f, 0f, 0f, 0.24f, 0.12f, 1.36f, uModel)
    drawRotBox(baseMatrix, 0.70f, 0.76f, 1.38f, 5.2f, 0f, 0f, 0.24f, 0.12f, 1.36f, uModel)
    // Center power bulge
    drawRotBox(baseMatrix, 0f, 0.76f, 1.40f, 4.2f, 0f, 0f, 0.52f, 0.045f, 1.12f, uModel)

    // Hood heat-extractor vents
    setMat(MaterialSurface.SLATE.id, 0f, 0.28f, 0.44f, trimColor, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotBox(baseMatrix, -0.34f, 0.772f, 1.32f, 4.2f, 0f, 0f, 0.16f, 0.028f, 0.34f, uModel)
    drawRotBox(baseMatrix, 0.34f, 0.772f, 1.32f, 4.2f, 0f, 0f, 0.16f, 0.028f, 0.34f, uModel)

    // Windshield cowl & resting wiper blades
    setMat(MaterialSurface.SLATE.id, 0f, 0.15f, 0.65f, wiperBlack, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(baseMatrix, 0f, 0.758f, 0.79f, 1.48f, 0.036f, 0.12f, uModel)
    drawRotBox(baseMatrix, -0.22f, 0.785f, 0.78f, 0f, -8f, 0f, 0.52f, 0.016f, 0.024f, uModel)
    drawRotBox(baseMatrix, 0.26f, 0.785f, 0.77f, 0f, -10f, 0f, 0.48f, 0.016f, 0.024f, uModel)

    // Side mirrors visible outside the A-pillars
    setMat(MaterialSurface.CAR_PAINT.id, 0f, 0.52f, 0.24f, bodyColor, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(baseMatrix, -0.89f, 0.80f, 0.50f, 0.18f, 0.09f, 0.12f, uModel)
    drawBox(baseMatrix, 0.89f, 0.80f, 0.50f, 0.18f, 0.09f, 0.12f, uModel)

    // A-pillars & upper windshield header beam (clean wide glass opening)
    setMat(MaterialSurface.SLATE.id, 0f, 0.12f, 0.72f, dashDark, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawSegmentCylinder(baseMatrix, -0.71f, 0.77f, 0.66f, -0.61f, 1.18f, 0.18f, 0.034f, uModel)
    drawSegmentCylinder(baseMatrix, 0.71f, 0.77f, 0.66f, 0.61f, 1.18f, 0.18f, 0.034f, uModel)
    drawBox(baseMatrix, 0f, 1.185f, 0.16f, 1.26f, 0.055f, 0.12f, uModel)

    // Central rearview mirror
    drawBox(baseMatrix, 0f, 1.12f, 0.26f, 0.024f, 0.09f, 0.024f, uModel)
    drawBox(baseMatrix, 0f, 1.07f, 0.27f, 0.22f, 0.056f, 0.032f, uModel)
    setMat(MaterialSurface.SLATE.id, 0.08f, 0.90f, 0.08f, mirrorGlass, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(baseMatrix, 0f, 1.07f, 0.252f, 0.20f, 0.044f, 0.008f, uModel)
  }

  private fun drawDashboardAndConsole(
    car: VehicleRuntimeState,
    baseMatrix: FloatArray,
    accentColor: FloatArray,
    isAccelerating: Boolean,
    fullInterior: Boolean,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
  ) {
    // Upper dashboard cowl
    setMat(MaterialSurface.SLATE.id, 0f, 0.12f, 0.74f, dashDark, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(baseMatrix, 0f, 0.71f, 0.66f, 1.48f, 0.16f, 0.34f, uModel)
    // Lower knee bolster
    setMat(MaterialSurface.SLATE.id, 0f, 0.10f, 0.78f, leatherSlate, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(baseMatrix, 0f, 0.56f, 0.68f, 1.46f, 0.16f, 0.26f, uModel)
    // Carbon trim fascia across the dashboard
    setMat(MaterialSurface.SLATE.id, 0f, 0.36f, 0.34f, carbonGrey, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(baseMatrix, 0f, 0.685f, 0.49f, 1.44f, 0.052f, 0.04f, uModel)
    // Glowing ambient dashboard accent strip
    setMat(MaterialSurface.EMISSIVE.id, 0.78f, 0.2f, 0.2f, accentColor, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(baseMatrix, 0f, 0.662f, 0.478f, 1.42f, 0.010f, 0.016f, uModel)

    // Air vents with brushed silver frames
    setMat(MaterialSurface.SLATE.id, 0f, 0.76f, 0.25f, brushedMetal, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(baseMatrix, -0.62f, 0.715f, 0.492f, 0.12f, 0.052f, 0.025f, uModel)
    drawBox(baseMatrix, 0.62f, 0.715f, 0.492f, 0.12f, 0.052f, 0.025f, uModel)
    drawBox(baseMatrix, -0.06f, 0.725f, 0.492f, 0.10f, 0.046f, 0.025f, uModel)
    drawBox(baseMatrix, 0.08f, 0.725f, 0.492f, 0.10f, 0.046f, 0.025f, uModel)

    // Center console tunnel running between bucket seats
    setMat(MaterialSurface.SLATE.id, 0f, 0.14f, 0.70f, dashDark, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(baseMatrix, 0.01f, 0.42f, 0.04f, 0.28f, 0.24f, 1.18f, uModel)
    setMat(MaterialSurface.SLATE.id, 0f, 0.34f, 0.36f, carbonGrey, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(baseMatrix, 0.01f, 0.545f, 0.08f, 0.24f, 0.024f, 0.94f, uModel)
    // Sloped waterfall bridge to dashboard
    setMat(MaterialSurface.SLATE.id, 0f, 0.16f, 0.66f, dashDark, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotBox(baseMatrix, 0.01f, 0.59f, 0.42f, -34f, 0f, 0f, 0.26f, 0.22f, 0.16f, uModel)

    // Infotainment touchscreen angled toward the cabin
    setMat(MaterialSurface.SLATE.id, 0.12f, 0.70f, 0.14f, screenGlass, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotBox(baseMatrix, 0.01f, 0.685f, 0.445f, -18f, 0f, 0f, 0.23f, 0.135f, 0.018f, uModel)
    setMat(MaterialSurface.EMISSIVE.id, 0.72f, 0.2f, 0.2f, accentColor, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotBox(baseMatrix, 0.01f, 0.722f, 0.432f, -18f, 0f, 0f, 0.19f, 0.018f, 0.012f, uModel)
    setMat(MaterialSurface.EMISSIVE.id, 0.55f, 0.2f, 0.2f, greenGlow, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotBox(baseMatrix, -0.04f, 0.668f, 0.440f, -18f, 0f, 0f, 0.07f, 0.045f, 0.012f, uModel)
    setMat(MaterialSurface.EMISSIVE.id, 0.60f, 0.2f, 0.2f, redGlow, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotBox(baseMatrix, 0.055f, 0.668f, 0.440f, -18f, 0f, 0f, 0.055f, 0.045f, 0.012f, uModel)

    // Animated Gear Shifter (tilts back for R, straight for N, forward for D)
    val shifterTilt =
      when {
        car.forwardSpeed < -0.6f -> -16f
        abs(car.forwardSpeed) < 0.6f -> 0f
        car.isBoosting -> 18f
        else -> 12f
      }
    Matrix.setIdentityM(localMat, 0)
    Matrix.translateM(localMat, 0, 0.01f, 0.555f, 0.22f)
    Matrix.rotateM(localMat, 0, shifterTilt, 1f, 0f, 0f)
    Matrix.multiplyMM(worldMat, 0, baseMatrix, 0, localMat, 0)
    setMat(MaterialSurface.SLATE.id, 0f, 0.78f, 0.22f, brushedMetal, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(worldMat, 0f, 0.06f, 0f, 0.016f, 0.12f, 0.016f, uModel)
    setMat(MaterialSurface.SLATE.id, 0f, 0.22f, 0.48f, gloveDark, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(worldMat, 0f, 0.125f, 0f, 0.046f, 0.054f, 0.052f, uModel)
    setMat(MaterialSurface.EMISSIVE.id, 0.65f, 0.2f, 0.2f, if (car.forwardSpeed < -0.6f) redGlow else accentColor, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(worldMat, 0f, 0.154f, 0f, 0.024f, 0.008f, 0.024f, uModel)

    // Pedals (visible in cabin/downward look)
    if (fullInterior) {
      val gasPress = if (isAccelerating || car.isBoosting) -16f else 0f
      val brakePress = if (car.isBraking) -16f else 0f
      setMat(MaterialSurface.SLATE.id, 0f, 0.80f, 0.24f, brushedMetal, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
      drawRotBox(baseMatrix, -0.44f, 0.34f, 0.76f, -22f + gasPress, 0f, 0f, 0.048f, 0.13f, 0.018f, uModel) // Throttle
      drawRotBox(baseMatrix, -0.32f, 0.35f, 0.75f, -20f + brakePress, 0f, 0f, 0.072f, 0.088f, 0.020f, uModel) // Brake
    }
  }

  private fun drawBucketSeat(
    baseMatrix: FloatArray,
    seatX: Float,
    skipTopForCockpit: Boolean,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
  ) {
    // Seat cushion + side thigh bolsters
    setMat(MaterialSurface.SLATE.id, 0f, 0.10f, 0.82f, leatherSlate, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotBox(baseMatrix, seatX, 0.33f, -0.16f, -6f, 0f, 0f, 0.42f, 0.09f, 0.46f, uModel)
    drawRotBox(baseMatrix, seatX - 0.19f, 0.37f, -0.16f, -6f, 0f, 20f, 0.09f, 0.10f, 0.44f, uModel)
    drawRotBox(baseMatrix, seatX + 0.19f, 0.37f, -0.16f, -6f, 0f, -20f, 0.09f, 0.10f, 0.44f, uModel)

    // Lower backrest (always visible); skip tall headrest right behind camera lens in COCKPIT mode
    drawRotBox(baseMatrix, seatX, 0.56f, -0.40f, -18f, 0f, 0f, 0.40f, 0.42f, 0.10f, uModel)
    if (!skipTopForCockpit) {
      drawRotBox(baseMatrix, seatX - 0.19f, 0.61f, -0.37f, -18f, 0f, 0f, 0.08f, 0.46f, 0.14f, uModel)
      drawRotBox(baseMatrix, seatX + 0.19f, 0.61f, -0.37f, -18f, 0f, 0f, 0.08f, 0.46f, 0.14f, uModel)
      // Red racing shoulder stripe
      setMat(MaterialSurface.SLATE.id, 0f, 0.20f, 0.58f, seatAccentRed, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
      drawRotBox(baseMatrix, seatX, 0.78f, -0.465f, -18f, 0f, 0f, 0.34f, 0.06f, 0.105f, uModel)
      // Headrest
      setMat(MaterialSurface.SLATE.id, 0f, 0.10f, 0.80f, leatherSlate, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
      drawRotBox(baseMatrix, seatX, 0.90f, -0.50f, -14f, 0f, 0f, 0.21f, 0.18f, 0.10f, uModel)
    }
  }

  private fun drawInstrumentCluster(
    car: VehicleRuntimeState,
    baseMatrix: FloatArray,
    speedNorm: Float,
    gearNorm: Float,
    accentColor: FloatArray,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
  ) {
    // Cluster frame centered in front of the driver at x = -0.35f, angled slightly up toward driver eyes
    Matrix.setIdentityM(localMat, 0)
    Matrix.translateM(localMat, 0, -0.35f, 0.785f, 0.525f)
    Matrix.rotateM(localMat, 0, -14f, 1f, 0f, 0f)
    Matrix.multiplyMM(clusterMat, 0, baseMatrix, 0, localMat, 0)

    // Hooded glare-shield binnacle around gauges
    setMat(MaterialSurface.SLATE.id, 0f, 0.14f, 0.70f, dashDark, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(clusterMat, 0f, 0.075f, 0.02f, 0.42f, 0.026f, 0.14f, uModel) // Top visor
    drawBox(clusterMat, -0.205f, 0f, 0.02f, 0.024f, 0.14f, 0.12f, uModel) // Left cheek
    drawBox(clusterMat, 0.205f, 0f, 0.02f, 0.024f, 0.14f, 0.12f, uModel) // Right cheek
    // Backing panel
    setMat(MaterialSurface.SLATE.id, 0f, 0.35f, 0.32f, dialFaceDark, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(clusterMat, 0f, 0f, 0.03f, 0.39f, 0.135f, 0.02f, uModel)

    // Left dial (+X): RPM tachometer; Right dial (-X): Speedometer (note +X is driver's LEFT when looking along +Z)
    drawDialGauge(
      clusterMat = clusterMat,
      dx = 0.115f,
      dy = -0.002f,
      dz = 0.016f,
      radius = 0.056f,
      needleNorm = gearNorm,
      needleColor = redGlow,
      hasRedline = true,
      uModel = uModel,
      uBaseColor = uBaseColor,
      uMaterialType = uMaterialType,
      uEmissive = uEmissive,
      uMetallic = uMetallic,
      uRoughness = uRoughness,
    )
    drawDialGauge(
      clusterMat = clusterMat,
      dx = -0.115f,
      dy = -0.002f,
      dz = 0.016f,
      radius = 0.056f,
      needleNorm = speedNorm.coerceIn(0f, 1f),
      needleColor = accentColor,
      hasRedline = false,
      uModel = uModel,
      uBaseColor = uBaseColor,
      uMaterialType = uMaterialType,
      uEmissive = uEmissive,
      uMetallic = uMetallic,
      uRoughness = uRoughness,
    )

    // Center digital gear indicator plate
    val gearColor =
      when {
        car.forwardSpeed < -0.6f -> redGlow
        car.isBoosting -> goldGlow
        abs(car.forwardSpeed) < 0.6f -> whiteTick
        else -> cyanGlow
      }
    setMat(MaterialSurface.EMISSIVE.id, 0.85f, 0.2f, 0.2f, gearColor, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(clusterMat, 0f, -0.005f, 0.015f, 0.068f, 0.044f, 0.008f, uModel)

    // 5 RPM shift-light LEDs across the top of the gauge pod
    val litCount = (gearNorm * 5.4f).toInt().coerceIn(0, 5)
    for (i in 0 until 5) {
      val lx = 0.088f - i * 0.044f // Left-to-right from driver's perspective
      val isLit = i < litCount
      val ledCol =
        when {
          !isLit -> carbonGrey
          i >= 4 -> redGlow
          i >= 2 -> goldGlow
          else -> greenGlow
        }
      setMat(
        matType = if (isLit) MaterialSurface.EMISSIVE.id else MaterialSurface.SLATE.id,
        emissive = if (isLit) 1.1f else 0f,
        metallic = 0.2f,
        roughness = 0.3f,
        color = ledCol,
        uMaterialType = uMaterialType,
        uEmissive = uEmissive,
        uMetallic = uMetallic,
        uRoughness = uRoughness,
        uBaseColor = uBaseColor,
      )
      drawBox(clusterMat, lx, 0.056f, 0.012f, 0.024f, 0.011f, 0.008f, uModel)
    }
  }

  private fun drawDialGauge(
    clusterMat: FloatArray,
    dx: Float,
    dy: Float,
    dz: Float,
    radius: Float,
    needleNorm: Float,
    needleColor: FloatArray,
    hasRedline: Boolean,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
  ) {
    Matrix.setIdentityM(localMat, 0)
    Matrix.translateM(localMat, 0, dx, dy, dz)
    Matrix.multiplyMM(dialMat, 0, clusterMat, 0, localMat, 0)

    // Outer metallic bezel ring (cylinder oriented facing -Z driver)
    setMat(MaterialSurface.SLATE.id, 0f, 0.80f, 0.24f, brushedMetal, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotCyl(dialMat, 0f, 0f, 0.002f, 90f, 0f, 0f, radius * 2.12f, 0.012f, radius * 2.12f, uModel)
    // Inner dark dial face
    setMat(MaterialSurface.SLATE.id, 0f, 0.20f, 0.35f, dialFaceDark, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotCyl(dialMat, 0f, 0f, 0.000f, 90f, 0f, 0f, radius * 1.94f, 0.012f, radius * 1.94f, uModel)

    // Tick marks sweeping from 7-o'clock (driver left bottom, +125°) clockwise across top (0°) to 5-o'clock (-125°)
    val tickCount = 9
    for (i in 0 until tickCount) {
      val frac = i.toFloat() / (tickCount - 1)
      val angleDeg = 125f - frac * 250f
      val rad = Math.toRadians(angleDeg.toDouble()).toFloat()
      val tx = sin(rad) * (radius * 0.78f)
      val ty = cos(rad) * (radius * 0.78f)
      val col = if (hasRedline && frac >= 0.72f) redGlow else whiteTick
      setMat(MaterialSurface.EMISSIVE.id, 0.75f, 0.2f, 0.2f, col, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
      drawRotBox(dialMat, tx, ty, -0.007f, 0f, 0f, -angleDeg, 0.005f, 0.015f, 0.005f, uModel)
    }

    // Live sweeping needle
    val needleDeg = 125f - needleNorm.coerceIn(0f, 1.05f) * 250f
    Matrix.setIdentityM(localMat, 0)
    Matrix.translateM(localMat, 0, 0f, 0f, -0.010f)
    Matrix.rotateM(localMat, 0, -needleDeg, 0f, 0f, 1f)
    Matrix.multiplyMM(worldMat, 0, dialMat, 0, localMat, 0)
    setMat(MaterialSurface.EMISSIVE.id, 1.35f, 0.2f, 0.2f, needleColor, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(worldMat, 0f, radius * 0.36f, 0f, 0.006f, radius * 0.72f, 0.006f, uModel)

    // Center needle cap
    setMat(MaterialSurface.SLATE.id, 0f, 0.72f, 0.24f, brushedMetal, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotCyl(dialMat, 0f, 0f, -0.012f, 90f, 0f, 0f, 0.018f, 0.010f, 0.018f, uModel)
  }

  private fun drawSteeringWheelAndHands(
    baseMatrix: FloatArray,
    wheelTurnDeg: Float,
    drawCockpitHands: Boolean,
    appearance: CharacterAppearance?,
    accentColor: FloatArray,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
  ) {
    // Fixed steering column emerging from dashboard
    setMat(MaterialSurface.SLATE.id, 0f, 0.16f, 0.65f, dashDark, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawSegmentCylinder(baseMatrix, -0.35f, 0.66f, 0.56f, -0.35f, 0.72f, 0.355f, 0.044f, uModel)
    // Turn signal & wiper stalks behind the wheel
    drawBox(baseMatrix, -0.25f, 0.715f, 0.415f, 0.11f, 0.018f, 0.018f, uModel)
    drawBox(baseMatrix, -0.45f, 0.715f, 0.415f, 0.11f, 0.018f, 0.018f, uModel)

    // Build rotating wheel matrix (local origin = wheel hub center, tilted toward driver chest/eyes)
    Matrix.setIdentityM(localMat, 0)
    Matrix.translateM(localMat, 0, -0.35f, 0.72f, 0.335f)
    Matrix.rotateM(localMat, 0, -20f, 1f, 0f, 0f)
    Matrix.rotateM(localMat, 0, wheelTurnDeg, 0f, 0f, 1f)
    Matrix.multiplyMM(wheelMat, 0, baseMatrix, 0, localMat, 0)

    // Keep an extra car-local rotating wheel matrix for attaching COCKPIT forearms cleanly
    Matrix.setIdentityM(wheelCarLocal, 0)
    Matrix.translateM(wheelCarLocal, 0, -0.35f, 0.72f, 0.335f)
    Matrix.rotateM(wheelCarLocal, 0, -20f, 1f, 0f, 0f)
    Matrix.rotateM(wheelCarLocal, 0, wheelTurnDeg, 0f, 0f, 1f)

    // 16-segment thick wrapped leather steering wheel rim (with subtle sporty flat-bottom)
    val rimRadius = 0.162f
    val segments = 16
    for (i in 0 until segments) {
      val a0 = (i.toFloat() / segments) * (Math.PI * 2.0).toFloat()
      val a1 = ((i + 1).toFloat() / segments) * (Math.PI * 2.0).toFloat()
      val x0 = sin(a0) * rimRadius
      val rawY0 = cos(a0) * rimRadius
      val y0 = if (rawY0 < -0.132f) -0.132f else rawY0
      val x1 = sin(a1) * rimRadius
      val rawY1 = cos(a1) * rimRadius
      val y1 = if (rawY1 < -0.132f) -0.132f else rawY1

      val isTopStripe = i == 0 || i == segments - 1
      val isGripZone = i in 3..4 || i in 11..12
      when {
        isTopStripe ->
          setMat(MaterialSurface.EMISSIVE.id, 0.45f, 0.2f, 0.3f, seatAccentRed, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
        isGripZone ->
          setMat(MaterialSurface.SLATE.id, 0f, 0.16f, 0.62f, carbonGrey, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
        else ->
          setMat(MaterialSurface.SLATE.id, 0f, 0.12f, 0.72f, gloveDark, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
      }
      drawSegmentCylinder(wheelMat, x0, y0, 0f, x1, y1, 0f, if (isGripZone) 0.022f else 0.019f, uModel)
    }

    // Brushed metal 3-spoke core + paddle shifters
    setMat(MaterialSurface.SLATE.id, 0f, 0.78f, 0.24f, brushedMetal, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(wheelMat, 0f, -0.008f, 0.004f, 0.31f, 0.032f, 0.018f, uModel) // Left-right crossbar
    drawBox(wheelMat, 0f, -0.072f, 0.004f, 0.044f, 0.12f, 0.018f, uModel) // Bottom spoke
    // Paddle shifters behind the spokes
    setMat(MaterialSurface.SLATE.id, 0f, 0.85f, 0.18f, carbonGrey, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(wheelMat, 0.095f, 0.032f, 0.032f, 0.032f, 0.095f, 0.012f, uModel)
    drawBox(wheelMat, -0.095f, 0.032f, 0.032f, 0.032f, 0.095f, 0.012f, uModel)

    // Center airbag horn hub + glowing emblem ring
    setMat(MaterialSurface.SLATE.id, 0f, 0.14f, 0.66f, dashDark, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotCyl(wheelMat, 0f, 0f, -0.008f, 90f, 0f, 0f, 0.118f, 0.040f, 0.118f, uModel)
    setMat(MaterialSurface.EMISSIVE.id, 0.85f, 0.3f, 0.2f, accentColor, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotCyl(wheelMat, 0f, 0f, -0.029f, 90f, 0f, 0f, 0.040f, 0.008f, 0.040f, uModel)

    // In COCKPIT view, draw the driver's forearms/sleeves and hands gripping 9-o'clock and 3-o'clock on the wheel
    if (drawCockpitHands) {
      val skin = appearance?.skinColor ?: defaultSkin
      val sleeve = appearance?.tunicColor ?: defaultSleeve

      // Driver's LEFT grip (+X on wheel = 9 o'clock) & RIGHT grip (-X on wheel = 3 o'clock)
      handLocal[0] = rimRadius * 0.99f
      handLocal[1] = -0.006f
      handLocal[2] = -0.008f
      handLocal[3] = 1f
      Matrix.multiplyMV(leftHandCar, 0, wheelCarLocal, 0, handLocal, 0)

      handLocal[0] = -rimRadius * 0.99f
      handLocal[1] = -0.006f
      handLocal[2] = -0.008f
      handLocal[3] = 1f
      Matrix.multiplyMV(rightHandCar, 0, wheelCarLocal, 0, handLocal, 0)

      // Forearm/sleeve segments from driver shoulder/elbow side straight into each moving hand
      setMat(MaterialSurface.SLATE.id, 0f, 0.08f, 0.78f, sleeve, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
      drawSegmentCylinder(
        baseMatrix,
        -0.11f, 0.56f, 0.00f,
        leftHandCar[0] + 0.015f, leftHandCar[1] - 0.02f, leftHandCar[2] - 0.06f,
        0.044f,
        uModel,
      )
      drawSegmentCylinder(
        baseMatrix,
        -0.59f, 0.56f, 0.00f,
        rightHandCar[0] - 0.015f, rightHandCar[1] - 0.02f, rightHandCar[2] - 0.06f,
        0.044f,
        uModel,
      )

      // Wrist + hand base matching driver's skin tone
      setMat(MaterialSurface.SLATE.id, 0f, 0.05f, 0.68f, skin, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
      drawSegmentCylinder(
        baseMatrix,
        leftHandCar[0] + 0.015f, leftHandCar[1] - 0.02f, leftHandCar[2] - 0.06f,
        leftHandCar[0], leftHandCar[1], leftHandCar[2],
        0.036f,
        uModel,
      )
      drawSegmentCylinder(
        baseMatrix,
        rightHandCar[0] - 0.015f, rightHandCar[1] - 0.02f, rightHandCar[2] - 0.06f,
        rightHandCar[0], rightHandCar[1], rightHandCar[2],
        0.036f,
        uModel,
      )

      // Clamped fingerless racing gloves + thumbs gripping directly onto the wheel rim
      setMat(MaterialSurface.SLATE.id, 0f, 0.16f, 0.62f, gloveDark, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
      drawBox(wheelMat, rimRadius * 0.99f, -0.006f, -0.010f, 0.056f, 0.072f, 0.054f, uModel)
      drawBox(wheelMat, -rimRadius * 0.99f, -0.006f, -0.010f, 0.056f, 0.072f, 0.054f, uModel)
      setMat(MaterialSurface.SLATE.id, 0f, 0.05f, 0.68f, skin, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
      drawBox(wheelMat, rimRadius * 0.99f - 0.020f, 0.024f, -0.022f, 0.032f, 0.022f, 0.026f, uModel) // Left thumb
      drawBox(wheelMat, -rimRadius * 0.99f + 0.020f, 0.024f, -0.022f, 0.032f, 0.022f, 0.026f, uModel) // Right thumb
    }
  }

  private fun setMat(
    matType: Int,
    emissive: Float,
    metallic: Float,
    roughness: Float,
    color: FloatArray,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
    uBaseColor: Int,
  ) {
    GLES20.glUniform1i(uMaterialType, matType)
    GLES20.glUniform1f(uEmissive, emissive)
    GLES20.glUniform1f(uMetallic, metallic)
    GLES20.glUniform1f(uRoughness, roughness)
    GLES20.glUniform3fv(uBaseColor, 1, color, 0)
  }

  private fun drawBox(
    parent: FloatArray,
    lx: Float,
    ly: Float,
    lz: Float,
    sx: Float,
    sy: Float,
    sz: Float,
    uModel: Int,
  ) {
    Matrix.setIdentityM(localMat, 0)
    Matrix.translateM(localMat, 0, lx, ly, lz)
    Matrix.scaleM(localMat, 0, sx, sy, sz)
    Matrix.multiplyMM(worldMat, 0, parent, 0, localMat, 0)
    GLES20.glUniformMatrix4fv(uModel, 1, false, worldMat, 0)
    boxMesh.draw()
  }

  private fun drawRotBox(
    parent: FloatArray,
    lx: Float,
    ly: Float,
    lz: Float,
    rxDeg: Float,
    ryDeg: Float,
    rzDeg: Float,
    sx: Float,
    sy: Float,
    sz: Float,
    uModel: Int,
  ) {
    Matrix.setIdentityM(localMat, 0)
    Matrix.translateM(localMat, 0, lx, ly, lz)
    if (ryDeg != 0f) Matrix.rotateM(localMat, 0, ryDeg, 0f, 1f, 0f)
    if (rxDeg != 0f) Matrix.rotateM(localMat, 0, rxDeg, 1f, 0f, 0f)
    if (rzDeg != 0f) Matrix.rotateM(localMat, 0, rzDeg, 0f, 0f, 1f)
    Matrix.scaleM(localMat, 0, sx, sy, sz)
    Matrix.multiplyMM(worldMat, 0, parent, 0, localMat, 0)
    GLES20.glUniformMatrix4fv(uModel, 1, false, worldMat, 0)
    boxMesh.draw()
  }

  private fun drawRotCyl(
    parent: FloatArray,
    lx: Float,
    ly: Float,
    lz: Float,
    rxDeg: Float,
    ryDeg: Float,
    rzDeg: Float,
    sx: Float,
    sy: Float,
    sz: Float,
    uModel: Int,
  ) {
    Matrix.setIdentityM(localMat, 0)
    Matrix.translateM(localMat, 0, lx, ly, lz)
    if (ryDeg != 0f) Matrix.rotateM(localMat, 0, ryDeg, 0f, 1f, 0f)
    if (rxDeg != 0f) Matrix.rotateM(localMat, 0, rxDeg, 1f, 0f, 0f)
    if (rzDeg != 0f) Matrix.rotateM(localMat, 0, rzDeg, 0f, 0f, 1f)
    Matrix.scaleM(localMat, 0, sx, sy, sz)
    Matrix.multiplyMM(worldMat, 0, parent, 0, localMat, 0)
    GLES20.glUniformMatrix4fv(uModel, 1, false, worldMat, 0)
    cylinderMesh.draw()
  }

  private fun drawSegmentCylinder(
    parent: FloatArray,
    x0: Float,
    y0: Float,
    z0: Float,
    x1: Float,
    y1: Float,
    z1: Float,
    radius: Float,
    uModel: Int,
  ) {
    val dx = x1 - x0
    val dy = y1 - y0
    val dz = z1 - z0
    val len = sqrt(dx * dx + dy * dy + dz * dz)
    if (len < 1e-4f) return
    val ux = dx / len
    val uy = dy / len
    val uz = dz / len

    // Choose non-collinear up vector to form orthonormal basis where +Y aligns with (u)
    var refX = 0f
    var refY = 0f
    var refZ = 1f
    if (abs(uz) > 0.92f) {
      refX = 1f
      refY = 0f
      refZ = 0f
    }
    var xx = uy * refZ - uz * refY
    var xy = uz * refX - ux * refZ
    var xz = ux * refY - uy * refX
    val xLen = sqrt(xx * xx + xy * xy + xz * xz).coerceAtLeast(1e-5f)
    xx /= xLen
    xy /= xLen
    xz /= xLen

    // Proper right-handed z = x × y
    val zzx = xy * uz - xz * uy
    val zzy = xz * ux - xx * uz
    val zzz = xx * uy - xy * ux

    val d = radius * 2f
    tmpSegMat[0] = xx * d
    tmpSegMat[1] = xy * d
    tmpSegMat[2] = xz * d
    tmpSegMat[3] = 0f
    tmpSegMat[4] = ux * len
    tmpSegMat[5] = uy * len
    tmpSegMat[6] = uz * len
    tmpSegMat[7] = 0f
    tmpSegMat[8] = zzx * d
    tmpSegMat[9] = zzy * d
    tmpSegMat[10] = zzz * d
    tmpSegMat[11] = 0f
    tmpSegMat[12] = (x0 + x1) * 0.5f
    tmpSegMat[13] = (y0 + y1) * 0.5f
    tmpSegMat[14] = (z0 + z1) * 0.5f
    tmpSegMat[15] = 1f

    Matrix.multiplyMM(worldMat, 0, parent, 0, tmpSegMat, 0)
    GLES20.glUniformMatrix4fv(uModel, 1, false, worldMat, 0)
    cylinderMesh.draw()
  }
}

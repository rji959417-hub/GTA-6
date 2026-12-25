package com.example.game.gl

import android.opengl.GLES20
import android.opengl.Matrix
import com.example.game.state.VehicleCameraMode
import com.example.game.state.VehicleRuntimeState
import com.example.game.world.MaterialSurface
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Renders a photorealistic, sealed luxury hypercar cockpit (Bugatti Chiron-inspired cognac leather,
 * ribbed bucket seats with carbon-fiber shells, 2x2 twill carbon weave, brushed aluminum C-line
 * console, diamond-quilted floor mats, crisp 3-pod instrument cluster with live needles, and a
 * smooth 40-segment flat-bottom leather steering wheel).
 *
 * Uses NO fake cartoon arms/hands — the player's actual 3D character renders seated inside.
 */
class CarInteriorRenderer(
  private val boxMesh: Mesh,
  private val cylinderMesh: Mesh,
) {
  private var assets: CarInteriorAssets? = null

  private val localMat = FloatArray(16)
  private val worldMat = FloatArray(16)
  private val wheelMat = FloatArray(16)
  private val clusterMat = FloatArray(16)
  private val tmpSegMat = FloatArray(16)

  // Material multipliers (textured surfaces use whiteTint so texture colors shine faithfully)
  private val whiteTint = floatArrayOf(1.0f, 1.0f, 1.0f)
  private val darkLeatherTint = floatArrayOf(0.86f, 0.86f, 0.88f)
  private val cognacFallback = floatArrayOf(0.76f, 0.42f, 0.20f)
  private val wheelRimBlack = floatArrayOf(0.11f, 0.115f, 0.125f)
  private val steeringCognac = floatArrayOf(0.80f, 0.44f, 0.21f)
  private val brushedSilver = floatArrayOf(0.84f, 0.86f, 0.90f)
  private val darkCarbon = floatArrayOf(0.88f, 0.90f, 0.94f)
  private val deepCarpet = floatArrayOf(0.78f, 0.78f, 0.80f)
  private val chironBlueSill = floatArrayOf(0.05f, 0.34f, 0.76f)
  private val startButtonBlue = floatArrayOf(0.12f, 0.48f, 0.96f)
  private val needleRed = floatArrayOf(0.96f, 0.20f, 0.16f)
  private val needleIce = floatArrayOf(0.32f, 0.76f, 1.0f)
  private val mirrorTint = floatArrayOf(0.30f, 0.38f, 0.48f)
  private val pedalRubber = floatArrayOf(0.08f, 0.085f, 0.095f)
  private val darkTrim = floatArrayOf(0.10f, 0.105f, 0.12f)
  private val stitchCream = floatArrayOf(0.92f, 0.76f, 0.56f)

  fun ensureAssets(): CarInteriorAssets {
    val existing = assets
    if (existing != null) return existing
    val created = CarInteriorAssets()
    assets = created
    return created
  }

  fun release() {
    assets?.release()
    assets = null
  }

  fun draw(
    car: VehicleRuntimeState,
    baseMatrix: FloatArray,
    bodyColor: FloatArray,
    trimColor: FloatArray,
    cameraMode: VehicleCameraMode,
    isAccelerating: Boolean,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
    uUseBaseTex: Int,
    uBaseTex: Int,
  ) {
    val a = ensureAssets()
    val isExterior = cameraMode == VehicleCameraMode.EXTERIOR
    val isCockpit = cameraMode == VehicleCameraMode.COCKPIT
    val fullInterior = !isExterior

    val speedMs = kotlin.math.hypot(car.forwardSpeed, car.lateralSpeed)
    val speedKmh = speedMs * 3.6f
    val maxSpeedKmh = (car.maxSpeed * 1.45f * 3.6f).coerceAtLeast(180f)
    val speedNorm = (speedKmh / maxSpeedKmh).coerceIn(0f, 1.05f)
    val steerDeg = Math.toDegrees(car.steerAngle.toDouble()).toFloat().coerceIn(-35f, 35f)
    val wheelTurnDeg = (-steerDeg * 3.6f).coerceIn(-128f, 128f)
    val rpmNorm =
      when {
        car.forwardSpeed < -0.6f -> (speedNorm * 2.2f).coerceIn(0.16f, 0.88f)
        speedMs < 0.6f -> 0.14f + if (isAccelerating) 0.24f else 0f
        else -> {
          val ratio = (speedMs / car.maxSpeed.coerceAtLeast(1f)).coerceIn(0f, 1.3f)
          (0.30f + ((ratio * 4.4f) % 1f) * 0.56f + if (car.isBoosting) 0.12f else 0f).coerceIn(0.18f, 0.98f)
        }
      }

    GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
    if (uBaseTex >= 0) GLES20.glUniform1i(uBaseTex, 1)

    // 1. Completely sealed lower cabin tub, firewall, sills & floor mats (blocks ALL grass/ground underneath)
    if (fullInterior) {
      drawSealedCabinTub(a, baseMatrix, bodyColor, uModel, uBaseColor, uMaterialType, uEmissive, uMetallic, uRoughness, uUseBaseTex)
      drawPaintedHoodAndGlassFrame(a, baseMatrix, bodyColor, trimColor, uModel, uBaseColor, uMaterialType, uEmissive, uMetallic, uRoughness, uUseBaseTex)
    }

    // 2. Sculpted cognac-leather dashboard + arched binnacle + sweeping C-line center console
    drawLuxuryDashboardAndConsole(
      a = a,
      car = car,
      baseMatrix = baseMatrix,
      isAccelerating = isAccelerating,
      fullInterior = fullInterior,
      uModel = uModel,
      uBaseColor = uBaseColor,
      uMaterialType = uMaterialType,
      uEmissive = uEmissive,
      uMetallic = uMetallic,
      uRoughness = uRoughness,
      uUseBaseTex = uUseBaseTex,
    )

    // 3. Contoured ribbed cognac leather bucket seats with carbon-fiber lower shells
    drawLuxuryBucketSeat(a, baseMatrix, -0.35f, skipHeadrest = isCockpit, uModel, uBaseColor, uMaterialType, uEmissive, uMetallic, uRoughness, uUseBaseTex)
    drawLuxuryBucketSeat(a, baseMatrix, 0.35f, skipHeadrest = false, uModel, uBaseColor, uMaterialType, uEmissive, uMetallic, uRoughness, uUseBaseTex)

    // 4. Crisp 3-pod Bugatti-style instrument cluster + live rotating needles
    drawTexturedInstrumentCluster(
      a = a,
      baseMatrix = baseMatrix,
      speedNorm = speedNorm,
      rpmNorm = rpmNorm,
      isBoosting = car.isBoosting,
      uModel = uModel,
      uBaseColor = uBaseColor,
      uMaterialType = uMaterialType,
      uEmissive = uEmissive,
      uMetallic = uMetallic,
      uRoughness = uRoughness,
      uUseBaseTex = uUseBaseTex,
    )

    // 5. Smooth 40-segment flat-bottom leather steering wheel (NO fake cartoon hands!)
    drawLuxurySteeringWheel(
      a = a,
      baseMatrix = baseMatrix,
      wheelTurnDeg = wheelTurnDeg,
      uModel = uModel,
      uBaseColor = uBaseColor,
      uMaterialType = uMaterialType,
      uEmissive = uEmissive,
      uMetallic = uMetallic,
      uRoughness = uRoughness,
      uUseBaseTex = uUseBaseTex,
    )

    // Cleanly restore texture state for subsequent world draws
    GLES20.glUniform1f(uEmissive, 0f)
    if (uUseBaseTex >= 0) GLES20.glUniform1f(uUseBaseTex, 0f)
    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
  }

  private fun bindTex(texId: Int, uUseBaseTex: Int) {
    if (texId != 0 && uUseBaseTex >= 0) {
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
      GLES20.glUniform1f(uUseBaseTex, 1f)
    } else if (uUseBaseTex >= 0) {
      GLES20.glUniform1f(uUseBaseTex, 0f)
    }
  }

  private fun clearTex(uUseBaseTex: Int) {
    if (uUseBaseTex >= 0) GLES20.glUniform1f(uUseBaseTex, 0f)
  }

  private fun drawSealedCabinTub(
    a: CarInteriorAssets,
    baseMatrix: FloatArray,
    bodyColor: FloatArray,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
    uUseBaseTex: Int,
  ) {
    // Deep water-tight carpet floorpan & lower tub walls (extends wide & low so ZERO grass ever shows)
    bindTex(a.darkCarpetTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.04f, 0.94f, deepCarpet, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(baseMatrix, 0f, 0.19f, 0.10f, 1.72f, 0.10f, 2.02f, uModel) // Solid lower under-floorpan
    drawBox(baseMatrix, 0f, 0.48f, 0.92f, 1.70f, 0.72f, 0.16f, uModel) // Sealed front firewall
    drawBox(baseMatrix, 0f, 0.56f, -0.82f, 1.70f, 0.88f, 0.16f, uModel) // Sealed rear bulkhead
    // Thick outer wheel-arch / kick-panel side seals under sills & dashboard corners
    drawBox(baseMatrix, -0.81f, 0.34f, 0.10f, 0.14f, 0.38f, 2.00f, uModel)
    drawBox(baseMatrix, 0.81f, 0.34f, 0.10f, 0.14f, 0.38f, 2.00f, uModel)
    drawBox(baseMatrix, -0.68f, 0.46f, 0.72f, 0.28f, 0.54f, 0.44f, uModel) // Driver footwell wall
    drawBox(baseMatrix, 0.68f, 0.46f, 0.72f, 0.28f, 0.54f, 0.44f, uModel) // Passenger footwell wall

    // Diamond-quilted cognac leather floor mats inside driver & passenger footwells
    bindTex(a.quiltedMatTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.05f, 0.68f, whiteTint, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotBox(baseMatrix, -0.37f, 0.252f, 0.32f, 2.0f, 0f, 0f, 0.46f, 0.014f, 0.62f, uModel)
    drawRotBox(baseMatrix, 0.37f, 0.252f, 0.32f, 2.0f, 0f, 0f, 0.46f, 0.014f, 0.62f, uModel)

    // Lower door sills: iconic racing blue accent outer strip + brushed aluminum scuff plate
    clearTex(uUseBaseTex)
    val sillAccent = if (bodyColor[2] > bodyColor[0] + 0.15f) bodyColor else chironBlueSill
    setMat(MaterialSurface.CAR_PAINT.id, 0f, 0.56f, 0.20f, sillAccent, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(baseMatrix, -0.78f, 0.30f, 0.04f, 0.11f, 0.10f, 1.56f, uModel)
    drawBox(baseMatrix, 0.78f, 0.30f, 0.04f, 0.11f, 0.10f, 1.56f, uModel)
    bindTex(a.brushedAlumTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.86f, 0.22f, brushedSilver, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(baseMatrix, -0.74f, 0.354f, 0.04f, 0.07f, 0.012f, 0.92f, uModel)
    drawBox(baseMatrix, 0.74f, 0.354f, 0.04f, 0.07f, 0.012f, 0.92f, uModel)

    // Smooth curved cognac-leather inner door cards with carbon trim & brushed chrome pull handles
    bindTex(a.doorCardTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.08f, 0.56f, whiteTint, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    GLES20.glDisable(GLES20.GL_CULL_FACE)
    Matrix.setIdentityM(localMat, 0)
    Matrix.translateM(localMat, 0, -0.755f, 0.59f, 0.06f)
    Matrix.multiplyMM(worldMat, 0, baseMatrix, 0, localMat, 0)
    GLES20.glUniformMatrix4fv(uModel, 1, false, worldMat, 0)
    a.doorCardMesh.draw()

    Matrix.setIdentityM(localMat, 0)
    Matrix.translateM(localMat, 0, 0.755f, 0.59f, 0.06f)
    Matrix.scaleM(localMat, 0, -1f, 1f, 1f)
    Matrix.multiplyMM(worldMat, 0, baseMatrix, 0, localMat, 0)
    GLES20.glUniformMatrix4fv(uModel, 1, false, worldMat, 0)
    a.doorCardMesh.draw()
    GLES20.glEnable(GLES20.GL_CULL_FACE)

    // Sculpted cognac leather door armrests & chrome door pull handles + window switches
    bindTex(a.tanLeatherTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.08f, 0.54f, whiteTint, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotBox(baseMatrix, -0.69f, 0.57f, 0.06f, 0f, 0f, 10f, 0.085f, 0.055f, 0.68f, uModel)
    drawRotBox(baseMatrix, 0.69f, 0.57f, 0.06f, 0f, 0f, -10f, 0.085f, 0.055f, 0.68f, uModel)

    bindTex(a.brushedAlumTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.88f, 0.20f, brushedSilver, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotCyl(baseMatrix, -0.695f, 0.68f, 0.22f, 90f, 0f, 0f, 0.022f, 0.14f, 0.022f, uModel)
    drawRotCyl(baseMatrix, 0.695f, 0.68f, 0.22f, 90f, 0f, 0f, 0.022f, 0.14f, 0.022f, uModel)
    // Dual chrome window switch bezels on driver door armrest
    drawBox(baseMatrix, -0.678f, 0.598f, 0.10f, 0.028f, 0.012f, 0.048f, uModel)
    drawBox(baseMatrix, -0.678f, 0.598f, 0.17f, 0.028f, 0.012f, 0.048f, uModel)
    clearTex(uUseBaseTex)
  }

  private fun drawPaintedHoodAndGlassFrame(
    a: CarInteriorAssets,
    baseMatrix: FloatArray,
    bodyColor: FloatArray,
    trimColor: FloatArray,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
    uUseBaseTex: Int,
  ) {
    // Smooth crowned painted front hood extending ahead of the windshield cowl
    clearTex(uUseBaseTex)
    setMat(MaterialSurface.CAR_PAINT.id, 0f, 0.62f, 0.18f, bodyColor, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    GLES20.glDisable(GLES20.GL_CULL_FACE)
    GLES20.glUniformMatrix4fv(uModel, 1, false, baseMatrix, 0)
    a.hoodPanelMesh.draw()
    GLES20.glEnable(GLES20.GL_CULL_FACE)

    // Carbon-fiber cowl grille & slim windshield wipers
    bindTex(a.carbonWeaveTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.34f, 0.30f, darkCarbon, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(baseMatrix, 0f, 0.77f, 0.80f, 1.56f, 0.042f, 0.14f, uModel)
    clearTex(uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.25f, 0.52f, trimColor, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotBox(baseMatrix, -0.22f, 0.795f, 0.79f, 0f, -7f, 0f, 0.50f, 0.012f, 0.020f, uModel)
    drawRotBox(baseMatrix, 0.25f, 0.795f, 0.78f, 0f, -9f, 0f, 0.46f, 0.012f, 0.020f, uModel)

    // Aerodynamic painted side mirrors
    setMat(MaterialSurface.CAR_PAINT.id, 0f, 0.58f, 0.20f, bodyColor, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotCyl(baseMatrix, -0.88f, 0.81f, 0.50f, 0f, 0f, 90f, 0.08f, 0.16f, 0.10f, uModel)
    drawRotCyl(baseMatrix, 0.88f, 0.81f, 0.50f, 0f, 0f, 90f, 0.08f, 0.16f, 0.10f, uModel)

    // Slim cognac-leather wrapped A-pillars + upper windshield header arch
    bindTex(a.tanLeatherTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.08f, 0.56f, darkLeatherTint, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawSegmentCylinder(baseMatrix, -0.73f, 0.76f, 0.68f, -0.62f, 1.18f, 0.16f, 0.032f, uModel)
    drawSegmentCylinder(baseMatrix, 0.73f, 0.76f, 0.68f, 0.62f, 1.18f, 0.16f, 0.032f, uModel)
    drawBox(baseMatrix, 0f, 1.19f, 0.14f, 1.28f, 0.052f, 0.14f, uModel)

    // Sleek slim frameless rearview mirror (high & subtle so it never blocks the road)
    clearTex(uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.24f, 0.44f, darkTrim, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(baseMatrix, 0f, 1.15f, 0.22f, 0.016f, 0.058f, 0.016f, uModel)
    drawRotCyl(baseMatrix, 0f, 1.115f, 0.23f, 90f, 0f, 0f, 0.17f, 0.016f, 0.044f, uModel)
    setMat(MaterialSurface.SLATE.id, 0.06f, 0.92f, 0.06f, mirrorTint, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotCyl(baseMatrix, 0f, 1.115f, 0.219f, 90f, 0f, 0f, 0.156f, 0.008f, 0.036f, uModel)
  }

  private fun drawLuxuryDashboardAndConsole(
    a: CarInteriorAssets,
    car: VehicleRuntimeState,
    baseMatrix: FloatArray,
    isAccelerating: Boolean,
    fullInterior: Boolean,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
    uUseBaseTex: Int,
  ) {
    // Smooth sculpted sweeping cognac-leather dashboard cowl
    bindTex(a.tanLeatherTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.08f, 0.50f, whiteTint, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    GLES20.glDisable(GLES20.GL_CULL_FACE)
    GLES20.glUniformMatrix4fv(uModel, 1, false, baseMatrix, 0)
    a.curvedDashMesh.draw()
    // Lower knee bolster sealing cleanly into footwell firewall
    drawBox(baseMatrix, 0f, 0.56f, 0.68f, 1.56f, 0.24f, 0.30f, uModel)
    GLES20.glEnable(GLES20.GL_CULL_FACE)

    // Subtle carbon-fiber upper defroster / accent trim along cowl edge
    bindTex(a.carbonWeaveTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.34f, 0.28f, darkCarbon, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(baseMatrix, 0f, 0.775f, 0.74f, 1.50f, 0.022f, 0.10f, uModel)

    // Brushed aluminum side air vents
    bindTex(a.brushedAlumTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.88f, 0.20f, brushedSilver, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotCyl(baseMatrix, -0.64f, 0.715f, 0.45f, 90f, 0f, 0f, 0.072f, 0.032f, 0.056f, uModel)
    drawRotCyl(baseMatrix, 0.64f, 0.715f, 0.45f, 90f, 0f, 0f, 0.072f, 0.032f, 0.056f, uModel)
    clearTex(uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.20f, 0.50f, darkTrim, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotCyl(baseMatrix, -0.64f, 0.715f, 0.432f, 90f, 0f, 0f, 0.056f, 0.012f, 0.042f, uModel)
    drawRotCyl(baseMatrix, 0.64f, 0.715f, 0.432f, 90f, 0f, 0f, 0.056f, 0.012f, 0.042f, uModel)

    // Iconic sweeping Bugatti C-line center console wrapped in cognac leather + dark carpet base
    bindTex(a.tanLeatherTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.08f, 0.50f, whiteTint, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    GLES20.glDisable(GLES20.GL_CULL_FACE)
    GLES20.glUniformMatrix4fv(uModel, 1, false, baseMatrix, 0)
    a.cLineArchMesh.draw()
    GLES20.glEnable(GLES20.GL_CULL_FACE)
    // Solid lower console pedestal down to floorpan (no gaps)
    drawBox(baseMatrix, 0f, 0.34f, 0.08f, 0.28f, 0.24f, 1.24f, uModel)

    // Sleek brushed-aluminum center climate spine + 4 machined rotary dials
    bindTex(a.brushedAlumTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.90f, 0.18f, brushedSilver, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotBox(baseMatrix, 0f, 0.62f, 0.39f, -46f, 0f, 0f, 0.095f, 0.29f, 0.024f, uModel)
    for (i in 0 until 4) {
      val t = i / 3f
      val dy = 0.705f - t * 0.165f
      val dz = 0.455f - t * 0.155f
      drawRotCyl(baseMatrix, 0f, dy, dz, 44f, 0f, 0f, 0.040f, 0.026f, 0.040f, uModel)
    }

    // Sculpted metallic gear selector lever (tilts R / N / D)
    val shifterTilt =
      when {
        car.forwardSpeed < -0.6f -> -16f
        abs(car.forwardSpeed) < 0.6f -> 0f
        car.isBoosting -> 18f
        else -> 11f
      }
    Matrix.setIdentityM(localMat, 0)
    Matrix.translateM(localMat, 0, 0f, 0.54f, 0.18f)
    Matrix.rotateM(localMat, 0, shifterTilt, 1f, 0f, 0f)
    Matrix.multiplyMM(worldMat, 0, baseMatrix, 0, localMat, 0)
    drawSegmentCylinder(worldMat, 0f, 0f, 0f, 0f, 0.105f, 0f, 0.011f, uModel)
    drawRotCyl(worldMat, 0f, 0.115f, 0f, 0f, 0f, 0f, 0.038f, 0.052f, 0.044f, uModel)
    bindTex(a.tanLeatherTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.08f, 0.48f, whiteTint, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotCyl(worldMat, 0f, 0.122f, -0.008f, 0f, 0f, 0f, 0.032f, 0.038f, 0.036f, uModel)

    // Machined aluminum brake & throttle pedals with rubber grip inserts (depress live!)
    if (fullInterior) {
      val gasPress = if (isAccelerating || car.isBoosting) -15f else 0f
      val brakePress = if (car.isBraking) -15f else 0f
      bindTex(a.brushedAlumTex, uUseBaseTex)
      setMat(MaterialSurface.SLATE.id, 0f, 0.90f, 0.20f, brushedSilver, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
      drawRotBox(baseMatrix, -0.45f, 0.34f, 0.74f, -24f + gasPress, 0f, 0f, 0.048f, 0.138f, 0.016f, uModel) // Gas pedal
      drawRotBox(baseMatrix, -0.32f, 0.35f, 0.73f, -22f + brakePress, 0f, 0f, 0.072f, 0.092f, 0.018f, uModel) // Brake pedal
      drawRotBox(baseMatrix, -0.58f, 0.33f, 0.75f, -30f, 0f, 0f, 0.076f, 0.145f, 0.016f, uModel) // Aluminum dead-pedal footrest
      clearTex(uUseBaseTex)
      setMat(MaterialSurface.SLATE.id, 0f, 0.05f, 0.85f, pedalRubber, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
      for (g in -1..1) {
        drawRotBox(baseMatrix, -0.45f + g * 0.012f, 0.34f, 0.728f, -24f + gasPress, 0f, 0f, 0.006f, 0.11f, 0.008f, uModel)
        drawRotBox(baseMatrix, -0.32f + g * 0.020f, 0.35f, 0.718f, -22f + brakePress, 0f, 0f, 0.008f, 0.072f, 0.008f, uModel)
      }
    }
    clearTex(uUseBaseTex)
  }

  private fun drawLuxuryBucketSeat(
    a: CarInteriorAssets,
    baseMatrix: FloatArray,
    seatX: Float,
    skipHeadrest: Boolean,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
    uUseBaseTex: Int,
  ) {
    // Ribbed cognac-leather contoured seat cushion & backrest
    bindTex(a.ribbedSeatTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.06f, 0.54f, whiteTint, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    GLES20.glDisable(GLES20.GL_CULL_FACE)
    Matrix.setIdentityM(localMat, 0)
    Matrix.translateM(localMat, 0, seatX, 0.33f, -0.14f)
    Matrix.rotateM(localMat, 0, -7f, 1f, 0f, 0f)
    Matrix.multiplyMM(worldMat, 0, baseMatrix, 0, localMat, 0)
    GLES20.glUniformMatrix4fv(uModel, 1, false, worldMat, 0)
    a.seatCushionMesh.draw()

    if (!skipHeadrest) {
      Matrix.setIdentityM(localMat, 0)
      Matrix.translateM(localMat, 0, seatX, 0.34f, -0.38f)
      Matrix.rotateM(localMat, 0, -18f, 1f, 0f, 0f)
      Matrix.multiplyMM(worldMat, 0, baseMatrix, 0, localMat, 0)
      GLES20.glUniformMatrix4fv(uModel, 1, false, worldMat, 0)
      a.seatBackMesh.draw()
    } else {
      // Lower lumbar support only so COCKPIT camera never clips behind backrest
      drawRotBox(baseMatrix, seatX, 0.44f, -0.38f, -18f, 0f, 0f, 0.42f, 0.24f, 0.09f, uModel)
    }
    GLES20.glEnable(GLES20.GL_CULL_FACE)

    // Carbon-fiber lower seat side shell + metallic seat-adjust buttons (exact match to photo!)
    bindTex(a.carbonWeaveTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.38f, 0.24f, darkCarbon, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotBox(baseMatrix, seatX - 0.225f, 0.305f, -0.14f, -7f, 0f, 0f, 0.042f, 0.10f, 0.46f, uModel)
    drawRotBox(baseMatrix, seatX + 0.225f, 0.305f, -0.14f, -7f, 0f, 0f, 0.042f, 0.10f, 0.46f, uModel)
    bindTex(a.brushedAlumTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.90f, 0.18f, brushedSilver, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    val outerSign = if (seatX < 0f) -1f else 1f
    drawBox(baseMatrix, seatX + outerSign * 0.248f, 0.30f, -0.06f, 0.012f, 0.022f, 0.048f, uModel)
    drawBox(baseMatrix, seatX + outerSign * 0.248f, 0.30f, -0.13f, 0.012f, 0.022f, 0.036f, uModel)
    clearTex(uUseBaseTex)
  }

  private fun drawTexturedInstrumentCluster(
    a: CarInteriorAssets,
    baseMatrix: FloatArray,
    speedNorm: Float,
    rpmNorm: Float,
    isBoosting: Boolean,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
    uUseBaseTex: Int,
  ) {
    Matrix.setIdentityM(localMat, 0)
    Matrix.translateM(localMat, 0, -0.35f, 0.785f, 0.505f)
    Matrix.rotateM(localMat, 0, -12f, 1f, 0f, 0f)
    Matrix.multiplyMM(clusterMat, 0, baseMatrix, 0, localMat, 0)

    // Smooth arched cognac-leather instrument binnacle hood over the 3-pod cluster
    bindTex(a.tanLeatherTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.08f, 0.52f, whiteTint, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    GLES20.glDisable(GLES20.GL_CULL_FACE)
    Matrix.setIdentityM(localMat, 0)
    Matrix.translateM(localMat, 0, -0.35f, 0.76f, 0.03f)
    Matrix.multiplyMM(worldMat, 0, baseMatrix, 0, localMat, 0)
    GLES20.glUniformMatrix4fv(uModel, 1, false, worldMat, 0)
    a.binnacleHoodMesh.draw()
    GLES20.glEnable(GLES20.GL_CULL_FACE)

    // Crisp textured Bugatti-style 3-pod instrument cluster face (subtle self-glow so readable day/night)
    bindTex(a.gaugeClusterTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0.34f, 0.16f, 0.24f, whiteTint, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotBox(clusterMat, 0f, 0f, 0.025f, 0f, 0f, 0f, 0.39f, 0.145f, 0.012f, uModel)

    // Live sweeping center speedometer needle (500 km/h dial)
    clearTex(uUseBaseTex)
    val speedDeg = 135f - speedNorm.coerceIn(0f, 1.05f) * 270f
    Matrix.setIdentityM(localMat, 0)
    Matrix.translateM(localMat, 0, 0f, -0.002f, 0.014f)
    Matrix.rotateM(localMat, 0, -speedDeg, 0f, 0f, 1f)
    Matrix.multiplyMM(worldMat, 0, clusterMat, 0, localMat, 0)
    setMat(MaterialSurface.EMISSIVE.id, 1.15f, 0.2f, 0.2f, if (isBoosting) needleIce else needleRed, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(worldMat, 0f, 0.024f, 0f, 0.0045f, 0.048f, 0.004f, uModel)
    // Chrome needle cap
    setMat(MaterialSurface.SLATE.id, 0f, 0.90f, 0.18f, brushedSilver, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotCyl(clusterMat, 0f, -0.002f, 0.012f, 90f, 0f, 0f, 0.015f, 0.008f, 0.015f, uModel)

    // Left TFT live RPM indicator bar (note +X is driver LEFT looking toward +Z)
    val rpmAngle = 128f - rpmNorm.coerceIn(0f, 1f) * 256f
    Matrix.setIdentityM(localMat, 0)
    Matrix.translateM(localMat, 0, 0.128f, -0.002f, 0.014f)
    Matrix.rotateM(localMat, 0, -rpmAngle, 0f, 0f, 1f)
    Matrix.multiplyMM(worldMat, 0, clusterMat, 0, localMat, 0)
    setMat(MaterialSurface.EMISSIVE.id, 0.95f, 0.2f, 0.2f, needleIce, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(worldMat, 0f, 0.018f, 0f, 0.0038f, 0.036f, 0.003f, uModel)
  }

  private fun drawLuxurySteeringWheel(
    a: CarInteriorAssets,
    baseMatrix: FloatArray,
    wheelTurnDeg: Float,
    uModel: Int,
    uBaseColor: Int,
    uMaterialType: Int,
    uEmissive: Int,
    uMetallic: Int,
    uRoughness: Int,
    uUseBaseTex: Int,
  ) {
    // Wrapped leather steering column + slim indicator stalks
    clearTex(uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.14f, 0.62f, darkTrim, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawSegmentCylinder(baseMatrix, -0.35f, 0.66f, 0.56f, -0.35f, 0.72f, 0.33f, 0.040f, uModel)
    drawBox(baseMatrix, -0.255f, 0.715f, 0.39f, 0.105f, 0.014f, 0.014f, uModel)
    drawBox(baseMatrix, -0.445f, 0.715f, 0.39f, 0.105f, 0.014f, 0.014f, uModel)

    // Rotating steering wheel frame positioned cleanly for the hero's real 3D hands
    Matrix.setIdentityM(localMat, 0)
    Matrix.translateM(localMat, 0, -0.35f, 0.72f, 0.305f)
    Matrix.rotateM(localMat, 0, -22f, 1f, 0f, 0f)
    Matrix.rotateM(localMat, 0, wheelTurnDeg, 0f, 0f, 1f)
    Matrix.multiplyMM(wheelMat, 0, baseMatrix, 0, localMat, 0)

    // Smooth 40×14 torus rim in rich black stitched leather (ZERO blocky octagon!)
    bindTex(a.tanLeatherTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.14f, 0.44f, wheelRimBlack, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    GLES20.glUniformMatrix4fv(uModel, 1, false, wheelMat, 0)
    a.steeringRimMesh.draw()

    // Subtle cognac leather top-center stitch ring + grip accents
    clearTex(uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.08f, 0.50f, stitchCream, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotCyl(wheelMat, 0f, 0.165f, 0f, 0f, 0f, 90f, 0.042f, 0.010f, 0.042f, uModel)

    // Brushed-aluminum 3-spoke sculpted chassis + paddle shifters behind wheel
    bindTex(a.brushedAlumTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.90f, 0.18f, brushedSilver, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawBox(wheelMat, 0f, -0.008f, 0.008f, 0.305f, 0.028f, 0.016f, uModel) // Left-right crossbar
    drawBox(wheelMat, -0.028f, -0.072f, 0.008f, 0.014f, 0.118f, 0.015f, uModel) // Split bottom spoke L
    drawBox(wheelMat, 0.028f, -0.072f, 0.008f, 0.014f, 0.118f, 0.015f, uModel) // Split bottom spoke R
    // Machined aluminum paddle shifters
    drawBox(wheelMat, 0.095f, 0.032f, 0.032f, 0.026f, 0.096f, 0.010f, uModel)
    drawBox(wheelMat, -0.095f, 0.032f, 0.032f, 0.026f, 0.096f, 0.010f, uModel)

    // Center circular cognac-leather airbag hub + brushed chrome ring + emblem
    bindTex(a.tanLeatherTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.08f, 0.48f, steeringCognac, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotCyl(wheelMat, 0f, 0f, -0.006f, 90f, 0f, 0f, 0.118f, 0.040f, 0.118f, uModel)
    // Chrome bezel ring around airbag hub
    bindTex(a.brushedAlumTex, uUseBaseTex)
    setMat(MaterialSurface.SLATE.id, 0f, 0.92f, 0.16f, brushedSilver, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotCyl(wheelMat, 0f, 0f, -0.026f, 90f, 0f, 0f, 0.044f, 0.008f, 0.044f, uModel)

    // Iconic dual blue launch/mode buttons on lower-left and lower-right of hub (matching photo!)
    clearTex(uUseBaseTex)
    setMat(MaterialSurface.CAR_PAINT.id, 0.25f, 0.35f, 0.24f, startButtonBlue, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotCyl(wheelMat, 0.056f, -0.048f, -0.024f, 90f, 0f, 0f, 0.024f, 0.012f, 0.024f, uModel)
    drawRotCyl(wheelMat, -0.056f, -0.048f, -0.024f, 90f, 0f, 0f, 0.024f, 0.012f, 0.024f, uModel)

    // Subtle brushed emblem center badge (NO neon cyan dot!)
    setMat(MaterialSurface.SLATE.id, 0f, 0.92f, 0.18f, brushedSilver, uMaterialType, uEmissive, uMetallic, uRoughness, uBaseColor)
    drawRotCyl(wheelMat, 0f, 0f, -0.030f, 90f, 0f, 0f, 0.028f, 0.006f, 0.020f, uModel)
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

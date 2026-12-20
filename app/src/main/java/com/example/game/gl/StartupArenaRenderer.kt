package com.example.game.gl

import android.opengl.GLES20
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Startup sequence phase played once per app launch before the lobby.
 */
enum class StartupPhase {
  SPLASH,
  LOADING,
  INTRO_BURST,
  DONE,
}

/**
 * OpenGL ES 2.0 renderer for the original NS Arena startup loading screen & intro burst:
 * - Dark navy arena gradient backdrop with animated cyan (left) & magenta (right) light haze
 * - Glowing neon perspective grid floor with distance fog fade
 * - Floating cyan/magenta energy particles drifting upward
 * - Glowing dual-tone hexagon pedestal pad under cyber_male_charector.glb (off-center right third)
 * - Dual cyan (left) + magenta (right) Fresnel rim-lighting pass for the hero
 * - Expanding cyan-magenta energy ring behind the character with bright bloom during Intro Burst
 */
class StartupArenaRenderer {
  private var bgShader: ShaderProgram? = null
  private var gridShader: ShaderProgram? = null
  private var particleShader: ShaderProgram? = null
  private var dualRimShader: ShaderProgram? = null
  private var burstRingShader: ShaderProgram? = null
  private var padShader: ShaderProgram? = null

  private var quadVerts: FloatBuffer? = null
  private var gridVerts: FloatBuffer? = null
  private var particleVerts: FloatBuffer? = null
  private var hexPadVerts: FloatBuffer? = null
  private var hexRingVerts: FloatBuffer? = null
  private var particleCount = 0

  private val mvpMat = FloatArray(16)
  private val modelMat = FloatArray(16)
  private val viewMat = FloatArray(16)
  private val projMat = FloatArray(16)
  private val viewProjMat = FloatArray(16)
  private val scratchVerts = FloatArray(16)

  private var initialized = false

  fun ensureInitialized(): Boolean {
    if (initialized) return bgShader != null && gridShader != null
    initialized = true

    quadVerts = makeFloatBuffer(16)
    quadVerts?.apply {
      put(
        floatArrayOf(
          -1f, -1f, 0f, 0f,
           1f, -1f, 1f, 0f,
          -1f,  1f, 0f, 1f,
           1f,  1f, 1f, 1f,
        )
      )
      position(0)
    }

    // Ground plane quad at y=0 covering [-18..18] x [-24..10]
    gridVerts = makeFloatBuffer(12)
    gridVerts?.apply {
      put(
        floatArrayOf(
          -20f, 0f,  10f,
           20f, 0f,  10f,
          -20f, 0f, -26f,
           20f, 0f, -26f,
        )
      )
      position(0)
    }

    // 110 floating particles: x, y, z, phase, hueMix (0=cyan, 1=magenta), size
    val count = 110
    particleCount = count
    val rng = Random(0x4E53_1337)
    val pData = FloatArray(count * 6)
    for (i in 0 until count) {
      val base = i * 6
      pData[base] = (rng.nextFloat() * 2f - 1f) * 4.4f - 0.5f // x biased across arena
      pData[base + 1] = rng.nextFloat() * 3.4f // y
      pData[base + 2] = -0.6f - rng.nextFloat() * 6.5f // z behind & around hero
      pData[base + 3] = rng.nextFloat() * 6.28318f // phase
      pData[base + 4] = rng.nextFloat() // color mix
      pData[base + 5] = 3.2f + rng.nextFloat() * 5.2f // point size
    }
    particleVerts = makeFloatBuffer(pData.size)
    particleVerts?.apply {
      put(pData)
      position(0)
    }

    // Hexagon filled disk (triangle fan: center + 7 perimeter points)
    val hexFan = FloatArray(8 * 3)
    hexFan[0] = 0f; hexFan[1] = 0f; hexFan[2] = 0f
    for (i in 0..6) {
      val angle = (i * 60.0 + 30.0) * PI / 180.0
      val o = (i + 1) * 3
      hexFan[o] = (cos(angle) * 0.72).toFloat()
      hexFan[o + 1] = 0f
      hexFan[o + 2] = (sin(angle) * 0.72).toFloat()
    }
    hexPadVerts = makeFloatBuffer(hexFan.size)?.apply {
      put(hexFan)
      position(0)
    }

    // Hexagon outer rim loop (7 points)
    val hexLoop = FloatArray(7 * 3)
    for (i in 0..6) {
      val angle = (i * 60.0 + 30.0) * PI / 180.0
      val o = i * 3
      hexLoop[o] = (cos(angle) * 0.74).toFloat()
      hexLoop[o + 1] = 0.012f
      hexLoop[o + 2] = (sin(angle) * 0.74).toFloat()
    }
    hexRingVerts = makeFloatBuffer(hexLoop.size)?.apply {
      put(hexLoop)
      position(0)
    }

    bgShader = ShaderProgram(BG_VS, BG_FS).takeIf { it.programId != 0 }
    gridShader = ShaderProgram(GRID_VS, GRID_FS).takeIf { it.programId != 0 }
    particleShader = ShaderProgram(PARTICLE_VS, PARTICLE_FS).takeIf { it.programId != 0 }
    dualRimShader = ShaderProgram(RIM_VS, RIM_FS).takeIf { it.programId != 0 }
    burstRingShader = ShaderProgram(RING_VS, RING_FS).takeIf { it.programId != 0 }
    padShader = ShaderProgram(PAD_VS, PAD_FS).takeIf { it.programId != 0 }

    return bgShader != null && gridShader != null
  }

  /**
   * Computes camera view/projection matrices for the startup arena and returns
   * the camera world position so Fresnel rim shading matches the live camera.
   */
  fun computeCamera(
    viewWidth: Int,
    viewHeight: Int,
    phase: StartupPhase,
    loadingElapsedSec: Float,
    burstProgress: Float,
    outCamPos: FloatArray,
  ): FloatArray {
    val aspect = (viewWidth.toFloat() / viewHeight.coerceAtLeast(1).toFloat()).coerceIn(0.45f, 3.6f)
    val slowPush = (loadingElapsedSec / 5.5f).coerceIn(0f, 1f)
    val smoothSlow = slowPush * slowPush * (3f - 2f * slowPush)

    val fovDeg: Float
    val camZ: Float
    val camY: Float
    val lookY: Float
    val rightThirdOffsetFrac: Float

    if (phase == StartupPhase.INTRO_BURST) {
      val b = burstProgress.coerceIn(0f, 1f)
      // Crisp ease-out fast push-in to upper body
      val easeOut = 1f - (1f - b) * (1f - b) * (1f - b)
      fovDeg = lerp(43.5f, 39.5f, easeOut)
      camZ = lerp(2.58f, 1.38f, easeOut)
      camY = lerp(0.94f, 1.06f, easeOut)
      lookY = lerp(0.72f, 1.02f, easeOut)
      rightThirdOffsetFrac = lerp(0.32f, 0.14f, easeOut)
    } else {
      fovDeg = lerp(46.0f, 43.5f, smoothSlow)
      camZ = lerp(3.22f, 2.58f, smoothSlow)
      camY = lerp(1.02f, 0.94f, smoothSlow)
      lookY = lerp(0.70f, 0.72f, smoothSlow)
      // Character at heroX=0 sits cleanly on right third (~66% across width)
      rightThirdOffsetFrac = 0.32f
    }

    val halfH = camZ * kotlin.math.tan(Math.toRadians((fovDeg * 0.5f).toDouble())).toFloat()
    val halfW = halfH * aspect
    val camShiftX = -rightThirdOffsetFrac * halfW
    val subtleDriftX = if (phase == StartupPhase.INTRO_BURST) 0f else sin(loadingElapsedSec * 0.55f) * 0.04f

    val cx = camShiftX + subtleDriftX
    outCamPos[0] = cx
    outCamPos[1] = camY
    outCamPos[2] = camZ

    Matrix.perspectiveM(projMat, 0, fovDeg, aspect, 0.25f, 80f)
    Matrix.setLookAtM(viewMat, 0, cx, camY, camZ, camShiftX * 0.94f, lookY, 0f, 0f, 1f, 0f)
    Matrix.multiplyMM(viewProjMat, 0, projMat, 0, viewMat, 0)
    return viewProjMat
  }

  fun drawArenaBackdropAndFloor(
    timeSec: Float,
    burstProgress: Float,
    isBurst: Boolean,
  ) {
    if (!ensureInitialized()) return

    // 1. Fullscreen dark navy arena gradient + cyan (left) & magenta (right) light haze
    val bg = bgShader
    val qv = quadVerts
    if (bg != null && qv != null) {
      GLES20.glDisable(GLES20.GL_DEPTH_TEST)
      GLES20.glDisable(GLES20.GL_CULL_FACE)
      GLES20.glDisable(GLES20.GL_BLEND)
      GLES20.glDepthMask(false)

      bg.use()
      GLES20.glUniform1f(bg.loc("uTime"), timeSec)
      GLES20.glUniform1f(bg.loc("uBurst"), if (isBurst) burstProgress.coerceIn(0f, 1f) else 0f)

      qv.position(0)
      GLES20.glEnableVertexAttribArray(0)
      GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 16, qv)
      qv.position(2)
      GLES20.glEnableVertexAttribArray(2)
      GLES20.glVertexAttribPointer(2, 2, GLES20.GL_FLOAT, false, 16, qv)
      GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
      GLES20.glDisableVertexAttribArray(0)
      GLES20.glDisableVertexAttribArray(2)
    }

    // 2. Restore depth test for 3D neon grid floor, hex pad & particles
    GLES20.glDepthMask(true)
    GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
    GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    GLES20.glEnable(GLES20.GL_BLEND)
    GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

    val gs = gridShader
    val gv = gridVerts
    if (gs != null && gv != null) {
      gs.use()
      GLES20.glUniformMatrix4fv(gs.loc("uViewProj"), 1, false, viewProjMat, 0)
      GLES20.glUniform1f(gs.loc("uTime"), timeSec)
      GLES20.glUniform1f(gs.loc("uBurst"), if (isBurst) burstProgress.coerceIn(0f, 1f) else 0f)
      gv.position(0)
      GLES20.glEnableVertexAttribArray(0)
      GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, 12, gv)
      GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
      GLES20.glDisableVertexAttribArray(0)
    }

    // 3. Glowing dual-tone hexagon pedestal pad directly beneath the character at (0, 0, 0)
    drawHexPad(timeSec, isBurst, burstProgress)

    // 4. Floating neon particles (behind & around hero, depth-write off)
    drawParticles(timeSec, isBurst, burstProgress)

    GLES20.glDisable(GLES20.GL_BLEND)
    GLES20.glEnable(GLES20.GL_CULL_FACE)
    GLES20.glCullFace(GLES20.GL_BACK)
  }

  private fun drawHexPad(timeSec: Float, isBurst: Boolean, burstProgress: Float) {
    val ps = padShader ?: return
    val fan = hexPadVerts ?: return
    val ring = hexRingVerts ?: return

    ps.use()
    Matrix.setIdentityM(modelMat, 0)
    Matrix.multiplyMM(mvpMat, 0, viewProjMat, 0, modelMat, 0)
    GLES20.glUniformMatrix4fv(ps.loc("uMvp"), 1, false, mvpMat, 0)
    GLES20.glUniform1f(ps.loc("uTime"), timeSec)
    GLES20.glUniform1f(ps.loc("uBurst"), if (isBurst) burstProgress.coerceIn(0f, 1f) else 0f)

    // Filled glassy dark pad surface
    GLES20.glUniform1f(ps.loc("uIsRing"), 0f)
    fan.position(0)
    GLES20.glEnableVertexAttribArray(0)
    GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, 12, fan)
    GLES20.glDrawArrays(GLES20.GL_TRIANGLE_FAN, 0, 8)

    // Outer glowing cyan/magenta hexagon border
    GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
    GLES20.glUniform1f(ps.loc("uIsRing"), 1f)
    GLES20.glLineWidth(4.0f)
    ring.position(0)
    GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, 12, ring)
    GLES20.glDrawArrays(GLES20.GL_LINE_STRIP, 0, 7)

    // Slightly larger pulsing halo hexagon ring
    Matrix.setIdentityM(modelMat, 0)
    val pulse = 1.08f + 0.06f * sin(timeSec * 2.4f) + (if (isBurst) burstProgress * 0.45f else 0f)
    Matrix.scaleM(modelMat, 0, pulse, 1f, pulse)
    Matrix.multiplyMM(mvpMat, 0, viewProjMat, 0, modelMat, 0)
    GLES20.glUniformMatrix4fv(ps.loc("uMvp"), 1, false, mvpMat, 0)
    GLES20.glUniform1f(ps.loc("uIsRing"), 0.55f)
    GLES20.glLineWidth(2.4f)
    GLES20.glDrawArrays(GLES20.GL_LINE_STRIP, 0, 7)

    GLES20.glDisableVertexAttribArray(0)
    GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
  }

  private fun drawParticles(timeSec: Float, isBurst: Boolean, burstProgress: Float) {
    val ps = particleShader ?: return
    val pv = particleVerts ?: return

    GLES20.glDepthMask(false)
    GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
    ps.use()
    GLES20.glUniformMatrix4fv(ps.loc("uViewProj"), 1, false, viewProjMat, 0)
    GLES20.glUniform1f(ps.loc("uTime"), timeSec)
    GLES20.glUniform1f(ps.loc("uBurst"), if (isBurst) burstProgress.coerceIn(0f, 1f) else 0f)

    // Locations: 0 = vec3 pos, 1 = vec3 (phase, colorMix, size)
    pv.position(0)
    GLES20.glEnableVertexAttribArray(0)
    GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, 24, pv)
    pv.position(3)
    GLES20.glEnableVertexAttribArray(1)
    GLES20.glVertexAttribPointer(1, 3, GLES20.GL_FLOAT, false, 24, pv)
    GLES20.glDrawArrays(GLES20.GL_POINTS, 0, particleCount)
    GLES20.glDisableVertexAttribArray(0)
    GLES20.glDisableVertexAttribArray(1)

    GLES20.glDepthMask(true)
    GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
  }

  /**
   * Draws the expanding cyan-magenta energy ring directly behind the hero's upper body
   * during the Intro Burst phase.
   */
  fun drawIntroEnergyRing(burstProgress: Float) {
    val rs = burstRingShader ?: return
    val qv = quadVerts ?: return
    val b = burstProgress.coerceIn(0f, 1f)
    if (b <= 0.01f || b >= 0.99f) return

    val expand = 0.25f + (1f - (1f - b) * (1f - b)) * 3.85f
    val centerY = 0.94f
    val ringZ = -0.34f
    Matrix.setIdentityM(modelMat, 0)
    Matrix.translateM(modelMat, 0, 0f, centerY, ringZ)
    Matrix.scaleM(modelMat, 0, expand, expand, 1f)
    Matrix.multiplyMM(mvpMat, 0, viewProjMat, 0, modelMat, 0)

    GLES20.glDisable(GLES20.GL_CULL_FACE)
    GLES20.glDepthMask(false)
    GLES20.glEnable(GLES20.GL_BLEND)
    GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)

    rs.use()
    GLES20.glUniformMatrix4fv(rs.loc("uMvp"), 1, false, mvpMat, 0)
    GLES20.glUniform1f(rs.loc("uProgress"), b)

    qv.position(0)
    GLES20.glEnableVertexAttribArray(0)
    GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 16, qv)
    qv.position(2)
    GLES20.glEnableVertexAttribArray(2)
    GLES20.glVertexAttribPointer(2, 2, GLES20.GL_FLOAT, false, 16, qv)
    GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    GLES20.glDisableVertexAttribArray(0)
    GLES20.glDisableVertexAttribArray(2)

    GLES20.glDepthMask(true)
    GLES20.glDisable(GLES20.GL_BLEND)
    GLES20.glEnable(GLES20.GL_CULL_FACE)
    GLES20.glCullFace(GLES20.GL_BACK)
  }

  /**
   * Renders an additive dual-color Fresnel rim pass over the hero:
   * electric cyan (#22E6FF) from the left, hot magenta (#FF2E9A) from the right.
   */
  fun drawDualRimOverlay(
    hero: GlbGpuModel,
    heroBaseMat: FloatArray,
    camPos: FloatArray,
    intensity: Float,
  ) {
    val rs = dualRimShader ?: return
    rs.use()
    GLES20.glUniformMatrix4fv(rs.loc("uViewProj"), 1, false, viewProjMat, 0)
    GLES20.glUniformMatrix4fv(rs.loc("uModel"), 1, false, heroBaseMat, 0)
    GLES20.glUniform3f(rs.loc("uCamPos"), camPos[0], camPos[1], camPos[2])
    GLES20.glUniform1f(rs.loc("uIntensity"), intensity)

    GLES20.glEnable(GLES20.GL_BLEND)
    GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
    GLES20.glDepthFunc(GLES20.GL_LEQUAL)
    GLES20.glDepthMask(false)

    hero.drawGeometryOnly()

    GLES20.glDepthMask(true)
    GLES20.glDepthFunc(GLES20.GL_LESS)
    GLES20.glDisable(GLES20.GL_BLEND)
  }

  fun release() {
    bgShader?.release(); bgShader = null
    gridShader?.release(); gridShader = null
    particleShader?.release(); particleShader = null
    dualRimShader?.release(); dualRimShader = null
    burstRingShader?.release(); burstRingShader = null
    padShader?.release(); padShader = null
    quadVerts = null
    gridVerts = null
    particleVerts = null
    hexPadVerts = null
    hexRingVerts = null
    initialized = false
  }

  private fun makeFloatBuffer(size: Int): FloatBuffer =
    ByteBuffer.allocateDirect(size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

  private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

  companion object {
    private const val BG_VS =
      """
      attribute vec2 aPos;
      attribute vec2 aUv;
      varying vec2 vUv;
      void main() {
        vUv = aUv;
        gl_Position = vec4(aPos, 0.999, 1.0);
      }
      """

    private const val BG_FS =
      """
      precision mediump float;
      varying vec2 vUv;
      uniform float uTime;
      uniform float uBurst;
      void main() {
        vec2 uv = vUv;
        // Dark navy arena gradient with violet-indigo horizon band
        vec3 deepTop = vec3(0.014, 0.024, 0.068);
        vec3 horizon = vec3(0.062, 0.042, 0.148);
        vec3 deepBot = vec3(0.010, 0.016, 0.046);
        float horizonBand = exp(-pow((uv.y - 0.44) * 4.0, 2.0));
        vec3 col = mix(deepBot, deepTop, smoothstep(0.0, 1.0, uv.y));
        col = mix(col, horizon, horizonBand * 0.85);

        // Soft animated cyan light haze on left, magenta haze on right
        float drift = sin(uTime * 0.45) * 0.03;
        vec2 cPos = vec2(0.18 + drift, 0.50 + cos(uTime * 0.35) * 0.02);
        vec2 mPos = vec2(0.84 - drift, 0.48 + sin(uTime * 0.40) * 0.02);
        float cGlow = exp(-dot(uv - cPos, uv - cPos) * 6.5);
        float mGlow = exp(-dot(uv - mPos, uv - mPos) * 6.0);
        col += vec3(0.13, 0.90, 1.00) * cGlow * 0.24;
        col += vec3(1.00, 0.18, 0.60) * mGlow * 0.26;

        // Subtle spotlight behind hero right-third
        vec2 hPos = vec2(0.67, 0.46);
        float hGlow = exp(-dot((uv - hPos) * vec2(1.4, 1.0), (uv - hPos) * vec2(1.4, 1.0)) * 7.5);
        col += mix(vec3(0.13, 0.90, 1.00), vec3(1.00, 0.18, 0.60), smoothstep(0.55, 0.80, uv.x)) * hGlow * (0.20 + uBurst * 0.35);

        // Edge vignette for cinematic framing
        float vig = smoothstep(1.15, 0.28, length((uv - 0.5) * vec2(1.45, 1.15)));
        col *= (0.45 + 0.55 * vig);

        gl_FragColor = vec4(col, 1.0);
      }
      """

    private const val GRID_VS =
      """
      attribute vec3 aPos;
      uniform mat4 uViewProj;
      varying vec3 vWorldPos;
      void main() {
        vWorldPos = aPos;
        gl_Position = uViewProj * vec4(aPos, 1.0);
      }
      """

    private const val GRID_FS =
      """
      precision mediump float;
      varying vec3 vWorldPos;
      uniform float uTime;
      uniform float uBurst;
      void main() {
        vec2 p = vWorldPos.xz;
        float dist = length(p);
        vec2 cell = abs(fract(p * 1.25 - 0.5) - 0.5);
        float line = min(cell.x, cell.y);
        float minorLine = 1.0 - smoothstep(0.015, 0.055, line);

        vec2 cellMajor = abs(fract(p * 0.3125 - 0.5) - 0.5);
        float majorLine = 1.0 - smoothstep(0.008, 0.032, min(cellMajor.x, cellMajor.y));

        // Dual cyan-left to magenta-right neon tint across the arena floor
        float sideMix = smoothstep(-4.5, 4.5, p.x);
        vec3 cyan = vec3(0.133, 0.902, 1.000);
        vec3 magenta = vec3(1.000, 0.180, 0.604);
        vec3 gridCol = mix(cyan, magenta, sideMix);

        // Pulsing floor radar ring radiating outward from the hero pad
        float waveR = mod(uTime * 1.8, 12.0);
        float wave = exp(-pow((dist - waveR) * 2.2, 2.0)) * 0.65;
        float padGlow = exp(-dist * dist * 0.65) * (0.42 + uBurst * 0.55);

        float fade = exp(-dist * dist * 0.018);
        float alpha = (minorLine * 0.30 + majorLine * 0.68 + wave * 0.38 + padGlow * 0.35) * fade;
        vec3 outCol = gridCol * (0.95 + majorLine * 0.55 + wave * 0.8 + padGlow * 0.9);
        gl_FragColor = vec4(outCol, clamp(alpha, 0.0, 0.92));
      }
      """

    private const val PARTICLE_VS =
      """
      attribute vec3 aPos;
      attribute vec3 aNormal;
      uniform mat4 uViewProj;
      uniform float uTime;
      uniform float uBurst;
      varying float vMix;
      varying float vAlpha;
      void main() {
        float phase = aNormal.x;
        float speed = 0.22 + fract(phase * 3.17) * 0.28;
        float y = mod(aPos.y + uTime * speed, 3.6) - 0.1;
        float swayX = sin(uTime * 0.85 + phase) * 0.16;
        float swayZ = cos(uTime * 0.72 + phase * 1.3) * 0.12;
        vec3 pos = vec3(aPos.x + swayX, y, aPos.z + swayZ);
        gl_Position = uViewProj * vec4(pos, 1.0);
        float distFade = clamp(1.0 - (gl_Position.z / 12.0), 0.25, 1.0);
        gl_PointSize = aNormal.z * distFade * (1.0 + uBurst * 0.45);
        vMix = aNormal.y;
        float twinkle = 0.55 + 0.45 * sin(uTime * 2.8 + phase * 4.0);
        vAlpha = twinkle * smoothstep(0.0, 0.35, y) * smoothstep(3.5, 2.7, y) * 0.85;
      }
      """

    private const val PARTICLE_FS =
      """
      precision mediump float;
      varying float vMix;
      varying float vAlpha;
      void main() {
        vec2 c = gl_PointCoord - 0.5;
        float d = length(c);
        if (d > 0.5) discard;
        float soft = pow(1.0 - d * 2.0, 1.8);
        vec3 col = mix(vec3(0.133, 0.902, 1.0), vec3(1.0, 0.18, 0.604), vMix);
        col = mix(col, vec3(1.0), pow(1.0 - d * 2.0, 4.0) * 0.55);
        gl_FragColor = vec4(col, soft * vAlpha);
      }
      """

    private const val PAD_VS =
      """
      attribute vec3 aPos;
      uniform mat4 uMvp;
      varying vec3 vLocal;
      void main() {
        vLocal = aPos;
        gl_Position = uMvp * vec4(aPos, 1.0);
      }
      """

    private const val PAD_FS =
      """
      precision mediump float;
      varying vec3 vLocal;
      uniform float uTime;
      uniform float uIsRing;
      uniform float uBurst;
      void main() {
        float side = smoothstep(-0.75, 0.75, vLocal.x);
        vec3 cyan = vec3(0.133, 0.902, 1.0);
        vec3 magenta = vec3(1.0, 0.18, 0.604);
        vec3 edgeCol = mix(cyan, magenta, side);
        if (uIsRing > 0.1) {
          float pulse = 0.82 + 0.18 * sin(uTime * 3.0);
          gl_FragColor = vec4(edgeCol * (1.2 + uBurst * 0.9) * pulse, uIsRing);
        } else {
          float r = length(vLocal.xz) / 0.72;
          vec3 core = mix(vec3(0.03, 0.05, 0.12), edgeCol * 0.45, smoothstep(0.42, 1.0, r));
          float scan = 0.92 + 0.08 * sin(vLocal.z * 28.0 + uTime * 3.2);
          gl_FragColor = vec4(core * scan, 0.78);
        }
      }
      """

    private const val RING_VS =
      """
      attribute vec2 aPos;
      attribute vec2 aUv;
      uniform mat4 uMvp;
      varying vec2 vUv;
      void main() {
        vUv = aUv;
        gl_Position = uMvp * vec4(aPos, 0.0, 1.0);
      }
      """

    private const val RING_FS =
      """
      precision mediump float;
      varying vec2 vUv;
      uniform float uProgress;
      void main() {
        vec2 c = vUv * 2.0 - 1.0;
        float r = length(c);
        float ringR = 0.78;
        float thickness = mix(0.18, 0.055, uProgress);
        float ring = exp(-pow((r - ringR) / thickness, 2.0));
        float innerGlow = exp(-r * r * 5.0) * (1.0 - uProgress) * 0.85;
        float fade = smoothstep(0.0, 0.10, uProgress) * (1.0 - smoothstep(0.62, 1.0, uProgress));
        float side = smoothstep(-1.0, 1.0, c.x);
        vec3 col = mix(vec3(0.133, 0.902, 1.0), vec3(1.0, 0.18, 0.604), side);
        vec3 hot = mix(col, vec3(1.0), pow(ring, 3.0) * 0.75 + innerGlow * 0.6);
        gl_FragColor = vec4(hot * 1.45, clamp((ring + innerGlow) * fade, 0.0, 1.0));
      }
      """

    private const val RIM_VS =
      """
      attribute vec3 aPos;
      attribute vec3 aNormal;
      uniform mat4 uViewProj;
      uniform mat4 uModel;
      varying vec3 vWorldPos;
      varying vec3 vWorldNormal;
      void main() {
        vec4 wp = uModel * vec4(aPos, 1.0);
        vWorldPos = wp.xyz;
        vWorldNormal = normalize(mat3(uModel) * aNormal);
        gl_Position = uViewProj * wp;
      }
      """

    private const val RIM_FS =
      """
      precision mediump float;
      varying vec3 vWorldPos;
      varying vec3 vWorldNormal;
      uniform vec3 uCamPos;
      uniform float uIntensity;
      void main() {
        vec3 N = normalize(vWorldNormal);
        vec3 V = normalize(uCamPos - vWorldPos);
        float fresnel = pow(clamp(1.0 - abs(dot(N, V)), 0.0, 1.0), 2.35);
        float leftMask = smoothstep(-0.15, 0.85, -N.x);
        float rightMask = smoothstep(-0.15, 0.85, N.x);
        vec3 cyan = vec3(0.133, 0.902, 1.000);
        vec3 magenta = vec3(1.000, 0.180, 0.604);
        vec3 rim = cyan * leftMask * 1.35 + magenta * rightMask * 1.45;
        gl_FragColor = vec4(rim, clamp(fresnel * uIntensity * (leftMask + rightMask), 0.0, 0.95));
      }
      """
  }
}

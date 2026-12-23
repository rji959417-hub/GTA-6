package com.example.game.gl

import android.opengl.GLES20
import android.opengl.GLES30
import android.opengl.Matrix
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Lightweight 1/4-resolution separable Gaussian depth-of-field blur pass.
 * Keeps the world crystal sharp within [blurStartMeters] of the player, and applies
 * a genuine optical blur (NOT opaque white fog) beyond that radius so houses, trees,
 * cars, and terrain remain recognizable and colored in the distance.
 */
internal class DistanceBlurPass {
  private var sceneFbo = 0
  private var sceneColorTex = 0
  private var sceneDepthTex = 0
  private var blurFboA = 0
  private var blurTexA = 0
  private var blurFboB = 0
  private var blurTexB = 0

  private var width = 0
  private var height = 0
  private var blurW = 0
  private var blurH = 0
  private var ready = false
  private var failed = false

  private var blurShader: ShaderProgram? = null
  private var compositeShader: ShaderProgram? = null
  private var quadBuf: FloatBuffer? = null

  private val invViewProj = FloatArray(16)
  private val ndcNear = FloatArray(4)
  private val ndcFar = FloatArray(4)
  private val worldNear = FloatArray(4)
  private val worldFar = FloatArray(4)
  private val rayBL = FloatArray(3)
  private val rayBR = FloatArray(3)
  private val rayTL = FloatArray(3)
  private val rayTR = FloatArray(3)
  private val camFwd = FloatArray(3)

  fun ensureReady(viewW: Int, viewH: Int, supportsDepthTex: Boolean, isEs3: Boolean): Boolean {
    if (failed || !supportsDepthTex || viewW < 16 || viewH < 16) return false
    if (ready && width == viewW && height == viewH) return true

    releaseFbos()
    width = viewW
    height = viewH
    blurW = (viewW / 4).coerceAtLeast(64)
    blurH = (viewH / 4).coerceAtLeast(64)

    try {
      if (quadBuf == null) {
        val verts =
          floatArrayOf(
            -1f, -1f, 0f, 0f,
            1f, -1f, 1f, 0f,
            -1f, 1f, 0f, 1f,
            1f, 1f, 1f, 1f,
          )
        quadBuf =
          ByteBuffer.allocateDirect(verts.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
              put(verts)
              position(0)
            }
      }
      if (blurShader == null || blurShader?.programId == 0) {
        blurShader = ShaderProgram(QUAD_VERTEX, BLUR_FRAGMENT)
      }
      if (compositeShader == null || compositeShader?.programId == 0) {
        compositeShader = ShaderProgram(QUAD_VERTEX, COMPOSITE_FRAGMENT)
      }
      if ((blurShader?.programId ?: 0) == 0 || (compositeShader?.programId ?: 0) == 0) {
        failed = true
        return false
      }

      while (GLES20.glGetError() != GLES20.GL_NO_ERROR) {}

      // 1. Main scene color + depth texture FBO
      val fbos = IntArray(3)
      val texs = IntArray(4)
      GLES20.glGenFramebuffers(3, fbos, 0)
      GLES20.glGenTextures(4, texs, 0)
      sceneFbo = fbos[0]
      blurFboA = fbos[1]
      blurFboB = fbos[2]
      sceneColorTex = texs[0]
      sceneDepthTex = texs[1]
      blurTexA = texs[2]
      blurTexB = texs[3]

      configureColorTex(sceneColorTex, width, height)
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sceneDepthTex)
      val depthInternal = if (isEs3) GLES30.GL_DEPTH_COMPONENT16 else GLES20.GL_DEPTH_COMPONENT
      GLES20.glTexImage2D(
        GLES20.GL_TEXTURE_2D,
        0,
        depthInternal,
        width,
        height,
        0,
        GLES20.GL_DEPTH_COMPONENT,
        GLES20.GL_UNSIGNED_SHORT,
        null,
      )
      GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
      GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
      GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
      GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

      GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, sceneFbo)
      GLES20.glFramebufferTexture2D(
        GLES20.GL_FRAMEBUFFER,
        GLES20.GL_COLOR_ATTACHMENT0,
        GLES20.GL_TEXTURE_2D,
        sceneColorTex,
        0,
      )
      GLES20.glFramebufferTexture2D(
        GLES20.GL_FRAMEBUFFER,
        GLES20.GL_DEPTH_ATTACHMENT,
        GLES20.GL_TEXTURE_2D,
        sceneDepthTex,
        0,
      )
      val s0 = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)

      // 2. 1/4-res blur ping-pong FBOs
      configureColorTex(blurTexA, blurW, blurH)
      GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, blurFboA)
      GLES20.glFramebufferTexture2D(
        GLES20.GL_FRAMEBUFFER,
        GLES20.GL_COLOR_ATTACHMENT0,
        GLES20.GL_TEXTURE_2D,
        blurTexA,
        0,
      )
      val s1 = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)

      configureColorTex(blurTexB, blurW, blurH)
      GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, blurFboB)
      GLES20.glFramebufferTexture2D(
        GLES20.GL_FRAMEBUFFER,
        GLES20.GL_COLOR_ATTACHMENT0,
        GLES20.GL_TEXTURE_2D,
        blurTexB,
        0,
      )
      val s2 = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)

      GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)

      val err = GLES20.glGetError()
      ready =
        s0 == GLES20.GL_FRAMEBUFFER_COMPLETE &&
          s1 == GLES20.GL_FRAMEBUFFER_COMPLETE &&
          s2 == GLES20.GL_FRAMEBUFFER_COMPLETE &&
          err == GLES20.GL_NO_ERROR
      if (!ready) {
        Log.w("ViceGL", "DistanceBlurPass FBO incomplete: s0=$s0 s1=$s1 s2=$s2 err=$err")
        failed = true
        releaseFbos()
      }
      return ready
    } catch (t: Throwable) {
      Log.w("ViceGL", "DistanceBlurPass disabled due to driver quirk", t)
      failed = true
      releaseFbos()
      return false
    }
  }

  private fun configureColorTex(texId: Int, w: Int, h: Int) {
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
    GLES20.glTexImage2D(
      GLES20.GL_TEXTURE_2D,
      0,
      GLES20.GL_RGBA,
      w,
      h,
      0,
      GLES20.GL_RGBA,
      GLES20.GL_UNSIGNED_BYTE,
      null,
    )
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
  }

  fun beginSceneCapture() {
    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, sceneFbo)
    GLES20.glViewport(0, 0, width, height)
  }

  fun compositeToScreen(
    viewProjMat: FloatArray,
    camX: Float,
    camY: Float,
    camZ: Float,
    lookX: Float,
    lookY: Float,
    lookZ: Float,
    playerX: Float,
    playerY: Float,
    playerZ: Float,
    nearPlane: Float,
    farPlane: Float,
    logDepthBufFC: Float,
    blurStartMeters: Float,
    blurFullMeters: Float,
  ) {
    val bs = blurShader ?: return
    val cs = compositeShader ?: return
    val qb = quadBuf ?: return

    GLES20.glDisable(GLES20.GL_DEPTH_TEST)
    GLES20.glDisable(GLES20.GL_CULL_FACE)
    GLES20.glDisable(GLES20.GL_BLEND)
    GLES20.glDepthMask(false)

    // Unbind VBOs so vertex attrib pointers read straight from our quad FloatBuffer
    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
    // Disable any extra vertex attribs that instanced trees may have touched
    for (loc in 2..6) {
      GLES20.glDisableVertexAttribArray(loc)
    }

    // Pass 1 & 2: separable Gaussian blur at 1/4 res (2 iterations for creamy optical bokeh)
    bs.use()
    val uTex = bs.loc("uTex")
    val uStep = bs.loc("uStep")
    val bPos = 0
    val bUv = 2
    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    GLES20.glUniform1i(uTex, 0)
    GLES20.glViewport(0, 0, blurW, blurH)

    // Horizontal pass 1: scene -> blurA
    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, blurFboA)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sceneColorTex)
    GLES20.glUniform2f(uStep, 1.35f / blurW.toFloat(), 0f)
    drawQuad(qb, bPos, bUv)

    // Vertical pass 1: blurA -> blurB
    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, blurFboB)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, blurTexA)
    GLES20.glUniform2f(uStep, 0f, 1.35f / blurH.toFloat())
    drawQuad(qb, bPos, bUv)

    // Horizontal pass 2: blurB -> blurA (wider radius for soft distance bokeh)
    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, blurFboA)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, blurTexB)
    GLES20.glUniform2f(uStep, 2.15f / blurW.toFloat(), 0f)
    drawQuad(qb, bPos, bUv)

    // Vertical pass 2: blurA -> blurB
    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, blurFboB)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, blurTexA)
    GLES20.glUniform2f(uStep, 0f, 2.15f / blurH.toFloat())
    drawQuad(qb, bPos, bUv)

    // Compute exact 4 world-space corner rays from invViewProj
    computeCornerRays(viewProjMat)
    val fx = lookX - camX
    val fy = lookY - camY
    val fz = lookZ - camZ
    val flen = kotlin.math.sqrt((fx * fx + fy * fy + fz * fz).toDouble()).toFloat().coerceAtLeast(1e-4f)
    camFwd[0] = fx / flen
    camFwd[1] = fy / flen
    camFwd[2] = fz / flen

    // Pass 3: Depth-aware composite to default framebuffer (0)
    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
    GLES20.glViewport(0, 0, width, height)
    cs.use()

    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sceneColorTex)
    GLES20.glUniform1i(cs.loc("uSceneTex"), 0)

    GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, blurTexB)
    GLES20.glUniform1i(cs.loc("uBlurTex"), 1)

    GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sceneDepthTex)
    GLES20.glUniform1i(cs.loc("uDepthTex"), 2)

    GLES20.glUniform1f(cs.loc("uLogDepthBufFC"), logDepthBufFC)
    GLES20.glUniform1f(cs.loc("uNear"), nearPlane)
    GLES20.glUniform1f(cs.loc("uFar"), farPlane)
    GLES20.glUniform1f(cs.loc("uBlurStartM"), blurStartMeters)
    GLES20.glUniform1f(cs.loc("uBlurFullM"), blurFullMeters)
    GLES20.glUniform3f(cs.loc("uCamPos"), camX, camY, camZ)
    GLES20.glUniform3f(cs.loc("uCamFwd"), camFwd[0], camFwd[1], camFwd[2])
    GLES20.glUniform3f(cs.loc("uPlayerPos"), playerX, playerY, playerZ)
    GLES20.glUniform3fv(cs.loc("uRayBL"), 1, rayBL, 0)
    GLES20.glUniform3fv(cs.loc("uRayBR"), 1, rayBR, 0)
    GLES20.glUniform3fv(cs.loc("uRayTL"), 1, rayTL, 0)
    GLES20.glUniform3fv(cs.loc("uRayTR"), 1, rayTR, 0)

    drawQuad(qb, 0, 2)

    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    GLES20.glDepthMask(true)
    GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    GLES20.glEnable(GLES20.GL_CULL_FACE)
  }

  private fun computeCornerRays(viewProjMat: FloatArray) {
    if (!Matrix.invertM(invViewProj, 0, viewProjMat, 0)) {
      rayBL[0] = 0f; rayBL[1] = 0f; rayBL[2] = -1f
      rayBR[0] = 0f; rayBR[1] = 0f; rayBR[2] = -1f
      rayTL[0] = 0f; rayTL[1] = 0f; rayTL[2] = -1f
      rayTR[0] = 0f; rayTR[1] = 0f; rayTR[2] = -1f
      return
    }
    unprojectCorner(-1f, -1f, rayBL)
    unprojectCorner(1f, -1f, rayBR)
    unprojectCorner(-1f, 1f, rayTL)
    unprojectCorner(1f, 1f, rayTR)
  }

  private fun unprojectCorner(nx: Float, ny: Float, outRay: FloatArray) {
    ndcNear[0] = nx; ndcNear[1] = ny; ndcNear[2] = -1f; ndcNear[3] = 1f
    ndcFar[0] = nx; ndcFar[1] = ny; ndcFar[2] = 1f; ndcFar[3] = 1f
    Matrix.multiplyMV(worldNear, 0, invViewProj, 0, ndcNear, 0)
    Matrix.multiplyMV(worldFar, 0, invViewProj, 0, ndcFar, 0)
    val nw = if (kotlin.math.abs(worldNear[3]) > 1e-6f) 1f / worldNear[3] else 1f
    val fw = if (kotlin.math.abs(worldFar[3]) > 1e-6f) 1f / worldFar[3] else 1f
    val dx = worldFar[0] * fw - worldNear[0] * nw
    val dy = worldFar[1] * fw - worldNear[1] * nw
    val dz = worldFar[2] * fw - worldNear[2] * nw
    val len = kotlin.math.sqrt((dx * dx + dy * dy + dz * dz).toDouble()).toFloat().coerceAtLeast(1e-5f)
    outRay[0] = dx / len
    outRay[1] = dy / len
    outRay[2] = dz / len
  }

  private fun drawQuad(buf: FloatBuffer, aPos: Int, aUv: Int) {
    val stride = 4 * 4
    if (aPos >= 0) {
      buf.position(0)
      GLES20.glEnableVertexAttribArray(aPos)
      GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, stride, buf)
    }
    if (aUv >= 0) {
      buf.position(2)
      GLES20.glEnableVertexAttribArray(aUv)
      GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, stride, buf)
    }
    GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
  }

  private fun releaseFbos() {
    val fbos = intArrayOf(sceneFbo, blurFboA, blurFboB).filter { it != 0 }.toIntArray()
    if (fbos.isNotEmpty()) GLES20.glDeleteFramebuffers(fbos.size, fbos, 0)
    val texs = intArrayOf(sceneColorTex, sceneDepthTex, blurTexA, blurTexB).filter { it != 0 }.toIntArray()
    if (texs.isNotEmpty()) GLES20.glDeleteTextures(texs.size, texs, 0)
    sceneFbo = 0
    blurFboA = 0
    blurFboB = 0
    sceneColorTex = 0
    sceneDepthTex = 0
    blurTexA = 0
    blurTexB = 0
    ready = false
  }

  fun release() {
    releaseFbos()
    blurShader?.release()
    blurShader = null
    compositeShader?.release()
    compositeShader = null
    failed = false
  }

  companion object {
    private const val QUAD_VERTEX =
      """attribute vec2 aPos;
attribute vec2 aUv;
varying vec2 vUv;
void main() {
  vUv = aUv;
  gl_Position = vec4(aPos, 0.0, 1.0);
}
"""

    // 9-tap separable Gaussian using 5 hardware linear-filtered samples
    private const val BLUR_FRAGMENT =
      """precision mediump float;
varying vec2 vUv;
uniform sampler2D uTex;
uniform vec2 uStep;
void main() {
  vec3 sum = texture2D(uTex, vUv).rgb * 0.227027;
  vec2 o1 = uStep * 1.384615;
  vec2 o2 = uStep * 3.230769;
  sum += texture2D(uTex, clamp(vUv + o1, 0.002, 0.998)).rgb * 0.316216;
  sum += texture2D(uTex, clamp(vUv - o1, 0.002, 0.998)).rgb * 0.316216;
  sum += texture2D(uTex, clamp(vUv + o2, 0.002, 0.998)).rgb * 0.070270;
  sum += texture2D(uTex, clamp(vUv - o2, 0.002, 0.998)).rgb * 0.070270;
  gl_FragColor = vec4(sum, 1.0);
}
"""

    private const val COMPOSITE_FRAGMENT =
      """#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
varying vec2 vUv;
uniform sampler2D uSceneTex;
uniform sampler2D uBlurTex;
uniform sampler2D uDepthTex;
uniform float uLogDepthBufFC;
uniform float uNear;
uniform float uFar;
uniform float uBlurStartM;
uniform float uBlurFullM;
uniform vec3 uCamPos;
uniform vec3 uCamFwd;
uniform vec3 uPlayerPos;
uniform vec3 uRayBL;
uniform vec3 uRayBR;
uniform vec3 uRayTL;
uniform vec3 uRayTR;
void main() {
  vec3 sharp = texture2D(uSceneTex, vUv).rgb;
  vec3 blurred = texture2D(uBlurTex, vUv).rgb;
  float d = texture2D(uDepthTex, vUv).r;
  float blurMix;
  if (d >= 0.9999) {
    blurMix = 0.08;
  } else {
    float viewW;
    if (uLogDepthBufFC > 0.0) {
      viewW = exp2(2.0 * d / uLogDepthBufFC) - 1.0;
    } else {
      float zNdc = d * 2.0 - 1.0;
      viewW = (2.0 * uNear * uFar) / max(0.001, uFar + uNear - zNdc * (uFar - uNear));
    }
    vec3 rayDir = normalize(mix(mix(uRayBL, uRayBR, vUv.x), mix(uRayTL, uRayTR, vUv.x), vUv.y));
    float rayT = viewW / max(0.1, dot(rayDir, uCamFwd));
    vec3 worldPos = uCamPos + rayDir * rayT;
    float distP = length(worldPos.xz - uPlayerPos.xz);
    blurMix = smoothstep(uBlurStartM, uBlurFullM, distP);
  }
  gl_FragColor = vec4(mix(sharp, blurred, blurMix), 1.0);
}
"""
  }
}

package com.example.game.gl

import android.app.ActivityManager
import android.content.Context
import android.graphics.PixelFormat
import android.opengl.GLSurfaceView
import android.util.Log
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.egl.EGLContext

class ViceGlSurfaceView(
  context: Context,
  private val renderer: ViceGlRenderer,
) : GLSurfaceView(context) {
  companion object {
    // Crisp native Full HD resolution cap (sharp 1080p without excessive 3.5M-pixel fillrate stalls)
    const val MAX_RENDER_PIXEL_RATIO = 1.65f
    // Let the renderer reduce internal surface resolution on slower GPUs.
    // 0.70 means 70% width/height (about 49% of the pixel workload).
    const val MIN_DYNAMIC_RES_SCALE = 0.70f
    const val MAX_DYNAMIC_RES_SCALE = 1.0f
  }

  private val prefersEs3 = deviceSupportsOpenGles3(context)

  private var lastFixedW = 0
  private var lastFixedH = 0
  private var lastViewW = 0
  private var lastViewH = 0
  private var dynamicResScale = 1.0f
  private var hasAppliedInitialResize = false
  private val isEmulator = isEmulatorEnvironment()
  private val pendingResizeRunnable: Runnable = object : Runnable {
    override fun run() {
      if (!isAttachedToWindow) return
      if (!renderer.isSceneReady && !isEmulator) {
        postDelayed(this, 600L)
        return
      }
      hasAppliedInitialResize = true
      applyClampedPixelRatioSize(lastViewW, lastViewH)
    }
  }

  init {
    holder.setFormat(PixelFormat.OPAQUE)

    // Prefer ES 3.0 on devices that report support so the tree renderer can use
    // GPU instancing. The context factory safely falls back to ES 2.0 when needed.
    setEGLConfigChooser(
      ResilientEglConfigChooser(
        context.resources.displayMetrics.density.coerceAtMost(MAX_RENDER_PIXEL_RATIO),
        preferEs3 = prefersEs3,
      ),
    )
    setEGLContextFactory(AdaptiveEglContextFactory(prefersEs3))

    preserveEGLContextOnPause = true
    renderer.onDynamicResolutionScaleChanged = { newScale ->
      post { setDynamicResolutionScale(newScale) }
    }
    setRenderer(renderer)
    renderMode = RENDERMODE_CONTINUOUSLY
  }

  override fun onDetachedFromWindow() {
    removeCallbacks(pendingResizeRunnable)
    renderer.onDynamicResolutionScaleChanged = null
    super.onDetachedFromWindow()
  }

  fun setDynamicResolutionScale(scale: Float) {
    if (!scale.isFinite()) return
    val clamped = scale.coerceIn(MIN_DYNAMIC_RES_SCALE, MAX_DYNAMIC_RES_SCALE)
    if (kotlin.math.abs(clamped - dynamicResScale) < 0.05f) return
    dynamicResScale = clamped
    // Never interrupt the initial startup deferral or trigger SurfaceSyncGroup resizes on emulators
    if (isEmulator || !hasAppliedInitialResize || !renderer.isSceneReady) return
    if (lastViewW > 0 && lastViewH > 0) {
      removeCallbacks(pendingResizeRunnable)
      postDelayed(pendingResizeRunnable, 250L)
    }
  }

  override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
    super.onSizeChanged(w, h, oldw, oldh)
    lastViewW = w
    lastViewH = h
    if (w <= 0 || h <= 0 || isEmulator) return
    // Defer SurfaceHolder.setFixedSize well past initial layout, shader compile, and system-bar hide
    // SurfaceSyncGroup transactions so wmsSync-VRI[MainActivity] never stalls for 1000ms.
    removeCallbacks(pendingResizeRunnable)
    val delayMs = if (hasAppliedInitialResize) 250L else 2000L
    postDelayed(pendingResizeRunnable, delayMs)
  }

  private fun applyClampedPixelRatioSize(viewW: Int, viewH: Int) {
    if (viewW <= 0 || viewH <= 0 || !isAttachedToWindow || isEmulator) return
    val dpr = resources.displayMetrics.density.coerceAtLeast(1f)
    val effectiveDpr = dpr.coerceAtMost(MAX_RENDER_PIXEL_RATIO)
    val densityScale = (effectiveDpr / dpr).coerceIn(0.65f, 1.0f)
    val scale = (densityScale * dynamicResScale).coerceIn(MIN_DYNAMIC_RES_SCALE * 0.65f, 1.0f)
    val targetW = ((viewW * scale).toInt() and 0x7FFFFFFE).coerceAtLeast(320)
    val targetH = ((viewH * scale).toInt() and 0x7FFFFFFE).coerceAtLeast(240)
    // Skip redundant setFixedSize when native surface is already crisp HD
    if (lastFixedW == 0 && scale >= 0.90f) {
      lastFixedW = viewW
      lastFixedH = viewH
      return
    }
    if (targetW != lastFixedW || targetH != lastFixedH) {
      lastFixedW = targetW
      lastFixedH = targetH
      holder.setFixedSize(targetW, targetH)
      Log.i(
        "ViceGL",
        "Adaptive GL surface=${targetW}x${targetH} (view=${viewW}x${viewH}, dpr=$dpr->$effectiveDpr, dynScale=$dynamicResScale)",
      )
    }
  }
}

/**
 * Android reports the highest OpenGL ES version supported by the device through
 * ActivityManager.DeviceConfigurationInfo. Unknown/old devices safely use ES 2.0.
 */
private fun deviceSupportsOpenGles3(context: Context): Boolean {
  return runCatching {
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val version = activityManager?.deviceConfigurationInfo?.reqGlEsVersion ?: 0
    version >= 0x00030000
  }.getOrDefault(false)
}

/**
 * Create an ES 3.0 context first when the device supports it, and fall back to ES 2.0.
 * This keeps older phones installable while allowing instanced tree rendering on newer GPUs.
 */
private class AdaptiveEglContextFactory(
  private val preferEs3: Boolean,
) : GLSurfaceView.EGLContextFactory {
  override fun createContext(
    egl: EGL10,
    display: EGLDisplay,
    config: EGLConfig,
  ): EGLContext {
    if (preferEs3) {
      val es3Context =
        egl.eglCreateContext(
          display,
          config,
          EGL10.EGL_NO_CONTEXT,
          intArrayOf(0x3098, 3, EGL10.EGL_NONE),
        )
      if (es3Context != EGL10.EGL_NO_CONTEXT) return es3Context
      Log.w("ViceGL", "ES 3.0 context unavailable on selected EGL config; falling back to ES 2.0")
    }

    val es2Context =
      egl.eglCreateContext(
        display,
        config,
        EGL10.EGL_NO_CONTEXT,
        intArrayOf(0x3098, 2, EGL10.EGL_NONE),
      )
    check(es2Context != EGL10.EGL_NO_CONTEXT) {
      "Unable to create an OpenGL ES 2.0 context"
    }
    return es2Context
  }

  override fun destroyContext(egl: EGL10, display: EGLDisplay, context: EGLContext) {
    if (!egl.eglDestroyContext(display, context)) {
      Log.e("ViceGL", "eglDestroyContext failed")
    }
  }
}

internal fun isEmulatorEnvironment(): Boolean {
  val fp = (android.os.Build.FINGERPRINT ?: "").lowercase()
  val model = (android.os.Build.MODEL ?: "").lowercase()
  val hw = (android.os.Build.HARDWARE ?: "").lowercase()
  val prod = (android.os.Build.PRODUCT ?: "").lowercase()
  val brand = (android.os.Build.BRAND ?: "").lowercase()
  return fp.contains("generic") ||
    fp.contains("emulator") ||
    model.contains("emulator") ||
    model.contains("sdk_gphone") ||
    model.contains("android sdk built for") ||
    hw.contains("goldfish") ||
    hw.contains("ranchu") ||
    hw.contains("cuttlefish") ||
    prod.contains("sdk") ||
    prod.contains("emulator") ||
    prod.contains("vsoc") ||
    brand.contains("generic")
}

/**
 * Selects a window EGLConfig for ES 3 instancing where supported, with an ES 2 fallback.
 * Prefers non-MSAA mobile configs to avoid unnecessary bandwidth stalls.
 */
private class ResilientEglConfigChooser(
  private val devicePixelRatio: Float,
  private val preferEs3: Boolean,
) : GLSurfaceView.EGLConfigChooser {
  override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
    val numConfigs = IntArray(1)
    val es3Spec =
      intArrayOf(
        EGL10.EGL_RENDERABLE_TYPE,
        0x0040, // EGL_OPENGL_ES3_BIT_KHR
        EGL10.EGL_SURFACE_TYPE,
        EGL10.EGL_WINDOW_BIT,
        EGL10.EGL_NONE,
      )
    val es2Spec =
      intArrayOf(
        EGL10.EGL_RENDERABLE_TYPE,
        4, // EGL_OPENGL_ES2_BIT
        EGL10.EGL_SURFACE_TYPE,
        EGL10.EGL_WINDOW_BIT,
        EGL10.EGL_NONE,
      )
    val anySpec = intArrayOf(EGL10.EGL_NONE)

    // Try an ES 3-capable config first, then the broad ES 2 config for older GPUs.
    val candidateSpecs = if (preferEs3) listOf(es3Spec, es2Spec, anySpec) else listOf(es2Spec, anySpec)
    var specToUse: IntArray? = null
    for (candidate in candidateSpecs) {
      if (egl.eglChooseConfig(display, candidate, null, 0, numConfigs) && numConfigs[0] > 0) {
        specToUse = candidate
        break
      }
    }
    val chosenSpec = specToUse
      ?: throw IllegalArgumentException("No EGL configs available on device")
    if (!egl.eglChooseConfig(display, chosenSpec, null, 0, numConfigs) || numConfigs[0] <= 0) {
      throw IllegalArgumentException("No EGL configs available on device")
    }

    val total = numConfigs[0]
    val configs = arrayOfNulls<EGLConfig>(total)
    if (!egl.eglChooseConfig(display, chosenSpec, configs, total, numConfigs)) {
      throw IllegalArgumentException("Failed to enumerate EGL configs")
    }

    val value = IntArray(1)
    fun attr(cfg: EGLConfig, attribute: Int): Int {
      return if (egl.eglGetConfigAttrib(display, cfg, attribute, value)) value[0] else 0
    }

    val eglCoverageBuffersNv = 0x30E0
    val eglCoverageSamplesNv = 0x30E1
    val isEmulator = isEmulatorEnvironment()

    var bestConfig: EGLConfig? = null
    var bestScore = Int.MIN_VALUE

    for (cfg in configs) {
      if (cfg == null) continue
      val r = attr(cfg, EGL10.EGL_RED_SIZE)
      val g = attr(cfg, EGL10.EGL_GREEN_SIZE)
      val b = attr(cfg, EGL10.EGL_BLUE_SIZE)
      val a = attr(cfg, EGL10.EGL_ALPHA_SIZE)
      val d = attr(cfg, EGL10.EGL_DEPTH_SIZE)
      val sampleBuffers = attr(cfg, EGL10.EGL_SAMPLE_BUFFERS)
      val samples = attr(cfg, EGL10.EGL_SAMPLES)
      val nvBuffers = attr(cfg, eglCoverageBuffersNv)
      val nvSamples = attr(cfg, eglCoverageSamplesNv)
      val caveat = attr(cfg, EGL10.EGL_CONFIG_CAVEAT)
      val surfaceType = attr(cfg, EGL10.EGL_SURFACE_TYPE)

      if (surfaceType != 0 && (surfaceType and EGL10.EGL_WINDOW_BIT) == 0) continue

      var score = 0
      if (d >= 24) score += 4000 else if (d >= 16) score += 2000 else if (d > 0) score += 500 else score -= 5000
      if (r >= 8 && g >= 8 && b >= 8) score += 1200 else if (r >= 5 && g >= 6 && b >= 5) score += 300
      if (a >= 8) score += 200

      if (!isEmulator) {
        // Prefer fast non-MSAA configs on high-DPI / mid-range mobile GPUs to eliminate bandwidth stalls
        if (sampleBuffers == 0 && samples == 0) {
          score += 3400
        } else if (sampleBuffers >= 1 && samples == 2) {
          score += 2400
        } else if (sampleBuffers >= 1 && samples >= 4) {
          score += 1800 - (samples - 4) * 50
        } else if (nvBuffers >= 1 && nvSamples >= 2) {
          score += 1600
        }
      } else {
        // On emulator GPUs, prefer non-MSAA window configs so eglSwapBuffers completes <16ms
        if (sampleBuffers == 0 && samples == 0) {
          score += 1500
        } else {
          score -= 1200
        }
      }

      if (caveat == EGL10.EGL_NONE) score += 150
      if (caveat == EGL10.EGL_SLOW_CONFIG) score -= 900

      if (score > bestScore) {
        bestScore = score
        bestConfig = cfg
      }
    }

    val chosen = bestConfig ?: configs.firstOrNull { it != null }
      ?: throw IllegalArgumentException("No usable EGL config found among $total configs")
    val msaaSamples = attr(chosen, EGL10.EGL_SAMPLES)
    Log.i(
      "ViceGL",
      "Chosen EGL config (pixelRatio=$devicePixelRatio, emulator=$isEmulator): " +
        "R=${attr(chosen, EGL10.EGL_RED_SIZE)} G=${attr(chosen, EGL10.EGL_GREEN_SIZE)} " +
        "B=${attr(chosen, EGL10.EGL_BLUE_SIZE)} A=${attr(chosen, EGL10.EGL_ALPHA_SIZE)} " +
        "D=${attr(chosen, EGL10.EGL_DEPTH_SIZE)} MSAA=${msaaSamples}x",
    )
    return chosen
  }
}

@Composable
fun Vice3DViewport(
  renderer: ViceGlRenderer,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val glView = remember(context, renderer) {
    ViceGlSurfaceView(context, renderer).apply {
      layoutParams =
        ViewGroup.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.MATCH_PARENT,
        )
    }
  }

  DisposableEffect(lifecycleOwner, glView) {
    var pausedByLifecycle = false
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> {
          if (pausedByLifecycle) {
            pausedByLifecycle = false
            glView.onResume()
          }
        }
        Lifecycle.Event.ON_PAUSE -> {
          if (!pausedByLifecycle) {
            pausedByLifecycle = true
            glView.onPause()
          }
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      if (!pausedByLifecycle) {
        pausedByLifecycle = true
        glView.onPause()
      }
    }
  }

  AndroidView(
    modifier = modifier,
    factory = { glView },
  )
}


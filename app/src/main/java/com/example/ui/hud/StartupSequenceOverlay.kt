package com.example.ui.hud

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.audio.StartupSynthAudio
import com.example.game.gl.StartupPhase
import com.example.game.gl.ViceGlRenderer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val StartupCyan = Color(0xFF22E6FF)
private val StartupMagenta = Color(0xFFFF2E9A)
private val StartupDarkGlass = Color(0xB3090E1F)

private val OrbitronFamily = FontFamily(Font(R.font.orbitron, FontWeight.Normal))
private val RajdhaniFamily = FontFamily(Font(R.font.rajdhani, FontWeight.Normal))

private val STARTUP_TIPS =
  listOf(
    "Stay inside the cyber ring — outside damage ramps up each phase.",
    "Use vehicles for fast rotations across open valleys and coastal highways.",
    "Drag the fire button slightly upward during close fights for higher precision.",
    "Deploy tactical shield walls instantly when caught in the open.",
    "Listen for distant footsteps and engine rumble to spot flanking squads.",
    "Swap between rifles and close-range gear before pushing urban rooftops.",
  )

private const val SPLASH_DURATION_SEC = 1.5f
private const val MIN_LOADING_DURATION_SEC = 3.0f
private const val INTRO_BURST_DURATION_SEC = 1.8f
private const val SKIP_APPEAR_SEC = 2.0f
private const val TIP_ROTATE_SEC = 3.0f
private const val HEX_SEGMENT_COUNT = 14

/**
 * Original NS Arena startup sequence played once per app launch before the lobby:
 * 1. Splash (1.5s): pure black screen + glowing cyan/magenta hexagon "NS" mark + synthesized whoosh
 * 2. Loading (min 3.0s): transparent HUD over the live 3D neon arena scene with real loading progress
 * 3. Intro burst (1.8s): synced bright flash over the 3D push-in, expanding energy ring & crossfade to lobby
 */
@Composable
fun StartupSequenceOverlay(
  renderer: ViceGlRenderer,
  isAudioMuted: Boolean,
  onSequenceComplete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var phase by remember { mutableStateOf(StartupPhase.SPLASH) }
  var totalElapsedSec by remember { mutableFloatStateOf(0f) }
  var phaseElapsedSec by remember { mutableFloatStateOf(0f) }
  var displayedProgress by remember { mutableFloatStateOf(0f) }
  var statusText by remember { mutableStateOf("Initializing engine…") }
  var tipIndex by remember { mutableIntStateOf(0) }
  var burstStartedAudio by remember { mutableStateOf(false) }
  var crossfadeTriggered by remember { mutableStateOf(false) }

  // Synthesize and play splash whoosh once on launch if not muted
  LaunchedEffect(Unit) {
    renderer.startupSequenceActive = true
    renderer.startupPhase = StartupPhase.SPLASH
    renderer.startupLoadingElapsedSec = 0f
    renderer.startupBurstProgress = 0f
    if (!isAudioMuted) {
      StartupSynthAudio.playSplashWhoosh(0.55f)
    }
  }

  // Smooth frame-accurate startup timeline driver
  LaunchedEffect(Unit) {
    var lastNs = 0L
    var curPhase = StartupPhase.SPLASH
    var curTotal = 0f
    var curPhaseT = 0f
    var curTipAccum = 0f
    var completed = false

    while (!completed) {
      withFrameNanos { frameNs ->
        val dt =
          if (lastNs == 0L) 0.016f
          else ((frameNs - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastNs = frameNs

        curTotal += dt
        curPhaseT += dt
        totalElapsedSec = curTotal
        phaseElapsedSec = curPhaseT

        // Pull live real loading progress straight from ViceGlRenderer
        val realP = renderer.startupLoadingProgress.coerceIn(0f, 1f)
        displayedProgress =
          if (realP > displayedProgress) {
            (displayedProgress + (realP - displayedProgress) * (dt * 7.5f).coerceIn(0f, 1f))
              .coerceAtMost(1f)
          } else {
            displayedProgress
          }
        if (realP >= 0.999f && displayedProgress > 0.985f) {
          displayedProgress = 1f
        }
        statusText = renderer.startupLoadingStatus

        when (curPhase) {
          StartupPhase.SPLASH -> {
            if (curPhaseT >= SPLASH_DURATION_SEC) {
              curPhase = StartupPhase.LOADING
              curPhaseT = 0f
              curTipAccum = 0f
              phase = curPhase
              renderer.startupPhase = curPhase
            }
          }
          StartupPhase.LOADING -> {
            renderer.startupLoadingElapsedSec = curPhaseT
            curTipAccum += dt
            if (curTipAccum >= TIP_ROTATE_SEC) {
              curTipAccum -= TIP_ROTATE_SEC
              tipIndex = (tipIndex + 1) % STARTUP_TIPS.size
            }
            val assetsDone = renderer.startupAssetsReady || renderer.startupLoadingProgress >= 0.995f
            if (assetsDone && curPhaseT >= MIN_LOADING_DURATION_SEC) {
              displayedProgress = 1f
              curPhase = StartupPhase.INTRO_BURST
              curPhaseT = 0f
              phase = curPhase
              renderer.startupPhase = curPhase
              if (!burstStartedAudio && !isAudioMuted) {
                burstStartedAudio = true
                StartupSynthAudio.playIntroEnergyBurst(0.50f)
              }
            }
          }
          StartupPhase.INTRO_BURST -> {
            val burstP = (curPhaseT / INTRO_BURST_DURATION_SEC).coerceIn(0f, 1f)
            renderer.startupBurstProgress = burstP
            // Right as the bright energy flash peaks (~76%), swap underlying GL scene to the live hangar lobby
            if (burstP >= 0.76f && !crossfadeTriggered) {
              crossfadeTriggered = true
              renderer.startupPhase = StartupPhase.DONE
              renderer.startupSequenceActive = false
            }
            if (burstP >= 1f) {
              curPhase = StartupPhase.DONE
              phase = curPhase
              completed = true
            }
          }
          StartupPhase.DONE -> {
            completed = true
          }
        }
      }
    }

    renderer.startupPhase = StartupPhase.DONE
    renderer.startupSequenceActive = false
    onSequenceComplete()
  }

  val handleSkip: () -> Unit = {
    renderer.startupPhase = StartupPhase.DONE
    renderer.startupSequenceActive = false
    phase = StartupPhase.DONE
    onSequenceComplete()
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .testTag("startup_sequence_root"),
  ) {
    when (phase) {
      StartupPhase.SPLASH -> {
        val alpha =
          when {
            phaseElapsedSec < 0.45f -> (phaseElapsedSec / 0.45f).coerceIn(0f, 1f)
            phaseElapsedSec < 1.05f -> 1f
            else -> (1f - (phaseElapsedSec - 1.05f) / 0.45f).coerceIn(0f, 1f)
          }
        val smoothAlpha = alpha * alpha * (3f - 2f * alpha)
        val glowScale = 0.90f + 0.14f * (phaseElapsedSec / SPLASH_DURATION_SEC).coerceIn(0f, 1f)
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(Color.Black),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.alpha(smoothAlpha),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.size((138f * glowScale).dp),
            ) {
              Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                  brush =
                    Brush.radialGradient(
                      0.0f to StartupCyan.copy(alpha = 0.28f),
                      0.48f to StartupMagenta.copy(alpha = 0.16f),
                      1.0f to Color.Transparent,
                    ),
                  radius = size.minDimension * 0.62f,
                )
              }
              NsHexLogoMark(sizeDp = 104.dp, showGlow = true)
            }
          }
        }
      }

      StartupPhase.LOADING -> {
        // Transparent over live 3D StartupArenaRenderer scene; only crisp edge HUD overlays
        val hudAlpha = (phaseElapsedSec / 0.35f).coerceIn(0f, 1f)
        Box(
          modifier =
            Modifier.fillMaxSize()
              .windowInsetsPadding(WindowInsets.safeDrawing)
              .padding(horizontal = 24.dp, vertical = 18.dp)
              .alpha(hudAlpha),
        ) {
          // Top-left: "NS ARENA" title with neon hexagon mark
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.align(Alignment.TopStart)
                .testTag("startup_brand_header"),
          ) {
            NsHexLogoMark(sizeDp = 42.dp, showGlow = true)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text(
                text = "NS ARENA",
                fontFamily = OrbitronFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                letterSpacing = 3.2.sp,
                color = Color.White,
              )
              Box(
                modifier =
                  Modifier.width(118.dp)
                    .height(2.dp)
                    .background(
                      Brush.horizontalGradient(
                        listOf(StartupCyan, StartupMagenta, Color.Transparent),
                      ),
                    ),
              )
            }
          }

          // Bottom-center: rotating tip above hexagon-segmented loading bar + percentage on right
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier =
              Modifier.align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .padding(bottom = 8.dp),
          ) {
            AnimatedContent(
              targetState = tipIndex,
              transitionSpec = {
                fadeIn(tween(380)) togetherWith fadeOut(tween(260))
              },
              label = "startup_tip_swap",
            ) { idx ->
              Text(
                text = STARTUP_TIPS[idx],
                fontFamily = RajdhaniFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                letterSpacing = 0.4.sp,
                color = Color(0xFFE3ECFF),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier =
                  Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("startup_loading_tip"),
              )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
              modifier = Modifier.fillMaxWidth(),
            ) {
              HexSegmentLoadingBar(
                progress = displayedProgress,
                segmentCount = HEX_SEGMENT_COUNT,
                modifier =
                  Modifier.weight(1f)
                    .height(22.dp)
                    .testTag("startup_hex_loading_bar"),
              )
              Spacer(modifier = Modifier.width(14.dp))
              Text(
                text = "${(displayedProgress * 100f).roundToInt().coerceIn(0, 100)}%",
                fontFamily = OrbitronFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                letterSpacing = 1.sp,
                color = StartupCyan,
                modifier =
                  Modifier.width(56.dp)
                    .testTag("startup_loading_percent"),
              )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
              text = statusText.uppercase(),
              fontFamily = RajdhaniFamily,
              fontWeight = FontWeight.Medium,
              fontSize = 11.sp,
              letterSpacing = 1.8.sp,
              color = Color(0xAA9FB5D8),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      StartupPhase.INTRO_BURST -> {
        val burstP = (phaseElapsedSec / INTRO_BURST_DURATION_SEC).coerceIn(0f, 1f)
        // Bright cyan-white-magenta radial flash peaking at ~0.76 (right as scene swaps to lobby), then fading cleanly
        val flashAlpha =
          when {
            burstP < 0.32f -> 0f
            burstP < 0.76f -> {
              val k = (burstP - 0.32f) / 0.44f
              (k * k).coerceIn(0f, 1f)
            }
            else -> {
              val k = (burstP - 0.76f) / 0.24f
              (1f - k * k).coerceIn(0f, 1f)
            }
          }
        Box(modifier = Modifier.fillMaxSize()) {
          if (flashAlpha > 0.01f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              drawRect(
                brush =
                  Brush.radialGradient(
                    colors =
                      listOf(
                        Color.White.copy(alpha = flashAlpha * 0.96f),
                        StartupCyan.copy(alpha = flashAlpha * 0.85f),
                        StartupMagenta.copy(alpha = flashAlpha * 0.65f),
                        Color(0xFF0A0F1F).copy(alpha = flashAlpha * 0.55f),
                      ),
                    center = Offset(size.width * 0.62f, size.height * 0.44f),
                    radius = size.maxDimension * (0.55f + 0.45f * burstP),
                  ),
              )
            }
          }
        }
      }

      StartupPhase.DONE -> Unit
    }

    // "Skip" button appears in top-right after 2.0 seconds
    if (totalElapsedSec >= SKIP_APPEAR_SEC && phase != StartupPhase.DONE) {
      val skipAlpha = ((totalElapsedSec - SKIP_APPEAR_SEC) / 0.28f).coerceIn(0f, 1f)
      Box(
        modifier =
          Modifier.align(Alignment.TopEnd)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(top = 12.dp, end = 20.dp)
            .alpha(skipAlpha),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.heightIn(min = 48.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(StartupDarkGlass)
              .border(1.dp, StartupCyan.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
              .clickable(onClick = handleSkip)
              .padding(horizontal = 20.dp, vertical = 8.dp)
              .testTag("startup_skip_button"),
        ) {
          Text(
            text = "SKIP",
            fontFamily = OrbitronFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 1.8.sp,
            color = StartupCyan,
          )
        }
      }
    }
  }
}

/**
 * Custom neon hexagon "NS" emblem with dual cyan (#22E6FF) & magenta (#FF2E9A) outline.
 */
@Composable
private fun NsHexLogoMark(
  sizeDp: Dp,
  showGlow: Boolean = true,
  modifier: Modifier = Modifier,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier.size(sizeDp),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val cx = size.width * 0.5f
      val cy = size.height * 0.5f
      val rOuter = size.minDimension * 0.45f
      val rInner = size.minDimension * 0.36f

      fun hexPath(radius: Float): Path =
        Path().apply {
          for (i in 0 until 6) {
            val angle = ((i * 60.0 - 90.0) * PI / 180.0)
            val px = cx + (cos(angle) * radius).toFloat()
            val py = cy + (sin(angle) * radius).toFloat()
            if (i == 0) moveTo(px, py) else lineTo(px, py)
          }
          close()
        }

      val outer = hexPath(rOuter)
      val inner = hexPath(rInner)
      val dualBrush =
        Brush.linearGradient(
          colors = listOf(StartupCyan, StartupMagenta),
          start = Offset(cx - rOuter, cy - rOuter * 0.4f),
          end = Offset(cx + rOuter, cy + rOuter * 0.4f),
        )

      drawPath(outer, color = Color(0xFF070C1A).copy(alpha = 0.88f))
      if (showGlow) {
        drawPath(
          outer,
          brush = dualBrush,
          alpha = 0.28f,
          style = Stroke(width = size.minDimension * 0.11f, join = StrokeJoin.Miter),
        )
      }
      drawPath(
        outer,
        brush = dualBrush,
        style = Stroke(width = size.minDimension * 0.048f, join = StrokeJoin.Miter),
      )
      drawPath(
        inner,
        brush =
          Brush.linearGradient(
            colors = listOf(StartupMagenta.copy(alpha = 0.55f), StartupCyan.copy(alpha = 0.55f)),
            start = Offset(cx + rInner, cy - rInner),
            end = Offset(cx - rInner, cy + rInner),
          ),
        style = Stroke(width = size.minDimension * 0.018f, join = StrokeJoin.Miter),
      )
    }

    Text(
      text = "NS",
      fontFamily = OrbitronFamily,
      fontWeight = FontWeight.Bold,
      fontSize = (sizeDp.value * 0.31f).sp,
      letterSpacing = 1.sp,
      color = Color.White,
    )
  }
}

/**
 * Loading progress bar built from crisp angled hexagon segments transitioning cyan -> magenta.
 */
@Composable
private fun HexSegmentLoadingBar(
  progress: Float,
  segmentCount: Int,
  modifier: Modifier = Modifier,
) {
  val clamped = progress.coerceIn(0f, 1f)
  Canvas(modifier = modifier) {
    val count = segmentCount.coerceAtLeast(1)
    val gap = size.width * 0.010f
    val segW = (size.width - gap * (count - 1)) / count
    val h = size.height
    val slant = (h * 0.28f).coerceAtMost(segW * 0.36f)
    val activeFloat = clamped * count

    for (i in 0 until count) {
      val x0 = i * (segW + gap)
      val x1 = x0 + segW
      val midY = h * 0.5f
      val hex =
        Path().apply {
          moveTo(x0 + slant, 0f)
          lineTo(x1 - slant, 0f)
          lineTo(x1, midY)
          lineTo(x1 - slant, h)
          lineTo(x0 + slant, h)
          lineTo(x0, midY)
          close()
        }

      val fillFrac = (activeFloat - i).coerceIn(0f, 1f)
      val t = if (count <= 1) 0f else i.toFloat() / (count - 1).toFloat()
      val segColor = lerpColor(StartupCyan, StartupMagenta, t)

      drawPath(hex, color = Color(0xFF0C142B).copy(alpha = 0.80f))
      if (fillFrac > 0.02f) {
        if (fillFrac >= 0.99f) {
          drawPath(hex, color = segColor.copy(alpha = 0.28f), style = Stroke(width = 6f, cap = StrokeCap.Round))
          drawPath(hex, color = segColor.copy(alpha = 0.95f))
        } else {
          drawPath(hex, color = segColor.copy(alpha = 0.35f + 0.60f * fillFrac))
        }
      }
      drawPath(
        hex,
        color = if (fillFrac > 0.05f) segColor else Color(0xFF28416E),
        style = Stroke(width = 1.6f),
      )
    }
  }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color {
  val k = t.coerceIn(0f, 1f)
  return Color(
    red = a.red + (b.red - a.red) * k,
    green = a.green + (b.green - a.green) * k,
    blue = a.blue + (b.blue - a.blue) * k,
    alpha = a.alpha + (b.alpha - a.alpha) * k,
  )
}

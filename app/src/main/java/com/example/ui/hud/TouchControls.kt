package com.example.ui.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Paragliding
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsMma
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDown
import com.example.game.state.DropPhase
import com.example.game.state.HudElementId
import com.example.game.state.HudLayoutConfig
import com.example.game.state.WeaponType
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GoldenHour
import com.example.ui.theme.NeonPink
import com.example.ui.theme.PalmMint
import com.example.ui.theme.SunsetCoral
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.ViceSurface
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Max visual travel of the fire button while dragging, as a multiple of its radius. */
const val FIRE_DRAG_MAX_RADIUS: Float = 1.4f

/** Multiplier applied to the camera look sensitivity while dragging from the fire button. */
const val FIRE_DRAG_SENS_MULT: Float = 1.0f

/** Fraction of screen width on the left side that activates the floating joystick. */
const val JOYSTICK_LEFT_ZONE_FRACTION: Float = 0.48f

/** Fraction of screen height reserved at the top so radar/voice buttons stay unobstructed. */
const val JOYSTICK_TOP_EXCLUSION_FRACTION: Float = 0.24f

/** Max joystick knob travel as a fraction of the joystick diameter. */
const val JOYSTICK_DRAG_MAX_RADIUS: Float = 0.36f

class FloatingJoystickState {
  var activePointerId: PointerId? by mutableStateOf(null)
  var ownerToken: Int by mutableStateOf(0) // 0 = idle, 1 = left zone, 2 = home circle
  var isActive: Boolean by mutableStateOf(false)
  var dragSprintTriggered: Boolean by mutableStateOf(false)
  var originShiftX: Float by mutableFloatStateOf(0f)
  var originShiftY: Float by mutableFloatStateOf(0f)
  var knobOffsetX: Float by mutableFloatStateOf(0f)
  var knobOffsetY: Float by mutableFloatStateOf(0f)
  var homeCenterInContainer: Offset = Offset.Zero
  var hasHomeCenter: Boolean = false
  val snapShiftX = Animatable(0f)
  val snapShiftY = Animatable(0f)
  var snapBackJob: Job? = null

  fun cancelSnapBack() {
    snapBackJob?.cancel()
    snapBackJob = null
  }

  fun releaseAndSnapHome(
    scope: kotlinx.coroutines.CoroutineScope,
    onMove: (Float, Float) -> Unit,
    onDragSprintChange: (Boolean) -> Unit,
  ) {
    val fromX = originShiftX
    val fromY = originShiftY
    activePointerId = null
    ownerToken = 0
    isActive = false
    originShiftX = 0f
    originShiftY = 0f
    knobOffsetX = 0f
    knobOffsetY = 0f
    if (dragSprintTriggered) {
      dragSprintTriggered = false
      onDragSprintChange(false)
    }
    onMove(0f, 0f)
    snapBackJob?.cancel()
    snapBackJob =
      scope.launch(start = CoroutineStart.UNDISPATCHED) {
        snapShiftX.snapTo(fromX)
        snapShiftY.snapTo(fromY)
        launch { snapShiftX.animateTo(0f, tween(durationMillis = 90, easing = LinearOutSlowInEasing)) }
        launch { snapShiftY.animateTo(0f, tween(durationMillis = 90, easing = LinearOutSlowInEasing)) }
      }
  }
}

@Composable
fun rememberFloatingJoystickState(): FloatingJoystickState = remember { FloatingJoystickState() }

@Composable
fun LeftScreenFloatingJoystickZone(
  state: FloatingJoystickState,
  joystickSize: Dp,
  isDynamicWheel: Boolean,
  runMode: String,
  onMove: (Float, Float) -> Unit,
  onDragSprintChange: (Boolean) -> Unit,
  onTouchDown: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scope = rememberCoroutineScope()
  val density = androidx.compose.ui.platform.LocalDensity.current
  val maxRadiusPx = remember(joystickSize, density) { with(density) { joystickSize.toPx() } * JOYSTICK_DRAG_MAX_RADIUS }
  var zoneTopLeftInContainer by remember { mutableStateOf(Offset.Zero) }
  val latestOnMove by rememberUpdatedState(onMove)
  val latestOnDragSprintChange by rememberUpdatedState(onDragSprintChange)
  val latestOnTouchDown by rememberUpdatedState(onTouchDown)
  val latestMaxRadiusPx by rememberUpdatedState(maxRadiusPx)
  val latestDynamic by rememberUpdatedState(isDynamicWheel)
  val latestRunMode by rememberUpdatedState(runMode)

  Box(
    modifier =
      modifier
        .fillMaxWidth(JOYSTICK_LEFT_ZONE_FRACTION)
        .fillMaxHeight(1f - JOYSTICK_TOP_EXCLUSION_FRACTION)
        .onGloballyPositioned { coords -> zoneTopLeftInContainer = coords.positionInParent() }
        .testTag("floating_joystick_zone")
        .pointerInput(state) {
          var myPointerId: PointerId? = null
          var pressPos = Offset.Zero
          try {
            awaitPointerEventScope {
              while (true) {
                val event = awaitPointerEvent()
                if (myPointerId == null) {
                  if (state.ownerToken != 0) continue
                  val down =
                    event.changes.firstOrNull { change ->
                      change.changedToDown() && !change.isConsumed
                    } ?: continue
                  myPointerId = down.id
                  pressPos = down.position
                  state.cancelSnapBack()
                  state.activePointerId = down.id
                  state.ownerToken = 1
                  state.isActive = true
                  state.knobOffsetX = 0f
                  state.knobOffsetY = 0f
                  if (latestDynamic && state.hasHomeCenter) {
                    val tapInContainer = zoneTopLeftInContainer + down.position
                    val shift = tapInContainer - state.homeCenterInContainer
                    state.originShiftX = shift.x
                    state.originShiftY = shift.y
                  } else {
                    state.originShiftX = 0f
                    state.originShiftY = 0f
                  }
                  down.consume()
                  latestOnTouchDown()
                  latestOnMove(0f, 0f)
                } else {
                  val change = event.changes.firstOrNull { it.id == myPointerId }
                  if (change == null || !change.pressed) {
                    myPointerId = null
                    if (state.ownerToken == 1) {
                      state.releaseAndSnapHome(scope, latestOnMove, latestOnDragSprintChange)
                    }
                  } else {
                    val dx = change.position.x - pressPos.x
                    val dy = change.position.y - pressPos.y
                    val dist = hypot(dx, dy)
                    val maxR = latestMaxRadiusPx.coerceAtLeast(1f)
                    val clampedDist = dist.coerceAtMost(maxR)
                    val nx = if (dist > 1e-3f) (dx / dist) * (clampedDist / maxR) else 0f
                    val ny = if (dist > 1e-3f) (dy / dist) * (clampedDist / maxR) else 0f
                    state.knobOffsetX = nx * maxR
                    state.knobOffsetY = ny * maxR
                    latestOnMove(nx, ny)
                    val rm = latestRunMode
                    if (rm == "Drag" || rm == "Mixed") {
                      val shouldSprint = ny < -0.56f && kotlin.math.abs(nx) < 0.72f
                      if (shouldSprint != state.dragSprintTriggered) {
                        state.dragSprintTriggered = shouldSprint
                        latestOnDragSprintChange(shouldSprint)
                      }
                    } else if (state.dragSprintTriggered) {
                      state.dragSprintTriggered = false
                      latestOnDragSprintChange(false)
                    }
                    change.consume()
                  }
                }
              }
            }
          } finally {
            if (myPointerId != null || state.ownerToken == 1) {
              myPointerId = null
              if (state.ownerToken == 1) {
                state.releaseAndSnapHome(scope, latestOnMove, latestOnDragSprintChange)
              }
            }
          }
        },
  )
}

internal fun Modifier.hudElementOffset(
  id: HudElementId,
  hudConfig: HudLayoutConfig,
  containerWidthPx: Float,
  containerHeightPx: Float,
): Modifier {
  val alphaVal = hudConfig.opacityOf(id)
  val withAlpha =
    if (alphaVal < 0.995f) this.graphicsLayer { alpha = alphaVal } else this
  if (containerWidthPx <= 1f || containerHeightPx <= 1f) return withAlpha
  val off = hudConfig.offsetOf(id)
  if (kotlin.math.abs(off.normX) < 0.001f && kotlin.math.abs(off.normY) < 0.001f) return withAlpha
  return withAlpha.offset {
    IntOffset(
      x = (off.normX * containerWidthPx).roundToInt(),
      y = (off.normY * containerHeightPx).roundToInt(),
    )
  }
}

@Composable
fun VirtualJoystick(
  onMove: (Float, Float) -> Unit,
  modifier: Modifier = Modifier,
  size: Dp = 128.dp,
  isDynamicWheel: Boolean = true,
  runMode: String = "Mixed",
  isSprintingActive: Boolean = false,
  onDragSprintChange: (Boolean) -> Unit = {},
  onTouchDown: () -> Unit = {},
  floatingState: FloatingJoystickState? = null,
) {
  val state = floatingState ?: rememberFloatingJoystickState()
  val scope = rememberCoroutineScope()
  val latestOnMove by rememberUpdatedState(onMove)
  val latestOnDragSprintChange by rememberUpdatedState(onDragSprintChange)
  val latestOnTouchDown by rememberUpdatedState(onTouchDown)
  val latestDynamic by rememberUpdatedState(isDynamicWheel)
  val latestRunMode by rememberUpdatedState(runMode)

  val isActive = state.isActive
  val dragSprintTriggered = state.dragSprintTriggered
  val visualShiftX = if (isActive) state.originShiftX else state.snapShiftX.value
  val visualShiftY = if (isActive) state.originShiftY else state.snapShiftY.value
  val showGhostRing = isActive && hypot(state.originShiftX, state.originShiftY) > 6f
  val stickScale by
    animateFloatAsState(
      targetValue = if (isActive) 1.05f else 1.0f,
      animationSpec = tween(durationMillis = 90, easing = LinearOutSlowInEasing),
      label = "joystick_scale",
    )

  // Unmoving home anchor: owns fallback pointer capture & testTag while moving visual uses graphicsLayer
  Box(
    modifier =
      modifier
        .size(size)
        .onGloballyPositioned { coords ->
          val pos = coords.positionInParent()
          state.homeCenterInContainer = Offset(
            x = pos.x + coords.size.width * 0.5f,
            y = pos.y + coords.size.height * 0.5f,
          )
          state.hasHomeCenter = true
        }
        .testTag("movement_joystick")
        .pointerInput(state) {
          var myPointerId: PointerId? = null
          var origin = Offset.Zero
          val maxRadius = this.size.width * JOYSTICK_DRAG_MAX_RADIUS
          val center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
          try {
            awaitPointerEventScope {
              while (true) {
                val event = awaitPointerEvent()
                if (myPointerId == null) {
                  if (state.ownerToken != 0) continue
                  val down =
                    event.changes.firstOrNull { change ->
                      change.changedToDown() && !change.isConsumed
                    } ?: continue
                  myPointerId = down.id
                  state.cancelSnapBack()
                  state.activePointerId = down.id
                  state.ownerToken = 2
                  state.isActive = true
                  down.consume()
                  latestOnTouchDown()

                  origin =
                    if (latestDynamic) {
                      down.position
                    } else {
                      center
                    }
                  val shift = origin - center
                  state.originShiftX = shift.x
                  state.originShiftY = shift.y
                  state.knobOffsetX = 0f
                  state.knobOffsetY = 0f
                  latestOnMove(0f, 0f)
                } else {
                  val change = event.changes.firstOrNull { it.id == myPointerId }
                  if (change == null || !change.pressed) {
                    myPointerId = null
                    if (state.ownerToken == 2) {
                      state.releaseAndSnapHome(scope, latestOnMove, latestOnDragSprintChange)
                    }
                  } else {
                    val dx = change.position.x - origin.x
                    val dy = change.position.y - origin.y
                    val dist = hypot(dx, dy)
                    val clampedDist = dist.coerceAtMost(maxRadius)
                    val nx = if (dist > 1e-3f) (dx / dist) * (clampedDist / maxRadius) else 0f
                    val ny = if (dist > 1e-3f) (dy / dist) * (clampedDist / maxRadius) else 0f
                    state.knobOffsetX = nx * maxRadius
                    state.knobOffsetY = ny * maxRadius
                    latestOnMove(nx, ny)
                    val rm = latestRunMode
                    if (rm == "Drag" || rm == "Mixed") {
                      val shouldSprint = ny < -0.56f && kotlin.math.abs(nx) < 0.72f
                      if (shouldSprint != state.dragSprintTriggered) {
                        state.dragSprintTriggered = shouldSprint
                        latestOnDragSprintChange(shouldSprint)
                      }
                    } else if (state.dragSprintTriggered) {
                      state.dragSprintTriggered = false
                      latestOnDragSprintChange(false)
                    }
                    change.consume()
                  }
                }
              }
            }
          } finally {
            if (myPointerId != null || state.ownerToken == 2) {
              myPointerId = null
              if (state.ownerToken == 2) {
                state.releaseAndSnapHome(scope, latestOnMove, latestOnDragSprintChange)
              }
            }
          }
        },
    contentAlignment = Alignment.Center,
  ) {
    // 1. Subtle faded ghost ring at home position when floating joystick moves elsewhere on the left screen
    if (showGhostRing) {
      Box(
        modifier =
          Modifier.size(size)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.05f))
            .border(width = 1.4.dp, color = Color.White.copy(alpha = 0.34f), shape = CircleShape),
      )
    }

    // 2. Real moving joystick ring & knob translated via GPU layer
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(size)
          .graphicsLayer {
            translationX = visualShiftX
            translationY = visualShiftY
            scaleX = stickScale
            scaleY = stickScale
          }
          .clip(CircleShape)
          .background(ViceSurface.copy(alpha = if (isActive) 0.85f else 0.56f))
          .border(
            width = 1.5.dp,
            color =
              when {
                dragSprintTriggered || isSprintingActive -> GoldenHour
                isActive -> ElectricCyan
                else -> Color.White.copy(alpha = 0.25f)
              },
            shape = CircleShape,
          ),
    ) {
      Canvas(modifier = Modifier.matchParentSize()) {
        val c = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
        val dim = this.size.minDimension
        drawCircle(
          color = Color.White.copy(alpha = 0.08f),
          radius = dim * 0.28f,
          center = c,
        )
        if ((runMode == "Drag" || runMode == "Mixed") && isActive) {
          drawCircle(
            color = if (dragSprintTriggered) GoldenHour else Color.White.copy(alpha = 0.48f),
            radius = dim * if (dragSprintTriggered) 0.092f else 0.072f,
            center = Offset(c.x, (c.y - dim * 0.36f).coerceAtLeast(dim * 0.10f)),
          )
        }
        val knobCenter = c + Offset(state.knobOffsetX, state.knobOffsetY)
        val knobRadius = (dim * 0.172f).coerceIn(10f, 70f)
        drawCircle(
          brush =
            Brush.radialGradient(
              colors =
                if (dragSprintTriggered || isSprintingActive) listOf(GoldenHour, Color(0xFFB57C00))
                else listOf(ElectricCyan, Color(0xFF158A9E)),
              center = knobCenter,
              radius = (dim * 0.24f).coerceAtLeast(12f),
            ),
          radius = knobRadius,
          center = knobCenter,
        )
        drawCircle(
          color = Color.White.copy(alpha = 0.7f),
          radius = (dim * 0.062f).coerceIn(4f, 26f),
          center = knobCenter,
        )
      }
    }
  }
}

@Composable
fun FreeCameraEyeButton(
  onDragStart: () -> Unit,
  onDragDelta: (Float, Float) -> Unit,
  onDragEnd: () -> Unit,
  modifier: Modifier = Modifier,
  diameter: Dp = 46.dp,
) {
  var isDragging by remember { mutableStateOf(false) }
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .size(diameter)
        .clip(CircleShape)
        .background(if (isDragging) GoldenHour.copy(alpha = 0.35f) else ViceSurface.copy(alpha = 0.80f))
        .border(
          width = if (isDragging) 1.8.dp else 1.2.dp,
          color = if (isDragging) GoldenHour else ElectricCyan.copy(alpha = 0.65f),
          shape = CircleShape,
        )
        .testTag("free_camera_eye_button")
        .pointerInput(Unit) {
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            down.consume()
            isDragging = true
            onDragStart()
            var lastPos = down.position
            while (true) {
              val event = awaitPointerEvent()
              val change = event.changes.firstOrNull { it.id == down.id }
              if (change == null || !change.pressed) break
              change.consume()
              val delta = change.position - lastPos
              lastPos = change.position
              if (kotlin.math.abs(delta.x) > 0.01f || kotlin.math.abs(delta.y) > 0.01f) {
                onDragDelta(delta.x, delta.y)
              }
            }
            isDragging = false
            onDragEnd()
          }
        },
  ) {
    Icon(
      imageVector = Icons.Filled.Visibility,
      contentDescription = "Free Camera Look",
      tint = if (isDragging) Color.White else GoldenHour,
      modifier = Modifier.size((diameter.value * 0.46f).dp),
    )
  }
}

@Composable
fun HoldControlButton(
  label: String,
  icon: ImageVector,
  accentColor: Color,
  onPressChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  width: Dp = 68.dp,
  height: Dp = 68.dp,
  testTagName: String = "",
) {
  var pressed by remember { mutableStateOf(false) }
  val isCompact = height < 52.dp || width < 52.dp

  val iconDp = (minOf(width.value, height.value) * 0.34f).coerceIn(10f, 34f).dp
  val labelSp = (minOf(width.value, height.value) * 0.175f).coerceIn(6.8f, 14f).sp
  Box(
    modifier =
      modifier
        .size(width = width, height = height)
        .clip(RoundedCornerShape(if (isCompact) 12.dp else 18.dp))
        .background(
          if (pressed) accentColor.copy(alpha = 0.38f) else ViceSurface.copy(alpha = 0.78f)
        )
        .border(
          width = if (pressed) 1.8.dp else 1.1.dp,
          color = if (pressed) accentColor else accentColor.copy(alpha = 0.50f),
          shape = RoundedCornerShape(if (isCompact) 12.dp else 18.dp),
        )
        .then(if (testTagName.isNotEmpty()) Modifier.testTag(testTagName) else Modifier)
        .pointerInput(Unit) {
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            down.consume()
            pressed = true
            onPressChange(true)
            while (true) {
              val event = awaitPointerEvent()
              val change = event.changes.firstOrNull { it.id == down.id }
              if (change == null || !change.pressed) break
              change.consume()
            }
            pressed = false
            onPressChange(false)
          }
        },
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (pressed) Color.White else accentColor,
        modifier = Modifier.size(iconDp),
      )
      Spacer(modifier = Modifier.height(if (isCompact) 1.dp else 2.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = labelSp),
        color = TextPrimary,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun OnFootActionPad(
  nearbyVehicleName: String?,
  nearbyVehicleOccupied: Boolean,
  nearbyBoatName: String?,
  nearbyBoatOccupied: Boolean,
  nearbyGunShop: Boolean,
  nearbyMarketStallLabel: String? = null,
  nearbyDoorLabel: String? = null,
  nearbyDoorIsOpen: Boolean = false,
  nearbyFriendCandidate: Boolean,
  nearbyParkourLabel: String?,
  isSitting: Boolean,
  isProne: Boolean = false,
  isScoped: Boolean,
  equippedWeapon: WeaponType,
  glooWallCount: Int = 0,
  isHoldingGlooWall: Boolean = false,
  fragGrenadeCount: Int = 0,
  isHoldingFragGrenade: Boolean = false,
  throwableSlotMode: String = "Single Slot",
  selectedSingleThrowableIsFrag: Boolean = false,
  quickWeaponSwitchVisible: Boolean = false,
  quickReloadVisible: Boolean = false,
  magazineAmmo: Int = 0,
  magazineMax: Int = 0,
  isReloading: Boolean = false,
  onJumpTap: () -> Unit,
  onClimbTap: () -> Unit,
  onEnterCraftTap: () -> Unit,
  onSitToggleTap: () -> Unit,
  onProneToggleTap: () -> Unit = {},
  onBefriendTap: () -> Unit,
  onScopeToggleTap: () -> Unit,
  onFireChange: (Boolean) -> Unit,
  onFireDragDelta: (Float, Float) -> Unit = { _, _ -> },
  onQuickWeaponSwitchTap: () -> Unit = {},
  onQuickReloadTap: () -> Unit = {},
  onOpenGunShopTap: () -> Unit,
  onBuyMarketSnackTap: () -> Unit = {},
  onToggleDoorTap: () -> Unit = {},
  onDeployGlooWallTap: () -> Unit = {},
  onThrowFragTap: () -> Unit = {},
  onToggleSingleThrowableTap: () -> Unit = {},
  modifier: Modifier = Modifier,
  compactScale: Float = 1f,
  hudConfig: HudLayoutConfig = HudLayoutConfig.DEFAULT,
  containerWidthPx: Float = 0f,
  containerHeightPx: Float = 0f,
) {
  val ctxScale = compactScale * hudConfig.effectiveScale(HudElementId.CONTEXT_ACTION)
  val glooScale = compactScale * hudConfig.effectiveScale(HudElementId.GLOO_WALL)
  val fragScale = compactScale * hudConfig.effectiveScale(HudElementId.FRAG_GRENADE)
  val sitScale = compactScale * hudConfig.effectiveScale(HudElementId.SIT)
  val sleepScale = compactScale * hudConfig.effectiveScale(HudElementId.SLEEP)
  val scopeScale = compactScale * hudConfig.effectiveScale(HudElementId.SCOPE)
  val shootScale = compactScale * hudConfig.effectiveScale(HudElementId.SHOOT)
  val jumpScale = compactScale * hudConfig.effectiveScale(HudElementId.JUMP)
  val swapScale = compactScale * hudConfig.effectiveScale(HudElementId.QUICK_SWAP)
  val reloadScale = compactScale * hudConfig.effectiveScale(HudElementId.RELOAD)

  Box(modifier = modifier) {
    // Independent Context Actions (Climb / Add Buddy / Drive / Sail / Buy)
    Row(
      horizontalArrangement = Arrangement.spacedBy((7f * compactScale).dp),
      modifier =
        Modifier.align(Alignment.BottomEnd)
          .offset(x = -(8f * compactScale).dp, y = -(206f * compactScale).dp)
          .hudElementOffset(HudElementId.CONTEXT_ACTION, hudConfig, containerWidthPx, containerHeightPx),
    ) {
      if (nearbyDoorLabel != null) {
        TapControlButton(
          label = if (nearbyDoorIsOpen) "CLOSE DOOR" else "OPEN DOOR",
          icon = Icons.Filled.MeetingRoom,
          accentColor = if (nearbyDoorIsOpen) SunsetCoral else PalmMint,
          onClick = onToggleDoorTap,
          width = (114f * ctxScale).dp,
          height = (52f * ctxScale).dp,
          testTagName = "door_toggle_button",
        )
      }
      if (nearbyParkourLabel != null) {
        TapControlButton(
          label = nearbyParkourLabel,
          icon = Icons.Filled.Upgrade,
          accentColor = ElectricCyan,
          onClick = onClimbTap,
          width = (108f * ctxScale).dp,
          height = (50f * ctxScale).dp,
          testTagName = "climb_button",
        )
      }
      if (nearbyFriendCandidate) {
        TapControlButton(
          label = "ADD BUDDY",
          icon = Icons.Filled.PersonAdd,
          accentColor = GoldenHour,
          onClick = onBefriendTap,
          width = (88f * ctxScale).dp,
          height = (50f * ctxScale).dp,
          testTagName = "befriend_button",
        )
      }
      when {
        nearbyBoatName != null -> {
          TapControlButton(
            label = if (nearbyBoatOccupied) "HIJACK" else "SAIL BOAT",
            icon = Icons.Filled.DirectionsBoat,
            accentColor = if (nearbyBoatOccupied) NeonPink else PalmMint,
            onClick = onEnterCraftTap,
            width = (104f * ctxScale).dp,
            height = (50f * ctxScale).dp,
            testTagName = "enter_boat_button",
          )
        }
        nearbyVehicleName != null -> {
          TapControlButton(
            label = if (nearbyVehicleOccupied) "HIJACK" else "DRIVE",
            icon = Icons.Filled.DirectionsCar,
            accentColor = if (nearbyVehicleOccupied) NeonPink else GoldenHour,
            onClick = onEnterCraftTap,
            width = (96f * ctxScale).dp,
            height = (50f * ctxScale).dp,
            testTagName = "enter_car_button",
          )
        }
        nearbyGunShop -> {
          TapControlButton(
            label = "BUY GUNS",
            icon = Icons.Filled.Storefront,
            accentColor = GoldenHour,
            onClick = onOpenGunShopTap,
            width = (106f * ctxScale).dp,
            height = (50f * ctxScale).dp,
            testTagName = "context_gun_shop_button",
          )
        }
        nearbyMarketStallLabel != null -> {
          TapControlButton(
            label = "BUY $25",
            icon = Icons.Filled.ShoppingBasket,
            accentColor = PalmMint,
            onClick = onBuyMarketSnackTap,
            width = (104f * ctxScale).dp,
            height = (50f * ctxScale).dp,
            testTagName = "buy_market_snack_button",
          )
        }
      }
    }

    // Independent Upper-Right Row: QUICK SWAP · RELOAD · THROWABLES · JUMP
    if (quickWeaponSwitchVisible) {
      val swapD = (44f * swapScale).dp
      FreeFireGlyphTapCircle(
        glyph = FreeFireHudGlyph.SWAP_ARROWS,
        contentDesc = "Quick Weapon Switch",
        onClick = onQuickWeaponSwitchTap,
        diameter = swapD,
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .offset(
              x = -((226f * compactScale).dp - swapD * 0.5f),
              y = -((92f * compactScale).dp - swapD * 0.5f),
            )
            .hudElementOffset(HudElementId.QUICK_SWAP, hudConfig, containerWidthPx, containerHeightPx),
        testTagName = "quick_weapon_switch_button",
      )
    }

    if (quickReloadVisible && equippedWeapon != WeaponType.FISTS && magazineMax > 0) {
      val reloadD = (48f * reloadScale).dp
      FreeFireGlyphTapCircle(
        glyph = FreeFireHudGlyph.RELOAD_MAG,
        contentDesc = "Reload",
        onClick = onQuickReloadTap,
        diameter = reloadD,
        badgeText = if (isReloading) "..." else "$magazineAmmo",
        isActive = isReloading || magazineAmmo == 0,
        activeAccent = if (magazineAmmo == 0) SunsetCoral else GoldenHour,
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .offset(
              x = -((168f * compactScale).dp - reloadD * 0.5f),
              y = -((92f * compactScale).dp - reloadD * 0.5f),
            )
            .hudElementOffset(HudElementId.RELOAD, hudConfig, containerWidthPx, containerHeightPx),
        testTagName = "quick_reload_button",
      )
    }

    if (throwableSlotMode == "Double Slot") {
      if (fragGrenadeCount > 0) {
        val fragD = (44f * fragScale).dp
        FreeFireGlyphTapCircle(
          glyph = FreeFireHudGlyph.GRENADE_PINEAPPLE,
          contentDesc = if (isHoldingFragGrenade) "Stow Frag Grenade" else "Hold Frag Grenade",
          onClick = onThrowFragTap,
          diameter = fragD,
          badgeText = "$fragGrenadeCount",
          isActive = isHoldingFragGrenade,
          activeAccent = Color(0xFFFF2A2A),
          modifier =
            Modifier.align(Alignment.BottomEnd)
              .offset(
                x = -((282f * compactScale).dp - fragD * 0.5f),
                y = -((92f * compactScale).dp - fragD * 0.5f),
              )
              .hudElementOffset(HudElementId.FRAG_GRENADE, hudConfig, containerWidthPx, containerHeightPx),
          testTagName = "frag_grenade_button",
        )
      }
      if (glooWallCount > 0) {
        val glooD = (48f * glooScale).dp
        FreeFireCircleCountButton(
          icon = Icons.Filled.Shield,
          contentDesc = if (isHoldingGlooWall) "Stow Gloo Wall" else "Hold Gloo Wall",
          count = glooWallCount,
          onClick = onDeployGlooWallTap,
          diameter = glooD,
          isActive = isHoldingGlooWall,
          activeAccent = ElectricCyan,
          modifier =
            Modifier.align(Alignment.BottomEnd)
              .offset(
                x = -((98f * compactScale).dp - glooD * 0.5f),
                y = -((104f * compactScale).dp - glooD * 0.5f),
              )
              .hudElementOffset(HudElementId.GLOO_WALL, hudConfig, containerWidthPx, containerHeightPx),
          testTagName = "gloo_wall_button",
        )
      }
    } else if (glooWallCount > 0 || fragGrenadeCount > 0) {
      val itemD = (48f * glooScale).dp
      val hasBoth = glooWallCount > 0 && fragGrenadeCount > 0
      val groupEstW = if (hasBoth) itemD + (25f * glooScale).dp else itemD
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((3f * glooScale).dp),
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .offset(
              x = -((98f * compactScale).dp - groupEstW * 0.5f),
              y = -((104f * compactScale).dp - itemD * 0.5f),
            )
            .hudElementOffset(HudElementId.GLOO_WALL, hudConfig, containerWidthPx, containerHeightPx),
      ) {
        val activeFrag = !isHoldingGlooWall && (isHoldingFragGrenade || (selectedSingleThrowableIsFrag && fragGrenadeCount > 0) || glooWallCount <= 0)
        if (activeFrag) {
          FreeFireGlyphTapCircle(
            glyph = FreeFireHudGlyph.GRENADE_PINEAPPLE,
            contentDesc = if (isHoldingFragGrenade) "Stow Frag Grenade" else "Hold Frag Grenade",
            onClick = onThrowFragTap,
            diameter = itemD,
            badgeText = "$fragGrenadeCount",
            isActive = isHoldingFragGrenade,
            activeAccent = Color(0xFFFF2A2A),
            testTagName = "frag_grenade_button",
          )
        } else {
          FreeFireCircleCountButton(
            icon = Icons.Filled.Shield,
            contentDesc = if (isHoldingGlooWall) "Stow Gloo Wall" else "Hold Gloo Wall",
            count = glooWallCount,
            onClick = onDeployGlooWallTap,
            diameter = itemD,
            isActive = isHoldingGlooWall,
            activeAccent = ElectricCyan,
            testTagName = "gloo_wall_button",
          )
        }
        if (hasBoth) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size((22f * glooScale).dp)
                .clip(CircleShape)
                .background(Color(0xFF141820).copy(alpha = 0.72f))
                .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                .clickable(onClick = onToggleSingleThrowableTap)
                .testTag("toggle_single_throwable_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.SwapHoriz,
              contentDescription = "Switch Throwable",
              tint = Color.White,
              modifier = Modifier.size((13f * glooScale).dp),
            )
          }
        }
      }
    }

    val jumpD = (54f * jumpScale).dp
    FreeFireCircleTapButton(
      kind = FreeFirePostureKind.JUMP,
      onClick = onJumpTap,
      modifier =
        Modifier.align(Alignment.BottomEnd)
          .offset(
            x = -((28f * compactScale).dp - jumpD * 0.5f),
            y = -((92f * compactScale).dp - jumpD * 0.5f),
          )
          .hudElementOffset(HudElementId.JUMP, hudConfig, containerWidthPx, containerHeightPx),
      diameter = jumpD,
      testTagName = "jump_button",
    )

    // Independent Lower-Right Row: SCOPE · FIRE / PUNCH · SLEEP · SIT
    if (equippedWeapon != WeaponType.FISTS) {
      val scopeD = (52f * scopeScale).dp
      FreeFireGlyphTapCircle(
        glyph = FreeFireHudGlyph.SCOPE_RETICLE,
        contentDesc = if (isScoped) "Unscope" else "Scope",
        onClick = onScopeToggleTap,
        diameter = scopeD,
        isActive = isScoped,
        activeAccent = GoldenHour,
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .offset(
              x = -((226f * compactScale).dp - scopeD * 0.5f),
              y = -((30f * compactScale).dp - scopeD * 0.5f),
            )
            .hudElementOffset(HudElementId.SCOPE, hudConfig, containerWidthPx, containerHeightPx),
        testTagName = "scope_button",
      )
    }

    val shootD = (74f * shootScale).dp
    FreeFireFireHoldCircle(
      onPressChange = onFireChange,
      onDragDelta = onFireDragDelta,
      diameter = shootD,
      isFistMode = (equippedWeapon == WeaponType.FISTS),
      isGlooPlaceMode = isHoldingGlooWall,
      isGrenadeThrowMode = isHoldingFragGrenade,
      accentColor = Color(equippedWeapon.accentColorHex),
      modifier =
        Modifier.align(Alignment.BottomEnd)
          .offset(
            x = -((98f * compactScale).dp - shootD * 0.5f),
            y = -((38f * compactScale).dp - shootD * 0.5f),
          )
          .hudElementOffset(HudElementId.SHOOT, hudConfig, containerWidthPx, containerHeightPx),
      testTagName = "fire_button",
    )

    val sleepD = (52f * sleepScale).dp
    FreeFireCircleTapButton(
      kind = FreeFirePostureKind.SLEEP,
      onClick = onProneToggleTap,
      modifier =
        Modifier.align(Alignment.BottomEnd)
          .offset(
            x = -((168f * compactScale).dp - sleepD * 0.5f),
            y = -((30f * compactScale).dp - sleepD * 0.5f),
          )
          .hudElementOffset(HudElementId.SLEEP, hudConfig, containerWidthPx, containerHeightPx),
      diameter = sleepD,
      isActive = isProne,
      activeAccent = ElectricCyan,
      testTagName = "sleep_button",
    )

    val sitD = (54f * sitScale).dp
    FreeFireCircleTapButton(
      kind = FreeFirePostureKind.SIT,
      onClick = onSitToggleTap,
      modifier =
        Modifier.align(Alignment.BottomEnd)
          .offset(
            x = -((28f * compactScale).dp - sitD * 0.5f),
            y = -((30f * compactScale).dp - sitD * 0.5f),
          )
          .hudElementOffset(HudElementId.SIT, hudConfig, containerWidthPx, containerHeightPx),
      diameter = sitD,
      isActive = isSitting,
      activeAccent = PalmMint,
      testTagName = "sit_button",
    )
  }
}

@Composable
fun FreeFireGlyphTapCircle(
  glyph: FreeFireHudGlyph,
  contentDesc: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  diameter: Dp = 46.dp,
  badgeText: String? = null,
  isActive: Boolean = false,
  activeAccent: Color = GoldenHour,
  iconTint: Color = Color.White,
  testTagName: String = "",
) {
  var pressed by remember { mutableStateOf(false) }
  val lit = pressed || isActive
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .size(diameter)
        .clip(CircleShape)
        .background(
          if (isActive) activeAccent.copy(alpha = 0.28f)
          else if (pressed) Color.White.copy(alpha = 0.24f)
          else Color(0xFF141820).copy(alpha = 0.62f)
        )
        .border(
          width = if (lit) 1.7.dp else 1.1.dp,
          color = if (isActive) activeAccent else Color.White.copy(alpha = 0.42f),
          shape = CircleShape,
        )
        .then(if (testTagName.isNotEmpty()) Modifier.testTag(testTagName) else Modifier)
        .pointerInput(onClick) {
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            down.consume()
            pressed = true
            var fired = false
            while (true) {
              val event = awaitPointerEvent()
              val change = event.changes.firstOrNull { it.id == down.id }
              if (change == null || !change.pressed) {
                fired = true
                break
              }
              change.consume()
            }
            pressed = false
            if (fired) onClick()
          }
        },
  ) {
    FreeFireHudGlyphIcon(
      glyph = glyph,
      tint = iconTint,
      modifier = Modifier.size(diameter * 0.62f),
    )
    if (!badgeText.isNullOrEmpty()) {
      Text(
        text = badgeText,
        style = MaterialTheme.typography.labelSmall.copy(
          fontSize = (diameter.value * 0.20f).coerceIn(7.5f, 12f).sp,
          fontWeight = FontWeight.ExtraBold,
        ),
        color = Color.White,
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .padding(end = 3.dp, bottom = 2.dp),
      )
    }
  }
}

@Composable
fun FreeFireCircleCountButton(
  icon: ImageVector,
  contentDesc: String,
  count: Int,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  diameter: Dp = 48.dp,
  isActive: Boolean = false,
  activeAccent: Color = ElectricCyan,
  testTagName: String = "",
) {
  var pressed by remember { mutableStateOf(false) }
  val lit = pressed || isActive
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .size(diameter)
        .clip(CircleShape)
        .background(
          when {
            isActive -> activeAccent.copy(alpha = 0.34f)
            pressed -> Color.White.copy(alpha = 0.24f)
            else -> Color(0xFF141820).copy(alpha = 0.62f)
          }
        )
        .border(
          width = if (lit) 1.9.dp else 1.1.dp,
          color = if (isActive) activeAccent else Color.White.copy(alpha = 0.42f),
          shape = CircleShape,
        )
        .then(if (testTagName.isNotEmpty()) Modifier.testTag(testTagName) else Modifier)
        .pointerInput(onClick) {
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            down.consume()
            pressed = true
            var fired = false
            while (true) {
              val event = awaitPointerEvent()
              val change = event.changes.firstOrNull { it.id == down.id }
              if (change == null || !change.pressed) {
                fired = true
                break
              }
              change.consume()
            }
            pressed = false
            if (fired) onClick()
          }
        },
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDesc,
      tint = if (isActive) Color.White else Color.White,
      modifier = Modifier.size(diameter * 0.52f),
    )
    Text(
      text = "$count",
      style = MaterialTheme.typography.labelSmall.copy(
        fontSize = (diameter.value * 0.20f).coerceIn(7.5f, 12f).sp,
        fontWeight = FontWeight.ExtraBold,
      ),
      color = if (isActive) ElectricCyan else Color.White,
      modifier = Modifier.align(Alignment.BottomEnd).padding(end = 4.dp, bottom = 2.dp),
    )
  }
}

@Composable
fun FreeFireFireHoldCircle(
  onPressChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  diameter: Dp = 74.dp,
  isFistMode: Boolean = false,
  isGlooPlaceMode: Boolean = false,
  isGrenadeThrowMode: Boolean = false,
  accentColor: Color = Color(0xFFFFB400),
  onDragDelta: (Float, Float) -> Unit = { _, _ -> },
  testTagName: String = "fire_button",
) {
  var pressed by remember { mutableStateOf(false) }
  var dragOffsetX by remember { mutableFloatStateOf(0f) }
  var dragOffsetY by remember { mutableFloatStateOf(0f) }
  val snapX = remember { Animatable(0f) }
  val snapY = remember { Animatable(0f) }
  var snapBackJob by remember { mutableStateOf<Job?>(null) }
  val scope = rememberCoroutineScope()
  val density = androidx.compose.ui.platform.LocalDensity.current
  val maxOffsetPx = remember(diameter, density) { with(density) { (diameter * 0.5f).toPx() } * FIRE_DRAG_MAX_RADIUS }
  val grenadeRed = Color(0xFFFF2A2A)
  val effectiveAccent =
    when {
      isGrenadeThrowMode -> grenadeRed
      isGlooPlaceMode -> ElectricCyan
      else -> accentColor
    }
  val buttonScale by
    animateFloatAsState(
      targetValue = if (pressed) 1.05f else 1.0f,
      animationSpec = tween(durationMillis = 90, easing = LinearOutSlowInEasing),
      label = "fire_button_scale",
    )

  val latestOnPressChange by rememberUpdatedState(onPressChange)
  val latestOnDragDelta by rememberUpdatedState(onDragDelta)
  val latestIsFist by rememberUpdatedState(isFistMode)
  val latestGlooMode by rememberUpdatedState(isGlooPlaceMode || isGrenadeThrowMode)
  val latestMaxOffsetPx by rememberUpdatedState(maxOffsetPx)

  fun animateButtonHome(fromX: Float, fromY: Float) {
    snapBackJob?.cancel()
    snapBackJob =
      scope.launch(start = CoroutineStart.UNDISPATCHED) {
        snapX.snapTo(fromX)
        snapY.snapTo(fromY)
        launch { snapX.animateTo(0f, tween(durationMillis = 90, easing = LinearOutSlowInEasing)) }
        launch { snapY.animateTo(0f, tween(durationMillis = 90, easing = LinearOutSlowInEasing)) }
      }
  }

  // Unmoving home anchor: owns pointer capture so translating the visual button never drifts hit coordinates
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .size(diameter)
        .then(if (testTagName.isNotEmpty()) Modifier.testTag(testTagName) else Modifier)
        .pointerInput(Unit) {
          var activePointerId: PointerId? = null
          var pressPos = Offset.Zero
          var lastPos = Offset.Zero
          try {
            awaitPointerEventScope {
              while (true) {
                val event = awaitPointerEvent()
                if (activePointerId == null) {
                  val down =
                    event.changes.firstOrNull { change ->
                      change.changedToDown() && !change.isConsumed
                    } ?: continue
                  activePointerId = down.id
                  pressPos = down.position
                  lastPos = down.position
                  snapBackJob?.cancel()
                  dragOffsetX = 0f
                  dragOffsetY = 0f
                  down.consume()
                  pressed = true
                  latestOnPressChange(true)
                } else {
                  val change = event.changes.firstOrNull { it.id == activePointerId }
                  if (change == null || !change.pressed) {
                    val releaseX = dragOffsetX
                    val releaseY = dragOffsetY
                    activePointerId = null
                    pressed = false
                    dragOffsetX = 0f
                    dragOffsetY = 0f
                    latestOnPressChange(false)
                    animateButtonHome(releaseX, releaseY)
                  } else {
                    val rawOffset = change.position - pressPos
                    val dist = rawOffset.getDistance()
                    val limit = latestMaxOffsetPx
                    val clamped =
                      if (dist > limit && dist > 0.001f) {
                        rawOffset * (limit / dist)
                      } else {
                        rawOffset
                      }
                    dragOffsetX = clamped.x
                    dragOffsetY = clamped.y

                    val delta = change.position - lastPos
                    if ((!latestIsFist || latestGlooMode) && delta != Offset.Zero) {
                      latestOnDragDelta(delta.x * FIRE_DRAG_SENS_MULT, delta.y * FIRE_DRAG_SENS_MULT)
                    }
                    lastPos = change.position
                    change.consume()
                  }
                }
              }
            }
          } finally {
            if (activePointerId != null || pressed) {
              val releaseX = dragOffsetX
              val releaseY = dragOffsetY
              activePointerId = null
              pressed = false
              dragOffsetX = 0f
              dragOffsetY = 0f
              latestOnPressChange(false)
              animateButtonHome(releaseX, releaseY)
            }
          }
        },
  ) {
    // 1. Faded ghost ring anchored at button's home position while held
    if (pressed) {
      Box(
        modifier =
          Modifier.size(diameter)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(width = 1.6.dp, color = Color.White.copy(alpha = 0.40f), shape = CircleShape),
      )
    }

    // 2. Real moving fire button translated via GPU layer (transform: translate3d equivalent)
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(diameter)
          .graphicsLayer {
            translationX = if (pressed) dragOffsetX else snapX.value
            translationY = if (pressed) dragOffsetY else snapY.value
            scaleX = buttonScale
            scaleY = buttonScale
          },
    ) {
      // Weapon accent glow halo while firing
      if (pressed) {
        Canvas(modifier = Modifier.requiredSize(diameter * 1.56f)) {
          drawCircle(
            brush =
              Brush.radialGradient(
                colors =
                  listOf(
                    effectiveAccent.copy(alpha = 0.52f),
                    effectiveAccent.copy(alpha = 0.18f),
                    Color.Transparent,
                  ),
              ),
          )
        }
      }

      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(diameter)
            .clip(CircleShape)
            .background(
              when {
                isGrenadeThrowMode && pressed -> grenadeRed.copy(alpha = 0.48f)
                isGrenadeThrowMode -> grenadeRed.copy(alpha = 0.28f)
                isGlooPlaceMode && pressed -> ElectricCyan.copy(alpha = 0.46f)
                isGlooPlaceMode -> ElectricCyan.copy(alpha = 0.24f)
                pressed -> effectiveAccent.copy(alpha = 0.34f)
                else -> Color(0xFF141820).copy(alpha = 0.58f)
              }
            )
            .border(
              width = if (pressed || isGlooPlaceMode || isGrenadeThrowMode) 2.2.dp else 1.4.dp,
              color =
                when {
                  isGrenadeThrowMode -> grenadeRed
                  isGlooPlaceMode -> ElectricCyan
                  pressed -> effectiveAccent
                  else -> Color.White.copy(alpha = 0.46f)
                },
              shape = CircleShape,
            ),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(diameter * 0.74f)
              .clip(CircleShape)
              .background(
                when {
                  isGrenadeThrowMode -> Color(0xFF3A1012).copy(alpha = 0.88f)
                  isGlooPlaceMode -> Color(0xFF102A36).copy(alpha = 0.84f)
                  else -> Color(0xFF1C212A).copy(alpha = 0.70f)
                }
              )
              .border(
                1.dp,
                if (isGlooPlaceMode || isGrenadeThrowMode || pressed) effectiveAccent.copy(alpha = 0.82f) else Color.White.copy(alpha = 0.25f),
                CircleShape,
              ),
        ) {
          when {
            isGrenadeThrowMode -> {
              FreeFireHudGlyphIcon(
                glyph = FreeFireHudGlyph.GRENADE_PINEAPPLE,
                tint = Color(0xFFFFE5E5),
                modifier = Modifier.size(diameter * 0.46f),
              )
            }
            isGlooPlaceMode -> {
              Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = "Place Gloo Wall",
                tint = ElectricCyan,
                modifier = Modifier.size(diameter * 0.44f),
              )
            }
            isFistMode -> {
              Icon(
                imageVector = Icons.Filled.SportsMma,
                contentDescription = "Punch",
                tint = Color.White,
                modifier = Modifier.size(diameter * 0.44f),
              )
            }
            else -> {
              FreeFireHudGlyphIcon(
                glyph = FreeFireHudGlyph.FIRE_BLAST,
                tint = Color.White,
                modifier = Modifier.size(diameter * 0.46f),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun OneHandedDrivingWheel(
  onSteerLeft: (Boolean) -> Unit,
  onSteerRight: (Boolean) -> Unit,
  onGasChange: (Boolean) -> Unit,
  onBrakeChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  size: Dp = 132.dp,
) {
  VirtualJoystick(
    onMove = { nx, ny ->
      onSteerLeft(nx < -0.22f)
      onSteerRight(nx > 0.22f)
      onGasChange(ny < -0.18f)
      onBrakeChange(ny > 0.25f)
    },
    modifier = modifier.testTag("one_handed_driving_wheel"),
    size = size,
    isDynamicWheel = false,
    runMode = "Tap",
  )
}

@Composable
fun DrivingControlsLeft(
  onSteerLeft: (Boolean) -> Unit,
  onSteerRight: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  compactScale: Float = 1f,
  hudConfig: HudLayoutConfig = HudLayoutConfig.DEFAULT,
  containerWidthPx: Float = 0f,
  containerHeightPx: Float = 0f,
) {
  val driveScale = compactScale * hudConfig.effectiveScale(HudElementId.DRIVING_PAD)
  Row(
    horizontalArrangement = Arrangement.spacedBy((12f * driveScale).dp),
    modifier = modifier.hudElementOffset(HudElementId.DRIVING_PAD, hudConfig, containerWidthPx, containerHeightPx),
  ) {
    HoldControlButton(
      label = "LEFT",
      icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
      accentColor = ElectricCyan,
      onPressChange = onSteerLeft,
      width = (74f * driveScale).dp,
      height = (72f * driveScale).dp,
      testTagName = "steer_left_button",
    )
    HoldControlButton(
      label = "RIGHT",
      icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
      accentColor = ElectricCyan,
      onPressChange = onSteerRight,
      width = (74f * driveScale).dp,
      height = (72f * driveScale).dp,
      testTagName = "steer_right_button",
    )
  }
}

@Composable
fun DrivingControlsRight(
  speedKmh: Int,
  isDrifting: Boolean,
  isBoat: Boolean,
  onGasChange: (Boolean) -> Unit,
  onBrakeChange: (Boolean) -> Unit,
  onDriftChange: (Boolean) -> Unit,
  onExitCarTap: () -> Unit,
  modifier: Modifier = Modifier,
  vehicleName: String? = null,
  gearLabel: String = "N",
  nitroNorm: Float = 1f,
  isBoosting: Boolean = false,
  vehicleHp: Int = 100,
  onBoostChange: (Boolean) -> Unit = {},
  onHornTap: () -> Unit = {},
  vehicleCameraMode: com.example.game.state.VehicleCameraMode = com.example.game.state.VehicleCameraMode.EXTERIOR,
  onCycleCameraModeTap: () -> Unit = {},
  compactScale: Float = 1f,
  hudConfig: HudLayoutConfig = HudLayoutConfig.DEFAULT,
  containerWidthPx: Float = 0f,
  containerHeightPx: Float = 0f,
) {
  val driveScale = compactScale * hudConfig.effectiveScale(HudElementId.DRIVING_PEDALS)
  val gap = (8f * driveScale).dp
  val dashWidth = (170f * compactScale).coerceAtLeast(136f).dp
  val clampedNitro = nitroNorm.coerceIn(0f, 1f)
  val clampedHp = vehicleHp.coerceIn(0, 100) / 100f
  Column(
    horizontalAlignment = Alignment.End,
    verticalArrangement = Arrangement.spacedBy(gap),
    modifier = modifier.hudElementOffset(HudElementId.DRIVING_PEDALS, hudConfig, containerWidthPx, containerHeightPx),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy((8f * compactScale).dp),
    ) {
      // PUBG Mobile style telemetry cluster: Gear + Digital Speed + Nitro Boost Gauge + Vehicle HP
      Column(
        modifier =
          Modifier.width(dashWidth)
            .clip(RoundedCornerShape(12.dp))
            .background(ViceSurface.copy(alpha = 0.88f))
            .border(
              width = if (isBoosting || isDrifting) 1.5.dp else 1.dp,
              color =
                when {
                  isBoosting -> GoldenHour
                  isDrifting -> NeonPink
                  else -> ElectricCyan.copy(alpha = 0.55f)
                },
              shape = RoundedCornerShape(12.dp),
            )
            .padding(horizontal = (10f * compactScale).dp, vertical = (6f * compactScale).dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Row(
          verticalAlignment = Alignment.Bottom,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.width(dashWidth),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            if (!isBoat) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.size((20f * compactScale).coerceAtLeast(16f).dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (gearLabel == "R") SunsetCoral.copy(alpha = 0.25f) else ElectricCyan.copy(alpha = 0.18f))
                    .border(1.dp, if (gearLabel == "R") SunsetCoral else ElectricCyan.copy(alpha = 0.6f), RoundedCornerShape(5.dp)),
              ) {
                Text(
                  text = gearLabel,
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = (10f * compactScale).coerceAtLeast(8.5f).sp,
                    fontWeight = FontWeight.ExtraBold,
                  ),
                  color = if (gearLabel == "R") SunsetCoral else ElectricCyan,
                )
              }
            }
            Text(
              text = "$speedKmh",
              style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = (22f * compactScale).coerceAtLeast(17f).sp,
                fontWeight = FontWeight.Black,
              ),
              color =
                when {
                  isBoosting -> GoldenHour
                  isDrifting -> NeonPink
                  else -> ElectricCyan
                },
            )
            Text(
              text =
                when {
                  isBoosting -> "NITRO"
                  isDrifting && !isBoat -> "DRIFT"
                  isBoat -> "KNOTS"
                  else -> "KM/H"
                },
              style = MaterialTheme.typography.labelSmall.copy(fontSize = (9.5f * compactScale).coerceAtLeast(8f).sp),
              color = if (isBoosting) GoldenHour else TextPrimary.copy(alpha = 0.85f),
              modifier = Modifier.padding(bottom = 2.dp),
            )
          }
        }
        if (!isBoat) {
          if (!vehicleName.isNullOrBlank()) {
            Text(
              text = vehicleName.uppercase(),
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = (8.5f * compactScale).coerceAtLeast(7.5f).sp,
                fontWeight = FontWeight.Bold,
              ),
              color = TextPrimary.copy(alpha = 0.72f),
              maxLines = 1,
            )
          }
          // Nitro Fuel Bar
          Box(
            modifier =
              Modifier.width(dashWidth)
                .height((4.5f * compactScale).coerceAtLeast(3.5f).dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.14f)),
          ) {
            Box(
              modifier =
                Modifier.width(dashWidth * clampedNitro)
                  .height((4.5f * compactScale).coerceAtLeast(3.5f).dp)
                  .clip(RoundedCornerShape(3.dp))
                  .background(
                    Brush.horizontalGradient(
                      colors = if (isBoosting) listOf(GoldenHour, SunsetCoral) else listOf(ElectricCyan, PalmMint),
                    ),
                  ),
            )
          }
          // Vehicle Durability Bar
          Box(
            modifier =
              Modifier.width(dashWidth)
                .height((3.5f * compactScale).coerceAtLeast(3f).dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.12f)),
          ) {
            Box(
              modifier =
                Modifier.width(dashWidth * clampedHp)
                  .height((3.5f * compactScale).coerceAtLeast(3f).dp)
                  .clip(RoundedCornerShape(3.dp))
                  .background(if (clampedHp > 0.35f) Color.White.copy(alpha = 0.88f) else SunsetCoral),
            )
          }
        }
      }

      if (!isBoat) {
        TapControlButton(
          label = vehicleCameraMode.shortTag,
          icon = Icons.Filled.CameraAlt,
          accentColor =
            if (vehicleCameraMode == com.example.game.state.VehicleCameraMode.EXTERIOR) ElectricCyan
            else GoldenHour,
          onClick = onCycleCameraModeTap,
          width = (56f * driveScale).coerceAtLeast(48f).dp,
          height = (52f * driveScale).coerceAtLeast(48f).dp,
          testTagName = "vehicle_camera_toggle_button",
        )
        TapControlButton(
          label = "HORN",
          icon = Icons.Filled.NotificationsActive,
          accentColor = GoldenHour,
          onClick = onHornTap,
          width = (54f * driveScale).coerceAtLeast(48f).dp,
          height = (52f * driveScale).coerceAtLeast(48f).dp,
          testTagName = "horn_button",
        )
      }

      TapControlButton(
        label = "EXIT",
        icon = Icons.AutoMirrored.Filled.ExitToApp,
        accentColor = SunsetCoral,
        onClick = onExitCarTap,
        width = (62f * driveScale).coerceAtLeast(48f).dp,
        height = (52f * driveScale).coerceAtLeast(48f).dp,
        testTagName = "exit_car_button",
      )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.Bottom) {
      if (!isBoat) {
        HoldControlButton(
          label = "BOOST",
          icon = Icons.Filled.Whatshot,
          accentColor = if (clampedNitro > 0.08f) GoldenHour else Color.Gray,
          onPressChange = onBoostChange,
          width = (58f * driveScale).coerceAtLeast(48f).dp,
          height = (60f * driveScale).coerceAtLeast(48f).dp,
          testTagName = "boost_button",
        )
      }
      HoldControlButton(
        label = if (isBoat) "TURN+" else "DRIFT",
        icon = Icons.Filled.Speed,
        accentColor = GoldenHour,
        onPressChange = onDriftChange,
        width = (60f * driveScale).coerceAtLeast(48f).dp,
        height = (62f * driveScale).coerceAtLeast(48f).dp,
        testTagName = "drift_button",
      )
      HoldControlButton(
        label = "REV",
        icon = Icons.Filled.ArrowUpward,
        accentColor = SunsetCoral,
        onPressChange = onBrakeChange,
        width = (60f * driveScale).coerceAtLeast(48f).dp,
        height = (70f * driveScale).coerceAtLeast(52f).dp,
        testTagName = "brake_button",
      )
      HoldControlButton(
        label = if (isBoat) "THROTTLE" else "GAS",
        icon = Icons.Filled.ArrowUpward,
        accentColor = if (isBoat) PalmMint else NeonPink,
        onPressChange = onGasChange,
        width = (76f * driveScale).coerceAtLeast(56f).dp,
        height = (90f * driveScale).coerceAtLeast(62f).dp,
        testTagName = "gas_button",
      )
    }
  }
}

@Composable
fun AirborneDropActionPad(
  dropPhase: DropPhase,
  planeCountdownSec: Int,
  altitudeMeters: Int,
  isSkydiveDiving: Boolean = false,
  onJumpFromPlaneTap: () -> Unit,
  onToggleDiveTap: () -> Unit = {},
  onDeployChuteTap: () -> Unit,
  modifier: Modifier = Modifier,
  compactScale: Float = 1f,
  hudConfig: HudLayoutConfig = HudLayoutConfig.DEFAULT,
  containerWidthPx: Float = 0f,
  containerHeightPx: Float = 0f,
) {
  val dropScale = compactScale * hudConfig.effectiveScale(HudElementId.JUMP)
  Column(
    horizontalAlignment = Alignment.End,
    verticalArrangement = Arrangement.spacedBy((8f * dropScale).dp),
    modifier = modifier.hudElementOffset(HudElementId.JUMP, hudConfig, containerWidthPx, containerHeightPx),
  ) {
    Box(
      modifier =
        Modifier.clip(RoundedCornerShape(10.dp))
          .background(ViceSurface.copy(alpha = 0.86f))
          .border(
            1.dp,
            if (dropPhase == DropPhase.FREEFALL && isSkydiveDiving) SunsetCoral.copy(alpha = 0.90f)
            else ElectricCyan.copy(alpha = 0.65f),
            RoundedCornerShape(10.dp),
          )
          .padding(horizontal = (10f * dropScale).dp, vertical = (5f * dropScale).dp)
    ) {
      val statusText =
        when (dropPhase) {
          DropPhase.AIRPLANE -> "AUTO-EJECT IN ${planeCountdownSec}s"
          DropPhase.FREEFALL ->
            if (isSkydiveDiving) "HEAD DIVE · ALT ${altitudeMeters}m"
            else "AIR GLIDE · ALT ${altitudeMeters}m"
          DropPhase.PARACHUTE -> "CHUTE OPEN · ALT ${altitudeMeters}m"
          DropPhase.GROUND -> "GROUNDED"
        }
      Text(
        text = statusText,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = (10f * dropScale).coerceAtLeast(8.5f).sp),
        color =
          when {
            dropPhase == DropPhase.AIRPLANE -> GoldenHour
            dropPhase == DropPhase.FREEFALL && isSkydiveDiving -> SunsetCoral
            else -> PalmMint
          },
      )
    }

    when (dropPhase) {
      DropPhase.AIRPLANE -> {
        TapControlButton(
          label = "JUMP NOW",
          icon = Icons.Filled.FlightTakeoff,
          accentColor = NeonPink,
          onClick = onJumpFromPlaneTap,
          width = (112f * dropScale).dp,
          height = (76f * dropScale).dp,
          testTagName = "plane_jump_button",
        )
      }
      DropPhase.FREEFALL -> {
        Row(
          horizontalArrangement = Arrangement.spacedBy((10f * dropScale).dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TapControlButton(
            label = if (isSkydiveDiving) "DIVING" else "DIVE",
            icon = Icons.Filled.KeyboardDoubleArrowDown,
            accentColor = if (isSkydiveDiving) NeonPink else SunsetCoral,
            onClick = onToggleDiveTap,
            width = (86f * dropScale).coerceAtLeast(56f).dp,
            height = (76f * dropScale).coerceAtLeast(56f).dp,
            isActive = isSkydiveDiving,
            testTagName = "skydive_dive_button",
          )
          TapControlButton(
            label = "PARACHUTE",
            icon = Icons.Filled.Paragliding,
            accentColor = ElectricCyan,
            onClick = onDeployChuteTap,
            width = (108f * dropScale).coerceAtLeast(64f).dp,
            height = (76f * dropScale).coerceAtLeast(56f).dp,
            testTagName = "deploy_chute_button",
          )
        }
      }
      DropPhase.PARACHUTE -> {
        Box(
          modifier =
            Modifier.clip(RoundedCornerShape(12.dp))
              .background(PalmMint.copy(alpha = 0.22f))
              .border(1.2.dp, PalmMint, RoundedCornerShape(12.dp))
              .padding(horizontal = (12f * compactScale).dp, vertical = (10f * compactScale).dp)
              .testTag("parachute_glide_badge")
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Paragliding, contentDescription = "Parachute Glide", tint = PalmMint, modifier = Modifier.size((20f * compactScale).dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text("STEER LANDING", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp), color = TextPrimary)
          }
        }
      }
      DropPhase.GROUND -> Unit
    }
  }
}

@Composable
fun TapControlButton(
  label: String,
  icon: ImageVector,
  accentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  width: Dp = 68.dp,
  height: Dp = 68.dp,
  isActive: Boolean = false,
  testTagName: String = "",
) {
  var pressed by remember { mutableStateOf(false) }
  val isCompact = height < 52.dp || width < 52.dp
  val lit = pressed || isActive

  Box(
    modifier =
      modifier
        .size(width = width, height = height)
        .clip(RoundedCornerShape(if (isCompact) 12.dp else 18.dp))
        .background(
          if (lit) accentColor.copy(alpha = 0.42f) else ViceSurface.copy(alpha = 0.80f)
        )
        .border(
          width = if (isActive) 1.8.dp else 1.2.dp,
          color = accentColor.copy(alpha = if (lit) 1f else 0.65f),
          shape = RoundedCornerShape(if (isCompact) 12.dp else 18.dp),
        )
        .then(if (testTagName.isNotEmpty()) Modifier.testTag(testTagName) else Modifier)
        .pointerInput(onClick) {
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            down.consume()
            pressed = true
            var fired = false
            while (true) {
              val event = awaitPointerEvent()
              val change = event.changes.firstOrNull { it.id == down.id }
              if (change == null || !change.pressed) {
                fired = true
                break
              }
              change.consume()
            }
            pressed = false
            if (fired) onClick()
          }
        },
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      val iconDp = (minOf(width.value, height.value) * 0.34f).coerceIn(10f, 34f).dp
      val labelSp = (minOf(width.value, height.value) * 0.175f).coerceIn(6.8f, 14f).sp
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (lit) Color.White else accentColor,
        modifier = Modifier.size(iconDp),
      )
      Spacer(modifier = Modifier.height(if (isCompact) 1.dp else 2.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = labelSp),
        color = TextPrimary,
        maxLines = 1,
      )
    }
  }
}

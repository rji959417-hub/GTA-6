package com.example.ui.hud

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.state.WeaponType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val NeonYellowCore = Color(0xFFFFE15A)
private val NeonYellowGlow = Color(0xFFFFB300)
private val HudObsidianTop = Color(0xEC161A22)
private val HudObsidianBottom = Color(0xF2101319)
private val HudBorderMuted = Color(0xFF566070)
private val HudBadgeSilver = Color(0xFFD5DCE4)
private val HudBadgeDarkText = Color(0xFF101318)
private val AmmoTrackDark = Color(0xFF39404B)
private val AmmoCoralLow = Color(0xFFFF5263)

@Composable
fun NeonWeaponSwitchHud(
  primaryWeapon: WeaponType?,
  primaryAmmo: Int,
  primaryMaxAmmo: Int,
  secondaryWeapon: WeaponType?,
  secondaryAmmo: Int,
  secondaryMaxAmmo: Int,
  reserveAmmo: Int,
  activeSlotIndex: Int,
  isReloading: Boolean,
  reloadProgress: Float,
  onSelectPrimary: () -> Unit,
  onSelectSecondary: () -> Unit,
  onSelectFist: () -> Unit,
  onQuickSwap: () -> Unit,
  modifier: Modifier = Modifier,
  uiScale: Float = 1f,
) {
  val s = uiScale.coerceIn(0.72f, 1.38f)
  val gunSlotW = (96f * s).dp
  val fistSlotW = (68f * s).dp
  val barHeight = (50f * s).dp
  val dividerW = (2f * s).dp
  val totalW = gunSlotW * 2 + fistSlotW + dividerW * 2 + (8f * s).dp
  val chamferDp = (10f * s).dp
  val swapCircleVisD = (34f * s).dp
  val swapWingW = (174f * s).dp
  val swapWingH = (12f * s).dp

  val outerShellShape =
    remember(chamferDp) {
      GenericShape { size, _ ->
        val c = (chamferDp.value * (size.height / 50f)).coerceIn(6f, size.height * 0.35f)
        moveTo(c, 0f)
        lineTo(size.width - c, 0f)
        lineTo(size.width, c)
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        lineTo(0f, c)
        close()
      }
    }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier = modifier.width(totalW).height(barHeight + swapCircleVisD * 0.56f),
  ) {
    // Bottom trapezoidal dark wing + neon yellow streak behind swap button
    Box(
      contentAlignment = Alignment.TopCenter,
      modifier = Modifier.align(Alignment.TopCenter).offset(y = barHeight - 1.dp),
    ) {
      Canvas(modifier = Modifier.width(swapWingW).height(swapWingH)) {
        val w = size.width
        val h = size.height
        val wingPath =
          Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w - h * 1.15f, h)
            lineTo(h * 1.15f, h)
            close()
          }
        drawPath(wingPath, color = Color(0xEC0F131A))

        // Glowing neon yellow streaks extending outward from center
        val streakBrush =
          Brush.horizontalGradient(
            colors =
              listOf(
                Color.Transparent,
                NeonYellowGlow.copy(alpha = 0.85f),
                NeonYellowCore,
                NeonYellowGlow.copy(alpha = 0.85f),
                Color.Transparent,
              ),
          )
        drawRect(
          brush = streakBrush,
          topLeft = Offset(w * 0.08f, h * 0.36f),
          size = Size(w * 0.84f, h * 0.24f),
        )
      }
    }

    // Main 3-slot dark chamfered bar
    Box(
      modifier =
        Modifier.align(Alignment.TopCenter)
          .fillMaxWidth()
          .height(barHeight)
          .clip(outerShellShape)
          .background(Brush.verticalGradient(listOf(HudObsidianTop, HudObsidianBottom)))
          .padding(horizontal = (3f * s).dp, vertical = (3f * s).dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dividerW),
        modifier = Modifier.fillMaxSize(),
      ) {
        // Slot 1: Primary Gun
        FirearmWeaponSlotCard(
          slotNumber = 1,
          weapon = primaryWeapon,
          magAmmo = primaryAmmo,
          maxAmmo = primaryMaxAmmo,
          reserveAmmo = reserveAmmo,
          isSelected = activeSlotIndex == 0 && primaryWeapon != null,
          isReloading = isReloading && activeSlotIndex == 0,
          reloadProgress = reloadProgress,
          chamferTopLeft = true,
          scale = s,
          onClick = onSelectPrimary,
          modifier = Modifier.width(gunSlotW).fillMaxHeight().testTag("weapon_slot_primary"),
        )

        // Slot 2: Secondary Gun
        FirearmWeaponSlotCard(
          slotNumber = 2,
          weapon = secondaryWeapon,
          magAmmo = secondaryAmmo,
          maxAmmo = secondaryMaxAmmo,
          reserveAmmo = reserveAmmo,
          isSelected = activeSlotIndex == 1 && secondaryWeapon != null,
          isReloading = isReloading && activeSlotIndex == 1,
          reloadProgress = reloadProgress,
          chamferTopLeft = false,
          scale = s,
          onClick = onSelectSecondary,
          modifier = Modifier.width(gunSlotW).fillMaxHeight().testTag("weapon_slot_secondary"),
        )

        // Slot 3: Fist
        FistWeaponSlotCard(
          isSelected = activeSlotIndex == 2,
          scale = s,
          onClick = onSelectFist,
          modifier = Modifier.width(fistSlotW).fillMaxHeight().testTag("weapon_slot_fist"),
        )
      }
    }

    // Bottom-center circular quick-swap button (minimum 48dp accessible hit target)
    val swapInteraction = remember { MutableInteractionSource() }
    val swapHovered by swapInteraction.collectIsHoveredAsState()
    val swapPressed by swapInteraction.collectIsPressedAsState()
    val swapScaleAnim by
      animateFloatAsState(
        targetValue = if (swapPressed) 0.90f else if (swapHovered) 1.07f else 1f,
        animationSpec = tween(110),
        label = "swap_btn_scale",
      )

    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.align(Alignment.TopCenter)
          .offset(y = barHeight - swapCircleVisD * 0.44f - (48.dp - swapCircleVisD).coerceAtLeast(0.dp) * 0.5f)
          .size(maxOf(48.dp, swapCircleVisD))
          .clip(CircleShape)
          .hoverable(interactionSource = swapInteraction)
          .clickable(
            interactionSource = swapInteraction,
            indication = null,
            role = Role.Button,
            onClick = onQuickSwap,
          )
          .semantics { contentDescription = "Switch Primary and Secondary Gun" }
          .testTag("weapon_switch_swap_button"),
    ) {
      Canvas(modifier = Modifier.size(swapCircleVisD * swapScaleAnim)) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val r = size.minDimension * 0.46f

        // Outer neon yellow halo
        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(NeonYellowGlow.copy(alpha = if (swapHovered || swapPressed) 0.65f else 0.42f), Color.Transparent),
              center = Offset(cx, cy),
              radius = r * 1.18f,
            ),
          radius = r * 1.18f,
          center = Offset(cx, cy),
        )
        // Dark metallic core
        drawCircle(
          color = Color(0xFF141820),
          radius = r * 0.90f,
          center = Offset(cx, cy),
        )
        // Crisp glowing yellow ring
        drawCircle(
          color = NeonYellowGlow.copy(alpha = 0.72f),
          radius = r * 0.90f,
          center = Offset(cx, cy),
          style = Stroke(width = size.minDimension * 0.11f),
        )
        drawCircle(
          color = NeonYellowCore,
          radius = r * 0.90f,
          center = Offset(cx, cy),
          style = Stroke(width = size.minDimension * 0.055f),
        )

        // Crisp white dual curved swap arrows (matching reference icon)
        drawCurvedSwapArrows(tint = Color.White)
      }
    }
  }
}

@Composable
private fun FirearmWeaponSlotCard(
  slotNumber: Int,
  weapon: WeaponType?,
  magAmmo: Int,
  maxAmmo: Int,
  reserveAmmo: Int,
  isSelected: Boolean,
  isReloading: Boolean,
  reloadProgress: Float,
  chamferTopLeft: Boolean,
  scale: Float,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interaction = remember { MutableInteractionSource() }
  val hovered by interaction.collectIsHoveredAsState()
  val pressed by interaction.collectIsPressedAsState()
  val glowAlpha by
    animateFloatAsState(
      targetValue = if (isSelected) 1f else if (pressed || hovered) 0.48f else 0f,
      animationSpec = tween(140),
      label = "slot_glow_$slotNumber",
    )

  val chamferPxBase = 12f * scale
  val slotShape =
    remember(chamferTopLeft, chamferPxBase) {
      GenericShape { size, _ ->
        val c = if (chamferTopLeft) (size.height * 0.28f).coerceAtLeast(8f) else 0f
        moveTo(c, 0f)
        lineTo(size.width, 0f)
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        lineTo(0f, c)
        close()
      }
    }

  val ammoRatio =
    when {
      weapon == null || maxAmmo <= 0 -> 0f
      isReloading -> reloadProgress.coerceIn(0.05f, 1f)
      else -> (magAmmo.toFloat() / maxAmmo.toFloat()).coerceIn(0f, 1f)
    }
  val lowAmmo = weapon != null && !isReloading && maxAmmo > 0 && ammoRatio <= 0.25f

  Box(
    modifier =
      modifier
        .clip(slotShape)
        .hoverable(interactionSource = interaction)
        .clickable(
          interactionSource = interaction,
          indication = null,
          role = Role.Button,
          onClick = onClick,
        )
        .semantics {
          contentDescription =
            if (weapon != null) "Slot $slotNumber ${weapon.displayName} $magAmmo/$reserveAmmo"
            else "Slot $slotNumber Empty Weapon Slot"
        },
  ) {
    // Background + chamfer-aware glowing neon border
    Canvas(modifier = Modifier.fillMaxSize()) {
      val c = if (chamferTopLeft) (size.height * 0.28f).coerceAtLeast(8f) else 0f
      val borderPath =
        Path().apply {
          moveTo(c, 0f)
          lineTo(size.width, 0f)
          lineTo(size.width, size.height)
          lineTo(0f, size.height)
          lineTo(0f, c)
          close()
        }

      // Subtle card gradient
      drawPath(
        path = borderPath,
        brush =
          Brush.verticalGradient(
            colors =
              if (isSelected) {
                listOf(Color(0xFF282417), Color(0xFF15181F))
              } else {
                listOf(Color(0xFF1D222B), Color(0xFF13171E))
              },
          ),
      )

      if (isSelected) {
        // Warm yellow top-left corner aura
        drawRect(
          brush =
            Brush.radialGradient(
              colors = listOf(NeonYellowGlow.copy(alpha = 0.26f), Color.Transparent),
              center = Offset(size.width * 0.22f, size.height * 0.35f),
              radius = size.width * 0.85f,
            ),
        )
      }

      if (glowAlpha > 0.02f) {
        drawPath(
          path = borderPath,
          color = NeonYellowGlow.copy(alpha = 0.65f * glowAlpha),
          style = Stroke(width = 4.4f * scale, join = StrokeJoin.Round),
        )
        drawPath(
          path = borderPath,
          color = NeonYellowCore.copy(alpha = 0.96f * glowAlpha),
          style = Stroke(width = 2.0f * scale, join = StrokeJoin.Round),
        )
      } else {
        drawPath(
          path = borderPath,
          color = HudBorderMuted.copy(alpha = 0.72f),
          style = Stroke(width = 1.4f * scale, join = StrokeJoin.Round),
        )
      }
    }

    // Content: Ammo counter, Index badge, White gun silhouette, Bottom ammo bar
    Column(
      verticalArrangement = Arrangement.SpaceBetween,
      modifier =
        Modifier.fillMaxSize()
          .padding(
            start = (if (chamferTopLeft) 8f else 6f).mulScale(scale),
            end = (5f * scale).dp,
            top = (3f * scale).dp,
            bottom = (4f * scale).dp,
          ),
    ) {
      // Top row: Ammo Ratio (left) + [1]/[2] Badge (right)
      Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        if (weapon != null) {
          val magColor =
            when {
              isReloading -> NeonYellowCore
              lowAmmo -> AmmoCoralLow
              else -> Color.White
            }
          Text(
            text =
              buildAnnotatedString {
                withStyle(
                  SpanStyle(
                    fontSize = (11.5f * scale).coerceIn(8.5f, 16f).sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = magColor,
                  ),
                ) {
                  append(if (isReloading) "RLD" else "$magAmmo")
                }
                withStyle(
                  SpanStyle(
                    fontSize = (8.5f * scale).coerceIn(6.5f, 12f).sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFB7C0CE),
                  ),
                ) {
                  append("/$reserveAmmo")
                }
              },
            maxLines = 1,
          )
        } else {
          Text(
            text = if (slotNumber == 1) "PRIMARY" else "SECOND",
            fontSize = (7.5f * scale).coerceIn(6f, 11f).sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF8A95A5),
            maxLines = 1,
          )
        }

        // Slot number badge [1] or [2]
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size((13f * scale).coerceIn(10f, 18f).dp)
              .clip(RoundedCornerShape((2.5f * scale).dp))
              .background(if (isSelected) NeonYellowGlow else HudBadgeSilver),
        ) {
          Text(
            text = "$slotNumber",
            fontSize = (8.5f * scale).coerceIn(6.5f, 12f).sp,
            fontWeight = FontWeight.ExtraBold,
            color = HudBadgeDarkText,
            lineHeight = (9f * scale).sp,
          )
        }
      }

      // Middle: Real 3D GLB weapon preview matching the map model
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = (2f * scale).dp),
      ) {
        val displayType = weapon ?: if (slotNumber == 1) WeaponType.AK47 else WeaponType.MP5
        val previewAlpha = if (weapon != null) 0.98f else 0.30f
        RealWeaponGlbImage(
          assetPath = displayType.modelAssetPath,
          contentDescription = displayType.displayName,
          alpha = previewAlpha,
          modifier = Modifier.fillMaxSize(),
        )
      }

      // Bottom: Horizontal Ammo Bar
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height((4.5f * scale).coerceIn(3f, 7f).dp)
            .clip(RoundedCornerShape((1.5f * scale).dp))
            .background(AmmoTrackDark),
      ) {
        if (weapon != null && ammoRatio > 0f) {
          val barColor =
            when {
              isReloading -> NeonYellowCore
              lowAmmo -> AmmoCoralLow
              else -> Color.White
            }
          Box(
            modifier =
              Modifier.fillMaxWidth(ammoRatio)
                .fillMaxHeight()
                .background(barColor),
          )
        }
      }
    }
  }
}

@Composable
private fun FistWeaponSlotCard(
  isSelected: Boolean,
  scale: Float,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interaction = remember { MutableInteractionSource() }
  val hovered by interaction.collectIsHoveredAsState()
  val pressed by interaction.collectIsPressedAsState()
  val glowAlpha by
    animateFloatAsState(
      targetValue = if (isSelected) 1f else if (pressed || hovered) 0.48f else 0f,
      animationSpec = tween(140),
      label = "slot_glow_fist",
    )

  val fistShape =
    remember(scale) {
      GenericShape { size, _ ->
        val c = (size.height * 0.28f).coerceAtLeast(8f)
        moveTo(0f, 0f)
        lineTo(size.width - c, 0f)
        lineTo(size.width, c)
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
      }
    }

  Box(
    modifier =
      modifier
        .clip(fistShape)
        .hoverable(interactionSource = interaction)
        .clickable(
          interactionSource = interaction,
          indication = null,
          role = Role.Button,
          onClick = onClick,
        )
        .semantics { contentDescription = "Fist Slot Unarmed Infinite" },
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val c = (size.height * 0.28f).coerceAtLeast(8f)
      val borderPath =
        Path().apply {
          moveTo(0f, 0f)
          lineTo(size.width - c, 0f)
          lineTo(size.width, c)
          lineTo(size.width, size.height)
          lineTo(0f, size.height)
          close()
        }

      drawPath(
        path = borderPath,
        brush =
          Brush.verticalGradient(
            colors =
              if (isSelected) {
                listOf(Color(0xFF282417), Color(0xFF15181F))
              } else {
                listOf(Color(0xFF1D222B), Color(0xFF13171E))
              },
          ),
      )

      if (isSelected) {
        drawRect(
          brush =
            Brush.radialGradient(
              colors = listOf(NeonYellowGlow.copy(alpha = 0.26f), Color.Transparent),
              center = Offset(size.width * 0.52f, size.height * 0.45f),
              radius = size.width * 0.85f,
            ),
        )
      }

      if (glowAlpha > 0.02f) {
        drawPath(
          path = borderPath,
          color = NeonYellowGlow.copy(alpha = 0.65f * glowAlpha),
          style = Stroke(width = 4.4f * scale, join = StrokeJoin.Round),
        )
        drawPath(
          path = borderPath,
          color = NeonYellowCore.copy(alpha = 0.96f * glowAlpha),
          style = Stroke(width = 2.0f * scale, join = StrokeJoin.Round),
        )
      } else {
        drawPath(
          path = borderPath,
          color = HudBorderMuted.copy(alpha = 0.72f),
          style = Stroke(width = 1.4f * scale, join = StrokeJoin.Round),
        )
      }
    }

    Box(
      modifier =
        Modifier.fillMaxSize()
          .padding(start = (5f * scale).dp, end = (6f * scale).dp, top = (4f * scale).dp, bottom = (3f * scale).dp),
    ) {
      // Bold white Fist icon centered-right
      Canvas(
        modifier =
          Modifier.align(Alignment.CenterEnd)
            .size((34f * scale).dp)
            .offset(x = -(2f * scale).dp, y = -(2f * scale).dp),
      ) {
        drawClenchedFistIcon(Color.White)
      }

      // Infinity symbol at bottom-left
      Text(
        text = "∞",
        fontSize = (13.5f * scale).coerceIn(10f, 18f).sp,
        fontWeight = FontWeight.ExtraBold,
        color = Color.White,
        modifier = Modifier.align(Alignment.BottomStart),
      )
    }
  }
}

private fun Float.mulScale(scale: Float): Dp = (this * scale).dp

internal fun DrawScope.drawWhiteWeaponSilhouette(weapon: WeaponType, tint: Color) {
  val w = size.width
  val h = size.height
  if (w <= 4f || h <= 4f) return
  val cy = h * 0.45f

  when {
    weapon == WeaponType.CLASSIC_GUN -> {
      // Balanced tactical carbine/sidearm profile for gun.glb
      val grip =
        Path().apply {
          moveTo(w * 0.28f, cy + h * 0.03f)
          lineTo(w * 0.42f, cy + h * 0.03f)
          lineTo(w * 0.37f, cy + h * 0.42f)
          lineTo(w * 0.22f, cy + h * 0.38f)
          close()
        }
      drawPath(grip, color = tint)
      drawRoundRect(
        color = tint,
        topLeft = Offset(w * 0.22f, cy - h * 0.22f),
        size = Size(w * 0.56f, h * 0.24f),
        cornerRadius = CornerRadius(3f, 3f),
      )
      drawRect(color = tint, topLeft = Offset(w * 0.76f, cy - h * 0.14f), size = Size(w * 0.16f, h * 0.09f))
      drawRect(color = tint, topLeft = Offset(w * 0.48f, cy + h * 0.02f), size = Size(w * 0.10f, h * 0.22f))
    }
    weapon == WeaponType.TOMMY_GUN || weapon == WeaponType.TACTICAL_TOMMY -> {
      // Iconic drum-magazine Tommy / Tactical Tommy silhouette
      val stock =
        Path().apply {
          moveTo(w * 0.06f, cy - h * 0.08f)
          lineTo(w * 0.26f, cy - h * 0.10f)
          lineTo(w * 0.26f, cy + h * 0.08f)
          lineTo(w * 0.08f, cy + h * 0.28f)
          close()
        }
      drawPath(stock, color = tint)
      drawRoundRect(
        color = tint,
        topLeft = Offset(w * 0.25f, cy - h * 0.16f),
        size = Size(w * 0.46f, h * 0.20f),
        cornerRadius = CornerRadius(3f, 3f),
      )
      drawRect(color = tint, topLeft = Offset(w * 0.70f, cy - h * 0.10f), size = Size(w * 0.22f, h * 0.08f))
      if (weapon == WeaponType.TACTICAL_TOMMY) {
        drawRect(color = tint, topLeft = Offset(w * 0.34f, cy - h * 0.26f), size = Size(w * 0.18f, h * 0.10f))
      }
      val grip =
        Path().apply {
          moveTo(w * 0.28f, cy + h * 0.04f)
          lineTo(w * 0.35f, cy + h * 0.04f)
          lineTo(w * 0.31f, cy + h * 0.36f)
          lineTo(w * 0.24f, cy + h * 0.34f)
          close()
        }
      drawPath(grip, color = tint)
      // Drum magazine
      drawCircle(color = tint, radius = h * 0.22f, center = Offset(w * 0.50f, cy + h * 0.20f))
      // Front vertical grip
      drawRect(color = tint, topLeft = Offset(w * 0.66f, cy + h * 0.04f), size = Size(w * 0.06f, h * 0.24f))
    }
    weapon == WeaponType.PP19_BIZON -> {
      // Compact SMG with signature cylindrical helical under-barrel magazine
      drawLine(
        color = tint,
        start = Offset(w * 0.10f, cy + h * 0.02f),
        end = Offset(w * 0.28f, cy - h * 0.08f),
        strokeWidth = h * 0.10f,
        cap = StrokeCap.Round,
      )
      drawRoundRect(
        color = tint,
        topLeft = Offset(w * 0.26f, cy - h * 0.18f),
        size = Size(w * 0.44f, h * 0.21f),
        cornerRadius = CornerRadius(3f, 3f),
      )
      drawRect(color = tint, topLeft = Offset(w * 0.69f, cy - h * 0.11f), size = Size(w * 0.20f, h * 0.09f))
      // Helical tube mag under handguard
      drawRoundRect(
        color = tint,
        topLeft = Offset(w * 0.42f, cy + h * 0.04f),
        size = Size(w * 0.34f, h * 0.16f),
        cornerRadius = CornerRadius(8f, 8f),
      )
      val grip =
        Path().apply {
          moveTo(w * 0.30f, cy + h * 0.03f)
          lineTo(w * 0.37f, cy + h * 0.03f)
          lineTo(w * 0.33f, cy + h * 0.36f)
          lineTo(w * 0.26f, cy + h * 0.34f)
          close()
        }
      drawPath(grip, color = tint)
    }
    weapon.isSmg -> {
      // Compact tactical SMG (MP5, MP 40, Submachine Gun)
      drawLine(
        color = tint,
        start = Offset(w * 0.12f, cy + h * 0.02f),
        end = Offset(w * 0.28f, cy - h * 0.06f),
        strokeWidth = h * 0.10f,
        cap = StrokeCap.Round,
      )
      drawRoundRect(
        color = tint,
        topLeft = Offset(w * 0.26f, cy - h * 0.20f),
        size = Size(w * 0.42f, h * 0.24f),
        cornerRadius = CornerRadius(4f, 4f),
      )
      drawRect(color = tint, topLeft = Offset(w * 0.67f, cy - h * 0.11f), size = Size(w * 0.21f, h * 0.10f))
      if (weapon == WeaponType.MP5) {
        drawRect(color = tint, topLeft = Offset(w * 0.36f, cy - h * 0.28f), size = Size(w * 0.10f, h * 0.09f))
      }
      val grip =
        Path().apply {
          moveTo(w * 0.32f, cy + h * 0.04f)
          lineTo(w * 0.40f, cy + h * 0.04f)
          lineTo(w * 0.36f, cy + h * 0.36f)
          lineTo(w * 0.27f, cy + h * 0.34f)
          close()
        }
      drawPath(grip, color = tint)
      val mag =
        Path().apply {
          moveTo(w * 0.48f, cy + h * 0.04f)
          lineTo(w * 0.56f, cy + h * 0.04f)
          lineTo(w * 0.60f, cy + h * 0.45f)
          lineTo(w * 0.52f, cy + h * 0.45f)
          close()
        }
      drawPath(mag, color = tint)
    }
    weapon.isHeavyMg -> {
      // Heavy LMG silhouette (RPK-16, M60) with large ammo box & bipod legs
      val stock =
        Path().apply {
          moveTo(w * 0.05f, cy - h * 0.10f)
          lineTo(w * 0.25f, cy - h * 0.10f)
          lineTo(w * 0.25f, cy + h * 0.08f)
          lineTo(w * 0.07f, cy + h * 0.26f)
          close()
        }
      drawPath(stock, color = tint)
      drawRoundRect(
        color = tint,
        topLeft = Offset(w * 0.24f, cy - h * 0.18f),
        size = Size(w * 0.48f, h * 0.25f),
        cornerRadius = CornerRadius(3f, 3f),
      )
      drawRect(color = tint, topLeft = Offset(w * 0.70f, cy - h * 0.10f), size = Size(w * 0.25f, h * 0.08f))
      drawRect(color = tint, topLeft = Offset(w * 0.90f, cy - h * 0.14f), size = Size(w * 0.05f, h * 0.15f))
      // Heavy box / drum mag
      drawRoundRect(
        color = tint,
        topLeft = Offset(w * 0.44f, cy + h * 0.06f),
        size = Size(w * 0.16f, h * 0.34f),
        cornerRadius = CornerRadius(4f, 4f),
      )
      // Bipod under barrel
      drawLine(
        color = tint,
        start = Offset(w * 0.78f, cy - h * 0.02f),
        end = Offset(w * 0.88f, cy + h * 0.34f),
        strokeWidth = h * 0.07f,
        cap = StrokeCap.Round,
      )
      val grip =
        Path().apply {
          moveTo(w * 0.29f, cy + h * 0.07f)
          lineTo(w * 0.36f, cy + h * 0.07f)
          lineTo(w * 0.32f, cy + h * 0.36f)
          lineTo(w * 0.25f, cy + h * 0.34f)
          close()
        }
      drawPath(grip, color = tint)
    }
    weapon == WeaponType.HK_G3 -> {
      // Battle rifle HK G3 with straight magazine & slim optic rail
      val stock =
        Path().apply {
          moveTo(w * 0.06f, cy - h * 0.09f)
          lineTo(w * 0.28f, cy - h * 0.10f)
          lineTo(w * 0.28f, cy + h * 0.08f)
          lineTo(w * 0.08f, cy + h * 0.24f)
          close()
        }
      drawPath(stock, color = tint)
      drawRoundRect(
        color = tint,
        topLeft = Offset(w * 0.26f, cy - h * 0.15f),
        size = Size(w * 0.44f, h * 0.22f),
        cornerRadius = CornerRadius(3f, 3f),
      )
      drawRect(color = tint, topLeft = Offset(w * 0.69f, cy - h * 0.08f), size = Size(w * 0.25f, h * 0.08f))
      drawRoundRect(
        color = tint,
        topLeft = Offset(w * 0.33f, cy - h * 0.30f),
        size = Size(w * 0.24f, h * 0.11f),
        cornerRadius = CornerRadius(3f, 3f),
      )
      val grip =
        Path().apply {
          moveTo(w * 0.30f, cy + h * 0.07f)
          lineTo(w * 0.36f, cy + h * 0.07f)
          lineTo(w * 0.32f, cy + h * 0.35f)
          lineTo(w * 0.25f, cy + h * 0.33f)
          close()
        }
      drawPath(grip, color = tint)
      drawRect(color = tint, topLeft = Offset(w * 0.46f, cy + h * 0.07f), size = Size(w * 0.10f, h * 0.30f))
    }
    else -> {
      // Classic AK-47 assault rifle silhouette (AK47 / FISTS fallback)
      val stock =
        Path().apply {
          moveTo(w * 0.06f, cy - h * 0.10f)
          lineTo(w * 0.26f, cy - h * 0.09f)
          lineTo(w * 0.26f, cy + h * 0.08f)
          lineTo(w * 0.08f, cy + h * 0.24f)
          close()
        }
      drawPath(stock, color = tint)
      drawRoundRect(
        color = tint,
        topLeft = Offset(w * 0.25f, cy - h * 0.16f),
        size = Size(w * 0.48f, h * 0.23f),
        cornerRadius = CornerRadius(3f, 3f),
      )
      val fSight =
        Path().apply {
          moveTo(w * 0.68f, cy - h * 0.16f)
          lineTo(w * 0.72f, cy - h * 0.34f)
          lineTo(w * 0.75f, cy - h * 0.16f)
          close()
        }
      drawPath(fSight, color = tint)
      drawRect(color = tint, topLeft = Offset(w * 0.33f, cy - h * 0.25f), size = Size(w * 0.14f, h * 0.10f))
      drawRect(color = tint, topLeft = Offset(w * 0.72f, cy - h * 0.08f), size = Size(w * 0.22f, h * 0.08f))
      val grip =
        Path().apply {
          moveTo(w * 0.30f, cy + h * 0.06f)
          lineTo(w * 0.37f, cy + h * 0.06f)
          lineTo(w * 0.32f, cy + h * 0.36f)
          lineTo(w * 0.25f, cy + h * 0.34f)
          close()
        }
      drawPath(grip, color = tint)
      val mag =
        Path().apply {
          moveTo(w * 0.45f, cy + h * 0.06f)
          lineTo(w * 0.55f, cy + h * 0.06f)
          lineTo(w * 0.62f, cy + h * 0.44f)
          lineTo(w * 0.51f, cy + h * 0.46f)
          close()
        }
      drawPath(mag, color = tint)
    }
  }
}

private fun DrawScope.drawClenchedFistIcon(tint: Color) {
  val w = size.width
  val h = size.height
  val darkCut = Color(0xFF171C24)

  // Tilted clenched fist silhouette with curled fingers & tucked thumb
  val palm =
    Path().apply {
      moveTo(w * 0.24f, h * 0.42f)
      cubicTo(w * 0.26f, h * 0.24f, w * 0.50f, h * 0.14f, w * 0.74f, h * 0.22f)
      cubicTo(w * 0.88f, h * 0.28f, w * 0.90f, h * 0.48f, w * 0.82f, h * 0.68f)
      cubicTo(w * 0.76f, h * 0.82f, w * 0.56f, h * 0.86f, w * 0.36f, h * 0.80f)
      cubicTo(w * 0.20f, h * 0.74f, w * 0.18f, h * 0.56f, w * 0.24f, h * 0.42f)
      close()
    }
  drawPath(palm, color = tint)

  // Knuckle separation lines for crisp fist definition
  val cutW = w * 0.055f
  drawLine(darkCut, Offset(w * 0.44f, h * 0.24f), Offset(w * 0.39f, h * 0.49f), strokeWidth = cutW, cap = StrokeCap.Round)
  drawLine(darkCut, Offset(w * 0.59f, h * 0.23f), Offset(w * 0.54f, h * 0.50f), strokeWidth = cutW, cap = StrokeCap.Round)
  drawLine(darkCut, Offset(w * 0.74f, h * 0.27f), Offset(w * 0.68f, h * 0.53f), strokeWidth = cutW, cap = StrokeCap.Round)

  // Curled thumb groove on lower-left
  val thumb =
    Path().apply {
      moveTo(w * 0.14f, h * 0.58f)
      cubicTo(w * 0.16f, h * 0.44f, w * 0.32f, h * 0.46f, w * 0.44f, h * 0.54f)
      cubicTo(w * 0.50f, h * 0.58f, w * 0.48f, h * 0.68f, w * 0.38f, h * 0.70f)
      cubicTo(w * 0.24f, h * 0.72f, w * 0.12f, h * 0.68f, w * 0.14f, h * 0.58f)
      close()
    }
  drawPath(thumb, color = tint)
  drawLine(darkCut, Offset(w * 0.22f, h * 0.69f), Offset(w * 0.48f, h * 0.62f), strokeWidth = cutW * 0.95f, cap = StrokeCap.Round)
}

private fun DrawScope.drawCurvedSwapArrows(tint: Color) {
  val w = size.width
  val h = size.height
  val cx = w * 0.5f
  val cy = h * 0.5f
  val r = size.minDimension * 0.27f
  val sw = size.minDimension * 0.095f

  // Top curved arc + right-down arrowhead
  drawArc(
    color = tint,
    startAngle = -148f,
    sweepAngle = 122f,
    useCenter = false,
    topLeft = Offset(cx - r, cy - r),
    size = Size(r * 2f, r * 2f),
    style = Stroke(width = sw, cap = StrokeCap.Round),
  )
  val topRad = (-26.0 * PI / 180.0).toFloat()
  val tx = cx + r * cos(topRad)
  val ty = cy + r * sin(topRad)
  val topHead =
    Path().apply {
      moveTo(tx + w * 0.055f, ty + h * 0.025f)
      lineTo(tx - w * 0.115f, ty + h * 0.020f)
      lineTo(tx + w * 0.020f, ty - h * 0.115f)
      close()
    }
  drawPath(topHead, color = tint)

  // Bottom curved arc + left-up arrowhead
  drawArc(
    color = tint,
    startAngle = 32f,
    sweepAngle = 122f,
    useCenter = false,
    topLeft = Offset(cx - r, cy - r),
    size = Size(r * 2f, r * 2f),
    style = Stroke(width = sw, cap = StrokeCap.Round),
  )
  val botRad = (154.0 * PI / 180.0).toFloat()
  val bx = cx + r * cos(botRad)
  val by = cy + r * sin(botRad)
  val botHead =
    Path().apply {
      moveTo(bx - w * 0.055f, by - h * 0.025f)
      lineTo(bx + w * 0.115f, by - h * 0.020f)
      lineTo(bx - w * 0.020f, by + h * 0.115f)
      close()
    }
  drawPath(botHead, color = tint)
}

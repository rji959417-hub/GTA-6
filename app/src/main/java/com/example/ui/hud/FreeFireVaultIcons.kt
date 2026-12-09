package com.example.ui.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsMotorsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Token
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.game.state.VaultSubCategory

@Composable
internal fun VaultSubCategoryGlyph(
  subCategory: VaultSubCategory,
  tint: Color = Color(0xFFE7ECF6),
  size: Dp = 26.dp,
) {
  when (subCategory) {
    VaultSubCategory.HERO_CHARACTERS -> Icon(Icons.Filled.Person, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.BUNDLES -> VaultBundleSetGlyph(tint = tint, modifier = Modifier.size(size))
    VaultSubCategory.HAIR -> VaultHairGlyph(tint = tint, modifier = Modifier.size(size))
    VaultSubCategory.MASK -> VaultMaskGlyph(tint = tint, modifier = Modifier.size(size))
    VaultSubCategory.FACEPAINT -> VaultFacepaintGlyph(tint = tint, modifier = Modifier.size(size))
    VaultSubCategory.TOP -> VaultTopJacketGlyph(tint = tint, modifier = Modifier.size(size))
    VaultSubCategory.BOTTOM -> VaultPantsGlyph(tint = tint, modifier = Modifier.size(size))
    VaultSubCategory.SHOES -> VaultShoesGlyph(tint = tint, modifier = Modifier.size(size))
    VaultSubCategory.FULL_OUTFIT -> VaultFullOutfitGlyph(tint = tint, modifier = Modifier.size(size))
    VaultSubCategory.ALL_EMOTES -> Icon(Icons.Filled.EmojiEmotions, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.SOLO_EMOTE -> Icon(Icons.AutoMirrored.Filled.DirectionsRun, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.GROUP_EMOTE -> Icon(Icons.Filled.Groups, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.ARRIVAL -> Icon(Icons.Filled.Whatshot, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.LOBBY_POSTURE -> Icon(Icons.Filled.Person, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.MVP_POSTURE -> Icon(Icons.Filled.Star, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.DUO_POSTURE -> Icon(Icons.Filled.Groups, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.ACTIVE_SKILL -> Icon(Icons.Filled.Bolt, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.PASSIVE_SKILL -> Icon(Icons.Filled.Shield, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.BACKPACK -> Icon(Icons.Filled.Backpack, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.LOOT_BOX -> Icon(Icons.Filled.Inventory2, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.SKYBOARD -> Icon(Icons.Filled.Layers, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.PARACHUTE -> Icon(Icons.Filled.Flight, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.GRENADE_SKIN -> FreeFireHudGlyphIcon(glyph = FreeFireHudGlyph.GRENADE_PINEAPPLE, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.GLOO_WALL -> Icon(Icons.Filled.Shield, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.SPORTS_CAR -> Icon(Icons.Filled.DirectionsCar, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.MONSTER_TRUCK -> Icon(Icons.Filled.LocalShipping, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.JEEP -> Icon(Icons.Filled.DirectionsCar, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.MOTORBIKE -> Icon(Icons.Filled.TwoWheeler, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.PICKUP -> Icon(Icons.Filled.LocalShipping, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.AVATAR -> Icon(Icons.Filled.AccountCircle, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.BANNER -> Icon(Icons.Filled.Photo, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.BATTLE_TAG -> Icon(Icons.Filled.SportsMotorsports, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.PIN -> Icon(Icons.Filled.Star, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.CRATES -> Icon(Icons.Filled.Inventory2, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.TOKENS -> Icon(Icons.Filled.Token, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.FRAGMENTS -> Icon(Icons.Filled.Layers, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
    VaultSubCategory.VOUCHERS -> Icon(Icons.Filled.ConfirmationNumber, contentDescription = subCategory.label, tint = tint, modifier = Modifier.size(size * 0.84f))
  }
}

/** Shirt + Shorts icon (Bundles) */
@Composable
private fun VaultBundleSetGlyph(tint: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val shirt =
      Path().apply {
        moveTo(w * 0.22f, h * 0.14f)
        lineTo(w * 0.36f, h * 0.10f)
        lineTo(w * 0.50f, h * 0.17f)
        lineTo(w * 0.64f, h * 0.10f)
        lineTo(w * 0.76f, h * 0.16f)
        lineTo(w * 0.84f, h * 0.34f)
        lineTo(w * 0.70f, h * 0.40f)
        lineTo(w * 0.64f, h * 0.29f)
        lineTo(w * 0.64f, h * 0.56f)
        lineTo(w * 0.22f, h * 0.56f)
        lineTo(w * 0.22f, h * 0.30f)
        lineTo(w * 0.14f, h * 0.38f)
        lineTo(w * 0.08f, h * 0.28f)
        close()
      }
    drawPath(shirt, color = tint.copy(alpha = 0.88f))
    drawPath(shirt, color = Color(0xFF10131C), style = Stroke(width = 1.1f))

    val shorts =
      Path().apply {
        moveTo(w * 0.48f, h * 0.44f)
        lineTo(w * 0.86f, h * 0.44f)
        lineTo(w * 0.90f, h * 0.88f)
        lineTo(w * 0.70f, h * 0.88f)
        lineTo(w * 0.67f, h * 0.66f)
        lineTo(w * 0.64f, h * 0.88f)
        lineTo(w * 0.44f, h * 0.88f)
        close()
      }
    drawPath(shorts, color = tint)
    drawPath(shorts, color = Color(0xFF10131C), style = Stroke(width = 1.3f))
  }
}

/** Spiky Anime Hair silhouette */
@Composable
private fun VaultHairGlyph(tint: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val hair =
      Path().apply {
        moveTo(w * 0.22f, h * 0.68f)
        lineTo(w * 0.14f, h * 0.46f)
        lineTo(w * 0.20f, h * 0.24f)
        lineTo(w * 0.38f, h * 0.12f)
        lineTo(w * 0.64f, h * 0.12f)
        lineTo(w * 0.84f, h * 0.28f)
        lineTo(w * 0.86f, h * 0.56f)
        lineTo(w * 0.72f, h * 0.76f)
        lineTo(w * 0.66f, h * 0.52f)
        lineTo(w * 0.54f, h * 0.64f)
        lineTo(w * 0.50f, h * 0.46f)
        lineTo(w * 0.38f, h * 0.64f)
        lineTo(w * 0.32f, h * 0.48f)
        close()
      }
    drawPath(hair, color = tint.copy(alpha = 0.86f))
    drawPath(hair, color = Color(0xFF10131C), style = Stroke(width = 1.1f))
  }
}

/** Blank Face / Mask Head silhouette */
@Composable
private fun VaultMaskGlyph(tint: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val head =
      Path().apply {
        moveTo(w * 0.32f, h * 0.18f)
        cubicTo(w * 0.50f, h * 0.10f, w * 0.74f, h * 0.14f, w * 0.76f, h * 0.44f)
        cubicTo(w * 0.78f, h * 0.72f, w * 0.62f, h * 0.88f, w * 0.50f, h * 0.88f)
        cubicTo(w * 0.34f, h * 0.88f, w * 0.24f, h * 0.68f, w * 0.24f, h * 0.44f)
        cubicTo(w * 0.24f, h * 0.30f, w * 0.27f, h * 0.22f, w * 0.32f, h * 0.18f)
        close()
      }
    drawPath(head, color = tint.copy(alpha = 0.75f))
    // Subtle mask band
    drawRoundRect(
      color = Color(0xFF141824),
      topLeft = Offset(w * 0.28f, h * 0.56f),
      size = Size(w * 0.44f, h * 0.22f),
      cornerRadius = CornerRadius(4f, 4f),
    )
    drawPath(head, color = tint, style = Stroke(width = 1.2f))
  }
}

/** Head silhouette with Facepaint cheek streaks */
@Composable
private fun VaultFacepaintGlyph(tint: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val head =
      Path().apply {
        moveTo(w * 0.34f, h * 0.16f)
        cubicTo(w * 0.52f, h * 0.08f, w * 0.76f, h * 0.16f, w * 0.76f, h * 0.46f)
        cubicTo(w * 0.76f, h * 0.74f, w * 0.62f, h * 0.88f, w * 0.48f, h * 0.88f)
        cubicTo(w * 0.34f, h * 0.88f, w * 0.24f, h * 0.68f, w * 0.24f, h * 0.44f)
        close()
      }
    drawPath(head, color = tint.copy(alpha = 0.62f))
    drawPath(head, color = tint, style = Stroke(width = 1.2f))
    // Two facepaint streak marks
    drawLine(Color.White, Offset(w * 0.50f, h * 0.44f), Offset(w * 0.70f, h * 0.40f), strokeWidth = 2f, cap = StrokeCap.Round)
    drawLine(Color.White, Offset(w * 0.50f, h * 0.54f), Offset(w * 0.70f, h * 0.50f), strokeWidth = 2f, cap = StrokeCap.Round)
  }
}

/** Jacket / Upper Torso silhouette */
@Composable
private fun VaultTopJacketGlyph(tint: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val jacket =
      Path().apply {
        moveTo(w * 0.32f, h * 0.14f)
        lineTo(w * 0.50f, h * 0.22f)
        lineTo(w * 0.68f, h * 0.14f)
        lineTo(w * 0.86f, h * 0.28f)
        lineTo(w * 0.90f, h * 0.78f)
        lineTo(w * 0.74f, h * 0.78f)
        lineTo(w * 0.70f, h * 0.42f)
        lineTo(w * 0.70f, h * 0.86f)
        lineTo(w * 0.30f, h * 0.86f)
        lineTo(w * 0.30f, h * 0.42f)
        lineTo(w * 0.26f, h * 0.78f)
        lineTo(w * 0.10f, h * 0.78f)
        lineTo(w * 0.14f, h * 0.28f)
        close()
      }
    drawPath(jacket, color = tint.copy(alpha = 0.85f))
    drawLine(Color(0xFF10131C), Offset(w * 0.50f, h * 0.22f), Offset(w * 0.50f, h * 0.86f), strokeWidth = 1.6f)
  }
}

/** Pants / Trousers silhouette */
@Composable
private fun VaultPantsGlyph(tint: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val pants =
      Path().apply {
        moveTo(w * 0.30f, h * 0.12f)
        lineTo(w * 0.70f, h * 0.12f)
        lineTo(w * 0.76f, h * 0.88f)
        lineTo(w * 0.56f, h * 0.88f)
        lineTo(w * 0.50f, h * 0.40f)
        lineTo(w * 0.44f, h * 0.88f)
        lineTo(w * 0.24f, h * 0.88f)
        close()
      }
    drawPath(pants, color = tint.copy(alpha = 0.86f))
    drawLine(Color(0xFF10131C), Offset(w * 0.30f, h * 0.20f), Offset(w * 0.70f, h * 0.20f), strokeWidth = 1.5f)
  }
}

/** Pair of Sneakers silhouette */
@Composable
private fun VaultShoesGlyph(tint: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    fun shoePath(ox: Float, oy: Float): Path =
      Path().apply {
        moveTo(w * (ox + 0.02f), h * (oy + 0.04f))
        lineTo(w * (ox + 0.20f), h * (oy + 0.04f))
        lineTo(w * (ox + 0.38f), h * (oy + 0.24f))
        lineTo(w * (ox + 0.54f), h * (oy + 0.28f))
        lineTo(w * (ox + 0.54f), h * (oy + 0.42f))
        lineTo(w * (ox + 0.02f), h * (oy + 0.42f))
        close()
      }
    drawPath(shoePath(0.14f, 0.18f), color = tint.copy(alpha = 0.80f))
    drawPath(shoePath(0.30f, 0.40f), color = tint)
    drawPath(shoePath(0.30f, 0.40f), color = Color(0xFF10131C), style = Stroke(width = 1.1f))
  }
}

/** Hooded Full Outfit silhouette */
@Composable
private fun VaultFullOutfitGlyph(tint: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val hood =
      Path().apply {
        moveTo(w * 0.50f, h * 0.08f)
        cubicTo(w * 0.68f, h * 0.08f, w * 0.72f, h * 0.26f, w * 0.68f, h * 0.40f)
        lineTo(w * 0.88f, h * 0.56f)
        lineTo(w * 0.86f, h * 0.90f)
        lineTo(w * 0.14f, h * 0.90f)
        lineTo(w * 0.12f, h * 0.56f)
        lineTo(w * 0.32f, h * 0.40f)
        cubicTo(w * 0.28f, h * 0.26f, w * 0.32f, h * 0.08f, w * 0.50f, h * 0.08f)
        close()
      }
    drawPath(hood, color = tint.copy(alpha = 0.88f))
    drawCircle(Color(0xFF141824), radius = w * 0.12f, center = Offset(w * 0.50f, h * 0.29f))
  }
}

/** Top-right Outfit Lookbook / Quick Preset icon (`>>` yellow chevrons + white portrait card) */
@Composable
internal fun VaultQuickPresetIcon(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    // Double yellow chevrons `>>`
    val c1 =
      Path().apply {
        moveTo(w * 0.06f, h * 0.28f)
        lineTo(w * 0.20f, h * 0.50f)
        lineTo(w * 0.06f, h * 0.72f)
      }
    val c2 =
      Path().apply {
        moveTo(w * 0.20f, h * 0.28f)
        lineTo(w * 0.34f, h * 0.50f)
        lineTo(w * 0.20f, h * 0.72f)
      }
    drawPath(c1, color = FFGoldBright, style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(c2, color = FFGoldBright, style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))

    // White portrait lookbook card
    drawRoundRect(
      color = Color(0xFFF3F6FA),
      topLeft = Offset(w * 0.44f, h * 0.14f),
      size = Size(w * 0.48f, h * 0.72f),
      cornerRadius = CornerRadius(3f, 3f),
    )
    // Inner dark silhouette
    drawCircle(Color(0xFF202636), radius = w * 0.09f, center = Offset(w * 0.68f, h * 0.40f))
    drawRoundRect(
      color = Color(0xFF202636),
      topLeft = Offset(w * 0.53f, h * 0.52f),
      size = Size(w * 0.30f, h * 0.28f),
      cornerRadius = CornerRadius(6f, 6f),
    )
  }
}

/** White circular cloud-download badge on right stage above ALL OWNED ITEMS */
@Composable
internal fun VaultCloudDownloadCircleIcon(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    drawCircle(color = Color.White.copy(alpha = 0.94f), radius = w * 0.46f, center = Offset(cx, cy))
    // Cloud shape cutout
    val cloud =
      Path().apply {
        moveTo(w * 0.26f, h * 0.62f)
        cubicTo(w * 0.18f, h * 0.62f, w * 0.18f, h * 0.44f, w * 0.28f, h * 0.42f)
        cubicTo(w * 0.32f, h * 0.26f, w * 0.58f, h * 0.22f, w * 0.66f, h * 0.38f)
        cubicTo(w * 0.78f, h * 0.38f, w * 0.82f, h * 0.62f, w * 0.70f, h * 0.62f)
        close()
      }
    drawPath(cloud, color = Color(0xFF22283A))
    // Down arrow inside cloud
    drawLine(Color.White, Offset(cx, h * 0.37f), Offset(cx, h * 0.56f), strokeWidth = 2.4f, cap = StrokeCap.Round)
    drawLine(Color.White, Offset(cx - w * 0.08f, h * 0.49f), Offset(cx, h * 0.57f), strokeWidth = 2.4f, cap = StrokeCap.Round)
    drawLine(Color.White, Offset(cx + w * 0.08f, h * 0.49f), Offset(cx, h * 0.57f), strokeWidth = 2.4f, cap = StrokeCap.Round)
  }
}

/** Sleek metallic hexagonal podium at bottom-right matching the reference Vault stage */
@Composable
internal fun VaultHexStagePodium(modifier: Modifier = Modifier) {
  Box(modifier = modifier, contentAlignment = Alignment.BottomCenter) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val outer =
        Path().apply {
          moveTo(w * 0.16f, h * 0.34f)
          lineTo(w * 0.84f, h * 0.34f)
          lineTo(w * 0.96f, h * 0.64f)
          lineTo(w * 0.84f, h * 0.90f)
          lineTo(w * 0.16f, h * 0.90f)
          lineTo(w * 0.04f, h * 0.64f)
          close()
        }
      drawPath(
        outer,
        brush =
          Brush.verticalGradient(
            listOf(
              Color(0x883A4052),
              Color(0xAA252936),
              Color(0xCC141720),
            )
          ),
      )
      drawPath(
        outer,
        color = Color(0x66A8B4CC),
        style = Stroke(width = 2.2f, join = StrokeJoin.Round),
      )
      // Inner trim line
      val inner =
        Path().apply {
          moveTo(w * 0.22f, h * 0.42f)
          lineTo(w * 0.78f, h * 0.42f)
          lineTo(w * 0.88f, h * 0.64f)
          lineTo(w * 0.78f, h * 0.80f)
          lineTo(w * 0.22f, h * 0.80f)
          lineTo(w * 0.12f, h * 0.64f)
          close()
        }
      drawPath(inner, color = Color(0x44FFFFFF), style = Stroke(width = 1.1f))
    }
  }
}
